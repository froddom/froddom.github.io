package com.example.froddom

import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.RegionQuestState
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SaveSlots
import com.example.froddom.domain.SharedStash
import com.example.froddom.domain.StashTab
import com.example.froddom.engine.GameEngine
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 76: the hero's own stash tabs, one more for each finished Act, beside the Shared one. */
class Session76Test {
  private val gen = LootGenerator(Random(76))
  private fun hero(name: String = "Pip", items: Int = 0) =
    HeroState(HeroProfile.create(name, HeroClass.WARLOCK), bag = List(items) { gen.roll(5) }, nextItemId = 1000)
  private fun open(h: HeroState) = StashTab.PERSONAL.filter { it.open(h) }.map { it.number }

  private val fresh = hero()
  private val actOne = fresh.copy(highroadQuest = RegionQuestState(QuestStage.READY_TO_TURN_IN, 16, true))
  private val actTwo = actOne.copy(act2 = fresh.act2.vesperaFell())
  private val actThree = actTwo.copy(act3 = fresh.act3.solariusFell())
  private val actFour = actThree.copy(act4 = fresh.act4.aurelionFell())

  @Test
  fun everyFinishedActOpensATab() {
    assertEquals(listOf(1), open(fresh))
    assertEquals("the Abbot is not the end of Act I", listOf(1), open(fresh.copy(abbeyQuest = fresh.abbeyQuest.copy(stage = QuestStage.COMPLETE, abbotSlain = true))))
    assertEquals(listOf(1, 2), open(actOne))
    assertEquals(listOf(1, 2, 3), open(actTwo))
    assertEquals("Corvus is not the end of an Act", listOf(1, 2, 3), open(actTwo.copy(act3 = fresh.act3.corvusFell())))
    assertEquals(listOf(1, 2, 3, 4), open(actThree))
    assertEquals(listOf(1, 2, 3, 4), open(actFour))
    assertEquals("Aurelion's fall alone vouches for every Act before", listOf(1, 2, 3, 4), open(fresh.copy(act4 = fresh.act4.aurelionFell())))
    assertEquals(listOf("After Act I", "After Act II", "After Act III"), StashTab.PERSONAL.drop(1).map { it.lockCaption })
    assertTrue(StashTab.PERSONAL_3.lockText.startsWith("Unlocks after Act II"))
    for (h in listOf(fresh, actOne, actTwo, actThree, actFour)) assertTrue("the Shared tab is always open", StashTab.SHARED.open(h))
  }

  @Test
  fun oldSavesHaveTheTabsTheyEarned() {
    for (h in listOf(fresh, actOne, actTwo, actThree, actFour)) assertEquals(open(h), open(SaveCodec.decode(SaveCodec.encode(h))!!))
  }

  @Test
  fun aTabTakesTwentyAndALockedOneNone() {
    var h = hero(items = HeroState.BAG_CAPACITY)
    assertNull(StashTab.PERSONAL_2.deposit(h, h.bag[0].id))
    repeat(StashTab.SLOTS) { h = StashTab.PERSONAL_1.deposit(h, h.bag[0].id)!! }
    assertEquals(StashTab.SLOTS, StashTab.PERSONAL_1.items(h).size)
    assertEquals(HeroState.BAG_CAPACITY - StashTab.SLOTS, h.bag.size)
    assertNull("full", StashTab.PERSONAL_1.deposit(h, h.bag[0].id))
    val first = StashTab.PERSONAL_1.items(h)[0]
    val out = StashTab.PERSONAL_1.withdraw(h, 0, 5000)!!
    assertEquals(first.copy(id = 5000), out.bag.last())
    assertEquals(StashTab.SLOTS - 1, StashTab.PERSONAL_1.items(out).size)
    assertNull(StashTab.PERSONAL_1.withdraw(h, 99, 5001))
    assertNull("no room", StashTab.PERSONAL_1.withdraw(h.copy(bag = List(HeroState.BAG_CAPACITY) { gen.roll(5) }), 0, 5001))
  }

