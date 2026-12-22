package com.example.froddom.domain

import kotlin.math.roundToInt

/** XP curve and level-derived stats. */
object Progression {
  /** Session 49: 30 (was 25), the level of Act II's finale. */
  const val MAX_LEVEL = 40

  /** Session 10: Levels 1–7 need this much more XP, so Act I ends around Level 4–5 instead of 7–8. */
  const val EARLY_XP_BUMP = 1.2f
  const val EARLY_XP_LEVELS = 7

  /** XP needed to go from [level] to level + 1 (+20% on Levels 1–7 since Session 10). */
  fun xpToNext(level: Int): Int {
    val base = 40 * level + 20 * level * level
    return if (level <= EARLY_XP_LEVELS) (base * EARLY_XP_BUMP).toInt() else base
  }

  /** The hero's full stat sheet: class base + per-level growth + gear + passives + (Session 54) the socketed Crown-Runes. */
  fun stats(heroClass: HeroClass, level: Int, equipment: Equipment, passives: Set<String>, ranks: Map<String, Int> = emptyMap(), runes: Map<String, Item> = emptyMap()): Stats {
    val growth = Stats(
      maxHp = heroClass.hpPerLevel * (level - 1),
      maxMana = heroClass.manaPerLevel * (level - 1),
      armour = heroClass.armourPerLevel * (level - 1),
      flatDamage = level - 1,
    )
    val total = heroClass.baseStats + growth + equipment.stats + PassiveTree.bonus(passives, ranks) + CrownRunes.bonus(runes, passives, ranks)
    // Session 35: the Amber-Root Carapace thickens all the armour the hero has, wherever it comes from.
    return if (total.armourPct == 0) total else total.copy(armour = total.armour + (total.armour * total.armourPct / 100f).roundToInt())
  }
}
