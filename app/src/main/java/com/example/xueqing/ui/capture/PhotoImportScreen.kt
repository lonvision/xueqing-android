package com.example.xueqing.ui.capture

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.xueqing.data.AppDao
import com.example.xueqing.data.StudentEntity
import com.example.xueqing.data.SubmissionEntity
import com.example.xueqing.data.encodeStringList
import com.example.xueqing.model.AppConfig
import com.example.xueqing.model.SummaryPeriod
import com.example.xueqing.model.Week
import com.example.xueqing.service.AnalysisCoordinator
import com.example.xueqing.service.ImageStore
import com.example.xueqing.service.ImportGroup
import com.example.xueqing.service.PhotoImport
import com.example.xueqing.service.SubjectDetector
import com.example.xueqing.service.ocr.TextRecognizer
import com.example.xueqing.ui.components.ErrorAlertDialog
import com.example.xueqing.ui.components.Hue
import com.example.xueqing.ui.components.PlainCard
import com.example.xueqing.ui.components.SelectChip
import com.example.xueqing.ui.theme.LocalXueQingColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * 从相册给某个学生导入作业照片（与 iOS 版一致）：按拍摄日期自动分组，每组存成一份作业；
 * 自动识别日期和科目，导入前都可以改。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoImportDialog(dao: AppDao, student: StudentEntity, uris: List<Uri>, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val ext = LocalXueQingColors.current
    val scope = rememberCoroutineScope()
    val defaultSubject by AppConfig.defaultSubjectFlow.collectAsState()
    val fallback = defaultSubject.trim().ifEmpty { "数学" }

    val groups = remember { mutableStateListOf<ImportGroup>() }
    var loading by remember { mutableStateOf(true) }
    var detecting by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var pickingDateFor by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(uris) {
        val photos = PhotoImport.load(context, uris)
        val list = PhotoImport.groupByDay(photos) { "${Week.dayLabel(it)}作业" }.toMutableList()
        detecting = true
        for (i in list.indices) {
            val result = SubjectDetector.detect(context, list[i].uris)
            val subject = result?.subject ?: fallback
            list[i] = list[i].copy(subject = subject, subjectDetected = result != null, initialSubject = subject)
        }
        detecting = false
        groups.clear()
        groups.addAll(list)
        loading = false
    }

    fun save() {
        saving = true
        scope.launch {
            try {
                val ids = withContext(Dispatchers.IO) {
                    groups.map { g ->
                        val names = g.uris.map { ImageStore.saveFromUri(context, it) }
                        dao.insertSubmission(
                            SubmissionEntity(
                                studentId = student.id,
                                date = g.date,
                                subject = g.subject.trim().ifEmpty { fallback },
                                title = g.title.trim().ifEmpty { "${Week.dayLabel(g.date)}作业" },
                                imageFileNamesJson = encodeStringList(names)
                            )
                        )
                    }
                }
                if (AppConfig.autoAnalyze) ids.forEach { AnalysisCoordinator.enqueue(it) }
                onDismiss()
            } catch (e: Exception) {
                errorText = e.message ?: "导入失败"
            } finally {
                saving = false
            }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            containerColor = ext.pageBackground,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = ext.pageBackground),
                    title = { Text("导入 · ${student.name}", fontWeight = FontWeight.Bold) },
                    navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "取消") } },
                    actions = {
                        TextButton(onClick = { save() }, enabled = !loading && !saving && groups.isNotEmpty()) {
                            Text(if (groups.size > 1) "导入 ${groups.size} 份" else "导入", fontWeight = FontWeight.Bold)
                        }
                    }
                )
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when {
                    loading -> item {
                        PlainCard {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text(if (detecting) "正在识别科目…" else "正在读取照片和拍摄日期…", color = ext.textSecondary)
                            }
                        }
                    }
                    groups.isEmpty() -> item { PlainCard { Text("没有读到可用的照片。", color = ext.textSecondary) } }
                    else -> {
                        item {
                            Text(
                                "共 ${groups.sumOf { it.uris.size }} 张照片，按拍摄日期分成 ${groups.size} 份作业。同一天的照片算一份作业的多页；" +
                                    "科目根据纸上的文字自动识别，识别不出时用「$fallback」。",
                                color = ext.textSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        itemsIndexed(groups, key = { _, g -> g.id }) { i, group ->
                            GroupCard(
                                group = group,
                                onPickDate = { pickingDateFor = i },
                                onChange = { groups[i] = it }
                            )
                        }
                        if (AppConfig.autoAnalyze) {
                            item {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Filled.AutoAwesome, null, tint = ext.textSecondary, modifier = Modifier.size(16.dp))
                                    Text("导入后会自动加入 AI 批改", color = ext.textSecondary, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pickingDateFor?.let { i ->
        val group = groups.getOrNull(i) ?: return@let
        val zone = ZoneId.systemDefault()
        val current = Instant.ofEpochMilli(group.date).atZone(zone)
        val today = LocalDate.now(zone)
        val state = rememberDatePickerState(
            initialSelectedDateMillis = current.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    !Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().isAfter(today)
            }
        )
        DatePickerDialog(
            onDismissRequest = { pickingDateFor = null },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        val day = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        // 保留原来的时刻，只换日期
                        val newDate = day.atTime(current.toLocalTime()).atZone(zone).toInstant().toEpochMilli()
                        groups[i] = group.copy(date = newDate)
                    }
                    pickingDateFor = null
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { pickingDateFor = null }) { Text("取消") } }
        ) {
            DatePicker(state = state)
        }
    }

    ErrorAlertDialog(errorText = errorText, onDismiss = { errorText = null })
}

