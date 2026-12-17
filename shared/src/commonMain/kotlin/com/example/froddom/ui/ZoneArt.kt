package com.example.froddom.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.froddom.engine.Breakable
import com.example.froddom.engine.BreakableKind
import com.example.froddom.engine.ShrineKind
import com.example.froddom.engine.SlagPool
import com.example.froddom.ui.theme.Palette
import kotlin.math.PI
import kotlin.math.abs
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

/** Clockwork Rat-Sapper: a brass rat on a wind-up key, hauling a fizzing powder keg. */
internal fun DrawScope.drawSapper(r: Float, ink: Stroke, t: Float) {
  val tail = Path().apply { moveTo(-r * 0.8f, -r * 0.4f); quadraticTo(-r * 1.6f, -r * (0.3f + 0.2f * sin(t * 9f)), -r * 1.8f, -r * 0.8f) }
  drawPath(tail, BrassDark, style = Stroke(r * 0.12f, cap = StrokeCap.Round))
  drawOval(Brass, Offset(-r, -r * 1.3f), Size(r * 2f, r * 1.3f))
  for (i in 0 until 3) drawCircle(BrassDark, r * 0.07f, Offset(-r * 0.5f + i * r * 0.45f, -r * 0.65f))
  drawOval(Palette.Ink, Offset(-r, -r * 1.3f), Size(r * 2f, r * 1.3f), style = ink)
  // Wind-up key turning on its back
  rotate(t * 220f, Offset(-r * 0.1f, -r * 1.45f)) {
    drawLine(Iron, Offset(-r * 0.1f, -r * 1.3f), Offset(-r * 0.1f, -r * 1.75f), r * 0.1f)
    drawOval(Iron, Offset(-r * 0.45f, -r * 1.95f), Size(r * 0.7f, r * 0.3f), style = Stroke(r * 0.1f))
  }
  // Head with goggle eye
  val head = Offset(r * 0.85f, -r * 0.85f)
  drawCircle(BrassLight, r * 0.45f, head)
  drawCircle(Palette.Ink, r * 0.45f, head, style = ink)
  drawCircle(Color(0xFF7FE6FF), r * 0.15f, head + Offset(r * 0.1f, -r * 0.1f))
  drawCircle(Palette.Ink, r * 0.15f, head + Offset(r * 0.1f, -r * 0.1f), style = Stroke(r * 0.05f))
  // The keg and its fuse
  drawRoundRect(Color(0xFF6B4423), Offset(-r * 1.25f, -r * 1.1f), Size(r * 0.6f, r * 0.75f), CornerRadius(r * 0.15f))
  drawLine(Iron, Offset(-r * 1.25f, -r * 0.85f), Offset(-r * 0.65f, -r * 0.85f), r * 0.06f)
  drawRoundRect(Palette.Ink, Offset(-r * 1.25f, -r * 1.1f), Size(r * 0.6f, r * 0.75f), CornerRadius(r * 0.15f), style = Stroke(r * 0.05f))
  drawCircle(Color(0xFFFFE08A), r * (0.09f + 0.04f * sin(t * 25f)), Offset(-r * 0.95f, -r * 1.3f))
}

/** Furnace Cinder-Elemental: a hovering heap of glowing coals with a flame crown. */
internal fun DrawScope.drawCinder(r: Float, ink: Stroke, t: Float) {
  val bob = sin(t * 4f) * r * 0.12f
  drawGlow(Offset(0f, -r * 1.4f + bob), r * 2.4f, Ember, 0.35f)
  val body = Path().apply {
    moveTo(-r * 0.8f, -r * 0.5f + bob); lineTo(-r * 0.95f, -r * 1.4f + bob); lineTo(-r * 0.45f, -r * 2.1f + bob)
    lineTo(r * 0.35f, -r * 2.2f + bob); lineTo(r * 0.95f, -r * 1.5f + bob); lineTo(r * 0.7f, -r * 0.5f + bob); lineTo(0f, -r * 0.15f + bob); close()
  }
  drawPath(body, Color(0xFF3A2620))
  // Cracks of fire
  for (k in 0 until 4) {
    val y = -r * (0.6f + k * 0.38f) + bob
    drawLine(Color(0xFFFFB03A), Offset(-r * 0.6f + k * r * 0.1f, y), Offset(r * 0.5f - k * r * 0.08f, y - r * 0.15f), r * 0.07f, StrokeCap.Round)
  }
  drawPath(body, Palette.Ink, style = ink)
  drawCircle(Color(0xFFFFF0A0), r * 0.12f, Offset(r * 0.15f, -r * 1.55f + bob))
  drawCircle(Color(0xFFFFF0A0), r * 0.12f, Offset(r * 0.5f, -r * 1.55f + bob))
  drawFlame(Offset(-r * 0.1f, -r * 2.05f + bob), r * 1.1f, t)
}

