package com.example.froddom.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import com.example.froddom.domain.Act3State
import com.example.froddom.domain.Act4State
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
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.QuestBoard
import com.example.froddom.domain.SideQuest
import com.example.froddom.domain.RunePlace
import com.example.froddom.domain.RuneSwap
import com.example.froddom.domain.SealKey
import com.example.froddom.domain.QuestState
import com.example.froddom.domain.RegionQuest
import com.example.froddom.domain.Slot
import com.example.froddom.domain.StatKind
import com.example.froddom.engine.Zone
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette

/** Session 87: a drawer narrower than this (an S23, landscape, beside its camera) writes "Lv 50 Paladin" and slim tabs, so nothing beside them is cut. */
private val SHORT_TITLE = 760.dp
/** Session 109: under this the drawer (a phone held sideways) has no height to spare for a jewel's comparison. */
private val LOW_DRAWER = 310.dp
private val PanelShape = RoundedCornerShape(14.dp)

/**
 * The dimmed backdrop behind a modal. It always swallows touches (nothing reaches the world or HUD below). Session 16:
 * with [onDismiss], a tap that lands on the backdrop itself (not on the card, which uses [swallowTaps]) closes the modal.
 */
fun Modifier.modalScrim(onDismiss: (() -> Unit)? = null): Modifier =
  if (onDismiss == null) padLayer().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
  else padLayer().pointerInput(onDismiss) { detectTapGestures(onTap = { onDismiss() }) }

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

