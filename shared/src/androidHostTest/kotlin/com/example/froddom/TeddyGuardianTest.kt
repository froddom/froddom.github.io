package com.example.froddom

import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.NameGenerator
import com.example.froddom.domain.PassiveBranch
import com.example.froddom.domain.PassiveTree
import com.example.froddom.domain.Skill
import com.example.froddom.domain.SkillSlot
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Vec2
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TeddyGuardianTest {

  private fun bear() = GameEngine(HeroState(HeroProfile.create("", HeroClass.TEDDY_GUARDIAN)), seed = 9L, championOdds = ChampionOdds.NONE)

  private fun GameEngine.walkTo(target: Vec2) {
    repeat(2000) {
      val d = target - pos
      if (d.length < 0.15f) return
      update(1 / 60f, d.normalized(), attackHeld = false)
    }
  }

  private fun GameEngine.parkEnemies(except: Set<Int> = emptySet()) {
    enemies.forEach { if (it.id !in except) { it.pos = Vec2(70f, 36f); it.stunTimer = 999f } }
  }

  private fun GameEngine.boars() = enemies.filter { it.type == EnemyType.BRIAR_BOAR }

  @Test fun beariumHasTheTeddyKitAndNames() {
    val cls = HeroClass.TEDDY_GUARDIAN
    assertEquals("Bearium", HeroProfile.create("  ", cls).name)
    assertEquals(listOf(Skill.HEAVY_PAW_SMASH, Skill.FLUFF_CYCLONE, Skill.STUFFING_ROAR, Skill.BELLY_FLOP_LEAP), cls.skills)
    SkillSlot.entries.forEach { assertEquals(it, cls.skill(it).slot) }
    assertFalse("melee: scales with attack speed", cls.isCaster)
    assertTrue("tankiest base HP", cls.baseStats.maxHp > HeroClass.PALADIN.baseStats.maxHp)
    val names = List(60) { NameGenerator.nextFor(cls, Random(it)) }.toSet()
    assertEquals(NameGenerator.TEDDY_NAMES.toSet(), names)
    listOf("Sir Buttons", "Patchwork Pete", "Captain Cuddles", "Major Fluff", "Lady Thimble").forEach {
      assertTrue(it in NameGenerator.TEDDY_NAMES)
      assertEquals(it, HeroProfile.create(it, cls).name)
    }
  }

  @Test fun heavyPawSmashHitsInFrontAndKnocksBack() {
    val g = bear()
    g.walkTo(Vec2(26f, 20f))
    val (front, back) = g.boars().take(2)
    g.parkEnemies(except = setOf(front.id, back.id))
    front.pos = g.pos + Vec2(1.2f, 0f); front.stunTimer = 5f
    back.pos = g.pos + Vec2(-1.6f, 0f); back.stunTimer = 5f
    val before = front.pos.dist(g.pos)
    assertTrue(g.useSkill(SkillSlot.ATTACK))
    assertTrue(front.hp < front.type.maxHp)
    assertTrue("knocked back", front.pos.dist(g.pos) > before + 0.3f)
    assertEquals(back.type.maxHp.toFloat(), back.hp, 0.001f)
  }

  @Test fun fluffCycloneShredsRepeatedlyWhileTheBearMoves() {
    val g = bear()
    g.walkTo(Vec2(26f, 20f))
    val (a, b) = g.boars().take(2)
    g.parkEnemies(except = setOf(a.id, b.id))
    a.pos = g.pos + Vec2(1.0f, 0f); a.stunTimer = 99f
    b.pos = g.pos + Vec2(0f, 4.5f); b.stunTimer = 99f
    val start = g.pos
    assertFalse("no Rage, no Cyclone", g.useSkill(SkillSlot.SKILL_1))
    repeat(2) { g.hurtHero(40f, null) } // taking hits stokes Stuffing Rage
    assertTrue(g.rage >= Skill.FLUFF_CYCLONE.rageCost)
    assertTrue(g.useSkill(SkillSlot.SKILL_1))
    assertEquals("the Cyclone spends all the Rage", 0f, g.rage, 0.01f)
    assertFalse("no basic attacks mid-spin", g.useSkill(SkillSlot.ATTACK))
    // Spin in place for a second, then steer south onto the second boar.
    repeat(60) { g.update(1 / 60f, Vec2.ZERO, false) }
    val afterFirstSecond = a.hp
    assertTrue("several pulses landed on A", a.type.maxHp - afterFirstSecond > 2 * 0.6f * 8f * 1.1f)
    repeat(90) { g.update(1 / 60f, Vec2(0f, 1f), false) }
    assertTrue("the bear moved while spinning", g.pos.dist(start) > 3f)
    assertTrue("B was caught by the moving cyclone", b.hp < b.type.maxHp)
    repeat(60) { g.update(1 / 60f, Vec2.ZERO, false) }
    assertEquals(0f, g.cycloneTimer, 0.0001f)
  }

  @Test fun stuffingRoarShieldAbsorbsDamage() {
    val g = bear()
    g.walkTo(Vec2(26f, 20f))
    g.parkEnemies()
    g.hurtHero(90f, null)
    assertTrue(g.useSkill(SkillSlot.SKILL_2))
    assertEquals(g.stats.maxHp * GameEngine.ROAR_SHIELD, g.shield, 0.01f)
    val hp = g.hp
    val shield = g.shield
    g.hurtHero(20f, null)
    assertEquals("the shield took it all", hp, g.hp, 0.001f)
    assertTrue(g.shield < shield)
    // The shield fades after its duration.
    repeat((GameEngine.ROAR_DURATION * 60).toInt() + 5) { g.update(1 / 60f, Vec2.ZERO, false) }
    assertEquals(0f, g.shield, 0.0001f)
  }

  @Test fun bellyFlopLeapIsUntouchableAndStunsWhereItLands() {
    val g = bear()
    g.walkTo(Vec2(26f, 20f))
    g.update(1 / 60f, Vec2(1f, 0f), false) // face east
    val boar = g.boars().first()
    g.parkEnemies(except = setOf(boar.id))
    boar.pos = g.pos + Vec2(GameEngine.LEAP_DISTANCE + 0.6f, 0f)
    boar.stunTimer = 0f
    val start = g.pos
    assertTrue(g.useSkill(SkillSlot.DASH))
    assertNotNull(g.leapProgress)
    val hp = g.hp
    g.hurtHero(50f, null)
    assertEquals("airborne: dodged", hp, g.hp, 0.001f)
    repeat(40) { g.update(1 / 60f, Vec2.ZERO, false) }
    assertNull(g.leapProgress)
    assertTrue("leapt forward", g.pos.x - start.x > GameEngine.LEAP_DISTANCE - 0.6f)
    assertTrue("landing hurt the boar", boar.hp < boar.type.maxHp)
    assertTrue("and stunned it", boar.stunTimer > 0f)
  }

  @Test fun stuffingAndGritIsTheFourthBranch() {
    val stuffing = PassiveTree.nodes.filter { it.branch == PassiveBranch.STUFFING }
    assertEquals(listOf("g1", "g2", "g3", "g4", "g5", "g6", "g7", "g8", "gk"), stuffing.map { it.id })
    assertEquals("Stuffing & Grit", PassiveBranch.STUFFING.displayName)
    val h = HeroState(HeroProfile.create("", HeroClass.TEDDY_GUARDIAN), level = 4)
    assertNull("g4 needs a path", h.allocate("g4"))
    val after = h.allocate("g1")!!.allocate("g2")!!.allocate("g4")!!
    assertEquals(h.stats.maxHp + 20 + 7 + 33, after.stats.maxHp) // Session 10 values
    assertEquals(h.stats.armour + 9 + 7, after.stats.armour)
    assertEquals(0, after.unspentPoints)
    assertTrue("linked to neighbouring branches", PassiveTree.neighbours("g1").containsAll(listOf("h1", "s1")))
  }
}
