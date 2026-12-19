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

          function findCaptcha() {
            for (const s of CFG.captcha) {
              try {
                const els = document.querySelectorAll(s);
                for (const el of els) {
                  if (!visible(el)) continue;
                  const r = el.getBoundingClientRect();
                  if (r.width > 20 && r.height > 20) return { selector: s, el };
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
                  if (v.startsWith('http') || /^[A-Za-z0-9_\-]{8,}$/.test(v) || /\.(apk|zip|rar|txt)$/i.test(v)) out.add(v);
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
              if (s === t || (s.length < 40 && s.includes(t))) {
                try { b.scrollIntoView({block:'center'}); b.click(); return true; } catch (e) {}
              }
            }
            return false;
          }

          function clickAnyActionButton() {
            const words = [
              'get link','nhận link','lấy link','tiếp tục','continue','next',
              'skip','bỏ qua','start','bắt đầu','verify','xác nhận',
              'i understand','tôi hiểu','click here','click vào đây','download','go to link'
            ];
            for (const w of words) if (clickByText(w)) { log('CLICK:' + w); return true; }
            const p = document.querySelector('.btn-primary,.btn-success,button[type=submit],a.btn');
            if (p && visible(p)) { try { p.click(); log('CLICK:primary'); return true; } catch (e) {} }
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
          let idle = 0;

          function tick() {
            if (location.href !== lastUrl) {
              lastUrl = location.href;
              idle = 0;
              log('PAGE:' + location.hostname);
            }

            // captcha còn hiện -> báo một lần, chờ user
            const c = findCaptcha();
            if (c) {
              window.AndroidBridge.onCaptcha(c.selector);
              window.__nigeiRunning = false;
              return;
            }

            const keys = findKey();
            if (keys.length) {
              keys.forEach(k => window.AndroidBridge.onKey(k));
              window.__nigeiRunning = false;
              return;
            }

            removeAds(); skipTimers();
            const clicked = clickAnyActionButton();
            if (!clicked) {
              idle++;
              if (idle >= 8) {
                // cố cuộn xuống tìm nút hoặc link ẩn
                window.scrollBy(0, window.innerHeight * 0.7);
                idle = 0;
              }
            } else idle = 0;

            setTimeout(tick, CFG.tick);
          }

          if (document.readyState === 'complete') setTimeout(tick, 700);
          else window.addEventListener('load', () => setTimeout(tick, 700));
        })();
        """.trimIndent()
    }
}
