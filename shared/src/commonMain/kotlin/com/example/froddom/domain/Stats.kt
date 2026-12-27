package com.example.froddom.domain

import kotlin.math.roundToInt

/**
 * Every number a hero (or a gear piece, or a passive node) can contribute. Percentages are whole
 * numbers (`15` = +15%). Gear and passives are plain [Stats] bonuses that are summed with [plus].
 */
data class Stats(
  val maxHp: Int = 0,
  val maxMana: Int = 0,
  val armour: Int = 0,
  val flatDamage: Int = 0,
  val damagePct: Int = 0,
  val spellPowerPct: Int = 0,
  val attackSpeedPct: Int = 0,
  val castSpeedPct: Int = 0,
  val critChance: Int = 0,
  val moveSpeedPct: Int = 0,
  val lifeOnHit: Int = 0,
  val blockChance: Int = 0,
  /** Session 13 (parody Relics): % less damage taken, % shorter skill cooldowns, % more gold and Forge Shards. */
  val damageReductionPct: Int = 0,
  val cooldownReductionPct: Int = 0,
  val findPct: Int = 0,
  /**
   * Session 14 (class-flavored base implicits): % more damage on the Paladin's holy skills (Judgment Lance, Sanctuary
   * Ward, the crescent wave), on the Warlock's shadow spells (every Warlock skill hit) and on the Guardian's cleaves and
   * heavy hits (Paw-Smash, Fluff Cyclone, the Belly-Flop); and Evasion, a % chance to slip a blow entirely (capped).
   */
  val holyDamagePct: Int = 0,
  val shadowDamagePct: Int = 0,
  val heavyHitPct: Int = 0,
  val evasionPct: Int = 0,
  /**
   * Session 35 (the Woodland Wanderers' bases): gear shares in things only keystones and shrines gave before: magic find, the
   * currency pickup radius, how long a Combat Shrine blesses, steady Life regeneration a second, and a % on the hero's total armour.
   */
  val magicFindPct: Int = 0,
  val pickupRadiusPct: Int = 0,
  val shrineDurationPct: Int = 0,
  val lifeRegen: Int = 0,
  val armourPct: Int = 0,
  /** Session 94 (the Endgame Masteries): a % on the hero's total Max HP, wherever it comes from. */
  val maxHpPct: Int = 0,
) {
  operator fun plus(o: Stats) = Stats(
    maxHp + o.maxHp, maxMana + o.maxMana, armour + o.armour, flatDamage + o.flatDamage,
    damagePct + o.damagePct, spellPowerPct + o.spellPowerPct, attackSpeedPct + o.attackSpeedPct,
    castSpeedPct + o.castSpeedPct, critChance + o.critChance, moveSpeedPct + o.moveSpeedPct, lifeOnHit + o.lifeOnHit,
    blockChance + o.blockChance, damageReductionPct + o.damageReductionPct, cooldownReductionPct + o.cooldownReductionPct,
    findPct + o.findPct, holyDamagePct + o.holyDamagePct, shadowDamagePct + o.shadowDamagePct, heavyHitPct + o.heavyHitPct,
    evasionPct + o.evasionPct, magicFindPct + o.magicFindPct, pickupRadiusPct + o.pickupRadiusPct,
    shrineDurationPct + o.shrineDurationPct, lifeRegen + o.lifeRegen, armourPct + o.armourPct,
    maxHpPct + o.maxHpPct,
  )

  operator fun minus(o: Stats) = Stats(
    maxHp - o.maxHp, maxMana - o.maxMana, armour - o.armour, flatDamage - o.flatDamage,
    damagePct - o.damagePct, spellPowerPct - o.spellPowerPct, attackSpeedPct - o.attackSpeedPct,
    castSpeedPct - o.castSpeedPct, critChance - o.critChance, moveSpeedPct - o.moveSpeedPct, lifeOnHit - o.lifeOnHit,
    blockChance - o.blockChance, damageReductionPct - o.damageReductionPct, cooldownReductionPct - o.cooldownReductionPct,
    findPct - o.findPct, holyDamagePct - o.holyDamagePct, shadowDamagePct - o.shadowDamagePct, heavyHitPct - o.heavyHitPct,
    evasionPct - o.evasionPct, magicFindPct - o.magicFindPct, pickupRadiusPct - o.pickupRadiusPct,
    shrineDurationPct - o.shrineDurationPct, lifeRegen - o.lifeRegen, armourPct - o.armourPct,
    maxHpPct - o.maxHpPct,
  )

  /** Applies [f] to every stat value. */
  fun map(f: (Int) -> Int): Stats = Stats(
    f(maxHp), f(maxMana), f(armour), f(flatDamage), f(damagePct), f(spellPowerPct), f(attackSpeedPct), f(castSpeedPct),
    f(critChance), f(moveSpeedPct), f(lifeOnHit), f(blockChance), f(damageReductionPct), f(cooldownReductionPct), f(findPct),
    f(holyDamagePct), f(shadowDamagePct), f(heavyHitPct), f(evasionPct),
    f(magicFindPct), f(pickupRadiusPct), f(shrineDurationPct), f(lifeRegen), f(armourPct), f(maxHpPct),
  )

  /** Every value grown by [pct] percent, rounded (Session 4 Tempering). */
  fun scaledPct(pct: Int): Stats = if (pct == 0) this else map { it + (it * pct / 100f).roundToInt() }

  /** The non-zero lines, labelled for tooltips and stat deltas, in a stable order. */
  fun lines(): List<StatLine> = StatKind.entries.mapNotNull { kind ->
    val v = kind.of(this)
    if (v == 0) null else StatLine(kind, v)
  }

  companion object {
    val ZERO = Stats()
    fun sum(all: Iterable<Stats>): Stats = all.fold(ZERO) { acc, s -> acc + s }
  }
}

