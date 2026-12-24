package com.example.froddom.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.example.froddom.engine.Atmosphere
import com.example.froddom.engine.Breakable
import com.example.froddom.engine.BreakableKind
import com.example.froddom.engine.HedgePart
import com.example.froddom.engine.HedgePiece
import com.example.froddom.engine.Obstacle
import com.example.froddom.engine.ObstacleKind
import com.example.froddom.engine.ShrineKind
import com.example.froddom.engine.SpriteFrame
import com.example.froddom.engine.SpritePose
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.WildPaths
import com.example.froddom.engine.World
import com.example.froddom.ui.theme.Palette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/*
 * Session 27: the hand-inked world props (stairs, crypt doors, gates, the Rift Stone, shrines, rubble, tombstones, crates and
 * barrels) and the trimmings along the Hollow's paths. Each prop stands on a soft contact shadow.
 */

private val Still = SpriteFrame(SpritePose.IDLE, facingRight = true)
private val Mirrored = SpriteFrame(SpritePose.IDLE, facingRight = false)

/** A prop on its contact shadow, [shadowRx] px wide to each side. */
internal fun DrawScope.drawProp(id: SpriteId, c: Offset, u: Float, shadowRx: Float, sizeMul: Float = 1f, mirror: Boolean = false, alpha: Float = 1f, colorFilter: ColorFilter? = null) {
  shadow(c, shadowRx, alpha = alpha)
  drawSprite(id, if (mirror) Mirrored else Still, c, u, sizeMul, alpha = alpha, colorFilter = colorFilter)
}

/** A crate or barrel: intact, bursting into splinters for [Breakable.BURST_SECONDS], then a heap that fades away ([Breakable.heapAlpha]). */
internal fun DrawScope.drawBreakable(b: Breakable, c: Offset, u: Float, time: Float) {
  val barrel = b.kind == BreakableKind.BARREL
  val mirror = b.id % 2 == 1
  if (!b.broken) {
    drawProp(if (barrel) SpriteId.BARREL else SpriteId.CRATE, c, u, u * 0.5f, mirror = mirror)
    return
  }
  val p = ((time - b.brokenAt) / Breakable.BURST_SECONDS).coerceIn(0f, 1f)
  val heap = b.heapAlpha(time)
  if (heap > 0f) drawProp(if (barrel) SpriteId.BARREL_BROKEN else SpriteId.CRATE_BROKEN, c, u, u * 0.5f, 0.9f, mirror, heap)
  if (p < 1f) {
    drawSprite(if (barrel) SpriteId.BARREL_BURST else SpriteId.CRATE_BURST, if (mirror) Mirrored else Still, c, u, 1f + 0.7f * p, alpha = 1f - p * p * 0.7f)
  }
}

/** The Blight Totem's stone, gone dark and violet. */
private val BlightTint = ColorFilter.tint(Color(0xFF8F6C9E), BlendMode.Modulate)
/** Rust and furnace soot over plain rubble, for the Coppermill's scrap. */
private val RustTint = ColorFilter.tint(Color(0xFFD69A6E), BlendMode.Modulate)

/** Session 32: what a standing column looks like: riveted iron in the Coppermill, whole or broken limestone everywhere else. */
internal fun pillarSprite(o: Obstacle): SpriteId {
  if (o.kind == ObstacleKind.BRASS_PILLAR) return SpriteId.PILLAR_FOUNDRY
  // By the spot it stands on, so the mix looks natural and never changes: a third of the Abbey's are down, two thirds of the ruins'.
  val roll = ((o.pos.x * 7.3f + o.pos.y * 13.7f).toInt() * 31 ushr 2) % 9
  val broken = if (o.kind == ObstacleKind.BROKEN_COLUMN) roll < 6 else roll < 3
  return if (broken) SpriteId.PILLAR_RUINED else SpriteId.PILLAR_ABBEY
}

