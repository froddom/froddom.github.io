package com.example.froddom.domain

import kotlin.random.Random

/**
 * The eight Woodland Crafting Orbs (PoE-style currency). Dropped by creatures (champions most of
 * all), found in treasure chests, or bought from Garrick for Forge Shards ([shardPrice]).
 * [dropWeight] is the relative chance of each orb when one drops (out of 100). Session 5 scarcity
 * curve: Transmutation and Alteration stay plentiful for rolling Magic bases, Regal is uncommon, Chaos
 * scarce, and Exalt a jackpot: never among the random orbs since Session 55, only a roll of its own at about 1% from bosses and Rift
 * Guardians and less from Rare champions ([OrbCrafting.trophyExalt], [OrbCrafting.guardianExaltChance]), and never for sale. Enum names are persisted.
 */
enum class CraftOrb(
  val displayName: String,
  val icon: String,
  val color: Long,
  val description: String,
  val shardPrice: Int,
  val dropWeight: Int,
) {
  TRANSMUTATION("Acorn of Transmutation", "🌰", 0xFFC9A26B, "Normal → Magic: adds 1–2 affixes.", 3, 48),
  ALTERATION("Bramble of Alteration", "🌿", 0xFF6FCF7A, "Rerolls the affixes on a Magic item.", 4, 38),
  REGAL("Oak-Gall of Regal", "🟠", 0xFFFFA634, "Magic → Rare: keeps its affixes and adds one.", 12, 9),
  CHAOS("Thistle of Chaos", "✳", 0xFFD77BFF, "Rerolls every affix on a Rare item.", 20, 5),
  EXALT("Starlight Exalt", "✦", 0xFFFFF3A0, "Adds one new affix to a Rare with an open slot.", 0, 0),
  /**
   * Session 13: keeps every affix type and rerolls each value within its [min–max] range at the item's
   * level. Works on Magic, Rare and Relic items (the only orb a Relic accepts; Session 75: a Set piece takes none).
   */
  MOONSTONE("Moonstone of Refinement", "☾", 0xFFBFD8FF, "Rerolls every affix value within its [min–max] range; keeps the affixes.", 30, 3),
  /**
   * Session 38: the gamble that saves a Rare with three great affixes and one bad one. Its weight is 0 because common creatures and
   * crates never drop it: elites, chests, bosses and Rifts roll for it on their own ([OrbCrafting.UNMAKING_RARE] and the others).
   */
  UNMAKING("Orb of Unmaking", "❂", 0xFFFF7A86, "Removes 1 random affix from a Magic or Rare item.", 40, 0),
  /** Session 98: the last thing ever done to a Rare map ([Starfall]). Only from Guardians of Tiers 5–15 and Visions and the last bosses of Act IV; no use on gear or runes. */
  STARFALL("Orb of Starfall", "✷", 0xFFFFB347, "Star-Seals a Rare Rift Crest or Star-Lens: one of four fates, and no orb works on it again.", 0, 0),
  ;

  /** Session 55: Garrick trades shards for every orb but the Exalt, which is only ever found. */
  val forSale: Boolean get() = shardPrice > 0
}

/**
 * Session 20: Garrick's Orb Exchange, so spare low orbs are never wasted: [give] × [count] (+ [shards] Forge
 * Shards) trade up for one [get].
 */
enum class OrbExchange(val give: CraftOrb, val count: Int, val shards: Int, val get: CraftOrb) {
  TRANSMUTATION_TO_ALTERATION(CraftOrb.TRANSMUTATION, 5, 0, CraftOrb.ALTERATION),
  ALTERATION_TO_REGAL(CraftOrb.ALTERATION, 5, 5, CraftOrb.REGAL);

  /** "5 Brambles of Alteration + ◆5 → Oak-Gall of Regal". */
  val description: String get() = "$count ${plural(give)}" + (if (shards > 0) " + ◆$shards" else "") + " → ${get.displayName}"

  /** "5 🌿 + ◆5 → 1 🟠". */
  val label: String get() = "$count ${give.icon}" + (if (shards > 0) " + ◆$shards" else "") + " → 1 ${get.icon}"

