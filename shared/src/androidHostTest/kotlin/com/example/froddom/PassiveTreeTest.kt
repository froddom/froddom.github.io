package com.example.froddom

import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.PassiveBranch
import com.example.froddom.domain.PassiveTree
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PassiveTreeTest {

  private fun hero(level: Int) = HeroState(HeroProfile.create("", HeroClass.PALADIN), level = level)

  @Test fun thirtySixNodesInFourBranchesWithKeystones() {
    assertEquals(4, PassiveBranch.entries.size)
    assertEquals(36, PassiveTree.nodes.size)
    PassiveBranch.entries.forEach { b ->
      assertEquals(9, PassiveTree.nodes.count { it.branch == b })
      assertEquals("one root per branch", 1, PassiveTree.nodes.count { it.branch == b && it.root })
      assertEquals("one keystone per branch", 1, PassiveTree.nodes.count { it.branch == b && it.keystone != null })
    }
    assertEquals(36, PassiveTree.nodes.map { it.id }.toSet().size)
    // Every Session 1 node id survives (they are persisted in saves).
    for (b in listOf("v", "h", "s", "g")) for (i in 1..4) assertTrue(PassiveTree.node("$b$i") != null)
    PassiveTree.nodes.forEach { assertTrue("${it.id} lies inside the canvas", it.x in 0f..1f && it.y in 0f..1f) }
  }

  @Test fun webIsFullyConnected() {
    val seen = mutableSetOf("v1")
    val queue = ArrayDeque(listOf("v1"))
    while (queue.isNotEmpty()) PassiveTree.neighbours(queue.removeFirst()).forEach { if (seen.add(it)) queue += it }
    assertEquals(PassiveTree.nodes.map { it.id }.toSet(), seen)
    assertTrue("cross-branch links exist", PassiveTree.links.any { (a, b) -> PassiveTree.node(a)!!.branch != PassiveTree.node(b)!!.branch })
  }

  @Test fun eachLevelGrantsOnePoint() {
    assertEquals(0, hero(1).unspentPoints)
    assertEquals(4, hero(5).unspentPoints)
    val (levelled, gained) = hero(1).gainXp(10_000)
    assertTrue(gained >= 2)
    assertEquals(gained, levelled.unspentPoints)
  }

  @Test fun mustStartAtARootAndGrowAlongLinks() {
    val h = hero(3)
    assertNull("v4 is not adjacent to anything owned", h.allocate("v4"))
    val one = h.allocate("v1")
    assertNotNull(one)
    val two = one!!.allocate("v2")
    assertNotNull(two)
    assertEquals(0, two!!.unspentPoints)
    assertNull("out of points", two.allocate("v3"))
  }

  @Test fun cannotAllocateTwiceOrWithoutPoints() {
    assertFalse(PassiveTree.canAllocate("v1", emptySet(), 0))
    assertFalse(PassiveTree.canAllocate("v1", setOf("v1"), 3))
    assertFalse(PassiveTree.canAllocate("nope", emptySet(), 3))
    assertTrue(PassiveTree.canAllocate("s1", emptySet(), 1))
  }

  @Test fun allocatedNodesModifyHeroStats() {
    val h = hero(3)
    val after = h.allocate("v1")!!.allocate("v2")!!
    assertEquals(h.stats.maxHp + 16, after.stats.maxHp) // Session 10 values (were +25 / +12)
    assertEquals(h.stats.armour + 8, after.stats.armour)
  }
}
