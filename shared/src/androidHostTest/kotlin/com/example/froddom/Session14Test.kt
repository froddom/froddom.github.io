package com.example.froddom

import com.example.froddom.domain.Affix
import com.example.froddom.domain.AffixType
import com.example.froddom.domain.Blacksmith
import com.example.froddom.domain.ClassBaseMode
import com.example.froddom.domain.ClassBases
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.Equipment
import com.example.froddom.domain.ForgeResult
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.Item
import com.example.froddom.domain.ItemSet
import com.example.froddom.domain.LootFilter
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.MinRarity
import com.example.froddom.domain.OrbCrafting
import com.example.froddom.domain.OrbPouch
import com.example.froddom.domain.ParodyRelic
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SideQuest
import com.example.froddom.domain.Slot
import com.example.froddom.domain.SlotGroup
import com.example.froddom.domain.StatKind
import com.example.froddom.domain.Stats
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.DamageTag
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.LootDrop
import com.example.froddom.engine.Vec2
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 14: the Loot Filter pane and the class-flavored signature bases with native implicits. */
class Session14Test {
  private val gen = LootGenerator(Random(14))

  /** A plain (non-signature) item of [rarity] on the first base of [slot], at [iLvl]. */
  private fun item(slot: Slot, rarity: Rarity = Rarity.NORMAL, iLvl: Int = 10): Item {
    val base = LootGenerator.BASES.first { it.slot == slot && !it.signature }
    val affixes = List(rarity.minAffixes) { Affix(AffixType.ROLLABLE[it], 5) }
    return Item(gen.reserveId(), base.name, slot, rarity, iLvl, base.implicit(iLvl), affixes, base.name)
  }

  private fun signature(name: String, rarity: Rarity = Rarity.NORMAL, iLvl: Int = 10): Item {
    val base = LootGenerator.base(name)!!
    return Item(gen.reserveId(), name, base.slot, rarity, iLvl, base.implicit(iLvl), emptyList(), name)
  }

  private val relic get() = gen.roll(9, minRarity = Rarity.RELIC, slot = Slot.BOOTS, parodies = false)
  private val setPiece get() = gen.setItem(ItemSet.entries.first().pieces.first { it.slot == Slot.CHEST }, 3)

  // ---- 1. Loot Filter rules ----

  @Test fun minimumRarityHidesBelowTheFloor() {
    val p = HeroClass.PALADIN
    val (white, blue, yellow) = listOf(Rarity.NORMAL, Rarity.MAGIC, Rarity.RARE).map { item(Slot.CHEST, it) }
    LootFilter().let { f -> assertTrue(listOf(white, blue, yellow).all { f.shows(it, p) }) }
    LootFilter(minRarity = MinRarity.MAGIC).let { f ->
      assertFalse(f.shows(white, p)); assertTrue(f.shows(blue, p)); assertTrue(f.shows(yellow, p))
    }
    LootFilter(minRarity = MinRarity.RARE).let { f ->
      assertFalse(f.shows(white, p)); assertFalse(f.shows(blue, p)); assertTrue(f.shows(yellow, p))
    }
  }

  @Test fun minimumItemLevelHidesLowGearButNeverSetsOrRelics() {
    val p = HeroClass.WARLOCK
    val f = LootFilter(minItemLevel = 12)
    assertFalse(f.shows(item(Slot.RING, Rarity.RARE, iLvl = 11), p))
    assertTrue(f.shows(item(Slot.RING, Rarity.RARE, iLvl = 12), p))
    assertTrue("Set pieces below the floor still show", f.shows(setPiece, p))
    assertTrue("Relics below the floor still show", f.shows(relic, p))
    assertEquals(LootFilter.MAX_ITEM_LEVEL, f.withMinItemLevel(99).minItemLevel)
    assertEquals(0, f.withMinItemLevel(-3).minItemLevel)
  }

