package com.example.froddom

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import com.example.froddom.data.HeroRepository
import com.example.froddom.data.SaveStore
import com.example.froddom.domain.DevPreset
import com.example.froddom.domain.GameSettings
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SaveSlots
import com.example.froddom.domain.SkillSlot
import com.example.froddom.engine.Interaction
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.Vec2
import com.example.froddom.ui.AndroidPad
import com.example.froddom.ui.DrawerTab
import com.example.froddom.ui.GameKey
import com.example.froddom.ui.GameViewModel
import com.example.froddom.ui.MapView
import com.example.froddom.ui.Modal
import com.example.froddom.ui.Pad
import com.example.froddom.ui.PadAction
import com.example.froddom.ui.PadButton
import com.example.froddom.ui.PadState
import kotlin.random.Random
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

/** Session 111: R3 and Create send the map round its three states; the D-pad and Tab go round the drops in reach; three more ways to Hero & Bag (Session 112: L3 is only that). */
@OptIn(ExperimentalCoroutinesApi::class)
class Session111Test {
  private class MapStore(val map: MutableMap<String, String> = mutableMapOf()) : SaveStore {
    override suspend fun readAll(): Map<String, String> = map.toMap()
    override suspend fun update(transform: (Map<String, String>) -> Map<String, String?>) =
      transform(map.toMap()).forEach { (k, v) -> if (v == null) map.remove(k) else map[k] = v }
  }

  private val buttons = listOf(PadButton.R3, PadButton.CREATE)
  private var nanos = 1_000_000_000L
  private fun GameViewModel.frames(n: Int) = repeat(n) { nanos += 16_666_667L; onFrame(nanos) }
  private fun GameViewModel.tap(b: PadButton) { onPad(PadState(b.bit)); onPad(PadState.NEUTRAL); frames(1) }
  private val GameViewModel.dashing get() = engine!!.cooldownFraction(SkillSlot.DASH) > 0f

  private fun game(body: (GameViewModel) -> Unit) {
    Dispatchers.setMain(UnconfinedTestDispatcher())
    try {
      val store = MapStore()
      store.map[SaveSlots.MIGRATED_KEY] = "1"
      store.map[SaveSlots.slotKey(0)] = SaveCodec.encode(DevPreset.newHero(HeroProfile.create("TESTING43", HeroClass.PALADIN)).copy(campaignGuideSeen = true))
      body(GameViewModel(HeroRepository(store)).also { it.playSlot(0); it.frames(2) })
    } finally { Dispatchers.resetMain() }
  }

  @Test fun bothButtonsGoRoundTheThreeStates() {
    assertEquals(listOf(11, 8), buttons.map { it.index })
    for (b in buttons) game { vm ->
      assertEquals(MapView.CORNER, vm.mapView)
      repeat(2) {
        vm.tap(b); assertEquals(b.name, MapView.FULL, vm.mapView); assertTrue(vm.automapOpen && vm.settings.minimap)
        vm.tap(b); assertEquals(b.name, MapView.HIDDEN, vm.mapView); assertFalse(vm.automapOpen || vm.settings.minimap)
        vm.tap(b); assertEquals(b.name, MapView.CORNER, vm.mapView); assertTrue(!vm.automapOpen && vm.settings.minimap)
      }
      assertFalse(vm.state.value.paused)
    }
  }

  @Test fun theTwoShareOneRoundAndAHeldButtonIsOneStep() = game { vm ->
    vm.tap(PadButton.R3); vm.tap(PadButton.CREATE); assertEquals(MapView.HIDDEN, vm.mapView)
    vm.onPad(PadState(PadButton.R3.bit)); vm.frames(30); vm.onPad(PadState(PadButton.R3.bit, right = Pad.stick(1f, 0f)))
    assertEquals(MapView.CORNER, vm.mapView)
  }

