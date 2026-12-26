package com.example.froddom

import com.example.froddom.domain.Rifts
import com.example.froddom.domain.StarChart
import com.example.froddom.sim.BalanceSim
import com.example.froddom.sim.BuildPreset
import com.example.froddom.sim.CampaignBot
import com.example.froddom.sim.Climb
import com.example.froddom.sim.ClimbRun
import com.example.froddom.sim.Farming
import com.example.froddom.sim.Ladder
import com.example.froddom.sim.LadderClimb
import com.example.froddom.sim.MapKind
import com.example.froddom.ui.DrawerTab
import java.io.File
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 82: the straight climbs of both endgame ladders, and the drawer's short tab names. */
class Session82Test {
  private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").exists() }

  private fun climb(vararg runs: ClimbRun) = Climb(Ladder.RIFTS, 47, 48, runs.toList(), 3)
  private fun won(tier: Int, seconds: Float = 30f) = ClimbRun(tier, 47, true, 0, true, seconds)
  private fun lost(tier: Int, deaths: Int = 1, met: Boolean = true) = ClimbRun(tier, 47, false, deaths, met, 90f)

  @Test
  fun aClimbEndsAtTheTierThatBeatsIt() {
    val a = climb(won(1), won(2), lost(3), lost(3, met = false), lost(3, deaths = 0))
    assertEquals(2 to 3, a.cleared to a.reached)
    val b = climb(*(1..Ladder.TOP).map { won(it, seconds = 60f) }.toTypedArray())
    val way = LadderClimb.Way(listOf(a, b))
    assertEquals(listOf(8.5f, 8.5f, 2, 15, 1), listOf(way.mean, way.median, way.worst, way.best, way.topped))
    assertEquals("one won try of four at Tier 3", 3, way.wall)
    val low = way.bands[0]
    assertEquals(listOf(2, 1, 9, 1), listOf(low.climbs, low.ended, low.attempts, low.stalled))
    assertEquals("only cleared maps are timed", 50f, low.seconds!!, 0.01f)
    assertEquals("deaths are per climb that got there", 1f, low.deaths, 0f)
    assertEquals(1, way.bands[1].climbs)
    assertNull("nothing was lost there", way.bands[1].lostOnTheWay)
    assertNull(LadderClimb.Way(listOf(b)).wall)
    assertEquals("the bands are the whole ladder", (1..Ladder.TOP).toList(), LadderClimb.Band.entries.flatMap { it.tiers })
  }

