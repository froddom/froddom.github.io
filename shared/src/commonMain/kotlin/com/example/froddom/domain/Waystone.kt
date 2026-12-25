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
 *
 * Session 29: the regions tripled in size, so each stone stands midway along the main road, and Briar Hollow has one again
 * (under a new name, so a pre-Session-5 save's `BRIAR_HOLLOW` entry still drops out).
 */
enum class Waystone(val displayName: String, val region: String) {
  OAKHAVEN("Oakhaven Watch", "Town square, by the Elder's braziers"),
  SUNKEN_ABBEY("Sunken Abbey Crypts", "The old cloister court, midway to Graveknell's hold"),
  COPPERMILL_FOUNDRY("The Coppermill Foundry", "The gear court, midway to the Overseer's Vault"),
  KINGS_HIGHROAD("King's Blighted Highroad", "The milestone glade, midway to the Hedge-Maze Keep"),
  /** Session 13: the Abbey Causeway's stone, keyed to the First Waystone Key (attuned once Grimfang falls). */
  ABBEY_CAUSEWAY("The Abbey Causeway", "The pilgrims' landing, west end of the Causeway"),
  /** Session 29: the Hollow is big enough for a stone of its own, midway to Old Thornhide. */
  BRIAR_CROSSING("Briar Hollow", "The wanderers' glade, midway to the Bogwater Fen"),
  /** Session 45: Act II's sanctuary, Deepdelve Lantern-Hold, below Vane's Court (attuned on arrival down the Descent Stair). */
  DEEPDELVE("Deepdelve Lantern-Hold", "The lantern-lit cavern hall below Vane's Court"),
  /** Session 49: a stone at the mouth of each Act II region. */
  FUNGAL_WILDS("The Fungal Wilds", "The tunnel mouth, where Pip's road begins"),
  CRYSTAL_GALLERIES("The Crystal Galleries", "The tunnel mouth, west of Krag's hall"),
  SUNKEN_MYCELIUM("The Sunken Mycelium", "The dry landing above the drowned aqueduct"),
  HOLLOW_THRONE("The Hollow Throne", "The threshold of Vespera's antechamber"),
  /** Session 52: between those two on the way down (appended: ordinals are the stones' NPC ids). */
  PETRIFIED_VAULTS("The Petrified Root-Vaults", "The stone landing past the drained canal"),
  /** Session 60: Act III's first stone, attuned the moment the Sunstone Lift sets a hero down. */
  SUNSTONE_APPROACH("The Sunstone Approach", "The Hearth Outpost, at the head of the Sunstone Lift"),
  /** Session 61: at the foot of the bell-tower, attuned on passing the belfry gate. */
  CLOCKWORK_BELFRY("The Clockwork Belfry", "The foot of the bell-tower, behind the Watchtower"),
  /** Session 65: at the head of the Belfry's last stair, attuned on arrival. */
  SPIRE_SUMMIT("The Sunstone Spire Summit", "The first terrace above the Great Bell"),
  /** Session 69: Act IV's first stone, attuned the moment the Starlight Lift sets a hero down. */
  STARFALL_SANCTUM("The Starfall Sanctum", "The Astronomer's Lee, at the end of the Astral Bridge"),
  /** Session 70: past the Star-Road arch, attuned on arrival. */
  ASTRAL_CAUSEWAY("The Astral Causeway", "The Starlight Sanctuary, past the Star-Road arch"),
  /** Session 71: past the Star-Gate, attuned on arrival. */
  STAR_CROWN("The Star-Crown Observatory", "The Firmament Porch, past the Star-Gate"),
  /** Session 79: the mid-Act chapters of Acts II and III (appended: [tab] and [MENU_ORDER] put them in their places), attuned on arrival. */
  RUNESAW_HALLS("The Runesaw Halls", "The mill's landing, behind Krag's gate"),
  GILDED_MEWS("The Gilded Mews", "The falconers' loft, above the Great Bell"),
  ;

  companion object {
    val DEFAULT: Set<Waystone> = setOf(OAKHAVEN)

    /**
     * Session 17: the order the waystone menu lists the stones, following the campaign (town, then each
     * region as it opens). The enum order stays as it was: ordinals are the waystone NPCs' ids.
     */
    val MENU_ORDER: List<Waystone> = listOf(OAKHAVEN, BRIAR_CROSSING, ABBEY_CAUSEWAY, SUNKEN_ABBEY, COPPERMILL_FOUNDRY, KINGS_HIGHROAD, DEEPDELVE, FUNGAL_WILDS, CRYSTAL_GALLERIES, RUNESAW_HALLS, SUNKEN_MYCELIUM, PETRIFIED_VAULTS, HOLLOW_THRONE, SUNSTONE_APPROACH, CLOCKWORK_BELFRY, GILDED_MEWS, SPIRE_SUMMIT, STARFALL_SANCTUM, ASTRAL_CAUSEWAY, STAR_CROWN)

    /** Session 49: which Act's tab of the menu lists [w]. */
    fun tab(w: Waystone): ActTab = when {
      w == RUNESAW_HALLS -> ActTab.ACT_II
      w == GILDED_MEWS -> ActTab.ACT_III
      w.ordinal >= STARFALL_SANCTUM.ordinal -> ActTab.ACT_IV
      w.ordinal >= SUNSTONE_APPROACH.ordinal -> ActTab.ACT_III
      w.ordinal >= DEEPDELVE.ordinal -> ActTab.ACT_II
      else -> ActTab.ACT_I
    }

    /** Session 60: the safe hub's stone of [tab]'s Act: where a hero saved anywhere in that Act wakes up again. */
    fun hub(tab: ActTab): Waystone = when (tab) {
      ActTab.ACT_II -> DEEPDELVE
      ActTab.ACT_III -> SUNSTONE_APPROACH
      ActTab.ACT_IV -> STARFALL_SANCTUM
      ActTab.ACT_I, ActTab.DEV -> OAKHAVEN
    }

    /** Session 49: the stones listed under [tab], in campaign order (none under the tester's Dev tab: it holds the Proving Ground). */
    fun inTab(tab: ActTab): List<Waystone> = MENU_ORDER.filter { tab(it) == tab }

    /** Session 17: the creature-level band of [w]'s region (null for Oakhaven and Deepdelve, safe towns). */
    fun levels(w: Waystone): IntRange? = when (w) {
      OAKHAVEN -> null
      BRIAR_CROSSING -> ActPacing.ACT_I
      ABBEY_CAUSEWAY -> ActPacing.CAUSEWAY
      SUNKEN_ABBEY -> ActPacing.ACT_II
      COPPERMILL_FOUNDRY -> ActPacing.ACT_III
      KINGS_HIGHROAD -> ActPacing.ACT_IV
      DEEPDELVE -> null
      FUNGAL_WILDS -> ActPacing.ACT_V_LANTERN
      CRYSTAL_GALLERIES -> ActPacing.ACT_V_GALLERIES
      RUNESAW_HALLS -> ActPacing.ACT_V_HALLS
      SUNKEN_MYCELIUM -> ActPacing.ACT_V_MYCELIUM
      PETRIFIED_VAULTS -> ActPacing.ACT_V_VAULTS
      HOLLOW_THRONE -> ActPacing.ACT_V_THRONE
      SUNSTONE_APPROACH -> ActPacing.ACT_VI_APPROACH
      CLOCKWORK_BELFRY -> ActPacing.ACT_VI_BELFRY
      GILDED_MEWS -> ActPacing.ACT_VI_MEWS
      SPIRE_SUMMIT -> ActPacing.ACT_VI_SUMMIT
      STARFALL_SANCTUM -> ActPacing.ACT_VII_SANCTUM
      ASTRAL_CAUSEWAY -> ActPacing.ACT_VII_CAUSEWAY
      STAR_CROWN -> ActPacing.ACT_VII_OBSERVATORY
    }

    /** Session 30: which quest of "Act I: The Oakhaven March" [w]'s region belongs to (null for Oakhaven). */
    fun quest(w: Waystone): String? = when (w) {
      OAKHAVEN -> null
      BRIAR_CROSSING -> StoryAct.I.numeral
      ABBEY_CAUSEWAY -> "Road to ${StoryAct.II.numeral}"
      SUNKEN_ABBEY -> StoryAct.II.numeral
      COPPERMILL_FOUNDRY -> StoryAct.III.numeral
      KINGS_HIGHROAD -> StoryAct.IV.numeral
      DEEPDELVE -> Act2State.ACT_NUMERAL
      FUNGAL_WILDS -> Act2State.LANTERN_NUMERAL
      CRYSTAL_GALLERIES -> Act2State.GALLERIES_NUMERAL
      RUNESAW_HALLS -> Act2State.HALLS_NUMERAL
      SUNKEN_MYCELIUM -> Act2State.MYCELIUM_NUMERAL
      PETRIFIED_VAULTS -> Act2State.VAULTS_NUMERAL
      HOLLOW_THRONE -> Act2State.THRONE_NUMERAL
      SUNSTONE_APPROACH -> Act3State.ASCENT_NUMERAL
      CLOCKWORK_BELFRY -> Act3State.CHIME_NUMERAL
      GILDED_MEWS -> Act3State.MEWS_NUMERAL
      SPIRE_SUMMIT -> Act3State.CROWN_NUMERAL
      STARFALL_SANCTUM -> Act4State.FRAGMENTS_NUMERAL
      ASTRAL_CAUSEWAY -> Act4State.WARDEN_NUMERAL
      STAR_CROWN -> Act4State.CROWN_NUMERAL
    }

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
      to == DEEPDELVE && !hero.act2.descentOpen -> "Deepdelve's waystone lies at the foot of a stair no one has found yet."
      else -> null
    }
  }
}

