package com.example.froddom.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.froddom.engine.ClockworkBelfry
import com.example.froddom.engine.GildedMews
import com.example.froddom.engine.SunstoneSummit
import com.example.froddom.engine.StarfallSanctum
import com.example.froddom.engine.AstralCauseway
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.BossPose
import com.example.froddom.engine.AeliraPose
import com.example.froddom.engine.AurelionPose
import com.example.froddom.engine.StarCrownObservatory
import com.example.froddom.engine.MalakorPose
import com.example.froddom.engine.SolariusPose
import com.example.froddom.engine.SpireGround
import com.example.froddom.engine.SpriteFrame
import com.example.froddom.engine.SpritePose
import com.example.froddom.engine.StandardHold
import com.example.froddom.engine.SunstoneApproach
import com.example.froddom.engine.TrackKind
import com.example.froddom.engine.BladeSwing
import com.example.froddom.engine.BladeView
import com.example.froddom.engine.TrackTrap
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Session 60: Act III's look, and the Smooth-Patrolling Track Traps of both Acts. The ground is masonry and light; everything that stands on it or moves is a
 * sprite (raw_sprites/act3_spire_enemies.png and act3_track_props.png).
 */

private val Upright = SpriteFrame(SpritePose.IDLE, facingRight = true)

/** The colours of a region's masonry: the Sunstone Spire's golden limestone and brass, or (Session 69) the Starfall Sanctum's indigo stone and star-silver. */
private class Stonework(
  val flagA: Color, val flagB: Color, val flagC: Color, val flagD: Color, val flagSeam: Color, val edge: Color, val flagLight: Color,
  val course: Array<Color>, val courseSeam: Color, val courseLight: Color, val coping: Color,
  val cliffStone: Array<Color>, val cliffSeam: Color, val cliffShade: Color,
  /** What lies far below the cliff, and what the cliff's foot fades into. */
  val haze: Color, val hazePale: Color, val wallShade: Color,
  // The walkways' metal.
  val brassA: Color, val brassB: Color, val brassSeam: Color, val brassDeep: Color, val brassLight: Color,
)

private val Sunlit = Stonework(
  Color(0xFFE0CC9C), Color(0xFFDAC493), Color(0xFFE5D3A6), Color(0xFFD5BD8B), Color(0xFFC0A873), Color(0xFFAE945F), Color(0x55FFF3CF),
  arrayOf(Color(0xFFBC9A5E), Color(0xFFB29056), Color(0xFFC3A267), Color(0xFFAC8A50)), Color(0xFF8A6C3E), Color(0x50FFE9B8), Color(0xFFE9D3A0),
  arrayOf(Color(0xFFA58753), Color(0xFF9C7F4F), Color(0xFFAE905B)), Color(0xFF7A6140), Color(0x66402C12),
  Color(0xFF9DB4BF), Color(0xFFB4C6CC), Color(0x3A4A3416),
  Color(0xFFB98C46), Color(0xFFAE8240), Color(0xFF5E421D), Color(0xFF7C5826), Color(0xFFE2BC72),
)
/** Session 69: midnight indigo under starlight. The flags stay light enough for a dark creature to stand out on. */
private val Starlit = Stonework(
  Color(0xFF55598F), Color(0xFF4F5387), Color(0xFF5C6098), Color(0xFF494D7F), Color(0xFF383B68), Color(0xFF2C2E57), Color(0x40C6D2FF),
  arrayOf(Color(0xFF3A3D70), Color(0xFF353868), Color(0xFF414478), Color(0xFF313461)), Color(0xFF20224A), Color(0x38B4C4FF), Color(0xFF8E9BD0),
  arrayOf(Color(0xFF2C2E5A), Color(0xFF282A52), Color(0xFF323464)), Color(0xFF191A3A), Color(0x66080920),
  Color(0xFF0D1030), Color(0xFF2B2466), Color(0x4A0A0B28),
  Color(0xFF6C78B4), Color(0xFF6570AA), Color(0xFF262A56), Color(0xFF3C4480), Color(0xFFBCCBF6),
)
/** Session 71: the Star-Crown Observatory: celestial marble, veined and banded with gold. Kept a middling blue-grey, so that both the dark garrison and the white Sovereign stand out on it. */
private val Marble = Stonework(
  Color(0xFF727B9E), Color(0xFF6B7598), Color(0xFF7A83A6), Color(0xFF656E92), Color(0xFF4E577D), Color(0xFF8A6C34), Color(0x66F2F5FF),
  arrayOf(Color(0xFF6B77A8), Color(0xFF65709F), Color(0xFF7480B1), Color(0xFF5F6A98)), Color(0xFF3F4877), Color(0x55E6ECFF), Color(0xFFE0B866),
  arrayOf(Color(0xFF555F90), Color(0xFF4E5887), Color(0xFF5E689A)), Color(0xFF2E3560), Color(0x66080920),
  Color(0xFF0D1030), Color(0xFF2B2466), Color(0x4A0E1030),
  Color(0xFFC99F52), Color(0xFFBD9448), Color(0xFF5E4720), Color(0xFF8A6A30), Color(0xFFF2D592),
)
private val SunGold = Color(0xFFFFC765)
private val StarBlue = Color(0xFF9CC4FF)
private val StarViolet = Color(0xFFA98BFF)

