package com.example.froddom.engine

import com.example.froddom.domain.VisionShape
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import com.example.froddom.engine.SureMath.cos
import com.example.froddom.engine.SureMath.grid
import com.example.froddom.engine.SureMath.sin
import kotlin.random.Random

/** Which corner of a floor tile is rock, cut off at 45°, so a wall runs on as a slope where the grid would step. */
enum class Bevel(val rockX: Int, val rockY: Int) { NONE(0, 0), NW(-1, -1), NE(1, -1), SE(1, 1), SW(-1, 1) }

/** Small things on the ground, drawn flat and walked over. What each looks like is the biome's business (`ui/OrganicArt`). */
enum class ScatterKind { CRACK, MOSS, ROOTS, PEBBLES, ACCENT }
class Scatter(val pos: Vec2, val kind: ScatterKind, val variant: Int, val size: Float)

/**
 * Session 74: ground worn into shape: [floor] tiles and their [bevels] in a box whose left edge is [originX], the hero's [entrance], the far end
 * ([arena], [arenaRadius]), where packs camp, spots against the walls for solid props, the scatter, and the [trails] feet have worn.
 */
class OrganicMap(
  val originX: Int, val w: Int, val h: Int, private val floor: BooleanArray, private val bevels: Array<Bevel>,
  val entrance: Vec2, val arena: Vec2, val arenaRadius: Float,
  val camps: List<Vec2>, val nooks: List<Vec2>, val scatter: List<Scatter>, val trails: List<List<Vec2>>,
  /** Session 99: the boxes a grown Vision's wings of land lie in (a Rift's and a blueprint's have none), and its Astral Waystone Pads. */
  val wings: List<Area> = emptyList(), val pads: List<WaystonePad> = emptyList(),
) {
  internal fun withWings(wings: List<Area>, pads: List<WaystonePad>) = OrganicMap(originX, w, h, floor, bevels, entrance, arena, arenaRadius, camps, nooks, scatter, trails, wings, pads)
  fun isFloor(ix: Int, iy: Int): Boolean = ix - originX in 0 until w && iy in 0 until h && floor[iy * w + ix - originX]
  fun bevel(ix: Int, iy: Int): Bevel = if (isFloor(ix, iy)) bevels[iy * w + ix - originX] else Bevel.NONE
  val floorTiles: Int get() = floor.count { it }
}

/**
 * Session 74: organic, Path of Exile-style layouts, for Visions and for the Rifts. Hollows are joined by meandering walkways 3–6 tiles wide, noise
 * eats at every edge, a cellular automaton wears it smooth, stone islands are left standing, and what stairs remain are bevelled. Pure and
 * deterministic for a seed: a Vision's seed is fixed, so it is always the same place.
 *
 * Session 100: the same place on every platform as well, tile for tile: all of it is reckoned in [SureMath]'s [Double]s, and what leaves here lies on its grid.
 *
 * Every step keeps the walkways' own core open, so entrance, hollows and arena always join, by ground at least 3 tiles across.
 */
object OrganicGen {
  /** Session 99: 40% wider and taller than Session 74's 104 × 92, for more than one wing of land. */
  const val W = 146
  const val H = 128
  const val ARENA_RADIUS = 8.5f
  private const val HALL = 8.5
  /** Rock left round the box's edge. */
  private const val MARGIN = 3
  private const val STRAIGHT = 9
  /** Half a walkway's width at its narrowest and widest. */
  const val MIN_HALF = 1.7
  const val MAX_HALF = 2.9
  /** Never closer to the entrance than this do packs camp. */
  const val QUIET = 13f
  const val CAMP_GAP = 8.5f
  const val MAX_CAMPS = 20

  /** Where [p] is in the world, on [SureMath.GRID]. */
  private fun world(p: Pt) = Vec2(grid(p.x), grid(p.y))

  private class Hollow(val at: Pt, val rx: Double, val ry: Double = rx)

  // =====================================================================================
  // Visions
  // =====================================================================================

  /** Session 99: rock, water or nothing at all, never less than this many tiles of it, between one wing of a Vision and the next. */
  private const val SEA = 9.0

  private class Wing(val x: Double, val y: Double, val w: Double, val h: Double) {
    val right get() = x + w
    val bottom get() = y + h
  }

