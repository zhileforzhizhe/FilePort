package com.fileport.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fileport.app.ui.MainScreen
import com.fileport.app.ui.theme.FilePortTheme
import com.fileport.app.ui.util.LocalPageBackdrop
import com.fileport.app.ui.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by FilePortApp.settingsState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (settings.themeMode) {
                1 -> false
                2 -> true
                else -> systemDark
            }
            FilePortTheme(darkTheme = darkTheme) {
                val pageBackdrop = rememberBlurBackdrop(enableBlur = true)
                CompositionLocalProvider(LocalPageBackdrop provides pageBackdrop) {
                    Box(
                        modifier = Modifier
                            .then(
                                if (pageBackdrop != null) {
                                    Modifier.layerBackdrop(pageBackdrop)
                                } else {
                                    Modifier
                                },
                            ),
                    ) {
                        MainScreen()
                    }
                }
            }
        }
    }
}
