package com.example.froddom.engine

/**
 * Session 61 (out of Session 60's [SunstoneApproach]): how a region of the Sunstone Spire looks, tile by tile, from its rooms alone: floor, a wall of [WALL_ROWS]
 * courses north of every room but the [spans], [CLIFF_ROWS] of cliff under every floor's south edge, and open sky everywhere else. Drawing only.
 */
class SpireGround(private val w: Int, private val h: Int, private val rooms: List<IntArray>, private val spans: List<Int>) {
  enum class Kind { FLOOR, WALL, CLIFF, SKY }

  private fun roomAt(x: Int, y: Int) = rooms.indexOfFirst { (l, t, r, b) -> x in l until r && y in t until b }
  private val ground = IntArray(w * h) { i ->
    val x = i % w
    val y = i / w
    if (roomAt(x, y) >= 0) return@IntArray 0
    for (k in 1..WALL_ROWS) roomAt(x, y + k).let { if (it >= 0) return@IntArray if (it in spans) OPEN else k }
    for (k in 1..CLIFF_ROWS) if (roomAt(x, y - k) >= 0) return@IntArray 10 + k
    OPEN
  }
  private fun code(lx: Int, ly: Int): Int = if (lx !in 0 until w || ly !in 0 until h) OPEN else ground[ly * w + lx]
  fun at(lx: Int, ly: Int): Kind = code(lx, ly).let { if (it == 0) Kind.FLOOR else if (it <= WALL_ROWS) Kind.WALL else if (it <= 10 + CLIFF_ROWS) Kind.CLIFF else Kind.SKY }
  /** 1 at the foot of a north wall, up to [WALL_ROWS] under its battlements; 0 elsewhere. */
  fun wallRow(lx: Int, ly: Int): Int = code(lx, ly).let { if (it in 1..WALL_ROWS) it else 0 }
  /** 1 just under a floor's south edge, down to [CLIFF_ROWS] where the haze takes it; 0 elsewhere. */
  fun cliffRow(lx: Int, ly: Int): Int = code(lx, ly).let { if (it in 11..10 + CLIFF_ROWS) it - 10 else 0 }
  /** Is this floor a span over the drop, and no room's? */
  fun onSpan(lx: Int, ly: Int): Boolean = roomAt(lx, ly) in spans

  companion object {
    const val WALL_ROWS = 3
    const val CLIFF_ROWS = 4
    private const val OPEN = 99
  }
}
