package com.example.froddom.engine

import com.example.froddom.domain.ActPacing
import com.example.froddom.domain.RiftBiome
import com.example.froddom.domain.SealKey
import com.example.froddom.domain.StoryAct
import com.example.froddom.domain.Waystone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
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
}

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
  val arrival = Vec2(originX + 4.5f, 20f)
  val exit = Vec2(originX + 2f, 20f)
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

  /** Lair-local tile rooms [left, right) × [top, bottom). */
  val rooms: List<IntArray> = listOf(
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
  TREE, PINE, ROCK, BUSH, TENT, STALL, THORNS, COTTAGE, LANTERN, FORGE, PILLAR, GRAVESTONE, WELL,
  // Session 4: crypt/highroad rubble, the Foundry's furnaces, brass pillars and cog heaps, the Highroad's ruins.
  RUBBLE, FURNACE, BRASS_PILLAR, COG_HEAP, BROKEN_COLUMN, HEDGE,
  // Session 28: Garrick's open-sided smithy and his anvil (FORGE is the furnace beside them).
  SMITHY, ANVIL,
}

/** A round blocker (tree trunk, rock, cottage...). */
data class Obstacle(val pos: Vec2, val radius: Float, val kind: ObstacleKind, val variant: Int = 0)

/** An axis-aligned blocker: the Oakhaven palisade. */
data class Wall(val left: Float, val top: Float, val right: Float, val bottom: Float)

/** A walkable region the camera stays inside (the overworld, or the crypts). */
data class Area(val left: Float, val top: Float, val right: Float, val bottom: Float) {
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
  STASH("Shared Stash Chest", "Open", 0.55f),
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
  /** Oakhaven's Rift Stone: opens Shattered Crown Rifts once the Sun-Seed Crown is reforged. */
  RIFT_STONE("Rift Stone", "Rifts", 0.55f),
  /** A Rift's way out: [Npc.id] 0 is the entrance portal (abandons the Rift), 1 the Guardian's victory portal. */
  RIFT_EXIT("Rift Portal", "Leave", 0.55f),
}

/**
 * An interactive thing in the world. [id] tells apart several of a kind (waystone / lair ordinal, chest
 * or shrine index); [variant] carries a shrine's [ShrineKind] ordinal.
 */
data class Npc(val kind: NpcKind, val pos: Vec2, val id: Int = 0, val variant: Int = 0) {
  val waystone: Waystone? get() = if (kind == NpcKind.WAYSTONE) Waystone.entries[id] else null
  val lair: Lair? get() = if (kind == NpcKind.LAIR_PORTAL || kind == NpcKind.LAIR_EXIT || kind == NpcKind.TOWN_PORTAL) Lair.entries[id] else null
  val shrine: ShrineKind? get() = if (kind == NpcKind.SHRINE) ShrineKind.entries[variant] else null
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
 * Landmarks, walls and rooms are fixed, and so are the map's edge and the woods in sight of town (seeded by [seed]).
 * Session 27: the [WildLayout] (path bends, groves, creature camps) and the [ZoneDressing] (clusters, crates, chests, shrines, slag, elite camp sites) is
 * seeded by [layoutSeed] and re-rolled by [redress] on every zone reset.
 */
class World(seed: Int = 7, layoutSeed: Long = 1L) {
  val width = RIFT_X + RIFT_W + 2f
  /** Session 8: doubled from 40 so every region has a southern wing (the lairs and old halls keep their spots). */
  val height = WORLD_H

  // ---- Oakhaven Watch ----
  /**
   * Session 18: a compact village square ringed around the Healing Campfire, so every NPC, quest badge and
   * landmark is on screen at spawn and a few steps from the fire. Session 19 gave it breathing room (18 × 14
   * tiles, was 16 × 12). The east gate still opens onto the Hollow trail at y 17.2–22.8; the North Gate sits on
   * the plaza's north spoke.
   */
  val hub = Wall(3f, 12.5f, 21f, 26.5f)
  val gateTop = 17.2f
  val gateBottom = 22.8f
  val northGateLeft = 11.1f
  val northGateRight = 13.9f
  val campfire = Vec2(13f, 20f)
  /** The round cobbled plaza's radius around the campfire (Session 18: 3.9; Session 19: 4.6). */
  val plazaRadius = 4.6f
  /** Just north-east of the fire, so the camera frames the whole square (badges up top, the south edge below). */
  val heroSpawn = Vec2(14.2f, 18.4f)
  val forge = Vec2(19.7f, 24.7f)
  /** Session 28: the open-sided smithy behind Garrick's furnace and anvil. */
  val smithy = Vec2(18.7f, 23.0f)
  /** Session 28: on Garrick's right hand, where his hammer falls. */
  val anvil = Vec2(17.3f, 23.5f)
  /** Session 28: the village well stands on the plaza itself, west of the fire that holds its centre. */
  val well = Vec2(10.7f, 19.8f)
  /** Session 18: south-east of the fire. Session 28: a step south, so the smithy behind him stays off the east street. */
  val garrick = Vec2(16.3f, 22.9f)
  /** Session 18: Bramwell's stall south-west of the fire, Bramwell in front (south) of its counter. */
  val stall = Vec2(10.3f, 22.4f)
  val quartermaster = Vec2(10.3f, 23.75f)
  val elder = Vec2(10.4f, 17.1f)
  /**
   * Session 19: the Shared Stash moved from Garrick's feet to the plaza's west edge, between the Elder and
   * Bramwell's stall (3+ tiles from each, 8+ from Garrick), so standing at the forge never offers "Open".
   */
  val stash = Vec2(8.4f, 19.5f)

  // ---- Briar Hollow ----
  val bossArena = Vec2(67f, 20f)
  val bossArenaRadius = 7.5f
  val cryptDoor = Vec2(64f, 6.2f)
  /** Where you stand after climbing out of the crypts. */
  val cryptReturn = Vec2(64f, 7.9f)
  /** Session 8: Old Thornhide's hollow at the bottom of the Bogwater Fen, the Briar's southern wing. */
  val wardenHollow = Vec2(56f, 68f)
  /** The Fen is walled off from the upper Hollow by a thorn hedge, crossed only where the fen trail runs. */
  val fenHedgeY = 42f
  val fenGap: ClosedFloatingPointRange<Float> get() = layout.fenGap

  // ---- Sunken Abbey Crypts (crypt-local tile coordinates are offset by CRYPT_X) ----
  val cryptArrival = Vec2(CRYPT_X + 4.5f, 20f)
  val cryptStairs = Vec2(CRYPT_X + 2.0f, 20f)
  val abbotHall = Vec2(CRYPT_X + 45.5f, 20f)
  /** The Coppermill sluice-gate in the north wall of the Abbot's hall, and where you stand on coming back up. */
  val foundryGate = Vec2(CRYPT_X + 45.5f, 10.9f)
  val foundryReturn = Vec2(CRYPT_X + 45.5f, 12.7f)

  // ---- The Coppermill Foundry (local x offset FOUNDRY_X) ----
  val foundryArrival = Vec2(FOUNDRY_X + 4.5f, 20f)
  val foundryStairs = Vec2(FOUNDRY_X + 2.0f, 20f)
  val foundryPortal = Vec2(FOUNDRY_X + 46.5f, 20f)
  val highroadGate = Vec2(FOUNDRY_X + 51.5f, 10.4f)
  val highroadReturn = Vec2(FOUNDRY_X + 51.5f, 12.2f)

  // ---- King's Blighted Highroad (local x offset HIGHROAD_X) ----
  val highroadArrival = Vec2(HIGHROAD_X + 4.5f, 20f)
  val highroadExit = Vec2(HIGHROAD_X + 2.0f, 20f)
  val highroadPortal = Vec2(HIGHROAD_X + 58.5f, 20f)

  // ---- Session 13: the Abbey Causeway (local x offset CAUSEWAY_X) ----
  val causewayArrival = Vec2(CAUSEWAY_X + 4.5f, 20f)
  val causewayExit = Vec2(CAUSEWAY_X + 2.0f, 20f)
  val postern = Vec2(CAUSEWAY_X + 53.6f, 20f)
  val vesperHome = Vec2(CAUSEWAY_X + 50.5f, 20f)

  // ---- Session 13: Oakhaven's Rift Stone, and the Rift box (rebuilt for every Rift) ----
  /** Session 18: on the plaza's south edge, below the fire (its plate hangs below its plinth). */
  val riftStone = Vec2(13.9f, 23.6f)
  val riftBox = Area(RIFT_X, 0f, RIFT_X + RIFT_W, height)

