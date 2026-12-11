package com.example.xueqing.ui.reports

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.xueqing.data.AppDao
import com.example.xueqing.data.StudentEntity
import com.example.xueqing.data.SubmissionEntity
import com.example.xueqing.data.needsGrading
import com.example.xueqing.data.period
import com.example.xueqing.data.sortedForClass
import com.example.xueqing.model.AppConfig
import com.example.xueqing.model.PeriodPreset
import com.example.xueqing.model.SummaryPeriod
import com.example.xueqing.service.AnalysisCoordinator
import com.example.xueqing.service.ReportGenerator
import com.example.xueqing.ui.components.AIStar
import com.example.xueqing.ui.components.BarRow
import com.example.xueqing.ui.components.CardHeader
import com.example.xueqing.ui.components.ClassMenu
import com.example.xueqing.ui.components.EmptyStateView
import com.example.xueqing.ui.components.ErrorAlertDialog
import com.example.xueqing.ui.components.FlatIcons
import com.example.xueqing.ui.components.GradientButton
import com.example.xueqing.ui.components.Hue
import com.example.xueqing.ui.components.PlainCard
import com.example.xueqing.ui.components.SpectrumMiniBars
import com.example.xueqing.ui.components.StarryHeroCard
import com.example.xueqing.ui.components.StudentAvatar
import com.example.xueqing.ui.components.TagChip
import com.example.xueqing.ui.components.percentText
import com.example.xueqing.ui.theme.LocalXueQingColors
import com.example.xueqing.ui.theme.XueQingTokens
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val Muted = Color(0xFF94A3B8)

/**
 * 「学情」页（与 iOS 版一致）：自定义时间段、全班概况与走势、高频错误、每个学生的学情总结状态。
 */
