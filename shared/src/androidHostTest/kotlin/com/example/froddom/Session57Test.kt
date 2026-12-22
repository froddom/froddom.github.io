package com.example.froddom

import com.example.froddom.domain.Act2State
import com.example.froddom.domain.Affix
import com.example.froddom.domain.AffixType
import com.example.froddom.domain.Blacksmith
import com.example.froddom.domain.CrownRunes
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RegionQuestState
import com.example.froddom.domain.RiftBiome
import com.example.froddom.domain.RiftPlan
import com.example.froddom.domain.RiftState
import com.example.froddom.domain.Rifts
import com.example.froddom.domain.Slot
import com.example.froddom.domain.StoryState
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hit
import com.example.froddom.engine.ObstacleKind
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.WallPropKind
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import com.example.froddom.ui.NO_RUNES_HINT
import com.example.froddom.ui.affixLines
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.random.Random

/** Session 57: Rift XP and its level ceilings, rarer early Crown-Runes, tempered affix ranges, and the rock behind the Lantern-Hold's mine workings. */
class Session57Test {
  private val done = RegionQuestState(QuestStage.COMPLETE, 16, true)

  private fun crowned(level: Int): HeroState = endgameHero(level).copy(
    foundryQuest = done, highroadQuest = done, story = StoryState(crownReforged = true), rift = RiftState(highestTier = 8), act2 = Act2State(vesperaSlain = true),
  )

  private fun inRift(level: Int, tier: Int): GameEngine {
    val g = GameEngine(crowned(level), seed = 7)
    g.placeHero(g.world.riftStone + Vec2(0f, 1.2f))
    g.offerRift(tier)
    assertTrue(g.openRift())
    return g
  }

  // ============================================================== 1. Rift XP

  @Test fun everyTierHasItsLevelCeiling() {
    assertEquals(listOf(19, 20, 21, 22, 25, 27, 29, 31), (1..8).map { Rifts.levelCeiling(it) })
  }

  @Test fun riftXpIsFortyPercentLessAnotherFortyForEachLevelAboveTheCeiling() {
    for (t in 1..8) {
      val top = Rifts.levelCeiling(t)
      for (l in 1..top) assertEquals("Tier $t at Lv $l", 0.4f, Rifts.xpScale(l, t), 1e-6f)
      for ((over, kept) in listOf(1 to 0.6f, 2 to 0.2f, 3 to 0.05f, 4 to 0.05f, 10 to 0.05f)) {
        assertEquals("Tier $t, $over above", 0.4f * kept, Rifts.xpScale(top + over, t), 1e-6f)
      }
    }
  }

  @Test fun creaturesAndGuardiansBothPayTheScaledXp() {
    for ((level, kept) in listOf(21 to 1f, 22 to 0.6f, 23 to 0.2f, 24 to 0.05f, 28 to 0.05f)) {
      val g = inRift(level, 3)
      g.addRiftProgress(g.riftRun!!.goal)
      g.idle(1)
      val guardian = g.riftGuardian!!
      for (e in listOf(guardian, g.enemies.first { it.rift && it.alive && !it.riftGuardian })) {
        val want = (e.xp * CombatEngine.xpScale(e.level) * 0.4f * kept).roundToInt().coerceAtLeast(1)
        assertEquals("Lv $level, ${e.type}", want, g.killXp(e))
      }
      val (xp, before) = g.killXp(guardian) to g.hero
      g.damageEnemy(guardian, Hit(1e9f, false), lifeOnHit = false)
      assertEquals("felling the Guardian pays exactly that", before.gainXp(xp).first.let { it.level to it.xp }, g.hero.level to g.hero.xp)
    }
  }

  /** Tier 3 after Tier 3, the best XP of the three: creatures until the bar is full, then the Guardian. */
  @Test fun farmingTheFirstThreeTiersLeavesAHeroNearLevelTwentyTwo() {
    var h = crowned(20)
    val levels = mutableListOf<Int>()
    repeat(24) { n ->
      val g = GameEngine(h, seed = 100L + n % 4)
      g.placeHero(g.world.riftStone + Vec2(0f, 1.2f))
      g.selectRiftTier(3)
      assertTrue(g.openRift())
      val run = g.riftRun!!
      for (e in g.enemies.filter { it.rift && it.alive }) if (run.points < run.goal) g.damageEnemy(e, Hit(1e9f, false), lifeOnHit = false)
      g.idle(1)
      g.damageEnemy(g.riftGuardian!!, Hit(1e9f, false), lifeOnHit = false)
      levels += g.hero.level
      h = h.copy(level = g.hero.level, xp = g.hero.xp)
    }
    assertTrue("three Rifts: $levels", levels[2] <= 22)
    assertTrue("nine Rifts: $levels", levels[8] <= 23)
    assertTrue("a long farm stalls at Lv 24: $levels", levels.last() <= 24)
  }

  // ============================================================== 2. Crown-Runes

