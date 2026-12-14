package com.example.froddom.domain

/**
 * The Ancient Waystones: fast-travel stones. A stone is attuned (unlocked) the first time the hero
 * walks up to it; Oakhaven's is attuned from the start. Using any attuned stone warps the hero to
 * any other attuned one. Enum names are persisted in [HeroState.waystones].
 *
 * Session 5: stones stand only in Oakhaven Watch and at the entrance of each major region from the
 * Sunken Abbey on. Briar Hollow has none (it is a walk out of town), and Boss Lair exit stones are no
 * longer bound to the network: they send the hero home to Oakhaven. An old save's `BRIAR_HOLLOW`
 * entry is dropped on decode.
 */
enum class Waystone(val displayName: String, val region: String) {
  OAKHAVEN("Oakhaven Watch", "Town square, by the Elder's lanterns"),
  SUNKEN_ABBEY("Sunken Abbey Crypts", "Entrance hall, under the stairs"),
  COPPERMILL_FOUNDRY("The Coppermill Foundry", "Sluice yard, beside the slag channel"),
  KINGS_HIGHROAD("King's Blighted Highroad", "Broken toll-gate at the causeway's foot"),
  ;

  companion object {
    val DEFAULT: Set<Waystone> = setOf(OAKHAVEN)

    fun decode(s: String?): Set<Waystone> =
      DEFAULT + s.orEmpty().split(",").mapNotNull { id -> entries.firstOrNull { it.name == id } }

    fun encode(set: Set<Waystone>): String = entries.filter { it in set }.joinToString(",") { it.name }

    /** Why the hero can't warp to [to] right now, or null if they can. */
    fun travelBlocker(hero: HeroState, to: Waystone): String? = when {
      to !in hero.waystones -> "${to.displayName}'s waystone is not attuned yet: find it first."
      to == SUNKEN_ABBEY && !hero.cryptUnlocked -> "The Abbey's waystone lies behind the sealed crypt door."
      to == COPPERMILL_FOUNDRY && !hero.foundryUnlocked -> "The Foundry's waystone hums behind a locked sluice-gate."
      to == KINGS_HIGHROAD && !hero.highroadUnlocked -> "The Highroad's waystone lies past a barred gate."
      else -> null
    }
  }
}
