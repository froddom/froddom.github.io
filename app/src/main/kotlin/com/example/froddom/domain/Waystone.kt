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
 *
 * Session 8: each region's stone moved deep into its map, beside the forward hall before the Boss Lair,
 * so reaching and attuning it is an accomplishment (the enum names, and attunements, are unchanged).
 */
enum class Waystone(val displayName: String, val region: String) {
  OAKHAVEN("Oakhaven Watch", "Town square, by the Elder's lanterns"),
  SUNKEN_ABBEY("Sunken Abbey Crypts", "The Abbot's hall, by the Ossuary Sanctum"),
  COPPERMILL_FOUNDRY("The Coppermill Foundry", "The Foreman's gallery, by the Works"),
  KINGS_HIGHROAD("King's Blighted Highroad", "East causeway, before the Court approach"),
  /** Session 13: the Abbey Causeway's stone, keyed to the First Waystone Key (attuned once Grimfang falls). */
  ABBEY_CAUSEWAY("The Abbey Causeway", "The pilgrims' landing, west end of the Causeway"),
  ;

  companion object {
    val DEFAULT: Set<Waystone> = setOf(OAKHAVEN)

    fun decode(s: String?): Set<Waystone> =
      DEFAULT + s.orEmpty().split(",").mapNotNull { id -> entries.firstOrNull { it.name == id } }

    fun encode(set: Set<Waystone>): String = entries.filter { it in set }.joinToString(",") { it.name }

    /** Is [w] attuned for [hero]? The Causeway's stone answers the First Waystone Key without a visit (Session 13). */
    fun attuned(hero: HeroState, w: Waystone): Boolean = w in hero.waystones || (w == ABBEY_CAUSEWAY && hero.causewayUnlocked)

    /** Why the hero can't warp to [to] right now, or null if they can. */
    fun travelBlocker(hero: HeroState, to: Waystone): String? = when {
      to == ABBEY_CAUSEWAY && !hero.causewayUnlocked -> "The Causeway's waystone answers only the First Waystone Key: slay Grimfang."
      !attuned(hero, to) -> "${to.displayName}'s waystone is not attuned yet: find it first."
      to == SUNKEN_ABBEY && !hero.cryptUnlocked -> "The Abbey's waystone lies behind the sealed crypt door."
      to == COPPERMILL_FOUNDRY && !hero.foundryUnlocked -> "The Foundry's waystone hums behind a locked sluice-gate."
      to == KINGS_HIGHROAD && !hero.highroadUnlocked -> "The Highroad's waystone lies past a barred gate."
      else -> null
    }
  }
}
