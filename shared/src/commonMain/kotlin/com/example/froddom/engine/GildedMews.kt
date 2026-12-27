package com.example.froddom.engine

import com.example.froddom.domain.ActPacing

/**
 * Session 79: Act III's mid-Act chapter, the Gilded Mews (x 0 = [World.MEWS_X], local tiles): Lv 36–38, the falconers' terraces between the Belfry's crown and the Summit
 * stair. West to east: the loft where the Belfry's stair lets out, the **jess yard**, a mews-house north of it and the weathering lawn south, and the **flying court**, where Ysolde,
 * the Falcon-Marshal, drills her birds before the last stair. Session 89: her colours all fly from one mast, the **Great Sun-Standard** in the middle of the jess yard ([StandardHold]).
 *
 * Its garrison is the Approach's, [GARRISON_BONUS] levels higher.
 */
object GildedMews {
  const val W = 98f
  const val H = 66f
  val ROOMS: List<IntArray> = listOf(
    intArrayOf(2, 24, 14, 38),   // the loft
    intArrayOf(14, 29, 20, 33),  // first span
    intArrayOf(20, 20, 42, 44),  // the jess yard
    intArrayOf(29, 12, 33, 20),  // span north
    intArrayOf(21, 3, 41, 12),   // the mews-house
    intArrayOf(29, 44, 33, 52),  // span south
    intArrayOf(21, 52, 41, 64),  // the weathering lawn
    intArrayOf(42, 29, 50, 33),  // the long span
    intArrayOf(50, 17, 78, 47),  // the flying court
    intArrayOf(78, 29, 84, 33),  // the last span
    intArrayOf(84, 22, 96, 40),  // the stair's foot
  )
  val SPANS: List<Int> = listOf(1, 3, 5, 7, 9)
  val ground: SpireGround by lazy { SpireGround(W.toInt(), H.toInt(), ROOMS, SPANS) }

  val ARRIVAL = Vec2(6f, 31f)
  val EXIT = Vec2(3.6f, 31.6f)
  val WAYSTONE = Vec2(10f, 27.4f)
  /** The Summit stair, and where it lets out coming back down. */
  val SUMMIT_GATE = Vec2(90f, 22.05f)
  val SUMMIT_RETURN = Vec2(90f, 24.8f)
  /** Session 89: the Great Sun-Standard, where the yard's four ways cross (three lesser ones stood in the mews-house, the lawn and the flying court until then). */
  val STANDARD = Vec2(31f, 32f)
  /** Its winch can't be loosed while one of the garrison that lives this near it stands: the whole yard. */
  const val STANDARD_GUARD = 11.5f
  val YSOLDE = Vec2(66f, 31f)

  val PROPS: List<Pair<Vec2, CavePropKind>> = listOf(
    Vec2(3.4f, 25.4f) to CavePropKind.CRATE, Vec2(4.6f, 25f) to CavePropKind.BARREL, Vec2(12.6f, 36.6f) to CavePropKind.CRATE,
    Vec2(21.4f, 21.6f) to CavePropKind.CRATE, Vec2(40.6f, 21.4f) to CavePropKind.BARREL, Vec2(21.4f, 42.6f) to CavePropKind.BARREL, Vec2(40.4f, 42.6f) to CavePropKind.CRATE,
    Vec2(22.4f, 4.6f) to CavePropKind.CRATE, Vec2(39.6f, 4.6f) to CavePropKind.CRATE, Vec2(38.4f, 4.2f) to CavePropKind.BARREL, Vec2(22.4f, 62.6f) to CavePropKind.BARREL, Vec2(39.6f, 62.4f) to CavePropKind.CRATE,
    Vec2(51.6f, 45.4f) to CavePropKind.CRATE, Vec2(76.4f, 45.4f) to CavePropKind.CRATE, Vec2(76.6f, 18.6f) to CavePropKind.BARREL, Vec2(94.6f, 38.4f) to CavePropKind.CRATE,
  )
  val PILLARS: List<Vec2> = listOf(
    Vec2(26f, 26f), Vec2(36f, 26f), Vec2(26f, 38f), Vec2(36f, 38f), Vec2(55f, 23f), Vec2(73f, 23f), Vec2(55f, 41f), Vec2(73f, 41f),
  )
  val BANNERS: List<Vec2> = listOf(
    Vec2(5f, 24f), Vec2(25f, 20f), Vec2(37f, 20f), Vec2(26f, 3f), Vec2(36f, 3f), Vec2(24f, 52f), Vec2(38f, 52f), Vec2(54f, 17f), Vec2(59f, 17f), Vec2(69f, 17f), Vec2(74f, 17f), Vec2(86f, 22f), Vec2(94f, 22f),
  )

  const val GARRISON_BONUS = 5
  val CAMPS: List<Pair<EnemyType, Vec2>> = listOf(
    // The jess yard.
    EnemyType.SUN_FALCONER to Vec2(26f, 30f), EnemyType.SUN_FALCONER to Vec2(30f, 34f), EnemyType.BELL_WARDEN to Vec2(33f, 30f), EnemyType.HIGHREACH_CROSSBOW to Vec2(38f, 24f), EnemyType.HIGHREACH_CROSSBOW to Vec2(38f, 40f),
    // The mews-house.
    EnemyType.BELL_WARDEN to Vec2(31f, 8f), EnemyType.SUN_FALCONER to Vec2(27.4f, 7f), EnemyType.SUN_FALCONER to Vec2(34.6f, 7f), EnemyType.HIGHREACH_CROSSBOW to Vec2(25f, 9f),
    // The weathering lawn.
    EnemyType.BELL_WARDEN to Vec2(31f, 57f), EnemyType.SUN_FALCONER to Vec2(27f, 58f), EnemyType.HIGHREACH_CROSSBOW to Vec2(35.6f, 60f), EnemyType.HIGHREACH_CROSSBOW to Vec2(26f, 61.6f),
    // The flying court: the north watch, and the wings.
    EnemyType.BELL_WARDEN to Vec2(64f, 23f), EnemyType.SUN_FALCONER to Vec2(60.6f, 21.6f), EnemyType.HIGHREACH_CROSSBOW to Vec2(67.8f, 21f),
    EnemyType.SUN_FALCONER to Vec2(56f, 36f), EnemyType.BELL_WARDEN to Vec2(58f, 42f), EnemyType.HIGHREACH_CROSSBOW to Vec2(74f, 37f), EnemyType.SUN_FALCONER to Vec2(68f, 43f),
    // The stair's foot.
    EnemyType.BELL_WARDEN to Vec2(88f, 31f), EnemyType.HIGHREACH_CROSSBOW to Vec2(93f, 28f), EnemyType.HIGHREACH_CROSSBOW to Vec2(93f, 34f),
  )

  /** The pendulums: across every span, two on the long one. World tiles. */
  fun tracks(x0: Float): List<TrackTrap> {
    var n = 0
    fun blade(a: Vec2, b: Vec2) = TrackTrap(TrackKind.SUN_PENDULUM, a + Vec2(x0, 0f), b + Vec2(x0, 0f), ActPacing.ACT_VI_MEWS.first, n++ * 0.72f)
    fun across(y: Float) = blade(Vec2(29.75f, y), Vec2(32.25f, y))
    fun along(x: Float) = blade(Vec2(x, 29.75f), Vec2(x, 32.25f))
    return listOf(along(17f), across(16f), across(48f), along(44.4f), along(47.8f), along(81f))
  }
}
