package com.example.xueqing.ui.capture

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.xueqing.data.AppDao
import com.example.xueqing.data.SubmissionEntity
import com.example.xueqing.data.encodeStringList
import com.example.xueqing.data.sortedForClass
import com.example.xueqing.model.AppConfig
import com.example.xueqing.service.AnalysisCoordinator
import com.example.xueqing.service.ImageStore
import com.example.xueqing.ui.components.ErrorAlertDialog
import com.example.xueqing.ui.components.FlatIcons
import com.example.xueqing.ui.components.PrimaryGradientButton
import com.example.xueqing.ui.components.StarryHeroCard
import com.example.xueqing.ui.theme.XueQingTokens
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 按名单连拍页（深空聚光舞台模式）：
 * 顶部三色光谱进度条 + 中央聚光大字学生名片 + 底部极简扁平线性图标双层操作区。
 */
@Composable
fun BatchCaptureScreen(
    dao: AppDao,
    classGroupId: Long,
    subject: String,
    title: String,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()

    val rawStudents by dao.observeStudentsByClass(classGroupId).collectAsState(initial = emptyList())
    val students = remember(rawStudents) { rawStudents.sortedForClass() }
    val autoAnalyze by AppConfig.autoAnalyzeFlow.collectAsState()

    var index by rememberSaveable { mutableIntStateOf(0) }
    val capturedIds = remember { mutableStateListOf<Long>() }
    val stagedCameraFiles = remember { mutableStateListOf<String>() }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var saving by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val currentStudent = students.getOrNull(index)
    val nextStudent = students.getOrNull(index + 1)

    fun commitSavedFileNames(fileNames: List<String>) {
        val student = currentStudent ?: return
        if (fileNames.isEmpty()) return
        saving = true
        scope.launch {
            try {
                val submissionId = withContext(Dispatchers.IO) {
                    dao.insertSubmission(
                        SubmissionEntity(
                            studentId = student.id,
                            subject = subject,
                            title = title,
                            imageFileNamesJson = encodeStringList(fileNames)
                        )
                    )
                }
                if (!capturedIds.contains(student.id)) {
                    capturedIds.add(student.id)
                }
                stagedCameraFiles.clear()
                if (autoAnalyze) {
                    AnalysisCoordinator.enqueue(submissionId)
                }
                index += 1
            } catch (e: Exception) {
                errorText = e.message ?: "保存作业照片失败"
            } finally {
                saving = false
            }
        }
    }

    fun saveUrisForCurrentStudent(uris: List<Uri>) {
        if (currentStudent == null || uris.isEmpty()) return
        saving = true
        scope.launch {
            try {
                val names = withContext(Dispatchers.IO) {
                    uris.map { uri -> ImageStore.saveFromUri(context, uri) }
                }
                commitSavedFileNames(stagedCameraFiles.toList() + names)
            } catch (e: Exception) {
                saving = false
                errorText = e.message ?: "读取照片失败"
            }
        }
    }

    val scannerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
            val uris = scanResult?.pages?.map { it.imageUri }.orEmpty()
            saveUrisForCurrentStudent(uris)
        }
    }

    fun launchDocumentScanner() {
        val act = activity
        if (act == null) {
            errorText = "无法获取当前页面上下文"
            return
        }
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .build()
        GmsDocumentScanning.getClient(options)
            .getStartScanIntent(act)
            .addOnSuccessListener { intentSender ->
                scannerLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
            }
            .addOnFailureListener {
                errorText = "当前手机不支持 Google 文档扫描组件（可能未安装 Google Play 服务），请使用下方的「相机连拍」或「相册多选」。"
            }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (success && uri != null) {
            scope.launch {
                try {
                    val savedName = withContext(Dispatchers.IO) {
                        ImageStore.saveFromUri(context, uri)
                    }
                    stagedCameraFiles.add(savedName)
                } catch (e: Exception) {
                    errorText = e.message ?: "处理相机照片失败"
                }
            }
        }
    }

    fun startNativeCamera() {
        try {
            val dir = File(context.cacheDir, "camera_capture").apply { mkdirs() }
            val tempFile = File(dir, "capture_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tempFile)
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        } catch (e: Exception) {
            errorText = "无法启动系统相机：${e.message}"
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startNativeCamera() else errorText = "需要相机权限才能拍照录入作业。"
    }

    fun requestAndStartCamera() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) startNativeCamera() else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) saveUrisForCurrentStudent(uris)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(XueQingTokens.StarryDeep)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        // 顶栏
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$subject · $title",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFE2E8F0),
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .clickable {
                        if (stagedCameraFiles.isNotEmpty()) {
                            ImageStore.delete(stagedCameraFiles.toList())
                            stagedCameraFiles.clear()
                        }
                        onClose()
                    }
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "结束",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
        }

        if (students.isEmpty()) {
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "当前班级暂无学生",
                color = Color(0xFF94A3B8),
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Spacer(modifier = Modifier.weight(1f))
        } else if (currentStudent != null) {
            Spacer(modifier = Modifier.height(18.dp))

            // 线性三色光谱连拍进度条
            val progressFraction = ((index + 1).toFloat() / students.size.toFloat()).coerceIn(0.05f, 1f)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "班级连拍进度",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF94A3B8),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${index + 1} / ${students.size}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                    color = Color(0xFFCBD5E1),
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(7.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1E293B))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progressFraction)
                        .clip(CircleShape)
                        .background(XueQingTokens.ProgressSpectrumBrush)
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // 中央聚光学生名片
            StarryHeroCard(
                cornerRadius = 28.dp,
                borderColor = Color(0x47818CF8),
                contentPadding = PaddingValues(vertical = 38.dp, horizontal = 24.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val alreadyCaptured = capturedIds.contains(currentStudent.id)
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0x2E10B981))
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF34D399))
                        )
                        Text(
                            text = if (alreadyCaptured) "已拍过，再拍会新增一份" else "当前待拍学生",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF6EE7B7)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = currentStudent.name,
                        fontSize = 48.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        letterSpacing = 2.sp,
                        lineHeight = 56.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = if (nextStudent != null) {
                            "拍完自动切至下一位：${nextStudent.name}"
                        } else {
                            "本班最后一位学生"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF94A3B8)
                    )

                    // 通用相机多页暂存条
                    if (stagedCameraFiles.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(20.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = 0.10f))
                                .padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "已拍 ${stagedCameraFiles.size} 页照片",
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.White.copy(alpha = 0.14f))
                                        .clickable(enabled = !saving) { requestAndStartCamera() }
                                        .padding(horizontal = 14.dp, vertical = 9.dp)
                                ) {
                                    Text("加拍下一页", color = Color.White, style = MaterialTheme.typography.labelLarge)
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(XueQingTokens.EmeraldGreen)
                                        .clickable(enabled = !saving) {
                                            commitSavedFileNames(stagedCameraFiles.toList())
                                        }
                                        .padding(horizontal = 16.dp, vertical = 9.dp)
                                ) {
                                    Text(
                                        "保存并下一位",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // 底部双层极简扁平图标操作区
            PrimaryGradientButton(
                onClick = { launchDocumentScanner() },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = FlatIcons.Scanner,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "扫描作业（自动裁边 / 多页）",
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(15.dp))
                        .background(Color(0xFF1E293B))
                        .border(1.dp, Color(0xFF334155), RoundedCornerShape(15.dp))
                        .clickable(enabled = !saving) { requestAndStartCamera() }
                        .padding(vertical = 13.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = FlatIcons.Camera,
                        contentDescription = null,
                        tint = Color(0xFFE2E8F0),
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "相机连拍",
                        color = Color(0xFFE2E8F0),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(15.dp))
                        .background(Color(0xFF1E293B))
                        .border(1.dp, Color(0xFF334155), RoundedCornerShape(15.dp))
                        .clickable(enabled = !saving) {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .padding(vertical = 13.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = FlatIcons.PhotoAlbum,
                        contentDescription = null,
                        tint = Color(0xFFE2E8F0),
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "相册多选",
                        color = Color(0xFFE2E8F0),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        if (stagedCameraFiles.isNotEmpty()) {
                            ImageStore.delete(stagedCameraFiles.toList())
                            stagedCameraFiles.clear()
                        }
                        index -= 1
                    },
                    enabled = index > 0 && !saving
                ) {
                    Text(
                        text = "← 上一位",
                        color = if (index > 0) Color(0xFF94A3B8) else Color(0xFF475569)
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                TextButton(
                    onClick = {
                        if (stagedCameraFiles.isNotEmpty()) {
                            ImageStore.delete(stagedCameraFiles.toList())
                            stagedCameraFiles.clear()
                        }
                        index += 1
                    },
                    enabled = !saving
                ) {
                    Text(
                        text = "跳过此学生 →",
                        color = Color(0xFFA5B4FC),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.weight(1f))
            StarryHeroCard(
                cornerRadius = 28.dp,
                contentPadding = PaddingValues(32.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color(0x2E10B981)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = FlatIcons.Sparkle,
                            contentDescription = null,
                            tint = Color(0xFF34D399),
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Text(
                        text = "全部完成",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Text(
                        text = if (autoAnalyze) {
                            "本次共录入 ${capturedIds.size} 份，正在后台 AI 批改队列中处理"
                        } else {
                            "本次共录入 ${capturedIds.size} 份照片并已保存，需要时可在列表点「AI 批改」"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFCBD5E1),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    PrimaryGradientButton(
                        onClick = onClose,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("返回拍作业主页", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(modifier = Modifier.weight(1f))
        }
    }

    ErrorAlertDialog(errorText = errorText, onDismiss = { errorText = null })
}
