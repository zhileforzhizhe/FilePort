package com.fileport.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

/** 当前是否处于深色主题，供卡片配色等读取。 */
val LocalIsDarkTheme = staticCompositionLocalOf { false }

@Composable
@ReadOnlyComposable
fun isInDarkTheme(): Boolean = LocalIsDarkTheme.current

/**
 * Miuix 主题（与 KernelSU 管理器一致的视觉体系）。
 * 标准配色跟随系统深浅色，不做 Monet 动态取色，与 KSU 默认外观保持一致。
 */
@Composable
fun FilePortTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val controller = remember(darkTheme) {
        ThemeController(
            colorSchemeMode = if (darkTheme) ColorSchemeMode.Dark else ColorSchemeMode.Light,
            isDark = darkTheme,
        )
    }
    MiuixTheme(
        controller = controller,
        content = {
            LaunchedEffect(darkTheme) {
                val window = (context as? android.app.Activity)?.window ?: return@LaunchedEffect
                val insetsController = WindowCompat.getInsetsController(window, window.decorView)
                insetsController.isAppearanceLightStatusBars = !darkTheme
                insetsController.isAppearanceLightNavigationBars = !darkTheme
            }
            androidx.compose.runtime.CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
                content()
            }
        },
    )
}

/** 供页面判断系统深色模式的便捷入口。 */
@Composable
@ReadOnlyComposable
fun isSystemDarkTheme(): Boolean = isSystemInDarkTheme()
