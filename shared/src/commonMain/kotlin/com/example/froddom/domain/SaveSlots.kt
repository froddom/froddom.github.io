package com.example.froddom.domain

import kotlin.random.Random

/**
 * Key layout of the save store (one Preferences DataStore of strings) and the one-time migration
 * from the original single-hero save. Pure, so the migration is unit-tested without Android.
 *
 * - `hero_slot_1` .. `hero_slot_6`: one [SaveCodec] hero per slot (absent = empty slot). Session 6 added
 *   slots 4–6; slots 1–3 keep their keys, so existing heroes are untouched.
 * - `shared_stash`: the [SharedStash] chest, shared by all slots.
 * - `guides_seen`: the [SeenGuides], shared by all slots as well (Session 105).
 * - `town_hints_seen`: the names of the [TownHint]s seen, shared by all slots too, and part of a backup (Session 107).
 * - `account_deeds`: the [Deeds] behind the achievements, shared by all slots and part of a backup as well (Session 115).
 * - `slots_migrated`: set once the legacy save has been looked at, so it is migrated exactly once.
 * - `hero_save_v1` (legacy): left untouched as a backup; never written again.
 */
object SaveSlots {
  const val COUNT = 6
  const val LEGACY_SAVE_KEY = "hero_save_v1"
  const val STASH_KEY = "shared_stash"
  const val MIGRATED_KEY = "slots_migrated"

  /** Session 62: a fresh [HeroState.saveId]: twelve hex digits. */
  fun newId(random: Random = Random.Default): String = List(ID_LENGTH) { "0123456789abcdef"[random.nextInt(16)] }.joinToString("")
  private const val ID_LENGTH = 12

  fun slotKey(slot: Int): String {
    require(slot in 0 until COUNT) { "No save slot $slot" }
    return "hero_slot_${slot + 1}"
  }

  /**
   * The writes needed to bring [store] (key → string value) up to the slot layout. Empty when
   * already migrated. A legacy hero is copied verbatim into Slot 1 unless Slot 1 is already taken,
   * in which case it goes into the first empty slot. A corrupt legacy save is left alone.
   */
  fun migrationEdits(store: Map<String, String>): Map<String, String> {
    if (store[MIGRATED_KEY] != null) return emptyMap()
    val edits = mutableMapOf(MIGRATED_KEY to "1")
    val legacy = store[LEGACY_SAVE_KEY]
    if (legacy != null && SaveCodec.decode(legacy) != null) {
      val target = (0 until COUNT).firstOrNull { store[slotKey(it)] == null }
      if (target != null) edits[slotKey(target)] = legacy
    }
    return edits
  }

  /** Decodes every slot (null for empty or unreadable) from [store]. */
  fun slots(store: Map<String, String>): List<HeroState?> = List(COUNT) { SaveCodec.decode(store[slotKey(it)]) }

  fun stash(store: Map<String, String>): SharedStash = SaveCodec.decodeStash(store[STASH_KEY])
}
