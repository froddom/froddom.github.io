package com.example.froddom.domain

import kotlin.math.roundToInt

/** Session 104: which way up the game is held. [AUTO] follows the device (Android's own auto-rotate lock included), the others hold it whatever that says. Saved by name: append, never rename. */
enum class ScreenOrientation(val label: String) { AUTO("Auto"), LANDSCAPE("Landscape"), PORTRAIT("Portrait") }

/**
 * Session 112: how finely a browser paints the game (Android always paints at the screen's own fineness). [AUTO]: a phone's screen at no more than 1.75 pixels to a CSS pixel, a computer's as it is; [HIGH]: every
 * screen as it is; [PERFORMANCE]: at no more than 1.25. The rates themselves are in `index.html`, which needs them before the game starts (so a change waits for the next page load). Saved by name: append, never rename.
 */
enum class GraphicsQuality(val label: String) { AUTO("Auto"), HIGH("High"), PERFORMANCE("Performance") }

/**
 * Session 32: the player's own switches, shared by every hero (they belong to the device, not to a save slot, so Export Saves
 * leaves them out). Stored under [KEY] in the save store as `sfx:on,shake:off,vol:80` (plus `map:off` while the corner
 * minimap is folded away, and `focus:on`, `turn:portrait` and `gfx:high` once asked for); a switch that is missing or unreadable is ON (that last one off), a volume [DEFAULT_VOLUME].
 */
data class GameSettings(
  /** Sound effects, and on phones the haptic taps that go with them. */
  val sound: Boolean = true,
  /** The camera's small kicks on crits, boss slams and level-ups. */
  val screenShake: Boolean = true,
  /** Session 33: how loud the sound effects are, 0..1. Set it through [withVolume]; muting leaves it alone. */
  val soundVolume: Float = DEFAULT_VOLUME,
  /** Session 36: the corner minimap is open; folded away, only its "Map" button is left. */
  val minimap: Boolean = true,
  /** Session 101: pause whenever something else takes the focus (a screen recorder's bar, the notification shade, a click outside the browser's page) though the game can still be seen. Off unless asked for. */
  val pauseOnFocusLoss: Boolean = false,
  /** Session 104: Auto, Landscape or Portrait. */
  val orientation: ScreenOrientation = ScreenOrientation.AUTO,
  /** Session 112: Auto, High or Performance; only a browser offers it. */
  val graphics: GraphicsQuality = GraphicsQuality.AUTO,
) {
  /** [soundVolume] in whole percent, as shown and stored. */
  val volumePercent: Int get() = (clampVolume(soundVolume) * 100f).roundToInt()
  /** What playback is scaled by: nothing at all while muted. */
  val effectiveGain: Float get() = if (sound) clampVolume(soundVolume) else 0f
  /** Can anything be heard? */
  val audible: Boolean get() = effectiveGain > 0f

  /** These settings at volume [v], clamped to 0..1 and rounded to a whole percent. */
  fun withVolume(v: Float): GameSettings = copy(soundVolume = (clampVolume(v) * 100f).roundToInt() / 100f)

  /** The HUD's speaker button: mutes, or brings back the volume that was set (the default if that was zero). */
  fun toggleMute(): GameSettings = if (audible) copy(sound = false) else copy(sound = true, soundVolume = if (volumePercent > 0) soundVolume else DEFAULT_VOLUME)

  /** Session 36: the minimap's corner button: folds it away, or brings it back. */
  fun toggleMinimap(): GameSettings = copy(minimap = !minimap)

  fun encode(): String = "sfx:${word(sound)},shake:${word(screenShake)},vol:$volumePercent" + (if (minimap) "" else ",map:off") + (if (pauseOnFocusLoss) ",focus:on" else "") +
    (if (orientation != ScreenOrientation.AUTO) ",turn:${orientation.name.lowercase()}" else "") + if (graphics != GraphicsQuality.AUTO) ",gfx:${graphics.name.lowercase()}" else ""

  companion object {
    const val KEY = "settings"
    const val DEFAULT_VOLUME = 0.8f

    /** [v] within 0..1 (the default if it isn't a number). */
    fun clampVolume(v: Float): Float = if (v.isNaN()) DEFAULT_VOLUME else v.coerceIn(0f, 1f)

    private fun word(on: Boolean) = if (on) "on" else "off"

    fun decode(text: String?): GameSettings {
      val parts = text.orEmpty().split(',').mapNotNull { p -> p.split(':').takeIf { it.size == 2 }?.let { it[0].trim() to it[1].trim() } }.toMap()
      return GameSettings(sound = parts["sfx"] != "off", screenShake = parts["shake"] != "off", minimap = parts["map"] != "off", pauseOnFocusLoss = parts["focus"] == "on",
        orientation = ScreenOrientation.entries.firstOrNull { it.name.equals(parts["turn"], ignoreCase = true) } ?: ScreenOrientation.AUTO,
        graphics = GraphicsQuality.entries.firstOrNull { it.name.equals(parts["gfx"], ignoreCase = true) } ?: GraphicsQuality.AUTO)
        .withVolume(parts["vol"]?.toIntOrNull()?.let { it / 100f } ?: DEFAULT_VOLUME)
    }
  }
}
