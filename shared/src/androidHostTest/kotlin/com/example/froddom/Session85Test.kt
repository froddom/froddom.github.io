package com.example.froddom

import com.example.froddom.data.HeroRepository
import com.example.froddom.data.SaveStore
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SaveSlots
import com.example.froddom.engine.Vec2
import com.example.froddom.ui.FrameLimiter
import com.example.froddom.ui.FramePacing
import com.example.froddom.ui.GameViewModel
import com.example.froddom.ui.Modal
import com.example.froddom.ui.Screen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 85: how often the game draws: 60 a second at most, not at all behind a menu, and never a fight nobody is watching. */
@OptIn(ExperimentalCoroutinesApi::class)
class Session85Test {
  private class MapStore(val map: MutableMap<String, String> = mutableMapOf()) : SaveStore {
    override suspend fun readAll(): Map<String, String> = map.toMap()
    override suspend fun update(transform: (Map<String, String>) -> Map<String, String?>) =
      transform(map.toMap()).forEach { (k, v) -> if (v == null) map.remove(k) else map[k] = v }
  }

  private val store = MapStore()
  private var nanos = 1_000_000_000L

  private fun playing(h: HeroState = endgameHero(20), body: (GameViewModel) -> Unit) {
    Dispatchers.setMain(UnconfinedTestDispatcher())
    try {
      store.map[SaveSlots.MIGRATED_KEY] = "1"
      store.map[SaveSlots.slotKey(0)] = SaveCodec.encode(h)
      body(GameViewModel(HeroRepository(store)).also { it.playSlot(0) })
    } finally { Dispatchers.resetMain() }
  }

  private fun GameViewModel.frames(n: Int, ms: Long = 16) = repeat(n) { nanos += ms * 1_000_000; onFrame(nanos) }

  // ============================================================== the limiter

  /** The frames let through in ten seconds at [hz], each [jitter] nanoseconds early or late by turns. */
  private fun played(hz: Double, jitter: Long = 0): List<Long> {
    val limiter = FrameLimiter()
    return (0 until (hz * 10).toInt()).map { (it * 1e9 / hz).toLong() + 5_000_000 + (if (it % 2 == 0) jitter else -jitter) }.filter(limiter::due)
  }

  @Test fun aSixtyHertzDisplayLosesNoFrame() {
    for (hz in listOf(59.94, 60.0, 60.000004, 60.5, 61.0)) assertEquals("$hz Hz", (hz * 10).toInt(), played(hz).size)
    assertEquals("nor to a millisecond's jitter", 600, played(60.0, 1_000_000).size)
    assertEquals("a slow display gets all it has", 300, played(30.0).size)
  }

  @Test fun fasterDisplaysAreHeldToSixty() {
    for (hz in listOf(75.0, 90.0, 100.0, 120.0, 144.0, 165.0, 240.0)) {
      val n = played(hz).size
      assertTrue("$hz Hz plays ${n / 10f} a second", n in 560..605)
    }
    val gaps = played(120.0).zipWithNext { a, b -> b - a }
    assertTrue("evenly: every other refresh", gaps.all { it in 16_000_000L..17_000_000L })
  }

  /** The loop itself: it asks for a refresh, plays it if it is due, and sleeps before asking for another. */
  @Test fun theNapNeverCostsAFrameThatIsDue() {
    for (hz in listOf(60.0, 90.0, 120.0, 144.0, 165.0)) {
      val limiter = FrameLimiter()
      var asked = 0
      var played = 0
      var free = 0L
      while (free < 10_000_000_000L) {
        val refresh = kotlin.math.ceil(free * hz / 1e9).toLong().let { (it * 1e9 / hz).toLong() }
        asked++
        if (limiter.due(refresh)) played++
        free = refresh + 1_000 + limiter.napMs(refresh) * 1_000_000
      }
      assertTrue("$hz Hz plays ${played / 10f} a second", played in 560..605)
      if (hz <= 120.0) assertTrue("$hz Hz: $asked refreshes asked for", asked <= played + 60)
    }
  }

  @Test fun aGapIsNotMadeUpFor() {
    val limiter = FrameLimiter()
    assertTrue(limiter.due(0))
    assertTrue("back after five seconds", limiter.due(5_000_000_000))
    assertFalse("and no burst after it", limiter.due(5_008_333_333))
    assertFalse("one early frame is only jitter", limiter.fastDisplay)
    assertTrue(limiter.due(5_016_666_667))
    for (k in 3L..12L) limiter.due(5_000_000_000 + k * 8_333_333)
    assertTrue("a dozen are a 120 Hz display", limiter.fastDisplay)
  }

  @Test fun everyAmbientClockKeepsTheSameBeat() {
    val step = 1_000_000_000L / FramePacing.AMBIENT_FPS
    for (n in listOf(0L, 1L, step / 2, step - 1, step, 7 * step + 12_345_678)) {
      val wake = n + FramePacing.ambientWaitMs(n) * 1_000_000
      assertTrue("just past a beat", wake % step <= 1_000_000)
      assertTrue("never two steps for one beat", wake - n in step / 2..step * 3 / 2 + 1_000_000)
    }
  }

