package com.example.xueqing.ui.submissions

import com.example.xueqing.ui.components.AIStar
import com.example.xueqing.ui.components.Hue
import com.example.xueqing.ui.components.MistakeNumber
import com.example.xueqing.ui.components.TagChip
import com.example.xueqing.ui.components.percentText
import androidx.compose.material.icons.filled.Verified
import androidx.compose.foundation.layout.fillMaxHeight
import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.xueqing.data.AppDao
import com.example.xueqing.data.SubmissionEntity
import com.example.xueqing.data.accuracy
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
import com.example.xueqing.ui.components.AiGradientButton
import com.example.xueqing.ui.components.DropdownSelector
import com.example.xueqing.ui.components.ErrorAlertDialog
import com.example.xueqing.ui.components.FlatIcons
import com.example.xueqing.ui.components.StatusBadge
import com.example.xueqing.ui.components.XueQingCard
import com.example.xueqing.ui.theme.LocalXueQingColors
import com.example.xueqing.ui.theme.XueQingTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * 作业详情页（暗夜星卷视觉版）：
 * 暗房画框式照片与红圈检视、百分比得分仪表卡、珊瑚红边条错题卡片及极简扁平线性操作图标。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubmissionDetailScreen(
    dao: AppDao,
    submissionId: Long,
    onBack: () -> Unit
) {
    val ext = LocalXueQingColors.current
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

    LaunchedEffect(sub?.imageFileNamesJson) {
        val names = sub?.imageFileNames.orEmpty()
        rawImages = withContext(Dispatchers.IO) {
            names.mapNotNull { ImageStore.loadBitmap(it) }
        }
    }

    LaunchedEffect(sub?.id, sub?.statusRaw, sub?.mistakesJson) {
        if (sub != null) mistakes = sub.mistakes
    }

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
        scope.launch { dao.updateSubmission(updated) }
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
        if (granted) doSaveBitmaps(list) else noticeText = "需要存储权限才能保存图片到相册。"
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
        Scaffold(containerColor = ext.pageBackground) { innerPadding ->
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
    val headerTitle = listOfNotNull(student?.name?.takeIf { it.isNotBlank() }, "${sub.subject}作业").joinToString(" · ")

    Scaffold(
        containerColor = ext.pageBackground,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ext.pageBackground),
                title = { Text(headerTitle, maxLines = 1, fontWeight = FontWeight.ExtraBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    StatusBadge(
                        status = sub.status,
                        modifier = Modifier.padding(end = 14.dp)
                    )
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 2. 批改操作区（未批改/失败/排队时突出展示，已批改时折叠为简洁重批入口）
            item {
                if (sub.status != AnalysisStatus.DONE) {
                    XueQingCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (sub.status == AnalysisStatus.FAILED && !sub.errorMessage.isNullOrBlank()) {
                                Text(
                                    text = sub.errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            if (!sub.isGrading) {
                                AiGradientButton(onClick = { AnalysisCoordinator.enqueue(sub.id) }) {
                                    Icon(
                                        imageVector = FlatIcons.Sparkle,
                                        contentDescription = null,
                                        tint = XueQingTokens.StarlightGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("AI 批改这份作业", color = Color.White, fontWeight = FontWeight.Bold)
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
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(FlatIcons.EditPen, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("手动录入结果")
                                }
                            }
                        }
                    }
                }
            }

            // 3. 百分比得分仪表盘卡 + 微调
            if (sub.status == AnalysisStatus.DONE) {
                item {
                    XueQingCard {
                        val wrongCount = (sub.totalCount - sub.correctCount).coerceAtLeast(0)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Column {
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        text = "${sub.correctCount}",
                                        fontSize = 34.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        color = ext.textPrimary
                                    )
                                    Text(
                                        text = "/${sub.totalCount}",
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = FontFamily.Monospace,
                                        color = ext.textSecondary,
                                        modifier = Modifier.padding(bottom = 4.dp)
                                    )
                                }
                                Text(
                                    text = "正确率 ${percentText(sub.accuracy)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.textSecondary
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    if (sub.reviewed) {
                                        TagChip("已人工确认", Hue.sky, icon = Icons.Default.Verified)
                                    } else {
                                        TagChip("待确认", Hue.gold)
                                    }
                                }
                                // 对错比例条：天蓝是对的，珊瑚红是错的
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(CircleShape)
                                        .background(ext.textPrimary.copy(alpha = 0.08f))
                                ) {
                                    if (sub.totalCount > 0) {
                                        if (sub.correctCount > 0) {
                                            Box(Modifier.weight(sub.correctCount.toFloat()).fillMaxHeight().background(Hue.skyBrushH))
                                        }
                                        if (wrongCount > 0) {
                                            Box(Modifier.weight(wrongCount.toFloat()).fillMaxHeight().background(Hue.coralBrushH))
                                        }
                                    }
                                }
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    Text("对 ${sub.correctCount}", color = Hue.sky, style = MaterialTheme.typography.labelMedium)
                                    Spacer(modifier = Modifier.weight(1f))
                                    Text(
                                        if (mistakes.isNotEmpty()) "错 $wrongCount · 已记录 ${mistakes.size} 题" else "错 $wrongCount",
                                        color = Hue.coral,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { confirmingRegrade = true }) {
                                AIStar(size = 14.dp)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("重新 AI 批改", color = ext.chipContent, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = ext.subtleBorder)
                        Spacer(modifier = Modifier.height(10.dp))

                        StepperRow(
                            label = "题目总数",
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
                        Spacer(modifier = Modifier.height(8.dp))
                        StepperRow(
                            label = "正确题数",
                            value = sub.correctCount,
                            range = 0..sub.totalCount.coerceAtLeast(0),
                            onValueChange = { newCorrect ->
                                persistSubmission { it.copy(correctCount = newCorrect) }
                            }
                        )
                    }
                }

            }

            // 1. 暗房画框式照片与红圈检视卡
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(XueQingTokens.StarrySlate)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(11.dp)
                    ) {
                        // 顶行：页码与红圈开关胶囊
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val totalPages = displayImages.size
                            Text(
                                text = if (totalPages > 0) {
                                    "第 ${pagerState.currentPage + 1} / $totalPages 页 · 点击可放大"
                                } else {
                                    "未找到照片"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFCBD5E1),
                                modifier = Modifier.weight(1f)
                            )

                            if (hasMarks) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(
                                            if (showMarks) Color(0x40F43F5E) else Color.White.copy(alpha = 0.12f)
                                        )
                                        .clickable { showMarks = !showMarks }
                                        .padding(horizontal = 11.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = if (showMarks) "红圈标注：开" else "红圈标注：关",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (showMarks) Color(0xFFFDA4AF) else Color(0xFFCBD5E1)
                                    )
                                }
                            }
                        }

                        if (displayImages.isNotEmpty()) {
                            HorizontalPager(
                                state = pagerState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(340.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFF020617))
                            ) { page ->
                                val bmp = displayImages.getOrNull(page)
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "第 ${page + 1} 页",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clickable { previewBitmap = bmp }
                                    )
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
                                                .size(if (active) 7.dp else 5.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (active) XueQingTokens.NebulaIndigoLight
                                                    else Color.White.copy(alpha = 0.25f)
                                                )
                                        )
                                    }
                                }
                            }

                            // 极简扁平线性保存/分享栏
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp),
                                horizontalArrangement = Arrangement.SpaceAround,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(enabled = !savingGallery) {
                                            displayImages.getOrNull(pagerState.currentPage)?.let {
                                                requestSaveBitmaps(listOf(it))
                                            }
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = FlatIcons.Download,
                                        contentDescription = null,
                                        tint = Color(0xFFCBD5E1),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text("保存本页", style = MaterialTheme.typography.labelMedium, color = Color(0xFFCBD5E1))
                                }

                                if (displayImages.size > 1) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable(enabled = !savingGallery) { requestSaveBitmaps(displayImages) }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = FlatIcons.Download,
                                            contentDescription = null,
                                            tint = Color(0xFFCBD5E1),
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text("全部保存", style = MaterialTheme.typography.labelMedium, color = Color(0xFFCBD5E1))
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(enabled = !savingGallery) {
                                            displayImages.getOrNull(pagerState.currentPage)?.let { bmp ->
                                                scope.launch {
                                                    try {
                                                        PhotoSaver.shareBitmap(context, bmp, shareTitle)
                                                    } catch (e: Exception) {
                                                        noticeText = e.message ?: "分享图片失败"
                                                    }
                                                }
                                            }
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = FlatIcons.Share,
                                        contentDescription = null,
                                        tint = Color(0xFFA5B4FC),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        "分享图片",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFA5B4FC)
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "${sub.title} · ${Week.shortLabel(sub.date)}" +
                            if (hasMarks && showMarks) " · 保存和分享的是圈注后的图片" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }
            }

            if (sub.status == AnalysisStatus.DONE) {
                // 4. 珊瑚红左边框错题卡片列表
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "错题明细（${mistakes.size}）",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = ext.textSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    val newItem = Mistake(
                                        no = "",
                                        type = errorTypes.firstOrNull() ?: "其他",
                                        point = "",
                                        note = ""
                                    )
                                    updateMistakes(mistakes + newItem)
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("添加错题", fontWeight = FontWeight.SemiBold)
                            }
                        }

                        mistakes.forEachIndexed { idx, m ->
                            val typeOpts = if (m.type.isEmpty() || errorTypes.contains(m.type)) {
                                errorTypes
                            } else {
                                errorTypes + m.type
                            }

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                color = ext.cardBackground,
                                border = BorderStroke(1.dp, ext.subtleBorder)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .drawBehind {
                                            drawRect(
                                                color = Color(0xFFF43F5E),
                                                topLeft = Offset.Zero,
                                                size = Size(4.dp.toPx(), size.height)
                                            )
                                        }
                                        .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        MistakeNumber(m.no.ifBlank { "?" })

                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(7.dp))
                                                .background(Hue.colorForErrorType(m.type).copy(alpha = 0.14f))
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                text = m.type.ifBlank { "未分类" },
                                                color = Hue.colorForErrorType(m.type),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }

                                        Spacer(modifier = Modifier.weight(1f))

                                        if (m.page != null && m.box != null) {
                                            Text(
                                                text = "去掉圈注",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFFF43F5E),
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .clickable {
                                                        val copy = mistakes.toMutableList()
                                                        copy[idx] = m.copy(page = null, box = null)
                                                        updateMistakes(copy)
                                                    }
                                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                            )
                                        }

                                        IconButton(
                                            onClick = {
                                                val copy = mistakes.toMutableList()
                                                copy.removeAt(idx)
                                                updateMistakes(copy)
                                            },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = "删除错题",
                                                tint = ext.textSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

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
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.width(88.dp)
                                        )
                                        DropdownSelector(
                                            label = "错误类型",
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
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    OutlinedTextField(
                                        value = m.note,
                                        onValueChange = { v ->
                                            val copy = mistakes.toMutableList()
                                            copy[idx] = m.copy(note = v)
                                            updateMistakes(copy)
                                        },
                                        label = { Text("错因说明") },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    if (m.page != null && m.box != null) {
                                        Text(
                                            text = "已在第 ${m.page} 页照片圈出位置",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. 评语与人工核对确认
                item {
                    XueQingCard {
                        Text(
                            text = "作业评语",
                            style = MaterialTheme.typography.labelLarge,
                            color = ext.chipContent,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = sub.summary,
                            onValueChange = { text ->
                                persistSubmission { it.copy(summary = text) }
                            },
                            placeholder = { Text("输入面向老师的客观评语") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        XueQingCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "已人工核对确认",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = ext.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = sub.reviewed,
                                    onCheckedChange = { checked ->
                                        persistSubmission { it.copy(reviewed = checked) }
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedTrackColor = Hue.accent,
                                        checkedThumbColor = Color.White
                                    )
                                )
                            }
                        }
                        Text(
                            text = "AI 可能看错手写内容，建议快速核对后再开启确认。",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (confirmingRegrade) {
        AlertDialog(
            onDismissRequest = { confirmingRegrade = false },
            title = { Text("重新 AI 批改？", fontWeight = FontWeight.Bold) },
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
    val ext = LocalXueQingColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$label：$value",
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            fontWeight = FontWeight.SemiBold,
            color = ext.textPrimary,
            modifier = Modifier.weight(1f)
        )
        FilledTonalButton(
            onClick = { if (value > range.first) onValueChange(value - 1) },
            enabled = value > range.first,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Icon(Icons.Default.Remove, contentDescription = "减少", modifier = Modifier.size(16.dp))
        }
        Spacer(modifier = Modifier.width(8.dp))
        FilledTonalButton(
            onClick = { if (value < range.last) onValueChange(value + 1) },
            enabled = value < range.last,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = "增加", modifier = Modifier.size(16.dp))
        }
    }
}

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
                            offset = if (newScale <= 1.01f) Offset.Zero else offset + pan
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
