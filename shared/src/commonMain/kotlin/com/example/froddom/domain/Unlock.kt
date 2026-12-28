package com.example.froddom.domain

/**
 * Session 95: the two endgames, each announced once by a banner and a toast of its own when it opens. Rifts open with Archon Solarius's fall ([Rifts.unlocked]), the Star Chart
 * and its Visions with Aurelion's ([StarChart.awake]). What a hero has been told is saved ([HeroState.heralds]), so nobody misses it by leaving the game at the wrong moment.
 */
enum class Unlock(val title: String, val line: String, val toast: String, val color: Long) {
  RIFTS(
    "Rifts are open!", "Rift Tiers 1–${Rifts.GATE_TIER} wait at the Rift Stone in Oakhaven Watch",
    "The Rift Stone: north-east in Oakhaven Watch, and in the Astronomer's Lee.", 0xFFD9A8FF,
  ),
  VISIONS(
    // Session 96: both of what Aurelion's fall opens, and both places it is found.
    "Visions and Rift Tiers ${Rifts.GATE_TIER + 1}–${Rifts.STARFALL_TIER} are open!", "The Star Chart and higher Rifts, in Oakhaven Watch and the Astronomer's Lee",
    "Rift Stone and Astrolabe: both in Oakhaven Watch, and in the Astronomer's Lee.", 0xFF9CC4FF,
  );

  fun open(h: HeroState): Boolean = when (this) {
    RIFTS -> Rifts.unlocked(h)
    VISIONS -> StarChart.awake(h)
  }

  companion object {
    /** What has opened for [h] that they haven't been told of yet, or null. */
    fun due(h: HeroState): Unlock? = entries.firstOrNull { it !in h.heralds && it.open(h) }

    fun encode(s: Set<Unlock>): String = s.sorted().joinToString(",") { it.name }

    /** A save from before Session 95 has no such line: a hero who has closed a Rift, or a Vision, needs no telling. */
    fun decode(s: String?, rift: RiftState, chart: ChartState): Set<Unlock> =
      if (s == null) setOfNotNull(RIFTS.takeIf { rift.completed > 0 }, VISIONS.takeIf { chart.cleared > 0 })
      else s.split(',').mapNotNull { n -> entries.firstOrNull { it.name == n } }.toSet()
  }
}
