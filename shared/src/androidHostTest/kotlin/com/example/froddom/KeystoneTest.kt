package com.example.froddom

import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.Keystone
import com.example.froddom.domain.PassiveTree
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.Skill
import com.example.froddom.domain.SkillSlot
import com.example.froddom.domain.Slot
import com.example.froddom.domain.Stats
import com.example.froddom.engine.AiState
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hit
import com.example.froddom.engine.MonsterMod
import com.example.froddom.engine.MonsterRank
import com.example.froddom.engine.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeystoneTest {

  private fun HeroState.with(k: Keystone) = copy(passives = passives + k.nodeId)

  @Test fun fourMajorKeystonesCapTheInnerWebsCorners() {
    val inner = Keystone.entries.filter { it.rival == null }
    assertEquals(4, inner.size)
    inner.forEach { k ->
      val node = PassiveTree.node(k.nodeId)!!
      assertEquals(k, node.keystone)
      assertTrue("${k.name} sits in a corner", (node.x < 0.1f || node.x > 0.9f) && (node.y < 0.1f || node.y > 0.9f))
      // Distance from the nearest root: the keystone is a real commitment.
      val roots = PassiveTree.nodes.filter { it.root }.map { it.id }.toSet()
      var frontier = roots
      val seen = roots.toMutableSet()
      var steps = 0
      while (k.nodeId !in frontier) {
        frontier = frontier.flatMap { PassiveTree.neighbours(it) }.filter { seen.add(it) }.toSet()
        steps++
      }
      assertTrue("${k.name} is $steps steps out", steps >= 4)
    }
    assertEquals(setOf("Iron Stuffing", "Eldritch Overcharge", "Righteous Bulwark", "Swift Scavenger"), inner.map { it.displayName }.toSet())
    // Reachable by allocation along the links.
    var h = hero(level = 20)
    for (id in listOf("g1", "g2", "g4", "g8", "gk")) h = h.allocate(id) ?: error("couldn't take $id")
    assertEquals(setOf(Keystone.IRON_STUFFING), h.keystones)
  }

  @Test fun ironStuffingTakesLessFromEveryHitAndShrugsOffChill() {
    val plain = plainEngine(hero(HeroClass.TEDDY_GUARDIAN, 5), seed = 3)
    val iron = plainEngine(hero(HeroClass.TEDDY_GUARDIAN, 5).with(Keystone.IRON_STUFFING), seed = 3)
    val chiller = iron.enemies.first { it.type == EnemyType.BRIAR_RAT }.also { it.promote(MonsterRank.MAGIC, listOf(MonsterMod.CHILLING)) }
    val a = plain.hp
    plain.hurtHero(30f, null)
    val b = iron.hp
    iron.hurtHero(30f, chiller)
    assertEquals((a - plain.hp) * Keystone.IRON_DAMAGE_TAKEN, b - iron.hp, 0.01f)
    assertFalse("immune to Chill", iron.chilled)
    assertTrue("the drawback: slower", iron.heroMoveSpeed() < plain.heroMoveSpeed())
  }

  @Test fun righteousBulwarkBlocksHealAndHurlTheBlowBack() {
    val wall = Item(1, "Wall", Slot.OFF_HAND, Rarity.NORMAL, 1, Stats(blockChance = 100), emptyList())
    val g = plainEngine(hero(level = 8).with(Keystone.RIGHTEOUS_BULWARK).copy(bag = listOf(wall)), seed = 5)
    g.equip(wall)
    g.toTheHollow()
    val rat = g.enemies.first { it.type == EnemyType.BRIAR_RAT }
    rat.stunTimer = 999f
    rat.pos = g.pos + Vec2(1f, 0f)
    // Wear the hero down a little first.
    repeat(40) { if (g.hp > g.stats.maxHp * 0.6f) g.hurtHero(25f, null) }
    assertTrue(g.hp < g.stats.maxHp)
    var sawBlock = false
    repeat(40) {
      if (sawBlock) return@repeat
      val hp = g.hp
      val ratHp = rat.hp
      g.hurtHero(12f, rat)
      if (rat.hp < ratHp) {
        sawBlock = true
        assertEquals("the whole blow comes back", 12f, ratHp - rat.hp, 0.01f)
        assertTrue("and the block heals", g.hp > hp)
      }
    }
    assertTrue(sawBlock)
  }

  @Test fun eldritchOverchargeHitsHarderAboveHalfManaButCostsMore() {
    val skill = Skill.SOUL_SIPHON
    val focus = Item(1, "Focus", Slot.AMULET, Rarity.NORMAL, 1, Stats(spellPowerPct = 30), emptyList())
    fun siphon(h: HeroState): Pair<GameEngine, Float> {
      val g = plainEngine(h, seed = 11)
      if (h.bag.isNotEmpty()) g.equip(h.bag.first())
      g.toTheHollow()
      val boar = g.enemies.first { it.type == EnemyType.BRIAR_BOAR }
      boar.pos = g.pos + Vec2(1.2f, 0f)
      boar.state = AiState.IDLE
      val before = boar.hp
      assertTrue(g.useSkill(SkillSlot.SKILL_2))
      return g to (before - boar.hp)
    }
    // Same spell power either way (the keystone node grants +30%), so only the Overcharge differs.
    val (plain, plainDmg) = siphon(hero(HeroClass.WARLOCK, 6).copy(bag = listOf(focus)))
    val (over, overDmg) = siphon(hero(HeroClass.WARLOCK, 6).with(Keystone.ELDRITCH_OVERCHARGE))
    assertEquals(plain.stats.spellPowerPct, over.stats.spellPowerPct)
    assertEquals(plainDmg * Keystone.OVERCHARGE_DAMAGE, overDmg, 0.05f)
    assertEquals(skill.manaCost, plain.manaCost(skill))
    assertEquals(54, over.manaCost(skill)) // Session 6: Soul Siphon costs 36 (×1.5)
  }

  @Test fun swiftScavengerReachesFurtherAndSprintsAfterKills() {
    val plain = plainEngine(hero(level = 4))
    val scav = plainEngine(hero(level = 4).with(Keystone.SWIFT_SCAVENGER))
    assertEquals(plain.currencyPickupRadius() * Keystone.SCAVENGER_PICKUP, scav.currencyPickupRadius(), 0.001f)
    scav.toTheHollow()
    val calm = scav.heroMoveSpeed()
    scav.damageEnemy(scav.enemies.first { !it.type.isBoss }, Hit(1e6f, false), lifeOnHit = false)
    assertTrue(scav.hasteTimer > 0f)
    assertTrue(scav.heroMoveSpeed() > calm)
    scav.idle((Keystone.SCAVENGER_HASTE_SECONDS * 60).toInt() + 3)
    assertEquals(calm, scav.heroMoveSpeed(), 0.001f)
    // Gold two tiles away flies in for the Scavenger only.
    val gold = scav.drops.firstOrNull { it.gold > 0 }
    if (gold != null) scav.drops.remove(gold)
    val before = scav.hero.gold
    scav.drops += com.example.froddom.engine.LootDrop(999, scav.pos + Vec2(2f, 0f), null, gold = 40)
    scav.idle(30)
    assertEquals(before + 40, scav.hero.gold)
  }
}
