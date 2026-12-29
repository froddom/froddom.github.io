package com.example.froddom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.froddom.domain.BagSelection
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.RunePlace
import com.example.froddom.domain.RuneSwap
import com.example.froddom.domain.StashTab
import com.example.froddom.engine.NpcKind
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette

private sealed interface StashPick {
  data class Chest(val index: Int) : StashPick
  data class Bag(val id: Long) : StashPick
}

/** Session 72, 76: an upright phone's modal is narrower than this: its panels go one above another. */
internal val NARROW_MODAL = 520.dp

/**
 * The stash chest beside the hero's bag. Session 76: the hero's own tabs (one more for each finished Act) and the Shared one every save slot can reach.
 * "Stash" and "Take" move the picked item and pick the next, so tapping on empties a bag; Shift + click moves an item at once.
 */
@Composable
fun StashDialog(vm: GameViewModel) {
  @Suppress("UNUSED_VARIABLE") val v = vm.heroVersion
  val g = vm.engine ?: return
  val hero = g.hero
  val tab = vm.stashTab.takeIf { it.open(hero) } ?: StashTab.PERSONAL_1
  fun itemsOf(t: StashTab): List<Item> = if (t.personal) t.items(hero) else g.stash.items
  val items = itemsOf(tab)
  var pick by remember { mutableStateOf<StashPick?>(null) }
  var hovered by remember { mutableStateOf<StashTab?>(null) }
  var tappedLock by remember { mutableStateOf<StashTab?>(null) }
  var refusal by remember { mutableStateOf<String?>(null) }
  var compared by remember { mutableStateOf<ComparedAt?>(null) }
  val shift = remember { booleanArrayOf(false) } // whether Shift was down at the last press

  fun store(item: Item, next: StashPick?) {
    refusal = if (vm.deposit(item, tab)) null else "${tab.label} is full."
    if (refusal == null) pick = next
  }
  fun take(index: Int, next: StashPick?) {
    refusal = if (vm.withdraw(index, tab) != null) null else "Your bag is full."
    if (refusal == null) pick = next
  }
  fun afterChest(index: Int): StashPick? = if (items.size <= 1) null else StashPick.Chest(index.coerceAtMost(items.size - 2))
  // Shift + click leaves nothing picked: the chest's items shift up by one, and a pick would point at another.
  fun tapChest(i: Int) { tappedLock = null; if (shift[0]) take(i, null) else { refusal = null; pick = StashPick.Chest(i) } }
  fun tapBag(item: Item) { tappedLock = null; if (shift[0]) store(item, null) else { refusal = null; pick = StashPick.Bag(item.id) } }

  val chest: @Composable ColumnScope.(Boolean) -> Unit = { flex ->
    SectionTitle("${if (tab.personal) "${hero.profile.name}'s ${tab.label}" else "Shared Stash"} ${items.size}/${StashTab.SLOTS}")
    Spacer(Modifier.height(4.dp))
    AdaptiveItemGrid(
      slots = StashTab.SLOTS, columns = 5, itemAt = { items.getOrNull(it) }, isSelected = { pick == StashPick.Chest(it) }, onPick = ::tapChest,
      modifier = Modifier.fillMaxSize(), flexible = flex,
    )
  }
  val bag: @Composable ColumnScope.(Boolean) -> Unit = { flex ->
    SectionTitle("Your Bag ${hero.bag.size}/${HeroState.BAG_CAPACITY}")
    Spacer(Modifier.height(4.dp))
    BagGrid(hero.bag, (pick as? StashPick.Bag)?.id, ::tapBag, Modifier.fillMaxSize(), hero.lootFilter, hero.heroClass, flexible = flex)
  }
  val selected: Item? = when (val p = pick) {
    is StashPick.Chest -> items.getOrNull(p.index)
    is StashPick.Bag -> hero.bag.firstOrNull { it.id == p.id }
    null -> null
  }
  // Session 104: a Crown-Rune is held against the ones in the Passive Web, and changes places with one of them from here.
  val jewel = selected?.takeIf { it.rune != null }
  val sockets = if (jewel == null) emptyList() else RuneSwap.sockets(hero)
  val socket = jewel?.let { sockets.chosen(compared, it) }
  val detail: @Composable ColumnScope.(Boolean) -> Unit = { stacked ->
    DetailColumn(selected?.id, Modifier.weight(1f)) {
      if (selected == null) {
        Text(
          "Tap an item in your bag to stash it, or one in the chest to take it" + (if (vm.desktopControls) ". Shift + click moves it at once." else "."),
          color = Palette.ParchmentDark, fontSize = 12.sp, lineHeight = 16.sp,
        )
      } else {
        if (jewel != null) { RuneComparison(hero, jewel, socket, sockets, stacked) { compared = ComparedAt(jewel.id, it.id) }; Spacer(Modifier.height(8.dp)) }
        ItemDetail(selected, hero, equipped = false)
      }
    }
    if (selected != null) {
      Spacer(Modifier.height(6.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      val p = pick
      if (jewel != null && p != null) SwapButton(vm, hero, socket, if (p is StashPick.Chest) RunePlace.Chest(tab, p.index) else RunePlace.Bag(jewel.id), Modifier.weight(1.5f)) { out ->
        refusal = null
        // The rune that came out lies where this one lay: it is picked now, against the same socket, so a second tap undoes the first.
        if (out == null) pick = null else { compared = ComparedAt(out.id, socket!!.id); if (p is StashPick.Bag) pick = StashPick.Bag(out.id) }
      }
      when (p) {
        is StashPick.Chest -> ParchmentButton(
          if (hero.bagFull) "Bag full" else "Take ›", { take(p.index, afterChest(p.index)) }, Modifier.weight(1f), primary = true, enabled = !hero.bagFull,
        )
        is StashPick.Bag -> ParchmentButton(
          if (items.size >= StashTab.SLOTS) "${tab.label} is full" else "‹ Stash",
          { store(selected, BagSelection.afterRemovingId(hero.bag, selected.id)?.let { StashPick.Bag(it) }) },
          Modifier.weight(1f), primary = true, enabled = items.size < StashTab.SLOTS && (!tab.personal || tab.unlocked(hero)),
        )
        null -> Unit
      }
      }
    }
  }

  ModalFrame {
    BoxWithConstraints(
      Modifier.fillMaxSize().pointerInput(Unit) {
        awaitPointerEventScope {
          while (true) awaitPointerEvent(PointerEventPass.Initial).let { if (it.type == PointerEventType.Press) shift[0] = it.keyboardModifiers.isShiftPressed }
        }
      },
    ) {
      val narrow = maxWidth < NARROW_MODAL
      Column(Modifier.fillMaxSize()) {
        DialogHeader(NpcKind.STASH, "Stash Chest", "\"Your own tabs, and a Shared one.\"", hero, vm::closeModal, purse = !narrow)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          StashTab.entries.forEach { t ->
            StashTabChip(
              t, itemsOf(t).size, open = t.open(hero), selected = t == tab, modifier = Modifier.weight(1f),
              onHover = { over -> if (over) hovered = t else if (hovered == t) hovered = null },
            ) {
              refusal = null
              if (t.open(hero)) {
                tappedLock = null
                if (t != tab && pick is StashPick.Chest) pick = null
                vm.stashTab = t
              } else tappedLock = t
            }
          }
        }
        val locked = hovered?.takeIf { !it.open(hero) } ?: tappedLock
        GlyphText(
          refusal ?: locked?.let { "🔒 ${it.label}: ${it.lockText}" }
            ?: if (tab.personal) "Only ${hero.profile.name} can reach this tab." else "Every hero of yours can reach this tab.",
          Modifier.padding(vertical = 4.dp), color = if (refusal != null) Palette.Bad else if (locked != null) Palette.Gold else Palette.ParchmentDark,
          fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        )
        if (narrow) {
          SectionBox(Modifier.fillMaxWidth().weight(1f)) { chest(true) }
          Spacer(Modifier.height(6.dp))
          SectionBox(Modifier.fillMaxWidth().weight(1f)) { bag(true) }
          Spacer(Modifier.height(6.dp))
          SectionBox(Modifier.fillMaxWidth().weight(if (jewel != null) 1.7f else 0.85f)) { detail(true) }
        } else {
          Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionBox(Modifier.weight(1f).fillMaxHeight()) { chest(false) }
            SectionBox(Modifier.weight(1.15f).fillMaxHeight()) { bag(false) }
            SectionBox(Modifier.width(if (jewel != null) 300.dp else 220.dp).fillMaxHeight()) { detail(false) }
          }
        }
      }
    }
  }
}

