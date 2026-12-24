package com.example.froddom

import com.example.froddom.domain.Affix
import com.example.froddom.domain.AffixType
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.Item
import com.example.froddom.domain.ItemSet
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.Slot
import com.example.froddom.domain.Stats
import com.example.froddom.engine.CombatEngine
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BaseAndSetItemTest {

  private val gen = LootGenerator(Random(17))

  @Test fun basesCarryTheirSignatureImplicits() {
    val shields = LootGenerator.BASES.filter { it.name in setOf("Acorn Buckler", "Oak Kite Shield", "Tower of Bark") }
    assertEquals(3, shields.size)
    shields.forEach { assertTrue("${it.name} blocks", it.implicit(5).blockChance > 0) }
    assertTrue(shields.zipWithNext().all { (a, b) -> b.implicit(12).blockChance > a.implicit(12).blockChance })
    LootGenerator.BASES.filter { it.name.endsWith("Wand") }.forEach { assertTrue("${it.name} casts faster", it.implicit(5).castSpeedPct > 0) }
    LootGenerator.BASES.filter { it.slot == Slot.BOOTS }.forEach { assertTrue("${it.name} runs faster", it.implicit(5).moveSpeedPct > 0) }
    assertEquals("one tier ladder per slot", Slot.GEAR.toSet(), LootGenerator.BASES.map { it.slot }.toSet())
    Slot.GEAR.forEach { s -> assertEquals(setOf(1, 2, 3), LootGenerator.BASES.filter { it.slot == s }.map { it.tier }.toSet()) }
  }

  @Test fun higherTierBasesNeedHigherItemLevels() {
    val low = List(400) { gen.roll(itemLevel = 3) }
    assertTrue(low.all { LootGenerator.baseOf(it)!!.tier == 1 })
    val high = List(400) { gen.roll(itemLevel = 14) }
    assertEquals(setOf(1, 2, 3), high.map { LootGenerator.baseOf(it)!!.tier }.toSet())
    // A crafting base is always the best tier its level allows (or, Session 14, a level-scaling signature base), and white.
    repeat(50) {
      val b = gen.rollBase(13)
      assertEquals(Rarity.NORMAL, b.rarity)
      val base = LootGenerator.baseOf(b)!!
      assertTrue(base.tier == 3 || base.signature)
      assertTrue(b.affixes.isEmpty())
    }
    assertEquals(2, LootGenerator.baseOf(gen.rollBase(7))!!.tier)
    // Higher tiers of the same slot have bigger implicits at the same item level.
    val t1 = LootGenerator.base("Acorn Cap Helm")!!.implicit(14).armour
    val t3 = LootGenerator.base("Ironbark Helm")!!.implicit(14).armour
    assertTrue(t3 > t1)
  }

  @Test fun legacyItemsStillFindTheirBase() {
    // A Session 1 buckler: no base name stored, and an implicit from before shields gained Block.
    val old = Item(5, "Acorn Buckler", Slot.OFF_HAND, Rarity.NORMAL, 4, Stats(armour = 6 + 2 * 4), emptyList())
    assertEquals("Acorn Buckler", LootGenerator.baseOf(old)!!.name)
    val line = "v1\nname=Old\nclass=PALADIN\nitem=bag;5;OFF_HAND;NORMAL;4;Acorn Buckler;0,0,14,0,0,0,0,0,0,0,0;\n"
    val decoded = SaveCodec.decode(line)!!.bag.single()
    assertEquals(14, decoded.implicit.armour)
    assertEquals(0, decoded.implicit.blockChance)
    assertEquals("", decoded.baseName)
  }

  @Test fun blockChanceStopsWholeHits() {
    val wall = Item(1, "Wall", Slot.OFF_HAND, Rarity.NORMAL, 1, Stats(blockChance = 100), emptyList())
    val g = plainEngine(hero().copy(bag = listOf(wall)))
    g.equip(wall)
    assertEquals(CombatEngine.MAX_BLOCK, minOf(g.stats.blockChance, CombatEngine.MAX_BLOCK))
    val hp = g.hp
    val outcomes = List(200) { val before = g.hp; g.hurtHero(3f, null); before == g.hp }
    val blocked = outcomes.count { it }
    assertTrue("~60% blocked, got $blocked/200", blocked in 95..145)
    assertTrue(g.hp < hp)
  }

  @Test fun setsAreThreeThemedFourPieceSets() {
    // Session 21 added a 4th set, the Weasel's 3-piece Night-Weasel's Whisper (Session21Test covers it).
    // Session 75 added an endgame set for each class (Session75Test).
    assertEquals(4, ItemSet.entries.count { !it.endgame })
    assertEquals(HeroClass.entries.toSet(), ItemSet.entries.map { it.forClass }.toSet())
    assertEquals(
      listOf("Tea-Stained Tabard", "Tin-Lid Buckler", "Butter-Knife of Justice", "Velvet Slippers"),
      ItemSet.MARMALADE_SUNDAY_BEST.pieces.map { it.name },
    )
    assertEquals(
      listOf("Moth-Eaten Nightcap", "Abyssal Trowel", "Candle-Wax Robe", "Slipper-Claws"),
      ItemSet.BURROW_MASTER_NIGHTWEAR.pieces.map { it.name },
    )
    assertEquals(
      listOf("Spare Button Band", "Stuffing-Packed Bracers", "Woollen Great-Scarf", "Thimble-Studded Mitts"),
      ItemSet.BEARIUM_PATCHWORK_REGALIA.pieces.map { it.name },
    )
    ItemSet.entries.forEach { s ->
      val n = if (s == ItemSet.NIGHT_WEASEL_WHISPER) 3 else 4
      assertEquals(n, s.pieces.size)
      assertEquals("each piece takes its own slot", n, s.pieces.map { it.slot }.toSet().size)
      s.pieces.forEach { p ->
        val base = LootGenerator.base(p.baseName)
        assertNotNull("${p.name} has a real base", base)
        assertEquals(p.slot, base!!.slot)
        assertEquals(s, ItemSet.ofPiece(p.name))
      }
      assertEquals(if (s.endgame) listOf(2, 3, 4) else listOf(2, n), s.bonuses.map { it.pieces })
    }
  }

  @Test fun twoAndFourPieceBonusesStack() {
    val set = ItemSet.MARMALADE_SUNDAY_BEST
    val pieces = set.pieces.map { gen.setItem(it, 10) }
    pieces.forEach {
      assertEquals(Rarity.SET, it.rarity)
      assertEquals(set, it.set)
      assertEquals(3, it.affixes.size)
    }
    var h = hero(HeroClass.PALADIN, 10).copy(bag = pieces)
    val bare = h.stats
    h = h.equip(pieces[0])!!
    assertEquals("one piece: no bonus", bare + pieces[0].stats, h.stats)
    h = h.equip(pieces[1])!!
    assertEquals(bare + pieces[0].stats + pieces[1].stats + set.bonuses[0].stats, h.stats)
    h = h.equip(pieces[2])!!.equip(pieces[3])!!
    val all = pieces.fold(bare) { acc, p -> acc + p.stats }
    assertEquals("four pieces: both bonuses", all + set.bonuses[0].stats + set.bonuses[1].stats, h.stats)
    assertEquals(4, h.equipment.piecesOf(set))
    // Pieces from different sets don't combine.
    val mixed = hero(HeroClass.PALADIN, 10).copy(bag = listOf(pieces[0], gen.setItem(ItemSet.BEARIUM_PATCHWORK_REGALIA.pieces[0], 10)))
    val m = mixed.equip(mixed.bag[0])!!.let { it.equip(it.bag.first())!! }
    assertEquals(Stats.ZERO, ItemSet.bonus(m.equipment))
  }

  @Test fun tooltipShowsBothBonusesAndWhichAreActive() {
    val set = ItemSet.BURROW_MASTER_NIGHTWEAR
    val none = set.tooltipLines(0)
    assertEquals(2, none.size)
    assertTrue(none.none { it.second })
    assertTrue(none[0].first.startsWith("2-Piece: "))
    assertTrue(none[0].first.contains("+25% Spell Power"))
    assertTrue(none[1].first.startsWith("4-Piece: "))
    assertEquals(listOf(true, false), set.tooltipLines(3).map { it.second })
    assertEquals(listOf(true, true), set.tooltipLines(4).map { it.second })
  }

  @Test fun setItemsDropRarelyAndSurviveASave() {
    val dropped = List(60) { gen.rollSetItem(9) }
    // Session 75: each set has its own levels.
    assertEquals(ItemSet.droppableAt(9).toSet(), dropped.map { it.set }.toSet())
    val h = hero(level = 9).copy(bag = dropped.take(5), nextItemId = gen.nextId)
    assertEquals(h, SaveCodec.decode(SaveCodec.encode(h)))
    assertTrue(GameEngineOdds.setChanceIsLow())
    val headPiece = gen.setItem(ItemSet.BURROW_MASTER_NIGHTWEAR.pieces[0], 6)
    assertEquals(Slot.HEAD, headPiece.slot)
    assertFalse("Set items can't be reforged at the anvil", headPiece.rarity == Rarity.RARE)
    assertEquals(Affix(AffixType.MAX_MANA, headPiece.affixes[0].value).type, headPiece.affixes[0].type)
  }

  private object GameEngineOdds {
    fun setChanceIsLow() = com.example.froddom.engine.GameEngine.SET_CHANCE < 0.02f &&
      com.example.froddom.engine.GameEngine.RARE_SET_CHANCE > com.example.froddom.engine.GameEngine.SET_CHANCE
  }
}
