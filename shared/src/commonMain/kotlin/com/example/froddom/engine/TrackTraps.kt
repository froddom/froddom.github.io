package com.example.froddom.engine

import kotlin.math.abs
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Session 60: the kinds of Smooth-Patrolling Track Trap. [radius] is the body that strikes, [speed] tiles a second, [hitShare] the blow and [burnShare] the
 * burn it leaves (over [TrackTrap.BURN_SECONDS]) as shares of an on-level hero's Max HP, [knock] how many tiles it throws.
 */
enum class TrackKind(val displayName: String, val radius: Float, val speed: Float, val hitShare: Float, val burnShare: Float, val knock: Float) {
  /** Act II: a heavy crystal-rimmed stone wheel rolling along a groove in the floor. All of it is weight. Session 88: laid nowhere since the Root-Vaults took sawblades. */
  GEODE_WHEEL("Rolling Geode-Wheel", 0.8f, 3.4f, 0.18f, 0f, 2.6f),
  /** Session 79: Act II's dwarven mill: a rune-hot sawblade standing up out of a slot in the floor, always as one of a pair. */
  DWARVEN_SAWBLADE("Dwarven Sawblade", 0.8f, 3.4f, 0.17f, 0f, 1.55f),
  /** Act III: a blazing sunstone blade. Session 88: it swings in place, hung from the middle of a carved archway over its path ([TrackTrap.posts]). Part of it is fire. */
  SUN_PENDULUM("Swinging Sunstone Pendulum", 0.72f, 2.3f, 0.12f, 0.08f, 1.5f),
}

/**
 * Session 60: one hazard that never stops: it glides from [from] to [to] and back at a steady speed, for ever. Where it is follows from the clock
 * alone ([posAt]), so it is as smooth as the frame rate and needs no state. Session 88: a pendulum swings as one does, fastest at the bottom and hanging at either end, in
 * the same time. Unlike the timed floor traps ([FloorTrap]) it has no safe phase: what is
 * safe is the rest of its track, so a hero watches it pass and crosses behind it. [offset] (seconds) sets neighbours apart.
 */
class TrackTrap(
  val kind: TrackKind, val from: Vec2, val to: Vec2, val level: Int, val offset: Float = 0f,
  /** Session 79: its own pace, so the two of a pair drift in and out of step. */
  val speed: Float = kind.speed,
  /** Session 79: which Rune-Brake stops it ([World.stilled]); none does for most. */
  val bank: Int = -1,
) {
  val length: Float = from.dist(to)
  /** There and back. */
  val period: Float = 2f * length / speed
  val center: Vec2 = (from + to) * 0.5f
  val dir: Vec2 = (to - from).normalized()

  /** Session 88: the two feet of a pendulum's archway, [POST_OUT] beyond either end of its swing: on the edges of the walkway it spans. None for the rest.
   * Over a walkway that runs across the screen the arch stands at a slant ([POST_SLANT] to either side), or its near post and its beam would hide the blade. */
  val posts: List<Vec2> = if (kind != TrackKind.SUN_PENDULUM) emptyList() else Vec2(if (dir.x == 0f) POST_SLANT else 0f, 0f).let { listOf(from - dir * POST_OUT - it, to + dir * POST_OUT + it) }
  /** Session 88: where a stopped blade stands in its slot: well to one side, and its twin to the other. */
  val parked: Vec2 = from + dir * (length * if ((offset / 0.9f).roundToInt() % 2 == 0) 0.2f else 0.8f)

  /** How far along the track it is, 0..[length]. */
  fun alongAt(time: Float): Float {
    val s = (time + offset) / period
    if (kind == TrackKind.SUN_PENDULUM) return length * 0.5f * (1f - cos((s - floor(s)) * 2f * PI.toFloat()))
    val u = (s - floor(s)) * 2f * length
    return if (u <= length) u else 2f * length - u
  }
  fun posAt(time: Float): Vec2 = from + dir * alongAt(time)
  /** +1 on the way to [to], -1 on the way back. */
  fun headingAt(time: Float): Float = ((time + offset) / period).let { if (it - floor(it) < 0.5f) 1f else -1f }
  /** How far a wheel has turned (radians): it rolls without slipping, forward and back. */
  fun rollAt(time: Float): Float = alongAt(time) / kind.radius

  /**
   * Does it touch a body of radius [r] that moved from [a] to [b] during the [dt] seconds up to [time]? Both move, so it is the gap between them that is
   * swept: neither a dash nor a slow frame can carry the hero through it.
   */
  fun strikes(a: Vec2, b: Vec2, r: Float, time: Float, dt: Float): Boolean =
    CombatEngine.distToSegment(Vec2.ZERO, a - posAt(time - dt), b - posAt(time)) <= kind.radius + r

  /** Which way it throws a hero at [p]: off the track, to the side they are on, so they are never tossed along it into the next pass. */
  fun throwFrom(p: Vec2): Vec2 {
    val side = Vec2(-dir.y, dir.x)
    val rel = p - center
    return if (rel.x * side.x + rel.y * side.y >= 0f) side else side * -1f
  }

  /** How far it throws a hero at [p]. Session 79: a sawblade only as far as the middle of the lane between it and its twin, never on into the other blade. */
  fun knock(p: Vec2): Float = if (kind != TrackKind.DWARVEN_SAWBLADE) kind.knock else {
    val rel = p - center
    (kind.knock - abs(rel.x * -dir.y + rel.y * dir.x)).coerceAtLeast(0.3f)
  }

  val hit: Float get() = CombatEngine.referenceHeroHp(level) * kind.hitShare
  val burnPerSecond: Float get() = CombatEngine.referenceHeroHp(level) * kind.burnShare / BURN_SECONDS

  companion object {
    /** After a blow the same trap can't strike again for this long (the hero is still being thrown clear). */
    const val REST = 0.9f
    /** Session 88: how far past either end of a pendulum's swing its archway's posts stand, how stout they are, and how high over the floor the blade is hung. */
    const val POST_OUT = 0.75f
    const val POST_SLANT = 1.1f
    const val POST_RADIUS = 0.24f
    const val PIVOT = 2.7f
    const val BURN_SECONDS = 1.6f
    const val BURN_TICK = 0.4f
    /** Its rumble (or hum) carries this far. */
    const val EARSHOT = 8f
  }
}
