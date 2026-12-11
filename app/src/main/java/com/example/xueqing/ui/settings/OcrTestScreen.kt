package com.example.xueqing.ui.settings

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.xueqing.model.AppConfig
import com.example.xueqing.service.SubjectDetector
import com.example.xueqing.service.ocr.OcrEngine
import com.example.xueqing.service.ocr.OcrResult
import com.example.xueqing.service.ocr.TextRecognizer
import com.example.xueqing.ui.components.ErrorAlertDialog
import com.example.xueqing.ui.components.Hue
import com.example.xueqing.ui.components.PlainCard
import com.example.xueqing.ui.components.SelectChip
import com.example.xueqing.ui.components.percentText
import com.example.xueqing.ui.theme.LocalXueQingColors
import kotlinx.coroutines.launch
import java.util.Locale

/** 文字识别测试：选一张作业照片，用两种引擎分别识别，对比效果和速度（与 iOS 版一致） */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OcrTestScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val ext = LocalXueQingColors.current
    val scope = rememberCoroutineScope()
    val defaultRaw by AppConfig.ocrEngineFlow.collectAsState()

    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var engine by remember { mutableStateOf(OcrEngine.current) }
    val results = remember { mutableStateMapOf<OcrEngine, OcrResult>() }
    var running by remember { mutableStateOf(false) }
    var showBoxes by remember { mutableStateOf(true) }
    var errorText by remember { mutableStateOf<String?>(null) }

    fun run(target: OcrEngine) {
        val bmp = bitmap ?: return
        if (running) return
        running = true
        scope.launch {
            try {
                results[target] = TextRecognizer.recognize(context, bmp, target)
            } catch (e: Throwable) {
                errorText = "${target.label} 识别失败：${e.message ?: e.javaClass.simpleName}"
            } finally {
                running = false
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = TextRecognizer.loadBitmap(context, uri)
                if (bmp == null) {
                    errorText = "照片读取失败"
                } else {
                    bitmap = bmp
                    results.clear()
                    run(engine)
                }
            }
        }
    }

    val result = results[engine]

    Scaffold(
        containerColor = ext.pageBackground,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ext.pageBackground),
                title = { Text("文字识别测试", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回") } },
                actions = { if (running) CircularProgressIndicator(Modifier.size(20.dp).padding(end = 4.dp), strokeWidth = 2.dp) }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PlainCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, null, tint = Hue.accentText)
                            Text(if (bitmap == null) "从相册选一张作业照片" else "换一张照片", color = Hue.accentText, fontWeight = FontWeight.SemiBold)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OcrEngine.entries.forEach { e ->
                                SelectChip(e.label, selected = e == engine, onClick = {
                                    engine = e
                                    if (results[e] == null) run(e)
                                })
                            }
                        }
                        Text(engine.detail, color = ext.textSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            val bmp = bitmap
            if (bmp != null) {
                item {
                    PlainCard(padding = 0.dp) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .aspectRatio(bmp.width.toFloat() / bmp.height.coerceAtLeast(1))
                                .background(Color.White)
                        ) {
                            Image(bmp.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize())
                            val r = result
                            if (showBoxes && r != null) {
                                val coral = Hue.coral
                                Canvas(Modifier.fillMaxSize()) {
                                    r.lines.forEach { line ->
                                        val topLeft = Offset(line.rect.left * size.width, line.rect.top * size.height)
                                        val boxSize = Size(line.rect.width() * size.width, line.rect.height() * size.height)
                                        drawRect(coral.copy(alpha = 0.08f), topLeft, boxSize)
                                        drawRect(coral, topLeft, boxSize, style = Stroke(width = 1.5.dp.toPx()))
                                    }
                                }
                            }
                        }
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("在照片上框出识别到的文字", color = ext.textPrimary, modifier = Modifier.weight(1f))
                            Switch(checked = showBoxes, onCheckedChange = { showBoxes = it })
                        }
                    }
                }

                if (results.isNotEmpty()) {
                    item {
                        PlainCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("对比", fontWeight = FontWeight.Bold, color = ext.textPrimary)
                                OcrEngine.entries.forEach { e ->
                                    Row {
                                        Text(e.label, color = ext.textPrimary, modifier = Modifier.weight(1f))
                                        val r = results[e]
                                        Text(
                                            if (r != null) "${r.lines.size} 行 · ${String.format(Locale.CHINA, "%.1f", r.durationSeconds)} 秒" else "未识别",
                                            color = ext.textSecondary,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                }
                                if (engine.raw != defaultRaw) {
                                    TextButton(onClick = { AppConfig.ocrEngine = engine.raw }) { Text("把「${engine.label}」设为默认引擎") }
                                }
                            }
                        }
                    }
                }

                val r = result
                if (r != null) {
                    item {
                        PlainCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("识别结果（${r.engine.label}）", fontWeight = FontWeight.Bold, color = ext.textPrimary)
                                if (r.lines.isEmpty()) Text("没有识别到文字", color = ext.textSecondary)
                                SelectionContainer {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        r.lines.forEach { line ->
                                            Row {
                                                Text(line.text, color = ext.textPrimary, modifier = Modifier.weight(1f))
                                                Spacer(Modifier.size(8.dp))
                                                Text(
                                                    percentText(line.confidence),
                                                    color = if (line.confidence >= 0.8) Hue.sky else Hue.gold,
                                                    fontFamily = FontFamily.Monospace,
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                            }
                                        }
                                    }
                                }
                                HorizontalDivider(color = ext.subtleBorder)
                                val detected = SubjectDetector.classify(r.text)
                                Text(
                                    if (detected != null) "按这些文字判断科目：${detected.subject}" else "按这些文字判断不出科目",
                                    color = ext.textSecondary,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    ErrorAlertDialog(errorText = errorText, onDismiss = { errorText = null })
}
