package com.example.froddom.engine

import com.example.froddom.domain.CritOverflow
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.Stats
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.roundToInt
import kotlin.random.Random

data class Hit(val amount: Float, val crit: Boolean)

/**
 * Session 14: which class-base damage stat a hero hit draws on: the Paladin's holy skills, the Warlock's shadow spells,
 * the Guardian's cleaves and heavy hits. [PLAIN] (e.g. the Sunbeam Slash strikes) takes none.
 */
enum class DamageTag(val bonusPct: (Stats) -> Int) {
  PLAIN({ 0 }),
  HOLY({ it.holyDamagePct }),
  SHADOW({ it.shadowDamagePct }),
  HEAVY({ it.heavyHitPct }),
}

/** Pure combat maths, shared by the hero and the creatures. No state; safe to unit test. */
object CombatEngine {
  const val CRIT_MULTIPLIER = 1.75f
  const val MAX_MITIGATION = 0.75f
  const val MAX_CRIT = CritOverflow.CAP
  /** Block Chance cap, in percent: a blocked hit deals no damage. */
  const val MAX_BLOCK = 60

  /**
   * One hero hit: (class base + flat damage) × (1 + damage% [+ spell power% for casters] [+ the [tag]'s class-base %]) × [skillMultiplier],
   * ±10% variance, then a crit roll. Session 21: [critMultiplier] (the Weasel's Viper Slash crits harder) and [forceCrit]
   * (Smoke & Cloak's sure Critical Strike; the crit roll is still drawn, so the random stream is unchanged).
   */
  fun heroHit(
    stats: Stats, heroClass: HeroClass, baseDamage: Int, skillMultiplier: Float, random: Random, tag: DamageTag = DamageTag.PLAIN,
    critMultiplier: Float = CRIT_MULTIPLIER, forceCrit: Boolean = false,
  ): Hit {
    val pct = stats.damagePct + (if (heroClass.isCaster) stats.spellPowerPct else 0) + tag.bonusPct(stats)
    val base = (baseDamage + stats.flatDamage) * (1f + pct / 100f) * skillMultiplier
    val varied = base * (0.9f + random.nextFloat() * 0.2f)
    val crit = random.nextInt(100) < stats.critChance.coerceIn(0, MAX_CRIT) || forceCrit
    return Hit(if (crit) varied * critMultiplier else varied, crit)
  }

  /**
   * Session 5: the Max HP of an "on-level" hero at [level]: the Ginger Cat Paladin's ungeared curve,
   * the middle of the three classes (the Guardian has more, the glass-cannon Warlock far less).
   */
  fun referenceHeroHp(level: Int): Int =
    HeroClass.PALADIN.baseStats.maxHp + HeroClass.PALADIN.hpPerLevel * (level.coerceAtLeast(1) - 1)

