package com.example.froddom.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Session 114: drawing for a phone's graphics card in a browser ([com.example.froddom.domain.GraphicsQuality.light]): a phone suffers from draw calls and changes of render target far more than from pixels.
 * While [on], soft lights and shadows are small ready-painted pictures (any number of one colour in a row are ONE draw call, where each gradient is a shader program's own), the trees' shadows are laid down together
 * before the bodies, half the motes drift and shouted numbers have one shadow. The Android app, computers on Auto and everyone on High draw as ever.
 */
internal object Thrift {
  /** Set by the world's canvas before it draws. */
  var on = false

  /** Pixels to a side of a soft spot's picture: a falloff this smooth can be drawn at any size. */
  const val SPOT = 64
  /** A colour is painted once it has been asked for this often, so one that changes from frame to frame never leaves a picture a frame. */
  const val WORTH = 12
  private const val MOST = 160
  private val spots = HashMap<Brush, ImageBitmap>()
  private val asked = Worth<Brush>(WORTH, MOST)
  private val painter = CanvasDrawScope()
  private val Whole = IntSize(SPOT, SPOT)
  private val Corner = IntOffset(-SPOT / 2, -SPOT / 2)

  /** [brush], a radial falloff of [radius] about the origin, as a picture; null until it has proved worth one. */
  private fun spot(scope: DrawScope, brush: Brush, radius: Float): ImageBitmap? {
    spots[brush]?.let { return it }
    if (!asked.ask(brush)) return null
    if (spots.size >= MOST) spots.clear()
    val out = ImageBitmap(SPOT, SPOT)
    val k = SPOT / 2f / radius
    painter.draw(scope, LayoutDirection.Ltr, Canvas(out), Size(SPOT.toFloat(), SPOT.toFloat())) {
      drawContext.transform.translate(SPOT / 2f, SPOT / 2f)
      drawContext.transform.scale(k, k, Offset.Zero)
      drawCircle(brush, radius, Offset.Zero)
    }
    out.settle()
    spots[brush] = out
    return out
  }

  /** Draws [brush]'s circle of [radius] about the origin (the caller has placed and scaled it) as a picture, or returns false. */
  fun DrawScope.drawSpot(brush: Brush, radius: Float, alpha: Float): Boolean {
    val img = spot(this, brush, radius) ?: return false
    val k = radius * 2f / SPOT
    drawContext.canvas.save()
    drawContext.transform.scale(k, k, Offset.Zero)
    drawImage(img, IntOffset.Zero, Whole, Corner, Whole, alpha = alpha, filterQuality = FilterQuality.Medium) // as the sprites are, so that they share a batch
    drawContext.canvas.restore()
    return true
  }

  /** What Show FPS takes of the HUD's top. */
  val METER_ROOM = 27.dp
}

/** What has been asked for [often] times; it remembers at most [most] things that haven't. */
internal class Worth<K>(private val often: Int, private val most: Int) {
  private val times = HashMap<K, Int>()
  fun ask(k: K): Boolean {
    val n = (times[k] ?: 0) + 1
    if (n >= often) { times.remove(k); return true }
    if (times.size >= most && k !in times) times.clear()
    times[k] = n
    return false
  }
}
