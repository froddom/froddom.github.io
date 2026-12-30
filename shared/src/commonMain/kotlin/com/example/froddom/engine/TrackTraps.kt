package com.example.froddom.engine

import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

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
 * Session 108: the painted views of a pendulum's blade: face on for the one that crosses the screen; seen at a slant, swung right out away from the view, hanging, and right out towards it. [tilt]
 * (degrees, clockwise) is how far it is painted turned from the hanging one, where the two outlines cover each other best.
 */
enum class BladeView(val tilt: Float) { SIDE(0f), AWAY(-12f), BOTTOM(0f), TOWARD(42f) }

/**
 * Session 108: how a pendulum's blade hangs at one moment, as the camera sees it. [ring] is where its chain ends, in tiles (y down the screen) from the floor under the pivot. A blade that crosses the
 * screen is turned about the pivot by [turn] degrees (clockwise). One that comes and goes is [oblique]: [near] says how far it has come, from -1 (right out away from the view) over 0 (hanging)
 * to 1 (right out towards it). Its views are painted coming down to the left; [mirrored] they come down to the right.
 */
class BladeSwing(val ring: Vec2, private val turn: Float, val near: Float, val oblique: Boolean, val mirrored: Boolean) {
  /** A little larger as it comes and smaller as it goes. */
  val size: Float get() = 1f + 0.08f * near
  /**
   * How much of [view] is seen, 0..1; they add up to 1. Halfway out one passes into the next within a few frames: their outlines differ, and any longer
   * it looks like two blades. The swing and the lean ([turnOf]) run on evenly through it. */
  fun share(view: BladeView): Float {
    if (!oblique) return if (view == BladeView.SIDE) 1f else 0f
    val x = ((abs(near) - 0.45f) / 0.1f).coerceIn(0f, 1f)
    val out = x * x * (3f - 2f * x)
    return when (view) {
      BladeView.SIDE -> 0f
      BladeView.BOTTOM -> 1f - out
      BladeView.AWAY -> if (near < 0f) out else 0f
      BladeView.TOWARD -> if (near > 0f) out else 0f
    }
  }
  /** How far [view]'s picture is turned (degrees, clockwise, before any mirroring): so that two views passing into each other lean alike, and the blade leans on evenly from end to end. */
  fun turnOf(view: BladeView): Float =
    if (!oblique) turn else near * (if (near > 0f) BladeView.TOWARD.tilt else -BladeView.AWAY.tilt) - view.tilt
}

/**
 * Session 60: one hazard that never stops: it glides from [from] to [to] and back at a steady speed, for ever. Where it is follows from the clock
 * alone ([posAt]), so it is as smooth as the frame rate and needs no state. Session 88: a pendulum swings as one does, fastest at the bottom and hanging at either end, in
 * the same time. Unlike the timed floor traps ([FloorTrap]) it has no safe phase: what is
 * safe is the rest of its track, so a hero watches it pass and crosses behind it. [offset] (seconds) sets neighbours apart.
 */
class TrackTrap(
  val kind: TrackKind, start: Vec2, end: Vec2, val level: Int, val offset: Float = 0f,
  /** Session 79: its own pace, so the two of a pair drift in and out of step. */
  val speed: Float = kind.speed,
  /** Session 79: which Rune-Brake stops it ([World.stilled]); none does for most. */
  val bank: Int = -1,
) {
  /**
   * Session 108: a pendulum over a walkway that runs across the screen swings along its slanted beam, not straight down the screen: blade, light, shadow and the body that strikes. Laid from north to
   * south it comes down to the right, from south to north its near end is on the left. As long a swing, at the same pace, round the same middle.
   */
  val oblique: Boolean = kind == TrackKind.SUN_PENDULUM && start.x == end.x
  val length: Float = start.dist(end)
  private val reach: Vec2 = if (oblique) Vec2(POST_SLANT, if (end.y > start.y) length / 2f + POST_OUT else -length / 2f - POST_OUT) else end - start
  val from: Vec2 = if (oblique) (start + end) * 0.5f - reach.normalized() * (length / 2f) else start
  val to: Vec2 = if (oblique) (start + end) * 0.5f + reach.normalized() * (length / 2f) else end
  /** There and back. */
  val period: Float = 2f * length / speed
  val center: Vec2 = (from + to) * 0.5f
  val dir: Vec2 = (to - from).normalized()

  /** Session 88: the two feet of a pendulum's archway, [POST_OUT] beyond either end of its swing: on the edges of the walkway it spans. None for the rest.
   * Over a walkway that runs across the screen the arch stands at a slant ([POST_SLANT] to either side), or its near post and its beam would hide the blade. */
  val posts: List<Vec2> = when {
    kind != TrackKind.SUN_PENDULUM -> emptyList()
    oblique -> listOf(center - reach, center + reach)
    else -> listOf(from - dir * POST_OUT, to + dir * POST_OUT)
  }
  /** Session 108: from the pivot to the ring the blade hangs by; the blade that is seen at a slant is painted longer. */
  val chain: Float = if (oblique) 1.28f else 1.55f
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
  /**
   * Session 108: a pendulum's blade at [time]. The crescent always lies in the plane it swings in, so that one of its sharp ends leads, whichever way it goes, never its flat. The chain of an
   * [oblique] one is drawn out as it comes and shortened as it goes.
   */
  fun swingAt(time: Float): BladeSwing {
    val out = alongAt(time) - length / 2f
    val lean = asin(out / ARM)
    val ring = dir * (chain * sin(lean)) + Vec2(0f, chain * cos(lean) - PIVOT)
    return if (oblique) BladeSwing(ring, 0f, (if (dir.y > 0f) 1f else -1f) * out / (length / 2f), oblique = true, mirrored = dir.y > 0f)
    else BladeSwing(ring, -dir.x * lean * 180f / PI.toFloat(), 0f, oblique = false, mirrored = false)
  }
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
    val way = if (rel.x * side.x + rel.y * side.y >= 0f) side else side * -1f
    return if (oblique) Vec2(if (way.x > 0f) 1f else -1f, 0f) else way // along the walkway, never slantwise off it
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
    /** Session 108: from the pivot to the blade's edge, which clears the floor by a hair. */
    const val ARM = PIVOT - 0.06f
    const val BURN_SECONDS = 1.6f
    const val BURN_TICK = 0.4f
    /** Its rumble (or hum) carries this far. */
    const val EARSHOT = 8f
  }
}
