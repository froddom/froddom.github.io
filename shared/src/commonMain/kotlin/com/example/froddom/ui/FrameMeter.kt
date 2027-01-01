package com.example.froddom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.froddom.ui.theme.Palette
import kotlin.math.roundToInt

/**
 * Session 114: what a frame costs, averaged over [WINDOW] and shown by the pause menu's Show FPS. `sim` is the engine's step, `draw` all the rest the processor does for a frame: in a browser the whole of the page's
 * scripts less the step, on Android the recording of the world. Neither holds the graphics card's own time, which no browser tells: a long frame with a short sim and draw is one that waited for it.
 */
internal class FrameMeter {
  data class Reading(val fps: Float, val frameMs: Float, val simMs: Float, val drawMs: Float)

  /** The last whole window's, null before the first. */
  var reading by mutableStateOf<Reading?>(null)
    private set
  /** The world's canvas in its own pixels. */
  var canvas by mutableStateOf(Size.Zero)
  /** A browser's: the milliseconds its scripts took over the last animation frame. */
  var work: (() -> Float)? = null

  private var last = 0L
  private var spent = 0L
  private var frames = 0
  private var sim = 0f
  private var draw = 0f
  private var lastSim = 0f
  private var painted = 0f

  /** A frame of play at [nanos], whose step took [simMs]. */
  fun frame(nanos: Long, simMs: Float) {
    if (last != 0L && nanos > last) {
      // The frame that has just ended: its step, and what was drawn after it.
      spent += nanos - last
      frames++
      sim += lastSim
      draw += work?.let { (it() - lastSim).coerceAtLeast(0f) } ?: painted
      if (spent >= WINDOW) {
        val ms = spent / 1e6f / frames
        reading = Reading(1000f / ms, ms, sim / frames, draw / frames)
        spent = 0L; frames = 0; sim = 0f; draw = 0f
      }
    }
    last = nanos
    lastSim = simMs
    painted = 0f
  }

  /** The world's canvas took [ms] to record. */
  fun paint(ms: Float) { painted += ms }

  /** Behind a menu the loop runs slow on purpose: no frame is counted over that gap. */
  fun rest() { last = 0L }

  fun clear() { rest(); spent = 0L; frames = 0; sim = 0f; draw = 0f; reading = null }

  companion object {
    const val WINDOW = 500_000_000L

    private fun tenths(v: Float): String = (v * 10f).roundToInt().let { "${it / 10}.${it % 10}" }
    private fun hundredths(v: Float): String = (v * 100f).roundToInt().let { "${it / 100}.${(it % 100).toString().padStart(2, '0')}" }

    fun timing(r: Reading?): String = if (r == null) "measuring" else "${r.fps.roundToInt()} FPS · ${tenths(r.frameMs)} ms (sim ${tenths(r.simMs)} · draw ${tenths(r.drawMs)})"
    fun canvasLine(density: Float, size: Size, quality: String): String = "DPR ${hundredths(density)} · ${size.width.roundToInt()} x ${size.height.roundToInt()} · $quality"
  }
}

/** Two small lines in the top left corner, changed twice a second. */
@Composable
internal fun FrameMeterView(vm: GameViewModel, quality: String, modifier: Modifier) {
  val switch = LocalPlatform.current.graphics
  DisposableEffect(vm, switch) {
    vm.meter.work = switch?.frameWork
    switch?.watch?.invoke(true)
    onDispose { switch?.watch?.invoke(false); vm.meter.work = null }
  }
  val r = vm.meter.reading
  Text(
    FrameMeter.timing(r) + "\n" + FrameMeter.canvasLine(switch?.pixelRatio?.invoke() ?: LocalDensity.current.density, vm.meter.canvas, quality),
    color = Palette.Parchment, fontSize = 9.sp, lineHeight = 11.sp, fontWeight = FontWeight.Bold, maxLines = 2, softWrap = false,
    modifier = modifier.graphicsLayer().background(Color(0xB0120C08), RoundedCornerShape(5.dp)).padding(horizontal = 5.dp, vertical = 1.dp),
  )
}
