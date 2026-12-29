package com.example.froddom.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.QuestBadge
import com.example.froddom.domain.QuestBadges
import com.example.froddom.domain.QuestGiver
import com.example.froddom.domain.QuestStage
import com.example.froddom.engine.Deepdelve
import com.example.froddom.engine.AttackKind
import com.example.froddom.engine.AiState
import com.example.froddom.engine.Area
import com.example.froddom.engine.Breakable
import com.example.froddom.engine.BossPose
import com.example.froddom.engine.CorvusFight
import com.example.froddom.engine.CorvusPose
import com.example.froddom.engine.KragPose
import com.example.froddom.engine.MinibossPoses
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EventStage
import com.example.froddom.engine.Wayside
import com.example.froddom.engine.WildPaths
import com.example.froddom.engine.WildEvent
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.FloatKind
import com.example.froddom.engine.FxKind
import com.example.froddom.domain.ChaseUnique
import com.example.froddom.domain.UniquePower
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hazard
import com.example.froddom.engine.BogPools
import com.example.froddom.engine.GuardianPose
import com.example.froddom.engine.HazardKind
import com.example.froddom.engine.Lair
import com.example.froddom.engine.MonsterRank
import com.example.froddom.engine.Npc
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.Obstacle
import com.example.froddom.engine.ShrineKind
import com.example.froddom.engine.SpriteAnimation
import com.example.froddom.engine.SpriteMotion
import com.example.froddom.engine.SpriteFrame
import com.example.froddom.engine.SpritePose
import com.example.froddom.engine.ObstacleKind
import com.example.froddom.engine.ProjectileKind
import com.example.froddom.engine.ScrapVortex
import com.example.froddom.engine.ScreenShake
import com.example.froddom.engine.Telegraph
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.LanternFlare
import com.example.froddom.engine.World
import com.example.froddom.engine.WallProp
import com.example.froddom.engine.WallPropKind
import com.example.froddom.engine.CavernRock
import com.example.froddom.engine.Zone
import com.example.froddom.engine.treeHeight
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Session 24: radians ↔ degrees for Canvas arcs (`java.lang.Math` is JVM-only; the web build has no JVM). */
internal fun degrees(rad: Double): Double = rad * (180.0 / kotlin.math.PI)
internal fun radians(deg: Double): Double = deg * (kotlin.math.PI / 180.0)

/**
 * Smooth-follow camera: world units → screen pixels. About 20 tiles across in landscape, 16 to 17 on an upright phone.
 *
 * Session 101: everything drawn goes through one projection whose origin ([left], [top]: where the world's corner lies) is a whole pixel. The ground's ready-painted squares
 * can only lie on whole pixels; with the creatures and props at fractions of one, the floor used to twitch under them whenever the view scrolled. The hero stands on whole pixels
 * as well ([hero]), and [follow] picks the origin that keeps them where they were on the screen ([held]): rounded each on its own, they would tremble by a pixel instead.
 */
class Camera {
  var center = Vec2(0f, 0f)
    set(value) { if (field != value) { field = value; place() } }
  var unit = 100f
    set(value) { if (field != value) { field = value; place() } }
  var width = 1f
    set(value) { if (field != value) { field = value; place() } }
  var height = 1f
    set(value) { if (field != value) { field = value; place() } }
  var left = 0
    private set
  var top = 0
    private set
  private var lastTime = -1f
  private var lastAim = Vec2(0f, 0f)
  private var lastHero = Vec2(0f, 0f)

  init { place() }

  private fun place() {
    left = origin(width, center.x, unit)
    top = origin(height, center.y, unit)
  }

  fun follow(target: Vec2, world: World, size: Size, time: Float) {
    val x = left
    val y = top
    val same = size.width == width && size.height == height && unit == unitFor(width, height)
    width = size.width
    height = size.height
    unit = unitFor(size.width, size.height)
    val first = lastTime < 0f
    val dt = (time - lastTime).coerceIn(0f, 0.1f)
    lastTime = time
    // Session 18: on screens taller than the 12.5-tile design height (16:9 compact phones), Oakhaven's camera
    // leans north into the spare rows (≤ 1.5 tiles; 1.35 on 16:9), so the top HUD never covers the square's northern plates.
    val spareRows = ((height / unit - 12.5f) / 2f).coerceIn(0f, 1.5f)
    val aim = if (spareRows > 0f && world.zoneAt(target) == com.example.froddom.engine.Zone.OAKHAVEN_WATCH) target - Vec2(0f, spareRows) else target
    var c = if (first) aim else aim - Vec2(trail(lastAim.x - center.x, aim.x - lastAim.x, dt), trail(lastAim.y - center.y, aim.y - lastAim.y, dt))
    if (center.dist(aim) > 12f) c = aim // teleports (respawn)
    lastAim = aim
    val halfW = width / unit / 2f
    val halfH = height / unit / 2f
    // Stay inside the area the hero is in (overworld or crypts), so the other never peeks in.
    val area = world.areaAt(target)
    // Session 25: never an empty range (a lair narrower than a wide phone-browser view used to throw every frame).
    c = area.clampView(c, halfW, halfH)
    val old = center
    center = c
    if (!first && same && old.dist(c) < 2f) {
      left = held(x, exact(width, old.x, unit), exact(width, c.x, unit), pixel(lastHero.x), pixel(target.x))
      top = held(y, exact(height, old.y, unit), exact(height, c.y, unit), pixel(lastHero.y), pixel(target.y))
    }
    lastHero = target
  }

  /** Draws with the view nudged by [by] tiles (Session 26's screen-shake); it is back to the pixel afterwards. */
  fun nudged(by: Vec2, draw: () -> Unit) {
    if (by == Vec2.ZERO) return draw()
    val still = center
    val x = left
    val y = top
    center = still + by
    draw()
    center = still
    left = x
    top = y
  }

  private fun pixel(at: Float): Int = (at.toDouble() * unit).roundToInt()
  /** Where the hero at [p] is drawn: on a whole pixel, like the ground. */
  fun hero(p: Vec2) = Offset((pixel(p.x) + left).toFloat(), (pixel(p.y) + top).toFloat())

  fun sx(x: Float) = (x.toDouble() * unit + left).toFloat()
  fun sy(y: Float) = (y.toDouble() * unit + top).toFloat()
  fun s(p: Vec2) = Offset(sx(p.x), sy(p.y))
  /** Session 24: the world point under screen pixel ([px], [py]) (desktop click-to-move). */
  fun toWorld(px: Float, py: Float) = Vec2((px - left) / unit, (py - top) / unit)
  fun visible(p: Vec2, margin: Float = 3f): Boolean {
    val halfW = width / unit / 2f + margin
    val halfH = height / unit / 2f + margin
    return abs(p.x - center.x) < halfW && abs(p.y - center.y) < halfH
  }

  companion object {
    /** An upright phone with its browser's bars showing is about this many times as tall as wide, and a bare one [TALL]. */
    private const val UPRIGHT = 1.6f
    private const val TALL = 2.4f
    /** How fast the camera closes on the hero: they walk about a seventh of a second ahead of it. */
    private const val PULL = 7f

    /** Session 101: the whole pixel at which the world's edge lies along a side [size] pixels long with [middle] in the middle of it. */
    fun origin(size: Float, middle: Float, unit: Float): Int = exact(size, middle, unit).let { if (it.isFinite()) it.roundToInt() else 0 }
    private fun exact(size: Float, middle: Float, unit: Float): Double = size / 2.0 - middle.toDouble() * unit

    /**
     * Session 101: the next origin after [last], as the exact one goes [from] → [to] and the hero's pixel in the world [was] → [now]: the one that leaves the hero where they are on
     * the screen, if it is within a pixel of the exact one. A view at rest (at an area's edge) stays at rest, whoever walks about in it.
     */
    internal fun held(last: Int, from: Double, to: Double, was: Int, now: Int): Int {
      if (!to.isFinite()) return 0
      val want = if (abs(to - from) < 0.01) last else last + was - now
      return want.coerceIn(ceil(to - 1.0).toInt(), floor(to + 1.0).toInt())
    }

    /**
     * Session 101: how far behind the camera is, having been [behind] when the hero set off and gone after them for [dt] seconds while they walked [step]. This is exact, however the
     * time is cut into frames, so a walking hero stays put on the screen; one pull a frame left them further ahead after a short frame than after a long one, which twitched.
     */
    internal fun trail(behind: Float, step: Float, dt: Float): Float {
      if (dt <= 0f) return behind + step
      val left = exp(-PULL * dt)
      return behind * left + step / (PULL * dt) * (1f - left)
    }

    /** Pixels a tile on a [width] × [height] view. */
    fun unitFor(width: Float, height: Float): Float {
      val whole = minOf(width / 27f, height / 12.5f)
      return if (width < height) whole * uprightZoom(height / width) else whole
    }

    /**
     * Session 91: how much closer the camera stands on a view [aspect] times as tall as wide, where 27 tiles across would leave each a few pixels wide.
     * From 1 at a square it grows to 1.55 at [UPRIGHT] and on to 1.65 at [TALL], without a jump anywhere, so turning or resizing a window never does either.
     */
    fun uprightZoom(aspect: Float): Float = when {
      aspect <= 1f -> 1f
      aspect <= UPRIGHT -> 1f + 0.55f * (aspect - 1f) / (UPRIGHT - 1f)
      else -> 1.55f + 0.1f * ((aspect - UPRIGHT) / (TALL - UPRIGHT)).coerceAtMost(1f)
    }
  }
}

private val GrassA = Color(0xFF4E7A35)
private val GrassB = Color(0xFF557F39)
private val GrassC = Color(0xFF486F31)
/** Session 29: the sunnier grass of a glade. */
private val GladeA = Color(0xFF678D3F)
private val GladeB = Color(0xFF6E9443)
private val GladeC = Color(0xFF60853B)
private val YardA = Color(0xFF9C7A4C)
private val YardB = Color(0xFF94724A)
private val Blight = Color(0xFF4A3A4F)
private val Dirt = Color(0xFFA8844E)
/** Session 27: the paths' layers, widest first: trodden grass, the inked edge, dirt, the worn middle. */
private val TrailLayers = listOf(2.3f to Color(0xFF5A6A33), 2.02f to Color(0xFF6E5430), 1.78f to Dirt, 0.95f to Color(0xFFB08C56))
/** Session 30: the dark leaf-litter under the dense thickets. */
private val ThicketA = Color(0xFF2E4423)
private val ThicketB = Color(0xFF2A3F21)
/** Opaque, so overlapping dabs leave no rings. */
private val ThicketHem = Color(0xFF3C5A2B)
private val ThicketC = Color(0xFF324826)
private val ReturnBlue = Color(0xFF6FB8FF)
private val Log = Color(0xFF7A5230)
private val LogDark = Color(0xFF4E321B)

private fun hash(x: Int, y: Int): Int {
  var h = x * 374761393 + y * 668265263
  h = (h xor (h ushr 13)) * 1274126177
  return h xor (h ushr 16)
}

/**
 * Draws the whole scene for one frame. Session 25: when the view is wider (or taller) than the hero's area (a 28-tile
 * boss lair on a wide phone browser), the camera centres on the area; the margins beyond it are painted dark and
 * everything else is clipped to the area, so the neighbouring lair never shows through.
 */
fun DrawScope.drawWorld(g: GameEngine, cam: Camera, tm: TextMeasurer, hudRects: Collection<Rect> = emptyList(), shake: Boolean = true) {
  // Session 26: the micro screen-shake nudges the camera for this frame's drawing only (follow and taps never see it).
  // Session 32: exactly zero with the Screen Shake option off.
  cam.nudged(ScreenShake.current(shake, g.time, g.pos, g.effects, g.floats)) { drawWorldAt(g, cam, tm, hudRects) }
}

private fun DrawScope.drawWorldAt(g: GameEngine, cam: Camera, tm: TextMeasurer, hudRects: Collection<Rect>) {
  val a = g.world.areaAt(g.pos)
  val left = cam.sx(a.left).coerceAtLeast(0f)
  val top = cam.sy(a.top).coerceAtLeast(0f)
  val right = cam.sx(a.right).coerceAtMost(size.width)
  val bottom = cam.sy(a.bottom).coerceAtMost(size.height)
  if (left <= 0f && top <= 0f && right >= size.width && bottom >= size.height) {
    drawScene(g, cam, tm, hudRects)
  } else {
    drawRect(OutsideArea)
    clipRect(left, top, right, bottom) { drawScene(g, cam, tm, hudRects) }
  }
}

/** Session 25: the margin beyond a narrow area (see [drawWorld]). */
private val OutsideArea = Color(0xFF0B0A0E)

private fun DrawScope.drawScene(g: GameEngine, cam: Camera, tm: TextMeasurer, hudRects: Collection<Rect>) {
  val u = cam.unit
  // Session 25: only the hero's own area's NPCs (and plates, which are kept on screen and could otherwise slide in).
  val heroArea = g.world.areaAt(g.pos)
  val ink = Stroke(width = u * 0.055f)
  val inCrypt = g.zone.underground
  val onOverworld = g.world.areaAt(g.pos) == g.world.overworld
  drawGround(g.world, cam, g.time)
  if (inCrypt) drawBrazierPools(g.world, cam, g.time)
  if (onOverworld) drawLanternPools(g.world.lanterns, cam, g.time)
  // Session 86: the waystones' daises are painted with the ground, but for those a fire shines on: they lie over its light.
  for (i in g.world.firelitWaysides) g.world.waysides[i].let { w -> if (g.world.areaAt(w.stone) == heroArea) drawWayside(w.stone, g.world.waysideSteps[i], cam) }

  // Ground-level effects: hex runes, telegraphs, loot
  for (h in g.hexFields) {
    val c = cam.s(h.pos)
    val pulse = 0.85f + 0.15f * sin(g.time * 6f)
    drawCircle(Color(0x5540A040), h.radius * u * pulse, c)
    drawCircle(Color(0xFF7FD860), h.radius * u * pulse, c, style = Stroke(u * 0.06f))
    for (i in 0 until 6) {
      val a = i / 6f * 2f * PI.toFloat() + g.time
      val p = c + Offset(cos(a), sin(a)) * (h.radius * u * 0.6f)
      drawThorn(p, u * 0.35f, a)
    }
  }
  // Session 56: a Void-Root Snare: violet and teal light creeping over the ground, motes sinking back into the middle.
  for (sn in g.snares) {
    val c = cam.s(sn.pos)
    val a = ((sn.total - sn.timeLeft) / 0.25f).coerceIn(0f, 1f) * (sn.timeLeft / 0.8f).coerceIn(0f, 1f)
    drawGlowOval(c, sn.radius * u * 1.15f, sn.radius * u * 0.95f, Color(0xFF7A3FD0), 0.55f * a)
    drawGlowOval(c, sn.radius * u * 0.6f, sn.radius * u * 0.48f, Color(0xFF4FE0D0), 0.35f * a)
    for (i in 0 until 14) {
      val p = (g.time * 0.45f + i * 0.37f) % 1f
      val ang = i * 2.4f + p * 1.6f
      val d = sn.radius * u * (1f - p)
      drawCircle(Color(if (i % 3 == 0) 0xFF7FF0E0 else 0xFFB98CFF).copy(alpha = a * sin(p * PI.toFloat())), u * 0.055f, c + Offset(cos(ang) * d, sin(ang) * d * 0.8f))
    }
  }
  // Session 56: the Oakhaven Sun-Lantern's light round its bearer, reaching past the ring it sears.
  if (UniquePower.SUN_LANTERN in g.powers && !g.heroDead) {
    drawGlow(cam.s(g.pos), u * GameEngine.SEAR_RADIUS * 1.7f, Color(0xFFFFC765), 0.3f + 0.03f * sin(g.time * 5.1f))
  }
  // Session 21: the Weasel's Smoke & Cloak cloud: drifting plum-grey puffs that thin out as it fades.
  for (sm in g.smokes) {
    val c = cam.s(sm.pos)
    val a = ((sm.total - sm.timeLeft) / 0.25f).coerceIn(0f, 1f) * (sm.timeLeft / 0.8f).coerceIn(0f, 1f)
    drawCircle(Color(0xFF6E5A72).copy(alpha = 0.22f * a), sm.radius * u, c)
    for (i in 0 until 11) {
      val ang = i / 11f * 2f * PI.toFloat() + g.time * (if (i % 2 == 0) 0.35f else -0.25f)
      val d = sm.radius * u * (0.35f + 0.5f * ((i * 37) % 10) / 10f)
      val pr = u * (0.55f + 0.18f * sin(g.time * 1.7f + i))
      drawCircle(Color(if (i % 3 == 0) 0xFF8E7A94 else 0xFFB3A7B8).copy(alpha = 0.33f * a), pr, c + Offset(cos(ang) * d, sin(ang) * d * 0.7f - u * 0.3f))
    }
    drawCircle(Color(0xFF4A2E4E).copy(alpha = 0.5f * a), sm.radius * u, c, style = Stroke(u * 0.04f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(u * 0.3f, u * 0.2f), g.time * u)))
  }
  // Session 6: the Paladin's Sanctuary Ward, a ring of consecrated golden ground.
  for (w in g.wards) {
    val c = cam.s(w.pos)
    val fadeIn = ((w.total - w.timeLeft) / 0.3f).coerceIn(0f, 1f)
    val fadeOut = (w.timeLeft / 0.6f).coerceIn(0f, 1f)
    val a = fadeIn * fadeOut
    drawCircle(Color(0xFFFFD866).copy(alpha = 0.22f * a), w.radius * u, c)
    drawCircle(Palette.Gold.copy(alpha = 0.9f * a), w.radius * u, c, style = Stroke(u * 0.08f))
    drawCircle(Color(0xFFFFF3C0).copy(alpha = 0.5f * a), w.radius * u * 0.7f, c, style = Stroke(u * 0.04f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(u * 0.25f, u * 0.18f), g.time * u)))
    for (i in 0 until 4) {
      val ang = i / 4f * 2f * PI.toFloat() + g.time * 0.6f
      val p = c + Offset(cos(ang), sin(ang)) * (w.radius * u * 0.85f)
      drawLine(Palette.Gold.copy(alpha = a), p - Offset(0f, u * 0.22f), p + Offset(0f, u * 0.22f), u * 0.07f)
      drawLine(Palette.Gold.copy(alpha = a), p - Offset(u * 0.15f, u * 0.06f), p + Offset(u * 0.15f, -u * 0.06f), u * 0.07f)
    }
  }
  // Session 38: an Ember-Step's trail: little fires along the way the hero went, guttering out together.
  for (t in g.embers) {
    val fade = (t.timeLeft / 0.8f).coerceIn(0f, 1f)
    val n = (t.from.dist(t.to) / 0.6f).toInt()
    for (i in 0..n) {
      val c = cam.s(if (n == 0) t.to else t.from + (t.to - t.from) * (i.toFloat() / n))
      drawCircle(Color(0xFFFF7A1A).copy(alpha = 0.22f * fade), u * GameEngine.EMBER_WIDTH * 0.35f, c)
      drawFlame(c + Offset(0f, u * 0.12f), u * (0.45f + 0.12f * ((i * 7) % 3)) * (0.4f + 0.6f * fade), g.time + i * 0.7f)
    }
  }
  // Session 40: blight bog puddles (scenery) in the Hollow, the Causeway's fen and the Abbey's halls.
  if (BogPools.lieIn(g.zone) || g.zone == Zone.OAKHAVEN_WATCH) {
    val halfW = cam.width / u / 2f + 2f
    val halfH = cam.height / u / 2f + 2f
    BogPools.forEach(g.world, cam.center.x - halfW, cam.center.y - halfH, cam.center.x + halfW, cam.center.y + halfH) { p ->
      if (g.world.areaAt(p.pos) == heroArea) drawBogPool(p, cam.s(p.pos), u, g.time)
    }
  }
  for (p in g.world.slagPools) if (cam.visible(p.pos)) drawSlagPool(p, cam.s(p.pos), u, g.time)
  if (g.zone == Zone.STAR_VISION) g.world.visionExtras.let { x -> // Session 77: what a blueprint lays
    for (p in x.slag) if (cam.visible(p.pos)) drawSlagPool(p, cam.s(p.pos), u, g.time)
    for (p in x.bog) if (cam.visible(p.pos)) drawBogPool(p, cam.s(p.pos), u, g.time)
    drawVents(g, cam)
    for (p in g.world.visionPads) if (cam.visible(p.at, 2f)) drawWaystonePad(p, cam, g.time, g.pos) // Session 99
  }
  // Session 45: warm lantern pools and mushroom glow on the cavern floor.
  if (g.zone.isDeep) drawCaveLight(g, cam, above = false)
  if (g.zone.isDeep && g.zone != Zone.DEEPDELVE_HOLD) drawCavernWallLight(g, cam, above = false)
  drawDungeonAlcoves(g.world, g.zone, cam, g.time) // Session 79
  // Session 39: the timed floor traps.
  if (g.zone == Zone.HOLLOW_THRONE) drawThroneIslands(g, cam)
  if (g.zone == Zone.SUNSTONE_SUMMIT) drawAstrolabes(cam, g.time) // Session 65
  if (g.zone == Zone.STAR_CROWN_OBSERVATORY) drawAstrolabes(cam, g.time, starry = true) // Session 71
  else if (g.zone.isAstral) { drawOrreries(cam, g.time); if (g.zone == Zone.ASTRAL_CAUSEWAY) drawFissures(g, cam) else drawWells(g, cam) } // Session 69
  drawTraps(g, cam)
  if (g.zone == Zone.PROVING_GROUND) drawProvingSigns(g, cam, tm)
  // A Scrap-Vortex is centred on the Foreman but reaches 12 tiles out (Session 39: a Void-Lantern Wave spans the Court), so they are drawn whenever they exist.
  drawDomes(g, cam, above = false) // Session 71
  g.standardHold?.let { drawHoldRing(it, cam, g.time) } // Session 89
  for (h in g.hazards) if (h.kind == HazardKind.SCRAP_RING || h.kind == HazardKind.VOID_WAVE || h.kind == HazardKind.STAR_BEAM || h.kind == HazardKind.BRASS_BEAM || cam.visible(h.pos, 5f)) {
    if (h.kind == HazardKind.SEISMIC_FISSURE) drawFissure(h, g.world, cam, g.time) else drawHazard(h, cam, g.time)
  }
  drawVaneWard(g, cam)
  for (e in g.enemies) {
    if (e.veiled) {
      // Session 13: Vane's 0.5 s Shadow-Step arrival: a violet ring closing on the spot he will step out of.
      val c = cam.s(e.veilTarget)
      val p = 1f - e.veilTimer / GameEngine.STEP_VEIL
      drawCircle(Color(0x559B3ACF), u * 1.4f, c)
      drawCircle(Color(0xFFC77DFF), u * (2.4f - 1.2f * p), c, style = Stroke(u * 0.09f))
      continue
    }
    val t = e.telegraph() ?: continue
    drawTelegraph(t, cam)
    // Session 60: the falcon stooping out of the sun, and the bell's hum gathering under its hammer.
    if (e.pendingAttack == AttackKind.HEAVEN_TOUCH) drawHeavens(e.pendingTarget, t.progress, cam) // Session 71
    if (e.pendingAttack == AttackKind.STAR_LANCE) drawLanceEdge(e, t.progress, cam)
    if (e.pendingAttack == AttackKind.SUN_DIVE) drawSunGlint(e.pendingTarget, t.progress, cam)
    if (e.pendingAttack == AttackKind.BELL_SHOCKWAVE) drawBellHum(e.pos, Enemy.BELL_RADIUS, t.progress, cam)
    if (e.pendingAttack == AttackKind.BELL_CHIME) drawBellHum(e.pos, CorvusFight.CHIME_RADIUS, t.progress, cam) // Session 61
  }
  for (d in g.drops) {
    if (!cam.visible(d.pos) || !g.lootVisible(d)) continue
    val c = cam.s(d.pos)
    // Session 26: every drop sits on its own contact shadow; Rare, Set and Relic gear sends up a pillar of light.
    shadow(c + Offset(0f, u * 0.12f), u * (if (d.item != null) 0.34f else 0.26f))
    if (d.token != null) {
      drawQuestToken(c, u, d.token, g.time + d.id)
    } else if (d.offering != null) {
      drawGlow(c + Offset(0f, -u * 0.25f), u * 0.7f, Color(d.offering.color), 0.5f)
      drawOffering(d.offering, c + Offset(0f, -u * 0.25f), u * 0.8f)
    } else if (d.orb != null) {
      drawOrbDrop(c, u, Color(d.orb.color), g.time + d.id)
    } else if (d.item == null && d.shards > 0) {
      drawShardCrystal(c, u * 0.22f, g.time)
    } else if (d.item == null) {
      for (i in 0 until 3) drawCircle(Palette.Gold, u * 0.12f, c + Offset((i - 1) * u * 0.12f, -i * u * 0.04f))
      drawCircle(Palette.Ink, u * 0.12f, c, style = Stroke(u * 0.03f))
    } else {
      // Session 35: a Woodland Wanderer's base stands in starlight, as tall as a Relic, whatever its rarity (Session 39: a Rift Base in violet).
      val rareBase = d.item.isRareBase
      val riftBase = d.item.isRiftBase
      val rune = d.item.rune
      val unique = ChaseUnique.of(d.item)
      val col = if (rareBase) StarTeal else if (riftBase) RiftViolet else Color(rune?.color ?: d.item.rarity.color)
      val pillar = if (rareBase || riftBase || rune != null) lootPillarHeight(com.example.froddom.domain.Rarity.RELIC) else lootPillarHeight(d.item.rarity)
      if (d.isChase) {
        // Session 55: a jackpot's pillar is light over the whole scene, drawn after the bodies.
      } else if (pillar > 0f) {
        drawLootPillar(c, u, col, pillar, d.age, g.time + d.id)
      } else {
        val beam = (1f - (d.age / 1.2f).coerceAtMost(1f)) * 0.6f + 0.25f
        drawRect(col.copy(alpha = beam * 0.5f), Offset(c.x - u * 0.08f, c.y - u * 1.6f), Size(u * 0.16f, u * 1.6f))
      }
      if (rune != null) drawRune(rune, c + Offset(0f, -u * 0.2f), u * 0.62f) else if (d.item.crest != null) drawCrest(d.item.crest.tier, c + Offset(0f, -u * 0.25f), u * 0.8f)
      else if (d.item.lens != null) drawLens(d.item.lens, c + Offset(0f, -u * 0.25f), u * 0.8f)
      else if (unique != null) drawUnique(unique, c + Offset(0f, -u * 0.25f), u * 0.8f) else drawItemGlyph(d.item.slot.ordinal, c, u * 0.3f, col)
      if (rareBase) drawRareBaseSparkles(c, u, g.time + d.id)
      // Session 14 Loot Filter: the hero's preferred class base wears a pulsing gold star over its beam.
      if (g.lootHighlighted(d)) drawClassBaseStar(c + Offset(0f, -u * 1.85f), u * 0.26f, g.time + d.id)
    }
  }

  // Y-sorted bodies
  // Session 12: every quest-giver wears a gold "?" (something to hand in) or "!" (something on offer),
  // covering their side quests as well as the Elder's main chain and Blighted Hunts.
  val badges = townBadges(g.hero)
  val cryptOpen = g.hero.cryptUnlocked
  val bodies = ArrayList<Pair<Float, DrawScope.() -> Unit>>(128)
  // Session 29: the obstacle grid hands over only the trunks and stones on screen, however large the region.
  g.world.grid.forNear(cam.center.x, cam.center.y, cam.width / u / 2f + 4f, cam.height / u / 2f + 4f) { o ->
    if (cam.visible(o.pos, 4f)) bodies += o.pos.y to { drawObstacle(o, cam, ink, g.time, if (g.heroDead) null else g.pos, (o.kind == ObstacleKind.HEDGE || o.kind == ObstacleKind.THORNS) && g.world.blighted(o)) }
  }
  // Session 50: the old mine workings set into the caverns' walls.
  if (g.zone.isDeep) for (w in g.world.wallProps) if (w.zone == g.zone && cam.visible(w.pos, 3f)) bodies += w.pos.y to { drawWallProp(w, cam.s(w.pos), u) }
  // Session 33: the hedgerows along the King's Highroad and round Vane's Court.
  if (g.zone == Zone.KINGS_HIGHROAD || g.zone == Zone.INQUISITORS_COURT) {
    for (p in g.world.hedgerows.pieces) if (cam.visible(p.feet, 2.5f) && !hidesCourtPlaza(p)) bodies += p.sort to { drawHedge(p, cam.s(p.feet), u, g.time, if (g.heroDead) null else g.pos) }
  }
  // Session 49: a sealed arena's gate: the hand-inked portcullis, one leaf to each tile of the corridor.
  for (lair in Lair.entries) if (g.world.isSealed(lair)) g.world.lair(lair).let { l ->
    for (iy in l.gateTop until l.gateBottom) Vec2(l.gateX + 0.5f, iy + 0.98f).let { at -> if (cam.visible(at, 2f)) bodies += at.y to { drawSealedGate(cam.s(at), u, 0.95f) } }
  }
  // Session 39: the braziers that feed the fire-jet traps.
  trapBodies(g, cam, bodies)
  trackBodies(g, cam, bodies) // Session 60
  if (g.zone.isSpire || g.zone.isAstral) bannerBodies(cam, g.time, bodies)
  if (g.zone == Zone.CLOCKWORK_BELFRY) greatBellBody(g, cam, bodies)
  if (g.zone == Zone.SUNSTONE_SUMMIT) sunstoneThroneBody(g, cam, bodies) // Session 65
  if (g.zone == Zone.STAR_CROWN_OBSERVATORY) starThroneBody(g, cam, bodies) // Session 71
  // Session 32: the braziers along the walls.
  if (inCrypt) for (t in g.world.torches) if (cam.visible(t)) g.world.brazierFeet(t).let { at -> bodies += at.y to { drawBrazier(cam.s(at), u, g.time, t.x) } }
  // Session 27: a broken heap lies flat, so whoever stands on it is drawn over it.
  for (b in g.world.breakables) if (cam.visible(b.pos) && (!b.broken || b.heapAlpha(g.time) > 0f || g.time - b.brokenAt < Breakable.BURST_SECONDS)) bodies += (if (b.broken) b.pos.y - 0.5f else b.pos.y) to { drawBreakable(b, cam.s(b.pos), u, g.time) }
  for ((idx, n) in g.world.npcs.withIndex()) {
    if (!cam.visible(n.pos) || g.world.areaAt(n.pos) != heroArea) continue
    if (n.kind == NpcKind.PIP && !g.pipAtHome()) continue
    val active = npcActive(g, n)
    val variant = if (n.kind == NpcKind.SHRINE) n.variant else n.id
    val greet = g.npcGreet[idx] ?: 99f
    // Town folk turn to face the hero when they are near.
    val faceRight = if (g.pos.dist(n.pos) < 7f) g.pos.x >= n.pos.x else true
    val near = !g.heroDead && g.pos.dist(n.pos) < PROP_NEAR
    val event = g.eventOf(n)
    if (event != null) {
      bodies += n.pos.y to { drawWildEvent(event, cam.s(n.pos), u, ink, g.time) }
      continue
    }
    // Session 60: a lift lies flat: whoever stands on it is drawn over it.
    val flat = n.kind == NpcKind.SUNSTONE_LIFT || n.kind == NpcKind.RETURN_LIFT || n.kind == NpcKind.STARLIGHT_LIFT || n.kind == NpcKind.STARLIGHT_RETURN
    bodies += (if (flat) n.pos.y - 1.2f else n.pos.y) to { drawNpc(n.kind, cam.s(n.pos), u, ink, g.time, cryptOpen, active, variant, greet, faceRight, near, mirror = g.world.leadsWest(n)) }
  }
  // Session 31: the palisade, piece by piece, so bodies pass behind and in front of it (the east gatehouse is the tallest, 4.9 tiles).
  if (onOverworld) for (p in g.world.palisade.pieces) if (cam.visible(p.feet, 5.5f)) bodies += p.sort to { drawPalisadePiece(p, cam.s(p.feet), u, g.time, if (g.heroDead) null else g.pos) }
  for (e in g.enemies) if (e.alive && !e.veiled && cam.visible(e.pos)) bodies += e.pos.y to { drawEnemy(e, cam, g.isHunted(e)) }
  if (!g.heroDead) bodies += g.pos.y to { drawHero(g, cam, ink) }
  // Session 45: Pip on the Fungal Wilds road, lantern held high.
  g.escort?.let { e -> if (g.zone == Zone.FUNGAL_WILDS && cam.visible(e.pos)) bodies += e.pos.y to { drawEscortPip(g, e, cam) } }
  g.pipFarewell?.let { f -> if (cam.visible(f.pos)) bodies += f.pos.y to { drawPipFarewell(g, f, cam) } }
  bodies.sortBy { it.first }
  bodies.forEach { it.second(this) }
  // Session 55: Exalts, Crown-Runes and Rift Crests, seen from the edge of the screen and through any fight.
  for (d in g.drops) if (d.isChase && g.lootVisible(d) && cam.visible(d.pos, CHASE_PILLAR)) drawChasePillar(cam.s(d.pos), u, d.age, g.time + d.id)
  if (onOverworld) drawLanternHalos(g.world.lanterns, cam, g.time)
  // Session 45: Krag's geode-fed ward, and the gloom of the Fungal Wilds closing round Pip's lantern.
  if (g.zone == Zone.CRYSTAL_GALLERIES) drawGeodeWard(g, cam)
  if (g.zone == Zone.HOLLOW_THRONE) drawTendrilWard(g, cam)
  if (g.zone.isSpire) drawSpireAir(cam, g.time)
  if (g.zone.isAstral) drawStarfallAir(cam, g.time) // Session 69
  drawTempest(g, cam) // Session 71
  drawDomes(g, cam, above = true)
  if (g.zone.isDeep) drawCaveLight(g, cam, above = true)
  if (g.escort != null && g.zone == Zone.FUNGAL_WILDS) {
    drawGloom(g, cam)
    drawLanternFlare(g, cam)
  }

  // Session 26: melee swings and the hero's blows landing (a slain creature still shows the blow that felled it).
  for (e in g.enemies) {
    if (!cam.visible(e.pos)) continue
    if (e.alive && !e.veiled) drawEnemySwing(e, g, cam)
    drawImpact(e, g.time, cam)
  }
  // Session 43: each creature's overhead group (champion plate or name label, health bar, status pips) is drawn together, nearer creatures
  // last, and moves as one by labelShift: a neighbour's label never hides another's pips. Bosses have no overhead bar (the HUD carries it),
  // but their statuses still show over their heads.
  overheads.clear()
  for (e in g.enemies) if (!e.veiled && cam.visible(e.pos) && (e.showsHealthBar || e.showsNameTag || e.showsNameLabel || (e.alive && e.hasStatus))) overheads += e
  overheads.sortBy { it.pos.y }
  for (e in overheads) {
    val shift = if (e.showsHealthBar) labelShift(e, cam, tm, hudRects) else Offset.Zero
    if (e.showsHealthBar) drawEnemyHealthBar(e, cam, shift)
    // Champion name plates: gold for Named Rares, blue for Magic packs, with their modifiers (Session 36: an elite's tag and bar step clear of the HUD).
    if (e.showsNameTag) drawChampionPlate(e, cam, tm, hudRects)
    // Session 40: every other creature in a fight wears a small name label over its bar.
    if (e.showsNameLabel) drawCreatureLabel(e, cam, tm, hudRects)
    if (e.hasStatus && e.alive) drawStatusPips(e, cam, shift, g.time)
  }
  // Session 35: the "Rare Base" tag over a Wanderer's trophy on the ground.
  for (d in g.drops) if ((d.item?.isRareBase == true || d.item?.isRiftBase == true) && cam.visible(d.pos)) drawRareBaseTag(d.item, cam.s(d.pos), cam.unit, tm, hudRects)

  // NPC name plates. Session 18: badges are placed after every plate (the compact square packs plates close).
  val plateRects = ArrayList<Rect>()
  val pendingBadges = ArrayList<Triple<QuestBadge, Offset, Rect?>>()
  for (n in g.world.npcs) {
    if (!cam.visible(n.pos) || g.world.areaAt(n.pos) != heroArea) continue
    if (n.kind == NpcKind.TREASURE_CHEST && n.id in g.openedChests) continue
    if (n.kind == NpcKind.SHRINE && n.id in g.usedShrines) continue
    if (n.kind == NpcKind.PIP && !g.pipAtHome()) continue
    val event = g.eventOf(n)
    if (event?.stage == EventStage.LOOTED) continue
    if (n.kind in GameEngine.THRONE_PORTALS && !g.throneOpen(n.kind)) continue // Session 96: only a throne until its master has fallen
    // Someone past the edge of the screen has no plate to push in over a neighbour's; a way out keeps its own.
    if (!isWayOut(n.kind) && (cam.sx(n.pos.x) < -u * 0.4f || cam.sx(n.pos.x) > size.width + u * 0.4f)) continue
    val label = plateLabel(g, n)
    val plateColor = when (n.kind) {
      NpcKind.WAYSTONE -> Color(0xFF9FEFFF)
      NpcKind.FIELD_PORTAL, NpcKind.RETURN_PORTAL -> Color(0xFFA9D4FF)
      NpcKind.SHRINE -> Color(n.shrine!!.color)
      NpcKind.TOWN_PORTAL, NpcKind.BOSS_PORTAL, NpcKind.SUMMIT_PORTAL, NpcKind.OBSERVATORY_PORTAL, NpcKind.GILDED_CHEST, NpcKind.PROVING_EXIT -> Palette.Gold
      NpcKind.SUNSTONE_LIFT, NpcKind.SUNSTONE_BEACON -> if (npcActive(g, n)) Palette.Gold else Palette.Parchment
      NpcKind.STARLIGHT_LIFT, NpcKind.STARLIGHT_RETURN, NpcKind.STAR_ROAD, NpcKind.STAR_ROAD_RETURN, NpcKind.STAR_GATE, NpcKind.STAR_GATE_RETURN -> if (npcActive(g, n)) Color(0xFFBFD6FF) else Palette.Parchment
      NpcKind.BLIGHT_TOTEM -> if (event?.stage == EventStage.CLEARED) Palette.Gold else Color(0xFFD9A8FF)
      else -> Palette.Parchment
    }
    val style = TextStyle(color = plateColor, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = MedievalFont)
    val layout = tm.measure(label, style, softWrap = false, maxLines = 1)
    val c = cam.s(n.pos)
    val lift = plateLift(n.kind, lit = npcActive(g, n), cleared = event?.stage == EventStage.CLEARED)
    // Kept fully on screen, so a portal by a lair's edge (where the camera clamps) still shows its whole name.
    // Session 25: kept inside the visible part of the area (a narrow lair on a wide screen has dark margins).
    val minPlateX = maxOf(0f, cam.sx(heroArea.left)) + 10f
    val maxPlateX = (minOf(size.width, cam.sx(heroArea.right)) - layout.size.width - 10f).coerceAtLeast(minPlateX)
    var plateX = (c.x - layout.size.width / 2f).coerceIn(minPlateX, maxPlateX)
    // Session 18: the Rift Stone hangs its plate below its footing (Session 64: clear of the minimap over its corner of the square).
    val below = n.kind == NpcKind.RIFT_STONE
    var plateY = if (below) c.y + u * 0.3f else c.y - u * lift - layout.size.height
    // Session 96: a way out always says where it leads: a plate that would run off the top, or lie under a HUD panel, hangs below the portal instead
    // (a throne's across its arch's foot, above a hero who stands before it). So does an Astrolabe's.
    val covered = { y: Float -> y < 4f || underHud(plateX - 6f, y - 2f, layout.size.width + 12f, layout.size.height + 4f, hudRects) }
    if (!below && (isWayOut(n.kind) || n.kind == NpcKind.ASTROLABE) && covered(plateY)) {
      val foot = c.y - u * 0.55f - layout.size.height
      plateY = if (n.kind in GameEngine.THRONE_PORTALS && !covered(foot)) foot else PLATE_DROPS.map { c.y + u * it }.let { ys -> ys.firstOrNull { !covered(it) } ?: ys[0] }
    }
    // Session 19: plates keep their text size while tiles shrink on compact phones, so a plate that lands on one
    // already drawn (the Waystone's on the Elder's) slides sideways, away from it, until it is clear.
    for (other in plateRects) {
      val mine = Rect(plateX - 6f, plateY - 2f, plateX + layout.size.width + 6f, plateY + layout.size.height + 2f)
      if (!mine.overlaps(other)) continue
      plateX = if (mine.center.x >= other.center.x) other.right + 8f else other.left - mine.width - 2f
      plateX = plateX.coerceIn(minPlateX, maxPlateX)
    }
    val tl = Offset(plateX, plateY)
    val plateShown = !underHud(tl.x - 6f, tl.y - 2f, layout.size.width + 12f, layout.size.height + 4f, hudRects)
    if (plateShown) {
      drawRoundRect(
        Color(0xAA1A1208), tl - Offset(6f, 2f), Size(layout.size.width + 12f, layout.size.height + 4f),
        androidx.compose.ui.geometry.CornerRadius(8f, 8f),
      )
      drawText(layout, topLeft = tl)
    }
    val own = if (plateShown) Rect(tl.x - 6f, tl.y - 2f, tl.x + layout.size.width + 6f, tl.y + layout.size.height + 2f) else null
    own?.let { plateRects += it }
    // Session 12: the quest badge floats just above the giver's name plate, so the plate never hides it.
    // A plate skipped under a HUD panel leaves the badge in its place, if the badge itself is clear of the HUD.
    val badge = (if (n.kind == NpcKind.QUARTERMASTER || n.kind == NpcKind.BLACKSMITH) badges[n.kind]?.takeIf { n.id == 0 } else badges[n.kind]) ?: continue
    val at = Offset(c.x, if (plateShown) tl.y - 2f - u * 0.3f else tl.y + layout.size.height - u * 0.2f)
    if (plateShown || !underHud(at.x - u * 0.2f, at.y - u * 0.5f, u * 0.4f, u * 0.75f, hudRects)) pendingBadges += Triple(badge, at, own)
  }
  // A badge that would sit on another NPC's plate moves to the left of its own plate instead.
  for ((badge, at, own) in pendingBadges) {
    fun box(p: Offset) = Rect(p.x - u * 0.22f, p.y - u * 0.78f, p.x + u * 0.22f, p.y + u * 0.08f)
    val clash = plateRects.any { it != own && it.overlaps(box(at)) }
    val spot = if (clash && own != null) Offset(own.left - u * 0.3f, own.bottom - u * 0.05f) else at
    drawQuestBadge(badge, spot, u, g.time)
  }

  // Projectiles & effects
  for (p in g.projectiles) {
    val c = cam.s(p.pos)
    val src = p.source?.type
    if (p.kind == ProjectileKind.BRIAR_THORN) drawBriarThorn(c, p.vel, u) else if (p.source?.type?.zone == Zone.STAR_VISION && p.kind != ProjectileKind.ARBALEST_BOLT) drawRealmBolt(p, c, u, g.time) else if (p.kind == ProjectileKind.ARBALEST_BOLT) drawArbalestBolt(c, p.vel, u) else if (p.kind == ProjectileKind.ASTRAL_BOLT) drawAstralBolt(c, p.vel, u) else if (p.kind == ProjectileKind.VENOM_DART) {
      // Session 52: a Stalker's dart: a short green streak of venom with a pale point.
      val back = Offset(p.vel.x, p.vel.y) / p.vel.length * (u * 0.14f)
      for (k in 1..4) drawGlow(c - back * k.toFloat(), u * (0.24f - 0.035f * k), Color(0xFF8BE04A), 0.6f - 0.11f * k)
      drawGlow(c, u * 0.3f, Color(0xFFB6F05A), 0.7f)
      drawCircle(Color(0xFFF2FFD8), u * 0.07f, c)
    } else if (p.kind == ProjectileKind.CRYSTAL_SHARD) {
      // Session 45: a splinter off a Crystal-Shell Beetle's shell: a spinning violet-white sliver.
      drawGlow(c, p.radius * u * 2.6f, Color(0xFFB48CFF), 0.45f)
      rotate(degrees(p.vel.angle.toDouble()).toFloat(), pivot = c) {
        val l = p.radius * u * 2f
        val sliver = Path().apply { moveTo(c.x + l, c.y); lineTo(c.x, c.y - l * 0.35f); lineTo(c.x - l, c.y); lineTo(c.x, c.y + l * 0.35f); close() }
        drawPath(sliver, Color(0xFFEDE2FF))
        drawPath(sliver, Color(0xFF6A3FB0), style = Stroke(u * 0.025f))
      }
    } else if (src == EnemyType.CINDER_ELEMENTAL) {
      drawGlow(c, p.radius * u * 3.2f, Color(0xFFFF6A1A), 0.55f)
      drawCircle(Color(0xFFFFB03A), p.radius * u, c)
      drawCircle(Color(0xFF3A2620), p.radius * u, c, style = Stroke(u * 0.05f))
    } else if (src == EnemyType.OWL_MAGUS) {
      drawGlow(c, p.radius * u * 3f, Color(0xFFB07CFF), 0.5f)
      rotate(g.time * 300f, pivot = c) {
        drawRect(Color(0xFFD9C2FF), Offset(c.x - p.radius * u * 0.7f, c.y - p.radius * u * 0.7f), Size(p.radius * u * 1.4f, p.radius * u * 1.4f))
      }
      drawCircle(Color(0xFF4A1A6A), p.radius * u * 0.35f, c)
    } else if (src == EnemyType.LUNAR_SILKMOTH) {
      drawGlow(c, p.radius * u * 3.2f, StarTeal, 0.55f)
      drawCircle(Color(0xFFF2FFFD), p.radius * u * 0.6f, c)
    } else if (src == EnemyType.INQUISITOR_VANE) {
      drawGlow(c, p.radius * u * 2.6f, Palette.Gold, 0.5f)
      drawCircle(Color(0xFFFFF3C0), p.radius * u * 0.8f, c)
      drawCircle(Palette.Gold, p.radius * u * 0.8f, c, style = Stroke(u * 0.04f))
    } else if (src == EnemyType.CANDLE_WRAITH) {
      drawGlow(c, p.radius * u * 3f, Color(0xFFFFB347), 0.5f)
      drawCircle(Color(0xFFFFE9A0), p.radius * u * 0.8f, c)
      drawCircle(Color(0xFFFF8A2A), p.radius * u * 0.8f, c, style = Stroke(u * 0.04f))
    } else if (src == EnemyType.ABBOT_HOLLOWBONE) {
      rotate(degrees(p.vel.angle.toDouble()).toFloat(), pivot = c) {
        drawRoundRect(Color(0xFFEDE6D2), Offset(c.x - p.radius * u * 1.4f, c.y - p.radius * u * 0.35f), Size(p.radius * u * 2.8f, p.radius * u * 0.7f), androidx.compose.ui.geometry.CornerRadius(u * 0.1f))
        drawCircle(Color(0xFFEDE6D2), p.radius * u * 0.45f, c + Offset(p.radius * u * 1.4f, 0f))
        drawCircle(Color(0xFFEDE6D2), p.radius * u * 0.45f, c - Offset(p.radius * u * 1.4f, 0f))
      }
      drawCircle(Color(0x669B5ACF), p.radius * u * 1.6f, c)
    } else if (p.kind == ProjectileKind.SHADOW) {
      // Session 13: a Shadow Clone's bolt: a small violet ember with a smoky tail.
      val tail = c - Offset(p.vel.x, p.vel.y) * (u * 0.03f)
      drawLine(Color(0x889B3ACF), tail, c, u * 0.22f, StrokeCap.Round)
      drawGlow(c, p.radius * u * 2.2f, Color(0xFFB45CFF), 0.45f)
      drawCircle(Color(0xFFE6C8FF), p.radius * u * 0.6f, c)
    } else if (p.kind == ProjectileKind.THORN_KNIFE) {
      // Session 21: a poisoned briar-knife: a thin steel blade with a bramble hilt and a green venom glint.
      rotate(degrees(p.vel.angle.toDouble()).toFloat(), pivot = c) {
        val l = p.radius * u * 2.2f
        drawLine(Color(0x559BE04A), c - Offset(l * 1.6f, 0f), c, u * 0.12f, StrokeCap.Round)
        val blade = Path().apply { moveTo(c.x + l, c.y); lineTo(c.x - l * 0.1f, c.y - u * 0.07f); lineTo(c.x - l * 0.1f, c.y + u * 0.07f); close() }
        drawPath(blade, Color(0xFFDDE6E0))
        drawPath(blade, Color(0xFF2B1E16), style = Stroke(u * 0.025f))
        drawLine(Color(0xFF5A3A1E), c - Offset(l * 0.1f, 0f), c - Offset(l * 0.6f, 0f), u * 0.09f, StrokeCap.Round)
        drawCircle(Color(0xFF9BE04A), u * 0.05f, c + Offset(l * 0.55f, 0f))
      }
    } else if (p.kind == ProjectileKind.SHOCKWAVE) {
      // Session 38: Twin Volley's melee wave: three amber ripples, the last one nearly spent.
      val deg = degrees(p.vel.angle.toDouble()).toFloat()
      drawGlow(c, p.radius * u * 1.8f, Color(0xFFFFB84A), 0.35f)
      val back = Offset(p.vel.x, p.vel.y) / p.vel.length * (u * 0.28f)
      for (k in 0 until 3) {
        val rr = p.radius * u * (1.5f - 0.3f * k)
        val at = c - back * k.toFloat()
        drawArc(
          Color(0xFFFFC868).copy(alpha = 0.95f - 0.3f * k), deg - 55f, 110f, false, Offset(at.x - rr, at.y - rr), Size(rr * 2, rr * 2),
          style = Stroke(u * (0.16f - 0.04f * k), cap = StrokeCap.Round),
        )
      }
    } else if (p.kind == ProjectileKind.CRESCENT) {
      // The Paladin's golden crescent wave: a bright sickle of light, convex side forward.
      val deg = degrees(p.vel.angle.toDouble()).toFloat()
      val rr = p.radius * u * 1.5f
      drawGlow(c, rr * 1.6f, Palette.Gold, 0.45f)
      drawArc(Color(0xFFFFF3C0), deg - 70f, 140f, false, Offset(c.x - rr, c.y - rr), Size(rr * 2, rr * 2), style = Stroke(u * 0.2f, cap = StrokeCap.Round))
      drawArc(Palette.Gold, deg - 60f, 120f, false, Offset(c.x - rr * 0.8f, c.y - rr * 0.8f), Size(rr * 1.6f, rr * 1.6f), style = Stroke(u * 0.09f, cap = StrokeCap.Round))
    } else if (p.fromHero) {
      val tail = c - Offset(p.vel.x, p.vel.y) * (u * 0.025f)
      drawLine(Palette.Void.copy(alpha = 0.5f), tail, c, u * 0.3f, StrokeCap.Round)
      drawCircle(Color(0xFF2A0F4A), p.radius * u * 1.1f, c)
      drawCircle(Palette.Void, p.radius * u * 0.7f, c)
    } else {
      drawCircle(Color(0xFF9BD14A), p.radius * u, c)
      drawCircle(Palette.Ink, p.radius * u, c, style = Stroke(u * 0.03f))
    }
  }
  for (fx in g.effects) drawFx(fx.kind, cam.s(fx.pos), fx.angle, fx.radius * u, fx.progress, u)
  drawAtmosphere(g, cam)

  // The Highroad's blight: a sickly violet haze at the edges of sight.
  if (g.zone == Zone.KINGS_HIGHROAD || g.zone == Zone.INQUISITORS_COURT) {
    val hc = cam.s(g.pos) + Offset(0f, -u * 0.5f)
    drawVeil(BlightVeil, hc, u * 13f)
  }
  // Crypt gloom: dark beyond the hero's light, with the torches punching warm holes in it.
  if (inCrypt) {
    val hc = cam.s(g.pos) + Offset(0f, -u * 0.5f)
    drawVeil(CryptVeil, hc, u * 11f)
    for (t in g.world.torches) {
      if (!cam.visible(t)) continue
      drawBrazierHalo(cam.s(g.world.brazierFeet(t)), u, g.time, t.x, 2.6f)
    }
    drawAlcoveHalos(g.world, g.zone, cam, g.time) // Session 79
    if (g.zone == Zone.DEEPDELVE_HOLD) drawHoldWallLight(g, cam) else if (g.zone.isDeep) drawCavernWallLight(g, cam, above = true)
    for (w in g.world.wallProps) if (w.kind == WallPropKind.WALL_ALCOVE && w.zone == g.zone && cam.visible(w.pos, 3f)) drawLanternFlame(cam.s(w.pos) - Offset(0f, u * ALCOVE_LIFT), u, 1f, g.time, w.pos.x)
  }

  // Floating damage numbers & labels
  for (f in g.floats) {
    if (!cam.visible(f.pos)) continue
    val (color, size) = when (f.kind) {
      FloatKind.DAMAGE -> Color.White to 15
      FloatKind.CRIT -> Palette.Gold to 20
      FloatKind.HURT -> Color(0xFFFF5A4A) to 16
      FloatKind.HEAL -> Color(0xFF6BFF7A) to 15
      FloatKind.XP -> Color(0xFFB9A2FF) to 13
      FloatKind.GOLD -> Palette.Gold to 13
      FloatKind.INFO -> Palette.Parchment to 13
      FloatKind.SHARDS -> Color(0xFFC89BFF) to 13
      FloatKind.SHIELD -> Color(0xFF9FD8FF) to 14
      FloatKind.ORB -> Color(0xFFFFE9A8) to 13
      FloatKind.VENOM -> Color(0xFF9BE04A) to 13
      FloatKind.CALLOUT -> Color(0xFFFF9A2E) to 18
      FloatKind.DODGE -> Color(0xFFBDF5E6) to 15
      FloatKind.LEVEL -> Color(0xFFFFE07A) to 27
    }
    // Session 32: one text layout per word (the fade and the pop are applied while drawing, so nothing is measured again).
    val layout = tm.measure(f.text, TextStyle(fontSize = size.sp, fontWeight = FontWeight.Black, fontFamily = MedievalFont), softWrap = false, maxLines = 1)
    val c = cam.s(f.pos)
    val tl = Offset(c.x - layout.size.width / 2f, c.y - layout.size.height / 2f)
    val ink = size * density * 0.11f
    scale(f.scale, f.scale, pivot = c) {
      drawText(layout, Color.Black, tl + Offset(ink, ink), alpha = f.alpha * 0.85f)
      if (f.kind.shouted) drawText(layout, Palette.Ink, tl + Offset(-ink * 0.8f, 0f), alpha = f.alpha * 0.85f)
      drawText(layout, color, tl, alpha = f.alpha)
    }
  }
  // Session 55: over the numbers, so a jackpot's name is never lost among them.
  if (g.drops.any { it.isChase }) drawChasePlates(g, cam, tm, hudRects)
}

