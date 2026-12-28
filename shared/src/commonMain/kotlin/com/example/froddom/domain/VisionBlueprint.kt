package com.example.froddom.domain

import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.ObstacleKind
import com.example.froddom.engine.ScatterKind
import com.example.froddom.engine.ShrineKind
import com.example.froddom.engine.VisionCast
import kotlin.math.floor

/** What a blueprint's pack may be: rolled like any other pack, or always of one rank. */
enum class PackRank { ANY, NORMAL, MAGIC, RARE }

/**
 * Session 77: the ground hazards a blueprint can lay. [radius] is the default (half the length of a [VOID_FISSURE]).
 * The first two lie still, the plates and the blade keep the campaign's beats, and the rest gather and burst every few seconds.
 */
enum class VisionHazard(val label: String, val radius: Float) {
  SLAG_POOL("Molten slag pool", 1.1f),
  BLIGHT_POOL("Blight bog puddle (scenery)", 0.95f),
  SPIKE_PLATE("Spike plate (2 x 2)", 1f),
  CLEAVER("Guillotine cleaver (3 x 1)", 1.5f),
  ASTRAL_WELL("Pulsing astral well", 2.3f),
  VOID_FISSURE("Void fissure", 3f),
  SPORE_BLOOM("Spore vent", 1.9f),
  ROCKFALL("Falling rock", 1.6f),
  STARFALL("Falling star", 1.8f),
}

/**
 * Session 77: a Vision laid by hand in `tools/vision_editor.html`, which stands in for what `engine/OrganicGen` would grow. Everything is in tiles
 * from the map's own top left corner. A file `shared/src/commonMain/resources/vision_blueprints/<vision id>.json` is built into the game
 * ([VisionBlueprints]); [parse] reads one and says what is wrong with it, so that a broken one never opens (the generated ground does instead).
 *
 * [tiles] has a row of characters for each row of the map: `#` rock, `.` floor, and `q` `e` `z` `c` floor whose top left, top right, bottom left
 * or bottom right corner is rock, cut off at 45°.
 */
