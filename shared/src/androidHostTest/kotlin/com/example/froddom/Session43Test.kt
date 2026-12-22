package com.example.froddom

import com.example.froddom.domain.DevPreset
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.engine.Lair
import com.example.froddom.engine.Area
import com.example.froddom.domain.Progression
import com.example.froddom.domain.Slot
import com.example.froddom.domain.Waystone
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.FloorTrap
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.ProvingGround
import com.example.froddom.engine.StatusKind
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Session 43: the heavy mechanical 5.2 s plate cycle (2.6 s flat, 1.2 s warning, 1.4 s exposed) on Bank A / Bank B 2 × 2 plates, the
 * shared 1.2 s safe windows, the bare-blade cleaver, the hidden TESTING43 Paladin and the Trap Proving Ground, and status pips.
 */
class Session43Test {

  private fun spikePlates(w: World, zone: Zone) = w.trapsIn(zone).filter { it.kind == TrapKind.SPIKES }

  // ============================================================== 1. The 5.2 s mechanical cycle

  @Test fun theCycleIsTwoPointSixFlatOnePointTwoWarningOnePointFourExposed() {
    assertEquals(2.6f, Traps.SPIKE_SAFE, 0f)
    assertEquals(1.2f, Traps.SPIKE_WARN, 0f)
    assertEquals(1.4f, Traps.SPIKE_UP, 0f)
    assertEquals(5.2f, Traps.BEAT, 1e-5f)
    assertEquals(Traps.BEAT, Traps.SPIKE_SAFE + Traps.SPIKE_WARN + Traps.SPIKE_UP, 1e-5f)
    assertEquals(2.6f, Traps.BANK_SHIFT, 1e-5f)
    val p = FloorTrap(TrapKind.SPIKES, Area(0f, 0f, 2f, 2f), 0f, 10)
    for ((t, phase) in listOf(0.01f to TrapPhase.SAFE, 2.59f to TrapPhase.SAFE, 2.61f to TrapPhase.WARNING, 3.79f to TrapPhase.WARNING,
      3.81f to TrapPhase.ACTIVE, 5.19f to TrapPhase.ACTIVE, 5.21f to TrapPhase.SAFE)) assertEquals("at $t", phase, p.phaseAt(t))
    // Every banked plate runs this one cycle (Session 45: checkerboards run 4.4 s and the sequenced tracks their own program).
    val w = World()
    for (z in listOf(Zone.ABBEY_CAUSEWAY, Zone.INQUISITORS_COURT, Zone.PROVING_GROUND)) for (t in spikePlates(w, z)) {
      val cycle = when (t.pattern) {
        TrapPattern.CHECKERBOARD -> Traps.CHECKER_CYCLE
        TrapPattern.SEQUENCED_TRACK -> t.program!!.period
        else -> Traps.BEAT
      }
      assertEquals(cycle, t.cycle, 1e-4f)
      assertTrue("$z plate in a bank", t.bank == 0 || t.bank == 1)
    }
  }

  @Test fun banksOverlapSafeForOnePointTwoSecondsTwiceACycleAndAreNeverExposedTogether() {
    val a = Traps.plate(Area(0f, 0f, 2f, 2f), 10, 0, 0f, TrapPattern.BANKED_BRIDGE, 0, 0, 1)
    val b = Traps.plate(Area(2f, 0f, 4f, 2f), 10, 1, 0f, TrapPattern.BANKED_BRIDGE, 1, 0, 1)
    var both = 0f
    var bothRun = 0f
    var longest = 0f
    val dt = 0.001f
    var t = 0f
    while (t < Traps.BEAT) {
      assertFalse("both exposed at $t", a.harmful(t) && b.harmful(t))
      if (!a.harmful(t) && !b.harmful(t)) { both += dt; bothRun += dt; longest = maxOf(longest, bothRun) } else bothRun = 0f
      t += dt
    }
    assertEquals("two shared 1.2 s windows", 2 * Traps.SAFE_OVERLAP, both, 0.02f)
    assertEquals(Traps.SAFE_OVERLAP, longest, 0.02f)
    assertEquals(1.2f, Traps.SAFE_OVERLAP, 0f)
    // When Bank A drops flat, Bank B is in its warning and both stand safe for 1.2 s.
    val opens = Traps.bankOpens(0)
    assertEquals(TrapPhase.SAFE, a.phaseAt(opens + 0.05f))
    assertEquals(TrapPhase.WARNING, b.phaseAt(opens + 0.05f))
    assertEquals(TrapPhase.WARNING, b.phaseAt(opens + 1.15f))
    assertEquals(TrapPhase.ACTIVE, b.phaseAt(opens + 1.25f))
  }

