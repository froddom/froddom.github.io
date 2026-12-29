package com.example.froddom.engine

import com.example.froddom.domain.ActPacing
import com.example.froddom.domain.ActTab
import com.example.froddom.domain.RiftBiome
import com.example.froddom.domain.SealKey
import com.example.froddom.domain.StoryAct
import com.example.froddom.domain.VisionBiome
import com.example.froddom.domain.VisionRealm
import com.example.froddom.domain.Waystone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Every named area. [underground] areas are torch-lit and gloomy; [levels] is the area level band shown
 * on the zone banner and used for breakable/chest loot.
 */
enum class Zone(val displayName: String, val safe: Boolean, val underground: Boolean = false, val levels: IntRange = 1..1) {
  OAKHAVEN_WATCH("Oakhaven Watch", true),
  BRIAR_HOLLOW("Briar Hollow", false, levels = ActPacing.ACT_I),
  SUNKEN_CRYPTS("Sunken Abbey Crypts", false, underground = true, levels = ActPacing.ACT_II),
  ROOT_DEN("Grimfang's Root-Den", false, underground = true, levels = ActPacing.bossLevel(StoryAct.I)..ActPacing.bossLevel(StoryAct.I)),
  OSSUARY_SANCTUM("The Ossuary Sanctum", false, underground = true, levels = ActPacing.bossLevel(StoryAct.II)..ActPacing.bossLevel(StoryAct.II)),
  COPPERMILL_FOUNDRY("The Coppermill Foundry", false, underground = true, levels = ActPacing.ACT_III),
  KINGS_HIGHROAD("King's Blighted Highroad", false, levels = ActPacing.ACT_IV),
  FOREMANS_WORKS("Ironwhisker's Works", false, underground = true, levels = ActPacing.bossLevel(StoryAct.III)..ActPacing.bossLevel(StoryAct.III)),
  INQUISITORS_COURT("The Inquisitor's Court", false, levels = ActPacing.bossLevel(StoryAct.IV)..ActPacing.bossLevel(StoryAct.IV)),
  /** Session 13: the Lv 5–6 bridge between Act I and the Sunken Abbey, reached by waystone once Grimfang falls. */
  ABBEY_CAUSEWAY("The Abbey Causeway", false, levels = ActPacing.CAUSEWAY),
  /** Session 13: a procedural Shattered Crown Rift (its real level comes from the Rift Tier). */
  SHATTERED_RIFT("Shattered Crown Rift", false, levels = 20..20),
  /** Session 29: the optional side cellar of each wild region ([Cellar]). */
  // Session 39: "Pit-style" side rooms, two levels above their region.
  BRIAR_CELLAR("The Rootbound Cellar", false, underground = true, levels = cellarBand(ActPacing.ACT_I)),
  ABBEY_CELLAR("The Forgotten Reliquary", false, underground = true, levels = cellarBand(ActPacing.ACT_II)),
  FOUNDRY_CELLAR("The Rusted Undercroft", false, underground = true, levels = cellarBand(ActPacing.ACT_III)),
  HIGHROAD_CELLAR("The Hangman's Crypt", false, underground = true, levels = cellarBand(ActPacing.ACT_IV)),
  /** Session 43: the hidden dev test arena (only the TESTING43 Cat reaches it): three long trap courses over fen water. */
  PROVING_GROUND("Trap Proving Ground", false, levels = ProvingGround.LEVEL..ProvingGround.LEVEL),
  /** Session 45: Act II's sanctuary below Vane's Court, and its first two cavern regions. */
  DEEPDELVE_HOLD("Deepdelve Lantern-Hold", true, underground = true),
  FUNGAL_WILDS("The Fungal Wilds", false, underground = true, levels = ActPacing.ACT_V_LANTERN),
  CRYSTAL_GALLERIES("The Crystal Galleries", false, underground = true, levels = ActPacing.ACT_V_GALLERIES),
  /** Session 49: Act II's finale. */
  SUNKEN_MYCELIUM("The Sunken Mycelium", false, underground = true, levels = ActPacing.ACT_V_MYCELIUM),
  HOLLOW_THRONE("The Hollow Throne", false, underground = true, levels = ActPacing.ACT_V_THRONE),
  /** Session 52: between those two on the way down. */
  PETRIFIED_VAULTS("The Petrified Root-Vaults", false, underground = true, levels = ActPacing.ACT_V_VAULTS),
  /** Session 60: Act III, Chapter 1: the citadel road above the caverns, in full sun ([SunstoneApproach]). Its Hearth Outpost is a safe corner of it. */
  SUNSTONE_APPROACH("The Sunstone Approach", false, levels = ActPacing.ACT_VI_APPROACH),
  /** Session 61: Chapter 2: the bell-tower behind the Watchtower ([ClockworkBelfry]). Its Mid-Spire Landing is safe too. */
  CLOCKWORK_BELFRY("The Clockwork Belfry", false, levels = ActPacing.ACT_VI_BELFRY),
  /** Session 65: Chapter 3, the finale ([SunstoneSummit]). Its Archon's Rest is safe too. */
  SUNSTONE_SUMMIT("The Sunstone Spire Summit", false, levels = ActPacing.ACT_VI_SUMMIT),
  /** Session 69: Act IV, Chapter 1 ([StarfallSanctum]). Its Astronomer's Lee is safe. */
  STARFALL_SANCTUM("The Starfall Sanctum", false, levels = ActPacing.ACT_VII_SANCTUM),
  /** Session 70: Chapter 2 ([AstralCauseway]). Its Starlight Sanctuary is safe. */
  ASTRAL_CAUSEWAY("The Astral Causeway", false, levels = ActPacing.ACT_VII_CAUSEWAY),
  /** Session 71: Chapter 3 and the Act's end ([StarCrownObservatory]). Its Firmament Porch is safe. */
  STAR_CROWN_OBSERVATORY("The Star-Crown Observatory", false, levels = ActPacing.ACT_VII_OBSERVATORY),
  /** Session 74: the Vision a Star-Lens has opened (its real level comes from the star's tier). */
  STAR_VISION("Vision", false, levels = 20..20),
  /** Session 79: Act II's mid-Act chapter, between Krag's gate and the Mycelium ([RunesawHalls]), and Act III's, between the Belfry and the Summit ([GildedMews]). */
  RUNESAW_HALLS("The Runesaw Halls", false, underground = true, levels = ActPacing.ACT_V_HALLS),
  GILDED_MEWS("The Gilded Mews", false, levels = ActPacing.ACT_VI_MEWS),
  ;

  /** Session 45: one of Act II's cavern areas (the Hold or its regions). */
  val isDeep: Boolean get() = this == DEEPDELVE_HOLD || this == FUNGAL_WILDS || this == CRYSTAL_GALLERIES || this == SUNKEN_MYCELIUM ||
    this == HOLLOW_THRONE || this == PETRIFIED_VAULTS || this == RUNESAW_HALLS

  /** Session 49: the Act whose tab the Quests view and the Waystone menu open on for a hero standing here. */
  val actTab: ActTab get() = if (isDeep) ActTab.ACT_II else if (isSpire) ActTab.ACT_III else if (isAstral) ActTab.ACT_IV else ActTab.ACT_I
  /** Session 60: one of Act III's areas. */
  val isSpire: Boolean get() = this == SUNSTONE_APPROACH || this == CLOCKWORK_BELFRY || this == SUNSTONE_SUMMIT || this == GILDED_MEWS
  /** Session 69: one of Act IV's areas. */
  val isAstral: Boolean get() = this == STARFALL_SANCTUM || this == ASTRAL_CAUSEWAY || this == STAR_CROWN_OBSERVATORY
  /** Session 69: past Act I: its creatures die by [GameEngine]'s own later-Act rules (no hunts, no token quests). */
  val isLateAct: Boolean get() = isDeep || isSpire || isAstral

  /** Session 39: one of the four side cellars. */
  val isCellar: Boolean get() = name.endsWith("_CELLAR")

  /** Session 29: does the hero keep this zone's automap for good (the wild regions and the town they walk out of)? */
  val mapped: Boolean get() = this in ZoneDressing.LAYOUT_ZONES || this == OAKHAVEN_WATCH
}

/** Session 39: a side cellar's level band, [Cellar.LEVEL_BONUS] above its region's. */
private fun cellarBand(r: IntRange): IntRange = (r.first + Cellar.LEVEL_BONUS)..(r.last + Cellar.LEVEL_BONUS)

/**
 * The Boss Lairs: sealed arenas each holding one boss, reached through a portal at the end of
 * their region. [bossType] lives there and nowhere else. Appended in Session 4 (ordinals are NPC ids).
 */
enum class Lair(val zone: Zone, val bossType: EnemyType, val portalName: String) {
  ROOT_DEN(Zone.ROOT_DEN, EnemyType.GRIMFANG, "Grimfang's Root-Den"),
  OSSUARY_SANCTUM(Zone.OSSUARY_SANCTUM, EnemyType.ABBOT_HOLLOWBONE, "The Ossuary Sanctum"),
  FOREMANS_WORKS(Zone.FOREMANS_WORKS, EnemyType.FOREMAN_IRONWHISKER, "Ironwhisker's Works"),
  INQUISITORS_COURT(Zone.INQUISITORS_COURT, EnemyType.INQUISITOR_VANE, "The Inquisitor's Court"),
  ;

  /** Session 8: the Lair Seal Key its portal needs (held by the region's Wing Warden). */
  val sealKey: SealKey get() = when (this) {
    ROOT_DEN -> SealKey.ROOT_DEN
    OSSUARY_SANCTUM -> SealKey.OSSUARY
    FOREMANS_WORKS -> SealKey.WORKS
    INQUISITORS_COURT -> SealKey.COURT
  }
}

/**
 * A lair's geometry (tile-local x from [originX]): an antechamber with the Entry Return Portal, a short
 * corridor whose gate tiles seal during the fight, and the boss arena east of it. [returnPoint] is
 * just outside the lair's portal in its parent region, where the Return Portal sets the hero down.
 * Session 6: [townPortal] is where the Golden Town Portal opens in the arena once the boss is slain.
 */
class LairLayout(val lair: Lair, val originX: Float, val returnPoint: Vec2) {
  /** Session 42: the Court's antechamber hall moved north (y 1–7), above its dog-leg gauntlet. */
  private val court = lair == Lair.INQUISITORS_COURT
  val arrival = if (court) Vec2(originX + 6f, 4f) else Vec2(originX + 4.5f, 20f)
  val exit = if (court) Vec2(originX + 2f, 4f) else Vec2(originX + 2f, 20f)
  val townPortal = Vec2(originX + 16.5f, 20f)
  val bossHome = Vec2(originX + 20f, 20f)
  val arenaCenter = Vec2(originX + 19.5f, 20f)
  /** The gate: tiles x in [gateX, gateX + 1), y in [19, 21). */
  val gateX = originX.toInt() + 10
  val gateTop = 19
  val gateBottom = 21

  fun isGateTile(ix: Int, iy: Int) = ix == gateX && iy in gateTop until gateBottom

  /** Past the corridor and into the arena (the gate can close behind the hero without touching them). */
  fun inArena(p: Vec2) = p.x >= originX + ARENA_ENTRY && p.x < originX + LAIR_W

  /**
   * Lair-local tile rooms [left, right) × [top, bottom). Session 41: the Inquisitor's Court's antechamber narrows to a stone
   * hall (Session 56: x 4–10, y 17–23) before the gate, so its checkerboard of spike grates ([Traps.courtGauntlet]) cannot be walked round.
   * Session 42: a dog-leg of two plazas: the hall (north), stage 1's plaza under it (walked south), a stone lane south and then east
   * past the twin cleavers, and stage 2's hall to the gate.
   */
  val rooms: List<IntArray> = if (court) listOf(
    intArrayOf(1, 1, 9, 7),     // antechamber hall
    intArrayOf(1, 7, 5, 11),    // stage 1: the first checkerboard plaza
    intArrayOf(1, 11, 3, 21),   // the stone lane south (the first cleaver's slot)
    intArrayOf(3, 19, 4, 21),   // the turn east (the second cleaver's slot)
    intArrayOf(4, 17, 10, 23),  // stage 2: landing, two rows of plates, landing
    intArrayOf(10, 19, 12, 21), // gate corridor
    intArrayOf(12, 11, 27, 29), // arena
  ) else listOf(
    intArrayOf(1, 15, 9, 25),   // antechamber
    intArrayOf(9, 19, 12, 21),  // gate corridor
    intArrayOf(12, 11, 27, 29), // arena
  )

  companion object {
    const val LAIR_W = 28f
    const val ARENA_ENTRY = 12.6f
  }
}

enum class ObstacleKind {
  TREE, PINE, ROCK, BUSH, STALL, THORNS, COTTAGE, LANTERN, FORGE, PILLAR, GRAVESTONE, WELL,
  // Session 4: crypt/highroad rubble, the Foundry's furnaces, brass pillars and cog heaps, the Highroad's ruins.
  RUBBLE, FURNACE, BRASS_PILLAR, COG_HEAP, BROKEN_COLUMN, HEDGE,
  // Session 28: Garrick's open-sided smithy and his anvil (FORGE is the furnace beside them).
  SMITHY, ANVIL,
  // Session 45: the Act II caverns' glowing mushroom clusters, crystal spires and abandoned mine-carts.
  CAVE_MUSHROOMS, CAVE_CRYSTAL, STAR_CRYSTAL, MINE_CART,
  // Session 49: the Lantern-Hold's stores (solid dressing, not breakable).
  STORE_CRATE, STORE_BARREL,
  // Session 52: a petrified root-archway and its lantern, against a wall of the Root-Vaults.
  PETRIFIED_ARCH,
  // Session 71: the Star-Crown Throne.
  STAR_THRONE,
  // Session 88: a post of the archway a pendulum hangs from.
  SUN_POST,
}

/** A round blocker (tree trunk, rock, cottage...). */
data class Obstacle(val pos: Vec2, val radius: Float, val kind: ObstacleKind, val variant: Int = 0)

/** An axis-aligned blocker: the Oakhaven palisade. */
data class Wall(val left: Float, val top: Float, val right: Float, val bottom: Float)

/** A walkable region the camera stays inside (the overworld, or the crypts). */
data class Area(val left: Float, val top: Float, val right: Float, val bottom: Float) {
  fun has(p: Vec2): Boolean = p.x > left && p.x < right && p.y > top && p.y < bottom
  /**
   * Session 25: keeps a view of half-size ([halfW], [halfH]) tiles centred on [c] inside this area. When the view is
   * wider (or taller) than the area, that axis centres on the area instead. The boss lairs are only 28 tiles wide, and a
   * phone browser in landscape (URL bar or nav bar eating height) shows 30+ tiles across: the old `coerceIn` got an
   * empty range there and threw on every frame, freezing the picture on lair entry.
   */
  fun clampView(c: Vec2, halfW: Float, halfH: Float): Vec2 = Vec2(clampAxis(c.x, left, right, halfW), clampAxis(c.y, top, bottom, halfH))

  private fun clampAxis(v: Float, lo: Float, hi: Float, half: Float): Float =
    if (!v.isFinite() || !half.isFinite()) (lo + hi) / 2f
    else if (hi - lo <= 2f * half) (lo + hi) / 2f
    else v.coerceIn(lo + half, hi - half)
}

enum class NpcKind(val displayName: String, val prompt: String, val radius: Float = 0.45f) {
  ELDER("Elder Badger Aldous", "Talk"),
  QUARTERMASTER("Quartermaster Bramwell", "Trade"),
  CAMPFIRE("Healing Campfire", "Rest", 0.7f),
  STASH("Stash Chest", "Open", 0.55f),
  BLACKSMITH("Master Forge-Badger Garrick", "Forge"),
  CRYPT_ENTRANCE("Sunken Abbey", "Enter", 0.5f),
  CRYPT_EXIT("Stairs to Briar Hollow", "Ascend", 0.5f),
  WAYSTONE("Ancient Waystone", "Travel", 0.5f),
  TREASURE_CHEST("Treasure Chest", "Open", 0.45f),
  LAIR_PORTAL("Lair Portal", "Enter", 0.55f),
  /**
   * The Entry Return Portal in a lair's antechamber (Session 6): back out to just outside the lair's
   * portal in its parent region. Dark while the arena is sealed.
   */
  LAIR_EXIT("Return Portal", "Return", 0.55f),
  // Session 4
  FOUNDRY_GATE("Coppermill Sluice-Gate", "Enter", 0.5f),
  FOUNDRY_EXIT("Stairs to the Abbey", "Ascend", 0.5f),
  HIGHROAD_GATE("King's Highroad Gate", "Enter", 0.5f),
  HIGHROAD_EXIT("Back to the Foundry", "Return", 0.5f),
  SHRINE("Combat Shrine", "Pray", 0.45f),
  /** Session 6: the Golden Town Portal that opens in a boss arena on victory; straight home to Oakhaven Watch. */
  TOWN_PORTAL("Town Portal", "To Town", 0.55f),
  // ---- Session 13 ----
  /** The Abbey Causeway's west landing: the pilgrims' road home to Oakhaven Watch. */
  CAUSEWAY_EXIT("Road to Oakhaven", "Return", 0.5f),
  /** The Causeway's far end: the Abbey postern, into the Sunken Abbey Crypts (once Gatekeeper Vesper falls). */
  ABBEY_POSTERN("Abbey Postern", "Enter", 0.5f),
  /** Oakhaven's Rift Stone: opens Shattered Crown Rifts once Archon Solarius has fallen. */
  RIFT_STONE("Rift Stone", "Rifts", 0.55f),
  /** A Rift's way out: [Npc.id] 0 is the entrance portal (abandons the Rift), 1 the Guardian's victory portal. */
  RIFT_EXIT("Rift Portal", "Leave", 0.55f),
  // ---- Session 74 ----
  /** Oakhaven's Starlight Astrolabe: the Star Chart, whose Visions are opened with Star-Lenses. */
  ASTROLABE("Starlight Astrolabe", "Star Chart", 0.6f),
  /** A Vision's way out: [Npc.id] 0 is the entrance portal (gives the Vision up), 1 the Guardian's victory portal. */
  VISION_EXIT("Vision Portal", "Leave", 0.55f),
  // ---- Session 29 ([Npc.id] is the region's index in [ZoneDressing.ZONES]) ----
  /** The crypt door down to a region's optional side cellar, and the stair back up. */
  CELLAR_DOOR("Side Cellar", "Enter", 0.5f),
  CELLAR_EXIT("Stairs Up", "Ascend", 0.5f),
  /** A side clearing's mini-event: cleansing the totem, or springing the chest, calls an ambush; its cache opens once that falls. */
  BLIGHT_TOTEM("Cursed Blight Totem", "Cleanse", 0.5f),
  GILDED_CHEST("Gilded Chest", "Open", 0.45f),
  // ---- Session 30 ----
  /** The Town Portal the hero opened out in the wilds, and its other end in Oakhaven, back to where they left. */
  FIELD_PORTAL("Town Portal", "To Town", 0.55f),
  RETURN_PORTAL("Return Portal", "Return", 0.55f),
  /** Session 43: the Trap Proving Ground's portal home to Oakhaven Watch. */
  PROVING_EXIT("Portal to Oakhaven", "Return", 0.55f),
  // ---- Session 45: Act II, the Glow-Root Depths ----
  /** The forgotten mole-stair in Vane's Court antechamber, down to Deepdelve Lantern-Hold (open once [Act2State.descentOpen]). */
  DESCENT_STAIR("Deepdelve Descent Stair", "Descend", 0.5f),
  /** The stair in the Hold back up to Vane's Court. */
  HOLD_STAIR("Stair to Vane's Court", "Ascend", 0.5f),
  /** Pip the Mole Lamplighter, Act II's quest giver (Quests V and VI). */
  PIP("Pip the Lamplighter", "Talk"),
  /** The Hold's tunnels out to its two regions, and their way back. */
  WILDS_TUNNEL("Tunnel to the Fungal Wilds", "Enter", 0.5f),
  WILDS_EXIT("Tunnel to the Lantern-Hold", "Return", 0.5f),
  GALLERY_TUNNEL("Tunnel to the Crystal Galleries", "Enter", 0.5f),
  GALLERY_EXIT("Tunnel to the Lantern-Hold", "Return", 0.5f),
  /** The Lamplighter Watchpost's beacon at the far end of the Fungal Wilds (Quest V's goal). */
  WATCHPOST("Lamplighter Watchpost", "Look", 0.55f),
  /** The deeper cavern gate behind Krag (open once he falls). */
  DEEP_GATE("Deep Cavern Gate", "Enter", 0.6f),
  // ---- Session 49: Act II's finale ----
  /** Quest VII's three Sluice-Valves ([Npc.id] 0–2). */
  SLUICE_VALVE("Ancient Sluice-Valve", "Turn", 0.8f),
  MYCELIUM_EXIT("Gate to the Runesaw Halls", "Return", 0.5f),
  /** Across the sunken bridge. */
  THRONE_GATE("The Hollow Throne", "Enter", 0.6f),
  THRONE_EXIT("Archway to the Root-Vaults", "Return", 0.5f),
  /** Session 52: from the Mycelium's far landing into the Petrified Root-Vaults, and back. */
  VAULTS_GATE("The Petrified Root-Vaults", "Enter", 0.6f),
  VAULTS_EXIT("Archway to the Sunken Mycelium", "Return", 0.5f),
  // ---- Session 60: Act III ----
  /** The lift from the Lantern-Hold's north shelf up to the Sunstone Approach (sealed until Vespera falls; it always asks first), and the one back down. */
  SUNSTONE_LIFT("Sunstone Lift", "Ascend", 0.7f),
  RETURN_LIFT("Lift to the Lantern-Hold", "Descend", 0.7f),
  /** Quest X's giver at the Hearth Outpost, and its three beacons ([Npc.id] 0-2). */
  JUNIPER("Juniper the Beacon-Keeper", "Talk"),
  SUNSTONE_BEACON("Sunstone Beacon", "Light", 0.55f),
  // ---- Session 61: the Clockwork Belfry ----
  /** The gate behind the Gate Captain (barred until he falls), the stair back down, and Quest XI's three Chime-Bells ([Npc.id] 0-2). */
  BELFRY_GATE("Belfry Gate", "Climb", 0.6f),
  BELFRY_EXIT("Stair to the Watchtower", "Descend", 0.5f),
  CHIME_BELL("Chime-Bell", "Still", 0.3f),
  // ---- Session 65: the Sunstone Spire Summit: the locked stair behind the Belfry's crown, and the way back down ----
  SUMMIT_GATE("Summit Stair", "Climb", 0.6f),
  SUMMIT_EXIT("Stair to the Gilded Mews", "Descend", 0.5f),
  // ---- Session 69: Act IV ----
  /** The lift from the Archon's Rest over the Astral Bridge (dark until Solarius falls), and the one back. */
  STARLIGHT_LIFT("Starlight Lift", "Cross", 0.7f),
  STARLIGHT_RETURN("Lift to the Spire", "Return", 0.7f),
  /** Quest XIII's giver in the Starfall Sanctum, and the arch that Quest XIII wakes: the way onto the Astral Causeway. */
  ASTRONOMER("Astronomer Lyra", "Talk"),
  STAR_ROAD("The Star-Road", "Look", 0.6f),
  /** Session 70: the arch back from the Causeway, and the one that Quest XIV opens towards the Act's finale. */
  STAR_ROAD_RETURN("Star-Road to the Sanctum", "Return", 0.6f),
  STAR_GATE("The Star-Gate", "Look", 0.6f),
  /** Session 71: and the gate back from the Star-Crown Observatory. */
  STAR_GATE_RETURN("Star-Gate to the Causeway", "Return", 0.6f),
  // ---- Session 79: the two mid-Act chapters ----
  /** The Runesaw Halls: back to Krag's hall, Quest VII's three Rune-Brakes ([Npc.id] 0-2), and the lower gate on to the Mycelium. */
  HALLS_EXIT("Gate to the Crystal Galleries", "Return", 0.5f),
  RUNE_BRAKE("Rune-Brake", "Set", 0.8f),
  LOWER_GATE("Lower Mill Gate", "Enter", 0.6f),
  /** The Gilded Mews: the stair behind the Belfry's crown and back, and Quest XIII's Great Sun-Standard. */
  MEWS_GATE("Falconers' Stair", "Climb", 0.6f),
  MEWS_EXIT("Stair to the Belfry", "Descend", 0.5f),
  SUN_STANDARD("Great Sun-Standard", "Haul down", 0.7f),
  // ---- Session 96: the ways home from the later Acts' bosses ----
  /** The golden portal a fallen boss of Acts II-IV leaves, to its Act's town ([Npc.id]: that hub's waystone), as Act I's [TOWN_PORTAL]s do. */
  BOSS_PORTAL("Town Portal", "To Town", 0.55f),
  /** The arches of the Sunstone Throne and the Star-Crown Throne: open for good once their Archon and their Sovereign have fallen. */
  SUMMIT_PORTAL("Summit Portal", "To Town", 0.6f),
  OBSERVATORY_PORTAL("Observatory Portal", "To Town", 0.6f),
  ;

