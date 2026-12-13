package com.area.mobile.com.area.mobile.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.area.mobile.com.area.mobile.network.PingState
import com.area.mobile.com.area.mobile.network.sendPing
import com.area.mobile.ui.theme.LocalAreaExtraColors
import kotlinx.coroutines.launch

enum class AppLanguage { EN, FR }

private data class ScreenStrings(
    val title: String,
    val settingsLabel: String,
    val connectionCardTitle: String,
    val serverUrlLabel: String,
    val workflowActive: String,
    val workflowPaused: String,
    val testPing: String,
    val testing: String,
    val readyMessage: String,
    val settingsTitle: String,
    val languageSection: String,
    val themeSection: String,
    val darkLabel: String,
    val lightLabel: String,
    val colorVisionSection: String,
    val defaultVisionLabel: String,
    val cvdVisionLabel: String,
    val closeLabel: String
)

private fun stringsFor(lang: AppLanguage): ScreenStrings = when (lang) {
    AppLanguage.EN -> ScreenStrings(
        title = "AREA Mobile",
        settingsLabel = "Settings",
        connectionCardTitle = "Server connection",
        serverUrlLabel = "Server URL",
        workflowActive = "Workflow active",
        workflowPaused = "Workflow paused",
        testPing = "Test /ping",
        testing = "Testing...",
        readyMessage = "Ready to test /ping",
        settingsTitle = "Settings",
        languageSection = "Language",
        themeSection = "Theme",
        darkLabel = "Dark",
        lightLabel = "Light",
        colorVisionSection = "Color vision",
        defaultVisionLabel = "Default",
        cvdVisionLabel = "Color vision mode",
        closeLabel = "Close"
    )

    AppLanguage.FR -> ScreenStrings(
        title = "AREA Mobile",
        settingsLabel = "Paramètres",
        connectionCardTitle = "Connexion serveur",
        serverUrlLabel = "URL du serveur",
        workflowActive = "Workflow actif",
        workflowPaused = "Workflow en pause",
        testPing = "Tester /ping",
        testing = "Test en cours...",
        readyMessage = "Prêt à tester /ping",
        settingsTitle = "Paramètres",
        languageSection = "Langue",
        themeSection = "Thème",
        darkLabel = "Sombre",
        lightLabel = "Clair",
        colorVisionSection = "Vision des couleurs",
        defaultVisionLabel = "Par défaut",
        cvdVisionLabel = "Mode daltonisme",
        closeLabel = "Fermer"
    )
}

@Composable
private fun SettingsGearIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(20.dp)) {
        val stroke = 2.dp.toPx()
        drawCircle(
            color = tint,
            radius = size.minDimension * 0.16f,
            style = Stroke(width = stroke)
        )
        drawCircle(
            color = tint,
            radius = size.minDimension * 0.36f,
            style = Stroke(width = stroke)
        )
    }
}

