package com.example.froddom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.example.froddom.domain.Apex
import com.example.froddom.domain.AttunedStars
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.Item
import com.example.froddom.domain.MapSynthesis
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RiftCrests
import com.example.froddom.domain.Rifts
import com.example.froddom.domain.StarChart
import com.example.froddom.domain.StarLenses
import com.example.froddom.domain.StarOffering
import com.example.froddom.domain.StarTier
import com.example.froddom.domain.Vision
import com.example.froddom.domain.VisionRealm
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette
import kotlin.math.cos
import kotlin.math.sin

/*
 * Session 97: the endgame guide, over the Rift Stone's dialog or the Star Chart. It opens by itself once, at the first of the two a hero comes to past Aurelion, and from the "?" in
 * either header after that. Session 104: three pages, each a picture with a few short lines.
 */

@Composable
fun EndgameGuideDialog(vm: GameViewModel) = PagedGuide(vm, GuideCards, onScrim = vm::closeModal, skip = false)

private val RiftLight = Color(0xFFE6C8FF)
private val Offered = Color(0xFF9CC4FF)
private val Pane = Color(0xFF1B2148)
private val PaneEdge = Color(0xFF56639E)
private val RareGold = Color(Rarity.RARE.color)

internal val GuideCards: List<GuideCard> = listOf(
  GuideCard(
    "Shattered Crown Rifts & Upgrading Crests", RiftLight, listOf(
      "Tiers 1–${Rifts.GATE_TIER} are free at the Rift Stone. Tiers ${RiftCrests.TIERS.first}–${RiftCrests.TIERS.last} each use up a Rift Crest.",
      "Orbs add up to ${RiftCrests.MAX_MODS} modifiers. The deadlier they are, the more Map Juice (J), and the more and better maps drop.",
      "${MapSynthesis.COST} Crests of one tier make a Normal one of the next. ${MapSynthesis.COST} Star-Lenses do the same at the Astrolabe.",
    ), GuideBoard::rifts,
  ),
  GuideCard(
    "Visions & The ${StarChart.visions.size}-Star Chart", Color(0xFFFFE08A), listOf(
      "A Star-Lens opens its Vision. Fell the Guardian to light that star and open the way to those joined to it.",
      "Complete a star with a map as rare as its tier asks, and it adds Map Drops everywhere.",
      "At ${AttunedStars.UNLOCKED_AT.dropLast(1).joinToString(", ")} and ${AttunedStars.UNLOCKED_AT.last()} lit stars you may attune one more: its lenses drop ${StarLenses.ATTUNED_WEIGHT} times as often.",
    ), GuideBoard::chart,
  ),
  GuideCard(
    "Star-Offerings, Starfall & The Celestial Apex", Offered, listOf(
      "Set up to ${StarOffering.SOCKETS} different Star-Offerings beside a Star-Lens. They are used up as the Vision opens.",
      "An Orb of Starfall seals a Rare map for good, for better or worse. No orb works on it after that.",
      "Fell all six realm Guardians, or light ${Apex.STARS} stars, and spend an ${Apex.KEY} on the Tier ${Apex.TIER} Celestial Apex.",
    ), GuideBoard::apex,
  ),
)

// ---- 1: where the stations stand, and what becomes of a Crest ----

