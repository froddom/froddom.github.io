package com.example.froddom.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.SpriteFrame
import com.example.froddom.engine.SpritePose
import com.example.froddom.engine.SunstoneApproach
import com.example.froddom.engine.TrackKind
import com.example.froddom.engine.TrackTrap
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Session 60: Act III's look, and the Smooth-Patrolling Track Traps of both Acts. The ground is masonry and light; everything that stands on it or moves is a
 * sprite (raw_sprites/act3_spire_enemies.png and act3_track_props.png).
 */

private val Upright = SpriteFrame(SpritePose.IDLE, facingRight = true)

// ---- Golden limestone in full sun ----
private val FlagA = Color(0xFFE0CC9C)
private val FlagB = Color(0xFFDAC493)
private val FlagC = Color(0xFFE5D3A6)
private val FlagD = Color(0xFFD5BD8B)
private val FlagSeam = Color(0xFFC0A873)
private val Edge = Color(0xFFAE945F)
private val FlagLight = Color(0x55FFF3CF)
private val Course = arrayOf(Color(0xFFBC9A5E), Color(0xFFB29056), Color(0xFFC3A267), Color(0xFFAC8A50))
private val CourseSeam = Color(0xFF8A6C3E)
private val CourseLight = Color(0x50FFE9B8)
private val Coping = Color(0xFFE9D3A0)
private val CliffStone = arrayOf(Color(0xFFA58753), Color(0xFF9C7F4F), Color(0xFFAE905B))
private val CliffSeam = Color(0xFF7A6140)
/** The haze far below the cliff, and what the cliff's foot fades into. */
private val Haze = Color(0xFF9DB4BF)
private val HazePale = Color(0xFFB4C6CC)
private val SunGold = Color(0xFFFFC765)
private val WallShade = Color(0x3A4A3416)

