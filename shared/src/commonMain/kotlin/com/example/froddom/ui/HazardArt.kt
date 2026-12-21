package com.example.froddom.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.froddom.engine.BogPool
import com.example.froddom.engine.BogPools
import com.example.froddom.engine.FloorTrap
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hazard
import com.example.froddom.engine.HazardKind
import com.example.froddom.engine.SpritePose
import com.example.froddom.engine.TrapKind
import com.example.froddom.engine.TrapPhase
import com.example.froddom.engine.Vec2
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Session 40: the hand-inked ground hazards of raw_sprites/hazard_pools.png, drawn flat on the floor (under the bodies) and sized by
 * width, since they are seen from above: the Coppermill's molten slag, the ember grates of the fire jets, the blight bog puddles
 * and Vane's sanctified void runes. The code-drawn telegraphs (fuses, rings, flames) still play over them.
 */

/** Which sprite each ground hazard wears. Hazards and traps not listed keep their code-drawn art. */
object HazardArt {
  /** The Foundry's standing slag pools (dressing). */
  val SLAG_DRESSING = SpriteId.POOL_MOLTEN
  /** The blight bog puddles ([BogPools]). */
  val BOG = SpriteId.POOL_BLIGHT

  fun of(kind: HazardKind): SpriteId? = when (kind) {
    HazardKind.SLAG_POOL -> SpriteId.POOL_MOLTEN
    HazardKind.JUDGMENT_CIRCLE -> SpriteId.POOL_VOID
    else -> null
  }

  fun of(kind: TrapKind): SpriteId? = when (kind) {
    TrapKind.FIRE_JET -> SpriteId.GRATE_EMBER
    // Session 41: the spike grate at rest (see [spikes] for its other states) and the Guillotine Cleaver's blade.
    TrapKind.SPIKES -> SpriteId.TRAP_SPIKES_RETRACTED
    TrapKind.CLEAVER -> SpriteId.TRAP_CLEAVER
  }

  /** Session 41: the spike grate's sprite in each phase: retracted at rest, the tremor's cracked plate, then the barbed spikes. */
  fun spikes(phase: TrapPhase): SpriteId = when (phase) {
    TrapPhase.SAFE -> SpriteId.TRAP_SPIKES_RETRACTED
    TrapPhase.WARNING -> SpriteId.TRAP_SPIKES_WARN
    TrapPhase.ACTIVE -> SpriteId.TRAP_SPIKES_EXTENDED
  }

  /** How wide a pool is drawn for a hazard of radius [r] tiles: the painted rim reaches a little past the burning middle. */
  const val POOL_WIDTH = 2.3f
  /** A void rune circle is drawn so its paved ring meets the eruption's true radius. */
  const val RUNE_WIDTH = 2.1f
  /** An ember grate's width as a share of its fire lane's width, and the spacing of the grates along the lane (tiles). */
  const val GRATE_FILL = 1.12f
}

/** Height over width of a decal's frame, or null while it is not loaded. */
internal fun decalAspect(id: SpriteId): Float? = SpriteManifest.frames[id.frameName(SpritePose.IDLE)]?.let { it.height.toFloat() / it.width }

/**
 * Draws [id]'s single frame lying flat with its feet anchor (the middle of its footprint) at [c], [width] px wide. Returns false,
 * drawing nothing, while the frame is not loaded.
 */
internal fun DrawScope.drawDecal(id: SpriteId, c: Offset, width: Float, alpha: Float = 1f, mirror: Boolean = false, colorFilter: ColorFilter? = null, blendMode: BlendMode = BlendMode.SrcOver): Boolean {
  val name = id.frameName(SpritePose.IDLE)
  val img = SpriteBank.images[name] ?: return false
  val meta = SpriteManifest.frames[name] ?: return false
  val s = width / meta.width
  withTransform({
    translate(c.x, c.y)
    if (mirror) scale(-1f, 1f, pivot = Offset.Zero)
  }) {
    drawImage(
      img, IntOffset.Zero, IntSize(meta.width, meta.height),
      IntOffset((-meta.anchorX * s).roundToInt(), (-meta.anchorY * s).roundToInt()),
      IntSize((meta.width * s).roundToInt().coerceAtLeast(1), (meta.height * s).roundToInt().coerceAtLeast(1)),
      alpha = alpha.coerceIn(0f, 1f), colorFilter = colorFilter, blendMode = blendMode, filterQuality = FilterQuality.Medium,
    )
  }
  return true
}