  @Test fun theCircleClosesTheBigMapToTheCorner() {
    for (b in buttons) game { vm ->
      vm.tap(b)
      assertEquals("the Dash button's Circle is the map's now", listOf(PadButton.R2), vm.badges(PadAction.DASH))
      vm.tap(PadButton.CIRCLE)
      assertEquals(MapView.CORNER, vm.mapView)
      assertFalse("no pause menu", vm.state.value.paused); assertEquals(Modal.NONE, vm.state.value.modal)
      assertFalse("and no dash", vm.dashing)
      assertEquals(listOf(PadButton.CIRCLE, PadButton.R2), vm.badges(PadAction.DASH))
      vm.tap(PadButton.CIRCLE); assertTrue("with no map up it dashes as ever", vm.dashing)
    }
  }

  @Test fun theCircleLeadsToTheCornerEvenIfTheMinimapWasFolded() = game { vm ->
    vm.toggleMinimap(); vm.onKey(GameKey.MAP, down = true)
    assertEquals(MapView.FULL, vm.mapView)
    vm.tap(PadButton.CIRCLE); assertEquals(MapView.CORNER, vm.mapView)
  }

  @Test fun theOtherButtonsPlayOnUnderTheBigMap() = game { vm ->
    vm.tap(PadButton.R3)
    for (b in PadButton.entries - PadButton.CIRCLE) assertNull(b.name, Pad.overMap(b))
    vm.tap(PadButton.R2); assertTrue(vm.dashing); assertEquals(MapView.FULL, vm.mapView)
  }

  @Test fun inAMenuTheMapStaysAsItIs() = game { vm ->
    for (b in buttons) assertNull(Pad.action(b, menu = true))
    vm.tap(PadButton.R3); vm.tap(PadButton.TOUCHPAD); assertEquals(Modal.DRAWER, vm.state.value.modal)
    for (b in buttons) { vm.tap(b); assertEquals(MapView.FULL, vm.mapView) }
    vm.tap(PadButton.CIRCLE)
    assertEquals("the Circle closes the drawer first", Modal.NONE to MapView.FULL, vm.state.value.modal to vm.mapView)
    vm.tap(PadButton.CIRCLE); assertEquals(MapView.CORNER, vm.mapView)
  }

  @Test fun hiddenIsKeptInTheSettings() = game { vm ->
    vm.tap(PadButton.R3); vm.tap(PadButton.R3)
    assertFalse(GameSettings.decode(vm.settings.encode()).minimap)
  }

  @Test fun androidsRightStickClickIsR3() {
    var now = PadState.NEUTRAL
    val pad = AndroidPad { now = it }
    assertTrue(pad.key(KeyEvent.KEYCODE_BUTTON_THUMBR, true)); assertEquals(PadState(PadButton.R3.bit), now)
    pad.key(KeyEvent.KEYCODE_BUTTON_THUMBR, false); assertTrue(now.neutral)
    assertEquals(PadButton.L3, AndroidPad.button(KeyEvent.KEYCODE_BUTTON_THUMBL))
  }

  // ============================================================== the drops in reach

  private val GameViewModel.target get() = (engine!!.interaction() as? Interaction.PickUp)?.drop?.item?.name

  /** Out in the wilds with nobody near and four drops in reach, named A to D: the order they are gone round. The nearest is C. One more lies too far off. */
  private fun looting(body: (GameViewModel) -> Unit) = game { vm ->
    val g = vm.engine!!
    val stone = g.world.npcs.first { it.kind == NpcKind.WAYSTONE && !g.world.isTown(it.pos) }.pos
    g.placeHero((0 until 32).map { stone + Vec2.fromAngle(it * 0.196f, 5f) }.first { g.world.walkable(stone, it) && !g.world.isTown(it) })
    g.enemies.forEach { it.pos = Vec2(1f, 1f) }; g.drops.clear()
    val gen = LootGenerator(Random(5))
    fun lay(name: String, rarity: Rarity, dx: Float) = g.dropItem(generateSequence { gen.roll(3, minRarity = rarity) }.first { it.rarity == rarity && !it.isRareBase && !it.isRiftBase }.copy(name = name), g.pos + Vec2(dx, 0f))
    lay("D", Rarity.NORMAL, 1.4f); lay("C", Rarity.NORMAL, 0.3f); lay("B", Rarity.MAGIC, -0.9f); lay("A", Rarity.RARE, 1.1f); lay("Far", Rarity.RARE, 3f)
    vm.onPad(Pad.state(PadButton.R3.bit, 0f, 0f, 0f, 0f)); vm.onPad(PadState.NEUTRAL); vm.tap(PadButton.CIRCLE); vm.frames(2) // the pad is in the hand
    body(vm)
  }

