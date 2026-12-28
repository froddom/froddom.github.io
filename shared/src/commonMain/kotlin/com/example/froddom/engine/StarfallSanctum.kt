package com.example.froddom.engine

/**
 * Session 69: Act IV's first region, the Starfall Sanctum (x 0 = [World.STARFALL_X], local tiles): an observatory hung in the night above the Spire, at the end of the Astral Bridge.
 * From the **Astronomer's Lee** in the south-west (safe: the lift back, the waystone, Lyra, a hearth and a stash) east to the **lower terrace**, north to the
 * **Orrery terrace** with the **fallen observatory** off its west side, and last the **Star-Seer's dais**, where Aelira listens to the fallen star ([AeliraFight]).
 *
 * Fallen star-crystals stand about it, and **Pulsing Astral Wells** ([WELLS]) gather light and burst wherever the star's pieces came through the floor.
 */
object StarfallSanctum {
  const val W = 72f
  const val H = 104f
  val ROOMS: List<IntArray> = listOf(
    intArrayOf(4, 81, 24, 101),   // the Astronomer's Lee (Session 95: five rows deeper, for its trader and forge; Session 96: four more, for the endgame's stations)
    intArrayOf(24, 94, 32, 98),   // first span
    intArrayOf(32, 82, 62, 102),  // the lower terrace
    intArrayOf(46, 72, 50, 82),   // second span
    intArrayOf(28, 50, 68, 72),   // the Orrery terrace
    intArrayOf(20, 58, 28, 62),   // span west
    intArrayOf(4, 50, 20, 70),    // the fallen observatory
    intArrayOf(46, 42, 50, 50),   // the last span
    intArrayOf(26, 12, 70, 42),   // the Star-Seer's dais
  )
  val SPANS: List<Int> = listOf(1, 3, 5, 7)
  val ground: SpireGround by lazy { SpireGround(W.toInt(), H.toInt(), ROOMS, SPANS) }
  /** The Act's safe corner: creatures never enter it, nor notice a hero inside. */
  val LEE = Area(4f, 81f, 24f, 101f)
  /** The Star-Seer's dais: Aelira fights here and nowhere else. */
  val DAIS = Area(26f, 12f, 70f, 42f)

  val ARRIVAL = Vec2(12.8f, 97.8f)
  val EXIT = Vec2(7.2f, 98.2f)
  /** Session 95: in the middle, between the trader and the forge, so a hero who wakes here sees both. */
  val WAYSTONE = Vec2(13.4f, 87.8f)
  /** Session 96: the endgame's two stations, the same as Oakhaven's, either side of the waystone, so whoever ends Act IV can go on from here. */
  val RIFT_STONE = Vec2(8.6f, 85.2f)
  val ASTROLABE = Vec2(18.2f, 85.2f)
  val HEARTH = Vec2(13f, 93.6f)
  val STASH = Vec2(6.6f, 94.6f)
  /** Session 95: the Lee's trader and forge, which make it a town like Oakhaven, and what stands about them. */
  val TRADER = Vec2(7.4f, 90.6f)
  val SMITH = Vec2(17.6f, 90.4f)
  val TOWN_PROPS: List<Pair<Vec2, CavePropKind>> = listOf(
    Vec2(7.4f, 89.2f) to CavePropKind.STALL, Vec2(5.2f, 89f) to CavePropKind.CRATE, Vec2(9.4f, 88.8f) to CavePropKind.BARREL,
    Vec2(20.1f, 90.2f) to CavePropKind.SMITHY, Vec2(18.6f, 91.1f) to CavePropKind.ANVIL, Vec2(22.4f, 91.4f) to CavePropKind.FORGE, Vec2(22.6f, 87f) to CavePropKind.CRATE,
  )
  /** Session 88: the Return Portal of a Town Portal cast anywhere in Act IV, in the Lee. */
  val PORTAL = Vec2(15.4f, 97f)
  val LYRA = Vec2(20.4f, 98.6f)
  val AELIRA = Vec2(48f, 21f)
  /** The arch against the dais's north wall: dark until Quest XIII is done, and then (Session 70) the way onto the [AstralCauseway]. */
  val STAR_ROAD = Vec2(48f, 13.3f)