@Composable
fun ReportsHomeScreen(dao: AppDao, onOpenReport: (Long) -> Unit) {
    val ext = LocalXueQingColors.current
    val scope = rememberCoroutineScope()
    val classes by dao.observeAllClasses().collectAsState(initial = emptyList())
    val allStudents by dao.observeAllStudents().collectAsState(initial = emptyList())
    val allSubmissions by dao.observeAllSubmissions().collectAsState(initial = emptyList())
    val allReports by dao.observeAllReports().collectAsState(initial = emptyList())
    val selectedClassId by AppConfig.selectedClassFlow.collectAsState()
    val preset by AppConfig.summaryPresetFlow.collectAsState()
    val customRange by AppConfig.customRangeFlow.collectAsState()

    var editingCustom by remember { mutableStateOf(false) }
    val generatingIds = remember { mutableStateListOf<Long>() }
    var batchRunning by remember { mutableStateOf(false) }
    var batchDone by remember { mutableIntStateOf(0) }
    var batchTotal by remember { mutableIntStateOf(0) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val group = classes.firstOrNull { it.id == selectedClassId } ?: classes.firstOrNull()
    val students = remember(allStudents, group) { allStudents.filter { it.classGroupId == group?.id }.sortedForClass() }
    val subsByStudent = remember(allSubmissions) { allSubmissions.groupBy { it.studentId } }
    val period = remember(preset, customRange) { preset.period(customRange.first, customRange.second) }
    val reportFor: (StudentEntity) -> com.example.xueqing.data.WeeklyReportEntity? = { s ->
        allReports.firstOrNull { it.studentId == s.id && it.period == period }
    }
    fun periodSubs(p: SummaryPeriod): List<SubmissionEntity> =
        students.flatMap { ReportGenerator.filterSubmissions(subsByStudent[it.id].orEmpty(), p) }

    val pending = students.filter { reportFor(it) == null && ReportGenerator.filterSubmissions(subsByStudent[it.id].orEmpty(), period).isNotEmpty() }

    suspend fun generate(student: StudentEntity): String? {
        generatingIds.add(student.id)
        return try {
            ReportGenerator.generate(student, period, dao)
            null
        } catch (e: Exception) {
            "${student.name}：${e.message ?: "生成失败"}"
        } finally {
            generatingIds.remove(student.id)
        }
    }

    Column(Modifier.fillMaxSize().background(ext.pageBackground).statusBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("学情总结", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = ext.textPrimary)
            Spacer(Modifier.width(10.dp))
            SpectrumMiniBars()
            Spacer(Modifier.weight(1f))
            ClassMenu(classes, selectedClassId, onSelect = { AppConfig.selectedClassId = it })
        }

        if (group == null) {
            EmptyStateView(icon = FlatIcons.Reports, title = "暂无班级", description = "先到「学生」页添加班级")
            return@Column
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 主卡片：时间段 + 走势
            item {
                val subs = periodSubs(period)
                val stats = ReportGenerator.stats(subs)
                val before = ReportGenerator.stats(periodSubs(period.previous))
                var change = "之前无数据"
                var changeColor = Muted
                val now = stats.accuracy
                val old = before.accuracy
                if (now != null && old != null) {
                    val diff = ((now - old) * 100).roundToInt()
                    change = if (diff == 0) "与之前持平" else "较之前 ${if (diff > 0) "+" else ""}$diff%"
                    changeColor = when {
                        diff > 0 -> Color(0xFF7DD3FC)
                        diff < 0 -> Color(0xFFFDA4AF)
                        else -> Muted
                    }
                }
                val bars = buckets(period, subs)
                val best = bars.mapNotNull { it.second }.maxOrNull()

                StarryHeroCard(contentPadding = PaddingValues(16.dp)) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PeriodPreset.entries.forEach { item ->
                            val selected = item == preset
                            Text(
                                item.label,
                                color = if (selected) Color.White else Color(0xFFCBD5E1),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (selected) Hue.action else Brush.linearGradient(listOf(Color(0x1AFFFFFF), Color(0x1AFFFFFF))))
                                    .clickable {
                                        if (item == PeriodPreset.CUSTOM) editingCustom = true else AppConfig.summaryPreset = item
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(period.label, color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                            Text("共 ${period.dayCount} 天 · 对比之前 ${period.dayCount} 天", color = Muted, style = MaterialTheme.typography.labelMedium)
                        }
                        if (preset == PeriodPreset.CUSTOM) {
                            Text(
                                "修改",
                                color = Color(0xFFA5B4FC),
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clip(CircleShape).clickable { editingCustom = true }.padding(8.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("平均正确率", color = Muted, style = MaterialTheme.typography.labelMedium)
                        Text(stats.accuracyText, color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelMedium)
                        Text("·", color = Muted, style = MaterialTheme.typography.labelMedium)
                        Text(change, color = changeColor, style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.weight(1f))
                        Text("${stats.submissionCount} 份作业", color = Muted, style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(Modifier.height(14.dp))
                    if (bars.all { it.second == null }) {
                        Box(Modifier.fillMaxWidth().heightIn(min = 60.dp), contentAlignment = Alignment.Center) {
                            Text("这段时间还没有已批改的作业", color = Muted, style = MaterialTheme.typography.bodySmall)
                        }
                    } else {
                        Row(Modifier.fillMaxWidth().height(140.dp), verticalAlignment = Alignment.Bottom) {
                            bars.forEach { (label, value) ->
                                DayBar(label, value, isBest = value != null && value == best, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // 未批改提示
            item {
                val ungraded = students.flatMap { s -> subsByStudent[s.id].orEmpty().filter { it.needsGrading && period.contains(it.date) } }
                if (ungraded.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(ext.cardBackground)
                            .border(1.dp, XueQingTokens.StarlightGold.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AIStar(size = 22.dp)
                        Column(Modifier.weight(1f)) {
                            Text("还有 ${ungraded.size} 份未批改", fontWeight = FontWeight.Bold, color = ext.textPrimary, style = MaterialTheme.typography.bodyMedium)
                            Text("学情总结只统计已批改的作业", color = ext.textSecondary, style = MaterialTheme.typography.labelMedium)
                        }
                        Text(
                            "AI 批改",
                            color = Color(0xFF1C1917),
                            fontWeight = FontWeight.Black,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(XueQingTokens.StarlightGold)
                                .clickable { AnalysisCoordinator.enqueueAll(ungraded) }
                                .padding(horizontal = 14.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            // 高频错误
            item {
                val stats = ReportGenerator.stats(periodSubs(period))
                if (stats.errorTypeCounts.isNotEmpty()) {
                    val top = stats.errorTypeCounts.take(5)
                    val maxCount = top.first().second
                    PlainCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            CardHeader("全班高频错误")
                            top.forEach { (name, count) -> BarRow(name, count, maxCount, Hue.brushForErrorType(name)) }
                            if (stats.pointCounts.isNotEmpty()) {
                                HorizontalDivider(color = ext.subtleBorder)
                                Text(
                                    "共性薄弱点：" + stats.pointCounts.take(3).joinToString("、") { it.first },
                                    color = ext.textSecondary,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }

            // 每个学生
            item {
                PlainCard(padding = 0.dp) {
                    Box(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                        CardHeader("学生学情总结", "已生成 ${students.count { reportFor(it) != null }} / ${students.size}")
                    }
                    students.forEach { student ->
                        HorizontalDivider(color = ext.subtleBorder, modifier = Modifier.padding(start = 14.dp))
                        val subs = ReportGenerator.filterSubmissions(subsByStudent[student.id].orEmpty(), period)
                        val stats = ReportGenerator.stats(subs)
                        val report = reportFor(student)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable(enabled = report != null) { report?.let { onOpenReport(it.id) } }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StudentAvatar(name = student.name, seed = student.id, size = 30.dp)
                            Text(student.name, color = ext.textPrimary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            when {
                                report != null -> {
                                    Text(percentText(report.accuracy), fontFamily = FontFamily.Monospace,
                                        color = if (report.accuracy < 0.6) Hue.coral else ext.textSecondary, style = MaterialTheme.typography.bodyMedium)
                                    TagChip("已生成", Hue.sky)
                                    Icon(Icons.Filled.ChevronRight, null, tint = ext.textSecondary.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
                                }
                                subs.isEmpty() -> TagChip("无已批改作业", Hue.neutral)
                                else -> {
                                    Text(stats.accuracyText, fontFamily = FontFamily.Monospace,
                                        color = if ((stats.accuracy ?: 1.0) < 0.6) Hue.coral else ext.textSecondary, style = MaterialTheme.typography.bodyMedium)
                                    if (generatingIds.contains(student.id)) {
                                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                    } else {
                                        TagChip(
                                            "生成",
                                            Hue.indigo,
                                            icon = Icons.Filled.AutoAwesome,
                                            modifier = Modifier.clip(CircleShape).clickable(enabled = !batchRunning) {
                                                scope.launch { generate(student)?.let { errorText = it } }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 一键生成
        val title = when {
            batchRunning -> "正在生成 $batchDone/$batchTotal…"
            pending.isEmpty() -> "没有需要生成的总结"
            else -> "为全班生成学情总结（${pending.size} 人）"
        }
        Box(Modifier.background(ext.cardBackground).padding(horizontal = 16.dp, vertical = 8.dp)) {
            GradientButton(
                text = title,
                enabled = !batchRunning && pending.isNotEmpty(),
                leading = {
                    if (batchRunning) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    else AIStar(size = 16.dp)
                },
                onClick = {
                    val list = pending
                    if (list.isEmpty()) return@GradientButton
                    batchRunning = true
                    batchDone = 0
                    batchTotal = list.size
                    scope.launch {
                        val failures = mutableListOf<String>()
                        for (s in list) {
                            generate(s)?.let { failures.add(it) }
                            batchDone += 1
                        }
                        batchRunning = false
                        if (failures.isNotEmpty()) errorText = failures.joinToString("\n")
                    }
                }
            )
        }
    }

    if (editingCustom) {
        CustomPeriodDialog(
            initial = if (preset == PeriodPreset.CUSTOM) customRange else period.firstDate to minOf(period.lastDate, LocalDate.now()),
            onDismiss = { editingCustom = false },
            onConfirm = { a, b ->
                AppConfig.setCustomRange(a, b)
                AppConfig.summaryPreset = PeriodPreset.CUSTOM
                editingCustom = false
            }
        )
    }

    ErrorAlertDialog(errorText = errorText, onDismiss = { errorText = null })
}

/** 把时间段切成若干根柱子：7 天以内按天，更长按若干天一组（最多 8 根） */
private fun buckets(period: SummaryPeriod, subs: List<SubmissionEntity>): List<Pair<String, Double?>> {
    val days = period.dayCount
    val count = if (days <= 7) days else min(8, ceil(days / 7.0).toInt())
    val size = ceil(days.toDouble() / max(count, 1)).toInt()
    val f = DateTimeFormatter.ofPattern(if (days <= 7) "EEEEE" else "M/d", Locale.CHINA)
    val result = mutableListOf<Pair<String, Double?>>()
    var i = 0
    while (i < days) {
        val s = SummaryPeriod.of(period.firstDate.plusDays(i.toLong()), period.firstDate.plusDays((min(i + size, days) - 1).toLong()))
        val list = subs.filter { s.contains(it.date) }
        val total = list.sumOf { it.totalCount }
        val correct = list.sumOf { it.correctCount }
        result.add(s.firstDate.format(f) to if (total > 0) correct.toDouble() / total else null)
        i += size
    }
    return result
}

@Composable
private fun DayBar(label: String, value: Double?, isBest: Boolean, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (isBest) AIStar(size = 13.dp)
        Text(value?.let { percentText(it) } ?: "-", color = Color.White, fontWeight = FontWeight.Black,
            style = MaterialTheme.typography.labelSmall, maxLines = 1)
        Box(
            Modifier
                .width(22.dp)
                .height((8 + 70 * max(0.0, (value ?: 0.0) - 0.4) / 0.6).dp)
                .clip(CircleShape)
                .background(value?.let { Hue.brushForAccuracy(it) } ?: Brush.linearGradient(listOf(Color(0x1FFFFFFF), Color(0x1FFFFFFF))))
        )
        Text(label, color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

/** 自定义时间段：分别选开始、结束日期，或一键选最近 N 天 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomPeriodDialog(initial: Pair<LocalDate, LocalDate>, onDismiss: () -> Unit, onConfirm: (LocalDate, LocalDate) -> Unit) {
    val today = LocalDate.now()
    var start by remember { mutableStateOf(initial.first) }
    var end by remember { mutableStateOf(minOf(initial.second, today)) }
    var picking by remember { mutableStateOf<String?>(null) }
    val f = DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.CHINA)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("自定义时间段", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DateRow("开始", start.format(f)) { picking = "start" }
                DateRow("结束", end.format(f)) { picking = "end" }
                Text("共 ${SummaryPeriod.of(start, end).dayCount} 天。总结只统计这段时间里已批改的作业。", style = MaterialTheme.typography.labelMedium)
                Text("快速选择", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(7, 14, 30, 60, 90).forEach { days ->
                        TextButton(onClick = { end = today; start = today.minusDays((days - 1).toLong()) }) { Text("最近 $days 天") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(start, end) }) { Text("确定", fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )

    picking?.let { which ->
        val initialDate = if (which == "start") start else end
        val min = if (which == "end") start else LocalDate.of(2010, 1, 1)
        val state = rememberDatePickerState(
            initialSelectedDateMillis = initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    val d = Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()
                    return !d.isAfter(today) && !d.isBefore(min)
                }
            }
        )
        DatePickerDialog(
            onDismissRequest = { picking = null },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        val d = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                        if (which == "start") {
                            start = d
                            if (end.isBefore(d)) end = d
                        } else end = d
                    }
                    picking = null
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { picking = null }) { Text("取消") } }
        ) { DatePicker(state = state) }
    }
}

@Composable
private fun DateRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Text(value, color = Hue.accentText, fontWeight = FontWeight.SemiBold)
    }
}
