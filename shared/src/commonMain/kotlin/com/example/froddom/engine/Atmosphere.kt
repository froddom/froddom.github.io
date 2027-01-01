package com.example.froddom.engine

import com.example.froddom.domain.VisionRealm
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin

/** Session 26: what drifts in a region's air. */
enum class AirMood { NONE, FIREFLIES, DUST, EMBER_DUST,
  /** Session 49: the caverns' slow bioluminescent dust. */
  GLOW_DUST,
  /** Session 99: the six Vision Realms': pollen and leaves, sea-spray, spores, rising sparks, motes of sun, falling starlight. */
  GLADE, SEA_SPRAY, SPORES, SPARKS, SUN_MOTES, STARLIGHT,
}

/** The looks of one drifting mote (see [Atmosphere.forEachMote]). */
enum class MoteKind { FIREFLY, POLLEN, DUST, EMBER, SPORE,
  /** Session 99: a leaf on the wind, a fleck of spray, a mote of sun, and a streak of starlight. */
  LEAF, SPRAY, SUN_MOTE, STAR_STREAK,
}

/**
 * Session 26: ambient motes, stateless and allocation-free. The world is split into [CELL]-tile cells holding at most one
 * mote each; its spot, pace and blink come from a hash of the cell, so motes stay put in the world as the camera
 * moves, cost nothing while off screen and need no update step.
 */
object Atmosphere {
  const val CELL = 2.6f

  fun moodOf(z: Zone): AirMood = when (z) {
    Zone.OAKHAVEN_WATCH, Zone.BRIAR_HOLLOW, Zone.ABBEY_CAUSEWAY, Zone.ROOT_DEN -> AirMood.FIREFLIES
    Zone.SUNKEN_CRYPTS, Zone.OSSUARY_SANCTUM, Zone.BRIAR_CELLAR, Zone.ABBEY_CELLAR, Zone.HIGHROAD_CELLAR -> AirMood.DUST
    Zone.COPPERMILL_FOUNDRY, Zone.FOREMANS_WORKS, Zone.FOUNDRY_CELLAR -> AirMood.EMBER_DUST
    Zone.KINGS_HIGHROAD, Zone.INQUISITORS_COURT, Zone.SHATTERED_RIFT, Zone.STAR_VISION, Zone.PROVING_GROUND, Zone.SUNSTONE_APPROACH, Zone.CLOCKWORK_BELFRY, Zone.SUNSTONE_SUMMIT, Zone.GILDED_MEWS, Zone.STARFALL_SANCTUM, Zone.ASTRAL_CAUSEWAY, Zone.STAR_CROWN_OBSERVATORY -> AirMood.NONE
    // Session 49: faintly glowing dust drifts through all of Act II's caverns.
    Zone.DEEPDELVE_HOLD, Zone.FUNGAL_WILDS, Zone.CRYSTAL_GALLERIES, Zone.SUNKEN_MYCELIUM, Zone.HOLLOW_THRONE, Zone.PETRIFIED_VAULTS, Zone.RUNESAW_HALLS -> AirMood.GLOW_DUST
  }

  /** Session 99: a Vision's air is its realm's. */
  fun moodOf(r: VisionRealm): AirMood = when (r) {
    VisionRealm.WHISPERING_GLADE -> AirMood.GLADE
    VisionRealm.TIDEWORN_COAST -> AirMood.SEA_SPRAY
    VisionRealm.SUNKEN_ROOT_VAULT -> AirMood.SPORES
    VisionRealm.CLOCKWORK_BELFRY -> AirMood.SPARKS
    VisionRealm.SUNSTONE_SPIRE -> AirMood.SUN_MOTES
    VisionRealm.STARFALL_SANCTUM -> AirMood.STARLIGHT
  }

  /** Calls [draw] with (kind, world x, world y, brightness 0..1) for every lit mote over the given world rectangle; [thin] leaves out every other cell's, always the same ones (Session 114). */
  inline fun forEachMote(
    mood: AirMood, left: Float, top: Float, right: Float, bottom: Float, time: Float, thin: Boolean = false, draw: (MoteKind, Float, Float, Float) -> Unit,
  ) {
    if (mood == AirMood.NONE) return
    for (iy in floor(top / CELL).toInt() - 1..floor(bottom / CELL).toInt() + 1) {
      for (ix in floor(left / CELL).toInt() - 1..floor(right / CELL).toInt() + 1) {
        if (thin && (ix + iy) and 1 != 0) continue
        val h = hash(ix, iy)
        val kind = kindAt(mood, h) ?: continue
        val glow = glow(kind, h, time)
        if (glow > 0.02f) draw(kind, moteX(kind, ix, h, time), moteY(kind, iy, h, time), glow)
      }
    }
  }

  fun hash(x: Int, y: Int): Int {
    var h = x * 73856093 xor y * 19349663
    h = (h xor (h ushr 15)) * 1540483477
    return h xor (h ushr 13)
  }

  /** The [k]th 8-bit slice of a cell's hash as 0..1. */
  private fun unit(h: Int, k: Int): Float = ((h ushr (k * 8)) and 0xFF) / 255f

