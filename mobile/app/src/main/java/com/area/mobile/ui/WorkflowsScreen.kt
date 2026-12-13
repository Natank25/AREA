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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.area.mobile.model.AppLanguage
import com.area.mobile.model.AreaWorkflow
import com.area.mobile.ui.theme.LocalAreaExtraColors

@Composable
fun WorkflowsScreen(
    language: AppLanguage,
    userLabel: String,
    serverUrl: String,
    workflows: List<AreaWorkflow>,
    onToggleWorkflow: (workflowId: String, enabled: Boolean) -> Unit,
    onOpenSettings: () -> Unit
) {
    val isFr = language == AppLanguage.FR
    val extraColors = LocalAreaExtraColors.current
    var expandedWorkflowId by remember { mutableStateOf(workflows.firstOrNull()?.id) }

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
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isFr) "Mes Workflows" else "My Workflows",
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

            // Bandeau info serveur
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isFr) {
                        "Connecté à $serverUrl • Création des workflows réservée au client Web."
                    } else {
                        "Connected to $serverUrl • Workflow creation is reserved for the Web client."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }

            // Liste des workflows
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
                                onCheckedChange = { onToggleWorkflow(wf.id, it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                                    uncheckedBorderColor = MaterialTheme.colorScheme.outline
                                )
                            )
                        }

                        // Action -> Reaction
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "IF (${wf.triggerService}): " +
                                        if (isFr) wf.triggerEventFr else wf.triggerEventEn,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "THEN (${wf.actionService}): " +
                                        if (isFr) wf.actionTaskFr else wf.actionTaskEn,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Dernière activité + bouton historique
                        val lastExec = wf.executions.firstOrNull()
                        if (lastExec != null) {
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
                                        text = lastExec.timestamp,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = execColor
                                    )
                                    Text(
                                        text = if (isFr) lastExec.detailFr else lastExec.detailEn,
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
                                                text = exec.timestamp,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = execColor
                                            )
                                            Text(
                                                text = if (isFr) exec.detailFr else exec.detailEn,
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
        }
    }
}
