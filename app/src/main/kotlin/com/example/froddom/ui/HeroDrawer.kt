package com.example.froddom.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.PassiveNode
import com.example.froddom.domain.PassiveTree
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.QuestState
import com.example.froddom.domain.Slot
import com.example.froddom.engine.Zone
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette

private val PanelShape = RoundedCornerShape(14.dp)

/** Full-screen leather-and-parchment frame shared by the drawer and the shop. */
@Composable
fun ModalFrame(content: @Composable ColumnScope.() -> Unit) {
  Box(
    Modifier.fillMaxSize().background(Color(0xCC000000))
      .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
      .windowInsetsPadding(WindowInsets.safeDrawing).padding(6.dp),
  ) {
    Column(
      Modifier.fillMaxSize().clip(PanelShape).background(Palette.LeatherDark).border(3.dp, Palette.Ink, PanelShape).padding(8.dp),
      content = content,
    )
  }
}

@Composable
fun SectionBox(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
  Column(
    modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF2A1C10)).border(1.5.dp, Color(0xFF6B5A40), RoundedCornerShape(10.dp))
      .padding(8.dp),
    content = content,
  )
}

@Composable
fun SectionTitle(text: String) {
  Text(
    text, color = Palette.Gold, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 14.sp, lineHeight = 16.sp,
    maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
  )
}

@Composable
private fun TabChip(text: String, selected: Boolean, onClick: () -> Unit) {
  val shape = RoundedCornerShape(10.dp)
  Box(
    Modifier.clip(shape).background(if (selected) Palette.Ember else Palette.Leather).border(2.dp, Palette.Ink, shape)
      .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp),
  ) {
    Text(
      text, color = if (selected) Palette.Ink else Palette.Parchment, fontWeight = FontWeight.Black, fontFamily = MedievalFont,
      fontSize = 13.sp, lineHeight = 15.sp, maxLines = 1, softWrap = false,
    )
  }
}

@Composable
fun CloseButton(onClick: () -> Unit) {
  Box(
    Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(Palette.Blood).border(2.dp, Palette.Ink, RoundedCornerShape(10.dp))
      .clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) { Text("✕", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false) }
}

@Composable
fun HeroDrawer(vm: GameViewModel, tab: DrawerTab) {
  @Suppress("UNUSED_VARIABLE") val version = vm.heroVersion // recompose when gear/bag/passives change
  val g = vm.engine ?: return
  val hero = g.hero
  ModalFrame {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      Portrait(hero.heroClass, Modifier.size(40.dp))
      Spacer(Modifier.width(8.dp))
      Column(Modifier.weight(1f)) {
        Text(
          hero.profile.name, color = Palette.Parchment, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 17.sp,
          lineHeight = 19.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        )
        Text(
          "Level ${hero.level} ${hero.heroClass.displayName} · ● ${hero.gold}", color = Palette.Gold, fontSize = 11.sp,
          lineHeight = 13.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        DrawerTab.entries.forEach { t ->
          val label = if (t == DrawerTab.PASSIVES && hero.unspentPoints > 0) "${t.label} (${hero.unspentPoints})" else t.label
          TabChip(label, t == tab) { vm.setDrawerTab(t) }
        }
        Spacer(Modifier.width(4.dp))
        CloseButton(vm::closeModal)
      }
    }
    Spacer(Modifier.height(6.dp))
    Box(Modifier.fillMaxWidth().weight(1f)) {
      when (tab) {
        DrawerTab.GEAR -> GearTab(vm, hero, canSell = g.zone == Zone.OAKHAVEN_WATCH)
        DrawerTab.PASSIVES -> PassiveTab(vm, hero)
        DrawerTab.QUEST -> QuestTab(hero)
      }
    }
  }
}

private sealed interface Pick {
  data class Worn(val slot: Slot) : Pick
  data class Bagged(val id: Long) : Pick
}