  val overworld = Area(0f, 0f, BRIAR_WIDTH, height)
  val causeway = Area(CAUSEWAY_X, 0f, CAUSEWAY_X + CAUSEWAY_W, height)
  val crypts = Area(CRYPT_X, 0f, CRYPT_X + CRYPT_W, height)
  val den = Area(DEN_X, 0f, DEN_X + LairLayout.LAIR_W, height)
  val sanctum = Area(SANCTUM_X, 0f, SANCTUM_X + LairLayout.LAIR_W, height)
  val foundry = Area(FOUNDRY_X, 0f, FOUNDRY_X + FOUNDRY_W, height)
  val highroad = Area(HIGHROAD_X, 0f, HIGHROAD_X + HIGHROAD_W, height)
  val works = Area(WORKS_X, 0f, WORKS_X + LairLayout.LAIR_W, height)
  val court = Area(COURT_X, 0f, COURT_X + LairLayout.LAIR_W, height)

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
  fun setSealed(l: Lair, on: Boolean) { if (on) sealed += l else sealed -= l }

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

  /** Fixed NPCs, the dressing's chests and shrines, open Town Portals and the Rift's portals. */
  private fun rebuildNpcs() {
    npcs = fixedNpcs + dressingNpcs(dressing) + townPortalNpcs() + riftExits
  }

  // ---- Session 13: the Shattered Crown Rift box ----
  /** The current Rift's rooms and corridors (absolute tile rects), empty when no Rift is open. */
  var riftRooms: List<IntArray> = emptyList()
    private set
  /** The open Rift's biome, for the renderer (null when none is open). */
  var riftBiome: RiftBiome? = null
    private set
  private var riftExits: List<Npc> = emptyList()