  @Test fun helmsAndRingsOnlyHidesEveryOtherSlot() {
    val p = HeroClass.TEDDY_GUARDIAN
    val f = LootFilter(slots = setOf(SlotGroup.HELMS, SlotGroup.RINGS))
    val shown = Slot.entries.filter { f.shows(item(it, Rarity.MAGIC), p) }.toSet()
    assertEquals(setOf(Slot.HEAD, Slot.RING), shown)
    assertTrue("toggling a group back on shows it", f.toggle(SlotGroup.BOOTS).shows(item(Slot.BOOTS, Rarity.MAGIC), p))
    // Session 25: the off hand has its own toggle; Weapon is the main hand only.
    assertFalse("Weapon no longer covers the off hand", LootFilter(slots = setOf(SlotGroup.WEAPONS)).shows(item(Slot.OFF_HAND), p))
    assertTrue(LootFilter(slots = setOf(SlotGroup.OFF_HAND)).shows(item(Slot.OFF_HAND), p))
    // Safety overrides: a Set chest and Relic boots show though neither slot group is on.
    assertTrue(f.shows(setPiece, p))
    assertTrue(f.shows(relic, p))
  }

  @Test fun theStrictestFilterNeverHidesSetsRelicsOrbsShardsGoldOrQuestItems() {
    val strict = LootFilter(minRarity = MinRarity.RARE, minItemLevel = 30, slots = emptySet(), classBases = ClassBaseMode.ONLY)
    val g = plainEngine(hero(level = 12).copy(lootFilter = strict))
    val at = g.pos
    assertTrue(g.lootVisible(LootDrop(901, at, null, orb = CraftOrb.EXALT)))
    assertTrue(g.lootVisible(LootDrop(902, at, null, shards = 4)))
    assertTrue(g.lootVisible(LootDrop(903, at, null, gold = 12)))
    assertTrue(g.lootVisible(LootDrop(904, at, null, token = SideQuest.SCOUT_TAGS)))
    assertTrue(g.lootVisible(LootDrop(905, at, setPiece)))
    assertTrue(g.lootVisible(LootDrop(906, at, relic)))
    assertTrue(g.lootVisible(LootDrop(907, at, gen.parodyRelic(ParodyRelic.entries.first(), 12))))
    assertFalse(g.lootVisible(LootDrop(908, at, item(Slot.RING, Rarity.RARE, iLvl = 29))))
  }

  @Test fun hiddenGearStaysOnTheGroundAndOffTheLootButton() {
    val g = plainEngine(hero(level = 3))
    g.toTheHollow()
    val boots = item(Slot.BOOTS, Rarity.RARE, iLvl = 3)
    g.dropItem(boots, g.pos + Vec2(0.5f, 0f))
    g.idle(20)
    g.setLootFilter(LootFilter(slots = setOf(SlotGroup.HELMS, SlotGroup.RINGS)))
    assertEquals(null, g.interaction())
    assertEquals("still on the ground", 1, g.drops.count { it.item == boots })
    g.setLootFilter(g.hero.lootFilter.toggle(SlotGroup.BOOTS))
    assertTrue(g.lootVisible(g.drops.single { it.item == boots }))
  }

  @Test fun classBaseModesHighlightOrKeepOnlyTheHerosPreferredBases() {
    val scepter = signature("Sun-Scepter", iLvl = 4)
    val staff = signature("Bramble-Staff", iLvl = 4)
    val plainSword = item(Slot.MAIN_HAND, Rarity.RARE, iLvl = 14)
    val plainHelm = item(Slot.HEAD, Rarity.RARE, iLvl = 14)
    val ring = item(Slot.RING, Rarity.RARE, iLvl = 14)
    val strict = LootFilter(minRarity = MinRarity.RARE, minItemLevel = 10, slots = setOf(SlotGroup.RINGS))
    val p = HeroClass.PALADIN
    assertFalse("Off: a white low scepter fails the rules", strict.shows(scepter, p))
    val hi = strict.copy(classBases = ClassBaseMode.HIGHLIGHT)
    assertTrue(hi.shows(scepter, p))
    assertTrue(hi.highlights(scepter, p))
    assertFalse("another class's base is not starred", hi.highlights(staff, p))
    assertFalse(hi.shows(staff, p))
    assertTrue("Highlight leaves the rest alone", hi.shows(ring, p))
    val only = LootFilter(classBases = ClassBaseMode.ONLY)
    assertTrue(only.shows(scepter, p))
    // Session 21: the Fang-Dirk now belongs to the Weasel Skirmisher, so the Paladin's ONLY filter hides it.
    assertFalse(only.shows(signature("Fang-Dirk"), p))
    assertTrue(only.shows(signature("Fang-Dirk"), HeroClass.WEASEL_SKIRMISHER))
    assertFalse(only.shows(plainSword, p))
    assertFalse(only.shows(plainHelm, p))
    assertFalse(only.shows(staff, p))
    assertTrue("Only touches weapons & helms", only.shows(ring, p))
    assertTrue(only.shows(item(Slot.OFF_HAND), p))
    assertTrue(only.shows(staff, HeroClass.WARLOCK))
    assertEquals(listOf("Oak-Maul", "Full Visor"), ClassBases.preferred(HeroClass.TEDDY_GUARDIAN).map { it.name })
  }

