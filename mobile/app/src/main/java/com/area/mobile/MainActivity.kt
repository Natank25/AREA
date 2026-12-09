package com.area.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.area.mobile.ui.AppLanguage
import com.area.mobile.ui.ServerCheckScreen
import com.area.mobile.ui.theme.AreaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val systemDark = isSystemInDarkTheme()
            var isDarkTheme by remember { mutableStateOf(systemDark) }
            var colorVisionMode by remember { mutableStateOf(false) }
            var language by remember { mutableStateOf(AppLanguage.EN) }

            AreaTheme(
                darkTheme = isDarkTheme,
                colorVisionMode = colorVisionMode
            ) {
                ServerCheckScreen(
                    language = language,
                    onLanguageChange = { language = it },
                    darkTheme = isDarkTheme,
                    onDarkThemeChange = { isDarkTheme = it },
                    colorVisionMode = colorVisionMode,
                    onColorVisionModeChange = { colorVisionMode = it }
                )
            }
        }
    }
}
