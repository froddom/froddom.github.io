package com.example.froddom

import com.example.froddom.domain.Exploration
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.ResetArea
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.Waystone
import com.example.froddom.engine.EventStage
import com.example.froddom.engine.Fog
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hit
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import com.example.froddom.engine.ZoneDressing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 29: the automap's fog and its save, the side cellars, the mini-events and the new waystone. */
class Session29Test {
  private fun GameEngine.calm() = enemies.forEach { it.stunTimer = 9999f }

  // ---------------------------------------------------------------- exploration

  @Test fun theFogLiftsAroundTheHeroAndStaysLifted() {
    val g = plainEngine(endgameHero())
    g.calm()
    g.idle(2)
    val fog = g.fog()
    val far = g.world.bossArena
    assertTrue(fog.seenAt(g.pos))
    assertFalse("the thorn ring is still shrouded", fog.seenAt(far))
    val before = fog.explored
    g.placeHero(far + Vec2(0f, 3f))
    g.idle(20)
    assertTrue(g.fog() === fog && fog.seenAt(far))
    assertTrue(fog.explored > before)
    g.placeHero(g.world.heroSpawn)
    g.idle(20)
    assertTrue("it never closes again", fog.seenAt(far))
    // The rim of what was seen is the dim edge; the middle is clear.
    val c = ((g.pos.x - fog.area.left) / Fog.CELL).toInt()
    val r = ((g.pos.y - fog.area.top) / Fog.CELL).toInt()
    assertFalse(fog.edge(c, r))
    assertTrue(fog.cells.indices.any { fog.cells[it] && fog.edge(it % fog.cols, it / fog.cols) })
  }

  @Test fun walkingTheRoadUncoversEveryStepOfIt() {
    val g = plainEngine(endgameHero())
    g.calm()
    for (p in g.world.trail) g.walk(p)
    for (p in g.world.trail) assertTrue("$p stays in the fog", g.fog().seenAt(p))
  }

  @Test fun explorationIsSavedPerRegionAndRestored() {
    val g = plainEngine(endgameHero())
    g.calm()
    g.placeHero(g.world.bossArena)
    g.idle(20)
    g.placeHero(g.world.abbotHall + Vec2(0f, 2f))
    g.idle(20)
    assertTrue("a new stretch is worth a save", g.dirty)
    val saved = SaveCodec.decode(SaveCodec.encode(g.saveState()))!!
    assertEquals(setOf(ResetArea.BRIAR, ResetArea.ABBEY), saved.exploration.seen.keys)
    val again = GameEngine(saved, World(), seed = 99)
    assertTrue(again.fog().seenAt(again.world.bossArena))
    again.placeHero(again.world.cryptArrival)
    assertTrue(again.fog().seenAt(again.world.abbotHall))
    // A region seen before and not visited this session keeps its map through another save.
    val third = plainEngine(saved).also { it.idle(2) }.saveState()
    assertEquals(saved.exploration.seen[ResetArea.ABBEY], third.exploration.seen[ResetArea.ABBEY])
    assertTrue("a save stays small", SaveCodec.encode(g.saveState()).length < 12_000)
  }

  @Test fun oldAndDamagedMapsDecodeToShroud() {
    assertEquals(Exploration(), Exploration.decode(null))
    assertEquals(Exploration(), Exploration.decode("0;BRIAR:AAAA"))
    assertEquals(Exploration(), Exploration.decode("1;BRIAR:%%%;NOWHERE:AA"))
    val cells = BooleanArray(100) { it % 7 == 0 }
    assertTrue(Exploration().with(ResetArea.FOUNDRY, cells).cells(ResetArea.FOUNDRY, 100).contentEquals(cells))
  }

  @Test fun lairsAndCellarsAreNotKept() {
    val g = plainEngine(endgameHero())
    g.calm()
    g.placeHero(g.world.cellars[0].arrival)
    g.idle(10)
    assertEquals(Zone.BRIAR_CELLAR, g.zone)
    assertTrue(g.fog().explored > 0)
    assertTrue(g.saveState().exploration.seen.keys.none { it != ResetArea.BRIAR })
  }

  @Test fun aHeroAlwaysGetsTheirOwnMaps() {
    val a = HeroState(HeroProfile("Marmalade", HeroClass.PALADIN))
    assertEquals(a.mapSeed, a.copy(level = 12, gold = 999).mapSeed)
    assertNotEquals(a.mapSeed, HeroState(HeroProfile("Bearium", HeroClass.TEDDY_GUARDIAN)).mapSeed)
    assertEquals(World(a.mapSeed).trail, World(a.mapSeed, layoutSeed = 77).trail)
  }

  // ---------------------------------------------------------------- cellars

  @Test fun everyCellarHoldsChampionsAndAChestAndLeadsBackOut() {
    val g = GameEngine(endgameHero(), World(), seed = 4)
    g.calm()
    for (c in g.world.cellars) {
      val door = g.world.npcs.first { it.kind == NpcKind.CELLAR_DOOR && it.id == c.index }
      assertEquals(c.region, g.world.zoneAt(door.pos))
      g.placeHero(g.world.cellarReturn(c))
      assertEquals(door, (g.interaction() as com.example.froddom.engine.Interaction.WithNpc).npc)
      g.interact()
      assertEquals(c.zone, g.zone)
      val pack = g.enemies.filter { g.world.zoneAt(it.home) == c.zone }
      assertEquals(6, pack.size) // Session 39: a second pack by the back chamber
      assertTrue(pack.all { it.isChampion && it.type.zone == c.region })
      assertEquals(1, g.world.chests.count { g.world.zoneAt(it) == c.zone })
      g.placeHero(c.exit + Vec2(1f, 0f))
      g.interact()
      assertEquals(c.region, g.zone)
    }
  }

