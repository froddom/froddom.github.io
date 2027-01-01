package com.example.froddom.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import kotlin.math.abs
import kotlinx.coroutines.delay

/*
 * Session 85: how often things are drawn, for the battery's sake: play at no more than 60 frames a second on any display, menus' and the title's
 * little animations at 15, and behind a menu or the pause overlay nothing of the world at all. Session 87: 30 in a haven nobody has touched for a while.
 */
object FramePacing {
  const val PLAY_FPS = 60
  /** Session 87: in a hub or sanctuary, once nothing has happened and nothing was touched for [IDLE_AFTER] seconds. */
  const val IDLE_FPS = 30
  const val IDLE_AFTER = 3f
  const val AMBIENT_FPS = 15
  /** While a menu or the pause overlay is up, saves, toasts and the HUD's figures are seen to this often (and right after every touch and key). */
  const val RESTING_MS = 100L
  /**
   * Session 114: the longest step of the world a frame may take, in seconds. However late a frame comes it is ONE step and no longer than this: the world slows down a little on a phone that can't keep up, and a
   * slow frame never brings the next one more work. (The engine has always held its own step to as much; now everything told of the step is.)
   */
  const val MAX_STEP = 0.05f
  internal const val PLAY_NANOS = 1_000_000_000L / PLAY_FPS
  internal const val IDLE_NANOS = 1_000_000_000L / IDLE_FPS
  private const val AMBIENT_NANOS = 1_000_000_000L / AMBIENT_FPS

  /** How far the world goes on in the one step of a frame [dt] seconds after the last; the first after a rest is an ordinary frame's ([rested]). */
  fun step(dt: Float, rested: Boolean = false): Float = if (dt.isNaN()) 0f else dt.coerceIn(0f, if (rested) PLAY_NANOS / 1e9f else MAX_STEP)

  /**
   * From the frame at [nanos], how long until the next ambient step. Every ambient clock steps on the same beat of the frame clock, so several
   * portraits on one screen share their redraws instead of taking turns. A frame stamped a little before its beat has had that beat already.
   */
  fun ambientWaitMs(nanos: Long): Long {
    val left = AMBIENT_NANOS - nanos % AMBIENT_NANOS
    return (if (left < AMBIENT_NANOS / 2) left + AMBIENT_NANOS else left) / 1_000_000L + 1
  }

  /** One of a display's modes, and the rates it can change to without a flicker (none known before Android 12). */
  data class Mode(val id: Int, val width: Int, val height: Int, val hz: Float, val seamless: List<Float> = emptyList())

  /** The 60 Hz mode to ask a faster display for, at the resolution it already has; null when there is none, or it can go no faster anyway. */
  fun sixtyHz(current: Mode, modes: List<Mode>): Mode? {
    val same = modes.filter { it.width == current.width && it.height == current.height }
    if (same.none { it.hz > PLAY_FPS + 1.5f }) return null
    return same.at(PLAY_FPS)
  }

  /** Session 87: the 30 Hz mode for an idle haven, on a display that is held to [sixtyHz] and gets from there to 30 and back unseen; else null. */
  fun thirtyHz(current: Mode, modes: List<Mode>): Mode? {
    val sixty = sixtyHz(current, modes) ?: return null
    if (sixty.seamless.none { abs(it - IDLE_FPS) <= 1f }) return null
    return modes.filter { it.width == current.width && it.height == current.height }.at(IDLE_FPS)
  }

  private fun List<Mode>.at(fps: Int): Mode? = filter { abs(it.hz - fps) <= 1.5f }.minByOrNull { abs(it.hz - fps) }
}

/**
 * Lets through at most 60 frames a second, evenly, whatever the display's own rate; on a 60 Hz display every single one. Session 87: 30 while [idle];
 * the first frame after that is played at once, whenever it comes.
 */
class FrameLimiter {
  var idle = false
    set(value) {
      if (field && !value) next = Long.MIN_VALUE
      field = value
    }
  private val interval: Long get() = if (idle) FramePacing.IDLE_NANOS else FramePacing.PLAY_NANOS
  private var next = Long.MIN_VALUE
  private var last = Long.MIN_VALUE
  private var quick = 0
  /** The display really does run faster than the limit: many refreshes on end came early, not just a jittery one. */
  val fastDisplay: Boolean get() = quick >= SURE

  /** Is the frame at [nanos] one to play and draw? */
  fun due(nanos: Long): Boolean {
    if (!fastDisplay) quick = if (last != Long.MIN_VALUE && nanos - last < FramePacing.PLAY_NANOS - SLACK) quick + 1 else 0
    last = nanos
    if (next == Long.MIN_VALUE || nanos - next > interval) {
      next = nanos + interval // the first frame, or after a gap
      return true
    }
    if (nanos < next - SLACK) return false
    // On the beat; a frame a hair early moves the beat with it, so a display a hair over 60 Hz never has a frame dropped.
    next = (if (next - nanos in 1..HAIR) nanos else next) + interval
    return true
  }

  /**
   * On a faster display: how long after the frame at [nanos] to look for the next, a moment before it is due, so the refreshes in between aren't
   * even asked for (a browser repaints whenever one is). 0 on a 60 Hz one, where every refresh is wanted. While [idle], on any display.
   */
  fun napMs(nanos: Long): Long = when {
    idle -> ((next - IDLE_LEAD - nanos) / 1_000_000L).coerceAtLeast(0L)
    fastDisplay -> ((next - SLACK - nanos) / 1_000_000L - 1).coerceAtLeast(0L)
    else -> 0L
  }

  private companion object {
    /** Frame times jitter, and some browsers round them. */
    const val SLACK = 2_500_000L
    const val HAIR = 500_000L
    const val SURE = 10
    /** An idle nap ends well before the frame it is for, so a timer that rings late doesn't miss it. */
    const val IDLE_LEAD = 6_000_000L
  }
}

/** Seconds since it first showed, stepped [FramePacing.AMBIENT_FPS] times a second: the clock of everything that only breathes or glimmers. */
@Composable
internal fun rememberAmbientClock(): State<Float> {
  val time = remember { mutableFloatStateOf(0f) }
  LaunchedEffect(Unit) {
    var last = -1L
    while (true) {
      val now = withFrameNanos { n ->
        if (last >= 0L) time.floatValue += ((n - last) / 1e9f).coerceIn(0f, 0.25f)
        n
      }
      last = now
      delay(FramePacing.ambientWaitMs(now))
    }
  }
  return time
}