/** Brass Automaton: a boxy riveted brass golem with a boiler belly and piston arms. */
internal fun DrawScope.drawAutomaton(r: Float, ink: Stroke, awake: Boolean, t: Float) {
  for (dx in listOf(-r * 0.45f, r * 0.2f)) {
    drawRect(Iron, Offset(dx, -r * 0.5f), Size(r * 0.3f, r * 0.5f))
    drawRect(Palette.Ink, Offset(dx, -r * 0.5f), Size(r * 0.3f, r * 0.5f), style = Stroke(r * 0.05f))
  }
  drawRoundRect(Brass, Offset(-r * 0.8f, -r * 1.85f), Size(r * 1.6f, r * 1.4f), CornerRadius(r * 0.2f))
  drawCircle(if (awake) Ember else Color(0xFF6A4A30), r * 0.3f, Offset(0f, -r * 1.1f))
  drawCircle(Palette.Ink, r * 0.3f, Offset(0f, -r * 1.1f), style = Stroke(r * 0.06f))
  for (x in listOf(-r * 0.62f, r * 0.62f)) for (y in listOf(-r * 1.7f, -r * 0.6f)) drawCircle(BrassDark, r * 0.06f, Offset(x, y))
  drawRoundRect(Palette.Ink, Offset(-r * 0.8f, -r * 1.85f), Size(r * 1.6f, r * 1.4f), CornerRadius(r * 0.2f), style = ink)
  // Head and visor
  drawRect(BrassLight, Offset(-r * 0.4f, -r * 2.5f), Size(r * 0.8f, r * 0.65f))
  drawRect(Palette.Ink, Offset(-r * 0.4f, -r * 2.5f), Size(r * 0.8f, r * 0.65f), style = ink)
  drawRect(if (awake) Color(0xFF7FE6FF) else Color(0xFF3A4048), Offset(-r * 0.25f, -r * 2.3f), Size(r * 0.6f, r * 0.14f))
  // Piston arm and smokestack
  val pump = if (awake) sin(t * 8f) * r * 0.12f else 0f
  drawLine(Iron, Offset(r * 0.8f, -r * 1.5f), Offset(r * 1.35f, -r * 0.9f + pump), r * 0.22f, StrokeCap.Round)
  drawCircle(BrassDark, r * 0.25f, Offset(r * 1.4f, -r * 0.85f + pump))
  drawRect(Iron, Offset(-r * 0.7f, -r * 2.4f), Size(r * 0.22f, r * 0.6f))
  if (awake) drawCircle(Color(0x66DDDDDD), r * (0.25f + 0.1f * sin(t * 3f)), Offset(-r * 0.6f, -r * 2.7f))
}

