package com.example.froddom

import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.OrbPouch
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.Waystone
import com.example.froddom.engine.Lair
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.Zone
import com.example.froddom.engine.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WaystoneTest {

  /** Session 5: the town and the entrance of each major region from the Abbey on; none in Briar Hollow. */
  @Test fun waystonesStandInTownAndMidwayThroughEachRegion() {
    val g = plainEngine()
    val stones = g.world.npcs.filter { it.kind == NpcKind.WAYSTONE }
    assertEquals(20, stones.size)
    assertEquals(
      mapOf(
        Waystone.OAKHAVEN to Zone.OAKHAVEN_WATCH, Waystone.SUNKEN_ABBEY to Zone.SUNKEN_CRYPTS,
        Waystone.COPPERMILL_FOUNDRY to Zone.COPPERMILL_FOUNDRY, Waystone.KINGS_HIGHROAD to Zone.KINGS_HIGHROAD,
        Waystone.ABBEY_CAUSEWAY to Zone.ABBEY_CAUSEWAY, // Session 13: the Causeway's landing
        Waystone.BRIAR_CROSSING to Zone.BRIAR_HOLLOW, // Session 29
        Waystone.DEEPDELVE to Zone.DEEPDELVE_HOLD, // Session 45: Act II's sanctuary
        Waystone.FUNGAL_WILDS to Zone.FUNGAL_WILDS, Waystone.CRYSTAL_GALLERIES to Zone.CRYSTAL_GALLERIES, // Session 49: every Act II region
        Waystone.SUNKEN_MYCELIUM to Zone.SUNKEN_MYCELIUM, Waystone.HOLLOW_THRONE to Zone.HOLLOW_THRONE,
        Waystone.PETRIFIED_VAULTS to Zone.PETRIFIED_VAULTS, // Session 52
        Waystone.SUNSTONE_APPROACH to Zone.SUNSTONE_APPROACH, // Session 60
        Waystone.CLOCKWORK_BELFRY to Zone.CLOCKWORK_BELFRY, // Session 61
        Waystone.SPIRE_SUMMIT to Zone.SUNSTONE_SUMMIT, // Session 65
        Waystone.RUNESAW_HALLS to Zone.RUNESAW_HALLS, Waystone.GILDED_MEWS to Zone.GILDED_MEWS, // Session 79
        Waystone.STARFALL_SANCTUM to Zone.STARFALL_SANCTUM, // Session 69
        Waystone.ASTRAL_CAUSEWAY to Zone.ASTRAL_CAUSEWAY, // Session 70
        Waystone.STAR_CROWN to Zone.STAR_CROWN_OBSERVATORY, // Session 71
      ),
      stones.associate { it.waystone!! to g.world.zoneAt(it.pos) },
    )
    assertTrue("no stone in any lair", stones.none { g.world.lairAt(it.pos) != null })
    Waystone.entries.forEach { assertEquals(g.world.zoneAt(g.world.waystonePos(it)), g.world.zoneAt(g.world.waystoneArrival(it))) }
    // Session 29: each stone is earned on the way in, on the main road before the Wing Warden.
    for ((w, arrival, l) in listOf(
      Triple(Waystone.BRIAR_CROSSING, g.world.heroSpawn, Lair.ROOT_DEN),
      Triple(Waystone.SUNKEN_ABBEY, g.world.cryptArrival, Lair.OSSUARY_SANCTUM),
      Triple(Waystone.COPPERMILL_FOUNDRY, g.world.foundryArrival, Lair.FOREMANS_WORKS),
      Triple(Waystone.KINGS_HIGHROAD, g.world.highroadArrival, Lair.INQUISITORS_COURT),
    )) {
      assertTrue("$w is well in", g.world.waystonePos(w).dist(arrival) > 18f)
      assertTrue("$w is not at the lair door", g.world.waystonePos(w).dist(g.world.lairPortal(l)) > 18f)
    }
  }

  @Test fun briarHollowsStoneIsFoundOnTheRoad() {
    val g = plainEngine()
    g.park()
    for (p in g.world.trail) g.walk(p)
    assertEquals(Zone.BRIAR_HOLLOW, g.zone)
    assertEquals("attuned in passing", setOf(Waystone.OAKHAVEN, Waystone.BRIAR_CROSSING), g.hero.waystones)
    assertFalse(g.nearWaystone())
  }

  @Test fun bossLairExitStonesAreNotWaystones() {
    val g = plainEngine(veteranHero(15))
    g.acceptAbbeyQuest()
    for (l in listOf(Lair.ROOT_DEN, Lair.OSSUARY_SANCTUM)) {
      assertTrue("${l.name} portal opens", g.enterLair(l))
      g.park()
      g.walk(g.world.lair(l).exit + com.example.froddom.engine.Vec2(1f, 0f))
      assertFalse("${l.name} exit stone does not open the waystone network", g.nearWaystone())
      assertFalse(g.travel(Waystone.SUNKEN_ABBEY))
      g.interact()
      // Session 6: the Entry Return Portal steps back out into the lair's parent region.
      assertEquals("${l.name} return portal goes back to its region", l.bossType.zone, g.zone)
    }
    assertTrue("no OpenNpc for return portals (no waystone menu)", g.events.none { it is com.example.froddom.engine.GameEvent.OpenNpc })
  }

  @Test fun travelNeedsAWaystoneUnderfoot() {
    val g = plainEngine(veteranHero().attune(Waystone.SUNKEN_ABBEY))
    // Session 18: the compact square puts the spawn within reach of the stone, so step over to Bramwell's counter.
    g.placeHero(g.world.quartermaster + Vec2(0f, 0.9f))
    assertFalse("by Bramwell's counter, not the waystone", g.nearWaystone())
    assertFalse(g.travel(Waystone.SUNKEN_ABBEY))
    g.walk(g.world.waystoneArrival(Waystone.OAKHAVEN))
    assertTrue(g.travel(Waystone.SUNKEN_ABBEY))
    assertEquals(Zone.SUNKEN_CRYPTS, g.zone)
  }

  @Test fun theAbbeyStoneLiesInsideTheCrypts() {
    val g = plainEngine(veteranHero())
    assertTrue(g.enterCrypts())
    g.park()
    assertFalse("not attuned at the crypt stairs any more", Waystone.SUNKEN_ABBEY in g.hero.waystones)
    g.hopNear(g.world.waystoneArrival(Waystone.SUNKEN_ABBEY))
    assertTrue(Waystone.SUNKEN_ABBEY in g.hero.waystones)
    assertTrue(g.events.any { it is com.example.froddom.engine.GameEvent.WaystoneAttuned })
    assertTrue(g.travel(Waystone.OAKHAVEN))
    assertEquals(Zone.OAKHAVEN_WATCH, g.zone)
    g.walk(g.world.waystoneArrival(Waystone.OAKHAVEN))
    assertTrue("warp straight back down into the Abbey", g.travel(Waystone.SUNKEN_ABBEY))
    assertEquals(Zone.SUNKEN_CRYPTS, g.zone)
    // A hero whose crypt door is still sealed can't use the Abbey stone even if attuned.
    assertNotNull(Waystone.travelBlocker(hero().attune(Waystone.SUNKEN_ABBEY), Waystone.SUNKEN_ABBEY))
  }

  @Test fun waystonesAndOrbsAreSaved() {
    val h = veteranHero(level = 9).attune(Waystone.SUNKEN_ABBEY).copy(orbs = OrbPouch().add(CraftOrb.EXALT, 2).add(CraftOrb.ALTERATION, 7))
    val back = SaveCodec.decode(SaveCodec.encode(h))!!
    assertEquals(setOf(Waystone.OAKHAVEN, Waystone.SUNKEN_ABBEY), back.waystones)
    assertEquals(7, back.orbs[CraftOrb.ALTERATION])
    assertEquals(h, back)
    // A Session 2 save (no waystones/orbs keys) still knows Oakhaven's stone.
    val old = SaveCodec.decode("v1\nname=Old\nclass=WARLOCK\nlevel=3\n")!!
    assertEquals(Waystone.DEFAULT, old.waystones)
    assertEquals(0, old.orbs.total)
  }

  @Test fun aSession4SaveWithTheBriarStoneLoadsWithoutIt() {
    val back = Waystone.decode("OAKHAVEN,BRIAR_HOLLOW,SUNKEN_ABBEY")
    assertEquals(setOf(Waystone.OAKHAVEN, Waystone.SUNKEN_ABBEY), back)
    val saved = SaveCodec.decode("v1\nname=Old\nclass=PALADIN\nlevel=7\nwaystones=OAKHAVEN,BRIAR_HOLLOW\n")!!
    assertEquals(setOf(Waystone.OAKHAVEN), saved.waystones)
  }

}
