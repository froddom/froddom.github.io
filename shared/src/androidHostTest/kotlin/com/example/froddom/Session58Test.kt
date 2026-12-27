package com.example.froddom

import com.example.froddom.domain.Act2State
import com.example.froddom.domain.QuestStage
import com.example.froddom.engine.AiState
import com.example.froddom.engine.AttackKind
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.Deepdelve
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.FxKind
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hit
import com.example.froddom.engine.KragFight
import com.example.froddom.engine.Telegraph
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.Zone
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 58: Krag's beetle waves at 75, 50 and 25 % of his health, and his Geode Bull-Charge from half health down. */
class Session58Test {
  private val root: File = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "gradle.properties").exists() && File(it, "shared").isDirectory }

  private val dt = 0.05f
  private fun GameEngine.tick(n: Int = 1, move: Vec2 = Vec2.ZERO) = repeat(n) { update(dt, move, false) }
  private fun GameEngine.heal() { hp = stats.maxHp.toFloat() }

  /** Krag alone in his galleries, awake at [share] of his health; his slam and fists stilled unless [armed]. */
  private fun fight(krag: Vec2 = Deepdelve.KRAG_HOME, hero: Vec2 = Deepdelve.KRAG_HOME + Vec2(6f, 0f), share: Float = 1f, armed: Boolean = false): GameEngine {
    val g = GameEngine(
      hero(level = 25).copy(act2 = Act2State(descentOpen = true, introSeen = true, lantern = QuestStage.COMPLETE, ambushes = 3, galleries = QuestStage.ACTIVE, geodes = 3)),
      seed = 11L, championOdds = ChampionOdds.NONE, wandererChance = 0f,
    )
    g.placeHero(g.world.gallery(hero))
    g.enemies.forEach { if (it.type != EnemyType.KRAG) { it.hp = 0f; it.state = AiState.DEAD; it.respawnTimer = Float.POSITIVE_INFINITY } }
    g.krag.apply {
      pos = g.world.gallery(krag)
      state = AiState.CHASE
      hp = maxHp * share
      if (!armed) { specialTimer = 999f; attackTimer = 999f; lungeStepTimer = 999f }
    }
    return g
  }

  /** A fight past its waves, ready to charge: only the charge is left to see. */
  private fun charging(krag: Vec2 = Deepdelve.KRAG_HOME, hero: Vec2 = Deepdelve.KRAG_HOME + Vec2(6f, 0f)): GameEngine =
    fight(krag, hero, share = 0.4f).also {
      it.krag.thresholdsCrossed += listOf(75, 50)
      it.krag.chargeTimer = 0f
    }

  private fun GameEngine.runUntil(limit: Int = 200, each: () -> Unit = {}, done: () -> Boolean) {
    var n = 0
    while (!done()) { assertTrue("never came", n++ < limit); each(); tick() }
  }

  // ============================================================== 1. The beetle waves

  @Test fun eachThresholdCallsItsBeetlesExactlyOnce() {
    assertEquals(listOf(75 to 2, 50 to 3, 25 to 4), KragFight.WAVES)
    val g = fight(share = 0.76f)
    val k = g.krag
    g.tick(20)
    assertEquals("nothing above 75%", 0, g.kragBrood().size)
    var total = 0
    for ((at, count) in KragFight.WAVES) {
      g.krag.chargeTimer = 999f
      k.hp = k.maxHp * at / 100f
      repeat(60) { g.heal(); k.hp = k.maxHp * at / 100f; g.tick() }
      total += count
      assertEquals("at $at%", total, g.kragBrood().size)
    }
    // Slain, or healed through and hurt again, no wave comes twice.
    g.kragBrood().forEach { g.damageEnemy(it, Hit(1e9f, false), lifeOnHit = false) }
    for (share in listOf(0.9f, 0.7f, 0.45f, 0.1f)) repeat(40) { g.heal(); k.chargeTimer = 999f; k.hp = k.maxHp * share; g.tick() }
    assertEquals(0, g.kragBrood().size)
  }

  @Test fun oneBlowThroughAllThreeThresholdsBringsThemOneAfterAnother() {
    val g = fight()
    g.krag.chargeTimer = 999f
    g.krag.hp = g.krag.maxHp * 0.1f
    val seen = mutableListOf<Int>()
    repeat(100) { g.heal(); g.krag.chargeTimer = 999f; g.tick(); g.kragBrood().size.let { if (it != (seen.lastOrNull() ?: 0)) seen += it } }
    assertEquals(listOf(2, 5, 9), seen)
    assertEquals(KragFight.POOL, 9)
  }

  @Test fun theyDigOutRoundTheHallClearOfTheHero() {
    val spots = listOf(Vec2(27.5f, 23f), Vec2(17.5f, 14.5f), Vec2(37f, 31f), Vec2(20f, 23f), Vec2(28f, 8f), Vec2(45f, 13f))
    for (h in spots) {
      val g = fight(hero = h, krag = h + Vec2(0f, 2.5f))
      val hero = g.world.gallery(h)
      val got = KragFight.broodSpots(g.world, g.krag.pos, hero, 4)
      assertEquals("$h", 4, got.size)
      got.forEachIndexed { i, p ->
        assertTrue("$h → $p fits", g.world.resolve(p, EnemyType.CRYSTAL_BEETLE.radius).dist(p) < 0.05f)
        assertEquals(Zone.CRYSTAL_GALLERIES, g.world.zoneAt(p))
        assertTrue("reachable", g.world.walkable(g.krag.pos, p))
        got.drop(i + 1).forEach { assertTrue("apart", it.dist(p) >= EnemyType.CRYSTAL_BEETLE.radius * 2f) }
      }
      if (h.x < 40f && h.y > 12f) assertTrue("$h: ${got.map { it.dist(hero) }}", got.all { it.dist(hero) >= KragFight.BROOD_NEAR })
    }
  }

  @Test fun theBroodIsLevelWithKragLighterThanWildOnesAndDropsNothing() {
    val g = fight(share = 0.75f)
    g.tick()
    val b = g.kragBrood()
    assertEquals(2, b.size)
    assertTrue(b.all { it.level == g.krag.level && it.minion && it.type == EnemyType.CRYSTAL_BEETLE && it.state == AiState.CHASE })
    assertEquals(EnemyType.CRYSTAL_BEETLE.baseHp * EnemyType.CRYSTAL_BEETLE.toughness * CombatEngine.levelHpScale(25) * KragFight.BROOD_HP, b[0].maxHp, 1f)
    g.drops.clear()
    b.forEach { g.damageEnemy(it, Hit(1e9f, false), lifeOnHit = false) }
    assertTrue(g.drops.isEmpty())
  }

  @Test fun hisFallSendsTheBroodBackIntoTheRock() {
    val g = fight(share = 0.1f)
    g.runUntil(each = { g.heal(); g.krag.chargeTimer = 999f }) { g.kragBrood().size == 9 }
    g.damageEnemy(g.krag, Hit(1e9f, false), lifeOnHit = false)
    assertFalse(g.krag.alive)
    assertEquals(0, g.kragBrood().size)
    assertTrue(g.enemies.none { it.minion && it.alive })
    g.tick(200)
    assertEquals("and none comes back", 0, g.kragBrood().size)
    // The wild beetles of the galleries are not his to take with him.
    val wild = GameEngine(hero(level = 25), seed = 11L, championOdds = ChampionOdds.NONE, wandererChance = 0f)
    wild.enemies.filter { it.type == EnemyType.BLIGHT_GEODE }.forEach { it.hp = 0f; it.state = AiState.DEAD }
    val before = wild.enemies.count { it.type == EnemyType.CRYSTAL_BEETLE && it.alive }
    wild.damageEnemy(wild.krag, Hit(1e9f, false), lifeOnHit = false)
    assertTrue(before > 0)
    assertEquals(before, wild.enemies.count { it.type == EnemyType.CRYSTAL_BEETLE && it.alive })
  }

  @Test fun aFightLeftToHealStartsAfresh() {
    val g = fight(share = 0.75f)
    g.tick()
    assertEquals(2, g.kragBrood().size)
    g.krag.apply { state = AiState.IDLE; hp = maxHp; pos = home }
    g.placeHero(g.world.gallery(Deepdelve.GALLERY_ARRIVAL)) // out of his sight, still in the Galleries
    g.tick()
    assertEquals("the old brood has gone", 0, g.kragBrood().size)
    g.placeHero(g.world.gallery(Deepdelve.KRAG_HOME + Vec2(6f, 0f)))
    g.krag.apply { state = AiState.CHASE; hp = maxHp * 0.7f; specialTimer = 999f; attackTimer = 999f }
    g.tick(2)
    assertEquals(2, g.kragBrood().size)
  }

  // ============================================================== 2. The Geode Bull-Charge

  @Test fun heNeverChargesAboveHalfHealth() {
    val g = fight(share = 0.51f, armed = true)
    val seen = mutableSetOf<AttackKind?>()
    repeat(1200) { g.heal(); g.krag.hp = g.krag.maxHp * 0.51f; g.tick(); seen += g.krag.pendingAttack }
    assertTrue("he does slam", AttackKind.GEODE_SLAM in seen)
    assertFalse(AttackKind.BULL_CHARGE in seen)
  }

  @Test fun belowHalfHealthHeWeavesItInWithTheSlam() {
    val g = fight(share = 0.5f, armed = true)
    val order = mutableListOf<AttackKind>()
    var last: AttackKind? = null
    repeat(1600) {
      g.heal()
      // Session 88: one thrown into a corner, where he only slams, steps out of it again every so often.
      if (it % 200 == 199 && g.krag.state == AiState.CHASE) g.placeHero(g.world.gallery(Deepdelve.KRAG_HOME + Vec2(6f, 0f)))
      g.krag.hp = g.krag.maxHp * 0.5f
      g.tick()
      val now = g.krag.pendingAttack
      if (now != last && (now == AttackKind.GEODE_SLAM || now == AttackKind.BULL_CHARGE)) order += now
      last = now
    }
    assertTrue("$order", order.count { it == AttackKind.BULL_CHARGE } >= 4 && order.count { it == AttackKind.GEODE_SLAM } >= 4)
  }

  @Test fun theLaneIsTelegraphedAndLocksJustBeforeHeRuns() {
    val g = charging()
    g.tick()
    val k = g.krag
    assertEquals(AttackKind.BULL_CHARGE, k.pendingAttack)
    assertEquals(0.85f, k.windupTotal(), 1e-4f)
    fun lane() = k.telegraph() as Telegraph.Line
    assertTrue(lane().dust && !lane().locked)
    // It follows the hero…
    val first = lane().to
    g.placeHero(g.pos + Vec2(0f, 2f))
    g.tick()
    assertNotEquals(first, lane().to)
    assertEquals((g.pos - k.pos).angle, (lane().to - lane().from).angle, 0.02f)
    // …until it locks.
    g.runUntil(40) { lane().locked }
    val locked = lane().to
    g.placeHero(g.pos + Vec2(0f, 3f))
    g.tick()
    assertEquals(locked, lane().to)
    // Out of the lane, he goes by.
    g.heal()
    val before = g.hp
    g.runUntil(60) { k.pendingAttack == null }
    assertTrue(g.hp >= before)
  }

  @Test fun aHitIsHeavyAndThrowsTheHeroOutOfTheLane() {
    val g = charging()
    g.heal()
    g.tick()
    val at = g.pos
    val before = g.hp
    val dir = g.krag.lungeDir
    g.runUntil(60) { g.krag.lungeHit }
    val expected = CombatEngine.bossSlamHit(AttackKind.BULL_CHARGE, 25)
    assertTrue(expected >= 0.5f * CombatEngine.referenceHeroHp(25))
    val lost = before - g.hp
    assertTrue("lost $lost of $before ($expected raw)", lost > expected * 0.3f)
    val once = g.hp
    g.tick(8)
    val flew = g.pos - at
    assertTrue("thrown ${flew.length}", flew.length > 2f)
    assertTrue("off the line", kotlin.math.abs(flew.x * dir.y - flew.y * dir.x) > 1.2f)
    assertTrue("struck once", g.hp >= once - 1f)
  }

  @Test fun aWallStopsHimAndLeavesHimStaggered() {
    // The hero between him and the hall's north wall.
    val g = charging(krag = Vec2(21f, 21f), hero = Vec2(21f, 16f))
    val k = g.krag
    g.tick()
    assertEquals(AttackKind.BULL_CHARGE, k.pendingAttack)
    val end = (k.telegraph() as Telegraph.Line).to
    g.runUntil(40) { (k.telegraph() as? Telegraph.Line)?.locked == true }
    g.placeHero(g.world.gallery(Vec2(26f, 18f)))
    g.runUntil(60) { k.staggered }
    assertEquals("the lane showed where", 0f, k.pos.dist(end), 0.5f)
    assertEquals(KragFight.STAGGER, k.stunTimer, 0.06f)
    assertEquals(0.8f, KragFight.STAGGER, 0f)
    assertTrue(g.effects.any { it.kind == FxKind.RAM_DUST && it.radius > 2f })
    val stood = k.pos
    k.attackTimer = 0f
    var ticks = 0
    while (k.staggered) { g.heal(); g.tick(); ticks++; if (k.staggered) assertEquals(0f, stood.dist(k.pos), 0.02f) }
    assertTrue("$ticks ticks", ticks in 14..18)
    g.tick(3)
    assertTrue("and back to the hunt", k.pos != stood || k.pendingAttack != null)
  }

  @Test fun aHeroAgainstTheRockBesideHimDoesntShrinkTheLaneToNothing() {
    val g = charging(krag = Vec2(17f, 21f), hero = Vec2(23f, 21f))
    val k = g.krag
    g.tick()
    val lane = (k.telegraph() as Telegraph.Line).to
    g.placeHero(g.world.gallery(Vec2(15.4f, 19.5f))) // between his flank and the west wall
    g.tick(3)
    assertEquals(lane, (k.telegraph() as Telegraph.Line).to)
    val from = k.pos
    g.runUntil(60) { k.pendingAttack == null }
    assertTrue(k.pos.dist(from) > KragFight.MIN_RUN)
  }

  @Test fun anOpenRunEndsWithoutAStagger() {
    // Down the hall's long axis, 25 tiles wall to wall.
    val g = charging(krag = Vec2(17.5f, 21f), hero = Vec2(23f, 21f))
    val k = g.krag
    g.tick()
    val from = k.pos
    g.runUntil(40) { (k.telegraph() as? Telegraph.Line)?.locked == true }
    g.placeHero(g.world.gallery(Vec2(23f, 26f)))
    g.runUntil(60) { k.pendingAttack == null }
    assertFalse(k.staggered)
    assertEquals(KragFight.LENGTH, k.pos.dist(from), 0.5f)
  }

  @Test fun hisOwnBeetlesDontTurnHimAside() {
    val g = charging(krag = Vec2(17.5f, 21f), hero = Vec2(23f, 21f))
    g.krag.thresholdsCrossed.clear()
    g.krag.chargeTimer = 999f
    g.runUntil(each = { g.heal() }) { g.kragBrood().size == 5 }
    g.krag.apply { pos = g.world.gallery(Vec2(17.5f, 21f)); chargeTimer = 0f; attackTimer = 999f }
    g.placeHero(g.world.gallery(Vec2(25f, 21f)))
    g.kragBrood()[0].pos = g.world.gallery(Vec2(21.5f, 21.3f))
    g.heal()
    g.tick()
    assertEquals(AttackKind.BULL_CHARGE, g.krag.pendingAttack)
    g.runUntil(40) { g.heal(); g.krag.state == AiState.LUNGING }
    val dir = g.krag.lungeDir
    val from = g.krag.laneFrom
    while (g.krag.state == AiState.LUNGING) {
      g.heal()
      g.tick()
      val off = g.krag.pos - from
      if (g.krag.state == AiState.LUNGING) assertEquals(0f, off.x * dir.y - off.y * dir.x, 0.36f)
    }
    assertTrue(g.krag.pos.dist(from) > 8f)
  }

  @Test fun versionAndNotes() {
    val v = Regex("froddom.version=0\\.(\\d+)").find(File(root, "gradle.properties").readText())!!.groupValues[1].toInt()
    assertTrue(v >= 58)
    assertTrue(File(root, "CLAUDE.md").readText().length < 35_000)
  }
}
