package com.nigei.bypasskey

import android.content.Context
import android.net.ProxyInfo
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

    // Không gọi ProxyController nữa — chỉ lưu state, để WebView tự dùng mạng hệ thống.
    // Nếu muốn dùng proxy thật cần thêm thư viện androidx.webkit, đã bỏ để tránh lỗi build.
    fun applyTo(web: WebView, proxy: String?) {
        // no-op: proxy rotation vẫn tính idx, nhưng không ép WebView qua proxy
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