  /**
   * Session 99: a Vision is an expedition over two or three wings of land. The first, with the entrance, has the [shape]; the Guardian's hall lies in the last. Wings are
   * joined by one narrow bridge of land each, and by [WaystonePad]s, which lead from well inside one to well inside the next, and out to a blind end of the first.
   */
  fun vision(seed: Long, shape: VisionShape, originX: Int): OrganicMap {
    val rnd = Random(seed)
    val three = shape == VisionShape.ISLES || rnd.nextInt(5) < 2
    // Beside the first wing, or below it; then the whole of it may be turned about.
    val beside = rnd.nextBoolean()
    val wings = mutableListOf(if (beside) Wing(0.0, 0.0, 88.0, H.toDouble()) else Wing(0.0, 0.0, W.toDouble(), 76.0))
    if (beside) wings[0].right.plus(SEA).let { x ->
      val half = (H - SEA) / 2.0
      if (three) { wings += Wing(x, 0.0, W - x, half); wings += Wing(x, half + SEA, W - x, half) } else wings += Wing(x, 0.0, W - x, H.toDouble())
    } else wings[0].bottom.plus(SEA).let { y ->
      val half = (W - SEA) / 2.0
      if (three) { wings += Wing(0.0, y, half, H - y); wings += Wing(half + SEA, y, half, H - y) } else wings += Wing(0.0, y, W.toDouble(), H - y)
    }
    val hollows = mutableListOf<Hollow>()
    val wingOf = mutableListOf<Int>()
    val links = mutableListOf<Pair<Int, Int>>()
    var wing = 0
    /** A hollow at ([x], [y]) of the wing being laid out. */
    fun hollow(x: Double, y: Double, r: Double = 4.2 + rnd.unit() * 2.6): Int = wings[wing].let { b ->
      val room = maxOf(10.5, r * 1.32)
      hollows += Hollow(Pt(b.x + x.coerceIn(room, b.w - room), b.y + y.coerceIn(room, b.h - room)), r * (0.9 + rnd.unit() * 0.35), r)
      wingOf += wing
      hollows.lastIndex
    }
    fun jitter(n: Double) = (rnd.unit() * 2.0 - 1.0) * n
    fun join(a: Int, b: Int) { if (a != b && (a to b) !in links && (b to a) !in links) links += a to b }
    /** A blind branch off hollow [from]. */
    fun spur(from: Int, len: Double): Int {
      val b = wings[wing]
      val a = hollows[from].at - Pt(b.x, b.y)
      val tries = List(14) { a + Pt.fromAngle(rnd.unit() * 6.2832, len) }
      val to = tries.maxBy { t -> hollows.minOf { (it.at - Pt(b.x, b.y)).dist(t) } - (if (t.x < 11.0 || t.y < 10.0 || t.x > b.w - 11.0 || t.y > b.h - 10.0) 30.0 else 0.0) }
      return hollow(to.x, to.y, 3.4 + rnd.unit() * 1.6).also { join(from, it) }
    }
    val bw = wings[0].w
    val bh = wings[0].h
    /** The blind end a pad leads out to. */
    val isle: Int
    when (shape) {
      VisionShape.WINDING -> {
        val phase = rnd.unit() * 6.2832
        val turns = 1.3 + rnd.unit() * 0.6
        val n = 8
        for (i in 0 until n) hollow(10.0 + i * (bw - 24.0) / n + jitter(2.0), bh / 2.0 + (bh * 0.33) * sin(phase + i * turns * 6.2832 / n) + jitter(4.0))
        hollow(bw - 14.0, bh / 2.0 + jitter(bh * 0.26), 6.6)
        for (i in 0 until n) join(i, i + 1)
        val k = 1 + rnd.nextInt(3)
        join(k, k + 2 + rnd.nextInt(2))
        isle = spur(3 + rnd.nextInt(2), 19.0); spur(5 + rnd.nextInt(2), 17.0)
      }
      VisionShape.RING -> {
        val n = 9
        val turn = PI + jitter(0.4)
        for (i in 0 until n) (turn + i * 6.2832 / n + jitter(0.13)).let { a -> hollow(bw / 2.0 + cos(a) * bw * (0.39 + jitter(0.03)), bh / 2.0 + sin(a) * bh * (0.38 + jitter(0.03))) }
        for (i in 0 until n) join(i, (i + 1) % n)
        links.removeAt(1 + rnd.nextInt(2)) // one gap in the ring, near the entrance: a horseshoe on one side
        isle = hollow(bw / 2.0 + jitter(4.0), bh / 2.0 + jitter(4.0), 6.8)
        join(n / 2 + rnd.nextInt(2), isle)
        spur(2, 14.0); spur(n - 2, 13.0)
      }
      VisionShape.FORK -> {
        val y0 = bh / 2.0 + jitter(12.0)
        val stride = (bw - 38.0) / 4.0
        hollow(11.0, y0)
        val split = hollow(25.0 + jitter(2.0), y0 + jitter(6.0), 6.0)
        join(0, split)
        val meet = hollow(bw - 14.0, bh / 2.0 + jitter(bh * 0.2), 6.6)
        val rows = listOf(0.15, 0.5, 0.84).shuffled(rnd)
        val ends = rows.mapIndexed { r, row ->
          var last = split
          val steps = if (r == 2) 2 else 3
          for (s in 1..steps) {
            val h = hollow(25.0 + s * stride + jitter(3.0), bh * row + jitter(5.0))
            join(last, h)
            last = h
          }
          last
        }
        join(ends[0], meet); join(ends[1], meet) // the third road ends blind
        join(ends[2], ends[rnd.nextInt(2)] - 1)
        isle = ends[2]
        spur(ends[0] - 1, 14.0)
      }
      VisionShape.CAVERNS, VisionShape.ISLES -> {
        val isles = shape == VisionShape.ISLES
        val cols = ((bw - 26.0) / (if (isles) 19.0 else 26.0)).roundToInt().coerceAtLeast(2) + 1
        val rows = ((bh - 24.0) / (if (isles) 19.0 else 26.0)).roundToInt().coerceAtLeast(2) + 1
        val cells = (0 until cols * rows).map { c -> c % cols to c / cols }
        val row = rnd.nextInt(rows)
        val at = LinkedHashMap<Pair<Int, Int>, Int>()
        for (c in listOf(0 to row) + (cells - (0 to row)).shuffled(rnd)) {
          if (c != 0 to row && (rnd.unit() < (if (isles) 0.12 else 0.1) || at.size >= FIRST_WING)) continue
          val x = 11.0 + (c.first + 0.5 * (c.second % 2) * 0.6) * (bw - 26.0) / (cols - 1)
          val y = 12.0 + c.second * (bh - 26.0) / (rows - 1)
          at[c] = hollow(x + jitter(4.5), y + jitter(5.0), if (isles) 3.6 + rnd.unit() * 1.6 else 4.6 + rnd.unit() * 3.0)
        }
        // A random spanning tree over what is left, then a few loops.
        val near = at.entries.flatMap { (c, i) -> listOf(1 to 0, 0 to 1, 1 to 1, 1 to -1).mapNotNull { (dx, dy) -> at[c.first + dx to c.second + dy]?.let { i to it } } }
          // Each is weighed once, before the sort: a comparator that drew would draw as often as the platform's sort happened to ask.
          .map { it to hollows[it.first].at.dist(hollows[it.second].at) * (0.6 + rnd.unit() * 0.8) }.sortedBy { it.second }.map { it.first }
        val group = IntArray(hollows.size) { it }
        fun root(i: Int): Int { var r = i; while (group[r] != r) r = group[r]; return r }
        for ((a, b) in near) {
          if (root(a) != root(b)) { group[root(a)] = root(b); join(a, b) }
          else if (rnd.unit() < (if (isles) 0.3 else 0.14)) join(a, b)
        }
        // Whatever the gaps cut off joins its nearest neighbour.
        for (i in hollows.indices) if (root(i) != root(0)) {
          val b = hollows.indices.filter { root(it) == root(0) }.minBy { hollows[it].at.dist(hollows[i].at) }
          group[root(i)] = root(b)
          join(i, b)
        }
        isle = hollows.indices.drop(1).minWith(compareBy({ i -> links.count { it.first == i || it.second == i } }, { -hollows[it].at.dist(hollows[0].at) }))
      }
      VisionShape.SPIRAL -> {
        val way = if (rnd.nextBoolean()) 1.0 else -1.0
        val start = PI + jitter(0.5)
        val n = 11
        for (i in 0 until n) {
          val t = i / n.toDouble()
          val a = start + way * t * 1.75 * 6.2832
          val r = 1.0 - t * 0.86
          hollow(bw / 2.0 + cos(a) * bw * 0.40 * r + jitter(2.0), bh / 2.0 + sin(a) * bh * 0.40 * r + jitter(2.0), 3.6 + rnd.unit() * 2.0)
        }
        isle = hollow(bw / 2.0 + jitter(3.0), bh / 2.0 + jitter(3.0), 6.4)
        for (i in 0 until n) join(i, i + 1)
        spur(2, 13.0); spur(4, 12.0)
      }
    }
    // The other wings: a string of hollows down each one's length, first to one side and then the other, with a loop where there is room for one.
    val chains = mutableListOf<List<Int>>()
    for (k in 1 until wings.size) {
      wing = k
      val b = wings[k]
      val tall = b.h > b.w
      val long = if (tall) b.h else b.w
      val wide = if (tall) b.w else b.h
      val n = ((long - 22.0) / 21.0).roundToInt().coerceIn(2, 5) + 1
      val lean = if (rnd.nextBoolean()) 1.0 else -1.0
      val chain = List(n) { i ->
        val along = 11.0 + i * (long - 22.0) / (n - 1) + jitter(2.5)
        val across = wide / 2.0 + lean * (if (i % 2 == 0) 1.0 else -1.0) * (wide / 2.0 - 11.0) * (0.45 + rnd.unit() * 0.4)
        if (tall) hollow(across, along) else hollow(along, across)
      }
      for (i in 1 until n) join(chain[i - 1], chain[i])
      if (n > 3) (rnd.nextInt(n - 2)).let { join(chain[it], chain[it + 2]) }
      chains += chain
    }
    // One bridge from each wing to the next, where they lie nearest; never from the entrance, or the hall a pad leads out to.
    val bridges = mutableListOf<Pair<Int, Int>>()
    for (k in 1 until wings.size) {
      val from = hollows.indices.filter { wingOf[it] == k - 1 && it != 0 && it != isle }
      bridges += from.flatMap { a -> chains[k - 1].map { a to it } }.minBy { (a, b) -> hollows[a].at.dist(hollows[b].at) }
    }
    // The Guardian's hall is the end of the last wing farther from its bridge.
    val landing = bridges.last().second
    val arena = listOf(chains.last().first(), chains.last().last()).maxBy { hollows[it].at.dist(hollows[landing].at) }
    wings.last().let { b ->
      val at = hollows[arena].at
      hollows[arena] = Hollow(Pt(at.x.coerceIn(b.x + 13.0, b.right - 13.0), at.y.coerceIn(b.y + 13.0, b.bottom - 13.0)), HALL * (0.95 + rnd.unit() * 0.15), HALL)
    }
    val flipX = rnd.nextBoolean()
    val flipY = rnd.nextBoolean()
    if (flipX || flipY) for (i in hollows.indices) hollows[i] = hollows[i].let { o -> Hollow(Pt(if (flipX) W - o.at.x else o.at.x, if (flipY) H - o.at.y else o.at.y), o.rx, o.ry) }
    val lands = wings.map { b -> (if (flipX) W - b.right else b.x).let { x -> (if (flipY) H - b.bottom else b.y).let { y -> Area(grid(x), grid(y), grid(x + b.w), grid(y + b.h)) } } }
    val paths = links.map { (a, b) -> meander(rnd, hollows[a].at, hollows[b].at, lands[wingOf[a]]) } + bridges.map { (a, b) -> bridge(rnd, hollows[a].at, hollows[b].at) }
    val map = wear(rnd, originX, W, H, MARGIN, hollows, paths, entrance = 0, arena = arena, pillars = true)
    return map.withWings(lands.map { Area(originX + it.left, it.top, originX + it.right, it.bottom) }, pads(map, hollows, wingOf, bridges, isle, arena))
  }

