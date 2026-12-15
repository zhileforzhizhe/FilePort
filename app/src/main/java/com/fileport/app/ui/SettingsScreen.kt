package com.fileport.app.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fileport.app.FilePortApp
import com.fileport.app.server.BootReceiver
import com.fileport.app.server.ServerRuntime
import com.fileport.app.server.ServerService
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by FilePortApp.settings.settingsFlow.collectAsStateWithLifecycle()
    val running by ServerRuntime.running.collectAsStateWithLifecycle()

    var showPortDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }

    fun restartIfRunning() {
        if (running) ServerService.restart(context)
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("设置") }) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            ) {
                Column(Modifier.padding(vertical = 8.dp)) {
                    SectionHeader("服务器")
                    SettingsItem(
                        title = "端口",
                        subtitle = "网页服务监听的端口",
                        trailing = { Text(settings.port.toString(), fontWeight = FontWeight.Medium) },
                        onClick = { showPortDialog = true },
                    )
                    SettingsItem(
                        title = "允许公网访问",
                        subtitle = "关闭后仅同网络设备可访问",
                        trailing = {
                            Switch(
                                checked = settings.allowPublic,
                                onCheckedChange = {
                                    scope.launch {
                                        FilePortApp.settings.setAllowPublic(it)
                                        restartIfRunning()
                                    }
                                },
                            )
                        },
                    )
                    SettingsItem(
                        title = "允许网页上传",
                        subtitle = "允许访问者通过网页向手机上传文件",
                        trailing = {
                            Switch(
                                checked = settings.allowUpload,
                                onCheckedChange = {
                                    scope.launch {
                                        FilePortApp.settings.setAllowUpload(it)
                                        restartIfRunning()
                                    }
                                },
                            )
                        },
                    )
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            ) {
                Column(Modifier.padding(vertical = 8.dp)) {
                    SectionHeader("通用")
                    SettingsItem(
                        title = "开机自启",
                        subtitle = "开机后自动启动文件服务",
                        trailing = {
                            Switch(
                                checked = settings.autoStart,
                                onCheckedChange = { enabled ->
                                    scope.launch { FilePortApp.settings.setAutoStart(enabled) }
                                    setBootReceiverEnabled(context, enabled)
                                },
                            )
                        },
                    )
                    SettingsItem(
                        title = "主题",
                        subtitle = "应用外观",
                        trailing = {
                            Text(
                                themeName(settings.themeMode),
                                fontWeight = FontWeight.Medium,
                            )
                        },
                        onClick = { showThemeDialog = true },
                    )
                    if (Build.VERSION.SDK_INT >= 31) {
                        SettingsItem(
                            title = "动态取色",
                            subtitle = "跟随系统壁纸取色（Android 12 及以上）",
                            trailing = {
                                Switch(
                                    checked = settings.dynamicColor,
                                    onCheckedChange = {
                                        scope.launch { FilePortApp.settings.setDynamicColor(it) }
                                    },
                                )
                            },
                        )
                    }
                }
            }

            Spacer(Modifier.padding(bottom = 12.dp))
        }
    }

    if (showPortDialog) {
        var text by remember { mutableStateOf(settings.port.toString()) }
        AlertDialog(
            onDismissRequest = { showPortDialog = false },
            title = { Text("端口") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter(Char::isDigit).take(5) },
                    label = { Text("1 - 65535") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val p = text.toIntOrNull()
                    if (p != null && p in 1..65535) {
                        scope.launch {
                            FilePortApp.settings.setPort(p)
                            restartIfRunning()
                        }
                        showPortDialog = false
                    }
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showPortDialog = false }) { Text("取消") }
            },
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("主题") },
            text = {
                Column {
                    listOf(0 to "跟随系统", 1 to "浅色", 2 to "深色").forEach { (value, name) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    scope.launch { FilePortApp.settings.setThemeMode(value) }
                                    showThemeDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = settings.themeMode == value,
                                onClick = null,
                            )
                            Spacer(Modifier.padding(4.dp))
                            Text(name)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun SettingsItem(
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.padding(4.dp))
        trailing()
        if (onClick != null) {
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun themeName(mode: Int) = when (mode) {
    1 -> "浅色"
    2 -> "深色"
    else -> "跟随系统"
}

private fun setBootReceiverEnabled(context: Context, enabled: Boolean) {
    val pm = context.packageManager
    val comp = ComponentName(context, BootReceiver::class.java)
    pm.setComponentEnabledSetting(
        comp,
        if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
        PackageManager.DONT_KILL_APP,
    )
}
