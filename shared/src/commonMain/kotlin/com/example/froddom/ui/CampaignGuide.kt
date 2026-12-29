package com.example.froddom.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.Waystone
import com.example.froddom.ui.theme.Palette

/*
 * Session 104: the new player's guide: four pages, shown once to every hero who hasn't seen it as they come into the game, and from "? Player Guide" on the pause menu after that.
 */

@Composable
fun CampaignGuideDialog(vm: GameViewModel) = PagedGuide(vm, CampaignCards, onScrim = null, skip = true) // a stray tap must not put it away for good

private val WayBlue = Color(0xFF6FE4FF)
private val Leaf = Color(0xFF9BE08A)
private val Card = Color(0xFF1B2148)
private val CardEdge = Color(0xFF56639E)

internal val CampaignCards: List<GuideCard> = listOf(
  GuideCard(
    "Exploring Froddom & Waypoints", WayBlue, listOf(
      "Ancient Waystones are your waypoints. Reach one and it is attuned for good.",
      "From any waystone, travel to every other you have attuned: home to town, and out again.",
      "Far from a stone? The Portal button opens a Town Portal that stays open both ways.",
    ), GuideBoard::waypoints,
  ),
  GuideCard(
    "Passives & Character Builds", Palette.Gold, listOf(
      "Each level gives a passive point. Spend it on the Passive Web, on a node joined to one you have.",
      "Not sure where to go? \"Builds\" on the web lists ready plans for your class and marks the next node.",
      "Respec gives every point back for a little gold, in any safe haven. Feel free to try things.",
    ), GuideBoard::passives,
  ),
  GuideCard(
    "Crafting & Orb Rarity", Color(0xFFFFB84A), listOf(
      "Garrick's forge uses orbs. Acorns and Brambles drop often: use them freely on early gear.",
      "Regal, Chaos, Exalt and Starfall are rare. Don't waste them on gear you will outgrow in a few levels.",
      "Save them for strong late gear, and for the maps of the endgame.",
    ), GuideBoard::orbs,
  ),
  GuideCard(
    "Minimap & Controls", Leaf, listOf(
      "Tap the minimap for the large map, and again to close it. On a keyboard: M.",
      "The small \"−\" hides the minimap. The \"Map\" tab in its place brings it back.",
      "The pack button holds your bag, character sheet and passives. This guide is on the pause menu.",
    ), GuideBoard::hud,
  ),
)

// ---- 1: the town, the stones and the portal ----

private fun GuideBoard.waypoints() {
  val hub = 74f to 118f
  for ((i, w) in listOf(Waystone.BRIAR_CROSSING, Waystone.ABBEY_CAUSEWAY, Waystone.SUNKEN_ABBEY).withIndex()) {
    val y = 4f + i * 62f
    val found = i < 2
    if (found) beam(hub.first + 34f, hub.second - 22f, 226f, y + 28f, WayBlue) else line(hub.first + 34f, hub.second - 22f, 226f, y + 28f, CardEdge, 2f, dashed = true)
    panel(226f, y, 130f, 56f, if (found) Color(0xFF16342C) else Color(0xFF171A2C), if (found) WayBlue else CardEdge)
    if (found) glow(246f, y + 28f, 24f, WayBlue, 0.5f)
    sprite(SpriteId.WAYSTONE, 246f, y + 50f, 17f, lit = found)
    text(w.displayName.removePrefix("The ").removeSuffix(" Crypts"), 264f, y + 21f, if (found) Palette.Parchment else Faint, 11f, side = -1)
    text(if (found) "Attuned" else "Not found yet", 264f, y + 37f, if (found) WayBlue else Faint, 10f, side = -1)
  }
  panel(4f, 28f, 142f, 134f, Color(0xFF2A2416), Palette.Gold)
  text("Town", hub.first, 40f, Palette.Gold, 13f, serif = true)
  sprite(SpriteId.VILLAGE_COTTAGE, 38f, 100f, 20f)
  sprite(SpriteId.CAMPFIRE, 62f, 140f, 17f, lit = true)
  glow(114f, 100f, 34f, WayBlue, 0.5f)
  sprite(SpriteId.WAYSTONE, 114f, 128f, 22f, lit = true)
  text("Waystone", 112f, 152f, WayBlue, 10f)
  // The way home from anywhere.
  panel(4f, 196f, 352f, 50f, Card, CardEdge)
  disc(32f, 221f, 18f, Color(0xFF2E4F9A)); ring(32f, 221f, 18f, Palette.Ink, 2f)
  glyph(Glyph.SPIRAL, 32f, 221f, 22f, Palette.Parchment)
  text("Portal button", 58f, 214f, Palette.Parchment, 11.5f, side = -1)
  text("out in the wilds", 58f, 229f, Moon, 10f, side = -1)
  arrow(154f, 221f, 190f, 221f)
  glow(216f, 220f, 24f, Color(0xFF7FA8FF), 0.5f)
  sprite(SpriteId.TOWN_PORTAL, 216f, 242f, 21f)
  arrow(242f, 221f, 282f, 221f, both = true)
  text("Town", 318f, 214f, Palette.Gold, 12f, serif = true)
  text("and back", 318f, 229f, Moon, 10f)
}

