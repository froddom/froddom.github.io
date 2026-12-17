package com.example.froddom

import com.example.froddom.domain.Item
import com.example.froddom.domain.LootFilter
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.MinRarity
import com.example.froddom.domain.QuestLedger
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RiftState
import com.example.froddom.domain.ForgingPotential
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Interaction
import com.example.froddom.engine.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Session 24: the Kotlin Multiplatform move (shared Android + Wasm code) and the named loot pickup prompt. */
class Session24Test {

  private fun whites(gen: LootGenerator) = generateSequence { gen.roll(3) }.filter { it.rarity == Rarity.NORMAL }

  @Test fun theLootPromptNamesTheNearestItemAndCountsTheRest() {
    val g = plainEngine(hero(level = 3))
    g.toTheHollow()
    val gen = LootGenerator(Random(11))
    val (near, far) = whites(gen).take(2).toList()
    g.dropItem(far, g.pos + Vec2(1.2f, 0f))
    g.dropItem(near, g.pos + Vec2(0.4f, 0f))
    g.idle(5)
    val pick = g.interaction() as Interaction.PickUp
    assertEquals(near, pick.drop.item)
    assertEquals("Pick up ${near.name}", pick.label)
    assertEquals("one more item is within reach", 1, pick.more)

    // An item beyond pickup reach is not counted.
    g.dropItem(whites(gen).first(), g.pos + Vec2(GameEngine.PICKUP_RADIUS + 1.5f, 0f))
    g.idle(5)
    assertEquals(1, (g.interaction() as Interaction.PickUp).more)

    // Picking the nearest up names the next one, with nothing more to count.
    g.interact()
    val next = g.interaction() as Interaction.PickUp
    assertEquals("Pick up ${far.name}", next.label)
    assertEquals(0, next.more)
  }

  @Test fun theLootPromptSkipsAndUncountsFilteredItems() {
    val g = plainEngine(hero(level = 3))
    g.toTheHollow()
    val gen = LootGenerator(Random(5))
    val white: Item = whites(gen).first()
    val blue = generateSequence { gen.roll(3, minRarity = Rarity.MAGIC) }.first { it.rarity == Rarity.MAGIC }
    g.dropItem(white, g.pos + Vec2(0.2f, 0f))
    g.dropItem(blue, g.pos + Vec2(0.9f, 0f))
    g.idle(5)
    assertEquals(white, (g.interaction() as Interaction.PickUp).drop.item)
    g.setLootFilter(LootFilter(minRarity = MinRarity.MAGIC))
    val pick = g.interaction() as Interaction.PickUp
    assertEquals("the hidden white is neither named nor counted", "Pick up ${blue.name}", pick.label)
    assertEquals(0, pick.more)
    g.interact()
    assertNull(g.interaction())
  }

  @Test fun portableReplacementsKeepTheirJvmResults() {
    // ForgingPotential used Math.floorMod; Kotlin's Long.mod is the same floor modulo, so stored budgets don't move.
    for (id in listOf(-987654321L, -1L, 0L, 1L, 42L, Long.MAX_VALUE, Long.MIN_VALUE)) {
      for (lvl in listOf(1, 12, 30)) {
        val r = ForgingPotential.rangeFor(lvl)
        var z = id * -0x61c8864680b583ebL + lvl * 0x3C6EF372FE94F82BL
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        z = z xor (z ushr 31)
        assertEquals(r.first + Math.floorMod(z, (r.last - r.first + 1).toLong()).toInt(), ForgingPotential.initial(id, lvl))
      }
    }
    // RiftState.decodeTiers used a TreeSet: still ascending.
    assertEquals(listOf(1, 2, 3, 7, 9, 12), RiftState.decodeTiers("12.7.1-3.9").toList())
    // QuestLedger sorted creature kills with toSortedMap: still sorted by name.
    val ledger = QuestLedger(creatureKills = mapOf("THORNRAT" to 2, "BRISTLEBOAR" to 1, "RAT_KNIGHT" to 3))
    assertTrue(ledger.encode().indexOf("C:BRISTLEBOAR") < ledger.encode().indexOf("C:RAT_KNIGHT"))
    assertTrue(ledger.encode().indexOf("C:RAT_KNIGHT") < ledger.encode().indexOf("C:THORNRAT"))
  }
}
