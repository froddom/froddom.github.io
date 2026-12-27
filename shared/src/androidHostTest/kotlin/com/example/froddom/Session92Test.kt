package com.example.froddom

import com.example.froddom.engine.Champions
import com.example.froddom.engine.FxKind
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hazard
import com.example.froddom.engine.HazardKind
import com.example.froddom.engine.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 92: an Arcane champion's homing orb strikes the hero once and is gone, instead of sitting on them and pulsing. */
class Session92Test {
  private val dt = 1f / 60f
  private val damage = 1000f

  private fun onTheTrail(): GameEngine = plainEngine(hero(level = 6).unkillable()).also { it.toTheHollow(); it.hp = it.stats.maxHp.toFloat(); it.hazards.clear() }
  private fun GameEngine.loose(at: Vec2) = Hazard(HazardKind.ARCANE_ORB, at, Champions.ORB_RADIUS, Champions.ORB_SECONDS, damage, 6).also { hazards += it }
  private fun GameEngine.bursts() = effects.count { it.kind == FxKind.SHADOW_STEP }

  /** Steps for [seconds], giving the number of frames in which the hero lost life. */
  private fun GameEngine.blows(seconds: Float, move: Vec2 = Vec2.ZERO, each: () -> Unit = {}): Int {
    var blows = 0
    repeat((seconds / dt).toInt()) {
      val before = hp
      update(dt, move, false)
      if (hp < before - 1f) blows++
      each()
    }
    return blows
  }

  @Test fun anOrbStrikesOnceAndIsGoneInTheSameFrame() {
    val g = onTheTrail()
    val orb = g.loose(g.pos + Vec2(3f, 0f))
    var struckAt = -1
    var frame = 0
    var burst = false
    val blows = g.blows(Champions.ORB_SECONDS + 1f) {
      frame++
      if (struckAt < 0 && g.hp < g.stats.maxHp - 1f) {
        struckAt = frame
        burst = g.bursts() == 1
        assertFalse("removed on impact", orb in g.hazards)
      }
      if (struckAt < 0 && frame < 30) assertTrue("still on its way", orb in g.hazards)
    }
    assertTrue("it reached the hero", struckAt > 0)
    assertTrue("well before its time was up", struckAt * dt < Champions.ORB_SECONDS / 2f)
    assertTrue("it bursts", burst)
    assertEquals(1, blows)
  }

  @Test fun anOrbLoosedPointBlankStrikesOnceToo() {
    val g = onTheTrail()
    g.loose(g.pos + Vec2(0.2f, 0f))
    assertEquals(1, g.blows(dt * 1.5f))
    assertTrue(g.hazards.isEmpty())
    assertEquals(0, g.blows(3f))
  }

  @Test fun everyOrbHasItsOwnBlow() {
    val g = onTheTrail()
    g.loose(g.pos + Vec2(2.2f, 0f))
    g.loose(g.pos + Vec2(3.4f, 0f))
    assertEquals(2, g.blows(Champions.ORB_SECONDS))
    assertTrue(g.hazards.isEmpty())
  }

  @Test fun anOrbThatNeverArrivesFadesWithItsTime() {
    val g = onTheTrail()
    val orb = g.loose(g.pos + Vec2(3f, 0f))
    var frames = 0
    while (orb in g.hazards && frames < 1000) { /* the hero keeps ahead of it */ orb.pos = g.pos + Vec2(3f, 0f); g.update(dt, Vec2.ZERO, false); frames++ }
    assertEquals(Champions.ORB_SECONDS, frames * dt, 0.1f)
    assertEquals("no blow", g.stats.maxHp.toFloat(), g.hp, 1f)
    assertEquals("no burst", 0, g.bursts())
  }

  @Test fun aWallBurstsAnOrbWithoutHurtingAnyone() {
    val g = onTheTrail()
    val wall = (0 until 400).map { Vec2(g.pos.x - 10f + (it % 20), g.pos.y - 10f + it / 20) }.first { it.dist(g.pos) > 4f && g.world.blocksProjectile(it) }
    val away = (g.pos - wall).normalized() * (Champions.ORB_SPEED * dt)
    val orb = g.loose(wall - away)
    assertEquals(0, g.blows(dt * 1.5f))
    assertFalse(orb in g.hazards)
    assertEquals(1, g.bursts())
    assertEquals(0, g.blows(2f))
  }

  @Test fun itsNumbersAreWhatTheyWere() {
    assertEquals(4f, Champions.ORB_INTERVAL, 0f)
    assertEquals(6f, Champions.ORB_SECONDS, 0f)
    assertEquals(1.7f, Champions.ORB_SPEED, 0f)
    assertEquals(0.9f, Champions.ORB_RADIUS, 0f)
    assertEquals(1.2f, Champions.ORB_DAMAGE, 0f)
  }
}
