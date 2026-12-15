package com.fileport.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fileport.app.FilePortApp
import com.fileport.app.data.AppSettings
import com.fileport.app.net.AddrInfo
import com.fileport.app.net.AddrType
import com.fileport.app.net.NetUtil
import com.fileport.app.server.ServerRuntime
import com.fileport.app.server.ServerService
import com.fileport.app.util.Qr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(onAbout: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val snackbar = remember { SnackbarHostState() }

    val settings by FilePortApp.settings.settingsFlow.collectAsStateWithLifecycle()
    val running by ServerRuntime.running.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { FilePortApp.settings.ensureToken() }

    var refreshKey by remember { mutableIntStateOf(0) }
    var addrList by remember { mutableStateOf<List<AddrInfo>>(emptyList()) }
    var wan by remember { mutableStateOf<String?>(null) }

    LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) { refreshKey++ }

    LaunchedEffect(settings.token, settings.port, running, refreshKey) {
        if (!running || settings.token.isEmpty()) {
            addrList = emptyList()
            return@LaunchedEffect
        }
        withContext(Dispatchers.IO) {
            val list = NetUtil.enumerate(settings.port, settings.token)
            withContext(Dispatchers.Main) { addrList = list }
            if (list.any { it.type == AddrType.PUBLIC }) {
                val w = NetUtil.fetchWanIpv4()
                withContext(Dispatchers.Main) { wan = w }
            }
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    fun startServer() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        ServerService.start(context)
    }

    var qrAddr by remember { mutableStateOf<AddrInfo?>(null) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("FilePort") },
                actions = {
                    IconButton(onClick = onAbout) {
                        Icon(Icons.Outlined.Info, contentDescription = "关于")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                StatusCard(
                    running = running,
                    settings = settings,
                    onStart = ::startServer,
                    onStop = { ServerService.stop(context) },
                )
            }
            item {
                AddressCard(
                    running = running,
                    addrs = addrList,
                    wan = wan,
                    onRefresh = { refreshKey++ },
                    onCopy = { addr ->
                        clipboard.setText(AnnotatedString(addr.url))
                        scope.launch { snackbar.showSnackbar("链接已复制") }
                    },
                    onQr = { qrAddr = it },
                )
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("使用提示", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "在共享页添加目录，其他设备用浏览器打开上方链接即可下载。" +
                                "需要双向传文件时，在设置中开启网页上传；出门在外使用移动数据时，" +
                                "链接中的公网 IPv6 地址可被外网直接访问。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    qrAddr?.let { addr ->
        val bmp = remember(addr.url) { Qr.generate(addr.url) }
        AlertDialog(
            onDismissRequest = { qrAddr = null },
            confirmButton = {
                TextButton(onClick = { qrAddr = null }) { Text("关闭") }
            },
            title = { Text("扫码访问") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    androidx.compose.foundation.Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "二维码",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        addr.url,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        )
    }
}

@Composable
private fun StatusCard(
    running: Boolean,
    settings: AppSettings,
    onStart: () -> Unit,
    onStop: () -> Unit,
) {
    val container = if (running) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val onContainer = if (running) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = container),
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (running) Icons.Outlined.CloudUpload else Icons.Outlined.CloudOff,
                    contentDescription = null,
                    tint = onContainer,
                    modifier = Modifier.size(40.dp),
                )
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(
                        "文件服务器",
                        style = MaterialTheme.typography.titleSmall,
                        color = onContainer,
                    )
                    Text(
                        if (running) "运行中" else "已停止",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = onContainer,
                    )
                }
            }
            AnimatedVisibility(visible = running) {
                Column {
                    Spacer(Modifier.height(16.dp))
                    DetailRow("端口", settings.port.toString(), onContainer)
                    DetailRow(
                        "访问范围",
                        if (settings.allowPublic) "公网（所有人可访问）" else "仅局域网",
                        onContainer,
                    )
                    DetailRow(
                        "网页上传",
                        if (settings.allowUpload) "已开启" else "已关闭",
                        onContainer,
                    )
                    DetailRow("共享目录", "${settings.sharedDirs.size} 个", onContainer)
                    Spacer(Modifier.height(8.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = if (running) onStop else onStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                colors = if (running) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    )
                } else {
                    ButtonDefaults.buttonColors()
                },
            ) {
                Text(if (running) "停止服务器" else "启动服务器")
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = color)
        Spacer(Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = color)
    }
}

@Composable
private fun AddressCard(
    running: Boolean,
    addrs: List<AddrInfo>,
    wan: String?,
    onRefresh: () -> Unit,
    onCopy: (AddrInfo) -> Unit,
    onQr: (AddrInfo) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("访问地址", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "点击复制链接，可生成二维码分享",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "刷新")
                }
            }

            when {
                !running -> Box(Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
                    Text(
                        "启动服务器后显示可访问地址",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                addrs.isEmpty() -> Box(Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
                    Text(
                        "未检测到可用网络地址",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                else -> {
                    addrs.forEachIndexed { index, addr ->
                        val label = if (addr.type == AddrType.PUBLIC && wan != null && wan != addr.address) {
                            "NAT后"
                        } else {
                            addr.label
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TypeChip(addr.type, label)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    addr.address,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    addr.url,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = { onCopy(addr) }) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = "复制链接")
                            }
                            IconButton(onClick = { onQr(addr) }) {
                                Icon(Icons.Outlined.Share, contentDescription = "二维码")
                            }
                        }
                        if (index != addrs.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                    if (addrs.any { it.type == AddrType.PUBLIC_V6 }) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "检测到公网 IPv6：使用移动数据时外网设备可直接访问（个别运营商可能拦截入站端口）。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TypeChip(type: AddrType, label: String) {
    val (bg, fg) = if (type == AddrType.PUBLIC || type == AddrType.PUBLIC_V6) {
        MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    }
    Surface(color = bg, shape = MaterialTheme.shapes.small) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}
