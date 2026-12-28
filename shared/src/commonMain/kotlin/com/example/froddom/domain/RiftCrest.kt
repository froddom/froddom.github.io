package com.example.froddom.domain

import kotlin.random.Random

/** Session 55: what a Rift Crest carries: the Rift Tier it opens and its modifiers. Saved on the [Item] as `tier:MOD.MOD`, and (Session 98) `tier:MOD.MOD:FATE` once Star-Sealed. */
data class RiftCrest(val tier: Int, val mods: List<RiftModifier> = emptyList(), val fate: StarfallFate? = null) {
  val juice: RiftJuice get() = fate?.juice(mods) ?: RiftJuice.of(mods)
  /** Session 98: an Orb of Starfall has struck it, so no orb works on it any more. */
  val starSealed: Boolean get() = fate != null

  fun encode(): String = "$tier:${mods.joinToString(".") { it.name }}" + (fate?.let { ":${it.name}" } ?: "")

  companion object {
    /** Unknown and repeated modifiers are skipped; a tier no Crest has is null. */
    fun decode(s: String?): RiftCrest? {
      val tier = s?.substringBefore(':')?.toIntOrNull()?.takeIf { it in RiftCrests.TIERS } ?: return null
      // Session 73: a third field that names no fate is v0.72's rolled modifiers, which are gone.
      val fate = StarfallFate.of(s.split(':').getOrNull(2))
      val mods = s.split(':').getOrElse(1) { "" }.split('.').mapNotNull { n -> RiftModifier.saved(n) }
      return RiftCrest(tier, mods.distinct().take(RiftCrests.cap(fate)), fate)
    }
  }
}

/** Session 55: what a Crest's modifiers pay, in percent more: loot quantity, creatures a pack, and the odds of Crown-Runes and Crests. */
data class RiftJuice(val quantity: Int = 0, val packSize: Int = 0, val runes: Int = 0, val crests: Int = 0) {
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
  /** Session 98: how many modifiers a map with [fate] can have: eight after a Supernova Surge. */
  fun cap(fate: StarfallFate?): Int = if (fate == StarfallFate.SUPERNOVA) Starfall.MAX_MODS else MAX_MODS
  /** How many modifiers a Rare Crest drops with, or gets from a Thistle of Chaos: 4 (65%), 5 (27%) or 6 (8%). A Regal's has 2 or 3. */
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
  fun rollDrop(tier: Int, id: Long, random: Random): Item = of(tier, rollMods(random), id)

  /** The modifiers of a map off the ground (Session 74: a Star-Lens's too). */
  fun rollMods(random: Random): List<RiftModifier> {
    val r = random.nextFloat()
    return mods(if (r < DROP_RARE) rareCount(random) else if (r < DROP_RARE + DROP_MAGIC) 1 + random.nextInt(2) else 0, random)
  }

  const val VESPERA_CHANCE = 0.35f
  const val KRAG_CHANCE = 0.15f
  /** Act II's elites, and a Rift's Named Rares (the latter grow with the Crest). */
  const val NAMED_CHANCE = 0.02f
  const val MAGIC_CHANCE = 0.004f
  const val RIFT_NAMED_CHANCE = 0.01f
  /** A Guardian's odds behind a Crest, before its modifiers, its tier and the Star Chart ([mapOdds]); an early Rift's grow with its tier. Never past [MAX_CHANCE]: no run is sure to pay for the next. */
  const val GUARDIAN_CHANCE = 0.16f
  const val EARLY_GUARDIAN_BASE = 0.08f
  const val EARLY_GUARDIAN_STEP = 0.01f
  const val EMPOWERED_SCALE = 1.25f
  const val MAX_CHANCE = 0.75f

  // Session 97: what keeps a hero in maps. Plain ones run dry, the higher a map the less it pays, and dangerous modifiers and the Star Chart make up for it.
  /** What every tier past the first full one (Rift Tier 5, star Tier 2) takes off the odds of a map, and the least that is ever left. */
  const val RESISTANCE_STEP = 0.045f
  const val MIN_RESISTANCE = 0.35f

  /** The share of the odds of a Crest or a Star-Lens that is left at [plan]'s tier: a Rift's 1 at Tier 5, 0.775 at 10, 0.55 at 15; a Vision's 1 at Tier 2, 0.73 at 8, 0.415 at 15. */
  fun resistance(plan: RiftPlan): Float = (1f - RESISTANCE_STEP * (plan.tier - (if (plan.lens != null) 2 else Rifts.GATE_TIER + 1))).coerceIn(MIN_RESISTANCE, 1f)

  /** [base] odds of a Crest or a Star-Lens in [plan]'s map: raised by its Map Juice and by [atlas], the Star Chart's bonus ([ChartState.mapBonus]), cut by its tier, never past [cap]. */
  fun mapOdds(base: Float, plan: RiftPlan, atlas: Float, cap: Float): Float = (base * (1f + plan.mapJuice / 100f) * resistance(plan) * (1f + atlas)).coerceAtMost(cap)

