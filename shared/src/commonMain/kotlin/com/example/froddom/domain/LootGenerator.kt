package com.example.froddom.domain

import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * A gear base: the plain item a roll starts from. [tier] 1–3 bases unlock at item level
 * [minLevel] and carry bigger implicits, so a high-iLvl Normal (white) base is worth crafting on.
 * Base names are persisted ([Item.baseName]): never rename one.
 */
data class ItemBase(
  val name: String,
  val slot: Slot,
  val tier: Int,
  val minLevel: Int,
  /** Session 14: the base's native class-flavor line, e.g. "Paladin" or "Rogue skirmisher" (empty for plain bases). */
  val flavor: String = "",
  /** Session 14: the classes whose preferred base this is ([ClassBases]); empty for plain bases. */
  val classes: Set<HeroClass> = emptySet(),
  /** Session 35: the Woodland Wanderer (a creature's display name) that alone drops this base; empty for every other base. */
  val wanderer: String = "",
  /** Session 39: a Rift Base ([LootGenerator.RIFT_BASES]): only Shattered Crown Rifts of Tier [LootGenerator.RIFT_BASE_TIER]+ drop it. */
  val rift: Boolean = false,
  /** Session 56: a two-handed weapon: nothing fits in the off hand beside it. */
  val twoHanded: Boolean = false,
  val implicit: (Int) -> Stats,
) {
  /** Session 68: a wand, staff or tome: a hand-held base with Spell Power of its own, which rolls a caster's affixes ([CasterGear]). */
  val caster: Boolean = (slot == Slot.MAIN_HAND || slot == Slot.OFF_HAND) && implicit(1).spellPowerPct > 0

  /** Session 14: a class-flavored signature base (Sun-Scepter, Bramble-Staff, ..., Shadow Hood). */
  val signature: Boolean get() = flavor.isNotEmpty()
}

/**
 * Rolls random gear, Diablo-style: pick a base for a slot, pick a rarity, then roll that rarity's
 * number of distinct affixes, each scaled by item level. Deterministic for a given [Random].
 */
class LootGenerator(private val random: Random, nextId: Long = 1L) {
  /** The id the next rolled item gets; persisted as [HeroState.nextItemId]. */
  var nextId: Long = nextId
    private set

  /** Session 49: the highest item level this hero's loot can have ([HeroState.itemCeiling]; the engine keeps it current). */
  var ceiling: Int = MAX_ITEM_LEVEL

  /** [itemLevel] held within 1..[ceiling]. */
  private fun capped(itemLevel: Int): Int = itemLevel.coerceIn(1, ceiling)

  /** Hands out a fresh id (e.g. for an item withdrawn from the shared stash). */
  fun reserveId(): Long = nextId++

  /** A uniformly random int in [from, until), from the injected [Random]. */
  fun nextInt(from: Int, until: Int): Int = random.nextInt(from, until)
  fun nextFloat(): Float = random.nextFloat()

  /**
   * One random drop. Session 56: a Relic is always one of the Uniques whose window holds its item level ([UniqueItems]), drawn by weight, more
   * often one that [source] favours; [areaLevel] is the ceiling of the place it falls in ([UniqueItems.levelIn]). [parodies] off leaves only the
   * plain legends (the reforged Crown). If no Unique is made for [slot] at that level, it is a Rare.
   */
  fun roll(
    itemLevel: Int, minRarity: Rarity = Rarity.NORMAL, slot: Slot? = null, magicFind: Int = 0, parodies: Boolean = true, areaLevel: Int = itemLevel, source: UniqueSource? = null,
  ): Item {
    val rarity = maxOf(rollRarity(magicFind), minRarity)
    val level = capped(itemLevel)
    if (rarity == Rarity.RELIC) rollUnique(itemLevel, slot, areaLevel, source, parodies)?.let { return it }
    val base = basesFor(level, slot).random(random)
    return build(base, if (rarity == Rarity.RELIC) Rarity.RARE else rarity, level)
  }

  /** Session 56: a Unique out of the drop table (see [roll]), or null if none is made for [slot] at this level. */
  fun rollUnique(itemLevel: Int, slot: Slot? = null, areaLevel: Int = itemLevel, source: UniqueSource? = null, parodies: Boolean = true): Item? {
    val level = capped(UniqueItems.levelIn(itemLevel, areaLevel))
    val pool = UniqueItems.eligible(level, slot, source).filter { parodies || it is RelicLegend }
    return if (pool.isEmpty()) null else unique(UniqueItems.pick(pool, source, random), level, slot)
  }