  /** Carves a Rift's floor (every other tile of the box is rock). An empty list seals the box again. */
  fun buildRift(rooms: List<IntArray>, biome: RiftBiome?) {
    val x0 = RIFT_X.toInt()
    val x1 = (RIFT_X + RIFT_W).toInt()
    for (x in x0 until x1) {
      val col = dungeonFloor[x - BRIAR_WIDTH.toInt()]
      for (y in col.indices) col[y] = rooms.any { r -> x >= r[0] && x < r[2] && y >= r[1] && y < r[3] }
    }
    riftRooms = rooms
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
  private val waystonePositions = mapOf(
    // Session 18: just north of the fire, on the plaza's north rim beside the North Gate spoke.
    Waystone.OAKHAVEN to Vec2(13.9f, 17.1f),
    // Session 8: deep in each region, in the forward hall before its Boss Lair.
    Waystone.SUNKEN_ABBEY to Vec2(CRYPT_X + 45.5f, 26f),
    Waystone.COPPERMILL_FOUNDRY to Vec2(FOUNDRY_X + 46.5f, 27.5f),
    Waystone.KINGS_HIGHROAD to Vec2(HIGHROAD_X + 48.5f, 17.8f),
    Waystone.ABBEY_CAUSEWAY to Vec2(CAUSEWAY_X + 6.5f, 15.6f),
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
  ) + Waystone.entries.map { Npc(NpcKind.WAYSTONE, waystonePos(it), it.ordinal) } +
    Lair.entries.map { Npc(NpcKind.LAIR_PORTAL, lairPortal(it), it.ordinal) } +
    Lair.entries.map { Npc(NpcKind.LAIR_EXIT, lair(it).exit, it.ordinal) }

  val walls: List<Wall> = run {
    val t = 0.5f
    listOf(
      Wall(hub.left, hub.top - t, northGateLeft, hub.top + t),
      Wall(northGateRight, hub.top - t, hub.right + t, hub.top + t),
      Wall(hub.left, hub.bottom - t, hub.right + t, hub.bottom + t),
      Wall(hub.left - t, hub.top, hub.left + t, hub.bottom),
      Wall(hub.right - t, hub.top, hub.right + t, gateTop),
      Wall(hub.right - t, gateBottom, hub.right + t, hub.bottom),
    )
  }

  /**
   * The dirt trail through the Hollow, the fen trail (from the trail's fork south through the hedge gap to Thornhide's
   * hollow) and the old Watch road from the North Gate to the crypt door. Session 27: curves whose bends are
   * re-rolled with the [layout]; trees and dressing keep off them.
   */
  val trail: List<Vec2> get() = layout.trail
  val fenTrail: List<Vec2> get() = layout.fenTrail
  val northRoad: List<Vec2> get() = layout.northRoad

  /**
   * Cobblestone spokes inside the town walls (polylines). Session 18: the one street runs from the east gate
   * into the round plaza and out through the North Gate; the renderer draws it under the plaza disc, so
   * nothing crosses at the fire.
   */
  val hubPaths: List<List<Vec2>> = listOf(
    listOf(Vec2(22f, 20f), campfire, Vec2(12.5f, 12.5f)),
  )

  val lanterns: List<Vec2> = listOf(
    Vec2(11.0f, 13.4f), Vec2(14.2f, 13.4f), Vec2(20.0f, 18.6f), Vec2(20.0f, 21.4f), Vec2(17.8f, 25.6f),
    Vec2(9.0f, 25.6f),
  )

  /** Crypt floor: walkable rooms and corridors, in crypt-local tile rectangles [left, right) × [top, bottom). */
  private val cryptRooms: List<IntArray> = listOf(
    intArrayOf(1, 14, 13, 26),   // entrance hall
    intArrayOf(13, 18, 21, 22),  // west corridor
    intArrayOf(21, 8, 35, 32),   // pillared nave
    intArrayOf(27, 5, 30, 8),    // north passage
    intArrayOf(23, 1, 34, 5),    // chapel
    intArrayOf(27, 32, 30, 34),  // south passage
    intArrayOf(23, 34, 34, 39),  // ossuary
    intArrayOf(35, 18, 40, 22),  // east corridor
    intArrayOf(40, 10, 51, 30),  // Abbot's hall
    // ---- Session 8: the southern wing, down the stair under the ossuary ----
    intArrayOf(27, 39, 30, 44),  // ossuary stair
    intArrayOf(10, 44, 46, 58),  // catacomb galleries
    intArrayOf(2, 47, 10, 55),   // bone chapel (west side chamber)
    intArrayOf(27, 58, 30, 62),  // cloister passage
    intArrayOf(14, 62, 44, 76),  // the drowned cloister
    intArrayOf(44, 64, 51, 72),  // Graveknell's reliquary (east side chamber)
  )

  /** The Coppermill Foundry, foundry-local. */
  private val foundryRooms: List<IntArray> = listOf(
    intArrayOf(1, 14, 12, 26),   // sluice yard (entrance)
    intArrayOf(12, 18, 17, 22),  // west culvert
    intArrayOf(17, 8, 33, 32),   // casting hall
    intArrayOf(23, 5, 27, 8),    // north flue
    intArrayOf(18, 1, 32, 5),    // smelter
    intArrayOf(23, 32, 27, 34),  // south flue
    intArrayOf(18, 34, 32, 39),  // boiler room
    intArrayOf(33, 17, 38, 23),  // east culvert
    intArrayOf(38, 9, 53, 31),   // the Foreman's gallery
    // ---- Session 8: the southern wing, under the boiler room ----
    intArrayOf(23, 39, 27, 44),  // lower flue
    intArrayOf(8, 44, 44, 58),   // the gearworks
    intArrayOf(44, 47, 54, 55),  // the Overseer's vault (east side chamber)
    intArrayOf(23, 58, 27, 62),  // cistern passage
    intArrayOf(12, 62, 40, 76),  // cooling cisterns
    intArrayOf(40, 66, 48, 74),  // pump room (east side chamber)
  )

  /** King's Blighted Highroad, highroad-local: hedge-walled causeway, ruined village, court approach. */
  private val highroadRooms: List<IntArray> = listOf(
    intArrayOf(1, 13, 14, 27),   // the broken toll-gate
    intArrayOf(14, 16, 30, 24),  // west causeway
    intArrayOf(30, 5, 45, 35),   // ruined village
    intArrayOf(45, 16, 52, 24),  // east causeway
    intArrayOf(52, 9, 63, 31),   // the Court approach
    // ---- Session 8: the southern wing, down the lane from the ruined village ----
    intArrayOf(36, 35, 40, 42),  // south lane
    intArrayOf(18, 42, 56, 58),  // the gibbet fields
    intArrayOf(4, 45, 18, 56),   // blighted orchard (west side chamber)
    intArrayOf(38, 58, 42, 62),  // keep gate
    intArrayOf(26, 62, 54, 77),  // the hedge-maze keep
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
    intArrayOf(38, 18, 46, 22),  // east bridge
    intArrayOf(46, 11, 55, 29),  // the gatehouse yard
  )

  private fun offset(rooms: List<IntArray>, x: Float) = rooms.map { intArrayOf(it[0] + x.toInt(), it[1], it[2] + x.toInt(), it[3]) }

  /** Every tile-grid room (crypt, Foundry, Highroad, lairs) in absolute tile coordinates. */
  private val dungeonRooms: List<IntArray> =
    offset(cryptRooms, CRYPT_X) + offset(foundryRooms, FOUNDRY_X) + offset(highroadRooms, HIGHROAD_X) +
      lairLayouts.values.flatMap { l -> offset(l.rooms.toList(), l.originX) } + offset(causewayRooms, CAUSEWAY_X)

  /** Walkable tile-grid tiles, indexed from x = [BRIAR_WIDTH]. */
  private val dungeonFloor: Array<BooleanArray> = Array((width - BRIAR_WIDTH).toInt()) { lx ->
    val x = lx + BRIAR_WIDTH.toInt()
    BooleanArray(height.toInt()) { y -> dungeonRooms.any { r -> x >= r[0] && x < r[2] && y >= r[1] && y < r[3] } }
  }

  /** Wall-mounted torches: underground wall tiles that face a floor tile to their south, spaced out. */
  val torches: List<Vec2> = buildList {
    for (lx in dungeonFloor.indices) for (ly in 0 until height.toInt() - 1) {
      if (!dungeonFloor[lx][ly] && dungeonFloor[lx][ly + 1] && (lx + ly) % 4 == 0) {
        val p = Vec2(BRIAR_WIDTH + lx + 0.5f, ly + 0.75f)
        if (zoneAt(p).underground) add(p)
      }
    }
  }

  private fun crypt(x: Float, y: Float) = Vec2(CRYPT_X + x, y)
  private fun fnd(x: Float, y: Float) = Vec2(FOUNDRY_X + x, y)
  private fun hr(x: Float, y: Float) = Vec2(HIGHROAD_X + x, y)
  private fun cw(x: Float, y: Float) = Vec2(CAUSEWAY_X + x, y)

  val spawns: List<SpawnPoint> = listOf(
    // ---- Briar Hollow (kept first: quest and tests rely on this order) ----
    // Camp 1: thornrats near the gate
    SpawnPoint(EnemyType.BRIAR_RAT, Vec2(30f, 15f)), SpawnPoint(EnemyType.BRIAR_RAT, Vec2(31.5f, 14f)),
    SpawnPoint(EnemyType.BRIAR_RAT, Vec2(32f, 16f)),
    // Camp 2: toads and a rat in the southern glade
    SpawnPoint(EnemyType.BRIAR_TOAD, Vec2(32f, 28f)), SpawnPoint(EnemyType.BRIAR_TOAD, Vec2(34f, 29.5f)),
    SpawnPoint(EnemyType.BRIAR_RAT, Vec2(33f, 26.5f)),
    // Camp 3: boar wallow on the trail
    SpawnPoint(EnemyType.BRIAR_BOAR, Vec2(42f, 21f)), SpawnPoint(EnemyType.BRIAR_RAT, Vec2(40.5f, 22.5f)),
    SpawnPoint(EnemyType.BRIAR_RAT, Vec2(43.5f, 22.5f)),
    // Camp 4: northern ridge
    SpawnPoint(EnemyType.BRIAR_TOAD, Vec2(47f, 10f)), SpawnPoint(EnemyType.BRIAR_TOAD, Vec2(50f, 11f)),
    SpawnPoint(EnemyType.BRIAR_BOAR, Vec2(48.5f, 12.5f)),
    // Camp 5: southern thicket
    SpawnPoint(EnemyType.BRIAR_RAT, Vec2(50f, 31f)), SpawnPoint(EnemyType.BRIAR_RAT, Vec2(52f, 32f)),
    SpawnPoint(EnemyType.BRIAR_RAT, Vec2(51f, 29.5f)), SpawnPoint(EnemyType.BRIAR_TOAD, Vec2(53.5f, 30f)),
    // Camp 6: the approach to the thorn ring
    SpawnPoint(EnemyType.BRIAR_BOAR, Vec2(57f, 25f)), SpawnPoint(EnemyType.BRIAR_TOAD, Vec2(58f, 15.5f)),
    SpawnPoint(EnemyType.BRIAR_TOAD, Vec2(56f, 16.5f)),
    // Grimfang, in his Root-Den
    SpawnPoint(EnemyType.GRIMFANG, lair(Lair.ROOT_DEN).bossHome),

    // ---- Sunken Abbey Crypts ----
    SpawnPoint(EnemyType.ABBEY_RAT_KNIGHT, crypt(18f, 20f)),
    // Nave
    SpawnPoint(EnemyType.ABBEY_RAT_KNIGHT, crypt(25f, 12f)), SpawnPoint(EnemyType.ABBEY_RAT_KNIGHT, crypt(27f, 13.5f)),
    SpawnPoint(EnemyType.CANDLE_WRAITH, crypt(31f, 12f)), SpawnPoint(EnemyType.CANDLE_WRAITH, crypt(30f, 27f)),
    SpawnPoint(EnemyType.CANDLE_WRAITH, crypt(25.5f, 27.5f)), SpawnPoint(EnemyType.STONE_GARGOYLE, crypt(28f, 20f)),
    // Chapel
    SpawnPoint(EnemyType.CANDLE_WRAITH, crypt(25f, 3f)), SpawnPoint(EnemyType.CANDLE_WRAITH, crypt(31.5f, 3f)),
    SpawnPoint(EnemyType.STONE_GARGOYLE, crypt(28.5f, 2.5f)),
    // Ossuary
    SpawnPoint(EnemyType.ABBEY_RAT_KNIGHT, crypt(25f, 36.5f)), SpawnPoint(EnemyType.ABBEY_RAT_KNIGHT, crypt(31.5f, 36.5f)),
    SpawnPoint(EnemyType.CANDLE_WRAITH, crypt(28.5f, 37f)),
    // Guarding the Abbot's hall (and the portal to his Sanctum)
    SpawnPoint(EnemyType.STONE_GARGOYLE, crypt(38f, 20f)),
    SpawnPoint(EnemyType.ABBEY_RAT_KNIGHT, crypt(44f, 14f)), SpawnPoint(EnemyType.ABBEY_RAT_KNIGHT, crypt(49f, 13.5f)),
    // Abbot Hollowbone, in the Ossuary Sanctum
    SpawnPoint(EnemyType.ABBOT_HOLLOWBONE, lair(Lair.OSSUARY_SANCTUM).bossHome),

    // ---- The Coppermill Foundry ----
    SpawnPoint(EnemyType.CLOCKWORK_SAPPER, fnd(14.5f, 20f)),
    // Casting hall
    SpawnPoint(EnemyType.CLOCKWORK_SAPPER, fnd(21f, 13f)), SpawnPoint(EnemyType.CLOCKWORK_SAPPER, fnd(23f, 14.5f)),
    SpawnPoint(EnemyType.CINDER_ELEMENTAL, fnd(29f, 13f)), SpawnPoint(EnemyType.CINDER_ELEMENTAL, fnd(28.5f, 27f)),
    SpawnPoint(EnemyType.BRASS_AUTOMATON, fnd(25f, 20f)), SpawnPoint(EnemyType.CLOCKWORK_SAPPER, fnd(21f, 26.5f)),
    // Smelter
    SpawnPoint(EnemyType.CINDER_ELEMENTAL, fnd(21f, 3f)), SpawnPoint(EnemyType.CINDER_ELEMENTAL, fnd(29f, 3f)),
    SpawnPoint(EnemyType.BRASS_AUTOMATON, fnd(25f, 2.8f)),
    // Boiler room
    SpawnPoint(EnemyType.CLOCKWORK_SAPPER, fnd(21f, 36.5f)), SpawnPoint(EnemyType.CLOCKWORK_SAPPER, fnd(29f, 36.5f)),
    SpawnPoint(EnemyType.CINDER_ELEMENTAL, fnd(25f, 37f)),
    // The Foreman's gallery
    SpawnPoint(EnemyType.BRASS_AUTOMATON, fnd(35.5f, 20f)),
    SpawnPoint(EnemyType.CLOCKWORK_SAPPER, fnd(42f, 14f)), SpawnPoint(EnemyType.CINDER_ELEMENTAL, fnd(49.5f, 12.5f)),
    SpawnPoint(EnemyType.CLOCKWORK_SAPPER, fnd(45.5f, 12.5f)),
    // Foreman Ironwhisker, in his Works
    SpawnPoint(EnemyType.FOREMAN_IRONWHISKER, lair(Lair.FOREMANS_WORKS).bossHome),

    // ---- King's Blighted Highroad ----
    SpawnPoint(EnemyType.HEDGE_KNIGHT, hr(20f, 19f)), SpawnPoint(EnemyType.HEDGE_KNIGHT, hr(25f, 21f)),
    SpawnPoint(EnemyType.OWL_MAGUS, hr(28f, 18f)),
    // Ruined village
    SpawnPoint(EnemyType.OWL_MAGUS, hr(34f, 9f)), SpawnPoint(EnemyType.HEDGE_KNIGHT, hr(36f, 11f)),
    SpawnPoint(EnemyType.DREAD_BADGER, hr(40.5f, 9.5f)), SpawnPoint(EnemyType.DREAD_BADGER, hr(34f, 29f)),
    SpawnPoint(EnemyType.OWL_MAGUS, hr(40f, 30.5f)), SpawnPoint(EnemyType.HEDGE_KNIGHT, hr(38f, 26f)),
    SpawnPoint(EnemyType.HEDGE_KNIGHT, hr(41.5f, 20f)), SpawnPoint(EnemyType.OWL_MAGUS, hr(32f, 20f)),
    // East causeway and the Court approach
    SpawnPoint(EnemyType.DREAD_BADGER, hr(54.5f, 20f)),
    SpawnPoint(EnemyType.OWL_MAGUS, hr(55f, 13f)), SpawnPoint(EnemyType.HEDGE_KNIGHT, hr(56f, 27f)),
    SpawnPoint(EnemyType.HEDGE_KNIGHT, hr(61f, 14f)), SpawnPoint(EnemyType.OWL_MAGUS, hr(61f, 27f)),
    SpawnPoint(EnemyType.DREAD_BADGER, hr(60.5f, 20.5f)),
    // High Inquisitor Vane, in his Court
    SpawnPoint(EnemyType.INQUISITOR_VANE, lair(Lair.INQUISITORS_COURT).bossHome),

    // ==== Session 8: the southern wings (appended, so every older spawn keeps its index) ====
    // ---- Briar Hollow: the Bogwater Fen ----
    SpawnPoint(EnemyType.BRIAR_RAT, Vec2(33f, 48f)), SpawnPoint(EnemyType.BRIAR_RAT, Vec2(34.5f, 46.8f)),
    SpawnPoint(EnemyType.BRIAR_TOAD, Vec2(32.5f, 50f)),
    SpawnPoint(EnemyType.BRIAR_BOAR, Vec2(47f, 46.5f)), SpawnPoint(EnemyType.BRIAR_RAT, Vec2(48.8f, 48f)),
    SpawnPoint(EnemyType.BRIAR_TOAD, Vec2(27f, 58f)), SpawnPoint(EnemyType.BRIAR_TOAD, Vec2(29f, 59.6f)),
    SpawnPoint(EnemyType.BRIAR_RAT, Vec2(28.5f, 56.4f)),
    SpawnPoint(EnemyType.BRIAR_BOAR, Vec2(43.5f, 61f)), SpawnPoint(EnemyType.BRIAR_RAT, Vec2(41.5f, 62.6f)),
    SpawnPoint(EnemyType.BRIAR_TOAD, Vec2(45.5f, 63f)),
    SpawnPoint(EnemyType.BRIAR_RAT, Vec2(63f, 52f)), SpawnPoint(EnemyType.BRIAR_RAT, Vec2(64.6f, 53.2f)),
    SpawnPoint(EnemyType.BRIAR_BOAR, Vec2(63.5f, 50.2f)),
    SpawnPoint(EnemyType.BRIAR_TOAD, Vec2(20f, 70f)), SpawnPoint(EnemyType.BRIAR_RAT, Vec2(22f, 71.2f)),
    SpawnPoint(EnemyType.BRIAR_RAT, Vec2(66f, 70f)), SpawnPoint(EnemyType.BRIAR_TOAD, Vec2(68f, 72f)),
    // ---- Sunken Abbey: catacomb galleries, bone chapel, drowned cloister ----
    SpawnPoint(EnemyType.ABBEY_RAT_KNIGHT, crypt(18f, 50f)), SpawnPoint(EnemyType.ABBEY_RAT_KNIGHT, crypt(20f, 52f)),
    SpawnPoint(EnemyType.CANDLE_WRAITH, crypt(31f, 47f)), SpawnPoint(EnemyType.CANDLE_WRAITH, crypt(34f, 55f)),
    SpawnPoint(EnemyType.STONE_GARGOYLE, crypt(39f, 51f)), SpawnPoint(EnemyType.CANDLE_WRAITH, crypt(24f, 55.5f)),
    SpawnPoint(EnemyType.CANDLE_WRAITH, crypt(5f, 49f)), SpawnPoint(EnemyType.ABBEY_RAT_KNIGHT, crypt(7.5f, 52f)),
    SpawnPoint(EnemyType.STONE_GARGOYLE, crypt(4f, 53f)),
    SpawnPoint(EnemyType.ABBEY_RAT_KNIGHT, crypt(19f, 66f)), SpawnPoint(EnemyType.ABBEY_RAT_KNIGHT, crypt(21f, 70f)),
    SpawnPoint(EnemyType.CANDLE_WRAITH, crypt(32f, 65f)), SpawnPoint(EnemyType.CANDLE_WRAITH, crypt(36f, 72f)),
    SpawnPoint(EnemyType.STONE_GARGOYLE, crypt(28f, 73f)), SpawnPoint(EnemyType.ABBEY_RAT_KNIGHT, crypt(40f, 67f)),
    // ---- The Coppermill Foundry: gearworks, Overseer's vault, cooling cisterns, pump room ----
    SpawnPoint(EnemyType.CLOCKWORK_SAPPER, fnd(14f, 48f)), SpawnPoint(EnemyType.CLOCKWORK_SAPPER, fnd(16f, 50f)),
    SpawnPoint(EnemyType.CINDER_ELEMENTAL, fnd(26f, 46.5f)), SpawnPoint(EnemyType.BRASS_AUTOMATON, fnd(31f, 52f)),
    SpawnPoint(EnemyType.CINDER_ELEMENTAL, fnd(38f, 55f)), SpawnPoint(EnemyType.CLOCKWORK_SAPPER, fnd(21f, 55f)),
    SpawnPoint(EnemyType.BRASS_AUTOMATON, fnd(48f, 49f)),
    SpawnPoint(EnemyType.CLOCKWORK_SAPPER, fnd(17f, 66f)), SpawnPoint(EnemyType.CINDER_ELEMENTAL, fnd(20f, 72f)),
    SpawnPoint(EnemyType.CINDER_ELEMENTAL, fnd(33f, 65f)), SpawnPoint(EnemyType.BRASS_AUTOMATON, fnd(30f, 72f)),
    SpawnPoint(EnemyType.CLOCKWORK_SAPPER, fnd(44f, 70f)), SpawnPoint(EnemyType.CLOCKWORK_SAPPER, fnd(45.5f, 72f)),
    // ---- King's Highroad: gibbet fields, blighted orchard, hedge-maze keep ----
    SpawnPoint(EnemyType.HEDGE_KNIGHT, hr(25f, 47f)), SpawnPoint(EnemyType.OWL_MAGUS, hr(28f, 52f)),
    SpawnPoint(EnemyType.DREAD_BADGER, hr(40f, 49f)), SpawnPoint(EnemyType.HEDGE_KNIGHT, hr(48f, 46f)),
    SpawnPoint(EnemyType.OWL_MAGUS, hr(51f, 54f)), SpawnPoint(EnemyType.HEDGE_KNIGHT, hr(35f, 55f)),
    SpawnPoint(EnemyType.OWL_MAGUS, hr(8f, 48f)), SpawnPoint(EnemyType.DREAD_BADGER, hr(12f, 53f)),
    SpawnPoint(EnemyType.HEDGE_KNIGHT, hr(31f, 66f)), SpawnPoint(EnemyType.OWL_MAGUS, hr(30f, 73f)),
    SpawnPoint(EnemyType.HEDGE_KNIGHT, hr(38f, 70f)), SpawnPoint(EnemyType.DREAD_BADGER, hr(43f, 74f)),
    SpawnPoint(EnemyType.OWL_MAGUS, hr(51f, 65f)),
    // ---- The four Wing Wardens, each holding its region's Lair Seal Key ----
    // (Session 13's Abbey Causeway spawns are appended after the Wardens, below.)
    SpawnPoint(EnemyType.THORNHIDE_WARDEN, wardenHollow),
    SpawnPoint(EnemyType.GRAVEKNELL_WARDEN, crypt(48f, 68f)),
    SpawnPoint(EnemyType.COGSWORTH_WARDEN, fnd(50.5f, 51f)),
    SpawnPoint(EnemyType.BRIARMAW_WARDEN, hr(48f, 70f)),

    // ==== Session 13: the Abbey Causeway (appended, so every older spawn keeps its index) ====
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
    // East bridge and the gatehouse yard, where Gatekeeper Vesper holds the postern
    SpawnPoint(EnemyType.FEN_LURKER, cw(42f, 19.5f)),
    SpawnPoint(EnemyType.RUIN_TUSKER, cw(49f, 14f)), SpawnPoint(EnemyType.RUIN_TUSKER, cw(49f, 26f)),
    SpawnPoint(EnemyType.GATEKEEPER_VESPER, vesperHome),
  )

  /**
   * Each wild zone's elite camp: three fixed creatures who stand together wherever the dressing puts
   * the camp, and who are always rolled as a Magic pack or a Named Rare's band. Appended after [spawns].
   */
  val eliteSlots: List<EliteSlot> = listOf(
    Zone.BRIAR_HOLLOW to listOf(EnemyType.BRIAR_BOAR, EnemyType.BRIAR_RAT, EnemyType.BRIAR_RAT),
    Zone.SUNKEN_CRYPTS to listOf(EnemyType.ABBEY_RAT_KNIGHT, EnemyType.CANDLE_WRAITH, EnemyType.ABBEY_RAT_KNIGHT),
    Zone.COPPERMILL_FOUNDRY to listOf(EnemyType.BRASS_AUTOMATON, EnemyType.CLOCKWORK_SAPPER, EnemyType.CLOCKWORK_SAPPER),
    Zone.KINGS_HIGHROAD to listOf(EnemyType.HEDGE_KNIGHT, EnemyType.OWL_MAGUS, EnemyType.HEDGE_KNIGHT),
  ).flatMap { (zone, types) -> types.mapIndexed { i, t -> EliteSlot(zone, t, ELITE_OFFSETS[i]) } }

  /** The obstacles that never move: the town, the thorn ring, pillars, furnaces, ruins, the map's edge and the woods in sight of town. */
  val fixedObstacles: List<Obstacle> = buildObstacles(Random(seed))

  // ---- The seeded layout (Session 27) and dressing (Session 4) ----
  /** The creature camps that may move: neighbours in [spawns] that share a zone, by spawn index. Named foes and bosses stay put. */
  private val camps: List<List<Int>> = buildList {
    val left = spawns.indices.filter { !spawns[it].type.isBoss && !spawns[it].type.alwaysNamed }.toMutableList()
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

  var dressing: ZoneDressing = generateDressing(layoutSeed)
    private set
  /** Fixed obstacles plus the dressing's clusters. */
  var obstacles: List<Obstacle> = fixedObstacles + layout.forest + dressing.obstacles
    private set
  /** Fixed NPCs plus the dressing's treasure chests and Combat Shrines (and any open Town Portals). */
  var npcs: List<Npc> = fixedNpcs + dressingNpcs(dressing)
    private set
  val breakables: List<Breakable> get() = dressing.breakables
  val slagPools: List<SlagPool> get() = dressing.slagPools
  /** Treasure chest positions (their NPCs' ids are their indices). */
  val chests: List<Vec2> get() = dressing.chests

  /** Re-rolls every wild zone's paths, woods, camps and dressing from [layoutSeed]. Landmarks and walls stay put. */
  fun redress(layoutSeed: Long) {
    layout = rollLayout(layoutSeed, null, null)
    dressing = generateDressing(layoutSeed)
    obstacles = fixedObstacles + layout.forest + dressing.obstacles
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
    val chestIds = mutableMapOf<Int, Int>()
    val chests = mutableListOf<Vec2>()
    old.chests.forEachIndexed { i, p -> if (kept(p)) { chestIds[i] = chests.size; chests += p } }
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
    obstacles = fixedObstacles + layout.forest + dressing.obstacles
    rebuildNpcs()
    return RedressResult(chestIds, shrineIds)
  }

  /** Old → new ids of the chests and shrines a [redressZone] kept. */
  class RedressResult(val chestIds: Map<Int, Int>, val shrineIds: Map<Int, Int>)

  /** Where an elite camp creature lives under the current dressing. */
  fun eliteHome(slot: EliteSlot): Vec2 = resolve(dressing.eliteSites.getValue(slot.zone) + slot.offset, slot.type.radius)

  private fun dressingNpcs(d: ZoneDressing): List<Npc> =
    d.chests.mapIndexed { i, p -> Npc(NpcKind.TREASURE_CHEST, p, i) } +
      d.shrines.mapIndexed { i, (kind, p) -> Npc(NpcKind.SHRINE, p, i, kind.ordinal) }

  fun zoneAt(p: Vec2): Zone = when {
    p.x >= RIFT_X -> Zone.SHATTERED_RIFT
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

  fun areaAt(p: Vec2): Area = when {
    p.x >= RIFT_X -> riftBox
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

  fun inHubInterior(p: Vec2) = p.x in hub.left..hub.right && p.y in hub.top..hub.bottom

  /** Inside the palisade, counting the gateways (the safe zone). */
  fun inHubYard(p: Vec2) = p.x in (hub.left - 0.8f)..(hub.right + 0.8f) && p.y in (hub.top - 0.8f)..(hub.bottom + 0.8f)

  /** Is tile-grid tile ([ix], [iy]) solid rock / hedge (or a sealed lair gate)? The overworld has no solid tiles. */
  fun isSolidTile(ix: Int, iy: Int): Boolean {
    if (iy < 0 || iy >= height.toInt() || ix < 0 || ix >= width.toInt()) return true
    if (ix < BRIAR_WIDTH.toInt()) return false
    if (sealed.isNotEmpty() && sealed.any { lair(it).isGateTile(ix, iy) }) return true
    return !dungeonFloor[ix - BRIAR_WIDTH.toInt()][iy]
  }

  fun isSolidAt(p: Vec2): Boolean = isSolidTile(floor(p.x).toInt(), floor(p.y).toInt())

  /** A tile-grid floor tile (crypt, Foundry, Highroad or lair), ignoring whether a gate is sealed on it. */
  fun isCryptFloor(ix: Int, iy: Int): Boolean =
    ix >= BRIAR_WIDTH.toInt() && ix < width.toInt() && iy in 0 until height.toInt() && dungeonFloor[ix - BRIAR_WIDTH.toInt()][iy]

  /** Do solid things (trunks, rocks, pillars, crypt walls) stop a projectile here? */
  fun blocksProjectile(p: Vec2): Boolean =
    isSolidAt(p) || obstacles.any { it.kind != ObstacleKind.BUSH && it.kind != ObstacleKind.LANTERN && it.kind != ObstacleKind.HEDGE && it.pos.dist(p) < it.radius }

  /** No wall between [a] and [b] (sampled every 0.25 tiles). Always true in the overworld. */
  fun lineOfSight(a: Vec2, b: Vec2): Boolean {
    if (a.x < BRIAR_WIDTH && b.x < BRIAR_WIDTH) return true
    val d = b - a
    val steps = (d.length / 0.25f).toInt().coerceAtLeast(1)
    for (i in 1 until steps) if (isSolidAt(a + d * (i.toFloat() / steps))) return false
    return true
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
    return resolve(p, radius)
  }

  /** Pushes a circle of [radius] at [p] out of every obstacle, crate, wall and tile wall, and inside the map. */
  fun resolve(p: Vec2, radius: Float): Vec2 {
    var x = p.x
    var y = p.y
    repeat(2) {
      for (o in obstacles) {
        val dx = x - o.pos.x
        val dy = y - o.pos.y
        val min = o.radius + radius
        if (dx > min || dx < -min || dy > min || dy < -min) continue
        val d2 = dx * dx + dy * dy
        if (d2 < min * min) {
          val d = sqrt(d2)
          if (d < 1e-4f) { x += min; continue }
          x = o.pos.x + dx / d * min
          y = o.pos.y + dy / d * min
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
      if (x + radius >= BRIAR_WIDTH - 1f) {
        val cx = floor(x).toInt()
        val cy = floor(y).toInt()
        for (ix in cx - 1..cx + 1) for (iy in cy - 1..cy + 1) {
          if (!isSolidTile(ix, iy)) continue
          val pushed = pushOutOfBox(x, y, radius, ix.toFloat(), iy.toFloat(), ix + 1f, iy + 1f)
          if (pushed != null) { x = pushed.x; y = pushed.y }
        }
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
    return when (minOf(dl, dr, dt, db)) {
      dr -> Vec2(r, p.y)
      dl -> Vec2(l, p.y)
      dt -> Vec2(p.x, t)
      else -> Vec2(p.x, b)
    }
  }

  private fun pushOutOfBox(x: Float, y: Float, radius: Float, left: Float, top: Float, right: Float, bottom: Float): Vec2? {
    if (!(x + radius > left && x - radius < right && y + radius > top && y - radius < bottom)) return null
    val pushL = (x + radius) - left
    val pushR = right - (x - radius)
    val pushT = (y + radius) - top
    val pushB = bottom - (y - radius)
    return when (minOf(pushL, pushR, pushT, pushB)) {
      pushL -> Vec2(x - pushL, y)
      pushR -> Vec2(x + pushR, y)
      pushT -> Vec2(x, y - pushT)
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
  )

  /** Rooms shrunk by a tile, as sampling areas. */
  private fun interiors(rooms: List<IntArray>, x: Float, pick: List<Int>): List<Area> =
    pick.map { rooms[it] }.map { Area(it[0] + x + 1f, it[1] + 1f, it[2] + x - 1f, it[3] - 1f) }

  private fun recipes(): List<Recipe> =
    listOf(
      Recipe(
        Zone.BRIAR_HOLLOW, listOf(Area(25f, 3f, BRIAR_WIDTH - 3f, height - 3f), Area(4f, 34f, 25f, height - 3f)),
        listOf(trail, northRoad, fenTrail, listOf(Vec2(22f, 20f), Vec2(26f, 20f))),
        listOf(ObstacleKind.ROCK, ObstacleKind.BUSH, ObstacleKind.TREE), clusters = 9, breakables = 11, chests = 3,
        entrance = Vec2(hub.right, 20f),
      ),
      Recipe(
        Zone.SUNKEN_CRYPTS, interiors(cryptRooms, CRYPT_X, listOf(0, 2, 4, 6, 8, 10, 11, 13, 14)),
        listOf(
          listOf(cryptArrival, crypt(16f, 20f), crypt(28f, 20f), crypt(37.5f, 20f), abbotHall),
          listOf(abbotHall, waystoneArrival(Waystone.SUNKEN_ABBEY)),
          listOf(crypt(28f, 20f), crypt(28.5f, 6f), crypt(28.5f, 3f)),
          listOf(crypt(28f, 20f), crypt(28.5f, 33f), crypt(28.5f, 36.5f), crypt(28.5f, 51f), crypt(28.5f, 68f), crypt(48f, 68f)),
          listOf(crypt(28.5f, 51f), crypt(5f, 51f)),
          listOf(abbotHall, foundryReturn),
        ),
        listOf(ObstacleKind.RUBBLE, ObstacleKind.GRAVESTONE), clusters = 7, breakables = 11, chests = 3, entrance = cryptArrival,
      ),
      Recipe(
        Zone.COPPERMILL_FOUNDRY, interiors(foundryRooms, FOUNDRY_X, listOf(0, 2, 4, 6, 8, 10, 11, 13, 14)),
        listOf(
          listOf(foundryArrival, fnd(14.5f, 20f), fnd(25f, 20f), fnd(35.5f, 20f), foundryPortal),
          listOf(foundryPortal, waystoneArrival(Waystone.COPPERMILL_FOUNDRY)),
          listOf(fnd(25f, 20f), fnd(25f, 6.5f), fnd(25f, 3f)),
          listOf(fnd(25f, 20f), fnd(25f, 33f), fnd(25f, 36.5f), fnd(25f, 51f), fnd(25f, 68f), fnd(44f, 70f)),
          listOf(fnd(25f, 51f), fnd(50.5f, 51f)),
          listOf(foundryPortal, highroadReturn),
        ),
        listOf(ObstacleKind.COG_HEAP, ObstacleKind.RUBBLE), clusters = 7, breakables = 11, chests = 3, slagPools = 10, entrance = foundryArrival,
      ),
      Recipe(
        Zone.KINGS_HIGHROAD, interiors(highroadRooms, HIGHROAD_X, listOf(0, 1, 2, 3, 4, 6, 7, 9)),
        listOf(
          listOf(highroadArrival, hr(22f, 20f), hr(37f, 20f), hr(48f, 20f), highroadPortal),
          listOf(hr(48f, 20f), waystoneArrival(Waystone.KINGS_HIGHROAD)),
          listOf(hr(37f, 20f), hr(37f, 8f)),
          listOf(hr(37f, 20f), hr(37f, 32f), hr(38f, 38f), hr(38f, 50f), hr(40f, 60f), hr(40f, 68f), hr(48f, 70f)),
          listOf(hr(38f, 50f), hr(10f, 50f)),
        ),
        listOf(ObstacleKind.HEDGE, ObstacleKind.BROKEN_COLUMN, ObstacleKind.RUBBLE), clusters = 8, breakables = 10, chests = 3,
        entrance = highroadArrival,
      ),
      // Session 27: last, so the older zones' streams are unchanged.
      Recipe(
        Zone.ABBEY_CAUSEWAY, interiors(causewayRooms, CAUSEWAY_X, listOf(0, 2, 3, 5, 7)),
        listOf(
          listOf(causewayExit, causewayArrival, cw(18f, 20f), cw(31f, 20f), cw(42f, 20f), postern),
          listOf(causewayArrival, waystoneArrival(Waystone.ABBEY_CAUSEWAY)),
          listOf(cw(31f, 5f), cw(31f, 20f), cw(31f, 35f), cw(31f, 44f)),
        ),
        listOf(ObstacleKind.RUBBLE, ObstacleKind.BUSH, ObstacleKind.GRAVESTONE), clusters = 6, breakables = 8, chests = 0,
        entrance = causewayArrival, lootSites = false,
      ),
    )

  /**
   * Session 27: rolls [only] (or every wild zone)'s layout from [layoutSeed], keeping the rest of [old]. The paths come
   * first, then the camps, then the woods, which keep clear of both.
   */
  private fun rollLayout(layoutSeed: Long, only: Zone?, old: WildLayout?): WildLayout {
    val rnd = Random(layoutSeed * 6007L + 4421L)
    val briar = only == null || only == Zone.BRIAR_HOLLOW || old == null
    val paths = if (briar) WildPaths.roll(rnd) else WildPaths(old!!.trail, old.fenTrail, old.northRoad, old.fenGap)
    val homes = (old?.homes ?: spawns.map { it.pos }).toMutableList()
    val settled = mutableListOf<Vec2>()
    for (camp in camps) {
      val zone = zoneAt(spawns[camp.first()].pos)
      if (only != null && zone != only) continue
      val spots = placeCamp(camp, zone, rnd, settled)
      camp.forEachIndexed { k, i -> homes[i] = spots[k] }
      settled += spots
    }
    val forest = if (briar) growForest(rnd, paths, homes) else old!!.forest
    return WildLayout(paths.trail, paths.fenTrail, paths.northRoad, paths.fenGap, forest, homes)
  }

  /** A new stand for a [camp], turned about its middle: up to 6 tiles off in the Hollow, anywhere in its own room elsewhere. */
  private fun placeCamp(camp: List<Int>, zone: Zone, rnd: Random, settled: List<Vec2>): List<Vec2> {
    val base = camp.map { spawns[it].pos }
    val mid = base.fold(Vec2.ZERO) { a, b -> a + b } * (1f / base.size)
    val room = if (zone == Zone.BRIAR_HOLLOW) null
      else dungeonRooms.firstOrNull { r -> base.all { it.x >= r[0] && it.x < r[2] && it.y >= r[1] && it.y < r[3] } } ?: return base
    val arrivals = fixedNpcs.map { it.pos } + Waystone.entries.map { waystoneArrival(it) } +
      listOf(cryptArrival, foundryArrival, highroadArrival, causewayArrival)
    // Never closer to a door, portal or arrival point than 8 tiles, or than it stood by hand.
    val distances = arrivals.map { a -> a to minOf(8f, base.minOf { it.dist(a) }) }
    fun fits(p: Vec2, rad: Float): Boolean {
      if (distances.any { (a, d) -> p.dist(a) < d }) return false
      if (fixedObstacles.any { it.pos.dist(p) < it.radius + rad + 0.3f }) return false
      if (settled.any { it.dist(p) < 4f }) return false
      if (room != null) return p.x - rad > room[0] + 0.5f && p.x + rad < room[2] - 0.5f && p.y - rad > room[1] + 0.5f && p.y + rad < room[3] - 0.5f
      return p.x > 29f && p.x < BRIAR_WIDTH - 4f && p.y > 4f && p.y < height - 4f && abs(p.y - fenHedgeY) > 2.2f &&
        (p.y < fenHedgeY) == (mid.y < fenHedgeY) && p.dist(bossArena) > bossArenaRadius + 2f && p.dist(wardenHollow) > 7.5f
    }
    repeat(80) {
      val c = if (room == null) mid + Vec2.fromAngle(rnd.nextFloat() * 6.2832f, 1.5f + rnd.nextFloat() * 4.5f)
        else Vec2(room[0] + rnd.nextFloat() * (room[2] - room[0]), room[1] + rnd.nextFloat() * (room[3] - room[1]))
      val turn = rnd.nextFloat() * 6.2832f
      val spots = base.map { b -> (b - mid).let { if (it.length < 0.01f) c else c + Vec2.fromAngle(it.angle + turn, it.length) } }
      if (spots.indices.all { fits(spots[it], spawns[camp[it]].type.radius) }) return spots
    }
    return base
  }

  /** The Hollow's woods beyond sight of town: dense groves, open glades, the fen hedge, all clear of paths, camps and landmarks. */
  private fun growForest(rnd: Random, paths: WildPaths, homes: List<Vec2>): List<Obstacle> {
    val out = mutableListOf<Obstacle>()
    // The Bogwater Fen's thorn hedge, open only where the fen trail crosses it.
    var hx = 1.5f
    while (hx < BRIAR_WIDTH - 1.5f) {
      if (hx !in paths.fenGap) out += Obstacle(Vec2(hx, fenHedgeY + (if ((hx * 3).toInt() % 2 == 0) 0.25f else -0.25f)), 0.72f, ObstacleKind.THORNS, (hx * 7).toInt() % 3)
      hx += 1.25f
    }
    fun spots(n: Int) = List(n) { Vec2(rnd.nextFloat() * BRIAR_WIDTH, rnd.nextFloat() * height) to 3.5f + rnd.nextFloat() * 3.5f }
    val groves = spots(11)
    val glades = spots(7)
    val near = fixedObstacles.filter { it.pos.x < BRIAR_WIDTH }
    val camped = homes.filter { it.x < BRIAR_WIDTH }
    repeat(1700) {
      val p = Vec2(2f + rnd.nextFloat() * (BRIAR_WIDTH - 4.5f), 3f + rnd.nextFloat() * (height - 6f))
      val odds = when {
        groves.any { it.first.dist(p) < it.second } -> 1f
        glades.any { it.first.dist(p) < it.second } -> 0.06f
        else -> 0.42f
      }
      val kept = rnd.nextFloat() < odds
      val r = 0.45f + rnd.nextFloat() * 0.35f
      val roll = rnd.nextInt(10)
      val variant = rnd.nextInt(3)
      if (!kept || (p.x < WildPaths.HOME_X && p.y < WildPaths.HOME_Y) || !openWoodland(p, paths)) return@repeat
      if (camped.any { it.dist(p) < 3.2f }) return@repeat
      // A hero's width between any two trunks, so no grove can wall anything in.
      if (near.any { it.pos.dist(p) < it.radius + r + 1f } || out.any { it.pos.dist(p) < it.radius + r + 1f }) return@repeat
      out += tree(p, r, roll, variant)
    }
    return out
  }

  /** May the forest grow at [p]: off the paths, the fen hedge, Thornhide's hollow, the thorn ring and every landmark? */
  private fun openWoodland(p: Vec2, paths: WildPaths): Boolean =
    p.dist(wardenHollow) >= 6.4f && abs(p.y - fenHedgeY) >= 1.6f && p.dist(bossArena) >= bossArenaRadius + 1.6f && p.dist(cryptDoor) >= 4.5f &&
      fixedNpcs.none { it.pos.dist(p) < 2.6f } &&
      distToPath(p, paths.trail) >= 2.6f && distToPath(p, paths.northRoad) >= 2.2f && distToPath(p, paths.fenTrail) >= 2.4f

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
    val arrivals = Waystone.entries.map { waystoneArrival(it) } + Lair.entries.map { lairPortal(it) }
    val obstacles = mutableListOf<Obstacle>()
    val breakables = mutableListOf<Breakable>()
    val chests = mutableListOf<Vec2>()
    val shrines = mutableListOf<Pair<ShrineKind, Vec2>>()
    val slag = mutableListOf<SlagPool>()
    val elites = mutableMapOf<Zone, Vec2>()
    /** Everything placed so far (centre, radius), to keep things apart. */
    val placed = mutableListOf<Pair<Vec2, Float>>()
    val landmarks = fixedNpcs.map { it.pos } + Waystone.entries.map { waystoneArrival(it) }

    for (r in recipes()) {
      if (only != null && r.zone != only) continue
      fun sample(): Vec2 {
        val a = r.areas[rnd.nextInt(r.areas.size)]
        return Vec2(a.left + rnd.nextFloat() * (a.right - a.left), a.top + rnd.nextFloat() * (a.bottom - a.top))
      }

      /** Is a circle of [rad] at [p] free: on floor, off every route, clear of landmarks, camps and other things? */
      fun free(p: Vec2, rad: Float, routeGap: Float = 1.3f, spawnGap: Float = 2.2f): Boolean {
        if (zoneAt(p) != r.zone) return false
        val probe = rad + 0.55f
        for (dx in listOf(-probe, 0f, probe)) for (dy in listOf(-probe, 0f, probe)) if (isSolidAt(p + Vec2(dx, dy))) return false
        if (p.x < BRIAR_WIDTH) {
          if (p.y < 3f || p.y > height - 3f || p.x > BRIAR_WIDTH - 3f) return false
          if (p.x in (hub.left - 2f)..(hub.right + 3f) && p.y in (hub.top - 2f)..(hub.bottom + 2f)) return false
          if (p.dist(bossArena) < bossArenaRadius + 2f + rad || p.dist(cryptDoor) < 5f) return false
        }
        if (r.keepClear.any { distToPath(p, it) < rad + routeGap }) return false
        if (landmarks.any { it.dist(p) < 3.6f + rad }) return false
        if (layout.homes.any { it.dist(p) < spawnGap + rad }) return false
        if (layout.forest.any { it.pos.dist(p) < it.radius + rad + 0.5f }) return false
        if (fixedObstacles.any { it.pos.dist(p) < it.radius + rad + 0.5f }) return false
        if (placed.any { it.first.dist(p) < it.second + rad + 0.6f }) return false
        return true
      }

      fun place(rad: Float, tries: Int = 300, check: (Vec2) -> Boolean = { free(it, rad) }): Vec2? {
        repeat(tries) {
          val p = sample()
          if (check(p)) { placed += p to rad; return p }
        }
        return null
      }

      // The elite camp first: it needs the most room, away from the entrance and the fixed camps. Each
      // zone always gets one: the constraints relax step by step, down to "anywhere on the zone's floor".
      // Kept out of aggro range of every arrival point (entrance, waystone, lair portal), so a warp
      // never drops the hero into a champion pack.
      fun clearOfArrivals(p: Vec2, d: Float) = p.dist(r.entrance) > d && arrivals.all { it.dist(p) > d }
      val site = if (!r.lootSites) null else place(1.6f, 500) { free(it, 1.6f, routeGap = 0.6f, spawnGap = 4.0f) && clearOfArrivals(it, 12f) }
        ?: place(1.2f, 500) { free(it, 1.2f, routeGap = 0.3f, spawnGap = 3.0f) && clearOfArrivals(it, 9f) }
        ?: place(0.8f, 1500) { free(it, 0.8f, routeGap = 0f, spawnGap = 2.0f) && clearOfArrivals(it, 9f) }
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
        repeat(rnd.nextInt(3)) {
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
      if (r.lootSites) place(0.6f)?.let { shrines += ShrineKind.entries[rnd.nextInt(ShrineKind.entries.size)] to it }
      repeat(r.slagPools) {
        val rad = 0.7f + rnd.nextFloat() * 0.5f
        place(rad) { free(it, rad, routeGap = 0.9f, spawnGap = 1.2f) }?.let { slag += SlagPool(it, rad) }
      }
    }
    return ZoneDressing(layoutSeed, obstacles, breakables, chests, shrines, slag, elites)
  }

  private fun buildObstacles(rnd: Random): List<Obstacle> {
    val out = mutableListOf<Obstacle>()
    // ---- Oakhaven Watch: thatched cottages, market stall, smithy, well, lanterns ----
    // Session 18: pulled in around the compact plaza (Session 19: eased out with the roomier palisade).
    out += Obstacle(Vec2(6.8f, 15.6f), 1.25f, ObstacleKind.COTTAGE, 0)  // the Elder's cottage
    out += Obstacle(Vec2(5.0f, 20.2f), 1.25f, ObstacleKind.COTTAGE, 1)
    out += Obstacle(Vec2(18.6f, 15.4f), 1.25f, ObstacleKind.COTTAGE, 2)
    out += Obstacle(Vec2(6.2f, 24.4f), 1.25f, ObstacleKind.COTTAGE, 3)
    out += Obstacle(stall, 0.95f, ObstacleKind.STALL)
    out += Obstacle(smithy, 1.0f, ObstacleKind.SMITHY)
    out += Obstacle(forge, 0.6f, ObstacleKind.FORGE)
    out += Obstacle(anvil, 0.32f, ObstacleKind.ANVIL)
    out += Obstacle(well, 0.6f, ObstacleKind.WELL)
    lanterns.forEachIndexed { i, p -> out += Obstacle(p, 0.15f, ObstacleKind.LANTERN, i) }
    // ---- Grimfang's thorn ring, open to the west ----
    val ringCount = 26
    for (i in 0 until ringCount) {
      val a = (i.toFloat() / ringCount) * 2f * PI.toFloat()
      if (abs(a - PI.toFloat()) < 0.42f) continue
      out += Obstacle(bossArena + Vec2.fromAngle(a, bossArenaRadius), 0.75f, ObstacleKind.THORNS, i % 3)
    }
    // ---- The crypt door's graveyard ----
    out += Obstacle(Vec2(62.2f, 5.4f), 0.55f, ObstacleKind.ROCK, 1)
    out += Obstacle(Vec2(65.8f, 5.4f), 0.55f, ObstacleKind.ROCK, 2)
    for ((i, g) in listOf(Vec2(60.2f, 8.6f), Vec2(61.4f, 10.2f), Vec2(67.4f, 8.8f), Vec2(68.4f, 10.4f), Vec2(66.4f, 11.2f)).withIndex()) {
      out += Obstacle(g, 0.3f, ObstacleKind.GRAVESTONE, i)
    }
    // ---- Crypt pillars ----
    for (y in listOf(11f, 16f, 24f, 29f)) for (x in listOf(23.5f, 32.5f)) out += Obstacle(crypt(x, y), 0.55f, ObstacleKind.PILLAR, (x + y).toInt())
    for (p in listOf(crypt(42.5f, 12.5f), crypt(48.5f, 12.5f), crypt(42.5f, 27.5f), crypt(48.5f, 27.5f))) {
      out += Obstacle(p, 0.6f, ObstacleKind.PILLAR, 7)
    }
    // ---- The Coppermill Foundry: four furnaces in the casting hall, brass pillars in the gallery ----
    for (p in listOf(fnd(19.6f, 10.6f), fnd(30.4f, 10.6f), fnd(19.6f, 29.4f), fnd(30.4f, 29.4f))) out += Obstacle(p, 0.9f, ObstacleKind.FURNACE)
    for (p in listOf(fnd(41.5f, 12.5f), fnd(41.5f, 27.5f), fnd(50.5f, 27.5f), fnd(50.5f, 15.5f))) out += Obstacle(p, 0.55f, ObstacleKind.BRASS_PILLAR)
    // ---- King's Highroad: broken columns along the causeway, ruins in the village ----
    for (x in listOf(17f, 22f, 27f)) {
      out += Obstacle(hr(x, 16.9f), 0.42f, ObstacleKind.BROKEN_COLUMN, x.toInt() % 3)
      out += Obstacle(hr(x + 2.5f, 23.1f), 0.42f, ObstacleKind.BROKEN_COLUMN, (x.toInt() + 1) % 3)
    }
    for ((i, p) in listOf(hr(32.5f, 7f), hr(43f, 7f), hr(32.5f, 33f), hr(43f, 33f), hr(54f, 11f), hr(54f, 29f)).withIndex()) {
      out += Obstacle(p, 0.5f, ObstacleKind.BROKEN_COLUMN, i % 3)
    }
    for (p in listOf(hr(35f, 14f), hr(40f, 26.5f), hr(44f, 14.5f))) out += Obstacle(p, 0.6f, ObstacleKind.HEDGE, 1)
    // ---- Session 8 wings ----
    // Thornhide's hollow (the fen hedge grows with the layout).
    for (i in 0 until 14) {
      val a = i / 14f * 2f * PI.toFloat()
      if (abs(a - 3.75f) < 0.55f) continue // open to the north-west, where the fen trail arrives
      out += Obstacle(wardenHollow + Vec2.fromAngle(a, 5.2f), 0.6f, ObstacleKind.THORNS, i % 3)
    }
    for (p in listOf(crypt(16f, 47.5f), crypt(16f, 54.5f), crypt(40.5f, 47.5f), crypt(40.5f, 54.5f), crypt(20f, 65f), crypt(38f, 65f), crypt(20f, 73f), crypt(38f, 73f))) {
      out += Obstacle(p, 0.55f, ObstacleKind.PILLAR, (p.x + p.y).toInt())
    }
    for (p in listOf(fnd(11.5f, 46.8f), fnd(40.5f, 46.8f), fnd(11.5f, 55.2f))) out += Obstacle(p, 0.9f, ObstacleKind.FURNACE)
    for (p in listOf(fnd(18f, 64.5f), fnd(34f, 64.5f), fnd(18f, 73.5f), fnd(34f, 73.5f))) out += Obstacle(p, 0.55f, ObstacleKind.BRASS_PILLAR)
    for ((i, p) in listOf(hr(22f, 44.5f), hr(52f, 44.5f), hr(22f, 55.5f), hr(52f, 55.5f), hr(29f, 64.5f), hr(51f, 75f)).withIndex()) {
      out += Obstacle(p, 0.5f, ObstacleKind.BROKEN_COLUMN, i % 3)
    }
    for (p in listOf(hr(7f, 46.5f), hr(15f, 46.5f), hr(7f, 54.5f), hr(15f, 54.5f), hr(34f, 63.5f), hr(45f, 63.5f))) out += Obstacle(p, 0.6f, ObstacleKind.HEDGE, 1)
    // ---- Session 13: the Abbey Causeway's broken chapel columns, fen reeds and gatehouse pillars ----
    for ((i, p) in listOf(cw(25.8f, 9.8f), cw(36.2f, 9.8f), cw(25.8f, 30.2f), cw(36.2f, 30.2f)).withIndex()) {
      out += Obstacle(p, 0.5f, ObstacleKind.BROKEN_COLUMN, i % 3)
    }
    for (p in listOf(cw(22f, 40f), cw(40f, 48.2f), cw(31f, 48.4f), cw(21.6f, 48f))) out += Obstacle(p, 0.55f, ObstacleKind.BUSH, 2)
    for (p in listOf(cw(47.6f, 12.6f), cw(47.6f, 27.4f))) out += Obstacle(p, 0.55f, ObstacleKind.PILLAR, 3)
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
    val paths = WildPaths.roll(Random(0))
    var tries = 0
    while (tries++ < 5200) {
      val p = Vec2(rnd.nextFloat() * BRIAR_WIDTH, rnd.nextFloat() * height)
      val edge = p.x < 1.5f || p.y < 2.5f || p.y > height - 2.5f || p.x > BRIAR_WIDTH - 2.5f
      val inHubYard = p.x in (hub.left - 1.5f)..(hub.right + 2.5f) && p.y in (hub.top - 1.5f)..(hub.bottom + 1.5f)
      if (inHubYard) continue
      if (!edge) {
        if (p.x >= WildPaths.HOME_X || p.y >= WildPaths.HOME_Y) continue
        if (rnd.nextFloat() > 0.16f || !openWoodland(p, paths)) continue
        if (spawns.any { it.pos.dist(p) < 3.2f }) continue
      } else if (p.y < 2.5f && p.x in (cryptDoor.x - 3f)..(cryptDoor.x + 3f)) {
        continue // keep the crypt door's backdrop clear
      }
      val r = if (edge) 0.9f else 0.45f + rnd.nextFloat() * 0.35f
      if (out.any { it.pos.dist(p) < it.radius + r + 0.5f }) continue
      out += tree(p, r, rnd.nextInt(10), rnd.nextInt(3))
    }
    return out
  }

  companion object {
    /** The overworld's width; everything east of it is tile-grid rock. */
    const val BRIAR_WIDTH = 76f
    /** Where the crypt region begins, and its width (crypt-local x runs 0 until CRYPT_W). */
    const val CRYPT_X = 80f
    const val CRYPT_W = 52f
    /** Where Grimfang's Root-Den and the Ossuary Sanctum begin (each [LairLayout.LAIR_W] wide). */
    const val DEN_X = 136f
    const val SANCTUM_X = 166f
    /** Session 4: the Coppermill Foundry, King's Blighted Highroad, and their two Boss Lairs. */
    const val FOUNDRY_X = 196f
    const val FOUNDRY_W = 56f
    const val HIGHROAD_X = 256f
    const val HIGHROAD_W = 64f
    const val WORKS_X = 324f
    const val COURT_X = 354f
    /** Session 13: the Abbey Causeway, and the Shattered Crown Rift box east of it (Session 15: 72 × 80 tiles, was 64). */
    const val CAUSEWAY_X = 386f
    const val CAUSEWAY_W = 56f
    const val RIFT_X = 446f
    const val RIFT_W = 72f
    /** Session 8: world height, doubled from 40 for the southern wings. */
    const val WORLD_H = 80f

    /** Session 27: spawns this close together (tiles) are one camp and move together. */
    private const val CAMP_REACH = 4.5f
    private val ELITE_OFFSETS = listOf(Vec2(0f, 0f), Vec2(1.3f, 0.9f), Vec2(-1.3f, 0.9f))
  }
}
