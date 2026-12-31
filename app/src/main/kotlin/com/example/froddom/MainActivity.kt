package com.example.froddom

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Build
import android.hardware.input.InputManager
import android.os.Bundle
import android.view.Display
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.froddom.audio.PlatformSoundOutput
import com.example.froddom.audio.SoundEngine
import com.example.froddom.data.AndroidSaveTransfer
import com.example.froddom.data.DataStoreSaveStore
import com.example.froddom.domain.ScreenOrientation
import com.example.froddom.ui.AndroidPad
import com.example.froddom.ui.FramePacing
import com.example.froddom.ui.FroddomApp
import com.example.froddom.ui.GameViewModel
import com.example.froddom.ui.LocalPlatform
import com.example.froddom.ui.PlatformHost
import com.example.froddom.ui.Screen
import com.example.froddom.ui.theme.FroddomTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  // Session 24: the game lives in the multiplatform :shared module; Android supplies the DataStore-backed saves.
  private val vm: GameViewModel by viewModels {
    viewModelFactory { initializer { GameViewModel(DataStoreSaveStore.repository(applicationContext), SoundEngine(PlatformSoundOutput(applicationContext))) } }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    hideSystemBars()
    askForRefreshRate()
    lifecycleScope.launch { vm.idling.collect { askForRefreshRate() } } // Session 87
    getSystemService(InputManager::class.java).registerInputDeviceListener(padsGone, null)
    val platform = PlatformHost(
      exitApp = ::finish,
      saveTransfer = AndroidSaveTransfer(this, DataStoreSaveStore.store(applicationContext), onRestored = { vm.reloadSaves() }),
    )
    setContent {
      LaunchedEffect(vm.settings.orientation) { requestedOrientation = vm.settings.orientation.requested } // Session 104
      CompositionLocalProvider(LocalPlatform provides platform) { FroddomTheme { FroddomApp(vm) } }
    }
  }

  // Session 109: a gamepad's buttons and sticks, before Compose or Android's own stand-ins (Back for the Circle) see them.
  private val pad by lazy { AndroidPad(vm::onPad) }
  private val padsGone = object : InputManager.InputDeviceListener {
    override fun onInputDeviceAdded(id: Int) = Unit
    override fun onInputDeviceChanged(id: Int) = Unit
    override fun onInputDeviceRemoved(id: Int) = pad.letGo()
  }

  @android.annotation.SuppressLint("RestrictedApi") // the Activity's own method: only the library's override is marked
  override fun dispatchKeyEvent(event: KeyEvent): Boolean = pad.key(event) || super.dispatchKeyEvent(event)
  override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean = pad.touch(event) || pad.motion(event) || super.dispatchGenericMotionEvent(event)

  // Session 111: a DualSense's touchpad clicks as a mouse would.
  override fun dispatchTouchEvent(event: MotionEvent): Boolean = pad.touch(event) || super.dispatchTouchEvent(event)

  override fun onDestroy() {
    getSystemService(InputManager::class.java).unregisterInputDeviceListener(padsGone)
    super.onDestroy()
  }

  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    if (!hasFocus) pad.letGo()
    if (hasFocus) hideSystemBars() else vm.focusLost() // the notification shade, a screen recorder's bar: still on screen, so (Session 101) it pauses only if asked to in the settings
  }

  override fun onConfigurationChanged(newConfig: Configuration) {
    super.onConfigurationChanged(newConfig)
    askForRefreshRate() // the resolution may have changed
  }

  /**
   * Session 85: a 120 Hz screen is asked for its 60 Hz mode: the game plays at 60, and the panel itself saves power too. Session 87: and for its 30 Hz mode while
   * the hero stands about in a haven, if it gets there and back without a flicker.
   */
  private fun askForRefreshRate() {
    @Suppress("DEPRECATION") val display = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display else windowManager.defaultDisplay) ?: return
    fun Display.Mode.plain() = FramePacing.Mode(
      modeId, physicalWidth, physicalHeight, refreshRate, if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) alternativeRefreshRates.toList() else emptyList(),
    )
    val now = display.mode.plain()
    val modes = display.supportedModes.map { it.plain() }
    val id = ((if (vm.idling.value) FramePacing.thirtyHz(now, modes) else null) ?: FramePacing.sixtyHz(now, modes))?.id ?: 0 // 0: no preference
    if (window.attributes.preferredDisplayModeId != id) window.attributes = window.attributes.apply { preferredDisplayModeId = id }
  }

  override fun onStop() {
    // Off the screen: pause and save. Never in onPause, which comes while the game can still be seen (Session 101).
    if (vm.state.value.screen == Screen.GAME) vm.pause()
    super.onStop()
  }

  /** Session 104: Auto leaves it to the device, its auto-rotate lock included; the other two hold either way up of theirs whatever that lock says. */
  private val ScreenOrientation.requested: Int get() = when (this) {
    ScreenOrientation.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    ScreenOrientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    ScreenOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
  }

  /** Immersive: bars return on an edge swipe, then hide again. */
  private fun hideSystemBars() {
    val controller = WindowCompat.getInsetsController(window, window.decorView)
    controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    controller.hide(WindowInsetsCompat.Type.systemBars())
  }
}
