package com.example.froddom.domain

import kotlin.random.Random

/**
 * Session 72: the modifiers the Rift Stone rolls onto a Rift for Gold and Forge Shards ([RiftRolls]): on a [RiftCrest] of Tiers 5–15 (they stay on it
 * through every orb), or on a free Tier 1–4 ([RiftState.rolls]). Apart from the [RiftModifier]s orbs work with, and paid on top of them. Names are
 * saved: append, never rename.
 */
enum class AtlasMod(val label: String, val short: String, val detail: String, val pays: RiftJuice) {
  SWARMING("+35% Monster Pack Size & +25% Item Quantity", "Swarming", "Fuller chambers, and more left lying in them", RiftJuice(quantity = 25, packSize = 35, runes = 10, rarity = 10)),
  VOLATILE_EMBERS("Volatile Embers", "Embers", "The fallen burst into fire a second after they die", RiftJuice(quantity = 10, runes = 15, crests = 5, rarity = 20)),
  HASTED_ELITES("Hasted Elites", "Hasted Elites", "Champions and Guardians move 30% and strike 25% faster", RiftJuice(quantity = 10, runes = 15, crests = 5, rarity = 20)),
  TWIN_GUARDIANS("Twin Rift Guardians", "Twin Guardians", "Two Guardians answer, and both must fall", RiftJuice(quantity = 15, runes = 35, crests = 10, rarity = 25)),
  ASTRAL_STARFALL("Astral Starfall", "Starfall", "A star falls on you every few seconds", RiftJuice(quantity = 15, runes = 20, crests = 5, rarity = 25)),
  ;

  companion object {
    /** An ember's blast and a star's, as shares of an on-level hero's Max HP. */
    const val EMBER_SHARE = 0.16f
    const val EMBER_FUSE = 1.0f
    const val STAR_SHARE = 0.24f
    const val STAR_FUSE = 1.4f
    const val STAR_INTERVAL = 5f
    const val HASTE_MOVE = 1.3f
    const val HASTE_COOLDOWN = 0.75f
    /** Each of the two Guardians has this share of the life one alone would. */
    const val TWIN_LIFE = 0.75f

    fun pays(mods: List<AtlasMod>): RiftJuice = mods.fold(RiftJuice()) { a, m -> a + m.pays }

    fun encode(mods: List<AtlasMod>): String = mods.joinToString(".") { it.name }
    /** Unknown and repeated names are skipped. */
    fun decode(s: String?): List<AtlasMod> =
      s.orEmpty().split('.').mapNotNull { n -> entries.firstOrNull { it.name == n } }.distinct().take(RiftRolls.MAX_MODS)
  }
}

/** Session 72: rolling [AtlasMod]s at the Rift Stone: what it costs and what comes of it. A new roll replaces the last one. Pure. */
object RiftRolls {
  const val MAX_MODS = 3
  /** The odds of 1, 2 and 3 modifiers. */
  private val COUNTS = intArrayOf(50, 35, 15)

  fun gold(tier: Int): Int = 100 + 50 * tier.coerceIn(1, Rifts.STARFALL_TIER)
  fun shards(tier: Int): Int = 4 + tier.coerceIn(1, Rifts.STARFALL_TIER)

  fun roll(random: Random): List<AtlasMod> {
    var r = random.nextInt(COUNTS.sum())
    val count = 1 + COUNTS.indexOfFirst { n -> (r < n).also { r -= n } }
    return AtlasMod.entries.shuffled(random).take(count).sortedBy { it.ordinal }
  }

  /** Why the hero can't roll on the offered [plan] (null if they can). */
  fun blocker(h: HeroState, plan: RiftPlan): String? {
    val shut = if (plan.crest != null) Rifts.crestBlocker(h, h.bag.firstOrNull { it.id == plan.crestId }, empower = false) else Rifts.blocker(h, plan.tier, empower = false)
    return shut ?: when {
      h.gold < gold(plan.tier) -> "A Tier ${plan.tier} roll costs ${gold(plan.tier)} gold."
      h.forgeShards < shards(plan.tier) -> "A Tier ${plan.tier} roll costs ${shards(plan.tier)} Forge Shards."
      else -> null
    }
  }

  /** [h] with the price paid and fresh modifiers on [plan]'s Crest or free tier; null if [blocker] objects. */
  fun apply(h: HeroState, plan: RiftPlan, random: Random): HeroState? {
    if (blocker(h, plan) != null) return null
    val mods = roll(random)
    val paid = h.copy(gold = h.gold - gold(plan.tier), forgeShards = h.forgeShards - shards(plan.tier))
    val item = if (plan.crest == null) null else h.bag.first { it.id == plan.crestId }
    return if (item != null) paid.replaceItem(item.copy(crest = item.crest!!.copy(atlas = mods)))
    else paid.copy(rift = paid.rift.copy(rolls = paid.rift.rolls + (plan.tier to mods)))
  }
}

/** Session 72: what an [AtlasNode] raises, in percent. */
enum class AtlasPerk { UNIQUES, RUNE_TIER, PACKS, RELICS }

/** One node of the Atlas: [perRank] percent of its [perk] a rank, up to [maxRank]; its [after] node has to be full first. */
data class AtlasNode(val id: String, val name: String, val perk: AtlasPerk, val perRank: Int, val maxRank: Int, val after: String? = null)

