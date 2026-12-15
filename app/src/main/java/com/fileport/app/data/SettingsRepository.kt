package com.fileport.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.security.SecureRandom
import java.util.Base64
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("settings")

data class SharedDir(val alias: String, val path: String)

data class AppSettings(
    val port: Int = 8080,
    val allowPublic: Boolean = true,
    val allowUpload: Boolean = false,
    val autoStart: Boolean = false,
    val dynamicColor: Boolean = true,
    val themeMode: Int = 0, // 0 跟随系统 1 浅色 2 深色
    val token: String = "",
    val sharedDirs: List<SharedDir> = emptyList(),
)

private object Keys {
    val PORT = intPreferencesKey("port")
    val ALLOW_PUBLIC = booleanPreferencesKey("allow_public")
    val ALLOW_UPLOAD = booleanPreferencesKey("allow_upload")
    val AUTO_START = booleanPreferencesKey("auto_start")
    val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
    val THEME_MODE = intPreferencesKey("theme_mode")
    val TOKEN = stringPreferencesKey("token")
    val SHARED_DIRS = stringSetPreferencesKey("shared_dirs") // "alias|path"
}

class SettingsRepository(private val context: Context) {

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            port = p[Keys.PORT] ?: 8080,
            allowPublic = p[Keys.ALLOW_PUBLIC] ?: true,
            allowUpload = p[Keys.ALLOW_UPLOAD] ?: false,
            autoStart = p[Keys.AUTO_START] ?: false,
            dynamicColor = p[Keys.DYNAMIC_COLOR] ?: true,
            themeMode = p[Keys.THEME_MODE] ?: 0,
            token = p[Keys.TOKEN] ?: "",
            sharedDirs = (p[Keys.SHARED_DIRS] ?: emptySet()).mapNotNull { e ->
                val i = e.indexOf('|')
                if (i <= 0) null else SharedDir(e.substring(0, i), e.substring(i + 1))
            }.sortedBy { it.alias },
        )
    }

    suspend fun ensureToken(): String {
        var result = ""
        context.dataStore.edit { p ->
            val t = p[Keys.TOKEN]
            if (t.isNullOrEmpty()) {
                val generated = generateToken()
                p[Keys.TOKEN] = generated
                result = generated
            } else {
                result = t
            }
        }
        return result
    }

    suspend fun setPort(v: Int) = context.dataStore.edit { it[Keys.PORT] = v }
    suspend fun setAllowPublic(v: Boolean) = context.dataStore.edit { it[Keys.ALLOW_PUBLIC] = v }
    suspend fun setAllowUpload(v: Boolean) = context.dataStore.edit { it[Keys.ALLOW_UPLOAD] = v }
    suspend fun setAutoStart(v: Boolean) = context.dataStore.edit { it[Keys.AUTO_START] = v }
    suspend fun setDynamicColor(v: Boolean) = context.dataStore.edit { it[Keys.DYNAMIC_COLOR] = v }
    suspend fun setThemeMode(v: Int) = context.dataStore.edit { it[Keys.THEME_MODE] = v }

    suspend fun addDir(path: String, alias: String) {
        context.dataStore.edit { p ->
            val cur = (p[Keys.SHARED_DIRS] ?: emptySet()).toMutableSet()
            cur.add("$alias|$path")
            p[Keys.SHARED_DIRS] = cur
        }
    }

    suspend fun removeDir(alias: String) {
        context.dataStore.edit { p ->
            val cur = (p[Keys.SHARED_DIRS] ?: emptySet()).filter { !it.startsWith("$alias|") }.toSet()
            p[Keys.SHARED_DIRS] = cur
        }
    }

    companion object {
        fun generateToken(): String {
            val b = ByteArray(16)
            SecureRandom().nextBytes(b)
            return Base64.getUrlEncoder().withoutPadding().encodeToString(b)
        }
    }
}