internal fun DrawScope.drawStandingStone(o: Obstacle, c: Offset, u: Float, alpha: Float) {
  val id = pillarSprite(o)
  // The art's footing fits the body: a radius of 0.55 is its natural size.
  val size = (o.radius / 0.55f).coerceIn(0.9f, 1.12f)
  drawProp(id, c, u, u * 0.82f * size, sizeMul = size, mirror = (o.pos.x * 3f).toInt() % 2 == 1, alpha = alpha, colorFilter = if (o.pos.x >= com.example.froddom.engine.World.STARFALL_X) MoonlitStone else null)
}

/** Session 33: a loose round hedge clump: in flower, or a thorny tangle weeping violet sap where the land is [blighted]. */
internal fun DrawScope.drawHedgeClump(o: Obstacle, c: Offset, u: Float, time: Float, blighted: Boolean) {
  val mirror = ((o.pos.x + o.pos.y) * 5f).toInt() % 2 == 0
  shadow(c, o.radius * u * 1.45f)
  val feet = c + Offset(0f, o.radius * u * 0.3f)
  // The clump's width follows its body: the bush is about as wide as it is tall, the briar nearly twice.
  if (blighted) drawBlight(feet, u, time, mirror, o.radius / 0.66f, o.pos.x) else drawSprite(SpriteId.HEDGE_BUSH, if (mirror) Mirrored else Still, feet, u, o.radius / 0.52f)
}

/** A blighted briar, its sap breathing a faint violet light. */
private fun DrawScope.drawBlight(feet: Offset, u: Float, time: Float, mirror: Boolean, size: Float, seed: Float, colorFilter: ColorFilter? = null) {
  drawSprite(SpriteId.HEDGE_BLIGHT, if (mirror) Mirrored else Still, feet, u, size, colorFilter = colorFilter)
  drawGlowOval(feet + Offset(0f, -u * 0.42f * size), u * 0.95f * size, u * 0.45f * size, Violet, 0.13f + 0.07f * sin(time * 1.7f + seed))
}

/** The thicket behind the hedgerows, in their shade. */
private val DeepShade = ColorFilter.tint(Color(0xFF8C9C86), BlendMode.Modulate)

/** Session 33: one piece of the Highroad's hedgerows. A hedge the [hero] stands behind thins out. */
internal fun DrawScope.drawHedge(p: HedgePiece, c: Offset, u: Float, time: Float, hero: Vec2?) {
  val frame = if (p.mirror) Mirrored else Still
  if (p.deep) {
    if (p.part == HedgePart.BLIGHT) drawBlight(c, u, time, p.mirror, 0.9f, p.feet.x, DeepShade)
    else drawSprite(SpriteId.HEDGE_BUSH, frame, c, u, 1.05f, colorFilter = DeepShade)
    return
  }
  val hides = hero != null && p.part != HedgePart.COLUMN && hero.y < p.feet.y - 0.2f && hero.y > p.feet.y - 1.35f && abs(hero.x - p.feet.x) < 1.2f
  val alpha = if (hides) 0.6f else 1f
  when (p.part) {
    HedgePart.COLUMN -> drawGlowOval(c + Offset(0f, -u * 0.7f), u * 0.75f, u * 1.1f, HedgeShade, 0.4f)
    HedgePart.BUSH, HedgePart.BLIGHT -> shadow(c, u * 0.8f, u * 0.3f)
    else -> drawGlowOval(c + Offset(0f, -u * 0.08f), u * 1.5f, u * 0.42f, HedgeShade, 0.5f)
  }
  when (p.part) {
    HedgePart.ROW -> drawSprite(SpriteId.HEDGE_H, frame, c, u, alpha = alpha)
    HedgePart.COLUMN -> drawSprite(SpriteId.HEDGE_V, frame, c, u)
    HedgePart.SLANT_A -> drawSprite(SpriteId.HEDGE_DIAG_A, frame, c, u, alpha = alpha)
    HedgePart.SLANT_B -> drawSprite(SpriteId.HEDGE_DIAG_B, frame, c, u, alpha = alpha)
    HedgePart.BUSH -> drawSprite(SpriteId.HEDGE_BUSH, frame, c, u, 1.08f, alpha = alpha)
    HedgePart.BLIGHT -> drawBlight(c, u, time, p.mirror, 1f, p.feet.x)
    HedgePart.POST -> drawSprite(SpriteId.HEDGE_POST, frame, c, u, alpha = alpha)
    HedgePart.POST_SLANT -> drawSprite(SpriteId.HEDGE_POST_ANGLED, frame, c, u, alpha = alpha)
  }
}

