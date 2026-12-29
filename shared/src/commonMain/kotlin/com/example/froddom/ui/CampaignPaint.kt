package com.example.froddom.ui

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone

/*
 * Session 102: what each part of the campaign's ground is made of, laid with [GroundPaint]: the woods and Oakhaven's yard, the Highroad's blighted verges, and the
 * dungeons' and the Causeway's paving. The floors are a middling tone throughout, near what they were, so a creature, a telegraph or a trap stands out as it did.
 */

private val Sward = grass(0xFF4E7A35)
private val SwardSunny = grass(0xFF668E3F)
private val SwardDeep = grass(0xFF3D652C)
private val Glade = grass(0xFF6F9544)
private val Thicket = grass(0xFF35522A)
private val Litter = earth(0xFF2B3C21)
private val Blighted = earth(0xFF4C3C50)
private val Churned = earth(0xFF3A2A30)
private val OldStones = flags(0xFF69705A)
private val Yard = earth(0xFF9A784B)
private val YardWorn = earth(0xFF83633F)
private val YardPale = earth(0xFFAD8B5B)
private val Verge = earth(0xFF5C6334)
private val Dirt = earth(0xFFA17D49)
private val DirtWorn = earth(0xFFB8945F)

/** A trail's layers, each from the widest in: how wide (tiles) and how strong. Soft at the edges, whole in the middle. */
private val VergeBands = listOf(2.9f to 0.2f, 2.65f to 0.45f, 2.4f to 0.75f)
private val DirtBands = listOf(2.2f to 0.25f, 2.05f to 0.6f, 1.9f to 0.9f, 1.75f to 1f)
private val WornBands = listOf(1.35f to 0.2f, 1.1f to 0.42f, 0.8f to 0.62f)

