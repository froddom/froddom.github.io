package com.example.froddom.engine

import com.example.froddom.domain.ActPacing

/**
 * Session 65: Act III's last region, the Sunstone Spire Summit (x 0 = [World.SUMMIT_X], local tiles): golden limestone terraces laid out like the plates of an
 * astrolabe, climbed in an S. From the **foot** in the south-west (the stair back down and the waystone) east to the **first terrace** and its observatory, north to the
 * **Meridian terrace** with another off its west side, then the **Archon's Rest** (safe, like the Hearth Outpost: a hearth and a stash), and last the
 * **Throne Sanctuary**, where Archon Solarius holds the Sunstone Throne ([SolariusFight]). Sunstone Pendulums sweep every span.
 *
 * Its garrison is the Approach's, [GARRISON_BONUS] levels higher (Lv 37–39); Solarius is Lv 40.
 */
object SunstoneSummit {
  const val W = 84f
  const val H = 112f
  val ROOMS: List<IntArray> = listOf(
    intArrayOf(4, 96, 22, 107),   // the foot
    intArrayOf(22, 99, 34, 103),  // first span
    intArrayOf(34, 88, 62, 110),  // the first terrace
    intArrayOf(62, 97, 68, 101),  // span east
    intArrayOf(68, 90, 82, 108),  // the east observatory
    intArrayOf(46, 76, 50, 88),   // second span
    intArrayOf(28, 56, 68, 76),   // the Meridian terrace
    intArrayOf(20, 64, 28, 68),   // span west
    intArrayOf(4, 57, 20, 75),    // the west observatory
    intArrayOf(46, 47, 50, 56),   // third span
    intArrayOf(38, 36, 58, 47),   // the Archon's Rest
    intArrayOf(46, 28, 50, 36),   // the last span
    intArrayOf(26, 4, 70, 28),    // the Throne Sanctuary
  )
  val SPANS: List<Int> = listOf(1, 3, 5, 7, 9, 11)
  val ground: SpireGround by lazy { SpireGround(W.toInt(), H.toInt(), ROOMS, SPANS) }
  /** The safe rest before the throne: creatures never enter it, nor notice a hero inside. */
  val REST = Area(38f, 36f, 58f, 47f)
  /** The Throne Sanctuary: Solarius fights here and nowhere else. */
  val THRONE = Area(26f, 4f, 70f, 28f)

  val ARRIVAL = Vec2(12.6f, 103f)
  val EXIT = Vec2(6.4f, 103.6f)
  val WAYSTONE = Vec2(18.4f, 98.8f)
  val HEARTH = Vec2(42.6f, 42f)
  val STASH = Vec2(54.4f, 39f)
  val SOLARIUS = Vec2(48f, 11.5f)
  /** Session 69: the Starlight Lift to Act IV, in the Rest, and where it sets a hero down again. */
  val STAR_LIFT = Vec2(53.4f, 43.4f)
  val STAR_LIFT_RETURN = Vec2(51.4f, 44.8f)

  /** The Sunstone Throne's seat, against the Sanctuary's north wall (drawing only). */
  val SEAT = Vec2(48f, 4.5f)

  /** The astrolabe plates let into the terraces' floors: a centre and the outermost ring's radius (drawing only). */
  val ASTROLABES: List<Pair<Vec2, Float>> = listOf(
    Vec2(48f, 99f) to 8.4f, Vec2(75f, 99f) to 5.4f, Vec2(48f, 66f) to 8.4f, Vec2(12f, 66f) to 5.8f, Vec2(48f, 15f) to 10f,
  )

