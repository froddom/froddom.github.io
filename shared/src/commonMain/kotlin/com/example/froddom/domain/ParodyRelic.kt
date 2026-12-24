package com.example.froddom.domain

import kotlin.math.roundToInt

/**
 * Session 13: four woodland send-ups of famous ARPG uniques, dropping from the Relic pool. Each has a fixed
 * set of affix lines (rolled within the Relic range at the item's level, then boosted ×[BOOST]) and a line of
 * flavour text. They are Relics, so only a Moonstone of Refinement or Garrick's Temper can touch them.
 * Identified by [displayName] (persisted as the item's name, like Set pieces).
 */
enum class ParodyRelic(
  override val displayName: String,
  val slot: Slot,
  /** The real [LootGenerator.BASES] entry it is made on (sets its implicit and level requirement). */
  val baseName: String,
  val affixes: List<AffixType>,
  /** Session 38: the lowest item level it drops at (Session 56: and the highest), and its rule-breaking power. */
  override val minItemLevel: Int,
  override val maxItemLevel: Int,
  override val power: UniquePower,
  override val flavor: String,
) : UniqueItem {
  STONE_OF_GORDON(
    "The Stone of Gordon", Slot.RING, "Gold Signet",
    listOf(AffixType.SKILL_DAMAGE, AffixType.CRIT_CHANCE, AffixType.TREASURE_FIND, AffixType.MAX_MANA),
    20, LootGenerator.STARFALL_ITEM_LEVEL, UniquePower.ATTACKS_PIERCE,
    "\"Not to be confused with a far more famous ring. Gordon was a toad, and he was very proud of this pebble.\"",
  ),
  HARLEQUINS_NIGHTCAP(
    "Harlequin's Nightcap", Slot.HEAD, "Wool Hood",
    listOf(AffixType.DAMAGE_REDUCTION, AffixType.MAX_HP, AffixType.COOLDOWN_REDUCTION, AffixType.MAX_MANA),
    14, 21, UniquePower.EXTRA_FLASK,
    "\"Shakes off the blows, the bad dreams and the cooldowns. The bobble jingles only for heroes.\"",
  ),
  WIND_UP_BURRITO(
    "Wind-Up Burrito", Slot.OFF_HAND, "Toadstool Tome",
    listOf(AffixType.ATTACK_SPEED, AffixType.CAST_SPEED, AffixType.FLAT_DAMAGE),
    12, 19, UniquePower.TWIN_VOLLEY,
    "\"Wind it twice, aim it at the problem. Do not eat the burrito.\"",
  ),
  STRING_OF_WHISKERS(
    "String of Whiskers", Slot.AMULET, "Bone Charm",
    listOf(AffixType.LIFE_ON_HIT, AffixType.DAMAGE_REDUCTION, AffixType.ARMOUR),
    10, 19, UniquePower.FLASK_RECHARGE,
    "\"Every whisker a trophy, every trophy a tickle. The original owners would like them back.\"",
  ),
  ;

  override val slots: Set<Slot> get() = setOf(slot)
  override val lines: List<AffixType> get() = affixes
  /** Session 56: less common than a legend: at iLvl 12-19 about one Unique in six is a parody. */
  override val weight: Int get() = 4

  companion object {
    /** Parody lines (and Session 56's [ChaseUnique]s') roll this much above a normal Relic's. */
    const val BOOST = 1.25f

    fun of(item: Item): ParodyRelic? =
      if (item.rarity != Rarity.RELIC) null else entries.firstOrNull { it.displayName == item.name }

    /** The value a fixed line rolls at: the Relic roll, boosted. */
    fun boosted(value: Int): Int = (value * BOOST).roundToInt().coerceAtLeast(1)
  }
}