  /** Why the hero can't make this trade (null if they can). */
  fun blocker(hero: HeroState): String? = when {
    hero.orbs[give] < count -> "Needs $count ${plural(give)} (you have ${hero.orbs[give]})."
    hero.forgeShards < shards -> "Needs ◆$shards Forge Shards."
    else -> null
  }

  /** [hero] after the trade; null if they can't afford it. */
  fun apply(hero: HeroState): HeroState? = if (blocker(hero) != null) null else hero.copy(
    forgeShards = hero.forgeShards - shards,
    orbs = hero.orbs.add(give, -count).add(get),
  )

  companion object {
    /** "Acorn of Transmutation" -> "Acorns of Transmutation". */
    fun plural(orb: CraftOrb): String = orb.displayName.replaceFirst(" of ", "s of ")
  }
}

/** The orb pouch: how many of each orb the hero carries. Immutable. */
data class OrbPouch(val counts: Map<CraftOrb, Int> = emptyMap()) {
  operator fun get(orb: CraftOrb): Int = counts[orb] ?: 0
  val total: Int get() = counts.values.sum()

  fun add(orb: CraftOrb, n: Int = 1): OrbPouch = OrbPouch(counts + (orb to (this[orb] + n).coerceAtLeast(0)))
  fun spend(orb: CraftOrb): OrbPouch? = if (this[orb] <= 0) null else add(orb, -1)

  /** "TRANSMUTATION:3,CHAOS:1" (zero counts omitted). */
  fun encode(): String = CraftOrb.entries.filter { this[it] > 0 }.joinToString(",") { "${it.name}:${this[it]}" }

  companion object {
    fun decode(s: String?): OrbPouch = OrbPouch(
      s.orEmpty().split(",").filter { ':' in it }.mapNotNull { part ->
        val orb = CraftOrb.entries.firstOrNull { it.name == part.substringBefore(':') } ?: return@mapNotNull null
        val n = part.substringAfter(':').toIntOrNull()?.coerceAtLeast(0) ?: return@mapNotNull null
        orb to n
      }.toMap(),
    )
  }
}

/**
 * The Currency Orb Crafting Bench at Garrick's forge: pure rules for slamming an orb into an item.
 * Randomness comes from the [LootGenerator] passed in. Set and Relic items can't be orb-crafted:
 * they keep their handcrafted identity, and only Garrick's Temper can improve them.
 */
object OrbCrafting {
  /** Why [orb] can't be used on [item] (whatever the hero carries), or null if it can. */
  fun restriction(orb: CraftOrb, item: Item): String? = if (item.isMap) RiftCrests.restriction(orb, item)
  else if (item.rarity == Rarity.SET) SET_PIECE
  else if (item.rarity.handcrafted && orb != CraftOrb.MOONSTONE) HANDCRAFTED
  else if (ForgingPotential.locked(item)) ForgingPotential.LOCKED
  else when (orb) {
    CraftOrb.MOONSTONE -> when {
      item.rarity == Rarity.NORMAL -> "Moonstone refines Magic, Rare and Relic items."
      item.affixes.isEmpty() -> "Nothing to refine: this item has no affixes."
      else -> null
    }
    CraftOrb.UNMAKING -> when {
      item.rarity != Rarity.MAGIC && item.rarity != Rarity.RARE -> "Unmaking only works on Magic and Rare items."
      item.affixes.isEmpty() -> "Nothing to unmake: this item has no affixes."
      else -> null
    }
    CraftOrb.TRANSMUTATION -> if (item.rarity != Rarity.NORMAL) "Transmutation needs a Normal (white) item." else null
    CraftOrb.ALTERATION -> if (item.rarity != Rarity.MAGIC) "Alteration only works on Magic (blue) items." else null
    CraftOrb.REGAL -> if (item.rarity != Rarity.MAGIC) "Regal only upgrades Magic (blue) items." else null
    CraftOrb.CHAOS -> if (item.rarity != Rarity.RARE) "Chaos only rerolls Rare (yellow) items." else null
    CraftOrb.STARFALL -> NOT_A_MAP
    CraftOrb.EXALT -> when {
      item.rarity != Rarity.RARE -> "Exalts only work on Rare (yellow) items."
      item.affixes.size >= rareCap(item) -> "No open affix slots (Rare ${if (item.rune != null) "runes" else "items"} hold ${rareCap(item)})."
      else -> null
    }
  }

