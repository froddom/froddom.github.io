package com.example.froddom.domain

import com.example.froddom.engine.ApexSanctum

/**
 * Session 103: the end of the chart: **The Celestial Apex**, Tier 16, where Aetherion waits. It is no star: nothing leads to it and nothing leads on from it, it is not among [StarChart.visions], and no
 * Star-Lens shows it. All six realm Guardians felled, or [STARS] stars lit, open the way for good; each visit then takes an **Apex Star-Key**. What a hero has of it is their [ApexState]. Pure.
 */
object Apex {
  const val ID = "celestial_apex"
  const val TIER = StarChart.TIERS + 1
  const val TITLE = "The Celestial Apex"
  const val TROPHY = "Apex Conqueror"
  const val KEY = "Apex Star-Key"
  const val COLOR = 0xFFFFD76A

  // ---- the way in ----
  const val STARS = 50
  val GUARDIANS: List<VisionGuardian> = VisionRealm.entries.map { it.guardian }

  // ---- the odds of a key ----
  val KEY_TIERS = (StarChart.TIERS - 1)..StarChart.TIERS
  const val GUARDIAN_KEY_CHANCE = 0.25f
  const val AURELION_KEY_CHANCE = 0.15f

  // ---- what Aetherion pays, over what a Vision's Guardian does ----
  /** How much likelier each of a Guardian's two tries for a Unique is. */
  const val UNIQUE_SCALE = 3f
  const val LENSES = 2
  const val OFFERING_CHANCE = 0.60f
  const val STARFALL_CHANCE = 0.40f

  /** The one place it is, always the same ([ApexSanctum]). */
  val vision: Vision by lazy {
    Vision(ID, "Celestial Apex Sanctum", TIER, 2f, VisionRealm.STARFALL_SANCTUM, VisionGuardian.AETHERION, VisionShape.WINDING, ApexSanctum.blueprint)
  }

  /** The realm Guardians [h] has felled, in any Vision, by the lifetime ledger: heroes from before this session have theirs already. */
  fun felled(h: HeroState): List<VisionGuardian> = GUARDIANS.filter { h.ledger.allKills(it.name) > 0 }

  /** Is the way open? Neither count can ever fall, so once open it stays so. */
  fun unlocked(h: HeroState): Boolean = StarChart.awake(h) && (h.chart.lit.size >= STARS || felled(h).size == GUARDIANS.size)

  /** "4/6 Guardians Defeated" */
  fun progress(h: HeroState): String = "${felled(h).size}/${GUARDIANS.size} Guardians Defeated"
  fun starProgress(h: HeroState): String = "${h.chart.lit.size}/$STARS stars lit"

  /** Has it opened without the hero having been told (and given their first key)? */
  fun due(h: HeroState): Boolean = !h.apex.opened && unlocked(h)
  fun opened(h: HeroState): HeroState = h.copy(apex = h.apex.copy(opened = true, keys = h.apex.keys + 1))

  fun addKeys(h: HeroState, n: Int): HeroState = h.copy(apex = h.apex.copy(keys = (h.apex.keys + n).coerceAtLeast(0)))
  fun won(h: HeroState): HeroState = h.copy(apex = h.apex.copy(wins = h.apex.wins + 1))

  /** Why [h] can't enter with [offerings] in the tray, or null if they can. */
  fun blocker(h: HeroState, offerings: Set<StarOffering> = emptySet()): String? = when {
    !StarChart.awake(h) -> StarChart.COLD
    !unlocked(h) -> "Fell all ${GUARDIANS.size} realm Guardians or light $STARS stars, and the way opens."
    h.apex.keys <= 0 -> "Needs an $KEY."
    else -> StarChart.trayBlocker(h, offerings)
  }

  /** The run a key opens: a plain map of its own tier. */
  fun plan(ceiling: Int, offerings: Set<StarOffering> = emptySet()): RiftPlan =
    RiftPlan(TIER, RiftBiome.THORNWILD, emptyList(), vision.seed, itemCeiling = ceiling, lens = StarLens(ID), offerings = offerings)

  private fun juiced(base: Float, plan: RiftPlan) = (base * (1f + plan.mapJuice / 100f)).coerceAtMost(1f)
  /** A key from the Guardian of [plan]'s Vision: Tiers 14 and 15 alone, by its Map Juice. */
  fun keyChance(plan: RiftPlan): Float = if (plan.lens == null || plan.tier !in KEY_TIERS) 0f else juiced(GUARDIAN_KEY_CHANCE, plan)
  fun offeringChance(plan: RiftPlan): Float = juiced(OFFERING_CHANCE, plan)
  fun starfallChance(plan: RiftPlan): Float = juiced(STARFALL_CHANCE, plan)
  fun isApex(plan: RiftPlan): Boolean = plan.lens?.visionId == ID
}

/** Session 103: the Apex Star-Keys in the pouch, how often Aetherion has fallen, and whether the hero has been told that the way is open. Saved as `apex=keys;wins;opened`. */
data class ApexState(val keys: Int = 0, val wins: Int = 0, val opened: Boolean = false) {
  /** The trophy, for good from the first win on ([Apex.TROPHY]). */
  val conqueror: Boolean get() = wins > 0

  fun encode(): String = "$keys;$wins;$opened"

  companion object {
    fun decode(s: String?): ApexState {
      val p = s.orEmpty().split(';')
      fun count(i: Int) = p.getOrNull(i)?.toIntOrNull()?.coerceAtLeast(0) ?: 0
      return ApexState(count(0), count(1), p.getOrNull(2) == "true")
    }
  }
}