/** Two boxes side by side ([firstWidth]: the first one's width, else they halve it). Session 87: one over the other on an upright phone. */
@Composable
private fun TwoPanes(first: @Composable ColumnScope.() -> Unit, second: @Composable ColumnScope.() -> Unit, firstWidth: Dp? = null) {
  BoxWithConstraints(Modifier.fillMaxSize()) {
    if (maxWidth < NARROW_MODAL) Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      SectionBox(Modifier.fillMaxWidth().weight(1f), first)
      SectionBox(Modifier.fillMaxWidth().weight(1f), second)
    } else Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      SectionBox((if (firstWidth != null) Modifier.width(firstWidth) else Modifier.weight(1f)).fillMaxHeight(), first)
      SectionBox(Modifier.weight(1f).fillMaxHeight(), second)
    }
  }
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
    val compact = maxWidth < SHORT_TITLE
    // Session 72: on an upright phone the tabs take a line of their own (they pushed the close button off the screen).
    val narrow = maxWidth < NARROW_MODAL
    val tabs: @Composable RowScope.() -> Unit = {
      DrawerTab.entries.forEach { t ->
        val name = if (compact) t.short else t.label // Session 115: on every phone, for the trophy beside them
        val label = if (t == DrawerTab.PASSIVES && hero.unspentPoints > 0) "$name (${hero.unspentPoints})" else name
        // Session 82: there they share the line out by the length of their names, so none is ever off its end.
        if (narrow) TabChip(label, t == tab, horizontalPadding = 1.dp, fontSize = 11.sp, modifier = Modifier.weight(label.length + 3f)) { vm.setDrawerTab(t) }
        else TabChip(label, t == tab, horizontalPadding = if (compact) 5.dp else 8.dp, fontSize = if (compact) 12.sp else 13.sp) { vm.setDrawerTab(t) }
      }
    }
    Column {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      Portrait(hero.heroClass, Modifier.size(40.dp))
      Spacer(Modifier.width(8.dp))
      Column(Modifier.weight(1f).padding(end = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            hero.profile.name, color = Palette.Parchment, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 17.sp,
            lineHeight = 19.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
          )
          if (hero.apex.conqueror) TrophyBadge(words = !compact || narrow) // Session 103
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            "${if (compact) "Lv" else "Level"} ${hero.level} ${if (compact && !narrow) hero.heroClass.title else hero.heroClass.displayName} · ", color = Palette.Gold,
            fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          GlyphText("● ${hero.gold} · ◆ ${hero.forgeShards}", color = Palette.Gold, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1, softWrap = false)
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 4.dp), verticalAlignment = Alignment.CenterVertically) {
        AchievementsButton(vm.deeds) { vm.openAchievements(fromDrawer = true) } // Session 115: left of the tabs, which stay where they were
        if (!narrow) tabs()
        Spacer(Modifier.width(2.dp))
        CloseButton(vm::closeModal)
      }
    }
    if (narrow) Row(Modifier.fillMaxWidth().padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) { tabs() }
    }
    }
    Spacer(Modifier.height(6.dp))
    Box(Modifier.fillMaxWidth().weight(1f)) {
      when (tab) {
        DrawerTab.GEAR -> GearTab(vm, hero, canSell = g.inTown)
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
  data class Pouch(val material: Material) : Pick
}

@Composable
private fun GearTab(vm: GameViewModel, hero: HeroState, canSell: Boolean) {
  var pick by remember { mutableStateOf<Pick?>(null) }
  var compared by remember { mutableStateOf<ComparedAt?>(null) }
  // Session 9: on a compact phone (drawer < 700 dp wide) the side panels slim down so the 6 × 4 bag keeps
  // every column on screen (fixed 196 + 250 dp panels left it ~136 dp, below six 24 dp tiles).
  BoxWithConstraints(Modifier.fillMaxSize()) {
  val compact = maxWidth < 700.dp
  // Session 76: on an upright phone the worn gear, the bag and the details go one above another (the side panels alone were wider than the screen).
  val narrow = maxWidth < NARROW_MODAL
  val low = !narrow && maxHeight < LOW_DRAWER
  // Session 56: a phone's browser leaves the drawer ~260 dp: smaller tiles there, and the panel scrolls, so no material is ever out of reach.
  val tile = if (narrow) ((maxWidth - 16.dp - 3.dp * (Slot.GEAR.size - 1)) / Slot.GEAR.size).coerceAtMost(52.dp) else if (compact || maxHeight < 300.dp) 42.dp else 52.dp
  val gearSlot: @Composable (Slot, Dp) -> Unit = { slot, width ->
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(width)) {
      ItemTile(hero.equipment[slot], slot, pick == Pick.Worn(slot), tile, { pick = Pick.Worn(slot) })
      Text(
        slot.displayName, color = Palette.ParchmentDark, fontSize = if (narrow) 8.sp else 9.sp, letterSpacing = if (narrow) 0.sp else TextUnit.Unspecified, lineHeight = 11.sp, maxLines = 1, softWrap = false,
        overflow = TextOverflow.Clip,
      )
    }
  }
  val materials: @Composable () -> Unit = { MaterialGrid(hero, (pick as? Pick.Pouch)?.material, { pick = Pick.Pouch(it) }, compact = true) }
  val bag: @Composable ColumnScope.() -> Unit = {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Box(Modifier.weight(1f)) { SectionTitle(if (narrow) "Bag ${hero.bag.size}/${HeroState.BAG_CAPACITY}" else "Bag") }
      // Session 14: the Loot Filter pane (replaces Session 8's "Hide Normal Gear" toggle).
      FilterChip(if (compact) "Filter" else "🔍 Loot Filter", hero.lootFilter.active) { vm.openLootFilter(fromDrawer = true) }
    }
    Spacer(Modifier.height(4.dp))
    BagGrid(hero.bag, (pick as? Pick.Bagged)?.id, { pick = Pick.Bagged(it.id) }, Modifier.fillMaxSize(), hero.lootFilter, hero.heroClass, flexible = narrow)
  }
  val selected: Item? = when (val p = pick) {
    is Pick.Worn -> hero.equipment[p.slot]
    is Pick.Bagged -> hero.bag.firstOrNull { it.id == p.id }
    is Pick.Pouch, null -> null
  }
  // Session 104: as in the stash, a Crown-Rune is held against the ones in the Passive Web.
  val jewel = selected?.takeIf { it.rune != null }
  val sockets = if (jewel == null) emptyList() else RuneSwap.sockets(hero)
  val socket = jewel?.let { sockets.chosen(compared, it) }
  val detail: @Composable ColumnScope.() -> Unit = {
    val material = (pick as? Pick.Pouch)?.material
    // Session 11: a fresh scroll state per pick, so the Hero Sheet always opens at its top (its "Hero Sheet"
    // heading never starts clipped after an item's longer detail had been scrolled).
    DetailColumn(material ?: selected?.id, Modifier.weight(1f)) {
      if (narrow && selected == null) { materials(); Spacer(Modifier.height(6.dp)) }
      if (material != null) MaterialDetail(material, hero) else if (selected == null) HeroSheet(hero) else {
        if (jewel != null) RuneComparison(hero, jewel, socket, sockets, low) { compared = ComparedAt(jewel.id, it.id) }
        // Session 109: the comparison says all there is to say of a jewel; without a socket to compare with, its own card does.
        if (jewel == null || socket == null) ItemDetail(selected, hero, equipped = pick is Pick.Worn)
      }
      if (narrow && selected != null && socket == null) { Spacer(Modifier.height(8.dp)); materials() }
    }
    if (selected != null) {
      Spacer(Modifier.height(6.dp))
      if (pick is Pick.Worn) {
        ParchmentButton("Unequip", { vm.unequip(selected.slot); pick = Pick.Bagged(selected.id) }, Modifier.fillMaxWidth())
      } else {
        // Equip (or the greyed "Requires Lv X") gets a full row so the requirement is never clipped.
        if (selected.rune != null) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          SwapButton(vm, hero, socket, RunePlace.Bag(selected.id), Modifier.weight(1.4f)) { out -> pick = out?.let { compared = ComparedAt(it.id, socket!!.id); Pick.Bagged(it.id) } }
          ParchmentButton("Passives", { vm.setDrawerTab(DrawerTab.PASSIVES) }, Modifier.weight(1f))
        }
        // Session 55: a Rift Crest is worked right here in the bag.
        else if (selected.isMap) CrestOrbs(selected, hero) { vm.craftOrb(selected, it) }
        else EquipButton(selected, hero, { if (vm.equip(selected) == true) pick = Pick.Worn(selected.slot) }, Modifier.fillMaxWidth())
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
  if (narrow) {
    // As tall as four rows of full-width tiles, but never more than the details below it can spare.
    val bagHeight = minOf((maxWidth - 16.dp + 5.dp) / BAG_COLUMNS * 4 + 42.dp, maxHeight * 0.46f)
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      SectionBox(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Slot.GEAR.forEach { gearSlot(it, tile + 2.dp) } }
      }
      SectionBox(Modifier.fillMaxWidth().height(bagHeight)) { bag() }
      SectionBox(Modifier.fillMaxWidth().weight(1f)) { detail() }
    }
  } else Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    SectionBox(Modifier.width(if (compact) 178.dp else 196.dp).fillMaxHeight()) {
      DetailColumn(null, Modifier.weight(1f)) {
        SectionTitle("Equipped")
        Spacer(Modifier.height(4.dp))
        Slot.GEAR.chunked(3).forEach { row ->
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { row.forEach { gearSlot(it, if (tile < 50.dp) tile + 8.dp else tile + 4.dp) } }
          Spacer(Modifier.height(4.dp))
        }
        Spacer(Modifier.height(2.dp))
        SectionTitle("Materials")
        Spacer(Modifier.height(4.dp))
        materials()
        Spacer(Modifier.height(4.dp))
        Text(
          "Bag ${hero.bag.size}/${HeroState.BAG_CAPACITY}", color = Palette.ParchmentDark, fontSize = 11.sp, maxLines = 1, softWrap = false,
        )
      }
    }
    SectionBox(Modifier.weight(1f).fillMaxHeight()) { bag() }
    SectionBox(Modifier.width(if (jewel != null) (if (compact) 250.dp else 300.dp) else if (compact) 214.dp else 250.dp).fillMaxHeight()) { detail() }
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
    Box(Modifier.weight(1f)) { when (tab) { ActTab.ACT_II -> ActTwoQuests(hero); ActTab.ACT_III -> ActThreeQuests(hero); ActTab.ACT_IV -> ActFourQuests(hero); else -> ActOneQuests(hero) } }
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
  TwoPanes(
    first = {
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
          if (Rifts.unlocked(hero)) "Endgame · ${StoryAct.ENDGAME}: open at the Rift Stone, up to Tier ${Rifts.maxTier(hero)}. The Star Chart at the Astrolabe: " +
            (if (com.example.froddom.domain.StarChart.awake(hero)) "${hero.chart.lit.size} of ${com.example.froddom.domain.StarChart.visions.size} stars lit." else "dark until Aurelion falls.")
          else "Then the endgame · ${StoryAct.ENDGAME}: Tiers 1–${Rifts.GATE_TIER} open when Archon Solarius falls, the rest and the Star Chart with Aurelion.",
          color = Color(0xFFC9A0FF), fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold,
        )
      }
    },
    second = {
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
    },
  )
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
  TwoPanes(
    first = {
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
        Spacer(Modifier.height(10.dp))
        QuestBlock(
          "${Act2State.HALLS_NUMERAL} · ${Act2State.HALLS_TITLE}", area(ActPacing.ACT_V_HALLS, Act2State.HALLS_TITLE),
          status(after(a.galleries, Act2State.GALLERIES_TITLE), a.halls, "Complete. The mill is silent."),
          listOf(
            "Set the Rune-Brakes (${a.brakes}/${Act2State.BRAKES})" to (a.brakes >= Act2State.BRAKES),
            "Slay Hrungar, the Last Smelter" to a.hrungarSlain,
          ),
          reward(Act2State.HALLS_GOLD, Act2State.HALLS_SHARDS, Act2State.HALLS_XP, Act2State.HALLS_ITEM_LEVEL),
          "One brake north, one south, one in the loft over Hrungar's hall: each stops a pair of blades. Step off the ring when his maul goes up.",
        )
      }
    },
    second = {
      Column(Modifier.verticalScroll(rememberScrollState())) {
        QuestBlock(
          "${Act2State.MYCELIUM_NUMERAL} · ${Act2State.MYCELIUM_TITLE}", area(ActPacing.ACT_V_MYCELIUM, Act2State.MYCELIUM_TITLE),
          status(if (a.mycelium == QuestStage.NOT_STARTED) after(a.halls, Act2State.HALLS_TITLE) else null, a.mycelium, "Complete. The sunken bridge is up."),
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
            "Hunt down Gorrath and take the ${Act2State.RELIC_KEY}" to a.relicKey,
            "Open the archway to the Hollow Throne" to a.throneOpen,
          ),
          reward(Act2State.VAULTS_GOLD, Act2State.VAULTS_SHARDS, Act2State.VAULTS_XP, Act2State.VAULTS_ITEM_LEVEL),
          "He walks his hall, the nave and both vaults in turn: the key on your map is his. Meet him away from his guards, and step aside when a shield goes back.",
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
          "Her fall raises every drop's ceiling to iLvl ${LootGenerator.VESPERA_ITEM_LEVEL}.",
        )
      }
    },
  )
}

