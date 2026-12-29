package com.divyateja.jimvro.data

import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

private const val GEMINI_MODEL = "gemini-3.8-flash"

internal fun generateGeminiText(key: String, payload: JSONObject): String {
    val (code, body) = postGemini(GEMINI_MODEL, key, payload)
    if (code !in 200..299) {
        val apiMessage = runCatching {
            JSONObject(body).getJSONObject("error").getString("message")
        }.getOrNull() ?: "Gemini request failed ($code)"
        error(geminiUserMessage(apiMessage, code))
    }
    return JSONObject(body)
        .getJSONArray("candidates")
        .getJSONObject(0)
        .getJSONObject("content")
        .getJSONArray("parts")
        .getJSONObject(0)
        .getString("text")
}

private fun postGemini(model: String, apiKey: String, payload: JSONObject): Pair<Int, String> {
    val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
    val connection = url.openConnection() as HttpURLConnection
    connection.requestMethod = "POST"
    connection.connectTimeout = 20_000
    connection.readTimeout = 45_000
    connection.doOutput = true
    connection.setRequestProperty("Content-Type", "application/json")
    connection.setRequestProperty("X-goog-api-key", apiKey)
    connection.setRequestProperty("User-Agent", "jimvro-android/0.1 (local-first diary)")
    return try {
        connection.outputStream.bufferedWriter().use { it.write(payload.toString()) }
        val code = connection.responseCode
        val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader()
            ?.use { it.readText() }
            .orEmpty()
        code to body
    } finally {
        connection.disconnect()
    }
}
