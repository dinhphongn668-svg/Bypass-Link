package com.nigei.bypasskey

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.webkit.*
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    private lateinit var web: WebView
    private lateinit var urlInput: EditText
    private lateinit var status: TextView
    private lateinit var goBtn: Button
    private lateinit var cfgBtn: Button
    private lateinit var gateScreen: LinearLayout
    private lateinit var mainScreen: LinearLayout
    private lateinit var nameInput: EditText
    private lateinit var startBtn: Button
    private lateinit var headerUser: TextView
    private lateinit var glowLine: View

    private lateinit var tier: DeviceTier
    private lateinit var cfg: AutomationConfig
    private var userName: String = ""
    private var profile: SiteProfile? = null
    private var t0 = 0L
    private var launched = false
    private var bypassDepth = 0
    private var maxDepth = 5
    private var useHeadCheck = true
    private var headTimeoutMs = 1500
    private var activeOverlay: CaptchaOverlay? = null
    private var targetUrl: String = ""

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        setContentView(R.layout.activity_main)

        tier = DeviceTierDetector.detect(this)
        cfg = configFor(tier)

        gateScreen = findViewById(R.id.gateScreen)
        mainScreen = findViewById(R.id.mainScreen)
        nameInput = findViewById(R.id.nameInput)
        startBtn = findViewById(R.id.startBtn)
        urlInput = findViewById(R.id.urlInput)
        status = findViewById(R.id.status)
        web = findViewById(R.id.web)
        goBtn = findViewById(R.id.goBtn)
        cfgBtn = findViewById(R.id.cfgBtn)
        headerUser = findViewById(R.id.headerUser)
        glowLine = findViewById(R.id.glowLine)

        ProxyPool.load(this)
        loadConfig()

        val sp = getSharedPreferences("user", MODE_PRIVATE)
        userName = sp.getString("name", "") ?: ""
        if (userName.isNotBlank()) nameInput.setText(userName)

        startBtn.setOnClickListener { beginSession() }
        cfgBtn.setOnClickListener { showConfigDialog() }

        requestAllPermissions()
        setupWeb()
        startGlow()
        animateIn(gateScreen)
        pulse(startBtn)

        // Nhận link bắt được từ Accessibility
        AutoAccessibilityService.onUrlFound = { url ->
            runOnUiThread { if (url.contains("http")) processFoundLink(url) }
        }
    }

    private fun requestAllPermissions() {
        if (!PermissionGate.hasOverlay(this)) {
            status.text = "Cần cấp quyền hiển thị trên ứng dụng khác"
            PermissionGate.requestOverlay(this)
        }
        if (!isAccessibilityEnabled()) {
            Toast.makeText(this, "Bật Accessibility cho Volt Blitz Dphong để auto bấm", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        if (ShizukuBridge.isAvailable() && !ShizukuBridge.checkPermission()) {
            ShizukuBridge.requestPermission()
        }
    }

    private fun isAccessibilityEnabled(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return enabled.contains(packageName + "/" + AutoAccessibilityService::class.java.name)
    }

    private fun beginSession() {
        val n = nameInput.text.toString().trim()
        if (n.isBlank()) {
            Toast.makeText(this, "Nhập tên trước đã", Toast.LENGTH_SHORT).show()
            shake(nameInput); return
        }
        userName = n
        getSharedPreferences("user", MODE_PRIVATE).edit().putString("name", n).apply()
        headerUser.text = "Xin chào, $n"

        gateScreen.animate().alpha(0f).translationY(-80f).setDuration(280).withEndAction {
            gateScreen.visibility = View.GONE
            mainScreen.visibility = View.VISIBLE
            mainScreen.alpha = 0f
            mainScreen.translationY = 90f
            mainScreen.animate().alpha(1f).translationY(0f).setDuration(340)
                .setInterpolator(OvershootInterpolator(1.1f)).start()
            pulse(goBtn)
        }.start()

        status.text = "Đang bypass cho $n"
    }

    private fun loadConfig() {
        val sp = getSharedPreferences("cfg", MODE_PRIVATE)
        maxDepth = sp.getInt("maxDepth", 5)
        useHeadCheck = sp.getBoolean("headCheck", true)
        headTimeoutMs = sp.getInt("headTimeout", 1500)
    }

    private fun saveConfig() {
        getSharedPreferences("cfg", MODE_PRIVATE).edit()
            .putInt("maxDepth", maxDepth)
            .putBoolean("headCheck", useHeadCheck)
            .putInt("headTimeout", headTimeoutMs)
            .apply()
    }

    private fun startGlow() {
        ValueAnimator.ofFloat(0.2f, 1f).apply {
            duration = 1100
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { glowLine.alpha = it.animatedValue as Float }
            start()
        }
    }

    private fun animateIn(v: View) {
        v.alpha = 0f; v.translationY = 60f
        v.animate().alpha(1f).translationY(0f).setDuration(420).start()
    }

    private fun pulse(v: View) {
        ObjectAnimator.ofFloat(v, "scaleX", 1f, 1.03f, 1f).apply {
            duration = 1500; repeatCount = ObjectAnimator.INFINITE; start()
        }
        ObjectAnimator.ofFloat(v, "scaleY", 1f, 1.03f, 1f).apply {
            duration = 1500; repeatCount = ObjectAnimator.INFINITE; start()
        }
    }

    private fun shake(v: View) {
        ObjectAnimator.ofFloat(v, "translationX", 0f, 14f, -14f, 10f, -10f, 0f)
            .setDuration(360).start()
    }

    private fun flipStatus(text: String) {
        status.animate().alpha(0f).setDuration(90).withEndAction {
            status.text = text
            status.animate().alpha(1f).setDuration(140).start()
        }.start()
    }

    override fun onResume() {
        super.onResume()
        if (::goBtn.isInitialized && PermissionGate.hasOverlay(this)) goBtn.isEnabled = true
    }

    private fun setupWeb() {
        web.setBackgroundColor(0xFF000000.toInt())
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.databaseEnabled = true
        web.settings.cacheMode = WebSettings.LOAD_DEFAULT
        web.settings.javaScriptCanOpenWindowsAutomatically = true
        web.settings.setSupportMultipleWindows(false)
        web.settings.userAgentString =
            "Mozilla/5.0 (Linux; Android 12; SM-G991B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"
        web.addJavascriptInterface(Bridge(), "AndroidBridge")

        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView?, req: WebResourceRequest?): Boolean {
                val u = req?.url?.toString() ?: return false
                if (u.startsWith("http")) {
                    val dst = SiteRegistry.find(u)
                    if (dst.id != profile?.id) profile = dst
                }
                return false
            }

            override fun onPageStarted(v: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                super.onPageStarted(v, url, favicon)
                flipStatus("Đang bypass cho $userName · tải ${url?.substringAfter("//")?.substringBefore("/") ?: "..."}")
            }

            override fun onPageFinished(v: WebView?, url: String?) {
                super.onPageFinished(v, url)
                if (url != null && url.startsWith("data:")) return
                profile = SiteRegistry.find(url ?: "")
                if (t0 == 0L) t0 = System.currentTimeMillis()
                launched = false
                flipStatus("Đang bypass cho $userName · [${profile?.id}] vòng ${bypassDepth + 1}/$maxDepth")
                v?.evaluateJavascript("window.__nigeiRunning = false; window.__captchaCleared = false; navigator.webdriver = false;", null)
                profile?.let { v?.evaluateJavascript(Automation.buildJs(it, cfg), null) }
            }

            override fun onReceivedError(v: WebView?, req: WebResourceRequest?, err: WebResourceError?) {
                val p = ProxyPool.rotate()
                if (p != null) {
                    ProxyPool.applyTo(web, p)
                    flipStatus("Đang bypass cho $userName · đổi proxy")
                    v?.reload()
                }
            }
        }

        goBtn.setOnClickListener {
            val u = urlInput.text.toString().trim()
            if (u.isBlank()) {
                Toast.makeText(this, "Dán link vào", Toast.LENGTH_SHORT).show()
                shake(urlInput); return@setOnClickListener
            }
            startBypass(u)
        }
    }

    private fun startBypass(u: String) {
        activeOverlay?.dismiss(); activeOverlay = null
        LinkChain.reset(); LinkAggregator.clear()
        bypassDepth = 0; t0 = 0L; launched = false
        targetUrl = u
        loadConfig()
        profile = SiteRegistry.find(u)
        flipStatus("Đang bypass cho $userName · mở link")

        if (ShizukuBridge.isAvailable() && ShizukuBridge.checkPermission()) {
            // Dùng Chrome thật để qua Cloudflare + Accessibility bắt link
            status.text = "Đang bypass cho $userName · mở Chrome (Shizuku)"
            ShizukuBridge.openChromeWithUrl(this, u)
        } else {
            // Fallback WebView
            ProxyPool.applyTo(web, ProxyPool.current())
            web.loadUrl(u)
        }
    }

    private fun processFoundLink(url: String) {
        if (url.contains("traffics") || url.contains("link4m") || url.contains("trafficuser")) return
        if (LinkChain.isDirect(url)) {
            if (!launched) {
                launched = true
                val ms = if (t0 > 0) System.currentTimeMillis() - t0 else 0
                flipStatus("Đang bypass cho $userName · ✔ ${ms}ms → trình duyệt")
                ShizukuBridge.openChromeWithUrl(this, url)
            }
        } else if (url.startsWith("http") && url != targetUrl && url != web.url) {
            // link trung gian khác → nạp lại để đi tiếp
            if (bypassDepth < maxDepth) {
                bypassDepth++
                LinkChain.push(url)
                targetUrl = url
                ShizukuBridge.openChromeWithUrl(this, url)
            }
        }
    }

    private fun showConfigDialog() {
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32, 32, 32, 32) }

        val nameEdit = EditText(this).apply {
            setText(userName); setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0xFF888888.toInt()); hint = "Tên mới..."
        }
        val depthLbl = TextView(this).apply { text = "maxDepth: $maxDepth"; setTextColor(0xFFFFFFFF.toInt()) }
        val depthBar = SeekBar(this).apply {
            max = 9; progress = maxDepth - 1
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    maxDepth = p + 1; depthLbl.text = "maxDepth: $maxDepth"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        val timeoutLbl = TextView(this).apply { text = "HEAD timeout: ${headTimeoutMs}ms"; setTextColor(0xFFFFFFFF.toInt()) }
        val timeoutBar = SeekBar(this).apply {
            max = 25; progress = (headTimeoutMs - 500) / 100
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    headTimeoutMs = 500 + p * 100; timeoutLbl.text = "HEAD timeout: ${headTimeoutMs}ms"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        val headCheck = CheckBox(this).apply {
            text = "HEAD redirect check"; isChecked = useHeadCheck; setTextColor(0xFFFFFFFF.toInt())
        }

        layout.addView(TextView(this).apply { text = "Tên người dùng"; setTextColor(0xFFFFFFFF.toInt()) })
        layout.addView(nameEdit)
        layout.addView(depthLbl); layout.addView(depthBar)
        layout.addView(timeoutLbl); layout.addView(timeoutBar)
        layout.addView(headCheck)

        AlertDialog.Builder(this)
            .setTitle("Volt Blitz Dphong · Cấu hình")
            .setView(layout)
            .setPositiveButton("Lưu") { _, _ ->
                val nn = nameEdit.text.toString().trim()
                if (nn.isNotBlank()) {
                    userName = nn
                    getSharedPreferences("user", MODE_PRIVATE).edit().putString("name", nn).apply()
                    headerUser.text = "Xin chào, $nn"
                }
                useHeadCheck = headCheck.isChecked
                saveConfig()
                Toast.makeText(this, "Đã lưu", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    fun evaluate(js: String) { web.evaluateJavascript(js, null) }

    private fun forceScanLink() {
        web.evaluateJavascript("window.__captchaCleared = true; window.__nigeiRunning = false;", null)
        profile?.let { web.evaluateJavascript(Automation.buildJs(it, cfg), null) }
        // Bấm thử bằng Accessibility nếu đang có cửa sổ Chrome
        AutoAccessibilityService.instance?.clickText(listOf("NHẬP MÃ XÁC NHẬN", "Nhập mã xác nhận", "XÁC NHẬN", "LẤY LINK", "Lấy mã"))
    }

    private fun handleResult(rawLink: String) {
        if (launched) return
        val picked = IntentLauncher.pickBest(LinkAggregator.all().map { it.second }) ?: rawLink
        if (launched) return

        Thread {
            val res = if (useHeadCheck) RedirectChecker.follow(picked, 6, headTimeoutMs)
            else RedirectChecker.Result(picked, 0, LinkChain.isShortener(picked), LinkChain.isDirect(picked))

            runOnUiThread {
                if (launched) return@runOnUiThread
                val finalUrl = res.finalUrl
                if (LinkChain.isDirect(finalUrl)) {
                    launched = true
                    val ms = if (t0 > 0) System.currentTimeMillis() - t0 else 0
                    flipStatus("Đang bypass cho $userName · ✔ ${ms}ms → trình duyệt")
                    ShizukuBridge.openChromeWithUrl(this, finalUrl)
                } else if (bypassDepth >= maxDepth) {
                    launched = true
                    flipStatus("Đang bypass cho $userName · hết vòng → SORRY USER")
                    WarningPage.showIn(web, finalUrl, maxDepth)
                } else {
                    bypassDepth++
                    LinkChain.push(finalUrl)
                    targetUrl = finalUrl
                    profile = SiteRegistry.find(finalUrl)
                    launched = false
                    web.evaluateJavascript("window.__nigeiRunning = false; window.__captchaCleared = false;", null)
                    web.loadUrl(finalUrl)
                }
            }
        }.start()
    }

    inner class Bridge {
        @JavascriptInterface
        fun onCaptcha(sel: String) = runOnUiThread {
            if (activeOverlay != null) return@runOnUiThread
            val info = CaptchaDetector.detect(web, sel)
            flipStatus("Đang bypass cho $userName · xử lý captcha [${info.type}]")
            val overlay = CaptchaOverlay(this@MainActivity, info) {
                activeOverlay = null
                flipStatus("Đang bypass cho $userName · đang lấy mã...")
                forceScanLink()
            }
            activeOverlay = overlay
            overlay.show()
        }

        @JavascriptInterface
        fun onKey(k: String) = runOnUiThread {
            val ms = if (t0 > 0) System.currentTimeMillis() - t0 else 0
            LinkAggregator.add(profile?.id ?: "generic", k)
            flipStatus("Đang bypass cho $userName · ✔ ${ms}ms | ${k.take(40)}")
            val best = LinkAggregator.best() ?: return@runOnUiThread
            (getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager)
                .setPrimaryClip(android.content.ClipData.newPlainText("k", best))
            History.save(this@MainActivity, profile?.id ?: "generic", best)
            val direct = LinkAggregator.all().map { it.second }.firstOrNull { LinkChain.isDirect(it) }
            if (direct != null) handleResult(direct)
            else if (k.startsWith("http")) handleResult(k)
        }

        @JavascriptInterface
        fun onStep(s: String) = runOnUiThread {
            flipStatus("Đang bypass cho $userName · $s")
        }
    }
}
