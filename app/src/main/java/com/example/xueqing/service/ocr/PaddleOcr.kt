package com.example.xueqing.service.ocr

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import java.nio.FloatBuffer
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 内置的 PaddleOCR（PP-OCRv5 手机版：检测 + 识别），ONNX 模型放在 assets/ocr，用 ONNX Runtime 在本机运行。
 *
 * 流程和 PaddleOCR / RapidOCR 官方推理一致（与 iOS 版相同）：
 * 1. 检测：长边缩到 960（32 的倍数），BGR 通道按 ImageNet 均值方差归一化，输出每个像素是文字的概率；
 *    概率 > 0.3 的像素连成块，块内平均概率 ≥ 0.6 的保留，再按 1.5 倍向外扩一圈得到文字框；
 * 2. 识别：每个框裁出来缩放到高 48，宽按比例（不足 320 补 0），归一化到 [-1, 1]，
 *    输出每一列属于 18385 个字符的概率，按 CTC 规则去掉空白和重复得到文字。
 */
object PaddleOcr {
    private const val DET_LIMIT = 960
    private const val DET_THRESHOLD = 0.3f
    private const val BOX_THRESHOLD = 0.6f
    private const val UNCLIP_RATIO = 1.5f
    private const val REC_HEIGHT = 48
    private const val REC_MIN_WIDTH = 320
    private const val REC_MAX_WIDTH = 3200
    private const val MIN_CONFIDENCE = 0.5

    private var env: OrtEnvironment? = null
    private var det: OrtSession? = null
    private var rec: OrtSession? = null
    /** 下标 0 是 CTC 空白，最后一个是空格 */
    private var characters: List<String> = emptyList()

    @Synchronized
    fun recognize(context: Context, bitmap: Bitmap): List<OcrLine> {
        load(context)
        val env = env!!
        val boxes = detect(env, det!!, bitmap)
        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()
        val lines = mutableListOf<OcrLine>()
        for (box in boxes) {
            val x = box.left.toInt().coerceIn(0, bitmap.width - 1)
            val y = box.top.toInt().coerceIn(0, bitmap.height - 1)
            val cw = (box.right.toInt() - x).coerceIn(1, bitmap.width - x)
            val ch = (box.bottom.toInt() - y).coerceIn(1, bitmap.height - y)
            val crop = Bitmap.createBitmap(bitmap, x, y, cw, ch)
            val (text, confidence) = recognizeLine(env, rec!!, crop) ?: continue
            val clean = text.trim()
            if (clean.isEmpty() || confidence < MIN_CONFIDENCE) continue
            lines.add(OcrLine(clean, RectF(x / w, y / h, (x + cw) / w, (y + ch) / h), confidence))
        }
        return lines
    }

    private fun load(context: Context) {
        if (det != null && rec != null && characters.isNotEmpty()) return
        val e = OrtEnvironment.getEnvironment()
        val options = OrtSession.SessionOptions().apply { setIntraOpNumThreads(4) }
        val assets = context.applicationContext.assets
        det = e.createSession(assets.open("ocr/ppocrv5_det_mobile.onnx").use { it.readBytes() }, options)
        rec = e.createSession(assets.open("ocr/ppocrv5_rec_mobile.onnx").use { it.readBytes() }, options)
        val words = assets.open("ocr/ppocrv5_dict.txt").bufferedReader(Charsets.UTF_8).use { it.readText() }
            .split("\n").map { it.removeSuffix("\r") }.toMutableList()
        while (words.isNotEmpty() && words.last().isEmpty()) words.removeAt(words.size - 1)
        characters = listOf("blank") + words + listOf(" ")
        env = e
    }

    // MARK: - 检测