/** Foreman Ironwhisker: a huge whiskered otter-badger in a brass rebreather, swinging a riveting hammer. */
internal fun DrawScope.drawForeman(r: Float, ink: Stroke, t: Float, enraged: Boolean) {
  drawGlow(Offset(0f, -r * 1.4f), r * 2.2f, if (enraged) Color(0xFFFF5A1A) else Ember, 0.25f)
  // Hammer
  val swing = sin(t * 3f) * 12f
  rotate(swing, Offset(r * 0.8f, -r * 1.4f)) {
    drawLine(Color(0xFF6B4423), Offset(r * 0.8f, -r * 1.4f), Offset(r * 1.6f, -r * 2.6f), r * 0.14f, StrokeCap.Round)
    drawRoundRect(Iron, Offset(r * 1.3f, -r * 3.0f), Size(r * 0.75f, r * 0.45f), CornerRadius(r * 0.06f))
    drawRoundRect(Palette.Ink, Offset(r * 1.3f, -r * 3.0f), Size(r * 0.75f, r * 0.45f), CornerRadius(r * 0.06f), style = ink)
  }
  // Leather apron body
  drawOval(Color(0xFF5A4A3E), Offset(-r * 0.9f, -r * 2.1f), Size(r * 1.8f, r * 2.1f))
  drawRoundRect(Color(0xFF7A4A24), Offset(-r * 0.55f, -r * 1.5f), Size(r * 1.1f, r * 1.3f), CornerRadius(r * 0.2f))
  drawCircle(Brass, r * 0.12f, Offset(-r * 0.3f, -r * 1.35f))
  drawCircle(Brass, r * 0.12f, Offset(r * 0.3f, -r * 1.35f))
  drawOval(Palette.Ink, Offset(-r * 0.9f, -r * 2.1f), Size(r * 1.8f, r * 2.1f), style = ink)
  // Head with rebreather and whiskers
  val head = Offset(r * 0.35f, -r * 2.35f)
  drawCircle(Color(0xFF6A5A4E), r * 0.55f, head)
  drawCircle(Palette.Ink, r * 0.55f, head, style = ink)
  drawCircle(Brass, r * 0.25f, head + Offset(r * 0.35f, r * 0.15f))
  drawCircle(Palette.Ink, r * 0.25f, head + Offset(r * 0.35f, r * 0.15f), style = Stroke(r * 0.05f))
  for (k in -1..1) drawLine(Color(0xFFEDE6D2), head + Offset(r * 0.5f, r * 0.1f), head + Offset(r * 1.15f, r * (0.1f + k * 0.2f)), r * 0.035f)
  drawCircle(Color(0xFF7FE6FF), r * 0.12f, head + Offset(r * 0.15f, -r * 0.2f))
  drawCircle(Palette.Ink, r * 0.12f, head + Offset(r * 0.15f, -r * 0.2f), style = Stroke(r * 0.05f))
  // Foreman's cap
  drawArc(Color(0xFF3A3A44), 180f, 180f, true, Offset(head.x - r * 0.55f, head.y - r * 0.75f), Size(r * 1.1f, r * 0.8f))
  drawRect(Color(0xFF3A3A44), Offset(head.x - r * 0.1f, head.y - r * 0.4f), Size(r * 0.8f, r * 0.12f))
}

/** Blighted Hedge-Knight: an armoured knight overgrown with thorny, purple-leaved hedge. */
internal fun DrawScope.drawHedgeKnight(r: Float, ink: Stroke, t: Float) {
  // Shield of woven briars
  drawOval(HedgeGreen, Offset(-r * 1.2f, -r * 1.6f), Size(r * 0.75f, r * 1.1f))
  drawOval(Palette.Ink, Offset(-r * 1.2f, -r * 1.6f), Size(r * 0.75f, r * 1.1f), style = ink)
  drawRoundRect(Color(0xFF6E737A), Offset(-r * 0.7f, -r * 1.9f), Size(r * 1.4f, r * 1.9f), CornerRadius(r * 0.3f))
  drawRoundRect(Palette.Ink, Offset(-r * 0.7f, -r * 1.9f), Size(r * 1.4f, r * 1.9f), CornerRadius(r * 0.3f), style = ink)
  // Hedge growing through the armour
  for ((i, p) in listOf(Offset(-r * 0.4f, -r * 1.4f), Offset(r * 0.35f, -r * 0.8f), Offset(-r * 0.1f, -r * 0.5f), Offset(r * 0.45f, -r * 1.6f)).withIndex()) {
    drawCircle(if (i % 2 == 0) HedgeGreen else Blighted, r * 0.25f, p)
  }
  // Great helm with a leafy crest
  val head = Offset(r * 0.15f, -r * 2.3f)
  drawRoundRect(Color(0xFF80858C), Offset(head.x - r * 0.45f, head.y - r * 0.45f), Size(r * 0.9f, r * 0.85f), CornerRadius(r * 0.15f))
  drawRoundRect(Palette.Ink, Offset(head.x - r * 0.45f, head.y - r * 0.45f), Size(r * 0.9f, r * 0.85f), CornerRadius(r * 0.15f), style = ink)
  drawRect(Color(0xFF1A1420), Offset(head.x - r * 0.05f, head.y - r * 0.1f), Size(r * 0.45f, r * 0.1f))
  drawCircle(Color(0xFFB07CFF), r * 0.06f, head + Offset(r * 0.25f, -r * 0.05f))
  for (k in 0 until 3) drawCircle(Blighted, r * 0.18f, head + Offset(-r * 0.3f + k * r * 0.25f, -r * 0.55f - abs(k - 1) * -r * 0.1f))
  // Thorned blade
  val sway = sin(t * 2f) * r * 0.05f
  drawLine(Color(0xFFB8BCC2), Offset(r * 0.75f, -r * 1.1f), Offset(r * 1.8f, -r * 2.2f + sway), r * 0.13f)
  drawLine(Palette.Ink, Offset(r * 0.75f, -r * 1.1f), Offset(r * 1.8f, -r * 2.2f + sway), r * 0.03f)
  drawThornSpike(Offset(r * 1.3f, -r * 1.65f), r * 0.25f, -PI.toFloat() / 2f, HedgeGreen)
}

