package com.example.froddom.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.froddom.engine.SlagPool
import com.example.froddom.ui.theme.Palette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// =====================================================================================
// Session 4 art: the Coppermill Foundry, King's Blighted Highroad, their creatures and bosses,
// and the semi-procedural dressing (crates, barrels, shrines, slag). Same conventions as
// WorldRenderer: comic ink outlines, creatures drawn facing right with their feet at the origin.
// =====================================================================================

private val Brass = Color(0xFFC9963A)
private val BrassLight = Color(0xFFE8C26A)
private val BrassDark = Color(0xFF8A6224)
private val Iron = Color(0xFF55545A)
private val Ember = Color(0xFFFF8A2A)
private val Blighted = Color(0xFF6A4A7A)
private val HedgeGreen = Color(0xFF2E4A26)
private val HedgeDark = Color(0xFF1E3318)

// ---------------------------------------------------------------- creatures

// ---------------------------------------------------------------- dressing

/** A pool of molten slag: a dark crust around a bubbling orange core. */
internal fun DrawScope.drawSlagPool(p: SlagPool, c: Offset, u: Float, time: Float) {
  val r = p.radius * u
  drawGlow(c, r * 1.8f, Ember, 0.3f + 0.06f * sin(time * 2f + p.pos.x))
  drawOval(Color(0xFF3A2218), Offset(c.x - r * 1.1f, c.y - r * 0.7f), Size(r * 2.2f, r * 1.4f))
  drawOval(Color(0xFFE0581A), Offset(c.x - r * 0.9f, c.y - r * 0.55f), Size(r * 1.8f, r * 1.1f))
  drawOval(Color(0xFFFFB03A), Offset(c.x - r * 0.55f, c.y - r * 0.32f), Size(r * 1.1f, r * 0.64f))
  for (k in 0 until 3) {
    val ph = (time * 0.8f + k * 0.33f + p.pos.y) % 1f
    drawCircle(Color(0xFFFFE08A).copy(alpha = 1f - ph), u * 0.08f * (0.5f + ph), c + Offset((k - 1) * r * 0.4f, -ph * r * 0.3f))
  }
}

/** The Highroad's ruined royal arch, barred while the quest hasn't opened it. (The sluice-gate is a sprite, Session 27.) */
internal fun DrawScope.drawHighroadGate(c: Offset, u: Float, ink: Stroke, time: Float, open: Boolean) {
  val frame = Color(0xFF8A8478)
  val inner = if (open) Color(0xFF1A2418) else Color(0xFF14100C)
  shadow(c, u * 1.4f)
  val w = u * 2.2f
  val h = u * 2.8f
  val tl = Offset(c.x - w / 2f, c.y - h)
  drawRect(frame, Offset(tl.x - u * 0.3f, tl.y - u * 0.3f), Size(w + u * 0.6f, h + u * 0.3f))
  drawArc(frame, 180f, 180f, true, Offset(tl.x - u * 0.3f, tl.y - u * 1.0f), Size(w + u * 0.6f, u * 1.4f))
  drawRect(inner, tl, Size(w, h))
  drawArc(inner, 180f, 180f, true, Offset(tl.x, tl.y - u * 0.7f), Size(w, u * 1.4f))
  if (open) drawGlow(c + Offset(0f, -h * 0.5f), u * 1.6f, Color(0xFFB07CFF), 0.3f + 0.08f * sin(time * 2.5f))
  for (k in 0 until 4) drawCircle(HedgeGreen, u * 0.32f, Offset(tl.x - u * 0.2f + (k % 2) * (w + u * 0.4f), tl.y + u * 0.3f + (k / 2) * u * 1.2f))
  drawCircle(Palette.Gold, u * 0.22f, Offset(c.x, tl.y - u * 0.55f))
  if (!open) for (k in 0 until 5) drawLine(Iron, Offset(tl.x + w * (0.1f + k * 0.2f), tl.y - u * 0.3f), Offset(tl.x + w * (0.1f + k * 0.2f), c.y), u * 0.12f)
  drawRect(Palette.Ink, Offset(tl.x - u * 0.3f, tl.y - u * 0.3f), Size(w + u * 0.6f, h + u * 0.3f), style = ink)
}

