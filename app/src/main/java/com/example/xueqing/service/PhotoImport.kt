package com.example.xueqing.service

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import com.example.xueqing.model.SummaryPeriod
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

/** 从相册导入的一张作业照片，以及识别出的拍摄时间（毫秒；识别不到为 null） */
data class ImportedPhoto(val uri: Uri, val date: Long?)

/** 按天分好的一组照片（导入后每组存成一份作业） */
data class ImportGroup(
    val id: String = UUID.randomUUID().toString(),
    val date: Long,
    val uris: List<Uri>,
    /** 日期是从照片里识别出来的（否则是默认的今天） */
    val recognized: Boolean,
    val title: String,
    /** 科目；自动识别失败时用默认科目 */
    val subject: String = "",
    /** 科目是自动识别出来的 */
    val subjectDetected: Boolean = false,
    /** 刚识别完时的科目（用来判断老师有没有改过） */
    val initialSubject: String = ""
)

/**
 * 相册导入：识别照片的拍摄日期。
 *
 * 识别顺序：
 * 1. 照片自带的 EXIF 拍摄时间（相机拍的照片都有）；
 * 2. 系统相册记录的拍摄时间（DATE_TAKEN，截图、微信保存的图片等没有 EXIF 时使用）；
 * 3. 都没有时视为「未识别」，默认今天，可以手动改。
 */
object PhotoImport {

    suspend fun load(context: Context, uris: List<Uri>): List<ImportedPhoto> = withContext(Dispatchers.IO) {
        uris.map { uri -> ImportedPhoto(uri, exifDate(context, uri) ?: mediaStoreDate(context, uri)) }
    }

    /** 按拍摄日期（同一天）分组，组内按时间排序；没有日期的照片单独一组 */
    fun groupByDay(photos: List<ImportedPhoto>, defaultTitle: (Long) -> String): List<ImportGroup> {
        val dated = photos.filter { it.date != null }.groupBy { SummaryPeriod.dateOf(it.date!!) }
        val undated = photos.filter { it.date == null }.map { it.uri }
        val groups = dated.keys.sorted().map { day ->
            val list = dated.getValue(day).sortedBy { it.date }
            val first = list.first().date!!
            ImportGroup(date = first, uris = list.map { it.uri }, recognized = true, title = defaultTitle(first))
        }.toMutableList()
        if (undated.isNotEmpty()) {
            val now = System.currentTimeMillis()
            groups.add(ImportGroup(date = now, uris = undated, recognized = false, title = defaultTitle(now)))
        }
        return groups
    }

    // MARK: - EXIF

    fun exifDate(context: Context, uri: Uri): Long? = try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val exif = ExifInterface(stream)
            val raw = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                ?: exif.getAttribute(ExifInterface.TAG_DATETIME_DIGITIZED)
                ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
            val offset = exif.getAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL)
                ?: exif.getAttribute(ExifInterface.TAG_OFFSET_TIME)
            raw?.let { parseExif(it, offset) }
        }
    } catch (_: Exception) {
        null
    }

    /** EXIF 时间格式「2026:12:03 08:41:22」，时区单独存放（如「+08:00」），没有时按本机时区 */
    fun parseExif(text: String, offset: String?): Long? {
        val clean = text.trim()
        if (!offset.isNullOrBlank()) {
            try {
                val f = SimpleDateFormat("yyyy:MM:dd HH:mm:ssXXX", Locale.US)
                f.isLenient = false
                f.parse(clean + offset.trim())?.time?.let { return sanity(it) }
            } catch (_: Exception) {
            }
        }
        return try {
            val f = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US)
            f.timeZone = TimeZone.getDefault()
            f.isLenient = false
            f.parse(clean)?.time?.let { sanity(it) }
        } catch (_: Exception) {
            null
        }
    }

    /** 排除明显错误的时间（相机没设时间时常见 1970、2000 年或未来时间） */
    private fun sanity(millis: Long): Long? =
        if (millis > 1_262_304_000_000L && millis < System.currentTimeMillis() + 86_400_000L) millis else null

    // MARK: - 系统相册记录的时间

    private fun mediaStoreDate(context: Context, uri: Uri): Long? = try {
        context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DATE_TAKEN), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) sanity(c.getLong(0)) else null
        }
    } catch (_: Exception) {
        null
    }
}
