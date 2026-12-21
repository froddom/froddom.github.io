package com.example.froddom.engine

/**
 * Session 45: Act II, the Glow-Root Depths (Part 1): three hand-made cavern areas side by side east of the Trap Proving Ground,
 * each its own box (walls of rock between them; tunnels warp between them like the other regions' doors). Local tiles.
 *
 * - **Deepdelve Lantern-Hold** ([HOLD_W] × [HOLD_H], x 0 = [World.DEEP_X]): Act II's sanctuary. The Descent Stair up to Vane's Court on
 *   the west, a Lantern Hearth in the middle, the waystone, the Shared Stash, Forge-Badger Hollis and Trader Wick, Pip the Mole
 *   Lamplighter, and two tunnels: east to the Fungal Wilds, north to the Crystal Galleries.
 * - **The Fungal Wilds** ([WILDS_W] × [WILDS_H], x 0 = [World.WILDS_X]): Lv 21–23. Four mushroom caverns on a winding cavern road
 *   ([ROAD]) from the tunnel mouth (west) to the Lamplighter Watchpost (east). Quest V's escort walks it.
 * - **The Crystal Galleries** ([GALLERY_W] × [GALLERY_H], x 0 = [World.GALLERY_X]): Lv 23–25. A great crystal hall where Krag, the
 *   Geode Colossus, waits, three side galleries each holding a Corrupted Blight-Geode ([GEODES]), and the deeper cavern gate east.
 */
object Deepdelve {
  const val HOLD_W = 30f
  const val HOLD_H = 28f
  const val WILDS_W = 70f
  const val WILDS_H = 40f
  const val GALLERY_W = 56f
  const val GALLERY_H = 46f

  // ---- Deepdelve Lantern-Hold (hold-local) ----
  val HOLD_ROOMS: List<IntArray> = listOf(
    intArrayOf(2, 6, 28, 24),   // the lantern hall
    intArrayOf(5, 3, 25, 6),    // its north shelf, up to the Galleries tunnel
    intArrayOf(6, 24, 24, 26),  // the south shelf
  )
  val HOLD_STAIR = Vec2(3.6f, 19.5f)
  val HOLD_ARRIVAL = Vec2(6.2f, 19.5f)
  val HEARTH = Vec2(15f, 15f)
  val HOLD_WAYSTONE = Vec2(15.2f, 9.6f)
  val HOLD_STASH = Vec2(9.4f, 11.6f)
  val PIP_HOME = Vec2(11.6f, 15.2f)
  val HOLD_SMITH = Vec2(20.8f, 18.6f)
  val HOLD_TRADER = Vec2(9.8f, 20.6f)
  val WILDS_TUNNEL = Vec2(26.6f, 15f)
  val GALLERY_TUNNEL = Vec2(15f, 3.9f)
  /** The hall's warm lantern pools (drawn light, no gameplay). */
  val HOLD_LANTERNS: List<Vec2> = listOf(Vec2(5f, 8f), Vec2(25f, 8f), Vec2(5f, 22.5f), Vec2(25f, 22.5f), Vec2(19.5f, 12.5f))
  /** Glowing mushroom clusters, crystal spires and mine-carts dressing the hall (solid, round). */
  val HOLD_PROPS: List<Pair<Vec2, CavePropKind>> = listOf(
    Vec2(4f, 10.5f) to CavePropKind.MUSHROOMS, Vec2(26f, 21f) to CavePropKind.MUSHROOMS, Vec2(13.5f, 23.4f) to CavePropKind.MUSHROOMS,
    Vec2(25.3f, 7.6f) to CavePropKind.CRYSTAL, Vec2(23.5f, 23.2f) to CavePropKind.MINE_CART, Vec2(6.5f, 7.2f) to CavePropKind.MINE_CART,
  )

