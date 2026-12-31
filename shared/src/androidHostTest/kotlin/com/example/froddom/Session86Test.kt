package com.example.froddom

import com.example.froddom.engine.BogPool
import com.example.froddom.engine.BogPools
import com.example.froddom.engine.Deepdelve
import com.example.froddom.engine.Lair
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.Wayside
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import com.example.froddom.ui.GroundGrid
import com.example.froddom.ui.GroundSquares
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 86: the campaign's ground is painted once in squares, and the bog's puddles are looked for once. */
class Session86Test {
  private val phone = 86.4f // 2400 x 1080
  private val side = GroundGrid.SIDE

  private fun grid(w: World, at: Vec2, unit: Float = phone, width: Float = 2400f, height: Float = 1080f) = GroundGrid(w.areaAt(at), unit, width, height, at)

  // ============================================================== the squares

  @Test fun theSquaresCoverTheViewWithNoSeam() {
    val w = World()
    for (at in listOf(Vec2(40.123f, 30.77f), Vec2(200.5f, 60f), Vec2(1300.31f, 50.9f))) for (unit in listOf(phone, 47.407f, 13.33f)) {
      val g = grid(w, at, unit)
      val side = GroundGrid.sideFor(unit) // Session 112
      val ids = g.squares()
      val area = w.areaAt(at)
      for (px in 0 until 2400 step 37) for (py in 0 until 1080 step 31) {
        val p = Vec2((px - g.left) / unit, (py - g.top) / unit)
        if (p.x < area.left + 0.1f || p.x > area.right - 0.1f || p.y < area.top + 0.1f || p.y > area.bottom - 0.1f) continue
        val over = ids.count { id -> g.at(id).let { px >= it.x && px < it.x + side && py >= it.y && py < it.y + side } }
        assertEquals("pixel $px, $py at $at x $unit", 1, over)
      }
      assertEquals("none twice", ids.size, ids.toSet().size)
      assertTrue("what is ahead takes in what is seen", g.squares(192).containsAll(ids))
    }
  }

  @Test fun aSquareLiesWhereItWasPainted() {
    val w = World()
    val g = grid(w, Vec2(40.123f, 30.77f))
    for (id in g.squares()) {
      val middle = GroundGrid.middle(id, phone)
      val at = g.at(id)
      assertEquals((at.x + side / 2f - g.left) / phone, middle.x, 0.001f)
      assertEquals((at.y + side / 2f - g.top) / phone, middle.y, 0.001f)
    }
  }

  @Test fun theGroundIsNeverMoreThanHalfAPixelFromTheCamera() {
    val w = World()
    for (k in 0 until 200) {
      val at = Vec2(20f + k * 0.0137f, 60f + k * 0.0091f)
      val c = grid(w, at).center
      assertTrue(abs(c.x - at.x) * phone <= 0.51f && abs(c.y - at.y) * phone <= 0.51f)
    }
  }

  @Test fun noSquareIsPaintedOutsideTheHerosArea() {
    val w = World()
    val g = grid(w, Vec2(w.den.left + 14f, 18f))
    for (id in g.squares(400)) {
      val x = GroundGrid.col(id) * side / phone
      assertTrue(x + side / phone > w.den.left && x < w.den.right)
    }
  }

  // ============================================================== which are painted, and when

  @Test fun aHeroStandingStillHasNothingPainted() {
    val w = World()
    // Up to a 4K window: the more squares lie just out of view, the sooner a small store would throw out what it paints next.
    for ((width, height) in listOf(1280f to 720f, 2400f to 1080f, 3840f to 2160f)) for (k in 0 until 40) {
      val at = Vec2(60f + k * 0.317f, 50f + k * 0.143f)
      val g = grid(w, at, minOf(width / 27f, height / 12.5f), width, height)
      val squares = GroundSquares<Int>()
      var painted = 0
      var frames = 0
      do { val before = painted; squares.ready(g) { painted++; it }; frames++ } while (painted > before && frames < 200)
      assertTrue("$width x $height at $at: still painting after $frames frames", frames < 60)
      assertEquals("each square once", g.squares(GroundSquares.AHEAD).size, painted)
      repeat(5) { assertNotNull(squares.ready(g) { painted++; it }) }
      assertEquals(g.squares(GroundSquares.AHEAD).size, painted)
    }
  }

