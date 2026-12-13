package com.example.froddom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.Slot
import com.example.froddom.domain.StatKind
import com.example.froddom.engine.CombatEngine
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette

/** A square gear tile: rarity-coloured frame, slot glyph, item level. Empty slots show a faded glyph. */
@Composable
fun ItemTile(item: Item?, slot: Slot?, selected: Boolean, size: Dp, onClick: () -> Unit, modifier: Modifier = Modifier) {
  val frame = item?.let { Color(it.rarity.color) } ?: Color(0xFF6B5A40)
  val shape = RoundedCornerShape(8.dp)
  Box(
    modifier.size(size).clip(shape).background(if (selected) Color(0xFF5A4020) else Color(0xFF2A1C10))
      .border(if (selected) 3.dp else 2.dp, if (selected) Color.White else frame, shape).clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    val glyph = (item?.slot ?: slot)?.icon ?: ""
    Text(glyph, fontSize = (size.value * 0.42f).sp, color = Color.White.copy(alpha = if (item == null) 0.3f else 1f), maxLines = 1, softWrap = false)
    if (item != null) {
      Text(
        "${item.itemLevel}", Modifier.align(Alignment.BottomEnd).padding(end = 5.dp, bottom = 3.dp), color = frame, fontSize = 9.sp,
        lineHeight = 10.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false,
      )
    }
  }
}

@Composable
fun ParchmentButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, primary: Boolean = false, enabled: Boolean = true) {
  val shape = RoundedCornerShape(10.dp)
  val bg = when {
    !enabled -> Color(0xFF9A8A6A)
    primary -> Palette.Ember
    else -> Palette.ParchmentDark
  }
  Box(
    modifier.clip(shape).background(bg).border(2.dp, Palette.Ink, shape).clickable(enabled = enabled, onClick = onClick)
      .padding(horizontal = 14.dp, vertical = 8.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text, color = Palette.Ink.copy(alpha = if (enabled) 1f else 0.55f), fontFamily = MedievalFont, fontWeight = FontWeight.Black,
      fontSize = 14.sp, lineHeight = 16.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
    )
  }
}

/** Item tooltip: name, rarity line, stats, and the green/red delta versus what is equipped. */
@Composable
fun ItemDetail(item: Item, hero: HeroState, equipped: Boolean, modifier: Modifier = Modifier) {
  Column(modifier) {
    Text(
      item.name, color = Color(item.rarity.color), fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 16.sp,
      lineHeight = 19.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
    )
    Text(
      "${item.rarity.displayName} ${item.slot.displayName} · iLvl ${item.itemLevel}", color = Palette.ParchmentDark, fontSize = 11.sp,
      lineHeight = 13.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
    )
    Spacer(Modifier.height(4.dp))
    item.implicit.lines().forEach { StatText(it.text, Palette.Parchment) }
    item.affixes.forEach { a -> a.stats.lines().forEach { StatText(it.text, Color(0xFF8FB8FF)) } }
    Spacer(Modifier.height(6.dp))
    if (equipped) {
      Text("Currently equipped", color = Palette.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
    } else {
      val current = hero.equipment[item.slot]
      Text(
        if (current == null) "If equipped (slot empty):" else "If equipped, vs ${current.name}:", color = Palette.ParchmentDark,
        fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
      )
      val delta = hero.deltaIfEquipped(item).lines()
      if (delta.isEmpty()) StatText("No change", Palette.ParchmentDark)
      delta.forEach { StatText(it.text, if (it.value > 0) Palette.Good else Palette.Bad) }
    }
  }
}

@Composable
private fun StatText(text: String, color: Color) {
  Text(text, color = color, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
}


/** The hero's full stat sheet (shown when nothing is selected). */
@Composable
fun HeroSheet(hero: HeroState, modifier: Modifier = Modifier) {
  val s = hero.stats
  val pct = s.damagePct + if (hero.heroClass.isCaster) s.spellPowerPct else 0
  val hit = ((hero.heroClass.baseDamage + s.flatDamage) * (1 + pct / 100f)).toInt()
  val rows = buildList {
    add("Hit damage" to "~$hit")
    StatKind.entries.forEach { k ->
      val v = k.of(s)
      if (v != 0 || k == StatKind.MAX_HP || k == StatKind.MAX_MANA || k == StatKind.ARMOUR) {
        add(k.label to (if (k.percent) "$v%" else "$v"))
      }
    }
    add("Armour vs 10 dmg" to "-${(100 - CombatEngine.mitigate(10f, s.armour) * 10).toInt()}%")
  }
  Column(modifier) {
    Text("Hero Sheet", color = Palette.Gold, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 15.sp, maxLines = 1, softWrap = false)
    Spacer(Modifier.height(2.dp))
    rows.forEach { (k, v) ->
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(k, color = Palette.ParchmentDark, fontSize = 12.sp, lineHeight = 15.sp, maxLines = 1, softWrap = false, modifier = Modifier.weight(1f), overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.width(6.dp))
        Text(v, color = Palette.Parchment, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
      }
    }
    Spacer(Modifier.height(6.dp))
    Text("Tap gear to compare, equip or sell.", color = Palette.ParchmentDark, fontSize = 11.sp, lineHeight = 13.sp)
  }
}
