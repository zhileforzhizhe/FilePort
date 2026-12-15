package com.fileport.app.ui.screen.share

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fileport.app.FilePortApp
import com.fileport.app.ui.component.WarningCard
import com.fileport.app.ui.component.WarningLevel
import com.fileport.app.ui.util.LocalPageBackdrop
import com.fileport.app.ui.util.overScrollTopAppBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AddCircle
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.FolderFill
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import java.io.File

private const val EXTERNAL_ROOT = "/storage/emulated/0"

@Composable
fun SharePager(bottomInnerPadding: Dp) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by FilePortApp.settingsState.collectAsStateWithLifecycle()
    val scrollBehavior = MiuixScrollBehavior()
    val backdrop = LocalPageBackdrop.current

    var hasPerm by remember { mutableStateOf(hasStoragePermission()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { hasPerm = hasStoragePermission() }

    var showPicker by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<String?>(null) }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { hasPerm = hasStoragePermission() }

    fun requestPerm() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                context.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:${context.packageName}"),
                    ),
                )
            } catch (_: Throwable) {
                context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        } else {
            permLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE,
                ),
            )
        }
    }

    fun openAdd() {
        if (!hasPerm) {
            Toast.makeText(context, "请先授予文件访问权限", Toast.LENGTH_SHORT).show()
        } else {
            showPicker = true
        }
    }

    Scaffold(
        topBar = {
            GlassTopAppBar(
                title = "共享",
                backdrop = backdrop,
                progressiveBlur = true,
                scrollBehavior = scrollBehavior,
                actions = {
                    GlassIconButton(onClick = ::openAdd) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.AddCircle.toImageVector(),
                            contentDescription = "添加共享目录",
                            tint = colorScheme.onBackground,
                        )
                    }
                },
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
                    if (!hasPerm) {
                        WarningCard(
                            message = "需要「所有文件访问」权限，仅用于目录选择与文件服务",
                            level = WarningLevel.Error,
                        )
                        Card(modifier = Modifier.fillMaxWidth()) {
                            BasicComponent(
                                title = "去授权",
                                summary = "共享手机目录需要读取存储的权限",
                                onClick = ::requestPerm,
                            )
                        }
                    }
                    if (settings.sharedDirs.isEmpty()) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 40.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = MiuixIcons.Symbol.FolderFill.toImageVector(),
                                        contentDescription = null,
                                        tint = colorScheme.onSurfaceVariantSummary,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "还没有共享目录，点右上角添加",
                                        fontSize = 14.sp,
                                        color = colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }
                    } else {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            settings.sharedDirs.forEachIndexed { index, dir ->
                                BasicComponent(
                                    title = dir.alias,
                                    summary = dir.path,
                                    startAction = {
                                        Icon(
                                            imageVector = MiuixIcons.Symbol.FolderFill.toImageVector(),
                                            contentDescription = null,
                                            modifier = Modifier.padding(end = 16.dp),
                                            tint = colorScheme.onBackground,
                                        )
                                    },
                                    endActions = {
                                        Icon(
                                            imageVector = MiuixIcons.Symbol.Delete.toImageVector(),
                                            contentDescription = "移除共享",
                                            tint = colorScheme.onSurfaceVariantSummary,
                                            modifier = Modifier
                                                .padding(start = 8.dp)
                                                .clickable { pendingDelete = dir.alias },
                                        )
                                    },
                                    onClick = { pendingDelete = dir.alias },
                                )
                            }
                        }
                        Card(modifier = Modifier.fillMaxWidth()) {
                            BasicComponent(
                                title = "添加共享目录",
                                summary = "选择手机上的任意目录加入共享",
                                onClick = ::openAdd,
                            )
                        }
                    }
                    Spacer(Modifier.height(bottomInnerPadding))
                }
            }
        }
    }

    pendingDelete?.let { alias ->
        GlassDialog(
            show = pendingDelete != null,
            onDismissRequest = { pendingDelete = null },
            backdrop = backdrop,
            title = "移除共享",
        ) {
            Text("不再共享「$alias」？文件不会被删除。")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassDialogButton(
                    onClick = { pendingDelete = null },
                    modifier = Modifier.weight(1f),
                ) { Text("取消") }
                GlassDialogButton(
                    onClick = {
                        scope.launch {
                            FilePortApp.settings.removeDir(alias)
                        }
                        pendingDelete = null
                    },
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Primary,
                ) { Text("移除") }
            }
        }
    }

    if (showPicker) {
        DirPickerDialog(
            backdrop = backdrop,
            onDismiss = { showPicker = false },
            onPick = { path ->
                showPicker = false
                scope.launch {
                    val current = FilePortApp.settings.settingsFlow.first()
                    val alias = uniqueAlias(
                        current.sharedDirs.map { it.alias },
                        defaultAlias(path),
                    )
                    FilePortApp.settings.addDir(path, alias)
                    Toast.makeText(context, "已共享：$alias", Toast.LENGTH_SHORT).show()
                }
            },
        )
    }
}

