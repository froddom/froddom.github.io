package com.example.froddom

import com.example.froddom.domain.Waystone
import com.example.froddom.engine.Area
import com.example.froddom.engine.CavernRock
import com.example.froddom.engine.Deepdelve
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.ObstacleKind
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.floor

/** Session 59: every Act II cavern has the Lantern-Hold's tall stone north wall, lit in its own colours, and nothing underfoot moved. */
class Session59Test {
  private val w = World(3)
  private val caverns: List<Pair<Zone, Area>> = CavernRock.boxes(w)

  private fun tiles(b: Area): List<Pair<Int, Int>> = (b.left.toInt() until b.right.toInt()).flatMap { x -> (0 until b.bottom.toInt()).map { x to it } }

  /** A catwalk or the sunken bridge: the only floors with open water, not a wall, to their north. */
  private fun overWater(x: Int, y: Int) = (Deepdelve.MYCELIUM_ROOMS - Deepdelve.MYCELIUM_CHAMBERS.toSet())
    .any { r -> x - World.MYCELIUM_X.toInt() in r[0] until r[2] && y in r[1] until r[3] }

  @Test fun everyNorthWallIsStoneUpToTheTopOfTheMapOrTheFloorAbove() {
    assertEquals(7, caverns.size)
    for ((zone, box) in caverns) {
      var stretches = 0
      for ((x, y) in tiles(box)) {
        if (!w.isCryptFloor(x, y) || w.isCryptFloor(x, y - 1) || overWater(x, y)) continue
        stretches++
        var tall = 0
        while (y - tall > 0 && w.cavernRockRow(x, y - tall - 1) > 0) assertEquals("$zone $x, $y", ++tall, w.cavernRockRow(x, y - tall))
        val top = y - tall
        assertTrue("$zone $x, $y: $tall tiles", tall >= 2)
        if (zone == Zone.SUNKEN_MYCELIUM && top > 0 && !w.isCryptFloor(x, top - 1)) assertEquals("$x, $y: low beside the catwalks only", CavernRock.LOW_ROWS, tall)
        else assertTrue("$zone $x, $y stops short at $top", top == 0 || w.isCryptFloor(x, top - 1))
      }
      assertTrue("$zone: $stretches", stretches >= 20)
    }
  }

  @Test fun theStoneIsNeverOnAFloorTileNorOutsideTheCaverns() {
    for ((_, box) in caverns) for ((x, y) in tiles(box)) if (w.cavernRockRow(x, y) > 0) assertTrue("$x, $y", !w.isCryptFloor(x, y) && w.isSolidTile(x, y))
    for (x in 0 until World.DEEP_X.toInt()) for (y in listOf(0, 5, 20)) assertEquals(0, w.cavernRockRow(x, y))
    assertEquals(0, w.cavernRockRow(World.WILDS_X.toInt() + 5, -1))
    assertEquals(0, w.cavernRockRow(w.width.toInt(), 5))
  }

  @Test fun theThronesIslandsAreFlatFloorWithNoWallOnOrAroundThem() {
    assertEquals(4, w.throneIslands.size)
    for (i in w.throneIslands) for (x in i.left.toInt() - 1..i.right.toInt()) for (y in i.top.toInt() - 1..i.bottom.toInt()) {
      assertTrue("$x, $y", w.isCryptFloor(x, y))
      assertEquals("$x, $y", 0, w.cavernRockRow(x, y))
    }
  }

  @Test fun theCatwalksAndTheBridgeKeepWaterOnBothSides() {
    val x0 = World.MYCELIUM_X.toInt()
    for (y in 11 until 18) for (x in (21 until 24) + (26 until 29)) assertEquals("$x, $y", 0, w.cavernRockRow(x0 + x, y))
    for (y in 39 until 46) for (x in (21 until 24) + (26 until 29)) assertEquals("$x, $y", 0, w.cavernRockRow(x0 + x, y))
    for (x in 37 until 43) for (y in 20 until 40) assertEquals("$x, $y", 0, w.cavernRockRow(x0 + x, y))
  }

  /** Behind every door, stair, arch, waystone and mine working there is floor or stone, as high as it is drawn. */
  @Test fun noDoorwayArchOrPropStandsAgainstTheVoid() {
    val doors = w.fixedNpcs.filter { w.zoneAt(it.pos).isDeep }
    for (k in listOf(NpcKind.WILDS_TUNNEL, NpcKind.GALLERY_TUNNEL, NpcKind.DEEP_GATE, NpcKind.VAULTS_GATE, NpcKind.THRONE_GATE, NpcKind.WAYSTONE)) assertTrue("$k", doors.any { it.kind == k })
    val arches = w.fixedObstacles.filter { it.kind == ObstacleKind.PETRIFIED_ARCH }
    assertEquals(4, arches.size)
    val spots = doors.map { Triple("${it.kind}", it.pos, 1.2f to 3.1f) } + arches.map { Triple("arch", it.pos, 1.7f to 3.1f) } +
      w.wallProps.map { Triple("${it.kind}", it.pos, it.kind.width / 2f - 0.01f to it.kind.height) }
    for ((what, p, size) in spots) {
      val (half, tall) = size
      for (x in floor(p.x - half).toInt()..floor(p.x + half).toInt()) for (y in floor(p.y - tall).toInt().coerceAtLeast(0)..floor(p.y).toInt()) {
        assertTrue("$what at $p: void at $x, $y", w.isCryptFloor(x, y) || w.cavernRockRow(x, y) > 0)
      }
    }
  }

