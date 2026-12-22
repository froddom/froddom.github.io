package com.example.froddom

import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.QuestState
import com.example.froddom.domain.SkillSlot
import com.example.froddom.engine.Area
import com.example.froddom.engine.Bestiary
import com.example.froddom.engine.CombatEngine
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
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Session 42: every Trial gauntlet is a two-stage, 90-degree dog-leg of 18+ tiles that no single dash can skip (the Causeway's L-bend
 * bridge, the Court's two checkerboards, the Trial cellars' two wings), and dashes, leaps and blinks no longer pass over raised spikes
 * or a slamming cleaver.
 */
class Session42Test {

  private val maxDash = maxOf(GameEngine.DASH_DISTANCE, GameEngine.BLINK_DISTANCE, GameEngine.LEAP_DISTANCE, GameEngine.STEP_LUNGE_DISTANCE)

  // ============================================================== 1. The dog-leg courses

  /** The shared rules: 18+ tiles, one 90-degree bend, two legs each longer than any dash, walkable, and no sight line across the corner. */
  private fun checkCourse(name: String, w: World, course: Traps.Course, traps: List<FloorTrap>) {
    assertTrue("$name: ${course.length} tiles", course.length >= Traps.MIN_COURSE)
    assertEquals("$name has one bend", 1, course.turns.size)
    assertEquals("$name bends at a right angle", 90f, course.turns[0], 1f)
    assertTrue("$name: a ${course.shortestLeg}-tile leg vs a $maxDash-tile dash", course.shortestLeg > maxDash)
    val (a, corner, b) = course.waypoints
    for ((from, to) in listOf(a to corner, corner to b)) {
      val n = (from.dist(to) / 0.25f).toInt()
      for (k in 0..n) {
        val p = from + (to - from) * (k / n.toFloat())
        assertFalse("$name: the way is open at $p", w.isSolidTile(p.x.toInt(), p.y.toInt()))
      }
    }
    assertFalse("$name: the corner hides one end from the other", w.lineOfSight(a, b))
    // Two chained stages, each laid along its own leg.
    val stage1 = traps.filter { it.stage == 1 }
    val stage2 = traps.filter { it.stage == 2 }
    // Session 43: 2 × 2 plates, so fewer, larger pieces per stage.
    assertTrue("$name: stage 1", stage1.size >= 4)
    assertTrue("$name: stage 2", stage2.size >= 4)
    assertTrue(traps.all { it.stage == 1 || it.stage == 2 })
    for (t in stage1) assertTrue("$name: stage 1 lies on leg 1: ${t.center}", CombatEngine.distToSegment(t.center, a, corner) < 2.5f)
    // (A cleaver guarding the turn may hang just before the bend.)
    for (t in stage2) assertTrue(
      "$name: stage 2 lies on leg 2: ${t.center}",
      CombatEngine.distToSegment(t.center, corner, b) < 2.5f || (t.kind == TrapKind.CLEAVER && t.center.dist(corner) < 3.5f),
    )
  }