  /** One campaign and both its climbs, from the simulation to the page. */
  @Test(timeout = 180_000)
  fun bothLaddersAreClimbedStraightUp() {
    val build = BuildPreset.matching("cat_hawk")
    val played = BalanceSim.play(build, 1)
    val r = played.single().let { assertNotNull(it.second, it.first); it.first!! }
    assertEquals(Ladder.entries, r.climbs.keys.toList())
    // Session 83: and the same again on crafted Rare maps.
    assertEquals(Ladder.entries, r.rareClimbs.keys.toList())
    for ((ladder, c) in MapKind.entries.flatMap { r.climbs(it).entries }) {
      assertEquals("$ladder starts where the campaign ended", r.endLevel, c.startLevel)
      assertEquals("no tier is skipped", (1..c.reached).toList(), c.runs.map { it.tier }.distinct())
      assertTrue("no tier is farmed", c.runs.filter { it.won }.groupBy { it.tier }.all { it.value.size == 1 })
      for ((_, tries) in c.runs.groupBy { it.tier }) assertTrue(tries.size <= CampaignBot.CLIMB_TRIES && tries.dropLast(1).none { it.won })
      assertTrue(c.cleared == Ladder.TOP || c.runs.takeLast(CampaignBot.CLIMB_TRIES).none { it.won })
      assertTrue(c.runs.all { it.seconds > 0f && it.heroLevel in c.startLevel..c.endLevel })
      assertTrue("orbs are found and used", c.orbsUsed > 0)
    }
    for ((ladder, c) in r.climbs) assertTrue("$ladder", c.runs.all { it.mods.isEmpty() })
    for ((ladder, c) in r.rareClimbs) for (run in c.runs) {
      val white = ladder == Ladder.RIFTS && run.tier <= Rifts.GATE_TIER
      assertEquals("$ladder Tier ${run.tier}", if (white) 0 else 4, run.mods.distinct().size)
    }
    fun early(c: Climb) = c.runs.filter { it.tier <= Rifts.GATE_TIER }.map { listOf(it.tier, it.won, it.deaths, it.seconds) }
    assertEquals("without a Crest both climbs are the same runs", early(r.climbs.getValue(Ladder.RIFTS)), early(r.rareClimbs.getValue(Ladder.RIFTS)))
    assertEquals(Rifts.monsterLevel(15) to StarChart.monsterLevel(15), Ladder.RIFTS.monsterLevel(15) to Ladder.VISIONS.monsterLevel(15))
    val report = BalanceSim.report(build, played, 1)
    assertTrue(report.contains("STRAIGHT LADDER CLIMBS, Tier 1 to 15"))
    // Session 84: and the farming benchmark, from the same moment.
    assertTrue(report.contains("FARMING BENCHMARK, Tier 15 after 0 → 15 → 40 farmed maps"))
    val stops = r.farming!!.stops
    assertEquals(listOf(0, 15, 40), stops.map { it.after })
    assertEquals(listOf(0, 15, 40), stops.map { it.farmed.size })
    assertEquals("it starts where the campaign ended", r.endLevel, stops[0].gear.level)
    for (s in stops) for (ladder in Ladder.entries) for (kind in MapKind.entries) {
      val tries = s.trials.getValue(ladder to kind)
      assertEquals(Farming.TRIES, tries.size)
      assertTrue(tries.all { it.tier == 15 && it.heroLevel == s.gear.level && it.mods.size == if (kind == MapKind.RARE) 4 else 0 })
      assertEquals("the same maps at every stop", stops[0].trials.getValue(ladder to kind).map { it.mods }, tries.map { it.mods })
    }
    val farmed = stops.last().farmed
    assertTrue(farmed.all { it.run.tier in 8..12 })
    assertEquals("half of them Rifts", 20, farmed.count { it.ladder == Ladder.RIFTS })
    assertEquals("each tier as often", setOf(8), farmed.groupBy { it.run.tier }.values.map { it.size }.toSet())
    assertTrue("nothing but what was found makes a hero stronger", stops[2].gear.power > stops[0].gear.power && farmed.sumOf { it.uniques + it.sets } > 0)

    val dir = File.createTempFile("froddom", "").apply { delete(); mkdirs() }
    try {
      File(dir, "sim.json").writeText(BalanceSim.json(build, played, 1))
      val run = ProcessBuilder("python3", "-B", File(root, "tools/generate_balance_report.py").path, "$dir/sim.json", "--html", "$dir/page.html", "--no-pdf").redirectErrorStream(true).start()
      val said = run.inputStream.bufferedReader().readText()
      assertTrue(run.waitFor(60, TimeUnit.SECONDS))
      assertEquals(said, 0, run.exitValue())
      val page = File(dir, "page.html").readText()
      for (text in listOf("6. Straight endgame ladder climb", "7. Farming benchmark", "Rift Ladder, build by build", "Star Chart, tier by tier", "T13–15", "Lost tries by modifier, crafted Rare maps")) assertTrue(text, page.contains(text))
    } finally {
      dir.deleteRecursively()
    }
  }

  /** At 360 dp the drawer has 332 dp for its tabs: about 50 letters' worth, gaps and borders included. */
  @Test
  fun theDrawersShortTabNamesFitAPhone() {
    assertTrue(DrawerTab.entries.sumOf { it.short.length } + " (49)".length <= 40)
    assertEquals(listOf("Hero & Bag", "Passive Web", "Quest", "Chronicle", "Bestiary"), DrawerTab.entries.map { it.label })
  }
}
