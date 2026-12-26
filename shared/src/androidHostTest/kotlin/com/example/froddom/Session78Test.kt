package com.example.froddom

import com.example.froddom.domain.ActTab
import com.example.froddom.sim.ActTimes
import com.example.froddom.sim.ActTimes.Part
import com.example.froddom.sim.BalanceSim
import com.example.froddom.sim.BuildPreset
import com.example.froddom.sim.Leg
import com.example.froddom.sim.SimBoss
import java.io.File
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 78: the balance bot's clock, levels, deaths and flasks, Act by Act. */
class Session78Test {
  private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").exists() }

  @Test
  fun legsAddUpAndTimesReadAsMinutes() {
    val all = ActTimes.sum(Leg(60f, 1, 20, 2, 5), Leg(30.5f, 20, 31, 1, 0))
    assertEquals(listOf(90.5f, 1, 31, 3, 5), listOf(all.seconds, all.startLevel, all.endLevel, all.deaths, all.flasks))
    assertEquals(listOf("0:00", "1:00", "75:09"), listOf(0.4f, 59.6f, 4509f).map(ActTimes::clock))
  }

  /** Two campaigns, from the simulation to the page. */
  @Test(timeout = 180_000)
  fun everyActIsTimed() {
    val build = BuildPreset.ALL.take(1)
    val played = BalanceSim.play(build, 2, farm = false)
    val good = played.map { assertNotNull(it.second, it.first); it.first!! }
    for (r in good) {
      val detour = r.detour!!
      assertEquals(ActTab.QUESTS, r.acts.keys.toList())
      val legs = r.acts.values.toList()
      assertEquals("the Acts are the whole campaign", r.gameSeconds, legs.map { it.seconds }.sum(), 0.1f)
      assertEquals(1, legs.first().startLevel)
      assertEquals(r.endLevel, legs.last().endLevel)
      assertEquals("one ends where the next begins", legs.dropLast(1).map { it.endLevel }, legs.drop(1).map { it.startLevel })
      assertEquals(legs[2].endLevel, detour.riftLeg.startLevel)
      assertEquals(detour.levelAfter, detour.actFour.startLevel)
      assertEquals(detour.rifts.sumOf { it.deaths }, detour.riftLeg.deaths)
      assertEquals(detour.rifts.map { it.seconds }.sum(), detour.riftLeg.seconds, 5f)
      // Every boss is fought in its own Act, and what was lost to it is among the Act's deaths.
      for ((act, leg) in r.acts) {
        val bosses = r.bosses.filter { it.boss.zone.actTab == act }
        assertTrue("$act", bosses.isNotEmpty() && leg.deaths >= bosses.sumOf { it.bossDeaths } && leg.seconds > bosses.flatMap { it.fights }.sum())
        assertTrue("$act", leg.flasks >= r.log.fights.filter { it.boss.zone.actTab == act }.sumOf { it.flasks })
      }
      assertEquals(SimBoss.entries.size, r.bosses.size)
    }
    val paces = ActTimes(good).paces().associateBy { it.part }
    assertEquals(1f, listOf(Part.ACT_I, Part.ACT_II, Part.ACT_III, Part.ACT_IV).map { paces.getValue(it).share }.sum(), 0.001f)
    assertEquals(1f, paces.getValue(Part.CAMPAIGN_RIFTS).share, 0f)
    assertTrue(paces.values.all { it.median in it.shortest..it.longest && it.seconds in it.shortest..it.longest })
    assertTrue(BalanceSim.report(build, played, 2).contains("ACT PACING, all 2 campaigns"))

    val dir = File.createTempFile("froddom", "").apply { delete(); mkdirs() }
    try {
      File(dir, "sim.json").writeText(BalanceSim.json(build, played, 2))
      val run = ProcessBuilder("python3", "-B", File(root, "tools/generate_balance_report.py").path, "$dir/sim.json", "--html", "$dir/page.html", "--no-pdf").redirectErrorStream(true).start()
      val said = run.inputStream.bufferedReader().readText()
      assertTrue(run.waitFor(60, TimeUnit.SECONDS))
      assertEquals(said, 0, run.exitValue())
      val page = File(dir, "page.html").readText()
      assertTrue(page.contains("Per-Act Pacing &amp; Clear Time Breakdown"))
      for (p in Part.entries) assertTrue(p.name, page.contains(ActTimes.clock(paces.getValue(p).seconds)))
    } finally {
      dir.deleteRecursively()
    }
  }
}
