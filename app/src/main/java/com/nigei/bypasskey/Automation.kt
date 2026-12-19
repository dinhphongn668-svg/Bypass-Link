package com.nigei.bypasskey

object Automation {
    fun buildJs(profile: SiteProfile, cfg: AutomationConfig): String {
        val captchaJson = profile.captchaSelectors.joinToString(",") { "\"$it\"" }
        val keyJson = profile.keySelectors.joinToString(",") { "\"$it\"" }
        val tick = cfg.tickMs
        return """
(function() {
  if (window.__nigeiRunning) return;
  window.__nigeiRunning = true;
  if (window.__captchaCleared === undefined) window.__captchaCleared = false;

  var CFG = { tick: $tick, captcha: [$captchaJson], keys: [$keyJson] };
  var log = function(s) { if (window.AndroidBridge) window.AndroidBridge.onStep(s); };
  var visible = function(el) { return el && el.offsetParent !== null; };
  var norm = function(s) { return (s || '').toString().toLowerCase().replace(/\s+/g, ' ').trim(); };

  function findCaptcha() {
    if (window.__captchaCleared) return null;
    for (var i = 0; i < CFG.captcha.length; i++) {
      var s = CFG.captcha[i];
      try {
        var els = document.querySelectorAll(s);
        for (var j = 0; j < els.length; j++) {
          var el = els[j];
          if (!visible(el)) continue;
          var r = el.getBoundingClientRect();
          if (r.width > 20 && r.height > 20) return { selector: s, el: el };
        }
      } catch (e) {}
    }
    return null;
  }

  // Lấy link đích thật từ trong trang, không lấy link rác
  function findKey() {
    var out = [];
    function add(v) {
      if (!v) return;
      v = v.toString().trim();
      if (v.length < 8) return;
      if (/^javascript:/i.test(v)) return;
      if (/^(https?:)?\/\/(www\.)?(google\.com|facebook\.com|twitter\.com|youtube\.com|instagram\.com|cloudflare\.com|traffics\d*\.com|trafficuser\.com)$/i.test(v)) return;
      if (/traffics\d*\.com\/[A-Za-z0-9]{5,8}$/i.test(v) && !/\/go\/|\/r\//i.test(v)) return;
      if (/\.(apk|zip|rar|7z|txt|pdf|exe)(\?|$)/i.test(v) ||
          /(mediafire|drive\.google|mega\.nz|dropbox|onedrive|fshare|gofile|filescdn)/i.test(v) ||
          /^[a-zA-Z0-9_\-]{16,}$/.test(v)) {
        if (out.indexOf(v) === -1) out.push(v);
      }
    }

    for (var i = 0; i < CFG.keys.length; i++) {
      try {
        var els = document.querySelectorAll(CFG.keys[i]);
        for (var j = 0; j < els.length; j++) {
          var el = els[j];
          if (!visible(el)) continue;
          add(el.innerText || el.href || el.value || '');
        }
      } catch (e) {}
    }

    // Link thật thường nằm trong thẻ a hoặc biến JS của trang
    document.querySelectorAll('a[href]').forEach(function(a) {
      add(a.href);
    });
    document.querySelectorAll('[onclick]').forEach(function(el) {
      var m = (el.getAttribute('onclick') || '').match(/https?:\/\/[^\s'"<>]+/g);
      if (m) m.forEach(add);
    });
    document.querySelectorAll('script').forEach(function(sc) {
      var txt = sc.innerHTML || '';
      var m = txt.match(/https?:\/\/[^\s'"<>]+/g);
      if (m) m.forEach(function(u) {
        if (/\.(apk|zip|rar)|mediafire|drive\.google|mega\.nz|dropbox|fshare|gofile/i.test(u)) add(u);
      });
    });

    return out;
  }

  function clickByText(txt) {
    var t = norm(txt);
    var cand = document.querySelectorAll('button,a,.btn,[onclick],div[role=button],input[type=submit],span,label');
    for (var i = 0; i < cand.length; i++) {
      var b = cand[i];
      if (!visible(b)) continue;
      var s = norm(b.innerText || b.value || '');
      if (s === t || (s.length < 60 && s.indexOf(t) !== -1)) {
        try { b.scrollIntoView({block:'center'}); b.click(); return true; } catch (e) {}
      }
    }
    return false;
  }

  function clickActionButton() {
    var words = [
      'nhập mã xác nhận','nhập mã','xác nhận','xác minh','lấy mã','lấy link','nhận link',
      'get link','continue','tiếp tục','next','skip','bỏ qua','download','mở link','click to continue'
    ];
    for (var i = 0; i < words.length; i++) {
      if (clickByText(words[i])) { log('CLICK:' + words[i]); return true; }
    }
    var p = document.querySelector('.btn-primary,.btn-success,button[type=submit],a.btn');
    if (p && visible(p)) { try { p.click(); log('CLICK:primary'); return true; } catch (e) {} }
    return false;
  }

  function skipTimers() {
    document.querySelectorAll('[id*=timer],[class*=timer],[id*=count],[class*=countdown],#time,.time').forEach(function(el) {
      var v = (el.innerText || '').trim();
      if (/^\d+$/.test(v) && parseInt(v) > 0) el.innerText = '0';
    });
    document.querySelectorAll('button[disabled],.disabled').forEach(function(b) {
      try { b.disabled = false; b.classList.remove('disabled'); } catch (e) {}
    });
  }

  function removeAds() {
    document.querySelectorAll('iframe[src*="doubleclick"],iframe[src*="googlesyndication"],.ads,[id*=ads],[class*=ads]').forEach(function(e) {
      try { e.remove(); } catch (err) {}
    });
  }

  // Bấm nút gửi form nếu captcha đã qua
  function submitIfReady() {
    if (window.__captchaCleared) {
      var btn = document.querySelector('button[type=submit],input[type=submit],.btn-primary,.btn-success');
      if (btn && visible(btn)) {
        try { btn.click(); log('SUBMIT_AFTER_CAPTCHA'); return true; } catch (e) {}
      }
    }
    return false;
  }

  var lastUrl = location.href;
  var idle = 0;

  function tick() {
    if (location.href !== lastUrl) {
      lastUrl = location.href;
      idle = 0;
      window.__captchaCleared = false;
      log('PAGE:' + location.hostname);
    }

    // 1. Captcha chưa giải -> dừng, báo app để user bấm
    var c = findCaptcha();
    if (c) {
      if (window.AndroidBridge) window.AndroidBridge.onCaptcha(c.selector);
      window.__nigeiRunning = false;
      return;
    }

    // 2. Nếu captcha vừa qua -> bấm nút nhập mã / nút gửi ngay
    if (window.__captchaCleared) {
      if (submitIfReady()) {
        window.__captchaCleared = false; // tránh bấm liên tục
      }
    }

    // 3. Tìm link đích thật
    var keys = findKey();
    if (keys.length > 0) {
      for (var i = 0; i < keys.length; i++) {
        if (window.AndroidBridge) window.AndroidBridge.onKey(keys[i]);
      }
      window.__nigeiRunning = false;
      return;
    }

    // 4. Tự bấm nút nhiệm vụ và bỏ timer/ads
    removeAds();
    skipTimers();
    var clicked = clickActionButton();
    if (!clicked) {
      idle++;
      if (idle >= 5) {
        window.scrollBy(0, window.innerHeight * 0.8);
        idle = 0;
      }
    } else {
      idle = 0;
    }

    setTimeout(tick, CFG.tick);
  }

  if (document.readyState === 'complete') setTimeout(tick, 400);
  else window.addEventListener('load', function() { setTimeout(tick, 400); });
})();
        """.trimIndent()
    }
}