/** Session 85: the Highroad's haze and the crypts' gloom, each built once. */
private val BlightVeil = veil(0f to Color.Transparent, 0.55f to Color(0x22301040), 1f to Color(0x88200A30))
private val CryptVeil = veil(0f to Color.Transparent, 0.45f to Color(0x55000008), 1f to Color(0xCC000008))

/** The ground under everything: the sky beneath the citadels moves, all the rest of it is laid down ready painted (Session 86). */
private fun DrawScope.drawGround(world: World, cam: Camera, time: Float) {
  if (OrganicGround.draw(this, world, cam)) { // Session 74: a Vision or a Rift
    CampaignGround.release()
    return
  }
  val zone = world.zoneAt(cam.center)
  if (zone.isSpire) drawSpireSky(cam, time) // Session 60
  if (zone.isAstral) drawStarfallSky(cam, time) // Session 69
  CampaignGround.draw(this, world, cam)
}

/**
 * The still ground of [view], the area the camera is in, in every stroke: for [CampaignGround]'s squares. Nothing here may change with time or with
 * anything that isn't in its key.
 */
internal fun DrawScope.paintGround(world: World, cam: Camera, view: Area) {
  val u = cam.unit
  val halfW = cam.width / u / 2f + 1
  val halfH = cam.height / u / 2f + 1
  val x0 = floor(cam.center.x - halfW).toInt().coerceAtLeast(0)
  val x1 = ceil(cam.center.x + halfW).toInt().coerceAtMost(world.width.toInt())
  val y0 = floor(cam.center.y - halfH).toInt().coerceAtLeast(0)
  val y1 = ceil(cam.center.y + halfH).toInt().coerceAtMost(world.height.toInt())
  // Open air shows the sky beneath. (The view's own zone: a square on its border has its middle in the next one.)
  if (!world.zoneAt(Vec2((view.left + view.right) / 2f, (view.top + view.bottom) / 2f)).let { it.isSpire || it.isAstral }) drawRect(GrassA)
  val hems = ArrayList<Offset>(128)
  var hedged = false
  val sprigs = ArrayList<Offset>(256)
  for (ix in x0 until x1) for (iy in y0 until y1) {
    val h = hash(ix, iy)
    val p = Vec2(ix + 0.5f, iy + 0.5f)
    if (ix >= World.BRIAR_WIDTH.toInt()) {
      drawCryptTile(world, ix, iy, h, cam)
      if (world.isHedgeGround(ix, iy, view)) {
        hedged = true
        if ((h ushr 5) % 3 == 0) {
          val at = cam.s(Vec2(ix + 0.2f + (h ushr 9) % 60 / 100f, iy + 0.3f + (h ushr 14) % 60 / 100f))
          for (k in -1..1) { sprigs += at; sprigs += at + Offset(k * u * 0.09f, -u * (0.17f - 0.04f * abs(k))) }
        }
      }
      continue
    }
    if (p.dist(world.bossArena) < 1.6f) {
      // The Root-Den portal's churned earth.
      drawRect(Color(0xFF3A2A30), Offset(cam.sx(ix.toFloat()), cam.sy(iy.toFloat())), Size(u + 1f, u + 1f))
      continue
    }
    val color = when {
      world.inHubInterior(p) -> if (h and 1 == 0) YardA else YardB
      p.dist(world.bossArena) < world.bossArenaRadius -> Blight
      p.dist(world.cryptDoor) < 3.2f -> if (h and 1 == 0) Color(0xFF5E6A4A) else Color(0xFF586444)
      world.deepThicket(ix, iy) -> when ((h ushr 3) % 3) { 0 -> ThicketA; 1 -> ThicketB; else -> ThicketC }
      world.inGlade(ix, iy) -> when ((h ushr 3) % 3) { 0 -> GladeA; 1 -> GladeB; else -> GladeC }
      else -> when ((h ushr 3) % 3) { 0 -> GrassA; 1 -> GrassB; else -> GrassC }
    }
    val tl = Offset(cam.sx(ix.toFloat()), cam.sy(iy.toFloat()))
    drawRect(color, tl, Size(u + 1f, u + 1f))
    if (world.inThicket(ix, iy)) {
      // Session 30: a rounded, uneven hem of leaf-litter, so the thicket's floor shows no tiles.
      if (!world.deepThicket(ix, iy)) hems += Offset(tl.x + u * (0.35f + (h ushr 9) % 30 / 100f), tl.y + u * (0.35f + (h ushr 14) % 30 / 100f))
      continue
    }
    if (!world.inHubInterior(p) && (h ushr 6) % 5 == 0) {
      // grass tuft or flower
      val fx = tl.x + ((h ushr 9) % 80) / 100f * u + u * 0.1f
      val fy = tl.y + ((h ushr 14) % 80) / 100f * u + u * 0.1f
      if ((h ushr 20) % 4 == 0) {
        val petal = if ((h ushr 22) % 2 == 0) Color(0xFFF7E27A) else Color(0xFFF4A6C8)
        drawCircle(petal, u * 0.07f, Offset(fx, fy))
      } else {
        val tuft = Color(0xFF34561F)
        drawLine(tuft, Offset(fx, fy), Offset(fx - u * 0.06f, fy - u * 0.16f), u * 0.035f)
        drawLine(tuft, Offset(fx, fy), Offset(fx + u * 0.06f, fy - u * 0.16f), u * 0.035f)
      }
    }
  }
  if (hedged) {
    // Session 33: the shady litter under and behind the Highroad's hedges: everything outside the straightened outline of its floor.
    val litter = Path().apply {
      fillType = PathFillType.EvenOdd
      addRect(Rect(-u, -u, size.width + u, size.height + u))
      for (loop in world.hedgerows.runs) {
        loop.forEachIndexed { i, r -> cam.s(r.a).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }
        close()
      }
    }
    drawPath(litter, HedgeFloor)
    drawPath(litter, HedgeFloor.copy(alpha = 0.3f), style = Stroke(u * 0.5f, join = StrokeJoin.Round))
    drawPoints(sprigs, PointMode.Lines, HedgeSprig, u * 0.035f)
  }
  drawPoints(hems, PointMode.Points, ThicketHem, u * 2.1f, StrokeCap.Round)
  drawPoints(hems, PointMode.Points, ThicketA, u * 1.5f, StrokeCap.Round)
  if (view == world.overworld) drawTrail(world, cam)
  world.waysides.forEachIndexed { i, w -> if (i !in world.firelitWaysides && world.areaAt(w.stone) == view) drawWayside(w.stone, world.waysideSteps[i], cam) }
}

private fun polyline(points: List<Vec2>, cam: Camera): Path = Path().apply {
  points.forEachIndexed { i, p -> if (i == 0) moveTo(cam.sx(p.x), cam.sy(p.y)) else lineTo(cam.sx(p.x), cam.sy(p.y)) }
}

/** Session 30: a trail's layer as one filled band, [half] tiles to each side times the trail's own changing [WildPaths.width]. */
private fun ribbon(points: List<Vec2>, half: Float, cam: Camera): Path = Path().apply {
  val sides = points.indices.map { i ->
    val dir = (points[minOf(i + 1, points.lastIndex)] - points[maxOf(i - 1, 0)]).normalized()
    Vec2(-dir.y, dir.x) * (half * WildPaths.width(points[i]))
  }
  points.forEachIndexed { i, p -> (p + sides[i]).let { if (i == 0) moveTo(cam.sx(it.x), cam.sy(it.y)) else lineTo(cam.sx(it.x), cam.sy(it.y)) } }
  for (i in points.indices.reversed()) (points[i] - sides[i]).let { lineTo(cam.sx(it.x), cam.sy(it.y)) }
  close()
}

/**
 * Session 27: every path's layer is painted for all the paths together (all the verges, all the ink, all the dirt, all the worn
 * middles), each in an opaque colour, so a fork or a junction has no seam and no dark cap lying across the other road.
 */
private fun DrawScope.drawTrail(world: World, cam: Camera) {
  val u = cam.unit
  val runs = world.paths.flatMap { visibleRuns(it, world, cam) }
  for ((width, color) in TrailLayers) for (run in runs) {
    drawPath(ribbon(run, width / 2f, cam), color)
    // Rounded ends, where a side trail melts into the road or a glade.
    for (end in listOf(run.first(), run.last())) drawCircle(color, u * width / 2f * WildPaths.width(end), cam.s(end))
  }
  drawPathTrim(world, cam)
  // Session 18: Oakhaven's round cobbled plaza around the Healing Campfire, with the street spokes joining it.
  // Every layer is painted for the spokes and the disc together (all kerbs, then all mortar, then all fills),
  // so the plaza has one continuous outer ink border and the spokes melt into it with no seam at the centre.
  drawTownCobbles(world, cam)
  // Campfire ring of warm light inside the hub
  val c = cam.s(world.campfire)
  drawCircle(Color(0x33FFB347), u * (world.plazaRadius - 0.4f), c)
}

/**
 * Session 18: the plaza disc and its spokes, layer by layer. The setts on the disc run in concentric rings
 * (so the centre has no crossing rows); the spokes' setts stop at the plaza's rim.
 */
private fun DrawScope.drawTownCobbles(world: World, cam: Camera) {
  val u = cam.unit
  val center = world.campfire
  val radius = world.plazaRadius
  if (!cam.visible(center, radius + 12f)) return
  val round = androidx.compose.ui.graphics.StrokeJoin.Round
  val c = cam.s(center)
  val streets = world.hubPaths.map { polyline(it, cam) }
  // Each layer: (spoke width, extra disc radius, colour, dashed mortar?)
  val layers = listOf(
    Triple(1.75f, 0.22f, Color(0xFF3A342C)),
    Triple(1.66f, 0.17f, Color(0xFF5E584C)),
    Triple(1.45f, 0.07f, Color(0xFF6E6658)),
    Triple(1.3f, 0.0f, Color(0xFF8E8676)),
  )
  for ((i, layer) in layers.withIndex()) {
    val (w, extra, color) = layer
    val effect = if (i == 1) PathEffect.dashPathEffect(floatArrayOf(u * 0.32f, u * 0.06f)) else null
    for (path in streets) drawPath(path, color, style = Stroke(u * w, cap = StrokeCap.Butt, join = round, pathEffect = effect))
    drawCircle(color, (radius + extra) * u, c)
  }
  fun sett(p: Vec2, seed: Int, angle: Float) = drawSett(cam, p, seed, angle)
  // Spoke setts, only outside the disc.
  for ((si, street) in world.hubPaths.withIndex()) {
    for (i in 0 until street.size - 1) {
      val a = street[i]
      val b = street[i + 1]
      val len = a.dist(b)
      if (len < 0.01f) continue
      val dir = (b - a).normalized()
      val side = Vec2(-dir.y, dir.x)
      var t = 0.2f
      var row = 0
      while (t < len) {
        for (k in -1..1) {
          val off = k * 0.42f + (if (row % 2 == 0) 0.2f else -0.0f)
          if (abs(off) > 0.6f) continue
          val p = a + dir * t + side * off
          if (p.dist(center) < radius - 0.1f) continue
          sett(p, row * 31 + k + i * 7 + si * 101, 0f)
        }
        t += 0.34f
        row++
      }
    }
  }
  // Disc setts in concentric rings, each turned along its ring; a round hearthstone pad under the fire.
  var ring = 1.15f
  var ri = 0
  while (ring < radius - 0.12f) {
    val n = (2f * PI.toFloat() * ring / 0.4f).toInt()
    val phase = if (ri % 2 == 0) 0f else 0.5f
    for (k in 0 until n) {
      val a = (k + phase) / n * 2f * PI.toFloat()
      sett(center + Vec2(cos(a) * ring, sin(a) * ring), ri * 97 + k, a + PI.toFloat() / 2f)
    }
    ring += 0.32f
    ri++
  }
  drawCircle(Color(0xFF6E6658), u * 1.0f, c)
  drawCircle(Color(0xFF9A9282), u * 0.92f, c)
  drawCircle(Color(0xFF3A342C), u * 1.0f, c, style = Stroke(u * 0.05f))
}

/** One cobble of the plaza or of a waystone's alcove, turned to [angle]. */
private fun DrawScope.drawSett(cam: Camera, p: Vec2, seed: Int, angle: Float, mossy: Boolean = false) {
  if (!cam.visible(p, 1f)) return
  val u = cam.unit
  val roll = hash(seed, 17) ushr 4
  val shade = if (mossy && roll % 7 == 0) Color(0xFF7F8C62) else if (roll % 3 == 0) Color(0xFFA39A88) else Color(0xFFB3AA96)
  val at = cam.s(p)
  rotate(angle * 180f / PI.toFloat(), at) {
    drawRoundRect(shade, at - Offset(u * 0.17f, u * 0.13f), Size(u * 0.34f, u * 0.26f), androidx.compose.ui.geometry.CornerRadius(u * 0.08f))
  }
}

/**
 * Session 29: a waystone's roadside sanctuary: a round, mossy stone-paved dais with a kerb. Session 32: the paved [step] is laid only
 * where it runs onto a road you can see (`World.waysideSteps`); without one the kerb closes all the way round.
 */
private fun DrawScope.drawWayside(stone: Vec2, step: Vec2?, cam: Camera) {
  if (!cam.visible(stone, 6f)) return
  val u = cam.unit
  val c = cam.s(stone)
  val r = Wayside.RADIUS
  if (step == null) shadow(c + Offset(0f, u * 0.14f), (r + 0.5f) * u, (r + 0.42f) * u, 0.6f)
  for ((extra, color) in listOf(0.2f to Color(0xFF3A342C), 0.14f to Color(0xFF77705F), -0.08f to Color(0xFF3F3930), -0.12f to Color(0xFF7C7565))) {
    if (step != null) drawLine(color, c, cam.s(step), (1.5f + extra * 2f) * u)
    drawCircle(color, (r + extra) * u, c)
  }
  var row = 0
  if (step != null) {
    val dir = (step - stone).normalized()
    val side = Vec2(-dir.y, dir.x)
    val turn = kotlin.math.atan2(side.y, side.x)
    val len = stone.dist(step)
    var t = r + 0.06f
    while (t < len - 0.1f) {
      for (k in -1..1) drawSett(cam, stone + dir * t + side * (k * 0.42f), row * 31 + k, turn, mossy = true)
      t += 0.32f
      row++
    }
  } else {
    // Moss creeping over the kerb where no feet ever wear it away.
    for (k in 0 until 11) {
      val h = hash(k, stone.x.toInt())
      val a = (k + ((h ushr 4) % 10) / 10f) / 11f * 2f * PI.toFloat()
      val at = cam.s(stone + Vec2.fromAngle(a, r + 0.1f))
      drawOval(Color(if (k % 2 == 0) 0xFF5E7042 else 0xFF6F8050), at - Offset(u * 0.17f, u * 0.09f), Size(u * 0.34f, u * 0.18f), alpha = 0.8f)
    }
  }
  var ring = 0.5f
  while (ring < r - 0.15f) {
    val n = (2f * PI.toFloat() * ring / 0.4f).toInt()
    for (k in 0 until n) {
      val a = (k + (row % 2) * 0.5f) / n * 2f * PI.toFloat()
      drawSett(cam, stone + Vec2(cos(a) * ring, sin(a) * ring), row * 97 + k, a + PI.toFloat() / 2f, mossy = true)
    }
    ring += 0.32f
    row++
  }
}

private fun DrawScope.drawTelegraph(t: Telegraph, cam: Camera) {
  val u = cam.unit
  val fill = Color(0xFFE0302A).copy(alpha = 0.18f + 0.3f * t.progress)
  val edge = Color(0xFFFF6A4A)
  when (t) {
    is Telegraph.Circle -> {
      val c = cam.s(t.center)
      drawCircle(fill, t.radius * u, c)
      drawCircle(Color(0xFFFF3020).copy(alpha = 0.45f), t.radius * u * t.progress, c)
      drawCircle(edge, t.radius * u, c, style = Stroke(u * 0.06f))
    }
    // Session 61: danger all round, with a safe middle.
    is Telegraph.Ring -> {
      val c = cam.s(t.center)
      val wide = (t.outer - t.inner) * u
      drawCircle(fill, (t.inner + t.outer) / 2f * u, c, style = Stroke(wide))
      drawCircle(Color(0xFFFF3020).copy(alpha = 0.4f), t.inner * u + wide * t.progress / 2f, c, style = Stroke((wide * t.progress).coerceAtLeast(1f)))
      drawCircle(edge, t.outer * u, c, style = Stroke(u * 0.06f))
      drawCircle(Color(0xFFBFF0C8), t.inner * u, c, style = Stroke(u * 0.07f))
    }
    is Telegraph.Line -> if (t.dust) drawRamLane(t, cam) else {
      val a = cam.s(t.from)
      val b = cam.s(t.to)
      drawLine(fill, a, b, t.width * u, StrokeCap.Round)
      drawLine(Color(0xFFFF3020).copy(alpha = 0.5f), a, a + (b - a) * t.progress, t.width * u * 0.6f, StrokeCap.Round)
      if (t.charge) {
        // Session 13: Grimfang's charge lane: hard edges and chevrons pointing the way he will run.
        val dir = (b - a).let { v -> val l = v.getDistance(); if (l < 1f) Offset(1f, 0f) else v / l }
        val n = Offset(-dir.y, dir.x) * (t.width * u / 2f)
        drawLine(edge, a + n, b + n, u * 0.06f)
        drawLine(edge, a - n, b - n, u * 0.06f)
        val len = (b - a).getDistance()
        var d = u * 1.2f
        while (d < len) {
          val m = a + dir * d
          val back = m - dir * (u * 0.4f)
          drawLine(Color(0xFFFFE0A0).copy(alpha = 0.7f), back + n * 0.6f, m, u * 0.08f, StrokeCap.Round)
          drawLine(Color(0xFFFFE0A0).copy(alpha = 0.7f), back - n * 0.6f, m, u * 0.08f, StrokeCap.Round)
          d += u * 1.4f
        }
      }
    }
    // Session 65: Archon Solarius's lances: beds of sunlight, a white core running out along each.
    is Telegraph.Rays -> {
      val a = cam.s(t.from)
      for (end in t.ends) {
        val b = cam.s(end)
        drawLine(fill, a, b, t.width * u, StrokeCap.Round)
        drawLine(Color(0xFFFFB02E).copy(alpha = 0.2f + 0.3f * t.progress), a, b, t.width * u * 0.6f, StrokeCap.Round)
        drawLine(Color(0xFFFFF3C0).copy(alpha = 0.75f), a, a + (b - a) * t.progress, t.width * u * 0.16f, StrokeCap.Round)
      }
    }
    is Telegraph.Arc -> {
      val c = cam.s(t.center)
      val r = t.radius * u
      val start = degrees((t.facing - t.arc / 2f).toDouble()).toFloat()
      val sweep = degrees(t.arc.toDouble()).toFloat()
      drawArc(fill, start, sweep, true, Offset(c.x - r, c.y - r), Size(r * 2, r * 2))
      drawArc(edge, start, sweep, true, Offset(c.x - r, c.y - r), Size(r * 2, r * 2), style = Stroke(u * 0.05f))
    }
  }
}

