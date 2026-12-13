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

            var serverUrl by remember { mutableStateOf("http://172.27.223.241:8080") }
            var currentUser by remember { mutableStateOf<String?>(null) }
            var authToken by remember { mutableStateOf<String?>(null) }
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
                        onAuthenticated = { userLabel, token ->
                            currentUser = userLabel
                            authToken = token
                            currentRoute = AppRoute.WORKFLOWS
                        },
                        onChangeServer = { currentRoute = AppRoute.CONNECT_SERVER },
                        onOpenSettings = { openSettings() }
                    )

                    AppRoute.WORKFLOWS -> WorkflowsScreen(
                        language = language,
                        userLabel = currentUser ?: "User",
                        serverUrl = serverUrl,
                        workflows = workflows,
                        onToggleWorkflow = { wfId, enabled ->
                            workflows = workflows.map { wf ->
                                if (wf.id == wfId) wf.copy(enabled = enabled) else wf
                            }
                        },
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
                            currentRoute = AppRoute.AUTH
                        },
                        onBack = { currentRoute = previousRoute }
                    )
                }
            }
        }
    }
}
