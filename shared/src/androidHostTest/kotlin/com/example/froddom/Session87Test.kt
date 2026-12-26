package com.example.froddom

import com.example.froddom.data.HeroRepository
import com.example.froddom.data.SaveStore
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SaveSlots
import com.example.froddom.domain.SkillSlot
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.ui.FrameLimiter
import com.example.froddom.ui.FramePacing
import com.example.froddom.ui.GameKey
import com.example.froddom.ui.GameViewModel
import com.example.froddom.ui.Modal
import kotlin.math.ceil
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

/** Session 87: 30 frames a second for a hero standing about in a haven, and 60 again from the first touch. */
@OptIn(ExperimentalCoroutinesApi::class)
class Session87Test {
  private class MapStore(val map: MutableMap<String, String> = mutableMapOf()) : SaveStore {
    override suspend fun readAll(): Map<String, String> = map.toMap()
    override suspend fun update(transform: (Map<String, String>) -> Map<String, String?>) =
      transform(map.toMap()).forEach { (k, v) -> if (v == null) map.remove(k) else map[k] = v }
  }

  private var nanos = 1_000_000_000L

  private fun playing(h: HeroState = endgameHero(20), body: (GameViewModel) -> Unit) {
    Dispatchers.setMain(UnconfinedTestDispatcher())
    try {
      val store = MapStore(mutableMapOf(SaveSlots.MIGRATED_KEY to "1", SaveSlots.slotKey(0) to SaveCodec.encode(h)))
      body(GameViewModel(HeroRepository(store)).also { it.playSlot(0) })
    } finally { Dispatchers.resetMain() }
  }

  private fun GameViewModel.play(seconds: Float, ms: Long = 16) = repeat(ceil(seconds * 1000 / ms).toInt()) { nanos += ms * 1_000_000; onFrame(nanos) }
  private fun GameViewModel.settle() { play(3.3f); assertTrue("idle by now", idling.value) }

  // ============================================================== when

  @Test fun threeQuietSecondsInTownAndNotSooner() = playing { vm ->
    vm.play(2.9f)
    assertFalse("not before three seconds", vm.idling.value)
    vm.play(0.3f)
    assertTrue(vm.idling.value)
    vm.play(20f, 33)
    assertTrue("and it lasts", vm.idling.value)
  }

  @Test fun everyTouchKeyAndOrderIsFullSpeedAtOnce() = playing { vm ->
    val acts = listOf<Pair<String, () -> Unit>>(
      "a touch" to { vm.stir() }, "a key" to { vm.onKey(GameKey.MAP, true); vm.onKey(GameKey.MAP, false) }, "a menu key" to { vm.onKey(GameKey.PACK, true); vm.onKey(GameKey.PACK, true) },
    )
    for ((what, act) in acts) {
      vm.settle()
      act()
      assertFalse("$what: before another frame is played", vm.idling.value)
      vm.play(2.5f)
      assertFalse("$what: for three seconds more", vm.idling.value)
    }
  }

  @Test fun aHeldStickButtonOrKeyNeverIdles() = playing { vm ->
    fun held(what: String, on: () -> Unit, off: () -> Unit) {
      vm.settle(); on(); vm.play(4f)
      assertFalse(what, vm.idling.value)
      off()
    }
    held("the stick", { vm.stick = Vec2(0.3f, 0f) }, { vm.stick = Vec2.ZERO })
    held("the attack button", { vm.attackHeld = true }, { vm.attackHeld = false })
    held("a key", { vm.onKey(GameKey.LEFT, true) }, { vm.onKey(GameKey.LEFT, false) })
    held("the mouse", { vm.pointerDown(vm.engine!!.pos) }, { vm.pointerUp() })
    vm.settle()
  }

  @Test fun aMenuStartsTheCountAnew() = playing { vm ->
    vm.settle()
    vm.openDrawer()
    vm.play(5f, 100)
    assertEquals(Modal.DRAWER, vm.state.value.modal)
    assertFalse("the resting beat has its own pace", vm.idling.value)
    vm.closeModal()
    vm.play(2.8f)
    assertFalse(vm.idling.value)
    vm.settle()
    vm.exitToTitle()
    assertFalse("nor does the title", vm.idling.value)
  }

  // ============================================================== where

  private fun GameEngine.stand(at: Vec2, seconds: Float = 4f) {
    placeHero(at)
    repeat((seconds * 60).toInt()) { update(1f / 60f, Vec2.ZERO, false) }
  }

  @Test fun everyHavenIsTranquil() {
    val w = World(7)
    val g = GameEngine(endgameHero(40), w, seed = 3)
    val hub = w.npcs.filter { w.zoneAt(it.pos).safe }
    assertTrue(hub.map { w.zoneAt(it.pos) }.distinct().size == 2)
    val loud = hub.filter { g.stand(it.pos + Vec2(0f, 1f)); g.inHaven && !g.tranquil }
    assertTrue("beside all of the hubs' folk but those by the gates: ${loud.map { it.kind }} of ${hub.size}", loud.size <= hub.size / 5)
    for ((name, at) in listOf("Oakhaven's fire" to w.campfire, "the Hearth Outpost" to w.spireArrival, "the Lee" to w.starfallArrival)) {
      g.stand(at)
      assertTrue("$name is a haven", g.inHaven)
      assertTrue("$name: near ${g.enemies.filter { it.alive && it.pos.dist(g.pos) < 18f }.map { "${it.type} ${it.state} ${it.pos.dist(g.pos)}" }}", g.tranquil)
    }
  }

