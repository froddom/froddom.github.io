package com.example.froddom.ui

import com.example.froddom.domain.GraphicsQuality
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap

/**
 * Session 24: the few things that differ between the Android app and the browser (Kotlin/Wasm) edition. Each entry point
 * provides one through [LocalPlatform]; every screen, the world renderer and the rules are otherwise the same code.
 */
class PlatformHost(
  /** Android: finishes the Activity (the title header's 🚪 Exit). Null hides the button (a browser tab cannot close itself). */
  val exitApp: (() -> Unit)? = null,
  /** The title screen's Export Saves / Import Saves buttons (Session 62: on Android too). */
  val saveTransfer: SaveTransfer? = null,
  /**
   * Session 45, web: a real DOM `<input>` laid over the hero-name field. Compose draws into a `<canvas>`, and a phone browser only
   * opens its on-screen keyboard for a focused native text field that the player tapped directly. Null on Android.
   */
  val nativeTextInput: NativeTextInput? = null,
  /** Session 112, web: the pause menu offers Graphics Quality. Null on Android. */
  val graphics: GraphicsSwitch? = null,
)

/**
 * Session 112: a browser's canvas keeps the fineness it started with: whether a quality [waits] for the page to be loaded again, and what does that. Session 114: whether it is a [touch] screen, and the
 * milliseconds all the page's scripts took over the last animation frame ([frameWork], counted only after [watch] was told to).
 */
class GraphicsSwitch(val waits: (GraphicsQuality) -> Boolean, val reload: () -> Unit, val touch: Boolean = false, val watch: (Boolean) -> Unit = {}, val frameWork: () -> Float = { 0f },
  /** Canvas pixels to a CSS pixel; LocalDensity is larger on a computer, where the whole interface is scaled up (`WebFonts`). */
  val pixelRatio: () -> Float = { 1f })

/**
 * Session 45: a platform text field standing over a Compose one (the web's DOM `<input>`). Coordinates are the Compose field's bounds in
 * root pixels; the platform maps them onto the page.
 */
interface NativeTextInput {
  /** Shows the field. [onChange] gets every edit, [onDone] the Enter / Done key. */
  fun open(placeholder: String, maxLength: Int, onChange: (String) -> Unit, onDone: () -> Unit)
  /** Moves it over the Compose field's bounds (root px). */
  fun place(x: Float, y: Float, width: Float, height: Float)
  /** Shows [text] (only when it differs, so the caret stays put while typing). */
  fun setText(text: String)
  fun setPlaceholder(text: String)
  fun close()
}

/** Session 24: backing up and restoring every save slot and the Shared Stash as one `.json` file ([com.example.froddom.data.SaveFile]). */
interface SaveTransfer {
  /** Writes `froddom-saves-<date>.json`: a download on the web, the system's "save as" picker on Android. */
  fun exportSaves(onResult: (ok: Boolean, message: String) -> Unit)

  /** Opens a file picker; [onResult] gets (true, message) once the saves were replaced, else (false, reason). */
  fun importSaves(onResult: (ok: Boolean, message: String) -> Unit)
}

val LocalPlatform = staticCompositionLocalOf { PlatformHost() }

/** The system back gesture / button (Android). The browser edition maps Esc to the same `GameViewModel.onBack` instead. */
@Composable
expect fun PlatformBackHandler(enabled: Boolean = true, onBack: () -> Unit)

/** Session 86: this picture is finished and never painted on again, so the graphics card may keep its copy instead of being handed it anew each frame. */
internal expect fun ImageBitmap.settle()