    private fun detect(env: OrtEnvironment, session: OrtSession, image: Bitmap): List<RectF> {
        val srcW = image.width
        val srcH = image.height
        val scale = min(1.0, DET_LIMIT.toDouble() / max(srcW, srcH))
        val w = max(32, (srcW * scale / 32).roundToInt() * 32)
        val h = max(32, (srcH * scale / 32).roundToInt() * 32)
        val resized = Bitmap.createScaledBitmap(image, w, h, true)
        val pixels = IntArray(w * h)
        resized.getPixels(pixels, 0, w, 0, 0, w, h)

        val plane = w * h
        val data = FloatArray(3 * plane)
        // BGR 顺序：通道 0 是蓝色
        for (i in 0 until plane) {
            val p = pixels[i]
            val r = ((p shr 16) and 0xFF) / 255f
            val g = ((p shr 8) and 0xFF) / 255f
            val b = (p and 0xFF) / 255f
            data[i] = (b - 0.485f) / 0.229f
            data[plane + i] = (g - 0.456f) / 0.224f
            data[2 * plane + i] = (r - 0.406f) / 0.225f
        }

        val prob = FloatArray(plane)
        OnnxTensor.createTensor(env, FloatBuffer.wrap(data), longArrayOf(1, 3, h.toLong(), w.toLong())).use { input ->
            session.run(mapOf(session.inputNames.first() to input)).use { result ->
                val out = (result.get(0) as OnnxTensor).floatBuffer
                if (out.remaining() < plane) return emptyList()
                out.get(prob, 0, plane)
            }
        }

        // 连通块
        val visited = BooleanArray(plane)
        val stack = IntArray(plane)
        val boxes = mutableListOf<RectF>()
        val sx = srcW.toFloat() / w
        val sy = srcH.toFloat() / h
        for (start in 0 until plane) {
            if (visited[start] || prob[start] <= DET_THRESHOLD) continue
            var top = 0
            stack[top++] = start
            visited[start] = true
            var minX = w; var maxX = 0; var minY = h; var maxY = 0
            var count = 0
            var score = 0f
            while (top > 0) {
                val i = stack[--top]
                val x = i % w
                val y = i / w
                count++
                score += prob[i]
                if (x < minX) minX = x
                if (x > maxX) maxX = x
                if (y < minY) minY = y
                if (y > maxY) maxY = y
                if (x > 0 && !visited[i - 1] && prob[i - 1] > DET_THRESHOLD) { visited[i - 1] = true; stack[top++] = i - 1 }
                if (x < w - 1 && !visited[i + 1] && prob[i + 1] > DET_THRESHOLD) { visited[i + 1] = true; stack[top++] = i + 1 }
                if (y > 0 && !visited[i - w] && prob[i - w] > DET_THRESHOLD) { visited[i - w] = true; stack[top++] = i - w }
                if (y < h - 1 && !visited[i + w] && prob[i + w] > DET_THRESHOLD) { visited[i + w] = true; stack[top++] = i + w }
            }
            if (count < 10 || score / count < BOX_THRESHOLD) continue
            val bw = (maxX - minX + 1).toFloat()
            val bh = (maxY - minY + 1).toFloat()
            if (min(bw, bh) < 3) continue
            // 模型输出的文字区域比实际笔画窄，按面积/周长向外扩
            val d = bw * bh * UNCLIP_RATIO / (2 * (bw + bh))
            val rect = RectF(
                ((minX - d) * sx).coerceAtLeast(0f),
                ((minY - d) * sy).coerceAtLeast(0f),
                ((minX + bw + d) * sx).coerceAtMost(srcW.toFloat()),
                ((minY + bh + d) * sy).coerceAtMost(srcH.toFloat())
            )
            if (rect.width() >= 4 && rect.height() >= 4) boxes.add(rect)
        }
        return boxes
    }

    // MARK: - 识别

    private fun recognizeLine(env: OrtEnvironment, session: OrtSession, crop: Bitmap): Pair<String, Double>? {
        val resizedWidth = min(REC_MAX_WIDTH, max(1, ceil(REC_HEIGHT.toDouble() * crop.width / crop.height).toInt()))
        val width = max(REC_MIN_WIDTH, resizedWidth)
        val resized = Bitmap.createScaledBitmap(crop, resizedWidth, REC_HEIGHT, true)
        val pixels = IntArray(resizedWidth * REC_HEIGHT)
        resized.getPixels(pixels, 0, resizedWidth, 0, 0, resizedWidth, REC_HEIGHT)

        val plane = REC_HEIGHT * width
        val data = FloatArray(3 * plane) // 右侧补 0
        for (y in 0 until REC_HEIGHT) {
            for (x in 0 until resizedWidth) {
                val p = pixels[y * resizedWidth + x]
                val o = y * width + x
                data[o] = ((p and 0xFF) / 255f - 0.5f) / 0.5f                       // B
                data[plane + o] = (((p shr 8) and 0xFF) / 255f - 0.5f) / 0.5f        // G
                data[2 * plane + o] = (((p shr 16) and 0xFF) / 255f - 0.5f) / 0.5f   // R
            }
        }

        OnnxTensor.createTensor(env, FloatBuffer.wrap(data), longArrayOf(1, 3, REC_HEIGHT.toLong(), width.toLong())).use { input ->
            session.run(mapOf(session.inputNames.first() to input)).use { result ->
                val tensor = result.get(0) as OnnxTensor
                val shape = tensor.info.shape
                if (shape.size != 3) return null
                val steps = shape[1].toInt()
                val classes = shape[2].toInt()
                val buffer = tensor.floatBuffer
                val sb = StringBuilder()
                var sum = 0.0
                var n = 0
                var last = 0
                val row = FloatArray(classes)
                for (t in 0 until steps) {
                    buffer.get(row, 0, classes)
                    var k = 0
                    var best = row[0]
                    for (c in 1 until classes) {
                        if (row[c] > best) { best = row[c]; k = c }
                    }
                    if (k != 0 && k != last && k < characters.size) {
                        sb.append(characters[k])
                        sum += best
                        n++
                    }
                    last = k
                }
                return if (n == 0) null else sb.toString() to sum / n
            }
        }
    }
}
