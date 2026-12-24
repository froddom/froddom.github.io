package com.example.froddom.domain

import kotlin.random.Random

/** Session 55: what a Rift Crest carries: the Rift Tier it opens and its modifiers. Saved on the [Item] as `tier:MOD.MOD`, and
 * (Session 72) `:ATLAS.ATLAS` after it once the Rift Stone has rolled [atlas] modifiers onto it. */
data class RiftCrest(val tier: Int, val mods: List<RiftModifier> = emptyList(), val atlas: List<AtlasMod> = emptyList()) {
  val juice: RiftJuice get() = RiftJuice.of(mods)

  fun encode(): String = "$tier:${mods.joinToString(".") { it.name }}" + if (atlas.isEmpty()) "" else ":${AtlasMod.encode(atlas)}"

  companion object {
    /** Unknown and repeated modifiers are skipped; a tier no Crest has is null. */
    fun decode(s: String?): RiftCrest? {
      val tier = s?.substringBefore(':')?.toIntOrNull()?.takeIf { it in RiftCrests.TIERS } ?: return null
      val mods = s.split(':').getOrElse(1) { "" }.split('.').mapNotNull { n -> RiftModifier.entries.firstOrNull { it.name == n } }
      return RiftCrest(tier, mods.distinct().take(RiftCrests.MAX_MODS), AtlasMod.decode(s.split(':').getOrNull(2)))
    }
  }
}

/** Session 55: what a Crest's modifiers pay, in percent more: loot quantity, creatures a pack, and the odds of Crown-Runes and Crests. Session 72: [rarity] is magic find. */
data class RiftJuice(val quantity: Int = 0, val packSize: Int = 0, val runes: Int = 0, val crests: Int = 0, val rarity: Int = 0) {
  operator fun plus(o: RiftJuice) = RiftJuice(quantity + o.quantity, packSize + o.packSize, runes + o.runes, crests + o.crests, rarity + o.rarity)
  val quantityScale: Float get() = 1f + quantity / 100f

  companion object {
    /** Every modifier past the first makes all of them pay this much more, so the last slots are worth the most. */
    const val STACK_PCT = 12

    fun of(mods: List<RiftModifier>): RiftJuice {
      if (mods.isEmpty()) return RiftJuice()
      fun total(of: (RiftJuice) -> Int): Int = mods.sumOf { of(it.pays) } * (100 + STACK_PCT * (mods.size - 1)) / 100
      return RiftJuice(total { it.quantity }, total { it.packSize }, total { it.runes }, total { it.crests })
    }
  }
}

/**
 * Session 55: Rift Crests, the scarce map items Rift Tiers 5–15 (5–8 until Session 65, 5–12 until Session 69) are opened with (one is used up each time). An [Item] in [Slot.RIFT_CREST]
 * with a [RiftCrest]: Normal (no modifiers), Magic (1–2) or Rare (3–6), worked with the same orbs as gear but without Forging Potential,
 * so a Crest can always be rerolled again. Pure.
 */
object RiftCrests {
  val TIERS = Rifts.GATE_TIER + 1..Rifts.STARFALL_TIER
  const val MAX_MODS = 6
  /** How many modifiers a Rare Crest drops with, or gets from a Thistle of Chaos: 4 (65%), 5 (27%) or 6 (8%). A Regal's has 3. */
  const val MIN_RARE_MODS = 4
  private val RARE_COUNTS = intArrayOf(65, 27, 8)

  const val NOT_WORN = "Set it in the Rift Stone's altar"

  fun name(tier: Int): String = "Rift Crest (Tier $tier)"

  /** The item level written on a Crest: the ceiling of the loot it leads to. */
  fun itemLevel(tier: Int): Int = Rifts.itemLevel(tier, LootGenerator.STARFALL_ITEM_LEVEL)

  fun of(tier: Int, mods: List<RiftModifier>, id: Long): Item {
    require(tier in TIERS && mods.size <= MAX_MODS) { "no such Crest: Tier $tier, ${mods.size} modifiers" }
    val rarity = if (mods.isEmpty()) Rarity.NORMAL else if (mods.size <= 2) Rarity.MAGIC else Rarity.RARE
    return Item(id, name(tier), Slot.RIFT_CREST, rarity, itemLevel(tier), Stats.ZERO, emptyList(), name(tier), crest = RiftCrest(tier, mods))
  }

  private fun rareCount(random: Random): Int = MIN_RARE_MODS + weighted(RARE_COUNTS, random)

  private fun weighted(weights: IntArray, random: Random): Int {
    var r = random.nextInt(weights.sum())
    for (i in weights.indices) {
      if (r < weights[i]) return i
      r -= weights[i]
    }
    return weights.lastIndex
  }

  private fun mods(count: Int, random: Random, not: List<RiftModifier> = emptyList()): List<RiftModifier> =
    RiftModifier.entries.filter { it !in not }.shuffled(random).take(count)

  // ---- drops ----

