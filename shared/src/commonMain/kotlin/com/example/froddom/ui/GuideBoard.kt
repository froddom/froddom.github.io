package com.example.froddom.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import com.example.froddom.domain.CraftOrb
import com.example.froddom.engine.SpriteFrame
import com.example.froddom.engine.SpritePose
import com.example.froddom.ui.theme.FontRoles
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Session 104: the board a guide's diagram is drawn on: always [WIDTH] x [HEIGHT] units, scaled as one piece to the room it gets, words and all, so nothing on it can run into its neighbour on
 * one screen and not on another. Whatever the game has a picture of is that picture; the lines, frames and words are the diagram's own.
 */
internal class GuideBoard(val d: DrawScope, private val tm: TextMeasurer) {
  val k: Float = minOf(d.size.width / WIDTH, d.size.height / HEIGHT)
  private val ox = (d.size.width - WIDTH * k) / 2f
  private val oy = (d.size.height - HEIGHT * k) / 2f

  fun at(x: Float, y: Float) = Offset(ox + x * k, oy + y * k)

  /** [s] about ([x], [y]), the middle of its line; [side] -1 starts it there, 1 ends it there. */
  fun text(s: String, x: Float, y: Float, color: Color = Palette.Parchment, size: Float = 11f, side: Int = 0, serif: Boolean = false) {
    // From pixels, so that the system's letter size doesn't pull the words out of a drawing that has no room to give.
    val px = with(d) { (size * k).toSp() }
    val l = tm.measure(s, TextStyle(color = color, fontSize = px, fontWeight = FontWeight.Black, fontFamily = if (serif) MedievalFont else FontRoles.sans), softWrap = false, maxLines = 1)
    val left = when { side < 0 -> 0f; side > 0 -> l.size.width.toFloat(); else -> l.size.width / 2f }
    d.drawText(l, topLeft = at(x, y) - Offset(left, l.size.height / 2f))
  }

  fun panel(x: Float, y: Float, w: Float, h: Float, fill: Color, edge: Color, round: Float = 8f, stroke: Float = 1.2f) {
    val r = CornerRadius(round * k)
    d.drawRoundRect(fill, at(x, y), Size(w * k, h * k), r)
    d.drawRoundRect(edge, at(x, y), Size(w * k, h * k), r, style = Stroke(stroke * k))
  }

  fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Color, width: Float = 2f, dashed: Boolean = false) = d.drawLine(
    color, at(x1, y1), at(x2, y2), width * k, StrokeCap.Round, pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(5f * k, 5f * k)) else null,
  )

  /** A line in its own light. */
  fun beam(x1: Float, y1: Float, x2: Float, y2: Float, color: Color) {
    line(x1, y1, x2, y2, color.copy(alpha = 0.22f), 8f)
    line(x1, y1, x2, y2, color, 2.2f)
  }

  fun arrow(x1: Float, y1: Float, x2: Float, y2: Float, color: Color = Palette.Gold, both: Boolean = false) {
    line(x1, y1, x2, y2, color, 2.2f)
    head(x2, y2, atan2(y2 - y1, x2 - x1), color)
    if (both) head(x1, y1, atan2(y1 - y2, x1 - x2), color)
  }

  private fun head(x: Float, y: Float, a: Float, color: Color) {
    fun q(turn: Float) = at(x - 7f * cos(a + turn), y - 7f * sin(a + turn))
    val tip = at(x, y)
    val l = q(0.55f)
    val r = q(-0.55f)
    d.drawPath(Path().apply { moveTo(l.x, l.y); lineTo(tip.x, tip.y); lineTo(r.x, r.y) }, color, style = Stroke(2.2f * k, cap = StrokeCap.Round, join = StrokeJoin.Round))
  }

  fun glow(x: Float, y: Float, r: Float, color: Color, alpha: Float = 0.6f) = d.drawGlow(at(x, y), r * k, color, alpha)
  fun disc(x: Float, y: Float, r: Float, color: Color) = d.drawCircle(color, r * k, at(x, y))
  fun ring(x: Float, y: Float, r: Float, color: Color, width: Float = 1.6f) = d.drawCircle(color, r * k, at(x, y), style = Stroke(width * k))

  /** A sprite standing at ([x], [y]), one tile being [unit] units. */
  fun sprite(id: SpriteId, x: Float, y: Float, unit: Float, lit: Boolean = false) {
    d.drawSprite(id, SpriteFrame(if (lit) SpritePose.ACTION else SpritePose.IDLE, facingRight = true), at(x, y), unit * k)
  }

  fun glyph(g: Glyph, x: Float, y: Float, size: Float, tint: Color) {
    val c = at(x, y)
    val h = size * k / 2f
    d.inset(c.x - h, c.y - h, d.size.width - c.x - h, d.size.height - c.y - h) { drawGlyph(g, tint) }
  }

  /** A crafting orb as it lies on the ground, with its sign where it has one. */
  fun orb(o: CraftOrb, x: Float, y: Float, r: Float) {
    val color = Color(o.color)
    glow(x, y, r * 2.1f, color, 0.5f)
    disc(x, y, r, color)
    ring(x, y, r, Palette.Ink, r * 0.16f)
    d.drawCircle(Color.White.copy(alpha = 0.75f), r * 0.24f * k, at(x - r * 0.34f, y - r * 0.38f))
    Glyph.of(o.icon)?.let { glyph(it, x, y, r * 1.15f, Palette.Ink) }
  }

  /** A numbered pin, for the legend under a picture. */
  fun pin(n: Int, x: Float, y: Float) {
    disc(x, y, 7.5f, Palette.Gold)
    ring(x, y, 7.5f, Palette.Ink, 1.4f)
    text("$n", x, y, Palette.Ink, 10f)
  }

  companion object {
    const val WIDTH = 360f
    const val HEIGHT = 250f
  }
}
