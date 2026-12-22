package com.example.froddom.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.froddom.engine.Area
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.FloorTrap
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hazard
import com.example.froddom.engine.TrapKind
import com.example.froddom.engine.TrapPhase
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.VoidWave
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.froddom.engine.HedgePiece
import com.example.froddom.engine.SpritePose
import com.example.froddom.engine.Traps
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

/*
 * Session 39: the timed floor traps and Vane's new telegraphs, all drawn in code from the Abbey's iron and the Foundry's fire (no new
 * sprites; Session 41 inks the spike grates and adds the Guillotine Cleaver from raw_sprites/trial_traps.png): spike grates, fire-jet lanes (their braziers are the Session 32 sprite), Sanctified Judgment Circles, Void-Lantern
 * Waves, the Blight-Shield Ward and the Acolytes' channelling beams.
 */

private val GrateIron = Color(0xFF2C2A2E)
private val GrateBar = Color(0xFF55525A)
private val GrateRim = Color(0xFF7A7480)
private val SpikeSteel = Color(0xFFD8D4DE)
private val SpikeShade = Color(0xFF8C8696)
private val WarnAmber = Color(0xFFFFB347)
private val Scorch = Color(0xFF2A1A12)
private val VoidViolet = Color(0xFF9B3ACF)
private val VoidPale = Color(0xFFE4C8FF)
private val Sanctified = Color(0xFFFFE08A)
internal val RiftViolet = Color(0xFFC77DFF)

/** Whether the lane of a fire jet runs up/down (its brazier above or below the box) rather than across. */
private fun FloorTrap.vertical(): Boolean = nozzle?.let { it.y < box.top || it.y > box.bottom } ?: false

/** Every trap on screen, on the ground layer (under the bodies). */
internal fun DrawScope.drawTraps(g: GameEngine, cam: Camera) {
  drawTrackGrooves(g, cam) // Session 60
  for (t in g.world.traps) {
    if (!cam.visible(t.center, max(t.box.right - t.box.left, t.box.bottom - t.box.top) / 2f + 2f)) continue
    when (t.kind) {
      TrapKind.SPIKES -> if (!drawInkedGrate(t, cam, g.time)) drawSpikeGrate(t, cam, g.time)
      TrapKind.FIRE_JET -> drawFireLane(t, cam, g.time)
      TrapKind.CLEAVER -> drawCleaverSlot(t, cam, g.time)
    }
  }
  if (g.zone == Zone.INQUISITORS_COURT) drawPlazaKerb(cam)
  // Session 41: a bleeding hero leaves drops of blood behind (only while moving, when the Bleed bites).
  if (g.bleeding && !g.heroDead && g.walking) {
    val u = cam.unit
    for (k in 0 until 3) {
      val f = (g.time * 2.2f + k / 3f) % 1f
      val at = cam.s(g.pos) + Offset(sin(k * 2.4f + g.time) * u * 0.25f, u * 0.12f - u * 0.6f * (1f - f))
      drawCircle(BloodRed, u * 0.05f * (1f - f * 0.4f), at, alpha = 0.9f)
    }
  }
}

private val BloodRed = Color(0xFF8E1414)

/** Session 42: the Court's two checkerboard plazas (stage 1 under the hall, stage 2 with its landings before the gate). */
private val courtPlazas: List<Area> = listOf(
  Area(World.COURT_X + Traps.PLAZA1_LEFT, Traps.PLAZA1_TOP, World.COURT_X + Traps.PLAZA1_LEFT + Traps.PLAZA1_SIZE, Traps.PLAZA1_TOP + Traps.PLAZA1_SIZE),
  Area(World.COURT_X + Traps.APPROACH_LEFT, Traps.PLAZA_TOP, World.COURT_X + Traps.APPROACH_RIGHT, Traps.PLAZA_TOP + Traps.PLAZA_ACROSS * Traps.PLATE),
)

