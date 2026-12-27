package com.example.froddom.engine

import com.example.froddom.domain.ActPacing

/**
 * Session 79: Act II's mid-Act chapter, the Runesaw Halls (x 0 = [World.HALLS_X], local tiles): Lv 25–27, the dwarven sawmill between Krag's deep gate and the Sunken
 * Mycelium. The landing opens on the **sawing floor**, crossed by pairs of floor-sunk Dwarven Sawblades that never tire, with a brake-house north and south of it; past it
 * lies **the Smelter's hall**, where Hrungar, the Last Smelter, still keeps the fires, with the third brake in the loft above, and the lower gate behind him.
 *
 * Session 88: every pair has a gateway of rock to itself ([ROCK]) and its slots run from wall to wall of it: there is no way round a blade.
 *
 * Each Rune-Brake stops a bank of blades ([Blade.bank]), which stay standing in their slots: the north one the pair before the south brake-house, the south one the pair below the loft, and the loft's the pair before the north.
 * Every slot runs east to west, so a blade is always seen face on.
 */
object RunesawHalls {
  const val W = 76f
  const val H = 54f
  val ROOMS: List<IntArray> = listOf(
    intArrayOf(1, 20, 11, 32),   // the landing
    intArrayOf(11, 24, 15, 28),  // passage
    intArrayOf(15, 14, 37, 38),  // the sawing floor
    intArrayOf(24, 10, 28, 14),  // passage north
    intArrayOf(18, 2, 34, 10),   // the north brake-house
    intArrayOf(24, 38, 28, 42),  // passage south
    intArrayOf(18, 42, 34, 52),  // the south brake-house
    intArrayOf(37, 23, 43, 29),  // passage east
    intArrayOf(43, 14, 63, 38),  // the Smelter's hall
    intArrayOf(51, 11, 55, 14),  // up to
    intArrayOf(47, 3, 59, 11),   // the brake loft
    intArrayOf(63, 23, 67, 29),  // passage
    intArrayOf(67, 20, 75, 32),  // the lower gate
  )
  /** Session 88: the rock left standing at either end of each pair's slots, cut out of [ROOMS]. */
  val ROCK: List<IntArray> = listOf(
    intArrayOf(15, 14, 18, 20), intArrayOf(34, 14, 37, 20), intArrayOf(15, 32, 18, 38), intArrayOf(34, 32, 37, 38),
    intArrayOf(43, 14, 46, 21), intArrayOf(60, 14, 63, 21),
  )
  val ARRIVAL = Vec2(4.6f, 26f)
  val EXIT = Vec2(2.2f, 26f)
  val WAYSTONE = Vec2(5.4f, 21.9f)
  /** The way on to the Sunken Mycelium (shut until the brakes are set and Hrungar is down), and where stepping back out of it sets the hero down. */
  val GATE = Vec2(73f, 26f)
  val GATE_RETURN = Vec2(70.4f, 26.6f)
  /** The three Rune-Brakes: north, south and in the loft. */
  val BRAKES: List<Vec2> = listOf(Vec2(26f, 3.6f), Vec2(26f, 50.4f), Vec2(53f, 4.6f))
  /** A Rune-Brake can't be set while one of the garrison that lives this near it stands. */
  const val BRAKE_GUARD = 6.5f
  val HRUNGAR = Vec2(54f, 26f)

  /** The sawblades, two abreast at every crossing and never in step: from, to, pace and which brake stops them. */
  class Blade(val from: Vec2, val to: Vec2, val speed: Float, val bank: Int)
  val BLADES: List<Blade> = listOf(
    Blade(Vec2(19f, 33.6f), Vec2(33f, 33.6f), 3.4f, 0), Blade(Vec2(19f, 36.2f), Vec2(33f, 36.2f), 2.5f, 0),
    Blade(Vec2(47f, 16.6f), Vec2(59f, 16.6f), 3.2f, 1), Blade(Vec2(47f, 19.6f), Vec2(59f, 19.6f), 2.4f, 1),
    Blade(Vec2(19f, 18.4f), Vec2(33f, 18.4f), 3.4f, 2), Blade(Vec2(19f, 15.8f), Vec2(33f, 15.8f), 2.5f, 2),
  )
  fun tracks(x0: Float): List<TrackTrap> = BLADES.mapIndexed { i, b ->
    TrackTrap(TrackKind.DWARVEN_SAWBLADE, b.from + Vec2(x0, 0f), b.to + Vec2(x0, 0f), ActPacing.ACT_V_HALLS.first, i * 0.9f, b.speed, b.bank)
  }