  fun guardianChance(plan: RiftPlan, atlas: Float = 0f): Float =
    mapOdds((if (plan.crest == null) EARLY_GUARDIAN_BASE + EARLY_GUARDIAN_STEP * plan.tier else GUARDIAN_CHANCE) * (if (plan.empowered) EMPOWERED_SCALE else 1f), plan, atlas, MAX_CHANCE)

  fun namedChance(plan: RiftPlan, atlas: Float = 0f): Float = mapOdds(RIFT_NAMED_CHANCE, plan, atlas, MAX_CHANCE)

  // Session 75: Crests are found only once Aurelion has fallen, on a hero's second visits, so each place carries tiers near the first ones or near its own
  // level: the first campaigns' bosses start the ladder, Aurelion leads halfway up it, and Tiers 14 and 15 are only climbed to, through Rifts and Visions.
  private fun from(first: Int, weights: IntArray, random: Random): Int = first + weighted(weights, random)
  private val KRAG_TIERS = intArrayOf(70, 25, 5)
  private val VESPERA_TIERS = intArrayOf(50, 30, 15, 5)
  fun kragTier(random: Random): Int = from(TIERS.first, KRAG_TIERS, random)
  fun vesperaTier(random: Random): Int = from(TIERS.first, VESPERA_TIERS, random)

  const val CORVUS_CHANCE = 0.30f
  const val SOLARIUS_CHANCE = 0.50f
  private val APPROACH_TIERS = intArrayOf(75, 25)
  private val BELFRY_TIERS = intArrayOf(50, 35, 15)
  private val SUMMIT_TIERS = intArrayOf(20, 35, 30, 15)
  private val SOLARIUS_TIERS = intArrayOf(0, 25, 40, 35)
  /** The tier of a Crest dropped in an Act III region whose creatures begin at [level]: 5–8. */
  fun spireTier(level: Int, random: Random): Int =
    from(TIERS.first, if (level >= ActPacing.ACT_VI_SUMMIT.first) SUMMIT_TIERS else if (level >= ActPacing.ACT_VI_BELFRY.first) BELFRY_TIERS else APPROACH_TIERS, random)
  fun solariusTier(random: Random): Int = from(TIERS.first, SOLARIUS_TIERS, random)

  // Act IV's: Sanctum 6–8, Aelira 7–9; Causeway 8–10, Malakor 9–11; Observatory 10–12, Aurelion 11–13.
  const val AELIRA_CHANCE = 0.50f
  const val MALAKOR_CHANCE = 0.50f
  const val AURELION_CHANCE = 0.60f
  private val SANCTUM_TIERS = intArrayOf(62, 28, 10)
  private val AELIRA_TIERS = intArrayOf(35, 40, 25)
  private val CAUSEWAY_TIERS = intArrayOf(45, 37, 18)
  private val MALAKOR_TIERS = intArrayOf(20, 40, 40)
  private val OBSERVATORY_TIERS = intArrayOf(25, 40, 35)
  private val AURELION_TIERS = intArrayOf(30, 45, 25)
  fun sanctumTier(random: Random): Int = from(6, SANCTUM_TIERS, random)
  fun aeliraTier(random: Random): Int = from(7, AELIRA_TIERS, random)
  fun causewayTier(random: Random): Int = from(8, CAUSEWAY_TIERS, random)
  fun malakorTier(random: Random): Int = from(9, MALAKOR_TIERS, random)
  fun observatoryTier(random: Random): Int = from(10, OBSERVATORY_TIERS, random)
  fun aurelionTier(random: Random): Int = from(11, AURELION_TIERS, random)

  /** The odds that a map found in [plan]'s is a tier above it. Session 97: a plain Rift's 6% (a Vision's 12%) lets plain maps drift down; dangerous modifiers and an Empower carry a hero up, to 45% (50%). */
  fun climbChance(plan: RiftPlan): Float =
    if (plan.lens != null) (0.12f + plan.mapJuice * 0.0022f).coerceAtMost(0.5f) else (0.06f + plan.mapJuice * 0.0022f + (if (plan.empowered) 0.08f else 0f)).coerceAtMost(0.45f)
  /** Of the maps that don't climb, how many stay at the tier; the rest are one below. */
  const val STAY_SHARE = 0.55f

  /** Session 97: the tier of a Crest or Star-Lens found in [plan]'s map, one above it, its own or one below, and with a Sunstone Prism sometimes one more. Not yet held to the tiers there are. */
  fun foundTier(plan: RiftPlan, random: Random): Int {
    val r = random.nextFloat()
    val climb = climbChance(plan)
    val t = if (r < climb) plan.tier + 1 else if (r < climb + (1f - climb) * STAY_SHARE) plan.tier else plan.tier - 1
    return if (StarOffering.SUNSTONE_PRISM in plan.offerings && random.nextFloat() < StarOffering.PRISM_CLIMB) t + 1 else t
  }

