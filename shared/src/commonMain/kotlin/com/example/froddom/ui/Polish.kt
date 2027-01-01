package com.example.froddom.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.froddom.domain.Rarity
import com.example.froddom.engine.Atmosphere
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Lair
import com.example.froddom.engine.MoteKind
import com.example.froddom.engine.SpriteFrame
import com.example.froddom.engine.SpritePose
import com.example.froddom.engine.StrikeArc
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.Zone
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.froddom.ui.theme.Palette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * Session 26: the world's procedural polish (contact shadows, ambient motes, lantern halos, strike arcs, loot pillars, the
 * portals). Every gradient here is ONE brush built in a 100-px unit space and placed with a transform: a
 * gradient built per shape per frame means a new shader per shape per frame, which is what costs time in the Wasm build.
 */
private const val UNIT = 100f

// ---------------------------------------------------------------- soft light and shadow

private val GlowBrushes = HashMap<Color, Brush>()

/** A radial falloff in [color] (opaque at the centre whatever its alpha), built once per colour. */
private fun glowBrush(color: Color): Brush {
  GlowBrushes[color]?.let { return it }
  if (GlowBrushes.size > 192) GlowBrushes.clear()
  return GlowBrushes.getOrPut(color) { Brush.radialGradient(listOf(color.copy(alpha = 1f), Color.Transparent), center = Offset.Zero, radius = UNIT) }
}

/** A soft round pool of light. */
internal fun DrawScope.drawGlow(c: Offset, radius: Float, color: Color, alpha: Float) = drawGlowOval(c, radius, radius, color, alpha)

/** A soft oval pool of light (a lamp's light lying on the ground). */
internal fun DrawScope.drawGlowOval(c: Offset, rx: Float, ry: Float, color: Color, alpha: Float, blend: BlendMode = BlendMode.SrcOver) =
  drawUnitCircle(glowBrush(color), c, rx, ry, alpha.coerceIn(0f, 1f), blend)

private fun DrawScope.drawUnitCircle(brush: Brush, c: Offset, rx: Float, ry: Float, alpha: Float, blend: BlendMode = BlendMode.SrcOver) {
  if (rx <= 0f || ry <= 0f || alpha <= 0f) return
  withTransform({
    translate(c.x, c.y)
    scale(rx / UNIT, ry / UNIT, pivot = Offset.Zero)
  }) { if (!Thrift.on || blend != BlendMode.SrcOver || !with(Thrift) { drawSpot(brush, UNIT, alpha) }) drawCircle(brush, UNIT, Offset.Zero, alpha = alpha, blendMode = blend) }
}

/** Session 85: a radial gradient to lay over the whole view with [drawVeil], built once: its [stops] are shares of whatever radius it is drawn at. */
internal fun veil(vararg stops: Pair<Float, Color>): Brush = Brush.radialGradient(*stops, center = Offset.Zero, radius = UNIT)

/** Covers the canvas with [veil], centred on [c] and [radius] px wide: the gradient itself is only ever moved and scaled, never rebuilt. */
internal fun DrawScope.drawVeil(veil: Brush, c: Offset, radius: Float) {
  val k = radius / UNIT
  withTransform({
    translate(c.x, c.y)
    scale(k, k, pivot = Offset.Zero)
  }) { drawRect(veil, Offset(-c.x / k, -c.y / k), Size(this@drawVeil.size.width / k, this@drawVeil.size.height / k)) }
}

private val Sepia = Color(0xFF1E1208)
private val ContactShadow = Brush.radialGradient(
  0f to Sepia.copy(alpha = 0.62f), 0.45f to Sepia.copy(alpha = 0.46f), 0.75f to Sepia.copy(alpha = 0.18f), 1f to Sepia.copy(alpha = 0f),
  center = Offset.Zero, radius = UNIT,
)

/** A soft dark-sepia contact shadow: densest under the feet, feathering out a little past [rx] × [ry]. */
internal fun DrawScope.shadow(c: Offset, rx: Float, ry: Float = rx * 0.45f, alpha: Float = 1f) =
  drawUnitCircle(ContactShadow, c, rx * 1.22f, ry * 1.22f, alpha)

