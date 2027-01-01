package com.example.froddom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.froddom.domain.ControlOffsets
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Session 116: Move Controls, laid over the HUD's safe area while the game is paused: the thumbstick and the action buttons themselves are dragged about ([onMove] hears of every step), and a small panel keeps out of their way.
 * The drag is read by the whole area and not by what moves, or the finger's place would shift under it.
 */
@Composable
internal fun MoveControls(layout: TouchLayout, onMove: (ControlOffsets) -> Unit, onSave: () -> Unit, onReset: () -> Unit, onCancel: () -> Unit) {
  val now by rememberUpdatedState(layout)
  val move by rememberUpdatedState(onMove)
  val crossed = layout.stick.overlaps(layout.cluster)
  Box(
    Modifier.fillMaxSize().padLayer().pointerInput(Unit) {
      awaitEachGesture {
        val down = awaitFirstDown()
        val x = down.position.x / density; val y = down.position.y / density
        fun ControlBox.off() = hypot(centerX - x, centerY - y)
        val stick = now.stick.contains(x, y) && !(now.cluster.contains(x, y) && now.cluster.off() < now.stick.off())
        if (!stick && !now.cluster.contains(x, y)) return@awaitEachGesture
        down.consume()
        val from = now.effective
        while (true) {
          val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
          if (!c.pressed) break
          val dx = (c.position.x / density - x).roundToInt(); val dy = (c.position.y / density - y).roundToInt()
          val to = if (stick) from.copy(stickX = from.stickX + dx, stickY = from.stickY + dy) else from.copy(actionsX = from.actionsX + dx, actionsY = from.actionsY + dy)
          move(TouchLayout.of(now.width, now.height, to).effective)
          c.consume()
        }
      }
    }.drawBehind {
      for (b in listOf(layout.stick, layout.cluster)) {
        val rim = 5.dp.toPx()
        val at = Offset(b.x.dp.toPx() - rim, b.y.dp.toPx() - rim); val size = Size(b.width.dp.toPx() + 2 * rim, b.height.dp.toPx() + 2 * rim); val round = CornerRadius(14.dp.toPx())
        drawRoundRect(Color(0x22FFFFFF), at, size, round)
        drawRoundRect(if (crossed) Color(0xFFFF6A4A) else Palette.Gold, at, size, round, style = Stroke(2.dp.toPx()))
      }
    },
  ) {
    Column(
      Modifier.layout { m, c ->
        val p = m.measure(c.copy(minWidth = 0, minHeight = 0))
        val at = now.panel(p.width / density, p.height / density)
        layout(p.width, p.height) { p.place((at.x * density).roundToInt(), (at.y * density).roundToInt()) }
      }.clip(RoundedCornerShape(14.dp)).background(Palette.Parchment).border(3.dp, Palette.Ink, RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
    ) {
      Text(if (layout.upright) "Move Controls · Portrait" else "Move Controls · Landscape", color = Palette.Ink, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 16.sp, lineHeight = 20.sp, maxLines = 1, softWrap = false)
      Text(
        if (crossed) "The stick and the buttons overlap." else "Drag the stick or the buttons.", color = if (crossed) Color(0xFF9A2A1A) else Palette.Leather, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 15.sp,
        maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ParchmentButton("Save", onSave, Modifier.spot("controlsSave"), primary = true)
        ParchmentButton("Reset Default", onReset, Modifier.spot("controlsReset"))
        ParchmentButton("Cancel", onCancel, Modifier.spot("controlsCancel"))
      }
    }
  }
}