  @Test fun theCausewayBridgeIsATwoStageLBend() {
    val w = World()
    val traps = w.trapsIn(Zone.ABBEY_CAUSEWAY)
    checkCourse("Causeway", w, w.causewayCourse, traps)
    // Stage 1 runs east, stage 2 north: Session 43, four 2 × 2 plates each.
    for (stage in 1..2) {
      val rows = traps.filter { it.stage == stage && it.pattern == TrapPattern.SEQUENCED_TRACK }.sortedBy { it.row }
      assertEquals(Traps.BRIDGE_ROWS, rows.size)
      rows.forEach { assertEquals("two tiles across", 2f, if (stage == 1) it.height else it.width, 1e-4f) }
      val dir = rows.last().center - rows.first().center
      if (stage == 1) assertTrue("east: $dir", dir.x >= 6f && kotlin.math.abs(dir.y) < 0.01f)
      else assertTrue("north: $dir", dir.y <= -6f && kotlin.math.abs(dir.x) < 0.01f)
    }
    // The 3 × 3 stone landing at the corner: open floor, no trap on it, and the Inquisition's sentries on it.
    val landing = Area(World.CAUSEWAY_X + Traps.LANDING.left, Traps.LANDING.top, World.CAUSEWAY_X + Traps.LANDING.right, Traps.LANDING.bottom)
    assertEquals(3f, landing.right - landing.left, 0f)
    assertEquals(3f, landing.bottom - landing.top, 0f)
    for (x in landing.left.toInt() until landing.right.toInt()) for (y in landing.top.toInt() until landing.bottom.toInt()) {
      val p = Vec2(x + 0.5f, y + 0.5f)
      assertFalse(w.isSolidTile(x, y))
      assertTrue("no trap on the landing at $p", traps.none { it.covers(p) })
    }
    val sentries = w.spawns.filter { it.type == EnemyType.INQUISITION_SENTRY }
    assertTrue(sentries.size in 1..2)
    for (s in sentries) assertTrue("${s.pos} on the landing", s.pos.x in landing.left..landing.right && s.pos.y in landing.top..landing.bottom)
    // A Guillotine Cleaver guards the turn off the landing, and a second one the far end before the gatehouse yard.
    val cleavers = traps.filter { it.kind == TrapKind.CLEAVER }.sortedByDescending { it.box.top }
    assertEquals(2, cleavers.size)
    val corner = cleavers[0]
    assertTrue("the corner cleaver sits at the landing's mouth: ${corner.box}", corner.box.bottom <= landing.top + 1e-4f && corner.box.bottom > landing.top - 0.5f)
    val north = traps.filter { it.stage == 2 && it.kind == TrapKind.SPIKES }
    assertTrue("the exit cleaver is past the last north row", cleavers[1].box.bottom <= north.minOf { it.box.top } + 1e-4f)
    assertTrue("Vesper waits beyond it", w.vesperHome.y < cleavers[1].box.top)
    // The corner blade has slammed and gone to rest just before stage 2's Bank A drops flat, and stays at rest as the hero steps in.
    var t = Traps.NORTH_START - Traps.CORNER_LEAD + 0.05f
    while (t < Traps.NORTH_START + 2.2f) { assertEquals("at $t", TrapPhase.SAFE, corner.phaseAt(t)); t += 0.05f }
    // Session 45: the sequenced track's first plate is only shivering (harmless) as the hero steps in.
    assertFalse(north.single { it.row == 0 }.harmful(Traps.NORTH_START + 0.01f))
  }

  @Test fun theCourtIsTwoCheckerboardsOnADogLegWithTwinCleavers() {
    val w = World()
    val traps = w.trapsIn(Zone.INQUISITORS_COURT)
    checkCourse("Court", w, w.courtCourse, traps)
    for (stage in 1..2) {
      val squares = traps.filter { it.stage == stage && it.pattern == TrapPattern.CHECKERBOARD }
      // Session 43: a 4 × 4-tile plaza of 2 × 2 plates; Session 56: stage 2 is three plates across.
      val across = if (stage == 1) 2 else 3
      assertEquals("2 × 2 plates in stage $stage", 2 * across, squares.size)
      assertEquals(2, squares.map { it.row }.toSet().size)
      assertEquals(across, squares.map { it.col }.toSet().size)
      // Opposite phases on the two parities.
      var t = 0f
      while (t < Traps.BEAT) {
        val even = squares.filter { (it.row + it.col) % 2 == 0 }.map { it.phaseAt(t) }.toSet()
        val odd = squares.filter { (it.row + it.col) % 2 == 1 }.map { it.phaseAt(t) }.toSet()
        assertEquals(1, even.size)
        assertEquals(1, odd.size)
        assertTrue("one parity is always down at $t", (TrapPhase.SAFE in even) != (TrapPhase.SAFE in odd))
        t += 0.05f
      }
    }
    // Stage 1 is walked south (row 0 at the top), stage 2 east (row 0 at the west).
    val s1 = traps.filter { it.stage == 1 }
    assertTrue(s1.filter { it.row == 0 }.all { it.box.top == s1.minOf { s -> s.box.top } })
    val s2 = traps.filter { it.stage == 2 && it.kind == TrapKind.SPIKES }
    assertTrue(s2.filter { it.row == 0 }.all { it.box.left == s2.minOf { s -> s.box.left } })
    // Twin staggered cleavers at the corner: never slamming together.
    val twins = traps.filter { it.kind == TrapKind.CLEAVER }
    assertEquals(2, twins.size)
    assertEquals(Traps.TWIN_STAGGER, kotlin.math.abs(twins[0].offset - twins[1].offset), 1e-4f)
    var t = 0f
    while (t < Traps.BEAT * 2) {
      assertFalse("both down at $t", twins.all { it.phaseAt(t) == TrapPhase.ACTIVE })
      t += 0.02f
    }
    val (a, corner, _) = w.courtCourse.waypoints
    for (c in twins) assertTrue("${c.center} by the corner", c.center.dist(corner) < 3.5f && c.center.dist(a) > 5f)
    // Two of the Inquisitor's guards stand on stage 1.
    val guards = w.spawns.filter { w.zoneAt(it.pos) == Zone.INQUISITORS_COURT && it.type != EnemyType.INQUISITOR_VANE }
    assertEquals(2, guards.size)
    for (gd in guards) assertTrue("${gd.pos} on stage 1", s1.any { it.covers(gd.pos) })
    // The hall is clear of traps, and its arrival above stage 1.
    val l = w.lair(Lair.INQUISITORS_COURT)
    assertTrue(traps.none { it.covers(l.arrival, 0.6f) || it.covers(l.exit, 0.6f) })
    assertTrue(l.arrival.y < s1.minOf { it.box.top })
  }

