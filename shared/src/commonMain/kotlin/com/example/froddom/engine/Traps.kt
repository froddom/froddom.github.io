package com.example.froddom.engine

import kotlin.math.floor

/**
 * Session 39: the kinds of timed floor trap (PoE Trials style). Session 41 appends the Giant Guillotine [CLEAVER]: a notched iron blade
 * over a floor slot that is winched up in telegraph and slams down, leaving the hero Bleeding (Session 43: a 1.2 s telegraph, a 0.7 s slam).
 */
enum class TrapKind { SPIKES, FIRE_JET, CLEAVER }

/**
 * Session 43: the two layouts 2 × 2 spike plates are laid in, both on the heavy 5.2 s mechanical cycle with two banks half a cycle apart
 * (Session 41's smoothly rippling travelling wave is gone).
 */
enum class TrapPattern {
  /** A two-tile bridge (or a wider wing) of 2 × 2 plates in sections that alternate Bank A, Bank B, Bank A, ... */
  BANKED_BRIDGE,
  /** A hall of 2 × 2 plates whose even and odd ((row + col) % 2) plates are Bank A and Bank B. */
  CHECKERBOARD,
}

/** Session 41: a trap's beat: [safe] s at rest, [warn] s of telegraph, [active] s striking. */
data class TrapTiming(val safe: Float, val warn: Float, val active: Float) {
  val cycle: Float get() = safe + warn + active
}

