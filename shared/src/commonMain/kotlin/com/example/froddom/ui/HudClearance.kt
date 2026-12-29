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

  /**
   * Session 102: the smallest move, any way and [reach] pixels at most, that puts a nameplate [plate] inside [view] and clear of everything [taken] (HUD panels, buttons, plates
   * already hung). Null if there is none: the thing itself is then well under the HUD, and goes without its name.
   */
  fun aside(plate: Rect, taken: Collection<Rect>, view: Rect, reach: Float): Offset? {
    if (taken.none { it.overlaps(plate) }) return Offset.Zero
    val near = taken.filter { it.overlaps(plate.inflate(reach + GAP)) }
    val xs = listOf(plate.left) + near.flatMap { listOf(it.left - GAP - plate.width, it.right + GAP) }
    val ys = listOf(plate.top) + near.flatMap { listOf(it.top - GAP - plate.height, it.bottom + GAP) }
    return xs.flatMap { x -> ys.map { y -> Offset(x - plate.left, y - plate.top) } }.sortedBy { it.getDistance() }.firstOrNull { move ->
      val at = plate.translate(move)
      move.getDistance() <= reach && at.left >= view.left && at.right <= view.right && at.top >= view.top && at.bottom <= view.bottom && near.none { it.overlaps(at) }
    }
  }
}
