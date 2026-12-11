package com.example.xueqing.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.xueqing.model.AIProvider
import com.example.xueqing.model.AIRole
import com.example.xueqing.model.AppConfig
import com.example.xueqing.model.ProviderStore
import com.example.xueqing.ui.components.DropdownSelector
import com.example.xueqing.ui.components.FlatIcons
import com.example.xueqing.ui.components.XueQingCard
import com.example.xueqing.ui.theme.LocalXueQingColors
import com.example.xueqing.ui.theme.XueQingTokens

/**
 * 「设置」主页（暗夜星卷视觉版）：外观主题切换、双角色 AI 服务分工、自动批改、教学信息与错误类型管理。
 */
@Composable
fun SettingsScreen(
    onOpenProviders: () -> Unit,
    onOpenOcrTest: () -> Unit
) {
    val ext = LocalXueQingColors.current
    val providers by ProviderStore.providers.collectAsState()
    val analysisId by ProviderStore.analysisProviderId.collectAsState()
    val reportId by ProviderStore.reportProviderId.collectAsState()

    val grade by AppConfig.gradeFlow.collectAsState()
    val audience by AppConfig.audienceFlow.collectAsState()
    val autoAnalyze by AppConfig.autoAnalyzeFlow.collectAsState()
    val errorTypes by AppConfig.errorTypesFlow.collectAsState()
    val themeMode by AppConfig.themeModeFlow.collectAsState()
    val ocrEngineRaw by AppConfig.ocrEngineFlow.collectAsState()

    var newType by remember { mutableStateOf("") }

    val analysisProvider = remember(providers, analysisId) {
        providers.firstOrNull { it.id == analysisId } ?: providers.firstOrNull()
    }
    val reportProvider = remember(providers, reportId) {
        providers.firstOrNull { it.id == reportId } ?: providers.firstOrNull()
    }

    val unconfiguredInUse = remember(analysisProvider, reportProvider, providers) {
        buildList<AIProvider> {
            analysisProvider?.takeIf { !it.isConfigured }?.let { add(it) }
            reportProvider?.takeIf { !it.isConfigured && none { existing -> existing.id == it.id } }?.let { add(it) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.pageBackground)
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Text(
                text = "设置",
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ext.textPrimary
            )
            Text(
                text = "双模型省钱分流 · 密钥本机加密存储",
                style = MaterialTheme.typography.bodySmall,
                color = ext.textSecondary
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 0. 外观主题（跟随系统 / 星云浅境 / 暗夜星卷）
            item {
                XueQingCard {
                    Text(
                        text = "外观主题",
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.chipContent,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "system" to "跟随系统",
                            "light" to "星云浅境",
                            "dark" to "暗夜星卷"
                        ).forEach { (mode, label) ->
                            val active = themeMode == mode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(
                                        if (active) XueQingTokens.NebulaIndigo else ext.cardAltBackground
                                    )
                                    .clickable { AppConfig.themeMode = mode }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) Color.White else ext.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            // 1. AI 服务角色分工卡
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    XueQingCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = FlatIcons.Sparkle,
                                contentDescription = null,
                                tint = ext.chipContent,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "AI 服务角色分工",
                                style = MaterialTheme.typography.labelLarge,
                                color = ext.chipContent,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onOpenProviders)
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "管理 ${providers.size} 个服务",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.textSecondary
                                )
                                Icon(
                                    Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = ext.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // 左右双角色概览卡片
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(ext.cardAltBackground)
                                    .border(1.dp, ext.subtleBorder, RoundedCornerShape(14.dp))
                                    .padding(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = FlatIcons.Camera,
                                        contentDescription = null,
                                        tint = ext.textSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text("作业视觉批改", style = MaterialTheme.typography.labelSmall, color = ext.textSecondary)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = analysisProvider?.name ?: "未选择",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ext.textPrimary
                                )
                                Text(
                                    text = if (analysisProvider?.supportsVision == true) "支持图片识别" else "不支持图片",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (analysisProvider?.supportsVision == true) {
                                        XueQingTokens.EmeraldGreen
                                    } else {
                                        XueQingTokens.StarlightAmber
                                    }
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(ext.cardAltBackground)
                                    .border(1.dp, ext.subtleBorder, RoundedCornerShape(14.dp))
                                    .padding(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = FlatIcons.Document,
                                        contentDescription = null,
                                        tint = ext.textSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text("学情总结撰写", style = MaterialTheme.typography.labelSmall, color = ext.textSecondary)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = reportProvider?.name ?: "未选择",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ext.textPrimary
                                )
                                Text(
                                    text = "纯文本高性价比",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = XueQingTokens.BarSkyEnd
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        DropdownSelector(
                            label = "作业批改选用",
                            options = providers,
                            selected = analysisProvider,
                            optionLabel = { it.name },
                            onSelect = { ProviderStore.setRoleProvider(AIRole.ANALYSIS, it.id) }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        DropdownSelector(
                            label = "学情总结选用",
                            options = providers,
                            selected = reportProvider,
                            optionLabel = { it.name },
                            onSelect = { ProviderStore.setRoleProvider(AIRole.REPORT, it.id) }
                        )

                        if (analysisProvider != null && !analysisProvider.supportsVision) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = XueQingTokens.StarlightAmber,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "「${analysisProvider.name}」不支持图片，不能批改作业",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = XueQingTokens.StarlightAmber
                                )
                            }
                        }

                        unconfiguredInUse.forEach { p ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = XueQingTokens.StarlightAmber,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "「${p.name}」还没填完（模型或 API Key）",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = XueQingTokens.StarlightAmber
                                )
                            }
                        }
                    }

                    Text(
                        text = "批改作业需要支持图片的模型；学情总结只处理文字，可以选更便宜的服务。",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }
            }

            // 2. 批改方式
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    XueQingCard {
                        Text(
                            text = "批改方式",
                            style = MaterialTheme.typography.labelLarge,
                            color = ext.chipContent,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "拍完照自动 AI 批改",
                                style = MaterialTheme.typography.bodyLarge,
                                color = ext.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = autoAnalyze,
                                onCheckedChange = { AppConfig.autoAnalyze = it }
                            )
                        }
                    }
                    Text(
                        text = if (autoAnalyze) {
                            "拍完每份作业会立即加入 AI 批改队列。"
                        } else {
                            "拍完只保存照片。需要时在作业详情、今日列表、学生页或学情页点「AI 批改」，也可以手动录入结果。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }
            }

            // 本机文字识别
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    XueQingCard {
                        Text(
                            text = "本机文字识别",
                            style = MaterialTheme.typography.labelLarge,
                            color = ext.chipContent,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            com.example.xueqing.service.ocr.OcrEngine.entries.forEach { engine ->
                                com.example.xueqing.ui.components.SelectChip(
                                    text = engine.label,
                                    selected = ocrEngineRaw == engine.raw,
                                    onClick = { AppConfig.ocrEngine = engine.raw }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenOcrTest)
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "文字识别测试",
                                style = MaterialTheme.typography.bodyLarge,
                                color = ext.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Text("›", style = MaterialTheme.typography.titleLarge, color = ext.textSecondary)
                        }
                    }
                    Text(
                        text = "用于导入照片时自动识别科目，全部在手机上完成，不联网、不花 API 费用。" +
                            com.example.xueqing.service.ocr.OcrEngine.fromRaw(ocrEngineRaw).detail + "。",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }
            }

            // 3. 教学信息
            item {
                XueQingCard {
                    Text(
                        text = "教学信息",
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.chipContent,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = grade,
                        onValueChange = { AppConfig.grade = it },
                        label = { Text("年级（如：四年级）") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    val audienceOptions = listOf("家长" to "家长", "老师" to "老师自己")
                    DropdownSelector(
                        label = "报告读者",
                        options = audienceOptions,
                        selected = audienceOptions.firstOrNull { it.first == audience } ?: audienceOptions.first(),
                        optionLabel = { it.second },
                        onSelect = { AppConfig.audience = it.first }
                    )
                }
            }

            // 4. 错误类型管理
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    XueQingCard {
                        Text(
                            text = "统一错误归类标签",
                            style = MaterialTheme.typography.labelLarge,
                            color = ext.chipContent,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        errorTypes.forEachIndexed { idx, typeName ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = typeName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = ext.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        val list = errorTypes.toMutableList()
                                        val item = list.removeAt(idx)
                                        list.add(idx - 1, item)
                                        AppConfig.errorTypes = list
                                    },
                                    enabled = idx > 0
                                ) {
                                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "上移")
                                }
                                IconButton(
                                    onClick = {
                                        val list = errorTypes.toMutableList()
                                        val item = list.removeAt(idx)
                                        list.add(idx + 1, item)
                                        AppConfig.errorTypes = list
                                    },
                                    enabled = idx < errorTypes.lastIndex
                                ) {
                                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "下移")
                                }
                                IconButton(
                                    onClick = {
                                        if (errorTypes.size > 1) {
                                            AppConfig.errorTypes = errorTypes.filterIndexed { i, _ -> i != idx }
                                        }
                                    },
                                    enabled = errorTypes.size > 1
                                ) {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = "删除",
                                        tint = ext.textSecondary
                                    )
                                }
                            }
                            HorizontalDivider(color = ext.subtleBorder)
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = newType,
                                onValueChange = { newType = it },
                                label = { Text("新增错误类型") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            TextButton(
                                onClick = {
                                    val clean = newType.trim()
                                    if (clean.isNotEmpty() && !errorTypes.contains(clean)) {
                                        AppConfig.errorTypes = errorTypes + clean
                                        newType = ""
                                    }
                                }
                            ) {
                                Text("添加", fontWeight = FontWeight.Bold)
                            }
                        }

                        TextButton(
                            onClick = { AppConfig.errorTypes = AppConfig.defaultErrorTypes }
                        ) {
                            Text("恢复默认")
                        }
                    }
                    Text(
                        text = "AI 只会从这些类型中选择，这样每周的统计才可比较。",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }
            }

            // 5. 关于
            item {
                XueQingCard {
                    Text(
                        text = "关于",
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.chipContent,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text("版本", color = ext.textPrimary, modifier = Modifier.weight(1f))
                        Text(text = AppConfig.appVersionText, color = ext.textSecondary)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = ext.subtleBorder)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text("http 访问", color = ext.textPrimary, modifier = Modifier.weight(1f))
                        Text(
                            text = if (AppConfig.allowsHttp) "已允许" else "未允许",
                            color = ext.textSecondary
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }
}
