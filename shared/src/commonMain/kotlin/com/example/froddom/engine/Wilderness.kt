package com.example.froddom.engine

import kotlin.math.abs
import kotlin.math.floor
import kotlin.random.Random

/** What a glade or courtyard of a wild region is for (Session 29). */
enum class SiteRole {
  /** Where the region is entered (its stairs; in Briar Hollow, the first glade past the east gate). */
  ENTRANCE,
  /** An ordinary glade or courtyard: creature camps, crates, chests. */
  GLADE,
  /** Midway along the main road: the region's discoverable waystone. No camp stands here. */
  WAYSTONE,
  /** The Wing Warden with the Lair Seal Key. The main road runs through it. */
  WARDEN,
  /** The end of the main road: the Boss Lair's door (and the gate on to the next region). */
  LAIR,
  /** Optional dead ends, well off the main road. */
  SHRINE, EVENT, CELLAR,
  ;

  val optional: Boolean get() = this == SHRINE || this == EVENT || this == CELLAR
}

/** One glade / courtyard: its [center], rough half-extents, and its floor as absolute tile rects (empty in the open Hollow). */
class Site(val role: SiteRole, val col: Int, val row: Int, val center: Vec2, val halfW: Float, val halfH: Float, val rooms: List<IntArray>) {
  val left: Float get() = center.x - halfW
  val top: Float get() = center.y - halfH
  fun contains(p: Vec2, margin: Float = 0f): Boolean = abs(p.x - center.x) <= halfW - margin && abs(p.y - center.y) <= halfH - margin
}

/** A trail between sites [a] and [b] (indices): its centre line, from [a]'s centre to [b]'s. [main] ones make up the main road. */
class Link(val a: Int, val b: Int, val path: List<Vec2>, val main: Boolean, val rooms: List<IntArray>)

/**
 * Session 29: the waystone's roadside sanctuary: a paved alcove of radius [RADIUS] about the [stone], set back in the angle between
 * the trails of its glade so the road itself stays clear, and the [foot] of its short paved approach at the road's edge.
 */
class Wayside(val stone: Vec2, val foot: Vec2) {
  companion object {
    const val RADIUS = 1.9f
    /** Session 32: the longest paved step from the kerb to a road; anything further is no road of this stone's. */
    const val MAX_STEP = 4f
    /** Half the width of a trail's bare dirt (see [WildPaths.width]). */
    const val DIRT_HALF = 0.89f
  }
}

/**
 * Session 29: one wild region's map: 15+ [sites] joined by [links]. The main road visits [spine] in order: entrance, ..., waystone,
 * ..., Wing Warden, glade, Boss Lair door; side trails branch off it, loop between glades and end in the optional sites.
 */
class RegionMap(val sites: List<Site>, val links: List<Link>, val spine: List<Int>, val wayside: Wayside) {
  fun site(role: SiteRole): Site = sites.first { it.role == role }
  /** Every floor rect: the courtyards and the trails between them. */
  val rooms: List<IntArray> get() = sites.flatMap { it.rooms } + links.flatMap { it.rooms }
  val mainRoad: List<Link> get() = links.filter { it.main }

  /** Links walked from the entrance to each site (the shortest way). */
  val depth: List<Int> = run {
    val d = MutableList(sites.size) { -1 }
    d[spine.first()] = 0
    val queue = ArrayDeque(listOf(spine.first()))
    while (queue.isNotEmpty()) {
      val i = queue.removeFirst()
      for (l in links) {
        val j = if (l.a == i) l.b else if (l.b == i) l.a else continue
        if (d[j] < 0) { d[j] = d[i] + 1; queue += j }
      }
    }
    d
  }
}

/**
 * Session 29: the Diablo II-style wilderness generator. A region is a grid of cells: a self-avoiding walk across it becomes the
 * main road, spare cells next to the road become further glades, some of those grow the three optional dead ends (shrine,
 * mini-event, cellar), and neighbouring glades are joined into loops. Everything is reachable by construction. Pure and
 * deterministic for a seed; a hero's maps never change, so what their automap has revealed stays true.
 */
