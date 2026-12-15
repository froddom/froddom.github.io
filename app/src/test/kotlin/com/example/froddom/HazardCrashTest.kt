package com.example.froddom

import com.example.froddom.domain.HeroClass
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hazard
import com.example.froddom.engine.HazardKind
import com.example.froddom.engine.MonsterMod
import com.example.froddom.engine.MonsterRank
import com.example.froddom.engine.Projectile
import com.example.froddom.engine.SanctuaryWard
import com.example.froddom.engine.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression: the frame loops used to iterate their live lists, so a callback that added or cleared
 * entities mid-pass threw ConcurrentModificationException out of GameEngine.updateHazards /
 * updateProjectiles. They now walk a frame-start snapshot.
 */
class HazardCrashTest {

  private fun step(e: GameEngine, frames: Int = 1) = repeat(frames) { e.update(1f / 60f, Vec2(0f, 0f), false) }

  /** A Bone Ring bursting on the hero → Sanctuary Ward retaliation kills a Molten Abbot → his death nova is queued mid-pass. */
  @Test fun hazardTickThatKillsAMoltenChampionDoesNotThrow() {
    val e = plainEngine(endgameHero(16, HeroClass.PALADIN))
    val abbot = e.abbot
    abbot.promote(MonsterRank.RARE, listOf(MonsterMod.MOLTEN), "the Molten")
    abbot.hp = 1f
    e.wards += SanctuaryWard(e.pos, 3f, 6f, 1f)
    repeat(2) {
      e.hazards += Hazard(HazardKind.BONE_RING, e.pos, GameEngine.RING_RADIUS, GameEngine.RING_LIFE, 1f, abbot.level).also {
        it.timeLeft = it.total - GameEngine.RING_FUSE // fuse already burnt: it bursts this frame
      }
    }

    step(e)

    assertFalse("the ward's retaliation slew the Abbot", abbot.alive)
    assertTrue("his Molten death nova was queued", e.hazards.any { it.kind == HazardKind.MOLTEN_NOVA })
    step(e, 120) // the nova's fuse runs out and it lands on a later pass
    assertTrue(e.hazards.none { it.kind == HazardKind.MOLTEN_NOVA })
  }

  /** A lethal flame-trail tick kills the hero, whose death clears the hazard list mid-pass. */
  @Test fun lethalHazardTickClearsTheListWithoutThrowing() {
    val e = plainEngine(endgameHero(16))
    repeat(3) { e.hazards += Hazard(HazardKind.FLAME_TRAIL, e.pos, 1.5f, 5f, 1e8f, 30) }

    step(e)

    assertTrue("the hero fell", e.heroDead)
    assertEquals(0, e.hazards.size)
  }

  /** A lethal hostile bolt kills the hero, whose death clears the projectile list mid-pass; the bolts behind it don't land. */
  @Test fun lethalProjectileClearsTheListWithoutThrowing() {
    val e = plainEngine(endgameHero(16))
    repeat(3) { e.projectiles += Projectile(e.pos, Vec2(0f, 0f), 5f, 0.3f, 1e8f, fromHero = false, source = e.abbot) }

    step(e)

    assertTrue("the hero fell", e.heroDead)
    assertEquals(0, e.projectiles.size)
  }
}
