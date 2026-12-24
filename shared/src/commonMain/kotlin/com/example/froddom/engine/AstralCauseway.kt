package com.example.froddom.engine

import kotlin.math.PI

/**
 * Session 70: Act IV's second region, the Astral Causeway (x 0 = [World.STAR_ROAD_X], local tiles): a road of star-stone hung over the starfield, past the arch behind
 * Aelira's dais. From the **Starlight Sanctuary** in the south-west (safe: the arch back, the waystone, a hearth and a stash) east along the **lower deck** to the
 * **crossing court**, north to the **high deck**, and west along it to the **astral altar**, where Lord Malakor stands ([MalakorFight]).
 *
 * The road has cracked across: its **Pulsing Void Fissures** ([FISSURES]) open one after another. Its garrison is the Sanctum's, [GARRISON_BONUS] levels higher (Lv 45–47).
 */
object AstralCauseway {
  const val W = 102f
  const val H = 66f
  const val GARRISON_BONUS = 4
  val ROOMS: List<IntArray> = listOf(
    intArrayOf(4, 48, 24, 60),   // the Starlight Sanctuary
    intArrayOf(24, 51, 34, 57),  // first span
    intArrayOf(34, 47, 62, 61),  // the lower deck
    intArrayOf(62, 51, 70, 57),  // second span
    intArrayOf(70, 42, 98, 62),  // the crossing court
    intArrayOf(81, 34, 87, 42),  // span north
    intArrayOf(52, 20, 98, 34),  // the high deck
    intArrayOf(46, 24, 52, 30),  // the last span
    intArrayOf(6, 10, 46, 40),   // the astral altar
  )
  val SPANS: List<Int> = listOf(1, 3, 5, 7)
  val ground: SpireGround by lazy { SpireGround(W.toInt(), H.toInt(), ROOMS, SPANS) }
  /** Safe: creatures never enter it, nor notice a hero inside. */
  val SANCTUARY = Area(4f, 48f, 24f, 60f)
  /** Lord Malakor fights here and nowhere else. */
  val ALTAR = Area(6f, 10f, 46f, 40f)

  val ARRIVAL = Vec2(9.6f, 53.4f)
  /** The arch back to the Sanctum. */
  val EXIT = Vec2(8f, 49.3f)
  val WAYSTONE = Vec2(19.6f, 51.2f)
  val HEARTH = Vec2(14f, 51f)
  val STASH = Vec2(6.6f, 57.6f)
  val MALAKOR = Vec2(26f, 19f)
  /** The arch at the altar's north wall: dark until Quest XIV is done, and then the way to the Act's finale. */
  val STAR_GATE = Vec2(26f, 11.3f)

  /** A crack across the road: its middle, the way it runs and half its length. There is always a way round one, and time to step off it. */
  class Fissure(val at: Vec2, val angle: Float, val half: Float)

  private const val ACROSS = PI.toFloat() / 2f
  /** In the order a hero meets them, which is the order they open in. */
  val FISSURES: List<Fissure> = listOf(
    Fissure(Vec2(40f, 52f), ACROSS, 4f), Fissure(Vec2(47f, 56f), ACROSS, 4f), Fissure(Vec2(57f, 52f), ACROSS, 4f),
    Fissure(Vec2(66f, 54f), 0.9f, 2.4f),
    Fissure(Vec2(76f, 48f), 0.6f, 4f), Fissure(Vec2(84f, 58f), 0f, 4.4f), Fissure(Vec2(92f, 48f), -0.6f, 4f),
    Fissure(Vec2(90f, 25f), ACROSS, 4f), Fissure(Vec2(77f, 29f), ACROSS, 4f), Fissure(Vec2(70f, 25f), ACROSS, 4f), Fissure(Vec2(57f, 29f), ACROSS, 4f),
  )
  /** How far to either side of its line a fissure strikes. */
  const val FISSURE_WIDTH = 0.95f
  /** From one burst to the next, of which the void wells up for [FISSURE_FUSE]; the next along opens [FISSURE_ROLL] after. */
  const val FISSURE_PERIOD = 4.8f
  const val FISSURE_FUSE = 1.4f
  const val FISSURE_ROLL = 0.9f
  const val FISSURE_EARSHOT = 20f

  /** The two ends of a crack at [at], [half] long to either side along [angle]. */
  fun ends(at: Vec2, angle: Float, half: Float): Pair<Vec2, Vec2> = Vec2.fromAngle(angle, half).let { (at - it) to (at + it) }
  fun strikes(at: Vec2, angle: Float, half: Float, p: Vec2, body: Float): Boolean =
    ends(at, angle, half).let { (a, b) -> CombatEngine.distToSegment(p, a, b) <= FISSURE_WIDTH + body }

