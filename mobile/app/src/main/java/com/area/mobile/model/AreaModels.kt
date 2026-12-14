package com.area.mobile.model

enum class AppLanguage { EN, FR }

enum class AppRoute {
    CONNECT_SERVER,
    AUTH,
    WORKFLOWS,
    SETTINGS
}

data class WorkflowExecution(
    val id: String,
    val status: String,
    val timestamp: String,
    val success: Boolean,
    val detail: String
)

data class AreaWorkflow(
    val id: String,
    val name: String,
    val triggerSummary: String,
    val actionSummary: String,
    val isManualTrigger: Boolean = false,
    val enabled: Boolean,
    val executions: List<WorkflowExecution> = emptyList()
)

data class AreaNotification(
    val id: String,
    val title: String,
    val body: String,
    val executionId: String?,
    val readAt: String?
)

fun samplePocWorkflows(): List<AreaWorkflow> = listOf(
    AreaWorkflow(
        id = "poc-wf-1",
        name = "Manual notify (PoC)",
        triggerSummary = "IF (area.manual): Manual trigger",
        actionSummary = "THEN (area.notify): Send in-app notification",
        isManualTrigger = true,
        enabled = true,
        executions = listOf(
            WorkflowExecution(
                id = "poc-exec-1",
                status = "SUCCEEDED",
                timestamp = "Sample • Just now",
                success = true,
                detail = "notify -> notificationId: demo-notif-01"
            )
        )
    )
)
