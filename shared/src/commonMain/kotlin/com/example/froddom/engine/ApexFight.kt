package com.example.froddom.engine

import kotlin.math.PI
import kotlin.math.abs

/** Session 103: Aetherion at rest, turning the Star-Beam, calling the Crown Meteors down, and, from half health on, cracked open by the eclipse. */
enum class ApexPose : BossPose {
  IDLE, BEAM, SLAM, ECLIPSED;

  companion object {
    fun of(e: Enemy): ApexPose = when {
      e.phaseSeen >= 2 -> ECLIPSED // whatever he does, he is never whole again
      e.secondCut > 0f -> BEAM // for as long as the beam turns
      else -> when (BossPose.attackOf(e)) {
        AttackKind.PRISM_BEAM -> BEAM
        AttackKind.CROWN_SLAM -> SLAM
        else -> IDLE
      }
    }
  }
}

/**
 * Session 103: **Aetherion, the Celestial Apex**: the last fight of the Star Chart. Three great attacks, each told on the ground first; `GameEngine` only plays them.
 *
 *  - The **Prismatic Star-Beam** starts well to one side of the hero and turns *towards* them, through more than half a circle: run ahead of it close in, where the way round is short, or dash through.
 *  - The **Crown Meteor Slam** brings pillars of starlight down in rings about him, one after another, and one on the hero: there is a gap between every two pillars.
 *  - The **Astral Nova**, only once he is eclipsed: a ring of light running outwards. His feet are safe, and so is the far side of the hall.
 *
 * From half health ([Enemy.phaseSeen] 2) everything he does is [HASTE] times as fast: the telling, the turning, the falling and the rests.
 */
object ApexFight {
  val ATTACKS: Set<AttackKind> = setOf(AttackKind.PRISM_BEAM, AttackKind.CROWN_SLAM, AttackKind.ECLIPSE_NOVA)
  /** What his attacks leave on the ground. */
  val HAZARDS = setOf(HazardKind.PRISM_BEAM, HazardKind.CROWN_PILLAR, HazardKind.ECLIPSE_RING)
  const val HASTE = 1.15f
  const val BREATHER = 1.3f

  /** How long something of [seconds] takes him in this phase. */
  fun paced(seconds: Float, late: Boolean): Float = if (late) seconds / HASTE else seconds
  fun breather(late: Boolean): Float = paced(BREATHER, late)

  /** His [beat]th attack since the phase began: the eclipse opens with the Nova. */
  fun next(beat: Int, late: Boolean): AttackKind =
    if (late) when (beat % 3) { 0 -> AttackKind.ECLIPSE_NOVA; 1 -> AttackKind.PRISM_BEAM; else -> AttackKind.CROWN_SLAM }
    else if (beat % 2 == 0) AttackKind.PRISM_BEAM else AttackKind.CROWN_SLAM

  fun windup(k: AttackKind, late: Boolean): Float = paced(
    when (k) {
      AttackKind.PRISM_BEAM -> 1.2f
      AttackKind.CROWN_SLAM -> 1.0f
      else -> 1.35f
    },
    late,
  )

  // ---- the Prismatic Star-Beam
  const val BEAM_LENGTH = 14f
  const val BEAM_WIDTH = 1.5f
  const val BEAM_ARC = 3.6f
  const val BEAM_SWEEP = 3f
  /** How far to the hero's side it starts. */
  const val BEAM_LEAD = 1.5f
  fun sweep(late: Boolean): Float = paced(BEAM_SWEEP, late)

  /** Its angle [age] seconds into a sweep of [sweep] seconds that began at [from]. */
  fun beam(from: Float, way: Float, age: Float, sweep: Float): Float = from + way * BEAM_ARC * (age / sweep).coerceIn(0f, 1f)
  fun beamStrikes(at: Vec2, from: Float, way: Float, was: Float, now: Float, sweep: Float, p: Vec2, body: Float): Boolean {
    val d = p.dist(at)
    if (d > BEAM_LENGTH + body) return false
    val a = beam(from, way, was, sweep)
    val b = beam(from, way, now, sweep)
    val slack = if (d < BEAM_WIDTH) PI.toFloat() / 2f else (BEAM_WIDTH / 2f + body) / d
    return abs(CombatEngine.angleDiff((p - at).angle, (a + b) / 2f)) <= abs(b - a) / 2f + slack
  }

  // ---- the Crown Meteor Slam
  const val RINGS = 3
  const val PILLAR_RADIUS = 1.2f
  /** Room between two pillars of a ring for a hero to stand in. */
  const val PILLAR_GAP = 1.3f

  /** The pillars about [at], ring after ring, each turned half a step on the last, and one where the [hero] stands. */
  fun crown(at: Vec2, hero: Vec2, turn: Float, late: Boolean): List<VisionGuardianFight.Burst> = (0 until RINGS).flatMap { r ->
    val reach = 2.8f + 2.9f * r
    val n = (2f * PI.toFloat() * reach / (PILLAR_RADIUS * 2f + PILLAR_GAP)).toInt()
    List(n) { i -> VisionGuardianFight.Burst(at + Vec2.fromAngle(turn + (i + 0.5f * r) * 2f * PI.toFloat() / n, reach), paced(0.7f + 0.5f * r, late)) }
  } + VisionGuardianFight.Burst(hero, paced(1.1f, late))

  // ---- the Astral Nova
  const val NOVA_INNER = 2.4f
  const val NOVA_OUTER = 8.5f
  const val NOVA_BAND = 1.1f
  const val NOVA_SECONDS = 1.1f

  /** How far out the ring's front is [age] seconds after it broke. */
  fun front(age: Float): Float = NOVA_INNER + (NOVA_OUTER - NOVA_INNER) * (age / NOVA_SECONDS).coerceIn(0f, 1f)
  fun novaStrikes(d: Float, was: Float, now: Float, body: Float): Boolean =
    d >= NOVA_INNER - body * 0.5f && d <= NOVA_OUTER + body && d >= front(was) - NOVA_BAND / 2f - body && d <= front(now) + NOVA_BAND / 2f + body
}
