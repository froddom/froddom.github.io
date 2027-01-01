package com.example.froddom

import com.example.froddom.data.HeroRepository
import com.example.froddom.data.SaveStore
import com.example.froddom.domain.ControlOffsets
import com.example.froddom.domain.GameSettings
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SaveSlots
import com.example.froddom.domain.TouchControls
import com.example.froddom.ui.ControlBox
import com.example.froddom.ui.GameViewModel
import com.example.froddom.ui.TouchButton
import com.example.froddom.ui.TouchLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 116: an upright phone's touch controls never overlap, and the player can move them, each way up for itself. */
@OptIn(ExperimentalCoroutinesApi::class)
class Session116Test {
  private class MapStore(val map: MutableMap<String, String> = mutableMapOf()) : SaveStore {
    override suspend fun readAll(): Map<String, String> = map.toMap()
    override suspend fun update(transform: (Map<String, String>) -> Map<String, String?>) =
      transform(map.toMap()).forEach { (k, v) -> if (v == null) map.remove(k) else map[k] = v }
  }

  /** The HUD's area of a 360 x 800 screen: 6 dp off at either side and 4 at top and foot; on Android the back and home gestures' strips as well. */
  private val browser = 348f to 792f
  private val android = 288f to 720f

  private fun boxes(t: TouchLayout): Map<String, ControlBox> = TouchButton.entries.associate { it.name to t.box(it) } + ("STICK" to t.stick)

  private fun assertClear(t: TouchLayout, what: String) {
    val all = boxes(t).entries.toList()
    for ((i, a) in all.withIndex()) {
      assertTrue("$what: ${a.key} on the screen: ${a.value}", a.value.x >= 0f && a.value.y >= 0f && a.value.right <= t.width && a.value.bottom <= t.height)
      for (b in all.drop(i + 1)) assertFalse("$what: ${a.key} ${a.value} overlaps ${b.key} ${b.value}", a.value.overlaps(b.value))
    }
  }

  @Test
  fun uprightNothingOverlapsAndAllOfItIsOnTheScreen() {
    for ((w, h) in listOf(browser, android, 308f to 560f, 363f to 740f, 400f to 860f, 418f to 900f, 560f to 900f)) {
      val t = TouchLayout.of(w, h)
      assertClear(t, "$w x $h")
      for (b in TouchButton.entries) {
        assertTrue("$w: $b keeps to the right half", t.box(b).x >= w / 2f)
        assertTrue("$w: $b is a finger wide", t.box(b).width >= 44f)
        assertTrue("$w: $b is clear of the foot", h - t.box(b).bottom >= TouchLayout.UPRIGHT_LIFT)
        assertFalse("$w: $b is clear of where the thumb steers", t.box(b).overlaps(t.stickArea))
      }
      assertTrue("$w: a clear gap beside the stick", t.cluster.x - t.stick.right >= 20f)
    }
  }

  @Test
  fun twoTiersInABrowserAndThreeBetweenGestureStrips() {
    val two = TouchLayout.of(browser.first, browser.second)
    for (upper in listOf(TouchButton.SKILL_2, TouchButton.DASH, TouchButton.PORTAL)) for (lower in listOf(TouchButton.ATTACK, TouchButton.SKILL_1, TouchButton.FLASK))
      assertTrue("$upper over $lower", two.box(upper).centerY < two.box(lower).y)
    assertTrue(two.cluster.height < 130f)
    assertEquals(122f, TouchLayout.of(android.first, android.second).cluster.width, 0f)
  }

  @Test
  fun onItsSideEverythingIsWhereItWas() {
    for ((w, h) in listOf(628f to 352f, 900f to 400f)) {
      val t = TouchLayout.of(w, h)
      for (a in TouchButton.entries) for (b in TouchButton.entries) if (a < b) t.box(a).let { p -> t.box(b).let { q -> // its round buttons nest, so their corners may cross but never they themselves
        assertTrue("$a and $b", kotlin.math.hypot(p.centerX - q.centerX, p.centerY - q.centerY) >= (p.width + q.width) / 2f)
      } }
      val was = mapOf(
        TouchButton.ATTACK to Triple(0f, 0f, 84f), TouchButton.SKILL_1 to Triple(96f, 4f, 62f), TouchButton.SKILL_2 to Triple(78f, 76f, 62f),
        TouchButton.DASH to Triple(12f, 98f, 58f), TouchButton.FLASK to Triple(172f, 4f, 54f), TouchButton.PORTAL to Triple(238f, 4f, 46f),
      )
      for ((b, p) in was) t.place(b).let { assertEquals(b.name, p, Triple(it.right, it.bottom, it.size)) }
      assertEquals(84f to h - 84f, t.stick.centerX to t.stick.centerY)
      t.stickArea.let { assertEquals(0f, it.x, 0f); assertEquals(h * 0.28f, it.y, 0.01f); assertEquals(w * 0.42f, it.width, 0.01f); assertEquals(h, it.bottom, 0.01f) }
      assertEquals(ControlBox(w - 150f - 200f, h - 100f - 44f, 200f, 44f), t.interact(200f, 44f))
    }
  }

