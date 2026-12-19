package com.example.froddom.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.example.froddom.engine.Breakable
import com.example.froddom.engine.BreakableKind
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
internal fun DrawScope.drawProp(id: SpriteId, c: Offset, u: Float, shadowRx: Float, sizeMul: Float = 1f, mirror: Boolean = false, alpha: Float = 1f) {
  shadow(c, shadowRx, alpha = alpha)
  drawSprite(id, if (mirror) Mirrored else Still, c, u, sizeMul, alpha = alpha)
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

/** A region's way out: the cobbled stair under its timber arch, its two lanterns flickering. It climbs to the right, or left when [mirror]ed. */
internal fun DrawScope.drawExitStairs(c: Offset, u: Float, time: Float, mirror: Boolean) {
  val side = if (mirror) -1f else 1f
  shadow(c, u * 1.5f, u * 0.6f)
  drawSprite(SpriteId.EXIT_STAIRS, if (mirror) Mirrored else Still, c, u)
  val f = 0.3f + 0.05f * sin(time * 8.3f)
  drawGlow(c + Offset(-u * 0.42f * side, -u * 1.55f), u * 0.6f, Color(0xFFFFC25E), f)
  drawGlow(c + Offset(u * 0.46f * side, -u * 1.02f), u * 0.6f, Color(0xFFFFC25E), f)
}

/** The gabled crypt doorway: a violet gloom inside while [open], blighted thorns across it while not. */
internal fun DrawScope.drawCryptEntrance(c: Offset, u: Float, time: Float, open: Boolean) {
  shadow(c, u * 1.9f, u * 0.7f)
  drawSprite(SpriteId.CRYPT_ENTRANCE, Still, c, u)
  val door = c + Offset(-u * 0.12f, -u * 1.12f)
  if (open) {
    drawGlow(door + Offset(u * 0.12f, 0f), u * 0.75f, Color(0xFF9B5ACF), 0.32f + 0.1f * sin(time * 2.5f))
    return
  }
  for (i in 0 until 4) {
    val y = door.y - u * 0.5f + i * u * 0.34f
    val lean = u * 0.14f * (if (i % 2 == 0) 1 else -1)
    val from = Offset(door.x - u * 0.5f, y + lean)
    val to = Offset(door.x + u * 0.5f, y - lean)
    drawLine(Palette.Ink, from, to, u * 0.17f, StrokeCap.Round)
    drawLine(Color(0xFF5A345A), from, to, u * 0.11f, StrokeCap.Round)
    for (k in 0..2) drawThornSpike(from + (to - from) * (0.2f + 0.3f * k), u * 0.24f, -PI.toFloat() / 2f + (k - 1) * 0.5f, Color(0xFF6A3A6A))
  }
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

/** Session 29: the Cursed Blight Totem: a leaning carved trunk, thorned, its three faces lit violet from within. */
internal fun DrawScope.drawBlightTotem(c: Offset, u: Float, time: Float, awake: Boolean) {
  val pulse = 0.5f + 0.5f * sin(time * (if (awake) 7f else 2.1f))
  shadow(c, u * 0.75f, u * 0.32f)
  drawGlowOval(c, u * 1.5f, u * 0.6f, Violet, 0.28f + 0.16f * pulse)
  for (i in 0 until 9) drawThornSpike(c + Offset(0f, -u * 0.05f), u * (0.75f + 0.12f * (i % 3)), -PI.toFloat() * (0.06f + 0.11f * i), Color(0xFF4A2A4E))
  val jitter = if (awake) sin(time * 41f) * u * 0.03f else 0f
  for (k in 0 until 3) {
    // Three stacked heads, each a touch narrower and off true.
    val w = u * (0.43f - 0.05f * k)
    val h = u * 0.66f
    val x = c.x + jitter + u * 0.05f * (if (k % 2 == 0) -1 else 1)
    val y = c.y - u * 0.02f - k * u * 0.6f
    val face = Path().apply {
      moveTo(x - w, y); lineTo(x - w * 1.1f, y - h * 0.55f); lineTo(x - w * 0.85f, y - h); lineTo(x + w * 0.85f, y - h)
      lineTo(x + w * 1.12f, y - h * 0.5f); lineTo(x + w, y); close()
    }
    drawPath(face, Color(listOf(0xFF5A3F35, 0xFF634539, 0xFF6C4C3E)[k]))
    val side = Path().apply { moveTo(x + w * 0.35f, y); lineTo(x + w * 0.4f, y - h); lineTo(x + w * 0.85f, y - h); lineTo(x + w * 1.12f, y - h * 0.5f); lineTo(x + w, y); close() }
    drawPath(side, Color(0x44200E1C))
    drawPath(face, Palette.Ink, style = Stroke(u * 0.055f, join = StrokeJoin.Round))
    val light = Color(0xFFD79BFF).copy(alpha = 0.65f + 0.35f * pulse)
    for (s in listOf(-1f, 1f)) drawLine(light, Offset(x + s * w * 0.62f, y - h * 0.74f), Offset(x + s * w * 0.2f, y - h * 0.58f), u * 0.085f, StrokeCap.Round)
    drawLine(light, Offset(x - w * 0.4f, y - h * 0.25f), Offset(x + w * 0.4f, y - h * 0.25f), u * 0.07f, StrokeCap.Round)
    drawLine(Palette.Ink, Offset(x, y - h * 0.52f), Offset(x, y - h * 0.38f), u * 0.05f, StrokeCap.Round)
  }
  for (s in listOf(-1f, 1f)) drawThornSpike(c + Offset(s * u * 0.18f + jitter, -u * 1.8f), u * 0.55f, -PI.toFloat() / 2f + s * 0.45f, Color(0xFF6A3A6A))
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
