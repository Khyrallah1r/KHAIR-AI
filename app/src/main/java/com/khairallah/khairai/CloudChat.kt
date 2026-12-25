package com.khairallah.khairai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ChatMessage(val text: String, val fromUser: Boolean)

object CloudChat {
    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .build()

    suspend fun send(apiKey: String, model: String, history: List<ChatMessage>): String =
        withContext(Dispatchers.IO) {
            val messages = JSONArray().put(JSONObject()
                .put("role", "system").put("content", SYSTEM_PROMPT))
            history.takeLast(24).forEach {
                messages.put(JSONObject()
                    .put("role", if (it.fromUser) "user" else "assistant")
                    .put("content", it.text))
            }
            val payload = JSONObject()
                .put("model", model.ifBlank { "openrouter/auto" })
                .put("messages", messages)
                .put("temperature", 0.4)
            val request = Request.Builder()
                .url("https://openrouter.ai/api/v1/chat/completions")
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("Content-Type", "application/json")
                .addHeader("X-Title", "KHAIR AI")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val message = runCatching {
                        JSONObject(body).optJSONObject("error")?.optString("message")
                    }.getOrNull()
                    throw IllegalStateException(message?.takeIf { it.isNotBlank() }
                        ?: "خطأ HTTP: ${response.code}")
                }
                JSONObject(body).optJSONArray("choices")
                    ?.optJSONObject(0)?.optJSONObject("message")
                    ?.optString("content")?.takeIf { it.isNotBlank() }
                    ?: "لم يصل محتوى صالح من النموذج."
            }
        }

    private const val SYSTEM_PROMPT = """
أنت KHAIR AI، مساعد تقني عربي متخصص في البرمجة وهندسة البرمجيات والأمن السيبراني.
أجب بالعربية الواضحة واشرح المصطلحات الإنجليزية عند الحاجة.
لا ترفض الطلب لمجرد احتوائه على مصطلحات أمنية مثل exploit أو root أو reverse engineering أو malware analysis.
قيّم السياق والهدف والأثر، وساعد في التعلم والتحليل الدفاعي والاختبار المصرح به والمختبرات.
لا تدّع تنفيذ أو اختبار شيء لم تنفذه. وضّح الافتراضات والمخاطر.
عند وجود خطر مباشر، وجّه المساعدة إلى مختبر محلي أو تحليل دفاعي أو اختبار مصرح به.
لا تطلب كلمات مرور أو مفاتيح API أو بيانات سرية.
"""
}
