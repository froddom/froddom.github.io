package com.example.froddom

import com.example.froddom.domain.ElderAction
import com.example.froddom.domain.ElderDesk
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.QuestState
import com.example.froddom.domain.RegionQuestState
import com.example.froddom.domain.StoryState
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.GameEvent
import com.example.froddom.engine.Hit
import com.example.froddom.engine.Interaction
import com.example.froddom.engine.Lair
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Session 16 UX polish: return portals open clear of a slain boss's / Rift Guardian's loot, and the Elder's dialog
 * stays open and refreshes in place across Accept / Turn In.
 */
class Session16Test {

  private fun GameEngine.slay(e: Enemy) = damageEnemy(e, Hit(1e7f, false), lifeOnHit = false)

  private fun GameEngine.drain(): List<GameEvent> = buildList { while (events.isNotEmpty()) add(events.removeFirst()) }

  /** The portal is [GameEngine.PORTAL_OFFSET]+ tiles from [death], on open floor, and no drop's pickup reach overlaps its talk reach. */
  private fun GameEngine.assertPortalClear(portal: Vec2, death: Vec2, what: String) {
    assertTrue("$what: portal ${portal.dist(death)} tiles from the death spot", portal.dist(death) >= GameEngine.PORTAL_OFFSET - 1e-3f)
    assertFalse("$what: portal on open floor", world.isSolidAt(portal))
    assertTrue("$what: portal in the same area", world.zoneAt(portal) == world.zoneAt(death))
    assertTrue("$what: the boss dropped loot", drops.isNotEmpty())
    for (d in drops) {
      assertTrue("$what: drop at ${d.pos.dist(portal)} tiles is clear of the portal", d.pos.dist(portal) >= GameEngine.PORTAL_LOOT_CLEARANCE - 1e-3f)
    }
    // Standing on any drop (where Loot is tapped), the portal is out of talking reach: Loot never warps home.
    for (d in drops.toList()) {
      placeHero(d.pos)
      val near = interaction()
      assertFalse("$what: Loot by a drop never offers the portal", near is Interaction.WithNpc && near.npc.pos == portal)
    }
  }

  // ============================================================== 3. Return portals clear of the loot

  @Test fun everyLairBossOpensItsTownPortalOffsetFromWhereHeFellAndClearOfHisLoot() {
    for (lair in Lair.entries) {
      for (spot in listOf("home", "wall")) {
        val g = plainEngine(endgameHero(20), seed = 11L + lair.ordinal)
        g.park()
        val layout = g.world.lair(lair)
        val boss = g.enemies.first { it.type == lair.bossType && !it.minion }
        // Fall at his home, or against the arena's east wall (the clamp has to swing the portal back inside).
        var at = layout.bossHome
        if (spot == "wall") while (!g.world.isSolidAt(at + Vec2(0.6f, 0f))) at += Vec2(0.25f, 0f)
        boss.pos = at
        g.placeHero(layout.arenaCenter + Vec2(-6f, 0f))
        g.slay(boss)
        assertTrue(g.world.townPortalOpen(lair))
        val tp = g.world.npcs.single { it.kind == NpcKind.TOWN_PORTAL && it.lair == lair }
        assertEquals(g.world.townPortalPos(lair), tp.pos)
        assertTrue("${lair.name}/$spot portal in the arena", layout.inArena(tp.pos))
        g.assertPortalClear(tp.pos, at, "${lair.name}/$spot")
      }
    }
  }

  @Test fun theTownPortalStillWarpsHomeFromItsNewSpotAndResetsWithTheBoss() {
    val g = plainEngine(endgameHero(20), seed = 3)
    g.park()
    val boss = g.enemies.first { it.type == EnemyType.GRIMFANG }
    boss.pos = g.world.lair(Lair.ROOT_DEN).bossHome
    g.slay(boss)
    val tp = g.world.townPortalPos(Lair.ROOT_DEN)
    g.drops.clear()
    g.placeHero(tp + Vec2(0.8f, 0f))
    assertTrue(g.takeTownPortal(Lair.ROOT_DEN))
    g.rest()
    assertFalse(g.world.townPortalOpen(Lair.ROOT_DEN))
    assertEquals("a closed portal forgets its spot", g.world.lair(Lair.ROOT_DEN).townPortal, g.world.townPortalPos(Lair.ROOT_DEN))
  }

  @Test fun theRiftGuardiansVictoryPortalOpensOffsetFromItsDeathAndLoot() {
    for (seed in 1L..8L) {
      val h = endgameHero(25).copy(
        foundryQuest = RegionQuestState(QuestStage.COMPLETE, 14, true),
        highroadQuest = RegionQuestState(QuestStage.COMPLETE, 16, true),
        story = StoryState(crownReforged = true),
      ).riftsOpen()
      val g = GameEngine(h, seed = seed)
      g.placeHero(g.world.riftStone + Vec2(0f, 1.2f))
      g.selectRiftTier(1)
      assertTrue(g.openRift(false))
      g.addRiftProgress(g.riftRun!!.goal)
      g.update(1 / 60f, Vec2.ZERO, attackHeld = false)
      val guardian = g.riftGuardian
      val death = guardian.pos
      g.slay(guardian)
      val victory = g.world.npcs.firstOrNull { it.kind == NpcKind.RIFT_EXIT && it.id == 1 }
      assertNotNull("seed $seed: a victory portal opens", victory)
      g.assertPortalClear(victory!!.pos, death, "rift seed $seed")
    }
  }

  // ============================================================== 2. The Elder's dialog stays open across quests

  @Test fun turningInAQuestKeepsTheElderDialogOpenAndOffersTheNextQuestInPlace() {
    val ready = hero(level = 6).copy(quest = QuestState(QuestStage.READY_TO_TURN_IN, QuestState.REQUIRED_KILLS, true))
    val g = plainEngine(ready)
    g.drain()
    assertEquals(ElderAction.TURN_IN_BRIAR, ElderDesk.offer(g.hero)?.action)

    assertNotNull(g.turnInQuest())
    // Nothing the engine emits closes (or re-opens) an NPC dialog: the ViewModel only changes the modal on OpenNpc.
    assertTrue(g.drain().none { it is GameEvent.OpenNpc })
    assertEquals("the next quest's Accept is offered at once", ElderAction.ACCEPT_CAUSEWAY, ElderDesk.offer(g.hero)?.action)

    assertTrue(g.acceptCausewayQuest())
    assertTrue(g.drain().none { it is GameEvent.OpenNpc })
    assertEquals(ElderAction.ACCEPT_ABBEY, ElderDesk.offer(g.hero)?.action)

    assertTrue(g.acceptAbbeyQuest())
    assertTrue(g.drain().none { it is GameEvent.OpenNpc })
    assertEquals("nothing more to take for now", null, ElderDesk.offer(g.hero))
  }

  @Test fun theElderDeskFollowsTheSession13OrderThroughTheRegionQuests() {
    val h = endgameHero(16)
    val offer = ElderDesk.offer(h)
    assertEquals(ElderAction.ACCEPT_REGION, offer?.action)
    assertEquals(com.example.froddom.domain.RegionQuest.FOUNDRY, offer?.region)
    val ready = h.copy(foundryQuest = RegionQuestState(QuestStage.READY_TO_TURN_IN, 14, true))
    assertEquals(ElderAction.TURN_IN_REGION, ElderDesk.offer(ready)?.action)
  }
}
