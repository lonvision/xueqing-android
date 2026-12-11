package com.example.xueqing.ui.settings

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.xueqing.data.KeyStoreManager
import com.example.xueqing.model.AIPreset
import com.example.xueqing.model.AIProvider
import com.example.xueqing.model.AIProviderKind
import com.example.xueqing.model.AIRole
import com.example.xueqing.model.JSONMode
import com.example.xueqing.model.ProviderStore
import com.example.xueqing.service.AIClient
import com.example.xueqing.ui.components.DropdownSelector
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private data class ProviderEditTarget(
    val provider: AIProvider,
    val isNew: Boolean
)

/**
 * AI 服务商管理列表页：查看已添加服务、从 9 大常用平台预设一键创建、编辑或删除服务。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProviderListScreen(
    onBack: () -> Unit
) {
    val providers by ProviderStore.providers.collectAsState()
    val analysisId by ProviderStore.analysisProviderId.collectAsState()
    val reportId by ProviderStore.reportProviderId.collectAsState()

    var editingTarget by remember { mutableStateOf<ProviderEditTarget?>(null) }

    val activeAnalysisId = remember(providers, analysisId) {
        ProviderStore.provider(AIRole.ANALYSIS)?.id
    }
    val activeReportId = remember(providers, reportId) {
        ProviderStore.provider(AIRole.REPORT)?.id
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AI 服务", fontWeight = FontWeight.Bold) },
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
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "已添加",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        tonalElevation = 1.dp
                    ) {
                        Column {
                            providers.forEachIndexed { idx, provider ->
                                val roles = buildList {
                                    if (activeAnalysisId == provider.id) add("批改")
                                    if (activeReportId == provider.id) add("学情总结")
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            editingTarget = ProviderEditTarget(provider, isNew = false)
                                        }
                                        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = provider.name,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Medium
                                            )
                                            roles.forEach { role ->
                                                Text(
                                                    text = role,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Medium,
                                                    modifier = Modifier
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${provider.kind.shortLabel} · ${provider.model.ifBlank { "未填模型" }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    if (provider.supportsVision) {
                                        Icon(
                                            Icons.Default.Image,
                                            contentDescription = "支持图片",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                    }
                                    if (!provider.isConfigured) {
                                        Icon(
                                            Icons.Default.ErrorOutline,
                                            contentDescription = "未填完整",
                                            tint = Color(0xFFD97706),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                    }
                                    if (providers.size > 1) {
                                        IconButton(onClick = { ProviderStore.delete(provider) }) {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = "删除服务",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                if (idx < providers.lastIndex) {
                                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                }
                            }
                        }
                    }
                    Text(
                        text = "至少保留一个服务。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "添加服务",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        tonalElevation = 1.dp
                    ) {
                        Column {
                            AIPreset.all.forEachIndexed { idx, preset ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            editingTarget = ProviderEditTarget(
                                                provider = preset.makeProvider(),
                                                isNew = true
                                            )
                                        }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.AddCircleOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = preset.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            text = preset.note,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (idx < AIPreset.all.lastIndex) {
                                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                }
                            }
                        }
                    }
                    Text(
                        text = "除 Claude 外均使用 OpenAI 兼容接口。模型名称请到对应平台控制台复制。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }
    }

    editingTarget?.let { target ->
        ProviderEditDialog(
            initial = target.provider,
            isNew = target.isNew,
            onDismiss = { editingTarget = null }
        )
    }
}

/**
 * 添加或编辑单个 AI 服务商的全屏弹窗，内置连接与 JSON 结构化输出双重实测工具。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProviderEditDialog(
    initial: AIProvider,
    isNew: Boolean,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()

    var draft by remember(initial.id) { mutableStateOf(initial) }
    var apiKey by remember(initial.id) { mutableStateOf(initial.apiKey.orEmpty()) }
    var showKey by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<String?>(null) }

    val canSave = draft.name.trim().isNotEmpty() &&
        draft.baseURL.trim().isNotEmpty() &&
        draft.model.trim().isNotEmpty()

    fun runConnectionTest() {
        testing = true
        testResult = null
        scope.launch {
            val lines = mutableListOf<String>()
            try {
                val client = AIClient.make(
                    provider = draft.copy(
                        name = draft.name.trim(),
                        baseURL = draft.baseURL.trim(),
                        model = draft.model.trim()
                    ),
                    apiKey = apiKey
                )

                val reply = client.complete(
                    system = "你是连接测试助手。",
                    text = "请只回复：连接成功",
                    maxTokens = 2000
                )
                lines.add("✅ 连接：${reply.trim().take(40)}")

                val testSchema = JSONObject().apply {
                    put("type", "object")
                    put("properties", JSONObject().apply {
                        put("answer", JSONObject().put("type", "boolean"))
                    })
                    put("required", JSONArray().put("answer"))
                    put("additionalProperties", false)
                }
                val jsonText = client.complete(
                    system = "你是连接测试助手。",
                    text = "判断 1+1 是否等于 2，按格式返回结果。",
                    schema = testSchema,
                    maxTokens = 2000
                )
                val parsed = AIClient.extractJsonObject(jsonText)
                if (!parsed.has("answer")) {
                    throw IllegalStateException("返回的 JSON 缺少 answer 字段")
                }
                val answer = parsed.getBoolean("answer")
                lines.add("✅ JSON 输出：answer = $answer")
            } catch (e: Exception) {
                lines.add("❌ ${e.message ?: "测试失败"}")
            } finally {
                testResult = lines.joinToString("\n")
                testing = false
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(if (isNew) "添加 AI 服务" else "编辑 AI 服务") },
                    navigationIcon = {
                        TextButton(onClick = onDismiss) { Text("取消") }
                    },
                    actions = {
                        TextButton(
                            onClick = {
                                val clean = draft.copy(
                                    name = draft.name.trim(),
                                    baseURL = draft.baseURL.trim(),
                                    model = draft.model.trim()
                                )
                                KeyStoreManager.save(apiKey.trim(), clean.keychainAccount)
                                ProviderStore.upsert(clean)
                                ProviderStore.notifyChanged()
                                onDismiss()
                            },
                            enabled = canSave
                        ) {
                            Text("保存", fontWeight = FontWeight.Bold)
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. 基本信息
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    tonalElevation = 1.dp
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "基本信息",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        OutlinedTextField(
                            value = draft.name,
                            onValueChange = { draft = draft.copy(name = it) },
                            label = { Text("名称") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        DropdownSelector(
                            label = "接口类型",
                            options = AIProviderKind.entries,
                            selected = draft.kind,
                            optionLabel = { it.label },
                            onSelect = { draft = draft.copy(kind = it) }
                        )
                    }
                }

                // 2. 连接信息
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
                                text = "连接",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            OutlinedTextField(
                                value = draft.baseURL,
                                onValueChange = { draft = draft.copy(baseURL = it) },
                                label = { Text("API 地址") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = draft.model,
                                onValueChange = { draft = draft.copy(model = it) },
                                label = { Text("模型名称") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = apiKey,
                                onValueChange = { apiKey = it },
                                label = { Text("API Key") },
                                singleLine = true,
                                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showKey = !showKey }) {
                                        Icon(
                                            if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (showKey) "隐藏 Key" else "显示 Key"
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.padding(horizontal = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (draft.kind == AIProviderKind.ANTHROPIC) {
                                "地址填到域名即可，例如 https://api.anthropic.com，程序会自动拼接 /v1/messages。"
                            } else {
                                "地址一般以 /v1 结尾（以平台文档为准），程序会自动拼接 /chat/completions。Key 加密保存在本机安全存储中。"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "支持 http 和 https，例如局域网地址 http://192.168.1.10:8000/v1。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (draft.baseURL.trim().lowercase().startsWith("http://")) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = Color(0xFFD97706),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "http 不加密：API Key 和作业照片会以明文传输，建议只在家里或学校的局域网内使用。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFD97706)
                                )
                            }
                        }
                    }
                }

                // 3. 模型能力与 JSON 输出方式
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
                                text = "能力",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "支持图片（可用于批改作业）",
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = draft.supportsVision,
                                    onCheckedChange = { draft = draft.copy(supportsVision = it) }
                                )
                            }
                            if (draft.kind == AIProviderKind.OPENAI_COMPATIBLE) {
                                DropdownSelector(
                                    label = "JSON 输出方式",
                                    options = JSONMode.entries,
                                    selected = draft.jsonMode,
                                    optionLabel = { it.label },
                                    onSelect = { draft = draft.copy(jsonMode = it) }
                                )
                            }
                        }
                    }
                    if (draft.kind == AIProviderKind.OPENAI_COMPATIBLE) {
                        Text(
                            text = "批改结果需要 JSON 格式。测试时如果「JSON 输出」报错，就依次换成「JSON 模式」或「仅靠提示词」。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }

                // 4. 连通性与 JSON 输出实测
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    tonalElevation = 1.dp
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = { runConnectionTest() },
                            enabled = !testing && canSave && apiKey.trim().isNotEmpty(),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            if (testing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("测试中…")
                            } else {
                                Text("测试连接与 JSON 输出")
                            }
                        }

                        if (!testResult.isNullOrBlank()) {
                            SelectionContainer {
                                Text(
                                    text = testResult.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
