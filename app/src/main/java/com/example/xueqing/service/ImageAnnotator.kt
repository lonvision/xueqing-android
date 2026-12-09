package com.example.xueqing.service

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.xueqing.model.Mistake
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.math.max
import kotlin.math.min

/**
 * 在作业照片上用红圈标出错题，并在圈旁标注题号。
 * 屏幕展示、保存到系统相册和系统分享均使用同一张渲染结果，所见即所得。
 */
object ImageAnnotator {
    /**
     * @param pageIndex 照片页下标（从 0 开始，对应 Mistake.page - 1）
     */
    fun render(source: Bitmap, mistakes: List<Mistake>, pageIndex: Int): Bitmap {
        val marks = mistakes.filter { it.page == pageIndex + 1 && it.box != null }
        if (marks.isEmpty()) return source

        val out = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(out)
        val width = out.width.toFloat()
        val height = out.height.toFloat()
        val shortSide = min(width, height)
        val lineWidth = max(3f, shortSide * 0.006f)
        val fontSize = max(14f, shortSide * 0.032f)
        val redColor = Color.argb(230, 235, 31, 31)

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = lineWidth
            color = redColor
        }
        val badgeFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = redColor
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = fontSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        for (mark in marks) {
            val b = mark.box ?: continue
            val rawLeft = b.x1 / 1000f * width
            val rawTop = b.y1 / 1000f * height
            val rawRight = b.x2 / 1000f * width
            val rawBottom = b.y2 / 1000f * height
            val rawW = rawRight - rawLeft
            val rawH = rawBottom - rawTop

            // 椭圆比框略大，避免压住字迹
            val padX = rawW * 0.06f + lineWidth
            val padY = rawH * 0.15f + lineWidth
            val ovalRect = RectF(
                rawLeft - padX,
                rawTop - padY,
                rawRight + padX,
                rawBottom + padY
            )
            canvas.drawOval(ovalRect, strokePaint)

            // 题号圆角胶囊徽标
            val label = mark.no.trim().ifEmpty { "?" }
            val textWidth = textPaint.measureText(label)
            val fm = textPaint.fontMetrics
            val textHeight = fm.descent - fm.ascent
            val badgeHeight = textHeight + fontSize * 0.3f
            val badgeWidth = max(badgeHeight, textWidth + fontSize * 0.8f)

            val badgeLeft = ovalRect.left.coerceIn(0f, (width - badgeWidth).coerceAtLeast(0f))
            val badgeTop = (ovalRect.top - badgeHeight * 0.4f)
                .coerceIn(0f, (height - badgeHeight).coerceAtLeast(0f))
            val badgeRect = RectF(badgeLeft, badgeTop, badgeLeft + badgeWidth, badgeTop + badgeHeight)

            canvas.drawRoundRect(badgeRect, badgeHeight / 2f, badgeHeight / 2f, badgeFillPaint)
            val textX = badgeRect.centerX() - textWidth / 2f
            val textY = badgeRect.centerY() - (fm.ascent + fm.descent) / 2f
            canvas.drawText(label, textX, textY, textPaint)
        }

        return out
    }
}

/**
 * 保存图片到系统相册或调用系统分享菜单
 */
object PhotoSaver {
    suspend fun saveToGallery(context: Context, bitmaps: List<Bitmap>) = withContext(Dispatchers.IO) {
        if (bitmaps.isEmpty()) return@withContext
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                throw IOException("没有相册写入权限，请在系统设置中允许学情助手的存储权限。")
            }
        }

        val resolver = context.contentResolver
        bitmaps.forEachIndexed { index, bitmap ->
            val fileName = "XueQing_${System.currentTimeMillis()}_${index + 1}.jpg"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/XueQing")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("无法创建相册文件")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)) {
                        throw IOException("写入图片失败")
                    }
                } ?: throw IOException("无法打开相册输出流")

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val doneValues = ContentValues().apply {
                        put(MediaStore.Images.Media.IS_PENDING, 0)
                    }
                    resolver.update(uri, doneValues, null, null)
                }
            } catch (e: Exception) {
                runCatching { resolver.delete(uri, null, null) }
                throw e
            }
        }
    }

    suspend fun shareBitmap(context: Context, bitmap: Bitmap, shareTitle: String) {
        val file = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "shared_images").apply { mkdirs() }
            val safeTitle = shareTitle.replace(Regex("[\\\\/:*?\"<>|]"), "_")
            val outFile = File(dir, "$safeTitle.jpg")
            FileOutputStream(outFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            outFile
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, shareTitle)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, shareTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
