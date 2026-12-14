package com.example.froddom.domain

import kotlin.math.roundToInt
import kotlin.random.Random

/** A gear base: the plain item a roll starts from. */
data class ItemBase(val name: String, val slot: Slot, val implicit: (Int) -> Stats)

/**
 * Rolls random gear, Diablo-style: pick a base for a slot, pick a rarity, then roll that rarity's
 * number of distinct affixes, each scaled by item level. Deterministic for a given [Random].
 */
class LootGenerator(private val random: Random, nextId: Long = 1L) {
  /** The id the next rolled item gets; persisted as [HeroState.nextItemId]. */
  var nextId: Long = nextId
    private set

  /** Hands out a fresh id (e.g. for an item withdrawn from the shared stash). */
  fun reserveId(): Long = nextId++

  /** A uniformly random int in [from, until), from the injected [Random]. */
  fun nextInt(from: Int, until: Int): Int = random.nextInt(from, until)

  fun roll(itemLevel: Int, minRarity: Rarity = Rarity.NORMAL, slot: Slot? = null, magicFind: Int = 0): Item {
    val rarity = maxOf(rollRarity(magicFind), minRarity)
    val base = (if (slot != null) BASES.filter { it.slot == slot } else BASES).random(random)
    return build(base, rarity, itemLevel.coerceAtLeast(1))
  }

  /** Rarity odds before magic find: 60% Normal, 28% Magic, 10% Rare, 2% Relic. */
  fun rollRarity(magicFind: Int = 0): Rarity {
    val r = random.nextInt(100) - magicFind
    return when {
      r < 2 -> Rarity.RELIC
      r < 12 -> Rarity.RARE
      r < 40 -> Rarity.MAGIC
      else -> Rarity.NORMAL
    }
  }

  private fun build(base: ItemBase, rarity: Rarity, level: Int): Item {
    val count = random.nextInt(rarity.minAffixes, rarity.maxAffixes + 1)
    val pool = AffixType.entries.shuffled(random)
    val affixes = pool.take(count).map { type -> Affix(type, rollValue(type, level, rarity)) }
    return Item(
      id = nextId++,
      name = nameFor(base, rarity, affixes),
      slot = base.slot,
      rarity = rarity,
      itemLevel = level,
      implicit = base.implicit(level),
      affixes = affixes,
    )
  }

  /** One affix of [type], rolled for [level] and [rarity]. */
  fun rollAffix(type: AffixType, level: Int, rarity: Rarity): Affix = Affix(type, rollValue(type, level, rarity))

  /** Picks a random affix type not already in [exclude]; null if every type is taken. */
  fun pickAffixType(exclude: Collection<AffixType>): AffixType? =
    AffixType.entries.filter { it !in exclude }.takeIf { it.isNotEmpty() }?.random(random)

  fun rareName(): String = "${RARE_FIRST.random(random)} ${RARE_SECOND.random(random)}"

  /** Base + per-level growth, ±25% spread, and Relics roll 50% higher. */
  internal fun rollValue(type: AffixType, level: Int, rarity: Rarity): Int {
    val mid = type.min + type.perLevel * level
    val rolled = mid * (0.75f + random.nextFloat() * 0.5f) * (if (rarity == Rarity.RELIC) 1.5f else 1f)
    return rolled.roundToInt().coerceAtLeast(1)
  }

  private fun nameFor(base: ItemBase, rarity: Rarity, affixes: List<Affix>): String = when (rarity) {
    Rarity.NORMAL -> base.name
    Rarity.MAGIC -> buildString {
      val first = affixes.getOrNull(0)
      val second = affixes.getOrNull(1)
      if (first != null) append(first.type.prefix).append(' ')
      append(base.name)
      if (second != null) append(' ').append(second.type.suffix)
    }
    Rarity.RARE -> rareName()
    Rarity.RELIC -> RELIC_NAMES.random(random)
  }

  companion object {
    val BASES = listOf(
      ItemBase("Oak Cudgel", Slot.MAIN_HAND) { Stats(flatDamage = 3 + it) },
      ItemBase("Thorn Sword", Slot.MAIN_HAND) { Stats(flatDamage = 2 + it, attackSpeedPct = 5) },
      ItemBase("Willow Wand", Slot.MAIN_HAND) { Stats(flatDamage = 2 + it, castSpeedPct = 5) },
      ItemBase("Acorn Buckler", Slot.OFF_HAND) { Stats(armour = 6 + 2 * it) },
      ItemBase("Toadstool Tome", Slot.OFF_HAND) { Stats(maxMana = 10 + 3 * it) },
      ItemBase("Quilted Gambeson", Slot.CHEST) { Stats(armour = 8 + 2 * it, maxHp = 5 + it) },
      ItemBase("Rabbit-Hide Robe", Slot.CHEST) { Stats(maxMana = 12 + 2 * it, armour = 3 + it) },
      ItemBase("Hobnail Boots", Slot.BOOTS) { Stats(armour = 3 + it, moveSpeedPct = 4) },
      ItemBase("Mossy Sandals", Slot.BOOTS) { Stats(moveSpeedPct = 8) },
      ItemBase("Copper Band", Slot.RING) { Stats(maxHp = 5 + it) },
      ItemBase("Hazelnut Ring", Slot.RING) { Stats(maxMana = 5 + it) },
      ItemBase("Bone Charm", Slot.AMULET) { Stats(critChance = 2) },
      ItemBase("Acorn Locket", Slot.AMULET) { Stats(spellPowerPct = 5) },
    )
    /**
     * The base an item was rolled from, recovered from its slot and implicit stats (items don't
     * store their base). Null for items whose implicit matches no base, e.g. hand-made test items.
     */
    fun baseOf(item: Item): ItemBase? =
      BASES.firstOrNull { it.slot == item.slot && it.implicit(item.itemLevel) == item.implicit }

    /** The middle of an affix's roll range at [level], before spread and the Relic bonus. */
    fun affixMid(type: AffixType, level: Int): Float = type.min + type.perLevel * level

    private val RARE_FIRST = listOf("Briar", "Gloom", "Mossy", "Hollow", "Blight", "Dusk", "Bramble", "Ember", "Rook", "Thistle")
    private val RARE_SECOND = listOf("Bite", "Ward", "Fang", "Whisper", "Grip", "Hymn", "Mantle", "Spur", "Coil", "Song")
    private val RELIC_NAMES = listOf(
      "Marmalade's Last Stand", "Aldous's Oath", "The Old Burrow King", "Crown of the Hollow Oak",
      "Moonwhisker", "The Thousand Thorns", "Sunpaw Reliquary", "Grimfang's Bane",
    )
  }
}
