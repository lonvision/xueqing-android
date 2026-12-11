package com.example.xueqing.model

import android.content.Context
import android.content.SharedPreferences
import android.security.NetworkSecurityPolicy
import com.example.xueqing.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * 用户偏好设置（非敏感信息存 SharedPreferences，API Key 存 KeyStoreManager）。
 */
object AppConfig {
    private const val PREFS_NAME = "xueqing_prefs"

    object Keys {
        const val DEFAULT_SUBJECT = "capture.defaultSubject"
        const val ERROR_TYPES = "analysis.errorTypes"
        const val GRADE = "teaching.grade"
        const val AUDIENCE = "report.audience"
        const val AUTO_ANALYZE = "capture.autoAnalyze"
        const val THEME_MODE = "ui.themeMode"
        const val OCR_ENGINE = "ocr.engine"
        const val SELECTED_CLASS = "ui.selectedClassId"
        const val SUMMARY_PRESET = "summary.preset"
        const val SUMMARY_CUSTOM_START = "summary.customStart"
        const val SUMMARY_CUSTOM_END = "summary.customEnd"
    }

    val defaultErrorTypes: List<String> = listOf(
        "计算错误", "概念不清", "审题错误", "步骤缺失", "书写不规范", "未完成"
    )

    val quickSubjects: List<String> = listOf("数学", "语文", "英语")

    private lateinit var prefs: SharedPreferences

    private val _defaultSubjectFlow = MutableStateFlow("数学")
    val defaultSubjectFlow: StateFlow<String> = _defaultSubjectFlow.asStateFlow()

    private val _gradeFlow = MutableStateFlow("")
    val gradeFlow: StateFlow<String> = _gradeFlow.asStateFlow()

    private val _audienceFlow = MutableStateFlow("家长")
    val audienceFlow: StateFlow<String> = _audienceFlow.asStateFlow()

    private val _autoAnalyzeFlow = MutableStateFlow(false)
    val autoAnalyzeFlow: StateFlow<Boolean> = _autoAnalyzeFlow.asStateFlow()

    private val _errorTypesFlow = MutableStateFlow(defaultErrorTypes)
    val errorTypesFlow: StateFlow<List<String>> = _errorTypesFlow.asStateFlow()

    /** "system" | "light" | "dark" */
    private val _themeModeFlow = MutableStateFlow("dark")
    val themeModeFlow: StateFlow<String> = _themeModeFlow.asStateFlow()

    /** 本机文字识别引擎："system"（ML Kit）| "paddle"（内置 PaddleOCR） */
    private val _ocrEngineFlow = MutableStateFlow("paddle")
    val ocrEngineFlow: StateFlow<String> = _ocrEngineFlow.asStateFlow()

    /** 三个主页面共用的当前班级 */
    private val _selectedClassFlow = MutableStateFlow(0L)
    val selectedClassFlow: StateFlow<Long> = _selectedClassFlow.asStateFlow()

