package com.example.froddom.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sqrt

/**
 * Session 51: where a big body fits in one cavern box, on a half-tile grid, and the way round its corners. Built once per body size (a
 * cavern's walls and props never move); standing Blight-Geodes, which do come and go, are passed to each search as [Block]s.
 */
class CavePaths(private val world: World, private val box: Area, private val radius: Float) {
  /** Something round in the way for this search only. */
  class Block(val pos: Vec2, val radius: Float)

  private val cols = ((box.right - box.left) / CELL).toInt()
  private val rows = ((box.bottom - box.top) / CELL).toInt()
  private val open = BooleanArray(cols * rows) { i -> center(i).let { !world.isSolidAt(it) && world.resolve(it, radius - SLACK).dist(it) < 0.02f } }

  private fun center(i: Int) = Vec2(box.left + (i % cols + 0.5f) * CELL, box.top + (i / cols + 0.5f) * CELL)
  private fun cell(p: Vec2): Int {
    val x = floor((p.x - box.left) / CELL).toInt()
    val y = floor((p.y - box.top) / CELL).toInt()
    return if (x in 0 until cols && y in 0 until rows) y * cols + x else -1
  }
  private fun blocked(p: Vec2, blocks: List<Block>) = blocks.any { it.pos.dist(p) < it.radius + radius - SLACK }

  /** Can the body stand at [p]? */
  fun fits(p: Vec2, blocks: List<Block> = emptyList()): Boolean = cell(p).let { it >= 0 && open[it] } && !blocked(p, blocks)

  /** Can the body walk straight from [a] to [b]? */
  fun clear(a: Vec2, b: Vec2, blocks: List<Block> = emptyList()): Boolean {
    val d = b - a
    val steps = (d.length / 0.25f).toInt().coerceAtLeast(1)
    return (1..steps).all { fits(a + d * (it.toFloat() / steps), blocks) }
  }

  /** The open cell nearest [p] (within [NEAR] tiles) that nothing solid parts from it, or −1. */
  private fun nearest(p: Vec2, blocks: List<Block>): Int {
    val x0 = floor((p.x - box.left) / CELL).toInt()
    val y0 = floor((p.y - box.top) / CELL).toInt()
    var best = -1
    var bestDist = NEAR
    val n = (NEAR / CELL).toInt()
    for (y in y0 - n..y0 + n) for (x in x0 - n..x0 + n) {
      if (x !in 0 until cols || y !in 0 until rows || !open[y * cols + x]) continue
      val c = center(y * cols + x)
      val d = c.dist(p)
      if (d < bestDist && !blocked(c, blocks) && world.lineOfSight(p, c)) { best = y * cols + x; bestDist = d }
    }
    return best
  }

  /**
   * The way on foot from [from] to as near [to] as the body fits: its corners only, the last one the goal. Empty when there is none.
   * A* over the half-tile grid, never cutting a corner, then pulled taut.
   */
  fun route(from: Vec2, to: Vec2, blocks: List<Block> = emptyList()): List<Vec2> {
    val start = nearest(from, blocks)
    val goal = nearest(to, blocks)
    if (start < 0 || goal < 0) return emptyList()
    val cost = FloatArray(open.size) { Float.MAX_VALUE }
    val back = IntArray(open.size) { -1 }
    val done = BooleanArray(open.size)
    val end = center(goal)
    val heap = Heap()
    cost[start] = 0f
    heap.push(start, center(start).dist(end))
    while (true) {
      val i = heap.pop()
      if (i < 0) return emptyList()
      if (i == goal) break
      if (done[i]) continue
      done[i] = true
      val x = i % cols
      val y = i / cols
      for (dy in -1..1) for (dx in -1..1) {
        if (dx == 0 && dy == 0 || x + dx !in 0 until cols || y + dy !in 0 until rows) continue
        val j = (y + dy) * cols + x + dx
        if (!open[j] || done[j]) continue
        if (dx != 0 && dy != 0 && (!open[y * cols + x + dx] || !open[(y + dy) * cols + x])) continue
        val at = center(j)
        if (blocked(at, blocks)) continue
        val c = cost[i] + (if (dx != 0 && dy != 0) DIAGONAL else 1f) * CELL
        if (c < cost[j]) {
          cost[j] = c
          back[j] = i
          heap.push(j, c + at.dist(end))
        }
      }
    }
    val cells = generateSequence(goal) { back[it].takeIf { b -> b >= 0 } }.map { center(it) }.toList().asReversed()
    // Pulled taut: from each corner straight on to the furthest cell in the clear.
    val out = mutableListOf<Vec2>()
    var at = 0
    while (at < cells.lastIndex) {
      var next = cells.lastIndex
      while (next > at + 1 && !clear(cells[at], cells[next], blocks)) next--
      out += cells[next]
      at = next
    }
    return out.ifEmpty { listOf(cells.last()) }
  }

