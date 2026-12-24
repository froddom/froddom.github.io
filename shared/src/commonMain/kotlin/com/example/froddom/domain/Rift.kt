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

/**
 * One Rift map modifier. Tiers 1–4 roll 2–3 of the plain ones; an Empower adds one more. Session 55: a [RiftCrest] rolls from all of them,
 * the [brutal] ones too, and [pays] for each. Names are saved on Crests: append, never rename.
 */
enum class RiftModifier(val label: String, val short: String, val pays: RiftJuice, val brutal: Boolean = false, val detail: String = "") {
  PACK_SIZE("+35% Pack Size", "+35% Packs", RiftJuice(8, 0, 8, 6)),
  MONSTER_SPEED("+25% Monster Speed", "+25% Speed", RiftJuice(10, 5, 10, 8)),
  CHAMPION_MODS("Extra Champion Modifiers", "+1 Champ Mod", RiftJuice(8, 4, 12, 10)),
  LOOT_RARITY("+50% Loot & Relic Rarity", "+50% Loot", RiftJuice(4, 3, 6, 5)),
  MONSTER_LIFE("+40% Monster Life", "+40% Life", RiftJuice(8, 4, 8, 8)),
  MONSTER_DAMAGE("+30% Monster Damage", "+30% Damage", RiftJuice(10, 5, 12, 10)),
  // ---- Session 55: only on Crests ----
  REFLECT_PHYSICAL("Monsters Reflect 18% Physical Damage", "Reflect 18%", RiftJuice(20, 8, 28, 22), brutal = true, "Every weapon blow bites back; a Warlock's spells do not"),
  NO_REGEN("Players Cannot Regenerate Health or Mana", "No Regen", RiftJuice(22, 9, 30, 24), brutal = true, "The flask and Life on Hit still work"),
  LESS_RESISTANCE("-35% All Player Resistances", "-35% Resist", RiftJuice(18, 8, 26, 20), brutal = true, "Armour, Damage Reduction and Block count 35% less"),
  SPORE_MINES("Volatile Spore-Mines Erupt on Enemy Death", "Spore-Mines", RiftJuice(16, 8, 22, 18), brutal = true, "Step off the fallen before they burst"),
  MONSTER_CRIT("Monsters Have +45% Critical Strike Chance & Multiplier", "+45% Mob Crit", RiftJuice(18, 8, 26, 20), brutal = true, "Nearly every other blow lands for 45% more"),
  TEMPORAL_CHAINS("Temporal Chains (Players Slowed by 20%)", "Chains -20%", RiftJuice(16, 7, 22, 18), brutal = true, "Movement, attacks and cooldowns"),
  ;

