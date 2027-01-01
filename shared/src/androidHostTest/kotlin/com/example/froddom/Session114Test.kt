package com.example.froddom

import androidx.compose.ui.geometry.Size
import com.example.froddom.data.HeroRepository
import com.example.froddom.data.SaveStore
import com.example.froddom.domain.GameSettings
import com.example.froddom.domain.GraphicsQuality
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SaveSlots
import com.example.froddom.domain.ScreenOrientation
import com.example.froddom.engine.AirMood
import com.example.froddom.engine.Atmosphere
import com.example.froddom.engine.Vec2
import com.example.froddom.ui.FrameMeter
import com.example.froddom.ui.FramePacing
import com.example.froddom.ui.GameViewModel
import com.example.froddom.ui.Pace
import com.example.froddom.ui.Worth
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 114: a slow phone's frames never pile up, Show FPS tells where a frame's time goes, and the lighter drawing is a browser's alone. */
@OptIn(ExperimentalCoroutinesApi::class)
class Session114Test {
  private class MapStore(val map: MutableMap<String, String> = mutableMapOf()) : SaveStore {
    override suspend fun readAll(): Map<String, String> = map.toMap()
    override suspend fun update(transform: (Map<String, String>) -> Map<String, String?>) =
      transform(map.toMap()).forEach { (k, v) -> if (v == null) map.remove(k) else map[k] = v }
  }

  private val store = MapStore()
  private var nanos = 1_000_000_000L

  private fun playing(body: (GameViewModel) -> Unit) {
    Dispatchers.setMain(UnconfinedTestDispatcher())
    try {
      store.map[SaveSlots.MIGRATED_KEY] = "1"
      store.map[SaveSlots.slotKey(0)] = SaveCodec.encode(endgameHero(20).copy(campaignGuideSeen = true))
      body(GameViewModel(HeroRepository(store)).also { it.playSlot(0) })
    } finally { Dispatchers.resetMain() }
  }

  private fun GameViewModel.frame(ms: Long) { nanos += ms * 1_000_000; onFrame(nanos) }

  // ============================================================== one short step a frame

  @Test fun aStepIsNeverLongerThanItsCap() {
    assertEquals(0.016f, FramePacing.step(0.016f), 0f)
    assertEquals(0.035f, FramePacing.step(0.035f), 0f)
    for (late in listOf(0.05f, 0.06f, 0.5f, 90f, Float.POSITIVE_INFINITY)) assertEquals(FramePacing.MAX_STEP, FramePacing.step(late), 0f)
    for (odd in listOf(0f, -1f, Float.NaN)) assertEquals("a clock that stood or ran back", 0f, FramePacing.step(odd), 0f)
    assertEquals("after a rest", 1f / 60f, FramePacing.step(0.1f, rested = true), 1e-4f)
  }

  @Test fun aLateFrameIsOneStepAndNothingIsCaughtUp() = playing { vm ->
    val g = vm.engine!!
    vm.frame(16); vm.frame(16)
    for (late in listOf(35L, 60L, 250L, 3_000L)) {
      val time = g.time; val tick = vm.frameTick
      vm.frame(late)
      assertEquals("$late ms", (late / 1000f).coerceAtMost(FramePacing.MAX_STEP), g.time - time, 2e-3f)
      assertEquals("one step", 1L, vm.frameTick - tick)
      val after = g.time
      vm.frame(16)
      assertEquals("the next frame owes nothing for it", 0.016f, g.time - after, 2e-3f)
    }
  }

  @Test fun theStickIsObeyedInTheVeryNextFrameHoweverLate() = playing { vm ->
    val g = vm.engine!!
    vm.frame(16); vm.frame(16)
    for (way in listOf(Vec2(1f, 0f), Vec2(-1f, 0f))) {
      vm.stick = way
      val x = g.pos.x
      vm.frame(60)
      assertTrue("$way", (g.pos.x - x) * way.x > 0f)
      assertTrue("no leap", kotlin.math.abs(g.pos.x - x) < 1f)
    }
    vm.stick = Vec2.ZERO
  }

  // ============================================================== Show FPS

  @Test fun showFpsIsOffUntilAskedForAndKept() = playing { vm ->
    assertFalse(GameSettings().showFps)
    assertFalse("nothing new is written until it is asked for", "fps" in GameSettings().encode())
    assertFalse("old settings", GameSettings.decode("sfx:on,shake:off,vol:80,gfx:high").showFps)
    val all = GameSettings(showFps = true, graphics = GraphicsQuality.PERFORMANCE, orientation = ScreenOrientation.PORTRAIT, pauseOnFocusLoss = true, minimap = false)
    assertEquals(all, GameSettings.decode(all.encode()))
    vm.setShowFps(true)
    assertTrue(vm.settings.showFps)
    assertTrue(GameSettings.decode(store.map[GameSettings.KEY]).showFps)
    vm.frame(16); repeat(40) { vm.frame(25) }
    assertEquals(40f, vm.meter.reading!!.fps, 0.5f)
    vm.setShowFps(false)
    assertNull(vm.meter.reading); repeat(40) { vm.frame(25) }
    assertNull("nothing is measured while it is off", vm.meter.reading)
    assertFalse(GameSettings.decode(store.map[GameSettings.KEY]).showFps)
  }