/**
 * Session 41: the hedge along the south edge of the Court's checkerboard plaza would stand in front of its last row of grates and
 * hide it (the plazas are only a few tiles deep), so it is left out and a low stone kerb ([drawPlazaKerb]) marks that edge instead.
 * Session 42: the same for both plazas of the dog-leg.
 */
internal fun hidesCourtPlaza(p: HedgePiece): Boolean {
  if (p.deep) return false
  return courtPlazas.any { c ->
    val south = c.bottom
    p.feet.x > c.left - 0.3f && p.feet.x < c.right + 0.6f && p.feet.y > south - 0.45f && p.feet.y < south + 0.9f
  }
}

private val KerbStone = Color(0xFF8D877C)
private val KerbShade = Color(0xFF4E4A44)

/** The low stone kerb along the south edge of each of the Court's plazas, in place of the hedge ([hidesCourtPlaza]). */
private fun DrawScope.drawPlazaKerb(cam: Camera) {
  val u = cam.unit
  for (c in courtPlazas) {
    val y = c.bottom
    if (!cam.visible(Vec2((c.left + c.right) / 2f, y), c.right - c.left)) continue
    val a = cam.s(Vec2(c.left - 0.05f, y))
    val b = cam.s(Vec2(c.right + 0.15f, y))
    drawRect(KerbShade, Offset(a.x, a.y), Size(b.x - a.x, u * 0.34f))
    drawRect(KerbStone, Offset(a.x, a.y), Size(b.x - a.x, u * 0.2f))
    var x = a.x
    while (x < b.x) {
      drawLine(KerbShade, Offset(x, a.y), Offset(x, a.y + u * 0.2f), u * 0.03f)
      x += u * 0.55f
    }
  }
}

/** The braziers that feed the fire jets, as y-sorted bodies (the Session 32 sprite; it roars while the jet runs). */
internal fun trapBodies(g: GameEngine, cam: Camera, into: MutableList<Pair<Float, DrawScope.() -> Unit>>) {
  for (t in g.world.traps) {
    // Session 41: a Guillotine Cleaver's blade hangs over its slot as a body, sorted at the slot's south edge.
    if (t.kind == TrapKind.CLEAVER) {
      if (cam.visible(t.center, 3f)) into += t.box.bottom to { drawCleaverBlade(t, cam, g.time) }
      continue
    }
    val n = t.nozzle ?: continue
    if (!cam.visible(n)) continue
    into += n.y to { drawBrazier(cam.s(n), cam.unit, g.time * (if (t.phaseAt(g.time) == TrapPhase.ACTIVE) 2.2f else 1f), n.x) }
  }
}

/** The code-drawn stand-in for a spike plate until its sprites load: plain iron in every phase (Session 43: no amber or red washes). */
private fun DrawScope.drawSpikeGrate(t: FloorTrap, cam: Camera, time: Float) {
  val u = cam.unit
  val phase = t.phaseAt(time)
  val shake = Offset(PlateLook.jitter(phase, time, t.col + t.row * 3) * 1.5f * density, 0f)
  val grow = PlateLook.scale(phase)
  val c = cam.s(t.center)
  val half = Size((t.width * u) * grow / 2f, (t.height * u) * grow / 2f)
  val tl = c - Offset(half.width, half.height) + shake
  val br = c + Offset(half.width, half.height) + shake
  val size = Size(br.x - tl.x, br.y - tl.y)
  drawRect(GrateIron, tl, size)
  // Cross-hatched iron bars, half a tile apart.
  val step = u * 0.5f
  var x = tl.x + step * 0.5f
  while (x < br.x) { drawLine(GrateBar, Offset(x, tl.y), Offset(x, br.y), u * 0.06f); x += step }
  var y = tl.y + step * 0.5f
  while (y < br.y) { drawLine(GrateBar, Offset(tl.x, y), Offset(br.x, y), u * 0.06f); y += step }
  drawRect(GrateRim, tl, size, style = Stroke(u * 0.06f))
  if (phase != TrapPhase.ACTIVE) return
  // Exposed: the full forest of steel.
  val h = u * 0.55f
  val w = u * 0.13f
  var row = 0
  y = tl.y + step
  while (y <= br.y + 0.1f) {
    x = tl.x + step * (if (row % 2 == 0) 0.5f else 1f)
    while (x < br.x) {
      val spike = Path().apply { moveTo(x - w, y); lineTo(x, y - h); lineTo(x + w, y); close() }
      drawPath(spike, SpikeShade)
      val lit = Path().apply { moveTo(x - w * 0.15f, y); lineTo(x, y - h); lineTo(x + w, y); close() }
      drawPath(lit, SpikeSteel)
      x += step
    }
    y += step
    row++
  }
}

