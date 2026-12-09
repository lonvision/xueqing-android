package com.example.xueqing.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 作业照片本地存储服务。
 * 照片存放在应用私有目录 filesDir/Pages 下，数据库只记录文件名。
 */
object ImageStore {
    private lateinit var pagesDir: File

    fun init(context: Context) {
        pagesDir = File(context.applicationContext.filesDir, "Pages").apply {
            if (!exists()) mkdirs()
        }
    }

    fun fileFor(name: String): File = File(pagesDir, name)

    /**
     * 从 Uri 读取图片，自动纠正 EXIF 旋转方向并压缩长边至 1600px 后保存为 JPEG。
     */
    fun saveFromUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1600,
        quality: Int = 75
    ): String {
        val resolver = context.contentResolver
        val rotation = resolver.openInputStream(uri)?.use { stream ->
            val exif = ExifInterface(stream)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f

        // 先读取图片尺寸以计算采样率，避免超高像素原图导致 OOM
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOptions) }
        val rawW = boundsOptions.outWidth
        val rawH = boundsOptions.outHeight
        if (rawW <= 0 || rawH <= 0) throw IOException("无法读取图片文件")

        var sampleSize = 1
        val longestRaw = max(rawW, rawH)
        while (longestRaw / (sampleSize * 2) >= maxDimension) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOptions)
        } ?: throw IOException("无法解码图片内容")

        val oriented = if (rotation != 0f) {
            val matrix = Matrix().apply { postRotate(rotation) }
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        return saveBitmap(oriented, maxDimension, quality)
    }

    /**
     * 压缩 Bitmap 后保存，返回文件名。长边限制在 1600px，足够识别手写且能控制 API 费用。
     */
    fun saveBitmap(
        bitmap: Bitmap,
        maxDimension: Int = 1600,
        quality: Int = 75
    ): String {
        val resized = resize(bitmap, maxDimension)
        val fileName = "${UUID.randomUUID()}.jpg"
        val dest = fileFor(fileName)
        FileOutputStream(dest).use { out ->
            if (!resized.compress(Bitmap.CompressFormat.JPEG, quality, out)) {
                throw IOException("保存照片失败")
            }
        }
        return fileName
    }

    fun loadBitmap(name: String): Bitmap? {
        val file = fileFor(name)
        if (!file.exists()) return null
        return BitmapFactory.decodeFile(file.absolutePath)
    }

    fun loadBytes(name: String): ByteArray? {
        val file = fileFor(name)
        if (!file.exists()) return null
        return try {
            file.readBytes()
        } catch (_: Exception) {
            null
        }
    }

    fun delete(names: List<String>) {
        names.forEach { name ->
            runCatching { fileFor(name).delete() }
        }
    }

    private fun resize(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val longest = max(w, h)
        if (longest <= maxDimension) return bitmap
        val scale = maxDimension.toFloat() / longest.toFloat()
        val targetW = (w * scale).roundToInt().coerceAtLeast(1)
        val targetH = (h * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }
}
