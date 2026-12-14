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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.froddom.domain.AbbeyQuestState
import com.example.froddom.domain.Blacksmith
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.PassiveNode
import com.example.froddom.domain.PassiveTree
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.QuestState
import com.example.froddom.domain.Slot
import com.example.froddom.domain.StatKind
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
fun TabChip(text: String, selected: Boolean, onClick: () -> Unit) {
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
          "Level ${hero.level} ${hero.heroClass.displayName} · ● ${hero.gold} · ◆ ${hero.forgeShards}", color = Palette.Gold,
          fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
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
      OrbPouchRow(hero.orbs, 11)
      Text(
        "Bag ${hero.bag.size}/${HeroState.BAG_CAPACITY}", color = Palette.ParchmentDark, fontSize = 11.sp, maxLines = 1, softWrap = false,
      )
    }
    SectionBox(Modifier.weight(1f).fillMaxHeight()) {
      SectionTitle("Bag")
      Spacer(Modifier.height(4.dp))
      BagGrid(hero.bag, (pick as? Pick.Bagged)?.id, { pick = Pick.Bagged(it.id) }, Modifier.fillMaxSize())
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
              "Salvage ◆${Blacksmith.salvageValue(selected)}", { vm.salvage(selected); pick = null }, Modifier.weight(1f),
            )
          }
        }
        if (pick is Pick.Bagged) {
          Spacer(Modifier.height(6.dp))
          ParchmentButton(
            if (canSell) "Sell ●${selected.sellPrice}" else "Sell (in town only)", { vm.sell(selected); pick = null },
            Modifier.fillMaxWidth(), enabled = canSell,
          )
        }
      }
    }
  }
}

