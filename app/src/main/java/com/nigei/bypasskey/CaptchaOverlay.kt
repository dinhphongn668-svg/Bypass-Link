package com.nigei.bypasskey

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.*
import android.widget.*

class CaptchaOverlay(
    private val ctx: Context,
    private val info: CaptchaInfo,
    private val onResolved: () -> Unit
) {
    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var bubble: View? = null
    private var panel: View? = null
    private var expanded = false

    private fun dp(v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()

    fun show() {
        if (bubble != null) return

        // Nút nổi nhỏ gọn — nằm sát mép phải, không che bàn phím
        val tv = TextView(ctx).apply {
            text = "🛡 CAPTCHA"
            setTextColor(Color.BLACK)
            textSize = 12f
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#00E676"))
                cornerRadius = dp(24).toFloat()
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = dp(8)
            y = dp(120)
        }

        tv.setOnClickListener { togglePanel() }
        wm.addView(tv, params)
        bubble = tv
    }

    private fun togglePanel() {
        if (expanded) { closePanel(); return }
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0A0A0A"))
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0A0A0A"))
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.parseColor("#00E676"))
            }
        }

        root.addView(TextView(ctx).apply {
            text = "[${info.type.uppercase()}] ${info.pageDomain}"
            setTextColor(Color.parseColor("#00E676"))
            textSize = 13f
        })
        root.addView(TextView(ctx).apply {
            text = info.instruction
            setTextColor(Color.WHITE)
            textSize = 12f
            setPadding(0, dp(6), 0, dp(8))
        })

        when (info.type) {
            "text", "image" -> {
                val input = EditText(ctx).apply {
                    hint = "Nhập captcha"
                    setHintTextColor(Color.GRAY)
                    setTextColor(Color.WHITE)
                    textSize = 13f
                }
                root.addView(input)
                root.addView(Button(ctx).apply {
                    text = "GỬI"
                    setTextColor(Color.BLACK)
                    backgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#00E676"))
                    setOnClickListener {
                        val js = """
                        (function(){
                          const el = document.querySelector('${info.selector}');
                          if (el) { el.value = '${input.text}'; el.dispatchEvent(new Event('input',{bubbles:true})); }
                        })();
                        """.trimIndent()
                        (ctx as MainActivity).evaluate(js)
                        closePanel()
                        bubble?.let { wm.removeView(it); bubble = null }
                        onResolved()
                    }
                })
            }
            else -> {
                root.addView(Button(ctx).apply {
                    text = "XONG — BẤM VÀO WEBVIEW"
                    setTextColor(Color.BLACK)
                    backgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#00E676"))
                    setOnClickListener {
                        closePanel()
                        bubble?.let { wm.removeView(it); bubble = null }
                        onResolved()
                    }
                })
            }
        }

        root.addView(Button(ctx).apply {
            text = "ẨN BẢNG"
            setTextColor(Color.WHITE)
            backgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#333333"))
            setOnClickListener { closePanel() }
        })

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(220)  // cao lên để không đè bàn phím
        }

        wm.addView(root, params)
        panel = root
        expanded = true
    }

    private fun closePanel() {
        panel?.let { wm.removeView(it) }
        panel = null
        expanded = false
    }

    fun dismiss() {
        closePanel()
        bubble?.let { wm.removeView(it) }
        bubble = null
    }
}
