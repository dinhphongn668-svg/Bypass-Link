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
  if (window.__filled === undefined) window.__filled = false;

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

  function findKey() {
    var out = [];
    function add(v) {
      if (!v) return;
      v = v.toString().trim();
      if (v.length < 4) return;
      if (/^(continue|next|skip|verify|download|get link|click here|tiếp tục)$/i.test(v)) return;
      if (/^javascript:/i.test(v)) return;
      if (/^(https?:)?\/\/(www\.)?(google|facebook|twitter|youtube|instagram)\./i.test(v)) return;
      if (v.indexOf('http') === 0 || /\.(apk|zip|rar|txt)$/i.test(v) || /^[A-Za-z0-9_\-]{10,}$/.test(v)) {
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

    var links = document.querySelectorAll('a[href]');
    for (var k = 0; k < links.length; k++) {
      var h = links[k].href || '';
      if (/\.(apk|zip|rar)|mediafire|drive\.google|mega\.nz|dropbox|fshare|gofile/i.test(h)) add(h);
      if (/\/(go|link|redirect|out|download|solved|token|file|dl)\//i.test(h)) add(h);
    }

    var oncs = document.querySelectorAll('[onclick]');
    for (var m = 0; m < oncs.length; m++) {
      var oc = oncs[m].getAttribute('onclick') || '';
      var urls = oc.match(/https?:\/\/[^\s'"<>]+/g);
      if (urls) urls.forEach(add);
    }

    var datas = document.querySelectorAll('[data-url],[data-href],[data-link]');
    for (var d = 0; d < datas.length; d++) {
      add(datas[d].getAttribute('data-url') || datas[d].getAttribute('data-href') || datas[d].getAttribute('data-link'));
    }

    return out;
  }

  function fillForm() {
    if (window.__filled) return;
    var inputs = document.querySelectorAll('input[type=text],input[type=url],input:not([type])');
    var filled = false;
    for (var i = 0; i < inputs.length; i++) {
      var inp = inputs[i];
      if (!visible(inp)) continue;
      if (inp.value && inp.value.length > 3) continue;
      var name = (inp.name || inp.id || inp.placeholder || '').toLowerCase();
      if (name.indexOf('captcha') !== -1) continue;
      inp.value = 'https://google.com';
      inp.dispatchEvent(new Event('input', {bubbles:true}));
      filled = true;
    }
    if (filled) window.__filled = true;
  }

  function clickByText(txt) {
    var t = norm(txt);
    var cand = document.querySelectorAll('button,a,.btn,[onclick],div[role=button],input[type=submit],span[onclick],label');
    for (var i = 0; i < cand.length; i++) {
      var b = cand[i];
      if (!visible(b)) continue;
      var s = norm(b.innerText || b.value || '');
      if (s === t || (s.length < 45 && s.indexOf(t) !== -1)) {
        try { b.scrollIntoView({block:'center'}); b.click(); return true; } catch (e) {}
      }
    }
    return false;
  }

  function clickAnyActionButton() {
    var words = [
      'get link','nhận link','lấy link','lấy mã','tiếp tục','continue','next',
      'skip','bỏ qua','start','bắt đầu','verify','xác nhận','xác minh',
      'i understand','tôi hiểu','click here','click vào đây','download','go to link',
      'nhấp vào đây','click để tiếp tục','tiếp tục ngay','click to continue',
      'yes','đồng ý','ok','thực hiện','hoàn thành','mở link'
    ];
    for (var i = 0; i < words.length; i++) {
      if (clickByText(words[i])) { log('CLICK:' + words[i]); return true; }
    }
    var p = document.querySelector('.btn-primary,.btn-success,button[type=submit],a.btn,.button,.submit');
    if (p && visible(p)) { try { p.click(); log('CLICK:primary'); return true; } catch (e) {} }
    return false;
  }

  function skipTimers() {
    var sel = '[id*=timer],[class*=timer],[id*=count],[class*=countdown],[class*=count-down],#time,.time';
    document.querySelectorAll(sel).forEach(function(el) {
      var v = (el.innerText || '').trim();
      if (/^\d+$/.test(v) && parseInt(v) > 0) el.innerText = '0';
      // bấm nút unlock bị disable bởi timer
      el.style.display = 'none';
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

  function autoSubmitForm() {
    var forms = document.querySelectorAll('form');
    for (var i = 0; i < forms.length; i++) {
      var f = forms[i];
      var hasCaptcha = f.querySelector('.g-recaptcha,.h-captcha,.cf-turnstile');
      if (hasCaptcha && !window.__captchaCleared) continue;
      var btn = f.querySelector('button[type=submit],input[type=submit]');
      if (btn && visible(btn)) {
        try { btn.click(); log('SUBMIT'); return true; } catch (e) {}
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
      window.__filled = false;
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
      // nếu vẫn còn ở trang trung gian go/... thì bấm nút trước đã
      if (/\/(go|link|redirect|out)\//i.test(location.pathname) && idle < 5) {
        if (clickAnyActionButton()) { idle++; setTimeout(tick, CFG.tick); return; }
      }
      for (var i = 0; i < keys.length; i++) {
        if (window.AndroidBridge) window.AndroidBridge.onKey(keys[i]);
      }
      window.__nigeiRunning = false;
      return;
    }

    removeAds();
    skipTimers();
    fillForm();
    var clicked = clickAnyActionButton();
    if (!clicked) clicked = autoSubmitForm();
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
