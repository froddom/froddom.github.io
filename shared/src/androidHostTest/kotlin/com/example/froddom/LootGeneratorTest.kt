package com.example.froddom

import com.example.froddom.domain.AffixType
import com.example.froddom.domain.Equipment
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.Slot
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LootGeneratorTest {

  @Test fun affixCountsMatchRarity() {
    val gen = LootGenerator(Random(7))
    repeat(500) {
      val item = gen.roll(itemLevel = 5)
      assertTrue(item.affixes.size in item.rarity.minAffixes..item.rarity.maxAffixes)
      assertEquals("affix types are distinct", item.affixes.size, item.affixes.map { it.type }.toSet().size)
    }
  }

  @Test fun allRaritiesAndSlotsAppear() {
    val gen = LootGenerator(Random(11))
    val items = List(2000) { gen.roll(itemLevel = 3) }
    assertEquals("Set items never come from a plain roll", Rarity.entries.toSet() - Rarity.SET, items.map { it.rarity }.toSet())
    assertEquals(Slot.entries.toSet(), items.map { it.slot }.toSet())
    val normals = items.count { it.rarity == Rarity.NORMAL }
    assertTrue("Normal is the most common rarity", normals > items.size / 3)
  }

  @Test fun minRarityAndSlotAreHonoured() {
    val gen = LootGenerator(Random(3))
    repeat(200) {
      val item = gen.roll(itemLevel = 4, minRarity = Rarity.RARE, slot = Slot.BOOTS)
      assertTrue(item.rarity >= Rarity.RARE)
      assertEquals(Slot.BOOTS, item.slot)
    }
  }

  @Test fun higherItemLevelsRollBiggerAffixes() {
    val gen = LootGenerator(Random(5))
    val low = List(300) { gen.rollValue(AffixType.MAX_HP, 1, Rarity.MAGIC) }.average()
    val high = List(300) { gen.rollValue(AffixType.MAX_HP, 10, Rarity.MAGIC) }.average()
    assertTrue(high > low * 2)
  }

  @Test fun idsAreUniqueAndDeterministic() {
    val a = List(50) { LootGenerator(Random(99)).let { g -> List(5) { g.roll(3) } } }.first()
    val b = LootGenerator(Random(99)).let { g -> List(5) { g.roll(3) } }
    assertEquals(a, b)
    assertEquals(5, a.map { it.id }.toSet().size)
  }

  @Test fun equippingSwapsIntoTheBagAndShowsDeltas() {
    val gen = LootGenerator(Random(21))
    val sword = gen.roll(itemLevel = 5, slot = Slot.MAIN_HAND)
    val betterSword = sword.copy(id = 999, implicit = sword.implicit.copy(flatDamage = sword.implicit.flatDamage + 10))
    // Level 5 meets any iLvl 5 roll's requirement (Session 4 level requirements).
    var hero = HeroState(HeroProfile.create("Tester", HeroClass.PALADIN), level = 5, bag = listOf(sword, betterSword))
    hero = hero.equip(sword)!!
    assertEquals(sword, hero.equipment[Slot.MAIN_HAND])
    assertEquals(1, hero.bag.size)
    val delta = hero.deltaIfEquipped(betterSword)
    assertEquals(10, delta.flatDamage)
    hero = hero.equip(betterSword)!!
    assertEquals(listOf(sword), hero.bag)
  }

  @Test fun buyAndSellMoveGold() {
    val item = LootGenerator(Random(1)).roll(itemLevel = 2)
    var hero = HeroState(HeroProfile.create("Tester", HeroClass.WARLOCK), gold = item.buyPrice - 1)
    assertNull("can't afford", hero.buy(item))
    hero = hero.copy(gold = item.buyPrice)
    hero = hero.buy(item)!!
    assertEquals(0, hero.gold)
    hero = hero.sell(item)!!
    assertEquals(item.sellPrice, hero.gold)
    assertTrue(hero.bag.isEmpty())
  }

  @Test fun equipmentSumsStats() {
    val gen = LootGenerator(Random(8))
    val ring = gen.roll(3, slot = Slot.RING)
    val boots = gen.roll(3, slot = Slot.BOOTS)
    val eq = Equipment().equip(ring).first.equip(boots).first
    assertNotNull(eq[Slot.RING])
    assertEquals(ring.stats + boots.stats, eq.stats)
  }
}
