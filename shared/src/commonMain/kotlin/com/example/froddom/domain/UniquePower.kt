package com.example.froddom.domain

import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Session 38: the rule-breaking powers only Unique (Relic) items carry. No affix, orb or Temper can give one. They act while the item is
 * worn ([HeroState.powers]), and two items with the same power count once.
 */
enum class UniquePower(val title: String, val description: String, private val scaled: ((Int) -> String)? = null) {
  ATTACKS_PIERCE(
    "Attacks Pierce",
    "Your projectiles pierce every foe, +20% damage per foe passed through (up to +60%). Melee swings reach 30% further and wider.",
  ),
  EXTRA_FLASK("+1 Max Flask Charge", "Your Healing Flask holds 4 charges instead of 3."),
  FLASK_RECHARGE("Passive Flask Recharge", "In combat, your Healing Flask regains 1 charge every 8 seconds."),
  TWIN_VOLLEY("Twin Volley", "Every 3rd basic attack looses a second bolt or, in melee, a piercing shockwave."),
  EMBER_STEP("Ember-Step", "Your movement skill leaves a trail of embers that burns foes for 3 seconds."),
  WIND_STRIDE("Wind-Stride", "Your movement skill grants 2 seconds of Haste: +30% movement, attack and cast speed."),
  // ---- Session 56: Act II's and the deep Rifts' chase Uniques. Their numbers grow with the item level ([UniqueMight]). ----
  GEODE_SHOCKWAVE(
    "Amber Geode Shockwave", "Critical hits split the ground: a shockwave deals part of the blow to every foe around and staggers them.",
    { "Critical hits split the ground: every foe within 2.6 tiles takes ${UniqueMight.shockwavePct(it)}% of the blow and staggers. At most once a second." },
  ),
  LUMINOUS_VENOM(
    "Bioluminescent Venom", "Spell hits apply stacking venom, and every kill restores Mana.",
    { "Spell hits add a stack of venom (up to 5): each deals ${UniqueMight.venomPct(it)}% of the hit a second for 4 seconds. +${UniqueMight.manaOnKill(it)} Mana on Kill." },
  ),
  SPORE_PULSE(
    "Spore-Pulse", "Blocking releases spores that slow the attackers around you and mend you.",
    { "Blocking a blow slows every foe within 3.2 tiles by 45% for 2 seconds and restores ${UniqueMight.sporeHealPct(it)}% of your Max HP. At most once a second." },
  ),
  VOID_SNARE(
    "Void-Root Snare", "Your movement skill leaves a snare that slows foes, and hastens you.",
    { "Your movement skill leaves a snare that slows foes by 55% for 3.5 seconds, and grants you +${UniqueMight.snareHastePct(it)}% movement, attack and cast speed for 2 seconds." },
  ),
  SUN_LANTERN(
    "Light of Oakhaven", "A wide lantern light sears nearby foes, strengthens your auras and draws out more items.",
    {
      "Its light sears foes within 3 tiles for ${UniqueMight.lanternSearPct(it)}% of a hit every second. Your Ward, Hex, Siphon, Cyclone and ember trails deal " +
        "+${UniqueMight.lanternAuraPct(it)}% damage. +${UniqueMight.lanternQuantityPct(it)}% Item Quantity."
    },
  ),
  CROWN_SHATTER(
    "Crown-Shatterer", "Critical Strikes hit harder, and all your damage grows inside Shattered Crown Rifts.",
    { "+${UniqueMight.signetCritPct(it)}% Critical Strike damage. Inside Shattered Crown Rifts, all your damage is +${UniqueMight.signetRiftPct(it)}%." },
  ),
  // ---- Session 67: the pinnacle Uniques of the Clockwork Belfry, the Summit and the Tier 10+ Rifts. ----
  SUNLANCE(
    "Lance of Daybreak", "Every 4th blow you land calls a sunlance down on the foe.",
    { "Every 4th blow you land calls a sunlance down on the foe: everything within 2 tiles of it takes ${UniqueMight.sunlancePct(it)}% of the blow. At most twice a second." },
  ),
  CLOCKWORK_SHADE(
    "Clockwork Shade", "Your movement skill leaves a shade behind that strikes a moment later.",
    { "Your movement skill leaves a shade where you stood. 0.8 seconds later it strikes every foe within 2.6 tiles for ${UniqueMight.shadePct(it)}% of a hit and, if it hits, takes 1 second off your movement skill's cooldown." },
  ),
  LAST_LIGHT(
    "The Last Light", "A blow that leaves you badly hurt wraps you in sunlight.",
    { "A blow that leaves you under 40% of your Max HP grants a shield worth ${UniqueMight.lastLightPct(it)}% of it for 5 seconds. At most once every 20 seconds." },
  ),
  // ---- Session 71: the pinnacle Unique of Act IV. ----
  SANCTUARY_DOME(
    "Sanctuary Dome", "Drinking from your Healing Flask raises a golden dome over you that turns blows aside.",
    { "Drinking from your Healing Flask raises a golden dome where you stand for 4 seconds. Inside it you take ${UniqueMight.domePct(it)}% less damage and mend ${UniqueMight.domeHealPct(it)}% of your Max HP over its span." },
  ),
  ;

