package com.example.froddom

import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.RegionQuestState
import com.example.froddom.domain.StoryState
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 37: a boss's teleport never crosses a wall into a room the hero cannot walk to. */
class Session37Test {
  private fun rift(seed: Long): GameEngine {
    val g = GameEngine(
      endgameHero(25).copy(
        foundryQuest = RegionQuestState(QuestStage.COMPLETE, 14, true),
        highroadQuest = RegionQuestState(QuestStage.COMPLETE, 16, true),
        story = StoryState(crownReforged = true),
      ).riftsOpen(),
      seed = seed,
    )
    g.placeHero(g.world.riftStone + Vec2(0f, 1.2f))
    g.planRift(1)
    assertTrue(g.openRift())
    g.riftGuardian.type = EnemyType.INQUISITOR_VANE
    return g
  }

  @Test fun aShadowStepNeverCrossesAWallIntoADisconnectedRoom() {
    var moved = 0
    for (seed in 1L..10L) {
      val g = rift(seed)
      val layout = g.riftRun!!.layout
      val v = g.riftGuardian
      g.world.buildRift(layout.chambers, g.riftRun!!.plan.biome) // no corridors: every chamber is walled off from the rest
      for ((i, room) in layout.chambers.withIndex()) {
        val start = layout.center(room)
        g.placeHero(Vec2(room[0] + 1f, start.y))
        repeat(20) {
          v.pos = start
          val p = g.shadowStep(v)
          assertTrue("seed $seed, chamber $i: $p", p.x > room[0] && p.x < room[2] && p.y > room[1] && p.y < room[3])
          if (p != start) moved++
        }
        // The hero is in another chamber: nowhere valid to go, so he stays.
        g.placeHero(layout.center(layout.chambers[(i + 1) % layout.chambers.size]))
        v.pos = start
        assertEquals(start, g.shadowStep(v))
        assertFalse(g.world.walkable(start, g.pos))
      }
    }
    assertTrue("he still steps about: $moved", moved > 200)
  }

  @Test fun inAWholeRiftHeReappearsInTheHerosSight() {
    for (seed in 1L..10L) {
      val g = rift(seed)
      val layout = g.riftRun!!.layout
      for (room in layout.rooms) {
        g.placeHero(layout.center(room))
        g.riftGuardian.pos = g.pos
        repeat(10) {
          val p = g.shadowStep(g.riftGuardian)
          assertTrue("seed $seed: $p", g.world.walkable(g.pos, p) && g.world.lineOfSight(p, g.pos))
        }
      }
    }
  }
}
