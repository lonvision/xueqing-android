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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.AddPhotoAlternate
import android.net.Uri
import com.example.xueqing.data.period
import com.example.xueqing.model.AppConfig
import com.example.xueqing.model.PeriodPreset
import com.example.xueqing.ui.capture.PhotoImportDialog
import com.example.xueqing.ui.components.Hue

/**
 * 学生详情页：所选时间段的学情卡、AI 一键生成学情总结、从相册导入作业、历史总结与作业记录。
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

    // 和「学情」页共用的时间段
    val preset by AppConfig.summaryPresetFlow.collectAsState()
    val customRange by AppConfig.customRangeFlow.collectAsState()
    val period = remember(preset, customRange) { preset.period(customRange.first, customRange.second) }
    val periodTitle = if (preset == PeriodPreset.CUSTOM) period.label else "${preset.label} · ${period.label}"
    val thisWeekStats = remember(submissions, period) {
        ReportGenerator.stats(ReportGenerator.filterSubmissions(submissions, period))
    }
    val hasReport = reports.any { it.period == period }
    var importUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(30)) { uris ->
        if (uris.isNotEmpty()) importUris = uris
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
                            text = periodTitle,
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
                            title = "正确率",
                            value = thisWeekStats.accuracyText,
                            darkTranslucent = true,
                            highlightValueColor = XueQingTokens.StarlightGold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("时间段在「学情」页切换", style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                    Spacer(modifier = Modifier.height(10.dp))
                    AiGradientButton(
                        onClick = {
                            val s = student ?: return@AiGradientButton
                            generating = true
                            scope.launch {
                                try {
                                    ReportGenerator.generate(s, period, dao)
                                } catch (e: Exception) {
                                    errorText = e.message ?: "生成学情总结失败"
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
                            Text(if (hasReport) "重新生成学情总结" else "生成学情总结", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (reports.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "历史学情总结",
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
                                        text = report.period.label,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = ext.textPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = String.format(Locale.CHINA, "%.0f%%", report.accuracy * 100.0),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                        fontWeight = FontWeight.Bold,
                                        color = Hue.sky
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
                XueQingCard(
                    modifier = Modifier.clickable {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = Hue.sky)
                        Column {
                            Text("从相册导入作业", fontWeight = FontWeight.Bold, color = ext.textPrimary, style = MaterialTheme.typography.bodyMedium)
                            Text("自动识别拍摄日期和科目，同一天的照片合成一份", color = ext.textSecondary, style = MaterialTheme.typography.labelMedium)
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

    val importStudent = student
    if (importUris.isNotEmpty() && importStudent != null) {
        PhotoImportDialog(
            dao = dao,
            student = importStudent,
            uris = importUris,
            onDismiss = { importUris = emptyList() }
        )
    }

    ErrorAlertDialog(errorText = errorText, onDismiss = { errorText = null })
}