  @Test fun aTapOfTheDPadGoesRoundTheDropsInReach() = looting { vm ->
    assertEquals("the nearest, as ever", "C", vm.target)
    assertTrue(vm.hud.lootCycles)
    val gone = List(5) { vm.tap(PadButton.DOWN); assertEquals("the world marks it", vm.target, vm.lootTarget?.item?.name); vm.target }
    assertEquals(listOf("D", "A", "B", "C", "D"), gone)
    assertEquals("no bag", Modal.NONE, vm.state.value.modal)
  }

  @Test fun theDPadGoesBothWaysAndDoesNotWalk() = looting { vm ->
    val at = vm.engine!!.pos
    assertEquals(listOf("D", "A", "B"), List(3) { vm.tap(PadButton.DOWN); vm.target })
    assertEquals(listOf("A", "D", "C", "B"), List(4) { vm.tap(PadButton.UP); vm.target })
    assertEquals(at, vm.engine!!.pos)
  }

  @Test fun aHeldDPadWalksAndAWalkingOneChoosesNothing() = looting { vm ->
    val g = vm.engine!!
    val at = g.pos
    vm.onPad(PadState(PadButton.DOWN.bit)); vm.frames(10); assertEquals("a tap's length", at, g.pos)
    vm.frames(12); assertTrue("held, it walks", g.pos.dist(at) > 0.1f)
    vm.onPad(PadState.NEUTRAL); vm.frames(1); g.placeHero(at); g.forgetLootPick()
    vm.onPad(PadState(PadButton.RIGHT.bit)); vm.onPad(PadState(PadButton.RIGHT.bit or PadButton.DOWN.bit))
    assertNull("already on the way", g.lootPick)
  }

  @Test fun theCrossPicksUpTheChosenOne() = looting { vm ->
    val g = vm.engine!!
    vm.tap(PadButton.DOWN); vm.tap(PadButton.DOWN); assertEquals("A", vm.target)
    vm.tap(PadButton.CROSS)
    assertEquals("A", g.hero.bag.last().name)
    assertEquals(setOf("B", "C", "D", "Far"), g.drops.mapNotNull { it.item?.name }.toSet())
    assertEquals("then the nearest again", "C", vm.target)
    repeat(3) { vm.tap(PadButton.CROSS) }
    assertNull(vm.target); assertFalse(vm.hud.lootCycles)
  }

  @Test fun theChoiceIsLetGoOutOfReach() = looting { vm ->
    val g = vm.engine!!
    vm.tap(PadButton.DOWN); val at = g.pos; assertEquals("D", vm.target)
    g.placeHero(at + Vec2(-1f, 0f)); vm.frames(2)
    assertNull(g.lootPick); assertEquals("B", vm.target)
  }

  @Test fun tabGoesRoundThemTooAndElseItIsTheMaps() = looting { vm ->
    fun tab() { vm.onKey(GameKey.CYCLE_LOOT, down = true); vm.onKey(GameKey.CYCLE_LOOT, down = false); vm.frames(1) }
    tab(); assertEquals("D" to "D", vm.target to vm.lootTarget?.item?.name); assertFalse(vm.automapOpen)
    vm.engine!!.drops.clear(); vm.frames(1); tab(); assertTrue(vm.automapOpen)
  }

  // ============================================================== Hero & Bag