  /** Session 96: nobody is pushed off it: these open where a boss's loot lies, and in a throne's arch. (So a fight, and the balance bot's looting, goes as it did before them.) */
  val airy: Boolean get() = this == BOSS_PORTAL || this == SUMMIT_PORTAL || this == OBSERVATORY_PORTAL
}

/**
 * An interactive thing in the world. [id] tells apart several of a kind (waystone / lair ordinal, chest
 * or shrine index); [variant] carries a shrine's [ShrineKind] ordinal.
 */
data class Npc(val kind: NpcKind, val pos: Vec2, val id: Int = 0, val variant: Int = 0) {
  val waystone: Waystone? get() = if (kind == NpcKind.WAYSTONE) Waystone.entries[id] else null
  val lair: Lair? get() = if (kind == NpcKind.LAIR_PORTAL || kind == NpcKind.LAIR_EXIT || kind == NpcKind.TOWN_PORTAL) Lair.entries[id] else null
  val shrine: ShrineKind? get() = if (kind == NpcKind.SHRINE) ShrineKind.entries[variant] else null
  /** Session 95: what each town's trader and smith is called ([id] is the town's hearth's too). */
  val keeperName: String get() = when (kind) {
    NpcKind.QUARTERMASTER -> when (id) { 1 -> "Trader Wick"; 2 -> "Quartermaster Tansy"; 5 -> "Quartermaster Orrin"; else -> kind.displayName }
    NpcKind.BLACKSMITH -> when (id) { 1 -> "Forge-Badger Hollis"; 2 -> "Forge-Badger Bracken"; 5 -> "Forge-Badger Cinder"; else -> kind.displayName }
    else -> kind.displayName
  }
}

data class SpawnPoint(val type: EnemyType, val pos: Vec2)

/**
 * The world. The overworld (x < [BRIAR_WIDTH]) holds the walled Oakhaven Watch town on the west,
 * whose east gate opens onto the Briar Hollow and whose north gate opens onto the Watch road to the
 * Sunken Abbey's crypt door. Everything east of it is a tile grid of separate regions, each reached
 * only through a door, gate or portal: the crypts ([CRYPT_X]), the four Boss Lairs, the Coppermill
 * Foundry ([FOUNDRY_X], through a sluice-gate in the Abbot's hall) and King's Blighted Highroad
 * ([HIGHROAD_X], through a gate at the end of the Foundry).
 *
 * Session 29: the four wild regions are Diablo II-style wildernesses, roughly three times their old size: each is a [RegionMap]
 * of linked glades or courtyards grown by [WildernessGen] from [seed]. A hero always gets the same [seed] ([com.example.froddom.domain.HeroState.mapSeed]),
 * so their maps, landmarks and paths never move and the automap stays true. The [WildLayout] (groves, creature camps) and the
 * [ZoneDressing] (clusters, crates, chests, shrines, slag, elite camp sites) are seeded by [layoutSeed] and re-rolled by
 * [redress] on every zone reset. Oakhaven, the Boss Lairs and the Abbey Causeway are hand-made.
 */
class World(seed: Int = 7, layoutSeed: Long = 1L) {
  val width = VISION_X + OrganicGen.W + 2f
  /** Session 29: 144 tiles, for the big regions (the lairs, the Causeway and the Rift box stay within the top [CLASSIC_H]). */
  val height = WORLD_H

  // ---- Session 29: the wild regions' maps ----
  val briarMap: RegionMap = WildernessGen.woodland(seed * 7L + 1L)
  val abbeyMap: RegionMap = WildernessGen.courtyards(seed * 7L + 2L, CRYPT_X.toInt(), organic = false)
  val foundryMap: RegionMap = WildernessGen.courtyards(seed * 7L + 3L, FOUNDRY_X.toInt(), organic = false)
  val highroadMap: RegionMap = WildernessGen.courtyards(seed * 7L + 4L, HIGHROAD_X.toInt(), organic = true)
  fun regionMap(z: Zone): RegionMap? = when (z) {
    Zone.BRIAR_HOLLOW -> briarMap
    Zone.SUNKEN_CRYPTS -> abbeyMap
    Zone.COPPERMILL_FOUNDRY -> foundryMap
    Zone.KINGS_HIGHROAD -> highroadMap
    else -> null
  }

  // ---- Oakhaven Watch ----
  /**
   * Session 18: a compact village square ringed around the Healing Campfire, so every NPC, quest badge and
   * landmark is on screen at spawn and a few steps from the fire. Session 19 gave it breathing room (18 × 14
   * tiles, was 16 × 12). The east gate opens onto the Hollow trail (y 18.3–21.1); the North Gate sits on
   * the plaza's north spoke. Session 64: the stations stand at least 3.8 tiles apart, so no two prompts share a spot
   * ([promptReach]), and none of them low enough to hide under the skill bar at spawn. The Return Portal keeps the same distance.
   */
  val hub = Wall(3f, 12.5f, 21f, 26.5f)
  /** Session 31: the timber palisade, its corner watchtowers and the two gatehouses. */
  val palisade = Palisade(hub, northGateX = 12.5f, eastGateTop = 18.3f)
  val walls: List<Wall> get() = palisade.walls
  val campfire = Vec2(13f, 20f)
  /** The round cobbled plaza's radius around the campfire (Session 18: 3.9; Session 19: 4.6). */
  val plazaRadius = 4.6f
  /** Between the fire and the waystone, in reach of neither, with every station on screen and clear of the HUD. */
  val heroSpawn = Vec2(14.45f, 18.7f)
  val forge = Vec2(19.7f, 24.7f)
  /** Session 28: the open-sided smithy behind Garrick's furnace and anvil. */
  val smithy = Vec2(18.7f, 23.0f)
  /** Session 28: on Garrick's right hand, where his hammer falls. */
  val anvil = Vec2(17.0f, 23.2f)
  /** Session 64: the village well stands in the western cottage yard, between two cottages (Session 28 had it on the plaza, by the fire). */
  val well = Vec2(4.6f, 17.6f)
  /** Session 18: south-east of the fire. Session 28: a step south, so the smithy behind him stays off the east street. */
  val garrick = Vec2(15.9f, 22.6f)
  /** Session 18: Bramwell's stall south-west of the fire, Bramwell in front (south) of its counter. */
  val stall = Vec2(10.1f, 21.25f)
  val quartermaster = Vec2(10.1f, 22.6f)
  val elder = Vec2(10.1f, 17.4f)
  /**
   * Session 19: the Shared Stash moved from Garrick's feet to the plaza's west edge, between the Elder and
   * Bramwell's stall, so standing at the forge never offers "Open". Session 64: a step further out, before the cottage yard.
   */
  val stash = Vec2(7.2f, 20.0f)

  // ---- Briar Hollow ----
  val bossArena: Vec2 = briarMap.site(SiteRole.LAIR).center
  val bossArenaRadius = 7.5f
  /** At the end of the Watch road, along the Hollow's north edge. */
  val cryptDoor = Vec2(100f, 6.2f)
  /** Where you stand after climbing out of the crypts. */
  val cryptReturn = Vec2(100f, 7.9f)
  /** Old Thornhide's hollow in the Bogwater Fen, the Briar's southern half. */
  val wardenHollow: Vec2 = briarMap.site(SiteRole.WARDEN).center
  /** The Fen is walled off from the upper Hollow by a thorn hedge, open only where trails cross it ([fenGaps]). */
  val fenHedgeY = 75f

  // ---- The tile-grid regions: stairs and arrivals by the entrance's west wall, the lair door mid-courtyard, gates in its north wall ----
  private fun stairs(m: RegionMap) = m.site(SiteRole.ENTRANCE).let { Vec2(it.left + 1f, it.center.y) }
  private fun arrival(m: RegionMap) = stairs(m) + Vec2(2.5f, 0f)
  private fun northGate(m: RegionMap): Vec2 {
    val i = m.spine.last()
    val hall = m.sites[i]
    val road = m.links.first { it.b == i }
    // When the road comes in through the north wall, the gate stands beside it, on the side it keeps off (Session 30: it winds).
    val dx = if (m.sites[road.a].row >= hall.row) 0f
    else if (road.path.minByOrNull { abs(it.y - hall.top) }!!.x > hall.center.x) -5.5f else 5.5f
    return Vec2(hall.center.x + dx, hall.top + 0.05f) // Session 88: its threshold on the foot of the wall (it stood most of a tile out)
  }
  val cryptArrival = arrival(abbeyMap)
  val cryptStairs = stairs(abbeyMap)
  val abbotHall: Vec2 = abbeyMap.site(SiteRole.LAIR).center
  /** The Coppermill sluice-gate in the north wall of the Abbot's hall, and where you stand on coming back up. */
  val foundryGate = northGate(abbeyMap)
  val foundryReturn = foundryGate + Vec2(0f, 1.8f)
  val foundryArrival = arrival(foundryMap)
  val foundryStairs = stairs(foundryMap)
  val foundryPortal: Vec2 = foundryMap.site(SiteRole.LAIR).center
  val highroadGate = northGate(foundryMap)
  val highroadReturn = highroadGate + Vec2(0f, 1.8f)
  val highroadArrival = arrival(highroadMap)
  val highroadExit = stairs(highroadMap)
  val highroadPortal: Vec2 = highroadMap.site(SiteRole.LAIR).center

  // ---- Session 13: the Abbey Causeway (local x offset CAUSEWAY_X) ----
  val causewayArrival = Vec2(CAUSEWAY_X + 4.5f, 20f)
  val causewayExit = Vec2(CAUSEWAY_X + 2.0f, 20f)
  /** Session 42: the gatehouse yard moved north of the dog-leg bridge (causeway-local x 43–55, y 1–8). */
  val postern = Vec2(CAUSEWAY_X + 53.6f, 4.5f)
  val vesperHome = Vec2(CAUSEWAY_X + 50.5f, 4.5f)

  // ---- Session 13: Oakhaven's Rift Stone, and the Rift box (rebuilt for every Rift) ----
  /** Session 64: in the square's open north-east corner, by itself (it stood at the plaza's south edge, under the skill bar). */
  val riftStone = Vec2(19.8f, 17.4f)
  /** Session 74: the Starlight Astrolabe. Session 96: in the north-west corner, with the Rift Stone alone in the north-east: the two crowded each other and the waystone there. */
  val astrolabe = Vec2(6.9f, 15.3f)
  /** Session 96: every Rift Stone and Astrolabe: Oakhaven's, and the Astronomer's Lee's. */
  val riftStones: List<Vec2> get() = listOf(riftStone, starfall(StarfallSanctum.RIFT_STONE))
  val astrolabes: List<Vec2> get() = listOf(astrolabe, starfall(StarfallSanctum.ASTROLABE))
  /** Session 74: the box a Vision is laid in. */
  val visionBox = Area(VISION_X, 0f, VISION_X + OrganicGen.W, OrganicGen.H.toFloat())
  val riftBox = Area(RIFT_X, 0f, RIFT_X + RIFT_W, CLASSIC_H)
  /** Session 43: the Trap Proving Ground's box (proving-local x 0 = [PROVING_X]). */
  val provingBox = Area(PROVING_X, 0f, PROVING_X + ProvingGround.W, ProvingGround.H)
  val provingArrival = Vec2(PROVING_X, 0f) + ProvingGround.ARRIVAL
  val provingExit = Vec2(PROVING_X, 0f) + ProvingGround.EXIT

  // ---- Session 45: Act II, Deepdelve Lantern-Hold and its two cavern regions ----
  val holdBox = Area(DEEP_X, 0f, DEEP_X + Deepdelve.HOLD_W, Deepdelve.HOLD_H)
  val wildsBox = Area(WILDS_X, 0f, WILDS_X + Deepdelve.WILDS_W, Deepdelve.WILDS_H)
  val galleryBox = Area(GALLERY_X, 0f, GALLERY_X + Deepdelve.GALLERY_W, Deepdelve.GALLERY_H)
  val myceliumBox = Area(MYCELIUM_X, 0f, MYCELIUM_X + Deepdelve.MYCELIUM_W, Deepdelve.MYCELIUM_H)
  val throneBox = Area(THRONE_X, 0f, THRONE_X + Deepdelve.THRONE_W, Deepdelve.THRONE_H)
  fun mycelium(v: Vec2) = Vec2(MYCELIUM_X + v.x, v.y)
  fun throne(v: Vec2) = Vec2(THRONE_X + v.x, v.y)
  /** Session 52: the Petrified Root-Vaults, between the two on the way down. */
  val vaultsBox = Area(VAULTS_X, 0f, VAULTS_X + Deepdelve.VAULTS_W, Deepdelve.VAULTS_H)
  fun vaults(v: Vec2) = Vec2(VAULTS_X + v.x, v.y)
  // ---- Session 60: Act III ----
  val spireBox = Area(SPIRE_X, 0f, SPIRE_X + SunstoneApproach.W, SunstoneApproach.H)
  fun spire(v: Vec2) = Vec2(SPIRE_X + v.x, v.y)
  val spireArrival get() = spire(SunstoneApproach.ARRIVAL)
  /** Where the lift back down sets the hero: beside its foot on the Lantern-Hold's north shelf. */
  val liftReturn get() = hold(Deepdelve.SUN_LIFT + Vec2(-0.4f, 1.9f))
  /** Is [p] in the Hearth Outpost? Creatures keep out, and never notice a hero inside. */
  fun inOutpost(p: Vec2): Boolean = p.x >= SPIRE_X && p.x < BELFRY_X && SunstoneApproach.OUTPOST.let { o -> p.x - SPIRE_X < o.right && p.y > o.top && p.y < o.bottom }
  // ---- Session 61: the Clockwork Belfry ----
  val belfryBox = Area(BELFRY_X, 0f, BELFRY_X + ClockworkBelfry.W, ClockworkBelfry.H)
  fun belfry(v: Vec2) = Vec2(BELFRY_X + v.x, v.y)
  val belfryArrival get() = belfry(ClockworkBelfry.ARRIVAL)
  val belfryReturn get() = spire(SunstoneApproach.BELFRY_RETURN)
  /** Is [p] on the Mid-Spire Landing? */
  fun onLanding(p: Vec2): Boolean = p.x >= BELFRY_X && p.x < SUMMIT_X && ClockworkBelfry.LANDING.let { o -> p.x - BELFRY_X > o.left && p.x - BELFRY_X < o.right && p.y > o.top && p.y < o.bottom }
  // ---- Session 65: the Sunstone Spire Summit ----
  val summitBox = Area(SUMMIT_X, 0f, SUMMIT_X + SunstoneSummit.W, SunstoneSummit.H)
  fun summit(v: Vec2) = Vec2(SUMMIT_X + v.x, v.y)
  val summitArrival get() = summit(SunstoneSummit.ARRIVAL)
  val summitReturn get() = mews(GildedMews.SUMMIT_RETURN)
  // ---- Session 79: the two mid-Act chapters ----
  val hallsBox = Area(HALLS_X, 0f, HALLS_X + RunesawHalls.W, RunesawHalls.H)
  fun halls(v: Vec2) = Vec2(HALLS_X + v.x, v.y)
  val hallsArrival get() = halls(RunesawHalls.ARRIVAL)
  /** Back out of the Runesaw Halls, by Krag's deep gate; and back out of the Mycelium, by the Halls' lower one. */
  val hallsReturn get() = gallery(Deepdelve.DEEP_GATE + Vec2(-3f, 0.6f))
  val mewsBox = Area(MEWS_X, 0f, MEWS_X + GildedMews.W, GildedMews.H)
  fun mews(v: Vec2) = Vec2(MEWS_X + v.x, v.y)
  val mewsArrival get() = mews(GildedMews.ARRIVAL)
  val mewsReturn get() = belfry(ClockworkBelfry.SUMMIT_RETURN)
  /** Which Rune-Brakes are set (a bit each; the engine keeps it with the hero's Act II state), and is [t] one of the blades they stopped? */
  var brakeMask = 0
  fun stilled(t: TrackTrap): Boolean = t.bank >= 0 && brakeMask and (1 shl t.bank) != 0
  private fun onSummit(p: Vec2, o: Area): Boolean = p.x >= SUMMIT_X && p.x < STARFALL_X && p.x - SUMMIT_X > o.left && p.x - SUMMIT_X < o.right && p.y > o.top && p.y < o.bottom
  /** Is [p] in the Archon's Rest? */
  fun atRest(p: Vec2): Boolean = onSummit(p, SunstoneSummit.REST)
  /** Is [p] in Archon Solarius's Throne Sanctuary? */
  fun inThroneSanctuary(p: Vec2): Boolean = onSummit(p, SunstoneSummit.THRONE)
  // ---- Session 69: the Starfall Sanctum ----
  val starfallBox = Area(STARFALL_X, 0f, STARFALL_X + StarfallSanctum.W, StarfallSanctum.H)
  fun starfall(v: Vec2) = Vec2(STARFALL_X + v.x, v.y)
  val starfallArrival get() = starfall(StarfallSanctum.ARRIVAL)
  val starfallReturn get() = summit(SunstoneSummit.STAR_LIFT_RETURN)
  private fun inStarfall(p: Vec2, o: Area): Boolean = p.x >= STARFALL_X && p.x < STAR_ROAD_X && p.x - STARFALL_X > o.left && p.x - STARFALL_X < o.right && p.y > o.top && p.y < o.bottom
  /** Is [p] in the Astronomer's Lee? */
  fun inLee(p: Vec2): Boolean = inStarfall(p, StarfallSanctum.LEE)
  /** Is [p] on Star-Seer Aelira's dais? */
  fun onDais(p: Vec2): Boolean = inStarfall(p, StarfallSanctum.DAIS)
  // ---- Session 70: the Astral Causeway ----
  val starRoadBox = Area(STAR_ROAD_X, 0f, STAR_ROAD_X + AstralCauseway.W, AstralCauseway.H)
  fun starRoad(v: Vec2) = Vec2(STAR_ROAD_X + v.x, v.y)
  val starRoadArrival get() = starRoad(AstralCauseway.ARRIVAL)
  private fun onStarRoad(p: Vec2, o: Area): Boolean = p.x >= STAR_ROAD_X && p.x < OBSERVATORY_X && p.x - STAR_ROAD_X > o.left && p.x - STAR_ROAD_X < o.right && p.y > o.top && p.y < o.bottom
  /** Is [p] in the Starlight Sanctuary? */
  fun inStarSanctuary(p: Vec2): Boolean = onStarRoad(p, AstralCauseway.SANCTUARY)
  /** Is [p] on Lord Malakor's altar? */
  fun onAltar(p: Vec2): Boolean = onStarRoad(p, AstralCauseway.ALTAR)
  // ---- Session 71: the Star-Crown Observatory ----
  val observatoryBox = Area(OBSERVATORY_X, 0f, OBSERVATORY_X + StarCrownObservatory.W, StarCrownObservatory.H)
  fun observatory(v: Vec2) = Vec2(OBSERVATORY_X + v.x, v.y)
  val observatoryArrival get() = observatory(StarCrownObservatory.ARRIVAL)
  private fun inObservatory(p: Vec2, o: Area): Boolean = p.x >= OBSERVATORY_X && p.x < HALLS_X && p.x - OBSERVATORY_X > o.left && p.x - OBSERVATORY_X < o.right && p.y > o.top && p.y < o.bottom
  /** Is [p] on the Firmament Porch? */
  fun onPorch(p: Vec2): Boolean = inObservatory(p, StarCrownObservatory.PORCH)
  /** Is [p] before the Star-Crown Throne? */
  fun atStarCrown(p: Vec2): Boolean = inObservatory(p, StarCrownObservatory.THRONE)
  /** The Throne's floor on the map. */
  val starCrownFloor: Area = StarCrownObservatory.THRONE.let { Area(OBSERVATORY_X + it.left, it.top, OBSERVATORY_X + it.right, it.bottom) }
  /**
   * Session 95: is [p] in a town: Oakhaven Watch, the Lantern-Hold, the Hearth Outpost or the Astronomer's Lee? Each has a trader, a forge, a stash and a hearth, and a hero may sell from the
   * Pack there. The later regions' other safe corners ([inSanctuary]) are resting places, not towns.
   */
  fun isTown(p: Vec2): Boolean = zoneAt(p).safe || inOutpost(p) || inLee(p)
  /** Session 95: the name of a town that is only a corner of its region, else null. */
  fun townName(p: Vec2): String? = if (inOutpost(p)) "The Hearth Outpost" else if (inLee(p)) "The Astronomer's Lee" else null
  /** Session 95: the towns' hearths, all of which warm a hero alike (only Oakhaven's did). */
  val townHearths: List<Vec2> by lazy { fixedNpcs.filter { it.kind == NpcKind.CAMPFIRE && isTown(it.pos) }.map { it.pos } }
  /** A safe corner of one of Act III's or IV's regions: no creature sets foot there, notices a hero in it, or shoots into it. */
  fun inSanctuary(p: Vec2): Boolean = inOutpost(p) || onLanding(p) || atRest(p) || inLee(p) || inStarSanctuary(p) || onPorch(p)
  /** [p], a body of radius [r], put back outside whichever sanctuary it has strayed into. */
  fun pushOutOfSanctuary(p: Vec2, r: Float): Vec2 = when {
    inOutpost(p) -> Vec2(SPIRE_X + SunstoneApproach.OUTPOST.right + r, p.y)
    onLanding(p) -> ClockworkBelfry.LANDING.let { o -> Vec2(p.x, if (p.y > (o.top + o.bottom) / 2f) o.bottom + r else o.top - r) }
    inLee(p) -> Vec2(STARFALL_X + StarfallSanctum.LEE.right + r, p.y)
    inStarSanctuary(p) -> Vec2(STAR_ROAD_X + AstralCauseway.SANCTUARY.right + r, p.y)
    onPorch(p) -> Vec2(OBSERVATORY_X + StarCrownObservatory.PORCH.right + r, p.y)
    atRest(p) -> SunstoneSummit.REST.let { o -> Vec2(p.x, if (p.y > (o.top + o.bottom) / 2f) o.bottom + r else o.top - r) }
    else -> p
  }
  /** Session 60: every Smooth-Patrolling Track Trap: Act II's Geode-Wheels and Act III's Sunstone Pendulums. They never stop (but for the Runesaw Halls' blades, [stilled]). */
  val tracks: List<TrackTrap> = Deepdelve.tracks(GALLERY_X, VAULTS_X) + SunstoneApproach.tracks(SPIRE_X) + ClockworkBelfry.tracks(BELFRY_X) + SunstoneSummit.tracks(SUMMIT_X) +
    RunesawHalls.tracks(HALLS_X) + GildedMews.tracks(MEWS_X)
  /** Where a saved game wakes a hero whose Act has this hub ([Waystone.hub]). */
  fun resumeSpot(hub: Waystone): Vec2 = if (hub == Waystone.OAKHAVEN) heroSpawn else waystoneArrival(hub)
  val vaultsArrival get() = vaults(Deepdelve.VAULTS_ARRIVAL)
  /** Back out of the Root-Vaults, across the Mycelium's bridge. */
  val vaultsReturn get() = mycelium(Deepdelve.VAULTS_RETURN)
  /** The Hollow Throne's four stone islands, among the spikes. */
  val throneIslands: List<Area> = Deepdelve.ISLANDS.map { Area(THRONE_X + it.left, it.top, THRONE_X + it.right, it.bottom) }
  /** Session 49: back out of the Sunken Mycelium (Session 79: by the Runesaw Halls' lower gate) and of the Hollow Throne (by its archway). */
  val myceliumReturn get() = halls(RunesawHalls.GATE_RETURN)
  val throneReturn get() = vaults(Deepdelve.VAULT_THRONE_RETURN)
  val myceliumArrival get() = mycelium(Deepdelve.MYCELIUM_ARRIVAL)
  val throneArrival get() = throne(Deepdelve.THRONE_ARRIVAL)
  /** Session 49: which Sluice-Valves are turned (a bit each; the engine keeps it with the hero's [com.example.froddom.domain.Act2State]). */
  var valveMask = 0
    private set
  val canalDrained: Boolean get() = valveMask == (1 shl Deepdelve.VALVES.size) - 1
  /** A turned valve stills its catwalk's spikes; the last drains the canal and brings the sunken bridge up out of the water. */
  fun setValves(mask: Int) {
    if (mask == valveMask) return
    val drained = canalDrained
    valveMask = mask
    if (canalDrained != drained) groundVersion++
    trapCache = null
  }
  /** Is tile ([ix], [iy]) part of the sunken bridge? */
  fun isBridgeTile(ix: Int, iy: Int): Boolean = Deepdelve.BRIDGE.let { r -> ix - MYCELIUM_X.toInt() in r[0] until r[2] && iy in r[1] until r[3] }
  fun hold(v: Vec2) = Vec2(DEEP_X + v.x, v.y)
  fun wilds(v: Vec2) = Vec2(WILDS_X + v.x, v.y)
  fun gallery(v: Vec2) = Vec2(GALLERY_X + v.x, v.y)
  /** The Descent Stair in Vane's Court antechamber (the hall's north-east corner), and where the Hold's stair sets the hero back down. */
  val descentStair = Vec2(COURT_X + 7.9f, 2.1f)
  val descentReturn = Vec2(COURT_X + 6.6f, 3.6f)
  val holdArrival get() = hold(Deepdelve.HOLD_ARRIVAL)
  val holdStair get() = hold(Deepdelve.HOLD_STAIR)
  val pipHome get() = hold(Deepdelve.PIP_HOME)
  val holdHearth get() = hold(Deepdelve.HEARTH)
  val wildsArrival get() = wilds(Deepdelve.WILDS_ARRIVAL)
  val galleryArrival get() = gallery(Deepdelve.GALLERY_ARRIVAL)
  val watchpost get() = wilds(Deepdelve.WATCHPOST)
  val deepGate get() = gallery(Deepdelve.DEEP_GATE)
  /** Quest V's cavern road, in world tiles. */
  val pipRoad: List<Vec2> get() = Deepdelve.ROAD.map { wilds(it) }
  /** The Hold's lantern pools (drawing only). */
  val holdLanterns: List<Vec2> get() = Deepdelve.HOLD_LANTERNS.map { hold(it) }

