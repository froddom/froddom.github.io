package com.example.froddom

import com.example.froddom.domain.Flask
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.QuestState
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuestProgressTest {

  @Test fun killsDoNotCountBeforeAccepting() {
    val q = QuestState().onBriarKill().onGrimfangSlain()
    assertEquals(QuestStage.NOT_STARTED, q.stage)
    assertEquals(0, q.briarKills)
  }

  @Test fun needsTenKillsAndGrimfang() {
    var q = QuestState().accept()
    repeat(QuestState.REQUIRED_KILLS + 3) { q = q.onBriarKill() }
    assertEquals(QuestState.REQUIRED_KILLS, q.briarKills)
    assertEquals(QuestStage.ACTIVE, q.stage)
    q = q.onGrimfangSlain()
    assertEquals(QuestStage.READY_TO_TURN_IN, q.stage)
    q = q.turnIn()
    assertEquals(QuestStage.COMPLETE, q.stage)
  }

  @Test fun bossFirstThenKillsAlsoCompletes() {
    var q = QuestState().accept().onGrimfangSlain()
    assertEquals(QuestStage.ACTIVE, q.stage)
    repeat(QuestState.REQUIRED_KILLS) { q = q.onBriarKill() }
    assertEquals(QuestStage.READY_TO_TURN_IN, q.stage)
  }

  @Test fun elderAddressesTheHeroByName() {
    listOf(QuestState(), QuestState().accept(), QuestState(QuestStage.READY_TO_TURN_IN), QuestState(QuestStage.COMPLETE)).forEach {
      assertTrue(it.elderDialogue("Sir Fluffington").contains("Sir Fluffington"))
    }
  }

  @Test fun engineTracksKillsAndPaysOutOnTurnIn() {
    val g = GameEngine(HeroState(HeroProfile.create("Pip", HeroClass.WARLOCK)), seed = 5)
    g.acceptQuest()
    g.enemies.filter { !it.type.isBoss }.take(QuestState.REQUIRED_KILLS).forEach { g.damageEnemy(it, Hit(9999f, false), false) }
    assertEquals(QuestState.REQUIRED_KILLS, g.hero.quest.briarKills)
    assertEquals(QuestStage.ACTIVE, g.hero.quest.stage)
    g.damageEnemy(g.boss, Hit(99_999f, false), false)
    assertEquals(QuestStage.READY_TO_TURN_IN, g.hero.quest.stage)
    val gold = g.hero.gold
    val reward = g.turnInQuest()
    assertNotNull(reward)
    assertEquals(QuestStage.COMPLETE, g.hero.quest.stage)
    assertEquals(gold + QuestState.REWARD_GOLD, g.hero.gold)
    assertTrue(g.hero.bag.any { it.id == reward!!.id })
  }

  @Test fun flaskChargesRefillEveryFewKills() {
    var f = Flask().drink()!!.drink()!!
    assertEquals(1, f.charges)
    repeat(Flask.KILLS_PER_CHARGE) { f = f.onKill() }
    assertEquals(2, f.charges)
    f = f.onKill(boss = true)
    assertTrue(f.isFull())
    assertFalse(Flask(0).drink() != null)
  }
}
