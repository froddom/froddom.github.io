package com.example.froddom

import com.example.froddom.data.HeroRepository
import com.example.froddom.data.SaveFile
import com.example.froddom.data.SaveStore
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SaveSlots
import com.example.froddom.domain.SeenGuides
import com.example.froddom.domain.StarterKit
import com.example.froddom.ui.GameViewModel
import com.example.froddom.ui.Modal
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

/** Session 105: a guide seen with one hero is seen for all of them. */
@OptIn(ExperimentalCoroutinesApi::class)
class Session105Test {
  private class MapStore(val map: MutableMap<String, String> = mutableMapOf()) : SaveStore {
    override suspend fun readAll(): Map<String, String> = map.toMap()
    override suspend fun update(transform: (Map<String, String>) -> Map<String, String?>) =
      transform(map.toMap()).forEach { (k, v) -> if (v == null) map.remove(k) else map[k] = v }
  }

  private val store = MapStore()
  private val account get() = SeenGuides.decode(store.map[SeenGuides.KEY])
  private fun hero(name: String) = StarterKit.newHero(HeroProfile.create(name, HeroClass.PALADIN))
  private fun put(slot: Int, h: HeroState) { store.map[SaveSlots.MIGRATED_KEY] = "1"; store.map[SaveSlots.slotKey(slot)] = SaveCodec.encode(h) }
  private fun load() = runBlocking { HeroRepository(store).load() }

  private fun game(body: (GameViewModel) -> Unit) {
    Dispatchers.setMain(UnconfinedTestDispatcher())
    try { body(GameViewModel(HeroRepository(store))) } finally { Dispatchers.resetMain() }
  }
  private fun GameViewModel.offered(): Boolean { offerCampaignGuide(); return state.value.modal == Modal.CAMPAIGN_GUIDE }

  @Test fun aNewAccountHasSeenNeither() {
    assertEquals(SeenGuides(), load().guides)
    assertFalse("nothing to say, nothing written", SeenGuides.KEY in store.map)
    for (a in listOf(true, false)) for (b in listOf(true, false)) SeenGuides(a, b).let { assertEquals(it, SeenGuides.decode(it.encode())) }
    assertEquals(SeenGuides(), SeenGuides.decode("junk,,campaigns"))
  }

  @Test fun dismissedByOneHeroItOpensForNoOther() {
    put(0, hero("Sprig")); put(1, hero("Moss"))
    game { vm ->
      vm.playSlot(0); assertTrue(vm.offered())
      vm.closeModal(); assertEquals("saved at once", SeenGuides(campaign = true), account)
      vm.playSlot(1); assertFalse("another slot, the same sitting", vm.offered())
      vm.openCreation(2); vm.createHero("Fern", HeroClass.WARLOCK); assertFalse("a hero made afterwards", vm.offered())
      vm.openCampaignGuide(); assertEquals("asked for, it opens", Modal.CAMPAIGN_GUIDE, vm.state.value.modal)
    }
    assertFalse("Moss's own save never said so", SaveCodec.decode(store.map[SaveSlots.slotKey(1)])!!.campaignGuideSeen)
    store.map.remove(SaveSlots.slotKey(0)) // and it outlives the hero who read it
    game { vm -> vm.playSlot(1); assertFalse("the next sitting", vm.offered()) }
  }

  @Test fun theEndgamesGuideToo() {
    put(0, hero("Sprig")); put(1, hero("Moss"))
    game { vm -> vm.playSlot(0); vm.showGuide(); vm.closeModal(); assertEquals(SeenGuides(endgame = true), account); assertTrue("the other guide is still to come", vm.offered()) }
    game { vm ->
      vm.playSlot(1); assertTrue(vm.guides.endgame)
      vm.showGuide(); assertTrue("the ? still opens it", vm.guideOpen)
    }
  }

  @Test fun oneHeroWhoHasSeenItTellsTheAccount() {
    put(0, hero("Sprig")); put(3, hero("Moss").copy(campaignGuideSeen = true)); put(5, hero("Fern").copy(endgameGuideSeen = true))
    assertEquals(SeenGuides(campaign = true, endgame = true), load().guides)
    assertEquals("written down", SeenGuides(campaign = true, endgame = true), account)
    game { vm -> vm.playSlot(0); assertFalse(vm.offered()) }
    // What the account knows stays when no hero says it.
    put(3, hero("Moss")); put(5, hero("Fern")); assertEquals(SeenGuides(campaign = true, endgame = true), load().guides)
  }

  @Test fun theOldSingleHeroSaveTellsItOnTheSameFirstRun() {
    store.map[SaveSlots.LEGACY_SAVE_KEY] = SaveCodec.encode(hero("Sprig").copy(campaignGuideSeen = true))
    assertEquals(SeenGuides(campaign = true), load().guides)
    assertEquals(SeenGuides(campaign = true), account)
  }

  /** A backup holds heroes and the stash as before; whoever was played since carries the news in their own save. */
  @Test fun aBackupBringsItToAnotherDevice() {
    put(0, hero("Sprig")); put(1, hero("Moss"))
    game { vm -> vm.playSlot(0); vm.offerCampaignGuide(); vm.closeModal(); vm.playSlot(1); vm.saveNow() }
    store.map.remove(SaveSlots.slotKey(0))
    val file = SaveFile.read(SaveFile.export(store.map, "2026")) as SaveFile.Read.Good
    store.map.clear()
    runBlocking { store.write(file.changes()) }
    assertEquals(SeenGuides(campaign = true), load().guides)
  }
}