// ---------------------------------------------------------------- obstacles

internal fun DrawScope.drawFurnace(c: Offset, r: Float, u: Float, ink: Stroke, time: Float) {
  shadow(c, r * 1.3f)
  drawGlow(c + Offset(0f, -r * 0.6f), r * 2.4f, Ember, 0.28f + 0.06f * sin(time * 5f + c.x))
  val body = Path().apply {
    moveTo(c.x - r, c.y); lineTo(c.x - r * 0.85f, c.y - r * 1.9f); lineTo(c.x + r * 0.85f, c.y - r * 1.9f); lineTo(c.x + r, c.y); close()
  }
  drawPath(body, Color(0xFF6A3A2A))
  for (k in 0 until 4) drawLine(Color(0xFF4A2418), Offset(c.x - r * 0.9f, c.y - r * (0.4f + k * 0.4f)), Offset(c.x + r * 0.9f, c.y - r * (0.4f + k * 0.4f)), u * 0.03f)
  drawPath(body, Palette.Ink, style = ink)
  drawArc(Color(0xFFFFB03A), 180f, 180f, true, Offset(c.x - r * 0.45f, c.y - r * 0.9f), Size(r * 0.9f, r * 0.9f))
  drawRect(Color(0xFFFFB03A), Offset(c.x - r * 0.45f, c.y - r * 0.45f), Size(r * 0.9f, r * 0.42f))
  drawFlame(Offset(c.x, c.y - r * 0.08f), r * 0.6f, time + c.y)
  drawRect(Iron, Offset(c.x - r * 0.3f, c.y - r * 2.9f), Size(r * 0.6f, r * 1.0f))
  drawRect(Palette.Ink, Offset(c.x - r * 0.3f, c.y - r * 2.9f), Size(r * 0.6f, r * 1.0f), style = ink)
  drawCircle(Color(0x55AAAAAA), r * (0.35f + 0.1f * sin(time * 2f + c.x)), Offset(c.x + r * 0.1f, c.y - r * 3.2f))
}

internal fun DrawScope.drawBrassPillar(c: Offset, r: Float, u: Float, ink: Stroke, alpha: Float) {
  shadow(c, r * 1.3f)
  val w = r * 1.3f
  val hgt = u * 2.5f
  drawRect(Iron, Offset(c.x - r, c.y - r * 0.5f), Size(r * 2f, r * 0.6f), alpha = alpha)
  drawRect(Brass, Offset(c.x - w / 2f, c.y - hgt), Size(w, hgt - r * 0.45f), alpha = alpha)
  drawRect(BrassLight, Offset(c.x - w / 2f + u * 0.05f, c.y - hgt), Size(u * 0.08f, hgt - r * 0.45f), alpha = alpha)
  for (k in 0 until 4) drawLine(BrassDark, Offset(c.x - w / 2f, c.y - hgt + k * hgt / 4f + u * 0.3f), Offset(c.x + w / 2f, c.y - hgt + k * hgt / 4f + u * 0.3f), u * 0.05f, alpha = alpha)
  drawRect(Palette.Ink, Offset(c.x - w / 2f, c.y - hgt), Size(w, hgt - r * 0.45f), style = ink, alpha = alpha)
  drawRect(Iron, Offset(c.x - r, c.y - hgt - r * 0.4f), Size(r * 2f, r * 0.45f), alpha = alpha)
  drawRect(Palette.Ink, Offset(c.x - r, c.y - hgt - r * 0.4f), Size(r * 2f, r * 0.45f), style = ink, alpha = alpha)
}

