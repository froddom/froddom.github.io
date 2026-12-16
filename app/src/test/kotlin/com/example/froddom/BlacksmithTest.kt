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
    // Session 8: 60% of the old yields (rounded, at least 1): 2 → 1, 5 → 3, 9 → 5, 17 → 10.
    assertEquals(1, Blacksmith.salvageValue(item(Rarity.NORMAL, 3)))
    assertEquals(3, Blacksmith.salvageValue(item(Rarity.MAGIC, 6)))
    assertEquals(5, Blacksmith.salvageValue(item(Rarity.RARE, 9)))
    assertEquals(10, Blacksmith.salvageValue(item(Rarity.RELIC, 15)))
  }

  @Test fun salvageTurnsBaggedGearIntoShards() {
    val junk = item(Rarity.MAGIC, 6)
    val (after, shards) = Blacksmith.salvage(rich(junk), junk.id)!!
    assertEquals(3, shards)
    assertTrue(after.bag.isEmpty())
    assertEquals(503, after.forgeShards)
    // Through the engine too.
    val g = GameEngine(rich(junk), seed = 3)
    assertEquals(3, g.salvage(junk))
    assertEquals(503, g.hero.forgeShards)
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

  @Test fun temperAddsARankWithoutTouchingItemLevelOrAffixes() {
    val sword = item(Rarity.RARE, 5)
    val t = Blacksmith.temper(sword)
    assertEquals(1, t.temper)
    assertEquals("item level never moves", sword.itemLevel, t.itemLevel)
    assertEquals(sword.requiredLevel, t.requiredLevel)
    assertEquals(sword.affixes, t.affixes)
    assertEquals(sword.implicit, t.implicit)
    assertEquals(sword.id, t.id)
    assertEquals(sword.name, t.name)
    // +6% per rank on every stat line.
    assertEquals(sword.rawStats.scaledPct(6), t.stats)
    val maxed = Blacksmith.temper(Blacksmith.temper(t))
    assertEquals(3, maxed.temper)
    assertEquals(sword.rawStats.scaledPct(18), maxed.stats)
    assertTrue(maxed.stats.flatDamage > sword.stats.flatDamage)
  }

  @Test fun temperCostsGoldAndShardsAndStopsAtPlusThree() {
    val ring = item(Rarity.MAGIC, 7, Slot.RING)
    val cost = Blacksmith.cost(ForgeAction.TEMPER, ring)
    assertEquals(25 + 10 * 7, cost.gold)
    assertEquals(3 + 7 / 3 + Rarity.MAGIC.ordinal, cost.shards)
    var hero = rich(ring)
    repeat(Blacksmith.maxTemper(ring)) { rank -> // Session 13: +3 below iLvl 15, +5 from it
      val before = hero
      val c = Blacksmith.cost(ForgeAction.TEMPER, hero.bag.single())
      assertEquals("each rank costs more", cost.gold * (rank + 1), c.gold)
      val r = Blacksmith.forge(hero, ring.id, ForgeAction.TEMPER) as ForgeResult.Success
      hero = r.hero
      assertEquals(before.gold - c.gold, hero.gold)
      assertEquals(before.forgeShards - c.shards, hero.forgeShards)
      assertEquals(rank + 1, hero.bag.single().temper)
      assertEquals(7, hero.bag.single().itemLevel)
    }
    val capped = Blacksmith.forge(hero, ring.id, ForgeAction.TEMPER)
    assertTrue(capped is ForgeResult.Failure && capped.reason.contains("+3"))
    assertEquals("a refused temper costs nothing", hero, (Blacksmith.forge(hero, ring.id, ForgeAction.TEMPER) as? ForgeResult.Success)?.hero ?: hero)
  }

  @Test fun relicAndSetPiecesCanBeTemperedButNothingElse() {
    assertEquals("the anvil only tempers now", listOf(ForgeAction.TEMPER), ForgeAction.entries.toList())
    val relic = item(Rarity.RELIC, 12, Slot.AMULET)
    val set = gen.rollSetItem(10)
    for (it in listOf(relic, set)) {
      val r = Blacksmith.forge(rich(it), it.id, ForgeAction.TEMPER) as ForgeResult.Success
      assertEquals(1, r.item.temper)
      assertEquals(it.affixes, r.item.affixes)
      assertEquals(it.rarity, r.item.rarity)
    }
  }

  @Test fun notEnoughGoldOrShardsChangesNothing() {
    val magic = item(Rarity.MAGIC, 10)
    val poor = rich(magic).copy(gold = 10)
    val r = Blacksmith.forge(poor, magic.id, ForgeAction.TEMPER)
    assertTrue(r is ForgeResult.Failure && r.reason.contains("gold"))
    val noShards = rich(magic).copy(forgeShards = 1)
    assertTrue((Blacksmith.forge(noShards, magic.id, ForgeAction.TEMPER) as ForgeResult.Failure).reason.contains("Shards"))
  }

  @Test fun temperedItemsSalvageForMore() {
    val magic = item(Rarity.MAGIC, 6)
    assertEquals(Blacksmith.salvageValue(magic) + 2, Blacksmith.salvageValue(magic.copy(temper = 2))) // was +4 before Session 8's cut
  }

  @Test fun forgingWornGearUpdatesTheHeroSheet() {
    val sword = Item(77, "Test Blade", Slot.MAIN_HAND, Rarity.MAGIC, 4, LootGenerator.BASES[0].implicit(4), listOf(Affix(AffixType.FLAT_DAMAGE, 20)))
    val g = GameEngine(rich(sword), seed = 4)
    assertTrue(g.equip(sword))
    val before = g.stats.flatDamage
    val r = g.forge(g.hero.equipment[Slot.MAIN_HAND]!!, ForgeAction.TEMPER)
    assertTrue(r is ForgeResult.Success)
    assertEquals(4, g.hero.equipment[Slot.MAIN_HAND]!!.itemLevel)
    assertEquals(1, g.hero.equipment[Slot.MAIN_HAND]!!.temper)
    assertTrue(g.stats.flatDamage > before)
    assertTrue(g.hero.bag.isEmpty())
  }
}
