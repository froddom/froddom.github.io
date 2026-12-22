package com.example.froddom

import com.example.froddom.engine.FloorTrap
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.TrackPhase
import com.example.froddom.engine.TrackProgram
import com.example.froddom.engine.TrapPattern
import com.example.froddom.engine.TrapPhase
import com.example.froddom.engine.Traps
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Session 47: the last two timing nudges from real-device playtesting of v0.46: the single-file tracks' phase 4 becomes a continuous
 * 3-wave Wave Train (walls 4 plates apart, two plates up and two flat, on a 20 % brisker 0.64 s step), and the checkerboard tightens
 * to a 3.4 s cycle (1.7 s flat, 0.8 s shiver, 0.9 s exposed) with a 0.8 s shared safe window.
 */
class Session47Test {

  private val world = World()
  private val step = TrackProgram.TRAIN_STEP

  private fun harmful(p: TrackProgram, t: Float) = (0 until p.plates).filter { p.phase(it, t) == TrapPhase.ACTIVE }

  private fun walls(live: List<Int>): List<List<Int>> =
    live.fold(mutableListOf<MutableList<Int>>()) { acc, i -> if (acc.lastOrNull()?.last() == i - 1) acc.last() += i else acc += mutableListOf(i); acc }

  // ============================================================== 1. The 3-wave Wave Train

  @Test fun theTrainIsThreeWallsFourPlatesApartOnABriskerStep() {
    assertEquals(3, TrackProgram.TRAIN_WAVES)
    assertEquals(4, TrackProgram.TRAIN_GAP)
    assertEquals("20 % brisker than Session 46's 0.8 s", 0.8f * 0.8f, step, 1e-5f)
    assertEquals("each wall two plates thick", 2 * step, TrackProgram.TRAIN_UP, 1e-5f)
    assertEquals("Wave Train", TrackPhase.WAVE_TRAIN.label)
    assertEquals(TrackPhase.WAVE_TRAIN, TrackPhase.entries.last())
  }

  @Test fun everyPlateStrikesOncePerWallInStep() {
    for (n in listOf(4, 18)) {
      val p = TrackProgram(n)
      val span = p.span(TrackPhase.WAVE_TRAIN)
      for (i in 0 until n) {
        // Session 48: after its last wall a plate rejoins Alternating within the span; the train's own strikes are the first three.
        val strikes = p.windows[i].filter { it.warn >= span.start - 1e-4f && it.warn < p.handoffAt(i) }
        assertEquals("plate $i of $n", TrackProgram.TRAIN_WAVES, strikes.size)
        for ((w, s) in strikes.withIndex()) {
          assertEquals(span.start + (i + w * TrackProgram.TRAIN_GAP) * step, s.warn, 1e-4f)
          assertEquals(TrackProgram.WARN, s.up - s.warn, 1e-4f)
          assertEquals(TrackProgram.TRAIN_UP, s.end - s.up, 1e-4f)
        }
        for ((a, b) in strikes.zipWithNext()) assertTrue("flat between walls on plate $i", b.warn > a.end)
      }
      // Session 48: the span runs on past the last wall (the plates behind it already Alternating) to the next phase 1.
      assertEquals(p.period, span.endInclusive, 1e-5f)
    }
  }

  @Test fun theTrackNeverEmptiesBehindTheLeadingWall() {
    val n = 18
    val p = TrackProgram(n)
    val span = p.span(TrackPhase.WAVE_TRAIN)
    var sawThree = false
    var t = span.start + 0.0037f
    while (t < span.endInclusive) {
      // Session 48: only the plates still in the train (not those already rolled back into Alternating behind the last wall).
      val ws = walls(harmful(p, t).filter { p.movementAt(it, t) == TrackPhase.WAVE_TRAIN })
      assertTrue("never more than three walls at $t: $ws", ws.size <= TrackProgram.TRAIN_WAVES)
      for (w in ws) {
        assertTrue("a wall is at most two plates thick: $ws", w.size <= 2)
        if (w.first() > 0 && w.last() < n - 1) assertEquals("an interior wall is exactly two plates: $ws at $t", 2, w.size)
      }
      // Pattern 2 up, 2 flat: consecutive walls' fronts are four plates apart with two flat plates between them.
      for ((a, b) in ws.zipWithNext()) {
        if (b.last() < n - 1 && a.first() > 0) {
          assertEquals("fronts four apart at $t: $ws", TrackProgram.TRAIN_GAP, b.last() - a.last())
          assertEquals("two flat plates between at $t: $ws", 2, b.first() - a.last() - 1)
        }
      }
      if (ws.size == 3) sawThree = true
      // While the last wall is still to enter, a wall stands within four plates of the entrance: no open stretch behind the train.
      val lastEnters = span.start + (TrackProgram.TRAIN_WAVES - 1) * TrackProgram.TRAIN_GAP * step + TrackProgram.WARN
      val leadAt = (t - span.start - TrackProgram.WARN) / step
      if (t > span.start + TrackProgram.WARN + 0.05f && t < lastEnters && leadAt < n - 1) {
        assertTrue("a wall near the entrance at $t: $ws", ws.isNotEmpty() && ws.first().first() < TrackProgram.TRAIN_GAP)
      }
      t += 0.01f
    }
    assertTrue(sawThree)
  }

