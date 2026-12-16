package com.example.froddom.domain

import kotlin.math.min
import kotlin.random.Random

/**
 * Session 13 endgame: the Shattered Crown Rifts. Once Garrick reforges the Sun-Seed Crown, the Rift Stone in
 * Oakhaven Watch opens a fresh procedural dungeon at any Rift Tier from 1 up to [RiftState.highestTier]: a
 * biome (which region's creatures and boss), 2–3 rolled [RiftModifier]s, and an optional Empower (+1 modifier
 * for [Rifts.EMPOWER_COST] Forge Shards, with better Relic and orb drops). Slaying creatures fills a progress bar;
 * at 100% an empowered Rift Guardian (one of the four bosses, scaled to the tier) appears beside the hero, and
 * felling it drops iLvl 20–30+ loot, unlocks the next tier and opens a portal home.
 *
 * They replace the flat Blighted Hunt loop: a hunt already running in an old save (`hunt=`) can still be
 * finished and handed in, every hunt completed counts toward the highest Rift Tier unlocked ([Rifts.maxTier]),
 * and no new hunts are offered.
 */
enum class RiftBiome(val displayName: String, val region: HuntRegion, val flavor: String) {
  THORNWILD("Thornwild Rift", HuntRegion.BRIAR_HOLLOW, "Briars grown through broken crown-light"),
  BONECRYPT("Bonecrypt Rift", HuntRegion.SUNKEN_ABBEY, "Drowned ossuaries stitched from shard-glass"),
  COGFORGE("Cogforge Rift", HuntRegion.COPPERMILL, "Molten gearworks that never cooled"),
  BLIGHTROAD("Blightroad Rift", HuntRegion.HIGHROAD, "A King's road that loops back on itself"),
}

/** One Rift map modifier. Rolled 2–3 per Rift; an Empower adds one more. Names are not persisted. */
enum class RiftModifier(val label: String, val short: String) {
  PACK_SIZE("+35% Pack Size", "+35% Packs"),
  MONSTER_SPEED("+25% Monster Speed", "+25% Speed"),
  CHAMPION_MODS("Extra Champion Modifiers", "+1 Champ Mod"),
  LOOT_RARITY("+50% Loot & Relic Rarity", "+50% Loot"),
  MONSTER_LIFE("+40% Monster Life", "+40% Life"),
  MONSTER_DAMAGE("+30% Monster Damage", "+30% Damage"),
  ;

  companion object {
    const val PACK_SIZE_PCT = 35
    const val SPEED_MULT = 1.25f
    const val LIFE_MULT = 1.4f
    const val DAMAGE_MULT = 1.3f
    /** Extra magic find from [LOOT_RARITY] (+50% of the base Relic odds is +20 MF; we give a flat +50). */
    const val LOOT_MAGIC_FIND = 50
  }
}

/** A Rift ready to open (or open): its tier, biome, modifiers and the seed its layout grows from. */
data class RiftPlan(
  val tier: Int,
  val biome: RiftBiome,
  val modifiers: List<RiftModifier>,
  val seed: Long,
  val empowered: Boolean = false,
) {
  fun has(m: RiftModifier): Boolean = m in modifiers
  /** Creature level: Tier 1 opens at Lv 20, +1 per tier. */
  val monsterLevel: Int get() = Rifts.monsterLevel(tier)
  /** The Rift Guardian's (and Rift loot's) item level. */
  val itemLevel: Int get() = Rifts.itemLevel(tier)
}

/** The stored Rift progress: the highest tier opened to the hero and how many Rifts they have closed. */
data class RiftState(val highestTier: Int = 1, val completed: Int = 0) {
  fun encode(): String = "$highestTier,$completed"

  companion object {
    fun decode(s: String?): RiftState {
      val p = s?.split(",") ?: return RiftState()
      return RiftState(
        highestTier = (p.getOrNull(0)?.toIntOrNull() ?: 1).coerceIn(1, Rifts.MAX_TIER),
        completed = (p.getOrNull(1)?.toIntOrNull() ?: 0).coerceAtLeast(0),
      )
    }
  }
}

object Rifts {
  const val MAX_TIER = 50
  const val EMPOWER_COST = 10
  const val MIN_MODS = 2
  const val MAX_MODS = 3
  /** Rift creatures and drops never pass these. */
  const val MAX_MONSTER_LEVEL = 60
  const val MAX_ITEM_LEVEL = 40

  fun unlocked(h: HeroState): Boolean = h.story.crownReforged

  /** Highest tier the hero may open: their own record, or one past every Blighted Hunt they finished. */
  fun maxTier(h: HeroState): Int = maxOf(h.rift.highestTier, (h.story.huntsCompleted + 1).coerceAtMost(MAX_TIER)).coerceIn(1, MAX_TIER)

  fun monsterLevel(tier: Int): Int = (19 + tier).coerceAtMost(MAX_MONSTER_LEVEL)
  fun itemLevel(tier: Int): Int = (19 + tier).coerceIn(20, MAX_ITEM_LEVEL)

  /** A fresh Rift at [tier]: random biome and 2–3 distinct modifiers. */
  fun roll(tier: Int, random: Random): RiftPlan {
    val count = random.nextInt(MIN_MODS, MAX_MODS + 1)
    val mods = RiftModifier.entries.shuffled(random).take(count)
    return RiftPlan(tier.coerceIn(1, MAX_TIER), RiftBiome.entries[random.nextInt(RiftBiome.entries.size)], mods, random.nextLong())
  }

  /** [plan] with one more modifier it doesn't have, marked empowered (no change if already empowered). */
  fun empower(plan: RiftPlan, random: Random): RiftPlan {
    if (plan.empowered) return plan
    val extra = RiftModifier.entries.filter { it !in plan.modifiers }.shuffled(random).firstOrNull()
    return plan.copy(modifiers = plan.modifiers + listOfNotNull(extra), empowered = true)
  }

  /** Why the hero can't open a Rift at [tier] right now (null if they can). */
  fun blocker(h: HeroState, tier: Int, empower: Boolean): String? = when {
    !unlocked(h) -> "The Rift Stone is cold. Garrick must reforge the Sun-Seed Crown first."
    tier < 1 || tier > maxTier(h) -> "Rift Tier $tier is still sealed: close Tier ${maxTier(h)} first."
    empower && h.forgeShards < EMPOWER_COST -> "Empowering a Rift costs $EMPOWER_COST Forge Shards."
    else -> null
  }

  /** A closed Rift at [tier]: the next tier opens and the tally climbs. */
  fun complete(h: HeroState, tier: Int): HeroState =
    h.copy(rift = RiftState(highestTier = min(MAX_TIER, maxOf(h.rift.highestTier, tier + 1)), completed = h.rift.completed + 1))
}
