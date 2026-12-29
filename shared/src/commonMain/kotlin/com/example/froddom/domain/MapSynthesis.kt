package com.example.froddom.domain

import kotlin.random.Random

/**
 * Session 97: three maps of a tier make one of the next, always: Rift Crests at the Rift Stone, Star-Lenses at the Starlight Astrolabe. What was worked into the three is lost, so
 * the plainest go first (Star-Sealed ones last), and what comes out is Normal. Only the bag counts, not the stash. Pure.
 */
object MapSynthesis {
  const val COST = 3
  val CREST_TIERS = RiftCrests.TIERS.first until RiftCrests.TIERS.last
  val LENS_TIERS = 1 until StarChart.TIERS

  private val plainestFirst = compareBy<Item>({ RiftCrests.fateOf(it) != null }, { it.rarity }, { (it.crest?.mods ?: it.lens?.mods).orEmpty().size })
  private fun spent(all: List<Item>): List<Item>? = if (all.size < COST) null else all.sortedWith(plainestFirst).take(COST)

  /** The [COST] Crests of [tier] that would be used up, or null if there are too few or no tier above. */
  fun crests(h: HeroState, tier: Int): List<Item>? = if (tier !in CREST_TIERS) null else spent(h.bag.filter { it.crest?.tier == tier })
  fun lenses(h: HeroState, tier: Int): List<Item>? = if (tier !in LENS_TIERS) null else spent(h.bag.filter { it.lens?.vision?.tier == tier })

  /** [h] with three Crests of [tier] made into the Normal one above, which is given [id]. */
  fun combineCrests(h: HeroState, tier: Int, id: Long): Pair<HeroState, Item>? = crests(h, tier)?.let { swap(h, it, RiftCrests.of(tier + 1, emptyList(), id)) }

  fun combineLenses(h: HeroState, tier: Int, id: Long, random: Random): Pair<HeroState, Item>? = lenses(h, tier)?.let { swap(h, it, StarLenses.of(star(h, tier + 1, random), emptyList(), id)) }

  /** Session 103: three lenses of the last tier have no tier above: they make an Apex Star-Key. */
  fun keyLenses(h: HeroState): List<Item>? = spent(h.bag.filter { it.lens?.vision?.tier == StarChart.TIERS })
  fun combineKey(h: HeroState): HeroState? = keyLenses(h)?.let { used -> used.map { it.id }.toSet().let { ids -> Apex.addKeys(h.copy(bag = h.bag.filterNot { it.id in ids }), 1) } }

  /** The star of [tier] such a lens shows: a dark one the hero can open, else a lit one. If their stars lead to none of that tier yet, a dark one a single step past those they can open. */
  fun star(h: HeroState, tier: Int, random: Random): Vision {
    val all = StarChart.ofTier(tier)
    val open = all.filter { StarChart.open(h.chart, it) }
    val next = all.filter { v -> StarChart.linked(v).any { StarChart.open(h.chart, it) } }
    return open.filter { it.id !in h.chart.lit }.ifEmpty { open }.ifEmpty { next }.ifEmpty { all }.random(random)
  }

  private fun swap(h: HeroState, used: List<Item>, made: Item): Pair<HeroState, Item> {
    val ids = used.map { it.id }.toSet()
    return h.copy(bag = h.bag.filterNot { it.id in ids } + made) to made
  }
}
