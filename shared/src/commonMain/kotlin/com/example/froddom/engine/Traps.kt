package com.example.froddom.engine

import kotlin.math.floor

/**
 * Session 39: the kinds of timed floor trap (PoE Trials style). Session 41 appends the Giant Guillotine [CLEAVER]: a blade on chains
 * over an iron floor slot that rises through a 0.75 s telegraph and slams down for 0.6 s, leaving the hero Bleeding.
 */
enum class TrapKind { SPIKES, FIRE_JET, CLEAVER }

/** Session 41: the two Labyrinth layouts the spike grates are laid in. */
enum class TrapPattern {
  /** A narrow track of grate rows that a wave of spikes ripples down, a two-row safe pocket moving along it ("Stop & Go"). */
  TRAVELING_WAVE,
  /** A plaza of grate squares whose even and odd ((row + col) % 2) squares spring on opposite beats. */
  CHECKERBOARD,
}

/** Session 41: a trap's beat: [safe] s at rest, [warn] s of telegraph, [active] s striking. */
data class TrapTiming(val safe: Float, val warn: Float, val active: Float) {
  val cycle: Float get() = safe + warn + active
}

/**
 * Where a trap is in its beat. Spike grates: [SAFE] (flat iron) → [WARNING] (the grate trembles, tips peek) → [ACTIVE] (spikes up).
 * Fire jets: [SAFE] (the nozzle smoulders) → [WARNING] (amber sparks gather) → [ACTIVE] (the flame jet runs the lane).
 */
enum class TrapPhase { SAFE, WARNING, ACTIVE }

/**
 * Session 39: one timed floor trap. [box] is the floor it strikes (world tiles); [offset] shifts its beat (seconds) so a row of
 * traps can ripple; [nozzle] is a fire jet's brazier at the end of its lane (null for spikes). [level] is the area level its
 * damage is scaled to ([Traps.hit]). Pure and stateless: its phase follows from the engine clock alone.
 */
class FloorTrap(
  val kind: TrapKind, val box: Area, val offset: Float, val level: Int, val nozzle: Vec2? = null,
  /** Session 41: its own beat (a travelling wave's grates hold their spikes up longer than the default). */
  val timing: TrapTiming = Traps.timing(kind),
  /** Session 41: the Labyrinth pattern it belongs to, and its row (along the way through) and column in it (-1 outside one). */
  val pattern: TrapPattern? = null,
  val row: Int = -1,
  val col: Int = -1,
  /** Session 42: which stage of its dog-leg gauntlet it belongs to (1 before the corner, 2 after; 0 outside one). */
  val stage: Int = 0,
) {
  val cycle: Float get() = timing.cycle

  /** Seconds into the current beat at [time]. */
  fun beat(time: Float): Float = (time + offset).let { t -> t - floor(t / cycle) * cycle }

  /** Which beat [time] falls in (a spike grate strikes a hero at most once per beat). */
  fun beatIndex(time: Float): Long = floor((time + offset) / cycle).toLong()

  fun phaseAt(time: Float): TrapPhase {
    val b = beat(time)
    val safe = timing.safe
    return when {
      b < safe -> TrapPhase.SAFE
      b < safe + timing.warn -> TrapPhase.WARNING
      else -> TrapPhase.ACTIVE
    }
  }

  /** 0..1 through the current phase at [time]. */
  fun phaseProgress(time: Float): Float {
    val b = beat(time)
    val safe = timing.safe
    val warn = timing.warn
    return when (phaseAt(time)) {
      TrapPhase.SAFE -> b / safe
      TrapPhase.WARNING -> (b - safe) / warn
      TrapPhase.ACTIVE -> (b - safe - warn) / timing.active
    }.coerceIn(0f, 1f)
  }

  /** Does a body of [radius] at [p] stand on the trap? (Its centre must be over the plate, give or take a little of its body.) */
  fun covers(p: Vec2, radius: Float = 0f): Boolean {
    val m = radius * 0.5f
    return p.x >= box.left - m && p.x <= box.right + m && p.y >= box.top - m && p.y <= box.bottom + m
  }

  /**
   * Session 42: does a body of [radius] moving from [a] to [b] this frame pass over the plate? A dash or a blink covers up to five
   * tiles between two frames, so the sweep, not only where it ends, decides whether it ran onto raised spikes or under the blade.
   */
  fun crosses(a: Vec2, b: Vec2, radius: Float = 0f): Boolean {
    if (covers(a, radius) || covers(b, radius)) return true
    val m = radius * 0.5f
    val l = box.left - m
    val r = box.right + m
    val t = box.top - m
    val btm = box.bottom + m
    // Slab clipping of the segment against the (grown) box.
    var lo = 0f
    var hi = 1f
    val dx = b.x - a.x
    val dy = b.y - a.y
    for ((d, p0, mn, mx) in listOf(Quad(dx, a.x, l, r), Quad(dy, a.y, t, btm))) {
      if (kotlin.math.abs(d) < 1e-6f) { if (p0 < mn || p0 > mx) return false; continue }
      var t0 = (mn - p0) / d
      var t1 = (mx - p0) / d
      if (t0 > t1) { val k = t0; t0 = t1; t1 = k }
      lo = maxOf(lo, t0)
      hi = minOf(hi, t1)
      if (lo > hi) return false
    }
    return true
  }

  private data class Quad(val d: Float, val p0: Float, val mn: Float, val mx: Float)

  val center: Vec2 get() = Vec2((box.left + box.right) / 2f, (box.top + box.bottom) / 2f)
  val width: Float get() = box.right - box.left
  val height: Float get() = box.bottom - box.top
}

