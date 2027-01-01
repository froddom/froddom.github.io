package com.example.froddom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.froddom.domain.Affix
import com.example.froddom.domain.Blacksmith
import com.example.froddom.domain.Chronicle
import com.example.froddom.domain.ChaseUnique
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.CritOverflow
import com.example.froddom.domain.CrownRunes
import com.example.froddom.domain.ForgingPotential
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.ItemSet
import com.example.froddom.domain.LootFilter
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.Slot
import com.example.froddom.domain.StatKind
import com.example.froddom.domain.UniquePower
import com.example.froddom.engine.CombatEngine
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette

/** A square gear tile: rarity-coloured frame, slot glyph, item level. Empty slots show a faded glyph. */
@Composable
fun ItemTile(item: Item?, slot: Slot?, selected: Boolean, size: Dp, onClick: () -> Unit, modifier: Modifier = Modifier) {
  val rareBase = item?.isRareBase == true
  val riftBase = item?.isRiftBase == true
  val frame = if (rareBase) StarTeal else if (riftBase) RiftViolet else item?.let { Color(it.rarity.color) } ?: Color(0xFF6B5A40)
  val shape = RoundedCornerShape(8.dp)
  Box(
    modifier.size(size).clip(shape).background(if (selected) Color(0xFF5A4020) else Color(0xFF2A1C10))
      .border(if (selected) 3.dp else 2.dp, if (selected) Color.White else frame, shape).clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    val glyph = (item?.slot ?: slot)?.icon ?: ""
    val rune = item?.rune
    val crest = item?.crest
    val unique = item?.let(ChaseUnique::of)
    if (rune != null) RuneIcon(rune, Modifier.size(size * 0.78f)) else if (crest != null) CrestIcon(crest.tier, Modifier.size(size * 0.8f))
    else if (item?.lens != null) LensIcon(Modifier.size(size * 0.84f))
    else if (unique != null) UniqueIcon(unique, Modifier.size(size * 0.8f)) else Text(glyph, fontSize = (size.value * 0.42f).sp, color = Color.White.copy(alpha = if (item == null) 0.3f else 1f), maxLines = 1, softWrap = false)
    if (item != null && item.temper > 0) {
      Text(
        "+${item.temper}", Modifier.align(Alignment.TopStart).padding(start = 4.dp, top = 2.dp), color = Palette.Ember, fontSize = 9.sp,
        lineHeight = 10.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false,
      )
    }
    if (rareBase || riftBase) {
      GlyphText(
        "✦", Modifier.align(Alignment.TopEnd).padding(end = 4.dp, top = 2.dp), color = frame, fontSize = 10.sp, lineHeight = 11.sp,
        fontWeight = FontWeight.Black, maxLines = 1, softWrap = false,
      )
    }
    // Session 99: a lens whose star still wants something.
    val todo = item?.lens?.let { LocalStarChart.current?.todo(it.visionId) }
    todo?.let { StarTodoBadge(it, Modifier.align(Alignment.TopEnd)) }
    // Session 98: a Star-Sealed map (Session 99: at the foot of the tile where the badge needs the top).
    item?.let(com.example.froddom.domain.RiftCrests::fateOf)?.let {
      GlyphText("★", Modifier.align(if (todo == null) Alignment.TopStart else Alignment.BottomStart).padding(start = 4.dp, top = 2.dp, bottom = 2.dp), color = Color(it.color), fontSize = 10.sp, lineHeight = 11.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
    }
    if (item != null) {
      Text(
        crest?.let { "T${it.tier}" } ?: item.lens?.let { "T${it.vision.tier}" } ?: "${item.itemLevel}", Modifier.align(Alignment.BottomEnd).padding(end = 5.dp, bottom = 3.dp), color = frame, fontSize = 9.sp,
        lineHeight = 10.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false,
      )
    }
  }
}

@Composable
fun ParchmentButton(
  text: String, onClick: () -> Unit, modifier: Modifier = Modifier, primary: Boolean = false, enabled: Boolean = true,
  fontSize: TextUnit = 14.sp,
) {
  val shape = RoundedCornerShape(10.dp)
  val bg = when {
    !enabled -> Color(0xFF9A8A6A)
    primary -> Palette.Ember
    else -> Palette.ParchmentDark
  }
  Box(
    modifier.clip(shape).background(bg).border(2.dp, Palette.Ink, shape).clickable(enabled = enabled, first = primary, onClick = onClick)
      .padding(horizontal = 6.dp, vertical = 8.dp),
    contentAlignment = Alignment.Center,
  ) {
    GlyphText(
      text, color = Palette.Ink.copy(alpha = if (enabled) 1f else 0.55f), fontFamily = MedievalFont, fontWeight = FontWeight.Black,
      fontSize = fontSize, lineHeight = 16.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
    )
  }
}

/**
 * Equip for a bagged item, or a disabled "Requires Lv X" when the hero is below the item's level
 * requirement (Session 4).
 */
@Composable
fun EquipButton(item: Item, hero: HeroState, onEquip: () -> Unit, modifier: Modifier = Modifier) {
  val req = hero.equipBlocker(item)
  ParchmentButton(req ?: "Equip", onEquip, modifier, primary = req == null, enabled = req == null)
}

/**
 * Session 55: the scrolling column every item card sits in. It starts at the top for each new [item], leaves room under its last line, and while more waits
 * below, its foot fades out under a small "More below" cue: a phone shows no scrollbar, so a card cut mid-line looked broken. Session 56: the forge's
 * lists and the worn gear with its materials scroll in it too ([spacing] apart).
 */
@Composable
fun DetailColumn(item: Any?, modifier: Modifier = Modifier, spacing: Dp = 0.dp, content: @Composable ColumnScope.() -> Unit) {
  val scroll = key(item) { rememberScrollState() }
  val fade = remember { Brush.verticalGradient(listOf(Color.Transparent, Color(0xFF2A1C10), Color(0xFF2A1C10))) }
  Box(modifier.fillMaxWidth()) {
    Column(Modifier.fillMaxSize().verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(spacing)) {
      content()
      Spacer(Modifier.height(10.dp))
    }
    if (scroll.canScrollForward) {
      Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(30.dp).background(fade), contentAlignment = Alignment.BottomCenter) {
        Text("More below", color = Palette.Gold, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
      }
    }
  }
}

/** The tooltip line of [item]'s affix [a]: its value and the range it can roll, both after the item's Temper. */
internal fun affixLines(item: Item, a: Affix): List<String> {
  val range = LootGenerator.temperedAffixRange(item, a.type)
  return a.stats.scaledPct(item.temperPct).lines().map { "${it.text}  [${range.first}–${range.last}${if (it.text.contains('%')) "%" else ""}]" }
}

/** Item tooltip: name, rarity line, level requirement, temper, stats, and the delta versus what is equipped. */
@Composable
fun ItemDetail(item: Item, hero: HeroState, equipped: Boolean, modifier: Modifier = Modifier) {
  item.crest?.let { return CrestDetail(item, it, modifier) }
  item.lens?.let { return LensDetail(item, it, modifier) }
  Column(modifier) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      ChaseUnique.of(item)?.let { UniqueIcon(it, Modifier.padding(end = 6.dp).size(46.dp)) }
      Column(Modifier.weight(1f)) {
        Text(
          item.name, color = Color(item.rarity.color), fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 16.sp,
          lineHeight = 19.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        Text(
          "${item.rarity.displayName} ${if (item.twoHanded) "Two-Handed Weapon" else item.slot.displayName} · iLvl ${item.itemLevel}", color = Palette.ParchmentDark, fontSize = 11.sp,
          lineHeight = 13.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        )
      }
    }
    val base = LootGenerator.baseOf(item)
    // Session 35: a Woodland Wanderer's trophy, tagged in starlight teal.
    if (base != null && item.isRareBase) {
      GlyphText(
        "✦ RARE BASE", Modifier.padding(vertical = 2.dp).clip(RoundedCornerShape(5.dp)).background(StarTeal).padding(horizontal = 6.dp, vertical = 1.dp),
        color = Color(0xFF08201E), fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false,
      )
      Text(
        "Left only by the ${base.wanderer}", color = StarTeal, fontSize = 10.sp, lineHeight = 12.sp, fontStyle = FontStyle.Italic, maxLines = 1,
        softWrap = false, overflow = TextOverflow.Ellipsis,
      )
    }
    // Session 39: a Rift Base, tagged in Rift violet.
    if (base != null && item.isRiftBase) {
      GlyphText(
        "✦ RIFT BASE", Modifier.padding(vertical = 2.dp).clip(RoundedCornerShape(5.dp)).background(RiftViolet).padding(horizontal = 6.dp, vertical = 1.dp),
        color = Color(0xFF1A0826), fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false,
      )
      Text(
        "Found only in Shattered Crown Rifts · Tier ${LootGenerator.RIFT_BASE_TIER}+", color = RiftViolet, fontSize = 10.sp, lineHeight = 12.sp,
        fontStyle = FontStyle.Italic, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
      )
    }
    if (base != null) {
      Text(
        (if (base.signature) "Signature base" else "Tier ${base.tier} base") + (if (item.name != base.name) " · ${base.name}" else ""),
        color = Palette.ParchmentDark, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
      )
      // Session 14: class-flavored bases name their flavor; the hero's own preferred ones get the gold star.
      if (base.signature) {
        val mine = hero.heroClass in base.classes
        GlyphText(
          if (mine && base.flavor == hero.heroClass.title) "★ ${hero.heroClass.title} base"
          else (if (mine) "★ ${hero.heroClass.title} base · ${base.flavor}" else "${base.flavor} flavor"), color = if (mine) Palette.Gold else Color(0xFFCDB98A),
          fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        )
      }
    }
    val req = item.requiredLevel
    val met = hero.level >= req
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        "Req Lv $req", color = if (met) Palette.Parchment else Palette.Bad, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Black,
        maxLines = 1, softWrap = false,
      )
      if (!met) {
        Spacer(Modifier.width(6.dp))
        Text("(you are Lv ${hero.level})", color = Palette.Bad, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, softWrap = false)
      }
    }
    item.power?.let { UniquePowerBlock(item, it) }
    if (item.temper > 0) {
      Text(
        "Tempered +${item.temper}/${Blacksmith.maxTemper(item)} · +${item.temperPct}% stats", color = Palette.Ember,
        fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
      )
    }
    // Session 8: Forging Potential, the item's crafting budget.
    ForgingPotentialMeter(item, Modifier.padding(top = 2.dp))
    Spacer(Modifier.height(4.dp))
    // Session 14: a dedicated Implicit block (the base's native stats, kept through every orb and Temper), then the
    // affixes grouped into Prefixes and Suffixes.
    val implicitLines = item.implicit.scaledPct(item.temperPct).lines()
    if (implicitLines.isNotEmpty()) {
      TooltipHeading("Implicit")
      implicitLines.forEach { StatText(it.text, Color(0xFFF5D98B)) }
    }
    if (implicitLines.isNotEmpty() && item.affixes.isNotEmpty()) {
      Box(Modifier.padding(vertical = 3.dp).fillMaxWidth().height(1.dp).background(Color(0xFF6B5A40)))
    }
    val affixColor = if (item.rarity == Rarity.SET) Color(item.rarity.color) else Color(0xFF8FB8FF)
    // Session 13: every affix shows the [min–max] its tier can roll (what a Moonstone of Refinement rerolls within);
    // Session 57: on a Tempered item, both the value and the range are after its Temper.
    val (prefixes, suffixes) = item.affixes.partition { it.type.isPrefix }
    for ((heading, group) in listOf("Prefixes" to prefixes, "Suffixes" to suffixes)) {
      if (group.isEmpty()) continue
      TooltipHeading(heading)
      group.forEach { a ->
        affixLines(item, a).forEach { StatText(it, affixColor) }
      }
    }
    item.unique?.takeIf { it.flavor.isNotEmpty() }?.let { u ->
      Text(
        u.flavor.trim('"').let { "“$it”" }, color = Color(0xFFE8C9A0), fontSize = 10.sp, lineHeight = 12.sp, fontStyle = FontStyle.Italic,
        modifier = Modifier.padding(top = 2.dp),
      )
    }
    item.rune?.let { r ->
      val amp = CrownRunes.amplifyRange(item.itemLevel)
      Text(
        "“${r.flavor}”", color = Color(0xFFE8C9A0), fontSize = 10.sp, lineHeight = 12.sp, fontStyle = FontStyle.Italic, modifier = Modifier.padding(top = 2.dp),
      )
      Text(
        "Affixes ${item.affixes.size}/${if (item.rarity == Rarity.RARE) CrownRunes.RARE_AFFIXES else item.rarity.affixCap}", color = Palette.ParchmentDark, fontSize = 11.sp,
        lineHeight = 13.sp, maxLines = 1, softWrap = false, modifier = Modifier.padding(top = 3.dp),
      )
      Spacer(Modifier.height(4.dp))
      Text(
        "In a Jewel Socket on the Passive Web, passives within its radius give +${item.amplify}%  [${amp.first}–${amp.last}%].", color = Color(r.color), fontSize = 12.sp,
        lineHeight = 15.sp, fontWeight = FontWeight.Bold,
      )
      return@Column
    }
    if (item.rarity != Rarity.SET && item.rarity.affixCap > 0) {
      Text(
        "Affixes ${item.affixes.size}/${item.rarity.affixCap}", color = Palette.ParchmentDark, fontSize = 10.sp, lineHeight = 12.sp,
        maxLines = 1, softWrap = false,
      )
    }
    item.set?.let { SetBlock(it, hero) }
    Spacer(Modifier.height(6.dp))
    if (equipped) {
      Text("Currently equipped", color = Palette.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
    } else {
      val current = hero.equipment[item.slot]
      Text(
        listOfNotNull(current, hero.equipment.displacedBy(item)).joinToString(" and ") { it.name }.let { if (it.isEmpty()) "If equipped (slot empty):" else "If equipped, vs $it:" }, color = Palette.ParchmentDark,
        fontSize = 11.sp, lineHeight = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis,
      )
      val delta = hero.deltaIfEquipped(item).lines()
      // Session 38: a Unique's power matters more than its numbers, so say when the swap would give one up.
      val lost = hero.powers - hero.equipment.equip(item).first.powers
      lost.forEach { StatText("Loses ${it.title}", Palette.Bad) }
      if (delta.isEmpty() && lost.isEmpty()) StatText("No change", Palette.ParchmentDark)
      delta.forEach { StatText(it.text, if (it.value > 0) Palette.Good else Palette.Bad) }
    }
  }
}

