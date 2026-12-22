package com.example.froddom.domain

import kotlin.math.min
import kotlin.random.Random

/**
 * Session 13 endgame: the Shattered Crown Rifts. Once Garrick reforges the Sun-Seed Crown, the Rift Stone in
 * Oakhaven Watch opens a fresh procedural dungeon at any Rift Tier from 1 up to [RiftState.highestTier]: a
 * biome (which region's creatures and boss), 2–3 rolled [RiftModifier]s, and an optional Empower (+1 modifier
 * for [Rifts.EMPOWER_COST] Forge Shards, with better Relic and orb drops). Slaying creatures fills a progress bar;
 * at 100% an empowered Rift Guardian (one of the four bosses, scaled to the tier) appears beside the hero, and
 * felling it drops loot up to the tier's item level, unlocks the next tier and opens a portal home.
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
  /** Session 49: the hero's item-level ceiling when it was planned ([HeroState.itemCeiling]). */
  val itemCeiling: Int = LootGenerator.MAX_ITEM_LEVEL,
) {
  fun has(m: RiftModifier): Boolean = m in modifiers
  /** Creature level: Tier 1 opens at Lv 20, +1 per tier. */
  val monsterLevel: Int get() = Rifts.monsterLevel(tier)
  /** The highest item level this Rift's loot can have (Session 50: a true ceiling; every drop rolls under it, [DropTier]). */
  val itemLevel: Int get() = Rifts.itemLevel(tier, itemCeiling)
}

/**
 * The stored Rift progress: the highest tier opened to the hero, how many Rifts they have closed, and (Session 15)
 * the tier they last picked at the Rift Stone ([lastTier], 0 = never) plus the Rift Ledger: the tiers closed
 * normally ([standardClears]) and while Empowered ([empoweredClears]). A tier with both boxes ticked adds
 * [Rifts.MASTERY_BONUS_PER_TIER]% Rift loot & shard quantity.
 */
data class RiftState(
  val highestTier: Int = 1,
  val completed: Int = 0,
  val lastTier: Int = 0,
  val standardClears: Set<Int> = emptySet(),
  val empoweredClears: Set<Int> = emptySet(),
) {
  /** Tiers with both Ledger boxes ticked. */
  val ledgerComplete: Set<Int> get() = standardClears intersect empoweredClears

  /** `highest,completed,last,standard,empowered`; the tier sets are dot-separated runs such as `1-7.9`. */
  fun encode(): String = "$highestTier,$completed,$lastTier,${encodeTiers(standardClears)},${encodeTiers(empoweredClears)}"

  companion object {
    fun decode(s: String?): RiftState {
      val p = s?.split(",") ?: return RiftState()
      val highest = (p.getOrNull(0)?.toIntOrNull() ?: 1).coerceIn(1, Rifts.MAX_TIER)
      // A Session 13/14 save (two fields) closed every tier below its record at least once: tick their Standard box.
      val legacy = p.size < 4
      return RiftState(
        highestTier = highest,
        completed = (p.getOrNull(1)?.toIntOrNull() ?: 0).coerceAtLeast(0),
        lastTier = (p.getOrNull(2)?.toIntOrNull() ?: 0).coerceIn(0, Rifts.MAX_TIER),
        // Session 20: an Empowered clear also counts as a Standard one, so older saves' Empowered-only tiers backfill.
        standardClears = (if (legacy) (1 until highest).toSet() else decodeTiers(p.getOrNull(3))) + decodeTiers(p.getOrNull(4)),
        empoweredClears = decodeTiers(p.getOrNull(4)),
      )
    }

    /** Sorted runs: {1,2,3,5,7,8} -> "1-3.5.7-8" (an empty set is ""). */
    fun encodeTiers(tiers: Set<Int>): String {
      val sorted = tiers.filter { it in 1..Rifts.MAX_TIER }.sorted()
      val out = StringBuilder()
      var i = 0
      while (i < sorted.size) {
        var j = i
        while (j + 1 < sorted.size && sorted[j + 1] == sorted[j] + 1) j++
        if (out.isNotEmpty()) out.append('.')
        out.append(if (j > i) "${sorted[i]}-${sorted[j]}" else "${sorted[i]}")
        i = j + 1
      }
      return out.toString()
    }

    /** The inverse of [encodeTiers]; malformed runs are skipped, never thrown on. */
    fun decodeTiers(s: String?): Set<Int> {
      if (s.isNullOrBlank()) return emptySet()
      val out = mutableSetOf<Int>()
      for (run in s.split('.')) {
        val ends = run.split('-')
        val a = ends.getOrNull(0)?.toIntOrNull() ?: continue
        val b = if (ends.size > 1) ends[1].toIntOrNull() ?: continue else a
        if (a < 1 || b < a || b > Rifts.MAX_TIER) continue
        for (t in a..b) out += t
      }
      return out.sorted().toSet() // ascending, like the sortedSetOf it was (java.util.TreeSet is JVM-only)
    }
  }
}