object WildernessGen {
  /** The tile-grid regions (Abbey, Foundry, Highroad): 4 × 6 cells of 24 × 23 tiles. */
  const val COLS = 4
  const val ROWS = 6
  const val CELL_W = 24
  const val CELL_H = 23
  private const val LEFT = 2
  private const val TOP = 3
  /** Briar Hollow: 5 × 6 cells of 24 × 22 tiles in the open woods, its north-west cell taken by Oakhaven Watch. */
  const val BRIAR_COLS = 5
  const val BRIAR_CELL_H = 22
  private const val BRIAR_LEFT = 4
  private const val BRIAR_TOP = 9
  /** Curve samples per stretch of a trail. */
  private const val STEPS = 5

  private class Plan(val cells: List<Pair<Int, Int>>, val roles: List<SiteRole>, val spine: List<Int>, val links: List<Triple<Int, Int, Boolean>>)

  /** A tile-grid region whose local x = 0 is world x [originX]; [organic] rounds its glades off (the Highroad's clearings). */
  fun courtyards(seed: Long, originX: Int, organic: Boolean): RegionMap {
    val rnd = Random(seed)
    val plan = plan(rnd, COLS, ROWS, start = 0 to rnd.nextInt(2), blocked = emptySet(), spineLength = 9..11, side = 4..6) { c, r -> c == COLS - 1 && r >= 1 }
    val sites = plan.cells.mapIndexed { i, (c, r) ->
      val role = plan.roles[i]
      val off = if (organic) 1 else 2
      val cx = originX + LEFT + c * CELL_W + CELL_W / 2 + (if (role == SiteRole.ENTRANCE) 0 else rnd.nextInt(-off, off + 1))
      val cy = TOP + r * CELL_H + CELL_H / 2 + rnd.nextInt(-2, 3)
      val (w, h) = when (role) {
        SiteRole.ENTRANCE -> 14 to 12
        SiteRole.LAIR -> 16 to 18
        SiteRole.WARDEN -> 16 to 14
        SiteRole.SHRINE, SiteRole.EVENT -> 12 to 11
        SiteRole.CELLAR -> 12 to 12
        else -> (14 + 2 * rnd.nextInt(3)) to (12 + 2 * rnd.nextInt(3))
      }
      val base = intArrayOf(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2)
      val rooms = when {
        organic && role != SiteRole.ENTRANCE && role != SiteRole.LAIR -> clearing(rnd, base)
        role == SiteRole.GLADE || role == SiteRole.WAYSTONE || role == SiteRole.WARDEN -> listOf(base) + alcoves(rnd, base, originX + LEFT + c * CELL_W, TOP + r * CELL_H)
        else -> listOf(base)
      }
      Site(role, c, r, Vec2(cx.toFloat(), cy.toFloat()), w / 2f, h / 2f, rooms)
    }
    val links = trails(rnd, plan, sites, sway = if (organic) 4f else 3.4f) { a, b, main, path ->
      carve(path, if (main) 3f else if (sites[a].role.optional || sites[b].role.optional) 2f else 2.5f)
    }
    val wayside = wayside(sites, links, clear = 4.9f, roadHalf = 2.8f)
    // Its alcove is carved into the courtyard's wall (a rounded one in the Highroad's hedges).
    val x = floor(wayside.stone.x).toInt()
    val y = floor(wayside.stone.y).toInt()
    val alcove = if (organic) listOf(intArrayOf(x - 3, y - 2, x + 4, y + 3), intArrayOf(x - 2, y - 3, x + 3, y + 4)) else listOf(intArrayOf(x - 3, y - 3, x + 4, y + 4))
    return RegionMap(
      sites.map { if (it.role == SiteRole.WAYSTONE) Site(it.role, it.col, it.row, it.center, it.halfW, it.halfH, it.rooms + alcove) else it }, links, plan.spine, wayside,
    )
  }

