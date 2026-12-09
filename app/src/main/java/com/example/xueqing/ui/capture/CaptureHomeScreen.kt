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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.xueqing.data.AppDao
import com.example.xueqing.data.needsGrading
import com.example.xueqing.data.status
import com.example.xueqing.model.AIRole
import com.example.xueqing.model.AnalysisStatus
import com.example.xueqing.model.AppConfig
import com.example.xueqing.model.ProviderStore
import com.example.xueqing.model.Week
import com.example.xueqing.service.AnalysisCoordinator
import com.example.xueqing.ui.components.AiGradientButton
import com.example.xueqing.ui.components.EmptyStateView
import com.example.xueqing.ui.components.FlatIcons
import com.example.xueqing.ui.components.PrimaryGradientButton
import com.example.xueqing.ui.components.StarryHeroCard
import com.example.xueqing.ui.components.SubmissionRowItem
import com.example.xueqing.ui.components.XueQingCard
import com.example.xueqing.ui.theme.LocalXueQingColors
import com.example.xueqing.ui.theme.XueQingTokens

/**
 * 「拍作业」主页：暗夜星卷作业录入舱、科目快捷胶囊、极简扁平相机连拍入口与今日列表。
 */
@Composable
fun CaptureHomeScreen(
    dao: AppDao,
    onStartBatchCapture: (classGroupId: Long, subject: String, title: String) -> Unit,
    onOpenSubmission: (submissionId: Long) -> Unit
) {
    val ext = LocalXueQingColors.current
    val classes by dao.observeAllClasses().collectAsState(initial = emptyList())
    val allStudents by dao.observeAllStudents().collectAsState(initial = emptyList())
    val allSubmissions by dao.observeAllSubmissions().collectAsState(initial = emptyList())

    val subject by AppConfig.defaultSubjectFlow.collectAsState()
    val grade by AppConfig.gradeFlow.collectAsState()
    val autoAnalyze by AppConfig.autoAnalyzeFlow.collectAsState()
    val providers by ProviderStore.providers.collectAsState()
    val analysisId by ProviderStore.analysisProviderId.collectAsState()

    val analysisProvider = remember(providers, analysisId) {
        ProviderStore.provider(AIRole.ANALYSIS)
    }

    var selectedClassId by rememberSaveable { mutableStateOf<Long?>(null) }
    var title by rememberSaveable { mutableStateOf("") }
    var classDropdownOpen by remember { mutableStateOf(false) }
    var showingCustomSubject by remember { mutableStateOf(false) }
    var customSubjectDraft by remember { mutableStateOf("") }

    LaunchedEffect(classes) {
        if (selectedClassId == null || classes.none { it.id == selectedClassId }) {
            selectedClassId = classes.firstOrNull()?.id
        }
    }

    val selectedClass = classes.firstOrNull { it.id == selectedClassId } ?: classes.firstOrNull()
    val studentsInClass = remember(allStudents, selectedClass) {
        selectedClass?.let { group -> allStudents.filter { it.classGroupId == group.id } }.orEmpty()
    }
    val studentNameMap = remember(allStudents) {
        allStudents.associate { it.id to it.name }
    }
    val todaySubmissions = remember(allSubmissions) {
        allSubmissions.filter { Week.isToday(it.date) }
    }
    val effectiveTitle = title.trim().ifEmpty { "${Week.dayLabel()}作业" }

    val subjectOptions = remember(subject) {
        val base = AppConfig.quickSubjects
        if (subject.isNotBlank() && !base.contains(subject)) base + subject else base
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.pageBackground)
            .statusBarsPadding()
    ) {
        // 顶部现代大标题栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "拍作业",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ext.textPrimary
                )
                val subHeader = buildList {
                    add(Week.dayLabel())
                    if (grade.isNotBlank()) add(grade)
                }.joinToString(" · ")
                Text(
                    text = subHeader,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary
                )
            }

            if (analysisProvider != null) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(ext.chipBackground)
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = FlatIcons.Sparkle,
                        contentDescription = null,
                        tint = ext.chipContent,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = if (analysisProvider.isConfigured) "${analysisProvider.name} 视觉" else "待配置 AI",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ext.chipContent
                    )
                }
            }
        }

        if (classes.isEmpty()) {
            EmptyStateView(
                icon = FlatIcons.Students,
                title = "先添加班级和学生",
                description = "到「学生」页新建班级并导入名单"
            )
        } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. 图标同款暗夜星卷「作业录入舱」卡片
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StarryHeroCard {
                        // 顶行：舱标题 + 班级选择胶囊
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = FlatIcons.Sparkle,
                                    contentDescription = null,
                                    tint = XueQingTokens.StarlightGold,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "本次作业录入舱",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(0xFFC7D2FE),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Box {
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.14f))
                                        .clickable { classDropdownOpen = true }
                                        .padding(start = 12.dp, end = 8.dp, top = 5.dp, bottom = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${selectedClass?.name ?: "选班级"} · ${studentsInClass.size}人",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = classDropdownOpen,
                                    onDismissRequest = { classDropdownOpen = false }
                                ) {
                                    classes.forEach { group ->
                                        DropdownMenuItem(
                                            text = { Text(group.name) },
                                            onClick = {
                                                selectedClassId = group.id
                                                classDropdownOpen = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // 科目快捷胶囊条
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            subjectOptions.forEach { opt ->
                                val active = subject == opt
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(
                                            if (active) XueQingTokens.NebulaIndigo
                                            else Color.White.copy(alpha = 0.10f)
                                        )
                                        .clickable { AppConfig.defaultSubject = opt }
                                        .padding(horizontal = 14.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = opt,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        color = if (active) Color.White else Color(0xFFE2E8F0)
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .clickable {
                                        customSubjectDraft = subject
                                        showingCustomSubject = true
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = "+ 自定义",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFCBD5E1)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // 半透明圆角作业标题输入栏
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(13.dp))
                                .background(Color.White.copy(alpha = 0.09f))
                                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(13.dp))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                if (title.isEmpty()) {
                                    Text(
                                        text = "作业名（可选，默认 ${Week.dayLabel()}作业）",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color(0xFF94A3B8)
                                    )
                                }
                                BasicTextField(
                                    value = title,
                                    onValueChange = { title = it },
                                    singleLine = true,
                                    cursorBrush = SolidColor(Color.White),
                                    textStyle = TextStyle(
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = FlatIcons.EditPen,
                                contentDescription = null,
                                tint = Color(0xFF94A3B8),
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // 极简扁平相机连拍主按钮
                        PrimaryGradientButton(
                            onClick = {
                                selectedClass?.let { group ->
                                    onStartBatchCapture(
                                        group.id,
                                        subject.trim().ifEmpty { "数学" },
                                        effectiveTitle
                                    )
                                }
                            },
                            enabled = studentsInClass.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = FlatIcons.Camera,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "按名单连拍",
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    val footerText = when {
                        studentsInClass.isEmpty() -> "当前班级还没有学生，请先到「学生」页添加或导入名单。"
                        autoAnalyze -> "按学生顺序依次扫描，拍完一位自动切到下一位，拍完后自动 AI 批改。"
                        else -> "按学生顺序依次扫描，拍完一位自动切到下一位。拍完只保存照片，需要时再点「AI 批改」。"
                    }
                    Text(
                        text = footerText,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }
            }

            // 2. 今日已录入头部与 AI 一键排队横幅
            item {
                val gradedCount = todaySubmissions.count { it.status == AnalysisStatus.DONE }
                val ungraded = todaySubmissions.filter { it.needsGrading }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "今天已录入 ${todaySubmissions.size} 份",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = ext.textSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        if (todaySubmissions.isNotEmpty()) {
                            Text(
                                text = "$gradedCount 已批 · ${ungraded.size} 待批",
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.textSecondary
                            )
                        }
                    }

                    if (ungraded.isNotEmpty()) {
                        AiGradientButton(
                            onClick = { AnalysisCoordinator.enqueueAll(ungraded) },
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = FlatIcons.Sparkle,
                                    contentDescription = null,
                                    tint = XueQingTokens.StarlightGold,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "AI 批改未批改（${ungraded.size} 份）",
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.22f))
                                    .padding(horizontal = 10.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "一键排队",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            // 3. 今日作业列表
            if (todaySubmissions.isNotEmpty()) {
                item {
                    XueQingCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                        todaySubmissions.forEachIndexed { idx, sub ->
                            SubmissionRowItem(
                                submission = sub,
                                studentName = studentNameMap[sub.studentId],
                                showStudent = true,
                                onClick = { onOpenSubmission(sub.id) }
                            )
                            if (idx < todaySubmissions.lastIndex) {
                                HorizontalDivider(
                                    color = ext.subtleBorder,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
        }
    }

    if (showingCustomSubject) {
        AlertDialog(
            onDismissRequest = { showingCustomSubject = false },
            title = { Text("自定义科目", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = customSubjectDraft,
                    onValueChange = { customSubjectDraft = it },
                    label = { Text("科目名称（如：科学、物理）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val clean = customSubjectDraft.trim()
                        if (clean.isNotEmpty()) {
                            AppConfig.defaultSubject = clean
                        }
                        showingCustomSubject = false
                    }
                ) {
                    Text("确定")
                }
            },
            dismissButton = {
                TextButton(onClick = { showingCustomSubject = false }) { Text("取消") }
            }
        )
    }
}
