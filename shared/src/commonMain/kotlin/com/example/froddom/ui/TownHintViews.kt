package com.example.froddom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.froddom.domain.TownHint
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette

/** Session 107: the one [TownHint] on show: its line, "Got It", and the way there. On an upright phone ([narrow]) the buttons stand under the words. */
@Composable
internal fun TownHintBanner(vm: GameViewModel, hint: TownHint, narrow: Boolean, modifier: Modifier) {
  @Suppress("UNUSED_VARIABLE") val v = vm.heroVersion
  val shape = RoundedCornerShape(10.dp)
  val words = @Composable { m: Modifier ->
    Column(m) {
      Text(hint.title, color = Palette.Gold, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 13.sp, lineHeight = 15.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
      Text(vm.hintText(hint), color = Palette.Parchment, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
    }
  }
  val buttons = @Composable {
    val quiet = Modifier.focusProperties { canFocus = false }
    // Session 110: with a pad in hand each button wears the one that presses it.
    val badge = @Composable { a: PadAction -> if (vm.padActive) PadBadges(PadButton.entries.filter { Pad.answer(it, hint.action != null) == a }, size = 17.dp) }
    val pair = @Composable { a: PadAction, button: @Composable () -> Unit ->
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) { badge(a); button() }
    }
    hint.action?.let { pair(PadAction.FOLLOW_HINT) { ParchmentButton(it, vm::followHint, Modifier.spot("hintAction").then(quiet), primary = true, fontSize = 12.sp) } }
    pair(PadAction.DISMISS_HINT) { ParchmentButton("Got It", vm::dismissHint, Modifier.spot("hintGotIt").then(quiet), primary = hint.action == null, fontSize = 12.sp) }
  }
  // A touch on the banner is never a step or a thumbstick's.
  val frame = modifier.clip(shape).background(Color(0xF01A1208)).border(1.5.dp, Palette.Gold, shape)
    .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } }.padding(horizontal = 10.dp, vertical = 6.dp)
  if (narrow) Column(frame.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    words(Modifier.fillMaxWidth())
    Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(8.dp)) { buttons() }
  }
  else Row(frame.widthIn(max = 470.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    words(Modifier.weight(1f, fill = false))
    buttons()
  }
}
