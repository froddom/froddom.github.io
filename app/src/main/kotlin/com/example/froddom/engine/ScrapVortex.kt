package com.example.froddom.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2

/**
 * Session 11: Foreman Ironwhisker's signature Collapsing Scrap-Vortex. A wide ring of burning clockwork
 * and slag segments springs up around him ([FUSE] s of telegraph, harmless), then contracts onto him
 * over [CONTRACT] s. The ring is solid except for [GAP_COUNT] evenly spaced safe gaps, each
 * [GAP_WIDTH] radians wide, at a random rotation per cast. A hero whose body the moving ring passes
 * over is struck once for [CombatEngine.bossSlamHit] (`AttackKind.SCRAP_VORTEX`), unless they stand in
 * a gap (or are mid-dash: invulnerable skills dodge it as usual). It starts at [START_RADIUS], wider
 * than the hero's kiting range, and moves faster than the hero walks, so it can't be outrun: the
 * answer is to step into a gap's wedge, or dash through the wall as it arrives.
 *
 * Pure geometry, no Android imports. A vortex is a [Hazard] of kind [HazardKind.SCRAP_RING] centred
 * on the Foreman's position when cast, with [Hazard.angle] = the first gap's centre.
 */
object ScrapVortex {
  const val FUSE = 0.8f
  const val CONTRACT = 2.4f
  const val LIFE = FUSE + CONTRACT
  const val START_RADIUS = 12f
  const val END_RADIUS = 0.9f
  /** The ring's thickness (tiles): a hero is hit while their body overlaps this band. */
  const val BAND = 0.7f
  const val GAP_COUNT = 3
  /** Each safe gap's angular width (~43°). */
  const val GAP_WIDTH = 0.75f
  /** The first cast comes this long into the sealed fight; then every [INTERVAL] s ([INTERVAL_ENRAGED] below 50%). */
  const val FIRST_DELAY = 5f
  const val INTERVAL = 8.5f
  const val INTERVAL_ENRAGED = 6.5f

  private const val TAU = (2.0 * PI).toFloat()

  /** The ring's radius [age] seconds after the cast: full during the fuse, then shrinking linearly. */
  fun radiusAt(age: Float): Float {
    if (age <= FUSE) return START_RADIUS
    val p = ((age - FUSE) / CONTRACT).coerceIn(0f, 1f)
    return START_RADIUS + (END_RADIUS - START_RADIUS) * p
  }

  /** Is the ring live (contracting and able to hurt) at [age]? */
  fun live(age: Float): Boolean = age > FUSE && age <= LIFE

  /** The centre angle of each safe gap for a ring whose first gap is at [rotation]. */
  fun gapCentres(rotation: Float): List<Float> = List(GAP_COUNT) { i -> rotation + i * TAU / GAP_COUNT }

  /** Smallest absolute difference between two angles, in [0, π]. */
  fun angleDiff(a: Float, b: Float): Float {
    var d = (a - b) % TAU
    if (d < 0f) d += TAU
    return if (d > PI.toFloat()) TAU - d else d
  }

  /** Is the point [p] inside one of the safe gaps' wedges of a ring at [center] rotated by [rotation]? */
  fun inGap(center: Vec2, rotation: Float, p: Vec2): Boolean {
    if (p.dist(center) < 1e-4f) return false
    val a = atan2(p.y - center.y, p.x - center.x)
    return gapCentres(rotation).any { angleDiff(a, it) <= GAP_WIDTH / 2f }
  }

  /**
   * Does the ring sweep over a body of [bodyRadius] at [p] between ages [fromAge] and [toAge]? The band
   * travelled in that step is checked as a whole, so a large frame step can't tunnel past the hero.
   */
  fun sweeps(center: Vec2, rotation: Float, fromAge: Float, toAge: Float, p: Vec2, bodyRadius: Float): Boolean {
    if (!live(toAge)) return false
    val outer = radiusAt(maxOf(fromAge, FUSE)) + BAND / 2f + bodyRadius
    val inner = radiusAt(toAge) - BAND / 2f - bodyRadius
    val d = p.dist(center)
    if (d < inner || d > outer) return false
    return !inGap(center, rotation, p)
  }

  /** Does the ring's band currently overlap a body at [p] (ignoring gaps)? For drawing and tests. */
  fun onBand(center: Vec2, age: Float, p: Vec2, bodyRadius: Float): Boolean =
    abs(p.dist(center) - radiusAt(age)) <= BAND / 2f + bodyRadius
}
