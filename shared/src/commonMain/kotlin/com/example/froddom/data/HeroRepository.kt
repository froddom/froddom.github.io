package com.example.froddom.data

import com.example.froddom.domain.Deeds
import com.example.froddom.domain.GameSettings
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SaveSlots
import com.example.froddom.domain.SeenGuides
import com.example.froddom.domain.SharedStash
import com.example.froddom.domain.TownHint

/** Everything on the title screen: the six save slots and the shared stash chest. */
data class SaveSnapshot(
  val slots: List<HeroState?>, val stash: SharedStash, val settings: GameSettings = GameSettings(), val guides: SeenGuides = SeenGuides(),
  /** Session 107: the [TownHint]s this account has seen. */
  val seenTownHints: Set<String> = emptySet(),
  /** Session 115: the account's deeds, those its heroes' saves prove among them. */
  val deeds: Deeds = Deeds(),
)

/**
 * Session 24: the platform's string key-value store behind [HeroRepository]. Android keeps the Preferences DataStore
 * `froddom_hero` (`DataStoreSaveStore`); the browser keeps the very same keys and [SaveCodec] strings in `localStorage`
 * (`LocalStorageSaveStore`), so a save moves between the two editions unchanged.
 */
interface SaveStore {
  suspend fun readAll(): Map<String, String>

  /**
   * One atomic read-modify-write: [transform] sees the current entries and returns the changes, each key mapped to its
   * new value or to null to remove it.
   */
  suspend fun update(transform: (Map<String, String>) -> Map<String, String?>)

  suspend fun write(changes: Map<String, String?>) = update { changes }
}

/**
 * Six independent hero save slots (Session 6; slots 1–3 keep their keys) plus the [SharedStash], all as [SaveCodec] strings
 * in one [SaveStore]. Key layout and the one-time legacy migration live in [SaveSlots].
 */
class HeroRepository(private val store: SaveStore) {

  /** Runs the legacy → slot migration (once, atomically) and gathers from the heroes which guides have been seen, then reads every slot and the stash. */
  suspend fun load(): SaveSnapshot {
    store.update { old -> SaveSlots.migrationEdits(old).let { it + SeenGuides.edits(old + it) } }
    val map = store.readAll()
    val slots = SaveSlots.slots(map)
    return SaveSnapshot(slots, SaveSlots.stash(map), GameSettings.decode(map[GameSettings.KEY]), SeenGuides.of(map), TownHint.decode(map[TownHint.KEY]),
      slots.filterNotNull().fold(Deeds.decode(map[Deeds.KEY])) { d, h -> d + Deeds.of(h) })
  }

  /** Saves [hero] into [slot], and the stash with it when given (one atomic write). */
  suspend fun saveSlot(slot: Int, hero: HeroState, stash: SharedStash? = null) {
    val changes = mutableMapOf<String, String?>(SaveSlots.slotKey(slot) to SaveCodec.encode(hero))
    if (stash != null) changes[SaveSlots.STASH_KEY] = SaveCodec.encodeStash(stash)
    store.write(changes)
  }

  /** Session 32: the Sound and Screen Shake switches and the Sound Volume. */
  suspend fun saveSettings(settings: GameSettings) {
    store.write(mapOf(GameSettings.KEY to settings.encode()))
  }

  /** Session 105: adds [seen] to the guides the account has been shown. */
  suspend fun saveGuides(seen: SeenGuides) {
    store.update { mapOf(SeenGuides.KEY to (SeenGuides.decode(it[SeenGuides.KEY]) + seen).encode()) }
  }

  /** Session 107: exactly these town hints have been seen (none: they were reset). */
  suspend fun saveTownHints(seen: Set<String>) {
    store.write(mapOf(TownHint.KEY to TownHint.encode(seen).ifEmpty { null }))
  }

  /** Session 115: adds [deeds] to the account's. */
  suspend fun saveDeeds(deeds: Deeds) {
    store.update { mapOf(Deeds.KEY to (Deeds.decode(it[Deeds.KEY]) + deeds).encode()) }
  }

  suspend fun deleteSlot(slot: Int) {
    store.write(mapOf(SaveSlots.slotKey(slot) to null))
  }
}
