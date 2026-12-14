package com.example.froddom.engine

import com.example.froddom.domain.Waystone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sqrt
import kotlin.random.Random

enum class Zone(val displayName: String, val safe: Boolean, val underground: Boolean = false) {
  OAKHAVEN_WATCH("Oakhaven Watch", true),
  BRIAR_HOLLOW("Briar Hollow", false),
  SUNKEN_CRYPTS("Sunken Abbey Crypts", false, underground = true),
  ROOT_DEN("Grimfang's Root-Den", false, underground = true),
  OSSUARY_SANCTUM("The Ossuary Sanctum", false, underground = true),
}

/**
 * The two Boss Lairs: sealed arenas each holding one boss, reached through a portal at the end of
 * their region. [bossType] lives there and nowhere else.
 */
enum class Lair(val zone: Zone, val bossType: EnemyType, val portalName: String) {
  ROOT_DEN(Zone.ROOT_DEN, EnemyType.GRIMFANG, "Grimfang's Root-Den"),
  OSSUARY_SANCTUM(Zone.OSSUARY_SANCTUM, EnemyType.ABBOT_HOLLOWBONE, "The Ossuary Sanctum"),
}

/**
 * A lair's geometry (tile-local x from [originX]): an antechamber with the exit portal, a short
 * corridor whose gate tiles seal during the fight, and the boss arena east of it.
 */
class LairLayout(val lair: Lair, val originX: Float, val returnPoint: Vec2) {
  val arrival = Vec2(originX + 4.5f, 20f)
  val exit = Vec2(originX + 2f, 20f)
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

enum class ObstacleKind { TREE, PINE, ROCK, BUSH, TENT, STALL, THORNS, COTTAGE, LANTERN, FORGE, PILLAR, GRAVESTONE, WELL }

/** A round blocker (tree trunk, rock, cottage...). */
data class Obstacle(val pos: Vec2, val radius: Float, val kind: ObstacleKind, val variant: Int = 0)

/** An axis-aligned blocker: the Oakhaven palisade. */
data class Wall(val left: Float, val top: Float, val right: Float, val bottom: Float)

/** A walkable region the camera stays inside (the overworld, or the crypts). */
data class Area(val left: Float, val top: Float, val right: Float, val bottom: Float)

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
  LAIR_EXIT("Lair Exit Stone", "Leave", 0.55f),
}

/** An interactive thing in the world. [id] tells apart several of a kind (waystone / lair ordinal, chest index). */
data class Npc(val kind: NpcKind, val pos: Vec2, val id: Int = 0) {
  val waystone: Waystone? get() = if (kind == NpcKind.WAYSTONE) Waystone.entries[id] else null
  val lair: Lair? get() = if (kind == NpcKind.LAIR_PORTAL || kind == NpcKind.LAIR_EXIT) Lair.entries[id] else null
}

data class SpawnPoint(val type: EnemyType, val pos: Vec2)

/**
 * The world. The overworld (x < [BRIAR_WIDTH]) holds the walled Oakhaven Watch town on the west,
 * whose east gate opens onto the Briar Hollow and whose north gate opens onto the Watch road to the
 * Sunken Abbey's crypt door. The crypts are a separate tile-grid region east of it (x ≥ [CRYPT_X]),
 * reached only through that door. Layout is fixed; tree scatter is seeded so it is the same every run.
 */
class World(seed: Int = 7) {
  val width = SANCTUM_X + LairLayout.LAIR_W + 2f
  val height = 40f

  // ---- Oakhaven Watch ----
  val hub = Wall(2f, 10f, 22f, 30f)
  val gateTop = 17.2f
  val gateBottom = 22.8f
  val northGateLeft = 10.6f
  val northGateRight = 13.4f
  val campfire = Vec2(13f, 20f)
  val heroSpawn = Vec2(15.5f, 20.5f)
  val forge = Vec2(19.7f, 26.4f)

  // ---- Briar Hollow ----
  val bossArena = Vec2(67f, 20f)
  val bossArenaRadius = 7.5f
  val cryptDoor = Vec2(64f, 6.2f)
  /** Where you stand after climbing out of the crypts. */
  val cryptReturn = Vec2(64f, 7.9f)

