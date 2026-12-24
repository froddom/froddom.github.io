package com.example.froddom.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.froddom.engine.AeliraPose
import com.example.froddom.engine.AstralCauseway
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hazard
import com.example.froddom.engine.MalakorFight
import com.example.froddom.engine.MalakorPose
import com.example.froddom.engine.SpriteFrame
import com.example.froddom.engine.SpritePose
import com.example.froddom.engine.StarfallSanctum
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/*
 * Session 69: Act IV's look. The Starfall Sanctum is built of the Spire's masonry in indigo (SpireArt's Starlit colours); here are its night, its Astral
 * Wells and Aelira's falling stars: all of it light, over sprites. Session 70: the Astral Causeway's Void Fissures, and Lord Malakor's rift and lightning.
 */

private val Upright = SpriteFrame(SpritePose.IDLE, facingRight = true)
private val Night = Color(0xFF0D1030)
private val Nebula = arrayOf(Color(0xFF3A2C86), Color(0xFF1F3C80), Color(0xFF55307E))
private val StarWhite = Color(0xFFF0F5FF)
private val StarBlue = Color(0xFF9CC4FF)
private val StarViolet = Color(0xFFA98BFF)
/** Moonlit stone: the Spire's pillars and arch, seen by starlight. */
internal val MoonlitStone = ColorFilter.tint(Color(0xFFA3AAE6), BlendMode.Modulate)

/** The night all round and under the terraces: slow nebulae, and stars in three depths. Laid down before the tiles. */
internal fun DrawScope.drawStarfallSky(cam: Camera, time: Float) {
  drawRect(Night)
  val u = cam.unit
  val w = size.width / u + 14f
  val h = size.height / u + 10f
  fun wrap(v: Float, m: Float) = (v % m + m) % m
  for (i in 0 until 9) {
    val x = wrap(i * 11.3f + time * 0.06f - cam.center.x * 0.3f, w) - 7f
    val y = wrap(i * 6.7f - cam.center.y * 0.3f, h) - 5f
    drawGlowOval(Offset(x * u, y * u), u * (5.5f + i % 3 * 1.6f), u * (2.4f + i % 2), Nebula[i % 3], 0.5f)
  }
  for (i in 0 until 110) {
    val depth = 0.2f + i % 3 * 0.12f
    val x = wrap(i * 7.919f - cam.center.x * depth, w) - 7f
    val y = wrap(i * 4.337f + i / 7 * 1.71f - cam.center.y * depth, h) - 5f
    val c = Offset(x * u, y * u)
    val wink = 0.6f + 0.4f * sin(time * (0.8f + i % 5 * 0.3f) + i)
    if (i % 9 == 0) drawGlow(c, u * 0.34f, if (i % 2 == 0) StarBlue else StarViolet, 0.5f * wink)
    drawCircle(StarWhite, u * (0.025f + i % 3 * 0.013f), c, alpha = wink)
  }
}

/** Motes of starlight sinking slowly through the air. */
internal fun DrawScope.drawStarfallAir(cam: Camera, time: Float) {
  val u = cam.unit
  for (i in 0 until 24) {
    val x = ((i * 7.31f + 0.5f * sin(time * 0.5f + i) - cam.center.x) % 34f + 34f) % 34f - 17f
    val y = ((i * 4.77f + time * (0.35f + i % 4 * 0.1f) - cam.center.y) % 16f + 16f) % 16f - 8f
    drawGlow(Offset(size.width / 2f + x * u, size.height / 2f + y * u), u * 0.13f, if (i % 3 == 0) StarViolet else StarBlue, 0.45f + 0.3f * sin(time * 1.7f + i * 1.9f))
  }
}

private val Silver = Color(0xFF8593CE)
private val SilverLight = Color(0xFFD8E2FF)

private val Orreries = StarfallSanctum.ORRERIES.map { (at, r) -> Vec2(World.STARFALL_X + at.x, at.y) to r } + AstralCauseway.ORRERIES.map { (at, r) -> Vec2(World.STAR_ROAD_X + at.x, at.y) to r }

