package com.ofoq.app

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Responses API client using the OAuth access token granted for ChatGPT plan usage. */
class ChatGPTResponsesClient {
    private val http = OkHttpClient.Builder()
        .callTimeout(120, TimeUnit.SECONDS)
        .build()

    data class Model(val slug: String, val displayName: String)

    fun listModels(accessToken: String): List<Model> {
        val request = Request.Builder().url("https://api.openai.com/v1/models")
            .header("Authorization", "Bearer $accessToken").get().build()
        return http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Model discovery failed (HTTP ${response.code})")
            val root = JSONObject(response.body?.string() ?: error("Empty model response"))
            val models = root.optJSONArray("models") ?: org.json.JSONArray()
            (0 until models.length()).mapNotNull { index ->
                val item = models.optJSONObject(index) ?: return@mapNotNull null
                if (item.optString("visibility") != "list") return@mapNotNull null
                val slug = item.optString("slug")
                if (slug.isBlank()) null else Model(slug, item.optString("display_name", slug))
            }
        }
    }

    fun send(accessToken: String, model: String, userText: String): String {
        require(accessToken.isNotBlank() && model.isNotBlank() && userText.isNotBlank())
        val payload = JSONObject()
            .put("model", model)
            .put("input", org.json.JSONArray().put(
                JSONObject().put("role", "user").put("content", userText)
            ))
            .put("store", false)
            .put("stream", true)
        val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder().url("https://api.openai.com/v1/responses")
            .header("Authorization", "Bearer $accessToken")
            .header("Content-Type", "application/json")
            .post(body).build()
        return http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("ChatGPT request failed (HTTP ${response.code})")
            val source = response.body?.source() ?: error("Empty response stream")
            val answer = StringBuilder()
            var completed = false
            while (!source.exhausted()) {
                val line = source.readUtf8Line() ?: break
                if (!line.startsWith("data:")) continue
                val data = line.substringAfter("data:").trim()
                if (data.isEmpty() || data == "[DONE]") continue
                val event = try { JSONObject(data) } catch (_: Throwable) { continue }
                when (event.optString("type")) {
                    "response.output_text.delta" -> answer.append(event.optString("delta"))
                    "response.failed" -> error("ChatGPT rejected the request")
                    "response.incomplete", "error" -> error("ChatGPT response did not complete")
                    "response.completed" -> completed = true
                }
            }
            require(completed) { "The response stream ended before response.completed" }
            answer.toString().trim().also { require(it.isNotEmpty()) { "ChatGPT returned an empty answer" } }
        }
    }
}
