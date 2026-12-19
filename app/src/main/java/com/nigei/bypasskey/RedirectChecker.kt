package com.nigei.bypasskey

import java.net.HttpURLConnection
import java.net.URL

object RedirectChecker {
    data class Result(
        val finalUrl: String, val hops: Int,
        val stillShortener: Boolean, val direct: Boolean
    )

    fun follow(url: String, maxHops: Int = 5, timeoutMs: Int = 1500): Result {
        var current = url
        var hops = 0
        try {
            while (hops < maxHops) {
                val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = timeoutMs; readTimeout = timeoutMs
                    requestMethod = "HEAD"
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 12) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36")
                }
                val code = conn.responseCode
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (code in 300..399 && loc != null) {
                    current = if (loc.startsWith("http")) loc else URL(URL(current), loc).toString()
                    hops++
                } else break
            }
        } catch (_: Exception) {}
        return Result(current, hops, LinkChain.isShortener(current), LinkChain.isDirect(current))
    }
}
