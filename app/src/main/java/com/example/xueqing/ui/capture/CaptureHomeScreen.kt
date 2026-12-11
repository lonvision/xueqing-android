package com.example.xueqing.ui.capture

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.xueqing.data.AppDao
import com.example.xueqing.data.SubmissionEntity
import com.example.xueqing.data.imageFileNames
import com.example.xueqing.data.isGrading
import com.example.xueqing.data.needsGrading
import com.example.xueqing.data.sortedForClass
import com.example.xueqing.data.status
import com.example.xueqing.model.AnalysisStatus
import com.example.xueqing.model.AppConfig
import com.example.xueqing.model.Week
import com.example.xueqing.service.AnalysisCoordinator
import com.example.xueqing.ui.components.AIStar
import com.example.xueqing.ui.components.CardHeader
import com.example.xueqing.ui.components.ClassMenu
import com.example.xueqing.ui.components.EmptyStateView
import com.example.xueqing.ui.components.FlatIcons
import com.example.xueqing.ui.components.GradientButton
import com.example.xueqing.ui.components.Hue
import com.example.xueqing.ui.components.PlainCard
import com.example.xueqing.ui.components.SelectChip
import com.example.xueqing.ui.components.SpectrumMiniBars
import com.example.xueqing.ui.components.StarryHeroCard
import com.example.xueqing.ui.components.StatusBadge
import com.example.xueqing.ui.components.SubmissionThumbnail
import com.example.xueqing.ui.components.TrioBar
import com.example.xueqing.ui.components.dayWithWeekday
import com.example.xueqing.ui.components.resolveClass
import com.example.xueqing.ui.components.timeLabel
import com.example.xueqing.ui.theme.LocalXueQingColors
import com.example.xueqing.ui.theme.XueQingTokens
import kotlin.math.max

/**
 * 「今日」首页（与 iOS 版一致）：连拍进度、今天的批改情况、今天录入的作业。
 */
@Composable
fun CaptureHomeScreen(
    dao: AppDao,
    onStartBatchCapture: (classGroupId: Long, subject: String, title: String, startIndex: Int) -> Unit,
    onOpenSubmission: (submissionId: Long) -> Unit
) {
    val ext = LocalXueQingColors.current
    val classes by dao.observeAllClasses().collectAsState(initial = emptyList())
    val allStudents by dao.observeAllStudents().collectAsState(initial = emptyList())
    val allSubmissions by dao.observeAllSubmissions().collectAsState(initial = emptyList())
    val subject by AppConfig.defaultSubjectFlow.collectAsState()
    val autoAnalyze by AppConfig.autoAnalyzeFlow.collectAsState()
    val selectedClassId by AppConfig.selectedClassFlow.collectAsState()

    var title by rememberSaveable { mutableStateOf("") }
    var showingSettings by remember { mutableStateOf(false) }

    val selectedClass = resolveClass(classes, selectedClassId)
    val students = remember(allStudents, selectedClass) {
        allStudents.filter { it.classGroupId == selectedClass?.id }.sortedForClass()
    }
    val studentIds = remember(students) { students.map { it.id }.toSet() }
    val names = remember(allStudents) { allStudents.associate { it.id to it.name } }
    /** 今天录入的、属于当前班级的作业 */
    val todaySubs = remember(allSubmissions, studentIds) {
        allSubmissions.filter { Week.isToday(it.date) && it.studentId in studentIds }
    }
    val effectiveTitle = title.trim().ifEmpty { "${Week.dayLabel()}作业" }
    val subj = subject.trim()
    /** 今天已经拍过当前科目的学生 */
    val capturedIds = remember(todaySubs, subj) { todaySubs.filter { it.subject == subj }.map { it.studentId }.toSet() }
    val nextIndex = students.indexOfFirst { it.id !in capturedIds }.takeIf { it >= 0 }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.pageBackground)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("今日", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = ext.textPrimary)
            Spacer(Modifier.weight(1f))
            ClassMenu(classes, selectedClassId, onSelect = { AppConfig.selectedClassId = it })
        }

        if (classes.isEmpty()) {
            EmptyStateView(icon = FlatIcons.Students, title = "先添加班级和学生", description = "到「学生」页新建班级并导入名单")
            return@Column
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(dayWithWeekday(System.currentTimeMillis()), color = ext.textSecondary, style = MaterialTheme.typography.bodyMedium)
                    SpectrumMiniBars(Modifier.height(16.dp))
                }
            }

            // 主卡片：连拍进度
            item {
                val graded = todaySubs.filter { it.status == AnalysisStatus.DONE }
                val wrong = graded.sumOf { max(it.totalCount - it.correctCount, 0) }
                val peak = max(max(todaySubs.size, graded.size), max(wrong, 1)).toDouble()
                StarryHeroCard {
                    Row(
                        modifier = Modifier.clip(CircleShape).clickable { showingSettings = true },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HeroChip(subj.ifEmpty { "未设科目" })
                        HeroChip(effectiveTitle)
                        Icon(Icons.Filled.Edit, contentDescription = "修改科目和作业名", tint = Color(0xFFC7D2FE), modifier = Modifier.size(14.dp))
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Column(Modifier.weight(1f)) {
                            Text("按名单连拍", color = Color(0xFFCBD5E1), style = MaterialTheme.typography.bodyMedium)
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text("${capturedIds.size}", color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                                Text(" / ${students.size} 人", color = Color(0xFF94A3B8), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 6.dp))
                            }
                        }
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            TrioBar(todaySubs.size, "已拍", Hue.skyBrush, todaySubs.size / peak)
                            TrioBar(graded.size, "已批改", Hue.indigoBrush, graded.size / peak)
                            TrioBar(wrong, "错题", Hue.coralBrush, wrong / peak)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    val buttonTitle = when {
                        students.isEmpty() -> "班级里还没有学生"
                        nextIndex == null -> "全部拍完 · 再拍一轮"
                        capturedIds.isEmpty() -> "开始连拍"
                        else -> "继续连拍 · 从「${students[nextIndex].name}」开始"
                    }
                    GradientButton(
                        text = buttonTitle,
                        icon = Icons.Filled.PhotoCamera,
                        enabled = students.isNotEmpty() && selectedClass != null,
                        onClick = {
                            val group = selectedClass ?: return@GradientButton
                            onStartBatchCapture(group.id, subj.ifEmpty { "数学" }, effectiveTitle, nextIndex ?: 0)
                        }
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        if (autoAnalyze) "拍完一位自动切到下一位，并在后台 AI 批改。" else "拍完一位自动切到下一位，照片先保存，需要时再 AI 批改。",
                        color = Color(0xFFC7D2FE),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            // 待批改提示
            item {
                val ungraded = todaySubs.filter { it.needsGrading }
                val grading = todaySubs.count { it.isGrading }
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
                            Text("${ungraded.size} 份作业等待批改", fontWeight = FontWeight.Bold, color = ext.textPrimary, style = MaterialTheme.typography.bodyMedium)
                            Text("AI 会在照片上圈出错题", color = ext.textSecondary, style = MaterialTheme.typography.labelMedium)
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
                } else if (grading > 0) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Hue.indigo.copy(alpha = 0.14f))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("AI 正在批改 $grading 份作业…", color = ext.textPrimary, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            // 今天的作业
            item {
                PlainCard(padding = 0.dp) {
                    Box(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                        CardHeader("今天已录入", "${todaySubs.size} 份")
                    }
                    if (todaySubs.isEmpty()) {
                        Text(
                            "还没有录入作业，点上面的按钮开始连拍。",
                            color = ext.textSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
                        )
                    }
                    todaySubs.forEach { sub ->
                        HorizontalDivider(color = ext.subtleBorder, modifier = Modifier.padding(start = 66.dp))
                        TodayRow(sub, names[sub.studentId] ?: "未知学生") { onOpenSubmission(sub.id) }
                    }
                }
            }
        }
    }

    if (showingSettings) {
        AssignmentDialog(
            subject = subject,
            title = title,
            onDone = { s, t ->
                AppConfig.defaultSubject = s.trim().ifEmpty { "数学" }
                title = t
                showingSettings = false
            },
            onDismiss = { showingSettings = false }
        )
    }
}