/** One tab of the chest: its name over how full it is, or a lock over the Act that opens it. */
@Composable
private fun StashTabChip(
  tab: StashTab, count: Int, open: Boolean, selected: Boolean, modifier: Modifier, onHover: (Boolean) -> Unit, onClick: () -> Unit,
) {
  val shape = RoundedCornerShape(10.dp)
  val source = remember { MutableInteractionSource() }
  val over by source.collectIsHoveredAsState()
  LaunchedEffect(over) { onHover(over) }
  val ink = if (selected) Palette.Ink else if (open) Palette.Parchment else Palette.ParchmentDark.copy(alpha = 0.6f)
  Box(
    modifier.clip(shape).background(if (selected) Palette.Ember else if (open) Palette.Leather else Color(0xFF2A1C10)).border(2.dp, Palette.Ink, shape)
      .hoverable(source).focusProperties { canFocus = false }.clickable(onClick = onClick).padding(horizontal = 2.dp, vertical = 4.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      GlyphText(
        if (open) tab.label else "🔒 ${tab.number}", color = ink, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 13.sp, lineHeight = 15.sp,
        maxLines = 1, softWrap = false,
      )
      Text(
        if (open) "$count/${StashTab.SLOTS}" else tab.lockCaption, color = ink, fontWeight = FontWeight.Bold, fontSize = 9.sp, lineHeight = 11.sp,
        maxLines = 1, softWrap = false,
      )
    }
  }
}