  @Test fun theFilterIsSavedPerHeroAndOldSavesMigrate() {
    val f = LootFilter(MinRarity.RARE, 17, setOf(SlotGroup.HELMS, SlotGroup.RINGS), ClassBaseMode.HIGHLIGHT)
    val back = SaveCodec.decode(SaveCodec.encode(hero(level = 5).copy(lootFilter = f)))!!
    assertEquals(f, back.lootFilter)
    assertEquals(f, LootFilter.decode(f.encode()))
    val none = LootFilter(slots = emptySet())
    assertEquals(none, LootFilter.decode(none.encode()))
    assertEquals("Session 8 Hide Normal Gear", LootFilter(minRarity = MinRarity.MAGIC), LootFilter.decode("hideNormal"))
    assertEquals(LootFilter(), LootFilter.decode(""))
    assertEquals(LootFilter(), LootFilter.decode(null))
    assertEquals("corrupt parts fall back", LootFilter(minItemLevel = 30), LootFilter.decode("rarity:BOGUS,ilvl:400,class:??"))
    val legacy = SaveCodec.encode(hero(level = 5)).lines().map { if (it.startsWith("filters=")) "filters=hideNormal" else it }.joinToString("\n")
    assertEquals(MinRarity.MAGIC, SaveCodec.decode(legacy)!!.lootFilter.minRarity)
    assertFalse(LootFilter().active)
    assertTrue(f.active)
  }

  // ---- 2. Class-flavored bases ----

  @Test fun signatureBasesCarryTheirNativeImplicits() {
    fun kinds(name: String) = LootGenerator.base(name)!!.implicit(12).lines().map { it.kind }.toSet()
    assertTrue(kinds("Sun-Scepter").containsAll(setOf(StatKind.DAMAGE_PCT, StatKind.HOLY_DAMAGE)))
    assertTrue(kinds("Bramble-Staff").containsAll(setOf(StatKind.SPELL_POWER, StatKind.SHADOW_DAMAGE)))
    assertTrue(kinds("Oak-Maul").contains(StatKind.HEAVY_HIT))
    assertTrue(kinds("Fang-Dirk").containsAll(setOf(StatKind.ATTACK_SPEED, StatKind.CRIT)))
    assertEquals(setOf(StatKind.ARMOUR), kinds("Full Visor"))
    assertEquals(setOf(StatKind.MAX_HP, StatKind.COOLDOWN_REDUCTION), kinds("Runed Circlet"))
    assertEquals(setOf(StatKind.MOVE_SPEED, StatKind.EVASION), kinds("Shadow Hood"))
    assertEquals(7, ClassBases.ALL.size)
    ClassBases.ALL.forEach {
      assertTrue(it.slot == Slot.MAIN_HAND || it.slot == Slot.HEAD)
      assertTrue("${it.name} grows with iLvl", it.implicit(25).lines().sumOf { l -> l.value } > it.implicit(5).lines().sumOf { l -> l.value })
    }
    // They drop from iLvl 4 (Req Lv 4) and never below.
    val rolls = List(3000) { gen.roll(itemLevel = 3) } + List(3000) { gen.roll(itemLevel = 8) }
    assertTrue(rolls.filter { it.itemLevel == 3 }.none { ClassBases.signatureOf(it) != null })
    val found = rolls.mapNotNull { ClassBases.signatureOf(it)?.name }.toSet()
    assertEquals(ClassBases.ALL.map { it.name }.toSet(), found)
    assertEquals(4, signature("Shadow Hood", iLvl = 4).requiredLevel)
  }

