package com.example.froddom.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* Session 109: a DualSense's buttons as HUD badges. The four shapes are drawn, not written: the web's cut-down fonts hold none of them. */

private val PadFace = Color(0xFF15171F)
private val PadRim = Color(0xFFC9D0DE)

@Composable
internal fun PadBadges(buttons: List<PadButton>, modifier: Modifier = Modifier, size: Dp) =
  Row(modifier, horizontalArrangement = Arrangement.spacedBy(2.dp)) { buttons.forEach { PadBadge(it, size) } }

@Composable
internal fun PadBadge(button: PadButton, size: Dp) {
  val label = button.label
  if (label != null) {
    val shape = RoundedCornerShape(size * 0.28f)
    Box(Modifier.height(size).clip(shape).background(PadFace).border(1.dp, PadRim, shape).padding(horizontal = size * 0.2f), contentAlignment = Alignment.Center) {
      Text(label, color = Color.White, fontSize = (size.value * 0.6f).sp, lineHeight = (size.value * 0.75f).sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
    }
    return
  }
  Canvas(Modifier.size(size)) {
    val rim = 1.dp.toPx()
    val full = this.size.minDimension
    drawCircle(PadFace, full / 2f)
    drawCircle(PadRim, full / 2f - rim / 2f, style = Stroke(rim))
    val c = center
    val r = full * 0.23f
    val line = Stroke(full * 0.105f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (button) {
      PadButton.CROSS -> for (d in listOf(1f, -1f)) drawLine(Color(0xFF8FB4FF), c + Offset(-r, -r * d), c + Offset(r, r * d), line.width, StrokeCap.Round)
      PadButton.CIRCLE -> drawCircle(Color(0xFFFF7A76), r * 1.08f, c, style = line)
      PadButton.SQUARE -> drawRect(Color(0xFFF29BD4), c - Offset(r, r) * 0.95f, Size(r, r) * 1.9f, style = line)
      PadButton.TRIANGLE -> drawPath(Path().apply { moveTo(c.x, c.y - r * 1.25f); lineTo(c.x + r * 1.15f, c.y + r * 0.75f); lineTo(c.x - r * 1.15f, c.y + r * 0.75f); close() }, Color(0xFF5FE0B4), style = line)
      // Session 112: the D-pad, up or down: a double arrow.
      PadButton.UP, PadButton.DOWN -> {
        val tip = full * 0.31f
        drawLine(Color.White, c - Offset(0f, tip), c + Offset(0f, tip), line.width, StrokeCap.Round)
        for (d in listOf(1f, -1f)) for (side in listOf(1f, -1f)) drawLine(Color.White, c + Offset(0f, tip * d), c + Offset(r * 0.72f * side, (tip - r * 0.72f) * d), line.width, StrokeCap.Round)
      }
      else -> Unit
    }
  }
}
