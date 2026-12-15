package com.fileport.app.server

import android.content.Context
import com.fileport.app.FilePortApp
import com.fileport.app.data.AppSettings
import com.fileport.app.data.SharedDir
import com.fileport.app.net.NetUtil
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.PartData
import io.ktor.http.content.streamProvider
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.engine.ApplicationEngine
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.origin
import io.ktor.server.plugins.partialcontent.PartialContent
import io.ktor.server.request.receiveMultipart
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondFile
import io.ktor.server.response.respondRedirect
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import java.io.File
import java.net.URLEncoder
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class EntryDto(val n: String, val t: Int, val s: Long, val m: Long)

@Serializable
data class ListDto(
    val ok: Boolean = true,
    val path: String,
    val parent: String? = null,
    val entries: List<EntryDto>,
)

@Serializable
data class ConfigDto(val ok: Boolean = true, val name: String, val upload: Boolean)

@Serializable
data class MsgDto(val ok: Boolean = true, val msg: String = "")

/**
 * 内嵌 HTTP 文件服务器的生命周期管理。
 * 双栈监听 [::]，同时接受 IPv4 / IPv6 连接；所有访问需要携带正确的随机令牌。
 */
object ServerManager {

    @Volatile
    private var server: ApplicationEngine? = null

    fun isRunning(): Boolean = server != null

    fun start(context: Context, port: Int): Boolean {
        if (server != null) return true
        val appContext = context.applicationContext
        return try {
            val srv = embeddedServer(Netty, port = port, host = "::") {
                routing {
                    install(PartialContent)
                    get("/{token}") {
                        val s = currentSettings()
                        val token = call.parameters["token"] ?: ""
                        if (token != s.token) {
                            call.respond(HttpStatusCode.Forbidden, "Forbidden")
                        } else {
                            call.respondRedirect("/$token/")
                        }
                    }
                    get("/{token}/{rest...}") {
                        handle(appContext, call)
                    }
                    post("/{token}/{rest...}") {
                        handle(appContext, call)
                    }
                }
            }
            srv.start(wait = false)
            server = srv
            ServerRuntime.running.value = true
            ServerRuntime.port.value = port
            ServerRuntime.allowUpload.value = currentSettings().allowUpload
            ServerRuntime.allowPublic.value = currentSettings().allowPublic
            true
        } catch (e: Throwable) {
            ServerRuntime.log("本机", "启动失败", e.message ?: e.toString())
            false
        }
    }

    /**
     * 每次请求实时读取设置（DataStore 热流缓存）。
     * 服务运行中在「共享」页增删目录、开关上传/公网访问立即生效，无需重启。
     * 热流尚未完成首次发射时（如开机自启刚拉起进程），回退阻塞读 DataStore 首值。
     */
    private fun currentSettings(): AppSettings {
        val s = FilePortApp.settingsState.value
        if (s.token.isNotEmpty()) return s
        return kotlinx.coroutines.runBlocking {
            FilePortApp.settings.settingsFlow.first()
        }
    }

    fun stop() {
        val srv = server ?: return
        server = null
        ServerRuntime.running.value = false
        Thread {
            try {
                srv.stop(200, 500)
            } catch (_: Throwable) {
            }
        }.start()
    }

    fun stopAndWait() {
        val srv = server ?: return
        server = null
        ServerRuntime.running.value = false
        try {
            srv.stop(200, 500)
        } catch (_: Throwable) {
        }
    }

    // ------------------------------------------------------------------

    private suspend fun handle(context: Context, call: ApplicationCall) {
        val s = currentSettings()
        val token = call.parameters["token"] ?: ""
        if (token != s.token) {
            call.respond(HttpStatusCode.Forbidden, "Forbidden")
            return
        }
        val remote = call.request.origin.remoteAddress ?: "unknown"
        if (!s.allowPublic && !NetUtil.isLocalRemote(remote)) {
            ServerRuntime.log(remote, "已拦截", "公网访问已关闭")
            call.respond(HttpStatusCode.Forbidden, "Forbidden")
            return
        }
        val rest = call.parameters["rest"] ?: ""
        val parts = rest.split('/').filter { it.isNotEmpty() }
        when {
            parts.isEmpty() || (parts.size == 1 && parts[0] == "index.html") ->
                respondAsset(context, call, "index.html")

            parts[0] == "assets" && parts.size == 2 ->
                respondAsset(context, call, parts[1])

            parts[0] == "api" && parts.size == 2 ->
                api(context, s, remote, call, parts[1])

            else -> call.respond(HttpStatusCode.NotFound, "Not Found")
        }
    }

    private suspend fun respondAsset(context: Context, call: ApplicationCall, name: String) {
        val safe = if (name == "index.html" || name == "style.css" || name == "app.js") name else return
        val ct = when (safe.substringAfterLast('.', "")) {
            "html" -> ContentType.Text.Html
            "css" -> ContentType.Text.CSS
            "js" -> ContentType.Text.JavaScript
            else -> ContentType.Application.OctetStream
        }
        // 禁止缓存：App 升级后网页逻辑变化，缓存会导致新旧资源混用而白屏
        call.response.header("Cache-Control", "no-store")
        val bytes = context.assets.open("web/$safe").use { it.readBytes() }
        call.respondBytes(bytes, ct)
    }