  /** What it does on an item of [itemLevel]: the Session 56 powers say their numbers at that level. */
  fun describe(itemLevel: Int): String = scaled?.invoke(itemLevel) ?: description
}

/**
 * Session 56: how strong each chase power is at an item level. Every one grows across its Unique's whole window and stops at its ends. Session 67: Act II's
 * reach their second number at iLvl 30, as they always did, and go on growing at [LATE_PACE] of that pace up to iLvl 40, then [STARFALL_PACE] up to 50.
 */
object UniqueMight {
  const val LATE_PACE = 0.5f
  /** Session 69: and from iLvl 40, Act III's pinnacle ones' second number, to 50. */
  const val STARFALL_PACE = 0.25f

  private fun ramp(level: Int, window: IntRange, from: Float, to: Float): Int {
    val top = LootGenerator.SUMMIT_ITEM_LEVEL
    val knee = if (window.first < LootGenerator.VESPERA_ITEM_LEVEL) LootGenerator.VESPERA_ITEM_LEVEL else top
    val at = level.coerceIn(window)
    if (window.first > top) return (from + (to - from) * (at - window.first) / (window.last - window.first)).roundToInt() // Session 71: a window of its own past the last knee
    val steps = minOf(at, knee) - window.first + LATE_PACE * (minOf(at, top) - knee).coerceAtLeast(0) + STARFALL_PACE * (at - top).coerceAtLeast(0)
    return (from + (to - from) * steps / (knee - window.first)).roundToInt()
  }

  fun shockwavePct(level: Int): Int = ramp(level, ChaseUnique.GEODE_BREAKER_MAUL.window, 40f, 56f)
  fun venomPct(level: Int): Int = ramp(level, ChaseUnique.VENOM_SPIRE_STAFF.window, 9f, 15f)
  fun manaOnKill(level: Int): Int = ramp(level, ChaseUnique.VENOM_SPIRE_STAFF.window, 6f, 12f)
  fun sporeHealPct(level: Int): Int = ramp(level, ChaseUnique.CHITIN_AEGIS.window, 3f, 6f)
  fun snareHastePct(level: Int): Int = ramp(level, ChaseUnique.STRIDER_BOOTS.window, 20f, 36f)
  fun lanternSearPct(level: Int): Int = ramp(level, ChaseUnique.SUN_LANTERN.window, 24f, 40f)
  fun lanternAuraPct(level: Int): Int = ramp(level, ChaseUnique.SUN_LANTERN.window, 25f, 41f)
  fun lanternQuantityPct(level: Int): Int = ramp(level, ChaseUnique.SUN_LANTERN.window, 6f, 10f)
  fun signetCritPct(level: Int): Int = ramp(level, ChaseUnique.CROWN_SIGNET.window, 20f, 35f)
  fun signetRiftPct(level: Int): Int = ramp(level, ChaseUnique.CROWN_SIGNET.window, 10f, 20f)
  fun sunlancePct(level: Int): Int = ramp(level, ChaseUnique.DAYBREAK_STAFF.window, 90f, 120f)
  fun shadePct(level: Int): Int = ramp(level, ChaseUnique.MIDNIGHT_ESCAPEMENT.window, 180f, 230f)
  fun lastLightPct(level: Int): Int = ramp(level, ChaseUnique.DAWNPLATE.window, 25f, 35f)
  fun domePct(level: Int): Int = ramp(level, ChaseUnique.ASTRAL_CROWN.window, 26f, 32f)
  fun domeHealPct(level: Int): Int = ramp(level, ChaseUnique.ASTRAL_CROWN.window, 10f, 14f)
}

