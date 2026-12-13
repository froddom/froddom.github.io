package com.example.froddom.domain

/** The six gear slots on the paper doll. */
enum class Slot(val displayName: String, val icon: String) {
  MAIN_HAND("Main Hand", "🗡"),
  OFF_HAND("Off Hand", "🛡"),
  CHEST("Chest", "🥋"),
  BOOTS("Boots", "🥾"),
  RING("Ring", "💍"),
  AMULET("Amulet", "📿"),
}

/** Item rarities, D2-style: white, blue, yellow, then the gold-orange Relic tier. */
enum class Rarity(val displayName: String, val color: Long, val minAffixes: Int, val maxAffixes: Int, val valueMultiplier: Int) {
  NORMAL("Normal", 0xFFE8E2D0, 0, 0, 1),
  MAGIC("Magic", 0xFF6FA8FF, 1, 2, 3),
  RARE("Rare", 0xFFFFE04A, 3, 4, 7),
  RELIC("Relic", 0xFFFF8C1A, 5, 5, 15),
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

/** A piece of gear. [implicit] is the base type's built-in stat; [affixes] are the random rolls. */
data class Item(
  val id: Long,
  val name: String,
  val slot: Slot,
  val rarity: Rarity,
  val itemLevel: Int,
  val implicit: Stats,
  val affixes: List<Affix>,
) {
  val stats: Stats get() = implicit + Stats.sum(affixes.map { it.stats })
  val sellPrice: Int get() = (4 + itemLevel * 2) * rarity.valueMultiplier
  val buyPrice: Int get() = sellPrice * 4
}

/** What the hero is wearing: at most one item per [Slot]. */
data class Equipment(val items: Map<Slot, Item> = emptyMap()) {
  operator fun get(slot: Slot): Item? = items[slot]
  val stats: Stats get() = Stats.sum(items.values.map { it.stats })

  /** Equips [item]; returns the new equipment and whatever it replaced. */
  fun equip(item: Item): Pair<Equipment, Item?> = Equipment(items + (item.slot to item)) to items[item.slot]
  fun unequip(slot: Slot): Pair<Equipment, Item?> = Equipment(items - slot) to items[slot]
}
