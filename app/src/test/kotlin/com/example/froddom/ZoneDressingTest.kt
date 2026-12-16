package com.example.froddom

import com.example.froddom.domain.Waystone
import com.example.froddom.engine.Blessing
import com.example.froddom.engine.Breakable
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Lair
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.ShrineKind
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import com.example.froddom.engine.ZoneDressing
import kotlin.math.ceil
import kotlin.math.floor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 4: seeded semi-procedural zones. */
class ZoneDressingTest {

  private fun fingerprint(w: World) = listOf(
    w.dressing.obstacles.map { Triple(it.pos, it.radius, it.kind) },
    w.breakables.map { it.pos to it.kind },
    w.chests,
    w.dressing.shrines,
    w.slagPools,
    w.dressing.eliteSites,
  )

  @Test fun theSameSeedAlwaysDressesTheSameWay() {
    assertEquals(fingerprint(World(layoutSeed = 42)), fingerprint(World(layoutSeed = 42)))
    val w = World(layoutSeed = 42)
    val before = fingerprint(w)
    w.redress(9)
    w.redress(42)
    assertEquals("redress is a pure function of the seed", before, fingerprint(w))
  }

  @Test fun differentSeedsMoveTheInteriorButNeverTheLandmarks() {
    val worlds = (1L..6L).map { World(layoutSeed = it) }
    assertEquals("six seeds, six layouts", 6, worlds.map { fingerprint(it) }.toSet().size)
    for (z in ZoneDressing.ZONES) {
      assertTrue("$z chests move", worlds.map { w -> w.chests.filter { w.zoneAt(it) == z } }.toSet().size > 1)
      assertTrue("$z elite camp moves", worlds.map { it.dressing.eliteSites[z] }.toSet().size > 1)
    }
    val first = worlds.first()
    worlds.forEach { w ->
      assertEquals(first.fixedNpcs, w.fixedNpcs)
      assertEquals(first.spawns, w.spawns)
      assertEquals(first.fixedObstacles, w.fixedObstacles)
      Waystone.entries.forEach { assertEquals(first.waystonePos(it), w.waystonePos(it)) }
      Lair.entries.forEach { assertEquals(first.lairPortal(it), w.lairPortal(it)) }
    }
  }

  @Test fun everyWildZoneGetsChestsAShrineCratesAndAnEliteCamp() {
    for (seed in 1L..25L) {
      val w = World(layoutSeed = seed)
      for (z in ZoneDressing.ZONES) {
        assertEquals("$seed $z chests", 3, w.chests.count { w.zoneAt(it) == z }) // Session 8: 2× maps, 3 chests
        assertEquals("$seed $z shrine", 1, w.dressing.shrines.count { w.zoneAt(it.second) == z })
        assertTrue("$seed $z crates", w.breakables.count { it.zone == z } >= 4)
        val site = w.dressing.eliteSites[z]
        assertNotNull(site)
        assertEquals(z, w.zoneAt(site!!))
      }
      assertTrue("slag only in the Foundry", w.slagPools.all { w.zoneAt(it.pos) == Zone.COPPERMILL_FOUNDRY })
      assertTrue(w.slagPools.size >= 3)
      // Everything sits on open floor in the zone that owns it, clear of the landmarks.
      val things = w.dressing.obstacles.map { it.pos } + w.breakables.map { it.pos } + w.chests + w.dressing.shrines.map { it.second } +
        w.slagPools.map { it.pos }
      things.forEach { p ->
        assertFalse("$seed: $p on a wall", w.isSolidAt(p))
        assertTrue("$seed: $p in a dressed zone", w.zoneAt(p) in ZoneDressing.ZONES)
        assertTrue("$seed: $p crowds a landmark", w.fixedNpcs.none { it.pos.dist(p) < 3f })
      }
      assertTrue(w.breakables.all { b -> b.zone == w.zoneAt(b.pos) })
      val shrineNpcs = w.npcs.filter { it.kind == NpcKind.SHRINE }
      assertEquals(ZoneDressing.ZONES.size, shrineNpcs.size)
      assertEquals(w.dressing.shrines.map { it.first }, shrineNpcs.map { it.shrine })
    }
  }

  @Test fun eliteCampsNeverSitOnAWarpPoint() {
    for (seed in 1L..40L) {
      val w = World(layoutSeed = seed)
      val arrivals = Waystone.entries.map { w.waystoneArrival(it) } + Lair.entries.map { w.lairPortal(it) } +
        listOf(w.heroSpawn, w.cryptArrival, w.foundryArrival, w.highroadArrival)
      w.dressing.eliteSites.forEach { (z, site) ->
        val nearest = arrivals.minOf { it.dist(site) }
        assertTrue("seed $seed $z: elite camp ${"%.1f".format(nearest)} tiles from an arrival", nearest > 8f)
      }
    }
  }

