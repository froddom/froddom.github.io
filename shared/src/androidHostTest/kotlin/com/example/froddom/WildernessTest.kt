package com.example.froddom

import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Wayside
import com.example.froddom.engine.Lair
import com.example.froddom.domain.Waystone
import com.example.froddom.engine.Cellar
import com.example.froddom.engine.ObstacleKind
import com.example.froddom.engine.RegionMap
import com.example.froddom.engine.Site
import com.example.froddom.engine.SiteRole
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.WildernessGen
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import com.example.froddom.engine.ZoneDressing
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 29: the large wild regions: their size, their shape, and that every landmark in them can be walked to. */
class WildernessTest {
  private val wilds = ZoneDressing.ZONES

  private fun floor(w: World, z: Zone): Int {
    val a = when (z) {
      Zone.BRIAR_HOLLOW -> w.overworld
      else -> w.areaAt(w.regionMap(z)!!.sites.first().center)
    }
    var n = 0
    for (x in a.left.toInt() until a.right.toInt()) for (y in a.top.toInt() until a.bottom.toInt()) {
      if (w.zoneAt(Vec2(x + 0.5f, y + 0.5f)) == z && (z == Zone.BRIAR_HOLLOW || w.isCryptFloor(x, y))) n++
    }
    return n
  }

  @Test
  fun everyRegionIsAboutThreeTimesItsOldSize() {
    val old = mapOf(Zone.BRIAR_HOLLOW to 5780, Zone.SUNKEN_CRYPTS to 1937, Zone.COPPERMILL_FOUNDRY to 2118, Zone.KINGS_HIGHROAD to 2284)
    val ratios = wilds.associateWith { mutableListOf<Float>() }
    for (seed in 1..12) World(seed).let { w -> wilds.forEach { ratios.getValue(it) += floor(w, it) / old.getValue(it).toFloat() } }
    for ((z, r) in ratios) {
      assertTrue("$z: mean ${r.average()}", r.average() in 2.4..3.3)
      assertTrue("$z: $r", r.all { it in 2.0f..3.7f })
    }
  }

  @Test
  fun theMainRoadRunsEntranceWaystoneWardenLair() {
    for (seed in 0L until 600L) for (m in listOf(WildernessGen.courtyards(seed, 0, seed % 2 == 0L), WildernessGen.woodland(seed))) {
      val roles = m.spine.map { m.sites[it].role }
      assertEquals(SiteRole.ENTRANCE, roles.first())
      assertEquals(SiteRole.LAIR, roles.last())
      val stone = roles.indexOf(SiteRole.WAYSTONE).toFloat() / (roles.size - 1)
      assertTrue("stone at $stone", stone in 0.3f..0.55f)
      assertTrue(roles.indexOf(SiteRole.WARDEN) in roles.indexOf(SiteRole.WAYSTONE) + 1 until roles.lastIndex)
      assertTrue(m.depth.all { it >= 0 })
      for (role in listOf(SiteRole.SHRINE, SiteRole.EVENT, SiteRole.CELLAR)) {
        val i = m.sites.indexOfFirst { it.role == role }
        assertTrue("$role is off the main road", i !in m.spine)
        assertEquals("$role is a dead end", 1, m.links.count { it.a == i || it.b == i })
        // Spaced generously: no optional clearing within a dozen tiles of the main road's own line.
        val road = m.mainRoad.flatMap { it.path }
        assertTrue("$role crowds the road", road.all { it.dist(m.sites[i].center) > 9f })
      }
      assertTrue("side glades", m.sites.size - m.spine.size >= 7)
    }
  }

  private fun site(m: RegionMap, r: SiteRole): Vec2 = m.site(r).center

  @Test
  fun everyLandmarkIsReachableOnFoot() {
    for (seed in 1..10) {
      val w = World(seed * 7919, layoutSeed = seed * 31L)
      val starts = mapOf(
        Zone.BRIAR_HOLLOW to w.heroSpawn, Zone.SUNKEN_CRYPTS to w.cryptArrival, Zone.COPPERMILL_FOUNDRY to w.foundryArrival, Zone.KINGS_HIGHROAD to w.highroadArrival,
      )
      for ((i, z) in wilds.withIndex()) {
        val m = w.regionMap(z)!!
        val targets = mutableListOf(
          "waystone" to w.waystoneArrival(Waystone.entries.first { s -> w.zoneAt(w.waystoneArrival(s)) == z }),
          "warden" to site(m, SiteRole.WARDEN), "lair door" to w.lairPortal(Lair.entries[i]),
          "cellar door" to w.cellarDoor(w.cellars[i]), "below the cellar door" to w.cellarReturn(w.cellars[i]), "event" to w.events[i].pos,
        )
        w.dressing.shrines.filter { w.zoneAt(it.second) == z }.forEach { targets += "shrine" to it.second }
        w.chests.filter { w.zoneAt(it) == z }.forEach { targets += "chest" to it }
        w.spawns.indices.forEach { k -> if (w.zoneAt(w.spawnHome(k)) == z) targets += "creature $k" to w.spawnHome(k) }
        m.sites.forEachIndexed { k, s -> targets += "glade $k ${s.role}" to s.center }
        when (z) {
          Zone.BRIAR_HOLLOW -> targets += "crypt door" to w.cryptReturn
          Zone.SUNKEN_CRYPTS -> targets += listOf("foundry gate" to w.foundryReturn, "stairs" to w.cryptStairs)
          Zone.COPPERMILL_FOUNDRY -> targets += listOf("highroad gate" to w.highroadReturn, "stairs" to w.foundryStairs)
          else -> targets += "stairs" to w.highroadExit
        }
        assertReachable(w, starts.getValue(z), targets, "$z seed $seed")
        val c = w.cellars[i]
        assertReachable(w, c.arrival, listOf("cellar exit" to c.exit, "cellar chest" to c.chest, "champions" to c.champions), "${c.zone}")
      }
    }
  }

