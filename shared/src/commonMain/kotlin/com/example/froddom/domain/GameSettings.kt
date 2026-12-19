package com.example.froddom.domain

/**
 * Session 32: the player's own switches, shared by every hero (they belong to the device, not to a save slot, so Export Saves
 * leaves them out). Stored under [KEY] in the save store as `sfx:on,shake:off`; anything missing or unreadable is ON.
 */
data class GameSettings(
  /** Sound effects, and on phones the haptic taps that go with them. */
  val sound: Boolean = true,
  /** The camera's small kicks on crits, boss slams and level-ups. */
  val screenShake: Boolean = true,
) {
  fun encode(): String = "sfx:${word(sound)},shake:${word(screenShake)}"

  companion object {
    const val KEY = "settings"

    private fun word(on: Boolean) = if (on) "on" else "off"

    fun decode(text: String?): GameSettings {
      val parts = text.orEmpty().split(',').mapNotNull { p -> p.split(':').takeIf { it.size == 2 }?.let { it[0].trim() to it[1].trim() } }.toMap()
      return GameSettings(sound = parts["sfx"] != "off", screenShake = parts["shake"] != "off")
    }
  }
}
