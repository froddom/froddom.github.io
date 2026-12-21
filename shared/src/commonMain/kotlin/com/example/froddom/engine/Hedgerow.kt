package com.example.froddom.engine

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

/** Session 33: the pieces the King's Highroad's hedgerows are grown from. */
enum class HedgePart {
  /** A stretch running across the screen, seen from the front, and one running away from the eye. */
  ROW, COLUMN,
  /** Two slanting stretches; both rise to the right (mirrored: to the left). */
  SLANT_A, SLANT_B,
  /** Round flowering bush: corners, junctions, loose clumps. [BLIGHT]: thorny, weeping violet sap, where the corruption is strong. */
  BUSH, BLIGHT,
  /** Where a hedge ends at the road: a stone post, the hedge running off to the right (mirrored: to the left), level or slanting upwards. */
  POST, POST_SLANT,
}

/**
 * One piece at [feet]. [sort] is the row it is painted with among the bodies: a hedge with open ground in front of it goes behind
 * everyone who can stand there, however its foot slants. [deep] ones grow in the thicket behind the hedgerow, out of reach.
 */
class HedgePiece(val part: HedgePart, val feet: Vec2, val mirror: Boolean, val sort: Float, val deep: Boolean = false)

/**
 * Session 33: the hedgerows along every wall of the King's Highroad and the Inquisitor's Court. The floor's outline is traced tile
 * by tile, straightened into level, upright and slanting runs, and each run is planted with the pieces that suit it. Purely what
 * is drawn: the tiles alone still stop bodies. The hero's map never changes, so this is laid once per world.
 */
class Hedgerows(private val world: World) {
  /** A straight run of the outline from [a] to [b], open ground on its right-hand side. */
  class Run(val a: Vec2, val b: Vec2) {
    val length = a.dist(b)
    val dir = (b - a).normalized()
    /** Towards the hedge. */
    val inward = Vec2(dir.y, -dir.x)
    private val slope = abs(b.y - a.y) / maxOf(abs(b.x - a.x), 0.001f)
    val level = slope < LEVEL_SLOPE
    val upright = slope > UPRIGHT_SLOPE
    val slanting get() = !level && !upright
    /** Is the open ground in front of it (south)? */
    val facing = inward.y < 0f
  }

  private val corrupted: List<Vec2> = world.regionMap(Zone.KINGS_HIGHROAD)!!.sites
    .filter { it.role == SiteRole.WARDEN || it.role == SiteRole.LAIR || it.role == SiteRole.EVENT }.map { it.center }

  private val gates: List<Vec2> = world.npcs.filter { it.kind == NpcKind.HIGHROAD_EXIT || it.kind == NpcKind.LAIR_PORTAL }.map { it.pos }

  /**
   * Session 42: the Court is square, so its outline keeps every tile corner (its dog-leg gauntlet has one-tile steps where a plaza meets a
   * lane, which straightening would turn into slanting hedges); the Highroad's is straightened.
   */
  val runs: List<List<Run>> = (
    outlines(World.HIGHROAD_X.toInt(), World.WORKS_X.toInt()).map(::straighten) + outlines(World.COURT_X.toInt(), World.CAUSEWAY_X.toInt(), square = true)
  ).map { p -> p.indices.map { Run(p[it], p[(it + 1) % p.size]) } }

  val pieces: List<HedgePiece> = buildList {
    runs.forEach { plant(it) }
    growDeep()
  }

  /** Is [p] near one of the Highroad's corrupted places (Briarmaw's keep, the cursed clearing, Vane's door), or in his Court? */
  fun nearCorruption(p: Vec2): Boolean = world.zoneAt(p) == Zone.INQUISITORS_COURT || corrupted.any { it.dist(p) < CORRUPTION_REACH }

  /** A bush at [p], or a blighted one: half of them near the corruption, one in ten elsewhere. */
  fun bushAt(p: Vec2): HedgePart = if (roll(p) / 16 % 10 < (if (nearCorruption(p)) 5 else 1)) HedgePart.BLIGHT else HedgePart.BUSH

  // ---------------------------------------------------------------- the outline

  private fun open(x: Int, y: Int) = world.isCryptFloor(x, y)

