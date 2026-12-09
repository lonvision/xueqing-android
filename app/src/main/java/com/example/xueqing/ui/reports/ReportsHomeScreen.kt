package com.example.xueqing.ui.reports

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.xueqing.data.AppDao
import com.example.xueqing.data.StudentEntity
import com.example.xueqing.data.needsGrading
import com.example.xueqing.data.sortedForClass
import com.example.xueqing.model.Week
import com.example.xueqing.service.AnalysisCoordinator
import com.example.xueqing.service.ReportGenerator
import com.example.xueqing.ui.components.AiGradientButton
import com.example.xueqing.ui.components.EmptyStateView
import com.example.xueqing.ui.components.ErrorAlertDialog
import com.example.xueqing.ui.components.FlatIcons
import com.example.xueqing.ui.components.SpectrumMiniBars
import com.example.xueqing.ui.components.StarryHeroCard
import com.example.xueqing.ui.components.StatTile
import com.example.xueqing.ui.components.StudentAvatar
import com.example.xueqing.ui.components.XueQingCard
import com.example.xueqing.ui.theme.LocalXueQingColors
import com.example.xueqing.ui.theme.XueQingTokens
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * 「周报告」主页（暗夜星卷视觉版）：周切换、三阶色全班总览卡、AI 批量生成与学生周报列表。
 */
