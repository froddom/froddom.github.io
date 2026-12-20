package com.example.froddom.domain

/**
 * Session 38: the rule-breaking powers only Unique (Relic) items carry. No affix, orb or Temper can give one. They act while the item is
 * worn ([HeroState.powers]), and two items with the same power count once.
 */
enum class UniquePower(val title: String, val description: String) {
  ATTACKS_PIERCE(
    "Attacks Pierce",
    "Your projectiles pierce every foe, +20% damage per foe passed through (up to +60%). Melee swings reach 30% further and wider.",
  ),
  EXTRA_FLASK("+1 Max Flask Charge", "Your Healing Flask holds 4 charges instead of 3."),
  FLASK_RECHARGE("Passive Flask Recharge", "In combat, your Healing Flask regains 1 charge every 8 seconds."),
  TWIN_VOLLEY("Twin Volley", "Every 3rd basic attack looses a second bolt or, in melee, a piercing shockwave."),
  EMBER_STEP("Ember-Step", "Your movement skill leaves a trail of embers that burns foes for 3 seconds."),
  WIND_STRIDE("Wind-Stride", "Your movement skill grants 2 seconds of Haste: +30% movement, attack and cast speed."),
}

/**
 * Session 38: the named Relics. Each has its own [power], the lowest item level it drops at ([minItemLevel]) and the [slots] it is made
 * for (empty = any). [MARMALADES_LAST_STAND] fits every slot from iLvl 1, so any Relic roll always finds a legend. Identified by
 * [displayName], which is the saved item name: never rename one. Relics from older saves gain their legend's power by that name.
 */
enum class RelicLegend(val displayName: String, val minItemLevel: Int, val power: UniquePower, val slots: Set<Slot> = emptySet()) {
  MARMALADES_LAST_STAND("Marmalade's Last Stand", 1, UniquePower.EXTRA_FLASK),
  ALDOUSS_OATH("Aldous's Oath", 4, UniquePower.WIND_STRIDE),
  MOONWHISKER("Moonwhisker", 10, UniquePower.EMBER_STEP, setOf(Slot.BOOTS, Slot.CHEST, Slot.RING, Slot.AMULET)),
  SUNPAW_RELIQUARY("Sunpaw Reliquary", 12, UniquePower.FLASK_RECHARGE, setOf(Slot.OFF_HAND, Slot.RING, Slot.AMULET)),
  OLD_BURROW_KING("The Old Burrow King", 13, UniquePower.FLASK_RECHARGE, setOf(Slot.HEAD, Slot.CHEST)),
  GRIMFANGS_BANE("Grimfang's Bane", 14, UniquePower.TWIN_VOLLEY, setOf(Slot.MAIN_HAND, Slot.RING, Slot.AMULET)),
  THOUSAND_THORNS("The Thousand Thorns", 17, UniquePower.ATTACKS_PIERCE, setOf(Slot.MAIN_HAND, Slot.OFF_HAND)),
  CROWN_OF_THE_HOLLOW_OAK("Crown of the Hollow Oak", 18, UniquePower.ATTACKS_PIERCE, setOf(Slot.HEAD)),
  ;

  companion object {
    private val byName = entries.associateBy { it.displayName }
    fun of(item: Item): RelicLegend? = if (item.rarity == Rarity.RELIC) byName[item.name] else null

    /** The legends a Relic for [slot] at [itemLevel] can be (never empty from iLvl 1). */
    fun eligible(slot: Slot, itemLevel: Int): List<RelicLegend> =
      entries.filter { itemLevel >= it.minItemLevel && (it.slots.isEmpty() || slot in it.slots) }
  }
}
