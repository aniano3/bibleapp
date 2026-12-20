package com.example.ai

import android.content.Context
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

data class DeepSeekStreamResult(
    val content: String,
    val reasoning: String
)

/**
 * Speichert den benutzerdefinierten DeepSeek API-Key lokal in SharedPreferences.
 * Hat Vorrang vor BuildConfig.DEEPSEEK_API_KEY.
 */
object DeepSeekKeyStore {
    private const val PREFS_NAME = "sanctuary_ai_prefs"
    private const val KEY_API_KEY = "deepseek_api_key"

    @Volatile
    private var cachedKey: String? = null

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        cachedKey = prefs.getString(KEY_API_KEY, "")?.trim().orEmpty()
    }

    fun get(context: Context? = null): String {
        if (cachedKey == null && context != null) {
            init(context)
        }
        return cachedKey.orEmpty()
    }

    fun set(context: Context, key: String) {
        val trimmed = key.trim()
        cachedKey = trimmed
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_API_KEY, trimmed)
            .apply()
    }
}

/**
 * Native OkHttp streaming client for the DeepSeek Chat Completions API (OpenAI-compatible SSE).
 * Reads the API key from [DeepSeekKeyStore] (in-app settings) or falls back to BuildConfig.DEEPSEEK_API_KEY.
 */
class DeepSeekService {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun resolveApiKey(): String {
        val override = DeepSeekKeyStore.get().trim()
        return if (override.isNotEmpty()) override else BuildConfig.DEEPSEEK_API_KEY.trim()
    }

    fun isApiKeyConfigured(): Boolean {
        val key = resolveApiKey()
        return key.isNotEmpty() &&
            !key.equals("MY_DEEPSEEK_API_KEY", ignoreCase = true) &&
            !key.startsWith("YOUR_", ignoreCase = true)
    }

    suspend fun streamCompletion(
        systemPrompt: String,
        history: List<AiChatMessage>,
        model: String,
        thinkingEnabled: Boolean = true,
        temperature: Float = 0.6f,
        onDelta: (contentSoFar: String, reasoningSoFar: String) -> Unit
    ): DeepSeekStreamResult = withContext(Dispatchers.IO) {
        val apiKey = resolveApiKey()
        if (!isApiKeyConfigured()) {
            throw IllegalStateException(
                "DEEPSEEK_API_KEY ist noch nicht konfiguriert. Bitte hinterlege deinen DeepSeek API-Key in den Einstellungen."
            )
        }

        val safeModel = normalizeDeepSeekModel(model)
        val messagesArray = JSONArray()
        if (systemPrompt.isNotBlank()) {
            messagesArray.put(
                JSONObject().apply {
                    put("role", "system")
                    put("content", systemPrompt.trim())
                }
            )
        }

        // Send up to the last 24 messages to preserve rich study context cleanly
        history.takeLast(24).forEach { msg ->
            val role = if (msg.role == "assistant") "assistant" else "user"
            if (msg.content.isNotBlank()) {
                messagesArray.put(
                    JSONObject().apply {
                        put("role", role)
                        put("content", msg.content)
                    }
                )
            }
        }

        val payload = JSONObject().apply {
            put("model", safeModel)
            put("messages", messagesArray)
            put("stream", true)
            put("thinking", JSONObject().apply {
                put("type", if (thinkingEnabled) "enabled" else "disabled")
            })
            // Per DeepSeek API docs, temperature is active when thinking mode is disabled
            if (!thinkingEnabled) {
                put("temperature", temperature.coerceIn(0.0f, 1.5f).toDouble())
            }
        }

        val request = Request.Builder()
            .url(DEEPSEEK_ENDPOINT)
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .header("Accept", "text/event-stream")
            .post(payload.toString().toByteArray(Charsets.UTF_8).toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val call = client.newCall(request)
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    val errBody = runCatching { response.body?.string().orEmpty() }.getOrDefault("")
                    val detail = parseApiErrorMessage(errBody)
                    val friendly = when (response.code) {
                        401 -> "DeepSeek API-Key ungültig oder abgelaufen (401). Bitte im Secrets-Panel prüfen."
                        402 -> "DeepSeek-Guthaben aufgebraucht (402). Bitte Konto bei DeepSeek prüfen."
                        429 -> "Zu viele Anfragen an DeepSeek (429). Bitte kurz warten und erneut versuchen."
                        else -> "DeepSeek-Fehler (${response.code})${if (detail.isNotBlank()) ": $detail" else ""}"
                    }
                    throw IllegalStateException(friendly)
                }

                val body = response.body ?: throw IllegalStateException("Leere Antwort von DeepSeek erhalten.")
                val contentBuilder = StringBuilder()
                val reasoningBuilder = StringBuilder()
                var lastEmitTime = 0L

                BufferedReader(InputStreamReader(body.byteStream(), Charsets.UTF_8)).use { reader ->
                    while (true) {
                        ensureActive()
                        val line = reader.readLine() ?: break
                        val trimmed = line.trim()
                        if (!trimmed.startsWith("data:")) continue
                        val data = trimmed.removePrefix("data:").trim()
                        if (data == "[DONE]") break
                        if (data.isEmpty()) continue

                        val chunk = runCatching { JSONObject(data) }.getOrNull() ?: continue
                        val choices = chunk.optJSONArray("choices") ?: continue
                        if (choices.length() == 0) continue
                        val delta = choices.optJSONObject(0)?.optJSONObject("delta") ?: continue

                        var changed = false
                        val rc = delta.opt("reasoning_content")
                        if (rc is String && rc.isNotEmpty()) {
                            reasoningBuilder.append(rc)
                            changed = true
                        }
                        val cc = delta.opt("content")
                        if (cc is String && cc.isNotEmpty()) {
                            contentBuilder.append(cc)
                            changed = true
                        }

                        if (changed) {
                            val now = System.currentTimeMillis()
                            if (now - lastEmitTime >= 45L) {
                                lastEmitTime = now
                                onDelta(contentBuilder.toString(), reasoningBuilder.toString())
                            }
                        }
                    }
                }

                val finalContent = contentBuilder.toString().trim()
                val finalReasoning = reasoningBuilder.toString().trim()
                onDelta(finalContent, finalReasoning)

                if (finalContent.isEmpty() && finalReasoning.isEmpty()) {
                    throw IllegalStateException("DeepSeek hat eine leere Antwort zurückgegeben.")
                }
                DeepSeekStreamResult(content = finalContent, reasoning = finalReasoning)
            }
        } catch (t: Throwable) {
            call.cancel()
            throw t
        }
    }

    private fun parseApiErrorMessage(raw: String): String {
        if (raw.isBlank()) return ""
        return runCatching {
            val obj = JSONObject(raw)
            obj.optJSONObject("error")?.optString("message", "")
                ?: obj.optString("message", "")
        }.getOrDefault("").take(180)
    }

    companion object {
        private const val DEEPSEEK_ENDPOINT = "https://api.deepseek.com/chat/completions"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