/** One tile of the citadel: flags, a wall's courses under its battlements, the cliff under a floor's edge, or the bright haze below. */
internal fun DrawScope.drawSpireTile(ix: Int, iy: Int, h: Int, tl: Offset, u: Float) {
  val lx = ix - World.SPIRE_X.toInt()
  val sz = Size(u + 1f, u + 1f)
  when (SunstoneApproach.groundAt(lx, iy)) {
    SunstoneApproach.Ground.FLOOR -> {
      drawRect(FlagSeam, tl, sz)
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
      val flag = when ((if (quartered) h ushr 3 else slab ushr 4) % 4) { 0 -> FlagA; 1 -> FlagB; 2 -> FlagC; else -> FlagD }
      drawRect(flag, at, size)
      if (north) drawRect(FlagLight, at, Size(size.width, u * 0.04f))
      if ((h ushr 5) % 6 == 0) drawCircle(FlagSeam, u * 0.035f, tl + Offset(u * 0.3f, u * 0.62f), alpha = 0.6f)
      if ((h ushr 9) % 9 == 0) drawLine(FlagSeam, tl + Offset(u * 0.62f, u * 0.2f), tl + Offset(u * 0.44f, u * 0.55f), u * 0.022f, alpha = 0.7f)
      // The wall's shade on the flags at its foot, and a coping where the floor ends over the drop.
      if (SunstoneApproach.wallRow(lx, iy - 1) == 1) {
        drawRect(WallShade, tl, Size(u + 1f, u * 0.42f))
        drawRect(WallShade, tl, Size(u + 1f, u * 0.18f))
      }
      fun open(x: Int, y: Int) = SunstoneApproach.groundAt(x, y) != SunstoneApproach.Ground.FLOOR
      if (open(lx, iy + 1)) {
        drawRect(Coping, tl + Offset(0f, u * 0.74f), Size(u + 1f, u * 0.27f))
        drawRect(Edge, tl + Offset(0f, u * 0.72f), Size(u + 1f, u * 0.035f))
      }
      if (open(lx, iy - 1) && SunstoneApproach.wallRow(lx, iy - 1) == 0) {
        drawRect(Coping, tl, Size(u + 1f, u * 0.22f))
        drawRect(Edge, tl + Offset(0f, u * 0.22f), Size(u + 1f, u * 0.035f))
      }
      if (open(lx - 1, iy)) {
        drawRect(Coping, tl, Size(u * 0.22f, u + 1f))
        drawRect(Edge, tl + Offset(u * 0.22f, 0f), Size(u * 0.03f, u + 1f))
      }
      if (open(lx + 1, iy)) {
        drawRect(Coping, tl + Offset(u * 0.78f, 0f), Size(u * 0.23f, u + 1f))
        drawRect(Edge, tl + Offset(u * 0.76f, 0f), Size(u * 0.03f, u + 1f))
      }
    }
    SunstoneApproach.Ground.WALL -> {
      val row = SunstoneApproach.wallRow(lx, iy)
      if (row == SunstoneApproach.WALL_ROWS) {
        // The battlements: merlons a tile wide with the haze between, on a course of their own.
        val merlon = lx % 2 == 0
        val top = if (merlon) 0.12f else 0.58f
        drawRect(Course[(lx * 5 + 1) % 4], tl + Offset(0f, u * top), Size(u + 1f, u * (1f - top) + 1f))
        drawRect(Coping, tl + Offset(0f, u * top), Size(u + 1f, u * 0.15f))
        drawRect(CourseSeam, tl + Offset(0f, u * (top + 0.15f)), Size(u + 1f, u * 0.03f))
        if (merlon) drawRect(WallShade, tl + Offset(u * 0.86f, u * top), Size(u * 0.15f, u * 0.48f))
        return
      }
      // Two courses to a tile, every block its own shade, lit along its top edge.
      drawRect(CourseSeam, tl, sz)
      for (c in 0 until 2) {
        val course = iy * 2 + c
        val cut = if (course % 2 == 0) 0.5f else 0.0f
        val y = tl.y + u * (0.5f * c + 0.02f)
        fun block(x0: Float, x1: Float, id: Int) {
          val col = Course[((id * 7 + course * 13) and 0x7fffffff) % 4]
          drawRect(col, Offset(tl.x + u * x0, y), Size(u * (x1 - x0) + (if (x1 >= 1f) 1f else 0f), u * 0.465f))
          drawRect(CourseLight, Offset(tl.x + u * x0, y), Size(u * (x1 - x0), u * 0.05f))
        }
        if (cut > 0f) {
          block(0f, 0.485f, lx * 2)
          block(0.515f, 1f, lx * 2 + 1)
        } else {
          block(if (lx % 2 == 0) 0.03f else 0f, 1f, lx / 2 * 2 + 500)
        }
      }
      if (row == 1) drawRect(WallShade, tl + Offset(0f, u * 0.8f), Size(u + 1f, u * 0.2f + 1f))
    }
    SunstoneApproach.Ground.CLIFF -> {
      val row = SunstoneApproach.cliffRow(lx, iy)
      if (row == SunstoneApproach.CLIFF_ROWS) return // lost in the haze
      drawRect(CliffSeam, tl, sz)
      val shift = (h ushr 4) % 3 * 0.12f
      drawRect(CliffStone[(h ushr 7) % 3], tl, Size(u * (0.42f + shift), u * 0.94f))
      drawRect(CliffStone[(h ushr 10) % 3], tl + Offset(u * (0.46f + shift), 0f), Size(u * (0.54f - shift) + 1f, u * (0.55f + shift)))
      drawRect(CliffStone[(h ushr 13) % 3], tl + Offset(u * (0.46f + shift), u * (0.6f + shift)), Size(u * (0.54f - shift) + 1f, u * (0.4f - shift) + 1f))
      if (row == 1) drawRect(Color(0x66402C12), tl, Size(u + 1f, u * 0.3f))
      drawRect(Haze, tl, sz, alpha = ((row - 0.6f) / (SunstoneApproach.CLIFF_ROWS - 1f)).coerceIn(0f, 1f))
    }
    SunstoneApproach.Ground.SKY -> Unit // the open air (drawSpireSky)
  }
}

private fun floorDiv2(v: Int): Int = if (v >= 0) v / 2 else (v - 1) / 2

