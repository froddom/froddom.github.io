package com.example.froddom

import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.OrbPouch
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.Waystone
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.Zone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WaystoneTest {

  /** Along the Briar trail from the town gate to the Hollow's waystone (creatures parked). */
  private fun GameEngine.toBriarWaystone() {
    park()
    for (p in world.trail.take(7)) walk(p)
    walk(world.waystoneArrival(Waystone.BRIAR_HOLLOW))
  }

  @Test fun oneWaystonePerRegion() {
    val g = plainEngine()
    val stones = g.world.npcs.filter { it.kind == NpcKind.WAYSTONE }
    assertEquals(5, stones.size)
    assertEquals(
      mapOf(
        Waystone.OAKHAVEN to Zone.OAKHAVEN_WATCH, Waystone.BRIAR_HOLLOW to Zone.BRIAR_HOLLOW, Waystone.SUNKEN_ABBEY to Zone.SUNKEN_CRYPTS,
        Waystone.COPPERMILL_FOUNDRY to Zone.COPPERMILL_FOUNDRY, Waystone.KINGS_HIGHROAD to Zone.KINGS_HIGHROAD,
      ),
      stones.associate { it.waystone!! to g.world.zoneAt(it.pos) },
    )
    Waystone.entries.forEach { assertEquals(g.world.zoneAt(g.world.waystonePos(it)), g.world.zoneAt(g.world.waystoneArrival(it))) }
  }

  @Test fun oakhavenIsAttunedFromTheStartAndOthersByVisiting() {
    val g = plainEngine()
    assertEquals(setOf(Waystone.OAKHAVEN), g.hero.waystones)
    g.toBriarWaystone()
    assertTrue("walking up to it attunes it", Waystone.BRIAR_HOLLOW in g.hero.waystones)
    assertTrue(g.nearWaystone())
    assertFalse("the Abbey stone is still unknown", g.travel(Waystone.SUNKEN_ABBEY))
    assertTrue(g.travel(Waystone.OAKHAVEN))
    assertEquals(Zone.OAKHAVEN_WATCH, g.zone)
    assertTrue(g.pos.dist(g.world.waystoneArrival(Waystone.OAKHAVEN)) < 0.6f)
    // And straight back.
    assertTrue(g.travel(Waystone.BRIAR_HOLLOW))
    assertEquals(Zone.BRIAR_HOLLOW, g.zone)
  }

  @Test fun travelNeedsAWaystoneUnderfoot() {
    val g = plainEngine(hero().attune(Waystone.BRIAR_HOLLOW))
    assertFalse("the hero spawns by the campfire, not the waystone", g.nearWaystone())
    assertFalse(g.travel(Waystone.BRIAR_HOLLOW))
    g.walk(g.world.waystoneArrival(Waystone.OAKHAVEN))
    assertTrue(g.travel(Waystone.BRIAR_HOLLOW))
  }

  @Test fun theAbbeyStoneLiesInsideTheCrypts() {
    val g = plainEngine(veteranHero())
    assertTrue(g.enterCrypts())
    g.park()
    g.walk(g.world.waystoneArrival(Waystone.SUNKEN_ABBEY))
    assertTrue(Waystone.SUNKEN_ABBEY in g.hero.waystones)
    assertTrue(g.travel(Waystone.OAKHAVEN))
    g.walk(g.world.waystoneArrival(Waystone.OAKHAVEN))
    assertTrue("warp straight back down into the Abbey", g.travel(Waystone.SUNKEN_ABBEY))
    assertEquals(Zone.SUNKEN_CRYPTS, g.zone)
    // A hero whose crypt door is still sealed can't use the Abbey stone even if attuned.
    assertNotNull(Waystone.travelBlocker(hero().attune(Waystone.SUNKEN_ABBEY), Waystone.SUNKEN_ABBEY))
  }

  @Test fun waystonesAndOrbsAreSaved() {
    val h = hero(level = 4).attune(Waystone.BRIAR_HOLLOW).copy(orbs = OrbPouch().add(CraftOrb.EXALT, 2).add(CraftOrb.ALTERATION, 7))
    val back = SaveCodec.decode(SaveCodec.encode(h))!!
    assertEquals(setOf(Waystone.OAKHAVEN, Waystone.BRIAR_HOLLOW), back.waystones)
    assertEquals(7, back.orbs[CraftOrb.ALTERATION])
    assertEquals(h, back)
    // A Session 2 save (no waystones/orbs keys) still knows Oakhaven's stone.
    val old = SaveCodec.decode("v1\nname=Old\nclass=WARLOCK\nlevel=3\n")!!
    assertEquals(Waystone.DEFAULT, old.waystones)
    assertEquals(0, old.orbs.total)
  }

  @Test fun walkingPastAStoneRaisesAnEvent() {
    val g = plainEngine()
    g.toBriarWaystone()
    assertTrue(g.events.any { it is com.example.froddom.engine.GameEvent.WaystoneAttuned })
    assertTrue(g.pos.dist(Vec2(52f, 19.1f)) < 0.3f)
  }
}