private fun DrawScope.drawFireLane(t: FloorTrap, cam: Camera, time: Float) {
  val u = cam.unit
  val phase = t.phaseAt(time)
  val p = t.phaseProgress(time)
  val tl = cam.s(Vec2(t.box.left, t.box.top))
  val br = cam.s(Vec2(t.box.right, t.box.bottom))
  val size = Size(br.x - tl.x, br.y - tl.y)
  val vertical = t.vertical()
  // Session 40: the lane is a row of hand-inked ember grates (their coals pulse with the jet); before they load, scorched flags.
  val grated = drawEmberGrates(t, cam, time, vertical)
  if (!grated) drawRect(Scorch.copy(alpha = 0.45f), tl, size)
  val from = t.nozzle?.let { cam.s(it) } ?: Offset(tl.x, (tl.y + br.y) / 2f)
  val length = if (vertical) size.height else size.width
  val forward = if (vertical) (if (from.y < tl.y) 1f else -1f) else (if (from.x < tl.x) 1f else -1f)
  fun along(f: Float, side: Float = 0f): Offset =
    if (vertical) Offset((tl.x + br.x) / 2f + side, (if (forward > 0) tl.y else br.y) + forward * length * f)
    else Offset((if (forward > 0) tl.x else br.x) + forward * length * f, (tl.y + br.y) / 2f + side)
  when (phase) {
    TrapPhase.SAFE -> drawRect(WarnAmber.copy(alpha = 0.12f), tl, size, style = Stroke(u * 0.04f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(u * 0.2f, u * 0.25f))))
    TrapPhase.WARNING -> {
      // Amber sparks gather at the nozzle and race down the lane, its edges dashed amber.
      drawRect(WarnAmber.copy(alpha = 0.15f + 0.2f * p), tl, size)
      drawRect(WarnAmber, tl, size, style = Stroke(u * 0.07f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(u * 0.3f, u * 0.2f), time * u * 3f)))
      drawGlow(from, u * (0.4f + 0.5f * p), WarnAmber, 0.5f)
      for (k in 0 until 9) {
        val f = ((time * 1.6f + k / 9f) % 1f) * p
        val side = sin(k * 2.3f + time * 6f) * u * 0.35f
        drawCircle(Color(0xFFFFE08A), u * 0.05f, along(f, side), alpha = 0.9f)
      }
    }
    TrapPhase.ACTIVE -> {
      val fade = ((1f - p) / 0.15f).coerceIn(0f, 1f)
      drawRect(Color(0xFFFF6A1A).copy(alpha = 0.38f * fade), tl, size)
      drawGlow(Offset((tl.x + br.x) / 2f, (tl.y + br.y) / 2f), length * 0.55f, Color(0xFFFF8A2A), 0.35f * fade)
      val n = (length / (u * 0.55f)).toInt().coerceIn(2, 24)
      val reach = (p / 0.12f).coerceAtMost(1f)
      for (i in 0 until n) {
        val f = (i + 0.5f) / n
        if (f > reach) break
        drawFlame(along(f, sin(i * 1.7f + time * 9f) * u * 0.12f) + Offset(0f, u * 0.25f), u * (0.75f + 0.2f * sin(time * 11f + i)) * fade, time + i * 0.37f)
      }
    }
  }
}

