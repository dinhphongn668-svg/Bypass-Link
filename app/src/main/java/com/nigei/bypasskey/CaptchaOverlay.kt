package com.nigei.bypasskey

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.view.*
import android.widget.*

class CaptchaOverlay(
    private val ctx: Context,
    private val info: CaptchaInfo,
    private val onResolved: () -> Unit
) {
    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var view: View? = null

    fun show() {
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.BOTTOM }

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xEE111111.toInt())
            setPadding(32, 24, 32, 24)
        }
        root.addView(TextView(ctx).apply {
            text = "[ ${info.type.uppercase()} ]  ${info.pageDomain}"
            setTextColor(Color.rgb(0, 255, 140)); textSize = 16f
        })
        root.addView(TextView(ctx).apply {
            text = info.instruction; setTextColor(Color.WHITE); textSize = 14f
            setPadding(0, 8, 0, 16)
        })

        when (info.type) {
            "text", "image" -> {
                val input = EditText(ctx).apply {
                    hint = "Nhập captcha"; setHintTextColor(Color.GRAY); setTextColor(Color.WHITE)
                }
                root.addView(input)
                root.addView(Button(ctx).apply {
                    text = "Xác nhận"
                    setOnClickListener {
                        val js = """
                        (function(){
                          const el = document.querySelector('${info.selector}');
                          if (el) { el.value = '${input.text}'; el.dispatchEvent(new Event('input',{bubbles:true})); }
                        })();
                        """.trimIndent()
                        (ctx as MainActivity).evaluate(js)
                        dismiss(); onResolved()
                    }
                })
            }
            "cloudflare_js" -> {
                root.addView(TextView(ctx).apply {
                    text = "Đang chờ Cloudflare xác minh tự động..."; setTextColor(Color.YELLOW)
                })
                root.addView(Button(ctx).apply {
                    text = "Tiếp tục"
                    setOnClickListener { dismiss(); onResolved() }
                })
            }
            else -> {
                root.addView(Button(ctx).apply {
                    text = "Tôi đã bấm xong"
                    setOnClickListener { dismiss(); onResolved() }
                })
            }
        }
        root.addView(Button(ctx).apply {
            text = "Đóng"; setOnClickListener { dismiss() }
        })
        wm.addView(root, params)
        view = root
    }

    fun dismiss() { view?.let { wm.removeView(it); view = null } }
}
