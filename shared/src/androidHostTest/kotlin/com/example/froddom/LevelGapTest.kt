package com.example.froddom

import com.example.froddom.engine.AiState
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.Hit
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.Zone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 4: tougher Abbey creatures, armour, and Level-Gap combat scaling. */
class LevelGapTest {

  @Test fun gapScalingStartsTwoLevelsUpAndIsCapped() {
    for (gap in -5..1) {
      assertEquals(1f, CombatEngine.gapDamageTaken(10 + gap, 10), 0f)
      assertEquals(1f, CombatEngine.gapDamageDealt(10 + gap, 10), 0f)
      assertFalse(CombatEngine.underLeveled(10 + gap, 10))
    }
    assertTrue(CombatEngine.underLeveled(12, 10))
    assertEquals(1.15f, CombatEngine.gapDamageTaken(12, 10), 1e-4f)
    assertEquals(0.92f, CombatEngine.gapDamageDealt(12, 10), 1e-4f)
    // Session 10: from +3 each level adds another 12% both ways (+5: ×1.96 taken, ×0.32 dealt; was ×1.6 / ×0.68).
    assertEquals(1.42f, CombatEngine.gapDamageTaken(13, 10), 1e-4f)
    assertEquals(0.72f, CombatEngine.gapDamageDealt(13, 10), 1e-4f)
    assertEquals(1.96f, CombatEngine.gapDamageTaken(15, 10), 1e-4f)
    assertEquals(0.32f, CombatEngine.gapDamageDealt(15, 10), 1e-4f)
    // Each extra level hurts more, until the caps.
    (2..30).map { CombatEngine.gapDamageTaken(it, 0) }.zipWithNext().forEach { (a, b) -> assertTrue(b >= a) }
    assertEquals(CombatEngine.GAP_DAMAGE_TAKEN_MAX, CombatEngine.gapDamageTaken(40, 1), 0f)
    assertEquals(CombatEngine.GAP_DAMAGE_DEALT_MIN, CombatEngine.gapDamageDealt(40, 1), 0f)
  }

  @Test fun theAbbeyIsTougherThanBefore() {
    val crypt = EnemyType.entries.filter { it.zone == Zone.SUNKEN_CRYPTS && !it.isBoss }
    crypt.forEach {
      assertTrue("${it.name} wears armour", it.armour > 0)
      assertTrue("${it.name} is in the Act II band", it.level in com.example.froddom.domain.ActPacing.ACT_II.first until com.example.froddom.domain.ActPacing.ACT_II.last)
    }
    // Session 3 values: Rat-Knight 175/16, Wraith 120/18, Gargoyle 340/30, Abbot 2600/20.
    assertTrue(EnemyType.ABBEY_RAT_KNIGHT.maxHp > 175 && EnemyType.ABBEY_RAT_KNIGHT.damage > 16)
    assertTrue(EnemyType.CANDLE_WRAITH.maxHp > 120 && EnemyType.CANDLE_WRAITH.damage > 18)
    assertTrue(EnemyType.STONE_GARGOYLE.maxHp > 340 && EnemyType.STONE_GARGOYLE.damage > 30)
    assertTrue(EnemyType.ABBOT_HOLLOWBONE.maxHp > 2600 && EnemyType.ABBOT_HOLLOWBONE.damage > 20)
    assertTrue("Briar creatures stay unarmoured", EnemyType.entries.filter { it.zone == Zone.BRIAR_HOLLOW }.all { it.armour == 0 })
  }

  @Test fun armourSoaksTheHerosHits() {
    val g = plainEngine(veteranHero(level = 13))
    val knight = g.enemies.first { it.type == EnemyType.ABBEY_RAT_KNIGHT }
    val rat = g.enemies.first { it.type == EnemyType.BRIAR_RAT }
    val hpK = knight.hp
    g.damageEnemy(knight, Hit(30f, false), lifeOnHit = false)
    assertEquals(CombatEngine.mitigate(30f, EnemyType.ABBEY_RAT_KNIGHT.armour), hpK - knight.hp, 1e-3f)
    assertTrue(hpK - knight.hp < 30f)
    val hpR = rat.hp
    g.damageEnemy(rat, Hit(20f, false), lifeOnHit = false)
    assertEquals("no armour, no gap", 20f, hpR - rat.hp, 1e-3f)
  }

  @Test fun underLeveledHeroesDealLessAndTakeMore() {
    val gargoyle = EnemyType.STONE_GARGOYLE // Lv 11 (Session 11; was 13)
    val lvl = gargoyle.level
    val low = plainEngine(veteranHero(level = lvl - 5))
    val even = plainEngine(veteranHero(level = lvl))
    val a = low.enemies.first { it.type == gargoyle }
    val b = even.enemies.first { it.type == gargoyle }
    low.damageEnemy(a, Hit(100f, false), false)
    even.damageEnemy(b, Hit(100f, false), false)
    val dealtLow = a.maxHp - a.hp
    val dealtEven = b.maxHp - b.hp
    assertEquals(CombatEngine.mitigate(100f * CombatEngine.gapDamageDealt(lvl, lvl - 5), gargoyle.armour), dealtLow, 1e-3f)
    assertTrue("a hero 5 levels under chips less off the gargoyle", dealtLow < dealtEven)

    // Same raw hit from the same creature: the under-levelled hero loses more (armour aside).
    fun taken(level: Int): Float {
      val g = plainEngine(veteranHero(level = level).copy(equipment = com.example.froddom.domain.Equipment()))
      g.toTheHollow()
      val e = g.enemies.first { it.type == gargoyle }
      val before = g.hp
      g.hurtHero(10f, e)
      return before - g.hp
    }
    assertTrue(taken(lvl - 4) > taken(lvl) * 1.3f)
  }

  @Test fun theHudFlagsDangerNearHighLevelCreatures() {
    // Session 11: the Abbey opens at Lv 7, so its floor alone warns a Lv 4 hero (3 under).
    val g = plainEngine(veteranHero(level = 4))
    assertEquals("safe in town", 0, g.dangerGap())
    assertTrue(g.enterCrypts())
    assertTrue("the Abbey's floor level alone is a warning at Lv 4", g.underLeveled)
    assertTrue(g.dangerGap() >= 3)

    val vet = plainEngine(veteranHero(level = 15))
    assertTrue(vet.enterCrypts())
    assertFalse("a Lv 15 hero is fine down here", vet.underLeveled)

    // In the Hollow, a high-level creature wandering close flips the warning on.
    val h = plainEngine(veteranHero(level = 4))
    h.toTheHollow()
    assertFalse(h.underLeveled)
    val gargoyle = h.enemies.first { it.type == EnemyType.STONE_GARGOYLE }
    gargoyle.pos = h.pos + Vec2(3f, 0f) // (pretend it climbed out of the crypt)
    gargoyle.state = AiState.IDLE
    assertEquals(h.zone, h.world.zoneAt(gargoyle.pos))
    assertTrue(h.underLeveled)
  }
}
