package com.example.froddom

import com.example.froddom.domain.Chronicle
import com.example.froddom.domain.ResetArea
import com.example.froddom.domain.StoryAct
import com.example.froddom.domain.Waystone
import com.example.froddom.engine.AiState
import com.example.froddom.engine.Breakable
import com.example.froddom.engine.BreakableKind
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hit
import com.example.froddom.engine.Interaction
import com.example.froddom.engine.Lair
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.ObstacleKind
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.WildPaths
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import com.example.froddom.engine.ZoneDressing
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 30: the two-way Town Portal, solid thickets, winding trails, outward stairs, fading heaps, more packs and the one-Act framing. */
class Session30Test {
  private fun GameEngine.npc(k: NpcKind) = world.npcs.firstOrNull { it.kind == k }
  private fun GameEngine.slay(e: Enemy) = damageEnemy(e, Hit(1e7f, false), lifeOnHit = false)
  private fun GameEngine.frame() = update(1 / 60f, Vec2.ZERO, attackHeld = false)

  private fun Enemy.fell() { state = AiState.DEAD; respawnTimer = Float.POSITIVE_INFINITY }

  /** Stands the hero on open ground in [z], far from its foes, and opens a portal there. */
  private fun GameEngine.portalFrom(z: Zone): Vec2 {
    val road = if (z == Zone.BRIAR_HOLLOW) world.trail else world.regionMap(z)!!.mainRoad.flatMap { it.path }
    placeHero(road[road.size / 2])
    assertNull(townPortalBlocker())
    assertTrue("$z: a portal opens on the road", openTownPortal())
    return pos
  }

  private fun GameEngine.returnHome() {
    assertTrue(takeFieldPortal())
    assertEquals(Zone.OAKHAVEN_WATCH, zone)
    // Home beside the way back, not by the campfire, whose rest would close it.
    assertEquals(NpcKind.RETURN_PORTAL, (interaction() as Interaction.WithNpc).npc.kind)
  }

  // ---------------------------------------------------------------- 1. the two-way portal

  @Test fun theTownPortalLeadsHomeAndBackToTheVerySpotFromEveryRegion() {
    for (z in ZoneDressing.ZONES) {
      val g = plainEngine(endgameHero())
      val opened = g.portalFrom(z)
      val field = g.npc(NpcKind.FIELD_PORTAL)!!
      assertTrue("$z: in reach", field.pos.dist(g.pos) < GameEngine.TALK_RADIUS)
      // It leads back to where the hero steps in, not to where it was cast.
      val left = opened + (field.pos - opened) * 0.2f
      g.placeHero(left)
      g.returnHome()
      val back = g.npc(NpcKind.RETURN_PORTAL)
      assertNotNull("$z: the Return Portal glows in the square", back)
      assertTrue(back!!.pos.dist(g.world.campfire) < g.world.plazaRadius && back.pos.dist(g.world.waystonePos(Waystone.OAKHAVEN)) < 3.5f)
      repeat(120) { g.frame() }
      g.placeHero(back.pos + Vec2(-0.9f, 0f))
      assertEquals(back, (g.interaction() as Interaction.WithNpc).npc)
      g.interact()
      assertEquals("$z: the exact spot", left, g.pos)
      // Both ends stay open, so the same portal serves again.
      assertNotNull(g.npc(NpcKind.FIELD_PORTAL))
      g.placeHero(left)
      g.returnHome()
      assertNotNull(g.npc(NpcKind.RETURN_PORTAL))
    }
  }

  @Test fun aSlainBossesGoldenPortalLeavesAReturnPortalIntoTheClearedLair() {
    for (lair in Lair.entries) {
      val g = plainEngine(endgameHero(20), seed = 5)
      val l = g.world.lair(lair)
      g.placeHero(l.arenaCenter)
      g.slay(g.bossOf(lair))
      val tp = g.world.townPortalPos(lair)
      g.drops.clear()
      val left = tp + (l.arenaCenter - tp).normalized() * 1.3f
      g.placeHero(left)
      assertTrue(g.takeTownPortal(lair))
      repeat(60) { g.frame() }
      g.placeHero(g.world.returnPortalSpot + Vec2(0f, 1f))
      assertTrue("${lair.name}: back inside", g.takeReturnPortal())
      assertEquals(left, g.pos)
      assertTrue("${lair.name}: still cleared, still open", !g.bossOf(lair).alive && g.world.townPortalOpen(lair) && !g.world.isSealed(lair))
    }
  }

