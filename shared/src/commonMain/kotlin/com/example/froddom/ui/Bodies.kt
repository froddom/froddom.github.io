package com.example.froddom.ui

import androidx.compose.ui.graphics.drawscope.DrawScope

/**
 * Session 112: what stands on the ground this frame, drawn from north to south; of two on one line the one added first goes first. One is kept from frame to frame, so its room is made once and a frame
 * leaves no pairs, boxed numbers or grown lists behind for a phone's browser to sweep up.
 */
internal class Bodies {
  private var feet = FloatArray(128)
  private var draws = arrayOfNulls<DrawScope.() -> Unit>(128)
  private var order = IntArray(128)
  var size = 0
    private set

  fun clear() {
    draws.fill(null, 0, size) // nothing of the last frame is held on to
    size = 0
  }

  fun add(y: Float, draw: DrawScope.() -> Unit) {
    if (size == feet.size) { feet = feet.copyOf(size * 2); draws = draws.copyOf(size * 2); order = order.copyOf(size * 2) }
    // Kept in order as they come: the place after the last that stands no farther south.
    var low = 0
    var high = size
    while (low < high) { val mid = (low + high) ushr 1; if (feet[order[mid]] <= y) low = mid + 1 else high = mid }
    order.copyInto(order, low + 1, low, size)
    order[low] = size
    feet[size] = y
    draws[size++] = draw
  }

  fun forEach(body: (DrawScope.() -> Unit) -> Unit) { for (i in 0 until size) body(draws[order[i]]!!) }
}
