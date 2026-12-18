package com.example.froddom.engine

/**
 * Session 27: what differs from one visit to the wilds to the next, besides the [ZoneDressing]: the Hollow's groves
 * ([forest]) and where every creature camp stands ([homes], one per [World.spawns]). Session 29: paths, glades and landmarks are
 * no longer part of it: they belong to the hero's own [RegionMap]s, so the automap stays true from trip to trip.
 */
class WildLayout(val forest: List<Obstacle>, val homes: List<Vec2>)

/** Helpers for the Briar Hollow's paths. */
object WildPaths {
  /**
   * The corner of the Hollow that can be on screen while the hero stands in Oakhaven's square (x and y below these).
   * Nothing in it changes with the layout, so a layout re-rolled while the hero is in town is never seen to move.
   */
  const val HOME_X = 31f
  const val HOME_Y = 32f

  /** A Catmull-Rom curve through [points], sampled [steps] times per stretch (so corners become bends). */
  fun smooth(points: List<Vec2>, steps: Int = 5): List<Vec2> = buildList {
    add(points.first())
    for (i in 0 until points.size - 1) {
      val p0 = points[maxOf(0, i - 1)]
      val p1 = points[i]
      val p2 = points[i + 1]
      val p3 = points[minOf(points.lastIndex, i + 2)]
      for (k in 1..steps) {
        val t = k.toFloat() / steps
        fun axis(a: Float, b: Float, c: Float, d: Float) =
          0.5f * (2f * b + (c - a) * t + (2f * a - 5f * b + 4f * c - d) * t * t + (3f * b - a - 3f * c + d) * t * t * t)
        add(if (k == steps) p2 else Vec2(axis(p0.x, p1.x, p2.x, p3.x), axis(p0.y, p1.y, p2.y, p3.y)))
      }
    }
  }
}
