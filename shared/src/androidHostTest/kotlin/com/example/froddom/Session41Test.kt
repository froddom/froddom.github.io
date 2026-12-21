package com.example.froddom

import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.QuestState
import com.example.froddom.engine.Area
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.FloorTrap
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Lair
import com.example.froddom.engine.TrapKind
import com.example.froddom.engine.TrapPattern
import com.example.froddom.engine.TrapPhase
import com.example.froddom.engine.Traps
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import com.example.froddom.ui.CLEAVER_RAISED
import com.example.froddom.ui.CLEAVER_REST_HEIGHT
import com.example.froddom.ui.HazardArt
import com.example.froddom.ui.SpriteId
import com.example.froddom.ui.SpriteManifest
import com.example.froddom.ui.cleaverHeight
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Session 41: the hand-inked Trial traps (raw_sprites/trial_traps.png), the two Labyrinth patterns (the travelling-wave bridge and the
 * alternating checkerboard plaza) and the Giant Guillotine Cleaver with its movement Bleed.
 */
class Session41Test {

  // ============================================================== 1. Sprites

  @Test fun theFourTrapSpritesAreSlicedAndMapped() {
    val drawable = projectFile("shared/src/commonMain/composeResources/drawable")
    val grates = listOf(SpriteId.TRAP_SPIKES_RETRACTED, SpriteId.TRAP_SPIKES_WARN, SpriteId.TRAP_SPIKES_EXTENDED)
    val all = grates + SpriteId.TRAP_CLEAVER
    assertEquals(
      listOf("sprite_trap_spikes_retracted", "sprite_trap_spikes_warn", "sprite_trap_spikes_extended", "sprite_trap_cleaver"),
      all.map { it.base },
    )
    for (id in all) {
      assertTrue(id.single)
      val meta = SpriteManifest.frames[id.base] ?: error("$id is not in the manifest")
      assertEquals("$id is 160 px at most", 160, maxOf(meta.width, meta.height))
      assertTrue("$id ships as WebP", File(drawable, "${id.base}.webp").isFile)
    }
    // The three grate states share one square frame and a mid-plate anchor, so a phase swap never jumps.
    val metas = grates.map { SpriteManifest.frames.getValue(it.base) }
    for (m in metas) {
      assertEquals(metas[0].width, m.width)
      assertEquals(metas[0].height, m.height)
      assertEquals(m.width / 2f, m.anchorX, 1f)
      assertEquals(m.height / 2f, m.anchorY, 1f)
    }
    // The blade's feet are its lower edge.
    val blade = SpriteManifest.frames.getValue(SpriteId.TRAP_CLEAVER.base)
    assertTrue("feet on the blade's edge: ${blade.anchorY} of ${blade.height}", blade.anchorY > blade.height * 0.8f)
    // Each phase wears its state.
    assertEquals(SpriteId.TRAP_SPIKES_RETRACTED, HazardArt.spikes(TrapPhase.SAFE))
    assertEquals(SpriteId.TRAP_SPIKES_WARN, HazardArt.spikes(TrapPhase.WARNING))
    assertEquals(SpriteId.TRAP_SPIKES_EXTENDED, HazardArt.spikes(TrapPhase.ACTIVE))
    assertEquals(SpriteId.TRAP_CLEAVER, HazardArt.of(TrapKind.CLEAVER))
    assertTrue(projectFile("raw_sprites/trial_traps.png").isFile)
    assertTrue(projectFile("tools/slice_sprites.py").readText().contains("\"trial_traps\""))
  }

  // ============================================================== 2. Pattern A: the travelling-wave bridge

  private fun safeRows(rows: List<FloorTrap>, time: Float) = rows.filter { it.phaseAt(time) == TrapPhase.SAFE }.map { it.row }

  @Test fun theCausewayBridgeIsATwoTileTravellingWaveTrack() {
    val w = World()
    val traps = w.trapsIn(Zone.ABBEY_CAUSEWAY)
    // Session 42: stage 1, the east bridge (stage 2 climbs north from the corner landing: see Session42Test).
    val rows = traps.filter { it.pattern == TrapPattern.TRAVELING_WAVE && it.stage == 1 }.sortedBy { it.row }
    assertEquals(Traps.BRIDGE_ROWS, rows.size)
    assertTrue(rows.size in 6..8)
    for ((i, r) in rows.withIndex()) {
      assertEquals(i, r.row)
      assertEquals("two tiles wide", 2f, r.height, 1e-4f)
      if (i > 0) assertTrue("rows run east, in order", r.box.left >= rows[i - 1].box.right - 1e-4f)
    }
    // The bridge itself is two tiles wide: fen water above and below the track.
    val x = (rows[3].center.x).toInt()
    assertTrue(w.isSolidTile(x, Traps.BRIDGE_TOP.toInt() - 1))
    assertFalse(w.isSolidTile(x, Traps.BRIDGE_TOP.toInt()))
    assertFalse(w.isSolidTile(x, Traps.BRIDGE_BOTTOM.toInt() - 1))
    assertTrue(w.isSolidTile(x, Traps.BRIDGE_BOTTOM.toInt()))
    // A Guillotine Cleaver guards the far exit, past the last row of stage 2.
    val north = traps.filter { it.pattern == TrapPattern.TRAVELING_WAVE && it.stage == 2 }.sortedBy { it.row }
    val exit = traps.filter { it.kind == TrapKind.CLEAVER }.minBy { it.box.top }
    assertTrue(exit.box.bottom <= north.last().box.top)
  }