  // ============================================================== 2. 2 × 2 plates everywhere

  @Test fun everySpikePlateIsTwoByTwo() {
    val w = World()
    val g = GameEngine(endgameHero(), seed = 4, trialChance = 1f)
    val zones = listOf(w to Zone.ABBEY_CAUSEWAY, w to Zone.INQUISITORS_COURT, w to Zone.PROVING_GROUND) +
      g.world.cellars.map { g.world to it.zone }
    for ((world, z) in zones) {
      val plates = spikePlates(world, z)
      assertTrue("$z has plates", plates.isNotEmpty())
      for (t in plates) {
        assertEquals("$z plate ${t.box}", Traps.PLATE, t.width, 1e-4f)
        assertEquals("$z plate ${t.box}", Traps.PLATE, t.height, 1e-4f)
      }
      // No two plates overlap.
      for (i in plates.indices) for (j in i + 1 until plates.size) {
        val p = plates[i].box
        val q = plates[j].box
        assertFalse("$z overlap $p / $q", p.left < q.right - 1e-3f && q.left < p.right - 1e-3f && p.top < q.bottom - 1e-3f && q.top < p.bottom - 1e-3f)
      }
    }
    assertEquals(2f, Traps.PLATE, 0f)
    // Session 49: one rolling wave came back, on the Sunken Mycelium's catwalks only.
    val waves = World(7).let { w -> Zone.entries.filter { z -> w.trapsIn(z).any { it.pattern == TrapPattern.ROLLING_WAVE } } }
    assertEquals(listOf(Zone.SUNKEN_MYCELIUM), waves)
  }

  @Test fun theCleaverTelegraphsForOnePointTwoAndSlamsForPointSeven() {
    assertEquals(1.2f, Traps.CLEAVER_TELEGRAPH, 0f)
    assertEquals(0.7f, Traps.CLEAVER_IMPACT, 0f)
    assertEquals(Traps.BEAT, Traps.CLEAVER_REST + Traps.CLEAVER_TELEGRAPH + Traps.CLEAVER_IMPACT, 1e-4f)
    val c = Traps.cleaver(Area(0f, 0f, 2f, 0.8f), 10, 0f)
    assertEquals(TrapPhase.SAFE, c.phaseAt(Traps.CLEAVER_REST - 0.05f))
    assertEquals(TrapPhase.WARNING, c.phaseAt(Traps.CLEAVER_REST + 1.15f))
    assertEquals(TrapPhase.ACTIVE, c.phaseAt(Traps.CLEAVER_REST + 1.25f))
  }

  @Test fun theCleaverSpriteIsTheBareBlade() {
    // tools/slice_sprites.py crops the top 28% (the chains) off: the frame is now much wider than tall.
    val f = com.example.froddom.ui.SpriteManifest.frames["sprite_trap_cleaver"]
    assertNotNull(f)
    assertTrue("${f!!.width} × ${f.height}", f.height < f.width * 0.8f)
    val slicer = File(projectRoot(), "tools/slice_sprites.py").readText()
    assertTrue(slicer.contains("crop_top=0.28"))
  }

  // ============================================================== 3. The TESTING43 Paladin and the Proving Ground

