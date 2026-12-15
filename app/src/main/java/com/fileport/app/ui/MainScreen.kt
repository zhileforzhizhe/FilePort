package com.fileport.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.fileport.app.ui.component.MainPagerState
import com.fileport.app.ui.component.rememberMainPagerState
import com.fileport.app.ui.screen.about.AboutScreen
import com.fileport.app.ui.screen.home.HomePager
import com.fileport.app.ui.screen.log.LogPager
import com.fileport.app.ui.screen.settings.SettingsPager
import com.fileport.app.ui.screen.share.SharePager
import com.fileport.app.ui.util.LocalPageBackdrop
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AppSettings
import top.yukonga.miuix.kmp.icon.symbol.Document
import top.yukonga.miuix.kmp.icon.symbol.HomeScreen
import top.yukonga.miuix.kmp.icon.symbol.Share
import top.yukonga.miuix.kmp.symbol.toImageVector

private enum class BottomBarDestination(val label: String, val icon: ImageVector) {
    Home("首页", MiuixIcons.Symbol.HomeScreen.toImageVector()),
    Share("共享", MiuixIcons.Symbol.Share.toImageVector()),
    Log("日志", MiuixIcons.Symbol.Document.toImageVector()),
    Settings("设置", MiuixIcons.Symbol.AppSettings.toImageVector()),
}

@Composable
fun MainScreen() {
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { BottomBarDestination.entries.size })
    val mainPagerState = rememberMainPagerState(pagerState)
    val backdrop = LocalPageBackdrop.current
    var showAbout by rememberSaveable { mutableStateOf(false) }

    val currentPage = pagerState.currentPage
    LaunchedEffect(currentPage) {
        mainPagerState.syncPage()
    }

    BackHandler(enabled = showAbout) { showAbout = false }

    // About 覆盖层带滑入/滑出转场（与 KSU 的导航转场观感一致）
    AnimatedContent(
        targetState = showAbout,
        transitionSpec = {
            if (targetState) {
                (fadeIn(tween(240)) + slideInHorizontally(tween(240)) { it / 4 })
                    .togetherWith(fadeOut(tween(160)))
            } else {
                fadeIn(tween(240))
                    .togetherWith(fadeOut(tween(160)) + slideOutHorizontally(tween(240)) { it / 4 })
            }
        },
        label = "about",
    ) { about ->
        if (about) {
            AboutScreen(onBack = { showAbout = false })
        } else {
            MainPagerContent(
                mainPagerState = mainPagerState,
                backdrop = backdrop,
                onOpenAbout = { showAbout = true },
            )
        }
    }
}

@Composable
private fun MainPagerContent(
    mainPagerState: MainPagerState,
    backdrop: top.yukonga.miuix.kmp.blur.LayerBackdrop?,
    onOpenAbout: () -> Unit,
) {
    Scaffold(
        bottomBar = {
            Box(Modifier.fillMaxWidth()) {
                GlassNavigationBar(
                    items = BottomBarDestination.entries.map { destination ->
                        GlassNavigationItem(icon = destination.icon, label = destination.label)
                    },
                    selectedIndex = mainPagerState.selectedPage,
                    onSelect = { mainPagerState.animateToPage(it) },
                    backdrop = backdrop,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 24.dp)
                        .widthIn(max = 400.dp),
                )
            }
        },
        // 弹窗统一渲染在 MainActivity 根 Scaffold 的 MiuixPopupHost（采集盒之外）
        popupHost = {},
    ) { innerPadding ->
        val bottomPadding = innerPadding.calculateBottomPadding()
        HorizontalPager(
            state = mainPagerState.pagerState,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            when (BottomBarDestination.entries[page]) {
                BottomBarDestination.Home -> HomePager(bottomInnerPadding = bottomPadding)
                BottomBarDestination.Share -> SharePager(bottomInnerPadding = bottomPadding)
                BottomBarDestination.Log -> LogPager(bottomInnerPadding = bottomPadding)
                BottomBarDestination.Settings -> SettingsPager(
                    bottomInnerPadding = bottomPadding,
                    onOpenAbout = onOpenAbout,
                )
            }
        }
    }
}