/** One tile of the citadel: flags, a wall's courses under its battlements, the cliff under a floor's edge, or the bright haze below. */
internal fun DrawScope.drawSpireTile(ix: Int, iy: Int, h: Int, tl: Offset, u: Float) {
  val mews = ix >= World.MEWS_X.toInt() - 1 // Session 79: Act III's, but built after Act IV
  val starfall = !mews && ix >= World.STARFALL_X.toInt() - 1 // Session 69
  val road = starfall && ix >= World.STAR_ROAD_X.toInt() - 1 // Session 70
  val crown = starfall && ix >= World.OBSERVATORY_X.toInt() - 1 // Session 71
  val pal = if (crown) Marble else if (starfall) Starlit else Sunlit
  val summit = !mews && !starfall && ix >= World.SUMMIT_X.toInt() - 1
  val belfry = !mews && !starfall && !summit && ix >= World.BELFRY_X.toInt() - 1
  val lx = ix - (if (mews) World.MEWS_X else if (crown) World.OBSERVATORY_X else if (road) World.STAR_ROAD_X else if (starfall) World.STARFALL_X else if (summit) World.SUMMIT_X else if (belfry) World.BELFRY_X else World.SPIRE_X).toInt()
  val ground = if (mews) GildedMews.ground else if (crown) StarCrownObservatory.ground else if (road) AstralCauseway.ground else if (starfall) StarfallSanctum.ground else if (summit) SunstoneSummit.ground else if (belfry) ClockworkBelfry.ground else SunstoneApproach.ground
  val sz = Size(u + 1f, u + 1f)
  when (ground.at(lx, iy)) {
    SpireGround.Kind.FLOOR -> {
      if ((belfry || summit || starfall || mews) && ground.onSpan(lx, iy)) {
        drawGearPlate(ground, pal, lx, iy, tl, u)
        return
      }
      drawRect(pal.flagSeam, tl, sz)
      // Broad square paving, two tiles to a slab, some of them cut in quarters: it must not read as the walls' coursed blocks.
      val bx = floorDiv2(lx)
      val by = floorDiv2(iy)
      val slab = ((bx * 73856093) xor (by * 19349663)).let { (it xor (it ushr 11)) and 0x7fffffff }
      val m = u * 0.025f
      val quartered = slab % 5 == 0
      val west = quartered || lx % 2 == 0
      val east = quartered || lx % 2 != 0
      val north = quartered || iy % 2 == 0
      val south = quartered || iy % 2 != 0
      val at = tl + Offset(if (west) m else 0f, if (north) m else 0f)
      val size = Size(u - (if (west) m else 0f) - (if (east) m else -1f), u - (if (north) m else 0f) - (if (south) m else -1f))
      val flag = when ((if (quartered) h ushr 3 else slab ushr 4) % 4) { 0 -> pal.flagA; 1 -> pal.flagB; 2 -> pal.flagC; else -> pal.flagD }
      drawRect(flag, at, size)
      if (north) drawRect(pal.flagLight, at, Size(size.width, u * 0.04f))
      if ((h ushr 5) % 6 == 0) drawCircle(pal.flagSeam, u * 0.035f, tl + Offset(u * 0.3f, u * 0.62f), alpha = 0.6f)
      if ((h ushr 9) % 9 == 0) drawLine(pal.flagSeam, tl + Offset(u * 0.62f, u * 0.2f), tl + Offset(u * 0.44f, u * 0.55f), u * 0.022f, alpha = 0.7f)
      if (summit) drawRect(SunGold, tl, sz, alpha = 0.1f) // Session 65: the top of the Spire stands in full sun
      // Session 61: a terrace's step: the riser under the upper flags' worn edge.
      if (belfry && ClockworkBelfry.isStep(lx, iy)) {
        drawRect(pal.coping, tl, Size(u + 1f, u * 0.12f))
        drawRect(pal.course[(lx * 3 + iy) and 3], tl + Offset(0f, u * 0.12f), Size(u + 1f, u * 0.26f))
        drawRect(pal.courseSeam, tl + Offset(0f, u * 0.38f), Size(u + 1f, u * 0.03f))
        if (lx % 2 == 0) drawRect(pal.courseSeam, tl + Offset(0f, u * 0.12f), Size(u * 0.03f, u * 0.26f))
        drawRect(pal.wallShade, tl + Offset(0f, u * 0.4f), Size(u + 1f, u * 0.22f))
      }
      // The wall's shade on the flags at its foot, and a coping where the floor ends over the drop.
      if (ground.wallRow(lx, iy - 1) == 1) {
        drawRect(pal.wallShade, tl, Size(u + 1f, u * 0.42f))
        drawRect(pal.wallShade, tl, Size(u + 1f, u * 0.18f))
      }
      fun open(x: Int, y: Int) = ground.at(x, y) != SpireGround.Kind.FLOOR
      if (open(lx, iy + 1)) {
        drawRect(pal.coping, tl + Offset(0f, u * 0.74f), Size(u + 1f, u * 0.27f))
        drawRect(pal.edge, tl + Offset(0f, u * 0.72f), Size(u + 1f, u * 0.035f))
      }
      if (open(lx, iy - 1) && ground.wallRow(lx, iy - 1) == 0) {
        drawRect(pal.coping, tl, Size(u + 1f, u * 0.22f))
        drawRect(pal.edge, tl + Offset(0f, u * 0.22f), Size(u + 1f, u * 0.035f))
      }
      if (open(lx - 1, iy)) {
        drawRect(pal.coping, tl, Size(u * 0.22f, u + 1f))
        drawRect(pal.edge, tl + Offset(u * 0.22f, 0f), Size(u * 0.03f, u + 1f))
      }
      if (open(lx + 1, iy)) {
        drawRect(pal.coping, tl + Offset(u * 0.78f, 0f), Size(u * 0.23f, u + 1f))
        drawRect(pal.edge, tl + Offset(u * 0.76f, 0f), Size(u * 0.03f, u + 1f))
      }
    }
    SpireGround.Kind.WALL -> {
      val row = ground.wallRow(lx, iy)
      if (row == SpireGround.WALL_ROWS) {
        // The battlements: merlons a tile wide with the haze between, on a course of their own.
        val merlon = lx % 2 == 0
        val top = if (merlon) 0.12f else 0.58f
        drawRect(pal.course[(lx * 5 + 1) % 4], tl + Offset(0f, u * top), Size(u + 1f, u * (1f - top) + 1f))
        drawRect(pal.coping, tl + Offset(0f, u * top), Size(u + 1f, u * 0.15f))
        drawRect(pal.courseSeam, tl + Offset(0f, u * (top + 0.15f)), Size(u + 1f, u * 0.03f))
        if (merlon) drawRect(pal.wallShade, tl + Offset(u * 0.86f, u * top), Size(u * 0.15f, u * 0.48f))
        return
      }
      // Two courses to a tile, every block its own shade, lit along its top edge.
      drawRect(pal.courseSeam, tl, sz)
      for (c in 0 until 2) {
        val course = iy * 2 + c
        val cut = if (course % 2 == 0) 0.5f else 0.0f
        val y = tl.y + u * (0.5f * c + 0.02f)
        fun block(x0: Float, x1: Float, id: Int) {
          val col = pal.course[((id * 7 + course * 13) and 0x7fffffff) % 4]
          drawRect(col, Offset(tl.x + u * x0, y), Size(u * (x1 - x0) + (if (x1 >= 1f) 1f else 0f), u * 0.465f))
          drawRect(pal.courseLight, Offset(tl.x + u * x0, y), Size(u * (x1 - x0), u * 0.05f))
        }
        if (cut > 0f) {
          block(0f, 0.485f, lx * 2)
          block(0.515f, 1f, lx * 2 + 1)
        } else {
          block(if (lx % 2 == 0) 0.03f else 0f, 1f, lx / 2 * 2 + 500)
        }
      }
      if (row == 1) drawRect(pal.wallShade, tl + Offset(0f, u * 0.8f), Size(u + 1f, u * 0.2f + 1f))
    }
    SpireGround.Kind.CLIFF -> {
      val row = ground.cliffRow(lx, iy)
      if (row == SpireGround.CLIFF_ROWS) return // lost in the haze
      drawRect(pal.cliffSeam, tl, sz)
      val shift = (h ushr 4) % 3 * 0.12f
      drawRect(pal.cliffStone[(h ushr 7) % 3], tl, Size(u * (0.42f + shift), u * 0.94f))
      drawRect(pal.cliffStone[(h ushr 10) % 3], tl + Offset(u * (0.46f + shift), 0f), Size(u * (0.54f - shift) + 1f, u * (0.55f + shift)))
      drawRect(pal.cliffStone[(h ushr 13) % 3], tl + Offset(u * (0.46f + shift), u * (0.6f + shift)), Size(u * (0.54f - shift) + 1f, u * (0.4f - shift) + 1f))
      if (row == 1) drawRect(pal.cliffShade, tl, Size(u + 1f, u * 0.3f))
      drawRect(pal.haze, tl, sz, alpha = ((row - 0.6f) / (SpireGround.CLIFF_ROWS - 1f)).coerceIn(0f, 1f))
    }
    SpireGround.Kind.SKY -> Unit // the open air (drawSpireSky)
  }
}

/**
 * Session 61: the Belfry's walkways: riveted brass plates two tiles square, each with a cog let into it. Ground, like the flags: shapes in the metal's own
 * tones, a rail of darker brass along either edge.
 */
