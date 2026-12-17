package com.example.froddom.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin

/**
 * Which hand-inked frame to show. Session 21: 4-frame sheets (the Weasel Skirmisher) add [RUN] (run / dash) and
 * [HURT] (smoke / flinch); 2-frame characters only ever use [IDLE] and [ACTION].
 */
enum class SpritePose { IDLE, ACTION, RUN, HURT }

/**
 * One rendered pose of a 2-frame sprite: the frame, whether it is mirrored (the sheets face right),
 * and the procedural "juice" layered on top at 60 fps. Offsets are in tiles (world units), [tiltDeg]
 * leans the sprite about its feet (positive = forward, whichever way it faces), and [flash] is the
 * 0..1 strength of the white/gold hit tint.
 */
data class SpriteFrame(
  val pose: SpritePose,
  val facingRight: Boolean,
  val scaleX: Float = 1f,
  val scaleY: Float = 1f,
  val offsetX: Float = 0f,
  val offsetY: Float = 0f,
  val tiltDeg: Float = 0f,
  val flash: Float = 0f,
)

/**
 * What a character is doing this frame, as far as its sprite cares. [sinceAction] is the seconds since
 * its last attack / cast / slam / greeting (negative or huge = none); [telegraphing] holds the action
 * frame for a whole boss wind-up; [hitFlash] is the engine's 0..[SpriteAnimation.FLASH_TIME] hit timer.
 */
data class SpriteMotion(
  val time: Float,
  val moving: Boolean,
  val facingRight: Boolean,
  val sinceAction: Float = Float.MAX_VALUE,
  val telegraphing: Boolean = false,
  val hitFlash: Float = 0f,
  /** A per-character phase so a pack doesn't breathe and hop in lockstep. */
  val phase: Float = 0f,
  /** Session 21: the sprite has RUN and HURT frames (walk alternates idle ↔ run instead of idle ↔ action). */
  val runFrames: Boolean = false,
  /** Session 21: mid-dash (a 4-frame sprite holds its RUN frame) and flinching / smoke-casting (its HURT frame). */
  val dashing: Boolean = false,
  val hurt: Boolean = false,
)

/**
 * Session 7 sprite animation, pure maths so it is unit-testable: 2-frame pose switching (idle / action
 * alternate at [WALK_FPS] while moving, and the action frame snaps in for [ACTION_HOLD] s after any
 * attack, cast, slam or greeting), facing flip, and procedural squash & stretch: a slow breathing
 * wave at rest, a rhythmic hop with a forward tilt while walking, a forward stretch on attacks and a
 * brief hit-flash.
 */
object SpriteAnimation {
  /** Frame changes per second while walking (idle ↔ action), i.e. a 3 Hz two-step cycle. */
  const val WALK_FPS = 6f
  /** How long the action frame holds after an attack, cast, slam or NPC greeting. */
  const val ACTION_HOLD = 0.22f
  /** Engine hit-flash timer length ([Enemy.hitFlash] is set to this on every hit). */
  const val FLASH_TIME = 0.12f
  /** Breathing: ~0.8 breaths a second, ±2.5% tall. */
  const val BREATH_HZ = 0.8f
  const val BREATH_AMP = 0.025f
  /** Walk hop height (tiles) and forward lean (degrees). */
  const val HOP_HEIGHT = 0.07f
  const val WALK_TILT = 5f
  /** Attack lunge: up to +14% wide, −6% tall, 0.08 tiles forward, at the start of the hold. */
  const val ATTACK_STRETCH = 0.14f
  const val ATTACK_SQUASH = 0.06f
  const val ATTACK_LUNGE = 0.08f

  /** The frame to show: action while an attack holds or a boss telegraphs, else alternate while moving. */
  fun pose(m: SpriteMotion): SpritePose = when {
    m.runFrames && m.dashing -> SpritePose.RUN
    m.runFrames && m.hurt -> SpritePose.HURT
    m.telegraphing || m.sinceAction in 0f..ACTION_HOLD -> SpritePose.ACTION
    m.moving -> if (floor((m.time + m.phase) * WALK_FPS).toInt() % 2 == 0) SpritePose.IDLE else if (m.runFrames) SpritePose.RUN else SpritePose.ACTION
    else -> SpritePose.IDLE
  }

  fun frame(m: SpriteMotion): SpriteFrame {
    val pose = pose(m)
    val t = m.time + m.phase
    var sx = 1f
    var sy = 1f
    var ox = 0f
    var oy = 0f
    var tilt = 0f
    val attacking = m.sinceAction in 0f..ACTION_HOLD
    when {
      attacking -> {
        // Snappy: full stretch on the first frame, easing back by the end of the hold.
        val k = 1f - m.sinceAction / ACTION_HOLD
        sx = 1f + ATTACK_STRETCH * k
        sy = 1f - ATTACK_SQUASH * k
        ox = ATTACK_LUNGE * k
        tilt = WALK_TILT * 1.2f * k
      }
      m.telegraphing -> {
        // Winding up: a coiled crouch that trembles.
        sx = 1f + 0.05f
        sy = 1f - 0.05f + 0.015f * sin(t * 40f)
        tilt = -3f
      }
      m.moving -> {
        // One hop per frame change, landing as the pose swaps.
        val hop = abs(sin(t * WALK_FPS * PI.toFloat()))
        oy = -HOP_HEIGHT * hop
        sy = 1f + 0.04f * hop
        sx = 1f - 0.03f * hop
        tilt = WALK_TILT
      }
      else -> {
        val b = sin(t * BREATH_HZ * 2f * PI.toFloat())
        sy = 1f + BREATH_AMP * b
        sx = 1f - BREATH_AMP * 0.5f * b
      }
    }
    val flash = (m.hitFlash / FLASH_TIME).coerceIn(0f, 1f)
    return SpriteFrame(pose, m.facingRight, sx, sy, if (m.facingRight) ox else -ox, oy, tilt, flash)
  }
}
