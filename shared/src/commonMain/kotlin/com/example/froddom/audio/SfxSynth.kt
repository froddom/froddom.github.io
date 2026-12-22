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
 *
 * Session 40: grounded foley instead of arcade tunes. Every cue is a short texture ([GRAIN_MAX] 80 ms at most per grain): soft
 * leather and wood thuds for blows, parchment rustles for loot, quiet stone and iron clicks for waystones and shrines. No rising
 * sweeps, chimes, harp runs or fanfares (but for Session 55's one [CHIMES] bell); the four big moments (a level, a fallen boss, a portal, a shrine) are two or three such
 * grains in a row. The whole take runs through a [LOW_PASS] filter, so nothing is bright or harsh.
 */
object SfxSynth {
  const val RATE = 22_050
  /** The loudest sample of every cue; [SoundCue.volume] sets the mix. */
  const val PEAK = 0.9f
  /** Session 40: the longest single grain (s): a cue is one grain, or a moment's handful of them. */
  const val GRAIN_MAX = 0.08f
  /** Session 40: the cut-off (Hz) of the low-pass every take is mastered through. */
  const val LOW_PASS = 3200f

  /** Session 40: the cues that mark a big moment, a few grains long; every other cue is a single grain. */
  val MOMENTS = setOf(SoundCue.LEVEL_UP, SoundCue.BOSS_DOWN, SoundCue.PORTAL, SoundCue.SHRINE)

  /** Session 55: the one cue that is meant to ring out over a fight: brighter and longer than all the foley. */
  val CHIMES = setOf(SoundCue.CHASE_DROP)
  const val CHIME_LOW_PASS = 9000f

  fun render(cue: SoundCue): FloatArray = when (cue) {
    // A blade or paw through the air: a breath of cloth, no whistle.
    SoundCue.SWING -> Take(0.07f, 1).apply {
      noise(0f, 0.06f, 0.8f, 650f, 1300f, attack = 0.018f, fall = 30f)
    }
    // A bolt or knife let go: a muted string thump and a little air.
    SoundCue.LOOSE -> Take(0.065f, 2).apply {
      tone(0f, 0.045f, 132f, 112f, 0.45f, attack = 0.002f, fall = 70f)
      noise(0f, 0.055f, 0.55f, 1700f, 800f, attack = 0.004f, fall = 45f)
    }
    // Leather on wood: a low body and a pad of dark noise, gone in 60 ms.
    SoundCue.HIT -> Take(0.065f, 3).apply {
      tone(0f, 0.06f, 104f, 72f, 1f, attack = 0.002f, fall = 58f)
      noise(0f, 0.04f, 0.6f, 700f, 260f, attack = 0.001f, fall = 75f)
      drive(1.2f)
    }
    // A cast: a soft rustle of robes and a hush of breath.
    SoundCue.SPELL -> Take(0.075f, 4).apply {
      noise(0f, 0.07f, 0.7f, 1100f, 600f, attack = 0.012f, fall = 32f)
      tone(0f, 0.06f, 160f, 146f, 0.18f, attack = 0.01f, fall = 40f)
    }
    // A crit: the same thud, heavier and deeper.
    SoundCue.CRIT -> Take(0.08f, 5).apply {
      tone(0f, 0.075f, 92f, 54f, 1f, attack = 0.002f, fall = 42f)
      noise(0f, 0.05f, 0.8f, 1000f, 220f, attack = 0.001f, fall = 52f)
      drive(1.3f)
    }
    // A crate giving way: one dry crack and a few stave knocks.
    SoundCue.SPLINTER -> Take(0.075f, 6).apply {
      tone(0f, 0.05f, 140f, 92f, 0.6f, fall = 60f)
      noise(0f, 0.03f, 0.85f, 2400f, 800f, attack = 0.001f, fall = 90f)
      for ((t, f) in listOf(0.008f to 420f, 0.026f to 610f, 0.046f to 360f)) knock(t, 0.025f, f, 0.3f)
    }
    // Coins into a purse: two dull ticks, muffled by the leather.
    SoundCue.COIN -> Take(0.06f, 7).apply {
      knock(0f, 0.022f, 1450f, 0.4f)
      knock(0.028f, 0.025f, 1250f, 0.3f)
      noise(0f, 0.05f, 0.18f, 1600f, 900f, fall = 60f)
    }
    // A fine piece into the pack: a crisp parchment rustle.
    SoundCue.LOOT -> Take(0.08f, 8).apply {
      rustle(0f, 0.07f, 0.9f)
      noise(0f, 0.06f, 0.35f, 900f, 600f, attack = 0.01f, fall = 35f)
    }
    // A shrine: stone settling, then the hush of its blessing.
    SoundCue.SHRINE -> Take(0.17f, 9).apply {
      noise(0f, 0.075f, 0.8f, 520f, 300f, attack = 0.012f, fall = 24f)
      knock(0.008f, 0.04f, 420f, 0.35f)
      noise(0.09f, 0.075f, 0.35f, 900f, 600f, attack = 0.02f, fall = 30f)
    }
    // A portal: a muffled whump of air and a soft draught after it.
    SoundCue.PORTAL -> Take(0.17f, 10).apply {
      tone(0f, 0.08f, 72f, 58f, 0.8f, attack = 0.008f, fall = 30f)
      noise(0f, 0.08f, 0.6f, 420f, 900f, attack = 0.02f, fall = 26f)
      noise(0.085f, 0.075f, 0.3f, 800f, 500f, attack = 0.015f, fall = 34f)
    }
    // A swallow from the flask: one soft, wet glug.
    SoundCue.GULP -> Take(0.07f, 11).apply {
      tone(0f, 0.055f, 150f, 182f, 0.7f, attack = 0.008f, fall = 48f)
      noise(0.01f, 0.035f, 0.2f, 600f, 420f, attack = 0.005f, fall = 70f)
    }
    // A level: a deep soft drum, then a stone set firmly in place.
    SoundCue.LEVEL_UP -> Take(0.24f, 12).apply {
      tone(0f, 0.08f, 84f, 70f, 0.9f, attack = 0.004f, fall = 30f)
      noise(0f, 0.06f, 0.45f, 600f, 260f, attack = 0.002f, fall = 45f)
      knock(0.12f, 0.05f, 520f, 0.4f)
      rustle(0.125f, 0.06f, 0.35f)
    }
    // A waystone: two quiet clicks of stone on iron and a little grit.
    SoundCue.WAYSTONE -> Take(0.08f, 14).apply {
      knock(0f, 0.03f, 880f, 0.5f)
      knock(0.035f, 0.035f, 620f, 0.38f)
      noise(0f, 0.05f, 0.25f, 1400f, 500f, fall = 50f)
    }
    // Session 43: a ratchet catching: two dry clicks of iron, close together, and a pinch of grit.
    SoundCue.TRAP_CLICK -> Take(0.05f, 15).apply {
      tone(0f, 0.03f, 150f, 120f, 0.35f, attack = 0.001f, fall = 110f)
      knock(0f, 0.016f, 820f, 0.4f)
      knock(0.019f, 0.018f, 700f, 0.34f)
      noise(0f, 0.03f, 0.12f, 1100f, 600f, fall = 90f)
    }
    // Session 43: spikes slamming up: a heavy iron knock over a low body, then a short rattle of steel settling.
    SoundCue.TRAP_CLANK -> Take(0.075f, 16).apply {
      tone(0f, 0.05f, 118f, 84f, 0.7f, attack = 0.001f, fall = 70f)
      knock(0f, 0.045f, 780f, 0.55f)
      knock(0.012f, 0.04f, 1240f, 0.3f)
      noise(0f, 0.04f, 0.45f, 2200f, 700f, attack = 0.001f, fall = 80f)
    }
    // A boss falls: a heavy body, a second thud, and rubble settling.
    SoundCue.BOSS_DOWN -> Take(0.36f, 13).apply {
      tone(0f, 0.08f, 62f, 42f, 1f, attack = 0.003f, fall = 26f)
      noise(0f, 0.08f, 0.9f, 900f, 200f, attack = 0.001f, fall = 32f)
      tone(0.13f, 0.075f, 56f, 40f, 0.6f, attack = 0.003f, fall = 32f)
      noise(0.13f, 0.06f, 0.5f, 700f, 200f, fall = 45f)
      var t = 0.2f
      while (t < 0.3f) {
        knock(t, 0.03f, 300f + random.nextFloat() * 220f, 0.22f)
        t += 0.022f + random.nextFloat() * 0.02f
      }
    }
    // Session 55: "Ding!": a struck bell, its fifth a breath later, and a long shimmering tail.
    SoundCue.CHASE_DROP -> Take(1.3f, 17).apply {
      noise(0f, 0.02f, 0.25f, 5200f, 2600f, attack = 0.0005f, fall = 160f)
      bell(0f, 1.25f, 1174.7f, 0.9f, 3.4f)
      bell(0.09f, 1.15f, 1760f, 0.7f, 3.8f)
      tone(0f, 0.9f, 587.3f, 587.3f, 0.28f, attack = 0.004f, fall = 4.5f)
    }
  }.master(if (cue in CHIMES) CHIME_LOW_PASS else LOW_PASS)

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

    /** Session 40: a short knock of wood, stone or iron: a damped partial and a dull overtone, gone in [dur] (at most a grain). */
    fun knock(at: Float, dur: Float, f: Float, amp: Float) {
      tone(at, dur, f, f * 0.97f, amp, attack = 0.0008f, fall = 140f)
      tone(at, dur * 0.7f, f * 1.58f, f * 1.55f, amp * 0.3f, attack = 0.0008f, fall = 210f)
    }

    /** Session 55: a small bell: its strike note, a slightly sharp twin that beats against it, and the uneven overtones of cast metal, which die first. */
    fun bell(at: Float, dur: Float, f: Float, amp: Float, fall: Float) {
      tone(at, dur, f, f, amp, attack = 0.0015f, fall = fall)
      tone(at, dur, f * 1.004f, f * 1.004f, amp * 0.4f, attack = 0.0015f, fall = fall)
      tone(at, dur * 0.7f, f * 2.0f, f * 2.0f, amp * 0.4f, attack = 0.001f, fall = fall * 1.8f)
      tone(at, dur * 0.4f, f * 2.76f, f * 2.76f, amp * 0.28f, attack = 0.001f, fall = fall * 3.2f)
      tone(at, dur * 0.2f, f * 4.07f, f * 4.07f, amp * 0.12f, attack = 0.001f, fall = fall * 7f)
    }

    /** Session 40: parchment: sparse dry crackles of mid-band noise, thickest at the start. */
    fun rustle(at: Float, dur: Float, amp: Float) {
      var t = at
      while (t < at + dur - 0.006f) {
        noise(t, 0.006f + random.nextFloat() * 0.008f, amp * (0.5f + random.nextFloat() * 0.5f), 2200f, 1300f, attack = 0.0005f, fall = 220f)
        t += 0.004f + random.nextFloat() * 0.012f * (1f + 2f * (t - at) / dur)
      }
    }

    /** Pushes the take into soft clipping, for weight. */
    fun drive(gain: Float) { for (i in out.indices) out[i] = tanh(out[i] * gain) }

    fun master(lowPass: Float = LOW_PASS): FloatArray {
      // Session 40: two one-pole low-passes at LOW_PASS take every edge off.
      val k = 1f - exp(-TAU * lowPass / RATE)
      var a = 0f
      var b = 0f
      for (i in out.indices) { a += k * (out[i] - a); b += k * (a - b); out[i] = b }
      val top = out.maxOf { abs(it) }.coerceAtLeast(1e-6f)
      val tail = (0.008f * RATE).toInt()
      for (i in out.indices) out[i] = out[i] / top * PEAK * ((out.size - 1 - i).toFloat() / tail).coerceAtMost(1f)
      return out
    }
  }

  private const val TAU = 2f * PI.toFloat()
}