  /** Orreries let into the floor: a centre and the outermost ring's radius (drawing only). */
  val ORRERIES: List<Pair<Vec2, Float>> = listOf(Vec2(51.5f, 54f) to 5.4f, Vec2(84f, 52f) to 8.4f, Vec2(64f, 27f) to 5.4f, Vec2(26f, 25f) to 11.5f)

  val PROPS: List<Pair<Vec2, CavePropKind>> = listOf(
    Vec2(22.4f, 58.6f), Vec2(35.6f, 48.8f), Vec2(35.6f, 59.4f), Vec2(60.4f, 59.4f), Vec2(71.6f, 43.8f), Vec2(96.4f, 43.8f), Vec2(71.6f, 60.4f), Vec2(96.4f, 60.4f),
    Vec2(53.6f, 21.8f), Vec2(96.4f, 21.8f), Vec2(96.4f, 32.4f), Vec2(53.6f, 32.4f), Vec2(8f, 12.6f), Vec2(44f, 12.6f), Vec2(8f, 38f), Vec2(44f, 38f),
  ).map { it to CavePropKind.STAR_CRYSTAL }
  val PILLARS: List<Vec2> = listOf(
    Vec2(43.4f, 48.6f), Vec2(53f, 59.4f), Vec2(74f, 54f), Vec2(94f, 53f), Vec2(86f, 31.8f), Vec2(73.6f, 21.8f), Vec2(63.6f, 31.8f), Vec2(12f, 17f), Vec2(40f, 17f), Vec2(12f, 33f), Vec2(40f, 33f),
  )
  val BANNERS: List<Vec2> = listOf(
    Vec2(11.4f, 48f), Vec2(16.8f, 48f), Vec2(22f, 48f), Vec2(40f, 47f), Vec2(48f, 47f), Vec2(56f, 47f), Vec2(75f, 42f), Vec2(93f, 42f),
    Vec2(58f, 20f), Vec2(66f, 20f), Vec2(78f, 20f), Vec2(86f, 20f), Vec2(93f, 20f), Vec2(11f, 10f), Vec2(16f, 10f), Vec2(21f, 10f), Vec2(31f, 10f), Vec2(36f, 10f), Vec2(41f, 10f),
  )

  val CAMPS: List<Pair<EnemyType, Vec2>> = listOf(
    // The lower deck.
    EnemyType.VOID_OWL_KNIGHT to Vec2(43f, 52f), EnemyType.VOID_OWL_KNIGHT to Vec2(43.6f, 57f), EnemyType.STARFALL_STARGAZER to Vec2(51f, 50f), EnemyType.ASTRAL_GOLEM to Vec2(51.6f, 54.6f),
    EnemyType.STARFALL_STARGAZER to Vec2(56f, 58.4f), EnemyType.VOID_OWL_KNIGHT to Vec2(59.6f, 54f),
    // The crossing court.
    EnemyType.VOID_OWL_KNIGHT to Vec2(77.6f, 52.6f), EnemyType.ASTRAL_GOLEM to Vec2(83f, 52f), EnemyType.VOID_OWL_KNIGHT to Vec2(81f, 46.4f), EnemyType.STARFALL_STARGAZER to Vec2(90f, 53f),
    EnemyType.STARFALL_STARGAZER to Vec2(92f, 57.6f), EnemyType.ASTRAL_GOLEM to Vec2(87.6f, 46f), EnemyType.VOID_OWL_KNIGHT to Vec2(80f, 59.6f),
    // The high deck.
    EnemyType.VOID_OWL_KNIGHT to Vec2(93f, 28f), EnemyType.VOID_OWL_KNIGHT to Vec2(93.6f, 24f), EnemyType.STARFALL_STARGAZER to Vec2(84f, 23f), EnemyType.ASTRAL_GOLEM to Vec2(80.6f, 27f),
    EnemyType.STARFALL_STARGAZER to Vec2(74f, 31f), EnemyType.ASTRAL_GOLEM to Vec2(67f, 26f), EnemyType.VOID_OWL_KNIGHT to Vec2(66f, 30f), EnemyType.VOID_OWL_KNIGHT to Vec2(61f, 27f),
    EnemyType.STARFALL_STARGAZER to Vec2(59f, 23f),
  )
}