  @Test fun trialCellarsAreAnLOfTwoWings() {
    val g = GameEngine(endgameHero(), seed = 2, trialChance = 1f)
    for (c in g.world.cellars) {
      assertTrue(g.world.isTrial(c))
      val traps = g.world.trapsIn(c.zone)
      checkCourse("${c.zone}", g.world, g.world.cellarCourse(c), traps)
      // Wing 1: a banked bridge of sections of 2 × 2 plates across its width; Wing 2: an alternating checkerboard and the cleaver.
      val wave = traps.filter { it.pattern == TrapPattern.SEQUENCED_TRACK }
      assertEquals(Traps.CELLAR_ROWS * 2, wave.size)
      assertTrue(wave.all { it.stage == 1 && it.width == 2f && it.height == 2f })
      assertEquals(c.wing1.right - c.wing1.left, wave.filter { it.row == 0 }.sumOf { it.width.toDouble() }.toFloat(), 1e-4f)
      val checker = traps.filter { it.pattern == TrapPattern.CHECKERBOARD }
      assertEquals(Traps.CELLAR_CHECKER_ROWS * Traps.CELLAR_CHECKER_COLS, checker.size)
      assertTrue(checker.all { it.stage == 2 })
      val blade = traps.single { it.kind == TrapKind.CLEAVER }
      assertTrue("the blade guards the vault: ${blade.box}", blade.box.right <= checker.minOf { it.box.left } && blade.box.left > c.chest.x)
      // The interior wall: solid rock between Wing 2 and the great hall below it, so the L cannot be cut across.
      for (x in c.wing2.left.toInt() until c.wing2.right.toInt()) for (y in c.wing2.bottom.toInt() until c.wing1.bottom.toInt()) {
        assertTrue("wall at ($x, $y)", g.world.isSolidTile(x, y))
      }
      // No wall brazier stands on the wings' grates.
      for (t in g.world.torches) {
        val f = g.world.brazierFeet(t)
        assertTrue("a brazier on the gauntlet at $f", listOf(c.wing1, c.corner, c.wing2).none { f.x in it.left..it.right && f.y in it.top..it.bottom })
      }
      // The vault and its Reliquary chest are behind it all.
      assertTrue(c.vault.left <= c.chest.x && c.chest.x <= c.vault.right)
    }
    // Still at least a third larger than Session 29's cellars.
    assertTrue(g.world.cellars.first().floorTiles >= 413)
  }