@Composable
fun ReportsHomeScreen(
    dao: AppDao,
    onOpenReport: (reportId: Long) -> Unit
) {
    val ext = LocalXueQingColors.current
    val scope = rememberCoroutineScope()
    val classes by dao.observeAllClasses().collectAsState(initial = emptyList())
    val allStudents by dao.observeAllStudents().collectAsState(initial = emptyList())
    val allSubmissions by dao.observeAllSubmissions().collectAsState(initial = emptyList())
    val allReports by dao.observeAllReports().collectAsState(initial = emptyList())

    var selectedClassId by rememberSaveable { mutableStateOf<Long?>(null) }
    var weekStart by rememberSaveable { mutableLongStateOf(Week.start()) }
    var classMenuOpen by remember { mutableStateOf(false) }
    val generatingIds = remember { mutableStateListOf<Long>() }
    var batchRunning by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(classes) {
        if (selectedClassId == null || classes.none { it.id == selectedClassId }) {
            selectedClassId = classes.firstOrNull()?.id
        }
    }

    val selectedClass = classes.firstOrNull { it.id == selectedClassId } ?: classes.firstOrNull()
    val studentsInClass = remember(allStudents, selectedClass) {
        selectedClass?.let { group ->
            allStudents.filter { it.classGroupId == group.id }.sortedForClass()
        }.orEmpty()
    }
    val studentIdSet = remember(studentsInClass) { studentsInClass.map { it.id }.toSet() }
    val classGradedWeekSubs = remember(allSubmissions, studentIdSet, weekStart) {
        ReportGenerator.filterSubmissions(
            allSubmissions.filter { studentIdSet.contains(it.studentId) },
            weekStart
        )
    }
    val classStats = remember(classGradedWeekSubs) { ReportGenerator.stats(classGradedWeekSubs) }
    val ungradedWeekSubs = remember(allSubmissions, studentIdSet, weekStart) {
        allSubmissions.filter {
            studentIdSet.contains(it.studentId) && it.needsGrading && Week.contains(it.date, weekStart)
        }
    }

    fun generateSingle(student: StudentEntity) {
        if (generatingIds.contains(student.id)) return
        generatingIds.add(student.id)
        scope.launch {
            try {
                ReportGenerator.generate(student, weekStart, dao)
            } catch (e: Exception) {
                errorText = "${student.name}：${e.message ?: "生成失败"}"
            } finally {
                generatingIds.remove(student.id)
            }
        }
    }

    fun generateBatchForClass() {
        if (batchRunning) return
        batchRunning = true
        scope.launch {
            val failures = mutableListOf<String>()
            try {
                for (student in studentsInClass) {
                    if (classGradedWeekSubs.none { it.studentId == student.id }) continue
                    if (!generatingIds.contains(student.id)) generatingIds.add(student.id)
                    try {
                        ReportGenerator.generate(student, weekStart, dao)
                    } catch (e: Exception) {
                        failures.add("${student.name}：${e.message ?: "生成失败"}")
                    } finally {
                        generatingIds.remove(student.id)
                    }
                }
                if (failures.isNotEmpty()) errorText = failures.joinToString("\n")
            } finally {
                batchRunning = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.pageBackground)
            .statusBarsPadding()
    ) {
        // 顶部大标题 + 班级胶囊
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "周报告",
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ext.textPrimary,
                modifier = Modifier.weight(1f)
            )
            if (selectedClass != null) {
                Box {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(ext.chipBackground)
                            .clickable { classMenuOpen = true }
                            .padding(start = 12.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = selectedClass.name,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = ext.chipContent
                        )
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = ext.chipContent)
                    }
                    DropdownMenu(expanded = classMenuOpen, onDismissRequest = { classMenuOpen = false }) {
                        classes.forEach { group ->
                            DropdownMenuItem(
                                text = { Text(group.name) },
                                onClick = {
                                    selectedClassId = group.id
                                    classMenuOpen = false
                                }
                            )
                        }
                    }
                }
            }
        }

        if (classes.isEmpty() || selectedClass == null) {
            EmptyStateView(
                icon = FlatIcons.Reports,
                title = "暂无班级",
                description = "先到「学生」页添加班级"
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. 周切换器
                item {
                    XueQingCard(contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { weekStart = Week.shift(weekStart, -1) }) {
                                Icon(Icons.Default.ChevronLeft, contentDescription = "上一周", tint = ext.textSecondary)
                            }
                            Text(
                                text = Week.label(weekStart) + if (weekStart >= Week.start()) "（本周）" else "",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = ext.textPrimary,
                                modifier = Modifier.weight(1f),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            IconButton(
                                onClick = { weekStart = Week.shift(weekStart, 1) },
                                enabled = weekStart < Week.start()
                            ) {
                                Icon(Icons.Default.ChevronRight, contentDescription = "下一周", tint = ext.textSecondary)
                            }
                        }
                    }
                }

                // 2. 三阶色全班学情总览卡
                item {
                    StarryHeroCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "全班学情总览",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFFC7D2FE),
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            SpectrumMiniBars()
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StatTile(
                                title = "已批改作业",
                                value = "${classStats.submissionCount} 份",
                                darkTranslucent = true,
                                modifier = Modifier.weight(1f)
                            )
                            StatTile(
                                title = "平均正确率",
                                value = classStats.accuracyText,
                                darkTranslucent = true,
                                highlightValueColor = XueQingTokens.StarlightGold,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (classStats.errorTypeCounts.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("高频错误", style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                                classStats.errorTypeCounts.take(3).forEachIndexed { i, pair ->
                                    val tint = if (i == 0) Color(0xFFFB7185) else Color(0xFFFBBF24)
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(tint.copy(alpha = 0.22f))
                                            .padding(horizontal = 7.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "${pair.first}×${pair.second}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFFDE2E7)
                                        )
                                    }
                                }
                            }
                        }
                        if (classStats.pointCounts.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "共性薄弱：" + classStats.pointCounts.take(3).joinToString("、") { it.first },
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFE2E8F0)
                            )
                        }
                    }
                }

                // 3. 本周未批改提示 + 全班生成
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (ungradedWeekSubs.isNotEmpty()) {
                            XueQingCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "本周还有 ${ungradedWeekSubs.size} 份未批改（周报只统计已批改）",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.textSecondary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "AI 批改",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = ext.chipContent,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { AnalysisCoordinator.enqueueAll(ungradedWeekSubs) }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        AiGradientButton(
                            onClick = { generateBatchForClass() },
                            enabled = !batchRunning && classStats.submissionCount > 0
                        ) {
                            if (batchRunning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                            } else {
                                Icon(
                                    imageVector = FlatIcons.Sparkle,
                                    contentDescription = null,
                                    tint = XueQingTokens.StarlightGold,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (batchRunning) "正在逐个生成…" else "为全班生成周报（支持导出 PDF）",
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // 4. 学生周报列表
                if (studentsInClass.isNotEmpty()) {
                    item {
                        XueQingCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                            studentsInClass.forEachIndexed { idx, student ->
                                val gradedCount = classGradedWeekSubs.count { it.studentId == student.id }
                                val report = allReports.firstOrNull {
                                    it.studentId == student.id && Week.isSameWeek(it.weekStart, weekStart)
                                }
                                val isGenerating = generatingIds.contains(student.id)

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = report != null) { report?.let { onOpenReport(it.id) } }
                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StudentAvatar(name = student.name, seed = student.id, size = 34.dp)
                                    Spacer(modifier = Modifier.width(11.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = student.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = ext.textPrimary
                                        )
                                        Text(
                                            text = if (report != null) "本周 $gradedCount 份作业 · 已生成周报" else "本周 $gradedCount 份已批改",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ext.textSecondary
                                        )
                                    }

                                    when {
                                        report != null -> {
                                            Text(
                                                text = String.format(Locale.CHINA, "%.0f%%", report.accuracy * 100.0),
                                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                                fontWeight = FontWeight.ExtraBold,
                                                color = XueQingTokens.EmeraldGreen
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(ext.chipBackground)
                                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    "PDF ↗",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = ext.chipContent
                                                )
                                            }
                                        }
                                        isGenerating -> CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp
                                        )
                                        else -> {
                                            val enabled = gradedCount > 0
                                            Row(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(9.dp))
                                                    .background(
                                                        if (enabled) XueQingTokens.NebulaIndigo
                                                        else ext.cardAltBackground
                                                    )
                                                    .clickable(enabled = enabled) { generateSingle(student) }
                                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = FlatIcons.Sparkle,
                                                    contentDescription = null,
                                                    tint = if (enabled) Color.White else ext.textSecondary,
                                                    modifier = Modifier.size(11.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    "生成",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (enabled) Color.White else ext.textSecondary
                                                )
                                            }
                                        }
                                    }
                                }
                                if (idx < studentsInClass.lastIndex) {
                                    HorizontalDivider(color = ext.subtleBorder, modifier = Modifier.padding(horizontal = 14.dp))
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(8.dp)) }
            }
        }
    }

    ErrorAlertDialog(errorText = errorText, onDismiss = { errorText = null })
}
