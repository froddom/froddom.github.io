package com.example.froddom

import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.TrackPhase
import com.example.froddom.engine.TrackProgram
import com.example.froddom.engine.TrapPattern
import com.example.froddom.engine.TrapPhase
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import java.io.File
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Session 48: real-device playtesting of v0.47: behind the Wave Train's third wall the track sat idle and open until that wall left the
 * far end. Now each plate rolls straight back into phase 1 (Alternating, Bank A / Bank B) as the last wall passes: at least 0.8 s flat,
 * then its bank's slots, so the board behind the wall never lies open.
 */
class Session48Test {

  private val step = TrackProgram.TRAIN_STEP
  private val sizes = listOf(4, 5, 9, 18)

  /** The last wall's strike on plate [i] (the train's third strike there). */
  private fun lastWall(p: TrackProgram, i: Int): TrackProgram.Window {
    val s = p.span(TrackPhase.WAVE_TRAIN).start
    return p.windows[i].filter { it.warn >= s - 1e-4f }[TrackProgram.TRAIN_WAVES - 1]
  }

  @Test fun theHandoffConstants() {
    assertEquals(0.8f, TrackProgram.HANDOFF_SAFE, 0f)
    assertEquals(4.8f, TrackProgram.ALT_CYCLE, 1e-5f)
    assertEquals(TrackProgram.WARN + TrackProgram.UP, TrackProgram.ALT_HALF, 1e-5f)
  }

  @Test fun eachPlateRejoinsItsBankAfterASafeWindow() {
    for (n in sizes) {
      val p = TrackProgram(n)
      for (i in 0 until n) {
        val wall = lastWall(p, i)
        assertEquals("plate $i of $n hands off when its last wall retracts", wall.end, p.handoffAt(i), 1e-4f)
        val after = p.windows[i].filter { it.warn > wall.end }
        val rejoin = after.firstOrNull()?.warn ?: (p.windows[i].first().warn + p.period)
        assertEquals(rejoin, p.rejoinAt(i), 1e-4f)
        assertTrue("n $n plate $i: ≥ 0.8 s flat before Alternating (${rejoin - wall.end})", rejoin - wall.end >= TrackProgram.HANDOFF_SAFE - 1e-4f)
        assertTrue("n $n plate $i: rejoins within a cycle of its safe window", rejoin - wall.end <= TrackProgram.HANDOFF_SAFE + TrackProgram.ALT_CYCLE + 1e-4f)
        for (w in after) {
          // On the next period's phase-1 grid: Bank A at 0, Bank B half a cycle later, every ALT_CYCLE s; full Alternating strikes.
          val k = (w.warn - p.period - (i % 2) * TrackProgram.ALT_HALF) / TrackProgram.ALT_CYCLE
          assertEquals("n $n plate $i on its bank's grid", k.roundToInt().toFloat(), k, 1e-3f)
          assertEquals(TrackProgram.WARN, w.up - w.warn, 1e-4f)
          assertEquals(TrackProgram.UP, w.end - w.up, 1e-4f)
          assertTrue("no strike crosses the period's end", w.end <= p.period + 1e-4f)
        }
      }
      // Plate 0 rejoins exactly 0.8 s after its last wall: the board behind the train is never flat longer than that.
      assertEquals(p.handoffAt(0) + TrackProgram.HANDOFF_SAFE, p.rejoinAt(0), 1e-4f)
    }
  }

  @Test fun platesTwoBehindTheLastWallAreAlreadyAlternatingWhileItAdvances() {
    val n = 18
    val p = TrackProgram(n)
    val lastWallLeaves = p.handoffAt(n - 1)
    var samples = 0
    var spikedBehind = 0
    var t = p.span(TrackPhase.WAVE_TRAIN).start + 0.003f
    while (t < lastWallLeaves) {
      // The last wall's trailing edge: the lowest plate its strike holds up right now.
      val tailPlate = (0 until n).firstOrNull { val w = lastWall(p, it); t >= w.up && t < w.end }
      if (tailPlate != null && tailPlate < n - 1) {
        for (i in 0..tailPlate - 2) {
          assertEquals("t $t: plate $i, two behind the tail $tailPlate", TrackPhase.ALTERNATING, p.movementAt(i, t))
          samples++
        }
        for (i in tailPlate until n) assertEquals("t $t: plate $i still in the train", TrackPhase.WAVE_TRAIN, p.movementAt(i, t))
        // Alternating behind the wall: one bank at a time, never two neighbours up.
        val live = (0..tailPlate - 2).filter { p.phase(it, t) == TrapPhase.ACTIVE }
        assertTrue("t $t one bank behind: $live", live.map { it % 2 }.toSet().size <= 1)
        if (live.isNotEmpty()) spikedBehind++
      }
      t += 0.01f
    }
    assertTrue(samples > 100)
    assertTrue("plates behind the wall spike while it is still on the track", spikedBehind > 50)
    // Every plate with a cycle to spare rejoins before the last wall leaves the far end.
    for (i in 0 until n) if (p.handoffAt(i) + TrackProgram.HANDOFF_SAFE + TrackProgram.ALT_CYCLE <= lastWallLeaves) {
      assertTrue("plate $i is running Alternating before the train ends", p.rejoinAt(i) < lastWallLeaves)
    }
  }