private val HedgeShade = Color(0xFF10180C)

/** A heap of rusted scrap. */
internal fun DrawScope.drawCogHeap(c: Offset, u: Float, radius: Float, variant: Int) {
  shadow(c, radius * u * 1.7f)
  drawSprite(SpriteId.RUBBLE, if (variant % 2 == 0) Still else Mirrored, c, u, radius / 0.42f, colorFilter = RustTint)
}

/** One of the Coppermill's furnaces: the smithy's, its mouth breathing light. */
internal fun DrawScope.drawFurnace(o: Obstacle, c: Offset, u: Float, time: Float, alpha: Float) {
  val k = o.radius / 0.8f
  val heat = Atmosphere.flicker(time, o.pos.x)
  drawGlowOval(c + Offset(u * 0.25f * k, u * 0.1f), u * 1.6f * k, u * 0.65f * k, FireLight, 0.3f * heat)
  shadow(c, u * 0.95f * k, u * 0.36f * k, alpha)
  drawSprite(SpriteId.SMITHY_FURNACE, Still, c, u, k, alpha = alpha)
  drawGlow(c + Offset(u * 0.24f * k, -u * 0.62f * k), u * 0.95f * k, FireLight, 0.36f * heat * alpha)
}

private val FireLight = Color(0xFFFF9A3A)
private val FireCore = Color(0xFFFFE0A0)
/** How high the flames of a brazier burn over its feet, in tiles. */
private const val FLAME_LIFT = 0.82f

/** Session 32: an iron brazier on its stone foot, its flames breathing and throwing the odd spark. [seed] keeps neighbours out of step. */
internal fun DrawScope.drawBrazier(c: Offset, u: Float, time: Float, seed: Float) {
  shadow(c, u * 0.56f, u * 0.26f)
  val f = Atmosphere.flicker(time, seed)
  drawSprite(SpriteId.BRAZIER, Still, c, u)
  val fire = c + Offset(0f, -u * FLAME_LIFT)
  drawGlow(fire, u * 0.42f * f, FireCore, 0.42f * f)
  for (k in 0 until 3) {
    val p = (time * 0.55f + seed * 0.37f + k / 3f).let { it - kotlin.math.floor(it) }
    drawCircle(Color(0xFFFFB347), u * 0.028f, fire + Offset(u * 0.2f * sin(k * 2.4f + p * 5f + seed), -u * 0.95f * p), alpha = (1f - p) * 0.85f)
  }
}

/** The warm, unsteady light about a brazier's flames ([reach] tiles), drawn over the bodies (and through the crypts' gloom). */
internal fun DrawScope.drawBrazierHalo(c: Offset, u: Float, time: Float, seed: Float, reach: Float) {
  val f = Atmosphere.flicker(time, seed)
  drawGlow(c + Offset(0f, -u * FLAME_LIFT), u * reach * f, FireLight, 0.27f * f)
}

/** The pools of firelight the underground braziers throw on the flagstones. */
internal fun DrawScope.drawBrazierPools(world: World, cam: Camera, time: Float) {
  val u = cam.unit
  for (t in world.torches) if (cam.visible(t)) {
    val f = Atmosphere.flicker(time, t.x)
    drawGlowOval(cam.s(world.brazierFeet(t)), u * 1.9f * f, u * 1.0f * f, FireLight, 0.3f * f)
  }
}

/**
 * The King's Highroad gate, between two columns of the old royal arch: barred with chained iron until its quest opens it, then raised,
 * the Highroad's blight-light beyond.
 */
internal fun DrawScope.drawHighroadGate(c: Offset, u: Float, time: Float, open: Boolean) {
  for (side in listOf(-1f, 1f)) drawProp(if (side < 0f) SpriteId.PILLAR_ABBEY else SpriteId.PILLAR_RUINED, c + Offset(side * u * 1.75f, -u * 0.12f), u, u * 0.8f)
  shadow(c, u * 1.5f, u * 0.4f)
  drawSprite(if (open) SpriteId.SLUICE_GATE_OPEN else SpriteId.SLUICE_GATE_CHAINED, Mirrored, c, u)
  if (open) drawGlow(c + Offset(0f, -u * 1.1f), u * 1.2f, Color(0xFFB07CFF), 0.34f + 0.08f * sin(time * 2.5f))
}