  /**
   * Session 5: the share of an on-level hero's Max HP that a boss's telegraphed slam or expanding nova
   * lands for (before armour), so it has to be dodged out of the red circle with a mobility skill
   * instead of face-tanked. Null for attacks that are not big telegraphed rings.
   */
  fun bossSlamShare(kind: AttackKind): Float? = when (kind) {
    AttackKind.BLIGHT_SLAM -> 0.70f
    AttackKind.BONE_NOVA -> 0.72f
    AttackKind.SHADOW_SLAM -> 0.78f
    AttackKind.STEAM_VENT -> 0.74f
    AttackKind.SCRAP_VORTEX -> 0.76f
    AttackKind.SLAG_BARRAGE -> 0.70f
    AttackKind.RADIANT_NOVA -> 0.72f
    AttackKind.JUDGEMENT -> 0.80f
    // Session 49: Matriarch Vespera's, a little lighter because they come thicker.
    AttackKind.VENOM_LANCE -> 0.60f
    AttackKind.SPORE_NOVA -> 0.62f
    AttackKind.SERPENT_LUNGE -> 0.45f
    // Session 50: Krag's; a wall behind the hero adds [WALL_SLAM_SHARE].
    AttackKind.GEODE_SLAM -> 0.55f
    AttackKind.BULL_CHARGE -> 0.60f // Session 58
    AttackKind.BELL_CHIME -> 0.44f // Session 61: Corvus's, and the Great Bell's answer
    AttackKind.CHIME_ECHO -> 0.36f
    // Session 65: Archon Solarius's.
    AttackKind.SOLAR_LANCE -> 0.64f
    AttackKind.SUN_SWEEP -> 0.68f
    AttackKind.SUN_RING -> 0.84f
    AttackKind.SUN_COLLAPSE -> 0.78f
    AttackKind.BELL_SHOCKWAVE -> 0.34f // Session 60: a common creature's, so lighter
    // Session 69: Star-Seer Aelira's (each of her stars; they come in threes), and the Astral Golem's.
    AttackKind.CRESCENT_SWEEP -> 0.68f
    AttackKind.METEOR_CALL -> 0.50f
    AttackKind.ASTRAL_NOVA -> 0.84f
    AttackKind.STAR_QUAKE -> 0.36f
    // Session 70: Lord Malakor's (each of his bolts; no two strike one spot).
    AttackKind.VOID_CLEAVE -> 0.70f
    AttackKind.ASTRAL_RIFT -> 0.82f
    AttackKind.VOID_LIGHTNING -> 0.44f
    // Session 71: Aurelion's.
    AttackKind.HEAVEN_TOUCH -> 0.74f
    AttackKind.STAR_LANCE -> 0.66f
    // Session 99: the realm Guardians'. What comes in numbers is lighter; Brambleheart's thorns fly for a share of his plain damage.
    AttackKind.BRIAR_RING -> 0.50f
    AttackKind.TIDAL_LASH -> 0.62f
    AttackKind.BRINE_GEYSER -> 0.52f
    AttackKind.BRASS_BEAM -> 0.64f
    AttackKind.WINDUP_MINES -> 0.52f
    AttackKind.SOLAR_PILLARS -> 0.50f
    AttackKind.BLAZING_DASH -> 0.62f
    AttackKind.VOID_NOVA -> 0.82f
    AttackKind.STARFALL_METEORS -> 0.48f
    // Session 103: Aetherion's, under the heaviest pressure there is ([MapPressure.APEX]).
    AttackKind.PRISM_BEAM -> 0.62f
    AttackKind.CROWN_SLAM -> 0.48f
    AttackKind.ECLIPSE_NOVA -> 0.74f
    else -> null
  }

  /**
   * Session 65: the Mole's late glass-cannon power: Void Bolt's Spell Power coefficient grows by [BOLT_STEP] for every hero level past [BOLT_FROM], up to +46% at
   * Lv 37. Up to Lv 14 it is 1, so Act I's early fights keep their pace.
   */
  fun voidBoltScale(level: Int): Float = 1f + BOLT_STEP * (level - BOLT_FROM).coerceIn(0, BOLT_LEVELS)
  const val BOLT_STEP = 0.02f
  const val BOLT_FROM = 14
  const val BOLT_LEVELS = 23

  /** Session 50: the extra hit of being thrown into a wall, as a share of an on-level hero's Max HP. */
  const val WALL_SLAM_SHARE = 0.20f

  /** Session 52: a Void-Root Tendril's pulse, as a share of an on-level hero's Max HP. */
  const val VOID_PULSE_SHARE = 0.14f
  /** Session 69: a Pulsing Astral Well's burst, likewise. */
  const val ASTRAL_WELL_SHARE = 0.24f
  /** Session 70: a Pulsing Void Fissure's, likewise. */
  const val VOID_FISSURE_SHARE = 0.26f
  /** Session 71: one of the Astral Tempest's fists, likewise. */
  const val HEAVEN_FIST_SHARE = 0.70f

  /** Session 51: standing in a Seismic Fissure, per second, as a share of an on-level hero's Max HP. */
  const val FISSURE_SHARE = 0.06f