private fun GuideBoard.rifts() {
  val brass = Color(0xFFB08A46)
  fun station(x: Float, y: Float, astrolabe: Boolean, unit: Float) {
    val tint = if (astrolabe) Offered else RiftLight
    glow(x, y - 14f, 32f, tint, 0.6f)
    if (astrolabe) d.drawAstrolabe(at(x, y), unit * k, 0f, awake = true) else sprite(SpriteId.RIFT_STONE_ACTIVE, x, y, unit)
  }
  // Oakhaven, its stations where the world has them: the square is 18 x 14 tiles.
  panel(4f, 4f, 216f, 128f, Color(0xFF22301C), brass)
  fun oak(x: Float, y: Float) = 14f + (x - 3f) * 10.9f to 34f + (y - 12.5f) * 6.2f
  oak(9f, 24.5f).let { (x, y) -> sprite(SpriteId.VILLAGE_COTTAGE, x - 48f, y + 14f, 13f) }
  oak(18.6f, 24.5f).let { (x, y) -> sprite(SpriteId.VILLAGE_SMITHY, x + 6f, y + 14f, 13f) }
  oak(13f, 20f).let { (x, y) -> glow(x, y, 26f, Palette.Ember, 0.45f); sprite(SpriteId.CAMPFIRE, x, y + 12f, 13f, lit = true) }
  oak(6.9f, 15.3f).let { (x, y) -> station(x, y + 3f, true, 13f); text("Starlight Astrolabe", 10f, y + 23f, Offered, 10f, side = -1) }
  oak(19.8f, 17.4f).let { (x, y) -> station(x - 8f, y - 1f, false, 13f); text("Rift Stone", 212f, y + 9f, RiftLight, 10f, side = 1) }
  text("Oakhaven Watch", 112f, 122f, Palette.Gold, 11.5f, serif = true)
  text("NW", 14f, 13f, Palette.Parchment, 9f); text("NE", 210f, 13f, Palette.Parchment, 9f)
  // The Lee: the two stand side by side.
  panel(226f, 4f, 130f, 128f, Color(0xFF1A2044), brass)
  station(258f, 62f, false, 14f); text("Rift Stone", 258f, 80f, RiftLight, 10f)
  station(324f, 62f, true, 14f); text("Astrolabe", 324f, 80f, Offered, 10f)
  sprite(SpriteId.CAMPFIRE, 291f, 112f, 11f, lit = true)
  text("Astronomer's Lee", 291f, 122f, Palette.Gold, 11.5f, serif = true)
  // A Crest and its orbs.
  panel(4f, 140f, 64f, 106f, Pane, PaneEdge)
  d.drawCrest(CREST, at(36f, 174f), 38f * k)
  text("Normal", 36f, 212f, Palette.Parchment, 11f); text("Crest", 36f, 226f, Palette.Parchment, 11f)
  orb(CraftOrb.TRANSMUTATION, 81f, 170f, 7.5f); orb(CraftOrb.REGAL, 101f, 170f, 7.5f); orb(CraftOrb.EXALT, 121f, 170f, 7.5f)
  arrow(74f, 190f, 128f, 190f)
  text("Orbs", 101f, 205f, Palette.Gold, 11f)
  panel(134f, 140f, 94f, 106f, Color(0xFF332A12), RareGold, stroke = 1.8f)
  d.drawCrest(CREST, at(181f, 170f), 38f * k)
  for (i in 0 until RiftCrests.MAX_MODS) disc(181f + (i - (RiftCrests.MAX_MODS - 1) / 2f) * 10f, 198f, 3f, RareGold)
  text("${RiftCrests.MAX_MODS}-Mod Rare", 181f, 213f, RareGold, 11.5f); text("+ Map Juice J%", 181f, 229f, Palette.Gold, 10f)
  // Three into one.
  panel(238f, 140f, 118f, 106f, Pane, RiftLight)
  for (i in 0 until MapSynthesis.COST) d.drawCrest(CREST, at(255f + i * 17f, 172f), 25f * k)
  arrow(301f, 172f, 315f, 172f)
  d.drawCrest(CREST + 1, at(334f, 172f), 34f * k)
  text("${MapSynthesis.COST} × T$CREST", 272f, 197f, Palette.Parchment, 10f); text("1 × T${CREST + 1}", 332f, 197f, Palette.Parchment, 10f)
  text("${MapSynthesis.COST}-for-1", 297f, 214f, RiftLight, 11.5f); text("Upgrade", 297f, 229f, RiftLight, 11.5f)
}
private const val CREST = 8

// ---- 2: the chart ----

private fun GuideBoard.chart() {
  panel(4f, 4f, 220f, 198f, Color(0xFF0A0E2A), PaneEdge)
  class Dot(val x: Float, val y: Float, val won: StarTier?, val open: Boolean, val v: Vision)
  val sky = StarChart.visions
  val lit = Dot(82f, 122f, StarTier.PLAIN, true, sky[0])
  val attuned = Dot(48f, 48f, StarTier.RARE, true, sky[1])
  val near = listOf(Dot(144f, 78f, null, true, sky[2]), Dot(146f, 156f, null, true, sky[3]))
  val far = listOf(Dot(196f, 38f, null, false, sky[4]), Dot(200f, 118f, null, false, sky[5]))
  beam(attuned.x, attuned.y, lit.x, lit.y, StarGold)
  for (n in near) { beam(lit.x, lit.y, n.x, n.y, Moon) }
  line(near[0].x, near[0].y, far[0].x, far[0].y, PaneEdge); line(near[0].x, near[0].y, far[1].x, far[1].y, PaneEdge); line(near[1].x, near[1].y, far[1].x, far[1].y, PaneEdge)
  for (s in near + far + lit + attuned) d.drawStar(s.v, at(s.x, s.y), 11f * k, s.won, s.open, selected = false, held = false, attuned = s === attuned, time = 0f)
  text("Attuned Star", 76f, 36f, StarGold, 10f, side = -1); text("${StarLenses.ATTUNED_WEIGHT}× lens drops", 76f, 50f, Moon, 10f, side = -1)
  text("Lit", 82f, 146f, StarGold, 11f)
  text("Now open", 144f, 102f, Moon, 10f); text("Now open", 146f, 180f, Moon, 10f)
  text("Dark", 196f, 60f, Faint, 10f); text("Dark", 200f, 140f, Faint, 10f)
  text("Complete with", 293f, 14f, Palette.Parchment, 11f)
  for ((i, t) in StarTier.entries.withIndex()) {
    val y = 26f + i * 40f
    val c = tierColor(t)
    panel(232f, y, 124f, 34f, Pane, c)
    glow(248f, y + 17f, 14f, c, 0.7f); disc(248f, y + 17f, 6f, c)
    text(t.name.lowercase().replaceFirstChar { it.uppercase() }, 263f, y + 11f, c, 11f, side = -1)
    text("Tiers " + listOf("1–3", "4–7", "8–15")[i], 263f, y + 24f, Palette.Parchment, 10f, side = -1)
  }
  text("+0.8% Map Drops", 293f, 162f, Palette.Gold, 11f); text("for each such star", 293f, 177f, Palette.Parchment, 10f)
  panel(4f, 210f, 352f, 36f, Color(0xFF332A12), StarGold)
  text("All ${sky.size} stars: +54.4% Map Drops, in Rifts too", 180f, 228f, StarGold, 12f)
}

