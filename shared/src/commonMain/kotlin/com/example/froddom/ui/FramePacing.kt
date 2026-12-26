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
 * little animations at 15, and behind a menu or the pause overlay nothing of the world at all.
 */
object FramePacing {
  const val PLAY_FPS = 60
  const val AMBIENT_FPS = 15
  /** While a menu or the pause overlay is up, saves, toasts and the HUD's figures are seen to this often (and right after every touch and key). */
  const val RESTING_MS = 100L
  internal const val PLAY_NANOS = 1_000_000_000L / PLAY_FPS
  private const val AMBIENT_NANOS = 1_000_000_000L / AMBIENT_FPS

  /**
   * From the frame at [nanos], how long until the next ambient step. Every ambient clock steps on the same beat of the frame clock, so several
   * portraits on one screen share their redraws instead of taking turns. A frame stamped a little before its beat has had that beat already.
   */
  fun ambientWaitMs(nanos: Long): Long {
    val left = AMBIENT_NANOS - nanos % AMBIENT_NANOS
    return (if (left < AMBIENT_NANOS / 2) left + AMBIENT_NANOS else left) / 1_000_000L + 1
  }

  /** One of a display's modes. */
  data class Mode(val id: Int, val width: Int, val height: Int, val hz: Float)

  /** The 60 Hz mode to ask a faster display for, at the resolution it already has; null when there is none, or it can go no faster anyway. */
  fun sixtyHz(current: Mode, modes: List<Mode>): Mode? {
    val same = modes.filter { it.width == current.width && it.height == current.height }
    if (same.none { it.hz > PLAY_FPS + 1.5f }) return null
    return same.filter { abs(it.hz - PLAY_FPS) <= 1.5f }.minByOrNull { abs(it.hz - PLAY_FPS) }
  }
}

/** Lets through at most 60 frames a second, evenly, whatever the display's own rate; on a 60 Hz display every single one. */
class FrameLimiter(private val interval: Long = FramePacing.PLAY_NANOS) {
  private var next = Long.MIN_VALUE
  private var last = Long.MIN_VALUE
  private var quick = 0
  /** The display really does run faster than the limit: many refreshes on end came early, not just a jittery one. */
  val fastDisplay: Boolean get() = quick >= SURE

  /** Is the frame at [nanos] one to play and draw? */
  fun due(nanos: Long): Boolean {
    if (!fastDisplay) quick = if (last != Long.MIN_VALUE && nanos - last < interval - SLACK) quick + 1 else 0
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
   * even asked for (a browser repaints whenever one is). 0 on a 60 Hz one, where every refresh is wanted.
   */
  fun napMs(nanos: Long): Long = if (fastDisplay) ((next - SLACK - nanos) / 1_000_000L - 1).coerceAtLeast(0L) else 0L

  private companion object {
    /** Frame times jitter, and some browsers round them. */
    const val SLACK = 2_500_000L
    const val HAIR = 500_000L
    const val SURE = 10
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
