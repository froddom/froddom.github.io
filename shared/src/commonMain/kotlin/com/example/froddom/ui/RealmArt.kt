package com.example.froddom.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.froddom.domain.VisionRealm
import com.example.froddom.engine.ApexFight
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hazard
import com.example.froddom.engine.HazardKind
import com.example.froddom.engine.Projectile
import com.example.froddom.engine.SpriteFrame
import com.example.froddom.engine.SpritePose
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.VisionGuardianFight
import com.example.froddom.engine.WaystonePad
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/*
 * Session 99: the six Vision Realms: their colours, the Astral Waystone Pads, and their Guardians' attacks. Light and sprites only (the permanent art rule).
 */

/** A realm's own colour, on the chart, its badge and its creatures' bolts. */
internal fun realmColor(r: VisionRealm): Color = when (r) {
  VisionRealm.WHISPERING_GLADE -> Color(0xFFA8D860)
  VisionRealm.TIDEWORN_COAST -> Color(0xFF6FE0D8)
  VisionRealm.SUNKEN_ROOT_VAULT -> Color(0xFF8C9CFF)
  VisionRealm.CLOCKWORK_BELFRY -> Color(0xFFFFA858)
  VisionRealm.SUNSTONE_SPIRE -> Color(0xFFFFD75E)
  VisionRealm.STARFALL_SANCTUM -> Color(0xFFC48CFF)
}

internal fun guardianGlow(t: EnemyType): Color = when (t) {
  EnemyType.BRAMBLEHEART -> Color(0xFF9BE04A)
  EnemyType.THALASSOR -> Color(0xFF5FE8DC)
  EnemyType.MYCELIA -> Color(0xFF7FA8FF)
  EnemyType.VESPER_IX -> Color(0xFFFF9A3A)
  EnemyType.PYRRHUS -> Color(0xFFFFC53D)
  EnemyType.AETHERION -> Color(0xFFFFD98A)
  else -> Color(0xFFA45CFF)
}

private val PadLights = listOf(Color(0xFF7FD8FF), Color(0xFFFFD36B), Color(0xFFC79BFF), Color(0xFF8FF0A8))

/** Both pads of a pair are one colour. */
internal fun padColor(link: String): Color = PadLights[((link.lastOrNull()?.code ?: 0) - 'A'.code).mod(PadLights.size)]

/** An Astral Waystone Pad: rings of light let into the floor, runes going round between them, and motes rising while the hero is near. */
internal fun DrawScope.drawWaystonePad(p: WaystonePad, cam: Camera, time: Float, hero: Vec2) {
  val u = cam.unit
  val c = cam.s(p.at)
  val hue = padColor(p.link)
  val near = (1f - (p.at.dist(hero) - 1f) / 3.5f).coerceIn(0f, 1f)
  val pulse = 0.85f + 0.15f * sin(time * 2.2f + p.at.x)
  val r = u * 1.05f
  drawCircle(Color(0xFF0C1026), r, c, alpha = 0.45f)
  drawGlow(c, r * 2.3f, hue, (0.75f + 0.25f * near) * pulse)
  drawGlow(c, r * 1.25f, hue, 0.8f * pulse)
  drawCircle(hue, r, c, alpha = 0.85f * pulse, style = Stroke(u * 0.09f))
  drawCircle(Color.White, r, c, alpha = 0.7f * pulse, style = Stroke(u * 0.03f))
  drawCircle(hue, r * 0.62f, c, alpha = 0.6f * pulse, style = Stroke(u * 0.035f))
  // Runes: twelve small strokes of light, one ring turning against the other's four points.
  for (i in 0 until 12) {
    val a = time * 0.35f + i * PI.toFloat() / 6f
    val d = Offset(cos(a), sin(a))
    val side = Offset(-d.y, d.x)
    val at = c + d * (r * 0.81f)
    val tall = u * (if (i % 3 == 0) 0.11f else 0.07f)
    drawLine(Color.White, at - d * tall, at + d * tall, u * 0.035f, StrokeCap.Round, alpha = 0.75f * pulse)
    if (i % 2 == 0) drawLine(hue, at, at + side * (tall * 0.9f), u * 0.03f, StrokeCap.Round, alpha = 0.85f)
  }
  for (i in 0 until 4) {
    val a = -time * 0.5f + i * PI.toFloat() / 2f
    drawGlow(c + Offset(cos(a), sin(a)) * (r * 0.62f), u * 0.17f, Color.White, 0.8f * pulse)
  }
  drawGlow(c, r * 0.6f, Color.White, (0.55f + 0.4f * near) * pulse)
  for (i in 0 until 6) {
    val q = (time * 0.4f + i * 0.167f).let { it - floor(it) }
    val a = i * 2.4f
    drawGlow(c + Offset(cos(a) * r * 0.7f, sin(a) * r * 0.5f - u * (0.4f + 1.1f * near) * q), u * 0.1f, hue, (0.35f + 0.5f * near) * sin(q * PI.toFloat()))
  }
}