  /**
   * Briar Hollow: the same plan over open woodland, so its sites and links carry no floor rects (the forest keeps off them
   * instead) and its trails are smooth curves. Its road starts at the first glade past Oakhaven's east gate.
   */
  fun woodland(seed: Long): RegionMap {
    val rnd = Random(seed)
    // The lair keeps off the north row (the Watch road and the crypt door's graveyard run there).
    val plan = plan(rnd, BRIAR_COLS, ROWS, start = 1 to 0, blocked = setOf(0 to 0), spineLength = 10..12, side = 8..10) { c, r -> c >= 3 && r >= 2 }
    val sites = plan.cells.mapIndexed { i, (c, r) ->
      val role = plan.roles[i]
      // Session 30: well off the grid, so neither glades nor trails line up.
      val j = if (role == SiteRole.ENTRANCE) 0f else 3f
      val center = Vec2(
        BRIAR_LEFT + (c + 0.5f) * CELL_W + (rnd.nextFloat() * 2f - 1f) * j, BRIAR_TOP + (r + 0.5f) * BRIAR_CELL_H + (rnd.nextFloat() * 2f - 1f) * j,
      )
      val half = when (role) {
        SiteRole.LAIR, SiteRole.WARDEN -> 8.5f
        SiteRole.SHRINE, SiteRole.EVENT, SiteRole.CELLAR -> 6f
        else -> 6.5f + rnd.nextFloat() * 1.5f
      }
      Site(role, c, r, center, half, half, emptyList())
    }
    val links = trails(rnd, plan, sites, sway = 4.6f) { _, _, _, _ -> emptyList() }
    return RegionMap(sites, links, plan.spine, wayside(sites, links, clear = 3.5f, roadHalf = 1.05f))
  }

  /**
   * Session 30: every link as a meandering trail. The main road is smoothed as one curve from the entrance to the lair, so it
   * sweeps through its glades instead of turning a corner in each.
   */
  private fun trails(rnd: Random, plan: Plan, sites: List<Site>, sway: Float, floor: (Int, Int, Boolean, List<Vec2>) -> List<IntArray>): List<Link> {
    val ways = plan.links.map { (a, b, _) -> WildPaths.meander(rnd, sites[a].center, sites[b].center, sway) }
    val main = plan.links.indices.filter { plan.links[it].third }
    val road = WildPaths.smooth(listOf(ways[main.first()].first()) + main.flatMap { ways[it].drop(1) }, STEPS)
    val leg = WildPaths.LEGS * STEPS
    return plan.links.mapIndexed { i, (a, b, isMain) ->
      val path = if (isMain) main.indexOf(i).let { road.subList(it * leg, it * leg + leg + 1) } else WildPaths.smooth(ways[i], STEPS)
      Link(a, b, path, isMain, floor(a, b, isMain, path))
    }
  }

  /** The spot nearest the waystone glade's middle that is [clear] tiles off the centre line of every trail, north of the road if it can be. */
  private fun wayside(sites: List<Site>, links: List<Link>, clear: Float, roadHalf: Float): Wayside {
    val c = sites.first { it.role == SiteRole.WAYSTONE }.center
    fun nearest(p: Vec2, links: List<Link>): Vec2 = links.flatMap { l -> l.path.zipWithNext { a, b -> closest(p, a, b) } }.minByOrNull { it.dist(p) }!!
    val angles = (0 until 32).map { it * (2f * kotlin.math.PI.toFloat() / 32f) }.sortedBy { kotlin.math.sin(it) }
    var d = clear
    while (d < 14f) {
      for (a in angles) {
        val p = c + Vec2.fromAngle(a, d)
        // Beside the main road, not round the corner on a side trail.
        val road = nearest(p, links.filter { it.main })
        if (road.dist(p) <= clear + 0.4f && nearest(p, links).dist(p) >= clear - 0.05f) return Wayside(p, road + (p - road).normalized() * roadHalf)
      }
      d += 0.2f
    }
    error("no room beside the road") // Never: between two trails there always is (WildernessTest).
  }

