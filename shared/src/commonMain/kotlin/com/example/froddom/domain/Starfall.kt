package com.example.froddom.domain

import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Session 98: what an Orb of Starfall ([CraftOrb.STARFALL]) made of a Rare Rift Crest or Star-Lens. A map that has one is **Star-Sealed**: no orb works on it any more. Saved by name on the
 * [RiftCrest] or [StarLens]: append, never rename. [mapJuice] and [quantity] are points on top of what the modifiers pay, [juiceScale] multiplies their Map Juice, and [power] multiplies every
 * number of theirs, what they do and what they pay alike.
 */
enum class StarfallFate(
  val label: String, val effect: String, val color: Long, val mapJuice: Int = 0, val quantity: Int = 0, val juiceScale: Int = 1, val power: Float = 1f,
) {
  SUPERNOVA("Supernova Surge", "Two more modifiers, +30% Map Juice and +25% Item Quantity.", 0xFFFFB84A, mapJuice = 30, quantity = 25),
  ASCENSION("Celestial Ascension", "Raised by one tier.", 0xFF9CC4FF),
  /** The same outcome on a map of the last tier. */
  ZENITH("Celestial Ascension", "New modifiers, every number of theirs 25% higher.", 0xFF9CC4FF, power = 1.25f),
  UNCHANGED("Star-Sealed Unchanged", "As it was, with +15% Map Juice.", 0xFFFFE08A, mapJuice = 15),
  VOID_FRACTURE("Void-Fracture", "Six new modifiers, three or more of them dangerous. Their Map Juice is doubled.", 0xFFD77BFF, juiceScale = 2),
  ;

  /** What [mods] pay on a map with this fate. */
  fun juice(mods: List<RiftModifier>): RiftJuice {
    val j = RiftJuice.of(mods)
    fun up(n: Int) = scaled(n, power)
    return RiftJuice(up(j.quantity) + quantity, up(j.packSize), up(j.runes), up(j.crests) * juiceScale + mapJuice)
  }

  companion object {
    fun scaled(n: Int, power: Float): Int = if (power == 1f) n else (n * power).roundToInt()
    fun of(name: String?): StarfallFate? = entries.firstOrNull { it.name == name }
  }
}

/** Session 98: the Orb of Starfall at work: four outcomes, no way back. Pure. */
object Starfall {
  const val SUPERNOVA_PCT = 25
  const val ASCENSION_PCT = 25
  const val UNCHANGED_PCT = 30
  const val VOID_PCT = 20
  /** A Supernova Surge goes past [RiftCrests.MAX_MODS]: from six modifiers to eight. */
  const val EXTRA_MODS = 2
  const val MAX_MODS = RiftCrests.MAX_MODS + EXTRA_MODS
  const val VOID_MODS = 6
  const val VOID_BRUTAL = 3

  // ---- odds ----
  const val VISION_GUARDIAN_CHANCE = 0.10f
  const val RIFT_GUARDIAN_CHANCE = 0.06f
  /** Aelira, Malakor and Aurelion: flat. */
  const val BOSS_CHANCE = 0.12f

  /** A map's Guardian's, by its Map Juice; none in the free Rift Tiers 1–4. */
  fun guardianChance(plan: RiftPlan): Float = when {
    plan.lens != null -> VISION_GUARDIAN_CHANCE
    plan.tier > Rifts.GATE_TIER -> RIFT_GUARDIAN_CHANCE
    else -> 0f
  } * (1f + plan.mapJuice / 100f)

  /** Which of the four it is, on a map of [tier]. */
  fun roll(tier: Int, random: Random): StarfallFate {
    val r = random.nextInt(100)
    return when {
      r < SUPERNOVA_PCT -> StarfallFate.SUPERNOVA
      r < SUPERNOVA_PCT + ASCENSION_PCT -> if (tier >= Rifts.STARFALL_TIER) StarfallFate.ZENITH else StarfallFate.ASCENSION
      r < SUPERNOVA_PCT + ASCENSION_PCT + UNCHANGED_PCT -> StarfallFate.UNCHANGED
      else -> StarfallFate.VOID_FRACTURE
    }
  }

  /** The Rare map [item] after [fate]. A lens raised by a tier shows another star, picked as three lenses made into one are ([MapSynthesis.star]), by [hero]'s chart. */
  fun sealed(item: Item, fate: StarfallFate, hero: HeroState, random: Random): Item {
    val old = item.crest?.mods ?: item.lens?.mods ?: return item
    val mods = when (fate) {
      StarfallFate.SUPERNOVA -> old + RiftModifier.entries.filter { it !in old }.shuffled(random).take(EXTRA_MODS)
      StarfallFate.ZENITH -> RiftModifier.entries.shuffled(random).take(old.size)
      StarfallFate.VOID_FRACTURE -> {
        val brutal = RiftModifier.entries.filter { it.brutal }.shuffled(random).take(VOID_BRUTAL)
        brutal + RiftModifier.entries.filter { it !in brutal }.shuffled(random).take(VOID_MODS - VOID_BRUTAL)
      }
      StarfallFate.ASCENSION, StarfallFate.UNCHANGED -> old
    }
    val up = if (fate == StarfallFate.ASCENSION) 1 else 0
    item.crest?.let { c ->
      val tier = (c.tier + up).coerceAtMost(RiftCrests.TIERS.last)
      return item.copy(name = RiftCrests.name(tier), baseName = RiftCrests.name(tier), itemLevel = RiftCrests.itemLevel(tier), crest = RiftCrest(tier, mods, fate))
    }
    val v = item.lens!!.vision
    val shown = if (up > 0 && v.tier < StarChart.TIERS) MapSynthesis.star(hero, v.tier + 1, random) else v
    return item.copy(name = StarLenses.name(shown), baseName = StarLenses.name(shown), itemLevel = StarLenses.itemLevel(shown), lens = StarLens(shown.id, mods, fate))
  }

  fun strike(item: Item, hero: HeroState, random: Random): Item = sealed(item, roll(item.crest?.tier ?: item.lens?.vision?.tier ?: 1, random), hero, random)
}
