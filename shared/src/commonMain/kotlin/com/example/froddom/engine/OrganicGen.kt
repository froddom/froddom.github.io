package com.example.froddom.engine

import com.example.froddom.domain.VisionShape
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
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
 * Every step keeps the walkways' own core open, so entrance, hollows and arena always join, by ground at least 3 tiles across.
 */
object OrganicGen {
  /** Session 99: 40% wider and taller than Session 74's 104 × 92, for more than one wing of land. */
  const val W = 146
  const val H = 128
  const val ARENA_RADIUS = 8.5f
  /** Rock left round the box's edge. */
  private const val MARGIN = 3
  private const val STRAIGHT = 9
  /** Half a walkway's width at its narrowest and widest. */
  const val MIN_HALF = 1.7f
  const val MAX_HALF = 2.9f
  /** Never closer to the entrance than this do packs camp. */
  const val QUIET = 13f
  const val CAMP_GAP = 8.5f
  const val MAX_CAMPS = 20

  private class Hollow(val at: Vec2, val rx: Float, val ry: Float = rx)

  // =====================================================================================
  // Visions
  // =====================================================================================

  /** Session 99: rock, water or nothing at all, never less than this many tiles of it, between one wing of a Vision and the next. */
  private const val SEA = 9f

  private class Wing(val x: Float, val y: Float, val w: Float, val h: Float) {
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
    val wings = mutableListOf(if (beside) Wing(0f, 0f, 88f, H.toFloat()) else Wing(0f, 0f, W.toFloat(), 76f))
    if (beside) wings[0].right.plus(SEA).let { x ->
      val half = (H - SEA) / 2f
      if (three) { wings += Wing(x, 0f, W - x, half); wings += Wing(x, half + SEA, W - x, half) } else wings += Wing(x, 0f, W - x, H.toFloat())
    } else wings[0].bottom.plus(SEA).let { y ->
      val half = (W - SEA) / 2f
      if (three) { wings += Wing(0f, y, half, H - y); wings += Wing(half + SEA, y, half, H - y) } else wings += Wing(0f, y, W.toFloat(), H - y)
    }
    val hollows = mutableListOf<Hollow>()
    val wingOf = mutableListOf<Int>()
    val links = mutableListOf<Pair<Int, Int>>()
    var wing = 0
    /** A hollow at ([x], [y]) of the wing being laid out. */
    fun hollow(x: Float, y: Float, r: Float = 4.2f + rnd.nextFloat() * 2.6f): Int = wings[wing].let { b ->
      val room = maxOf(10.5f, r * 1.32f)
      hollows += Hollow(Vec2(b.x + x.coerceIn(room, b.w - room), b.y + y.coerceIn(room, b.h - room)), r * (0.9f + rnd.nextFloat() * 0.35f), r)
      wingOf += wing
      hollows.lastIndex
    }
    fun jitter(n: Float) = (rnd.nextFloat() * 2f - 1f) * n
    fun join(a: Int, b: Int) { if (a != b && (a to b) !in links && (b to a) !in links) links += a to b }
    /** A blind branch off hollow [from]. */
    fun spur(from: Int, len: Float): Int {
      val b = wings[wing]
      val a = hollows[from].at - Vec2(b.x, b.y)
      val tries = List(14) { a + Vec2.fromAngle(rnd.nextFloat() * 6.2832f, len) }
      val to = tries.maxBy { t -> hollows.minOf { (it.at - Vec2(b.x, b.y)).dist(t) } - (if (t.x < 11f || t.y < 10f || t.x > b.w - 11f || t.y > b.h - 10f) 30f else 0f) }
      return hollow(to.x, to.y, 3.4f + rnd.nextFloat() * 1.6f).also { join(from, it) }
    }
    val bw = wings[0].w
    val bh = wings[0].h
    /** The blind end a pad leads out to. */
    val isle: Int
    when (shape) {
      VisionShape.WINDING -> {
        val phase = rnd.nextFloat() * 6.2832f
        val turns = 1.3f + rnd.nextFloat() * 0.6f
        val n = 8
        for (i in 0 until n) hollow(10f + i * (bw - 24f) / n + jitter(2f), bh / 2f + (bh * 0.33f) * sin(phase + i * turns * 6.2832f / n) + jitter(4f))
        hollow(bw - 14f, bh / 2f + jitter(bh * 0.26f), 6.6f)
        for (i in 0 until n) join(i, i + 1)
        val k = 1 + rnd.nextInt(3)
        join(k, k + 2 + rnd.nextInt(2))
        isle = spur(3 + rnd.nextInt(2), 19f); spur(5 + rnd.nextInt(2), 17f)
      }
      VisionShape.RING -> {
        val n = 9
        val turn = PI.toFloat() + jitter(0.4f)
        for (i in 0 until n) (turn + i * 6.2832f / n + jitter(0.13f)).let { a -> hollow(bw / 2f + cos(a) * bw * (0.39f + jitter(0.03f)), bh / 2f + sin(a) * bh * (0.38f + jitter(0.03f))) }
        for (i in 0 until n) join(i, (i + 1) % n)
        links.removeAt(1 + rnd.nextInt(2)) // one gap in the ring, near the entrance: a horseshoe on one side
        isle = hollow(bw / 2f + jitter(4f), bh / 2f + jitter(4f), 6.8f)
        join(n / 2 + rnd.nextInt(2), isle)
        spur(2, 14f); spur(n - 2, 13f)
      }
      VisionShape.FORK -> {
        val y0 = bh / 2f + jitter(12f)
        val stride = (bw - 38f) / 4f
        hollow(11f, y0)
        val split = hollow(25f + jitter(2f), y0 + jitter(6f), 6f)
        join(0, split)
        val meet = hollow(bw - 14f, bh / 2f + jitter(bh * 0.2f), 6.6f)
        val rows = listOf(0.15f, 0.5f, 0.84f).shuffled(rnd)
        val ends = rows.mapIndexed { r, row ->
          var last = split
          val steps = if (r == 2) 2 else 3
          for (s in 1..steps) {
            val h = hollow(25f + s * stride + jitter(3f), bh * row + jitter(5f))
            join(last, h)
            last = h
          }
          last
        }
        join(ends[0], meet); join(ends[1], meet) // the third road ends blind
        join(ends[2], ends[rnd.nextInt(2)] - 1)
        isle = ends[2]
        spur(ends[0] - 1, 14f)
      }
      VisionShape.CAVERNS, VisionShape.ISLES -> {
        val isles = shape == VisionShape.ISLES
        val cols = ((bw - 26f) / (if (isles) 19f else 26f)).roundToInt().coerceAtLeast(2) + 1
        val rows = ((bh - 24f) / (if (isles) 19f else 26f)).roundToInt().coerceAtLeast(2) + 1
        val cells = (0 until cols * rows).map { c -> c % cols to c / cols }
        val row = rnd.nextInt(rows)
        val at = LinkedHashMap<Pair<Int, Int>, Int>()
        for (c in listOf(0 to row) + (cells - (0 to row)).shuffled(rnd)) {
          if (c != 0 to row && (rnd.nextFloat() < (if (isles) 0.12f else 0.1f) || at.size >= FIRST_WING)) continue
          val x = 11f + (c.first + 0.5f * (c.second % 2) * 0.6f) * (bw - 26f) / (cols - 1)
          val y = 12f + c.second * (bh - 26f) / (rows - 1)
          at[c] = hollow(x + jitter(4.5f), y + jitter(5f), if (isles) 3.6f + rnd.nextFloat() * 1.6f else 4.6f + rnd.nextFloat() * 3f)
        }
        // A random spanning tree over what is left, then a few loops.
        val near = at.entries.flatMap { (c, i) -> listOf(1 to 0, 0 to 1, 1 to 1, 1 to -1).mapNotNull { (dx, dy) -> at[c.first + dx to c.second + dy]?.let { i to it } } }
          .sortedBy { (a, b) -> hollows[a].at.dist(hollows[b].at) * (0.6f + rnd.nextFloat() * 0.8f) }
        val group = IntArray(hollows.size) { it }
        fun root(i: Int): Int { var r = i; while (group[r] != r) r = group[r]; return r }
        for ((a, b) in near) {
          if (root(a) != root(b)) { group[root(a)] = root(b); join(a, b) }
          else if (rnd.nextFloat() < (if (isles) 0.3f else 0.14f)) join(a, b)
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
        val way = if (rnd.nextBoolean()) 1f else -1f
        val start = PI.toFloat() + jitter(0.5f)
        val n = 11
        for (i in 0 until n) {
          val t = i / n.toFloat()
          val a = start + way * t * 1.75f * 6.2832f
          val r = 1f - t * 0.86f
          hollow(bw / 2f + cos(a) * bw * 0.40f * r + jitter(2f), bh / 2f + sin(a) * bh * 0.40f * r + jitter(2f), 3.6f + rnd.nextFloat() * 2f)
        }
        isle = hollow(bw / 2f + jitter(3f), bh / 2f + jitter(3f), 6.4f)
        for (i in 0 until n) join(i, i + 1)
        spur(2, 13f); spur(4, 12f)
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
      val n = ((long - 22f) / 21f).roundToInt().coerceIn(2, 5) + 1
      val lean = if (rnd.nextBoolean()) 1f else -1f
      val chain = List(n) { i ->
        val along = 11f + i * (long - 22f) / (n - 1) + jitter(2.5f)
        val across = wide / 2f + lean * (if (i % 2 == 0) 1f else -1f) * (wide / 2f - 11f) * (0.45f + rnd.nextFloat() * 0.4f)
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
      hollows[arena] = Hollow(Vec2(at.x.coerceIn(b.x + 13f, b.right - 13f), at.y.coerceIn(b.y + 13f, b.bottom - 13f)), ARENA_RADIUS * (0.95f + rnd.nextFloat() * 0.15f), ARENA_RADIUS)
    }
    val flipX = rnd.nextBoolean()
    val flipY = rnd.nextBoolean()
    if (flipX || flipY) for (i in hollows.indices) hollows[i] = hollows[i].let { o -> Hollow(Vec2(if (flipX) W - o.at.x else o.at.x, if (flipY) H - o.at.y else o.at.y), o.rx, o.ry) }
    val lands = wings.map { b -> (if (flipX) W - b.right else b.x).let { x -> (if (flipY) H - b.bottom else b.y).let { y -> Area(x, y, x + b.w, y + b.h) } } }
    val paths = links.map { (a, b) -> meander(rnd, hollows[a].at, hollows[b].at, lands[wingOf[a]]) } + bridges.map { (a, b) -> bridge(rnd, hollows[a].at, hollows[b].at) }
    val map = wear(rnd, originX, W, H, MARGIN, hollows, paths, entrance = 0, arena = arena, pillars = true)
    return map.withWings(lands.map { Area(originX + it.left, it.top, originX + it.right, it.bottom) }, pads(map, hollows, wingOf, bridges, isle, arena))
  }

  /** The most hollows a first wing of caverns has, so that the packs reach the others. */
  private const val FIRST_WING = 12

  /** Two pads for every bridge, each as deep in its own wing as may be, and two for the blind end [isle], whose other lies in the second wing. */
  private fun pads(m: OrganicMap, hollows: List<Hollow>, wingOf: List<Int>, bridges: List<Pair<Int, Int>>, isle: Int, arena: Int): List<WaystonePad> {
    val taken = mutableListOf<Vec2>()
    fun out(v: Vec2) = Vec2(m.originX + v.x, v.y)
    /** Open ground in or by hollow [i], a step off its middle, where a pack may camp. */
    fun stand(i: Int): Vec2? {
      val c = out(hollows[i].at)
      return (0 until 160).map { k -> c + Vec2.fromAngle(k * 2.4f, 1.8f + 0.045f * k) }.map { Vec2(floor(it.x) + 0.5f, floor(it.y) + 0.5f) }.firstOrNull { p ->
        (-1..1).all { dy -> (-1..1).all { dx -> m.isFloor(floor(p.x).toInt() + dx, floor(p.y).toInt() + dy) } } && m.nooks.none { it.dist(p) < 1.9f } &&
          p.dist(m.entrance) > 6f && p.dist(m.arena) > m.arenaRadius + 4f && taken.none { it.dist(p) < 6f }
      }
    }
    fun best(wing: Int, from: Int, not: Set<Int>): Vec2? =
      hollows.indices.filter { wingOf[it] == wing && it != arena && it !in not }.sortedByDescending { hollows[it].at.dist(hollows[from].at) }.firstNotNullOfOrNull(::stand)?.also { taken += it }
    val out = mutableListOf<WaystonePad>()
    // The first wing's own pad stands near the way in: whoever knows the place need not walk all of it again.
    for ((k, bridge) in bridges.withIndex()) {
      val a = (if (k == 0) best(0, bridge.first, setOf(0, isle)) else best(k, bridge.first, emptySet())) ?: continue
      val b = best(k + 1, bridge.second, emptySet()) ?: continue
      out += WaystonePad.pair(a, b, "${'A' + k}")
    }
    val a = stand(isle)?.also { taken += it }
    val b = a?.let { best(1, bridges[0].second, emptySet()) }
    if (a != null && b != null) out += WaystonePad.pair(a, b, "${'A' + bridges.size}")
    return out
  }

  /** Session 99: the bare neck of land between two wings: as narrow as a walkway gets, and all but straight. */
  private fun bridge(rnd: Random, a: Vec2, b: Vec2): List<Step> {
    val len = a.dist(b)
    val side = Vec2(-(b.y - a.y), b.x - a.x) * (1f / len.coerceAtLeast(1f))
    val sway = (if (rnd.nextBoolean()) 1f else -1f) * (0.8f + rnd.nextFloat() * 0.8f)
    val n = (len * 2f).toInt().coerceAtLeast(2)
    return List(n + 1) { i -> (i / n.toFloat()).let { t -> Step(a + (b - a) * t + side * (sway * sin(t * 6.2832f)), MIN_HALF) } }
  }

  // =====================================================================================
  // Rifts
  // =====================================================================================

  /** A Rift's chambers and corridors ([RiftGen], still random every time), worn natural: its chambers turn to hollows and its L corridors to bends. */
  fun rift(layout: RiftLayout, seed: Long, originX: Int, w: Int, h: Int): OrganicMap {
    val rnd = Random(seed * 31L + 17L)
    fun local(x: Float, y: Float) = Vec2(x - originX, y)
    val hollows = layout.chambers.map { r -> Hollow(local((r[0] + r[2]) / 2f, (r[1] + r[3]) / 2f), (r[2] - r[0]) / 2f + 1f, (r[3] - r[1]) / 2f + 1f) }
    val paths = layout.corridors.chunked(2).map { (across, down) ->
      val half = (across[3] - across[1]) / 2f
      val ay = (across[1] + across[3]) / 2f
      val bx = (down[0] + down[2]) / 2f
      // The corner is where the two legs meet; the ends are the legs' other ends.
      val ax = if (abs(across[0] + half - bx) > abs(across[2] - half - bx)) across[0] + half else across[2] - half
      val by = if (abs(down[1] + half - ay) > abs(down[3] - half - ay)) down[1] + half else down[3] - half
      bend(rnd, local(ax, ay), local(bx, ay), local(bx, by), half.coerceIn(1.6f, 2.4f))
    }
    return wear(rnd, originX, w, h, 1, hollows, paths, entrance = 0, arena = hollows.lastIndex, pillars = false)
  }

  // =====================================================================================
  // The wearing
  // =====================================================================================

  private class Step(val at: Vec2, val half: Float)

  /** A walkway from [a] to [b]: a bow to one side, a slower sway on top, its width swelling and pinching. */
  private fun meander(rnd: Random, a: Vec2, b: Vec2, land: Area): List<Step> {
    val len = a.dist(b)
    val side = Vec2(-(b.y - a.y), b.x - a.x) * (1f / len.coerceAtLeast(1f))
    val bow = (if (rnd.nextBoolean()) 1f else -1f) * len * (0.10f + rnd.nextFloat() * 0.16f)
    val sway = 0.9f + rnd.nextFloat() * 1.5f
    val waves = (len / 13f).coerceAtLeast(1f)
    val phase = rnd.nextFloat() * 6.2832f
    val swell = rnd.nextFloat() * 6.2832f
    val n = (len * 2f).toInt().coerceAtLeast(2)
    return List(n + 1) { i ->
      val t = i / n.toFloat()
      val arch = 4f * t * (1f - t)
      val p = a + (b - a) * t + side * (bow * arch + sway * sin(phase + t * waves * 6.2832f) * arch.coerceAtMost(1f))
      val k = 0.5f + 0.5f * sin(swell + t * waves * 4.1f)
      Step(Vec2(p.x.coerceIn(land.left + 6f, land.right - 6f), p.y.coerceIn(land.top + 6f, land.bottom - 6f)), MIN_HALF + (MAX_HALF - MIN_HALF) * k * k)
    }
  }

  /** The bend from [a] round [corner] to [b]. */
  private fun bend(rnd: Random, a: Vec2, corner: Vec2, b: Vec2, half: Float): List<Step> {
    val n = ((a.dist(corner) + corner.dist(b)) * 2f).toInt().coerceAtLeast(2)
    val phase = rnd.nextFloat() * 6.2832f
    return List(n + 1) { i ->
      val t = i / n.toFloat()
      val p = a * ((1f - t) * (1f - t)) + corner * (2f * t * (1f - t)) + b * (t * t)
      Step(p, half + 0.35f * sin(phase + t * 9f))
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
    fun edge(k: Int, side: Int): Int = if (pillars) margin + (noise(k * 0.21f, side * 9.7f, salt + 31) * 2.9f).toInt() else margin
    fun inside(x: Int, y: Int) = x >= edge(y, 0) && y >= edge(x, 1) && x < w - edge(y, 2) && y < h - edge(x, 3)
    fun disc(at: Vec2, r: Float, mark: (Int) -> Unit) {
      for (y in floor(at.y - r).toInt()..floor(at.y + r).toInt()) for (x in floor(at.x - r).toInt()..floor(at.x + r).toInt()) {
        val dx = x + 0.5f - at.x
        val dy = y + 0.5f - at.y
        if (inside(x, y) && dx * dx + dy * dy <= r * r) mark(y * w + x)
      }
    }
    for ((i, o) in hollows.withIndex()) {
      val calm = i == arena && pillars
      val reach = maxOf(o.rx, o.ry) * 1.4f
      for (y in floor(o.at.y - reach).toInt()..floor(o.at.y + reach).toInt()) for (x in floor(o.at.x - reach).toInt()..floor(o.at.x + reach).toInt()) {
        if (!inside(x, y)) continue
        val dx = (x + 0.5f - o.at.x) / o.rx
        val dy = (y + 0.5f - o.at.y) / o.ry
        val d2 = dx * dx + dy * dy
        val rough = noise(x * 0.24f, y * 0.24f, salt) + 0.5f * noise(x * 0.55f, y * 0.55f, salt + 7) // 0..1.5
        val edge = if (calm) 0.94f + 0.16f * rough else 0.72f + 0.42f * rough
        if (d2 <= edge * edge) floor[y * w + x] = true
        if (d2 <= (if (calm) 0.8f else 0.4f)) { floor[y * w + x] = true; core[y * w + x] = true }
      }
    }
    for (p in paths) for (s in p) {
      disc(s.at, s.half) { floor[it] = true }
      disc(s.at, 1.6f) { floor[it] = true; core[it] = true }
    }
    // Crumble the edges, then let the automaton settle them.
    val crumbled = floor.copyOf()
    for (y in margin until h - margin) for (x in margin until w - margin) {
      val i = y * w + x
      if (floor[i] || (around(floor, w, h, x, y) == 0 && (x < 2 || !floor[i - 2]) && (x + 2 >= w || !floor[i + 2]))) continue
      if (rnd.nextFloat() < 0.40f) crumbled[i] = true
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
      if (i == arena || i == entrance || o.ry < 4.4f) continue
      repeat(if (o.ry > 5.6f) 2 else 1) {
        val at = o.at + Vec2.fromAngle(rnd.nextFloat() * 6.2832f, o.ry * rnd.nextFloat() * 0.4f)
        val r = 1.15f + rnd.nextFloat() * 0.8f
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
    fun out(x: Int, y: Int) = Vec2(originX + x + 0.5f, y + 0.5f)
    fun out(v: Vec2) = Vec2(originX + v.x, v.y)

    val spots = floor.indices.filter { floor[it] }.shuffled(rnd)
    val camps = mutableListOf<Vec2>()
    // Hollows first, then wherever the walkways leave room.
    val open = hollows.filterIndexed { i, _ -> i != entrance && i != arena }.map { floor(it.at.y).toInt() * w + floor(it.at.x).toInt() }.filter { floor[it] }
    for (i in open + spots) {
      if (camps.size >= MAX_CAMPS) break
      if (clear[i] < 2) continue
      val p = out(i % w, i / w)
      if (p.dist(out(start)) < QUIET || p.dist(out(goal)) < ARENA_RADIUS + 5f || camps.any { it.dist(p) < CAMP_GAP }) continue
      camps += p
    }
    val nooks = mutableListOf<Vec2>()
    if (pillars) for (i in spots) {
      if (nooks.size >= 46) break
      if (clear[i] != 1 || core[i] || bevels[i] != Bevel.NONE) continue
      val p = out(i % w, i / w)
      if (p.dist(out(start)) < 5f || p.dist(out(goal)) < ARENA_RADIUS - 1.5f || nooks.any { it.dist(p) < 3.4f }) continue
      nooks += p
    }
    val scatter = mutableListOf<Scatter>()
    for (i in floor.indices) {
      if (!floor[i]) continue
      val edge = clear[i]
      if (rnd.nextFloat() >= (if (edge == 1) 0.62f else if (edge == 2) 0.26f else 0.07f)) continue
      val roll = rnd.nextFloat()
      val kind = if (edge >= 3) (if (roll < 0.6f) ScatterKind.CRACK else ScatterKind.PEBBLES)
      else if (roll < 0.36f) ScatterKind.MOSS else if (roll < 0.58f) ScatterKind.PEBBLES else if (roll < 0.74f) ScatterKind.ROOTS else if (roll < 0.88f) ScatterKind.CRACK else ScatterKind.ACCENT
      scatter += Scatter(out(i % w, i / w) + Vec2(rnd.nextFloat() - 0.5f, rnd.nextFloat() - 0.5f) * 0.6f, kind, rnd.nextInt(4), 0.75f + rnd.nextFloat() * 0.55f)
    }
    return OrganicMap(originX, w, h, floor, bevels, out(start), out(goal), ARENA_RADIUS, camps, nooks, scatter, paths.map { p -> p.filterIndexed { i, _ -> i % 3 == 0 || i == p.lastIndex }.map { out(it.at) } })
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

  private fun flood(f: BooleanArray, w: Int, h: Int, from: Vec2): BooleanArray {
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
  private fun wide(f: BooleanArray, w: Int, h: Int, from: Vec2, to: List<Vec2>): Boolean {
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
  private fun noise(x: Float, y: Float, salt: Int): Float {
    val ix = floor(x).toInt()
    val iy = floor(y).toInt()
    val fx = (x - ix).let { it * it * (3f - 2f * it) }
    val fy = (y - iy).let { it * it * (3f - 2f * it) }
    fun at(a: Int, b: Int) = (Atmosphere.hash(a + salt % 9973, b - salt % 7919) and 0xFFFF) / 65535f
    val top = at(ix, iy) + (at(ix + 1, iy) - at(ix, iy)) * fx
    val low = at(ix, iy + 1) + (at(ix + 1, iy + 1) - at(ix, iy + 1)) * fx
    return top + (low - top) * fy
  }
}