// ---------------------------------------------------------------- atmosphere

private val FireflyGold = Color(0xFFFFD75E)
private val FireflyCore = Color(0xFFFFF6C8)
private val PollenTint = Color(0xFFFFF0B0)
private val SporeTint = Color(0xFF9FF0CE)
private val DustTint = Color(0xFFE6DCC6)
private val EmberTint = Color(0xFFFF9A3A)

/** Drifting fireflies and pollen outdoors, dust in the crypts, dust and sparks in the Coppermill (from [Atmosphere]). */
internal fun DrawScope.drawAtmosphere(g: GameEngine, cam: Camera) {
  val u = cam.unit
  val halfW = cam.width / u / 2f
  val halfH = cam.height / u / 2f
  val indoors = g.zone.underground
  Atmosphere.forEachMote(
    g.world.visionRealm?.takeIf { g.zone == Zone.STAR_VISION }?.let(Atmosphere::moodOf) ?: Atmosphere.moodOf(g.zone), cam.center.x - halfW, cam.center.y - halfH, cam.center.x + halfW, cam.center.y + halfH, g.time, thin = Thrift.on,
  ) { kind, x, y, glow ->
    // No dust hanging in solid rock.
    if (!indoors || !g.world.isSolidAt(Vec2(x, y))) {
      val p = Offset(cam.sx(x), cam.sy(y))
      when (kind) {
        MoteKind.FIREFLY -> {
          drawGlow(p, u * 0.42f, FireflyGold, 0.55f * glow)
          drawCircle(FireflyCore, u * 0.045f, p, alpha = glow)
        }
        MoteKind.POLLEN -> drawCircle(PollenTint, u * 0.035f, p, alpha = 0.6f * glow)
        MoteKind.DUST -> drawCircle(DustTint, u * 0.032f, p, alpha = 0.5f * glow)
        MoteKind.SPORE -> {
          drawGlow(p, u * 0.17f, SporeTint, 0.4f * glow)
          drawCircle(SporeTint, u * 0.028f, p, alpha = 0.7f * glow)
        }
        MoteKind.EMBER -> {
          drawGlow(p, u * 0.22f, EmberTint, 0.5f * glow)
          drawCircle(Color(0xFFFFD08A), u * 0.035f, p, alpha = glow)
        }
        // Session 99: the Vision Realms'.
        MoteKind.LEAF -> rotate((x * 37f + g.time * 50f) % 360f, pivot = p) {
          drawOval(if ((x.toInt() + y.toInt()) % 3 == 0) Color(0xFFD9B54A) else Color(0xFF86A84A), Offset(p.x - u * 0.09f, p.y - u * 0.035f), Size(u * 0.18f, u * 0.07f), alpha = 0.8f * glow)
        }
        MoteKind.SPRAY -> {
          drawGlow(p, u * 0.14f, Color(0xFFBFF2EC), 0.35f * glow)
          drawCircle(Color(0xFFEFFFFD), u * 0.026f, p, alpha = 0.8f * glow)
        }
        MoteKind.SUN_MOTE -> {
          drawGlow(p, u * 0.24f, Color(0xFFFFD070), 0.42f * glow)
          drawCircle(Color(0xFFFFF4CC), u * 0.03f, p, alpha = 0.9f * glow)
        }
        MoteKind.STAR_STREAK -> {
          for (k in 0..4) drawGlow(p + Offset(u * 0.055f * k, -u * 0.18f * k), u * (0.13f - 0.018f * k), if (k == 0) Color(0xFFF2F4FF) else Color(0xFFAE9CFF), (0.75f - 0.13f * k) * glow)
        }
      }
    }
  }
}

private val LampLight = Color(0xFFFFC25E)

