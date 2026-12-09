package com.example.xueqing.service

import android.util.Base64
import com.example.xueqing.model.AIProvider
import com.example.xueqing.model.AIProviderKind
import com.example.xueqing.model.AIRole
import com.example.xueqing.model.AppConfig
import com.example.xueqing.model.JSONMode
import com.example.xueqing.model.ProviderStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.UnknownHostException
import java.net.UnknownServiceException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

/**
 * AI 请求错误定义，提供面向教师用户的清晰中文排障说明
 */
class AIException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    companion object {
        fun noProvider() = AIException("还没有配置 AI 服务，请到「设置 → 管理 AI 服务」添加。")
        fun missingApiKey(name: String) = AIException("「$name」还没有填写 API Key。")
        fun missingModel(name: String) = AIException("「$name」还没有填写模型名称。")
        fun badUrl(url: String) = AIException("API 地址无效：$url")
        fun visionUnsupported(name: String) =
            AIException("「$name」被标记为不支持图片，不能用来批改作业。请在设置里换一个支持图片的服务。")
        fun http(code: Int, message: String) = AIException("请求失败（$code）：$message")
        fun refusal(reason: String?) =
            AIException("模型拒绝了这次请求" + (reason?.takeIf { it.isNotBlank() }?.let { "：$it" } ?: ""))
        fun truncated() = AIException("输出过长被截断，请减少照片数量后重试。")
        fun emptyResponse() = AIException("模型没有返回内容。")
        fun badResponse(detail: String) = AIException("无法解析返回结果：$detail")

        fun network(url: String, error: IOException): AIException {
            val reason = when (error) {
                is UnknownServiceException -> {
                    if (AppConfig.allowsHttp) {
                        "系统拦截了 http 请求。请检查系统网络安全策略。"
                    } else {
                        "当前安装的版本不允许 http 明文请求。"
                    }
                }
                is ConnectException, is UnknownHostException ->
                    "连不上服务器。请检查地址和端口，以及手机和服务器是否在同一网络。"
                is SocketTimeoutException ->
                    "请求超时。服务器响应太慢或网络不通。"
                is SSLException ->
                    "https 证书或加密连接有问题。自签证书的服务请改用 http 地址。"
                else -> error.localizedMessage ?: "网络连接异常"
            }
            return AIException("$reason\n请求地址：$url", error)
        }
    }
}

/**
 * 统一的 AI 调用客户端：
 * - Claude：原生 Messages API，支持结构化输出
 * - 其他平台：OpenAI 兼容 Chat Completions 接口（通义千问、豆包、DeepSeek、Kimi、智谱、OpenAI、Gemini 等）
 */
