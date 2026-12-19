package com.nigei.bypasskey

object WarningPage {
    fun html(lastUrl: String, depth: Int): String = """
    <!DOCTYPE html><html><head><meta charset="utf-8">
    <meta name="viewport" content="width=device-width,initial-scale=1">
    <title>SORRY USER</title>
    <style>
      body{margin:0;background:#0b0b0f;color:#fff;font-family:sans-serif;
           display:flex;align-items:center;justify-content:center;min-height:100vh;padding:24px}
      .box{max-width:420px;text-align:center}
      h1{color:#ff3b3b;font-size:28px;letter-spacing:2px;margin:0 0 16px}
      .msg{color:#ddd;line-height:1.6;font-size:15px}
      .msg b{color:#ffd93b}
      .link{margin-top:20px;word-break:break-all;background:#15151c;padding:12px;
            border-radius:8px;font-size:12px;color:#7fd6a0}
      .tag{display:inline-block;margin-top:16px;padding:6px 12px;
           background:#2a2a35;border-radius:6px;font-size:12px;color:#aaa}
    </style></head><body>
    <div class="box">
      <h1>SORRY USER</h1>
      <div class="msg">
        TÔI ĐÃ BYPASS <b>$depth LẦN</b> VÀ NÓ VẪN LÀ <b>LINK QUEST</b><br><br>
        Ô LINK QUEST BYPASS ${depth + 1}<br>
        <div class="link">$lastUrl</div>
      </div>
      <div class="tag">Bypass depth: $depth / 4</div>
    </div></body></html>
    """.trimIndent()

    fun showIn(web: android.webkit.WebView, lastUrl: String, depth: Int) {
        web.loadDataWithBaseURL(null, html(lastUrl, depth), "text/html", "UTF-8", null)
    }
}