/**
 * Session 8 Forging Potential: a slim bar of the item's remaining crafting budget (out of the
 * [ForgingPotential.MAX] any item can roll). Session 13: Transmutation / Alteration spend 1–3, every other orb,
 * the Moonstone and the Temper 3–6; at 0 the item is locked against crafting but still wearable.
 */
@Composable
fun ForgingPotentialMeter(item: Item, modifier: Modifier = Modifier) {
  val fp = item.forgingPotential
  val locked = ForgingPotential.locked(item)
  val col = when {
    locked -> Palette.Bad
    fp <= ForgingPotential.COST_MAX -> Palette.Ember
    else -> Color(0xFF7FD6FF)
  }
  Column(modifier.fillMaxWidth()) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        if (locked) "⚒ Forging Potential 0 · Locked" else "⚒ Forging Potential $fp", color = col, fontSize = 11.sp, lineHeight = 13.sp,
        fontWeight = FontWeight.Black, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
      )
      Text(
        if (locked) "wearable" else "−${ForgingPotential.COST_MIN}–${ForgingPotential.COST_MAX}/craft",
        color = Palette.ParchmentDark, fontSize = 9.sp, lineHeight = 11.sp, maxLines = 1, softWrap = false,
      )
    }
    Box(Modifier.padding(top = 2.dp).fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFF2A2018))) {
      Box(Modifier.fillMaxWidth((fp / ForgingPotential.MAX.toFloat()).coerceIn(0f, 1f)).height(5.dp).background(col))
    }
  }
}