  /** A small binary heap of cells by estimated cost. */
  private class Heap {
    private var ids = IntArray(256)
    private var keys = FloatArray(256)
    private var n = 0
    fun push(id: Int, key: Float) {
      if (n == ids.size) { ids = ids.copyOf(n * 2); keys = keys.copyOf(n * 2) }
      var i = n++
      while (i > 0 && keys[(i - 1) / 2] > key) { ids[i] = ids[(i - 1) / 2]; keys[i] = keys[(i - 1) / 2]; i = (i - 1) / 2 }
      ids[i] = id
      keys[i] = key
    }
    fun pop(): Int {
      if (n == 0) return -1
      val top = ids[0]
      val id = ids[--n]
      val key = keys[n]
      var i = 0
      while (2 * i + 1 < n) {
        var c = 2 * i + 1
        if (c + 1 < n && keys[c + 1] < keys[c]) c++
        if (keys[c] >= key) break
        ids[i] = ids[c]
        keys[i] = keys[c]
        i = c
      }
      ids[i] = id
      keys[i] = key
      return top
    }
  }

  companion object {
    const val CELL = 0.5f
    /** The grid forgives the body this much, so a gap exactly its size still counts. */
    const val SLACK = 0.05f
    private const val NEAR = 2.2f
    private val DIAGONAL = sqrt(2f)
  }
}

/**
 * Session 51: how Krag, the Geode Colossus, hunts. His Geode Slam throws the hero straight away from him, so he works round to the side
 * where a cavern wall or a standing Blight-Geode is close behind them ([flank]), and slams sooner once it is ([backed]).
 */
object KragTactics {
  /** A wall this near behind the hero is close enough to throw them into: he slams at once. */
  const val WALL_REACH = 3.5f
  /** Inside this he stops walking straight at the hero and works round them. */
  const val FLANK_RANGE = 6.5f
  /** How far from the hero he wants to stand (inside his fists' reach, well inside the slam's). */
  const val STAND = 2.2f
  /** No wall within this of the hero's back: nothing to flank for, he just closes in. */
  const val WALL_SIGHT = 7f
  /** His lunge step: from how far, how long, how fast, and how often. */
  const val STEP_RANGE = 5f
  const val STEP_MIN = 2.3f
  const val STEP_LENGTH = 1.7f
  const val STEP_SPEED = 7.5f
  const val STEP_INTERVAL = 2.6f
  /** He can chase this far from home: out to every geode's gallery (the furthest is 23 tiles off). */
  const val LEASH = 25f
  /** With a wall behind the hero he slams this long before the slam would be ready in the open. */
  const val SLAM_EAGER = 2.8f
  private const val ANGLES = 24
  /** What a wall out of reach costs against one within it: as much as the walk half way round. */
  private const val FAR_WALL = 3.5f

  /** How far the hero at [hero] would fly along [dir] before a wall or one of [geodes] stops them (at most [WALL_SIGHT]). */
  fun wallBehind(world: World, hero: Vec2, dir: Vec2, geodes: List<Vec2>): Float {
    var d = 0f
    while (d < WALL_SIGHT) {
      d += 0.25f
      val p = hero + dir * d
      if (world.isSolidAt(p + dir * GameEngine.HERO_RADIUS) || geodes.any { it.dist(p) < EnemyType.BLIGHT_GEODE.radius + GameEngine.HERO_RADIUS }) return d
    }
    return WALL_SIGHT
  }

