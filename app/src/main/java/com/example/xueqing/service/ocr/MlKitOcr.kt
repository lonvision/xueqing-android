package com.example.xueqing.service.ocr

import android.graphics.Bitmap
import android.graphics.RectF
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** 手机自带识别：ML Kit 中文文字识别（打包版，离线可用，不依赖谷歌服务） */
object MlKitOcr {
    private val client by lazy { TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build()) }

    suspend fun recognize(bitmap: Bitmap): List<OcrLine> {
        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()
        val text = suspendCancellableCoroutine { cont ->
            client.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { cont.resume(it) }
                .addOnFailureListener { cont.resumeWithException(it) }
        }
        return text.textBlocks.flatMap { block -> block.lines }.mapNotNull { line ->
            val box = line.boundingBox ?: return@mapNotNull null
            val content = line.text.trim()
            if (content.isEmpty()) return@mapNotNull null
            OcrLine(
                text = content,
                rect = RectF(box.left / w, box.top / h, box.right / w, box.bottom / h),
                confidence = line.confidence.toDouble()
            )
        }
    }
}