  /** Session 112: L3 and the drops have nothing to do with each other any more. */
  @Test fun l3IsAlwaysHeroAndBagWhateverLiesInReach() {
    for (kept in listOf(setOf("A", "B", "C", "D"), setOf("C"), emptySet())) looting { vm ->
      val g = vm.engine!!
      g.drops.removeAll { it.item?.name !in kept }; vm.frames(1)
      assertEquals(kept.size > 1, vm.hud.lootCycles)
      val nearest = vm.target
      vm.tap(PadButton.L3); assertEquals("$kept", Modal.DRAWER to DrawerTab.GEAR, vm.state.value.modal to vm.state.value.drawerTab)
      vm.tap(PadButton.L3); assertEquals("$kept", Modal.NONE, vm.state.value.modal)
      assertNull("no drop was chosen", g.lootPick); assertEquals(nearest, vm.target)
      vm.tap(PadButton.OPTIONS); vm.tap(PadButton.L3); assertTrue("the pause menu stays", vm.state.value.paused && vm.state.value.modal == Modal.NONE)
    }
    for (menu in listOf(true, false)) assertEquals(PadAction.PACK, Pad.action(PadButton.L3, menu))
    assertEquals(listOf(PadButton.L3, PadButton.TOUCHPAD), Pad.badges(PadAction.PACK))
  }

  @Test fun thePauseMenuLeadsToTheBag() = game { vm ->
    vm.tap(PadButton.OPTIONS); assertTrue(vm.state.value.paused)
    vm.openBagFromPause()
    assertEquals(Modal.DRAWER to DrawerTab.GEAR, vm.state.value.modal to vm.state.value.drawerTab)
    vm.tap(PadButton.CIRCLE)
    assertEquals("closed, the game plays on", Modal.NONE to false, vm.state.value.modal to vm.state.value.paused)
  }

  @Test fun androidsTouchpadClickIsTheTouchpad() = game { vm ->
    val pad = AndroidPad(vm::onPad)
    val primary = MotionEvent.BUTTON_PRIMARY
    fun click() {
      assertTrue(pad.click(MotionEvent.ACTION_DOWN, primary)); assertTrue(pad.click(MotionEvent.ACTION_BUTTON_PRESS, primary)); assertTrue(pad.click(MotionEvent.ACTION_MOVE, primary))
      pad.motion { 0f } // the sticks report meanwhile
      assertTrue(pad.click(MotionEvent.ACTION_BUTTON_RELEASE, 0)); assertTrue(pad.click(MotionEvent.ACTION_UP, 0))
    }
    click(); assertEquals("one click, one toggle", Modal.DRAWER to DrawerTab.GEAR, vm.state.value.modal to vm.state.value.drawerTab)
    click(); assertEquals(Modal.NONE, vm.state.value.modal)
    assertTrue("a resting finger is swallowed", pad.click(MotionEvent.ACTION_DOWN, 0)); pad.click(MotionEvent.ACTION_UP, 0); assertEquals(Modal.NONE, vm.state.value.modal)
    assertFalse("hovering is Android's", pad.click(MotionEvent.ACTION_HOVER_MOVE, 0))
    pad.key(KeyEvent.KEYCODE_BUTTON_16, true); pad.key(KeyEvent.KEYCODE_BUTTON_16, false); assertEquals(Modal.DRAWER, vm.state.value.modal)
  }

  @Test fun onlyTouchpadsAndMiceAreAskedForTheirPad() {
    for (s in listOf(InputDevice.SOURCE_TOUCHPAD, InputDevice.SOURCE_MOUSE, InputDevice.SOURCE_MOUSE or InputDevice.SOURCE_TOUCHPAD)) assertTrue(AndroidPad.pointer(s))
    for (s in listOf(InputDevice.SOURCE_TOUCHSCREEN, InputDevice.SOURCE_TOUCHSCREEN or InputDevice.SOURCE_TOUCHPAD, InputDevice.SOURCE_JOYSTICK, InputDevice.SOURCE_GAMEPAD)) assertFalse(AndroidPad.pointer(s))
  }
}