/** Session 60: the third campaign, above the caverns: Quest X. */
@Composable
private fun ActThreeQuests(hero: HeroState) {
  val a = hero.act3
  val open = Act3State.liftOpen(hero)
  SectionBox(Modifier.fillMaxSize()) {
    Column(Modifier.verticalScroll(rememberScrollState())) {
      SectionTitle(Act3State.ACT_TITLE)
      Spacer(Modifier.height(4.dp))
      QuestBlock(
        "${Act3State.ASCENT_NUMERAL} · ${Act3State.ASCENT_TITLE}",
        "Area level ${ActPacing.ACT_VI_APPROACH.first}–${ActPacing.ACT_VI_APPROACH.last} · The Sunstone Approach",
        when {
          !open -> "Locked: slay Matriarch Vespera to unseal the Sunstone Lift."
          !a.ascended -> "Ride the Sunstone Lift, on the Lantern-Hold's north shelf."
          a.ascent == QuestStage.NOT_STARTED -> "Available: speak with Juniper at the Hearth Outpost."
          a.ascent == QuestStage.ACTIVE -> "In progress"
          a.ascent == QuestStage.READY_TO_TURN_IN -> "Objectives complete: return to Juniper!"
          else -> "Complete. The road to Highreach is lit."
        },
        listOf(
          "Light the Sunstone Beacons (${a.beacons}/${Act3State.BEACONS})" to (a.beacons >= Act3State.BEACONS),
          "Defeat Aurek, the Watchtower Gate Captain" to a.captainSlain,
        ),
        "Reward: ${Act3State.ASCENT_GOLD} gold, ${Act3State.ASCENT_SHARDS} shards, ${Act3State.ASCENT_XP} XP and an iLvl ${Act3State.ASCENT_ITEM_LEVEL} Rare.",
        "One beacon north of the first terrace, one south, one in the upper court; clear each one's garrison first. Cross behind the sun-blades. Gear up here is iLvl ${ActPacing.ACT_VI_APPROACH.first}–${ActPacing.ACT_VI_APPROACH.last}.",
      )
      Spacer(Modifier.height(8.dp))
      QuestBlock(
        "${Act3State.CHIME_NUMERAL} · ${Act3State.CHIME_TITLE}",
        "Area level ${ActPacing.ACT_VI_BELFRY.first}–${ActPacing.ACT_VI_BELFRY.last} · The Clockwork Belfry",
        when {
          a.ascent != QuestStage.COMPLETE -> "Locked: finish ${Act3State.ASCENT_NUMERAL} for Juniper."
          a.chime == QuestStage.NOT_STARTED -> "Available: speak with Juniper at the Hearth Outpost."
          a.chime == QuestStage.ACTIVE -> "In progress"
          a.chime == QuestStage.READY_TO_TURN_IN -> "Objectives complete: return to Juniper!"
          else -> "Complete. The Great Bell is silent."
        },
        listOf(
          "Still the Chime-Bells (${a.bells}/${Act3State.BELLS})" to a.greatBellSilent,
          "Defeat Belfry Master Corvus" to a.corvusSlain,
        ),
        "Reward: ${Act3State.CHIME_GOLD} gold, ${Act3State.CHIME_SHARDS} shards, ${Act3State.CHIME_XP} XP and an iLvl ${Act3State.CHIME_ITEM_LEVEL} Rare or a Unique.",
        "The gate behind the Watchtower opens when Aurek falls. Leave Corvus's stroke, then step back in before the Great Bell answers. Gear up there is iLvl ${ActPacing.ACT_VI_BELFRY.first}–${ActPacing.ACT_VI_BELFRY.last}.",
      )
      Spacer(Modifier.height(8.dp))
      QuestBlock(
        "${Act3State.MEWS_NUMERAL} · ${Act3State.MEWS_TITLE}",
        "Area level ${ActPacing.ACT_VI_MEWS.first}–${ActPacing.ACT_VI_MEWS.last} · The Gilded Mews",
        when {
          a.chime != QuestStage.COMPLETE -> "Locked: finish ${Act3State.CHIME_NUMERAL} for Juniper."
          a.mews == QuestStage.NOT_STARTED -> "Available: speak with Juniper at the Hearth Outpost."
          a.mews == QuestStage.ACTIVE -> "In progress"
          a.mews == QuestStage.READY_TO_TURN_IN -> "Objectives complete: return to Juniper!"
          else -> "Complete. The birds are only birds again."
        },
        listOf(
          "Haul down the Great Sun-Standard and hold its winch" to a.coloursStruck,
          "Defeat Ysolde, the Falcon-Marshal" to a.ysoldeSlain,
        ),
        "Reward: ${Act3State.MEWS_GOLD} gold, ${Act3State.MEWS_SHARDS} shards, ${Act3State.MEWS_XP} XP and an iLvl ${Act3State.MEWS_ITEM_LEVEL} Rare or a Unique.",
        "The stair behind the Great Bell opens when Corvus falls. Clear the jess yard, loose the winch and stay inside its ring until the colours are down. Leave the glint on the ground before the bird lands on it.",
      )
      Spacer(Modifier.height(8.dp))
      QuestBlock(
        "${Act3State.CROWN_NUMERAL} · ${Act3State.CROWN_TITLE}",
        "Area level ${ActPacing.ACT_VI_SUMMIT.first}–${ActPacing.ACT_VI_SUMMIT.last} · The Sunstone Spire Summit",
        when {
          a.mews != QuestStage.COMPLETE && a.crown == QuestStage.NOT_STARTED -> "Locked: finish ${Act3State.MEWS_NUMERAL} for Juniper."
          a.crown == QuestStage.NOT_STARTED -> "Available: speak with Juniper at the Hearth Outpost."
          a.crown == QuestStage.ACTIVE -> "In progress"
          a.crown == QuestStage.READY_TO_TURN_IN -> "Objectives complete: return to Juniper!"
          else -> "Complete. ${Act3State.ACT_NUMERAL} is told, and the sun is anybody's."
        },
        listOf("Defeat Archon Solarius, Warden of the Highreach" to a.solariusSlain),
        "Reward: ${Act3State.CROWN_GOLD} gold, ${Act3State.CROWN_SHARDS} shards, ${Act3State.CROWN_XP} XP and an iLvl ${Act3State.CROWN_ITEM_LEVEL} Rare or a Unique.",
        "The stair at the Mews' far end opens when Ysolde and her colours fall. Stand between Solarius's lances; when his Sun-Ring opens, stand close or far, then leave the middle. Gear up there is iLvl ${ActPacing.ACT_VI_SUMMIT.first}–${ActPacing.ACT_VI_SUMMIT.last}. His fall wakes Oakhaven's Rift Stone: Tiers 1–${Rifts.GATE_TIER}.",
      )
    }
  }
}

