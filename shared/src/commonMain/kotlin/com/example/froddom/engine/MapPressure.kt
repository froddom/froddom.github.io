package com.example.froddom.engine

import com.example.froddom.domain.Apex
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
 * Session 100: a Vision's Guardian of Tiers 11–15 stands [GUARDIAN] above its packs, in Max HP and in every attack it tells beforehand: [slams], and by [feats] those sized by its plain damage (a charge, a fan of
 * thorns). Its plain blows stay as they were, and so do those it calls to its side ([pack]).
 *
 * Tuned with the balance bot's farming benchmark (`FarmBenchmark`): run it after any change here.
 */
class MapPressure private constructor(val toughness: Float, val might: Float, val slams: Float, val feats: Float = 1f, private val base: MapPressure? = null) {
  /** What the creatures round a Guardian are under: this, for anyone else. */
  val pack: MapPressure get() = base ?: this

  companion object {
    val NONE = MapPressure(1f, 1f, 1f)
    /** Tier 15's. */
    val RIFT_PEAK = MapPressure(1.8f, 1.6f, 1.3f)
    val VISION_PEAK = MapPressure(3.4f, 2.8f, 1.4f)
    private const val CURVE = 1.3f

    /** Session 100: what a Vision's Guardian has over its packs, from Tier [GUARDIAN_FROM] on. */
    val GUARDIAN = listOf(0.12f, 0.15f, 0.18f, 0.20f, 0.22f)
    const val GUARDIAN_FROM = 11
    /** Session 103: and what Aetherion has over a Tier 15 pack. His Vanguard is under Tier 15's own pressure. */
    val APEX = MapPressure(2.3f, 1f, 1.4f, 1.4f)

    /** Session 100: the Guardian's of [plan]. A Rift's is under what its packs are. */
    fun guardian(plan: RiftPlan): MapPressure {
      val packs = of(plan)
      if (plan.lens == null || plan.tier < GUARDIAN_FROM) return packs
      if (Apex.isApex(plan)) return MapPressure(packs.toughness * APEX.toughness, packs.might, packs.slams * APEX.slams, APEX.feats, packs)
      val more = 1f + GUARDIAN[(plan.tier - GUARDIAN_FROM).coerceAtMost(GUARDIAN.lastIndex)]
      return MapPressure(packs.toughness * more, packs.might, packs.slams * more, more, packs)
    }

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
