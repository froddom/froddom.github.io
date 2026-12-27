package com.example.froddom.engine

import com.example.froddom.domain.ActPacing

/**
 * Session 61: Act III's second region, the Clockwork Belfry (x 0 = [World.BELFRY_X], local tiles): a limestone bell-tower climbed from south to north, terrace
 * over terrace, on brass walkways swept by Sunstone Pendulums. From the foot (the way back down and the waystone) to the **lower terrace**, with a chime-house
 * off either side; the **Mid-Spire Landing** (safe, like the Hearth Outpost: a stash, and since Session 88 no hearth: the Outpost's is a gate away); the **upper terrace**; and the **crown** under the Great Bell, where
 * Belfry Master Corvus waits ([CorvusFight]). Each of the three Chime-Bells that drive the Great Bell hangs on a north wall, guarded.
 *
 * Its garrison is the Approach's, [GARRISON_BONUS] levels higher (Lv 34–36); Corvus is Lv 37.
 */
object ClockworkBelfry {
  const val W = 72f
  const val H = 116f
  val ROOMS: List<IntArray> = listOf(
    intArrayOf(26, 100, 46, 111), // the foot
    intArrayOf(34, 92, 38, 100),  // first walkway
    intArrayOf(20, 74, 52, 92),   // the lower terrace
    intArrayOf(14, 81, 20, 85),   // walkway west
    intArrayOf(2, 75, 14, 91),    // the west chime-house
    intArrayOf(52, 81, 58, 85),   // walkway east
    intArrayOf(58, 75, 70, 91),   // the east chime-house
    intArrayOf(34, 65, 38, 74),   // second walkway
    intArrayOf(26, 53, 46, 65),   // the Mid-Spire Landing
    intArrayOf(34, 45, 38, 53),   // third walkway
    intArrayOf(16, 29, 56, 45),   // the upper terrace
    intArrayOf(34, 22, 38, 29),   // the last walkway
    intArrayOf(19, 4, 53, 22),    // the crown
  )
  val SPANS: List<Int> = listOf(1, 3, 5, 7, 9, 11)
  val ground: SpireGround by lazy { SpireGround(W.toInt(), H.toInt(), ROOMS, SPANS) }
  /** The terraces' steps: a room, and the row whose north edge is a riser (drawing only). */
  val STEPS: List<Pair<Int, Int>> = listOf(2 to 84, 2 to 79, 10 to 40, 10 to 35, 12 to 17)
  fun isStep(x: Int, y: Int): Boolean = STEPS.any { (room, row) -> y == row && x >= ROOMS[room][0] && x < ROOMS[room][2] }
  /** The safe landing half-way up: creatures never enter it, nor notice a hero inside. */
  val LANDING = Area(26f, 53f, 46f, 65f)

  val ARRIVAL = Vec2(36f, 107f)
  val EXIT = Vec2(28.4f, 107.6f)
  val WAYSTONE = Vec2(42f, 103.4f)
  val STASH = Vec2(42.6f, 56f)
  /** The Chime-Bells, each at the foot of the wall it hangs on: the two chime-houses' and the upper terrace's. */
  val BELLS: List<Vec2> = listOf(Vec2(8f, 75.7f), Vec2(64f, 75.7f), Vec2(22f, 29.7f))
  /** A Chime-Bell can't be stilled while one of the garrison that lives this near it stands. */
  const val BELL_GUARD = 6.5f
  /** The Great Bell, on the crown's north wall (drawing only). */
  val GREAT_BELL = Vec2(36f, 4.1f)
  val CORVUS = Vec2(36f, 10.5f)
  /** Session 65: the last stair, up to the [SunstoneSummit] (locked until Corvus falls), and where it lets out coming down. */
  val SUMMIT_GATE = Vec2(45.8f, 4.05f)
  val SUMMIT_RETURN = Vec2(45.8f, 6.6f)