    private suspend fun api(context: Context, s: AppSettings, remote: String, call: ApplicationCall, action: String) {
        when (action) {
            "config" -> {
                call.respondText(
                    Json.encodeToString(ConfigDto(name = "FilePort", upload = s.allowUpload)),
                    ContentType.Application.Json,
                )
            }

            "list" -> {
                val rel = call.request.queryParameters["path"] ?: ""
                val trimmed = rel.trim('/')
                if (trimmed.isEmpty()) {
                    // 虚拟根目录：展示所有共享目录
                    val entries = s.sharedDirs.map { EntryDto(it.alias, 0, 0, 0) }
                    call.respondJson(ListDto(path = "/", parent = null, entries = entries))
                    return
                }
                val f = resolve(s.sharedDirs, rel) ?: run {
                    call.respond(HttpStatusCode.Forbidden, "Forbidden")
                    return
                }
                if (!f.exists()) {
                    call.respond(HttpStatusCode.NotFound, "Not Found")
                    return
                }
                val files = f.listFiles()
                    ?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
                    ?: emptyList()
                val entries = files
                    .filter { !it.name.startsWith(".") }
                    .map {
                        EntryDto(
                            n = it.name,
                            t = if (it.isDirectory) 0 else 1,
                            s = if (it.isDirectory) 0 else it.length(),
                            m = it.lastModified(),
                        )
                    }
                val parent = parentOf(trimmed)
                call.respondJson(ListDto(path = "/$trimmed", parent = parent, entries = entries))
            }

            "download" -> {
                val rel = call.request.queryParameters["path"] ?: ""
                val f = resolve(s.sharedDirs, rel) ?: run {
                    call.respond(HttpStatusCode.Forbidden, "Forbidden")
                    return
                }
                if (!f.exists() || !f.isFile) {
                    call.respond(HttpStatusCode.NotFound, "Not Found")
                    return
                }
                ServerRuntime.log(remote, "下载", rel.trim('/'))
                call.response.header(
                    "Content-Disposition",
                    "attachment; filename*=UTF-8''${URLEncoder.encode(f.name, "UTF-8").replace("+", "%20")}",
                )
                call.respondFile(f)
            }

            "upload" -> {
                if (!s.allowUpload) {
                    call.respond(HttpStatusCode.Forbidden, "Upload disabled")
                    return
                }
                val rel = call.request.queryParameters["path"] ?: ""
                val dir = resolve(s.sharedDirs, rel) ?: run {
                    call.respond(HttpStatusCode.Forbidden, "Forbidden")
                    return
                }
                if (!dir.exists() || !dir.isDirectory) {
                    call.respond(HttpStatusCode.NotFound, "Not Found")
                    return
                }
                var count = 0
                val multipart = call.receiveMultipart()
                try {
                    while (true) {
                        val part = multipart.readPart() ?: break
                        if (part is PartData.FileItem) {
                            val name = sanitize(part.originalFileName ?: "file")
                            val target = uniqueTarget(dir, name)
                            part.streamProvider().use { input ->
                                target.outputStream().use { output -> input.copyTo(output) }
                            }
                            count++
                            ServerRuntime.log(remote, "上传", "${rel.trim('/')}/${target.name}")
                        }
                        part.dispose()
                    }
                } finally {
                    call.respondText(
                        Json.encodeToString(MsgDto(msg = "$count")),
                        ContentType.Application.Json,
                    )
                }
            }

            else -> call.respond(HttpStatusCode.NotFound, "Not Found")
        }
    }

    private suspend fun ApplicationCall.respondJson(dto: ListDto) {
        respondText(Json.encodeToString(dto), ContentType.Application.Json)
    }

    /**
     * 把 URL 相对路径解析为受信任的文件：首段必须是共享目录别名，
     * 其余段经 canonical 化后必须仍位于该共享根内，防止路径穿越。
     */
    private fun resolve(sharedDirs: List<SharedDir>, rel: String): File? {
        val parts = rel.trim('/').split('/').filter { it.isNotEmpty() && it != "." && it != ".." }
        if (parts.isEmpty()) return null
        val shared = sharedDirs.find { it.alias == parts[0] } ?: return null
        val root = File(shared.path)
        var f = root
        for (i in 1 until parts.size) f = File(f, parts[i])
        return try {
            val canon = f.canonicalFile
            val rootCanon = root.canonicalFile
            if (canon == rootCanon || canon.path.startsWith(rootCanon.path + File.separator)) canon else null
        } catch (_: Throwable) {
            null
        }
    }

    /** "A/B/C" -> "/A/B"，顶层 "A" -> null（表示回到虚拟根目录） */
    private fun parentOf(trimmed: String): String? {
        val idx = trimmed.lastIndexOf('/')
        return if (idx <= 0) null else "/${trimmed.substring(0, idx)}"
    }

    private fun sanitize(name: String): String {
        return name.replace('/', '_')
            .replace('\\', '_')
            .replace('\u0000', '_')
            .trim()
            .ifEmpty { "file" }
            .take(200)
    }

    /** 已存在同名文件时自动追加序号，避免覆盖。 */
    private fun uniqueTarget(dir: File, name: String): File {
        var target = File(dir, name)
        if (!target.exists()) return target
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var i = 2
        while (target.exists()) {
            target = File(dir, "$base($i)$ext")
            i++
        }
        return target
    }
}
