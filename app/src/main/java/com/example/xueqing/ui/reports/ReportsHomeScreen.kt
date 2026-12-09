package com.example.xueqing.ui.reports

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.xueqing.data.AppDao
import com.example.xueqing.data.StudentEntity
import com.example.xueqing.data.needsGrading
import com.example.xueqing.data.sortedForClass
import com.example.xueqing.model.Week
import com.example.xueqing.service.AnalysisCoordinator
import com.example.xueqing.service.ReportGenerator
import com.example.xueqing.ui.components.DropdownSelector
import com.example.xueqing.ui.components.EmptyStateView
import com.example.xueqing.ui.components.ErrorAlertDialog
import com.example.xueqing.ui.components.StatTile
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * 「周报告」主页：按班级与按周切换查看全班概况、一键批改本周未批改作业、单个或全班批量生成学情周报。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsHomeScreen(
    dao: AppDao,
    onOpenReport: (reportId: Long) -> Unit
) {
    val scope = rememberCoroutineScope()
    val classes by dao.observeAllClasses().collectAsState(initial = emptyList())
    val allStudents by dao.observeAllStudents().collectAsState(initial = emptyList())
    val allSubmissions by dao.observeAllSubmissions().collectAsState(initial = emptyList())
    val allReports by dao.observeAllReports().collectAsState(initial = emptyList())

    var selectedClassId by rememberSaveable { mutableStateOf<Long?>(null) }
    var weekStart by rememberSaveable { mutableLongStateOf(Week.start()) }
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
    val classStats = remember(classGradedWeekSubs) {
        ReportGenerator.stats(classGradedWeekSubs)
    }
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
                    val count = classGradedWeekSubs.count { it.studentId == student.id }
                    if (count == 0) continue
                    if (!generatingIds.contains(student.id)) generatingIds.add(student.id)
                    try {
                        ReportGenerator.generate(student, weekStart, dao)
                    } catch (e: Exception) {
                        failures.add("${student.name}：${e.message ?: "生成失败"}")
                    } finally {
                        generatingIds.remove(student.id)
                    }
                }
                if (failures.isNotEmpty()) {
                    errorText = failures.joinToString("\n")
                }
            } finally {
                batchRunning = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("周报告", fontWeight = FontWeight.Bold) })
        }
    ) { innerPadding ->
        if (classes.isEmpty()) {
            EmptyStateView(
                icon = Icons.Default.Description,
                title = "暂无班级",
                description = "先到「学生」页添加班级",
                modifier = Modifier.padding(innerPadding)
            )
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. 班级与周选择
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    tonalElevation = 1.dp
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DropdownSelector(
                            label = "班级",
                            options = classes,
                            selected = selectedClass,
                            optionLabel = { it.name },
                            onSelect = { selectedClassId = it.id }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { weekStart = Week.shift(weekStart, -1) }) {
                                Icon(Icons.Default.ChevronLeft, contentDescription = "上一周")
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            Text(
                                text = Week.label(weekStart),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            IconButton(
                                onClick = { weekStart = Week.shift(weekStart, 1) },
                                enabled = weekStart < Week.start()
                            ) {
                                Icon(Icons.Default.ChevronRight, contentDescription = "下一周")
                            }
                        }
                    }
                }
            }

            if (selectedClass != null) {
                // 2. 全班概况
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        tonalElevation = 1.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "全班概况",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                StatTile(
                                    title = "已批改作业",
                                    value = "${classStats.submissionCount}",
                                    modifier = Modifier.weight(1f)
                                )
                                StatTile(
                                    title = "平均正确率",
                                    value = classStats.accuracyText,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (classStats.errorTypeCounts.isNotEmpty()) {
                                HorizontalDivider()
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = "高频错误",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = classStats.errorTypeCounts.take(3)
                                            .joinToString(" ") { "${it.first}×${it.second}" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            if (classStats.pointCounts.isNotEmpty()) {
                                HorizontalDivider()
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = "共性薄弱点",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = classStats.pointCounts.take(3).joinToString("、") { it.first },
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. 本周未批改提示与全班批量生成按钮
                if (ungradedWeekSubs.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledTonalButton(
                                onClick = { AnalysisCoordinator.enqueueAll(ungradedWeekSubs) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("AI 批改本周未批改的（${ungradedWeekSubs.size} 份）")
                            }
                            Text(
                                text = "周报只统计已批改的作业。也可以进入单份作业手动录入结果。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }
                }

                item {
                    Button(
                        onClick = { generateBatchForClass() },
                        enabled = !batchRunning && classStats.submissionCount > 0,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (batchRunning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("正在逐个生成…")
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("为全班生成报告")
                        }
                    }
                }

                // 4. 学生周报列表
                if (studentsInClass.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "学生",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                tonalElevation = 1.dp
                            ) {
                                Column {
                                    studentsInClass.forEachIndexed { idx, student ->
                                        val gradedCount = classGradedWeekSubs.count { it.studentId == student.id }
                                        val report = allReports.firstOrNull {
                                            it.studentId == student.id && Week.isSameWeek(it.weekStart, weekStart)
                                        }
                                        val isGenerating = generatingIds.contains(student.id)

                                        if (report != null) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { onOpenReport(report.id) }
                                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = student.name,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = FontWeight.Medium,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = String.format(Locale.CHINA, "%.0f%%", report.accuracy * 100.0),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Icon(
                                                    imageVector = Icons.Default.Description,
                                                    contentDescription = "已生成周报",
                                                    tint = Color(0xFF16A34A),
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        } else {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = student.name,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = FontWeight.Medium,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = "$gradedCount 份已批改",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                if (isGenerating) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(20.dp),
                                                        strokeWidth = 2.dp
                                                    )
                                                } else {
                                                    TextButton(
                                                        onClick = { generateSingle(student) },
                                                        enabled = gradedCount > 0
                                                    ) {
                                                        Text("生成")
                                                    }
                                                }
                                            }
                                        }

                                        if (idx < studentsInClass.lastIndex) {
                                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    ErrorAlertDialog(errorText = errorText, onDismiss = { errorText = null })
}
