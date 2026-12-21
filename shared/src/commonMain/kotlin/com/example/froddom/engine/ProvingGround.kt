package com.example.froddom.engine

/**
 * Session 43: the Trap Proving Ground, a hidden dev arena east of the Rift box (world x [World.PROVING_X]) reached only by the
 * TESTING43 Cat ([com.example.froddom.domain.DevPreset]). Proving-local tiles; stone floor over fen water, drawn like the Causeway.
 *
 * - The muster hall on the west (x 1–8) holds the arrival and the portal home.
 * - Course 1, S-Bend Track (Session 45): a winding two-wide snake of eighteen 2 × 2 plates (east, south, east) on the 4-phase fixed
 *   mechanical sequence ([TrackProgram]), stone pillars in the inner corner pocket of each bend, five 1-tile side refuge alcoves, and a
 *   goal platform at the far end.
 * - Course 2, Checkerboard Halls (y 21–27): two 12 × 6 halls (6 × 3 plates each, Session 45) on the checkerboard cycle (Session 47: 3.4 s), with a
 *   stone rest landing between them.
 * - Course 3, Cleaver & Piston Gauntlet (y 38–40): Guillotine Cleavers paired with banked plates, and two stone landings where a
 *   slow guard patrols back and forth.
 * The traps themselves are [Traps.provingGround].
 */
object ProvingGround {
  const val W = 46f
  const val H = 48f
  /** The level the courses' traps and guards are scaled to (the TESTING43 hero is Level 22). */
  const val LEVEL = 20

  val ARRIVAL = Vec2(5.5f, 25f)
  val EXIT = Vec2(3.0f, 29.5f)

  val ROOMS: List<IntArray> = listOf(
    intArrayOf(1, 1, 8, 47),     // the muster hall
    // Course 1 (Session 45): the S-bend's three legs and two corners, the corner pockets, the side refuges and the goal platform.
    intArrayOf(8, 3, 24, 5), intArrayOf(22, 5, 24, 13), intArrayOf(24, 11, 36, 13),
    intArrayOf(20, 5, 22, 7), intArrayOf(24, 9, 26, 11),
    intArrayOf(14, 2, 16, 3), intArrayOf(10, 5, 12, 6), intArrayOf(24, 6, 25, 8), intArrayOf(29, 10, 31, 11), intArrayOf(32, 13, 34, 14),
    intArrayOf(36, 8, 44, 16),
    // Course 2: apron, hall A, rest landing, hall B (Session 45: each 12 tiles long), then the goal platform.
    intArrayOf(8, 21, 37, 27), intArrayOf(37, 20, 45, 28),
    // Course 3: the lane, its two guard landings and the goal platform.
    intArrayOf(8, 38, 36, 40), intArrayOf(15, 36, 19, 42), intArrayOf(26, 36, 30, 42), intArrayOf(36, 35, 44, 43),
  )

  /** Each slow guard's beat across its landing on Course 3 (there and back). */
  val PATROLS: List<List<Vec2>> = listOf(
    listOf(Vec2(17f, 36.8f), Vec2(17f, 41.2f)),
    listOf(Vec2(28f, 36.8f), Vec2(28f, 41.2f)),
  )
  /** The guards walk at this share of their usual pace. */
  const val GUARD_PACE = 0.55f

  /** The courses' signs, drawn on the floor at each start (proving-local). */
  val SIGNS: List<Pair<String, Vec2>> = listOf(
    "Course 1 · S-Bend Track" to Vec2(4.5f, 5.2f),
    "Course 2 · Checkerboard Halls" to Vec2(4.5f, 19.6f),
    "Course 3 · Cleaver Gauntlet" to Vec2(4.5f, 36.6f),
  )
  /** The goal platforms' middles. */
  val GOALS: List<Vec2> = listOf(Vec2(40f, 12f), Vec2(41f, 24f), Vec2(40f, 39f))
}