  @Test fun theBoardBehindTheLastWallNeverLiesOpen() {
    for (n in sizes) {
      val p = TrackProgram(n)
      var open = 0f
      var worst = 0f
      var t = p.handoffAt(0) + 0.0005f
      while (t < p.period) {
        val behind = (0 until n).filter { p.handoffAt(it) <= t }
        if (behind.all { p.phase(it, t) == TrapPhase.SAFE }) { open += 0.001f; worst = maxOf(worst, open) } else open = 0f
        t += 0.001f
      }
      assertTrue("n $n: open behind the wall for $worst s", worst <= TrackProgram.HANDOFF_SAFE + 0.005f)
      // And phase 1 still opens the next period on time: Bank A warns at 0 on every even plate, Bank B half a cycle later.
      for (i in 0 until n) assertEquals(TrackPhase.ALTERNATING, p.movementAt(i, p.period + 0.01f))
      for (i in 0 until n step 2) assertEquals(TrapPhase.WARNING, p.phase(i, p.period + 0.01f))
    }
  }

  @Test fun aWalkerBehindTheLastWallIsNeverSpikedByTheHandoff() {
    // Riding the pocket right behind the third wall, a plate every train step, a hero crosses all 18 plates untouched.
    for (n in sizes) {
      val p = TrackProgram(n)
      val s = p.span(TrackPhase.WAVE_TRAIN).start
      val lag = TrackProgram.TRAIN_WAVES * TrackProgram.TRAIN_GAP
      var t = s + lag * step + 0.001f
      while (t < s + (n + lag) * step) {
        val plate = ((t - s) / step).toInt() - lag
        assertTrue("n $n: struck on plate $plate at $t", p.phase(plate, t) != TrapPhase.ACTIVE)
        t += 0.005f
      }
    }
  }

  @Test fun everySingleFileTrackRollsBackIntoAlternating() {
    val world = World()
    val g = GameEngine(endgameHero(), seed = 2, trialChance = 1f)
    val tracks = listOf(world.trapsIn(Zone.PROVING_GROUND), world.trapsIn(Zone.ABBEY_CAUSEWAY)) + g.world.cellars.map { g.world.trapsIn(it.zone) }
    var checked = 0
    for (traps in tracks) {
      for (track in traps.filter { it.pattern == TrapPattern.SEQUENCED_TRACK }.groupBy { it.program to it.offset }.values) {
        val p = track.first().program!!
        if (p.plates < 4) continue
        val first = track.first { it.row == 0 }
        val t = p.handoffAt(0) + 0.1f - first.offset
        assertEquals(TrackPhase.WAVE_TRAIN, first.movementAt(t))
        assertEquals(TrackPhase.ALTERNATING, first.plateMovementAt(t))
        assertEquals(TrackPhase.WAVE_TRAIN, track.first { it.row == p.plates - 1 }.plateMovementAt(t))
        checked++
      }
    }
    assertTrue("Proving Ground, both Causeway bridges and the cellars' Wing 1: $checked", checked >= 4)
  }

  @Test fun theVersionIsZeroPointFortyEightAndClaudeMdStaysLean() {
    val root = listOf(File("."), File("..")).first { File(it, "gradle.properties").exists() }
    val v = Regex("froddom.version=0\\.(\\d+)").find(File(root, "gradle.properties").readText())!!.groupValues[1].toInt()
    assertTrue(v >= 48)
    val doc = File(root, "CLAUDE.md").readText()
    assertTrue("archived in Session 54", File(root, "CHANGELOG.md").readText().contains("## Session 48"))
    assertTrue("CLAUDE.md stays under 35k characters: ${doc.length}", doc.length < 35_000)
  }
}