  /** Would a slam from [krag] throw the hero into something? */
  fun backed(world: World, krag: Vec2, hero: Vec2, geodes: List<Vec2>): Boolean =
    wallBehind(world, hero, (hero - krag).normalized(), geodes) <= WALL_REACH

  /**
   * The spot by the hero from which a slam would throw them into the nearest wall or geode, weighing how near that is against the walk
   * round; null when nothing stands near enough to be worth it.
   */
  fun flank(world: World, paths: CavePaths, krag: Vec2, hero: Vec2, geodes: List<Vec2>, blocks: List<CavePaths.Block>): Vec2? {
    var best: Vec2? = null
    var bestScore = Float.MAX_VALUE
    val now = (krag - hero).angle
    for (i in 0 until ANGLES) {
      val a = now + i * 2f * PI.toFloat() / ANGLES
      val side = Vec2.fromAngle(a)
      val wall = wallBehind(world, hero, side * -1f, geodes)
      if (wall >= WALL_SIGHT) continue
      val spot = hero + side * STAND
      if (!paths.fits(spot, blocks) || !world.lineOfSight(spot, hero)) continue
      // Every wall inside his reach is as good as another and worth a walk; past it, nearer is better. Then the shorter way round.
      val score = (if (wall <= WALL_REACH) 0f else FAR_WALL + (wall - WALL_REACH) * 2f) + abs(CombatEngine.angleDiff(a, now)) * STAND * 0.5f
      if (score < bestScore) { best = spot; bestScore = score }
    }
    return best
  }

  /** The next point of the walk round the hero from [krag] to [spot]: along the circle, not through them. */
  fun arc(krag: Vec2, hero: Vec2, spot: Vec2): Vec2 {
    val from = (krag - hero).angle
    val turn = CombatEngine.angleDiff((spot - hero).angle, from)
    return if (abs(turn) < 0.5f) spot else hero + Vec2.fromAngle(from + turn.coerceIn(-0.7f, 0.7f), maxOf(STAND, minOf(krag.dist(hero), STAND + 0.8f)))
  }
}

/**
 * Session 51: Pip's Lantern Flare as light alone, over [SECONDS]: how high and how big he hops with his lantern raised, and the golden motes
 * thrown out to the edge of the knockback ([Deepdelve.FLARE_RADIUS]). Pure, by progress 0–1.
 */
object LanternFlare {
  const val SECONDS = 0.65f
  const val MOTES = 28
  const val PEAK = 1.18f

  /** One mote: where it is (tiles from Pip's feet), its size (tiles) and its light. */
  class Mote(val offset: Vec2, val size: Float, val alpha: Float)

  /** Up fast, held a moment, and down again. */
  private fun lift(p: Float): Float = when {
    p <= 0f || p >= 1f -> 0f
    p < 0.25f -> ease(p / 0.25f)
    p < 0.5f -> 1f
    else -> 1f - ease((p - 0.5f) / 0.5f)
  }
  private fun ease(t: Float) = t * t * (3f - 2f * t)

  fun scale(p: Float): Float = 1f + (PEAK - 1f) * lift(p)
  /** How far his feet leave the ground (tiles). */
  fun hop(p: Float): Float = 0.38f * lift(p)
  fun glow(p: Float): Float = lift(p)
  /** How far out the wave of light has got (tiles): fast at first, spent at the edge. */
  fun reach(p: Float): Float = Deepdelve.FLARE_RADIUS * (1f - (1f - p.coerceIn(0f, 1f)).let { it * it })

  fun mote(i: Int, p: Float): Mote {
    val h = (i * 7919 + 13) % 97 / 97f
    val a = i * 2f * PI.toFloat() / MOTES + (h - 0.5f) * 0.3f
    val r = reach(p) * (0.72f + 0.28f * h)
    // Embers: they rise a little as they drift out.
    return Mote(Vec2.fromAngle(a, r) + Vec2(0f, -0.5f * p * h), 0.1f + 0.1f * ((i * 31) % 5) / 4f, (1f - p.coerceIn(0f, 1f)).let { minOf(1f, it * 2.2f) })
  }
}