/**
 * Session 58: Krag's Bull-Charge lane, in light and dust: an amber bed as wide as his shoulders, filling the way he will run, dust boiling up
 * along both sides and motes streaming down it. The edges burn bright once it is locked and no longer follows the hero.
 */
private fun DrawScope.drawRamLane(t: Telegraph.Line, cam: Camera) {
  val u = cam.unit
  val a = cam.s(t.from)
  val b = cam.s(t.to)
  val len = (b - a).getDistance().coerceAtLeast(1f)
  val dir = (b - a) / len
  val n = Offset(-dir.y, dir.x) * (t.width * u / 2f)
  val p = t.progress
  drawLine(RamAmber.copy(alpha = 0.2f + 0.16f * p), a, b, t.width * u, StrokeCap.Round)
  drawLine(RamAmber.copy(alpha = 0.32f), a, a + (b - a) * p, t.width * u * 0.72f, StrokeCap.Round)
  val edge = if (t.locked) Color(0xFFFFE6B0) else RamAmber
  for (side in floatArrayOf(-1f, 1f)) {
    drawLine(edge.copy(alpha = 0.22f), a + n * side, b + n * side, u * 0.3f, StrokeCap.Round)
    drawLine(edge.copy(alpha = if (t.locked) 0.95f else 0.65f), a + n * side, b + n * side, u * 0.07f, StrokeCap.Round)
  }
  val tiles = len / u
  for (i in 0 until (tiles * 2.4f).toInt()) {
    val seed = (i * 7919 + 31) % 101 / 101f
    val along = (i * 0.618f + p * (0.5f + 0.4f * seed)).let { it - floor(it) }
    val side = if (i % 2 == 0) 1f else -1f
    val at = a + dir * (len * along)
    // Dust off the edges, then a mote of amber down the middle.
    drawGlow(at + n * (side * (0.85f + 0.3f * seed)) - Offset(0f, u * 0.35f * p * seed), u * (0.3f + 0.35f * p), RamDust, 0.55f * (0.4f + 0.6f * p))
    drawGlow(at + n * (side * 0.7f * seed), u * (0.14f + 0.1f * seed), Color(0xFFFFE2A0), 0.85f)
  }
  drawGlow(b, t.width * u * 0.6f, RamAmber, 0.35f + 0.3f * p)
}
private val RamAmber = Color(0xFFFFA53C)
private val RamDust = Color(0xFFCBB08A)

private fun DrawScope.drawThorn(p: Offset, len: Float, angle: Float) {
  val tip = p + Offset(cos(angle), sin(angle)) * len
  val side = Offset(-sin(angle), cos(angle)) * (len * 0.25f)
  val path = Path().apply { moveTo(p.x + side.x, p.y + side.y); lineTo(tip.x, tip.y); lineTo(p.x - side.x, p.y - side.y); close() }
  drawPath(path, Color(0xFF3E7A2A))
  drawPath(path, Palette.Ink, style = Stroke(len * 0.08f))
}

private fun DrawScope.drawObstacle(o: Obstacle, cam: Camera, ink: Stroke, time: Float, hero: Vec2?, blighted: Boolean) {
  val u = cam.unit
  val c = cam.s(o.pos)
  val r = o.radius * u
  // Fade whatever would hide the hero standing behind (north of) it: a canopy, a roof, a pillar.
  val (hideW, hideH) = when (o.kind) {
    ObstacleKind.TREE, ObstacleKind.PINE -> o.treeHeight().let { (if (o.kind == ObstacleKind.PINE) it * 0.33f else it * 0.5f) to it }
    ObstacleKind.COTTAGE, ObstacleKind.SMITHY -> 1.75f to 2.5f
    ObstacleKind.STALL -> 1.5f to 2.3f
    ObstacleKind.WELL, ObstacleKind.FORGE -> 0.95f to 1.9f
    else -> 1.9f to 3.4f
  }
  val canopyAlpha = if (hero != null && hero.y < o.pos.y && hero.y > o.pos.y - hideH && abs(hero.x - o.pos.x) < hideW) 0.4f else 1f
  when (o.kind) {
    ObstacleKind.TREE, ObstacleKind.PINE -> drawTree(o, c, u, time, canopyAlpha)
    ObstacleKind.ROCK -> drawProp(SpriteId.RUBBLE, c, u, r * 1.7f, sizeMul = o.radius / 0.42f, mirror = o.variant % 2 == 1)
    ObstacleKind.BUSH -> drawBush(o, c, u)
    ObstacleKind.STALL -> drawStall(c, u, time, canopyAlpha)
    ObstacleKind.COTTAGE -> drawCottage(c, u, time, o.variant, canopyAlpha)
    ObstacleKind.LANTERN -> drawBrazier(c, u, time, o.pos.x * 1.7f + o.pos.y)
    ObstacleKind.SMITHY -> drawSmithy(c, u, time, canopyAlpha)
    ObstacleKind.FORGE -> drawSmithyFurnace(c, u, time, canopyAlpha)
    ObstacleKind.ANVIL -> drawAnvil(c, u, time)
    ObstacleKind.PILLAR, ObstacleKind.BROKEN_COLUMN, ObstacleKind.BRASS_PILLAR -> drawStandingStone(o, c, u, canopyAlpha)
    ObstacleKind.GRAVESTONE -> drawProp(SpriteId.TOMBSTONE, c, u, r * 1.5f, sizeMul = o.radius / 0.3f, mirror = o.variant % 2 == 1)
    ObstacleKind.WELL -> drawWell(c, u, time, canopyAlpha)
    ObstacleKind.RUBBLE -> drawProp(SpriteId.RUBBLE, c, u, r * 1.7f, sizeMul = o.radius / 0.42f, mirror = o.variant % 2 == 1)
    ObstacleKind.FURNACE -> drawFurnace(o, c, u, time, canopyAlpha)
    ObstacleKind.COG_HEAP -> drawCogHeap(c, u, o.radius, o.variant)
    ObstacleKind.HEDGE, ObstacleKind.THORNS -> drawHedgeClump(o, c, u, time, blighted)
    // Session 45: the caverns' props (their light is painted in drawCaveLight, under the bodies).
    ObstacleKind.CAVE_MUSHROOMS -> drawProp(SpriteId.GLOW_MUSHROOMS, c, u, r * 1.3f, sizeMul = 0.8f + (o.variant % 3) * 0.12f, mirror = o.variant % 2 == 1)
    ObstacleKind.STAR_CRYSTAL -> { // Session 69
      drawProp(SpriteId.STAR_CRYSTAL, c, u, r * 1.3f, sizeMul = 0.8f + (o.variant % 3) * 0.12f, mirror = o.variant % 2 == 1)
      drawGlow(c - Offset(0f, u * 0.7f), u * 1.5f, Color(0xFF9CC4FF), 0.16f + 0.06f * sin(time * 1.5f + o.pos.x))
    }
    ObstacleKind.STAR_THRONE -> Unit // Session 71: starThroneBody
    ObstacleKind.SUN_POST -> drawProp(SpriteId.SUN_POST, c, u, u * 0.45f) // Session 88
    ObstacleKind.CAVE_CRYSTAL -> drawProp(SpriteId.CRYSTAL_SPIRE, c, u, r * 1.3f, sizeMul = 0.85f + (o.variant % 3) * 0.1f, mirror = o.variant % 2 == 1)
    ObstacleKind.MINE_CART -> drawProp(SpriteId.MINE_CART, c, u, r * 1.4f, mirror = o.variant % 2 == 1)
    // Session 49: the Lantern-Hold's stores.
    ObstacleKind.STORE_CRATE -> drawProp(SpriteId.CRATE, c, u, r * 1.5f, mirror = o.variant % 2 == 1)
    ObstacleKind.STORE_BARREL -> drawProp(SpriteId.BARREL, c, u, r * 1.5f, mirror = o.variant % 2 == 1)
    ObstacleKind.PETRIFIED_ARCH -> {
      drawArchMouth(c, u)
      drawProp(SpriteId.PETRIFIED_ARCH, c, u, u * 1.3f, mirror = o.variant % 2 == 1)
    }
  }
}

/** Session 96: how far below its portal (tiles) a plate hangs when the HUD covers its own place: the nearest of these that is in the clear. */
private val PLATE_DROPS = floatArrayOf(0.55f, 1.3f, 2.1f, 2.9f).toList()

/** The portals, arches, gates, stairs and lifts that take a hero somewhere else. */
internal fun isWayOut(kind: NpcKind): Boolean = kind in WAYS_OUT
internal val WAYS_OUT = setOf(
  NpcKind.CRYPT_ENTRANCE, NpcKind.CRYPT_EXIT, NpcKind.LAIR_PORTAL, NpcKind.LAIR_EXIT, NpcKind.FOUNDRY_GATE, NpcKind.FOUNDRY_EXIT, NpcKind.HIGHROAD_GATE, NpcKind.HIGHROAD_EXIT, NpcKind.TOWN_PORTAL,
  NpcKind.CAUSEWAY_EXIT, NpcKind.ABBEY_POSTERN, NpcKind.RIFT_EXIT, NpcKind.VISION_EXIT, NpcKind.CELLAR_DOOR, NpcKind.CELLAR_EXIT, NpcKind.FIELD_PORTAL, NpcKind.RETURN_PORTAL, NpcKind.PROVING_EXIT,
  NpcKind.DESCENT_STAIR, NpcKind.HOLD_STAIR, NpcKind.WILDS_TUNNEL, NpcKind.WILDS_EXIT, NpcKind.GALLERY_TUNNEL, NpcKind.GALLERY_EXIT, NpcKind.DEEP_GATE, NpcKind.MYCELIUM_EXIT, NpcKind.THRONE_GATE,
  NpcKind.THRONE_EXIT, NpcKind.VAULTS_GATE, NpcKind.VAULTS_EXIT, NpcKind.SUNSTONE_LIFT, NpcKind.RETURN_LIFT, NpcKind.BELFRY_GATE, NpcKind.BELFRY_EXIT, NpcKind.SUMMIT_GATE, NpcKind.SUMMIT_EXIT,
  NpcKind.STARLIGHT_LIFT, NpcKind.STARLIGHT_RETURN, NpcKind.STAR_ROAD, NpcKind.STAR_ROAD_RETURN, NpcKind.STAR_GATE, NpcKind.STAR_GATE_RETURN, NpcKind.HALLS_EXIT, NpcKind.LOWER_GATE, NpcKind.MEWS_GATE,
  NpcKind.MEWS_EXIT, NpcKind.BOSS_PORTAL, NpcKind.SUMMIT_PORTAL, NpcKind.OBSERVATORY_PORTAL,
)

/** Session 96: a town on a plate: "Astronomer's Lee". */
private fun hubPlate(w: com.example.froddom.domain.Waystone): String = GameEngine.hubName(w).removePrefix("the ")

/** What the plate over [n] says. Session 96: here, so a test can read every one; a way out names the place it leads to. */
internal fun plateLabel(g: GameEngine, n: Npc): String = when (n.kind) {
  NpcKind.ELDER -> "Elder Aldous"
  NpcKind.QUARTERMASTER -> if (n.id == 0) "Quartermaster" else n.keeperName
  NpcKind.CAMPFIRE -> if (n.id == 1) "Lantern Hearth" else if (n.id == 2) "Outpost Hearth" else if (n.id == 4) "Archon's Rest" else if (n.id == 5) "Astronomer's Hearth" else if (n.id == 6) "Starlight Hearth" else if (n.id == 7) "Firmament Hearth" else "Healing Campfire"
  NpcKind.STASH -> "Stash Chest"
  NpcKind.BLACKSMITH -> if (n.id == 0) "Blacksmith Garrick" else n.keeperName
  NpcKind.CRYPT_ENTRANCE -> if (g.hero.cryptUnlocked) "Sunken Abbey Crypts" else "Sunken Abbey (sealed)"
  NpcKind.CRYPT_EXIT -> "To Briar Hollow"
  NpcKind.WAYSTONE -> n.waystone!!.let { if (com.example.froddom.domain.Waystone.attuned(g.hero, it)) (if (it == com.example.froddom.domain.Waystone.OAKHAVEN) "Waystone" else "Waystone · ${it.displayName}") else "Ancient Waystone" }
  NpcKind.TREASURE_CHEST -> "Treasure Chest"
  NpcKind.LAIR_PORTAL -> n.lair!!.portalName + (if (npcActive(g, n)) "" else " (sealed)")
  NpcKind.LAIR_EXIT -> "Return Portal — " + n.lair!!.bossType.zone.displayName + (if (npcActive(g, n)) "" else " (dark)")
  NpcKind.TOWN_PORTAL -> "Town Portal — Oakhaven Watch"
  NpcKind.FIELD_PORTAL -> "Town Portal — ${g.portalHub.removePrefix("the ")}"
  NpcKind.RETURN_PORTAL -> "Return Portal — " + g.world.returnPortalTo?.let { g.world.zoneAt(it).displayName }.orEmpty()
  NpcKind.FOUNDRY_GATE -> if (g.hero.foundryUnlocked) "Coppermill Foundry" else "Sluice-Gate (chained)"
  NpcKind.FOUNDRY_EXIT -> "To the Sunken Abbey"
  NpcKind.HIGHROAD_GATE -> if (g.hero.highroadUnlocked) "King's Highroad" else "Highroad Gate (barred)"
  NpcKind.HIGHROAD_EXIT -> "To the Foundry"
  NpcKind.SHRINE -> n.shrine!!.displayName
  NpcKind.CAUSEWAY_EXIT -> "Road to Oakhaven Watch"
  NpcKind.ABBEY_POSTERN -> if (npcActive(g, n)) "Abbey Postern · Sunken Abbey" else "Abbey Postern (barred)"
  NpcKind.RIFT_STONE -> if (npcActive(g, n)) "Shattered Crown Rift Stone" else "Rift Stone (dormant)"
  NpcKind.RIFT_EXIT -> "Rift Portal — ${hubPlate(g.mapHome)}"
  NpcKind.ASTROLABE -> if (npcActive(g, n)) "Starlight Astrolabe" else "Starlight Astrolabe (dark)"
  NpcKind.VISION_EXIT -> "Vision Portal — ${hubPlate(g.mapHome)}"
  NpcKind.CELLAR_DOOR -> g.world.cellars[n.id].zone.displayName
  NpcKind.CELLAR_EXIT -> "To " + g.world.cellars[n.id].region.displayName
  NpcKind.BLIGHT_TOTEM -> if (g.eventOf(n)?.stage == EventStage.CLEARED) "Cleansed Cache" else "Cursed Blight Totem"
  NpcKind.GILDED_CHEST -> "Gilded Chest"
  NpcKind.PROVING_EXIT -> "Portal — Oakhaven Watch"
  // Session 45: Act II.
  NpcKind.DESCENT_STAIR -> if (g.hero.act2.descentOpen) "Deepdelve Descent Stair" else "Rusted Mole-Stair (sealed)"
  NpcKind.HOLD_STAIR -> "Stair to Vane's Court"
  NpcKind.PIP -> "Pip the Lamplighter"
  NpcKind.WILDS_TUNNEL -> "The Fungal Wilds · Lv 21–23"
  NpcKind.GALLERY_TUNNEL -> if (g.hero.act2.galleriesOpen) "The Crystal Galleries · Lv 23–25" else "Crystal Galleries (rockfall)"
  NpcKind.WILDS_EXIT, NpcKind.GALLERY_EXIT -> "To the Lantern-Hold"
  NpcKind.WATCHPOST -> "Lamplighter Watchpost"
  NpcKind.DEEP_GATE -> if (g.hero.act2.deepGateOpen) "The Runesaw Halls · Lv 25–27" else "Deep Cavern Gate (sealed)"
  // Session 79: the two mid-Act chapters.
  NpcKind.HALLS_EXIT -> "To the Crystal Galleries"
  NpcKind.RUNE_BRAKE -> if (npcActive(g, n)) "Rune-Brake" else "Rune-Brake (set)"
  NpcKind.LOWER_GATE -> if (npcActive(g, n)) "The Sunken Mycelium · Lv 26–28" else "Lower Mill Gate (locked)"
  NpcKind.MEWS_GATE -> if (npcActive(g, n)) "The Gilded Mews · Lv 36–38" else "Falconers' Stair (locked)"
  NpcKind.MEWS_EXIT -> "To the Belfry"
  NpcKind.SUN_STANDARD -> if (npcActive(g, n)) "Great Sun-Standard" else "Great Sun-Standard (struck)"
  NpcKind.SLUICE_VALVE -> if (npcActive(g, n)) "Ancient Sluice-Valve" else "Sluice-Valve (open)"
  NpcKind.MYCELIUM_EXIT -> "To the Runesaw Halls"
  NpcKind.THRONE_GATE -> if (g.hero.act2.throneOpen) "The Hollow Throne · Lv 28–30" else "Hollow Throne (locked)"
  NpcKind.THRONE_EXIT -> "To the Root-Vaults"
  NpcKind.VAULTS_GATE -> "The Petrified Root-Vaults · Lv 27–29"
  NpcKind.VAULTS_EXIT -> "To the Sunken Mycelium"
  // Session 60: Act III.
  NpcKind.SUNSTONE_LIFT -> if (npcActive(g, n)) "Sunstone Lift · ${com.example.froddom.domain.Act3State.ACT_NUMERAL} · Lv 31–34" else "Sunstone Lift (sealed)"
  NpcKind.RETURN_LIFT -> "Lift to the Lantern-Hold"
  NpcKind.JUNIPER -> "Juniper the Beacon-Keeper"
  NpcKind.SUNSTONE_BEACON -> if (npcActive(g, n)) "Sunstone Beacon (lit)" else "Sunstone Beacon"
  // Session 61: the Clockwork Belfry.
  NpcKind.BELFRY_GATE -> if (npcActive(g, n)) "The Clockwork Belfry · Lv 34–37" else "Belfry Gate (barred)"
  NpcKind.BELFRY_EXIT -> "To the Watchtower"
  // Session 65: the Sunstone Spire Summit.
  NpcKind.SUMMIT_GATE -> if (npcActive(g, n)) "The Sunstone Spire Summit · Lv 37–40" else "Summit Stair (locked)"
  NpcKind.SUMMIT_EXIT -> "To the Gilded Mews"
  // Session 69: Act IV.
  NpcKind.STARLIGHT_LIFT -> if (npcActive(g, n)) "Starlight Lift · ${com.example.froddom.domain.Act4State.ACT_NUMERAL} · Lv 41–44" else "Starlight Lift (dark)"
  NpcKind.STARLIGHT_RETURN -> "Lift to the Spire Summit"
  NpcKind.ASTRONOMER -> "Astronomer Lyra"
  NpcKind.STAR_ROAD -> if (npcActive(g, n)) "Star-Road · The Astral Causeway · Lv 45–47" else "The Star-Road (dark)"
  NpcKind.STAR_ROAD_RETURN -> "Star-Road — Astronomer's Lee" // Session 70; Session 96: it sets a hero down there, not by its other end
  NpcKind.STAR_GATE -> if (npcActive(g, n)) "Star-Gate · The Star-Crown Observatory · Lv 48–50" else "The Star-Gate (shut)"
  NpcKind.STAR_GATE_RETURN -> "Star-Gate — Starlight Sanctuary" // Session 71; Session 96: likewise
  // Session 96: the ways home from the later Acts' bosses.
  NpcKind.BOSS_PORTAL -> "Town Portal — ${hubPlate(com.example.froddom.domain.Waystone.hub(g.world.zoneAt(n.pos).actTab))}"
  NpcKind.SUMMIT_PORTAL -> "Summit Portal — ${hubPlate(com.example.froddom.domain.Waystone.hub(g.world.zoneAt(n.pos).actTab))}" + (if (g.throneBarred(n.kind)) " (dark)" else "")
  NpcKind.OBSERVATORY_PORTAL -> "Observatory Portal — ${hubPlate(com.example.froddom.domain.Waystone.hub(g.world.zoneAt(n.pos).actTab))}" + (if (g.throneBarred(n.kind)) " (dark)" else "")
  NpcKind.CHIME_BELL -> if (npcActive(g, n)) "Chime-Bell" else "Chime-Bell (stilled)"
}

/** How many tiles above its feet a name plate stands (Session 95: here, so the towns' plates can be tested). */
internal fun plateLift(kind: NpcKind, lit: Boolean = true, cleared: Boolean = false): Float = when (kind) {
  NpcKind.ELDER -> 2.3f
  NpcKind.HIGHROAD_GATE -> 3.6f
  NpcKind.CRYPT_ENTRANCE, NpcKind.ABBEY_POSTERN, NpcKind.CELLAR_DOOR -> 3.2f
  NpcKind.BLIGHT_TOTEM -> if (cleared) 1.3f else 2.5f
  NpcKind.FOUNDRY_GATE -> 3.3f
  NpcKind.SHRINE -> 2.2f
  NpcKind.CRYPT_EXIT, NpcKind.FOUNDRY_EXIT, NpcKind.HIGHROAD_EXIT, NpcKind.CAUSEWAY_EXIT, NpcKind.CELLAR_EXIT -> 2.55f
  NpcKind.BLACKSMITH -> 2.0f
  NpcKind.WAYSTONE -> 2.6f
  NpcKind.LAIR_PORTAL -> 2.6f
  NpcKind.ASTROLABE -> 2.7f
  NpcKind.TOWN_PORTAL, NpcKind.BOSS_PORTAL, NpcKind.RIFT_EXIT, NpcKind.VISION_EXIT, NpcKind.FIELD_PORTAL, NpcKind.RETURN_PORTAL, NpcKind.PROVING_EXIT -> 2.25f
  NpcKind.LAIR_EXIT -> 2.3f
  NpcKind.SUMMIT_PORTAL, NpcKind.OBSERVATORY_PORTAL -> 4.6f
  NpcKind.TREASURE_CHEST, NpcKind.GILDED_CHEST -> 1.3f
  NpcKind.PIP, NpcKind.JUNIPER -> 1.95f
  NpcKind.SUNSTONE_LIFT, NpcKind.RETURN_LIFT, NpcKind.STARLIGHT_LIFT, NpcKind.STARLIGHT_RETURN -> 2.1f
  NpcKind.ASTRONOMER -> 2.3f
  NpcKind.STAR_ROAD, NpcKind.STAR_ROAD_RETURN, NpcKind.STAR_GATE, NpcKind.STAR_GATE_RETURN -> 3.4f
  NpcKind.BELFRY_GATE, NpcKind.SUMMIT_GATE, NpcKind.MEWS_GATE, NpcKind.CHIME_BELL -> 3.3f
  NpcKind.SUN_STANDARD -> if (lit) 4.2f else 1.4f
  NpcKind.SUNSTONE_BEACON -> 3.15f
  NpcKind.WILDS_TUNNEL, NpcKind.GALLERY_TUNNEL, NpcKind.DEEP_GATE, NpcKind.LOWER_GATE, NpcKind.THRONE_GATE, NpcKind.VAULTS_GATE -> 3.2f
  NpcKind.DESCENT_STAIR, NpcKind.HOLD_STAIR, NpcKind.WILDS_EXIT, NpcKind.GALLERY_EXIT, NpcKind.MYCELIUM_EXIT, NpcKind.THRONE_EXIT, NpcKind.VAULTS_EXIT, NpcKind.BELFRY_EXIT, NpcKind.SUMMIT_EXIT, NpcKind.HALLS_EXIT, NpcKind.MEWS_EXIT -> 2.55f
  NpcKind.SLUICE_VALVE, NpcKind.RUNE_BRAKE -> 1.9f
  NpcKind.WATCHPOST -> 2.2f
  else -> 1.75f
}

/** Is this NPC "lit": an attuned waystone, an unopened chest, an unlocked lair portal. */
private fun npcActive(g: GameEngine, n: Npc): Boolean = when (n.kind) {
  NpcKind.TREASURE_CHEST -> n.id !in g.openedChests
  NpcKind.LAIR_PORTAL -> g.lairOpen(n.lair!!)
  NpcKind.FOUNDRY_GATE -> g.hero.foundryUnlocked
  NpcKind.HIGHROAD_GATE -> g.hero.highroadUnlocked
  NpcKind.SHRINE -> n.id !in g.usedShrines
  NpcKind.LAIR_EXIT -> !g.world.isSealed(n.lair!!)
  NpcKind.WAYSTONE -> com.example.froddom.domain.Waystone.attuned(g.hero, n.waystone!!)
  NpcKind.ABBEY_POSTERN -> g.hero.cryptUnlocked && (g.enemies.none { it.type == EnemyType.GATEKEEPER_VESPER && it.alive } ||
    g.hero.causewayQuest.stage.ordinal >= com.example.froddom.domain.QuestStage.READY_TO_TURN_IN.ordinal)
  // Session 27: lit while Rifts can be (or are) open.
  NpcKind.RIFT_STONE -> com.example.froddom.domain.Rifts.unlocked(g.hero) || g.riftRun != null
  NpcKind.ASTROLABE -> com.example.froddom.domain.StarChart.awake(g.hero)
  // Session 45: Act II.
  NpcKind.DESCENT_STAIR -> g.hero.act2.descentOpen
  NpcKind.GALLERY_TUNNEL -> g.hero.act2.galleriesOpen
  NpcKind.DEEP_GATE -> g.hero.act2.deepGateOpen
  NpcKind.THRONE_GATE -> g.hero.act2.throneOpen
  NpcKind.RUNE_BRAKE -> !g.hero.act2.brakeSet(n.id) // Session 79
  NpcKind.LOWER_GATE -> g.hero.act2.lowerGateOpen
  NpcKind.MEWS_GATE -> g.hero.act3.mewsOpen
  NpcKind.SUN_STANDARD -> !g.hero.act3.coloursStruck
  NpcKind.SLUICE_VALVE -> !g.hero.act2.valveTurned(n.id)
  NpcKind.WATCHPOST -> g.hero.act2.galleriesOpen
  NpcKind.SUNSTONE_LIFT -> com.example.froddom.domain.Act3State.liftOpen(g.hero)
  NpcKind.SUNSTONE_BEACON -> g.hero.act3.beaconLit(n.id)
  NpcKind.BELFRY_GATE -> g.hero.act3.belfryOpen
  NpcKind.SUMMIT_GATE -> g.hero.act3.summitOpen
  NpcKind.CHIME_BELL -> !g.hero.act3.bellStilled(n.id)
  NpcKind.STARLIGHT_LIFT -> com.example.froddom.domain.Act4State.bridgeOpen(g.hero) // Session 69
  NpcKind.STAR_ROAD -> g.hero.act4.sanctumCleared
  NpcKind.STAR_GATE -> g.hero.act4.roadCleared // Session 70
  else -> true
}

fun DrawScope.drawNpc(
  kind: NpcKind, c: Offset, u: Float, ink: Stroke, time: Float, cryptOpen: Boolean = true,
  active: Boolean = true, variant: Int = 0, greet: Float = 99f, faceRight: Boolean = true, near: Boolean = false, mirror: Boolean = false,
) {
  // Session 8: the hand-inked props, whose two frames are states (fire banked / roaring, chest shut /
  // open on its gold, waystone dormant / awake).
  // Session 26: three tiers of portal art: the Ancient Waystone's monolith (fast travel, below), the carved stone arch
  // (the permanent lair portals, both ends) and the freestanding vortex (temporary: a slain boss's way home, Rift exits).
  val portal = when (kind) {
    NpcKind.LAIR_PORTAL -> drawStonePortal(c, u, time, Lair.entries[variant], active, big = true)
    NpcKind.LAIR_EXIT -> drawStonePortal(c, u, time, Lair.entries[variant], active, big = false)
    NpcKind.SUMMIT_PORTAL, NpcKind.OBSERVATORY_PORTAL -> true // Session 96: the thrones themselves (SpireArt)
    NpcKind.TOWN_PORTAL, NpcKind.BOSS_PORTAL -> drawVortexPortal(c, u, time, Palette.Gold)
    NpcKind.RIFT_EXIT -> drawVortexPortal(c, u, time, if (variant == 1) Palette.Gold else Color(0xFFB45CFF))
    NpcKind.VISION_EXIT -> drawVortexPortal(c, u, time, if (variant == 1) Palette.Gold else Color(0xFF7FA8FF))
    else -> false
  }
  if (portal) return
  val prop = SpriteId.prop(kind)
  if (prop != null && SpriteBank.has(prop) && drawPropSprite(kind, prop, c, u, time, active, near)) return
  // Session 7: the hand-inked town folk (Garrick hammers in time with his anvil, see drawGarrick).
  val sprite = SpriteId.of(kind)
  if (sprite != null && kind != NpcKind.BLACKSMITH && SpriteBank.has(sprite)) {
    shadow(c, u * 0.45f)
    val f = SpriteAnimation.frame(SpriteMotion(time, moving = false, facingRight = faceRight, sinceAction = greet, phase = sprite.ordinal * 0.37f))
    drawSprite(sprite, f, c, u, colorFilter = if (kind == NpcKind.JUNIPER) JuniperTint else null)
    return
  }
  when (kind) {
    NpcKind.WAYSTONE -> drawWaystone(c, u, ink, time, active)
    NpcKind.TREASURE_CHEST -> drawTreasureChest(c, u, ink, time, opened = !active)
    NpcKind.LAIR_PORTAL -> drawPortal(c, u, ink, time, Lair.entries[variant], active, big = true)
    NpcKind.LAIR_EXIT -> drawPortal(c, u, ink, time, Lair.entries[variant], active, big = false)
    NpcKind.SUMMIT_PORTAL, NpcKind.OBSERVATORY_PORTAL -> Unit
    NpcKind.TOWN_PORTAL, NpcKind.BOSS_PORTAL, NpcKind.PROVING_EXIT -> drawTownPortal(c, u, ink, time)
    // Session 30: the hero's own pair, in Diablo II's blue.
    NpcKind.FIELD_PORTAL, NpcKind.RETURN_PORTAL -> if (!drawVortexPortal(c, u, time, ReturnBlue)) drawTownPortal(c, u, ink, time)
    NpcKind.STASH -> drawStashChest(c, u, ink, time)
    NpcKind.BLACKSMITH -> drawGarrick(c, u, ink, time, greet)
    NpcKind.CRYPT_ENTRANCE -> drawCryptEntrance(c, u, time, cryptOpen)
    NpcKind.ABBEY_POSTERN -> drawCryptEntrance(c, u, time, active)
    NpcKind.CELLAR_DOOR -> drawCryptEntrance(c, u, time, open = true)
    // Session 29: their art follows their event's stage (see [drawWildEvent]).
    NpcKind.BLIGHT_TOTEM, NpcKind.GILDED_CHEST -> Unit
    NpcKind.CRYPT_EXIT, NpcKind.FOUNDRY_EXIT, NpcKind.HIGHROAD_EXIT, NpcKind.CAUSEWAY_EXIT, NpcKind.CELLAR_EXIT -> drawExitStairs(c, u, time, mirror)
    // Session 45: Act II's stairs, tunnels, Pip's stand-in, the Watchpost beacon and the deep gate.
    NpcKind.DESCENT_STAIR, NpcKind.HOLD_STAIR, NpcKind.WILDS_EXIT, NpcKind.GALLERY_EXIT, NpcKind.MYCELIUM_EXIT, NpcKind.THRONE_EXIT, NpcKind.VAULTS_EXIT, NpcKind.BELFRY_EXIT, NpcKind.SUMMIT_EXIT, NpcKind.HALLS_EXIT, NpcKind.MEWS_EXIT -> {
      // Session 59: the caverns' stairs stand so near the west edge that their stones overhung it.
      val inset = if (kind == NpcKind.DESCENT_STAIR || kind == NpcKind.HOLD_STAIR) 0f else u * 0.22f
      drawExitStairs(c + Offset(inset, 0f), u, time, mirror)
      if (kind == NpcKind.DESCENT_STAIR && active) drawGlow(c, u * 1.2f, Color(0xFFFFB347), 0.35f)
    }
    NpcKind.WILDS_TUNNEL, NpcKind.GALLERY_TUNNEL -> drawCryptEntrance(c, u, time, active)
    NpcKind.DEEP_GATE, NpcKind.LOWER_GATE -> drawCryptEntrance(c, u, time, active)
    // Session 79: the mill's brake is a valve wheel whose runes burn until it is set; the Mews' colours fly until they are struck.
    NpcKind.RUNE_BRAKE -> {
      drawProp(SpriteId.valve(turned = false), c, u, u * 0.9f, colorFilter = if (active) null else LootedTint)
      if (active) drawGlow(c + Offset(0f, -u * 0.9f), u * 1.1f, RuneFire, 0.32f + 0.12f * sin(time * 3.1f + variant))
    }
    NpcKind.SUN_STANDARD -> drawStandard(c, u * 1.35f, time, flying = active)
    NpcKind.VAULTS_GATE, NpcKind.THRONE_GATE -> drawPetrifiedGate(c, u, time, active) // Session 52
    // Session 49: a Sluice-Valve glints until it is turned; then (Session 51) it stands open, spray and cool light rising from its outfall.
    NpcKind.SLUICE_VALVE -> {
      drawProp(SpriteId.valve(turned = !active), c, u, u * 0.9f)
      if (active) drawGlow(c + Offset(0f, -u * 0.9f), u * 1.1f, Color(0xFFFFC25E), 0.2f + 0.1f * sin(time * 2.4f))
      else for (k in 0 until 6) {
        val p = (time * 0.5f + k / 6f).let { it - floor(it) }
        drawGlow(c + Offset(u * (0.3f + 0.45f * sin(k * 2.3f)), -u * 0.7f * p), u * 0.26f, Color(0xFF8FE8E0), 0.35f * (1f - p))
      }
    }
    NpcKind.PIP, NpcKind.JUNIPER -> drawPipFallback(c, u, time)
    // Session 60: Act III's two lifts and its beacons.
    NpcKind.SUNSTONE_LIFT, NpcKind.RETURN_LIFT -> drawSunLift(c, u, time, active)
    // Session 69: Act IV's.
    NpcKind.STARLIGHT_LIFT, NpcKind.STARLIGHT_RETURN -> drawSunLift(c, u, time, active, starlit = true)
    NpcKind.STAR_ROAD, NpcKind.STAR_ROAD_RETURN, NpcKind.STAR_GATE, NpcKind.STAR_GATE_RETURN -> drawStarRoad(c, u, time, active)
    NpcKind.ASTRONOMER -> drawPipFallback(c, u, time)
    NpcKind.BELFRY_GATE, NpcKind.SUMMIT_GATE, NpcKind.MEWS_GATE -> drawSluiceGate(c, u, time, active) // Session 61
    NpcKind.CHIME_BELL -> drawWallBell(c, u, time + variant * 0.9f, rings = active, tall = 1.45f, hang = 2.75f)
    NpcKind.SUNSTONE_BEACON -> drawBeacon(c, u, time, active, LootedTint)
    NpcKind.WATCHPOST -> {
      if (active) drawGlow(c + Offset(0f, -u * 0.8f), u * 2.6f, Color(0xFFFFB347), 0.45f + 0.08f * sin(time * 5f))
      drawBrazier(c, u, time, 3.1f)
      if (!active) drawCircle(Color(0x99101418), u * 0.5f, c + Offset(0f, -u * 0.9f))
    }
    NpcKind.RIFT_STONE -> drawRiftStone(c, u, time, active)
    NpcKind.ASTROLABE -> drawAstrolabe(c, u, time, active)
    NpcKind.VISION_EXIT -> drawTownPortal(c, u, ink, time)
    NpcKind.RIFT_EXIT -> if (variant == 1) drawTownPortal(c, u, ink, time) else drawRiftPortal(c, u, ink, time)
    NpcKind.FOUNDRY_GATE -> drawSluiceGate(c, u, time, active)
    NpcKind.HIGHROAD_GATE -> drawHighroadGate(c, u, time, active)
    NpcKind.SHRINE -> drawShrine(c, u, time, ShrineKind.entries[variant], active)
    NpcKind.CAMPFIRE -> {
      drawCircle(Color(0x44FFB347), u * (1.1f + 0.08f * sin(time * 7f)), c)
      for (i in 0 until 7) {
        val a = i / 7f * 2f * PI.toFloat()
        drawCircle(Color(0xFF7E7E7E), u * 0.13f, c + Offset(cos(a), sin(a) * 0.6f) * (u * 0.55f))
      }
      drawLine(LogDark, c + Offset(-u * 0.4f, u * 0.1f), c + Offset(u * 0.4f, -u * 0.05f), u * 0.16f, StrokeCap.Round)
      drawLine(Log, c + Offset(-u * 0.4f, -u * 0.05f), c + Offset(u * 0.4f, u * 0.1f), u * 0.16f, StrokeCap.Round)
      val flick = sin(time * 11f) * u * 0.06f
      val outer = Path().apply {
        moveTo(c.x - u * 0.35f, c.y); quadraticTo(c.x - u * 0.3f, c.y - u * 0.6f, c.x + flick, c.y - u * 1.0f)
        quadraticTo(c.x + u * 0.3f, c.y - u * 0.6f, c.x + u * 0.35f, c.y); close()
      }
      drawPath(outer, Color(0xFFF0582A))
      val inner = Path().apply {
        moveTo(c.x - u * 0.18f, c.y); quadraticTo(c.x - u * 0.15f, c.y - u * 0.35f, c.x - flick, c.y - u * 0.6f)
        quadraticTo(c.x + u * 0.15f, c.y - u * 0.35f, c.x + u * 0.18f, c.y); close()
      }
      drawPath(inner, Color(0xFFFFD34A))
    }
    NpcKind.ELDER -> {
      shadow(c, u * 0.45f)
      val bob = sin(time * 2f) * u * 0.02f
      val body = c + Offset(0f, -u * 0.45f + bob)
      drawLine(Color(0xFF6B4423), c + Offset(u * 0.45f, 0f), c + Offset(u * 0.55f, -u * 1.3f), u * 0.08f, StrokeCap.Round)
      drawCircle(Color(0xFF7FD860), u * 0.09f, c + Offset(u * 0.55f, -u * 1.35f))
      drawOval(Color(0xFF6E4B2A), Offset(body.x - u * 0.42f, body.y - u * 0.35f), Size(u * 0.84f, u * 0.8f))
      drawOval(Palette.Ink, Offset(body.x - u * 0.42f, body.y - u * 0.35f), Size(u * 0.84f, u * 0.8f), style = ink)
      val head = body + Offset(0f, -u * 0.5f)
      drawCircle(Color(0xFF9AA0A6), u * 0.32f, head)
      drawOval(Color.White, Offset(head.x - u * 0.08f, head.y - u * 0.32f), Size(u * 0.16f, u * 0.5f))
      drawOval(Color(0xFF222222), Offset(head.x - u * 0.24f, head.y - u * 0.25f), Size(u * 0.12f, u * 0.32f))
      drawOval(Color(0xFF222222), Offset(head.x + u * 0.12f, head.y - u * 0.25f), Size(u * 0.12f, u * 0.32f))
      drawCircle(Palette.Ink, u * 0.32f, head, style = ink)
      drawCircle(Color.Black, u * 0.05f, head + Offset(0f, u * 0.2f))
      // spectacles
      drawCircle(Palette.Gold, u * 0.07f, head + Offset(-u * 0.13f, -u * 0.02f), style = Stroke(u * 0.025f))
      drawCircle(Palette.Gold, u * 0.07f, head + Offset(u * 0.13f, -u * 0.02f), style = Stroke(u * 0.025f))
    }
    NpcKind.QUARTERMASTER -> {
      shadow(c, u * 0.45f)
      val body = c + Offset(0f, -u * 0.4f)
      for (i in 0 until 9) {
        val a = PI.toFloat() + i / 8f * PI.toFloat()
        drawThornSpike(body, u * 0.62f, a, Color(0xFF5A3A1E))
      }
      drawCircle(Color(0xFF8A5A30), u * 0.42f, body)
      drawCircle(Palette.Ink, u * 0.42f, body, style = ink)
      drawRect(Color(0xFFE8E2D0), Offset(body.x - u * 0.22f, body.y - u * 0.05f), Size(u * 0.44f, u * 0.42f))
      drawCircle(Color(0xFFF0C9A0), u * 0.22f, body + Offset(u * 0.18f, -u * 0.15f))
      drawCircle(Color.Black, u * 0.04f, body + Offset(u * 0.25f, -u * 0.2f))
      drawCircle(Color.Black, u * 0.05f, body + Offset(u * 0.38f, -u * 0.1f))
      drawCircle(Palette.Gold, u * 0.14f, body + Offset(-u * 0.55f, u * 0.2f))
      drawCircle(Palette.Ink, u * 0.14f, body + Offset(-u * 0.55f, u * 0.2f), style = Stroke(u * 0.03f))
    }
  }
}