// ============================================================== Session 41: inked grates and the Guillotine Cleaver

/**
 * Session 43: how a 2 × 2 spike plate is drawn in each phase of its heavy mechanical cycle. No colour washes in any phase: SAFE is the
 * retracted plate as painted (dark weathered stone and iron), WARNING the cracked warn plate shivering by ±[WARN_JITTER] px (dp), and
 * EXPOSED the extended plate [EXPOSED_SCALE]× larger over a soft dark drop shadow, so the barbs stand up out of the floor.
 */
internal object PlateLook {
  const val EXPOSED_SCALE = 1.12f
  const val WARN_JITTER = 1.5f
  /** The drop shadow under exposed spikes: its offset (tiles, down and right) and darkness. */
  const val SHADOW_OFFSET = 0.07f
  const val SHADOW_ALPHA = 0.4f

  fun scale(phase: TrapPhase): Float = if (phase == TrapPhase.ACTIVE) EXPOSED_SCALE else 1f

  /** The warning shiver, −1..1 (times [WARN_JITTER] dp); 0 outside the warning. A rough ratchet, not a smooth wobble. */
  fun jitter(phase: TrapPhase, time: Float, seed: Int): Float {
    if (phase != TrapPhase.WARNING) return 0f
    val tick = floor(time * 30f).toInt() + seed * 7
    return when (tick.mod(4)) { 0 -> 1f; 1 -> -0.4f; 2 -> -1f; else -> 0.4f }
  }

  /** The colour wash laid over a plate in [phase]: none, ever (Session 41's amber and red washes confused playtesters). */
  fun washAlpha(@Suppress("UNUSED_PARAMETER") phase: TrapPhase): Float = 0f
}

private val PlateShadow = androidx.compose.ui.graphics.ColorFilter.tint(Color.Black, androidx.compose.ui.graphics.BlendMode.SrcIn)

/**
 * A 2 × 2 spike plate from raw_sprites/trial_traps.png (Session 43; a wider box is cut into squares along its longer side), drawn as
 * [PlateLook] says: retracted, the shivering warn plate, or the exposed spikes popped up 1.12× over their drop shadow. Returns false,
 * drawing nothing, until the frames have loaded (the code-drawn plate stands in).
 */
private fun DrawScope.drawInkedGrate(t: FloorTrap, cam: Camera, time: Float): Boolean {
  val phase = t.phaseAt(time)
  val u = cam.unit
  val tl = cam.s(Vec2(t.box.left, t.box.top))
  val br = cam.s(Vec2(t.box.right, t.box.bottom))
  val w = br.x - tl.x
  val h = br.y - tl.y
  val across = w >= h
  val n = (if (across) w / h else h / w).let { kotlin.math.round(it).toInt().coerceAtLeast(1) }
  val cw = if (across) w / n else w
  val ch = if (across) h else h / n
  val shake = Offset(PlateLook.jitter(phase, time, t.col + t.row * 3) * PlateLook.WARN_JITTER * density, 0f)
  val grow = PlateLook.scale(phase)
  val sprite = HazardArt.spikes(phase)
  for (k in 0 until n) {
    val cell = if (across) Offset(tl.x + k * cw, tl.y) else Offset(tl.x, tl.y + k * ch)
    // Overlap neighbours by a hair so no seam of floor shows between plates.
    val size = Size(cw * grow * 1.02f, ch * grow * 1.02f)
    val at = cell + shake - Offset((size.width - cw) / 2f, (size.height - ch) / 2f)
    if (phase == TrapPhase.ACTIVE) {
      // The plate's iron bed stays where it was; the spikes stand up out of it over their own shadow.
      if (!drawDecalRect(SpriteId.TRAP_SPIKES_RETRACTED, cell, Size(cw * 1.02f, ch * 1.02f))) return false
      drawDecalRect(sprite, at + Offset(u * PlateLook.SHADOW_OFFSET, u * PlateLook.SHADOW_OFFSET * 1.4f), size, PlateLook.SHADOW_ALPHA, PlateShadow)
    }
    if (!drawDecalRect(sprite, at, size)) return false
  }
  return true
}