/** Briar Hollow and the yard of Oakhaven: everything under the plaza and its streets. */
internal fun DrawScope.paintWoods(world: World, cam: Camera, runs: List<List<Vec2>>) = with(GroundPaint) {
  val scope = this@paintWoods
  val den = world.bossArena
  fun middle(x: Int, y: Int) = Vec2(x + 0.5f, y + 0.5f)
  fun yard(x: Int, y: Int) = world.inHubInterior(middle(x, y))
  lay(scope, Sward, cam, filled = true) {
    fill(Sward)
    drifts(SwardSunny, 1, alpha = 0.55f)
    drifts(SwardDeep, 2, alpha = 0.6f)
    region(Glade, 1.5f, 0.6f) { x, y -> world.inGlade(x, y) }
    region(Thicket, 2f) { x, y -> world.inThicket(x, y) }
  }
  lay(scope, OldStones, cam) { region(OldStones, 1.15f, 0.9f) { x, y -> middle(x, y).dist(world.cryptDoor) < 3.2f } }
  lay(scope, Yard, cam) {
    region(Litter, 1.35f, 0.9f) { x, y -> world.inThicket(x, y) }
    region(Blighted, 1.3f, 0.95f) { x, y -> middle(x, y).dist(den) < world.bossArenaRadius }
    region(Churned, 1.2f) { x, y -> middle(x, y).dist(den) < 1.6f }
    region(Yard, 1.12f, inner = true, has = ::yard)
    val within = { p: Vec2 -> p.x in world.hub.left + 2f..world.hub.right - 2f && p.y in world.hub.top + 2f..world.hub.bottom - 2f }
    drifts(YardWorn, 3, alpha = 0.55f, on = within)
    drifts(YardPale, 4, some = 45, alpha = 0.5f, on = within)
    trails(world, runs)
  }

  forTiles(cam, 2) { x, y ->
    val p = middle(x, y)
    if (yard(x, y)) return@forTiles
    val h = groundHash(x, y, 7)
    val k = groundHash(x, y, 8)
    val at = Vec2(x + share(k, 0), y + share(k, 10))
    val size = 0.8f + 0.4f * share(h, 12)
    if (!yard(x, y) && x in 0 until World.BRIAR_WIDTH.toInt() && world.roadAt(x, y) == 2) {
      // The road: a few stones trodden into it, a crack where it has dried.
      if (h % 100 < 14) grow(scope, cam, Growth.PEBBLES, h ushr 8, at, size * 0.55f, 0.75f) else if (h % 100 < 22) grow(scope, cam, Growth.CRACK, h ushr 8, at, size * 0.9f, 0.35f)
      return@forTiles
    }
    if (p.dist(den) < world.bossArenaRadius) {
      when { h % 100 < 7 -> grow(scope, cam, Growth.ROOTS, h ushr 8, at, size, 0.8f); h % 100 < 13 -> grow(scope, cam, Growth.PEBBLES, h ushr 8, at, size * 0.7f, 0.7f) }
      return@forTiles
    }
    if (world.inThicket(x, y)) {
      if (h % 100 < 30) grow(scope, cam, Growth.LEAVES, h ushr 8, at, size, 0.75f)
      return@forTiles
    }
    if (drift(p.x, p.y, 7f, 31) > 0.6f && h % 100 < 42) grow(scope, cam, Growth.CLOVER, h ushr 8, at, size * 1.15f, 0.85f)
    if (drift(p.x, p.y, 6f, 32) > 0.62f && k % 100 < 34) grow(scope, cam, Growth.FLOWERS, groundHash(x.floorDiv(8), y.floorDiv(8), 33), Vec2(at.y - y + x, at.x - x + y), size * 0.8f)
    when (val roll = (h ushr 4) % 100) {
      in 0 until 15 -> grow(scope, cam, Growth.TUFT, h ushr 9, at, size * 0.85f)
      in 15 until 18 -> grow(scope, cam, Growth.PEBBLES, h ushr 9, at, size * 0.6f, 0.85f)
      in 18 until 21 -> grow(scope, cam, Growth.MOSS, h ushr 9, at, size, 0.7f)
      else -> if (roll < 48 && (-2..2).any { d -> world.inThicket(x + d, y) || world.inThicket(x, y + d) }) grow(scope, cam, Growth.LEAVES, h ushr 9, at, size, 0.85f)
    }
  }

  forTiles(cam, 2) { x, y ->
    if (!yard(x, y)) return@forTiles
    val h = groundHash(x, y, 9)
    val at = Vec2(x + share(h, 3), y + share(h, 13))
    if (at.dist(world.campfire) < world.plazaRadius) return@forTiles
    // Grass holds on along the foot of the palisade, where nobody walks.
    val rim = (-1..1).any { !yard(x + it, y) || !yard(x, y + it) }
    when {
      rim && h % 100 < 42 -> grow(scope, cam, Growth.TUFT, h ushr 6, at, 0.6f + 0.3f * share(h, 9))
      rim && h % 100 < 62 -> grow(scope, cam, Growth.MOSS, h ushr 6, at, 0.9f, 0.6f)
      h % 100 < 12 -> grow(scope, cam, Growth.PEBBLES, h ushr 6, at, 0.6f, 0.85f)
      h % 100 < 20 -> grow(scope, cam, Growth.CRACK, h ushr 6, at, 0.95f, 0.4f)
      h % 100 < 23 -> grow(scope, cam, Growth.TUFT, h ushr 6, at, 0.55f)
    }
  }
}

/** The dirt roads, all together, so that a fork or a junction has no seam. */
private fun Tones.trails(world: World, runs: List<List<Vec2>>) {
  if (runs.isEmpty()) return
  // Each band replaces what lies under it instead of adding to it: where two roads cross, the edge is as soft as anywhere.
  fun bands(g: Ground, of: List<Pair<Float, Float>>) = whole(g) { tint ->
    for ((width, alpha) in of) for (run in runs) {
      val color = tint.copy(alpha = alpha)
      drawPath(ribbon(run, width / 2f, cam), color, blendMode = BlendMode.Src)
      for (end in listOf(run.first(), run.last())) drawCircle(color, trailHalf(end, width) * cam.unit, cam.s(end), blendMode = BlendMode.Src)
    }
  }
  bands(Verge, VergeBands)
  // The dirt strays over its edge, here more and there less.
  for ((at, size) in trimPlaces(world)) if (size < 1f) dab(Dirt, at, 0.5f * size, 0.6f)
  bands(Dirt, DirtBands)
  bands(DirtWorn, WornBands)
}

private val Grain = earth(0xFF808080)

/** Wear and grime over the plaza's setts ([shape], a clip). */
internal fun DrawScope.weather(cam: Camera, shape: androidx.compose.ui.graphics.Path) = GroundPaint.clipped(this, shape) {
  GroundPaint.wear(this, Grain, cam, 0.8f) { drifts(YardWorn, 12, alpha = 0.16f) }
}

