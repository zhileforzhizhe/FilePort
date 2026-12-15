package com.fileport.app.server

import kotlinx.coroutines.flow.MutableStateFlow

data class LogEntry(val time: Long, val ip: String, val action: String, val detail: String)

/**
 * 服务器运行时的全局可观察状态，供 UI 收集展示。
 */
object ServerRuntime {

    val running = MutableStateFlow(false)
    val port = MutableStateFlow(8080)
    val allowUpload = MutableStateFlow(false)
    val allowPublic = MutableStateFlow(true)

    private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
    val logs: MutableStateFlow<List<LogEntry>> = _logs

    fun log(ip: String, action: String, detail: String) {
        val entry = LogEntry(System.currentTimeMillis(), ip, action, detail)
        _logs.value = (_logs.value + entry).takeLast(300)
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }
}