/** A region's way out: the cobbled stair under its timber arch, its two lanterns flickering. It climbs to the right, or left when [mirror]ed. */
internal fun DrawScope.drawExitStairs(c: Offset, u: Float, time: Float, mirror: Boolean) {
  val side = if (mirror) -1f else 1f
  shadow(c, u * 1.5f, u * 0.6f)
  drawSprite(SpriteId.EXIT_STAIRS, if (mirror) Mirrored else Still, c, u)
  val f = 0.3f + 0.05f * sin(time * 8.3f)
  drawGlow(c + Offset(-u * 0.42f * side, -u * 1.55f), u * 0.6f, Color(0xFFFFC25E), f)
  drawGlow(c + Offset(u * 0.46f * side, -u * 1.02f), u * 0.6f, Color(0xFFFFC25E), f)
}

/** The gabled crypt doorway: a violet gloom inside while [open], the chained portcullis across it while not. */
internal fun DrawScope.drawCryptEntrance(c: Offset, u: Float, time: Float, open: Boolean) {
  shadow(c, u * 1.9f, u * 0.7f)
  drawSprite(SpriteId.CRYPT_ENTRANCE, Still, c, u)
  val door = c + Offset(-u * 0.12f, -u * 1.12f)
  if (open) {
    drawGlow(door + Offset(u * 0.12f, 0f), u * 0.75f, Color(0xFF9B5ACF), 0.32f + 0.1f * sin(time * 2.5f))
    return
  }
  // Session 49: the chained oak-and-iron portcullis stands across the doorway (it was a zigzag of code-drawn thorns).
  drawSealedGate(c + Offset(-u * 0.12f, -u * 0.36f), u)
}

/** Session 59: the dark inside a petrified root-archway, edge to edge behind its stones, so neither the wall nor the floor shows through its mouth. */
internal fun DrawScope.drawArchMouth(c: Offset, u: Float) {
  drawRoundRect(ArchDark, c + Offset(-u * 0.7f, -u * 2.25f), Size(u * 1.4f, u * 1.7f), CornerRadius(u * 0.68f, u * 0.68f))
  drawRect(ArchDark, c + Offset(-u * 0.7f, -u * 1.4f), Size(u * 1.4f, u * 1.12f))
  drawGlowOval(c + Offset(0f, -u * 0.28f), u * 0.75f, u * 0.3f, ArchDark, 0.9f)
}
private val ArchDark = Color(0xFF16101A)

/**
 * Session 52: a petrified root-archway as a way through: violet-green light in its mouth while it is [open], else the chained portcullis
 * across it under a crust of amber light.
 */
internal fun DrawScope.drawPetrifiedGate(c: Offset, u: Float, time: Float, open: Boolean) {
  shadow(c, u * 1.5f, u * 0.5f)
  val mouth = c + Offset(0f, -u * 1.05f)
  drawArchMouth(c, u)
  drawSprite(SpriteId.PETRIFIED_ARCH, Still, c, u)
  if (open) {
    drawGlow(mouth, u * 0.95f, Color(0xFF7DF0C8), 0.26f + 0.08f * sin(time * 2.5f))
    return
  }
  drawSealedGate(c + Offset(0f, -u * 0.3f), u, 1.1f)
  drawGlow(mouth, u * 1.3f, Color(0xFFFFA53A), 0.3f + 0.08f * sin(time * 1.8f))
}

/** The hand-inked chained portcullis, its feet at [c]: across every sealed archway and sealed arena gate. */
internal fun DrawScope.drawSealedGate(c: Offset, u: Float, sizeMul: Float = 1f) {
  drawGlowOval(c, u * 0.75f * sizeMul, u * 0.2f * sizeMul, Color(0xFF120C08), 0.7f)
  drawSprite(SpriteId.SEALED_GATE, Still, c, u, sizeMul)
}