private fun DrawScope.drawGearPlate(ground: SpireGround, pal: Stonework, lx: Int, iy: Int, tl: Offset, u: Float) {
  val east = lx and 1 == 1
  val south = iy and 1 == 1
  drawRect(pal.brassSeam, tl, Size(u + 1f, u + 1f))
  val m = u * 0.03f
  val at = tl + Offset(if (east) 0f else m, if (south) 0f else m)
  drawRect(if ((lx / 2 + iy / 2) and 1 == 0) pal.brassA else pal.brassB, at, Size(u - (if (east) m else -1f), u - (if (south) m else -1f)))
  if (!south) drawRect(pal.brassLight, at, Size(u, u * 0.04f), alpha = 0.6f)
  // The cog, a quarter of it on each tile.
  val hub = tl + Offset(if (east) 0f else u, if (south) 0f else u)
  clipRect(tl.x, tl.y, tl.x + u + 1f, tl.y + u + 1f) {
    drawCircle(pal.brassDeep, u * 0.7f, hub)
    for (k in 0 until 12) {
      val a = k * PI.toFloat() / 6f
      val d = Offset(cos(a), sin(a))
      drawLine(pal.brassDeep, hub + d * (u * 0.6f), hub + d * (u * 0.84f), u * 0.17f)
      drawLine(pal.brassLight, hub + d * (u * 0.6f), hub + d * (u * 0.8f), u * 0.1f, alpha = 0.55f)
    }
    drawCircle(pal.brassLight, u * 0.64f, hub, alpha = 0.6f)
    drawCircle(pal.brassA, u * 0.52f, hub)
    drawCircle(pal.brassDeep, u * 0.52f, hub, style = Stroke(u * 0.035f))
    for (k in 0 until 3) (k * PI.toFloat() / 3f + 0.26f).let { a -> Offset(cos(a), sin(a)) * (u * 0.5f) }.let { d -> drawLine(pal.brassDeep, hub - d, hub + d, u * 0.06f, alpha = 0.7f) }
    drawCircle(pal.brassDeep, u * 0.18f, hub)
    drawCircle(pal.brassLight, u * 0.11f, hub)
  }
  drawCircle(pal.brassDeep, u * 0.055f, tl + Offset(if (east) u * 0.84f else u * 0.16f, if (south) u * 0.84f else u * 0.16f))
  fun open(x: Int, y: Int) = ground.at(x, y) != SpireGround.Kind.FLOOR
  fun rail(o: Offset, size: Size, lit: Size) {
    drawRect(pal.brassDeep, tl + o, size)
    drawRect(pal.brassLight, tl + o, lit, alpha = 0.8f)
  }
  if (open(lx - 1, iy)) rail(Offset.Zero, Size(u * 0.16f, u + 1f), Size(u * 0.05f, u + 1f))
  if (open(lx + 1, iy)) rail(Offset(u * 0.84f, 0f), Size(u * 0.17f, u + 1f), Size(u * 0.05f, u + 1f))
  if (open(lx, iy - 1)) rail(Offset.Zero, Size(u + 1f, u * 0.16f), Size(u + 1f, u * 0.05f))
  if (open(lx, iy + 1)) rail(Offset(0f, u * 0.84f), Size(u + 1f, u * 0.17f), Size(u + 1f, u * 0.05f))
}

private fun floorDiv2(v: Int): Int = if (v >= 0) v / 2 else (v - 1) / 2

/** The bright haze far under the cliffs, with slow banks of cloud, laid down before the tiles: open air draws nothing over it. */
internal fun DrawScope.drawSpireSky(cam: Camera, time: Float) {
  drawRect(Sunlit.haze)
  val u = cam.unit
  val w = size.width / u + 12f
  val h = size.height / u + 6f
  for (i in 0 until 16) {
    // Far below, so they slide by at half the pace of the stone; the wind takes them east.
    val x = ((i * 9.73f + time * (0.25f + i % 3 * 0.08f) - cam.center.x * 0.5f) % w + w) % w - 6f
    val y = ((i * 5.31f - cam.center.y * 0.5f) % h + h) % h - 3f
    val c = Offset(x * u, y * u)
    drawGlowOval(c, u * (4.2f + i % 4), u * (1.3f + i % 3 * 0.3f), Sunlit.hazePale, 0.85f)
    drawGlowOval(c - Offset(u * 0.6f, u * 0.3f), u * (2.4f + i % 3), u * 0.6f, Color.White, 0.3f)
  }
}

/** The high wind and the sun: long soft gleams sliding over the stone, and golden dust streaming on the wind. */
internal fun DrawScope.drawSpireAir(cam: Camera, time: Float) {
  val u = cam.unit
  for (i in 0 until 26) {
    // Each mote keeps its lane in the world while it blows across a stretch wider than the view.
    val span = 34f
    val x = ((i * 7.31f + time * (1.7f + i % 5 * 0.35f) - cam.center.x) % span + span) % span - span / 2f
    val y = ((i * 4.77f - cam.center.y) % 16f + 16f) % 16f - 8f + 0.35f * sin(time * 1.3f + i)
    val p = Offset(size.width / 2f + x * u, size.height / 2f + y * u)
    drawGlowOval(p, u * 0.2f, u * 0.045f, Color(0xFFFFF0C4), 0.38f + 0.22f * sin(time * 2f + i * 1.9f))
  }
}

// ---- Banners ----

/** The Sun-banners, standing at the foot of the north walls, in the wind (Session 61: on their own plinths). */
internal fun bannerBodies(cam: Camera, time: Float, bodies: ArrayList<Pair<Float, DrawScope.() -> Unit>>) {
  fun stand(x0: Float, at: List<Vec2>, sprite: SpriteId = SpriteId.SUN_BANNER) {
    for (b in at) {
      val feet = Vec2(x0 + b.x, b.y + 0.42f)
      if (cam.visible(feet, 3f)) bodies += feet.y to { drawBanner(cam.s(feet), cam.unit, time + b.x * 0.61f, sprite) }
    }
  }
  stand(World.SPIRE_X, SunstoneApproach.BANNERS)
  stand(World.BELFRY_X, ClockworkBelfry.BANNERS)
  stand(World.SUMMIT_X, SunstoneSummit.BANNERS)
  stand(World.MEWS_X, GildedMews.BANNERS) // Session 79
  stand(World.STARFALL_X, StarfallSanctum.BANNERS, SpriteId.STAR_BANNER) // Session 69
  stand(World.STAR_ROAD_X, AstralCauseway.BANNERS, SpriteId.STAR_BANNER) // Session 70
  stand(World.OBSERVATORY_X, StarCrownObservatory.BANNERS, SpriteId.STAR_BANNER) // Session 71
}

/**
 * Where a painted banner's parts lie (sprite px): the cloth's top and end, the row its pole comes out from behind it, and what stands still among the cloth's rows from there on:
 * the pole from [left] to [right], and from [plinthTop] the plinth, out to [plinthRight]. [tall] is its height in tiles.
 */
private class BannerCut(val tall: Float, val clothTop: Int, val poleOut: Int, val left: Int, val right: Int, val plinthTop: Int, val plinthRight: Int, val clothEnd: Int)
private val SunBannerCut = BannerCut(2.8f, 44, 98, 0, 40, 130, 53, 150)
/** Session 71: its pole runs down the middle, and both tails hang clear of the plinth. */
private val StarBannerCut = BannerCut(3.1f, 60, 157, 47, 55, 196, 55, 196)

/** One banner, its plinth's foot at [c]: only the cloth moves, drawn in rows, each swung a little further than the one above, so it ripples. */
private fun DrawScope.drawBanner(c: Offset, u: Float, time: Float, sprite: SpriteId) {
  val name = sprite.frameName(SpritePose.IDLE)
  val img = SpriteBank.images[name] ?: return
  val meta = SpriteManifest.frames[name] ?: return
  shadow(c, u * 0.4f)
  val cut = if (sprite == SpriteId.STAR_BANNER) StarBannerCut else SunBannerCut
  val s = u * cut.tall / meta.height
  fun part(x0: Int, y0: Int, x1: Int, y1: Int, sway: Float) {
    val top = floor(c.y + (y0 - meta.anchorY) * s).toInt()
    drawImage(
      img, IntOffset(x0, y0), IntSize(x1 - x0, y1 - y0), IntOffset((c.x + sway + (x0 - meta.anchorX) * s).roundToInt(), top),
      IntSize(((x1 - x0) * s).roundToInt().coerceAtLeast(1), (floor(c.y + (y1 - meta.anchorY) * s).toInt() - top).coerceAtLeast(1)), filterQuality = FilterQuality.Medium,
    )
  }
  part(0, 0, meta.width, cut.clothTop, 0f)
  var y = cut.clothTop
  while (y < cut.clothEnd) {
    val to = minOf(y + 6, if (y < cut.poleOut) cut.poleOut else if (y < cut.plinthTop) cut.plinthTop else cut.clothEnd)
    val k = (y - cut.clothTop) / (cut.clothEnd - cut.clothTop).toFloat()
    val sway = u * k * (0.09f * sin(time * 2.1f - k * 5f) + 0.035f * sin(time * 5.3f - k * 11f))
    if (y < cut.poleOut) part(0, y, meta.width, to, sway) else {
      val right = if (y < cut.plinthTop) cut.right else cut.plinthRight
      if (cut.left > 0) part(0, y, cut.left, to, sway)
      part(cut.left, y, right, to, 0f)
      part(right, y, meta.width, to, sway)
    }
    y = to
  }
  part(0, cut.clothEnd, meta.width, meta.height, 0f)
}

