package com.example.froddom

import com.example.froddom.domain.BagSelection
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.ForgeResult
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.OrbCrafting
import com.example.froddom.domain.OrbPouch
import com.example.froddom.domain.Rarity
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 4: Relic/Set orb protection and the sell/salvage auto-advance selection. */
class CraftingBalanceTest {
  private val gen = LootGenerator(Random(77))
  private val pouch = CraftOrb.entries.fold(OrbPouch()) { p, o -> p.add(o, 5) }

  @Test fun relicAndSetItemsRefuseEveryOrb() {
    val relic = gen.roll(itemLevel = 14, minRarity = Rarity.RELIC)
    val set = gen.rollSetItem(12)
    for (item in listOf(relic, set)) {
      val h = hero(level = 15).copy(bag = listOf(item), orbs = pouch)
      // Session 13: the Moonstone of Refinement is the one orb that rerolls a handcrafted item's values.
      for (orb in CraftOrb.entries - CraftOrb.MOONSTONE) {
        assertEquals(if (item === set) OrbCrafting.SET_PIECE else OrbCrafting.HANDCRAFTED, OrbCrafting.restriction(orb, item))
        val r = OrbCrafting.craft(h, item.id, orb, gen)
        assertTrue("$orb on ${item.rarity}", r is ForgeResult.Failure)
      }
    }
  }

  @Test fun normalMagicAndRareBasesStillCraftWithOrbs() {
    val white = gen.rollBase(12)
    var h = hero(level = 12).copy(bag = listOf(white), orbs = pouch)
    for (orb in listOf(CraftOrb.TRANSMUTATION, CraftOrb.ALTERATION, CraftOrb.REGAL, CraftOrb.CHAOS)) {
      val r = OrbCrafting.craft(h, white.id, orb, gen) as ForgeResult.Success
      h = r.hero
    }
    assertEquals(Rarity.RARE, h.bag.single().rarity)
    assertEquals("four orbs spent", pouch.total - 4, h.orbs.total)
  }

  private fun bag(n: Int): List<Item> = List(n) { gen.roll(itemLevel = 3) }

  @Test fun sellingAdvancesToTheNextItemOnTheRight() {
    val b = bag(6)
    assertEquals(b[3].id, BagSelection.afterRemoving(b, 2))
    assertEquals(b[1].id, BagSelection.afterRemoving(b, 0))
    assertEquals(b[3].id, BagSelection.afterRemovingId(b, b[2].id))
  }

  @Test fun theLastItemFallsBackToTheNearestOnTheLeft() {
    val b = bag(6)
    assertEquals(b[4].id, BagSelection.afterRemoving(b, 5))
    assertEquals(b[0].id, BagSelection.afterRemoving(b.take(2), 1))
  }

  @Test fun gapsAreSkippedAndAnEmptyBagClearsTheSelection() {
    val b = bag(4)
    // A sparse grid: occupied at 1, 4 and 9 of 24.
    val slots: List<Item?> = List(HeroState.BAG_CAPACITY) { i -> when (i) { 1 -> b[0]; 4 -> b[1]; 9 -> b[2]; else -> null } }
    assertEquals(b[2].id, BagSelection.afterRemoving(slots, 4))
    assertEquals("nothing right of 9: nearest to the left", b[1].id, BagSelection.afterRemoving(slots, 9))
    assertEquals(b[1].id, BagSelection.afterRemoving(slots, 1))
    assertNull(BagSelection.afterRemoving(listOf(b[3]), 0))
    assertNull("not in the bag", BagSelection.afterRemovingId(b, 123456L))
  }

  @Test fun bulkSellingWalksTheWholeBag() {
    // Simulate the Quartermaster: sell whatever is selected and auto-advance, until the bag is empty.
    var hero = hero(level = 5).copy(bag = bag(HeroState.BAG_CAPACITY))
    val goldBefore = hero.gold
    val expected = hero.bag.sumOf { it.sellPrice }
    var selected: Long? = hero.bag[10].id
    var sold = 0
    while (selected != null) {
      val item = hero.bag.first { it.id == selected }
      val next = BagSelection.afterRemovingId(hero.bag, item.id)
      hero = hero.sell(item)!!
      sold++
      selected = next
      if (selected != null) assertTrue("the next pick is still in the bag", hero.bag.any { it.id == selected })
    }
    assertEquals(HeroState.BAG_CAPACITY, sold)
    assertTrue(hero.bag.isEmpty())
    assertEquals(goldBefore + expected, hero.gold)
  }

  @Test fun bulkSalvageThroughTheEngine() {
    val g = plainEngine(hero(level = 5).copy(bag = bag(5)))
    var selected: Long? = g.hero.bag[2].id
    val order = mutableListOf<Int>()
    while (selected != null) {
      val idx = g.hero.bag.indexOfFirst { it.id == selected }
      order += idx
      val item = g.hero.bag[idx]
      val next = BagSelection.afterRemovingId(g.hero.bag, item.id)
      assertTrue(g.salvage(item) > 0)
      selected = next
    }
    // Picked slot 2, then what slid into 2 twice (the old 3 and 4), then back left to 1 and 0.
    assertEquals(listOf(2, 2, 2, 1, 0), order)
    assertTrue(g.hero.bag.isEmpty())
  }
}