// ---- 2: the web ----

private fun GuideBoard.passives() {
  panel(4f, 4f, 218f, 242f, Color(0xFF14183A), CardEdge)
  val nodes = listOf(112f to 214f, 70f to 178f, 154f to 178f, 46f to 132f, 96f to 130f, 178f to 130f, 30f to 84f, 78f to 82f, 142f to 86f, 192f to 82f, 56f to 36f, 164f to 38f)
  val joined = listOf(0 to 1, 0 to 2, 1 to 3, 1 to 4, 2 to 5, 3 to 6, 4 to 7, 4 to 8, 5 to 9, 6 to 10, 7 to 10, 8 to 11, 9 to 11)
  val taken = setOf(0, 1, 4)
  val next = 7
  for ((a, b) in joined) {
    val (x1, y1) = nodes[a]
    val (x2, y2) = nodes[b]
    when {
      a in taken && b in taken -> beam(x1, y1, x2, y2, Palette.Gold)
      a in taken && b == next -> beam(x1, y1, x2, y2, Moon)
      else -> line(x1, y1, x2, y2, CardEdge, 1.6f)
    }
  }
  nodes.forEachIndexed { i, (x, y) ->
    val key = i >= 10 // the web's Keystones are diamonds
    if (i in taken) glow(x, y, 24f, Palette.Gold, 0.7f) else if (i == next) glow(x, y, 26f, Moon, 0.7f)
    val fill = if (i in taken) Palette.Gold else if (i == next) Color(0xFF34407C) else Color(0xFF0C1028)
    val edge = if (i in taken) Color.White else if (i == next) Color.White else if (joined.any { (a, b) -> a in taken && b == i }) Moon else CardEdge
    if (key) {
      val r = 15f
      val pts = listOf(at(x, y - r), at(x + r, y), at(x, y + r), at(x - r, y))
      val path = Path().apply { moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { lineTo(it.x, it.y) }; close() }
      d.drawPath(path, fill)
      d.drawPath(path, edge, style = Stroke(2f * k))
    } else { disc(x, y, 11f, fill); ring(x, y, 11f, edge, 2f) }
    if (i in taken) glyph(Glyph.CHECK, x, y, 12f, Palette.Ink)
  }
  text("+1", nodes[next].first, nodes[next].second, Color.White, 11f)
  text("Keystone", 110f, 22f, Faint, 10f)
  // What feeds it, and what steers it.
  fun side(y: Float, edge: Color, title: String, a: String, b: String) {
    panel(230f, y, 126f, 74f, Card, edge)
    text(title, 293f, y + 17f, edge, 13f, serif = true)
    text(a, 293f, y + 39f, Palette.Parchment, 10.5f)
    text(b, 293f, y + 55f, Palette.Parchment, 10.5f)
  }
  side(4f, Palette.Gold, "Level Up", "+1 passive point", "for every level")
  side(88f, Moon, "Builds", "Ready plans that", "mark the next node")
  side(172f, Leaf, "Respec", "All points back,", "10 gold for each")
}

// ---- 3: the orbs ----

