package com.example.xueqing.service.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.RectF
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.example.xueqing.model.AppConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

/** 本机文字识别引擎（都在手机上运行，不联网、不花 API 费用） */
enum class OcrEngine(val raw: String, val label: String, val detail: String) {
    /** 手机自带：Google ML Kit 中文文字识别（模型打包在安装包里，不需要谷歌服务） */
    SYSTEM("system", "手机自带", "ML Kit 中文文字识别，印刷体好，手写一般"),
    /** 内置的 PaddleOCR PP-OCRv5 手机版模型（ONNX Runtime） */
    PADDLE("paddle", "PaddleOCR", "内置 PP-OCRv5 手机版模型，中文手写更好");

    companion object {
        fun fromRaw(raw: String?): OcrEngine = entries.firstOrNull { it.raw == raw } ?: PADDLE

        /** 设置里选的引擎，默认 PaddleOCR */
        val current: OcrEngine get() = fromRaw(AppConfig.ocrEngine)
    }
}

/** 识别出的一行文字；rect 为 0–1 的比例坐标，左上角为原点 */
data class OcrLine(val text: String, val rect: RectF, val confidence: Double)

data class OcrResult(val engine: OcrEngine, val lines: List<OcrLine>, val durationSeconds: Double) {
    val text: String get() = lines.joinToString("\n") { it.text }
}

object TextRecognizer {

    /** 识别一张（已摆正的）照片；engine 不传时用设置里选的引擎 */
    suspend fun recognize(context: Context, bitmap: Bitmap, engine: OcrEngine = OcrEngine.current): OcrResult =
        withContext(Dispatchers.Default) {
            val start = System.nanoTime()
            val lines = when (engine) {
                OcrEngine.SYSTEM -> MlKitOcr.recognize(bitmap)
                OcrEngine.PADDLE -> PaddleOcr.recognize(context, bitmap)
            }
            OcrResult(engine, lines.sortedWith(readingOrder), (System.nanoTime() - start) / 1e9)
        }

    /** 只要文字；PaddleOCR 出错时自动退回手机自带识别 */
    suspend fun text(context: Context, bitmap: Bitmap, engine: OcrEngine = OcrEngine.current): String {
        try {
            return recognize(context, bitmap, engine).text
        } catch (_: Throwable) {
        }
        if (engine != OcrEngine.SYSTEM) {
            try {
                return recognize(context, bitmap, OcrEngine.SYSTEM).text
            } catch (_: Throwable) {
            }
        }
        return ""
    }

    /** 阅读顺序：先上后下（以 1/60 照片高度为一档），同一行从左到右 */
    val readingOrder: Comparator<OcrLine> =
        compareBy<OcrLine> { (it.rect.centerY() * 60).toInt() }.thenBy { it.rect.left }

    /** 从相册 Uri 读一张照片：按 EXIF 摆正，长边不超过 maxSide */
    suspend fun loadBitmap(context: Context, uri: Uri, maxSide: Int = 2000): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
            val decoded = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return@withContext null
            val rotation = resolver.openInputStream(uri)?.use { stream ->
                when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
            val upright = if (rotation != 0f) {
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, Matrix().apply { postRotate(rotation) }, true)
            } else decoded
            val longest = max(upright.width, upright.height)
            if (longest > maxSide) {
                val s = maxSide.toFloat() / longest
                Bitmap.createScaledBitmap(upright, (upright.width * s).toInt().coerceAtLeast(1), (upright.height * s).toInt().coerceAtLeast(1), true)
            } else upright
        } catch (_: Throwable) {
            null
        }
    }
}