private val SlotIron = Color(0xFF1B1A1D)
private val SlotRim = Color(0xFF55505A)
private val SlotRivet = Color(0xFF8A8290)
private val BladeShadow = Color(0xFF07050A)

/** Whether a cleaver's slot runs north–south on screen (across a west → east way through) rather than east–west. */
private fun FloorTrap.slotUpright(): Boolean = height > width

/**
 * How high a cleaver's blade hangs above its slot (tiles) at [time]: at rest 1.1 tiles up; through the 1.2 s telegraph (Session 43) it is
 * winched up to 2.1 (easing out, so it hangs there a moment); the impact drops it onto the slot in the first 0.07 s and holds it
 * there; the next rest lifts it back over half a second.
 */
internal fun cleaverHeight(t: FloorTrap, time: Float): Float {
  val p = t.phaseProgress(time)
  return when (t.phaseAt(time)) {
    TrapPhase.SAFE -> {
      val s = p * t.timing.safe
      if (s < CLEAVER_LIFT) CLEAVER_REST_HEIGHT * smooth(s / CLEAVER_LIFT) else CLEAVER_REST_HEIGHT
    }
    TrapPhase.WARNING -> CLEAVER_REST_HEIGHT + (CLEAVER_RAISED - CLEAVER_REST_HEIGHT) * (1f - (1f - p) * (1f - p))
    TrapPhase.ACTIVE -> {
      val s = p * t.timing.active
      if (s < CLEAVER_FALL) CLEAVER_RAISED * (1f - (s / CLEAVER_FALL) * (s / CLEAVER_FALL)) else 0f
    }
  }
}

internal const val CLEAVER_REST_HEIGHT = 1.1f
internal const val CLEAVER_RAISED = 2.1f
internal const val CLEAVER_FALL = 0.07f
private const val CLEAVER_LIFT = 0.5f

private fun smooth(x: Float): Float = x.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

/**
 * The cleaver's ground layer: a dark iron track slot with a riveted rim and a groove, the blade's drop-shadow on it (deepening and
 * tightening as the blade is winched up in telegraph, a red warning wash over the slot), and on impact a burst of sparks and grit.
 */