  private fun closest(p: Vec2, a: Vec2, b: Vec2): Vec2 {
    val ab = b - a
    val len2 = ab.x * ab.x + ab.y * ab.y
    if (len2 < 1e-6f) return a
    return a + ab * (((p.x - a.x) * ab.x + (p.y - a.y) * ab.y) / len2).coerceIn(0f, 1f)
  }

  private fun plan(
    rnd: Random, cols: Int, rows: Int, start: Pair<Int, Int>, blocked: Set<Pair<Int, Int>>, spineLength: IntRange, side: IntRange, lairAt: (Int, Int) -> Boolean,
  ): Plan {
    repeat(4000) { attempt(rnd, cols, rows, start, blocked, spineLength, side, lairAt)?.let { return it } }
    error("no wilderness plan fits") // Unreachable in practice: about one walk in four does (WildernessTest covers thousands of seeds).
  }

  private fun attempt(
    rnd: Random, cols: Int, rows: Int, start: Pair<Int, Int>, blocked: Set<Pair<Int, Int>>, spineLength: IntRange, side: IntRange, lairAt: (Int, Int) -> Boolean,
  ): Plan? {
    fun around(c: Pair<Int, Int>) = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).map { (dx, dy) -> (c.first + dx) to (c.second + dy) }
      .filter { (x, y) -> x in 0 until cols && y in 0 until rows && (x to y) !in blocked }
    val length = rnd.nextInt(spineLength.first, spineLength.last + 1)
    val cells = mutableListOf(start)
    while (cells.size < length) cells += around(cells.last()).filter { it !in cells }.randomOrNull(rnd) ?: return null
    if (!cells.last().let { (c, r) -> lairAt(c, r) }) return null
    val roles = MutableList(length) { SiteRole.GLADE }
    roles[0] = SiteRole.ENTRANCE
    roles[(length - 1) * 45 / 100] = SiteRole.WAYSTONE
    roles[length - 3] = SiteRole.WARDEN
    roles[length - 1] = SiteRole.LAIR
    val links = (1 until length).map { Triple(it - 1, it, true) }.toMutableList()
    fun grow(role: SiteRole, from: (Int) -> Boolean): Boolean {
      val spots = cells.indices.filter { from(it) && (roles[it] == SiteRole.GLADE || roles[it] == SiteRole.WAYSTONE) }
        .flatMap { i -> around(cells[i]).filter { it !in cells }.map { i to it } }
      val (parent, cell) = spots.randomOrNull(rnd) ?: return false
      cells += cell
      roles += role
      links += Triple(parent, cells.lastIndex, false)
      return true
    }
    // Side glades first; the optional dead ends then prefer to hang off those, two trails away from the main road.
    repeat(rnd.nextInt(side.first, side.last + 1)) { grow(SiteRole.GLADE) { true } }
    if (cells.size < length + 4) return null
    for (role in listOf(SiteRole.CELLAR, SiteRole.EVENT, SiteRole.SHRINE).shuffled(rnd)) {
      if (!grow(role) { it >= length } && !grow(role) { true }) return null
    }
    // Loops between neighbouring glades (never into a dead end, nor round the Warden to the lair door).
    for (i in cells.indices) for (j in i + 1 until cells.size) {
      fun open(k: Int) = !roles[k].optional && roles[k] != SiteRole.WARDEN && roles[k] != SiteRole.LAIR && k != length - 2
      if (open(i) && open(j) && cells[j] in around(cells[i]) && links.none { it.first == i && it.second == j } && rnd.nextFloat() < 0.4f) {
        links += Triple(i, j, false)
      }
    }
    return Plan(cells, roles, (0 until length).toList(), links)
  }

  /** Session 30: the floor of a winding passage: every tile within [half] (times the trail's own [WildPaths.width]) of [path], row by row. */
  private fun carve(path: List<Vec2>, half: Float): List<IntArray> {
    val tiles = HashSet<Pair<Int, Int>>()
    path.zipWithNext { a, b ->
      val h = maxOf(1.8f, half * WildPaths.width((a + b) * 0.5f))
      for (x in floor(minOf(a.x, b.x) - h).toInt()..floor(maxOf(a.x, b.x) + h).toInt()) for (y in floor(minOf(a.y, b.y) - h).toInt()..floor(maxOf(a.y, b.y) + h).toInt()) {
        val p = Vec2(x + 0.5f, y + 0.5f)
        if (closest(p, a, b).dist(p) <= h) tiles += x to y
      }
    }
    val rooms = mutableListOf<IntArray>()
    for ((y, row) in tiles.groupBy({ it.second }, { it.first })) {
      for (x in row.sorted()) rooms.lastOrNull()?.takeIf { it[1] == y && it[2] == x }?.let { it[2] = x + 1 } ?: rooms.add(intArrayOf(x, y, x + 1, y + 1))
    }
    return rooms
  }

  /** One or two side bays, so a courtyard is not a plain box. They stay a tile and a half inside its cell. */
  private fun alcoves(rnd: Random, base: IntArray, cellX: Int, cellY: Int): List<IntArray> = List(1 + rnd.nextInt(2)) {
    val w = 6 + rnd.nextInt(5)
    val h = 5 + rnd.nextInt(5)
    val x = if (rnd.nextBoolean()) base[0] - 2 else base[2] + 2 - w
    val y = if (rnd.nextBoolean()) base[1] - 2 else base[3] + 2 - h
    val l = maxOf(x, cellX + 1)
    val t = maxOf(y, cellY + 1)
    intArrayOf(l, t, minOf(x + w, cellX + CELL_W - 1), minOf(y + h, cellY + CELL_H - 1))
  }

  /** A ragged oval clearing filling [box] and a tile or so over: one rect per row, its ends wandering. */
  private fun clearing(rnd: Random, box: IntArray): List<IntArray> {
    val cy = (box[1] + box[3]) / 2f
    val hh = (box[3] - box[1]) / 2f + 1.2f
    val hw = (box[2] - box[0]) / 2f + 1.8f
    val cx = (box[0] + box[2]) / 2f
    return (box[1] - 1..box[3]).map { y ->
      val v = ((y + 0.5f - cy) / hh).coerceIn(-1f, 1f)
      val half = hw * kotlin.math.sqrt(kotlin.math.sqrt(1f - v * v * v * v))
      intArrayOf(floor(cx - half + rnd.nextFloat()).toInt(), y, floor(cx + half + rnd.nextFloat()).toInt(), y + 1)
    }
  }
}

