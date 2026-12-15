package com.fileport.app

import android.app.Application
import com.fileport.app.data.SettingsRepository

class FilePortApp : Application() {

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    companion object {
        lateinit var instance: FilePortApp
            private set

        val settings: SettingsRepository by lazy { SettingsRepository(instance) }
    }
}
