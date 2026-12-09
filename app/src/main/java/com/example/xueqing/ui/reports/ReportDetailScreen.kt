package com.example.xueqing.ui.reports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.xueqing.data.AppDao
import com.example.xueqing.service.ReportPdfExporter
import com.example.xueqing.ui.components.ErrorAlertDialog
import com.example.xueqing.ui.components.FlatIcons
import com.example.xueqing.ui.components.ReportContentCard
import com.example.xueqing.ui.components.XueQingCard
import com.example.xueqing.ui.theme.LocalXueQingColors
import kotlinx.coroutines.launch

/**
 * 周报详情页（暗夜星卷视觉版）：预览周报卡片、二次编辑正文、一键导出高清 PDF 并分享。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportDetailScreen(
    dao: AppDao,
    reportId: Long,
    onBack: () -> Unit
) {
    val ext = LocalXueQingColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val report by dao.observeReportById(reportId).collectAsState(initial = null)
    val student by remember(report?.studentId) {
        dao.observeStudentById(report?.studentId ?: -1L)
    }.collectAsState(initial = null)

    var editing by remember { mutableStateOf(false) }
    var draftContent by remember { mutableStateOf("") }
    var sharing by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(report?.id, report?.content) {
        val current = report
        if (!editing && current != null) {
            draftContent = current.content
        }
    }

    Scaffold(
        containerColor = ext.pageBackground,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ext.pageBackground),
                title = { Text(student?.name ?: "学情周报", fontWeight = FontWeight.ExtraBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    val cur = report
                    if (cur != null) {
                        TextButton(
                            onClick = {
                                if (editing) {
                                    val clean = draftContent.trim()
                                    scope.launch {
                                        dao.updateReport(cur.copy(content = clean))
                                    }
                                } else {
                                    draftContent = cur.content
                                }
                                editing = !editing
                            }
                        ) {
                            Text(
                                text = if (editing) "完成" else "编辑",
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (!editing) {
                            IconButton(
                                onClick = {
                                    sharing = true
                                    scope.launch {
                                        try {
                                            ReportPdfExporter.shareReportPdf(
                                                context = context,
                                                report = cur,
                                                studentName = student?.name ?: "学生"
                                            )
                                        } catch (e: Exception) {
                                            errorText = e.message ?: "导出 PDF 失败"
                                        } finally {
                                            sharing = false
                                        }
                                    }
                                },
                                enabled = !sharing
                            ) {
                                Icon(
                                    imageVector = FlatIcons.Share,
                                    contentDescription = "分享 PDF",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        val cur = report
        if (cur == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (editing) {
                XueQingCard {
                    Text(
                        text = "编辑报告正文",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = ext.chipContent
                    )
                    OutlinedTextField(
                        value = draftContent,
                        onValueChange = { draftContent = it },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .heightIn(min = 420.dp)
                    )
                }
            } else {
                ReportContentCard(
                    report = cur,
                    studentName = student?.name ?: "学生"
                )
            }
        }
    }

    ErrorAlertDialog(errorText = errorText, onDismiss = { errorText = null })
}
