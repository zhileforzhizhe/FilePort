package com.fileport.app.ui.screen.home

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.ContentScale
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fileport.app.FilePortApp
import com.fileport.app.net.AddrType
import com.fileport.app.net.NetUtil
import com.fileport.app.server.ServerRuntime
import com.fileport.app.server.ServerService
import com.fileport.app.ui.component.StatusTag
import com.fileport.app.ui.component.WarningCard
import com.fileport.app.ui.component.WarningLevel
import com.fileport.app.ui.theme.isInDarkTheme
import com.fileport.app.ui.util.LocalPageBackdrop
import com.fileport.app.ui.util.overScrollTopAppBar
import com.fileport.app.util.Qr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Scan
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.theme.MiuixTheme.isDynamicColor
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.utils.PressFeedbackType

private const val GITHUB_URL = "https://github.com/zhileforzhizhe/FilePort"

@Composable
fun HomePager(bottomInnerPadding: Dp) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val settings by FilePortApp.settingsState.collectAsStateWithLifecycle()
    val running by ServerRuntime.running.collectAsStateWithLifecycle()
    val port by ServerRuntime.port.collectAsStateWithLifecycle()
    val scrollBehavior = MiuixScrollBehavior()
    val backdrop = LocalPageBackdrop.current

    var stopConfirm by remember { mutableStateOf(false) }
    var qrUrl by remember { mutableStateOf<String?>(null) }

    val addresses by produceState(
        initialValue = emptyList<com.fileport.app.net.AddrInfo>(),
        running,
        port,
        settings.token,
    ) {
        value = if (running && settings.token.isNotEmpty()) {
            withContext(Dispatchers.IO) { NetUtil.enumerate(port, settings.token) }
        } else {
            emptyList()
        }
    }

    Scaffold(
        topBar = {
            GlassTopAppBar(
                title = "FilePort",
                backdrop = backdrop,
                progressiveBlur = true,
                scrollBehavior = scrollBehavior,
            )
        },
        popupHost = {},
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0.dp),
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .overScrollTopAppBar(scrollBehavior)
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .padding(horizontal = 12.dp),
            contentPadding = innerPadding,
            overscrollEffect = null,
        ) {
            item {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (running && addresses.isEmpty()) {
                        WarningCard(
                            message = "未检测到可用的网络地址，请检查 Wi-Fi 或移动数据",
                            level = WarningLevel.Notice,
                        )
                    }
                    StatusCard(
                        running = running,
                        port = port,
                        sharedCount = settings.sharedDirs.size,
                        onStart = { ServerService.start(context) },
                        onStop = { stopConfirm = true },
                    )
                    if (running) {
                        AddressCard(
                            addresses = addresses,
                            onCopy = { url ->
                                clipboard.setText(AnnotatedString(url))
                                Toast.makeText(context, "链接已复制", Toast.LENGTH_SHORT).show()
                            },
                            onShowQr = { url -> qrUrl = url },
                        )
                    }
                    InfoCard(
                        port = port,
                        sharedCount = settings.sharedDirs.size,
                        allowPublic = settings.allowPublic,
                    )
                    Card(modifier = Modifier.fillMaxWidth()) {
                        ArrowPreference(
                            title = "GitHub 仓库",
                            summary = "源码、更新与问题反馈",
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        android.content.Intent(
                                            android.content.Intent.ACTION_VIEW,
                                            android.net.Uri.parse(GITHUB_URL),
                                        ),
                                    )
                                }
                            },
                        )
                    }
                    Spacer(Modifier.height(bottomInnerPadding))
                }
            }
        }
    }

    if (stopConfirm) {
        GlassDialog(
            show = stopConfirm,
            onDismissRequest = { stopConfirm = false },
            backdrop = backdrop,
            title = "停止服务",
        ) {
            Text("停止后其他设备将无法访问你的文件。")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassDialogButton(
                    onClick = { stopConfirm = false },
                    modifier = Modifier.weight(1f),
                ) { Text("取消") }
                GlassDialogButton(
                    onClick = {
                        stopConfirm = false
                        ServerService.stop(context)
                    },
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Primary,
                ) { Text("停止") }
            }
        }
    }

    qrUrl?.let { url ->
        val qrBitmap by produceState(initialValue = null as android.graphics.Bitmap?, url) {
            value = withContext(Dispatchers.Default) { Qr.generate(url, 560) }
        }
        GlassDialog(
            show = qrUrl != null,
            onDismissRequest = { qrUrl = null },
            backdrop = backdrop,
            title = "扫码访问",
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                qrBitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.size(220.dp),
                        contentScale = ContentScale.Fit,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = url,
                    fontSize = 13.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GlassDialogButton(
                        onClick = { qrUrl = null },
                        modifier = Modifier.weight(1f),
                    ) { Text("关闭") }
                    GlassDialogButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(url))
                            Toast.makeText(context, "链接已复制", Toast.LENGTH_SHORT).show()
                            qrUrl = null
                        },
                        modifier = Modifier.weight(1f),
                        role = GlassDialogButtonRole.Primary,
                    ) { Text("复制链接") }
                }
            }
        }
    }
}