  /** The most hollows a first wing of caverns has, so that the packs reach the others. */
  private const val FIRST_WING = 12

  /** Two pads for every bridge, each as deep in its own wing as may be, and two for the blind end [isle], whose other lies in the second wing. */
  private fun pads(m: OrganicMap, hollows: List<Hollow>, wingOf: List<Int>, bridges: List<Pair<Int, Int>>, isle: Int, arena: Int): List<WaystonePad> {
    val taken = mutableListOf<Pt>()
    fun out(v: Pt) = Pt(m.originX + v.x, v.y)
    fun Vec2.pt() = Pt(x.toDouble(), y.toDouble())
    val entrance = m.entrance.pt()
    val hall = m.arena.pt()
    val nooks = m.nooks.map { it.pt() }
    /** Open ground in or by hollow [i], a step off its middle, where a pack may camp. */
    fun stand(i: Int): Pt? {
      val c = out(hollows[i].at)
      return (0 until 160).map { k -> c + Pt.fromAngle(k * 2.4, 1.8 + 0.045 * k) }.map { Pt(floor(it.x) + 0.5, floor(it.y) + 0.5) }.firstOrNull { p ->
        (-1..1).all { dy -> (-1..1).all { dx -> m.isFloor(floor(p.x).toInt() + dx, floor(p.y).toInt() + dy) } } && nooks.none { it.dist(p) < 1.9 } &&
          p.dist(entrance) > 6.0 && p.dist(hall) > HALL + 4.0 && taken.none { it.dist(p) < 6.0 }
      }
    }
    fun best(wing: Int, from: Int, not: Set<Int>): Pt? =
      hollows.indices.filter { wingOf[it] == wing && it != arena && it !in not }.sortedByDescending { hollows[it].at.dist(hollows[from].at) }.firstNotNullOfOrNull(::stand)?.also { taken += it }
    val out = mutableListOf<WaystonePad>()
    // The first wing's own pad stands near the way in: whoever knows the place need not walk all of it again.
    for ((k, bridge) in bridges.withIndex()) {
      val a = (if (k == 0) best(0, bridge.first, setOf(0, isle)) else best(k, bridge.first, emptySet())) ?: continue
      val b = best(k + 1, bridge.second, emptySet()) ?: continue
      out += WaystonePad.pair(world(a), world(b), "${'A' + k}")
    }
    val a = stand(isle)?.also { taken += it }
    val b = a?.let { best(1, bridges[0].second, emptySet()) }
    if (a != null && b != null) out += WaystonePad.pair(world(a), world(b), "${'A' + bridges.size}")
    return out
  }