/**
 * Session 41: draws [id]'s single frame stretched over the rectangle [topLeft] + [size] (px), for the flat spike grates, whose square
 * art is laid on squares and, along a travelling-wave track, slightly oblong rows. Returns false while the frame is not loaded.
 */
internal fun DrawScope.drawDecalRect(id: SpriteId, topLeft: Offset, size: Size, alpha: Float = 1f, colorFilter: ColorFilter? = null): Boolean {
  val name = id.frameName(SpritePose.IDLE)
  val img = SpriteBank.images[name] ?: return false
  val meta = SpriteManifest.frames[name] ?: return false
  drawImage(
    img, IntOffset.Zero, IntSize(meta.width, meta.height),
    IntOffset(topLeft.x.roundToInt(), topLeft.y.roundToInt()),
    IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1)),
    alpha = alpha.coerceIn(0f, 1f), filterQuality = FilterQuality.Medium, colorFilter = colorFilter,
  )
  return true
}

private val SlagGlow = Color(0xFFFF8A2A)
private val SlagCore = Color(0xFFFFC25E)
private val BogGlow = Color(0xFF9BD45A)
private val EmberGlow = Color(0xFFFF7A1A)
private val RuneGold = Color(0xFFFFE08A)
private val RuneViolet = Color(0xFFB07CFF)

/** A molten copper slag pool of radius [r] px at [c]: the inked pool, a slow heat-glow and beads of slag rising off it. */
internal fun DrawScope.drawMoltenPool(c: Offset, r: Float, u: Float, time: Float, seed: Float, alpha: Float = 1f) {
  val breathe = 0.5f + 0.5f * sin(time * 2f + seed)
  drawGlow(c, r * 1.7f, SlagGlow, (0.2f + 0.08f * breathe) * alpha)
  if (!drawDecal(HazardArt.SLAG_DRESSING, c, r * HazardArt.POOL_WIDTH, alpha)) {
    drawOval(Color(0xFF3A2218).copy(alpha = alpha), Offset(c.x - r * 1.1f, c.y - r * 0.7f), Size(r * 2.2f, r * 1.4f))
    drawOval(Color(0xFFE0581A).copy(alpha = alpha), Offset(c.x - r * 0.9f, c.y - r * 0.55f), Size(r * 1.8f, r * 1.1f))
  }
  // The heart of the pool brightens and dims, laid on additively so the ink underneath stays legible.
  drawGlowOval(c, r * 0.8f, r * 0.45f, SlagCore, (0.12f + 0.14f * breathe) * alpha)
  for (k in 0 until 3) {
    val ph = (time * 0.7f + k * 0.33f + seed) % 1f
    drawCircle(Color(0xFFFFE08A), u * 0.05f * (0.5f + ph), c + Offset((k - 1) * r * 0.4f, -ph * r * 0.5f), alpha = (1f - ph) * alpha)
  }
}

/** A blight bog puddle, scenery: the inked puddle and, now and then, a slow bubble breaking on it. */
internal fun DrawScope.drawBogPool(p: BogPool, c: Offset, u: Float, time: Float) {
  val r = p.radius * u
  if (!drawDecal(HazardArt.BOG, c, r * HazardArt.POOL_WIDTH, mirror = p.mirror)) return
  val ph = (time * 0.35f + p.pos.x * 0.13f) % 1f
  if (ph < 0.4f) {
    val k = ph / 0.4f
    drawCircle(BogGlow, r * (0.08f + 0.22f * k), c + Offset(r * 0.25f * sin(p.pos.y), -r * 0.05f), alpha = 0.45f * (1f - k), style = Stroke(u * 0.03f))
  }
}

/**
 * The ember grates of a fire jet's lane, laid end to end. They smoulder while the jet sleeps, pulse warmer and warmer through its
 * charge, and blaze while it fires (the flames themselves are drawn over them by [drawFireLane]).
 */
