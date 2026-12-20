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
  fun travelingWave(rows: List<Area>, level: Int, start: Float = 0f): List<FloorTrap> = rows.mapIndexed { i, box ->
    FloorTrap(TrapKind.SPIKES, box, -(start + i * WAVE_ROW_DELAY), level, timing = WAVE_TIMING, pattern = TrapPattern.TRAVELING_WAVE, row = i, col = 0)
  }

  /** When row [i] of a wave that starts at [start] next opens its safe window: the pocket reaches it then. */
  fun waveOpens(i: Int, start: Float = 0f): Float = start + i * WAVE_ROW_DELAY

  /**
   * Pattern B, the alternating checkerboard: a [cols] × [rows] plaza of [cell]-tile squares from ([left], [top]). Row 0 is the
   * first a hero meets, at the edge given by [rowsAlongX] (true: rows run west → east, false: south → north from [top] + rows × cell).
   * Even squares ((row + col) % 2 == 0) keep the default spike beat; odd squares run [CHECKER_SHIFT] behind, so the moment one
   * parity trembles the other has just gone safe.
   */
  fun checkerboard(left: Float, top: Float, cols: Int, rows: Int, cell: Float, level: Int, rowsAlongX: Boolean): List<FloorTrap> {
    val out = ArrayList<FloorTrap>(cols * rows)
    for (r in 0 until rows) for (c in 0 until cols) {
      val box = if (rowsAlongX) Area(left + r * cell, top + c * cell, left + (r + 1) * cell, top + (c + 1) * cell)
      else Area(left + c * cell, top + (rows - 1 - r) * cell, left + (c + 1) * cell, top + (rows - r) * cell)
      val odd = (r + c) % 2 == 1
      out += FloorTrap(TrapKind.SPIKES, box, if (odd) -CHECKER_SHIFT else 0f, level, pattern = TrapPattern.CHECKERBOARD, row = r, col = c)
    }
    return out
  }

  /** A Giant Guillotine Cleaver over the iron slot [slot]; its beat is shifted by [offset] s. */
  fun cleaver(slot: Area, level: Int, offset: Float): FloorTrap = FloorTrap(TrapKind.CLEAVER, slot, offset, level)

  /** The Causeway's east bridge, narrowed to two tiles (causeway-local y 19–21) where the grates lie. */
  const val BRIDGE_TOP = 19f
  const val BRIDGE_BOTTOM = 21f
  /** How many grate rows the bridge's travelling wave has, each [WAVE_ROW] tiles long, from causeway-local x [WAVE_FROM]. */
  const val BRIDGE_ROWS = 7
  const val WAVE_ROW = 0.95f
  const val WAVE_FROM = 38.3f

  /**
   * The Abbey Causeway's gauntlet (Pattern A): the east bridge (causeway-local x 38–46) is the only way to the gatehouse yard, where
   * Gatekeeper Vesper holds the Abbey postern. Seven grate rows across its two-tile width carry the travelling wave east, and a
   * Guillotine Cleaver guards the bridge's end, timed to slam just before the pocket reaches it, so a hero who keeps to the rhythm
   * walks under a resting blade.
   */
  fun causewayGauntlet(x: Float, level: Int): List<FloorTrap> {
    val rows = (0 until BRIDGE_ROWS).map { i -> Area(x + WAVE_FROM + i * WAVE_ROW, BRIDGE_TOP, x + WAVE_FROM + (i + 1) * WAVE_ROW, BRIDGE_BOTTOM) }
    val end = x + WAVE_FROM + BRIDGE_ROWS * WAVE_ROW
    return travelingWave(rows, level) + cleaverAfterWave(Area(end + 0.1f, BRIDGE_TOP, end + 0.95f, BRIDGE_BOTTOM), level, BRIDGE_ROWS)
  }

  /** A cleaver after a wave of [rows] rows: at rest from the moment the pocket reaches the last row until the next wave starts. */
  private fun cleaverAfterWave(slot: Area, level: Int, rows: Int): FloorTrap {
    val opens = waveOpens(rows - 1)
    return cleaver(slot, level, offset = -opens)
  }

  /** The Court's plaza (lair-local x 5–9, y 18–22): a 4 × 4 checkerboard, then the cleaver's slot in the gate corridor. */
  const val PLAZA_LEFT = 5f
  const val PLAZA_TOP = 18f
  const val PLAZA_SIZE = 4

  /**
   * The Inquisitor's Court (Pattern B): the antechamber narrows into a stone plaza of 4 × 4 alternating grates, where the
   * Inquisitor's guards wait, and a Guillotine Cleaver hangs over the corridor to the gate, so the way to High Inquisitor Vane is a
   * Trial too.
   */
  fun courtGauntlet(originX: Float, level: Int): List<FloorTrap> =
    checkerboard(originX + PLAZA_LEFT, PLAZA_TOP, PLAZA_SIZE, PLAZA_SIZE, 1f, level, rowsAlongX = true) +
      cleaver(Area(originX + 9.1f, 19f, originX + 9.9f, 21f), level, offset = -1.0f)

  /**
   * A Trial Gauntlet cellar: the passage to its back vault ([Cellar.gauntlet], 5 tiles wide, walked south → north) holds either
   * Pattern A (a travelling wave of seven grate rows) or Pattern B (a 5 × 4 checkerboard), with a Guillotine Cleaver over the vault's
   * threshold either way.
   */
  fun cellarGauntlet(c: Cellar, level: Int, pattern: TrapPattern): List<FloorTrap> {
    val g = c.gauntlet
    val slot = Area(g.left, g.top + 0.08f, g.right, g.top + 0.9f)
    return when (pattern) {
      TrapPattern.TRAVELING_WAVE -> {
        val rows = (0 until CELLAR_ROWS).map { i -> Area(g.left, g.bottom - (i + 1) * 1f, g.right, g.bottom - i * 1f) }
        travelingWave(rows, level) + cleaverAfterWave(slot, level, CELLAR_ROWS)
      }
      TrapPattern.CHECKERBOARD ->
        checkerboard(g.left, g.top + 2f, 5, 4, 1f, level, rowsAlongX = false) + cleaver(slot, level, offset = -1.0f)
    }
  }

  /** A cellar wave's rows: the passage's 8 tiles less the cleaver's threshold. */
  const val CELLAR_ROWS = 7

  /** Which pattern a Trial cellar takes on its [n]th Trial layout: they alternate, starting from the cellar's own index. */
  fun cellarPattern(index: Int, n: Int): TrapPattern = if ((index + n) % 2 == 0) TrapPattern.TRAVELING_WAVE else TrapPattern.CHECKERBOARD
}