/**
 * Session 39: the trap rules and layouts. Spike grates beat 2.0 s safe → 0.7 s tremor → 1.3 s up, striking once per beat for a
 * share of an on-level hero's HP ([CombatEngine.referenceHeroHp]) and slowing them briefly; fire jets 2.0 s idle → 0.8 s amber
 * charge → 1.2 s flame, burning every [FIRE_TICK] s inside the lane. Both share a 4 s beat, so a gauntlet keeps one rhythm.
 * There are none in the Shattered Crown Rifts.
 */
object Traps {
  const val SPIKE_SAFE = 2.0f
  const val SPIKE_WARN = 0.7f
  const val SPIKE_UP = 1.3f
  const val FIRE_IDLE = 2.0f
  const val FIRE_CHARGE = 0.8f
  const val FIRE_JET = 1.2f

  /** A spike strike's share of an on-level hero's Max HP, the slow it leaves (move speed ×) and for how long. */
  const val SPIKE_SHARE = 0.16f
  const val SPIKE_SLOW = 0.55f
  const val SPIKE_SLOW_SECONDS = 1.1f
  /** A fire jet's burn: this share of an on-level hero's Max HP every [FIRE_TICK] s inside the lane. */
  const val FIRE_SHARE = 0.07f
  const val FIRE_TICK = 0.3f

  // ---- Session 41: the Labyrinth patterns and the Giant Guillotine Cleaver ----

  /** Every pattern keeps the one 4 s beat of Session 39, so a gauntlet has one rhythm. */
  const val BEAT = 4.0f
  /**
   * The travelling wave: each row's beat lags the one before it by [WAVE_ROW_DELAY] s, and a row is safe for [WAVE_SAFE] s, so
   * exactly two rows ([WAVE_POCKET_ROWS]) are down at once and that pocket moves one row forward every half second.
   */
  const val WAVE_ROW_DELAY = 0.5f
  const val WAVE_SAFE = 1.0f
  const val WAVE_WARN = 0.7f
  const val WAVE_UP = BEAT - WAVE_SAFE - WAVE_WARN
  const val WAVE_POCKET_ROWS = 2
  val WAVE_TIMING = TrapTiming(WAVE_SAFE, WAVE_WARN, WAVE_UP)
  /** The checkerboard: the default spike beat (2.0 s down, 0.7 s tremor, 1.3 s up), the odd squares half a beat behind the even. */
  const val CHECKER_SHIFT = BEAT / 2f

