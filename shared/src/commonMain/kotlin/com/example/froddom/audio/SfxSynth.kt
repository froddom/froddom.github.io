package com.example.froddom.audio

import com.example.froddom.engine.SoundCue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Session 32: every sound in the game, synthesized from sines, reeds and filtered noise when it starts (no audio files at all).
 * Pure and seeded, so a cue always comes out the same: mono samples in -1..1 at [RATE], quiet at both ends (no clicks).
 */
object SfxSynth {
  const val RATE = 22_050
  /** The loudest sample of every cue; [SoundCue.volume] sets the mix. */
  const val PEAK = 0.9f

  fun render(cue: SoundCue): FloatArray = when (cue) {
    SoundCue.SWING -> Take(0.2f, 1).apply {
      noise(0f, 0.19f, 0.9f, 500f, 2600f, attack = 0.07f, fall = 14f)
      tone(0.02f, 0.14f, 240f, 130f, 0.12f, fall = 14f)
    }
    SoundCue.LOOSE -> Take(0.24f, 2).apply {
      string(0f, 0.2f, 196f, 0.7f, 18f) // the bowstring
      noise(0.015f, 0.2f, 0.45f, 3800f, 900f, attack = 0.02f, fall = 16f)
    }
    SoundCue.HIT -> Take(0.16f, 3).apply {
      // Session 39: a warm, damped thump (leather on wood), not a dropped pan: a low body that sags in pitch and dies fast, a short
      // burst of dark noise for the impact, and the faintest dry tick on top. No partial rings past ~0.1 s.
      tone(0f, 0.14f, 118f, 58f, 1f, attack = 0.002f, fall = 34f)
      tone(0f, 0.07f, 176f, 96f, 0.28f, attack = 0.001f, fall = 60f)
      noise(0f, 0.07f, 0.7f, 900f, 220f, attack = 0.001f, fall = 55f)
      noise(0f, 0.018f, 0.18f, 3200f, 1800f, attack = 0.0005f, fall = 160f)
      drive(1.4f)
    }
    SoundCue.SPELL -> Take(0.34f, 4).apply {
      tone(0f, 0.32f, 620f, 210f, 0.5f, fall = 10f, wobble = 24f, depth = 0.06f)
      tone(0f, 0.3f, 930f, 340f, 0.25f, fall = 13f)
      noise(0f, 0.22f, 0.35f, 3200f, 700f, attack = 0.01f, fall = 14f)
    }
    SoundCue.CRIT -> Take(0.46f, 5).apply {
      tone(0f, 0.42f, 150f, 38f, 1f, fall = 9f)
      noise(0f, 0.12f, 0.95f, 3600f, 260f, fall = 32f)
      for ((f, a) in listOf(1180f to 0.26f, 1873f to 0.18f, 2790f to 0.1f)) tone(0.004f, 0.4f, f, f * 0.995f, a, fall = 13f) // ringing steel
      drive(1.8f)
    }
    SoundCue.SPLINTER -> Take(0.55f, 6).apply {
      tone(0f, 0.12f, 210f, 80f, 0.6f, fall = 26f)
      noise(0f, 0.2f, 0.85f, 3000f, 500f, fall = 20f)
      // A clatter of staves: short knocks of hollow wood, thinning out.
      var t = 0.03f
      while (t < 0.42f) {
        val f = 320f + random.nextFloat() * 780f
        tone(t, 0.06f, f, f * 0.82f, 0.42f * (1f - t * 1.7f), fall = 60f)
        noise(t, 0.03f, 0.4f * (1f - t * 1.7f), 4200f, 1400f, fall = 90f)
        t += 0.028f + random.nextFloat() * 0.05f
      }
    }
    SoundCue.COIN -> Take(0.42f, 7).apply {
      bell(0f, 0.3f, 2093f, 0.6f, 15f)
      bell(0.065f, 0.34f, 2794f, 0.7f, 12f)
    }
    SoundCue.LOOT -> Take(1.15f, 8).apply {
      // A rising harp run and a glow after it.
      listOf(587.3f, 740f, 880f, 1174.7f, 1480f).forEachIndexed { i, f -> bell(i * 0.075f, 1.1f - i * 0.075f, f, 0.5f, 4.2f) }
      tone(0.3f, 0.8f, 2349.3f, 2349.3f, 0.07f, attack = 0.2f, fall = 3f, wobble = 7f, depth = 0.004f)
    }
    SoundCue.SHRINE -> Take(1.4f, 9).apply {
      for ((f, a) in listOf(146.8f to 0.5f, 220f to 0.4f, 293.7f to 0.35f, 440f to 0.18f)) tone(0f, 1.38f, f, f, a, attack = 0.28f, fall = 2.2f, wobble = 5.2f, depth = 0.006f)
      bell(0.05f, 1.2f, 880f, 0.22f, 3.4f)
    }
    SoundCue.PORTAL -> Take(1.1f, 10).apply {
      tone(0f, 1.05f, 180f, 520f, 0.4f, attack = 0.2f, fall = 2.4f, wobble = 9f, depth = 0.05f)
      tone(0f, 1.05f, 271f, 786f, 0.28f, attack = 0.25f, fall = 2.6f, wobble = 11f, depth = 0.05f)
      noise(0f, 1.05f, 0.3f, 600f, 4200f, attack = 0.4f, fall = 2.6f)
      for (i in 0 until 7) bell(0.12f + i * 0.1f, 0.4f, 1174.7f * (1f + 0.19f * ((i * 3) % 5)), 0.13f, 9f)
    }
    SoundCue.GULP -> Take(0.62f, 11).apply {
      for (i in 0 until 3) tone(i * 0.15f, 0.12f, 190f + i * 26f, 480f + i * 60f, 0.8f, attack = 0.025f, fall = 12f)
      for (i in 0 until 3) noise(i * 0.15f + 0.05f, 0.05f, 0.18f, 1500f, 500f, attack = 0.01f, fall = 40f)
      bell(0.42f, 0.2f, 1318.5f, 0.2f, 16f)
    }
    SoundCue.LEVEL_UP -> Take(1.35f, 12).apply {
      // D, F sharp, A, then the high D held by the whole band.
      brass(0f, 0.17f, 293.7f, 0.6f)
      brass(0.14f, 0.17f, 370f, 0.6f)
      brass(0.28f, 0.17f, 440f, 0.65f)
      for (f in listOf(293.7f, 440f, 587.3f)) brass(0.42f, 0.9f, f, 0.5f)
      bell(0.42f, 0.9f, 1174.7f, 0.3f, 4f)
    }
    SoundCue.WAYSTONE -> Take(1.5f, 14).apply {
      // Session 39: two plucked harp strings a fifth apart (E5, then B5), a breath of wind and a soft shimmer: no drone at all.
      noise(0f, 1.2f, 0.07f, 5200f, 2600f, attack = 0.18f, fall = 3.2f)
      string(0f, 1.3f, 659.3f, 0.55f, 3.6f)
      string(0.17f, 1.3f, 987.8f, 0.45f, 3.4f)
      tone(0.17f, 1.1f, 1975.5f, 1975.5f, 0.05f, attack = 0.12f, fall = 4.5f, wobble = 5f, depth = 0.003f)
    }
    SoundCue.BOSS_DOWN -> Take(2.3f, 13).apply {
      tone(0f, 0.7f, 98f, 34f, 0.9f, fall = 5f) // the great drum
      noise(0f, 0.3f, 0.5f, 1200f, 150f, fall = 12f)
      for ((i, n) in listOf(293.7f, 293.7f, 293.7f, 392f).withIndex()) brass(0.22f + i * 0.14f, 0.15f, n, 0.6f)
      for (f in listOf(220f, 370f, 440f)) brass(0.8f, 0.36f, f, 0.45f)
      for (f in listOf(146.8f, 293.7f, 370f, 587.3f)) brass(1.16f, 1.1f, f, 0.5f)
      tone(1.16f, 0.6f, 82f, 41f, 0.7f, fall = 6f)
      bell(1.16f, 1.1f, 1174.7f, 0.25f, 3f)
    }
  }.master()