  // ---- The Fungal Wilds (wilds-local) ----
  val WILDS_ROOMS: List<IntArray> = listOf(
    intArrayOf(1, 15, 10, 26),   // the tunnel mouth
    intArrayOf(10, 18, 16, 23),  // passage
    intArrayOf(16, 10, 28, 28),  // cavern A: the toadstool grotto
    intArrayOf(28, 12, 34, 17),  // passage
    intArrayOf(34, 6, 46, 20),   // cavern B: the spore loft
    intArrayOf(40, 20, 45, 27),  // passage south
    intArrayOf(38, 27, 54, 37),  // cavern C: the mire of caps
    intArrayOf(54, 28, 58, 33),  // passage
    intArrayOf(58, 16, 68, 34),  // the Lamplighter Watchpost
  )
  val WILDS_ARRIVAL = Vec2(4.6f, 20.5f)
  val WILDS_EXIT = Vec2(2.2f, 20.5f)
  /** Where Pip waits for the hero at the start of the escort. */
  val PIP_START = Vec2(6.4f, 21.6f)
  /** The cavern road Pip walks, tunnel mouth to Watchpost (each leg stays on open floor). */
  val ROAD: List<Vec2> = listOf(
    Vec2(6.4f, 21.6f), Vec2(13f, 20.5f), Vec2(22f, 19f), Vec2(27f, 15f), Vec2(31f, 14.5f), Vec2(40f, 13f), Vec2(42.5f, 19f),
    Vec2(42.5f, 25f), Vec2(46f, 31f), Vec2(52f, 31f), Vec2(56f, 30.5f), Vec2(62f, 25f), Vec2(63f, 23.5f),
  )
  /** The road waypoints at which each of the three ambushes springs (indices into [ROAD]). */
  val AMBUSH_AT: List<Int> = listOf(2, 5, 8)
  /** The Lamplighter Watchpost's beacon (Pip lights it on arrival). */
  val WATCHPOST = Vec2(64.5f, 21.2f)
  val WILDS_PROPS: List<Pair<Vec2, CavePropKind>> = listOf(
    Vec2(18f, 12f) to CavePropKind.MUSHROOMS, Vec2(26f, 26f) to CavePropKind.MUSHROOMS, Vec2(17.5f, 26.5f) to CavePropKind.MUSHROOMS,
    Vec2(36f, 8f) to CavePropKind.MUSHROOMS, Vec2(45f, 7.5f) to CavePropKind.CRYSTAL, Vec2(39.5f, 35.5f) to CavePropKind.MUSHROOMS,
    Vec2(52.5f, 35.5f) to CavePropKind.CRYSTAL, Vec2(66.5f, 32.5f) to CavePropKind.MINE_CART, Vec2(60f, 17.5f) to CavePropKind.MINE_CART,
    Vec2(8.5f, 16.5f) to CavePropKind.MUSHROOMS,
  )
  /** The Wilds' resident packs (wilds-local spots), beside the road rather than on it. */
  val WILDS_CAMPS: List<Pair<EnemyType, Vec2>> = listOf(
    EnemyType.CAVE_NEWT to Vec2(20f, 13f), EnemyType.CAVE_NEWT to Vec2(22f, 12.5f), EnemyType.SPORE_BAT to Vec2(25f, 25f),
    EnemyType.CRYSTAL_BEETLE to Vec2(43f, 8.5f), EnemyType.SPORE_BAT to Vec2(37f, 9f),
    EnemyType.CAVE_NEWT to Vec2(49f, 35f), EnemyType.CRYSTAL_BEETLE to Vec2(51f, 34.5f), EnemyType.SPORE_BAT to Vec2(40.5f, 34f),
  )
  /** Each ambush's wave: who comes, and from how far off Pip (they rush in from the cavern's edges). */
  val AMBUSH_WAVES: List<List<EnemyType>> = listOf(
    listOf(EnemyType.CAVE_NEWT, EnemyType.CAVE_NEWT, EnemyType.SPORE_BAT),
    listOf(EnemyType.SPORE_BAT, EnemyType.SPORE_BAT, EnemyType.CAVE_NEWT, EnemyType.CAVE_NEWT),
    listOf(EnemyType.CAVE_NEWT, EnemyType.CAVE_NEWT, EnemyType.SPORE_BAT, EnemyType.SPORE_BAT, EnemyType.CAVE_NEWT),
  )
  const val AMBUSH_POOL = 5