internal fun DrawScope.drawThornSpike(center: Offset, len: Float, a: Float, color: Color) {
  val tip = center + Offset(cos(a), sin(a)) * len
  val side = Offset(-sin(a), cos(a)) * (len * 0.18f)
  val base = center + Offset(cos(a), sin(a)) * (len * 0.4f)
  val path = Path().apply { moveTo(base.x + side.x, base.y + side.y); lineTo(tip.x, tip.y); lineTo(base.x - side.x, base.y - side.y); close() }
  drawPath(path, color)
  drawPath(path, Palette.Ink, style = Stroke(len * 0.05f))
}

/** Session 12: which quest badge each town quest-giver wears ("?" beats "!"). */
fun townBadges(hero: HeroState): Map<NpcKind, QuestBadge> = buildMap {
  QuestBadges.of(hero, QuestGiver.ELDER)?.let { put(NpcKind.ELDER, it) }
  QuestBadges.of(hero, QuestGiver.QUARTERMASTER)?.let { put(NpcKind.QUARTERMASTER, it) }
  QuestBadges.of(hero, QuestGiver.BLACKSMITH)?.let { put(NpcKind.BLACKSMITH, it) }
  // Session 45: Pip's Quests V and VI.
  Act2Badge.of(hero)?.let { put(NpcKind.PIP, it) }
  // Session 69: Astronomer Lyra's Quest XIII (Session 70: and XIV).
  when (hero.act4.fragments) {
    com.example.froddom.domain.QuestStage.NOT_STARTED -> put(NpcKind.ASTRONOMER, QuestBadge.AVAILABLE)
    com.example.froddom.domain.QuestStage.READY_TO_TURN_IN -> put(NpcKind.ASTRONOMER, QuestBadge.TURN_IN)
    com.example.froddom.domain.QuestStage.ACTIVE -> Unit
    com.example.froddom.domain.QuestStage.COMPLETE -> when (hero.act4.warden) {
      com.example.froddom.domain.QuestStage.NOT_STARTED -> put(NpcKind.ASTRONOMER, QuestBadge.AVAILABLE)
      com.example.froddom.domain.QuestStage.READY_TO_TURN_IN -> put(NpcKind.ASTRONOMER, QuestBadge.TURN_IN)
      com.example.froddom.domain.QuestStage.ACTIVE -> Unit
      com.example.froddom.domain.QuestStage.COMPLETE -> when (hero.act4.crown) { // Session 71: and XV
        com.example.froddom.domain.QuestStage.NOT_STARTED -> put(NpcKind.ASTRONOMER, QuestBadge.AVAILABLE)
        com.example.froddom.domain.QuestStage.READY_TO_TURN_IN -> put(NpcKind.ASTRONOMER, QuestBadge.TURN_IN)
        else -> Unit
      }
    }
  }
  // Session 60: Juniper's Quest X.
  when (hero.act3.ascent) {
    com.example.froddom.domain.QuestStage.NOT_STARTED -> put(NpcKind.JUNIPER, QuestBadge.AVAILABLE)
    com.example.froddom.domain.QuestStage.READY_TO_TURN_IN -> put(NpcKind.JUNIPER, QuestBadge.TURN_IN)
    com.example.froddom.domain.QuestStage.ACTIVE -> Unit
    // Session 61: and her Quest XII.
    com.example.froddom.domain.QuestStage.COMPLETE -> when (hero.act3.chime) {
      com.example.froddom.domain.QuestStage.NOT_STARTED -> put(NpcKind.JUNIPER, QuestBadge.AVAILABLE)
      com.example.froddom.domain.QuestStage.READY_TO_TURN_IN -> put(NpcKind.JUNIPER, QuestBadge.TURN_IN)
      com.example.froddom.domain.QuestStage.ACTIVE -> Unit
      // Session 65: and Quest XIV; Session 79: XIII comes before it (after it, for a hero who took it before the Mews were built).
      com.example.froddom.domain.QuestStage.COMPLETE -> if (hero.act3.mews == com.example.froddom.domain.QuestStage.READY_TO_TURN_IN) put(NpcKind.JUNIPER, QuestBadge.TURN_IN)
      else if (hero.act3.mews == com.example.froddom.domain.QuestStage.ACTIVE && hero.act3.crown == com.example.froddom.domain.QuestStage.NOT_STARTED) Unit
      else when (if (hero.act3.crown == com.example.froddom.domain.QuestStage.COMPLETE) hero.act3.mews else hero.act3.crown) {
        com.example.froddom.domain.QuestStage.NOT_STARTED -> put(NpcKind.JUNIPER, QuestBadge.AVAILABLE)
        com.example.froddom.domain.QuestStage.READY_TO_TURN_IN -> put(NpcKind.JUNIPER, QuestBadge.TURN_IN)
        else -> Unit
      }
    }
  }
}

/** A bobbing gold "!" or "?" whose bottom sits at [c]. */
private fun DrawScope.drawQuestBadge(badge: QuestBadge, c: Offset, u: Float, time: Float) {
  val at = c + Offset(0f, sin(time * 3f) * u * 0.08f)
  when (badge) {
    QuestBadge.AVAILABLE -> drawQuestMarker(at, u)
    QuestBadge.TURN_IN -> drawTurnInMarker(at, u)
  }
}

/** The gold "?": an inked hook over a dot, the same size as the "!" marker. */
private fun DrawScope.drawTurnInMarker(c: Offset, u: Float) {
  val hook = Path().apply {
    moveTo(c.x - u * 0.13f, c.y - u * 0.25f)
    cubicTo(c.x - u * 0.13f, c.y - u * 0.44f, c.x + u * 0.15f, c.y - u * 0.44f, c.x + u * 0.14f, c.y - u * 0.26f)
    cubicTo(c.x + u * 0.13f, c.y - u * 0.13f, c.x, c.y - u * 0.13f, c.x, c.y - u * 0.01f)
  }
  drawPath(hook, Palette.Ink, style = Stroke(u * 0.15f, cap = StrokeCap.Round))
  drawPath(hook, Palette.Gold, style = Stroke(u * 0.09f, cap = StrokeCap.Round))
  drawCircle(Palette.Gold, u * 0.07f, c + Offset(0f, u * 0.13f))
  drawCircle(Palette.Ink, u * 0.07f, c + Offset(0f, u * 0.13f), style = Stroke(u * 0.03f))
}

private fun DrawScope.drawQuestMarker(c: Offset, u: Float) {
  val path = Path().apply {
    moveTo(c.x - u * 0.12f, c.y - u * 0.35f); lineTo(c.x + u * 0.12f, c.y - u * 0.35f); lineTo(c.x + u * 0.06f, c.y); lineTo(c.x - u * 0.06f, c.y); close()
  }
  drawPath(path, Palette.Gold)
  drawPath(path, Palette.Ink, style = Stroke(u * 0.03f))
  drawCircle(Palette.Gold, u * 0.07f, c + Offset(0f, u * 0.13f))
  drawCircle(Palette.Ink, u * 0.07f, c + Offset(0f, u * 0.13f), style = Stroke(u * 0.03f))
}

private fun DrawScope.drawEnemy(e: Enemy, cam: Camera, hunted: Boolean = false) {
  val u = cam.unit
  val c = cam.s(e.pos)
  val r = e.type.radius * u
  val right = cos(e.facing) >= 0f
  val look = CreatureArt.of(e)
  val sprite = look.sprite
  // Session 34: an elite's shadow and ring are as wide as its stance, however small the creature whose place it takes.
  // Session 80: and a miniboss's stay as they are through its poses.
  val stance = if (e.isElite) u * (if (e.type in MinibossPoses.TYPES) CreatureArt.of(e.type).sprite else sprite).heightTiles * enemySizeMul(e) * 0.3f else 0f
  shadow(c, maxOf(r * 1.25f * enemySizeMul(e), stance))
  // Session 7 Blighted Hunt: the hunted region's creatures seep violet blight.
  if (hunted) drawOval(Color(0x559B3ACF), Offset(c.x - r * 1.5f, c.y - r * 0.6f), Size(r * 3f, r * 1.2f))
  if (e.type == EnemyType.GRIMFANG) drawCircle(Color(0x449BD14A), r * (1.8f + 0.1f * sin(e.animTime * 4f)), c + Offset(0f, -r * 0.3f))
  if (e.type == EnemyType.ABBOT_HOLLOWBONE) drawCircle(Color(0x449B5ACF), r * (1.9f + 0.12f * sin(e.animTime * 3f)), c + Offset(0f, -r * 0.6f))
  if (e.type == EnemyType.FOREMAN_IRONWHISKER) drawCircle(Color(0x44FF8A2A), r * (1.9f + 0.12f * sin(e.animTime * 3f)), c + Offset(0f, -r * 0.6f))
  if (e.type == EnemyType.ARCHON_SOLARIUS) drawGlow(c + Offset(0f, -r * 0.9f), r * (if (e.phaseSeen >= 2) 3.6f else 2.8f), Color(0xFFFFC53D), 0.36f + 0.07f * sin(e.animTime * 3f)) // Session 65
  if (e.type == EnemyType.STAR_SEER_AELIRA) drawGlow(c + Offset(0f, -r * 0.9f), r * (if (e.phaseSeen >= 2) 3.6f else 2.5f), Color(0xFF9CC4FF), 0.3f + 0.06f * sin(e.animTime * 3f)) // Session 69
  if (e.type == EnemyType.LORD_MALAKOR) drawGlow(c + Offset(0f, -r * 0.9f), r * (if (e.phaseSeen >= 2) 3.6f else 2.4f), Color(0xFF9A4DFF), (if (e.phaseSeen >= 2) 0.4f else 0.28f) + 0.06f * sin(e.animTime * 3f)) // Session 70
  // Session 71: gold over blue; and an Astral Minion's own starlight.
  if (e.type == EnemyType.SOVEREIGN_AURELION) drawGlow(c + Offset(0f, -r * 0.9f), r * (if (e.phaseSeen >= 2) 3.9f else 2.7f), if (e.phaseSeen >= 2) Color(0xFFFFCF6B) else Color(0xFFBFD6FF), 0.34f + 0.06f * sin(e.animTime * 3f))
  if (e.type == EnemyType.ASTRAL_MINION) drawGlow(c + Offset(0f, -r * 1.2f), r * 3.4f, Color(0xFF8FE0FF), 0.55f + 0.1f * sin(e.animTime * 5f))
  // Session 68: the heat of Krag's split shell, and the violet of Corvus's flock, from half health.
  if (e.poses.now == KragPose.ENRAGED) drawGlow(c + Offset(0f, -r * 0.9f), r * 2.3f, Color(0xFFFF7A2A), (0.34f + 0.07f * sin(e.animTime * 4f)) * e.poses.blend)
  if (e.poses.now == CorvusPose.SHADOW_FLOCK) drawGlow(c + Offset(0f, -r * 0.9f), r * 3f, Color(0xFF8A5AD8), (0.32f + 0.07f * sin(e.animTime * 4f)) * e.poses.blend)
  if (e.poses.now is GuardianPose) drawGlow(c + Offset(0f, -r * 0.9f), r * (if (e.phaseSeen >= 2) 3.4f else 2.5f), guardianGlow(e.type), 0.28f + 0.06f * sin(e.animTime * 3f)) // Session 99
  if (e.type == EnemyType.VESPERA) drawGlow(c + Offset(0f, -r * 0.8f), r * 2.6f, MushroomGlow, 0.32f + 0.06f * sin(e.animTime * 3f))
  // Session 52: Void-Surge: violet fire, brighter by the stack.
  if (e.surge > 0) {
    drawGlow(c + Offset(0f, -r), r * (2.2f + 0.7f * e.surge), Color(0xFFA24DFF), 0.32f * e.surge + 0.06f * sin(e.animTime * 6f))
    for (i in 0 until 5 * e.surge) {
      val p = (e.animTime * 0.8f + i * 0.217f).let { it - floor(it) }
      drawGlow(c + Offset(r * 1.3f * sin(i * 2.4f + e.animTime), -u * 1.9f * p), u * 0.16f, Color(0xFFD0A0FF), 0.7f * (1f - p))
    }
  }
  if (e.type == EnemyType.INQUISITOR_VANE) drawCircle(Color(0x44FFE08A), r * (2.0f + 0.12f * sin(e.animTime * 3f)), c + Offset(0f, -r * 0.8f))
  val clone = isVaneDouble(e)
  if (e.minion && !clone && e.type != EnemyType.INQUISITOR_ACOLYTE && e.type != EnemyType.CLOCKWORK_SENTINEL && e.type != EnemyType.ASTRAL_MINION) drawOval(Color(0x449BD14A), Offset(c.x - r * 1.2f, c.y - r * 0.45f), Size(r * 2.4f, r * 0.9f))
  // Session 13: Vane's Shadow Clones: a translucent violet double wreathed in smoke.
  if (clone) drawGlow(c + Offset(0f, -r * 0.8f), r * 2.4f, Color(0xFF9B3ACF), 0.55f)
  if (e.riftGuardian && e.poses.now !is GuardianPose) drawCircle(Color(0x55C77DFF), r * (2.2f + 0.15f * sin(e.animTime * 4f)), c + Offset(0f, -r * 0.6f))
  if (e.isWanderer) drawStarlightRing(c, u * sprite.heightTiles * 0.62f, u, e.animTime)
  else if (e.isElite) drawEliteRing(c, maxOf(r * 1.5f, stance * 1.2f), u, e.animTime)
  else if (e.isChampion) {
    val aura = Color(e.rank.color)
    val pulse = 1f + 0.08f * sin(e.animTime * 5f)
    drawOval(aura.copy(alpha = 0.28f), Offset(c.x - r * 1.6f * pulse, c.y - r * 0.7f * pulse), Size(r * 3.2f * pulse, r * 1.4f * pulse))
    drawOval(aura, Offset(c.x - r * 1.6f * pulse, c.y - r * 0.7f * pulse), Size(r * 3.2f * pulse, r * 1.4f * pulse), style = Stroke(u * 0.05f))
    drawCircle(aura.copy(alpha = 0.16f), r * 1.7f, c + Offset(0f, -r * 0.7f))
  }
  // Dormant gargoyles and automata hold still as statues: no breathing until something wakes them.
  val dormant = (e.type == EnemyType.STONE_GARGOYLE || e.type == EnemyType.BRASS_AUTOMATON) && e.state == AiState.IDLE
  val motion = SpriteMotion(
    time = if (dormant) 0f else e.animTime, moving = e.moving && e.type != EnemyType.ARCHON_SOLARIUS, // Session 66: he glides
    facingRight = right, sinceAction = e.sinceAction,
    telegraphing = e.state == AiState.WINDUP, hitFlash = e.hitFlash, phase = (e.id % 7) * 0.23f,
  )
  val sizeMul = enemySizeMul(e)
  // Session 28: a flier beats up and down above its shadow.
  // Session 58: Krag shudders after running into a wall.
  val shudder = if (e.staggered) Offset(u * 0.07f * sin(e.stunTimer * 75f), 0f) else Offset.Zero
  val feet = (if (look.hover > 0f) c - Offset(0f, u * (look.hover + 0.07f * sin(e.animTime * 4f + e.id))) else c) + shudder
  val flashColor = if (e.type.isBoss || e.isChampion) Palette.Gold else if (e.isWanderer) StarTeal else if (clone) Color(0xFFC77DFF) else Color.White
  // Session 27: never vector art. Until the first frame of a creature has loaded it is a smoky shade of its size.
  val drawn = if (BossPose.resting(e.type) != null) drawPosedBoss(e, SpriteAnimation.frame(motion), feet, u, sizeMul, flashColor)
  else drawSprite(sprite, SpriteAnimation.frame(motion), feet, u, sizeMul, flashColor, alpha = if (clone) 0.5f else 1f)
  if (!drawn) {
    val h = u * sprite.heightTiles * sizeMul
    drawGlowOval(c + Offset(0f, -h * 0.5f), h * 0.45f, h * 0.6f, Color(0xFF1E1208), 0.85f)
  }
  if (clone) drawOval(Color(0x449B3ACF), Offset(c.x - r * 1.1f, c.y - u * sprite.heightTiles * sizeMul), Size(r * 2.2f, u * sprite.heightTiles * sizeMul))
  // Session 8: a Wing Warden carries its Lair Seal Key.
  if (e.type.isWarden) {
    val key = e.type.wardenKey!!
    val kp = c + Offset(u * 0.95f, -u * (sprite.heightTiles * sizeMul - 0.2f) + sin(e.animTime * 3f) * u * 0.06f)
    drawSealKeyGlyph(kp, u * 0.22f, key)
  }
  val top = u * (sprite.heightTiles * sizeMul + look.hover)
  if (e.stunTimer > 0f && e.dazzled) {
    // Session 51: dazzled by Pip's Lantern Flare: golden sparks wheel and wink over its head.
    val life = (e.stunTimer / Deepdelve.FLARE_STUN).coerceIn(0f, 1f)
    for (i in 0 until 6) {
      val a = e.animTime * 4.5f + i * 1.047f
      val at = c + Offset(cos(a) * r * 1.1f, -top - u * 0.05f + sin(a) * r * 0.32f)
      val wink = 0.55f + 0.45f * sin(e.animTime * 13f + i * 2.4f)
      drawGlow(at, u * 0.26f, FlareGold, (0.35f + 0.65f * life) * wink)
      drawGlow(at, u * 0.1f, Color.White, wink)
    }
  } else if (e.stunTimer > 0f) {
    // Session 58: dust shaken loose, sifting down over him while he gathers himself.
    if (e.staggered) for (i in 0 until 14) {
      val q = (i * 0.618f + e.stunTimer * -1.6f).let { it - floor(it) }
      val x = r * 1.5f * ((i * 7919 + 13) % 97 / 48.5f - 1f)
      drawGlow(c + Offset(x + u * 0.08f * sin(e.stunTimer * 60f + i), -top * (1.05f - q)), u * (0.16f + 0.16f * q), RamDust, 0.75f * (1f - q * 0.7f))
    }
    for (i in 0 until 3) {
      val a = e.animTime * 5f + i * 2.1f
      drawCircle(Palette.Gold, u * 0.07f, c + Offset(cos(a) * r * 0.8f, -top + sin(a) * r * 0.25f))
    }
  }
  if (e.slowTimer > 0f) drawCircle(Color(0x6640A040), r * 1.2f, c, style = Stroke(u * 0.05f))
  // Session 43: Venom and the other statuses are pips under the health bar now (drawStatusPips), moving with it and its plate.
}

/** Session 11: the creature's size multiplier and the screen height (px) of its drawn top above its feet. */
private fun enemySizeMul(e: Enemy): Float = when {
  e.riftGuardian -> 1.25f
  e.type == EnemyType.KRAG -> 1.35f // Session 68: in his own art (he was a beetle drawn x 2.1)
  e.type.isWarden -> 1.35f
  e.type == EnemyType.BELFRY_MASTER -> 1.35f // Session 68
  e.type.alwaysNamed -> 1.2f
  e.type == EnemyType.VANE_SHADOW -> 0.9f
  e.type == EnemyType.VANE_MIRROR -> 1.05f
  e.type == EnemyType.INQUISITOR_ACOLYTE -> 1.05f
  e.type == EnemyType.CLOCKWORK_SENTINEL -> 1f // Session 65
  e.type == EnemyType.ARCHON_SOLARIUS || e.type == EnemyType.STAR_SEER_AELIRA || e.type == EnemyType.LORD_MALAKOR || e.type == EnemyType.SOVEREIGN_AURELION -> 1.35f
  e.minion -> 0.85f
  e.rank == MonsterRank.RARE -> 1.18f
  e.rank == MonsterRank.MAGIC -> 1.08f
  else -> 1f
}

private fun enemyTop(e: Enemy, u: Float): Float {
  // Session 66: a Sentinel's bar stays where it is as the glaive comes down. Session 68: so do Krag's and Corvus's as they change pose.
  val look = if (e.type == EnemyType.CLOCKWORK_SENTINEL || e.type == EnemyType.KRAG || e.type == EnemyType.BELFRY_MASTER || e.type == EnemyType.STAR_SEER_AELIRA || e.type == EnemyType.LORD_MALAKOR || e.type == EnemyType.SOVEREIGN_AURELION || e.type in MinibossPoses.TYPES || e.poses.now is GuardianPose) CreatureArt.of(e.type) else CreatureArt.of(e)
  return maxOf(u * (look.sprite.heightTiles * enemySizeMul(e) + look.hover), e.type.radius * u * 2.4f)
}

/** Screen y of the top edge of [e]'s overhead health bar. */
private fun healthBarY(e: Enemy, cam: Camera): Float = cam.s(e.pos).y - enemyTop(e, cam.unit) - cam.unit * 0.1f

/**
 * Session 11: overhead health bars are drawn in their own pass after every body, so a packmate's sprite
 * or a wall drawn later in the y-sort can't hide them, and the champion name plate sits above the bar
 * (it used to be placed from the creature's radius, over the top of a tall sprite's bar).
 */
private fun DrawScope.drawEnemyHealthBar(e: Enemy, cam: Camera, shift: Offset) {
  val u = cam.unit
  val c = cam.s(e.pos)
  val w = u * (if (e.rank == MonsterRank.RARE || e.type.isWarden || e.isWanderer) 1.3f else if (e.isChampion) 1.1f else 0.9f)
  val h = u * (if (e.isChampion) 0.15f else 0.12f)
  val bar = Offset(c.x - w / 2f, healthBarY(e, cam)) + shift
  drawRect(Palette.Ink, bar - Offset(2f, 2f), Size(w + 4f, h + 4f))
  drawRect(Color(0xFF5A1010), bar, Size(w, h))
  drawRect(if (e.isWanderer) StarTeal else if (e.isChampion) Color(e.rank.color) else Palette.Blood, bar, Size(w * (e.hp / e.maxHp).coerceIn(0f, 1f), h))
}

/** What the hero is doing this frame, for the sprite (Session 26: shared with the web edition's read-only test hook). */
internal fun heroMotion(g: GameEngine): SpriteMotion {
  val spinning = g.cycloneTimer > 0f
  val leaping = g.leapProgress != null
  // Session 21: a 4-frame sheet runs in its Run frame (and dashes in it) and flinches into Hurt. Session 26: all four heroes
  // have one; the bear's leap and Cyclone keep his hammer-swing frame, whatever hits him meanwhile.
  val fourFrame = SpriteId.of(g.hero.heroClass).hasRunAndHurt
  return SpriteMotion(
    time = g.time, moving = g.walking && !leaping,
    // Fluff Cyclone: the bear whirls, flipping side to side 12 times a second in his swing pose.
    facingRight = if (spinning) floor(g.time * 12f).toInt() % 2 == 0 else cos(g.facing) >= 0f,
    sinceAction = if (spinning || leaping || (g.dashTimer > 0f && !fourFrame)) 0.06f else g.sinceAction, hitFlash = g.hurtFlash,
    runFrames = fourFrame, dashing = g.dashTimer > 0f && !leaping,
    hurt = fourFrame && !spinning && !leaping && (
      g.helpless || g.hurtFlash > 0f || g.sinceSmoke < SMOKE_POSE_HOLD || (g.sinceHurt < HURT_POSE_HOLD && g.sinceAction > SpriteAnimation.ACTION_HOLD)
    ),
  )
}

private fun DrawScope.drawHero(g: GameEngine, cam: Camera, ink: Stroke) {
  val u = cam.unit
  val c = cam.hero(g.pos)
  val r = GameEngine.HERO_RADIUS * u
  val right = cos(g.facing) >= 0f
  val leap = g.leapProgress
  val bob = when {
    leap != null -> sin(leap * PI.toFloat()) * u * 1.3f
    g.walking && !SpriteBank.has(SpriteId.of(g.hero.heroClass)) -> abs(sin(g.time * 13f)) * u * 0.07f
    else -> 0f
  }
  shadow(c, r * (if (leap != null) 0.9f else 1.35f), alpha = if (leap != null) 0.7f else 1f)
  if (g.cycloneTimer > 0f) {
    for (i in 0 until 3) {
      val a = g.time * 14f + i * 2.1f
      drawArc(
        Color(0xFFF3E3BC).copy(alpha = 0.55f), degrees(a.toDouble()).toFloat(), 110f, false,
        Offset(c.x - u * GameEngine.CYCLONE_RADIUS * 0.85f, c.y - r - u * GameEngine.CYCLONE_RADIUS * 0.55f),
        Size(u * GameEngine.CYCLONE_RADIUS * 1.7f, u * GameEngine.CYCLONE_RADIUS * 1.1f), style = Stroke(u * 0.09f, cap = StrokeCap.Round),
      )
    }
  }
  if (g.shield > 0f) {
    // Stuffing Roar's patchwork in pale blue; Session 64: the Mole's Blood-Ward in crimson.
    val stitch = if (g.hero.heroClass == com.example.froddom.domain.HeroClass.WARLOCK) Color(0xFFE0576B) else Color(0xFF9FD8FF)
    drawCircle(stitch.copy(alpha = 0.2f), r * 2.3f, c + Offset(0f, -r - bob))
    drawCircle(stitch, r * 2.3f, c + Offset(0f, -r - bob), style = Stroke(u * 0.045f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(u * 0.16f, u * 0.1f))))
  }
  if (g.inWard()) {
    drawCircle(Palette.Gold.copy(alpha = 0.18f), r * 2.4f, c + Offset(0f, -r))
    drawCircle(Palette.Gold, r * 2.4f, c + Offset(0f, -r), style = Stroke(u * 0.05f))
  }
  if (g.thornsTimer > 0f) {
    // Stuffing Roar's Thorns: a ring of bristling stitched spikes around the bear.
    val tc = c + Offset(0f, -r - bob)
    for (i in 0 until 12) {
      val a = i / 12f * 2f * PI.toFloat() + g.time * 0.8f
      val dir = Offset(cos(a), sin(a) * 0.75f)
      drawLine(Color(0xFFE8752A), tc + dir * (r * 1.9f), tc + dir * (r * 2.6f), u * 0.06f, StrokeCap.Round)
    }
  }
  val heroSprite = SpriteId.of(g.hero.heroClass)
  val motion = heroMotion(g)
  if (g.cloakTimer > 0f || g.lungeEvasionTimer > 0f) {
    // Session 21: cloaked: a soft plum shimmer round the weasel while an Evasion buff runs.
    drawCircle(Color(0xFF8E5A9A).copy(alpha = 0.18f + 0.06f * sin(g.time * 8f)), r * 2.1f, c + Offset(0f, -r - bob))
  }
  if (g.sureCrit) drawCircle(Palette.Gold.copy(alpha = 0.55f), r * 0.32f, c + Offset(r * 1.3f, -r * 3.2f - bob))
  val heroFlash = if (g.hero.heroClass == HeroClass.PALADIN) Palette.Gold else Color.White
  if (drawSprite(heroSprite, SpriteAnimation.frame(motion), c + Offset(0f, -bob), u, flashColor = heroFlash, alpha = if (g.cloakTimer > 0f) 0.62f else 1f)) {
    // drawn as a sprite
  } else translate(c.x, c.y - bob) {
    scale(if (right) 1f else -1f, 1f, pivot = Offset.Zero) {
      when (g.hero.heroClass) {
        HeroClass.PALADIN -> drawCatPaladin(r, ink)
        HeroClass.WARLOCK -> drawMoleWarlock(r, ink, g.time)
        HeroClass.TEDDY_GUARDIAN -> {
          if (g.cycloneTimer > 0f) rotate(sin(g.time * 30f) * 20f, pivot = Offset(0f, -r)) { drawTeddyGuardian(r, ink, g.time) }
          else drawTeddyGuardian(r, ink, g.time)
        }
        HeroClass.WEASEL_SKIRMISHER -> drawWeaselSkirmisher(r, ink, g.time)
      }
    }
  }
  if (g.chilled) {
    drawCircle(Color(0x558FDCFF), r * 1.5f, c + Offset(0f, -r))
    for (i in 0 until 4) {
      val a = g.time * 2f + i * 1.57f
      drawLine(Color(0xFFCFF4FF), c + Offset(cos(a) * r * 1.3f, -r + sin(a) * r * 1.3f), c + Offset(cos(a) * r * 1.7f, -r + sin(a) * r * 1.7f), u * 0.04f)
    }
  }
  if (g.heroStunTimer > 0f) for (i in 0 until 5) {
    // Session 50: stunned: motes of light reeling round the hero's head.
    val a = g.time * 5f + i * 1.257f
    drawGlow(c + Offset(cos(a) * u * 0.5f, -u * 1.55f + sin(a) * u * 0.17f), u * 0.2f, Palette.Gold, 0.85f)
  }
  // Facing pointer, so aim is readable.
  val tip = c + Offset(cos(g.facing), sin(g.facing)) * (u * 0.85f)
  drawCircle(Palette.Gold.copy(alpha = 0.7f), u * 0.06f, tip)
}

