package com.example.froddom

import com.example.froddom.domain.AbbeyQuestState
import com.example.froddom.domain.CausewayQuestState
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.QuestRegion
import com.example.froddom.domain.QuestState
import com.example.froddom.domain.RegionQuest
import com.example.froddom.domain.SideQuest
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Lair
import com.example.froddom.engine.MonsterRank
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import com.example.froddom.engine.ZoneDressing
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Session 29: the wild regions are about three times larger, but the levels a hero arrives at each Boss Lair with must not run
 * away. Simulates the campaign twice on a spread of heroes' maps, from the real spawns, champions, XP curve and quest rewards:
 *  - **main path**: only what stands within reach of the main road (entrance, waystone, Wing Warden, lair) and the main quests;
 *  - **full clear**: every creature, elite camp, cellar and mini-event, and every side quest.
 */
class RegionLevelPacingTest {
  private class Run(val arrivals: List<Int>, val end: Int)

  private val quests = listOf(QuestState.REWARD_XP, AbbeyQuestState.REWARD_XP, RegionQuest.FOUNDRY.rewardXp, RegionQuest.HIGHROAD.rewardXp)
  private val sideRegions = listOf(QuestRegion.BRIAR, QuestRegion.ABBEY, QuestRegion.FOUNDRY, QuestRegion.HIGHROAD)
  private val cellars = World.CELLAR_ZONES

  private fun campaign(seed: Int, full: Boolean): Run {
    val g = GameEngine(hero(), World(seed * 101, layoutSeed = seed.toLong()), seed = seed.toLong())
    val w = g.world
    var h: HeroState = hero()
    fun gain(xp: Int) { h = h.gainXp(xp).first }
    fun wild(z: Zone) = g.enemies.filter { !it.pooled && !it.type.isBoss && w.zoneAt(it.home) == z }
    fun kill(list: List<Enemy>) = list.forEach { gain(g.killXp(it)) }
    if (full) gain(SideQuest.FIRST_STRIKE.rewardXp)
    val arrivals = ZoneDressing.ZONES.mapIndexed { act, z ->
      val road = if (z == Zone.BRIAR_HOLLOW) w.trail else w.regionMap(z)!!.mainRoad.flatMap { it.path.zipWithNext { a, b -> List(12) { k -> a + (b - a) * (k / 12f) } }.flatten() }
      val near = { p: Vec2 -> road.any { it.dist(p) < NEAR_ROAD } }
      if (full) {
        kill(wild(z))
        kill(wild(cellars[act]))
        val ev = g.wildEvents[act]
        ev.wave.forEachIndexed { i, t -> gain((t.xp * CombatEngine.xpScale(t.level) * GameEngine.packXp(t) * (if (i == 0) MonsterRank.MAGIC.xpMultiplier else 1f)).roundToInt()) }
        // The side quests done on the way; the bounties come in with their region's.
        SideQuest.entries.filter { it.region == sideRegions[act] }.forEach { gain(it.rewardXp) }
      } else {
        kill(wild(z).filter { near(it.home) })
      }
      val arrival = h.level
      kill(listOf(g.bossOf(Lair.entries[act])))
      gain(quests[act])
      if (act == 0) {
        // The Abbey Causeway lies between Acts I and II.
        kill(wild(Zone.ABBEY_CAUSEWAY).let { all -> if (full) all else all.filter { kotlin.math.abs(it.home.y - 20f) < NEAR_ROAD } })
        gain(CausewayQuestState.REWARD_XP)
      }
      arrival
    }
    return Run(arrivals, h.level)
  }

  private val seeds = 1..16
  private val main = seeds.map { campaign(it, full = false) }
  private val full = seeds.map { campaign(it, full = true) }
  private fun List<Run>.act(i: Int) = map { it.arrivals[i] }

  @Test
  fun heroesReachEachBossLairInItsBand() {
    for ((i, lair) in Lair.entries.withIndex()) {
      println(
        "PACING ${lair.name} (boss Lv ${lair.bossType.level}): main path ${main.act(i).min()}-${main.act(i).max()} (mean ${main.act(i).average()}), " +
          "full clear ${full.act(i).min()}-${full.act(i).max()} (mean ${full.act(i).average()})",
      )
      val (low, high) = BANDS.getValue(lair)
      assertTrue("${lair.name} main path arrives at ${main.act(i)}", main.act(i).all { it in low })
      assertTrue("${lair.name} full clear arrives at ${full.act(i)}", full.act(i).all { it in high })
      assertTrue("nobody out-levels ${lair.bossType.displayName}", full.act(i).all { it <= lair.bossType.level })
    }
  }

  /** Exploring everything pays about one level more than clearing everything did in v0.28 (same simulation, on that commit). */
  @Test
  fun fullExplorationIsWorthAboutOneExtraLevel() {
    for ((i, old) in FULL_CLEAR_V028.withIndex()) {
      val gain = full.act(i).average() - old
      assertTrue("${Lair.entries[i]}: $gain levels over v0.28", gain in -0.1..1.6) // Session 75: +10 % for champions above the hero (it was 1.25)
    }
  }

  @Test
  fun theWildsHoldAQuarterMoreCreaturesThanInSession29() {
    val w = World()
    // v0.29's counts: every spawn and elite of the region, its boss aside (the packs, a third more, are in Session30Test).
    val old = mapOf(Zone.BRIAR_HOLLOW to 48, Zone.SUNKEN_CRYPTS to 42, Zone.COPPERMILL_FOUNDRY to 41, Zone.KINGS_HIGHROAD to 41)
    for ((i, z) in ZoneDressing.ZONES.withIndex()) {
      val n = w.spawns.count { w.zoneAt(it.pos) == z } + w.eliteSlots.count { it.zone == z || it.zone == World.CELLAR_ZONES[i] }
      assertTrue("$z: $n creatures", n / old.getValue(z).toFloat() in 1.22f..1.4f)
    }
    // Session 42: the bridge's Fen Lurker gave way to the two Inquisition Sentries on the corner landing.
    assertEquals(23, w.spawns.count { w.zoneAt(it.pos) == Zone.ABBEY_CAUSEWAY })
  }

  companion object {
    /** A hero on the road draws (or is drawn to) whatever stands within this many tiles of it. */
    const val NEAR_ROAD = 9f
    /** The levels a main-path hero and a completionist should reach each lair with. */
    val BANDS = mapOf(
      Lair.ROOT_DEN to (4..5 to 5..6),
      Lair.OSSUARY_SANCTUM to (8..10 to 10..12),
      Lair.FOREMANS_WORKS to (12..14 to 14..16),
      Lair.INQUISITORS_COURT to (16..18 to 19..21),
    )
    val FULL_CLEAR_V028 = listOf(5.0, 10.13, 14.31, 19.0)
  }
}