  val overworld = Area(0f, 0f, BRIAR_WIDTH, height)
  val causeway = Area(CAUSEWAY_X, 0f, CAUSEWAY_X + CAUSEWAY_W, CLASSIC_H)
  val crypts = Area(CRYPT_X, 0f, CRYPT_X + CRYPT_W, height)
  val den = Area(DEN_X, 0f, DEN_X + LairLayout.LAIR_W, CLASSIC_H)
  val sanctum = Area(SANCTUM_X, 0f, SANCTUM_X + LairLayout.LAIR_W, CLASSIC_H)
  val foundry = Area(FOUNDRY_X, 0f, FOUNDRY_X + FOUNDRY_W, height)
  val highroad = Area(HIGHROAD_X, 0f, HIGHROAD_X + HIGHROAD_W, height)
  val works = Area(WORKS_X, 0f, WORKS_X + LairLayout.LAIR_W, CLASSIC_H)
  val court = Area(COURT_X, 0f, COURT_X + LairLayout.LAIR_W, CLASSIC_H)

  /** Session 29: the optional side cellars, one per [ZoneDressing.ZONES], stacked in their own column. */
  val cellars: List<Cellar> = ZoneDressing.ZONES.mapIndexed { i, region ->
    Cellar(i, region, CELLAR_ZONES[i], Area(CELLAR_X, i * Cellar.H, CELLAR_X + Cellar.W, (i + 1) * Cellar.H))
  }
  /** The stone crypt door of [c], and where the hero stands after climbing back out. */
  fun cellarDoor(c: Cellar): Vec2 = regionMap(c.region)!!.site(SiteRole.CELLAR).center + Vec2(0f, -1.5f)
  fun cellarReturn(c: Cellar): Vec2 = cellarDoor(c) + Vec2(0f, 1.8f)

  /** Session 29: each region's mini-event clearing: a Cursed Blight Totem or a Gilded Ambush Chest, alternating from a per-hero start. */
  val events: List<Npc> = ZoneDressing.ZONES.mapIndexed { i, z ->
    Npc(if ((i + seed).mod(2) == 0) NpcKind.BLIGHT_TOTEM else NpcKind.GILDED_CHEST, regionMap(z)!!.site(SiteRole.EVENT).center, i)
  }

  // ---- Session 39: timed floor traps ----
  /** Which side cellars ([cellars] index) are laid out as Trial Gauntlets just now (the engine rolls them with each layout). */
  private val trials = BooleanArray(ZoneDressing.ZONES.size)
  fun isTrial(c: Cellar): Boolean = trials[c.index]
  /** Lays [c] out as a Trial Gauntlet or not (Session 42: always the L of a travelling wave and a checkerboard). */
  fun setTrial(c: Cellar, on: Boolean) {
    if (trials[c.index] == on) return
    trials[c.index] = on
    trapCache = null
  }
  /** The fixed gauntlets: the Abbey Causeway's east bridge and the Inquisitor's Court antechamber. Never any in a Rift. */
  private val fixedTraps: List<FloorTrap> by lazy {
    Traps.causewayGauntlet(CAUSEWAY_X, ActPacing.CAUSEWAY.last) + Traps.courtGauntlet(COURT_X, ActPacing.bossLevel(StoryAct.IV)) +
      Traps.provingGround(PROVING_X, ProvingGround.LEVEL) + Deepdelve.CHECKER.let { c ->
        // Session 49: the Hollow Throne's antechamber, plates from wall to wall.
        Traps.checkerboard(
          THRONE_X + c.left, c.top, ((c.bottom - c.top) / Traps.PLATE).toInt(), ((c.right - c.left) / Traps.PLATE).toInt(), Traps.PLATE,
          ActPacing.ACT_V_THRONE.first, Traps.Heading.EAST,
        ).filter { t -> throneIslands.none { it.has(t.center) } } // Session 52: but for the four islands
      }
  }
  /** Session 49: the Sunken Mycelium's three catwalks, by valve. */
  private val catwalks: List<List<FloorTrap>> by lazy {
    Deepdelve.CATWALKS.map { plates -> Traps.rollingWave(plates.map { Area(MYCELIUM_X + it.left, it.top, MYCELIUM_X + it.right, it.bottom) }, ActPacing.ACT_V_MYCELIUM.first) }
  }
  private fun buildTraps(): List<FloorTrap> =
    fixedTraps + catwalks.filterIndexed { i, _ -> valveMask and (1 shl i) == 0 }.flatten() + cellars.filter { trials[it.index] }.flatMap { Traps.cellarGauntlet(it, it.zone.levels.last) }
  private var trapCache: List<FloorTrap>? = null
  /** Session 41: traps laid by hand (tests only: the fire jets no longer appear in any layout). */
  private val extraTraps = ArrayList<FloorTrap>()
  internal fun addTestTrap(t: FloorTrap) { extraTraps += t; trapCache = null }
  /** Every timed floor trap in the world now. */
  val traps: List<FloorTrap> get() = trapCache ?: (buildTraps() + visionExtras.traps + extraTraps).also { trapCache = it }
  fun trapsIn(z: Zone): List<FloorTrap> = traps.filter { zoneAt(it.center) == z }

  /** Session 42: the centre line through each dog-leg gauntlet (the Causeway's, the Court's, and a Trial cellar's). */
  val causewayCourse: Traps.Course get() = Traps.causewayCourse(CAUSEWAY_X)
  val courtCourse: Traps.Course get() = Traps.courtCourse(COURT_X)
  fun cellarCourse(c: Cellar): Traps.Course = Traps.cellarCourse(c)
  /** Session 43: the Proving Ground's three courses. */
  val provingCourses: List<Traps.Course> get() = Traps.provingCourses(PROVING_X)
  /** Session 43: the slow guards' beats on Course 3's two landings (each walks there and back). */
  val provingPatrols: List<List<Vec2>> get() = ProvingGround.PATROLS.map { beat -> beat.map { it + Vec2(PROVING_X, 0f) } }

  // ---- Boss Lairs ----
  private val lairPortals = mapOf(
    Lair.ROOT_DEN to bossArena,
    Lair.OSSUARY_SANCTUM to abbotHall,
    Lair.FOREMANS_WORKS to foundryPortal,
    Lair.INQUISITORS_COURT to highroadPortal,
  )
  private val lairOrigins = mapOf(Lair.ROOT_DEN to DEN_X, Lair.OSSUARY_SANCTUM to SANCTUM_X, Lair.FOREMANS_WORKS to WORKS_X, Lair.INQUISITORS_COURT to COURT_X)
  private val lairLayouts = Lair.entries.associateWith { l ->
    val portal = lairPortals.getValue(l)
    LairLayout(l, lairOrigins.getValue(l), Vec2(portal.x - 2.6f, portal.y))
  }
  fun lair(l: Lair): LairLayout = lairLayouts.getValue(l)
  fun lairPortal(l: Lair): Vec2 = lairPortals.getValue(l)
  fun lairAt(p: Vec2): Lair? = Lair.entries.firstOrNull { it.zone == zoneAt(p) }

  private val sealed = mutableSetOf<Lair>()
  fun isSealed(l: Lair) = l in sealed
  /** Closes (or opens) a lair's gate. The engine seals it while the boss fight is on. */
  fun setSealed(l: Lair, on: Boolean) { if (if (on) sealed.add(l) else sealed.remove(l)) groundVersion++ }

  /**
   * Session 86: goes up whenever a tile of the ground changes: a lair's gate closes or opens, the Mycelium's canal drains or fills, a Rift or a Vision is
   * carved. Whatever is worked out once from the ground ([BogPools], the renderer's painted squares) is good for one version of it. The rest never moves.
   */
  var groundVersion = 0
    private set
  /** Session 86: the bog puddles found so far. */
  internal val bogs = BogPools.Found()

  // ---- Golden Town Portals (Session 6): open in a lair's arena from the boss's death until it returns ----
  private val townPortals = mutableSetOf<Lair>()
  /** Session 16: where each open portal stands (offset from the boss's death spot and its loot); else the layout's spot. */
  private val townPortalSpots = mutableMapOf<Lair, Vec2>()
  fun townPortalOpen(l: Lair) = l in townPortals
  fun townPortalPos(l: Lair): Vec2 = townPortalSpots[l] ?: lair(l).townPortal
  fun setTownPortal(l: Lair, open: Boolean, at: Vec2? = null) {
    val moved = open && at != null && townPortalSpots[l] != at
    if (open && at != null) townPortalSpots[l] = at
    if (!open) townPortalSpots.remove(l)
    val changed = if (open) townPortals.add(l) else townPortals.remove(l)
    if (changed || moved) rebuildNpcs()
  }

  /** Session 96: the golden portals of Acts II-IV's fallen bosses: where each stands. It leads to the town of the Act it stands in. */
  private var bossPortals: List<Npc> = emptyList()
  fun setBossPortals(at: List<Vec2>) {
    val next = at.map { Npc(NpcKind.BOSS_PORTAL, it, Waystone.hub(zoneAt(it).actTab).ordinal) }
    if (next != bossPortals) { bossPortals = next; rebuildNpcs() }
  }

  /** Session 30: does way out [n] stand on its area's west side? Its stair then climbs left, toward that border. */
  fun leadsWest(n: Npc): Boolean = areaAt(n.pos).let { n.pos.x < (it.left + it.right) / 2f }

  // ---- Session 30: the hero's own Town Portal: its end out in the wilds, and the Return Portal it leaves in the square ----
  /** Session 64: on the road just inside the North Gate, a few steps from the waystone and out of every station's reach. */
  val returnPortalSpot = Vec2(12.9f, 14.55f)
  /** Where a portal sets the hero down at home: at its other end, out of the campfire's reach (a rest would close it). */
  val returnPortalArrival = returnPortalSpot + Vec2(0f, 1.2f)
  /** Where the portal the hero opened in the field stands (null: none; a slain boss's Golden Portal is the lair's own). */
  var fieldPortal: Vec2? = null
    private set
  /** Where Oakhaven's Return Portal leads, or null while there is none. */
  var returnPortalTo: Vec2? = null
    private set

  fun setHeroPortal(field: Vec2?, returnTo: Vec2?) {
    if (field == fieldPortal && returnTo == returnPortalTo) return
    val moved = field != fieldPortal || (returnTo == null) != (returnPortalTo == null)
    val hub = heroPortalHub
    fieldPortal = field
    returnPortalTo = returnTo
    if (moved || hub != heroPortalHub) rebuildNpcs()
  }

  /** Session 88: the hub the hero's portal leads to: that of the Act it was cast in ([Waystone.hub]), as for waking after a death. It was the Lantern-Hold for every Act past the first. */
  val heroPortalHub: Waystone get() = returnPortalTo?.let { Waystone.hub(zoneAt(it).actTab) } ?: Waystone.OAKHAVEN
  /** Session 49: the hub end of the hero's portal, and where stepping home through it sets them down. */
  val hubPortalSpot: Vec2 get() = when (heroPortalHub) {
    Waystone.DEEPDELVE -> hold(Deepdelve.HOLD_PORTAL)
    Waystone.SUNSTONE_APPROACH -> spire(SunstoneApproach.PORTAL)
    Waystone.STARFALL_SANCTUM -> starfall(StarfallSanctum.PORTAL)
    else -> returnPortalSpot
  }
  val hubPortalArrival: Vec2 get() = hubPortalSpot + Vec2(0f, 1.2f)

  private fun heroPortalNpcs(): List<Npc> =
    listOfNotNull(fieldPortal?.let { Npc(NpcKind.FIELD_PORTAL, it) }, returnPortalTo?.let { Npc(NpcKind.RETURN_PORTAL, hubPortalSpot) })

  /** Fixed NPCs, the dressing's chests and shrines, open Town Portals and the Rift's portals. */
  private fun rebuildNpcs() {
    npcs = fixedNpcs + dressingNpcs(dressing) + townPortalNpcs() + bossPortals + heroPortalNpcs() + riftExits + visionExits + visionExtras.npcs
  }

  // ---- Session 13: the Shattered Crown Rift box ----
  /** The current Rift's rooms and corridors (absolute tile rects), empty when no Rift is open. */
  var riftRooms: List<IntArray> = emptyList()
    private set
  /** The open Rift's biome, for the renderer (null when none is open). */
  var riftBiome: RiftBiome? = null
    private set
  private var riftExits: List<Npc> = emptyList()
  /** Session 74: the open Rift's worn ground (null when none is, or when a test laid bare rooms). */
  var riftMap: OrganicMap? = null
    private set
  /** Session 74: the open Vision's ground and tileset. */
  var visionMap: OrganicMap? = null
    private set
  /** Session 99: and its realm, whose light and air it has. */
  var visionRealm: VisionRealm? = null
    private set
  var visionBiome: VisionBiome? = null
    private set
  private var visionProps: List<Obstacle> = emptyList()
  private var visionExits: List<Npc> = emptyList()
  /** Session 77: what a blueprint lays in the open Vision besides its ground, camps and props. */
  var visionExtras: VisionExtras = VisionExtras.NONE
    private set

  /** Lays [map] in the Vision box with [props] standing on it; nulls make it rock again. */
  fun buildVision(map: OrganicMap?, biome: VisionBiome?, props: List<Obstacle> = emptyList(), extras: VisionExtras = VisionExtras.NONE, realm: VisionRealm? = biome?.realm) {
    for (x in VISION_X.toInt() until (VISION_X + OrganicGen.W).toInt()) {
      val col = dungeonFloor[x - BRIAR_WIDTH.toInt()]
      for (y in col.indices) col[y] = map?.isFloor(x, y) == true
    }
    groundVersion++
    visionMap = map
    visionBiome = biome
    visionRealm = realm
    visionProps = props
    if (extras.traps.isNotEmpty() || visionExtras.traps.isNotEmpty()) trapCache = null
    visionExtras = extras
    obstacles = everyObstacle()
    rebuildNpcs()
  }

  fun setVisionExits(entrance: Vec2?, victory: Vec2?) {
    visionExits = listOfNotNull(entrance?.let { Npc(NpcKind.VISION_EXIT, it, 0) }, victory?.let { Npc(NpcKind.VISION_EXIT, it, 1) })
    rebuildNpcs()
  }

  /** Session 99: the open Vision's Astral Waystone Pads. */
  val visionPads: List<WaystonePad> get() = visionMap?.pads.orEmpty()

  /** The worn ground whose box holds column [ix], if any is laid there. */
  fun organicAt(ix: Int): OrganicMap? = if (ix >= VISION_X.toInt()) visionMap else if (ix >= RIFT_X.toInt() && ix < (RIFT_X + RIFT_W).toInt()) riftMap else null

  /** Session 74: the rock corner of floor tile ([ix], [iy]), cut at 45°. */
  fun bevelAt(ix: Int, iy: Int): Bevel = organicAt(ix)?.bevel(ix, iy) ?: Bevel.NONE

  /** The open floor nearest [p] where a body of [radius] stands clear of the walls. */
  fun openSpot(p: Vec2, radius: Float): Vec2 {
    fun fits(q: Vec2) = !isSolidAt(q) && listOf(Vec2(radius, 0f), Vec2(-radius, 0f), Vec2(0f, radius), Vec2(0f, -radius)).none { isSolidAt(q + it) }
    for (ring in 0..24) for (k in 0 until maxOf(1, ring * 6)) {
      val q = p + Vec2.fromAngle(k * 6.2832f / maxOf(1, ring * 6), ring * 0.5f)
      if (fits(q)) return resolve(q, radius)
    }
    return resolve(p, radius)
  }

  /**
   * Session 100: [openSpot] for a Vision's packs, the same to the last bit on every platform: it looks in [SureMath], nowhere on the edge of a tile, and takes only what is clear of the walls and
   * the props as it is, so that nothing has to be pushed ([resolve] is a chain of `Float` sums, and where one of them tips the other way a creature ends up somewhere else).
   */
  fun campSpot(p: Vec2, radius: Float): Vec2 {
    val r = radius.toDouble()
    val solid = visionProps.map { Triple(it.pos.x.toDouble(), it.pos.y.toDouble(), it.radius + r) } +
      visionExtras.npcs.filterNot { it.kind.airy }.map { Triple(it.pos.x.toDouble(), it.pos.y.toDouble(), it.kind.radius + r) }
    fun fits(q: Vec2): Boolean = solid.none { (x, y, min) -> (q.x - x) * (q.x - x) + (q.y - y) * (q.y - y) < min * min } && !isSolidAt(q) &&
      (0 until 8).none { k -> Pt.fromAngle(k * 0.7853981633974483, r).let { isSolidAt(Vec2((q.x + it.x).toFloat(), (q.y + it.y).toFloat())) } }
    if (fits(p)) return p
    for (ring in 1..24) for (k in 0 until ring * 6) {
      val way = Pt.fromAngle(k * 6.2832 / (ring * 6), ring * 0.5)
      val q = Vec2(SureMath.offEdge(p.x + way.x), SureMath.offEdge(p.y + way.y))
      if (fits(q)) return q
    }
    return p
  }

  /** Carves a Rift's floor (every other tile of the box is rock). An empty list seals the box again. */
  fun buildRift(rooms: List<IntArray>, biome: RiftBiome?, map: OrganicMap? = null) {
    val x0 = RIFT_X.toInt()
    val x1 = (RIFT_X + RIFT_W).toInt()
    for (x in x0 until x1) {
      val col = dungeonFloor[x - BRIAR_WIDTH.toInt()]
      for (y in 0 until CLASSIC_H.toInt()) col[y] = if (map != null) map.isFloor(x, y) else rooms.any { r -> x >= r[0] && x < r[2] && y >= r[1] && y < r[3] }
    }
    groundVersion++
    riftRooms = rooms
    riftMap = map
    riftBiome = biome
  }

