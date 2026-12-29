package com.example.froddom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.froddom.domain.Item
import com.example.froddom.domain.Apex
import com.example.froddom.domain.MapSynthesis
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RiftCrests
import com.example.froddom.domain.Rifts
import com.example.froddom.domain.StarChart
import com.example.froddom.domain.StarOffering
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette

/*
 * Session 97: the endgame guide: three cards on what feeds what, over the Rift Stone's dialog or the Star Chart. It opens by itself once, at the first of the two a hero
 * comes to past Aurelion, and from the "?" in either header after that.
 */

/** One card: its title, its colour and its lines. */
internal class GuideCard(val title: String, val color: Color, val lines: List<String>)

internal val GuideCards: List<GuideCard> = listOf(
  GuideCard(
    "Rifts & Map Juice", Color(0xFFE6C8FF), listOf(
      "Rift Tiers ${RiftCrests.TIERS.first}–${RiftCrests.TIERS.last} each use up a Rift Crest. Tiers 1–${Rifts.GATE_TIER} are free.",
      "Orbs add modifiers to a Crest or a Star-Lens. The more, and the deadlier, the better it pays.",
      "Map Juice (J) is the share that goes to maps: how likely the Guardian is to leave a Crest or a Lens, and how often it is a tier higher.",
      "Plain maps run dry, and high tiers yield fewer maps. Work a map before you open it.",
      "An Orb of Starfall seals a Rare map for good: more modifiers, a higher tier, more Juice, or the Void.",
    ),
  ),
  GuideCard(
    "Visions & The Star Chart", Color(0xFFFFE08A), listOf(
      "A Star-Lens opens the Vision it names. Its Guardian's fall lights that star, and the way to those it is joined to.",
      "Lenses found in a Vision favour the dark stars joined to it.",
      "A star adds +0.8% Map Drops (all ${StarChart.visions.size}: +54.4%), in Rifts too, once completed Plain in Tiers 1–3, Magic in 4–7 or Rare in 8–15.",
      "At 20, 40 and 60 lit stars you may attune one more of them. Lenses show an attuned star three times as often.",
      "Fell all six realm Guardians, or light ${Apex.STARS} stars, and the Celestial Apex opens at the heart of the chart. It takes an ${Apex.KEY}.",
    ),
  ),
  GuideCard(
    "Star-Offerings & ${MapSynthesis.COST}-for-1 Synthesis", Color(0xFF9CC4FF), listOf(
      "Guardians and Named Rares sometimes leave a Star-Offering. They have a pouch of their own and take no bag room.",
      "Set up to ${StarOffering.SOCKETS} different ones beside the lens in the Astrolabe Tray. They are used up as the Vision opens.",
      "${MapSynthesis.COST} Crests of one tier make a Crest of the next, at the Rift Stone. ${MapSynthesis.COST} Lenses do the same at the Astrolabe.",
      "The plainest are used first, and what comes out is Normal.",
    ),
  ),
)

@Composable
fun EndgameGuideDialog(vm: GameViewModel) {
  Box(
    Modifier.fillMaxSize().background(Color(0xD902030C)).modalScrim(vm::closeModal).windowInsetsPadding(WindowInsets.safeDrawing).padding(10.dp),
    contentAlignment = Alignment.Center,
  ) {
    val frame = RoundedCornerShape(16.dp)
    BoxWithConstraints(Modifier.widthIn(max = 940.dp).clip(frame).swallowTaps().background(Color(0xFF12162F)).border(3.dp, Color(0xFFB08A46), frame).padding(12.dp)) {
      val narrow = maxWidth < NARROW_MODAL
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("The Endgame", color = Color(0xFFFFE08A), fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 19.sp, lineHeight = 22.sp, maxLines = 1, softWrap = false)
        Spacer(Modifier.height(8.dp))
        if (narrow) Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          GuideCards.forEachIndexed { i, c -> Card(i, c, Modifier.fillMaxWidth()) }
        } else Row(Modifier.weight(1f, fill = false).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          GuideCards.forEachIndexed { i, c -> Card(i, c, Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState())) }
        }
        Spacer(Modifier.height(10.dp))
        ParchmentButton("Got It", vm::closeModal, Modifier.widthIn(min = 180.dp), primary = true)
      }
    }
  }
}

@Composable
private fun Card(i: Int, card: GuideCard, modifier: Modifier) {
  val shape = RoundedCornerShape(12.dp)
  Column(Modifier.clip(shape).background(Color(0xFF1B2148)).border(1.5.dp, card.color.copy(alpha = 0.6f), shape).then(modifier).padding(10.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      when (i) {
        0 -> CrestIcon(RiftCrests.TIERS.last, Modifier.size(34.dp))
        1 -> LensIcon(Modifier.size(34.dp))
        else -> OfferingIcon(StarOffering.BRAMBLE_WAX, Modifier.size(34.dp))
      }
      Text(card.title, color = card.color, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 15.sp, lineHeight = 18.sp)
    }
    card.lines.forEach { Text(it, color = Palette.Parchment, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 7.dp)) }
  }
}

/** The "?" in the headers of the Rift Stone's dialog and the Star Chart. */
@Composable
fun GuideButton(vm: GameViewModel) = Box(
  Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF3A56C8)).border(2.dp, Palette.Ink, RoundedCornerShape(10.dp)).clickable(onClick = vm::showGuide),
  contentAlignment = Alignment.Center,
) { Text("?", color = Color.White, fontSize = 19.sp, lineHeight = 21.sp, fontFamily = MedievalFont, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false) }

/**
 * Session 97: the 3-for-1 buttons: one for every tier of [ready], with the maps it would use up. Where one of those is Rare it asks for a second tap, as an Exalt does. Nothing
 * at all where there is nothing to combine.
 */
@Composable
fun CombineRow(ready: List<Pair<Int, List<Item>>>, label: (Int) -> String, color: Color, modifier: Modifier = Modifier.fillMaxWidth().padding(top = 5.dp), onUse: (Int) -> Unit) {
  if (ready.isEmpty()) return
  var armed by remember(ready.map { (t, used) -> t to used.map { it.id } }) { mutableStateOf<Int?>(null) }
  Row(modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
    ready.forEach { (tier, used) ->
      val sure = armed == tier
      val shape = RoundedCornerShape(8.dp)
      Box(
        Modifier.clip(shape).background(if (sure) Color(0xFF6A4A10) else Color(0xFF26203C)).border(1.5.dp, if (sure) Palette.Gold else color, shape)
          .clickable { if (!sure && used.any { it.rarity == Rarity.RARE }) armed = tier else { armed = null; onUse(tier) } }.padding(horizontal = 8.dp, vertical = 5.dp),
      ) {
        Text(
          if (sure) "Uses ${used.count { it.rarity == Rarity.RARE }} Rare. Sure?" else label(tier), color = if (sure) Palette.Gold else Palette.Parchment, fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.Black,
          maxLines = 1, softWrap = false,
        )
      }
    }
  }
}
