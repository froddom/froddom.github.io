package com.example.froddom.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.froddom.domain.Apex
import com.example.froddom.domain.ChartBonus
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.MapSynthesis
import com.example.froddom.domain.StarChart
import com.example.froddom.domain.VisionSummary
import com.example.froddom.engine.SpriteFrame
import com.example.froddom.engine.SpritePose
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import androidx.compose.material3.Text

/*
 * Session 103: the Celestial Apex on the Star Chart: its golden node at the chart's heart, the sign that leads to it, the pane it opens from, and the trophy it is worth.
 */

private val Obsidian = Color(0xFF160E26)

/** The Apex Star-Key or the trophy (tools/make_star_art.py), [size] px across. */
internal fun DrawScope.drawApexArt(name: String, c: Offset, size: Float) {
  val img = SpriteBank.images[name] ?: return drawCircle(StarGold, size * 0.3f, c)
  val px = size.roundToInt().coerceAtLeast(1)
  drawImage(img, IntOffset.Zero, IntSize(img.width, img.height), IntOffset((c.x - size / 2f).roundToInt(), (c.y - size / 2f).roundToInt()), IntSize(px, px), filterQuality = FilterQuality.Medium)
}

@Composable
internal fun ApexIcon(name: String, modifier: Modifier) = Canvas(modifier) { drawApexArt(name, Offset(size.width / 2f, size.height / 2f), size.minDimension) }