  fun kindAt(mood: AirMood, h: Int): MoteKind? {
    val roll = (h ushr 3) and 7
    return when (mood) {
      AirMood.NONE -> null
      AirMood.FIREFLIES -> if (roll < 3) MoteKind.FIREFLY else if (roll < 6) MoteKind.POLLEN else null
      AirMood.DUST -> if (roll < 6) MoteKind.DUST else null
      AirMood.GLOW_DUST -> if (roll < 4) MoteKind.SPORE else if (roll < 6) MoteKind.DUST else null
      AirMood.EMBER_DUST -> if (roll < 4) MoteKind.DUST else if (roll < 6) MoteKind.EMBER else null
      AirMood.GLADE -> if (roll < 3) MoteKind.POLLEN else if (roll < 5) MoteKind.LEAF else if (roll < 6) MoteKind.FIREFLY else null
      AirMood.SEA_SPRAY -> if (roll < 6) MoteKind.SPRAY else null
      AirMood.SPORES -> if (roll < 7) MoteKind.SPORE else null
      AirMood.SPARKS -> if (roll < 5) MoteKind.EMBER else if (roll < 6) MoteKind.DUST else null
      AirMood.SUN_MOTES -> if (roll < 6) MoteKind.SUN_MOTE else null
      AirMood.STARLIGHT -> if (roll < 5) MoteKind.STAR_STREAK else null
    }
  }

  /** 0..1 through a drifting mote's life; it fades in and out at the ends, so the wrap never shows. */
  private fun life(kind: MoteKind, h: Int, time: Float): Float {
    val rate = when (kind) { MoteKind.EMBER -> 0.22f; MoteKind.STAR_STREAK -> 0.34f; MoteKind.SPRAY -> 0.16f; MoteKind.LEAF -> 0.12f; else -> 0.09f }
    val t = time * rate * (0.7f + 0.6f * unit(h, 1)) + unit(h, 2)
    return t - floor(t)
  }

  fun glow(kind: MoteKind, h: Int, time: Float): Float {
    if (kind == MoteKind.FIREFLY) {
      // A slow blink: dark for half of each cycle, swelling and dying softly through the other.
      val b = sin(time * (0.9f + 0.8f * unit(h, 1)) + unit(h, 2) * 2f * PI.toFloat())
      return if (b <= 0f) 0f else b * b
    }
    return sin(life(kind, h, time) * PI.toFloat())
  }

  fun moteX(kind: MoteKind, ix: Int, h: Int, time: Float): Float {
    val base = (ix + unit(h, 0)) * CELL
    val phase = unit(h, 3) * 2f * PI.toFloat()
    return if (kind == MoteKind.FIREFLY) base + 0.8f * sin(time * 0.43f + phase) + 0.25f * sin(time * 1.3f + phase * 2f)
    else if (kind == MoteKind.LEAF || kind == MoteKind.SPRAY) base + 3.4f * (life(kind, h, time) - 0.5f) + 0.3f * sin(time * 1.4f + phase) // on the wind
    else if (kind == MoteKind.STAR_STREAK) base - 1.1f * life(kind, h, time) // down and to the left ([STREAK])
    else base + 1.6f * (life(kind, h, time) - 0.5f) + 0.15f * sin(time * 0.9f + phase)
  }

  fun moteY(kind: MoteKind, iy: Int, h: Int, time: Float): Float {
    val base = (iy + unit(h, 3)) * CELL
    val phase = unit(h, 0) * 2f * PI.toFloat()
    return when (kind) {
      MoteKind.FIREFLY -> base + 0.55f * cos(time * 0.57f + phase)
      MoteKind.EMBER -> base - 2.2f * life(kind, h, time) // sparks rise
      MoteKind.POLLEN -> base + 0.2f * sin(time * 0.7f + phase)
      MoteKind.SPORE -> base - 0.9f * (life(kind, h, time) - 0.5f) + 0.12f * sin(time * 0.6f + phase) // spores lift, slowly
      MoteKind.DUST -> base + 0.7f * (life(kind, h, time) - 0.5f) // dust settles
      MoteKind.LEAF -> base + 1.6f * (life(kind, h, time) - 0.5f) + 0.25f * sin(time * 1.9f + phase)
      MoteKind.SPRAY -> base - 0.8f * sin(life(kind, h, time) * PI.toFloat()) + 0.4f * life(kind, h, time) // thrown up, and down again
      MoteKind.SUN_MOTE -> base - 1.1f * (life(kind, h, time) - 0.5f) + 0.15f * sin(time * 0.5f + phase)
      MoteKind.STAR_STREAK -> base + 3.6f * (life(kind, h, time) - 0.5f)
    }
  }

  /** A lantern's unsteady brightness around 1 (about 0.78..1.2); [seed] keeps neighbours out of step. */
  fun flicker(time: Float, seed: Float): Float =
    1f + 0.10f * sin(time * 3.1f + seed) + 0.06f * sin(time * 7.7f + seed * 2.3f) + 0.04f * sin(time * 17f + seed * 5.1f)
}

