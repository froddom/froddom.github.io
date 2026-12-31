package com.example.froddom

import com.example.froddom.audio.SoundEngine
import com.example.froddom.audio.SoundOutput
import com.example.froddom.data.HeroRepository
import com.example.froddom.data.SaveStore
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SaveSlots
import com.example.froddom.domain.SkillSlot
import com.example.froddom.domain.Slot
import com.example.froddom.domain.StarterKit
import com.example.froddom.domain.TownHint
import com.example.froddom.engine.AstralCauseway
import com.example.froddom.engine.SoundCue
import com.example.froddom.engine.Vec2
import com.example.froddom.ui.DrawerTab
import com.example.froddom.ui.FISSURE_SHEET
import com.example.froddom.ui.FISSURE_VEIN
import com.example.froddom.ui.FissureLook
import com.example.froddom.ui.GameViewModel
import com.example.froddom.ui.Modal
import com.example.froddom.ui.Pad
import com.example.froddom.ui.PadAction
import com.example.froddom.ui.PadButton
import com.example.froddom.ui.PadState
import com.example.froddom.ui.SpriteBank
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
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

/** Session 110: the painted Void Fissures, the town hints answered by a gamepad, and the pad's first press opening a browser's sound. */
@OptIn(ExperimentalCoroutinesApi::class)
class Session110Test {
  private class MapStore(val map: MutableMap<String, String> = mutableMapOf()) : SaveStore {
    override suspend fun readAll(): Map<String, String> = map.toMap()
    override suspend fun update(transform: (Map<String, String>) -> Map<String, String?>) =
      transform(map.toMap()).forEach { (k, v) -> if (v == null) map.remove(k) else map[k] = v }
  }
  private class Ear : SoundOutput {
    var gestures = 0
    override fun play(cue: SoundCue, volume: Float, rate: Float) = Unit
    override fun gesture() { gestures++ }
  }

  private val store = MapStore()
  private val ear = Ear()
  private val seen get() = TownHint.decode(store.map[TownHint.KEY])
  private var nanos = 1_000_000_000L
  private fun GameViewModel.run(seconds: Float = 2f) = repeat((seconds * 20).toInt()) { nanos += 50_000_000L; onFrame(nanos) }
  private fun held(b: PadButton) = PadState(b.bit)
  private fun GameViewModel.tap(b: PadButton) { onPad(held(b)); onPad(PadState.NEUTRAL) }

  /** A hero of level 3 with nothing learnt and boots in the bag: the first two hints fit. */
  private fun game(already: String = "", body: (GameViewModel) -> Unit) {
    val boots = LootGenerator(Random(7)).roll(itemLevel = 1, minRarity = Rarity.MAGIC, slot = Slot.BOOTS).copy(id = 700)
    val hero = StarterKit.newHero(HeroProfile.create("Sprig", HeroClass.PALADIN)).copy(level = 3, gold = 0, bag = listOf(boots), nextItemId = 800, campaignGuideSeen = true, endgameGuideSeen = true)
    store.map[SaveSlots.MIGRATED_KEY] = "1"; store.map[SaveSlots.slotKey(0)] = SaveCodec.encode(hero)
    if (already.isNotEmpty()) store.map[TownHint.KEY] = already
    Dispatchers.setMain(UnconfinedTestDispatcher())
    try { body(GameViewModel(HeroRepository(store), SoundEngine(ear)).also { it.playSlot(0); it.run() }) } finally { Dispatchers.resetMain() }
  }

  // ============================================================== the town hints by gamepad

  @Test fun theCrossFollowsAHint() = game { vm ->
    assertEquals(TownHint.UNSPENT_PASSIVES, vm.shownHint)
    vm.onPad(held(PadButton.CROSS))
    assertEquals(Modal.DRAWER to DrawerTab.PASSIVES, vm.state.value.modal to vm.state.value.drawerTab)
    assertEquals(setOf("UNSPENT_PASSIVES"), seen)
    assertNull(vm.hint)
    vm.onPad(PadState.NEUTRAL)
    vm.tap(PadButton.CIRCLE); assertEquals(Modal.NONE, vm.state.value.modal)
    vm.run(); assertEquals(TownHint.UNEQUIPPED_BAG_GEAR, vm.shownHint)
  }

  @Test fun theCircleSaysGotItAndDoesNotDash() = game { vm ->
    val g = vm.engine!!
    vm.tap(PadButton.CIRCLE); vm.run(0.1f)
    assertEquals(setOf("UNSPENT_PASSIVES"), seen)
    assertEquals(Modal.NONE to 0f, vm.state.value.modal to g.cooldownFraction(SkillSlot.DASH))
    vm.run(); vm.tap(PadButton.CIRCLE)
    assertEquals(setOf("UNSPENT_PASSIVES", "UNEQUIPPED_BAG_GEAR"), seen)
    vm.run(); assertNull(vm.shownHint)
    vm.tap(PadButton.CIRCLE)
    assertTrue("with none up it dashes as ever", g.cooldownFraction(SkillSlot.DASH) > 0f)
  }

  @Test fun aHintWithNoWayThereIsClosedByEither() {
    assertEquals(PadAction.FOLLOW_HINT to PadAction.DISMISS_HINT, Pad.answer(PadButton.CROSS, true) to Pad.answer(PadButton.CIRCLE, true))
    for (b in listOf(PadButton.CROSS, PadButton.CIRCLE)) assertEquals(PadAction.DISMISS_HINT, Pad.answer(b, false))
    for (b in PadButton.entries - PadButton.CROSS - PadButton.CIRCLE) for (way in listOf(true, false)) assertNull(b.name, Pad.answer(b, way))
  }