/** Portrait/body of the Ginger Cat Paladin, centred on the feet at (0,0), facing right. */
fun DrawScope.drawCatPaladin(r: Float, ink: Stroke) {
  // cape
  val cape = Path().apply { moveTo(-r * 0.5f, -r * 1.9f); lineTo(-r * 1.15f, -r * 0.1f); lineTo(r * 0.1f, -r * 0.2f); close() }
  drawPath(cape, Color(0xFFB8322A))
  drawPath(cape, Palette.Ink, style = ink)
  // body w/ armour
  drawOval(Color(0xFFF08A24), Offset(-r * 0.8f, -r * 1.8f), Size(r * 1.6f, r * 1.8f))
  drawOval(Color(0xFFC9D1D9), Offset(-r * 0.6f, -r * 1.55f), Size(r * 1.2f, r * 1.1f))
  drawOval(Palette.Ink, Offset(-r * 0.8f, -r * 1.8f), Size(r * 1.6f, r * 1.8f), style = ink)
  drawLine(Palette.Gold, Offset(0f, -r * 1.45f), Offset(0f, -r * 0.6f), r * 0.12f)
  drawLine(Palette.Gold, Offset(-r * 0.3f, -r * 1.1f), Offset(r * 0.3f, -r * 1.1f), r * 0.12f)
  // head
  val head = Offset(r * 0.15f, -r * 2.35f)
  for (dx in listOf(-r * 0.45f, r * 0.35f)) {
    val ear = Path().apply { moveTo(head.x + dx - r * 0.2f, head.y - r * 0.4f); lineTo(head.x + dx, head.y - r * 1.0f); lineTo(head.x + dx + r * 0.25f, head.y - r * 0.35f); close() }
    drawPath(ear, Color(0xFFF08A24))
    drawPath(ear, Palette.Ink, style = ink)
  }
  drawCircle(Color(0xFFF08A24), r * 0.7f, head)
  drawLine(Color(0xFFC0601A), head + Offset(-r * 0.2f, -r * 0.65f), head + Offset(-r * 0.1f, -r * 0.35f), r * 0.1f)
  drawLine(Color(0xFFC0601A), head + Offset(r * 0.1f, -r * 0.68f), head + Offset(r * 0.1f, -r * 0.38f), r * 0.1f)
  drawOval(Color(0xFFFFF1DC), Offset(head.x - r * 0.05f, head.y - r * 0.05f), Size(r * 0.75f, r * 0.55f))
  drawCircle(Palette.Ink, r * 0.7f, head, style = ink)
  drawCircle(Color(0xFF2A7A2A), r * 0.13f, head + Offset(r * 0.32f, -r * 0.15f))
  drawCircle(Color.Black, r * 0.07f, head + Offset(r * 0.36f, -r * 0.15f))
  drawCircle(Color(0xFFE87A9A), r * 0.08f, head + Offset(r * 0.62f, r * 0.08f))
  drawLine(Palette.Ink, head + Offset(r * 0.6f, r * 0.15f), head + Offset(r * 1.0f, r * 0.05f), r * 0.03f)
  drawLine(Palette.Ink, head + Offset(r * 0.6f, r * 0.2f), head + Offset(r * 1.0f, r * 0.3f), r * 0.03f)
  // sword
  rotate(-35f, pivot = Offset(r * 0.8f, -r * 0.9f)) {
    drawRect(Color(0xFFE6EBF0), Offset(r * 0.72f, -r * 2.9f), Size(r * 0.18f, r * 2.0f))
    drawRect(Palette.Ink, Offset(r * 0.72f, -r * 2.9f), Size(r * 0.18f, r * 2.0f), style = Stroke(r * 0.06f))
    drawRect(Palette.Gold, Offset(r * 0.45f, -r * 0.95f), Size(r * 0.72f, r * 0.14f))
    drawRect(Color(0xFF6B4423), Offset(r * 0.73f, -r * 0.82f), Size(r * 0.16f, r * 0.35f))
  }
}

/** Portrait/body of the Mole Warlock, centred on the feet at (0,0), facing right. */
fun DrawScope.drawMoleWarlock(r: Float, ink: Stroke, time: Float) {
  // staff
  drawLine(Color(0xFF5A3A1E), Offset(r * 0.95f, -r * 0.1f), Offset(r * 1.15f, -r * 3.1f), r * 0.16f, StrokeCap.Round)
  drawCircle(Palette.Void.copy(alpha = 0.35f), r * (0.55f + 0.08f * sin(time * 5f)), Offset(r * 1.15f, -r * 3.25f))
  drawCircle(Palette.Void, r * 0.28f, Offset(r * 1.15f, -r * 3.25f))
  drawCircle(Palette.Ink, r * 0.28f, Offset(r * 1.15f, -r * 3.25f), style = Stroke(r * 0.06f))
  // robe
  val robe = Path().apply { moveTo(-r * 0.9f, 0f); lineTo(-r * 0.55f, -r * 1.9f); lineTo(r * 0.6f, -r * 1.9f); lineTo(r * 0.9f, 0f); close() }
  drawPath(robe, Color(0xFF4B2C7A))
  drawPath(robe, Palette.Ink, style = ink)
  drawLine(Palette.Gold, Offset(-r * 0.75f, -r * 0.15f), Offset(r * 0.75f, -r * 0.15f), r * 0.1f)
  for (i in 0 until 3) drawCircle(Palette.Gold, r * 0.07f, Offset(-r * 0.3f + i * r * 0.3f, -r * 0.9f))
  // head (mole)
  val head = Offset(r * 0.1f, -r * 2.3f)
  drawCircle(Color(0xFF3B3236), r * 0.68f, head)
  drawCircle(Palette.Ink, r * 0.68f, head, style = ink)
  // hood
  drawArc(Color(0xFF3A2160), 180f, 180f, true, Offset(head.x - r * 0.8f, head.y - r * 0.85f), Size(r * 1.6f, r * 1.3f))
  val tip = Path().apply { moveTo(head.x - r * 0.6f, head.y - r * 0.5f); lineTo(head.x - r * 1.2f, head.y - r * 1.3f); lineTo(head.x - r * 0.1f, head.y - r * 0.8f); close() }
  drawPath(tip, Color(0xFF3A2160))
  drawPath(tip, Palette.Ink, style = Stroke(r * 0.06f))
  drawArc(Palette.Ink, 180f, 180f, true, Offset(head.x - r * 0.8f, head.y - r * 0.85f), Size(r * 1.6f, r * 1.3f), style = ink)
  // pink star nose + tiny eye + claws
  drawCircle(Color(0xFFF49AB0), r * 0.2f, head + Offset(r * 0.72f, r * 0.12f))
  for (i in 0 until 5) {
    val a = i / 5f * 2f * PI.toFloat()
    drawCircle(Color(0xFFF49AB0), r * 0.08f, head + Offset(r * 0.72f, r * 0.12f) + Offset(cos(a), sin(a)) * (r * 0.2f))
  }
  drawCircle(Color.Black, r * 0.06f, head + Offset(r * 0.35f, -r * 0.1f))
  drawOval(Color(0xFFF2C6CF), Offset(r * 0.6f, -r * 1.35f), Size(r * 0.42f, r * 0.3f))
}

private fun DrawScope.drawItemGlyph(slot: Int, c: Offset, s: Float, col: Color) {
  val path = Path().apply { moveTo(c.x, c.y - s); lineTo(c.x + s * 0.8f, c.y); lineTo(c.x, c.y + s * 0.6f); lineTo(c.x - s * 0.8f, c.y); close() }
  drawPath(path, col)
  drawPath(path, Palette.Ink, style = Stroke(s * 0.15f))
  drawCircle(Color.White.copy(alpha = 0.7f), s * 0.18f, c + Offset(-s * 0.2f, -s * 0.3f))
}

private fun DrawScope.drawFx(kind: FxKind, c: Offset, angle: Float, r: Float, p: Float, u: Float) {
  val fade = 1f - p
  when (kind) {
    FxKind.SHADOW_STEP -> {
      // Session 13: Vane's violet smoke: a puff of soot-violet blobs swelling and thinning out.
      for (i in 0 until 7) {
        val a = i / 7f * 2f * PI.toFloat() + p * 1.5f
        val d = r * (0.3f + 0.7f * p)
        drawCircle(Color(0xFF5A2A7A).copy(alpha = 0.55f * fade), r * (0.35f + 0.25f * p), c + Offset(cos(a) * d, sin(a) * d * 0.6f - r * 0.4f))
      }
      drawCircle(Color(0xFFC77DFF).copy(alpha = 0.5f * fade), r * (0.4f + 0.8f * p), c + Offset(0f, -r * 0.4f), style = Stroke(u * 0.08f))
    }
    FxKind.VIPER -> {
      // Session 21: two crossing dirk slashes in a narrow arc (steel-white over a plum smear).
      val deg = degrees(angle.toDouble()).toFloat()
      drawArc(Color(0xFF7A3E6E).copy(alpha = 0.35f * fade), deg - 50f, 100f, true, Offset(c.x - r, c.y - r), Size(r * 2, r * 2))
      for (k in 0 until 2) {
        val rr = r * (0.75f + 0.25f * k)
        val sweep = 84f * (0.5f + 0.5f * p)
        drawCrescent(c, rr, radians((deg - 48f + 14f * k + sweep / 2f).toDouble()).toFloat(), sweep, 0.2f, Color.White, fade)
      }
    }
    FxKind.LUNGE -> {
      // Session 21: a violet-black streak along the lunge's lane, with trailing smoke wisps.
      val dir = Offset(cos(angle), sin(angle))
      val end = c + dir * r
      drawLine(Color(0xFF3A1E3E).copy(alpha = 0.6f * fade), c, end, u * 0.55f * fade + 1f, StrokeCap.Round)
      drawLine(Color(0xFFE8D8F0).copy(alpha = fade), c, end, u * 0.1f, StrokeCap.Round)
      for (i in 0 until 4) drawCircle(Color(0xFF8E7A94).copy(alpha = 0.4f * fade), u * (0.25f + 0.2f * p), c + dir * (r * i / 4f) + Offset(0f, -u * 0.2f))
    }
    FxKind.SMOKE -> {
      for (i in 0 until 8) {
        val a = i / 8f * 2f * PI.toFloat()
        val d = r * (0.2f + 0.8f * p)
        drawCircle(Color(0xFF9A8CA0).copy(alpha = 0.5f * fade), u * (0.4f + 0.4f * p), c + Offset(cos(a) * d, sin(a) * d * 0.7f - u * 0.4f))
      }
    }
    FxKind.RIFT_BURST -> {
      drawGlow(c, r * (0.6f + p), Color(0xFFB45CFF), 0.6f * fade)
      for (i in 0 until 8) {
        val a = i / 8f * 2f * PI.toFloat() + 0.3f
        drawLine(Color(0xFFFFE6A0).copy(alpha = fade), c + Offset(cos(a), sin(a)) * (r * 0.3f * p), c + Offset(cos(a), sin(a)) * (r * (0.5f + 0.7f * p)), u * 0.07f, StrokeCap.Round)
      }
    }
    FxKind.CLEAVE -> {
      val start = degrees(angle.toDouble()).toFloat() - 72f
      // Session 26: a faint wedge under a tapered golden sickle that follows the blade round.
      val sweep = 144f * (0.4f + 0.6f * p)
      val mid = radians((start + sweep / 2f).toDouble()).toFloat()
      drawArc(Palette.Gold.copy(alpha = 0.28f * fade), start, sweep, true, Offset(c.x - r, c.y - r), Size(r * 2, r * 2))
      drawCrescent(c, r, mid, sweep, 0.34f, Palette.Gold, 0.75f * fade)
      drawCrescent(c, r, mid, sweep * 0.9f, 0.16f, Color.White, fade)
    }
    FxKind.SLAM -> {
      drawCircle(Palette.Gold.copy(alpha = 0.35f * fade), r * p, c)
      drawCircle(Color.White.copy(alpha = fade), r * p, c, style = Stroke(u * 0.15f * fade + 1f))
      for (i in 0 until 8) {
        val a = i / 8f * 2f * PI.toFloat()
        drawLine(Palette.Gold.copy(alpha = fade), c + Offset(cos(a), sin(a)) * (r * p * 0.5f), c + Offset(cos(a), sin(a)) * (r * p), u * 0.08f)
      }
    }
    FxKind.GEODE_QUAKE -> {
      // Session 56: amber light running out through the ground, with chips of geode thrown up along it.
      drawGlowOval(c, r * (0.5f + 0.8f * p), r * (0.4f + 0.65f * p), Color(0xFFFFA62B), 0.85f * fade)
      drawGlowOval(c, r * 0.6f * (1f - 0.5f * p), r * 0.45f * (1f - 0.5f * p), Color(0xFFFFF0C0), 0.8f * fade)
      for (i in 0 until 16) {
        val a = i * 2.399f
        val d = r * p * (0.55f + 0.45f * ((i * 7) % 5) / 4f)
        val hop = u * (0.5f + 0.2f * (i % 3)) * 4f * p * (1f - p)
        drawCircle(Color(if (i % 3 == 0) 0xFFC79BFF else 0xFFFFC860).copy(alpha = fade), u * (0.05f + 0.025f * (i % 3)), c + Offset(cos(a) * d, sin(a) * d * 0.8f - hop))
      }
    }
    FxKind.RAM_DUST -> {
      // Session 58: a billow of cave dust with a flash of amber under it and chips of rock thrown up.
      drawGlowOval(c, r * (0.5f + 0.5f * p), r * (0.36f + 0.36f * p), RamAmber, 0.55f * fade * fade)
      for (i in 0 until 9) {
        val a = i * 2.399f
        val d = r * (0.25f + 0.65f * p) * (0.6f + 0.4f * ((i * 5) % 7) / 6f)
        drawGlow(c + Offset(cos(a) * d, sin(a) * d * 0.7f - r * 0.35f * p), r * (0.36f + 0.3f * p), RamDust, 0.6f * fade)
      }
      for (i in 0 until 8) {
        val a = i * 2.399f + 1f
        val hop = u * (0.6f + 0.25f * (i % 3)) * 4f * p * (1f - p)
        drawCircle(Color(if (i % 3 == 0) 0xFFC79BFF else 0xFF8A7458).copy(alpha = fade), u * (0.05f + 0.025f * (i % 3)), c + Offset(cos(a) * r * p, sin(a) * r * p * 0.8f - hop))
      }
    }
    FxKind.SPORE_PULSE -> {
      drawGlowOval(c, r * (0.4f + 0.75f * p), r * (0.35f + 0.6f * p), Color(0xFF4FE0C0), 0.6f * fade)
      for (i in 0 until 20) {
        val a = i * 2.399f
        val d = r * (0.15f + 0.85f * p) * (0.5f + 0.5f * ((i * 3) % 7) / 6f)
        drawCircle(Color(if (i % 4 == 0) 0xFFC79BFF else 0xFF9FFFE4).copy(alpha = fade), u * (0.05f + 0.02f * (i % 3)), c + Offset(cos(a) * d, sin(a) * d * 0.8f - u * 0.5f * p))
      }
    }
    FxKind.SUNLANCE -> {
      // Session 67: a soft column of sunlight that thins as it fades, and the glow it leaves on the ground.
      drawGlowOval(c, r * (0.6f + 0.5f * p), r * (0.45f + 0.4f * p), Color(0xFFFFB63A), 0.8f * fade)
      for (i in 0 until 5) drawGlowOval(c + Offset(0f, -u * (0.4f + 0.95f * i)), u * 0.5f * (1f - 0.5f * p), u * 0.95f, Color(0xFFFFE7A0), 0.75f * fade)
      for (i in 0 until 10) {
        val a = i * 2.399f
        drawCircle(Color(0xFFFFE08A).copy(alpha = fade), u * (0.04f + 0.02f * (i % 3)), c + Offset(cos(a) * r * p, sin(a) * r * p * 0.8f - u * 0.7f * p))
      }
    }
    FxKind.SHADE_WAIT -> {
      // Session 67: midnight-blue light gathering where the hero stood, as twelve motes tick round it.
      drawGlowOval(c + Offset(0f, -u * 0.45f), u * 0.5f, u * 0.85f, Color(0xFF4C7BE0), 0.35f + 0.4f * p)
      for (i in 0 until 12) if (i <= p * 12f) {
        val a = (i / 12f - 0.25f) * 2f * PI.toFloat()
        drawCircle(Color(0xFFA8D8FF).copy(alpha = 0.85f), u * 0.06f, c + Offset(cos(a) * u * 0.8f, sin(a) * u * 0.6f))
      }
    }
    FxKind.SHADE_STRIKE -> {
      drawGlowOval(c, r * (0.4f + 0.75f * p), r * (0.35f + 0.6f * p), Color(0xFF3F6FE0), 0.8f * fade)
      drawGlowOval(c, r * 0.5f * (1f - 0.5f * p), r * 0.4f * (1f - 0.5f * p), Color(0xFFC8ECFF), 0.8f * fade)
      for (i in 0 until 16) {
        val a = i * 2.399f
        val d = r * p * (0.55f + 0.45f * ((i * 7) % 5) / 4f)
        drawCircle(Color(if (i % 3 == 0) 0xFFE0B860 else 0xFF9FD4FF).copy(alpha = fade), u * (0.05f + 0.02f * (i % 3)), c + Offset(cos(a) * d, sin(a) * d * 0.8f))
      }
    }
    FxKind.LAST_LIGHT -> {
      drawGlowOval(c + Offset(0f, -u * 0.4f), r * (0.7f + 0.6f * p), r * (0.7f + 0.6f * p), Color(0xFFFFC04A), 0.8f * fade)
      for (i in 0 until 14) {
        val a = i * 2.399f
        drawCircle(Color(0xFFFFEDB0).copy(alpha = fade), u * (0.05f + 0.02f * (i % 3)), c + Offset(cos(a) * r * (0.4f + 0.8f * p), sin(a) * r * 0.6f - u * (0.4f + 1.2f * p)))
      }
    }
    FxKind.NOVA -> {
      drawCircle(Palette.Void.copy(alpha = 0.35f * fade), r * p, c)
      drawCircle(Color(0xFFE0B0FF).copy(alpha = fade), r * p, c, style = Stroke(u * 0.12f))
    }
    FxKind.DASH -> {
      for (i in 0 until 3) {
        val back = c - Offset(cos(angle), sin(angle)) * (u * (0.4f + i * 0.4f))
        drawLine(Color.White.copy(alpha = fade * 0.6f), back + Offset(0f, -u * (0.3f + i * 0.2f)), back + Offset(-cos(angle) * u * 0.6f, -u * (0.3f + i * 0.2f)), u * 0.06f)
      }
    }
    FxKind.BLINK -> {
      drawOval(Color(0xFF5A3A1E).copy(alpha = fade), Offset(c.x - u * 0.7f, c.y - u * 0.25f), Size(u * 1.4f, u * 0.5f))
      for (i in 0 until 6) {
        val a = i / 6f * 2f * PI.toFloat()
        drawCircle(Color(0xFF8A6A40).copy(alpha = fade), u * 0.1f, c + Offset(cos(a) * u * 0.8f * p, -abs(sin(a)) * u * 0.8f * p))
      }
    }
    FxKind.LEVEL_UP -> {
      drawCircle(Palette.Gold.copy(alpha = 0.3f * fade), r * (0.5f + p), c + Offset(0f, -u * 0.5f))
      drawRect(Palette.Gold.copy(alpha = 0.35f * fade), Offset(c.x - u * 0.5f, c.y - u * 4f * p - u), Size(u, u * 4f * p + u))
    }
    FxKind.HEAL -> {
      for (i in 0 until 5) {
        val a = i / 5f * 2f * PI.toFloat()
        val pt = c + Offset(cos(a) * r * 0.6f, -u * 1.5f * p - u * 0.3f)
        drawLine(Color(0xFF6BFF7A).copy(alpha = fade), pt - Offset(u * 0.1f, 0f), pt + Offset(u * 0.1f, 0f), u * 0.05f)
        drawLine(Color(0xFF6BFF7A).copy(alpha = fade), pt - Offset(0f, u * 0.1f), pt + Offset(0f, u * 0.1f), u * 0.05f)
      }
    }
    FxKind.BOSS_SLAM -> {
      drawCircle(Color(0xFF9BD14A).copy(alpha = 0.45f * fade), r * (0.6f + 0.4f * p), c)
      drawCircle(Color(0xFF4A2A4A).copy(alpha = fade), r * (0.6f + 0.4f * p), c, style = Stroke(u * 0.15f))
    }
    FxKind.BASH -> {
      val start = degrees(angle.toDouble()).toFloat() - 56f
      drawArc(Color(0xFFFFB05A).copy(alpha = 0.22f * fade), start, 112f, true, Offset(c.x - r, c.y - r), Size(r * 2, r * 2))
      drawCrescent(c, r, angle, 112f * (0.5f + 0.5f * p), 0.36f, Color(0xFFFFB05A), 0.7f * fade)
      drawCrescent(c, r, angle, 100f * (0.5f + 0.5f * p), 0.16f, Color(0xFFFFF1D8), fade)
      val tip = c + Offset(cos(angle), sin(angle)) * (r * (0.5f + 0.4f * p))
      drawButton(tip, u * 0.32f * (1f + 0.3f * p), Color(0xFFD9534F).copy(alpha = fade))
    }
    FxKind.CYCLONE -> {
      for (i in 0 until 4) {
        val a = angle + i * PI.toFloat() / 2f
        drawArc(
          Color.White.copy(alpha = 0.5f * fade), degrees(a.toDouble()).toFloat(), 70f, false,
          Offset(c.x - r, c.y - r * 0.7f), Size(r * 2, r * 1.4f), style = Stroke(u * 0.1f, cap = StrokeCap.Round),
        )
      }
      for (i in 0 until 6) {
        val a = angle * 1.3f + i
        drawCircle(Color(0xFFF3E3BC).copy(alpha = fade), u * 0.07f, c + Offset(cos(a) * r * 0.9f, sin(a) * r * 0.6f - u * 0.4f))
      }
    }
    FxKind.STITCH -> {
      drawCircle(Color(0xFF9FD8FF).copy(alpha = 0.35f * fade), r * (0.6f + 0.5f * p), c + Offset(0f, -u * 0.5f))
      for (i in 0 until 8) {
        val a = i / 8f * 2f * PI.toFloat() + p * 2f
        val q = c + Offset(cos(a) * r * 0.8f, sin(a) * r * 0.5f - u * 0.5f)
        drawLine(Color.White.copy(alpha = fade), q - Offset(u * 0.08f, u * 0.08f), q + Offset(u * 0.08f, u * 0.08f), u * 0.04f)
        drawLine(Color.White.copy(alpha = fade), q - Offset(u * 0.08f, -u * 0.08f), q + Offset(u * 0.08f, -u * 0.08f), u * 0.04f)
      }
    }
    FxKind.BELLY_FLOP -> {
      drawCircle(Color(0xFFC9A27A).copy(alpha = 0.4f * fade), r * (0.4f + 0.6f * p), c)
      drawCircle(Color.White.copy(alpha = fade), r * (0.4f + 0.6f * p), c, style = Stroke(u * 0.12f * fade + 1f))
      for (i in 0 until 10) {
        val a = i / 10f * 2f * PI.toFloat()
        drawCircle(Color(0xFFF3E3BC).copy(alpha = fade), u * 0.09f, c + Offset(cos(a) * r * p, sin(a) * r * p * 0.6f - u * 0.6f * sin(p * PI.toFloat())))
      }
    }
    FxKind.BONE_NOVA -> {
      drawCircle(Color(0xFF9B5ACF).copy(alpha = 0.4f * fade), r * (0.5f + 0.5f * p), c)
      drawCircle(Color(0xFFEDE6D2).copy(alpha = fade), r * (0.5f + 0.5f * p), c, style = Stroke(u * 0.14f))
    }
    FxKind.SHADOW_SLAM -> {
      drawCircle(Color(0xFF1A0A2A).copy(alpha = 0.6f * fade), r * (0.7f + 0.3f * p), c)
      for (i in 0 until 7) {
        val a = i / 7f * 2f * PI.toFloat()
        drawLine(Color(0xFF9B5ACF).copy(alpha = fade), c, c + Offset(cos(a), sin(a)) * (r * (0.4f + 0.7f * p)), u * 0.08f)
      }
    }
    FxKind.STEAM -> {
      for (i in 0 until 10) {
        val a = i / 10f * 2f * PI.toFloat() + p
        drawCircle(Color(0xFFE8E8E8).copy(alpha = 0.55f * fade), u * (0.3f + 0.4f * p), c + Offset(cos(a), sin(a) * 0.6f) * (r * p))
      }
      drawCircle(Color(0xFFFFB03A).copy(alpha = 0.3f * fade), r * p, c)
    }
    FxKind.JUDGEMENT -> {
      drawCircle(Palette.Gold.copy(alpha = 0.35f * fade), r * (0.4f + 0.6f * p), c)
      drawCircle(Color.White.copy(alpha = fade), r * (0.4f + 0.6f * p), c, style = Stroke(u * 0.12f * fade + 1f))
      drawRect(Color(0xFFFFF3C0).copy(alpha = 0.6f * fade), Offset(c.x - u * 0.3f, c.y - u * 6f), Size(u * 0.6f, u * 6f))
    }
    FxKind.SHRINE -> {
      drawCircle(Color.White.copy(alpha = 0.4f * fade), r * p, c)
      drawCircle(Palette.Gold.copy(alpha = fade), r * p, c, style = Stroke(u * 0.1f))
      drawRect(Color(0xFFFFF3C0).copy(alpha = 0.4f * fade), Offset(c.x - u * 0.4f, c.y - u * 4f * p), Size(u * 0.8f, u * 4f * p))
    }
    FxKind.SMASH -> {
      for (i in 0 until 7) {
        val a = i / 7f * 2f * PI.toFloat()
        val q = c + Offset(cos(a), sin(a) * 0.7f) * (r * (0.3f + p)) + Offset(0f, -u * 0.4f * (1f - (2f * p - 1f) * (2f * p - 1f)))
        drawRect(Color(0xFF9A6A38).copy(alpha = fade), q, Size(u * 0.14f, u * 0.08f))
      }
    }
    FxKind.TIDE -> drawTidalLash(c, angle, r, u, p, fade)
    FxKind.LANCE -> {
      // r is the beam's length on screen: a white-hot core in a golden sheath, thinning as it fades.
      val dir = Offset(cos(angle), sin(angle))
      val from = c + Offset(0f, -u * 0.45f) + dir * (u * 0.4f)
      val to = c + Offset(0f, -u * 0.45f) + dir * r
      drawLine(Palette.Gold.copy(alpha = 0.45f * fade), from, to, u * (0.9f * fade + 0.2f), StrokeCap.Round)
      drawLine(Color(0xFFFFF3C0).copy(alpha = fade), from, to, u * (0.35f * fade + 0.08f), StrokeCap.Round)
      drawCircle(Color.White.copy(alpha = fade), u * 0.35f * (1f + p), to)
    }
    FxKind.WARD_PULSE -> {
      drawCircle(Palette.Gold.copy(alpha = 0.5f * fade), r * (0.3f + 0.7f * p), c, style = Stroke(u * 0.1f * fade + 1f))
    }
    FxKind.ROAR -> {
      for (k in 0 until 3) {
        val q = ((p + k * 0.22f) % 1f)
        drawCircle(Color(0xFFE8752A).copy(alpha = 0.7f * (1f - q) * fade), r * (1f - q * 0.8f), c + Offset(0f, -u * 0.4f), style = Stroke(u * 0.12f))
      }
      drawCircle(Color(0xFF9FD8FF).copy(alpha = 0.3f * fade), u * 1.1f, c + Offset(0f, -u * 0.5f))
    }
    FxKind.DEATH_PUFF -> {
      for (i in 0 until 6) {
        val a = i / 6f * 2f * PI.toFloat()
        drawCircle(Color(0xFFCCCCCC).copy(alpha = fade * 0.8f), u * 0.2f * (1f + p), c + Offset(cos(a), sin(a)) * (r * p))
      }
    }
  }
}

// =====================================================================================
// Light
// =====================================================================================

internal fun DrawScope.drawFlame(base: Offset, h: Float, time: Float) {
  val flick = sin(time * 13f) * h * 0.08f
  val outer = Path().apply {
    moveTo(base.x - h * 0.32f, base.y); quadraticTo(base.x - h * 0.3f, base.y - h * 0.6f, base.x + flick, base.y - h)
    quadraticTo(base.x + h * 0.3f, base.y - h * 0.6f, base.x + h * 0.32f, base.y); close()
  }
  drawPath(outer, Color(0xFFF0582A))
  val inner = Path().apply {
    moveTo(base.x - h * 0.15f, base.y); quadraticTo(base.x - h * 0.13f, base.y - h * 0.35f, base.x - flick, base.y - h * 0.6f)
    quadraticTo(base.x + h * 0.13f, base.y - h * 0.35f, base.x + h * 0.15f, base.y); close()
  }
  drawPath(inner, Color(0xFFFFD34A))
}

// =====================================================================================
// Sunken Abbey Crypts
// =====================================================================================

private val Flag1 = Color(0xFF5C5762)
private val Flag2 = Color(0xFF65606B)
private val Mortar = Color(0xFF3E3A44)
private val WallFace = Color(0xFF4C4553)
private val WallFaceDark = Color(0xFF3A3440)
private val Rock = Color(0xFF17141B)

/** One crypt tile: flagstone floor, a brick wall face (rock with floor below it), or bare dark rock. */
/** Floor / wall colours for each underground area: the crypt's grey flags, the Den's earth, the Sanctum's bone. */
private class DungeonPalette(val flag1: Color, val flag2: Color, val mortar: Color, val face: Color, val faceDark: Color, val cap: Color)

private val CryptPalette = DungeonPalette(Flag1, Flag2, Mortar, WallFace, WallFaceDark, Color(0xFF6A6272))
private val DenPalette = DungeonPalette(
  Color(0xFF5A4232), Color(0xFF634A38), Color(0xFF3E2C20), Color(0xFF4A3424), Color(0xFF34241A), Color(0xFF5E7A3A),
)
private val FoundryPalette = DungeonPalette(
  Color(0xFF5E4A40), Color(0xFF66524A), Color(0xFF3A2C26), Color(0xFF6A3A2A), Color(0xFF4A2418), Color(0xFFC9963A),
)
// Session 45: the Glow-Root caverns: dark slate, teal-moss capstones; the Crystal Galleries' caps glint violet.
private val CavePalette = DungeonPalette(
  Color(0xFF77684F), Color(0xFF655843), Color(0xFF403627), Color(0xFF5C4E3C), Color(0xFF342B21), Color(0xFF63713F),
)
private val AqueductPalette = DungeonPalette(
  Color(0xFF6C6B54), Color(0xFF5B5B48), Color(0xFF38392B), Color(0xFF504E3C), Color(0xFF2C2B21), Color(0xFF5E7144),
)
// Session 52: the Root-Vaults: stone the colour of old bark and resin.
private val VaultPalette = DungeonPalette(
  Color(0xFF7A6750), Color(0xFF685642), Color(0xFF3E3022), Color(0xFF66503A), Color(0xFF382A1E), Color(0xFF8A6A38),
)
private val GalleryPalette = DungeonPalette(
  Color(0xFF6E6070), Color(0xFF5D5160), Color(0xFF3A313C), Color(0xFF544757), Color(0xFF2F2733), Color(0xFF7A6A92),
)
private val HighroadPalette = DungeonPalette(
  Color(0xFF8E8A7E), Color(0xFF969284), Color(0xFF5E5A50), Color(0xFF2E4A26), Color(0xFF1E3318), Color(0xFF4A6A3A),
)
// Session 13: the Shattered Crown Rift biomes (a violet-capped, shard-cracked twin of each region's stone).
private val RiftThornPalette = DungeonPalette(
  Color(0xFF4A3E34), Color(0xFF52463A), Color(0xFF2E2620), Color(0xFF3A2A40), Color(0xFF24182A), Color(0xFF9B5ACF),
)
private val RiftBonePalette = DungeonPalette(
  Color(0xFF5A5468), Color(0xFF625C70), Color(0xFF3A3448), Color(0xFF3E3050), Color(0xFF281E36), Color(0xFFC7B8E8),
)
private val RiftCogPalette = DungeonPalette(
  Color(0xFF574448), Color(0xFF5F4C50), Color(0xFF34262A), Color(0xFF5A2E40), Color(0xFF3A1A2A), Color(0xFFE0A04A),
)
private val RiftBlightPalette = DungeonPalette(
  Color(0xFF6A6474), Color(0xFF726C7C), Color(0xFF44404E), Color(0xFF2E2A44), Color(0xFF1C1A2E), Color(0xFFB45CFF),
)
private val RiftVoidPalette = DungeonPalette(
  Color(0xFF221A2E), Color(0xFF261E32), Color(0xFF16101E), Color(0xFF1A1224), Color(0xFF100A18), Color(0xFF3A2A4A),
)

/**
 * Session 13: the Abbey Causeway: mossy pilgrim flagstones over a dark fen. Every tile off the causeway is
 * murky water with reeds and lily pads (not brick), so the bridges read as bridges.
 */
private fun DrawScope.drawCausewayTile(world: World, ix: Int, iy: Int, h: Int, tl: Offset, sz: Size, u: Float) {
  if (world.isCryptFloor(ix, iy)) {
    drawRect(if ((ix + iy) % 2 == 0) Color(0xFF8A8670) else Color(0xFF928D76), tl, sz)
    drawRect(Color(0xFF5E5A48), tl, Size(u, u), style = Stroke(u * 0.04f))
    if ((h ushr 4) % 5 == 0) drawCircle(Color(0xFF5E7A3A), u * 0.16f, tl + Offset(u * 0.3f, u * 0.7f)) // moss
    if ((h ushr 7) % 9 == 0) drawLine(Color(0xFF4A6A2A), tl + Offset(u * 0.6f, u * 0.9f), tl + Offset(u * 0.7f, u * 0.4f), u * 0.05f) // weed
    // A drowned edge where the stone meets the water.
    if (world.isSolidTile(ix, iy + 1)) drawRect(Color(0x66203020), Offset(tl.x, tl.y + u * 0.8f), Size(u + 1f, u * 0.2f))
    if (world.isSolidTile(ix, iy - 1)) drawRect(Color(0x55000000), tl, Size(u + 1f, u * 0.2f))
    return
  }
  drawRect(if ((h ushr 2) % 3 == 0) Color(0xFF233A30) else Color(0xFF1E342A), tl, sz)
  if ((h ushr 5) % 7 == 0) drawOval(Color(0xFF3E6A34), tl + Offset(u * 0.2f, u * 0.4f), Size(u * 0.4f, u * 0.25f)) // lily pad
  if ((h ushr 8) % 6 == 0) {
    for (k in 0 until 3) drawLine(Color(0xFF5A7A3A), tl + Offset(u * (0.5f + k * 0.12f), u * 0.95f), tl + Offset(u * (0.45f + k * 0.15f), u * 0.35f), u * 0.04f) // reeds
  }
  if ((h ushr 11) % 13 == 0) drawLine(Color(0x334A8A7A), tl + Offset(u * 0.1f, u * 0.5f), tl + Offset(u * 0.6f, u * 0.5f), u * 0.04f) // ripple
}

/** Session 13: a Rift's way out: a violet swirl ringed with shard-gold. */
private fun DrawScope.drawRiftPortal(c: Offset, u: Float, ink: Stroke, time: Float) {
  val center = c + Offset(0f, -u * 0.9f)
  drawGlow(center, u * 1.5f, Color(0xFFB45CFF), 0.5f)
  drawOval(Color(0xFF2A1040), Offset(center.x - u * 0.6f, center.y - u * 0.9f), Size(u * 1.2f, u * 1.8f))
  for (k in 0 until 3) {
    val start = time * 160f + k * 120f
    drawArc(Color(0xFFC77DFF), start, 80f, false, Offset(center.x - u * (0.5f - k * 0.12f), center.y - u * (0.75f - k * 0.18f)),
      Size(u * (1.0f - k * 0.24f), u * (1.5f - k * 0.36f)), style = Stroke(u * 0.07f, cap = StrokeCap.Round))
  }
  drawOval(Palette.Gold, Offset(center.x - u * 0.6f, center.y - u * 0.9f), Size(u * 1.2f, u * 1.8f), style = Stroke(u * 0.08f))
}

private val SanctumPalette = DungeonPalette(
  Color(0xFF6E6658), Color(0xFF776F60), Color(0xFF4A4438), Color(0xFF574E5E), Color(0xFF433A4A), Color(0xFFD8D0BC),
)

