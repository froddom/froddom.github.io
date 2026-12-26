package com.example.froddom.engine

import com.example.froddom.domain.RiftPlan
import com.example.froddom.domain.Rifts
import kotlin.math.pow

/**
 * Session 84: how hard a Rift or Vision of Tiers 5–15 leans on a hero, over what its creatures' level says. A hero who went straight up the ladders used to clear Tier 15 of both without ever stopping to farm.
 * It grows from nothing at Tier 4 to the peak at Tier 15, slowly at first ([CURVE]), and a Vision's peak is well above a Rift's. **Tiers 1–4 stay as they are** ([NONE]), and so does the campaign, whose creatures
 * have no pressure at all ([ActPressure] is theirs).
 *
 * [toughness] is on Max HP and [might] on blows and bolts. [slams] is on the attacks sized by an on-level hero's Max HP ([Enemy.might]): those were most of a health bar already, so they grow least, and a hero in Tier 15's
 * own gear still lives through one. XP and loot are not touched.
 *
 * Tuned with the balance bot's farming benchmark (`FarmBenchmark`): run it after any change here.
 */
class MapPressure private constructor(val toughness: Float, val might: Float, val slams: Float) {
  companion object {
    val NONE = MapPressure(1f, 1f, 1f)
    /** Tier 15's. */
    val RIFT_PEAK = MapPressure(1.8f, 1.6f, 1.3f)
    val VISION_PEAK = MapPressure(3.4f, 2.8f, 1.4f)
    private const val CURVE = 1.3f

    fun of(plan: RiftPlan): MapPressure = of(plan.tier, vision = plan.lens != null)

    fun of(tier: Int, vision: Boolean): MapPressure {
      if (tier <= Rifts.GATE_TIER) return NONE
      val share = ((tier - Rifts.GATE_TIER).toFloat() / (Rifts.STARFALL_TIER - Rifts.GATE_TIER)).coerceAtMost(1f).pow(CURVE)
      val peak = if (vision) VISION_PEAK else RIFT_PEAK
      fun at(top: Float) = 1f + (top - 1f) * share
      return MapPressure(at(peak.toughness), at(peak.might), at(peak.slams))
    }
  }
}