  /**
   * Flood-fills a 0.25-tile grid of where the hero's body fits (walls, tile rock, obstacles, crates,
   * NPCs) from [from], and checks every target is reached.
   */
  private fun assertReachable(w: World, from: Vec2, targets: List<Pair<String, Vec2>>, label: String) {
    val step = 0.25f
    val r = GameEngine.HERO_RADIUS * 0.9f
    val cols = ceil(w.width / step).toInt()
    val rows = ceil(w.height / step).toInt()
    val blocked = BooleanArray(cols * rows)
    fun idx(x: Int, y: Int) = y * cols + x
    for (x in 0 until cols) for (y in 0 until rows) {
      val p = Vec2(x * step + step / 2f, y * step + step / 2f)
      if (w.isSolidAt(p) || listOf(Vec2(r, 0f), Vec2(-r, 0f), Vec2(0f, r), Vec2(0f, -r)).any { w.isSolidAt(p + it) }) blocked[idx(x, y)] = true
      if (w.walls.any { p.x > it.left - r && p.x < it.right + r && p.y > it.top - r && p.y < it.bottom + r }) blocked[idx(x, y)] = true
    }
    val circles = w.obstacles.map { it.pos to it.radius } + w.breakables.map { it.pos to Breakable.RADIUS } + w.npcs.map { it.pos to it.kind.radius }
    for ((c, rad) in circles) {
      val reach = rad + r
      for (x in floor((c.x - reach) / step).toInt()..ceil((c.x + reach) / step).toInt()) for (y in floor((c.y - reach) / step).toInt()..ceil((c.y + reach) / step).toInt()) {
        if (x !in 0 until cols || y !in 0 until rows) continue
        if (Vec2(x * step + step / 2f, y * step + step / 2f).dist(c) < reach) blocked[idx(x, y)] = true
      }
    }
    fun cell(p: Vec2) = idx((p.x / step).toInt(), (p.y / step).toInt())
    val seen = BooleanArray(cols * rows)
    val start = cell(from)
    assertFalse("$label: start blocked", blocked[start])
    val queue = ArrayDeque(listOf(start))
    seen[start] = true
    while (queue.isNotEmpty()) {
      val i = queue.removeFirst()
      val x = i % cols
      val y = i / cols
      for ((dx, dy) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
        val nx = x + dx
        val ny = y + dy
        if (nx !in 0 until cols || ny !in 0 until rows) continue
        val n = idx(nx, ny)
        if (!blocked[n] && !seen[n]) { seen[n] = true; queue += n }
      }
    }
    for ((name, t) in targets) {
      // Reached if any open cell within 1.2 tiles of the target was reached (NPCs are solid themselves).
      val ok = (-5..5).any { dx -> (-5..5).any { dy ->
        val p = t + Vec2(dx * step, dy * step)
        p.dist(t) <= 1.2f && p.x > 0 && p.y > 0 && p.x < w.width && p.y < w.height && seen[cell(p)]
      } }
      assertTrue("$label: can't reach $name at $t", ok)
    }
  }

  @Test fun everyLayoutKeepsTheLandmarksReachable() {
    for (seed in 1L..10L) {
      val w = World(layoutSeed = seed)
      fun extras(z: Zone) = w.chests.filter { w.zoneAt(it) == z }.map { "chest" to it } +
        w.dressing.shrines.filter { w.zoneAt(it.second) == z }.map { "shrine" to it.second } +
        listOf("elite camp" to w.dressing.eliteSites.getValue(z)) +
        // Session 8: each region's Wing Warden waits in a side wing, which must stay reachable.
        w.spawns.filter { it.type.isWarden && w.zoneAt(it.pos) == z }.map { "${it.type.name} wing" to it.pos }
      assertReachable(
        w, w.heroSpawn,
        listOf(
          "Briar far camp" to Vec2(56f, 20f), "Root-Den portal" to w.lair(Lair.ROOT_DEN).returnPoint,
          "crypt door" to w.cryptReturn,
        ) + extras(Zone.BRIAR_HOLLOW),
        "seed $seed Briar",
      )
      assertReachable(
        w, w.cryptArrival,
        listOf(
          "Abbey waystone" to w.waystoneArrival(Waystone.SUNKEN_ABBEY), "Sanctum portal" to w.lair(Lair.OSSUARY_SANCTUM).returnPoint,
          "sluice-gate" to w.foundryReturn,
        ) + extras(Zone.SUNKEN_CRYPTS),
        "seed $seed Abbey",
      )
      assertReachable(
        w, w.foundryArrival,
        listOf(
          "Foundry waystone" to w.waystoneArrival(Waystone.COPPERMILL_FOUNDRY), "Works portal" to w.lair(Lair.FOREMANS_WORKS).returnPoint,
          "Highroad gate" to w.highroadReturn,
        ) + extras(Zone.COPPERMILL_FOUNDRY),
        "seed $seed Foundry",
      )
      assertReachable(
        w, w.highroadArrival,
        listOf("Highroad waystone" to w.waystoneArrival(Waystone.KINGS_HIGHROAD), "Court portal" to w.lair(Lair.INQUISITORS_COURT).returnPoint) +
          extras(Zone.KINGS_HIGHROAD),
        "seed $seed Highroad",
      )
    }
  }

