package com.area.mobile.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.area.mobile.model.AppLanguage
import com.area.mobile.model.AreaNotification
import com.area.mobile.model.AreaWorkflow
import com.area.mobile.network.AreaApiClient
import com.area.mobile.network.RequestStatus
import com.area.mobile.ui.theme.LocalAreaExtraColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class DashboardTab { WORKFLOWS, NOTIFICATIONS }

@Composable
fun WorkflowsScreen(
    language: AppLanguage,
    userLabel: String,
    serverUrl: String,
    authToken: String,
    isDemoMode: Boolean,
    workflows: List<AreaWorkflow>,
    onWorkflowsUpdated: (List<AreaWorkflow>) -> Unit,
    onOpenSettings: () -> Unit
) {
    val isFr = language == AppLanguage.FR
    val extraColors = LocalAreaExtraColors.current
    val scope = rememberCoroutineScope()

    var activeTab by remember { mutableStateOf(DashboardTab.WORKFLOWS) }
    var expandedWorkflowId by remember { mutableStateOf(workflows.firstOrNull()?.id) }
    var notifications by remember { mutableStateOf<List<AreaNotification>>(emptyList()) }
    var unreadCount by remember { mutableIntStateOf(0) }
    var isRefreshing by remember { mutableStateOf(false) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var feedbackIsError by remember { mutableStateOf(false) }

    suspend fun refreshFromBackend() {
        if (isDemoMode) return
        isRefreshing = true
        val wfRes = AreaApiClient.fetchWorkflowsWithExecutions(serverUrl, authToken)
        if (wfRes.status == RequestStatus.SUCCESS && wfRes.data != null) {
            onWorkflowsUpdated(wfRes.data)
            if (expandedWorkflowId == null) {
                expandedWorkflowId = wfRes.data.firstOrNull()?.id
            }
        } else if (wfRes.status == RequestStatus.ERROR) {
            feedbackIsError = true
            feedbackMessage = wfRes.message
        }

        val notifRes = AreaApiClient.fetchNotifications(serverUrl, authToken)
        if (notifRes.status == RequestStatus.SUCCESS && notifRes.data != null) {
            unreadCount = notifRes.data.first
            notifications = notifRes.data.second
        }
        isRefreshing = false
    }

    LaunchedEffect(serverUrl, authToken, isDemoMode) {
        if (!isDemoMode) {
            refreshFromBackend()
        }
    }

    val activeCount = workflows.count { it.enabled }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AREA Mobile",
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (isFr) {
                            "$activeCount / ${workflows.size} actifs • $userLabel"
                        } else {
                            "$activeCount / ${workflows.size} active • $userLabel"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onOpenSettings,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = if (isFr) "Paramètres" else "Settings",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = activeTab == DashboardTab.WORKFLOWS,
                        onClick = { activeTab = DashboardTab.WORKFLOWS },
                        label = {
                            Text(
                                text = "Workflows (${workflows.size})",
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = activeTab == DashboardTab.WORKFLOWS,
                            borderColor = MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    FilterChip(
                        selected = activeTab == DashboardTab.NOTIFICATIONS,
                        onClick = { activeTab = DashboardTab.NOTIFICATIONS },
                        label = {
                            Text(
                                text = if (unreadCount > 0) {
                                    "Notifications ($unreadCount)"
                                } else {
                                    "Notifications"
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = activeTab == DashboardTab.NOTIFICATIONS,
                            borderColor = MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }

                if (!isDemoMode) {
                    TextButton(
                        enabled = !isRefreshing,
                        onClick = {
                            feedbackMessage = null
                            scope.launch { refreshFromBackend() }
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = when {
                                isRefreshing -> "..."
                                isFr -> "Actualiser"
                                else -> "Refresh"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (!feedbackMessage.isNullOrBlank()) {
                val color = if (feedbackIsError) MaterialTheme.colorScheme.error else extraColors.success
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusBadgeIcon(isSuccess = !feedbackIsError, tint = color)
                    Text(
                        text = feedbackMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = color
                    )
                }
            }

            if (activeTab == DashboardTab.WORKFLOWS) {
                if (workflows.isEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isFr) {
                                "Aucun workflow trouvé. Créez-en un sur le Web ou via POST /workflows."
                            } else {
                                "No workflows found. Create one on Web or via POST /workflows."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }

                workflows.forEach { wf ->
                    val isExpanded = expandedWorkflowId == wf.id
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 12.dp)
                                ) {
                                    Text(
                                        text = wf.name,
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                    Text(
                                        text = if (wf.enabled) {
                                            if (isFr) "Activé" else "Enabled"
                                        } else {
                                            if (isFr) "Désactivé" else "Disabled"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (wf.enabled) {
                                            extraColors.success
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }

                                Switch(
                                    checked = wf.enabled,
                                    onCheckedChange = { targetEnabled ->
                                        if (isDemoMode) {
                                            onWorkflowsUpdated(
                                                workflows.map {
                                                    if (it.id == wf.id) it.copy(enabled = targetEnabled) else it
                                                }
                                            )
                                        } else {
                                            scope.launch {
                                                val res = AreaApiClient.setWorkflowEnabled(
                                                    baseUrl = serverUrl,
                                                    token = authToken,
                                                    workflowId = wf.id,
                                                    enabled = targetEnabled
                                                )
                                                if (res.status == RequestStatus.SUCCESS) {
                                                    val finalState = res.data ?: targetEnabled
                                                    onWorkflowsUpdated(
                                                        workflows.map {
                                                            if (it.id == wf.id) it.copy(enabled = finalState) else it
                                                        }
                                                    )
                                                    feedbackIsError = false
                                                    feedbackMessage = null
                                                } else {
                                                    feedbackIsError = true
                                                    feedbackMessage = res.message
                                                }
                                            }
                                        }
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                                        uncheckedBorderColor = MaterialTheme.colorScheme.outline
                                    )
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = wf.triggerSummary,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = wf.actionSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            if (wf.enabled && !isDemoMode) {
                                Button(
                                    enabled = !isRefreshing,
                                    onClick = {
                                        scope.launch {
                                            val runRes = AreaApiClient.runWorkflow(
                                                baseUrl = serverUrl,
                                                token = authToken,
                                                workflowId = wf.id,
                                                callerName = userLabel
                                            )
                                            if (runRes.status == RequestStatus.SUCCESS) {
                                                feedbackIsError = false
                                                feedbackMessage = if (isFr) {
                                                    "Exécution lancée (${runRes.data}) — attente worker..."
                                                } else {
                                                    "Run triggered (${runRes.data}) — waiting for worker..."
                                                }
                                                delay(1300L)
                                                refreshFromBackend()
                                                feedbackMessage = if (isFr) {
                                                    "Exécution mise à jour."
                                                } else {
                                                    "Execution updated."
                                                }
                                            } else {
                                                feedbackIsError = true
                                                feedbackMessage = runRes.message
                                            }
                                        }
                                    },
                                    shape = MaterialTheme.shapes.small,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text(
                                        text = if (isFr) "Exécuter (/run)" else "Run (/run)",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            val lastExec = wf.executions.firstOrNull()
                            if (lastExec == null) {
                                Text(
                                    text = if (isFr) "Aucune exécution enregistrée." else "No executions recorded yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                val execColor = if (lastExec.success) {
                                    extraColors.success
                                } else {
                                    MaterialTheme.colorScheme.error
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    StatusBadgeIcon(isSuccess = lastExec.success, tint = execColor)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${lastExec.status} • ${lastExec.timestamp}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = execColor
                                        )
                                        Text(
                                            text = lastExec.detail,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }

                            if (wf.executions.size > 1) {
                                TextButton(
                                    onClick = {
                                        expandedWorkflowId = if (isExpanded) null else wf.id
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(
                                        text = when {
                                            isExpanded && isFr -> "Masquer l'historique"
                                            isExpanded -> "Hide execution log"
                                            isFr -> "Voir tout l'historique (${wf.executions.size})"
                                            else -> "View execution log (${wf.executions.size})"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                if (isExpanded) {
                                    wf.executions.drop(1).forEach { exec ->
                                        val execColor = if (exec.success) {
                                            extraColors.success
                                        } else {
                                            MaterialTheme.colorScheme.error
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            StatusBadgeIcon(isSuccess = exec.success, tint = execColor)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${exec.status} • ${exec.timestamp}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = execColor
                                                )
                                                Text(
                                                    text = exec.detail,
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (notifications.isEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isFr) "Aucune notification." else "No notifications.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }

                notifications.forEach { notif ->
                    val isUnread = notif.readAt == null
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (isUnread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = notif.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = if (isUnread) {
                                        if (isFr) "Non lue" else "Unread"
                                    } else {
                                        if (isFr) "Lue" else "Read"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isUnread) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }

                            if (notif.body.isNotBlank()) {
                                Text(
                                    text = notif.body,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }

                            if (!notif.executionId.isNullOrBlank()) {
                                Text(
                                    text = "executionId: ${notif.executionId}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (isUnread && !isDemoMode) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            val res = AreaApiClient.markNotificationRead(
                                                baseUrl = serverUrl,
                                                token = authToken,
                                                notificationId = notif.id
                                            )
                                            if (res.status == RequestStatus.SUCCESS) {
                                                refreshFromBackend()
                                            } else {
                                                feedbackIsError = true
                                                feedbackMessage = res.message
                                            }
                                        }
                                    },
                                    shape = MaterialTheme.shapes.small,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(
                                        text = if (isFr) "Marquer comme lue" else "Mark as read",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
