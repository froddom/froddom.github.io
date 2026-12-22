package com.example.froddom.engine

import com.example.froddom.domain.ActPacing

/**
 * Session 60: Act III's first region, the Sunstone Approach (x 0 = [World.SPIRE_X], local tiles): a golden limestone citadel climbing a cliff in full
 * sun, west to east. The **Hearth Outpost** (safe: creatures never enter it, nor notice a hero inside) holds the lift back down, the waystone, a hearth and
 * Juniper. A bridge under two pendulums leads to the lower terrace, with a battlement north and an overlook south, then a second bridge to the
 * upper court and the gate walk to the Watchtower yard, the Gate Captain's.
 */
object SunstoneApproach {
  const val W = 112f
  const val H = 54f
  val ROOMS: List<IntArray> = listOf(
    intArrayOf(2, 18, 18, 34),   // the Hearth Outpost
    intArrayOf(18, 24, 30, 28),  // the lower bridge
    intArrayOf(30, 16, 48, 36),  // the lower terrace
    intArrayOf(37, 13, 41, 16),  // walkway north
    intArrayOf(30, 5, 52, 13),   // the north battlement (a beacon)
    intArrayOf(37, 36, 41, 40),  // walkway south
    intArrayOf(30, 40, 52, 49),  // the south overlook (a beacon)
    intArrayOf(48, 24, 62, 28),  // the upper bridge
    intArrayOf(62, 14, 80, 38),  // the upper court (a beacon)
    intArrayOf(80, 24, 88, 28),  // the gate walk
    intArrayOf(88, 15, 108, 37), // the Watchtower yard
  )
  /** The spans over the drop: no wall stands north of these. */
  val SPANS: List<Int> = listOf(1, 3, 5, 7, 9)
  val OUTPOST = Area(2f, 18f, 18f, 34f)

  val LIFT = Vec2(4.6f, 26f)
  val ARRIVAL = Vec2(7f, 26.4f)
  val WAYSTONE = Vec2(9f, 20.4f)
  val HEARTH = Vec2(10.6f, 28.6f)
  val JUNIPER = Vec2(13.4f, 23.4f)
  val STASH = Vec2(5.4f, 31.4f)
  val BEACONS: List<Vec2> = listOf(Vec2(33.6f, 7.6f), Vec2(48.6f, 45.4f), Vec2(71f, 17.4f))
  /** A beacon won't light while one of the garrison that lives this near it stands. */
  const val BEACON_GUARD = 6.5f
  val CAPTAIN = Vec2(98f, 26f)

  val PROPS: List<Pair<Vec2, CavePropKind>> = listOf(
    Vec2(15.8f, 20f) to CavePropKind.CRATE, Vec2(16.6f, 21.2f) to CavePropKind.BARREL, Vec2(3.6f, 20f) to CavePropKind.BARREL, Vec2(15.6f, 32.2f) to CavePropKind.CRATE,
    Vec2(14.2f, 32.6f) to CavePropKind.BARREL, Vec2(32f, 18f) to CavePropKind.CRATE, Vec2(33.2f, 17.6f) to CavePropKind.BARREL, Vec2(46.4f, 34.4f) to CavePropKind.CRATE,
    Vec2(50.4f, 6.8f) to CavePropKind.CRATE, Vec2(49.2f, 6.4f) to CavePropKind.BARREL, Vec2(31.6f, 47f) to CavePropKind.BARREL, Vec2(32.6f, 47.6f) to CavePropKind.CRATE,
    Vec2(63.8f, 16f) to CavePropKind.BARREL, Vec2(78.2f, 36.4f) to CavePropKind.CRATE, Vec2(77f, 36.6f) to CavePropKind.BARREL, Vec2(90f, 35.4f) to CavePropKind.CRATE,
  )
  /** Pillars of the citadel's halls (solid). */
  val PILLARS: List<Vec2> = listOf(
    Vec2(34f, 22f), Vec2(34f, 31f), Vec2(44f, 22f), Vec2(44f, 31f), Vec2(66f, 23f), Vec2(66f, 33f), Vec2(76f, 23f), Vec2(76f, 33f), Vec2(93f, 20f), Vec2(93f, 32f), Vec2(103f, 20f), Vec2(103f, 32f),
  )
  /** The banners along the north walls: x, and the wall's foot (drawing only). */
  val BANNERS: List<Vec2> = listOf(
    Vec2(6f, 18f), Vec2(12.4f, 18f), Vec2(33f, 16f), Vec2(45f, 16f), Vec2(38f, 5f), Vec2(45f, 5f), Vec2(33.4f, 40f), Vec2(46f, 40f), Vec2(66f, 14f), Vec2(76f, 14f), Vec2(93f, 15f), Vec2(98f, 15f), Vec2(103f, 15f),
  )