private fun hasStoragePermission(): Boolean {
    return if (Build.VERSION.SDK_INT >= 30) {
        Environment.isExternalStorageManager()
    } else {
        ContextCompat.checkSelfPermission(
            FilePortApp.instance,
            Manifest.permission.READ_EXTERNAL_STORAGE,
        ) == PackageManager.PERMISSION_GRANTED
    }
}

private fun defaultAlias(path: String): String {
    return if (path == EXTERNAL_ROOT) "内部存储" else File(path).name.ifEmpty { "目录" }
}

private fun uniqueAlias(existing: List<String>, base: String): String {
    if (base !in existing) return base
    var i = 2
    while ("$base($i)" in existing) i++
    return "$base($i)"
}

/** 目录选择对话框：浏览 /storage/emulated/0 下的目录树。 */
@Composable
private fun DirPickerDialog(
    backdrop: top.yukonga.miuix.kmp.blur.LayerBackdrop?,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    var current by remember { mutableStateOf(File(EXTERNAL_ROOT)) }
    var dirs by remember { mutableStateOf<List<File>>(emptyList()) }

    LaunchedEffect(current) {
        dirs = withContext(Dispatchers.IO) {
            current.listFiles()
                ?.filter { it.isDirectory && !it.name.startsWith(".") }
                ?.sortedBy { it.name.lowercase() }
                ?: emptyList()
        }
    }

    val atRoot = current.absolutePath == EXTERNAL_ROOT

    GlassDialog(
        show = true,
        onDismissRequest = onDismiss,
        backdrop = backdrop,
        title = if (atRoot) "选择要共享的目录" else current.name,
    ) {
        Column {
            Text(
                text = current.absolutePath,
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                if (!atRoot) {
                    item {
                        BasicComponent(
                            title = "返回上一级",
                            startAction = {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.ChevronBackward.toImageVector(),
                                    contentDescription = null,
                                    modifier = Modifier.padding(end = 16.dp),
                                    tint = colorScheme.onBackground,
                                )
                            },
                            onClick = { current = current.parentFile ?: current },
                        )
                    }
                }
                items(dirs, key = { it.absolutePath }) { d ->
                    BasicComponent(
                        title = d.name,
                        startAction = {
                            Icon(
                                imageVector = MiuixIcons.Symbol.FolderFill.toImageVector(),
                                contentDescription = null,
                                modifier = Modifier.padding(end = 16.dp),
                                tint = colorScheme.onBackground,
                            )
                        },
                        onClick = { current = d },
                    )
                }
                if (dirs.isEmpty()) {
                    item {
                        Text(
                            text = "没有子目录",
                            fontSize = 14.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassDialogButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                ) { Text("取消") }
                GlassDialogButton(
                    onClick = { onPick(current.absolutePath) },
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Primary,
                ) { Text(if (atRoot) "共享整个内部存储" else "共享此目录") }
            }
        }
    }
}
