/*
 * 源自 KernelSU 管理器（https://github.com/tiann/KernelSU，GPL-3.0），
 * Copyright (C) weishu 及贡献者，按 GPL-3.0 条款复用于 FilePort。
 */
package com.fileport.app.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.utils.overScrollVertical

/** 顶部大标题栏的弹性越界回弹效果，与 KSU 页面滚动行为一致。 */
@Composable
internal fun Modifier.overScrollTopAppBar(scrollBehavior: ScrollBehavior): Modifier {
    val state = scrollBehavior.state
    val onOffsetChanged: (Float) -> Unit = remember(state) { { state.overscrollOffset = it } }
    return overScrollVertical(onOffsetChanged = onOffsetChanged)
}
