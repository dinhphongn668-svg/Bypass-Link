package com.nigei.bypasskey

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.*
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    private lateinit var web: WebView
    private lateinit var urlInput: EditText
    private lateinit var status: TextView
    private lateinit var goBtn: Button
    private lateinit var tier: DeviceTier
    private lateinit var cfg: AutomationConfig

    private var profile: SiteProfile? = null
    private var t0 = 0L
    private var launched = false
    private var bypassDepth = 0
    private var maxDepth = 4
    private var useHeadCheck = true
    private var headTimeoutMs = 1500
    private var activeOverlay: CaptchaOverlay? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        setContentView(R.layout.activity_main)

        tier = DeviceTierDetector.detect(this)
        cfg = configFor(tier)

        urlInput = findViewById(R.id.urlInput)
        status = findViewById(R.id.status)
        web = findViewById(R.id.web)
        goBtn = findViewById(R.id.goBtn)

        findViewById<TextView>(R.id.headerName).text = "Dphong"
        findViewById<TextView>(R.id.headerSub).text = "Bypass Link · Auto Tool"

        ProxyPool.load(this)
        loadConfig()

        if (!PermissionGate.hasOverlay(this)) {
            status.text = "Dphong · Cấp quyền hiển thị trên ứng dụng khác"
            PermissionGate.requestOverlay(this)
        } else {
            status.text = "Dphong · Sẵn sàng"
        }

        setupWeb()
    }

    private fun loadConfig() {
        val sp = getSharedPreferences("cfg", MODE_PRIVATE)
        maxDepth = sp.getInt("maxDepth", 4)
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

    override fun onResume() {
        super.onResume()
        if (::goBtn.isInitialized && PermissionGate.hasOverlay(this)) {
            goBtn.isEnabled = true
        }
    }

    private fun setupWeb() {
        web.setBackgroundColor(0xFF000000.toInt())
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.databaseEnabled = true
        web.settings.cacheMode = WebSettings.LOAD_DEFAULT
        web.settings.userAgentString =
            "Mozilla/5.0 (Linux; Android 12; SM-G991B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"

        web.addJavascriptInterface(Bridge(), "AndroidBridge")

        web.webViewClient = object : WebViewClient() {
            override fun onPageStarted(v: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                super.onPageStarted(v, url, favicon)
                status.text = "Dphong · Đang tải..."
            }

            override fun onPageFinished(v: WebView?, url: String?) {
                super.onPageFinished(v, url)
                if (url != null && url.startsWith("data:")) return

                profile = SiteRegistry.find(url ?: "")
                if (t0 == 0L) t0 = System.currentTimeMillis()
                launched = false
                status.text = "Dphong · [${profile?.id}] vòng ${bypassDepth + 1}/$maxDepth"

                v?.evaluateJavascript("window.__nigeiRunning = false; navigator.webdriver = false;", null)
                profile?.let {
                    v?.evaluateJavascript(Automation.buildJs(it, cfg), null)
                }
            }

            override fun onReceivedError(v: WebView?, req: WebResourceRequest?, err: WebResourceError?) {
                val p = ProxyPool.rotate()
                if (p != null) {
                    ProxyPool.applyTo(web, p)
                    status.text = "Dphong · Lỗi mạng → proxy ${p.substringBefore('@')}"
                    v?.reload()
                }
            }
        }

        goBtn.isEnabled = true
        goBtn.setOnClickListener {
            val u = urlInput.text.toString().trim()
            if (u.isBlank()) {
                Toast.makeText(this, "Dán link vào", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            activeOverlay?.dismiss()
            activeOverlay = null
            LinkChain.reset()
            LinkAggregator.clear()
            bypassDepth = 0
            t0 = 0L
            launched = false
            loadConfig()
            ProxyPool.applyTo(web, ProxyPool.current())
            profile = SiteRegistry.find(u)
            status.text = "Dphong · Đang mở..."
            web.loadUrl(u)
        }

        findViewById<Button>(R.id.cfgBtn).setOnClickListener { showConfigDialog() }
    }

    private fun showConfigDialog() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
        }

        val depthLbl = TextView(this).apply {
            text = "maxDepth: $maxDepth"
            setTextColor(0xFFFFFFFF.toInt())
        }
        val depthBar = SeekBar(this).apply {
            max = 9
            progress = maxDepth - 1
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    maxDepth = p + 1
                    depthLbl.text = "maxDepth: $maxDepth"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }

        val timeoutLbl = TextView(this).apply {
            text = "HEAD timeout: ${headTimeoutMs}ms"
            setTextColor(0xFFFFFFFF.toInt())
        }
        val timeoutBar = SeekBar(this).apply {
            max = 25
            progress = (headTimeoutMs - 500) / 100
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    headTimeoutMs = 500 + p * 100
                    timeoutLbl.text = "HEAD timeout: ${headTimeoutMs}ms"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }

        val headCheck = CheckBox(this).apply {
            text = "HEAD redirect check"
            isChecked = useHeadCheck
            setTextColor(0xFFFFFFFF.toInt())
        }

        val proxyInput = EditText(this).apply {
            hint = "Proxy list (mỗi dòng 1 proxy host:port)"
            setHintTextColor(0xFF888888.toInt())
            setTextColor(0xFFFFFFFF.toInt())
            minLines = 3
        }

        layout.addView(depthLbl)
        layout.addView(depthBar)
        layout.addView(timeoutLbl)
        layout.addView(timeoutBar)
        layout.addView(headCheck)
        layout.addView(TextView(this).apply {
            text = "Proxy (host:port mỗi dòng):"
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(0, 16, 0, 4)
        })
        layout.addView(proxyInput)

        AlertDialog.Builder(this)
            .setTitle("Dphong · Cấu hình")
            .setView(layout)
            .setPositiveButton("Lưu") { _, _ ->
                useHeadCheck = headCheck.isChecked
                saveConfig()
                val list = proxyInput.text.toString().split("\n").map { it.trim() }.filter { it.isNotBlank() }
                ProxyPool.save(this, list)
                Toast.makeText(this, "Đã lưu", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    fun evaluate(js: String) {
        web.evaluateJavascript(js, null)
    }

    private fun resumeAutomation() {
        web.evaluateJavascript("window.__nigeiRunning = false;", null)
        profile?.let {
            web.evaluateJavascript(Automation.buildJs(it, cfg), null)
        }
    }

    private fun handleResult(rawLink: String) {
        if (launched) return

        val picked = IntentLauncher.pickBest(LinkAggregator.all().map { it.second }) ?: rawLink
        if (launched) return

        Thread {
            val res = if (useHeadCheck) {
                RedirectChecker.follow(picked, 5, headTimeoutMs)
            } else {
                RedirectChecker.Result(
                    picked,
                    0,
                    LinkChain.isShortener(picked),
                    LinkChain.isDirect(picked)
                )
            }

            runOnUiThread {
                if (launched) return@runOnUiThread
                val finalUrl = res.finalUrl

                if (res.direct || LinkChain.isDirect(finalUrl)) {
                    launched = true
                    val ms = if (t0 > 0) System.currentTimeMillis() - t0 else 0
                    status.text = "Dphong · ✔ ${ms}ms | direct → Chrome"
                    IntentLauncher.open(this, finalUrl)
                    return@runOnUiThread
                }

                val stillShort = res.stillShortener || LinkChain.isShortener(finalUrl)
                if (stillShort) {
                    if (bypassDepth >= maxDepth) {
                        launched = true
                        status.text = "Dphong · Hết vòng → SORRY USER"
                        WarningPage.showIn(web, finalUrl, maxDepth)
                        return@runOnUiThread
                    }

                    bypassDepth++
                    LinkChain.push(finalUrl)
                    LinkAggregator.clear()
                    status.text = "Dphong · Vòng ${bypassDepth + 1}/$maxDepth → ${finalUrl.take(40)}"
                    profile = SiteRegistry.find(finalUrl)
                    launched = false
                    web.evaluateJavascript("window.__nigeiRunning = false;", null)
                    web.loadUrl(finalUrl)
                    return@runOnUiThread
                }

                launched = true
                status.text = "Dphong · ✔ mở Chrome (link lạ)"
                IntentLauncher.open(this, finalUrl)
            }
        }.start()
    }

    inner class Bridge {
        @JavascriptInterface
        fun onCaptcha(sel: String) = runOnUiThread {
            if (activeOverlay != null) return@runOnUiThread

            val info = CaptchaDetector.detect(web, sel)
            status.text = "Dphong · Captcha [${info.type}] — xử lý trong WebView"

            val overlay = CaptchaOverlay(this@MainActivity, info) {
                activeOverlay = null
                status.text = "Dphong · Tiếp tục tự động..."
                resumeAutomation()
            }
            activeOverlay = overlay
            overlay.show()
        }

        @JavascriptInterface
        fun onKey(k: String) = runOnUiThread {
            val ms = if (t0 > 0) System.currentTimeMillis() - t0 else 0
            LinkAggregator.add(profile?.id ?: "generic", k)
            status.text = "Dphong · ✔ ${ms}ms | ${k.take(50)}"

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
            status.text = "Dphong · vòng ${bypassDepth + 1} → $s"
        }
    }
}