  @Test fun aWalkerInThePocketCrossesUntouched() {
    // A hero stepping onto plate i four train steps after it first warned, and on a plate a step, rides the flat pocket between
    // the first two walls (and, four steps later, the pocket between the second and third) to the end without a strike.
    for (n in listOf(4, 18)) {
      val p = TrackProgram(n)
      val s = p.span(TrackPhase.WAVE_TRAIN).start
      for (lag in listOf(TrackProgram.TRAIN_GAP, 2 * TrackProgram.TRAIN_GAP)) {
        var t = s + lag * step + 0.001f
        val end = s + (n + lag) * step
        while (t < end) {
          val plate = ((t - s) / step).toInt() - lag
          assertTrue("n $n lag $lag: struck on plate $plate at $t", p.phase(plate, t) != TrapPhase.ACTIVE)
          t += 0.005f
        }
      }
    }
  }

  @Test fun everySingleFileTrackRunsTheTrain() {
    val g = GameEngine(endgameHero(), seed = 2, trialChance = 1f)
    val tracks = listOf(world.trapsIn(Zone.PROVING_GROUND), world.trapsIn(Zone.ABBEY_CAUSEWAY)) +
      g.world.cellars.map { g.world.trapsIn(it.zone) }
    var checked = 0
    for (traps in tracks) {
      for (track in traps.filter { it.pattern == TrapPattern.SEQUENCED_TRACK }.groupBy { it.program to it.offset }.values) {
        val first: FloorTrap = track.first()
        val p = first.program!!
        val span = p.span(TrackPhase.WAVE_TRAIN)
        // Mid-train on the real plates: the movement reads Wave Train and the rows follow the program.
        val t = span.start + 6.3f * step - first.offset
        assertEquals(TrackPhase.WAVE_TRAIN, first.movementAt(t))
        for (trap in track) assertEquals(p.phase(trap.row, t + trap.offset), trap.phaseAt(t))
        checked++
      }
    }
    assertTrue("Proving Ground, both Causeway bridges and the cellars' Wing 1: $checked", checked >= 4)
  }

  // ============================================================== 2. The 3.4 s checkerboard with a 0.8 s shared window

  @Test fun theCheckerboardRunsThreePointFourWithPointEightShared() {
    assertEquals(1.7f, Traps.CHECKER_SAFE, 0f)
    assertEquals(0.8f, Traps.CHECKER_WARN, 0f)
    assertEquals(0.9f, Traps.CHECKER_UP, 0f)
    assertEquals(3.4f, Traps.CHECKER_CYCLE, 1e-5f)
    assertEquals(1.7f, Traps.CHECKER_SHIFT, 1e-5f)
    assertEquals(0.8f, Traps.CHECKER_OVERLAP, 0f)
    val g = GameEngine(endgameHero(), seed = 2, trialChance = 1f)
    val halls = listOf(world.trapsIn(Zone.PROVING_GROUND), world.trapsIn(Zone.INQUISITORS_COURT)) + g.world.cellars.map { g.world.trapsIn(it.zone) }
    for (traps in halls) {
      val plates = traps.filter { it.pattern == TrapPattern.CHECKERBOARD }
      assertTrue(plates.isNotEmpty())
      for (p in plates) assertEquals(3.4f, p.cycle, 1e-5f)
      var shared = 0f
      var run = 0f
      var best = 0f
      var t = 0.0005f
      while (t < Traps.CHECKER_CYCLE) {
        val live = plates.filter { it.harmful(t) }
        assertTrue("never both banks up at $t", live.map { it.bank }.toSet().size <= 1)
        if (live.isEmpty()) { shared += 0.001f; run += 0.001f; best = maxOf(best, run) } else run = 0f
        t += 0.001f
      }
      assertEquals("two 0.8 s windows a cycle", 1.6f, shared, 0.02f)
      assertEquals("a full 0.8 s at once", 0.8f, best, 0.02f)
    }
  }

  // ============================================================== 3. Version and docs

  @Test fun theVersionIsZeroPointFortySevenAndClaudeMdStaysLean() {
    val root = listOf(File("."), File("..")).first { File(it, "gradle.properties").exists() }
    val v = Regex("froddom.version=0\\.(\\d+)").find(File(root, "gradle.properties").readText())!!.groupValues[1].toInt()
    assertTrue(v >= 47)
    val doc = File(root, "CLAUDE.md").readText()
    assertTrue("archived in Session 54", File(root, "CHANGELOG.md").readText().contains("## Session 47"))
    assertTrue("CLAUDE.md stays under 35k characters: ${doc.length}", doc.length < 35_000)
  }
}
