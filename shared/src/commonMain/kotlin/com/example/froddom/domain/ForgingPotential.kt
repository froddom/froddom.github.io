package com.example.froddom.domain

import kotlin.random.Random

/**
 * Session 8, Last Epoch-style Forging Potential: every item carries a crafting budget
 * ([Item.forgingPotential]). Each Crafting Orb slammed into it, and each Temper rank, spends some of it,
 * except that a "Critical Craft" costs nothing. At 0 the item is locked against further crafting
 * ([LOCKED]) but stays fully wearable.
 *
 * Session 13 endgame fix: the budget scales with item level ([rangeFor]: 25–38 up to iLvl 10, 40–58 for
 * iLvl 11–19, 60–85 from iLvl 20), and the cost depends on the craft's [Weight]: the light rerolls
 * (Transmutation, Alteration) spend 1–3 with a 20% Critical Craft, the heavy upgrades (Regal, Chaos,
 * Exalt, Moonstone, Temper) 3–6 with a 10% one. An iLvl 20+ base now takes 15–25+ slams instead of
 * bricking after three.
 *
 * A fresh item's potential is derived from its id and item level ([initial]) rather than drawn from
 * the loot stream, so adding it changed no other roll; old saves (no stored potential) get the same
 * deterministic value.
 */
object ForgingPotential {
  /** The smallest and largest budget any item can start with (iLvl 1 floor, iLvl 20+ ceiling). */
  const val MIN = 25
  const val MAX = 85

  /** How heavy a craft is: what it costs and how often it is a free Critical Craft. */
  enum class Weight(val costMin: Int, val costMax: Int, val criticalChance: Float) {
    /** Transmutation and Alteration: cheap rerolls. */
    LIGHT(1, 3, 0.20f),
    /** Regal, Chaos, Exalt, Moonstone and Temper. */
    HEAVY(3, 6, 0.10f),
  }

  /** The lightest and heaviest a single (non-critical) craft can cost. */
  const val COST_MIN = 1
  const val COST_MAX = 6

  const val LOCKED = "No Forging Potential left: this item is locked against crafting (still fully wearable)."

  /** The starting-budget band for an item of [itemLevel]. */
  fun rangeFor(itemLevel: Int): IntRange = when {
    itemLevel >= 20 -> 60..85
    itemLevel >= 11 -> 40..58
    else -> 25..38
  }

  /** The starting potential of the item with [id] and [itemLevel]: a well-mixed value in [rangeFor]. */
  fun initial(id: Long, itemLevel: Int = 1): Int {
    var z = id * -0x61c8864680b583ebL + itemLevel * 0x3C6EF372FE94F82BL
    z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
    z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
    z = z xor (z ushr 31)
    val r = rangeFor(itemLevel)
    return r.first + Math.floorMod(z, (r.last - r.first + 1).toLong()).toInt()
  }

  /** The craft weight of slamming [orb]. */
  fun weightOf(orb: CraftOrb): Weight = when (orb) {
    CraftOrb.TRANSMUTATION, CraftOrb.ALTERATION -> Weight.LIGHT
    else -> Weight.HEAVY
  }

  /** What one craft costs: within its [Weight]'s range, or 0 on a Critical Craft. */
  data class Spend(val cost: Int, val critical: Boolean)

  /** Rolls one craft's cost from [nextFloat] and [nextInt] (from, untilExclusive). */
  fun roll(nextFloat: () -> Float, nextInt: (Int, Int) -> Int, weight: Weight = Weight.HEAVY): Spend =
    if (nextFloat() < weight.criticalChance) Spend(0, true) else Spend(nextInt(weight.costMin, weight.costMax + 1), false)

  fun roll(random: Random, weight: Weight = Weight.HEAVY): Spend = roll(random::nextFloat, { a, b -> random.nextInt(a, b) }, weight)

  /** [item] after paying [spend] (never below 0). */
  fun pay(item: Item, spend: Spend): Item = item.copy(forgingPotential = (item.forgingPotential - spend.cost).coerceAtLeast(0))

  fun locked(item: Item): Boolean = item.forgingPotential <= 0
}
