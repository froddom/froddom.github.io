package com.example.froddom

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.example.froddom.domain.BuildGuides
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.PassiveTree
import com.example.froddom.domain.Progression
import com.example.froddom.ui.WebCamera
import com.example.froddom.ui.WebLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Session 104: every step of every Build Suggestion joins what the hero already holds, whatever they took before, and the web shows it so. */
class BuildGuideRoadTest {
  private fun hero(c: HeroClass, level: Int) = HeroState(HeroProfile.create("Barnaby", c), level = level)
  private fun joined(id: String, held: Set<String>): Boolean = PassiveTree.node(id)!!.let { n ->
    id in held || n.root || (n.requires?.let { it in held } ?: PassiveTree.links.any { (a, b) -> a == id && b in held || b == id && a in held })
  }

  @Test fun everyPresetIsJoinedStepByStepFromTheFirstPointToTheLast() {
    for (g in BuildGuides.ALL) {
      assertEquals(g.id, Progression.MAX_LEVEL - 1, g.path.size)
      var h = hero(g.heroClass, 1)
      g.path.forEachIndexed { i, id ->
        h = h.copy(level = i + 2)
        assertTrue("${g.id}, point ${i + 1}: $id joins nothing held", joined(id, h.passives))
        assertEquals("${g.id}, point ${i + 1}", id, g.next(h))
        h = checkNotNull(h.allocate(id)) { "${g.id}, point ${i + 1}: $id" }
      }
      assertNull(g.next(h))
    }
  }

  @Test fun falconsEyeLeadsStraightToDeadeyeHawk() {
    assertTrue("pc1" in PassiveTree.neighbours("pk1"))
    val h = listOf("v1", "v3", "v4", "v8", "pc1", "pc1", "pc1").fold(hero(HeroClass.PALADIN, 20)) { h, id -> h.allocate(id)!! }
    assertEquals("pk1", BuildGuides.of("cat_hawk")!!.next(h))
    assertNotNull(h.allocate("pk1"))
  }

  /** Heroes who spent up to 30 points anyhow: what they are told can always be taken, and in the end the path is held but for what a rival Keystone shuts. */
  @Test fun whoeverStrayedIsToldOnlyWhatTheyCanTake() {
    for (g in BuildGuides.ALL) for (seed in 1..60) {
      val random = Random(seed)
      var h = hero(g.heroClass, 200)
      repeat(random.nextInt(31)) { h = h.allocate(PassiveTree.nodesFor(g.heroClass).filter { h.canAllocate(it.id) }.random(random).id)!! }
      var steps = 0
      while (true) {
        val id = g.next(h) ?: break
        assertTrue("${g.id} #$seed: $id joins nothing held", joined(id, h.passives))
        h = checkNotNull(h.allocate(id)) { "${g.id} #$seed: $id can't be taken" }
        assertTrue("${g.id} #$seed goes round in circles", ++steps <= 120)
      }
      for (id in g.path.toSet() - h.passives) assertNotNull("${g.id} #$seed: $id left out", PassiveTree.lockedBy(id, h.passives))
    }
  }

  @Test fun aStrayedHeroGoesTheShortestWay() {

    val g = BuildGuides.of("cat_hawk")!!
    val h = hero(HeroClass.PALADIN, 50).copy(passives = setOf("v1", "v3"))
    assertEquals("v4", g.next(h))
    val gap = hero(HeroClass.PALADIN, 50).copy(passives = setOf("v1", "v3", "v4", "v8", "pk1", "v6", "s1", "s2", "s4", "s6", "s3", "g1", "g3", "g4", "g8", "v2", "v7", "pc1"), passiveRanks = mapOf("pc1" to 3))
    assertEquals("Windrunner is two away, by Shadow", "s8", g.next(gap))
  }

  /** The complaint: Dawnblade stands in the middle of the link, and no road leads through it. The link goes round every Mastery it would cross. */
  @Test fun noLinkIsDrawnThroughAMastery() {
    for (size in listOf(Size(870f, 600f), Size(330f, 470f), Size(520f, 250f))) for (c in HeroClass.entries) {
      val web = WebLayout(size, 1f, WebCamera(), c)
      for ((a, b) in PassiveTree.links) {
        val from = web.at(PassiveTree.node(a)!!); val to = web.at(PassiveTree.node(b)!!)
        val bend = web.bend(PassiveTree.node(a)!!, PassiveTree.node(b)!!)
        for (m in PassiveTree.masteriesOf(c)) for (i in 0..40) {
          val t = i / 40f
          val p: Offset = if (bend == null) from * (1 - t) + to * t else from * ((1 - t) * (1 - t)) + bend * (2 * t * (1 - t)) + to * (t * t)
          assertTrue("$c $size: $a to $b runs through ${m.name}", (p - web.at(m)).getDistance() > web.radius(m))
        }
      }
    }
  }
}