  /** Session 99: the bare neck of land between two wings: as narrow as a walkway gets, and all but straight. */
  private fun bridge(rnd: Random, a: Pt, b: Pt): List<Step> {
    val len = a.dist(b)
    val side = Pt(-(b.y - a.y), b.x - a.x) * (1.0 / len.coerceAtLeast(1.0))
    val sway = (if (rnd.nextBoolean()) 1.0 else -1.0) * (0.8 + rnd.unit() * 0.8)
    val n = (len * 2.0).toInt().coerceAtLeast(2)
    return List(n + 1) { i -> (i / n.toDouble()).let { t -> Step(a + (b - a) * t + side * (sway * sin(t * 6.2832)), MIN_HALF) } }
  }

  // =====================================================================================
  // Rifts
  // =====================================================================================

  /** A Rift's chambers and corridors ([RiftGen], still random every time), worn natural: its chambers turn to hollows and its L corridors to bends. */
  fun rift(layout: RiftLayout, seed: Long, originX: Int, w: Int, h: Int): OrganicMap {
    val rnd = Random(seed * 31L + 17L)
    fun local(x: Double, y: Double) = Pt(x - originX, y)
    val hollows = layout.chambers.map { r -> Hollow(local((r[0] + r[2]) / 2.0, (r[1] + r[3]) / 2.0), (r[2] - r[0]) / 2.0 + 1.0, (r[3] - r[1]) / 2.0 + 1.0) }
    val paths = layout.corridors.chunked(2).map { (across, down) ->
      val half = (across[3] - across[1]) / 2.0
      val ay = (across[1] + across[3]) / 2.0
      val bx = (down[0] + down[2]) / 2.0
      // The corner is where the two legs meet; the ends are the legs' other ends.
      val ax = if (abs(across[0] + half - bx) > abs(across[2] - half - bx)) across[0] + half else across[2] - half
      val by = if (abs(down[1] + half - ay) > abs(down[3] - half - ay)) down[1] + half else down[3] - half
      bend(rnd, local(ax, ay), local(bx, ay), local(bx, by), half.coerceIn(1.6, 2.4))
    }
    return wear(rnd, originX, w, h, 1, hollows, paths, entrance = 0, arena = hollows.lastIndex, pillars = false)
  }