object Rifts {
  /**
   * Session 15: effectively uncapped. Every closed tier opens the next (Tier 9, 10, 11 ... 20+); creatures keep
   * levelling up to [MAX_MONSTER_LEVEL] and the Guardian keeps growing with every tier.
   */
  const val MAX_TIER = 999
  const val EMPOWER_COST = 10
  /** Session 15 Rift Ledger: +2% Rift loot & shard quantity per tier with both boxes ticked, up to +100%. */
  const val MASTERY_BONUS_PER_TIER = 2
  const val MASTERY_BONUS_CAP = 100
  const val MIN_MODS = 2
  const val MAX_MODS = 3
  /** Rift creatures and drops never pass these. Session 39: drops stop at the game's endgame ceiling ([LootGenerator.MAX_ITEM_LEVEL], 29 since Session 53). */
  const val MAX_MONSTER_LEVEL = 99
  const val MAX_ITEM_LEVEL = LootGenerator.MAX_ITEM_LEVEL
  /**
   * Session 49: Tiers 1–[GATE_TIER] open one after another; the next ones wait for Matriarch Vespera's fall, which charts the way to
   * [VESPERA_TIER] at once. A hero whose record was already past the gate before Session 49 keeps climbing as before.
   */
  const val GATE_TIER = 4
  const val VESPERA_TIER = 8
  fun pastGate(h: HeroState): Boolean = h.act2.vesperaSlain || maxTier(h) > GATE_TIER

  /** Vespera has fallen: the Way-Chart reaches Tier [VESPERA_TIER]. */
  fun openVesperaTiers(h: HeroState): HeroState = h.copy(rift = h.rift.copy(highestTier = maxOf(h.rift.highestTier, VESPERA_TIER)))

  fun unlocked(h: HeroState): Boolean = h.story.crownReforged

  /** Highest tier the hero may open: their own record, or one past every Blighted Hunt they finished. */
  fun maxTier(h: HeroState): Int = maxOf(h.rift.highestTier, (h.story.huntsCompleted + 1).coerceAtMost(MAX_TIER)).coerceIn(1, MAX_TIER)

  /** The tier the Rift Stone offers first: the one this hero picked last, else their highest. */
  fun defaultTier(h: HeroState): Int {
    val max = maxTier(h)
    return if (h.rift.lastTier in 1..max) h.rift.lastTier else max
  }

  /** [h] remembering [tier] as its last-selected Rift Tier (clamped to the opened tiers). */
  fun select(h: HeroState, tier: Int): HeroState {
    val t = tier.coerceIn(1, maxTier(h))
    return if (h.rift.lastTier == t) h else h.copy(rift = h.rift.copy(lastTier = t))
  }

  /** The Rift Mastery Bonus, in percent: [MASTERY_BONUS_PER_TIER] per tier with both boxes ticked. */
  fun masteryBonusPct(h: HeroState): Int = (h.rift.ledgerComplete.size * MASTERY_BONUS_PER_TIER).coerceAtMost(MASTERY_BONUS_CAP)

  /** The Rift Mastery Bonus as a quantity multiplier for Rift loot and shards (1.0 with no tier complete). */
  fun masteryQuantity(h: HeroState): Float = 1f + masteryBonusPct(h) / 100f

