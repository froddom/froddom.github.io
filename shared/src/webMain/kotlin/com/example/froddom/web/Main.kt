package com.example.froddom.web

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import com.example.froddom.audio.PlatformSoundOutput
import com.example.froddom.audio.SoundEngine
import com.example.froddom.data.HeroRepository
import com.example.froddom.ui.FroddomApp
import com.example.froddom.ui.GameKey
import com.example.froddom.ui.GameViewModel
import com.example.froddom.ui.GraphicsSwitch
import com.example.froddom.ui.LocalPlatform
import com.example.froddom.ui.PlatformHost
import com.example.froddom.ui.Screen
import com.example.froddom.ui.theme.FroddomTheme
import kotlinx.browser.document

/**
 * Session 24: the browser edition. The same [FroddomApp] as Android (every screen, the world renderer, the rules), with
 * (Session 28: compiled twice from `webMain`, as Kotlin/Wasm and as the plain-JavaScript fallback; index.html picks one) and
 * saves in localStorage, Export / Import Saves on the title, desktop keyboard + mouse, and touch controls on touch screens.
 */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
  val store = LocalStorageSaveStore()
  lateinit var vm: GameViewModel
  // Session 32: the audio device is opened by the first click, tap or key, and never while the game is muted.
  vm = GameViewModel(HeroRepository(store), SoundEngine(PlatformSoundOutput { vm.settings.sound }))
  val platform = PlatformHost(saveTransfer = WebSaveTransfer(store), nativeTextInput = WebNameInput(), graphics = GraphicsSwitch(waits = { graphicsWait(it.name.lowercase()) }, reload = { vm.pause(); reloadPage() }, touch = touchScreen(), watch = ::watchFrames, frameWork = ::frameWork, pixelRatio = ::pixelRatio))

  listenPointerKind { desktop -> if (vm.desktopControls != desktop) vm.desktopControls = desktop }
  listenGamepads(vm::onPad) // Session 109
  listenKeys { code, down, repeat ->
    val key = keyFor(code)
    val inGame = vm.state.value.screen == Screen.GAME
    if (key == null || (!inGame && down)) return@listenKeys false
    vm.onKey(key, down, repeat)
    inGame
  }
  listenPageLifecycle(
    onHidden = {
      vm.releaseAllInput()
      if (vm.state.value.screen == Screen.GAME) vm.pause() // pauses and saves, like Android's onStop
    },
    onBlur = vm::focusLost, // Session 101: the page can still be seen, so it pauses only if asked to in the settings,
  )

  // Compose owns #froddom only: the loading screen, rotate hint and "unsupported browser" note stay plain HTML.
  ComposeViewport(document.getElementById("froddom") ?: document.body!!) {
    CompositionLocalProvider(LocalPlatform provides platform) {
      WebFonts {
        FroddomTheme { FroddomApp(vm) }
        LaunchedEffect(vm.settings.orientation) { holdOrientation(vm.settings.orientation.name.lowercase()) } // Session 104
        LaunchedEffect(vm.settings.graphics, vm.settingsLoaded) { if (vm.settingsLoaded) keepGraphics(vm.settings.graphics.name.lowercase()) } // Session 112
        // Session 28: the loading screen only goes once a real frame (fonts loaded, title drawn) has been presented.
        LaunchedEffect(Unit) {
          repeat(3) { withFrameNanos { } }
          bootReady()
        }
      }
    }
  }
  installDebugHook(vm)
}

/** `KeyboardEvent.code` → game action (layout-independent: WASD stays put on AZERTY via physical positions). */
internal fun keyFor(code: String): GameKey? = when (code) {
  "KeyW", "ArrowUp" -> GameKey.UP
  "KeyS", "ArrowDown" -> GameKey.DOWN
  "KeyA", "ArrowLeft" -> GameKey.LEFT
  "KeyD", "ArrowRight" -> GameKey.RIGHT
  "Space", "Digit1", "Numpad1" -> GameKey.ATTACK
  "Digit2", "Numpad2" -> GameKey.SKILL_1
  "Digit3", "Numpad3" -> GameKey.SKILL_2
  "Digit4", "Numpad4" -> GameKey.DASH
  "KeyE" -> GameKey.INTERACT
  "KeyF" -> GameKey.LOOT
  "KeyQ" -> GameKey.FLASK
  "KeyT" -> GameKey.PORTAL
  "KeyI", "KeyB" -> GameKey.PACK
  "KeyC" -> GameKey.HERO_SHEET
  "KeyK", "KeyP" -> GameKey.PASSIVES
  "KeyL" -> GameKey.QUESTS
  "KeyJ" -> GameKey.CHRONICLE
  "KeyN" -> GameKey.BESTIARY
  "KeyM" -> GameKey.MAP
  "Tab" -> GameKey.CYCLE_LOOT // Session 111: the map's where there is nothing to choose
  "Escape" -> GameKey.ESCAPE
  else -> null
}

