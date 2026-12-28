package com.example.froddom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.OrbCrafting
import com.example.froddom.domain.RiftCrest
import com.example.froddom.domain.RiftCrests
import com.example.froddom.domain.RiftJuice
import com.example.froddom.domain.RiftModifier
import com.example.froddom.domain.Rifts
import com.example.froddom.domain.StarfallFate
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette

private val Danger = Color(0xFFFF8A7A)
private val Plain = Color(0xFFCFC0E0)

/** Session 55: a Rift Crest's card: its tier and what waits there, every modifier with what it does, and what they pay. */
@Composable
fun CrestDetail(item: Item, crest: RiftCrest, modifier: Modifier = Modifier) {
  Column(modifier) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      CrestIcon(crest.tier, Modifier.padding(end = 6.dp).size(46.dp))
      Column(Modifier.weight(1f)) {
        Text(
          item.name, color = Color(item.rarity.color), fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 16.sp, lineHeight = 19.sp,
          maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        Text(
          "${item.rarity.displayName} Rift Crest · Monsters Lv ${Rifts.monsterLevel(crest.tier)} · Max iLvl ${item.itemLevel}", color = Palette.ParchmentDark, fontSize = 11.sp,
          lineHeight = 13.sp,
        )
      }
    }
    crest.fate?.let { SealedBadge(it, Modifier.padding(top = 4.dp)) }
    Spacer(Modifier.height(4.dp))
    if (crest.mods.isEmpty()) {
      Text("No modifiers yet. An Acorn of Transmutation wakes it.", color = Palette.Parchment, fontSize = 12.sp, lineHeight = 15.sp)
    } else {
      CrestModifiers(crest.mods, crest.juice, details = true, power = crest.fate?.power ?: 1f)
      Text(
        "Modifiers ${crest.mods.size}/${if (item.rarity == com.example.froddom.domain.Rarity.RARE) RiftCrests.cap(crest.fate) else 2}", color = Palette.ParchmentDark, fontSize = 10.sp,
        lineHeight = 12.sp, maxLines = 1, softWrap = false, modifier = Modifier.padding(top = 3.dp),
      )
    }
    Spacer(Modifier.height(4.dp))
    Text(
      "Set it in the Rift Stone's altar, in Oakhaven Watch or the Astronomer's Lee. It is used up when the Rift opens.", color = Color(0xFFE6C8FF), fontSize = 11.sp, lineHeight = 14.sp,
      fontStyle = FontStyle.Italic,
    )
  }
}

/** The modifiers, the brutal ones in red, and what they pay. */
@Composable
fun CrestModifiers(mods: List<RiftModifier>, juice: RiftJuice, details: Boolean = false, power: Float = 1f) {
  if (mods.isEmpty()) Text("No modifiers: a plain Rift, plain rewards.", color = Plain, fontSize = 12.sp, lineHeight = 14.sp, maxLines = 1, softWrap = false)
  mods.forEach { m ->
    GlyphText(
      "◆ ${m.labelAt(power)}", color = if (m.brutal) Danger else Palette.Parchment, fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold,
      maxLines = 2, overflow = TextOverflow.Ellipsis,
    )
    if (details && m.detail.isNotEmpty()) Text(m.detailAt(power), color = Palette.ParchmentDark, fontSize = 10.sp, lineHeight = 12.sp)
  }
  if (juice == RiftJuice()) return
  Spacer(Modifier.height(3.dp))
  Text(
    "+${juice.quantity}% Item Quantity · +${juice.packSize}% Pack Size", color = Palette.Gold, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Black,
    maxLines = if (details) 2 else 1, softWrap = details, overflow = TextOverflow.Ellipsis,
  )
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    Text("+${juice.runes}% Crown-Runes", color = Palette.Gold, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
    JuiceTag(juice.crests)
  }
}

// ---- Session 98: Map Juice and the Star-Seal ----

/** From this much Map Juice on a map is primed: it will likely pay for the next. */
const val HIGH_JUICE = 80
private val PrimedViolet = Color(0xFF4A2478)
private val PrimedGold = Color(0xFFFFE27A)

/** Map Juice: plain gold, and from [HIGH_JUICE] up a radiant gold on violet. */
@Composable
fun JuiceTag(juice: Int) {
  val shape = RoundedCornerShape(6.dp)
  val primed = juice >= HIGH_JUICE
  GlyphText(
    (if (primed) "✦ " else "") + "+$juice% Map Juice (J)", color = if (primed) PrimedGold else Palette.Gold, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false,
    modifier = if (primed) Modifier.clip(shape).background(PrimedViolet).border(1.dp, PrimedGold, shape).padding(horizontal = 5.dp, vertical = 1.dp) else Modifier,
  )
}

/** "★ Star-Sealed", in the colour of the [fate] the map met. */
@Composable
fun SealedTag(fate: StarfallFate, modifier: Modifier = Modifier, fontSize: TextUnit = 11.sp) {
  val shape = RoundedCornerShape(6.dp)
  val color = Color(fate.color)
  GlyphText(
    "★ Star-Sealed", color = color, fontSize = fontSize, lineHeight = 13.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false,
    modifier = modifier.clip(shape).background(Color(0xFF1C1434)).border(1.dp, color, shape).padding(horizontal = 5.dp, vertical = 1.dp),
  )
}

