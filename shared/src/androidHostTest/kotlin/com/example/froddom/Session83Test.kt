package com.example.froddom

import com.example.froddom.domain.RiftCrests
import com.example.froddom.domain.RiftModifier
import com.example.froddom.sim.CampaignBot
import com.example.froddom.sim.ClimbRun
import com.example.froddom.sim.LadderClimb
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 83: ladder climbs on crafted Rare Crests and Star-Lenses. (A played one is in [Session82Test], beside the plain climb it is held against.) */
class Session83Test {
  @Test
  fun aCraftedMapHasFourModifiersOfAnyKind() {
    val random = Random(83)
    val rolled = List(600) { CampaignBot.rareMods(random) }
    assertTrue(rolled.all { it.size == 4 && it.distinct().size == 4 })
    assertEquals("the most common Rare there is", RiftCrests.MIN_RARE_MODS, CampaignBot.RARE_MODS)
    // Each of the twelve is on a third of the maps, brutal or not.
    for (m in RiftModifier.entries) assertEquals(m.name, 200f, rolled.count { m in it }.toFloat(), 50f)
  }

  @Test
  fun lostTriesAreCountedUnderEveryModifierOfTheMap() {
    val a = listOf(RiftModifier.REFLECT_PHYSICAL, RiftModifier.PACK_SIZE)
    val b = listOf(RiftModifier.PACK_SIZE)
    val runs = listOf(ClimbRun(5, 47, false, 1, true, 9f, a), ClimbRun(5, 47, true, 0, true, 9f, b), ClimbRun(6, 47, true, 0, true, 9f, a))
    fun toll(m: RiftModifier) = LadderClimb.Toll(m, runs).let { it.tries to it.lost }
    assertEquals(2 to 50f, toll(RiftModifier.REFLECT_PHYSICAL))
    assertEquals(3 to 100f / 3f, toll(RiftModifier.PACK_SIZE))
    assertEquals(0 to 0f, toll(RiftModifier.NO_REGEN))
  }
}
