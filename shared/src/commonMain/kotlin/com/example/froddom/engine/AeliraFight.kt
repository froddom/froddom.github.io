package com.example.froddom.engine

/**
 * Session 69: Star-Seer Aelira, the boss of Act IV's first chapter. All of her is told on the ground first.
 *
 *  1. (100–50%) **Meteor Call**: she looks up, and [METEORS] stars come down one after another, the first on the hero, the others where they are heading and where they would turn; she
 *     may be struck all the while. A hero at arm's length gets the **Crescent Glaive Sweep** every other turn: a wide half-moon before her.
 *  2. (≤ 50%) her Astral Awakening: the **Astral Nova Ring** ([RING_INNER]–[RING_OUTER]) round her, safe close in and far out, and the stars fall [HASTE] as slowly.
 *
 * She fights on her dais only, and is whole again when the hero leaves it.
 */
object AeliraFight {
  const val SWEEP_RADIUS = 4.6f
  const val SWEEP_ARC = 2.7f
  const val SWEEP_WINDUP = 0.85f

  const val METEORS = 3
  const val CALL_WINDUP = 0.8f
  const val METEOR_RADIUS = 2.2f
  /** From her call to the first star's landing, and from each to the next. */
  const val METEOR_FUSE = 1.15f
  const val METEOR_STAGGER = 0.4f
  /** How far ahead of the hero (and how far aside) the second and third stars are aimed. */
  const val METEOR_LEAD = 2.6f

  const val RING_INNER = 3.1f
  const val RING_OUTER = 8.4f
  const val RING_WINDUP = 1.25f

  const val PHASE_TWO = 0.5f
  /** Phase two's call, fuses and breathers, of phase one's. */
  const val HASTE = 0.72f
  const val BREATHER = 1.15f
  /** How near she likes to stand. */
  const val STAND = 3.6f

  /** Her next attack: the [beat]th since this phase began, the hero [dist] away. */
  fun next(beat: Int, phaseTwo: Boolean, dist: Float): AttackKind {
    val near = if (dist < SWEEP_RADIUS) AttackKind.CRESCENT_SWEEP else AttackKind.METEOR_CALL
    return if (phaseTwo) when (beat % 3) { 0 -> AttackKind.ASTRAL_NOVA; 1 -> AttackKind.METEOR_CALL; else -> near } else if (beat % 2 == 0) AttackKind.METEOR_CALL else near
  }

  fun ringStrikes(dist: Float): Boolean = dist > RING_INNER && dist <= RING_OUTER

  /** Where the stars fall on a hero at [hero] who is walking [way] (zero: standing, and then they fall round them, away from her at [from]). */
  fun stars(hero: Vec2, way: Vec2, from: Vec2): List<Vec2> {
    val ahead = way.normalized().let { if (it == Vec2.ZERO) (hero - from).normalized() else it }.let { if (it == Vec2.ZERO) Vec2(0f, 1f) else it }
    val side = Vec2(-ahead.y, ahead.x)
    return listOf(hero, hero + ahead * METEOR_LEAD, hero + side * METEOR_LEAD)
  }
  fun fuse(i: Int, phaseTwo: Boolean): Float = (METEOR_FUSE + METEOR_STAGGER * i) * (if (phaseTwo) HASTE else 1f)
}
