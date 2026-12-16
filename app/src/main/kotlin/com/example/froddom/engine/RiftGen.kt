package com.example.froddom.engine

import kotlin.random.Random

/**
 * A generated Shattered Crown Rift: its walkable [rooms] and corridors (absolute tile rects
 * [left, top, right, bottom)), the [entrance] where the hero lands, and the [packRooms] creatures camp in
 * (every chamber but the first).
 */
class RiftLayout(val rooms: List<IntArray>, val entrance: Vec2, val chambers: List<IntArray>) {
  val packRooms: List<IntArray> get() = chambers.drop(1)

  /** A chamber's centre. */
  fun center(r: IntArray): Vec2 = Vec2((r[0] + r[2]) / 2f, (r[1] + r[3]) / 2f)
}

/**
 * Session 13: procedural Rift layouts. The Rift box is cut into a [COLS] × [ROWS] grid of [CELL]-tile cells;
 * a random walk from a west-edge cell visits [MIN_CHAMBERS]–[MAX_CHAMBERS] cells, carving a chamber of random
 * size in each and a 3-tile corridor back to the cell it came from (and, now and then, a loop corridor
 * between two chambers it already knows). Every chamber is therefore reachable from the entrance. Pure and
 * deterministic for a seed.
 */
object RiftGen {
  const val CELL = 12
  const val COLS = 5
  const val ROWS = 5
  /** The grid's top edge in world tiles. */
  const val TOP = 8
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
      val w = 6 + rnd.nextInt(4)
      val h = 5 + rnd.nextInt(4)
      val left = cx * CELL + 1 + rnd.nextInt(CELL - w - 1)
      val top = cy * CELL + 1 + rnd.nextInt(CELL - h - 1)
      return intArrayOf(originX + left, TOP + top, originX + left + w, TOP + top + h)
    }
    fun mid(r: IntArray) = intArrayOf((r[0] + r[2]) / 2, (r[1] + r[3]) / 2)
    /** An L-shaped corridor, 3 tiles wide: across from [a] at its row, then down/up to [b]. */
    fun corridor(a: IntArray, b: IntArray) {
      val (ax, ay) = mid(a).let { it[0] to it[1] }
      val (bx, by) = mid(b).let { it[0] to it[1] }
      corridors += intArrayOf(minOf(ax, bx) - 1, ay - 1, maxOf(ax, bx) + 2, ay + 2)
      corridors += intArrayOf(bx - 1, minOf(ay, by) - 1, bx + 2, maxOf(ay, by) + 2)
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
    return RiftLayout(list + corridors, entrance, list)
  }
}