  @Test fun theGatehouseYardIsWhereVesperAndThePosternAre() {
    val w = World()
    assertEquals(Zone.ABBEY_CAUSEWAY, w.zoneAt(w.postern))
    assertFalse(w.isSolidTile(w.postern.x.toInt() - 1, w.postern.y.toInt()))
    assertFalse(w.isSolidTile(w.vesperHome.x.toInt(), w.vesperHome.y.toInt()))
    // The sentry has a Bestiary page and counts for the Causeway quest.
    assertTrue(Bestiary.entries.any { it.type == EnemyType.INQUISITION_SENTRY })
    assertTrue("INQUISITION_SENTRY" in com.example.froddom.domain.CausewayQuestState.CREATURES)
    assertEquals(EnemyType.HEDGE_KNIGHT, EnemyType.INQUISITION_SENTRY.art)
    assertEquals(6, EnemyType.INQUISITION_SENTRY.level)
  }

  // ============================================================== 2. Dashes over traps

  @Test fun aSweepCatchesATrapCrossedBetweenFrames() {
    val t = FloorTrap(TrapKind.SPIKES, Area(10f, 10f, 11f, 12f), 0f, 6)
    assertTrue(t.crosses(Vec2(7f, 11f), Vec2(14f, 11f)))
    assertTrue(t.crosses(Vec2(14f, 11.5f), Vec2(7f, 10.5f)))
    assertFalse(t.crosses(Vec2(7f, 13f), Vec2(14f, 13f)))
    assertFalse(t.crosses(Vec2(7f, 11f), Vec2(9.5f, 11f)))
    assertTrue(t.crosses(Vec2(10.5f, 7f), Vec2(10.5f, 15f)))
  }

  private fun onCauseway(cls: HeroClass = HeroClass.PALADIN): GameEngine {
    val g = plainEngine(endgameHero(8, cls).copy(quest = QuestState(QuestStage.COMPLETE, QuestState.REQUIRED_KILLS, true)))
    g.park()
    return g
  }

  /** A test trap on the Causeway's open landing, set so that it is [beat] s into its cycle now. */
  private fun GameEngine.trapAhead(kind: TrapKind, beat: Float): FloorTrap {
    val x = World.CAUSEWAY_X + 7.2f
    val t = FloorTrap(kind, Area(x, 19f, x + 0.8f, 21f), beat - time, 6)
    world.addTestTrap(t)
    return t
  }

  /** Dashes east from just west of [t] and runs the clock until the dash is done. */
  private fun GameEngine.dashOver(t: FloorTrap, slot: SkillSlot = SkillSlot.DASH) {
    placeHero(Vec2(t.box.left - 2.4f, t.center.y))
    update(1 / 60f, Vec2(1f, 0f), attackHeld = false) // face east
    hp = stats.maxHp.toFloat()
    assertTrue(useSkill(slot))
    repeat(20) { update(1 / 60f, Vec2.ZERO, attackHeld = false) }
    assertTrue("the hero went over it: $pos", pos.x > t.box.right + 0.5f)
  }

  @Test fun dashingOntoRaisedSpikesIsStruckAndSlowed() {
    val g = onCauseway()
    val t = g.trapAhead(TrapKind.SPIKES, Traps.SPIKE_SAFE + Traps.SPIKE_WARN + 0.1f)
    assertEquals(TrapPhase.ACTIVE, t.phaseAt(g.time))
    g.dashOver(t)
    assertTrue("struck through the dash: ${g.hp} of ${g.stats.maxHp}", g.hp < g.stats.maxHp - 1f)
    assertTrue(g.trapSlowTimer > 0f)
  }

  @Test fun dashingOverARetractedOrTremblingGrateIsSafe() {
    for (beat in listOf(0.3f, Traps.SPIKE_SAFE + 0.05f)) {
      val g = onCauseway()
      val t = g.trapAhead(TrapKind.SPIKES, beat)
      assertTrue(t.phaseAt(g.time) != TrapPhase.ACTIVE)
      g.dashOver(t)
      assertEquals("unharmed (beat $beat)", g.stats.maxHp.toFloat(), g.hp, 0.01f)
      assertEquals(0f, g.trapSlowTimer, 0f)
    }
  }