@Composable
private fun StatusIcon(
    isSuccess: Boolean,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val label = if (isSuccess) "Success" else "Error"
    Canvas(
        modifier = modifier
            .size(20.dp)
            .semantics { contentDescription = label }
    ) {
        val strokeWidth = 2.dp.toPx()
        val radius = (size.minDimension - strokeWidth) / 2f
        drawCircle(
            color = tint,
            radius = radius,
            style = Stroke(width = strokeWidth)
        )
        if (isSuccess) {
            val checkPath = Path().apply {
                moveTo(size.width * 0.30f, size.height * 0.52f)
                lineTo(size.width * 0.44f, size.height * 0.66f)
                lineTo(size.width * 0.72f, size.height * 0.36f)
            }
            drawPath(
                path = checkPath,
                color = tint,
                style = Stroke(
                    width = strokeWidth,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        } else {
            drawLine(
                color = tint,
                start = Offset(size.width * 0.5f, size.height * 0.30f),
                end = Offset(size.width * 0.5f, size.height * 0.54f),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = tint,
                radius = strokeWidth * 0.6f,
                center = Offset(size.width * 0.5f, size.height * 0.68f)
            )
        }
    }
}

@Composable
fun ServerCheckScreen(
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    darkTheme: Boolean,
    onDarkThemeChange: (Boolean) -> Unit,
    colorVisionMode: Boolean,
    onColorVisionModeChange: (Boolean) -> Unit,
    initialBaseUrl: String = "http://172.27.223.241:8080"
) {
    val strings = stringsFor(language)
    val extraColors = LocalAreaExtraColors.current
    val scope = rememberCoroutineScope()

    var baseUrl by remember { mutableStateOf(initialBaseUrl) }
    var workflowEnabled by remember { mutableStateOf(true) }
    var pingState by remember { mutableStateOf(PingState.IDLE) }
    var statusMessage by remember { mutableStateOf(strings.readyMessage) }
    var isLoading by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.title,
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = { showSettings = true },
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    SettingsGearIcon(
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Text(
                        text = strings.settingsLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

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
                    Text(
                        text = strings.connectionCardTitle,
                        style = MaterialTheme.typography.titleLarge
                    )

                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = { baseUrl = it },
                        singleLine = true,
                        shape = MaterialTheme.shapes.extraSmall,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            focusedContainerColor = MaterialTheme.colorScheme.background,
                            unfocusedContainerColor = MaterialTheme.colorScheme.background
                        ),
                        label = {
                            Text(
                                text = strings.serverUrlLabel,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (workflowEnabled) strings.workflowActive else strings.workflowPaused,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp)
                        )
                        Switch(
                            checked = workflowEnabled,
                            onCheckedChange = { workflowEnabled = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                uncheckedBorderColor = MaterialTheme.colorScheme.outline
                            )
                        )
                    }

                    Button(
                        enabled = !isLoading,
                        onClick = {
                            isLoading = true
                            scope.launch {
                                val result = sendPing(baseUrl)
                                pingState = result.state
                                statusMessage = result.message
                                isLoading = false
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
                            text = if (isLoading) strings.testing else strings.testPing,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    if (pingState != PingState.IDLE) {
                        val isOk = pingState == PingState.SUCCESS
                        val statusColor = if (isOk) {
                            extraColors.success
                        } else {
                            MaterialTheme.colorScheme.error
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusIcon(
                                isSuccess = isOk,
                                tint = statusColor
                            )
                            Text(
                                text = statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = statusColor
                            )
                        }
                    }
                }
            }
        }

        if (showSettings) {
            AlertDialog(
                onDismissRequest = { showSettings = false },
                containerColor = extraColors.surfaceOverlay,
                shape = MaterialTheme.shapes.large,
                title = {
                    Text(
                        text = strings.settingsTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = strings.languageSection,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = language == AppLanguage.EN,
                                onClick = { onLanguageChange(AppLanguage.EN) },
                                label = { Text("English", style = MaterialTheme.typography.bodySmall) },
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = language == AppLanguage.EN,
                                    borderColor = MaterialTheme.colorScheme.outline
                                )
                            )
                            FilterChip(
                                selected = language == AppLanguage.FR,
                                onClick = { onLanguageChange(AppLanguage.FR) },
                                label = { Text("Français", style = MaterialTheme.typography.bodySmall) },
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = language == AppLanguage.FR,
                                    borderColor = MaterialTheme.colorScheme.outline
                                )
                            )
                        }

                        Text(
                            text = strings.themeSection,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = darkTheme,
                                onClick = { onDarkThemeChange(true) },
                                label = { Text(strings.darkLabel, style = MaterialTheme.typography.bodySmall) },
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = darkTheme,
                                    borderColor = MaterialTheme.colorScheme.outline
                                )
                            )
                            FilterChip(
                                selected = !darkTheme,
                                onClick = { onDarkThemeChange(false) },
                                label = { Text(strings.lightLabel, style = MaterialTheme.typography.bodySmall) },
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = !darkTheme,
                                    borderColor = MaterialTheme.colorScheme.outline
                                )
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.colorVisionSection,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp)
                            )
                            Switch(
                                checked = colorVisionMode,
                                onCheckedChange = onColorVisionModeChange,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                                    uncheckedBorderColor = MaterialTheme.colorScheme.outline
                                )
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showSettings = false }) {
                        Text(
                            text = strings.closeLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        }
    }
}