  /** Every closed outline of the floor between columns [x0] and [x1], walked with the floor on the right. */
  private fun outlines(x0: Int, x1: Int, square: Boolean = false): List<List<Vec2>> {
    val w = x1 - x0 + 2
    fun key(x: Int, y: Int) = (y + 1) * w + (x - x0)
    // The unit edges leaving each grid corner: 0 = east, 1 = south, 2 = west, 3 = north.
    val leaving = LinkedHashMap<Int, MutableList<Int>>()
    fun edge(x: Int, y: Int, d: Int) { leaving.getOrPut(key(x, y)) { mutableListOf() } += d }
    for (y in 0 until world.height.toInt()) for (x in x0 until x1) if (open(x, y)) {
      if (!open(x, y - 1)) edge(x, y, 0)
      if (!open(x + 1, y)) edge(x + 1, y, 1)
      if (!open(x, y + 1)) edge(x + 1, y + 1, 2)
      if (!open(x - 1, y)) edge(x, y + 1, 3)
    }
    val loops = mutableListOf<List<Vec2>>()
    for (first in leaving.keys) while (leaving.getValue(first).isNotEmpty()) {
      val steps = mutableListOf<Int>()
      var at = first
      var d = leaving.getValue(at).first()
      do {
        leaving.getValue(at).remove(d)
        steps += d
        at += when (d) { 0 -> 1; 1 -> w; 2 -> -1; else -> -w }
        val next = leaving.getValue(at)
        // Where two courts touch corner to corner, keep to this one's side (turn right).
        d = listOf((d + 1) % 4, d, (d + 3) % 4).firstOrNull { it in next } ?: break
      } while (true)
      loops += if (square) corners(x0 + first % w, first / w - 1, steps) else points(x0 + first % w, first / w - 1, steps)
    }
    return loops
  }

  /** The middles of the unit edges (so a staircase of tiles is a slope), plus each true corner between two long sides. */
  private fun points(x: Int, y: Int, steps: List<Int>): List<Vec2> {
    val n = steps.size
    fun straight(from: Int, by: Int): Boolean = (1 until CORNER_SIDE).all { steps[(from + by * it + n * CORNER_SIDE) % n] == steps[from] }
    var at = Vec2(x.toFloat(), y.toFloat())
    return buildList {
      for (i in steps.indices) {
        val step = when (steps[i]) { 0 -> Vec2(1f, 0f); 1 -> Vec2(0f, 1f); 2 -> Vec2(-1f, 0f); else -> Vec2(0f, -1f) }
        add(at + step * 0.5f)
        at += step
        val j = (i + 1) % n
        if (steps[j] != steps[i] && straight(i, -1) && straight(j, 1)) add(at)
      }
    }
  }

  /** Session 42: only the tile corners where the outline turns (a square outline, no slopes). */
  private fun corners(x: Int, y: Int, steps: List<Int>): List<Vec2> {
    var at = Vec2(x.toFloat(), y.toFloat())
    return buildList {
      for (i in steps.indices) {
        at += when (steps[i]) { 0 -> Vec2(1f, 0f); 1 -> Vec2(0f, 1f); 2 -> Vec2(-1f, 0f); else -> Vec2(0f, -1f) }
        if (steps[(i + 1) % steps.size] != steps[i]) add(at)
      }
    }
  }

  /** Douglas–Peucker on a closed outline. */
  private fun straighten(loop: List<Vec2>): List<Vec2> {
    // Two points sure to be corners: the farthest from any start, and the farthest from that.
    val p = loop.indices.maxBy { loop[it].dist(loop[0]) }
    val turned = loop.drop(p) + loop.take(p)
    return Straight(turned, turned.indices.maxBy { turned[it].dist(turned[0]) }).kept()
  }

  /** The recursion behind [straighten], on an outline that starts at a corner and has another at [q]. */
  private class Straight(val pts: List<Vec2>, val q: Int) {
    private val keep = BooleanArray(pts.size)
    fun kept(): List<Vec2> {
      keep[0] = true
      keep[q] = true
      split(0, q)
      split(q, pts.size)
      return pts.filterIndexed { i, _ -> keep[i] }
    }
    private fun split(i: Int, j: Int) {
      val a = pts[i]
      val d = pts[j % pts.size] - a
      val l = maxOf(d.length, 0.001f)
      fun gap(k: Int) = abs((pts[k].x - a.x) * d.y - (pts[k].y - a.y) * d.x) / l
      val far = (i + 1 until j).maxByOrNull(::gap) ?: return
      if (gap(far) <= TOLERANCE) return
      keep[far] = true
      split(i, far)
      split(far, j)
    }
  }

