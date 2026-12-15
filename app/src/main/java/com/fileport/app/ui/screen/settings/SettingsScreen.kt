package com.fileport.app.ui.screen.settings

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fileport.app.FilePortApp
import com.fileport.app.server.BootReceiver
import com.fileport.app.server.ServerRuntime
import com.fileport.app.server.ServerService
import com.fileport.app.ui.util.LocalPageBackdrop
import com.fileport.app.ui.util.overScrollTopAppBar
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference

private const val GITHUB_URL = "https://github.com/zhileforzhizhe/FilePort"
private val THEME_ITEMS = listOf("跟随系统", "浅色", "深色")

@Composable
fun SettingsPager(
    bottomInnerPadding: Dp,
    onOpenAbout: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by FilePortApp.settingsState.collectAsStateWithLifecycle()
    val running by ServerRuntime.running.collectAsStateWithLifecycle()
    val scrollBehavior = MiuixScrollBehavior()
    val backdrop = LocalPageBackdrop.current

    var showPortDialog by remember { mutableStateOf(false) }
    var portInput by remember(settings.port) {
        mutableStateOf(TextFieldValue(settings.port.toString(), TextRange(settings.port.toString().length)))
    }

    fun restartIfRunning() {
        if (running) ServerService.restart(context)
    }

    Scaffold(
        topBar = {
            GlassTopAppBar(
                title = "设置",
                backdrop = backdrop,
                progressiveBlur = true,
                scrollBehavior = scrollBehavior,
            )
        },
        popupHost = {},
        contentWindowInsets = WindowInsets(0.dp),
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
                    Card(modifier = Modifier.fillMaxWidth()) {
                        ArrowPreference(
                            title = "服务端口",
                            summary = "当前端口 ${settings.port}",
                            onClick = { showPortDialog = true },
                        )
                        SwitchPreference(
                            title = "允许公网访问",
                            summary = "关闭后仅同一局域网的设备可以访问",
                            checked = settings.allowPublic,
                            onCheckedChange = {
                                scope.launch { FilePortApp.settings.setAllowPublic(it) }
                                restartIfRunning()
                            },
                        )
                        SwitchPreference(
                            title = "允许网页上传",
                            summary = "允许访客通过网页向你发送文件",
                            checked = settings.allowUpload,
                            onCheckedChange = {
                                scope.launch { FilePortApp.settings.setAllowUpload(it) }
                                restartIfRunning()
                            },
                        )
                        SwitchPreference(
                            title = "开机自启",
                            summary = "设备开机后自动启动文件服务",
                            checked = settings.autoStart,
                            onCheckedChange = { enabled ->
                                scope.launch { FilePortApp.settings.setAutoStart(enabled) }
                                setBootReceiverEnabled(context, enabled)
                            },
                        )
                    }

                    Card(modifier = Modifier.fillMaxWidth()) {
                        GlassDropdownPreference(
                            title = "主题外观",
                            summary = THEME_ITEMS.getOrElse(settings.themeMode) { THEME_ITEMS[0] },
                            items = THEME_ITEMS,
                            selectedIndex = settings.themeMode.coerceIn(0, 2),
                            onSelectedIndexChange = { index ->
                                scope.launch { FilePortApp.settings.setThemeMode(index) }
                            },
                            backdrop = backdrop,
                        )
                    }

                    Card(modifier = Modifier.fillMaxWidth()) {
                        ArrowPreference(
                            title = "关于 FilePort",
                            summary = "版本、开源许可与致谢",
                            onClick = onOpenAbout,
                        )
                        ArrowPreference(
                            title = "GitHub 仓库",
                            summary = "源码、更新与问题反馈",
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB_URL)),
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

    if (showPortDialog) {
        GlassDialog(
            show = showPortDialog,
            onDismissRequest = { showPortDialog = false },
            backdrop = backdrop,
            title = "服务端口",
        ) {
            Column {
                Text(
                    text = "范围 1024 - 65535，修改后自动重启服务",
                    fontSize = 13.sp,
                    color = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(12.dp))
                TextField(
                    value = portInput,
                    onValueChange = { portInput = it },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GlassDialogButton(
                        onClick = { showPortDialog = false },
                        modifier = Modifier.weight(1f),
                    ) { Text("取消") }
                    GlassDialogButton(
                        onClick = {
                            val p = portInput.text.trim().toIntOrNull() ?: 0
                            if (p in 1024..65535 && p != settings.port) {
                                scope.launch {
                                    FilePortApp.settings.setPort(p)
                                    restartIfRunning()
                                }
                                showPortDialog = false
                            } else if (p == settings.port) {
                                showPortDialog = false
                            } else {
                                Toast.makeText(context, "端口无效", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.weight(1f),
                        role = GlassDialogButtonRole.Primary,
                    ) { Text("保存") }
                }
            }
        }
    }
}

private fun setBootReceiverEnabled(context: Context, enabled: Boolean) {
    val pm = context.packageManager
    val comp = ComponentName(context, BootReceiver::class.java)
    pm.setComponentEnabledSetting(
        comp,
        if (enabled) {
            android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        },
        android.content.pm.PackageManager.DONT_KILL_APP,
    )
}
