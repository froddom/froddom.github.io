package com.example.froddom.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect

/** Session 36: where a world label that must not be lost goes when a HUD panel is in its way. */
internal object HudClearance {
  /** Pixels left between the label and the panel. */
  const val GAP = 4f

  /**
   * The smallest move (sideways, down or both) that puts [label] inside [view] and clear of every [hud] panel: zero if it
   * already is, or if there is no such place.
   */
  fun shift(label: Rect, hud: Collection<Rect>, view: Rect): Offset {
    fun inView(x: Float) = x.coerceIn(view.left, maxOf(view.left, view.right - label.width))
    val xs = listOf(inView(label.left)) + hud.flatMap { listOf(it.left - GAP - label.width, it.right + GAP) }
    val ys = listOf(maxOf(label.top, view.top)) + hud.map { it.bottom + GAP }
    var best: Offset? = null
    for (x in xs) for (y in ys) {
      val move = Offset(x - label.left, y - label.top)
      if (x != inView(x) || move.y < 0f || move.y > 0f && y + label.height > view.bottom || best != null && move.getDistance() >= best.getDistance()) continue
      if (hud.none { it.overlaps(label.translate(move)) }) best = move
    }
    return best ?: Offset.Zero
  }
}
