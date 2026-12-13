package com.area.mobile.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

enum class RequestStatus { IDLE, SUCCESS, ERROR }

data class ApiResult(
    val status: RequestStatus,
    val message: String,
    val token: String? = null
)

object AreaApiClient {
    private const val API_V1 = "/api/v1"

    private const val CURR_API = API_V1

    private const val LOGIN_PATH = "$CURR_API/auth/login"
    private const val REGISTER_PATH = "$CURR_API/auth/register"
    private const val PING_PATH = "$CURR_API/ping"

    private fun normalizeBaseUrl(baseUrl: String): String? {
        val clean = baseUrl.trim().removeSuffix("/")
        if (clean.isBlank()) return null
        return if (clean.startsWith("http://") || clean.startsWith("https://")) {
            clean
        } else {
            "http://$clean"
        }
    }

    private fun readBody(conn: HttpURLConnection): String {
        val stream = try {
            if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        } catch (_: Exception) {
            conn.errorStream
        }
        return stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }?.trim().orEmpty()
    }

    private fun extractMessageOrToken(rawBody: String, fallbackCode: Int): Pair<String, String?> {
        if (rawBody.isBlank()) return "HTTP $fallbackCode" to null
        return try {
            val json = JSONObject(rawBody)
            val token = json.optString("token").takeIf { it.isNotBlank() }
                ?: json.optString("accessToken").takeIf { it.isNotBlank() }
                ?: json.optString("access_token").takeIf { it.isNotBlank() }
            val msg = json.optString("message").takeIf { it.isNotBlank() }
                ?: json.optString("detail").takeIf { it.isNotBlank() }
                ?: json.optString("error").takeIf { it.isNotBlank() }
                ?: rawBody
            msg to token
        } catch (_: Exception) {
            rawBody to null
        }
    }

    suspend fun ping(baseUrl: String): ApiResult = withContext(Dispatchers.IO) {
        val base = normalizeBaseUrl(baseUrl)
            ?: return@withContext ApiResult(RequestStatus.ERROR, "Server URL is required.")

        return@withContext try {
            val conn = (URL("$base$PING_PATH").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
            }
            val code = conn.responseCode
            val body = readBody(conn)
            conn.disconnect()
            if (code in 200..299) {
                ApiResult(RequestStatus.SUCCESS, "HTTP $code — ${body.ifBlank { "pong" }}")
            } else {
                ApiResult(RequestStatus.ERROR, "HTTP $code — ${body.ifBlank { "Server error" }}")
            }
        } catch (e: Exception) {
            ApiResult(
                RequestStatus.ERROR,
                "Connection failed (${e.message ?: "network error"}). Check Docker port mapping and network."
            )
        }
    }

    suspend fun login(baseUrl: String, email: String, password: String): ApiResult =
        postJson(
            baseUrl = baseUrl,
            path = LOGIN_PATH,
            payload = JSONObject().apply {
                put("email", email.trim())
                put("password", password)
            }
        )

    suspend fun register(
        baseUrl: String,
        username: String,
        email: String,
        password: String
    ): ApiResult = postJson(
        baseUrl = baseUrl,
        path = REGISTER_PATH,
        payload = JSONObject().apply {
            put("username", username.trim())
            put("email", email.trim())
            put("password", password)
        }
    )

    private suspend fun postJson(
        baseUrl: String,
        path: String,
        payload: JSONObject
    ): ApiResult = withContext(Dispatchers.IO) {
        val base = normalizeBaseUrl(baseUrl)
            ?: return@withContext ApiResult(RequestStatus.ERROR, "Server URL is required.")

        return@withContext try {
            val conn = (URL("$base$path").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 6000
                readTimeout = 6000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Accept", "application/json")
            }

            OutputStreamWriter(conn.outputStream, StandardCharsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }

            val code = conn.responseCode
            val rawBody = readBody(conn)
            conn.disconnect()

            val (parsedMessage, token) = extractMessageOrToken(rawBody, code)
            if (code in 200..299) {
                ApiResult(
                    status = RequestStatus.SUCCESS,
                    message = "HTTP $code — $parsedMessage",
                    token = token
                )
            } else {
                ApiResult(
                    status = RequestStatus.ERROR,
                    message = "HTTP $code — $parsedMessage"
                )
            }
        } catch (e: Exception) {
            ApiResult(
                status = RequestStatus.ERROR,
                message = "Request failed (${e.message ?: "network error"})."
            )
        }
    }
}
