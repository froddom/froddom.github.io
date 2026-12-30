package com.example.froddom.domain

import kotlin.math.min
import kotlin.random.Random

/**
 * Session 13 endgame: the Shattered Crown Rifts. Session 75: once Archon Solarius has fallen, the Rift Stone in
 * Oakhaven Watch opens a fresh procedural dungeon at any of Tiers 1-4, and with a Rift Crest, once Aurelion has, at Tiers 5-15: a
 * biome (which region's creatures and boss), 2–3 rolled [RiftModifier]s, and an optional Empower (+1 modifier
 * for [Rifts.EMPOWER_COST] Forge Shards, with better Relic and orb drops). Slaying creatures fills a progress bar;
 * at 100% an empowered Rift Guardian (one of the four bosses, scaled to the tier) appears beside the hero, and
 * felling it drops loot up to the tier's item level and opens a portal home.
 *
 * They replace the flat Blighted Hunt loop: a hunt already running in an old save (`hunt=`) can still be
 * finished and handed in, and no new hunts are offered.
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
  /** Session 98: was LESS_RESISTANCE ("-35% All Player Resistances", in truth 35% off Armour, Damage Reduction and Block); maps saved with that name have this one now ([saved]). */
  SUNDERED_GUARD("Sundered Guard (-25% Armour & -10% Block)", "Sundered Guard", RiftJuice(18, 8, 26, 20), brutal = true, "Your Armour counts 25% less, and your Block Chance is 10 points lower"),
  SPORE_MINES("Volatile Spore-Mines Erupt on Enemy Death", "Spore-Mines", RiftJuice(16, 8, 22, 18), brutal = true, "Step off the fallen before they burst"),
  MONSTER_CRIT("Monsters Have +45% Critical Strike Chance & Multiplier", "+45% Mob Crit", RiftJuice(18, 8, 26, 20), brutal = true, "Nearly every other blow lands for 45% more"),
  TEMPORAL_CHAINS("Temporal Chains (Players Slowed by 20%)", "Chains -20%", RiftJuice(16, 7, 22, 18), brutal = true, "Movement, attacks and cooldowns"),
  ;

  /** Session 98: [label], [short] and [detail] with their numbers [power] times as high, as on a Tier 15 map a Celestial Ascension has struck. One more champion modifier stays one. */
  fun labelAt(power: Float): String = at(label, power)
  fun shortAt(power: Float): String = if (this == CHAMPION_MODS) short else at(short, power)
  fun detailAt(power: Float): String = at(detail, power)
  private fun at(text: String, power: Float): String = if (power == 1f) text else NUMBER.replace(text) { StarfallFate.scaled(it.value.toInt(), power).toString() }

  companion object {
    private val NUMBER = Regex("\\d+")
    /** The ones any Rift can roll, in their Session 13 order. */
    val PLAIN: List<RiftModifier> = entries.filter { !it.brutal }
    const val REFLECT_SHARE = 0.18f
    /** The most of the hero's Max HP one moment's reflected blows can take. */
    const val REFLECT_CAP = 0.25f
    const val SUNDERED_ARMOUR = 0.75f
    /** Points off Block Chance, after its cap. */
    const val SUNDERED_BLOCK = 10
    /** The modifier a map was saved with, by its name now or before; null if there is none such. */
    fun saved(name: String): RiftModifier? = if (name == "LESS_RESISTANCE") SUNDERED_GUARD else entries.firstOrNull { it.name == name }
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
  /** Session 74: the Star-Lens a Vision is opened with. (Such a plan is never the Rift Stone's, and its [biome] means nothing.) */
  val lens: StarLens? = null,
  /** Session 96: that lens's rarity, which is what its star will count as completed at ([StarTier]). */
  val lensRarity: Rarity = Rarity.NORMAL,
  /** Session 97: the Star-Offerings burned with that lens. */
  val offerings: Set<StarOffering> = emptySet(),
) {
  /** What the Crest's or lens's modifiers pay, and (Session 97) the Star-Offerings' item quantity and pack size; nothing in Tiers 1–4, whose modifiers are only the Rift's own. */
  val juice: RiftJuice get() = (crest?.juice ?: lens?.juice ?: RiftJuice()).let { j ->
    if (offerings.isEmpty()) j else j.copy(quantity = j.quantity + offerings.sumOf { it.quantity }, packSize = j.packSize + offerings.sumOf { it.packSize })
  }
  /** Session 97: Map Juice, "J": how much likelier a Crest or a Star-Lens is in here, in percent. */
  val mapJuice: Int get() = juice.crests + offerings.sumOf { it.mapJuice }
  /** Session 98: what a Celestial Ascension at Tier 15 multiplies its modifiers' numbers by; 1 on every other map. */
  val power: Float get() = (crest?.fate ?: lens?.fate)?.power ?: 1f
  /** Session 98: [scale], the multiplier of [m] (1.3 for +30%, 0.8 for -20%), at this map's [power]; 1 without [m]. */
  fun mult(m: RiftModifier, scale: Float): Float = if (!has(m)) 1f else if (power == 1f) scale else 1f + (scale - 1f) * power
  /** Session 97: how much larger the packs are, in percent, before the Star Chart's own few. */
  val packPct: Int get() = (if (has(RiftModifier.PACK_SIZE)) StarfallFate.scaled(RiftModifier.PACK_SIZE_PCT, power) else 0) + juice.packSize
  /** Session 97: the loot rarity (magic find) of the modifiers and offerings. */
  val lootRarity: Int get() = (if (has(RiftModifier.LOOT_RARITY)) StarfallFate.scaled(RiftModifier.LOOT_MAGIC_FIND, power) else 0) + offerings.sumOf { it.rarity }
  fun has(m: RiftModifier): Boolean = m in modifiers
  /** Creature level. Session 75: a Vision has its own ladder ([StarChart.monsterLevel]). */
  val monsterLevel: Int get() = if (lens != null) StarChart.monsterLevel(tier) else Rifts.monsterLevel(tier)
  /** The highest item level this Rift's loot can have (Session 50: a true ceiling; every drop rolls under it, [DropTier]). */
  val itemLevel: Int get() = Rifts.lootLevel(monsterLevel, itemCeiling)
  /** Session 65: and what its creatures' drops never fall under. */
  val itemFloor: Int get() = Rifts.lootFloor(monsterLevel, itemCeiling)
}