  @Test fun underAMenuThePadIsTheMenus() = game { vm ->
    vm.tap(PadButton.OPTIONS); assertTrue(vm.state.value.paused)
    assertNull(vm.shownHint); assertEquals(TownHint.UNSPENT_PASSIVES, vm.hint)
    vm.tap(PadButton.CIRCLE)
    assertFalse(vm.state.value.paused)
    assertEquals("the hint waits", TownHint.UNSPENT_PASSIVES to emptySet<String>(), vm.shownHint to seen)
    vm.toggleAutomap(); assertNull("nor is it under the map", vm.shownHint)
  }

  @Test fun theOtherButtonsPlayOnAndTheBadgesTellIt() = game { vm ->
    repeat(3) { vm.tap(PadButton.CREATE) } // Session 111: once round the map
    assertEquals(TownHint.UNSPENT_PASSIVES, vm.shownHint)
    assertEquals(listOf(PadButton.R1), vm.badges(PadAction.ATTACK))
    assertEquals(listOf(PadButton.R2), vm.badges(PadAction.DASH))
    vm.run(0.1f); assertFalse("the Cross is the banner's", vm.hud.crossUses)
    vm.dismissHint()
    assertEquals(Pad.badges(PadAction.ATTACK) to Pad.badges(PadAction.DASH), vm.badges(PadAction.ATTACK) to vm.badges(PadAction.DASH))
  }

  // ============================================================== the browser's sound

  @Test fun aPadsPressOpensTheSoundAndAStickDoesNot() = game { vm ->
    assertEquals(0, ear.gestures)
    vm.onPad(Pad.state(0, 1f, 0f, 0f, 0f)); assertEquals("a stick is no gesture", 0, ear.gestures)
    vm.onPad(held(PadButton.L1)); assertEquals(1, ear.gestures)
    vm.onPad(PadState(PadButton.L1.bit, Vec2(1f, 0f))); assertEquals("still held", 1, ear.gestures)
    vm.onPad(PadState.NEUTRAL); assertEquals("let go", 1, ear.gestures)
    vm.tap(PadButton.CREATE); assertEquals("a browser that refused is asked again", 2, ear.gestures)
    vm.toggleMute(); vm.tap(PadButton.CREATE); assertEquals("a muted game opens nothing", 2, ear.gestures)
  }

  @Test fun theTitleHearsThePadToo() {
    store.map[SaveSlots.MIGRATED_KEY] = "1"
    Dispatchers.setMain(UnconfinedTestDispatcher())
    try { GameViewModel(HeroRepository(store), SoundEngine(ear)).tap(PadButton.CROSS); assertEquals(1, ear.gestures) } finally { Dispatchers.resetMain() }
  }

  // ============================================================== the fissures

  @Test fun theLitLipIsTheOneTowardsTheLight() {
    for (i in 0 until 48) {
      val angle = i * PI.toFloat() / 12f - 2f * PI.toFloat()
      val look = FissureLook.of(Vec2(3f, 4f), angle, 4f)
      val lower = Vec2(-sin(angle), cos(angle)) * (if (look.mirrored) -1f else 1f)
      assertTrue("at $angle the lit lip lies to $lower", lower.x + lower.y > -0.01f)
    }
  }

  @Test fun everyFissureHasItsPictureAndNoneIsMuchStretched() {
    val looks = AstralCauseway.FISSURES.map { f -> FissureLook.of(f.at, f.angle, f.half) to f }
    for ((look, f) in looks) assertTrue("$look for ${f.half}", f.half * 2f / look.tiles in 0.9f..1.15f)
    assertTrue("more than one picture along the road", looks.map { it.first.row }.toSet().size >= 3)
    assertEquals(FissureLook(3, 5, false), FissureLook.of(Vec2(1f, 1f), 0f, 3f))
    for (x in 0 until 60) assertTrue(FissureLook.of(Vec2(x + 0.5f, 9f), 0f, 4f).row in 0..2)
  }

  @Test fun thePaintingsAreShippedAndNothingBlurredIsLeft() {
    val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "CLAUDE.md").exists() && File(it, "gradle.properties").exists() }
    for (n in listOf(FISSURE_SHEET, FISSURE_VEIN)) {
      assertTrue(n, n in SpriteBank.GROUND)
      assertTrue(n, File(root, "shared/src/commonMain/composeResources/drawable/$n.webp").length() > 10_000)
    }
    val art = File(root, "shared/src/commonMain/kotlin/com/example/froddom/ui/FissureArt.kt").readText()
    for (soft in listOf("drawGlow", "drawLine", "drawPath")) assertFalse("$soft in FissureArt", "$soft(" in art)
    // Where they lie, how wide and how hard they strike is as it was.
    assertEquals(11, AstralCauseway.FISSURES.size)
    assertEquals(listOf(0.95f, 4.8f, 1.4f, 0.9f), listOf(AstralCauseway.FISSURE_WIDTH, AstralCauseway.FISSURE_PERIOD, AstralCauseway.FISSURE_FUSE, AstralCauseway.FISSURE_ROLL))
  }
}