@Composable
private fun GearTab(vm: GameViewModel, hero: HeroState, canSell: Boolean) {
  var pick by remember { mutableStateOf<Pick?>(null) }
  Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    SectionBox(Modifier.width(196.dp).fillMaxHeight()) {
      SectionTitle("Equipped")
      Spacer(Modifier.height(4.dp))
      Slot.entries.chunked(3).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          row.forEach { slot ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(56.dp)) {
              ItemTile(hero.equipment[slot], slot, pick == Pick.Worn(slot), 52.dp, { pick = Pick.Worn(slot) })
              Text(
                slot.displayName, color = Palette.ParchmentDark, fontSize = 9.sp, lineHeight = 11.sp, maxLines = 1, softWrap = false,
                overflow = TextOverflow.Clip,
              )
            }
          }
        }
        Spacer(Modifier.height(4.dp))
      }
      Spacer(Modifier.weight(1f))
      Text(
        "Bag ${hero.bag.size}/${HeroState.BAG_CAPACITY}", color = Palette.ParchmentDark, fontSize = 11.sp, maxLines = 1, softWrap = false,
      )
    }
    SectionBox(Modifier.weight(1f).fillMaxHeight()) {
      SectionTitle("Bag")
      Spacer(Modifier.height(4.dp))
      BagGrid(hero.bag, (pick as? Pick.Bagged)?.id) { pick = Pick.Bagged(it.id) }
    }
    SectionBox(Modifier.width(250.dp).fillMaxHeight()) {
      val selected: Item? = when (val p = pick) {
        is Pick.Worn -> hero.equipment[p.slot]
        is Pick.Bagged -> hero.bag.firstOrNull { it.id == p.id }
        null -> null
      }
      Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
        if (selected == null) HeroSheet(hero) else ItemDetail(selected, hero, equipped = pick is Pick.Worn)
      }
      if (selected != null) {
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          if (pick is Pick.Worn) {
            ParchmentButton("Unequip", { vm.unequip(selected.slot); pick = Pick.Bagged(selected.id) }, Modifier.weight(1f))
          } else {
            ParchmentButton("Equip", { vm.equip(selected); pick = Pick.Worn(selected.slot) }, Modifier.weight(1f), primary = true)
            ParchmentButton(
              if (canSell) "Sell ●${selected.sellPrice}" else "Camp only", { vm.sell(selected); pick = null },
              Modifier.weight(1f), enabled = canSell,
            )
          }
        }
      }
    }
  }
}

@Composable
fun BagGrid(bag: List<Item>, selectedId: Long?, onPick: (Item) -> Unit) {
  Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(5.dp)) {
    (0 until HeroState.BAG_CAPACITY).chunked(6).forEach { row ->
      Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        row.forEach { i ->
          val item = bag.getOrNull(i)
          ItemTile(item, null, item != null && item.id == selectedId, 46.dp, { if (item != null) onPick(item) })
        }
      }
    }
  }
}

@Composable
private fun PassiveTab(vm: GameViewModel, hero: HeroState) {
  var selectedId by remember { mutableStateOf<String?>(null) }
  val tm = rememberTextMeasurer()
  Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    SectionBox(Modifier.weight(1f).fillMaxHeight()) {
      Canvas(
        Modifier.fillMaxSize().pointerInput(Unit) {
          detectTapGestures { tap ->
            val pad = 34.dp.toPx()
            val hit = PassiveTree.nodes.minByOrNull { n ->
              (Offset(pad + n.x * (size.width - 2 * pad), pad + n.y * (size.height - 2 * pad)) - tap).getDistance()
            }
            if (hit != null) {
              val p = Offset(pad + hit.x * (size.width - 2 * pad), pad + hit.y * (size.height - 2 * pad))
              if ((p - tap).getDistance() < 40.dp.toPx()) selectedId = hit.id
            }
          }
        },
      ) {
        val pad = 34.dp.toPx()
        fun at(n: PassiveNode) = Offset(pad + n.x * (size.width - 2 * pad), pad + n.y * (size.height - 2 * pad))
        val centre = Offset(pad + 0.5f * (size.width - 2 * pad), pad + 0.47f * (size.height - 2 * pad))
        PassiveTree.nodes.filter { it.root }.forEach { drawLine(Color(0xFF8A7A5A), centre, at(it), 3.dp.toPx()) }
        PassiveTree.links.forEach { (a, b) ->
          val na = PassiveTree.node(a)!!
          val nb = PassiveTree.node(b)!!
          val lit = a in hero.passives && b in hero.passives
          drawLine(if (lit) Palette.Gold else Color(0xFF5A4A30), at(na), at(nb), (if (lit) 5 else 3).dp.toPx())
        }
        drawCircle(Palette.Parchment, 9.dp.toPx(), centre)
        val r = 18.dp.toPx()
        PassiveTree.nodes.forEach { n ->
          val p = at(n)
          val owned = n.id in hero.passives
          val available = PassiveTree.canAllocate(n.id, hero.passives, hero.unspentPoints)
          val branch = Color(n.branch.color)
          drawCircle(if (owned) branch else Color(0xFF1A120A), r, p)
          drawCircle(
            when {
              n.id == selectedId -> Color.White
              available -> Palette.Gold
              owned -> Palette.Ink
              else -> branch.copy(alpha = 0.5f)
            },
            r, p, style = Stroke((if (available || n.id == selectedId) 4f else 2.5f).dp.toPx()),
          )
          val style = TextStyle(
            color = if (owned) Palette.Parchment else Palette.ParchmentDark.copy(alpha = 0.85f), fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
          )
          val layout = tm.measure(n.name, style, softWrap = false, maxLines = 1)
          drawText(layout, topLeft = Offset(p.x - layout.size.width / 2f, p.y + r + 1.dp.toPx()))
        }
      }
    }
    SectionBox(Modifier.width(250.dp).fillMaxHeight()) {
      SectionTitle("Passive Points: ${hero.unspentPoints}")
      Text(
        "Earn 1 point per level. Start from a node next to the centre, then grow along the links.",
        color = Palette.ParchmentDark, fontSize = 11.sp, lineHeight = 14.sp,
      )
      Spacer(Modifier.height(8.dp))
      val node = selectedId?.let { PassiveTree.node(it) }
      Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
        if (node == null) {
          Text("Tap a node to inspect it.", color = Palette.Parchment, fontSize = 12.sp)
        } else {
          Text(
            node.name, color = Color(node.branch.color), fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 17.sp,
            maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
          )
          Text(node.branch.displayName, color = Palette.ParchmentDark, fontSize = 11.sp, maxLines = 1, softWrap = false)
          Spacer(Modifier.height(4.dp))
          node.bonus.lines().forEach {
            Text(it.text, color = Palette.Good, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
          }
        }
      }
      if (node != null) {
        val owned = node.id in hero.passives
        val can = PassiveTree.canAllocate(node.id, hero.passives, hero.unspentPoints)
        ParchmentButton(
          when {
            owned -> "Allocated"
            can -> "Allocate"
            hero.unspentPoints <= 0 -> "No points"
            else -> "Not connected"
          },
          { vm.allocate(node.id) }, Modifier.fillMaxWidth(), primary = can, enabled = can,
        )
      }
    }
  }
}