  /** A strip of tape [seconds] long; every instrument adds itself to it. */
  private class Take(seconds: Float, seed: Int) {
    val random = Random(seed)
    private val out = FloatArray((seconds * RATE).toInt())

    private inline fun play(at: Float, dur: Float, attack: Float, fall: Float, sample: (t: Float, p: Float) -> Float) {
      val from = (at * RATE).toInt()
      val n = (dur * RATE).toInt()
      for (i in 0 until n) {
        if (from + i >= out.size) return
        val t = i.toFloat() / RATE
        // A fast rise, an exponential fall, and the last hundredth of a second eased out.
        val env = (if (attack > 0f && t < attack) t / attack else exp(-fall * (t - attack))) * ((dur - t) / 0.01f).coerceAtMost(1f)
        out[from + i] += sample(t, t / dur) * env
      }
    }

    /** A sine gliding from [f0] to [f1] Hz, optionally wobbling [wobble] times a second by [depth]. */
    fun tone(at: Float, dur: Float, f0: Float, f1: Float, amp: Float, attack: Float = 0.003f, fall: Float, wobble: Float = 0f, depth: Float = 0f) {
      var phase = 0f
      play(at, dur, attack, fall) { t, p ->
        val f = (f0 + (f1 - f0) * p) * (1f + depth * sin(TAU * wobble * t))
        phase = (phase + f / RATE) % 1f
        amp * sin(TAU * phase)
      }
    }