/** The Coppermill sluice-gate: chained and padlocked, or raised over its stair. */
internal fun DrawScope.drawSluiceGate(c: Offset, u: Float, time: Float, open: Boolean) {
  shadow(c, u * 1.5f, u * 0.4f)
  drawSprite(if (open) SpriteId.SLUICE_GATE_OPEN else SpriteId.SLUICE_GATE_CHAINED, Still, c, u)
  if (open) drawGlow(c + Offset(0f, -u * 1.1f), u * 0.95f, Color(0xFFFF8A2A), 0.2f + 0.06f * sin(time * 2.5f))
}

/** Oakhaven's Rift Stone: dark and cracked until its Rifts can open, then lit violet and breathing light. */
internal fun DrawScope.drawRiftStone(c: Offset, u: Float, time: Float, awake: Boolean) {
  shadow(c, u * 1.05f, u * 0.42f)
  if (!awake) {
    drawSprite(SpriteId.RIFT_STONE_DORMANT, Still, c, u)
    return
  }
  val pulse = 0.5f + 0.5f * sin(time * 2.2f)
  drawGlowOval(c, u * 1.5f, u * 0.6f, Violet, 0.35f + 0.15f * pulse)
  drawGlow(c + Offset(0f, -u * 1.4f), u * (1.7f + 0.1f * pulse), Violet, 0.26f + 0.12f * pulse)
  drawSprite(SpriteId.RIFT_STONE_ACTIVE, Still, c, u)
  drawSprite(SpriteId.RIFT_STONE_ACTIVE, Still, c, u, alpha = 0.1f + 0.22f * pulse, blendMode = BlendMode.Plus)
  for (k in 0 until 5) {
    val q = (time * 0.28f + k * 0.2f).let { it - kotlin.math.floor(it) }
    drawCircle(Color(0xFFE3BCFF), u * 0.04f, c + Offset(sin(time * 1.3f + k * 2.3f) * u * 0.6f, -u * 2.6f * q), alpha = sin(q * PI.toFloat()))
  }
}

private val Violet = Color(0xFFB45CFF)

/** Session 29: the Cursed Blight Totem: a cracked standing stone ringed with thorns, violet light bleeding out of it (Session 32: hand-inked). */
internal fun DrawScope.drawBlightTotem(c: Offset, u: Float, time: Float, awake: Boolean) {
  val pulse = 0.5f + 0.5f * sin(time * (if (awake) 7f else 2.1f))
  shadow(c, u * 0.85f, u * 0.36f)
  drawGlowOval(c, u * 1.5f, u * 0.6f, Violet, 0.28f + 0.16f * pulse)
  val jitter = Offset(if (awake) sin(time * 41f) * u * 0.03f else 0f, 0f)
  drawSprite(SpriteId.RIFT_STONE_DORMANT, Mirrored, c + jitter, u, 0.82f, colorFilter = BlightTint)
  drawSprite(SpriteId.RIFT_STONE_ACTIVE, Mirrored, c + jitter, u, 0.82f, alpha = (if (awake) 0.55f else 0.25f) + 0.25f * pulse)
  for (side in listOf(-1f, 1f)) drawBlight(c + Offset(side * u * 0.7f, u * 0.2f), u, time, side > 0f, 0.6f, side)
  drawGlow(c + Offset(0f, -u), u * (1.3f + 0.2f * pulse), Violet, if (awake) 0.45f else 0.22f)
}

/** A Combat Shrine: its gem's light hangs about it until it is prayed at; then the grey orb. */
internal fun DrawScope.drawShrine(c: Offset, u: Float, time: Float, kind: ShrineKind, active: Boolean) {
  shadow(c, u * 0.75f, u * 0.32f)
  if (active) {
    val pulse = 0.5f + 0.5f * sin(time * 2.6f)
    drawGlowOval(c, u * 0.95f, u * 0.4f, Color(kind.color), 0.22f + 0.08f * pulse)
    drawGlow(c + Offset(0f, -u * 1.55f), u * (0.95f + 0.08f * pulse), Color(kind.color), 0.3f + 0.14f * pulse)
  }
  drawSprite(SpriteId.shrine(kind, active), Still, c, u)
}

