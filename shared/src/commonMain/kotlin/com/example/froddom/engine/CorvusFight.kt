package com.example.froddom.engine

/**
 * Session 61: Belfry Master Corvus, the armoured peregrine who winds the Great Bell. He fights to a measure: a run of quick **talon-dashes**, each aimed
 * anew, then one **bell-chime** rung where he stands, then a breather in which he circles, open to anything.
 *
 * The chime is a ring round him ([CHIME_RADIUS]): get out. The Great Bell answers it with an **echo** that rolls over everything *outside* that ring, out to
 * [ECHO_OUTER]: get back in. The echo comes while any Chime-Bell still rings (Quest XI), and whatever has been stilled once he is at half health.
 */
object CorvusFight {
  const val DASH_LENGTH = 6.5f
  const val DASH_WIDTH = 1.1f
  /** The first dash of a run gives this long to read it; the ones chained to it, less. */
  const val DASH_WINDUP = 0.5f
  const val CHAINED_WINDUP = 0.36f
  const val DASH_HIT = 0.85f
  const val DASHES = 2
  const val DASHES_HURT = 3
  const val HURT = 0.5f

  const val CHIME_RADIUS = 3.6f
  const val CHIME_WINDUP = 0.95f
  /** The echo's ring: safe inside [ECHO_INNER], a step within the chime's own edge. */
  const val ECHO_INNER = 3.2f
  const val ECHO_OUTER = 7.5f
  const val ECHO_WINDUP = 0.9f

  /** After the last note he only circles, this far off. */
  const val BREATHER = 1.7f
  const val CIRCLE = 4.2f

  fun dashes(health: Float): Int = if (health <= HURT) DASHES_HURT else DASHES
  fun echoes(health: Float, greatBellSilent: Boolean): Boolean = !greatBellSilent || health <= HURT
  /** Does the echo's ring reach a body whose centre is [dist] from him? */
  fun echoStrikes(dist: Float): Boolean = dist > ECHO_INNER && dist <= ECHO_OUTER
}
