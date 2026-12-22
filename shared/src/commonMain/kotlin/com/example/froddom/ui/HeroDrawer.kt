package com.example.froddom.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.ActTab
import com.example.froddom.domain.Act2State
import com.example.froddom.domain.Rifts
import com.example.froddom.domain.ActPacing
import com.example.froddom.domain.AbbeyQuestState
import com.example.froddom.domain.BagSelection
import com.example.froddom.domain.Chronicle
import com.example.froddom.domain.CrownShard
import com.example.froddom.domain.StoryAct
import com.example.froddom.domain.Blacksmith
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.PassiveNode
import com.example.froddom.domain.PassiveTree
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.QuestBoard
import com.example.froddom.domain.SideQuest
import com.example.froddom.domain.SealKey
import com.example.froddom.domain.QuestState
import com.example.froddom.domain.RegionQuest
import com.example.froddom.domain.Slot
import com.example.froddom.domain.StatKind
import com.example.froddom.engine.Zone
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette

private val PanelShape = RoundedCornerShape(14.dp)

/**
 * The dimmed backdrop behind a modal. It always swallows touches (nothing reaches the world or HUD below). Session 16:
 * with [onDismiss], a tap that lands on the backdrop itself (not on the card, which uses [swallowTaps]) closes the modal.
 */
fun Modifier.modalScrim(onDismiss: (() -> Unit)? = null): Modifier =
  if (onDismiss == null) pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
  else pointerInput(onDismiss) { detectTapGestures(onTap = { onDismiss() }) }

/** Session 16: a modal card eats taps on its blank areas, so they never fall through to a dismissing [modalScrim]. */
fun Modifier.swallowTaps(): Modifier = pointerInput(Unit) { detectTapGestures { } }

