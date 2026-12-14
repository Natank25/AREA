package com.area.mobile.ui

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.area.mobile.model.AppLanguage
import com.area.mobile.network.AreaApiClient
import com.area.mobile.network.RequestStatus
import com.area.mobile.ui.theme.LocalAreaExtraColors
import kotlinx.coroutines.launch

@Composable
fun StatusBadgeIcon(
    isSuccess: Boolean,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val desc = if (isSuccess) "Success" else "Error"
    Canvas(
        modifier = modifier
            .size(20.dp)
            .semantics { contentDescription = desc }
    ) {
        val strokeWidth = 2.dp.toPx()
        val radius = (size.minDimension - strokeWidth) / 2f
        drawCircle(
            color = tint,
            radius = radius,
            style = Stroke(width = strokeWidth)
        )
        if (isSuccess) {
            val path = Path().apply {
                moveTo(size.width * 0.30f, size.height * 0.52f)
                lineTo(size.width * 0.44f, size.height * 0.66f)
                lineTo(size.width * 0.72f, size.height * 0.36f)
            }
            drawPath(
                path = path,
                color = tint,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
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
fun ConnectServerScreen(
    language: AppLanguage,
    serverUrl: String,
    onServerUrlChange: (String) -> Unit,
    onContinueToAuth: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val extraColors = LocalAreaExtraColors.current
    val scope = rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf(RequestStatus.IDLE) }
    var statusMessage by remember { mutableStateOf("") }

    val isFr = language == AppLanguage.FR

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
                Text(
                    text = "AREA",
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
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
                        text = if (isFr) "Connexion au serveur" else "Connect to the server",
                        style = MaterialTheme.typography.titleLarge
                    )

                    Text(
                        text = if (isFr) {
                            "Entrez l'adresse de votre serveur AREA ou conteneur Docker (ex. http://126.0.0.1:8080/api/v1)."
                        } else {
                            "Enter your AREA backend or Docker container URL (e.g. http://126.0.0.1:8080/api/v1)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = serverUrl,
                        onValueChange = onServerUrlChange,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        shape = MaterialTheme.shapes.extraSmall,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            focusedContainerColor = MaterialTheme.colorScheme.background,
                            unfocusedContainerColor = MaterialTheme.colorScheme.background
                        ),
                        label = {
                            Text(
                                text = if (isFr) "Adresse du serveur (Docker / API)" else "Server URL (Docker / API)",
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedButton(
                        enabled = !isLoading,
                        onClick = {
                            isLoading = true
                            scope.launch {
                                val res = AreaApiClient.ping(serverUrl)
                                status = res.status
                                statusMessage = res.message
                                isLoading = false
                            }
                        },
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = when {
                                isLoading && isFr -> "Test en cours..."
                                isLoading -> "Testing..."
                                isFr -> "Tester la connexion (/ping)"
                                else -> "Test connection (/ping)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    if (status != RequestStatus.IDLE) {
                        val isOk = status == RequestStatus.SUCCESS
                        val color = if (isOk) extraColors.success else MaterialTheme.colorScheme.error
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusBadgeIcon(isSuccess = isOk, tint = color)
                            Text(
                                text = statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = color
                            )
                        }
                    }

                    Button(
                        enabled = serverUrl.isNotBlank() && !isLoading,
                        onClick = onContinueToAuth,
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
                            text = if (isFr) "Continuer vers la connexion" else "Continue to sign in",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}