/** The Set section of a tooltip: set name, its pieces (✔ worn; Session 75: the rare one says so), its bonuses, lit when active, and where it falls. */
@Composable
fun SetBlock(set: ItemSet, hero: HeroState) {
  val worn = hero.equipment.piecesOf(set)
  val green = Color(Rarity.SET.color)
  Spacer(Modifier.height(5.dp))
  Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(Color(0xFF14240F)).border(1.dp, green.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
      .padding(horizontal = 6.dp, vertical = 4.dp),
  ) {
    Text(
      set.displayName, color = green, fontFamily = MedievalFont, fontWeight = FontWeight.Black,
      fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
    )
    val wornNames = hero.equipment.items.values.map { it.name }.toSet()
    set.pieces.forEach { p ->
      val has = p.name in wornNames
      Text(
        (if (has) "✔ " else "· ") + p.name + (if (p.weight < com.example.froddom.domain.SetPiece.CORE) " (rare)" else ""), color = if (has) green else Palette.ParchmentDark, fontSize = 10.sp, lineHeight = 12.sp,
        maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
      )
    }
    Spacer(Modifier.height(2.dp))
    set.tooltipLines(worn).forEach { (text, active) ->
      Text(
        text, color = if (active) Palette.Good else Color(0xFF8A8270), fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold,
      )
    }
    Text("Drops at iLvl ${set.minItemLevel}–${set.maxItemLevel}", color = Palette.ParchmentDark, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, softWrap = false)
  }
}