  @Test fun theTesting43CatStartsAtItsPresetLevelWithMovementGearAndTheProvingGround() {
    for (name in listOf("TESTING43", "testing43", "  Testing43 ")) {
      val h = DevPreset.newHero(HeroProfile.create(name, HeroClass.PALADIN))
      assertTrue("$name is the tester", h.provingGround)
      assertEquals(DevPreset.LEVEL, h.level)
      val boots = h.equipment[Slot.BOOTS]!!
      val chest = h.equipment[Slot.CHEST]!!
      assertEquals(DevPreset.BOOTS, boots.name)
      assertEquals(DevPreset.CLOAK, chest.name)
      assertTrue(boots.stats.moveSpeedPct > 0 && chest.stats.moveSpeedPct > 0)
      assertTrue("weapon, shield, helm, amulet and ring too", h.equipment.items.size >= 7)
      for (item in h.equipment.items.values) assertTrue("${item.name} wearable", item.requiredLevel <= h.level)
      // Its passive points are spent along legal links, none left over.
      var taken = h.copy(passives = emptySet(), passiveRanks = emptyMap())
      for (id in DevPreset.PASSIVES) { val next = taken.allocate(id); assertTrue("$id is reachable", next != null); taken = next!! }
      assertEquals(h.passives to h.passiveRanks, taken.passives to taken.passiveRanks)
      assertEquals(0, h.unspentPoints)
      // Every waystone, Vane's Court open.
      for (w in Waystone.entries) assertTrue("$w", Waystone.attuned(h, w))
      val g = GameEngine(h, seed = 3)
      assertTrue(g.lairOpen(Lair.INQUISITORS_COURT))
      assertNull(g.provingBlocker())
    }
  }

  @Test fun ordinaryHeroesHaveNoProvingGround() {
    val others = listOf(
      // Session 44: TESTING43 of any class is the tester now (Session44Test); these are not.
      HeroProfile.create("TESTING 43", HeroClass.WARLOCK),
      HeroProfile.create("Testing430", HeroClass.WEASEL_SKIRMISHER),
      HeroProfile.create("Testing42", HeroClass.PALADIN),
      HeroProfile.create("Marmalade", HeroClass.PALADIN),
    )
    for (p in others) {
      assertFalse("$p", DevPreset.isTester(p))
      val g = GameEngine(hero().copy(profile = p), seed = 3)
      assertFalse(g.hero.provingGround)
      assertNotNull(g.provingBlocker())
      assertFalse(g.enterProvingGround())
      assertTrue(g.zone != Zone.PROVING_GROUND)
    }
  }