  // ---------------------------------------------------------------- planting

  private fun MutableList<HedgePiece>.plant(loop: List<Run>) {
    for (i in loop.indices) {
      val run = loop[i]
      val before = loop[(i + loop.size - 1) % loop.size]
      val after = loop[(i + 1) % loop.size]
      val startPost = postAt(before, run, run.a) && !run.upright && run.length > POST_LENGTH
      val endPost = postAt(run, after, run.b) && !run.upright && run.length > (if (startPost) 2.6f else POST_LENGTH)
      if (startPost) post(run, run.a, run.dir)
      if (endPost) post(run, run.b, run.dir * -1f)
      // A column going off south from a post starts below it, so the post is seen whole.
      val posted = run.upright && (if (run.dir.y > 0f) postAt(before, run, run.a) && !before.upright && before.length > POST_LENGTH
      else postAt(run, after, run.b) && !after.upright && after.length > POST_LENGTH)
      stretch(run, if (startPost) POST_LENGTH else 0f, run.length - (if (endPost) POST_LENGTH else 0f), posted)
      // A bush rounds off every corner that has no post on either side of it.
      val turn = turn(run, after)
      val nextPost = postAt(run, after, run.b) && !after.upright && after.length > POST_LENGTH
      if (!endPost && !nextPost && (abs(turn) > 0.4f || kind(run) != kind(after))) {
        val into = (run.inward + after.inward).normalized()
        // On the near side of open ground a bush's round top must not reach far out over the floor.
        val sides = listOf(run, after).filter { !it.upright }
        val behind = sides.isNotEmpty() && sides.all { it.facing }
        val low = if (behind) 0.1f else if (sides.isEmpty() || sides.any { it.facing }) 0.5f else 1.05f
        val feet = run.b + Vec2(into.x * 0.55f, low)
        add(HedgePiece(bushAt(feet), feet, roll(feet) % 2 == 0, if (behind) run.b.y + 0.12f else feet.y))
      }
    }
  }

  private fun kind(r: Run) = if (r.level) 0 else if (r.upright) 1 else 2

  /** How sharply the outline turns from [r] to [s] (sine): negative where the hedge juts out, as at a lane's mouth. */
  private fun turn(r: Run, s: Run): Float = r.dir.x * s.dir.y - r.dir.y * s.dir.x

  /** Does a hedge ending at [p] get a stone post: a jutting corner beside the King's road, or by one of the region's gates? */
  private fun postAt(r: Run, s: Run, p: Vec2): Boolean {
    if (turn(r, s) > -0.55f) return false
    if (world.zoneAt(p) == Zone.INQUISITORS_COURT) return true
    if (gates.any { it.dist(p) < GATE_REACH }) return true
    for (dx in -ROAD_REACH..ROAD_REACH) for (dy in -1..1) if (world.roadAt(floor(p.x).toInt() + dx, floor(p.y).toInt() + dy) == 2) return true
    return false
  }

  /** A post at the end [at] of [run], whose hedge goes off along [away]. */
  private fun MutableList<HedgePiece>.post(run: Run, at: Vec2, away: Vec2) {
    val rising = run.slanting && away.y < 0f
    val side = if (away.x < 0f) -1f else 1f
    val foot = if (run.facing) 0f else NEAR_DROP
    val feet = if (rising) at + Vec2(side * 0.55f, foot - 0.12f) else at + Vec2(side * 0.95f, foot + away.y * 0.95f)
    add(HedgePiece(if (rising) HedgePart.POST_SLANT else HedgePart.POST, feet, side < 0f, if (run.facing) at.y + 0.15f else feet.y))
  }