  /** The Rift's portals: [entrance] (abandon the Rift) and, once the Guardian falls, [victory] (home). */
  fun setRiftExits(entrance: Vec2?, victory: Vec2?) {
    riftExits = listOfNotNull(entrance?.let { Npc(NpcKind.RIFT_EXIT, it, 0) }, victory?.let { Npc(NpcKind.RIFT_EXIT, it, 1) })
    rebuildNpcs()
  }
  private fun townPortalNpcs(): List<Npc> =
    Lair.entries.filter { it in townPortals }.map { Npc(NpcKind.TOWN_PORTAL, townPortalPos(it), it.ordinal) }
  /** The lair whose gate covers tile ([ix], [iy]), if any. */
  fun gateAt(ix: Int, iy: Int): Lair? = Lair.entries.firstOrNull { lair(it).isGateTile(ix, iy) }

  // ---- Ancient Waystones ----
  /** The wild regions' roadside sanctuaries, beside the main road (never on it). */
  val waysides: List<Wayside> = listOf(briarMap, abbeyMap, foundryMap, highroadMap).map { it.wayside }
  private fun wayStop(m: RegionMap) = m.wayside.stone
  private val waystonePositions = mapOf(
    // Session 18: just north of the fire, on the plaza's north rim beside the North Gate spoke.
    Waystone.OAKHAVEN to Vec2(15.9f, 17.4f),
    // Session 29: midway along each region's main road, before the Wing Warden (Briar Hollow has one too now).
    Waystone.SUNKEN_ABBEY to wayStop(abbeyMap),
    Waystone.COPPERMILL_FOUNDRY to wayStop(foundryMap),
    Waystone.KINGS_HIGHROAD to wayStop(highroadMap),
    Waystone.BRIAR_CROSSING to wayStop(briarMap),
    Waystone.ABBEY_CAUSEWAY to Vec2(CAUSEWAY_X + 6.5f, 15.6f),
    Waystone.DEEPDELVE to Vec2(DEEP_X, 0f) + Deepdelve.HOLD_WAYSTONE,
    Waystone.FUNGAL_WILDS to Vec2(WILDS_X, 0f) + Deepdelve.WILDS_WAYSTONE,
    Waystone.CRYSTAL_GALLERIES to Vec2(GALLERY_X, 0f) + Deepdelve.GALLERY_WAYSTONE,
    Waystone.SUNKEN_MYCELIUM to Vec2(MYCELIUM_X, 0f) + Deepdelve.MYCELIUM_WAYSTONE,
    Waystone.HOLLOW_THRONE to Vec2(THRONE_X, 0f) + Deepdelve.THRONE_WAYSTONE,
    Waystone.PETRIFIED_VAULTS to Vec2(VAULTS_X, 0f) + Deepdelve.VAULTS_WAYSTONE,
    Waystone.SUNSTONE_APPROACH to Vec2(SPIRE_X, 0f) + SunstoneApproach.WAYSTONE,
    Waystone.CLOCKWORK_BELFRY to Vec2(BELFRY_X, 0f) + ClockworkBelfry.WAYSTONE,
    Waystone.SPIRE_SUMMIT to Vec2(SUMMIT_X, 0f) + SunstoneSummit.WAYSTONE,
    Waystone.STARFALL_SANCTUM to Vec2(STARFALL_X, 0f) + StarfallSanctum.WAYSTONE,
    Waystone.ASTRAL_CAUSEWAY to Vec2(STAR_ROAD_X, 0f) + AstralCauseway.WAYSTONE,
    Waystone.STAR_CROWN to Vec2(OBSERVATORY_X, 0f) + StarCrownObservatory.WAYSTONE,
    Waystone.RUNESAW_HALLS to Vec2(HALLS_X, 0f) + RunesawHalls.WAYSTONE,
    Waystone.GILDED_MEWS to Vec2(MEWS_X, 0f) + GildedMews.WAYSTONE,
  )
  fun waystonePos(w: Waystone): Vec2 = waystonePositions.getValue(w)
  /** Where a warp to [w] sets the hero down: just south of the stone, within reach of it. */
  fun waystoneArrival(w: Waystone): Vec2 = waystonePos(w) + Vec2(0f, 1.6f)

  /** The NPCs and landmarks that never move. */
  val fixedNpcs: List<Npc> = listOf(
    Npc(NpcKind.ELDER, elder),
    // Session 17: in front of his stall's counter (he stood behind it, under the awning).
    Npc(NpcKind.QUARTERMASTER, quartermaster),
    Npc(NpcKind.CAMPFIRE, campfire),
    Npc(NpcKind.STASH, stash),
    Npc(NpcKind.BLACKSMITH, garrick),
    Npc(NpcKind.CRYPT_ENTRANCE, cryptDoor),
    Npc(NpcKind.CRYPT_EXIT, cryptStairs),
    Npc(NpcKind.FOUNDRY_GATE, foundryGate),
    Npc(NpcKind.FOUNDRY_EXIT, foundryStairs),
    Npc(NpcKind.HIGHROAD_GATE, highroadGate),
    Npc(NpcKind.HIGHROAD_EXIT, highroadExit),
    Npc(NpcKind.CAUSEWAY_EXIT, causewayExit),
    Npc(NpcKind.ABBEY_POSTERN, postern),
    Npc(NpcKind.RIFT_STONE, riftStone),
    Npc(NpcKind.ASTROLABE, astrolabe),
    Npc(NpcKind.PROVING_EXIT, provingExit),
    // Session 45: Act II. The Hold's stash, smith, trader and hearth are second instances (id 1) of Oakhaven's.
    Npc(NpcKind.DESCENT_STAIR, descentStair),
    Npc(NpcKind.HOLD_STAIR, hold(Deepdelve.HOLD_STAIR)),
    Npc(NpcKind.PIP, hold(Deepdelve.PIP_HOME)),
    Npc(NpcKind.STASH, hold(Deepdelve.HOLD_STASH), 1),
    Npc(NpcKind.BLACKSMITH, hold(Deepdelve.HOLD_SMITH), 1),
    Npc(NpcKind.QUARTERMASTER, hold(Deepdelve.HOLD_TRADER), 1),
    Npc(NpcKind.CAMPFIRE, hold(Deepdelve.HEARTH), 1),
    Npc(NpcKind.WILDS_TUNNEL, hold(Deepdelve.WILDS_TUNNEL)),
    Npc(NpcKind.GALLERY_TUNNEL, hold(Deepdelve.GALLERY_TUNNEL)),
    Npc(NpcKind.WILDS_EXIT, wilds(Deepdelve.WILDS_EXIT)),
    Npc(NpcKind.GALLERY_EXIT, gallery(Deepdelve.GALLERY_EXIT)),
    Npc(NpcKind.WATCHPOST, wilds(Deepdelve.WATCHPOST)),
    Npc(NpcKind.DEEP_GATE, gallery(Deepdelve.DEEP_GATE)),
    // Session 49: the finale.
    Npc(NpcKind.MYCELIUM_EXIT, mycelium(Deepdelve.MYCELIUM_EXIT)),
    Npc(NpcKind.VAULTS_GATE, mycelium(Deepdelve.VAULTS_GATE)),
    Npc(NpcKind.VAULTS_EXIT, vaults(Deepdelve.VAULTS_EXIT)),
    Npc(NpcKind.THRONE_GATE, vaults(Deepdelve.VAULT_THRONE_GATE)),
    Npc(NpcKind.THRONE_EXIT, throne(Deepdelve.THRONE_EXIT)),
    // Session 60: the way up to Act III, and the Hearth Outpost (the third hearth and stash).
    Npc(NpcKind.SUNSTONE_LIFT, hold(Deepdelve.SUN_LIFT)),
    Npc(NpcKind.RETURN_LIFT, spire(SunstoneApproach.LIFT)),
    Npc(NpcKind.JUNIPER, spire(SunstoneApproach.JUNIPER)),
    Npc(NpcKind.CAMPFIRE, spire(SunstoneApproach.HEARTH), 2),
    Npc(NpcKind.STASH, spire(SunstoneApproach.STASH), 2),
    Npc(NpcKind.QUARTERMASTER, spire(SunstoneApproach.TRADER), 2), // Session 95
    Npc(NpcKind.BLACKSMITH, spire(SunstoneApproach.SMITH), 2),
    // Session 61: the way up into the Belfry and back. Its landing has neither hearth (Session 88) nor stash (Session 93); the other stashes keep their ids.
    Npc(NpcKind.BELFRY_GATE, spire(SunstoneApproach.BELFRY_GATE)),
    Npc(NpcKind.BELFRY_EXIT, belfry(ClockworkBelfry.EXIT)),
    // Session 65: the last stair, the way back down, and the Archon's Rest's hearth and stash (the fifth).
    Npc(NpcKind.SUMMIT_GATE, mews(GildedMews.SUMMIT_GATE)),
    Npc(NpcKind.SUMMIT_EXIT, summit(SunstoneSummit.EXIT)),
    Npc(NpcKind.CAMPFIRE, summit(SunstoneSummit.HEARTH), 4),
    Npc(NpcKind.STASH, summit(SunstoneSummit.STASH), 4),
    // Session 69: the lift over the Astral Bridge and back, and the Sanctum's folk, hearth and stash (the sixth).
    Npc(NpcKind.STARLIGHT_LIFT, summit(SunstoneSummit.STAR_LIFT)),
    Npc(NpcKind.STARLIGHT_RETURN, starfall(StarfallSanctum.EXIT)),
    Npc(NpcKind.ASTRONOMER, starfall(StarfallSanctum.LYRA)),
    Npc(NpcKind.STAR_ROAD, starfall(StarfallSanctum.STAR_ROAD)),
    Npc(NpcKind.CAMPFIRE, starfall(StarfallSanctum.HEARTH), 5),
    Npc(NpcKind.STASH, starfall(StarfallSanctum.STASH), 5),
    Npc(NpcKind.QUARTERMASTER, starfall(StarfallSanctum.TRADER), 5), // Session 95
    Npc(NpcKind.BLACKSMITH, starfall(StarfallSanctum.SMITH), 5),
    Npc(NpcKind.RIFT_STONE, starfall(StarfallSanctum.RIFT_STONE), 5), // Session 96
    Npc(NpcKind.ASTROLABE, starfall(StarfallSanctum.ASTROLABE), 5),
    Npc(NpcKind.SUMMIT_PORTAL, summit(SunstoneSummit.SEAT) + THRONE_STEP),
    Npc(NpcKind.OBSERVATORY_PORTAL, observatory(StarCrownObservatory.SEAT) + THRONE_STEP),
    // Session 70: the arch back from the Astral Causeway, the one onward, and its sanctuary's hearth and stash (the seventh).
    Npc(NpcKind.STAR_ROAD_RETURN, starRoad(AstralCauseway.EXIT)),
    Npc(NpcKind.STAR_GATE, starRoad(AstralCauseway.STAR_GATE)),
    Npc(NpcKind.CAMPFIRE, starRoad(AstralCauseway.HEARTH), 6),
    Npc(NpcKind.STASH, starRoad(AstralCauseway.STASH), 6),
    // Session 71: the gate back from the Star-Crown Observatory, and its porch's hearth and stash (the eighth).
    Npc(NpcKind.STAR_GATE_RETURN, observatory(StarCrownObservatory.EXIT)),
    Npc(NpcKind.CAMPFIRE, observatory(StarCrownObservatory.HEARTH), 7),
    Npc(NpcKind.STASH, observatory(StarCrownObservatory.STASH), 7),
    // Session 79: the ways through the two mid-Act chapters.
    Npc(NpcKind.HALLS_EXIT, halls(RunesawHalls.EXIT)),
    Npc(NpcKind.LOWER_GATE, halls(RunesawHalls.GATE)),
    Npc(NpcKind.MEWS_GATE, belfry(ClockworkBelfry.SUMMIT_GATE)),
    Npc(NpcKind.MEWS_EXIT, mews(GildedMews.EXIT)),
  ) + RunesawHalls.BRAKES.mapIndexed { i, b -> Npc(NpcKind.RUNE_BRAKE, halls(b), i) } + Npc(NpcKind.SUN_STANDARD, mews(GildedMews.STANDARD)) +
    ClockworkBelfry.BELLS.mapIndexed { i, b -> Npc(NpcKind.CHIME_BELL, belfry(b), i) } + SunstoneApproach.BEACONS.mapIndexed { i, b -> Npc(NpcKind.SUNSTONE_BEACON, spire(b), i) } + Deepdelve.VALVES.mapIndexed { i, v -> Npc(NpcKind.SLUICE_VALVE, mycelium(v), i) } + Waystone.entries.map { Npc(NpcKind.WAYSTONE, waystonePos(it), it.ordinal) } +
    Lair.entries.map { Npc(NpcKind.LAIR_PORTAL, lairPortal(it), it.ordinal) } +
    Lair.entries.map { Npc(NpcKind.LAIR_EXIT, lair(it).exit, it.ordinal) } +
    cellars.map { Npc(NpcKind.CELLAR_DOOR, cellarDoor(it), it.index) } + cellars.map { Npc(NpcKind.CELLAR_EXIT, it.exit, it.index) } + events

  /**
   * Session 29: the Hollow's main road, from Oakhaven's plaza out of the east gate and past the waystone and Old Thornhide to the
   * thorn ring; the old Watch road from the North Gate to the crypt door; and every side trail. Fixed for a hero, like the map.
   */
  val trail: List<Vec2> = WildPaths.smooth(listOf(Vec2(14f, 20f), Vec2(22f, 20f), Vec2(29f, 20.5f), briarMap.site(SiteRole.ENTRANCE).center)) +
    briarMap.mainRoad.flatMap { it.path.drop(1) }
  val northRoad: List<Vec2> = WildPaths.smooth(
    listOf(
      Vec2(12.5f, 12.5f), Vec2(12.3f, 9.5f), Vec2(12f, 6.5f), Vec2(19f, 4.8f), Vec2(29f, 5.6f), Vec2(46f, 6.4f), Vec2(64f, 5.2f), Vec2(82f, 6.6f),
      Vec2(93f, 7.4f), Vec2(100f, 7.4f),
    ),
  )
  val sideTrails: List<List<Vec2>> = briarMap.links.filter { !it.main }.map { it.path } +
    // A spur from the Watch road's end down to the nearest glade.
    listOf(briarMap.sites.filter { !it.role.optional && it.role != SiteRole.WAYSTONE }.minByOrNull { it.center.dist(cryptReturn) }!!.center.let { c ->
      WildPaths.smooth(listOf(Vec2(100f, 7.4f), (Vec2(100f, 9f) + c) * 0.5f + Vec2(2f, 0f), c))
    })
  /** Every dirt path of the Hollow. */
  val paths: List<List<Vec2>> = listOf(trail, northRoad) + sideTrails
  val fenGaps: List<ClosedFloatingPointRange<Float>> = (listOf(64f) + paths.flatMap { path -> path.filter { abs(it.y - fenHedgeY) < 2.6f }.map { it.x } })
    .map { (it - FEN_GAP_HALF)..(it + FEN_GAP_HALF) }
  /** How far each overworld tile's middle is from the nearest path's centre line (up to [PATH_FIELD] tiles, else that). */
  private val pathField: Array<FloatArray> = Array(BRIAR_WIDTH.toInt()) { FloatArray(WORLD_H.toInt()) { PATH_FIELD } }.also { field ->
    for (path in paths) for (i in 0 until path.size - 1) {
      val a = path[i]
      val b = path[i + 1]
      for (x in (minOf(a.x, b.x) - PATH_FIELD).toInt().coerceAtLeast(0)..(maxOf(a.x, b.x) + PATH_FIELD).toInt().coerceAtMost(field.lastIndex)) {
        val col = field[x]
        for (y in (minOf(a.y, b.y) - PATH_FIELD).toInt().coerceAtLeast(0)..(maxOf(a.y, b.y) + PATH_FIELD).toInt().coerceAtMost(col.lastIndex)) {
          col[y] = minOf(col[y], CombatEngine.distToSegment(Vec2(x + 0.5f, y + 0.5f), a, b))
        }
      }
    }
  }
  /** Session 29: the Hollow's glades, tile by tile: sunnier grass on the ground, and lighter on the automap. */
  private val glades: Array<BooleanArray> = Array(BRIAR_WIDTH.toInt()) { x ->
    BooleanArray(WORLD_H.toInt()) { y -> Vec2(x + 0.5f, y + 0.5f).let { p -> briarMap.sites.any { it.center.dist(p) < it.halfW } } }
  }
  fun inGlade(ix: Int, iy: Int): Boolean = ix in glades.indices && iy in 0 until WORLD_H.toInt() && glades[ix][iy]
  private fun pathGap(p: Vec2): Float =
    pathField[floor(p.x).toInt().coerceIn(0, pathField.lastIndex)][floor(p.y).toInt().coerceIn(0, WORLD_H.toInt() - 1)]

  /**
   * Session 30: the Hollow's dense thickets: every tile that is neither near a trail nor part of a glade is solid woodland, so the
   * open ground is one winding shape with nothing empty to wander into. Part of the hero's map, like the trails (the trees in
   * it are [thicketWoods]).
   */
  private val thicket: Array<BooleanArray> = run {
    val w = BRIAR_WIDTH.toInt()
    val h = WORLD_H.toInt()
    fun open(x: Int, y: Int): Boolean {
      val p = Vec2(x + 0.5f, y + 0.5f)
      // The ragged edge: two slow waves, -1..1.
      val rag = 0.5f * sin(p.x * 0.37f + p.y * 0.21f + seed) + 0.5f * sin(p.y * 0.46f - p.x * 0.29f + seed * 2f)
      // Session 31: open grass all round the palisade, as far as the trees keep off it (see Palisade.crowdedBy).
      if (p.x < hub.right + 4f && p.y in (hub.top - 4.5f)..(hub.bottom + 4.5f)) return true
      if (x < 2 || y < 2 || x >= w - 2 || y >= h - 2) return pathGap(p) < 2.6f
      return pathGap(p) < 4.7f + 1.3f * rag || briarMap.sites.any { it.center.dist(p) < it.halfW + 1.9f + 1.4f * rag } ||
        briarMap.wayside.stone.dist(p) < 4.2f || cryptDoor.dist(p) < 6.5f
    }
    val solid = Array(w) { x -> BooleanArray(h) { y -> !open(x, y) } }
    /** The tiles joined to ([x], [y]) that are as solid as it is. */
    fun patch(x: Int, y: Int, seen: Array<BooleanArray>): List<Pair<Int, Int>> {
      val out = mutableListOf(x to y)
      seen[x][y] = true
      var i = 0
      while (i < out.size) {
        val (cx, cy) = out[i++]
        for ((nx, ny) in listOf(cx + 1 to cy, cx - 1 to cy, cx to cy + 1, cx to cy - 1)) {
          if (nx in 0 until w && ny in 0 until h && !seen[nx][ny] && solid[nx][ny] == solid[x][y]) { seen[nx][ny] = true; out += nx to ny }
        }
      }
      return out
    }
    // Clumps of a few tiles are no thicket; open pockets no trail reaches are filled in.
    Array(w) { BooleanArray(h) }.let { seen ->
      for (x in 0 until w) for (y in 0 until h) if (solid[x][y] && !seen[x][y]) patch(x, y, seen).let { if (it.size < 14) it.forEach { (a, b) -> solid[a][b] = false } }
    }
    val reached = Array(w) { BooleanArray(h) }.also { patch(22, 20, it) }
    for (x in 0 until w) for (y in 0 until h) if (!reached[x][y]) solid[x][y] = true
    solid
  }
  /** Is overworld tile ([ix], [iy]) solid woodland? */
  fun inThicket(ix: Int, iy: Int): Boolean = ix in thicket.indices && iy in 0 until WORLD_H.toInt() && thicket[ix][iy]
  /** Solid woodland with no open ground within a step: nothing but the crowns of its trees is ever seen there. */
  fun deepThicket(ix: Int, iy: Int): Boolean = (-1..1).all { dx -> (-1..1).all { dy -> inThicket(ix + dx, iy + dy) || ix + dx !in thicket.indices || iy + dy !in 0 until WORLD_H.toInt() } }

  /**
   * Cobblestone spokes inside the town walls (polylines). Session 18: the one street runs from the east gate
   * into the round plaza and out through the North Gate; the renderer draws it under the plaza disc, so
   * nothing crosses at the fire.
   */
  val hubPaths: List<List<Vec2>> = listOf(
    listOf(Vec2(22f, 20f), campfire, Vec2(12.5f, 12.5f)),
  )

  val lanterns: List<Vec2> = listOf(
    Vec2(11.0f, 13.4f), Vec2(14.2f, 13.4f), Vec2(17.4f, 13.7f), Vec2(17.8f, 25.6f),
    Vec2(11.4f, 25.6f),
  )

  /**
   * Session 13: the Abbey Causeway, causeway-local: the pilgrims' landing, a narrow bridge over the fen, the
   * drowned chapel ruins, a north mire and the sunken fen to the south, the east bridge and the gatehouse yard
   * before the Abbey postern.
   */
  private val causewayRooms: List<IntArray> = listOf(
    intArrayOf(1, 13, 12, 27),   // the pilgrims' landing
    intArrayOf(12, 18, 24, 22),  // west bridge
    intArrayOf(24, 8, 38, 32),   // drowned chapel ruins
    intArrayOf(27, 3, 35, 8),    // north mire
    intArrayOf(29, 32, 33, 38),  // fen stair
    intArrayOf(20, 38, 42, 50),  // the sunken fen
    intArrayOf(38, 19, 46, 21),  // east bridge (Session 41: two tiles wide; Session 42: stage 1, eight wave rows)
    intArrayOf(43, 1, 55, 8),    // the gatehouse yard (Session 42: north of the dog-leg)
    intArrayOf(46, 18, 49, 21),  // Session 42: the 3 × 3 stone landing at the corner
    intArrayOf(47, 8, 49, 18),   // Session 42: the north bridge, stage 2 (two tiles wide)
    intArrayOf(41, 18, 43, 19),  // Session 45: a 1-tile refuge alcove off the east bridge's north side
    intArrayOf(49, 12, 50, 14),  // Session 45: and one off the north bridge's east side
  )

  private fun offset(rooms: List<IntArray>, x: Float) = rooms.map { intArrayOf(it[0] + x.toInt(), it[1], it[2] + x.toInt(), it[3]) }

  private val causewayFloor = offset(causewayRooms, CAUSEWAY_X)