/** The tag, which fate it was and what that did. It stands where the orbs were. */
@Composable
fun SealedBadge(fate: StarfallFate, modifier: Modifier = Modifier) {
  val shape = RoundedCornerShape(8.dp)
  Column(modifier.fillMaxWidth().clip(shape).background(Color(0xFF241A40)).border(1.dp, Color(fate.color).copy(alpha = 0.7f), shape).padding(horizontal = 7.dp, vertical = 5.dp)) {
    // Beside the tag there is room for the name of the fate, but not on the narrowest cards.
    BoxWithConstraints {
      val name: @Composable () -> Unit = { Text(if (fate == StarfallFate.UNCHANGED) "Unchanged" else fate.label, color = Color(fate.color), fontFamily = MedievalFont, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false) }
      if (maxWidth >= 250.dp) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { SealedTag(fate); name() } else Column { SealedTag(fate); name() }
    }
    Text(fate.effect + " No orb works on it any more.", color = Palette.Parchment, fontSize = 11.sp, lineHeight = 13.sp, modifier = Modifier.padding(top = 2.dp))
  }
}

/** The bagged Crests, highest tier first, to set in the altar with a tap. [inserted] is the one in it now. */
@Composable
fun CrestShelf(hero: HeroState, inserted: Long?, onPick: (Item) -> Unit) {
  val crests = hero.bag.filter { it.crest != null }.sortedWith(compareByDescending<Item> { it.crest!!.tier }.thenByDescending { it.crest!!.mods.size })
  Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF33202A)).border(1.dp, Color(0xFFB0523A), RoundedCornerShape(10.dp))
      .padding(horizontal = 8.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.padding(end = 8.dp)) {
      Text("Rift Altar", color = Color(0xFFFFC9A0), fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 13.sp, lineHeight = 15.sp, maxLines = 1, softWrap = false)
      Text(if (inserted != null) "Crest set" else "Set a Crest", color = Plain, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, softWrap = false)
    }
    if (crests.isEmpty()) {
      Text(
        "No Crests. Rift and Vision Guardians leave them, and late bosses.", color = Plain, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
      )
    } else {
      Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        crests.forEach { c -> ItemTile(c, null, c.id == inserted, 38.dp, { onPick(c) }) }
      }
    }
  }
}

private val CREST_ORBS = listOf(
  CraftOrb.TRANSMUTATION to "Acorn", CraftOrb.ALTERATION to "Alter", CraftOrb.REGAL to "Regal", CraftOrb.CHAOS to "Chaos", CraftOrb.EXALT to "Exalt", CraftOrb.UNMAKING to "Strip",
)

/**
 * The orbs that work a Crest, as two rows of buttons. An Exalt is too rare for a slip of the thumb: it asks for a second tap. Session 98: so does an Orb of Starfall, in a row of its own once
 * the hero has one; a Star-Sealed map shows what became of it instead.
 */
@Composable
fun CrestOrbs(item: Item, hero: HeroState, onUse: (CraftOrb) -> Unit) {
  RiftCrests.fateOf(item)?.let { SealedBadge(it); return }
  var armed by remember(item) { mutableStateOf(false) }
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    CREST_ORBS.chunked(3).forEach { row ->
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        row.forEach { (orb, label) ->
          val ready = OrbCrafting.blocker(orb, item, hero) == null
          val color = Color(orb.color)
          val confirm = orb == CraftOrb.EXALT && armed
          val shape = RoundedCornerShape(8.dp)
          Row(
            Modifier.weight(1f).clip(shape).background(if (confirm) Color(0xFF6A4A10) else Color(0xFF3A2814)).border(1.5.dp, if (ready) color else Color(0xFF5A4A34), shape)
              .clickable(enabled = ready) { if (orb == CraftOrb.EXALT && !armed) armed = true else { armed = false; onUse(orb) } }
              .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              if (confirm) "Sure?" else label, color = if (ready) color else Color(0xFF8A7A60), fontWeight = FontWeight.Black, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1,
              softWrap = false, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
            )
            Text(" ×${hero.orbs[orb]}", color = if (ready) Palette.Parchment else Color(0xFF8A7A60), fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1, softWrap = false)
          }
        }
      }
    }
    if (hero.orbs[CraftOrb.STARFALL] > 0) StarfallButton(item, hero) { onUse(CraftOrb.STARFALL) }
  }
}

/** Session 98: the Orb of Starfall's own button, which says what it does before it asks if the hero is sure. */
@Composable
private fun StarfallButton(item: Item, hero: HeroState, onUse: () -> Unit) {
  var armed by remember(item) { mutableStateOf(false) }
  val ready = OrbCrafting.blocker(CraftOrb.STARFALL, item, hero) == null
  val color = Color(CraftOrb.STARFALL.color)
  val shape = RoundedCornerShape(8.dp)
  Row(
    Modifier.fillMaxWidth().clip(shape).background(if (armed) Color(0xFF5A2A7A) else Color(0xFF2E1C46)).border(1.5.dp, if (ready) color else Color(0xFF5A4A34), shape)
      .clickable(enabled = ready) { if (!armed) armed = true else { armed = false; onUse() } }.padding(horizontal = 6.dp, vertical = 6.dp),
    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
  ) {
    GlyphText(
      if (armed) "✷ Seal it for good? Tap again" else if (ready) "✷ Starfall ×${hero.orbs[CraftOrb.STARFALL]} · seals the map" else "✷ Starfall ×${hero.orbs[CraftOrb.STARFALL]} · Rare maps only",
      color = if (ready) color else Color(0xFF8A7A60), fontWeight = FontWeight.Black, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1, softWrap = false,
    )
  }
}
