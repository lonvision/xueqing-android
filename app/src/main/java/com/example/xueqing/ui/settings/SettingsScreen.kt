package com.example.xueqing.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.xueqing.model.AIProvider
import com.example.xueqing.model.AIRole
import com.example.xueqing.model.AppConfig
import com.example.xueqing.model.ProviderStore
import com.example.xueqing.ui.components.DropdownSelector

/**
 * 「设置」主页：为批改与周报分别选择 AI 服务、开启自动批改、设置年级与报告读者、自定义错误类型及查看版本信息。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onOpenProviders: () -> Unit
) {
    val providers by ProviderStore.providers.collectAsState()
    val analysisId by ProviderStore.analysisProviderId.collectAsState()
    val reportId by ProviderStore.reportProviderId.collectAsState()

    val grade by AppConfig.gradeFlow.collectAsState()
    val audience by AppConfig.audienceFlow.collectAsState()
    val autoAnalyze by AppConfig.autoAnalyzeFlow.collectAsState()
    val errorTypes by AppConfig.errorTypesFlow.collectAsState()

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

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("设置", fontWeight = FontWeight.Bold) })
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. AI 服务配置
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        tonalElevation = 1.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "AI 服务",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            DropdownSelector(
                                label = "作业批改",
                                options = providers,
                                selected = analysisProvider,
                                optionLabel = { it.name },
                                onSelect = { ProviderStore.setRoleProvider(AIRole.ANALYSIS, it.id) }
                            )
                            DropdownSelector(
                                label = "周报生成",
                                options = providers,
                                selected = reportProvider,
                                optionLabel = { it.name },
                                onSelect = { ProviderStore.setRoleProvider(AIRole.REPORT, it.id) }
                            )

                            HorizontalDivider()

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onOpenProviders)
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "管理 AI 服务",
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${providers.size} 个",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Icon(
                                    Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (analysisProvider != null && !analysisProvider.supportsVision) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = Color(0xFFD97706),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "「${analysisProvider.name}」不支持图片，不能批改作业",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFD97706)
                                    )
                                }
                            }

                            unconfiguredInUse.forEach { p ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = Color(0xFFD97706),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "「${p.name}」还没填完（模型或 API Key）",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFD97706)
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = "批改作业需要支持图片的模型；周报只处理文字，可以选更便宜的服务。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }

            // 2. 批改方式
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        tonalElevation = 1.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "批改方式",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "拍完照自动 AI 批改",
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = autoAnalyze,
                                    onCheckedChange = { AppConfig.autoAnalyze = it }
                                )
                            }
                        }
                    }
                    Text(
                        text = if (autoAnalyze) {
                            "拍完每份作业会立即加入 AI 批改队列。"
                        } else {
                            "拍完只保存照片。需要时在作业详情、今日列表、学生页或报告页点「AI 批改」，也可以手动录入结果。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }

            // 3. 教学信息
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
                            text = "教学信息",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        OutlinedTextField(
                            value = grade,
                            onValueChange = { AppConfig.grade = it },
                            label = { Text("年级（如：四年级）") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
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
            }

            // 4. 错误类型管理
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        tonalElevation = 1.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "错误类型",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )

                            errorTypes.forEachIndexed { idx, typeName ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = typeName,
                                        style = MaterialTheme.typography.bodyLarge,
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
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                HorizontalDivider()
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = newType,
                                    onValueChange = { newType = it },
                                    label = { Text("新增错误类型") },
                                    singleLine = true,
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
                                    Text("添加")
                                }
                            }

                            TextButton(
                                onClick = { AppConfig.errorTypes = AppConfig.defaultErrorTypes }
                            ) {
                                Text("恢复默认")
                            }
                        }
                    }
                    Text(
                        text = "AI 只会从这些类型中选择，这样每周的统计才可比较。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }

            // 5. 关于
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
                            text = "关于",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text("版本", modifier = Modifier.weight(1f))
                            Text(
                                text = AppConfig.appVersionText,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HorizontalDivider()
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text("http 访问", modifier = Modifier.weight(1f))
                            Text(
                                text = if (AppConfig.allowsHttp) "已允许" else "未允许",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
