package com.nigei.bypasskey

import android.content.Context
import android.webkit.WebView
import java.net.HttpURLConnection
import java.net.URL

object ProxyPool {
    private val proxies = mutableListOf<String>()
    private var idx = 0
    private var lastUsed = 0L

    fun load(ctx: Context) {
        val sp = ctx.getSharedPreferences("proxy_pool", Context.MODE_PRIVATE)
        proxies.clear()
        sp.getString("list", "")?.split("\n")?.forEach { if (it.isNotBlank()) proxies.add(it.trim()) }
    }

    fun save(ctx: Context, list: List<String>) {
        ctx.getSharedPreferences("proxy_pool", Context.MODE_PRIVATE)
            .edit().putString("list", list.joinToString("\n")).apply()
        proxies.clear(); proxies.addAll(list)
    }

    fun current(): String? = if (proxies.isEmpty()) null else proxies[idx % proxies.size]

    fun rotate(): String? {
        if (proxies.isEmpty()) return null
        idx = (idx + 1) % proxies.size
        lastUsed = System.currentTimeMillis()
        return proxies[idx]
    }

    fun applyTo(web: WebView, proxy: String?) {
        if (proxy == null) {
            android.webkit.ProxyController.getInstance().clearProxyOverride({}, { _ -> })
            return
        }
        val parts = proxy.split("@")
        val auth = if (parts.size == 2) parts[0] else null
        val hostPort = parts.last().split(":")
        val host = hostPort.getOrNull(0) ?: return
        val port = hostPort.getOrNull(1)?.toIntOrNull() ?: return
        val hostStr = if (auth != null) "$host:$port@$auth" else "$host:$port"
        android.webkit.ProxyController.getInstance().setProxyOverride(
            listOf(android.net.ProxyInfo.buildDirectProxy(hostStr, port)),
            {}, {}
        )
    }

    fun probe(proxy: String, timeoutMs: Int = 2000): Boolean {
        return try {
            val parts = proxy.split("@").last().split(":")
            val host = parts[0]; val port = parts[1].toInt()
            val url = URL("http://$host:$port")
            val conn = url.openConnection() as HttpURLConnection
            conn.connectTimeout = timeoutMs; conn.readTimeout = timeoutMs
            conn.requestMethod = "HEAD"; conn.connect()
            val code = conn.responseCode; conn.disconnect()
            code in 200..599
        } catch (_: Exception) { false }
    }
}
