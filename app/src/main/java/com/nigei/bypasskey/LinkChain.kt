package com.nigei.bypasskey

object LinkChain {
    private val shortenerHosts = listOf(
        "l4m.com", "l4m.link", "l4m.io", "link4m.com", "link4m.net",
        "traffic.com", "traffic.vn", "trafficuser.com",
        "yeumoney.com", "linkvertise.com", "linkvertise.net",
        "exe.io", "exe.app", "ouo.io", "ouo.press", "ouo.pub",
        "shrtfly.com", "shrtfly.net", "adf.ly", "adfly.com",
        "sub2unlock.com", "sub2unlock.net", "sub2unlock.io",
        "link-to.net", "up-to-down.net", "cutt.ly", "bit.ly",
        "tinyurl.com", "is.gd", "v.gd", "rb.gy", "shorturl.at",
        "shorte.st", "bc.vc", "t.co", "goo.gl"
    )

    private val directPatterns = listOf(
        Regex("\\.(apk|zip|rar|7z|txt|pdf|exe|msi|iso)(\\?|$)", RegexOption.IGNORE_CASE),
        Regex("(mediafire|drive\\.google|mega\\.nz|dropbox|onedrive|fshare|gofile|files\\.cdn|cdn\\.)", RegexOption.IGNORE_CASE)
    )

    private var chain = mutableListOf<String>()
    fun reset() { chain.clear() }
    fun canContinue(url: String): Boolean {
        if (chain.size >= 4) return false
        if (chain.contains(url)) return false
        return isShortener(url)
    }
    fun push(url: String) { chain.add(url) }
    fun history(): List<String> = chain.toList()

    fun isShortener(url: String): Boolean {
        val host = try { java.net.URI(url).host?.lowercase() ?: "" } catch (_: Exception) { return false }
        if (host.isEmpty()) return false
        if (directPatterns.any { it.containsMatchIn(url) }) return false
        return shortenerHosts.any { host == it || host.endsWith(".$it") }
    }

    fun isDirect(url: String): Boolean = directPatterns.any { it.containsMatchIn(url) }

    fun isJunk(url: String): Boolean {
        return Regex("(google\\.com/(search|url\\?)|facebook\\.com/sharer|twitter\\.com/intent|youtube\\.com/watch|instagram\\.com|tiktok\\.com)", RegexOption.IGNORE_CASE)
            .containsMatchIn(url)
            || Regex("(javascript:|mailto:|tel:)", RegexOption.IGNORE_CASE).containsMatchIn(url)
    }
}
