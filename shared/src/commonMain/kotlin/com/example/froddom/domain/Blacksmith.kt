package com.example.froddom.domain

import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * What Master Forge-Badger Garrick's anvil can do to a piece of gear. Session 4 retired Imbue and
 * Reforge (gold-for-rerolls shortcuts): affixes are now crafted only with Woodland Crafting Orbs at
 * the Orb Bench, and the anvil's one service is a capped Temper.
 */
enum class ForgeAction(val displayName: String, val icon: String, val description: String) {
  TEMPER(
    "Temper", "🔨",
    "+1 temper rank: +${Blacksmith.TEMPER_PCT_PER_RANK}% to every stat on the item " +
      "(max +${Blacksmith.BASE_TEMPER_CAP}, +${Blacksmith.MAX_TEMPER} from iLvl ${Blacksmith.HIGH_TEMPER_LEVEL}).",
  ),
}

data class ForgeCost(val gold: Int, val shards: Int)

sealed interface ForgeResult {
  /** [spent] is the Forging Potential the craft cost (Session 8); [critical] marks a free Critical Craft. */
  data class Success(val hero: HeroState, val item: Item, val spent: Int = 0, val critical: Boolean = false) : ForgeResult
  data class Failure(val reason: String) : ForgeResult
}

/**
 * The Oakhaven anvil's rules: salvaging gear into Forge Shards, and spending gold + shards to Temper
 * an item (bagged or worn). Tempering never changes an item's level, affixes or requirement: it adds
 * a rank (up to [MAX_TEMPER]), each worth [TEMPER_PCT_PER_RANK]% on every stat. Any rarity can be
 * tempered, Relic and Set pieces included. Pure.
 */
object Blacksmith {
  /** The most temper ranks any item can hold (Session 13: 5, on iLvl [HIGH_TEMPER_LEVEL]+ gear; see [maxTemper]). */
  const val MAX_TEMPER = 5
  /** The cap below iLvl [HIGH_TEMPER_LEVEL] (the Session 4 cap). */
  const val BASE_TEMPER_CAP = 3
  const val HIGH_TEMPER_LEVEL = 15

  /** How many temper ranks [item] can take: +5 from iLvl 15, else +3. */
  fun maxTemper(item: Item): Int = if (item.itemLevel >= HIGH_TEMPER_LEVEL) MAX_TEMPER else BASE_TEMPER_CAP
  /** Stat growth per temper rank, in percent (+18% at the cap). */
  const val TEMPER_PCT_PER_RANK = 6

  /**
   * Forge Shards from salvaging: a rarity base plus 1 per 3 item levels, plus 2 per temper rank, then
   * Session 8's scarcity cut (×[SALVAGE_SCALE], −40%), never below 1.
   */
  fun salvageValue(item: Item): Int =
    ((SALVAGE_BASE.getValue(item.rarity) + item.itemLevel / 3 + 2 * item.temper) * SALVAGE_SCALE).roundToInt().coerceAtLeast(1)

  /** Session 8: salvage yields are 60% of what they were. */
  const val SALVAGE_SCALE = 0.6f

  /** Each rank costs more than the last: the base price × (rank being bought). */
  fun cost(action: ForgeAction, item: Item): ForgeCost {
    val lvl = item.itemLevel
    val rank = item.temper + 1
    return when (action) {
      ForgeAction.TEMPER -> ForgeCost(gold = (25 + 10 * lvl) * rank, shards = (3 + lvl / 3 + item.rarity.ordinal) * rank)
    }
  }

  /** Why [action] can't be done to [item] regardless of money, or null if it can. */
  fun restriction(action: ForgeAction, item: Item): String? = when (action) {
    ForgeAction.TEMPER -> when {
      item.slot == Slot.CROWN_RUNE -> "A jewel can't be tempered. Work it with orbs instead."
      item.slot == Slot.RIFT_CREST -> "A Crest can't be tempered. Work it with orbs instead."
      item.slot == Slot.STAR_LENS -> "A lens can't be tempered. Work it with orbs instead."
      item.temper >= maxTemper(item) -> "Fully tempered (+${maxTemper(item)}/${maxTemper(item)}): the metal can take no more." +
        (if (maxTemper(item) < MAX_TEMPER) " (iLvl $HIGH_TEMPER_LEVEL+ gear takes +$MAX_TEMPER.)" else "")
      ForgingPotential.locked(item) -> ForgingPotential.LOCKED
      else -> null
    }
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

  /** One more temper rank (no checks; see [restriction]). Item level, affixes and requirement are unchanged. */
  fun temper(item: Item): Item = item.copy(temper = (item.temper + 1).coerceAtMost(maxTemper(item)))

  /**
   * Applies [action] to the hero's item [itemId] (bag or worn), charging gold and shards and spending
   * 3–6 of its Forging Potential (Session 13's heavy craft weight; nothing on a 10% Critical Craft).
   */
  fun forge(hero: HeroState, itemId: Long, action: ForgeAction, random: Random = Random.Default): ForgeResult {
    val item = hero.findItem(itemId) ?: return ForgeResult.Failure("That item is gone.")
    blocker(action, item, hero)?.let { return ForgeResult.Failure(it) }
    val c = cost(action, item)
    val spend = ForgingPotential.roll(random, ForgingPotential.Weight.HEAVY)
    val made = ForgingPotential.pay(
      when (action) {
        ForgeAction.TEMPER -> temper(item)
      },
      spend,
    )
    val next = hero.replaceItem(made).copy(gold = hero.gold - c.gold, forgeShards = hero.forgeShards - c.shards)
    return ForgeResult.Success(next, made, spend.cost, spend.critical)
  }

  /** Breaks a bagged item down into Forge Shards. Returns the new state and shards gained. */
  fun salvage(hero: HeroState, itemId: Long): Pair<HeroState, Int>? {
    val item = hero.bag.firstOrNull { it.id == itemId } ?: return null
    val shards = salvageValue(item)
    return hero.copy(bag = hero.bag.filterNot { it.id == itemId }, forgeShards = hero.forgeShards + shards) to shards
  }

  private val SALVAGE_BASE = mapOf(Rarity.NORMAL to 1, Rarity.MAGIC to 3, Rarity.RARE to 6, Rarity.RELIC to 12, Rarity.SET to 10)
}
