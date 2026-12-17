package com.example.froddom

import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.OrbCrafting
import com.example.froddom.engine.AiState
import com.example.froddom.engine.AttackKind
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hit
import com.example.froddom.engine.Lair
import com.example.froddom.engine.Zone
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 5 real-device tuning: lethal boss rings, glass-cannon Warlock, early melee trim, loot and orb scarcity. */
class Session5BalanceTest {

  /** Every telegraphed ring, its boss, and its Session 4 multiplier of the boss's base damage. */
  private val rings = listOf(
    Triple(EnemyType.GRIMFANG, AttackKind.BLIGHT_SLAM, 2.6f),
    Triple(EnemyType.ABBOT_HOLLOWBONE, AttackKind.BONE_NOVA, 2.2f),
    Triple(EnemyType.ABBOT_HOLLOWBONE, AttackKind.SHADOW_SLAM, 2.8f),
    Triple(EnemyType.FOREMAN_IRONWHISKER, AttackKind.SCRAP_VORTEX, 2.5f), // Session 11: replaced the Steam Vent
    Triple(EnemyType.FOREMAN_IRONWHISKER, AttackKind.SLAG_BARRAGE, 2.2f),
    Triple(EnemyType.INQUISITOR_VANE, AttackKind.RADIANT_NOVA, 2.2f),
    Triple(EnemyType.INQUISITOR_VANE, AttackKind.JUDGEMENT, 2.8f),
  )

  // ---------------------------------------------------------------- boss rings

  @Test fun bossRingsHitAtLeast2point2TimesHarderThanBefore() {
    for ((boss, kind, old) in rings) {
      // Against the bosses' Session 4 damage stat (Session 8's level scaling only grows `damage`).
      val now = CombatEngine.bossSlamHit(kind, boss.level)
      assertTrue("$kind: $now vs ${boss.baseDamage * old}", now >= boss.baseDamage * old * 2.2f)
    }
  }

  @Test fun bossRingsTake65to80PercentOfAnOnLevelHero() {
    for ((boss, kind, _) in rings) {
      val h = hero(HeroClass.PALADIN, boss.level)
      val dealt = CombatEngine.mitigate(CombatEngine.bossSlamHit(kind, boss.level), h.stats.armour)
      val share = dealt / h.stats.maxHp
      assertTrue("$kind lands for ${(share * 100).toInt()}% of an on-level hero", share in 0.65f..0.80f)
    }
    // The glass-cannon Warlock can't take one at all; the tanky Guardian survives one, not two.
    for ((boss, kind, _) in rings) {
      val raw = CombatEngine.bossSlamHit(kind, boss.level)
      val w = hero(HeroClass.WARLOCK, boss.level).stats
      assertTrue("$kind one-shots an on-level Warlock", CombatEngine.mitigate(raw, w.armour) >= w.maxHp)
      val t = hero(HeroClass.TEDDY_GUARDIAN, boss.level).stats
      val onTeddy = CombatEngine.mitigate(raw, t.armour)
      assertTrue("$kind: Guardian survives one", onTeddy < t.maxHp && onTeddy * 2 >= t.maxHp)
    }
    // Basic bites and the lunge are not rings.
    assertEquals(null, CombatEngine.bossSlamShare(AttackKind.BITE))
    assertEquals(null, CombatEngine.bossSlamShare(AttackKind.LUNGE))
  }

  @Test fun grimfangsSlamLandsInTheEngineAndADashDodgesIt() {
    fun slamOnce(dodge: Boolean): Float {
      val g = plainEngine(hero(level = 6))
      g.acceptQuest()
      assertTrue(g.enterLair(Lair.ROOT_DEN))
      g.park(except = setOf(g.boss.id))
      val b = g.boss
      b.pos = g.pos + com.example.froddom.engine.Vec2(1.5f, 0f)
      b.stunTimer = 0f
      b.pendingAttack = AttackKind.BLIGHT_SLAM
      b.pendingTarget = g.pos
      b.state = AiState.WINDUP
      b.windupTimer = 0.01f
      if (dodge) g.useSkill(com.example.froddom.domain.SkillSlot.DASH)
      val before = g.hp
      g.idle(2)
      return before - g.hp
    }
    val h = hero(level = 6).stats
    val taken = slamOnce(dodge = false)
    assertEquals(CombatEngine.mitigate(CombatEngine.bossSlamHit(AttackKind.BLIGHT_SLAM, 6), h.armour), taken, 1f)
    assertTrue("over 65% of the hero's HP", taken >= 0.65f * h.maxHp)
    assertEquals("Paw-Step Dash's invulnerability dodges it", 0f, slamOnce(dodge = true), 0.01f)
  }

  // ---------------------------------------------------------------- heroes

  @Test fun theMoleWarlockIsAGlassCannon() {
    val w = HeroClass.WARLOCK
    assertEquals(63, w.baseStats.maxHp) // was 90
    assertEquals(6, w.hpPerLevel) // was 9
    for (lvl in listOf(1, 10, 25)) {
      val old = 90 + 9 * (lvl - 1)
      val now = hero(HeroClass.WARLOCK, lvl).stats.maxHp
      assertTrue("Lv $lvl: $now vs $old", now <= old * 0.72f && now >= old * 0.66f)
      assertTrue(now * 2 < hero(HeroClass.PALADIN, lvl).stats.maxHp)
    }
    // Session 6 tightened the mana well (see Session6Test); the damage is untouched.
    assertEquals(78, w.baseStats.maxMana)
    assertEquals(10, w.baseDamage)
  }

