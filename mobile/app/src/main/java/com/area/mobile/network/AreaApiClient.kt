package com.area.mobile.com.area.mobile.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

enum class PingState { IDLE, SUCCESS, ERROR }

data class PingResult(
    val state: PingState,
    val message: String
)

suspend fun sendPing(baseUrl: String): PingResult = withContext(Dispatchers.IO) {
    val cleanBase = baseUrl.trim().removeSuffix("/")
    if (cleanBase.isBlank()) {
        return@withContext PingResult(
            state = PingState.ERROR,
            message = "Server URL is empty. Enter a valid base URL."
        )
    }
    return@withContext try {
        val conn = (URL("$cleanBase/ping").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5000
            readTimeout = 5000
        }
        val code = conn.responseCode
        val body = conn.inputStream.bufferedReader().use { it.readText() }.trim()
        conn.disconnect()
        if (code in 200..299) {
            PingResult(PingState.SUCCESS, "HTTP $code — $body")
        } else {
            PingResult(PingState.ERROR, "HTTP $code — Check server status.")
        }
    } catch (e: Exception) {
        PingResult(
            state = PingState.ERROR,
            message = "Connection failed (${e.message ?: "network error"}). Check hotspot and port 8080."
        )
    }
}