  @Test fun resettingAnyRegionOrRestingClosesBothEnds() {
    for (way in listOf("reset", "rest")) {
      val g = plainEngine(endgameHero())
      g.portalFrom(Zone.SUNKEN_CRYPTS)
      g.returnHome()
      if (way == "reset") {
        g.placeHero(g.world.waystoneArrival(Waystone.OAKHAVEN))
        assertTrue(g.resetArea(ResetArea.BRIAR))
      } else g.rest()
      assertNull("$way: town end", g.npc(NpcKind.RETURN_PORTAL))
      assertNull("$way: field end", g.npc(NpcKind.FIELD_PORTAL))
      assertFalse(g.takeReturnPortal())
    }
  }

  @Test fun aNewPortalElsewhereReplacesTheOld() {
    val g = plainEngine(endgameHero())
    g.portalFrom(Zone.BRIAR_HOLLOW)
    val second = g.portalFrom(Zone.SUNKEN_CRYPTS)
    assertEquals(1, g.world.npcs.count { it.kind == NpcKind.FIELD_PORTAL })
    assertEquals(1, g.world.npcs.count { it.kind == NpcKind.RETURN_PORTAL })
    assertEquals(second, g.world.returnPortalTo)
    // So does a boss's golden portal.
    g.placeHero(g.world.lair(Lair.ROOT_DEN).arenaCenter)
    g.slay(g.bossOf(Lair.ROOT_DEN))
    g.placeHero(g.world.townPortalPos(Lair.ROOT_DEN) + Vec2(0.5f, 0.5f))
    assertTrue(g.takeTownPortal(Lair.ROOT_DEN))
    assertNull(g.npc(NpcKind.FIELD_PORTAL))
    assertEquals(Zone.ROOT_DEN, g.world.zoneAt(g.world.returnPortalTo!!))
  }

  @Test fun noPortalInTownInASealedArenaOrIntoALivingBoss() {
    val g = plainEngine(endgameHero(20))
    assertNotNull(g.townPortalBlocker())
    assertFalse(g.openTownPortal())
    val l = g.world.lair(Lair.ROOT_DEN)
    g.placeHero(l.arenaCenter)
    g.frame()
    assertTrue(g.world.isSealed(Lair.ROOT_DEN))
    assertFalse("the seal smothers it", g.openTownPortal())
    g.slay(g.bossOf(Lair.ROOT_DEN))
    g.frame()
    g.placeHero(l.arenaCenter)
    assertTrue(g.openTownPortal())
    g.returnHome()
    g.bossOf(Lair.ROOT_DEN).reset()
    g.frame()
    assertNull("it would open into a sealed fight", g.npc(NpcKind.RETURN_PORTAL))
  }

  @Test fun theRegionBehindAnOpenPortalIsNotLaidAnew() {
    val g = plainEngine(endgameHero(20))
    g.enemies.forEach { if (!it.pooled) it.fell() }
    g.portalFrom(Zone.SUNKEN_CRYPTS)
    repeat(5) { g.frame() }
    val crates = g.world.breakables.filter { it.zone == Zone.SUNKEN_CRYPTS }.map { it.pos }
    g.returnHome()
    g.placeHero(g.world.heroSpawn)
    repeat(5) { g.frame() }
    assertEquals(crates, g.world.breakables.filter { it.zone == Zone.SUNKEN_CRYPTS }.map { it.pos })
  }

  // ---------------------------------------------------------------- 2. the thickets

  @Test fun everyTileOfTheHollowIsJoinedToTheTrailOrSolidThicket() {
    for (seed in 1..12) {
      val w = World(seed * 37)
      val cols = World.BRIAR_WIDTH.toInt()
      val rows = World.WORLD_H.toInt()
      val seen = Array(cols) { BooleanArray(rows) }
      val q = ArrayDeque(listOf(22 to 20))
      seen[22][20] = true
      while (q.isNotEmpty()) {
        val (x, y) = q.removeFirst()
        for ((nx, ny) in listOf(x + 1 to y, x - 1 to y, x to y + 1, x to y - 1)) {
          if (nx in 0 until cols && ny in 0 until rows && !seen[nx][ny] && !w.isSolidTile(nx, ny)) { seen[nx][ny] = true; q += nx to ny }
        }
      }
      var open = 0
      for (x in 0 until cols) for (y in 0 until rows) if (!w.isSolidTile(x, y)) {
        open++
        assertTrue("seed $seed: ($x, $y) is a void", seen[x][y])
        // Nothing open lies far from a trail, a glade or the town.
        val p = Vec2(x + 0.5f, y + 0.5f)
        assertTrue(
          "seed $seed: ($x, $y) leads nowhere",
          w.paths.any { path -> path.any { it.dist(p) < 8f } } || w.briarMap.sites.any { it.center.dist(p) < it.halfW + 4f } || p.dist(w.cryptDoor) < 8f || w.inHubYard(p) || (p.x < 26f && p.y < 32f),
        )
      }
      assertTrue("seed $seed: $open open tiles", open / (cols * rows).toFloat() in 0.38f..0.65f)
    }
  }

