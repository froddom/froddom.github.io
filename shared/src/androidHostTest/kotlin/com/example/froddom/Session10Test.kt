package com.example.froddom

import com.example.froddom.domain.AffixType
import com.example.froddom.domain.HuntRegion
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.PassiveTree
import com.example.froddom.domain.Progression
import com.example.froddom.domain.QuestState
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.SideQuest
import com.example.froddom.domain.AbbeyQuestState
import com.example.froddom.domain.RegionQuest
import com.example.froddom.domain.Waystone
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hit
import com.example.froddom.engine.MonsterMod
import com.example.froddom.engine.MonsterRank
import com.example.froddom.engine.Zone
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Session 10: no mid-clear respawns, a slower Act I, tamer early power and a deadlier level gap. */
class Session10Test {

  private fun GameEngine.slay(e: com.example.froddom.engine.Enemy) = damageEnemy(e, Hit(1e7f, false), lifeOnHit = false)

  // ===================================================================== 1. No automatic respawns

  @Test fun normalsChampionsAndWardensNeverTimeBackIn() {
    val g = plainEngine(hero())
    g.park()
    val briar = g.enemies.filter { !it.minion && !it.type.isBoss && it.type.zone == Zone.BRIAR_HOLLOW }
    val rat = briar.first { it.type == EnemyType.BRIAR_RAT }
    val champ = briar.first { it.type == EnemyType.BRIAR_TOAD }.also { it.promote(MonsterRank.RARE, listOf(MonsterMod.EXTRA_FAST)) }
    val warden = briar.first { it.type.wardenKey != null }
    listOf(rat, champ, warden).forEach { g.slay(it) }
    listOf(rat, champ, warden).forEach { assertEquals(Float.POSITIVE_INFINITY, it.respawnTimer, 0f) }
    g.toTheHollow()
    g.idle(60 * 240) // 4 minutes in the region: past every old Session 6 window
    assertTrue("cleared creatures stay cleared", listOf(rat, champ, warden).none { it.alive })
  }

  @Test fun bossesKeepTheirTimerAndResetRegionStillRepopulates() {
    val g = plainEngine(hero())
    assertEquals(GameEngine.BOSS_RESPAWN, g.respawnDelay(g.enemies.first { it.type == EnemyType.GRIMFANG }), 0f)
    val rat = g.enemies.first { it.type == EnemyType.BRIAR_RAT }
    g.slay(rat)
    g.walk(g.world.waystoneArrival(Waystone.OAKHAVEN))
    assertTrue(g.resetRegion(HuntRegion.BRIAR_HOLLOW))
    assertTrue("Reset Region brings it back", rat.alive)
    g.slay(rat)
    g.rest()
    assertTrue("so does a campfire rest", rat.alive)
  }

  // ===================================================================== 2a. Paladin trims

  @Test fun paladinBurstAndSustainAreTrimmed() {
    assertEquals(0.75f, GameEngine.CRESCENT_DAMAGE, 1e-4f) // −25% (was 1.0)
    assertEquals(1.64f * 1.6f, GameEngine.LANCE_DAMAGE, 1e-4f) // −18% (was 2.0), then Session 64's +60%
    assertEquals(0.009f, GameEngine.WARD_HEAL, 1e-6f) // −25% (was 0.012)
    assertEquals(0.6f, GameEngine.WARD_RETALIATION, 1e-4f) // −25% (was 0.8)
  }

  // ===================================================================== 2b. XP pacing

  @Test fun earlyLevelsNeedTwentyPercentMoreXp() {
    for (lvl in 1..7) assertEquals((40 * lvl + 20 * lvl * lvl) * 6 / 5, Progression.xpToNext(lvl))
    for (lvl in 8..24) assertEquals(40 * lvl + 20 * lvl * lvl, Progression.xpToNext(lvl))
  }

  @Test fun questXpIsAboutAThirdLower() {
    val old = listOf(400, 1200, 4000, 9000, 260, 180, 400, 1000, 900, 1400, 1800, 1600, 3200)
    val now = listOf(QuestState.REWARD_XP, AbbeyQuestState.REWARD_XP) + RegionQuest.entries.map { it.rewardXp } +
      SideQuest.entries.filter { it != SideQuest.FIRST_STRIKE }.map { it.rewardXp } // Session 11's tutorial has no old value
    old.zip(now).forEach { (o, n) -> assertTrue("$o → $n", n.toFloat() / o in 0.63f..0.67f) }
  }

  @Test fun actOneCreaturesGiveLessXpLaterOnesDoNot() {
    assertEquals(0.65f, CombatEngine.xpScale(2), 0f)
    assertEquals(0.65f, CombatEngine.xpScale(6), 0f)
    assertEquals(1f, CombatEngine.xpScale(7), 0f) // Session 11: the Abbey's Lv 7 Rat-Knights are Act II, untrimmed
    val g = plainEngine(hero())
    val rat = g.enemies.first { it.type == EnemyType.BRIAR_RAT }
    val knight = g.enemies.first { it.type == EnemyType.ABBEY_RAT_KNIGHT }
    // Session 30: a third more packs, each creature worth a little less.
    assertEquals(6, g.killXp(rat)) // 12 × 0.65 × 0.82
    assertEquals((knight.xp * CombatEngine.WILD_PACK_XP).roundToInt(), g.killXp(knight))
  }