/** Session 56: whose spoils a Unique can be likelier in. */
enum class UniqueSource { KRAG, VESPERA, RIFT, CORVUS, SOLARIUS, AURELION }

/**
 * Session 56: every named Unique ([RelicLegend], [ParodyRelic], [ChaseUnique]) in one drop table ([UniqueItems]). It drops only at item
 * levels inside its [window], so the early ones never crowd the deep caverns and Rifts; its base's stats and its affix lines are rolled for the item level it drops at.
 */
sealed interface UniqueItem {
  val displayName: String
  val minItemLevel: Int
  val maxItemLevel: Int
  val power: UniquePower
  /** The slots it is made for (empty = any). */
  val slots: Set<Slot>
  /** Its share of the Unique drops at a level where it can drop at all, before [boostedBy]. */
  val weight: Int
  /** The sources that favour it, [UniqueItems.BOOST] times. */
  val boostedBy: Set<UniqueSource> get() = emptySet()
  /** Only Shattered Crown Rifts drop it. */
  val riftOnly: Boolean get() = false
  val flavor: String get() = ""
  /** Its fixed affix lines, in order, or empty for five random ones. */
  val lines: List<AffixType> get() = emptyList()
  val window: IntRange get() = minItemLevel..maxItemLevel
  fun fits(slot: Slot): Boolean = slots.isEmpty() || slot in slots
}

object UniqueItems {
  /** From this item level the deep Uniques drop, and Act I's no longer do. */
  const val DEEP_LEVEL = 22
  const val BOOST = 5
  val ALL: List<UniqueItem> = RelicLegend.entries + ParodyRelic.entries + ChaseUnique.entries
  private val byName = ALL.associateBy { it.displayName }

  fun of(item: Item): UniqueItem? = if (item.rarity == Rarity.RELIC) byName[item.name] else null

  /** What can drop at [itemLevel] (for [slot], if given) out of [source]'s spoils. */
  fun eligible(itemLevel: Int, slot: Slot? = null, source: UniqueSource? = null): List<UniqueItem> =
    ALL.filter { itemLevel in it.window && (slot == null || it.fits(slot)) && (!it.riftOnly || source == UniqueSource.RIFT) }

  fun weightOf(u: UniqueItem, source: UniqueSource?): Int = if (source != null && source in u.boostedBy) u.weight * BOOST else u.weight

  fun pick(pool: List<UniqueItem>, source: UniqueSource?, random: Random): UniqueItem {
    var r = random.nextInt(pool.sumOf { weightOf(it, source) })
    for (u in pool) {
      r -= weightOf(u, source)
      if (r < 0) return u
    }
    return pool.last()
  }

  /**
   * The item level of a Unique rolled at [itemLevel] in a place whose own ceiling is [areaLevel]: a deep place's Uniques are never under
   * [DEEP_LEVEL], so a low roll there can't bring back one of Act I's. Session 67: they keep the level they
   * roll at up to iLvl 50 (Session 67: 40; before: 30).
   */
  fun levelIn(itemLevel: Int, areaLevel: Int): Int = (if (areaLevel >= DEEP_LEVEL) maxOf(itemLevel, DEEP_LEVEL) else itemLevel).coerceAtMost(LootGenerator.STARFALL_ITEM_LEVEL)
}

/**
 * Session 56: the chase Uniques of Act II and the deep Rifts (Session 67: and Act III's three), each on a base of its own ([LootGenerator.UNIQUE_BASES]) with fixed lines (boosted like a
 * [ParodyRelic]'s). Identified by [displayName], which is the saved item name: never rename one.
 */