  @Test fun theWaveRipplesRowByRowWithATwoRowSafePocket() {
    val rows = World().trapsIn(Zone.ABBEY_CAUSEWAY).filter { it.pattern == TrapPattern.TRAVELING_WAVE && it.stage == 1 }.sortedBy { it.row }
    assertEquals(Traps.BEAT, rows[0].cycle, 1e-4f)
    // Each row's safe window opens exactly one row-delay after the row before it.
    for (i in 1 until rows.size) {
      val opens = Traps.waveOpens(i)
      assertEquals(TrapPhase.SAFE, rows[i].phaseAt(opens + 0.01f))
      assertFalse("row $i is not yet safe just before", rows[i].phaseAt(opens - 0.01f) == TrapPhase.SAFE)
      assertEquals(TrapPhase.SAFE, rows[i - 1].phaseAt(opens + 0.01f))
    }
    // While the pocket is on the track it is exactly two consecutive rows, and it moves one row forward every half second.
    var t = Traps.WAVE_ROW_DELAY + 0.05f
    while (t < Traps.waveOpens(rows.size - 1) + Traps.WAVE_ROW_DELAY) {
      val safe = safeRows(rows, t)
      assertEquals("at $t: $safe", Traps.WAVE_POCKET_ROWS, safe.size)
      assertEquals("consecutive at $t", safe[0] + 1, safe[1])
      assertEquals("the pocket's rear row at $t", (t / Traps.WAVE_ROW_DELAY).toInt() - 1, safe[0])
      t += 0.1f
    }
    // Ahead of the pocket the spikes are up; behind it the row trembles first.
    val mid = Traps.waveOpens(3) + 0.6f // row 3 opened 0.6 s ago, row 4 0.1 s ago
    assertEquals(listOf(3, 4), safeRows(rows, mid))
    assertEquals(TrapPhase.WARNING, rows[2].phaseAt(mid))
    assertEquals(TrapPhase.ACTIVE, rows[5].phaseAt(mid))
    assertEquals(TrapPhase.ACTIVE, rows[6].phaseAt(mid))
    // The cleaver at the end of stage 2 is at rest from the moment that wave's pocket reaches its last row, and slams before the next.
    val cleaver = World().trapsIn(Zone.ABBEY_CAUSEWAY).filter { it.kind == TrapKind.CLEAVER }.minBy { it.box.top }
    val last = Traps.waveOpens(rows.size - 1, Traps.NORTH_START)
    var s = last
    while (s < last + Traps.WAVE_SAFE + 0.6f) {
      assertEquals("the blade rests while the pocket leaves the bridge ($s)", TrapPhase.SAFE, cleaver.phaseAt(s))
      s += 0.05f
    }
    assertEquals(TrapPhase.ACTIVE, cleaver.phaseAt(last - 0.1f))
  }

  // ============================================================== 3. Pattern B: the alternating checkerboard