  @Test fun implicitsSurviveEveryOrbAndTheTemper() {
    val loot = LootGenerator(Random(5), 500)
    val start = signature("Sun-Scepter", iLvl = 16)
    val implicit = start.implicit
    var item = start
    for (orb in listOf(CraftOrb.TRANSMUTATION, CraftOrb.ALTERATION, CraftOrb.REGAL, CraftOrb.EXALT, CraftOrb.CHAOS, CraftOrb.MOONSTONE)) {
      item = OrbCrafting.apply(orb, item, loot)
      assertEquals("$orb keeps the implicit", implicit, item.implicit)
      assertEquals("$orb keeps the base", "Sun-Scepter", item.baseName)
    }
    assertEquals(Rarity.RARE, item.rarity)
    val tempered = Blacksmith.temper(item)
    assertEquals(implicit, tempered.implicit)
    assertTrue("Tempering grows the implicit's effect", tempered.stats.holyDamagePct > item.stats.holyDamagePct)
    // The full hero craft flow (Forging Potential, pouch) keeps it too, and it survives a save.
    val hood = signature("Shadow Hood", iLvl = 12)
    val h = hero(HeroClass.WARLOCK, level = 12).copy(bag = listOf(hood), orbs = OrbPouch().add(CraftOrb.TRANSMUTATION))
    val made = (OrbCrafting.craft(h, hood.id, CraftOrb.TRANSMUTATION, loot) as ForgeResult.Success).hero.bag.single()
    assertEquals(Rarity.MAGIC, made.rarity)
    assertEquals(hood.implicit, made.implicit)
    val back = SaveCodec.decode(SaveCodec.encode(h.copy(bag = listOf(made))))!!.bag.single()
    assertEquals(made, back)
    assertTrue(back.implicit.evasionPct > 0)
  }

  @Test fun preSessionFourteenStatStringsStillLoad() {
    val save = SaveCodec.encode(hero(level = 4).copy(bag = listOf(item(Slot.CHEST))))
    // Trim every item's implicit stat string to its 15 Session 13 values.
    val old = save.lines().joinToString("\n") { line ->
      if (!line.startsWith("item=")) line else line.split(";").toMutableList().also { p -> p[6] = p[6].split(",").take(15).joinToString(",") }.joinToString(";")
    }
    val back = SaveCodec.decode(old)!!
    assertNotNull(back.bag.singleOrNull())
    assertEquals(item(Slot.CHEST).implicit, back.bag.single().implicit)
  }

  @Test fun classDamageTagsAddTheirImplicitPercent() {
    val stats = Stats(holyDamagePct = 50, shadowDamagePct = 20, heavyHitPct = 30)
    fun hit(tag: DamageTag) = CombatEngine.heroHit(stats, HeroClass.PALADIN, 10, 1f, Random(3), tag).amount
    assertEquals(hit(DamageTag.PLAIN) * 1.5f, hit(DamageTag.HOLY), 0.01f)
    assertEquals(hit(DamageTag.PLAIN) * 1.2f, hit(DamageTag.SHADOW), 0.01f)
    assertEquals(hit(DamageTag.PLAIN) * 1.3f, hit(DamageTag.HEAVY), 0.01f)
  }

  @Test fun evasionSlipsCreatureBlowsButNeverABossRing() {
    val hood = signature("Shadow Hood").copy(implicit = Stats(evasionPct = 60))
    val h = hero(HeroClass.WARLOCK, level = 20).copy(equipment = Equipment(mapOf(Slot.HEAD to hood)))
    val g = plainEngine(h)
    assertEquals(60, g.stats.evasionPct)
    val creature = g.enemies.first { !it.type.isBoss }
    val boss = g.enemies.first { it.type.isBoss }
    val evaded = List(400) { val before = g.hp; g.hurtHero(0.5f, creature); before == g.hp }.count { it }
    // Capped at 30%: ~120 of 400.
    assertTrue("evaded $evaded", evaded in 85..160)
    assertTrue(List(100) { val before = g.hp; g.hurtHero(0.5f, boss); before == g.hp }.none { it })
    assertEquals(30, GameEngine.MAX_EVASION)
  }
}