  val PROPS: List<Pair<Vec2, CavePropKind>> = listOf(
    Vec2(5.4f, 97.4f) to CavePropKind.CRATE, Vec2(6.6f, 97f) to CavePropKind.BARREL, Vec2(35.4f, 89.4f) to CavePropKind.CRATE, Vec2(60.6f, 108.6f) to CavePropKind.CRATE, Vec2(59.4f, 109f) to CavePropKind.BARREL,
    Vec2(80.6f, 91.4f) to CavePropKind.CRATE, Vec2(80.4f, 106.6f) to CavePropKind.BARREL, Vec2(29.4f, 57.4f) to CavePropKind.CRATE, Vec2(66.6f, 57.4f) to CavePropKind.BARREL, Vec2(66.4f, 74.6f) to CavePropKind.CRATE,
    Vec2(5.4f, 73.6f) to CavePropKind.CRATE, Vec2(6.6f, 74f) to CavePropKind.BARREL, Vec2(39.4f, 45.6f) to CavePropKind.CRATE, Vec2(56.6f, 45.4f) to CavePropKind.BARREL,
  )
  val PILLARS: List<Vec2> = listOf(
    Vec2(38f, 93f), Vec2(58f, 93f), Vec2(38f, 105f), Vec2(58f, 105f), Vec2(34f, 61f), Vec2(62f, 61f), Vec2(34f, 71f), Vec2(62f, 71f),
    Vec2(31f, 9f), Vec2(65f, 9f), Vec2(31f, 23f), Vec2(65f, 23f),
  )
  val BANNERS: List<Vec2> = listOf(
    Vec2(9f, 96f), Vec2(14f, 96f), Vec2(41f, 88f), Vec2(55f, 88f), Vec2(71.6f, 90f), Vec2(78.4f, 90f), Vec2(36f, 56f), Vec2(43f, 56f), Vec2(53f, 56f), Vec2(60f, 56f),
    Vec2(8.6f, 57f), Vec2(15.4f, 57f), Vec2(43f, 36f), Vec2(53f, 36f), Vec2(30f, 4f), Vec2(37f, 4f), Vec2(43.6f, 4f), Vec2(52.4f, 4f), Vec2(59f, 4f), Vec2(66f, 4f),
  )

  const val GARRISON_BONUS = 6
  val CAMPS: List<Pair<EnemyType, Vec2>> = listOf(
    // The first terrace.
    EnemyType.SUN_FALCONER to Vec2(42f, 98f), EnemyType.SUN_FALCONER to Vec2(43f, 104f), EnemyType.BELL_WARDEN to Vec2(48f, 101f), EnemyType.HIGHREACH_CROSSBOW to Vec2(54f, 97f),
    EnemyType.HIGHREACH_CROSSBOW to Vec2(54.6f, 105f), EnemyType.BELL_WARDEN to Vec2(48f, 91.6f), EnemyType.HIGHREACH_CROSSBOW to Vec2(41f, 90.6f),
    // The east observatory.
    EnemyType.BELL_WARDEN to Vec2(75f, 97f), EnemyType.SUN_FALCONER to Vec2(73f, 101.6f), EnemyType.SUN_FALCONER to Vec2(78f, 100f), EnemyType.HIGHREACH_CROSSBOW to Vec2(75f, 105f),
    // The Meridian terrace.
    EnemyType.SUN_FALCONER to Vec2(43f, 70f), EnemyType.SUN_FALCONER to Vec2(53f, 70f), EnemyType.BELL_WARDEN to Vec2(48f, 65f), EnemyType.HIGHREACH_CROSSBOW to Vec2(37f, 65f),
    EnemyType.HIGHREACH_CROSSBOW to Vec2(59f, 65f), EnemyType.BELL_WARDEN to Vec2(42f, 59.6f), EnemyType.BELL_WARDEN to Vec2(54f, 59.6f), EnemyType.HIGHREACH_CROSSBOW to Vec2(64f, 73f),
    // The west one.
    EnemyType.BELL_WARDEN to Vec2(12f, 64f), EnemyType.SUN_FALCONER to Vec2(9f, 68f), EnemyType.SUN_FALCONER to Vec2(15f, 69f), EnemyType.HIGHREACH_CROSSBOW to Vec2(11f, 60f),
  )

  /** The pendulums: across every span (two on the longer ones, a throw apart), and three arches over the Meridian terrace (Session 88: each blade swings under its own). World tiles. */
  fun tracks(x0: Float): List<TrackTrap> {
    var n = 0
    fun blade(a: Vec2, b: Vec2) = TrackTrap(TrackKind.SUN_PENDULUM, a + Vec2(x0, 0f), b + Vec2(x0, 0f), ActPacing.ACT_VI_SUMMIT.first, n++ * 0.72f)
    fun across(y: Float) = blade(Vec2(46.75f, y), Vec2(49.25f, y))
    fun along(x: Float, top: Float) = blade(Vec2(x, top + 0.75f), Vec2(x, top + 3.25f))
    return listOf(
      along(25.8f, 99f), along(30.4f, 99f), along(65f, 97f), across(79.4f), across(84.2f), along(24f, 64f), across(51.4f), across(32f),
      blade(Vec2(35.25f, 73.6f), Vec2(37.75f, 73.6f)), blade(Vec2(39.25f, 73.6f), Vec2(41.75f, 73.6f)), blade(Vec2(56.25f, 73.6f), Vec2(58.75f, 73.6f)),
    )
  }
}
