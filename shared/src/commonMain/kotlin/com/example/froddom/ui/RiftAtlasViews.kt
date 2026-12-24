package com.example.froddom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import com.example.froddom.domain.AtlasMod
import com.example.froddom.domain.AtlasNode
import com.example.froddom.domain.AtlasPerk
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.RiftAtlas
import com.example.froddom.domain.RiftPlan
import com.example.froddom.domain.RiftRolls
import com.example.froddom.domain.Rifts
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette

private val StarBlue = Color(0xFF8FD8FF)
private val Pale = Color(0xFFCFC0E0)

/** Session 72: the modifiers the Rift Stone rolled onto a Rift, in star blue. */
@Composable
fun AtlasModLines(mods: List<AtlasMod>, details: Boolean = false) = mods.forEach { m ->
  GlyphText(
    "✦ ${m.label}", color = StarBlue, fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, maxLines = if (details) 2 else 1, softWrap = details,
    overflow = TextOverflow.Ellipsis,
  )
  if (details) Text(m.detail, color = Palette.ParchmentDark, fontSize = 10.sp, lineHeight = 12.sp)
}

/** Session 72: what is rolled onto the Rift on offer and what it pays, and the button that rolls anew. */
@Composable
fun RiftRollPanel(hero: HeroState, plan: RiftPlan, onRoll: () -> Unit) {
  val blocker = RiftRolls.blocker(hero, plan)
  Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF1C2A3E)).border(1.dp, StarBlue.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
      .padding(horizontal = 8.dp, vertical = 5.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f)) {
      Text(
        "Empower with Modifiers", color = StarBlue, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 13.sp, lineHeight = 15.sp, maxLines = 1, softWrap = false,
        overflow = TextOverflow.Ellipsis,
      )
      if (plan.atlas.isEmpty()) {
        Text("Roll 1–${RiftRolls.MAX_MODS} onto this Rift: more danger, better loot.", color = Pale, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
      } else {
        AtlasModLines(plan.atlas)
        val j = AtlasMod.pays(plan.atlas)
        Text(
          "+${j.quantity}% Items · +${j.rarity} Magic Find · +${j.runes}% Crown-Runes", color = Palette.Gold, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Black,
          maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
      }
      if (blocker != null) Text(blocker, color = Color(0xFFFFB38A), fontSize = 10.sp, lineHeight = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    Spacer(Modifier.width(6.dp))
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      ParchmentButton(if (plan.atlas.isEmpty()) "Roll Mods" else "Reroll Mods", onRoll, primary = true, enabled = blocker == null)
      GlyphText("● ${RiftRolls.gold(plan.tier)} ◆ ${RiftRolls.shards(plan.tier)}", color = Palette.Gold, fontSize = 10.sp, lineHeight = 13.sp, maxLines = 1, softWrap = false)
    }
  }
}

private fun AtlasNode.says(percent: Int): String = when (perk) {
  AtlasPerk.UNIQUES -> "+$percent% Unique drop chance (Guardians, Solarius, Aurelion)"
  AtlasPerk.RUNE_TIER -> "+$percent% chance a Rift's Crown-Rune is Rare"
  AtlasPerk.PACKS -> "+$percent% Rift pack size"
  AtlasPerk.RELICS -> "+$percent% chance of a bonus boss Relic (T${RiftAtlas.FIRST_TIER}+ Guardians, Solarius, Aurelion)"
}

/** Session 72: the Shattered Crown Atlas: how points are earned, and four short branches to spend them on. */
@Composable
fun AtlasTree(atlas: RiftAtlas, wide: Boolean, onAllocate: (String) -> Unit) {
  Text(
    "Atlas Points: ${atlas.points}", color = Palette.Gold, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 15.sp, lineHeight = 17.sp, maxLines = 1, softWrap = false,
  )
  Text(
    "Earned ${atlas.earned}/${RiftAtlas.MAX_POINTS}, shared by all your heroes. Close Tiers ${RiftAtlas.FIRST_TIER}–${Rifts.SUMMIT_TIER} (+1) or ${Rifts.SUMMIT_TIER + 1}–${Rifts.STARFALL_TIER} (+2); " +
      "fell Solarius or Aurelion (+${RiftAtlas.FIRST_FALL}, then +1 every ${RiftAtlas.FALLS_A_POINT} falls).",
    color = Pale, fontSize = 11.sp, lineHeight = 13.sp,
  )
  Spacer(Modifier.height(6.dp))
  val branches = AtlasPerk.entries.map { p -> RiftAtlas.NODES.filter { it.perk == p } }
  if (wide) branches.chunked(2).forEach { pair ->
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { pair.forEach { Branch(atlas, it, onAllocate, Modifier.weight(1f)) } }
  } else branches.forEach { Branch(atlas, it, onAllocate, Modifier.fillMaxWidth().padding(bottom = 6.dp)) }
}

@Composable
private fun Branch(atlas: RiftAtlas, nodes: List<AtlasNode>, onAllocate: (String) -> Unit, modifier: Modifier) {
  Column(modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF2A2238)).padding(horizontal = 8.dp, vertical = 5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
    nodes.forEach { n ->
      val rank = atlas.rank(n.id)
      val blocker = atlas.blocker(n.id)
      val full = rank == n.maxRank
      Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
          GlyphText(
            (if (n.after != null) "◆ " else "✦ ") + "${n.name} $rank/${n.maxRank}", color = if (full) Palette.Gold else if (rank > 0) StarBlue else Palette.Parchment, fontSize = 13.sp,
            lineHeight = 15.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
          )
          Text((if (rank == 0) "Each rank: " else "") + n.says(n.perRank * rank.coerceAtLeast(1)), color = Pale, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
          if (blocker != null && !full && atlas.points > 0) Text(blocker, color = Color(0xFFFFB38A), fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, softWrap = false)
        }
        Spacer(Modifier.width(6.dp))
        ParchmentButton(if (full) "Full" else "+1", { onAllocate(n.id) }, Modifier.width(46.dp), primary = true, enabled = blocker == null)
      }
    }
  }
}
