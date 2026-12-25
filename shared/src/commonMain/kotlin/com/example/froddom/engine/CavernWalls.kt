package com.example.froddom.engine

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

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

  fun lay(world: World): List<WallProp> = CavernRock.boxes(world).flatMap { (zone, box) -> layZone(world, zone, box) }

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
    if (world.fixedObstacles.any { it.pos.y > foot.y - 1f && it.pos.y < foot.y + IN_FRONT && !clear(it.pos.x, drawnHalf(it)) }) return false
    if (world.chests.any { abs(it.y - foot.y) < IN_FRONT && !clear(it.x, 0.7f) }) return false
    // Never over the spikes: the checkerboard and the catwalks run right up to the wall.
    return !overlaps(Deepdelve.CHECKER, World.THRONE_X, foot, half) && Deepdelve.CATWALKS.flatten().none { overlaps(it, World.MYCELIUM_X, foot, half) }
  }

  /** Session 59: how wide a standing prop is drawn to each side: its body is narrower than its sprite, and a working half behind it looked like a mistake. */
  private fun drawnHalf(o: Obstacle): Float = when (o.kind) {
    ObstacleKind.PETRIFIED_ARCH -> 1.7f
    ObstacleKind.CAVE_CRYSTAL -> 1.1f
    ObstacleKind.CAVE_MUSHROOMS, ObstacleKind.MINE_CART -> 0.85f
    else -> o.radius
  }

  private fun overlaps(b: Area, x0: Float, foot: Vec2, half: Float): Boolean = foot.x + half > x0 + b.left && foot.x - half < x0 + b.right && foot.y > b.top - 0.5f && foot.y < b.bottom

  private fun hash(x: Int, y: Int): Int {
    var h = x * 374761393 + y * 668265263
    h = (h xor (h ushr 13)) * 1274126177
    return (h xor (h ushr 16)) and 0x7fffffff
  }
}

/** One soft light on a cavern's north wall (Session 59): it shines from [pos] over the wall's stones only, the [clips] (whole tiles). */
data class WallLight(val pos: Vec2, val zone: Zone, val index: Int, val clips: List<Area>)

/**
 * Session 59: the tall stone north walls of Act II's caverns (drawing only: none of it was ever walkable). Every tile with a floor somewhere
 * below it is wall, up to the top of the map or to the floor above; the wall runs [END] tiles past the ends of a stretch, round its corners.
 *
 * The Sunken Mycelium's walls stand under its chambers only, in the black water: within [MOAT] tiles of a catwalk or the bridge they are
 * [LOW_ROWS] tall, so those keep open water on both sides.
 */
class CavernRock(private val world: World) {
  private val x0 = World.DEEP_X.toInt()
  private val rows: Array<ByteArray> = Array(world.width.toInt() - x0) { ByteArray(MAX_H) }

  init {
    for ((zone, box) in boxes(world)) for (ix in box.left.toInt() until box.right.toInt()) for (iy in 0 until box.bottom.toInt()) {
      rows[ix - x0][iy] = measure(zone, box, ix, iy).toByte()
    }
  }

  fun row(ix: Int, iy: Int): Int = if (ix - x0 in rows.indices && iy in 0 until MAX_H) rows[ix - x0][iy].toInt() else 0

  private fun measure(zone: Zone, box: Area, ix: Int, iy: Int): Int {
    if (world.isCryptFloor(ix, iy)) return 0
    fun above(x: Int): Int? {
      if (x < box.left.toInt() || x >= box.right.toInt() || world.isCryptFloor(x, iy)) return null
      val foot = (iy + 1 until box.bottom.toInt()).firstOrNull { world.isCryptFloor(x, it) } ?: return null
      return (foot - iy).takeIf { zone != Zone.SUNKEN_MYCELIUM || !overWater(x, foot, 0) }
    }
    val row = above(ix) ?: (1..END).firstNotNullOfOrNull { above(ix - it) ?: above(ix + it) } ?: return 0
    return if (zone == Zone.SUNKEN_MYCELIUM && row > LOW_ROWS && overWater(ix, iy, MOAT)) 0 else row
  }

  /** Is tile ([ix], [iy]) within [reach] tiles of a catwalk or the sunken bridge? */
  private fun overWater(ix: Int, iy: Int, reach: Int): Boolean {
    val lx = ix - World.MYCELIUM_X.toInt()
    return WATERWAYS.any { r -> lx >= r[0] - reach && lx < r[2] + reach && iy >= r[1] - reach && iy < r[3] + reach }
  }

  /** The wall lights: one every [SPACING] tiles or so along each stretch of wall foot. The Lantern-Hold's come from its mine workings. */
  fun lights(): List<WallLight> = boxes(world).filter { it.first != Zone.DEEPDELVE_HOLD }.flatMap { (zone, box) ->
    val spots = mutableListOf<Vec2>()
    for (iy in 0 until box.bottom.toInt()) {
      var ix = box.left.toInt()
      while (ix < box.right.toInt()) {
        val from = ix
        while (ix < box.right.toInt() && row(ix, iy) == 1) ix++
        val n = ((ix - from) / SPACING).roundToInt().coerceAtLeast(1)
        if (ix - from > END) for (k in 0 until n) spots += Vec2(from + (ix - from) * (k + 0.5f) / n, iy + 1f - LIFT)
        if (ix == from) ix++
      }
    }
    spots.mapIndexed { i, p -> WallLight(p, zone, i, clips(p)) }
  }

  /** The wall tiles light [p] reaches, as few boxes as will hold them. */
  private fun clips(p: Vec2): List<Area> {
    val foot = (p.y + LIFT).roundToInt()
    val out = mutableListOf<Area>()
    for (ix in floor(p.x - RADIUS).toInt()..floor(p.x + RADIUS).toInt()) {
      var iy = foot - 1
      val top = floor(p.y - RADIUS).toInt()
      while (iy >= top) {
        val bottom = iy + 1
        while (iy >= top && row(ix, iy) > 0) iy--
        if (iy + 1 < bottom) {
          val a = Area(ix.toFloat(), iy + 1f, ix + 1f, bottom.toFloat())
          val i = out.indexOfLast { it.right == a.left && it.top == a.top && it.bottom == a.bottom }
          if (i >= 0) out[i] = Area(out[i].left, a.top, a.right, a.bottom) else out += a
        }
        iy--
      }
    }
    return out
  }

  companion object {
    /** The wall is carried this far past each end of a stretch. */
    const val END = 2
    const val MOAT = 3
    const val LOW_ROWS = 3
    const val SPACING = 4.5f
    /** How high over the wall's foot a light sits, and how far it reaches. */
    const val LIFT = 1.7f
    const val RADIUS = 3.6f
    private const val MAX_H = 64

    private val WATERWAYS: List<IntArray> = Deepdelve.MYCELIUM_ROOMS.filter { it !in Deepdelve.MYCELIUM_CHAMBERS }

    fun boxes(w: World): List<Pair<Zone, Area>> = listOf(
      Zone.DEEPDELVE_HOLD to w.holdBox, Zone.FUNGAL_WILDS to w.wildsBox, Zone.CRYSTAL_GALLERIES to w.galleryBox,
      Zone.SUNKEN_MYCELIUM to w.myceliumBox, Zone.HOLLOW_THRONE to w.throneBox, Zone.PETRIFIED_VAULTS to w.vaultsBox, Zone.RUNESAW_HALLS to w.hallsBox,
    )
  }
}