  /** Plants [run] between [from] and [to] tiles along it. */
  private fun MutableList<HedgePiece>.stretch(run: Run, from: Float, to: Float, belowPost: Boolean) {
    val length = to - from
    if (length < 0.7f) return
    if (run.upright) {
      val up = if (run.a.y < run.b.y) run.a else run.b
      val down = if (run.a.y < run.b.y) run.b else run.a
      val tall = down.y - up.y
      // The first one's far end lies at the top of the run (or at the foot of its post), the last one's foot at the bottom.
      val first = if (belowPost) COLUMN_TOP + 0.95f else COLUMN_TOP
      if (tall < 1f || belowPost && tall < first - 0.6f) return
      val n = 1 + ceil(maxOf(0f, tall + 0.1f - first) / COLUMN_PITCH).toInt()
      for (i in 0 until n) {
        val t = (if (n == 1) maxOf(tall + 0.1f, first - 0.4f) else first + (tall + 0.1f - first) * i / (n - 1)) / tall
        // On a leaning run it stands where the line passes its middle, not its foot.
        val at = up + (down - up) * t
        val feet = Vec2(up.x + (down.x - up.x) * maxOf(0f, t - 0.9f / tall) + (if (run.inward.x < 0f) -COLUMN_HALF else COLUMN_HALF), at.y)
        add(HedgePiece(HedgePart.COLUMN, feet, roll(feet) % 2 == 0, feet.y))
      }
      return
    }
    val pitch = if (run.level) ROW_PITCH else SLANT_PITCH
    val n = maxOf(1, ceil((length - 0.3f) / pitch).toInt())
    val foot = if (run.facing) 0f else if (run.level) NEAR_DROP else NEAR_DROP + 0.15f
    for (i in 0 until n) {
      val at = run.a + run.dir * (from + length * (i + 0.5f) / n)
      val feet = at + Vec2(0f, foot)
      val reach = abs(run.dir.y) * length / n / 2f
      val sort = if (run.facing) at.y - reach - 0.4f else feet.y
      // Going right and up, or left and down, is how the slanting pieces are painted.
      val rises = run.dir.x * run.dir.y < 0f
      when {
        // The blight has eaten the odd section of a long hedge near its heart.
        n >= 3 && i % 3 == 1 && nearCorruption(feet) && roll(feet) % 2 == 0 -> add(HedgePiece(HedgePart.BLIGHT, feet, roll(feet) % 4 == 0, sort))
        run.level -> add(HedgePiece(HedgePart.ROW, feet, roll(feet) % 2 == 0, sort))
        else -> add(HedgePiece(if (i % 2 == 0) HedgePart.SLANT_A else HedgePart.SLANT_B, feet, !rises, sort))
      }
    }
  }

  /** Loose bushes in the thicket behind the hedgerows, so a wide bank of it isn't bare. */
  private fun MutableList<HedgePiece>.growDeep() {
    val x1 = world.width.toInt()
    for (x in World.HIGHROAD_X.toInt() + 1 until x1 step 2) for (y in 2 until world.height.toInt() - 1 step 2) {
      val p = Vec2(x + 0.5f + (roll(Vec2(x + 0.1f, y + 0.7f)) % 16 - 8) / 10f, y + 0.5f + (roll(Vec2(x + 0.6f, y + 0.2f)) % 12 - 6) / 10f)
      val zone = world.zoneAt(p)
      if (zone != Zone.KINGS_HIGHROAD && zone != Zone.INQUISITORS_COURT) continue
      fun clear(r: Int) = (-r..r).none { dx -> (-r..r).any { dy -> open(x + dx, y + dy) } }
      if (roll(p) % 5 > 1 || !clear(2) || clear(8)) continue
      add(HedgePiece(bushAt(p), p, roll(p) % 2 == 0, p.y, deep = true))
    }
  }

  private fun roll(p: Vec2): Int {
    var h = (p.x * 8f).toInt() * 73856093 xor (p.y * 8f).toInt() * 19349663
    h = (h xor (h ushr 15)) * 0x2C1B3C6D
    return (h xor (h ushr 12)) ushr 4 and 0xFFFF
  }

  companion object {
    /** How far the straightened outline may stray from the tiles. */
    const val TOLERANCE = 0.66f
    const val LEVEL_SLOPE = 0.2f
    const val UPRIGHT_SLOPE = 1.3f
    private const val CORNER_SIDE = 3
    private const val ROW_PITCH = 2.2f
    private const val SLANT_PITCH = 1.75f
    private const val COLUMN_PITCH = 1.2f
    private const val COLUMN_TOP = 1.85f
    private const val COLUMN_HALF = 0.45f
    /** How far south of the outline a hedge stands whose open ground lies behind it: its top just meets the grass. */
    private const val NEAR_DROP = 0.95f
    private const val POST_LENGTH = 1.9f
    private const val CORRUPTION_REACH = 10f
    private const val GATE_REACH = 5f
    private const val ROAD_REACH = 3
  }
}
