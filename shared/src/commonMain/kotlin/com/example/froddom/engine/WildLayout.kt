package com.example.froddom.engine

import kotlin.random.Random

/**
 * Session 27: what differs from one visit to the wilds to the next, besides the [ZoneDressing]: the bends of the Briar
 * Hollow's paths ([trail], [fenTrail], [northRoad], already smoothed into curves), where the fen hedge is open ([fenGap]),
 * the Hollow's groves and glades ([forest]) and where every creature camp stands ([homes], one per [World.spawns]).
 * Landmarks never move: the town, doors, gates, waystones, lair portals, bosses, Wing Wardens and Gatekeeper Vesper.
 */
class WildLayout(
  val trail: List<Vec2>,
  val fenTrail: List<Vec2>,
  val northRoad: List<Vec2>,
  val fenGap: ClosedFloatingPointRange<Float>,
  val forest: List<Obstacle>,
  val homes: List<Vec2>,
)

/** The Briar Hollow's paths: fixed ends (and everything in sight of Oakhaven), rolled bends between them. */
class WildPaths(val trail: List<Vec2>, val fenTrail: List<Vec2>, val northRoad: List<Vec2>, val fenGap: ClosedFloatingPointRange<Float>) {
  companion object {
    /**
     * The corner of the Hollow that can be on screen while the hero stands in Oakhaven's square (x and y below these).
     * Nothing in it changes with the layout, so a layout re-rolled while the hero is in town is never seen to move.
     */
    const val HOME_X = 31f
    const val HOME_Y = 32f
    private const val GAP_HALF = 2.4f

    fun roll(rnd: Random): WildPaths {
      fun j(range: Float) = (rnd.nextFloat() * 2f - 1f) * range
      val fork = Vec2(43f + j(1.2f), 20f + j(3.6f))
      val trail = listOf(
        Vec2(14f, 20f), Vec2(22f, 20f), Vec2(29f, 20.5f), Vec2(32f, 19.8f),
        Vec2(37f + j(1f), 19.5f + j(4f)), fork, Vec2(50f + j(1f), 20f + j(4.5f)), Vec2(56f, 20f + j(2.2f)),
        Vec2(61f, 20f), Vec2(67f, 20f),
      )
      val gap = 39f + j(8f)
      val fen = listOf(
        fork, Vec2((fork.x + gap) / 2f + j(2f), 29f + j(1f)), Vec2(gap, 37f), Vec2(gap, 42f), Vec2(gap + j(0.6f), 46f),
        Vec2((gap + 51f) / 2f + j(2f), 53f + j(1.2f)), Vec2(50.5f + j(1f), 60f), Vec2(55f, 66f),
      )
      val north = listOf(
        Vec2(12.5f, 12.5f), Vec2(12.3f, 9.5f), Vec2(12f, 6.5f), Vec2(19f, 4.8f), Vec2(29f, 5.6f),
        Vec2(39f + j(1.5f), 5.6f + j(2f)), Vec2(49f + j(1.5f), 5.9f + j(2f)), Vec2(57f, 6.6f), Vec2(64f, 7.4f),
      )
      return WildPaths(smooth(trail), smooth(fen), smooth(north), (gap - GAP_HALF)..(gap + GAP_HALF))
    }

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
}