/** The orreries let into the terraces, flush with the flags: rings of star-silver and the spheres that travel them. Ground: it lies under everything. */
internal fun DrawScope.drawOrreries(cam: Camera, time: Float) {
  val u = cam.unit
  for ((world, reach) in Orreries) {
    if (!cam.visible(world, reach + 1f)) continue
    val c = cam.s(world)
    val r = reach * u
    drawGlowOval(c, r * 0.3f, r * 0.28f, StarViolet, 0.32f + 0.05f * sin(time * 1.1f), BlendMode.Plus)
    drawCircle(SilverLight, r * 0.07f, c, alpha = 0.35f)
    floatArrayOf(0.26f, 0.47f, 0.72f, 1f).forEachIndexed { k, q ->
      drawCircle(Silver, r * q, c, alpha = 0.45f, style = Stroke(u * (if (k == 3) 0.14f else 0.07f)))
      drawCircle(SilverLight, r * q - u * 0.03f, c, alpha = 0.3f, style = Stroke(u * 0.025f))
      val a = time * 0.16f / (0.4f + q) + k * 2.2f
      val p = c + Offset(cos(a), sin(a)) * (r * q)
      drawGlow(p, u * (0.5f + 0.08f * k), StarBlue, 0.45f)
      drawCircle(SilverLight, u * (0.1f + 0.03f * k), p, alpha = 0.75f)
    }
  }
}

/** The Pulsing Astral Wells at rest: a pool of light in the floor, so that a hero knows where one is before it ever gathers. */
internal fun DrawScope.drawWells(g: GameEngine, cam: Camera) {
  val u = cam.unit
  for ((i, w) in StarfallSanctum.WELLS.withIndex()) {
    val at = g.world.starfall(w)
    if (!cam.visible(at, 3f)) continue
    val c = cam.s(at)
    val breath = 0.5f + 0.5f * sin(g.time * 1.4f + i)
    drawGlowOval(c, u * 1.25f, u * 1.05f, Night, 0.75f)
    drawGlowOval(c, u * 0.85f, u * 0.72f, StarViolet, 0.5f + 0.15f * breath)
    drawGlowOval(c, u * 0.4f, u * 0.34f, StarWhite, 0.45f + 0.2f * breath)
    for (k in 0 until 5) {
      val p = (g.time * 0.25f + k * 0.2f).let { it - floor(it) }
      drawGlow(c + Offset(u * 0.45f * sin(k * 2.4f + g.time * 0.6f), -u * 0.9f * p), u * 0.1f, StarBlue, 0.7f * (1f - p))
    }
  }
}

private fun fade(h: Hazard): Float = if (h.age < h.fuse) 1f else (h.timeLeft / GameEngine.BLOOM_AFTER).coerceIn(0f, 1f)

/** A well gathering: motes drawn in from the edge of its reach, then the burst. */
internal fun DrawScope.drawWellPulse(h: Hazard, cam: Camera) {
  val u = cam.unit
  val c = cam.s(h.pos)
  val r = h.radius * u
  val p = (h.age / h.fuse).coerceIn(0f, 1f)
  val fade = fade(h)
  drawCircle(StarViolet, r, c, alpha = (0.14f + 0.18f * p) * fade)
  drawGlow(c, r * (0.3f + 0.9f * p), if (h.age < h.fuse) StarViolet else StarWhite, (0.3f + 0.45f * p) * fade)
  drawCircle(Color(0xFFE3DAFF), r, c, alpha = 0.8f * fade, style = Stroke(u * 0.055f))
  for (i in 0 until 16) {
    val a = i * 0.393f + h.age * 0.8f
    drawGlow(c + Offset(cos(a), sin(a)) * (r * (1f - 0.8f * p)), u * 0.16f, StarBlue, 0.75f * fade)
  }
}

/** One of Aelira's stars: the ground it will strike reddens, as under any blow to come, while the light of it drops out of the dark. */
internal fun DrawScope.drawFallingStar(h: Hazard, cam: Camera) {
  val u = cam.unit
  val c = cam.s(h.pos)
  val r = h.radius * u
  val p = (h.age / h.fuse).coerceIn(0f, 1f)
  val fade = fade(h)
  drawCircle(Color(0xFFE0302A), r, c, alpha = (0.2f + 0.26f * p) * fade)
  drawCircle(Color(0xFFFF6A4A), r, c, alpha = fade, style = Stroke(u * 0.06f))
  if (h.age >= h.fuse) {
    val out = 1f - fade
    drawGlow(c, r * (1.1f + 0.5f * out), StarBlue, 0.85f * fade)
    drawGlow(c, r * 0.7f, StarWhite, fade)
    for (i in 0 until 12) {
      val a = i * PI.toFloat() / 6f + h.pos.x
      drawGlow(c + Offset(cos(a), sin(a) * 0.8f) * (r * (0.4f + 0.9f * out)), u * 0.18f, StarWhite, 0.9f * fade)
    }
    return
  }
  drawGlowOval(c, r * (0.25f + 0.6f * p), r * (0.2f + 0.5f * p), StarBlue, 0.25f + 0.4f * p)
  val drop = (1f - p) * (1f - p) * 5f + (1f - p) * 5f
  val star = c + Offset(u * 0.42f * drop, -u * drop)
  for (k in 1..9) drawGlow(star + Offset(u * 0.13f * k, -u * 0.31f * k), u * (0.5f - 0.04f * k), if (k < 4) StarBlue else StarViolet, (0.6f - 0.06f * k) * (p * 5f).coerceAtMost(1f))
  drawGlow(star, u * 0.6f, StarWhite, (p * 5f).coerceAtMost(1f))
}