  /** The cleaver: 0.75 s raised in telegraph, 0.6 s slammed down on its slot, the rest of the beat hanging at rest. */
  const val CLEAVER_TELEGRAPH = 0.75f
  const val CLEAVER_IMPACT = 0.6f
  const val CLEAVER_REST = BEAT - CLEAVER_TELEGRAPH - CLEAVER_IMPACT
  /** A cleaver's slam: this share of an on-level hero's Max HP (sharp physical: armour still applies). */
  const val CLEAVER_SHARE = 0.22f
  /** The Bleed it leaves: [BLEED_SECONDS] s during which every second spent moving costs [BLEED_SHARE] of an on-level hero's Max HP. */
  const val BLEED_SECONDS = 3.0f
  const val BLEED_SHARE = 0.06f
  /** How often a Bleed's damage is taken (and shown) while the hero moves. */
  const val BLEED_TICK = 0.25f

  /** The odds that a side cellar is laid out as a Trial Gauntlet (rolled per layout). */
  const val TRIAL_CHANCE = 0.35f

  fun timing(k: TrapKind): TrapTiming = when (k) {
    TrapKind.SPIKES -> TrapTiming(SPIKE_SAFE, SPIKE_WARN, SPIKE_UP)
    TrapKind.FIRE_JET -> TrapTiming(FIRE_IDLE, FIRE_CHARGE, FIRE_JET)
    TrapKind.CLEAVER -> TrapTiming(CLEAVER_REST, CLEAVER_TELEGRAPH, CLEAVER_IMPACT)
  }
  fun safeSeconds(k: TrapKind) = timing(k).safe
  fun warnSeconds(k: TrapKind) = timing(k).warn
  fun activeSeconds(k: TrapKind) = timing(k).active
  fun cycle(k: TrapKind) = timing(k).cycle

  /** What one strike (a spike strike, one tick of flame, a cleaver's slam) deals before armour, at area [level]. */
  fun hit(kind: TrapKind, level: Int): Float = CombatEngine.referenceHeroHp(level) * when (kind) {
    TrapKind.SPIKES -> SPIKE_SHARE
    TrapKind.FIRE_JET -> FIRE_SHARE
    TrapKind.CLEAVER -> CLEAVER_SHARE
  }

  /** A Bleed's damage per second of movement at area [level]. */
  fun bleedPerSecond(level: Int): Float = CombatEngine.referenceHeroHp(level) * BLEED_SHARE

  /**
   * Pattern A, the travelling-wave track: [rows] grate rows in the order a hero crosses them. Row i's beat lags row 0's by
   * i × [WAVE_ROW_DELAY], so its safe window opens half a second after the row behind it: the two-row pocket rolls forward along
   * the track and a hero steps, waits, and steps again inside it. Row 0 is safe from [start] s on the clock.
   */
  fun travelingWave(rows: List<Area>, level: Int, start: Float = 0f, stage: Int = 0): List<FloorTrap> = rows.mapIndexed { i, box ->
    FloorTrap(
      TrapKind.SPIKES, box, -(start + i * WAVE_ROW_DELAY), level, timing = WAVE_TIMING, pattern = TrapPattern.TRAVELING_WAVE, row = i, col = 0,
      stage = stage,
    )
  }

  /** When row [i] of a wave that starts at [start] next opens its safe window: the pocket reaches it then. */
  fun waveOpens(i: Int, start: Float = 0f): Float = start + i * WAVE_ROW_DELAY

  /** Session 42: the way a hero crosses a gauntlet stage (row 0 is the first they meet). */
  enum class Heading(val step: Vec2) { EAST(Vec2(1f, 0f)), WEST(Vec2(-1f, 0f)), NORTH(Vec2(0f, -1f)), SOUTH(Vec2(0f, 1f)) }