private fun DrawScope.drawCleaverSlot(t: FloorTrap, cam: Camera, time: Float) {
  val u = cam.unit
  val phase = t.phaseAt(time)
  val p = t.phaseProgress(time)
  val tl = cam.s(Vec2(t.box.left, t.box.top))
  val br = cam.s(Vec2(t.box.right, t.box.bottom))
  val size = Size(br.x - tl.x, br.y - tl.y)
  val c = Offset((tl.x + br.x) / 2f, (tl.y + br.y) / 2f)
  val upright = t.slotUpright()
  drawRect(SlotIron, tl, size)
  drawRect(SlotRim, tl, size, style = Stroke(u * 0.07f))
  // The groove the blade's edge lands in.
  if (upright) drawLine(Color.Black, Offset(c.x, tl.y + u * 0.1f), Offset(c.x, br.y - u * 0.1f), u * 0.12f)
  else drawLine(Color.Black, Offset(tl.x + u * 0.1f, c.y), Offset(br.x - u * 0.1f, c.y), u * 0.12f)
  // Rivets down both rims.
  val long = if (upright) size.height else size.width
  val n = (long / (u * 0.45f)).toInt().coerceIn(2, 16)
  for (i in 0..n) {
    val f = i / n.toFloat()
    val a = if (upright) Offset(tl.x + u * 0.1f, tl.y + size.height * f) else Offset(tl.x + size.width * f, tl.y + u * 0.1f)
    val b = if (upright) Offset(br.x - u * 0.1f, tl.y + size.height * f) else Offset(tl.x + size.width * f, br.y - u * 0.1f)
    drawCircle(SlotRivet, u * 0.035f, a)
    drawCircle(SlotRivet, u * 0.035f, b)
  }
  // The blade's shadow: a soft bar along the slot, darkest just before the drop.
  val height = cleaverHeight(t, time)
  val dark = when (phase) {
    TrapPhase.SAFE -> 0.28f
    TrapPhase.WARNING -> 0.3f + 0.4f * p
    TrapPhase.ACTIVE -> 0.75f
  }
  val spread = 1f + 0.18f * height
  val sw = (if (upright) u * 0.55f else size.width * 0.92f) * spread
  val sh = (if (upright) size.height * 0.92f else u * 0.55f) * spread
  drawOval(BladeShadow.copy(alpha = dark), Offset(c.x - sw / 2f, c.y - sh / 2f), Size(sw, sh))
  // Session 43: no warning wash; the blade winched high and its shadow darkening and tightening on the slot are the telegraph.
  if (phase == TrapPhase.ACTIVE) {
    val s = p * t.timing.active
    if (s >= CLEAVER_FALL && s < CLEAVER_FALL + 0.3f) {
      val f = (s - CLEAVER_FALL) / 0.3f
      // Session 43: a few subtle steel sparks where the edge bites, no warm flash.
      for (k in 0 until 6) {
        val along = (k / 5f - 0.5f) * (if (upright) size.height else size.width) * 0.9f
        val base = if (upright) Offset(c.x, c.y + along) else Offset(c.x + along, c.y)
        val dir = if (k % 2 == 0) 1f else -1f
        val spark = base + (if (upright) Offset(dir * u * 0.9f * f, -u * 0.5f * f * (1f - f)) else Offset(sin(k * 2.1f) * u * 0.3f * f, -u * 0.9f * f * (1f - f) + dir * u * 0.25f * f))
        drawCircle(Color(0xFFE6ECF2), u * 0.035f * (1f - f), spark)
      }
      drawGlowOval(c, sw * 0.5f, sh * 0.5f, Color(0xFFC8D0D8), 0.2f * (1f - f))
    }
  }
}

/**
 * The cleaver's blade, as a body (Session 43: the sprite is cut to the bare notched blade, no chains, and nothing is drawn above it): [cleaverHeight] above the slot, swaying a hair at rest and shivering in telegraph.
 * Over an upright slot (a west → east way through) it is drawn sheared and narrowed, its edge running along the slot as if seen
 * from the side; over a level slot it hangs face-on (a wide cellar slot gets two blades side by side).
 */