/** Cursed Owl-Magus: a hooded owl in tattered robes, a hex-lantern floating at its wingtip. */
internal fun DrawScope.drawOwlMagus(r: Float, ink: Stroke, t: Float) {
  val bob = sin(t * 2.5f) * r * 0.08f
  val robe = Path().apply {
    moveTo(-r * 0.8f, 0f); lineTo(-r * 0.55f, -r * 1.9f + bob); lineTo(r * 0.55f, -r * 1.9f + bob); lineTo(r * 0.8f, 0f)
    lineTo(r * 0.4f, -r * 0.2f); lineTo(0f, 0f); lineTo(-r * 0.4f, -r * 0.2f); close()
  }
  drawPath(robe, Color(0xFF3A2A4A))
  drawPath(robe, Palette.Ink, style = ink)
  val head = Offset(0f, -r * 2.2f + bob)
  drawCircle(Color(0xFF8A7058), r * 0.62f, head)
  drawCircle(Palette.Ink, r * 0.62f, head, style = ink)
  // Ear tufts and the big cursed eyes
  for (d in listOf(-1f, 1f)) {
    val tuft = Path().apply { moveTo(head.x + d * r * 0.3f, head.y - r * 0.45f); lineTo(head.x + d * r * 0.55f, head.y - r * 0.95f); lineTo(head.x + d * r * 0.55f, head.y - r * 0.35f); close() }
    drawPath(tuft, Color(0xFF6A5040))
    drawCircle(Color(0xFFE6F07A), r * 0.2f, head + Offset(d * r * 0.24f, -r * 0.05f))
    drawCircle(Color(0xFF3A0A4A), r * 0.09f, head + Offset(d * r * 0.24f + r * 0.04f, -r * 0.05f))
  }
  drawPath(Path().apply { moveTo(head.x - r * 0.08f, head.y + r * 0.12f); lineTo(head.x + r * 0.08f, head.y + r * 0.12f); lineTo(head.x, head.y + r * 0.35f); close() }, Color(0xFFE0A030))
  // Hex lantern
  val lantern = Offset(r * 1.15f, -r * 1.6f + sin(t * 3.5f) * r * 0.15f)
  drawGlow(lantern, r * 1.1f, Color(0xFFB07CFF), 0.45f)
  drawCircle(Color(0xFFD9C2FF), r * 0.18f, lantern)
  drawCircle(Palette.Ink, r * 0.18f, lantern, style = Stroke(r * 0.04f))
}