  @Test fun resettingARegionRestocksItsCellarAndEventOnly() {
    val g = plainEngine(veteranHero())
    g.calm()
    val chests = g.world.chests.indices.filter { g.world.zoneAt(g.world.chests[it]) in World.CELLAR_ZONES }
    for (i in chests) {
      g.placeHero(g.world.chests[i] + Vec2(0f, 1f))
      g.interact()
    }
    g.drops.clear()
    assertEquals(4, g.openedChests.size)
    g.wildEvents.forEach { it.stage = EventStage.LOOTED }
    g.placeHero(g.world.waystoneArrival(Waystone.OAKHAVEN))
    assertTrue(g.resetArea(ResetArea.BRIAR))
    val open = g.openedChests.map { g.world.zoneAt(g.world.chests[it]) }.toSet()
    assertEquals(World.CELLAR_ZONES.drop(1).toSet(), open)
    assertEquals(listOf(EventStage.DORMANT, EventStage.LOOTED, EventStage.LOOTED, EventStage.LOOTED), g.wildEvents.map { it.stage })
  }

  // ---------------------------------------------------------------- mini-events

  @Test fun anEventSpringsAWaveThenLeavesARare() {
    val g = GameEngine(endgameHero(), World(), seed = 8)
    assertEquals("both kinds are out there", setOf(NpcKind.BLIGHT_TOTEM, NpcKind.GILDED_CHEST), g.wildEvents.map { it.npc.kind }.toSet())
    for (ev in g.wildEvents) {
      g.placeHero(ev.npc.pos + Vec2(0f, 1.1f))
      g.interact()
      assertEquals("${ev.region}", EventStage.ACTIVE, ev.stage)
      val wave = g.enemies.filter { it.ambusher && it.alive }
      assertEquals(ev.wave, wave.map { it.type })
      assertTrue("led by a champion", wave.first().isChampion)
      assertTrue(wave.none { g.world.isSolidAt(it.pos) })
      assertEquals("busy until it is done", null, g.interaction())
      wave.forEach { g.damageEnemy(it, Hit(1e6f, false), lifeOnHit = false) }
      g.hazards.clear()
      g.idle(1)
      assertEquals(EventStage.CLEARED, ev.stage)
      g.drops.clear()
      g.placeHero(ev.npc.pos + Vec2(0f, 1.1f))
      assertEquals("Open", g.interaction()!!.label)
      g.interact()
      assertEquals(EventStage.LOOTED, ev.stage)
      assertTrue("a Rare at least", g.drops.any { d -> d.item.let { it != null && it.rarity.ordinal >= Rarity.RARE.ordinal } })
      g.drops.clear()
      assertEquals("spent", null, g.interaction())
    }
  }

  @Test fun runningFromAnEventCallsItOffButTheSlainStaySlain() {
    val g = plainEngine(endgameHero(), seed = 8)
    val ev = g.wildEvents.first()
    g.placeHero(ev.npc.pos + Vec2(0f, 1.1f))
    g.interact()
    g.damageEnemy(g.enemies.first { it.ambusher && it.alive }, Hit(1e6f, false), lifeOnHit = false)
    g.idle(1)
    g.placeHero(g.world.heroSpawn)
    g.idle(2)
    assertEquals(EventStage.DORMANT, ev.stage)
    assertTrue(g.enemies.none { it.ambusher && it.alive })
    g.placeHero(ev.npc.pos + Vec2(0f, 1.1f))
    g.interact()
    assertEquals(ev.wave.size - 1, g.enemies.count { it.ambusher && it.alive })
    g.rest()
    assertEquals(ev.wave, ev.left)
    assertTrue(g.enemies.none { it.ambusher && it.alive })
  }

  @Test fun optionalClearingsHoldNoCamps() {
    val w = World()
    for (z in ZoneDressing.ZONES) for (s in w.regionMap(z)!!.sites.filter { it.role.optional }) {
      assertTrue("$z ${s.role}", w.spawns.indices.none { w.spawnHome(it).dist(s.center) < 6f })
    }
  }

  // ---------------------------------------------------------------- waystone

  @Test fun briarHollowsStoneCarriesTheHeroHomeAndBack() {
    val g = plainEngine(endgameHero())
    g.calm()
    assertFalse(Waystone.BRIAR_CROSSING in hero().waystones)
    g.placeHero(g.world.waystoneArrival(Waystone.BRIAR_CROSSING))
    g.idle(2)
    assertTrue(Waystone.BRIAR_CROSSING in g.hero.waystones)
    assertTrue(g.travel(Waystone.OAKHAVEN))
    assertEquals(Zone.OAKHAVEN_WATCH, g.zone)
    assertTrue(g.travel(Waystone.BRIAR_CROSSING))
    assertEquals(Zone.BRIAR_HOLLOW, g.zone)
  }

  // ---------------------------------------------------------------- culling

  @Test fun theObstacleGridFindsEverythingNearAndLittleElse() {
    val w = World()
    for (p in listOf(w.heroSpawn, w.bossArena, w.abbotHall, w.highroadPortal, Vec2(64f, 72f))) {
      val near = mutableListOf<com.example.froddom.engine.Obstacle>()
      w.grid.forNear(p.x, p.y, 17.5f, 10.25f) { near += it }
      assertEquals("no obstacle twice", near.size, near.toSet().size)
      val screen = w.obstacles.filter { kotlin.math.abs(it.pos.x - p.x) < 17.5f && kotlin.math.abs(it.pos.y - p.y) < 10.25f }
      assertTrue(near.containsAll(screen))
      assertTrue("${near.size} of ${w.obstacles.size}", near.size < w.obstacles.size / 5)
    }
  }
}
