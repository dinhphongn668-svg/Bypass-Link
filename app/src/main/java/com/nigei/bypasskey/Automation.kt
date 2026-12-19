package com.nigei.bypasskey

object Automation {
    fun buildJs(profile: SiteProfile, cfg: AutomationConfig): String {
        val captchaJson = profile.captchaSelectors.joinToString(",") { "\"$it\"" }
        val keyJson = profile.keySelectors.joinToString(",") { "\"$it\"" }
        return """
        (function() {
          if (window.__nigeiRunning) return;
          window.__nigeiRunning = true;
          const CFG = { tick: ${cfg.tickMs}, captcha: [$captchaJson], keys: [$keyJson] };
          const log = (s) => window.AndroidBridge && window.AndroidBridge.onStep(s);
          const visible = (el) => el && el.offsetParent !== null;
          const norm = (s) => (s || '').toString().toLowerCase().replace(/\s+/g, ' ').trim();
          const sleep = (ms) => new Promise(r => setTimeout(r, ms));

          function findCaptcha() {
            for (const s of CFG.captcha) {
              try {
                const els = document.querySelectorAll(s);
                for (const el of els) {
                  if (visible(el)) {
                    // Chỉ coi là captcha khi nó đang thực sự hiện rõ, không phải iframe ẩn
                    const rect = el.getBoundingClientRect();
                    if (rect.width > 20 && rect.height > 20) return { selector: s, el };
                  }
                }
              } catch (e) {}
            }
            return null;
          }

          function findKey() {
            const out = new Set();
            for (const s of CFG.keys) {
              try {
                document.querySelectorAll(s).forEach(el => {
                  if (!visible(el)) return;
                  const v = (el.innerText || el.href || el.value || '').trim();
                  if (!v || v.length < 4) return;
                  if (/^(continue|next|skip|verify|download|get link)$/i.test(v)) return;
                  if (/^javascript:/i.test(v)) return;
                  if (/^(https?:)?\/\/(www\.)?(google|facebook|twitter|youtube|instagram)\./i.test(v)) return;
                  if (v.startsWith('http') || /^[A-Za-z0-9_\-]{8,}$/.test(v) || /\.(apk|zip|rar|txt)$/i.test(v)) {
                    out.add(v);
                  }
                });
              } catch (e) {}
            }
            return [...out];
          }

          function clickByText(txt) {
            const t = norm(txt);
            const cand = document.querySelectorAll('button,a,.btn,[onclick],div[role=button],input[type=submit],span[onclick]');
            for (const b of cand) {
              if (!visible(b)) continue;
              const s = norm(b.innerText || b.value || '');
              if (s === t || (s.length < 30 && s.includes(t))) {
                try { b.scrollIntoView({block:'center'}); b.click(); return true; } catch (e) {}
              }
            }
            return false;
          }

          function clickAnyActionButton() {
            // Quét các nút có chữ phổ biến của link4m / traffic / yeumoney
            const words = [
              'get link', 'nhận link', 'lấy link', 'tiếp tục', 'continue', 'next',
              'skip', 'bỏ qua', 'start', 'bắt đầu', 'verify', 'xác nhận',
              'i understand', 'tôi hiểu', 'click here', 'click vào đây', 'download'
            ];
            for (const w of words) {
              if (clickByText(w)) { log('CLICK:' + w); return true; }
            }
            // Nếu không có chữ, thử click nút primary đang chớp
            const primary = document.querySelector('.btn-primary, .btn-success, button[type=submit], a.btn');
            if (primary && visible(primary)) {
              try { primary.click(); log('CLICK:primary'); return true; } catch (e) {}
            }
            return false;
          }

          function skipTimers() {
            document.querySelectorAll('[id*=timer],[class*=timer],[id*=count],[class*=countdown],[class*=count-down],#time').forEach(el => {
              const v = (el.innerText || '').trim();
              if (/^\d+$/.test(v) && parseInt(v) > 0) el.innerText = '0';
            });
          }

          function removeAds() {
            document.querySelectorAll('iframe[src*="doubleclick"],iframe[src*="googlesyndication"],.ads,[id*=ads],[class*=ads]').forEach(e => {
              try { e.remove(); } catch (err) {}
            });
          }

          let lastUrl = location.href;
          let actionsDone = 0;

          async function tick() {
            if (location.href !== lastUrl) {
              lastUrl = location.href;
              actionsDone = 0;
              log('PAGE:' + location.hostname);
            }

            // Kiểm tra captcha trước — nếu có thì dừng và báo app
            const c = findCaptcha();
            if (c) {
              window.AndroidBridge.onCaptcha(c.selector);
              window.__nigeiRunning = false;
              return;
            }

            // Kiểm tra key/link
            const keys = findKey();
            if (keys.length) {
              keys.forEach(k => window.AndroidBridge.onKey(k));
              window.__nigeiRunning = false;
              return;
            }

            // Tự bấm
            removeAds();
            skipTimers();
            if (clickAnyActionButton()) {
              actionsDone++;
            }

            // Nếu bấm nhiều lần mà không thấy link/captcha, thử cuộn trang
            if (actionsDone > 5) {
              window.scrollTo(0, document.body.scrollHeight);
              actionsDone = 0;
            }

            setTimeout(tick, CFG.tick);
          }

          // Chờ trang ổn định rồi bắt đầu
          if (document.readyState === 'complete') {
            setTimeout(tick, 800);
          } else {
            window.addEventListener('load', () => setTimeout(tick, 800));
          }
        })();
        """.trimIndent()
    }
}