    /** Wind, grit and splinters: white noise through a low-pass sweeping from [c0] to [c1] Hz, its rumble taken out. */
    fun noise(at: Float, dur: Float, amp: Float, c0: Float, c1: Float, attack: Float = 0.002f, fall: Float) {
      var low = 0f
      var rumble = 0f
      play(at, dur, attack, fall) { _, p ->
        val k = 1f - exp(-TAU * (c0 + (c1 - c0) * p) / RATE)
        low += k * (random.nextFloat() * 2f - 1f - low)
        rumble += 0.02f * (low - rumble)
        amp * 2f * (low - rumble)
      }
    }

    /** Struck metal: a few partials that are not quite in tune, the high ones dying first. */
    fun bell(at: Float, dur: Float, f: Float, amp: Float, fall: Float) {
      tone(at, dur, f, f, amp * 0.7f, fall = fall)
      tone(at, dur, f * 2.01f, f * 2.01f, amp * 0.25f, fall = fall * 1.8f)
      if (f * 2.76f < RATE * 0.45f) tone(at, dur, f * 2.76f, f * 2.76f, amp * 0.18f, fall = fall * 2.6f)
    }

    /** A plucked gut string (Karplus-Strong). */
    fun string(at: Float, dur: Float, f: Float, amp: Float, fall: Float) {
      val loop = FloatArray((RATE / f).toInt()) { random.nextFloat() * 2f - 1f }
      var i = 0
      play(at, dur, 0.001f, fall) { _, _ ->
        val v = loop[i]
        val j = (i + 1) % loop.size
        loop[i] = (v + loop[j]) * 0.497f
        i = j
        amp * v
      }
    }

    /** A natural horn: stacked harmonics that brighten as the note swells, with a touch of vibrato. */
    fun brass(at: Float, dur: Float, f: Float, amp: Float) {
      var phase = 0f
      play(at, dur, 0.028f, 1.9f / dur) { t, _ ->
        phase = (phase + f * (1f + 0.004f * sin(TAU * 5.5f * t)) / RATE) % 1f
        val bright = (t / 0.06f).coerceAtMost(1f)
        var v = 0f
        for (h in 1..6) v += sin(TAU * phase * h) / h * (if (h == 1) 1f else bright)
        amp * 0.6f * v
      }
    }

    /** Pushes the take into soft clipping, for weight. */
    fun drive(gain: Float) { for (i in out.indices) out[i] = tanh(out[i] * gain) }

    fun master(): FloatArray {
      val top = out.maxOf { abs(it) }.coerceAtLeast(1e-6f)
      val tail = (0.008f * RATE).toInt()
      for (i in out.indices) out[i] = out[i] / top * PEAK * ((out.size - 1 - i).toFloat() / tail).coerceAtMost(1f)
      return out
    }
  }

  private const val TAU = 2f * PI.toFloat()
}
