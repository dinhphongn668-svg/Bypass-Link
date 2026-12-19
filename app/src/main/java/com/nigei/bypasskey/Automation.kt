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

  function findKey() {
    var out = [];
    function add(v) {
      if (!v) return;
      v = v.toString().trim();
      if (v.length < 10) return;
      if (/^javascript:/i.test(v)) return;
      if (/\.(apk|zip|rar|7z|txt|pdf|exe)(\?|$)/i.test(v) ||
          /(mediafire|drive\.google|mega\.nz|dropbox|onedrive|fshare|gofile|filescdn)/i.test(v)) {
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
    document.querySelectorAll('a[href]').forEach(function(a){ add(a.href); });
    document.querySelectorAll('[onclick]').forEach(function(el){
      var m = (el.getAttribute('onclick')||'').match(/https?:\/\/[^\s'"<>]+/g);
      if(m) m.forEach(add);
    });
    document.querySelectorAll('script').forEach(function(sc){
      var m = (sc.innerHTML||'').match(/https?:\/\/[^\s'"<>]+/g);
      if(m) m.forEach(add);
    });
    return out;
  }

  function clickMainButton() {
    var words = ['nhập mã xác nhận','nhập mã','xác nhận','lấy mã','lấy link','get link','continue','tiếp tục','download'];
    var cand = document.querySelectorAll('button,a,.btn,[onclick],div[role=button],input[type=submit]');
    for (var i = 0; i < cand.length; i++) {
      var b = cand[i];
      if (!visible(b)) continue;
      var s = (b.innerText || b.value || '').toLowerCase();
      for (var j = 0; j < words.length; j++) {
        if (s.indexOf(words[j]) !== -1) {
          try { b.scrollIntoView({block:'center'}); b.click(); return true; } catch (e) {}
        }
      }
    }
    return false;
  }

  var lastUrl = location.href;
  function tick() {
    if (location.href !== lastUrl) {
      lastUrl = location.href;
      window.__captchaCleared = false;
      log('PAGE:' + location.hostname);
    }
    var c = findCaptcha();
    if (c) {
      if (window.AndroidBridge) window.AndroidBridge.onCaptcha(c.selector);
      window.__nigeiRunning = false;
      return;
    }
    var keys = findKey();
    if (keys.length > 0) {
      keys.forEach(function(k){ if (window.AndroidBridge) window.AndroidBridge.onKey(k); });
      window.__nigeiRunning = false;
      return;
    }
    if (window.__captchaCleared) {
      if (clickMainButton()) {
        window.__captchaCleared = false;
        log('SUBMIT_AFTER_CAPTCHA');
      }
    }
    setTimeout(tick, CFG.tick);
  }
  if (document.readyState === 'complete') setTimeout(tick, 450);
  else window.addEventListener('load', function(){ setTimeout(tick, 450); });
})();
        """.trimIndent()
    }
}
