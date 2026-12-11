package com.example.xueqing.ui.capture

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.xueqing.data.AppDao
import com.example.xueqing.data.SubmissionEntity
import com.example.xueqing.data.encodeStringList
import com.example.xueqing.data.sortedForClass
import com.example.xueqing.model.AppConfig
import com.example.xueqing.model.Week
import com.example.xueqing.service.AnalysisCoordinator
import com.example.xueqing.service.ImageStore
import com.example.xueqing.service.ImportGroup
import com.example.xueqing.service.PhotoImport
import com.example.xueqing.ui.components.AIStar
import com.example.xueqing.ui.components.ErrorAlertDialog
import com.example.xueqing.ui.components.GradientButton
import com.example.xueqing.ui.components.Hue
import com.example.xueqing.ui.components.SpectrumMiniBars
import com.example.xueqing.ui.theme.XueQingTokens
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val Dim = Color(0xFFA5B4CB)
private val Panel = XueQingTokens.StarryNavy

/**
 * 按名单连拍：深色全屏，一次处理一位学生，保存后自动跳到下一位（与 iOS 版一致）。
 * - 学生头像条可跳转任意学生，已拍打勾、跳过标「跳」；
 * - 扫描用系统文档扫描（自动裁边、多页）；没有谷歌服务的手机用「相机」连拍多页后保存；
 * - 相册导入自动识别照片拍摄日期，旧照片按当天日期存档。
 */
