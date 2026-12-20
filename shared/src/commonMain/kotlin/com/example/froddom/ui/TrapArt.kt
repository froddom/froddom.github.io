package com.example.froddom.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.FloorTrap
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hazard
import com.example.froddom.engine.TrapKind
import com.example.froddom.engine.TrapPhase
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.VoidWave
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/*
 * Session 39: the timed floor traps and Vane's new telegraphs, all drawn in code from the Abbey's iron and the Foundry's fire (no new
 * sprites): spike grates, fire-jet lanes (their braziers are the Session 32 sprite), Sanctified Judgment Circles, Void-Lantern
 * Waves, the Blight-Shield Ward and the Acolytes' channelling beams.
 */

private val GrateIron = Color(0xFF2C2A2E)
private val GrateBar = Color(0xFF55525A)
private val GrateRim = Color(0xFF7A7480)
private val SpikeSteel = Color(0xFFD8D4DE)
private val SpikeShade = Color(0xFF8C8696)
private val WarnAmber = Color(0xFFFFB347)
private val WarnRed = Color(0xFFE0442A)
private val Scorch = Color(0xFF2A1A12)
private val VoidViolet = Color(0xFF9B3ACF)
private val VoidPale = Color(0xFFE4C8FF)
private val Sanctified = Color(0xFFFFE08A)
internal val RiftViolet = Color(0xFFC77DFF)

/** Whether the lane of a fire jet runs up/down (its brazier above or below the box) rather than across. */
private fun FloorTrap.vertical(): Boolean = nozzle?.let { it.y < box.top || it.y > box.bottom } ?: false

/** Every trap on screen, on the ground layer (under the bodies). */
internal fun DrawScope.drawTraps(g: GameEngine, cam: Camera) {
  for (t in g.world.traps) {
    if (!cam.visible(t.center, max(t.box.right - t.box.left, t.box.bottom - t.box.top) / 2f + 2f)) continue
    when (t.kind) {
      TrapKind.SPIKES -> drawSpikeGrate(t, cam, g.time)
      TrapKind.FIRE_JET -> drawFireLane(t, cam, g.time)
    }
  }
}

/** The braziers that feed the fire jets, as y-sorted bodies (the Session 32 sprite; it roars while the jet runs). */
internal fun trapBodies(g: GameEngine, cam: Camera, into: MutableList<Pair<Float, DrawScope.() -> Unit>>) {
  for (t in g.world.traps) {
    val n = t.nozzle ?: continue
    if (!cam.visible(n)) continue
    into += n.y to { drawBrazier(cam.s(n), cam.unit, g.time * (if (t.phaseAt(g.time) == TrapPhase.ACTIVE) 2.2f else 1f), n.x) }
  }
}

private fun DrawScope.drawSpikeGrate(t: FloorTrap, cam: Camera, time: Float) {
  val u = cam.unit
  val phase = t.phaseAt(time)
  val p = t.phaseProgress(time)
  // A warning tremor: the whole plate shivers.
  val shake = if (phase == TrapPhase.WARNING) Offset(sin(time * 70f) * u * 0.035f * (0.4f + p), 0f) else Offset.Zero
  val tl = cam.s(Vec2(t.box.left, t.box.top)) + shake
  val br = cam.s(Vec2(t.box.right, t.box.bottom)) + shake
  val size = Size(br.x - tl.x, br.y - tl.y)
  drawRect(GrateIron, tl, size)
  // Cross-hatched iron bars, half a tile apart.
  val step = u * 0.5f
  var x = tl.x + step * 0.5f
  while (x < br.x) { drawLine(GrateBar, Offset(x, tl.y), Offset(x, br.y), u * 0.06f); x += step }
  var y = tl.y + step * 0.5f
  while (y < br.y) { drawLine(GrateBar, Offset(tl.x, y), Offset(br.x, y), u * 0.06f); y += step }
  val rim = when (phase) {
    TrapPhase.SAFE -> GrateRim
    TrapPhase.WARNING -> lerp(WarnAmber, WarnRed, p)
    TrapPhase.ACTIVE -> WarnRed
  }
  drawRect(rim, tl, size, style = Stroke(u * (if (phase == TrapPhase.SAFE) 0.06f else 0.1f)))
  // Spikes: tips peeking through in the tremor, then the full forest of steel.
  val up = when (phase) {
    TrapPhase.SAFE -> 0f
    TrapPhase.WARNING -> 0.18f * p
    TrapPhase.ACTIVE -> (p / 0.08f).coerceAtMost(1f) * ((1f - p) / 0.1f).coerceIn(0.25f, 1f)
  }
  if (up <= 0f) return
  val h = u * 0.55f * up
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

private fun lerp(a: Color, b: Color, t: Float): Color =
  Color(a.red + (b.red - a.red) * t, a.green + (b.green - a.green) * t, a.blue + (b.blue - a.blue) * t, a.alpha + (b.alpha - a.alpha) * t)