/** A Stargazer's bolt: a mote of starlight with a violet tail. */
internal fun DrawScope.drawAstralBolt(c: Offset, vel: Vec2, u: Float) {
  val back = Offset(vel.x, vel.y) / vel.length
  for (k in 1..6) drawGlow(c - back * (u * 0.15f * k), u * (0.32f - 0.035f * k), StarViolet, 0.6f - 0.08f * k)
  drawGlow(c, u * 0.42f, StarBlue, 0.8f)
  drawCircle(StarWhite, u * 0.1f, c)
}

/** The arch at the dais's north wall: cold star-metal, until Quest XIII is told and the road beyond it kindles. */
internal fun DrawScope.drawStarRoad(c: Offset, u: Float, time: Float, open: Boolean) {
  shadow(c, u * 1.1f)
  val mouth = c - Offset(0f, u * 1.25f)
  drawGlowOval(mouth, u * 1.2f, u * 1.5f, Night, 0.9f)
  if (open) {
    drawGlowOval(mouth, u * 1.15f, u * 1.45f, StarViolet, 0.6f + 0.08f * sin(time * 1.6f))
    for (i in 0 until 14) {
      val p = (time * 0.3f + i * 0.071f).let { it - floor(it) }
      val a = i * 2.4f + p * 2.6f
      drawGlow(mouth + Offset(cos(a) * u * 0.75f, sin(a) * u * 1.05f) * (1f - p), u * (0.2f - 0.08f * p), if (i % 2 == 0) StarBlue else StarWhite, 0.85f * sin(p * PI.toFloat()))
    }
  }
  drawSprite(SpriteId.WAYSTONE_ARCH_EMPTY, Upright, c + Offset(0f, u * 0.2f), u, 1.4f, colorFilter = MoonlitStone)
  if (open) drawGlowOval(c, u * 2.2f, u * 0.9f, StarBlue, 0.35f, BlendMode.Plus)
}

/** Where the light sits in each of Aelira's poses (tiles from her feet as she faces right): the glaive's star, then the one in her hand or the halo. Set by eye from the sheet. */
private fun lights(pose: AeliraPose): List<Offset> = when (pose) {
  AeliraPose.IDLE -> listOf(Offset(-0.98f, -2.73f))
  AeliraPose.SWEEP -> listOf(Offset(1.53f, -1.71f))
  AeliraPose.CHANNEL -> listOf(Offset(0.53f, -2.95f), Offset(-1.17f, -2.6f))
  AeliraPose.AWAKENED -> listOf(Offset(0f, -2.3f), Offset(-0.35f, -2.94f))
}
private val AeliraLights = AeliraPose.entries.map(::lights)

internal fun DrawScope.drawAeliraLights(e: Enemy, pose: AeliraPose, k: Float, side: Float, feet: Offset, u: Float) {
  val power = (if (pose == AeliraPose.IDLE) 0.18f else 0.34f) + 0.05f * sin(e.animTime * 4f)
  for (at in AeliraLights[pose.ordinal]) drawGlowOval(feet + Offset(at.x * side, at.y) * u, u * 0.75f, u * 0.75f, StarBlue, power * k, BlendMode.Plus)
}

// ---- Session 70: the Astral Causeway ----

private val VoidDeep = Color(0xFF12061F)
private val VoidViolet = Color(0xFF9A4DFF)
private val VoidPale = Color(0xFFE9CCFF)

