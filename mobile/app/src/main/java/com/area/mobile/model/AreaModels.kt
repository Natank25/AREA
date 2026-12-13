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
    val timestamp: String,
    val success: Boolean,
    val detailEn: String,
    val detailFr: String
)

data class AreaWorkflow(
    val id: String,
    val name: String,
    val triggerService: String,
    val triggerEventEn: String,
    val triggerEventFr: String,
    val actionService: String,
    val actionTaskEn: String,
    val actionTaskFr: String,
    val enabled: Boolean,
    val executions: List<WorkflowExecution>
)

fun samplePocWorkflows(): List<AreaWorkflow> = listOf(
    AreaWorkflow(
        id = "wf-1",
        name = "GitHub PR -> Discord Alert",
        triggerService = "GitHub",
        triggerEventEn = "New pull request opened on AREA",
        triggerEventFr = "Nouvelle pull request ouverte sur AREA",
        actionService = "Discord",
        actionTaskEn = "Post summary in #dev-alerts",
        actionTaskFr = "Publier un résumé dans #dev-alerts",
        enabled = true,
        executions = listOf(
            WorkflowExecution(
                id = "exec-101",
                timestamp = "Today, 00:42",
                success = true,
                detailEn = "Triggered by PR #65 -> Message sent to #dev-alerts (210 ms)",
                detailFr = "Déclenché par PR #65 -> Message envoyé dans #dev-alerts (210 ms)"
            ),
            WorkflowExecution(
                id = "exec-100",
                timestamp = "Yesterday, 19:15",
                success = true,
                detailEn = "Triggered by PR #64 -> Message sent to #dev-alerts (185 ms)",
                detailFr = "Déclenché par PR #64 -> Message envoyé dans #dev-alerts (185 ms)"
            )
        )
    ),
    AreaWorkflow(
        id = "wf-2",
        name = "Gmail Invoice -> Google Drive",
        triggerService = "Gmail",
        triggerEventEn = "Email received with subject 'Invoice'",
        triggerEventFr = "E-mail reçu avec le sujet 'Invoice'",
        actionService = "Google Drive",
        actionTaskEn = "Upload attachment to /Invoices/2026",
        actionTaskFr = "Enregistrer la pièce jointe dans /Invoices/2026",
        enabled = true,
        executions = listOf(
            WorkflowExecution(
                id = "exec-99",
                timestamp = "Yesterday, 14:08",
                success = false,
                detailEn = "OAuth token expired for Google Drive — reconnection required",
                detailFr = "Jeton OAuth expiré pour Google Drive — reconnexion requise"
            ),
            WorkflowExecution(
                id = "exec-98",
                timestamp = "Dec 11, 09:30",
                success = true,
                detailEn = "Saved invoice_dec.pdf to /Invoices/2026",
                detailFr = "Fichier invoice_dec.pdf enregistré dans /Invoices/2026"
            )
        )
    ),
    AreaWorkflow(
        id = "wf-3",
        name = "Daily Standup Reminder",
        triggerService = "Timer",
        triggerEventEn = "Every weekday at 09:50",
        triggerEventFr = "Chaque jour ouvré à 09:50",
        actionService = "Slack",
        actionTaskEn = "Send reminder in #general",
        actionTaskFr = "Envoyer un rappel dans #general",
        enabled = false,
        executions = listOf(
            WorkflowExecution(
                id = "exec-90",
                timestamp = "Dec 10, 09:50",
                success = true,
                detailEn = "Reminder delivered to #general",
                detailFr = "Rappel envoyé dans #general"
            )
        )
    )
)