  // =====================================================================================
  // The wearing
  // =====================================================================================

  private class Step(val at: Pt, val half: Double)

  /** A walkway from [a] to [b]: a bow to one side, a slower sway on top, its width swelling and pinching. */
  private fun meander(rnd: Random, a: Pt, b: Pt, land: Area): List<Step> {
    val len = a.dist(b)
    val side = Pt(-(b.y - a.y), b.x - a.x) * (1.0 / len.coerceAtLeast(1.0))
    val bow = (if (rnd.nextBoolean()) 1.0 else -1.0) * len * (0.10 + rnd.unit() * 0.16)
    val sway = 0.9 + rnd.unit() * 1.5
    val waves = (len / 13.0).coerceAtLeast(1.0)
    val phase = rnd.unit() * 6.2832
    val swell = rnd.unit() * 6.2832
    val n = (len * 2.0).toInt().coerceAtLeast(2)
    return List(n + 1) { i ->
      val t = i / n.toDouble()
      val arch = 4.0 * t * (1.0 - t)
      val p = a + (b - a) * t + side * (bow * arch + sway * sin(phase + t * waves * 6.2832) * arch.coerceAtMost(1.0))
      val k = 0.5 + 0.5 * sin(swell + t * waves * 4.1)
      Step(Pt(p.x.coerceIn(land.left + 6.0, land.right - 6.0), p.y.coerceIn(land.top + 6.0, land.bottom - 6.0)), MIN_HALF + (MAX_HALF - MIN_HALF) * k * k)
    }
  }

