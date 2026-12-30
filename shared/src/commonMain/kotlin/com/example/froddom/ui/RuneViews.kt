package com.example.froddom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.JewelSocket
import com.example.froddom.domain.RunePlace
import com.example.froddom.domain.RuneSwap
import com.example.froddom.domain.StatKind
import com.example.froddom.domain.StatLine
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

/** One stat of a card: what the jewel gives of it in all, and what the swap changes, written where it is told: on the picked jewel's card, or on the set one's if the picked has none of it. */
internal data class JewelLine(val text: String, val change: Int = 0, val percent: Boolean = false) {
  val changeText: String get() = if (change == 0) "" else (if (change > 0) "+" else "") + change + if (percent) "%" else ""
}

/** One of the two cards; an empty socket has no [item]. */
internal data class JewelCard(val heading: String, val item: Item?, val lines: List<JewelLine>) {
  val about: String? get() = item?.let { "iLvl ${it.itemLevel} · amplifies ${it.amplify}%" }
}

/** Session 109: all that the comparison writes, worked out apart from its drawing. [place] is "Socket 1/2", or null with only one to compare with. */
internal data class JewelComparison(val socketName: String, val place: String?, val socketed: JewelCard, val selected: JewelCard)

/** [picked] against what is in [socket]. Each line is the jewel's own stat and its share of the passives in reach together, so the changes on the two cards are exactly the swap's ([RuneSwap.delta]). */
internal fun jewelComparison(hero: HeroState, picked: Item, socket: JewelSocket, sockets: List<JewelSocket>): JewelComparison {
  val old = hero.runes[socket.id]
  val had = RuneSwap.gives(hero, socket, old)
  val gets = RuneSwap.gives(hero, socket, picked)
  val both = StatKind.entries.map { Triple(it, it.of(had), it.of(gets)) }
  return JewelComparison(
    socket.node.name, if (sockets.size > 1) "Socket ${sockets.indexOf(socket) + 1}/${sockets.size}" else null,
    JewelCard("Socketed", old, both.filter { it.second != 0 }.map { (k, was, now) -> JewelLine(StatLine(k, was).text, if (now == 0) -was else 0, k.percent) }),
    JewelCard("Selected", picked, both.filter { it.third != 0 }.map { (k, was, now) -> JewelLine(StatLine(k, now).text, now - was, k.percent) }),
  )
}

/** [picked] beside the rune in [socket]; the arrows go round the [sockets]. [low], on a phone held sideways, the arrows stand beside the title and the socket is named on its card, or the last stats would be out of sight. */
@Composable
internal fun RuneComparison(hero: HeroState, picked: Item, socket: JewelSocket?, sockets: List<JewelSocket>, low: Boolean, modifier: Modifier = Modifier, onSocket: (JewelSocket) -> Unit) {
  Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(if (low) 4.dp else 5.dp)) {
    val title = @Composable { m: Modifier ->
      Text("Socketed Jewel Comparison", m, color = Palette.Gold, fontFamily = MedievalFont, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
    if (!low || socket == null) title(Modifier)
    if (socket == null) {
      Text(RuneSwap.NO_SOCKET, color = Color(0xFFE8907A), fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold)
      return@Column
    }
    val now = jewelComparison(hero, picked, socket, sockets)
    fun turn(by: Int) = onSocket(sockets[(sockets.indexOf(socket) + by + sockets.size) % sockets.size])
    @Composable fun name(text: String, color: Color, m: Modifier) = Text(text, m, color = color, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      if (low) title(Modifier.weight(1f)) else name(now.socketName, Color(socket.node.branch.color), Modifier.weight(1f))
      if (now.place != null) {
        WebPill("<", modifier = Modifier.spot("socketBefore")) { turn(-1) }
        name(if (low) now.place.removePrefix("Socket ") else now.place, Palette.Parchment, Modifier)
        WebPill(">", modifier = Modifier.spot("socketNext")) { turn(1) }
      }
    }
    // As tall as each other, whichever has more to say.
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
      JewelCardView(if (low) now.socketed.copy(heading = "${now.socketed.heading} · ${now.socketName.removeSuffix(" Socket")}") else now.socketed, low, Modifier.weight(1f).fillMaxHeight())
      JewelCardView(now.selected, low, Modifier.weight(1f).fillMaxHeight())
    }
    if (!low) Text("Stats include the passives in reach.", color = Palette.ParchmentDark, fontSize = 10.sp, lineHeight = 12.sp)
  }
}

/** A stat too long for its half of the panel goes on to a second line: nothing is cut off. */
@Composable
private fun JewelCardView(card: JewelCard, low: Boolean, modifier: Modifier) {
  val shape = RoundedCornerShape(8.dp)
  val item = card.item
  val small = if (low) 12.sp else 13.sp
  Column(modifier.clip(shape).background(Color(0xFF20150C)).border(1.dp, item?.let { Color(it.rarity.color) }?.copy(alpha = 0.7f) ?: Color(0xFF6B5A40), shape).padding(horizontal = 6.dp, vertical = if (low) 2.dp else 5.dp)) {
    Text(card.heading, color = Palette.ParchmentDark, fontSize = 11.sp, lineHeight = small, maxLines = 1, softWrap = false)
    if (item == null) { Text("Empty socket", color = Palette.Parchment, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold); return@Column }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      item.rune?.let { RuneIcon(it, Modifier.size(if (low) 16.dp else 20.dp)) }
      Text(item.name.removeSuffix(" Crown-Rune"), color = Color(item.rarity.color), fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Black)
    }
    Text(card.about!!, color = Palette.ParchmentDark, fontSize = 10.sp, lineHeight = small)
    val tall = if (low) 13.sp else 14.sp
    card.lines.forEach { l ->
      Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(l.text, Modifier.weight(1f), color = Palette.Parchment, fontSize = 11.sp, lineHeight = tall, fontWeight = FontWeight.Bold)
        if (l.change != 0) Text(l.changeText, color = if (l.change > 0) Palette.Good else Palette.Bad, fontSize = 11.sp, lineHeight = tall, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
      }
    }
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