  @Test
  fun theTabsAreSavedWithTheHero() {
    var h = actThree.copy(bag = List(8) { gen.roll(30) })
    val kept = mutableMapOf<StashTab, List<Item>>()
    StashTab.PERSONAL.forEach { t -> repeat(2) { val i = h.bag[0]; kept[t] = kept[t].orEmpty() + i; h = t.deposit(h, i.id)!! } }
    val back = SaveCodec.decode(SaveCodec.encode(h))!!
    assertEquals(kept, back.stash)
    assertTrue(back.bag.isEmpty())
    assertEquals(h.copy(stash = emptyMap()).let { SaveCodec.encode(it) }, SaveCodec.encode(back.copy(stash = emptyMap())))
    // A save changed by hand: nothing in a tab the hero hasn't earned is lost or out of reach.
    val low = SaveCodec.decode(SaveCodec.encode(fresh.copy(stash = mapOf(StashTab.PERSONAL_4 to kept[StashTab.PERSONAL_4]!!))))!!
    assertEquals(listOf(1, 4), open(low))
    assertNotNull(StashTab.PERSONAL_4.withdraw(low, 0, 1))
    assertNull(StashTab.PERSONAL_4.deposit(low.copy(bag = listOf(gen.roll(5))), low.bag.firstOrNull()?.id ?: 0L))
  }

  /** What v0.75 wrote, line for line: a hero with no `stash:` lines and the account's `shared_stash`. */
  @Test
  fun aV075StoreLoadsWithNothingLost() {
    val zeros = List(24) { 0 }.joinToString(",")
    val ring = { n: Int -> "item=stash;$n;RING;MAGIC;4;Band $n;$zeros;;Gold Signet;0;10" }
    val stashText = "stash1\n" + (1..20).joinToString("") { ring(it) + "\n" }
    val heroText = "v1\nname=Old Tom\nclass=PALADIN\nlevel=45\nquest4=COMPLETE,16,true\nact2=true,true,COMPLETE,3,COMPLETE,3,true,COMPLETE,7,COMPLETE,3,true,true,true,COMPLETE,7\n" +
      "nextItemId=90\nitem=bag;7;RING;MAGIC;4;In the bag;$zeros;;Gold Signet;0;10\n"
    val store = mapOf("slots_migrated" to "1", "hero_slot_2" to heroText, "shared_stash" to stashText)
    assertTrue("nothing to rewrite", SaveSlots.migrationEdits(store).isEmpty())
    val stash = SaveSlots.stash(store)
    assertEquals((1..20).map { "Band $it" }, stash.items.map { it.name })
    assertEquals("written back byte for byte", stashText, SaveCodec.encodeStash(stash))
    val h = SaveSlots.slots(store)[1]!!
    assertEquals(listOf("In the bag"), h.bag.map { it.name })
    assertTrue(h.stash.isEmpty())
    assertEquals(listOf(1, 2, 3), open(h))
  }

  @Test
  fun theSharedTabIsEveryHerosAndTheOthersOnesOwn() {
    val a = GameEngine(hero("Tom", items = 3), seed = 1)
    val (own, shared) = a.hero.bag
    assertTrue(a.deposit(own, StashTab.PERSONAL_1))
    assertFalse("only the hero changed", a.stashDirty)
    assertTrue(a.dirty)
    assertTrue(a.deposit(shared, StashTab.SHARED))
    assertTrue(a.stashDirty)
    assertFalse(a.deposit(a.hero.bag[0], StashTab.PERSONAL_2))
    assertEquals(1, a.hero.bag.size)

    val store = mapOf("hero_slot_1" to SaveCodec.encode(a.saveState()), "hero_slot_2" to SaveCodec.encode(hero("Nell")), "shared_stash" to SaveCodec.encodeStash(a.stash))
    val b = GameEngine(SaveSlots.slots(store)[1]!!, seed = 2, initialStash = SaveSlots.stash(store))
    assertTrue(StashTab.PERSONAL_1.items(b.hero).isEmpty())
    assertEquals(shared.name, b.withdraw(0, StashTab.SHARED)!!.name)
    assertNull(b.withdraw(0, StashTab.PERSONAL_1))
    assertEquals(SharedStash(), b.stash)

    val again = GameEngine(SaveSlots.slots(store)[0]!!, seed = 3)
    val back = again.withdraw(0, StashTab.PERSONAL_1)!!
    assertEquals(own.copy(id = back.id), back)
    assertEquals("ids stay apart", again.hero.bag.size, again.hero.bag.map { it.id }.toSet().size)
  }
}
