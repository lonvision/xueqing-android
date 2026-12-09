package com.example.xueqing.ui.students

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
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
import com.example.xueqing.ui.components.AiGradientButton
import com.example.xueqing.ui.components.ErrorAlertDialog
import com.example.xueqing.ui.components.FlatIcons
import com.example.xueqing.ui.components.SpectrumMiniBars
import com.example.xueqing.ui.components.StarryHeroCard
import com.example.xueqing.ui.components.StatTile
import com.example.xueqing.ui.components.SubmissionRowItem
import com.example.xueqing.ui.components.XueQingCard
import com.example.xueqing.ui.theme.LocalXueQingColors
import com.example.xueqing.ui.theme.XueQingTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * 学生详情页（暗夜星卷视觉版）：本周学情卡片、一键生成本周报告、历史报告与作业记录。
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
    val ext = LocalXueQingColors.current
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
        containerColor = ext.pageBackground,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ext.pageBackground),
                title = { Text(student?.name ?: "学生详情", fontWeight = FontWeight.ExtraBold) },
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                StarryHeroCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "本周学情",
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
                            value = "${thisWeekStats.submissionCount} 份",
                            darkTranslucent = true,
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            title = "本周正确率",
                            value = thisWeekStats.accuracyText,
                            darkTranslucent = true,
                            highlightValueColor = XueQingTokens.StarlightGold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    AiGradientButton(
                        onClick = {
                            val s = student ?: return@AiGradientButton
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
                        enabled = !generating && student != null
                    ) {
                        if (generating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("正在生成…", color = Color.White, fontWeight = FontWeight.Bold)
                        } else {
                            Icon(
                                imageVector = FlatIcons.Sparkle,
                                contentDescription = null,
                                tint = XueQingTokens.StarlightGold,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("生成本周学情报告", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (reports.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "历史报告",
                            style = MaterialTheme.typography.labelLarge,
                            color = ext.textSecondary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        XueQingCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                            reports.forEachIndexed { index, report ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenReport(report.id) }
                                        .padding(horizontal = 16.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = Week.label(report.weekStart),
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = ext.textPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = String.format(Locale.CHINA, "%.0f%%", report.accuracy * 100.0),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                        fontWeight = FontWeight.Bold,
                                        color = XueQingTokens.EmeraldGreen
                                    )
                                }
                                if (index < reports.lastIndex) {
                                    HorizontalDivider(
                                        color = ext.subtleBorder,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "作业记录",
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.textSecondary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    val ungraded = submissions.filter { it.needsGrading }
                    if (ungraded.isNotEmpty()) {
                        AiGradientButton(onClick = { AnalysisCoordinator.enqueueAll(ungraded) }) {
                            Icon(
                                imageVector = FlatIcons.Sparkle,
                                contentDescription = null,
                                tint = XueQingTokens.StarlightGold,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "AI 批改未批改的（${ungraded.size} 份）",
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (submissions.isEmpty()) {
                        Text(
                            text = "暂无作业记录",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.textSecondary,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                        )
                    } else {
                        XueQingCard(contentPadding = PaddingValues(vertical = 4.dp)) {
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
                                            tint = ext.textSecondary
                                        )
                                    }
                                }
                                if (idx < submissions.lastIndex) {
                                    HorizontalDivider(
                                        color = ext.subtleBorder,
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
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
            title = { Text("删除这份作业？", fontWeight = FontWeight.Bold) },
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
