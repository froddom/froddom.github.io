package com.example.froddom.web

import com.example.froddom.ui.Pad
import com.example.froddom.ui.PadState

/**
 * Session 109: `navigator.getGamepads()`, read once each animation frame while a pad is connected (browsers name one only after its first press).
 * Session 112: asked for nothing else but once every two seconds without one, in case a browser never said `gamepadconnected`: each asking is a call to another process. Several pads count as one. Only a reading that
 * differs from the last is handed on, so a pad lying on the desk costs nothing.
 */
internal fun listenGamepads(onPad: (PadState) -> Unit) = pollGamepads(Pad.TRIGGER.toDouble()) { buttons, lx, ly, rx, ry ->
  onPad(Pad.state(buttons, lx.toFloat(), ly.toFloat(), rx.toFloat(), ry.toFloat()))
}

private fun pollGamepads(trigger: Double, onRead: (buttons: Int, lx: Double, ly: Double, rx: Double, ry: Double) -> Unit): Unit = js(
  """{
    if (!navigator.getGamepads) return;
    let running = false;
    let last = '0,0,0,0,0';
    const read = () => {
      let list = [];
      try { list = navigator.getGamepads() || []; } catch (e) { /* forbidden in this frame */ }
      let buttons = 0;
      let any = false;
      const axes = [0, 0, 0, 0];
      for (let i = 0; i < list.length; i++) {
        const p = list[i];
        if (!p || p.connected === false) continue;
        any = true;
        for (let b = 0; b < p.buttons.length && b < 18; b++) if (p.buttons[b].pressed || p.buttons[b].value > trigger) buttons |= 1 << b;
        for (let a = 0; a < 4; a++) {
          const v = Math.round((p.axes[a] || 0) * 100) / 100;
          if (Math.abs(v) > Math.abs(axes[a])) axes[a] = v;
        }
      }
      const now = buttons + ',' + axes.join(',');
      if (now !== last) { last = now; onRead(buttons, axes[0], axes[1], axes[2], axes[3]); }
      running = any;
      if (any) window.requestAnimationFrame(read);
    };
    const start = () => { if (!running) { running = true; window.requestAnimationFrame(read); } };
    window.addEventListener('gamepadconnected', start);
    window.addEventListener('gamepaddisconnected', start);
    window.setInterval(() => { if (!document.hidden) start(); }, 2000);
    start();
  }""",
)
