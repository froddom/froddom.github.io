package com.example.froddom

import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.QuestState
import com.example.froddom.engine.Area
import com.example.froddom.engine.FloorTrap
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.TrackPhase
import com.example.froddom.engine.TrackProgram
import com.example.froddom.engine.TrapKind
import com.example.froddom.engine.TrapPattern
import com.example.froddom.engine.TrapPhase
import com.example.froddom.engine.Traps
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Session 46: trap polish from real-device playtesting: a minor Bleed from exposed spikes, a brisker 3.8 s checkerboard with a 0.9 s
 * shared safe window, and the single-file tracks' seamless 4-phase sequence (Alternating → 2 Off, 1 On → 2 On, 1 Off → Twin Waves
 * 4 plates apart) with no dead pause between movements.
 */
class Session46Test {

  private val world = World()

  // ============================================================== 1. The minor spike Bleed

  private fun onCauseway(): GameEngine {
    val g = plainEngine(endgameHero(8).copy(quest = QuestState(QuestStage.COMPLETE, QuestState.REQUIRED_KILLS, true)))
    g.park()
    return g
  }

  /** A test trap on the Causeway's open landing, [beat] s into its cycle now. */
  private fun GameEngine.trapAhead(kind: TrapKind, beat: Float): FloorTrap {
    val x = World.CAUSEWAY_X + 7.2f
    val t = FloorTrap(kind, Area(x, 19f, x + 2f, 21f), beat - time, 6)
    world.addTestTrap(t)
    return t
  }

  @Test fun theSpikeBleedIsMinorTwoSecondsAndAboutAThirdOfTheCleavers() {
    assertEquals(2.0f, Traps.SPIKE_BLEED_SECONDS, 0f)
    val ratio = Traps.SPIKE_BLEED_SHARE / Traps.BLEED_SHARE
    assertTrue("35–40% of the cleaver's Bleed: $ratio", ratio in 0.35f..0.40f)
    for (level in listOf(6, 13, 20)) {
      val r = Traps.spikeBleedPerSecond(level) / Traps.bleedPerSecond(level)
      assertTrue("level $level: $r", r in 0.35f..0.40f)
    }
  }

  @Test fun exposedSpikesLeaveAMinorBleedThatOnlyMovementFeedsAndTheFlaskStanches() {
    val g = onCauseway()
    val t = g.trapAhead(TrapKind.SPIKES, Traps.SPIKE_SAFE + Traps.SPIKE_WARN + 0.1f)
    assertEquals(TrapPhase.ACTIVE, t.phaseAt(g.time))
    g.placeHero(t.center)
    g.hp = g.stats.maxHp.toFloat()
    g.update(1 / 60f, Vec2.ZERO, attackHeld = false)
    assertTrue("struck", g.hp < g.stats.maxHp - 1f)
    assertTrue(g.bleeding)
    assertEquals(Traps.SPIKE_BLEED_SECONDS, g.bleedTimer, 0.05f)
    // Its rate per tick is 37.5% of the cleaver's at the same level (the level gap applies to both alike).
    val cleaver = onCauseway()
    val c = cleaver.trapAhead(TrapKind.CLEAVER, Traps.CLEAVER_REST + Traps.CLEAVER_TELEGRAPH + 0.05f)
    cleaver.placeHero(c.center)
    cleaver.update(1 / 60f, Vec2.ZERO, attackHeld = false)
    assertTrue(cleaver.bleeding)
    val ratio = g.bleedPerSecond / cleaver.bleedPerSecond
    assertEquals(Traps.SPIKE_BLEED_RATIO, ratio, 0.01f)

    // Standing still, it does not bleed.
    g.placeHero(t.center + Vec2(3f, 0f))
    val still = g.hp
    repeat(30) { g.update(1 / 60f, Vec2.ZERO, attackHeld = false) }
    assertEquals(still, g.hp, 0.01f)
    // Moving, it does.
    repeat(20) { g.update(1 / 60f, Vec2(1f, 0f), attackHeld = false) }
    repeat(18) { g.update(1 / 60f, Vec2.ZERO, attackHeld = false) }
    assertTrue("moving bleeds: ${g.hp} vs $still", g.hp < still - 0.01f)
    // The flask stanches it.
    assertTrue(g.bleeding)
    assertTrue(g.drinkFlask())
    assertFalse(g.bleeding)
  }

  @Test fun theSpikeBleedRunsOutAfterTwoSeconds() {
    val g = onCauseway()
    val t = g.trapAhead(TrapKind.SPIKES, Traps.SPIKE_SAFE + Traps.SPIKE_WARN + 0.1f)
    g.placeHero(t.center)
    g.update(1 / 60f, Vec2.ZERO, attackHeld = false)
    g.placeHero(t.center + Vec2(4f, 0f))
    repeat(126) { g.update(1 / 60f, Vec2.ZERO, attackHeld = false) }
    assertFalse("gone after 2 s", g.bleeding)
  }