/** What a dungeon's floor is made of: the stone, the darker drifts of it, the way worn pale by feet, and how many tiles in a hundred bear cracks, moss, pebbles, roots and weeds. */
private class Paving(val stone: Ground, val dark: Ground, val worn: Ground, val cracks: Int, val moss: Int, val pebbles: Int, val roots: Int = 0, val weeds: Int = 0)

private val CryptPaving = Paving(flags(0xFF605B68), flags(0xFF4C4856), flags(0xFF77717C), 9, 7, 5)
private val DenPaving = Paving(earth(0xFF60483A), earth(0xFF49352A), earth(0xFF735847), 4, 8, 7, roots = 12)
private val SanctumPaving = Paving(flags(0xFF746C5D), flags(0xFF5E574B), flags(0xFF847B6A), 11, 3, 6)
private val FoundryPaving = Paving(flags(0xFF655047), flags(0xFF4F3E38), flags(0xFF7A6254), 9, 2, 10)
private val CausewayPaving = Paving(flags(0xFF8D8973), flags(0xFF74745C), flags(0xFFA09A82), 6, 14, 4, weeds = 12)
private val VoidPaving = Paving(flags(0xFF241C30), flags(0xFF1A1424), flags(0xFF30263E), 10, 0, 5)

private fun pavingOf(zone: Zone): Paving = when (zone) {
  Zone.ROOT_DEN -> DenPaving
  Zone.OSSUARY_SANCTUM -> SanctumPaving
  Zone.COPPERMILL_FOUNDRY, Zone.FOREMANS_WORKS -> FoundryPaving
  Zone.ABBEY_CAUSEWAY, Zone.PROVING_GROUND -> CausewayPaving
  Zone.SHATTERED_RIFT -> VoidPaving
  else -> CryptPaving
}

private val Fen = rock(0xFF1E352B)
private val FenPale = rock(0xFF2C4D3F)
private val FenDeep = rock(0xFF14261F)

/** The floors of the regions beyond the woods, before their walls are built on them. [zone] is the view's own. */
internal fun DrawScope.paintFloors(world: World, cam: Camera, zone: Zone) = with(GroundPaint) {
  val scope = this@paintFloors
  val way = pavingOf(zone)
  val fen = zone == Zone.ABBEY_CAUSEWAY || zone == Zone.PROVING_GROUND
  fun floor(x: Int, y: Int) = world.isCryptFloor(x, y)
  if (fen) {
    lay(scope, Fen, cam, filled = true) { fill(Fen); drifts(FenPale, 21, alpha = 0.6f); drifts(FenDeep, 22, alpha = 0.7f) }
    forTiles(cam, 2) { x, y ->
      if (floor(x, y)) return@forTiles
      val h = groundHash(x, y, 23)
      val at = Vec2(x + share(h, 3), y + share(h, 13))
      val bank = (-2..2).any { floor(x + it, y) || floor(x, y + it) }
      if ((h ushr 5) % 100 < 16) drawOval(Color(0xFF9CC8B4), cam.s(at), Size(cam.unit * (0.5f + 0.7f * share(h, 9)), cam.unit * 0.045f), alpha = 0.16f)
      when {
        h % 100 < 11 -> grow(scope, cam, Growth.LILY, h ushr 7, at, 1.05f, 0.95f)
        bank && h % 100 < 30 -> grow(scope, cam, Growth.REEDS, h ushr 7, at, 1.25f)
      }
    }
  }
  val tones: Tones.() -> Unit = {
    fill(way.stone)
    drifts(way.dark, 24, alpha = 0.7f)
    region(way.worn, 1.1f, 0.3f) { x, y -> floor(x, y) && world.roadAt(x, y) == 2 }
  }
  floor(scope, cam, way.stone, tones, shade = if (fen) 0.45f else 1f, bank = fen, has = ::floor) {
    forTiles(cam, 1) { x, y ->
      if (!floor(x, y)) return@forTiles
      val h = groundHash(x, y, 25)
      val at = Vec2(x + share(h, 3), y + share(h, 13))
      var roll = (h ushr 2) % 100
      fun falls(odds: Int) = (roll < odds).also { roll -= odds }
      val size = 0.75f + 0.45f * share(h, 9)
      if (falls(way.cracks)) grow(scope, cam, Growth.CRACK, h ushr 6, at, size * 1.1f, 0.6f)
      else if (falls(way.moss)) grow(scope, cam, Growth.MOSS, h ushr 6, at, size, 0.75f)
      else if (falls(way.pebbles)) grow(scope, cam, Growth.PEBBLES, h ushr 6, at, size * 0.75f, 0.8f)
      else if (falls(way.roots)) grow(scope, cam, Growth.ROOTS, h ushr 6, at, size * 1.3f, 0.8f)
      else if (falls(way.weeds)) grow(scope, cam, Growth.TUFT, h ushr 6, at, size * 0.75f)
    }
  }
}