  /** A Crest found in [plan]'s Rift: from an early Rift Tier 5 (or 6 from an Empowered Tier 4), else its own tier, one above or one below. */
  fun riftTier(plan: RiftPlan, random: Random): Int =
    if (plan.crest == null) (if (plan.tier == Rifts.GATE_TIER && plan.empowered && random.nextFloat() < 0.2f) TIERS.first + 1 else TIERS.first) else foundTier(plan, random).coerceIn(TIERS)

  // ---- orbs ----

  /** What [orb] does to a Crest, for the bench. */
  fun orbEffect(orb: CraftOrb): String = when (orb) {
    CraftOrb.TRANSMUTATION -> "Normal → Magic: adds 1–2 modifiers."
    CraftOrb.ALTERATION -> "Magic: adds the second modifier, or rerolls both."
    CraftOrb.REGAL -> "Magic → Rare: keeps its modifiers and adds one."
    CraftOrb.CHAOS -> "Rerolls a Rare one: $MIN_RARE_MODS–$MAX_MODS new modifiers."
    CraftOrb.EXALT -> "Adds a dangerous, high-reward modifier (up to $MAX_MODS)."
    CraftOrb.MOONSTONE -> "No use on a map."
    CraftOrb.UNMAKING -> "Strikes 1 random modifier off a Rare one."
    CraftOrb.STARFALL -> "Seals a Rare one for good: a surge, a tier, a little Juice, or the Void."
  }

  fun fateOf(item: Item): StarfallFate? = item.crest?.fate ?: item.lens?.fate
  private fun modsOf(item: Item): List<RiftModifier>? = item.crest?.mods ?: item.lens?.mods

  /** Why [orb] can't be used on the Crest or (Session 74) Star-Lens [item], or null if it can. */
  fun restriction(orb: CraftOrb, item: Item): String? {
    val mods = modsOf(item) ?: return "That is no map."
    val it = if (item.lens != null) "Lens" else "Crest"
    val rare = item.rarity == Rarity.RARE
    if (fateOf(item) != null) return "★ Star-Sealed: no orb works on this $it any more."
    return when (orb) {
      CraftOrb.TRANSMUTATION -> if (item.rarity != Rarity.NORMAL) "Transmutation needs a Normal (white) $it." else null
      CraftOrb.ALTERATION -> if (item.rarity != Rarity.MAGIC) "Alteration only works on Magic (blue) ${it}s." else null
      // Session 96: any Magic map, with one modifier or two: straight after an Acorn.
      CraftOrb.REGAL -> if (item.rarity != Rarity.MAGIC) "Regal only upgrades Magic (blue) ${it}s." else null
      CraftOrb.CHAOS -> if (!rare) "Chaos only rerolls Rare (yellow) ${it}s." else null
      CraftOrb.EXALT -> if (!rare) "Exalts only work on Rare (yellow) ${it}s." else if (mods.size >= MAX_MODS) "This $it is full ($MAX_MODS modifiers)." else null
      CraftOrb.MOONSTONE -> "A $it's modifiers have no values to refine."
      CraftOrb.UNMAKING -> if (!rare || mods.size < 2) "Unmaking needs a Rare $it with a modifier to spare." else null
      CraftOrb.STARFALL -> if (!rare) "Starfall only seals Rare (yellow) ${it}s." else null
    }
  }

  /** The worked Crest (no checks; call [restriction] first). Its tier never changes. An Orb of Starfall is [Starfall]'s. */
  fun crafted(orb: CraftOrb, item: Item, random: Random): Item {
    val old = modsOf(item) ?: return item
    fun with(rarity: Rarity, mods: List<RiftModifier>) = item.copy(rarity = rarity, crest = item.crest?.copy(mods = mods), lens = item.lens?.copy(mods = mods))
    return when (orb) {
      CraftOrb.TRANSMUTATION -> with(Rarity.MAGIC, mods(1 + random.nextInt(2), random))
      CraftOrb.ALTERATION -> with(Rarity.MAGIC, if (old.size < 2) old + mods(1, random, old) else mods(2, random))
      CraftOrb.REGAL -> with(Rarity.RARE, old + mods(1, random, old))
      CraftOrb.CHAOS -> with(Rarity.RARE, mods(rareCount(random), random))
      CraftOrb.EXALT -> {
        val open = RiftModifier.entries.filter { it !in old }
        with(Rarity.RARE, old + open.filter { it.brutal }.ifEmpty { open }.random(random))
      }
      CraftOrb.MOONSTONE, CraftOrb.STARFALL -> item
      CraftOrb.UNMAKING -> with(Rarity.RARE, old - old.random(random))
    }
  }
}
