package com.example.froddom.engine

/**
 * Session 71: Act IV's third region and its end, the Star-Crown Observatory (x 0 = [World.OBSERVATORY_X], local tiles): terraces of celestial marble adrift past the Star-Gate
 * behind Malakor's altar. From the **Firmament Porch** in the south-west (safe: the gate back, the waystone, a hearth and a stash) east along the **lower terrace**, north to
 * the **armillary court**, and east again to the **Star-Crown Throne**, where Celestial Sovereign Aurelion sits ([AurelionFight]).
 *
 * Its garrison is the Sanctum's, [GARRISON_BONUS] levels higher (Lv 48–50).
 */
object StarCrownObservatory {
  const val W = 114f
  const val H = 62f
  const val GARRISON_BONUS = 7
  val ROOMS: List<IntArray> = listOf(
    intArrayOf(4, 44, 24, 56),   // the Firmament Porch
    intArrayOf(24, 47, 33, 53),  // first span
    intArrayOf(33, 42, 62, 58),  // the lower terrace
    intArrayOf(45, 34, 51, 42),  // span north
    intArrayOf(30, 14, 64, 34),  // the armillary court
    intArrayOf(64, 21, 72, 27),  // the last span
    intArrayOf(72, 8, 110, 40),  // the Star-Crown Throne
  )
  val SPANS: List<Int> = listOf(1, 3, 5)
  val ground: SpireGround by lazy { SpireGround(W.toInt(), H.toInt(), ROOMS, SPANS) }
  /** Safe: creatures never enter it, nor notice a hero inside. */
  val PORCH = Area(4f, 44f, 24f, 56f)
  /** Aurelion fights here and nowhere else. */
  val THRONE = Area(72f, 8f, 110f, 40f)

  val ARRIVAL = Vec2(9.6f, 49.4f)
  /** The gate back to the Causeway. */
  val EXIT = Vec2(8f, 45.3f)
  val WAYSTONE = Vec2(19.6f, 47.2f)
  val HEARTH = Vec2(14f, 47f)
  val STASH = Vec2(6.6f, 53.6f)
  /** The Throne itself (drawing only) and its Sovereign, before it. */
  val SEAT = Vec2(91f, 9.6f)
  val AURELION = Vec2(91f, 19f)

  /** Golden astrolabes let into the marble, their rings turning: a centre and the outermost ring's radius (drawing only). */
  val ASTROLABES: List<Pair<Vec2, Float>> = listOf(Vec2(47.5f, 50f) to 6.6f, Vec2(47f, 24f) to 8.2f, Vec2(91f, 24f) to 13f)

  val PROPS: List<Pair<Vec2, CavePropKind>> = listOf(
    Vec2(22.4f, 54.6f), Vec2(34.6f, 43.8f), Vec2(34.6f, 56.4f), Vec2(60.4f, 43.8f), Vec2(60.4f, 56.4f), Vec2(31.6f, 15.8f), Vec2(62.4f, 15.8f), Vec2(31.6f, 32.4f), Vec2(62.4f, 32.4f),
    Vec2(74f, 10.4f), Vec2(108f, 10.4f), Vec2(74f, 38.2f), Vec2(108f, 38.2f),
  ).map { it to CavePropKind.STAR_CRYSTAL }
  /** None in the middle of the Throne: nothing may stand in the way of the Sanctuary Dome. */
  val PILLARS: List<Vec2> = listOf(Vec2(40f, 44f), Vec2(55f, 44f), Vec2(40f, 56f), Vec2(55f, 56f), Vec2(37f, 19f), Vec2(57f, 19f), Vec2(37f, 29.4f), Vec2(57f, 29.4f))
  val BANNERS: List<Vec2> = listOf(
    Vec2(11.4f, 44f), Vec2(16.8f, 44f), Vec2(22f, 44f), Vec2(37.4f, 42f), Vec2(43f, 42f), Vec2(53f, 42f), Vec2(58f, 42f), Vec2(35f, 14f), Vec2(41f, 14f), Vec2(47f, 14f), Vec2(53f, 14f), Vec2(59f, 14f),
    Vec2(77f, 8f), Vec2(81f, 8f), Vec2(85f, 8f), Vec2(97f, 8f), Vec2(101f, 8f), Vec2(105f, 8f),
  )

  val CAMPS: List<Pair<EnemyType, Vec2>> = listOf(
    // The lower terrace.
    EnemyType.VOID_OWL_KNIGHT to Vec2(42f, 47.4f), EnemyType.VOID_OWL_KNIGHT to Vec2(42.6f, 52.4f), EnemyType.STARFALL_STARGAZER to Vec2(49f, 46f), EnemyType.ASTRAL_GOLEM to Vec2(50f, 50.6f),
    EnemyType.STARFALL_STARGAZER to Vec2(52f, 55f), EnemyType.VOID_OWL_KNIGHT to Vec2(58f, 49f), EnemyType.ASTRAL_GOLEM to Vec2(58.6f, 53f),
    // The armillary court.
    EnemyType.VOID_OWL_KNIGHT to Vec2(45f, 29.6f), EnemyType.VOID_OWL_KNIGHT to Vec2(51f, 30f), EnemyType.ASTRAL_GOLEM to Vec2(47.4f, 24f), EnemyType.STARFALL_STARGAZER to Vec2(35f, 24f),
    EnemyType.STARFALL_STARGAZER to Vec2(43f, 18f), EnemyType.ASTRAL_GOLEM to Vec2(40f, 25f), EnemyType.VOID_OWL_KNIGHT to Vec2(34.6f, 29f), EnemyType.STARFALL_STARGAZER to Vec2(53f, 17.6f),
    EnemyType.VOID_OWL_KNIGHT to Vec2(59f, 22f), EnemyType.ASTRAL_GOLEM to Vec2(60f, 26.6f), EnemyType.VOID_OWL_KNIGHT to Vec2(54.6f, 24f),
  )
}
