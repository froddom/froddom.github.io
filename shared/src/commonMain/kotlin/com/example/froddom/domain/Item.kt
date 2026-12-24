package com.example.froddom.domain

/**
 * The seven gear slots on the paper doll ([GEAR]). [HEAD] was added in Session 3 (appended: saves store slot names). Session 54:
 * [CROWN_RUNE] is not worn: it marks a [CrownRune], which goes in a Jewel Socket of the Passive Web. Session 55: nor is [RIFT_CREST], a map for the Rift Stone.
 */
enum class Slot(val displayName: String, val icon: String) {
  MAIN_HAND("Main Hand", "🗡"),
  OFF_HAND("Off Hand", "🛡"),
  CHEST("Chest", "🥋"),
  BOOTS("Boots", "🥾"),
  RING("Ring", "💍"),
  AMULET("Amulet", "📿"),
  HEAD("Head", "🎩"),
  CROWN_RUNE("Crown-Rune", "👑"),
  RIFT_CREST("Rift Crest", "✦"),
  /** Session 74: a [StarLens], a map for the Starlight Astrolabe. */
  STAR_LENS("Star-Lens", "✧"),
  ;

  companion object {
    /** The slots gear is worn in, rolled for and sold for: all but [CROWN_RUNE] and the two kinds of map. */
    val GEAR: List<Slot> = entries - CROWN_RUNE - RIFT_CREST - STAR_LENS
  }
}

/**
 * Item rarities, D2/PoE-style: white, blue, yellow, the gold-orange Relic tier, and green Set items.
 * [minAffixes]..[maxAffixes] is what a fresh drop rolls; [affixCap] is the most crafting can reach
 * (a Starlight Exalt fills a Rare up to it). Set items have fixed, named affixes and are never crafted.
 * [requirementBump] is how many levels the rarity adds to an item's level requirement (Session 4).
 */
enum class Rarity(
  val displayName: String,
  val color: Long,
  val minAffixes: Int,
  val maxAffixes: Int,
  val valueMultiplier: Int,
  val affixCap: Int,
  val requirementBump: Int,
) {
  NORMAL("Normal", 0xFFE8E2D0, 0, 0, 1, 0, 0),
  MAGIC("Magic", 0xFF6FA8FF, 1, 2, 3, 2, 0),
  RARE("Rare", 0xFFFFE04A, 3, 4, 7, 5, 1),
  RELIC("Relic", 0xFFFF8C1A, 5, 5, 15, 5, 2),
  SET("Set", 0xFF4CDB5A, 3, 3, 12, 3, 1),
  ;

  /** Relic and Set items keep their handcrafted affixes: no orbs, only Tempering (Session 4). */
  val handcrafted: Boolean get() = this == RELIC || this == SET
}

/**
 * A rollable stat modifier; values scale with item level ([min] + [perLevel] × level, rolled).
 * Session 13: [unique] affixes only appear on the parody Relics ([ParodyRelic]); random rolls, Regal and
 * Exalt never pick them (see [ROLLABLE]), so seeded loot streams are unchanged.
 */