/** Oakhaven's braziers (Session 32; lantern posts before): the flickering pool each throws on the ground (drawn under the bodies). */
internal fun DrawScope.drawLanternPools(lanterns: List<Vec2>, cam: Camera, time: Float) {
  val u = cam.unit
  for (l in lanterns) if (cam.visible(l)) {
    val f = Atmosphere.flicker(time, l.x * 1.7f + l.y)
    drawGlowOval(cam.s(l), u * 2.5f * f, u * 1.35f * f, LampLight, 0.34f * f)
  }
}

/** ... and the warm halo round each fire (drawn over the bodies, so folk walking past are lit by it). */
internal fun DrawScope.drawLanternHalos(lanterns: List<Vec2>, cam: Camera, time: Float) {
  val u = cam.unit
  for (l in lanterns) if (cam.visible(l)) {
    val f = Atmosphere.flicker(time, l.x * 1.7f + l.y)
    val lamp = cam.s(l) + Offset(0f, -u * 0.85f)
    drawGlow(lamp, u * 1.5f * f, LampLight, 0.26f * f)
    drawGlow(lamp, u * 0.55f, Color(0xFFFFE9B0), 0.4f * f)
  }
}

// ---------------------------------------------------------------- strikes

/**
 * A tapered sickle of light along the circle of radius [r] round [c], centred on [angle] (radians), [sweepDeg] long (up to
 * about 150°) and [thick] (a share of [r]) at its widest.
 */
internal fun DrawScope.drawCrescent(c: Offset, r: Float, angle: Float, sweepDeg: Float, thick: Float, color: Color, alpha: Float) {
  if (alpha <= 0f || sweepDeg <= 1f || r <= 0f) return
  val half = sweepDeg / 2f * PI.toFloat() / 180f
  val a0 = angle - half
  // The inner edge is a quadratic whose middle sits [thick] inside the rim, but never past the chord (a short arc with
  // its full thickness would bulge inward into a leaf shape).
  val depth = minOf(thick, 0.7f * (1f - cos(half)))
  val ctrl = r * (2f * (1f - depth) - cos(half))
  val path = Path().apply {
    arcTo(Rect(c.x - r, c.y - r, c.x + r, c.y + r), a0 * 180f / PI.toFloat(), sweepDeg, true)
    quadraticTo(c.x + cos(angle) * ctrl, c.y + sin(angle) * ctrl, c.x + cos(a0) * r, c.y + sin(a0) * r)
    close()
  }
  drawPath(path, color, alpha = alpha.coerceIn(0f, 1f))
}

/** The bite, claw or blade arc a melee creature leaves in front of itself as its blow lands on (or just misses) the hero. */
internal fun DrawScope.drawEnemySwing(e: Enemy, g: GameEngine, cam: Camera) {
  val fade = StrikeArc.fade(e.sinceAction, StrikeArc.SWING_TIME)
  if (fade <= 0f || e.type.ranged || g.heroDead || e.pos.dist(g.pos) > e.type.attackRange + 1.4f) return
  val u = cam.unit
  val sweep = StrikeArc.sweep(e.sinceAction, StrikeArc.SWING_TIME)
  val r = (e.type.radius + 0.55f) * u
  val c = cam.s(e.pos) + Offset(0f, -e.type.radius * u * 0.8f)
  drawCrescent(c, r, e.facing - 0.5f + 0.5f * sweep, 40f + 70f * sweep, 0.3f, Color(0xFFFF8A6A), 0.55f * fade)
  drawCrescent(c, r, e.facing - 0.5f + 0.5f * sweep, 30f + 60f * sweep, 0.14f, Color(0xFFFFF1E0), 0.9f * fade)
}