  val CAMPS: List<Pair<EnemyType, Vec2>> = listOf(
    EnemyType.SUN_FALCONER to Vec2(37f, 20f), EnemyType.SUN_FALCONER to Vec2(41.6f, 32.6f), EnemyType.HIGHREACH_CROSSBOW to Vec2(46f, 19f), EnemyType.BELL_WARDEN to Vec2(40.6f, 26f),
    // The north battlement.
    EnemyType.BELL_WARDEN to Vec2(37.4f, 9.4f), EnemyType.HIGHREACH_CROSSBOW to Vec2(35f, 11f), EnemyType.HIGHREACH_CROSSBOW to Vec2(45f, 8f), EnemyType.SUN_FALCONER to Vec2(48.4f, 10.4f),
    // The south overlook.
    EnemyType.BELL_WARDEN to Vec2(45f, 44f), EnemyType.SUN_FALCONER to Vec2(44f, 46.6f), EnemyType.HIGHREACH_CROSSBOW to Vec2(50.4f, 42.6f), EnemyType.HIGHREACH_CROSSBOW to Vec2(34f, 44f),
    // Down the upper bridge, and the upper court.
    EnemyType.HIGHREACH_CROSSBOW to Vec2(60.6f, 26f),
    EnemyType.BELL_WARDEN to Vec2(71f, 21f), EnemyType.HIGHREACH_CROSSBOW to Vec2(67f, 18.6f), EnemyType.HIGHREACH_CROSSBOW to Vec2(75f, 18.6f),
    EnemyType.SUN_FALCONER to Vec2(68.6f, 29f), EnemyType.SUN_FALCONER to Vec2(74f, 30f), EnemyType.BELL_WARDEN to Vec2(71.4f, 34f),
    // The Watchtower yard.
    EnemyType.GATE_CAPTAIN to CAPTAIN, EnemyType.HIGHREACH_CROSSBOW to Vec2(96f, 18.6f), EnemyType.HIGHREACH_CROSSBOW to Vec2(96f, 33.6f),
    EnemyType.SUN_FALCONER to Vec2(101f, 22.6f), EnemyType.SUN_FALCONER to Vec2(101f, 29.6f),
  )

  /** The pendulums, far enough apart that a hero thrown by one always lands clear of the next: across each bridge in turn, the walkways to the two outer beacons and the gate walk. World tiles. */
  fun tracks(x0: Float): List<TrackTrap> {
    fun across(x: Float, i: Int) = TrackTrap(TrackKind.SUN_PENDULUM, Vec2(x0 + x, 24.75f), Vec2(x0 + x, 27.25f), ActPacing.ACT_VI_APPROACH.first, i * 0.72f)
    fun along(y: Float, i: Int) = TrackTrap(TrackKind.SUN_PENDULUM, Vec2(x0 + 37.75f, y), Vec2(x0 + 40.25f, y), ActPacing.ACT_VI_APPROACH.first, i * 0.72f)
    return listOf(21.6f, 26.4f).mapIndexed { i, x -> across(x, i) } + along(14.5f, 0) + along(38f, 1) + listOf(51f, 55.4f, 59.8f).mapIndexed { i, x -> across(x, i) } + across(84f, 0)
  }

  /** What a tile of the citadel looks like ([wallRow] / [cliffRow] say which course). */
  enum class Ground { FLOOR, WALL, CLIFF, SKY }
  const val WALL_ROWS = 3
  const val CLIFF_ROWS = 4
  private val ground: IntArray by lazy {
    val w = W.toInt()
    val h = H.toInt()
    fun roomAt(x: Int, y: Int) = ROOMS.indexOfFirst { (l, t, r, b) -> x in l until r && y in t until b }
    IntArray(w * h) { i ->
      val x = i % w
      val y = i / w
      if (roomAt(x, y) >= 0) return@IntArray 0
      for (k in 1..WALL_ROWS) roomAt(x, y + k).let { if (it >= 0) return@IntArray if (it in SPANS) 99 else k }
      for (k in 1..CLIFF_ROWS) if (roomAt(x, y - k) >= 0) return@IntArray 10 + k
      99
    }
  }
  private fun code(lx: Int, ly: Int): Int = if (lx !in 0 until W.toInt() || ly !in 0 until H.toInt()) 99 else ground[ly * W.toInt() + lx]
  fun groundAt(lx: Int, ly: Int): Ground = code(lx, ly).let { if (it == 0) Ground.FLOOR else if (it <= WALL_ROWS) Ground.WALL else if (it <= 10 + CLIFF_ROWS) Ground.CLIFF else Ground.SKY }
  /** 1 at the foot of a north wall, up to [WALL_ROWS] under its battlements; 0 elsewhere. */
  fun wallRow(lx: Int, ly: Int): Int = code(lx, ly).let { if (it in 1..WALL_ROWS) it else 0 }
  /** 1 just under a floor's south edge, down to [CLIFF_ROWS] where the haze takes it; 0 elsewhere. */
  fun cliffRow(lx: Int, ly: Int): Int = code(lx, ly).let { if (it in 11..10 + CLIFF_ROWS) it - 10 else 0 }
}
