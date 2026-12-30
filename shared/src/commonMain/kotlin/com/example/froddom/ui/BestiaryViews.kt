package com.example.froddom.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.froddom.domain.HeroState
import com.example.froddom.engine.Bestiary
import com.example.froddom.engine.BestiaryChapter
import com.example.froddom.engine.BestiaryEntry
import com.example.froddom.engine.BestiaryKind
import com.example.froddom.engine.SpriteFrame
import com.example.froddom.engine.SpritePose
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette

/** A creature nobody has beaten yet: its outline, filled with dark ink. */
private val Silhouette = ColorFilter.tint(Color(0xFF0E0906))

private fun kindColor(k: BestiaryKind): Color = when (k) {
  BestiaryKind.WANDERER -> StarTeal
  BestiaryKind.BOSS -> Color(0xFFFF8C1A)
  BestiaryKind.GUARDIAN -> Color(0xFFC48CFF)
  BestiaryKind.PINNACLE -> Color(0xFFFFD76A)
  BestiaryKind.WARDEN, BestiaryKind.GATEKEEPER -> Color(0xFFFFD23A)
  BestiaryKind.CREATURE -> Palette.Parchment
}

/**
 * Session 35: the Journal's Bestiary & Trophy Codex. Every creature by region on the left (dark outlines until first beaten), the chosen
 * one's page on the right (under the list on an upright phone): its portrait, where it lives, how many this hero has slain, what it alone gives up and a lore note.
 */
@Composable
internal fun BestiaryTab(hero: HeroState) {
  var pick by remember { mutableStateOf(Bestiary.entries.first().type) }
  val found = Bestiary.discoveredCount(hero)
  BoxWithConstraints(Modifier.fillMaxSize()) {
    val compact = maxWidth < 700.dp
    val columns = if (compact) 4 else 6
    val list: @Composable ColumnScope.() -> Unit = {
      SectionTitle("Bestiary · $found / ${Bestiary.entries.size} discovered")
      Spacer(Modifier.height(4.dp))
      val rows = rememberLazyListState()
      LazyColumn(Modifier.fillMaxSize().padScroll(rows), state = rows, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        BestiaryChapter.entries.forEach { ch ->
          val pages = Bestiary.entries.filter { it.chapter == ch }
          item(key = ch.name) { ChapterHeading(ch, pages.count { Bestiary.discovered(hero, it.type) }, pages.size) }
          pages.chunked(columns).forEachIndexed { i, row ->
            item(key = "${ch.name}-$i") {
              Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                row.forEach { e -> BestiaryCard(e, Bestiary.kills(hero, e.type), e.type == pick, Modifier.weight(1f)) { pick = e.type } }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
              }
            }
          }
        }
      }
    }
    val page: @Composable ColumnScope.() -> Unit = {
      val entry = Bestiary.of(pick)!!
      key(pick) { Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { BestiaryPage(entry, Bestiary.kills(hero, pick), compact) } }
    }
    // Session 81: on an upright phone the page stands under the list (beside it, the cards were 20 dp wide).
    if (maxWidth < NARROW_MODAL) {
      Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionBox(Modifier.fillMaxWidth().weight(1f), content = list)
        SectionBox(Modifier.fillMaxWidth().weight(0.85f), content = page)
      }
    } else {
      Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionBox(Modifier.weight(1f).fillMaxHeight(), content = list)
        SectionBox(Modifier.width(if (compact) 214.dp else 280.dp).fillMaxHeight(), content = page)
      }
    }
  }
}

@Composable
private fun ChapterHeading(ch: BestiaryChapter, found: Int, of: Int) {
  Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(
      ch.title, color = if (ch == BestiaryChapter.WANDERERS) StarTeal else Palette.Gold, fontFamily = MedievalFont, fontWeight = FontWeight.Bold, fontSize = 12.sp,
      lineHeight = 14.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
    )
    Text("$found/$of", color = if (found == of) Palette.Good else Palette.ParchmentDark, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1, softWrap = false)
  }
}