internal fun DrawScope.drawEmberGrates(t: FloorTrap, cam: Camera, time: Float, vertical: Boolean): Boolean {
  val id = HazardArt.of(t.kind) ?: return false
  val aspect = decalAspect(id) ?: return false
  if (SpriteBank.images[id.frameName(SpritePose.IDLE)] == null) return false
  val u = cam.unit
  val across = if (vertical) t.box.right - t.box.left else t.box.bottom - t.box.top
  val length = if (vertical) t.box.bottom - t.box.top else t.box.right - t.box.left
  val w = across * HazardArt.GRATE_FILL
  // A grate's footprint along the lane: its width across a horizontal lane, its (shallower) depth down a vertical one.
  val step = (if (vertical) w * aspect else w) * 0.98f
  val n = (length / step).toInt().coerceAtLeast(1)
  val start = (length - n * step) / 2f + step / 2f
  val phase = t.phaseAt(time)
  val p = t.phaseProgress(time)
  val heat = when (phase) {
    TrapPhase.SAFE -> 0.12f + 0.06f * sin(time * 1.6f + t.offset * 3f)
    TrapPhase.WARNING -> 0.25f + 0.5f * p * (0.75f + 0.25f * sin(time * 18f))
    TrapPhase.ACTIVE -> 0.85f * ((1f - p) / 0.15f).coerceIn(0.35f, 1f)
  }
  for (i in 0 until n) {
    val f = start + i * step
    val pos = if (vertical) Vec2((t.box.left + t.box.right) / 2f, t.box.top + f) else Vec2(t.box.left + f, (t.box.top + t.box.bottom) / 2f)
    val c = cam.s(pos)
    drawDecal(id, c, w * u)
    // The coals under the bars light up: warm light laid over the grate, strongest in its middle.
    drawGlowOval(c, w * u * 0.42f, w * u * aspect * 0.4f, EmberGlow, heat)
  }
  return true
}

/**
 * Vane's Sanctified Judgment Circle on its rune-paved disc: the runes kindle through the 1.5 s fuse while a golden ring closes on the true
 * radius, then the pillar of light erupts and the stone fades.
 */
internal fun DrawScope.drawRuneCircle(h: Hazard, cam: Camera, time: Float): Boolean {
  val id = HazardArt.of(h.kind) ?: return false
  val u = cam.unit
  val c = cam.s(h.pos)
  val r = h.radius * u
  val age = h.age
  if (age < GameEngine.CIRCLE_FUSE) {
    val p = age / GameEngine.CIRCLE_FUSE
    val appear = (age / 0.2f).coerceIn(0f, 1f)
    if (!drawDecal(id, c, r * HazardArt.RUNE_WIDTH, 0.55f + 0.4f * p * appear)) return false
    // The runes kindle violet, then gold, as the fuse burns down.
    drawGlowOval(c, r * 0.95f, r * 0.7f, RuneViolet, (0.12f + 0.2f * p) * appear)
    drawGlowOval(c, r * 0.7f, r * 0.5f, RuneGold, 0.3f * p * p)
    drawCircle(RuneGold, r, c, alpha = 0.35f + 0.5f * p, style = Stroke(u * (0.04f + 0.05f * p)))
    drawCircle(Color(0xFFFFF6D0), r * p, c, alpha = 0.6f, style = Stroke(u * 0.05f))
  } else {
    val f = (h.timeLeft / GameEngine.CIRCLE_AFTER).coerceIn(0f, 1f)
    drawDecal(id, c, r * HazardArt.RUNE_WIDTH, 0.9f * f)
    drawCircle(Color(0xFFFFF6D0).copy(alpha = 0.45f * f), r, c)
    drawGlow(c + Offset(0f, -u * 1.2f), r * 1.3f, RuneGold, 0.6f * f)
    drawRect(Color(0xFFFFF6D0).copy(alpha = 0.5f * f), Offset(c.x - r * 0.35f, c.y - u * 4f), Size(r * 0.7f, u * 4f))
  }
  return true
}