// ---- Session 61: the Belfry's bells ----

/** The rows of the pendulum's sprite that are its bracket and gear, which a bell hangs from too. */
private const val BRACKET_ROWS = 52
private const val BRACKET_HUB = 27
private val StilledBell = ColorFilter.tint(Color(0xFFA9A6B4), BlendMode.Modulate)

/** The hand-inked bracket and its gear, upright, the gear's hub at [hub], [s] px to the sprite's own. */
private fun DrawScope.drawBracket(hub: Offset, s: Float) {
  val name = SpriteId.SUN_PENDULUM.frameName(SpritePose.IDLE)
  val img = SpriteBank.images[name] ?: return
  val meta = SpriteManifest.frames[name] ?: return
  drawImage(
    img, IntOffset.Zero, IntSize(meta.width, BRACKET_ROWS), IntOffset((hub.x - meta.anchorX * s).roundToInt(), (hub.y - BRACKET_HUB * s).roundToInt()),
    IntSize((meta.width * s).roundToInt(), (BRACKET_ROWS * s).roundToInt()), filterQuality = FilterQuality.Medium,
  )
}

/** A bell on the wall above [foot], [tall] tiles from its loop to its lip: swinging in a violet glow while it [rings], grey and still once it is stilled. */
internal fun DrawScope.drawWallBell(foot: Offset, u: Float, time: Float, rings: Boolean, tall: Float, hang: Float) {
  val name = SpriteId.CHIME_BELL.frameName(SpritePose.IDLE)
  val img = SpriteBank.images[name] ?: return
  val meta = SpriteManifest.frames[name] ?: return
  val loop = foot - Offset(0f, u * hang)
  val s = u * tall / meta.height
  val swing = if (rings) sin(time * 2.6f) else 0f
  val body = loop + Offset(0f, u * tall * 0.55f)
  drawGlowOval(body + Offset(0f, u * 0.15f), u * tall * 0.62f, u * tall * 0.6f, Color(0xFF2A1A0C), 0.4f)
  withTransform({
    translate(loop.x, loop.y)
    rotate(13f * swing, pivot = Offset.Zero)
  }) {
    drawImage(
      img, IntOffset.Zero, IntSize(meta.width, meta.height), IntOffset((-meta.anchorX * s).roundToInt(), (-meta.anchorY * s).roundToInt()),
      IntSize((meta.width * s).roundToInt(), (meta.height * s).roundToInt()), colorFilter = if (rings) null else StilledBell, filterQuality = FilterQuality.Medium,
    )
  }
  drawBracket(loop - Offset(0f, u * tall * 0.1f), u * tall * 0.0062f)
  if (!rings) return
  drawGlowOval(body, u * tall * 0.8f, u * tall * 0.75f, Color(0xFFA86BFF), 0.07f + 0.08f * abs(swing), BlendMode.Plus)
  for (k in 0 until 2) {
    // The note going out from it, once a stroke.
    val p = (time * 2.6f / PI.toFloat() + k * 0.5f).let { it - floor(it) }
    drawGlowOval(body, u * tall * (0.6f + 1.1f * p), u * tall * (0.5f + 0.8f * p), Color(0xFFFFD27A), 0.13f * (1f - p), BlendMode.Plus)
  }
}

/** The Great Bell over the Belfry's crown. */
internal fun greatBellBody(g: GameEngine, cam: Camera, bodies: ArrayList<Pair<Float, DrawScope.() -> Unit>>) {
  val at = g.world.belfry(ClockworkBelfry.GREAT_BELL)
  if (cam.visible(at, 5f)) bodies += at.y to { drawWallBell(cam.s(at), cam.unit, g.time * 0.6f, !g.hero.act3.greatBellSilent, 2.7f, 2.9f) }
}

// ---- Session 65: the Summit's astrolabes ----

private val Inlay = Color(0xFF9A6A24)
private val InlayLight = Color(0xFFFFE9A8)

/** The astrolabe plates let into the Summit's terraces: brass rings and hour-marks flush with the flags, one ring turning with the sun's light. Ground: it lies under everything. */
internal fun DrawScope.drawAstrolabes(cam: Camera, time: Float, starry: Boolean = false) {
  val u = cam.unit
  for ((at, reach) in if (starry) StarCrownObservatory.ASTROLABES else SunstoneSummit.ASTROLABES) {
    val world = Vec2((if (starry) World.OBSERVATORY_X else World.SUMMIT_X) + at.x, at.y)
    if (!cam.visible(world, reach + 1f)) continue
    val c = cam.s(world)
    val r = reach * u
    fun ring(q: Float, wide: Float, o: Offset = Offset.Zero) {
      drawCircle(Inlay, r * q, c + o, alpha = 0.55f, style = Stroke(u * wide))
      drawCircle(InlayLight, r * q - u * wide * 0.4f, c + o, alpha = 0.45f, style = Stroke(u * 0.03f))
    }
    ring(1f, 0.16f)
    ring(0.84f, 0.07f)
    ring(0.34f, 0.12f)
    // The ecliptic, off the middle as on any astrolabe, turning once in two minutes.
    val turn = time * 0.052f
    ring(0.5f, 0.09f, Offset(cos(turn), sin(turn)) * (r * 0.3f))
    // Session 71: the Observatory's carry two more, turning the other way and each other's way, with a golden star riding every one.
    if (starry) for (k in 0 until 3) {
      val a = (if (k % 2 == 0) -1f else 1f) * time * (0.11f + 0.05f * k) + k * 2.1f
      val q = 0.62f - 0.13f * k
      val o = Offset(cos(a), sin(a)) * (r * 0.2f)
      if (k > 0) ring(q, 0.08f, o)
      val star = c + o + Offset(cos(a * 2f), sin(a * 2f)) * (r * q)
      drawGlow(star, u * 0.7f, SunGold, 0.6f)
      drawCircle(InlayLight, u * 0.13f, star, alpha = 0.9f)
    }
    for (k in 0 until 48) {
      val a = k * PI.toFloat() / 24f
      val d = Offset(cos(a), sin(a))
      drawLine(Inlay, c + d * (r * (if (k % 4 == 0) 0.86f else 0.93f)), c + d * (r * 0.985f), u * (if (k % 4 == 0) 0.08f else 0.04f), alpha = 0.55f)
    }
    for (k in 0 until 8) {
      val a = k * PI.toFloat() / 4f
      val d = Offset(cos(a), sin(a))
      drawLine(Inlay, c + d * (r * 0.36f), c + d * (r * (if (k % 2 == 0) 0.82f else 0.6f)), u * 0.07f, alpha = 0.45f)
    }
    drawGlowOval(c, r * 0.36f, r * 0.34f, SunGold, 0.3f + 0.05f * sin(time * 1.3f), BlendMode.Plus)
  }
}

private val SunlitStone = ColorFilter.tint(Color(0xFFFFE3A6), BlendMode.Modulate)

