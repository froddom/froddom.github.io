package com.example.froddom.engine

import com.example.froddom.domain.HeroState
import com.example.froddom.domain.SideObjective
import com.example.froddom.domain.SideQuest

/** The Bestiary's chapters, in page order. */
enum class BestiaryChapter(val title: String) {
  WANDERERS("Woodland Wanderers"),
  BRIAR("Briar Hollow"),
  CAUSEWAY("The Abbey Causeway"),
  ABBEY("Sunken Abbey"),
  FOUNDRY("Coppermill Foundry"),
  HIGHROAD("King's Highroad"),
  /** Session 45: Act II's caverns below Vane's Court. */
  DEPTHS("The Glow-Root Depths"),
  /** Session 60: Act III's citadel. */
  SPIRE("The Sunstone Spire"),
  /** Session 69: Act IV's observatory. */
  STARFALL("The Starfall Sanctum"),
  /** Session 70: and the road beyond it (its garrison's pages are the Sanctum's). */
  STAR_ROAD("The Astral Causeway"),
  /** Session 71: and its end. */
  STAR_CROWN("The Star-Crown Observatory"),
}

/** What an entry is, for its badge. */
enum class BestiaryKind(val label: String) { CREATURE("Creature"), WARDEN("Wing Warden"), GATEKEEPER("Gatekeeper"), BOSS("Boss"), WANDERER("Woodland Wanderer") }

/** One page of the Bestiary: [type], the [chapter] it is in, what it alone gives up ([drop]) and a lore note. */
class BestiaryEntry(val type: EnemyType, val chapter: BestiaryChapter, val drop: String, val lore: String) {
  val kind: BestiaryKind get() = when {
    type.isWanderer -> BestiaryKind.WANDERER
    type.isBoss -> BestiaryKind.BOSS
    type.isWarden -> BestiaryKind.WARDEN
    type.miniBoss -> BestiaryKind.GATEKEEPER
    else -> BestiaryKind.CREATURE
  }
  /** Where it is met (a boss: its lair). */
  val region: String get() = (Lair.entries.firstOrNull { it.bossType == type }?.zone ?: type.zone).displayName
}

/**
 * Session 35: the illustrated Bestiary & Trophy Codex of the Journal. Every creature, Wing Warden, boss and Woodland Wanderer has a page, blank until
 * this hero first defeats one. Nothing new is saved for it: the pages and counts read the hero's lifetime
 * [com.example.froddom.domain.QuestLedger], so a hero from before Session 35 finds everything they have slain already inked in.
 * Summons (Grimfang's Thornrats, the Shadows of Vane) are never counted and have no page of their own.
 */
object Bestiary {
  const val UNKNOWN = "???"