enum class ChaseUnique(
  override val displayName: String, val slot: Slot, val baseName: String, override val lines: List<AffixType>,
  override val minItemLevel: Int, override val power: UniquePower, override val flavor: String,
  override val boostedBy: Set<UniqueSource> = emptySet(), override val riftOnly: Boolean = false,
) : UniqueItem {
  GEODE_BREAKER_MAUL(
    "Krag's Geode-Breaker Maul", Slot.MAIN_HAND, "Geode Great-Maul", listOf(AffixType.FLAT_DAMAGE, AffixType.CRIT_CHANCE, AffixType.SKILL_DAMAGE, AffixType.MAX_HP),
    22, UniquePower.GEODE_SHOCKWAVE, "\"He called it a pebble. The mountain called it a warning.\"", setOf(UniqueSource.KRAG, UniqueSource.RIFT),
  ),
  VENOM_SPIRE_STAFF(
    "Vespera's Venom-Spire Staff", Slot.MAIN_HAND, "Venom-Spire", listOf(AffixType.SKILL_DAMAGE, AffixType.CAST_SPEED, AffixType.CRIT_CHANCE, AffixType.MAX_MANA),
    24, UniquePower.LUMINOUS_VENOM, "\"It still glows for her, a little, when nobody is looking.\"", setOf(UniqueSource.VESPERA, UniqueSource.RIFT),
  ),
  CHITIN_AEGIS(
    "Glow-Queen's Chitin Aegis", Slot.OFF_HAND, "Chitin Aegis", listOf(AffixType.ARMOUR, AffixType.MAX_HP, AffixType.DAMAGE_REDUCTION, AffixType.LIFE_ON_HIT),
    24, UniquePower.SPORE_PULSE, "\"Shed, not surrendered.\"", setOf(UniqueSource.VESPERA, UniqueSource.RIFT),
  ),
  STRIDER_BOOTS(
    "Void-Root Strider Boots", Slot.BOOTS, "Void-Root Striders", listOf(AffixType.MOVE_SPEED, AffixType.MAX_HP, AffixType.ARMOUR, AffixType.COOLDOWN_REDUCTION),
    22, UniquePower.VOID_SNARE, "\"The roots remember every step, and hold on to the ones behind you.\"",
  ),
  SUN_LANTERN(
    "Oakhaven Sun-Lantern Relic", Slot.OFF_HAND, "Sun-Lantern", listOf(AffixType.SKILL_DAMAGE, AffixType.MAX_MANA, AffixType.TREASURE_FIND, AffixType.MAX_HP),
    22, UniquePower.SUN_LANTERN, "\"Lit from the Watch's first hearth. It has never once gone out.\"",
  ),
  CROWN_SIGNET(
    "Crown-Shatterer's Signet", Slot.RING, "Shatterer's Signet", listOf(AffixType.SKILL_DAMAGE, AffixType.CRIT_CHANCE, AffixType.FLAT_DAMAGE, AffixType.MAX_HP),
    25, UniquePower.CROWN_SHATTER, "\"Whoever broke the Crown kept the best piece.\"", setOf(UniqueSource.RIFT), riftOnly = true,
  ),
  // ---- Session 67: the pinnacle Uniques. Each Act III boss favours his own; the Dawnplate falls only in Rifts of Tier 10 and up. ----
  DAYBREAK_STAFF(
    "Solarius's Daybreak Staff", Slot.MAIN_HAND, "Daybreak Spire", listOf(AffixType.SPELL_POWER, AffixType.CAST_SPEED, AffixType.CRIT_CHANCE, AffixType.MAX_MANA),
    37, UniquePower.SUNLANCE, "\"He held the morning in it, and would not let it go.\"", setOf(UniqueSource.SOLARIUS),
  ),
  MIDNIGHT_ESCAPEMENT(
    "Corvus's Midnight Escapement", Slot.AMULET, "Midnight Escapement", listOf(AffixType.SKILL_DAMAGE, AffixType.CRIT_CHANCE, AffixType.COOLDOWN_REDUCTION, AffixType.MAX_HP),
    35, UniquePower.CLOCKWORK_SHADE, "\"It ticks a moment behind the world, and strikes just after you do.\"", setOf(UniqueSource.CORVUS),
  ),
  DAWNPLATE(
    "Dawnplate of the Last Light", Slot.CHEST, "Sunstone Cuirass", listOf(AffixType.MAX_HP, AffixType.ARMOUR, AffixType.DAMAGE_REDUCTION, AffixType.LIFE_ON_HIT),
    36, UniquePower.LAST_LIGHT, "\"Forged for the hour before morning, which is the longest one.\"", setOf(UniqueSource.RIFT), riftOnly = true,
  ),
  // ---- Session 71: Act IV's: Quest XV's reward, and what its Sovereign favours. ----
  ASTRAL_CROWN(
    "Aurelion's Astral Crown", Slot.HEAD, "Star-Crown", listOf(AffixType.SKILL_DAMAGE, AffixType.MAX_HP, AffixType.CRIT_CHANCE, AffixType.COOLDOWN_REDUCTION),
    48, UniquePower.SANCTUARY_DOME, "\"He wove every star there is, and wore the ones he liked.\"", setOf(UniqueSource.AURELION, UniqueSource.RIFT),
  ),
  ;

  override val maxItemLevel: Int get() = LootGenerator.STARFALL_ITEM_LEVEL
  override val slots: Set<Slot> get() = setOf(slot)
  override val weight: Int get() = 10

  companion object {
    private val byName = entries.associateBy { it.displayName }
    fun of(item: Item): ChaseUnique? = if (item.rarity == Rarity.RELIC) byName[item.name] else null
  }
}

