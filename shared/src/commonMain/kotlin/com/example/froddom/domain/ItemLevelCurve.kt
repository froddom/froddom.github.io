package com.example.froddom.domain

import kotlin.random.Random

/**
 * Session 50: the item level of everything that drops. A zone's (or Rift Tier's) item level is a true ceiling, never an average: each drop
 * rolls how far below it lands on a right-skewed bell curve. Common creatures, crates and barrels mostly land 3–5 below; champions, chests
 * and Wanderers about a level and a half higher; bosses and Rift Guardians have the best odds of the ceiling itself.
 */
enum class DropTier(private vararg val weights: Int) {
  /** 5% at the ceiling, 25% one or two below, 70% three to five below. */
  NORMAL(5, 9, 16, 25, 27, 18),
  ELITE(10, 32, 34, 16, 8),
  BOSS(20, 33, 27, 13, 7),
  ;

  /** Levels below the ceiling, 0..5. */
  private fun below(random: Random): Int {
    var r = random.nextInt(weights.sum())
    for (i in weights.indices) {
      if (r < weights[i]) return i
      r -= weights[i]
    }
    return weights.lastIndex
  }

  /** An item level at or under [ceiling] (never below 1). */
  fun roll(ceiling: Int, random: Random): Int = (ceiling - below(random)).coerceAtLeast(1)
}
