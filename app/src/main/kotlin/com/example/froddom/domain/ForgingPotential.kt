package com.example.froddom.domain

import kotlin.random.Random

/**
 * Session 8, Last Epoch-style Forging Potential: every item base carries a crafting budget of
 * [MIN]..[MAX] points ([Item.forgingPotential]). Each Crafting Orb slammed into it, and each Temper
 * rank, spends [COST_MIN]..[COST_MAX] of it, except that a [CRITICAL_CHANCE] "Critical Craft" costs
 * nothing. At 0 the item is locked against further crafting ([LOCKED]) but stays fully wearable.
 *
 * A fresh item's potential is derived from its id and item level ([initial]) rather than drawn from
 * the loot stream, so adding it changed no other roll; old saves (no stored potential) get the same
 * deterministic value.
 */
object ForgingPotential {
  const val MIN = 20
  const val MAX = 38
  const val COST_MIN = 3
  const val COST_MAX = 9
  const val CRITICAL_CHANCE = 0.10f

  const val LOCKED = "No Forging Potential left: this item is locked against crafting (still fully wearable)."

  /** The starting potential of the item with [id] and [itemLevel]: a well-mixed value in [MIN]..[MAX]. */
  fun initial(id: Long, itemLevel: Int = 1): Int {
    var z = id * -0x61c8864680b583ebL + itemLevel * 0x3C6EF372FE94F82BL
    z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
    z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
    z = z xor (z ushr 31)
    return MIN + Math.floorMod(z, (MAX - MIN + 1).toLong()).toInt()
  }

  /** What one craft costs: [COST_MIN]..[COST_MAX], or 0 on a Critical Craft. */
  data class Spend(val cost: Int, val critical: Boolean)

  /** Rolls one craft's cost from [nextFloat] and [nextInt] (from, untilExclusive). */
  fun roll(nextFloat: () -> Float, nextInt: (Int, Int) -> Int): Spend =
    if (nextFloat() < CRITICAL_CHANCE) Spend(0, true) else Spend(nextInt(COST_MIN, COST_MAX + 1), false)

  fun roll(random: Random): Spend = roll(random::nextFloat) { a, b -> random.nextInt(a, b) }

  /** [item] after paying [spend] (never below 0). */
  fun pay(item: Item, spend: Spend): Item = item.copy(forgingPotential = (item.forgingPotential - spend.cost).coerceAtLeast(0))

  fun locked(item: Item): Boolean = item.forgingPotential <= 0
}