@Composable
fun BatchCaptureScreen(
    dao: AppDao,
    classGroupId: Long,
    subject: String,
    title: String,
    startIndex: Int,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()

    val rawStudents by dao.observeStudentsByClass(classGroupId).collectAsState(initial = emptyList())
    val students = remember(rawStudents) { rawStudents.sortedForClass() }
    val allSubmissions by dao.observeAllSubmissions().collectAsState(initial = emptyList())

    var index by rememberSaveable { mutableIntStateOf(startIndex) }
    val capturedIds = remember { mutableStateListOf<Long>() }
    val skippedIds = remember { mutableStateListOf<Long>() }
    var initialized by remember { mutableStateOf(false) }
    var savedCount by rememberSaveable { mutableIntStateOf(0) }
    val stagedCameraFiles = remember { mutableStateListOf<String>() }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var saving by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var menuOpen by remember { mutableStateOf(false) }

    // 进入前今天已经拍过当前科目的学生
    LaunchedEffect(students, allSubmissions) {
        if (!initialized && students.isNotEmpty()) {
            val ids = students.map { it.id }.toSet()
            allSubmissions
                .filter { it.studentId in ids && Week.isToday(it.date) && it.subject == subject }
                .forEach { if (!capturedIds.contains(it.studentId)) capturedIds.add(it.studentId) }
            index = index.coerceIn(0, students.size)
            initialized = true
        }
    }

    LaunchedEffect(notice) {
        val text = notice ?: return@LaunchedEffect
        delay(3000)
        if (notice == text) notice = null
    }

    val current = students.getOrNull(index)

    fun discardStaged() {
        if (stagedCameraFiles.isNotEmpty()) {
            ImageStore.delete(stagedCameraFiles.toList())
            stagedCameraFiles.clear()
        }
    }

    fun close() {
        discardStaged()
        onClose()
    }

    BackHandler { close() }

    /** 每组存成一份作业；只有今天的作业才算「今天已拍」 */
    suspend fun saveGroups(groups: List<Pair<ImportGroup, List<String>>>): Boolean {
        val student = current ?: return false
        if (groups.isEmpty()) return false
        return try {
            val ids = withContext(Dispatchers.IO) {
                groups.map { (group, names) ->
                    dao.insertSubmission(
                        SubmissionEntity(
                            studentId = student.id,
                            date = group.date,
                            subject = subject,
                            title = group.title,
                            imageFileNamesJson = encodeStringList(names)
                        )
                    )
                }
            }
            if (groups.any { Week.isToday(it.first.date) } && !capturedIds.contains(student.id)) {
                capturedIds.add(student.id)
            }
            skippedIds.remove(student.id)
            savedCount += ids.size
            if (AppConfig.autoAnalyze) ids.forEach { AnalysisCoordinator.enqueue(it) }
            index += 1
            true
        } catch (e: Exception) {
            errorText = e.message ?: "保存作业照片失败"
            false
        }
    }

    /** 扫描 / 相机拍的照片：日期就是现在 */
    fun saveNow(fileNames: List<String>) {
        if (current == null || fileNames.isEmpty()) return
        saving = true
        scope.launch {
            val group = ImportGroup(date = System.currentTimeMillis(), uris = emptyList(), recognized = true, title = title)
            if (saveGroups(listOf(group to fileNames))) stagedCameraFiles.clear()
            saving = false
        }
    }

    fun saveScanned(uris: List<Uri>) {
        if (current == null || uris.isEmpty()) return
        saving = true
        scope.launch {
            try {
                val names = withContext(Dispatchers.IO) { uris.map { ImageStore.saveFromUri(context, it) } }
                saving = false
                saveNow(stagedCameraFiles.toList() + names)
            } catch (e: Exception) {
                saving = false
                errorText = e.message ?: "读取照片失败"
            }
        }
    }

    /** 相册导入：按拍摄日期分组，每天存成一份作业 */
    fun saveImported(uris: List<Uri>) {
        val student = current ?: return
        if (uris.isEmpty()) return
        saving = true
        scope.launch {
            try {
                val photos = PhotoImport.load(context, uris)
                val groups = PhotoImport.groupByDay(photos) { date ->
                    if (Week.isToday(date)) title else "${Week.dayLabel(date)}作业"
                }
                val withFiles = withContext(Dispatchers.IO) {
                    groups.map { g -> g to g.uris.map { ImageStore.saveFromUri(context, it) } }
                }
                val pastDays = groups.filter { it.recognized && !Week.isToday(it.date) }
                if (saveGroups(withFiles) && pastDays.isNotEmpty()) {
                    notice = "${student.name}：按拍摄日期存为 " + pastDays.joinToString("、") { Week.dayLabel(it.date) } + " 的作业"
                }
            } catch (e: Exception) {
                errorText = e.message ?: "读取照片失败"
            } finally {
                saving = false
            }
        }
    }

    val scannerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val scan = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
            saveScanned(scan?.pages?.map { it.imageUri }.orEmpty())
        }
    }

    fun launchDocumentScanner() {
        val act = activity ?: run { errorText = "无法获取当前页面"; return }
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(false)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .build()
        GmsDocumentScanning.getClient(options)
            .getStartScanIntent(act)
            .addOnSuccessListener { scannerLauncher.launch(IntentSenderRequest.Builder(it).build()) }
            .addOnFailureListener {
                errorText = "这台手机不支持谷歌文档扫描（可能没有 Google Play 服务），请点左下角「相机」拍照，或从相册导入。"
            }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (success && uri != null) {
            scope.launch {
                try {
                    stagedCameraFiles.add(withContext(Dispatchers.IO) { ImageStore.saveFromUri(context, uri) })
                } catch (e: Exception) {
                    errorText = e.message ?: "处理相机照片失败"
                }
            }
        }
    }

    fun startCamera() {
        try {
            val dir = File(context.cacheDir, "camera_capture").apply { mkdirs() }
            val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        } catch (e: Exception) {
            errorText = "无法启动系统相机：${e.message}"
        }
    }

    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startCamera() else errorText = "需要相机权限才能拍照录入作业。"
    }

    fun requestCamera() {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (granted) startCamera() else cameraPermission.launch(Manifest.permission.CAMERA)
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris ->
        saveImported(uris)
    }

    fun skipCurrent() {
        val s = current ?: return
        discardStaged()
        if (!capturedIds.contains(s.id) && !skippedIds.contains(s.id)) skippedIds.add(s.id)
        index += 1
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF1C2550), XueQingTokens.StarryDeep, Color(0xFF070B16)),
                    radius = 1400f
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 顶栏
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "结束",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Panel)
                        .clickable { close() }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                )
                Text(
                    "$subject · $title",
                    color = Dim,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                )
                Box {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Panel)
                            .clickable { menuOpen = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.MoreHoriz, contentDescription = "更多", tint = Color.White)
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("上一位") },
                            enabled = index > 0,
                            onClick = { discardStaged(); index = (index - 1).coerceAtLeast(0); menuOpen = false }
                        )
                        DropdownMenuItem(
                            text = { Text("回到第一位") },
                            onClick = { discardStaged(); index = 0; menuOpen = false }
                        )
                    }
                }
            }

            if (students.isEmpty()) {
                Spacer(Modifier.weight(1f))
                Text("当前班级还没有学生", color = Dim, modifier = Modifier.align(Alignment.CenterHorizontally))
                Spacer(Modifier.weight(1f))
            } else if (current != null) {
                // 进度
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row {
                        Text("第 ${index + 1} / ${students.size} 位", color = Dim, style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.weight(1f))
                        Text("已拍 ${capturedIds.size} · 跳过 ${skippedIds.size}", color = Dim, style = MaterialTheme.typography.labelLarge)
                    }
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Panel)) {
                        Box(
                            Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(capturedIds.size.toFloat() / students.size.coerceAtLeast(1))
                                .clip(CircleShape)
                                .background(Hue.spectrum)
                        )
                    }
                }

                // 头像条
                val listState = rememberLazyListState()
                LaunchedEffect(index) {
                    if (index in students.indices) listState.animateScrollToItem((index - 2).coerceAtLeast(0))
                }
                LazyRow(state = listState, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(students, key = { _, s -> s.id }) { i, s ->
                        AvatarTile(
                            name = s.name,
                            isCurrent = i == index,
                            captured = capturedIds.contains(s.id),
                            skipped = skippedIds.contains(s.id),
                            onClick = { discardStaged(); index = i }
                        )
                    }
                }

                // 当前学生
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    NameCard(
                        name = current.name,
                        position = index + 1,
                        captured = capturedIds.contains(current.id),
                        staged = stagedCameraFiles.size,
                        saving = saving
                    )
                }

                // 相机连拍暂存的页面
                if (stagedCameraFiles.isNotEmpty()) {
                    GradientButton(
                        text = "保存这 ${stagedCameraFiles.size} 页，下一位",
                        icon = Icons.Filled.Check,
                        enabled = !saving,
                        onClick = { saveNow(stagedCameraFiles.toList()) }
                    )
                }

                // 底部按钮
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.Top) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SideButton("相册", Icons.Filled.PhotoLibrary, enabled = !saving) {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    ShutterButton(enabled = !saving, onClick = { launchDocumentScanner() })
                    Spacer(Modifier.weight(1f))
                    SideButton("跳过", Icons.Filled.SkipNext, enabled = !saving) { skipCurrent() }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .clickable(enabled = !saving) { requestCamera() }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.PhotoCamera, contentDescription = null, tint = Dim, modifier = Modifier.size(16.dp))
                        Text("没有扫描功能？用相机一页页拍", color = Dim, style = MaterialTheme.typography.labelMedium)
                    }
                }
            } else {
                // 完成
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
                ) {
                    SpectrumMiniBars(Modifier.size(width = 60.dp, height = 52.dp))
                    Text("名单拍完了", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 26.sp)
                    Text(
                        if (AppConfig.autoAnalyze) "本次录入 $savedCount 份，正在后台 AI 批改。"
                        else "本次录入 $savedCount 份，已保存。需要时在「今日」点「AI 批改」。",
                        color = Dim,
                        textAlign = TextAlign.Center
                    )
                    if (skippedIds.isNotEmpty()) {
                        Text(
                            "补拍跳过的 ${skippedIds.size} 位",
                            color = Color(0xFFA5B4FC),
                            modifier = Modifier.clickable {
                                val i = students.indexOfFirst { skippedIds.contains(it.id) }
                                if (i >= 0) index = i
                            }.padding(8.dp)
                        )
                    }
                }
                GradientButton(text = "完成", onClick = { close() })
            }
        }

        AnimatedVisibility(
            visible = notice != null,
            enter = slideInVertically() + fadeIn(),
            exit = slideOutVertically() + fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 60.dp, start = 16.dp, end = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(XueQingTokens.StarryNavy)
                    .border(1.dp, Color(0x807DD3FC), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.EventAvailable, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Text(notice.orEmpty(), color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            }
        }
    }

    ErrorAlertDialog(errorText = errorText, onDismiss = { errorText = null })
}

