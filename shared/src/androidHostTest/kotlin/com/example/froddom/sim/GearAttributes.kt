package com.example.froddom.sim

import com.example.froddom.domain.AffixType
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.StatKind
import com.example.froddom.domain.Stats
import kotlin.math.roundToInt

/** Session 72: what an item attribute is to a hero, for the balance bot's gear score and the report's ranking. */
enum class StatRole { DAMAGE, STAYING_POWER, UTILITY, /** Changes nothing for this class, whatever its size. */ NONE }

/**
 * Session 72: every attribute an item can carry, and what it is to whom. [role] and [measure] are `when`s without an `else`, so a new [StatKind] doesn't compile
 * until it is placed here, and `Session72Test` holds [BuildPreset.score] to it: a stat with a role moves the score, one with [StatRole.NONE] doesn't.
 *
 * Two things players look for are no attributes of their own: mana regeneration is a flat rate plus 2 % of Max Mana, and leech is Life on Hit.
 */
object GearAttributes {
  fun role(k: StatKind, c: HeroClass): StatRole = when (k) {
    StatKind.FLAT_DAMAGE, StatKind.DAMAGE_PCT, StatKind.CRIT, StatKind.COOLDOWN_REDUCTION -> StatRole.DAMAGE
    StatKind.SPELL_POWER, StatKind.CAST_SPEED -> if (c.isCaster) StatRole.DAMAGE else StatRole.NONE
    StatKind.ATTACK_SPEED -> if (c.isCaster) StatRole.NONE else StatRole.DAMAGE
    StatKind.HOLY_DAMAGE -> if (c == HeroClass.PALADIN) StatRole.DAMAGE else StatRole.NONE
    StatKind.SHADOW_DAMAGE -> if (c == HeroClass.WARLOCK) StatRole.DAMAGE else StatRole.NONE
    StatKind.HEAVY_HIT -> if (c == HeroClass.TEDDY_GUARDIAN) StatRole.DAMAGE else StatRole.NONE
    StatKind.MAX_HP, StatKind.MAX_HP_PCT, StatKind.ARMOUR, StatKind.ARMOUR_PCT, StatKind.BLOCK, StatKind.DAMAGE_REDUCTION, StatKind.EVASION, StatKind.LIFE_ON_HIT, StatKind.LIFE_REGEN -> StatRole.STAYING_POWER
    StatKind.MAX_MANA -> if (c.usesRage) StatRole.NONE else StatRole.UTILITY
    StatKind.MOVE_SPEED, StatKind.FIND, StatKind.MAGIC_FIND, StatKind.PICKUP_RADIUS, StatKind.SHRINE_DURATION -> StatRole.UTILITY
  }

  /** The affix a stat is sized by. Those that only come with a base, a set or a Unique borrow the affix nearest to what such pieces carry. */
  private fun measure(k: StatKind): AffixType = when (k) {
    StatKind.FLAT_DAMAGE -> AffixType.FLAT_DAMAGE
    StatKind.ATTACK_SPEED -> AffixType.ATTACK_SPEED
    StatKind.CAST_SPEED -> AffixType.CAST_SPEED
    StatKind.MAX_HP -> AffixType.MAX_HP
    StatKind.MAX_MANA -> AffixType.MAX_MANA
    StatKind.ARMOUR -> AffixType.ARMOUR
    StatKind.CRIT, StatKind.BLOCK -> AffixType.CRIT_CHANCE
    StatKind.MOVE_SPEED -> AffixType.MOVE_SPEED
    StatKind.LIFE_ON_HIT, StatKind.LIFE_REGEN -> AffixType.LIFE_ON_HIT
    StatKind.COOLDOWN_REDUCTION -> AffixType.COOLDOWN_REDUCTION
    StatKind.DAMAGE_REDUCTION, StatKind.EVASION -> AffixType.DAMAGE_REDUCTION
    // Shadow and plain Damage work on the Mole's spells just as Spell Power does.
    StatKind.SPELL_POWER, StatKind.DAMAGE_PCT, StatKind.HOLY_DAMAGE, StatKind.SHADOW_DAMAGE, StatKind.HEAVY_HIT, StatKind.ARMOUR_PCT, StatKind.MAX_HP_PCT -> AffixType.SPELL_POWER
    StatKind.FIND, StatKind.MAGIC_FIND, StatKind.PICKUP_RADIUS, StatKind.SHRINE_DURATION -> AffixType.TREASURE_FIND
  }

  /** How much of [k] one middling Rare affix gives at [level]. */
  fun unit(k: StatKind, level: Int): Float = measure(k).let { LootGenerator.affixMid(it, level) * LootGenerator.AFFIX_SCALE * LootGenerator.coreAffixScale(it, level) }

  /** One point of each attribute. */
  val ONE: Map<StatKind, Stats> = listOf(
    Stats(maxHp = 1), Stats(maxMana = 1), Stats(armour = 1), Stats(flatDamage = 1), Stats(damagePct = 1), Stats(spellPowerPct = 1), Stats(attackSpeedPct = 1), Stats(castSpeedPct = 1), Stats(critChance = 1),
    Stats(moveSpeedPct = 1), Stats(lifeOnHit = 1), Stats(blockChance = 1), Stats(damageReductionPct = 1), Stats(cooldownReductionPct = 1), Stats(findPct = 1), Stats(holyDamagePct = 1), Stats(shadowDamagePct = 1),
    Stats(heavyHitPct = 1), Stats(evasionPct = 1), Stats(magicFindPct = 1), Stats(pickupRadiusPct = 1), Stats(shrineDurationPct = 1), Stats(lifeRegen = 1), Stats(armourPct = 1), Stats(maxHpPct = 1),
  ).associateBy { it.lines().single().kind }

  /** [sheet] with [n] more of [k] worn. A finished sheet's Armour already holds its % Armour (`Progression.stats`), so more of that shows as Armour. */
  fun worn(sheet: Stats, k: StatKind, n: Int): Stats {
    val more = sheet + ONE.getValue(k).map { it * n }
    return when (k) {
      StatKind.ARMOUR_PCT -> more.copy(armour = sheet.armour + (sheet.armour * n / (100f + sheet.armourPct)).roundToInt())
      StatKind.MAX_HP_PCT -> more.copy(maxHp = sheet.maxHp + (sheet.maxHp * n / (100f + sheet.maxHpPct)).roundToInt())
      else -> more
    }
  }
}