private fun DrawScope.drawCryptTile(world: World, ix: Int, iy: Int, h: Int, cam: Camera) {
  val u = cam.unit
  val tl = Offset(cam.sx(ix.toFloat()), cam.sy(iy.toFloat()))
  val sz = Size(u + 1f, u + 1f)
  val zone = world.zoneAt(Vec2(ix + 0.5f, iy + 0.5f))
  val gate = world.gateAt(ix, iy)
  // Session 43: the Trap Proving Ground is stone causeways over the same fen water.
  if (zone == Zone.ABBEY_CAUSEWAY || zone == Zone.PROVING_GROUND) {
    drawCausewayTile(world, ix, iy, h, tl, sz, u)
    return
  }
  if (zone.isSpire || zone.isAstral) {
    drawSpireTile(ix, iy, h, tl, u)
    return
  }
  val pal = when (zone) {
    Zone.SHATTERED_RIFT -> when (world.riftBiome) {
      com.example.froddom.domain.RiftBiome.THORNWILD -> RiftThornPalette
      com.example.froddom.domain.RiftBiome.BONECRYPT -> RiftBonePalette
      com.example.froddom.domain.RiftBiome.COGFORGE -> RiftCogPalette
      com.example.froddom.domain.RiftBiome.BLIGHTROAD -> RiftBlightPalette
      null -> RiftVoidPalette
    }
    Zone.ROOT_DEN -> DenPalette
    Zone.OSSUARY_SANCTUM -> SanctumPalette
    Zone.COPPERMILL_FOUNDRY, Zone.FOREMANS_WORKS -> FoundryPalette
    Zone.KINGS_HIGHROAD, Zone.INQUISITORS_COURT -> HighroadPalette
    // Session 45: Act II's caverns (Session 49: warm earth and stone; the crystal halls lean to mauve).
    Zone.DEEPDELVE_HOLD, Zone.FUNGAL_WILDS -> CavePalette
    Zone.CRYSTAL_GALLERIES, Zone.HOLLOW_THRONE -> GalleryPalette
    Zone.SUNKEN_MYCELIUM -> AqueductPalette
    Zone.PETRIFIED_VAULTS, Zone.RUNESAW_HALLS -> VaultPalette
    else -> CryptPalette
  }
  if (zone.isDeep) {
    if (world.isCryptFloor(ix, iy) && !world.isSolidTile(ix, iy)) drawCaveFloor(world, zone, ix, iy, h, tl, sz, u, pal)
    else if (zone == Zone.SUNKEN_MYCELIUM && world.cavernRockRow(ix, iy) == 0) drawCanal(world, ix, iy, h, tl, sz, u)
    else drawCaveWall(world, zone, ix, iy, h, tl, sz, u, pal)
    return
  }
  if (pal === HighroadPalette && !(gate != null && world.isSealed(gate))) {
    drawHighroadTile(world, ix, iy, h, tl, sz, u)
    return
  }
  if (gate != null && world.isSealed(gate)) {
    drawRect(pal.flag1, tl, sz)
    // Session 49: the chained portcullis itself stands here as a body (see [drawWorld]); under it, the threshold in its shade.
    drawRect(Color(0x55000000), tl, sz)
    val glow = when (gate) {
      Lair.ROOT_DEN -> Color(0xFF9BD14A)
      Lair.OSSUARY_SANCTUM -> Color(0xFF9B5ACF)
      Lair.FOREMANS_WORKS -> Color(0xFFFF8A2A)
      Lair.INQUISITORS_COURT -> Color(0xFFFFE08A)
    }
    drawGlow(tl + Offset(u * 0.5f, u * 0.5f), u * 0.9f, glow, 0.25f)
    return
  }
  if (world.isCryptFloor(ix, iy)) {
    drawRect(if ((ix + iy) % 2 == 0) pal.flag1 else pal.flag2, tl, sz)
    // Two flagstones per tile, offset every other row, with mortar seams.
    drawRect(pal.mortar, tl, Size(u, u), style = Stroke(u * 0.04f))
    if (world.roadAt(ix, iy) == 2) drawRect(WornFlags, tl, sz)
    val mid = if (iy % 2 == 0) 0.5f else 0.25f
    drawLine(pal.mortar, Offset(tl.x + u * mid, tl.y), Offset(tl.x + u * mid, tl.y + u), u * 0.035f)
    if (zone == Zone.OSSUARY_SANCTUM && (h ushr 4) % 9 == 0) {
      drawCircle(Color(0xFFDCD4C0), u * 0.12f, tl + Offset(u * 0.35f, u * 0.6f)) // scattered skull
      drawCircle(Color(0xFF3A3430), u * 0.03f, tl + Offset(u * 0.31f, u * 0.59f))
      drawCircle(Color(0xFF3A3430), u * 0.03f, tl + Offset(u * 0.39f, u * 0.59f))
    }
    if ((zone == Zone.COPPERMILL_FOUNDRY || zone == Zone.FOREMANS_WORKS) && (h ushr 4) % 8 == 0) {
      drawCircle(Color(0xFFB0703A), u * 0.1f, tl + Offset(u * 0.6f, u * 0.4f)) // stray rivet / copper slag bead
      drawLine(Color(0xFF8A6224), tl + Offset(u * 0.1f, u * 0.8f), tl + Offset(u * 0.5f, u * 0.75f), u * 0.05f)
    }
    if (zone == Zone.ROOT_DEN && (h ushr 4) % 7 == 0) {
      drawLine(Color(0xFF3A2416), tl + Offset(u * 0.1f, u * 0.7f), tl + Offset(u * 0.8f, u * 0.5f), u * 0.07f, StrokeCap.Round) // root
    }
    if ((h ushr 5) % 7 == 0) {
      drawLine(Color(0xFF34303A), tl + Offset(u * 0.2f, u * 0.3f), tl + Offset(u * 0.45f, u * 0.55f), u * 0.025f)
      drawLine(Color(0xFF34303A), tl + Offset(u * 0.45f, u * 0.55f), tl + Offset(u * 0.4f, u * 0.8f), u * 0.025f)
    }
    if ((h ushr 9) % 11 == 0) drawCircle(Color(0xFF4F6A3E), u * 0.1f, tl + Offset(u * 0.7f, u * 0.25f)) // moss
    if (zone == Zone.SHATTERED_RIFT && (h ushr 3) % 6 == 0) {
      // Session 13: shard-light leaking through the Rift's cracked floor.
      drawLine(Color(0xAAC77DFF), tl + Offset(u * 0.15f, u * 0.2f), tl + Offset(u * 0.55f, u * 0.5f), u * 0.05f)
      drawLine(Color(0xAAFFE6A0), tl + Offset(u * 0.55f, u * 0.5f), tl + Offset(u * 0.8f, u * 0.85f), u * 0.04f)
    }
    // Shade the floor just under a wall.
    if (world.isSolidTile(ix, iy - 1)) drawRect(Color(0x55000000), tl, Size(u + 1f, u * 0.3f))
    return
  }
  // Session 79: hand-inked brick, two tiles tall, wherever the rock behind leaves it room.
  val tint = brickTint(zone)
  val face = if (tint == null) 0 else faceRow(world, ix, iy)
  if (tint != null && face > 0 && drawBrickFace(ix, iy, face, face == FACE_ROWS || faceRow(world, ix, iy - 1) != face + 1, tl, u, tint, pal.cap)) return
  if (!world.isSolidTile(ix, iy + 1)) {
    // Wall face looking south onto the floor: courses of bricks with a lit capstone.
    drawRect(pal.face, tl, sz)
    for (row in 0 until 3) {
      val y = tl.y + u * (0.18f + row * 0.28f)
      drawLine(pal.faceDark, Offset(tl.x, y), Offset(tl.x + u, y), u * 0.04f)
      val off = if ((row + ix) % 2 == 0) 0.25f else 0.75f
      drawLine(pal.faceDark, Offset(tl.x + u * off, y), Offset(tl.x + u * off, y + u * 0.28f), u * 0.035f)
    }
    drawRect(pal.cap, tl, Size(u + 1f, u * 0.16f))
    drawLine(Palette.Ink, Offset(tl.x, tl.y + u), Offset(tl.x + u, tl.y + u), u * 0.05f)
  } else {
    drawRect(Rock, tl, sz)
    if ((h ushr 7) % 6 == 0) drawCircle(Color(0xFF221E27), u * 0.18f, tl + Offset(u * 0.5f, u * 0.5f))
  }
}

/**
 * King's Highroad tiles (outdoor): a cobbled causeway band through blighted grass, and the dark ground
 * the hedgerows grow from.
 */
private fun DrawScope.drawHighroadTile(world: World, ix: Int, iy: Int, h: Int, tl: Offset, sz: Size, u: Float) {
  if (world.isCryptFloor(ix, iy)) {
    // Session 29: the King's road is cobbled wherever it winds; a side trail only keeps the odd stone.
    val road = if (world.zoneAt(Vec2(ix + 0.5f, iy + 0.5f)) == Zone.KINGS_HIGHROAD) world.roadAt(ix, iy) else if (iy in 17..22) 2 else 0
    if (road == 2 || road == 1 && (h ushr 7) % 5 < 2) {
      drawRect(if ((ix + iy) % 2 == 0) Color(0xFF8E8A7E) else Color(0xFF969284), tl, sz)
      drawRect(Color(0xFF5E5A50), tl, Size(u, u), style = Stroke(u * 0.04f))
      if ((h ushr 5) % 6 == 0) drawCircle(Color(0xFF4A6A3A), u * 0.12f, tl + Offset(u * 0.3f, u * 0.7f)) // weeds between stones
    } else {
      drawRect(when ((h ushr 3) % 3) { 0 -> Color(0xFF55603E); 1 -> Color(0xFF5C6644); else -> Color(0xFF4E5838) }, tl, sz)
      if ((h ushr 6) % 6 == 0) {
        val fx = tl.x + ((h ushr 9) % 70) / 100f * u + u * 0.15f
        val fy = tl.y + ((h ushr 14) % 70) / 100f * u + u * 0.15f
        if ((h ushr 20) % 3 == 0) drawCircle(Color(0xFFB07CFF), u * 0.06f, Offset(fx, fy))
        else drawLine(Color(0xFF3A4428), Offset(fx, fy), Offset(fx + u * 0.05f, fy - u * 0.16f), u * 0.035f)
      }
    }
    return
  }
  // Session 33: the hedgerows themselves are sprites (Hedgerows), and drawGround lays the dark litter beneath them. A tile corner
  // that peeps out past the straightened hedge is plain grass.
  drawRect(Color(0xFF4E5838), tl, sz)
}

private val HedgeFloor = Color(0xFF1C2B17)
private val HedgeSprig = Color(0xFF2C4122)

/** Session 29: the main road through a dungeon region, its flagstones worn pale by all those feet. */
private val WornFlags = Color(0x1CFFE9C4)

// =====================================================================================
// Oakhaven Watch
// =====================================================================================

/** The iron-banded Shared Stash Chest, lid ajar with a gleam of gold. */
private fun DrawScope.drawStashChest(c: Offset, u: Float, ink: Stroke, time: Float) {
  shadow(c, u * 0.6f)
  val w = u * 1.1f
  val h = u * 0.6f
  val tl = Offset(c.x - w / 2f, c.y - h)
  drawGlow(c + Offset(0f, -h * 1.2f), u * 0.8f, Palette.Gold, 0.3f + 0.1f * sin(time * 3f))
  drawRect(Color(0xFF8A5A2E), tl, Size(w, h))
  drawRect(Color(0xFF5A5A62), Offset(tl.x + w * 0.15f, tl.y), Size(w * 0.1f, h))
  drawRect(Color(0xFF5A5A62), Offset(tl.x + w * 0.75f, tl.y), Size(w * 0.1f, h))
  drawRect(Palette.Ink, tl, Size(w, h), style = ink)
  val lid = Path().apply {
    moveTo(tl.x, tl.y); lineTo(tl.x + u * 0.05f, tl.y - h * 0.75f)
    quadraticTo(c.x, tl.y - h * 1.25f, tl.x + w - u * 0.05f, tl.y - h * 0.75f); lineTo(tl.x + w, tl.y); close()
  }
  drawPath(lid, Color(0xFF9A6A38))
  drawPath(lid, Palette.Ink, style = ink)
  drawLine(Palette.Gold, Offset(tl.x + u * 0.1f, tl.y - u * 0.03f), Offset(tl.x + w - u * 0.1f, tl.y - u * 0.03f), u * 0.05f)
  drawRect(Palette.Gold, Offset(c.x - u * 0.09f, tl.y + h * 0.15f), Size(u * 0.18f, u * 0.2f))
  drawRect(Palette.Ink, Offset(c.x - u * 0.09f, tl.y + h * 0.15f), Size(u * 0.18f, u * 0.2f), style = Stroke(u * 0.03f))
  val tw = (sin(time * 4f) + 1f) / 2f
  drawCircle(Color.White.copy(alpha = tw), u * 0.05f, Offset(c.x + u * 0.25f, tl.y - h * 0.9f))
}

/** Master Forge-Badger Garrick: a burly badger in a leather apron, hammering at his anvil ([drawAnvil], on his right) every [STRIKE_SECONDS]. */
private fun DrawScope.drawGarrick(c: Offset, u: Float, ink: Stroke, time: Float, greet: Float = 99f) {
  // Strike: hammer swings down every 1.2 s, with sparks on impact.
  val cycle = strikeCycle(time)
  val swing = if (cycle < 0.75f) -70f * (cycle / 0.75f) else -70f + 70f * ((cycle - 0.75f) / 0.25f)
  if (SpriteBank.has(SpriteId.GARRICK)) {
    // Session 7 sprite: the hammer comes down on the anvil once per 1.2 s cycle (action frame through the strike).
    shadow(c, u * 0.5f)
    val striking = cycle > 0.82f || cycle < 0.08f
    val f = SpriteAnimation.frame(SpriteMotion(time, moving = false, facingRight = true, sinceAction = if (striking) 0.08f else greet))
    drawSprite(SpriteId.GARRICK, if (striking) f.copy(pose = SpritePose.ACTION) else f, c, u)
    return
  }
  shadow(c, u * 0.5f)
  val body = c + Offset(0f, -u * 0.5f)
  // Body + leather apron
  drawOval(Color(0xFF6E6E74), Offset(body.x - u * 0.48f, body.y - u * 0.42f), Size(u * 0.96f, u * 0.9f))
  drawRoundRect(Color(0xFF7A4A28), Offset(body.x - u * 0.3f, body.y - u * 0.2f), Size(u * 0.6f, u * 0.62f), androidx.compose.ui.geometry.CornerRadius(u * 0.1f))
  drawLine(Color(0xFFC9A27A), Offset(body.x - u * 0.3f, body.y - u * 0.05f), Offset(body.x + u * 0.3f, body.y - u * 0.05f), u * 0.03f)
  drawOval(Palette.Ink, Offset(body.x - u * 0.48f, body.y - u * 0.42f), Size(u * 0.96f, u * 0.9f), style = ink)
  // Head: badger stripes
  val head = body + Offset(-u * 0.05f, -u * 0.55f)
  drawCircle(Color(0xFF2A2A2E), u * 0.34f, head)
  drawOval(Color.White, Offset(head.x - u * 0.09f, head.y - u * 0.34f), Size(u * 0.18f, u * 0.56f))
  drawOval(Color(0xFFE8E8EA), Offset(head.x - u * 0.33f, head.y - u * 0.05f), Size(u * 0.18f, u * 0.2f))
  drawOval(Color(0xFFE8E8EA), Offset(head.x + u * 0.15f, head.y - u * 0.05f), Size(u * 0.18f, u * 0.2f))
  drawCircle(Palette.Ink, u * 0.34f, head, style = ink)
  drawCircle(Color.Black, u * 0.05f, head + Offset(0f, u * 0.22f))
  drawCircle(Color(0xFFFFD34A), u * 0.035f, head + Offset(-u * 0.16f, -u * 0.02f))
  drawCircle(Color(0xFFFFD34A), u * 0.035f, head + Offset(u * 0.16f, -u * 0.02f))
  // Hammer arm
  val shoulder = body + Offset(-u * 0.35f, -u * 0.15f)
  rotate(swing, pivot = shoulder) {
    drawLine(Color(0xFF6E6E74), shoulder, shoulder + Offset(-u * 0.45f, -u * 0.2f), u * 0.16f, StrokeCap.Round)
    drawLine(Color(0xFF6B4423), shoulder + Offset(-u * 0.45f, -u * 0.2f), shoulder + Offset(-u * 0.45f, -u * 0.75f), u * 0.07f)
    drawRect(Color(0xFF8A8E96), shoulder + Offset(-u * 0.62f, -u * 0.95f), Size(u * 0.34f, u * 0.22f))
    drawRect(Palette.Ink, shoulder + Offset(-u * 0.62f, -u * 0.95f), Size(u * 0.34f, u * 0.22f), style = Stroke(u * 0.03f))
  }
}

// =====================================================================================
// Crypt creatures
// =====================================================================================

// =====================================================================================
// Hero #3 and pickups
// =====================================================================================

/** A row of little cross-stitches along a seam from [a] to [b]. */
private fun DrawScope.stitches(a: Offset, b: Offset, count: Int, size: Float, color: Color = Color(0xFF3A2418)) {
  val d = b - a
  val len = d.getDistance().coerceAtLeast(0.001f)
  val n = Offset(-d.y / len, d.x / len) * size
  for (i in 0..count) {
    val p = a + d * (i.toFloat() / count)
    drawLine(color, p - n, p + n, size * 0.45f)
  }
  drawLine(color.copy(alpha = 0.6f), a, b, size * 0.25f)
}

/** A sewing button with four holes. */
private fun DrawScope.drawButton(c: Offset, radius: Float, color: Color) {
  drawCircle(color, radius, c)
  drawCircle(Palette.Ink.copy(alpha = color.alpha), radius, c, style = Stroke(radius * 0.14f))
  drawCircle(Color.Black.copy(alpha = 0.25f * color.alpha), radius * 0.72f, c, style = Stroke(radius * 0.08f))
  for ((dx, dy) in listOf(-1 to -1, 1 to -1, -1 to 1, 1 to 1)) {
    drawCircle(Palette.Ink.copy(alpha = color.alpha), radius * 0.12f, c + Offset(dx * radius * 0.25f, dy * radius * 0.25f))
  }
}

/**
 * Portrait/body of the Teddy Bear Guardian, centred on the feet at (0,0), facing right: a
 * stitched-together patchwork bear with button eyes and a giant button for a shield.
 */
fun DrawScope.drawTeddyGuardian(r: Float, ink: Stroke, time: Float) {
  val fur = Color(0xFFB07A44)
  val furDark = Color(0xFF8A5A30)
  val belly = Color(0xFFEACB98)
  // Feet
  drawOval(furDark, Offset(-r * 0.7f, -r * 0.3f), Size(r * 0.6f, r * 0.35f))
  drawOval(furDark, Offset(r * 0.1f, -r * 0.3f), Size(r * 0.6f, r * 0.35f))
  // Round body
  drawOval(fur, Offset(-r * 0.85f, -r * 1.85f), Size(r * 1.7f, r * 1.75f))
  drawOval(belly, Offset(-r * 0.5f, -r * 1.45f), Size(r * 1.0f, r * 1.1f))
  stitches(Offset(-r * 0.35f, -r * 1.35f), Offset(-r * 0.35f, -r * 0.5f), 4, r * 0.06f)
  // Patchwork: a blue square patch and a red heart, both stitched on.
  rotate(-12f, pivot = Offset(-r * 0.55f, -r * 1.25f)) {
    drawRect(Color(0xFF4A7AB0), Offset(-r * 0.8f, -r * 1.5f), Size(r * 0.45f, r * 0.45f))
    drawRect(Palette.Ink, Offset(-r * 0.8f, -r * 1.5f), Size(r * 0.45f, r * 0.45f), style = Stroke(r * 0.04f))
    stitches(Offset(-r * 0.78f, -r * 1.06f), Offset(-r * 0.37f, -r * 1.06f), 3, r * 0.045f, Color(0xFFF3E3BC))
  }
  val heart = Path().apply {
    val hc = Offset(r * 0.12f, -r * 1.05f)
    moveTo(hc.x, hc.y + r * 0.16f)
    cubicTo(hc.x - r * 0.32f, hc.y - r * 0.05f, hc.x - r * 0.14f, hc.y - r * 0.3f, hc.x, hc.y - r * 0.12f)
    cubicTo(hc.x + r * 0.14f, hc.y - r * 0.3f, hc.x + r * 0.32f, hc.y - r * 0.05f, hc.x, hc.y + r * 0.16f)
    close()
  }
  drawPath(heart, Color(0xFFD9534F))
  drawPath(heart, Palette.Ink, style = Stroke(r * 0.04f))
  drawOval(Palette.Ink, Offset(-r * 0.85f, -r * 1.85f), Size(r * 1.7f, r * 1.75f), style = ink)
  // Head: ears, button eyes, stitched snout, a green forehead patch.
  val head = Offset(r * 0.15f, -r * 2.45f)
  for (dx in listOf(-r * 0.5f, r * 0.5f)) {
    drawCircle(fur, r * 0.26f, head + Offset(dx, -r * 0.5f))
    drawCircle(Color(0xFFF0B0A8), r * 0.13f, head + Offset(dx, -r * 0.5f))
    drawCircle(Palette.Ink, r * 0.26f, head + Offset(dx, -r * 0.5f), style = ink)
  }
  drawCircle(fur, r * 0.7f, head)
  drawRect(Color(0xFF6A9A4A), Offset(head.x - r * 0.42f, head.y - r * 0.62f), Size(r * 0.38f, r * 0.3f))
  stitches(Offset(head.x - r * 0.42f, head.y - r * 0.32f), Offset(head.x - r * 0.04f, head.y - r * 0.32f), 3, r * 0.04f, Color(0xFFF3E3BC))
  drawOval(belly, Offset(head.x + r * 0.05f, head.y - r * 0.02f), Size(r * 0.62f, r * 0.45f))
  drawCircle(Palette.Ink, r * 0.7f, head, style = ink)
  drawCircle(Color(0xFF2A1A10), r * 0.1f, head + Offset(r * 0.6f, r * 0.12f))
  drawLine(Palette.Ink, head + Offset(r * 0.6f, r * 0.2f), head + Offset(r * 0.5f, r * 0.33f), r * 0.04f)
  drawLine(Palette.Ink, head + Offset(r * 0.5f, r * 0.33f), head + Offset(r * 0.3f, r * 0.3f), r * 0.04f)
  drawButton(head + Offset(r * 0.32f, -r * 0.15f), r * 0.14f, Color(0xFF2A2A3A))
  drawButton(head + Offset(-r * 0.05f, -r * 0.12f), r * 0.12f, Color(0xFF7A3A2A))
  // Giant button shield, held out front.
  val shieldC = Offset(r * 0.95f, -r * 1.2f + sin(time * 2f) * r * 0.03f)
  drawButton(shieldC, r * 0.58f, Color(0xFFD9534F))
  drawCircle(Color.White.copy(alpha = 0.35f), r * 0.14f, shieldC + Offset(-r * 0.25f, -r * 0.3f))
}

/** A Forge Shard crystal lying on the ground. */
private fun DrawScope.drawShardCrystal(c: Offset, s: Float, time: Float) {
  drawGlow(c - Offset(0f, s * 0.6f), s * 2.6f, Color(0xFFC89BFF), 0.35f + 0.1f * sin(time * 4f))
  val gem = Path().apply { moveTo(c.x, c.y - s * 1.6f); lineTo(c.x + s * 0.6f, c.y - s * 0.6f); lineTo(c.x, c.y); lineTo(c.x - s * 0.6f, c.y - s * 0.6f); close() }
  drawPath(gem, Color(0xFFB07CFF))
  drawLine(Color(0xFFE6D4FF), Offset(c.x, c.y - s * 1.6f), Offset(c.x, c.y), s * 0.1f)
  drawPath(gem, Palette.Ink, style = Stroke(s * 0.15f))
}


// =====================================================================================
// Session 3: champions, hazards, orbs, waystones, chests, lair portals
// =====================================================================================

/** A champion's name plate, measured: its text and where it hangs, just above the health bar. */
private class ChampionPlate(val color: Color, val name: TextLayoutResult, val mods: TextLayoutResult?, val box: Rect)

private fun championPlate(e: Enemy, cam: Camera, tm: TextMeasurer): ChampionPlate {
  val c = cam.s(e.pos)
  val color = if (e.isWanderer) StarTeal else Color(e.rank.color)
  val nameStyle = TextStyle(color = color, fontSize = (if (e.rank == MonsterRank.RARE || e.isWanderer) 12 else 10).sp, fontWeight = FontWeight.Black, fontFamily = MedievalFont)
  val name = tm.measure(e.displayName, nameStyle, softWrap = false, maxLines = 1)
  val modsText = if (e.isWanderer) "Woodland Wanderer" else if (e.rank == MonsterRank.RARE) e.mods.joinToString(" · ") { it.displayName } else ""
  val modsLayout = if (modsText.isEmpty()) null else tm.measure(modsText, TextStyle(color = Color(0xFFE8DCC0), fontSize = 9.sp, fontWeight = FontWeight.Bold), softWrap = false, maxLines = 1)
  val barTop = healthBarY(e, cam) - 2f
  val h = name.size.height + (modsLayout?.size?.height ?: 0)
  val w = maxOf(name.size.width, modsLayout?.size?.width ?: 0)
  return ChampionPlate(color, name, modsLayout, Rect(Offset(c.x - w / 2f - 5f, barTop - h - cam.unit * 0.08f - 2f), Size(w + 10f, h + 4f)))
}

/**
 * Session 36: how far an elite's name tag and health bar move, together, to stay clear of the HUD panels. Other champions' plates are
 * skipped there, which used to leave a Wing Warden nameless (Briarmaw's is the longest name, so he lost his most often).
 */
private fun DrawScope.eliteLabelShift(e: Enemy, cam: Camera, tm: TextMeasurer, hudRects: Collection<Rect>): Offset {
  val feet = cam.s(e.pos)
  // Session 43: every champion's plate (not only an elite's) keeps its bar and status pips with it, clear of the HUD and the screen's edges.
  if (!e.showsNameTag || feet.y < 0f || feet.y - cam.unit * 4f > size.height) return Offset.Zero
  val plate = championPlate(e, cam, tm).box
  return HudClearance.shift(plate.copy(bottom = statusBottom(e, cam, cam.unit * 0.15f)), hudRects, Rect(Offset.Zero, size))
}

/** Session 43: the Proving Ground's floor signs at each course's start, and a gold ring on each goal platform. */
private fun DrawScope.drawProvingSigns(g: GameEngine, cam: Camera, tm: TextMeasurer) {
  val u = cam.unit
  val origin = Vec2(World.PROVING_X, 0f)
  // Session 45: Course 1's sign names the movement its 4-phase program is playing now (Session 48: as its last plate plays it, so the
  // sign turns back to Alternating once the Wave Train's last wall has left the track).
  val movement = g.world.traps.filter { it.program != null && it.pattern == com.example.froddom.engine.TrapPattern.SEQUENCED_TRACK && g.world.zoneAt(it.center) == Zone.PROVING_GROUND }
    .maxByOrNull { it.row }?.plateMovementAt(g.time)?.label ?: "Calm"
  for ((sign, at) in com.example.froddom.engine.ProvingGround.SIGNS) {
    val text = if (sign.startsWith("Course 1")) "$sign · $movement" else sign
    val p = origin + at
    if (!cam.visible(p, 6f)) continue
    val layout = tm.measure(text, TextStyle(color = Palette.Gold, fontSize = 11.sp, fontWeight = FontWeight.Black, fontFamily = MedievalFont), softWrap = false, maxLines = 1)
    val c = cam.s(p)
    val box = Rect(Offset(c.x - layout.size.width / 2f - 6f, c.y - layout.size.height / 2f - 3f), Size(layout.size.width + 12f, layout.size.height + 6f))
    drawRoundRect(Color(0xCC1A140C), box.topLeft, box.size, androidx.compose.ui.geometry.CornerRadius(5f, 5f))
    drawRoundRect(Palette.Gold.copy(alpha = 0.6f), box.topLeft, box.size, androidx.compose.ui.geometry.CornerRadius(5f, 5f), style = Stroke(1.5f))
    drawText(layout, topLeft = Offset(c.x - layout.size.width / 2f, c.y - layout.size.height / 2f))
  }
  for (goal in com.example.froddom.engine.ProvingGround.GOALS) {
    val p = origin + goal
    if (!cam.visible(p, 3f)) continue
    val c = cam.s(p)
    drawOval(Palette.Gold.copy(alpha = 0.5f + 0.2f * sin(g.time * 2f)), Offset(c.x - u * 1.4f, c.y - u * 0.7f), Size(u * 2.8f, u * 1.4f), style = Stroke(u * 0.08f))
  }
}

/** Session 43: the creatures whose overhead group is drawn this frame (a reused buffer). */
private val overheads = ArrayList<Enemy>()

/** Session 43: the bottom (px) of a creature's overhead group: its bar of [barHeight] and, when it has any, its row of status pips. */
private fun statusBottom(e: Enemy, cam: Camera, barHeight: Float): Float =
  healthBarY(e, cam) + barHeight + 2f + (if (e.hasStatus) StatusPips.GAP + 2f * StatusPips.radius(cam.unit) + 2f else 0f)

/**
 * Session 43: the status pips under a creature's health bar: one glowing dot per Venom stack (Poison, green), a violet one for a Hex, an
 * icy one for a Chill, centred under the bar. Pure layout, so the tests can check it.
 */
internal object StatusPips {
  /** Pixels between the bar's bottom and the pips' tops. */
  const val GAP = 3f
  fun radius(unit: Float): Float = maxOf(3.5f, unit * 0.09f)
  fun spacing(unit: Float): Float = radius(unit) * 2.6f
  /** One colour per pip, in order (Poison stacks first). */
  fun colors(e: Enemy): List<Color> = e.statusPips.flatMap { p ->
    val color = when (p.kind) {
      com.example.froddom.engine.StatusKind.POISON -> PoisonGreen
      com.example.froddom.engine.StatusKind.HEX -> HexViolet
      com.example.froddom.engine.StatusKind.CHILL -> ChillBlue
    }
    List(p.stacks.coerceIn(1, com.example.froddom.engine.StatusPip.MAX_SHOWN)) { color }
  }
}
internal val PoisonGreen = Color(0xFF9BE04A)
internal val HexViolet = Color(0xFFC77DFF)
internal val ChillBlue = Color(0xFF9FE6FF)

private fun DrawScope.drawStatusPips(e: Enemy, cam: Camera, shift: Offset, time: Float) {
  val colors = StatusPips.colors(e)
  if (colors.isEmpty()) return
  val u = cam.unit
  val r = StatusPips.radius(u)
  val step = StatusPips.spacing(u)
  val barH = u * (if (e.isChampion) 0.15f else 0.12f)
  val y = healthBarY(e, cam) + barH + 2f + StatusPips.GAP + r + shift.y
  val cx = cam.s(e.pos).x + shift.x
  colors.forEachIndexed { i, col ->
    val at = Offset(cx + (i - (colors.size - 1) / 2f) * step, y)
    val pulse = 0.75f + 0.25f * sin(time * 6f + i)
    drawGlow(at, r * 2.4f, col, 0.45f * pulse)
    drawCircle(Palette.Ink, r + 1.5f, at)
    drawCircle(col, r, at)
    drawCircle(Color.White.copy(alpha = 0.55f), r * 0.35f, at + Offset(-r * 0.3f, -r * 0.3f))
  }
}

/** Session 40: how far a creature's label and health bar move together: an elite's or a plain creature's label steps clear of the HUD. */
private fun DrawScope.labelShift(e: Enemy, cam: Camera, tm: TextMeasurer, hudRects: Collection<Rect>): Offset {
  if (!e.showsNameLabel) return eliteLabelShift(e, cam, tm, hudRects)
  val feet = cam.s(e.pos)
  // Session 43: label, bar and status pips are one group, kept clear of the HUD and inside the screen together.
  if (feet.y < 0f || feet.y - cam.unit * 4f > size.height) return Offset.Zero
  val label = creatureLabel(e, cam, tm).second
  return HudClearance.shift(label.copy(bottom = statusBottom(e, cam, cam.unit * 0.12f)), hudRects, Rect(Offset.Zero, size))
}

private val CreatureLabelStyle = TextStyle(color = Color(0xFFEDE3CC), fontSize = 9.sp, lineHeight = 10.sp, fontWeight = FontWeight.Bold, fontFamily = MedievalFont)

/** Session 40: a plain creature's compact label, measured: its name and the box it sits in, just above the health bar. */
private fun creatureLabel(e: Enemy, cam: Camera, tm: TextMeasurer): Pair<TextLayoutResult, Rect> {
  val c = cam.s(e.pos)
  val name = tm.measure(e.displayName, CreatureLabelStyle, overflow = TextOverflow.Ellipsis, softWrap = false, maxLines = 1)
  val w = name.size.width + 8f
  val h = name.size.height + 2f
  val bottom = healthBarY(e, cam) - 3f
  return name to Rect(Offset(c.x - w / 2f, bottom - h), Size(w, h))
}

/** Session 40: "Bramble Thornrat" in small parchment letters on a dark slip over a plain creature's health bar. */
private fun DrawScope.drawCreatureLabel(e: Enemy, cam: Camera, tm: TextMeasurer, hudRects: Collection<Rect>) {
  val (name, box) = creatureLabel(e, cam, tm)
  val at = box.translate(labelShift(e, cam, tm, hudRects))
  if (underHud(at.left, at.top, at.width, at.height, hudRects)) return
  drawRoundRect(Color(0xB30E0A06), at.topLeft, at.size, androidx.compose.ui.geometry.CornerRadius(4f, 4f))
  drawText(name, topLeft = Offset(at.center.x - name.size.width / 2f, at.top + 1f))
}

/** Name and modifiers floating over a champion: "Snotwhisker the Molten" / "Molten · Vampiric". */
private fun DrawScope.drawChampionPlate(e: Enemy, cam: Camera, tm: TextMeasurer, hudRects: Collection<Rect>) {
  val plate = championPlate(e, cam, tm)
  val box = plate.box.translate(eliteLabelShift(e, cam, tm, hudRects))
  if (!e.isElite && underHud(box.left, box.top, box.width, box.height, hudRects)) return
  val corner = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
  drawRoundRect(Color(0xCC120C06), box.topLeft, box.size, corner)
  drawRoundRect(plate.color.copy(alpha = 0.7f), box.topLeft, box.size, corner, style = Stroke(1.5f))
  drawText(plate.name, topLeft = Offset(box.center.x - plate.name.size.width / 2f, box.top + 2f))
  if (plate.mods != null) drawText(plate.mods, topLeft = Offset(box.center.x - plate.mods.size.width / 2f, box.top + 2f + plate.name.size.height))
}

/** Session 35: "✦ RARE BASE" over the base's own name, in a teal-rimmed plate above the drop. */
private fun DrawScope.drawRareBaseTag(item: com.example.froddom.domain.Item, c: Offset, u: Float, tm: TextMeasurer, hudRects: Collection<Rect>) {
  // Session 39: a Rift Base wears the same plate in Rift violet.
  val accent = if (item.isRiftBase) RiftViolet else StarTeal
  val tag = tm.measure(if (item.isRiftBase) "✦ RIFT BASE" else "✦ RARE BASE", TextStyle(color = Color(0xFF08201E), fontSize = 9.sp, fontWeight = FontWeight.Black), softWrap = false, maxLines = 1)
  val name = tm.measure(item.baseName, TextStyle(color = accent, fontSize = 11.sp, fontWeight = FontWeight.Black, fontFamily = MedievalFont), softWrap = false, maxLines = 1)
  val w = maxOf(tag.size.width, name.size.width) + 12f
  val h = (tag.size.height + name.size.height).toFloat()
  val tl = Offset(c.x - w / 2f, c.y - u * 1.35f - h)
  if (underHud(tl.x, tl.y, w, h, hudRects)) return
  val corner = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
  drawRoundRect(Color(0xE60A1A1A), tl, Size(w, h), corner)
  drawRoundRect(accent, tl, Size(w, tag.size.height.toFloat()), corner)
  drawRoundRect(accent, tl, Size(w, h), corner, style = Stroke(1.5f))
  drawText(tag, topLeft = Offset(c.x - tag.size.width / 2f, tl.y))
  drawText(name, topLeft = Offset(c.x - name.size.width / 2f, tl.y + tag.size.height))
}

/**
 * Session 55: the plates of the jackpots on the ground: the item's exact name in its rarity's colour and border. They hang under the
 * drop, clear of the toasts above the hero, stack downward when drops lie close, and move over the drop rather than vanish beneath the HUD.
 */