private fun DrawScope.drawCleaverBlade(t: FloorTrap, cam: Camera, time: Float) {
  val name = SpriteId.TRAP_CLEAVER.frameName(SpritePose.IDLE)
  val img = SpriteBank.images[name]
  val meta = SpriteManifest.frames[name]
  val u = cam.unit
  val phase = t.phaseAt(time)
  val c = cam.s(t.center)
  val height = cleaverHeight(t, time)
  val shiver = when (phase) {
    TrapPhase.WARNING -> sin(time * 55f) * u * 0.03f
    TrapPhase.SAFE -> sin(time * 1.3f + t.center.x) * u * 0.02f
    TrapPhase.ACTIVE -> 0f
  }
  val upright = t.slotUpright()
  val long = (if (upright) t.height else t.width) * u
  val blades = if (upright) 1 else kotlin.math.round(t.width / 2.4f).toInt().coerceAtLeast(1)
  if (img == null || meta == null) {
    // Not loaded yet: a plain steel slab (Session 43: no chains or gantry, only the blade).
    val bw = if (upright) u * 0.35f else long / blades * 0.9f
    for (k in 0 until blades) {
      val x = if (upright) c.x else c.x - long / 2f + long * (k + 0.5f) / blades
      val y = c.y - height * u
      drawRect(Color(0xFFB8B4BC), Offset(x - bw / 2f, y - u * 0.6f), Size(bw, u * 0.6f))
    }
    return
  }
  for (k in 0 until blades) {
    val foot = if (upright) Offset(c.x + shiver, c.y - height * u)
    else Offset(c.x - long / 2f + long * (k + 0.5f) / blades + shiver, c.y - height * u)
    val width = if (upright) long * 1.05f else long / blades * 1.02f
    val s = width / meta.width
    withTransform({
      translate(foot.x, foot.y)
      if (upright) {
        // Shear the blade so its edge follows the slot from top to bottom, and narrow it: it hangs edge-on to the camera.
        val m = androidx.compose.ui.graphics.Matrix()
        m.values[androidx.compose.ui.graphics.Matrix.ScaleX] = 0.38f
        m.values[androidx.compose.ui.graphics.Matrix.SkewY] = 0.92f
        transform(m)
      }
    }) {
      drawImage(
        img, IntOffset.Zero, IntSize(meta.width, meta.height),
        IntOffset((-meta.anchorX * s).roundToInt(), (-meta.anchorY * s).roundToInt()),
        IntSize((meta.width * s).roundToInt().coerceAtLeast(1), (meta.height * s).roundToInt().coerceAtLeast(1)),
        filterQuality = FilterQuality.Medium,
      )
    }
  }
}

/** Vane's Sanctified Judgment Circle: a golden ring that glows brighter for its 1.5 s fuse, then erupts in a pillar of light. */
internal fun DrawScope.drawJudgmentCircle(h: Hazard, cam: Camera, time: Float) {
  // Session 40: drawn on the inked rune disc once it has loaded; the code-drawn circle below is the stand-in.
  if (drawRuneCircle(h, cam, time)) return
  val u = cam.unit
  val c = cam.s(h.pos)
  val r = h.radius * u
  val age = h.age
  if (age < GameEngine.CIRCLE_FUSE) {
    val p = age / GameEngine.CIRCLE_FUSE
    drawCircle(Sanctified.copy(alpha = 0.1f + 0.28f * p), r, c)
    drawCircle(Color(0xFFFFF6D0).copy(alpha = 0.7f), r * p, c, style = Stroke(u * 0.06f))
    drawCircle(Sanctified, r, c, style = Stroke(u * (0.05f + 0.06f * p), pathEffect = PathEffect.dashPathEffect(floatArrayOf(u * 0.35f, u * 0.2f), -time * u * 2f)))
    // Runes round the rim.
    for (i in 0 until 8) {
      val a = i / 8f * 2f * PI.toFloat() + time * 0.6f
      val q = c + Offset(cos(a), sin(a) * 0.9f) * (r * 0.82f)
      drawLine(Sanctified.copy(alpha = 0.5f + 0.5f * p), q - Offset(0f, u * 0.12f), q + Offset(0f, u * 0.12f), u * 0.05f)
      drawLine(Sanctified.copy(alpha = 0.5f + 0.5f * p), q - Offset(u * 0.08f, 0f), q + Offset(u * 0.08f, 0f), u * 0.05f)
    }
  } else {
    val f = (h.timeLeft / GameEngine.CIRCLE_AFTER).coerceIn(0f, 1f)
    drawCircle(Color(0xFFFFF6D0).copy(alpha = 0.6f * f), r, c)
    drawGlow(c + Offset(0f, -u * 1.2f), r * 1.3f, Sanctified, 0.6f * f)
    drawRect(Color(0xFFFFF6D0).copy(alpha = 0.5f * f), Offset(c.x - r * 0.35f, c.y - u * 4f), Size(r * 0.7f, u * 4f))
  }
}

