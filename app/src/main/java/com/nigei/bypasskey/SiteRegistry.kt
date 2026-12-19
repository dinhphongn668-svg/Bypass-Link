package com.nigei.bypasskey

data class SiteProfile(
    val id: String,
    val match: Regex,
    val steps: List<Step>,
    val captchaSelectors: List<String>,
    val keySelectors: List<String>
)

data class Step(
    val action: String,
    val selector: String = "",
    val text: String = "",
    val timeoutMs: Long = 3000
)

object SiteRegistry {
    val profiles = listOf(
        SiteProfile("l4m", Regex("(l4m\\.com|l4m\\.link|l4m\\.io)"),
            listOf(Step("removeAds"), Step("timer", selector = "[id*=timer],[class*=timer]"),
                Step("click", text = "tiếp tục"), Step("click", text = "continue"),
                Step("click", text = "get link"), Step("click", text = "nhận link")),
            listOf(".cf-turnstile", "iframe[src*='challenges.cloudflare.com']", ".h-captcha", ".g-recaptcha"),
            listOf("#key", ".key", "a[href*='.apk']", "a[href*='mediafire']")),
        SiteProfile("link4m", Regex("link4m\\.(com|net|org)"),
            listOf(Step("removeAds"), Step("timer", selector = ".countdown,.timer"),
                Step("click", text = "continue"), Step("click", text = "tiếp"),
                Step("click", text = "get link")),
            listOf(".cf-turnstile", ".h-captcha", "#captcha"),
            listOf("#link", ".link", "a[href*='.apk']", "a[href*='drive.google']")),
        SiteProfile("traffic", Regex("traffic\\.(com|vn)|trafficuser|trafficlink"),
            listOf(Step("removeAds"), Step("click", text = "bắt đầu"), Step("click", text = "start"),
                Step("timer", selector = "[id*=time],[class*=time]"), Step("click", text = "nhận")),
            listOf(".g-recaptcha", ".h-captcha", "img[src*='captcha']"),
            listOf(".result", "#result", "a[href*='.apk']")),
        SiteProfile("yeumoney", Regex("yeumoney\\.com"),
            listOf(Step("removeAds"), Step("click", text = "tiếp tục"), Step("timer", selector = "#timer,.timer"),
                Step("click", text = "nhận tiền"), Step("click", text = "get link")),
            listOf(".cf-turnstile", "img[src*='captcha']"),
            listOf("#key", ".key", "a[href*='.apk']")),
        SiteProfile("linkvertise", Regex("linkvertise\\.(com|net)|link-to\\.net|up-to-down"),
            listOf(Step("removeAds"), Step("click", text = "continue"), Step("click", text = "free access"),
                Step("click", text = "continue")),
            listOf(".cf-turnstile", ".h-captcha"),
            listOf("a[href*='http']", ".result")),
        SiteProfile("sub2unlock", Regex("sub2unlock\\.(com|net|io)"),
            listOf(Step("removeAds"), Step("click", text = "verify"), Step("click", text = "continue")),
            listOf(".g-recaptcha", ".h-captcha"),
            listOf("#link", "a[href*='.apk']")),
        SiteProfile("exe.io", Regex("exe\\.io|exe\\.app"),
            listOf(Step("removeAds"), Step("click", text = "continue"), Step("timer", selector = ".timer,#timer"),
                Step("click", text = "get link")),
            listOf(".cf-turnstile", ".h-captcha", ".g-recaptcha"),
            listOf("#link", "a[href*='.apk']", "a[href*='mediafire']")),
        SiteProfile("ouo.io", Regex("ouo\\.(io|press|pub)"),
            listOf(Step("removeAds"), Step("click", text = "i'm not a robot"), Step("click", text = "continue"),
                Step("timer", selector = "#timer"), Step("click", text = "get link")),
            listOf(".g-recaptcha", ".h-captcha", ".cf-turnstile"),
            listOf("#btn-main", "a[href*='http']")),
        SiteProfile("shrtfly", Regex("shrtfly\\.(com|net)"),
            listOf(Step("removeAds"), Step("click", text = "continue"), Step("timer", selector = ".timer"),
                Step("click", text = "get link")),
            listOf(".cf-turnstile", ".h-captcha"),
            listOf("#link", "a[href*='.apk']")),
        SiteProfile("adfly", Regex("adf\\.ly|adfly\\.(com|net)"),
            listOf(Step("removeAds"), Step("click", text = "skip ad"), Step("click", text = "skip")),
            listOf(".g-recaptcha", ".cf-turnstile"),
            listOf("#skip_bu", "a[href*='http']")),
        SiteProfile("generic", Regex(".*"),
            listOf(Step("removeAds"),
                Step("timer", selector = "[id*=timer],[class*=timer],[id*=count],[class*=countdown]"),
                Step("click", text = "continue"), Step("click", text = "tiếp tục"),
                Step("click", text = "next"), Step("click", text = "get link"),
                Step("click", text = "nhận link"), Step("click", text = "skip"),
                Step("click", text = "bỏ qua"), Step("click", text = "verify"),
                Step("click", text = "xác nhận"), Step("click", text = "download")),
            listOf(".cf-turnstile", "iframe[src*='challenges.cloudflare.com']",
                ".h-captcha", "iframe[src*='hcaptcha.com']",
                ".g-recaptcha", "iframe[src*='recaptcha']",
                "iframe[src*='arkoselabs.com']", "[id*='funcaptcha']",
                "iframe[src*='geetest.com']", "div[class*='geetest']",
                ".slide-to-verify", "[class*='slider-verify']",
                "img[src*='captcha']", "canvas[class*='captcha']",
                ".captcha-img", "input[name*='captcha']", "#captcha-input",
                "#challenge-form"),
            listOf("#key", ".key", "[id*=key]", "[class*=key]",
                "#link", ".link", "[id*=link]", "[class*=link]",
                "#result", ".result", "[id*=result]",
                "a[href*='.apk']", "a[href*='.zip']", "a[href*='.rar']",
                "a[href*='mediafire']", "a[href*='drive.google']",
                "a[href*='mega.nz']", "a[href*='dropbox']", "a[href*='http']"))
    )

    fun find(url: String): SiteProfile {
        val host = try { java.net.URI(url).host ?: "" } catch (_: Exception) { "" }
        return profiles.firstOrNull { it.id != "generic" && it.match.containsMatchIn(host) }
            ?: profiles.first { it.id == "generic" }
    }
}
