package com.example.froddom

import com.example.froddom.domain.AbbeyQuestState
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.QuestState
import com.example.froddom.domain.Rarity
import com.example.froddom.engine.AiState
import com.example.froddom.engine.AttackKind
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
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
import org.junit.Assert.assertTrue
import org.junit.Test

class SunkenAbbeyTest {

  private val crypt = EnemyType.entries.filter { it.zone == Zone.SUNKEN_CRYPTS && !it.isWanderer } // Session 35: not the rare visitor
  private val briar = EnemyType.entries.filter { it.zone == Zone.BRIAR_HOLLOW && !it.isWanderer }

  private fun veteran(level: Int = 10) = HeroState(
    HeroProfile.create("Barnaby", HeroClass.PALADIN), level = level, quest = QuestState(QuestStage.COMPLETE, 10, true),
    sealKeys = com.example.froddom.domain.SealKey.entries.toSet(), // the Seal Key gate is Session8Test's
  )

  private fun GameEngine.parkEnemies(except: Set<Int> = emptySet()) {
    enemies.forEach { if (it.id !in except) { it.pos = Vec2(70f, 36f); it.stunTimer = 999f } }
  }

  @Test fun cryptCreaturesOutclassTheBriarHollow() {
    assertEquals(
      setOf(
        EnemyType.ABBEY_RAT_KNIGHT, EnemyType.CANDLE_WRAITH, EnemyType.STONE_GARGOYLE, EnemyType.ABBOT_HOLLOWBONE,
        EnemyType.GRAVEKNELL_WARDEN, // Session 8 Wing Warden
      ),
      crypt.toSet(),
    )
    val briarMinions = briar.filter { !it.isBoss && !it.isWarden }
    crypt.forEach { assertTrue("${it.name} is in the Lv 7–13 band (Session 11)", it.level in 7..13) }
    crypt.filter { !it.isBoss && !it.isWarden }.forEach { t ->
      assertTrue("${t.name} hp", t.maxHp > briarMinions.maxOf { it.maxHp })
      assertTrue("${t.name} damage", t.damage > briarMinions.maxOf { it.damage })
      assertTrue("${t.name} xp", t.xp > briarMinions.maxOf { it.xp })
      assertTrue("${t.name} outlevels the Hollow", t.level > EnemyType.GRIMFANG.level)
    }
    val abbot = EnemyType.ABBOT_HOLLOWBONE
    assertTrue(abbot.isBoss)
    assertEquals(13, abbot.level) // Session 11 ActPacing (was 15)
    assertTrue(abbot.maxHp >= 3 * EnemyType.GRIMFANG.maxHp)
    assertTrue(crypt.all { it == abbot || it.maxHp < abbot.maxHp && it.xp < abbot.xp })
    assertTrue("wraiths shoot from range", EnemyType.CANDLE_WRAITH.ranged)
  }

  @Test fun cryptLootRollsItemLevelsUnderTheAbbotsThirteen() {
    val rnd = Random(5)
    crypt.filter { !it.isBoss }.forEach { t ->
      val levels = List(500) { GameEngine.lootLevel(t, rnd) }.toSet()
      assertTrue("${t.name}: $levels", levels.all { it in 8..13 })
    }
    briar.filter { !it.isBoss }.forEach { t -> assertTrue(List(200) { GameEngine.lootLevel(t, rnd) }.all { it in 1..6 }) }
  }

  @Test fun abbotDropsHighLevelLootAndShards() {
    val g = GameEngine(veteran(), seed = 8)
    g.damageEnemy(g.abbot, Hit(1e6f, false), lifeOnHit = false)
    // Two guaranteed drops (a Set piece may come on top).
    val items = g.drops.mapNotNull { it.item }.filter { it.rarity != Rarity.SET }
    assertEquals(2, items.size)
    assertTrue(items.all { it.itemLevel in EnemyType.ABBOT_HOLLOWBONE.level - 4..EnemyType.ABBOT_HOLLOWBONE.level })
    assertTrue(items.any { it.rarity >= Rarity.RARE })
    assertTrue(g.drops.any { it.shards > 0 })
  }

