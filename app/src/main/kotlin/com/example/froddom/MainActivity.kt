package com.example.froddom

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.froddom.ui.FroddomApp
import com.example.froddom.ui.GameViewModel
import com.example.froddom.ui.Screen
import com.example.froddom.ui.theme.FroddomTheme

class MainActivity : ComponentActivity() {
  private val vm: GameViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    hideSystemBars()
    setContent { FroddomTheme { FroddomApp(vm) } }
  }

  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    if (hasFocus) hideSystemBars()
  }

  override fun onStop() {
    // Leaving the app mid-fight: pause and save.
    if (vm.state.value.screen == Screen.GAME) vm.pause()
    super.onStop()
  }

  /** Immersive landscape: bars return on an edge swipe, then hide again. */
  private fun hideSystemBars() {
    val controller = WindowCompat.getInsetsController(window, window.decorView)
    controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    controller.hide(WindowInsetsCompat.Type.systemBars())
  }
}