    /** 「学情」页和学生详情页共用的时间段 */
    private val _summaryPresetFlow = MutableStateFlow(PeriodPreset.THIS_WEEK)
    val summaryPresetFlow: StateFlow<PeriodPreset> = _summaryPresetFlow.asStateFlow()
    private val _customRangeFlow = MutableStateFlow(LocalDate.now().minusDays(13) to LocalDate.now())
    val customRangeFlow: StateFlow<Pair<LocalDate, LocalDate>> = _customRangeFlow.asStateFlow()

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _defaultSubjectFlow.value = prefs.getString(Keys.DEFAULT_SUBJECT, "数学") ?: "数学"
        _gradeFlow.value = prefs.getString(Keys.GRADE, "") ?: ""
        _audienceFlow.value = prefs.getString(Keys.AUDIENCE, null)?.trim()?.takeIf { it.isNotEmpty() } ?: "家长"
        _autoAnalyzeFlow.value = prefs.getBoolean(Keys.AUTO_ANALYZE, false)
        _errorTypesFlow.value = loadErrorTypes()
        _themeModeFlow.value = prefs.getString(Keys.THEME_MODE, "dark") ?: "dark"
        _ocrEngineFlow.value = prefs.getString(Keys.OCR_ENGINE, "paddle") ?: "paddle"
        _selectedClassFlow.value = prefs.getLong(Keys.SELECTED_CLASS, 0L)
        _summaryPresetFlow.value = PeriodPreset.fromRaw(prefs.getString(Keys.SUMMARY_PRESET, null))
        val cs = prefs.getLong(Keys.SUMMARY_CUSTOM_START, 0L)
        val ce = prefs.getLong(Keys.SUMMARY_CUSTOM_END, 0L)
        if (cs > 0 && ce > 0) _customRangeFlow.value = LocalDate.ofEpochDay(cs) to LocalDate.ofEpochDay(ce)
    }

    var ocrEngine: String
        get() = _ocrEngineFlow.value
        set(value) {
            _ocrEngineFlow.value = value
            if (::prefs.isInitialized) prefs.edit().putString(Keys.OCR_ENGINE, value).apply()
        }

    var selectedClassId: Long
        get() = _selectedClassFlow.value
        set(value) {
            _selectedClassFlow.value = value
            if (::prefs.isInitialized) prefs.edit().putLong(Keys.SELECTED_CLASS, value).apply()
        }

    var summaryPreset: PeriodPreset
        get() = _summaryPresetFlow.value
        set(value) {
            _summaryPresetFlow.value = value
            if (::prefs.isInitialized) prefs.edit().putString(Keys.SUMMARY_PRESET, value.raw).apply()
        }

    fun setCustomRange(first: LocalDate, last: LocalDate) {
        val (a, b) = if (first <= last) first to last else last to first
        _customRangeFlow.value = a to b
        if (::prefs.isInitialized) {
            prefs.edit().putLong(Keys.SUMMARY_CUSTOM_START, a.toEpochDay())
                .putLong(Keys.SUMMARY_CUSTOM_END, b.toEpochDay()).apply()
        }
    }

    /** 当前选中的学情时间段 */
    val summaryPeriod: SummaryPeriod
        get() = _summaryPresetFlow.value.period(_customRangeFlow.value.first, _customRangeFlow.value.second)

    var themeMode: String
        get() = _themeModeFlow.value
        set(value) {
            _themeModeFlow.value = value
            if (::prefs.isInitialized) prefs.edit().putString(Keys.THEME_MODE, value).apply()
        }

    var defaultSubject: String
        get() = _defaultSubjectFlow.value
        set(value) {
            _defaultSubjectFlow.value = value
            if (::prefs.isInitialized) prefs.edit().putString(Keys.DEFAULT_SUBJECT, value).apply()
        }

    var grade: String
        get() = _gradeFlow.value
        set(value) {
            _gradeFlow.value = value
            if (::prefs.isInitialized) prefs.edit().putString(Keys.GRADE, value).apply()
        }

    /** "家长" 或 "老师" */
    var audience: String
        get() = _audienceFlow.value.ifBlank { "家长" }
        set(value) {
            val clean = value.trim().ifEmpty { "家长" }
            _audienceFlow.value = clean
            if (::prefs.isInitialized) prefs.edit().putString(Keys.AUDIENCE, clean).apply()
        }

    /** 拍完照后是否自动加入 AI 批改（默认关闭，只存储照片） */
    var autoAnalyze: Boolean
        get() = _autoAnalyzeFlow.value
        set(value) {
            _autoAnalyzeFlow.value = value
            if (::prefs.isInitialized) prefs.edit().putBoolean(Keys.AUTO_ANALYZE, value).apply()
        }

    var errorTypes: List<String>
        get() = _errorTypesFlow.value
        set(value) {
            val list = value.ifEmpty { defaultErrorTypes }
            _errorTypesFlow.value = list
            if (::prefs.isInitialized) {
                val arr = JSONArray()
                list.forEach { arr.put(it) }
                prefs.edit().putString(Keys.ERROR_TYPES, arr.toString()).apply()
            }
        }

    private fun loadErrorTypes(): List<String> {
        if (!::prefs.isInitialized) return defaultErrorTypes
        val raw = prefs.getString(Keys.ERROR_TYPES, null) ?: return defaultErrorTypes
        return try {
            val arr = JSONArray(raw)
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i).trim()
                    if (item.isNotEmpty()) add(item)
                }
            }
            list.ifEmpty { defaultErrorTypes }
        } catch (_: Exception) {
            defaultErrorTypes
        }
    }

    val appVersionText: String
        get() = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"

    val allowsHttp: Boolean
        get() = NetworkSecurityPolicy.getInstance().isCleartextTrafficPermitted
}