/**
 * Vane's Void-Lantern Wave: a line of violet lanterns wall to wall, glowing in place for its fuse and then sweeping across the Court,
 * the safe gaps marked by unlit stretches with pale-gold brackets.
 */
internal fun DrawScope.drawVoidWave(h: Hazard, cam: Camera, time: Float) {
  val s = h.sweep ?: return
  val u = cam.unit
  val age = h.age
  val armed = age >= VoidWave.FUSE
  val front = VoidWave.front(s, age)
  fun at(along: Float, across: Float) = cam.s(if (s.alongX) Vec2(along, across) else Vec2(across, along))
  // The swath it has already swept, faintly bruised.
  if (armed) {
    val a = at(s.from, s.spanLo)
    val b = at(front, s.spanHi)
    drawRect(VoidViolet.copy(alpha = 0.08f), Offset(minOf(a.x, b.x), minOf(a.y, b.y)), Size(kotlin.math.abs(b.x - a.x), kotlin.math.abs(b.y - a.y)))
  }
  val glow = if (armed) 1f else 0.35f + 0.35f * (age / VoidWave.FUSE)
  // The front: a violet band with lanterns every 0.9 tiles, broken at the gaps.
  var across = s.spanLo + 0.45f
  while (across < s.spanHi) {
    if (!VoidWave.inGap(s, across)) {
      val c = at(front, across)
      drawGlow(c, u * 0.7f, VoidViolet, 0.35f * glow)
      drawCircle(VoidPale.copy(alpha = glow), u * 0.17f * (0.9f + 0.1f * sin(time * 8f + across)), c)
      drawCircle(VoidViolet, u * 0.17f, c, style = Stroke(u * 0.05f))
    }
    across += 0.9f
  }
  for (gap in s.gaps) {
    val lo = gap - VoidWave.GAP_WIDTH / 2f
    val hi = gap + VoidWave.GAP_WIDTH / 2f
    for (edge in floatArrayOf(lo, hi)) {
      val c = at(front, edge)
      drawCircle(Sanctified.copy(alpha = 0.85f), u * 0.12f, c)
    }
    drawLine(Sanctified.copy(alpha = 0.45f), at(front, lo), at(front, hi), u * 0.05f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(u * 0.18f, u * 0.14f)))
  }
}

/** The Blight-Shield Ward round Vane while his Acolytes live, and the violet channelling beams that feed it. */
internal fun DrawScope.drawVaneWard(g: GameEngine, cam: Camera) {
  val u = cam.unit
  for (v in g.enemies) {
    if (v.type != EnemyType.INQUISITOR_VANE || !v.alive || !v.wardUp || v.veiled) continue
    val vc = cam.s(v.pos) + Offset(0f, -u * 1.0f)
    for (a in g.liveAcolytes()) {
      val ac = cam.s(a.pos) + Offset(0f, -u * 1.0f)
      drawLine(VoidViolet.copy(alpha = 0.55f), ac, vc, u * (0.12f + 0.04f * sin(g.time * 9f + a.id)))
      drawLine(VoidPale.copy(alpha = 0.7f), ac, vc, u * 0.035f)
    }
    val pulse = 1f + 0.05f * sin(g.time * 4f)
    drawGlow(vc, u * 2.1f * pulse, VoidViolet, 0.3f)
    drawCircle(VoidPale.copy(alpha = 0.55f), u * 1.6f * pulse, vc, style = Stroke(u * 0.06f))
    drawCircle(VoidViolet.copy(alpha = 0.6f), u * 1.6f * pulse, vc, style = Stroke(u * 0.12f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(u * 0.4f, u * 0.25f), g.time * u * 2f)))
  }
}

/** A Mirror Projection or Shadow Clone: a translucent violet double of Vane. */
internal fun isVaneDouble(e: Enemy): Boolean = e.type == EnemyType.VANE_SHADOW || e.type == EnemyType.VANE_MIRROR
