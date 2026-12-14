package com.example.froddom.domain

import kotlin.math.roundToInt

/** What Master Forge-Badger Garrick can do to a piece of gear. */
enum class ForgeAction(val displayName: String, val icon: String, val description: String) {
  TEMPER("Temper", "🔨", "+1 item level: the base stats and every affix grow to match."),
  IMBUE("Imbue", "✨", "Magic → Rare: binds one extra affix into the item."),
  REFORGE("Reforge", "♻", "Rare or Relic: rerolls every affix (same number of affixes)."),
}

data class ForgeCost(val gold: Int, val shards: Int)

sealed interface ForgeResult {
  data class Success(val hero: HeroState, val item: Item) : ForgeResult
  data class Failure(val reason: String) : ForgeResult
}

/**
 * The Oakhaven anvil's rules: salvaging gear into Forge Shards, and spending gold + shards to
 * Temper, Imbue or Reforge an item (bagged or worn). Pure; randomness comes from the
 * [LootGenerator] passed in, so results are deterministic for a seeded generator.
 */
object Blacksmith {
  /** Tempering stops here (the highest item level the forge can reach). */
  const val MAX_TEMPER_LEVEL = 25

  /** Forge Shards from salvaging: a rarity base plus 1 per 3 item levels. */
  fun salvageValue(item: Item): Int = SALVAGE_BASE.getValue(item.rarity) + item.itemLevel / 3

  fun cost(action: ForgeAction, item: Item): ForgeCost {
    val lvl = item.itemLevel
    val relic = item.rarity == Rarity.RELIC
    return when (action) {
      ForgeAction.TEMPER -> ForgeCost(gold = 20 + 10 * lvl, shards = 2 + lvl / 3 + item.rarity.ordinal)
      ForgeAction.IMBUE -> ForgeCost(gold = 60 + 15 * lvl, shards = 8 + lvl / 2)
      ForgeAction.REFORGE -> ForgeCost(gold = (40 + 10 * lvl) * (if (relic) 2 else 1), shards = (5 + lvl / 3) * (if (relic) 2 else 1))
    }
  }

  /** Why [action] can't be done to [item] regardless of money, or null if it can. */
  fun restriction(action: ForgeAction, item: Item): String? = when (action) {
    ForgeAction.TEMPER -> if (item.itemLevel >= MAX_TEMPER_LEVEL) "Already tempered to the forge's limit (iLvl $MAX_TEMPER_LEVEL)." else null
    ForgeAction.IMBUE -> when {
      item.rarity != Rarity.MAGIC -> "Only Magic (blue) items can be imbued."
      item.affixes.size >= AffixType.entries.size -> "No room for another affix."
      else -> null
    }
    ForgeAction.REFORGE -> if (item.rarity != Rarity.RARE && item.rarity != Rarity.RELIC) "Only Rare or Relic items can be reforged." else null
  }

  /** Full check: restriction, then gold, then shards. Null when the hero can go ahead. */
  fun blocker(action: ForgeAction, item: Item, hero: HeroState): String? {
    restriction(action, item)?.let { return it }
    val c = cost(action, item)
    return when {
      hero.gold < c.gold -> "Not enough gold (need ${c.gold})."
      hero.forgeShards < c.shards -> "Not enough Forge Shards (need ${c.shards})."
      else -> null
    }
  }

  /**
   * +1 item level. The implicit is rebuilt from the item's base at the new level, and each affix
   * grows by the ratio of its roll midpoints (never shrinking). Deterministic.
   */
  fun temper(item: Item): Item {
    val next = item.itemLevel + 1
    val implicit = LootGenerator.baseOf(item)?.implicit?.invoke(next) ?: item.implicit
    val affixes = item.affixes.map { a ->
      val ratio = LootGenerator.affixMid(a.type, next) / LootGenerator.affixMid(a.type, item.itemLevel)
      a.copy(value = maxOf(a.value + 1, (a.value * ratio).roundToInt()))
    }
    return item.copy(itemLevel = next, implicit = implicit, affixes = affixes)
  }

  /** Magic → Rare with one new affix of a type the item doesn't have yet, and a Rare name. */
  fun imbue(item: Item, loot: LootGenerator): Item {
    val type = loot.pickAffixType(item.affixes.map { it.type }) ?: return item
    val extra = loot.rollAffix(type, item.itemLevel, Rarity.RARE)
    return item.copy(rarity = Rarity.RARE, affixes = item.affixes + extra, name = loot.rareName())
  }

  /** Rerolls every affix: same count, fresh distinct types and values for the item's level and rarity. */
  fun reforge(item: Item, loot: LootGenerator): Item {
    val types = mutableListOf<AffixType>()
    repeat(item.affixes.size) { loot.pickAffixType(types)?.let(types::add) }
    return item.copy(affixes = types.map { loot.rollAffix(it, item.itemLevel, item.rarity) })
  }

  /** Applies [action] to the hero's item [itemId] (bag or worn), charging gold and shards. */
  fun forge(hero: HeroState, itemId: Long, action: ForgeAction, loot: LootGenerator): ForgeResult {
    val item = hero.findItem(itemId) ?: return ForgeResult.Failure("That item is gone.")
    blocker(action, item, hero)?.let { return ForgeResult.Failure(it) }
    val c = cost(action, item)
    val made = when (action) {
      ForgeAction.TEMPER -> temper(item)
      ForgeAction.IMBUE -> imbue(item, loot)
      ForgeAction.REFORGE -> reforge(item, loot)
    }
    val next = hero.replaceItem(made).copy(gold = hero.gold - c.gold, forgeShards = hero.forgeShards - c.shards)
    return ForgeResult.Success(next, made)
  }

  /** Breaks a bagged item down into Forge Shards. Returns the new state and shards gained. */
  fun salvage(hero: HeroState, itemId: Long): Pair<HeroState, Int>? {
    val item = hero.bag.firstOrNull { it.id == itemId } ?: return null
    val shards = salvageValue(item)
    return hero.copy(bag = hero.bag.filterNot { it.id == itemId }, forgeShards = hero.forgeShards + shards) to shards
  }

  private val SALVAGE_BASE = mapOf(Rarity.NORMAL to 1, Rarity.MAGIC to 3, Rarity.RARE to 6, Rarity.RELIC to 12, Rarity.SET to 10)
}