  @Test fun earlyMeleeHitsAreTrimmedAbout20Percent() {
    assertEquals(9, HeroClass.PALADIN.baseDamage) // was 11
    assertEquals(8, HeroClass.TEDDY_GUARDIAN.baseDamage) // was 10
    for ((cls, old) in listOf(HeroClass.PALADIN to 11, HeroClass.TEDDY_GUARDIAN to 10)) {
      val ratio = cls.baseDamage.toFloat() / old
      assertTrue("${cls.name} trimmed by ~20%", ratio in 0.78f..0.84f)
      // A level-1 basic hit (best non-crit roll) no longer kills a Thornrat outright.
      val h = hero(cls, 1)
      val best = CombatEngine.heroHit(h.stats.copy(critChance = 0), cls, cls.baseDamage, 1f, Random(0)).amount / 0.9f * 1.1f
      assertTrue("${cls.name}: $best", best * 3 < EnemyType.BRIAR_RAT.maxHp)
    }
  }

  // ---------------------------------------------------------------- loot

  @Test fun normalCreaturesDrop45PercentFewerItems() {
    // Session 10 trimmed it another 25% (0.55 → 0.41): 59% fewer than before Session 5.
    assertEquals(0.41f, LootGenerator.CREATURE_DROP_RATE, 0.001f)
    val g = plainEngine(hero(level = 3), seed = 11L)
    g.park()
    // Normal creatures only: the Wing Warden (Session 8) is a Named Rare with guaranteed champion spoils.
    val rats = g.enemies.filter { it.type.zone == Zone.BRIAR_HOLLOW && !it.type.isBoss && it.type.wardenKey == null }
    var kills = 0
    repeat(60) {
      for (e in rats) {
        e.reset(); e.stunTimer = 999f
        g.damageEnemy(e, Hit(1e6f, false), lifeOnHit = false)
        kills++
      }
    }
    val items = g.drops.count { it.item != null }
    val oldExpected = rats.sumOf { it.type.lootChance.toDouble() } * 60
    val newExpected = oldExpected * LootGenerator.CREATURE_DROP_RATE
    assertTrue("$items items from $kills kills (old ≈ ${oldExpected.toInt()}, new ≈ ${newExpected.toInt()})",
      items > newExpected * 0.8 && items < newExpected * 1.25 && items < oldExpected * 0.7)
  }

  @Test fun orbsFollowAScarcityCurve() {
    val w = CraftOrb.entries.associateWith { it.dropWeight }
    assertTrue(w.getValue(CraftOrb.TRANSMUTATION) > w.getValue(CraftOrb.ALTERATION))
    assertTrue(w.getValue(CraftOrb.ALTERATION) > w.getValue(CraftOrb.REGAL))
    assertTrue(w.getValue(CraftOrb.REGAL) > w.getValue(CraftOrb.CHAOS))
    assertTrue(w.getValue(CraftOrb.CHAOS) > w.getValue(CraftOrb.EXALT))

    val loot = LootGenerator(Random(5))
    val n = 50_000
    val counts = CraftOrb.entries.associateWith { 0 }.toMutableMap()
    repeat(n) { val o = OrbCrafting.randomOrb(loot); counts[o] = counts.getValue(o) + 1 }
    fun pct(o: CraftOrb) = counts.getValue(o) * 100f / n
    assertTrue("crafting staples stay common", pct(CraftOrb.TRANSMUTATION) + pct(CraftOrb.ALTERATION) >= 80f)
    assertTrue("Regal is uncommon: ${pct(CraftOrb.REGAL)}", pct(CraftOrb.REGAL) in 6f..12f)
    assertTrue("Chaos is scarce: ${pct(CraftOrb.CHAOS)}", pct(CraftOrb.CHAOS) in 2f..6f)
    assertTrue("Exalt is a trophy: ${pct(CraftOrb.EXALT)}", pct(CraftOrb.EXALT) in 0.4f..1.6f)
  }

  @Test fun exaltsComeMainlyFromRareChampionsAndBosses() {
    val loot = LootGenerator(Random(9))
    val n = 20_000
    val rare = (1..n).count { OrbCrafting.trophyExalt(loot, boss = false) } / n.toFloat()
    val boss = (1..n).count { OrbCrafting.trophyExalt(loot, boss = true) } / n.toFloat()
    assertEquals(OrbCrafting.RARE_EXALT_CHANCE, rare, 0.01f)
    assertEquals(OrbCrafting.BOSS_EXALT_CHANCE, boss, 0.015f)
    // A normal creature's random orb (4–7% orb chance, 1% Exalt) is ~100× less likely to be an Exalt than a Rare's bonus roll.
    val normalKill = GameEngine.CRYPT_ORB_CHANCE * CraftOrb.EXALT.dropWeight / CraftOrb.entries.sumOf { it.dropWeight }
    assertTrue(OrbCrafting.RARE_EXALT_CHANCE > normalKill * 50)
    // Garrick charges a trophy price for one.
    assertTrue(CraftOrb.EXALT.shardPrice >= 60)
  }
}
