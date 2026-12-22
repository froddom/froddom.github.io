package com.example.froddom.engine

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Session 50: the old mine workings set into Act II's north walls, with the wall each one covers (tiles). Pure scenery: they stand in the
 * rock (the rubble hard against its foot), so nothing walks into or behind them.
 */
enum class WallPropKind(val width: Float, val height: Float) {
  BOARDED_SHAFT(2.35f, 2.3f), PICKAXE_RUBBLE(1.3f, 1.02f), WALL_ALCOVE(1.8f, 1.9f), WALL_BRACE(2.2f, 2.35f),
}

/** One prop: [pos] is the middle of its foot, where the wall meets the floor (world tiles). */
data class WallProp(val pos: Vec2, val kind: WallPropKind, val zone: Zone, val mirror: Boolean) {
  val left: Float get() = pos.x - kind.width / 2f
  val right: Float get() = pos.x + kind.width / 2f
}

/**
 * Lays the [WallProp]s of the five caverns: along every stretch of north wall, a mix of the kinds, wherever one fits. The same map
 * always gives the same props (a hash of the spot decides the gaps; no random stream).
 */
object CavernWalls {
  /** Bare wall left between two props, and to a brazier, a doorway or fixture, and a standing prop. */
  const val GAP = 0.5f
  private const val BRAZIER = 0.45f
  private const val FIXTURE = 2.1f
  private const val STEP = 0.25f
  private const val BAY = 2f
  /** How deep in front of the wall a standing prop still hides it. */
  private const val IN_FRONT = 2f
  /** The foot stands this far onto the floor. */
  private const val FOOT = 0.12f

  fun lay(world: World): List<WallProp> = listOf(
    Zone.DEEPDELVE_HOLD to world.holdBox, Zone.FUNGAL_WILDS to world.wildsBox, Zone.CRYSTAL_GALLERIES to world.galleryBox,
    Zone.SUNKEN_MYCELIUM to world.myceliumBox, Zone.HOLLOW_THRONE to world.throneBox,
    Zone.PETRIFIED_VAULTS to world.vaultsBox,
  ).flatMap { (zone, box) -> layZone(world, zone, box) }

  private fun layZone(world: World, zone: Zone, box: Area): List<WallProp> {
    val out = mutableListOf<WallProp>()
    val kinds = WallPropKind.entries
    for (iy in 1 until box.bottom.toInt()) {
      var x = box.left + 1f
      while (x < box.right - 1f) {
        // Of the kinds with room somewhere along the coming [BAY] of wall, the one this cavern has fewest of.
        val spots = (0..(BAY / STEP).toInt()).map { Vec2(x + it * STEP, iy + FOOT) }
        val pick = kinds.sortedBy { k -> out.count { it.kind == k } }
          .firstNotNullOfOrNull { k -> spots.firstOrNull { fits(world, box, it, k, out) }?.let { it to k } }
        if (pick == null) { x += BAY; continue }
        val (at, kind) = pick
        x = at.x
        val h = hash(x.toInt(), iy)
        // One place in five is left as bare rock, once every kind has been seen.
        if (out.size >= kinds.size && h % 5 == 0) { x += kind.width; continue }
        out += WallProp(at, kind, zone, mirror = (h ushr 5) % 2 == 1)
        x += kind.width / 2f + GAP
      }
    }
    return out
  }

  private fun fits(world: World, box: Area, foot: Vec2, kind: WallPropKind, placed: List<WallProp>): Boolean {
    val half = kind.width / 2f
    val floorRow = floor(foot.y).toInt()
    val topRow = floor(floorRow - kind.height).toInt()
    if (foot.x - half < box.left || foot.x + half > box.right || topRow < 0) return false
    for (ix in floor(foot.x - half).toInt()..(ceil(foot.x + half).toInt() - 1)) {
      if (!world.isCryptFloor(ix, floorRow) || world.isBridgeTile(ix, floorRow)) return false
      for (iy in topRow until floorRow) if (world.isCryptFloor(ix, iy)) return false
    }
    fun clear(x: Float, half2: Float) = abs(x - foot.x) >= half + half2
    if (placed.any { it.pos.y > foot.y - 3f && it.pos.y < foot.y + 3f && !clear(it.pos.x, it.kind.width / 2f + GAP) }) return false
    if (world.torches.any { abs(world.brazierFeet(it).y - foot.y) < IN_FRONT && !clear(it.x, BRAZIER) }) return false
    if (world.fixedNpcs.any { abs(it.pos.y - foot.y) < 3f && !clear(it.pos.x, FIXTURE) }) return false
    if (world.fixedObstacles.any { it.pos.y > foot.y - 1f && it.pos.y < foot.y + IN_FRONT && !clear(it.pos.x, it.radius) }) return false
    if (world.chests.any { abs(it.y - foot.y) < IN_FRONT && !clear(it.x, 0.7f) }) return false
    // Never over the spikes: the checkerboard and the catwalks run right up to the wall.
    return !overlaps(Deepdelve.CHECKER, World.THRONE_X, foot, half) && Deepdelve.CATWALKS.flatten().none { overlaps(it, World.MYCELIUM_X, foot, half) }
  }

  private fun overlaps(b: Area, x0: Float, foot: Vec2, half: Float): Boolean = foot.x + half > x0 + b.left && foot.x - half < x0 + b.right && foot.y > b.top - 0.5f && foot.y < b.bottom

  private fun hash(x: Int, y: Int): Int {
    var h = x * 374761393 + y * 668265263
    h = (h xor (h ushr 13)) * 1274126177
    return (h xor (h ushr 16)) and 0x7fffffff
  }
}
