package com.example.froddom.engine

import kotlin.random.Random

/**
 * A generated Shattered Crown Rift: its walkable [rooms] and corridors (absolute tile rects
 * [left, top, right, bottom)), the [entrance] where the hero lands, and the [packRooms] creatures camp in
 * (every chamber but the first).
 */
class RiftLayout(
  val rooms: List<IntArray>,
  val entrance: Vec2,
  val chambers: List<IntArray>,
  /** Session 15: every corridor leg (also in [rooms]), for tests and tuning. */
  val corridors: List<IntArray> = emptyList(),
) {
  val packRooms: List<IntArray> get() = chambers.drop(1)

  /** A chamber's centre. */
  fun center(r: IntArray): Vec2 = Vec2((r[0] + r[2]) / 2f, (r[1] + r[3]) / 2f)
}

/**
 * Session 13: procedural Rift layouts. The Rift box is cut into a [COLS] × [ROWS] grid of [CELL]-tile cells;
 * a random walk from a west-edge cell visits [MIN_CHAMBERS]–[MAX_CHAMBERS] cells, carving a chamber of random
 * size in each and an L corridor back to the cell it came from (and, now and then, a loop corridor
 * between two chambers it already knows). Every chamber is therefore reachable from the entrance. Pure and
 * deterministic for a seed.
 *
 * Session 15 made them roomier: 14-tile cells, chambers of 8–10 × 6–9 tiles (about +38% floor over the old
 * 6–9 × 5–8, [OLD_MEAN_CHAMBER_AREA]) and corridors [MIN_CORRIDOR]–[MAX_CORRIDOR] tiles wide, except a
 * [CHOKE_CHANCE] share of [CHOKE_WIDTH]-wide choke passages.
 */
object RiftGen {
  const val CELL = 14
  const val COLS = 5
  const val ROWS = 5
  /** The grid's top edge in world tiles (the 5 × 14 = 70-tile grid fits the 80-tile-tall box). */
  const val TOP = 4
  const val MIN_CHAMBER_W = 8
  const val MAX_CHAMBER_W = 10
  const val MIN_CHAMBER_H = 6
  const val MAX_CHAMBER_H = 9
  /** Session 13's mean chamber floor: 7.5 × 6.5 tiles. */
  const val OLD_MEAN_CHAMBER_AREA = 48.75f
  const val MIN_CORRIDOR = 4
  const val MAX_CORRIDOR = 5
  const val CHOKE_WIDTH = 3
  const val CHOKE_CHANCE = 0.2f
  const val MIN_CHAMBERS = 9
  const val MAX_CHAMBERS = 13
  const val LOOP_CHANCE = 0.25f

  fun generate(seed: Long, originX: Int): RiftLayout {
    val rnd = Random(seed)
    val target = rnd.nextInt(MIN_CHAMBERS, MAX_CHAMBERS + 1)
    val chambers = LinkedHashMap<Int, IntArray>()
    val corridors = mutableListOf<IntArray>()
    fun key(cx: Int, cy: Int) = cy * COLS + cx
    fun chamber(cx: Int, cy: Int): IntArray {
      val w = rnd.nextInt(MIN_CHAMBER_W, MAX_CHAMBER_W + 1)
      val h = rnd.nextInt(MIN_CHAMBER_H, MAX_CHAMBER_H + 1)
      val left = cx * CELL + 1 + rnd.nextInt(CELL - w - 1)
      val top = cy * CELL + 1 + rnd.nextInt(CELL - h - 1)
      return intArrayOf(originX + left, TOP + top, originX + left + w, TOP + top + h)
    }
    fun mid(r: IntArray) = intArrayOf((r[0] + r[2]) / 2, (r[1] + r[3]) / 2)
    /**
     * An L-shaped corridor, 4–5 tiles wide (now and then a 3-wide choke): across from [a] at its row, then
     * down/up to [b]. Both legs share the corner square, so the two always join.
     */
    fun corridor(a: IntArray, b: IntArray) {
      val (ax, ay) = mid(a).let { it[0] to it[1] }
      val (bx, by) = mid(b).let { it[0] to it[1] }
      val w = if (rnd.nextFloat() < CHOKE_CHANCE) CHOKE_WIDTH else rnd.nextInt(MIN_CORRIDOR, MAX_CORRIDOR + 1)
      val lo = -(w - 1) / 2
      corridors += intArrayOf(minOf(ax, bx) + lo, ay + lo, maxOf(ax, bx) + lo + w, ay + lo + w)
      corridors += intArrayOf(bx + lo, minOf(ay, by) + lo, bx + lo + w, maxOf(ay, by) + lo + w)
    }

    var cx = 0
    var cy = rnd.nextInt(ROWS)
    chambers[key(cx, cy)] = chamber(cx, cy)
    var guard = 0
    while (chambers.size < target && guard++ < 2000) {
      val moves = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).shuffled(rnd)
        .map { (dx, dy) -> (cx + dx) to (cy + dy) }
        .filter { (x, y) -> x in 0 until COLS && y in 0 until ROWS }
      val fresh = moves.filter { (x, y) -> key(x, y) !in chambers }
      val (nx, ny) = if (fresh.isNotEmpty() && rnd.nextFloat() < 0.8f) fresh.first() else moves.first()
      val from = chambers.getValue(key(cx, cy))
      val k = key(nx, ny)
      val existing = chambers[k]
      if (existing == null) {
        val c = chamber(nx, ny)
        chambers[k] = c
        corridor(from, c)
      } else if (rnd.nextFloat() < LOOP_CHANCE) {
        corridor(from, existing)
      }
      cx = nx
      cy = ny
    }
    val list = chambers.values.toList()
    val first = list.first()
    val entrance = Vec2((first[0] + first[2]) / 2f, (first[1] + first[3]) / 2f)
    return RiftLayout(list + corridors, entrance, list, corridors)
  }
}