  /** The bend from [a] round [corner] to [b]. */
  private fun bend(rnd: Random, a: Pt, corner: Pt, b: Pt, half: Double): List<Step> {
    val n = ((a.dist(corner) + corner.dist(b)) * 2.0).toInt().coerceAtLeast(2)
    val phase = rnd.unit() * 6.2832
    return List(n + 1) { i ->
      val t = i / n.toDouble()
      val p = a * ((1.0 - t) * (1.0 - t)) + corner * (2.0 * t * (1.0 - t)) + b * (t * t)
      Step(p, half + 0.35 * sin(phase + t * 9.0))
    }
  }

  private fun wear(
    rnd: Random, originX: Int, w: Int, h: Int, margin: Int, hollows: List<Hollow>, paths: List<List<Step>>, entrance: Int, arena: Int, pillars: Boolean,
  ): OrganicMap {
    val salt = rnd.nextInt()
    val floor = BooleanArray(w * h)
    /** Never closed again: the middle of every walkway and hollow. */
    val core = BooleanArray(w * h)
    // A hollow pressed against the map's edge ends in a wavering wall, not one cut along a ruler.
    fun edge(k: Int, side: Int): Int = if (pillars) margin + (noise(k * 0.21, side * 9.7, salt + 31) * 2.9).toInt() else margin
    fun inside(x: Int, y: Int) = x >= edge(y, 0) && y >= edge(x, 1) && x < w - edge(y, 2) && y < h - edge(x, 3)
    fun disc(at: Pt, r: Double, mark: (Int) -> Unit) {
      for (y in floor(at.y - r).toInt()..floor(at.y + r).toInt()) for (x in floor(at.x - r).toInt()..floor(at.x + r).toInt()) {
        val dx = x + 0.5 - at.x
        val dy = y + 0.5 - at.y
        if (inside(x, y) && dx * dx + dy * dy <= r * r) mark(y * w + x)
      }
    }
    for ((i, o) in hollows.withIndex()) {
      val calm = i == arena && pillars
      val reach = maxOf(o.rx, o.ry) * 1.4
      for (y in floor(o.at.y - reach).toInt()..floor(o.at.y + reach).toInt()) for (x in floor(o.at.x - reach).toInt()..floor(o.at.x + reach).toInt()) {
        if (!inside(x, y)) continue
        val dx = (x + 0.5 - o.at.x) / o.rx
        val dy = (y + 0.5 - o.at.y) / o.ry
        val d2 = dx * dx + dy * dy
        val rough = noise(x * 0.24, y * 0.24, salt) + 0.5 * noise(x * 0.55, y * 0.55, salt + 7) // 0..1.5
        val edge = if (calm) 0.94 + 0.16 * rough else 0.72 + 0.42 * rough
        if (d2 <= edge * edge) floor[y * w + x] = true
        if (d2 <= (if (calm) 0.8 else 0.4)) { floor[y * w + x] = true; core[y * w + x] = true }
      }
    }
    for (p in paths) for (s in p) {
      disc(s.at, s.half) { floor[it] = true }
      disc(s.at, 1.6) { floor[it] = true; core[it] = true }
    }
    // Crumble the edges, then let the automaton settle them.
    val crumbled = floor.copyOf()
    for (y in margin until h - margin) for (x in margin until w - margin) {
      val i = y * w + x
      if (floor[i] || (around(floor, w, h, x, y) == 0 && (x < 2 || !floor[i - 2]) && (x + 2 >= w || !floor[i + 2]))) continue
      if (rnd.unit() < 0.40) crumbled[i] = true
    }
    crumbled.copyInto(floor)
    repeat(3) {
      val was = floor.copyOf()
      for (y in margin until h - margin) for (x in margin until w - margin) {
        val i = y * w + x
        val n = around(was, w, h, x, y)
        floor[i] = core[i] || (if (was[i]) n >= 4 else n >= 5)
      }
    }
    tidy(floor, core, w, h, margin)

    val start = hollows[entrance].at
    val goal = hollows[arena].at
    // Stone islands, each only if everything can still be walked round it.
    if (pillars) for ((i, o) in hollows.withIndex()) {
      if (i == arena || i == entrance || o.ry < 4.4) continue
      repeat(if (o.ry > 5.6) 2 else 1) {
        val at = o.at + Pt.fromAngle(rnd.unit() * 6.2832, o.ry * rnd.unit() * 0.4)
        val r = 1.15 + rnd.unit() * 0.8
        val was = floor.copyOf()
        disc(at, r) { floor[it] = false }
        tidy(floor, null, w, h, margin)
        if (!wide(floor, w, h, start, hollows.map { it.at }.filterIndexed { k, _ -> k != i } )) was.copyInto(floor)
      }
    }
    // Only what the hero can reach is floor; specks of rock go.
    val reached = flood(floor, w, h, start)
    for (i in floor.indices) floor[i] = floor[i] && reached[i]
    drops(floor, w, h, margin)
    tidy(floor, null, w, h, margin)
    repeat(3) { weather(rnd, floor, w, h, margin); tidy(floor, null, w, h, margin) }

    val bevels = Array(w * h) { i ->
      val x = i % w
      val y = i / w
      if (!floor[i]) Bevel.NONE else {
        fun rock(dx: Int, dy: Int) = !(x + dx in 0 until w && y + dy in 0 until h && floor[(y + dy) * w + x + dx])
        Bevel.entries.firstOrNull { b ->
          b != Bevel.NONE && rock(b.rockX, 0) && rock(0, b.rockY) && !rock(-b.rockX, 0) && !rock(0, -b.rockY) && !rock(-b.rockX, -b.rockY)
        } ?: Bevel.NONE
      }
    }
    val clear = clearance(floor, w, h)
    fun out(x: Int, y: Int) = Pt(originX + x + 0.5, y + 0.5)
    fun out(v: Pt) = Pt(originX + v.x, v.y)

    val spots = floor.indices.filter { floor[it] }.shuffled(rnd)
    val camps = mutableListOf<Pt>()
    // Hollows first, then wherever the walkways leave room.
    val open = hollows.filterIndexed { i, _ -> i != entrance && i != arena }.map { floor(it.at.y).toInt() * w + floor(it.at.x).toInt() }.filter { floor[it] }
    for (i in open + spots) {
      if (camps.size >= MAX_CAMPS) break
      if (clear[i] < 2) continue
      val p = out(i % w, i / w)
      if (p.dist(out(start)) < QUIET || p.dist(out(goal)) < HALL + 5.0 || camps.any { it.dist(p) < CAMP_GAP }) continue
      camps += p
    }
    val nooks = mutableListOf<Pt>()
    if (pillars) for (i in spots) {
      if (nooks.size >= 46) break
      if (clear[i] != 1 || core[i] || bevels[i] != Bevel.NONE) continue
      val p = out(i % w, i / w)
      if (p.dist(out(start)) < 5.0 || p.dist(out(goal)) < HALL - 1.5 || nooks.any { it.dist(p) < 3.4 }) continue
      nooks += p
    }
    val scatter = mutableListOf<Scatter>()
    for (i in floor.indices) {
      if (!floor[i]) continue
      val edge = clear[i]
      if (rnd.unit() >= (if (edge == 1) 0.62 else if (edge == 2) 0.26 else 0.07)) continue
      val roll = rnd.unit()
      val kind = if (edge >= 3) (if (roll < 0.6) ScatterKind.CRACK else ScatterKind.PEBBLES)
      else if (roll < 0.36) ScatterKind.MOSS else if (roll < 0.58) ScatterKind.PEBBLES else if (roll < 0.74) ScatterKind.ROOTS else if (roll < 0.88) ScatterKind.CRACK else ScatterKind.ACCENT
      scatter += Scatter(world(out(i % w, i / w) + Pt(rnd.unit() - 0.5, rnd.unit() - 0.5) * 0.6), kind, rnd.nextInt(4), grid(0.75 + rnd.unit() * 0.55))
    }
    return OrganicMap(originX, w, h, floor, bevels, world(out(start)), world(out(goal)), ARENA_RADIUS, camps.map(::world), nooks.map(::world), scatter, paths.map { p -> p.filterIndexed { i, _ -> i % 3 == 0 || i == p.lastIndex }.map { world(out(it.at)) } })
  }