/** A crack through the road at rest: the dark showing along it, a thread of violet in its depth. Soft all along, so that it is a rent in the stone and no line on it. */
internal fun DrawScope.drawFissures(g: GameEngine, cam: Camera) {
  val u = cam.unit
  for ((i, f) in AstralCauseway.FISSURES.withIndex()) {
    val at = g.world.starRoad(f.at)
    if (!cam.visible(at, f.half + 2f)) continue
    val way = Offset(cos(f.angle), sin(f.angle))
    val side = Offset(-way.y, way.x)
    val c = cam.s(at)
    val steps = (f.half * 5f).toInt()
    val breath = 0.5f + 0.5f * sin(g.time * 1.3f + i)
    // It wanders a little, and thins to nothing at its ends.
    fun spot(k: Int) = c + (way * (k / steps.toFloat() * f.half) + side * (0.2f * sin(k * 0.9f + i * 2f) + 0.11f * sin(k * 2.3f + i))) * u
    fun girth(k: Int) = (1f - (k * k) / (steps * steps).toFloat()).coerceAtLeast(0.12f)
    for (k in -steps..steps) girth(k).let { w -> drawGlowOval(spot(k), u * (0.24f + 0.44f * w), u * (0.2f + 0.38f * w), VoidDeep, 0.85f) }
    for (k in -steps..steps) girth(k).let { w -> drawGlowOval(spot(k), u * (0.1f + 0.2f * w), u * (0.09f + 0.17f * w), VoidViolet, (0.34f + 0.16f * breath) * w) }
    for (k in 0 until 6) {
      val p = (g.time * 0.22f + k * 0.17f).let { it - floor(it) }
      drawGlow(spot(((k * 2 + 1) / 6f * steps).toInt() - steps) - Offset(0f, u * 0.9f * p), u * 0.1f, VoidPale, 0.6f * (1f - p))
    }
  }
}

/** The same crack about to open: its whole reach lit on the ground and filling, then the void leaping out along it. */
internal fun DrawScope.drawFissureBurst(h: Hazard, cam: Camera) {
  val u = cam.unit
  val (from, to) = AstralCauseway.ends(h.pos, h.angle, h.radius)
  val a = cam.s(from)
  val b = cam.s(to)
  val p = (h.age / h.fuse).coerceIn(0f, 1f)
  val fade = fade(h)
  val wide = AstralCauseway.FISSURE_WIDTH * 2f * u
  drawLine(VoidPale, a, b, wide + u * 0.1f, StrokeCap.Round, alpha = 0.3f * fade)
  drawLine(VoidViolet, a, b, wide, StrokeCap.Round, alpha = (0.2f + 0.16f * p) * fade)
  drawLine(VoidViolet, a, b, (wide * p).coerceAtLeast(1f), StrokeCap.Round, alpha = 0.32f * fade)
  val n = (h.radius * 2.4f).toInt()
  val burst = h.age >= h.fuse
  for (k in 0..n) {
    val c = a + (b - a) * (k / n.toFloat())
    if (burst) {
      val out = 1f - fade
      for (j in 0 until 4) drawGlow(c - Offset(u * 0.12f * sin(k * 2.1f + j), u * (0.2f + 0.45f * j) * (0.5f + out)), u * (0.62f - 0.1f * j), if (j == 0) VoidPale else VoidViolet, (0.8f - 0.15f * j) * fade)
    } else drawGlow(c - Offset(0f, u * 0.35f * p * (0.5f + 0.5f * sin(h.age * 9f + k * 1.7f))), u * (0.2f + 0.3f * p), VoidViolet, 0.25f + 0.45f * p)
  }
}

