package com.example.froddom

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.ui.GroundGrid
import com.example.froddom.ui.GroundSquares
import com.example.froddom.ui.Growth
import com.example.froddom.ui.HudClearance
import com.example.froddom.ui.SpriteBank
import com.example.froddom.ui.drift
import com.example.froddom.ui.groundHash
import com.example.froddom.ui.share
import java.io.File
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 102: the campaign's living ground, and nameplates that keep clear of the buttons. */
class Session102Test {
  private val main = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").exists() }.resolve("shared/src/commonMain")
  private fun ui(name: String) = File(main, "kotlin/com/example/froddom/ui/$name").readText()

  // ============================================================== nameplates

  private val view = Rect(4f, 4f, 840f, 386f)
  private val flask = Rect(612f, 330f, 666f, 384f)
  private val lance = Rect(680f, 322f, 742f, 384f)

  @Test fun aPlateUnderTheFlaskStepsClear() {
    val stone = Rect(540f, 332f, 700f, 350f)
    val at = stone.translate(HudClearance.aside(stone, listOf(flask, lance), view, 62f)!!)
    assertFalse(at.overlaps(flask) || at.overlaps(lance))
    assertTrue("$at", at.left >= view.left && at.right <= view.right && at.top >= view.top && at.bottom <= view.bottom)
    assertTrue("the shortest way, which is up", at.left == stone.left && at.bottom < flask.top)
  }

  @Test fun aPlateInTheClearStaysAndOneFarUnderIsLeftOut() {
    assertEquals(Offset.Zero, HudClearance.aside(Rect(100f, 100f, 200f, 118f), listOf(flask), view, 62f))
    assertNull(HudClearance.aside(Rect(300f, 200f, 400f, 218f), listOf(Rect(0f, 0f, 840f, 390f)), view, 62f))
    // Never onto a plate already hung there.
    val stone = Rect(540f, 332f, 700f, 350f)
    val hung = Rect(500f, 300f, 720f, 327f)
    val at = stone.translate(HudClearance.aside(stone, listOf(flask, lance, hung), view, 200f)!!)
    assertTrue(listOf(flask, lance, hung).none { it.overlaps(at) })
  }

  @Test fun everyActionButtonHoldsLabelsOff() {
    val cluster = ui("GameScreen.kt").substringAfter("private fun ActionCluster(").substringBefore("private fun Toasts(")
    for (key in listOf("attack", "skill1", "skill2", "dash", "flask", "portal", "interact")) assertTrue(key, "placed(\"$key\")" in cluster)
  }

  // ============================================================== the ground

  @Test fun theNewTexturesShip() {
    for (n in Growth.entries.map { it.sheet }.toSet() + "ground_grass") {
      assertTrue(n, n in SpriteBank.GROUND)
      assertTrue(n, File(main, "composeResources/drawable/$n.webp").length() > 5000)
    }
  }

  @Test fun theTonesDriftSmoothlyAndEverywhereAlike() {
    val all = ArrayList<Float>()
    for (i in 0 until 4000) {
      val x = -20f + i * 0.05f
      val d = drift(x, 31.7f, 7f, 31)
      assertTrue(d in 0f..1f)
      assertTrue("no step at $x", abs(d - drift(x + 0.05f, 31.7f, 7f, 31)) < 0.03f)
      all += d
    }
    assertTrue(all.max() - all.min() > 0.4f)
    for (x in -50..50) for (y in -5..50) groundHash(x, y, 7).let { h -> assertTrue(h >= 0); for (b in listOf(0, 10, 20)) assertTrue(share(h, b) in 0f..0.9999f) }
  }

  /** A gate closes: the picture stays whole while it is painted again, a square a frame. */
  @Test fun changedGroundIsPaintedAnewWithoutAStop() {
    val at = Vec2(60f, 50f)
    val grid = World().let { GroundGrid(it.areaAt(at), 57.6f, 1280f, 720f, at) }
    val squares = GroundSquares<String>()
    repeat(100) { squares.ready(grid) { "old" } }
    squares.wither()
    val seen = grid.squares().size
    for (frame in 1..seen) {
      var painted = 0
      val now = squares.ready(grid) { painted++; "new" }
      assertNotNull(now)
      assertEquals(1, painted)
      assertEquals("those in view first", frame, now!!.count { it.second == "new" })
    }
    repeat(100) { squares.ready(grid) { "new" } }
    assertTrue(squares.ready(grid) { throw AssertionError("nothing is left to paint") }!!.all { it.second == "new" })
  }

  /** The ground is painted once and kept: it may not ask the time, nor draw lots of its own. */
  @Test fun theGroundIsStill() {
    for (f in listOf("LivingGround.kt", "CampaignPaint.kt")) ui(f).let { assertFalse(f, "Random" in it || ".time" in it || "frameTick" in it) }
  }

  /** The Visions' look is as it was: their painter has nothing of this. */
  @Test fun theVisionsAreUntouched() {
    val art = ui("OrganicArt.kt")
    assertFalse("GroundPaint" in art || "ground_grass" in art || "ground_meadow" in art)
  }
}