  @Test fun theProvingGroundHasThreeCoursesAndAWayHome() {
    val h = DevPreset.newHero(HeroProfile.create(DevPreset.NAME, HeroClass.PALADIN))
    val g = GameEngine(h, seed = 9)
    assertTrue(g.enterProvingGround())
    assertEquals(Zone.PROVING_GROUND, g.zone)
    val w = g.world
    val courses = w.provingCourses
    assertEquals(3, courses.size)
    // Session 45: Course 1 winds through an S-bend (36 tiles); the others are 24–36.
    for (c in courses) assertTrue("course length ${c.length}", c.length in 24f..37f)
    val traps = w.trapsIn(Zone.PROVING_GROUND)
    // Course 1: a 2-wide sequenced S-bend track (Session 45). Course 2: a 12 × 6 hall of 2 × 2 plates (6 × 3) in a checkerboard.
    val bridge = traps.filter { it.stage == 1 }
    assertTrue(bridge.all { it.pattern == TrapPattern.SEQUENCED_TRACK })
    assertEquals(setOf(0, 1), bridge.map { it.bank }.toSet())
    val halls = traps.filter { it.stage == 2 }.groupBy { it.box.left < World.PROVING_X + Traps.PG_HALL_B }
    for (hall in halls.values) {
      assertEquals(18, hall.size)
      assertTrue(hall.all { it.pattern == TrapPattern.CHECKERBOARD })
      assertEquals(12f, hall.maxOf { it.box.right } - hall.minOf { it.box.left }, 1e-4f)
      assertEquals(6f, hall.maxOf { it.box.bottom } - hall.minOf { it.box.top }, 1e-4f)
    }
    // Course 3: cleavers and plates, with two slow patrol guards.
    val lane = traps.filter { it.stage == 3 }
    assertTrue(lane.count { it.kind == TrapKind.CLEAVER } >= 3)
    assertTrue(lane.count { it.kind == TrapKind.SPIKES } >= 4)
    val guards = g.provingGuards()
    assertEquals(2, guards.size)
    for (e in guards) {
      assertTrue(e.alive)
      assertEquals(Zone.PROVING_GROUND, w.zoneAt(e.pos))
      assertTrue(e.hasteMul < 1f)
    }
    // The portal home.
    val exit = w.npcs.first { it.kind == com.example.froddom.engine.NpcKind.PROVING_EXIT }
    assertEquals(Zone.PROVING_GROUND, w.zoneAt(exit.pos))
    assertNotNull(g.provingBlocker()) // already there
    // Arrival is on open floor, clear of every plate.
    assertFalse(w.isSolidTile(g.pos.x.toInt(), g.pos.y.toInt()))
    assertTrue(traps.none { it.covers(g.pos, 0.5f) })
    assertTrue(ProvingGround.W > 40f)
  }

  // ============================================================== 4. Status pips

  @Test fun aDotEnemyAlwaysShowsItsBarAndItsPips() {
    val g = plainEngine()
    val e: Enemy = g.enemies.first { it.type == EnemyType.BRIAR_RAT && !it.pooled }
    assertEquals(e.maxHp, e.hp, 0f)
    assertFalse("a healthy plain creature shows no bar", e.showsHealthBar)
    g.applyVenom(e, 10f)
    assertTrue(e.hasStatus)
    assertTrue(e.takingDot)
    assertTrue("venomed at full health: bar shown", e.showsHealthBar)
    assertEquals(StatusKind.POISON, e.statusPips.first().kind)
    // Pips count the stacks, up to five.
    repeat(6) { g.applyVenom(e, 10f) }
    assertTrue(e.statusPips.first { it.kind == StatusKind.POISON }.stacks in 1..5)
    val pips = com.example.froddom.ui.StatusPips.colors(e)
    assertTrue(pips.size in 1..5)
    // Chilled and hexed creatures get pips too.
    e.slowTimer = 1f
    e.hexTimer = 1f
    assertEquals(setOf(StatusKind.POISON, StatusKind.CHILL, StatusKind.HEX), e.statusPips.map { it.kind }.toSet())
    e.reset()
    assertFalse(e.hasStatus)
  }

  @Test fun pipsMoveWithTheBarAndThePlate() {
    // The renderer works out one shift per creature and hands it to the bar and the pips alike.
    val src = File(projectRoot(), "shared/src/commonMain/kotlin/com/example/froddom/ui/WorldRenderer.kt").readText()
    assertTrue(src.contains("if (e.showsHealthBar) drawEnemyHealthBar(e, cam, shift)"))
    assertTrue(src.contains("drawStatusPips(e, cam, shift, g.time)"))
    assertTrue(src.contains("statusBottom(e, cam"))
  }

  // ============================================================== 5. Version and docs

  @Test fun versionAndDocsAreSession43() {
    val root = projectRoot()
    val doc = File(root, "CLAUDE.md").readText()
    assertTrue("archived in Session 53", File(root, "CHANGELOG.md").readText().contains("## Session 43: the plate cycle"))
    assertTrue(doc.contains("TESTING43"))
  }

  private fun projectRoot(): File {
    var dir: File? = File("").absoluteFile
    while (dir != null && !File(dir, "shared").isDirectory) dir = dir.parentFile
    return dir ?: error("no project root")
  }

  @Suppress("unused") private val progressionLinked = Progression
}