private val Verges = grass(0xFF56623F)
private val VergesPale = grass(0xFF69734C)
private val VergesDark = grass(0xFF444F33)
private val Wilted = earth(0xFF5E4F60)
private val RoadBed = earth(0xFF5C5644)
private val RoadStones = cobbles(0xFF76736A)
private val RoadWorn = cobbles(0xFF858176)
private val SideTrail = earth(0xFF746A50)

/** The King's Highroad and Vane's Court: old cobbles through blighted grass. The hedges and their litter come after. */
internal fun DrawScope.paintHighroad(world: World, cam: Camera) = with(GroundPaint) {
  val scope = this@paintHighroad
  fun way(x: Int, y: Int): Int = if (!world.isCryptFloor(x, y)) 0 else if (world.zoneAt(Vec2(x + 0.5f, y + 0.5f)) == Zone.KINGS_HIGHROAD) world.roadAt(x, y) else if (y in 17..22) 2 else 0
  lay(scope, Verges, cam, filled = true) { fill(Verges); drifts(VergesPale, 41, alpha = 0.55f); drifts(VergesDark, 42, alpha = 0.6f) }
  lay(scope, RoadBed, cam) {
    drifts(Wilted, 43, some = 35, alpha = 0.35f)
    region(SideTrail, 1.15f, 0.5f) { x, y -> way(x, y) == 1 }
    region(RoadBed, 1.4f, 0.8f) { x, y -> way(x, y) == 2 }
  }
  lay(scope, RoadStones, cam) {
    region(RoadStones, 1.02f, inner = true) { x, y -> way(x, y).let { it == 2 || it == 1 && groundHash(x, y, 44) % 5 == 0 } }
    region(RoadWorn, 1.3f, 0.2f) { x, y -> (-1..1).all { way(x + it, y) == 2 && way(x, y + it) == 2 } }
  }
  forTiles(cam, 2) { x, y ->
    if (!world.isCryptFloor(x, y)) return@forTiles
    val h = groundHash(x, y, 45)
    val at = Vec2(x + share(h, 3), y + share(h, 13))
    val size = 0.8f + 0.4f * share(h, 9)
    val roll = (h ushr 2) % 100
    if (way(x, y) == 2) when {
      roll < 9 -> grow(scope, cam, Growth.MOSS, h ushr 6, at, size * 0.9f, 0.75f)
      roll < 15 -> grow(scope, cam, Growth.CRACK, h ushr 6, at, size, 0.6f)
      roll < 21 -> grow(scope, cam, Growth.TUFT, h ushr 6, at, size * 0.6f, 0.9f)
    } else when {
      roll < 16 -> grow(scope, cam, Growth.TUFT, h ushr 6, at, size * 0.85f, 0.9f)
      roll < 24 -> grow(scope, cam, Growth.LEAVES, h ushr 6, at, size, 0.8f)
      roll < 29 -> grow(scope, cam, Growth.PEBBLES, h ushr 6, at, size * 0.65f, 0.85f)
      roll < 48 && drift(x + 0.5f, y + 0.5f, 6f, 46) > 0.6f -> grow(scope, cam, Growth.FLOWERS, 3, at, size * 0.8f)
    }
  }
}

private val CaveDark = earth(0xFF2A2118)

/** Over the caverns' flagstones and the citadels' paving, which keep their own cut: a grain in the stone and broad drifts of wear. */
internal fun DrawScope.grain(world: World, cam: Camera, cave: Boolean) = GroundPaint.clipTiles(this, cam, { x, y -> world.isCryptFloor(x, y) && !world.isSolidTile(x, y) }) {
  GroundPaint.wear(this, Grain, cam, if (cave) 0.8f else 0.45f) { if (cave) drifts(CaveDark, 51, alpha = 0.2f) else drifts(Grain, 52, alpha = 0.07f) }
}