  // ---- The Crystal Galleries (gallery-local) ----
  val GALLERY_ROOMS: List<IntArray> = listOf(
    intArrayOf(1, 18, 10, 28),   // the tunnel mouth
    intArrayOf(10, 21, 15, 25),  // passage
    intArrayOf(15, 12, 40, 34),  // the great crystal hall (Krag's)
    intArrayOf(24, 3, 32, 12),   // the north gallery (a geode)
    intArrayOf(24, 34, 32, 43),  // the south gallery (a geode)
    intArrayOf(40, 6, 50, 16),   // the east gallery (a geode)
    intArrayOf(40, 20, 54, 28),  // the deep gate's antechamber
  )
  val GALLERY_ARRIVAL = Vec2(4.6f, 23f)
  val GALLERY_EXIT = Vec2(2.2f, 23f)
  val KRAG_HOME = Vec2(27.5f, 23f)
  /** The three Corrupted Blight-Geodes, one in each side gallery. */
  val GEODES: List<Vec2> = listOf(Vec2(28f, 6.5f), Vec2(28f, 39.5f), Vec2(46.5f, 10f))
  val DEEP_GATE = Vec2(52.2f, 24f)
  val GALLERY_PROPS: List<Pair<Vec2, CavePropKind>> = listOf(
    Vec2(17f, 14f) to CavePropKind.CRYSTAL, Vec2(38f, 14f) to CavePropKind.CRYSTAL, Vec2(17f, 32f) to CavePropKind.CRYSTAL,
    Vec2(38f, 32f) to CavePropKind.CRYSTAL, Vec2(25.5f, 4.5f) to CavePropKind.CRYSTAL, Vec2(30.5f, 41.5f) to CavePropKind.CRYSTAL,
    Vec2(48.5f, 7.5f) to CavePropKind.CRYSTAL, Vec2(8.5f, 19.5f) to CavePropKind.MINE_CART, Vec2(42f, 26.5f) to CavePropKind.MUSHROOMS,
  )
  val GALLERY_CAMPS: List<Pair<EnemyType, Vec2>> = listOf(
    EnemyType.CRYSTAL_BEETLE to Vec2(26f, 8f), EnemyType.SPORE_BAT to Vec2(30f, 8.5f),
    EnemyType.CRYSTAL_BEETLE to Vec2(26f, 38f), EnemyType.CAVE_NEWT to Vec2(30.5f, 37.5f),
    EnemyType.CRYSTAL_BEETLE to Vec2(44f, 12f), EnemyType.SPORE_BAT to Vec2(48f, 13f),
    EnemyType.CAVE_NEWT to Vec2(18f, 16f), EnemyType.CAVE_NEWT to Vec2(18f, 30f), EnemyType.SPORE_BAT to Vec2(36f, 30.5f),
  )

  /** Quest V: Pip's pace, how close the hero must be for him to walk on, his lantern's light, and his health. */
  const val PIP_SPEED = 2.5f
  const val PIP_FOLLOW = 5.0f
  const val LANTERN_RADIUS = 5.5f
  const val PIP_HP = 1400f
  /** How long the hero can stand in the gloom before it smothers, then this share of an on-level hero's HP each second. */
  const val GLOOM_GRACE = 1.5f
  const val GLOOM_SHARE = 0.04f
  const val GLOOM_LEVEL = 22
  /** A creature within this reach of Pip mauls him (share of its damage per second). */
  const val MAUL_REACH = 1.5f
  const val MAUL_SHARE = 0.45f
  /** An ambush wave springs this far from Pip. */
  const val AMBUSH_RANGE = 6.5f
}

/** Session 45: the cavern props that dress the Act II areas (each one a solid round body drawn with its own sprite). */
enum class CavePropKind(val radius: Float) { MUSHROOMS(0.7f), CRYSTAL(0.75f), MINE_CART(0.8f) }

/** Session 45: a cavern prop standing in an Act II area (world tiles). */
data class CaveProp(val pos: Vec2, val kind: CavePropKind)
