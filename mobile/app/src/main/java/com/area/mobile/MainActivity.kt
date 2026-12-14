package com.area.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.area.mobile.model.AppLanguage
import com.area.mobile.model.AppRoute
import com.area.mobile.model.samplePocWorkflows
import com.area.mobile.ui.AuthScreen
import com.area.mobile.ui.ConnectServerScreen
import com.area.mobile.ui.SettingsScreen
import com.area.mobile.ui.WorkflowsScreen
import com.area.mobile.ui.theme.AreaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val systemDark = isSystemInDarkTheme()
            var isDarkTheme by remember { mutableStateOf(systemDark) }
            var colorVisionMode by remember { mutableStateOf(false) }
            var language by remember { mutableStateOf(AppLanguage.EN) }

            var serverUrl by remember { mutableStateOf("http://126.0.0.1:8080/api/v1") }
            var currentUser by remember { mutableStateOf<String?>(null) }
            var authToken by remember { mutableStateOf<String?>(null) }
            var isDemoMode by remember { mutableStateOf(false) }
            var workflows by remember { mutableStateOf(samplePocWorkflows()) }

            var currentRoute by remember { mutableStateOf(AppRoute.CONNECT_SERVER) }
            var previousRoute by remember { mutableStateOf(AppRoute.CONNECT_SERVER) }

            fun openSettings() {
                previousRoute = currentRoute
                currentRoute = AppRoute.SETTINGS
            }

            BackHandler(enabled = currentRoute != AppRoute.CONNECT_SERVER) {
                currentRoute = when (currentRoute) {
                    AppRoute.SETTINGS -> previousRoute
                    AppRoute.AUTH -> AppRoute.CONNECT_SERVER
                    AppRoute.WORKFLOWS -> AppRoute.AUTH
                    AppRoute.CONNECT_SERVER -> AppRoute.CONNECT_SERVER
                }
            }

            AreaTheme(
                darkTheme = isDarkTheme,
                colorVisionMode = colorVisionMode
            ) {
                when (currentRoute) {
                    AppRoute.CONNECT_SERVER -> ConnectServerScreen(
                        language = language,
                        serverUrl = serverUrl,
                        onServerUrlChange = { serverUrl = it },
                        onContinueToAuth = { currentRoute = AppRoute.AUTH },
                        onOpenSettings = { openSettings() }
                    )

                    AppRoute.AUTH -> AuthScreen(
                        language = language,
                        serverUrl = serverUrl,
                        onAuthenticated = { username, token, demo ->
                            currentUser = username
                            authToken = token
                            isDemoMode = demo
                            workflows = if (demo) samplePocWorkflows() else emptyList()
                            currentRoute = AppRoute.WORKFLOWS
                        },
                        onChangeServer = { currentRoute = AppRoute.CONNECT_SERVER },
                        onOpenSettings = { openSettings() }
                    )

                    AppRoute.WORKFLOWS -> WorkflowsScreen(
                        language = language,
                        userLabel = currentUser ?: "User",
                        serverUrl = serverUrl,
                        authToken = authToken.orEmpty(),
                        isDemoMode = isDemoMode,
                        workflows = workflows,
                        onWorkflowsUpdated = { workflows = it },
                        onOpenSettings = { openSettings() }
                    )

                    AppRoute.SETTINGS -> SettingsScreen(
                        language = language,
                        onLanguageChange = { language = it },
                        darkTheme = isDarkTheme,
                        onDarkThemeChange = { isDarkTheme = it },
                        colorVisionMode = colorVisionMode,
                        onColorVisionModeChange = { colorVisionMode = it },
                        serverUrl = serverUrl,
                        isAuthenticated = currentUser != null,
                        onEditServer = { currentRoute = AppRoute.CONNECT_SERVER },
                        onLogout = {
                            currentUser = null
                            authToken = null
                            isDemoMode = false
                            workflows = samplePocWorkflows()
                            currentRoute = AppRoute.AUTH
                        },
                        onBack = { currentRoute = previousRoute }
                    )
                }
            }
        }
    }
}
