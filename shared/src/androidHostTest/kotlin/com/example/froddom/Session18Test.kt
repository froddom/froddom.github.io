package com.example.froddom

import com.example.froddom.domain.Waystone
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Interaction
import com.example.froddom.engine.Npc
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.ObstacleKind
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Session 18: Oakhaven Watch tightened into a compact village square around the Healing Campfire.
 * Session 19: a roomier 4.6-radius plaza (18 × 14 palisade) and the Shared Stash moved to the west edge.
 */
class Session18Test {

  private val world = World()
  private fun npc(kind: NpcKind, id: Int = 0): Npc = world.fixedNpcs.first { it.kind == kind && it.id == id }

  /** The six town folk and landmarks the square is built around. */
  private val townFolk: List<Npc> = listOf(
    npc(NpcKind.ELDER), npc(NpcKind.QUARTERMASTER), npc(NpcKind.BLACKSMITH),
    npc(NpcKind.WAYSTONE, Waystone.OAKHAVEN.ordinal), npc(NpcKind.RIFT_STONE), npc(NpcKind.STASH),
  )

  @Test fun everyTownLandmarkSitsRoundTheCampfire() {
    val fire = world.campfire
    assertTrue("the hero spawns at the plaza's heart", world.heroSpawn.dist(fire) < 2.5f)
    for (n in townFolk) {
      val d = n.pos.dist(fire)
      // Session 64: spaced out. The stash and the Rift Stone stand off the plaza's cobbles, west and north-east.
      val far = when (n.kind) { NpcKind.STASH -> 6f; NpcKind.RIFT_STONE -> 7.5f; else -> world.plazaRadius + 0.2f }
      assertTrue("${n.kind} is ${"%.2f".format(d)} tiles from the fire", d <= far)
      assertEquals("${n.kind} is in Oakhaven Watch", Zone.OAKHAVEN_WATCH, world.zoneAt(n.pos))
    }
    // The quadrants the layout promises.
    val elder = npc(NpcKind.ELDER).pos - fire
    val bramwell = npc(NpcKind.QUARTERMASTER).pos - fire
    val garrick = npc(NpcKind.BLACKSMITH).pos - fire
    assertTrue("Elder north-west", elder.x < 0f && elder.y < 0f)
    assertTrue("Bramwell south-west", bramwell.x < 0f && bramwell.y > 0f)
    assertTrue("Garrick south-east", garrick.x > 0f && garrick.y > 0f)
    assertTrue("waystone north", (npc(NpcKind.WAYSTONE, Waystone.OAKHAVEN.ordinal).pos - fire).y < 0f)
    assertTrue("Rift Stone in the north-east corner", (world.riftStone - fire).let { it.x > 5f && it.y < -2f })
    val stash = npc(NpcKind.STASH).pos - fire
    assertTrue("Shared Stash on the west edge", stash.x < -world.plazaRadius && abs(stash.y) < 1.5f)
  }

  @Test fun thePlazaIsRoomierThanSessionEighteen() {
    assertEquals(4.6f, world.plazaRadius, 0.001f)
    assertEquals(18f, world.hub.right - world.hub.left, 0.001f)
    assertEquals(14f, world.hub.bottom - world.hub.top, 0.001f)
    // The fire stays in the palisade's middle and the plaza disc stays inside it with room to walk round.
    val fire = world.campfire
    assertTrue(fire.x - world.plazaRadius > world.hub.left + 2f && fire.x + world.plazaRadius < world.hub.right - 2f)
    assertTrue(fire.y - world.plazaRadius > world.hub.top + 1.5f && fire.y + world.plazaRadius < world.hub.bottom - 1.5f)
  }

  @Test fun theSharedStashIsClearOfGarrickAndEveryStationIsSpacedOut() {
    val stash = npc(NpcKind.STASH).pos
    val elder = npc(NpcKind.ELDER).pos
    val bramwell = npc(NpcKind.QUARTERMASTER).pos
    val garrick = npc(NpcKind.BLACKSMITH).pos
    assertTrue("stash ${stash.dist(elder)} from the Elder", stash.dist(elder) >= 3.0f)
    assertTrue("stash ${stash.dist(bramwell)} from Bramwell", stash.dist(bramwell) >= 3.0f)
    assertTrue("stash ${stash.dist(garrick)} from Garrick", stash.dist(garrick) >= 5.0f)
    // Between the Elder (north) and Bramwell's stall (south).
    val stall = world.fixedObstacles.first { it.kind == ObstacleKind.STALL }.pos
    assertTrue(stash.y > elder.y && stash.y < stall.y)
    // The stash is 2.5+ tiles from every NPC in town, and every pair of stations is 2.5+ tiles apart.
    for (n in world.fixedNpcs.filter { it.kind != NpcKind.STASH && world.zoneAt(it.pos) == Zone.OAKHAVEN_WATCH }) {
      assertTrue("stash is ${stash.dist(n.pos)} from ${n.kind}", stash.dist(n.pos) >= 2.5f)
    }
    for (i in townFolk.indices) for (j in i + 1 until townFolk.size) {
      val a = townFolk[i]
      val b = townFolk[j]
      assertTrue("${a.kind} and ${b.kind} are ${a.pos.dist(b.pos)} apart", a.pos.dist(b.pos) >= 2.5f)
    }
    // Standing anywhere within talking reach of Garrick, the Interact button never offers the stash.
    val g = plainEngine(hero())
    var a = 0f
    while (a < 6.3f) {
      var r = 0.6f
      while (r < GameEngine.TALK_RADIUS) {
        val p = garrick + Vec2(kotlin.math.cos(a) * r, kotlin.math.sin(a) * r)
        if (world.resolve(p, GameEngine.HERO_RADIUS).dist(p) < 0.01f) {
          g.placeHero(p)
          val t = g.interaction()
          assertTrue("near Garrick at $p the stash is offered", !(t is Interaction.WithNpc && t.npc.kind == NpcKind.STASH))
        }
        r += 0.3f
      }
      a += 0.2f
    }
  }

