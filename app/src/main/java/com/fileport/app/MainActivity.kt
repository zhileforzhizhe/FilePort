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
import top.yukonga.miuix.kmp.basic.Scaffold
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
                // 结构与 KSU 一致：根 Scaffold 使用默认 popupHost（MiuixPopupHost），
                // 所有 GlassDialog / 下拉弹层都渲染在这里（位于采集盒之外），
                // layerBackdrop 采集盒只包页面内容，弹窗采样背景时才不会采到自己。
                Scaffold {
                    CompositionLocalProvider(LocalPageBackdrop provides pageBackdrop) {
                        Box(
                            modifier = if (pageBackdrop != null) {
                                Modifier.layerBackdrop(pageBackdrop)
                            } else {
                                Modifier
                            },
                        ) {
                            MainScreen()
                        }
                    }
                }
            }
        }
    }
}