/** Malakor's rift: the ground it will burst over reddens, as under any blow to come; round it motes stream inward from as far as it drags, and it turns, dark at the heart. */
internal fun DrawScope.drawVoidRift(h: Hazard, cam: Camera) {
  val u = cam.unit
  val c = cam.s(h.pos)
  val r = h.radius * u
  val p = (h.age / h.fuse).coerceIn(0f, 1f)
  val fade = fade(h)
  drawCircle(Color(0xFFE0302A), r, c, alpha = (0.18f + 0.26f * p) * fade)
  drawCircle(Color(0xFFFF6A4A), r, c, alpha = fade, style = Stroke(u * 0.06f))
  if (h.age >= h.fuse) {
    val out = 1f - fade
    drawGlow(c, r * (1.1f + 0.5f * out), VoidViolet, 0.9f * fade)
    drawGlow(c, r * 0.7f, VoidPale, fade)
    for (i in 0 until 16) {
      val a = i * PI.toFloat() / 8f
      drawGlow(c + Offset(cos(a), sin(a) * 0.85f) * (r * (0.4f + 0.9f * out)), u * 0.22f, if (i % 2 == 0) VoidPale else VoidViolet, 0.9f * fade)
    }
    return
  }
  for (i in 0 until 40) {
    // From the edge of its reach to the heart, winding in.
    val q = (h.age * 0.55f + i * 0.0617f).let { it - floor(it) }
    val a = i * 2.4f + q * 3.2f
    drawGlow(c + Offset(cos(a), sin(a) * 0.9f) * (MalakorFight.RIFT_REACH * u * (1f - q)), u * (0.09f + 0.12f * q), if (i % 3 == 0) VoidPale else VoidViolet, 0.75f * sin(q * PI.toFloat()))
  }
  val open = (h.age * 4f).coerceAtMost(1f)
  drawGlowOval(c, r * 0.85f * open, r * 0.72f * open, VoidViolet, 0.6f)
  for (arm in 0 until 3) for (k in 0 until 14) {
    val q = k / 14f
    val a = arm * 2.094f + q * 3f - h.age * 5f
    drawGlow(c + Offset(cos(a), sin(a) * 0.85f) * (r * (0.2f + 0.6f * q) * open), u * (0.3f - 0.13f * q), if (k % 3 == 0) VoidPale else VoidViolet, 0.6f * (1f - 0.6f * q))
  }
  drawGlowOval(c, r * 0.42f * open, r * 0.36f * open, VoidDeep, 1f)
  drawGlowOval(c, r * 0.3f * open, r * 0.26f * open, VoidDeep, 1f)
}

/** One of his bolts: its ground reddens while the charge gathers overhead; then a shaft of violet light, soft from sky to stone. */
internal fun DrawScope.drawVoidBolt(h: Hazard, cam: Camera) {
  val u = cam.unit
  val c = cam.s(h.pos)
  val r = h.radius * u
  val p = (h.age / h.fuse).coerceIn(0f, 1f)
  val fade = fade(h)
  drawCircle(Color(0xFFE0302A), r, c, alpha = (0.2f + 0.26f * p) * fade)
  drawCircle(Color(0xFFFF6A4A), r, c, alpha = fade, style = Stroke(u * 0.055f))
  if (h.age >= h.fuse) {
    for (k in 0 until 16) {
      val up = Offset(u * 0.1f * sin(k * 1.9f + h.pos.x * 3f), -u * 0.45f * k)
      drawGlowOval(c + up, u * (0.62f - 0.018f * k), u * 0.62f, VoidViolet, 0.62f * fade)
      drawGlowOval(c + up, u * 0.24f, u * 0.5f, VoidPale, 0.9f * fade)
    }
    drawGlow(c, r * 1.15f, VoidViolet, 0.85f * fade)
    drawGlow(c, r * 0.6f, VoidPale, fade)
    return
  }
  drawGlowOval(c, r * (0.2f + 0.5f * p), r * (0.17f + 0.42f * p), VoidViolet, 0.2f + 0.4f * p)
  for (i in 0 until 8) {
    val a = i * 0.785f + h.age * 3f
    drawGlow(c + Offset(cos(a) * r * (1f - 0.7f * p), sin(a) * r * 0.8f * (1f - 0.7f * p) - u * 1.6f * p), u * 0.14f, if (i % 2 == 0) VoidPale else VoidViolet, 0.75f * p)
  }
}

/** Where the void shows in each of Malakor's poses, as [lights]: the crack in his cuirass, then his blade, the crescent behind it, or the rift over his hand. */
private fun voidLights(pose: MalakorPose): List<Offset> = when (pose) {
  MalakorPose.IDLE -> listOf(Offset(0.2f, -2.49f))
  MalakorPose.CLEAVE -> listOf(Offset(1.74f, -1.67f), Offset(0.49f, -0.54f))
  MalakorPose.CHANNEL -> listOf(Offset(0.99f, -3.08f), Offset(-0.25f, -2.27f))
  MalakorPose.SHATTERED -> listOf(Offset(0f, -2.22f), Offset(-1.72f, -3.23f))
}
private val MalakorLights = MalakorPose.entries.map(::voidLights)

internal fun DrawScope.drawMalakorLights(e: Enemy, pose: MalakorPose, k: Float, side: Float, feet: Offset, u: Float) {
  val power = (if (pose == MalakorPose.IDLE) 0.18f else 0.34f) + 0.05f * sin(e.animTime * 4f)
  for (at in MalakorLights[pose.ordinal]) drawGlowOval(feet + Offset(at.x * side, at.y) * u, u * 0.8f, u * 0.8f, VoidViolet, power * k, BlendMode.Plus)
}