  @Test fun theMeterTellsTheStepFromTheDrawing() {
    val m = FrameMeter()
    var t = 1L
    repeat(20) { m.frame(t, 2f); m.paint(5f); t += 40_000_000 }
    m.reading!!.let { assertEquals(25f, it.fps, 0.01f); assertEquals(40f, it.frameMs, 0.01f); assertEquals(2f, it.simMs, 0.01f); assertEquals(5f, it.drawMs, 0.01f) }
    // A browser tells all its scripts took; the step is in that.
    m.clear(); assertNull(m.reading); m.work = { 9f }
    repeat(20) { m.frame(t, 2f); m.paint(5f); t += 40_000_000 }
    assertEquals(7f, m.reading!!.drawMs, 0.01f)
    // A menu's slow beat is no slow frame.
    m.clear(); m.work = null
    repeat(60) { i -> if (i % 10 == 9) { m.rest(); t += 5_000_000_000 }; m.frame(t, 2f); t += 20_000_000 }
    assertEquals(50f, m.reading!!.fps, 0.01f)
    assertEquals("50 FPS · 20.0 ms (sim 2.0 · draw 0.0)", FrameMeter.timing(m.reading))
    assertEquals("DPR 1.35 · 486 x 1080 · Auto", FrameMeter.canvasLine(1.35f, Size(486f, 1080f), "Auto"))
    assertEquals("DPR 1.00 · 360 x 800 · Performance", FrameMeter.canvasLine(1f, Size(360f, 800f), "Performance"))
  }

  // ============================================================== the lighter drawing

  @Test fun onlyPhonesAndThoseWhoAskDrawLightly() {
    for (q in GraphicsQuality.entries) for (touch in listOf(true, false))
      assertEquals("$q $touch", q == GraphicsQuality.PERFORMANCE || q == GraphicsQuality.AUTO && touch, q.light(touch))
  }

  @Test fun aThinnerAirKeepsEveryOtherMoteWhereItWas() {
    fun motes(thin: Boolean, left: Float = 0f) = buildSet { Atmosphere.forEachMote(AirMood.FIREFLIES, left, 0f, left + 80f, 80f, 12f, thin) { k, x, y, _ -> add(Triple(k, x, y)) } }
    val all = motes(false); val thin = motes(true)
    assertTrue(all.containsAll(thin))
    assertTrue("${thin.size} of ${all.size}", thin.size in all.size * 35 / 100..all.size * 65 / 100)
    assertTrue("none comes or goes as the view moves", motes(true, 0.7f).count { it in thin } > thin.size * 9 / 10)
  }

  @Test fun onlyAColourThatStaysIsPainted() {
    val w = Worth<Int>(often = 3, most = 10)
    assertEquals(listOf(false, false, true), List(3) { w.ask(7) })
    assertFalse("colours that change every frame never are", (100..5_000).any { w.ask(it) })
  }

  @Test fun theMapIsCopiedAFewTimesASecondAtMost() {
    val p = Pace(0.2f)
    assertTrue("at once", p.due(5f))
    var copies = 0
    for (i in 1..600) { p.changed(); if (p.due(5f + i / 60f)) copies++ }
    assertTrue("$copies in ten seconds", copies in 40..51)
    assertTrue("the last change is not forgotten", p.run { changed(); due(16f) }); assertFalse("and nothing is copied twice", p.due(30f))
    p.now(); assertTrue("another area", p.due(30f)); p.changed(); assertTrue("another hero's clock", p.due(1f))
  }

  @Test fun thePageLeavesTouchesAloneAndKeepsMultisamplingFromPhones() {
    val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").exists() }
    val page = File(root, "shared/src/webMain/resources/index.html").readText()
    for (rule in listOf("html, body {", "#froddom, canvas {")) page.substringAfter(rule).substringBefore("}").let {
      for (want in listOf("touch-action: none", "overscroll-behavior: none", "user-select: none", "-webkit-user-select: none")) assertTrue("$rule $want", want in it)
    }
    assertTrue("the canvas in the shadow root", "this.style.touchAction = 'none'" in page)
    assertTrue("light = chosen === 'performance' || chosen === 'auto' && touch" in page && "if (light) plain(gl)" in page && "gl.MAX_SAMPLES ? 0" in page)
    assertNotNull(Regex("touch: touch,").find(page))
  }
}
