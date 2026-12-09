package com.example.xueqing.model

import android.content.Context
import android.content.SharedPreferences
import com.example.xueqing.data.KeyStoreManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * AI 接口协议类型
 */
enum class AIProviderKind(val rawValue: String, val label: String, val shortLabel: String) {
    ANTHROPIC("anthropic", "Claude（Anthropic 接口）", "Anthropic"),
    OPENAI_COMPATIBLE("openAICompatible", "OpenAI 兼容接口", "OpenAI 兼容");

    companion object {
        fun fromRaw(raw: String?): AIProviderKind =
            entries.firstOrNull { it.rawValue == raw } ?: OPENAI_COMPATIBLE
    }
}

/**
 * OpenAI 兼容接口下要求模型输出 JSON 的方式
 */
enum class JSONMode(val rawValue: String, val label: String) {
    SCHEMA("schema", "JSON Schema（最严格）"),
    OBJECT("object", "JSON 模式"),
    PROMPT("prompt", "仅靠提示词");

    companion object {
        fun fromRaw(raw: String?): JSONMode =
            entries.firstOrNull { it.rawValue == raw } ?: OBJECT
    }
}

/**
 * AI 服务使用场景角色
 */
enum class AIRole {
    ANALYSIS,
    REPORT
}

/**
 * AI 服务商配置实体
 */
data class AIProvider(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val kind: AIProviderKind,
    val baseURL: String,
    val model: String,
    val jsonMode: JSONMode = JSONMode.OBJECT,
    val supportsVision: Boolean = true
) {
    val keychainAccount: String
        get() = "apiKey.$id"

    val apiKey: String?
        get() = KeyStoreManager.load(keychainAccount)

    val isConfigured: Boolean
        get() = model.trim().isNotEmpty() && baseURL.trim().isNotEmpty() && !apiKey.isNullOrBlank()

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("kind", kind.rawValue)
        put("baseURL", baseURL)
        put("model", model)
        put("jsonMode", jsonMode.rawValue)
        put("supportsVision", supportsVision)
    }

    companion object {
        fun fromJson(obj: JSONObject): AIProvider = AIProvider(
            id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
            name = obj.optString("name", "未命名"),
            kind = AIProviderKind.fromRaw(obj.optString("kind")),
            baseURL = obj.optString("baseURL", ""),
            model = obj.optString("model", ""),
            jsonMode = JSONMode.fromRaw(obj.optString("jsonMode")),
            supportsVision = obj.optBoolean("supportsVision", true)
        )
    }
}

/**
 * 常用 AI 平台预设：预填接口地址，模型名称由用户在各平台控制台复制填入。
 */
data class AIPreset(
    val id: String,
    val name: String,
    val kind: AIProviderKind,
    val baseURL: String,
    val model: String,
    val jsonMode: JSONMode,
    val supportsVision: Boolean,
    val note: String
) {
    fun makeProvider(): AIProvider = AIProvider(
        name = name,
        kind = kind,
        baseURL = baseURL,
        model = model,
        jsonMode = jsonMode,
        supportsVision = supportsVision
    )

    companion object {
        val all: List<AIPreset> = listOf(
            AIPreset(
                id = "claude",
                name = "Claude",
                kind = AIProviderKind.ANTHROPIC,
                baseURL = "https://api.anthropic.com",
                model = "claude-opus-5-5",
                jsonMode = JSONMode.SCHEMA,
                supportsVision = true,
                note = "支持图片，结构化输出最稳定"
            ),
            AIPreset(
                id = "qwen",
                name = "通义千问",
                kind = AIProviderKind.OPENAI_COMPATIBLE,
                baseURL = "https://dashscope.aliyuncs.com/compatible-mode/v1",
                model = "",
                jsonMode = JSONMode.OBJECT,
                supportsVision = true,
                note = "阿里云百炼；批改请选带 VL（视觉）的模型"
            ),
            AIPreset(
                id = "doubao",
                name = "豆包",
                kind = AIProviderKind.OPENAI_COMPATIBLE,
                baseURL = "https://ark.cn-beijing.volces.com/api/v3",
                model = "",
                jsonMode = JSONMode.PROMPT,
                supportsVision = true,
                note = "火山方舟；模型名填控制台的模型 ID 或接入点 ID"
            ),
            AIPreset(
                id = "deepseek",
                name = "DeepSeek",
                kind = AIProviderKind.OPENAI_COMPATIBLE,
                baseURL = "https://api.deepseek.com/v1",
                model = "",
                jsonMode = JSONMode.OBJECT,
                supportsVision = false,
                note = "便宜，适合生成周报（纯文字）"
            ),
            AIPreset(
                id = "kimi",
                name = "Kimi",
                kind = AIProviderKind.OPENAI_COMPATIBLE,
                baseURL = "https://api.moonshot.cn/v1",
                model = "",
                jsonMode = JSONMode.OBJECT,
                supportsVision = true,
                note = "月之暗面；批改请选支持图片的模型"
            ),
            AIPreset(
                id = "zhipu",
                name = "智谱 GLM",
                kind = AIProviderKind.OPENAI_COMPATIBLE,
                baseURL = "https://open.bigmodel.cn/api/paas/v4",
                model = "",
                jsonMode = JSONMode.OBJECT,
                supportsVision = true,
                note = "批改请选带 V（视觉）的模型"
            ),
            AIPreset(
                id = "openai",
                name = "OpenAI",
                kind = AIProviderKind.OPENAI_COMPATIBLE,
                baseURL = "https://api.openai.com/v1",
                model = "",
                jsonMode = JSONMode.SCHEMA,
                supportsVision = true,
                note = "支持 JSON Schema"
            ),
            AIPreset(
                id = "gemini",
                name = "Gemini",
                kind = AIProviderKind.OPENAI_COMPATIBLE,
                baseURL = "https://generativelanguage.googleapis.com/v1beta/openai",
                model = "",
                jsonMode = JSONMode.OBJECT,
                supportsVision = true,
                note = "Google 的 OpenAI 兼容地址"
            ),
            AIPreset(
                id = "custom",
                name = "自定义",
                kind = AIProviderKind.OPENAI_COMPATIBLE,
                baseURL = "",
                model = "",
                jsonMode = JSONMode.PROMPT,
                supportsVision = true,
                note = "任何 OpenAI 兼容服务，或你自己的中转"
            )
        )
    }
}