  val entries: List<BestiaryEntry> = listOf(
    wanderer(
      EnemyType.GILDED_NIFFLER_MOLE,
      "He can smell a dropped copper through six feet of clay, and has never once given it back. Old moles say his sack has no bottom, only a very patient middle.",
    ),
    wanderer(
      EnemyType.LUNAR_SILKMOTH,
      "When the Abbey still rang its bells she came to the rose window on the first frost of the year. The bells are drowned, but she keeps the appointment.",
    ),
    wanderer(
      EnemyType.CLOCKWORK_RELIC_SCARAB,
      "No maker's mark, no key that fits. Garrick's grandfather swore it wound itself, and that it ran backwards whenever somebody told a lie.",
    ),
    wanderer(
      EnemyType.MOSS_STAG_BEETLE,
      "The road was laid around him, not the other way about. Carters used to leave a crust on his back for luck; a small orchard has come of it.",
    ),

    creature(EnemyType.BRIAR_RAT, BestiaryChapter.BRIAR, "One thornrat is a nuisance, two are a quarrel, and nine will have the supper off your table and the table after it."),
    creature(EnemyType.BRIAR_TOAD, BestiaryChapter.BRIAR, "Keep upwind. The spittoads of the fen can put out a lantern at twenty paces, and they do so love a lantern."),
    creature(EnemyType.BRIAR_BOAR, BestiaryChapter.BRIAR, "All shoulder and bad temper. He lowers his head a moment before he comes: step aside then, and not before."),
    warden(EnemyType.THORNHIDE_WARDEN, BestiaryChapter.BRIAR, "Thornhide kept the fen gate in better days. He keeps it still, though he has forgotten who he was keeping out."),
    boss(
      EnemyType.GRIMFANG, BestiaryChapter.BRIAR, "Vane's orders and the first Waystone Key",
      "A stoat of good family, they say, until he drank from the black spring. Now the briars grow the way he looks.",
    ),

    creature(EnemyType.FEN_LURKER, BestiaryChapter.CAUSEWAY, "It waits beneath the duckweed with only its whiskers showing. Count the reeds as you cross; if there is one too many, run."),
    creature(EnemyType.BOG_SPITTER, BestiaryChapter.CAUSEWAY, "Fatter than its Briar cousins, and prouder. The croaking at dusk is boasting, every word of it."),
    creature(EnemyType.RUIN_TUSKER, BestiaryChapter.CAUSEWAY, "Roots for acorns among the fallen arches, and takes every pilgrim for a rival."),
    creature(EnemyType.INQUISITION_SENTRY, BestiaryChapter.CAUSEWAY, "Posted on the bridge's corner stone with orders to let nobody linger. They linger there themselves, in all weathers, out of spite."),
    BestiaryEntry(
      EnemyType.GATEKEEPER_VESPER, BestiaryChapter.CAUSEWAY, "The way through the Abbey postern",
      "Vesper was told to admit nobody after evensong. Evensong was a hundred years ago, and the order was never taken back.",
    ),

    creature(EnemyType.ABBEY_RAT_KNIGHT, BestiaryChapter.ABBEY, "They swore to guard the founder's tomb, then sold the candlesticks. The oath has been making them pay ever since."),
    creature(EnemyType.CANDLE_WRAITH, BestiaryChapter.ABBEY, "The last brothers would not leave the choir when the water rose. Their lights are still lit, and they still cannot abide talking."),
    creature(EnemyType.STONE_GARGOYLE, BestiaryChapter.ABBEY, "Carved to frighten evil from the roof. With the roof gone it has had to come down and look for evil on foot."),
    warden(EnemyType.GRAVEKNELL_WARDEN, BestiaryChapter.ABBEY, "The sexton dug every grave in the cloister and knows there is one too few. He has been looking at you rather carefully."),
    boss(
      EnemyType.ABBOT_HOLLOWBONE, BestiaryChapter.ABBEY, "A Cursed Crown Shard",
      "He prayed for the Abbey to last forever and was not particular about who answered. It has lasted. So, alas, has he.",
    ),

    creature(EnemyType.CLOCKWORK_SAPPER, BestiaryChapter.FOUNDRY, "Wound each morning by a hand that is no longer there. Mind the ticking, and mind it more when it stops."),
    creature(EnemyType.CINDER_ELEMENTAL, BestiaryChapter.FOUNDRY, "A furnace left untended will start to have ideas of its own. This is one of them."),
    creature(EnemyType.BRASS_AUTOMATON, BestiaryChapter.FOUNDRY, "Stands so still that sparrows nest in it. The sparrows are the only ones it has never struck."),
    warden(EnemyType.COGSWORTH_WARDEN, BestiaryChapter.FOUNDRY, "Forty years an overseer and never a minute late. He docked his own pay for the hour it took him to die."),
    boss(
      EnemyType.FOREMAN_IRONWHISKER, BestiaryChapter.FOUNDRY, "A Cursed Crown Shard",
      "He promised the Coppermill would never be idle. The mill kept his promise, and then it kept him.",
    ),

    creature(EnemyType.HEDGE_KNIGHT, BestiaryChapter.HIGHROAD, "The hedge grew through the armour, or the armour closed about the hedge. Either way it salutes before it swings."),
    creature(EnemyType.OWL_MAGUS, BestiaryChapter.HIGHROAD, "Read one book too many in the Inquisitor's library, and it read back."),
    creature(EnemyType.DREAD_BADGER, BestiaryChapter.HIGHROAD, "There is an honest badger somewhere under all that blight. Garrick will not have them spoken of at the forge."),
    warden(EnemyType.BRIARMAW_WARDEN, BestiaryChapter.HIGHROAD, "The castellan planted the maze to keep the war out. It did. He has never found the way out to hear who won."),
    boss(
      EnemyType.INQUISITOR_VANE, BestiaryChapter.HIGHROAD, "The last Cursed Crown Shard",
      "It was Vane who broke the Sun-Seed Crown, so that a king with no heart might wear the pieces. He calls it justice. They always do.",
    ),

    creature(EnemyType.CAVE_NEWT, BestiaryChapter.DEPTHS, "Never meets you head-on. It slips to your flank, counts to three on its toes, and comes in spear-first from the side you were not watching."),
    creature(EnemyType.SPORE_BAT, BestiaryChapter.DEPTHS, "Swoops, weaves and is gone, leaving a little green cough of spores where it turned. Do not stand in the coughs."),
    creature(EnemyType.CRYSTAL_BEETLE, BestiaryChapter.DEPTHS, "Its shell is half the Galleries' crystal. Strike it and it strikes back with splinters of itself, which seems only fair to the beetle."),
    creature(EnemyType.BLIGHT_GEODE, BestiaryChapter.DEPTHS, "Not a creature at all, but a wound in the rock that Vane's blight festered. It hums, and Krag hums with it."),
    BestiaryEntry(
      EnemyType.KRAG, BestiaryChapter.DEPTHS, "The way through the deep cavern gate",
      "The oldest beetle in the Galleries, and the largest thing in them. The cavern folk used to polish his shell at midsummer. Now he lets nobody near. When he rears up, get out from in front of him, and never stand with your back to a wall. Hurt, he calls his young out of the rock and runs at you horn first: step aside, and let the wall have him.",
    ),
    creature(EnemyType.RUNEBOUND_AUTOMATON, BestiaryChapter.DEPTHS, "The dwarves wound them to mind the saws until the shift was over, and then went home without saying it was."),
    creature(EnemyType.LAST_SMELTER, BestiaryChapter.DEPTHS, "Hrungar has fed the mill's fires for two hundred years, and nobody ever came for the iron. When he lifts the maul, count one, and be off the ring."),
    creature(EnemyType.CRYSTAL_SALAMANDER, BestiaryChapter.DEPTHS, "Guards of the old aqueduct, shoulder to shoulder behind crystal. Nothing gets through that shield from the front, so go round it, or wait: it drops when they thrust."),
    creature(EnemyType.BROODGUARD, BestiaryChapter.DEPTHS, "Stag-beetles sworn to the Glow-Queen, plated twice over. When the spiked shield goes back, get out from in front of it: the blow is nothing to where it throws you."),
    creature(EnemyType.SPORE_STALKER, BestiaryChapter.DEPTHS, "A hood, a blowpipe and a great deal of patience. The darts hardly hurt. It is the two slow steps you take afterwards that do."),
    creature(EnemyType.ROOT_WARDEN, BestiaryChapter.DEPTHS, "Gorrath asked to be the one who shut the Vaults, and the amber took him at his word. The last seal drinks from him still, and will not crack while he stands."),

    creature(EnemyType.HIGHREACH_CROSSBOW, BestiaryChapter.SPIRE, "An otter of the garrison, drilled till he dreams in ranks. He draws his line before he looses, and the bolt stops for nobody: be off the line."),
    creature(EnemyType.SUN_FALCONER, BestiaryChapter.SPIRE, "Two cuts for every step, and an eye in the sky besides. When the ground at your feet catches the sun, the bird is already falling."),
    creature(EnemyType.BELL_WARDEN, BestiaryChapter.SPIRE, "An Abbey bell on an iron haft, and a badger's temper wound up behind it. You will not push him over. Count one from the lift of the hammer, and be elsewhere."),
    creature(EnemyType.GATE_CAPTAIN, BestiaryChapter.SPIRE, "Aurek has kept the Watchtower gate for thirty winters, and oils his own joints. His orders say no light on the road. He has never asked why."),
    creature(EnemyType.BELFRY_MASTER, BestiaryChapter.SPIRE, "Corvus kept the hours for Highreach until the Great Bell began keeping him. Two dashes, three when he is hurt, and then the stroke: be outside it. If the Great Bell answers, be back inside before it does."),
    creature(EnemyType.FALCON_MARSHAL, BestiaryChapter.SPIRE, "Ysolde taught every Falconer in Highreach to look at the hero and never at the bird. Do the opposite, and move when the ground glints."),
    creature(EnemyType.AMBER_CHRYSALIS, BestiaryChapter.DEPTHS, "Resin a thousand years old, and something in it that has not finished growing. Three of them hold the archway to the Hollow Throne."),
    creature(EnemyType.VOID_TENDRIL, BestiaryChapter.DEPTHS, "The root of something that was never planted. Three of them pour their light into Vespera, and while one stands she cannot be touched. It throws back whoever comes close; cut one, and the guards of the others go wild."),
    boss(
      EnemyType.VESPERA, BestiaryChapter.DEPTHS, "Items up to iLvl 30",
      "She was the Glow-Root's gardener once, and lit the caverns from end to end. Then the blight came down through the roots, and she would not let the garden go.",
    ),
    boss(
      EnemyType.ARCHON_SOLARIUS, BestiaryChapter.SPIRE, "Rift Tiers 1–4, and items up to iLvl 40",
      "He swore to keep the sun over all of Froddom, and kept it. Stand between his lances. When he burns a ring about himself, be close or be far, and then be gone from the middle: it always comes home to him.",
    ),

    creature(EnemyType.STARFALL_STARGAZER, BestiaryChapter.STARFALL, "Kept the charts, until the charts began keeping them. Corner one and it is simply somewhere else, a little put out and already aiming."),
    creature(EnemyType.VOID_OWL_KNIGHT, BestiaryChapter.STARFALL, "The Sanctum's own guard. They stood nearest when the star came down, and something in it looked back. You will see one of them. The other is at your side."),
    creature(EnemyType.ASTRAL_GOLEM, BestiaryChapter.STARFALL, "Star-metal, cast to carry the great lenses about. It has nothing left to carry. When both fists go up, be five paces off before they come down."),
    boss(
      EnemyType.STAR_SEER_AELIRA, BestiaryChapter.STARFALL, "Items up to iLvl 44",
      "She charted the heavens for forty years, and one night they answered. When she looks up, move, and move again, and once more. When the ring opens round her, be close or be far. She does not hate you. She is only listening to somebody else.",
    ),
    boss(
      EnemyType.LORD_MALAKOR, BestiaryChapter.STAR_ROAD, "Items up to iLvl 47",
      "He was told to let nothing past, and the void asked very politely. Get behind the blade. When the ground under you starts to turn, walk out of it and keep walking. Once he breaks, there is less rest between one swing and the next, and the lightning looks for whoever stands still.",
    ),
    boss(
      EnemyType.SOVEREIGN_AURELION, BestiaryChapter.STAR_CROWN, "Items up to iLvl 50, a crown, Rift Tiers 5–15 and the Star Chart",
      "He wove the heavens, and grew tired of being looked at. When both hands go up, let him be and walk. Twice he will pull the whole sky down, and there is one gold dome in it, and it will not wait for you. Do not fight him then. Only be there when it is over.",
    ),
  )