/** Session 56: one of the crafting materials in the pouch: a Woodland Crafting Orb or, with no [orb], the Forge Shards. */
data class Material(val orb: CraftOrb?) {
  val name: String get() = orb?.displayName ?: "Forge Shards"
  val color: Color get() = orb?.let { Color(it.color) } ?: ShardColor
  fun count(hero: HeroState): Int = orb?.let { hero.orbs[it] } ?: hero.forgeShards

  companion object {
    val ALL: List<Material> = listOf(Material(null)) + CraftOrb.entries.map { Material(it) }
  }
}

/**
 * Session 38: the crafting materials as a grid of equal pills on two rows, each an icon and a count (Session 56: the Forge Shards lead them, and a tap on
 * one says what it is: [MaterialDetail]). [compact] is the Pack's slimmer version.
 */
@Composable
fun MaterialGrid(hero: HeroState, picked: Material?, onPick: (Material) -> Unit, modifier: Modifier = Modifier, compact: Boolean = false) {
  val shape = RoundedCornerShape(7.dp)
  Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 5.dp)) {
    Material.ALL.chunked(5).forEach { row ->
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        row.forEach { m ->
          val n = m.count(hero)
          val held = n > 0
          Row(
            Modifier.weight(1f).clip(shape).background(if (m == picked) Color(0xFF5A4020) else Color(0xFF3A2814))
              .border(1.dp, if (m == picked) Color.White else if (held) m.color.copy(alpha = 0.7f) else Color(0xFF5A4A34), shape).clickable { onPick(m) }
              .padding(vertical = if (compact) 5.dp else 7.dp),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
          ) {
            GlyphText(
              m.orb?.icon ?: "◆", color = m.color.copy(alpha = if (held) 1f else 0.5f), fontSize = if (n > 99) 10.sp else 12.sp, lineHeight = 15.sp, maxLines = 1, softWrap = false,
            )
            Spacer(Modifier.width(if (n > 99) 1.dp else 2.dp))
            Text(
              if (n > 999) "999+" else "$n", color = if (held) Palette.Parchment else Palette.ParchmentDark, fontSize = if (n > 99) 9.sp else 12.sp, lineHeight = 15.sp,
              fontWeight = FontWeight.Black, maxLines = 1, softWrap = false,
            )
          }
        }
        repeat(5 - row.size) { Spacer(Modifier.weight(1f)) } // Session 98: nine of them, in pills of one width
      }
    }
  }
}