  @Test fun thicketsAreFullOfTreesAndStopTheHero() {
    val w = World(5)
    val woods = w.thicketWoods
    assertTrue("${woods.size} trees", woods.size > 1000)
    assertEquals(setOf(ObstacleKind.TREE, ObstacleKind.PINE, ObstacleKind.BUSH), woods.map { it.kind }.toSet())
    assertTrue("golden oaks among them", woods.any { it.kind == ObstacleKind.TREE && it.variant == 2 })
    assertTrue(woods.all { w.isSolidAt(it.pos) })
    // No thicket tile is bare: a trunk or a bush stands within two tiles.
    for (x in 2 until 126) for (y in 2 until 142) if (w.inThicket(x, y)) {
      val p = Vec2(x + 0.5f, y + 0.5f)
      assertTrue("bare thicket at $p", w.obstacles.any { it.pos.dist(p) < 2.3f })
    }
    // Walking at it from any glade gets nobody in.
    val g = plainEngine(hero())
    g.enemies.forEach { it.fell() }
    for (s in g.world.briarMap.sites) for (k in 0 until 8) {
      g.placeHero(s.center)
      repeat(260) { g.update(1 / 30f, Vec2.fromAngle(k * PI.toFloat() / 4f), attackHeld = false) }
      assertFalse("walked into the thicket at ${g.pos}", g.world.isSolidAt(g.pos))
    }
  }

  // ---------------------------------------------------------------- 3. the trails

  @Test fun trailsMeanderAndStayWalkable() {
    for (seed in 1..8) {
      val w = World(seed * 13)
      for (z in ZoneDressing.ZONES) for (l in w.regionMap(z)!!.links) {
        val a = l.path.first()
        val b = l.path.last()
        val bow = l.path.maxOf { CombatEngine.distToSegment(it, a, b) }
        assertTrue("$z: a straight trail (bow $bow)", bow > 0.7f)
        // Curves, not corners: no step turns sharply.
        l.path.zipWithNext { p, q -> q - p }.filter { it.length > 0.2f }.zipWithNext { p, q ->
          val turn = abs(atan2(p.x * q.y - p.y * q.x, p.x * q.x + p.y * q.y))
          assertTrue("$z seed $seed: a ${(turn * 57.3f).toInt()}° corner", turn < 1.3f)
        }
        // A body's width to each side of the middle is open ground, all the way along.
        l.path.zipWithNext { p, q ->
          val mid = (p + q) * 0.5f
          val side = (q - p).normalized().let { Vec2(-it.y, it.x) }
          for (o in listOf(-0.9f, 0f, 0.9f)) assertFalse("$z seed $seed: blocked at $mid", w.isSolidAt(mid + side * o))
        }
      }
      for (path in w.paths) for (p in path) assertFalse("trail at $p", w.obstacles.any { it.kind != ObstacleKind.LANTERN && it.pos.dist(p) < it.radius + GameEngine.HERO_RADIUS })
    }
  }

  @Test fun trailsWidenAndNarrow() {
    val w = World(3)
    val widths = w.trail.map { WildPaths.width(it) }
    assertTrue("${widths.min()}..${widths.max()}", widths.min() < 0.85f && widths.max() > 1.15f && widths.all { it in 0.7f..1.3f })
  }

  // ---------------------------------------------------------------- 4. the stairs

  @Test fun westwardStairsClimbWest() {
    val w = World()
    val exits = setOf(NpcKind.CRYPT_EXIT, NpcKind.FOUNDRY_EXIT, NpcKind.HIGHROAD_EXIT, NpcKind.CAUSEWAY_EXIT, NpcKind.CELLAR_EXIT)
    for (n in w.npcs.filter { it.kind in exits }) {
      val a = w.areaAt(n.pos)
      assertEquals("${n.kind}", n.pos.x - a.left < a.right - n.pos.x, w.leadsWest(n))
    }
    assertTrue(w.leadsWest(w.npcs.first { it.kind == NpcKind.CRYPT_EXIT }))
  }

  // ---------------------------------------------------------------- 5. the heaps