  /** [count] rows of [length] tiles across the band [from]..[to] (perpendicular to the heading), starting at [start] along it. */
  fun rowsAlong(heading: Heading, start: Float, count: Int, length: Float, from: Float, to: Float): List<Area> = (0 until count).map { i ->
    val a = start + heading.step.x * i * length + heading.step.y * i * length
    val b = a + (heading.step.x + heading.step.y) * length
    val lo = minOf(a, b)
    val hi = maxOf(a, b)
    if (heading == Heading.EAST || heading == Heading.WEST) Area(lo, from, hi, to) else Area(from, lo, to, hi)
  }

  /**
   * Pattern B, the alternating checkerboard: a plaza of [cell]-tile squares, [rows] deep along [heading] and [cols] across, filling
   * the box from ([left], [top]). Row 0 is the first a hero meets. Even squares ((row + col) % 2 == 0) keep the default spike beat;
   * odd squares run [CHECKER_SHIFT] behind, so the moment one parity trembles the other has just gone safe.
   */
  fun checkerboard(left: Float, top: Float, cols: Int, rows: Int, cell: Float, level: Int, heading: Heading, stage: Int = 0): List<FloorTrap> {
    val out = ArrayList<FloorTrap>(cols * rows)
    val along = heading == Heading.EAST || heading == Heading.WEST
    val deep = rows * cell
    for (r in 0 until rows) for (c in 0 until cols) {
      // Distance along the heading from the plaza's near edge, and across it.
      val d = when (heading) {
        Heading.EAST, Heading.SOUTH -> r * cell
        Heading.WEST, Heading.NORTH -> deep - (r + 1) * cell
      }
      val box = if (along) Area(left + d, top + c * cell, left + d + cell, top + (c + 1) * cell)
      else Area(left + c * cell, top + d, left + (c + 1) * cell, top + d + cell)
      val odd = (r + c) % 2 == 1
      out += FloorTrap(TrapKind.SPIKES, box, if (odd) -CHECKER_SHIFT else 0f, level, pattern = TrapPattern.CHECKERBOARD, row = r, col = c, stage = stage)
    }
    return out
  }

  /** Session 41's signature: rows west → east, or south → north. */
  fun checkerboard(left: Float, top: Float, cols: Int, rows: Int, cell: Float, level: Int, rowsAlongX: Boolean): List<FloorTrap> =
    checkerboard(left, top, cols, rows, cell, level, if (rowsAlongX) Heading.EAST else Heading.NORTH)

  /** A Giant Guillotine Cleaver over the iron slot [slot]; its beat is shifted by [offset] s. */
  fun cleaver(slot: Area, level: Int, offset: Float, stage: Int = 0): FloorTrap = FloorTrap(TrapKind.CLEAVER, slot, offset, level, stage = stage)

  /** A cleaver after a wave of [rows] rows that starts at [start]: at rest from the moment the pocket reaches the last row until the next wave. */
  private fun cleaverAfterWave(slot: Area, level: Int, rows: Int, start: Float = 0f, stage: Int = 0): FloorTrap =
    cleaver(slot, level, offset = -waveOpens(rows - 1, start), stage = stage)

  /** A cleaver before a wave that starts at [start]: it slams a second before the pocket opens and rests while the hero steps in. */
  private fun cleaverBeforeWave(slot: Area, level: Int, start: Float, stage: Int): FloorTrap =
    cleaver(slot, level, offset = -(start - CORNER_LEAD), stage = stage)

  /** How long before a wave's pocket opens the cleaver guarding its mouth has finished slamming and gone to rest. */
  const val CORNER_LEAD = 1.0f

  // ---- Session 42: every gauntlet is a two-stage, 90-degree dog-leg ----

  /**
   * Session 42: the centre line of a gauntlet, from the near edge of its first trap to the far edge of its last, through its corner.
   * Pure geometry, for tests and the web hook: [length] is how far a hero walks under threat, [turns] the angle (degrees) at each bend.
   */
  class Course(val waypoints: List<Vec2>) {
    val length: Float get() = waypoints.zipWithNext { a, b -> a.dist(b) }.sum()
    val turns: List<Float>
      get() = waypoints.windowed(3).map { (a, b, c) ->
        val u = (b - a).normalized()
        val v = (c - b).normalized()
        val cos = (u.x * v.x + u.y * v.y).coerceIn(-1f, 1f)
        (kotlin.math.acos(cos) * 180f / kotlin.math.PI.toFloat())
      }
    /** The longest straight leg: no single dash (5 tiles at most) can carry a hero over one. */
    val longestLeg: Float get() = waypoints.zipWithNext { a, b -> a.dist(b) }.max()
    val shortestLeg: Float get() = waypoints.zipWithNext { a, b -> a.dist(b) }.min()
  }