  @Test
  fun whereverTheyAreDraggedTheyStayOnTheScreen() {
    for ((w, h) in listOf(browser, android, 628f to 352f, 900f to 400f)) for (x in listOf(-4000, -150, 0, 90, 4000)) for (y in listOf(-4000, -200, 0, 15, 4000)) {
      val t = TouchLayout.of(w, h, ControlOffsets(x, y, x, y))
      for ((name, b) in boxes(t)) assertTrue("$w x $h by $x, $y: $name $b", b.x >= -0.01f && b.y >= -0.01f && b.right <= w + 0.01f && b.bottom <= h + 0.01f)
      assertTrue("the thumb finds the stick", t.stickArea.contains(t.stick.centerX, t.stick.centerY))
      assertEquals("what is kept is what is seen", t.cluster, TouchLayout.of(w, h, t.effective).cluster)
      val pill = t.interact(minOf(300f, w), 44f)
      assertTrue("$w x $h by $x, $y: $pill", pill.x >= 0f && pill.right <= w && pill.y >= 0f && pill.bottom <= h)
      for (b in TouchButton.entries) assertFalse("$w x $h by $x, $y: the pill is off $b", pill.overlaps(t.box(b)))
    }
  }

  @Test
  fun offsetsAreWrittenAndReadEachWayUp() {
    val p = ControlOffsets(12, -30, -40, -5); val l = ControlOffsets(0, 7, 0, 0)
    for (c in listOf(TouchControls(), TouchControls(portrait = p), TouchControls(landscape = l), TouchControls(p, l))) {
      val s = GameSettings(sound = false, showFps = true, controls = c)
      assertEquals(s, GameSettings.decode(s.encode()))
    }
    assertEquals("sfx:on,shake:on,vol:80", GameSettings().encode())
    for (bad in listOf("", "1/2/3", "1/2/3/4/5", "a/b/c/d", "1/2/3/99999")) assertEquals(ControlOffsets.DEFAULT, GameSettings.decode("padP:$bad").controls.portrait)
  }

  @Test
  fun movedSavedResetAndCalledOff() {
    val store = MapStore(mutableMapOf(SaveSlots.MIGRATED_KEY to "1", SaveSlots.slotKey(0) to SaveCodec.encode(HeroState(profile = HeroProfile("Pip", HeroClass.PALADIN)))))
    fun kept() = runBlocking { HeroRepository(store).load() }.settings.controls
    val p = ControlOffsets(10, -60, -20, -80); val l = ControlOffsets(-5, 0, 0, -12)
    Dispatchers.setMain(UnconfinedTestDispatcher())
    try {
      val vm = GameViewModel(HeroRepository(store)).also { it.playSlot(0) }
      vm.startMoveControls(); assertFalse("only from the pause menu", vm.movingControls)
      vm.pause()
      fun edit(upright: Boolean, to: ControlOffsets) { vm.startMoveControls(); vm.moveControls(upright, to) }
      edit(true, p)
      assertEquals("seen at once", p, vm.controls.portrait); assertEquals("kept only by Save", TouchControls(), kept())
      vm.saveControls()
      assertFalse(vm.movingControls); assertTrue("back in the pause menu", vm.state.value.paused)
      assertEquals(TouchControls(portrait = p), kept())
      edit(false, l); vm.saveControls()
      assertEquals(TouchControls(p, l), kept())
      assertEquals("another visit finds them", TouchControls(p, l), GameViewModel(HeroRepository(store)).settings.controls)
      edit(true, ControlOffsets.DEFAULT); vm.saveControls()
      assertEquals("one way up reset, the other as it was", TouchControls(landscape = l), kept())
      edit(false, p); assertFalse("back only closes the editor", vm.onBack())
      assertTrue(vm.state.value.paused && !vm.state.value.exitArmed && !vm.movingControls)
      assertEquals(l, vm.controls.landscape); assertEquals(TouchControls(landscape = l), kept())
      edit(false, p); vm.resume(); assertEquals("nothing half done is left behind", l, vm.controls.landscape)
    } finally { Dispatchers.resetMain() }
  }
}