/** The Sunstone Throne: the carved arch in the Spire's own stone with the greatest of the beacons burning under it, and a lesser one to either hand. */
internal fun sunstoneThroneBody(g: GameEngine, cam: Camera, bodies: ArrayList<Pair<Float, DrawScope.() -> Unit>>) {
  val seat = g.world.summit(SunstoneSummit.SEAT)
  if (!cam.visible(seat, 6f)) return
  for (side in listOf(-3.1f, 3.1f)) (seat + Vec2(side, 0.1f)).let { at -> bodies += at.y to { drawBeacon(cam.s(at), cam.unit, g.time + side, true, SunlitStone) } }
  bodies += seat.y to {
    val c = cam.s(seat)
    val u = cam.unit
    drawGlowOval(c - Offset(0f, u * 1.7f), u * 3.4f, u * 2.9f, SunGold, 0.5f + 0.05f * sin(g.time * 2.1f))
    drawSprite(SpriteId.WAYSTONE_ARCH_EMPTY, Upright, c + Offset(0f, u * 0.2f), u, 1.55f, colorFilter = SunlitStone)
    // Session 96: with its Archon gone, the way home burns under the arch where the beacon stood.
    if (g.throneOpen(NpcKind.SUMMIT_PORTAL) && !g.throneBarred(NpcKind.SUMMIT_PORTAL)) drawVortexPortal(c, u, g.time, SunGold) else drawBeacon(c, u, g.time, true, SunlitStone)
  }
}

private val CrownedStone = ColorFilter.tint(Color(0xFFFFEBC2), BlendMode.Modulate)

/** Session 71: the Star-Crown Throne: the carved arch in gilded marble, the night turning in it, and a cluster of star-crystal to either hand. */
internal fun starThroneBody(g: GameEngine, cam: Camera, bodies: ArrayList<Pair<Float, DrawScope.() -> Unit>>) {
  val seat = g.world.observatory(StarCrownObservatory.SEAT)
  if (!cam.visible(seat, 6f)) return
  for (side in listOf(-3.2f, 3.2f)) (seat + Vec2(side, 0.3f)).let { at ->
    bodies += at.y to {
      shadow(cam.s(at), cam.unit * 0.9f)
      drawSprite(SpriteId.STAR_CRYSTAL, SpriteFrame(SpritePose.IDLE, facingRight = side < 0f), cam.s(at), cam.unit, 1.15f)
      drawGlow(cam.s(at) - Offset(0f, cam.unit * 1.1f), cam.unit * 1.9f, StarBlue, 0.26f + 0.06f * sin(g.time * 1.7f + side))
    }
  }
  bodies += seat.y to {
    val c = cam.s(seat)
    val u = cam.unit
    val heart = c - Offset(0f, u * 1.9f)
    drawGlowOval(heart, u * 3.8f, u * 3.2f, SunGold, 0.4f + 0.05f * sin(g.time * 1.9f))
    drawGlowOval(heart, u * 1.5f, u * 1.9f, Color(0xFF0D1030), 0.95f)
    for (i in 0 until 20) {
      val p = (g.time * 0.16f + i * 0.05f).let { it - floor(it) }
      val a = i * 2.4f + p * 4f
      drawGlow(heart + Offset(cos(a) * u * 1.1f, sin(a) * u * 1.45f) * (1f - p), u * (0.26f - 0.12f * p), if (i % 3 == 0) SunGold else StarBlue, 0.85f * sin(p * PI.toFloat()))
    }
    if (g.throneOpen(NpcKind.OBSERVATORY_PORTAL) && !g.throneBarred(NpcKind.OBSERVATORY_PORTAL)) drawGlowOval(heart, u * 1.3f, u * 1.7f, StarBlue, 0.6f + 0.12f * sin(g.time * 2.3f)) // Session 96: open
    drawSprite(SpriteId.WAYSTONE_ARCH_EMPTY, Upright, c + Offset(0f, u * 0.2f), u, 2f, colorFilter = CrownedStone)
  }
}

// ---- The lifts and the beacons ----

private val SealedLift = ColorFilter.tint(Color(0xFF7A7488), BlendMode.Modulate)
/** Juniper is Pip's cousin: the same sprite in a sun-warmed coat. */
internal val JuniperTint = ColorFilter.tint(Color(0xFFFFDFAE), BlendMode.Modulate)

/** The Sunstone Lift, its deck's middle at [c]: a railed timber platform hung on chains from something out of sight. */
internal fun DrawScope.drawSunLift(c: Offset, u: Float, time: Float, open: Boolean, starlit: Boolean = false) {
  drawGlowOval(c + Offset(0f, u * 0.75f), u * 1.75f, u * 0.95f, Color(0xFF1E1208), 0.55f)
  val name = (if (starlit) SpriteId.STARLIGHT_LIFT else SpriteId.SUNSTONE_LIFT).frameName(SpritePose.IDLE)
  val img = SpriteBank.images[name]
  val meta = SpriteManifest.frames[name]
  if (img != null && meta != null) {
    val s = u * 2.9f / meta.width
    drawImage(
      img, IntOffset.Zero, IntSize(meta.width, meta.height), IntOffset((c.x - meta.anchorX * s).roundToInt(), (c.y - meta.anchorY * s).roundToInt()),
      IntSize((meta.width * s).roundToInt(), (meta.height * s).roundToInt()), colorFilter = if (open) null else SealedLift, filterQuality = FilterQuality.Medium,
    )
  }
  if (!open) return
  // Session 71: the starlit one's light keeps to the disc let into its marble.
  drawGlowOval(c, u * (if (starlit) 1f else 1.3f), u * (if (starlit) 0.66f else 0.75f), if (starlit) StarBlue else SunGold, 0.26f + 0.08f * sin(time * 2.2f), BlendMode.Plus)
  for (i in 0 until 9) {
    val p = (time * 0.32f + i * 0.381f).let { it - floor(it) }
    drawGlow(c + Offset(u * 0.95f * sin(i * 2.4f), u * 0.35f * sin(i * 1.7f) - u * 1.9f * p), u * 0.12f, if (starlit) Color(0xFFE2ECFF) else Color(0xFFFFE2A0), 0.75f * sin(p * PI.toFloat()))
  }
}

/** A Sunstone Beacon: cold and grey until it is lit, then a fire to be seen from the Hold. */
internal fun DrawScope.drawBeacon(c: Offset, u: Float, time: Float, lit: Boolean, cold: ColorFilter) {
  shadow(c, u * 0.8f)
  if (lit) drawGlowOval(c, u * 3.6f, u * 2.3f, SunGold, 0.4f + 0.05f * sin(time * 4.1f))
  drawSprite(SpriteId.SUNSTONE_BEACON, Upright, c, u, colorFilter = if (lit) null else cold)
  if (!lit) return
  val fire = c - Offset(0f, u * 2.2f)
  drawGlowOval(fire, u * 1.5f, u * 1.5f, SunGold, 0.4f + 0.09f * sin(time * 7f), BlendMode.Plus)
  for (i in 0 until 6) {
    val p = (time * 0.55f + i * 0.31f).let { it - floor(it) }
    drawGlow(fire + Offset(u * 0.3f * sin(i * 2.1f + time), -u * 1.3f * p), u * 0.1f, Color(0xFFFFD98A), 0.8f * (1f - p))
  }
}

// ---- Smooth-Patrolling Track Traps ----

/** The carved channel each one runs in, on the ground: dark, bevelled, with a round socket at either end. Session 88: a pendulum hangs clear of the floor, over its own light. */
internal fun DrawScope.drawTrackGrooves(g: GameEngine, cam: Camera) {
  val u = cam.unit
  for (t in g.world.tracks) {
    if (!cam.visible(t.center, t.length / 2f + 2f)) continue
    val a = cam.s(t.from)
    val b = cam.s(t.to)
    if (t.kind == TrackKind.DWARVEN_SAWBLADE) { drawSawSlot(t, cam, g.time, running = !g.world.stilled(t)); continue } // Session 79
    val p = cam.s(t.posAt(g.time))
    if (t.kind == TrackKind.SUN_PENDULUM) { drawGlowOval(p, u * 1.5f, u * 0.95f, SunGold, 0.45f); continue }
    val lip = Color(0xFF3A3245)
    val kerb = Color(0xFF8C7F98)
    val bed = Color(0xFF1D1826)
    drawLine(lip, a, b, u * 0.7f, StrokeCap.Round)
    drawLine(kerb, a - Offset(0f, u * 0.02f), b - Offset(0f, u * 0.02f), u * 0.62f, StrokeCap.Round)
    drawLine(lip, a, b, u * 0.4f, StrokeCap.Round)
    drawLine(bed, a + Offset(0f, u * 0.02f), b + Offset(0f, u * 0.02f), u * 0.32f, StrokeCap.Round)
    for (end in listOf(a, b)) {
      drawCircle(kerb, u * 0.36f, end)
      drawCircle(lip, u * 0.27f, end)
      drawCircle(bed, u * 0.21f, end)
    }
    // The grit that runs along with it.
    drawGlowOval(p, u * 1.35f, u * 0.8f, Color(0xFFA57BFF), 0.3f)
  }
}

