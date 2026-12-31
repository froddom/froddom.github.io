package com.example.froddom.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.froddom.engine.Vec2
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Session 110: the Void Fissures' look: a hand-inked crack split into the stone (`void_fissure`), the violet vein in its depth (`void_fissure_vein`, cell for cell) and embers rising off it, all of
 * tools/make_fissure_art.py's painting. Where one lies, how far it reaches and when it strikes are `AstralCauseway`'s and `VisionBlueprint`'s alone.
 */

/** Which picture a fissure wears and how it is laid: [row] of the sheets, [tiles] long as painted, [mirrored] so that its lit lip is always the one towards the foot or the right of the screen. */
internal data class FissureLook(val row: Int, val tiles: Int, val mirrored: Boolean) {
  companion object {
    const val TILE = 96
    const val ROW = 168
    const val LONG = 8
    const val SHORT = 5
    const val ROWS = 4
    /** How much broader than painted it is laid, so that it takes up as much of the floor as the old stroke did. */
    const val BREADTH = 1.55f
    /** A crack less than this to either side is the short picture's. */
    const val SHORT_HALF = 3.2f

    /** By the place alone, so that a fissure at rest and the same one opening always agree. */
    fun of(at: Vec2, angle: Float, half: Float): FissureLook {
      val short = half < SHORT_HALF
      // The lower lip lies a quarter turn on from the crack's way: (-sin, cos).
      return FissureLook(if (short) ROWS - 1 else groundHash(floor(at.x).toInt(), floor(at.y).toInt(), 110) % (ROWS - 1), if (short) SHORT else LONG, cos(angle) - sin(angle) < -0.001f)
    }
  }
}

internal const val FISSURE_SHEET = "void_fissure"
internal const val FISSURE_VEIN = "void_fissure_vein"
private const val EMBER_X = 640
private const val EMBER = 32

private fun DrawScope.fissureLayer(sheet: String, look: FissureLook, c: Offset, u: Float, angle: Float, half: Float, alpha: Float) {
  val img = SpriteBank.images[sheet] ?: return
  val px = u / FissureLook.TILE // its length is drawn out to the fissure's own
  withTransform({
    translate(c.x, c.y)
    rotate(angle * 180f / PI.toFloat(), pivot = Offset.Zero)
    scale(half * 2f / look.tiles * px, if (look.mirrored) -px * FissureLook.BREADTH else px * FissureLook.BREADTH, pivot = Offset.Zero)
  }) {
    val w = look.tiles * FissureLook.TILE
    drawImage(
      img, IntOffset(0, look.row * FissureLook.ROW), IntSize(w, FissureLook.ROW), IntOffset(-w / 2, -FissureLook.ROW / 2), IntSize(w, FissureLook.ROW), alpha = alpha.coerceIn(0f, 1f),
      filterQuality = FilterQuality.Medium,
    )
  }
}

/** One crack at rest, its vein breathing slowly. */
internal fun DrawScope.drawFissureRest(at: Vec2, c: Offset, u: Float, time: Float, angle: Float, half: Float) {
  val look = FissureLook.of(at, angle, half)
  fissureLayer(FISSURE_SHEET, look, c, u, angle, half, 1f)
  fissureLayer(FISSURE_VEIN, look, c, u, angle, half, 0.8f + 0.2f * sin(time * 1.3f + at.x))
  drawEmbers(c, u, time * 0.22f, angle, half, 7, 0.9f)
}

/** The same crack again over the light it gathers, so that it stays sharp in it; [p] of the way to its burst. */
internal fun DrawScope.drawFissureGathering(at: Vec2, c: Offset, u: Float, angle: Float, half: Float, p: Float) {
  val look = FissureLook.of(at, angle, half)
  fissureLayer(FISSURE_SHEET, look, c, u, angle, half, 0.85f)
  fissureLayer(FISSURE_VEIN, look, c, u, angle, half, 0.8f + 0.2f * p)
}

/** [n] embers along the crack, each rising [rise] tiles and burning out; [clock] counts their lives. */
internal fun DrawScope.drawEmbers(c: Offset, u: Float, clock: Float, angle: Float, half: Float, n: Int, rise: Float) {
  val img = SpriteBank.images[FISSURE_VEIN] ?: return
  val way = Offset(cos(angle), sin(angle))
  for (k in 0 until n) {
    val p = (clock + k * 0.37f).let { it - floor(it) }
    val along = ((k + 0.5f) / n * 2f - 1f) * half * 0.88f
    val size = (u * (0.2f - 0.1f * p)).roundToInt().coerceAtLeast(3)
    val e = c + way * (along * u) + Offset(u * 0.07f * sin(p * 5f + k * 2f), -u * rise * p)
    drawImage(
      img, IntOffset(EMBER_X, (FissureLook.ROWS - 1) * FissureLook.ROW + (FissureLook.ROW - EMBER) / 2), IntSize(EMBER, EMBER), IntOffset((e.x - size / 2f).roundToInt(), (e.y - size / 2f).roundToInt()),
      IntSize(size, size), alpha = (minOf(p * 8f, (1f - p) * 2.2f)).coerceIn(0f, 1f), filterQuality = FilterQuality.Medium,
    )
  }
}
