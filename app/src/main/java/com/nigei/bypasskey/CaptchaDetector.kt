package com.nigei.bypasskey

import android.webkit.WebView

data class CaptchaInfo(
    val type: String, val domain: String, val pageDomain: String,
    val selector: String, val instruction: String
)

object CaptchaDetector {
    fun detect(web: WebView, selectorHint: String): CaptchaInfo {
        val type = when {
            selectorHint.contains("turnstile") -> "turnstile"
            selectorHint.contains("hcaptcha") -> "hcaptcha"
            selectorHint.contains("recaptcha") -> "recaptcha"
            selectorHint.contains("arkoselabs") || selectorHint.contains("funcaptcha") -> "funcaptcha"
            selectorHint.contains("geetest") -> "geetest"
            selectorHint.contains("slide") || selectorHint.contains("slider") -> "slider"
            selectorHint.contains("challenge-form") -> "cloudflare_js"
            selectorHint.contains("img") || selectorHint.contains("canvas") -> "image"
            selectorHint.contains("input") || selectorHint.contains("captcha") -> "text"
            else -> "unknown"
        }
        val domain = when (type) {
            "turnstile" -> "challenges.cloudflare.com"
            "hcaptcha" -> "hcaptcha.com"
            "recaptcha" -> "google.com/recaptcha"
            "funcaptcha" -> "arkoselabs.com"
            "geetest" -> "geetest.com"
            "cloudflare_js" -> "cloudflare.com"
            else -> ""
        }
        var page = ""
        web.evaluateJavascript("location.hostname") { v -> page = v?.trim('"') ?: "" }
        return CaptchaInfo(type, domain, page, selectorHint, instruction(type))
    }

    private fun instruction(type: String) = when (type) {
        "turnstile" -> "Tick ô Cloudflare 'Verify you are human' trong WebView rồi bấm 'Đã xong'."
        "hcaptcha" -> "Chọn ảnh theo hCaptcha yêu cầu, bấm Verify."
        "recaptcha" -> "Bấm 'I'm not a robot' hoặc chọn ảnh theo yêu cầu."
        "funcaptcha" -> "Xoay/ghép hình theo FunCaptcha yêu cầu."
        "geetest" -> "Kéo slider hoặc chọn ảnh GeeTest."
        "slider" -> "Kéo thanh trượt cho khớp."
        "cloudflare_js" -> "Chờ Cloudflare xác minh (~5s), đừng tắt WebView."
        "image" -> "Nhập chữ/số trong ảnh captcha vào ô bên dưới."
        "text" -> "Nhập mã captcha vào ô bên dưới."
        else -> "Xử lý captcha trong WebView rồi bấm 'Đã xong'."
    }
}
