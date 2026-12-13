package com.example.froddom.domain

/** XP curve and level-derived stats. */
object Progression {
  const val MAX_LEVEL = 20

  /** XP needed to go from [level] to level + 1. */
  fun xpToNext(level: Int): Int = 40 * level + 20 * level * level

  /** The hero's full stat sheet: class base + per-level growth + gear + passives. */
  fun stats(heroClass: HeroClass, level: Int, equipment: Equipment, passives: Set<String>): Stats {
    val growth = Stats(
      maxHp = heroClass.hpPerLevel * (level - 1),
      maxMana = heroClass.manaPerLevel * (level - 1),
      armour = if (heroClass == HeroClass.PALADIN) 2 * (level - 1) else level - 1,
      flatDamage = level - 1,
    )
    return heroClass.baseStats + growth + equipment.stats + PassiveTree.bonus(passives)
  }
}