/** Session 56: what a crafting material is, how many the hero has and where it is used. */
@Composable
fun MaterialDetail(m: Material, hero: HeroState) {
  GlyphText(
    "${m.orb?.icon ?: "◆"} ${m.name}", color = m.color, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 15.sp, lineHeight = 18.sp,
  )
  Text("You have ${m.count(hero)}", color = Palette.Parchment, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
  Spacer(Modifier.height(4.dp))
  Text(m.orb?.description ?: "Garrick tempers gear with them and trades them for orbs.", color = Palette.Parchment, fontSize = 12.sp, lineHeight = 15.sp)
  Spacer(Modifier.height(4.dp))
  GlyphText(
    when {
      m.orb == null -> "Salvage gear for more, or gather them in the wilds."
      m.orb == CraftOrb.STARFALL -> "Used at the Rift Stone, the Astrolabe or Garrick's Orb Bench. Never for sale: Guardians of Visions and of Rift Tiers 5–15 leave them, and Aelira, Malakor and Aurelion."
      m.orb.forSale -> "Used at Garrick's Orb Bench. He sells one for ◆${m.orb.shardPrice}."
      else -> "Used at Garrick's Orb Bench. Never for sale, only found."
    },
    color = Palette.ParchmentDark, fontSize = 11.sp, lineHeight = 14.sp,
  )
}

/** Session 38: a Unique's rule-breaking power, in amber: the first thing its card says after who can wear it. */
@Composable
private fun UniquePowerBlock(item: Item, power: UniquePower) {
  val amber = Color(0xFFFFB84A)
  val shape = RoundedCornerShape(6.dp)
  Column(
    Modifier.padding(top = 4.dp).fillMaxWidth().clip(shape).background(Color(0xFF33200A)).border(1.dp, amber.copy(alpha = 0.7f), shape)
      .padding(horizontal = 6.dp, vertical = 4.dp),
  ) {
    GlyphText("★ ${power.title}", color = amber, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 13.sp, lineHeight = 15.sp)
    Text(power.describe(item.itemLevel), color = Color(0xFFFFDFA6), fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold)
    item.unique?.let { u ->
      Text("Unique · drops at iLvl ${u.minItemLevel}–${u.maxItemLevel}" + (if (u.riftOnly) ", in Rifts only" else ""), color = Palette.ParchmentDark, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, softWrap = false)
    }
  }
}

/** Session 14: a small caps label over a tooltip block (Implicit / Prefixes / Suffixes). */
@Composable
private fun TooltipHeading(text: String) {
  Text(
    text.uppercase(), color = Color(0xFFA8977A), fontSize = 9.sp, lineHeight = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp,
    maxLines = 1, softWrap = false, modifier = Modifier.padding(top = 2.dp),
  )
}

@Composable
private fun StatText(text: String, color: Color) {
  Text(text, color = color, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
}


/**
 * A fixed grid of [slots] item tiles, [columns] wide, sized so every row fits the space it is given:
 * nothing scrolls and nothing is clipped, whatever the screen height.
 */
@Composable
fun AdaptiveItemGrid(
  slots: Int,
  columns: Int,
  itemAt: (Int) -> Item?,
  isSelected: (Int) -> Boolean,
  onPick: (Int) -> Unit,
  modifier: Modifier = Modifier,
  maxTile: Dp = 60.dp,
  slotAt: (Int) -> Slot? = { null },
  /** Session 25: tiles drawn faded (the Pack's items the Loot Filter would hide on the ground). */
  isDimmed: (Int) -> Boolean = { false },
  /** Session 76: up to two more [columns] where that makes the tiles bigger (a wide, low panel on an upright phone). */
  flexible: Boolean = false,
) {
  val gap = 5.dp
  BoxWithConstraints(modifier) {
    fun rows(columns: Int) = (slots + columns - 1) / columns
    // Session 9: a low floor, so a narrow panel shrinks the tiles instead of pushing the last columns off-screen.
    fun tile(columns: Int): Dp {
      val byWidth = (maxWidth - gap * (columns - 1)) / columns
      val byHeight = (maxHeight - gap * (rows(columns) - 1)) / rows(columns)
      return minOf(byWidth, byHeight, maxTile).coerceAtLeast(16.dp)
    }
    val columns = if (flexible) (columns..columns + 2).maxBy { tile(it).value } else columns
    val rows = rows(columns)
    val tile = tile(columns)
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
      for (r in 0 until rows) {
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
          for (c in 0 until columns) {
            val i = r * columns + c
            if (i >= slots) break
            val item = itemAt(i)
            Box(Modifier.alpha(if (item != null && isDimmed(i)) DIMMED_ALPHA else 1f)) {
              ItemTile(item, slotAt(i), item != null && isSelected(i), tile, { if (item != null) onPick(i) })
            }
          }
        }
      }
    }
  }
}

