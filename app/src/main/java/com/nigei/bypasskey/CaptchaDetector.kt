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
        "recaptcha" -> "reCAPTCHA đang mở trong WebView. Bấm ô 'I'm not a robot' hoặc chọn ảnh → xong bấm nút XÁC MINH."
        "hcaptcha" -> "Chọn ảnh hCaptcha → Verify → bấm XÁC MINH."
        "turnstile" -> "Tích ô Cloudflare 'Verify you are human' → bấm XÁC MINH."
        "funcaptcha" -> "Xoay/ghép hình FunCaptcha → bấm XÁC MINH."
        "geetest" -> "Kéo slider / chọn ảnh GeeTest → bấm XÁC MINH."
        "slider" -> "Kéo thanh trượt cho khớp → bấm XÁC MINH."
        "cloudflare_js" -> "Chờ Cloudflare xác minh (~5s)."
        "image" -> "Nhập chữ/số trong ảnh captcha vào ô bên dưới → bấm XÁC MINH."
        "text" -> "Nhập mã captcha vào ô bên dưới → bấm XÁC MINH."
        else -> "Xử lý captcha trong WebView rồi bấm XÁC MINH."
    }
}