  @Test fun cryptDoorIsSealedUntilTheBriarQuestIsDone() {
    val novice = GameEngine(HeroState(HeroProfile.create("", HeroClass.WARLOCK)), seed = 1)
    assertFalse(novice.enterCrypts())
    assertEquals(Zone.OAKHAVEN_WATCH, novice.zone)
    val g = GameEngine(veteran(), seed = 1)
    assertTrue(g.enterCrypts())
    assertEquals(Zone.SUNKEN_CRYPTS, g.zone)
    assertTrue(g.pos.dist(g.world.cryptArrival) < 0.5f)
    assertFalse("the crypts are not a safe zone", g.zone.safe)
  }

  @Test fun cryptLayoutConnectsTheStairsToTheAbbot() {
    val w = World()
    fun tile(p: Vec2) = floor(p.x).toInt() to floor(p.y).toInt()
    val start = tile(w.cryptArrival)
    val seen = mutableSetOf(start)
    val queue = ArrayDeque(listOf(start))
    while (queue.isNotEmpty()) {
      val (x, y) = queue.removeFirst()
      for ((dx, dy) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
        val n = x + dx to y + dy
        if (!w.isSolidTile(n.first, n.second) && seen.add(n)) queue += n
      }
    }
    assertTrue(tile(w.abbotHall) in seen)
    assertTrue(tile(w.cryptStairs) in seen)
    w.spawns.filter { it.type.zone == Zone.SUNKEN_CRYPTS && !it.type.isBoss }.forEach { assertTrue("${it.type} spawns on floor", tile(it.pos) in seen) }
    assertTrue("no overworld tile is reachable", seen.none { it.first < World.BRIAR_WIDTH })
    assertTrue(w.torches.size >= 10)
    w.spawns.filter { it.type.zone == Zone.SUNKEN_CRYPTS && !it.type.isBoss }.forEach { assertEquals(Zone.SUNKEN_CRYPTS, w.zoneAt(it.pos)) }
    assertTrue("the Abbot lives in his own lair, unreachable on foot", tile(w.spawns.first { it.type == EnemyType.ABBOT_HOLLOWBONE }.pos) !in seen)
  }

  @Test fun theNorthGateRoadToTheCryptDoorIsClear() {
    val w = World()
    val route = w.hubPaths.first() + w.northRoad
    for (i in 0 until route.size - 1) {
      val a = route[i]
      val b = route[i + 1]
      val steps = (a.dist(b) / 0.4f).toInt().coerceAtLeast(1)
      for (k in 0..steps) {
        val p = a + (b - a) * (k.toFloat() / steps)
        val blocker = w.obstacles.firstOrNull { it.pos.dist(p) < it.radius + GameEngine.HERO_RADIUS }
        assertTrue("route blocked at $p by $blocker", blocker == null)
        assertTrue("route crosses a wall at $p", w.walls.none { p.x in it.left..it.right && p.y in it.top..it.bottom })
      }
    }
    assertTrue(w.cryptReturn.dist(route.last()) < 1f)
  }

  private fun GameEngine.walkTo(target: Vec2) {
    repeat(3000) {
      val d = target - pos
      if (d.length < 0.15f) return
      update(1 / 60f, d.normalized(), attackHeld = false)
    }
  }

  /** Through the Ossuary Sanctum portal and east through its gate into the Abbot's arena (minions parked). */
  private fun abbotEngine(): Pair<GameEngine, Enemy> {
    val hero = veteran(15).copy(gold = 0, abbeyQuest = AbbeyQuestState().accept())
    val g = GameEngine(hero, seed = 12, championOdds = ChampionOdds.NONE)
    assertTrue(g.enterLair(Lair.OSSUARY_SANCTUM))
    val abbot = g.abbot
    g.parkEnemies(except = setOf(abbot.id))
    abbot.stunTimer = 999f
    val hall = g.world.lair(Lair.OSSUARY_SANCTUM).bossHome + Vec2(-4f, 0f)
    g.walkTo(hall)
    assertTrue("walked through the Sanctum gate to the Abbot: ${g.pos}", g.pos.dist(hall) < 0.3f)
    abbot.stunTimer = 0f
    abbot.state = AiState.CHASE
    abbot.specialTimer = 0f
    return g to abbot
  }