  /** Walkable tile-grid tiles, indexed from x = [BRIAR_WIDTH]. */
  private val dungeonFloor: Array<BooleanArray> = Array((width - BRIAR_WIDTH).toInt()) { BooleanArray(height.toInt()) }.also { floor ->
    val rooms = listOf(abbeyMap, foundryMap, highroadMap).flatMap { it.rooms } + lairLayouts.values.flatMap { l -> offset(l.rooms, l.originX) } +
      causewayFloor + cellars.flatMap { it.rooms } + offset(ProvingGround.ROOMS, PROVING_X) +
      offset(Deepdelve.HOLD_ROOMS, DEEP_X) + offset(Deepdelve.WILDS_ROOMS, WILDS_X) + offset(Deepdelve.GALLERY_ROOMS, GALLERY_X) +
      offset(Deepdelve.MYCELIUM_ROOMS, MYCELIUM_X) + offset(Deepdelve.THRONE_ROOMS, THRONE_X) +
      offset(Deepdelve.VAULTS_ROOMS, VAULTS_X) + offset(SunstoneApproach.ROOMS, SPIRE_X) + offset(ClockworkBelfry.ROOMS, BELFRY_X) + offset(SunstoneSummit.ROOMS, SUMMIT_X) + offset(StarfallSanctum.ROOMS, STARFALL_X) + offset(AstralCauseway.ROOMS, STAR_ROAD_X) + offset(StarCrownObservatory.ROOMS, OBSERVATORY_X) +
      offset(RunesawHalls.ROOMS, HALLS_X) + offset(GildedMews.ROOMS, MEWS_X)
    for (r in rooms) for (x in r[0] until r[2]) for (y in r[1] until r[3]) floor[x - BRIAR_WIDTH.toInt()][y] = true
    // Session 88: the rock left standing at either end of the sawblades' slots.
    val rock = offset(Deepdelve.GALLERY_ROCK, GALLERY_X) + offset(Deepdelve.VAULTS_ROCK, VAULTS_X) + offset(RunesawHalls.ROCK, HALLS_X)
    for (r in rock) for (x in r[0] until r[2]) for (y in r[1] until r[3]) floor[x - BRIAR_WIDTH.toInt()][y] = false
  }

  /** The tile-grid regions' paved ways: 2 on a main road, 1 on a side trail, 0 off them (the Highroad's cobbles, the automap's lines). */
  private val paving: Array<ByteArray> = Array((HIGHROAD_X + HIGHROAD_W - CRYPT_X).toInt()) { ByteArray(height.toInt()) }.also { pave ->
    for (m in listOf(abbeyMap, foundryMap, highroadMap)) for (l in m.links) {
      val mark: Byte = if (l.main) 2 else 1
      l.path.zipWithNext { a, b ->
        val half = (if (l.main) 2f else 1.1f) * WildPaths.width((a + b) * 0.5f)
        for (x in floor(minOf(a.x, b.x) - half).toInt()..floor(maxOf(a.x, b.x) + half).toInt()) for (y in floor(minOf(a.y, b.y) - half).toInt()..floor(maxOf(a.y, b.y) + half).toInt()) {
          val col = pave[x - CRYPT_X.toInt()]
          if (col[y] < mark && CombatEngine.distToSegment(Vec2(x + 0.5f, y + 0.5f), a, b) <= half) col[y] = mark
        }
      }
    }
  }

  /** Is tile ([ix], [iy]) on a region's road or side trail (any ground)? 2 main road, 1 side trail, 0 neither. */
  fun roadAt(ix: Int, iy: Int): Int {
    if (iy !in 0 until height.toInt() || ix < 0) return 0
    if (ix < BRIAR_WIDTH.toInt()) return if (pathField[ix][iy] < WildPaths.width(Vec2(ix + 0.5f, iy + 0.5f))) 2 else 0
    val x = ix - CRYPT_X.toInt()
    return if (x in paving.indices) paving[x][iy].toInt() else 0
  }

  /**
   * Session 32: where each [waysides] step meets its road, or null for a dais that stands alone. A step is only laid where it leads
   * somewhere you can see: straight from the kerb onto the nearest bit of the Hollow's dirt trail. The courtyard regions (the Abbey, the
   * Foundry and, since Session 36, the Highroad) give the stone its closed round dais and nothing else.
   */
  val waysideSteps: List<Vec2?> = waysides.map(::stepFrom)

  private fun stepFrom(w: Wayside): Vec2? {
    val reach = Wayside.RADIUS + Wayside.MAX_STEP
    if (w.stone.x >= BRIAR_WIDTH) return null
    var best: Vec2? = null
    for (path in paths) for (i in 0 until path.size - 1) {
      val (a, b) = path[i] to path[i + 1]
      val len = a.dist(b)
      for (k in 0..4) (a + (b - a).normalized() * (len * k / 4f)).let { if (best == null || it.dist(w.stone) < best!!.dist(w.stone)) best = it }
    }
    val road = best ?: return null
    // A little way in from the dirt's edge, so the last cobbles lie on the trail.
    val end = road + (w.stone - road).normalized() * (Wayside.DIRT_HALF * WildPaths.width(road) - 0.2f)
    return end.takeIf { it.dist(w.stone) in Wayside.RADIUS..reach }
  }

  /**
   * The fire braziers (Session 32; wall torches before): along underground walls that face a floor tile to their south, spaced out. Each
   * is the wall tile's spot; the brazier stands at the wall's foot ([brazierFeet]), clear of doors, stairs and portals.
   */
  val torches: List<Vec2> = buildList {
    for (lx in dungeonFloor.indices) for (ly in 0 until height.toInt() - 1) {
      if (!dungeonFloor[lx][ly] && dungeonFloor[lx][ly + 1] && (lx + ly) % 4 == 0) {
        val p = Vec2(BRIAR_WIDTH + lx + 0.5f, ly + 0.75f)
        // Session 42: none on a cellar's gauntlet wings, where a Trial lays its grates.
        val feet = brazierFeet(p)
        val onWing = cellars.any { c -> listOf(c.wing1, c.corner, c.wing2).any { w -> feet.x > w.left - 0.3f && feet.x < w.right + 0.3f && feet.y > w.top - 0.3f && feet.y < w.bottom + 0.3f } }
        // Session 49: nor on the Hollow Throne's checkerboard, which runs wall to wall.
        val onChecker = Deepdelve.CHECKER.let { c -> feet.x - THRONE_X in c.left..c.right && feet.y in c.top..c.bottom }
        // Nor on the Mycelium's sunken bridge or its trapped catwalks.
        val overWater = zoneAt(p) == Zone.SUNKEN_MYCELIUM && (isBridgeTile(feet.x.toInt(), feet.y.toInt()) || Deepdelve.CATWALKS.flatten().any { c ->
          feet.x - MYCELIUM_X in c.left - 0.3f..c.right + 0.3f && feet.y in c.top - 0.3f..c.bottom + 0.3f
        })
        // Session 52: nor behind an archway or a chest of the Root-Vaults.
        val taken = (Deepdelve.VAULTS_CHESTS + Deepdelve.VAULTS_PROPS.filter { it.second == CavePropKind.ARCH }.map { it.first }).any { vaults(it).dist(feet) < 1.9f }
        if (zoneAt(p).underground && !onWing && !onChecker && !overWater && !taken && fixedNpcs.none { it.pos.dist(p) < 1.9f }) add(p)
      }
    }
  }

  /** Where the brazier of torch spot [t] has its feet: on the floor, hard against the wall. */
  fun brazierFeet(t: Vec2): Vec2 = t + Vec2(0f, 0.5f)

  /** Session 86: the [waysides] (by index) whose dais or step the light of a brazier or lantern may touch (drawing only). */
  val firelitWaysides: Set<Int> by lazy {
    val fires = lanterns + torches.map(::brazierFeet)
    waysides.indices.filter { i ->
      val stone = waysides[i].stone
      fires.any { CombatEngine.distToSegment(it, stone, waysideSteps[i] ?: stone) < FIRELIGHT + Wayside.RADIUS + 0.5f }
    }.toSet()
  }

  /** Session 59: the caverns' north walls, tile by tile (drawing only; see [CavernRock]). */
  private val cavernRock: CavernRock by lazy { CavernRock(this) }

  /**
   * The row (1 at the floor) of tile ([ix], [iy]) in the stone north wall of an Act II cavern, or 0 if it isn't part of one. Session 57 built the
   * Lantern-Hold's; since Session 59 every cavern has one, up to the top of the map or to the floor above.
   */
  fun cavernRockRow(ix: Int, iy: Int): Int = cavernRock.row(ix, iy)

  /** Session 59: the soft light along those walls, never on a floor tile. */
  val wallLights: List<WallLight> by lazy { cavernRock.lights() }

  /** Session 50: the mine workings along the caverns' north walls (drawing only). */
  val wallProps: List<WallProp> by lazy { CavernWalls.lay(this) }

  private fun cw(x: Float, y: Float) = Vec2(CAUSEWAY_X + x, y)

  /** Everywhere a hero is set down or walks up to: camps keep [CAMP_CLEARANCE] tiles off these. */
  private val arrivals: List<Vec2> =
    fixedNpcs.map { it.pos } + Waystone.entries.map { waystoneArrival(it) } + listOf(cryptArrival, foundryArrival, highroadArrival, causewayArrival)

  private val briarNpcs: List<Vec2> = fixedNpcs.map { it.pos }.filter { it.x < BRIAR_WIDTH }

  /** The obstacles that never move: the town, the thorn ring, pillars, furnaces, ruins, the map's edge and the woods in sight of town. */
  val fixedObstacles: List<Obstacle> = buildObstacles(Random(seed)) +
    // Session 45: the solid stone pillars in the inner corner pocket of each of the Proving Ground S-bend's bends.
    Traps.PG_PILLARS.map { Obstacle(Vec2(PROVING_X + it.x, it.y), Traps.PG_PILLAR_RADIUS, ObstacleKind.PILLAR) } +
    // Session 45: the caverns' mushrooms, crystal spires and mine-carts.
    caveProps()

  private fun caveProps(): List<Obstacle> {
    fun kind(k: CavePropKind) = when (k) {
      CavePropKind.MUSHROOMS -> ObstacleKind.CAVE_MUSHROOMS
      CavePropKind.CRYSTAL -> ObstacleKind.CAVE_CRYSTAL
      CavePropKind.MINE_CART -> ObstacleKind.MINE_CART
      CavePropKind.SMITHY -> ObstacleKind.SMITHY
      CavePropKind.ANVIL -> ObstacleKind.ANVIL
      CavePropKind.FORGE -> ObstacleKind.FORGE
      CavePropKind.STALL -> ObstacleKind.STALL
      CavePropKind.CRATE -> ObstacleKind.STORE_CRATE
      CavePropKind.BARREL -> ObstacleKind.STORE_BARREL
      CavePropKind.LANTERN -> ObstacleKind.LANTERN
      CavePropKind.ARCH -> ObstacleKind.PETRIFIED_ARCH
      CavePropKind.STAR_CRYSTAL -> ObstacleKind.STAR_CRYSTAL
    }
    return (Deepdelve.HOLD_PROPS + Deepdelve.SMITH_PROPS + Deepdelve.TRADER_PROPS).mapIndexed { i, (p, k) -> Obstacle(Vec2(DEEP_X, 0f) + p, k.radius, kind(k), i) } +
      Deepdelve.WILDS_PROPS.mapIndexed { i, (p, k) -> Obstacle(Vec2(WILDS_X, 0f) + p, k.radius, kind(k), i) } +
      Deepdelve.GALLERY_PROPS.mapIndexed { i, (p, k) -> Obstacle(Vec2(GALLERY_X, 0f) + p, k.radius, kind(k), i) } +
      Deepdelve.MYCELIUM_PROPS.mapIndexed { i, (p, k) -> Obstacle(Vec2(MYCELIUM_X, 0f) + p, k.radius, kind(k), i) } +
      Deepdelve.THRONE_PROPS.mapIndexed { i, (p, k) -> Obstacle(Vec2(THRONE_X, 0f) + p, k.radius, kind(k), i) } +
      Deepdelve.VAULTS_PROPS.mapIndexed { i, (p, k) -> Obstacle(vaults(p), k.radius, kind(k), i) } +
      SunstoneApproach.TOWN_PROPS.mapIndexed { i, (p, k) -> Obstacle(spire(p), k.radius, kind(k), i) } + StarfallSanctum.TOWN_PROPS.mapIndexed { i, (p, k) -> Obstacle(starfall(p), k.radius, kind(k), i) } + // Session 95
      SunstoneApproach.PROPS.mapIndexed { i, (p, k) -> Obstacle(spire(p), k.radius, kind(k), i) } + SunstoneApproach.PILLARS.mapIndexed { i, p -> Obstacle(spire(p), 0.5f, ObstacleKind.PILLAR, i) } +
      ClockworkBelfry.PROPS.mapIndexed { i, (p, k) -> Obstacle(belfry(p), k.radius, kind(k), i) } + ClockworkBelfry.PILLARS.mapIndexed { i, p -> Obstacle(belfry(p), 0.5f, ObstacleKind.PILLAR, i) } +
      SunstoneSummit.PROPS.mapIndexed { i, (p, k) -> Obstacle(summit(p), k.radius, kind(k), i) } + SunstoneSummit.PILLARS.mapIndexed { i, p -> Obstacle(summit(p), 0.5f, ObstacleKind.PILLAR, i) } +
      StarfallSanctum.PROPS.mapIndexed { i, (p, k) -> Obstacle(starfall(p), k.radius, kind(k), i) } + StarfallSanctum.PILLARS.mapIndexed { i, p -> Obstacle(starfall(p), 0.5f, ObstacleKind.PILLAR, i) } +
      AstralCauseway.PROPS.mapIndexed { i, (p, k) -> Obstacle(starRoad(p), k.radius, kind(k), i) } + AstralCauseway.PILLARS.mapIndexed { i, p -> Obstacle(starRoad(p), 0.5f, ObstacleKind.PILLAR, i) } +
      StarCrownObservatory.PROPS.mapIndexed { i, (p, k) -> Obstacle(observatory(p), k.radius, kind(k), i) } + StarCrownObservatory.PILLARS.mapIndexed { i, p -> Obstacle(observatory(p), 0.5f, ObstacleKind.PILLAR, i) } +
      Obstacle(observatory(StarCrownObservatory.SEAT), 1.5f, ObstacleKind.STAR_THRONE) +
      RunesawHalls.PROPS.mapIndexed { i, (p, k) -> Obstacle(halls(p), k.radius, kind(k), i) } +
      GildedMews.PROPS.mapIndexed { i, (p, k) -> Obstacle(mews(p), k.radius, kind(k), i) } + GildedMews.PILLARS.mapIndexed { i, p -> Obstacle(mews(p), 0.5f, ObstacleKind.PILLAR, i) } +
      tracks.flatMap { it.posts }.distinct().map { Obstacle(it, TrackTrap.POST_RADIUS, ObstacleKind.SUN_POST) } // Session 88: the pendulums' archways
  }

  /**
   * Session 30: the trees of the [thicket]s, fixed like them: close-set trunks and berry bushes all along their edge, big crowns
   * touching behind it. Stands of pine, oak and golden oak run into each other.
   */
  val thicketWoods: List<Obstacle> = run {
    val rnd = Random(seed * 31L + 17L)
    val out = mutableListOf<Obstacle>()
    val standing = HashMap<Int, MutableList<Obstacle>>()
    fun key(x: Float, y: Float) = (x / 4f).toInt() * 100 + (y / 4f).toInt()
    fun plant(o: Obstacle) { standing.getOrPut(key(o.pos.x, o.pos.y)) { mutableListOf() } += o }
    fixedObstacles.forEach { if (it.pos.x < BRIAR_WIDTH) plant(it) }
    val tiles = thicket.indices.flatMap { x -> thicket[x].indices.filter { thicket[x][it] }.map { x to it } }.shuffled(rnd)
    // The edge first, so it is always closed.
    for ((x, y) in tiles.sortedBy { (x, y) -> deepThicket(x, y) }) {
      val deep = deepThicket(x, y)
      val p = Vec2(x + 0.5f + (rnd.nextFloat() - 0.5f) * 0.6f, y + 0.5f + (rnd.nextFloat() - 0.5f) * 0.6f)
      val bush = !deep && rnd.nextFloat() < 0.28f
      val r = if (deep) 0.74f + rnd.nextFloat() * 0.2f else if (bush) 0.46f + rnd.nextFloat() * 0.12f else 0.5f + rnd.nextFloat() * 0.26f
      val apart = if (deep) 1.5f else 1.05f
      if ((-1..1).any { dx -> (-1..1).any { dy -> standing[key(p.x + dx * 4f, p.y + dy * 4f)]?.any { it.pos.dist(p) < apart } == true } }) continue
      val stand = sin(p.x * 0.13f + p.y * 0.07f + seed) + sin(p.y * 0.17f - p.x * 0.05f + seed * 3f) + rnd.nextFloat() * 1.2f - 0.6f
      val kind = if (bush) ObstacleKind.BUSH else if (stand > 0.35f) ObstacleKind.PINE else ObstacleKind.TREE
      val o = Obstacle(p, r, kind, if (stand < -1f) 2 else rnd.nextInt(if (rnd.nextInt(6) == 0) 3 else 2))
      if (!palisade.crowdedBy(o)) out += o.also(::plant)
    }
    out
  }

  /**
   * Session 29: a creature camp of the wild regions: who stands in it, and which glade it calls home (its [site] in the region's
   * map). [first] is its first creature's index in [spawns]. Session 30: a trail patrol has a [beat] instead, the trail it
   * walks, and clearing guards take the glades the other camps leave empty.
   */
  private class Camp(val zone: Zone, val types: List<EnemyType>, val patrol: Boolean = false, val guard: Boolean = false) {
    var first = 0
    lateinit var site: Site
    var beat: List<Vec2>? = null
  }
  /** Session 30: the trail spawn [i] patrols, or null for everyone who keeps to their camp. */
  fun beatOf(i: Int): List<Vec2>? = beats[i]
  private val beats = HashMap<Int, List<Vec2>>()
  /** How many creature packs roam [zone] (Session 30: camps, clearing guards and patrols). */
  fun packs(zone: Zone): Int = wildCamps.count { it.zone == zone }

  private val wildCamps: List<Camp>
  val spawns: List<SpawnPoint>

  init {
    val all = mutableListOf<Pair<Camp?, SpawnPoint?>>()
    fun camp(z: Zone, vararg t: EnemyType) { all += Camp(z, t.toList()) to null }
    fun at(t: EnemyType, p: Vec2) { all += null to SpawnPoint(t, p) }
    val rat = EnemyType.BRIAR_RAT; val toad = EnemyType.BRIAR_TOAD; val boar = EnemyType.BRIAR_BOAR
    val knight = EnemyType.ABBEY_RAT_KNIGHT; val wraith = EnemyType.CANDLE_WRAITH; val gargoyle = EnemyType.STONE_GARGOYLE
    val sapper = EnemyType.CLOCKWORK_SAPPER; val cinder = EnemyType.CINDER_ELEMENTAL; val brass = EnemyType.BRASS_AUTOMATON
    val hedge = EnemyType.HEDGE_KNIGHT; val owl = EnemyType.OWL_MAGUS; val badger = EnemyType.DREAD_BADGER
    // The v0.28 camps, in their old order, each followed by its region's boss.
    with(Zone.BRIAR_HOLLOW) {
      camp(this, rat, rat, rat); camp(this, toad, toad, rat); camp(this, boar, rat, rat); camp(this, toad, toad, boar)
      camp(this, rat, rat, rat, toad); camp(this, boar); camp(this, toad, toad)
    }
    at(EnemyType.GRIMFANG, lair(Lair.ROOT_DEN).bossHome)
    with(Zone.SUNKEN_CRYPTS) {
      camp(this, knight); camp(this, knight, knight); camp(this, wraith); camp(this, wraith); camp(this, wraith); camp(this, gargoyle)
      camp(this, wraith, wraith, gargoyle); camp(this, knight, knight, wraith); camp(this, gargoyle); camp(this, knight, knight)
    }
    at(EnemyType.ABBOT_HOLLOWBONE, lair(Lair.OSSUARY_SANCTUM).bossHome)
    with(Zone.COPPERMILL_FOUNDRY) {
      camp(this, sapper); camp(this, sapper, sapper); camp(this, cinder); camp(this, cinder); camp(this, brass); camp(this, sapper)
      camp(this, cinder, cinder, brass); camp(this, sapper, sapper, cinder); camp(this, brass); camp(this, sapper, cinder, sapper)
    }
    at(EnemyType.FOREMAN_IRONWHISKER, lair(Lair.FOREMANS_WORKS).bossHome)
    with(Zone.KINGS_HIGHROAD) {
      camp(this, hedge); camp(this, hedge); camp(this, owl); camp(this, owl, hedge); camp(this, badger); camp(this, badger); camp(this, owl)
      camp(this, hedge); camp(this, hedge); camp(this, owl); camp(this, badger); camp(this, owl); camp(this, hedge); camp(this, hedge); camp(this, owl); camp(this, badger)
    }
    at(EnemyType.INQUISITOR_VANE, lair(Lair.INQUISITORS_COURT).bossHome)
    with(Zone.BRIAR_HOLLOW) {
      camp(this, rat, rat, toad); camp(this, boar, rat); camp(this, toad, toad, rat); camp(this, boar, rat, toad); camp(this, rat, rat, boar)
      camp(this, toad, rat); camp(this, rat, toad)
    }
    with(Zone.SUNKEN_CRYPTS) {
      camp(this, knight, knight); camp(this, wraith); camp(this, wraith); camp(this, gargoyle); camp(this, wraith); camp(this, wraith, knight, gargoyle)
      camp(this, knight, knight); camp(this, wraith); camp(this, wraith); camp(this, gargoyle); camp(this, knight)
    }
    with(Zone.COPPERMILL_FOUNDRY) {
      camp(this, sapper, sapper); camp(this, cinder); camp(this, brass); camp(this, cinder); camp(this, sapper); camp(this, brass)
      camp(this, sapper, cinder); camp(this, cinder); camp(this, brass); camp(this, sapper, sapper)
    }
    with(Zone.KINGS_HIGHROAD) {
      camp(this, hedge); camp(this, owl); camp(this, badger); camp(this, hedge); camp(this, owl); camp(this, hedge); camp(this, owl, badger)
      camp(this, hedge); camp(this, owl); camp(this, hedge); camp(this, badger); camp(this, owl)
    }
    // The four Wing Wardens, each holding its region's Lair Seal Key, on the main road.
    at(EnemyType.THORNHIDE_WARDEN, wardenHollow)
    at(EnemyType.GRAVEKNELL_WARDEN, abbeyMap.site(SiteRole.WARDEN).center)
    at(EnemyType.COGSWORTH_WARDEN, foundryMap.site(SiteRole.WARDEN).center)
    at(EnemyType.BRIARMAW_WARDEN, highroadMap.site(SiteRole.WARDEN).center)
    // Session 13: the Abbey Causeway.
    for (p in causewaySpawns()) at(p.type, p.pos)
    // Session 29: a few packs more for the bigger regions (with the cellars' champions about 1.2× v0.28, not 3×).
    camp(Zone.BRIAR_HOLLOW, rat, toad); camp(Zone.BRIAR_HOLLOW, rat, rat)
    camp(Zone.SUNKEN_CRYPTS, knight, wraith); camp(Zone.SUNKEN_CRYPTS, knight); camp(Zone.SUNKEN_CRYPTS, wraith)
    camp(Zone.COPPERMILL_FOUNDRY, sapper, cinder); camp(Zone.COPPERMILL_FOUNDRY, sapper); camp(Zone.COPPERMILL_FOUNDRY, cinder)
    camp(Zone.KINGS_HIGHROAD, hedge); camp(Zone.KINGS_HIGHROAD, owl); camp(Zone.KINGS_HIGHROAD, hedge); camp(Zone.KINGS_HIGHROAD, badger)
    // Session 30: about a third more packs: patrols that walk the trails between the glades, and more guards in the clearings.
    fun patrol(z: Zone, vararg t: EnemyType) { all += Camp(z, t.toList(), patrol = true) to null }
    fun guard(z: Zone, vararg t: EnemyType) { all += Camp(z, t.toList(), guard = true) to null }
    with(Zone.BRIAR_HOLLOW) {
      patrol(this, rat, rat); patrol(this, rat, toad); patrol(this, rat, rat, toad)
      guard(this, boar, rat); guard(this, toad, toad); guard(this, rat, rat, rat)
    }
    with(Zone.SUNKEN_CRYPTS) {
      patrol(this, knight, knight); patrol(this, knight); patrol(this, wraith, knight); patrol(this, wraith)
      guard(this, knight, wraith); guard(this, gargoyle); guard(this, knight, knight); guard(this, wraith)
    }
    with(Zone.COPPERMILL_FOUNDRY) {
      patrol(this, sapper, sapper); patrol(this, sapper); patrol(this, cinder, sapper); patrol(this, cinder)
      guard(this, sapper, cinder); guard(this, brass); guard(this, sapper, sapper); guard(this, cinder)
    }
    with(Zone.KINGS_HIGHROAD) {
      patrol(this, hedge, hedge); patrol(this, owl); patrol(this, hedge); patrol(this, hedge, owl); patrol(this, hedge)
      guard(this, badger); guard(this, owl); guard(this, hedge); guard(this, owl); guard(this, badger); guard(this, hedge)
    }
    // Session 41: the Inquisitor's guard on the Court's checkerboard plaza (fixed, appended last). Session 42: a Hedge-Knight and an
    // Owl-Magus on stage 1's plaza.
    for (p in courtGuardSpots) at(if (p == courtGuardSpots.last()) owl else hedge, p)
    wildCamps = all.mapNotNull { it.first }
    settleCamps()
    var next = 0
    val rnd = Random(seed * 31 + 5)
    val settled = mutableListOf<Vec2>()
    spawns = all.flatMap { (c, p) ->
      if (c == null) listOf(p!!) else {
        c.first = next
        c.beat?.let { for (i in c.types.indices) beats[next + i] = it }
        placeWildCamp(c, rnd, settled).also { settled += it }.mapIndexed { i, at -> SpawnPoint(c.types[i], at) }
      }.also { next += it.size }
    }
  }