/**
 * Key events, captured on the window. [onKey] returns true to preventDefault (game keys while playing, so Space never
 * scrolls) and to keep the event from Compose: a button clicked earlier keeps the focus, and Space (the basic attack) would
 * press it again (Session 30: it opened the Pack). Typing into a text field (the hero name) never reaches the game.
 */
private fun listenKeys(onKey: (code: String, down: Boolean, repeat: Boolean) -> Boolean): Unit = js(
  """{
    const typing = (t) => t && (t.isContentEditable || t.tagName === 'INPUT' || t.tagName === 'TEXTAREA');
    const handler = (down) => (e) => {
      if (down && typing(e.target)) return;
      if (e.ctrlKey || e.metaKey || e.altKey) return;
      if (onKey(e.code, down, e.repeat)) { e.preventDefault(); e.stopPropagation(); }
    };
    window.addEventListener('keydown', handler(true), true);
    window.addEventListener('keyup', handler(false), true);
  }""",
)

/**
 * Touch screens keep the floating thumbstick and round skill buttons; a mouse (fine pointer) gets the compact hotkey bar
 * and click-to-move. Starts from `(pointer: coarse)` and follows whatever the player last used.
 */
private fun listenPointerKind(onDesktop: (Boolean) -> Unit): Unit = js(
  """{
    const coarse = window.matchMedia && window.matchMedia('(pointer: coarse)').matches;
    onDesktop(!coarse);
    window.addEventListener('pointerdown', (e) => onDesktop(e.pointerType === 'mouse'), true);
    window.addEventListener('touchstart', () => onDesktop(false), { capture: true, passive: true });
    window.addEventListener('keydown', (e) => { if (!e.repeat && e.code !== 'Escape') onDesktop(true); }, true);
  }""",
)

private fun listenPageLifecycle(onHidden: () -> Unit, onBlur: () -> Unit): Unit = js(
  """{
    document.addEventListener('visibilitychange', () => { if (document.visibilityState === 'hidden') onHidden(); });
    window.addEventListener('pagehide', () => onHidden());
    window.addEventListener('blur', () => onBlur());
  }""",
)

/**
 * Session 104: "auto", "landscape" or "portrait". Browsers only hold the screen for a page in full screen or an installed one, and most desktops never do, so a refusal is no error. On a wide window
 * index.html stands the game in an upright frame while `<html>` has the class `portrait`.
 */
private fun holdOrientation(way: String): Unit = js(
  """{
    document.documentElement.classList.toggle('portrait', way === 'portrait');
    const o = window.screen && window.screen.orientation;
    try {
      if (way === 'auto') { if (o && o.unlock) o.unlock(); }
      else if (o && o.lock) { const held = o.lock(way); if (held && held.catch) held.catch(() => {}); }
    } catch (e) { /* not allowed here */ }
  }""",
)

/** Session 112: "auto", "high" or "performance": index.html sets the canvas's pixel ratio by it at the next page load. */
private fun keepGraphics(quality: String): Unit = js("{ if (window.froddomBoot && window.froddomBoot.graphics) window.froddomBoot.graphics(quality); }")
private fun graphicsWait(quality: String): Boolean = js("!!(window.froddomBoot && window.froddomBoot.waits && window.froddomBoot.waits(quality))")
/** Session 114: index.html says what kind of screen it is, so the two never disagree, and times the page's animation frames while asked to. */
private fun touchScreen(): Boolean = js("!!(window.froddomBoot && window.froddomBoot.touch)")
private fun watchFrames(on: Boolean): Unit = js("{ if (window.froddomBoot && window.froddomBoot.watch) window.froddomBoot.watch(on); }")
private fun frameWork(): Float = js("(window.froddomBoot && window.froddomBoot.work) || 0")
private fun pixelRatio(): Float = js("window.devicePixelRatio || 1")
private fun reloadPage(): Unit = js("{ window.location.reload(); }")

/** Tells index.html's boot guard that the game is on screen: it fades the loading screen out. */
private fun bootReady(): Unit = js("{ if (window.froddomBoot) window.froddomBoot.ready(); }")