  /** Where the fallen star came up through the floor. */
  val WELLS: List<Vec2> = listOf(
    Vec2(38f, 86f), Vec2(43.6f, 99f), Vec2(57.6f, 92.4f), Vec2(48f, 77f),
    Vec2(33f, 55f), Vec2(48f, 68.4f), Vec2(62.6f, 65f), Vec2(41.6f, 61f), Vec2(24f, 60f), Vec2(8f, 57f), Vec2(14.6f, 66.4f),
  )
  const val WELL_RADIUS = 2.3f
  /** From one burst to the next, of which the light gathers for [WELL_FUSE]. */
  const val WELL_PERIOD = 5.4f
  const val WELL_FUSE = 1.5f
  /** A well further from the hero than this is left alone. */
  const val WELL_EARSHOT = 20f

  /** The orreries let into the terraces' floors: a centre and the outermost ring's radius (drawing only). */
  val ORRERIES: List<Pair<Vec2, Float>> = listOf(Vec2(47f, 92f) to 7.6f, Vec2(48f, 61f) to 8.6f, Vec2(12f, 60f) to 5.8f, Vec2(48f, 27f) to 11.5f)

  val PROPS: List<Pair<Vec2, CavePropKind>> = listOf(
    Vec2(5.2f, 100f), Vec2(33.6f, 84f), Vec2(60.4f, 100.4f), Vec2(34f, 100.4f), Vec2(60.4f, 84f), Vec2(29.8f, 52f), Vec2(66.2f, 52f), Vec2(66.2f, 70.2f), Vec2(30f, 70.2f),
    Vec2(5.8f, 52f), Vec2(18.2f, 68.2f), Vec2(5.8f, 68.4f), Vec2(28.2f, 14.6f), Vec2(67.8f, 14.6f), Vec2(28.2f, 40f), Vec2(67.8f, 40f),
  ).map { it to CavePropKind.STAR_CRYSTAL }
  val PILLARS: List<Vec2> = listOf(
    Vec2(35.4f, 93f), Vec2(58.6f, 86.6f), Vec2(58.6f, 98.4f), Vec2(33f, 64f), Vec2(63f, 58f), Vec2(39f, 70.4f), Vec2(57f, 70.4f), Vec2(32f, 19f), Vec2(64f, 19f), Vec2(32f, 35f), Vec2(64f, 35f),
  )
  val BANNERS: List<Vec2> = listOf(
    Vec2(10.6f, 81f), Vec2(16.2f, 81f), Vec2(40f, 82f), Vec2(55f, 82f), Vec2(36f, 50f), Vec2(43f, 50f), Vec2(53f, 50f), Vec2(60f, 50f), Vec2(8.6f, 50f), Vec2(15.4f, 50f),
    Vec2(31f, 12f), Vec2(37f, 12f), Vec2(43f, 12f), Vec2(53f, 12f), Vec2(59f, 12f), Vec2(65f, 12f),
  )

  val CAMPS: List<Pair<EnemyType, Vec2>> = listOf(
    // The lower terrace.
    EnemyType.VOID_OWL_KNIGHT to Vec2(42f, 91f), EnemyType.VOID_OWL_KNIGHT to Vec2(43f, 95.4f), EnemyType.STARFALL_STARGAZER to Vec2(47f, 85f), EnemyType.ASTRAL_GOLEM to Vec2(48.6f, 93f),
    EnemyType.STARFALL_STARGAZER to Vec2(54f, 88f), EnemyType.STARFALL_STARGAZER to Vec2(54.6f, 97.4f),
    // The Orrery terrace.
    EnemyType.VOID_OWL_KNIGHT to Vec2(43f, 65.6f), EnemyType.VOID_OWL_KNIGHT to Vec2(53f, 65.6f), EnemyType.ASTRAL_GOLEM to Vec2(48f, 61f), EnemyType.STARFALL_STARGAZER to Vec2(37f, 59f),
    EnemyType.STARFALL_STARGAZER to Vec2(59f, 60.4f), EnemyType.ASTRAL_GOLEM to Vec2(42f, 54f), EnemyType.ASTRAL_GOLEM to Vec2(54f, 54f), EnemyType.STARFALL_STARGAZER to Vec2(48f, 53f),
    EnemyType.VOID_OWL_KNIGHT to Vec2(63f, 69f), EnemyType.VOID_OWL_KNIGHT to Vec2(35f, 68f),
    // The fallen observatory.
    EnemyType.ASTRAL_GOLEM to Vec2(12f, 60f), EnemyType.VOID_OWL_KNIGHT to Vec2(9f, 63f), EnemyType.VOID_OWL_KNIGHT to Vec2(15.6f, 62f), EnemyType.STARFALL_STARGAZER to Vec2(11f, 53.6f),
    EnemyType.STARFALL_STARGAZER to Vec2(16f, 55f),
  )
}
