package com.example.froddom

import com.example.froddom.data.HeroRepository
import com.example.froddom.data.SaveStore
import com.example.froddom.domain.GameSettings
import com.example.froddom.domain.GuidePager
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SaveSlots
import com.example.froddom.domain.ScreenOrientation
import com.example.froddom.domain.StarterKit
import com.example.froddom.ui.CampaignCards
import com.example.froddom.ui.GameKey
import com.example.froddom.ui.GameViewModel
import com.example.froddom.ui.GuideCards
import com.example.froddom.ui.Modal
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 104: the paged guides, the new player's once and by itself, and which way up the screen is held. */
@OptIn(ExperimentalCoroutinesApi::class)
class Session104Test {
  private class MapStore(val map: MutableMap<String, String> = mutableMapOf()) : SaveStore {
    override suspend fun readAll(): Map<String, String> = map.toMap()
    override suspend fun update(transform: (Map<String, String>) -> Map<String, String?>) =
      transform(map.toMap()).forEach { (k, v) -> if (v == null) map.remove(k) else map[k] = v }
  }

  private val store = MapStore()
  private val fresh: HeroState get() = StarterKit.newHero(HeroProfile.create("Sprig", HeroClass.PALADIN))
  private fun saved() = SaveCodec.decode(store.map[SaveSlots.slotKey(0)])!!

  private fun game(h: HeroState = fresh, body: (GameViewModel) -> Unit) {
    Dispatchers.setMain(UnconfinedTestDispatcher())
    try {
      store.map[SaveSlots.MIGRATED_KEY] = "1"
      store.map[SaveSlots.slotKey(0)] = SaveCodec.encode(h)
      body(GameViewModel(HeroRepository(store)).also { it.playSlot(0) })
    } finally { Dispatchers.resetMain() }
  }

  // ============================================================== the flag

  @Test fun theFlagIsFalseUntilSavedAndComesBack() {
    assertFalse(HeroState(HeroProfile.create("Sprig", HeroClass.PALADIN)).campaignGuideSeen)
    val old = SaveCodec.encode(fresh)
    assertFalse("nothing to say, nothing written", "campaign=" in old)
    assertFalse("a save without the line hasn't seen it", SaveCodec.decode(old)!!.campaignGuideSeen)
    val read = SaveCodec.decode(SaveCodec.encode(fresh.copy(campaignGuideSeen = true)))!!
    assertTrue(read.campaignGuideSeen)
    assertFalse("the endgame's guide is another matter", read.endgameGuideSeen)
    for (junk in listOf("campaign=", "campaign=maybe")) assertFalse(junk, SaveCodec.decode(old + junk + "\n")!!.campaignGuideSeen)
  }

  // ============================================================== once, by itself

  @Test fun itOpensByItselfOnceAndNeverAgain() {
    game { vm ->
      vm.offerCampaignGuide()
      assertEquals(Modal.CAMPAIGN_GUIDE, vm.state.value.modal)
      assertTrue("the world waits", vm.state.value.resting)
      assertFalse("open is not yet seen", saved().campaignGuideSeen)
      repeat(3) { vm.guideNext() }
      vm.closeModal()
      assertEquals(Modal.NONE, vm.state.value.modal)
      assertTrue("saved at once", saved().campaignGuideSeen)
      vm.offerCampaignGuide()
      assertEquals("not twice in one sitting", Modal.NONE, vm.state.value.modal)
    }
    game(saved()) { vm -> vm.offerCampaignGuide(); assertEquals("nor in the next", Modal.NONE, vm.state.value.modal) }
  }

  @Test fun skippingItOnTheFirstPageCountsToo() = game { vm ->
    vm.offerCampaignGuide()
    vm.onKey(GameKey.ESCAPE, down = true)
    assertEquals(Modal.NONE, vm.state.value.modal)
    assertFalse("Esc closed the guide and did not pause", vm.state.value.paused)
    assertTrue(saved().campaignGuideSeen)
  }

  @Test fun thePauseMenuOpensItAgainAndIsThereAfterwards() = game(fresh.copy(campaignGuideSeen = true)) { vm ->
    vm.pause()
    vm.openCampaignGuide()
    vm.guideNext()
    assertFalse("back closes the guide first", vm.onBack())
    assertTrue(vm.state.value.paused && vm.state.value.modal == Modal.NONE && !vm.state.value.exitArmed)
    vm.openCampaignGuide()
    assertEquals("from the first page each time", 1, vm.guidePager.page)
  }

  // ============================================================== the pages

  @Test fun thePagesTurnAndStopAtTheirEnds() {
    for (n in listOf(GuidePager.CAMPAIGN, GuidePager.ENDGAME)) {
      var p = GuidePager(n)
      assertTrue(p.first && !p.last && p.back() == p)
      val seen = mutableListOf(p.page)
      while (!p.last) { p = p.next(); seen += p.page }
      assertEquals((1..n).toList(), seen)
      assertEquals("Page $n of $n", p.label)
      assertEquals(p, p.next())
      while (!p.first) p = p.back()
      assertEquals(1, p.page)
    }
    assertEquals(4, GuidePager.CAMPAIGN)
    assertEquals(3, GuidePager.ENDGAME)
  }

  @Test fun everyPageIsThereAndShort() {
    assertEquals(GuidePager.CAMPAIGN, CampaignCards.size)
    assertEquals(GuidePager.ENDGAME, GuideCards.size)
    for (c in CampaignCards + GuideCards) assertTrue(c.title, c.lines.size in 2..3 && c.lines.all { it.length <= 135 })
  }

  @Test fun theTwoGuidesShareOnePager() = game(fresh.copy(campaignGuideSeen = true)) { vm ->
    vm.showGuide(); vm.guideNext(); vm.guideNext(); vm.guideNext()
    assertEquals(GuidePager(3, 3), vm.guidePager)
    vm.closeModal(); vm.showGuide()
    assertEquals(GuidePager(3, 1), vm.guidePager)
  }

  // ============================================================== the screen

  @Test fun theOrientationIsKept() {
    assertEquals(ScreenOrientation.AUTO, GameSettings().orientation)
    assertFalse("Auto writes nothing", "turn" in GameSettings().encode())
    for (o in ScreenOrientation.entries) for (focus in listOf(true, false)) GameSettings(orientation = o, pauseOnFocusLoss = focus, minimap = false).let { assertEquals(it, GameSettings.decode(it.encode())) }
    for (old in listOf(null, "", "sfx:on,shake:off,vol:80", "turn:sideways", "turn:")) assertEquals("$old", ScreenOrientation.AUTO, GameSettings.decode(old).orientation)
    game { vm -> vm.setOrientation(ScreenOrientation.PORTRAIT) }
    game { vm -> assertEquals("in the next sitting", ScreenOrientation.PORTRAIT, vm.settings.orientation) }
  }

  @Test fun androidAsksForWhatIsChosen() {
    val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "CLAUDE.md").exists() && File(it, "gradle.properties").exists() }
    assertTrue("android:screenOrientation=\"unspecified\"" in File(root, "app/src/main/AndroidManifest.xml").readText())
    val main = File(root, "app/src/main/kotlin/com/example/froddom/MainActivity.kt").readText()
    for ((o, asked) in listOf("AUTO" to "UNSPECIFIED", "LANDSCAPE" to "SENSOR_LANDSCAPE", "PORTRAIT" to "SENSOR_PORTRAIT")) assertTrue(o, "ScreenOrientation.$o -> ActivityInfo.SCREEN_ORIENTATION_$asked\n" in main)
  }
}