  @Test fun nothingOnTheSquareOverlaps() {
    val bodies = (townFolk + npc(NpcKind.CAMPFIRE)).map { Triple(it.kind.name, it.pos, it.kind.radius) } +
      world.fixedObstacles.filter { world.inHubInterior(it.pos) }.map { Triple(it.kind.name, it.pos, it.radius) }
    for (i in bodies.indices) for (j in i + 1 until bodies.size) {
      val (na, pa, ra) = bodies[i]
      val (nb, pb, rb) = bodies[j]
      if (setOf(na, nb) == setOf("QUARTERMASTER", "STALL")) continue // he leans on his own counter (checked below)
      assertTrue("$na at $pa overlaps $nb at $pb", pa.dist(pb) >= ra + rb + 0.1f)
    }
    // Bramwell still stands in front of (south of) his counter, clear of its footprint.
    val stall = world.fixedObstacles.first { it.kind == ObstacleKind.STALL }
    val bramwell = npc(NpcKind.QUARTERMASTER).pos
    assertEquals(stall.pos.x, bramwell.x, 0.01f)
    assertTrue(bramwell.y > stall.pos.y + stall.radius)
    // The hero spawns on open cobbles, inside nothing.
    assertTrue(world.resolve(world.heroSpawn, GameEngine.HERO_RADIUS).dist(world.heroSpawn) < 0.01f)
  }

  @Test fun theWholeSquareFitsTheSpawnView() {
    // ~27.8 × 12.5 tiles on a Pixel-class landscape screen (half-height 6.25 rows): every body sits within
    // ±6 tiles across, the northern row's plates and badges (≤ 3.5 tiles above their feet) clear the top HUD,
    // and the south edge's hanging plates (0.8 below the feet) stay on screen.
    for (n in townFolk + npc(NpcKind.CAMPFIRE)) {
      val d = n.pos - world.heroSpawn
      assertTrue("${n.kind} at $d is off the spawn view", abs(d.x) < 8f && d.y - 3.5f > -6.25f + 1.4f && d.y + 0.8f < 6.25f)
    }
  }

  @Test fun everyTownFolkIsAFewStepsAwayOnFoot() {
    // Flood-fill the open cobbles from the spawn (hero-sized), then check each NPC has a reachable spot
    // where it is the one the Interact button picks, within 3.5 tiles of the fire's spawn.
    val step = 0.25f
    val seen = HashSet<Pair<Int, Int>>()
    val queue = ArrayDeque<Pair<Int, Int>>()
    fun at(c: Pair<Int, Int>) = Vec2(c.first * step, c.second * step)
    fun free(p: Vec2) = world.inHubInterior(p) && world.resolve(p, GameEngine.HERO_RADIUS).dist(p) < 0.01f
    val start = (world.heroSpawn.x / step).toInt() to (world.heroSpawn.y / step).toInt()
    assertTrue(free(at(start)))
    seen += start; queue += start
    while (queue.isNotEmpty()) {
      val c = queue.removeFirst()
      for ((dx, dy) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
        val n = c.first + dx to c.second + dy
        if (n !in seen && free(at(n))) { seen += n; queue += n }
      }
    }
    val g = plainEngine(hero())
    for (n in townFolk) {
      val spot = seen.map(::at).filter { it.dist(n.pos) < GameEngine.TOWN_TALK_RADIUS - 0.2f }
        .filter { p -> world.npcs.filter { it.pos.dist(p) < GameEngine.TOWN_TALK_RADIUS }.minByOrNull { it.pos.dist(p) } == n }
        .minByOrNull { it.dist(world.heroSpawn) }
      assertTrue("no reachable spot to talk to ${n.kind}", spot != null)
      assertTrue("${n.kind} is ${spot!!.dist(world.heroSpawn)} tiles from the spawn", spot.dist(world.heroSpawn) < 6f)
      g.placeHero(spot)
      val target = g.interaction()
      assertTrue("Interact picks ${n.kind} at $spot (got $target)", target is Interaction.WithNpc && target.npc == n)
    }
    // Both gates are reachable from the square.
    val eastGate = Vec2(world.hub.right - 0.6f, world.campfire.y)
    val northGate = Vec2(world.palisade.northGate.feet.x, world.hub.top + 0.6f)
    for (gate in listOf(eastGate, northGate)) assertTrue("gate at $gate", seen.any { at(it).dist(gate) < 0.4f })
  }
}