/**
 * The hero's 24-slot bag as a 6 × 4 grid: every slot visible at once. Session 25: given the hero's [filter], items
 * it would hide on the ground (e.g. off-hands with the Off-Hand toggle off) are faded, but stay selectable so they
 * can still be sold, salvaged or equipped.
 */
@Composable
fun BagGrid(
  bag: List<Item>, selectedId: Long?, onPick: (Item) -> Unit, modifier: Modifier = Modifier,
  filter: LootFilter? = null, heroClass: HeroClass? = null, flexible: Boolean = false,
) {
  AdaptiveItemGrid(
    slots = HeroState.BAG_CAPACITY, columns = BAG_COLUMNS, itemAt = { bag.getOrNull(it) },
    isSelected = { bag.getOrNull(it)?.id == selectedId }, onPick = { onPick(bag[it]) }, modifier = modifier,
    isDimmed = { i -> val item = bag.getOrNull(i); item != null && filter != null && heroClass != null && !filter.shows(item, heroClass) },
    flexible = flexible,
  )
}

private const val DIMMED_ALPHA = 0.35f

const val BAG_COLUMNS = 6

/** "● 120  ◆ 14": gold and Forge Shards. */
@Composable
fun PurseText(gold: Int, shards: Int, sizeSp: Int = 15) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    GlyphText("● $gold", color = Palette.Gold, fontWeight = FontWeight.Black, fontSize = sizeSp.sp, maxLines = 1, softWrap = false)
    Spacer(Modifier.width(8.dp))
    GlyphText("◆ $shards", color = ShardColor, fontWeight = FontWeight.Black, fontSize = sizeSp.sp, maxLines = 1, softWrap = false)
  }
}