  /** The most affixes a Rare can hold: a Crown-Rune fewer than gear. */
  private fun rareCap(item: Item): Int = if (item.rune != null) CrownRunes.RARE_AFFIXES else Rarity.RARE.affixCap

  const val HANDCRAFTED = "Relics keep their handcrafted affixes: only a Moonstone or Tempering can improve them."
  const val NOT_A_MAP = "Starfall seals only Rare Rift Crests and Star-Lenses."
  /** Session 75: no orb at all works on a Set piece. */
  const val SET_PIECE = "Set items can't be worked with orbs: only Garrick's Tempering can improve them."

  /** Full check: restriction, then whether the hero has the orb. */
  fun blocker(orb: CraftOrb, item: Item, hero: HeroState): String? =
    restriction(orb, item) ?: if (hero.orbs[orb] <= 0) "You have no ${orb.displayName}." else null

  /** The crafted item (no checks; call [restriction] first). A Starfall on a lens goes by [hero]'s Star Chart. */
  fun apply(orb: CraftOrb, item: Item, loot: LootGenerator, hero: HeroState? = null): Item {
    item.rune?.let { return CrownRunes.crafted(orb, item, it, loot) }
    if (item.isMap && orb == CraftOrb.STARFALL) return if (hero == null) item else Starfall.strike(item, hero, Random(loot.nextInt(0, Int.MAX_VALUE)))
    if (item.isMap) return RiftCrests.crafted(orb, item, Random(loot.nextInt(0, Int.MAX_VALUE)))
    val kind = LootGenerator.baseOf(item)
    val base = kind?.name ?: item.baseName.ifEmpty { item.name }
    return when (orb) {
      CraftOrb.TRANSMUTATION -> {
        val affixes = loot.rollAffixes(loot.nextInt(1, 3), item.itemLevel, Rarity.MAGIC, kind)
        item.copy(rarity = Rarity.MAGIC, affixes = affixes, name = LootGenerator.magicName(base, affixes))
      }
      CraftOrb.ALTERATION -> {
        val affixes = loot.rollAffixes(loot.nextInt(1, 3), item.itemLevel, Rarity.MAGIC, kind)
        item.copy(affixes = affixes, name = LootGenerator.magicName(base, affixes))
      }
      CraftOrb.REGAL -> {
        val type = loot.pickAffixType(item.affixes.map { it.type }, kind)
        val extra = listOfNotNull(type?.let { loot.rollAffix(it, item.itemLevel, Rarity.RARE) })
        item.copy(rarity = Rarity.RARE, affixes = item.affixes + extra, name = loot.rareName(base))
      }
      CraftOrb.CHAOS -> {
        val count = loot.nextInt(Rarity.RARE.minAffixes, Rarity.RARE.maxAffixes + 1)
        item.copy(affixes = loot.rollAffixes(count, item.itemLevel, Rarity.RARE, kind))
      }
      CraftOrb.EXALT -> {
        val type = loot.pickAffixType(item.affixes.map { it.type }, kind) ?: return item
        item.copy(affixes = item.affixes + loot.rollAffix(type, item.itemLevel, Rarity.RARE))
      }
      CraftOrb.MOONSTONE -> refine(item, loot)
      CraftOrb.STARFALL -> item
      CraftOrb.UNMAKING -> {
        val gone = loot.nextInt(0, item.affixes.size)
        val left = item.affixes.filterIndexed { i, _ -> i != gone }
        item.copy(affixes = left, name = if (item.rarity == Rarity.MAGIC) LootGenerator.magicName(base, left) else item.name)
      }
    }
  }

  /** Session 13 Moonstone of Refinement: same affix types, each value rerolled within its [LootGenerator.affixRange]. */
  fun refine(item: Item, loot: LootGenerator): Item =
    item.copy(affixes = item.affixes.map { a -> Affix(a.type, loot.rerollValue(item, a.type)) })