// ---- 3: the tray, the seal and the last fight ----

private fun GuideBoard.apex() {
  panel(4f, 4f, 214f, 108f, Pane, Offered)
  text("Astrolabe Tray", 111f, 17f, Offered, 12f, serif = true)
  fun socket(x: Float, edge: Color) { glow(x, 54f, 26f, edge, 0.35f); panel(x - 20f, 34f, 40f, 40f, Color(0xFF0B0F24), edge, stroke = 1.8f) }
  socket(32f, StarGold); d.drawLensIcon(at(32f, 54f), 34f * k)
  text("+", 62f, 54f, Palette.Parchment, 15f)
  for ((i, o) in listOf(StarOffering.BRAMBLE_WAX, StarOffering.GILDED_ACORN, StarOffering.SUNSTONE_PRISM).withIndex()) {
    val x = 92f + i * 46f
    socket(x, Color(o.color)); d.drawOffering(o, at(x, 54f), 34f * k)
  }
  text("1 Star-Lens", 38f, 90f, StarGold, 10f); text("${StarOffering.SOCKETS} Star-Offerings", 138f, 90f, Offered, 10f)
  // The seal.
  val ember = Color(CraftOrb.STARFALL.color)
  panel(4f, 120f, 214f, 126f, Color(0xFF2A1A12), ember)
  text("Orb of Starfall", 111f, 133f, ember, 12f, serif = true)
  orb(CraftOrb.STARFALL, 34f, 174f, 15f)
  text("+", 60f, 174f, Palette.Parchment, 15f)
  d.drawCrest(CREST, at(86f, 174f), 36f * k)
  arrow(110f, 174f, 136f, 174f)
  ring(172f, 174f, 24f, ember, 2f)
  d.drawCrest(CREST, at(172f, 174f), 36f * k)
  glyph(Glyph.STAR, 190f, 157f, 17f, StarGold)
  text("Rare map", 86f, 206f, RareGold, 10f)
  glyph(Glyph.STAR, 134f, 206f, 10f, ember); text("Star-Sealed", 142f, 206f, ember, 11f, side = -1)
  text("One of four fates, and no way back", 111f, 230f, Palette.Parchment, 10f)
  // The heart of the chart.
  panel(226f, 4f, 130f, 242f, Color(0xFF160E26), StarGold, stroke = 1.8f)
  text("Tier ${Apex.TIER}", 291f, 20f, StarGold, 14f, serif = true)
  val (cx, cy) = 291f to 84f
  glow(cx, cy, 62f, StarGold, 0.6f)
  disc(cx, cy, 34f, Color(0xFF160E26)); ring(cx, cy, 34f, StarGold, 3f)
  d.drawApexArt("apex_trophy", at(cx, cy), 50f * k)
  VisionRealm.entries.forEachIndexed { i, r ->
    val a = -1.5708f + i * 1.0472f
    val x = cx + 42f * cos(a)
    val y = cy + 42f * sin(a)
    glow(x, y, 11f, realmColor(r), 0.9f); disc(x, y, 3.4f, Color.White)
  }
  text("Celestial Apex", 291f, 144f, StarGold, 13f, serif = true)
  text("the last challenge", 291f, 159f, Palette.Parchment, 10f)
  d.drawApexArt("apex_key", at(291f, 190f), 38f * k)
  text("1 ${Apex.KEY}", 291f, 220f, StarGold, 10.5f)
  text("opens it once", 291f, 234f, Palette.Parchment, 10f)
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
