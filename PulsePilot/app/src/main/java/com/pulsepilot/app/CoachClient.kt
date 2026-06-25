package com.pulsepilot.app

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class CoachClient(private val baseUrl: String) {
    fun isConfigured() = baseUrl.startsWith("https://")

    fun ask(question: String, context: String): String {
        require(isConfigured()) { "AI backend is not configured" }
        val connection = URL("${baseUrl.trimEnd('/')}/coach").openConnection() as HttpURLConnection
        return try {
            connection.requestMethod = "POST"
            connection.setRequestProperty("Content-Type", "application/json")
            connection.connectTimeout = 15_000
            connection.readTimeout = 45_000
            connection.doOutput = true
            val body = JSONObject().put("question", question).put("context", context).toString()
            connection.outputStream.use { it.write(body.toByteArray()) }
            val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
            val response = stream.bufferedReader().use { it.readText() }
            val json = JSONObject(response)
            if (connection.responseCode !in 200..299) error(json.optString("error", "AI service error"))
            json.getString("answer")
        } finally { connection.disconnect() }
    }
}
