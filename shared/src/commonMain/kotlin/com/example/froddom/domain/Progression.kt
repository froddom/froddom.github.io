package com.example.froddom.domain

import kotlin.math.roundToInt

/** XP curve and level-derived stats. */
object Progression {
  /** Session 69: 50 (30 at Act II's finale, 40 from Session 60 on). A passive point a level all the way. */
  const val MAX_LEVEL = 50

  /** Session 10: Levels 1–7 need this much more XP, so Act I ends around Level 4–5 instead of 7–8. */
  const val EARLY_XP_BUMP = 1.2f
  const val EARLY_XP_LEVELS = 7

  /**
   * Session 69: from Level 40 to 50, steps of their own. The old curve ran out under Act III: its quests and garrisons are worth some six levels past 40, which the
   * old cap hid, so a hero would have been Level 50 before Act IV's first boss. These bring them to Aelira around Level 43 and out of the chapter at 44; the rest is a dozen clears of the Sanctum (reset at its
   * waystone), or Rifts of Tiers 13–15, or some of both.
   */
  private val LATE_XP = intArrayOf(90_000, 104_000, 118_000, 130_000, 140_000, 148_000, 156_000, 164_000, 172_000, 180_000)

  /** XP needed to go from [level] to level + 1 (+20% on Levels 1–7 since Session 10; Levels 40 and up: [LATE_XP]). */
  fun xpToNext(level: Int): Int {
    if (level >= 40) return LATE_XP[(level - 40).coerceAtMost(LATE_XP.size - 1)]
    val base = 40 * level + 20 * level * level
    return if (level <= EARLY_XP_LEVELS) (base * EARLY_XP_BUMP).toInt() else base
  }

  /**
   * Session 75: what a hero of [heroLevel] keeps of the XP of a creature of [monsterLevel]: all of it from one level below them up (and [ELITE_BONUS] more
   * for a champion or boss above them, [elite]), then 50 % at two below, 25 % at three and 10 % from four down. So a lower region or Rift pays in loot,
   * not in levels.
   */
  fun levelGapXp(monsterLevel: Int, heroLevel: Int, elite: Boolean = false): Float = when (heroLevel - monsterLevel) {
    in 4..Int.MAX_VALUE -> 0.10f
    3 -> 0.25f
    2 -> 0.50f
    1, 0 -> 1f
    else -> if (elite) 1f + ELITE_BONUS else 1f
  }
  const val ELITE_BONUS = 0.10f

  /** Session 79: what handing in a main quest is worth: this share of the level a hero usually stands at by then (the rule is 35–50 %, [TURN_IN_RANGE]). */
  const val TURN_IN_SHARE = 0.42f
  val TURN_IN_RANGE = 0.35f..0.5f

  /** Session 79: the XP of a main quest that is usually handed in at [level], to two figures. A hero ahead of it gets less of a level, one behind it more. */
  fun turnInXp(level: Int): Int {
    val xp = xpToNext(level) * TURN_IN_SHARE
    var unit = 10
    while (xp / unit >= 100f) unit *= 10
    return (xp / unit).roundToInt() * unit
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
    // Session 94: and % Max HP (an Endgame Mastery) works on all of the hero's life in the same way.
    return if (total.armourPct == 0 && total.maxHpPct == 0) total else total.copy(
      armour = total.armour + (total.armour * total.armourPct / 100f).roundToInt(), maxHp = total.maxHp + (total.maxHp * total.maxHpPct / 100f).roundToInt(),
    )
  }
}
