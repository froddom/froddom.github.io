package com.example.froddom.engine

/**
 * Session 43: the Trap Proving Ground, a hidden dev arena east of the Rift box (world x [World.PROVING_X]) reached only by the
 * TESTING43 Cat ([com.example.froddom.domain.DevPreset]). Proving-local tiles; stone floor over fen water, drawn like the Causeway.
 *
 * - The muster hall on the west (x 1–8) holds the arrival and the portal home.
 * - Course 1, Bridge Pistons (y 6–8): a 28-tile, two-wide bridge of fourteen 2 × 2 plates alternating Bank A / Bank B, with two stone
 *   rest alcoves off its north side and a goal platform at the far end.
 * - Course 2, Checkerboard Halls (y 21–27): two 8 × 6 halls (4 × 3 plates each) with a stone rest landing between them.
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
    // Course 1: the bridge, its two rest alcoves and its goal platform.
    intArrayOf(8, 6, 36, 8),
    intArrayOf(16, 4, 18, 6), intArrayOf(26, 4, 28, 6),
    intArrayOf(36, 3, 44, 11),
    // Course 2: apron, hall A, rest landing, hall B, then the goal platform.
    intArrayOf(8, 21, 30, 27), intArrayOf(30, 20, 38, 28),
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
    "Course 1 · Bridge Pistons" to Vec2(4.5f, 5.2f),
    "Course 2 · Checkerboard Halls" to Vec2(4.5f, 19.6f),
    "Course 3 · Cleaver Gauntlet" to Vec2(4.5f, 36.6f),
  )
  /** The goal platforms' middles. */
  val GOALS: List<Vec2> = listOf(Vec2(40f, 7f), Vec2(34f, 24f), Vec2(40f, 39f))
}
