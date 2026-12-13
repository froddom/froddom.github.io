package com.example.froddom.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.SaveCodec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * The hero's chosen name and class plus the full save (via [SaveCodec]) in Preferences DataStore.
 * Name and class are also stored as their own keys so the title screen can show them cheaply.
 */
class HeroRepository(private val store: DataStore<Preferences>) {

  val savedHero: Flow<HeroState?> = store.data.map { SaveCodec.decode(it[SAVE]) }

  suspend fun load(): HeroState? = savedHero.first()

  suspend fun save(hero: HeroState) {
    store.edit {
      it[HERO_NAME] = hero.profile.name
      it[HERO_CLASS] = hero.heroClass.name
      it[SAVE] = SaveCodec.encode(hero)
    }
  }

  /** Last class picked on the creation screen (pre-selects it next time). */
  val lastClass: Flow<HeroClass?> = store.data.map { HeroClass.fromId(it[HERO_CLASS]) }

  companion object {
    private val HERO_NAME = stringPreferencesKey("hero_name")
    private val HERO_CLASS = stringPreferencesKey("hero_class")
    private val SAVE = stringPreferencesKey("hero_save_v1")

    @Volatile private var instance: HeroRepository? = null

    fun get(context: Context): HeroRepository =
      instance ?: synchronized(this) { instance ?: HeroRepository(context.applicationContext.heroStore).also { instance = it } }
  }
}

private val Context.heroStore: DataStore<Preferences> by preferencesDataStore(name = "froddom_hero")
