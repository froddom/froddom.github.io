package com.example.froddom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.froddom.domain.ClassBaseMode
import com.example.froddom.domain.ClassBases
import com.example.froddom.domain.LootFilter
import com.example.froddom.domain.MinRarity
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.SlotGroup
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette

private val FilterGold = Color(0xFFFFC53D)
private val CardBg = Color(0xFF241A10)
private val RowBg = Color(0xFF2E2216)

/**
 * Session 14 Loot Filter pane (Torchlight: Infinite / Undecember style), opened from the HUD's 🔍 button or the Bag's
 * filter chip. Every change applies at once (the game is paused while it is open) and is saved with the hero.
 */
@Composable
fun LootFilterDialog(vm: GameViewModel) {
  @Suppress("UNUSED_VARIABLE") val v = vm.heroVersion
  val g = vm.engine ?: return
  val hero = g.hero
  val f = hero.lootFilter
  val set: (LootFilter) -> Unit = vm::setLootFilter
  Box(
    Modifier.fillMaxSize().background(Color(0x99000000))
      .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
      .windowInsetsPadding(WindowInsets.safeDrawing).padding(8.dp),
    contentAlignment = Alignment.Center,
  ) {
    BoxWithConstraints(Modifier.widthIn(max = 700.dp).fillMaxWidth()) {
      val wide = maxWidth >= 560.dp
      Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CardBg)
          .border(3.dp, FilterGold, RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          GlyphText("🔍", fontSize = 20.sp, maxLines = 1, softWrap = false)
          Spacer(Modifier.width(6.dp))
          Column(Modifier.weight(1f)) {
            Text(
              "Loot Filter", color = FilterGold, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 19.sp,
              lineHeight = 21.sp, maxLines = 1, softWrap = false,
            )
            val ground = g.drops.filter { it.item != null }
            val hidden = ground.count { !g.lootVisible(it) }
            Text(
              "Hidden gear stays on the ground · gear on the ground: ${ground.size - hidden} shown, $hidden hidden",
              color = Palette.ParchmentDark, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, softWrap = false,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Spacer(Modifier.width(6.dp))
          SmallPill("Reset", enabled = f.active) { set(LootFilter()) }
          Spacer(Modifier.width(6.dp))
          CloseButton(vm::closeModal)
        }
        Spacer(Modifier.height(6.dp))
        val left: @Composable ColumnScope.() -> Unit = {
          FilterRow("Minimum Rarity") {
            Segmented(MinRarity.entries.map { it.label }, f.minRarity.ordinal, colors = listOf(Rarity.NORMAL, Rarity.MAGIC, Rarity.RARE).map { Color(it.color) }) {
              set(f.copy(minRarity = MinRarity.entries[it]))
            }
          }
          FilterRow("Minimum Item Level") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
              SmallPill("−5", enabled = f.minItemLevel > 0) { set(f.withMinItemLevel(f.minItemLevel - 5)) }
              SmallPill("−", enabled = f.minItemLevel > 0) { set(f.withMinItemLevel(f.minItemLevel - 1)) }
              Text(
                if (f.minItemLevel == 0) "Off" else "iLvl ${f.minItemLevel}+", color = if (f.minItemLevel == 0) Palette.ParchmentDark else FilterGold,
                fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 15.sp, lineHeight = 17.sp, textAlign = TextAlign.Center,
                maxLines = 1, softWrap = false, modifier = Modifier.width(74.dp),
              )
              SmallPill("+", enabled = f.minItemLevel < LootFilter.MAX_ITEM_LEVEL) { set(f.withMinItemLevel(f.minItemLevel + 1)) }
              SmallPill("+5", enabled = f.minItemLevel < LootFilter.MAX_ITEM_LEVEL) { set(f.withMinItemLevel(f.minItemLevel + 5)) }
            }
          }
          val preferred = ClassBases.preferred(hero.heroClass)
          FilterRow("${hero.heroClass.title} Bases") {
            Segmented(ClassBaseMode.entries.map { it.label }, f.classBases.ordinal) { set(f.copy(classBases = ClassBaseMode.entries[it])) }
            GlyphText(
              "★ " + preferred.joinToString(" · ") { it.name }, color = FilterGold, fontSize = 10.sp, lineHeight = 12.sp,
              maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp),
            )
            Text(
              when (f.classBases) {
                ClassBaseMode.OFF -> "Your class's signature bases follow the rules above."
                ClassBaseMode.HIGHLIGHT -> "Always shown, with a gold star on the ground."
                ClassBaseMode.ONLY -> "Starred, and other weapons & helms are hidden."
              },
              color = Palette.ParchmentDark, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
            )
          }
        }
        val right: @Composable ColumnScope.() -> Unit = {
          FilterRow("Slots", trailing = {
            SmallPill("All", enabled = f.slots.size < SlotGroup.entries.size) { set(f.copy(slots = SlotGroup.entries.toSet())) }
            Spacer(Modifier.width(4.dp))
            SmallPill("None", enabled = f.slots.isNotEmpty()) { set(f.copy(slots = emptySet())) }
          }) {
            // Session 25: Weapon and Off-Hand side by side on the first row, then the armour and jewellery groups.
            SlotGroupRows.forEach { row ->
              Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                row.forEach { grp -> SlotToggle(grp, grp in f.slots, Modifier.weight(1f)) { set(f.toggle(grp)) } }
              }
            }
          }
          FilterRow("Always Shown") {
            listOf("Set" to Color(Rarity.SET.color), "Relic" to Color(Rarity.RELIC.color), "Crafting Orbs" to Color(0xFF7FE6FF), "Quest Items" to Color(0xFFE8C9A0))
              .let { SafeRow(it) }
            Spacer(Modifier.height(3.dp))
            SafeRow(listOf("Rare Bases" to StarTeal, "Forge Shards" to Color(0xFF9FD8FF), "Gold" to FilterGold))
          }
        }
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
          if (wide) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Column(Modifier.weight(1.05f), content = left)
              Column(Modifier.weight(1f), content = right)
            }
          } else {
            left()
            right()
          }
        }
      }
    }
  }
}