enum class AffixType(
  val min: Int, val perLevel: Float, val toStats: (Int) -> Stats, val prefix: String, val suffix: String, val unique: Boolean = false,
) {
  FLAT_DAMAGE(2, 1.0f, { Stats(flatDamage = it) }, "Keen", "of Thorns"),
  ATTACK_SPEED(4, 0.6f, { Stats(attackSpeedPct = it) }, "Swift", "of the Hare"),
  CAST_SPEED(4, 0.6f, { Stats(castSpeedPct = it) }, "Murmuring", "of Whispers"),
  MAX_HP(10, 4.0f, { Stats(maxHp = it) }, "Hale", "of the Badger"),
  MAX_MANA(8, 3.0f, { Stats(maxMana = it) }, "Mystic", "of the Owl"),
  ARMOUR(4, 2.0f, { Stats(armour = it) }, "Barkskin", "of the Tortoise"),
  CRIT_CHANCE(2, 0.4f, { Stats(critChance = it) }, "Sharp", "of the Hawk"),
  MOVE_SPEED(3, 0.5f, { Stats(moveSpeedPct = it) }, "Fleet", "of the Fox"),
  LIFE_ON_HIT(1, 0.35f, { Stats(lifeOnHit = it) }, "Leeching", "of the Tick"),
  // ---- Session 13: parody-Relic lines (never rolled at random) ----
  SKILL_DAMAGE(3, 0.35f, { Stats(damagePct = it) }, "Gordon's", "of Gordon", unique = true),
  DAMAGE_REDUCTION(2, 0.25f, { Stats(damageReductionPct = it) }, "Harlequin's", "of the Jester", unique = true),
  COOLDOWN_REDUCTION(3, 0.3f, { Stats(cooldownReductionPct = it) }, "Wound-Up", "of the Spring", unique = true),
  TREASURE_FIND(8, 1.2f, { Stats(findPct = it) }, "Gilded", "of the Hoard", unique = true),
  /** Session 67: the pinnacle caster staff's line. Session 68: and a random one on wands, staves and tomes alone ([CasterGear.WEIGHTS]). */
  SPELL_POWER(4, 0.6f, { Stats(spellPowerPct = it) }, "Radiant", "of Daybreak", unique = true),
  ;

  /**
   * Session 14: tooltips group affixes PoE-style into Prefixes (raw power: damage, life, mana, armour, leech, the
   * parody damage / reduction lines) and Suffixes (speed, crit, cooldown, find). Display only: rolls are unchanged.
   */
  val isPrefix: Boolean get() = this in PREFIXES

  companion object {
    private val PREFIXES = setOf(FLAT_DAMAGE, MAX_HP, MAX_MANA, ARMOUR, LIFE_ON_HIT, SKILL_DAMAGE, DAMAGE_REDUCTION, SPELL_POWER)

    /** Every affix a random roll, Regal or Exalt can pick: the nine pre-Session-13 ones, in their old order. */
    val ROLLABLE: List<AffixType> = entries.filter { !it.unique }
  }
}

data class Affix(val type: AffixType, val value: Int) {
  val stats: Stats get() = type.toStats(value)
}

/**
 * A piece of gear. [implicit] is the base type's built-in stat; [affixes] are the random rolls.
 * [baseName] names its [ItemBase] (Session 3; empty for older saves, which fall back to matching
 * the implicit, see [LootGenerator.baseOf]). [temper] is Garrick's Temper rank (Session 4, 0..
 * [Blacksmith.MAX_TEMPER]): each rank grows every stat on the item by [Blacksmith.TEMPER_PCT_PER_RANK]%.
 * [forgingPotential] (Session 8) is the crafting budget orbs and Tempering spend.
 */
data class Item(
  val id: Long,
  val name: String,
  val slot: Slot,
  val rarity: Rarity,
  val itemLevel: Int,
  val implicit: Stats,
  val affixes: List<Affix>,
  val baseName: String = "",
  val temper: Int = 0,
  /** Session 8: what is left of the item's crafting budget (see [ForgingPotential]); 0 = locked. */
  val forgingPotential: Int = ForgingPotential.initial(id, itemLevel),
  /** Session 54: a Crown-Rune's rolled amplification of the passives in its socket's radius, in percent; 0 on everything else. */
  val amplify: Int = 0,
  /** Session 55: the tier and modifiers of a Rift Crest; null on everything else. */
  val crest: RiftCrest? = null,
  /** Session 74: the Vision and modifiers of a Star-Lens; null on everything else. */
  val lens: StarLens? = null,
) {
  /** A Rift Crest or a Star-Lens: worked with orbs alone and used up when played. */
  val isMap: Boolean get() = crest != null || lens != null
  /** The item's own stats before Tempering. */
  val rawStats: Stats get() = implicit + Stats.sum(affixes.map { it.stats })
  /** What the Temper ranks add to every stat, in percent. */
  val temperPct: Int get() = temper * Blacksmith.TEMPER_PCT_PER_RANK
  val stats: Stats get() = rawStats.scaledPct(temperPct)
  /** Session 56: which named Unique this is, if it is one. */
  val unique: UniqueItem? get() = UniqueItems.of(this)
  /** Session 56: held in both hands ([ItemBase.twoHanded]). */
  val twoHanded: Boolean get() = slot == Slot.MAIN_HAND && LootGenerator.base(baseName)?.twoHanded == true
  /**
   * Session 38: the lowest item level this Unique drops at (0 for everything else), and its rule-breaking power, if it has one. The
   * reforged Sun-Seed Crown is handed over, never dropped.
   */
  val uniqueMinLevel: Int get() = unique?.minItemLevel ?: 0
  val power: UniquePower?
    get() = unique?.power
      ?: UniquePower.EXTRA_FLASK.takeIf { rarity == Rarity.RELIC && name == Chronicle.CROWN_NAME }
  /**
   * The hero level needed to equip this (Session 4): see [requiredLevelFor]. Session 38: never below what its Unique's lowest drop asks,
   * which holds back copies found at a lower level before that gate existed.
   */
  val requiredLevel: Int
    get() = if (StarterKit.isStarter(this)) 1
    else maxOf(requiredLevelFor(itemLevel, rarity, LootGenerator.baseOf(this)?.tier ?: 1), uniqueMinLevel - 1)
  val sellPrice: Int get() = (4 + itemLevel * 2) * rarity.valueMultiplier
  val buyPrice: Int get() = sellPrice * 4
  /** Session 35: made on a Woodland Wanderer's own base (tagged "Rare Base" wherever it is shown). */
  val isRareBase: Boolean get() = LootGenerator.isWandererBase(baseName)
  /** Session 39: one of the three Rift-exclusive bases ([LootGenerator.RIFT_BASES]). */
  val isRiftBase: Boolean get() = LootGenerator.isRiftBase(baseName)
  /** Session 54: which Crown-Rune this is, if it is one. */
  val rune: CrownRune? get() = CrownRune.of(this)
  /** The Set this item belongs to, if it is a Set piece. */
  val set: ItemSet? get() = if (rarity == Rarity.SET) ItemSet.ofPiece(name) else null
}

