package com.example.froddom

import com.example.froddom.domain.ActPacing
import com.example.froddom.domain.ActTab
import com.example.froddom.domain.ResetArea
import com.example.froddom.domain.Waystone
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hit
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.ObstacleKind
import com.example.froddom.engine.Zone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 17: Bramwell in front of his stall, campaign-ordered waystones and a separate Causeway reset. */
class Session17Test {

  private fun GameEngine.slay(e: Enemy) = damageEnemy(e, Hit(1e7f, false), lifeOnHit = false)

  private fun GameEngine.creatureIn(z: Zone) = enemies.first { !it.minion && !it.type.isBoss && world.zoneAt(it.home) == z }

  @Test fun bramwellStandsInFrontOfHisStall() {
    val g = plainEngine(hero())
    val bramwell = g.world.npcs.first { it.kind == NpcKind.QUARTERMASTER }
    val stall = g.world.obstacles.first { it.kind == ObstacleKind.STALL }
    // Y-sorted bodies: a larger y draws later, so he is painted over the stall, and clear of its footprint.
    assertTrue(bramwell.pos.y > stall.pos.y + stall.radius)
    assertEquals(stall.pos.x, bramwell.pos.x, 0.01f)
    assertTrue("still inside the town walls", bramwell.pos.y < g.world.hub.bottom - 0.5f)
  }

  @Test fun waystoneMenuFollowsTheCampaign() {
    assertEquals(
      listOf(Waystone.OAKHAVEN, Waystone.BRIAR_CROSSING, Waystone.ABBEY_CAUSEWAY, Waystone.SUNKEN_ABBEY, Waystone.COPPERMILL_FOUNDRY, Waystone.KINGS_HIGHROAD, Waystone.DEEPDELVE,
        Waystone.FUNGAL_WILDS, Waystone.CRYSTAL_GALLERIES, Waystone.RUNESAW_HALLS, Waystone.SUNKEN_MYCELIUM, Waystone.PETRIFIED_VAULTS, Waystone.HOLLOW_THRONE, Waystone.SUNSTONE_APPROACH, Waystone.CLOCKWORK_BELFRY, Waystone.GILDED_MEWS, Waystone.SPIRE_SUMMIT, Waystone.STARFALL_SANCTUM, Waystone.ASTRAL_CAUSEWAY, Waystone.STAR_CROWN),
      Waystone.MENU_ORDER,
    )
    assertEquals(Waystone.entries.toSet(), Waystone.MENU_ORDER.toSet())
    assertEquals(null, Waystone.levels(Waystone.OAKHAVEN))
    assertEquals(5..6, Waystone.levels(Waystone.ABBEY_CAUSEWAY))
    assertEquals(ActPacing.ACT_II, Waystone.levels(Waystone.SUNKEN_ABBEY))
    // Ordinals are waystone NPC ids: the enum order itself is unchanged.
    assertEquals(4, Waystone.ABBEY_CAUSEWAY.ordinal)
  }

  @Test fun causewayResetsApartFromBriarHollow() {
    assertEquals(listOf("Briar", "Causeway", "Abbey", "Foundry", "Highroad"), ResetArea.inTab(ActTab.ACT_I).map { it.shortName })
    assertFalse("sealed until Grimfang falls", plainEngine(hero()).areaUnlocked(ResetArea.CAUSEWAY))

    val g = plainEngine(veteranHero())
    assertTrue(g.areaUnlocked(ResetArea.CAUSEWAY))
    g.walk(g.world.waystoneArrival(Waystone.OAKHAVEN))
    val rat = g.creatureIn(Zone.BRIAR_HOLLOW)
    val lurker = g.creatureIn(Zone.ABBEY_CAUSEWAY)
    g.slay(rat); g.slay(lurker)

    assertTrue(g.resetArea(ResetArea.BRIAR))
    assertTrue(rat.alive)
    assertFalse("Briar's reset leaves the Causeway alone", lurker.alive)

    g.slay(rat)
    assertTrue(g.resetArea(ResetArea.CAUSEWAY))
    assertTrue(lurker.alive)
    assertFalse("and the Causeway's leaves Briar Hollow alone", rat.alive)
  }
}