private fun faded(h: Hazard): Float = if (h.age < h.fuse) 1f else (h.timeLeft / GameEngine.BLOOM_AFTER).coerceIn(0f, 1f)

/** The ground a burst will strike: red under a hue of its own, as under every blow to come, with a ring closing in on the moment. */
private fun DrawScope.warn(c: Offset, r: Float, u: Float, p: Float, hue: Color, fade: Float) {
  drawCircle(Color(0xFFE0302A), r, c, alpha = (0.14f + 0.22f * p) * fade)
  drawGlow(c, r, hue, (0.15f + 0.3f * p) * fade)
  drawCircle(Color(0xFFFF6A4A), r, c, alpha = fade, style = Stroke(u * 0.055f))
  if (p < 1f) drawCircle(hue, r * (1f - p).coerceAtLeast(0.05f), c, alpha = 0.7f * fade, style = Stroke(u * 0.035f))
}

internal fun DrawScope.drawRealmHazard(h: Hazard, cam: Camera, time: Float) {
  val u = cam.unit
  val c = cam.s(h.pos)
  val r = h.radius * u
  val p = (h.age / h.fuse).coerceIn(0f, 1f)
  val fade = faded(h)
  val out = 1f - fade
  val gone = h.age >= h.fuse
  when (h.kind) {
    HazardKind.BRIAR_BURST -> {
      warn(c, r, u, p, Color(0xFF8FD04A), fade)
      // A tangle of briar shouldering up out of the ground.
      val up = if (gone) 1f else (p - 0.6f).coerceAtLeast(0f) * 0.9f
      if (up > 0f) drawSprite(SpriteId.HEDGE_BUSH, SpriteFrame(SpritePose.IDLE, facingRight = h.pos.x.toInt() % 2 == 0), c + Offset(0f, r * 0.45f), u, 0.35f + 0.6f * up, alpha = fade)
      if (gone) for (i in 0 until 7) (i * 0.9f + h.pos.x).let { a -> drawGlow(c + Offset(cos(a), sin(a) * 0.7f) * (r * (0.5f + 0.7f * out)), u * 0.14f, Color(0xFFD8F08A), 0.8f * fade) }
    }
    HazardKind.BRINE_SPOUT -> {
      warn(c, r, u, p, Color(0xFF5FD8D8), fade)
      if (!gone) for (i in 0 until 8) (time * 1.3f + i * 0.125f).let { it - floor(it) }.let { q ->
        drawCircle(Color(0xFFD8FFFA), u * 0.05f * (1f + q), c + Offset(cos(i * 2.4f), sin(i * 2.4f) * 0.7f) * (r * 0.7f * (1f - q * 0.6f)), alpha = 0.7f * p * (1f - q))
      } else {
        val tall = u * 3.4f * sin((0.35f + 0.65f * out) * PI.toFloat()).coerceAtLeast(0f)
        for (k in 0..7) drawGlowOval(c - Offset(0f, tall * k / 7f), r * (0.75f - 0.05f * k), u * 0.55f, if (k % 2 == 0) Color(0xFF8FF0EA) else Color(0xFFE8FFFC), 0.75f * fade)
        for (i in 0 until 10) (i * 0.63f).let { a -> drawGlow(c + Offset(cos(a) * r * (0.6f + out), sin(a) * r * 0.6f - tall * 0.6f * (1f - out)), u * 0.16f, Color(0xFFE8FFFC), 0.9f * fade) }
      }
    }
    HazardKind.WIND_MINE -> {
      warn(c, r, u, p, Color(0xFFFFB04A), fade)
      if (!gone) {
        // It drops in, and ticks: faster as it runs down.
        val drop = (1f - h.age / 0.3f).coerceIn(0f, 1f)
        val tick = 0.5f + 0.5f * sin(h.age * (5f + 16f * p))
        drawGlow(c - Offset(0f, u * 0.15f), u * (0.45f + 0.25f * tick), Color(0xFFFF7A2A), 0.4f + 0.5f * tick * p)
        drawSprite(SpriteId.DWARVEN_SAWBLADE, SpriteFrame(SpritePose.IDLE, facingRight = true, tiltDeg = h.age * (60f + 240f * p)), c + Offset(0f, u * 0.3f - u * 5f * drop * drop), u, 0.62f)
      } else burst(c, r, u, out, fade, Color(0xFFFF8A2A), Color(0xFFFFE2A0))
    }
    HazardKind.SUN_PILLAR -> {
      warn(c, r, u, p, Color(0xFFFFC53D), fade)
      val power = if (gone) fade else p * p * 0.35f
      val wide = r * (if (gone) 0.95f else 0.3f + 0.25f * p)
      for (k in 0..9) drawGlowOval(c - Offset(0f, u * 0.62f * k), wide, u * 0.75f, if (k % 2 == 0) Color(0xFFFFD36B) else Color(0xFFFFF4CC), power * (0.75f - 0.05f * k), BlendMode.SrcOver)
      if (gone) burst(c, r, u, out, fade * 0.8f, Color(0xFFFFB03A), Color(0xFFFFF6D8))
    }
    HazardKind.SPORE_CLOUD -> {
      val landed = h.age - VisionGuardianFight.CLOUD_FUSE
      if (landed < 0f) {
        val q = (h.age / VisionGuardianFight.CLOUD_FUSE).coerceIn(0f, 1f)
        warn(c, r, u, q, Color(0xFF7FE8E0), 1f)
        val high = u * (5.5f * (1f - q) * (1f - q) + 2.5f * (1f - q))
        for (k in 0..3) drawGlow(c - Offset(-u * 0.12f * k, high + u * 0.22f * k), u * (0.42f - 0.07f * k), if (k == 0) Color(0xFFD8FFFA) else Color(0xFF7FA8FF), 0.85f - 0.18f * k)
      } else {
        val a = (h.timeLeft / 0.8f).coerceIn(0f, 1f) * (landed / 0.2f).coerceIn(0f, 1f)
        drawGlow(c, r * 1.2f, Color(0xFF6A78E8), 0.5f * a)
        drawCircle(Color(0xFFFF6A4A), r, c, alpha = 0.35f * a, style = Stroke(u * 0.04f))
        for (i in 0 until 9) {
          val w = i * 0.7f + time * 0.5f * (if (i % 2 == 0) 1f else -1f)
          val d = r * (0.25f + 0.55f * ((i * 37) % 10) / 10f)
          drawGlow(c + Offset(cos(w) * d, sin(w) * d * 0.75f), r * 0.42f, if (i % 3 == 0) Color(0xFF7FF0DC) else Color(0xFF8C86F0), 0.3f * a)
          drawCircle(Color(0xFFC8FFF4), u * 0.045f, c + Offset(cos(w * 1.3f) * d, sin(w * 1.3f) * d * 0.7f - u * 0.15f * sin(time * 2f + i)), alpha = 0.7f * a)
        }
      }
    }
    HazardKind.BRASS_BEAM -> drawBrassBeam(h, cam, fade)
    HazardKind.PRISM_BEAM -> drawPrismBeam(h, cam, fade)
    HazardKind.ECLIPSE_RING -> drawEclipseRing(h, cam, time, fade)
    HazardKind.CROWN_PILLAR -> {
      warn(c, r, u, p, Color(0xFFFFE08A), fade)
      // A falling point of light, then the pillar it leaves standing for a moment.
      if (!gone) drawGlow(c - Offset(0f, u * 7f * (1f - p)), u * (0.3f + 0.35f * p), Color(0xFFFFF4D0), 0.35f + 0.6f * p)
      else for (k in 0..9) drawGlowOval(c - Offset(0f, u * 0.6f * k), r * (0.9f - 0.04f * k), u * 0.72f, Prism[k % Prism.size], fade * (0.8f - 0.05f * k))
      if (gone) burst(c, r, u, out, fade * 0.85f, Color(0xFFFFC85A), Color(0xFFFFFAE6))
    }
    else -> drawFallingStar(h, cam)
  }
}

