package com.example.froddom.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SaveSlots
import com.example.froddom.domain.SharedStash
import kotlinx.coroutines.flow.first

/** Everything on the title screen: the six save slots and the shared stash chest. */
data class SaveSnapshot(val slots: List<HeroState?>, val stash: SharedStash)

/**
 * Six independent hero save slots (Session 6; slots 1–3 keep their keys) plus the [SharedStash], all as [SaveCodec] strings in one
 * Preferences DataStore. Key layout and the one-time legacy migration live in [SaveSlots].
 * The DataStore file name is unchanged from the single-hero version, so an existing install's save
 * is found and moved into Slot 1 the first time [load] runs.
 */
class HeroRepository(private val store: DataStore<Preferences>) {

  /** Runs the legacy → slot migration (once, atomically), then reads every slot and the stash. */
  suspend fun load(): SaveSnapshot {
    store.edit { prefs ->
      val edits = SaveSlots.migrationEdits(prefs.strings())
      edits.forEach { (k, v) -> prefs[stringPreferencesKey(k)] = v }
    }
    val map = store.data.first().strings()
    return SaveSnapshot(SaveSlots.slots(map), SaveSlots.stash(map))
  }

  /** Saves [hero] into [slot], and the stash with it when given (one atomic write). */
  suspend fun saveSlot(slot: Int, hero: HeroState, stash: SharedStash? = null) {
    store.edit {
      it[stringPreferencesKey(SaveSlots.slotKey(slot))] = SaveCodec.encode(hero)
      if (stash != null) it[STASH] = SaveCodec.encodeStash(stash)
    }
  }

  suspend fun deleteSlot(slot: Int) {
    store.edit { it.remove(stringPreferencesKey(SaveSlots.slotKey(slot))) }
  }

  private fun Preferences.strings(): Map<String, String> =
    asMap().entries.mapNotNull { (k, v) -> (v as? String)?.let { k.name to it } }.toMap()

  companion object {
    private val STASH = stringPreferencesKey(SaveSlots.STASH_KEY)

    @Volatile private var instance: HeroRepository? = null

    fun get(context: Context): HeroRepository =
      instance ?: synchronized(this) { instance ?: HeroRepository(context.applicationContext.heroStore).also { instance = it } }
  }
}

private val Context.heroStore: DataStore<Preferences> by preferencesDataStore(name = "froddom_hero")