  companion object {
    /** The ones any Rift can roll, in their Session 13 order. */
    val PLAIN: List<RiftModifier> = entries.filter { !it.brutal }
    const val REFLECT_SHARE = 0.18f
    /** The most of the hero's Max HP one moment's reflected blows can take. */
    const val REFLECT_CAP = 0.25f
    const val RESISTANCE_SCALE = 0.65f
    const val CRIT_CHANCE = 0.45f
    const val CRIT_MULT = 1.45f
    const val CHAINS_SCALE = 0.8f
    /** A Spore-Mine's blast, as a share of an on-level hero's Max HP. */
    const val MINE_SHARE = 0.22f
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
  /** Session 55: the Rift Crest it is opened with (Tiers 5–8), and that item's id in the bag. */
  val crest: RiftCrest? = null,
  val crestId: Long = 0L,
  /** Session 72: what the Rift Stone rolled onto it ([RiftRolls]). */
  val atlas: List<AtlasMod> = emptyList(),
) {
  /** What the Crest's modifiers pay (nothing in Tiers 1–4, whose modifiers are only the Rift's own), and any tier's [atlas] ones. */
  val juice: RiftJuice get() = (crest?.juice ?: RiftJuice()) + AtlasMod.pays(atlas)
  fun has(m: RiftModifier): Boolean = m in modifiers
  fun has(m: AtlasMod): Boolean = m in atlas
  /** Creature level: Tier 1 opens at Lv 20, +1 per tier. */
  val monsterLevel: Int get() = Rifts.monsterLevel(tier)
  /** The highest item level this Rift's loot can have (Session 50: a true ceiling; every drop rolls under it, [DropTier]). */
  val itemLevel: Int get() = Rifts.itemLevel(tier, itemCeiling)
  /** Session 65: and what its creatures' drops never fall under. */
  val itemFloor: Int get() = Rifts.itemFloor(tier, itemCeiling)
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
  /** Session 72: the modifiers rolled onto free tiers ([RiftRolls]), each kept until its Rift opens. */
  val rolls: Map<Int, List<AtlasMod>> = emptyMap(),
) {
  /** Tiers with both Ledger boxes ticked. */
  val ledgerComplete: Set<Int> get() = standardClears intersect empoweredClears

  /** `highest,completed,last,standard,empowered`; the tier sets are dot-separated runs such as `1-7.9`. Session 72: `,tier:MOD.MOD/tier:MOD` after them, if any [rolls] wait. */
  fun encode(): String = "$highestTier,$completed,$lastTier,${encodeTiers(standardClears)},${encodeTiers(empoweredClears)}" +
    if (rolls.isEmpty()) "" else "," + rolls.entries.sortedBy { it.key }.joinToString("/") { "${it.key}:${AtlasMod.encode(it.value)}" }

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
        rolls = p.getOrNull(5).orEmpty().split('/').mapNotNull { r ->
          val tier = r.substringBefore(':').toIntOrNull()?.takeIf { it in 1..Rifts.GATE_TIER } ?: return@mapNotNull null
          AtlasMod.decode(r.substringAfter(':', "")).takeIf { it.isNotEmpty() }?.let { tier to it }
        }.toMap(),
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
   * The highest record a save can hold. Session 15 let every closed tier open the next without end; since Session 55 Tiers past [GATE_TIER]
   * need a [RiftCrest], and those stop at [STARFALL_TIER] (8 until Session 65, 12 until Session 69). Older, higher records stand (and keep their Ledger boxes).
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
  /** Session 65: Tiers 9–12 are Act III's: iLvl 33–40, and creatures to match. */
  const val SUMMIT_TIER = 12
  /** Session 69: the last tier there is a Crest for. Tiers 13–15 are Act IV's: iLvl 41–50 ([Act4State.open]). */
  const val STARFALL_TIER = 15
  fun pastGate(h: HeroState): Boolean = h.act2.vesperaSlain || maxTier(h) > GATE_TIER

  /** Vespera has fallen: the Way-Chart reaches Tier [VESPERA_TIER]. */
  fun openVesperaTiers(h: HeroState): HeroState = h.copy(rift = h.rift.copy(highestTier = maxOf(h.rift.highestTier, VESPERA_TIER)))

  fun unlocked(h: HeroState): Boolean = h.story.crownReforged

  /** Highest tier the hero may open: their own record, or one past every Blighted Hunt they finished. */
  fun maxTier(h: HeroState): Int = maxOf(h.rift.highestTier, (h.story.huntsCompleted + 1).coerceAtMost(MAX_TIER)).coerceIn(1, MAX_TIER)

  /** Session 55: the highest tier the Rift Stone opens freely, without a Crest. */
  fun freeTier(h: HeroState): Int = min(maxTier(h), GATE_TIER)

  /** The tier the Rift Stone offers first: the one this hero picked last, else their highest free one. */
  fun defaultTier(h: HeroState): Int {
    val max = freeTier(h)
    return if (h.rift.lastTier in 1..max) h.rift.lastTier else max
  }

  /** [h] remembering [tier] as its last-selected Rift Tier (clamped to the opened tiers). */
  fun select(h: HeroState, tier: Int): HeroState {
    val t = tier.coerceIn(1, freeTier(h))
    return if (h.rift.lastTier == t) h else h.copy(rift = h.rift.copy(lastTier = t))
  }

  /** The Rift Mastery Bonus, in percent: [MASTERY_BONUS_PER_TIER] per tier with both boxes ticked. */
  fun masteryBonusPct(h: HeroState): Int = (h.rift.ledgerComplete.size * MASTERY_BONUS_PER_TIER).coerceAtMost(MASTERY_BONUS_CAP)

  /** The Rift Mastery Bonus as a quantity multiplier for Rift loot and shards (1.0 with no tier complete). */
  fun masteryQuantity(h: HeroState): Float = 1f + masteryBonusPct(h) / 100f

  /** Tier 1 opens at Lv 20, +1 a tier; Session 65: Tiers 9–12 are as high as their loot ([SPIRE_LEVELS]). */
  fun monsterLevel(tier: Int): Int = if (tier <= VESPERA_TIER) 19 + tier else spireLevel(tier).coerceAtMost(MAX_MONSTER_LEVEL)
  /** Session 65: the item level, and the creatures', of Tiers 9–12 (Session 69: and 13–15). (An old record past them climbs on by one a tier.) */
  private val SPIRE_LEVELS = listOf(33, 36, 38, 40, 44, 47, 50)
  private fun spireLevel(tier: Int): Int = SPIRE_LEVELS[(tier - VESPERA_TIER - 1).coerceIn(SPIRE_LEVELS.indices)] + (tier - STARFALL_TIER).coerceAtLeast(0)
  /**
   * The ceiling of a tier's loot. Session 50: iLvl [EARLY_ITEM_LEVEL] for Tiers 1–[GATE_TIER] (iLvl 23–30 wait in Act 2 and past the gate), then
   * 27, 28, 29 and 30 for Tiers 5–8 and (Session 65) 33, 36, 38 and 40 for Tiers 9–12, (Session 69) 44, 47 and 50 for Tiers 13–15, held to the hero's own ceiling (29 until Vespera falls, for a record from before the gate).
   */
  fun itemLevel(tier: Int, ceiling: Int = MAX_ITEM_LEVEL): Int = when {
    tier <= GATE_TIER -> EARLY_ITEM_LEVEL.coerceAtMost(ceiling)
    tier <= VESPERA_TIER -> (VESPERA_BASE_LEVEL + tier).coerceAtMost(ceiling)
    else -> spireLevel(tier).coerceAtMost(minOf(ceiling, LootGenerator.STARFALL_ITEM_LEVEL))
  }
  private const val VESPERA_BASE_LEVEL = 22
  /** Session 65: what a tier's drops never fall under: iLvl 31 in Tiers 9–12, as in Act III; Session 69: 41 in Tiers 13–15, as in Act IV. */
  fun itemFloor(tier: Int, ceiling: Int = MAX_ITEM_LEVEL): Int = if (tier <= VESPERA_TIER) 1 else (if (tier > SUMMIT_TIER) STARFALL_FLOOR else SPIRE_FLOOR).coerceAtMost(itemLevel(tier, ceiling))
  private const val SPIRE_FLOOR = 31
  private const val STARFALL_FLOOR = 41
  const val EARLY_ITEM_LEVEL = 22

  /** Session 50: Tiers 1–[GATE_TIER] pay this share of the Forge Shards and orbs, so a run of early Rifts doesn't overgear a hero for Act 2. */
  const val EARLY_MATERIALS = 0.65f
  fun materialScale(tier: Int): Float = if (tier <= GATE_TIER) EARLY_MATERIALS else 1f

  /** Session 57: Rifts are for loot, not levels: their creatures and Guardians give this share of the XP they would give outside. */
  const val BASE_XP = 0.4f
  /** Session 57: each level above a tier's [levelCeiling] takes this much more off its XP, down to [OVERLEVEL_FLOOR] of it. */
  const val OVERLEVEL_STEP = 0.4f
  const val OVERLEVEL_FLOOR = 0.05f
  private val LEVEL_CEILINGS = listOf(19, 20, 21, 22, 25, 27, 29, 31, 34, 36, 38, 40, 44, 47, 50)

  /** The highest hero level [tier] still pays its full XP to: 19–22 for Tiers 1–4, 25, 27, 29 and 31 for Tiers 5–8, 34, 36, 38 and 40 for Tiers 9–12, 44, 47 and 50 for Tiers 13–15 (one more a tier past them). */
  fun levelCeiling(tier: Int): Int = LEVEL_CEILINGS[(tier - 1).coerceIn(LEVEL_CEILINGS.indices)] + (tier - LEVEL_CEILINGS.size).coerceAtLeast(0)

  /** What a hero of [heroLevel] keeps of [tier]'s XP: all of it up to the ceiling, then 60%, 20% and [OVERLEVEL_FLOOR]. */
  fun overlevelScale(heroLevel: Int, tier: Int): Float =
    (1f - OVERLEVEL_STEP * (heroLevel - levelCeiling(tier)).coerceAtLeast(0)).coerceAtLeast(OVERLEVEL_FLOOR)

  /** Everything a Rift does to the XP of its creatures and its Guardian. */
  fun xpScale(heroLevel: Int, tier: Int): Float = BASE_XP * overlevelScale(heroLevel, tier)

  /** Session 50: the sealed tiers the Rift Stone lists under the open ones, up to [VESPERA_TIER]; past the gate only free ones can be sealed (the rest need Crests). */
  fun lockedTiers(h: HeroState): IntRange = freeTier(h) + 1..(if (pastGate(h)) GATE_TIER else VESPERA_TIER)

  /** What opens the sealed [tier], in a few words. */
  fun lockReason(h: HeroState, tier: Int): String =
    if (tier > GATE_TIER && !pastGate(h)) "Slay Matriarch Vespera" else "Close Tier ${tier - 1}"

  /** Session 50: the Rift Stone's banner: what the hero has to do for higher tiers and better loot. */
  fun unlockHint(h: HeroState): String {
    val top = LootGenerator.VESPERA_ITEM_LEVEL
    val vespera = "Defeat Matriarch Vespera at the end of ${Act2State.ACT_NUMERAL} to"
    return when {
      Act4State.open(h) -> "iLvl ${LootGenerator.STARFALL_ITEM_LEVEL} gear unlocked. Tiers ${GATE_TIER + 1}–$STARFALL_TIER open with Rift Crests"
      h.act3.summited -> "iLvl ${LootGenerator.SUMMIT_ITEM_LEVEL} gear unlocked. Tiers ${GATE_TIER + 1}–$SUMMIT_TIER open with Rift Crests"
      h.act2.vesperaSlain -> "${Act2State.ACT_NUMERAL} complete: iLvl $top gear unlocked. Tiers ${GATE_TIER + 1}–$SUMMIT_TIER open with Rift Crests"
      pastGate(h) -> "$vespera unlock iLvl $top gear"
      else -> "$vespera unlock Rift Tiers ${GATE_TIER + 1}–$VESPERA_TIER & iLvl $top gear"
    }
  }

  /** A fresh Rift at [tier]: random biome and 2–3 distinct modifiers. */
  fun roll(tier: Int, random: Random): RiftPlan {
    val count = random.nextInt(MIN_MODS, MAX_MODS + 1)
    val mods = RiftModifier.PLAIN.shuffled(random).take(count)
    return RiftPlan(tier.coerceIn(1, MAX_TIER), RiftBiome.entries[random.nextInt(RiftBiome.entries.size)], mods, random.nextLong())
  }

  /** Session 55: the Rift the Crest [item] opens. Its biome belongs to the Crest, so setting it in again changes nothing. Null if it is no Crest. */
  fun fromCrest(item: Item, ceiling: Int, seed: Long): RiftPlan? {
    val crest = item.crest ?: return null
    val biome = RiftBiome.entries[Random(item.id * 7919 + crest.tier).nextInt(RiftBiome.entries.size)]
    return RiftPlan(crest.tier, biome, crest.mods, seed, itemCeiling = ceiling, crest = crest, crestId = item.id, atlas = crest.atlas)
  }

  /** Why the hero can't open the Rift of the Crest [item] (null if they can). */
  fun crestBlocker(h: HeroState, item: Item?, empower: Boolean): String? = when {
    !unlocked(h) -> COLD
    item?.crest == null || h.bag.none { it.id == item.id } -> "That Rift Crest is no longer in your bag."
    !pastGate(h) -> "Defeat Matriarch Vespera in the Hollow Throne before you set a Rift Crest."
    item.crest.tier > SUMMIT_TIER && !Act4State.open(h) -> "Tiers ${SUMMIT_TIER + 1}–$STARFALL_TIER answer only to a hero of ${Act4State.ACT_NUMERAL}: finish ${Act3State.CROWN_NUMERAL} first."
    empower && h.forgeShards < EMPOWER_COST -> "Empowering a Rift costs $EMPOWER_COST Forge Shards."
    else -> null
  }
  private const val COLD = "The Rift Stone is cold. Garrick must reforge the Sun-Seed Crown first."

  /** [plan] with one more plain modifier it doesn't have, marked empowered (no change if already empowered). */
  fun empower(plan: RiftPlan, random: Random): RiftPlan {
    if (plan.empowered) return plan
    val extra = RiftModifier.PLAIN.filter { it !in plan.modifiers }.shuffled(random).firstOrNull()
    return plan.copy(modifiers = plan.modifiers + listOfNotNull(extra), empowered = true)
  }

  /** Why the hero can't open a Rift at [tier] right now (null if they can). */
  fun blocker(h: HeroState, tier: Int, empower: Boolean): String? = when {
    !unlocked(h) -> COLD
    tier > maxTier(h) && !pastGate(h) && maxTier(h) >= GATE_TIER -> "Rift Tier $tier is beyond your Way-Chart. Defeat Matriarch Vespera in the Hollow Throne to chart Tiers ${GATE_TIER + 1}–$VESPERA_TIER."
    tier > GATE_TIER -> "Rift Tier $tier opens only with a Rift Crest."
    tier < 1 || tier > maxTier(h) -> "Rift Tier $tier is still sealed: close Tier ${maxTier(h)} first."
    empower && h.forgeShards < EMPOWER_COST -> "Empowering a Rift costs $EMPOWER_COST Forge Shards."
    else -> null
  }

  /**
   * A closed Rift at [tier]: the next tier opens (Session 49: Tier 4 opens 5 only [pastGate]; Session 55: up to the last with a Crest), the tally
   * climbs and the tier's Ledger box ticks: Standard, or (Session 20) both Standard and Empowered when the Rift was
   * Empowered, so an Empowered clear alone earns the tier's full Rift Mastery Bonus.
   */
  fun complete(h: HeroState, tier: Int, empowered: Boolean = false): HeroState {
    val r = h.rift
    val t = tier.coerceIn(1, MAX_TIER)
    val opens = if (t == GATE_TIER && !pastGate(h)) GATE_TIER else min(t + 1, if (Act4State.open(h)) STARFALL_TIER else SUMMIT_TIER)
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