/** Dread Badger: a hulking blight-striped badger with glowing eyes and bone-white claws. */
internal fun DrawScope.drawDreadBadger(r: Float, ink: Stroke) {
  drawOval(Color(0xFF2A2A30), Offset(-r * 1.1f, -r * 1.35f), Size(r * 2.1f, r * 1.3f))
  for (k in 0 until 3) drawLine(Blighted, Offset(-r * 0.8f + k * r * 0.5f, -r * 1.25f), Offset(-r * 0.6f + k * r * 0.5f, -r * 0.4f), r * 0.1f, StrokeCap.Round)
  drawOval(Palette.Ink, Offset(-r * 1.1f, -r * 1.35f), Size(r * 2.1f, r * 1.3f), style = ink)
  val head = Offset(r * 0.9f, -r * 0.95f)
  val skull = Path().apply { moveTo(head.x - r * 0.4f, head.y - r * 0.4f); lineTo(head.x + r * 0.55f, head.y); lineTo(head.x - r * 0.4f, head.y + r * 0.35f); close() }
  drawPath(skull, Color(0xFFEDE6D2))
  drawPath(Path().apply { moveTo(head.x - r * 0.4f, head.y - r * 0.12f); lineTo(head.x + r * 0.5f, head.y); lineTo(head.x - r * 0.4f, head.y + r * 0.08f); close() }, Color(0xFF2A2A30))
  drawPath(skull, Palette.Ink, style = ink)
  drawCircle(Color(0xFFFF3A6A), r * 0.08f, head + Offset(-r * 0.05f, -r * 0.18f))
  for (i in 0 until 3) drawLine(Color(0xFFEDE6D2), Offset(r * 0.25f + i * r * 0.14f, -r * 0.15f), Offset(r * 0.35f + i * r * 0.14f, r * 0.05f), r * 0.06f)
}

/** High Inquisitor Vane: a gaunt heron in white-and-gold vestments with a sunburst mitre and a censer. */
internal fun DrawScope.drawVane(r: Float, ink: Stroke, t: Float, enraged: Boolean) {
  drawGlow(Offset(0f, -r * 2.2f), r * 2.6f, if (enraged) Color(0xFFFF6A4A) else Palette.Gold, 0.28f)
  // Censer on a chain
  val swing = sin(t * 2.4f) * r * 0.35f
  drawLine(Palette.Ink, Offset(r * 0.8f, -r * 2.0f), Offset(r * 1.25f + swing, -r * 0.8f), r * 0.04f)
  drawCircle(Brass, r * 0.22f, Offset(r * 1.25f + swing, -r * 0.7f))
  drawCircle(Palette.Ink, r * 0.22f, Offset(r * 1.25f + swing, -r * 0.7f), style = Stroke(r * 0.05f))
  drawCircle(Color(0x55FFF3C0), r * 0.35f, Offset(r * 1.25f + swing, -r * 1.05f))
  // Vestments
  val robe = Path().apply {
    moveTo(-r * 0.75f, 0f); lineTo(-r * 0.45f, -r * 2.5f); lineTo(r * 0.45f, -r * 2.5f); lineTo(r * 0.75f, 0f); close()
  }
  drawPath(robe, if (enraged) Color(0xFFE8D0C8) else Color(0xFFF2ECDC))
  drawLine(Palette.Gold, Offset(0f, -r * 2.4f), Offset(0f, 0f), r * 0.16f)
  drawLine(Palette.Gold, Offset(-r * 0.3f, -r * 1.7f), Offset(r * 0.3f, -r * 1.7f), r * 0.1f)
  drawPath(robe, Palette.Ink, style = ink)
  // Long-beaked heron head
  val head = Offset(r * 0.1f, -r * 2.8f)
  drawCircle(Color(0xFFE8E4E0), r * 0.42f, head)
  drawCircle(Palette.Ink, r * 0.42f, head, style = ink)
  drawPath(Path().apply { moveTo(head.x + r * 0.3f, head.y - r * 0.08f); lineTo(head.x + r * 1.3f, head.y + r * 0.1f); lineTo(head.x + r * 0.3f, head.y + r * 0.15f); close() }, Color(0xFFE0A030))
  drawCircle(Color(0xFF2A1A40), r * 0.08f, head + Offset(r * 0.15f, -r * 0.08f))
  // Sunburst mitre
  for (k in 0 until 7) {
    val a = -PI.toFloat() / 2f + (k - 3) * 0.32f
    drawLine(Palette.Gold, head + Offset(0f, -r * 0.35f), head + Offset(cos(a) * r * 0.85f, -r * 0.35f + sin(a) * r * 0.85f), r * 0.08f, StrokeCap.Round)
  }
  drawArc(Brass, 180f, 180f, true, Offset(head.x - r * 0.35f, head.y - r * 0.7f), Size(r * 0.7f, r * 0.7f))
}

// ---------------------------------------------------------------- dressing