  @Test fun aWalkingHeroNeverWaitsForTheGround() {
    val w = World()
    val squares = GroundSquares<Int>()
    fun at(x: Float) = grid(w, Vec2(x, 60f))
    assertNull("a whole new view takes a few frames", squares.ready(at(20f)) { it })
    repeat(60) { squares.ready(at(20f)) { it } }
    var x = 20f
    while (x < 100f) {
      x += 6f / 60f // tiles a frame, faster than anyone walks
      var painted = 0
      val seen = squares.ready(at(x)) { painted++; it }
      assertNotNull("at $x", seen)
      assertTrue("at $x: $painted in one frame", painted <= 1)
      assertEquals(at(x).squares(), seen!!.map { it.first })
      assertTrue(seen.all { it.first == it.second })
      assertTrue("${squares.size} kept", squares.size <= at(x).squares(GroundSquares.AHEAD).size + GroundSquares.SPARE)
    }
  }

  // ============================================================== what makes it stale

  @Test fun gatesCanalsAndRiftsChangeTheGroundAndNothingElseDoes() {
    val w = World()
    var last = w.groundVersion
    fun changed(what: String, yes: Boolean, act: () -> Unit) {
      act()
      if (yes) assertNotEquals(what, last, w.groundVersion) else assertEquals(what, last, w.groundVersion)
      last = w.groundVersion
    }
    changed("an open gate opened", false) { w.setSealed(Lair.ROOT_DEN, false) }
    changed("a gate closing", true) { w.setSealed(Lair.ROOT_DEN, true) }
    changed("still closed", false) { w.setSealed(Lair.ROOT_DEN, true) }
    changed("opening again", true) { w.setSealed(Lair.ROOT_DEN, false) }
    changed("one valve", false) { w.setValves(1) }
    changed("the last valve", true) { w.setValves((1 shl Deepdelve.VALVES.size) - 1) }
    changed("the canal filling", true) { w.setValves(0) }
    changed("a Rift", true) { w.buildRift(emptyList(), null) }
    changed("a Vision", true) { w.buildVision(null, null) }
    changed("a region's new woods and crates", false) { w.redress(99L) }
    changed("a town portal", false) { w.setHeroPortal(Vec2(40f, 30f), Vec2(40f, 30f)) }
  }

  /** A dais painted with the ground lies under the firelight, where it used to lie over it: so only one no fire reaches may be. */
  @Test fun aDaisInFirelightIsNotPaintedWithTheGround() {
    var lit = 0
    var dark = 0
    for (seed in 1..12) {
      val w = World(seed)
      val fires = w.lanterns.map { it to 2.5f } + w.torches.map { w.brazierFeet(it) to 1.9f }
      w.waysides.forEachIndexed { i, s ->
        if (i in w.firelitWaysides) lit++ else {
          dark++
          val step = (w.waysideSteps[i] ?: s.stone) - s.stone
          for ((f, r) in fires) for (k in 0..8) assertTrue("seed $seed, stone $i", f.dist(s.stone + step * (k / 8f)) > Wayside.RADIUS + 0.5f + r * 1.2f)
        }
      }
    }
    assertTrue("$lit lit, $dark dark", lit > 0 && dark > 0)
  }

  // ============================================================== the puddles

  private fun looked(w: World): List<BogPool?> = (0..60).flatMap { x -> (0..18).map { y -> BogPools.find(w, x, y) } }
  private fun kept(w: World): List<BogPool?> = (0..60).flatMap { x -> (0..18).map { y -> BogPools.at(w, x, y) } }

  @Test fun rememberedPuddlesAreTheOnesAFreshLookFinds() {
    val w = World(7)
    fun same(what: String) {
      assertEquals(what, looked(w), kept(w))
      assertEquals("$what, again", looked(w), kept(w))
    }
    same("a new world")
    assertTrue(kept(w).any { it != null })
    w.redress(1234L)
    same("other woods")
    w.redressZone(Zone.BRIAR_HOLLOW, 55L)
    same("the Hollow alone")
    val p = kept(w).filterNotNull().first { w.zoneAt(it.pos) == Zone.BRIAR_HOLLOW }
    w.setHeroPortal(p.pos, p.pos)
    assertTrue("a portal stands clear of puddles", p !in kept(w))
    same("a portal on a puddle")
    w.setHeroPortal(null, null)
    assertTrue("and it lies there again", p in kept(w))
    w.setSealed(Lair.OSSUARY_SANCTUM, true)
    same("a sealed gate")
  }

  @Test fun aPuddleIsLookedForOnce() {
    val w = World(7)
    val first = kept(w).filterNotNull()
    kept(w).filterNotNull().forEachIndexed { i, p -> assertSame(first[i], p) }
    w.redress(8L)
    val cell = (0..60).firstNotNullOf { x -> (0..18).firstOrNull { y -> BogPools.at(w, x, y) != null }?.let { x to it } }
    assertNotSame("another world's puddles are its own", BogPools.at(World(7), cell.first, cell.second), BogPools.at(w, cell.first, cell.second))
  }
}