private fun GuideBoard.orbs() {
  fun side(x: Float, edge: Color, fill: Color, title: String, sub: String) {
    panel(x, 4f, 172f, 242f, fill, edge, stroke = 1.8f)
    text(title, x + 86f, 21f, edge, 14f, serif = true)
    text(sub, x + 86f, 38f, Palette.Parchment, 10.5f)
  }
  side(4f, Leaf, Color(0xFF16301F), "Common Orbs", "Plentiful: spend them")
  side(184f, Color(0xFFFFB84A), Color(0xFF38200F), "Scarce Orbs", "Rare drops: save them")
  fun named(o: CraftOrb, x: Float, y: Float, r: Float, word: String) {
    orb(o, x, y, r)
    text(word, x, y + r + 13f, Palette.Parchment, 10f)
  }
  // Heaps of the one kind ...
  for ((dx, dy) in listOf(-20f to 8f, 20f to 8f)) { orb(CraftOrb.TRANSMUTATION, 90f + dx, 72f + dy, 9f); orb(CraftOrb.ALTERATION, 90f + dx, 138f + dy, 9f) }
  named(CraftOrb.TRANSMUTATION, 90f, 74f, 14f, "Transmutation")
  named(CraftOrb.ALTERATION, 90f, 140f, 14f, "Alteration")
  // ... and one each of the other.
  named(CraftOrb.REGAL, 228f, 76f, 14f, "Regal")
  named(CraftOrb.CHAOS, 312f, 76f, 14f, "Chaos")
  named(CraftOrb.EXALT, 228f, 142f, 14f, "Exalt")
  named(CraftOrb.STARFALL, 312f, 142f, 14f, "Starfall")
  fun use(x: Float, color: Color, a: String, b: String) {
    arrow(x + 86f, 176f, x + 86f, 194f, color)
    panel(x + 8f, 200f, 156f, 40f, Color(0xFF0B0F24), color)
    text(a, x + 86f, 213f, color, 11f)
    text(b, x + 86f, 227f, Palette.Parchment, 10f)
  }
  use(4f, Leaf, "Early gear", "while you level up")
  use(184f, Color(0xFFFFB84A), "Strong late gear", "and endgame maps")
}

// ---- 4: the screen ----

private fun GuideBoard.hud() {
  panel(4f, 4f, 352f, 158f, Color(0xFF1E3318), Palette.Ink, round = 12f, stroke = 3f)
  sprite(SpriteId.CAT_PALADIN, 172f, 104f, 26f)
  // The hero's own panel, the buttons and the map under them, as they stand on the screen.
  panel(12f, 11f, 86f, 32f, Palette.HudBg, Palette.Ink, 5f)
  disc(27f, 27f, 11f, Palette.Leather); ring(27f, 27f, 11f, Palette.Gold)
  panel(43f, 19f, 48f, 6f, Palette.Blood, Palette.Ink, 3f, 0.8f); panel(43f, 29f, 36f, 6f, Palette.Mana, Palette.Ink, 3f, 0.8f)
  for ((i, g) in listOf(Glyph.MAGNIFIER, Glyph.PACK, Glyph.PAUSE).withIndex()) {
    panel(262f + i * 29f, 11f, 25f, 25f, Palette.Leather, if (i == 0) Palette.Ink else Palette.Gold, 5f)
    glyph(g, 274.5f + i * 29f, 23.5f, 15f, Palette.Parchment)
  }
  panel(276f, 43f, 72f, 44f, Color(0xFF2B2416), Palette.Gold, 6f, 2f)
  val road = listOf(282f to 80f, 298f to 70f, 312f to 66f, 326f to 58f, 336f to 60f)
  road.zipWithNext { (x1, y1), (x2, y2) -> line(x1, y1, x2, y2, Color(0xFFB79A62), 5f) }
  glow(312f, 66f, 9f, Palette.Gold, 0.8f); disc(312f, 66f, 3.4f, Palette.Gold)
  panel(332f, 41f, 18f, 13f, Palette.Leather, Palette.Ink, 4f)
  text("−", 341f, 47.5f, Palette.Parchment, 11f)
  // Thumbstick, skills and flask.
  ring(46f, 124f, 24f, Palette.Parchment.copy(alpha = 0.5f), 2f); disc(52f, 118f, 11f, Palette.Parchment.copy(alpha = 0.55f))
  disc(324f, 134f, 21f, Color(0xFFC77A1E)); ring(324f, 134f, 21f, Palette.Ink, 2f); glyph(Glyph.SWORDS, 324f, 134f, 24f, Palette.Parchment)
  disc(284f, 142f, 14f, Color(0xFF8A5A2A)); ring(284f, 142f, 14f, Palette.Ink, 2f)
  disc(250f, 142f, 14f, Color(0xFFA0282A)); ring(250f, 142f, 14f, Palette.Gold, 2f); glyph(Glyph.FLASK, 250f, 142f, 17f, Palette.Parchment)
  pin(1, 276f, 66f); pin(2, 328f, 43f); pin(3, 291f, 38f); pin(4, 345f, 11f); pin(5, 236f, 132f)
  for ((i, what) in listOf("Minimap: tap for large map", "Hide it (\"Map\" shows it)", "Bag, character, passives", "Pause, settings, guide", "Healing Flask").withIndex()) {
    val x = if (i % 2 == 0) 14f else 194f
    val y = 180f + (i / 2) * 25f
    pin(i + 1, x, y)
    text(what, x + 13f, y, Palette.Parchment, 10.5f, side = -1)
  }
  text("Thumbstick: walk", 46f, 92f, Palette.Parchment, 9f)
}