  // ---- Sunken Abbey Crypts (crypt-local tile coordinates are offset by CRYPT_X) ----
  val cryptArrival = Vec2(CRYPT_X + 4.5f, 20f)
  val cryptStairs = Vec2(CRYPT_X + 2.0f, 20f)
  val abbotHall = Vec2(CRYPT_X + 45.5f, 20f)

  val overworld = Area(0f, 0f, BRIAR_WIDTH, height)
  val crypts = Area(CRYPT_X, 0f, CRYPT_X + CRYPT_W, height)
  val den = Area(DEN_X, 0f, DEN_X + LairLayout.LAIR_W, height)
  val sanctum = Area(SANCTUM_X, 0f, SANCTUM_X + LairLayout.LAIR_W, height)

  // ---- Boss Lairs ----
  private val lairLayouts = mapOf(
    Lair.ROOT_DEN to LairLayout(Lair.ROOT_DEN, DEN_X, Vec2(bossArena.x - 2.6f, bossArena.y)),
    Lair.OSSUARY_SANCTUM to LairLayout(Lair.OSSUARY_SANCTUM, SANCTUM_X, Vec2(abbotHall.x - 2.6f, abbotHall.y)),
  )
  fun lair(l: Lair): LairLayout = lairLayouts.getValue(l)
  fun lairAt(p: Vec2): Lair? = Lair.entries.firstOrNull { it.zone == zoneAt(p) }

  private val sealed = mutableSetOf<Lair>()
  fun isSealed(l: Lair) = l in sealed
  /** Closes (or opens) a lair's gate. The engine seals it while the boss fight is on. */
  fun setSealed(l: Lair, on: Boolean) { if (on) sealed += l else sealed -= l }
  /** The lair whose gate covers tile ([ix], [iy]), if any. */
  fun gateAt(ix: Int, iy: Int): Lair? = Lair.entries.firstOrNull { lair(it).isGateTile(ix, iy) }

  // ---- Ancient Waystones & treasure chests ----
  private val waystonePositions = mapOf(
    Waystone.OAKHAVEN to Vec2(19.0f, 16.6f),
    Waystone.BRIAR_HOLLOW to Vec2(52f, 17.5f),
    Waystone.SUNKEN_ABBEY to Vec2(CRYPT_X + 7.5f, 16.5f),
  )
  fun waystonePos(w: Waystone): Vec2 = waystonePositions.getValue(w)
  /** Where a warp to [w] sets the hero down: just south of the stone, within reach of it. */
  fun waystoneArrival(w: Waystone): Vec2 = waystonePos(w) + Vec2(0f, 1.6f)

  val chests: List<Vec2> = listOf(
    Vec2(44f, 8.2f), Vec2(61f, 32f), // Briar Hollow
    Vec2(CRYPT_X + 32.6f, 2.2f), Vec2(CRYPT_X + 23.9f, 37.8f), // chapel and ossuary
  )

  val npcs = listOf(
    Npc(NpcKind.ELDER, Vec2(8.5f, 14.5f)),
    Npc(NpcKind.QUARTERMASTER, Vec2(8.5f, 25.3f)),
    Npc(NpcKind.CAMPFIRE, campfire),
    Npc(NpcKind.STASH, Vec2(16.4f, 15.0f)),
    Npc(NpcKind.BLACKSMITH, Vec2(17.3f, 25.2f)),
    Npc(NpcKind.CRYPT_ENTRANCE, cryptDoor),
    Npc(NpcKind.CRYPT_EXIT, cryptStairs),
  ) + Waystone.entries.map { Npc(NpcKind.WAYSTONE, waystonePos(it), it.ordinal) } +
    chests.mapIndexed { i, p -> Npc(NpcKind.TREASURE_CHEST, p, i) } +
    listOf(Npc(NpcKind.LAIR_PORTAL, bossArena, Lair.ROOT_DEN.ordinal), Npc(NpcKind.LAIR_PORTAL, abbotHall, Lair.OSSUARY_SANCTUM.ordinal)) +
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

