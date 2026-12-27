package com.example.froddom

import com.example.froddom.domain.Act2State
import com.example.froddom.domain.Act3State
import com.example.froddom.domain.Keystone
import com.example.froddom.domain.PassiveTree
import com.example.froddom.domain.QuestStage
import com.example.froddom.engine.AiState
import com.example.froddom.engine.AttackKind
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.GildedMews
import com.example.froddom.engine.HazardKind
import com.example.froddom.engine.Hit
import com.example.froddom.engine.MonsterMod
import com.example.froddom.engine.MonsterRank
import com.example.froddom.engine.StandardHold
import com.example.froddom.engine.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 90: the Sunsworn (three since Session 93) in the last wave of Quest XIII's hold, and the Bloodthirsty Vanguard's Life on Hit. */
class Session90Test {
  private val dt = 1f / 60f
  private val act2 = Act2State(
    descentOpen = true, introSeen = true, lantern = QuestStage.COMPLETE, ambushes = 3, galleries = QuestStage.COMPLETE, geodes = 3, kragSlain = true,
    mycelium = QuestStage.COMPLETE, valveMask = 7, vaults = QuestStage.ACTIVE, halls = QuestStage.COMPLETE, brakeMask = 7, hrungarSlain = true,
  )
  private val act3 = Act3State(
    ascended = true, ascent = QuestStage.COMPLETE, beaconMask = 7, captainSlain = true, climbed = true, chime = QuestStage.COMPLETE, bellMask = 7, corvusSlain = true, mews = QuestStage.ACTIVE,
  )

  private fun atTheWinch(): GameEngine {
    val g = GameEngine(hero(level = 38).unkillable().copy(act2 = act2, act3 = act3), seed = 11L, championOdds = ChampionOdds.NONE, wandererChance = 0f)
    g.placeHero(g.world.mews(GildedMews.STANDARD) + Vec2(0f, 1.5f))
    g.enemies.forEach { it.hp = 0f; it.state = AiState.DEAD; it.respawnTimer = Float.POSITIVE_INFINITY }
    assertTrue(g.looseWinch())
    return g
  }
  private fun GameEngine.step() { hp = stats.maxHp.toFloat(); update(dt, Vec2.ZERO, false) }
  private fun GameEngine.fell(e: Enemy) = damageEnemy(e, Hit(1e9f, false), lifeOnHit = false)
  /** Kills all who come until the last wave has been called, and gives what stands then. */
  private fun GameEngine.lastWave(): List<Enemy> {
    while (standardHold!!.waves < 3) { holdFoes().forEach { fell(it) }; step() }
    return holdFoes()
  }

  @Test fun theSunswornComeWithTheLastWaveAndNoSooner() {
    val g = atTheWinch()
    while (g.standardHold!!.waves < 3) {
      assertTrue(g.holdFoes().none { it.isChampion })
      g.holdFoes().forEach { g.fell(it) }
      g.step()
    }
    assertEquals(listOf(3, 3, 5), StandardHold.WAVES.map { it.size })
    val foes = g.holdFoes()
    assertEquals(5, foes.size)
    val sworn = foes.filter { it.isChampion }
    assertEquals(listOf(EnemyType.BELL_WARDEN, EnemyType.SUN_FALCONER, EnemyType.SUN_FALCONER), sworn.map { it.type })
    assertEquals(listOf("Sunsworn Bell-Warden", "Sunsworn Falconer", "Sunsworn Falconer"), sworn.map { it.displayName })
    assertTrue(sworn.all { it.rank == MonsterRank.RARE && it.showsNameTag && it.minion && it.state == AiState.CHASE })
    assertEquals(listOf(listOf(MonsterMod.EXTRA_FAST), listOf(MonsterMod.ARCANE), listOf(MonsterMod.ARCANE)), sworn.map { it.mods })
    val mast = g.world.mews(GildedMews.STANDARD)
    assertTrue("one from each side, not on the hero's back", sworn[0].pos.y < mast.y - 8f && sworn[1].pos.y > mast.y + 8f && sworn[2].pos.y < mast.y - 8f)
  }