/** The hero's blow landing on [e]: a short arc across the struck side with flying flecks, gold and larger on a crit. */
internal fun DrawScope.drawImpact(e: Enemy, time: Float, cam: Camera) {
  val age = time - e.impactAt
  val fade = StrikeArc.fade(age, StrikeArc.IMPACT_TIME)
  if (fade <= 0f) return
  val u = cam.unit
  val p = StrikeArc.sweep(age, StrikeArc.IMPACT_TIME)
  val k = if (e.impactCrit) 1.45f else 1f
  val dir = Offset(cos(e.impactAngle), sin(e.impactAngle))
  val hit = cam.s(e.pos) + Offset(0f, -e.type.radius * u * 0.9f)
  val tint = if (e.impactCrit) Palette.Gold else Color(0xFFFFE9C0)
  drawCrescent(hit - dir * (u * 0.35f * k), u * 0.6f * k, e.impactAngle, 60f + 50f * p, 0.34f, tint, 0.85f * fade)
  if (e.impactCrit) drawGlow(hit, u * 0.9f, Palette.Gold, 0.5f * fade)
  for (i in -1..1) {
    val a = e.impactAngle + i * 0.6f
    val d = Offset(cos(a), sin(a))
    drawLine(Color.White, hit + d * (u * (0.25f + 0.35f * p) * k), hit + d * (u * (0.4f + 0.55f * p) * k), u * 0.05f * k * fade + 1f, StrokeCap.Round, alpha = fade)
  }
}

// ---------------------------------------------------------------- loot

/** How tall (tiles) a piece of gear's light pillar stands: none for Normal and Magic, tallest for Relics and Sets. */
internal fun lootPillarHeight(r: Rarity): Float = when (r) {
  Rarity.NORMAL, Rarity.MAGIC -> 0f
  Rarity.RARE -> 2.9f
  Rarity.RELIC, Rarity.SET -> 4.2f
}

private val PillarBrushes = HashMap<Color, Brush>()
private fun pillarBrush(color: Color): Brush = PillarBrushes.getOrPut(color) {
  Brush.verticalGradient(0f to color.copy(alpha = 0f), 0.55f to color.copy(alpha = 0.55f), 1f to color, startY = -UNIT, endY = 0f)
}

/** A pillar of rarity-coloured light that shoots up as the drop lands, then shimmers with motes rising through it. */
internal fun DrawScope.drawLootPillar(c: Offset, u: Float, color: Color, tiles: Float, age: Float, time: Float) {
  val grow = (age / 0.55f).coerceIn(0f, 1f).let { 1f - (1f - it) * (1f - it) * (1f - it) }
  val burst = (1f - age / 0.9f).coerceIn(0f, 1f)
  val h = u * tiles * grow
  if (h <= 1f) return
  val shimmer = 0.85f + 0.15f * sin(time * 2.6f)
  drawGlowOval(c, u * (0.75f + 0.6f * burst), u * (0.36f + 0.28f * burst), color, (0.5f + 0.3f * burst) * shimmer)
  val brush = pillarBrush(color)
  // Nested widths make a soft-edged beam without a second gradient.
  for (k in 0 until 3) {
    val half = u * (0.24f - 0.08f * k) * (1f + 0.8f * burst)
    withTransform({
      translate(c.x, c.y)
      scale(half / UNIT, h / UNIT, pivot = Offset.Zero)
    }) { drawRect(brush, Offset(-UNIT, -UNIT), Size(UNIT * 2f, UNIT), alpha = (0.28f + 0.12f * k + 0.15f * burst) * shimmer) }
  }
  for (k in 0 until 4) {
    val q = (time * 0.45f + k * 0.25f).let { it - kotlin.math.floor(it) }
    drawCircle(Color.White, u * 0.035f, c + Offset(sin(time * 1.6f + k * 1.9f) * u * 0.18f, -h * 0.85f * q), alpha = (1f - q) * 0.8f * grow)
  }
}

/** Session 55: how tall (tiles) a jackpot's pillar stands. */
internal const val CHASE_PILLAR = 7.5f
private val ChaseGold = Color(0xFFFFB42E)
private val ChaseCrimson = Color(0xFFCC0C18)

/**
 * Session 55: the golden-crimson pillar over a Starlight Exalt, a Crown-Rune or a Rift Crest: additive light only, wide and crimson at the edges, gold
 * at the heart, fading out toward its top, with motes streaming up it. It shoots up with a burst as the drop lands and then breathes.
 */
