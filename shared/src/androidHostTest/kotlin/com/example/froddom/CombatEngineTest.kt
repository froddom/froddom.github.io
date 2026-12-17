package com.example.froddom

import com.example.froddom.domain.Flask
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Skill
import com.example.froddom.domain.SkillSlot
import com.example.froddom.domain.Stats
import com.example.froddom.engine.AiState
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hit
import com.example.froddom.engine.Lair
import com.example.froddom.engine.Vec2
import kotlin.math.PI
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CombatEngineTest {

  private fun engine(heroClass: HeroClass) =
    GameEngine(HeroState(HeroProfile.create("", heroClass), sealKeys = com.example.froddom.domain.SealKey.entries.toSet()), seed = 42L, championOdds = ChampionOdds.NONE)

  /** Walks the hero east out of Oakhaven Watch so skills are usable. */
  private fun GameEngine.walkTo(target: Vec2) {
    repeat(2000) {
      val d = target - pos
      if (d.length < 0.15f) return
      update(1 / 60f, d.normalized(), attackHeld = false)
    }
  }

  private fun GameEngine.parkEnemies(except: Set<Int> = emptySet()) {
    // Move every creature far away (and stun it) so a test controls who is in range.
    enemies.forEach { if (it.id !in except) { it.pos = Vec2(70f, 36f); it.stunTimer = 999f } }
  }

  @Test fun armourMitigatesSmallHitsMoreThanBigOnes() {
    val small = CombatEngine.mitigate(5f, 30)
    val big = CombatEngine.mitigate(50f, 30)
    assertTrue(small / 5f < big / 50f)
    assertEquals(10f, CombatEngine.mitigate(10f, 0), 0.001f)
    // Never mitigates beyond the cap.
    assertTrue(CombatEngine.mitigate(1f, 10_000) >= 1f * (1f - CombatEngine.MAX_MITIGATION) - 1e-4f)
  }

  @Test fun heroHitScalesWithDamageAndCritRolls() {
    val stats = Stats(flatDamage = 10, damagePct = 100, critChance = 0)
    val hit = CombatEngine.heroHit(stats, HeroClass.PALADIN, 10, 1f, Random(1))
    // (10 + 10) × 2 = 40 ± 10%
    assertTrue(hit.amount in 36f..44f)
    assertFalse(hit.crit)
    val rnd = Random(1)
    val hits = List(1000) { CombatEngine.heroHit(Stats(critChance = 100), HeroClass.PALADIN, 10, 1f, rnd) }
    val crits = hits.filter { it.crit }
    // Crit chance is capped at 75%.
    assertTrue(crits.size in 680..820)
    crits.forEach { assertTrue(it.amount >= 10f * 0.9f * CombatEngine.CRIT_MULTIPLIER - 0.01f) }
  }

  @Test fun spellPowerOnlyBoostsCasters() {
    val stats = Stats(spellPowerPct = 100)
    val paladin = CombatEngine.heroHit(stats, HeroClass.PALADIN, 10, 1f, Random(3)).amount
    val warlock = CombatEngine.heroHit(stats, HeroClass.WARLOCK, 10, 1f, Random(3)).amount
    assertEquals(warlock, paladin * 2f, 0.01f)
  }

  @Test fun attackSpeedShortensTheInterval() {
    assertEquals(0.5f, CombatEngine.attackInterval(1f, 100), 0.001f)
    assertEquals(1f, CombatEngine.attackInterval(1f, 0), 0.001f)
  }

  @Test fun arcHitsInFrontButNotBehind() {
    val origin = Vec2(0f, 0f)
    assertTrue(CombatEngine.inArc(origin, 0f, Vec2(1.5f, 0.3f), 2f, (PI * 0.8).toFloat()))
    assertFalse(CombatEngine.inArc(origin, 0f, Vec2(-1.5f, 0f), 2f, (PI * 0.8).toFloat()))
    assertFalse(CombatEngine.inArc(origin, 0f, Vec2(3f, 0f), 2f, (PI * 0.8).toFloat()))
  }

  @Test fun skillsAreSealedInsideTheSafeHub() {
    val g = engine(HeroClass.PALADIN)
    assertTrue(g.zone.safe)
    assertFalse(g.useSkill(SkillSlot.ATTACK))
    assertTrue(g.useSkill(SkillSlot.DASH))
  }

  @Test fun sunbeamCleaveHitsFoesInFrontOnly() {
    val g = engine(HeroClass.PALADIN)
    g.walkTo(Vec2(26f, 20f))
    val (front, back) = g.enemies.filter { !it.type.isBoss }.take(2)
    g.parkEnemies(except = setOf(front.id, back.id))
    front.pos = g.pos + Vec2(1.3f, 0f); front.stunTimer = 5f
    back.pos = g.pos + Vec2(-1.6f, 0f); back.stunTimer = 5f
    assertTrue(g.useSkill(SkillSlot.ATTACK))
    assertTrue(front.hp < front.type.maxHp)
    assertEquals(back.type.maxHp.toFloat(), back.hp, 0.001f)
  }

  @Test fun judgmentLanceCostsManaAndHasACooldown() {
    val g = engine(HeroClass.PALADIN)
    g.walkTo(Vec2(26f, 20f))
    val boar = g.enemies.first { it.type.name == "BRIAR_BOAR" }
    g.parkEnemies(except = setOf(boar.id))
    boar.pos = g.pos + Vec2(4f, 0f); boar.stunTimer = 5f
    val mana = g.mana
    assertTrue(g.useSkill(SkillSlot.SKILL_1))
    assertTrue(boar.hp < boar.type.maxHp)
    assertEquals(mana - Skill.JUDGMENT_LANCE.manaCost, g.mana, 0.01f)
    assertFalse("on cooldown", g.useSkill(SkillSlot.SKILL_1))
  }

  @Test fun voidBoltPiercesThroughALine() {
    val g = engine(HeroClass.WARLOCK)
    g.walkTo(Vec2(26f, 20f))
    val (a, b) = g.enemies.filter { it.type.name == "BRIAR_BOAR" }.take(2)
    g.parkEnemies(except = setOf(a.id, b.id))
    a.pos = g.pos + Vec2(2f, 0f); a.stunTimer = 10f
    b.pos = g.pos + Vec2(4f, 0f); b.stunTimer = 10f
    assertTrue(g.useSkill(SkillSlot.ATTACK))
    repeat(60) { g.update(1 / 60f, Vec2.ZERO, false) }
    assertTrue(a.hp < a.type.maxHp)
    assertTrue(b.hp < b.type.maxHp)
  }

  @Test fun sanctuaryWardRetaliatesOnlyWhileStandingInIt() {
    val g = engine(HeroClass.PALADIN)
    g.walkTo(Vec2(26f, 20f))
    val rat = g.enemies.first { it.type.name == "BRIAR_RAT" }
    g.parkEnemies(except = setOf(rat.id))
    rat.pos = Vec2(70f, 30f); rat.stunTimer = 10f
    g.hurtHero(20f, rat)
    assertEquals("no ward, no retaliation", rat.type.maxHp.toFloat(), rat.hp, 0.01f)
    assertTrue(g.useSkill(SkillSlot.SKILL_2))
    assertTrue(g.inWard())
    g.hurtHero(20f, rat)
    assertTrue("struck back from the ward", rat.hp < rat.type.maxHp)
  }

  @Test fun flaskHealsAndRefillsOnKills() {
    val g = engine(HeroClass.PALADIN)
    g.walkTo(Vec2(26f, 20f))
    g.parkEnemies()
    g.hurtHero(80f, null)
    val before = g.hp
    assertTrue(g.drinkFlask())
    assertTrue(g.hp > before)
    assertEquals(Flask.MAX_CHARGES - 1, g.hero.flask.charges)
    val rats = g.enemies.filter { it.type.name == "BRIAR_RAT" }.take(Flask.KILLS_PER_CHARGE)
    rats.forEach { g.damageEnemy(it, Hit(9999f, false), lifeOnHit = false) }
    assertEquals(Flask.MAX_CHARGES, g.hero.flask.charges)
  }

  @Test fun killsGrantXpAndLevelUp() {
    val g = engine(HeroClass.WARLOCK)
    val boss = g.boss
    g.damageEnemy(boss, Hit(99_999f, false), lifeOnHit = false)
    assertEquals(AiState.DEAD, boss.state)
    assertTrue(g.hero.level > 1)
    assertTrue("boss drops loot", g.drops.count { it.item != null } >= 2)
  }

  @Test fun bossTelegraphsBeforeSlamming() {
    val g = engine(HeroClass.PALADIN)
    g.acceptQuest()
    assertTrue("the Root-Den opens once the quest is accepted", g.enterLair(Lair.ROOT_DEN))
    g.parkEnemies(except = setOf(g.boss.id))
    g.boss.stunTimer = 999f
    g.walkTo(g.world.lair(Lair.ROOT_DEN).bossHome + Vec2(-4f, 0f))
    val boss: Enemy = g.boss
    boss.stunTimer = 0f
    boss.state = AiState.CHASE
    boss.pos = g.pos + Vec2(2f, 0f)
    boss.specialTimer = 0f
    g.update(1 / 60f, Vec2.ZERO, false)
    assertEquals(AiState.WINDUP, boss.state)
    assertTrue(boss.telegraph() != null)
  }
}