  fun monsterLevel(tier: Int): Int = (19 + tier).coerceAtMost(MAX_MONSTER_LEVEL)
  /**
   * The ceiling of a tier's loot. Session 50: iLvl [EARLY_ITEM_LEVEL] for Tiers 1–[GATE_TIER] (iLvl 23–30 wait in Act 2 and past the gate), then
   * 27, 28, 29 and 30 for Tiers 5–8, held to the hero's own ceiling (29 until Vespera falls, for a record from before the gate).
   */
  fun itemLevel(tier: Int, ceiling: Int = MAX_ITEM_LEVEL): Int = when {
    tier <= GATE_TIER -> EARLY_ITEM_LEVEL.coerceAtMost(ceiling)
    else -> (VESPERA_BASE_LEVEL + tier).coerceAtMost(ceiling)
  }
  private const val VESPERA_BASE_LEVEL = 22
  const val EARLY_ITEM_LEVEL = 22

  /** Session 50: Tiers 1–[GATE_TIER] pay this share of the Forge Shards and orbs, so a run of early Rifts doesn't overgear a hero for Act 2. */
  const val EARLY_MATERIALS = 0.65f
  fun materialScale(tier: Int): Float = if (tier <= GATE_TIER) EARLY_MATERIALS else 1f

  /** Session 50: a hero this many levels above a Rift's creatures gets only [OVERLEVEL_XP] of their XP. */
  const val OVERLEVEL_GAP = 3
  const val OVERLEVEL_XP = 0.4f
  fun xpScale(heroLevel: Int, monsterLevel: Int): Float = if (heroLevel - monsterLevel >= OVERLEVEL_GAP) OVERLEVEL_XP else 1f

  /** Session 50: the sealed tiers the Rift Stone lists under the open ones: all of them up to [VESPERA_TIER] before the gate opens, then the next. */
  fun lockedTiers(h: HeroState): IntRange = (maxTier(h) + 1).let { if (pastGate(h)) it..it else it..VESPERA_TIER }

  /** What opens the sealed [tier], in a few words. */
  fun lockReason(h: HeroState, tier: Int): String =
    if (tier > GATE_TIER && !pastGate(h)) "Slay Matriarch Vespera" else "Close Tier ${tier - 1}"

  /** Session 50: the Rift Stone's banner: what the hero has to do for higher tiers and better loot. */
  fun unlockHint(h: HeroState): String {
    val top = LootGenerator.VESPERA_ITEM_LEVEL
    val vespera = "Defeat Matriarch Vespera at the end of ${Act2State.ACT_NUMERAL} to"
    return when {
      h.act2.vesperaSlain -> "${Act2State.ACT_NUMERAL} complete: iLvl $top gear unlocked. Close Tier ${maxTier(h)} to open Tier ${maxTier(h) + 1}"
      pastGate(h) -> "$vespera unlock iLvl $top gear"
      else -> "$vespera unlock Rift Tiers ${GATE_TIER + 1}–$VESPERA_TIER & iLvl $top gear"
    }
  }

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
    tier > maxTier(h) && !pastGate(h) && maxTier(h) >= GATE_TIER -> "Rift Tier $tier is beyond your Way-Chart. Defeat Matriarch Vespera in the Hollow Throne to chart Tiers ${GATE_TIER + 1}–$VESPERA_TIER."
    tier < 1 || tier > maxTier(h) -> "Rift Tier $tier is still sealed: close Tier ${maxTier(h)} first."
    empower && h.forgeShards < EMPOWER_COST -> "Empowering a Rift costs $EMPOWER_COST Forge Shards."
    else -> null
  }

  /**
   * A closed Rift at [tier]: the next tier opens (however high: Tier 8 opens 9, 20 opens 21; Session 49: Tier 4 opens 5 only [pastGate]), the tally
   * climbs and the tier's Ledger box ticks: Standard, or (Session 20) both Standard and Empowered when the Rift was
   * Empowered, so an Empowered clear alone earns the tier's full Rift Mastery Bonus.
   */
  fun complete(h: HeroState, tier: Int, empowered: Boolean = false): HeroState {
    val r = h.rift
    val t = tier.coerceIn(1, MAX_TIER)
    val opens = if (t == GATE_TIER && !pastGate(h)) GATE_TIER else t + 1
    return h.copy(
      rift = r.copy(
        highestTier = min(MAX_TIER, maxOf(r.highestTier, opens)),
        completed = r.completed + 1,
        standardClears = r.standardClears + t,
        empoweredClears = if (empowered) r.empoweredClears + t else r.empoweredClears,
      ),
    )
  }
}