private fun DrawScope.burst(c: Offset, r: Float, u: Float, out: Float, fade: Float, hue: Color, core: Color) {
  drawGlow(c, r * (1f + 0.35f * out), hue, 0.85f * fade)
  drawGlow(c, r * 0.65f, core, fade)
  for (i in 0 until 12) (i * PI.toFloat() / 6f + c.x * 0.01f).let { a -> drawGlow(c + Offset(cos(a), sin(a) * 0.85f) * (r * (0.35f + 0.75f * out)), u * 0.2f, core, 0.85f * fade) }
}

/** The Brass Beam going round: furnace light from the automaton's chest, brightest down its middle, embers coming off it, what it has just left still glowing. */
private fun DrawScope.drawBrassBeam(h: Hazard, cam: Camera, fade: Float) {
  val u = cam.unit
  val c = cam.s(h.pos)
  val now = h.age.coerceAtMost(h.fuse)
  for (trail in 4 downTo 0) {
    val at = now - trail * 0.06f
    if (at < 0f) continue
    val a = VisionGuardianFight.beam(h.angle, h.way, at)
    val way = Offset(cos(a), sin(a))
    val power = fade * (if (trail == 0) 1f else 0.3f - 0.05f * trail)
    val n = if (trail == 0) 28 else 12
    for (k in 1..n) {
      val p = c + way * (h.radius * u * k / n)
      drawGlow(p, u * 0.85f, Color(0xFFFF7A2A), 0.55f * power)
      if (trail == 0) {
        drawGlow(p, u * 0.45f, Color(0xFFFFF0C0), 0.9f * power)
        if (k % 3 == 0) drawGlow(p + Offset(-way.y, way.x) * (u * 0.55f * sin(h.age * 15f + k)), u * 0.17f, Color(0xFFFFC46A), 0.85f * power)
      }
    }
  }
  val tip = VisionGuardianFight.beam(h.angle, h.way, now)
  drawGlow(c + Offset(cos(tip), sin(tip)) * (h.radius * u), u * 1.1f, Color(0xFFFFD890), 0.6f * fade)
}

