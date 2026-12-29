package com.example.froddom

import com.example.froddom.domain.CrownRune
import com.example.froddom.domain.CrownRunes
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.PassiveTree
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RunePlace
import com.example.froddom.domain.RuneSwap
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SharedStash
import com.example.froddom.domain.StashTab
import com.example.froddom.engine.GameEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Session 104: a Crown-Rune in the bag or the stash held against the ones in the Jewel Sockets, and changed for one of them. */
class RuneSwapTest {
  private fun rune(id: Long, kind: CrownRune = CrownRune.CRIMSON_VALOR, level: Int = 28, rarity: Rarity = Rarity.RARE) = CrownRunes.roll(kind, level, rarity, id, Random(id.toInt()))
  /** The shortest way through the web to each of [ids], none of it through a Keystone. */
  private fun way(vararg ids: String): Set<String> = ids.fold(setOf("v1")) { have, id ->
    generateSequence(have.map { listOf(it) }) { ps -> ps.flatMap { p -> PassiveTree.neighbours(p.last()).filter { n -> n == id || PassiveTree.node(n)!!.keystone == null }.map { p + it } } }.flatten().first { it.last() == id }.toSet() + have
  }
  private val base: HeroState = HeroState(HeroProfile.create("Tester", HeroClass.PALADIN), level = 50, passives = way("lk1", "mk1", "pk1"), nextItemId = 500)
  private val jm = PassiveTree.socket("jm")!!
  private val jl = PassiveTree.socket("jl")!!
  private fun all(h: HeroState, s: SharedStash) = (h.bag + h.runes.values + h.stash.values.flatten() + s.items).filter { it.rune != null }.map { it.name to it.stats }.sortedBy { it.toString() }

  @Test fun theHeroOfTheseTestsHasEverySocketOpen() = assertEquals(3, RuneSwap.sockets(base).size)

  // ============================================================== the comparison

  @Test fun theDeltaIsWhatTheHeroReallyGainsAndLoses() {
    val a = rune(1); val b = rune(2, CrownRune.EMERALD_GALE)
    val h = base.copy(runes = mapOf("jm" to a), bag = listOf(b))
    for (s in listOf(jm, jl)) {
      val (after, _) = RuneSwap.swap(h, SharedStash(), s.id, RunePlace.Bag(2), 0)!!
      val real = CrownRunes.bonus(after.runes, h.passives, h.passiveRanks) - CrownRunes.bonus(h.runes, h.passives, h.passiveRanks)
      assertEquals(s.id, real, RuneSwap.delta(h, s, b))
    }
    val lines = RuneSwap.delta(h, jm, b).lines()
    assertTrue("gains and losses both", lines.any { it.value > 0 } && lines.any { it.value < 0 })
    assertTrue("a rune against itself changes nothing", RuneSwap.delta(h, jm, a).lines().isEmpty())
  }

  @Test fun theWeakestSocketedRuneComesFirstAndEmptySocketsLast() {
    val magic = rune(1, level = 30, rarity = Rarity.MAGIC); val low = rune(2, level = 20); val high = rune(3, level = 30)
    fun order(vararg r: Pair<String, Item>) = RuneSwap.sockets(base.copy(runes = mapOf(*r))).map { it.id }
    assertEquals(listOf("jp", "jl", "jm"), order("jm" to high, "jl" to low, "jp" to magic))
    assertEquals("jm", order("jm" to high).first())
    assertTrue("a closed socket is not compared with", RuneSwap.sockets(base.copy(passives = emptySet(), runes = mapOf("jm" to high))).isEmpty())
  }

  // ============================================================== the swap