@Composable
private fun QuestTab(hero: HeroState) {
  val q = hero.quest
  SectionBox(Modifier.fillMaxSize()) {
    Column(Modifier.verticalScroll(rememberScrollState())) {
      SectionTitle(QuestState.TITLE)
      Text("Given by Elder Badger Aldous of Oakhaven Watch", color = Palette.ParchmentDark, fontSize = 12.sp, maxLines = 1, softWrap = false)
      Spacer(Modifier.height(8.dp))
      val status = when (q.stage) {
        QuestStage.NOT_STARTED -> "Not started: speak with Elder Aldous by the north tents."
        QuestStage.ACTIVE -> "In progress"
        QuestStage.READY_TO_TURN_IN -> "Objectives complete: return to Elder Aldous!"
        QuestStage.COMPLETE -> "Complete. Oakhaven is grateful, ${hero.profile.name}."
      }
      Text(status, color = Palette.Parchment, fontSize = 14.sp, fontWeight = FontWeight.Bold)
      Spacer(Modifier.height(8.dp))
      Objective("Defeat Briar creatures (${q.briarKills}/${QuestState.REQUIRED_KILLS})", q.briarKills >= QuestState.REQUIRED_KILLS)
      Objective("Slay Grimfang the Blighted Stoat", q.grimfangSlain)
      Spacer(Modifier.height(10.dp))
      Text(
        "Reward: ${QuestState.REWARD_GOLD} gold, ${QuestState.REWARD_XP} XP and a Rare amulet.",
        color = Palette.Gold, fontSize = 13.sp,
      )
      Spacer(Modifier.height(8.dp))
      Text(
        "Tips: Briar Hollow lies east through the camp gate. Grimfang waits inside the thorn ring at the far east. " +
          "Red ground means a big attack is coming: dash out of it! Resting at the campfire refills your flask and " +
          "repopulates the Hollow.",
        color = Palette.ParchmentDark, fontSize = 12.sp, lineHeight = 16.sp,
      )
    }
  }
}

@Composable
private fun Objective(text: String, done: Boolean) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Text(if (done) "✔" else "○", color = if (done) Palette.Good else Palette.ParchmentDark, fontSize = 16.sp, fontWeight = FontWeight.Black)
    Spacer(Modifier.width(8.dp))
    Text(text, color = if (done) Palette.Good else Palette.Parchment, fontSize = 14.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
  }
}