  val PROPS: List<Pair<Vec2, CavePropKind>> = listOf(
    Vec2(9.4f, 21.4f) to CavePropKind.LANTERN, Vec2(9.2f, 30.8f) to CavePropKind.MINE_CART, Vec2(3f, 30.8f) to CavePropKind.CRATE,
    Vec2(16.4f, 21f) to CavePropKind.CRATE, Vec2(16.6f, 22.2f) to CavePropKind.BARREL, Vec2(16.6f, 30.4f) to CavePropKind.MINE_CART, Vec2(26f, 26f) to CavePropKind.ANVIL,
    Vec2(19.6f, 3.8f) to CavePropKind.CRATE, Vec2(32.4f, 3.8f) to CavePropKind.LANTERN, Vec2(32.6f, 8.8f) to CavePropKind.MINE_CART,
    Vec2(19.6f, 50.6f) to CavePropKind.LANTERN, Vec2(32.4f, 50.4f) to CavePropKind.CRATE, Vec2(19.4f, 43.8f) to CavePropKind.BARREL,
    Vec2(44.4f, 21.8f) to CavePropKind.FORGE, Vec2(61.6f, 21.8f) to CavePropKind.FORGE, Vec2(45.2f, 36.4f) to CavePropKind.MINE_CART, Vec2(61.4f, 36.4f) to CavePropKind.CRATE, Vec2(60.2f, 36.8f) to CavePropKind.BARREL,
    Vec2(48.6f, 4.8f) to CavePropKind.CRATE, Vec2(57.4f, 4.8f) to CavePropKind.LANTERN, Vec2(73.6f, 21.6f) to CavePropKind.LANTERN, Vec2(73.6f, 30.8f) to CavePropKind.CRYSTAL,
  )
  /** Levels the cave folk here stand above their kin in the Fungal Wilds. */
  const val CAVE_BONUS = 4
  val CAMPS: List<Pair<EnemyType, Vec2>> = listOf(
    // The sawing floor, clear of the blades.
    EnemyType.RUNEBOUND_AUTOMATON to Vec2(21f, 23f), EnemyType.RUNEBOUND_AUTOMATON to Vec2(21f, 29f), EnemyType.CAVE_NEWT to Vec2(24f, 21.6f), EnemyType.CAVE_NEWT to Vec2(24f, 30.6f),
    EnemyType.SPORE_BAT to Vec2(29f, 24f), EnemyType.RUNEBOUND_AUTOMATON to Vec2(29.4f, 27.6f),
    // The north brake-house, and the south.
    EnemyType.RUNEBOUND_AUTOMATON to Vec2(23.6f, 6.4f), EnemyType.RUNEBOUND_AUTOMATON to Vec2(28.4f, 6.4f), EnemyType.CRYSTAL_BEETLE to Vec2(21f, 8f), EnemyType.SPORE_BAT to Vec2(30.6f, 7.4f),
    EnemyType.RUNEBOUND_AUTOMATON to Vec2(23.6f, 47f), EnemyType.RUNEBOUND_AUTOMATON to Vec2(28.4f, 47f), EnemyType.CRYSTAL_BEETLE to Vec2(30.8f, 45.4f), EnemyType.CAVE_NEWT to Vec2(21f, 46f),
    // The Smelter's hall, and the loft's own watch.
    EnemyType.RUNEBOUND_AUTOMATON to Vec2(48.4f, 22.4f), EnemyType.RUNEBOUND_AUTOMATON to Vec2(49f, 32f), EnemyType.CRYSTAL_BEETLE to Vec2(59.6f, 22.4f), EnemyType.CRYSTAL_BEETLE to Vec2(58f, 33f),
    EnemyType.RUNEBOUND_AUTOMATON to Vec2(50.6f, 7f), EnemyType.RUNEBOUND_AUTOMATON to Vec2(55.4f, 7f), EnemyType.SPORE_BAT to Vec2(53f, 8.6f),
  )
}
