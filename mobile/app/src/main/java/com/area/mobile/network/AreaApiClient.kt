package com.area.mobile.network

import com.area.mobile.model.AreaNotification
import com.area.mobile.model.AreaWorkflow
import com.area.mobile.model.WorkflowExecution
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

enum class RequestStatus { IDLE, SUCCESS, ERROR }

data class ApiResult<T>(
    val status: RequestStatus,
    val message: String,
    val data: T? = null
)

object AreaApiClient {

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

    private fun extractErrorMessage(rawBody: String, code: Int): String {
        if (rawBody.isBlank()) return "HTTP $code"
        return try {
            val json = JSONObject(rawBody)
            val detail = json.optString("detail").takeIf { it.isNotBlank() }
                ?: json.optString("message").takeIf { it.isNotBlank() }
                ?: json.optString("title").takeIf { it.isNotBlank() }
                ?: json.optString("error").takeIf { it.isNotBlank() }
                ?: rawBody
            "HTTP $code — $detail"
        } catch (_: Exception) {
            "HTTP $code — $rawBody"
        }
    }

    private suspend fun executeRequest(
        baseUrl: String,
        path: String,
        method: String,
        token: String? = null,
        jsonBody: JSONObject? = null
    ): Triple<Int, String, String?> = withContext(Dispatchers.IO) {
        val base = normalizeBaseUrl(baseUrl)
            ?: return@withContext Triple(-1, "", "Server URL is required.")

        return@withContext try {
            val conn = (URL("$base$path").openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 6000
                readTimeout = 6000
                setRequestProperty("Accept", "application/json")
                if (!token.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer $token")
                }
                if (jsonBody != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                }
            }

            if (jsonBody != null) {
                OutputStreamWriter(conn.outputStream, StandardCharsets.UTF_8).use { writer ->
                    writer.write(jsonBody.toString())
                    writer.flush()
                }
            }

            val code = conn.responseCode
            val body = readBody(conn)
            conn.disconnect()
            Triple(code, body, null)
        } catch (e: Exception) {
            Triple(-1, "", e.message ?: "Network error")
        }
    }

    suspend fun ping(baseUrl: String): ApiResult<Unit> {
        val (code, body, err) = executeRequest(baseUrl, "/ping", "GET")
        if (err != null) {
            return ApiResult(RequestStatus.ERROR, "Connection failed ($err). Check Docker IP/port.")
        }
        return if (code in 200..299) {
            ApiResult(RequestStatus.SUCCESS, "HTTP $code — ${body.ifBlank { "pong" }}")
        } else {
            ApiResult(RequestStatus.ERROR, extractErrorMessage(body, code))
        }
    }

    // Envoie "username" et "password" (attendu par POST /auth/login)
    suspend fun login(baseUrl: String, username: String, password: String): ApiResult<String> {
        val payload = JSONObject().apply {
            put("username", username.trim())
            put("password", password)
        }
        val (code, body, err) = executeRequest(baseUrl, "/auth/login", "POST", jsonBody = payload)
        if (err != null) return ApiResult(RequestStatus.ERROR, "Login failed ($err).")
        if (code !in 200..299) return ApiResult(RequestStatus.ERROR, extractErrorMessage(body, code))

        return try {
            val json = JSONObject(body)
            val token = json.optString("token").takeIf { it.isNotBlank() }
                ?: json.optString("accessToken").takeIf { it.isNotBlank() }
            if (token != null) {
                ApiResult(RequestStatus.SUCCESS, "HTTP $code — Authenticated", data = token)
            } else {
                ApiResult(RequestStatus.ERROR, "HTTP $code — Missing token in response")
            }
        } catch (e: Exception) {
            ApiResult(RequestStatus.ERROR, "Invalid login response: ${e.message}")
        }
    }

    // POST /auth/register puis POST /auth/login pour récupérer le token
    suspend fun registerAndLogin(
        baseUrl: String,
        username: String,
        password: String
    ): ApiResult<String> {
        val payload = JSONObject().apply {
            put("username", username.trim())
            put("password", password)
        }
        val (code, body, err) = executeRequest(baseUrl, "/auth/register", "POST", jsonBody = payload)
        if (err != null) return ApiResult(RequestStatus.ERROR, "Register failed ($err).")
        if (code !in 200..299) return ApiResult(RequestStatus.ERROR, extractErrorMessage(body, code))

        return login(baseUrl, username, password)
    }

    // GET /me
    suspend fun getMe(baseUrl: String, token: String): ApiResult<String> {
        val (code, body, err) = executeRequest(baseUrl, "/me", "GET", token = token)
        if (err != null) return ApiResult(RequestStatus.ERROR, err)
        if (code !in 200..299) return ApiResult(RequestStatus.ERROR, extractErrorMessage(body, code))
        return try {
            val json = JSONObject(body)
            val name = json.optString("username").ifBlank { "user" }
            ApiResult(RequestStatus.SUCCESS, "OK", data = name)
        } catch (_: Exception) {
            ApiResult(RequestStatus.SUCCESS, "OK", data = "user")
        }
    }