  @Test fun brokenHeapsLieTwoSecondsThenFadeOverHalfASecond() {
    val b = Breakable(0, Vec2.ZERO, BreakableKind.BARREL, Zone.BRIAR_HOLLOW)
    assertEquals(0f, b.heapAlpha(0f), 0f)
    b.broken = true
    b.brokenAt = 10f
    val burst = 10f + Breakable.BURST_SECONDS
    assertEquals(1f, b.heapAlpha(burst), 1e-3f)
    assertEquals(1f, b.heapAlpha(burst + 1.99f), 1e-3f)
    assertEquals(0.5f, b.heapAlpha(burst + 2.25f), 1e-2f)
    assertEquals(0f, b.heapAlpha(burst + 2.5f), 1e-3f)
    assertEquals(0f, b.heapAlpha(burst + 60f), 0f)
    // One already smashed when its region was laid (no burst seen) shows nothing.
    val old = Breakable(1, Vec2.ZERO, BreakableKind.CRATE, Zone.BRIAR_HOLLOW).also { it.broken = true }
    assertEquals(0f, old.heapAlpha(0f), 0f)
  }

  // ---------------------------------------------------------------- 6. the packs, their XP and the Act

  @Test fun aThirdMorePacksRoamAndEachPaysALittleLess() {
    val w = World()
    val v029 = mapOf(Zone.BRIAR_HOLLOW to 16, Zone.SUNKEN_CRYPTS to 24, Zone.COPPERMILL_FOUNDRY to 23, Zone.KINGS_HIGHROAD to 32)
    for ((z, old) in v029) assertTrue("$z: ${w.packs(z)} packs, was $old", w.packs(z) / old.toFloat() in 1.3f..1.4f)
    assertTrue(CombatEngine.WILD_PACK_XP in 0.8f..0.85f)
    assertEquals(CombatEngine.WILD_PACK_XP, GameEngine.packXp(EnemyType.BRIAR_RAT), 0f)
    for (t in listOf(EnemyType.GRIMFANG, EnemyType.FEN_LURKER)) assertEquals("$t pays in full", 1f, GameEngine.packXp(t), 0f)
  }

  @Test fun noLongEmptyWalks() {
    for (seed in 1..10) {
      val w = World(seed * 101, layoutSeed = seed.toLong())
      for (z in ZoneDressing.ZONES) for (main in listOf(true, false)) {
        val m = w.regionMap(z)!!
        val homes = w.spawns.indices.map { w.spawnHome(it) }.filter { w.zoneAt(it) == z }
        val ways = if (main) listOf(m.mainRoad.flatMap { it.path }) else m.links.filter { !it.main && !m.sites[it.a].role.optional && !m.sites[it.b].role.optional }.map { it.path }
        for (path in ways) {
          var quiet = 0f
          path.zipWithNext { a, b ->
            quiet = if (homes.any { it.dist(a) < 10f }) 0f else quiet + a.dist(b)
            assertTrue("$z seed $seed main=$main: $quiet quiet tiles at $a", quiet < 34f)
          }
        }
      }
    }
  }

  @Test fun patrolsWalkTheirTrailAndComeBack() {
    val g = plainEngine(endgameHero())
    val i = g.world.spawns.indices.first { g.world.beatOf(it) != null && g.world.zoneAt(g.world.spawnHome(it)) == Zone.BRIAR_HOLLOW }
    val e = g.enemies[i]
    val beat = g.world.beatOf(i)!!
    // Watching from just beyond its sight.
    val watch = beat.maxByOrNull { it.dist(e.home) }!!
    g.enemies.forEachIndexed { k, o -> if (k != i) o.fell() }
    var far = 0f
    repeat(60 * 45) {
      g.placeHero(if (watch.dist(e.pos) > 12f) watch else e.pos + (watch - e.pos).normalized() * 14f)
      g.frame()
      far = maxOf(far, e.pos.dist(e.home))
      assertTrue("strays ${e.pos.dist(e.home)}", e.pos.dist(e.home) < GameEngine.PATROL_REACH + 3.5f)
    }
    assertTrue("it patrols ($far tiles)", far > 3f)
  }

  @Test fun theFourRegionsAreOneActLeadingIntoTheRifts() {
    assertEquals("Act I: The Oakhaven March", StoryAct.MARCH)
    assertEquals(listOf("Quest I", "Quest II", "Quest III", "Quest IV"), StoryAct.entries.map { it.numeral })
    assertEquals("Act I: The Oakhaven March · Quest I — Shadows in the Briar", Chronicle.elderHeading(hero()))
    assertEquals(StoryAct.MARCH, StoryAct.I.bannerTitle)
    assertEquals("Quest I", Waystone.quest(Waystone.BRIAR_CROSSING))
    assertEquals("Quest IV", Waystone.quest(Waystone.KINGS_HIGHROAD))
    assertNull(Waystone.quest(Waystone.OAKHAVEN))
  }
}