@Composable
private fun AvatarTile(name: String, isCurrent: Boolean, captured: Boolean, skipped: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier.width(48.dp).clickable(onClick = onClick).padding(vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .border(if (isCurrent) 2.dp else 0.dp, if (isCurrent) Color(0xFFA5B4FC) else Color.Transparent, RoundedCornerShape(15.dp))
                .padding(3.dp)
                .clip(shape)
                .background(
                    when {
                        isCurrent -> Hue.indigoBrush
                        captured -> Hue.skyBrush
                        skipped -> Brush.linearGradient(listOf(Color(0x33FBBF24), Color(0x33FBBF24)))
                        else -> Brush.linearGradient(listOf(Panel, Panel))
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            when {
                captured && !isCurrent -> Icon(Icons.Filled.Check, contentDescription = "已拍", tint = Color.White, modifier = Modifier.size(18.dp))
                skipped && !isCurrent -> Text("跳", color = Color(0xFFFCD34D), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                else -> Text(
                    name.trim().take(1).ifEmpty { "生" },
                    color = if (isCurrent) Color.White else Dim,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp
                )
            }
        }
        Text(
            name,
            color = if (isCurrent) Color.White else Dim,
            fontSize = 11.sp,
            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun NameCard(name: String, position: Int, captured: Boolean, staged: Int, saving: Boolean) {
    Box {
        Column(
            modifier = Modifier
                .widthIn(max = 280.dp)
                .fillMaxWidth()
                .drawBehind {
                    // 卷角的纸：右上角大圆角 + 虚线边框
                    val r = 12.dp.toPx()
                    drawRoundRect(
                        brush = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.03f))),
                        cornerRadius = CornerRadius(r, r)
                    )
                    drawRoundRect(
                        color = Color(0x73CBD5E1),
                        cornerRadius = CornerRadius(r, r),
                        style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f)))
                    )
                    drawCircle(
                        color = XueQingTokens.StarryDeep,
                        radius = 22.dp.toPx(),
                        center = Offset(size.width, 0f)
                    )
                }
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("现在拍", color = Dim, style = MaterialTheme.typography.bodyMedium)
            Text(
                name,
                color = Color.White,
                fontSize = 52.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 4.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text("第 $position 位", color = Dim, style = MaterialTheme.typography.bodyMedium)
            when {
                saving -> Text("正在保存…", color = Color(0xFFC7D2FE), style = MaterialTheme.typography.labelLarge)
                staged > 0 -> Text("已拍 $staged 页，可以继续拍下一页", color = Color(0xFF7DD3FC), style = MaterialTheme.typography.labelLarge)
                captured -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Color(0xFF7DD3FC), modifier = Modifier.size(14.dp))
                    Text("今天已拍过，再拍会新增一份", color = Color(0xFF7DD3FC), style = MaterialTheme.typography.labelLarge)
                }
                else -> Text(
                    "把作业放进框里 · 可连续扫多页",
                    color = Color(0xFFCBD5E1),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
        AIStar(size = 28.dp, modifier = Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-14).dp))
    }
}

@Composable
private fun SideButton(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier.width(72.dp).padding(top = 16.dp).clickable(enabled = enabled, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(Panel),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = text, tint = Color.White, modifier = Modifier.size(24.dp))
        }
        Text(text, color = Color.White, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun ShutterButton(enabled: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier.clickable(enabled = enabled, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(86.dp)
                .clip(CircleShape)
                .background(
                    Brush.sweepGradient(
                        listOf(XueQingTokens.BarSkyStart, XueQingTokens.BarIndigoStart, XueQingTokens.BarCoralStart, XueQingTokens.BarSkyStart)
                    )
                )
                .padding(6.dp)
                .clip(CircleShape)
                .background(XueQingTokens.StarryDeep)
                .padding(6.dp)
                .clip(CircleShape)
                .background(Color(0xFFF8FAFC)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.DocumentScanner, contentDescription = "扫描作业", tint = XueQingTokens.StarrySlate, modifier = Modifier.size(28.dp))
        }
        Text("扫描", color = Color.White, style = MaterialTheme.typography.labelLarge)
    }
}
