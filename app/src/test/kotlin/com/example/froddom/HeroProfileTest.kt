package com.example.froddom

import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.NameGenerator
import com.example.froddom.domain.QuestState
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.Skill
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HeroProfileTest {

  @Test fun blankNamesFallBackToClassDefaults() {
    assertEquals("Sir Marmalade", HeroProfile.create("   ", HeroClass.PALADIN).name)
    assertEquals("Pip", HeroProfile.create("", HeroClass.WARLOCK).name)
  }

  @Test fun namesAreSanitisedAndCapped() {
    assertEquals("Lady Nettle", HeroProfile.sanitizeName("  Lady   Nettle!!  "))
    assertEquals("O'Hare-Pip", HeroProfile.sanitizeName("O'Hare-Pip<script>").take(10))
    val long = HeroProfile.create("A".repeat(40), HeroClass.PALADIN)
    assertEquals(HeroProfile.MAX_NAME_LENGTH, long.name.length)
  }

  @Test fun randomNamesAreValidAndVaried() {
    val rnd = Random(1)
    val names = List(200) { NameGenerator.next(rnd) }
    names.forEach {
      assertTrue(it, it.length <= HeroProfile.MAX_NAME_LENGTH)
      assertEquals(it, HeroProfile.sanitizeName(it))
    }
    assertTrue(names.toSet().size > 50)
  }

  @Test fun classesHaveTheirSignatureKits() {
    assertEquals(
      listOf(Skill.SUNBEAM_CLEAVE, Skill.CONSECRATED_SLAM, Skill.AEGIS_OF_PURR, Skill.PAW_STEP_DASH),
      HeroClass.PALADIN.skills,
    )
    assertEquals(listOf(Skill.VOID_BOLT, Skill.BRAMBLE_HEX, Skill.SOUL_SIPHON, Skill.BURROW_BLINK), HeroClass.WARLOCK.skills)
    val pal = HeroClass.PALADIN.baseStats
    val war = HeroClass.WARLOCK.baseStats
    assertTrue(pal.maxHp > war.maxHp && pal.armour > war.armour)
    assertTrue(war.maxMana > pal.maxMana && war.spellPowerPct > pal.spellPowerPct)
  }

  @Test fun saveRoundTripsTheWholeHero() {
    val gen = LootGenerator(Random(4))
    val items = List(6) { gen.roll(itemLevel = 4) }
    var hero = HeroState(HeroProfile.create("Dame Hazel; Jr, 2", HeroClass.WARLOCK), level = 4, xp = 33, gold = 321, bag = items)
    hero = hero.equip(items[0])!!.allocate("h1")!!.allocate("h2")!!
    hero = hero.copy(quest = QuestState().accept().onBriarKill().onBriarKill(), flask = hero.flask.drink()!!, nextItemId = gen.nextId)
    val decoded = SaveCodec.decode(SaveCodec.encode(hero))
    assertEquals(hero, decoded)
  }

  @Test fun corruptSavesDecodeToNull() {
    assertNull(SaveCodec.decode(null))
    assertNull(SaveCodec.decode("garbage"))
    assertNull(SaveCodec.decode("v1\nclass=DRAGON"))
  }
}