  /**
   * Uses one [orb] on the hero's item [itemId] (bagged or worn). Session 8: every slam spends some of the
   * item's Forging Potential; Session 13: 1–3 for the light rerolls (20% Critical Craft), 3–6 for the heavy
   * orbs (10%), see [ForgingPotential.weightOf]. At 0 the item is locked.
   */
  fun craft(hero: HeroState, itemId: Long, orb: CraftOrb, loot: LootGenerator): ForgeResult {
    val item = hero.findItem(itemId) ?: return ForgeResult.Failure("That item is gone.")
    blocker(orb, item, hero)?.let { return ForgeResult.Failure(it) }
    // Session 55: a Rift Crest is used up when it is played, so working it costs only the orb.
    if (item.isMap) return apply(orb, item, loot, hero).let { ForgeResult.Success(hero.replaceItem(it).copy(orbs = hero.orbs.spend(orb)!!), it) }
    val spend = ForgingPotential.roll(loot::nextFloat, loot::nextInt, ForgingPotential.weightOf(orb))
    val made = ForgingPotential.pay(apply(orb, item, loot), spend)
    val next = hero.replaceItem(made).copy(orbs = hero.orbs.spend(orb)!!)
    return ForgeResult.Success(next, made, spend.cost, spend.critical)
  }

  /** Trades [CraftOrb.shardPrice] Forge Shards for one [orb] at Garrick's; null if the hero can't afford it or it is not [CraftOrb.forSale]. */
  fun buy(hero: HeroState, orb: CraftOrb): HeroState? =
    if (!orb.forSale || hero.forgeShards < orb.shardPrice) null else hero.copy(forgeShards = hero.forgeShards - orb.shardPrice, orbs = hero.orbs.add(orb))

  /** Odds of a Starlight Exalt from a Named Rare champion and from a boss (Session 55: was 6% and 25%). */
  const val RARE_EXALT_CHANCE = 0.003f
  const val BOSS_EXALT_CHANCE = 0.01f
  const val EMPOWERED_EXALT_BONUS = 0.0025f
  /** The most a Crest can raise a Guardian's Exalt odds to, in Tiers 5–6 and 7–8. */
  const val CREST_EXALT_CAP = 0.02f
  const val HIGH_CREST_EXALT_CAP = 0.04f
  const val HIGH_CREST_TIER = 7

  /** Session 55: a Guardian's Exalt odds: 1%, growing with the item quantity of the Crest: 2% with four fair modifiers, 3.6% with six brutal ones. */
  fun guardianExaltChance(plan: RiftPlan): Float {
    val base = BOSS_EXALT_CHANCE * exaltScale(plan) + (if (plan.empowered) EMPOWERED_EXALT_BONUS else 0f)
    return base.coerceAtMost(if (plan.tier >= HIGH_CREST_TIER) HIGH_CREST_EXALT_CAP else CREST_EXALT_CAP)
  }

  /** How many times likelier a Rift's Exalts are for its Crest's quantity. */
  fun exaltScale(plan: RiftPlan): Float = 1f + 1.5f * plan.juice.quantity / 100f

  /** Session 38: odds of an Orb of Unmaking from a Magic champion, a Named Rare, a chest or cache, a boss, and a Rift Guardian. */
  const val UNMAKING_MAGIC = 0.03f
  const val UNMAKING_RARE = 0.10f
  const val UNMAKING_CHEST = 0.08f
  const val UNMAKING_BOSS = 0.25f
  const val UNMAKING_GUARDIAN = 0.35f

  /** Rolls the trophy Exalt a Named Rare (or, with [boss], a boss) may drop on top of its orbs, [scale] times as likely. */
  fun trophyExalt(loot: LootGenerator, boss: Boolean, scale: Float = 1f): Boolean =
    loot.nextFloat() < (if (boss) BOSS_EXALT_CHANCE else RARE_EXALT_CHANCE) * scale

  /**
   * Session 8 scarcity: every random orb source (creature, champion, chest, crate, boss) drops orbs at
   * 65% of its Session 7 rate (−35%). Chance-based drops multiply by this; fixed counts thin out
   * through [scaledCount].
   */
  const val ORB_DROP_SCALE = 0.65f