  /** Deals each region's camps out over its glades: the weaker the pack, the nearer the entrance, with the main road getting the most. */
  private fun settleCamps() {
    for ((zone, all) in wildCamps.groupBy { it.zone }) {
      val map = regionMap(zone)!!
      val camps = all.filter { !it.patrol && !it.guard }
      // The patrols: spread along the main road, every third one on a side trail between two glades.
      val aside = map.links.filter { l -> !l.main && !map.sites[l.a].role.optional && !map.sites[l.b].role.optional }
      val walks = all.filter { it.patrol }
      walks.forEachIndexed { i, c ->
        c.beat = (if (i % 3 == 2 && aside.isNotEmpty()) aside[i * 7 % aside.size] else map.mainRoad.let { it[1 + i * (it.size - 2) / walks.size] }).path
      }
      val glades = map.sites.indices.filter { map.sites[it].role == SiteRole.GLADE || (zone == Zone.BRIAR_HOLLOW && map.sites[it].role == SiteRole.ENTRANCE) }
        .sortedBy { map.depth[it] * 100 + it }
        // Two camps on the main road for each one off it, so a hero who never strays still arrives at the lair ready for it.
        .flatMap { i -> List(if (i in map.spine) 2 else 1) { i } }
      // The weakest by the entrance, the strongest deep in.
      fun settle(list: List<Camp>, at: List<Int>) = list.withIndex().sortedBy { (i, c) -> c.types.map { it.level }.average() * 6.0 + i * 12.0 / list.size }
        .forEachIndexed { i, (_, c) -> c.site = map.sites[at[i * at.size / list.size]] }
      settle(camps, glades)
      val guards = all.filter { it.guard }
      val taken = camps.map { it.site }.toSet()
      val empty = glades.distinct().filter { map.sites[it] !in taken }
      settle(guards, empty + (if (empty.size < guards.size) glades.distinct().filter { it !in empty }.let { g -> List(guards.size - empty.size) { g[it * g.size / (guards.size - empty.size)] } } else emptyList()))
    }
  }

  /** Session 42: where the Inquisitor's two guards stand on stage 1's checkerboard plaza ([Traps.courtGauntlet]). */
  val courtGuardSpots: List<Vec2> get() = COURT_X.let { x -> listOf(Vec2(x + 2.0f, 8.6f), Vec2(x + 4.0f, 10.2f)) }

  private fun causewaySpawns(): List<SpawnPoint> = listOf(
    // West bridge
    SpawnPoint(EnemyType.FEN_LURKER, cw(16f, 20f)), SpawnPoint(EnemyType.FEN_LURKER, cw(19f, 19.4f)),
    // The drowned chapel ruins
    SpawnPoint(EnemyType.BOG_SPITTER, cw(27f, 11f)), SpawnPoint(EnemyType.BOG_SPITTER, cw(35f, 11f)),
    SpawnPoint(EnemyType.FEN_LURKER, cw(29f, 14f)), SpawnPoint(EnemyType.FEN_LURKER, cw(31f, 12.5f)),
    SpawnPoint(EnemyType.RUIN_TUSKER, cw(31f, 20f)),
    SpawnPoint(EnemyType.FEN_LURKER, cw(27f, 27f)), SpawnPoint(EnemyType.FEN_LURKER, cw(34f, 28f)),
    SpawnPoint(EnemyType.BOG_SPITTER, cw(31f, 29.5f)),
    // North mire
    SpawnPoint(EnemyType.BOG_SPITTER, cw(31f, 5f)), SpawnPoint(EnemyType.FEN_LURKER, cw(29f, 5.5f)),
    // The sunken fen
    SpawnPoint(EnemyType.RUIN_TUSKER, cw(26f, 44f)), SpawnPoint(EnemyType.FEN_LURKER, cw(24f, 41f)),
    SpawnPoint(EnemyType.FEN_LURKER, cw(28f, 46.5f)), SpawnPoint(EnemyType.BOG_SPITTER, cw(36f, 41f)),
    SpawnPoint(EnemyType.BOG_SPITTER, cw(38f, 47f)), SpawnPoint(EnemyType.RUIN_TUSKER, cw(34f, 45f)),
    // The gatehouse yard, where Gatekeeper Vesper holds the postern
    SpawnPoint(EnemyType.RUIN_TUSKER, cw(45.2f, 2.8f)), SpawnPoint(EnemyType.RUIN_TUSKER, cw(45.2f, 6.2f)),
    SpawnPoint(EnemyType.GATEKEEPER_VESPER, vesperHome),
    // Session 42: the Inquisition's sentries on the bridge's corner landing (fixed: they never move with the layout)
    SpawnPoint(EnemyType.INQUISITION_SENTRY, cw(47.0f, 19.0f)), SpawnPoint(EnemyType.INQUISITION_SENTRY, cw(48.2f, 20.2f)),
  )

  /**
   * Each wild zone's elite camp (and, since Session 29, each side cellar's champion pack): three fixed creatures who stand together wherever the dressing puts
   * the camp, and who are always rolled as a Magic pack or a Named Rare's band. Appended after [spawns].
   */
  val eliteSlots: List<EliteSlot> = listOf(
    Zone.BRIAR_HOLLOW to listOf(EnemyType.BRIAR_BOAR, EnemyType.BRIAR_RAT, EnemyType.BRIAR_RAT),
    Zone.SUNKEN_CRYPTS to listOf(EnemyType.ABBEY_RAT_KNIGHT, EnemyType.CANDLE_WRAITH, EnemyType.ABBEY_RAT_KNIGHT),
    Zone.COPPERMILL_FOUNDRY to listOf(EnemyType.BRASS_AUTOMATON, EnemyType.CLOCKWORK_SAPPER, EnemyType.CLOCKWORK_SAPPER),
    Zone.KINGS_HIGHROAD to listOf(EnemyType.HEDGE_KNIGHT, EnemyType.OWL_MAGUS, EnemyType.HEDGE_KNIGHT),
    // Session 29: the champion pack at the bottom of each side cellar.
    Zone.BRIAR_CELLAR to listOf(EnemyType.BRIAR_BOAR, EnemyType.BRIAR_TOAD, EnemyType.BRIAR_RAT),
    Zone.ABBEY_CELLAR to listOf(EnemyType.CANDLE_WRAITH, EnemyType.ABBEY_RAT_KNIGHT, EnemyType.ABBEY_RAT_KNIGHT),
    Zone.FOUNDRY_CELLAR to listOf(EnemyType.CINDER_ELEMENTAL, EnemyType.CLOCKWORK_SAPPER, EnemyType.CLOCKWORK_SAPPER),
    Zone.HIGHROAD_CELLAR to listOf(EnemyType.OWL_MAGUS, EnemyType.HEDGE_KNIGHT, EnemyType.HEDGE_KNIGHT),
  ).flatMap { (zone, types) -> types.mapIndexed { i, t -> EliteSlot(zone, t, ELITE_OFFSETS[i]) } } +
    // Session 39: a second champion pack in each side cellar's south alcove (appended, so the older slots keep their indices).
    listOf(
      Zone.BRIAR_CELLAR to listOf(EnemyType.BRIAR_BOAR, EnemyType.BRIAR_RAT, EnemyType.BRIAR_TOAD),
      Zone.ABBEY_CELLAR to listOf(EnemyType.STONE_GARGOYLE, EnemyType.CANDLE_WRAITH, EnemyType.ABBEY_RAT_KNIGHT),
      Zone.FOUNDRY_CELLAR to listOf(EnemyType.BRASS_AUTOMATON, EnemyType.CINDER_ELEMENTAL, EnemyType.CLOCKWORK_SAPPER),
      Zone.HIGHROAD_CELLAR to listOf(EnemyType.DREAD_BADGER, EnemyType.OWL_MAGUS, EnemyType.HEDGE_KNIGHT),
    ).flatMap { (zone, types) -> types.mapIndexed { i, t -> EliteSlot(zone, t, ELITE_OFFSETS[i], pack = 1) } }

  // ---- The seeded layout (Session 27) and dressing (Session 4) ----
  /** The Causeway's camps: neighbours in [spawns], by spawn index. (The wild regions' are [wildCamps].) Named foes and bosses stay put. */
  private val causewayCamps: List<List<Int>> = buildList {
    val left = spawns.indices.filter { zoneAt(spawns[it].pos) == Zone.ABBEY_CAUSEWAY && !spawns[it].type.alwaysNamed && spawns[it].type != EnemyType.INQUISITION_SENTRY }.toMutableList()
    while (left.isNotEmpty()) {
      val camp = mutableListOf(left.removeAt(0))
      do {
        val more = left.filter { i -> camp.any { spawns[it].pos.dist(spawns[i].pos) < CAMP_REACH && zoneAt(spawns[it].pos) == zoneAt(spawns[i].pos) } }
        camp += more
        left -= more.toSet()
      } while (more.isNotEmpty())
      add(camp)
    }
  }
  var layout: WildLayout = rollLayout(layoutSeed, null, null)
    private set
  /** Where spawn [i] lives under the current layout. */
  fun spawnHome(i: Int): Vec2 = layout.homes[i]

  private val fixedChests: List<Vec2> = Deepdelve.VAULTS_CHESTS.map { vaults(it) }
  var dressing: ZoneDressing = generateDressing(layoutSeed)
    private set
  private fun everyObstacle(): List<Obstacle> = fixedObstacles + thicketWoods + layout.forest + dressing.obstacles + visionProps

  /** Fixed obstacles plus the dressing's clusters (Session 74: and an open Vision's props). */
  var obstacles: List<Obstacle> = fixedObstacles + thicketWoods + layout.forest + dressing.obstacles
    private set(value) {
      field = value
      grid = ObstacleGrid(width, height, value)
    }
  /** Session 29: [obstacles] by place: collisions and the renderer only ask for the ones nearby. */
  var grid: ObstacleGrid = ObstacleGrid(width, height, obstacles)
    private set
  /** Fixed NPCs plus the dressing's treasure chests and Combat Shrines (and any open Town Portals). */
  var npcs: List<Npc> = fixedNpcs + dressingNpcs(dressing)
    private set
  val breakables: List<Breakable> get() = dressing.breakables
  val slagPools: List<SlagPool> get() = dressing.slagPools
  /** Treasure chest positions (their NPCs' ids are their indices): the Root-Vaults' own (Session 52), which never move, then the dressing's. */
  val chests: List<Vec2> get() = fixedChests + dressing.chests

  /** Re-rolls every wild zone's paths, woods, camps and dressing from [layoutSeed]. Landmarks and walls stay put. */
  fun redress(layoutSeed: Long) {
    layout = rollLayout(layoutSeed, null, null)
    dressing = generateDressing(layoutSeed)
    obstacles = everyObstacle()
    rebuildNpcs()
  }

  /**
   * Session 9 "Reset Region": re-rolls only [zone]'s layout and dressing from [layoutSeed] and keeps every other
   * zone's (including which of its crates are broken). Chest and shrine ids are list indices, so the
   * result maps each kept chest / shrine's old id to its new one, for the engine's opened / used sets.
   */
  fun redressZone(zone: Zone, layoutSeed: Long): RedressResult {
    require(zone in ZoneDressing.LAYOUT_ZONES) { "$zone is not a dressed zone" }
    layout = rollLayout(layoutSeed, zone, layout)
    val old = dressing
    val fresh = generateDressing(layoutSeed, only = zone)
    fun kept(p: Vec2) = zoneAt(p) != zone
    val fixed = fixedChests.size
    val chestIds = fixedChests.indices.associateWith { it }.toMutableMap()
    val chests = mutableListOf<Vec2>()
    old.chests.forEachIndexed { i, p -> if (kept(p)) { chestIds[fixed + i] = fixed + chests.size; chests += p } }
    chests += fresh.chests
    val shrineIds = mutableMapOf<Int, Int>()
    val shrines = mutableListOf<Pair<ShrineKind, Vec2>>()
    old.shrines.forEachIndexed { i, s -> if (kept(s.second)) { shrineIds[i] = shrines.size; shrines += s } }
    shrines += fresh.shrines
    val breakables = (old.breakables.filter { it.zone != zone } + fresh.breakables).mapIndexed { i, b ->
      Breakable(i, b.pos, b.kind, b.zone).also { it.broken = b.broken; it.brokenAt = b.brokenAt }
    }
    dressing = ZoneDressing(
      layoutSeed,
      old.obstacles.filter { kept(it.pos) } + fresh.obstacles,
      breakables,
      chests,
      shrines,
      old.slagPools.filter { kept(it.pos) } + fresh.slagPools,
      old.eliteSites + fresh.eliteSites,
    )
    obstacles = everyObstacle()
    rebuildNpcs()
    return RedressResult(chestIds, shrineIds)
  }

  /** Old → new ids of the chests and shrines a [redressZone] kept. */
  class RedressResult(val chestIds: Map<Int, Int>, val shrineIds: Map<Int, Int>)

  /** Where an elite camp creature lives under the current dressing. */
  fun eliteHome(slot: EliteSlot): Vec2 = cellars.firstOrNull { it.zone == slot.zone }?.let { (if (slot.pack == 1) it.champions2 else it.champions) + slot.offset } ?: resolve(dressing.eliteSites.getValue(slot.zone) + slot.offset, slot.type.radius)

  private fun dressingNpcs(d: ZoneDressing): List<Npc> =
    (fixedChests + d.chests).mapIndexed { i, p -> Npc(NpcKind.TREASURE_CHEST, p, i) } +
      d.shrines.mapIndexed { i, (kind, p) -> Npc(NpcKind.SHRINE, p, i, kind.ordinal) }

  fun zoneAt(p: Vec2): Zone = when {
    p.x >= VISION_X -> Zone.STAR_VISION
    p.x >= MEWS_X -> Zone.GILDED_MEWS
    p.x >= HALLS_X -> Zone.RUNESAW_HALLS
    p.x >= OBSERVATORY_X -> Zone.STAR_CROWN_OBSERVATORY
    p.x >= STAR_ROAD_X -> Zone.ASTRAL_CAUSEWAY
    p.x >= STARFALL_X -> Zone.STARFALL_SANCTUM
    p.x >= SUMMIT_X -> Zone.SUNSTONE_SUMMIT
    p.x >= BELFRY_X -> Zone.CLOCKWORK_BELFRY
    p.x >= SPIRE_X -> Zone.SUNSTONE_APPROACH
    p.x >= VAULTS_X -> Zone.PETRIFIED_VAULTS
    p.x >= THRONE_X -> Zone.HOLLOW_THRONE
    p.x >= MYCELIUM_X -> Zone.SUNKEN_MYCELIUM
    p.x >= GALLERY_X -> Zone.CRYSTAL_GALLERIES
    p.x >= WILDS_X -> Zone.FUNGAL_WILDS
    p.x >= DEEP_X -> Zone.DEEPDELVE_HOLD
    p.x >= PROVING_X -> Zone.PROVING_GROUND
    p.x >= RIFT_X -> Zone.SHATTERED_RIFT
    p.x >= CELLAR_X -> CELLAR_ZONES[(p.y / Cellar.H).toInt().coerceIn(0, CELLAR_ZONES.lastIndex)]
    p.x >= CAUSEWAY_X -> Zone.ABBEY_CAUSEWAY
    p.x >= COURT_X -> Zone.INQUISITORS_COURT
    p.x >= WORKS_X -> Zone.FOREMANS_WORKS
    p.x >= HIGHROAD_X -> Zone.KINGS_HIGHROAD
    p.x >= FOUNDRY_X -> Zone.COPPERMILL_FOUNDRY
    p.x >= SANCTUM_X -> Zone.OSSUARY_SANCTUM
    p.x >= DEN_X -> Zone.ROOT_DEN
    p.x >= BRIAR_WIDTH -> Zone.SUNKEN_CRYPTS
    inHubYard(p) -> Zone.OAKHAVEN_WATCH
    else -> Zone.BRIAR_HOLLOW
  }

  /**
   * Is this tile the litter under the Highroad's hedges, seen from [view]? Session 34: only for a view of the Highroad or
   * Vane's Court. The Causeway's west end borders the Court, and a stray tile of it there buried the Causeway's whole floor.
   */
  fun isHedgeGround(ix: Int, iy: Int, view: Area): Boolean {
    val p = Vec2(ix + 0.5f, iy + 0.5f)
    val zone = zoneAt(p)
    return (zone == Zone.KINGS_HIGHROAD || zone == Zone.INQUISITORS_COURT) && areaAt(p) == view && !isCryptFloor(ix, iy)
  }

  fun areaAt(p: Vec2): Area = when {
    p.x >= VISION_X -> visionBox
    p.x >= MEWS_X -> mewsBox
    p.x >= HALLS_X -> hallsBox
    p.x >= OBSERVATORY_X -> observatoryBox
    p.x >= STAR_ROAD_X -> starRoadBox
    p.x >= STARFALL_X -> starfallBox
    p.x >= SUMMIT_X -> summitBox
    p.x >= BELFRY_X -> belfryBox
    p.x >= SPIRE_X -> spireBox
    p.x >= VAULTS_X -> vaultsBox
    p.x >= THRONE_X -> throneBox
    p.x >= MYCELIUM_X -> myceliumBox
    p.x >= GALLERY_X -> galleryBox
    p.x >= WILDS_X -> wildsBox
    p.x >= DEEP_X -> holdBox
    p.x >= PROVING_X -> provingBox
    p.x >= RIFT_X -> riftBox
    p.x >= CELLAR_X -> cellars[(p.y / Cellar.H).toInt().coerceIn(0, cellars.lastIndex)].area
    p.x >= CAUSEWAY_X -> causeway
    p.x >= COURT_X -> court
    p.x >= WORKS_X -> works
    p.x >= HIGHROAD_X -> highroad
    p.x >= FOUNDRY_X -> foundry
    p.x >= SANCTUM_X -> sanctum
    p.x >= DEN_X -> den
    p.x >= BRIAR_WIDTH -> crypts
    else -> overworld
  }

  /** Session 64: how near the hero must stand for [n] to offer its prompt. */
  fun promptReach(n: Npc): Float = if (inHubInterior(n.pos)) GameEngine.TOWN_TALK_RADIUS else GameEngine.TALK_RADIUS

  fun inHubInterior(p: Vec2) = p.x in hub.left..hub.right && p.y in hub.top..hub.bottom

  /** Inside the palisade, counting the gateways (the safe zone). */
  fun inHubYard(p: Vec2) = p.x in (hub.left - 0.8f)..(hub.right + 0.8f) && p.y in (hub.top - 0.8f)..(hub.bottom + 0.8f)

  /** Session 33: the hedgerows drawn along the Highroad's and the Court's walls (laid when first seen: they follow the hero's map, which never changes). */
  val hedgerows: Hedgerows by lazy { Hedgerows(this) }

  /** Does the hedge clump or briar [o] weep violet sap: Grimfang's and Thornhide's thorns mostly, the Highroad's near its corruption, few elsewhere. */
  fun blighted(o: Obstacle): Boolean = when {
    o.kind == ObstacleKind.THORNS -> o.variant != 1
    o.pos.x >= HIGHROAD_X -> hedgerows.bushAt(o.pos) == HedgePart.BLIGHT
    else -> o.pos.dist(bossArena) < BLIGHT_CREEP || o.pos.dist(wardenHollow) < BLIGHT_CREEP
  }

  /** Is tile ([ix], [iy]) solid rock / hedge (or a sealed lair gate)? In the overworld, only the dense thickets are (Session 30). */
  fun isSolidTile(ix: Int, iy: Int): Boolean {
    if (iy < 0 || iy >= height.toInt() || ix < 0 || ix >= width.toInt()) return true
    if (ix < BRIAR_WIDTH.toInt()) return thicket[ix][iy]
    if (sealed.isNotEmpty() && sealed.any { lair(it).isGateTile(ix, iy) }) return true
    if (ix >= MYCELIUM_X.toInt() && !canalDrained && isBridgeTile(ix, iy)) return true // Session 49: the bridge is under water
    return !dungeonFloor[ix - BRIAR_WIDTH.toInt()][iy]
  }

  fun isSolidAt(p: Vec2): Boolean {
    val ix = floor(p.x).toInt()
    val iy = floor(p.y).toInt()
    if (isSolidTile(ix, iy)) return true
    if (ix < RIFT_X.toInt()) return false
    val b = bevelAt(ix, iy)
    return b != Bevel.NONE && bevelDepth(b, p.x - ix, p.y - iy) < 0f
  }

