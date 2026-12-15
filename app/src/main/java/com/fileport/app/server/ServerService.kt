package com.fileport.app.server

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.fileport.app.FilePortApp
import com.fileport.app.MainActivity
import com.fileport.app.R
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * 前台服务：持有内嵌 HTTP 服务器的生命周期，并用 WakeLock / Wi-Fi Lock
 * 保证熄屏后传输不中断。
 */
class ServerService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            ServerManager.stop()
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIF_ID, notification)
        }
        acquireLocks()

        if (intent?.action == ACTION_RESTART) {
            Thread {
                ServerManager.stopAndWait()
                runBlocking { FilePortApp.settings.ensureToken() }
                // 读取一次设置：拿到端口，并确保 DataStore 已完成首次发射
                // （ServerManager 每次请求从 settingsState 热流实时读取，
                //  运行中增删共享目录立即生效，无需重启）
                val port = runBlocking { FilePortApp.settings.settingsFlow.first() }.port
                if (!ServerManager.start(this, port)) stopSelf()
            }.start()
        } else if (!ServerManager.isRunning()) {
            Thread {
                runBlocking { FilePortApp.settings.ensureToken() }
                val port = runBlocking { FilePortApp.settings.settingsFlow.first() }.port
                if (!ServerManager.start(this, port)) stopSelf()
            }.start()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        ServerManager.stop()
        releaseLocks()
        super.onDestroy()
    }

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        )
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val pi = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_text))
            .setContentIntent(pi)
            .setOngoing(true)
            .build()
    }

    private fun acquireLocks() {
        if (wakeLock == null) {
            val pm = getSystemService(POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "fileport:server").also { it.acquire() }
        }
        if (wifiLock == null) {
            val wm = applicationContext.getSystemService(WIFI_SERVICE) as WifiManager
            wifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "fileport:server").also { it.acquire() }
        }
    }

    private fun releaseLocks() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        wifiLock?.let { if (it.isHeld) it.release() }
        wifiLock = null
    }

    companion object {
        private const val CHANNEL_ID = "fileport_server"
        private const val NOTIF_ID = 1
        const val ACTION_START = "com.fileport.app.action.START"
        const val ACTION_STOP = "com.fileport.app.action.STOP"
        const val ACTION_RESTART = "com.fileport.app.action.RESTART"

        private var wakeLock: PowerManager.WakeLock? = null
        private var wifiLock: WifiManager.WifiLock? = null

        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, ServerService::class.java).setAction(ACTION_START),
            )
        }

        fun stop(context: Context) {
            context.startService(Intent(context, ServerService::class.java).setAction(ACTION_STOP))
        }

        fun restart(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, ServerService::class.java).setAction(ACTION_RESTART),
            )
        }
    }
}