/** Two-letter stat glyph shown inside a passive node. */
private fun nodeGlyph(n: PassiveNode): String = when (n.bonus.lines().firstOrNull()?.kind) {
  StatKind.MAX_HP -> "HP"
  StatKind.MAX_MANA -> "MP"
  StatKind.ARMOUR -> "AR"
  StatKind.FLAT_DAMAGE -> "+D"
  StatKind.DAMAGE_PCT -> "D%"
  StatKind.SPELL_POWER -> "SP"
  StatKind.ATTACK_SPEED -> "AS"
  StatKind.CAST_SPEED -> "CS"
  StatKind.CRIT -> "CR"
  StatKind.MOVE_SPEED -> "MS"
  StatKind.LIFE_ON_HIT -> "LH"
  StatKind.BLOCK -> "BL"
  null -> ""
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
            val pad = 24.dp.toPx()
            fun at(n: PassiveNode) = Offset(pad + n.x * (size.width - 2 * pad), pad + n.y * (size.height - 2 * pad))
            val hit = PassiveTree.nodes.minByOrNull { (at(it) - tap).getDistance() }
            if (hit != null && (at(hit) - tap).getDistance() < 30.dp.toPx()) selectedId = hit.id
          }
        },
      ) {
        val pad = 24.dp.toPx()
        fun at(n: PassiveNode) = Offset(pad + n.x * (size.width - 2 * pad), pad + n.y * (size.height - 2 * pad))
        val centre = Offset(pad + PassiveTree.CENTER_X * (size.width - 2 * pad), pad + PassiveTree.CENTER_Y * (size.height - 2 * pad))
        PassiveTree.nodes.filter { it.root }.forEach { drawLine(Color(0xFF8A7A5A), centre, at(it), 3.dp.toPx()) }
        PassiveTree.links.forEach { (a, b) ->
          val na = PassiveTree.node(a)!!
          val nb = PassiveTree.node(b)!!
          val lit = a in hero.passives && b in hero.passives
          drawLine(if (lit) Palette.Gold else Color(0xFF5A4A30), at(na), at(nb), (if (lit) 4f else 2.5f).dp.toPx())
        }
        drawCircle(Palette.Parchment, 8.dp.toPx(), centre)
        PassiveTree.nodes.forEach { n ->
          val p = at(n)
          val owned = n.id in hero.passives
          val available = PassiveTree.canAllocate(n.id, hero.passives, hero.unspentPoints)
          val branch = Color(n.branch.color)
          val ring = when {
            n.id == selectedId -> Color.White
            available -> Palette.Gold
            owned -> Palette.Ink
            else -> branch.copy(alpha = 0.5f)
          }
          val stroke = Stroke((if (available || n.id == selectedId) 3.5f else 2f).dp.toPx())
          if (n.keystone != null) {
            // Keystones: a big gilded diamond.
            val r = 19.dp.toPx()
            val d = Path().apply { moveTo(p.x, p.y - r); lineTo(p.x + r, p.y); lineTo(p.x, p.y + r); lineTo(p.x - r, p.y); close() }
            if (owned) drawCircle(branch.copy(alpha = 0.35f), r * 1.35f, p)
            drawPath(d, if (owned) branch else Color(0xFF1A120A))
            drawPath(d, if (n.id == selectedId || available) ring else Palette.Gold, style = Stroke((if (available || n.id == selectedId) 3.5f else 2.5f).dp.toPx()))
            drawCircle(if (owned) Palette.Ink else Palette.Gold, 4.dp.toPx(), p)
          } else {
            val r = 12.dp.toPx()
            drawCircle(if (owned) branch else Color(0xFF1A120A), r, p)
            drawCircle(ring, r, p, style = stroke)
            val glyph = tm.measure(
              nodeGlyph(n), TextStyle(color = if (owned) Palette.Ink else branch.copy(alpha = 0.9f), fontSize = 8.sp, fontWeight = FontWeight.Black),
              softWrap = false, maxLines = 1,
            )
            drawText(glyph, topLeft = p - Offset(glyph.size.width / 2f, glyph.size.height / 2f))
          }
          // Name labels only for keystones and the selected node, so 36 nodes stay readable.
          if (n.keystone != null || n.id == selectedId) {
            val style = TextStyle(
              color = if (n.keystone != null) Palette.Gold else Palette.Parchment, fontSize = 10.sp, fontWeight = FontWeight.Black,
              fontFamily = MedievalFont,
            )
            val layout = tm.measure(n.name, style, softWrap = false, maxLines = 1)
            val r = (if (n.keystone != null) 19 else 12).dp.toPx()
            val above = n.y < PassiveTree.CENTER_Y
            val ty = if (above) p.y + r + 1.dp.toPx() else p.y - r - 1.dp.toPx() - layout.size.height
            val tx = (p.x - layout.size.width / 2f).coerceIn(0f, size.width - layout.size.width)
            val tl = Offset(tx, ty.coerceIn(0f, size.height - layout.size.height))
            drawRoundRect(
              Color(0xE02A1C10), tl - Offset(3.dp.toPx(), 0f), androidx.compose.ui.geometry.Size(layout.size.width + 6.dp.toPx(), layout.size.height.toFloat()),
              androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()),
            )
            drawText(layout, topLeft = tl)
          }
        }
      }
    }
    SectionBox(Modifier.width(250.dp).fillMaxHeight()) {
      SectionTitle("Passive Points: ${hero.unspentPoints}")
      Text(
        "${hero.passives.size}/${PassiveTree.nodes.size} allocated. Start at a root by the centre and grow outward to a corner Keystone.",
        color = Palette.ParchmentDark, fontSize = 11.sp, lineHeight = 14.sp,
      )
      Spacer(Modifier.height(6.dp))
      val node = selectedId?.let { PassiveTree.node(it) }
      Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
        if (node == null) {
          Text("Tap a node to inspect it. Gold diamonds are Major Keystones.", color = Palette.Parchment, fontSize = 12.sp, lineHeight = 15.sp)
          val ks = hero.keystones
          if (ks.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            ks.forEach { Text("◆ ${it.displayName}", color = Palette.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) }
          }
        } else {
          Text(
            node.name, color = Color(node.branch.color), fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 17.sp,
            maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
          )
          Text(
            (if (node.keystone != null) "Major Keystone · " else "") + node.branch.displayName, color = Palette.ParchmentDark, fontSize = 11.sp,
            maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
          )
          Spacer(Modifier.height(4.dp))
          node.keystone?.let {
            Text(it.description, color = Palette.Gold, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(3.dp))
          }
          node.bonus.lines().forEach {
            Text(
              it.text, color = if (it.value >= 0) Palette.Good else Palette.Bad, fontSize = 13.sp, fontWeight = FontWeight.Bold,
              maxLines = 1, softWrap = false,
            )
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
  val a = hero.abbeyQuest
  Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    SectionBox(Modifier.weight(1f).fillMaxHeight()) {
      Column(Modifier.verticalScroll(rememberScrollState())) {
        SectionTitle("I. ${QuestState.TITLE}")
        Text("Given by Elder Badger Aldous", color = Palette.ParchmentDark, fontSize = 11.sp, maxLines = 1, softWrap = false)
        Spacer(Modifier.height(6.dp))
        val status = when (q.stage) {
          QuestStage.NOT_STARTED -> "Not started: speak with Elder Aldous."
          QuestStage.ACTIVE -> "In progress"
          QuestStage.READY_TO_TURN_IN -> "Objectives complete: return to Elder Aldous!"
          QuestStage.COMPLETE -> "Complete. Oakhaven is grateful."
        }
        Text(status, color = Palette.Parchment, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Objective("Defeat Briar creatures (${q.briarKills}/${QuestState.REQUIRED_KILLS})", q.briarKills >= QuestState.REQUIRED_KILLS)
        Objective("Slay Grimfang the Blighted Stoat", q.grimfangSlain)
        Spacer(Modifier.height(8.dp))
        Text(
          "Reward: ${QuestState.REWARD_GOLD} gold, ${QuestState.REWARD_XP} XP and a Rare amulet.",
          color = Palette.Gold, fontSize = 12.sp, lineHeight = 15.sp,
        )
        Spacer(Modifier.height(6.dp))
        Text(
          "Briar Hollow lies east through the town gate; Grimfang waits in his Root-Den, through the portal in the thorn ring at the far east. " +
            "Red ground means a big attack is coming: dash out of it! Resting at the campfire refills your flask.",
          color = Palette.ParchmentDark, fontSize = 11.sp, lineHeight = 14.sp,
        )
      }
    }
    SectionBox(Modifier.weight(1f).fillMaxHeight()) {
      Column(Modifier.verticalScroll(rememberScrollState())) {
        SectionTitle("II. ${AbbeyQuestState.TITLE}")
        Text("Area level 8–15 · Sunken Abbey Crypts", color = Palette.ParchmentDark, fontSize = 11.sp, maxLines = 1, softWrap = false)
        Spacer(Modifier.height(6.dp))
        val status = when {
          q.stage != QuestStage.COMPLETE -> "Locked: finish \"${QuestState.TITLE}\" first."
          a.stage == QuestStage.NOT_STARTED -> "Available: speak with Elder Aldous."
          a.stage == QuestStage.ACTIVE -> "In progress"
          a.stage == QuestStage.READY_TO_TURN_IN -> "Objectives complete: return to Elder Aldous!"
          else -> "Complete. The Abbey's bells are silent."
        }
        Text(status, color = Palette.Parchment, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Objective("Destroy crypt creatures (${a.cryptKills}/${AbbeyQuestState.REQUIRED_KILLS})", a.cryptKills >= AbbeyQuestState.REQUIRED_KILLS)
        Objective("Defeat Abbot Hollowbone", a.abbotSlain)
        Spacer(Modifier.height(8.dp))
        Text(
          "Reward: ${AbbeyQuestState.REWARD_GOLD} gold, ${AbbeyQuestState.REWARD_SHARDS} Forge Shards, ${AbbeyQuestState.REWARD_XP} XP " +
            "and a guaranteed Relic.",
          color = Palette.Gold, fontSize = 12.sp, lineHeight = 15.sp,
        )
        Spacer(Modifier.height(6.dp))
        Text(
          "Leave town by the carved North Gate and follow the Watch road to the crypt door in the north-east. The Abbot waits in " +
            "the Ossuary Sanctum, through the portal in the deepest hall. His bone-nova rings him in red, and his shadow-slam marks your feet.",
          color = Palette.ParchmentDark, fontSize = 11.sp, lineHeight = 14.sp,
        )
      }
    }
  }
}

@Composable
private fun Objective(text: String, done: Boolean) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Text(if (done) "✔" else "○", color = if (done) Palette.Good else Palette.ParchmentDark, fontSize = 16.sp, fontWeight = FontWeight.Black)
    Spacer(Modifier.width(8.dp))
    Text(text, color = if (done) Palette.Good else Palette.Parchment, fontSize = 13.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
  }
}