  @Test fun restingReDressesTheZonesAndMovesTheEliteCamps() {
    val g = GameEngine(endgameHero(), seed = 5)
    val elites = g.enemies.filter { g.isElite(it) }
    assertEquals(12, elites.size)
    assertTrue("elite camps are always champions", elites.all { it.isChampion })
    val layouts = mutableSetOf(fingerprint(g.world))
    val homes = mutableSetOf(elites.map { it.home })
    repeat(4) {
      g.rest()
      layouts += fingerprint(g.world)
      homes += elites.map { it.home }
      assertTrue(elites.all { it.isChampion && it.alive && it.pos == it.home })
      elites.forEach { assertEquals(g.world.eliteSlots[it.id - g.world.spawns.size].zone, g.world.zoneAt(it.home)) }
    }
    assertEquals("each rest re-rolls the layout", 5, layouts.size)
    assertEquals(5, homes.size)
    // Tests that switch champions off still get plain elite camps.
    assertTrue(plainEngine(endgameHero()).enemies.none { it.isChampion && !it.type.alwaysNamed }) // Wardens (and Session 13 Gatekeeper Vesper) are always Named Rares
  }

  @Test fun cratesBlockUntilSmashedAndSpillLoot() {
    val g = plainEngine(endgameHero(), seed = 11)
    val crates = g.world.breakables
    val b = crates.first()
    val probe = b.pos + Vec2(0.1f, 0f)
    val pushed = g.world.resolve(probe, GameEngine.HERO_RADIUS)
    assertTrue("an intact crate is solid", pushed.dist(b.pos) >= Breakable.RADIUS + GameEngine.HERO_RADIUS - 0.01f)
    crates.forEach { g.breakOpen(it) }
    assertTrue(crates.all { it.broken })
    val after = g.world.resolve(probe, GameEngine.HERO_RADIUS)
    assertTrue("a smashed crate is just debris", after.dist(probe) < 0.01f || g.world.obstacles.any { it.pos.dist(probe) < it.radius + 1f })
    assertTrue("crates spill gold", g.drops.count { it.gold > 0 } >= crates.size / 3)
    val drops = g.drops.size
    g.breakOpen(b)
    assertEquals("only once", drops, g.drops.size)
    g.rest()
    assertTrue("a rest brings fresh crates", g.world.breakables.none { it.broken })
  }

  @Test fun shrinesBlessOncePerReset() {
    val g = plainEngine(endgameHero())
    g.toTheHollow()
    val haste = g.world.npcs.firstOrNull { it.shrine == ShrineKind.HASTE }
      ?: run { var tries = 0; while (g.world.npcs.none { it.shrine == ShrineKind.HASTE } && tries++ < 30) g.rest(); g.world.npcs.first { it.shrine == ShrineKind.HASTE } }
    g.toTheHollow()
    val speed = g.heroMoveSpeed()
    g.pray(haste)
    assertEquals(ShrineKind.HASTE, g.blessing)
    assertEquals(Blessing.SECONDS, g.blessingTimer, 0.01f)
    assertEquals(speed * (1f + Blessing.HASTE_PCT / 100f), g.heroMoveSpeed(), 0.05f)
    assertTrue(haste.id in g.usedShrines)
    g.idle((Blessing.SECONDS * 60).toInt() + 10)
    assertNull("the blessing wears off", g.blessing)
    g.pray(haste)
    assertNull("a used shrine stays dark", g.blessing)
    g.rest()
    assertTrue(g.usedShrines.isEmpty())
    assertNotEquals(0, g.world.npcs.count { it.kind == NpcKind.SHRINE })
  }
}