  /** The minimum walk through any gauntlet. */
  const val MIN_COURSE = 18f

  // ---- The Abbey Causeway (causeway-local tiles) ----
  /** Stage 1, the east bridge: two tiles wide (y 19–21), [BRIDGE_ROWS] rows of [WAVE_ROW] tiles from x [WAVE_FROM]. */
  const val BRIDGE_TOP = 19f
  const val BRIDGE_BOTTOM = 21f
  const val BRIDGE_ROWS = 8
  const val WAVE_ROW = 0.95f
  const val WAVE_FROM = 38.3f
  /** The 3 × 3 stone landing at the corner (x 46–49, y 18–21), where the Inquisition's sentries wait. */
  val LANDING = Area(46f, 18f, 49f, 21f)
  /** Stage 2, the north bridge: two tiles wide (x 47–49), climbing from the landing's top towards the gatehouse yard. */
  const val NORTH_LEFT = 47f
  const val NORTH_RIGHT = 49f
  /** The corner cleaver's slot at the north bridge's mouth, and where its first row starts. */
  const val NORTH_SLOT_BOTTOM = 17.9f
  const val NORTH_SLOT_TOP = 17.1f
  const val NORTH_FROM = 16.95f
  /** Stage 2's wave starts half a beat after stage 1's. */
  const val NORTH_START = 2.0f

  /**
   * Session 42: the Abbey Causeway's gauntlet, a dog-leg bridge over the fen and the only way to Gatekeeper Vesper. Stage 1 is the
   * east bridge's travelling wave (eight rows); a Guillotine Cleaver guards the corner turn off the stone landing; stage 2 is a second
   * eight-row wave climbing north, with a second cleaver at its end before the gatehouse yard.
   */
  fun causewayGauntlet(x: Float, level: Int): List<FloorTrap> {
    val east = rowsAlong(Heading.EAST, x + WAVE_FROM, BRIDGE_ROWS, WAVE_ROW, BRIDGE_TOP, BRIDGE_BOTTOM)
    val north = rowsAlong(Heading.NORTH, NORTH_FROM, BRIDGE_ROWS, WAVE_ROW, x + NORTH_LEFT, x + NORTH_RIGHT)
    val topOfNorth = north.last().top
    return travelingWave(east, level, stage = 1) +
      cleaverBeforeWave(Area(x + NORTH_LEFT, NORTH_SLOT_TOP, x + NORTH_RIGHT, NORTH_SLOT_BOTTOM), level, NORTH_START, stage = 2) +
      travelingWave(north, level, start = NORTH_START, stage = 2) +
      cleaverAfterWave(Area(x + NORTH_LEFT, topOfNorth - 0.9f, x + NORTH_RIGHT, topOfNorth - 0.1f), level, BRIDGE_ROWS, NORTH_START, stage = 2)
  }

  fun causewayCourse(x: Float): Course {
    val mid = (NORTH_LEFT + NORTH_RIGHT) / 2f
    val y = (BRIDGE_TOP + BRIDGE_BOTTOM) / 2f
    return Course(listOf(Vec2(x + WAVE_FROM, y), Vec2(x + mid, y), Vec2(x + mid, NORTH_FROM - BRIDGE_ROWS * WAVE_ROW - 0.1f)))
  }