/** A crate (nailed planks) or a barrel (hooped staves). */
internal fun DrawScope.drawBreakable(b: Breakable, c: Offset, u: Float, ink: Stroke) {
  val r = Breakable.RADIUS * u
  shadow(c, r * 1.2f)
  when (b.kind) {
    BreakableKind.CRATE -> {
      val tl = Offset(c.x - r, c.y - r * 1.8f)
      drawRect(Color(0xFFA0723E), tl, Size(r * 2f, r * 1.8f))
      drawLine(Color(0xFF7A5228), tl, tl + Offset(r * 2f, r * 1.8f), r * 0.18f)
      drawLine(Color(0xFF7A5228), tl + Offset(r * 2f, 0f), tl + Offset(0f, r * 1.8f), r * 0.18f)
      drawRect(Palette.Ink, tl, Size(r * 2f, r * 1.8f), style = ink)
      drawRect(Color(0xFFC08A4E), tl, Size(r * 2f, r * 0.2f))
    }
    BreakableKind.BARREL -> {
      val tl = Offset(c.x - r * 0.9f, c.y - r * 2.0f)
      drawRoundRect(Color(0xFF8A5A2E), tl, Size(r * 1.8f, r * 2.0f), CornerRadius(r * 0.5f))
      for (y in listOf(0.35f, 1.55f)) drawLine(Iron, tl + Offset(0f, r * y), tl + Offset(r * 1.8f, r * y), r * 0.16f)
      drawLine(Color(0xFF6A4220), tl + Offset(r * 0.6f, r * 0.1f), tl + Offset(r * 0.6f, r * 1.9f), r * 0.06f)
      drawRoundRect(Palette.Ink, tl, Size(r * 1.8f, r * 2.0f), CornerRadius(r * 0.5f), style = ink)
      drawOval(Color(0xFFA06A38), Offset(tl.x + r * 0.1f, tl.y - r * 0.15f), Size(r * 1.6f, r * 0.4f))
      drawOval(Palette.Ink, Offset(tl.x + r * 0.1f, tl.y - r * 0.15f), Size(r * 1.6f, r * 0.4f), style = Stroke(u * 0.03f))
    }
  }
}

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

/** A Combat Shrine: a stone plinth under a floating, glowing sigil in the shrine's colour; dark once used. */
internal fun DrawScope.drawShrine(c: Offset, u: Float, ink: Stroke, time: Float, kind: ShrineKind, active: Boolean) {
  val col = if (active) Color(kind.color) else Color(0xFF6A6A6A)
  shadow(c, u * 0.55f)
  if (active) drawGlow(c + Offset(0f, -u * 1.5f), u * 1.6f, col, 0.3f + 0.1f * sin(time * 3f))
  drawRect(Color(0xFF8E8A84), Offset(c.x - u * 0.45f, c.y - u * 0.9f), Size(u * 0.9f, u * 0.9f))
  drawRect(Color(0xFF6E6A66), Offset(c.x - u * 0.55f, c.y - u * 1.05f), Size(u * 1.1f, u * 0.2f))
  drawRect(Palette.Ink, Offset(c.x - u * 0.45f, c.y - u * 0.9f), Size(u * 0.9f, u * 0.9f), style = ink)
  drawRect(Palette.Ink, Offset(c.x - u * 0.55f, c.y - u * 1.05f), Size(u * 1.1f, u * 0.2f), style = ink)
  val bob = if (active) sin(time * 2.2f) * u * 0.1f else 0f
  val s = c + Offset(0f, -u * 1.65f + bob)
  rotate(if (active) time * 40f else 0f, s) {
    val diamond = Path().apply { moveTo(s.x, s.y - u * 0.4f); lineTo(s.x + u * 0.3f, s.y); lineTo(s.x, s.y + u * 0.4f); lineTo(s.x - u * 0.3f, s.y); close() }
    drawPath(diamond, col)
    drawPath(diamond, Palette.Ink, style = Stroke(u * 0.04f))
  }
  drawCircle(Color.White.copy(alpha = if (active) 0.8f else 0.2f), u * 0.08f, s)
}

/**
 * The region gates: the Coppermill's riveted brass sluice-gate ([foundry]) or the Highroad's ruined
 * royal arch. Chained / barred while the quest hasn't opened them.
 */