  @Test fun aSpikeStrikeNeverWeakensACleaversBleed() {
    val g = onCauseway()
    val c = g.trapAhead(TrapKind.CLEAVER, Traps.CLEAVER_REST + Traps.CLEAVER_TELEGRAPH + 0.05f)
    g.placeHero(c.center)
    g.update(1 / 60f, Vec2.ZERO, attackHeld = false)
    val rate = g.bleedPerSecond
    val timer = g.bleedTimer
    val s = FloorTrap(TrapKind.SPIKES, Area(c.box.left + 4f, 19f, c.box.left + 6f, 21f), Traps.SPIKE_SAFE + Traps.SPIKE_WARN + 0.1f - g.time, 6)
    g.world.addTestTrap(s)
    g.placeHero(s.center)
    g.update(1 / 60f, Vec2.ZERO, attackHeld = false)
    assertEquals(rate, g.bleedPerSecond, 1e-4f)
    assertTrue(g.bleedTimer >= timer - 0.05f)
  }

  // ============================================================== 2. The 3.8 s checkerboard with a 0.9 s shared window

  @Test fun theCheckerboardRunsThreePointEightWithANinthOfASecondShared() {
    assertEquals(1.9f, Traps.CHECKER_SAFE, 0f)
    assertEquals(0.9f, Traps.CHECKER_WARN, 0f)
    assertEquals(1.0f, Traps.CHECKER_UP, 0f)
    assertEquals(3.8f, Traps.CHECKER_CYCLE, 1e-5f)
    assertEquals(0.9f, Traps.CHECKER_OVERLAP, 0f)
    for (zone in listOf(Zone.PROVING_GROUND, Zone.INQUISITORS_COURT)) {
      val plates = world.trapsIn(zone).filter { it.pattern == TrapPattern.CHECKERBOARD }
      assertTrue(plates.isNotEmpty())
      for (p in plates) assertEquals(3.8f, p.cycle, 1e-5f)
      // Neighbours never exposed together; both flat for two full 0.9 s windows a cycle.
      var shared = 0f
      var run = 0f
      var best = 0f
      var t = 0.0005f
      while (t < Traps.CHECKER_CYCLE) {
        val live = plates.filter { it.harmful(t) }
        assertTrue("$zone at $t", live.map { it.bank }.toSet().size <= 1)
        if (live.isEmpty()) { shared += 0.001f; run += 0.001f; best = maxOf(best, run) } else run = 0f
        t += 0.001f
      }
      assertEquals("$zone: two 0.9 s windows", 1.8f, shared, 0.02f)
      assertEquals("$zone: a full 0.9 s at once", 0.9f, best, 0.02f)
    }
    // Trial cellars' Wing 2 checkerboards run the same beat.
    val g = GameEngine(endgameHero(), seed = 2, trialChance = 1f)
    for (c in g.world.cellars) {
      val squares = g.world.trapsIn(c.zone).filter { it.pattern == TrapPattern.CHECKERBOARD }
      assertTrue(squares.isNotEmpty())
      assertTrue(squares.all { it.cycle == Traps.CHECKER_CYCLE })
      // Wing 1 runs the 4-phase track.
      assertTrue(g.world.trapsIn(c.zone).any { it.pattern == TrapPattern.SEQUENCED_TRACK && it.program!!.plates == Traps.CELLAR_ROWS })
    }
  }

  // ============================================================== 3. The seamless 4-phase single-file sequence

  private fun harmful(p: TrackProgram, t: Float) = (0 until p.plates).filter { p.phase(it, t) == TrapPhase.ACTIVE }

  @Test fun theProgramPlaysFourMovementsInOrderBackToBack() {
    for (n in listOf(4, 18)) {
      val p = TrackProgram(n)
      val order = mutableListOf<TrackPhase>()
      var t = 0f
      while (t < p.period) {
        val m = p.movementAt(t)
        assertNotNull("never a calm (n $n, t $t)", m)
        if (order.lastOrNull() != m) order += m!!
        t += 0.01f
      }
      assertEquals(
        listOf(TrackPhase.ALTERNATING, TrackPhase.TWO_OFF_ONE_ON, TrackPhase.TWO_ON_ONE_OFF, TrackPhase.TWIN_WAVES), order,
      )
      // The spans are back to back, from 0 to the period: no gap between movements or before the program repeats.
      val spans = TrackPhase.entries.map { p.span(it) }
      assertEquals(0f, spans.first().start, 0f)
      for ((a, b) in spans.zipWithNext()) assertEquals("seamless hand-off", a.endInclusive, b.start, 1e-5f)
      assertEquals(p.period, spans.last().endInclusive, 1e-5f)
    }
  }

