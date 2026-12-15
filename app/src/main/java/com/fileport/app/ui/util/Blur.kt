/*
 * 源自 KernelSU 管理器（https://github.com/tiann/KernelSU，GPL-3.0），
 * Copyright (C) weishu 及贡献者，按 GPL-3.0 条款复用于 FilePort。
 */
package com.fileport.app.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 页面级模糊背景，供玻璃质感的顶栏 / 底栏 / 对话框采样。 */
val LocalPageBackdrop = compositionLocalOf<LayerBackdrop?> { null }

@Composable
fun rememberBlurBackdrop(enableBlur: Boolean): LayerBackdrop? {
    if (!enableBlur || !isRuntimeShaderSupported()) return null
    return rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
}