private fun DrawScope.drawChasePlates(g: GameEngine, cam: Camera, tm: TextMeasurer, hudRects: Collection<Rect>) {
  val placed = ArrayList<Rect>()
  for (d in g.drops) {
    if (!d.isChase || !g.lootVisible(d) || !cam.visible(d.pos)) continue
    val c = cam.s(d.pos)
    val accent = Color(d.chaseColor)
    val name = tm.measure(d.chaseName, TextStyle(color = accent, fontSize = 13.sp, fontWeight = FontWeight.Black, fontFamily = MedievalFont), softWrap = false, maxLines = 1)
    val pad = u6(cam)
    val w = name.size.width + pad * 2.4f
    val h = name.size.height + pad * 0.8f
    var at = Rect(Offset(c.x - w / 2f, c.y + cam.unit * 0.35f), Size(w, h))
    if (underHud(at.left, at.top, w, h, hudRects)) at = at.translate(0f, -cam.unit * 1.3f - h)
    var guard = 0
    while (guard++ < 12) at = at.translate(0f, (placed.firstOrNull { it.overlaps(at) } ?: break).bottom - at.top + 2f)
    placed += at
    val corner = androidx.compose.ui.geometry.CornerRadius(pad * 0.7f, pad * 0.7f)
    val fade = (d.age / 0.25f).coerceIn(0f, 1f)
    drawRoundRect(Color(0xF20A0608), at.topLeft, at.size, corner, alpha = fade)
    drawRoundRect(accent, at.topLeft, at.size, corner, style = Stroke((pad * 0.28f).coerceAtLeast(2f)), alpha = fade)
    drawText(name, topLeft = Offset(c.x - name.size.width / 2f, at.top + pad * 0.4f), alpha = fade)
  }
}

private fun u6(cam: Camera): Float = (cam.unit * 0.12f).coerceAtLeast(5f)

/**
 * Session 51: the ground Krag's Geode Slam has split, in light alone: amber and amethyst welling up over the slam's whole arc, brightest where
 * the fissures run, and crystal embers rising off it. It flares as it opens and gutters out over its last half second.
 */
private fun DrawScope.drawFissure(h: Hazard, world: World, cam: Camera, time: Float) {
  val u = cam.unit
  val fade = (h.timeLeft / 0.6f).coerceIn(0f, 1f) * (h.age / 0.12f).coerceIn(0f, 1f)
  val flare = (1f - h.age / 0.5f).coerceIn(0f, 1f)
  // Pools of light on rings out from his fists, more of them further out, so the glow fills the arc edge to edge.
  for (ring in 0 until 4) {
    val d = h.radius * (0.2f + 0.24f * ring)
    val n = 2 + ring * 2
    for (i in 0 until n) {
      val at = h.pos + Vec2.fromAngle(h.angle + Enemy.GEODE_SLAM_ARC * ((i + 0.5f) / n - 0.5f), d)
      if (world.isSolidAt(at) || !world.lineOfSight(h.pos, at)) continue
      val k = ring * 5 + i
      val pulse = 0.8f + 0.2f * sin(time * 3.1f + k * 1.9f)
      val c = cam.s(at)
      drawGlowOval(c, u * 1.15f, u * 0.85f, if (k % 3 != 1) FissureAmber else CrystalGlow, (0.8f + 0.2f * flare) * pulse * fade)
      drawGlowOval(c, u * 0.55f, u * 0.32f, if (k % 3 != 1) Color(0xFFFFE2A0) else Color(0xFFE9D8FF), (0.8f + 0.2f * flare) * pulse * fade)
    }
  }
  for (i in 0 until 22) {
    val seed = (i * 7919 + 31) % 101 / 101f
    val p = (time * (0.55f + 0.3f * seed) + seed * 5f).let { it - floor(it) }
    val at = h.pos + Vec2.fromAngle(h.angle + Enemy.GEODE_SLAM_ARC * ((i * 0.618f).let { it - floor(it) } - 0.5f), h.radius * (0.2f + 0.75f * seed))
    if (world.isSolidAt(at) || !world.lineOfSight(h.pos, at)) continue
    val c = cam.s(at) + Offset(u * 0.12f * sin(time * 3f + i), -u * 1.3f * p)
    val a = sin(p * PI.toFloat()) * fade
    drawGlow(c, u * (0.3f - 0.12f * p), if (i % 3 == 0) CrystalGlow else FissureAmber, 0.9f * a)
    drawGlow(c, u * 0.1f, Color.White, a)
  }
}
private val FissureAmber = Color(0xFFFFA53C)
private val FlareGold = Color(0xFFFFD866)

private fun DrawScope.drawHazard(h: Hazard, cam: Camera, time: Float) {
  val u = cam.unit
  val c = cam.s(h.pos)
  val r = h.radius * u
  when (h.kind) {
    HazardKind.SCRAP_RING -> drawScrapVortex(h, cam, time)
    HazardKind.JUDGMENT_CIRCLE -> drawJudgmentCircle(h, cam, time)
    HazardKind.VOID_WAVE -> drawVoidWave(h, cam, time)
    HazardKind.SEISMIC_FISSURE -> Unit // drawFissure: it needs the walls
    // Session 49: Vespera's ring of spores swells with light, then bursts; the ceiling's rubble falls onto its own growing shadow.
    HazardKind.SPORE_BLOOM -> {
      val p = (h.age / h.fuse).coerceIn(0f, 1f)
      val fade = if (h.age < h.fuse) 1f else (h.timeLeft / GameEngine.BLOOM_AFTER).coerceIn(0f, 1f)
      drawCircle(MushroomGlow, r, c, alpha = (0.12f + 0.2f * p) * fade)
      drawGlow(c, r * (0.4f + 0.9f * p), if (h.age < h.fuse) MushroomGlow else Color.White, (0.35f + 0.45f * p) * fade)
      drawCircle(Color(0xFFD6FFEE), r, c, alpha = 0.75f * fade, style = Stroke(u * 0.05f))
      for (i in 0 until 7) {
        val a = i * 0.9f + h.pos.x
        drawCircle(Color(0xFFE8FFF6), u * 0.06f, c + Offset(cos(a) * r * 0.7f * p, sin(a) * r * 0.5f * p - u * 0.8f * p * p), alpha = 0.8f * fade)
      }
    }
    // Session 52: a Tendril's pulse: violet light swelling to the edge of its reach, ringed so the way out is plain.
    HazardKind.VOID_PULSE -> {
      val p = (h.age / h.fuse).coerceIn(0f, 1f)
      val fade = if (h.age < h.fuse) 1f else (h.timeLeft / GameEngine.BLOOM_AFTER).coerceIn(0f, 1f)
      drawCircle(VoidPulse, r, c, alpha = (0.1f + 0.16f * p) * fade)
      drawGlow(c, r * (0.3f + 0.9f * p), if (h.age < h.fuse) VoidPulse else Color.White, (0.3f + 0.4f * p) * fade)
      drawCircle(Color(0xFFE6CCFF), r, c, alpha = 0.7f * fade, style = Stroke(u * 0.05f))
      for (i in 0 until 16) {
        // Motes drawn in to the root while it gathers.
        val a = i * 0.393f + h.age * 0.8f
        drawGlow(c + Offset(cos(a), sin(a)) * (r * (1f - 0.75f * p)), u * 0.16f, Color(0xFF9FF0D8), 0.7f * fade)
      }
    }
    // Session 69: one of Aelira's stars, and an Astral Well's burst.
    HazardKind.STARFALL -> drawFallingStar(h, cam)
    HazardKind.ASTRAL_WELL -> drawWellPulse(h, cam)
    // Session 70: a Void Fissure opening; Malakor's rift, and one of his bolts.
    HazardKind.VOID_FISSURE -> drawFissureBurst(h, cam)
    HazardKind.VOID_RIFT -> drawVoidRift(h, cam)
    HazardKind.VOID_BOLT -> drawVoidBolt(h, cam)
    HazardKind.STAR_BEAM -> drawStarBeam(h, cam) // Session 71
    HazardKind.HEAVEN_FIST -> drawHeavenFist(h, cam)
    HazardKind.BRIAR_BURST, HazardKind.BRINE_SPOUT, HazardKind.WIND_MINE, HazardKind.SUN_PILLAR, HazardKind.RIFT_METEOR, HazardKind.SPORE_CLOUD, HazardKind.BRASS_BEAM ->
      drawRealmHazard(h, cam, time) // Session 99
    HazardKind.ROCKFALL -> {
      val p = (h.age / h.fuse).coerceIn(0f, 1f)
      val fade = if (h.age < h.fuse) 1f else (h.timeLeft / GameEngine.BLOOM_AFTER).coerceIn(0f, 1f)
      drawCircle(Color(0xFFE0302A), r, c, alpha = (0.14f + 0.22f * p) * fade)
      drawCircle(Color(0xFFFF6A4A), r, c, alpha = fade, style = Stroke(u * 0.06f))
      drawGlowOval(c, r * (0.3f + 0.7f * p), r * (0.2f + 0.5f * p), Color(0xFF120C08), 0.75f * fade)
      val drop = (1f - p) * (1f - p) * 9f + (1f - p) * 2f
      drawSprite(SpriteId.RUBBLE, SpriteFrame(SpritePose.IDLE, facingRight = h.pos.x.toInt() % 2 == 0, tiltDeg = 40f * (1f - p)), c + Offset(0f, u * 0.25f - u * drop), u, 1.9f, alpha = fade * (p * 4f).coerceAtMost(1f))
    }
    // Session 45: a Spore-Bat's lingering puff: a soft sickly cloud of drifting motes.
    HazardKind.SPORE_PUFF -> {
      val fade = (h.timeLeft / 0.8f).coerceIn(0f, 1f) * (h.age / 0.3f).coerceIn(0f, 1f)
      drawGlow(c, r * 1.25f, Color(0xFF9BE04A), 0.38f * fade)
      for (i in 0 until 7) {
        val a = i * 0.9f + time * 0.7f
        val d = r * (0.25f + 0.55f * ((i * 37) % 10) / 10f)
        drawCircle(Color(0xFFC8F07A).copy(alpha = 0.55f * fade), u * (0.07f + 0.03f * (i % 3)), c + Offset(cos(a) * d, sin(a) * d * 0.7f - u * 0.1f * sin(time * 2f + i)))
      }
    }
    HazardKind.BONE_RING -> {
      // Session 8 Ossuary ring: a violet circle swells for the fuse, bursts white-hot, then fades.
      val age = h.total - h.timeLeft
      val fuse = GameEngine.RING_FUSE
      if (age < fuse) {
        val p = (age / fuse).coerceIn(0f, 1f)
        drawCircle(Color(0xFF6A2A9A).copy(alpha = 0.16f + 0.22f * p), r, c)
        drawCircle(Color(0xFFD8B8FF).copy(alpha = 0.55f), r * p, c, style = Stroke(u * 0.07f))
        drawCircle(Color(0xFF9B5ACF), r, c, style = Stroke(u * (0.05f + 0.05f * p), pathEffect = PathEffect.dashPathEffect(floatArrayOf(u * 0.3f, u * 0.18f), time * u * 2f)))
        for (i in 0 until 6) {
          val a = i / 6f * 2f * PI.toFloat() + time * 0.8f
          drawCircle(Color(0xFFEDE3FF).copy(alpha = 0.5f + 0.5f * p), u * 0.08f, c + Offset(cos(a), sin(a) * 0.9f) * (r * 0.92f))
        }
      } else {
        val f = (h.timeLeft / (h.total - fuse)).coerceIn(0f, 1f)
        drawCircle(Color(0xFFEDE3FF).copy(alpha = 0.55f * f), r * (1f + 0.12f * (1f - f)), c)
        drawCircle(Color(0xFF9B5ACF).copy(alpha = f), r * (1f + 0.12f * (1f - f)), c, style = Stroke(u * 0.12f * f + 1f))
      }
    }
    HazardKind.SLAG_POOL -> {
      // Session 40: the Foreman's Slag Barrage leaves the same inked molten pool as the Foundry's floor, cooling away as it fades.
      val fade = (h.timeLeft / h.total).coerceIn(0f, 1f)
      val appear = (h.age / 0.25f).coerceIn(0f, 1f)
      drawMoltenPool(c, r * (0.7f + 0.3f * appear), u, time, h.pos.x, alpha = (fade * 1.4f).coerceAtMost(1f) * appear)
    }
    HazardKind.FLAME_TRAIL -> {
      val fade = (h.timeLeft / h.total).coerceIn(0f, 1f)
      drawCircle(Color(0xFFFF5A1A).copy(alpha = 0.35f * fade), r, c)
      drawFlame(c + Offset(0f, r * 0.3f), r * 1.2f * (0.5f + 0.5f * fade), time + h.pos.x)
    }
    HazardKind.MOLTEN_NOVA -> {
      val p = h.progress
      drawCircle(Color(0xFFFF6A1A).copy(alpha = 0.18f + 0.3f * p), r, c)
      drawCircle(Color(0xFFFFB03A).copy(alpha = 0.5f), r * p, c)
      drawCircle(Color(0xFFFF8A2A), r, c, style = Stroke(u * 0.07f))
    }
    HazardKind.ARCANE_ORB -> {
      val pulse = 1f + 0.15f * sin(time * 9f)
      drawGlow(c + Offset(0f, -u * 0.4f), r * 1.6f, Color(0xFF9C7BFF), 0.5f)
      drawCircle(Color(0xFF9C7BFF).copy(alpha = 0.22f), r, c, style = Stroke(u * 0.04f))
      drawCircle(Color(0xFFE6DCFF), u * 0.2f * pulse, c + Offset(0f, -u * 0.4f))
      drawCircle(Color(0xFF6A48D8), u * 0.2f * pulse, c + Offset(0f, -u * 0.4f), style = Stroke(u * 0.05f))
    }
  }
}

/**
 * Session 11: Foreman Ironwhisker's Collapsing Scrap-Vortex. Three solid arcs of glowing slag and
 * clockwork teeth (a crisp orange-red telegraph), and between them the three safe gaps, each marked by
 * a pale-teal wedge running from the ring to the Foreman with bright chevrons at its mouth. During the
 * fuse the ring flickers dashed at full size; then it contracts, solid, onto the Foreman.
 */
private fun DrawScope.drawScrapVortex(h: Hazard, cam: Camera, time: Float) {
  val u = cam.unit
  val c = cam.s(h.pos)
  val age = h.age
  val r = ScrapVortex.radiusAt(age) * u
  val band = ScrapVortex.BAND * u
  val live = ScrapVortex.live(age)
  val fuseP = (age / ScrapVortex.FUSE).coerceIn(0f, 1f)
  val struck = h.tick > 0f
  val gapDeg = degrees(ScrapVortex.GAP_WIDTH.toDouble()).toFloat()
  val segDeg = 360f / ScrapVortex.GAP_COUNT - gapDeg
  val tl = Offset(c.x - r, c.y - r)
  val sz = Size(2f * r, 2f * r)
  // Safe lanes: faint teal wedges from the ring's mouth to the centre.
  for (g in ScrapVortex.gapCentres(h.angle)) {
    val startDeg = degrees(g.toDouble()).toFloat() - gapDeg / 2f
    drawArc(Color(0xFF7FF5E0).copy(alpha = if (live) 0.16f else 0.10f + 0.08f * fuseP), startDeg, gapDeg, useCenter = true, topLeft = tl, size = sz)
    drawArc(Color(0xFFB8FFF2).copy(alpha = 0.55f), startDeg, gapDeg, useCenter = false, topLeft = tl, size = sz, style = Stroke(u * 0.05f))
    // Chevrons at the gap mouth, pointing inward.
    val mouth = c + Offset(cos(g), sin(g)) * r
    val inward = Offset(-cos(g), -sin(g))
    val side = Offset(-sin(g), cos(g))
    for (k in 0 until 2) {
      val tip = mouth + inward * (u * (0.35f + 0.35f * k + 0.12f * sin(time * 8f)))
      val a1 = tip - inward * (u * 0.28f) + side * (u * 0.26f)
      val a2 = tip - inward * (u * 0.28f) - side * (u * 0.26f)
      drawLine(Color(0xFFE8FFFA), a1, tip, u * 0.07f, cap = StrokeCap.Round)
      drawLine(Color(0xFFE8FFFA), a2, tip, u * 0.07f, cap = StrokeCap.Round)
    }
  }
  // The solid segments.
  for (g in ScrapVortex.gapCentres(h.angle)) {
    val startDeg = degrees(g.toDouble()).toFloat() + gapDeg / 2f
    if (!live) {
      val flick = 0.45f + 0.35f * fuseP + 0.2f * sin(time * 18f)
      drawArc(Color(0xFFFF5A1A).copy(alpha = flick.coerceIn(0f, 1f)), startDeg, segDeg, useCenter = false, topLeft = tl, size = sz,
        style = Stroke(band * (0.35f + 0.65f * fuseP), pathEffect = PathEffect.dashPathEffect(floatArrayOf(u * 0.5f, u * 0.25f), time * u * 3f)))
      continue
    }
    val alpha = if (struck) 0.75f else 1f
    drawArc(Color(0xFF2A1810).copy(alpha = 0.85f * alpha), startDeg, segDeg, useCenter = false, topLeft = tl, size = sz, style = Stroke(band * 1.25f, cap = StrokeCap.Butt))
    drawArc(Color(0xFFFF5A1A).copy(alpha = alpha), startDeg, segDeg, useCenter = false, topLeft = tl, size = sz, style = Stroke(band, cap = StrokeCap.Butt))
    drawArc(Color(0xFFFFD06A).copy(alpha = alpha), startDeg, segDeg, useCenter = false, topLeft = tl, size = sz, style = Stroke(band * 0.28f, cap = StrokeCap.Butt))
    // Clockwork teeth riding the ring.
    val teeth = maxOf(3, (r * radians(segDeg.toDouble()).toFloat() / (u * 0.9f)).toInt())
    for (i in 0 until teeth) {
      val a = radians((startDeg + segDeg * (i + 0.5f) / teeth).toDouble()).toFloat()
      val p = c + Offset(cos(a), sin(a)) * r
      drawCircle(Color(0xFFC9963A), band * 0.42f, p)
      drawCircle(Color(0xFF3A2620), band * 0.42f, p, style = Stroke(u * 0.035f))
      drawCircle(Color(0xFF3A2620), band * 0.12f, p)
    }
  }
  if (live) drawCircle(Color(0xFFFF8A2A).copy(alpha = 0.10f), r, c)
}

/** How near (tiles) the hero must be for a prop to show its "lit" frame: the fire roars, the stash opens. */
private const val PROP_NEAR = 3.2f

/** Session 21: how long the Weasel holds its Smoke/Hurt frame after casting Smoke & Cloak. */
private const val SMOKE_POSE_HOLD = 0.35f
/** Session 26: how long a wounded hero holds the Hurt frame when not mid-attack (the white flash covers its first 0.12 s). */
private const val HURT_POSE_HOLD = 0.24f

/**
 * Session 21: vector fallback for the Weasel Skirmisher (until the sprite loads), centred on the feet at (0,0),
 * facing right: a long cream-bellied weasel in a hooded forest-plum cloak, a curved Fang-Dirk in each paw.
 */
fun DrawScope.drawWeaselSkirmisher(r: Float, ink: Stroke, time: Float) {
  val fur = Color(0xFF9A5E34)
  val plum = Color(0xFF5E2F58)
  // tail
  val tail = Path().apply { moveTo(-r * 0.4f, -r * 0.5f); quadraticTo(-r * 1.6f, -r * 0.4f, -r * 1.5f, -r * 1.3f + r * 0.08f * sin(time * 3f)) }
  drawPath(tail, fur, style = Stroke(r * 0.32f, cap = StrokeCap.Round))
  drawPath(tail, Color(0xFF3A2416), style = Stroke(r * 0.12f, cap = StrokeCap.Round))
  // cloak
  val cloak = Path().apply {
    moveTo(-r * 0.15f, -r * 2.2f); quadraticTo(-r * 1.0f, -r * 1.3f, -r * 0.8f, -r * 0.15f); lineTo(r * 0.55f, -r * 0.2f)
    quadraticTo(r * 0.7f, -r * 1.3f, r * 0.3f, -r * 2.15f); close()
  }
  drawPath(cloak, plum)
  drawPath(cloak, Palette.Ink, style = ink)
  // belly
  drawOval(Color(0xFFF1E2C4), Offset(-r * 0.05f, -r * 1.55f), Size(r * 0.5f, r * 1.1f))
  // head + hood
  val head = Offset(r * 0.35f, -r * 2.35f)
  drawOval(fur, Offset(head.x - r * 0.35f, head.y - r * 0.4f), Size(r * 1.0f, r * 0.75f))
  drawOval(Color(0xFFF1E2C4), Offset(head.x + r * 0.15f, head.y - r * 0.05f), Size(r * 0.5f, r * 0.3f))
  drawOval(Palette.Ink, Offset(head.x - r * 0.35f, head.y - r * 0.4f), Size(r * 1.0f, r * 0.75f), style = ink)
  val hood = Path().apply { moveTo(head.x - r * 0.55f, head.y + r * 0.25f); quadraticTo(head.x - r * 0.3f, head.y - r * 0.85f, head.x + r * 0.45f, head.y - r * 0.45f); lineTo(head.x - r * 0.05f, head.y - r * 0.1f); close() }
  drawPath(hood, plum)
  drawPath(hood, Palette.Ink, style = ink)
  drawCircle(Color.Black, r * 0.07f, head + Offset(r * 0.32f, -r * 0.08f))
  drawCircle(Color(0xFF2B1E16), r * 0.08f, head + Offset(r * 0.68f, r * 0.02f))
  // twin curved Fang-Dirks
  for ((dx, rot) in listOf(r * 0.65f to -30f, r * 0.2f to 20f)) {
    rotate(rot, pivot = Offset(dx, -r * 1.05f)) {
      val blade = Path().apply { moveTo(dx, -r * 1.05f); quadraticTo(dx + r * 0.25f, -r * 1.55f, dx + r * 0.05f, -r * 1.95f); quadraticTo(dx + r * 0.08f, -r * 1.5f, dx - r * 0.08f, -r * 1.05f); close() }
      drawPath(blade, Color(0xFFDDE6E0))
      drawPath(blade, Palette.Ink, style = Stroke(r * 0.05f))
      drawLine(Color(0xFF5A3A1E), Offset(dx - r * 0.02f, -r * 1.05f), Offset(dx - r * 0.05f, -r * 0.8f), r * 0.11f, StrokeCap.Round)
    }
  }
}

/** Is this screen rectangle under any HUD panel? */
private fun underHud(x: Float, y: Float, w: Float, h: Float, hud: Collection<Rect>): Boolean =
  hud.any { x < it.right && x + w > it.left && y < it.bottom && y + h > it.top }

/**
 * Session 8 hand-inked props. The campfire flickers between its banked and roaring frames and roars
 * when the hero comes close; the stash chest swings open on its gold for a hero at hand (a wild treasure
 * chest glows shut until looted, then stands open and grey); the waystone's runes
 * wake once attuned, in a pulsing golden-azure aura. Returns false to fall back to the vector art.
 */
private fun DrawScope.drawPropSprite(kind: NpcKind, id: SpriteId, c: Offset, u: Float, time: Float, active: Boolean, near: Boolean): Boolean {
  val lit = when (kind) {
    NpcKind.CAMPFIRE -> near || (sin(time * 5.3f) + sin(time * 8.9f + 1.3f)) > 0.9f
    NpcKind.STASH -> near
    NpcKind.TREASURE_CHEST -> !active // Session 32: once looted it stands open, its gold gone dull and grey
    NpcKind.WAYSTONE -> active
    else -> false
  }
  when (kind) {
    NpcKind.CAMPFIRE -> {
      drawCircle(Color(0x44FFB347), u * (1.5f + 0.1f * sin(time * 7f)) * (if (lit) 1.15f else 1f), c + Offset(0f, -u * 0.35f))
      shadow(c, u * 0.9f)
    }
    NpcKind.STASH -> shadow(c, u * 0.6f)
    NpcKind.TREASURE_CHEST -> {
      shadow(c, u * 0.5f)
      if (active) drawGlow(c + Offset(0f, -u * 0.5f), u * 0.9f, Palette.Gold, 0.25f + 0.1f * sin(time * 3.5f))
    }
    NpcKind.WAYSTONE -> {
      shadow(c, u * 0.8f)
      if (active) drawRuneAura(c + Offset(0f, -u * 1.15f), u * 2.45f, time)
    }
    else -> Unit
  }
  val breathe = if (kind == NpcKind.CAMPFIRE) 1f + 0.015f * sin(time * 9f) else 1f
  val f = SpriteFrame(if (lit) SpritePose.ACTION else SpritePose.IDLE, facingRight = true, scaleY = breathe)
  val sizeMul = if (kind == NpcKind.TREASURE_CHEST) 0.8f else 1f
  return drawSprite(id, f, c, u, sizeMul, colorFilter = if (kind == NpcKind.TREASURE_CHEST && !active) LootedTint else null)
}

/** An emptied chest: drained of colour and in shadow. */
internal val LootedTint = ColorFilter.colorMatrix(
  ColorMatrix().apply { setToSaturation(0.15f); for (row in 0..2) for (col in 0..2) this[row, col] = this[row, col] * 0.55f },
)

/** Session 29: a side clearing's mini-event as it stands: the blighted totem, the gilded bait, or the cache they leave. */
private fun DrawScope.drawWildEvent(ev: WildEvent, c: Offset, u: Float, ink: Stroke, time: Float) {
  if (ev.totem && ev.stage != EventStage.CLEARED && ev.stage != EventStage.LOOTED) {
    drawBlightTotem(c, u, time, awake = ev.stage == EventStage.ACTIVE)
    return
  }
  if (ev.stage != EventStage.LOOTED) drawGlow(c + Offset(0f, -u * 0.45f), u * 1.5f, Palette.Gold, 0.3f + 0.1f * sin(time * 2.6f))
  drawNpc(NpcKind.TREASURE_CHEST, c, u, ink, time, active = ev.stage != EventStage.LOOTED)
}

/** A side quest's token on the ground (scout tag, cursed censer, ember core, toll ledger). */
private fun DrawScope.drawQuestToken(c: Offset, u: Float, q: com.example.froddom.domain.SideQuest, time: Float) {
  val bob = sin(time * 3f) * u * 0.06f
  val p = c + Offset(0f, -u * 0.25f + bob)
  val col = when (q) {
    com.example.froddom.domain.SideQuest.CURSED_CENSERS -> Color(0xFFB07CFF)
    com.example.froddom.domain.SideQuest.EMBER_CORES -> Color(0xFFFF8A2A)
    com.example.froddom.domain.SideQuest.TOLL_LEDGERS -> Color(0xFFE8D9A8)
    else -> Color(0xFF8FD16A)
  }
  drawGlow(p, u * 0.6f, col, 0.5f)
  val tag = Path().apply {
    moveTo(p.x - u * 0.16f, p.y - u * 0.12f); lineTo(p.x + u * 0.1f, p.y - u * 0.12f); lineTo(p.x + u * 0.2f, p.y)
    lineTo(p.x + u * 0.1f, p.y + u * 0.12f); lineTo(p.x - u * 0.16f, p.y + u * 0.12f); close()
  }
  drawPath(tag, col)
  drawPath(tag, Palette.Ink, style = Stroke(u * 0.035f))
  drawCircle(Palette.Ink, u * 0.035f, p + Offset(u * 0.1f, 0f))
}

/** A Lair Seal Key glyph: a gold key (the Brass Sluice Lever reads as a key too, at this size). */
internal fun DrawScope.drawSealKeyGlyph(p: Offset, s: Float, key: com.example.froddom.domain.SealKey) {
  drawGlow(p, s * 2.6f, Palette.Gold, 0.4f)
  val col = if (key == com.example.froddom.domain.SealKey.WORKS) Color(0xFFD9A441) else Palette.Gold
  drawCircle(col, s * 0.5f, p + Offset(-s * 0.55f, 0f))
  drawCircle(Palette.Ink, s * 0.5f, p + Offset(-s * 0.55f, 0f), style = Stroke(s * 0.14f))
  drawCircle(Palette.Ink, s * 0.16f, p + Offset(-s * 0.55f, 0f))
  drawLine(col, p, p + Offset(s * 0.9f, 0f), s * 0.24f)
  drawLine(col, p + Offset(s * 0.6f, 0f), p + Offset(s * 0.6f, s * 0.35f), s * 0.18f)
  drawLine(col, p + Offset(s * 0.85f, 0f), p + Offset(s * 0.85f, s * 0.3f), s * 0.18f)
}

/** A crafting orb lying on the ground: a glowing bauble in the orb's colour. */
private fun DrawScope.drawOrbDrop(c: Offset, u: Float, color: Color, time: Float) {
  val bob = sin(time * 3f) * u * 0.05f
  val p = c + Offset(0f, -u * 0.2f + bob)
  drawGlow(p, u * 0.55f, color, 0.45f)
  drawCircle(color, u * 0.16f, p)
  drawCircle(Palette.Ink, u * 0.16f, p, style = Stroke(u * 0.035f))
  drawCircle(Color.White.copy(alpha = 0.75f), u * 0.05f, p + Offset(-u * 0.05f, -u * 0.06f))
}

/** An Ancient Waystone: a tall carved monolith whose runes glow cyan once attuned. */
private fun DrawScope.drawWaystone(c: Offset, u: Float, ink: Stroke, time: Float, attuned: Boolean) {
  shadow(c, u * 0.7f)
  val glow = if (attuned) Color(0xFF5FE8FF) else Color(0xFF7A8A90)
  if (attuned) drawGlow(c + Offset(0f, -u * 1.1f), u * 1.6f, glow, 0.25f + 0.08f * sin(time * 2.5f))
  // Base slab
  drawRect(Color(0xFF6E6A66), Offset(c.x - u * 0.6f, c.y - u * 0.25f), Size(u * 1.2f, u * 0.3f))
  drawRect(Palette.Ink, Offset(c.x - u * 0.6f, c.y - u * 0.25f), Size(u * 1.2f, u * 0.3f), style = ink)
  val stone = Path().apply {
    moveTo(c.x - u * 0.38f, c.y - u * 0.2f); lineTo(c.x - u * 0.3f, c.y - u * 2.0f); lineTo(c.x, c.y - u * 2.35f)
    lineTo(c.x + u * 0.3f, c.y - u * 2.0f); lineTo(c.x + u * 0.38f, c.y - u * 0.2f); close()
  }
  drawPath(stone, Color(0xFF8E8A84))
  drawPath(Path().apply {
    moveTo(c.x - u * 0.38f, c.y - u * 0.2f); lineTo(c.x - u * 0.3f, c.y - u * 2.0f); lineTo(c.x - u * 0.12f, c.y - u * 2.2f); lineTo(c.x - u * 0.16f, c.y - u * 0.2f); close()
  }, Color(0xFFA6A29C))
  drawPath(stone, Palette.Ink, style = ink)
  // Runes
  val runeA = if (attuned) 0.75f + 0.25f * sin(time * 3f) else 0.6f
  for (k in 0 until 4) {
    val y = c.y - u * (0.55f + k * 0.38f)
    val rune = Path().apply {
      moveTo(c.x - u * 0.1f, y); lineTo(c.x, y - u * 0.18f); lineTo(c.x + u * 0.1f, y)
      if (k % 2 == 0) { moveTo(c.x, y - u * 0.18f); lineTo(c.x, y + u * 0.05f) }
    }
    drawPath(rune, glow.copy(alpha = runeA), style = Stroke(u * 0.05f, cap = StrokeCap.Round))
  }
  if (attuned) {
    val a = time * 1.8f
    drawCircle(glow, u * 0.06f, c + Offset(cos(a) * u * 0.7f, -u * 1.3f + sin(a) * u * 0.25f))
    drawCircle(glow, u * 0.05f, c + Offset(cos(a + 3.1f) * u * 0.7f, -u * 1.0f + sin(a + 3.1f) * u * 0.25f))
  }
}

/** A banded treasure chest; once opened its lid hangs back and it sits dark. */
private fun DrawScope.drawTreasureChest(c: Offset, u: Float, ink: Stroke, time: Float, opened: Boolean) {
  shadow(c, u * 0.5f)
  val w = u * 0.9f
  val h = u * 0.5f
  val tl = Offset(c.x - w / 2f, c.y - h)
  if (!opened) drawGlow(c + Offset(0f, -h), u * 0.8f, Palette.Gold, 0.25f + 0.1f * sin(time * 3.5f))
  drawRect(Color(0xFF7A4A24), tl, Size(w, h))
  drawRect(Color(0xFF4A4A52), Offset(tl.x + w * 0.12f, tl.y), Size(w * 0.1f, h))
  drawRect(Color(0xFF4A4A52), Offset(tl.x + w * 0.78f, tl.y), Size(w * 0.1f, h))
  drawRect(Palette.Ink, tl, Size(w, h), style = ink)
  if (opened) {
    drawRect(Color(0xFF1A100A), Offset(tl.x + u * 0.05f, tl.y - u * 0.06f), Size(w - u * 0.1f, u * 0.1f))
    val lid = Path().apply { moveTo(tl.x, tl.y); lineTo(tl.x + u * 0.1f, tl.y - h * 0.9f); lineTo(tl.x + w - u * 0.1f, tl.y - h * 0.9f); lineTo(tl.x + w, tl.y); close() }
    drawPath(lid, Color(0xFF5A3A1E))
    drawPath(lid, Palette.Ink, style = ink)
  } else {
    val lid = Path().apply {
      moveTo(tl.x, tl.y); lineTo(tl.x + u * 0.04f, tl.y - h * 0.6f)
      quadraticTo(c.x, tl.y - h * 1.15f, tl.x + w - u * 0.04f, tl.y - h * 0.6f); lineTo(tl.x + w, tl.y); close()
    }
    drawPath(lid, Color(0xFF8E5A2C))
    drawPath(lid, Palette.Ink, style = ink)
    drawRect(Palette.Gold, Offset(c.x - u * 0.08f, tl.y + h * 0.1f), Size(u * 0.16f, u * 0.18f))
    drawRect(Palette.Ink, Offset(c.x - u * 0.08f, tl.y + h * 0.1f), Size(u * 0.16f, u * 0.18f), style = Stroke(u * 0.03f))
  }
}

/** A swirling lair portal: sickly green for Grimfang's Root-Den, violet for the Ossuary Sanctum. */
private fun DrawScope.drawPortal(c: Offset, u: Float, ink: Stroke, time: Float, lair: Lair, open: Boolean, big: Boolean) {
  val s = if (big) 1f else 0.8f
  val col = when (lair) {
    Lair.ROOT_DEN -> Color(0xFF9BD14A)
    Lair.OSSUARY_SANCTUM -> Color(0xFFB07CFF)
    Lair.FOREMANS_WORKS -> Color(0xFFFF8A2A)
    Lair.INQUISITORS_COURT -> Color(0xFFFFE08A)
  }
  val center = c + Offset(0f, -u * 1.0f * s)
  shadow(c, u * 0.8f * s)
  // Standing frame: roots or bone
  val frameCol = when (lair) {
    Lair.ROOT_DEN -> Color(0xFF4A2E1C)
    Lair.OSSUARY_SANCTUM -> Color(0xFFDCD4C0)
    Lair.FOREMANS_WORKS -> Color(0xFFC9963A)
    Lair.INQUISITORS_COURT -> Color(0xFFE8E0CC)
  }
  drawOval(frameCol, Offset(center.x - u * 0.75f * s, center.y - u * 1.0f * s), Size(u * 1.5f * s, u * 2.0f * s))
  drawOval(Palette.Ink, Offset(center.x - u * 0.75f * s, center.y - u * 1.0f * s), Size(u * 1.5f * s, u * 2.0f * s), style = ink)
  val inner = if (open) col else Color(0xFF3A3A3A)
  drawOval(Color(0xFF120A18), Offset(center.x - u * 0.58f * s, center.y - u * 0.82f * s), Size(u * 1.16f * s, u * 1.64f * s))
  if (open) {
    drawGlow(center, u * 1.4f * s, col, 0.3f + 0.1f * sin(time * 3f))
    for (k in 0 until 3) {
      val a = degrees((time * (2.2f + k * 0.6f) + k * 2.1f).toDouble()).toFloat()
      val rr = u * (0.5f - k * 0.13f) * s
      drawArc(inner.copy(alpha = 0.85f - k * 0.2f), a, 220f, false, Offset(center.x - rr, center.y - rr * 1.35f), Size(rr * 2f, rr * 2.7f), style = Stroke(u * 0.08f, cap = StrokeCap.Round))
    }
  } else {
    // Sealed: thorny roots or a bone ward across it.
    for (k in 0 until 3) {
      val y = center.y - u * 0.4f * s + k * u * 0.4f * s
      drawLine(if (lair == Lair.ROOT_DEN) Color(0xFF6A3A6A) else Color(0xFFEDE6D2), Offset(center.x - u * 0.6f * s, y), Offset(center.x + u * 0.6f * s, y - u * 0.15f * s), u * 0.09f, StrokeCap.Round)
    }
  }
}