  fun of(type: EnemyType): BestiaryEntry? = entries.firstOrNull { it.type == type }

  /**
   * How many of [type] this hero has ever slain. A foe whose defeat the hero's quests or keys prove, though it fell before the ledger was
   * kept (Session 12), counts as one.
   */
  fun kills(hero: HeroState, type: EnemyType): Int {
    val counted = hero.ledger.allKills(type.name)
    return if (counted == 0 && proven(hero, type)) 1 else counted
  }

  fun discovered(hero: HeroState, type: EnemyType): Boolean = kills(hero, type) > 0
  fun discoveredCount(hero: HeroState): Int = entries.count { discovered(hero, it.type) }

  private fun proven(h: HeroState, t: EnemyType): Boolean = when (t) {
    EnemyType.GRIMFANG -> h.quest.grimfangSlain
    EnemyType.GATEKEEPER_VESPER -> h.causewayQuest.gatekeeperSlain
    EnemyType.ABBOT_HOLLOWBONE -> h.abbeyQuest.abbotSlain
    EnemyType.FOREMAN_IRONWHISKER -> h.foundryQuest.bossSlain
    EnemyType.INQUISITOR_VANE -> h.highroadQuest.bossSlain
    EnemyType.KRAG -> h.act2.kragSlain
    EnemyType.VESPERA -> h.act2.vesperaSlain
    EnemyType.GATE_CAPTAIN -> h.act3.captainSlain
    EnemyType.BELFRY_MASTER -> h.act3.corvusSlain
    EnemyType.FALCON_MARSHAL -> h.act3.ysoldeSlain
    EnemyType.LAST_SMELTER -> h.act2.hrungarSlain
    EnemyType.ARCHON_SOLARIUS -> h.act3.solariusSlain
    EnemyType.STAR_SEER_AELIRA -> h.act4.aeliraSlain
    EnemyType.LORD_MALAKOR -> h.act4.malakorSlain
    EnemyType.SOVEREIGN_AURELION -> h.act4.aurelionSlain
    else -> t.wardenKey?.let { it in h.sealKeys } == true
  }

  private fun wanderer(type: EnemyType, lore: String) =
    BestiaryEntry(type, BestiaryChapter.WANDERERS, "${Wanderers.baseOf(type).name} (Rare Base)", lore)

  private fun warden(type: EnemyType, chapter: BestiaryChapter, lore: String) =
    BestiaryEntry(type, chapter, "The ${type.wardenKey!!.displayName}", lore)

  private fun boss(type: EnemyType, chapter: BestiaryChapter, drop: String, lore: String) = BestiaryEntry(type, chapter, drop, lore)

  /** A common creature gives up the quest token it carries, if any. */
  private fun creature(type: EnemyType, chapter: BestiaryChapter, lore: String): BestiaryEntry {
    val token = SideQuest.entries.firstOrNull { it.objective == SideObjective.TOKENS && type.name in it.creatures }?.tokenName
    return BestiaryEntry(type, chapter, token?.let { "$it (quest token)" } ?: "Common gear, gold and orbs", lore)
  }
}
