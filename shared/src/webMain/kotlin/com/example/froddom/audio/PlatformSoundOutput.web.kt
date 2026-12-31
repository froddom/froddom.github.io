package com.example.froddom.audio

import com.example.froddom.engine.SoundCue

/**
 * Session 32: the browser's sound, through WebAudio. No AudioContext exists until the player's first real gesture (a click, tap
 * or key the browser counts as one), so there is never an autoplay warning; the cues are synthesized then and there (a few
 * hundredths of a second). Later gestures wake it again after a phone has put it to sleep. Without WebAudio it stays silent.
 * [wanted] is asked at each gesture, so a muted game never opens the audio device.
 */
actual class PlatformSoundOutput(private val wanted: () -> Boolean) : SoundOutput {
  private var loaded = false

  init {
    onUserGesture { if (wanted()) open() }
  }

  private fun open() {
    if (!openAudio() || loaded) return
    loaded = true
    for (cue in SoundCue.entries) {
      val samples = SfxSynth.render(cue)
      newBuffer(cue.ordinal, samples.size, SfxSynth.RATE)
      for (i in samples.indices) putSample(i, samples[i])
      sealBuffer(cue.ordinal)
    }
  }

  override fun play(cue: SoundCue, volume: Float, rate: Float) {
    if (loaded) startBuffer(cue.ordinal, volume, rate)
  }

  /**
   * Session 110: a pad's button. Browsers count one as a gesture, if not all of them say so in `userActivation`, so it isn't asked; one that refuses leaves the context asleep, and the next press,
   * click or key tries again.
   */
  override fun gesture() { if (wanted() && audioState() != "running") open() }

  override fun silence() = setMaster(0f)

  override fun wake() {
    open()
    setMaster(1f)
  }

  companion object {
    /** The AudioContext's state ("none" before the first gesture), for `window.froddom.state()`. */
    fun contextState(): String = audioState()
  }
}

// Everything lives on one object, window.froddomAudio: { ctx, master, buffers, fill }.

private fun onUserGesture(onGesture: () -> Unit): Unit = js(
  """{
    const heard = () => {
      const a = navigator.userActivation;
      if (a && !a.isActive) return;
      onGesture();
    };
    for (const type of ['mousedown', 'pointerup', 'touchend', 'click', 'keydown']) window.addEventListener(type, heard, { capture: true, passive: true });
  }""",
)

private fun openAudio(): Boolean = js(
  """(() => {
    try {
      const w = window;
      if (!w.froddomAudio) {
        const Ctx = w.AudioContext || w.webkitAudioContext;
        if (!Ctx) return false;
        const ctx = new Ctx();
        const master = ctx.createGain();
        master.connect(ctx.destination);
        w.froddomAudio = { ctx: ctx, master: master, buffers: [], fill: null };
      }
      const c = w.froddomAudio.ctx;
      if (c.state !== 'running' && c.state !== 'closed') { const p = c.resume(); if (p && p.catch) p.catch(() => {}); }
      return true;
    } catch (e) { return false; }
  })()""",
)

private fun newBuffer(index: Int, length: Int, rate: Int): Unit = js(
  "{ const a = window.froddomAudio; a.buffers[index] = a.ctx.createBuffer(1, length, rate); a.fill = new Float32Array(length); }",
)

private fun putSample(i: Int, value: Float): Unit = js("{ window.froddomAudio.fill[i] = value; }")

private fun sealBuffer(index: Int): Unit = js("{ const a = window.froddomAudio; a.buffers[index].getChannelData(0).set(a.fill); a.fill = null; }")

private fun startBuffer(index: Int, volume: Float, rate: Float): Unit = js(
  """{
    const a = window.froddomAudio;
    if (a && a.ctx.state === 'running') {
      const s = a.ctx.createBufferSource();
      s.buffer = a.buffers[index];
      s.playbackRate.value = rate;
      const g = a.ctx.createGain();
      g.gain.value = volume;
      s.connect(g);
      g.connect(a.master);
      s.onended = () => { s.disconnect(); g.disconnect(); };
      s.start();
    }
  }""",
)

private fun setMaster(value: Float): Unit = js(
  "{ const a = window.froddomAudio; if (a) { a.master.gain.cancelScheduledValues(0); a.master.gain.value = value; } }",
)

private fun audioState(): String = js("(window.froddomAudio ? window.froddomAudio.ctx.state : 'none')")