/**
 * AI 服务商列表状态存储（配置存 SharedPreferences，API Key 分别加密保存在 KeyStoreManager）。
 */
object ProviderStore {
    private const val PREFS_NAME = "xueqing_providers"
    private const val KEY_PROVIDERS = "ai.providers"
    private const val KEY_ANALYSIS_ID = "ai.analysisProviderID"
    private const val KEY_REPORT_ID = "ai.reportProviderID"

    private lateinit var prefs: SharedPreferences

    private val _providers = MutableStateFlow<List<AIProvider>>(emptyList())
    val providers: StateFlow<List<AIProvider>> = _providers.asStateFlow()

    private val _analysisProviderId = MutableStateFlow<String?>(null)
    val analysisProviderId: StateFlow<String?> = _analysisProviderId.asStateFlow()

    private val _reportProviderId = MutableStateFlow<String?>(null)
    val reportProviderId: StateFlow<String?> = _reportProviderId.asStateFlow()

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val loaded = loadProviders()
        _providers.value = loaded.ifEmpty { listOf(AIPreset.all.first().makeProvider()) }
        _analysisProviderId.value = prefs.getString(KEY_ANALYSIS_ID, null)
        _reportProviderId.value = prefs.getString(KEY_REPORT_ID, null)
        persist()
    }

    fun provider(forRole: AIRole): AIProvider? {
        val targetId = when (forRole) {
            AIRole.ANALYSIS -> _analysisProviderId.value
            AIRole.REPORT -> _reportProviderId.value
        }
        return _providers.value.firstOrNull { it.id == targetId } ?: _providers.value.firstOrNull()
    }

    fun setRoleProvider(role: AIRole, id: String?) {
        when (role) {
            AIRole.ANALYSIS -> _analysisProviderId.value = id
            AIRole.REPORT -> _reportProviderId.value = id
        }
        persist()
    }

    fun upsert(provider: AIProvider) {
        val current = _providers.value.toMutableList()
        val index = current.indexOfFirst { it.id == provider.id }
        if (index >= 0) {
            current[index] = provider
        } else {
            current.add(provider)
        }
        _providers.value = current
        persist()
    }

    fun delete(provider: AIProvider) {
        if (_providers.value.size <= 1) return
        KeyStoreManager.delete(provider.keychainAccount)
        _providers.value = _providers.value.filterNot { it.id == provider.id }
        if (_analysisProviderId.value == provider.id) _analysisProviderId.value = null
        if (_reportProviderId.value == provider.id) _reportProviderId.value = null
        persist()
    }

    /** 通知 UI 刷新（如单独更新了某个服务商的 API Key 后触发状态重算） */
    fun notifyChanged() {
        _providers.value = _providers.value.toList()
    }

    private fun loadProviders(): List<AIProvider> {
        if (!::prefs.isInitialized) return emptyList()
        val raw = prefs.getString(KEY_PROVIDERS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(AIProvider.fromJson(it)) }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persist() {
        if (!::prefs.isInitialized) return
        val arr = JSONArray()
        _providers.value.forEach { arr.put(it.toJson()) }
        prefs.edit()
            .putString(KEY_PROVIDERS, arr.toString())
            .putString(KEY_ANALYSIS_ID, _analysisProviderId.value)
            .putString(KEY_REPORT_ID, _reportProviderId.value)
            .apply()
    }
}