/**
 * Level requirement: item level − 3, plus the rarity's bump (Rare/Set +1, Relic +2), but never below
 * what the base's tier demands (Tier 2 → Lv 4, Tier 3 → Lv 9). Everything up to iLvl 2 on a Tier 1
 * base is Lv 1. Capped at [Progression.MAX_LEVEL].
 */
fun requiredLevelFor(itemLevel: Int, rarity: Rarity, baseTier: Int): Int {
  if (itemLevel <= 2 && baseTier <= 1) return 1
  val fromLevel = itemLevel - 3 + rarity.requirementBump
  val fromBase = when (baseTier) {
    1 -> 1
    2 -> TIER2_REQUIREMENT
    else -> TIER3_REQUIREMENT
  }
  return maxOf(fromLevel, fromBase).coerceIn(1, Progression.MAX_LEVEL)
}

const val TIER2_REQUIREMENT = 4
const val TIER3_REQUIREMENT = 9

/** What the hero is wearing: at most one item per [Slot]. Set bonuses are part of [stats]. */
data class Equipment(val items: Map<Slot, Item> = emptyMap()) {
  operator fun get(slot: Slot): Item? = items[slot]
  val stats: Stats get() = Stats.sum(items.values.map { it.stats }) + ItemSet.bonus(this)
  /** Session 38: the powers of the Uniques worn. */
  val powers: Set<UniquePower> get() = powerLevels.keys
  /** Session 56: each power worn, with the item level it works at (the higher of two). */
  val powerLevels: Map<UniquePower, Int>
    get() = buildMap { for (i in items.values) i.power?.let { p -> put(p, maxOf(i.itemLevel, get(p) ?: 0)) } }

  /** How many pieces of [set] are worn. */
  fun piecesOf(set: ItemSet): Int = items.values.count { it.set == set }

  /** Session 56: what wearing [item] takes out of the *other* hand: the off-hand for a two-handed weapon, a two-handed weapon for an off-hand. */
  fun displacedBy(item: Item): Item? = when {
    item.twoHanded -> items[Slot.OFF_HAND]
    item.slot == Slot.OFF_HAND -> items[Slot.MAIN_HAND]?.takeIf { it.twoHanded }
    else -> null
  }

  /** Equips [item]; returns the new equipment and whatever it replaced in its slot. The other hand is emptied too if it must be ([displacedBy]). */
  fun equip(item: Item): Pair<Equipment, Item?> {
    val other = displacedBy(item)
    return Equipment((if (other == null) items else items - other.slot) + (item.slot to item)) to items[item.slot]
  }
  fun unequip(slot: Slot): Pair<Equipment, Item?> = Equipment(items - slot) to items[slot]
}
