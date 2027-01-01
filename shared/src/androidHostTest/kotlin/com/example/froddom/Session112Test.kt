package com.example.froddom

import androidx.compose.ui.graphics.drawscope.DrawScope
import com.example.froddom.domain.GameSettings
import com.example.froddom.domain.GraphicsQuality
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.ScreenOrientation
import com.example.froddom.engine.Area
import com.example.froddom.engine.Vec2
import com.example.froddom.ui.Bodies
import com.example.froddom.ui.GroundGrid
import com.example.froddom.ui.GroundSquares
import com.example.froddom.ui.HudState
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 112: the web edition on phones: what a frame leaves out must change nothing that is seen. */
class Session112Test {
  @Test fun graphicsQualityIsKeptAndOldSettingsAreAuto() {
    for (q in GraphicsQuality.entries) assertEquals(q, GameSettings.decode(GameSettings(graphics = q, orientation = ScreenOrientation.PORTRAIT).encode()).graphics)
    assertEquals(GraphicsQuality.AUTO, GameSettings.decode("sfx:on,shake:off,vol:80,turn:portrait").graphics)
    assertEquals(GraphicsQuality.AUTO, GameSettings.decode("gfx:ultra").graphics)
    assertFalse("nothing new is written until it is asked for", "gfx" in GameSettings().encode())
  }

  @Test fun bodiesGoFromNorthToSouthAndThoseOnOneLineAsTheyCame() {
    val bodies = Bodies()
    val rng = Random(112)
    repeat(4) { round ->
      bodies.clear()
      val gone = mutableListOf<Int>()
      val feet = List(if (round == 2) 700 else 90) { rng.nextInt(40) / 4f }
      val draws = feet.map { val f: DrawScope.() -> Unit = { error("$it is not drawn here") }; f }
      feet.forEachIndexed { i, y -> bodies.add(y, draws[i]) }
      bodies.forEach { d -> gone += draws.indexOfFirst { it === d } }
      assertEquals("what sortBy made of them", feet.indices.sortedBy { feet[it] }, gone)
      assertEquals(feet.size, bodies.size)
    }
  }

  @Test fun aSettledGroundIsHandedOutAgainUntilSomethingChanges() {
    val squares = GroundSquares<String>()
    val area = Area(0f, 0f, 200f, 200f)
    var painted = 0
    fun at(x: Float, y: Float) = GroundGrid(area, 40f, 700f, 1400f, Vec2(x, y))
    fun draw(g: GroundGrid) = squares.ready(g) { painted++; "$it v$painted" }
    val here = at(80f, 80f)
    repeat(200) { draw(here) }
    val before = painted
    val settled = draw(here)!!
    assertSame("nothing is looked for", settled, draw(at(80.01f, 80f)))
    assertEquals(before, painted)
    // Along a walk every view gets just the squares it has to have.
    for (i in 0..400) { val g = at(80f + i * 0.1f, 80f + i * 0.05f); val was = painted; assertEquals(g.squares(), draw(g)!!.map { it.first }); assertTrue("one a frame at most", painted - was <= 1) }
    val there = at(120f, 100f); repeat(200) { draw(there) }
    val old = draw(there)!!.map { it.second }
    squares.wither(); repeat(200) { draw(there) }
    assertTrue("a closed gate is painted", draw(there)!!.map { it.second }.none { it in old })
    squares.clear(); assertNotEquals(null, squares.size.also { assertEquals(0, it) })
  }

  @Test fun aSquareOfGroundIsAboutAsMuchWorldAtEveryFineness() {
    val area = Area(0f, 0f, 200f, 200f)
    for (unit in listOf(27f, 37.5f, 50.4f, 57.6f, 64f, 86.4f)) {
      val side = GroundGrid.sideFor(unit)
      assertTrue("$unit: ${side / unit} tiles", side / unit < 5f)
      val g = GroundGrid(area, unit, 700f, 1400f, Vec2(60f, 90f))
      // Edge to edge over the whole view, and each square's middle where the world has it.
      val at = g.squares().map { g.at(it) }
      assertTrue(at.minOf { it.x } <= 0 && at.minOf { it.y } <= 0 && at.maxOf { it.x } + side >= 700 && at.maxOf { it.y } + side >= 1400)
      assertEquals(g.squares().size, at.toSet().size); assertTrue(at.all { (it.x - at[0].x) % side == 0 && (it.y - at[0].y) % side == 0 })
      for (id in g.squares()) GroundGrid.middle(id, unit).let { m -> assertEquals(g.at(id).x + side / 2f, m.x * unit + g.left, 0.6f); assertEquals(g.at(id).y + side / 2f, m.y * unit + g.top, 0.6f) }
    }
    assertEquals("a computer and the app paint as they did", 256, GroundGrid.sideFor(57.6f))
  }

  @Test fun theSteadyHudStandsStillWhileTheBarsMove() {
    val cost = 25
    val a = HudState(heroClass = HeroClass.TEDDY_GUARDIAN, hp = 90, maxHp = 100, rage = 30, xpPct = 4, gold = 12, bossName = "Krag", bossHpPct = 80, blessingSecs = 9)
    val b = a.copy(hp = 71, rage = 55, xpPct = 6)
    assertEquals(a.steady(0), b.steady(0)); assertEquals(a.steady(cost), b.steady(cost))
    assertNotEquals("too little Rage greys the button", a.steady(cost), a.copy(rage = 24).steady(cost))
    assertNotEquals("the purse", a.steady(0), a.copy(gold = 13).steady(0))
    assertEquals("the tracker keeps the boss's bar", 80 to 9, a.steady(0).let { it.bossHpPct to it.blessingSecs })
    assertEquals("the buttons don't", a.steady(cost, bars = false), a.copy(bossHpPct = 12, blessingSecs = 3).steady(cost, bars = false))
  }

  @Test fun thePageHoldsPhonesAndAsksForNoPadEachFrame() {
    val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").exists() }
    val page = File(root, "shared/src/webMain/resources/index.html").readText()
    assertTrue("PHONE = { auto: 1.35, performance: 1 }, TABLET = { auto: 1.75, performance: 1 }, COMPUTER = { performance: 1.25 }" in page) // Session 114
    for (q in GraphicsQuality.entries - GraphicsQuality.HIGH) assertTrue(q.name, "${q.name.lowercase()}: " in page)
    val pad = File(root, "shared/src/webMain/kotlin/com/example/froddom/web/WebPad.kt").readText()
    assertTrue("'gamepadconnected'" in pad && "'gamepaddisconnected'" in pad && "if (any) window.requestAnimationFrame(read)" in pad && "2000)" in pad)
  }
}
