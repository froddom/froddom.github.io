package com.example.froddom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.froddom.domain.Achievement
import com.example.froddom.domain.AchievementKind
import com.example.froddom.domain.Deeds
import com.example.froddom.domain.HeroClass
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette

private val TrophyGold = Color(0xFFFFD76A)
private val Groove = Color(0xFF17100A)

/** Session 115: in the drawer's head: a cup, and how many of the account's achievements are unlocked. */
@Composable
internal fun AchievementsButton(deeds: Deeds, onClick: () -> Unit) {
  val shape = RoundedCornerShape(10.dp)
  Column(
    Modifier.spot("achievements").height(40.dp).clip(shape).background(Palette.Leather).border(2.dp, TrophyGold, shape).clickable(onClick = onClick).padding(horizontal = 5.dp),
    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
  ) {
    GlyphIcon(Glyph.TROPHY, TrophyGold, 18.dp)
    Text("${deeds.earned}/${Achievement.entries.size}", color = Palette.Parchment, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
  }
}

/** Session 115: an achievement has just been unlocked; it hangs among the toasts. */
@Composable
internal fun AchievementPopup(heading: String, title: String) {
  val shape = RoundedCornerShape(10.dp)
  Row(
    Modifier.clip(shape).background(Color(0xF0241808)).border(2.dp, TrophyGold, shape).padding(start = 9.dp, end = 13.dp, top = 5.dp, bottom = 5.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp),
  ) {
    GlyphIcon(Glyph.TROPHY, TrophyGold, 28.dp)
    Column {
      Text(heading, color = Palette.ParchmentDark, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
      Text(title, color = TrophyGold, fontFamily = MedievalFont, fontSize = 15.sp, lineHeight = 18.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
  }
}

@Composable
private fun Bar(part: Float, full: Boolean, height: Dp, modifier: Modifier = Modifier) {
  val shape = RoundedCornerShape(height / 2)
  Box(modifier.height(height).clip(shape).background(Groove)) {
    if (part > 0f) Box(Modifier.fillMaxHeight().fillMaxWidth(part).clip(shape).background(if (full) Palette.Good else Palette.Gold))
  }
}

/** Session 115: the account's achievements: how many are unlocked, a chip for each kind, and a card for each with its bar. */
@Composable
internal fun AchievementsDialog(vm: GameViewModel) {
  val deeds = vm.deeds
  var kind by remember { mutableStateOf<AchievementKind?>(null) }
  ModalFrame(vm::closeModal) {
    BoxWithConstraints {
      val narrow = maxWidth < NARROW_MODAL
      Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          GlyphIcon(Glyph.TROPHY, TrophyGold, 32.dp)
          Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Text("Achievements", color = TrophyGold, fontFamily = MedievalFont, fontSize = 18.sp, lineHeight = 21.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
              Text("${deeds.earned} / ${Achievement.entries.size} unlocked", color = Palette.Parchment, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            }
            Spacer(Modifier.height(4.dp))
            Bar(deeds.earned.toFloat() / Achievement.entries.size, deeds.earned == Achievement.entries.size, 7.dp, Modifier.fillMaxWidth())
          }
          CloseButton(vm::closeModal)
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (narrow) 3.dp else 5.dp)) {
          (listOf<AchievementKind?>(null) + AchievementKind.entries).forEach { k ->
            val name = if (k == null) "All" else if (this@BoxWithConstraints.maxWidth < 760.dp) k.short else k.label
            TabChip(
              name, k == kind, horizontalPadding = if (narrow) 1.dp else 10.dp, fontSize = if (narrow) 11.sp else 12.sp,
              modifier = (if (narrow) Modifier.weight(name.length + 3f) else Modifier).spot("kind${k?.name ?: "ALL"}"),
            ) { kind = k }
          }
        }
        Spacer(Modifier.height(6.dp))
        val shown = Achievement.entries.filter { kind == null || it.kind == kind }
        key(kind) {
          Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            shown.chunked(if (narrow) 1 else 2).forEach { row ->
              Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { AchievementCard(it, deeds, Modifier.weight(1f)) }
                if (!narrow && row.size == 1) Spacer(Modifier.weight(1f))
              }
            }
            Text("Shared by every hero on this account. What a deleted hero did still counts.", color = Palette.ParchmentDark, fontSize = 11.sp, lineHeight = 14.sp)
          }
        }
      }
    }
  }
}

@Composable
private fun AchievementCard(a: Achievement, deeds: Deeds, modifier: Modifier) {
  val done = a.done(deeds)
  val now = a.progress(deeds)
  val shape = RoundedCornerShape(10.dp)
  Row(
    modifier.clip(shape).background(if (done) Color(0xFF33290F) else Color(0xFF2A1C10)).border(1.5.dp, if (done) TrophyGold else Color(0xFF6B5A40), shape).padding(8.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp),
  ) {
    GlyphIcon(if (done) Glyph.TROPHY else Glyph.LOCK, if (done) TrophyGold else Color(0xFF8A7A5A), 26.dp)
    Column(Modifier.weight(1f)) {
      Text(
        a.title, color = if (done) TrophyGold else Palette.Parchment, fontFamily = MedievalFont, fontSize = 14.sp, lineHeight = 17.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false,
        overflow = TextOverflow.Ellipsis,
      )
      Text(a.text, color = Palette.ParchmentDark, fontSize = 11.sp, lineHeight = 14.sp, minLines = 2, maxLines = 3, overflow = TextOverflow.Ellipsis)
      if (a == Achievement.FOUR_CROWNS) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        HeroClass.entries.forEach { c ->
          val has = done || c.name in deeds.classes
          GlyphText((if (has) "✔ " else "○ ") + c.title, color = if (has) Palette.Good else Palette.ParchmentDark, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, softWrap = false)
        }
      }
      Spacer(Modifier.height(4.dp))
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Bar(now.toFloat() / a.goal, done, 7.dp, Modifier.weight(1f))
        Text("$now/${a.goal}", color = if (done) Palette.Good else Palette.Parchment, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
      }
    }
  }
}