/** Full-screen leather-and-parchment frame shared by the drawer and the shop ([onDismiss]: tap the margin to close). */
@Composable
fun ModalFrame(onDismiss: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
  Box(
    Modifier.fillMaxSize().background(Color(0xCC000000))
      .modalScrim(onDismiss)
      .windowInsetsPadding(WindowInsets.safeDrawing).padding(6.dp),
  ) {
    Column(
      Modifier.fillMaxSize().clip(PanelShape).swallowTaps().background(Palette.LeatherDark).border(3.dp, Palette.Ink, PanelShape).padding(8.dp),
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
fun TabChip(
  text: String, selected: Boolean, horizontalPadding: Dp = 12.dp, fontSize: TextUnit = 13.sp, modifier: Modifier = Modifier, onClick: () -> Unit,
) {
  val shape = RoundedCornerShape(10.dp)
  Box(
    modifier.clip(shape).background(if (selected) Palette.Ember else Palette.Leather).border(2.dp, Palette.Ink, shape)
      .clickable(onClick = onClick).padding(horizontal = horizontalPadding, vertical = 7.dp),
    contentAlignment = Alignment.Center,
  ) {
    GlyphText(
      text, color = if (selected) Palette.Ink else Palette.Parchment, fontWeight = FontWeight.Black, fontFamily = MedievalFont,
      fontSize = fontSize, lineHeight = 15.sp, maxLines = 1, softWrap = false,
    )
  }
}

/** A small on/off pill (a checkbox glyph and a label), for settings such as the loot filter. */
@Composable
fun FilterChip(text: String, on: Boolean, onClick: () -> Unit) {
  val shape = RoundedCornerShape(8.dp)
  Row(
    Modifier.clip(shape).background(if (on) Color(0xFF3A5A2A) else Palette.Leather).border(1.5.dp, if (on) Palette.Good else Palette.Ink, shape)
      .clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 3.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(if (on) "☑" else "☐", color = if (on) Palette.Good else Palette.Parchment, fontSize = 13.sp, lineHeight = 15.sp, maxLines = 1, softWrap = false)
    Spacer(Modifier.width(4.dp))
    GlyphText(text, color = Palette.Parchment, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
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
    // Session 10: slimmer tab chips (8 dp padding, 4 dp gaps; 5 dp / 12 sp on a compact phone) leave the
    // subtitle room, and the gold/shard purse is its own never-ellipsized text: only the class name can clip.
    BoxWithConstraints(Modifier.fillMaxWidth()) {
    val compact = maxWidth < 760.dp
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      Portrait(hero.heroClass, Modifier.size(40.dp))
      Spacer(Modifier.width(8.dp))
      Column(Modifier.weight(1f)) {
        Text(
          hero.profile.name, color = Palette.Parchment, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 17.sp,
          lineHeight = 19.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            "${if (compact) "Lv" else "Level"} ${hero.level} ${hero.heroClass.displayName} · ", color = Palette.Gold,
            fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          GlyphText("● ${hero.gold} · ◆ ${hero.forgeShards}", color = Palette.Gold, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1, softWrap = false)
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 4.dp), verticalAlignment = Alignment.CenterVertically) {
        DrawerTab.entries.forEach { t ->
          val label = if (t == DrawerTab.PASSIVES && hero.unspentPoints > 0) "${t.label} (${hero.unspentPoints})" else t.label
          TabChip(label, t == tab, horizontalPadding = if (compact) 5.dp else 8.dp, fontSize = if (compact) 12.sp else 13.sp) { vm.setDrawerTab(t) }
        }
        Spacer(Modifier.width(2.dp))
        CloseButton(vm::closeModal)
      }
    }
    }
    Spacer(Modifier.height(6.dp))
    Box(Modifier.fillMaxWidth().weight(1f)) {
      when (tab) {
        DrawerTab.GEAR -> GearTab(vm, hero, canSell = g.zone == Zone.OAKHAVEN_WATCH)
        DrawerTab.PASSIVES -> PassiveTab(vm, hero)
        DrawerTab.QUEST -> QuestTab(hero, g.zone.actTab)
        DrawerTab.CHRONICLE -> ChronicleTab(hero)
        DrawerTab.BESTIARY -> BestiaryTab(hero)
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
  // Session 9: on a compact phone (drawer < 700 dp wide) the side panels slim down so the 6 × 4 bag keeps
  // every column on screen (fixed 196 + 250 dp panels left it ~136 dp, below six 24 dp tiles).
  BoxWithConstraints(Modifier.fillMaxSize()) {
  val compact = maxWidth < 700.dp
  val tile = if (compact) 42.dp else 52.dp
  Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    SectionBox(Modifier.width(if (compact) 178.dp else 196.dp).fillMaxHeight()) {
      SectionTitle("Equipped")
      Spacer(Modifier.height(4.dp))
      Slot.entries.chunked(3).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          row.forEach { slot ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(if (compact) tile + 8.dp else tile + 4.dp)) {
              ItemTile(hero.equipment[slot], slot, pick == Pick.Worn(slot), tile, { pick = Pick.Worn(slot) })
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
      OrbPouchGrid(hero.orbs, compact = true)
      Spacer(Modifier.height(3.dp))
      Text(
        "Bag ${hero.bag.size}/${HeroState.BAG_CAPACITY}", color = Palette.ParchmentDark, fontSize = 11.sp, maxLines = 1, softWrap = false,
      )
    }
    SectionBox(Modifier.weight(1f).fillMaxHeight()) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { SectionTitle("Bag") }
        // Session 14: the Loot Filter pane (replaces Session 8's "Hide Normal Gear" toggle).
        FilterChip(if (compact) "Filter" else "🔍 Loot Filter", hero.lootFilter.active) { vm.openLootFilter(fromDrawer = true) }
      }
      Spacer(Modifier.height(4.dp))
      BagGrid(hero.bag, (pick as? Pick.Bagged)?.id, { pick = Pick.Bagged(it.id) }, Modifier.fillMaxSize(), hero.lootFilter, hero.heroClass)
    }
    SectionBox(Modifier.width(if (compact) 214.dp else 250.dp).fillMaxHeight()) {
      val selected: Item? = when (val p = pick) {
        is Pick.Worn -> hero.equipment[p.slot]
        is Pick.Bagged -> hero.bag.firstOrNull { it.id == p.id }
        null -> null
      }
      // Session 11: a fresh scroll state per pick, so the Hero Sheet always opens at its top (its "Hero Sheet"
      // heading never starts clipped after an item's longer detail had been scrolled).
      val sheetScroll = key(selected?.id) { rememberScrollState() }
      Column(Modifier.weight(1f).verticalScroll(sheetScroll)) {
        if (selected == null) HeroSheet(hero) else ItemDetail(selected, hero, equipped = pick is Pick.Worn)
      }
      if (selected != null) {
        Spacer(Modifier.height(6.dp))
        if (pick is Pick.Worn) {
          ParchmentButton("Unequip", { vm.unequip(selected.slot); pick = Pick.Bagged(selected.id) }, Modifier.fillMaxWidth())
        } else {
          // Equip (or the greyed "Requires Lv X") gets a full row so the requirement is never clipped.
          EquipButton(selected, hero, { if (vm.equip(selected) == true) pick = Pick.Worn(selected.slot) }, Modifier.fillMaxWidth())
          Spacer(Modifier.height(6.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ParchmentButton(
              "Salvage ◆${Blacksmith.salvageValue(selected)}",
              { val next = BagSelection.afterRemovingId(hero.bag, selected.id); vm.salvage(selected); pick = next?.let { Pick.Bagged(it) } },
              Modifier.weight(1f),
            )
            ParchmentButton(
              if (canSell) "Sell ●${selected.sellPrice}" else "Sell: town",
              { val next = BagSelection.afterRemovingId(hero.bag, selected.id); vm.sell(selected); pick = next?.let { Pick.Bagged(it) } },
              Modifier.weight(1f), enabled = canSell,
            )
          }
        }
      }
    }
  }
  }
}

/** Two-letter stat glyph shown inside a passive node. */
/** Vertical margin (dp) of the passive web canvas: room for the keystone names above / below the corner diamonds. */
private const val WEB_PAD_Y = 40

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
  StatKind.DAMAGE_REDUCTION -> "DR"
  StatKind.COOLDOWN_REDUCTION -> "CD"
  StatKind.FIND -> "GF"
  StatKind.HOLY_DAMAGE -> "HD"
  StatKind.SHADOW_DAMAGE -> "SD"
  StatKind.HEAVY_HIT -> "HH"
  StatKind.EVASION -> "EV"
  StatKind.MAGIC_FIND -> "MF"
  StatKind.PICKUP_RADIUS -> "PR"
  StatKind.SHRINE_DURATION -> "SH"
  StatKind.LIFE_REGEN -> "LR"
  StatKind.ARMOUR_PCT -> "A%"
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
            val padY = WEB_PAD_Y.dp.toPx()
            fun at(n: PassiveNode) = Offset(pad + n.x * (size.width - 2 * pad), padY + n.y * (size.height - 2 * padY))
            val hit = PassiveTree.nodes.minByOrNull { (at(it) - tap).getDistance() }
            if (hit != null && (at(hit) - tap).getDistance() < 30.dp.toPx()) selectedId = hit.id
          }
        },
      ) {
        val pad = 24.dp.toPx()
        val padY = WEB_PAD_Y.dp.toPx()
        fun at(n: PassiveNode) = Offset(pad + n.x * (size.width - 2 * pad), padY + n.y * (size.height - 2 * padY))
        val centre = Offset(pad + PassiveTree.CENTER_X * (size.width - 2 * pad), padY + PassiveTree.CENTER_Y * (size.height - 2 * padY))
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
            // Session 10: keystone names hang outward, toward their corner (above the top keystones, below the
            // bottom ones, and off to the side), in the margin [WEB_PAD_Y] leaves for them, so a long name like
            // Righteous Bulwark never runs into a neighbouring node such as Sunforged's HP on a compact phone.
            val ty = when {
              n.keystone != null && above -> p.y - r - 1.dp.toPx() - layout.size.height
              n.keystone != null -> p.y + r + 1.dp.toPx()
              above -> p.y + r + 1.dp.toPx()
              else -> p.y - r - 1.dp.toPx() - layout.size.height
            }
            val left = n.x < PassiveTree.CENTER_X
            val tx = when {
              n.keystone == null -> p.x - layout.size.width / 2f
              left -> p.x + r * 0.6f - layout.size.width
              else -> p.x - r * 0.6f
            }.coerceIn(0f, (size.width - layout.size.width).coerceAtLeast(0f))
            val tl = Offset(tx, ty.coerceIn(0f, (size.height - layout.size.height).coerceAtLeast(0f)))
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
            ks.forEach { GlyphText("◆ ${it.displayName}", color = Palette.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) }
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

/** The Quests view. Session 49: one tab to an Act, opening on [here], the Act the hero is standing in. */
@Composable
private fun QuestTab(hero: HeroState, here: ActTab) {
  var tab by remember { mutableStateOf(here) }
  Column(Modifier.fillMaxSize()) {
    ActTabs(ActTab.QUESTS, tab) { tab = it }
    Spacer(Modifier.height(6.dp))
    Box(Modifier.weight(1f)) { if (tab == ActTab.ACT_II) ActTwoQuests(hero) else ActOneQuests(hero) }
  }
}

@Composable
private fun ActOneQuests(hero: HeroState) {
  val q = hero.quest
  val a = hero.abbeyQuest
  fun status(locked: String?, stage: QuestStage, done: String): String = when {
    locked != null -> "Locked: finish \"$locked\" first."
    stage == QuestStage.NOT_STARTED -> "Available: speak with Elder Aldous."
    stage == QuestStage.ACTIVE -> "In progress"
    stage == QuestStage.READY_TO_TURN_IN -> "Objectives complete: return to Elder Aldous!"
    else -> done
  }
  /** Session 8: each Boss Lair door needs its Seal Key, held by a Wing Warden in a side wing. */
  fun keyLine(k: SealKey) = "Claim the ${k.displayName} from ${k.wardenName}" to hero.hasKey(k)
  Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    SectionBox(Modifier.weight(1f).fillMaxHeight()) {
      Column(Modifier.verticalScroll(rememberScrollState())) {
        SectionTitle("${StoryAct.MARCH} · ${StoryAct.QUESTS}")
        Spacer(Modifier.height(4.dp))
        QuestBlock(
          "${StoryAct.I.numeral} · ${QuestState.TITLE}", "Area level ${ActPacing.ACT_I.first}–${ActPacing.ACT_I.last} · Briar Hollow", status(null, q.stage, "Complete. Oakhaven is grateful."),
          listOf(
            "Defeat Briar creatures (${q.briarKills}/${QuestState.REQUIRED_KILLS})" to (q.briarKills >= QuestState.REQUIRED_KILLS),
            keyLine(SealKey.ROOT_DEN),
            "Slay Grimfang the Blighted Stoat" to q.grimfangSlain,
          ),
          "Reward: ${QuestState.REWARD_GOLD} gold, ${QuestState.REWARD_XP} XP and a Rare amulet.",
          "East gate, then south down the fen trail to Old Thornhide's hollow. Grimfang calls Thornrats: kill them fast.",
        )
        Spacer(Modifier.height(10.dp))
        // Session 13: the bridge quest between Act I and the Sunken Abbey.
        val cw = hero.causewayQuest
        QuestBlock(
          "Road to ${StoryAct.II.numeral} · ${com.example.froddom.domain.CausewayQuestState.TITLE}",
          "Area level ${ActPacing.CAUSEWAY.first}–${ActPacing.CAUSEWAY.last} · The Abbey Causeway",
          status(if (q.stage != QuestStage.COMPLETE) QuestState.TITLE else null, cw.stage, "Complete. The postern stands open."),
          listOf(
            "Defeat Causeway creatures (${cw.kills}/${com.example.froddom.domain.CausewayQuestState.REQUIRED_KILLS})" to
              (cw.kills >= com.example.froddom.domain.CausewayQuestState.REQUIRED_KILLS),
            "Slay Gatekeeper Vesper at the Abbey postern" to cw.gatekeeperSlain,
          ),
          "Reward: ${com.example.froddom.domain.CausewayQuestState.REWARD_GOLD} gold, ${com.example.froddom.domain.CausewayQuestState.REWARD_XP} XP and a Rare.",
          "Oakhaven's waystone carries you to the Causeway once Grimfang falls. The postern leads into the crypts.",
        )
        Spacer(Modifier.height(10.dp))
        QuestBlock(
          "${StoryAct.II.numeral} · ${AbbeyQuestState.TITLE}", "Area level ${ActPacing.ACT_II.first}–${ActPacing.ACT_II.last} · Sunken Abbey Crypts",
          status(if (q.stage != QuestStage.COMPLETE) QuestState.TITLE else null, a.stage, "Complete. The Abbey's bells are silent."),
          listOf(
            "Destroy crypt creatures (${a.cryptKills}/${AbbeyQuestState.REQUIRED_KILLS})" to (a.cryptKills >= AbbeyQuestState.REQUIRED_KILLS),
            keyLine(SealKey.OSSUARY),
            "Defeat Abbot Hollowbone" to a.abbotSlain,
          ),
          "Reward: ${AbbeyQuestState.REWARD_GOLD} gold, ${AbbeyQuestState.REWARD_SHARDS} shards, ${AbbeyQuestState.REWARD_XP} XP and a Relic.",
          "The Sexton haunts the Drowned Cloister down the south stair. The Abbot's floor rings multiply as he weakens.",
        )
        RegionQuest.entries.forEachIndexed { i, rq ->
          val st = hero.regionQuest(rq)
          val prev = if (rq == RegionQuest.FOUNDRY) AbbeyQuestState.TITLE else RegionQuest.FOUNDRY.title
          Spacer(Modifier.height(10.dp))
          QuestBlock(
            "${(if (i == 0) StoryAct.III else StoryAct.IV).numeral} · ${rq.title}", "Area level ${rq.areaLevels.first}–${rq.areaLevels.last} · ${rq.regionName}",
            status(if (hero.regionQuestOffered(rq)) null else prev, st.stage, "Complete. ${rq.regionName} is free."),
            listOf(
              "Destroy ${rq.creatureNoun} (${st.kills}/${rq.requiredKills})" to (st.kills >= rq.requiredKills),
              keyLine(if (rq == RegionQuest.FOUNDRY) SealKey.WORKS else SealKey.COURT),
              "Defeat ${rq.bossName}" to st.bossSlain,
            ),
            "Reward: ${rq.rewardGold} gold, ${rq.rewardShards} shards, ${rq.rewardXp} XP and an iLvl ${rq.rewardItemLevel} Relic.",
            if (rq == RegionQuest.FOUNDRY) "Through the sluice-gate in the Abbot's hall. Cogsworth guards the Overseer's Vault, south-east past the gearworks."
            else "Through the gate at the far end of the Foundry. Briarmaw holds the Hedge-Maze Keep at the road's southern end.",
          )
        }
        Spacer(Modifier.height(10.dp))
        Text(
          if (Rifts.unlocked(hero)) "Endgame · ${StoryAct.ENDGAME}: open at the Rift Stone, up to Tier ${Rifts.maxTier(hero)}."
          else "Then the endgame · ${StoryAct.ENDGAME}: reforge the Sun-Seed Crown to open them.",
          color = Color(0xFFC9A0FF), fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold,
        )
      }
    }
    SectionBox(Modifier.weight(1f).fillMaxHeight()) {
      val active = SideQuest.entries.count { QuestBoard.state(hero, it).stage.let { s -> s == QuestStage.ACTIVE || s == QuestStage.READY_TO_TURN_IN } }
      val done = SideQuest.entries.count { QuestBoard.state(hero, it).stage == QuestStage.COMPLETE }
      SectionTitle("Side Quests · $active active · $done/${SideQuest.entries.size} done")
      Spacer(Modifier.height(4.dp))
      // Running quests first, then offers, then locked ones and the finished.
      val order = SideQuest.entries.sortedBy { sq ->
        val st = QuestBoard.state(hero, sq).stage
        when {
          st == QuestStage.READY_TO_TURN_IN -> 0
          st == QuestStage.ACTIVE -> 1
          st == QuestStage.NOT_STARTED && sq.available(hero) -> 2
          st == QuestStage.NOT_STARTED -> 3
          else -> 4
        }
      }
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        order.forEach { sq -> SideQuestCard(hero, sq) }
        Text(
          "Side quests come from Elder Aldous (Errands), Quartermaster Bramwell (Bounties) and Garrick (📜 tab). " +
            "Tokens drop only while their quest runs, and the currency magnet collects them.",
          color = Palette.ParchmentDark, fontSize = 11.sp, lineHeight = 14.sp,
        )
      }
    }
  }
}

/** Session 45: the second campaign, below Vane's Court. Session 49: a tab of its own, with Quests VII to IX beside V and VI. */
@Composable
private fun ActTwoQuests(hero: HeroState) {
  val a = hero.act2
  fun status(locked: String?, stage: QuestStage, done: String): String = when {
    locked != null -> "Locked: $locked"
    stage == QuestStage.NOT_STARTED -> "Available: speak with Pip in the Lantern-Hold."
    stage == QuestStage.ACTIVE -> "In progress"
    stage == QuestStage.READY_TO_TURN_IN -> "Objectives complete: return to Pip!"
    else -> done
  }
  fun after(stage: QuestStage, title: String): String? = if (stage != QuestStage.COMPLETE) "finish \"$title\" first." else null
  fun area(band: IntRange, region: String) = "Area level ${band.first}–${band.last} · $region"
  fun reward(gold: Int, shards: Int, xp: Int, level: Int) = "Reward: $gold gold, $shards shards, $xp XP and an iLvl $level Rare."
  Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    SectionBox(Modifier.weight(1f).fillMaxHeight()) {
      Column(Modifier.verticalScroll(rememberScrollState())) {
        SectionTitle(Act2State.ACT_TITLE)
        Spacer(Modifier.height(4.dp))
        QuestBlock(
          "${Act2State.LANTERN_NUMERAL} · ${Act2State.LANTERN_TITLE}", area(ActPacing.ACT_V_LANTERN, "The Fungal Wilds"),
          status(if (!a.descentOpen) "ask Elder Aldous, or find the stair in Vane's Court." else null, a.lantern, "Complete. The Watchpost beacon burns."),
          listOf(
            "Beat off the ambushes in one run (${a.ambushes}/${Act2State.AMBUSHES})" to (a.ambushes >= Act2State.AMBUSHES),
            "See Pip safe to the Lamplighter Watchpost" to (a.lantern == QuestStage.READY_TO_TURN_IN || a.lantern == QuestStage.COMPLETE),
          ),
          reward(Act2State.LANTERN_GOLD, Act2State.LANTERN_SHARDS, Act2State.LANTERN_XP, Act2State.LANTERN_ITEM_LEVEL),
          "Pip walks only while you stay near, and the gloom smothers you outside his light. If he falls, the run starts again.",
        )
        Spacer(Modifier.height(10.dp))
        QuestBlock(
          "${Act2State.GALLERIES_NUMERAL} · ${Act2State.GALLERIES_TITLE}", area(ActPacing.ACT_V_GALLERIES, "The Crystal Galleries"),
          status(after(a.lantern, Act2State.LANTERN_TITLE), a.galleries, "Complete. The deep gate stands open."),
          listOf(
            "Shatter the Corrupted Blight-Geodes (${a.geodes}/${Act2State.GEODES})" to (a.geodes >= Act2State.GEODES),
            "Slay Krag, the Geode Colossus" to a.kragSlain,
          ),
          reward(Act2State.GALLERIES_GOLD, Act2State.GALLERIES_SHARDS, Act2State.GALLERIES_XP, Act2State.GALLERIES_ITEM_LEVEL),
          "One geode in each side gallery: north, south and east. Krag cannot be harmed while any stands.",
        )
      }
    }
    SectionBox(Modifier.weight(1f).fillMaxHeight()) {
      Column(Modifier.verticalScroll(rememberScrollState())) {
        QuestBlock(
          "${Act2State.MYCELIUM_NUMERAL} · ${Act2State.MYCELIUM_TITLE}", area(ActPacing.ACT_V_MYCELIUM, Act2State.MYCELIUM_TITLE),
          status(after(a.galleries, Act2State.GALLERIES_TITLE), a.mycelium, "Complete. The sunken bridge is up."),
          listOf(
            "Turn the Ancient Sluice-Valves (${a.valves}/${Act2State.VALVES})" to (a.valves >= Act2State.VALVES),
            "Drain the canal and raise the sunken bridge" to a.canalDrained,
          ),
          reward(Act2State.MYCELIUM_GOLD, Act2State.MYCELIUM_SHARDS, Act2State.MYCELIUM_XP, Act2State.MYCELIUM_ITEM_LEVEL),
          "Walk behind each wave of spikes along the catwalks. Salamanders block from the front: flank them, or strike as they thrust.",
        )
        Spacer(Modifier.height(10.dp))
        QuestBlock(
          "${Act2State.VAULTS_NUMERAL} · ${Act2State.VAULTS_TITLE}", area(ActPacing.ACT_V_VAULTS, "The Petrified Root-Vaults"),
          status(after(a.mycelium, Act2State.MYCELIUM_TITLE), a.vaults, "Complete. The archway stands open."),
          listOf(
            "Shatter the Amber-Resin Chrysalis Seals (${a.seals}/${Act2State.SEALS})" to (a.seals >= Act2State.SEALS),
            "Open the archway to the Hollow Throne" to a.throneOpen,
          ),
          reward(Act2State.VAULTS_GOLD, Act2State.VAULTS_SHARDS, Act2State.VAULTS_XP, Act2State.VAULTS_ITEM_LEVEL),
          "One seal north, one south, one in the Warden's hall: that one holds while he lives. Step aside when a shield goes back.",
        )
        Spacer(Modifier.height(10.dp))
        QuestBlock(
          "${Act2State.THRONE_NUMERAL} · ${Act2State.THRONE_TITLE}", area(ActPacing.ACT_V_THRONE, Act2State.THRONE_TITLE),
          status(if (a.throne == QuestStage.NOT_STARTED) after(a.vaults, Act2State.VAULTS_TITLE) else null, a.throne, "Complete. The Glow-Root shines again."),
          listOf(
            "Sever the Void-Root Tendril Totems (${a.tendrils}/${Act2State.TENDRILS})" to (a.tendrils >= Act2State.TENDRILS),
            "Slay Matriarch Vespera, the Glow-Queen" to a.vesperaSlain,
          ),
          reward(Act2State.THRONE_GOLD, Act2State.THRONE_SHARDS, Act2State.THRONE_XP, Act2State.THRONE_ITEM_LEVEL),
          "Her fall charts Rift Tiers ${Rifts.GATE_TIER + 1}–${Rifts.VESPERA_TIER} and raises every drop's ceiling to iLvl ${LootGenerator.VESPERA_ITEM_LEVEL}.",
        )
      }
    }
  }
}

