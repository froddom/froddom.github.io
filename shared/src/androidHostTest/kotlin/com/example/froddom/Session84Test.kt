package com.example.froddom

import com.example.froddom.domain.Equipment
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.Item
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.Rifts
import com.example.froddom.domain.Slot
import com.example.froddom.domain.StarChart
import com.example.froddom.domain.StarterKit
import com.example.froddom.domain.Stats
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.MapPressure
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.sim.BuildPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 84: the pressure of Tiers 5–15. (The farming benchmark is played in [Session82Test], in the same campaign as the climbs.) */
class Session84Test {
  private fun engine(): GameEngine = GameEngine(
    StarterKit.newHero(HeroProfile.create("Tier", HeroClass.PALADIN)).copy(level = 50).riftsOpen(), World(84, layoutSeed = 84L), seed = 84L,
  ).also { it.lightAllStars() }

  /** The Guardian and the pack of a plain map of [tier]. */
  private fun open(tier: Int, vision: Boolean): Pair<GameEngine, List<Enemy>> {
    val g = engine()
    if (vision) {
      val star = StarChart.ofTier(tier).first()
      g.placeHero(g.world.astrolabe + Vec2(0f, 1f))
      assertTrue(g.openVision(star, g.giveLens(star).id))
    } else {
      g.placeHero(g.world.riftStone + Vec2(0f, 1f))
      if (tier <= Rifts.GATE_TIER) g.planRift(tier) else assertTrue(g.insertCrest(g.giveCrest(tier).id))
      assertTrue(g.openRift())
    }
    return g to g.enemies.filter { it.rift && it.alive && !it.riftGuardian }
  }

  @Test
  fun tiersOneToFourHaveNoPressure() {
    for (vision in listOf(false, true)) for (t in 1..4) assertEquals(MapPressure.NONE, MapPressure.of(t, vision))
    for (t in 1..4) {
      assertTrue(open(t, vision = false).second.all { it.pressure === MapPressure.NONE && it.might == 1f })
      val (g, pack) = open(t, vision = true)
      assertTrue(pack.all { it.pressure === MapPressure.NONE })
      val level = StarChart.monsterLevel(t)
      assertEquals("as in v0.83", 5200f * CombatEngine.levelHpScale(level) * (1f + 0.08f * (t - 1)), g.visionGuardian.maxHp, 1f)
      assertEquals("as in v0.83", 46f * CombatEngine.levelDamageScale(level), g.visionGuardian.damage, 0.1f)
    }
  }

  @Test
  fun pressureGrowsTierByTierAndFasterInVisions() {
    val rifts = (4..15).map { MapPressure.of(it, vision = false) }
    val visions = (4..15).map { MapPressure.of(it, vision = true) }
    for (ladder in listOf(rifts, visions)) ladder.zipWithNext { a, b -> assertTrue(b.toughness > a.toughness && b.might > a.might && b.slams > a.slams) }
    for (i in 6..11) assertTrue("steeper at Tier ${i + 4}", visions[i].toughness - visions[i - 1].toughness > rifts[i].toughness - rifts[i - 1].toughness && visions[i].might - visions[i - 1].might > rifts[i].might - rifts[i - 1].might)
    for ((mine, peak) in listOf(rifts.last() to MapPressure.RIFT_PEAK, visions.last() to MapPressure.VISION_PEAK))
      assertEquals(listOf(peak.toughness, peak.might, peak.slams), listOf(mine.toughness, mine.might, mine.slams))
    assertTrue("the first step is a small one", visions[1].toughness < 1.15f && visions[1].might < 1.15f)
  }

  @Test
  fun aTierFifteenVisionLeansOnItsPacksAndItsGuardian() {
    val (g, pack) = open(15, vision = true)
    val peak = MapPressure.VISION_PEAK
    assertTrue(pack.isNotEmpty() && pack.all { it.pressure.toughness == peak.toughness && it.might == peak.slams })
    val boss = g.visionGuardian
    assertEquals(5200f * CombatEngine.levelHpScale(55) * (1f + 0.08f * 14) * peak.toughness * 1.22f, boss.maxHp, 5f) // Session 100: a Tier 15 Guardian has 22 % more
    assertEquals("it stands at full health", boss.maxHp, boss.hp, 0.5f)
    assertEquals(46f * CombatEngine.levelDamageScale(55) * peak.might, boss.damage, 0.5f)
  }

  @Test
  fun vanesMirrorsShareHisPressure() {
    val g = engine()
    val v = g.riftGuardian
    v.type = EnemyType.INQUISITOR_VANE
    v.riftLevel = 54
    v.pressure = MapPressure.RIFT_PEAK
    g.summonMirrors(v)
    assertTrue(g.enemies.count { it.pressure === MapPressure.RIFT_PEAK && it !== v } > 0)
    v.pressure = MapPressure.NONE
  }

  @Test
  fun theCampaignFeelsNoneOfIt() {
    val g = engine()
    val beast = g.enemies.first { it.type == EnemyType.GRIMFANG && !it.rift }
    val hp = beast.maxHp
    val damage = beast.damage
    val might = beast.might
    beast.pressure = MapPressure.VISION_PEAK
    assertEquals(Triple(hp, damage, might), Triple(beast.maxHp, beast.damage, beast.might))
  }

  @Test
  fun powerIsAboutTheSheet() {
    val p = BuildPreset.matching("cat_hawk").single()
    val hero = StarterKit.newHero(HeroProfile.create("Tier", HeroClass.PALADIN)).copy(level = 47)
    fun with(stats: Stats) = hero.copy(equipment = Equipment(mapOf(Slot.AMULET to Item(1L, "Charm", Slot.AMULET, Rarity.RARE, 45, stats, emptyList(), "Charm"))))
    assertTrue("more damage", p.power(with(Stats(flatDamage = 50))) > p.power(hero))
    assertTrue("more staying power", p.power(with(Stats(maxHp = 500))) > p.power(hero))
    assertEquals("what helps no fight is not in it", p.power(hero), p.power(with(Stats(findPct = 50))), 0f)
  }
}
