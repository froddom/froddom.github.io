package com.example.froddom.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette

/** One page of a guide: its title, its colour, two or three short lines and the picture they go with. */
internal class GuideCard(val title: String, val color: Color, val lines: List<String>, val diagram: GuideBoard.() -> Unit)

/**
 * Session 104: a guide read a page at a time, the endgame's and the new player's alike: the picture beside its words where the screen is wide, above them on an upright phone. A page fits
 * without scrolling at 640 x 360 dp, 360 x 800 dp and up; larger system letters scroll. [onScrim] is what a tap beside the card does, [skip] whether it can be put away before its end.
 */
@Composable
internal fun PagedGuide(vm: GameViewModel, cards: List<GuideCard>, onScrim: (() -> Unit)?, skip: Boolean) {
  val pager = vm.guidePager
  val card = cards[(pager.page - 1).coerceIn(cards.indices)]
  BoxWithConstraints(
    Modifier.fillMaxSize().background(Color(0xD902030C)).modalScrim(onScrim).windowInsetsPadding(WindowInsets.safeDrawing).padding(8.dp),
    contentAlignment = Alignment.Center,
  ) {
    val narrow = maxWidth < NARROW_MODAL
    // What is left for the page between the head and the buttons.
    val room = (maxHeight - 112.dp).coerceIn(120.dp, 340.dp)
    val tall = (maxWidth - 24.dp) * (GuideBoard.HEIGHT / GuideBoard.WIDTH) + 10.dp + 184.dp
    val frame = RoundedCornerShape(16.dp)
    Column(
      Modifier.widthIn(max = 860.dp).fillMaxWidth().clip(frame).swallowTaps().background(Color(0xFF12162F)).border(3.dp, Color(0xFFB08A46), frame).padding(horizontal = 12.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
      val title = @Composable { m: Modifier ->
        Text(
          card.title, m, color = card.color, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 17.sp, lineHeight = 21.sp, minLines = if (narrow && cards.any { it.title.length > 30 }) 2 else 1, maxLines = if (narrow) 2 else 1, overflow = TextOverflow.Ellipsis,
        )
      }
      val place = @Composable { Text(pager.label, color = Palette.ParchmentDark, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) }
      if (narrow) Column { place(); title(Modifier) }
      else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { title(Modifier.weight(1f)); place() }
      key(pager) { // a fresh page starts at its top
        val scroll = rememberScrollState()
        LaunchedEffect(scroll.maxValue) { vm.guideOverflow = scroll.maxValue.takeIf { it != Int.MAX_VALUE } ?: 0 }
        // Upright, every page is as tall as the longest, so that Next stays under the thumb.
        if (narrow) Column(Modifier.weight(1f, fill = false).height(tall).verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Diagram(card, Modifier.fillMaxWidth().aspectRatio(GuideBoard.WIDTH / GuideBoard.HEIGHT))
          Lines(card, Modifier)
        } else Row(Modifier.height(room), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          Diagram(card, Modifier.weight(1.3f).fillMaxHeight())
          Lines(card, Modifier.weight(1f).verticalScroll(scroll))
        }
      }
      Box(Modifier.fillMaxWidth().padding(top = 1.dp)) {
        Row(Modifier.align(Alignment.CenterStart), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          if (!pager.first) ParchmentButton("Back", vm::guideBack, Modifier.spot("guideBack").widthIn(min = 64.dp))
          if (skip && !pager.last) ParchmentButton("Skip", vm::closeModal, Modifier.spot("guideSkip").widthIn(min = 56.dp))
        }
        Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
          for (i in 1..pager.pages) Box(Modifier.size(9.dp).clip(CircleShape).background(if (i == pager.page) Palette.Gold else Color(0xFF444C78)))
        }
        ParchmentButton(if (pager.last) "Got It" else "Next", if (pager.last) vm::closeModal else vm::guideNext, Modifier.align(Alignment.CenterEnd).spot("guideNext").widthIn(min = 84.dp), primary = true)
      }
    }
  }
}

@Composable
private fun Diagram(card: GuideCard, modifier: Modifier) {
  val tm = rememberTextMeasurer(cacheSize = 48)
  val shape = RoundedCornerShape(12.dp)
  Canvas(modifier.clip(shape).background(Color(0xFF0B0F24)).border(1.5.dp, card.color.copy(alpha = 0.5f), shape).padding(5.dp)) { card.diagram(GuideBoard(this, tm)) }
}

@Composable
private fun Lines(card: GuideCard, modifier: Modifier) = Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
  card.lines.forEach { line ->
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
      Box(Modifier.padding(top = 6.dp).size(5.dp).clip(CircleShape).background(card.color))
      Text(line, color = Palette.Parchment, fontSize = 13.sp, lineHeight = 17.sp)
    }
  }
}
