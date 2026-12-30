package com.example.froddom

import com.example.froddom.domain.CrownRune
import com.example.froddom.domain.CrownRunes
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.PassiveTree
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RuneSwap
import com.example.froddom.domain.SharedStash
import com.example.froddom.domain.StashTab
import com.example.froddom.ui.NO_RUNES_HINT
import com.example.froddom.ui.SocketPart
import com.example.froddom.ui.socketParts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Session 106: a Jewel Socket's panel, part by part in the order it is drawn: a rune's lore belongs to the rune, not to the comparison. */
class Session106Test {
  private fun rune(id: Long, kind: CrownRune) = CrownRunes.roll(kind, 28, Rarity.RARE, id, Random(id.toInt()))
  private val socket = PassiveTree.socket("jm")!!
  private val gale = rune(1, CrownRune.EMERALD_GALE)
  private val bare = HeroState(HeroProfile.create("Tester", HeroClass.PALADIN), level = 50, passives = setOf(socket.beside.first().let { k -> PassiveTree.nodes.first { it.keystone == k }.id }), nextItemId = 500)
  private val hero = bare.copy(runes = mapOf("jm" to gale))
  private val title = SocketPart.Compare("Compare Bag & Stash Jewels")
  private val none = SocketPart.NoneLoose("No unequipped Jewels in Bag or Stash")
  private val lore = SocketPart.Lore(NO_RUNES_HINT)

  @Test fun withNothingLooseTheLoreStaysWithTheRuneAndTheComparisonSaysSo() {
    assertTrue(socket.open(hero.passives))
    assertEquals(listOf(SocketPart.Jewel(gale), lore, title, none), socketParts(hero, SharedStash(), socket))
  }

  @Test fun looseRunesOfTheBagAndEveryTabStandUnderTheComparison() {
    val bag = rune(2, CrownRune.CRIMSON_VALOR); val own = rune(3, CrownRune.SAPPHIRE_LANTERN); val shared = rune(4, CrownRune.AMETHYST_VOID)
    val h = hero.copy(bag = listOf(bag), stash = mapOf(StashTab.PERSONAL_1 to listOf(own)))
    val parts = socketParts(h, SharedStash(listOf(shared)), socket)
    assertEquals(listOf(SocketPart.Jewel(gale), lore, title), parts.take(3))
    val rows = parts.drop(3).map { (it as SocketPart.Loose).rune }
    assertEquals(listOf(bag, own, shared), rows.map { it.item })
    for (r in rows) assertTrue("${r.item.name} has gains and losses to show", RuneSwap.delta(h, socket, r.item).lines().let { l -> l.any { it.value > 0 } && l.any { it.value < 0 } })
  }

  @Test fun anEmptySocketSaysWhereRunesComeFromOnlyWhileThereIsNoneToSet() {
    assertEquals(listOf(lore, title, none), socketParts(bare, SharedStash(), socket))
    assertEquals(listOf(title), socketParts(bare.copy(bag = listOf(gale)), SharedStash(), socket).dropLast(1))
  }
}