  /** How far point ([fx], [fy]) of a bevelled tile stands clear of its slope (negative inside the rock). */
  private fun bevelDepth(b: Bevel, fx: Float, fy: Float): Float = ((0.5f - fx) * b.rockX + (0.5f - fy) * b.rockY) * SQRT_HALF

  /** A tile-grid floor tile (crypt, Foundry, Highroad or lair), ignoring whether a gate is sealed on it. */
  fun isCryptFloor(ix: Int, iy: Int): Boolean =
    ix >= BRIAR_WIDTH.toInt() && ix < width.toInt() && iy in 0 until height.toInt() && dungeonFloor[ix - BRIAR_WIDTH.toInt()][iy]

  /** Do solid things (trunks, rocks, pillars, crypt walls) stop a projectile here? */
  fun blocksProjectile(p: Vec2): Boolean =
    isSolidAt(p) || grid.anyNear(p.x, p.y, ObstacleGrid.MAX_RADIUS) { it.kind != ObstacleKind.BUSH && it.kind != ObstacleKind.LANTERN && it.kind != ObstacleKind.HEDGE && it.pos.dist(p) < it.radius }

  /** No wall or thicket between [a] and [b] (sampled every 0.25 tiles). */
  fun lineOfSight(a: Vec2, b: Vec2): Boolean {
    val d = b - a
    val steps = (d.length / 0.25f).toInt().coerceAtLeast(1)
    for (i in 1 until steps) if (isSolidAt(a + d * (i.toFloat() / steps))) return false
    return true
  }

  /** Session 37: do open tiles join [a] to [b] on foot (a 4-way flood fill; sealed gates are walls)? */
  fun walkable(a: Vec2, b: Vec2): Boolean {
    if (isSolidAt(a) || isSolidAt(b)) return false
    val w = width.toInt()
    fun tile(p: Vec2) = floor(p.y).toInt() * w + floor(p.x).toInt()
    val goal = tile(b)
    val seen = BooleanArray(w * height.toInt())
    val queue = ArrayDeque(listOf(tile(a)))
    seen[queue.first()] = true
    while (queue.isNotEmpty()) {
      val t = queue.removeFirst()
      if (t == goal) return true
      for (n in intArrayOf(t - 1, t + 1, t - w, t + w)) {
        if (n !in seen.indices || seen[n] || isSolidTile(n % w, n / w)) continue
        seen[n] = true
        queue += n
      }
    }
    return false
  }

  /** Moves from [from] along [dir] up to [dist], stopping short of the first wall (for blinks and leaps). */
  fun travel(from: Vec2, dir: Vec2, dist: Float, radius: Float): Vec2 {
    var p = from
    var gone = 0f
    while (gone < dist) {
      val step = minOf(0.25f, dist - gone)
      val next = p + dir * step
      if (isSolidAt(next)) break
      p = next
      gone += step
    }
    return resolve(p, radius).let { if (isSolidAt(it)) p else it }
  }

  /**
   * Session 88: moves a body of [radius] from [from] to [to] in short steps, each pushed clear of what it runs into: it slides along a wall and stops at a corner, but never comes out
   * on the far side of one, nor in rock or over open sky. One jump and one [resolve] could: that only ever looks at the tiles round where the body lands. (A body already astray is
   * put on the nearest open floor.)
   */
  fun slide(from: Vec2, to: Vec2, radius: Float): Vec2 {
    if (isSolidAt(from)) return openSpot(from, radius)
    val d = to - from
    val steps = ceil(d.length / SLIDE_STEP).toInt().coerceAtLeast(1)
    var p = from
    repeat(steps) {
      val next = resolve(p + d / steps.toFloat(), radius)
      if (isSolidAt(next) || !lineOfSight(p, next)) return p
      p = next
    }
    return p
  }

  /** Pushes a circle of [radius] at [p] out of every obstacle, crate, wall and tile wall, and inside the map. */
  fun resolve(p: Vec2, radius: Float): Vec2 {
    var x = p.x
    var y = p.y
    repeat(2) {
      grid.forNear(x, y, radius + ObstacleGrid.MAX_RADIUS) { o ->
        val dx = x - o.pos.x
        val dy = y - o.pos.y
        val min = o.radius + radius
        val d2 = dx * dx + dy * dy
        if (d2 < min * min) {
          val d = sqrt(d2)
          if (d < 1e-4f) {
            x += min
          } else {
            x = o.pos.x + dx / d * min
            y = o.pos.y + dy / d * min
          }
        }
      }
      for (b in dressing.breakables) {
        if (b.broken) continue
        val min = Breakable.RADIUS + radius
        val dx = x - b.pos.x
        val dy = y - b.pos.y
        val d2 = dx * dx + dy * dy
        if (d2 < min * min && d2 > 1e-8f) {
          val d = sqrt(d2)
          x = b.pos.x + dx / d * min
          y = b.pos.y + dy / d * min
        }
      }
      for (n in npcs) {
        if (n.kind.airy) continue
        val min = n.kind.radius + radius
        val dx = x - n.pos.x
        val dy = y - n.pos.y
        val d2 = dx * dx + dy * dy
        if (d2 < min * min && d2 > 1e-8f) {
          val d = sqrt(d2)
          x = n.pos.x + dx / d * min
          y = n.pos.y + dy / d * min
        }
      }
      for (w in walls) {
        val pushed = pushOutOfBox(x, y, radius, w.left, w.top, w.right, w.bottom)
        if (pushed != null) { x = pushed.x; y = pushed.y }
      }
      val cx = floor(x).toInt()
      val cy = floor(y).toInt()
      for (ix in cx - 1..cx + 1) for (iy in cy - 1..cy + 1) {
        if (!isSolidTile(ix, iy)) continue
        val pushed = pushOutOfBox(x, y, radius, ix.toFloat(), iy.toFloat(), ix + 1f, iy + 1f)
        if (pushed != null) { x = pushed.x; y = pushed.y }
      }
      // Session 74: then off the slopes that cut the corners of worn ground.
      if (cx >= RIFT_X.toInt() - 1 && organicAt(cx) != null) for (ix in cx - 1..cx + 1) for (iy in cy - 1..cy + 1) {
        val b = bevelAt(ix, iy)
        if (b == Bevel.NONE) continue
        // Along the slope, measured from its middle: past either end the walls it joins do the pushing.
        val along = ((x - ix - 0.5f) * b.rockY - (y - iy - 0.5f) * b.rockX) * SQRT_HALF
        val short = radius - bevelDepth(b, x - ix, y - iy)
        if (along < -SQRT_HALF || along > SQRT_HALF || short <= 0f || short > radius + SQRT_HALF) continue
        x -= b.rockX * SQRT_HALF * short
        y -= b.rockY * SQRT_HALF * short
      }
    }
    x = x.coerceIn(0.8f + radius, width - 0.8f - radius)
    y = y.coerceIn(0.8f + radius, height - 0.8f - radius)
    return Vec2(x, y)
  }

  /** Keeps creatures out of the town: shoves a point inside the palisade yard back out its nearest side. */
  fun pushOutOfHub(p: Vec2, radius: Float): Vec2 {
    val m = 1.2f + radius
    val l = hub.left - m
    val r = hub.right + m
    val t = hub.top - m
    val b = hub.bottom + m
    if (p.x <= l || p.x >= r || p.y <= t || p.y >= b) return p
    val dl = p.x - l
    val dr = r - p.x
    val dt = p.y - t
    val db = b - p.y
    // Session 42: compared, never matched against minOf(...): see [pushOutOfBox].
    return when {
      dr <= dl && dr <= dt && dr <= db -> Vec2(r, p.y)
      dl <= dt && dl <= db -> Vec2(l, p.y)
      dt <= db -> Vec2(p.x, t)
      else -> Vec2(p.x, b)
    }
  }

  private fun pushOutOfBox(x: Float, y: Float, radius: Float, left: Float, top: Float, right: Float, bottom: Float): Vec2? {
    if (!(x + radius > left && x - radius < right && y + radius > top && y - radius < bottom)) return null
    val pushL = (x + radius) - left
    val pushR = right - (x - radius)
    val pushT = (y + radius) - top
    val pushB = bottom - (y - radius)
    // Session 42: pick the shortest push by comparing, never by matching a `when` subject of minOf(a, b, c, d) against the four. That minOf is the
    // vararg overload, and on Kotlin/JS its FloatArray is a Float32Array: the minimum came back rounded to float32, matched none of
    // the (double) pushes, and fell through to "down" every time, so a hero pressing into the fen beside the Causeway's two-tile
    // bridge sank through the rock tile by tile to the bottom of the world (the JS edition only).
    return when {
      pushL <= pushR && pushL <= pushT && pushL <= pushB -> Vec2(x - pushL, y)
      pushR <= pushT && pushR <= pushB -> Vec2(x + pushR, y)
      pushT <= pushB -> Vec2(x, y - pushT)
      else -> Vec2(x, y + pushB)
    }
  }

  private fun distToPath(p: Vec2, path: List<Vec2>): Float {
    var best = Float.MAX_VALUE
    for (i in 0 until path.size - 1) best = minOf(best, CombatEngine.distToSegment(p, path[i], path[i + 1]))
    return best
  }

  // =====================================================================================
  // Seeded semi-procedural dressing
  // =====================================================================================

  /**
   * How one zone is dressed: the open rectangles things may be scattered in, the routes that must stay
   * walkable ([keepClear], every landmark-to-landmark path), and how many of each thing to place.
   */
  private class Recipe(
    val zone: Zone,
    val areas: List<Area>,
    val keepClear: List<List<Vec2>>,
    val clusterKinds: List<ObstacleKind>,
    val clusters: Int,
    val breakables: Int,
    val chests: Int,
    val slagPools: Int = 0,
    /** Where the zone is entered: the elite camp keeps its distance from here. */
    val entrance: Vec2,
    /** Session 27: the Abbey Causeway only gets clusters, crates and barrels: no elite camp, chests or shrine. */
    val lootSites: Boolean = true,
    /** Session 29: where the elite camp may stand (glades off the main road), and how many crates a stack holds at most. */
    val eliteAreas: List<Area> = areas,
    val stack: Int = 3,
  )

  /** Rooms shrunk by a tile, as sampling areas. */
  private fun interiors(rooms: List<IntArray>, x: Float, pick: List<Int>): List<Area> =
    pick.map { rooms[it] }.map { Area(it[0] + x + 1f, it[1] + 1f, it[2] + x - 1f, it[3] - 1f) }

  private fun Site.box() = Area(center.x - halfW + 1f, center.y - halfH + 1f, center.x + halfW - 1f, center.y + halfH - 1f)

  /** A wild region's recipe: things lie about its glades (never the optional ones), clear of every road, trail and landmark. */
  private fun wildRecipe(
    zone: Zone, kinds: List<ObstacleKind>, clusters: Int, breakables: Int, entrance: Vec2, spurs: List<List<Vec2>>, woods: List<Area> = emptyList(), slag: Int = 0,
  ): Recipe {
    val map = regionMap(zone)!!
    val open = map.sites.filter { !it.role.optional && it.role != SiteRole.LAIR }.map { it.box() }
    val aside = map.sites.indices.filter { map.sites[it].role == SiteRole.GLADE && it !in map.spine }.map { map.sites[it].box() }
    return Recipe(
      zone, open + woods, map.links.map { it.path } + spurs, kinds, clusters, breakables, chests = WILD_CHESTS, slagPools = slag, entrance = entrance,
      eliteAreas = aside, stack = 4,
    )
  }

  private fun recipes(): List<Recipe> {
    val woods = Area(25f, 3f, BRIAR_WIDTH - 3f, height - 3f)
    return listOf(
      wildRecipe(
        Zone.BRIAR_HOLLOW, listOf(ObstacleKind.ROCK, ObstacleKind.BUSH, ObstacleKind.TREE, ObstacleKind.RUBBLE, ObstacleKind.HEDGE), clusters = 23, breakables = 26,
        entrance = Vec2(hub.right, 20f), spurs = paths + listOf(listOf(Vec2(22f, 20f), Vec2(26f, 20f))), woods = List(5) { woods },
      ),
      wildRecipe(
        Zone.SUNKEN_CRYPTS, listOf(ObstacleKind.RUBBLE, ObstacleKind.GRAVESTONE), clusters = 17, breakables = 26, entrance = cryptArrival,
        spurs = listOf(listOf(abbotHall, foundryReturn)),
      ),
      wildRecipe(
        Zone.COPPERMILL_FOUNDRY, listOf(ObstacleKind.COG_HEAP, ObstacleKind.RUBBLE), clusters = 17, breakables = 26, entrance = foundryArrival,
        spurs = listOf(listOf(foundryPortal, highroadReturn)), slag = 22,
      ),
      wildRecipe(
        Zone.KINGS_HIGHROAD, listOf(ObstacleKind.HEDGE, ObstacleKind.BROKEN_COLUMN, ObstacleKind.RUBBLE), clusters = 19, breakables = 26,
        entrance = highroadArrival, spurs = emptyList(),
      ),
      Recipe(
        Zone.ABBEY_CAUSEWAY, interiors(causewayRooms, CAUSEWAY_X, listOf(0, 2, 3, 5, 7)),
        listOf(
          listOf(causewayExit, causewayArrival, cw(18f, 20f), cw(31f, 20f), cw(42f, 20f), cw(48f, 20f), cw(48f, 8f), postern),
          listOf(causewayArrival, waystoneArrival(Waystone.ABBEY_CAUSEWAY)),
          listOf(cw(31f, 5f), cw(31f, 20f), cw(31f, 35f), cw(31f, 44f)),
        ),
        listOf(ObstacleKind.RUBBLE, ObstacleKind.BUSH, ObstacleKind.GRAVESTONE), clusters = 6, breakables = 8, chests = 0,
        entrance = causewayArrival, lootSites = false,
      ),
    )
  }

  /**
   * Session 27: rolls [only] (or every wild zone)'s layout from [layoutSeed], keeping the rest of [old]: the camps first, then the
   * woods, which keep clear of them. (Session 29: the paths and glades belong to the hero's map and never move.)
   */
  private fun rollLayout(layoutSeed: Long, only: Zone?, old: WildLayout?): WildLayout {
    val rnd = Random(layoutSeed * 6007L + 4421L)
    val homes = (old?.homes ?: spawns.map { it.pos }).toMutableList()
    val settled = mutableListOf<Vec2>()
    for (camp in wildCamps) {
      if (only != null && camp.zone != only) continue
      val spots = placeWildCamp(camp, rnd, settled)
      spots.forEachIndexed { k, p -> homes[camp.first + k] = p }
      settled += spots
    }
    if (only == null || only == Zone.ABBEY_CAUSEWAY) for (camp in causewayCamps) {
      val spots = placeCamp(camp, rnd, settled)
      camp.forEachIndexed { k, i -> homes[i] = spots[k] }
      settled += spots
    }
    val forest = if (only == null || only == Zone.BRIAR_HOLLOW || old == null) growForest(rnd, homes) else old.forest
    return WildLayout(forest, homes)
  }

  /** Session 29: a stand for [camp] somewhere in its own glade: its first creature in the middle, the rest in a ring about it. */
  private fun placeWildCamp(camp: Camp, rnd: Random, settled: List<Vec2>): List<Vec2> {
    val beat = camp.beat
    val site = if (beat == null) camp.site else null
    fun fits(p: Vec2, rad: Float, apart: Float): Boolean {
      if (arrivals.any { it.dist(p) < CAMP_CLEARANCE }) return false
      for (dx in listOf(-rad - 0.3f, rad + 0.3f)) for (dy in listOf(-rad - 0.3f, rad + 0.3f)) if (isSolidAt(p + Vec2(dx, dy))) return false
      if (settled.any { it.dist(p) < apart }) return false
      return fixedObstacles.none { it.pos.dist(p) < it.radius + rad + 0.3f }
    }
    for (apart in listOf(CAMP_REACH + 0.3f, 3.2f, 2f, 1.2f)) repeat(60) {
      // A patrol starts out somewhere along the middle of its trail.
      val c = if (site == null) beat!![(beat.lastIndex * (0.3f + 0.4f * rnd.nextFloat())).toInt()] + Vec2(rnd.nextFloat() - 0.5f, rnd.nextFloat() - 0.5f)
      else site.center + Vec2((rnd.nextFloat() * 2f - 1f) * (site.halfW - 1.5f), (rnd.nextFloat() * 2f - 1f) * (site.halfH - 1.5f))
      val turn = rnd.nextFloat() * 6.2832f
      val spots = camp.types.indices.map { i -> if (i == 0) c else c + Vec2.fromAngle(turn + i * 6.2832f / (camp.types.size - 1).coerceAtLeast(1), 1.6f) }
      if (spots.indices.all { fits(spots[it], camp.types[it].radius, apart) }) return spots
    }
    return camp.types.indices.map { (site?.center ?: beat!![beat.size / 2]) + Vec2(it * 1.1f - 1f, 1.5f) }
  }

  /** A new stand for one of the Causeway's camps, turned about its middle, anywhere in its own room. */
  private fun placeCamp(camp: List<Int>, rnd: Random, settled: List<Vec2>): List<Vec2> {
    val base = camp.map { spawns[it].pos }
    val mid = base.fold(Vec2.ZERO) { a, b -> a + b } * (1f / base.size)
    val room = causewayFloor.firstOrNull { r -> base.all { it.x >= r[0] && it.x < r[2] && it.y >= r[1] && it.y < r[3] } } ?: return base
    // Never closer to a door, portal or arrival point than 8 tiles, or than it stood by hand.
    val distances = arrivals.map { a -> a to minOf(8f, base.minOf { it.dist(a) }) }
    fun fits(p: Vec2, rad: Float): Boolean {
      if (distances.any { (a, d) -> p.dist(a) < d }) return false
      if (fixedObstacles.any { it.pos.dist(p) < it.radius + rad + 0.3f }) return false
      if (settled.any { it.dist(p) < 4f }) return false
      return p.x - rad > room[0] + 0.5f && p.x + rad < room[2] - 0.5f && p.y - rad > room[1] + 0.5f && p.y + rad < room[3] - 0.5f
    }
    repeat(80) {
      val c = Vec2(room[0] + rnd.nextFloat() * (room[2] - room[0]), room[1] + rnd.nextFloat() * (room[3] - room[1]))
      val turn = rnd.nextFloat() * 6.2832f
      val spots = base.map { b -> (b - mid).let { if (it.length < 0.01f) c else c + Vec2.fromAngle(it.angle + turn, it.length) } }
      if (spots.indices.all { fits(spots[it], spawns[camp[it]].type.radius) }) return spots
    }
    return base
  }

  /**
   * The Hollow's woods beyond sight of town: the fen hedge, the odd grove, thick woodland between the glades and a few trees
   * about their rims, all clear of paths, camps and landmarks. A hero's width is left between any two trunks, so the woods
   * can always be crossed on foot, but the trails are the quick way.
   */
  private fun growForest(rnd: Random, homes: List<Vec2>): List<Obstacle> {
    val out = mutableListOf<Obstacle>()
    // The Bogwater Fen's thorn hedge, open only where a trail crosses it.
    var hx = 1.5f
    while (hx < BRIAR_WIDTH - 1.5f) {
      if (fenGaps.none { hx in it } && !deepThicket(hx.toInt(), fenHedgeY.toInt())) out += Obstacle(Vec2(hx, fenHedgeY + (if ((hx * 3).toInt() % 2 == 0) 0.25f else -0.25f)), 0.72f, ObstacleKind.THORNS, (hx * 7).toInt() % 3)
      hx += 1.25f
    }
    val groves = List(26) { Vec2(rnd.nextFloat() * BRIAR_WIDTH, rnd.nextFloat() * height) to 3.5f + rnd.nextFloat() * 4f }
    val camped = homes.filter { it.x < BRIAR_WIDTH }
    // Trunks already standing, by 4-tile square (nothing here is wider than that).
    val standing = HashMap<Int, MutableList<Obstacle>>()
    fun key(x: Float, y: Float) = (x / 4f).toInt() * 100 + (y / 4f).toInt()
    fun plant(o: Obstacle) { standing.getOrPut(key(o.pos.x, o.pos.y)) { mutableListOf() } += o }
    fixedObstacles.forEach { if (it.pos.x < BRIAR_WIDTH) plant(it) }
    out.forEach(::plant)
    repeat(9000) {
      val p = Vec2(2f + rnd.nextFloat() * (BRIAR_WIDTH - 4.5f), 3f + rnd.nextFloat() * (height - 6f))
      val odds = when {
        briarMap.sites.any { it.center.dist(p) < it.halfW } -> 0.04f
        groves.any { it.first.dist(p) < it.second } -> 1f
        else -> 0.7f
      }
      val kept = rnd.nextFloat() < odds
      val r = 0.45f + rnd.nextFloat() * 0.35f
      val roll = rnd.nextInt(10)
      val variant = rnd.nextInt(3)
      if (!kept || (p.x < WildPaths.HOME_X && p.y < WildPaths.HOME_Y) || !openWoodland(p) || isSolidAt(p)) return@repeat
      if (camped.any { it.dist(p) < 3.2f }) return@repeat
      for (dx in -1..1) for (dy in -1..1) if (standing[key(p.x + dx * 4f, p.y + dy * 4f)]?.any { it.pos.dist(p) < it.radius + r + 1f } == true) return@repeat
      out += tree(p, r, roll, variant).also(::plant)
    }
    return out
  }

  /** May the forest grow at [p]: off the paths, the fen hedge, Thornhide's hollow, the thorn ring and every landmark? */
  private fun openWoodland(p: Vec2): Boolean =
    pathGap(p) >= 2.4f && abs(p.y - fenHedgeY) >= 1.6f && p.dist(wardenHollow) >= 6.4f && p.dist(bossArena) >= bossArenaRadius + 1.6f &&
      p.dist(cryptDoor) >= 4.5f && briarNpcs.none { it.dist(p) < 2.6f } && waysides[0].stone.dist(p) >= 3.4f

  private fun tree(p: Vec2, r: Float, roll: Int, variant: Int): Obstacle {
    val kind = when (roll) {
      in 0..4 -> ObstacleKind.TREE
      in 5..7 -> ObstacleKind.PINE
      8 -> ObstacleKind.ROCK
      else -> ObstacleKind.BUSH
    }
    return Obstacle(p, if (kind == ObstacleKind.BUSH) r * 0.8f else r, kind, variant)
  }

