package com.nigei.bypasskey

object Automation {
    fun buildJs(profile: SiteProfile, cfg: AutomationConfig): String {
        val stepsJson = profile.steps.joinToString(",") { s ->
            """{"action":"${s.action}","selector":"${s.selector}","text":"${s.text}","timeout":${s.timeoutMs}}"""
        }
        val captchaJson = profile.captchaSelectors.joinToString(",") { "\"$it\"" }
        val keyJson = profile.keySelectors.joinToString(",") { "\"$it\"" }
        return """
        (function() {
          if (window.__nigeiRunning) return;
          window.__nigeiRunning = true;
          const CFG = { tick: ${cfg.tickMs}, captcha: [$captchaJson], keys: [$keyJson], steps: [$stepsJson] };
          const log = (s) => window.AndroidBridge && window.AndroidBridge.onStep(s);
          const visible = (el) => el && el.offsetParent !== null;
          const norm = (s) => (s || '').toString().toLowerCase().trim();

          function findCaptcha() {
            for (const s of CFG.captcha) {
              try {
                const els = document.querySelectorAll(s);
                for (const el of els) {
                  if (visible(el)) return { selector: s, el };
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
            const cand = document.querySelectorAll('button,a,.btn,[onclick],div[role=button],input[type=submit]');
            for (const b of cand) {
              if (!visible(b)) continue;
              const s = norm(b.innerText || b.value || '');
              if (s === t || (s.length < 30 && s.includes(t))) {
                try { b.click(); return true; } catch (e) {}
              }
            }
            return false;
          }

          function skipTimers() {
            document.querySelectorAll('[id*=timer],[class*=timer],[id*=count],[class*=countdown],[class*=count-down]').forEach(el => {
              const v = (el.innerText || '').trim();
              if (/^\d+$/.test(v) && parseInt(v) > 0) el.innerText = '0';
            });
          }

          function removeAds() {
            document.querySelectorAll('iframe[src*="doubleclick"],iframe[src*="googlesyndication"],.ads,[id*=ads],[class*=ads]').forEach(e => {
              try { e.remove(); } catch (err) {}
            });
          }

          let stepIdx = 0;
          let idleTicks = 0;
          let lastUrl = location.href;

          function tick() {
            if (location.href !== lastUrl) {
              lastUrl = location.href;
              stepIdx = 0;
              idleTicks = 0;
            }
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
            if (stepIdx < CFG.steps.length) {
              const st = CFG.steps[stepIdx];
              if (st.action === 'removeAds') { removeAds(); skipTimers(); stepIdx++; }
              else if (st.action === 'timer') { skipTimers(); stepIdx++; }
              else if (st.action === 'click') {
                if (clickByText(st.text)) { log('CLICK:' + st.text); stepIdx++; }
                else { idleTicks++; if (idleTicks > 3) { stepIdx++; idleTicks = 0; } }
              }
            } else {
              stepIdx = 0; skipTimers(); removeAds();
            }
            setTimeout(tick, CFG.tick);
          }
          tick();
        })();
        """.trimIndent()
    }
}