class VisionBlueprint(
  val id: String, val biome: VisionBiome, val guardian: VisionGuardian, val width: Int, val height: Int, val tiles: List<String>,
  val spawn: Spot, val arena: Spot, val arenaRadius: Float, val packs: List<Pack>, val props: List<Prop>, val scatter: List<Bit>,
  val trails: List<List<Spot>>, val hazards: List<Ground>, val shrines: List<Shrine>, val chests: List<Spot>,
  /** Session 99: the realm it says it lies in (its creatures, light and air), else its tileset's; and its Waystone Pads. Both may be left out, as in every older file. */
  realm: VisionRealm? = null, val pads: List<Pad> = emptyList(),
) {
  val realm: VisionRealm = realm ?: biome.realm
  /** Did it name its own realm? Then its packs are that realm's creatures too. */
  val ownRealm: Boolean = realm != null
  data class Spot(val x: Float, val y: Float)
  /** [creatures] and [size] are the Vision's own (its biome's, 3–5) when left out. */
  data class Pack(val at: Spot, val rank: PackRank = PackRank.ANY, val creatures: List<EnemyType> = emptyList(), val size: Int? = null)
  data class Prop(val kind: ObstacleKind, val at: Spot, val radius: Float, val variant: Int)
  data class Bit(val kind: ScatterKind, val at: Spot, val variant: Int, val size: Float)
  data class Ground(val kind: VisionHazard, val at: Spot, val radius: Float, val angle: Float)
  data class Shrine(val kind: ShrineKind, val at: Spot)
  /** Session 99: one Astral Waystone Pad. The two with the same [link] lead to each other. */
  data class Pad(val at: Spot, val link: String)

  private fun raw(x: Int, y: Int): Char = tiles.getOrNull(y)?.getOrNull(x) ?: ROCK
  /** Is the tile open ground? The rim of the Vision box never is, whatever was painted there. */
  fun isFloor(x: Int, y: Int): Boolean = x in 1..MAX_W - 2 && y in 1..MAX_H - 2 && raw(x, y) != ROCK
  /** Which way the rock corner of a floor tile lies, or null. One that no rock meets on both its sides, or that would close a way through, is plain floor. */
  fun rockCorner(x: Int, y: Int): Pair<Int, Int>? = if (!isFloor(x, y)) null else BEVELS[raw(x, y)]?.takeIf { (dx, dy) ->
    !isFloor(x + dx, y) && !isFloor(x, y + dy) && isFloor(x - dx, y) && isFloor(x, y - dy)
  }

  /** The tiles a hero can stand on, walking from the spawn round every solid prop: a [MAX_W]-wide grid. */
  private fun reach(): BooleanArray {
    val open = BooleanArray(MAX_W * MAX_H) { isFloor(it % MAX_W, it / MAX_W) }
    for (p in props) {
      val r = p.radius + HERO
      for (y in floor(p.at.y - r).toInt()..floor(p.at.y + r).toInt()) for (x in floor(p.at.x - r).toInt()..floor(p.at.x + r).toInt()) {
        val dx = x + 0.5f - p.at.x
        val dy = y + 0.5f - p.at.y
        if (x in 0 until MAX_W && y in 0 until MAX_H && dx * dx + dy * dy < r * r) open[y * MAX_W + x] = false
      }
    }
    val seen = BooleanArray(MAX_W * MAX_H)
    val sx = floor(spawn.x).toInt()
    val sy = floor(spawn.y).toInt()
    if (!isFloor(sx, sy)) return seen
    val queue = ArrayDeque(listOf(sy * MAX_W + sx))
    seen[queue.first()] = true
    // Session 99: a pad takes the hero on to its partner's tile.
    fun tile(s: Spot) = floor(s.y).toInt() * MAX_W + floor(s.x).toInt()
    val hops = pads.filter { isFloor(floor(it.at.x).toInt(), floor(it.at.y).toInt()) }.groupBy { it.link }.values.filter { it.size == 2 }
      .flatMap { (a, b) -> listOf(tile(a.at) to tile(b.at), tile(b.at) to tile(a.at)) }.toMap()
    while (queue.isNotEmpty()) {
      val t = queue.removeFirst()
      hops[t]?.let { n -> if (!seen[n]) { seen[n] = true; queue += n } }
      for (n in intArrayOf(t - 1, t + 1, t - MAX_W, t + MAX_W)) if (open[n] && !seen[n]) { seen[n] = true; queue += n } // the rim is rock: never out of the grid
    }
    return seen
  }

  /** What keeps this from being played: anything standing in rock, or that the hero can't get to from the spawn (on foot, or Session 99: by Waystone Pad), the Guardian first of all. */
  private fun faults(): List<String> = buildList {
    if (!isFloor(floor(spawn.x).toInt(), floor(spawn.y).toInt())) { add("The spawn is in rock."); return@buildList }
    val seen = reach()
    fun check(s: Spot, what: String) {
      val x = floor(s.x).toInt()
      val y = floor(s.y).toInt()
      if (!isFloor(x, y)) add("$what is in rock.")
      else if ((-1..1).none { dy -> (-1..1).any { dx -> seen[(y + dy) * MAX_W + x + dx] } }) add("$what can't be reached from the spawn.")
    }
    check(arena, "The guardian")
    packs.forEachIndexed { i, p -> check(p.at, "Pack ${i + 1}") }
    shrines.forEachIndexed { i, p -> check(p.at, "Shrine ${i + 1}") }
    chests.forEachIndexed { i, p -> check(p, "Chest ${i + 1}") }
    pads.forEachIndexed { i, p -> check(p.at, "Waystone Pad ${i + 1}") }
    for ((link, two) in pads.groupBy { it.link }) if (two.size != 2) add("Waystone Pads \"$link\": ${two.size} of them, and a link is a pair.")
  }

  /** The blueprint, or what is wrong with it. */
  class Read(val blueprint: VisionBlueprint?, val errors: List<String>)

  companion object {
    const val FORMAT = "froddom-vision-blueprint"
    const val VERSION = 1
    /** The Vision box ([com.example.froddom.engine.OrganicGen.W] × H): a smaller map is padded with rock. */
    const val MAX_W = 146
    const val MAX_H = 128
    const val MAX_PACKS = 20
    const val MAX_PACK_SIZE = 7
    const val MAX_SHRINES = 6
    const val MAX_CHESTS = 12
    const val MAX_PADS = 16
    /** The room a hero's body needs beside a prop. */
    internal const val HERO = 0.38f
    const val ROCK = '#'
    const val FLOOR = '.'
    /** Each bevel's character, and which way its rock corner lies. */
    val BEVELS: Map<Char, Pair<Int, Int>> = mapOf('q' to (-1 to -1), 'e' to (1 to -1), 'c' to (1 to 1), 'z' to (-1 to 1))

    fun parse(text: String): Read {
      val errors = mutableListOf<String>()
      val root = Json.parse(text) as? Map<*, *> ?: return Read(null, listOf("Not a JSON object."))
      if (root["format"] != FORMAT) return Read(null, listOf("Not a $FORMAT."))
      if ((root["version"] as? Double)?.toInt() != VERSION) return Read(null, listOf("Version ${root["version"]} is not one this game reads (it reads $VERSION)."))
      fun num(m: Map<*, *>, k: String): Float? = (m[k] as? Double)?.toFloat()
      fun spot(v: Any?, what: String): Spot? {
        val m = v as? Map<*, *>
        val x = m?.let { num(it, "x") }
        val y = m?.let { num(it, "y") }
        if (x == null || y == null) { errors += "$what has no x and y."; return null }
        return Spot(x, y)
      }
      fun each(k: String): List<Map<*, *>> = when (val v = root[k]) {
        null -> emptyList()
        is List<*> -> v.mapIndexedNotNull { i, o -> (o as? Map<*, *>).also { if (it == null) errors += "$k ${i + 1} is not an object." } }
        else -> emptyList<Map<*, *>>().also { errors += "$k is not a list." }
      }
      fun <E : Enum<E>> pick(all: List<E>, v: Any?, what: String): E? = all.firstOrNull { it.name == v } ?: null.also { errors += "$what: unknown kind $v." }
      fun rows(k: String): List<List<*>> = when (val v = root[k]) {
        null -> emptyList()
        is List<*> -> v.mapIndexedNotNull { i, o -> (o as? List<*>).also { if (it == null) errors += "$k ${i + 1} is not a list." } }
        else -> emptyList<List<*>>().also { errors += "$k is not a list." }
      }

      val id = root["id"] as? String ?: ""
      if (id.isEmpty()) errors += "It has no id."
      val biome = VisionBiome.entries.firstOrNull { it.name == root["tileset"] } ?: null.also { errors += "Unknown tileset ${root["tileset"]}." }
      val tiles = (root["tiles"] as? List<*>)?.map { it as? String ?: "" }.orEmpty()
      val w = tiles.maxOfOrNull { it.length } ?: 0
      if (tiles.isEmpty() || w == 0) errors += "It has no tiles."
      if (tiles.size > MAX_H || w > MAX_W) errors += "The map is $w x ${tiles.size}: the most there is room for is $MAX_W x $MAX_H."
      if (tiles.any { it.length != w }) errors += "The rows of tiles are not all $w long."
      tiles.flatMap { it.toList() }.toSet().filter { it != ROCK && it != FLOOR && it !in BEVELS }.let { if (it.isNotEmpty()) errors += "Unknown tiles: ${it.joinToString(" ")}" }

      val spawn = spot(root["spawn"], "The spawn")
      val boss = root["guardian"] as? Map<*, *>
      val guardian = VisionGuardian.entries.firstOrNull { it.name == boss?.get("type") } ?: null.also { errors += "Unknown guardian ${boss?.get("type")}." }
      val arena = spot(boss, "The guardian")
      val packs = each("packs").mapIndexedNotNull { i, m ->
        val rank = if (m["rank"] == null) PackRank.ANY else PackRank.entries.firstOrNull { it.name == m["rank"] } ?: PackRank.ANY.also { errors += "Pack ${i + 1}: unknown rank ${m["rank"]}." }
        val size = (m["size"] as? Double)?.toInt()
        if (size != null && size !in 1..MAX_PACK_SIZE) errors += "Pack ${i + 1}: a pack is 1 to $MAX_PACK_SIZE strong."
        val creatures = (m["creatures"] as? List<*>).orEmpty().mapNotNull { pick(VisionCast.PLACEABLE, it, "Pack ${i + 1}") }
        spot(m, "Pack ${i + 1}")?.let { Pack(it, rank, creatures, size) }
      }
      if (packs.size > MAX_PACKS) errors += "${packs.size} packs: the most is $MAX_PACKS."
      val props = each("props").mapIndexedNotNull { i, m ->
        val kind = pick(VisionCast.PROPS, m["kind"], "Prop ${i + 1}")
        val at = spot(m, "Prop ${i + 1}")
        if (kind == null || at == null) null else Prop(kind, at, (num(m, "radius") ?: 0.4f).coerceIn(0.1f, 2f), (num(m, "variant") ?: 0f).toInt().coerceAtLeast(0))
      }
      val scatter = rows("scatter").mapIndexedNotNull { i, r ->
        val n = r.drop(1).map { (it as? Double)?.toFloat() }
        if (r.size < 3 || n.any { it == null }) null.also { errors += "Scatter ${i + 1} is not [kind, x, y, variant, size]." }
        else pick(ScatterKind.entries, r[0], "Scatter ${i + 1}")?.let { Bit(it, Spot(n[0]!!, n[1]!!), (n.getOrNull(2) ?: 0f).toInt().coerceIn(0, 3), (n.getOrNull(3) ?: 1f).coerceIn(0.2f, 3f)) }
      }
      val trails = rows("trails").mapIndexedNotNull { i, r ->
        val points = r.map { p -> (p as? List<*>)?.takeIf { it.size == 2 }?.let { q -> (q[0] as? Double)?.let { x -> (q[1] as? Double)?.let { y -> Spot(x.toFloat(), y.toFloat()) } } } }
        if (points.any { it == null }) null.also { errors += "Trail ${i + 1} is not a list of [x, y]." } else points.filterNotNull()
      }
      val hazards = each("hazards").mapIndexedNotNull { i, m ->
        val kind = pick(VisionHazard.entries, m["kind"], "Hazard ${i + 1}")
        val at = spot(m, "Hazard ${i + 1}")
        if (kind == null || at == null) null else Ground(kind, at, (num(m, "radius") ?: kind.radius).coerceIn(0.4f, 6f), num(m, "angle") ?: 0f)
      }
      val shrines = each("shrines").mapIndexedNotNull { i, m ->
        val kind = pick(ShrineKind.entries, m["kind"], "Shrine ${i + 1}")
        val at = spot(m, "Shrine ${i + 1}")
        if (kind == null || at == null) null else Shrine(kind, at)
      }
      if (shrines.size > MAX_SHRINES) errors += "${shrines.size} shrines: the most is $MAX_SHRINES."
      val chests = each("chests").mapIndexedNotNull { i, m -> spot(m, "Chest ${i + 1}") }
      if (chests.size > MAX_CHESTS) errors += "${chests.size} chests: the most is $MAX_CHESTS."
      // Session 99: neither is in an older file.
      val realm = root["realm"]?.let { r -> pick(VisionRealm.entries, r, "The realm") }
      val pads = each("pads").mapIndexedNotNull { i, m ->
        val link = m["link"] as? String
        if (link.isNullOrEmpty()) errors += "Waystone Pad ${i + 1} has no link."
        spot(m, "Waystone Pad ${i + 1}")?.let { at -> link?.let { Pad(at, it) } }
      }
      if (pads.size > MAX_PADS) errors += "${pads.size} Waystone Pads: the most is $MAX_PADS."
      if (errors.isNotEmpty()) return Read(null, errors)
      val laid = VisionBlueprint(
        id, biome!!, guardian!!, w, tiles.size, tiles, spawn!!, arena!!, (num(boss!!, "radius") ?: 8.5f).coerceIn(4f, 14f), packs, props, scatter, trails,
        hazards, shrines, chests, realm, pads,
      )
      return laid.faults().let { Read(laid.takeIf { _ -> it.isEmpty() }, it) }
    }
  }
}

/** Session 77: the blueprints built into this game, by Vision id. (`:shared:embedVisionBlueprints` writes `VisionBlueprintFiles` from the folder.) */
object VisionBlueprints {
  /** The one laid for [id], if there is a sound one. */
  fun of(id: String): VisionBlueprint? = VisionBlueprintFiles.files[id]?.let { read(id, it()).blueprint }

  /** Reads [text] as the blueprint of the Vision [id]: it has to say so itself. */
  fun read(id: String, text: String): VisionBlueprint.Read {
    val r = VisionBlueprint.parse(text)
    return if (r.blueprint != null && r.blueprint.id != id) VisionBlueprint.Read(null, listOf("It is the blueprint of ${r.blueprint.id}, not of $id.")) else r
  }
}