  /** How many of the 8 tiles round ([x], [y]) are floor. */
  private fun around(f: BooleanArray, w: Int, h: Int, x: Int, y: Int): Int {
    var n = 0
    for (dy in -1..1) for (dx in -1..1) if ((dx != 0 || dy != 0) && x + dx in 0 until w && y + dy in 0 until h && f[(y + dy) * w + x + dx]) n++
    return n
  }

  /** Wherever a wall runs straight for over [STRAIGHT] tiles, a shallow bay is worn into the middle of it. Only ever adds floor. */
  private fun weather(rnd: Random, f: BooleanArray, w: Int, h: Int, margin: Int) {
    for (level in listOf(true, false)) for (side in intArrayOf(-1, 1)) for (b in margin + 1 until (if (level) h else w) - margin - 1) {
      val along = if (level) w else h
      fun tile(a: Int, c: Int) = if (level) c * w + a else a * w + c
      var run = 0
      for (a in margin..along - margin) {
        if (a < along - margin && f[tile(a, b)] && !f[tile(a, b + side)]) { run++; continue }
        if (run > STRAIGHT) {
          val bay = 3 + rnd.nextInt(3)
          val from = a - run / 2 - bay / 2 + rnd.nextInt(3) - 1
          for (k in from until from + bay) f[tile(k, b + side)] = true
        }
        run = 0
      }
    }
  }