  /** The dirt trail through the Hollow, for rendering and for keeping trees off it. */
  val trail: List<Vec2> = listOf(
    Vec2(14f, 20f), Vec2(22f, 20f), Vec2(29f, 20.5f), Vec2(36f, 17f), Vec2(43f, 20f),
    Vec2(50f, 23f), Vec2(56f, 20f), Vec2(61f, 20f), Vec2(67f, 20f),
  )

  /** The old Watch road from the North Gate to the crypt door. */
  val northRoad: List<Vec2> = listOf(
    Vec2(12f, 10f), Vec2(12f, 6.5f), Vec2(19f, 4.8f), Vec2(29f, 5.6f), Vec2(39f, 4.6f),
    Vec2(49f, 5.4f), Vec2(57f, 6.6f), Vec2(64f, 7.4f),
  )

  /** Cobblestone streets inside the town walls (polylines). */
  val hubPaths: List<List<Vec2>> = listOf(
    listOf(Vec2(22f, 20f), Vec2(13f, 20f), Vec2(12f, 18f), Vec2(12f, 10f)),
    listOf(Vec2(13f, 20f), Vec2(10f, 17f), Vec2(8.5f, 15.6f)),
    listOf(Vec2(13f, 20f), Vec2(11.5f, 23.5f), Vec2(8.5f, 24.2f)),
    listOf(Vec2(14f, 20.5f), Vec2(16.5f, 23.8f), Vec2(17.3f, 24.3f)),
    listOf(Vec2(13.5f, 19.5f), Vec2(16.4f, 16.0f)),
  )

  val lanterns: List<Vec2> = listOf(
    Vec2(15.3f, 18.5f), Vec2(15.3f, 21.9f), Vec2(19.8f, 18.5f), Vec2(19.8f, 21.9f), Vec2(10.6f, 11.4f),
    Vec2(13.4f, 11.4f), Vec2(10.4f, 21.5f), Vec2(6.8f, 17.4f), Vec2(11.2f, 26.6f),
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
  )

  /** Every underground room (crypt + lairs) in absolute tile coordinates. */
  private val dungeonRooms: List<IntArray> =
    cryptRooms.map { intArrayOf(it[0] + CRYPT_X.toInt(), it[1], it[2] + CRYPT_X.toInt(), it[3]) } +
      lairLayouts.values.flatMap { l -> l.rooms.map { intArrayOf(it[0] + l.originX.toInt(), it[1], it[2] + l.originX.toInt(), it[3]) } }

  /** Walkable underground tiles, indexed from x = [BRIAR_WIDTH]. */
  private val dungeonFloor: Array<BooleanArray> = Array((width - BRIAR_WIDTH).toInt()) { lx ->
    val x = lx + BRIAR_WIDTH.toInt()
    BooleanArray(height.toInt()) { y -> dungeonRooms.any { r -> x >= r[0] && x < r[2] && y >= r[1] && y < r[3] } }
  }

  /** Wall-mounted torches: underground wall tiles that face a floor tile to their south, spaced out. */
  val torches: List<Vec2> = buildList {
    for (lx in dungeonFloor.indices) for (ly in 0 until height.toInt() - 1) {
      if (!dungeonFloor[lx][ly] && dungeonFloor[lx][ly + 1] && (lx + ly) % 4 == 0) add(Vec2(BRIAR_WIDTH + lx + 0.5f, ly + 0.75f))
    }
  }