class AIClient(
    val provider: AIProvider,
    private val apiKey: String
) {
    val displayName: String
        get() = "${provider.name} · ${provider.model}"

    suspend fun complete(
        system: String,
        text: String,
        images: List<ByteArray> = emptyList(),
        schema: JSONObject? = null,
        maxTokens: Int = 16000
    ): String = withContext(Dispatchers.IO) {
        if (images.isNotEmpty() && !provider.supportsVision) {
            throw AIException.visionUnsupported(provider.name)
        }

        val request = when (provider.kind) {
            AIProviderKind.ANTHROPIC -> buildAnthropicRequest(system, text, images, schema, maxTokens)
            AIProviderKind.OPENAI_COMPATIBLE -> buildOpenAIRequest(system, text, images, schema)
        }

        val responseText: String
        val statusCode: Int
        try {
            httpClient.newCall(request).execute().use { response ->
                statusCode = response.code
                responseText = response.body?.string().orEmpty()
            }
        } catch (e: IOException) {
            throw AIException.network(request.url.toString(), e)
        }

        if (statusCode !in 200..299) {
            throw AIException.http(statusCode, parseErrorMessage(responseText))
        }

        val json = try {
            JSONObject(responseText)
        } catch (_: Exception) {
            throw AIException.badResponse("不是有效的 JSON 响应")
        }

        when (provider.kind) {
            AIProviderKind.ANTHROPIC -> parseAnthropicResponse(json)
            AIProviderKind.OPENAI_COMPATIBLE -> parseOpenAIResponse(json)
        }
    }

    // MARK: - Anthropic (Claude)

    private fun buildAnthropicRequest(
        system: String,
        text: String,
        images: List<ByteArray>,
        schema: JSONObject?,
        maxTokens: Int
    ): Request {
        val contentArr = JSONArray()
        images.forEachIndexed { index, bytes ->
            contentArr.put(JSONObject().apply {
                put("type", "text")
                put("text", "第 ${index + 1} 页：")
            })
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            contentArr.put(JSONObject().apply {
                put("type", "image")
                put("source", JSONObject().apply {
                    put("type", "base64")
                    put("media_type", "image/jpeg")
                    put("data", b64)
                })
            })
        }
        contentArr.put(JSONObject().apply {
            put("type", "text")
            put("text", text)
        })

        val message = JSONObject().apply {
            put("role", "user")
            put("content", contentArr)
        }

        val modelTrimmed = provider.model.trim()
        val bodyObj = JSONObject().apply {
            put("model", modelTrimmed)
            put("max_tokens", maxTokens)
            put("system", system)
            put("messages", JSONArray().put(message))
            if (schema != null) {
                put("output_config", JSONObject().apply {
                    put("format", JSONObject().apply {
                        put("type", "json_schema")
                        put("schema", schema)
                    })
                })
            }
        }

        val url = resolveEndpoint("v1/messages")
        val host = runCatching { URI(url).host }.getOrNull()
        val builder = Request.Builder()
            .url(url)
            .header("content-type", "application/json")
            .header("x-api-key", apiKey)
            .header("anthropic-version", "2026-10-21")

        // 官方地址才开启服务端拒答兜底（中转服务不一定支持该 beta）
        if (host == "api.anthropic.com" && fallbackModels.contains(modelTrimmed)) {
            builder.header("anthropic-beta", "server-side-fallback-2026-07-01")
            bodyObj.put("fallbacks", "default")
        }

        return builder
            .post(bodyObj.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
    }

    private fun parseAnthropicResponse(json: JSONObject): String {
        when (json.optString("stop_reason")) {
            "refusal" -> {
                val explanation = json.optJSONObject("stop_details")?.optString("explanation")
                throw AIException.refusal(explanation)
            }
            "max_tokens" -> throw AIException.truncated()
        }
        val blocks = json.optJSONArray("content") ?: JSONArray()
        val sb = StringBuilder()
        for (i in 0 until blocks.length()) {
            val block = blocks.optJSONObject(i) ?: continue
            if (block.optString("type") == "text") {
                sb.append(block.optString("text"))
            }
        }
        val result = sb.toString()
        if (result.isEmpty()) throw AIException.emptyResponse()
        return result
    }

    // MARK: - OpenAI 兼容接口

    private fun buildOpenAIRequest(
        system: String,
        text: String,
        images: List<ByteArray>,
        schema: JSONObject?
    ): Request {
        var systemText = system
        if (schema != null) {
            // 始终在提示词中写明格式要求，兼容不原生支持 JSON Schema 的服务商
            systemText += "\n\n只输出一个 JSON 对象，不要输出任何其他文字或代码块标记。JSON 必须符合以下 JSON Schema：\n" +
                schema.toString(2)
        }

        val systemMessage = JSONObject().apply {
            put("role", "system")
            put("content", systemText)
        }

        val userMessage = JSONObject().apply {
            put("role", "user")
            if (images.isEmpty()) {
                // 纯文字时直接传字符串，各家平台兼容性最好
                put("content", text)
            } else {
                val userContent = JSONArray()
                images.forEachIndexed { index, bytes ->
                    userContent.put(JSONObject().apply {
                        put("type", "text")
                        put("text", "第 ${index + 1} 页：")
                    })
                    val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    userContent.put(JSONObject().apply {
                        put("type", "image_url")
                        put("image_url", JSONObject().apply {
                            put("url", "data:image/jpeg;base64,$b64")
                        })
                    })
                }
                userContent.put(JSONObject().apply {
                    put("type", "text")
                    put("text", text)
                })
                put("content", userContent)
            }
        }

        val bodyObj = JSONObject().apply {
            put("model", provider.model.trim())
            put("messages", JSONArray().put(systemMessage).put(userMessage))
            if (schema != null) {
                when (provider.jsonMode) {
                    JSONMode.SCHEMA -> {
                        put("response_format", JSONObject().apply {
                            put("type", "json_schema")
                            put("json_schema", JSONObject().apply {
                                put("name", "result")
                                put("strict", true)
                                put("schema", schema)
                            })
                        })
                    }
                    JSONMode.OBJECT -> {
                        put("response_format", JSONObject().apply {
                            put("type", "json_object")
                        })
                    }
                    JSONMode.PROMPT -> Unit
                }
            }
        }

        val url = resolveEndpoint("chat/completions")
        return Request.Builder()
            .url(url)
            .header("content-type", "application/json")
            .header("Authorization", "Bearer $apiKey")
            .post(bodyObj.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
    }

    private fun parseOpenAIResponse(json: JSONObject): String {
        val choices = json.optJSONArray("choices")
        val choice = choices?.optJSONObject(0) ?: throw AIException.emptyResponse()
        when (choice.optString("finish_reason")) {
            "length" -> throw AIException.truncated()
            "content_filter" -> throw AIException.refusal(null)
        }
        val message = choice.optJSONObject("message")
        val rawContent = message?.opt("content")
        val text = when (rawContent) {
            is String -> rawContent
            is JSONArray -> buildString {
                for (i in 0 until rawContent.length()) {
                    append(rawContent.optJSONObject(i)?.optString("text").orEmpty())
                }
            }
            else -> ""
        }
        if (text.trim().isEmpty()) throw AIException.emptyResponse()
        return text
    }

    private fun resolveEndpoint(path: String): String {
        val raw = provider.baseURL.trim()
        val lower = raw.lowercase()
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            throw AIException.badUrl(raw)
        }
        val uri = runCatching { URI(raw) }.getOrNull()
        if (uri == null || uri.host.isNullOrBlank()) {
            throw AIException.badUrl(raw)
        }
        return raw.trimEnd('/') + "/" + path.trimStart('/')
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private val fallbackModels = setOf(
            "claude-fable-5-2",
            "claude-fable-5-1",
            "claude-opus-5-5",
            "claude-opus-5",
            "claude-sonnet-5-5"
        )

        private val httpClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(300, TimeUnit.SECONDS)
                .writeTimeout(120, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .build()
        }

        fun make(role: AIRole): AIClient {
            val provider = ProviderStore.provider(role) ?: throw AIException.noProvider()
            return make(provider, provider.apiKey.orEmpty())
        }

        fun make(provider: AIProvider, apiKey: String): AIClient {
            val cleanKey = apiKey.trim()
            if (cleanKey.isEmpty()) throw AIException.missingApiKey(provider.name)
            if (provider.model.trim().isEmpty()) throw AIException.missingModel(provider.name)
            return AIClient(provider = provider, apiKey = cleanKey)
        }

        /**
         * 从模型输出中提取 JSON 对象（兼容 ```json 代码块与前后说明文字）
         */
        fun extractJsonObject(text: String): JSONObject {
            var s = text.trim()
            val start = s.indexOf('{')
            val end = s.lastIndexOf('}')
            if (start in 0 until end) {
                s = s.substring(start, end + 1)
            }
            return try {
                JSONObject(s)
            } catch (_: Exception) {
                throw AIException.badResponse("返回的内容不是需要的 JSON 格式。可在 AI 服务设置里换一种「JSON 输出方式」或换模型。")
            }
        }

        private fun parseErrorMessage(body: String): String {
            try {
                val json = JSONObject(body)
                val err = json.opt("error")
                if (err is JSONObject) {
                    val msg = err.optString("message")
                    if (msg.isNotBlank()) return msg
                } else if (err is String && err.isNotBlank()) {
                    return err
                }
                val topMsg = json.optString("message")
                if (topMsg.isNotBlank()) return topMsg
            } catch (_: Exception) {
                // 非 JSON 错误体直接截取文本返回
            }
            return body.take(300).ifBlank { "未知错误" }
        }
    }
}