  @Test fun fromEveryPlaceTheTwoTradePlacesEvenWithNoRoomAnywhere() {
    val old = rune(1); val new = rune(2, CrownRune.SAPPHIRE_LANTERN)
    fun full(n: Int, from: Long) = List(n) { rune(from + it, CrownRune.AMETHYST_VOID) }
    val bag = full(HeroState.BAG_CAPACITY, 100); val tab = full(StashTab.SLOTS, 200); val chest = full(StashTab.SLOTS, 300)
    for (place in listOf(RunePlace.Bag(2), RunePlace.Chest(StashTab.PERSONAL_1, 3), RunePlace.Chest(StashTab.SHARED, 3))) {
      fun List<Item>.with(on: Boolean) = if (on) mapIndexed { i, it -> if (i == 3) new else it } else this
      val h = base.copy(runes = mapOf("jm" to old), bag = bag.with(place is RunePlace.Bag), stash = mapOf(StashTab.PERSONAL_1 to tab.with((place as? RunePlace.Chest)?.tab == StashTab.PERSONAL_1)))
      val s = SharedStash(chest.with((place as? RunePlace.Chest)?.tab == StashTab.SHARED))
      val (h2, s2) = RuneSwap.swap(h, s, "jm", place, 999)!!
      assertEquals("$place", new.name to new.stats, h2.runes.getValue("jm").let { it.name to it.stats })
      assertEquals("under an id of the hero's own", if (place is RunePlace.Bag) 2L else 999L, h2.runes.getValue("jm").id)
      val there = when (place) { is RunePlace.Bag -> h2.bag; is RunePlace.Chest -> if (place.tab.personal) h2.stash.getValue(place.tab) else s2.items }
      assertEquals("the old one lies where the new one lay", old, there[3])
      assertEquals("none lost, none twice", all(h, s), all(h2, s2))
      assertEquals("and through a save", h2, SaveCodec.decode(SaveCodec.encode(h2)))
      assertEquals(s2, SaveCodec.decodeStash(SaveCodec.encodeStash(s2)))
    }
  }

  @Test fun anEmptySocketTakesItAndTheOthersStayAsTheyWere() {
    val a = rune(1); val b = rune(2)
    val h = base.copy(runes = mapOf("jl" to a), stash = mapOf(StashTab.PERSONAL_1 to listOf(b, rune(3))))
    val (h2, _) = RuneSwap.swap(h, SharedStash(), "jm", RunePlace.Chest(StashTab.PERSONAL_1, 0), 9)!!
    assertEquals(a, h2.runes["jl"]); assertEquals(b.copy(id = 9), h2.runes["jm"])
    assertEquals(listOf(3L), h2.stash.getValue(StashTab.PERSONAL_1).map { it.id })
  }

  @Test fun itIsRefusedWithAReasonAndChangesNothing() {
    val b = rune(2)
    val h = base.copy(bag = listOf(b, LootGenerator(Random(3)).roll(itemLevel = 20).copy(id = 7)))
    fun no(h: HeroState, socket: String, place: RunePlace) { assertNotNull(RuneSwap.blocker(h, SharedStash(), socket, place)); assertNull(RuneSwap.swap(h, SharedStash(), socket, place, 9)) }
    no(h, "jm", RunePlace.Bag(99)); no(h, "jm", RunePlace.Bag(7)); no(h, "nowhere", RunePlace.Bag(2)); no(h, "jm", RunePlace.Chest(StashTab.SHARED, 0))
    no(h.copy(passives = emptySet()), "jm", RunePlace.Bag(2)); no(h.copy(level = 1), "jm", RunePlace.Bag(2))
  }

  @Test fun theEngineSavesHeroAndSharedTabTogether() {
    val g = GameEngine(base.copy(runes = mapOf("jm" to rune(1))), initialStash = SharedStash(listOf(rune(2, CrownRune.EMERALD_GALE))))
    assertEquals(listOf("Shared"), RuneSwap.loose(g.hero, g.stash).map { it.place.label })
    val before = all(g.hero, g.stash)
    assertTrue(g.swapRune("jm", RunePlace.Chest(StashTab.SHARED, 0)))
    assertTrue(g.stashDirty)
    val saved = SaveCodec.decode(SaveCodec.encode(g.saveState()))!!
    assertEquals(before, all(saved, SaveCodec.decodeStash(SaveCodec.encodeStash(g.stash))))
    assertEquals(CrownRune.EMERALD_GALE, saved.runes.getValue("jm").rune)
    assertTrue("its id is spent", saved.nextItemId > saved.runes.getValue("jm").id)
    assertFalse(g.swapRune("jm", RunePlace.Chest(StashTab.SHARED, 5)))
  }
}
