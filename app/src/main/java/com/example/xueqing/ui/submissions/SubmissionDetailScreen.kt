package com.example.xueqing.ui.submissions

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.xueqing.data.AppDao
import com.example.xueqing.data.SubmissionEntity
import com.example.xueqing.data.imageFileNames
import com.example.xueqing.data.isGrading
import com.example.xueqing.data.mistakes
import com.example.xueqing.data.needsGrading
import com.example.xueqing.data.status
import com.example.xueqing.model.AnalysisStatus
import com.example.xueqing.model.AppConfig
import com.example.xueqing.model.Mistake
import com.example.xueqing.model.Week
import com.example.xueqing.service.AnalysisCoordinator
import com.example.xueqing.service.ImageAnnotator
import com.example.xueqing.service.ImageStore
import com.example.xueqing.service.PhotoSaver
import com.example.xueqing.ui.components.DropdownSelector
import com.example.xueqing.ui.components.ErrorAlertDialog
import com.example.xueqing.ui.components.StatusBadge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 作业详情页：查看多页照片、红圈错题标注开关、保存到相册/分享、触发 AI 批改或手动录入、校对错题与评语。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubmissionDetailScreen(
    dao: AppDao,
    submissionId: Long,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val submission by dao.observeSubmissionById(submissionId).collectAsState(initial = null)
    val sub = submission
    val student by remember(sub?.studentId) {
        dao.observeStudentById(sub?.studentId ?: -1L)
    }.collectAsState(initial = null)
    val errorTypes by AppConfig.errorTypesFlow.collectAsState()

    var rawImages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var annotatedImages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var mistakes by remember { mutableStateOf<List<Mistake>>(emptyList()) }
    var showMarks by remember { mutableStateOf(true) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var confirmingRegrade by remember { mutableStateOf(false) }
    var savingGallery by remember { mutableStateOf(false) }
    var pendingSaveBitmaps by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var noticeText by remember { mutableStateOf<String?>(null) }

    // 加载原始照片
    LaunchedEffect(sub?.imageFileNamesJson) {
        val names = sub?.imageFileNames.orEmpty()
        rawImages = withContext(Dispatchers.IO) {
            names.mapNotNull { ImageStore.loadBitmap(it) }
        }
    }

    // 同步数据库错题列表到本地状态（当 AI 批改完成或首次打开时）
    LaunchedEffect(sub?.id, sub?.statusRaw, sub?.mistakesJson) {
        if (sub != null) {
            mistakes = sub.mistakes
        }
    }

    // 根据错题坐标实时重绘红圈标注图
    LaunchedEffect(rawImages, mistakes) {
        annotatedImages = withContext(Dispatchers.Default) {
            rawImages.mapIndexed { idx, bmp ->
                ImageAnnotator.render(bmp, mistakes, idx)
            }
        }
    }

    fun persistSubmission(transform: (SubmissionEntity) -> SubmissionEntity) {
        val current = submission ?: return
        val updated = transform(current)
        scope.launch {
            dao.updateSubmission(updated)
        }
    }

    fun updateMistakes(newList: List<Mistake>) {
        mistakes = newList
        persistSubmission { it.copy(mistakesJson = Mistake.listToJson(newList)) }
    }

    fun doSaveBitmaps(list: List<Bitmap>) {
        if (list.isEmpty()) return
        savingGallery = true
        scope.launch {
            try {
                PhotoSaver.saveToGallery(context, list)
                noticeText = "已保存 ${list.size} 张图片到系统相册。"
            } catch (e: Exception) {
                noticeText = e.message ?: "保存图片失败"
            } finally {
                savingGallery = false
            }
        }
    }

    val storagePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val list = pendingSaveBitmaps
        pendingSaveBitmaps = emptyList()
        if (granted) {
            doSaveBitmaps(list)
        } else {
            noticeText = "需要存储权限才能保存图片到相册。"
        }
    }

    fun requestSaveBitmaps(list: List<Bitmap>) {
        if (list.isEmpty()) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                pendingSaveBitmaps = list
                storagePermLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                return
            }
        }
        doSaveBitmaps(list)
    }

    if (sub == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("作业详情") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                        }
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
        return
    }

    val hasMarks = sub.status == AnalysisStatus.DONE && mistakes.any { it.hasMark }
    val displayImages = if (hasMarks && showMarks && annotatedImages.size == rawImages.size) {
        annotatedImages
    } else {
        rawImages
    }
    val pagerState = rememberPagerState(pageCount = { displayImages.size.coerceAtLeast(1) })
    val shareTitle = "${student?.name ?: "作业"} ${sub.subject} ${Week.dayLabel(sub.date)}"

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("${sub.subject} · ${sub.title}", maxLines = 1) },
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
            // 1. 照片轮播 + 红圈开关 + 保存/分享
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        tonalElevation = 1.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (displayImages.isEmpty()) {
                                Text(
                                    text = "没有找到照片",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            } else {
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    HorizontalPager(
                                        state = pagerState,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(360.dp)
                                    ) { page ->
                                        val bmp = displayImages.getOrNull(page)
                                        if (bmp != null) {
                                            Image(
                                                bitmap = bmp.asImageBitmap(),
                                                contentDescription = "第 ${page + 1} 页",
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable { previewBitmap = bmp }
                                            )
                                        }
                                    }
                                }

                                if (displayImages.size > 1) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        repeat(displayImages.size) { i ->
                                            val active = pagerState.currentPage == i
                                            Box(
                                                modifier = Modifier
                                                    .padding(horizontal = 3.dp)
                                                    .size(if (active) 8.dp else 6.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (active) MaterialTheme.colorScheme.primary
                                                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                                                    )
                                            )
                                        }
                                    }
                                }
                            }

                            if (hasMarks) {
                                HorizontalDivider()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("显示错题圈注", modifier = Modifier.weight(1f))
                                    Switch(checked = showMarks, onCheckedChange = { showMarks = it })
                                }
                            }

                            if (displayImages.isNotEmpty()) {
                                HorizontalDivider()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = {
                                            displayImages.getOrNull(pagerState.currentPage)?.let {
                                                requestSaveBitmaps(listOf(it))
                                            }
                                        },
                                        enabled = !savingGallery
                                    ) {
                                        Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("保存本页")
                                    }

                                    if (displayImages.size > 1) {
                                        TextButton(
                                            onClick = { requestSaveBitmaps(displayImages) },
                                            enabled = !savingGallery
                                        ) {
                                            Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("全部保存")
                                        }
                                    }

                                    TextButton(
                                        onClick = {
                                            displayImages.getOrNull(pagerState.currentPage)?.let { bmp ->
                                                scope.launch {
                                                    try {
                                                        PhotoSaver.shareBitmap(context, bmp, shareTitle)
                                                    } catch (e: Exception) {
                                                        noticeText = e.message ?: "分享图片失败"
                                                    }
                                                }
                                            }
                                        },
                                        enabled = !savingGallery
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("分享")
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = "${student?.name ?: ""} · ${Week.shortLabel(sub.date)} · 共 ${sub.imageFileNames.size} 页，点图片可放大。" +
                            if (hasMarks && showMarks) "保存和分享的是圈注后的图片。" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }

            // 2. 批改状态与操作
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        tonalElevation = 1.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "批改",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusBadge(status = sub.status)
                                Spacer(modifier = Modifier.weight(1f))
                                if (sub.isGrading) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                }
                            }

                            if (sub.status == AnalysisStatus.FAILED && !sub.errorMessage.isNullOrBlank()) {
                                Text(
                                    text = sub.errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            if (!sub.isGrading) {
                                Button(
                                    onClick = {
                                        if (sub.status == AnalysisStatus.DONE) {
                                            confirmingRegrade = true
                                        } else {
                                            AnalysisCoordinator.enqueue(sub.id)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(if (sub.status == AnalysisStatus.DONE) "重新 AI 批改" else "AI 批改")
                                }
                            }

                            if (sub.needsGrading) {
                                OutlinedButton(
                                    onClick = {
                                        persistSubmission {
                                            it.copy(
                                                errorMessage = null,
                                                statusRaw = AnalysisStatus.DONE.rawValue
                                            )
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("手动录入结果")
                                }
                            }
                        }
                    }

                    if (sub.needsGrading) {
                        Text(
                            text = "照片已保存。可以让 AI 批改，也可以自己录入题数、正确数和错题。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
            }

            // 3. 批改结果校对区
            if (sub.status == AnalysisStatus.DONE) {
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
                                text = "结果",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            StepperRow(
                                label = "题目数",
                                value = sub.totalCount,
                                range = 0..300,
                                onValueChange = { newTotal ->
                                    persistSubmission {
                                        it.copy(
                                            totalCount = newTotal,
                                            correctCount = it.correctCount.coerceAtMost(newTotal)
                                        )
                                    }
                                }
                            )
                            HorizontalDivider()
                            StepperRow(
                                label = "正确",
                                value = sub.correctCount,
                                range = 0..sub.totalCount.coerceAtLeast(0),
                                onValueChange = { newCorrect ->
                                    persistSubmission { it.copy(correctCount = newCorrect) }
                                }
                            )
                        }
                    }
                }

                // 4. 错题列表与编辑
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        tonalElevation = 1.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = "错题（${mistakes.size}）",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )

                            mistakes.forEachIndexed { idx, m ->
                                val typeOpts = if (m.type.isEmpty() || errorTypes.contains(m.type)) {
                                    errorTypes
                                } else {
                                    errorTypes + m.type
                                }

                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedTextField(
                                                value = m.no,
                                                onValueChange = { v ->
                                                    val copy = mistakes.toMutableList()
                                                    copy[idx] = m.copy(no = v)
                                                    updateMistakes(copy)
                                                },
                                                label = { Text("题号") },
                                                singleLine = true,
                                                modifier = Modifier.width(92.dp)
                                            )
                                            DropdownSelector(
                                                label = "类型",
                                                options = typeOpts,
                                                selected = m.type.ifBlank { typeOpts.firstOrNull() },
                                                optionLabel = { it },
                                                onSelect = { selectedType ->
                                                    val copy = mistakes.toMutableList()
                                                    copy[idx] = m.copy(type = selectedType)
                                                    updateMistakes(copy)
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(
                                                onClick = {
                                                    val copy = mistakes.toMutableList()
                                                    copy.removeAt(idx)
                                                    updateMistakes(copy)
                                                }
                                            ) {
                                                Icon(
                                                    Icons.Default.DeleteOutline,
                                                    contentDescription = "删除错题",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }

                                        OutlinedTextField(
                                            value = m.point,
                                            onValueChange = { v ->
                                                val copy = mistakes.toMutableList()
                                                copy[idx] = m.copy(point = v)
                                                updateMistakes(copy)
                                            },
                                            label = { Text("知识点") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        OutlinedTextField(
                                            value = m.note,
                                            onValueChange = { v ->
                                                val copy = mistakes.toMutableList()
                                                copy[idx] = m.copy(note = v)
                                                updateMistakes(copy)
                                            },
                                            label = { Text("说明") },
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        if (m.page != null && m.box != null) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    Icons.Default.RadioButtonUnchecked,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "已在第 ${m.page} 页圈出",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                                Spacer(modifier = Modifier.weight(1f))
                                                TextButton(
                                                    onClick = {
                                                        val copy = mistakes.toMutableList()
                                                        copy[idx] = m.copy(page = null, box = null)
                                                        updateMistakes(copy)
                                                    }
                                                ) {
                                                    Text("去掉圈注", style = MaterialTheme.typography.labelMedium)
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            FilledTonalButton(
                                onClick = {
                                    val newItem = Mistake(
                                        no = "",
                                        type = errorTypes.firstOrNull() ?: "其他",
                                        point = "",
                                        note = ""
                                    )
                                    updateMistakes(mistakes + newItem)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("添加错题")
                            }
                        }
                    }
                }

                // 5. 评语与人工确认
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
                                text = "评语",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            OutlinedTextField(
                                value = sub.summary,
                                onValueChange = { text ->
                                    persistSubmission { it.copy(summary = text) }
                                },
                                placeholder = { Text("输入作业评语") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            tonalElevation = 1.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "已人工确认",
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = sub.reviewed,
                                    onCheckedChange = { checked ->
                                        persistSubmission { it.copy(reviewed = checked) }
                                    }
                                )
                            }
                        }
                        Text(
                            text = "AI 可能看错手写内容，建议快速核对后再勾选。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
            }
        }
    }

    if (confirmingRegrade) {
        AlertDialog(
            onDismissRequest = { confirmingRegrade = false },
            title = { Text("重新 AI 批改？") },
            text = { Text("重新 AI 批改会覆盖当前结果（包括你手动改过的内容）。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingRegrade = false
                        AnalysisCoordinator.enqueue(sub.id)
                    }
                ) {
                    Text("重新批改", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingRegrade = false }) { Text("取消") }
            }
        )
    }

    previewBitmap?.let { bmp ->
        FullScreenImagePreview(bitmap = bmp, onClose = { previewBitmap = null })
    }

    ErrorAlertDialog(
        errorText = noticeText,
        onDismiss = { noticeText = null },
        title = "提示"
    )
}

@Composable
private fun StepperRow(
    label: String,
    value: Int,
    range: IntRange,
    onValueChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$label：$value",
            style = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.weight(1f)
        )
        FilledTonalButton(
            onClick = { if (value > range.first) onValueChange(value - 1) },
            enabled = value > range.first,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Icon(Icons.Default.Remove, contentDescription = "减少", modifier = Modifier.size(18.dp))
        }
        Spacer(modifier = Modifier.width(8.dp))
        FilledTonalButton(
            onClick = { if (value < range.last) onValueChange(value + 1) },
            enabled = value < range.last,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = "增加", modifier = Modifier.size(18.dp))
        }
    }
}

/**
 * 全屏图片预览：支持双指缩放拖拽与双击放大还原
 */
@Composable
private fun FullScreenImagePreview(
    bitmap: Bitmap,
    onClose: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "放大预览",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (scale > 1.05f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2.5f
                                }
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (scale * zoom).coerceIn(1f, 5f)
                            scale = newScale
                            offset = if (newScale <= 1.01f) {
                                Offset.Zero
                            } else {
                                offset + pan
                            }
                        }
                    }
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y
                    )
            )

            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.2f))
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "关闭预览",
                    tint = Color.White
                )
            }
        }
    }
}