  @Test fun theCourtPlazaIsAnAlternatingCheckerboardWithGuardsAndACleaver() {
    val w = World()
    val traps = w.trapsIn(Zone.INQUISITORS_COURT)
    // Session 42: stage 2's plaza (stage 1's and the twin cleavers: see Session42Test).
    val squares = traps.filter { it.pattern == TrapPattern.CHECKERBOARD && it.stage == 2 }
    assertEquals(16, squares.size) // 4 × 4
    assertEquals(2, traps.count { it.kind == TrapKind.CLEAVER })
    val even = squares.filter { (it.row + it.col) % 2 == 0 }
    val odd = squares.filter { (it.row + it.col) % 2 == 1 }
    assertEquals(8, even.size)
    assertEquals(8, odd.size)
    var t = 0f
    while (t < Traps.BEAT * 2) {
      // Every square of a parity keeps one beat, and the two parities are on opposite timers: one is always safe.
      assertEquals(1, even.map { it.phaseAt(t) }.distinct().size)
      assertEquals(1, odd.map { it.phaseAt(t) }.distinct().size)
      val e = even[0].phaseAt(t)
      val o = odd[0].phaseAt(t)
      assertTrue("at $t: even $e, odd $o", (e == TrapPhase.SAFE) != (o == TrapPhase.SAFE))
      // The moment a square trembles, its orthogonal neighbours have just gone safe: step onto one.
      if (e == TrapPhase.WARNING) assertEquals(TrapPhase.SAFE, o)
      if (o == TrapPhase.WARNING) assertEquals(TrapPhase.SAFE, e)
      t += 0.05f
    }
    assertEquals(Traps.CHECKER_SHIFT, Traps.BEAT / 2f, 1e-4f)
    // Orthogonal neighbours are always of the other parity.
    for (a in squares) for (b in squares) {
      if (kotlin.math.abs(a.row - b.row) + kotlin.math.abs(a.col - b.col) == 1) assertTrue((a.row + a.col) % 2 != (b.row + b.col) % 2)
    }
    // The Inquisitor's guards stand on a plaza (Session 42: two of them, on stage 1's).
    val guards = w.spawns.takeLast(2)
    assertEquals(listOf(EnemyType.HEDGE_KNIGHT, EnemyType.OWL_MAGUS), guards.map { it.type })
    val all = traps.filter { it.pattern == TrapPattern.CHECKERBOARD }
    for (gd in guards) {
      assertEquals(Zone.INQUISITORS_COURT, w.zoneAt(gd.pos))
      assertTrue("on a plaza: ${gd.pos}", all.any { it.covers(gd.pos) })
    }
    // The plaza is the way to Vane: arrival and the arena are on either side of it.
    val l = w.lair(Lair.INQUISITORS_COURT)
    assertTrue(squares.none { it.covers(l.arrival, 0.4f) })
  }

  @Test fun trialCellarsLayBothPatterns() {
    // Session 42: every Trial lays the L: Wing 1's travelling wave, then Wing 2's checkerboard and the cleaver before the vault.
    val g = GameEngine(endgameHero(), seed = 5, trialChance = 1f)
    val c = g.world.cellars.first()
    repeat(3) {
      g.world.setTrial(c, false)
      g.world.setTrial(c, true)
      val traps = g.world.trapsIn(c.zone)
      assertEquals(1, traps.count { it.kind == TrapKind.CLEAVER })
      assertEquals(setOf(TrapPattern.TRAVELING_WAVE, TrapPattern.CHECKERBOARD), traps.mapNotNull { it.pattern }.toSet())
      assertTrue("no fire strips any more", traps.none { it.kind == TrapKind.FIRE_JET })
    }
    assertTrue(g.world.trapsIn(Zone.SHATTERED_RIFT).isEmpty())
  }

  // ============================================================== 4. The Guillotine Cleaver and its Bleed

  private fun onCauseway(): GameEngine {
    val g = plainEngine(endgameHero(8).copy(quest = QuestState(QuestStage.COMPLETE, QuestState.REQUIRED_KILLS, true)))
    g.park()
    return g
  }

  private fun GameEngine.waitFor(t: FloorTrap, phase: TrapPhase) {
    var n = 0
    while (t.phaseAt(time) != phase && n++ < 60 * 8) { hp = stats.maxHp.toFloat(); update(1 / 60f, Vec2.ZERO, attackHeld = false) }
    assertEquals(phase, t.phaseAt(time))
  }

