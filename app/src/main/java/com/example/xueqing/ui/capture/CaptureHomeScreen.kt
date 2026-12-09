package com.example.xueqing.ui.capture

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.xueqing.data.AppDao
import com.example.xueqing.data.needsGrading
import com.example.xueqing.model.AppConfig
import com.example.xueqing.model.Week
import com.example.xueqing.service.AnalysisCoordinator
import com.example.xueqing.ui.components.DropdownSelector
import com.example.xueqing.ui.components.EmptyStateView
import com.example.xueqing.ui.components.SubmissionRowItem

/**
 * 「拍作业」主页：选择班级与科目、启动按名单连拍、查看今日已录入作业及一键批量 AI 批改。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaptureHomeScreen(
    dao: AppDao,
    onStartBatchCapture: (classGroupId: Long, subject: String, title: String) -> Unit,
    onOpenSubmission: (submissionId: Long) -> Unit
) {
    val classes by dao.observeAllClasses().collectAsState(initial = emptyList())
    val allStudents by dao.observeAllStudents().collectAsState(initial = emptyList())
    val allSubmissions by dao.observeAllSubmissions().collectAsState(initial = emptyList())

    val subject by AppConfig.defaultSubjectFlow.collectAsState()
    val autoAnalyze by AppConfig.autoAnalyzeFlow.collectAsState()

    var selectedClassId by rememberSaveable { mutableStateOf<Long?>(null) }
    var title by rememberSaveable { mutableStateOf("") }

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

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("拍作业", fontWeight = FontWeight.Bold) })
        }
    ) { innerPadding ->
        if (classes.isEmpty()) {
            EmptyStateView(
                icon = Icons.Default.Groups,
                title = "先添加班级和学生",
                description = "到「学生」页新建班级并导入名单",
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
                            text = "本次作业",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        DropdownSelector(
                            label = "班级",
                            options = classes,
                            selected = selectedClass,
                            optionLabel = { it.name },
                            onSelect = { selectedClassId = it.id }
                        )
                        OutlinedTextField(
                            value = subject,
                            onValueChange = { AppConfig.defaultSubject = it },
                            label = { Text("科目") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text("作业名（可选，默认用日期）") },
                            placeholder = { Text("${Week.dayLabel()}作业") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("按名单连拍", style = MaterialTheme.typography.titleMedium)
                    }

                    val footerText = when {
                        studentsInClass.isEmpty() -> "当前班级还没有学生，请先到「学生」页添加或导入名单。"
                        autoAnalyze -> "按学生顺序依次扫描，拍完一位自动切到下一位，拍完后自动 AI 批改。"
                        else -> "按学生顺序依次扫描，拍完一位自动切到下一位。拍完只保存照片，需要时再点「AI 批改」。"
                    }
                    Text(
                        text = footerText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "今天已录入 ${todaySubmissions.size} 份",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    val ungraded = todaySubmissions.filter { it.needsGrading }
                    if (ungraded.isNotEmpty()) {
                        FilledTonalButton(
                            onClick = { AnalysisCoordinator.enqueueAll(ungraded) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("AI 批改今天未批改的（${ungraded.size} 份）")
                        }
                    }
                }
            }

            if (todaySubmissions.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        tonalElevation = 1.dp
                    ) {
                        Column {
                            todaySubmissions.forEachIndexed { idx, sub ->
                                SubmissionRowItem(
                                    submission = sub,
                                    studentName = studentNameMap[sub.studentId],
                                    showStudent = true,
                                    onClick = { onOpenSubmission(sub.id) }
                                )
                                if (idx < todaySubmissions.lastIndex) {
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