val ShardColor = Color(0xFFC89BFF)

/**
 * The hero's full stat sheet (shown when nothing is selected). Damage is split into the flat bonus
 * added to every hit and the percentage multiplier; armour is shown as the physical damage
 * reduction it gives against a typical hit at the hero's level.
 */
@Composable
fun HeroSheet(hero: HeroState, modifier: Modifier = Modifier) {
  val s = hero.stats
  val caster = hero.heroClass.isCaster
  val pct = s.damagePct + if (caster) s.spellPowerPct else 0
  val hit = ((hero.heroClass.baseDamage + s.flatDamage) * (1 + pct / 100f)).toInt()
  val refHit = CombatEngine.typicalHit(hero.level)
  val reduction = CombatEngine.physicalReductionPct(s.armour, refHit)
  val rows = buildList {
    add("Hit damage" to "~$hit")
    add("Flat Damage" to "+${s.flatDamage}")
    add("+% Damage" to "${if (s.damagePct >= 0) "+" else ""}${s.damagePct}%")
    if (caster || s.spellPowerPct != 0) add("Spell Power" to "+${s.spellPowerPct}%")
    StatKind.entries.forEach { k ->
      if (k == StatKind.FLAT_DAMAGE || k == StatKind.DAMAGE_PCT || k == StatKind.SPELL_POWER || k == StatKind.ARMOUR_PCT || k == StatKind.MAX_HP_PCT) return@forEach // the last two are already in Armour and Max HP
      val v = k.of(s)
      if (v != 0 || k == StatKind.MAX_HP || k == StatKind.MAX_MANA || k == StatKind.ARMOUR) {
        // Session 115: Crit Chance as it counts, and under it what the rest of it is worth.
        add(k.label to (if (k == StatKind.CRIT) "${CritOverflow.chance(v)}%" else if (k.percent) "$v%" else "$v"))
        if (k == StatKind.CRIT) CritOverflow.note(v)?.let { add("" to "($it)") }
      }
    }
    add("Physical Reduction:" to "$reduction%")
  }
  Column(modifier) {
    // Session 7: the hero's hand-inked portrait, breathing with a flourish now and then.
    // Session 11: top-aligned, so a 2-line Act heading grows the block downward and never lifts "Hero Sheet" off the top.
    Row(verticalAlignment = Alignment.Top) {
      SpriteFigure(
        SpriteId.of(hero.heroClass), Modifier.size(64.dp, 78.dp).clip(RoundedCornerShape(8.dp)).background(Color(0x443B5A2E)),
        feetY = 0.97f, bodyFraction = 0.9f, flourishEvery = 3.5f, flourishSecs = 0.6f, fitWidth = true,
      )
      Spacer(Modifier.width(8.dp))
      Column {
        Text("Hero Sheet", color = Palette.Gold, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 15.sp, maxLines = 1, softWrap = false)
        Text(
          "Lv ${hero.level} ${hero.heroClass.displayName}", color = Palette.Parchment, fontSize = 12.sp, fontWeight = FontWeight.Bold,
          maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        )
        Text(
          // Session 10: the Act heading wraps instead of clipping.
          Chronicle.currentAct(hero)?.fullHeading ?: "The Crown remade", color = Palette.ParchmentDark, fontSize = 10.sp, lineHeight = 12.sp,
          maxLines = 3, overflow = TextOverflow.Ellipsis,
        )
      }
    }
    Spacer(Modifier.height(4.dp))
    rows.forEach { (k, v) ->
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(k, color = Palette.ParchmentDark, fontSize = 12.sp, lineHeight = 15.sp, maxLines = 1, softWrap = false, modifier = Modifier.weight(1f), overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.width(6.dp))
        Text(v, color = if (k.isEmpty()) Palette.Gold else Palette.Parchment, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
      }
    }
    Text(
      "Reduction vs a typical Lv ${hero.level} hit (${refHit.toInt()} dmg); bigger hits get through more.", color = Palette.ParchmentDark,
      fontSize = 10.sp, lineHeight = 12.sp,
    )
    Spacer(Modifier.height(6.dp))
    Text("Tap gear to compare, equip, sell or salvage.", color = Palette.ParchmentDark, fontSize = 11.sp, lineHeight = 13.sp)
  }
}