/**
 * The stored Rift progress: the highest tier the hero has closed (before Session 75: opened), how many Rifts they have closed, and (Session 15)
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
  /** Session 107: this hero has stepped into a Rift, closed or not ([everOpened]; unknown to older saves). */
  val entered: Boolean = false,
) {
  val everOpened: Boolean get() = entered || completed > 0
  /** Tiers with both Ledger boxes ticked. */
  val ledgerComplete: Set<Int> get() = standardClears intersect empoweredClears

  /** `highest,completed,last,standard,empowered`; the tier sets are dot-separated runs such as `1-7.9`. */
  fun encode(): String = "$highestTier,$completed,$lastTier,${encodeTiers(standardClears)},${encodeTiers(empoweredClears)}" + if (entered) ",in" else ""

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
        entered = p.getOrNull(5) == "in",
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
  /** The highest record a save can hold: Session 15 let every closed tier open the next without end. Such records stand (and keep their Ledger boxes). */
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
  /** Session 75: Tiers 1–[GATE_TIER] open all at once with Archon Solarius's fall, at the end of Act III, and need no Crest. */
  const val GATE_TIER = 4
  /** And Tiers 5–15, each with a Crest, with Celestial Sovereign Aurelion's, at the end of Act IV ([pastGate]). */
  const val STARFALL_TIER = 15
  fun pastGate(h: HeroState): Boolean = h.act4.aurelionSlain

  /** Session 75: Solarius has fallen (it was the Sun-Seed Crown's reforging, at the end of Act I, when Tier 1 was Lv 20). */
  fun unlocked(h: HeroState): Boolean = Act4State.bridgeOpen(h) || pastGate(h)

  /** The highest tier the hero may open: none, [GATE_TIER] or [STARFALL_TIER]. What is in [RiftState.highestTier] is only a record since Session 75. */
  fun maxTier(h: HeroState): Int = if (pastGate(h)) STARFALL_TIER else if (unlocked(h)) GATE_TIER else 0

  /** Session 55: the highest tier the Rift Stone opens freely, without a Crest. (Never under 1, so there is always an offer to look at.) */
  fun freeTier(h: HeroState): Int = min(maxTier(h), GATE_TIER).coerceAtLeast(1)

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

  /** Session 75: the creatures of Tiers 1–15: Lv 38–42 for the four at the end of Act III, Lv 43–54 past Aurelion. */
  private val LEVELS = listOf(38, 39, 41, 42, 43, 44, 45, 46, 47, 48, 49, 50, 51, 52, 54)
  fun monsterLevel(tier: Int): Int = (LEVELS[(tier - 1).coerceIn(LEVELS.indices)] + (tier - LEVELS.size).coerceAtLeast(0)).coerceAtMost(MAX_MONSTER_LEVEL)

  /** The ceiling of a tier's loot: its creatures' level, up to iLvl 50 and the hero's own ceiling. */
  fun itemLevel(tier: Int, ceiling: Int = LootGenerator.STARFALL_ITEM_LEVEL): Int = lootLevel(monsterLevel(tier), ceiling)
  /** What a tier's drops never fall under. */
  fun itemFloor(tier: Int, ceiling: Int = LootGenerator.STARFALL_ITEM_LEVEL): Int = lootFloor(monsterLevel(tier), ceiling)

  /** Session 75: the same for a map of any kind, by its creatures' [level]. */
  fun lootLevel(level: Int, ceiling: Int): Int = minOf(level, ceiling, LootGenerator.STARFALL_ITEM_LEVEL)
  /** Five under the creatures ([DropTier]'s own worst roll), which past iLvl 50 is what still sets one tier's loot above another's. */
  fun lootFloor(level: Int, ceiling: Int): Int = (level - LOOT_SPREAD).coerceIn(1, lootLevel(level, ceiling))
  private const val LOOT_SPREAD = 5

  /** Session 50: Tiers 1–[GATE_TIER] pay this share of the Forge Shards and orbs, so a run of early Rifts doesn't overgear a hero for the Act ahead. */
  const val EARLY_MATERIALS = 0.65f
  fun materialScale(tier: Int): Float = if (tier <= GATE_TIER) EARLY_MATERIALS else 1f

  /** Session 57: Rifts are for loot, not levels: their creatures and Guardians give this share of the XP they would give outside. Session 75: what a hero has outgrown pays less still, there as anywhere ([Progression.levelGapXp]). */
  const val BASE_XP = 0.4f
  /** The sealed tiers the Rift Stone lists under the open ones: 5–15 until Aurelion falls. */
  fun lockedTiers(h: HeroState): IntRange = if (pastGate(h)) IntRange.EMPTY else freeTier(h) + 1..STARFALL_TIER

  /** What opens the sealed [tier], in a few words. */
  fun lockReason(tier: Int): String = if (tier > GATE_TIER) "Slay Aurelion" else "Slay Archon Solarius"

  /** Session 50: the Rift Stone's banner: what the hero has to do for higher tiers and better loot. */
  fun unlockHint(h: HeroState): String =
    if (pastGate(h)) "Tiers ${GATE_TIER + 1}–$STARFALL_TIER open with Rift Crests" else "Defeat Aurelion to open Tiers ${GATE_TIER + 1}–$STARFALL_TIER & Star Chart"

  /** Session 95: and once all of them are open: what a Crest is for, and where the other endgame is. */
  val pastGateHint = "Tiers ${GATE_TIER + 1}–$STARFALL_TIER use up a Rift Crest. Visions open at the Astrolabe."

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
    return RiftPlan(crest.tier, biome, crest.mods, seed, itemCeiling = ceiling, crest = crest, crestId = item.id)
  }

  /** Why the hero can't open the Rift of the Crest [item] (null if they can). */
  fun crestBlocker(h: HeroState, item: Item?, empower: Boolean): String? = when {
    !unlocked(h) -> COLD
    item?.crest == null || h.bag.none { it.id == item.id } -> "That Rift Crest is no longer in your bag."
    !pastGate(h) -> "Defeat Celestial Sovereign Aurelion, at the end of ${Act4State.ACT_NUMERAL}, before you set a Rift Crest."
    empower && h.forgeShards < EMPOWER_COST -> "Empowering a Rift costs $EMPOWER_COST Forge Shards."
    else -> null
  }
  const val COLD = "The Rift Stone is cold and dark. It wakes when Archon Solarius falls, at the end of ${Act3State.ACT_NUMERAL}."

  /** [plan] with one more plain modifier it doesn't have, marked empowered (no change if already empowered). */
  fun empower(plan: RiftPlan, random: Random): RiftPlan {
    if (plan.empowered) return plan
    val extra = RiftModifier.PLAIN.filter { it !in plan.modifiers }.shuffled(random).firstOrNull()
    return plan.copy(modifiers = plan.modifiers + listOfNotNull(extra), empowered = true)
  }

  /** Why the hero can't open a Rift at [tier] right now (null if they can). */
  fun blocker(h: HeroState, tier: Int, empower: Boolean): String? = when {
    !unlocked(h) -> COLD
    tier > GATE_TIER && !pastGate(h) -> "Rift Tier $tier is beyond your Way-Chart. Defeat Aurelion, at the end of ${Act4State.ACT_NUMERAL}, to chart Tiers ${GATE_TIER + 1}–$STARFALL_TIER."
    tier > GATE_TIER -> "Rift Tier $tier opens only with a Rift Crest."
    tier < 1 -> "There is no Rift Tier $tier."
    empower && h.forgeShards < EMPOWER_COST -> "Empowering a Rift costs $EMPOWER_COST Forge Shards."
    else -> null
  }

  /**
   * A closed Rift at [tier]: the record and the tally climb, and the tier's Ledger box ticks: Standard, or (Session 20) both Standard and Empowered
   * when the Rift was Empowered, so an Empowered clear alone earns the tier's full Rift Mastery Bonus.
   */
  fun complete(h: HeroState, tier: Int, empowered: Boolean = false): HeroState {
    val r = h.rift
    val t = tier.coerceIn(1, MAX_TIER)
    return h.copy(
      rift = r.copy(
        highestTier = maxOf(r.highestTier, t),
        completed = r.completed + 1,
        standardClears = r.standardClears + t,
        empoweredClears = if (empowered) r.empoweredClears + t else r.empoweredClears,
      ),
    )
  }
}