/** The bright haze far under the cliffs, with slow banks of cloud, laid down before the tiles: open air draws nothing over it. */
internal fun DrawScope.drawSpireSky(cam: Camera, time: Float) {
  drawRect(Haze)
  val u = cam.unit
  val w = size.width / u + 12f
  val h = size.height / u + 6f
  for (i in 0 until 16) {
    // Far below, so they slide by at half the pace of the stone; the wind takes them east.
    val x = ((i * 9.73f + time * (0.25f + i % 3 * 0.08f) - cam.center.x * 0.5f) % w + w) % w - 6f
    val y = ((i * 5.31f - cam.center.y * 0.5f) % h + h) % h - 3f
    val c = Offset(x * u, y * u)
    drawGlowOval(c, u * (4.2f + i % 4), u * (1.3f + i % 3 * 0.3f), HazePale, 0.85f)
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

/** The Sun-banners on the north walls, in the wind. */
internal fun bannerBodies(cam: Camera, time: Float, bodies: ArrayList<Pair<Float, DrawScope.() -> Unit>>) {
  for (b in SunstoneApproach.BANNERS) {
    val at = Vec2(World.SPIRE_X + b.x, b.y)
    if (cam.visible(at, 3f)) bodies += at.y to { drawBanner(cam.s(at) - Offset(0f, cam.unit * 2.2f), cam.unit, time + b.x * 0.61f) }
  }
}

/** One banner hung from [top]: the cloth is drawn in rows, each swung a little further than the one above, so it ripples like cloth. */
private fun DrawScope.drawBanner(top: Offset, u: Float, time: Float) {
  val name = SpriteId.SUN_BANNER.frameName(SpritePose.IDLE)
  val img = SpriteBank.images[name] ?: return
  val meta = SpriteManifest.frames[name] ?: return
  val s = u * 1.35f / meta.width
  val rows = 20
  val rowPx = meta.height / rows
  for (i in 0 until rows) {
    val y0 = i * rowPx
    val h = if (i == rows - 1) meta.height - y0 else rowPx
    // The pole and its finials (the first two rows) hold still.
    val k = ((i - 1.5f) / rows).coerceAtLeast(0f)
    val sway = u * k * (0.16f + 0.13f * sin(time * 2.1f - i * 0.33f) + 0.05f * sin(time * 5.3f - i * 0.7f))
    drawImage(
      img, IntOffset(0, y0), IntSize(meta.width, h),
      IntOffset((top.x + sway - meta.anchorX * s).roundToInt(), floor(top.y + y0 * s).toInt()), IntSize((meta.width * s).roundToInt(), (h * s).toInt() + 2),
      filterQuality = FilterQuality.Medium,
    )
  }
}

// ---- The lifts and the beacons ----

private val SealedLift = ColorFilter.tint(Color(0xFF7A7488), BlendMode.Modulate)
/** Juniper is Pip's cousin: the same sprite in a sun-warmed coat. */
internal val JuniperTint = ColorFilter.tint(Color(0xFFFFDFAE), BlendMode.Modulate)

internal fun DrawScope.drawSunLift(c: Offset, u: Float, time: Float, open: Boolean) {
  drawGlowOval(c + Offset(0f, u * 0.25f), u * 1.55f, u * 0.95f, Color(0xFF1E1208), 0.55f)
  drawDecal(SpriteId.SUNSTONE_LIFT, c, u * 2.5f, colorFilter = if (open) null else SealedLift)
  if (!open) return
  drawGlowOval(c - Offset(0f, u * 0.1f), u * 1.4f, u * 0.85f, SunGold, 0.34f + 0.1f * sin(time * 2.2f), BlendMode.Plus)
  for (i in 0 until 9) {
    val p = (time * 0.32f + i * 0.381f).let { it - floor(it) }
    drawGlow(c + Offset(u * 0.95f * sin(i * 2.4f), u * 0.35f * sin(i * 1.7f) - u * 1.9f * p), u * 0.12f, Color(0xFFFFE2A0), 0.75f * sin(p * PI.toFloat()))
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

/** The carved channel each one runs in, on the ground: dark, bevelled, with a round socket at either end. */
internal fun DrawScope.drawTrackGrooves(g: GameEngine, cam: Camera) {
  val u = cam.unit
  for (t in g.world.tracks) {
    if (!cam.visible(t.center, t.length / 2f + 2f)) continue
    val a = cam.s(t.from)
    val b = cam.s(t.to)
    val sun = t.kind == TrackKind.SUN_PENDULUM
    val kerb = if (sun) Color(0xFFF0DCAA) else Color(0xFF8C7F98)
    val lip = if (sun) Color(0xFF94743E) else Color(0xFF3A3245)
    val bed = if (sun) Color(0xFF6A4E26) else Color(0xFF1D1826)
    drawLine(lip, a, b, u * 0.7f, StrokeCap.Round)
    drawLine(kerb, a - Offset(0f, u * 0.02f), b - Offset(0f, u * 0.02f), u * 0.62f, StrokeCap.Round)
    drawLine(lip, a, b, u * 0.4f, StrokeCap.Round)
    drawLine(bed, a + Offset(0f, u * 0.02f), b + Offset(0f, u * 0.02f), u * 0.32f, StrokeCap.Round)
    if (sun) drawLine(SunGold, a, b, u * 0.05f, StrokeCap.Round, alpha = 0.55f + 0.15f * sin(g.time * 3f))
    for (end in listOf(a, b)) {
      drawCircle(kerb, u * 0.36f, end)
      drawCircle(lip, u * 0.27f, end)
      drawCircle(bed, u * 0.21f, end)
    }
    // The light (or the grit) that runs along with it.
    val p = cam.s(t.posAt(g.time))
    if (sun) drawGlowOval(p, u * 1.7f, u * 1.15f, SunGold, 0.5f) else drawGlowOval(p, u * 1.35f, u * 0.8f, Color(0xFFA57BFF), 0.3f)
  }
}

internal fun trackBodies(g: GameEngine, cam: Camera, bodies: ArrayList<Pair<Float, DrawScope.() -> Unit>>) {
  for (t in g.world.tracks) {
    val p = t.posAt(g.time)
    if (cam.visible(p, 3f)) bodies += p.y to { if (t.kind == TrackKind.GEODE_WHEEL) drawWheel(t, cam.s(p), cam.unit, g.time) else drawPendulum(t, cam.s(p), cam.unit, g.time) }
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

/** The Sunstone Pendulum: its blade skims the track, leaning into the way it goes, its shaft lost in the glare overhead. */
private fun DrawScope.drawPendulum(t: TrackTrap, c: Offset, u: Float, time: Float) {
  val name = SpriteId.SUN_PENDULUM.frameName(SpritePose.IDLE)
  val img = SpriteBank.images[name] ?: return
  val meta = SpriteManifest.frames[name] ?: return
  shadow(c, u * 0.75f)
  // Out at either end it hangs furthest over, as a pendulum does (across the view: along it, the blade only nears and draws away).
  val out = t.alongAt(time) / t.length * 2f - 1f
  val s = u * 1.6f / meta.width
  val shaft = IntSize(meta.width, (meta.height * 0.3f).toInt())
  withTransform({
    translate(c.x, c.y - u * 0.06f)
    rotate(-9f * out * abs(t.dir.x), pivot = Offset.Zero)
  }) {
    val w = (meta.width * s).roundToInt()
    val left = (-meta.anchorX * s).roundToInt()
    val top = (-meta.anchorY * s).roundToInt()
    val step = (shaft.height * s).roundToInt()
    for (k in 1..3) {
      drawImage(img, IntOffset.Zero, shaft, IntOffset(left, top - step * k), IntSize(w, step + 1), alpha = 0.8f - 0.25f * k, filterQuality = FilterQuality.Medium)
    }
    drawImage(img, IntOffset.Zero, IntSize(meta.width, meta.height), IntOffset(left, top), IntSize(w, (meta.height * s).roundToInt()), filterQuality = FilterQuality.Medium)
  }
  drawGlowOval(c - Offset(0f, u * 0.6f), u * 1.25f, u * 1.05f, SunGold, 0.4f + 0.08f * sin(time * 9f), BlendMode.Plus)
  // Embers left hanging in the air behind the blade.
  val back = t.dir * -t.headingAt(time)
  for (i in 0 until 7) {
    val p = (time * 1.5f + i * 0.143f).let { it - floor(it) }
    drawGlow(
      c + Offset(back.x, back.y) * (u * (0.4f + 1.1f * p)) + Offset(u * 0.35f * sin(i * 2.6f), -u * (0.25f + 0.5f * p + 0.1f * (i % 3))), u * 0.1f,
      Color(0xFFFFB347), 0.8f * (1f - p),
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