enum class StatKind(val label: String, val percent: Boolean, val of: (Stats) -> Int) {
  MAX_HP("Max HP", false, { it.maxHp }),
  MAX_MANA("Max Mana", false, { it.maxMana }),
  ARMOUR("Armour", false, { it.armour }),
  FLAT_DAMAGE("Flat Damage", false, { it.flatDamage }),
  DAMAGE_PCT("Damage", true, { it.damagePct }),
  SPELL_POWER("Spell Power", true, { it.spellPowerPct }),
  ATTACK_SPEED("Attack Speed", true, { it.attackSpeedPct }),
  CAST_SPEED("Cast Speed", true, { it.castSpeedPct }),
  CRIT("Crit Chance", true, { it.critChance }),
  MOVE_SPEED("Move Speed", true, { it.moveSpeedPct }),
  LIFE_ON_HIT("Life on Hit", false, { it.lifeOnHit }),
  /** Session 3; appended last so saved stat strings (11 values before it) still line up. */
  BLOCK("Block Chance", true, { it.blockChance }),
  /** Session 13; appended after BLOCK so older saved stat strings still line up (missing values read as 0). */
  DAMAGE_REDUCTION("Damage Reduction", true, { it.damageReductionPct }),
  COOLDOWN_REDUCTION("Cooldown Reduction", true, { it.cooldownReductionPct }),
  FIND("Gold & Shard Find", true, { it.findPct }),
  /** Session 14; appended after FIND (older saved stat strings read the missing values as 0). */
  HOLY_DAMAGE("Holy Damage", true, { it.holyDamagePct }),
  SHADOW_DAMAGE("Shadow Damage", true, { it.shadowDamagePct }),
  HEAVY_HIT("Cleave & Heavy Hit Damage", true, { it.heavyHitPct }),
  EVASION("Evasion", true, { it.evasionPct }),
  /** Session 35; appended after EVASION (older saved stat strings read the missing values as 0). */
  MAGIC_FIND("Magic Find", true, { it.magicFindPct }),
  PICKUP_RADIUS("Gold Pickup Radius", true, { it.pickupRadiusPct }),
  SHRINE_DURATION("Shrine Duration", true, { it.shrineDurationPct }),
  LIFE_REGEN("Life Regen/sec", false, { it.lifeRegen }),
  ARMOUR_PCT("Armour", true, { it.armourPct }),
  /** Session 94; appended after ARMOUR_PCT (older saved stat strings read the missing value as 0). */
  MAX_HP_PCT("Max HP", true, { it.maxHpPct }),
}

data class StatLine(val kind: StatKind, val value: Int) {
  /** "+12 Armour", "-5% Move Speed". */
  val text: String
    get() = (if (value >= 0) "+" else "") + value + (if (kind.percent) "% " else " ") + kind.label
}
