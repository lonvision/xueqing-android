package com.example.xueqing.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * 学情总结的时间段 [start, end)，按天对齐（毫秒时间戳）。
 */
data class SummaryPeriod(val firstDate: LocalDate, val lastDate: LocalDate) {

    val start: Long get() = firstDate.atStartOfDay(zone()).toInstant().toEpochMilli()

    /** 不含当天：最后一天的第二天 0 点 */
    val end: Long get() = lastDate.plusDays(1).atStartOfDay(zone()).toInstant().toEpochMilli()

    val dayCount: Int get() = (ChronoUnit.DAYS.between(firstDate, lastDate) + 1).toInt().coerceAtLeast(1)

    fun contains(epochMillis: Long): Boolean = epochMillis in start until end

    /** 紧挨在前面、长度相同的时间段（用于对比） */
    val previous: SummaryPeriod
        get() = SummaryPeriod(firstDate.minusDays(dayCount.toLong()), firstDate.minusDays(1))

    /** 例如「12月8日 - 12月14日」；不是今年时带年份；只有一天时只写一天 */
    val label: String
        get() {
            val thisYear = LocalDate.now(zone()).year
            val showYear = firstDate.year != thisYear || lastDate.year != thisYear
            val f = DateTimeFormatter.ofPattern(if (showYear) "yyyy年M月d日" else "M月d日", Locale.CHINA)
            return if (dayCount == 1) firstDate.format(f) else "${firstDate.format(f)} - ${lastDate.format(f)}"
        }

    val fileLabel: String
        get() {
            val f = DateTimeFormatter.ofPattern("yyyyMMdd", Locale.CHINA)
            return if (dayCount == 1) firstDate.format(f) else "${firstDate.format(f)}-${lastDate.format(f)}"
        }

    companion object {
        private fun zone(): ZoneId = ZoneId.systemDefault()

        fun dateOf(epochMillis: Long): LocalDate = Instant.ofEpochMilli(epochMillis).atZone(zone()).toLocalDate()

        /** 第一天、最后一天都包含；顺序反了会自动调换 */
        fun of(a: LocalDate, b: LocalDate): SummaryPeriod = if (a <= b) SummaryPeriod(a, b) else SummaryPeriod(b, a)

        /** 用 [start, end) 毫秒时间戳构造；end 为空时按一周算（兼容旧的周报） */
        fun fromRange(start: Long, end: Long?): SummaryPeriod {
            val first = dateOf(start)
            val last = if (end != null && end > start) dateOf(end - 1) else first.plusDays(6)
            return of(first, last)
        }

        fun week(containing: Long): SummaryPeriod {
            val s = Week.start(containing)
            return fromRange(s, Week.end(s))
        }
    }
}

/** 常用时间段 */
enum class PeriodPreset(val raw: String, val label: String) {
    THIS_WEEK("thisWeek", "本周"),
    LAST_WEEK("lastWeek", "上周"),
    THIS_MONTH("thisMonth", "本月"),
    LAST_30("last30", "近 30 天"),
    CUSTOM("custom", "自定义");

    fun period(customStart: LocalDate, customEnd: LocalDate, today: LocalDate = LocalDate.now()): SummaryPeriod =
        when (this) {
            THIS_WEEK -> SummaryPeriod.week(System.currentTimeMillis())
            LAST_WEEK -> SummaryPeriod.week(System.currentTimeMillis() - 7L * 86_400_000L)
            THIS_MONTH -> SummaryPeriod.of(today.withDayOfMonth(1), today)
            LAST_30 -> SummaryPeriod.of(today.minusDays(29), today)
            CUSTOM -> SummaryPeriod.of(customStart, customEnd)
        }

    companion object {
        fun fromRaw(raw: String?): PeriodPreset = entries.firstOrNull { it.raw == raw } ?: THIS_WEEK
    }
}
