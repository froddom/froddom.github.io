package com.example.froddom.engine

/**
 * Session 70: Lord Malakor, the Void-Shattered Warden, the boss of Act IV's second chapter. All of him is told on the ground first.
 *
 *  1. (100–50%) the **Astral Rift Pull**: he marks the spot the hero stands on, a rift opens there, drags at a hero within [RIFT_REACH] of it (slower than they walk) and bursts
 *     [RIFT_FUSE] later; and he closes in for the **Void Cleave**, a wide crescent before him.
 *  2. (≤ 50%) his Void-Shattered Awakening: **Void Lightning** ([BOLTS] strikes round the hero, one after another), and the cleaves wind up and follow one another faster.
 *
 * He fights on his altar only, and is whole again when the hero leaves it.
 */
object MalakorFight {
  const val CLEAVE_RADIUS = 5f
  const val CLEAVE_ARC = 2.6f
  const val CLEAVE_WINDUP = 0.95f

  const val RIFT_WINDUP = 1f
  const val RIFT_RADIUS = 2.9f
  const val RIFT_REACH = 9f
  /** Tiles a second: under half a hero's walk, so a rift can always be walked out of. */
  const val RIFT_PULL = 1.6f
  const val RIFT_FUSE = 1.9f

  const val BOLTS = 5
  const val BOLT_WINDUP = 0.7f
  const val BOLT_RADIUS = 1.5f
  const val BOLT_FUSE = 0.95f
  const val BOLT_STAGGER = 0.22f
  const val BOLT_SPREAD = 2.7f

  const val PHASE_TWO = 0.5f
  /** Phase two's cleave wind-up, of phase one's; and his breathers in each. */
  const val HASTE = 0.72f
  const val BREATHER = 1.15f
  const val LATE_BREATHER = 0.7f
  /** How near he likes to stand; and how long he walks after a hero out of his blade's reach before he thinks of something else. */
  const val STAND = 3.2f
  const val STRIDE = 1.5f

  /** His next attack: the [beat]th since this phase began, the hero [dist] away; null: he walks on towards them. Never a second rift while one stands open. */
  fun next(beat: Int, phaseTwo: Boolean, dist: Float, riftOpen: Boolean): AttackKind? {
    val cleave = if (dist < CLEAVE_RADIUS - 0.3f) AttackKind.VOID_CLEAVE else null
    return if (phaseTwo) when (beat % 4) {
      0 -> AttackKind.VOID_LIGHTNING
      2 -> if (riftOpen) cleave else AttackKind.ASTRAL_RIFT
      else -> cleave
    } else if (beat % 3 == 0 && !riftOpen) AttackKind.ASTRAL_RIFT else cleave
  }

  fun cleaveWindup(phaseTwo: Boolean): Float = CLEAVE_WINDUP * (if (phaseTwo) HASTE else 1f)
  fun breather(phaseTwo: Boolean): Float = if (phaseTwo) LATE_BREATHER else BREATHER

  /** Where the lightning strikes a hero at [hero] walking [way] (zero: standing): on them, ahead, to either side and behind, in that order. */
  fun bolts(hero: Vec2, way: Vec2, from: Vec2): List<Vec2> {
    val ahead = way.normalized().let { if (it == Vec2.ZERO) (hero - from).normalized() else it }.let { if (it == Vec2.ZERO) Vec2(0f, 1f) else it }
    val side = Vec2(-ahead.y, ahead.x)
    return listOf(hero, hero + ahead * BOLT_SPREAD, hero + side * BOLT_SPREAD, hero + side * -BOLT_SPREAD, hero + ahead * -BOLT_SPREAD)
  }
  fun boltFuse(i: Int): Float = BOLT_FUSE + BOLT_STAGGER * i

  /** How far a rift at [rift] drags a hero at [hero] in [dt] seconds. */
  fun pull(rift: Vec2, hero: Vec2, dt: Float): Vec2 {
    val way = rift - hero
    val d = way.length
    return if (d < 0.1f || d > RIFT_REACH) Vec2.ZERO else way.normalized() * minOf(d, RIFT_PULL * dt)
  }
}
