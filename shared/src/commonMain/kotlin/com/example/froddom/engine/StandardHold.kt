package com.example.froddom.engine

/**
 * Session 89: Quest XIII's hold. The hero looses the winch of the Great Sun-Standard ([GildedMews.STANDARD]) and stays by it while the cloth comes down: [SECONDS] of winding, which counts only while they
 * stand within [RING] of the mast. Three waves come for it as it winds ([WAVES]): from the mews-house, from the lawn, and then from both. With nobody left standing it winds [RUSH] times as fast, so a strong
 * hero isn't kept waiting. Leaving the yard ([LOST]), or falling, runs the colours up again and it starts over.
 *
 * The falconers who come are summons (a little XP, no loot: `Enemy.minion`), and whoever is left when the cloth lands gives up. Nothing of it is saved but the end.
 */
class StandardHold(val at: Vec2) {
  /** Seconds wound so far, waves called, and whether the hero stood by the mast this frame. */
  var wound = 0f
    private set
  var waves = 0
    private set
  var held = true
    private set
  val progress: Float get() = (wound / SECONDS).coerceIn(0f, 1f)
  val done: Boolean get() = wound >= SECONDS

  /** One frame with the hero at [hero] and [foes] of the called still up. Returns the wave to call now, if any. */
  fun step(dt: Float, hero: Vec2, foes: Int): Wave? {
    held = hero.dist(at) <= RING
    if (held) {
      val next = WAVES.getOrNull(waves)?.at ?: SECONDS
      // A wave is never skipped by the rush: it comes as soon as the winch gets there.
      wound = minOf(wound + dt * (if (foes == 0 && waves > 0) RUSH else 1f), next)
    }
    val wave = WAVES.getOrNull(waves) ?: return null
    return if (wound >= wave.at) wave.also { waves++ } else null
  }

  /** Who comes [at] so many seconds in, and through which of the yard's ways ([NORTH] / [SOUTH], mews-local). */
  class Wave(val at: Float, val comers: List<Pair<EnemyType, Vec2>>)

  companion object {
    const val SECONDS = 45f
    const val RING = 6f
    const val LOST = 17f
    const val RUSH = 2.5f
    val NORTH = Vec2(31f, 21.4f)
    val SOUTH = Vec2(31f, 42.6f)
    private fun Vec2.by(x: Float) = this + Vec2(x, 0f)
    val WAVES: List<Wave> = listOf(
      Wave(0f, listOf(EnemyType.SUN_FALCONER to NORTH.by(-1.4f), EnemyType.SUN_FALCONER to NORTH.by(1.4f), EnemyType.HIGHREACH_CROSSBOW to NORTH)),
      Wave(15f, listOf(EnemyType.SUN_FALCONER to SOUTH.by(-1.4f), EnemyType.SUN_FALCONER to SOUTH.by(1.4f), EnemyType.HIGHREACH_CROSSBOW to SOUTH)),
      Wave(30f, listOf(EnemyType.BELL_WARDEN to NORTH, EnemyType.SUN_FALCONER to SOUTH.by(-1.4f), EnemyType.SUN_FALCONER to SOUTH.by(1.4f))),
    )
    /** Everyone who can come: a slow hero may have all three waves about them. */
    val POOL: Int = WAVES.sumOf { it.comers.size }
  }
}
