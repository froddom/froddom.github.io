package com.example.froddom.domain

import kotlin.random.Random

/**
 * Session 68: what makes a wand, a staff or a tome a caster's weapon. Flat Damage feeds a spell as it does a blow, so a maul's used to beat any wand's; a caster
 * base ([ItemBase.caster]) answers with Spell Power of its own that climbs steeply from iLvl [FROM] ([spellPower]), and with affixes a caster wants ([WEIGHTS]).
 */
object CasterGear {
  /** Up to here a caster base has only its small early Spell Power. */
  const val FROM = 11
  /** The climb: this much a level up to iLvl [KNEE], where mauls pull away fastest, and [LATE] a level past it. */
  const val KNEE = 20
  const val EARLY = 6
  const val LATE = 1

  /** The Spell Power a caster base gains by [itemLevel], on top of what it starts with: [share] percent of the whole climb (74 at iLvl 40, 84 at 50). */
  fun spellPower(itemLevel: Int, share: Int = 100): Int =
    (EARLY * (itemLevel.coerceAtMost(KNEE) - FROM).coerceAtLeast(0) + LATE * (itemLevel - KNEE).coerceAtLeast(0)) * share / 100

  /**
   * How often each affix is drawn on a caster base (everywhere else all nine are as likely as each other, and Spell Power never comes). Attack Speed does nothing
   * for a caster; Flat Damage does feed spells, so it keeps a fair share.
   */
  val WEIGHTS: Map<AffixType, Int> = linkedMapOf(
    AffixType.SPELL_POWER to 24, AffixType.CAST_SPEED to 22, AffixType.CRIT_CHANCE to 20, AffixType.MAX_MANA to 13, AffixType.MAX_HP to 13, AffixType.FLAT_DAMAGE to 8,
    AffixType.ARMOUR to 8, AffixType.MOVE_SPEED to 6, AffixType.LIFE_ON_HIT to 5, AffixType.ATTACK_SPEED to 1,
  )

  /** A weighted draw of one type not in [exclude], or null if there is none left. */
  fun pick(exclude: Collection<AffixType>, random: Random): AffixType? {
    val pool = WEIGHTS.filterKeys { it !in exclude }
    if (pool.isEmpty()) return null
    var r = random.nextInt(pool.values.sum())
    for ((t, w) in pool) {
      r -= w
      if (r < 0) return t
    }
    return null
  }
}
