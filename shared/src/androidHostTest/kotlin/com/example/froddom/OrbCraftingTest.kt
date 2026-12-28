package com.example.froddom

import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.ForgeResult
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.OrbCrafting
import com.example.froddom.domain.OrbPouch
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.Slot
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OrbCraftingTest {

  private val gen = LootGenerator(Random(31), nextId = 500)
  private val fullPouch = OrbPouch(CraftOrb.entries.associateWith { 10 })

  private fun crafter(vararg items: Item) = hero().copy(bag = items.toList(), orbs = fullPouch, forgeShards = 100, nextItemId = 900)

  private fun exactly(rarity: Rarity, ilvl: Int = 12, slot: Slot = Slot.MAIN_HAND): Item =
    generateSequence { gen.roll(itemLevel = ilvl, minRarity = rarity, slot = slot) }.first { it.rarity == rarity }

  private fun craft(h: HeroState, item: Item, orb: CraftOrb): Pair<HeroState, Item> {
    val r = OrbCrafting.craft(h, item.id, orb, gen)
    assertTrue("$orb on ${item.rarity}: $r", r is ForgeResult.Success)
    r as ForgeResult.Success
    return r.hero to r.item
  }

  @Test fun acornOfTransmutationTurnsAWhiteBaseMagic() {
    val base = gen.rollBase(14, Slot.OFF_HAND)
    assertEquals(Rarity.NORMAL, base.rarity)
    val (h, made) = craft(crafter(base), base, CraftOrb.TRANSMUTATION)
    assertEquals(Rarity.MAGIC, made.rarity)
    assertTrue(made.affixes.size in 1..2)
    assertEquals("the base and its implicit are kept", base.implicit, made.implicit)
    assertEquals(base.baseName, made.baseName)
    assertTrue("magic name wraps the base name", made.name.contains(base.baseName))
    assertEquals(9, h.orbs[CraftOrb.TRANSMUTATION])
    assertEquals(made, h.bag.single())
  }

  @Test fun brambleOfAlterationRerollsMagicAffixes() {
    val magic = exactly(Rarity.MAGIC)
    val results = List(10) { craft(crafter(magic), magic, CraftOrb.ALTERATION).second }
    results.forEach {
      assertEquals(Rarity.MAGIC, it.rarity)
      assertTrue(it.affixes.size in 1..2)
      assertEquals(it.affixes.size, it.affixes.map { a -> a.type }.toSet().size)
    }
    assertTrue("rerolls change things", results.any { it.affixes != magic.affixes })
  }

  @Test fun amberOfRegalUpgradesMagicToRareKeepingAffixes() {
    val magic = exactly(Rarity.MAGIC)
    val (_, rare) = craft(crafter(magic), magic, CraftOrb.REGAL)
    assertEquals(Rarity.RARE, rare.rarity)
    assertEquals(magic.affixes.size + 1, rare.affixes.size)
    assertTrue("old affixes kept", rare.affixes.containsAll(magic.affixes))
    assertEquals(rare.affixes.size, rare.affixes.map { it.type }.toSet().size)
  }

  @Test fun thistleOfChaosRerollsAllRareAffixes() {
    val rare = exactly(Rarity.RARE)
    val results = List(10) { craft(crafter(rare), rare, CraftOrb.CHAOS).second }
    results.forEach {
      assertEquals(Rarity.RARE, it.rarity)
      assertTrue(it.affixes.size in Rarity.RARE.minAffixes..Rarity.RARE.maxAffixes)
      assertEquals(rare.name, it.name)
    }
    assertTrue(results.any { it.affixes != rare.affixes })
  }

  @Test fun starlightExaltFillsOpenRareSlotsUpToTheCap() {
    var item = exactly(Rarity.RARE)
    var h = crafter(item)
    while (item.affixes.size < Rarity.RARE.affixCap) {
      val before = item.affixes
      val (nh, made) = craft(h, item, CraftOrb.EXALT)
      assertEquals(before.size + 1, made.affixes.size)
      assertTrue(made.affixes.containsAll(before))
      h = nh
      item = made
    }
    assertNotNull("a full Rare can't be exalted", OrbCrafting.restriction(CraftOrb.EXALT, item))
    assertTrue(OrbCrafting.craft(h, item.id, CraftOrb.EXALT, gen) is ForgeResult.Failure)
  }

  @Test fun orbsOnlyWorkOnTheRightRarityAndCostAnOrb() {
    val white = gen.rollBase(5)
    val magic = exactly(Rarity.MAGIC)
    val rare = exactly(Rarity.RARE)
    val relic = exactly(Rarity.RELIC)
    val set = gen.rollSetItem(8)
    assertNull(OrbCrafting.restriction(CraftOrb.TRANSMUTATION, white))
    listOf(magic, rare, relic, set).forEach { assertNotNull(OrbCrafting.restriction(CraftOrb.TRANSMUTATION, it)) }
    listOf(white, rare, relic, set).forEach {
      assertNotNull(OrbCrafting.restriction(CraftOrb.ALTERATION, it))
      assertNotNull(OrbCrafting.restriction(CraftOrb.REGAL, it))
    }
    listOf(white, magic, relic, set).forEach {
      assertNotNull(OrbCrafting.restriction(CraftOrb.CHAOS, it))
      assertNotNull(OrbCrafting.restriction(CraftOrb.EXALT, it))
    }
    // No orb in the pouch: nothing happens.
    val broke = crafter(white).copy(orbs = OrbPouch())
    val r = OrbCrafting.craft(broke, white.id, CraftOrb.TRANSMUTATION, gen)
    assertTrue(r is ForgeResult.Failure && r.reason.contains("no"))
  }

  @Test fun garrickTradesShardsForOrbs() {
    val h = hero().copy(forgeShards = 20)
    val bought = OrbCrafting.buy(h, CraftOrb.REGAL)!!
    assertEquals(20 - CraftOrb.REGAL.shardPrice, bought.forgeShards)
    assertEquals(1, bought.orbs[CraftOrb.REGAL])
    assertNull("can't afford an exalt", OrbCrafting.buy(bought, CraftOrb.EXALT))
    // Through the engine, then crafting a worn item updates the stat sheet.
    val sword = gen.rollBase(12, Slot.MAIN_HAND)
    val g = plainEngine(hero(level = 12).copy(bag = listOf(sword), forgeShards = 3, nextItemId = 900))
    assertTrue(g.buyOrb(CraftOrb.TRANSMUTATION))
    assertTrue(g.equip(sword))
    val before = g.stats
    val r = g.craftOrb(g.hero.equipment[Slot.MAIN_HAND]!!, CraftOrb.TRANSMUTATION)
    assertTrue(r is ForgeResult.Success)
    assertNotEquals(before, g.stats)
    assertEquals(0, g.hero.orbs[CraftOrb.TRANSMUTATION])
  }

  @Test fun pouchEncodesAndDropsAreWeighted() {
    val pouch = OrbPouch().add(CraftOrb.CHAOS, 3).add(CraftOrb.TRANSMUTATION)
    assertEquals(pouch, OrbPouch.decode(pouch.encode()))
    assertEquals(OrbPouch(), OrbPouch.decode("junk,CHAOS:x,NOPE:3"))
    val rolls = List(3000) { OrbCrafting.randomOrb(gen) }.groupingBy { it }.eachCount()
    assertEquals(CraftOrb.entries.toSet() - CraftOrb.UNMAKING - CraftOrb.EXALT - CraftOrb.STARFALL, rolls.keys) // Sessions 38, 55 and 98: those three are never common drops
    assertTrue("transmutes are common, Chaos scarce: $rolls", rolls.getValue(CraftOrb.TRANSMUTATION) > 3 * rolls.getValue(CraftOrb.CHAOS))
  }
}
