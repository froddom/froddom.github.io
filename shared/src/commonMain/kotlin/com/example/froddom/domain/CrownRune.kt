package com.example.froddom.domain

import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Session 54: the four Crown-Runes, jewels for the Passive Web's three [PassiveTree.sockets]. An [Item] in [Slot.CROWN_RUNE] whose base is
 * [displayName] (persisted: never rename one). [implicit] grows with item level, and the affixes come from the rune's own [pool].
 */
enum class CrownRune(val displayName: String, val color: Long, val flavor: String, val pool: List<AffixType>, val implicit: (Int) -> Stats) {
  CRIMSON_VALOR(
    "Crimson Valor Crown-Rune", 0xFFE8505A, "The king's sword-arm, set in gold.",
    listOf(AffixType.FLAT_DAMAGE, AffixType.MAX_HP, AffixType.ARMOUR, AffixType.ATTACK_SPEED, AffixType.LIFE_ON_HIT),
    { Stats(damagePct = 3 + it / 5, maxHp = 10 + it) },
  ),
  EMERALD_GALE(
    "Emerald Gale Crown-Rune", 0xFF4FCB7C, "The wind that ran before his banners.",
    listOf(AffixType.CRIT_CHANCE, AffixType.ATTACK_SPEED, AffixType.MOVE_SPEED, AffixType.FLAT_DAMAGE, AffixType.LIFE_ON_HIT),
    { Stats(critChance = 2 + it / 10, attackSpeedPct = 2 + it / 10) },
  ),
  SAPPHIRE_LANTERN(
    "Sapphire Lantern Crown-Rune", 0xFF58B4F0, "A lamp for the crown's long night.",
    listOf(AffixType.MAX_MANA, AffixType.CAST_SPEED, AffixType.MAX_HP, AffixType.ARMOUR, AffixType.CRIT_CHANCE),
    { Stats(maxMana = 10 + it, lifeRegen = 1 + it / 10) },
  ),
  AMETHYST_VOID(
    "Amethyst Void-Heart Crown-Rune", 0xFFB07CFF, "Something beneath the throne still beats.",
    listOf(AffixType.CAST_SPEED, AffixType.CRIT_CHANCE, AffixType.MAX_MANA, AffixType.LIFE_ON_HIT, AffixType.FLAT_DAMAGE),
    { Stats(spellPowerPct = 4 + it / 4, castSpeedPct = 1 + it / 10) },
  ),
  ;

  companion object {
    fun of(item: Item): CrownRune? = if (item.slot != Slot.CROWN_RUNE) null else entries.firstOrNull { it.displayName == item.baseName }
  }
}

/**
 * Session 54: rolling, forging and socketing Crown-Runes (pure). A socketed rune gives its own stats and amplifies what the allocated
 * passives within its socket's radius give by its rolled [Item.amplify] percent.
 */
object CrownRunes {
  /** A rune's affixes roll in this share of the range the same line has on gear. */
  const val AFFIX_SHARE = 0.5f
  /** A Rare rune's affixes; a Magic one has 1 or 2. */
  const val RARE_AFFIXES = 3

  /** Garrick's price for a rune of a random colour. */
  const val FORGE_SHARDS = 25
  const val FORGE_GOLD = 150

  const val NOT_WORN = "Set it in a Jewel Socket on the Passive Web"

  // ---- drops ----
  // Rare chase loot: a hero only ever sockets three.
  const val EARLY_GUARDIAN_CHANCE = 0.12f
  const val GUARDIAN_CHANCE = 0.25f
  const val EMPOWERED_GUARDIAN_CHANCE = 0.30f
  const val KRAG_CHANCE = 0.25f
  const val VESPERA_CHANCE = 0.30f
  const val DROP_RARE_CHANCE = 0.35f

  /** Session 55: the most a Crest's modifiers can raise a Guardian's odds to. */
  const val MAX_GUARDIAN_CHANCE = 0.8f

  /** A Rift Guardian's odds of leaving one: 12% up to Tier [Rifts.GATE_TIER], 25% past it (30% Empowered), and more by the Crest's [RiftJuice.runes]. */
  fun guardianChance(plan: RiftPlan): Float = (baseChance(plan) * (1f + plan.juice.runes / 100f)).coerceAtMost(MAX_GUARDIAN_CHANCE)

  private fun baseChance(plan: RiftPlan): Float = when {
    plan.tier <= Rifts.GATE_TIER -> EARLY_GUARDIAN_CHANCE
    plan.empowered -> EMPOWERED_GUARDIAN_CHANCE
    else -> GUARDIAN_CHANCE
  }

  /** What a rune's amplification can roll at [itemLevel], in percent: 13–21 at iLvl 22, 15–23 at iLvl 30. */
  fun amplifyRange(itemLevel: Int): IntRange = (8 + itemLevel / 4).let { it..it + AMPLIFY_SPREAD }
  private const val AMPLIFY_SPREAD = 8
  /** No saved rune claims more than this. */
  const val MAX_AMPLIFY = 25

  /** [range], as a rune's line rolls it. */
  fun share(range: IntRange): IntRange {
    val lo = (range.first * AFFIX_SHARE).roundToInt().coerceAtLeast(1)
    return lo..(range.last * AFFIX_SHARE).roundToInt().coerceAtLeast(lo)
  }

  private fun affix(type: AffixType, level: Int, rarity: Rarity, random: Random): Affix {
    val r = share(LootGenerator.affixRange(type, level, rarity))
    return Affix(type, random.nextInt(r.first, r.last + 1))
  }

