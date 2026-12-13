package com.example.froddom.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.froddom.domain.Item
import com.example.froddom.domain.QuestStage
import com.example.froddom.engine.NpcKind
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette

@Composable
private fun NpcPortrait(kind: NpcKind, modifier: Modifier) {
  Canvas(modifier.clip(CircleShape).background(Color(0xFF3B5A2E)).border(3.dp, Palette.Gold, CircleShape)) {
    val u = size.minDimension * 0.6f
    val feetY = if (kind == NpcKind.ELDER) size.height * 0.5f + u * 0.75f else size.height * 0.5f + u * 0.55f
    drawNpc(kind, Offset(size.width / 2f, feetY), u, Stroke(u * 0.05f), 0f)
  }
}

@Composable
fun ElderDialog(vm: GameViewModel) {
  @Suppress("UNUSED_VARIABLE") val v = vm.heroVersion
  val g = vm.engine ?: return
  val hero = g.hero
  val q = hero.quest
  Box(
    Modifier.fillMaxSize().background(Color(0x99000000))
      .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
      .windowInsetsPadding(WindowInsets.safeDrawing).padding(10.dp),
    contentAlignment = Alignment.BottomCenter,
  ) {
    Row(
      Modifier.widthIn(max = 640.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Palette.Parchment)
        .border(3.dp, Palette.Ink, RoundedCornerShape(16.dp)).padding(12.dp),
      verticalAlignment = Alignment.Top,
    ) {
      NpcPortrait(NpcKind.ELDER, Modifier.size(92.dp))
      Spacer(Modifier.width(12.dp))
      Column(Modifier.weight(1f)) {
        Text(
          "Elder Badger Aldous", fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 18.sp, color = Palette.Leather,
          maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Column(Modifier.heightIn(max = 150.dp).verticalScroll(rememberScrollState())) {
          Text(q.elderDialogue(hero.profile.name), color = Palette.Ink, fontSize = 14.sp, lineHeight = 19.sp, fontFamily = MedievalFont)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          when (q.stage) {
            QuestStage.NOT_STARTED -> ParchmentButton("Accept: Clear the Briar Hollow", { vm.acceptQuest(); vm.closeModal() }, primary = true)
            QuestStage.READY_TO_TURN_IN -> ParchmentButton("Turn in quest", { vm.turnInQuest(); vm.closeModal() }, primary = true)
            else -> Unit
          }
          ParchmentButton("Farewell", vm::closeModal)
        }
      }
    }
  }
}

private sealed interface ShopPick {
  data class Stock(val id: Long) : ShopPick
  data class Bag(val id: Long) : ShopPick
}

@Composable
fun MerchantDialog(vm: GameViewModel) {
  @Suppress("UNUSED_VARIABLE") val v = vm.heroVersion
  val g = vm.engine ?: return
  val hero = g.hero
  var pick by remember { mutableStateOf<ShopPick?>(null) }
  ModalFrame {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      NpcPortrait(NpcKind.QUARTERMASTER, Modifier.size(40.dp))
      Spacer(Modifier.width(8.dp))
      Column(Modifier.weight(1f)) {
        Text(
          "Quartermaster Bramwell", color = Palette.Parchment, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 17.sp,
          lineHeight = 19.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        )
        Text(
          "\"Fine gear for fine critters, ${hero.profile.name}. Coin first, mind!\"", color = Palette.ParchmentDark, fontSize = 11.sp,
          lineHeight = 13.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        )
      }
      Text("● ${hero.gold}", color = Palette.Gold, fontWeight = FontWeight.Black, fontSize = 17.sp, maxLines = 1, softWrap = false)
      Spacer(Modifier.width(10.dp))
      CloseButton(vm::closeModal)
    }
    Spacer(Modifier.height(6.dp))
    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      SectionBox(Modifier.width(250.dp).fillMaxHeight()) {
        SectionTitle("For Sale")
        Spacer(Modifier.height(4.dp))
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          if (g.shopStock.isEmpty()) Text("Sold out! Rest at the fire to restock.", color = Palette.ParchmentDark, fontSize = 12.sp)
          g.shopStock.forEach { item ->
            StockRow(item, pick == ShopPick.Stock(item.id), affordable = hero.gold >= item.buyPrice) { pick = ShopPick.Stock(item.id) }
          }
        }
      }
      SectionBox(Modifier.weight(1f).fillMaxHeight()) {
        SectionTitle("Your Bag ${hero.bag.size}/${com.example.froddom.domain.HeroState.BAG_CAPACITY}")
        Spacer(Modifier.height(4.dp))
        BagGrid(hero.bag, (pick as? ShopPick.Bag)?.id) { pick = ShopPick.Bag(it.id) }
      }
      SectionBox(Modifier.width(250.dp).fillMaxHeight()) {
        val selected: Item? = when (val p = pick) {
          is ShopPick.Stock -> g.shopStock.firstOrNull { it.id == p.id }
          is ShopPick.Bag -> hero.bag.firstOrNull { it.id == p.id }
          null -> null
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
          if (selected == null) {
            Text("Tap a ware to compare it with your gear, or one of your items to sell it.", color = Palette.ParchmentDark, fontSize = 12.sp, lineHeight = 16.sp)
          } else {
            ItemDetail(selected, hero, equipped = false)
          }
        }
        if (selected != null) {
          Spacer(Modifier.height(6.dp))
          if (pick is ShopPick.Stock) {
            ParchmentButton(
              "Buy ●${selected.buyPrice}", { if (vm.buy(selected) == true) pick = ShopPick.Bag(selected.id) },
              Modifier.fillMaxWidth(), primary = true, enabled = hero.gold >= selected.buyPrice,
            )
          } else {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              ParchmentButton("Equip", { vm.equip(selected); pick = null }, Modifier.weight(1f))
              ParchmentButton("Sell ●${selected.sellPrice}", { vm.sell(selected); pick = null }, Modifier.weight(1f), primary = true)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun StockRow(item: Item, selected: Boolean, affordable: Boolean, onClick: () -> Unit) {
  Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(if (selected) Color(0xFF5A4020) else Color.Transparent)
      .clickable(onClick = onClick).padding(2.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    ItemTile(item, null, selected, 40.dp, onClick)
    Spacer(Modifier.width(6.dp))
    Text(
      item.name, color = Color(item.rarity.color), fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold,
      maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
    )
    Spacer(Modifier.width(4.dp))
    Text(
      "●${item.buyPrice}", color = if (affordable) Palette.Gold else Palette.Bad, fontSize = 12.sp, fontWeight = FontWeight.Black,
      maxLines = 1, softWrap = false,
    )
  }
}
