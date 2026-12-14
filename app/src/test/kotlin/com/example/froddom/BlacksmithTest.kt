package com.example.froddom

import com.example.froddom.domain.Affix
import com.example.froddom.domain.AffixType
import com.example.froddom.domain.Blacksmith
import com.example.froddom.domain.ForgeAction
import com.example.froddom.domain.ForgeResult
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.Slot
import com.example.froddom.engine.GameEngine
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlacksmithTest {

  private val gen = LootGenerator(Random(21))
  private fun rich(vararg items: Item) =
    HeroState(HeroProfile.create("", HeroClass.PALADIN), gold = 5000, forgeShards = 500, bag = items.toList(), nextItemId = 900)

  private fun item(rarity: Rarity, ilvl: Int, slot: Slot = Slot.MAIN_HAND) = gen.roll(itemLevel = ilvl, minRarity = rarity, slot = slot).let {
    // roll() may beat minRarity; rebuild exactly at the requested rarity when it does.
    if (it.rarity == rarity) it else generateSequence { gen.roll(itemLevel = ilvl, minRarity = rarity, slot = slot) }.first { r -> r.rarity == rarity }
  }

  @Test fun salvageValueScalesWithRarityAndLevel() {
    assertEquals(1 + 1, Blacksmith.salvageValue(item(Rarity.NORMAL, 3)))
    assertEquals(3 + 2, Blacksmith.salvageValue(item(Rarity.MAGIC, 6)))
    assertEquals(6 + 3, Blacksmith.salvageValue(item(Rarity.RARE, 9)))
    assertEquals(12 + 5, Blacksmith.salvageValue(item(Rarity.RELIC, 15)))
  }

  @Test fun salvageTurnsBaggedGearIntoShards() {
    val junk = item(Rarity.MAGIC, 6)
    val (after, shards) = Blacksmith.salvage(rich(junk), junk.id)!!
    assertEquals(5, shards)
    assertTrue(after.bag.isEmpty())
    assertEquals(505, after.forgeShards)
    // Through the engine too.
    val g = GameEngine(rich(junk), seed = 3)
    assertEquals(5, g.salvage(junk))
    assertEquals(505, g.hero.forgeShards)
    assertEquals(0, g.salvage(junk))
  }

  @Test fun everyRolledItemKnowsItsBase() {
    repeat(400) {
      val it = gen.roll(itemLevel = 1 + it % 20)
      val base = LootGenerator.baseOf(it)
      assertNotNull("${it.name} at ilvl ${it.itemLevel}", base)
      assertEquals(it.slot, base!!.slot)
    }
  }

  @Test fun temperAddsAnItemLevelAndRescalesItsStats() {
    val sword = item(Rarity.RARE, 5)
    val base = LootGenerator.baseOf(sword)!!
    val t = Blacksmith.temper(sword)
    assertEquals(6, t.itemLevel)
    assertEquals(base.implicit(6), t.implicit)
    assertEquals(sword.affixes.map { it.type }, t.affixes.map { it.type })
    sword.affixes.zip(t.affixes).forEach { (old, new) -> assertTrue("${old.type} grows", new.value > old.value) }
    assertEquals(sword.id, t.id)
    assertEquals(sword.name, t.name)
  }

  @Test fun temperCostsGoldAndShardsAndStopsAtTheCap() {
    val ring = item(Rarity.MAGIC, 7, Slot.RING)
    val cost = Blacksmith.cost(ForgeAction.TEMPER, ring)
    assertEquals(20 + 10 * 7, cost.gold)
    assertEquals(2 + 7 / 3 + Rarity.MAGIC.ordinal, cost.shards)
    val r = Blacksmith.forge(rich(ring), ring.id, ForgeAction.TEMPER, gen) as ForgeResult.Success
    assertEquals(5000 - cost.gold, r.hero.gold)
    assertEquals(500 - cost.shards, r.hero.forgeShards)
    assertEquals(8, r.hero.bag.single().itemLevel)

    val maxed = ring.copy(itemLevel = Blacksmith.MAX_TEMPER_LEVEL)
    assertTrue(Blacksmith.forge(rich(maxed), maxed.id, ForgeAction.TEMPER, gen) is ForgeResult.Failure)
  }

  @Test fun imbueTurnsMagicIntoRareWithAnExtraAffix() {
    val magic = item(Rarity.MAGIC, 8, Slot.CHEST)
    val cost = Blacksmith.cost(ForgeAction.IMBUE, magic)
    assertEquals(60 + 15 * 8, cost.gold)
    assertEquals(8 + 8 / 2, cost.shards)
    val r = Blacksmith.forge(rich(magic), magic.id, ForgeAction.IMBUE, gen) as ForgeResult.Success
    val rare = r.item
    assertEquals(Rarity.RARE, rare.rarity)
    assertEquals(magic.affixes.size + 1, rare.affixes.size)
    assertEquals(magic.affixes, rare.affixes.dropLast(1))
    assertEquals("affix types stay distinct", rare.affixes.size, rare.affixes.map { it.type }.toSet().size)
    assertEquals(magic.implicit, rare.implicit)
    // Only Magic items can be imbued.
    val rareAlready = item(Rarity.RARE, 8)
    assertTrue(Blacksmith.forge(rich(rareAlready), rareAlready.id, ForgeAction.IMBUE, gen) is ForgeResult.Failure)
  }

  @Test fun reforgeRerollsRareAndRelicAffixes() {
    val relic = item(Rarity.RELIC, 12, Slot.AMULET)
    val results = List(8) { (Blacksmith.forge(rich(relic), relic.id, ForgeAction.REFORGE, gen) as ForgeResult.Success).item }
    results.forEach {
      assertEquals(Rarity.RELIC, it.rarity)
      assertEquals(relic.affixes.size, it.affixes.size)
      assertEquals(it.affixes.size, it.affixes.map { a -> a.type }.toSet().size)
      assertEquals(relic.itemLevel, it.itemLevel)
    }
    assertTrue("rerolls actually change things", results.any { it.affixes != relic.affixes })
    assertEquals(2 * (40 + 10 * 12), Blacksmith.cost(ForgeAction.REFORGE, relic).gold)
    val normal = item(Rarity.NORMAL, 12)
    assertTrue(Blacksmith.forge(rich(normal), normal.id, ForgeAction.REFORGE, gen) is ForgeResult.Failure)
  }

  @Test fun notEnoughGoldOrShardsChangesNothing() {
    val magic = item(Rarity.MAGIC, 10)
    val poor = rich(magic).copy(gold = 10)
    val r = Blacksmith.forge(poor, magic.id, ForgeAction.IMBUE, gen)
    assertTrue(r is ForgeResult.Failure && r.reason.contains("gold"))
    val noShards = rich(magic).copy(forgeShards = 1)
    assertTrue((Blacksmith.forge(noShards, magic.id, ForgeAction.IMBUE, gen) as ForgeResult.Failure).reason.contains("Shards"))
  }

  @Test fun forgingWornGearUpdatesTheHeroSheet() {
    val sword = Item(77, "Test Blade", Slot.MAIN_HAND, Rarity.MAGIC, 4, LootGenerator.BASES[0].implicit(4), listOf(Affix(AffixType.FLAT_DAMAGE, 6)))
    val g = GameEngine(rich(sword), seed = 4)
    assertTrue(g.equip(sword))
    val before = g.stats.flatDamage
    val r = g.forge(g.hero.equipment[Slot.MAIN_HAND]!!, ForgeAction.TEMPER)
    assertTrue(r is ForgeResult.Success)
    assertEquals(5, g.hero.equipment[Slot.MAIN_HAND]!!.itemLevel)
    assertTrue(g.stats.flatDamage > before)
    assertTrue(g.hero.bag.isEmpty())
  }
}