  private fun affixes(rune: CrownRune, count: Int, level: Int, rarity: Rarity, random: Random): List<Affix> =
    rune.pool.shuffled(random).take(count).map { affix(it, level, rarity, random) }

  /** [prime] (Tier 5+ Guardians, Krag, Vespera): the amplification is the better of two rolls. */
  fun roll(rune: CrownRune, itemLevel: Int, rarity: Rarity, id: Long, random: Random, prime: Boolean = false): Item {
    require(rarity == Rarity.MAGIC || rarity == Rarity.RARE) { "a Crown-Rune is Magic or Rare" }
    val count = if (rarity == Rarity.RARE) RARE_AFFIXES else 1 + random.nextInt(2)
    val range = amplifyRange(itemLevel)
    fun amplify() = random.nextInt(range.first, range.last + 1)
    return Item(
      id, rune.displayName, Slot.CROWN_RUNE, rarity, itemLevel, rune.implicit(itemLevel), affixes(rune, count, itemLevel, rarity, random), rune.displayName,
      amplify = if (prime) maxOf(amplify(), amplify()) else amplify(),
    )
  }

  /** A new rune's colour, dropped or forged: an even one in four, never the player's to choose, and never changed by an orb. */
  fun randomColor(random: Random): CrownRune = CrownRune.entries[random.nextInt(CrownRune.entries.size)]

  /** A drop: a rune of a random colour, Rare with [DROP_RARE_CHANCE]. */
  fun rollDrop(itemLevel: Int, prime: Boolean, id: Long, random: Random): Item {
    val rune = randomColor(random)
    return roll(rune, itemLevel, if (random.nextFloat() < DROP_RARE_CHANCE) Rarity.RARE else Rarity.MAGIC, id, random, prime)
  }

  // ---- Garrick's bench ----

  fun forgeBlocker(hero: HeroState): String? = when {
    hero.forgeShards < FORGE_SHARDS -> "Not enough Forge Shards (need $FORGE_SHARDS)."
    hero.gold < FORGE_GOLD -> "Not enough gold (need $FORGE_GOLD)."
    hero.bagFull -> "Your bag is full."
    else -> null
  }

  /** Forges a Magic rune of a random colour at the hero's own level into the bag, under the id [id]. */
  fun forge(hero: HeroState, id: Long, random: Random): ForgeResult {
    forgeBlocker(hero)?.let { return ForgeResult.Failure(it) }
    val made = roll(randomColor(random), minOf(hero.level, hero.itemCeiling), Rarity.MAGIC, id, random)
    return ForgeResult.Success(hero.copy(forgeShards = hero.forgeShards - FORGE_SHARDS, gold = hero.gold - FORGE_GOLD, bag = hero.bag + made), made)
  }

  /**
   * [orb] used on a Crown-Rune, by the same rules as on gear ([OrbCrafting.restriction]), except that new affixes come from the rune's own
   * [pool][CrownRune.pool] at a rune's values, and a Rare holds [RARE_AFFIXES]. Its colour, name, own stats and amplification never change.
   */
  fun crafted(orb: CraftOrb, item: Item, rune: CrownRune, loot: LootGenerator): Item {
    val random = Random(loot.nextInt(0, Int.MAX_VALUE))
    fun oneMore(): List<Affix> =
      item.affixes + rune.pool.filter { t -> item.affixes.none { it.type == t } }.shuffled(random).take(1).map { affix(it, item.itemLevel, Rarity.RARE, random) }
    return when (orb) {
      CraftOrb.TRANSMUTATION, CraftOrb.ALTERATION -> item.copy(rarity = Rarity.MAGIC, affixes = affixes(rune, 1 + random.nextInt(2), item.itemLevel, Rarity.MAGIC, random))
      CraftOrb.REGAL, CraftOrb.EXALT -> item.copy(rarity = Rarity.RARE, affixes = oneMore())
      CraftOrb.CHAOS -> item.copy(affixes = affixes(rune, RARE_AFFIXES, item.itemLevel, Rarity.RARE, random))
      CraftOrb.MOONSTONE -> OrbCrafting.refine(item, loot)
      CraftOrb.UNMAKING -> item.copy(affixes = item.affixes - item.affixes[random.nextInt(item.affixes.size)])
    }
  }

  // ---- in the sockets ----

  /** The allocated passives [socket] reaches. */
  fun reached(socket: JewelSocket, passives: Set<String>): List<PassiveNode> = socket.within.filter { it.id in passives }

  /**
   * What [item] in [socket] adds to the passives it reaches: its [Item.amplify] percent of every benefit they give (all ranks), added up before it is rounded.
   * A Keystone's drawbacks are never amplified, nor is its rule.
   */
  fun amplified(socket: JewelSocket, item: Item, passives: Set<String>, ranks: Map<String, Int>): Stats {
    val gains = Stats.sum(reached(socket, passives).map { n -> PassiveTree.bonusAt(n, PassiveTree.rank(n.id, passives, ranks)).map { it.coerceAtLeast(0) } })
    return gains.map { (it * item.amplify / 100f).roundToInt() }
  }

  /** Everything the runes in open sockets give: their own stats and the amplification. A rune in a closed socket (after a respec) sleeps. */
  fun bonus(runes: Map<String, Item>, passives: Set<String>, ranks: Map<String, Int>): Stats = Stats.sum(
    PassiveTree.sockets.mapNotNull { s ->
      val item = runes[s.id]?.takeIf { s.open(passives) } ?: return@mapNotNull null
      item.stats + amplified(s, item, passives, ranks)
    },
  )
}
