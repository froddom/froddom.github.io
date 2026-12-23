package com.example.froddom.engine

/**
 * Session 65: Archon Solarius, Warden of the Highreach, the last boss of Act III. All of him is told on the ground first; between two attacks he walks, open to anything.
 *
 *  1. (100–50%) **Solar Lances**: three beams from where he stands, stopped by walls: stand between them. A hero at arm's length gets the **sweep** of his staff instead, every other turn.
 *  2. (≤ 50%) the lances come twice, the second volley down the gaps of the first; and the **Sun-Ring Nova**: a burning ring round him ([RING_INNER]–[RING_OUTER]), safe
 *     close by him and safe far off, which then falls in on him ([CORE_RADIUS]): be out of the middle by then.
 *
 * At [FIRST_CALL] and [SECOND_CALL] of his health he calls Clockwork Sentinels. He fights in his Throne Sanctuary only, and is whole again when the hero leaves it.
 */
object SolariusFight {
  const val LANCE_LENGTH = 14f
  const val LANCE_WIDTH = 1.3f
  /** Between two beams of a volley (radians). */
  const val LANCE_SPREAD = 0.62f
  const val LANCE_WINDUP = 1.0f
  const val SECOND_WINDUP = 0.8f

  const val SWEEP_RADIUS = 4.4f
  const val SWEEP_ARC = 2.6f
  const val SWEEP_WINDUP = 0.85f

  const val RING_INNER = 3.2f
  const val RING_OUTER = 8f
  const val RING_WINDUP = 1.25f
  /** The ring's fall: a step past its inner edge, so whoever stood inside has to come out. */
  const val CORE_RADIUS = 3.8f
  const val CORE_WINDUP = 0.95f

  const val PHASE_TWO = 0.5f
  const val FIRST_CALL = 60
  const val SECOND_CALL = 30
  const val FIRST_SENTINELS = 2
  const val SECOND_SENTINELS = 3
  const val SENTINELS = FIRST_SENTINELS + SECOND_SENTINELS

  const val BREATHER = 1.0f
  const val BREATHER_HURT = 0.75f
  /** How near he likes to stand. */
  const val STAND = 3.4f

  /** The beams' angles from where he aims: three, or the second volley's four down the gaps between and beside them. */
  fun lances(second: Boolean): List<Float> = if (second) listOf(-1.5f, -0.5f, 0.5f, 1.5f).map { it * LANCE_SPREAD } else listOf(-LANCE_SPREAD, 0f, LANCE_SPREAD)

  /** His next attack: the [beat]th since this phase began, the hero [dist] away. */
  fun next(beat: Int, phaseTwo: Boolean, dist: Float): AttackKind {
    val near = if (dist < SWEEP_RADIUS) AttackKind.SUN_SWEEP else AttackKind.SOLAR_LANCE
    return if (phaseTwo) when (beat % 3) { 0 -> AttackKind.SUN_RING; 1 -> AttackKind.SOLAR_LANCE; else -> near } else if (beat % 2 == 0) AttackKind.SOLAR_LANCE else near
  }

  fun ringStrikes(dist: Float): Boolean = dist > RING_INNER && dist <= RING_OUTER
  /** Does the beam from [from] to [to] reach a body of radius [r] at [p]? */
  fun lanceStrikes(from: Vec2, to: Vec2, p: Vec2, r: Float): Boolean {
    val lane = to - from
    val len2 = lane.x * lane.x + lane.y * lane.y
    val t = if (len2 < 1e-4f) 0f else (((p.x - from.x) * lane.x + (p.y - from.y) * lane.y) / len2).coerceIn(0f, 1f)
    return (from + lane * t).dist(p) <= LANCE_WIDTH / 2f + r
  }
}
