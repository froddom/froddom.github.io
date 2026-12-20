package com.example.froddom.engine

import kotlin.math.abs
import kotlin.random.Random

/**
 * Session 39: High Inquisitor Vane's Void-Lantern Wave (Phase 2, his Court only). A line of violet lanterns spans the whole Court
 * from one wall, glows for [FUSE] s (harmless), then sweeps to the far wall at [SPEED] tiles/s. [GAPS] unlit stretches of
 * [GAP_WIDTH] tiles each are the safe pockets: stand in one as the line passes. It strikes a hero once. Pure maths for tests.
 */
object VoidWave {
  const val FUSE = 1.1f
  const val SPEED = 4.2f
  const val GAPS = 2
  const val GAP_WIDTH = 2.6f
  /** Half the lantern line's depth: what counts as "under" the front. */
  const val HALF_DEPTH = 0.45f
  /** Its hit, as a share of Vane's Judgement slam. */
  const val SHARE = 0.6f

  /**
   * One wave. It runs along x ([alongX]) or y from [from] to [to] (either way round), across the band [spanLo]..[spanHi] of the
   * other axis; [gaps] are the safe stretches' centres on that axis.
   */
  class Sweep(val alongX: Boolean, val from: Float, val to: Float, val spanLo: Float, val spanHi: Float, val gaps: List<Float>) {
    val length: Float get() = abs(to - from)
    val life: Float get() = FUSE + length / SPEED
  }

  /** Where the front stands [age] s after the wave was cast (at [Sweep.from] through the fuse). */
  fun front(s: Sweep, age: Float): Float {
    val run = ((age - FUSE) * SPEED).coerceIn(0f, s.length)
    return if (s.to >= s.from) s.from + run else s.from - run
  }

  /** Is [across] (the coordinate on the span axis) inside one of the wave's safe gaps (with a body of [radius] all inside it)? */
  fun inGap(s: Sweep, across: Float, radius: Float = 0f): Boolean = s.gaps.any { abs(across - it) <= GAP_WIDTH / 2f - radius * 0.5f }

  /**
   * Did the front pass over a body of [radius] at [p] between [age0] and [age1]? (Swept, so a fast frame can't tunnel through it.)
   * Never during the fuse, and never in a gap.
   */
  fun sweeps(s: Sweep, age0: Float, age1: Float, p: Vec2, radius: Float): Boolean {
    if (age1 < FUSE) return false
    val along = if (s.alongX) p.x else p.y
    val across = if (s.alongX) p.y else p.x
    if (across < s.spanLo - radius || across > s.spanHi + radius || inGap(s, across, radius)) return false
    val a = front(s, maxOf(age0, FUSE))
    val b = front(s, age1)
    val lo = minOf(a, b) - HALF_DEPTH - radius
    val hi = maxOf(a, b) + HALF_DEPTH + radius
    return along in lo..hi
  }

  /**
   * A wave across [box] (the Court's arena), travelling in one of the four directions, with [GAPS] gaps spread along the span
   * (never touching each other or the walls).
   */
  fun roll(box: Area, random: Random): Sweep {
    val dir = random.nextInt(4)
    val alongX = dir < 2
    val (lo, hi) = if (alongX) box.top to box.bottom else box.left to box.right
    val (a, b) = if (alongX) box.left + 0.6f to box.right - 0.6f else box.top + 0.6f to box.bottom - 0.6f
    val slice = (hi - lo) / GAPS
    val gaps = List(GAPS) { i -> lo + slice * i + GAP_WIDTH / 2f + 0.4f + random.nextFloat() * (slice - GAP_WIDTH - 0.8f).coerceAtLeast(0f) }
    return if (dir % 2 == 0) Sweep(alongX, a, b, lo, hi, gaps) else Sweep(alongX, b, a, lo, hi, gaps)
  }
}
