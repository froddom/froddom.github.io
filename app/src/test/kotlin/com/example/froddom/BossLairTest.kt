package com.example.froddom

import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.Waystone
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hit
import com.example.froddom.engine.Lair
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import kotlin.math.floor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BossLairTest {

  private fun inDen(): GameEngine {
    val g = plainEngine(hero(level = 6))
    g.acceptQuest()
    assertTrue(g.enterLair(Lair.ROOT_DEN))
    g.park(except = setOf(g.boss.id))
    g.boss.stunTimer = 999f
    return g
  }

  @Test fun eachBossLivesInItsOwnLairBehindAPortal() {
    val w = World()
    for (l in Lair.entries) {
      val layout = w.lair(l)
      val boss = w.spawns.single { it.type == l.bossType }
      assertEquals(l.zone, w.zoneAt(boss.pos))
      assertEquals(layout.bossHome, boss.pos)
      // The lair is a closed pocket: from its arrival you reach the boss and the exit, nothing else.
      fun tile(p: Vec2) = floor(p.x).toInt() to floor(p.y).toInt()
      val seen = mutableSetOf(tile(layout.arrival))
      val queue = ArrayDeque(seen.toList())
      while (queue.isNotEmpty()) {
        val (x, y) = queue.removeFirst()
        for ((dx, dy) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
          val n = x + dx to y + dy
          if (!w.isSolidTile(n.first, n.second) && seen.add(n)) queue += n
        }
      }
      assertTrue(tile(layout.bossHome) in seen)
      assertTrue(tile(layout.exit) in seen)
      assertTrue("${l.name} is sealed off from everything else", seen.all { w.zoneAt(Vec2(it.first + 0.5f, it.second + 0.5f)) == l.zone })
    }
    // Portals sit at the end of each region.
    val den = w.npcs.single { it.kind == NpcKind.LAIR_PORTAL && it.lair == Lair.ROOT_DEN }
    assertEquals(Zone.BRIAR_HOLLOW, w.zoneAt(den.pos))
    assertTrue("deep in the east of the Hollow", den.pos.x > 60f)
    val sanctum = w.npcs.single { it.kind == NpcKind.LAIR_PORTAL && it.lair == Lair.OSSUARY_SANCTUM }
    assertEquals(Zone.SUNKEN_CRYPTS, w.zoneAt(sanctum.pos))
    assertEquals(w.abbotHall, sanctum.pos)
  }

  @Test fun lairPortalsAreGatedByTheQuests() {
    val novice = plainEngine(hero())
    assertFalse(novice.enterLair(Lair.ROOT_DEN))
    assertEquals(Zone.OAKHAVEN_WATCH, novice.zone)
    novice.acceptQuest()
    assertTrue(novice.enterLair(Lair.ROOT_DEN))
    assertEquals(Zone.ROOT_DEN, novice.zone)

    val vet = plainEngine(veteranHero())
    assertFalse("the Sanctum needs the Abbey quest", vet.enterLair(Lair.OSSUARY_SANCTUM))
    assertTrue(vet.acceptAbbeyQuest())
    assertTrue(vet.enterLair(Lair.OSSUARY_SANCTUM))
    assertEquals(Zone.OSSUARY_SANCTUM, vet.zone)
    assertTrue(vet.pos.dist(vet.world.lair(Lair.OSSUARY_SANCTUM).arrival) < 0.5f)
  }

  @Test fun theGateSealsDuringTheFightAndOpensWhenTheBossFalls() {
    val g = inDen()
    val layout = g.world.lair(Lair.ROOT_DEN)
    assertFalse(g.world.isSealed(Lair.ROOT_DEN))
    g.walk(layout.bossHome + Vec2(-5f, 0f))
    assertTrue("in the arena", layout.inArena(g.pos))
    assertTrue("the gate slams shut", g.world.isSealed(Lair.ROOT_DEN))
    assertEquals("the boss bar shows as soon as the gate seals", g.boss, g.engagedBoss())
    assertTrue(g.world.isSolidTile(layout.gateX, layout.gateTop))
    // No running back out (nor pulling Grimfang out after you).
    repeat(180) { g.update(1 / 60f, Vec2(-1f, 0f), false) }
    assertTrue("stopped at the gate: ${g.pos}", g.pos.x > layout.gateX + 1f)
    g.damageEnemy(g.boss, Hit(1e6f, false), lifeOnHit = false)
    g.idle(1)
    assertFalse("the seal crumbles once Grimfang falls", g.world.isSealed(Lair.ROOT_DEN))
    g.walk(Vec2(layout.exit.x + 1.6f, layout.exit.y))
    assertTrue("walked back to the exit stone", g.pos.dist(Vec2(layout.exit.x + 1.6f, layout.exit.y)) < 0.3f)
    assertEquals(QuestStage.ACTIVE, g.hero.quest.stage) // still needs the 10 Briar kills
    assertTrue(g.hero.quest.grimfangSlain)
  }

  @Test fun leavingThroughTheReturnPortalStepsBackOutAndResetsTheLair() {
    val g = inDen()
    val boss = g.boss
    // A half-finished fight: the boss hurt and dragged toward the corridor.
    boss.hp = 50f
    boss.pos = g.world.lair(Lair.ROOT_DEN).arenaCenter + Vec2(-5f, 0f)
    g.walk(g.world.lair(Lair.ROOT_DEN).exit + Vec2(1f, 0f))
    assertFalse("the Return Portal is not a waystone", g.nearWaystone())
    assertFalse(g.travel(Waystone.OAKHAVEN))
    assertEquals(Zone.ROOT_DEN, g.zone)
    // Session 6: the Entry Return Portal sets the hero down just outside the Root-Den portal in the Hollow.
    g.interact()
    assertEquals(Zone.BRIAR_HOLLOW, g.zone)
    assertTrue(g.pos.dist(g.world.lair(Lair.ROOT_DEN).returnPoint) < 0.6f)
    assertEquals(boss.maxHp, boss.hp, 0.01f)
    assertEquals(boss.home, boss.pos)
    assertEquals(Zone.ROOT_DEN, g.world.zoneAt(boss.pos))
    assertFalse(g.world.isSealed(Lair.ROOT_DEN))
    // leaveLair does the same.
    assertTrue(g.enterLair(Lair.ROOT_DEN))
    boss.hp = 10f
    assertTrue(g.leaveLair(Lair.ROOT_DEN))
    assertEquals(Zone.BRIAR_HOLLOW, g.zone)
    assertEquals(boss.maxHp, boss.hp, 0.01f)
  }

  @Test fun dyingInsideResetsTheBossAndOpensTheGate() {
    val g = inDen()
    g.walk(g.world.lair(Lair.ROOT_DEN).bossHome + Vec2(-5f, 0f))
    assertTrue(g.world.isSealed(Lair.ROOT_DEN))
    g.boss.hp = 30f
    g.hurtHero(1e6f, null)
    assertTrue(g.heroDead)
    g.idle((GameEngine.RESPAWN_DELAY * 60).toInt() + 5)
    assertFalse(g.heroDead)
    assertEquals(Zone.OAKHAVEN_WATCH, g.zone)
    assertFalse(g.world.isSealed(Lair.ROOT_DEN))
    assertEquals(g.boss.maxHp, g.boss.hp, 0.01f)
  }

  @Test fun theAbbotStillCountsForTheAbbeyQuestFromHisSanctum() {
    val g = plainEngine(veteranHero(15))
    g.acceptAbbeyQuest()
    assertTrue(g.enterLair(Lair.OSSUARY_SANCTUM))
    assertEquals(EnemyType.ABBOT_HOLLOWBONE, g.bossOf(Lair.OSSUARY_SANCTUM).type)
    g.damageEnemy(g.abbot, Hit(1e6f, false), lifeOnHit = false)
    assertTrue(g.hero.abbeyQuest.abbotSlain)
    assertTrue("bosses drop orbs too", g.drops.count { it.orb != null } >= 3)
  }
}
