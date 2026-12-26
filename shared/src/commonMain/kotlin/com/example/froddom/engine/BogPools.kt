package com.example.froddom.engine

import kotlin.math.floor

/** Session 40: one toxic blight bog puddle lying on the ground (scenery: it neither hurts nor slows). */
data class BogPool(val pos: Vec2, val radius: Float, val mirror: Boolean)

/**
 * Session 40: the blight bog puddles of Briar Hollow, the Abbey Causeway's fen and the Sunken Abbey's flooded halls. Like
 * [Atmosphere]'s motes they are stateless: the world is cut into [CELL]-tile cells, and a cell's hash says whether it holds a
 * puddle and where. A puddle only lies on open floor (off every road and trail, clear of trunks, rocks, pillars, NPCs and
 * landmarks), so it never hides a path, a chest or a door. Nothing is saved, and no random stream is touched. Session 86: a cell once looked
 * into is remembered ([Found]) until something that a puddle keeps clear of has moved.
 */
object BogPools {
  const val CELL = 7f
  /** Share of the cells (out of 256) that hold a puddle. */
  const val ODDS = 80
  /** Spots tried in a chosen cell before it is left dry. */
  const val TRIES = 6
  const val MIN_RADIUS = 0.75f
  const val MAX_RADIUS = 1.15f
  /** Open floor kept between a puddle's rim and any obstacle, NPC or road. */
  const val CLEARANCE = 0.45f

  /** Where the puddles lie: the Hollow's woods, the Causeway's fen and the Abbey's crypt halls. */
  fun lieIn(z: Zone): Boolean = z == Zone.BRIAR_HOLLOW || z == Zone.ABBEY_CAUSEWAY || z == Zone.SUNKEN_CRYPTS

  /** Calls [draw] for every puddle over the given world rectangle. */
  inline fun forEach(world: World, left: Float, top: Float, right: Float, bottom: Float, draw: (BogPool) -> Unit) {
    for (iy in floor(top / CELL).toInt() - 1..floor(bottom / CELL).toInt() + 1) {
      for (ix in floor(left / CELL).toInt() - 1..floor(right / CELL).toInt() + 1) {
        at(world, ix, iy)?.let(draw)
      }
    }
  }

  /** The cells of one world already looked into, for as long as its ground, obstacles, folk and traps are the ones they were looked into with. */
  internal class Found {
    private val cells = HashMap<Int, BogPool?>()
    private var ground = -1
    private var grid: ObstacleGrid? = null
    private var npcs: List<Npc>? = null
    private var traps: List<FloorTrap>? = null

    fun at(world: World, ix: Int, iy: Int): BogPool? {
      val t = world.traps
      if (ground != world.groundVersion || grid !== world.grid || npcs !== world.npcs || traps !== t) {
        ground = world.groundVersion
        grid = world.grid
        npcs = world.npcs
        traps = t
        cells.clear()
      }
      val cell = iy * COLUMNS + ix
      if (cell !in cells) cells[cell] = find(world, ix, iy)
      return cells[cell]
    }
  }
  private const val COLUMNS = 4096

  /** The puddle in cell ([ix], [iy]), if it holds one. */
  fun at(world: World, ix: Int, iy: Int): BogPool? = if (ix < 0 || iy < 0) null else world.bogs.at(world, ix, iy)

  /** Looks for it: the first of [TRIES] hashed spots in the cell with room for one. */
  internal fun find(world: World, ix: Int, iy: Int): BogPool? {
    val h = Atmosphere.hash(ix * 31 + 7, iy * 17 + 3)
    if ((h and 0xFF) >= ODDS) return null
    for (k in 0 until TRIES) {
      val spot = Atmosphere.hash(h, k * 101 + 5)
      val p = Vec2((ix + 0.15f + 0.7f * unit(spot, 1)) * CELL, (iy + 0.15f + 0.7f * unit(spot, 2)) * CELL)
      val r = MIN_RADIUS + (MAX_RADIUS - MIN_RADIUS) * unit(spot, 3)
      if (fits(world, p, r)) return BogPool(p, r, (spot ushr 30) and 1 == 1)
    }
    return null
  }

  /** Is there room for a puddle of radius [r] at [p]: its zone, open floor and no road, obstacle or NPC under it? */
  fun fits(world: World, p: Vec2, r: Float): Boolean {
    if (!lieIn(world.zoneAt(p))) return false
    val reach = r + CLEARANCE
    // The puddle is an oval about twice as wide as it is deep (see the sprite): test its whole footprint.
    var dy = -0.6f
    while (dy <= 0.6f) {
      var dx = -1f
      while (dx <= 1f) {
        val q = Vec2(p.x + dx * reach, p.y + dy * reach)
        val tx = floor(q.x).toInt()
        val ty = floor(q.y).toInt()
        if (world.isSolidTile(tx, ty) || world.roadAt(tx, ty) != 0 || world.zoneAt(q) != world.zoneAt(p) || world.areaAt(q) != world.areaAt(p)) return false
        dx += 0.5f
      }
      dy += 0.3f
    }
    if (world.grid.anyNear(p.x, p.y, reach + ObstacleGrid.MAX_RADIUS) { it.pos.dist(p) < reach + it.radius }) return false
    if (world.npcs.any { it.pos.dist(p) < reach + 1.2f }) return false
    if (world.waysides.any { it.stone.dist(p) < reach + Wayside.RADIUS + 0.5f }) return false
    if (world.traps.any { t -> p.x + reach > t.box.left && p.x - reach < t.box.right && p.y + reach > t.box.top && p.y - reach < t.box.bottom }) return false
    return true
  }

  private fun unit(h: Int, k: Int): Float = ((h ushr (k * 8)) and 0xFF) / 255f
}