  @Test fun theCleaverTelegraphsThenSlamsForSharpDamageAndABleed() {
    assertEquals(0.75f, Traps.CLEAVER_TELEGRAPH, 0f)
    assertEquals(0.6f, Traps.CLEAVER_IMPACT, 0f)
    assertEquals(3.0f, Traps.BLEED_SECONDS, 0f)
    val g = onCauseway()
    val t = g.world.trapsIn(Zone.ABBEY_CAUSEWAY).filter { it.kind == TrapKind.CLEAVER }.minBy { it.box.top }
    assertEquals(Traps.BEAT, t.cycle, 1e-4f)
    // Drawn: hanging at rest, winched up through the telegraph, down on the slot on impact.
    assertEquals(CLEAVER_REST_HEIGHT, cleaverHeight(t, -t.offset + 1.5f), 1e-3f)
    val warnStart = -t.offset + Traps.CLEAVER_REST
    assertTrue(cleaverHeight(t, warnStart + 0.7f) > CLEAVER_REST_HEIGHT + 0.5f)
    assertTrue(cleaverHeight(t, warnStart + 0.7f) <= CLEAVER_RAISED)
    assertEquals(0f, cleaverHeight(t, warnStart + Traps.CLEAVER_TELEGRAPH + 0.2f), 1e-3f)

    g.placeHero(t.center + Vec2(3f, 0f))
    g.waitFor(t, TrapPhase.SAFE)
    g.waitFor(t, TrapPhase.WARNING)
    g.placeHero(t.center)
    val full = g.stats.maxHp.toFloat()
    g.hp = full
    // The telegraph is harmless.
    while (t.phaseAt(g.time + 1 / 60f) == TrapPhase.WARNING) g.update(1 / 60f, Vec2.ZERO, attackHeld = false)
    assertEquals(full, g.hp, 0.01f)
    assertFalse(g.bleeding)
    // The slam: one sharp cut and a 3 s Bleed.
    repeat(6) { g.update(1 / 60f, Vec2.ZERO, attackHeld = false) }
    val cut = full - g.hp
    assertTrue("cut: $cut", cut > 0f)
    assertTrue(g.bleeding)
    assertEquals(Traps.BLEED_SECONDS, g.bleedTimer, 0.15f)
    assertTrue(g.bleedPerSecond > 0f)
    // Once per slam.
    repeat(20) { g.update(1 / 60f, Vec2.ZERO, attackHeld = false) }
    assertEquals(full - cut, g.hp, 0.5f)

    // Standing still, the wound does not bleed.
    g.placeHero(t.center + Vec2(1.6f, 0f))
    val still = g.hp
    repeat(30) { g.update(1 / 60f, Vec2.ZERO, attackHeld = false) }
    assertEquals(still, g.hp, 0.01f)
    // Moving, it does: about its rate per second of movement.
    val moving = g.hp
    val rate = g.bleedPerSecond
    repeat(30) { g.update(1 / 60f, Vec2(1f, 0f), attackHeld = false) }
    // (The last quarter-second's share is taken on the next tick, standing or not.)
    repeat(18) { g.update(1 / 60f, Vec2.ZERO, attackHeld = false) }
    val lost = moving - g.hp
    assertEquals("half a second of running bleeds about half its rate: $lost vs $rate", rate * 0.5f, lost, rate * 0.12f)

    // A sip of the Healing Flask stanches it at once.
    assertTrue(g.drinkFlask())
    assertFalse(g.bleeding)
    val healed = g.hp
    repeat(30) { g.update(1 / 60f, Vec2(-1f, 0f), attackHeld = false) }
    assertTrue("no more bleeding: ${g.hp} vs $healed", g.hp >= healed - 0.01f)
  }

  @Test fun aFullHealthHeroMayStillDrinkToStanchABleed() {
    val g = onCauseway()
    val t = g.world.trapsIn(Zone.ABBEY_CAUSEWAY).filter { it.kind == TrapKind.CLEAVER }.minBy { it.box.top }
    g.placeHero(t.center + Vec2(3f, 0f))
    g.waitFor(t, TrapPhase.WARNING)
    g.placeHero(t.center)
    while (t.phaseAt(g.time) != TrapPhase.ACTIVE) g.update(1 / 60f, Vec2.ZERO, attackHeld = false)
    g.update(1 / 60f, Vec2.ZERO, attackHeld = false)
    assertTrue(g.bleeding)
    g.hp = g.stats.maxHp.toFloat()
    assertTrue(g.drinkFlask())
    assertFalse(g.bleeding)
    // Without a Bleed, a full-health hero still keeps the charge.
    assertFalse(g.drinkFlask())
  }

  @Test fun theBleedScalesWithTheTrapsLevel() {
    assertTrue(Traps.bleedPerSecond(21) > Traps.bleedPerSecond(6))
    assertTrue(Traps.hit(TrapKind.CLEAVER, 6) > Traps.hit(TrapKind.SPIKES, 6))
    val slot = FloorTrap(TrapKind.CLEAVER, Area(0f, 0f, 1f, 2f), 0f, 6)
    assertEquals(TrapPhase.SAFE, slot.phaseAt(Traps.CLEAVER_REST - 0.01f))
    assertEquals(TrapPhase.WARNING, slot.phaseAt(Traps.CLEAVER_REST + 0.01f))
    assertEquals(TrapPhase.ACTIVE, slot.phaseAt(Traps.CLEAVER_REST + Traps.CLEAVER_TELEGRAPH + 0.01f))
    assertEquals(TrapPhase.SAFE, slot.phaseAt(Traps.BEAT + 0.01f))
  }

  private fun projectFile(path: String): File {
    var dir: File? = File("").absoluteFile
    while (dir != null && !File(dir, "raw_sprites").isDirectory) dir = dir.parentFile
    return File(dir ?: error("no project root"), path)
  }
}