/** Session 103: what starlight falls apart into: pale tints, nearer white than any one colour. */
private val Prism = listOf(Color(0xFFFFE08A), Color(0xFFFFB8A0), Color(0xFFE0B0FF), Color(0xFFA8D0FF), Color(0xFFB8F4D8))

/** The Prismatic Star-Beam going round: a white heart as wide as it strikes, its colours fanned out behind it, and the edge it moves towards the brightest. */
private fun DrawScope.drawPrismBeam(h: Hazard, cam: Camera, fade: Float) {
  val u = cam.unit
  val c = cam.s(h.pos)
  val now = h.age.coerceAtMost(h.fuse)
  for (trail in Prism.size downTo 0) {
    val at = now - trail * 0.07f
    if (at < 0f) continue
    val a = ApexFight.beam(h.angle, h.way, at, h.fuse)
    val way = Offset(cos(a), sin(a))
    val power = fade * (if (trail == 0) 1f else 0.42f - 0.05f * trail)
    val n = if (trail == 0) 28 else 13
    for (k in 1..n) {
      val p = c + way * (h.radius * u * k / n)
      drawGlow(p, u * (if (trail == 0) 1.15f else 0.95f), if (trail == 0) Color(0xFFFFD070) else Prism[trail - 1], 0.6f * power)
      if (trail == 0) {
        drawGlow(p, u * 0.62f, Color(0xFFFFFBEA), 0.95f * power)
        if (k % 3 == 0) drawGlow(p + Offset(-way.y, way.x) * (u * 0.7f * sin(h.age * 13f + k)), u * 0.18f, Prism[k / 3 % Prism.size], 0.9f * power)
      }
    }
  }
  val tip = ApexFight.beam(h.angle, h.way, now, h.fuse)
  drawGlow(c + Offset(cos(tip), sin(tip)) * (h.radius * u), u * 1.4f, Color(0xFFFFF2C8), 0.65f * fade)
  drawGlow(c, u * 1.5f, Color(0xFFFFF2C8), 0.7f * fade)
}

