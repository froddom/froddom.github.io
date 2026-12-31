package com.example.froddom.audio

import com.example.froddom.domain.GameSettings
import com.example.froddom.engine.Haptic
import com.example.froddom.engine.SoundCue
import kotlin.random.Random
import kotlin.time.TimeSource

/** Session 32: where sounds and haptic taps go on this platform. Nothing in it may throw: a phone without sound still plays. */
interface SoundOutput {
  /** Starts [cue] at [volume] (0..1), [rate] times its natural pitch. Silently does nothing if it can't (yet). */
  fun play(cue: SoundCue, volume: Float, rate: Float)
  fun buzz(haptic: Haptic) {}
  /** Cuts off whatever is sounding. */
  fun silence() {}
  /** The player switched sound on (during a tap or key press, so a browser lets audio start). */
  fun wake() {}
  /** Session 110: a gamepad button went down, which no browser event tells of: sound may start now, if it hasn't. */
  fun gesture() {}
  fun release() {}
}

/** No sound at all: unit tests, previews. */
object SilentOutput : SoundOutput {
  override fun play(cue: SoundCue, volume: Float, rate: Float) = Unit
}

/**
 * Session 32: the platform's real output, playing what [SfxSynth] renders: SoundPool and the Vibrator on Android (its constructor
 * takes a Context), WebAudio in both browser builds.
 */
expect class PlatformSoundOutput : SoundOutput

/**
 * Session 32: the game's sound effects. Takes the engine's [SoundCue]s, keeps each from stuttering ([SoundCue.gap]), varies the
 * pitch of the busy ones a little and passes them on to [out]. While not [enabled] nothing at all reaches [out].
 */
class SoundEngine(private val out: SoundOutput = SilentOutput, private val now: () -> Float = clock()) {
  var enabled: Boolean = true
    set(on) {
      if (field == on) return
      field = on
      if (on) out.wake() else out.silence()
    }

  /** Session 33: the player's volume, 0..1. Both platforms' playback (SoundPool's volume, WebAudio's gain) is scaled by [gain]. */
  var volume: Float = GameSettings.DEFAULT_VOLUME
    set(v) { field = GameSettings.clampVolume(v) }
  /** What every cue's own volume is multiplied by (with [MIX]): 0 while muted. */
  val gain: Float get() = if (enabled) volume else 0f

  /** Takes on the player's [s]ettings. */
  fun apply(s: GameSettings) {
    volume = s.soundVolume
    enabled = s.sound
  }

  private val last = FloatArray(SoundCue.entries.size) { -100f }
  private val random = Random(32)
  /** How many sounds have actually been started (for tests and the web's read-only state hook). */
  var started = 0
    private set
  var lastCue: SoundCue? = null
    private set

  /** Plays [cue]; false if muted or if the same cue only just sounded. */
  fun play(cue: SoundCue): Boolean {
    if (!enabled) return false
    val t = now()
    if (t - last[cue.ordinal] < cue.gap) return false
    last[cue.ordinal] = t
    val rate = if (cue in VARIED) 0.94f + random.nextFloat() * 0.12f else 1f
    // At volume zero only the haptics are left.
    if (gain > 0f) out.play(cue, cue.volume * gain * MIX, rate)
    cue.haptic?.let(out::buzz)
    started++
    lastCue = cue
    return true
  }

  /** Session 110: see [SoundOutput.gesture]. Muted, it opens nothing. */
  fun gesture() { if (enabled) out.gesture() }

  fun release() = out.release()

  companion object {
    /** Session 40: the whole mix's base gain, under every cue's own [SoundCue.volume] and the player's [volume]. */
    const val MIX = 0.7f

    /** Heard over and over: never twice at quite the same pitch. */
    private val VARIED = setOf(SoundCue.SWING, SoundCue.LOOSE, SoundCue.HIT, SoundCue.SPELL, SoundCue.CRIT, SoundCue.SPLINTER, SoundCue.COIN)

    private fun clock(): () -> Float {
      val start = TimeSource.Monotonic.markNow()
      return { start.elapsedNow().inWholeMilliseconds / 1000f }
    }
  }
}