/** Session 69: Act IV's page: Quests XIII to XV. */
@Composable
private fun ActFourQuests(hero: HeroState) {
  val a = hero.act4
  SectionBox(Modifier.fillMaxSize()) {
    Column(Modifier.verticalScroll(rememberScrollState())) {
      SectionTitle(Act4State.ACT_TITLE)
      Spacer(Modifier.height(4.dp))
      QuestBlock(
        "${Act4State.FRAGMENTS_NUMERAL} · ${Act4State.FRAGMENTS_TITLE}",
        "Area level ${ActPacing.ACT_VII_SANCTUM.first}–${ActPacing.ACT_VII_SANCTUM.last} · The Starfall Sanctum",
        when {
          !Act4State.bridgeOpen(hero) -> "Locked: slay Archon Solarius to wake the Starlight Lift."
          !a.entered -> "Ride the Starlight Lift, in the Archon's Rest at the Spire's Summit."
          a.fragments == QuestStage.NOT_STARTED -> "Available: speak with Astronomer Lyra in the Lee."
          a.fragments == QuestStage.ACTIVE -> "In progress"
          a.fragments == QuestStage.READY_TO_TURN_IN -> "Objective complete: return to Astronomer Lyra!"
          else -> "Complete. The Star-Road is open."
        },
        listOf("Defeat Star-Seer Aelira on her dais" to a.aeliraSlain),
        "Reward: ${Act4State.FRAGMENTS_GOLD} gold, ${Act4State.FRAGMENTS_SHARDS} shards, ${Act4State.FRAGMENTS_XP} XP and an iLvl ${Act4State.FRAGMENTS_ITEM_LEVEL} Rare or a Unique.",
        "Step off an Astral Well as it brightens. When Aelira looks up, keep moving until three stars have landed; past half her strength, stand close or far when the ring opens. Gear here is iLvl ${ActPacing.ACT_VII_SANCTUM.first}–${ActPacing.ACT_VII_SANCTUM.last}.",
      )
      Spacer(Modifier.height(8.dp))
      QuestBlock(
        "${Act4State.WARDEN_NUMERAL} · ${Act4State.WARDEN_TITLE}",
        "Area level ${ActPacing.ACT_VII_CAUSEWAY.first}–${ActPacing.ACT_VII_CAUSEWAY.last} · The Astral Causeway",
        when {
          !a.sanctumCleared -> "Locked: finish ${Act4State.FRAGMENTS_NUMERAL} for Astronomer Lyra."
          a.warden == QuestStage.NOT_STARTED -> "Available: speak with Astronomer Lyra in the Lee."
          a.warden == QuestStage.ACTIVE -> "In progress"
          a.warden == QuestStage.READY_TO_TURN_IN -> "Objective complete: return to Astronomer Lyra!"
          else -> "Complete. The Star-Gate is open."
        },
        listOf("Defeat Lord Malakor at his altar" to a.malakorSlain),
        "Reward: ${Act4State.WARDEN_GOLD} gold, ${Act4State.WARDEN_SHARDS} shards, ${Act4State.WARDEN_XP} XP and an iLvl ${Act4State.WARDEN_ITEM_LEVEL} Rare or a Unique.",
        "Walk through the arch behind Aelira's dais. Cross a Void Fissure just after it bursts. When Malakor's rift opens, walk out of it at once; past half his strength, never stand still. Gear here is iLvl ${ActPacing.ACT_VII_CAUSEWAY.first}–${ActPacing.ACT_VII_CAUSEWAY.last}.",
      )
      Spacer(Modifier.height(8.dp))
      QuestBlock(
        "${Act4State.CROWN_NUMERAL} · ${Act4State.CROWN_TITLE}",
        "Area level ${ActPacing.ACT_VII_OBSERVATORY.first}–${ActPacing.ACT_VII_OBSERVATORY.last} · The Star-Crown Observatory",
        when {
          !a.roadCleared -> "Locked: finish ${Act4State.WARDEN_NUMERAL} for Astronomer Lyra."
          a.crown == QuestStage.NOT_STARTED -> "Available: speak with Astronomer Lyra in the Lee."
          a.crown == QuestStage.ACTIVE -> "In progress"
          a.crown == QuestStage.READY_TO_TURN_IN -> "Objective complete: return to Astronomer Lyra!"
          else -> "Complete. ${Act4State.ACT_NUMERAL} is told to its end."
        },
        listOf("Defeat Celestial Sovereign Aurelion at his Throne" to a.aurelionSlain),
        "Reward: ${Act4State.CROWN_GOLD} gold, ${Act4State.CROWN_SHARDS} shards, ${Act4State.CROWN_XP} XP, an iLvl ${Act4State.CROWN_ITEM_LEVEL} Rare or a Unique, and Aurelion's Astral Crown.",
        "Pass the Star-Gate behind Malakor's altar. When Aurelion lifts both hands, stop hitting him and move. His Astral Minions each fill a Flask charge. When the Astral Tempest gathers, get under the golden dome, stay under it as it drifts, and step out from under his fists. Gear here is iLvl ${ActPacing.ACT_VII_OBSERVATORY.first}–${ActPacing.ACT_VII_OBSERVATORY.last}. His fall opens Rift Tiers ${Rifts.GATE_TIER + 1}–${Rifts.STARFALL_TIER} and the Star Chart.",
      )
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
    Text(text, color = if (done) Palette.Good else Palette.Parchment, fontSize = 13.sp, lineHeight = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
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
  TwoPanes(
    firstWidth = 306.dp,
    first = {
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
                fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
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
    },
    second = {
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
    },
  )
}
