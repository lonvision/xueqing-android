package com.example.xueqing.ui.capture

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
import com.example.xueqing.ui.components.EmptyStateView
import com.example.xueqing.ui.components.ErrorAlertDialog
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 按名单连拍页：一次处理一位学生，支持文档自动寻边多页扫描、系统相机多页连拍、相册多图导入。
 * 保存后自动切换到下一位学生。
 */
@OptIn(ExperimentalMaterial3Api::class)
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

    // 1. ML Kit 文档扫描器（自动寻边、裁切、多页）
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
                errorText = "当前手机不支持 Google 文档扫描组件（可能未安装 Google Play 服务），请使用下方的「相机拍照」或「从相册选择」。"
            }
    }

    // 2. 原生系统相机拍照（兼容所有无 GMS 的国产手机，支持多页追加）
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
        if (granted) {
            startNativeCamera()
        } else {
            errorText = "需要相机权限才能拍照录入作业。"
        }
    }

    fun requestAndStartCamera() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            startNativeCamera()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // 3. 系统相册多选导入（最多 10 张）
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            saveUrisForCurrentStudent(uris)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("$subject · $title", maxLines = 1) },
                actions = {
                    TextButton(
                        onClick = {
                            if (stagedCameraFiles.isNotEmpty()) {
                                ImageStore.delete(stagedCameraFiles.toList())
                                stagedCameraFiles.clear()
                            }
                            onClose()
                        }
                    ) {
                        Text("结束")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (students.isEmpty()) {
            EmptyStateView(
                icon = Icons.Default.Verified,
                title = "暂无学生",
                description = "请先返回添加学生名单",
                modifier = Modifier.padding(innerPadding)
            )
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (currentStudent != null) {
                Spacer(modifier = Modifier.weight(1f))

                Text(
                    text = "${index + 1} / ${students.size}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = currentStudent.name,
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    lineHeight = 56.sp
                )
                if (capturedIds.contains(currentStudent.id)) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF16A34A),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "已拍过，再拍会新增一份",
                            color = Color(0xFF16A34A),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                if (stagedCameraFiles.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "已拍 ${stagedCameraFiles.size} 页照片",
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(onClick = { requestAndStartCamera() }, enabled = !saving) {
                                    Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("加拍下一页")
                                }
                                Button(
                                    onClick = { commitSavedFileNames(stagedCameraFiles.toList()) },
                                    enabled = !saving
                                ) {
                                    Text("保存并下一位")
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                Button(
                    onClick = { launchDocumentScanner() },
                    enabled = !saving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.DocumentScanner, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("扫描作业（自动裁边/多页）", style = MaterialTheme.typography.titleMedium)
                }

                Spacer(modifier = Modifier.height(12.dp))

                FilledTonalButton(
                    onClick = { requestAndStartCamera() },
                    enabled = !saving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("相机拍照（通用多页）", style = MaterialTheme.typography.titleSmall)
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !saving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("从相册选择", style = MaterialTheme.typography.titleSmall)
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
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
                        Text("上一位")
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
                        Text("跳过")
                    }
                }
            } else {
                Spacer(modifier = Modifier.weight(1f))
                Icon(
                    imageVector = Icons.Default.Verified,
                    contentDescription = null,
                    tint = Color(0xFF16A34A),
                    modifier = Modifier.size(64.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "全部完成",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (autoAnalyze) {
                        "本次录入 ${capturedIds.size} 份，正在后台 AI 批改"
                    } else {
                        "本次录入 ${capturedIds.size} 份，已保存。需要时可在列表里点「AI 批改」"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = onClose,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("返回")
                }
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }

    ErrorAlertDialog(errorText = errorText, onDismiss = { errorText = null })
}