  @Test fun earlyGuardiansRarelyLeaveARune() {
    fun chance(t: Int, emp: Boolean = false) = CrownRunes.guardianChance(RiftPlan(t, RiftBiome.entries.first(), emptyList(), 1L, emp))
    for (emp in listOf(false, true)) {
      for (t in 1..3) assertEquals(0.04f, chance(t, emp), 0f)
      assertEquals(0.06f, chance(4, emp), 0f)
      for (t in 5..8) assertTrue("Tier $t", chance(t, emp) in 0.22f..0.30f)
    }
    for (c in listOf(CrownRunes.KRAG_CHANCE, CrownRunes.VESPERA_CHANCE)) assertTrue(c in 0.22f..0.30f)
  }

  @Test fun theEmptySocketSaysWhereRunesComeFrom() {
    assertEquals("Rare chase drop from Shattered Crown Rift Guardians, Krag, and Vespera.", NO_RUNES_HINT)
  }

  // ============================================================== 3. Tempered ranges

  @Test fun theAffixRangeIsTemperedWithTheRoll() {
    val loot = LootGenerator(Random(9))
    var grew = 0
    repeat(60) { n ->
      val base = loot.roll(itemLevel = 12 + n % 16, minRarity = Rarity.RARE, magicFind = 0)
      if (base.affixes.isEmpty()) return@repeat
      for (rank in 0..3) {
        val item = base.copy(temper = rank)
        val mult = 1f + rank * Blacksmith.TEMPER_PCT_PER_RANK / 100f
        for (a in item.affixes) {
          val raw = LootGenerator.itemAffixRange(item, a.type)
          val range = LootGenerator.temperedAffixRange(item, a.type)
          assertEquals("$a +$rank", raw.first * mult, range.first.toFloat(), 0.51f)
          assertEquals("$a +$rank", raw.last * mult, range.last.toFloat(), 0.51f)
          val shown = a.stats.scaledPct(item.temperPct).lines().single().value
          assertTrue("$a +$rank: $shown in $range", shown in range)
          assertTrue(affixLines(item, a).single().let { "[${range.first}–${range.last}" in it && "+$shown" in it })
          if (rank == 0) assertEquals(raw, range) else if (range.last > raw.last) grew++
        }
      }
    }
    assertTrue("$grew ranges grew", grew > 100)
  }

  @Test fun aTopRollStaysAtTheTopOfItsBracket() {
    val item = LootGenerator(Random(4)).roll(itemLevel = 14, minRarity = Rarity.RARE, magicFind = 0, slot = Slot.CHEST)
    val top = LootGenerator.itemAffixRange(item, AffixType.ARMOUR).last
    for (rank in 0..3) {
      val line = affixLines(item.copy(temper = rank), Affix(AffixType.ARMOUR, top)).single()
      val (value, high) = Regex("""\+(\d+) .*–(\d+)]""").find(line)!!.destructured
      assertEquals(line, value, high)
    }
  }

  // ============================================================== 4. The Lantern-Hold

  @Test fun theLanternHoldsNorthWallIsRockBehindEveryProp() {
    for (seed in 1..6) {
      val w = World(seed)
      val here = w.wallProps.filter { it.zone == Zone.DEEPDELVE_HOLD }
      assertEquals("every kind", WallPropKind.entries.toSet(), here.map { it.kind }.toSet())
      for (p in here) for (x in floor(p.left).toInt()..floor(p.right - 0.01f).toInt()) {
        assertTrue("$p stands on the floor's edge", w.isCryptFloor(x, p.pos.y.toInt()))
        for (y in floor(p.pos.y - p.kind.height).toInt() until p.pos.y.toInt()) assertTrue("$p: void at $x, $y", w.holdRockRow(x, y) > 0)
      }
      assertTrue(w.fixedObstacles.none { it.kind == ObstacleKind.PETRIFIED_ARCH && w.zoneAt(it.pos) == Zone.DEEPDELVE_HOLD })
    }
  }

  @Test fun theRockRunsAlongTheWholeNorthWallAndItsStepsDown() {
    val w = World(3)
    val x0 = World.DEEP_X.toInt()
    // The hall's floor starts at row 6 beside the north shelf, whose own starts at row 3.
    for (x in 2 until 28) {
      val top = if (x in 5 until 25) 3 else 6
      assertTrue(w.isCryptFloor(x0 + x, top) && !w.isCryptFloor(x0 + x, top - 1))
      for (row in 1..top) assertEquals("column $x", row, w.holdRockRow(x0 + x, top - row))
      assertEquals("never on the floor", 0, w.holdRockRow(x0 + x, top))
    }
    for (x in listOf(4, 25)) for (y in 0..5) assertTrue("the corner of the step, $x, $y", w.holdRockRow(x0 + x, y) > 0)
    assertEquals("the other caverns are as they were", 0, w.holdRockRow(World.WILDS_X.toInt() + 20, 9))
  }
}