  @Test fun theyAreStrongerThanTheirOwnKindByJustSoMuch() {
    val foes = atTheWinch().lastWave()
    for ((type, blows, slams) in listOf(Triple(EnemyType.BELL_WARDEN, 1.3f, 3f), Triple(EnemyType.SUN_FALCONER, 1.35f, 1.35f))) {
      val plain = foes.first { it.type == type && !it.isChampion }
      val sworn = foes.first { it.type == type && it.isChampion }
      assertEquals(3f * 1.5f, sworn.maxHp / plain.maxHp, 0.001f)
      assertEquals("full of health", sworn.maxHp, sworn.hp, 0.5f)
      assertEquals(1.4f * blows, sworn.damage / plain.damage, 0.001f)
      assertEquals("its slam", slams, sworn.might / plain.might, 0.001f)
      assertEquals(plain.level, sworn.level)
      assertEquals(1f, plain.blowShare * plain.slamShare, 0f)
    }
  }

  /** A lightly built Act III hero, as the balance bot brings one here: 985 Max HP and 417 Armour at Lv 40. */
  @Test fun noBlowFellsAHeroFromFullHealth() {
    for (e in atTheWinch().lastWave().filter { it.isChampion }) {
      val slam = CombatEngine.referenceHeroHp(e.level) * CombatEngine.bossSlamShare(AttackKind.BELL_SHOCKWAVE)!! * e.might
      val worst = if (e.type == EnemyType.BELL_WARDEN) maxOf(e.damage, slam) else e.damage * Enemy.SUN_DIVE_HIT
      val taken = CombatEngine.mitigate(worst, 417)
      assertTrue("${e.displayName}: $taken", taken in 985f * 0.4f..985f * 0.9f)
    }
  }

  @Test fun aSecondTryStartsWithPlainFalconers() {
    val g = atTheWinch()
    g.lastWave()
    g.placeHero(g.world.mewsArrival)
    g.step()
    assertNull(g.standardHold)
    g.placeHero(g.world.mews(GildedMews.STANDARD) + Vec2(0f, 1.5f))
    assertTrue(g.looseWinch())
    g.step()
    assertEquals(3, g.holdFoes().size)
    assertTrue(g.holdFoes().all { !it.isChampion && it.mods.isEmpty() && it.hpShare == 1f && it.blowShare == 1f && it.slamShare == 1f })
  }

  @Test fun theStarsGoOutWhenTheColoursFall() {
    val g = atTheWinch()
    g.lastWave()
    var stars = 0
    while (g.standardHold != null) { g.step(); stars = maxOf(stars, g.hazards.count { it.kind == HazardKind.ARCANE_ORB }) }
    assertTrue(stars > 0)
    assertTrue(g.hero.act3.coloursStruck)
    assertEquals(0, g.hazards.count { it.kind == HazardKind.ARCANE_ORB })
    assertTrue(g.holdFoes().isEmpty())
  }

  @Test fun nobodyElseIsAnyStronger() {
    val g = atTheWinch()
    assertTrue(g.enemies.all { it.blowShare == 1f && it.slamShare == 1f })
    val c = g.corvus.also { it.hp = it.maxHp }
    assertEquals(60_009f, c.maxHp, 1f)
    val abbot = EnemyType.ABBOT_HOLLOWBONE
    assertEquals(listOf(1f, 1f), listOf(abbot.toughness, abbot.might))
    assertEquals(3600, abbot.baseHp)
  }

  @Test fun theVanguardDrinksDeeper() {
    val node = PassiveTree.nodes.single { it.keystone == Keystone.BLOODTHIRSTY_VANGUARD }
    assertEquals(7, node.bonus.lifeOnHit)
    assertEquals(6, node.bonus.attackSpeedPct)
    assertEquals(listOf(1.12f, 1.3f, 1.12f), listOf(Keystone.VANGUARD_DAMAGE, Keystone.VANGUARD_BLOODIED_DAMAGE, Keystone.VANGUARD_DAMAGE_TAKEN))
  }
}