  const val DROP_MAGIC = 0.28f
  const val DROP_RARE = 0.12f

  /** A Crest off the ground: 60% Normal, 28% Magic, 12% Rare. */
  fun rollDrop(tier: Int, id: Long, random: Random): Item {
    val r = random.nextFloat()
    val count = if (r < DROP_RARE) rareCount(random) else if (r < DROP_RARE + DROP_MAGIC) 1 + random.nextInt(2) else 0
    return of(tier, mods(count, random), id)
  }

  const val VESPERA_CHANCE = 0.35f
  const val KRAG_CHANCE = 0.15f
  /** Act II's elites, and a Rift's Named Rares (the latter grow with the Crest). */
  const val NAMED_CHANCE = 0.02f
  const val MAGIC_CHANCE = 0.004f
  const val RIFT_NAMED_CHANCE = 0.01f
  /** A Guardian's odds behind a Crest, before its modifiers; an early Rift's grow with its tier. Never past [MAX_CHANCE]: no run is sure to pay for the next. */
  const val GUARDIAN_CHANCE = 0.25f
  const val EARLY_GUARDIAN_BASE = 0.08f
  const val EARLY_GUARDIAN_STEP = 0.01f
  const val EMPOWERED_SCALE = 1.25f
  const val MAX_CHANCE = 0.85f

  fun guardianChance(plan: RiftPlan): Float {
    val base = if (plan.crest == null) EARLY_GUARDIAN_BASE + EARLY_GUARDIAN_STEP * plan.tier else GUARDIAN_CHANCE * (1f + plan.juice.crests / 100f)
    return (base * (if (plan.empowered) EMPOWERED_SCALE else 1f)).coerceAtMost(MAX_CHANCE)
  }

  fun namedChance(plan: RiftPlan): Float = RIFT_NAMED_CHANCE * (1f + plan.juice.crests / 100f)

  private val VESPERA_TIERS = intArrayOf(50, 30, 15, 5)
  private val KRAG_TIERS = intArrayOf(70, 25, 5, 0)
  fun vesperaTier(random: Random): Int = TIERS.first + weighted(VESPERA_TIERS, random)
  fun kragTier(random: Random): Int = TIERS.first + weighted(KRAG_TIERS, random)

  // Session 65: Act III's elites and quarries carry the Crests of Tiers 9–12, higher the further up the Spire.
  const val CORVUS_CHANCE = 0.30f
  const val SOLARIUS_CHANCE = 0.50f
  private val APPROACH_TIERS = intArrayOf(75, 25, 0, 0)
  private val BELFRY_TIERS = intArrayOf(50, 35, 15, 0)
  private val SUMMIT_TIERS = intArrayOf(20, 35, 30, 15)
  private val SOLARIUS_TIERS = intArrayOf(0, 25, 40, 35)
  private fun spire(weights: IntArray, random: Random): Int = Rifts.VESPERA_TIER + 1 + weighted(weights, random)
  /** The tier of a Crest dropped in an Act III region whose creatures begin at [level]. */
  fun spireTier(level: Int, random: Random): Int =
    spire(if (level >= ActPacing.ACT_VI_SUMMIT.first) SUMMIT_TIERS else if (level >= ActPacing.ACT_VI_BELFRY.first) BELFRY_TIERS else APPROACH_TIERS, random)
  fun solariusTier(random: Random): Int = spire(SOLARIUS_TIERS, random)

  // Session 69: Act IV's, Tiers 13–15.
  const val AELIRA_CHANCE = 0.50f
  private val SANCTUM_TIERS = intArrayOf(62, 28, 10)
  private val AELIRA_TIERS = intArrayOf(35, 40, 25)
  fun sanctumTier(random: Random): Int = Rifts.SUMMIT_TIER + 1 + weighted(SANCTUM_TIERS, random)
  fun aeliraTier(random: Random): Int = Rifts.SUMMIT_TIER + 1 + weighted(AELIRA_TIERS, random)

  // Session 70: the Astral Causeway's champions, and Lord Malakor.
  const val MALAKOR_CHANCE = 0.50f
  private val CAUSEWAY_TIERS = intArrayOf(45, 37, 18)
  private val MALAKOR_TIERS = intArrayOf(20, 40, 40)
  fun causewayTier(random: Random): Int = Rifts.SUMMIT_TIER + 1 + weighted(CAUSEWAY_TIERS, random)
  fun malakorTier(random: Random): Int = Rifts.SUMMIT_TIER + 1 + weighted(MALAKOR_TIERS, random)

  // Session 71: the Star-Crown Observatory's champions, and Aurelion.
  const val AURELION_CHANCE = 0.60f
  private val OBSERVATORY_TIERS = intArrayOf(25, 40, 35)
  private val AURELION_TIERS = intArrayOf(5, 35, 60)
  fun observatoryTier(random: Random): Int = Rifts.SUMMIT_TIER + 1 + weighted(OBSERVATORY_TIERS, random)
  fun aurelionTier(random: Random): Int = Rifts.SUMMIT_TIER + 1 + weighted(AURELION_TIERS, random)