internal fun trackBodies(g: GameEngine, cam: Camera, bodies: ArrayList<Pair<Float, DrawScope.() -> Unit>>) {
  for (t in g.world.tracks) {
    // Session 88: a blade whose brake is set stands where it stopped; a pendulum's archway stands whether its blade is by or not.
    val stopped = g.world.stilled(t)
    val p = if (stopped) t.parked else t.posAt(g.time)
    if (t.posts.isNotEmpty() && cam.visible(t.center, 6f)) {
      if (!t.oblique) bodies += t.center.y + 0.01f to { drawLintel(cam.s(t.center), cam.unit) }
      else bodies += maxOf(t.posts[0].y, t.posts[1].y) + 0.01f to { drawBeam(cam.s(t.center), cam.s(t.posts[1]) - cam.s(t.posts[0]), cam.unit) }
    }
    if (!cam.visible(p, 3f)) continue
    bodies += (if (!t.oblique && t.posts.isNotEmpty()) p.y + 0.02f else p.y) to {
      when (t.kind) {
        TrackKind.GEODE_WHEEL -> drawWheel(t, cam.s(p), cam.unit, g.time)
        TrackKind.DWARVEN_SAWBLADE -> drawSawblade(t, cam.s(p), cam.unit, g.time, stopped)
        TrackKind.SUN_PENDULUM -> drawPendulum(t, cam.s(t.center), cam.unit, g.time)
      }
    }
  }
  // Session 60: whoever a sun-blade has caught smoulders until it burns out.
  if (g.burning && !g.heroDead) bodies += g.pos.y + 0.01f to {
    val c = cam.s(g.pos)
    val u = cam.unit
    drawGlowOval(c - Offset(0f, u * 0.7f), u * 0.9f, u * 1.1f, Color(0xFFFF9A3D), 0.3f, BlendMode.Plus)
    for (i in 0 until 8) {
      val p = (g.time * 1.3f + i * 0.125f).let { it - floor(it) }
      drawGlow(c + Offset(u * 0.42f * sin(i * 2.4f + g.time * 2f), -u * (0.15f + 1.7f * p)), u * 0.11f, Color(0xFFFFB24A), 0.85f * (1f - p))
    }
  }
}

/** The Geode-Wheel standing in its groove, turning exactly as far as it rolls, grit kicked up behind it. */
private fun DrawScope.drawWheel(t: TrackTrap, c: Offset, u: Float, time: Float) {
  val name = SpriteId.GEODE_WHEEL.frameName(SpritePose.IDLE)
  val img = SpriteBank.images[name] ?: return
  val meta = SpriteManifest.frames[name] ?: return
  val r = t.kind.radius * u
  val way = t.headingAt(time)
  shadow(c, r * 1.15f)
  for (i in 0 until 5) {
    val p = (time * 2.2f + i * 0.2f).let { it - floor(it) }
    drawGlow(c + Offset(-way * (r * 0.5f + u * 0.9f * p), -u * 0.35f * p * (i % 3) * 0.6f), u * (0.12f + 0.16f * p), Color(0xFFB8A8C8), 0.4f * (1f - p))
  }
  val s = r * 2.15f / meta.height
  withTransform({
    translate(c.x, c.y - r * 0.92f)
    rotate(t.rollAt(time) * 180f / PI.toFloat(), pivot = Offset.Zero)
  }) {
    drawImage(
      img, IntOffset.Zero, IntSize(meta.width, meta.height), IntOffset((-meta.anchorX * s).roundToInt(), (-meta.anchorY * s).roundToInt()),
      IntSize((meta.width * s).roundToInt(), (meta.height * s).roundToInt()), filterQuality = FilterQuality.Medium,
    )
  }
  drawGlowOval(c - Offset(0f, r * 0.92f), r * 1.3f, r * 1.3f, Color(0xFFB48CFF), 0.2f + 0.05f * sin(time * 3f), BlendMode.Plus)
}

// ---- Session 79: the Dwarven Sawblades ----

internal val RuneFire = Color(0xFFFF8A3C)
/** How much of the blade is down in the floor, and how much wider than the body that strikes it is painted. */
private const val SAW_SUNK = 0.42f
private const val SAW_SIZE = 1.2f

/** The recessed iron slot a sawblade runs in: a riveted plate let into the flags and the black gap down its middle, lit from below where the blade is. */
private fun DrawScope.drawSawSlot(t: TrackTrap, cam: Camera, time: Float, running: Boolean) {
  val u = cam.unit
  val reach = t.kind.radius * SAW_SIZE + 0.12f
  val a = cam.s(t.from - t.dir * reach)
  val b = cam.s(t.to + t.dir * reach)
  drawLine(Color(0xFF17131A), a, b, u * 0.52f, StrokeCap.Round)
  drawLine(Color(0xFF4A434C), a, b, u * 0.44f, StrokeCap.Round)
  drawLine(Color(0xFF6E6468), a - Offset(0f, u * 0.16f), b - Offset(0f, u * 0.16f), u * 0.035f, StrokeCap.Round)
  drawLine(Color(0xFF2A252C), a, b, u * 0.26f, StrokeCap.Round)
  drawLine(Color(0xFF070509), a, b, u * 0.17f, StrokeCap.Round)
  val bolts = (t.length / 1.1f).toInt().coerceAtLeast(2)
  for (i in 0..bolts) {
    val at = a + (b - a) * (i / bolts.toFloat())
    for (side in -1..1 step 2) {
      drawCircle(Color(0xFF211C23), u * 0.045f, at + Offset(0f, side * u * 0.17f))
      drawCircle(Color(0xFF85797A), u * 0.022f, at + Offset(-u * 0.008f, side * u * 0.17f - u * 0.01f))
    }
  }
  if (!running) return
  val p = cam.s(t.posAt(time))
  drawGlowOval(p, u * 1.5f, u * 0.7f, RuneFire, 0.42f)
}

/**
 * A sawblade standing up out of its slot: the painted disc turns about its hub, and everything under the slot's centre line is cut away, so the lower [SAW_SUNK] of it is
 * always down in the floor; then the slot's dark mouth and near lip over the cut. Session 88: once [stopped] it stands there cold, neither turning nor throwing sparks.
 */