/**
 * Session 72: the Shattered Crown Atlas, shared by every hero like the stash. Closing Rift Tiers [FIRST_TIER]–15 and felling Solarius or Aurelion earn
 * [points], spent for good on [NODES]; the last point fills the tree, so there is nothing to respec. Stored under [KEY].
 */
data class RiftAtlas(
  val earned: Int = 0,
  val ranks: Map<String, Int> = emptyMap(),
  /** High Rifts closed, and falls of the two pinnacle bosses, by any hero. */
  val closes: Int = 0,
  val solariusFalls: Int = 0,
  val aurelionFalls: Int = 0,
) {
  val spent: Int get() = ranks.values.sum()
  val points: Int get() = earned - spent
  fun rank(id: String): Int = ranks[id] ?: 0
  fun percent(perk: AtlasPerk): Int = NODES.sumOf { if (it.perk == perk) it.perRank * rank(it.id) else 0 }
  /** What a chance is multiplied by for [perk]. */
  fun scale(perk: AtlasPerk): Float = 1f + percent(perk) / 100f

  /** Why no point can go into [id] (null if one can). */
  fun blocker(id: String): String? {
    val n = node(id) ?: return "There is no such mastery."
    val before = n.after?.let { node(it) }
    return when {
      rank(id) >= n.maxRank -> "Mastered"
      before != null && rank(before.id) < before.maxRank -> "Fill ${before.name} first"
      points <= 0 -> "No Atlas points"
      else -> null
    }
  }

  fun allocate(id: String): RiftAtlas? = if (blocker(id) != null) null else copy(ranks = ranks + (id to rank(id) + 1))

  private fun gain(n: Int): RiftAtlas = copy(earned = (earned + n).coerceAtMost(MAX_POINTS))

  /** A Rift of [tier] closed: nothing under Tier [FIRST_TIER]. */
  fun closed(tier: Int): RiftAtlas = tierPoints(tier).let { if (it == 0) this else copy(closes = closes + 1).gain(it) }
  fun solariusFell(): RiftAtlas = copy(solariusFalls = solariusFalls + 1).let { it.gain(bossPoints(it.solariusFalls)) }
  fun aurelionFell(): RiftAtlas = copy(aurelionFalls = aurelionFalls + 1).let { it.gain(bossPoints(it.aurelionFalls)) }

  fun encode(): String = "$earned,$closes,$solariusFalls,$aurelionFalls,${NODES.filter { rank(it.id) > 0 }.joinToString(".") { "${it.id}:${rank(it.id)}" }}"

  companion object {
    const val KEY = "rift_atlas"
    const val FIRST_TIER = 10
    const val FIRST_FALL = 2
    /** After its first fall, a boss gives a point only every so many: region resets are free. */
    const val FALLS_A_POINT = 3

    val NODES = listOf(
      AtlasNode("uq1", "Reliquary Eye", AtlasPerk.UNIQUES, 10, 3), AtlasNode("uq2", "Star-Thief", AtlasPerk.UNIQUES, 20, 2, after = "uq1"),
      AtlasNode("rn1", "Rune-Listener", AtlasPerk.RUNE_TIER, 4, 3), AtlasNode("rn2", "Crownwright", AtlasPerk.RUNE_TIER, 9, 2, after = "rn1"),
      AtlasNode("pk1", "Crowded Shards", AtlasPerk.PACKS, 5, 3), AtlasNode("pk2", "Teeming Dark", AtlasPerk.PACKS, 10, 2, after = "pk1"),
      AtlasNode("rl1", "Trophy-Taker", AtlasPerk.RELICS, 3, 3), AtlasNode("rl2", "Sovereign's Due", AtlasPerk.RELICS, 8, 2, after = "rl1"),
    )
    val MAX_POINTS = NODES.sumOf { it.maxRank }
    fun node(id: String): AtlasNode? = NODES.firstOrNull { it.id == id }

    fun tierPoints(tier: Int): Int = if (tier < FIRST_TIER) 0 else if (tier > Rifts.SUMMIT_TIER) 2 else 1
    private fun bossPoints(fall: Int): Int = if (fall == 1) FIRST_FALL else if ((fall - 1) % FALLS_A_POINT == 0) 1 else 0

    /** Missing or damaged text is an empty Atlas; ranks past what was earned, or out of order, are given back as points. */
    fun decode(s: String?): RiftAtlas {
      val p = s?.split(',') ?: return RiftAtlas()
      fun n(i: Int) = (p.getOrNull(i)?.toIntOrNull() ?: 0).coerceAtLeast(0)
      val want = p.getOrNull(4).orEmpty().split('.').mapNotNull { r -> r.substringAfter(':', "").toIntOrNull()?.let { r.substringBefore(':') to it } }.toMap()
      var atlas = RiftAtlas(n(0).coerceAtMost(MAX_POINTS), emptyMap(), n(1), n(2), n(3))
      for (node in NODES) repeat((want[node.id] ?: 0).coerceIn(0, node.maxRank)) { atlas = atlas.allocate(node.id) ?: atlas }
      return atlas
    }
  }
}