  @Test fun dashingUnderASlammingCleaverCutsAndBleeds() {
    val g = onCauseway()
    val t = g.trapAhead(TrapKind.CLEAVER, Traps.CLEAVER_REST + Traps.CLEAVER_TELEGRAPH + 0.05f)
    assertEquals(TrapPhase.ACTIVE, t.phaseAt(g.time))
    g.dashOver(t)
    assertTrue(g.hp < g.stats.maxHp - 1f)
    assertTrue(g.bleeding)
  }

  @Test fun dashingUnderARestingCleaverIsSafe() {
    val g = onCauseway()
    val t = g.trapAhead(TrapKind.CLEAVER, 0.4f)
    g.dashOver(t)
    assertEquals(g.stats.maxHp.toFloat(), g.hp, 0.01f)
    assertFalse(g.bleeding)
  }

  @Test fun aBlinkOverRaisedSpikesIsCaughtByTheSweep() {
    // The blink never sets the Warlock down on the grate: only the sweep along the way it covered can catch it.
    val g = onCauseway(HeroClass.WARLOCK)
    val t = g.trapAhead(TrapKind.SPIKES, Traps.SPIKE_SAFE + Traps.SPIKE_WARN + 0.1f)
    g.placeHero(Vec2(t.box.left - 2.4f, t.center.y))
    g.update(1 / 60f, Vec2(1f, 0f), attackHeld = false) // face east
    g.hp = g.stats.maxHp.toFloat()
    assertTrue(g.useSkill(SkillSlot.DASH))
    assertTrue("landed beyond it: ${g.pos}", g.pos.x > t.box.right + 1f)
    g.update(1 / 60f, Vec2.ZERO, attackHeld = false)
    assertTrue(g.hp < g.stats.maxHp - 1f)
    // A warp is not a sweep: a waystone or portal journey never springs traps it "passes".
    assertTrue(GameEngine.TRAP_SWEEP_MAX < 10f)
  }

  @Test fun pressingIntoTheFenKeepsTheHeroOnTheBridges() {
    // Found in the JS edition: pushOutOfBox matched `when (minOf(...))`, whose vararg FloatArray rounds to float32 there, so every
    // push fell through to "down" and a hero pressing south off the two-tile bridge sank to the bottom of the world.
    val g = onCauseway()
    for ((at, push) in listOf(
      Vec2(World.CAUSEWAY_X + 43.87f, 20.5f) to Vec2(0f, 1f), Vec2(World.CAUSEWAY_X + 43.87f, 19.5f) to Vec2(0f, -1f),
      Vec2(World.CAUSEWAY_X + 47.6f, 10f) to Vec2(-1f, 0f), Vec2(World.CAUSEWAY_X + 48.4f, 10f) to Vec2(1f, 0f),
    )) {
      g.placeHero(at)
      repeat(60) { g.hp = g.stats.maxHp.toFloat(); g.update(1 / 60f, push, attackHeld = false) }
      assertTrue("held at the edge from $at: ${g.pos}", g.pos.dist(at) < 1f)
      assertFalse(g.world.isSolidTile(g.pos.x.toInt(), g.pos.y.toInt()))
    }
    // And no source matches a float minOf/maxOf of four by equality again.
    var dir: File? = File("").absoluteFile
    while (dir != null && !File(dir, "shared").isDirectory) dir = dir.parentFile
    val sources = File(dir ?: error("no project root"), "shared/src/commonMain").walkTopDown().filter { it.extension == "kt" }
    for (f in sources) assertFalse("${f.name} matches `when (minOf(`", Regex("""when \((minOf|maxOf)\(""").containsMatchIn(f.readText()))
  }

  /** Session 53: its notes now live in the design history. */
  @Test fun theChangelogDescribesSession42() {
    var dir: File? = File("").absoluteFile
    while (dir != null && !File(dir, "CLAUDE.md").isFile) dir = dir.parentFile
    val md = File(dir ?: error("no project root"), "CHANGELOG.md").readText()
    assertTrue(md.contains("## Session 42: dog-leg gauntlets"))
  }
}