/**
 * Session 29: a region's optional side cellar: a compact pocket (stair hall, corridor, a champions' hall and a treasure nook)
 * in its own walled box, with its own [zone].
 */
class Cellar(val index: Int, val region: Zone, val zone: Zone, val area: Area) {
  private val x = area.left
  private val y = area.top
  val exit = Vec2(x + 3.5f, y + 22f)
  val arrival = Vec2(x + 5.8f, y + 22f)
  /**
   * Session 39 ("Pit-style" side rooms): where the first champion pack stands (the great hall), the second (the south alcove) and the
   * back vault's Reliquary chest. Session 42: the way to the vault is an L, two wings round an interior wall: [wing1] runs north out of
   * the great hall to the [corner], where it turns west into [wing2] and on to the vault. A Trial Gauntlet fills both wings with traps
   * ([Traps.cellarGauntlet]).
   */
  val champions = Vec2(x + 19f, y + 21f)
  val champions2 = Vec2(x + 17f, y + 29.6f)
  val chest = Vec2(x + 6.5f, y + 4.6f)
  // Session 43: both wings four tiles wide (were three), so the 2 × 2 spike plates tile them.
  val wing1 = Area(x + 22f, y + 7f, x + 26f, y + 15f)
  val corner = Area(x + 22f, y + 3f, x + 26f, y + 7f)
  val wing2 = Area(x + 14f, y + 3f, x + 22f, y + 7f)
  val vault = Area(x + 3f, y + 1f, x + 14f, y + 9f)
  val crates = listOf(Vec2(x + 4.2f, y + 2.2f), Vec2(x + 12.8f, y + 2.2f), Vec2(x + 12.8f, y + 7.8f), Vec2(x + 3.4f, y + 26.6f), Vec2(x + 13.8f, y + 32f))
  /** Entry hall, link, great hall, south alcove, Wing 1 with its corner, Wing 2 and the back vault: ~45% more floor than Session 29's 306 tiles. */
  val rooms: List<IntArray> = listOf(
    intArrayOf(2, 16, 8, 28), intArrayOf(8, 20, 12, 24), intArrayOf(12, 15, 26, 27), intArrayOf(13, 27, 21, 33),
    intArrayOf(22, 3, 26, 15), intArrayOf(14, 3, 22, 7), intArrayOf(3, 1, 14, 9),
  ).map { r -> intArrayOf(r[0] + x.toInt(), r[1] + y.toInt(), r[2] + x.toInt(), r[3] + y.toInt()) }

