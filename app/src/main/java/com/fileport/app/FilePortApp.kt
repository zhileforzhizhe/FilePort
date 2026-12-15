package com.fileport.app

import android.app.Application
import com.fileport.app.data.AppSettings
import com.fileport.app.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class FilePortApp : Application() {

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    companion object {
        lateinit var instance: FilePortApp
            private set

        val settings: SettingsRepository by lazy { SettingsRepository(instance) }

        /** 热流：UI 各页面直接收集，避免冷流 collectAsStateWithLifecycle 无参重载不可用的问题 */
        val settingsState: StateFlow<AppSettings> by lazy {
            settings.settingsFlow.stateIn(
                CoroutineScope(Dispatchers.IO),
                SharingStarted.Eagerly,
                AppSettings(),
            )
        }
    }
}