  @Test fun neverInTheWilds() = playing { vm ->
    val g = vm.engine!!
    g.placeHero(g.world.trail[g.world.trail.size / 2])
    g.enemies.forEach { it.hp = 0f; it.state = com.example.froddom.engine.AiState.DEAD }
    vm.play(6f)
    assertFalse("not even where nothing is left alive", g.tranquil || vm.idling.value)
  }

  @Test fun aCreatureACastOrABlowWakesIt() = playing { vm ->
    val g = vm.engine!!
    vm.settle()
    val rat = g.enemies.first { it.alive }
    val home = rat.pos
    rat.pos = g.pos + Vec2(6f, 0f)
    assertFalse("a creature close by", g.tranquil)
    rat.pos = home
    vm.settle()
    g.useSkill(SkillSlot.DASH)
    vm.play(0.05f)
    assertFalse("a dash", vm.idling.value)
    vm.play(2.9f)
    assertFalse(vm.idling.value)
    vm.play(3f)
    vm.settle()
  }

  // ============================================================== how

  /** The loop of `runFrames` on a display of [hz], idle from [from] to [to] (seconds): the frames it plays. A timer rings up to [late] ms late. */
  private fun played(hz: Double, from: Double, to: Double, late: Int = 0): List<Double> {
    val limiter = FrameLimiter()
    val out = mutableListOf<Double>()
    var free = 0L
    var n = 0
    while (free < 8_000_000_000L) {
      val refresh = (ceil(free * hz / 1e9 - 1e-6).toLong() * 1e9 / hz).toLong()
      val t = refresh / 1e9
      limiter.idle = t >= from && t < to
      if (limiter.due(refresh)) out += t
      val nap = limiter.napMs(refresh)
      free = refresh + 1_000 + (if (nap > 0) nap + (if (late > 0) n++ % (late + 1) else 0) else 0) * 1_000_000
      if (limiter.idle && free / 1e9 > to) free = maxOf(refresh + 1_000, (to * 1e9).toLong()) // a touch ends the nap
    }
    return out
  }

  @Test fun idlingPlaysThirtyEvenFrames() {
    for (hz in listOf(30.0, 60.0, 90.0, 120.0)) for (late in 0..3) {
      val idle = played(hz, 2.0, 6.0, late).filter { it > 2.1 && it < 6.0 }
      val gaps = idle.zipWithNext { a, b -> (b - a) * 1000 }
      assertTrue("$hz Hz, timers $late ms late: ${gaps.minOrNull()}..${gaps.maxOrNull()} ms", gaps.all { it in 30.0..36.0 })
      if (hz > 30.0) assertTrue(played(hz, 2.0, 6.0, late).count { it in 0.5..1.5 } in 58..62)
    }
  }

  @Test fun theFirstFrameAfterATouchIsTheVeryNextRefresh() {
    for (hz in listOf(60.0, 90.0, 120.0)) for (k in 0..9) {
      val touch = 5.0 + k * 0.0037
      val next = played(hz, 2.0, touch).filter { it >= touch }
      assertTrue("$hz Hz: ${(next[0] - touch) * 1000} ms", next[0] - touch <= 1.0 / hz + 0.0002)
      assertTrue("and 60 a second from there", next.count { it < touch + 1.0 } in 58..62)
    }
  }

  @Test fun gameTimeKeepsUpAtThirty() = playing { vm ->
    vm.settle()
    val start = vm.engine!!.time
    val began = nanos
    repeat(300) { nanos += FramePacing.IDLE_NANOS; vm.onFrame(nanos) }
    assertTrue("a frame is well under the engine's 0.05 s cap", FramePacing.IDLE_NANOS / 1e9 < 0.05)
    assertEquals("no second is lost", (nanos - began) / 1e9f, vm.engine!!.time - start, 0.01f)
  }

  // ============================================================== the panel

  @Test fun aPanelIsAskedForThirtyOnlyIfItGetsThereUnseen() {
    val hz = listOf(120f, 96f, 60.000004f, 48f, 30.000002f, 24f, 10f)
    fun modes(seamless: Boolean) = hz.mapIndexed { i, f -> FramePacing.Mode(i + 1, 1080, 2340, f, if (seamless) hz - f else emptyList()) }
    val s23 = modes(true)
    for (now in s23) {
      assertEquals(3, FramePacing.sixtyHz(now, s23)?.id)
      assertEquals(5, FramePacing.thirtyHz(now, s23)?.id)
    }
    assertNull("a flicker isn't worth it", FramePacing.thirtyHz(modes(false)[0], modes(false)))
    val plain = s23.filter { it.hz in 59f..61f }
    assertNull("a 60 Hz screen is left alone", FramePacing.thirtyHz(plain[0], plain))
    assertNull("so is a fast one without the mode", FramePacing.thirtyHz(s23[0], s23.filter { it.hz > 50f }))
  }
}