@Composable
private fun BestiaryCard(e: BestiaryEntry, kills: Int, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
  val known = kills > 0
  val shape = RoundedCornerShape(8.dp)
  val rim = if (selected) Color.White else if (known) kindColor(e.kind).copy(alpha = 0.75f) else Color(0xFF6B5A40)
  Column(
    modifier.clip(shape).background(if (selected) Color(0xFF5A4020) else Color(0xFF3A2A18)).border(if (selected) 2.dp else 1.dp, rim, shape)
      .clickable(onClick = onClick).padding(horizontal = 3.dp, vertical = 4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    BestiaryFigure(e, known, Modifier.fillMaxWidth().height(50.dp))
    Text(
      if (known) e.type.displayName.substringBefore(',') else Bestiary.UNKNOWN, color = if (known) Palette.Parchment else Color(0xFF8A7A5A), fontSize = 9.sp, lineHeight = 11.sp,
      fontWeight = FontWeight.Bold, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
    )
    Text(
      if (known) "Slain $kills" else " ", color = Palette.ParchmentDark, fontSize = 8.sp, lineHeight = 10.sp, maxLines = 1, softWrap = false,
    )
  }
}

@Composable
private fun BestiaryPage(e: BestiaryEntry, kills: Int, compact: Boolean) {
  val known = kills > 0
  val tint = kindColor(e.kind)
  Box(
    Modifier.fillMaxWidth().height(if (compact) 104.dp else 130.dp).clip(RoundedCornerShape(8.dp)).background(if (known) Color(0xFF4A5A38) else Color(0xFF4A3D2A)),
    contentAlignment = Alignment.Center,
  ) { BestiaryFigure(e, known, Modifier.fillMaxSize().padding(6.dp)) }
  Spacer(Modifier.height(5.dp))
  Text(
    if (known) e.type.displayName else Bestiary.UNKNOWN, color = if (known) tint else Palette.ParchmentDark, fontFamily = MedievalFont, fontWeight = FontWeight.Black,
    fontSize = 15.sp, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
  )
  if (!known) {
    Text(
      if (e.kind == BestiaryKind.WANDERER) "A shape drawn from fireside tales. They say it rests in clearings far from the road, and seldom." else "This page is still blank. Defeat the creature to ink it in.",
      color = Palette.ParchmentDark, fontSize = 12.sp, lineHeight = 15.sp, fontStyle = FontStyle.Italic,
    )
    return
  }
  Text(e.kind.label, color = tint, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
  Spacer(Modifier.height(4.dp))
  Fact("Region", e.region)
  Fact("Level", "${e.type.level}")
  Fact("Slain", "$kills")
  Spacer(Modifier.height(4.dp))
  GlyphText(if (e.kind == BestiaryKind.WANDERER) "✦ Exclusive drop" else "Drops", color = if (e.kind == BestiaryKind.WANDERER) StarTeal else Palette.Gold, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
  Text(e.drop, color = Palette.Parchment, fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold)
  Spacer(Modifier.height(6.dp))
  Text("“${e.lore}”", color = Color(0xFFE8C9A0), fontSize = 12.sp, lineHeight = 15.sp, fontStyle = FontStyle.Italic)
}

@Composable
private fun Fact(label: String, value: String) {
  Row {
    Text(label, color = Palette.ParchmentDark, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, softWrap = false, modifier = Modifier.width(48.dp))
    Text(value, color = Palette.Parchment, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
  }
}

/** The creature's own sprite standing still, whole within the box: inked in if [known], else a dark outline. Redrawn only when the sprites load. */
@Composable
private fun BestiaryFigure(e: BestiaryEntry, known: Boolean, modifier: Modifier) {
  val id = CreatureArt.of(e.type).sprite
  Canvas(modifier) {
    val m = SpriteManifest.frames[id.frameName(SpritePose.IDLE)] ?: return@Canvas
    // Sheet px → screen px, so the whole frame fits whatever its shape; [unit] is then px per tile for drawSprite.
    val s = minOf(size.width / m.width, size.height / m.height)
    val unit = s * m.bodyHeight / id.heightTiles
    val feet = Offset(size.width / 2f + (m.anchorX - m.width / 2f) * s, size.height / 2f + (m.anchorY - m.height / 2f) * s)
    drawSprite(id, SpriteFrame(SpritePose.IDLE, facingRight = true), feet, unit, colorFilter = if (known) null else Silhouette)
  }
}