  @Test fun aFastPhoneIsAskedForItsSixtyHertzMode() {
    fun mode(id: Int, hz: Float, w: Int = 1080) = FramePacing.Mode(id, w, w * 2, hz)
    val s23 = listOf(mode(1, 120f), mode(2, 60f), mode(3, 96f), mode(4, 48f), mode(5, 60f, 720))
    assertEquals(2, FramePacing.sixtyHz(s23[0], s23)?.id)
    assertEquals("asked again once it is there", 2, FramePacing.sixtyHz(s23[1], s23)?.id)
    assertNull("a 60 Hz screen is left alone", FramePacing.sixtyHz(s23[1], listOf(mode(2, 60f), mode(4, 30f))))
    assertNull("one with no such mode too: the loop still holds it to 60", FramePacing.sixtyHz(s23[0], listOf(mode(1, 120f), mode(3, 90f))))
  }

  // ============================================================== the resting world

  @Test fun theWorldIsNotRedrawnBehindAMenuOrThePause() = playing { vm ->
    vm.frames(5)
    for ((open, close) in listOf<Pair<() -> Unit, () -> Unit>>(vm::pause to vm::resume, { vm.openDrawer() } to vm::closeModal, { vm.openLootFilter() } to vm::closeModal)) {
      open()
      vm.frames(1)
      val tick = vm.frameTick
      val time = vm.engine!!.time
      vm.frames(20, 100)
      assertEquals("nothing drawn", tick, vm.frameTick)
      assertEquals("nothing played", time, vm.engine!!.time, 0f)
      close()
      vm.frames(1, 100)
      assertEquals(tick + 1, vm.frameTick)
      assertEquals("the first frame back is an ordinary one", 1f / 60f, vm.engine!!.time - time, 0.001f)
    }
  }

  @Test fun savesToastsAndTheHudGoOnBehindAMenu() = playing(endgameHero(20).copy(gold = 500, passives = setOf("v1", "v2", "v3"), passiveRanks = emptyMap())) { vm ->
    vm.frames(3)
    vm.openDrawer()
    vm.frames(1)
    val (tick, version) = vm.frameTick to vm.heroVersion
    vm.tapRespec(); vm.tapRespec()
    vm.frames(1, 100)
    assertTrue("the open menu shows it", vm.heroVersion > version)
    assertEquals("the HUD too", vm.engine!!.hero.gold, vm.hud.gold)
    assertTrue(vm.hud.gold < 500)
    assertEquals("and the world once, as it may show the change", tick + 1, vm.frameTick)
    vm.frames(35, 100)
    assertEquals("saved without leaving the menu", vm.hud.gold, SaveCodec.decode(store.map.getValue(SaveSlots.slotKey(0)))!!.gold)
    assertEquals(tick + 1, vm.frameTick)
    val end = System.currentTimeMillis() + 5_000
    while (vm.state.value.toasts.isNotEmpty() && System.currentTimeMillis() < end) { Thread.sleep(100); vm.frames(1, 100) }
    assertTrue("toasts run out", vm.state.value.toasts.isEmpty())
  }

  // ============================================================== attention elsewhere

  /** Session 101: under a screen recorder's bar or the notification shade the game is still seen, so it plays on, only without a thumb left on the stick. */
  @Test fun losingTheFocusAloneDoesNotPause() = playing { vm ->
    vm.stick = Vec2(1f, 0f)
    vm.attackHeld = true
    vm.focusLost()
    assertFalse(vm.state.value.paused)
    assertTrue(vm.stick == Vec2.ZERO && !vm.attackHeld)
    val before = vm.engine!!.time
    vm.frames(30)
    assertTrue("the world goes on", vm.engine!!.time > before + 0.3f)
    vm.pause()
    assertTrue("leaving the screen pauses as ever (onStop, a hidden tab)", vm.state.value.paused)
  }

  /** Session 101: for whoever has asked for it; else see `Session101Test`. */
  @Test fun losingTheWindowPausesTheFight() = playing { vm ->
    vm.setPauseOnFocusLoss(true)
    vm.focusLost()
    assertTrue(vm.state.value.paused)
    vm.resume()
    vm.stick = Vec2(1f, 0f)
    vm.attackHeld = true
    vm.focusLost()
    assertTrue(vm.state.value.paused)
    assertEquals("no thumb is left on the stick", Vec2.ZERO, vm.stick)
    assertFalse(vm.attackHeld)
    vm.resume()
    vm.openDrawer()
    vm.focusLost()
    assertFalse("a menu holds the world still already", vm.state.value.paused)
    assertEquals(Modal.DRAWER, vm.state.value.modal)
    vm.closeModal()
    vm.exitToTitle()
    vm.focusLost()
    assertFalse("nor is there anything to pause on the title", vm.state.value.paused)
    assertEquals(Screen.TITLE, vm.state.value.screen)
  }
}
