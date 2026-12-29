package com.example.froddom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.froddom.domain.CrownRunes
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.JewelSocket
import com.example.froddom.domain.RunePlace
import com.example.froddom.domain.RuneSwap
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette

/*
 * Session 104: Crown-Runes held against each other: the comparison on a rune's card in the Pack and the stash, and the lines of what a swap gains and loses, which the Passive Web shows too.
 */

/** What a swap changes: gains green, losses red, and what the two amplify. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RuneDelta(hero: HeroState, socket: JewelSocket, item: Item, modifier: Modifier = Modifier) {
  val lines = RuneSwap.delta(hero, socket, item).lines()
  FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    if (lines.isEmpty()) DeltaText("No change", Palette.ParchmentDark)
    lines.forEach { DeltaText(it.text, if (it.value > 0) Palette.Good else Palette.Bad) }
  }
}

@Composable
private fun DeltaText(text: String, color: Color) = Text(text, color = color, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)

/** [picked] beside the rune in [socket], or above it with [stacked]; the arrows go round the [sockets]. */
@Composable
internal fun RuneComparison(hero: HeroState, picked: Item, socket: JewelSocket?, sockets: List<JewelSocket>, stacked: Boolean, modifier: Modifier = Modifier, onSocket: (JewelSocket) -> Unit) {
  Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
    Text("Socketed Jewel Comparison", color = Palette.Gold, fontFamily = MedievalFont, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    if (socket == null) {
      Text(RuneSwap.NO_SOCKET, color = Color(0xFFE8907A), fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold)
      return@Column
    }
    val at = sockets.indexOf(socket)
    fun turn(by: Int) = onSocket(sockets[(at + by + sockets.size) % sockets.size])
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      if (sockets.size > 1) WebPill("<", modifier = Modifier.spot("socketBefore")) { turn(-1) }
      Text(
        socket.node.name + if (sockets.size > 1) " ${at + 1}/${sockets.size}" else "", Modifier.weight(1f), color = Color(socket.node.branch.color), fontSize = 12.sp, lineHeight = 15.sp,
        fontWeight = FontWeight.Black, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
      )
      if (sockets.size > 1) WebPill(">", modifier = Modifier.spot("socketNext")) { turn(1) }
    }
    Text(if (hero.runes[socket.id] == null) "If set there:" else "If swapped:", color = Palette.ParchmentDark, fontSize = 11.sp, lineHeight = 13.sp)
    RuneDelta(hero, socket, picked)
    val old = hero.runes[socket.id]
    if (stacked) { RuneCard("This rune", hero, socket, picked, Modifier.fillMaxWidth(), flat = true); RuneCard("Socketed", hero, socket, old, Modifier.fillMaxWidth(), flat = true) }
    else Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { RuneCard("This rune", hero, socket, picked, Modifier.weight(1f)); RuneCard("Socketed", hero, socket, old, Modifier.weight(1f)) }
  }
}

/** One side of the comparison: everything [item] gives in [socket], line by line, or with [flat] several to a line, so that both cards are in sight one above the other. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RuneCard(heading: String, hero: HeroState, socket: JewelSocket, item: Item?, modifier: Modifier, flat: Boolean = false) {
  val shape = RoundedCornerShape(8.dp)
  Column(modifier.clip(shape).background(Color(0xFF20150C)).border(1.dp, item?.let { Color(it.rarity.color) }?.copy(alpha = 0.7f) ?: Color(0xFF6B5A40), shape).padding(6.dp)) {
    @Composable fun line(text: String, color: Color, bold: Boolean = true) =
      Text(text, color = color, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    if (flat && item != null) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        line("$heading:", Palette.ParchmentDark, bold = false)
        item.rune?.let { RuneIcon(it, Modifier.size(18.dp)) }
        line("${item.name.removeSuffix(" Crown-Rune")} · iLvl ${item.itemLevel} · +${item.amplify}%", Color(item.rarity.color))
      }
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item.stats.lines().forEach { line(it.text, Palette.Parchment) }
        CrownRunes.amplified(socket, item, hero.passives, hero.passiveRanks).lines().forEach { line(it.text, Color(0xFFBFD2FF)) }
      }
      return@Column
    }
    line(heading, Palette.ParchmentDark, bold = false)
    if (item == null) { line("Empty socket", Palette.Parchment); return@Column }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      item.rune?.let { RuneIcon(it, Modifier.size(22.dp)) }
      line(item.name.removeSuffix(" Crown-Rune"), Color(item.rarity.color))
    }
    line("iLvl ${item.itemLevel} · amplifies ${item.amplify}%", Palette.ParchmentDark, bold = false)
    item.stats.lines().forEach { line(it.text, Palette.Parchment) }
    val reach = CrownRunes.amplified(socket, item, hero.passives, hero.passiveRanks).lines()
    if (reach.isNotEmpty()) line("From passives in reach:", Palette.ParchmentDark, bold = false)
    reach.forEach { line(it.text, Color(0xFFBFD2FF)) }
  }
}

/** The socket a rune's card compares with: the one last turned to for that very rune, else the weakest. */
internal data class ComparedAt(val item: Long, val socketId: String)

internal fun List<JewelSocket>.chosen(at: ComparedAt?, item: Item): JewelSocket? = firstOrNull { at?.item == item.id && it.id == at.socketId } ?: firstOrNull()

/** The button under the comparison. What stands in the way is on it: toasts lie under these dialogs. [onSwapped] gets the rune that came out. */
@Composable
internal fun SwapButton(vm: GameViewModel, hero: HeroState, socket: JewelSocket?, place: RunePlace, modifier: Modifier, onSwapped: (Item?) -> Unit) {
  val blocker = if (socket == null) "No open Jewel Socket" else vm.runeBlocker(socket.id, place)
  val out = socket?.let { hero.runes[it.id] }
  ParchmentButton(blocker ?: if (out == null) "Set in Socket" else "Swap into Socket", { if (socket != null && vm.swapRune(socket.id, place)) onSwapped(out) }, modifier.spot("swapRune"), primary = blocker == null, enabled = blocker == null)
}