  /** Session 13: [unique] itself at [itemLevel] (held inside its window): its base's implicit and its lines rolled for that level. */
  fun unique(unique: UniqueItem, itemLevel: Int, slot: Slot? = null): Item {
    val level = capped(itemLevel).coerceIn(unique.window)
    val base = when (unique) {
      is ParodyRelic -> base(unique.baseName)!!
      is ChaseUnique -> base(unique.baseName)!!
      is RelicLegend -> basesFor(level, slot).filter { unique.fits(it.slot) }.random(random)
    }
    val affixes = if (unique.lines.isEmpty()) rollAffixes(Rarity.RELIC.maxAffixes, level, Rarity.RELIC, base)
    else unique.lines.map { t -> Affix(t, ParodyRelic.boosted(rollValue(t, level, Rarity.RELIC))) }
    return Item(nextId++, unique.displayName, base.slot, Rarity.RELIC, level, base.implicit(level), affixes, base.name)
  }

  fun parodyRelic(relic: ParodyRelic, itemLevel: Int): Item = unique(relic, itemLevel)

  /**
   * A Normal crafting base: a white item of the best base tier [itemLevel] allows, for orb crafting.
   * Champions drop these a couple of levels above the area.
   */
  fun rollBase(itemLevel: Int, slot: Slot? = null): Item {
    val level = capped(itemLevel)
    val eligible = basesFor(level, slot)
    // Session 14: the class-flavored signature bases scale with item level instead of tiers, so they stay
    // in the crafting-base pool beside the best plain tier.
    val top = eligible.filter { !it.signature }.maxOfOrNull { it.tier } ?: eligible.maxOf { it.tier }
    return build(eligible.filter { it.tier == top || it.signature }.random(random), Rarity.NORMAL, level)
  }

  /**
   * Session 35: the trophy a Woodland Wanderer may drop: its own base [name] ([WANDERER_BASES]), Magic or (40%) Rare, with that rarity's
   * ordinary affixes. The one way such a base is ever made: [roll], [rollBase] and the shop only draw from [BASES].
   */
  fun rollWandererBase(name: String, itemLevel: Int): Item {
    val base = WANDERER_BASES.first { it.name == name }
    return build(base, if (random.nextFloat() < WANDERER_RARE_CHANCE) Rarity.RARE else Rarity.MAGIC, capped(itemLevel))
  }

  /**
   * Session 39: one of the three Rift Bases ([RIFT_BASES], or the one named [name]), Magic or ([RIFT_BASE_RARE_CHANCE]) Rare, at
   * [itemLevel] (Session 50: the Rift rolls it under its tier's ceiling, [DropTier]). Only a Shattered Crown Rift of Tier [RIFT_BASE_TIER]+ calls this: [roll], [rollBase] and the shop never can.
   */
  fun rollRiftBase(name: String? = null, itemLevel: Int = ceiling): Item {
    val base = name?.let { n -> RIFT_BASES.first { it.name == n } } ?: RIFT_BASES.random(random)
    return build(base, if (random.nextFloat() < RIFT_BASE_RARE_CHANCE) Rarity.RARE else Rarity.MAGIC, capped(itemLevel))
  }

  /**
   * A green Set piece for [itemLevel]: one of [set], or of any set that drops at that level (likelier [heroClass]'s own), its piece drawn by weight
   * ([ItemSet.pick]). Session 75: at a level no set drops at it is a Rare, as a Relic is where there is no Unique.
   */
  fun rollSetItem(itemLevel: Int, set: ItemSet? = null, heroClass: HeroClass? = null): Item {
    val level = capped(itemLevel)
    val s = set ?: ItemSet.pickAt(level, heroClass, random) ?: return build(basesFor(level, null).random(random), Rarity.RARE, level)
    return setItem(s.pick(random), itemLevel)
  }

  fun setItem(piece: SetPiece, itemLevel: Int): Item {
    val level = capped(itemLevel)
    val base = BASES.first { it.name == piece.baseName }
    val boost = ItemSet.ofPiece(piece.name)?.affixBoost ?: ItemSet.AFFIX_BOOST
    val affixes = piece.affixes.map { t ->
      val v = (affixMid(t, level) * AFFIX_SCALE * coreAffixScale(t, level) * boost * (0.9f + random.nextFloat() * 0.2f)).roundToInt().coerceAtLeast(1)
      Affix(t, v)
    }
    return Item(nextId++, piece.name, piece.slot, Rarity.SET, level, base.implicit(level), affixes, base.name)
  }

  /**
   * Rarity odds before magic find: 60% Normal, ~28% Magic, ~11.85% Rare and a 0.15% Relic. Never Set.
   * Session 6: Relics are a separate per-mille roll that magic find only nudges ([relicPerMille]),
   * instead of the bottom of the 0–99 roll that magic find used to push straight into Relic
   * (a boss's +20 magic find made 22% of its drops Relics; now under 1%). Session 38 quarters them: of the rolls that used to
   * be Relics one in four still is, at any magic find, and the other three are Rares. Every other roll comes out as it did.
   */
  fun rollRarity(magicFind: Int = 0): Rarity {
    val roll = random.nextInt(RARITY_ROLL)
    if (roll < relicWeight(magicFind)) return Rarity.RELIC
    val r = roll % 1000 / 10 - magicFind
    return when {
      r < 12 -> Rarity.RARE
      r < 40 -> Rarity.MAGIC
      else -> Rarity.NORMAL
    }
  }

