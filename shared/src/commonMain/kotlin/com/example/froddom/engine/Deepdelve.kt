package com.example.froddom.engine

import com.example.froddom.domain.ActPacing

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
 *
 * Session 49 adds Act II's finale behind the deep gate, and a waystone at the mouth of every region:
 * - **The Sunken Mycelium** ([MYCELIUM_W] × [MYCELIUM_H], x 0 = [World.MYCELIUM_X]): Lv 26–28. A drowned aqueduct: a cistern hall, three
 *   narrow catwalks under a rolling wave of spikes ([CATWALKS]), each to a chamber where Crystal Salamanders guard a Sluice-Valve
 *   ([VALVES]), and the sunken bridge ([BRIDGE]), solid water until all three valves are turned.
 * - **The Hollow Throne** ([THRONE_W] × [THRONE_H], x 0 = [World.THRONE_X]): Lv 28–30. A checkerboard crystal antechamber ([CHECKER], Session
 *   52: 20 × 20 tiles about four contested stone islands, [ISLANDS]) with a Void-Root Tendril Totem beyond each of three of its sides
 *   ([TENDRILS]), each with its own pair of guards ([TENDRIL_GUARDS]), then Matriarch Vespera's arena.
 *
 * Session 52 digs a region between those two (its box lies east of the Throne's, so nothing older moved):
 * - **The Petrified Root-Vaults** ([VAULTS_W] × [VAULTS_H], x 0 = [World.VAULTS_X]): Lv 27–29. A nave with a vault north and south and the
 *   Warden's hall east, which Gorrath walks in turn with the Relic Key ([WARDEN_ROUND]), and the locked archway to the Throne ([VAULT_THRONE_GATE]).
 */
object Deepdelve {
  const val HOLD_W = 30f
  const val HOLD_H = 28f
  const val WILDS_W = 70f
  const val WILDS_H = 40f
  const val GALLERY_W = 56f
  const val GALLERY_H = 46f
  const val MYCELIUM_W = 60f
  const val MYCELIUM_H = 60f
  const val THRONE_W = 73f
  const val THRONE_H = 44f
  const val VAULTS_W = 66f
  const val VAULTS_H = 50f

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
  val GALLERY_TUNNEL = Vec2(15f, 3.05f)
  /** The hall's warm lantern pools (drawn light, no gameplay). */
  val HOLD_LANTERNS: List<Vec2> = listOf(Vec2(5f, 8f), Vec2(25f, 8f), Vec2(5f, 22.5f), Vec2(25f, 22.5f), Vec2(19.5f, 12.5f))
  /** Glowing mushroom clusters, crystal spires and mine-carts dressing the hall (solid, round). */
  val HOLD_PROPS: List<Pair<Vec2, CavePropKind>> = listOf(
    Vec2(4f, 10.5f) to CavePropKind.MUSHROOMS, Vec2(27f, 23f) to CavePropKind.MUSHROOMS, Vec2(14.5f, 24.8f) to CavePropKind.MUSHROOMS,
    Vec2(25.3f, 7.8f) to CavePropKind.CRYSTAL, Vec2(21.5f, 24.7f) to CavePropKind.MINE_CART, Vec2(6.5f, 7.2f) to CavePropKind.MINE_CART,
    // Session 49: more light along the walls.
    Vec2(20.2f, 7.2f) to CavePropKind.MUSHROOMS, Vec2(3.2f, 15.4f) to CavePropKind.CRYSTAL, Vec2(17.8f, 24.8f) to CavePropKind.CRYSTAL,
  )
  /** Session 49: Forge-Badger Hollis's workshop about [HOLD_SMITH]: an open timber smithy with its tool racks, the anvil, the furnace, stores. */
  val SMITH_PROPS: List<Pair<Vec2, CavePropKind>> = listOf(
    Vec2(23.3f, 18.6f) to CavePropKind.SMITHY, Vec2(21.8f, 19.3f) to CavePropKind.ANVIL, Vec2(24.4f, 20.6f) to CavePropKind.FORGE,
    Vec2(26f, 19f) to CavePropKind.CRATE, Vec2(22.6f, 21f) to CavePropKind.BARREL, Vec2(25.8f, 16.8f) to CavePropKind.LANTERN,
  )
  /** Session 49: Trader Wick's market about [HOLD_TRADER]: his stall, crates, supply barrels, a loaded mine-cart and a lantern. */
  val TRADER_PROPS: List<Pair<Vec2, CavePropKind>> = listOf(
    Vec2(9.8f, 19.2f) to CavePropKind.STALL, Vec2(7.6f, 20.9f) to CavePropKind.CRATE, Vec2(7.2f, 21.9f) to CavePropKind.CRATE,
    Vec2(12f, 19.6f) to CavePropKind.BARREL, Vec2(12.5f, 20.5f) to CavePropKind.BARREL, Vec2(9.4f, 23.2f) to CavePropKind.MINE_CART,
    Vec2(12.3f, 22.4f) to CavePropKind.LANTERN,
  )
  /** Session 49: the Return Portal of a Town Portal cast anywhere in Act II, by the waystone. */
  val HOLD_PORTAL = Vec2(18.4f, 10.4f)
  /** Session 60: the Sunstone Lift, where the north shelf meets the hall, up to Act III ([SunstoneApproach]). Clear of the mine workings in the wall. */
  val SUN_LIFT = Vec2(22.7f, 6.3f)

  // ---- Session 60: the track traps, each across the way in to something. Session 88: from wall to wall, between shoulders of rock ([GALLERY_ROCK], [VAULTS_ROCK]) ----
  /**
   * Gallery-local: the mouths of the north and south galleries (a Blight-Geode in each). Session 79: a pair of floor-sunk Dwarven Sawblades each, on parallel slots a little
   * out of line, the outer one slower ([SAW_PACES]): a hero steps through behind the first, stands in the [SAW_GAP] and waits for the second.
   */
  val GALLERY_SAWS: List<List<Pair<Vec2, Vec2>>> = listOf(
    listOf(Vec2(25f, 9.9f) to Vec2(31f, 9.9f), Vec2(26f, 13.1f) to Vec2(32f, 13.1f)),
    listOf(Vec2(25f, 36.1f) to Vec2(31f, 36.1f), Vec2(26f, 32.9f) to Vec2(32f, 32.9f)),
  )
  val SAW_PACES: List<Float> = listOf(3.4f, 2.3f)
  const val SAW_GAP = 3.2f
  /** Gallery-local: the rock at either end of the inner pair's slots, cut out of [GALLERY_ROOMS]: no bigger than they must be, as Krag needs his hall to charge in. */
  val GALLERY_ROCK: List<IntArray> = listOf(intArrayOf(24, 12, 25, 14), intArrayOf(33, 12, 34, 14), intArrayOf(24, 32, 25, 34), intArrayOf(33, 32, 34, 34))
  /** Vaults-local: the mouths of the passages to the north and south vaults. Session 88: Dwarven Sawblades, half as fast again as the Geode-Wheels that rolled here ([VAULT_SAW_PACE]). */
  val VAULT_SAWS: List<Pair<Vec2, Vec2>> = listOf(Vec2(23f, 16.8f) to Vec2(29f, 16.8f), Vec2(23f, 33.2f) to Vec2(29f, 33.2f))
  const val VAULT_SAW_PACE = 5.1f
  /** Vaults-local: the rock at either end of those slots, cut out of [VAULTS_ROOMS]. */
  val VAULTS_ROCK: List<IntArray> = listOf(intArrayOf(16, 15, 22, 18), intArrayOf(30, 15, 36, 18), intArrayOf(16, 32, 22, 35), intArrayOf(30, 32, 36, 35))
  fun tracks(galleryX: Float, vaultsX: Float): List<TrackTrap> {
    val saws = GALLERY_SAWS.flatMapIndexed { i, pair ->
      pair.mapIndexed { k, (a, b) -> TrackTrap(TrackKind.DWARVEN_SAWBLADE, a + Vec2(galleryX, 0f), b + Vec2(galleryX, 0f), ActPacing.ACT_V_GALLERIES.first, i * 1.1f + k * 0.7f, SAW_PACES[k]) }
    }
    return saws + VAULT_SAWS.mapIndexed { i, (a, b) -> TrackTrap(TrackKind.DWARVEN_SAWBLADE, a + Vec2(vaultsX, 0f), b + Vec2(vaultsX, 0f), ActPacing.ACT_V_VAULTS.first, i * 1.1f, VAULT_SAW_PACE) }
  }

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
  val WILDS_WAYSTONE = Vec2(4.8f, 16.9f)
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
  /** Session 51: where Pip opens the way home at the end of his road, beside the Watchpost's beacon. */
  val PIP_PORTAL = Vec2(66f, 23.4f)
  /** Session 51: Pip's goodbye: this long over his words, then he walks through the portal at this pace. */
  const val FAREWELL_SECONDS = 1.6f
  const val FAREWELL_SPEED = 2.8f

  // ---- The Crystal Galleries (gallery-local) ----
  val GALLERY_ROOMS: List<IntArray> = listOf(
    intArrayOf(1, 18, 10, 28),   // the tunnel mouth
    intArrayOf(10, 21, 15, 25),  // passage
    intArrayOf(15, 12, 40, 34),  // the great crystal hall (Krag's)
    intArrayOf(24, 3, 32, 12),   // the north gallery (a geode)
    intArrayOf(24, 34, 32, 43),  // the south gallery (a geode)
    intArrayOf(40, 6, 50, 18),   // the east gallery (a geode); Session 51: its L-corner off the hall is 6 tiles wide (was 4)
    intArrayOf(40, 20, 54, 28),  // the deep gate's antechamber
  )
  /** Session 58: Krag's hall in [GALLERY_ROOMS]. */
  const val KRAG_HALL = 2
  val GALLERY_ARRIVAL = Vec2(4.6f, 23f)
  val GALLERY_EXIT = Vec2(2.2f, 23f)
  val GALLERY_WAYSTONE = Vec2(4.8f, 19.9f)
  val KRAG_HOME = Vec2(27.5f, 23f)
  /** The three Corrupted Blight-Geodes, one in each side gallery. */
  val GEODES: List<Vec2> = listOf(Vec2(28f, 6.5f), Vec2(28f, 39.5f), Vec2(46.5f, 10f))
  val DEEP_GATE = Vec2(52.2f, 24f)
  val GALLERY_PROPS: List<Pair<Vec2, CavePropKind>> = listOf(
    Vec2(17f, 14f) to CavePropKind.CRYSTAL, Vec2(35f, 13.4f) to CavePropKind.CRYSTAL, Vec2(17f, 32f) to CavePropKind.CRYSTAL,
    Vec2(38f, 32f) to CavePropKind.CRYSTAL, Vec2(25.5f, 4.5f) to CavePropKind.CRYSTAL, Vec2(30.5f, 41.5f) to CavePropKind.CRYSTAL,
    Vec2(48.5f, 7.5f) to CavePropKind.CRYSTAL, Vec2(8.5f, 19.5f) to CavePropKind.MINE_CART, Vec2(42f, 26.5f) to CavePropKind.MUSHROOMS,
  )
  val GALLERY_CAMPS: List<Pair<EnemyType, Vec2>> = listOf(
    EnemyType.CRYSTAL_BEETLE to Vec2(26f, 8f), EnemyType.SPORE_BAT to Vec2(30f, 8.5f),
    EnemyType.CRYSTAL_BEETLE to Vec2(26f, 38f), EnemyType.CAVE_NEWT to Vec2(30.5f, 37.5f),
    EnemyType.CRYSTAL_BEETLE to Vec2(44f, 12f), EnemyType.SPORE_BAT to Vec2(48f, 13f),
    EnemyType.CAVE_NEWT to Vec2(18f, 16f), EnemyType.CAVE_NEWT to Vec2(18f, 30f), EnemyType.SPORE_BAT to Vec2(36f, 30.5f),
  )

  // ---- Session 49: The Sunken Mycelium (mycelium-local) ----
  val MYCELIUM_ROOMS: List<IntArray> = listOf(
    intArrayOf(1, 25, 11, 35),   // the dry landing
    intArrayOf(11, 28, 15, 32),  // passage
    intArrayOf(15, 21, 35, 39),  // the cistern hall
    intArrayOf(24, 11, 26, 21),  // the north catwalk
    intArrayOf(18, 2, 32, 11),   // the north valve chamber
    intArrayOf(24, 39, 26, 49),  // the south catwalk
    intArrayOf(18, 49, 32, 58),  // the south valve chamber
    intArrayOf(35, 23, 45, 25),  // the east catwalk
    intArrayOf(45, 14, 57, 27),  // the east valve chamber
    intArrayOf(35, 33, 47, 36),  // the sunken bridge ([BRIDGE])
    intArrayOf(47, 30, 58, 40),  // the far landing, before the Root-Vaults
  )
  /** Session 50: the chambers and the passage among [MYCELIUM_ROOMS] (not the catwalks or the bridge): each has a rock face to its north. */
  val MYCELIUM_CHAMBERS: List<IntArray> = listOf(0, 1, 2, 4, 6, 8, 10).map { MYCELIUM_ROOMS[it] }
  val MYCELIUM_ARRIVAL = Vec2(4.6f, 30f)
  val MYCELIUM_EXIT = Vec2(2.2f, 30f)
  val MYCELIUM_WAYSTONE = Vec2(5f, 26.9f)
  /** The sunken bridge over the black-water canal: under water (solid) until every valve is turned. */
  val BRIDGE = intArrayOf(35, 33, 47, 36)
  /** The way on across the bridge: the Petrified Root-Vaults (Session 52; it led to the Throne before). */
  val VAULTS_GATE = Vec2(52.5f, 30.05f)
  /** Where stepping back out of the Root-Vaults sets the hero down. */
  val VAULTS_RETURN = Vec2(52.5f, 31.8f)
  /** The three Sluice-Valves: north, south and east. Each stills its own catwalk. */
  val VALVES: List<Vec2> = listOf(Vec2(25f, 4.4f), Vec2(25f, 55.4f), Vec2(53.4f, 17.4f))
  /** Each valve's catwalk as 2 × 2 plates, from the cistern hall outward. */
  val CATWALKS: List<List<Area>> = listOf(
    List(5) { Area(24f, 19f - 2f * it, 26f, 21f - 2f * it) },
    List(5) { Area(24f, 39f + 2f * it, 26f, 41f + 2f * it) },
    List(5) { Area(35f + 2f * it, 23f, 37f + 2f * it, 25f) },
  )
  /** A valve can't be turned while a Salamander stands this near it. */
  const val VALVE_GUARD = 8f
  val MYCELIUM_PROPS: List<Pair<Vec2, CavePropKind>> = listOf(
    Vec2(9.4f, 26.4f) to CavePropKind.MUSHROOMS, Vec2(9.2f, 33.8f) to CavePropKind.MINE_CART, Vec2(16.6f, 22.8f) to CavePropKind.MUSHROOMS,
    Vec2(16.6f, 37.6f) to CavePropKind.CRYSTAL, Vec2(33.4f, 37.8f) to CavePropKind.MUSHROOMS, Vec2(19.4f, 4f) to CavePropKind.CRYSTAL,
    Vec2(30.6f, 4f) to CavePropKind.MUSHROOMS, Vec2(19.4f, 56.4f) to CavePropKind.MUSHROOMS, Vec2(30.6f, 56.4f) to CavePropKind.CRYSTAL,
    Vec2(55.4f, 25.4f) to CavePropKind.MUSHROOMS, Vec2(46.6f, 16f) to CavePropKind.CRYSTAL, Vec2(56.4f, 31.6f) to CavePropKind.CRYSTAL,
    Vec2(56.4f, 38.6f) to CavePropKind.CRYSTAL,
  )
  /** Two Salamanders abreast before every valve, two more in the hall, and the canal's newts and bats. */
  val MYCELIUM_CAMPS: List<Pair<EnemyType, Vec2>> = listOf(
    EnemyType.CRYSTAL_SALAMANDER to Vec2(23.9f, 7.4f), EnemyType.CRYSTAL_SALAMANDER to Vec2(26.1f, 7.4f),
    EnemyType.CRYSTAL_SALAMANDER to Vec2(23.9f, 52.6f), EnemyType.CRYSTAL_SALAMANDER to Vec2(26.1f, 52.6f),
    EnemyType.CRYSTAL_SALAMANDER to Vec2(51f, 19.4f), EnemyType.CRYSTAL_SALAMANDER to Vec2(51f, 21.6f), EnemyType.CRYSTAL_SALAMANDER to Vec2(53.4f, 21f),
    EnemyType.CRYSTAL_SALAMANDER to Vec2(28.6f, 28.9f), EnemyType.CRYSTAL_SALAMANDER to Vec2(28.6f, 31.1f),
    EnemyType.CAVE_NEWT to Vec2(20f, 24.6f), EnemyType.CAVE_NEWT to Vec2(20.4f, 35.6f), EnemyType.SPORE_BAT to Vec2(32f, 24f),
    EnemyType.SPORE_BAT to Vec2(29f, 5.6f), EnemyType.SPORE_BAT to Vec2(29f, 54f), EnemyType.CAVE_NEWT to Vec2(51f, 33f),
  )

  // ---- Session 49: The Hollow Throne (throne-local) ----
  val THRONE_ROOMS: List<IntArray> = listOf(
    intArrayOf(1, 17, 10, 27),   // the threshold
    intArrayOf(10, 20, 13, 24),  // passage
    intArrayOf(13, 12, 33, 32),  // the checkerboard antechamber ([CHECKER])
    intArrayOf(18, 4, 28, 12),   // the north alcove (a tendril)
    intArrayOf(18, 32, 28, 40),  // the south alcove (a tendril)
    intArrayOf(33, 12, 40, 32),  // the east strip (a tendril, and the way on)
    intArrayOf(40, 20, 44, 24),  // the throne gate
    intArrayOf(44, 8, 71, 36),   // Matriarch Vespera's arena
  )
  val THRONE_ARRIVAL = Vec2(4.6f, 22f)
  val THRONE_EXIT = Vec2(2.2f, 22f)
  val THRONE_WAYSTONE = Vec2(5.4f, 18.9f)
  /** The antechamber floor: 10 rows deep by 10 across of 2 × 2 plates, wall to wall but for the [ISLANDS]. */
  val CHECKER = Area(13f, 12f, 33f, 32f)
  /**
   * Session 52: four stone islands (flat floor) in the spikes, each where four plates would lie: west (off the door), north and south (off the
   * alcoves) and east (off the strip). A dash reaches from one to the next.
   */
  val ISLANDS: List<Area> = listOf(Area(15f, 20f, 19f, 24f), Area(21f, 14f, 25f, 18f), Area(21f, 26f, 25f, 30f), Area(27f, 20f, 31f, 24f))
  /** Who holds each island, and where: they never step off it. */
  val ISLAND_GUARDS: List<Pair<EnemyType, Vec2>> = listOf(
    EnemyType.BROODGUARD to Vec2(17.6f, 22f), EnemyType.SPORE_STALKER to Vec2(23f, 16f),
    EnemyType.SPORE_STALKER to Vec2(23f, 28f), EnemyType.BROODGUARD to Vec2(29.4f, 22f),
  )
  val TENDRILS: List<Vec2> = listOf(Vec2(23f, 7.2f), Vec2(23f, 37.2f), Vec2(37f, 15.6f))
  /** Session 52: each Tendril's own pair of guards. */
  val TENDRIL_GUARDS: List<List<Pair<EnemyType, Vec2>>> = listOf(
    listOf(EnemyType.BROODGUARD to Vec2(21f, 9.6f), EnemyType.SPORE_STALKER to Vec2(25.6f, 6.4f)),
    listOf(EnemyType.BROODGUARD to Vec2(21f, 34.6f), EnemyType.SPORE_STALKER to Vec2(25.6f, 38f)),
    listOf(EnemyType.BROODGUARD to Vec2(35.6f, 18f), EnemyType.SPORE_STALKER to Vec2(38.4f, 13.6f)),
  )
  /** Levels the Throne's Broodguards and Stalkers stand above their kin in the Root-Vaults. */
  const val THRONE_GUARD_BONUS = 1
  val VESPERA_HOME = Vec2(60f, 22f)
  val THRONE_ARENA = Area(44f, 8f, 71f, 36f)
  val THRONE_PROPS: List<Pair<Vec2, CavePropKind>> = listOf(
    Vec2(8.6f, 18.6f) to CavePropKind.CRYSTAL, Vec2(8.6f, 25.4f) to CavePropKind.CRYSTAL, Vec2(38.4f, 30.4f) to CavePropKind.CRYSTAL,
    Vec2(46f, 10f) to CavePropKind.CRYSTAL, Vec2(46f, 34f) to CavePropKind.MUSHROOMS, Vec2(69f, 10f) to CavePropKind.MUSHROOMS,
    Vec2(69f, 34f) to CavePropKind.CRYSTAL, Vec2(68.8f, 22f) to CavePropKind.CRYSTAL,
    Vec2(19.2f, 38.8f) to CavePropKind.MUSHROOMS, Vec2(26.8f, 34f) to CavePropKind.CRYSTAL,
  )

  // ---- Session 52: The Petrified Root-Vaults (vaults-local) ----
  val VAULTS_ROOMS: List<IntArray> = listOf(
    intArrayOf(1, 20, 11, 30),   // the stone landing
    intArrayOf(11, 23, 16, 27),  // passage
    intArrayOf(16, 15, 36, 35),  // the nave
    intArrayOf(24, 11, 28, 15),  // passage north
    intArrayOf(19, 3, 34, 11),   // the north vault 
    intArrayOf(24, 35, 28, 39),  // passage south
    intArrayOf(19, 39, 34, 48),  // the south vault 
    intArrayOf(36, 22, 41, 28),  // passage east
    intArrayOf(41, 13, 57, 37),  // the Warden's hall 
    intArrayOf(47, 10, 51, 13),  // up to
    intArrayOf(44, 4, 54, 10),   // the Warden's hoard
    intArrayOf(57, 22, 60, 28),  // passage
    intArrayOf(60, 20, 65, 30),  // the sealed archway
  )
  val VAULTS_ARRIVAL = Vec2(4.6f, 25f)
  val VAULTS_EXIT = Vec2(2.2f, 25f)
  val VAULTS_WAYSTONE = Vec2(5.4f, 21.9f)
  /** The archway to the Hollow Throne, shut until the Relic Key is taken, and where stepping back out of it sets the hero down. */
  val VAULT_THRONE_GATE = Vec2(62.5f, 20.05f)
  val VAULT_THRONE_RETURN = Vec2(60.6f, 25.6f)
  /** Session 89: Gorrath's round, from his hall through the nave to the north vault, the south vault and home again. Every leg is a straight walk on open floor (tested). */
  val WARDEN_ROUND: List<Vec2> = listOf(
    Vec2(50f, 25f), Vec2(38.5f, 25f), Vec2(26f, 25f), Vec2(26f, 13f), Vec2(26.5f, 7f), Vec2(26f, 13f), Vec2(26f, 25f), Vec2(26f, 37f), Vec2(26.5f, 43.6f), Vec2(26f, 37f), Vec2(26f, 25f), Vec2(38.5f, 25f),
  )
  /** How long he stands at a stop, and his stride (a share of his speed): about a minute and a half for the round. */
  const val WARDEN_PAUSE = 1.2f
  const val WARDEN_STRIDE = 0.65f
  /** Session 88: whoever lives this near a Blight-Geode guards it. */
  const val GEODE_GUARD = 5.5f
  val VAULTS_CHESTS: List<Vec2> = listOf(Vec2(32f, 5f), Vec2(21f, 46.4f), Vec2(49f, 6f))
  val VAULTS_PROPS: List<Pair<Vec2, CavePropKind>> = listOf(
    // Session 88: each with its threshold on the foot of the wall it is let into (they stood a tile out on the floor).
    Vec2(19f, 18.05f) to CavePropKind.ARCH, Vec2(33f, 18.05f) to CavePropKind.ARCH, Vec2(44f, 13.05f) to CavePropKind.ARCH, Vec2(54f, 13.05f) to CavePropKind.ARCH,
    Vec2(9.4f, 21.4f) to CavePropKind.MUSHROOMS, Vec2(9.4f, 28.8f) to CavePropKind.CRYSTAL, Vec2(17.6f, 30.6f) to CavePropKind.MUSHROOMS,
    Vec2(34.4f, 30.6f) to CavePropKind.MINE_CART, Vec2(20.6f, 5f) to CavePropKind.CRYSTAL, Vec2(32.6f, 9.6f) to CavePropKind.MUSHROOMS,
    Vec2(32.4f, 46.4f) to CavePropKind.CRYSTAL, Vec2(20.4f, 40.6f) to CavePropKind.MUSHROOMS, Vec2(42.8f, 35.4f) to CavePropKind.CRYSTAL,
    Vec2(55.2f, 35.4f) to CavePropKind.MUSHROOMS, Vec2(45.4f, 8.6f) to CavePropKind.MINE_CART, Vec2(63.4f, 28.8f) to CavePropKind.MUSHROOMS,
  )
  /** Broodguards in every vault with Stalkers behind them, a picket in the nave, and the Warden, who sets out from his hall. */
  val VAULTS_CAMPS: List<Pair<EnemyType, Vec2>> = listOf(
    EnemyType.BROODGUARD to Vec2(24.6f, 8f), EnemyType.BROODGUARD to Vec2(28.4f, 8f), EnemyType.SPORE_STALKER to Vec2(30.4f, 6f),
    EnemyType.BROODGUARD to Vec2(26.5f, 42.4f), EnemyType.SPORE_STALKER to Vec2(22.6f, 43.6f), EnemyType.SPORE_STALKER to Vec2(30.4f, 43.6f),
    EnemyType.BROODGUARD to Vec2(28f, 25f), EnemyType.SPORE_STALKER to Vec2(23f, 19f), EnemyType.SPORE_STALKER to Vec2(23f, 31f), EnemyType.SPORE_STALKER to Vec2(33.6f, 20f),
    EnemyType.ROOT_WARDEN to Vec2(50f, 25f), EnemyType.BROODGUARD to Vec2(47f, 19f), EnemyType.BROODGUARD to Vec2(47f, 31f),
    EnemyType.SPORE_STALKER to Vec2(53f, 18f), EnemyType.SPORE_STALKER to Vec2(53f, 32f), EnemyType.SPORE_STALKER to Vec2(51.6f, 8f),
  )
  /** How many Cave-Newts Vespera can have about her at once. */
  const val VESPERA_NEWTS = 4

  /** Quest V: Pip's pace, how close the hero must be for him to walk on, his lantern's light, and his health. */
  const val PIP_SPEED = 2.5f
  const val PIP_FOLLOW = 5.0f
  const val LANTERN_RADIUS = 5.5f
  /** Session 49: 1400 + 10%. */
  const val PIP_HP = 1540f
  /** Session 49: once a run, the first time Pip is driven below this share of his health, his lantern flares. */
  const val FLARE_AT = 0.5f
  const val FLARE_RADIUS = 5f
  /** Session 50: walking on from a beaten ambush, Pip mends this share of his health over [MEND_SECONDS] of walking (the shortest leg takes ~7.7 s). */
  const val MEND_SHARE = 0.12f
  const val MEND_SECONDS = 6f
  const val FLARE_KNOCKBACK = 2.6f
  const val FLARE_STUN = 1.5f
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
enum class CavePropKind(val radius: Float) {
  MUSHROOMS(0.7f), CRYSTAL(0.75f), MINE_CART(0.8f),
  // Session 49: the Hold's workshop and market.
  SMITHY(1f), ANVIL(0.32f), FORGE(0.6f), STALL(0.95f), CRATE(0.42f), BARREL(0.38f), LANTERN(0.15f),
  /** Session 52: a petrified root-archway with its lantern, against a vault wall. Session 88: it is in the wall, so little of it stands in the way. */
  ARCH(0.35f),
  /** Session 69: a fallen star-crystal of the Starfall Sanctum. */
  STAR_CRYSTAL(0.75f),
}

/** Session 45: a cavern prop standing in an Act II area (world tiles). */
data class CaveProp(val pos: Vec2, val kind: CavePropKind)