@Composable
private fun HeroChip(text: String) {
    Text(
        text,
        color = Color(0xFFE0E7FF),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        modifier = Modifier
            .clip(CircleShape)
            .background(Color(0x38818CF8))
            .padding(horizontal = 9.dp, vertical = 3.dp)
    )
}

@Composable
private fun TodayRow(submission: SubmissionEntity, name: String, onClick: () -> Unit) {
    val ext = LocalXueQingColors.current
    val wrong = if (submission.status == AnalysisStatus.DONE) max(submission.totalCount - submission.correctCount, 0) else 0
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SubmissionThumbnail(
            submission.imageFileNames.firstOrNull(),
            modifier = Modifier.drawWithContent {
                drawContent()
                if (wrong > 0) {
                    // 缩略图上的红圈
                    val w = 28.dp.toPx()
                    val h = 11.dp.toPx()
                    drawOval(
                        color = XueQingTokens.CrimsonRed,
                        topLeft = Offset((size.width - w) / 2, size.height - h - 9.dp.toPx()),
                        size = Size(w, h),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(name, color = ext.textPrimary, fontWeight = FontWeight.Medium)
            Text(
                "${submission.imageFileNames.size} 页 · ${timeLabel(submission.date)}" + if (wrong > 0) " · 错 $wrong 题" else "",
                color = ext.textSecondary,
                style = MaterialTheme.typography.labelMedium
            )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (submission.status == AnalysisStatus.DONE && submission.totalCount > 0) {
                Text(
                    "${submission.correctCount}/${submission.totalCount}",
                    color = ext.textPrimary,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace
                )
            }
            StatusBadge(submission.status)
        }
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = ext.textSecondary.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
    }
}

/** 本次作业设置：科目和作业名 */
@Composable
private fun AssignmentDialog(subject: String, title: String, onDone: (String, String) -> Unit, onDismiss: () -> Unit) {
    var s by remember { mutableStateOf(subject) }
    var t by remember { mutableStateOf(title) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("本次作业", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("科目", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppConfig.quickSubjects.forEach { name ->
                        SelectChip(name, selected = s.trim() == name, onClick = { s = name })
                    }
                }
                OutlinedTextField(value = s, onValueChange = { s = it }, label = { Text("其他科目") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = t,
                    onValueChange = { t = it },
                    label = { Text("作业名（可选）") },
                    placeholder = { Text("默认「${Week.dayLabel()}作业」") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("连拍时每份作业都会记上这个科目和作业名。", style = MaterialTheme.typography.labelMedium)
            }
        },
        confirmButton = { TextButton(onClick = { onDone(s, t) }) { Text("完成") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