  @Test fun abbotTelegraphsABoneNovaUpClose() {
    val (g, abbot) = abbotEngine()
    abbot.pos = g.pos + Vec2(2f, 0f)
    g.update(1 / 60f, Vec2.ZERO, false)
    assertEquals(AiState.WINDUP, abbot.state)
    assertEquals(AttackKind.BONE_NOVA, abbot.pendingAttack)
    val t = abbot.telegraph() as Telegraph.Circle
    assertEquals(Enemy.BONE_NOVA_RADIUS, t.radius, 0.001f)
    assertEquals(abbot.pos, t.center)
    val hp = g.hp
    repeat(100) { g.update(1 / 60f, Vec2.ZERO, false) }
    assertTrue("standing in the nova hurts", g.hp < hp)
  }

  /** Session 8: at range the Abbot no longer Shadow Slams; his Ossuary rings swell under the hero instead. */
  @Test fun abbotsOssuaryRingsCanBeSidestepped() {
    val (g, abbot) = abbotEngine()
    abbot.pos = g.pos + Vec2(9f, 0f)
    abbot.ringTimer = GameEngine.RING_INTERVAL_1
    val marked = g.pos
    g.update(1 / 60f, Vec2.ZERO, false)
    assertTrue("no Shadow Slam from range any more", abbot.pendingAttack != AttackKind.SHADOW_SLAM)
    val ring = g.boneRings().single()
    assertTrue("the ring is marked under the hero's feet", ring.pos.dist(marked) < 0.1f)
    // Walk out of the swelling ring before it bursts.
    val hp = g.hp
    repeat(78) { g.update(1 / 60f, Vec2(-1f, 0f), false) }
    assertTrue(g.pos.dist(marked) > GameEngine.RING_RADIUS + GameEngine.HERO_RADIUS)
    assertEquals("sidestepped", hp, g.hp, 0.001f)

    // Standing still under the next ring does hurt.
    abbot.pos = g.pos + Vec2(9f, 0f)
    abbot.ringTimer = GameEngine.RING_INTERVAL_1
    repeat(90) { g.update(1 / 60f, Vec2.ZERO, false) }
    assertTrue(g.hp < hp)
  }

  @Test fun cleanseTheSunkenAbbeyFlow() {
    val novice = GameEngine(HeroState(HeroProfile.create("", HeroClass.PALADIN)), seed = 3)
    assertFalse("not offered before the Briar Hollow quest", novice.acceptAbbeyQuest())

    val g = GameEngine(veteran(), seed = 3)
    assertTrue(g.acceptAbbeyQuest())
    assertEquals(QuestStage.ACTIVE, g.hero.abbeyQuest.stage)
    g.enemies.filter { it.type.zone == Zone.BRIAR_HOLLOW }.forEach { g.damageEnemy(it, Hit(1e6f, false), false) }
    assertEquals("Briar kills don't count", 0, g.hero.abbeyQuest.cryptKills)

    val cryptMinions = g.enemies.filter { it.type.zone == Zone.SUNKEN_CRYPTS && !it.type.isBoss }
    assertTrue(cryptMinions.size >= AbbeyQuestState.REQUIRED_KILLS)
    cryptMinions.take(AbbeyQuestState.REQUIRED_KILLS).forEach { g.damageEnemy(it, Hit(1e6f, false), false) }
    assertEquals(QuestStage.ACTIVE, g.hero.abbeyQuest.stage)
    g.damageEnemy(g.abbot, Hit(1e6f, false), false)
    assertEquals(QuestStage.READY_TO_TURN_IN, g.hero.abbeyQuest.stage)

    val gold = g.hero.gold
    val shards = g.hero.forgeShards
    val reward = g.turnInAbbeyQuest()
    assertNotNull(reward)
    assertEquals(Rarity.RELIC, reward!!.rarity)
    assertEquals(AbbeyQuestState.REWARD_ITEM_LEVEL, reward.itemLevel)
    assertEquals(QuestStage.COMPLETE, g.hero.abbeyQuest.stage)
    assertEquals(gold + AbbeyQuestState.REWARD_GOLD, g.hero.gold)
    assertEquals(shards + AbbeyQuestState.REWARD_SHARDS, g.hero.forgeShards)
    assertTrue(g.hero.bag.any { it.id == reward.id })
  }
}
