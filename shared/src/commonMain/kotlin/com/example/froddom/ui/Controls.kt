package com.example.froddom.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.froddom.domain.Skill
import com.example.froddom.engine.Vec2
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette

val Skill.shortLabel: String
  get() = when (this) {
    Skill.SUNBEAM_SLASH -> "Slash"
    Skill.JUDGMENT_LANCE -> "Lance"
    Skill.SANCTUARY_WARD -> "Ward"
    Skill.PAW_STEP_DASH -> "Dash"
    Skill.VOID_BOLT -> "Bolt"
    Skill.BRAMBLE_HEX -> "Hex"
    Skill.SOUL_SIPHON -> "Siphon"
    Skill.BURROW_BLINK -> "Blink"
    Skill.HEAVY_PAW_SMASH -> "Smash"
    Skill.FLUFF_CYCLONE -> "Cyclone"
    Skill.STUFFING_ROAR -> "Roar"
    Skill.BELLY_FLOP_LEAP -> "Leap"
    Skill.VIPER_SLASH -> "Viper"
    Skill.FAN_OF_THORNS -> "Fan"
    Skill.SMOKE_AND_CLOAK -> "Smoke"
    Skill.SHADOW_STEP_LUNGE -> "Lunge"
  }

/**
 * Floating left thumbstick: wherever the thumb lands inside this area becomes the stick's centre.
 * Reports a vector of length ≤ 1 through [onMove]. It still answers a thumb while [hidden].
 * Session 116: [rest] is where it waits, in px from the area's lower left corner.
 */
@Composable
fun FloatingThumbstick(onMove: (Vec2) -> Unit, modifier: Modifier = Modifier, hidden: Boolean = false, rest: Density.() -> Offset) {
  var origin by remember { mutableStateOf<Offset?>(null) }
  var knob by remember { mutableStateOf(Offset.Zero) }
  val maxPx = with(LocalDensity.current) { 56.dp.toPx() }
  Canvas(
    modifier.pointerInput(Unit) {
      awaitEachGesture {
        val down = awaitFirstDown()
        origin = down.position
        knob = Offset.Zero
        val id = down.id
        while (true) {
          val event = awaitPointerEvent()
          val change = event.changes.firstOrNull { it.id == id } ?: break
          if (!change.pressed) break
          var d = change.position - origin!!
          if (d.getDistance() > maxPx) d = d * (maxPx / d.getDistance())
          knob = d
          onMove(Vec2(d.x / maxPx, d.y / maxPx))
          change.consume()
        }
        origin = null
        knob = Offset.Zero
        onMove(Vec2.ZERO)
      }
    },
  ) {
    val o = origin ?: rest().let { Offset(it.x, size.height - it.y) }
    val active = origin != null
    if (hidden && !active) return@Canvas // Session 109: a gamepad has a stick of its own
    drawCircle(Color.Black.copy(alpha = if (active) 0.3f else 0.15f), maxPx, o)
    drawCircle(Palette.Parchment.copy(alpha = if (active) 0.7f else 0.3f), maxPx, o, style = Stroke(3.dp.toPx()))
    drawCircle(Palette.Parchment.copy(alpha = if (active) 0.85f else 0.35f), maxPx * 0.42f, o + knob)
    drawCircle(Palette.Ink.copy(alpha = 0.6f), maxPx * 0.42f, o + knob, style = Stroke(2.dp.toPx()))
  }
}

/**
 * A round action button that fires on touch-down (no tap delay). [cooldown] is read in the draw
 * phase only, so the sweeping cooldown shade never recomposes the HUD. [onHold] reports hold state
 * for the auto-repeating basic attack.
 */
