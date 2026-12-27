package com.example.froddom

import com.example.froddom.domain.Act2State
import com.example.froddom.domain.Act3State
import com.example.froddom.domain.QuestStage
import com.example.froddom.engine.AiState
import com.example.froddom.engine.AttackKind
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.Champions
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.GildedMews
import com.example.froddom.engine.HazardKind
import com.example.froddom.engine.Hit
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.StandardHold
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 93: no stash in the Clockwork Belfry, and Quest XIII's last wave sooner and with a second Sunsworn Falconer, but no harder blow. */
class Session93Test {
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
  private fun GameEngine.lastWave(): List<Enemy> {
    while (standardHold!!.waves < 3) { holdFoes().forEach { damageEnemy(it, Hit(1e9f, false), lifeOnHit = false) }; step() }
    return holdFoes()
  }

  // ---- 1. The Belfry's stash ----

  @Test fun noStashStandsInTheClockworkBelfry() {
    val w = World(1)
    assertTrue(w.npcs.none { it.kind == NpcKind.STASH && w.zoneAt(it.pos) == Zone.CLOCKWORK_BELFRY })
    assertTrue("the landing is still safe ground", w.onLanding(w.belfry(Vec2(36f, 59f))))
  }

  @Test fun everyOtherStashStandsByAHearthAndKeepsItsId() {
    val w = World(1)
    val stashes = w.fixedNpcs.filter { it.kind == NpcKind.STASH }
    assertEquals(listOf(0, 1, 2, 4, 5, 6, 7), stashes.map { it.id })
    val hearths = w.fixedNpcs.filter { it.kind == NpcKind.CAMPFIRE }
    for (s in stashes) assertTrue("stash ${s.id}", hearths.any { it.id == s.id && it.pos.dist(s.pos) < 16f })
  }

  // ---- 2. Quest XIII's last wave ----

  @Test fun theLastWaveComesAtTwentyTwoSecondsAndIsNoBigger() {
    assertEquals(listOf(0f, 15f, 22f), StandardHold.WAVES.map { it.at })
    assertEquals(listOf(3, 3, 5), StandardHold.WAVES.map { it.size })
    assertEquals(45f, StandardHold.SECONDS, 0f)
    val falconers = atTheWinch().lastWave().filter { it.type == EnemyType.SUN_FALCONER && it.isChampion }
    assertEquals("one from each side", 2, falconers.size)
  }

  /** Max HP and Armour of the lightest heroes the balance bot brought to the winch in 144 campaigns: Moles at Lv 40 and 41. */
  private val lightest = listOf(812 to 382, 831 to 293, 849 to 243)

  @Test fun nothingUnannouncedFellsEvenTheLightestHeroFromFullHealth() {
    for (e in atTheWinch().lastWave()) {
      val falconer = e.type == EnemyType.SUN_FALCONER
      val blows = if (falconer) listOf(e.damage, e.damage * Enemy.SUN_DIVE_HIT, e.damage * Champions.ORB_DAMAGE) else listOf(e.damage)
      for ((hp, armour) in lightest) for (b in blows) {
        val share = CombatEngine.mitigate(b, armour) / hp
        assertTrue("${e.displayName} takes $share of $hp", share < 0.9f)
      }
    }
  }

  @Test fun theWardensTollIsWhatItWas() {
    val warden = atTheWinch().lastWave().first { it.isChampion && it.type == EnemyType.BELL_WARDEN }
    val toll = CombatEngine.referenceHeroHp(warden.level) * CombatEngine.bossSlamShare(AttackKind.BELL_SHOCKWAVE)!! * warden.might
    for ((hp, armour) in lightest) { val share = CombatEngine.mitigate(toll, armour) / hp; assertTrue("$share of $hp", share < 1f) }
    assertEquals(3f, StandardHold.SUNSWORN.first().slams, 0f)
    assertEquals(1.3f, StandardHold.SUNSWORN.first().blows, 0f)
  }

  @Test fun bothFalconersLooseStarsAndEachStrikesOnce() {
    val g = atTheWinch()
    g.lastWave()
    var most = 0
    repeat((8f / dt).toInt()) { if (g.standardHold != null) { g.step(); most = maxOf(most, g.hazards.count { it.kind == HazardKind.ARCANE_ORB }) } }
    assertTrue("$most stars at once", most >= 2)
  }

  @Test fun theBossesAreAsTheyWere() {
    val g = atTheWinch()
    assertEquals(60_009f, g.corvus.maxHp, 1f)
    val abbot = EnemyType.ABBOT_HOLLOWBONE
    assertEquals(3600, abbot.baseHp)
    assertEquals(listOf(1f, 1f), listOf(abbot.toughness, abbot.might))
  }
}
