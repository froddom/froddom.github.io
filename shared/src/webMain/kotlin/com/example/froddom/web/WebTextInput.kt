package com.example.froddom.web

import com.example.froddom.ui.NativeTextInput

/**
 * Session 45: the hero-name field as a real DOM `<input>` (`#froddom-name`) laid exactly over the Compose field. Compose draws into a
 * `<canvas>`, and a phone browser (Android Chrome, mobile Safari) only raises its on-screen keyboard for a native text field the player
 * tapped. The tap lands on this input itself, so the browser focuses it and opens the keyboard on its own, with no focus() call needing a
 * user gesture. Every edit goes straight to the hero-name state; Enter / Done is the panel's Enter Froddom. Desktop browsers get the
 * same field (click, type, Enter). The font is at least 16 CSS px so iOS never zooms the page on focus.
 *
 * `js("...")` bodies only, so it compiles for both the Wasm and the plain Kotlin/JS build (Session 28).
 */
internal class WebNameInput : NativeTextInput {
  override fun open(placeholder: String, maxLength: Int, onChange: (String) -> Unit, onDone: () -> Unit) =
    nameInputOpen(placeholder, maxLength, onChange, onDone)

  override fun place(x: Float, y: Float, width: Float, height: Float) = nameInputPlace(x.toDouble(), y.toDouble(), width.toDouble(), height.toDouble())

  override fun setText(text: String) = nameInputSetText(text)

  override fun setPlaceholder(text: String) = nameInputSetPlaceholder(text)

  override fun close() = nameInputClose()
}

private fun nameInputOpen(placeholder: String, maxLength: Int, onChange: (String) -> Unit, onDone: () -> Unit): Unit = js(
  """{
    let el = document.getElementById('froddom-name');
    if (!el) {
      el = document.createElement('input');
      el.id = 'froddom-name';
      el.type = 'text';
      el.autocomplete = 'off';
      el.spellcheck = false;
      el.setAttribute('autocapitalize', 'words');
      el.setAttribute('autocorrect', 'off');
      el.setAttribute('enterkeyhint', 'done');
      el.setAttribute('aria-label', 'Hero name');
      el.style.cssText = 'position:fixed;z-index:5;box-sizing:border-box;margin:0;padding:0 12px;border:2px solid #5A3A1E;' +
        'border-radius:6px;background:#F3E3BC;color:#1A1208;caret-color:#1A1208;outline:none;display:none;' +
        'font-family:Roboto,system-ui,-apple-system,"Segoe UI",sans-serif;-webkit-appearance:none;appearance:none;touch-action:manipulation;';
      el.addEventListener('focus', () => { el.style.borderColor = '#F08A24'; });
      el.addEventListener('blur', () => { el.style.borderColor = '#5A3A1E'; });
      document.body.appendChild(el);
    }
    el.maxLength = maxLength;
    el.placeholder = placeholder;
    el.oninput = () => onChange(el.value);
    el.onkeydown = (e) => {
      e.stopPropagation();
      if (e.key === 'Enter') { e.preventDefault(); el.blur(); onDone(); }
    };
    el.style.display = 'block';
  }""",
)

private fun nameInputPlace(x: Double, y: Double, w: Double, h: Double): Unit = js(
  """{
    const el = document.getElementById('froddom-name');
    if (!el) return;
    // Compose's canvas sits in a shadow root under #froddom; map its pixels to CSS px through its on-screen rect.
    let c = document.querySelector('#froddom canvas');
    if (!c) {
      const all = document.querySelectorAll('#froddom, #froddom *');
      for (let i = 0; i < all.length && !c; i++) if (all[i].shadowRoot) c = all[i].shadowRoot.querySelector('canvas');
    }
    let r, s;
    if (c && c.width > 0) { r = c.getBoundingClientRect(); s = r.width / c.width; }
    else {
      const host = document.getElementById('froddom');
      if (!host) return;
      r = host.getBoundingClientRect(); s = 1 / (window.devicePixelRatio || 1);
    }
    const top = y * s;
    const height = Math.max(32, h * s);
    el.style.left = (r.left + x * s) + 'px';
    el.style.top = (r.top + top) + 'px';
    el.style.width = Math.max(60, w * s) + 'px';
    el.style.height = height + 'px';
    el.style.fontSize = Math.max(16, Math.round(height * 0.42)) + 'px';
  }""",
)

private fun nameInputSetText(text: String): Unit = js(
  """{
    const el = document.getElementById('froddom-name');
    if (el && el.value !== text) el.value = text;
  }""",
)

private fun nameInputSetPlaceholder(text: String): Unit = js(
  """{
    const el = document.getElementById('froddom-name');
    if (el) el.placeholder = text;
  }""",
)

private fun nameInputClose(): Unit = js(
  """{
    const el = document.getElementById('froddom-name');
    if (!el) return;
    el.blur();
    el.style.display = 'none';
    el.oninput = null;
    el.onkeydown = null;
  }""",
)