/** A heap of discarded cogs and brass scrap. */
internal fun DrawScope.drawCogHeap(c: Offset, r: Float, u: Float, ink: Stroke, variant: Int) {
  shadow(c, r * 1.3f)
  drawOval(Color(0xFF4A4038), Offset(c.x - r * 1.1f, c.y - r * 0.9f), Size(r * 2.2f, r * 1.1f))
  for ((i, o) in listOf(Offset(-r * 0.4f, -r * 0.55f), Offset(r * 0.45f, -r * 0.45f), Offset(0f, -r * 1.0f)).withIndex()) {
    val p = c + o
    val s = r * (0.45f - i * 0.05f)
    val col = if ((i + variant) % 2 == 0) Brass else Color(0xFFB0703A)
    for (k in 0 until 8) {
      val a = k / 8f * 2f * PI.toFloat() + variant
      drawLine(col, p, p + Offset(cos(a), sin(a)) * (s * 1.3f), s * 0.35f)
    }
    drawCircle(col, s, p)
    drawCircle(Palette.Ink, s, p, style = Stroke(u * 0.035f))
    drawCircle(Color(0xFF2A2018), s * 0.35f, p)
  }
}

/** A toppled royal column: a fluted stump with its capital lying beside it. */
internal fun DrawScope.drawBrokenColumn(c: Offset, r: Float, u: Float, ink: Stroke, variant: Int) {
  shadow(c, r * 1.4f)
  val hgt = u * (0.9f + 0.4f * (variant % 3))
  val stone = Color(0xFFC8C0AE)
  val top = Path().apply {
    moveTo(c.x - r * 0.7f, c.y - hgt); lineTo(c.x - r * 0.2f, c.y - hgt - u * 0.2f); lineTo(c.x + r * 0.3f, c.y - hgt + u * 0.05f); lineTo(c.x + r * 0.7f, c.y - hgt - u * 0.1f)
    lineTo(c.x + r * 0.7f, c.y); lineTo(c.x - r * 0.7f, c.y); close()
  }
  drawRect(Color(0xFF9A9280), Offset(c.x - r, c.y - r * 0.35f), Size(r * 2f, r * 0.45f))
  drawPath(top, stone)
  for (k in 0 until 3) drawLine(Color(0xFFA8A090), Offset(c.x - r * 0.4f + k * r * 0.4f, c.y - hgt + u * 0.1f), Offset(c.x - r * 0.4f + k * r * 0.4f, c.y - u * 0.05f), u * 0.04f)
  drawPath(top, Palette.Ink, style = ink)
  drawCircle(Blighted, r * 0.18f, c + Offset(-r * 0.6f, -r * 0.2f))
  drawCircle(HedgeGreen, r * 0.22f, c + Offset(r * 0.7f, -r * 0.15f))
}

/** A clump of blighted hedge: dark leaves with sickly purple blooms and thorns. */
internal fun DrawScope.drawHedgeClump(c: Offset, r: Float, u: Float, time: Float) {
  shadow(c, r * 1.3f)
  val blobs = listOf(Offset(-r * 0.6f, 0f), Offset(r * 0.6f, 0f), Offset(0f, -r * 0.55f), Offset(0f, r * 0.1f))
  for (b in blobs) drawCircle(Palette.Ink, r * 0.75f + u * 0.03f, c + b + Offset(0f, -r * 0.35f))
  blobs.forEachIndexed { i, b -> drawCircle(if (i % 2 == 0) HedgeGreen else HedgeDark, r * 0.75f, c + b + Offset(0f, -r * 0.35f)) }
  for (k in 0 until 3) {
    val a = -PI.toFloat() / 2f + (k - 1) * 0.9f + sin(time + c.x) * 0.05f
    drawThornSpike(c + Offset(0f, -r * 0.5f), r * 0.9f, a, Color(0xFF6A3A6A))
  }
  drawCircle(Color(0xFFB07CFF), u * 0.07f, c + Offset(-r * 0.3f, -r * 0.8f))
  drawCircle(Color(0xFFB07CFF), u * 0.07f, c + Offset(r * 0.35f, -r * 0.45f))
}