/** The Astral Nova running out: a band of light over a dark one, sparks at its front, and both safe places ringed in green from the first moment. */
private fun DrawScope.drawEclipseRing(h: Hazard, cam: Camera, time: Float, fade: Float) {
  val u = cam.unit
  val c = cam.s(h.pos)
  val front = ApexFight.front(h.age) * u
  val wide = ApexFight.NOVA_BAND * u
  for (safe in listOf(ApexFight.NOVA_INNER, ApexFight.NOVA_OUTER)) drawCircle(Color(0xFFBFF0C8), safe * u, c, alpha = 0.75f * fade, style = Stroke(u * 0.06f))
  drawCircle(Color(0xFF2A1240), front, c, alpha = 0.55f * fade, style = Stroke(wide * 1.5f))
  drawCircle(Color(0xFFFFC85A), front, c, alpha = 0.6f * fade, style = Stroke(wide))
  drawCircle(Color(0xFFFFF6DC), front, c, alpha = 0.95f * fade, style = Stroke(wide * 0.32f))
  for (i in 0 until 26) {
    val a = i * 2f * PI.toFloat() / 26f + time * 0.4f
    drawGlow(c + Offset(cos(a), sin(a)) * (front + u * 0.22f * sin(i * 2.7f + time * 9f)), u * 0.42f, Prism[i % Prism.size], 0.85f * fade)
  }
}

/** One lane of the Tidal Lash: a wave running out along it, foam at its head. */
internal fun DrawScope.drawTidalLash(c: Offset, angle: Float, length: Float, u: Float, p: Float, fade: Float) {
  val way = Offset(cos(angle), sin(angle))
  val side = Offset(-way.y, way.x)
  val head = (p * 2.4f).coerceAtMost(1f)
  val n = 18
  for (k in 1..n) {
    val q = k / n.toFloat()
    if (q > head) break
    val near = 1f - (head - q)
    val at = c + way * (length * q)
    drawGlowOval(at, u * 0.85f, u * 0.7f, Color(0xFF3FB8BC), 0.6f * fade)
    drawGlow(at + side * (u * 0.35f * sin(k * 1.7f + p * 9f)), u * 0.4f, Color(0xFFDFFFFA), 0.75f * fade * near)
  }
  drawGlow(c + way * (length * head), u * 0.9f, Color(0xFFEFFFFC), 0.8f * fade)
}

/** One of Brambleheart's thorns: a green streak behind a pale point. */
internal fun DrawScope.drawBriarThorn(c: Offset, vel: Vec2, u: Float) {
  val back = Offset(vel.x, vel.y) / vel.length
  for (k in 1..5) drawGlow(c - back * (u * 0.13f * k), u * (0.24f - 0.03f * k), Color(0xFF6FB03A), 0.7f - 0.11f * k)
  drawLine(Color(0xFF3A2614), c - back * (u * 0.3f), c + back * (u * 0.18f), u * 0.1f, StrokeCap.Round)
  drawLine(Color(0xFFD8F0A0), c - back * (u * 0.1f), c + back * (u * 0.2f), u * 0.05f, StrokeCap.Round)
}

/** What a realm's creatures throw: a mote of their own realm's light with a tail. */
internal fun DrawScope.drawRealmBolt(p: Projectile, c: Offset, u: Float, time: Float) {
  val hue = when (p.source?.type) {
    EnemyType.THORN_SPRITE -> Color(0xFF9BE04A)
    EnemyType.SALT_WRAITH -> Color(0xFF6FE8E0)
    EnemyType.SPORE_WEAVER -> Color(0xFF8C9CFF)
    EnemyType.RUNE_AUTOMATON -> Color(0xFF6FD0FF)
    EnemyType.SUN_ACOLYTE -> Color(0xFFFFD04A)
    EnemyType.EMBER_DRAKE -> Color(0xFFFF7A2A)
    EnemyType.ZENITH_WEAVER -> Color(0xFFFFE08A)
    else -> Color(0xFFB478FF)
  }
  val back = Offset(p.vel.x, p.vel.y) / p.vel.length
  for (k in 1..5) drawGlow(c - back * (u * 0.15f * k), u * (0.34f - 0.045f * k), hue, 0.62f - 0.1f * k)
  drawGlow(c, u * (0.44f + 0.04f * sin(time * 14f)), hue, 0.85f)
  drawCircle(Color.White, u * 0.09f, c)
}