internal fun DrawScope.drawChasePillar(c: Offset, u: Float, age: Float, time: Float) {
  val grow = (age / 0.45f).coerceIn(0f, 1f).let { 1f - (1f - it) * (1f - it) * (1f - it) }
  val burst = (1f - age / 1.2f).coerceIn(0f, 1f)
  val h = u * CHASE_PILLAR * grow
  if (h <= 1f) return
  val breath = 0.88f + 0.12f * sin(time * 2.2f)
  drawGlowOval(c, u * (1.5f + 1.6f * burst), u * (0.7f + 0.75f * burst), ChaseCrimson, (0.75f + 0.25f * burst) * breath, BlendMode.Plus)
  drawGlowOval(c, u * (0.8f + 0.9f * burst), u * (0.38f + 0.4f * burst), ChaseGold, (0.8f + 0.2f * burst) * breath, BlendMode.Plus)
  // Tall lenses of light, each fading to nothing on every side: there is no edge anywhere, only a hotter heart.
  val wide = 1f + 0.6f * burst
  fun lens(half: Float, reach: Float, tint: Color, alpha: Float) =
    drawGlowOval(c - Offset(0f, h * reach * 0.46f), u * half * wide, h * reach * 0.54f, tint, alpha * breath, BlendMode.Plus)
  lens(1.15f, 1f, ChaseCrimson, 0.55f)
  lens(0.7f, 0.92f, ChaseCrimson, 0.5f)
  lens(0.5f, 0.85f, ChaseGold, 0.6f)
  lens(0.24f, 0.78f, ChaseGold, 0.8f + 0.2f * burst)
  for (k in 0 until 16) {
    val seed = (k * 0.618f) % 1f
    val q = (time * (0.22f + 0.16f * seed) + seed * 3f).let { it - kotlin.math.floor(it) }
    val at = c + Offset(sin(time * 1.3f + k * 2.4f) * u * (0.15f + 0.45f * seed), -h * 0.95f * q)
    val r = u * (0.1f + 0.08f * seed)
    drawGlowOval(at, r, r, if (k % 3 == 0) ChaseCrimson else ChaseGold, sin(q * 3.1416f) * grow, BlendMode.Plus)
  }
}

// ---------------------------------------------------------------- waystones and portals

private val RuneAzure = Color(0xFF5FD8FF)
private val RuneGold = Color(0xFFFFD27A)

/** Keeps only the bright paint (gold runes, the vortex), for an additive bloom. */
private val BloomFilter = ColorFilter.colorMatrix(
  ColorMatrix(
    floatArrayOf(
      1.9f, 0f, 0f, 0f, -230f,
      0f, 1.9f, 0f, 0f, -230f,
      0f, 0f, 1.9f, 0f, -230f,
      0f, 0f, 0f, 1f, 0f,
    ),
  ),
)

/** Each lair's own colour, washing the ground before its portal and the sparks inside it. */
private fun lairTint(l: Lair): Color = when (l) {
  Lair.ROOT_DEN -> Color(0xFF9BD14A)
  Lair.OSSUARY_SANCTUM -> Color(0xFFB07CFF)
  Lair.FOREMANS_WORKS -> Color(0xFFFF8A2A)
  Lair.INQUISITORS_COURT -> Color(0xFFFFE08A)
}

/** Azure and gold light breathing in turn behind a waystone or an open arch [h] px tall. */
internal fun DrawScope.drawRuneAura(mid: Offset, h: Float, time: Float) {
  val pulse = 0.5f + 0.5f * sin(time * 2.1f)
  drawGlow(mid, h * (0.62f + 0.04f * pulse), RuneAzure, 0.26f + 0.12f * pulse)
  drawGlow(mid + Offset(0f, -h * 0.12f), h * (0.74f - 0.04f * pulse), RuneGold, 0.30f - 0.12f * pulse)
}

private val EliteGold = Color(0xFFFFC94A)
private val EliteCrimson = Color(0xFFC0303A)

/**
 * Session 34: the ring a high-threat creature ([com.example.froddom.engine.Enemy.isElite]) stands in: crimson light on the
 * ground, a crimson rim and a fine gold one inside it with four gold glints going round.
 */