  /** The odds that a Guardian's Crest is a tier above its own Rift: 10%, up to 50% with dangerous modifiers and an Empower. */
  fun climbChance(plan: RiftPlan): Float = (0.10f + plan.juice.crests * 0.002f + (if (plan.empowered) 0.08f else 0f)).coerceAtMost(0.5f)

  /** A Crest found in [plan]'s Rift: from an early Rift Tier 5 (or 6 from an Empowered Tier 4), else its own tier, one above or one below. Session 69: past Tier 12 only for a hero whose Act IV is open. */
  fun riftTier(plan: RiftPlan, random: Random): Int {
    val r = random.nextFloat()
    if (plan.crest == null) return if (plan.tier == Rifts.GATE_TIER && plan.empowered && r < 0.2f) TIERS.first + 1 else TIERS.first
    val climb = climbChance(plan)
    val t = if (r < climb) plan.tier + 1 else if (r < climb + (1f - climb) * 0.55f) plan.tier else plan.tier - 1
    return t.coerceIn(TIERS.first, if (plan.itemCeiling > LootGenerator.SUMMIT_ITEM_LEVEL) TIERS.last else Rifts.SUMMIT_TIER)
  }

  // ---- orbs ----

  /** What [orb] does to a Crest, for the bench. */
  fun orbEffect(orb: CraftOrb): String = when (orb) {
    CraftOrb.TRANSMUTATION -> "Normal → Magic: adds 1–2 modifiers."
    CraftOrb.ALTERATION -> "Magic: adds the second modifier, or rerolls both."
    CraftOrb.REGAL -> "Magic with 2 modifiers → Rare with 3."
    CraftOrb.CHAOS -> "Rerolls a Rare Crest: $MIN_RARE_MODS–$MAX_MODS new modifiers."
    CraftOrb.EXALT -> "Adds a dangerous, high-reward modifier (up to $MAX_MODS)."
    CraftOrb.MOONSTONE -> "No use on a Crest."
    CraftOrb.UNMAKING -> "Strikes 1 random modifier off a Rare Crest."
  }

  /** Why [orb] can't be used on the Crest [item], or null if it can. */
  fun restriction(orb: CraftOrb, item: Item): String? {
    val crest = item.crest ?: return "That is no Rift Crest."
    val rare = item.rarity == Rarity.RARE
    return when (orb) {
      CraftOrb.TRANSMUTATION -> if (item.rarity != Rarity.NORMAL) "Transmutation needs a Normal (white) Crest." else null
      CraftOrb.ALTERATION -> if (item.rarity != Rarity.MAGIC) "Alteration only works on Magic (blue) Crests." else null
      CraftOrb.REGAL -> when {
        item.rarity != Rarity.MAGIC -> "Regal only upgrades Magic (blue) Crests."
        crest.mods.size < 2 -> "Add the second modifier with a Bramble of Alteration first."
        else -> null
      }
      CraftOrb.CHAOS -> if (!rare) "Chaos only rerolls Rare (yellow) Crests." else null
      CraftOrb.EXALT -> if (!rare) "Exalts only work on Rare (yellow) Crests." else if (crest.mods.size >= MAX_MODS) "This Crest is full ($MAX_MODS modifiers)." else null
      CraftOrb.MOONSTONE -> "A Crest's modifiers have no values to refine."
      CraftOrb.UNMAKING -> if (!rare || crest.mods.size < 2) "Unmaking needs a Rare Crest with a modifier to spare." else null
    }
  }

  /** The worked Crest (no checks; call [restriction] first). Its tier never changes. */
  fun crafted(orb: CraftOrb, item: Item, random: Random): Item {
    val crest = item.crest ?: return item
    fun with(rarity: Rarity, mods: List<RiftModifier>) = item.copy(rarity = rarity, crest = crest.copy(mods = mods))
    return when (orb) {
      CraftOrb.TRANSMUTATION -> with(Rarity.MAGIC, mods(1 + random.nextInt(2), random))
      CraftOrb.ALTERATION -> with(Rarity.MAGIC, if (crest.mods.size < 2) crest.mods + mods(1, random, crest.mods) else mods(2, random))
      CraftOrb.REGAL -> with(Rarity.RARE, crest.mods + mods(1, random, crest.mods))
      CraftOrb.CHAOS -> with(Rarity.RARE, mods(rareCount(random), random))
      CraftOrb.EXALT -> {
        val open = RiftModifier.entries.filter { it !in crest.mods }
        with(Rarity.RARE, crest.mods + open.filter { it.brutal }.ifEmpty { open }.random(random))
      }
      CraftOrb.MOONSTONE -> item
      CraftOrb.UNMAKING -> with(Rarity.RARE, crest.mods - crest.mods.random(random))
    }
  }
}