  @Test fun thereIsNoDeadPauseAtAnyMomentSomePlateIsShiveringOrUp() {
    for (n in listOf(4, 18)) {
      val p = TrackProgram(n)
      var t = 0.002f
      while (t < 2 * p.period) {
        assertTrue("n $n, t $t: all plates idle", (0 until n).any { p.phase(it, t) != TrapPhase.SAFE })
        t += 0.004f
      }
      // Each movement's first warning starts the instant the last strike before it retracts.
      for ((a, b) in TrackPhase.entries.zipWithNext()) {
        val handOff = p.span(b).start
        val lastEnd = p.windows.flatten().filter { it.end <= handOff + 1e-4f }.maxOf { it.end }
        val firstWarn = p.windows.flatten().filter { it.warn >= handOff - 1e-4f }.minOf { it.warn }
        assertEquals("$a → $b", lastEnd, firstWarn, 1e-4f)
      }
    }
  }

  @Test fun phaseThreeKeepsOneFlatPocketInThreeAndWalksItForward() {
    val p = TrackProgram(18)
    val span = p.span(TrackPhase.TWO_ON_ONE_OFF)
    val pockets = mutableListOf<Int>()
    var t = span.start + 0.005f
    while (t < span.endInclusive) {
      val live = harmful(p, t)
      if (live.isNotEmpty()) {
        val flat = (0 until 18).filterNot { it in live }
        assertEquals("two up, one flat", 12, live.size)
        assertEquals("one pocket in three", 1, flat.map { it % 3 }.toSet().size)
        assertTrue("pockets are three plates apart", flat.zipWithNext().all { (a, b) -> b - a == 3 })
        if (pockets.lastOrNull() != flat.first() % 3) pockets += flat.first() % 3
      }
      t += 0.01f
    }
    assertEquals("the pocket steps forward a plate at a time", listOf(0, 1, 2, 0, 1, 2), pockets)
  }

  @Test fun phaseFourSendsTwinWavesFourPlatesApart() {
    assertEquals(4, TrackProgram.TWIN_GAP)
    val p = TrackProgram(18)
    val span = p.span(TrackPhase.TWIN_WAVES)
    // Every plate strikes twice in the movement, the second strike TWIN_GAP cascade steps after the first.
    for (i in 0 until 18) {
      val strikes = p.windows[i].filter { it.warn >= span.start - 1e-4f }
      assertEquals(2, strikes.size)
      assertEquals(TrackProgram.TWIN_GAP * TrackProgram.CASCADE_STEP, strikes[1].warn - strikes[0].warn, 1e-4f)
      assertEquals(span.start + i * TrackProgram.CASCADE_STEP, strikes[0].warn, 1e-4f)
      assertTrue("a flat moment between the waves on plate $i", strikes[1].warn > strikes[0].end)
    }
    // Mid-movement two separate walls of spikes roll down the track, their fronts four plates apart.
    var sawTwin = false
    var t = span.start + 0.005f
    while (t < span.endInclusive) {
      val live = harmful(p, t)
      val groups = live.fold(mutableListOf<MutableList<Int>>()) { acc, i -> if (acc.lastOrNull()?.last() == i - 1) acc.last() += i else acc += mutableListOf(i); acc }
      // (Once the leading wall has reached the last plate it stops there, so compare only while both are rolling.)
      if (groups.size == 2 && groups[1].max() < 17) {
        sawTwin = true
        assertEquals("fronts four plates apart at $t: $groups", TrackProgram.TWIN_GAP, groups[1].max() - groups[0].max())
        assertTrue("a flat gap between the walls", groups[1].min() - groups[0].max() >= 2)
      }
      assertTrue("never more than two walls", groups.size <= 2)
      t += 0.01f
    }
    assertTrue(sawTwin)
  }

  @Test fun everySequencedTrackRunsTheFourPhaseProgram() {
    val tracks = listOf(world.trapsIn(Zone.PROVING_GROUND), world.trapsIn(Zone.ABBEY_CAUSEWAY))
      .map { z -> z.filter { it.pattern == TrapPattern.SEQUENCED_TRACK } }
    for (track in tracks) {
      assertTrue(track.isNotEmpty())
      val p = track.first().program!!
      val seen = mutableSetOf<TrackPhase>()
      var t = 0f
      while (t < p.period) { track.first().movementAt(t)?.let { seen += it }; t += 0.05f }
      assertEquals(TrackPhase.entries.toSet(), seen)
    }
  }

  @Test fun theVersionIsZeroPointFortySixAndClaudeMdStaysLean() {
    val root = listOf(File("."), File("..")).first { File(it, "gradle.properties").exists() }
    val v = Regex("froddom.version=0\\.(\\d+)").find(File(root, "gradle.properties").readText())!!.groupValues[1].toInt()
    assertTrue(v >= 46)
    val doc = File(root, "CLAUDE.md").readText()
    assertTrue(doc.contains("## Session 46"))
    assertTrue("CLAUDE.md stays under 35k characters: ${doc.length}", doc.length < 35_000)
    assertTrue(File(root, "CHANGELOG.md").readText().contains("## Session 39"))
  }
}
