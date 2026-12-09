package com.example.xueqing.ui.students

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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.xueqing.data.AppDao
import com.example.xueqing.data.SubmissionEntity
import com.example.xueqing.data.imageFileNames
import com.example.xueqing.data.needsGrading
import com.example.xueqing.model.Week
import com.example.xueqing.service.AnalysisCoordinator
import com.example.xueqing.service.ImageStore
import com.example.xueqing.service.ReportGenerator
import com.example.xueqing.ui.components.ErrorAlertDialog
import com.example.xueqing.ui.components.StatTile
import com.example.xueqing.ui.components.SubmissionRowItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * 学生详情页：本周统计、一键生成本周周报、历史周报列表、作业记录管理。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentDetailScreen(
    dao: AppDao,
    studentId: Long,
    onBack: () -> Unit,
    onOpenSubmission: (submissionId: Long) -> Unit,
    onOpenReport: (reportId: Long) -> Unit
) {
    val scope = rememberCoroutineScope()
    val student by dao.observeStudentById(studentId).collectAsState(initial = null)
    val submissions by dao.observeSubmissionsByStudent(studentId).collectAsState(initial = emptyList())
    val reports by dao.observeReportsByStudent(studentId).collectAsState(initial = emptyList())

    var generating by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var deletingSubmission by remember { mutableStateOf<SubmissionEntity?>(null) }

    val thisWeekStart = remember { Week.start() }
    val thisWeekStats = remember(submissions, thisWeekStart) {
        ReportGenerator.stats(ReportGenerator.filterSubmissions(submissions, thisWeekStart))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(student?.name ?: "学生详情", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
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
                            text = "本周",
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
                                value = "${thisWeekStats.submissionCount}",
                                modifier = Modifier.weight(1f)
                            )
                            StatTile(
                                title = "正确率",
                                value = thisWeekStats.accuracyText,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Button(
                            onClick = {
                                val s = student ?: return@Button
                                generating = true
                                scope.launch {
                                    try {
                                        ReportGenerator.generate(s, Week.start(), dao)
                                    } catch (e: Exception) {
                                        errorText = e.message ?: "生成报告失败"
                                    } finally {
                                        generating = false
                                    }
                                }
                            },
                            enabled = !generating && student != null,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            if (generating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("正在生成…")
                            } else {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("生成本周报告")
                            }
                        }
                    }
                }
            }

            if (reports.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "历史报告",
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
                                reports.forEachIndexed { index, report ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenReport(report.id) }
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = Week.label(report.weekStart),
                                            style = MaterialTheme.typography.bodyLarge,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = String.format(Locale.CHINA, "%.0f%%", report.accuracy * 100.0),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (index < reports.lastIndex) {
                                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "作业记录",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    val ungraded = submissions.filter { it.needsGrading }
                    if (ungraded.isNotEmpty()) {
                        FilledTonalButton(
                            onClick = { AnalysisCoordinator.enqueueAll(ungraded) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("AI 批改未批改的（${ungraded.size} 份）")
                        }
                    }

                    if (submissions.isEmpty()) {
                        Text(
                            text = "暂无作业记录",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            tonalElevation = 1.dp
                        ) {
                            Column {
                                submissions.forEachIndexed { idx, sub ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            SubmissionRowItem(
                                                submission = sub,
                                                onClick = { onOpenSubmission(sub.id) }
                                            )
                                        }
                                        IconButton(onClick = { deletingSubmission = sub }) {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = "删除作业",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (idx < submissions.lastIndex) {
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

    deletingSubmission?.let { sub ->
        AlertDialog(
            onDismissRequest = { deletingSubmission = null },
            title = { Text("删除这份作业？") },
            text = { Text("${sub.subject} · ${sub.title} 的照片和批改结果将被删除。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val target = sub
                        deletingSubmission = null
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                ImageStore.delete(target.imageFileNames)
                                dao.deleteSubmission(target)
                            }
                        }
                    }
                ) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingSubmission = null }) { Text("取消") }
            }
        )
    }

    ErrorAlertDialog(errorText = errorText, onDismiss = { errorText = null })
}
