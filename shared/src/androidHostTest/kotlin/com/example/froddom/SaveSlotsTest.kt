package com.example.froddom

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.froddom.data.DataStoreSaveStore
import com.example.froddom.data.HeroRepository
import com.example.froddom.domain.AbbeyQuestState
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SaveSlots
import com.example.froddom.domain.SharedStash
import java.io.File
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SaveSlotsTest {

  /** A real save written by the Session 1 build (single slot, no shards / quest2 keys). */
  private val legacySave = """
    v1
    name=Barnaby
    class=PALADIN
    level=10
    xp=120
    gold=527
    passives=v1,v2,v3,s1
    flask=3,0
    quest=COMPLETE,10,true
    nextItemId=33
    item=worn;13;CHEST;NORMAL;4;Quilted Gambeson;9,0,16,0,0,0,0,0,0,0,0;
    item=worn;26;AMULET;RARE;6;Dusk Song;0,0,0,0,0,5,0,0,0,0,0;ARMOUR:18,FLAT_DAMAGE:8,MOVE_SPEED:6,ATTACK_SPEED:9
    item=bag;30;RING;MAGIC;5;Hale Copper Band;10,0,0,0,0,0,0,0,0,0,0;MAX_HP:28
  """.trimIndent()

  @Test fun legacySaveStillDecodesWithSessionTwoDefaults() {
    val hero = SaveCodec.decode(legacySave)!!
    assertEquals("Barnaby", hero.profile.name)
    assertEquals(10, hero.level)
    assertEquals(527, hero.gold)
    assertEquals(setOf("v1", "v2", "v3", "s1"), hero.passives)
    assertEquals(2, hero.equipment.items.size)
    assertEquals(1, hero.bag.size)
    assertEquals(0, hero.forgeShards)
    assertEquals(AbbeyQuestState(), hero.abbeyQuest)
  }

  @Test fun legacySaveMigratesIntoSlotOneExactlyOnce() {
    val store = mapOf(SaveSlots.LEGACY_SAVE_KEY to legacySave, "hero_name" to "Barnaby")
    val edits = SaveSlots.migrationEdits(store)
    assertEquals(legacySave, edits[SaveSlots.slotKey(0)])
    assertNull(edits[SaveSlots.slotKey(1)])
    val after = store + edits
    assertEquals("Barnaby", SaveSlots.slots(after)[0]!!.profile.name)
    assertEquals(List(SaveSlots.COUNT - 1) { null }, SaveSlots.slots(after).drop(1))
    assertTrue("second run is a no-op", SaveSlots.migrationEdits(after).isEmpty())
    // Deleting slot 1 later must not resurrect the legacy hero.
    assertTrue(SaveSlots.migrationEdits(after - SaveSlots.slotKey(0)).isEmpty())
  }

  @Test fun migrationNeverOverwritesAnOccupiedSlot() {
    val other = SaveCodec.encode(HeroState(HeroProfile.create("Pip", HeroClass.WARLOCK)))
    val edits = SaveSlots.migrationEdits(mapOf(SaveSlots.LEGACY_SAVE_KEY to legacySave, SaveSlots.slotKey(0) to other))
    assertNull(edits[SaveSlots.slotKey(0)])
    assertEquals(legacySave, edits[SaveSlots.slotKey(1)])
  }

  @Test fun freshInstallAndCorruptLegacyOnlyMarkMigrated() {
    assertEquals(mapOf(SaveSlots.MIGRATED_KEY to "1"), SaveSlots.migrationEdits(emptyMap()))
    assertEquals(mapOf(SaveSlots.MIGRATED_KEY to "1"), SaveSlots.migrationEdits(mapOf(SaveSlots.LEGACY_SAVE_KEY to "garbage")))
    assertEquals(List(SaveSlots.COUNT) { null }, SaveSlots.slots(emptyMap()))
  }

  @Test fun sessionTwoFieldsRoundTrip() {
    val gen = LootGenerator(Random(3))
    val hero = HeroState(HeroProfile.create("", HeroClass.TEDDY_GUARDIAN), level = 9, bag = List(3) { gen.roll(9) })
      .allocate("g1")!!.allocate("g2")!!
      .copy(forgeShards = 41, abbeyQuest = AbbeyQuestState().accept().onCryptKill().onCryptKill(), nextItemId = gen.nextId)
    assertEquals(hero, SaveCodec.decode(SaveCodec.encode(hero)))
  }

  @Test fun stashRoundTripsAndToleratesJunk() {
    val gen = LootGenerator(Random(8))
    val stash = SharedStash(List(5) { gen.roll(6) })
    assertEquals(stash, SaveCodec.decodeStash(SaveCodec.encodeStash(stash)))
    assertEquals(SharedStash(), SaveCodec.decodeStash(null))
    assertEquals(SharedStash(), SaveCodec.decodeStash("not a stash"))
    val oneBadLine = SaveCodec.encodeStash(stash) + "item=stash;broken\n"
    assertEquals(stash, SaveCodec.decodeStash(oneBadLine))
  }

  // ---- The real DataStore-backed repository, on a temp file ----

  @get:Rule val tmp = TemporaryFolder()
  private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

  @After fun tearDown() = scope.cancel()

  private fun store(file: File) = PreferenceDataStoreFactory.create(scope = scope, produceFile = { file })

  @Test fun repositoryMigratesLegacyAndKeepsSlotsIsolated() = runBlocking {
    val file = File(tmp.root, "froddom_hero.preferences_pb")
    val ds = store(file)
    // What a Session 1 install has on disk.
    ds.edit {
      it[stringPreferencesKey("hero_name")] = "Barnaby"
      it[stringPreferencesKey("hero_class")] = "PALADIN"
      it[stringPreferencesKey(SaveSlots.LEGACY_SAVE_KEY)] = legacySave
    }
    val repo = HeroRepository(DataStoreSaveStore(ds))
    val first = repo.load()
    assertEquals("Barnaby", first.slots[0]!!.profile.name)
    assertEquals(10, first.slots[0]!!.level)
    assertNull(first.slots[1])
    assertNull(first.slots[2])

    // A new teddy in slot 2 doesn't disturb Barnaby; deleting slot 3 (empty) is harmless.
    val bear = HeroState(HeroProfile.create("", HeroClass.TEDDY_GUARDIAN))
    repo.saveSlot(1, bear)
    repo.deleteSlot(2)
    val gen = LootGenerator(Random(1))
    val levelled = first.slots[0]!!.copy(gold = 9999)
    val stash = SharedStash(listOf(gen.roll(5)))
    repo.saveSlot(0, levelled, stash)

    val second = repo.load()
    assertEquals(9999, second.slots[0]!!.gold)
    assertEquals("Bearium", second.slots[1]!!.profile.name)
    assertNull(second.slots[2])
    assertEquals(stash, second.stash)

    // Deleting Barnaby's slot sticks: the legacy key is not migrated again.
    repo.deleteSlot(0)
    val third = repo.load()
    assertNull(third.slots[0])
    assertNotNull(third.slots[1])
    assertEquals(QuestStage.NOT_STARTED, third.slots[1]!!.quest.stage)
  }
}