    // GET /workflows + GET /workflows/{id}/executions
    suspend fun fetchWorkflowsWithExecutions(
        baseUrl: String,
        token: String
    ): ApiResult<List<AreaWorkflow>> {
        val (code, body, err) = executeRequest(baseUrl, "/workflows", "GET", token = token)
        if (err != null) return ApiResult(RequestStatus.ERROR, "Failed to load workflows ($err).")
        if (code !in 200..299) return ApiResult(RequestStatus.ERROR, extractErrorMessage(body, code))

        return try {
            val array = parseRootArray(body, "workflows", "items")
            val result = mutableListOf<AreaWorkflow>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val id = obj.optString("id")
                val name = obj.optString("name").ifBlank { "Workflow #$id" }
                val enabled = obj.optBoolean("enabled", false)

                val nodes = obj.optJSONArray("nodes")
                    ?: obj.optJSONObject("version")?.optJSONArray("nodes")
                var triggerSummary = "Action trigger"
                var actionSummary = "Reaction step"
                var isManual = false

                if (nodes != null) {
                    val actions = mutableListOf<String>()
                    val reactions = mutableListOf<String>()
                    for (n in 0 until nodes.length()) {
                        val node = nodes.getJSONObject(n)
                        val kind = node.optString("kind")
                        val typeKey = node.optString("typeKey").ifBlank { node.optString("type_key") }
                        if (kind.equals("action", ignoreCase = true)) {
                            actions.add(typeKey)
                            if (typeKey == "area.manual") isManual = true
                        } else {
                            reactions.add(typeKey)
                        }
                    }
                    if (actions.isNotEmpty()) triggerSummary = "IF: ${actions.joinToString(", ")}"
                    if (reactions.isNotEmpty()) actionSummary = "THEN: ${reactions.joinToString(" -> ")}"
                }

                val executions = if (id.isNotBlank()) {
                    fetchWorkflowExecutions(baseUrl, token, id).data.orEmpty()
                } else {
                    emptyList()
                }

                result.add(
                    AreaWorkflow(
                        id = id,
                        name = name,
                        triggerSummary = triggerSummary,
                        actionSummary = actionSummary,
                        isManualTrigger = isManual,
                        enabled = enabled,
                        executions = executions
                    )
                )
            }
            ApiResult(RequestStatus.SUCCESS, "Loaded ${result.size} workflows", data = result)
        } catch (e: Exception) {
            ApiResult(RequestStatus.ERROR, "Failed to parse workflows: ${e.message}")
        }
    }

    // POST /workflows/{id}/enable ou /disable
    suspend fun setWorkflowEnabled(
        baseUrl: String,
        token: String,
        workflowId: String,
        enabled: Boolean
    ): ApiResult<Boolean> {
        val action = if (enabled) "enable" else "disable"
        val (code, body, err) = executeRequest(
            baseUrl = baseUrl,
            path = "/workflows/$workflowId/$action",
            method = "POST",
            token = token
        )
        if (err != null) return ApiResult(RequestStatus.ERROR, "Toggle failed ($err).")
        if (code !in 200..299) return ApiResult(RequestStatus.ERROR, extractErrorMessage(body, code))

        val confirmedEnabled = try {
            JSONObject(body).optBoolean("enabled", enabled)
        } catch (_: Exception) {
            enabled
        }
        return ApiResult(RequestStatus.SUCCESS, "Updated", data = confirmedEnabled)
    }

    // POST /workflows/{id}/run -> executionId
    suspend fun runWorkflow(
        baseUrl: String,
        token: String,
        workflowId: String,
        callerName: String
    ): ApiResult<String> {
        val payload = JSONObject().apply {
            put("name", callerName.ifBlank { "Mobile user" })
        }
        val (code, body, err) = executeRequest(
            baseUrl = baseUrl,
            path = "/workflows/$workflowId/run",
            method = "POST",
            token = token,
            jsonBody = payload
        )
        if (err != null) return ApiResult(RequestStatus.ERROR, "Run failed ($err).")
        if (code !in 200..299) return ApiResult(RequestStatus.ERROR, extractErrorMessage(body, code))

        val execId = try {
            val json = JSONObject(body)
            json.optString("executionId").takeIf { it.isNotBlank() }
                ?: json.optString("id").takeIf { it.isNotBlank() }
                ?: ""
        } catch (_: Exception) {
            ""
        }
        return ApiResult(RequestStatus.SUCCESS, "Execution started ($execId)", data = execId)
    }

    // GET /workflows/{id}/executions + GET /executions/{executionId}
    suspend fun fetchWorkflowExecutions(
        baseUrl: String,
        token: String,
        workflowId: String
    ): ApiResult<List<WorkflowExecution>> {
        val (code, body, err) = executeRequest(
            baseUrl = baseUrl,
            path = "/workflows/$workflowId/executions",
            method = "GET",
            token = token
        )
        if (err != null) return ApiResult(RequestStatus.ERROR, err)
        if (code !in 200..299) return ApiResult(RequestStatus.ERROR, extractErrorMessage(body, code))

        return try {
            val array = parseRootArray(body, "executions", "items")
            val list = mutableListOf<WorkflowExecution>()
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                val execId = item.optString("id").ifBlank { item.optString("executionId") }
                var status = item.optString("status").ifBlank { "UNKNOWN" }
                val createdAt = item.optString("startedAt")
                    .ifBlank { item.optString("createdAt") }
                    .ifBlank { "Recent" }
                var detail = "Execution #$execId — $status"

                if (i < 3 && execId.isNotBlank()) {
                    val detailRes = fetchExecutionDetail(baseUrl, token, execId)
                    if (detailRes != null) {
                        status = detailRes.first
                        detail = detailRes.second
                    }
                }

                list.add(
                    WorkflowExecution(
                        id = execId,
                        status = status,
                        timestamp = createdAt,
                        success = status.equals("SUCCEEDED", ignoreCase = true),
                        detail = detail
                    )
                )
            }
            ApiResult(RequestStatus.SUCCESS, "OK", data = list)
        } catch (e: Exception) {
            ApiResult(RequestStatus.ERROR, "Parse error: ${e.message}")
        }
    }

    private suspend fun fetchExecutionDetail(
        baseUrl: String,
        token: String,
        executionId: String
    ): Pair<String, String>? {
        val (code, body, err) = executeRequest(
            baseUrl = baseUrl,
            path = "/executions/$executionId",
            method = "GET",
            token = token
        )
        if (err != null || code !in 200..299) return null
        return try {
            val json = JSONObject(body)
            val status = json.optString("status").ifBlank { "UNKNOWN" }
            val steps = json.optJSONArray("steps")
            val stepSummary = if (steps != null && steps.length() > 0) {
                val parts = mutableListOf<String>()
                for (s in 0 until steps.length()) {
                    val st = steps.getJSONObject(s)
                    val key = st.optString("nodeKey").ifBlank { st.optString("key") }
                    val stStatus = st.optString("status")
                    val output = st.opt("output")?.toString()?.takeIf { it != "null" && it.isNotBlank() }
                    parts.add(if (output != null) "$key ($stStatus): $output" else "$key ($stStatus)")
                }
                parts.joinToString(" | ")
            } else {
                "Execution #$executionId — $status"
            }
            status to stepSummary
        } catch (_: Exception) {
            null
        }
    }

    // GET /notifications + GET /notifications/unread-count
    suspend fun fetchNotifications(
        baseUrl: String,
        token: String
    ): ApiResult<Pair<Int, List<AreaNotification>>> {
        val (code, body, err) = executeRequest(baseUrl, "/notifications", "GET", token = token)
        if (err != null) return ApiResult(RequestStatus.ERROR, "Failed to load notifications ($err).")
        if (code !in 200..299) return ApiResult(RequestStatus.ERROR, extractErrorMessage(body, code))

        val (countCode, countBody, _) = executeRequest(
            baseUrl,
            "/notifications/unread-count",
            "GET",
            token = token
        )

        return try {
            val array = parseRootArray(body, "notifications", "items")
            val list = mutableListOf<AreaNotification>()
            for (i in 0 until array.length()) {
                val n = array.getJSONObject(i)
                val readAt = n.optString("readAt").takeIf { it.isNotBlank() && it != "null" }
                list.add(
                    AreaNotification(
                        id = n.optString("id"),
                        title = n.optString("title").ifBlank { "Notification" },
                        body = n.optString("body"),
                        executionId = n.optString("executionId").takeIf { it.isNotBlank() && it != "null" },
                        readAt = readAt
                    )
                )
            }
            val unreadCount = if (countCode in 200..299) {
                try {
                    JSONObject(countBody).optInt("count", list.count { it.readAt == null })
                } catch (_: Exception) {
                    list.count { it.readAt == null }
                }
            } else {
                list.count { it.readAt == null }
            }
            ApiResult(RequestStatus.SUCCESS, "OK", data = unreadCount to list)
        } catch (e: Exception) {
            ApiResult(RequestStatus.ERROR, "Notification parse error: ${e.message}")
        }
    }

    // POST /notifications/{notificationId}/read
    suspend fun markNotificationRead(
        baseUrl: String,
        token: String,
        notificationId: String
    ): ApiResult<String> {
        val (code, body, err) = executeRequest(
            baseUrl = baseUrl,
            path = "/notifications/$notificationId/read",
            method = "POST",
            token = token
        )
        if (err != null) return ApiResult(RequestStatus.ERROR, err)
        if (code !in 200..299) return ApiResult(RequestStatus.ERROR, extractErrorMessage(body, code))
        val readAt = try {
            JSONObject(body).optString("readAt").ifBlank { "read" }
        } catch (_: Exception) {
            "read"
        }
        return ApiResult(RequestStatus.SUCCESS, "Marked read", data = readAt)
    }

    private fun parseRootArray(rawBody: String, vararg keys: String): JSONArray {
        val trimmed = rawBody.trim()
        if (trimmed.startsWith("[")) return JSONArray(trimmed)
        val obj = JSONObject(trimmed)
        for (key in keys) {
            val arr = obj.optJSONArray(key)
            if (arr != null) return arr
        }
        return JSONArray()
    }
}