  /**
   * Raw damage of a level-[bossLevel] boss's telegraphed [kind] ring: [bossSlamShare] of
   * [referenceHeroHp] (roughly 2.5–5× the Session 4 hits). The engine still applies level gap, block,
   * armour, Aegis and shields, so an over-levelled or well-geared hero can survive one.
   */
  fun bossSlamHit(kind: AttackKind, bossLevel: Int): Float = referenceHeroHp(bossLevel) * (bossSlamShare(kind) ?: 0f)

  /** PoE-style armour: big hits are mitigated less than small ones. Capped at [MAX_MITIGATION]. */
  fun mitigate(raw: Float, armour: Int): Float {
    if (raw <= 0f) return 0f
    if (armour <= 0) return raw
    val reduction = (armour / (armour + 6f * raw)).coerceAtMost(MAX_MITIGATION)
    return raw * (1f - reduction)
  }

  /**
   * Level-Gap Combat Scaling (Session 4). A creature [LEVEL_GAP_THRESHOLD]+ levels above the hero hits
   * harder and shrugs off more of the hero's damage; each level of gap past the first adds
   * [GAP_DAMAGE_TAKEN_STEP] to its damage and takes [GAP_DAMAGE_DEALT_STEP] off the hero's. Session 10
   * steepens deep gaps: every level past [LEVEL_GAP_THRESHOLD] (so from +3) adds another
   * [DEEP_GAP_TAKEN_STEP] / [DEEP_GAP_DEALT_STEP]. At +5 a creature hits ×1.96 and takes ×0.32
   * (was ×1.6 / ×0.68). Capped at ×[GAP_DAMAGE_TAKEN_MAX] / ×[GAP_DAMAGE_DEALT_MIN]. Gaps under the
   * threshold, and creatures below the hero, are unscaled.
   */
  const val LEVEL_GAP_THRESHOLD = 2
  const val GAP_DAMAGE_TAKEN_STEP = 0.15f
  const val GAP_DAMAGE_DEALT_STEP = 0.08f
  const val DEEP_GAP_TAKEN_STEP = 0.12f
  const val DEEP_GAP_DEALT_STEP = 0.12f
  const val GAP_DAMAGE_TAKEN_MAX = 3.0f
  const val GAP_DAMAGE_DEALT_MIN = 0.2f

  /** Multiplier on damage a creature of [enemyLevel] deals to a hero of [heroLevel]. */
  fun gapDamageTaken(enemyLevel: Int, heroLevel: Int): Float {
    val gap = enemyLevel - heroLevel
    if (gap < LEVEL_GAP_THRESHOLD) return 1f
    val deep = gap - LEVEL_GAP_THRESHOLD
    return (1f + GAP_DAMAGE_TAKEN_STEP * (gap - 1) + DEEP_GAP_TAKEN_STEP * deep).coerceAtMost(GAP_DAMAGE_TAKEN_MAX)
  }

  /** Multiplier on damage a hero of [heroLevel] deals to a creature of [enemyLevel]. */
  fun gapDamageDealt(enemyLevel: Int, heroLevel: Int): Float {
    val gap = enemyLevel - heroLevel
    if (gap < LEVEL_GAP_THRESHOLD) return 1f
    val deep = gap - LEVEL_GAP_THRESHOLD
    return (1f - GAP_DAMAGE_DEALT_STEP * (gap - 1) - DEEP_GAP_DEALT_STEP * deep).coerceAtLeast(GAP_DAMAGE_DEALT_MIN)
  }

  /**
   * Session 8's steeper monster curve: from Level 3 onward each creature level adds [LEVEL_HP_STEP]
   * Max HP and [LEVEL_DAMAGE_STEP] damage on top of the creature tables, for [LEVEL_STEPS_MAX] levels
   * (×1.60 HP / ×1.48 damage at Level 6, Grimfang). Session 10 keeps the curve climbing across all four
   * Acts instead of capping there: every level past 6 adds a gentler [LATE_HP_STEP] / [LATE_DAMAGE_STEP]
   * (Session 11 levels: Abbot Lv 13 ×1.88 / ×1.69, Vane Lv 21 ×2.20 / ×1.93). Levels 1–2 (the first Thornrats) are
   * unchanged. Boss rings keep their own Max-HP-based sizing.
   */
  const val LEVEL_HP_STEP = 0.15f
  const val LEVEL_DAMAGE_STEP = 0.12f
  const val LEVEL_STEPS_MAX = 4
  const val LATE_HP_STEP = 0.04f
  const val LATE_DAMAGE_STEP = 0.03f