/**
 * Session 38: the named Relics. Each has its own [power], the item levels it drops at (Session 56: [minItemLevel]..[maxItemLevel]) and the [slots] it is made
 * for (empty = any). [MARMALADES_LAST_STAND] fits every slot from iLvl 1. Act I's end by iLvl 21; [THOUSAND_THORNS] and [CROWN_OF_THE_HOLLOW_OAK]
 * belong to its last stretch and grow on through the endgame. Identified by
 * [displayName], which is the saved item name: never rename one. Relics from older saves gain their legend's power by that name.
 */
enum class RelicLegend(
  override val displayName: String, override val minItemLevel: Int, override val maxItemLevel: Int, override val power: UniquePower, override val slots: Set<Slot> = emptySet(),
) : UniqueItem {
  MARMALADES_LAST_STAND("Marmalade's Last Stand", 1, 15, UniquePower.EXTRA_FLASK),
  ALDOUSS_OATH("Aldous's Oath", 4, 19, UniquePower.WIND_STRIDE),
  MOONWHISKER("Moonwhisker", 10, 21, UniquePower.EMBER_STEP, setOf(Slot.BOOTS, Slot.CHEST, Slot.RING, Slot.AMULET)),
  SUNPAW_RELIQUARY("Sunpaw Reliquary", 12, 19, UniquePower.FLASK_RECHARGE, setOf(Slot.OFF_HAND, Slot.RING, Slot.AMULET)),
  OLD_BURROW_KING("The Old Burrow King", 13, 21, UniquePower.FLASK_RECHARGE, setOf(Slot.HEAD, Slot.CHEST)),
  GRIMFANGS_BANE("Grimfang's Bane", 14, 21, UniquePower.TWIN_VOLLEY, setOf(Slot.MAIN_HAND, Slot.RING, Slot.AMULET)),
  THOUSAND_THORNS("The Thousand Thorns", 17, LootGenerator.STARFALL_ITEM_LEVEL, UniquePower.ATTACKS_PIERCE, setOf(Slot.MAIN_HAND, Slot.OFF_HAND)),
  CROWN_OF_THE_HOLLOW_OAK("Crown of the Hollow Oak", 18, LootGenerator.STARFALL_ITEM_LEVEL, UniquePower.ATTACKS_PIERCE, setOf(Slot.HEAD)),
  // Session 75: the gaps in the table: no chest or amulet of this kind fell between iLvl 22 and 35, and nothing new between 37 and 48.
  HEARTH_WARDENS_MANTLE("The Hearth-Warden's Mantle", 22, 38, UniquePower.FLASK_RECHARGE, setOf(Slot.CHEST)),
  LANTERN_KEEPERS_PROMISE("The Lantern-Keeper's Promise", 22, 37, UniquePower.WIND_STRIDE, setOf(Slot.AMULET)),
  STARFARERS_COAT("The Starfarer's Coat", 39, LootGenerator.STARFALL_ITEM_LEVEL, UniquePower.WIND_STRIDE, setOf(Slot.CHEST)),
  FALLING_STARS_TAIL("The Falling Star's Tail", 42, LootGenerator.STARFALL_ITEM_LEVEL, UniquePower.TWIN_VOLLEY, setOf(Slot.MAIN_HAND, Slot.RING)),
  ;

  override val weight: Int get() = 10

  companion object {
    private val byName = entries.associateBy { it.displayName }
    fun of(item: Item): RelicLegend? = if (item.rarity == Rarity.RELIC) byName[item.name] else null
  }
}