  private fun build(base: ItemBase, rarity: Rarity, level: Int): Item {
    val count = random.nextInt(rarity.minAffixes, rarity.maxAffixes + 1)
    val affixes = rollAffixes(count, level, rarity, base)
    return Item(
      id = nextId++,
      name = nameFor(base, rarity, affixes),
      slot = base.slot,
      rarity = rarity,
      itemLevel = level,
      implicit = base.implicit(level),
      affixes = affixes,
      baseName = base.name,
    )
  }

  /**
   * [count] affixes of distinct random types, rolled for [level] and [rarity]. Session 68: a caster [base] draws them by [CasterGear.WEIGHTS] instead, on a
   * stream seeded by the shuffle, so whatever is rolled after it comes out as it always did.
   */
  fun rollAffixes(count: Int, level: Int, rarity: Rarity, base: ItemBase? = null): List<Affix> {
    val order = AffixType.ROLLABLE.shuffled(random)
    val types = if (base?.caster != true) order.take(count) else {
      val own = Random(order.fold(nextId * CASTER_STREAM) { seed, t -> seed * 31 + t.ordinal })
      buildList { repeat(count) { CasterGear.pick(this, own)?.let(::add) } }
    }
    return types.map { type -> Affix(type, rollValue(type, level, rarity)) }
  }

  /** One affix of [type], rolled for [level] and [rarity]. */
  fun rollAffix(type: AffixType, level: Int, rarity: Rarity): Affix = Affix(type, rollValue(type, level, rarity))

  /** Picks a random affix type not already in [exclude], as a [base] of its kind rolls them; null if every type is taken. */
  fun pickAffixType(exclude: Collection<AffixType>, base: ItemBase? = null): AffixType? =
    if (base?.caster == true) CasterGear.pick(exclude, random)
    else AffixType.ROLLABLE.filter { it !in exclude }.takeIf { it.isNotEmpty() }?.random(random)

  /** A Rare's name; a Wanderer's trophy keeps its base in it ("Gloom Moon-Silk Cowl"). */
  fun rareName(baseName: String): String = if (isWandererBase(baseName) || isRiftBase(baseName)) "${RARE_FIRST.random(random)} $baseName" else rareName()

  fun rareName(): String = "${RARE_FIRST.random(random)} ${RARE_SECOND.random(random)}"

  /** Base + per-level growth (Session 8: ×[AFFIX_SCALE]), ±25% spread, and Relics roll 50% higher. */
  internal fun rollValue(type: AffixType, level: Int, rarity: Rarity): Int {
    val mid = (type.min + type.perLevel * level) * AFFIX_SCALE * coreAffixScale(type, level)
    val rolled = mid * (0.75f + random.nextFloat() * 0.5f) * (if (rarity == Rarity.RELIC) 1.5f else 1f)
    return rolled.roundToInt().coerceAtLeast(1)
  }

  /** Session 13 Moonstone: a fresh value for [item]'s [type] line, uniformly within its [itemAffixRange]. */
  fun rerollValue(item: Item, type: AffixType): Int {
    val r = itemAffixRange(item, type)
    return random.nextInt(r.first, r.last + 1)
  }

  private fun basesFor(level: Int, slot: Slot?): List<ItemBase> =
    BASES.filter { it.minLevel <= level && (slot == null || it.slot == slot) }

  private fun nameFor(base: ItemBase, rarity: Rarity, affixes: List<Affix>): String = when (rarity) {
    Rarity.NORMAL -> base.name
    Rarity.MAGIC -> magicName(base.name, affixes)
    Rarity.RARE -> rareName(base.name)
    Rarity.RELIC, Rarity.SET -> base.name // named by [unique] / [setItem]
  }

