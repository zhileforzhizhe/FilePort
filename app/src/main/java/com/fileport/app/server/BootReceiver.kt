package com.fileport.app.server

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.fileport.app.FilePortApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 开机自启：默认通过 manifest android:enabled=false 禁用，
 * 用户在设置中打开「开机自启」时由应用启用该组件。
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val s = FilePortApp.settings.settingsFlow.first()
                if (s.autoStart) {
                    ServerService.start(context)
                }
            } finally {
                result.finish()
            }
        }
    }
}
