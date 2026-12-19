package com.example.froddom

import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Obstacle
import com.example.froddom.engine.ObstacleKind
import com.example.froddom.engine.PalisadePart
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.drawn
import com.example.froddom.ui.SpriteId
import com.example.froddom.ui.SpriteManifest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 31: Oakhaven Watch's timber palisade, its gatehouses and the open ground kept round it. */
class Session31Test {
  private val woods = setOf(ObstacleKind.TREE, ObstacleKind.PINE, ObstacleKind.BUSH)
  private val r = GameEngine.HERO_RADIUS
  private fun World.free(p: Vec2) = resolve(p, r).dist(p) < 0.01f

  @Test fun noTreeReachesThePalisadeOrTheTownOnAnyMap() {
    for (seed in 1..24) {
      val w = World(seed, seed * 7L + 3)
      repeat(2) { round ->
        for (o in w.obstacles.filter { it.kind in woods }) {
          val c = o.drawn()
          // The town and the wall round it (the north wall's stakes stand 1.3 tiles above its line), with half a tile to spare.
          val inside = c.right > w.hub.left - 0.8f && c.left < w.hub.right + 0.8f && c.bottom > w.hub.top - 1.8f && c.top < w.hub.bottom + 0.9f
          assertFalse("seed $seed: $o reaches into Oakhaven", inside)
          for (p in w.palisade.pieces) {
            val d = p.drawn
            assertFalse("seed $seed: $o touches the ${p.part} at ${p.feet}", c.right > d.left - 0.5f && c.left < d.right + 0.5f && c.bottom > d.top - 0.5f && c.top < d.bottom + 0.5f)
          }
        }
        if (round == 0) w.redress(seed * 31L + 5)
      }
      // There are still woods in sight of the walls.
      assertTrue("seed $seed", w.obstacles.count { it.kind in woods && it.pos.x < 31f && it.pos.y < 36f } > 12)
    }
  }

  @Test fun theClearanceRuleKnowsACrownFromATrunk() {
    val p = World().palisade
    // South of the wall the trunk is well clear, but the crown would hang over the stakes.
    assertTrue(p.crowdedBy(Obstacle(Vec2(12f, 29f), 0.7f, ObstacleKind.TREE)))
    assertFalse(p.crowdedBy(Obstacle(Vec2(12f, 29f), 0.4f, ObstacleKind.ROCK)))
    assertFalse(p.crowdedBy(Obstacle(Vec2(12f, 32f), 0.7f, ObstacleKind.TREE)))
  }

  @Test fun bothGatesAreOpenToTheWilds() {
    for (seed in 1..12) {
      val w = World(seed, seed.toLong())
      // Straight down the street, a step to either side of its middle, and on along the trail.
      for (dy in listOf(-0.6f, 0f, 0.6f)) {
        var x = 18f
        while (x < 26f) { assertTrue("seed $seed: the street is blocked at ($x, ${20f + dy})", w.free(Vec2(x, 20f + dy))); x += 0.1f }
      }
      val gate = w.palisade.northGate.feet.x
      for (dx in listOf(-0.3f, 0f, 0.3f)) {
        var y = 14.5f
        while (y > 9.5f) { assertTrue("seed $seed: the North Gate is blocked at (${gate + dx}, $y)", w.free(Vec2(gate + dx, y))); y -= 0.1f }
      }
      for (path in listOf(w.trail, w.northRoad)) for (p in path.filter { it.x < 31f && it.y < 32f && it.dist(w.campfire) > 2f }) assertTrue("seed $seed: $p on the road is blocked", w.free(p))
    }
  }

  @Test fun thePalisadeIsShutEverywhereElse() {
    val w = World()
    // Walk the whole yard from the spawn; the only ways out are the two gates.
    val step = 0.2f
    val seen = HashSet<Pair<Int, Int>>()
    val queue = ArrayDeque(listOf((w.heroSpawn.x / step).toInt() to (w.heroSpawn.y / step).toInt()))
    seen += queue.first()
    val exits = mutableListOf<Vec2>()
    while (queue.isNotEmpty()) {
      val (cx, cy) = queue.removeFirst()
      for ((dx, dy) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
        val n = cx + dx to cy + dy
        val p = Vec2(n.first * step, n.second * step)
        if (n in seen || !w.free(p)) continue
        seen += n
        if (w.inHubInterior(p)) queue += n else exits += p
      }
    }
    assertTrue(exits.any { it.x > w.hub.right } && exits.any { it.y < w.hub.top })
    for (p in exits) {
      val east = p.x >= w.hub.right && p.y in 18.5f..21f
      val north = p.y <= w.hub.top && p.x in 11.5f..13.5f
      assertTrue("a gap in the palisade at $p", east || north)
    }
  }

  @Test fun thePiecesMeetAndFitTheirSprites() {
    val w = World()
    val parts = w.palisade.pieces.groupBy { it.part }
    assertEquals(4, parts.getValue(PalisadePart.TOWER).size)
    val south = parts.getValue(PalisadePart.ROW).filter { it.feet.y > w.campfire.y }.sortedBy { it.feet.x }
    assertTrue(south.first().drawn.left <= w.hub.left && south.last().drawn.right >= w.hub.right)
    south.zipWithNext { a, b -> assertTrue("a seam at ${b.drawn.left}", b.drawn.left < a.drawn.right - 0.1f) }
    // No gap where the east wall meets the gatehouse: it runs in behind its roof from the north, and out of its pier to the south.
    val gate = w.palisade.eastGate
    val east = parts.getValue(PalisadePart.COLUMN).filter { it.feet.x == w.hub.right }.sortedBy { it.feet.y }
    val (north, below) = east.partition { it.feet.y < gate.feet.y }
    assertEquals(gate.feet.x, w.hub.right, 0.001f)
    assertTrue(north.last().feet.y > gate.drawn.top + 1f && north.last().drawn.top < gate.drawn.top)
    assertTrue(below.first().drawn.top < gate.feet.y - 1f && below.first().feet.y > gate.drawn.bottom)
    below.zipWithNext { a, b -> assertTrue(b.drawn.top < a.feet.y - 0.5f) }
    for ((part, id) in mapOf(PalisadePart.ROW to SpriteId.PALISADE_H, PalisadePart.COLUMN to SpriteId.PALISADE_V, PalisadePart.TOWER to SpriteId.PALISADE_TOWER, PalisadePart.GATE_N to SpriteId.PALISADE_GATE_N, PalisadePart.GATE_E to SpriteId.PALISADE_GATE_E)) {
      val f = SpriteManifest.frames.getValue(id.base)
      val scale = id.heightTiles / f.bodyHeight
      assertEquals("$part", part.height, id.heightTiles, 0.001f)
      assertEquals("$part left", f.anchorX * scale, part.left, 0.08f)
      assertEquals("$part right", (f.width - f.anchorX) * scale, part.right, 0.08f)
      assertEquals("$part below", (f.height - f.anchorY) * scale, part.below, 0.08f)
    }
  }
}
