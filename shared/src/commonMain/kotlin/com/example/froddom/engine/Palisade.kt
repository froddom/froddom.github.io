package com.example.froddom.engine

import kotlin.math.ceil

/**
 * Session 31: what Oakhaven's palisade is built from. [height] is how tall a piece is drawn above its feet, [left] and [right] how
 * far it reaches to each side of them and [below] how far its footing hangs under them, all in tiles (measured on the sprites).
 */
enum class PalisadePart(val height: Float, val left: Float, val right: Float, val below: Float) {
  /** A stretch of the north or south wall, seen from the front. */
  ROW(1.55f, 1.08f, 1.08f, 0.05f),
  /** A stretch of the west or east wall, seen end on. */
  COLUMN(2.45f, 0.3f, 0.3f, 0.06f),
  TOWER(3.4f, 1.18f, 1.18f, 0.12f),
  /** The North Gate, seen from the front. Its feet are the middle of the arch's threshold. */
  GATE_N(3.87f, 2.2f, 2.2f, 0.05f),
  /** The main gate, edge-on in the east wall. Its feet are the front of its southern pier; a stub of the wall hangs below them. */
  GATE_E(4.85f, 0.86f, 1.05f, 0.8f),
}

/** One piece of the palisade at [feet]. */
class PalisadePiece(val part: PalisadePart, val feet: Vec2) {
  /** The row it is painted with, among the other bodies. */
  val sort: Float get() = feet.y
  /** Everything it covers on screen. */
  val drawn = Area(feet.x - part.left, feet.y - part.height, feet.x + part.right, feet.y + part.below)
}

/**
 * Session 31: Oakhaven Watch's timber palisade round [hub]: walls of sharpened oak on a stone footing, a watchtower on each corner
 * and a gatehouse in the wall at each way out: the North Gate over the Watch road, and the main gate, seen edge-on, whose roof
 * spans the street to the Hollow between the wall's two ends.
 */
class Palisade(hub: Wall, northGateX: Float, eastGateTop: Float) {
  val northGate = PalisadePiece(PalisadePart.GATE_N, Vec2(northGateX, hub.top + HALF))
  val eastGate = PalisadePiece(PalisadePart.GATE_E, Vec2(hub.right, EAST_GATE_Y))
  val gates = listOf(northGate, eastGate)
  val towers = listOf(hub.left to hub.top, hub.right to hub.top, hub.left to hub.bottom, hub.right to hub.bottom)
    .map { (x, y) -> PalisadePiece(PalisadePart.TOWER, Vec2(x, y + 0.4f)) }

  val pieces: List<PalisadePiece> = buildList {
    /** Sections side by side from [x0] to [x1], their stakes evenly set. */
    fun row(y: Float, x0: Float, x1: Float) {
      val n = ceil((x1 - x0) / ROW_PITCH).toInt()
      for (i in 0 until n) add(PalisadePiece(PalisadePart.ROW, Vec2(x0 + (x1 - x0) * (i + 0.5f) / n, y + HALF)))
    }
    /** Sections one before the other, the first with its feet at [y0] and the last at [y1]. */
    fun column(x: Float, y0: Float, y1: Float) {
      val n = ceil((y1 - y0) / COLUMN_PITCH).toInt()
      for (i in 0..n) (y0 + (y1 - y0) * i / n).let { y -> add(PalisadePiece(PalisadePart.COLUMN, Vec2(x, y))) }
    }
    row(hub.top, hub.left, northGate.feet.x - 2f)
    row(hub.top, northGate.feet.x + 2f, hub.right)
    row(hub.bottom, hub.left, hub.right)
    column(hub.left, hub.top + 1.85f, hub.bottom - 0.3f)
    column(hub.right, hub.top + 1.85f, eastGateTop)
    // The first section lies exactly over the stub painted on the gatehouse, so the stakes run on out of its pier without a gap.
    column(hub.right, EAST_GATE_Y + 1.2f, hub.bottom - 0.3f)
    addAll(towers)
    addAll(gates)
  }

  /** What stops a body: the stone footings, the towers' feet and the main gate's pier. The gateways are open. */
  val walls: List<Wall> = buildList {
    val n = northGate.feet
    val e = eastGate.feet
    add(Wall(hub.left - HALF, hub.top - HALF, n.x - ARCH_HALF, hub.top + HALF))
    add(Wall(n.x + ARCH_HALF, hub.top - HALF, hub.right + HALF, hub.top + HALF))
    add(Wall(hub.left - HALF, hub.bottom - HALF, hub.right + HALF, hub.bottom + HALF))
    add(Wall(hub.left - HALF, hub.top, hub.left + HALF, hub.bottom))
    add(Wall(hub.right - HALF, hub.top, hub.right + HALF, eastGateTop))
    add(Wall(hub.right - HALF, e.y - 0.8f, hub.right + HALF, hub.bottom))
    for (t in towers) add(Wall(t.feet.x - 0.95f, t.feet.y - 0.8f, t.feet.x + 0.95f, t.feet.y))
    add(Wall(e.x - 0.62f, e.y - 0.8f, e.x + 0.64f, e.y))
  }

  private val around = Area(hub.left - 0.3f, hub.top - 1.3f, hub.right + 0.3f, hub.bottom + 0.4f)

  /** Would [o], crown and all, be drawn within [BUFFER] of the town or its palisade, towers and gatehouses? */
  fun crowdedBy(o: Obstacle): Boolean = o.drawn().let { c -> c.within(around, BUFFER) || pieces.any { c.within(it.drawn, BUFFER) } }

  private fun Area.within(b: Area, gap: Float) = left < b.right + gap && right > b.left - gap && top < b.bottom + gap && bottom > b.top - gap

  companion object {
    /** Half the footing's thickness. */
    const val HALF = 0.3f
    /** Half the walkable width of the North Gate's arch. */
    const val ARCH_HALF = 0.72f
    /** The open grass kept between the palisade and the nearest crown, in tiles. */
    const val BUFFER = 0.6f
    private const val EAST_GATE_Y = 21.9f
    private const val ROW_PITCH = 1.95f
    private const val COLUMN_PITCH = 1.25f
  }
}

/** How tall an oak or a pine stands, in tiles: thicker trunks carry taller trees. */
fun Obstacle.treeHeight(): Float = if (kind == ObstacleKind.PINE) 1.5f + radius * 2.8f else 1.3f + radius * 2.6f

/** What a tree, bush or rock covers on screen. */
fun Obstacle.drawn(): Area = when (kind) {
  ObstacleKind.TREE, ObstacleKind.PINE -> treeHeight().let { h -> (h * if (kind == ObstacleKind.PINE) 0.36f else 0.55f).let { w -> Area(pos.x - w, pos.y - h, pos.x + w, pos.y + h * 0.13f) } }
  else -> Area(pos.x - radius * 1.6f, pos.y - radius * 1.9f, pos.x + radius * 1.6f, pos.y + radius * 0.6f)
}