  val PROPS: List<Pair<Vec2, CavePropKind>> = listOf(
    Vec2(27.4f, 101.6f) to CavePropKind.CRATE, Vec2(28.6f, 101.2f) to CavePropKind.BARREL, Vec2(44.6f, 109.6f) to CavePropKind.CRATE,
    Vec2(21.4f, 75.6f) to CavePropKind.CRATE, Vec2(22.6f, 75.2f) to CavePropKind.BARREL, Vec2(50.6f, 75.4f) to CavePropKind.CRATE, Vec2(50.4f, 90.4f) to CavePropKind.BARREL,
    Vec2(3.4f, 89.6f) to CavePropKind.CRATE, Vec2(4.6f, 90f) to CavePropKind.BARREL, Vec2(68.6f, 89.6f) to CavePropKind.CRATE, Vec2(67.4f, 90f) to CavePropKind.BARREL,
    Vec2(27.4f, 54.6f) to CavePropKind.BARREL, Vec2(28.6f, 54.2f) to CavePropKind.CRATE, Vec2(44.6f, 63.6f) to CavePropKind.CRATE,
    Vec2(54.6f, 30.4f) to CavePropKind.CRATE, Vec2(53.4f, 30f) to CavePropKind.BARREL, Vec2(17.4f, 43.6f) to CavePropKind.CRATE,
  )
  val PILLARS: List<Vec2> = listOf(
    Vec2(26f, 79f), Vec2(46f, 79f), Vec2(26f, 88f), Vec2(46f, 88f), Vec2(30f, 33.4f), Vec2(42f, 33.4f), Vec2(26f, 9f), Vec2(46f, 9f), Vec2(26f, 17f), Vec2(46f, 17f),
  )
  val BANNERS: List<Vec2> = listOf(
    Vec2(32f, 100f), Vec2(40f, 100f), Vec2(30f, 74f), Vec2(42f, 74f), Vec2(4.6f, 75f), Vec2(11.4f, 75f), Vec2(60.6f, 75f), Vec2(67.4f, 75f), Vec2(32f, 53f), Vec2(40f, 53f),
    Vec2(26f, 29f), Vec2(32f, 29f), Vec2(40f, 29f), Vec2(48f, 29f), Vec2(23f, 4f), Vec2(29.6f, 4f), Vec2(41.4f, 4f), Vec2(50.2f, 4f),
  )

  const val GARRISON_BONUS = 3
  val CAMPS: List<Pair<EnemyType, Vec2>> = listOf(
    // The lower terrace: Falconers to the fore, bolts from behind, a Warden before the way up.
    EnemyType.SUN_FALCONER to Vec2(29f, 85f), EnemyType.SUN_FALCONER to Vec2(43f, 85f), EnemyType.HIGHREACH_CROSSBOW to Vec2(31f, 77f), EnemyType.HIGHREACH_CROSSBOW to Vec2(41f, 77f),
    EnemyType.BELL_WARDEN to Vec2(36f, 80f),
    // The west chime-house.
    EnemyType.BELL_WARDEN to Vec2(8f, 79.6f), EnemyType.HIGHREACH_CROSSBOW to Vec2(4.6f, 78.6f), EnemyType.SUN_FALCONER to Vec2(11f, 80.4f), EnemyType.HIGHREACH_CROSSBOW to Vec2(6.6f, 87.4f),
    // The east one.
    EnemyType.BELL_WARDEN to Vec2(64f, 79.6f), EnemyType.SUN_FALCONER to Vec2(61f, 80.4f), EnemyType.SUN_FALCONER to Vec2(67f, 79.6f), EnemyType.HIGHREACH_CROSSBOW to Vec2(65.4f, 87.4f),
    // The upper terrace, its bell to the west.
    EnemyType.BELL_WARDEN to Vec2(22f, 33.6f), EnemyType.HIGHREACH_CROSSBOW to Vec2(18.6f, 32.4f), EnemyType.SUN_FALCONER to Vec2(25.4f, 33f),
    EnemyType.BELL_WARDEN to Vec2(36f, 33f), EnemyType.HIGHREACH_CROSSBOW to Vec2(50f, 32.4f), EnemyType.SUN_FALCONER to Vec2(47f, 34.6f), EnemyType.SUN_FALCONER to Vec2(51f, 41.4f),
    // The crown's own guard, at the head of the stair.
    EnemyType.HIGHREACH_CROSSBOW to Vec2(22f, 7.4f), EnemyType.HIGHREACH_CROSSBOW to Vec2(50f, 7.4f), EnemyType.SUN_FALCONER to Vec2(31f, 18.4f), EnemyType.SUN_FALCONER to Vec2(41f, 18.4f),
  )

  /** The pendulums: across every walkway (two on the longer ones, a throw apart), and two arcades of two over the upper terrace (Session 88: each blade swings under its own arch). World tiles. */
  fun tracks(x0: Float): List<TrackTrap> {
    var n = 0
    fun blade(a: Vec2, b: Vec2) = TrackTrap(TrackKind.SUN_PENDULUM, a + Vec2(x0, 0f), b + Vec2(x0, 0f), ActPacing.ACT_VI_BELFRY.first, n++ * 0.72f)
    fun across(y: Float) = blade(Vec2(34.75f, y), Vec2(37.25f, y))
    fun along(x: Float) = blade(Vec2(x, 81.75f), Vec2(x, 84.25f))
    return listOf(
      across(96f), along(17f), along(55f), across(67.4f), across(71.8f), across(49f), across(25.5f), blade(Vec2(22.25f, 38f), Vec2(24.75f, 38f)), blade(Vec2(26.25f, 38f), Vec2(28.75f, 38f)),
      blade(Vec2(43.25f, 38f), Vec2(45.75f, 38f)), blade(Vec2(47.25f, 38f), Vec2(49.75f, 38f)),
    )
  }
}