  /** No wall one tile thick, no slot one tile wide, and no two hollows touching only at a corner. */
  private fun tidy(f: BooleanArray, core: BooleanArray?, w: Int, h: Int, margin: Int) {
    repeat(8) {
      var changed = false
      for (y in margin until h - margin) for (x in margin until w - margin) {
        val i = y * w + x
        val thinWall = !f[i] && ((f[i - 1] && f[i + 1]) || (f[i - w] && f[i + w]))
        val slot = f[i] && core?.get(i) != true && ((!f[i - 1] && !f[i + 1]) || (!f[i - w] && !f[i + w]))
        if (thinWall || slot) { f[i] = !f[i]; changed = true }
      }
      for (y in margin until h - margin - 1) for (x in margin until w - margin - 1) {
        val i = y * w + x
        if (f[i] && f[i + w + 1] && !f[i + 1] && !f[i + w]) { f[i + 1] = true; changed = true }
        if (!f[i] && !f[i + w + 1] && f[i + 1] && f[i + w]) { f[i] = true; changed = true }
      }
      if (!changed) return
    }
  }

  private fun flood(f: BooleanArray, w: Int, h: Int, from: Pt): BooleanArray {
    val seen = BooleanArray(w * h)
    val first = floor(from.y).toInt() * w + floor(from.x).toInt()
    if (!f[first]) return seen
    val queue = ArrayDeque(listOf(first))
    seen[first] = true
    while (queue.isNotEmpty()) {
      val t = queue.removeFirst()
      for (n in intArrayOf(t - 1, t + 1, t - w, t + w)) if (n in f.indices && f[n] && !seen[n]) { seen[n] = true; queue += n }
    }
    return seen
  }

  /** Can something 3 tiles across get from [from] to within a step of every one of [to]? */
  private fun wide(f: BooleanArray, w: Int, h: Int, from: Pt, to: List<Pt>): Boolean {
    val roomy = BooleanArray(w * h) { f[it] && around(f, w, h, it % w, it / w) == 8 }
    val seen = flood(roomy, w, h, from)
    return to.all { t ->
      val x = floor(t.x).toInt()
      val y = floor(t.y).toInt()
      (-1..1).any { dy -> (-1..1).any { dx -> seen[(y + dy) * w + x + dx] } }
    }
  }

  /** Rock islands under 4 tiles vanish. */
  private fun drops(f: BooleanArray, w: Int, h: Int, margin: Int) {
    val seen = BooleanArray(w * h)
    for (y in margin until h - margin) for (x in margin until w - margin) {
      val i = y * w + x
      if (f[i] || seen[i]) continue
      val blob = mutableListOf(i)
      seen[i] = true
      var k = 0
      while (k < blob.size) {
        val t = blob[k++]
        for (n in intArrayOf(t - 1, t + 1, t - w, t + w)) if (n in f.indices && !f[n] && !seen[n]) { seen[n] = true; blob += n }
      }
      if (blob.size < 4) blob.forEach { f[it] = true }
    }
  }

  /** Tiles to the nearest rock, counted 8 ways (rock 0, a tile beside it 1), up to 4. */
  private fun clearance(f: BooleanArray, w: Int, h: Int): IntArray {
    val d = IntArray(w * h) { if (f[it]) 4 else 0 }
    for (step in 1..3) for (y in 1 until h - 1) for (x in 1 until w - 1) {
      val i = y * w + x
      if (d[i] != 4) continue
      if ((-1..1).any { dy -> (-1..1).any { dx -> d[i + dy * w + dx] == step - 1 } }) d[i] = step
    }
    return d
  }

  /** Smooth value noise, 0..1. */
  private fun noise(x: Double, y: Double, salt: Int): Double {
    val ix = floor(x).toInt()
    val iy = floor(y).toInt()
    val fx = (x - ix).let { it * it * (3.0 - 2.0 * it) }
    val fy = (y - iy).let { it * it * (3.0 - 2.0 * it) }
    fun at(a: Int, b: Int) = (Atmosphere.hash(a + salt % 9973, b - salt % 7919) and 0xFFFF) / 65535.0
    val top = at(ix, iy) + (at(ix + 1, iy) - at(ix, iy)) * fx
    val low = at(ix, iy + 1) + (at(ix + 1, iy + 1) - at(ix, iy + 1)) * fx
    return top + (low - top) * fy
  }
}