/**
 * Where a trap is in its beat. Spike plates: [SAFE] (locked flat) → [WARNING] (the ratchet shivers, amber sparks crack) → [ACTIVE]
 * (EXPOSED: spikes slammed up and held). Fire jets: [SAFE] (the nozzle smoulders) → [WARNING] (amber sparks gather) → [ACTIVE] (the flame).
 * Only [ACTIVE] hurts: a WARNING plate is still safe to stand on.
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
  /** Session 43: a spike plate's mechanical bank: 0 = Bank A, 1 = Bank B (half a cycle behind); -1 for cleavers and fire jets. */
  val bank: Int = -1,
) {
  /** Session 43: does it hurt at [time]? Only an EXPOSED plate (or a slamming blade, a burning lane) does. */
  fun harmful(time: Float): Boolean = phaseAt(time) == TrapPhase.ACTIVE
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
 * Session 39: the trap rules and layouts. Session 43 (real-device playtesting) replaced the quick 4 s beat and the rippling wave with a
 * heavy, rusty mechanical cycle of [BEAT] 5.2 s: [SPIKE_SAFE] 2.6 s locked flat → [SPIKE_WARN] 1.2 s ratchet shiver → [SPIKE_UP] 1.4 s
 * EXPOSED. Spike plates are 2 × 2 tiles ([PLATE]) in two banks, Bank B half a cycle ([BANK_SHIFT]) behind Bank A: while A is exposed B
 * is already flat, and the moment A drops flat both are harmless for a full [SAFE_OVERLAP] 1.2 s while B shivers, which is the beat to
 * step from B onto A (and the same again half a cycle later from A onto B). A spike strike lands once per cycle for a share of an
 * on-level hero's HP ([CombatEngine.referenceHeroHp]) and slows briefly. Fire jets (no longer laid anywhere) keep Session 39's 4 s beat.
 * There are none in the Shattered Crown Rifts.
 */
object Traps {
  /** Session 43: the one mechanical cycle every plate and blade keeps. */
  const val BEAT = 5.2f
  const val SPIKE_SAFE = 2.6f
  const val SPIKE_WARN = 1.2f
  const val SPIKE_UP = 1.4f
  const val FIRE_IDLE = 2.0f
  const val FIRE_CHARGE = 0.8f
  const val FIRE_JET = 1.2f

  /** Session 43: a spike plate's side, in tiles (Session 41's grates were 1 × 1). */
  const val PLATE = 2f
  /** Bank B runs this far behind Bank A: half a cycle. */
  const val BANK_SHIFT = BEAT / 2f
  /** How long, twice a cycle, both banks are harmless at once: one bank just flat, the other shivering in its warning. */
  const val SAFE_OVERLAP = SPIKE_WARN
  val SPIKE_TIMING = TrapTiming(SPIKE_SAFE, SPIKE_WARN, SPIKE_UP)

  /** A spike strike's share of an on-level hero's Max HP, the slow it leaves (move speed ×) and for how long. */
  const val SPIKE_SHARE = 0.16f
  const val SPIKE_SLOW = 0.55f
  const val SPIKE_SLOW_SECONDS = 1.1f
  /** A fire jet's burn: this share of an on-level hero's Max HP every [FIRE_TICK] s inside the lane. */
  const val FIRE_SHARE = 0.07f
  const val FIRE_TICK = 0.3f

  /** Session 43: the cleaver: 1.2 s winched up in telegraph, 0.7 s slammed flush on its slot, the rest of the cycle hanging at rest. */
  const val CLEAVER_TELEGRAPH = 1.2f
  const val CLEAVER_IMPACT = 0.7f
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
    TrapKind.SPIKES -> SPIKE_TIMING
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

  /** Session 43: a plate of [bank] (0 = A, 1 = B) on a bank pair whose Bank A goes flat at [start] s on the clock. */
  fun plate(box: Area, level: Int, bank: Int, start: Float, pattern: TrapPattern, row: Int, col: Int, stage: Int): FloorTrap =
    FloorTrap(TrapKind.SPIKES, box, -(start + bank * BANK_SHIFT), level, timing = SPIKE_TIMING, pattern = pattern, row = row, col = col, stage = stage, bank = bank)

  /**
   * Session 43: a banked bridge: [sections] in the order a hero crosses them (each a 2 × 2 plate, or a row of them across a wider wing:
   * every plate of a section shares its bank), alternating Bank A, Bank B, ... from the first. Bank A goes flat at [start] s.
   */
  fun bankedBridge(sections: List<List<Area>>, level: Int, start: Float = 0f, stage: Int = 0): List<FloorTrap> =
    sections.flatMapIndexed { i, row -> row.mapIndexed { c, box -> plate(box, level, i % 2, start, TrapPattern.BANKED_BRIDGE, i, c, stage) } }

  /** One 2 × 2 plate per section ([bankedBridge] over a two-tile bridge). */
  fun bridge(plates: List<Area>, level: Int, start: Float = 0f, stage: Int = 0): List<FloorTrap> = bankedBridge(plates.map { listOf(it) }, level, start, stage)

  /** When Bank [bank] of a pair whose Bank A goes flat at [start] next drops flat (seconds on the clock, within the first cycle). */
  fun bankOpens(bank: Int, start: Float = 0f): Float = start + bank * BANK_SHIFT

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

  /** Session 43: [rowsAlong] cut across into [PLATE]-wide plates (a four-tile wing gets two plates a row). */
  fun sectionsAlong(heading: Heading, start: Float, count: Int, from: Float, to: Float): List<List<Area>> =
    rowsAlong(heading, start, count, PLATE, from, to).map { r ->
      val across = ((to - from) / PLATE).toInt().coerceAtLeast(1)
      (0 until across).map { c ->
        val lo = from + c * PLATE
        val hi = if (c == across - 1) to else lo + PLATE
        if (heading == Heading.EAST || heading == Heading.WEST) Area(r.left, lo, r.right, hi) else Area(lo, r.top, hi, r.bottom)
      }
    }

  /**
   * The alternating checkerboard: a hall of [cell]-tile plates (Session 43: [PLATE], 2 × 2), [rows] deep along [heading] and [cols]
   * across, filling the box from ([left], [top]). Row 0 is the first a hero meets. Even plates ((row + col) % 2 == 0) are Bank A, odd
   * ones Bank B, half a cycle behind: one bank is always flat, and both are for 1.2 s twice a cycle.
   */
  fun checkerboard(
    left: Float, top: Float, cols: Int, rows: Int, cell: Float, level: Int, heading: Heading, stage: Int = 0, start: Float = 0f,
  ): List<FloorTrap> {
    val out = ArrayList<FloorTrap>(cols * rows)
    val along = heading == Heading.EAST || heading == Heading.WEST
    val deep = rows * cell
    for (r in 0 until rows) for (c in 0 until cols) {
      // Distance along the heading from the hall's near edge, and across it.
      val d = when (heading) {
        Heading.EAST, Heading.SOUTH -> r * cell
        Heading.WEST, Heading.NORTH -> deep - (r + 1) * cell
      }
      val box = if (along) Area(left + d, top + c * cell, left + d + cell, top + (c + 1) * cell)
      else Area(left + c * cell, top + d, left + (c + 1) * cell, top + d + cell)
      out += plate(box, level, (r + c) % 2, start, TrapPattern.CHECKERBOARD, r, c, stage)
    }
    return out
  }

  /** Session 41's signature: rows west → east, or south → north. */
  fun checkerboard(left: Float, top: Float, cols: Int, rows: Int, cell: Float, level: Int, rowsAlongX: Boolean): List<FloorTrap> =
    checkerboard(left, top, cols, rows, cell, level, if (rowsAlongX) Heading.EAST else Heading.NORTH)

  /** A Giant Guillotine Cleaver over the iron slot [slot]; its beat is shifted by [offset] s. */
  fun cleaver(slot: Area, level: Int, offset: Float, stage: Int = 0): FloorTrap = FloorTrap(TrapKind.CLEAVER, slot, offset, level, stage = stage)

  /** A cleaver after a banked bridge: at rest from the moment its last plate (of bank [lastBank]) drops flat. */
  private fun cleaverAfterBanks(slot: Area, level: Int, lastBank: Int, start: Float = 0f, stage: Int = 0): FloorTrap =
    cleaver(slot, level, offset = -bankOpens(lastBank, start), stage = stage)

  /** A cleaver before a bridge whose Bank A goes flat at [start]: it has slammed and gone to rest [CORNER_LEAD] s before. */
  private fun cleaverBeforeBanks(slot: Area, level: Int, start: Float, stage: Int): FloorTrap =
    cleaver(slot, level, offset = -(start - CORNER_LEAD), stage = stage)

  /** How long before a bridge's Bank A drops flat the cleaver guarding its mouth has finished slamming and gone to rest. */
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
  /** Stage 1, the east bridge: two tiles wide (y 19–21), [BRIDGE_ROWS] 2 × 2 plates from x [BRIDGE_FROM]. */
  const val BRIDGE_TOP = 19f
  const val BRIDGE_BOTTOM = 21f
  const val BRIDGE_ROWS = 4
  const val BRIDGE_FROM = 38f
  /** The 3 × 3 stone landing at the corner (x 46–49, y 18–21), where the Inquisition's sentries wait. */
  val LANDING = Area(46f, 18f, 49f, 21f)
  /** Stage 2, the north bridge: two tiles wide (x 47–49), climbing from the landing's top towards the gatehouse yard. */
  const val NORTH_LEFT = 47f
  const val NORTH_RIGHT = 49f
  /** The corner cleaver's slot at the north bridge's mouth, and where its first plate starts. */
  const val NORTH_SLOT_BOTTOM = 17.9f
  const val NORTH_SLOT_TOP = 17.1f
  const val NORTH_FROM = 16.9f
  /** Stage 2's Bank A drops flat a second after stage 1's. */
  const val NORTH_START = 1.0f

  /**
   * Session 42: the Abbey Causeway's gauntlet, a dog-leg bridge over the fen and the only way to Gatekeeper Vesper. Session 43: stage 1
   * is the east bridge's four banked 2 × 2 plates; a Guillotine Cleaver guards the corner turn off the stone landing; stage 2 is four more
   * plates climbing north, with a second cleaver at its end before the gatehouse yard.
   */
  fun causewayGauntlet(x: Float, level: Int): List<FloorTrap> {
    val east = rowsAlong(Heading.EAST, x + BRIDGE_FROM, BRIDGE_ROWS, PLATE, BRIDGE_TOP, BRIDGE_BOTTOM)
    val north = rowsAlong(Heading.NORTH, NORTH_FROM, BRIDGE_ROWS, PLATE, x + NORTH_LEFT, x + NORTH_RIGHT)
    val topOfNorth = north.last().top
    return bridge(east, level, stage = 1) +
      cleaverBeforeBanks(Area(x + NORTH_LEFT, NORTH_SLOT_TOP, x + NORTH_RIGHT, NORTH_SLOT_BOTTOM), level, NORTH_START, stage = 2) +
      bridge(north, level, start = NORTH_START, stage = 2) +
      cleaverAfterBanks(Area(x + NORTH_LEFT, topOfNorth - 0.9f, x + NORTH_RIGHT, topOfNorth - 0.1f), level, (BRIDGE_ROWS - 1) % 2, NORTH_START, stage = 2)
  }

  fun causewayCourse(x: Float): Course {
    val mid = (NORTH_LEFT + NORTH_RIGHT) / 2f
    val y = (BRIDGE_TOP + BRIDGE_BOTTOM) / 2f
    return Course(listOf(Vec2(x + BRIDGE_FROM, y), Vec2(x + mid, y), Vec2(x + mid, NORTH_FROM - BRIDGE_ROWS * PLATE - 0.1f)))
  }

  // ---- The Inquisitor's Court (lair-local tiles) ----
  /** Stage 2, the hall before the gate corridor (x 5–9, y 18–22), crossed west → east: 2 × 2 plates of 2 × 2 tiles. */
  const val PLAZA_LEFT = 5f
  const val PLAZA_TOP = 18f
  /** Its side in tiles. */
  const val PLAZA_SIZE = 4
  /** Stage 1, the hall under the antechamber (x 1–5, y 7–11), crossed north → south. */
  const val PLAZA1_LEFT = 1f
  const val PLAZA1_TOP = 7f
  /** The dog-leg between them: a two-wide stone lane south (x 2–4, y 11–21), then east (x 4–5, y 19–21) into stage 2. */
  const val LANE_LEFT = 2f
  const val LANE_RIGHT = 4f
  /** The twin staggered cleavers at the corner: one across the south lane, one across the turn east, a second apart. */
  const val TWIN_STAGGER = 1.0f

  /**
   * Session 42: the Inquisitor's Court, two alternating checkerboards on a dog-leg (Session 43: each 2 × 2 plates of 2 × 2 tiles). Stage 1
   * lies under the antechamber hall and is walked south, with two of the Inquisitor's guards on it; the stone lane then turns east past twin
   * staggered Guillotine Cleavers into stage 2, which leads to the gate corridor and Vane.
   */
  fun courtGauntlet(originX: Float, level: Int): List<FloorTrap> {
    val n = PLAZA_SIZE / PLATE.toInt()
    return checkerboard(originX + PLAZA1_LEFT, PLAZA1_TOP, n, n, PLATE, level, Heading.SOUTH, stage = 1) +
      cleaver(Area(originX + LANE_LEFT, 17.1f, originX + LANE_RIGHT, 17.9f), level, offset = 0f, stage = 2) +
      cleaver(Area(originX + 4.1f, 19f, originX + 4.9f, 21f), level, offset = -TWIN_STAGGER, stage = 2) +
      checkerboard(originX + PLAZA_LEFT, PLAZA_TOP, n, n, PLATE, level, Heading.EAST, stage = 2)
  }

  fun courtCourse(originX: Float): Course {
    val lane = (LANE_LEFT + LANE_RIGHT) / 2f
    val y = PLAZA_TOP + PLAZA_SIZE / 2f
    return Course(listOf(Vec2(originX + lane, PLAZA1_TOP), Vec2(originX + lane, y), Vec2(originX + PLAZA_LEFT + PLAZA_SIZE, y)))
  }

  // ---- Trial cellars ----
  /** Wing 1's banked bridge: [CELLAR_ROWS] sections of two 2 × 2 plates across its four-tile width. */
  const val CELLAR_ROWS = 4
  /** Wing 2's checkerboard: [CELLAR_CHECKER_ROWS] plates deep (westward) and [CELLAR_CHECKER_COLS] across its four-tile height. */
  const val CELLAR_CHECKER_ROWS = 3
  const val CELLAR_CHECKER_COLS = 2

  /**
   * Session 42: a Trial Gauntlet cellar is an L. Wing 1 ([Cellar.wing1]) runs north out of the great hall as a banked bridge; at the
   * corner ([Cellar.corner]) it turns west into Wing 2 ([Cellar.wing2]), an alternating checkerboard that ends at a Guillotine Cleaver
   * over the back vault's threshold, before the Reliquary chest. Session 43: both wings are four tiles wide, for the 2 × 2 plates.
   */
  fun cellarGauntlet(c: Cellar, level: Int): List<FloorTrap> {
    val w1 = c.wing1
    val w2 = c.wing2
    val checkerLeft = w2.right - CELLAR_CHECKER_ROWS * PLATE
    return bankedBridge(sectionsAlong(Heading.NORTH, w1.bottom, CELLAR_ROWS, w1.left, w1.right), level, stage = 1) +
      checkerboard(checkerLeft, w2.top, CELLAR_CHECKER_COLS, CELLAR_CHECKER_ROWS, PLATE, level, Heading.WEST, stage = 2) +
      cleaver(Area(w2.left + 0.1f, w2.top, w2.left + 0.9f, w2.bottom), level, offset = -1.0f, stage = 2)
  }

  fun cellarCourse(c: Cellar): Course {
    val x = (c.wing1.left + c.wing1.right) / 2f
    val y = (c.wing2.top + c.wing2.bottom) / 2f
    return Course(listOf(Vec2(x, c.wing1.bottom), Vec2(x, y), Vec2(c.wing2.left + 0.1f, y)))
  }

  // ---- Session 43: the Trap Proving Ground (proving-local tiles, see [ProvingGround]) ----

  /** Course 1: a 28-tile, two-wide bridge of fourteen banked 2 × 2 plates (y 6–8, x 8–36). */
  const val PG_BRIDGE_TOP = 6f
  const val PG_BRIDGE_FROM = 8f
  const val PG_BRIDGE_PLATES = 14
  /** Course 2: two 8 × 6 checkerboard halls (4 × 3 plates each) with a stone rest landing between (y 21–27). */
  const val PG_HALL_TOP = 21f
  const val PG_HALL_A = 10f
  const val PG_HALL_B = 22f
  const val PG_HALL_LONG = 4
  const val PG_HALL_WIDE = 3
  /** Course 3: a two-wide lane (y 38–40) of cleavers and banked plates, with two stone landings where slow guards patrol. */
  const val PG_LANE_TOP = 38f
  val PG_LANE_PLATES: List<Float> = listOf(11f, 13f, 20f, 22f, 24f, 31f, 33f)
  val PG_CLEAVER_SLOTS: List<Float> = listOf(10.1f, 19.1f, 30.1f, 35.1f)
  /** The cleavers in Course 3 drop one after another, this far apart, so the lane never slams all at once. */
  const val PG_CLEAVER_STAGGER = 1.3f

  /** Session 43: the Proving Ground's three courses, laid at proving-local x 0 = [x]. Traps are scaled to [level]. */
  fun provingGround(x: Float, level: Int): List<FloorTrap> {
    val bridge = rowsAlong(Heading.EAST, x + PG_BRIDGE_FROM, PG_BRIDGE_PLATES, PLATE, PG_BRIDGE_TOP, PG_BRIDGE_TOP + PLATE)
    val halls = listOf(PG_HALL_A, PG_HALL_B).flatMap { left ->
      checkerboard(x + left, PG_HALL_TOP, PG_HALL_WIDE, PG_HALL_LONG, PLATE, level, Heading.EAST, stage = 2)
    }
    val lane = PG_LANE_PLATES.mapIndexed { i, left -> Area(x + left, PG_LANE_TOP, x + left + PLATE, PG_LANE_TOP + PLATE) }
    val laneTraps = lane.mapIndexed { i, box -> plate(box, level, i % 2, 0f, TrapPattern.BANKED_BRIDGE, i, 0, 3) }
    val blades = PG_CLEAVER_SLOTS.mapIndexed { i, sx ->
      cleaver(Area(x + sx, PG_LANE_TOP, x + sx + 0.8f, PG_LANE_TOP + PLATE), level, offset = -i * PG_CLEAVER_STAGGER, stage = 3)
    }
    return bridge(bridge, level, stage = 1) + halls + laneTraps + blades
  }

  /** The three courses' centre lines (each 24–32 tiles from its first trap to its goal platform). */
  fun provingCourses(x: Float): List<Course> = listOf(
    Course(listOf(Vec2(x + PG_BRIDGE_FROM, PG_BRIDGE_TOP + 1f), Vec2(x + PG_BRIDGE_FROM + PG_BRIDGE_PLATES * PLATE, PG_BRIDGE_TOP + 1f))),
    Course(listOf(Vec2(x + PG_HALL_A, PG_HALL_TOP + 3f), Vec2(x + PG_HALL_B + PG_HALL_LONG * PLATE + 8f, PG_HALL_TOP + 3f))),
    Course(listOf(Vec2(x + PG_CLEAVER_SLOTS.first(), PG_LANE_TOP + 1f), Vec2(x + 37f, PG_LANE_TOP + 1f))),
  )
}
