package com.example.froddom

import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.SharedStash
import com.example.froddom.engine.GameEngine
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedStashTest {

  private val gen = LootGenerator(Random(11))
  private fun hero(name: String, cls: HeroClass, items: Int) =
    HeroState(HeroProfile.create(name, cls), bag = List(items) { gen.roll(5) }, nextItemId = 1000)

  @Test fun depositMovesFromBagToChest() {
    val h = hero("Pip", HeroClass.WARLOCK, 3)
    val item = h.bag[1]
    val (after, stash) = SharedStash().deposit(h, item.id)!!
    assertEquals(2, after.bag.size)
    assertTrue(after.bag.none { it.id == item.id })
    assertEquals(listOf(item), stash.items)
    assertNull("not in the bag", SharedStash().deposit(h, 424242))
  }

  @Test fun chestHoldsTwentyItems() {
    val full = SharedStash(List(SharedStash.CAPACITY) { gen.roll(3) })
    assertTrue(full.isFull)
    val h = hero("Pip", HeroClass.WARLOCK, 1)
    assertNull(full.deposit(h, h.bag[0].id))
  }

  @Test fun withdrawGivesTheItemAFreshIdAndRespectsTheBag() {
    val item = gen.roll(7)
    val stash = SharedStash(listOf(item))
    val h = hero("Barnaby", HeroClass.PALADIN, 0)
    val (after, emptied) = stash.withdraw(h, 0, newId = 77)!!
    assertTrue(emptied.items.isEmpty())
    assertEquals(item.copy(id = 77), after.bag.single())
    assertNull("bad index", stash.withdraw(h, 3, 78))
    val fullBag = hero("Barnaby", HeroClass.PALADIN, HeroState.BAG_CAPACITY)
    assertNull("bag full", stash.withdraw(fullBag, 0, 79))
  }

  @Test fun heroesShareGearThroughTheChestWithoutIdClashes() {
    // Both heroes' items start from the same per-hero id counter.
    val pip = HeroState(HeroProfile.create("Pip", HeroClass.WARLOCK), bag = LootGenerator(Random(1)).let { g -> List(2) { g.roll(4) } }, nextItemId = 3)
    val bear = HeroState(HeroProfile.create("", HeroClass.TEDDY_GUARDIAN), bag = LootGenerator(Random(2)).let { g -> List(2) { g.roll(4) } }, nextItemId = 3)
    assertEquals(pip.bag.map { it.id }, bear.bag.map { it.id })

    val g1 = GameEngine(pip, seed = 1)
    val gift = pip.bag[0]
    assertTrue(g1.deposit(gift))
    assertTrue(g1.stashDirty)
    val chest = g1.stash

    val g2 = GameEngine(bear, seed = 2, initialStash = chest)
    val received = g2.withdraw(0)!!
    assertEquals(gift.name, received.name)
    assertEquals(gift.affixes, received.affixes)
    assertNotEquals("re-id'd from the receiver's counter", gift.id, received.id)
    assertEquals(bear.bag.size + 1, g2.hero.bag.map { it.id }.toSet().size)
    assertTrue(g2.stash.items.isEmpty())
    assertTrue("the receiver's counter moved on", g2.saveState().nextItemId > received.id)
  }
}