  @Test fun everyStandingPropHasItsFeetOnTheFloor() {
    val props = w.fixedObstacles.filter { w.zoneAt(it.pos).isDeep }
    assertTrue(props.size > 60)
    for (o in props) for (dx in listOf(-0.6f, 0f, 0.6f)) {
      val at = o.pos + Vec2(dx * o.radius, 0f)
      assertTrue("${o.kind} at ${o.pos}", w.isCryptFloor(floor(at.x).toInt(), floor(at.y).toInt()))
    }
  }

  @Test fun noMineWorkingIsHalfHiddenByAnArchOrACrystal() {
    for (p in w.wallProps) for (o in w.fixedObstacles) {
      val half = when (o.kind) { ObstacleKind.PETRIFIED_ARCH -> 1.7f; ObstacleKind.CAVE_CRYSTAL -> 1.1f; else -> continue }
      if (o.pos.y > p.pos.y - 1f && o.pos.y < p.pos.y + 2f) assertTrue("$p behind ${o.kind} at ${o.pos}", abs(o.pos.x - p.pos.x) >= half + p.kind.width / 2f)
    }
  }

  @Test fun theWallLightNeverFallsOnTheFloor() {
    assertEquals(caverns.map { it.first }.toSet() - Zone.DEEPDELVE_HOLD, w.wallLights.map { it.zone }.toSet())
    for (l in w.wallLights) {
      assertTrue("$l", l.clips.isNotEmpty())
      val lit = l.clips.flatMap { a -> (a.left.toInt() until a.right.toInt()).flatMap { x -> (a.top.toInt() until a.bottom.toInt()).map { x to it } } }
      assertEquals("no stone lit twice by one light", lit.size, lit.toSet().size)
      for ((x, y) in lit) assertTrue("$l lights $x, $y", w.cavernRockRow(x, y) > 0 && w.zoneAt(Vec2(x + 0.5f, y + 0.5f)) == l.zone)
      assertTrue("$l sits on the wall", (floor(l.pos.x).toInt() to floor(l.pos.y).toInt()) in lit)
    }
  }

  @Test fun everyRegionIsStillWalkableFromItsWaystoneToItsDoors() {
    w.setValves(7)
    for (s in listOf(Waystone.DEEPDELVE, Waystone.FUNGAL_WILDS, Waystone.CRYSTAL_GALLERIES, Waystone.SUNKEN_MYCELIUM, Waystone.PETRIFIED_VAULTS, Waystone.HOLLOW_THRONE)) {
      val from = w.waystoneArrival(s)
      val zone = w.zoneAt(from)
      for (n in w.fixedNpcs) if (w.zoneAt(n.pos) == zone) assertTrue("$zone: ${n.kind}", w.walkable(from, n.pos))
      for (p in w.spawns) if (w.zoneAt(p.pos) == zone) assertTrue("$zone: ${p.type} at ${p.pos}", w.walkable(from, p.pos))
    }
  }

  /** The fingerprint of Act II's floors, props, doors, braziers, chests and spawns, first taken from v0.58 and again from v0.88, which moved gates into their walls and closed the ways round the sawblades (the arenas' sizes are in the floors). Session 60 added one thing, the Sunstone Lift; Session 79's Halls lie elsewhere. */
  @Test fun nothingUnderfootMovedSinceV088() {
    assertEquals(FLOORS_V088 to THINGS_V088, fingerprint())
  }

  private fun fingerprint(): Pair<Int, Int> {
    val world = World(3)
    var floors = 7
    for (x in World.DEEP_X.toInt() until World.SPIRE_X.toInt() - 2) for (y in 0 until 64) floors = floors * 31 + if (world.isSolidTile(x, y)) 1 else 2
    val things = world.fixedObstacles.filter { it.pos.x >= World.DEEP_X && it.pos.x < World.SPIRE_X }.map { "${it.kind} ${it.pos.x} ${it.pos.y} ${it.radius}" } +
      world.fixedNpcs.filter { it.pos.x >= World.DEEP_X && it.kind != NpcKind.SUNSTONE_LIFT && it.pos.x < World.SPIRE_X }.map { "${it.kind} ${it.pos.x} ${it.pos.y}" } +
      world.spawns.filter { it.pos.x >= World.DEEP_X }.map { "${it.type} ${it.pos.x} ${it.pos.y}" } +
      (world.torches + world.chests).filter { it.x >= World.DEEP_X && it.x < World.HALLS_X }.map { "${it.x} ${it.y}" }
    return floors to things.joinToString(";").hashCode()
  }

  private companion object {
    const val FLOORS_V088 = 1515601102
    const val THINGS_V088 = -1411097462
  }
}