/**
 * Session 26: the micro screen-shake, worked out afresh each frame from the effects and damage numbers already in the
 * engine: a hair's breadth on a Critical Strike, a short thump on a boss slam nearby. Drawing only: it never
 * touches positions, aiming or the saved camera. Session 32: each jolt has a direction (along the blow, away from the slam, up on
 * a level-up), and the player can switch the lot off ([current] is then exactly zero).
 */
object ScreenShake {
  const val CRIT_TIME = 0.14f
  const val CRIT_TILES = 0.055f
  const val SLAM_TIME = 0.32f
  const val SLAM_TILES = 0.15f
  const val LEVEL_TIME = 0.4f
  const val LEVEL_TILES = 0.08f
  /** A slam fades to nothing this far (tiles) from the hero. */
  const val SLAM_REACH = 14f
  /** Smaller bursts of the same effect kinds (a gargoyle's swipe, the vortex's strike) don't shake the screen. */
  const val MIN_SLAM_RADIUS = 1.5f
  /** No frame is ever drawn further than this (tiles) off true. */
  const val MAX_TILES = 0.16f

  /** One source of shaking: how hard (tiles), which way it kicks (radians, NaN for no particular way) and how long ago. */
  class Jolt(val strength: Float, val angle: Float, val age: Float)

  private fun isSlam(fx: Fx): Boolean = fx.radius >= MIN_SLAM_RADIUS && when (fx.kind) {
    FxKind.BOSS_SLAM, FxKind.BONE_NOVA, FxKind.SHADOW_SLAM, FxKind.JUDGEMENT, FxKind.STEAM, FxKind.RAM_DUST -> true
    else -> false
  }

  /** The strongest thing shaking the screen right now; a flurry never adds up. */
  fun jolt(hero: Vec2, effects: List<Fx>, floats: List<FloatingText>): Jolt? {
    var best = 0f
    var angle = Float.NaN
    var age = 0f
    for (f in floats) {
      if (f.kind != FloatKind.CRIT || f.age >= CRIT_TIME) continue
      val s = CRIT_TILES * (1f - f.age / CRIT_TIME)
      if (s > best) { best = s; angle = f.angle; age = f.age }
    }
    for (fx in effects) {
      val s = when {
        fx.kind == FxKind.LEVEL_UP && fx.age < LEVEL_TIME -> (1f - fx.age / LEVEL_TIME).let { LEVEL_TILES * it * it }
        fx.age < SLAM_TIME && isSlam(fx) -> (1f - fx.age / SLAM_TIME).let { SLAM_TILES * (1f - hero.dist(fx.pos) / SLAM_REACH).coerceIn(0f, 1f) * it * it }
        else -> 0f
      }
      if (s > best) { best = s; angle = if (fx.kind == FxKind.LEVEL_UP) -PI.toFloat() / 2f else (hero - fx.pos).angle; age = fx.age }
    }
    return if (best > 0f) Jolt(best, angle, age) else null
  }

  /** How hard the screen shakes right now, in tiles. */
  fun strength(hero: Vec2, effects: List<Fx>, floats: List<FloatingText>): Float = jolt(hero, effects, floats)?.strength ?: 0f

  /** A trembling of [strength] tiles with no particular direction. */
  fun offset(time: Float, strength: Float): Vec2 =
    if (strength <= 0f) Vec2.ZERO else Vec2(sin(time * 83f), cos(time * 67f)) * strength

  /** [j]'s nudge: first a kick along its angle, then a few quick swings back and forth over it as it dies down. */
  fun offset(time: Float, j: Jolt): Vec2 {
    if (j.angle.isNaN()) return offset(time, j.strength * 0.7f)
    val along = Vec2.fromAngle(j.angle)
    return along * (j.strength * cos(j.age * 52f)) + Vec2(-along.y, along.x) * (j.strength * 0.25f * sin(time * 67f))
  }

  /** This frame's camera nudge: exactly zero with the Screen Shake option off, and never beyond [MAX_TILES]. */
  fun current(enabled: Boolean, time: Float, hero: Vec2, effects: List<Fx>, floats: List<FloatingText>): Vec2 {
    if (!enabled) return Vec2.ZERO
    val o = offset(time, jolt(hero, effects, floats) ?: return Vec2.ZERO)
    return if (o.length > MAX_TILES) o * (MAX_TILES / o.length) else o
  }
}

/** Session 26: an attack's slash / impact arc over its short life. */
object StrikeArc {
  /** How long an impact arc on a struck creature, and a creature's own melee swing, stay on screen. */
  const val IMPACT_TIME = 0.16f
  const val SWING_TIME = 0.18f

  /** 1 → 0 with a bright start and a quick tail. */
  fun fade(age: Float, total: Float): Float = if (age < 0f || age >= total) 0f else (1f - age / total).let { it * (2f - it) }

  /** 0 → 1, fast then easing out: how far the blade has swept. */
  fun sweep(age: Float, total: Float): Float = 1f - exp(-4f * (age / total).coerceIn(0f, 1f))
}