  // ---- The Inquisitor's Court (lair-local tiles) ----
  /** Stage 2, the plaza before the gate corridor (x 5–9, y 18–22), crossed west → east (Session 41's plaza). */
  const val PLAZA_LEFT = 5f
  const val PLAZA_TOP = 18f
  const val PLAZA_SIZE = 4
  /** Stage 1, the plaza under the antechamber hall (x 1–5, y 7–11), crossed north → south. */
  const val PLAZA1_LEFT = 1f
  const val PLAZA1_TOP = 7f
  /** The dog-leg between them: a two-wide stone lane south (x 2–4, y 11–21), then east (x 4–5, y 19–21) into stage 2. */
  const val LANE_LEFT = 2f
  const val LANE_RIGHT = 4f
  /** The twin staggered cleavers at the corner: one across the south lane, one across the turn east, a second apart. */
  const val TWIN_STAGGER = 1.0f

  /**
   * Session 42: the Inquisitor's Court, two 4 × 4 alternating checkerboards on a dog-leg. Stage 1 lies under the antechamber hall and
   * is walked south, with two of the Inquisitor's guards on it; the stone lane then turns east past twin staggered Guillotine Cleavers
   * into stage 2, which leads to the gate corridor and Vane.
   */
  fun courtGauntlet(originX: Float, level: Int): List<FloorTrap> =
    checkerboard(originX + PLAZA1_LEFT, PLAZA1_TOP, PLAZA_SIZE, PLAZA_SIZE, 1f, level, Heading.SOUTH, stage = 1) +
      cleaver(Area(originX + LANE_LEFT, 17.1f, originX + LANE_RIGHT, 17.9f), level, offset = 0f, stage = 2) +
      cleaver(Area(originX + 4.1f, 19f, originX + 4.9f, 21f), level, offset = -TWIN_STAGGER, stage = 2) +
      checkerboard(originX + PLAZA_LEFT, PLAZA_TOP, PLAZA_SIZE, PLAZA_SIZE, 1f, level, Heading.EAST, stage = 2)

  fun courtCourse(originX: Float): Course {
    val lane = (LANE_LEFT + LANE_RIGHT) / 2f
    val y = PLAZA_TOP + PLAZA_SIZE / 2f
    return Course(listOf(Vec2(originX + lane, PLAZA1_TOP), Vec2(originX + lane, y), Vec2(originX + PLAZA_LEFT + PLAZA_SIZE, y)))
  }

  // ---- Trial cellars ----
  /** Wing 1's travelling wave: [CELLAR_ROWS] one-tile rows across its three-tile width. */
  const val CELLAR_ROWS = 8
  /** Wing 2's checkerboard: [CELLAR_CHECKER_ROWS] squares deep (westward) and three across. */
  const val CELLAR_CHECKER_ROWS = 6

  /**
   * Session 42: a Trial Gauntlet cellar is an L. Wing 1 ([Cellar.wing1]) runs north out of the great hall as a travelling-wave
   * corridor; at the corner ([Cellar.corner]) it turns west into Wing 2 ([Cellar.wing2]), an alternating checkerboard that ends at a
   * Guillotine Cleaver over the back vault's threshold, before the Reliquary chest.
   */
  fun cellarGauntlet(c: Cellar, level: Int): List<FloorTrap> {
    val w1 = c.wing1
    val w2 = c.wing2
    val rows = rowsAlong(Heading.NORTH, w1.bottom, CELLAR_ROWS, 1f, w1.left, w1.right)
    val checkerLeft = w2.right - CELLAR_CHECKER_ROWS
    return travelingWave(rows, level, stage = 1) +
      checkerboard(checkerLeft, w2.top, (w2.bottom - w2.top).toInt(), CELLAR_CHECKER_ROWS, 1f, level, Heading.WEST, stage = 2) +
      cleaver(Area(w2.left + 0.1f, w2.top, w2.left + 0.9f, w2.bottom), level, offset = -1.0f, stage = 2)
  }

  fun cellarCourse(c: Cellar): Course {
    val x = (c.wing1.left + c.wing1.right) / 2f
    val y = (c.wing2.top + c.wing2.bottom) / 2f
    return Course(listOf(Vec2(x, c.wing1.bottom), Vec2(x, y), Vec2(c.wing2.left + 0.1f, y)))
  }
}
