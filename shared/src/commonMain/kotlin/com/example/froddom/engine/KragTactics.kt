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
 * Session 58: Krag's fight in phases. At 75, 50 and 25 % of his health he hammers the floor and calls [WAVES] of Crystal-Shell Beetles, each
 * once a fight; from [CHARGE_AT] down his Geode Bull-Charge joins the slam: a [LENGTH]-tile lane that follows the hero until [LOCK] seconds
 * before he runs, and ends early, with Krag staggered, at the first wall, prop or standing geode.
 */
object KragFight {
  /** Health threshold (%) to beetles called, in the order they come. */
  val WAVES: List<Pair<Int, Int>> = listOf(75 to 2, 50 to 3, 25 to 4)
  /** Every wave at once: the pool never runs dry, even if none has been slain. */
  val POOL = WAVES.sumOf { it.second }
  /** One blow through several thresholds: the waves still come one after another, this far apart. */
  const val WAVE_GAP = 1.2f
  /** A called beetle has this share of a wild one's health: pressure, not a second boss. */
  const val BROOD_HP = 0.45f
  /** Beetles dig out no nearer the hero than this, and by choice no further. */
  const val BROOD_NEAR = 4.5f
  const val BROOD_FAR = 12f

  const val CHARGE_AT = 0.5f
  const val WINDUP = 0.85f
  const val LOCK = 0.3f
  const val LENGTH = 14f
  const val WIDTH = 2.5f
  const val SPEED = 14f
  /** He never starts a run shorter than this (nose to the rock already). */
  const val MIN_RUN = 2.5f
  const val RANGE = 13f
  /** Seconds to his first charge once unlocked, between charges, and between a charge and a slam. */
  const val FIRST = 1.6f
  const val INTERVAL = 7f
  const val BREATHER = 1.6f
  const val STAGGER = 0.8f
  /** How far a struck hero is thrown, and how far off the lane's line (radians), clear of his feet. */
  const val THROW = 3.2f
  const val THROW_ANGLE = 0.7f
  /** Glancing off rock may shift him this far off his line; any more is a crash. */
  private const val DRIFT = 0.35f
  const val STEP = 0.2f

  /** One [s]-tile step of the run from [p] along [dir] on the line through [from]; null when something solid stops him. */
  fun step(world: World, from: Vec2, p: Vec2, dir: Vec2, s: Float, geodes: List<Vec2>): Vec2? {
    val held = world.resolve(p + dir * s, EnemyType.KRAG.radius)
    val gone = held - p
    if (gone.x * dir.x + gone.y * dir.y < s * 0.5f) return null
    val off = held - from
    if (abs(off.x * dir.y - off.y * dir.x) > DRIFT) return null
    if (geodes.any { it.dist(held) < EnemyType.BLIGHT_GEODE.radius + EnemyType.KRAG.radius && it.dist(held) < it.dist(p) }) return null
    return held
  }

  /** How far (tiles) he would get from [from] along [dir]. */
  fun run(world: World, from: Vec2, dir: Vec2, geodes: List<Vec2>): Float {
    var p = from
    var gone = 0f
    while (gone < LENGTH) {
      p = step(world, from, p, dir, STEP, geodes) ?: break
      gone += STEP
    }
    return minOf(gone, LENGTH)
  }

  /**
   * Where [count] beetles dig out: spots along the foot of the great hall's walls, in sight of the hero but not on top of them, as far from
   * each other as they can be, so they close in from all round. If the fight has moved into a side gallery, on a ring about Krag instead.
   */
  fun broodSpots(world: World, krag: Vec2, hero: Vec2, count: Int): List<Vec2> {
    val r = EnemyType.CRYSTAL_BEETLE.radius
    fun open(p: Vec2, eye: Vec2) = !world.isSolidAt(p) && world.resolve(p, r).dist(p) < 0.05f && world.zoneAt(p) == Zone.CRYSTAL_GALLERIES && world.lineOfSight(eye, p)
    val (l, t, rt, b) = Deepdelve.GALLERY_ROOMS[Deepdelve.KRAG_HALL].map { it.toFloat() }
    val inset = 1.6f
    val edge = buildList {
      var x = l + inset
      while (x <= rt - inset) { add(Vec2(x, t + inset)); add(Vec2(x, b - inset)); x += 1f }
      var y = t + inset + 1f
      while (y < b - inset) { add(Vec2(l + inset, y)); add(Vec2(rt - inset, y)); y += 1f }
    }.map { world.gallery(it) }.filter { open(it, hero) && it.dist(hero) in BROOD_NEAR..BROOD_FAR }
    val ring = (0 until 48).map { krag + Vec2.fromAngle(it * PI.toFloat() / 8f, 2.6f + it / 16) }.filter { open(it, krag) }.sortedByDescending { minOf(it.dist(hero), BROOD_NEAR) }
    val picks = mutableListOf<Vec2>()
    for (pool in listOf(edge, ring)) {
      val left = pool.toMutableList()
      while (picks.size < count && left.isNotEmpty()) {
        val p = if (picks.isEmpty()) left.minByOrNull { abs(it.dist(hero) - 7f) }!! else left.maxByOrNull { c -> picks.minOf { it.dist(c) } }!!
        left.remove(p)
        if (picks.any { it.dist(p) < r * 2f } || !world.walkable(krag, p)) continue
        picks += p
      }
    }
    while (picks.size < count) picks += world.resolve(krag, r) // walled in: out from under his feet
    return picks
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
