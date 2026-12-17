package com.example.froddom.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Session 24: the few things that differ between the Android app and the browser (Kotlin/Wasm) edition. Each entry point
 * provides one through [LocalPlatform]; every screen, the world renderer and the rules are otherwise the same code.
 */
class PlatformHost(
  /** Android: finishes the Activity (the title header's 🚪 Exit). Null hides the button (a browser tab cannot close itself). */
  val exitApp: (() -> Unit)? = null,
  /** Web: the title screen's Export Saves / Import Saves buttons. Null on Android. */
  val saveTransfer: SaveTransfer? = null,
)

/** Session 24: backing up and restoring every save slot and the Shared Stash as one `.json` file (web). */
interface SaveTransfer {
  /** Downloads `froddom-saves-<date>.json`. */
  fun exportSaves()

  /** Opens a file picker; [onResult] gets (true, message) once the saves were replaced, else (false, reason). */
  fun importSaves(onResult: (ok: Boolean, message: String) -> Unit)
}

val LocalPlatform = staticCompositionLocalOf { PlatformHost() }

/** The system back gesture / button (Android). The browser edition maps Esc to the same `GameViewModel.onBack` instead. */
@Composable
expect fun PlatformBackHandler(enabled: Boolean = true, onBack: () -> Unit)
