package com.example.froddom.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

/**
 * The Android [SaveStore]: one Preferences DataStore. The file name is unchanged from the single-hero version, so an
 * existing install's save is found and moved into Slot 1 the first time [HeroRepository.load] runs.
 */
class DataStoreSaveStore(private val store: DataStore<Preferences>) : SaveStore {

  override suspend fun readAll(): Map<String, String> = store.data.first().strings()

  override suspend fun update(transform: (Map<String, String>) -> Map<String, String?>) {
    store.edit { prefs ->
      transform(prefs.strings()).forEach { (k, v) ->
        val key = stringPreferencesKey(k)
        if (v == null) prefs.remove(key) else prefs[key] = v
      }
    }
  }

  private fun Preferences.strings(): Map<String, String> =
    asMap().entries.mapNotNull { (k, v) -> (v as? String)?.let { k.name to it } }.toMap()

  companion object {
    @Volatile private var instance: HeroRepository? = null

    /** The process-wide repository over the `froddom_hero` DataStore. */
    fun repository(context: Context): HeroRepository =
      instance ?: synchronized(this) {
        instance ?: HeroRepository(store(context)).also { instance = it }
      }

    /** Session 62: the store itself, for the title screen's Export / Import Saves. */
    fun store(context: Context): SaveStore = DataStoreSaveStore(context.applicationContext.heroStore)
  }
}

private val Context.heroStore: DataStore<Preferences> by preferencesDataStore(name = "froddom_hero")