@Composable
private fun QuestBlock(title: String, area: String, status: String, objectives: List<Pair<String, Boolean>>, reward: String, hint: String) {
  SectionTitle(title)
  Text(area, color = Palette.ParchmentDark, fontSize = 11.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
  Spacer(Modifier.height(3.dp))
  Text(status, color = Palette.Parchment, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
  Spacer(Modifier.height(3.dp))
  objectives.forEach { (text, done) -> Objective(text, done) }
  Spacer(Modifier.height(4.dp))
  Text(reward, color = Palette.Gold, fontSize = 12.sp, lineHeight = 15.sp)
  Text(hint, color = Palette.ParchmentDark, fontSize = 11.sp, lineHeight = 14.sp)
}

@Composable
private fun Objective(text: String, done: Boolean) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    GlyphText(if (done) "✔" else "○", color = if (done) Palette.Good else Palette.ParchmentDark, fontSize = 16.sp, fontWeight = FontWeight.Black)
    Spacer(Modifier.width(8.dp))
    Text(text, color = if (done) Palette.Good else Palette.Parchment, fontSize = 13.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
  }
}

// =====================================================================================
// Session 7: the Chronicle / Lore tab
// =====================================================================================

/** A Cursed Crown Shard: a golden crystal once claimed, an empty ink outline until then. */
@Composable
fun ShardIcon(held: Boolean, modifier: Modifier = Modifier) {
  Canvas(modifier) {
    val w = size.width
    val h = size.height
    val path = Path().apply {
      moveTo(w * 0.5f, h * 0.04f); lineTo(w * 0.86f, h * 0.38f); lineTo(w * 0.62f, h * 0.96f)
      lineTo(w * 0.38f, h * 0.96f); lineTo(w * 0.14f, h * 0.38f); close()
    }
    if (held) {
      drawCircle(Palette.Gold.copy(alpha = 0.25f), w * 0.55f, Offset(w / 2f, h / 2f))
      drawPath(path, Brush.verticalGradient(listOf(Color(0xFFFFF3B0), Palette.Gold, Color(0xFFB8741A))))
      drawLine(Color(0xFFFFFBE0), Offset(w * 0.5f, h * 0.08f), Offset(w * 0.42f, h * 0.9f), w * 0.04f)
    } else {
      drawPath(path, Color(0xFF2A1C10))
    }
    drawPath(path, if (held) Palette.Ink else Color(0xFF6B5A40), style = Stroke(w * 0.06f))
  }
}

@Composable
private fun ChronicleTab(hero: HeroState) {
  val current = Chronicle.currentAct(hero)
  val shards = Chronicle.shards(hero)
  Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    SectionBox(Modifier.width(306.dp).fillMaxHeight()) {
      Column(Modifier.verticalScroll(rememberScrollState())) {
        SectionTitle(StoryAct.MARCH)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          CrownShard.entries.forEach { s ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(80.dp)) {
              ShardIcon(s in shards, Modifier.size(34.dp, 40.dp))
              Text(
                s.displayName.removeSuffix(" Crown Shard"), color = if (s in shards) Palette.Gold else Palette.ParchmentDark, fontSize = 11.sp,
                fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
              )
              Text(
                if (s in shards) "Claimed" else s.keeper, color = Palette.ParchmentDark, fontSize = 9.sp, lineHeight = 11.sp,
                maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
        Spacer(Modifier.height(4.dp))
        Text(
          when {
            hero.story.crownReforged -> "✦ The Sun-Seed Crown is whole again."
            Chronicle.canReforge(hero) -> "All three shards! Bring them to Garrick's forge."
            else -> "Crown Shards: ${shards.size} / ${CrownShard.entries.size}"
          },
          color = if (hero.story.crownReforged || Chronicle.canReforge(hero)) Palette.Gold else Palette.Parchment, fontSize = 12.sp,
          fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        )
        Objective("First Waystone Key & Vane's orders", Chronicle.waystoneKeyFound(hero))
        Spacer(Modifier.height(6.dp))
        StoryAct.entries.forEach { act ->
          val done = Chronicle.actComplete(hero, act)
          val now = act == current
          Row(verticalAlignment = Alignment.CenterVertically) {
            GlyphText(
              if (done) "✔" else if (now) "➤" else "○", color = if (done) Palette.Good else if (now) Palette.Gold else Palette.ParchmentDark,
              fontSize = 15.sp, fontWeight = FontWeight.Black, modifier = Modifier.width(20.dp), maxLines = 1, softWrap = false,
            )
            Column {
              Text(
                act.heading, color = if (now) Palette.Gold else if (done) Palette.Good else Palette.Parchment, fontFamily = MedievalFont,
                fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 15.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
              )
              Text(
                "${act.regionName} · ${act.bossName}", color = Palette.ParchmentDark, fontSize = 10.sp, lineHeight = 12.sp,
                maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
              )
            }
          }
          Spacer(Modifier.height(3.dp))
        }
        if (Chronicle.huntsUnlocked(hero)) {
          Spacer(Modifier.height(4.dp))
          SectionTitle("Blighted Hunts")
          val hunt = hero.story.hunt
          Text(
            if (hunt == null) "${hero.story.huntsCompleted} completed · see Elder Aldous for the next."
            else "Tier ${hunt.tier}: ${hunt.region.regionName} (${hunt.kills}/${hunt.requiredKills}${if (hunt.bossSlain) ", boss ✔" else ""})",
            color = Color(0xFFC9A0FF), fontSize = 12.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
    SectionBox(Modifier.weight(1f).fillMaxHeight()) {
      Column(Modifier.verticalScroll(rememberScrollState())) {
        SectionTitle("Chronicle of ${hero.profile.name}")
        Spacer(Modifier.height(4.dp))
        Chronicle.entries(hero).forEach { entry ->
          Text(
            (entry.act?.let { "${it.numeral} · " } ?: "") + (if (entry.unlocked) entry.title else "Sealed chapter"),
            color = if (entry.unlocked) Palette.Gold else Palette.ParchmentDark, fontFamily = MedievalFont, fontWeight = FontWeight.Bold,
            fontSize = 13.sp, lineHeight = 15.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
          )
          Text(
            if (entry.unlocked) entry.text else "The page is blotted with old ink. Press on to read it.",
            color = if (entry.unlocked) Palette.Parchment else Color(0xFF7A6A52), fontSize = 12.sp, lineHeight = 15.sp,
            fontStyle = if (entry.unlocked) FontStyle.Normal else FontStyle.Italic,
          )
          Spacer(Modifier.height(7.dp))
        }
      }
    }
  }
}