private fun DrawScope.drawSawblade(t: TrackTrap, c: Offset, u: Float, time: Float, stopped: Boolean) {
  val name = SpriteId.DWARVEN_SAWBLADE.frameName(SpritePose.IDLE)
  val img = SpriteBank.images[name] ?: return
  val meta = SpriteManifest.frames[name] ?: return
  val r = t.kind.radius * SAW_SIZE * u
  val way = t.headingAt(time)
  val hub = c - Offset(0f, r * (1f - 2f * SAW_SUNK))
  // What it throws on the floor behind it.
  drawGlowOval(c + Offset(0f, u * 0.2f), r * 1.15f, u * 0.3f, Color.Black, 0.5f)
  val s = 2f * r / meta.width
  clipRect(c.x - r * 1.2f, c.y - r * 2.4f, c.x + r * 1.2f, c.y) {
    withTransform({
      translate(hub.x, hub.y)
      rotate(if (stopped) t.offset * 40f else way * time * SAW_SPIN * maxOf(1f, t.speed / t.kind.speed) % 360f, pivot = Offset.Zero)
    }) {
      drawImage(
        img, IntOffset.Zero, IntSize(meta.width, meta.height), IntOffset((-meta.anchorX * s).roundToInt(), (-meta.anchorY * s).roundToInt()),
        IntSize((meta.width * s).roundToInt(), (meta.height * s).roundToInt()), colorFilter = if (stopped) StoppedSaw else null, filterQuality = FilterQuality.Medium,
      )
    }
    // Darker towards the slot, as it goes down out of the light.
    for (k in 1..5) drawRect(Color(0x26060408), Offset(c.x - r * 1.1f, c.y - u * 0.075f * k), Size(r * 2.2f, u * 0.075f * k))
  }
  // How wide the disc is where the floor cuts it.
  val half = r * sqrt(1f - (1f - 2f * SAW_SUNK) * (1f - 2f * SAW_SUNK))
  drawLine(Color(0xFF050307), c - Offset(half, 0f), c + Offset(half, 0f), u * 0.09f, StrokeCap.Round)
  drawLine(Color(0xFF6E6468), c + Offset(-half, u * 0.075f), c + Offset(half, u * 0.075f), u * 0.03f, StrokeCap.Round)
  if (stopped) return
  drawGlowOval(hub, r * 1.25f, r * 1.1f, RuneFire, 0.16f + 0.05f * sin(time * 7f), BlendMode.Plus)
  // Sparks where the teeth meet the iron, thrown back from the way it goes.
  for (i in 0 until 9) {
    val p = (time * (1.7f + 0.13f * (i % 4)) + i * 0.111f).let { it - floor(it) }
    val out = u * (0.25f + 0.95f * p) * (0.7f + 0.5f * (i % 3) / 2f)
    drawGlow(c + Offset(-way * (half * 0.9f + out), -u * (1.1f * p * (1f - p) * 2f * (0.4f + 0.3f * (i % 3)))), u * 0.07f, Color(0xFFFFC46A), 0.9f * (1f - p))
  }
}
/** Degrees a second, at a sawblade's common pace (a faster one turns as much faster). */
private const val SAW_SPIN = 420f
/** Its runes gone out. */
private val StoppedSaw = ColorFilter.tint(Color(0xFFA9A3A6), BlendMode.Modulate)

private val RingAmber = Color(0xFF9A5A12)

/** Session 89: the ring the hero holds the winch from, a thin line of sunlight on the flags, and over it how far the colours have come down. It pales while nobody stands in it. */
internal fun DrawScope.drawHoldRing(h: StandardHold, cam: Camera, time: Float) {
  val u = cam.unit
  val c = cam.s(h.at)
  val r = StandardHold.RING * u
  val light = if (h.held) 1f else 0.45f + 0.2f * sin(time * 6f)
  drawGlow(c, r * 1.05f, SunGold, 0.16f * light)
  // Burnt amber first: gold alone is lost on the pale flags.
  fun wound(color: Color, alpha: Float, width: Float) =
    drawArc(color, -90f, 360f * h.progress, false, c - Offset(r, r), Size(r * 2f, r * 2f), alpha = alpha * light, style = Stroke(u * width, cap = StrokeCap.Round))
  drawCircle(RingAmber, r, c, alpha = 0.45f * light, style = Stroke(u * 0.06f))
  wound(RingAmber, 0.8f, 0.2f)
  wound(SunGold, 1f, 0.1f)
}

/** The Great Sun-Standard of the Gilded Mews: the garrison's banner on its plinth, or, once struck, its cloth and pole down on the flags. */
internal fun DrawScope.drawStandard(c: Offset, u: Float, time: Float, flying: Boolean) {
  shadow(c, u * 0.5f)
  if (flying) {
    drawGlowOval(c, u * 1.7f, u * 1f, SunGold, 0.3f + 0.05f * sin(time * 2.3f))
    drawBanner(c, u, time, SpriteId.SUN_BANNER)
    return
  }
  withTransform({ rotate(82f, pivot = c) }) { drawSprite(SpriteId.SUN_BANNER, Upright, c + Offset(-u * 0.1f, u * 1.1f), u, sizeMul = 2.4f, colorFilter = LootedTint) }
}

// ---- Session 88: the pendulums and their archways ----

/** The sheet's px to a tile of the lintel (4.7 tiles of it), and how many the beam is long. */
private const val LINTEL_TILE = 474f / 4.7f
private const val BEAM_ROWS = 392f

/** The archway's lintel, face on, on its two posts over a walkway that runs up the screen; the gear in its middle is what the blade hangs from. [c] is the floor under it. */
private fun DrawScope.drawLintel(c: Offset, u: Float) = drawHung(SpriteId.SUN_LINTEL, c - Offset(0f, u * TrackTrap.PIVOT), u / LINTEL_TILE)

/** The same beam from above, laid along [span], from the post on the far edge of a walkway that runs across the screen to the one on the near edge. */
private fun DrawScope.drawBeam(c: Offset, span: Offset, u: Float) {
  val pivot = c - Offset(0f, u * TrackTrap.PIVOT)
  rotate(atan2(span.y, span.x) * 180f / PI.toFloat() - 90f, pivot) { drawHung(SpriteId.SUN_BEAM, pivot, (span.getDistance() + u * 0.5f) / BEAM_ROWS) }
}

private fun DrawScope.drawHung(id: SpriteId, at: Offset, s: Float) {
  val name = id.frameName(SpritePose.IDLE)
  val img = SpriteBank.images[name] ?: return
  val meta = SpriteManifest.frames[name] ?: return
  drawImage(
    img, IntOffset.Zero, IntSize(meta.width, meta.height), IntOffset((at.x - meta.anchorX * s).roundToInt(), (at.y - meta.anchorY * s).roundToInt()),
    IntSize((meta.width * s).roundToInt(), (meta.height * s).roundToInt()), filterQuality = FilterQuality.Medium,
  )
}

/** Where on the old pendulum's sheet the chain's links run, one link's rows, and how many of its px make a tile. */
private const val CHAIN_FROM = 54
private const val CHAIN_ROWS = 30
private const val CHAIN_TILE = 114f
/** How many of the blade's px make a tile: the crescent is a tile and a half wide, whichever way it is seen. */
internal const val BLADE_TILE = 155f
/** The bronze chain in the blade's dark iron. */
private val IronChain = ColorFilter.tint(Color(0xFFA3A8B4), BlendMode.Modulate)

internal fun spriteOf(view: BladeView): SpriteId = when (view) {
  BladeView.SIDE -> SpriteId.PENDULUM_SIDE
  BladeView.AWAY -> SpriteId.PENDULUM_AWAY
  BladeView.BOTTOM -> SpriteId.PENDULUM_BOTTOM
  BladeView.TOWARD -> SpriteId.PENDULUM_TOWARD
}

/**
 * The Sunstone Pendulum over the floor at [c], the middle of its swing: it hangs from a pivot that never moves, [TrackTrap.PIVOT] up under its archway, and swings in place. Over a walkway
 * that runs up the screen it swings from side to side; over one that runs across, towards the view and away, its chain drawn out and shortened as it comes and goes.
 * Session 108: that one follows its slanted beam. Where the blade hangs and which of its painted views is seen is [TrackTrap.swingAt]'s: it always cuts edge first, never flat on.
 */
private fun DrawScope.drawPendulum(t: TrackTrap, c: Offset, u: Float, time: Float) {
  val swing = t.swingAt(time)
  val pivot = c - Offset(0f, u * TrackTrap.PIVOT)
  val ring = c + Offset(swing.ring.x, swing.ring.y) * u
  shadow(c + Offset(t.dir.x, t.dir.y) * (u * (t.alongAt(time) - t.length / 2f)), u * 0.7f)
  drawChain(pivot, ring, t.chain, u)
  for (view in BladeView.entries) drawBlade(swing, view, ring, u)
  val hung = ring - pivot
  val body = ring + hung * (u * 0.75f / hung.getDistance())
  drawGlowOval(body, u * 1.1f, u * 0.95f, SunGold, 0.14f + 0.04f * sin(time * 9f), BlendMode.Plus)
  val foot = body + Offset(0f, u * 0.4f)
  // Embers left hanging in the air behind the blade.
  val back = t.dir * -t.headingAt(time)
  for (i in 0 until 7) {
    val p = (time * 1.5f + i * 0.143f).let { it - floor(it) }
    drawGlow(
      foot + Offset(back.x, back.y) * (u * (0.4f + 1.1f * p)) + Offset(u * 0.35f * sin(i * 2.6f), -u * (0.25f + 0.5f * p + 0.1f * (i % 3))), u * 0.1f,
      Color(0xFFFFB347), 0.8f * (1f - p),
    )
  }
}