/** Session 6: the Golden Town Portal that opens in a boss arena on victory (home to Oakhaven Watch). */
private fun DrawScope.drawTownPortal(c: Offset, u: Float, ink: Stroke, time: Float) {
  val center = c + Offset(0f, -u * 1.05f)
  shadow(c, u * 0.8f)
  drawGlow(center, u * 1.8f, Palette.Gold, 0.35f + 0.1f * sin(time * 3f))
  drawOval(Color(0xFFFFF3C0), Offset(center.x - u * 0.7f, center.y - u * 1.0f), Size(u * 1.4f, u * 2.0f))
  for (k in 0 until 4) {
    val a = degrees((time * (2.6f + k * 0.5f) + k * 1.7f).toDouble()).toFloat()
    val rr = u * (0.62f - k * 0.12f)
    drawArc(Palette.Gold.copy(alpha = 0.95f - k * 0.18f), a, 230f, false, Offset(center.x - rr, center.y - rr * 1.4f), Size(rr * 2f, rr * 2.8f), style = Stroke(u * 0.09f, cap = StrokeCap.Round))
  }
  drawOval(Palette.Ink, Offset(center.x - u * 0.7f, center.y - u * 1.0f), Size(u * 1.4f, u * 2.0f), style = ink)
  // A little town banner: a roof peak above the oval.
  val roof = Path().apply {
    moveTo(center.x - u * 0.35f, center.y - u * 1.0f)
    lineTo(center.x, center.y - u * 1.35f)
    lineTo(center.x + u * 0.35f, center.y - u * 1.0f)
  }
  drawPath(roof, Palette.Gold, style = Stroke(u * 0.09f, cap = StrokeCap.Round))
}

/** Session 14: the Loot Filter's class-base marker, a gold five-point star with a soft pulsing halo. */
private fun DrawScope.drawClassBaseStar(c: Offset, r: Float, t: Float) {
  val pulse = 0.75f + 0.25f * kotlin.math.sin(t * 4f)
  drawCircle(Color(0x66FFC53D), r * 1.9f * pulse, c)
  val path = Path()
  for (i in 0 until 10) {
    val rad = if (i % 2 == 0) r else r * 0.45f
    val ang = -kotlin.math.PI.toFloat() / 2f + i * kotlin.math.PI.toFloat() / 5f
    val p = Offset(c.x + rad * kotlin.math.cos(ang), c.y + rad * kotlin.math.sin(ang))
    if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
  }
  path.close()
  drawPath(path, Palette.Gold)
  drawPath(path, Palette.Ink, style = Stroke(r * 0.16f))
}


// =====================================================================================
// Session 45: Act II, the Glow-Root caverns
// =====================================================================================

/** Session 45: Pip's quest badge: "?" when a quest of his waits to be handed in, "!" when one is on offer. */
object Act2Badge {
  fun of(hero: HeroState): QuestBadge? {
    val a = hero.act2
    if (!a.descentOpen) return null
    return when {
      listOf(a.lantern, a.galleries, a.halls, a.mycelium, a.vaults, a.throne).any { it == com.example.froddom.domain.QuestStage.READY_TO_TURN_IN } -> QuestBadge.TURN_IN
      a.lantern == com.example.froddom.domain.QuestStage.NOT_STARTED -> QuestBadge.AVAILABLE
      a.lantern == com.example.froddom.domain.QuestStage.COMPLETE && a.galleries == com.example.froddom.domain.QuestStage.NOT_STARTED -> QuestBadge.AVAILABLE
      a.galleries == com.example.froddom.domain.QuestStage.COMPLETE && a.halls == com.example.froddom.domain.QuestStage.NOT_STARTED -> QuestBadge.AVAILABLE
      a.halls == com.example.froddom.domain.QuestStage.COMPLETE && a.mycelium == com.example.froddom.domain.QuestStage.NOT_STARTED -> QuestBadge.AVAILABLE
      a.mycelium == com.example.froddom.domain.QuestStage.COMPLETE && a.vaults == com.example.froddom.domain.QuestStage.NOT_STARTED -> QuestBadge.AVAILABLE
      a.vaults == com.example.froddom.domain.QuestStage.COMPLETE && a.throne == com.example.froddom.domain.QuestStage.NOT_STARTED -> QuestBadge.AVAILABLE
      else -> null
    }
  }
}

private val LanternAmber = Color(0xFFFFB347)
private val MushroomGlow = Color(0xFF7DF0C8)
private val CrystalGlow = Color(0xFFB48CFF)
private val VoidPulse = Color(0xFFA24DFF)

/** The flagstones of one cavern tile, as left, top, width and height in tiles: whole, split either way, or four odd stones. */
private val CaveStones = arrayOf(
  floatArrayOf(0.03f, 0.04f, 0.94f, 0.92f),
  floatArrayOf(0.03f, 0.04f, 0.53f, 0.92f, 0.6f, 0.05f, 0.37f, 0.9f),
  floatArrayOf(0.04f, 0.03f, 0.92f, 0.47f, 0.05f, 0.55f, 0.9f, 0.41f),
  floatArrayOf(0.03f, 0.04f, 0.45f, 0.51f, 0.52f, 0.03f, 0.45f, 0.4f, 0.04f, 0.6f, 0.57f, 0.37f, 0.65f, 0.48f, 0.32f, 0.48f),
)
private val CaveMoss = Color(0xFF6E8248)
private val CavePebble = Color(0xFF8E8068)

/**
 * Session 49: a cavern floor tile: rounded, worn flagstones bedded in warm earth, their tone drifting gently from tile to tile, with moss
 * in the joints, a scatter of pebbles, and soft shade gathering along the foot of every wall. No seam ever crosses a tile.
 */
private fun DrawScope.drawCaveFloor(world: World, zone: Zone, ix: Int, iy: Int, h: Int, tl: Offset, sz: Size, u: Float, pal: DungeonPalette) {
  drawRect(pal.mortar, tl, sz)
  val drift = 0.5f + 0.5f * sin(ix * 0.37f + iy * 0.21f) * cos(iy * 0.31f - ix * 0.13f)
  val stones = CaveStones[(h ushr 3) % 4]
  val corner = CornerRadius(u * 0.13f, u * 0.13f)
  for (k in stones.indices step 4) {
    val tone = (drift + ((h ushr (6 + k)) % 7 - 3) * 0.09f).coerceIn(0f, 1f)
    val at = tl + Offset(stones[k] * u, stones[k + 1] * u)
    val w = stones[k + 2] * u
    val t = stones[k + 3] * u
    drawRoundRect(lerp(pal.flag2, pal.flag1, tone), at, Size(w, t), corner)
    // Worn paler along the top, as if lit from above.
    drawRoundRect(Color(0x12FFF0D0), at + Offset(w * 0.08f, t * 0.07f), Size(w * 0.8f, t * 0.45f), corner)
  }
  if ((h ushr 9) % 5 == 0) {
    // Moss creeping out of a joint: soft overlapping tufts.
    val m = tl + Offset(u * (0.2f + (h ushr 12) % 60 / 100f), u * (0.2f + (h ushr 17) % 60 / 100f))
    drawGlowOval(m, u * 0.42f, u * 0.3f, CaveMoss, 0.5f)
    drawGlowOval(m + Offset(u * 0.2f, u * 0.12f), u * 0.24f, u * 0.17f, CaveMoss, 0.55f)
  }
  if ((h ushr 11) % 6 == 0) for (k in 0 until 3) {
    val p = tl + Offset(u * (0.15f + (h ushr (13 + k)) % 70 / 100f), u * (0.15f + (h ushr (15 + 2 * k)) % 70 / 100f))
    drawOval(Color(0x44120C06), p + Offset(-u * 0.05f, -u * 0.01f), Size(u * 0.13f, u * 0.09f))
    drawOval(CavePebble, p + Offset(-u * 0.05f, -u * 0.04f), Size(u * (0.09f + 0.02f * k), u * 0.07f))
  }
  // A faint bloom of light in the stone: fungus in the Wilds and the aqueduct, crystal in the Galleries and the Throne.
  if ((h ushr 14) % 11 == 0) {
    val glow = if (zone == Zone.CRYSTAL_GALLERIES || zone == Zone.HOLLOW_THRONE) CrystalGlow else MushroomGlow
    drawGlow(tl + Offset(u * 0.55f, u * 0.5f), u * 0.45f, glow, if (zone == Zone.DEEPDELVE_HOLD) 0.1f else 0.2f)
  }
  shadeWallFoot(world, ix, iy, tl, u)
}

/** Shade pooled along the walls round a floor tile, deepest at the foot of the wall behind it, in soft steps. */
private fun DrawScope.shadeWallFoot(world: World, ix: Int, iy: Int, tl: Offset, u: Float) {
  if (world.isSolidTile(ix, iy - 1)) for (k in 1..4) drawRect(WallShade, tl, Size(u + 1f, u * 0.17f * k))
  if (world.isSolidTile(ix - 1, iy)) for (k in 1..3) drawRect(WallShade, tl, Size(u * 0.11f * k, u + 1f))
  if (world.isSolidTile(ix + 1, iy)) for (k in 1..3) drawRect(WallShade, tl + Offset(u * (1f - 0.11f * k), 0f), Size(u * 0.11f * k + 1f, u + 1f))
  if (world.isSolidTile(ix, iy + 1)) for (k in 1..2) drawRect(WallShade, tl + Offset(0f, u * (1f - 0.1f * k)), Size(u + 1f, u * 0.1f * k + 1f))
}
private val WallShade = Color(0x24100A06)

/** Everything in the caverns that isn't floor: the tall stone north walls (Session 57 in the Hold, Session 59 everywhere), or deep earth. */
private fun DrawScope.drawCaveWall(world: World, zone: Zone, ix: Int, iy: Int, h: Int, tl: Offset, sz: Size, u: Float, pal: DungeonPalette) {
  val rock = world.cavernRockRow(ix, iy)
  if (rock > 0) {
    drawCavernMasonry(zone, ix, iy, h, tl, sz, u, foot = rock == 1)
    if (world.cavernRockRow(ix, iy - 1) == 0) drawWallCap(h, tl, u, pal)
    // Where the wall ends beside deep earth or black water, it rounds away into shade.
    fun ends(x: Int) = world.cavernRockRow(x, iy) == 0 && !world.isCryptFloor(x, iy)
    if (ends(ix - 1)) for (k in 1..4) drawRect(WallEnd, tl, Size(u * 0.2f * k, u + 1f))
    if (ends(ix + 1)) for (k in 1..4) drawRect(WallEnd, tl + Offset(u * (1f - 0.2f * k), 0f), Size(u * 0.2f * k + 1f, u + 1f))
    return
  }
  drawRect(CaveEarth, tl, sz)
  if ((h ushr 7) % 4 == 0) drawGlowOval(tl + Offset(u * 0.5f, u * 0.5f), u * 0.55f, u * 0.4f, Color(0xFF2E251D), 0.8f)
}

/** The mossy lip along the top of a cavern wall. */
private fun DrawScope.drawWallCap(h: Int, tl: Offset, u: Float, pal: DungeonPalette) {
  drawRect(pal.cap, tl, Size(u + 1f, u * 0.13f))
  for (k in 0 until 3) drawOval(pal.cap, tl + Offset(u * (0.32f * k + (h ushr (3 * k + 5)) % 8 / 100f), u * 0.05f), Size(u * 0.34f, u * (0.14f + (h ushr (k + 9)) % 8 / 100f)))
}

/** Session 79: each cavern's walls in the hand-inked brick, tinted to its own stone (Session 59's colours). */
private val HoldBrick = WallBricks.tint(Color(0xFFD2BC98))
private val WildsBrick = WallBricks.tint(Color(0xFFC2BC94))
private val GalleryBrick = WallBricks.tint(Color(0xFFBFB0D2))
private val AqueductBrick = WallBricks.tint(Color(0xFFB2BA9C))
private val VaultBrick = WallBricks.tint(Color(0xFFD0AE80))
private val ThroneBrick = WallBricks.tint(Color(0xFFB8A4CC))

private fun cavernBrick(zone: Zone): ColorFilter = when (zone) {
  Zone.FUNGAL_WILDS -> WildsBrick
  Zone.CRYSTAL_GALLERIES -> GalleryBrick
  Zone.SUNKEN_MYCELIUM -> AqueductBrick
  Zone.PETRIFIED_VAULTS, Zone.RUNESAW_HALLS -> VaultBrick
  Zone.HOLLOW_THRONE -> ThroneBrick
  else -> HoldBrick
}

/**
 * One tile of a cavern's stone wall (Session 57's courses, Session 79's hand-inked bricks); the [foot] of the wall has a deep line where it meets the floor.
 * Session 59: each cavern in its own stone, with moss or a glint of crystal in a joint here and there.
 */
private fun DrawScope.drawCavernMasonry(zone: Zone, ix: Int, iy: Int, h: Int, at: Offset, sz: Size, u: Float, foot: Boolean) {
  val tl = Offset(round(at.x), round(at.y))
  if (!WallBricks.draw(this, ix, iy, at, u, cavernBrick(zone))) drawRect(WallBare, tl, sz)
  if (zone != Zone.DEEPDELVE_HOLD && (h ushr 10) % 6 == 0) {
    val seam = tl + Offset(u * 0.5f, u * (0.4f + (h ushr 15) % 20 / 100f))
    if (zone == Zone.CRYSTAL_GALLERIES || zone == Zone.HOLLOW_THRONE) drawGlow(seam, u * 0.4f, CrystalGlow, 0.3f)
    else if (zone == Zone.PETRIFIED_VAULTS) drawGlowOval(seam, u * 0.46f, u * 0.3f, Resin, 0.6f)
  }
  if (foot) for (k in 1..3) drawRect(WallFootLine, tl + Offset(0f, u * (1f - 0.07f * k)), Size(u + 1f, u * 0.07f * k + 1f))
}
/** The wall before its bricks have loaded. */
private val WallBare = Color(0xFF6E6353)
private val WallEnd = Color(0x40080604)
private val Resin = Color(0xFFA8742C)

/** Lantern light on the Hold's stonework, laid over the gloom so the wall is seen from across the hall. */
private fun DrawScope.drawHoldWallLight(g: GameEngine, cam: Camera) {
  val u = cam.unit
  for (w in g.world.wallProps) if (w.zone == Zone.DEEPDELVE_HOLD && cam.visible(w.pos, 4f)) {
    drawGlow(cam.s(w.pos) + Offset(0f, -u * 1.1f), u * 2.8f, LanternAmber, 0.2f + 0.02f * sin(g.time * 5f + w.pos.x))
  }
}

/**
 * Session 59: the soft light along the other caverns' walls, most of it on the bare stones, the rest ([above]) added over the bodies and the gloom: spore-glow in the Wilds and the aqueduct, a cool prism shimmer in the
 * Galleries, amber torchlight in the Root-Vaults, violet and crown-gold in the Throne. Clipped to the stones, so no floor (nor any telegraph on it)
 * is ever brighter for it. It sinks to a glimmer in Quest V's smothering gloom.
 */
private fun DrawScope.drawCavernWallLight(g: GameEngine, cam: Camera, above: Boolean) {
  val u = cam.unit
  val k = (if (g.escort != null) 0.35f else 1f) * (if (above) 0.5f else 0.9f)
  val blend = if (above) BlendMode.Plus else BlendMode.SrcOver
  for (l in g.world.wallLights) if (l.zone == g.zone && cam.visible(l.pos, CavernRock.RADIUS)) {
    val c = cam.s(l.pos)
    val sway = sin(g.time * 1.1f + l.index * 1.9f)
    for (a in l.clips) {
      // Whole pixels, so neighbouring boxes neither overlap nor part.
      clipRect(round(cam.sx(a.left)), round(cam.sy(a.top)), round(cam.sx(a.right)), round(cam.sy(a.bottom))) {
        fun shine(color: Color, alpha: Float, reach: Float = 1f) = (u * CavernRock.RADIUS * reach).let { r -> drawGlowOval(c, r, r, color, alpha * k, blend) }
        when (g.zone) {
          Zone.CRYSTAL_GALLERIES -> { shine(PrismBlue, 0.2f + 0.09f * sway); shine(CrystalGlow, 0.2f - 0.09f * sway) }
          Zone.HOLLOW_THRONE -> { shine(VoidPulse, 0.24f - 0.04f * sway); shine(CrownGold, 0.2f + 0.04f * sway, reach = 0.62f) }
          Zone.PETRIFIED_VAULTS -> shine(LanternAmber, 0.26f + 0.02f * sin(g.time * 5f + l.index * 1.9f))
          else -> { shine(SporeGold, 0.22f + 0.03f * sway); shine(MushroomGlow, 0.08f - 0.03f * sway) }
        }
      }
    }
  }
}
private val PrismBlue = Color(0xFF7FC8FF)
private val CrownGold = Color(0xFFFFCF6A)
private val SporeGold = Color(0xFFE8D27A)

private val CaveEarth = Color(0xFF1E1813)
private val WallFootLine = Color(0x3A080402)

/**
 * Session 49: the Sunken Mycelium lies in black water: off the stone there is only the still canal, or, once the three Sluice-Valves have
 * drained it, a bed of wet mud. The sunken bridge shows as drowned stones until then.
 */
private fun DrawScope.drawCanal(world: World, ix: Int, iy: Int, h: Int, tl: Offset, sz: Size, u: Float) {
  if (world.canalDrained) {
    drawRect(lerp(Color(0xFF3A2E22), Color(0xFF443627), 0.5f + 0.5f * sin(ix * 0.5f - iy * 0.4f)), tl, sz)
    if ((h ushr 6) % 4 == 0) drawGlowOval(tl + Offset(u * 0.5f, u * 0.55f), u * 0.5f, u * 0.28f, Color(0xFF16201F), 0.75f)
  } else {
    drawRect(lerp(Color(0xFF0B1416), Color(0xFF0F1B1D), 0.5f + 0.5f * sin(ix * 0.7f + iy * 0.45f)), tl, sz)
    if (world.isBridgeTile(ix, iy)) drawRoundRect(Color(0xFF1C2B2B), tl + Offset(u * 0.06f, u * 0.06f), Size(u * 0.88f, u * 0.88f), CornerRadius(u * 0.14f, u * 0.14f))
    if ((h ushr 6) % 6 == 0) drawGlowOval(tl + Offset(u * 0.5f, u * 0.4f), u * 0.5f, u * 0.1f, Color(0xFF5FB8A4), 0.16f)
  }
  // The drowned foot of the stonework above, and the shade under it.
  if (world.isCryptFloor(ix, iy - 1) && !world.isBridgeTile(ix, iy)) {
    drawRect(Color(0xFF3E3A30), tl, Size(u + 1f, u * 0.26f))
    drawRect(Color(0xFF2A2720), tl + Offset(0f, u * 0.2f), Size(u + 1f, u * 0.08f))
    drawRect(Color(0x55000000), tl + Offset(0f, u * 0.28f), Size(u + 1f, u * 0.2f))
  }
}

/**
 * Bioluminescent light in the caverns: warm amber pools under the Hold's lanterns and every wall brazier, cool teal-green over the
 * mushroom clusters and violet over crystal spires. [above] adds a soft additive bloom over the bodies; the floor pass paints the pools.
 */
private fun DrawScope.drawCaveLight(g: GameEngine, cam: Camera, above: Boolean) {
  val u = cam.unit
  val k = if (above) 0.12f else 0.32f
  val flick = 0.06f * sin(g.time * 6.3f)
  if (g.zone == Zone.DEEPDELVE_HOLD) {
    for (p in g.world.holdLanterns) if (cam.visible(p, 5f)) drawGlow(cam.s(p), u * 4.2f, LanternAmber, k + flick)
    if (cam.visible(g.world.holdHearth, 6f)) drawGlow(cam.s(g.world.holdHearth), u * 5.5f, LanternAmber, k * 1.2f + flick)
  }
  for (t in g.world.torches) if (cam.visible(t, 4f)) drawGlow(cam.s(g.world.brazierFeet(t)), u * 3f, LanternAmber, k * 0.8f + flick)
  g.world.grid.forNear(cam.center.x, cam.center.y, cam.width / u / 2f + 4f, cam.height / u / 2f + 4f) { o ->
    val col = when (o.kind) {
      ObstacleKind.CAVE_MUSHROOMS -> MushroomGlow
      ObstacleKind.CAVE_CRYSTAL -> CrystalGlow
      ObstacleKind.PETRIFIED_ARCH -> LanternAmber
      else -> null
    }
    if (col != null && cam.visible(o.pos, 3f)) drawGlow(cam.s(o.pos) + Offset(0f, -u * 0.4f), u * 2.4f, col, k * (0.9f + 0.15f * sin(g.time * 1.7f + o.pos.x)))
  }
  // Session 50: the lanterns burning in the wall alcoves.
  for (w in g.world.wallProps) if (w.kind == WallPropKind.WALL_ALCOVE && w.zone == g.zone && cam.visible(w.pos, 4f)) {
    val warm = k * 1.1f + flick * sin(w.pos.x * 1.7f)
    if (!above) drawGlow(cam.s(w.pos) + Offset(0f, -u * 0.1f), u * 2.4f, LanternAmber, warm)
    // Session 79: it falls off softly over the bricks round the niche.
    drawGlowOval(cam.s(w.pos) + Offset(0f, -u * 1.25f), u * (if (above) 1.6f else 2.7f), u * (if (above) 1.4f else 2.2f), AlcoveLight, warm * 1.15f)
  }
  g.escort?.let { e -> if (g.zone == Zone.FUNGAL_WILDS) drawGlow(cam.s(e.pos), u * Deepdelve.LANTERN_RADIUS, LanternAmber, k + flick) }
}

/** How far over the wall's foot the caverns' alcoves are set: their walls are three tiles and more. */
private const val ALCOVE_LIFT = 0.42f

/** Session 50: a mine working in the cavern wall, its foot on the floor line. */
private fun DrawScope.drawWallProp(w: WallProp, c: Offset, u: Float) {
  val id = when (w.kind) {
    WallPropKind.BOARDED_SHAFT -> SpriteId.BOARDED_SHAFT
    WallPropKind.WALL_BRACE -> SpriteId.WALL_BRACE
    // Session 79: the straight-on lantern niche, let into the wall a little over its foot: no shadow on the floor, and never mirrored.
    WallPropKind.WALL_ALCOVE -> return drawAlcove(c - Offset(0f, u * ALCOVE_LIFT), u)
    WallPropKind.PICKAXE_RUBBLE -> SpriteId.PICKAXE_RUBBLE
  }
  drawGlowOval(c, u * w.kind.width * 0.52f, u * 0.26f, Color.Black, 0.5f)
  drawSprite(id, SpriteFrame(SpritePose.IDLE, facingRight = !w.mirror), c, u)
}

private var gloomRing = 0f
private var gloomVeil: Brush? = null

/** The Fungal Wilds' smothering gloom during Quest V: dark everywhere but the ring of Pip's lantern (darker still past it). */
private fun DrawScope.drawGloom(g: GameEngine, cam: Camera) {
  val e = g.escort ?: return
  val u = cam.unit
  val c = cam.s(e.pos)
  val r = Deepdelve.LANTERN_RADIUS * u
  val far = maxOf(size.width, size.height) * 1.5f
  // Session 85: rebuilt only when the screen's shape changes how much of it the lantern's ring takes up.
  if (gloomVeil == null || gloomRing != r / far) {
    gloomRing = r / far
    gloomVeil = veil(0f to Color.Transparent, gloomRing * 0.8f to Color.Transparent, gloomRing to Color(0x99060810), 1f to Color(0xE6040508))
  }
  drawVeil(gloomVeil!!, c, far)
  // The lantern's rim: where the gloom begins.
  drawCircle(LanternAmber.copy(alpha = 0.22f + 0.06f * sin(g.time * 4f)), r, c, style = Stroke(u * 0.06f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(u * 0.3f, u * 0.25f), g.time * u)))
  if (g.inGloom) drawRect(Color(0xFF3A0A12).copy(alpha = 0.18f + 0.08f * sin(g.time * 8f)))
}

/** Pip on the road: his sprite (or a stand-in) with his amber lantern and a little health bar while an ambush is on. */
private fun DrawScope.drawEscortPip(g: GameEngine, e: GameEngine.Escort, cam: Camera) {
  val u = cam.unit
  val c = cam.s(e.pos)
  shadow(c, u * 0.45f)
  val faceRight = cos(e.facing) >= 0f
  // Session 51: his Lantern Flare: up he hops with the lantern raised, a size larger and lit gold from within.
  val flare = e.flareProgress(g.time)
  drawPip(g.time, c, u, faceRight, e.walking, hop = flare?.let { LanternFlare.hop(it) } ?: 0f, scale = flare?.let { LanternFlare.scale(it) } ?: 1f, glow = flare?.let { LanternFlare.glow(it) } ?: 0f)
  if (e.ambush >= 0 || e.hp < Deepdelve.PIP_HP) {
    val w = u * 1.1f
    val top = c.y - u * 2.1f
    drawRect(Color(0xCC120C06), Offset(c.x - w / 2f, top), Size(w, u * 0.12f))
    drawRect(LanternAmber, Offset(c.x - w / 2f, top), Size(w * (e.hp / Deepdelve.PIP_HP).coerceIn(0f, 1f), u * 0.12f))
  }
}

/** Pip with his lantern, [hop] tiles off the ground, [scale] times his size, [glow] of gold light added over him (Session 51). */
private fun DrawScope.drawPip(time: Float, ground: Offset, u: Float, faceRight: Boolean, walking: Boolean, hop: Float = 0f, scale: Float = 1f, glow: Float = 0f) {
  val c = ground - Offset(0f, u * hop)
  val f = SpriteAnimation.frame(SpriteMotion(time, moving = walking, facingRight = faceRight, sinceAction = 99f, phase = 0.3f))
  if (!drawSprite(SpriteId.LAMPLIGHTER, f, c, u, scale)) drawPipFallback(c, u, time)
  if (glow > 0f) drawSprite(SpriteId.LAMPLIGHTER, f, c, u, scale, alpha = 0.75f * glow, colorFilter = FlareTint, blendMode = BlendMode.Plus)
  val lamp = c + Offset(if (faceRight) u * 0.55f else -u * 0.55f, -u * 1.25f) * scale
  drawGlow(lamp, u * (0.9f + 0.9f * glow), LanternAmber, 0.7f + 0.1f * sin(time * 9f))
  drawCircle(Color(0xFFFFF0C0), u * 0.1f, lamp)
}
private val FlareTint = ColorFilter.tint(Color(0xFFFFC24A), BlendMode.Modulate)

/** Session 51: the Lantern Flare's wave: a bloom of warm gold swelling to the edge of the knockback, and embers thrown out with it. */
private fun DrawScope.drawLanternFlare(g: GameEngine, cam: Camera) {
  val e = g.escort ?: return
  val p = e.flareProgress(g.time) ?: return
  val u = cam.unit
  val c = cam.s(e.pos)
  val fade = (1f - p) * (1f - p)
  drawGlow(c - Offset(0f, u * 0.6f), u * (1f + LanternFlare.reach(p) * 1.15f), FlareGold, 0.8f * fade)
  drawGlow(c - Offset(0f, u * 0.9f), u * (0.8f + 1.4f * p), Color(0xFFFFF6DC), 0.9f * fade)
  for (i in 0 until LanternFlare.MOTES) {
    val m = LanternFlare.mote(i, p)
    val at = c + Offset(m.offset.x, m.offset.y) * u
    drawGlow(at, u * m.size * 2.6f, FlareGold, m.alpha)
    drawGlow(at, u * m.size, Color.White, m.alpha)
  }
}

/** Session 51: Pip at the Watchpost, hopping for joy, then off through his portal. */
private fun DrawScope.drawPipFarewell(g: GameEngine, f: GameEngine.Farewell, cam: Camera) {
  val u = cam.unit
  val c = cam.s(f.pos)
  shadow(c, u * 0.45f)
  val portal = g.world.wilds(Deepdelve.PIP_PORTAL)
  val hop = if (f.walking) 0f else 0.22f * abs(sin(f.age * 7f))
  drawPip(g.time, c, u, faceRight = (if (f.walking) portal.x else g.pos.x) >= f.pos.x, walking = f.walking, hop = hop)
}

/** Pip before his sprite has loaded: a small brown mole in a hood with a lantern. */
private fun DrawScope.drawPipFallback(c: Offset, u: Float, time: Float) {
  shadow(c, u * 0.4f)
  val body = c + Offset(0f, -u * 0.45f)
  drawOval(Color(0xFF5A4232), Offset(body.x - u * 0.35f, body.y - u * 0.35f), Size(u * 0.7f, u * 0.75f))
  drawCircle(Color(0xFF6E5240), u * 0.28f, body + Offset(0f, -u * 0.45f))
  drawCircle(Color(0xFFF0A0A0), u * 0.07f, body + Offset(u * 0.22f, -u * 0.4f))
  drawGlow(body + Offset(u * 0.45f, -u * 0.1f), u * 0.6f, LanternAmber, 0.6f + 0.1f * sin(time * 9f))
}

/** While a Blight-Geode stands, violet light streams from it to Krag, who glows inside his crystal ward. */
private fun DrawScope.drawGeodeWard(g: GameEngine, cam: Camera) {
  val k = g.krag
  if (!k.alive || !g.kragWarded()) return
  val u = cam.unit
  val kc = cam.s(k.pos) + Offset(0f, -u * 1.2f)
  for (geo in g.geodes()) if (geo.alive) drawLightStream(cam.s(geo.pos) + Offset(0f, -u * 0.9f), kc, u, g.time, CrystalGlow)
  drawWardGlow(kc, u * 2.8f, g.time, CrystalGlow)
}

/** Session 52: the spike hall's four islands, laid flat among the plates (Session 59; they were drawn as raised blocks): worn flags in a thin bevelled border. */
private fun DrawScope.drawThroneIslands(g: GameEngine, cam: Camera) {
  val u = cam.unit
  val corner = CornerRadius(u * 0.12f, u * 0.12f)
  val edge = u * 0.05f
  for (i in g.world.throneIslands) {
    val mid = Vec2((i.left + i.right) / 2f, (i.top + i.bottom) / 2f)
    if (!cam.visible(mid, 4f)) continue
    val tl = Offset(cam.sx(i.left), cam.sy(i.top))
    val sz = Size(cam.sx(i.right) - tl.x, cam.sy(i.bottom) - tl.y)
    // The border: a dark joint against the plates, then a hair of light along the top and left and of shade along the bottom and right.
    drawRect(IslandMortar, tl, sz)
    drawRect(BevelLight, tl + Offset(edge, edge), Size(sz.width - edge * 2f, edge))
    drawRect(BevelLight, tl + Offset(edge, edge * 2f), Size(edge, sz.height - edge * 3f))
    drawRect(BevelShade, tl + Offset(edge * 2f, sz.height - edge * 2f), Size(sz.width - edge * 3f, edge))
    drawRect(BevelShade, tl + Offset(sz.width - edge * 2f, edge * 2f), Size(edge, sz.height - edge * 4f))
    val top = sz
    val cols = 3
    val rows = 3
    for (row in 0 until rows) for (col in 0 until cols) {
      val shift = if (row % 2 == 0) 0f else 0.35f
      val w = (top.width - u * 0.24f) / (cols + shift)
      val hgt = (top.height - u * 0.24f) / rows
      val x = tl.x + u * 0.12f + (if (col == 0) 0f else w * (col + shift))
      val wide = if (col == 0) w * (1f + shift) else w
      val tone = 0.35f + 0.13f * ((row * 5 + col * 3 + i.left.toInt()) % 5)
      val at = Offset(x + u * 0.03f, tl.y + u * 0.12f + hgt * row + u * 0.03f)
      val flag = Size(wide - u * 0.06f, hgt - u * 0.06f)
      drawRoundRect(lerp(IslandDark, IslandLight, tone), at, flag, corner)
      drawRoundRect(Color(0x1AFFF4E0), at + Offset(flag.width * 0.06f, flag.height * 0.06f), Size(flag.width * 0.86f, flag.height * 0.42f), CornerRadius(u * 0.12f, u * 0.12f))
    }
    // Moss in the joints, as on the floor about it.
    for (k in 0 until 7) {
      val h = (i.left.toInt() * 31 + i.top.toInt() * 17 + k * 57) % 100
      val at = tl + Offset(top.width * (0.08f + 0.84f * h / 100f), top.height * (0.1f + 0.8f * ((h * 7 + k * 13) % 100) / 100f))
      drawGlowOval(at, u * (0.3f + 0.03f * k), u * (0.18f + 0.02f * k), CaveMoss, 0.4f)
    }
    drawGlow(cam.s(mid), u * 1.9f, CrystalGlow, 0.12f)
  }
}
private val BevelLight = Color(0x40FFF0E0)
private val BevelShade = Color(0x59080408)
private val IslandMortar = Color(0xFF4A404E)
private val IslandDark = Color(0xFF6E6374)
private val IslandLight = Color(0xFF94889A)

/** Session 49: while a Void-Root Tendril stands its light streams to Matriarch Vespera, asleep behind her ward. */
private fun DrawScope.drawTendrilWard(g: GameEngine, cam: Camera) {
  val v = g.vespera
  if (!v.alive || !g.vesperaWarded()) return
  val u = cam.unit
  val vc = cam.s(v.pos) + Offset(0f, -u * 1.5f)
  for (t in g.tendrils()) if (t.alive) drawLightStream(cam.s(t.pos) + Offset(0f, -u * 1.4f), vc, u, g.time, MushroomGlow)
  drawWardGlow(vc, u * 3.2f, g.time, MushroomGlow)
}

/** Motes of light drifting from [from] to [to] (a particle stream, never a drawn beam); only those on screen are drawn. */
private fun DrawScope.drawLightStream(from: Offset, to: Offset, u: Float, time: Float, color: Color) {
  val d = to - from
  val n = (d.getDistance() / (u * 0.55f)).toInt().coerceIn(6, 90)
  val side = d.getDistance().let { if (it < 1f) Offset.Zero else Offset(-d.y / it, d.x / it) }
  for (i in 0 until n) {
    val p = (i.toFloat() / n + time * 1.6f * u / (d.getDistance() + 1f)).let { it - floor(it) }
    val at = from + d * p + side * (u * 0.16f * sin(p * 21f + time * 2f + i))
    if (at.x < -u || at.y < -u || at.x > size.width + u || at.y > size.height + u) continue
    val a = sin(p * PI.toFloat()).coerceAtLeast(0.25f)
    drawGlow(at, u * 0.3f, color, 0.4f * a)
    drawCircle(Color.White, u * 0.04f, at, alpha = 0.6f * a)
  }
}

/** A soft breathing bubble of light, with motes circling its edge. */
private fun DrawScope.drawWardGlow(c: Offset, r: Float, time: Float, color: Color) {
  drawGlow(c, r * (1.15f + 0.04f * sin(time * 2.2f)), color, 0.4f)
  for (i in 0 until 14) {
    val a = i * 0.449f + time * 0.7f
    drawGlow(c + Offset(cos(a) * r * 0.92f, sin(a) * r * 0.78f), r * 0.1f, color, 0.55f + 0.25f * sin(time * 3f + i))
  }
}