  private fun generateDressing(layoutSeed: Long, only: Zone? = null): ZoneDressing {
    val rnd = Random(layoutSeed * 7919L + 104729L)
    val warps = Waystone.entries.map { waystoneArrival(it) } + Lair.entries.map { lairPortal(it) }
    val obstacles = mutableListOf<Obstacle>()
    val breakables = mutableListOf<Breakable>()
    val chests = mutableListOf<Vec2>()
    val shrines = mutableListOf<Pair<ShrineKind, Vec2>>()
    val slag = mutableListOf<SlagPool>()
    val elites = mutableMapOf<Zone, Vec2>()
    /** Everything placed so far (centre, radius), to keep things apart. */
    val placed = mutableListOf<Pair<Vec2, Float>>()
    val landmarks = fixedNpcs.map { it.pos } + Waystone.entries.map { waystoneArrival(it) }
    val woods = ObstacleGrid(width, height, fixedObstacles + thicketWoods + layout.forest)

    for (r in recipes()) {
      if (only != null && r.zone != only) continue
      fun sample(areas: List<Area> = r.areas): Vec2 {
        val a = areas[rnd.nextInt(areas.size)]
        return Vec2(a.left + rnd.nextFloat() * (a.right - a.left), a.top + rnd.nextFloat() * (a.bottom - a.top))
      }

      /** Is a circle of [rad] at [p] free: on floor, off every route, clear of landmarks, camps and other things? */
      fun free(p: Vec2, rad: Float, routeGap: Float = 1.3f, spawnGap: Float = 2.2f): Boolean {
        if (zoneAt(p) != r.zone) return false
        val probe = rad + 0.55f
        for (dx in listOf(-probe, 0f, probe)) for (dy in listOf(-probe, 0f, probe)) if (isSolidAt(p + Vec2(dx, dy))) return false
        if (p.x < BRIAR_WIDTH) {
          if (p.y < 3f || p.y > height - 3f || p.x > BRIAR_WIDTH - 3f) return false
          // Nothing that gets re-rolled stands in sight of the square.
          if (p.x < WildPaths.HOME_X && p.y < WildPaths.HOME_Y) return false
          if (p.x in (hub.left - 2f)..(hub.right + 3f) && p.y in (hub.top - 2f)..(hub.bottom + 2f)) return false
          if (p.dist(bossArena) < bossArenaRadius + 2f + rad || p.dist(cryptDoor) < 5f) return false
        }
        if (r.keepClear.any { distToPath(p, it) < rad + routeGap }) return false
        if (landmarks.any { it.dist(p) < 3.6f + rad }) return false
        if (layout.homes.any { it.dist(p) < spawnGap + rad }) return false
        if (woods.anyNear(p.x, p.y, rad + 0.5f + ObstacleGrid.MAX_RADIUS) { it.pos.dist(p) < it.radius + rad + 0.5f }) return false
        if (placed.any { it.first.dist(p) < it.second + rad + 0.6f }) return false
        return true
      }

      fun place(rad: Float, tries: Int = 300, areas: List<Area> = r.areas, check: (Vec2) -> Boolean = { free(it, rad) }): Vec2? {
        repeat(tries) {
          val p = sample(areas)
          if (check(p)) { placed += p to rad; return p }
        }
        return null
      }

      // The elite camp first: it needs the most room, away from the entrance and the fixed camps. Each
      // zone always gets one: the constraints relax step by step, down to "anywhere on the zone's floor".
      // Kept out of aggro range of every arrival point (entrance, waystone, lair portal), so a warp
      // never drops the hero into a champion pack.
      fun clearOfArrivals(p: Vec2, d: Float) = p.dist(r.entrance) > d && warps.all { it.dist(p) > d }
      val site = if (!r.lootSites) null else place(1.6f, 500, r.eliteAreas) { free(it, 1.6f, routeGap = 0.6f, spawnGap = 4.0f) && clearOfArrivals(it, 12f) }
        ?: place(1.2f, 500, r.eliteAreas) { free(it, 1.2f, routeGap = 0.3f, spawnGap = 3.0f) && clearOfArrivals(it, 9f) }
        ?: place(0.8f, 1500, r.eliteAreas) { free(it, 0.8f, routeGap = 0f, spawnGap = 2.0f) && clearOfArrivals(it, 9f) }
        ?: place(0.8f, 800) { free(it, 0.8f, routeGap = 0f, spawnGap = 2.0f) }
        ?: r.areas.first().let { Vec2((it.left + it.right) / 2f, (it.top + it.bottom) / 2f) }
      if (site != null) elites[r.zone] = site
      // Obstacle clusters: 3–5 pieces scattered around a centre.
      repeat(r.clusters) {
        val c = place(1.6f) ?: return@repeat
        placed.removeAt(placed.lastIndex)
        repeat(3 + rnd.nextInt(3)) {
          val kind = r.clusterKinds[rnd.nextInt(r.clusterKinds.size)]
          val rad = when (kind) {
            ObstacleKind.BUSH, ObstacleKind.HEDGE -> 0.42f + rnd.nextFloat() * 0.2f
            ObstacleKind.GRAVESTONE -> 0.3f
            ObstacleKind.TREE -> 0.5f + rnd.nextFloat() * 0.2f
            else -> 0.35f + rnd.nextFloat() * 0.2f
          }
          val p = c + Vec2.fromAngle(rnd.nextFloat() * 6.2832f, rnd.nextFloat() * 1.4f)
          if (free(p, rad)) {
            placed += p to rad
            obstacles += Obstacle(p, rad, kind, rnd.nextInt(3))
          }
        }
      }
      // Crates and barrels, in small stacks of 1–3.
      var crates = 0
      while (crates < r.breakables) {
        val c = place(Breakable.RADIUS) ?: break
        breakables += Breakable(breakables.size, c, if (rnd.nextBoolean()) BreakableKind.CRATE else BreakableKind.BARREL, r.zone)
        crates++
        repeat(rnd.nextInt(r.stack)) {
          if (crates >= r.breakables) return@repeat
          val p = c + Vec2.fromAngle(rnd.nextFloat() * 6.2832f, 0.85f)
          if (free(p, Breakable.RADIUS)) {
            placed += p to Breakable.RADIUS
            breakables += Breakable(breakables.size, p, if (rnd.nextBoolean()) BreakableKind.CRATE else BreakableKind.BARREL, r.zone)
            crates++
          }
        }
      }
      repeat(r.chests) { place(0.6f)?.let { chests += it } }
      // Session 29: the Combat Shrine stands in its own side clearing, well off the main road.
      if (r.lootSites) shrines += ShrineKind.entries[rnd.nextInt(ShrineKind.entries.size)] to
        (regionMap(r.zone)!!.site(SiteRole.SHRINE).center + Vec2(rnd.nextFloat() * 3f - 1.5f, rnd.nextFloat() * 2f - 1.5f))
      repeat(r.slagPools) {
        val rad = 0.7f + rnd.nextFloat() * 0.5f
        place(rad) { free(it, rad, routeGap = 0.9f, spawnGap = 1.2f) }?.let { slag += SlagPool(it, rad) }
      }
    }
    // Session 29: the side cellars are always furnished alike (a zone's own redress leaves them be).
    if (only == null) for (c in cellars) {
      chests += c.chest
      c.crates.forEachIndexed { i, p -> breakables += Breakable(breakables.size, p, if (i % 2 == 0) BreakableKind.CRATE else BreakableKind.BARREL, c.zone) }
    }
    return ZoneDressing(layoutSeed, obstacles, breakables, chests, shrines, slag, elites)
  }

  private fun nearPath(p: Vec2, d: Float) = paths.any { distToPath(p, it) < d }

  private fun buildObstacles(rnd: Random): List<Obstacle> {
    val out = mutableListOf<Obstacle>()
    // ---- Oakhaven Watch: thatched cottages, market stall, smithy, well, lanterns ----
    // Session 18: pulled in around the compact plaza (Session 19: eased out with the roomier palisade).
    out += Obstacle(Vec2(4.4f, 14.6f), 1.25f, ObstacleKind.COTTAGE, 0)
    out += Obstacle(Vec2(4.9f, 20.6f), 1.25f, ObstacleKind.COTTAGE, 1)
    out += Obstacle(Vec2(8.7f, 25.2f), 1.25f, ObstacleKind.COTTAGE, 2) // Session 96: it made room for the Astrolabe
    out += Obstacle(Vec2(5.9f, 24.4f), 1.25f, ObstacleKind.COTTAGE, 3)
    out += Obstacle(stall, 0.95f, ObstacleKind.STALL)
    out += Obstacle(smithy, 1.0f, ObstacleKind.SMITHY)
    out += Obstacle(forge, 0.6f, ObstacleKind.FORGE)
    out += Obstacle(anvil, 0.32f, ObstacleKind.ANVIL)
    out += Obstacle(well, 0.6f, ObstacleKind.WELL)
    lanterns.forEachIndexed { i, p -> out += Obstacle(p, 0.15f, ObstacleKind.LANTERN, i) }
    // ---- Grimfang's thorn ring, open where the trail comes in (Session 29) ----
    val ringCount = 26
    for (i in 0 until ringCount) {
      val a = (i.toFloat() / ringCount) * 2f * PI.toFloat()
      val p = bossArena + Vec2.fromAngle(a, bossArenaRadius)
      if (nearPath(p, 2.4f)) continue
      out += Obstacle(p, 0.75f, ObstacleKind.THORNS, i % 3)
    }
    // ---- The crypt door's graveyard ----
    out += Obstacle(cryptDoor + Vec2(-1.8f, -0.8f), 0.55f, ObstacleKind.ROCK, 1)
    out += Obstacle(cryptDoor + Vec2(1.8f, -0.8f), 0.55f, ObstacleKind.ROCK, 2)
    for ((i, g) in listOf(Vec2(-3.8f, 3.6f), Vec2(-2.6f, 4.8f), Vec2(3.4f, 2.6f), Vec2(4.4f, 4.2f), Vec2(5.4f, 2.2f)).withIndex()) {
      if (!nearPath(cryptDoor + g, 1.3f)) out += Obstacle(cryptDoor + g, 0.3f, ObstacleKind.GRAVESTONE, i)
    }
    // ---- Session 29: the courtyards' standing stonework, at each one's corners, clear of the roads ----
    fun corners(m: RegionMap, every: Int, place: (Vec2, Int) -> Unit) = m.sites.forEachIndexed { i, s ->
      if (i % every != 0 || s.role == SiteRole.ENTRANCE || s.role == SiteRole.CELLAR) return@forEachIndexed
      for ((k, d) in listOf(Vec2(-1f, -1f), Vec2(1f, -1f), Vec2(-1f, 1f), Vec2(1f, 1f)).withIndex()) {
        val p = s.center + Vec2(d.x * (s.halfW - 2.4f), d.y * (s.halfH - 2.4f))
        if (m.links.none { distToPath(p, it.path) < 2.6f } && m.wayside.stone.dist(p) >= Wayside.RADIUS + 1.3f && fixedNpcs.none { it.pos.dist(p) < 2.4f }) place(p, i * 4 + k)
      }
    }
    corners(abbeyMap, 1) { p, i -> out += Obstacle(p, if (i % 3 == 0) 0.6f else 0.55f, ObstacleKind.PILLAR, i) }
    corners(foundryMap, 1) { p, i -> out += if ((i / 4) % 2 == 0) Obstacle(p, 0.9f, ObstacleKind.FURNACE) else Obstacle(p, 0.55f, ObstacleKind.BRASS_PILLAR) }
    corners(highroadMap, 1) { p, i -> out += if (i % 5 == 4) Obstacle(p, 0.6f, ObstacleKind.HEDGE, 1) else Obstacle(p, 0.5f, ObstacleKind.BROKEN_COLUMN, i % 3) }
    // The Highroad's tree lines: trunks rooted in the thicket all along the north and side rims of every clearing and lane.
    for (x in HIGHROAD_X.toInt() + 1 until (HIGHROAD_X + HIGHROAD_W).toInt() - 1) for (y in 2 until height.toInt() - 2) {
      if (!isSolidTile(x, y) || isSolidTile(x, y + 1) && isSolidTile(x - 1, y) && isSolidTile(x + 1, y)) continue
      val h = (x * 73856093) xor (y * 19349663)
      if ((h ushr 4) % 5 > 1) continue
      val p = Vec2(x + 0.5f, y + 0.3f)
      if (out.none { abs(it.pos.y - p.y) < 1.8f && it.pos.dist(p) < 1.8f }) out += Obstacle(p, 0.42f, if ((h ushr 9) % 3 == 0) ObstacleKind.PINE else ObstacleKind.TREE, (h ushr 12) % 3)
    }
    // Thornhide's hollow, open where the trail runs through (the fen hedge grows with the layout).
    for (i in 0 until 14) {
      val p = wardenHollow + Vec2.fromAngle(i / 14f * 2f * PI.toFloat(), 6.2f)
      if (!nearPath(p, 2.4f)) out += Obstacle(p, 0.6f, ObstacleKind.THORNS, i % 3)
    }
    // ---- Session 13: the Abbey Causeway's broken chapel columns, fen reeds and gatehouse pillars ----
    for ((i, p) in listOf(cw(25.8f, 9.8f), cw(36.2f, 9.8f), cw(25.8f, 30.2f), cw(36.2f, 30.2f)).withIndex()) {
      out += Obstacle(p, 0.5f, ObstacleKind.BROKEN_COLUMN, i % 3)
    }
    for (p in listOf(cw(22f, 40f), cw(40f, 48.2f), cw(31f, 48.4f), cw(21.6f, 48f))) out += Obstacle(p, 0.55f, ObstacleKind.BUSH, 2)
    // Session 42: the gatehouse pillars flank the north bridge's mouth into the yard.
    for (p in listOf(cw(45.9f, 7.0f), cw(50.1f, 7.0f))) out += Obstacle(p, 0.55f, ObstacleKind.PILLAR, 3)
    // ---- Lairs: twisted roots in the Den, bone pillars in the Sanctum, furnaces in the Works, ruins in the Court ----
    val denX = lair(Lair.ROOT_DEN).originX
    for ((i, p) in listOf(Vec2(14.5f, 13.5f), Vec2(25f, 13.5f), Vec2(14.5f, 26.5f), Vec2(25f, 26.5f), Vec2(2.5f, 16.5f), Vec2(7.5f, 23.5f)).withIndex()) {
      out += Obstacle(Vec2(denX + p.x, p.y), 0.6f, ObstacleKind.THORNS, i % 3)
    }
    val corners = listOf(Vec2(15f, 14f), Vec2(24f, 14f), Vec2(15f, 26f), Vec2(24f, 26f))
    val sanX = lair(Lair.OSSUARY_SANCTUM).originX
    for (p in corners) out += Obstacle(Vec2(sanX + p.x, p.y), 0.6f, ObstacleKind.PILLAR, 9)
    val worksX = lair(Lair.FOREMANS_WORKS).originX
    for (p in corners) out += Obstacle(Vec2(worksX + p.x, p.y), 0.7f, ObstacleKind.FURNACE)
    val courtX = lair(Lair.INQUISITORS_COURT).originX
    for ((i, p) in corners.withIndex()) out += Obstacle(Vec2(courtX + p.x, p.y), 0.55f, ObstacleKind.BROKEN_COLUMN, i % 3)
    // ---- The overworld's edge, and the woods in sight of town (Session 27: the rest grows with the layout) ----
    fun spot(p: Vec2, r: Float, gap: Float) = out.none { abs(it.pos.y - p.y) < 3f && it.pos.dist(p) < it.radius + r + gap }
    fun edgeTree(p: Vec2, r: Float) {
      if (p.y < 4f && p.x in (cryptDoor.x - 3f)..(cryptDoor.x + 3f)) return // keep the crypt door's backdrop clear
      if (!nearPath(p, 2.2f) && spot(p, r, 0.3f)) tree(p, r, rnd.nextInt(8), rnd.nextInt(3)).let { if (!palisade.crowdedBy(it)) out += it }
    }
    // Session 29: old ruins: a broken ring of columns about the waystone and in every fourth glade.
    briarMap.sites.forEachIndexed { i, s ->
      if (s.role != SiteRole.WAYSTONE && (s.role != SiteRole.GLADE || i % 4 != 2)) return@forEachIndexed
      for (k in 0 until 7) {
        val p = s.center + Vec2.fromAngle(k * 0.9f + i, s.halfW - 1.9f)
        if (!nearPath(p, 1.9f) && briarNpcs.none { it.dist(p) < 2.8f } && waysides[0].foot.dist(p) >= 1.8f) out += Obstacle(p, if (k % 3 == 2) 0.42f else 0.5f, if (k % 3 == 2) ObstacleKind.RUBBLE else ObstacleKind.BROKEN_COLUMN, k % 3)
      }
    }
    // Session 29: the perimeter tree line, two trunks deep.
    for (rank in 0..1) {
      val d = 1.1f + rank * 1.7f
      var t = rank * 1.1f
      while (t < BRIAR_WIDTH - 1.2f) {
        edgeTree(Vec2(t + rnd.nextFloat(), d + rnd.nextFloat() * 0.5f), 0.8f)
        edgeTree(Vec2(t + rnd.nextFloat(), height - d - rnd.nextFloat() * 0.5f), 0.8f)
        t += 2.1f
      }
      t = rank * 1.1f
      while (t < height - 1.2f) {
        edgeTree(Vec2(d + rnd.nextFloat() * 0.5f, t + rnd.nextFloat()), 0.8f)
        edgeTree(Vec2(BRIAR_WIDTH - d - rnd.nextFloat() * 0.5f, t + rnd.nextFloat()), 0.8f)
        t += 2.1f
      }
    }
    repeat(900) {
      val p = Vec2(rnd.nextFloat() * WildPaths.HOME_X, rnd.nextFloat() * WildPaths.HOME_Y)
      if (p.x in (hub.left - 1.5f)..(hub.right + 2.5f) && p.y in (hub.top - 1.5f)..(hub.bottom + 1.5f)) return@repeat
      if (rnd.nextFloat() > 0.16f || p.y < 3f || p.x < 3f || !openWoodland(p)) return@repeat
      val r = 0.45f + rnd.nextFloat() * 0.35f
      if (!isSolidAt(p) && spot(p, r, 0.5f)) tree(p, r, rnd.nextInt(10), rnd.nextInt(3)).let { if (!palisade.crowdedBy(it)) out += it }
    }
    return out
  }

  companion object {
    /** The farthest any brazier's or lantern's pool of light reaches at its brightest, in tiles. */
    const val FIRELIGHT = 3.05f
    /** The overworld's width; everything east of it is tile-grid rock. Session 29: 128 (was 76). */
    const val BRIAR_WIDTH = 128f
    /** A tile-grid wild region's width: [WildernessGen.COLS] cells and a margin (was 52–64). */
    private const val REGION_W = 100f
    /** Where the crypt region begins, and its width (crypt-local x runs 0 until CRYPT_W). */
    const val CRYPT_X = 132f
    const val CRYPT_W = REGION_W
    /** Where Grimfang's Root-Den and the Ossuary Sanctum begin (each [LairLayout.LAIR_W] wide). */
    const val DEN_X = 236f
    const val SANCTUM_X = 266f
    /** Session 4: the Coppermill Foundry, King's Blighted Highroad, and their two Boss Lairs. */
    const val FOUNDRY_X = 296f
    const val FOUNDRY_W = REGION_W
    /** Session 33: hedge clumps this near Grimfang's ring or Thornhide's hollow are blighted. */
    const val BLIGHT_CREEP = 16f
    const val HIGHROAD_X = 400f
    const val HIGHROAD_W = REGION_W
    const val WORKS_X = 504f
    const val COURT_X = 534f
    /** [slide] never moves a body further than this at once: well under a tile. */
    private const val SLIDE_STEP = 0.25f
    /** Session 13: the Abbey Causeway; Session 29: the side cellars' column; the Shattered Crown Rift box (72 × 80 tiles). */
    const val CAUSEWAY_X = 566f
    const val CAUSEWAY_W = 56f
    const val CELLAR_X = 626f
    const val RIFT_X = 660f
    private const val SQRT_HALF = 0.70710677f
    const val RIFT_W = 72f
    /** Session 43: the hidden Trap Proving Ground, east of the Rift box. */
    const val PROVING_X = RIFT_X + RIFT_W + 4f
    /** Session 45: Act II's three cavern boxes, east of the Proving Ground: the Lantern-Hold, the Fungal Wilds, the Crystal Galleries. */
    const val DEEP_X = PROVING_X + ProvingGround.W + 4f
    const val WILDS_X = DEEP_X + Deepdelve.HOLD_W + 4f
    const val GALLERY_X = WILDS_X + Deepdelve.WILDS_W + 4f
    /** Session 49: Act II's finale, east of them: the Sunken Mycelium and the Hollow Throne. */
    const val MYCELIUM_X = GALLERY_X + Deepdelve.GALLERY_W + 4f
    const val THRONE_X = MYCELIUM_X + Deepdelve.MYCELIUM_W + 4f
    /** Session 52: the Petrified Root-Vaults (dug last, so furthest east; the way down leads through it to the Throne). */
    const val VAULTS_X = THRONE_X + Deepdelve.THRONE_W + 4f
    /** Session 60: Act III's Sunstone Approach. */
    const val SPIRE_X = VAULTS_X + Deepdelve.VAULTS_W + 4f
    /** Session 61: and its Clockwork Belfry. */
    const val BELFRY_X = SPIRE_X + SunstoneApproach.W + 4f
    /** Session 65: and its Summit. */
    const val SUMMIT_X = BELFRY_X + ClockworkBelfry.W + 4f
    /** Session 69: Act IV's Starfall Sanctum. */
    /** Session 96: from a throne's seat to the step before its arch, where a hero reaches it. */
    val THRONE_STEP = Vec2(0f, 1.2f)
    const val STARFALL_X = SUMMIT_X + SunstoneSummit.W + 4f
    /** Session 70: and its Astral Causeway. */
    const val STAR_ROAD_X = STARFALL_X + StarfallSanctum.W + 4f
    /** Session 71: and its Star-Crown Observatory, last on the map. */
    const val OBSERVATORY_X = STAR_ROAD_X + AstralCauseway.W + 4f
    /** Session 79: the two mid-Act chapters, built last. */
    const val HALLS_X = OBSERVATORY_X + StarCrownObservatory.W + 4f
    const val MEWS_X = HALLS_X + RunesawHalls.W + 4f
    const val VISION_X = MEWS_X + GildedMews.W + 4f
    /** Session 29: world height (was 80). The lairs, the Causeway and the Rifts keep to the top [CLASSIC_H] rows. */
    const val WORLD_H = 144f
    const val CLASSIC_H = 80f
    /** The cellars' zones, by region index ([ZoneDressing.ZONES] order). */
    val CELLAR_ZONES = listOf(Zone.BRIAR_CELLAR, Zone.ABBEY_CELLAR, Zone.FOUNDRY_CELLAR, Zone.HIGHROAD_CELLAR)
    const val WILD_CHESTS = 4
    private const val PATH_FIELD = 7f
    private const val FEN_GAP_HALF = 2.4f
    private const val CAMP_CLEARANCE = 8f

    /** Session 27: spawns this close together (tiles) are one camp and move together. */
    private const val CAMP_REACH = 4.5f
    private val ELITE_OFFSETS = listOf(Vec2(0f, 0f), Vec2(1.3f, 0.9f), Vec2(-1.3f, 0.9f))
  }
}
