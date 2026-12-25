package com.example.froddom

import com.example.froddom.domain.Progression
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RegionQuest
import com.example.froddom.domain.Waystone
import com.example.froddom.domain.elderDialogue
import com.example.froddom.engine.AiState
import com.example.froddom.engine.AttackKind
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.HazardKind
import com.example.froddom.engine.Hit
import com.example.froddom.engine.Lair
import com.example.froddom.engine.Telegraph
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import kotlin.math.floor
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 4: Zone 3 (the Coppermill Foundry) and Zone 4 (King's Blighted Highroad). */
class NewRegionsTest {
  private fun creatures(z: Zone) = EnemyType.entries.filter { it.zone == z && !it.isWanderer } // Session 35: the rare visitors have their own test

  @Test fun theNewRegionsHaveTheirCreaturesAndLevelBands() {
    assertEquals(
      setOf(EnemyType.CLOCKWORK_SAPPER, EnemyType.CINDER_ELEMENTAL, EnemyType.BRASS_AUTOMATON, EnemyType.FOREMAN_IRONWHISKER, EnemyType.COGSWORTH_WARDEN),
      creatures(Zone.COPPERMILL_FOUNDRY).toSet(),
    )
    assertEquals(
      setOf(
        EnemyType.HEDGE_KNIGHT, EnemyType.OWL_MAGUS, EnemyType.DREAD_BADGER, EnemyType.INQUISITOR_VANE, EnemyType.BRIARMAW_WARDEN,
        EnemyType.VANE_SHADOW, // Session 13: Vane's summoned Shadow Clones
        EnemyType.INQUISITOR_ACOLYTE, EnemyType.VANE_MIRROR, // Session 39: his Acolytes and Mirror Projections
      ),
      creatures(Zone.KINGS_HIGHROAD).toSet(),
    )
    creatures(Zone.COPPERMILL_FOUNDRY).filter { !it.isBoss }.forEach { assertTrue("${it.name} Lv 11–15", it.level in 11..15) }
    creatures(Zone.KINGS_HIGHROAD).filter { !it.isBoss }.forEach { assertTrue("${it.name} Lv 15–20", it.level in 15..20) }
    assertTrue(EnemyType.FOREMAN_IRONWHISKER.isBoss && EnemyType.INQUISITOR_VANE.isBoss)
    // Each region outclasses the one before it.
    val tiers = listOf(Zone.SUNKEN_CRYPTS, Zone.COPPERMILL_FOUNDRY, Zone.KINGS_HIGHROAD).map { z -> creatures(z).filter { !it.isBoss && !it.isWarden } }
    tiers.zipWithNext().forEach { (lo, hi) ->
      assertTrue(hi.minOf { it.maxHp } > lo.minOf { it.maxHp })
      assertTrue(hi.minOf { it.damage } > lo.minOf { it.damage } && hi.maxOf { it.damage } > lo.maxOf { it.damage })
      assertTrue(hi.minOf { it.xp } > lo.maxOf { it.xp })
    }
    assertTrue(EnemyType.INQUISITOR_VANE.maxHp > EnemyType.FOREMAN_IRONWHISKER.maxHp)
    assertTrue(EnemyType.FOREMAN_IRONWHISKER.maxHp > EnemyType.ABBOT_HOLLOWBONE.maxHp)
    assertTrue("owl-magi and cinders shoot", EnemyType.OWL_MAGUS.ranged && EnemyType.CINDER_ELEMENTAL.ranged)
  }

  @Test fun eachRegionHasEnoughCreaturesForItsQuest() {
    val w = World()
    RegionQuest.entries.forEach { q ->
      val z = if (q == RegionQuest.FOUNDRY) Zone.COPPERMILL_FOUNDRY else Zone.KINGS_HIGHROAD
      // Session 41: the Inquisitor's guards (Highroad creatures) stand on the Court's plaza, not on the Highroad.
      val minions = w.spawns.filter { it.type.zone == z && !it.type.isBoss && it.pos !in w.courtGuardSpots }
      assertTrue("${q.title}: ${minions.size}", minions.size >= q.requiredKills)
      minions.forEach { assertEquals(z, w.zoneAt(it.pos)) }
    }
  }

  @Test fun theRegionsAreSealedOffFromEachOtherOnFoot() {
    val w = World()
    fun flood(from: Vec2): Set<Pair<Int, Int>> {
      val start = floor(from.x).toInt() to floor(from.y).toInt()
      val seen = mutableSetOf(start)
      val queue = ArrayDeque(listOf(start))
      while (queue.isNotEmpty()) {
        val (x, y) = queue.removeFirst()
        for ((dx, dy) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
          val n = x + dx to y + dy
          if (!w.isSolidTile(n.first, n.second) && seen.add(n)) queue += n
        }
      }
      return seen
    }
    fun tile(p: Vec2) = floor(p.x).toInt() to floor(p.y).toInt()
    val foundry = flood(w.foundryArrival)
    assertTrue(tile(w.foundryPortal) in foundry)
    assertTrue(tile(w.highroadGate) in foundry)
    assertTrue(tile(w.waystonePos(Waystone.COPPERMILL_FOUNDRY)) in foundry)
    assertTrue(foundry.all { w.zoneAt(Vec2(it.first + 0.5f, it.second + 0.5f)) == Zone.COPPERMILL_FOUNDRY })
    val highroad = flood(w.highroadArrival)
    assertTrue(tile(w.highroadPortal) in highroad)
    assertTrue(highroad.all { w.zoneAt(Vec2(it.first + 0.5f, it.second + 0.5f)) == Zone.KINGS_HIGHROAD })
    assertTrue("the gate lives in the crypt", w.zoneAt(w.foundryGate) == Zone.SUNKEN_CRYPTS)
    assertTrue(w.torches.any { w.zoneAt(it) == Zone.COPPERMILL_FOUNDRY })
    assertTrue("the Highroad is open sky", w.torches.none { w.zoneAt(it) == Zone.KINGS_HIGHROAD })
    for (l in listOf(Lair.FOREMANS_WORKS, Lair.INQUISITORS_COURT)) {
      val boss = w.spawns.single { it.type == l.bossType }
      assertEquals(l.zone, w.zoneAt(boss.pos))
      assertTrue(tile(boss.pos) !in foundry && tile(boss.pos) !in highroad)
    }
  }

  @Test fun theFoundryGateOpensWithQuestThree() {
    val g = plainEngine(veteranHero(15))
    assertFalse("not before the Abbey is done", g.acceptRegionQuest(RegionQuest.FOUNDRY))
    val e = plainEngine(endgameHero(14))
    assertFalse(e.enterFoundry())
    assertFalse("quest 4 waits for quest 3", e.acceptRegionQuest(RegionQuest.HIGHROAD))
    assertTrue(elderDialogue(e.hero).contains("Coppermill"))
    assertTrue(e.acceptRegionQuest(RegionQuest.FOUNDRY))
    assertFalse("only once", e.acceptRegionQuest(RegionQuest.FOUNDRY))
    assertTrue(e.enterFoundry())
    assertEquals(Zone.COPPERMILL_FOUNDRY, e.zone)
    assertTrue(e.pos.dist(e.world.foundryArrival) < 0.5f)
    assertFalse("the Highroad gate is still barred", e.enterHighroad())
  }

  private fun killAll(g: GameEngine, z: Zone, n: Int) =
    g.enemies.filter { it.type.zone == z && !it.type.isBoss }.take(n).forEach { g.damageEnemy(it, Hit(1e7f, false), false) }

  @Test fun stokeOutTheCoppermillThenReclaimTheHighroad() {
    val g = plainEngine(endgameHero(16))
    assertTrue(g.acceptRegionQuest(RegionQuest.FOUNDRY))
    killAll(g, Zone.SUNKEN_CRYPTS, 5)
    assertEquals("Abbey kills don't count", 0, g.hero.foundryQuest.kills)
    killAll(g, Zone.COPPERMILL_FOUNDRY, RegionQuest.FOUNDRY.requiredKills)
    assertEquals(RegionQuest.FOUNDRY.requiredKills, g.hero.foundryQuest.kills)
    assertEquals(QuestStage.ACTIVE, g.hero.foundryQuest.stage)
    g.damageEnemy(g.foreman, Hit(1e7f, false), false)
    assertEquals(QuestStage.READY_TO_TURN_IN, g.hero.foundryQuest.stage)
    assertNull("not offered yet", g.turnInRegionQuest(RegionQuest.HIGHROAD))

    val gold = g.hero.gold
    val shards = g.hero.forgeShards
    val level = g.hero.level
    val reward = g.turnInRegionQuest(RegionQuest.FOUNDRY)
    assertNotNull(reward)
    assertEquals(Rarity.RELIC, reward!!.rarity)
    assertEquals(RegionQuest.FOUNDRY.rewardItemLevel, reward.itemLevel)
    assertEquals(gold + RegionQuest.FOUNDRY.rewardGold, g.hero.gold)
    assertEquals(shards + RegionQuest.FOUNDRY.rewardShards, g.hero.forgeShards)
    assertEquals("Session 79: under half a level", level, g.hero.level)
    assertEquals(RegionQuest.FOUNDRY.rewardXp, Progression.turnInXp(14))
    assertEquals(QuestStage.COMPLETE, g.hero.foundryQuest.stage)
    assertTrue(g.hero.bag.any { it.id == reward.id })

    assertTrue(elderDialogue(g.hero).contains("Highroad"))
    assertTrue(g.acceptRegionQuest(RegionQuest.HIGHROAD))
    assertTrue(g.enterHighroad())
    assertEquals(Zone.KINGS_HIGHROAD, g.zone)
    killAll(g, Zone.COPPERMILL_FOUNDRY, 3)
    assertEquals(0, g.hero.highroadQuest.kills)
    killAll(g, Zone.KINGS_HIGHROAD, RegionQuest.HIGHROAD.requiredKills)
    g.damageEnemy(g.inquisitor, Hit(1e7f, false), false)
    assertEquals(QuestStage.READY_TO_TURN_IN, g.hero.highroadQuest.stage)
    val relic = g.turnInRegionQuest(RegionQuest.HIGHROAD)!!
    assertEquals("Session 12: iLvl 18 (was 25)", 18, relic.itemLevel)
    assertEquals(QuestStage.COMPLETE, g.hero.highroadQuest.stage)
    // Session 7: with all four Acts done the Elder sends the hero to Garrick to reforge the Crown.
    assertTrue(elderDialogue(g.hero).contains("Garrick's forge"))
  }

  @Test fun bothRegionsJoinTheWaystoneNetwork() {
    val g = plainEngine(endgameHero(18))
    g.acceptRegionQuest(RegionQuest.FOUNDRY)
    assertTrue(g.enterFoundry())
    g.park()
    g.hopNear(g.world.waystoneArrival(Waystone.COPPERMILL_FOUNDRY))
    assertTrue("attuned by walking up", Waystone.COPPERMILL_FOUNDRY in g.hero.waystones)
    assertTrue(g.travel(Waystone.OAKHAVEN))
    assertEquals(Zone.OAKHAVEN_WATCH, g.zone)
    g.walk(g.world.waystoneArrival(Waystone.OAKHAVEN))
    assertTrue(g.travel(Waystone.COPPERMILL_FOUNDRY))
    assertEquals(Zone.COPPERMILL_FOUNDRY, g.zone)
    // A hero without the quest can't warp in, even if the stone were attuned.
    assertNotNull(Waystone.travelBlocker(endgameHero().attune(Waystone.COPPERMILL_FOUNDRY), Waystone.COPPERMILL_FOUNDRY))
    assertNotNull(Waystone.travelBlocker(endgameHero().attune(Waystone.KINGS_HIGHROAD), Waystone.KINGS_HIGHROAD))

    val h = plainEngine(endgameHero(20).copy(foundryQuest = com.example.froddom.domain.RegionQuestState(QuestStage.COMPLETE, 14, true)))
    assertTrue(h.acceptRegionQuest(RegionQuest.HIGHROAD))
    assertTrue(h.enterHighroad())
    h.park()
    h.hopNear(h.world.waystoneArrival(Waystone.KINGS_HIGHROAD))
    assertTrue(Waystone.KINGS_HIGHROAD in h.hero.waystones)
    assertNull(Waystone.travelBlocker(h.hero, Waystone.KINGS_HIGHROAD))
  }

  @Test fun theNewBossLairsSealAndPayOut() {
    val g = plainEngine(endgameHero(19))
    assertFalse(g.enterLair(Lair.FOREMANS_WORKS))
    g.acceptRegionQuest(RegionQuest.FOUNDRY)
    assertTrue(g.enterLair(Lair.FOREMANS_WORKS))
    assertEquals(Zone.FOREMANS_WORKS, g.zone)
    val foreman = g.foreman
    g.park(except = setOf(foreman.id))
    foreman.stunTimer = 999f
    val layout = g.world.lair(Lair.FOREMANS_WORKS)
    g.walk(layout.bossHome + Vec2(-5f, 0f))
    assertTrue("into the arena: ${g.pos}", layout.inArena(g.pos))
    assertTrue(g.world.isSealed(Lair.FOREMANS_WORKS))
    assertEquals(foreman, g.engagedBoss())
    g.damageEnemy(foreman, Hit(1e7f, false), false)
    g.idle(1)
    assertFalse(g.world.isSealed(Lair.FOREMANS_WORKS))
    assertTrue(g.hero.foundryQuest.bossSlain)
    val items = g.drops.mapNotNull { it.item }
    assertTrue(items.count { it.itemLevel in EnemyType.FOREMAN_IRONWHISKER.level - 4..EnemyType.FOREMAN_IRONWHISKER.level } >= 2)
    assertTrue(items.any { it.rarity >= Rarity.RARE })
    assertTrue(g.drops.any { it.shards > 0 } && g.drops.count { it.orb != null } >= 3)

    assertFalse("the Court waits for quest 4", g.enterLair(Lair.INQUISITORS_COURT))
  }

  /** Into [lair]'s arena with its boss awake and ready to use a special. */
  private fun bossFight(lair: Lair): Pair<GameEngine, Enemy> {
    val done = com.example.froddom.domain.RegionQuestState(QuestStage.COMPLETE, 20, true)
    val g = plainEngine(endgameHero(22).copy(foundryQuest = done, highroadQuest = com.example.froddom.domain.RegionQuestState().accept(RegionQuest.HIGHROAD)))
    assertTrue(g.enterLair(lair))
    val boss = g.bossOf(lair)
    g.park(except = setOf(boss.id))
    boss.stunTimer = 999f
    // Session 42: the Court's hall is north of its dog-leg gauntlet: start from the gate corridor, past the traps.
    if (lair == Lair.INQUISITORS_COURT) g.placeHero(Vec2(g.world.lair(lair).originX + 9.5f, 20f))
    g.walk(g.world.lair(lair).bossHome + Vec2(-4f, 0f))
    boss.stunTimer = 0f
    boss.state = AiState.CHASE
    boss.specialTimer = 0f
    return g to boss
  }

  /** Session 11: the Steam Vent nova is gone (the Scrap-Vortex replaced it, see Session11Test); slag flies at any range. */
  @Test fun ironwhiskerLobsSlagAtAnyRange() {
    val (g, foreman) = bossFight(Lair.FOREMANS_WORKS)
    foreman.pos = g.pos + Vec2(2f, 0f)
    g.update(1 / 60f, Vec2.ZERO, false)
    assertEquals(AttackKind.SLAG_BARRAGE, foreman.pendingAttack)
    foreman.pendingAttack = null

    foreman.pos = g.pos + Vec2(6.5f, 0f)
    foreman.specialTimer = 0f
    foreman.state = AiState.CHASE
    val marked = g.pos
    g.update(1 / 60f, Vec2.ZERO, false)
    assertEquals(AttackKind.SLAG_BARRAGE, foreman.pendingAttack)
    assertTrue((foreman.telegraph() as Telegraph.Circle).center.dist(marked) < 0.1f)
    repeat(70) { g.update(1 / 60f, Vec2.ZERO, false) }
    assertTrue("the slag leaves a burning pool", g.hazards.any { it.kind == HazardKind.SLAG_POOL && it.pos.dist(marked) < 0.2f })
  }

  @Test fun vaneNovasUpCloseAndCallsJudgementFromRange() {
    val (g, vane) = bossFight(Lair.INQUISITORS_COURT)
    vane.pos = g.pos + Vec2(2f, 0f)
    g.update(1 / 60f, Vec2.ZERO, false)
    assertEquals(AttackKind.RADIANT_NOVA, vane.pendingAttack)
    vane.pos = g.pos + Vec2(6.5f, 0f)
    vane.state = AiState.CHASE
    vane.specialTimer = 0f
    val marked = g.pos
    g.update(1 / 60f, Vec2.ZERO, false)
    assertEquals(AttackKind.JUDGEMENT, vane.pendingAttack)
    val t = vane.telegraph() as Telegraph.Circle
    assertEquals(Enemy.JUDGEMENT_RADIUS, t.radius, 1e-3f)
    assertTrue(t.center.dist(marked) < 0.1f)
    // Step out of the light before it falls.
    val hp = g.hp
    repeat(66) { g.update(1 / 60f, Vec2(-1f, 0f), false) }
    assertTrue(g.pos.dist(marked) > Enemy.JUDGEMENT_RADIUS + GameEngine.HERO_RADIUS)
    assertEquals("sidestepped", hp, g.hp, 1e-3f)
  }

  @Test fun deeperRegionsDropDeeperLoot() {
    val rnd = Random(9)
    creatures(Zone.COPPERMILL_FOUNDRY).filter { !it.isBoss }.forEach { t ->
      assertTrue(List(300) { GameEngine.lootLevel(t, rnd) }.all { it in 11..16 })
    }
    creatures(Zone.KINGS_HIGHROAD).filter { !it.isBoss }.forEach { t ->
      assertTrue(List(300) { GameEngine.lootLevel(t, rnd) }.all { it in 16..21 })
    }
  }
}
