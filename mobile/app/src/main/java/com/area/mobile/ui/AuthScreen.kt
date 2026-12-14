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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.area.mobile.model.AppLanguage
import com.area.mobile.network.AreaApiClient
import com.area.mobile.network.RequestStatus
import com.area.mobile.ui.theme.LocalAreaExtraColors
import kotlinx.coroutines.launch

enum class AuthTab { LOGIN, REGISTER }

@Composable
fun AuthScreen(
    language: AppLanguage,
    serverUrl: String,
    onAuthenticated: (username: String, token: String, isDemoMode: Boolean) -> Unit,
    onChangeServer: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val isFr = language == AppLanguage.FR
    val extraColors = LocalAreaExtraColors.current
    val scope = rememberCoroutineScope()

    var activeTab by remember { mutableStateOf(AuthTab.LOGIN) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    var isLoading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf(RequestStatus.IDLE) }
    var statusMessage by remember { mutableStateOf("") }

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
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isFr) "Serveur cible" else "Target server",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = serverUrl,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    TextButton(
                        onClick = onChangeServer,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = if (isFr) "Changer" else "Change",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = activeTab == AuthTab.LOGIN,
                            onClick = {
                                activeTab = AuthTab.LOGIN
                                status = RequestStatus.IDLE
                            },
                            label = {
                                Text(
                                    text = if (isFr) "Connexion" else "Login",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            },
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = activeTab == AuthTab.LOGIN,
                                borderColor = MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        FilterChip(
                            selected = activeTab == AuthTab.REGISTER,
                            onClick = {
                                activeTab = AuthTab.REGISTER
                                status = RequestStatus.IDLE
                            },
                            label = {
                                Text(
                                    text = if (isFr) "Inscription" else "Register",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            },
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = activeTab == AuthTab.REGISTER,
                                borderColor = MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }

                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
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
                                text = if (isFr) "Nom d'utilisateur" else "Username",
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        singleLine = true,
                        visualTransformation = if (passwordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            TextButton(
                                onClick = { passwordVisible = !passwordVisible },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(
                                    text = when {
                                        passwordVisible && isFr -> "Masquer"
                                        passwordVisible -> "Hide"
                                        isFr -> "Afficher"
                                        else -> "Show"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        shape = MaterialTheme.shapes.extraSmall,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            focusedContainerColor = MaterialTheme.colorScheme.background,
                            unfocusedContainerColor = MaterialTheme.colorScheme.background
                        ),
                        label = {
                            Text(
                                text = if (isFr) "Mot de passe" else "Password",
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        enabled = !isLoading,
                        onClick = {
                            if (username.isBlank() || password.isBlank()) {
                                status = RequestStatus.ERROR
                                statusMessage = if (isFr) {
                                    "Veuillez renseigner le nom d'utilisateur et le mot de passe."
                                } else {
                                    "Please enter both username and password."
                                }
                                return@Button
                            }

                            isLoading = true
                            scope.launch {
                                val res = if (activeTab == AuthTab.LOGIN) {
                                    AreaApiClient.login(serverUrl, username, password)
                                } else {
                                    AreaApiClient.registerAndLogin(serverUrl, username, password)
                                }
                                status = res.status
                                statusMessage = res.message
                                val token = res.data
                                if (res.status == RequestStatus.SUCCESS && !token.isNullOrBlank()) {
                                    val meRes = AreaApiClient.getMe(serverUrl, token)
                                    val resolvedUser = meRes.data ?: username.trim()
                                    isLoading = false
                                    onAuthenticated(resolvedUser, token, false)
                                } else {
                                    isLoading = false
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
                            text = when {
                                isLoading && isFr -> "Connexion..."
                                isLoading -> "Signing in..."
                                activeTab == AuthTab.LOGIN && isFr -> "Se connecter"
                                activeTab == AuthTab.LOGIN -> "Sign in"
                                isFr -> "Créer un compte"
                                else -> "Create account"
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    OutlinedButton(
                        enabled = !isLoading,
                        onClick = {
                            val label = username.ifBlank { "demo" }
                            onAuthenticated(label, "poc-demo-token", true)
                        },
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = if (isFr) "Continuer en mode PoC (hors-ligne)" else "Continue in PoC offline mode",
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
                }
            }
        }
    }
}