@Composable
fun ActionButton(
  icon: String,
  label: String,
  size: Dp,
  fill: Color,
  cooldown: () -> Float,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  badge: String? = null,
  /** Session 38: filled pips out of a total, on a dark strip over the button's lower rim (the flask's charges). */
  pips: Pair<Int, Int>? = null,
  /** Session 109: the gamepad buttons that press it, on its upper left rim. */
  pads: List<PadButton> = emptyList(),
  onPress: () -> Unit = {},
  onHold: ((Boolean) -> Unit)? = null,
) {
  Box(modifier.graphicsLayer().size(size)) { // Session 112: its cooldown is drawn without the rest of the HUD
    Box(
      Modifier
        .size(size)
        .clip(CircleShape)
        .background(if (enabled) fill else fill.copy(alpha = 0.45f))
        .border(3.dp, Palette.Ink, CircleShape)
        .drawWithContent {
          drawContent()
          val f = cooldown()
          if (f > 0f) {
            drawArc(Color.Black.copy(alpha = 0.55f), -90f, 360f * f, true, Offset.Zero, Size(this.size.width, this.size.height))
          }
        }
        .pointerInput(enabled) {
          awaitEachGesture {
            val down = awaitFirstDown()
            down.consume()
            if (!enabled) return@awaitEachGesture
            onPress()
            onHold?.invoke(true)
            while (true) {
              val e = awaitPointerEvent()
              val c = e.changes.firstOrNull { it.id == down.id } ?: break
              if (!c.pressed) break
            }
            onHold?.invoke(false)
          }
        },
      contentAlignment = Alignment.Center,
    ) {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        // Session 44: skill icons are drawn vectors (a font fallback can't turn them into missing-glyph boxes on the web).
        val glyph = Glyph.of(icon)
        if (glyph != null) GlyphIcon(glyph, Color.White, (size.value * 0.36f).dp)
        else Text(icon, fontSize = (size.value * 0.36f).sp, color = Color.White, maxLines = 1, softWrap = false, lineHeight = (size.value * 0.4f).sp)
        Text(
          // Session 116: "Cyclone" in an upright phone's smaller button.
          label, fontSize = if (size < 54.dp && label.length > 6) 8.5.sp else 10.sp, lineHeight = 11.sp, color = Color.White, fontWeight = FontWeight.Bold, fontFamily = MedievalFont,
          maxLines = 1, softWrap = false, overflow = TextOverflow.Clip, textAlign = TextAlign.Center,
        )
      }
    }
    if (badge != null) {
      Box(
        Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp).size(22.dp).clip(CircleShape).background(Palette.Gold)
          .border(2.dp, Palette.Ink, CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Text(badge, fontSize = 12.sp, lineHeight = 13.sp, color = Palette.Ink, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
      }
    }
    if (pads.isNotEmpty()) PadBadges(pads, Modifier.align(Alignment.TopStart).offset(x = (-5).dp, y = (-5).dp), 20.dp)
    if (pips != null) {
      Row(
        Modifier.align(Alignment.BottomCenter).offset(y = 3.dp).clip(CircleShape).background(Palette.Ink).padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        repeat(pips.second) { i -> Box(Modifier.size(6.dp).clip(CircleShape).background(if (i < pips.first) Color(0xFFFF5A52) else Color(0xFF5A4A44))) }
      }
    }
  }
}

/**
 * Pill-shaped context button ("Talk", "Trade", "Rest", ...). Session 24: next to loot it names the nearest item
 * ([item], drawn in its rarity [accent] on a dark pill, e.g. "✋ Pick up Fang-Dirk") and adds "+N more" when [more]
 * other items are within reach. [keyHint] ("E" / "F") shows the desktop hotkey on the web.
 */
@Composable
fun InteractButton(
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  item: String? = null,
  accent: Color? = null,
  more: Int = 0,
  keyHint: String? = null,
  /** Session 109: the gamepad button instead of the key. */
  pad: PadButton? = null,
  /** Session 111: the D-pad goes round several drops: says so in place of the item, whose name the world shows in a cyan border. */
  cycle: Boolean = false,
) {
  val loot = item != null
  val rim = accent ?: Palette.Ink
  Row(
    modifier
      .clip(RoundedCornerShape(50))
      .background(if (loot) Color(0xF01A1208) else Palette.Gold)
      .border(3.dp, if (loot) rim else Palette.Ink, RoundedCornerShape(50))
      .pointerInput(Unit) {
        awaitEachGesture {
          awaitFirstDown().consume()
          onClick()
        }
      }
      .height(44.dp)
      .widthIn(min = 112.dp, max = if (loot) 300.dp else 200.dp)
      .padding(horizontal = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
  ) {
    val ink = if (loot) Palette.Parchment else Palette.Ink
    if (pad != null) {
      PadBadge(pad, 22.dp)
      Spacer(Modifier.width(6.dp))
    } else if (keyHint != null) {
      Text(
        keyHint, color = if (loot) Palette.Ink else Palette.Gold, fontWeight = FontWeight.Black, fontSize = 11.sp, lineHeight = 12.sp,
        maxLines = 1, softWrap = false,
        modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(if (loot) Palette.Parchment else Palette.Ink)
          .padding(horizontal = 4.dp, vertical = 1.dp),
      )
      Spacer(Modifier.width(6.dp))
    }
    if (cycle) {
      val words = @Composable { text: String -> Text(text, color = ink, fontWeight = FontWeight.Black, fontFamily = MedievalFont, fontSize = 14.sp, maxLines = 1, softWrap = false) }
      words("Pick Up · ")
      PadBadge(PadButton.UP, 18.dp) // Session 112: "↕"
      Spacer(Modifier.width(5.dp))
      words("Cycle")
      return@Row
    }
    if (!loot) {
      GlyphText(
        "✋ $label", color = ink, fontWeight = FontWeight.Black, fontFamily = MedievalFont, fontSize = 16.sp,
        maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
      )
      return@Row
    }
    GlyphText(
      "✋ Pick up ", color = ink, fontWeight = FontWeight.Black, fontFamily = MedievalFont, fontSize = 15.sp,
      maxLines = 1, softWrap = false,
    )
    Text(
      item, color = rim, fontWeight = FontWeight.Black, fontFamily = MedievalFont, fontSize = 15.sp,
      maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
    )
    if (more > 0) {
      Text(
        " +$more more", color = Palette.ParchmentDark, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 14.sp,
        maxLines = 1, softWrap = false,
      )
    }
  }
}