  /** A full Act I (every Briar creature incl. elites and the Warden, Thornrats, the quest and its 3 side quests) ends at Lv 5–6 (Session 29: with its cellar; was 4–5). */
  @Test fun aFullActOneEndsAroundLevelFive() {
    for (seed in listOf(1L, 7L, 42L)) {
      val g = GameEngine(hero(), seed = seed)
      var h = hero()
      g.enemies.filter { it.type.zone == Zone.BRIAR_HOLLOW && !it.pooled }.sortedBy { it.level }.forEach {
        h = h.gainXp((it.xp * CombatEngine.xpScale(it.level)).let { x -> Math.round(x) }).first
      }
      repeat(8) { h = h.gainXp(Math.round(EnemyType.BRIAR_RAT.xp * CombatEngine.xpScale(2) / 2)).first }
      listOf(QuestState.REWARD_XP, SideQuest.SCOUT_TAGS.rewardXp, SideQuest.SUPPLY_CRATES.rewardXp, SideQuest.CHAMPION_BOUNTY.rewardXp)
        .forEach { h = h.gainXp(it).first }
      assertTrue("seed $seed: Lv ${h.level}", h.level in 5..6)
    }
  }

  // ===================================================================== 2c. Affixes and drops

  @Test fun flatDamageAndHpRollsAreCutThirtyPercentAtLowAndMidLevels() {
    for (lvl in listOf(1, 5, 8, 12)) {
      assertEquals(0.7f, LootGenerator.coreAffixScale(AffixType.FLAT_DAMAGE, lvl), 1e-4f)
      assertEquals(0.7f, LootGenerator.coreAffixScale(AffixType.MAX_HP, lvl), 1e-4f)
    }
    assertEquals(0.85f, LootGenerator.coreAffixScale(AffixType.MAX_HP, 18), 1e-4f)
    assertEquals(1f, LootGenerator.coreAffixScale(AffixType.FLAT_DAMAGE, 24), 0f)
    assertEquals(1f, LootGenerator.coreAffixScale(AffixType.ARMOUR, 5), 0f)
    // An iLvl 6 Magic +Damage line now averages ~3.5 (was ~5).
    val gen = LootGenerator(Random(3))
    val avg = List(500) { gen.rollValue(AffixType.FLAT_DAMAGE, 6, Rarity.MAGIC) }.average()
    val expected = (2 + 6) * LootGenerator.AFFIX_SCALE * 0.7
    assertTrue("$avg vs $expected", avg in expected * 0.9..expected * 1.1)
  }

  @Test fun normalCreaturesDropAQuarterFewerItems() {
    assertEquals(0.41f, LootGenerator.CREATURE_DROP_RATE, 1e-4f)
  }

  // ===================================================================== 2d. Passive web

  @Test fun earlyPassiveNodesAreAboutAThirdWeaker() {
    assertEquals(9, PassiveTree.node("v8")!!.bonus.damagePct) // Radiant Fury, was +15%
    assertEquals(16, PassiveTree.node("v1")!!.bonus.maxHp) // Stout Heart, was +25
    assertEquals(10, PassiveTree.node("h2")!!.bonus.spellPowerPct) // Hexweaver, was +15%
    // Keystones are unchanged.
    assertEquals(30, PassiveTree.node("hk")!!.bonus.spellPowerPct)
    assertEquals(60, PassiveTree.node("gk")!!.bonus.maxHp)
  }

  // ===================================================================== 2e. Monster curve and level gap

  @Test fun monsterScalingKeepsClimbingThroughEveryAct() {
    assertEquals(1.6f, CombatEngine.levelHpScale(6), 1e-4f)
    assertEquals(1.64f, CombatEngine.levelHpScale(7), 1e-4f)
    assertEquals(1.96f, CombatEngine.levelHpScale(15), 1e-4f)
    assertEquals(1.75f, CombatEngine.levelDamageScale(15), 1e-4f)
    assertEquals(2.32f, CombatEngine.levelHpScale(24), 1e-4f)
    assertEquals(2.02f, CombatEngine.levelDamageScale(24), 1e-4f)
    (1..25).map { CombatEngine.levelHpScale(it) }.zipWithNext().forEach { (a, b) -> assertTrue(b >= a) }
    assertTrue("the Abbot outgrows Grimfang's ×1.6", EnemyType.ABBOT_HOLLOWBONE.maxHp > EnemyType.ABBOT_HOLLOWBONE.baseHp * 1.6f)
  }

  @Test fun fiveLevelsUnderIsGenuinelyPerilous() {
    // +2 is unchanged from Session 4; every level from +3 adds another 12% each way.
    assertEquals(1.15f, CombatEngine.gapDamageTaken(7, 5), 1e-4f)
    assertEquals(0.92f, CombatEngine.gapDamageDealt(7, 5), 1e-4f)
    assertEquals(1.96f, CombatEngine.gapDamageTaken(10, 5), 1e-4f) // was ×1.6
    assertEquals(0.32f, CombatEngine.gapDamageDealt(10, 5), 1e-4f) // was ×0.68
    assertEquals(CombatEngine.GAP_DAMAGE_TAKEN_MAX, CombatEngine.gapDamageTaken(20, 5), 0f)
    assertEquals(CombatEngine.GAP_DAMAGE_DEALT_MIN, CombatEngine.gapDamageDealt(20, 5), 0f)
    // In the engine: Session 11 lowered the Abbey to Lv 7, so a Lv 5 hero fresh from Act I meets its Rat-Knights
    // right at the +2 sweet spot (was Lv 9: ×0.52).
    val g = plainEngine(veteranHero(level = 5))
    val knight = g.enemies.first { it.type == EnemyType.ABBEY_RAT_KNIGHT }
    assertEquals(0.92f, CombatEngine.gapDamageDealt(knight.level, g.hero.level), 1e-4f)
    assertFalse(CombatEngine.underLeveled(knight.level, 6))
  }
}