  private fun crypt(x: Float, y: Float) = Vec2(CRYPT_X + x, y)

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
    SpawnPoint(EnemyType.ABBEY_RAT_KNIGHT, crypt(44f, 14f)), SpawnPoint(EnemyType.ABBEY_RAT_KNIGHT, crypt(47f, 26f)),
    // Abbot Hollowbone, in the Ossuary Sanctum
    SpawnPoint(EnemyType.ABBOT_HOLLOWBONE, lair(Lair.OSSUARY_SANCTUM).bossHome),
  )

  val obstacles: List<Obstacle> = buildObstacles(Random(seed))

  fun zoneAt(p: Vec2): Zone = when {
    p.x >= SANCTUM_X -> Zone.OSSUARY_SANCTUM
    p.x >= DEN_X -> Zone.ROOT_DEN
    p.x >= BRIAR_WIDTH -> Zone.SUNKEN_CRYPTS
    inHubYard(p) -> Zone.OAKHAVEN_WATCH
    else -> Zone.BRIAR_HOLLOW
  }

  fun areaAt(p: Vec2): Area = when {
    p.x >= SANCTUM_X -> sanctum
    p.x >= DEN_X -> den
    p.x >= BRIAR_WIDTH -> crypts
    else -> overworld
  }

  fun inHubInterior(p: Vec2) = p.x in hub.left..hub.right && p.y in hub.top..hub.bottom

  /** Inside the palisade, counting the gateways (the safe zone). */
  fun inHubYard(p: Vec2) = p.x in (hub.left - 0.8f)..(hub.right + 0.8f) && p.y in (hub.top - 0.8f)..(hub.bottom + 0.8f)

  /** Is underground tile ([ix], [iy]) solid rock (or a sealed lair gate)? The overworld has no solid tiles. */
  fun isSolidTile(ix: Int, iy: Int): Boolean {
    if (iy < 0 || iy >= height.toInt() || ix < 0 || ix >= width.toInt()) return true
    if (ix < BRIAR_WIDTH.toInt()) return false
    if (sealed.isNotEmpty() && sealed.any { lair(it).isGateTile(ix, iy) }) return true
    return !dungeonFloor[ix - BRIAR_WIDTH.toInt()][iy]
  }

  fun isSolidAt(p: Vec2): Boolean = isSolidTile(floor(p.x).toInt(), floor(p.y).toInt())

  /** An underground floor tile (crypt or lair), ignoring whether a gate is sealed on it. */
  fun isCryptFloor(ix: Int, iy: Int): Boolean =
    ix >= BRIAR_WIDTH.toInt() && ix < width.toInt() && iy in 0 until height.toInt() && dungeonFloor[ix - BRIAR_WIDTH.toInt()][iy]

  /** Do solid things (trunks, rocks, pillars, crypt walls) stop a projectile here? */
  fun blocksProjectile(p: Vec2): Boolean =
    isSolidAt(p) || obstacles.any { it.kind != ObstacleKind.BUSH && it.kind != ObstacleKind.LANTERN && it.pos.dist(p) < it.radius }

  /** No crypt wall between [a] and [b] (sampled every 0.25 tiles). Always true in the overworld. */
  fun lineOfSight(a: Vec2, b: Vec2): Boolean {
    if (a.x < BRIAR_WIDTH && b.x < BRIAR_WIDTH) return true
    val d = b - a
    val steps = (d.length / 0.25f).toInt().coerceAtLeast(1)
    for (i in 1 until steps) if (isSolidAt(a + d * (i.toFloat() / steps))) return false
    return true
  }

  /** Moves from [from] along [dir] up to [dist], stopping short of the first crypt wall (for blinks and leaps). */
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

  /** Pushes a circle of [radius] at [p] out of every obstacle, wall and crypt wall, and inside the map. */
  fun resolve(p: Vec2, radius: Float): Vec2 {
    var x = p.x
    var y = p.y
    repeat(2) {
      for (o in obstacles) {
        val dx = x - o.pos.x
        val dy = y - o.pos.y
        val min = o.radius + radius
        val d2 = dx * dx + dy * dy
        if (d2 < min * min) {
          val d = sqrt(d2)
          if (d < 1e-4f) { x += min; continue }
          x = o.pos.x + dx / d * min
          y = o.pos.y + dy / d * min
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

  private fun buildObstacles(rnd: Random): List<Obstacle> {
    val out = mutableListOf<Obstacle>()
    // ---- Oakhaven Watch: timber-and-slate cottages, market stall, forge, well, lanterns ----
    out += Obstacle(Vec2(5.0f, 12.8f), 1.25f, ObstacleKind.COTTAGE, 0)  // the Elder's cottage
    out += Obstacle(Vec2(4.6f, 19.6f), 1.25f, ObstacleKind.COTTAGE, 1)
    out += Obstacle(Vec2(19.4f, 12.6f), 1.25f, ObstacleKind.COTTAGE, 2)
    out += Obstacle(Vec2(4.8f, 27.0f), 1.25f, ObstacleKind.COTTAGE, 3)
    out += Obstacle(Vec2(8.5f, 27.3f), 0.95f, ObstacleKind.STALL)
    out += Obstacle(forge, 0.85f, ObstacleKind.FORGE)
    out += Obstacle(Vec2(15.6f, 27.6f), 0.45f, ObstacleKind.WELL)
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
    // ---- Lairs: twisted roots in the Den, bone pillars in the Sanctum (arena centres kept clear) ----
    val denX = lair(Lair.ROOT_DEN).originX
    for ((i, p) in listOf(Vec2(14.5f, 13.5f), Vec2(25f, 13.5f), Vec2(14.5f, 26.5f), Vec2(25f, 26.5f), Vec2(2.5f, 16.5f), Vec2(7.5f, 23.5f)).withIndex()) {
      out += Obstacle(Vec2(denX + p.x, p.y), 0.6f, ObstacleKind.THORNS, i % 3)
    }
    val sanX = lair(Lair.OSSUARY_SANCTUM).originX
    for (p in listOf(Vec2(15f, 14f), Vec2(24f, 14f), Vec2(15f, 26f), Vec2(24f, 26f))) {
      out += Obstacle(Vec2(sanX + p.x, p.y), 0.6f, ObstacleKind.PILLAR, 9)
    }
    // ---- Forest scatter (overworld only) ----
    var tries = 0
    while (tries++ < 2600) {
      val p = Vec2(rnd.nextFloat() * BRIAR_WIDTH, rnd.nextFloat() * height)
      val edge = p.x < 1.5f || p.y < 2.5f || p.y > height - 2.5f || p.x > BRIAR_WIDTH - 2.5f
      val inHubYard = p.x in (hub.left - 1.5f)..(hub.right + 2.5f) && p.y in (hub.top - 1.5f)..(hub.bottom + 1.5f)
      if (inHubYard) continue
      if (!edge) {
        if (distToPath(p, trail) < 2.6f || distToPath(p, northRoad) < 2.2f) continue
        if (p.dist(bossArena) < bossArenaRadius + 1.6f) continue
        if (p.dist(cryptDoor) < 4.5f) continue
        if (spawns.any { it.pos.dist(p) < 3.2f }) continue
        if (npcs.any { it.pos.dist(p) < 2.6f }) continue
        if (rnd.nextFloat() > 0.16f) continue
      } else if (p.y < 2.5f && p.x in (cryptDoor.x - 3f)..(cryptDoor.x + 3f)) {
        continue // keep the crypt door's backdrop clear
      }
      val r = if (edge) 0.9f else 0.45f + rnd.nextFloat() * 0.35f
      if (out.any { it.pos.dist(p) < it.radius + r + 0.5f }) continue
      val kind = when (rnd.nextInt(10)) {
        in 0..4 -> ObstacleKind.TREE
        in 5..7 -> ObstacleKind.PINE
        8 -> ObstacleKind.ROCK
        else -> ObstacleKind.BUSH
      }
      out += Obstacle(p, if (kind == ObstacleKind.BUSH) r * 0.8f else r, kind, rnd.nextInt(3))
    }
    return out
  }

  companion object {
    /** The overworld's width; everything east of it is crypt rock. */
    const val BRIAR_WIDTH = 76f
    /** Where the crypt region begins, and its width (crypt-local x runs 0 until CRYPT_W). */
    const val CRYPT_X = 80f
    const val CRYPT_W = 52f
    /** Where Grimfang's Root-Den and the Ossuary Sanctum begin (each [LairLayout.LAIR_W] wide). */
    const val DEN_X = 136f
    const val SANCTUM_X = 166f
  }
}
