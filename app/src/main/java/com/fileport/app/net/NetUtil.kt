package com.fileport.app.net

import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.URL

enum class AddrType { LAN, PUBLIC, CGNAT, LAN_V6, PUBLIC_V6 }

data class AddrInfo(
    val type: AddrType,
    val address: String,
    val url: String,
    val label: String,
)

/**
 * 网络地址枚举与分类：
 * - IPv4: RFC1918 -> 局域网；100.64/10 -> 运营商 NAT；其余全局地址 -> 公网
 * - IPv6: ULA(fc00::/7) -> 内网；2000::/3 全球单播 -> 公网 IPv6（SIM 卡典型）
 */
object NetUtil {

    fun enumerate(port: Int, token: String): List<AddrInfo> {
        val result = mutableListOf<AddrInfo>()
        try {
            val nis = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
            for (ni in nis) {
                if (!ni.isUp || ni.isLoopback) continue
                for (ia in ni.inetAddresses) {
                    classify(ia, port, token)?.let { result.add(it) }
                }
            }
        } catch (_: Throwable) {
        }
        return result
            .distinctBy { it.address }
            .sortedWith(compareBy({ typeOrder(it.type) }, { it.address }))
    }

    private fun typeOrder(t: AddrType) = when (t) {
        AddrType.LAN -> 0
        AddrType.LAN_V6 -> 1
        AddrType.PUBLIC_V6 -> 2
        AddrType.PUBLIC -> 3
        AddrType.CGNAT -> 4
    }

    fun classify(ia: InetAddress, port: Int, token: String): AddrInfo? {
        when (ia) {
            is Inet4Address -> {
                if (ia.isLoopbackAddress || ia.isLinkLocalAddress) return null
                val cgnat = isCgnat(ia)
                val type = when {
                    ia.isSiteLocalAddress -> AddrType.LAN
                    cgnat -> AddrType.CGNAT
                    else -> AddrType.PUBLIC
                }
                val host = ia.hostAddress ?: return null
                return AddrInfo(type, host, buildUrl(host, false, port, token), labelOf(type))
            }

            is Inet6Address -> {
                if (ia.isLoopbackAddress || ia.isLinkLocalAddress) return null // fe80 浏览器无法使用
                val b = ia.address
                val ula = (b[0].toInt() and 0xFE) == 0xFC
                val global = !ula && (b[0].toInt() and 0xFF) in 0x20..0x3F
                val type = when {
                    ula -> AddrType.LAN_V6
                    global -> AddrType.PUBLIC_V6
                    else -> return null
                }
                val host = (ia.hostAddress ?: return null).substringBefore('%')
                return AddrInfo(type, host, buildUrl(host, true, port, token), labelOf(type))
            }

            else -> return null
        }
    }

    private fun labelOf(t: AddrType) = when (t) {
        AddrType.LAN -> "局域网"
        AddrType.PUBLIC -> "公网"
        AddrType.CGNAT -> "运营商NAT"
        AddrType.LAN_V6 -> "内网IPv6"
        AddrType.PUBLIC_V6 -> "公网IPv6"
    }

    private fun buildUrl(host: String, v6: Boolean, port: Int, token: String): String {
        val h = if (v6) "[$host]" else host
        return "http://$h:$port/$token/"
    }

    /** 100.64.0.0/10 运营商级 NAT（CGNAT） */
    private fun isCgnat(a: Inet4Address): Boolean {
        val b = a.address
        return (b[0].toInt() and 0xFF) == 100 && (b[1].toInt() and 0xFC) == 64
    }

    /**
     * 通过外部服务查询公网出口 IPv4，用于核实本机全局 IPv4 是否真的公网。
     * 返回 null 表示查询失败（不改变原有分类）。
     */
    fun fetchWanIpv4(timeoutMs: Int = 4000): String? {
        val endpoints = listOf("https://ip.3322.net", "https://api.ipify.org", "https://ipv4.icanhazip.com")
        for (u in endpoints) {
            try {
                val conn = URL(u).openConnection() as HttpURLConnection
                conn.connectTimeout = timeoutMs
                conn.readTimeout = timeoutMs
                val ip = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText().trim() }
                conn.disconnect()
                if (ip.isNotEmpty() && ip.length <= 45 && ip[0].isDigit()) return ip
            } catch (_: Throwable) {
            }
        }
        return null
    }

    /** 该远端地址是否属于本机所在局域网（公网访问关闭时仅放行这类来源） */
    fun isLocalRemote(remote: String): Boolean {
        return try {
            val a = InetAddress.getByName(remote)
            if (a.isLoopbackAddress || a.isLinkLocalAddress || a.isSiteLocalAddress) return true
            a is Inet6Address && (a.address[0].toInt() and 0xFE) == 0xFC
        } catch (_: Throwable) {
            false
        }
    }
}