  /** How many of [count] orbs actually drop: each survives with [ORB_DROP_SCALE] odds, at least [atLeast]. */
  fun scaledCount(loot: LootGenerator, count: Int, atLeast: Int = 0): Int =
    maxOf(atLeast, (0 until count).count { loot.nextFloat() < ORB_DROP_SCALE })

  /**
   * Session 13: a Rift Guardian's (or an Empowered Rift's) orb, weighted toward the endgame orbs: Moonstone
   * 30, Chaos 30 (Session 55: the Exalt's 8 went to it), Regal 15, Alteration 15, Transmutation 10.
   */
  fun boostedOrb(loot: LootGenerator): CraftOrb {
    var r = loot.nextInt(0, BOOSTED_WEIGHTS.values.sum())
    for ((o, w) in BOOSTED_WEIGHTS) {
      if (r < w) return o
      r -= w
    }
    return CraftOrb.MOONSTONE
  }

  val BOOSTED_WEIGHTS: Map<CraftOrb, Int> = linkedMapOf(
    CraftOrb.MOONSTONE to 30, CraftOrb.CHAOS to 30,
    CraftOrb.REGAL to 15, CraftOrb.ALTERATION to 15, CraftOrb.TRANSMUTATION to 10,
  )

  /**
   * Session 20: a Rift champion's orb (Magic packs and Named Rares, from Tier 1), weighted toward the Oak-Gall of
   * Regal so Magic → Rare upgrades stop bottlenecking: Transmutation 32, Alteration 30, Regal 28, Chaos 7,
   * Moonstone 3.
   */
  fun riftChampionOrb(loot: LootGenerator): CraftOrb {
    var r = loot.nextInt(0, RIFT_CHAMPION_WEIGHTS.values.sum())
    for ((o, w) in RIFT_CHAMPION_WEIGHTS) {
      if (r < w) return o
      r -= w
    }
    return CraftOrb.REGAL
  }

  val RIFT_CHAMPION_WEIGHTS: Map<CraftOrb, Int> = linkedMapOf(
    CraftOrb.TRANSMUTATION to 32, CraftOrb.ALTERATION to 30, CraftOrb.REGAL to 28,
    CraftOrb.CHAOS to 7, CraftOrb.MOONSTONE to 3,
  )

  /**
   * Session 20: the Oak-Galls of Regal every Rift Guardian drops on top of its other orbs: 1–2, or 2–3 in an
   * Empowered Rift, +1 per 10 tiers.
   */
  fun guardianRegals(loot: LootGenerator, tier: Int, empowered: Boolean): Int =
    loot.nextInt(1, 3) + (if (empowered) 1 else 0) + tier / 10

  /**
   * Session 89: a creature's, chest's or miniboss's orb in Acts I–III: Oak-Galls of Regal come 39% more often (25 in 206 against [CraftOrb.dropWeight]'s 9 in 103), so good
   * Magic finds can be raised on the way. The share comes off Transmutation and Alteration; there are no more orbs than before. Act IV, Rifts, Visions and the Acts' bosses keep [randomOrb].
   */
  fun campaignOrb(loot: LootGenerator): CraftOrb {
    var r = loot.nextInt(0, CAMPAIGN_WEIGHTS.values.sum())
    for ((o, w) in CAMPAIGN_WEIGHTS) {
      if (r < w) return o
      r -= w
    }
    return CraftOrb.TRANSMUTATION
  }

  val CAMPAIGN_WEIGHTS: Map<CraftOrb, Int> = linkedMapOf(
    CraftOrb.TRANSMUTATION to 92, CraftOrb.ALTERATION to 73, CraftOrb.REGAL to 25, CraftOrb.CHAOS to 10, CraftOrb.MOONSTONE to 6,
  )

  /** A weighted random orb. */
  fun randomOrb(loot: LootGenerator): CraftOrb {
    var r = loot.nextInt(0, CraftOrb.entries.sumOf { it.dropWeight })
    for (o in CraftOrb.entries) {
      if (r < o.dropWeight) return o
      r -= o.dropWeight
    }
    return CraftOrb.TRANSMUTATION
  }
}
