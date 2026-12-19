package com.nigei.bypasskey

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.webkit.*
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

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
        ProxyPool.load(this)
        loadConfig()
        if (!checkPermissionsFirst()) return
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

    private fun checkPermissionsFirst(): Boolean {
        val missing = PermissionGate.missing(this)
        if (missing.isEmpty()) return true
        status.text = "Cần cấp quyền: ${missing.joinToString(", ")}"
        goBtn.isEnabled = false
        if (!PermissionGate.hasOverlay(this)) {
            Toast.makeText(this, "Cấp quyền hiển thị trên ứng dụng khác", Toast.LENGTH_LONG).show()
            PermissionGate.requestOverlay(this)
            return false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
        }
        PermissionGate.markAsked(this)
        return false
    }

    override fun onResume() {
        super.onResume()
        if (::web.isInitialized.not() && checkPermissionsFirst()) {
            goBtn.isEnabled = true
            setupWeb()
        } else if (::goBtn.isInitialized) {
            goBtn.isEnabled = true
        }
    }

    private fun setupWeb() {
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.cacheMode = WebSettings.LOAD_DEFAULT
        web.settings.userAgentString = "Mozilla/5.0 (Linux; Android 12) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"
        web.addJavascriptInterface(Bridge(), "AndroidBridge")

        web.webViewClient = object : WebViewClient() {
            override fun onPageFinished(v: WebView?, url: String?) {
                if (url != null && url.startsWith("data:")) return
                profile = SiteRegistry.find(url ?: "")
                if (t0 == 0L) t0 = System.currentTimeMillis()
                launched = false
                status.text = "[${profile?.id}] vòng ${bypassDepth + 1}/$maxDepth"
                v?.evaluateJavascript("window.__nigeiRunning = false; navigator.webdriver = false;", null)
                v?.evaluateJavascript(Automation.buildJs(profile!!, cfg), null)
            }
            override fun onReceivedError(v: WebView?, req: WebResourceRequest?, err: WebResourceError?) {
                val p = ProxyPool.rotate()
                if (p != null) {
                    ProxyPool.applyTo(web, p)
                    status.text = "Lỗi mạng → proxy ${p.substringBefore('@')}"
                    v?.reload()
                }
            }
        }

        goBtn.isEnabled = true
        goBtn.setOnClickListener {
            val u = urlInput.text.toString().trim()
            if (u.isBlank()) { Toast.makeText(this, "Dán link", Toast.LENGTH_SHORT).show(); return@setOnClickListener }
            LinkChain.reset()
            LinkAggregator.clear()
            bypassDepth = 0
            t0 = 0L
            launched = false
            loadConfig()
            ProxyPool.applyTo(web, ProxyPool.current())
            profile = SiteRegistry.find(u)
            status.text = "Mở..."
            web.loadUrl(u)
        }

        findViewById<Button>(R.id.cfgBtn).setOnClickListener { showConfigDialog() }
    }

    private fun showConfigDialog() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
        }
        val depthLbl = TextView(this).apply { text = "maxDepth: $maxDepth" }
        val depthBar = SeekBar(this).apply {
            max = 9; progress = maxDepth - 1
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    maxDepth = p + 1
                    depthLbl.text = "maxDepth: $maxDepth"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        val timeoutLbl = TextView(this).apply { text = "HEAD timeout: ${headTimeoutMs}ms" }
        val timeoutBar = SeekBar(this).apply {
            max = 25; progress = (headTimeoutMs - 500) / 100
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
        }
        val proxyInput = EditText(this).apply {
            hint = "Proxy list (mỗi dòng 1 proxy host:port)"
            minLines = 3
        }
        layout.addView(depthLbl); layout.addView(depthBar)
        layout.addView(timeoutLbl); layout.addView(timeoutBar)
        layout.addView(headCheck)
        layout.addView(TextView(this).apply {
            text = "Proxy (host:port mỗi dòng):"
            setPadding(0, 16, 0, 4)
        })
        layout.addView(proxyInput)

        AlertDialog.Builder(this)
            .setTitle("Cấu hình")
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

    fun evaluate(js: String) { web.evaluateJavascript(js, null) }

    private fun handleResult(rawLink: String) {
        if (launched) return
        val picked = IntentLauncher.pickBest(LinkAggregator.all().map { it.second }) ?: rawLink
        if (launched) return

        Thread {
            val res = if (useHeadCheck) RedirectChecker.follow(picked, 5, headTimeoutMs)
                      else RedirectChecker.Result(picked, 0, LinkChain.isShortener(picked), LinkChain.isDirect(picked))

            runOnUiThread {
                if (launched) return@runOnUiThread
                val finalUrl = res.finalUrl

                if (res.direct || LinkChain.isDirect(finalUrl)) {
                    launched = true
                    val ms = if (t0 > 0) System.currentTimeMillis() - t0 else 0
                    status.text = "✔ ${ms}ms | direct → Chrome"
                    IntentLauncher.open(this, finalUrl)
                    return@runOnUiThread
                }

                val stillShort = res.stillShortener || LinkChain.isShortener(finalUrl)
                if (stillShort) {
                    if (bypassDepth >= maxDepth) {
                        launched = true
                        status.text = "Hết vòng → SORRY USER"
                        WarningPage.showIn(web, finalUrl, maxDepth)
                        return@runOnUiThread
                    }
                    bypassDepth++
                    LinkChain.push(finalUrl)
                    LinkAggregator.clear()
                    status.text = "Vòng ${bypassDepth + 1}/$maxDepth → ${finalUrl.take(40)}"
                    profile = SiteRegistry.find(finalUrl)
                    launched = false
                    web.evaluateJavascript("window.__nigeiRunning = false;", null)
                    web.loadUrl(finalUrl)
                    return@runOnUiThread
                }

                launched = true
                status.text = "✔ mở Chrome (link lạ)"
                IntentLauncher.open(this, finalUrl)
            }
        }.start()
    }

    inner class Bridge {
        @JavascriptInterface fun onCaptcha(sel: String) = runOnUiThread {
            val info = CaptchaDetector.detect(web, sel)
            CaptchaOverlay(this@MainActivity, info) {
                web.evaluateJavascript("window.__nigeiRunning = false;", null)
                web.evaluateJavascript(Automation.buildJs(profile!!, cfg), null)
            }.show()
        }

        @JavascriptInterface fun onKey(k: String) = runOnUiThread {
            val ms = if (t0 > 0) System.currentTimeMillis() - t0 else 0
            LinkAggregator.add(profile?.id ?: "generic", k)
            status.text = "✔ ${ms}ms | ${k.take(50)}"
            val best = LinkAggregator.best() ?: return@runOnUiThread
            (getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager)
                .setPrimaryClip(android.content.ClipData.newPlainText("k", best))
            History.save(this@MainActivity, profile?.id ?: "generic", best)
            val direct = LinkAggregator.all().map { it.second }.firstOrNull { LinkChain.isDirect(it) }
            if (direct != null) handleResult(direct)
            else if (k.startsWith("http")) handleResult(k)
        }

        @JavascriptInterface fun onStep(s: String) = runOnUiThread {
            status.text = "vòng ${bypassDepth + 1} → $s"
        }
    }
}