/** The trophy for Aetherion's first fall, on the hero's card and by the chart's title; without [words], the medal alone. */
@Composable
internal fun TrophyBadge(modifier: Modifier = Modifier, words: Boolean = true) {
  if (!words) return ApexIcon("apex_trophy", modifier.size(20.dp))
  val shape = RoundedCornerShape(9.dp)
  Row(
    modifier.clip(shape).background(Color(0xFF3A2A0C)).border(1.dp, StarGold, shape).padding(start = 3.dp, end = 7.dp, top = 1.dp, bottom = 1.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    ApexIcon("apex_trophy", Modifier.size(16.dp))
    Text(Apex.TROPHY, color = StarGold, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
  }
}

/** The node at the heart of the chart: Aetherion's sun, dull until its way is open. */
internal fun DrawScope.drawApexNode(hero: HeroState, map: ChartLayout, selected: Boolean, time: Float, tm: TextMeasurer) {
  val c = map.apex()
  val r = map.apexRadius()
  if (c.x < -r * 3 || c.y < -r * 3 || c.x > size.width + r * 3 || c.y > size.height + r * 3) return
  val open = Apex.unlocked(hero)
  val beat = 0.5f + 0.5f * sin(time * 1.6f)
  drawGlow(c, r * (2.3f + 0.25f * beat), if (open) StarGold else Color(0xFF8A7AC8), if (open) 0.75f else 0.4f)
  drawCircle(Obsidian, r, c)
  drawCircle(if (open) StarGold else Color(0xFF9C8450), r, c, style = Stroke(r * 0.09f))
  drawCircle((if (open) StarGold else Color(0xFF9C8450)).copy(alpha = 0.5f), r * 1.16f, c, style = Stroke(r * 0.035f))
  // Six lights round the rim, one for each realm Guardian: lit in its realm's colour once felled.
  val felled = Apex.felled(hero)
  Apex.GUARDIANS.forEachIndexed { i, g ->
    val a = -1.5708f + i * 1.0472f
    val p = c + Offset(cos(a), sin(a)) * (r * 1.16f)
    val hue = realmColor(com.example.froddom.domain.VisionRealm.entries[i])
    if (g in felled) { drawGlow(p, r * 0.42f, hue, 0.9f); drawCircle(Color.White, r * 0.09f, p) } else { drawCircle(Obsidian, r * 0.11f, p); drawCircle(hue.copy(alpha = 0.55f), r * 0.11f, p, style = Stroke(r * 0.03f)) }
  }
  if (open) drawGlow(c, r * 1.1f, StarGold, 0.55f + 0.2f * beat)
  drawApexArt("apex_trophy", c, r * 1.5f)
  if (!open) drawCircle(Obsidian, r * 0.95f, c, alpha = 0.5f)
  if (selected) drawCircle(Color.White, r * (1.36f + 0.05f * beat), c, style = Stroke(1.8f.dp.toPx()))
  if (!map.named && !selected) return
  val style = TextStyle(color = if (open) StarGold else Moon, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Black, fontFamily = MedievalFont)
  val name = tm.measure("Celestial Apex", style, softWrap = false, maxLines = 1)
  val tl = Offset(c.x - name.size.width / 2f, c.y + r * 1.42f)
  drawText(name, Color(0xFF04050F), tl + Offset(1.2f.dp.toPx(), 1.2f.dp.toPx()), alpha = 0.9f)
  drawText(name, topLeft = tl)
}

/** The sign over the foot of the sky: how far the hero is from the Apex, or how many keys they have; a tap goes there. */
@Composable
internal fun ApexSign(hero: HeroState, modifier: Modifier, onClick: () -> Unit) {
  val open = Apex.unlocked(hero)
  val shape = RoundedCornerShape(14.dp)
  Row(
    modifier.clip(shape).background(if (open) Color(0xF23A2A0C) else Color(0xF2141A3C)).border(1.5.dp, if (open) StarGold else Color(0xFF9C8450), shape).clickable(onClick = onClick).padding(start = 5.dp, end = 11.dp, top = 3.dp, bottom = 3.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    ApexIcon("apex_trophy", Modifier.size(24.dp))
    Column {
      Text("Celestial Apex (Tier ${Apex.TIER})", color = StarGold, fontFamily = MedievalFont, fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
      Text(
        if (!open) Apex.progress(hero) else if (hero.apex.keys > 0) "${hero.apex.keys} × ${Apex.KEY}" else "Needs an ${Apex.KEY}", color = if (open && hero.apex.keys > 0) Color.White else Moon,
        fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1, softWrap = false,
      )
    }
  }
}

/** The pane beside the chart with the Apex chosen: what it is, what it takes, what it pays, the tray and the way in. */
@Composable
internal fun ApexPane(vm: GameViewModel, hero: HeroState, withTray: Boolean, modifier: Modifier) {
  val open = Apex.unlocked(hero)
  val felled = Apex.felled(hero)
  val tray = vm.trayOf(hero)
  val shape = RoundedCornerShape(10.dp)
  @Composable fun line(text: String, color: Color = Moon, bold: Boolean = false, lines: Int = 3) =
    Text(text, color = color, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = if (bold) FontWeight.Black else FontWeight.Normal, maxLines = lines, overflow = TextOverflow.Ellipsis)

  val head: @Composable () -> Unit = {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      Column(Modifier.weight(1f)) {
        Text(Apex.TITLE, color = StarGold, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 17.sp, lineHeight = 21.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        line("Tier ${Apex.TIER} · Foes Lv ${StarChart.monsterLevel(Apex.TIER)}", lines = 1)
        Text("Aetherion", color = Color(0xFFFFB09A), fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
        line(if (hero.apex.wins > 0) "Felled ${hero.apex.wins} time${if (hero.apex.wins == 1) "" else "s"}" else "Never yet felled", if (hero.apex.wins > 0) StarGold else Moon, lines = 1)
      }
      Canvas(Modifier.size(78.dp, 74.dp)) {
        val u = size.height / 2.75f
        drawGlow(Offset(size.width / 2f, size.height * 0.55f), size.height * 0.62f, StarGold, 0.5f)
        drawSprite(SpriteId.AETHERION, SpriteFrame(SpritePose.IDLE, facingRight = false), Offset(size.width / 2f, size.height * 0.97f), u)
      }
    }
  }
  val middle: @Composable (Boolean) -> Unit = { low ->
    if (withTray && low) { OfferingTray(hero, null, tray, strip = false, apex = true, onToggle = vm::toggleOffering); Spacer(Modifier.height(6.dp)) }
    // The way in, and how far along it the hero is.
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color(0xFF0C1028)).border(1.dp, Color(0xFFB08A46), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 5.dp)) {
      line(if (open) "✦ The way is open" else Apex.progress(hero), StarGold, bold = true, lines = 1)
      if (!open) {
        Apex.GUARDIANS.chunked(2).forEach { two ->
          Row(Modifier.fillMaxWidth()) {
            two.forEach { g ->
              GlyphText(
                (if (g in felled) "✓ " else "· ") + g.shortName, color = if (g in felled) StarGold else Faint, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
            }
          }
        }
        line("or ${Apex.starProgress(hero)}", lines = 1)
      }
      Row(Modifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        ApexIcon("apex_key", Modifier.size(26.dp))
        line("${Apex.KEY} ×${hero.apex.keys}", if (hero.apex.keys > 0) Color.White else Faint, bold = true, lines = 1)
      }
      val ready = MapSynthesis.keyLenses(hero) != null
      val held = hero.bag.count { it.lens?.vision?.tier == StarChart.TIERS }
      val button = RoundedCornerShape(7.dp)
      Box(
        Modifier.padding(top = 3.dp, bottom = 2.dp).fillMaxWidth().clip(button).background(if (ready) Color(0xFF26306A) else Color(0xFF1A1F40)).border(1.dp, if (ready) StarGold else Color(0xFF444C78), button).clickable(enabled = ready) { vm.synthesizeApexKey() }.padding(vertical = 5.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          "Synthesize ${MapSynthesis.COST}× T${StarChart.TIERS} Lens → 1× Key" + if (ready) "" else " ($held/${MapSynthesis.COST})", color = if (ready) Color.White else Faint, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false,
          overflow = TextOverflow.Ellipsis,
        )
      }
      line("Tier ${Apex.KEY_TIERS.first} and ${Apex.KEY_TIERS.last} Guardians drop keys, and so does Aurelion.")
    }
    Spacer(Modifier.height(6.dp))
    if (withTray && !low) { OfferingTray(hero, null, tray, strip = false, apex = true, onToggle = vm::toggleOffering); Spacer(Modifier.height(6.dp)) }
    if (!hero.apex.conqueror) line("First win: the ${Apex.TROPHY} trophy, a sure Unique and an Orb of Starfall.", StarGold, bold = true)
    line("Every win: ${Apex.UNIQUE_SCALE.toInt()}× Unique odds, ${Apex.LENSES} Tier ${StarChart.TIERS} Star-Lenses, and good odds at a Star-Offering" + if (hero.apex.conqueror) " and an Orb of Starfall." else ".", Palette.Parchment)
    Text(Apex.vision.biome.flavor + ".", color = Moon.copy(alpha = 0.75f), fontSize = 11.sp, lineHeight = 13.sp, fontStyle = FontStyle.Italic, modifier = Modifier.padding(top = 4.dp))
  }
  BoxWithConstraints(modifier.clip(shape).background(PaneBlue).border(1.5.dp, Color(0xFFB08A46), shape)) {
    val low = maxHeight < 330.dp // as the stars' own pane: a phone on its side pins the button alone
    Column(Modifier.fillMaxSize().padding(horizontal = if (low) 9.dp else 12.dp, vertical = if (low) 6.dp else 10.dp)) {
      if (!low) { head(); Rule() }
      Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = if (low) 1.dp else 6.dp)) {
        if (low) { head(); Spacer(Modifier.height(5.dp)) }
        middle(low)
      }
      Rule()
      Spacer(Modifier.height(if (low) 4.dp else 6.dp))
      if (!low && tray.isNotEmpty()) { SummaryLines(VisionSummary.of(Apex.plan(hero.itemCeiling, tray), vm.engine?.starBonus ?: ChartBonus())); Spacer(Modifier.height(6.dp)) }
      // Toasts lie under a modal, so what bars the way is said here.
      val refusal = vm.engine?.apexBlocker(tray)
      if (refusal != null) Text(refusal, color = Color(0xFFFF9A8A), fontSize = 11.sp, lineHeight = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = if (low) 3.dp else 5.dp))
      val ready = refusal == null
      Box(
        Modifier.fillMaxWidth().clip(shape).background(if (ready) Color(0xFF8A5A14) else Color(0xFF262C4C)).border(2.dp, if (ready) StarGold else Color(0xFF444C78), shape).clickable(enabled = ready) { vm.openApex() }.padding(vertical = if (low) 7.dp else 9.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(if (tray.isEmpty() || !ready) "Face Aetherion" else "Face Aetherion · burn ${tray.size}", color = if (ready) Color.White else Faint, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 15.sp, lineHeight = 18.sp, maxLines = 1, softWrap = false)
      }
    }
  }
}