  companion object {
    /**
     * The item-level ceiling until Matriarch Vespera falls (then [VESPERA_ITEM_LEVEL]): nothing drops or is made above it. Session 53: 29
     * (was 25 from Session 39), the top of the Petrified Root-Vaults, so iLvl 26–29 upgrades can be earned on the way to her.
     */
    const val MAX_ITEM_LEVEL = 29

    /** Session 49: the ceiling once Matriarch Vespera has fallen ([HeroState.itemCeiling]). */
    const val VESPERA_ITEM_LEVEL = 30

    /** Session 60: the ceiling once the hero has ridden the Sunstone Lift: Act III's gear, iLvl 31–34. */
    const val ACT3_ITEM_LEVEL = 34
    /** Session 61: and once they have climbed into the Clockwork Belfry: iLvl 34–37. */
    const val BELFRY_ITEM_LEVEL = 37
    /** Session 65: and at the Sunstone Spire Summit: iLvl 37–40, the best there is. */
    const val SUMMIT_ITEM_LEVEL = 40
    /** Session 69: and Act IV's, the game's last: iLvl 41–44 fall in the Starfall Sanctum, 41–50 in Rift Tiers 13–15. */
    const val STARFALL_ITEM_LEVEL = 50
    private const val CASTER_STREAM = 6_800_003L
    /**
     * Session 60: each item level past [VESPERA_ITEM_LEVEL] adds this share to every affix, on top of its usual growth (about 3% a level by then),
     * so a piece from Act III is plainly better than one from the Hollow Throne.
     */
    const val SUNSTONE_STEP = 0.04f
    fun sunstoneScale(level: Int): Float = 1f + SUNSTONE_STEP * (level - VESPERA_ITEM_LEVEL).coerceIn(0, STARFALL_ITEM_LEVEL - VESPERA_ITEM_LEVEL)

    /** "Keen Oak Cudgel of the Hare": first affix as prefix, second as suffix. */
    fun magicName(baseName: String, affixes: List<Affix>): String = buildString {
      val first = affixes.getOrNull(0)
      val second = affixes.getOrNull(1)
      if (first != null) append(first.type.prefix).append(' ')
      append(baseName)
      if (second != null) append(' ').append(second.type.suffix)
    }

    /**
     * Session 5: every normal creature's item drop chance ([EnemyType.lootChance]) is scaled by this
     * (−45%), so bags fill slower and white bases / blue drops mean something. Bosses, champion
     * spoils, chests and breakables are unaffected. Session 10 trims it another 25% (0.55 → 0.41).
     */
    const val CREATURE_DROP_RATE = 0.41f

    /**
     * Session 8 itemisation pass: every affix roll (Magic, Rare, Relic and Set alike) is scaled to 62%
     * of its Session 7 value (−38%), so three early pieces give an edge instead of trivialising the
     * Hollow. Implicits are unchanged.
     */
    const val AFFIX_SCALE = 0.62f

    /**
     * Session 10: flat +Damage and +Max HP rolls are cut a further 30% up to iLvl [CORE_TAPER_FROM]
     * (three iLvl 4–8 pieces used to take a 13-damage hit to ~47), then the cut fades linearly back to
     * none by iLvl [CORE_TAPER_TO], so late Act gear still keeps pace with the monster curve.
     */
    const val CORE_AFFIX_CUT = 0.30f
    const val CORE_TAPER_FROM = 12
    const val CORE_TAPER_TO = 24

    /** The Session 10 multiplier on [type]'s rolls at [level] (1 for every affix but flat damage and Max HP), and Act III's [sunstoneScale]. */
    fun coreAffixScale(type: AffixType, level: Int): Float {
      if (type != AffixType.FLAT_DAMAGE && type != AffixType.MAX_HP) return sunstoneScale(level)
      val t = ((level - CORE_TAPER_FROM).toFloat() / (CORE_TAPER_TO - CORE_TAPER_FROM)).coerceIn(0f, 1f)
      return (1f - CORE_AFFIX_CUT * (1f - t)) * sunstoneScale(level)
    }

    /** Base Relic odds out of [RARITY_ROLL]: 0.15% (Session 38; 0.6% since Session 6, 2% before it). */
    const val RELIC_WEIGHT = 6
    /** The rarity die. It was 1000 until Session 38: four times the sides quarters the Relics. */
    const val RARITY_ROLL = 4000
    /** Every [RELIC_MF_STEP] points of magic find add one more [RELIC_WEIGHT] (so +40 MF doubles it). */
    const val RELIC_MF_STEP = 40f

    /** Relic odds out of [RARITY_ROLL] at [magicFind]. */
    fun relicWeight(magicFind: Int): Int =
      (RELIC_WEIGHT * (1f + magicFind.coerceAtLeast(0) / RELIC_MF_STEP)).roundToInt()

    /** Item levels at which tier 2 and tier 3 bases start dropping. */
    const val TIER2_LEVEL = 6
    const val TIER3_LEVEL = 11

    /**
     * Every base. The tier-1 bases keep their Session 1 implicits (old saves are matched on them),
     * except that shields now also carry Block Chance, and (Session 68) wands and tomes Spell Power.
     */
    val BASES = listOf(
      // ---- Main hand: maces/cudgels hit hardest, swords swing fastest, wands cast fastest ----
      ItemBase("Oak Cudgel", Slot.MAIN_HAND, 1, 1) { Stats(flatDamage = 3 + it) },
      ItemBase("Thorn Sword", Slot.MAIN_HAND, 1, 1) { Stats(flatDamage = 2 + it, attackSpeedPct = 5) },
      ItemBase("Willow Wand", Slot.MAIN_HAND, 1, 1) { Stats(flatDamage = 2 + it, castSpeedPct = 5, spellPowerPct = 3 + CasterGear.spellPower(it, 60)) },
      ItemBase("Ironbark Mace", Slot.MAIN_HAND, 2, TIER2_LEVEL) { Stats(flatDamage = 6 + it + it / 2) },
      ItemBase("Briar Rapier", Slot.MAIN_HAND, 2, TIER2_LEVEL) { Stats(flatDamage = 4 + it, attackSpeedPct = 10) },
      ItemBase("Hazel Wand", Slot.MAIN_HAND, 2, TIER2_LEVEL) { Stats(flatDamage = 3 + it, castSpeedPct = 10, spellPowerPct = 7 + CasterGear.spellPower(it, 80)) },
      ItemBase("Heartwood Maul", Slot.MAIN_HAND, 3, TIER3_LEVEL) { Stats(flatDamage = 10 + 2 * it) },
      ItemBase("Moonsteel Sabre", Slot.MAIN_HAND, 3, TIER3_LEVEL) { Stats(flatDamage = 6 + it + it / 2, attackSpeedPct = 15) },
      ItemBase("Elderwood Wand", Slot.MAIN_HAND, 3, TIER3_LEVEL) { Stats(flatDamage = 4 + it, castSpeedPct = 15, spellPowerPct = 12 + CasterGear.spellPower(it)) },
      // ---- Off hand: shields block, tomes deepen the mana well ----
      ItemBase("Acorn Buckler", Slot.OFF_HAND, 1, 1) { Stats(armour = 6 + 2 * it, blockChance = 5) },
      ItemBase("Toadstool Tome", Slot.OFF_HAND, 1, 1) { Stats(maxMana = 10 + 3 * it, spellPowerPct = 2 + CasterGear.spellPower(it, 20)) },
      ItemBase("Oak Kite Shield", Slot.OFF_HAND, 2, TIER2_LEVEL) { Stats(armour = 10 + 3 * it, blockChance = 10) },
      ItemBase("Mushroom Grimoire", Slot.OFF_HAND, 2, TIER2_LEVEL) { Stats(maxMana = 15 + 4 * it, spellPowerPct = 8 + CasterGear.spellPower(it, 25)) },
      ItemBase("Tower of Bark", Slot.OFF_HAND, 3, TIER3_LEVEL) { Stats(armour = 16 + 4 * it, blockChance = 15) },
      ItemBase("Starbound Codex", Slot.OFF_HAND, 3, TIER3_LEVEL) { Stats(maxMana = 20 + 5 * it, spellPowerPct = 15 + CasterGear.spellPower(it, 30)) },
      // ---- Chest ----
      ItemBase("Quilted Gambeson", Slot.CHEST, 1, 1) { Stats(armour = 8 + 2 * it, maxHp = 5 + it) },
      ItemBase("Rabbit-Hide Robe", Slot.CHEST, 1, 1) { Stats(maxMana = 12 + 2 * it, armour = 3 + it) },
      ItemBase("Chainmoss Hauberk", Slot.CHEST, 2, TIER2_LEVEL) { Stats(armour = 14 + 3 * it, maxHp = 10 + 2 * it) },
      ItemBase("Owlfeather Robe", Slot.CHEST, 2, TIER2_LEVEL) { Stats(maxMana = 20 + 3 * it, armour = 5 + it, castSpeedPct = 5) },
      ItemBase("Ironbark Plate", Slot.CHEST, 3, TIER3_LEVEL) { Stats(armour = 22 + 4 * it, maxHp = 20 + 3 * it) },
      ItemBase("Midnight Vestments", Slot.CHEST, 3, TIER3_LEVEL) { Stats(maxMana = 30 + 4 * it, armour = 8 + it, spellPowerPct = 10) },
      // ---- Boots: Move Speed implicits ----
      ItemBase("Hobnail Boots", Slot.BOOTS, 1, 1) { Stats(armour = 3 + it, moveSpeedPct = 4) },
      ItemBase("Mossy Sandals", Slot.BOOTS, 1, 1) { Stats(moveSpeedPct = 8) },
      ItemBase("Hare-Hide Boots", Slot.BOOTS, 2, TIER2_LEVEL) { Stats(moveSpeedPct = 12, armour = 2 + it / 2) },
      ItemBase("Bramble Greaves", Slot.BOOTS, 2, TIER2_LEVEL) { Stats(armour = 8 + 2 * it, moveSpeedPct = 6) },
      ItemBase("Windrunner Boots", Slot.BOOTS, 3, TIER3_LEVEL) { Stats(moveSpeedPct = 16, armour = 4 + it / 2) },
      ItemBase("Ironroot Sabatons", Slot.BOOTS, 3, TIER3_LEVEL) { Stats(armour = 14 + 3 * it, moveSpeedPct = 8) },
      // ---- Rings ----
      ItemBase("Copper Band", Slot.RING, 1, 1) { Stats(maxHp = 5 + it) },
      ItemBase("Hazelnut Ring", Slot.RING, 1, 1) { Stats(maxMana = 5 + it) },
      ItemBase("Silver Acorn Ring", Slot.RING, 2, TIER2_LEVEL) { Stats(critChance = 4, maxHp = 5 + it) },
      ItemBase("Amber Ring", Slot.RING, 2, TIER2_LEVEL) { Stats(lifeOnHit = 2, maxMana = 5 + it) },
      ItemBase("Moonstone Ring", Slot.RING, 3, TIER3_LEVEL) { Stats(critChance = 6, castSpeedPct = 6) },
      ItemBase("Gold Signet", Slot.RING, 3, TIER3_LEVEL) { Stats(damagePct = 10, maxHp = 10 + it) },
      // ---- Amulets ----
      ItemBase("Bone Charm", Slot.AMULET, 1, 1) { Stats(critChance = 2) },
      ItemBase("Acorn Locket", Slot.AMULET, 1, 1) { Stats(spellPowerPct = 5) },
      ItemBase("Amber Talisman", Slot.AMULET, 2, TIER2_LEVEL) { Stats(damagePct = 8) },
      ItemBase("Owl Pendant", Slot.AMULET, 2, TIER2_LEVEL) { Stats(spellPowerPct = 12) },
      ItemBase("Heartwood Torc", Slot.AMULET, 3, TIER3_LEVEL) { Stats(damagePct = 15, maxHp = 15 + it) },
      ItemBase("Starlight Pendant", Slot.AMULET, 3, TIER3_LEVEL) { Stats(spellPowerPct = 20, critChance = 3) },
      // ---- Head (Session 3) ----
      ItemBase("Wool Hood", Slot.HEAD, 1, 1) { Stats(maxHp = 4 + it, maxMana = 4 + it) },
      ItemBase("Acorn Cap Helm", Slot.HEAD, 1, 1) { Stats(armour = 4 + 2 * it) },
      ItemBase("Iron Pot Helm", Slot.HEAD, 2, TIER2_LEVEL) { Stats(armour = 8 + 3 * it, maxHp = 5 + it) },
      ItemBase("Owl-Feather Cowl", Slot.HEAD, 2, TIER2_LEVEL) { Stats(maxMana = 10 + 2 * it, castSpeedPct = 6) },
      ItemBase("Ironbark Helm", Slot.HEAD, 3, TIER3_LEVEL) { Stats(armour = 14 + 4 * it, maxHp = 10 + 2 * it) },
      ItemBase("Starweave Circlet", Slot.HEAD, 3, TIER3_LEVEL) { Stats(maxMana = 20 + 3 * it, spellPowerPct = 12, critChance = 3) },
      // ---- Session 14: class-flavored signature bases (appended: older indices unchanged). Tier 2 for the level
      // requirement (Lv 4+), dropping from iLvl [SIGNATURE_LEVEL]; their native implicits grow with item level. ----
      ItemBase("Sun-Scepter", Slot.MAIN_HAND, 2, SIGNATURE_LEVEL, "Paladin", setOf(HeroClass.PALADIN)) {
        Stats(flatDamage = 4 + it + it / 3, damagePct = 4 + it / 4, holyDamagePct = 10 + it / 2)
      },
      ItemBase("Bramble-Staff", Slot.MAIN_HAND, 2, SIGNATURE_LEVEL, "Warlock", setOf(HeroClass.WARLOCK)) {
        Stats(flatDamage = 3 + it + it / 4, spellPowerPct = 5 + it / 3 + CasterGear.spellPower(it, 75), shadowDamagePct = 10 + it / 2)
      },
      ItemBase("Oak-Maul", Slot.MAIN_HAND, 2, SIGNATURE_LEVEL, "Bear Guardian", setOf(HeroClass.TEDDY_GUARDIAN)) {
        Stats(flatDamage = 6 + it + it / 2, heavyHitPct = 12 + it / 2)
      },
      ItemBase("Fang-Dirk", Slot.MAIN_HAND, 2, SIGNATURE_LEVEL, "Weasel Skirmisher", setOf(HeroClass.WEASEL_SKIRMISHER)) {
        Stats(flatDamage = 2 + it + it / 4, attackSpeedPct = 8 + it / 4, critChance = 3 + it / 6)
      },
      ItemBase("Full Visor", Slot.HEAD, 2, SIGNATURE_LEVEL, "Vanguard", setOf(HeroClass.PALADIN, HeroClass.TEDDY_GUARDIAN)) {
        Stats(armour = 12 + 4 * it + it / 2)
      },
      ItemBase("Runed Circlet", Slot.HEAD, 2, SIGNATURE_LEVEL, "Runesmith", setOf(HeroClass.PALADIN, HeroClass.WARLOCK)) {
        Stats(maxHp = 8 + 2 * it, cooldownReductionPct = 3 + it / 6)
      },
      ItemBase("Shadow Hood", Slot.HEAD, 2, SIGNATURE_LEVEL, "Skulker", setOf(HeroClass.WARLOCK, HeroClass.WEASEL_SKIRMISHER)) {
        Stats(moveSpeedPct = 4 + it / 8, evasionPct = 4 + it / 5)
      },
    )

    /** Session 14: the item level the class-flavored signature bases start dropping at. */
    const val SIGNATURE_LEVEL = 4

    /**
     * Session 35: the Woodland Wanderers' own bases, one each. Kept out of [BASES], so no creature, chest, boss or shop can roll one:
     * only [rollWandererBase] makes them. Their utility implicits are the same at every item level.
     */
    val WANDERER_BASES = listOf(
      ItemBase("Gilded Dowsing Satchel", Slot.OFF_HAND, 2, TIER2_LEVEL, wanderer = "Gilded Niffler-Mole") { Stats(magicFindPct = 22, pickupRadiusPct = 30) },
      ItemBase("Moon-Silk Cowl", Slot.HEAD, 2, TIER2_LEVEL, wanderer = "Lunar Silkmoth") { Stats(moveSpeedPct = 15, shrineDurationPct = 25) },
      // Froddom has no glove slot: the bracers are clasped on in the ring's place.
      ItemBase("Filigree Chrono-Bracers", Slot.RING, 3, TIER3_LEVEL, wanderer = "Clockwork Relic-Scarab") { Stats(cooldownReductionPct = 14, magicFindPct = 15) },
      ItemBase("Amber-Root Carapace", Slot.CHEST, 3, TIER3_LEVEL, wanderer = "Ancient Moss-Stag Beetle") { Stats(armourPct = 18, lifeRegen = 5) },
    )
    /** How often a Wanderer's trophy is Rare rather than Magic. */
    const val WANDERER_RARE_CHANCE = 0.4f
    private val wandererNames = WANDERER_BASES.map { it.name }.toSet()
    fun isWandererBase(baseName: String): Boolean = baseName in wandererNames

    /**
     * Session 39: the three Rift Bases, kept out of [BASES] like the Wanderers' (no creature, chest, boss or shop outside a Rift can roll one).
     * Their strong implicits are fixed at every item level.
     */
    val RIFT_BASES = listOf(
      ItemBase("Opaline Signet", Slot.RING, 3, RIFT_BASE_LEVEL, rift = true) { Stats(damagePct = 14, magicFindPct = 10) },
      ItemBase("Crown-Guard Greathelm", Slot.HEAD, 3, RIFT_BASE_LEVEL, rift = true) { Stats(armourPct = 22, maxHp = 35) },
      // Froddom has no cloak slot: the cloak is worn as body armour.
      ItemBase("Phantom-Weave Cloak", Slot.CHEST, 3, RIFT_BASE_LEVEL, rift = true) { Stats(evasionPct = 14, moveSpeedPct = 12) },
    )
    /** The lowest Rift Tier whose Guardian and Named Rares can drop a Rift Base, and how often one is Rare rather than Magic. */
    const val RIFT_BASE_TIER = 5
    private const val RIFT_BASE_LEVEL = 25
    const val RIFT_BASE_RARE_CHANCE = 0.4f
    private val riftNames = RIFT_BASES.map { it.name }.toSet()
    fun isRiftBase(baseName: String): Boolean = baseName in riftNames

    /**
     * Session 56: the [ChaseUnique]s' own bases, kept out of [BASES] too: only those Uniques are made on them. The Great-Maul fills both hands, and hits
     * for what a weapon and an off-hand give together.
     */
    val UNIQUE_BASES = listOf(
      ItemBase("Geode Great-Maul", Slot.MAIN_HAND, 3, UniqueItems.DEEP_LEVEL, twoHanded = true) { Stats(flatDamage = 16 + 3 * it, heavyHitPct = 15 + it / 2, critChance = 5 + it / 5) },
      ItemBase("Venom-Spire", Slot.MAIN_HAND, 3, 24) { Stats(flatDamage = 4 + it + it / 4, spellPowerPct = 14 + it / 2 + CasterGear.spellPower(it, 75), castSpeedPct = 8 + it / 3) },
      ItemBase("Chitin Aegis", Slot.OFF_HAND, 3, 24) { Stats(armour = 22 + 5 * it, blockChance = 12 + it / 3) },
      ItemBase("Void-Root Striders", Slot.BOOTS, 3, UniqueItems.DEEP_LEVEL) { Stats(moveSpeedPct = 12 + it / 3, armour = 6 + it) },
      ItemBase("Sun-Lantern", Slot.OFF_HAND, 3, UniqueItems.DEEP_LEVEL) { Stats(maxMana = 20 + 4 * it, spellPowerPct = 6 + it / 3 + CasterGear.spellPower(it, 30), magicFindPct = 4 + it / 3) },
      ItemBase("Shatterer's Signet", Slot.RING, 3, 25) { (it / 3).let { n -> Stats(damagePct = 4 + n, spellPowerPct = n, holyDamagePct = n, shadowDamagePct = n, heavyHitPct = n) } },
      // Session 67: the pinnacle Uniques'.
      ItemBase("Daybreak Spire", Slot.MAIN_HAND, 3, 37) { Stats(flatDamage = 4 + it + it / 4, spellPowerPct = 20 + it * 5 / 8 + CasterGear.spellPower(it), castSpeedPct = 10 + it / 3) },
      ItemBase("Midnight Escapement", Slot.AMULET, 3, 35) { Stats(damagePct = 8 + it / 3, cooldownReductionPct = 4 + it / 8, evasionPct = 2 + it / 10) },
      ItemBase("Sunstone Cuirass", Slot.CHEST, 3, 36) { Stats(armour = 26 + 4 * it + it / 2, maxHp = 20 + 3 * it + it / 2, lifeRegen = it / 5) },
      // Session 71: Act IV's.
      ItemBase("Star-Crown", Slot.HEAD, 3, 48) { Stats(armour = 16 + 4 * it, maxHp = 20 + 2 * it, maxMana = 20 + it, damagePct = 4 + it / 5, spellPowerPct = 6 + it / 5) },
    )

    private val baseByName = (BASES + WANDERER_BASES + RIFT_BASES + UNIQUE_BASES).associateBy { it.name }

    fun base(name: String): ItemBase? = baseByName[name]

    /**
     * The base an item was rolled from: by [Item.baseName], or for pre-Session-3 items (no stored
     * base) recovered from its slot and implicit stats, ignoring the Block Chance shields gained
     * later (and Session 68's Spell Power on wands and tomes). Null for items whose implicit matches no base, e.g. hand-made test items.
     */
    fun baseOf(item: Item): ItemBase? = baseByName[item.baseName]
      ?: BASES.firstOrNull { it.slot == item.slot && it.implicit(item.itemLevel).let { i -> if (it.caster) i.copy(spellPowerPct = item.implicit.spellPowerPct) else i }.copy(blockChance = 0) == item.implicit.copy(blockChance = 0) }

    /** The middle of an affix's roll range at [level], before spread and the Relic bonus. */
    fun affixMid(type: AffixType, level: Int): Float = type.min + type.perLevel * level

    /**
     * Session 13: the [min–max] a fresh roll of [type] can land in at item [level] for [rarity] (Garrick's forge
     * shows it beside each affix, and the Moonstone of Refinement rerolls within it). Magic and Rare: ±25%
     * around the scaled mid; Relic: the same, ×1.5; Set: ±10% around the Set-boosted mid.
     */
    fun affixRange(type: AffixType, level: Int, rarity: Rarity, set: ItemSet? = null): IntRange {
      val mid = affixMid(type, level) * AFFIX_SCALE * coreAffixScale(type, level)
      val (lo, hi) = when (rarity) {
        Rarity.SET -> (set?.affixBoost ?: ItemSet.AFFIX_BOOST).let { mid * it * 0.9f to mid * it * 1.1f }
        Rarity.RELIC -> mid * 0.75f * 1.5f to mid * 1.25f * 1.5f
        else -> mid * 0.75f to mid * 1.25f
      }
      val min = lo.roundToInt().coerceAtLeast(1)
      return min..hi.roundToInt().coerceAtLeast(min)
    }

    /** The [affixRange] of [item]'s [type] line: a Unique's fixed lines are boosted ([ParodyRelic.BOOST]). */
    fun itemAffixRange(item: Item, type: AffixType): IntRange {
      val r = affixRange(type, item.itemLevel, item.rarity, item.set)
      if (item.slot == Slot.CROWN_RUNE) return CrownRunes.share(r)
      return if (UniqueItems.of(item)?.lines?.isNotEmpty() == true) ParodyRelic.boosted(r.first)..ParodyRelic.boosted(r.last) else r
    }

    /** Session 57: the [itemAffixRange] as [item]'s Temper ranks leave it, grown and rounded exactly like the stat itself ([Stats.scaledPct]). */
    fun temperedAffixRange(item: Item, type: AffixType): IntRange {
      fun tempered(v: Int) = v + (v * item.temperPct / 100f).roundToInt()
      return itemAffixRange(item, type).let { tempered(it.first)..tempered(it.last) }
    }

    private val RARE_FIRST = listOf("Briar", "Gloom", "Mossy", "Hollow", "Blight", "Dusk", "Bramble", "Ember", "Rook", "Thistle")
    private val RARE_SECOND = listOf("Bite", "Ward", "Fang", "Whisper", "Grip", "Hymn", "Mantle", "Spur", "Coil", "Song")
  }
}