internal fun DrawScope.drawRegionGate(c: Offset, u: Float, ink: Stroke, time: Float, foundry: Boolean, open: Boolean) {
  val frame = if (foundry) BrassDark else Color(0xFF8A8478)
  val inner = if (open) (if (foundry) Color(0xFF2A1408) else Color(0xFF1A2418)) else Color(0xFF14100C)
  shadow(c, u * 1.4f)
  val w = u * 2.2f
  val h = u * 2.8f
  val tl = Offset(c.x - w / 2f, c.y - h)
  drawRect(frame, Offset(tl.x - u * 0.3f, tl.y - u * 0.3f), Size(w + u * 0.6f, h + u * 0.3f))
  drawArc(frame, 180f, 180f, true, Offset(tl.x - u * 0.3f, tl.y - u * 1.0f), Size(w + u * 0.6f, u * 1.4f))
  drawRect(inner, tl, Size(w, h))
  drawArc(inner, 180f, 180f, true, Offset(tl.x, tl.y - u * 0.7f), Size(w, u * 1.4f))
  if (open) drawGlow(c + Offset(0f, -h * 0.5f), u * 1.6f, if (foundry) Ember else Color(0xFFB07CFF), 0.3f + 0.08f * sin(time * 2.5f))
  if (foundry) {
    for (x in listOf(0.05f, 0.95f)) for (k in 0 until 5) drawCircle(BrassLight, u * 0.06f, Offset(tl.x + w * x, tl.y + k * h / 5f + u * 0.2f))
    // Sluice shutters, raised when open
    val lift = if (open) h * 0.7f else 0f
    for (k in 0 until 4) {
      val y = tl.y + h * (0.12f + k * 0.22f) - lift
      if (y > tl.y - u * 0.2f) drawLine(Brass, Offset(tl.x, y), Offset(tl.x + w, y), u * 0.16f)
    }
  } else {
    for (k in 0 until 4) drawCircle(HedgeGreen, u * 0.32f, Offset(tl.x - u * 0.2f + (k % 2) * (w + u * 0.4f), tl.y + u * 0.3f + (k / 2) * u * 1.2f))
    drawCircle(Palette.Gold, u * 0.22f, Offset(c.x, tl.y - u * 0.55f))
    if (!open) for (k in 0 until 5) drawLine(Iron, Offset(tl.x + w * (0.1f + k * 0.2f), tl.y - u * 0.3f), Offset(tl.x + w * (0.1f + k * 0.2f), c.y), u * 0.12f)
  }
  if (!open && foundry) {
    drawLine(Iron, tl + Offset(0f, h * 0.2f), tl + Offset(w, h * 0.8f), u * 0.1f)
    drawLine(Iron, tl + Offset(w, h * 0.2f), tl + Offset(0f, h * 0.8f), u * 0.1f)
    drawCircle(Iron, u * 0.2f, c + Offset(0f, -h * 0.5f))
  }
  drawRect(Palette.Ink, Offset(tl.x - u * 0.3f, tl.y - u * 0.3f), Size(w + u * 0.6f, h + u * 0.3f), style = ink)
}

// ---------------------------------------------------------------- obstacles

internal fun DrawScope.drawRubble(c: Offset, r: Float, u: Float, ink: Stroke, variant: Int, highroad: Boolean) {
  shadow(c, r * 1.3f)
  val stone = if (highroad) Color(0xFF9A9488) else Color(0xFF6E6876)
  for ((i, o) in listOf(Offset(-r * 0.5f, 0f), Offset(r * 0.45f, -r * 0.1f), Offset(0f, -r * 0.6f)).withIndex()) {
    val s = r * (0.6f - i * 0.08f + (variant % 2) * 0.05f)
    val p = c + o
    val block = Path().apply { moveTo(p.x - s, p.y); lineTo(p.x - s * 0.8f, p.y - s * 1.2f); lineTo(p.x + s * 0.9f, p.y - s); lineTo(p.x + s, p.y + s * 0.1f); close() }
    drawPath(block, stone)
    drawPath(block, Palette.Ink, style = ink)
  }
  if (highroad) drawCircle(HedgeGreen, r * 0.25f, c + Offset(r * 0.6f, -r * 0.5f))
}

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