  private fun levelSteps(level: Int): Int = (level - 2).coerceIn(0, LEVEL_STEPS_MAX)
  private fun lateSteps(level: Int): Int = (level - 2 - LEVEL_STEPS_MAX).coerceAtLeast(0)
  fun levelHpScale(level: Int): Float = 1f + LEVEL_HP_STEP * levelSteps(level) + LATE_HP_STEP * lateSteps(level)
  fun levelDamageScale(level: Int): Float = 1f + LEVEL_DAMAGE_STEP * levelSteps(level) + LATE_DAMAGE_STEP * lateSteps(level)

  /**
   * Session 10 monster-XP pacing: creatures of Level [EARLY_XP_CREATURE_LEVEL] or below (Act I: the Briar
   * Hollow, its Warden, Grimfang and his Thornrats) give ×[EARLY_CREATURE_XP], the same −35% as the quest
   * rewards, so Act I ends around Level 5 on the +20% early curve. Later creatures are unchanged.
   */
  const val EARLY_XP_CREATURE_LEVEL = 6 // Session 11: the Abbey now opens at Lv 7, so only Act I is trimmed
  const val EARLY_CREATURE_XP = 0.65f

  /** Session 30: a third more packs roam the wild regions, so each of their creatures is worth a little less: heroes still reach every lair on level. */
  const val WILD_PACK_XP = 0.82f

  /** Multiplier on the XP a creature of [enemyLevel] is worth. */
  fun xpScale(enemyLevel: Int): Float = if (enemyLevel <= EARLY_XP_CREATURE_LEVEL) EARLY_CREATURE_XP else 1f

  /** True when a creature of [enemyLevel] is far enough above the hero to be scaled ("Danger: Under-leveled"). */
  fun underLeveled(enemyLevel: Int, heroLevel: Int): Boolean = enemyLevel - heroLevel >= LEVEL_GAP_THRESHOLD

  /** A typical creature hit at a hero's [level], the yardstick for the Hero Sheet's reduction figure. */
  fun typicalHit(level: Int): Float = 6f + 1.5f * level

  /** Whole-percent physical damage reduction from [armour] against a hit of [raw] damage. */
  fun physicalReductionPct(armour: Int, raw: Float): Int =
    if (raw <= 0f) 0 else ((1f - mitigate(raw, armour) / raw) * 100f).roundToInt()

  /** Seconds between basic attacks given a speed bonus in percent. */
  fun attackInterval(baseCooldown: Float, speedPct: Int): Float = baseCooldown / (1f + speedPct.coerceAtLeast(-50) / 100f)

  fun moveSpeed(base: Float, moveSpeedPct: Int): Float = base * (1f + moveSpeedPct.coerceIn(-50, 100) / 100f)

  /** Is a circle at [target] ([targetRadius]) inside the arc of [arcRadians] centred on [facing]? */
  fun inArc(origin: Vec2, facing: Float, target: Vec2, radius: Float, arcRadians: Float, targetRadius: Float = 0f): Boolean {
    val d = target - origin
    if (d.length > radius + targetRadius) return false
    if (d.length < 0.3f + targetRadius) return true
    return abs(angleDiff(atan2(d.y, d.x), facing)) <= arcRadians / 2f
  }

  fun angleDiff(a: Float, b: Float): Float {
    var d = a - b
    val tau = (2 * PI).toFloat()
    while (d > PI) d -= tau
    while (d < -PI) d += tau
    return d
  }

  fun distToSegment(p: Vec2, a: Vec2, b: Vec2): Float {
    val ab = b - a
    val len2 = ab.dot(ab)
    if (len2 < 1e-6f) return p.dist(a)
    val t = ((p - a).dot(ab) / len2).coerceIn(0f, 1f)
    return p.dist(a + ab * t)
  }
}