/**
 * Session 17: what the waystone's Reset Region strip can reset, in campaign order. The Abbey Causeway is
 * Act I ([HuntRegion.BRIAR_HOLLOW]) for story and hunts, but resets on its own button, apart from Briar Hollow.
 */
enum class ResetArea(val shortName: String, val areaName: String, val huntRegion: HuntRegion?, val tab: ActTab = ActTab.ACT_I) {
  BRIAR("Briar", "Briar Hollow", HuntRegion.BRIAR_HOLLOW),
  CAUSEWAY("Causeway", "The Abbey Causeway", HuntRegion.BRIAR_HOLLOW),
  ABBEY("Abbey", "Sunken Abbey Crypts", HuntRegion.SUNKEN_ABBEY),
  FOUNDRY("Foundry", "The Coppermill Foundry", HuntRegion.COPPERMILL),
  HIGHROAD("Highroad", "King's Blighted Highroad", HuntRegion.HIGHROAD),
  // Session 51: Act II's combat regions (Deepdelve Lantern-Hold, like Oakhaven, is a safe hub and has nothing to reset).
  WILDS("Wilds", "The Fungal Wilds", null, ActTab.ACT_II),
  GALLERIES("Galleries", "The Crystal Galleries", null, ActTab.ACT_II),
  HALLS("Halls", "The Runesaw Halls", null, ActTab.ACT_II), // Session 79
  MYCELIUM("Mycelium", "The Sunken Mycelium", null, ActTab.ACT_II),
  VAULTS("Vaults", "The Petrified Root-Vaults", null, ActTab.ACT_II), // Session 52
  THRONE("Throne", "The Hollow Throne", null, ActTab.ACT_II),
  // Session 60: Act III. The Hearth Outpost stands inside it, but nothing lives there.
  APPROACH("Approach", "The Sunstone Approach", null, ActTab.ACT_III),
  BELFRY("Belfry", "The Clockwork Belfry", null, ActTab.ACT_III), // Session 61
  MEWS("Mews", "The Gilded Mews", null, ActTab.ACT_III), // Session 79
  SUMMIT("Summit", "The Sunstone Spire Summit", null, ActTab.ACT_III), // Session 65
  SANCTUM("Sanctum", "The Starfall Sanctum", null, ActTab.ACT_IV), // Session 69
  STAR_ROAD("Star-Road", "The Astral Causeway", null, ActTab.ACT_IV), // Session 70
  OBSERVATORY("Star-Crown", "The Star-Crown Observatory", null, ActTab.ACT_IV), // Session 71
  ;

  companion object {
    /** The main area of a hunt region (Briar Hollow for Act I). */
    fun of(region: HuntRegion): ResetArea = entries.first { it.huntRegion == region }

    /** Session 51: the regions the waystone's strip offers under [tab]. */
    fun inTab(tab: ActTab): List<ResetArea> = entries.filter { it.tab == tab }
  }
}
