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
