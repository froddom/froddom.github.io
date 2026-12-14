package com.example.froddom.domain

/** The seven gear slots on the paper doll. [HEAD] was added in Session 3 (appended: saves store slot names). */
enum class Slot(val displayName: String, val icon: String) {
  MAIN_HAND("Main Hand", "🗡"),
  OFF_HAND("Off Hand", "🛡"),
  CHEST("Chest", "🥋"),
  BOOTS("Boots", "🥾"),
  RING("Ring", "💍"),
  AMULET("Amulet", "📿"),
  HEAD("Head", "🎩"),
}

/**
 * Item rarities, D2/PoE-style: white, blue, yellow, the gold-orange Relic tier, and green Set items.
 * [minAffixes]..[maxAffixes] is what a fresh drop rolls; [affixCap] is the most crafting can reach
 * (a Starlight Exalt fills a Rare up to it). Set items have fixed, named affixes and are never crafted.
 */
enum class Rarity(
  val displayName: String,
  val color: Long,
  val minAffixes: Int,
  val maxAffixes: Int,
  val valueMultiplier: Int,
  val affixCap: Int,
) {
  NORMAL("Normal", 0xFFE8E2D0, 0, 0, 1, 0),
  MAGIC("Magic", 0xFF6FA8FF, 1, 2, 3, 2),
  RARE("Rare", 0xFFFFE04A, 3, 4, 7, 5),
  RELIC("Relic", 0xFFFF8C1A, 5, 5, 15, 5),
  SET("Set", 0xFF4CDB5A, 3, 3, 12, 3),
}

/** A rollable stat modifier; values scale with item level ([min] + [perLevel] × level, rolled). */
enum class AffixType(val min: Int, val perLevel: Float, val toStats: (Int) -> Stats, val prefix: String, val suffix: String) {
  FLAT_DAMAGE(2, 1.0f, { Stats(flatDamage = it) }, "Keen", "of Thorns"),
  ATTACK_SPEED(4, 0.6f, { Stats(attackSpeedPct = it) }, "Swift", "of the Hare"),
  CAST_SPEED(4, 0.6f, { Stats(castSpeedPct = it) }, "Murmuring", "of Whispers"),
  MAX_HP(10, 4.0f, { Stats(maxHp = it) }, "Hale", "of the Badger"),
  MAX_MANA(8, 3.0f, { Stats(maxMana = it) }, "Mystic", "of the Owl"),
  ARMOUR(4, 2.0f, { Stats(armour = it) }, "Barkskin", "of the Tortoise"),
  CRIT_CHANCE(2, 0.4f, { Stats(critChance = it) }, "Sharp", "of the Hawk"),
  MOVE_SPEED(3, 0.5f, { Stats(moveSpeedPct = it) }, "Fleet", "of the Fox"),
  LIFE_ON_HIT(1, 0.35f, { Stats(lifeOnHit = it) }, "Leeching", "of the Tick"),
}

data class Affix(val type: AffixType, val value: Int) {
  val stats: Stats get() = type.toStats(value)
}

/**
 * A piece of gear. [implicit] is the base type's built-in stat; [affixes] are the random rolls.
 * [baseName] names its [ItemBase] (Session 3; empty for older saves, which fall back to matching
 * the implicit, see [LootGenerator.baseOf]).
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
) {
  val stats: Stats get() = implicit + Stats.sum(affixes.map { it.stats })
  val sellPrice: Int get() = (4 + itemLevel * 2) * rarity.valueMultiplier
  val buyPrice: Int get() = sellPrice * 4
  /** The Set this item belongs to, if it is a Set piece. */
  val set: ItemSet? get() = if (rarity == Rarity.SET) ItemSet.ofPiece(name) else null
}

/** What the hero is wearing: at most one item per [Slot]. Set bonuses are part of [stats]. */
data class Equipment(val items: Map<Slot, Item> = emptyMap()) {
  operator fun get(slot: Slot): Item? = items[slot]
  val stats: Stats get() = Stats.sum(items.values.map { it.stats }) + ItemSet.bonus(this)

  /** How many pieces of [set] are worn. */
  fun piecesOf(set: ItemSet): Int = items.values.count { it.set == set }

  /** Equips [item]; returns the new equipment and whatever it replaced. */
  fun equip(item: Item): Pair<Equipment, Item?> = Equipment(items + (item.slot to item)) to items[item.slot]
  fun unequip(slot: Slot): Pair<Equipment, Item?> = Equipment(items - slot) to items[slot]
}