internal fun DrawScope.drawEliteRing(c: Offset, rx: Float, u: Float, time: Float) {
  val pulse = 0.5f + 0.5f * sin(time * 3f)
  val out = rx * (1f + 0.04f * pulse)
  val ry = out * RING_SQUASH
  drawGlowOval(c, out * 1.35f, ry * 1.35f, EliteCrimson, 0.5f + 0.15f * pulse)
  drawOval(EliteCrimson, Offset(c.x - out, c.y - ry), Size(out * 2f, ry * 2f), alpha = 0.85f, style = Stroke(u * 0.06f))
  val inner = out - u * 0.08f
  drawOval(EliteGold, Offset(c.x - inner, c.y - inner * RING_SQUASH), Size(inner * 2f, inner * 2f * RING_SQUASH), alpha = 0.6f + 0.3f * pulse, style = Stroke(u * 0.03f))
  for (k in 0 until 4) {
    val a = time * 0.9f + k * PI.toFloat() / 2f
    drawCircle(EliteGold, u * 0.055f, c + Offset(cos(a) * out, sin(a) * ry))
  }
}

private const val RING_SQUASH = 0.44f

/** Session 35: the Woodland Wanderers' colour: their ring, plates and bars, and the tag on the bases only they leave. */
internal val StarTeal = Color(0xFF74F2E4)
private val StarWhite = Color(0xFFF2FFFD)

/** A four-pointed star of half-width [r]. */
private fun DrawScope.drawSparkle(c: Offset, r: Float, color: Color, alpha: Float) {
  val w = r * 0.22f
  drawLine(color, c - Offset(0f, r), c + Offset(0f, r), w, StrokeCap.Round, alpha = alpha)
  drawLine(color, c - Offset(r * 0.7f, 0f), c + Offset(r * 0.7f, 0f), w, StrokeCap.Round, alpha = alpha)
}

/** Session 35: the faint ring of starlight a Woodland Wanderer stands in, with sparkles that kindle and fade about it. */
internal fun DrawScope.drawStarlightRing(c: Offset, rx: Float, u: Float, time: Float) {
  val pulse = 0.5f + 0.5f * sin(time * 1.8f)
  val ry = rx * RING_SQUASH
  drawGlowOval(c, rx * 1.5f, ry * 1.5f, StarTeal, 0.3f + 0.12f * pulse)
  drawOval(StarTeal, Offset(c.x - rx, c.y - ry), Size(rx * 2f, ry * 2f), alpha = 0.4f + 0.2f * pulse, style = Stroke(u * 0.035f))
  for (k in 0 until 6) {
    val q = (time * 0.35f + k * 0.37f).let { it - kotlin.math.floor(it) }
    val a = k * 2.4f + time * 0.25f
    val p = c + Offset(cos(a) * rx * 1.05f, sin(a) * ry * 1.05f - u * 0.9f * q)
    drawSparkle(p, u * 0.11f, StarWhite, sin(q * PI.toFloat()) * 0.9f)
  }
}

/** The starlight over a dropped Rare Base: three sparkles circling the top of its pillar. */
internal fun DrawScope.drawRareBaseSparkles(c: Offset, u: Float, time: Float) {
  for (k in 0 until 3) {
    val a = time * 1.4f + k * 2.1f
    drawSparkle(c + Offset(cos(a) * u * 0.5f, sin(a) * u * 0.2f - u * (0.55f + 0.2f * k)), u * 0.13f, StarWhite, 0.55f + 0.45f * sin(time * 3f + k * 2f))
  }
}

/** Sparks in [tint] spiralling into the middle of an ellipse [rx] by [ry]. */
private fun DrawScope.drawIndrawnSparks(mid: Offset, rx: Float, ry: Float, u: Float, time: Float, tint: Color) {
  for (k in 0 until 6) {
    val q = (time * 0.32f + k / 6f).let { it - kotlin.math.floor(it) }
    val a = time * 1.5f + k * 2.4f + q * 4f
    val p = mid + Offset(cos(a) * rx * (1f - q), sin(a) * ry * (1f - q))
    val fade = sin(q * PI.toFloat())
    drawGlow(p, u * 0.16f, tint, 0.7f * fade)
    drawCircle(Color.White, u * 0.03f, p, alpha = fade)
  }
}