  /** Walkable tiles in all its rooms. */
  val floorTiles: Int get() = rooms.sumOf { (it[2] - it[0]) * (it[3] - it[1]) }

  companion object {
    const val W = 30f
    const val H = 36f
    /** Session 29's cellar floor, in tiles, for the Session 39 "35% larger" check. */
    const val OLD_FLOOR_TILES = 306
    /** Session 39: cellar creatures stand this many levels above their region. */
    const val LEVEL_BONUS = 2
  }
}

/** Session 29: obstacles bucketed by [CELL]-tile squares, so collisions and drawing only look at the ones nearby. */
class ObstacleGrid(width: Float, height: Float, val all: List<Obstacle>) {
  @PublishedApi internal val cols = (width / CELL).toInt() + 1
  private val rows = (height / CELL).toInt() + 1
  @PublishedApi internal val buckets = arrayOfNulls<ArrayList<Obstacle>>(cols * rows)

  init {
    for (o in all) {
      val i = row(o.pos.y) * cols + col(o.pos.x)
      (buckets[i] ?: ArrayList<Obstacle>(6).also { buckets[i] = it }) += o
    }
  }

  @PublishedApi internal fun col(x: Float) = (x / CELL).toInt().coerceIn(0, cols - 1)
  @PublishedApi internal fun row(y: Float) = (y / CELL).toInt().coerceIn(0, rows - 1)

  /** Every obstacle whose centre may lie within [r] tiles of ([x], [y]) on both axes (a few more around the rim). */
  inline fun forNear(x: Float, y: Float, rx: Float, ry: Float = rx, action: (Obstacle) -> Unit) {
    for (cy in row(y - ry)..row(y + ry)) for (cx in col(x - rx)..col(x + rx)) {
      val b = buckets[cy * cols + cx] ?: continue
      for (i in b.indices) action(b[i])
    }
  }

  inline fun anyNear(x: Float, y: Float, r: Float, test: (Obstacle) -> Boolean): Boolean {
    for (cy in row(y - r)..row(y + r)) for (cx in col(x - r)..col(x + r)) {
      val b = buckets[cy * cols + cx] ?: continue
      for (i in b.indices) if (test(b[i])) return true
    }
    return false
  }

  companion object {
    private const val CELL = 4f
    /** The widest obstacle (a cottage): how far past a body's own reach collisions must look. */
    const val MAX_RADIUS = 1.3f
  }
}