@Composable
private fun FilterRow(title: String, trailing: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
  Column(
    Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(10.dp)).background(RowBg)
      .border(1.dp, Color(0xFF6B5A40), RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 5.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        title, color = Palette.Parchment, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 13.sp, lineHeight = 15.sp,
        maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
      )
      trailing?.invoke()
    }
    Spacer(Modifier.height(4.dp))
    content()
  }
}

/** A row of equal pills, one selected (e.g. All · Magic+ · Rare+); [colors] tint each label. */
@Composable
private fun Segmented(options: List<String>, selected: Int, colors: List<Color>? = null, onPick: (Int) -> Unit) {
  Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
    options.forEachIndexed { i, label ->
      val on = i == selected
      val shape = RoundedCornerShape(9.dp)
      Box(
        Modifier.weight(1f).clip(shape).background(if (on) Color(0xFF5A4220) else Palette.LeatherDark)
          .border(if (on) 2.dp else 1.dp, if (on) FilterGold else Palette.Ink, shape).clickable { onPick(i) }.padding(vertical = 6.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          (if (on) "● " else "") + label, color = colors?.getOrNull(i) ?: (if (on) FilterGold else Palette.Parchment),
          fontWeight = FontWeight.Black, fontSize = 12.sp, lineHeight = 14.sp, maxLines = 1, softWrap = false,
        )
      }
    }
  }
}

@Composable
private fun SlotToggle(group: SlotGroup, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
  val shape = RoundedCornerShape(9.dp)
  Row(
    modifier.clip(shape).background(if (on) Color(0xFF3A5A2A) else Palette.LeatherDark)
      .border(if (on) 2.dp else 1.dp, if (on) Palette.Good else Palette.Ink, shape).clickable(onClick = onClick)
      .padding(horizontal = 5.dp, vertical = 5.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
  ) {
    Text(group.icon, fontSize = 13.sp, lineHeight = 15.sp, maxLines = 1, softWrap = false)
    Spacer(Modifier.width(3.dp))
    Text(
      group.label, color = if (on) Palette.Parchment else Color(0xFF9A8A6A), fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 13.sp,
      maxLines = 1, softWrap = false, overflow = TextOverflow.Clip,
    )
  }
}

@Composable
private fun SafeRow(items: List<Pair<String, Color>>) {
  Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
    items.forEach { (label, col) ->
      Box(
        Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFF1A2414)).border(1.dp, col, RoundedCornerShape(8.dp))
          .padding(horizontal = 6.dp, vertical = 2.dp),
      ) { GlyphText("✓ $label", color = col, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) }
    }
  }
}

@Composable
private fun SmallPill(text: String, enabled: Boolean = true, onClick: () -> Unit) {
  val shape = RoundedCornerShape(8.dp)
  Box(
    Modifier.clip(shape).background(if (enabled) Palette.Leather else Color(0xFF3A3024)).border(1.5.dp, Palette.Ink, shape)
      .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 9.dp, vertical = 4.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text, color = if (enabled) Palette.Parchment else Color(0xFF8A7A5A), fontWeight = FontWeight.Black, fontSize = 12.sp, lineHeight = 14.sp,
      maxLines = 1, softWrap = false,
    )
  }
}

/** Session 25: the slot toggles' rows: the two hands together, then three per row. */
private val SlotGroupRows: List<List<SlotGroup>> =
  listOf(listOf(SlotGroup.WEAPONS, SlotGroup.OFF_HAND)) + SlotGroup.entries.filter { it != SlotGroup.WEAPONS && it != SlotGroup.OFF_HAND }.chunked(3)