/**
 * Session 26: the carved stone arch of the permanent lair portals: the way into [lair] ([big]) and the Return Portal in its
 * antechamber. Open, its runes pulse gold round an azure vortex, and the lair's own colour washes the ground and the
 * sparks; shut, it is an empty arch. Returns false until the sprite has
 * loaded, so the caller draws its vector art.
 */
internal fun DrawScope.drawStonePortal(c: Offset, u: Float, time: Float, lair: Lair, open: Boolean, big: Boolean): Boolean {
  val id = SpriteId.STONE_PORTAL
  if (!SpriteBank.has(id)) return false
  val size = if (big) 1f else 0.88f
  val h = id.heightTiles * size * u
  // The arch's opening, measured on the sheet as shares of its height above the footing.
  val mid = c + Offset(h * 0.015f, -h * 0.445f)
  val rx = h * 0.175f
  val ry = h * 0.345f
  val frame = SpriteFrame(SpritePose.IDLE, facingRight = true)
  shadow(c, h * 0.46f, h * 0.11f)
  if (open) {
    val pulse = 0.5f + 0.5f * sin(time * 2.1f)
    val tint = lairTint(lair)
    drawRuneAura(mid, h, time)
    drawGlowOval(c + Offset(0f, h * 0.02f), h * 0.5f, h * 0.15f, tint, 0.5f + 0.15f * pulse)
    drawSprite(id, frame, c, u, size)
    drawSprite(id, frame, c, u, size, alpha = 0.18f + 0.42f * pulse, colorFilter = BloomFilter, blendMode = BlendMode.Plus)
    drawIndrawnSparks(mid, rx, ry, u, time, tint)
    return true
  }
  // Session 27: shut, it is the bare arch: no vortex, no bars.
  drawSprite(SpriteId.WAYSTONE_ARCH_EMPTY, frame, c, u, size)
  return true
}

/**
 * Session 26: the smaller, freestanding vortex of every temporary portal: the Golden Town Portal a slain boss leaves, and a
 * Rift's ways out. It hovers and swells gently over its shadow, in a halo of [tint]. Returns false until it has loaded.
 */
internal fun DrawScope.drawVortexPortal(c: Offset, u: Float, time: Float, tint: Color): Boolean {
  val id = SpriteId.TOWN_PORTAL
  if (!SpriteBank.has(id)) return false
  val h = id.heightTiles * u
  val pulse = 0.5f + 0.5f * sin(time * 2.6f)
  val feet = c + Offset(0f, -u * (0.14f + 0.05f * sin(time * 1.7f)))
  val mid = feet + Offset(0f, -h * 0.5f)
  shadow(c, h * 0.3f, h * 0.09f, alpha = 0.85f)
  drawGlowOval(c, h * 0.45f, h * 0.14f, tint, 0.5f + 0.15f * pulse)
  drawGlow(mid, h * (0.8f + 0.05f * pulse), tint, 0.45f + 0.12f * pulse)
  // Swells one way as it narrows the other, like a held breath.
  val frame = SpriteFrame(SpritePose.IDLE, facingRight = true, scaleX = 1f + 0.03f * sin(time * 2.6f), scaleY = 1f - 0.02f * sin(time * 2.6f))
  drawSprite(id, frame, feet, u)
  drawSprite(id, frame, feet, u, alpha = 0.12f + 0.3f * pulse, colorFilter = BloomFilter, blendMode = BlendMode.Plus)
  drawIndrawnSparks(mid, h * 0.3f, h * 0.44f, u, time, tint)
  return true
}

/** The frame the hero's sprite shows right now (read-only, for the web edition's `window.froddom.state()`). */
fun heroPose(g: GameEngine): SpritePose = com.example.froddom.engine.SpriteAnimation.pose(heroMotion(g))