/** One painted view of the blade, hung by its [ring]. While two pass into each other one of them is always solid, so the blade never pales. */
private fun DrawScope.drawBlade(swing: BladeSwing, view: BladeView, ring: Offset, u: Float) {
  val alpha = (2f * swing.share(view)).coerceAtMost(1f)
  if (alpha <= 0f) return
  val name = spriteOf(view).frameName(SpritePose.IDLE)
  val img = SpriteBank.images[name] ?: return
  val meta = SpriteManifest.frames[name] ?: return
  val s = u * swing.size / BLADE_TILE
  withTransform({
    translate(ring.x, ring.y)
    scale(if (swing.mirrored) -s else s, s, pivot = Offset.Zero)
    rotate(swing.turnOf(view), pivot = Offset.Zero)
    translate(-meta.anchorX, -meta.anchorY)
  }) { drawImage(img, IntOffset.Zero, IntSize(meta.width, meta.height), alpha = alpha, filterQuality = FilterQuality.Medium) }
}

/** The chain, link by link from the blade's [ring] up to the gear at [pivot]; hanging straight it is [long] tiles. */
private fun DrawScope.drawChain(pivot: Offset, ring: Offset, long: Float, u: Float) {
  val name = SpriteId.SUN_PENDULUM.frameName(SpritePose.IDLE)
  val img = SpriteBank.images[name] ?: return
  val meta = SpriteManifest.frames[name] ?: return
  val s = u / CHAIN_TILE
  val hung = ring - pivot
  val links = (long * CHAIN_TILE / CHAIN_ROWS).roundToInt()
  val each = hung.getDistance() / links
  val wide = 24
  withTransform({
    translate(ring.x, ring.y)
    rotate(-atan2(hung.x, hung.y) * 180f / PI.toFloat(), pivot = Offset.Zero)
  }) {
    for (i in 0 until links) drawImage(
      img, IntOffset((meta.anchorX - wide / 2f).roundToInt(), CHAIN_FROM), IntSize(wide, CHAIN_ROWS),
      IntOffset((-wide / 2f * s).roundToInt(), (-each * (i + 1)).roundToInt()), IntSize((wide * s).roundToInt(), ceil(each).toInt() + 1), colorFilter = IronChain, filterQuality = FilterQuality.Medium,
    )
  }
}

// ---- The garrison's tells and bolts ----

/** Falling light: the falcon, a spark out of the sun growing as it drops on [at]. */
internal fun DrawScope.drawSunGlint(at: Vec2, progress: Float, cam: Camera) {
  val u = cam.unit
  val c = cam.s(at)
  drawGlowOval(c, u * 1.5f, u * 1.1f, SunGold, 0.25f + 0.45f * progress)
  val fall = 1f - progress * progress
  val spark = c + Offset(u * 2.2f * fall, -u * 5.5f * fall)
  for (k in 1..5) drawGlow(spark + Offset(u * 0.16f * k, -u * 0.4f * k), u * (0.36f - 0.05f * k), SunGold, 0.55f - 0.09f * k)
  drawGlow(spark, u * 0.5f, Color(0xFFFFF1C2), 0.9f)
}

/** The bell gathering its note: rings of bronze light drawing in to the hammer as the second runs out. */
internal fun DrawScope.drawBellHum(at: Vec2, radius: Float, progress: Float, cam: Camera) {
  val u = cam.unit
  val c = cam.s(at)
  for (k in 0 until 3) {
    val p = (progress * 1.6f + k / 3f).let { it - floor(it) }
    drawGlowOval(c, radius * u * (1f - p), radius * u * (1f - p), Color(0xFFFFD27A), 0.22f * p)
  }
}

/** An arbalest bolt: a hard bright streak with the sun on it. */
internal fun DrawScope.drawArbalestBolt(c: Offset, vel: Vec2, u: Float) {
  val back = Offset(vel.x, vel.y) / vel.length
  for (k in 1..6) drawGlow(c - back * (u * 0.17f * k), u * (0.24f - 0.025f * k), SunGold, 0.55f - 0.08f * k)
  drawLine(Color(0xFF4A3520), c - back * (u * 0.55f), c + back * (u * 0.12f), u * 0.075f, StrokeCap.Round)
  drawLine(Color(0xFFFFF6DC), c - back * (u * 0.05f), c + back * (u * 0.22f), u * 0.07f, StrokeCap.Round)
}

// ---- Session 66: Archon Solarius ----

/** Where the light sits in each of his poses, in tiles from his feet as he faces right: his staff's sun, then the flame in his hand or the halo at his crest. */
private fun solariusLights(pose: SolariusPose): List<Offset> = when (pose) {
  SolariusPose.IDLE -> listOf(Offset(-0.95f, -2.68f))
  SolariusPose.SWEEP -> listOf(Offset(1.23f, -0.84f))
  SolariusPose.CHANNEL -> listOf(Offset(-0.9f, -2.86f), Offset(0.82f, -2.49f))
  SolariusPose.PHASE_TWO -> listOf(Offset(-1.16f, -2.17f), Offset(0f, -2.43f))
}
private val SolariusLights = SolariusPose.entries.map { solariusLights(it) }
private val SolariusFlare = Color(0xFFFFD873)

/**
 * Session 68: a many-posed boss ([BossPose]) in the pose the fight asks for. Each pose melts into the next ([com.example.froddom.engine.PoseTrack]): the new one
 * comes up over the old, which goes only then, so nobody is ever seen through. False until the sprites have loaded.
 */
internal fun DrawScope.drawPosedBoss(e: Enemy, f: SpriteFrame, feet: Offset, u: Float, sizeMul: Float, flash: Color): Boolean {
  val track = e.poses
  val k = track.blend
  var drawn = true
  if (k < 1f) drawn = drawSprite(SpriteId.boss(track.before), f, feet, u, sizeMul, flash, alpha = (2f - 2f * k).coerceIn(0f, 1f))
  drawn = drawSprite(SpriteId.boss(track.now), f, feet, u, sizeMul, flash, alpha = if (drawn) (2f * k).coerceIn(0f, 1f) else 1f) || drawn
  if (drawn) (track.now as? AeliraPose)?.let { drawAeliraLights(e, it, k, if (f.facingRight) 1f else -1f, feet, u) } // Session 69
  if (drawn) (track.now as? MalakorPose)?.let { drawMalakorLights(e, it, k, if (f.facingRight) 1f else -1f, feet, u) } // Session 70
  if (drawn) (track.now as? AurelionPose)?.let { drawAurelionLights(e, it, k, if (f.facingRight) 1f else -1f, feet, u) } // Session 71
  if (drawn) (track.now as? SolariusPose)?.let { drawSolariusLights(e, it, k, if (f.facingRight) 1f else -1f, feet, u) }
  return drawn
}

/** The Archon's lights breathe, and burn brighter as he channels. */
private fun DrawScope.drawSolariusLights(e: Enemy, pose: SolariusPose, k: Float, side: Float, feet: Offset, u: Float) {
  val power = (if (pose == SolariusPose.IDLE) 0.3f else 0.5f) + 0.08f * sin(e.animTime * 5f)
  for (at in SolariusLights[pose.ordinal]) {
    val c = feet + Offset(at.x * side, at.y) * u
    drawGlow(c, u * (0.55f + power), SolariusFlare, power * k)
    drawGlow(c, u * 0.3f, Color(0xFFFFF6D8), power * k)
  }
}