/**
 * 周与日期计算工具（严格以周一为一周开始）。
 */
object Week {
    private val dayFormatter = DateTimeFormatter.ofPattern("M月d日", Locale.CHINA)
    private val shortDateTimeFormatter = DateTimeFormatter.ofPattern("M月d日 HH:mm", Locale.CHINA)
    private val fileDateFormatter = DateTimeFormatter.ofPattern("yyyyMMdd", Locale.CHINA)

    private fun zone(): ZoneId = ZoneId.systemDefault()

    /** 返回给定时间戳所在周的周一 00:00:00 毫秒时间戳 */
    fun start(epochMillis: Long = System.currentTimeMillis()): Long {
        val localDate = Instant.ofEpochMilli(epochMillis).atZone(zone()).toLocalDate()
        val monday = localDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return monday.atStartOfDay(zone()).toInstant().toEpochMilli()
    }

    /** 返回该周结束时间（下周一 00:00:00 毫秒时间戳） */
    fun end(weekStartMillis: Long): Long {
        return shift(weekStartMillis, 1)
    }

    /** 按周偏移 */
    fun shift(weekStartMillis: Long, weeks: Int): Long {
        val monday = Instant.ofEpochMilli(weekStartMillis).atZone(zone()).toLocalDate()
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return monday.plusWeeks(weeks.toLong()).atStartOfDay(zone()).toInstant().toEpochMilli()
    }

    /** 判断某时间戳是否落在该周区间内 */
    fun contains(dateMillis: Long, weekStartMillis: Long): Boolean {
        val normalizedStart = start(weekStartMillis)
        return dateMillis >= normalizedStart && dateMillis < end(normalizedStart)
    }

    /** 判断两个时间戳是否处于同一周 */
    fun isSameWeek(aMillis: Long, bMillis: Long): Boolean {
        return start(aMillis) == start(bMillis)
    }

    /** 判断时间戳是否为今天 */
    fun isToday(epochMillis: Long): Boolean {
        val z = zone()
        val target = Instant.ofEpochMilli(epochMillis).atZone(z).toLocalDate()
        return target == LocalDate.now(z)
    }

    /** 周标签，如 "12月7日 - 12月13日" */
    fun label(weekStartMillis: Long): String {
        val monday = Instant.ofEpochMilli(start(weekStartMillis)).atZone(zone()).toLocalDate()
        val sunday = monday.plusDays(6)
        return "${monday.format(dayFormatter)} - ${sunday.format(dayFormatter)}"
    }

    /** 文件名日期标签，如 "20261207" */
    fun fileLabel(weekStartMillis: Long): String {
        val monday = Instant.ofEpochMilli(start(weekStartMillis)).atZone(zone()).toLocalDate()
        return monday.format(fileDateFormatter)
    }

    /** 短日期时间，如 "12月9日 14:30" */
    fun shortLabel(epochMillis: Long): String {
        return Instant.ofEpochMilli(epochMillis).atZone(zone()).format(shortDateTimeFormatter)
    }

    /** 日期标签，如 "12月9日" */
    fun dayLabel(epochMillis: Long = System.currentTimeMillis()): String {
        return Instant.ofEpochMilli(epochMillis).atZone(zone()).format(dayFormatter)
    }
}
