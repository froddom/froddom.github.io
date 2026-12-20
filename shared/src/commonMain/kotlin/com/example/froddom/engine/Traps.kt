package com.example.froddom.engine

import kotlin.math.floor

/** Session 39: the two kinds of timed floor trap (PoE Trials style). */
enum class TrapKind { SPIKES, FIRE_JET }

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
class FloorTrap(val kind: TrapKind, val box: Area, val offset: Float, val level: Int, val nozzle: Vec2? = null) {
  val cycle: Float get() = Traps.cycle(kind)

  /** Seconds into the current beat at [time]. */
  fun beat(time: Float): Float = (time + offset).let { t -> t - floor(t / cycle) * cycle }

  /** Which beat [time] falls in (a spike grate strikes a hero at most once per beat). */
  fun beatIndex(time: Float): Long = floor((time + offset) / cycle).toLong()

  fun phaseAt(time: Float): TrapPhase {
    val b = beat(time)
    val safe = Traps.safeSeconds(kind)
    return when {
      b < safe -> TrapPhase.SAFE
      b < safe + Traps.warnSeconds(kind) -> TrapPhase.WARNING
      else -> TrapPhase.ACTIVE
    }
  }

  /** 0..1 through the current phase at [time]. */
  fun phaseProgress(time: Float): Float {
    val b = beat(time)
    val safe = Traps.safeSeconds(kind)
    val warn = Traps.warnSeconds(kind)
    return when (phaseAt(time)) {
      TrapPhase.SAFE -> b / safe
      TrapPhase.WARNING -> (b - safe) / warn
      TrapPhase.ACTIVE -> (b - safe - warn) / Traps.activeSeconds(kind)
    }.coerceIn(0f, 1f)
  }

  /** Does a body of [radius] at [p] stand on the trap? (Its centre must be over the plate, give or take a little of its body.) */
  fun covers(p: Vec2, radius: Float = 0f): Boolean {
    val m = radius * 0.5f
    return p.x >= box.left - m && p.x <= box.right + m && p.y >= box.top - m && p.y <= box.bottom + m
  }

  val center: Vec2 get() = Vec2((box.left + box.right) / 2f, (box.top + box.bottom) / 2f)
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

  /** The odds that a side cellar is laid out as a Trial Gauntlet (rolled per layout). */
  const val TRIAL_CHANCE = 0.35f

  fun safeSeconds(k: TrapKind) = if (k == TrapKind.SPIKES) SPIKE_SAFE else FIRE_IDLE
  fun warnSeconds(k: TrapKind) = if (k == TrapKind.SPIKES) SPIKE_WARN else FIRE_CHARGE
  fun activeSeconds(k: TrapKind) = if (k == TrapKind.SPIKES) SPIKE_UP else FIRE_JET
  fun cycle(k: TrapKind) = safeSeconds(k) + warnSeconds(k) + activeSeconds(k)

  /** What one strike (a spike strike, or one tick of flame) deals before armour, at area [level]. */
  fun hit(kind: TrapKind, level: Int): Float =
    CombatEngine.referenceHeroHp(level) * (if (kind == TrapKind.SPIKES) SPIKE_SHARE else FIRE_SHARE)

  /**
   * The Abbey Causeway's gauntlet: the east bridge (causeway-local x 38–46, y 18–22) is the only way to the gatehouse yard, where
   * Gatekeeper Vesper holds the Abbey postern. Two spike grates span it, each followed by a fire jet whose brazier stands on the
   * bridge's parapet; their beats ripple east so a patient hero can walk through on the off-beat.
   */
  fun causewayGauntlet(x: Float, level: Int): List<FloorTrap> = listOf(
    FloorTrap(TrapKind.SPIKES, Area(x + 38.6f, 18f, x + 40.2f, 22f), 0f, level),
    FloorTrap(TrapKind.FIRE_JET, Area(x + 40.7f, 18f, x + 41.9f, 22f), 1.0f, level, nozzle = Vec2(x + 41.3f, 17.75f)),
    FloorTrap(TrapKind.SPIKES, Area(x + 42.3f, 18f, x + 43.9f, 22f), 2.0f, level),
    FloorTrap(TrapKind.FIRE_JET, Area(x + 44.4f, 18f, x + 45.6f, 22f), 3.0f, level, nozzle = Vec2(x + 45.0f, 22.25f)),
  )

  /**
   * The Inquisitor's Court: a spike grate and a fire jet across the antechamber (lair-local x 5–9, y 15–25), between the Return
   * Portal and the gate, so the way to High Inquisitor Vane is a trial too.
   */
  fun courtGauntlet(originX: Float, level: Int): List<FloorTrap> = listOf(
    FloorTrap(TrapKind.SPIKES, Area(originX + 5.6f, 15f, originX + 7.0f, 25f), 0f, level),
    FloorTrap(TrapKind.FIRE_JET, Area(originX + 7.5f, 15f, originX + 8.7f, 25f), 2.0f, level, nozzle = Vec2(originX + 8.1f, 14.75f)),
  )

  /**
   * A Trial Gauntlet cellar: the passage to its back vault ([Cellar.gauntlet]) is three rows of traps, spikes, flame, spikes,
   * one beat apart, guarding the reward chest.
   */
  fun cellarGauntlet(c: Cellar, level: Int): List<FloorTrap> {
    val g = c.gauntlet
    val rows = listOf(g.bottom - 1.6f, g.bottom - 3.9f, g.bottom - 6.3f)
    return listOf(
      FloorTrap(TrapKind.SPIKES, Area(g.left, rows[0] - 0.7f, g.right, rows[0] + 0.7f), 0f, level),
      FloorTrap(TrapKind.FIRE_JET, Area(g.left, rows[1] - 0.55f, g.right, rows[1] + 0.55f), 1.3f, level, nozzle = Vec2(g.left - 0.3f, rows[1])),
      FloorTrap(TrapKind.SPIKES, Area(g.left, rows[2] - 0.7f, g.right, rows[2] + 0.7f), 2.6f, level),
    )
  }
}