  @Test
  fun theMapBelongsToTheHeroAndOnlyItsCampsAndWoodsChange() {
    val a = World(5, 1L)
    val b = World(5, 2L)
    assertEquals(a.trail, b.trail)
    assertEquals(a.briarMap.sites.map { it.center }, b.briarMap.sites.map { it.center })
    assertEquals(a.fixedNpcs, b.fixedNpcs)
    assertTrue(a.layout.homes != b.layout.homes)
    assertTrue(a.layout.forest.map { it.pos } != b.layout.forest.map { it.pos })
    assertTrue(World(6).trail != a.trail)
  }

  @Test
  fun treeLinesRimTheHollowAndCratesLieAllOver() {
    val w = World(3)
    val rim = w.obstacles.filter { it.pos.x < World.BRIAR_WIDTH && (it.kind == ObstacleKind.TREE || it.kind == ObstacleKind.PINE) }
      .filter { minOf(it.pos.x, it.pos.y, World.BRIAR_WIDTH - it.pos.x, World.WORLD_H - it.pos.y) < 3.6f }
    for (k in 0 until 14) {
      assertTrue("south rim near x=${k * 9}", rim.any { abs(it.pos.x - (k * 9f + 4f)) < 6f && it.pos.y > World.WORLD_H - 3.6f })
      assertTrue("east rim near y=${k * 10}", rim.any { abs(it.pos.y - (k * 10f + 5f)) < 6f && it.pos.x > World.BRIAR_WIDTH - 3.6f })
    }
    for (z in wilds) {
      val crates = w.breakables.filter { it.zone == z }
      assertTrue("$z has ${crates.size} crates", crates.size in 20..30)
      val m = w.regionMap(z)!!
      val strewn = m.sites.count { s: Site -> crates.any { s.contains(it.pos, -2f) } }
      assertTrue("$z: crates in $strewn glades", strewn >= 5 || z == Zone.BRIAR_HOLLOW)
      assertEquals(World.WILD_CHESTS, w.chests.count { w.zoneAt(it) == z })
    }
    assertEquals(w.cellars.map { it.zone }, w.cellars.map { w.zoneAt(it.chest) })
    assertEquals(Cellar.H, w.cellars[1].area.top, 0f)
  }

  /** The waystones stand in a paved alcove beside the main road, in sight of it, and nothing blocks the road or the paving. */
  @Test fun waystonesStandBesideTheRoadNotOnIt() {
    for (seed in 1..40) {
      val w = World(seed, layoutSeed = seed * 3L)
      for ((i, m) in ZoneDressing.ZONES.map { w.regionMap(it)!! }.withIndex()) {
        val stone = m.wayside.stone
        val briar = stone.x < World.BRIAR_WIDTH
        val roads = if (briar) w.paths else m.links.map { it.path }
        val main = m.mainRoad.map { it.path }
        fun gap(paths: List<List<Vec2>>) = paths.minOf { p -> p.zipWithNext { a, b -> CombatEngine.distToSegment(stone, a, b) }.min() }
        assertTrue("$seed/$i off every road: ${gap(roads)}", gap(roads) >= Wayside.RADIUS + if (briar) 1.15f else 2.9f)
        assertTrue("$seed/$i by the main road: ${gap(main)}", gap(main) < GameEngine.ATTUNE_RADIUS)
        for (o in w.obstacles + w.dressing.obstacles) {
          assertTrue("$seed/$i ${o.kind} stands on the paving", o.pos.dist(stone) >= Wayside.RADIUS + o.radius)
        }
        for (k in 0 until 16) {
          val p = stone + Vec2.fromAngle(k * 0.3927f, Wayside.RADIUS)
          if (briar) assertEquals("$seed/$i", 0, w.roadAt(p.x.toInt(), p.y.toInt()))
          else assertTrue("$seed/$i the paving lies on floor", w.isCryptFloor(p.x.toInt(), p.y.toInt()))
        }
      }
    }
  }
}