// ---------------------------------------------------------------- the Hollow's paths

/** The stretches of [points] on screen (and outside the palisade), as separate polylines. */
internal fun visibleRuns(points: List<Vec2>, world: World, cam: Camera): List<List<Vec2>> {
  val runs = mutableListOf<MutableList<Vec2>>()
  var joined = false
  for (i in 0 until points.size - 1) {
    val shown = (cam.visible(points[i], 4f) || cam.visible(points[i + 1], 4f)) && !world.inHubInterior(points[i + 1])
    if (shown) {
      if (!joined) runs += mutableListOf(points[i])
      runs.last() += points[i + 1]
    }
    joined = shown
  }
  return runs
}

/** A pebble or a grass tuft straddling a path's edge. */
private class Trim(val pos: Vec2, val pebble: Boolean, val size: Float, val shade: Int)

private var trimOf: World? = null
private var trims: List<Trim> = emptyList()

/** Pebbles and tufts scattered along both edges of every path, clear of the junctions; laid once per world (its paths never move). */
private fun trimFor(world: World): List<Trim> {
  if (trimOf === world) return trims
  val paths = world.paths
  val rnd = kotlin.random.Random(world.trail.hashCode())
  trims = buildList {
    paths.forEachIndexed { pi, path ->
      for (i in 0 until path.size - 1) {
        val a = path[i]
        val dir = (path[i + 1] - a).normalized()
        val len = a.dist(path[i + 1])
        var t = 0f
        while (t < len) {
          for (side in listOf(-1f, 1f)) {
            if (rnd.nextFloat() < 0.28f) continue
            val off = side * (0.86f + rnd.nextFloat() * 0.24f)
            val on = a + dir * (t + rnd.nextFloat() * 0.3f)
            val p = on + Vec2(-dir.y, dir.x) * (off * WildPaths.width(on))
            val onRoad = paths.withIndex().any { (k, q) -> k != pi && q.any { abs(it.x - p.x) < 1.7f && it.dist(p) < 1.7f } }
            if (onRoad || world.inHubYard(p)) continue
            add(Trim(p, rnd.nextFloat() < 0.4f, 0.7f + rnd.nextFloat() * 0.6f, rnd.nextInt(3)))
          }
          t += 0.4f
        }
      }
    }
  }
  trimOf = world
  return trims
}

private val PebbleShades = listOf(Color(0xFF9A948A), Color(0xFF837C72), Color(0xFFB3A994))
private val TuftShades = listOf(Color(0xFF34561F), Color(0xFF41692A), Color(0xFF5B8238))

/** Every visible pebble and tuft in five batched point lists (shade, ink), since a screenful is some 150 of them. */
internal fun DrawScope.drawPathTrim(world: World, cam: Camera) {
  val u = cam.unit
  val blades = List(TuftShades.size) { ArrayList<Offset>(128) }
  val pebbles = List(PebbleShades.size) { ArrayList<Offset>(32) }
  val undersides = ArrayList<Offset>(64)
  for (t in trimFor(world)) {
    if (!cam.visible(t.pos, 0.5f)) continue
    val p = cam.s(t.pos)
    if (t.pebble) {
      undersides += p + Offset(0f, u * 0.02f)
      pebbles[t.shade] += p
    } else {
      val h = u * 0.2f * t.size
      for (k in -1..1) blades[(t.shade + k + 3) % 3].run { add(p + Offset(k * h * 0.18f, 0f)); add(p + Offset(k * h * 0.5f, -h * (1f - 0.2f * abs(k)))) }
    }
  }
  drawPoints(undersides, PointMode.Points, Color(0xFF4A3A22), u * 0.18f, StrokeCap.Round)
  pebbles.forEachIndexed { i, at -> drawPoints(at, PointMode.Points, PebbleShades[i], u * (0.11f + 0.02f * i), StrokeCap.Round) }
  blades.forEachIndexed { i, at -> drawPoints(at, PointMode.Lines, TuftShades[i], u * 0.045f) }
}