/** 运行状态大卡，视觉与 KSU 首页状态卡一致。 */
@Composable
private fun StatusCard(
    running: Boolean,
    port: Int,
    sharedCount: Int,
    onStart: () -> Unit,
    onStop: () -> Unit,
) {
    if (running) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.defaultColors(
                    color = when {
                        isDynamicColor -> colorScheme.secondaryContainerVariant
                        isInDarkTheme() -> Color(0xFF1A3825)
                        else -> Color(0xFFDFFAE4)
                    },
                    contentColor = if (isDynamicColor) colorScheme.onSecondaryContainerVariant else colorScheme.onSurfaceContainer,
                ),
                onClick = onStop,
                showIndication = true,
                pressFeedbackType = PressFeedbackType.Tilt,
            ) {
                Box {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .offset(27.dp, 31.dp),
                        contentAlignment = Alignment.BottomEnd,
                    ) {
                        Icon(
                            modifier = Modifier.size(110.dp),
                            imageVector = Icons.Rounded.CheckCircleOutline,
                            tint = if (isDynamicColor) {
                                colorScheme.primary.copy(alpha = 0.8f)
                            } else {
                                Color(0xFF36D167)
                            },
                            contentDescription = null,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp, 14.dp),
                        contentAlignment = Alignment.TopStart,
                    ) {
                        Column {
                            Text(
                                text = "服务运行中",
                                fontSize = 22.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(1.dp))
                            Text(
                                text = "端口 $port · 已共享 $sharedCount 个目录",
                                fontSize = 15.sp,
                            )
                        }
                    }
                }
            }
        }
    } else {
        Card(
            modifier = Modifier.fillMaxWidth(),
            onClick = onStart,
            showIndication = true,
            pressFeedbackType = PressFeedbackType.Tilt,
        ) {
            BasicComponent(
                title = "服务未运行",
                summary = "点击启动文件共享服务",
                startAction = {
                    Icon(
                        Icons.Rounded.PlayCircleOutline,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 6.dp),
                        tint = colorScheme.onBackground,
                    )
                },
            )
        }
    }
}

/** 访问地址卡：每个地址一行，标签分类 + 点击复制 + 扫码。 */
@Composable
private fun AddressCard(
    addresses: List<com.fileport.app.net.AddrInfo>,
    onCopy: (String) -> Unit,
    onShowQr: (String) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        addresses.forEach { addr ->
            BasicComponent(
                title = addr.address,
                summary = addr.url,
                endActions = {
                    StatusTag(
                        label = addr.label,
                        backgroundColor = tagBackground(addr.type),
                        contentColor = tagContent(addr.type),
                    )
                    Icon(
                        imageVector = MiuixIcons.Symbol.Scan.toImageVector(),
                        contentDescription = "扫码访问",
                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier
                            .padding(start = 10.dp)
                            .clickable { onShowQr(addr.url) },
                    )
                },
                onClick = { onCopy(addr.url) },
            )
            if (addr !== addresses.last()) {
                Spacer(Modifier.height(1.dp))
            }
        }
    }
}

@Composable
private fun tagBackground(type: AddrType): Color = when (type) {
    AddrType.LAN, AddrType.LAN_V6 -> MiuixTheme.colorScheme.secondaryContainer
    AddrType.PUBLIC, AddrType.PUBLIC_V6 -> Color(0xFF315D3E)
    AddrType.CGNAT -> MiuixTheme.colorScheme.tertiaryContainer
}

@Composable
private fun tagContent(type: AddrType): Color = when (type) {
    AddrType.LAN, AddrType.LAN_V6 -> MiuixTheme.colorScheme.onSecondaryContainer
    AddrType.PUBLIC, AddrType.PUBLIC_V6 -> Color(0xFFB8E8C5)
    AddrType.CGNAT -> MiuixTheme.colorScheme.onTertiaryContainer
}

/** 设备与端口信息卡，视觉与 KSU 首页信息卡一致。 */
@Composable
private fun InfoCard(
    port: Int,
    sharedCount: Int,
    allowPublic: Boolean,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            InfoText(
                title = "端口",
                content = port.toString(),
            )
            InfoText(
                title = "共享目录",
                content = "$sharedCount 个",
            )
            InfoText(
                title = "公网访问",
                content = if (allowPublic) "允许" else "仅限局域网",
            )
            InfoText(
                title = "设备",
                content = android.os.Build.MODEL,
                bottomPadding = 0.dp,
            )
        }
    }
}

@Composable
private fun InfoText(
    title: String,
    content: String,
    bottomPadding: Dp = 24.dp,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = bottomPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(
                text = title,
                fontSize = MiuixTheme.textStyles.headline1.fontSize,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onSurface,
            )
            Text(
                text = content,
                fontSize = MiuixTheme.textStyles.body2.fontSize,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}