@Composable
private fun GroupCard(group: ImportGroup, onPickDate: () -> Unit, onChange: (ImportGroup) -> Unit) {
    val context = LocalContext.current
    val ext = LocalXueQingColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (group.recognized) {
                Icon(Icons.Filled.EventAvailable, null, tint = Hue.sky, modifier = Modifier.size(16.dp))
                Text("识别到拍摄日期 · ${group.uris.size} 张", color = ext.textSecondary, style = MaterialTheme.typography.labelMedium)
            } else {
                Icon(Icons.Filled.EventBusy, null, tint = Hue.gold, modifier = Modifier.size(16.dp))
                Text("未识别到日期，请确认 · ${group.uris.size} 张", color = ext.textSecondary, style = MaterialTheme.typography.labelMedium)
            }
        }
        PlainCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // 缩略图
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    group.uris.forEach { uri ->
                        val bmp by produceState<Bitmap?>(null, uri) { value = TextRecognizer.loadBitmap(context, uri, 300) }
                        Box(Modifier.size(64.dp, 80.dp).clip(RoundedCornerShape(8.dp)).background(ext.cardAltBackground)) {
                            bmp?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                        }
                    }
                }
                // 日期
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onPickDate).padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("作业日期", color = ext.textPrimary, modifier = Modifier.weight(1f))
                    Icon(Icons.Filled.CalendarMonth, null, tint = Hue.accentText, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(SummaryPeriod.dateOf(group.date).let { "${it.year}年${it.monthValue}月${it.dayOfMonth}日" }, color = Hue.accentText)
                }
                // 科目
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("科目", color = ext.textPrimary, modifier = Modifier.weight(1f))
                        when {
                            group.subject.trim() != group.initialSubject -> SubjectState("已修改", Icons.Filled.Edit, Hue.indigo)
                            group.subjectDetected -> SubjectState("自动识别", Icons.Filled.DocumentScanner, Hue.sky)
                            else -> SubjectState("未识别，请确认", Icons.AutoMirrored.Filled.HelpOutline, Hue.gold)
                        }
                    }
                    val options = AppConfig.quickSubjects.let { base ->
                        val c = group.subject.trim()
                        if (c.isEmpty() || base.contains(c)) base else base + c
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        options.forEach { name ->
                            SelectChip(name, selected = group.subject.trim() == name, onClick = { onChange(group.copy(subject = name)) })
                        }
                    }
                    OutlinedTextField(
                        value = group.subject,
                        onValueChange = { onChange(group.copy(subject = it)) },
                        label = { Text("其他科目") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = group.title,
                    onValueChange = { onChange(group.copy(title = it)) },
                    label = { Text("作业名") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun SubjectState(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: androidx.compose.ui.graphics.Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, null, tint = color, modifier = Modifier.size(14.dp))
        Text(text, color = color, style = MaterialTheme.typography.labelMedium)
    }
}
