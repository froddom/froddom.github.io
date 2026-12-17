package com.example.froddom

import com.example.froddom.domain.Progression
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RegionQuestState
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SharedStash
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.TIER2_REQUIREMENT
import com.example.froddom.domain.TIER3_REQUIREMENT
import com.example.froddom.domain.requiredLevelFor
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 4: item level requirements and equip validation. */
class ItemRequirementTest {
  private val gen = LootGenerator(Random(404))

  @Test fun requirementFollowsItemLevelRarityAndBaseTier() {
    for (r in Rarity.entries) {
      assertEquals("iLvl 1 $r", 1, requiredLevelFor(1, r, 1))
      assertEquals("iLvl 2 $r", 1, requiredLevelFor(2, r, 1))
    }
    assertEquals(4, requiredLevelFor(7, Rarity.NORMAL, 1))
    assertEquals(4, requiredLevelFor(7, Rarity.MAGIC, 1))
    assertEquals(5, requiredLevelFor(7, Rarity.RARE, 1))
    assertEquals(5, requiredLevelFor(7, Rarity.SET, 1))
    assertEquals(6, requiredLevelFor(7, Rarity.RELIC, 1))
    assertEquals("a Tier 2 base asks more than its iLvl alone", TIER2_REQUIREMENT, requiredLevelFor(6, Rarity.NORMAL, 2))
    assertEquals(TIER3_REQUIREMENT, requiredLevelFor(11, Rarity.NORMAL, 3))
    assertEquals(14, requiredLevelFor(15, Rarity.RELIC, 3))
    assertEquals(Progression.MAX_LEVEL, requiredLevelFor(60, Rarity.RELIC, 3))
    // Never decreasing as the item level climbs.
    for (r in Rarity.entries) for (tier in 1..3) {
      (1..30).map { requiredLevelFor(it, r, tier) }.zipWithNext().forEach { (a, b) -> assertTrue(b >= a) }
    }
  }

  @Test fun everyRolledItemCarriesASensibleRequirement() {
    repeat(500) {
      val item = gen.roll(itemLevel = 1 + it % 26, minRarity = Rarity.entries[it % 4])
      val req = item.requiredLevel
      assertTrue("${item.name}: Req $req", req in 1..Progression.MAX_LEVEL)
      assertTrue("never above the item level", req <= item.itemLevel)
      if (item.itemLevel <= 2) assertEquals(1, req)
    }
  }

  @Test fun aLevelOneHeroCannotEquipEndgameGear() {
    val relic = gen.roll(itemLevel = 22, minRarity = Rarity.RELIC)
    assertTrue(relic.requiredLevel >= 18)
    val novice = hero(level = 1).copy(bag = listOf(relic))
    assertFalse(novice.canEquip(relic))
    assertEquals("Requires Lv ${relic.requiredLevel}", novice.equipBlocker(relic))
    assertNull(novice.equip(relic))

    val g = plainEngine(novice)
    assertFalse(g.equip(relic))
    assertNull(g.hero.equipment[relic.slot])
    assertTrue("it stays in the bag", g.hero.bag.any { it.id == relic.id })

    val ready = hero(level = relic.requiredLevel).copy(bag = listOf(relic))
    assertNull(ready.equipBlocker(relic))
    assertEquals(relic, ready.equip(relic)!!.equipment[relic.slot])
    assertNull("one level short is still too low", hero(level = relic.requiredLevel - 1).copy(bag = listOf(relic)).equip(relic))
  }

  @Test fun theSharedStashStillCarriesGearBetweenHeroesOfAnyLevel() {
    val relic = gen.roll(itemLevel = 20, minRarity = Rarity.RELIC)
    val veteran = hero(level = 20).copy(bag = listOf(relic))
    val (_, stash) = SharedStash().deposit(veteran, relic.id)!!
    val (twink, _) = stash.withdraw(hero(level = 1), 0, newId = 77)!!
    val received = twink.bag.single()
    assertEquals(relic.copy(id = 77), received)
    assertNull("the low hero can hold it but not wear it", twink.equip(received))
  }

  @Test fun temperRanksAndNewQuestsAreSaved() {
    val item = gen.roll(itemLevel = 12, minRarity = Rarity.RARE).copy(temper = 2)
    val h = hero(level = 14).copy(
      bag = listOf(item),
      foundryQuest = RegionQuestState(QuestStage.ACTIVE, 5, true),
      highroadQuest = RegionQuestState(QuestStage.NOT_STARTED, 0, false),
    )
    val back = SaveCodec.decode(SaveCodec.encode(h))
    assertNotNull(back)
    assertEquals(h, back)
    assertEquals(2, back!!.bag.single().temper)
    // A Session 3 item line (8 fields, no temper) still loads, untempered.
    val legacy = SaveCodec.encode(hero(level = 3).copy(bag = listOf(item.copy(temper = 0)))).lines()
      .joinToString("\n") { if (it.startsWith("item=")) it.substringBeforeLast(';') else it }
    assertEquals(0, SaveCodec.decode(legacy)!!.bag.single().temper)
    assertEquals(RegionQuestState(), SaveCodec.decode("v1\nname=Old\nclass=WARLOCK\nlevel=3\n")!!.foundryQuest)
  }
}
