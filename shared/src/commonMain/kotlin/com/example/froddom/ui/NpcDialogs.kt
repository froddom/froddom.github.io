package com.example.froddom.ui

import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.Act2State
import com.example.froddom.domain.Act3State
import com.example.froddom.domain.Act4State
import com.example.froddom.domain.ActPacing
import com.example.froddom.domain.ActTab
import com.example.froddom.domain.ElderStep
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.froddom.domain.StoryAct
import com.example.froddom.domain.AbbeyQuestState
import com.example.froddom.domain.CausewayQuestState
import com.example.froddom.domain.Progression
import com.example.froddom.domain.Rifts
import com.example.froddom.domain.BagSelection
import com.example.froddom.domain.Chronicle
import com.example.froddom.domain.ElderAction
import com.example.froddom.domain.ElderDesk
import com.example.froddom.domain.CrownShard
import com.example.froddom.domain.Blacksmith
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.CrownRune
import com.example.froddom.domain.CrownRunes
import com.example.froddom.domain.ForgeAction
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.OrbCrafting
import com.example.froddom.domain.MapSynthesis
import com.example.froddom.domain.RiftCrests
import com.example.froddom.domain.OrbExchange
import com.example.froddom.domain.QuestBoard
import com.example.froddom.domain.QuestGiver
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.SideQuest
import com.example.froddom.domain.QuestState
import com.example.froddom.domain.RegionQuest
import com.example.froddom.domain.Slot
import com.example.froddom.domain.Waystone
import com.example.froddom.domain.ResetArea
import com.example.froddom.domain.elderDialogue
import com.example.froddom.engine.NpcKind
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette
import kotlin.math.roundToInt

@Composable
private fun NpcPortrait(kind: NpcKind, modifier: Modifier) {
  val framed = modifier.clip(CircleShape).background(Color(0xFF3B5A2E)).border(3.dp, Palette.Gold, CircleShape)
  val vector: DrawScope.() -> Unit = {
    val u = size.minDimension * 0.6f
    val feetY = if (kind == NpcKind.ELDER) size.height * 0.5f + u * 0.75f else size.height * 0.5f + u * 0.55f
    drawNpc(kind, Offset(size.width / 2f, feetY), u, Stroke(u * 0.05f), 0f)
  }
  val sprite = SpriteId.of(kind)
  if (sprite == null) {
    Canvas(framed, onDraw = vector)
    return
  }
  // Session 7: the hand-inked NPC, greeting (its action frame) every few seconds while the dialog is open.
  SpriteFigure(
    sprite, framed, feetY = 1.38f, bodyFraction = 1.3f, feetX = if (kind == NpcKind.ELDER) 0.56f else 0.5f, flourishEvery = 3.2f,
    flourishSecs = 0.8f, fallback = vector,
  )
}

@Composable
fun ElderDialog(vm: GameViewModel) {
  @Suppress("UNUSED_VARIABLE") val v = vm.heroVersion
  val g = vm.engine ?: return
  val hero = g.hero
  val q = hero.quest
  // Session 8: the Elder's side errands share his dialog with the story.
  var board by remember { mutableStateOf(false) }
  Box(
    Modifier.fillMaxSize().background(Color(0x99000000))
      .modalScrim(vm::closeModal)
      .windowInsetsPadding(WindowInsets.safeDrawing).padding(10.dp),
    contentAlignment = Alignment.BottomCenter,
  ) {
    Row(
      Modifier.widthIn(max = 640.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).swallowTaps().background(Palette.Parchment)
        .border(3.dp, Palette.Ink, RoundedCornerShape(16.dp)).padding(12.dp),
      verticalAlignment = Alignment.Top,
    ) {
      NpcPortrait(NpcKind.ELDER, Modifier.size(92.dp))
      Spacer(Modifier.width(12.dp))
      Column(Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.Bottom) {
          Text(
            "Elder Badger Aldous", fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 18.sp, color = Palette.Leather,
            maxLines = 1, softWrap = false,
          )
          Spacer(Modifier.width(10.dp))
          // Session 7: where the hero is in the story. Session 30: the Act and its quest wrap onto a second line.
          Text(
            Chronicle.elderHeading(hero), fontFamily = MedievalFont, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 14.sp, color = Palette.Ember,
            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
          )
        }
        Spacer(Modifier.height(4.dp))
        if (board) {
          QuestBoardList(vm, hero, QuestGiver.ELDER, light = true, modifier = Modifier.heightIn(max = 190.dp))
        } else {
          Column(Modifier.heightIn(max = 150.dp).verticalScroll(rememberScrollState())) {
            Text(elderDialogue(hero), color = Palette.Ink, fontSize = 14.sp, lineHeight = 19.sp, fontFamily = MedievalFont)
          }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          if (board || ElderStep.next(hero) != ElderStep.ACT_II) ParchmentButton(if (board) "◂ Story" else boardLabel(hero, QuestGiver.ELDER, "Errands"), { board = !board })
          // Session 16: the dialog stays open after Accept / Turn In and re-reads the next offer from the hero.
          val offer = if (board) null else ElderDesk.offer(hero)
          // Session 49: his two-step talk once the Crown is reforged: the Rifts, then the way down to Act II.
          val step = if (board || offer != null) null else ElderStep.next(hero)
          if (offer != null) {
            val rq = offer.region
            val pick: Pair<String, () -> Unit> = when (offer.action) {
              ElderAction.ACCEPT_BRIAR -> "Accept: ${QuestState.TITLE}" to vm::acceptQuest
              ElderAction.TURN_IN_BRIAR -> "Turn in quest" to vm::turnInQuest
              ElderAction.TURN_IN_CAUSEWAY -> "Turn in: ${CausewayQuestState.TITLE}" to vm::turnInCausewayQuest
              ElderAction.ACCEPT_CAUSEWAY -> "Accept: ${CausewayQuestState.TITLE}" to vm::acceptCausewayQuest
              ElderAction.ACCEPT_ABBEY -> "Accept: ${AbbeyQuestState.TITLE}" to vm::acceptAbbeyQuest
              ElderAction.TURN_IN_ABBEY -> "Turn in: ${AbbeyQuestState.TITLE}" to vm::turnInAbbeyQuest
              ElderAction.CLAIM_HUNT -> "Claim the hunt's bounty" to vm::turnInHunt
              ElderAction.ACCEPT_REGION -> "Accept: ${rq!!.title}" to { vm.acceptRegionQuest(rq) }
              ElderAction.TURN_IN_REGION -> "Turn in: ${rq!!.title}" to { vm.turnInRegionQuest(rq) }
            }
            ParchmentButton(pick.first, { pick.second() }, primary = true)
          }
          when (step) {
            ElderStep.RIFTS -> ParchmentButton("One thing more?", vm::hearRiftTalk, primary = true)
            ElderStep.ACT_II -> {
              ParchmentButton(ElderStep.GO, { vm.chooseAct(go = true) }, primary = true)
              ParchmentButton(ElderStep.STAY, { vm.chooseAct(go = false) })
            }
            null -> Unit
          }
          if (step != ElderStep.ACT_II) ParchmentButton("Farewell", vm::closeModal)
        }
      }
    }
  }
}

/** Session 45: Pip the Mole Lamplighter, Act II's quest giver (Quests V to VIII), in the Lantern-Hold. */
@Composable
fun PipDialog(vm: GameViewModel) {
  @Suppress("UNUSED_VARIABLE") val v = vm.heroVersion
  val g = vm.engine ?: return
  val hero = g.hero
  val a = hero.act2
  Box(
    Modifier.fillMaxSize().background(Color(0x99000000))
      .modalScrim(vm::closeModal)
      .windowInsetsPadding(WindowInsets.safeDrawing).padding(10.dp),
    contentAlignment = Alignment.BottomCenter,
  ) {
    Row(
      Modifier.widthIn(max = 640.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).swallowTaps().background(Palette.Parchment)
        .border(3.dp, Palette.Ink, RoundedCornerShape(16.dp)).padding(12.dp),
      verticalAlignment = Alignment.Top,
    ) {
      NpcPortrait(NpcKind.PIP, Modifier.size(92.dp))
      Spacer(Modifier.width(12.dp))
      Column(Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.Bottom) {
          Text(
            "Pip the Mole Lamplighter", fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 18.sp, color = Palette.Leather,
            maxLines = 1, softWrap = false,
          )
          Spacer(Modifier.width(10.dp))
          Text(
            Act2State.ACT_TITLE, fontFamily = MedievalFont, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 14.sp, color = Palette.Ember,
            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
          )
        }
        Spacer(Modifier.height(4.dp))
        Column(Modifier.heightIn(max = 150.dp).verticalScroll(rememberScrollState())) {
          Text(a.pipDialogue(hero.profile.name), color = Palette.Ink, fontSize = 14.sp, lineHeight = 19.sp, fontFamily = MedievalFont)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          // The dialog stays open after Accept / Turn In and re-reads the next offer (Session 16's rule).
          val pick: Pair<String, () -> Unit>? = when {
            a.lantern == QuestStage.NOT_STARTED -> "Accept: ${Act2State.LANTERN_TITLE}" to vm::acceptLantern
            a.lantern == QuestStage.READY_TO_TURN_IN -> "Turn in: ${Act2State.LANTERN_TITLE}" to vm::turnInLantern
            a.lantern == QuestStage.COMPLETE && a.galleries == QuestStage.NOT_STARTED -> "Accept: ${Act2State.GALLERIES_TITLE}" to vm::acceptGalleries
            a.galleries == QuestStage.READY_TO_TURN_IN -> "Turn in: ${Act2State.GALLERIES_TITLE}" to vm::turnInGalleries
            a.galleries == QuestStage.COMPLETE && a.halls == QuestStage.NOT_STARTED -> "Accept: ${Act2State.HALLS_TITLE}" to vm::acceptHalls
            a.halls == QuestStage.READY_TO_TURN_IN -> "Turn in: ${Act2State.HALLS_TITLE}" to vm::turnInHalls
            a.halls == QuestStage.COMPLETE && a.mycelium == QuestStage.NOT_STARTED -> "Accept: ${Act2State.MYCELIUM_TITLE}" to vm::acceptMycelium
            a.mycelium == QuestStage.READY_TO_TURN_IN -> "Turn in: ${Act2State.MYCELIUM_TITLE}" to vm::turnInMycelium
            a.throne == QuestStage.READY_TO_TURN_IN -> "Turn in: ${Act2State.THRONE_TITLE}" to vm::turnInThrone
            a.mycelium == QuestStage.COMPLETE && a.vaults == QuestStage.NOT_STARTED -> "Accept: ${Act2State.VAULTS_TITLE}" to vm::acceptVaults
            a.vaults == QuestStage.READY_TO_TURN_IN -> "Turn in: ${Act2State.VAULTS_TITLE}" to vm::turnInVaults
            a.vaults == QuestStage.COMPLETE && a.throne == QuestStage.NOT_STARTED -> "Accept: ${Act2State.THRONE_TITLE}" to vm::acceptThrone
            else -> null
          }
          if (pick != null) ParchmentButton(pick.first, { pick.second() }, primary = true)
          ParchmentButton("Farewell", vm::closeModal)
        }
      }
    }
  }
}

/** Session 60: the frame of a talk at the foot of the screen, as Pip's is: portrait, name, Act, what is said and the buttons. */
@Composable
private fun TalkFrame(vm: GameViewModel, kind: NpcKind, name: String, act: String, text: String, buttons: @Composable () -> Unit) {
  Box(
    Modifier.fillMaxSize().background(Color(0x99000000)).modalScrim(vm::closeModal).windowInsetsPadding(WindowInsets.safeDrawing).padding(10.dp),
    contentAlignment = Alignment.BottomCenter,
  ) {
    Row(
      Modifier.widthIn(max = 640.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).swallowTaps().background(Palette.Parchment)
        .border(3.dp, Palette.Ink, RoundedCornerShape(16.dp)).padding(12.dp),
      verticalAlignment = Alignment.Top,
    ) {
      NpcPortrait(kind, Modifier.size(92.dp))
      Spacer(Modifier.width(12.dp))
      Column(Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.Bottom) {
          Text(name, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 18.sp, color = Palette.Leather, maxLines = 1, softWrap = false)
          Spacer(Modifier.width(10.dp))
          Text(
            act, fontFamily = MedievalFont, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 14.sp, color = Palette.Ember,
            maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
          )
        }
        Spacer(Modifier.height(4.dp))
        Column(Modifier.heightIn(max = 150.dp).verticalScroll(rememberScrollState())) {
          Text(text, color = Palette.Ink, fontSize = 14.sp, lineHeight = 19.sp, fontFamily = MedievalFont)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { buttons() }
      }
    }
  }
}

/** Session 60: Juniper the Beacon-Keeper, Act III's quest giver (Quests X to XII), at the Hearth Outpost. */
@Composable
fun JuniperDialog(vm: GameViewModel) {
  @Suppress("UNUSED_VARIABLE") val v = vm.heroVersion
  val hero = (vm.engine ?: return).hero
  TalkFrame(vm, NpcKind.JUNIPER, "Juniper the Beacon-Keeper", Act3State.ACT_TITLE, hero.act3.juniperDialogue(hero.profile.name)) {
    when (hero.act3.ascent) {
      QuestStage.NOT_STARTED -> ParchmentButton("Accept: ${Act3State.ASCENT_TITLE}", vm::acceptAscent, primary = true)
      QuestStage.READY_TO_TURN_IN -> ParchmentButton("Turn in: ${Act3State.ASCENT_TITLE}", vm::turnInAscent, primary = true)
      QuestStage.ACTIVE -> Unit
      QuestStage.COMPLETE -> when (hero.act3.chime) { // Session 61: Quest XI
        QuestStage.NOT_STARTED -> ParchmentButton("Accept: ${Act3State.CHIME_TITLE}", vm::acceptChime, primary = true)
        QuestStage.READY_TO_TURN_IN -> ParchmentButton("Turn in: ${Act3State.CHIME_TITLE}", vm::turnInChime, primary = true)
        QuestStage.ACTIVE -> Unit
        // Session 79: Quest XIII comes between, unless the Crown's quest was taken before the Mews were built.
        QuestStage.COMPLETE -> if (hero.act3.mews == QuestStage.NOT_STARTED && hero.act3.crown != QuestStage.ACTIVE && hero.act3.crown != QuestStage.READY_TO_TURN_IN) {
          ParchmentButton("Accept: ${Act3State.MEWS_TITLE}", vm::acceptMews, primary = true)
        } else if (hero.act3.mews == QuestStage.READY_TO_TURN_IN) {
          ParchmentButton("Turn in: ${Act3State.MEWS_TITLE}", vm::turnInMews, primary = true)
        } else if (hero.act3.mews == QuestStage.COMPLETE || hero.act3.crown != QuestStage.NOT_STARTED) when (hero.act3.crown) { // Session 65: Quest XIV
          QuestStage.NOT_STARTED -> ParchmentButton("Accept: ${Act3State.CROWN_TITLE}", vm::acceptCrown, primary = true)
          QuestStage.READY_TO_TURN_IN -> ParchmentButton("Turn in: ${Act3State.CROWN_TITLE}", vm::turnInCrown, primary = true)
          else -> Unit
        }
      }
    }
    ParchmentButton("Farewell", vm::closeModal)
  }
}

/** Session 69: Astronomer Lyra, Act IV's quest giver, in the Starfall Sanctum's lee. */
@Composable
fun AstronomerDialog(vm: GameViewModel) {
  @Suppress("UNUSED_VARIABLE") val v = vm.heroVersion
  val hero = (vm.engine ?: return).hero
  TalkFrame(vm, NpcKind.ASTRONOMER, "Astronomer Lyra", Act4State.ACT_TITLE, hero.act4.lyraDialogue(hero.profile.name)) {
    when (hero.act4.fragments) {
      QuestStage.NOT_STARTED -> ParchmentButton("Accept: ${Act4State.FRAGMENTS_TITLE}", vm::acceptFragments, primary = true)
      QuestStage.READY_TO_TURN_IN -> ParchmentButton("Turn in: ${Act4State.FRAGMENTS_TITLE}", vm::turnInFragments, primary = true)
      QuestStage.ACTIVE -> Unit
      QuestStage.COMPLETE -> when (hero.act4.warden) { // Session 70: Quest XIV
        QuestStage.NOT_STARTED -> ParchmentButton("Accept: ${Act4State.WARDEN_TITLE}", vm::acceptWarden, primary = true)
        QuestStage.READY_TO_TURN_IN -> ParchmentButton("Turn in: ${Act4State.WARDEN_TITLE}", vm::turnInWarden, primary = true)
        QuestStage.ACTIVE -> Unit
        QuestStage.COMPLETE -> when (hero.act4.crown) { // Session 71: Quest XV
          QuestStage.NOT_STARTED -> ParchmentButton("Accept: ${Act4State.CROWN_TITLE}", vm::acceptHeavens, primary = true)
          QuestStage.READY_TO_TURN_IN -> ParchmentButton("Turn in: ${Act4State.CROWN_TITLE}", vm::turnInHeavens, primary = true)
          else -> Unit
        }
      }
    }
    ParchmentButton("Farewell", vm::closeModal)
  }
}

/** Session 60: the Sunstone Lift asks before it moves: nothing happens until the hero says yes. */
@Composable
fun SunLiftDialog(vm: GameViewModel) {
  @Suppress("UNUSED_VARIABLE") val v = vm.heroVersion
  val hero = (vm.engine ?: return).hero
  val early = hero.level < ActPacing.ACT_VI_APPROACH.first
  TalkFrame(
    vm, NpcKind.SUNSTONE_LIFT, "Sunstone Lift", Act3State.ACT_TITLE,
    "${Act3State.LIFT_PROMPT}\n\nYou can come back whenever you like: a lift and a waystone at the top lead home." + (if (early) " You are Lv ${hero.level}: the garrison up there will hit hard." else ""),
  ) {
    ParchmentButton("Ascend", vm::ascendLift, primary = true)
    ParchmentButton("Stay here", vm::closeModal)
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
  val keeper = remember { g.keeper(NpcKind.QUARTERMASTER) } // Session 95: each town's own
  var pick by remember { mutableStateOf<ShopPick?>(null) }
  var board by remember { mutableStateOf(false) }
  val wares: @Composable ColumnScope.(Boolean) -> Unit = { narrow ->
    SectionTitle("For Sale")
    Spacer(Modifier.height(4.dp))
    if (g.shopStock.isEmpty()) Text("Sold out! Rest at the fire to restock.", color = Palette.ParchmentDark, fontSize = 12.sp)
    if (narrow) {
      // Session 77: on an upright phone every ware is in view at once, its price under it; its name is in the details.
      BoxWithConstraints {
        val tile = ((maxWidth - 5.dp * (WARE_COLUMNS - 1)) / WARE_COLUMNS).coerceAtMost(60.dp)
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
          g.shopStock.chunked(WARE_COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
              row.forEach { item ->
                Column(Modifier.width(tile), horizontalAlignment = Alignment.CenterHorizontally) {
                  ItemTile(item, null, pick == ShopPick.Stock(item.id), tile, { pick = ShopPick.Stock(item.id) })
                  GlyphText(
                    "●${item.buyPrice}", color = if (hero.gold >= item.buyPrice) Palette.Gold else Palette.Bad, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Black,
                    maxLines = 1, softWrap = false,
                  )
                }
              }
            }
          }
        }
      }
    } else Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      g.shopStock.forEach { item ->
        StockRow(item, pick == ShopPick.Stock(item.id), affordable = hero.gold >= item.buyPrice) { pick = ShopPick.Stock(item.id) }
      }
    }
  }
  val bag: @Composable ColumnScope.(Boolean) -> Unit = { narrow ->
    SectionTitle("Your Bag ${hero.bag.size}/${HeroState.BAG_CAPACITY}")
    Spacer(Modifier.height(4.dp))
    BagGrid(hero.bag, (pick as? ShopPick.Bag)?.id, { pick = ShopPick.Bag(it.id) }, Modifier.fillMaxSize(), hero.lootFilter, hero.heroClass, flexible = narrow)
  }
  val detail: @Composable ColumnScope.(Boolean) -> Unit = { narrow ->
    val selected: Item? = when (val p = pick) {
      is ShopPick.Stock -> g.shopStock.firstOrNull { it.id == p.id }
      is ShopPick.Bag -> hero.bag.firstOrNull { it.id == p.id }
      null -> null
    }
    DetailColumn(selected?.id, Modifier.weight(1f)) {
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
          if (hero.bagFull) "Bag full" else "Buy ●${selected.buyPrice}", { if (vm.buy(selected) == true) pick = ShopPick.Bag(selected.id) },
          Modifier.fillMaxWidth(), primary = true, enabled = hero.gold >= selected.buyPrice && !hero.bagFull,
        )
      } else {
        val sell: @Composable (Modifier) -> Unit = { m ->
          ParchmentButton(
            "Sell ●${selected.sellPrice}",
            {
              // Auto-advance: select the next item to the right (or the nearest to the left) for quick bulk selling.
              val next = BagSelection.afterRemovingId(hero.bag, selected.id)
              vm.sell(selected)
              pick = next?.let { ShopPick.Bag(it) }
            },
            m, primary = true,
          )
        }
        val equip: @Composable (Modifier) -> Unit = { m -> EquipButton(selected, hero, { if (vm.equip(selected) == true) pick = null }, m) }
        // Session 77: side by side across an upright phone; else full width each, so a greyed "Requires Lv X" is never clipped.
        if (narrow) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { sell(Modifier.weight(1f)); equip(Modifier.weight(1f)) }
        else Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { sell(Modifier.fillMaxWidth()); equip(Modifier.fillMaxWidth()) }
      }
    }
  }
  ModalFrame(onDismiss = vm::closeModal) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
      val narrow = maxWidth < NARROW_MODAL
      val purse: @Composable () -> Unit = { GlyphText("● ${hero.gold}", color = Palette.Gold, fontWeight = FontWeight.Black, fontSize = if (narrow) 13.sp else 17.sp, maxLines = 1, softWrap = false) }
      Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
          NpcPortrait(NpcKind.QUARTERMASTER, Modifier.size(40.dp))
          Spacer(Modifier.width(8.dp))
          Column(Modifier.weight(1f)) {
            Text(
              keeper.keeperName.let { if (narrow) it.substringAfterLast(' ') else it }, color = Palette.Parchment, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 17.sp,
              lineHeight = 19.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
            )
            if (narrow) purse() else Text(
              "\"Fine gear for fine critters, ${hero.profile.name}. Coin first, mind!\"", color = Palette.ParchmentDark, fontSize = 11.sp,
              lineHeight = 13.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
            )
          }
          ParchmentButton(if (board) "◂ Wares" else boardLabel(hero, QuestGiver.QUARTERMASTER, "Bounties").let { if (narrow) it.replace(" new", "") else it }, { board = !board })
          Spacer(Modifier.width(if (narrow) 6.dp else 10.dp))
          if (!narrow) { purse(); Spacer(Modifier.width(10.dp)) }
          CloseButton(vm::closeModal)
        }
        Spacer(Modifier.height(6.dp))
        if (board) {
          SectionBox(Modifier.fillMaxWidth().weight(1f)) {
            SectionTitle("Watch Bounty Board")
            Spacer(Modifier.height(4.dp))
            QuestBoardList(vm, hero, QuestGiver.QUARTERMASTER, light = false)
          }
        } else if (narrow) {
          // Session 77: wares, bag and details one above another; the bag is as tall as four rows of full-width tiles, if the rest can spare it.
          BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val bagHeight = minOf((maxWidth - 16.dp + 5.dp) / BAG_COLUMNS * 4 + 38.dp, maxHeight * 0.37f)
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              SectionBox(Modifier.fillMaxWidth()) { wares(true) }
              SectionBox(Modifier.fillMaxWidth().height(bagHeight)) { bag(true) }
              SectionBox(Modifier.fillMaxWidth().weight(1f)) { detail(true) }
            }
          }
        } else {
          Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionBox(Modifier.width(250.dp).fillMaxHeight()) { wares(false) }
            SectionBox(Modifier.weight(1f).fillMaxHeight()) { bag(false) }
            SectionBox(Modifier.width(250.dp).fillMaxHeight()) { detail(false) }
          }
        }
      }
    }
  }
}

/** A ware for each worn slot, so one row holds them all. */
private const val WARE_COLUMNS = 7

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
    GlyphText(
      "●${item.buyPrice}", color = if (affordable) Palette.Gold else Palette.Bad, fontSize = 12.sp, fontWeight = FontWeight.Black,
      maxLines = 1, softWrap = false,
    )
  }
}

/** Header row shared by the trade-style dialogs: portrait, name and a quote, the purse, and close. Session 77: when [narrow], the purse takes the quote's line. */
@Composable
internal fun DialogHeader(kind: NpcKind, title: String, quote: String, hero: HeroState, onClose: () -> Unit, purse: Boolean = true, narrow: Boolean = false) {
  Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    NpcPortrait(kind, Modifier.size(40.dp))
    Spacer(Modifier.width(8.dp))
    Column(Modifier.weight(1f)) {
      Text(
        title, color = Palette.Parchment, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 17.sp,
        lineHeight = 19.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
      )
      if (purse && narrow) PurseText(hero.gold, hero.forgeShards, 13)
      else Text(
        quote, color = Palette.ParchmentDark, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1, softWrap = false,
        overflow = TextOverflow.Ellipsis,
      )
    }
    if (purse && !narrow) PurseText(hero.gold, hero.forgeShards, 16)
    Spacer(Modifier.width(10.dp))
    CloseButton(onClose)
  }
}

/** Session 11: Garrick's forge tabs (Session 20: the Crown tab became a quest turn-in card above them). */
enum class ForgeTab(val icon: String, val label: String) {
  ANVIL("🔨", "Anvil"),
  ORBS("✦", "Orbs"),
  /** Session 54: Crown-Runes, reforged. */
  RUNES("◉", "Runes"),
  QUESTS("📜", "Quests"),
}

/**
 * Session 11: Garrick's tabs as a balanced 2 × 2 grid of equal pills, each with its icon and label, so
 * none is squeezed into an unlabelled sliver (one row of four left "👑" and "📜" a few dp wide on phones).
 * [jobsAlert] adds a "!" to Quests while Garrick has a job to offer or take back. Session 77: on an upright phone they are one full-width row ([columns] 4).
 */
@Composable
fun ForgeTabs(tab: ForgeTab, jobsAlert: Boolean, columns: Int = 2, onPick: (ForgeTab) -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    ForgeTab.entries.chunked(columns).forEach { pair ->
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        pair.forEach { t ->
          val label = "${t.icon} ${t.label}" + if (t == ForgeTab.QUESTS && jobsAlert) " !" else ""
          TabChip(label, tab == t, horizontalPadding = 4.dp, fontSize = 12.sp, modifier = Modifier.weight(1f)) { onPick(t) }
        }
      }
    }
  }
}

/**
 * Master Forge-Badger Garrick's forge, in two tabs. The Anvil: pick any worn or bagged item, then
 * Temper, Imbue or Reforge it for gold + Forge Shards, or Salvage a bagged item into shards. The
 * Orb Bench: slot an item and slam Woodland Crafting Orbs into it one at a time, or trade shards
 * for orbs.
 */
@Composable
fun BlacksmithDialog(vm: GameViewModel) {
  @Suppress("UNUSED_VARIABLE") val v = vm.heroVersion
  val g = vm.engine ?: return
  val hero = g.hero
  val keeper = remember { g.keeper(NpcKind.BLACKSMITH) } // Session 95: each town's own
  val atBench = remember { vm.forgeAtBench } // Session 107: a town hint led here
  var selectedId by remember { mutableStateOf(if (atBench) com.example.froddom.domain.TownHint.whitePiece(hero)?.id else null) }
  // Session 11: one tab state; a new hero's first visit opens on Garrick's job board (First Strike on the Anvil).
  var tab by remember {
    val first = QuestBoard.state(hero, SideQuest.FIRST_STRIKE).stage
    mutableStateOf(if (atBench) ForgeTab.ORBS else if (first == QuestStage.NOT_STARTED || first == QuestStage.READY_TO_TURN_IN) ForgeTab.QUESTS else ForgeTab.ANVIL)
  }
  val bench = tab == ForgeTab.ORBS
  var material by remember { mutableStateOf<Material?>(null) }
  // Session 20: after the Crown turn-in the card stays up for the rest of the visit, celebrating.
  var crownJustReforged by remember { mutableStateOf(false) }
  val jobsTab = tab == ForgeTab.QUESTS
  val selected = selectedId?.let { hero.findItem(it) }
  val worn = selected != null && hero.bag.none { it.id == selected.id }
  // Session 77: the three panels, side by side, or on an upright phone one above another.
  val gear: @Composable ColumnScope.(Boolean) -> Unit = { narrow ->
    SectionTitle("Worn")
    Spacer(Modifier.height(3.dp))
    AdaptiveItemGrid(
      slots = Slot.GEAR.size, columns = Slot.GEAR.size, itemAt = { hero.equipment[Slot.GEAR[it]] },
      isSelected = { hero.equipment[Slot.GEAR[it]]?.id == selectedId },
      onPick = { selectedId = hero.equipment[Slot.GEAR[it]]?.id },
      slotAt = { Slot.GEAR[it] }, modifier = Modifier.fillMaxWidth().weight(1f),
    )
    Spacer(Modifier.height(4.dp))
    SectionTitle("Bag ${hero.bag.size}/${HeroState.BAG_CAPACITY}")
    Spacer(Modifier.height(3.dp))
    BagGrid(hero.bag, selectedId, { selectedId = it.id }, Modifier.fillMaxWidth().weight(if (narrow) 3.4f else 4f), hero.lootFilter, hero.heroClass, flexible = narrow)
  }
  val detail: @Composable ColumnScope.() -> Unit = {
    DetailColumn(selected?.id, Modifier.weight(1f)) {
      if (selected == null && bench) {
        SectionTitle("The Orb Bench")
        Spacer(Modifier.height(4.dp))
        MaterialGrid(hero, material, { material = if (material == it) null else it }) // above the advice, so both rows are in view on the smallest phones
        Spacer(Modifier.height(6.dp))
        material?.let { MaterialDetail(it, hero) } ?: Text(
          "Slot an item, then slam orbs into it one at a time. Hunt high item-level Normal bases (Tier 3 from iLvl 11): " +
            "Transmute → Alter until it's good → Regal → Exalt. Chaos rerolls a Rare from scratch; a Moonstone " +
            "rerolls every value within the [min–max] beside it, and an Orb of Unmaking strikes out one affix at random.",
          color = Palette.ParchmentDark, fontSize = 12.sp, lineHeight = 16.sp,
        )
      } else if (selected == null && tab == ForgeTab.RUNES) {
        SectionTitle("The Crown-Runes")
        Text(
          "Jewels from the shattered crown, for the three Jewel Sockets on your Passive Web. Rift Guardians, Krag and Matriarch Vespera " +
            "leave them behind, though seldom. No smith can make one. Slot a rune to work it with your orbs, or to salvage it.",
          color = Palette.ParchmentDark, fontSize = 12.sp, lineHeight = 16.sp,
        )
      } else if (selected == null) {
        SectionTitle("The Anvil")
        GlyphText(
          "Pick a piece of gear. Salvage spare items for Forge Shards (◆), then Temper your best pieces: up to " +
            "+${Blacksmith.BASE_TEMPER_CAP} ranks (+${Blacksmith.MAX_TEMPER} on iLvl ${Blacksmith.HIGH_TEMPER_LEVEL}+ gear), +${Blacksmith.TEMPER_PCT_PER_RANK}% to every stat per rank. " +
            "New affixes come only from the Orb Bench.",
          color = Palette.ParchmentDark, fontSize = 12.sp, lineHeight = 16.sp,
        )
      } else {
        ItemDetail(selected, hero, equipped = worn)
      }
    }
  }
  val tabs: @Composable (Int) -> Unit = { columns -> ForgeTabs(tab, jobsAlert = QuestBoard.needsAttention(hero, QuestGiver.BLACKSMITH), columns = columns) { tab = it } }
  val work: @Composable ColumnScope.() -> Unit = work@{
    if (jobsTab) {
      QuestBoardList(vm, hero, QuestGiver.BLACKSMITH, light = false, modifier = Modifier.weight(1f))
      return@work
    }
    // Session 8: every orb slam and Temper spends the item's Forging Potential.
    if (selected != null && !selected.isMap) {
      ForgingPotentialMeter(selected)
      Spacer(Modifier.height(4.dp))
    }
    if (tab == ForgeTab.RUNES) {
      RuneBench(vm, hero, selected) { selectedId = it }
      return@work
    }
    if (bench) {
      DetailColumn(tab, Modifier.weight(1f), spacing = 4.dp) {
        CraftOrb.entries.forEach { orb ->
          OrbCard(orb, selected, hero, onUse = { if (selected != null) vm.craftOrb(selected, orb) }, onBuy = { vm.buyOrb(orb) })
        }
        // Session 20: trade spare low orbs up, so a pile of Alterations is never wasted.
        Spacer(Modifier.height(2.dp))
        SectionTitle("Orb Exchange")
        OrbExchange.entries.forEach { trade -> OrbExchangeCard(trade, hero) { vm.exchangeOrbs(trade) } }
      }
      return@work
    }
    DetailColumn(tab, Modifier.weight(1f), spacing = 5.dp) {
      ForgeAction.entries.forEach { action ->
        ForgeActionCard(action, selected, hero) { if (selected != null) vm.forge(selected, action) }
      }
    }
    Spacer(Modifier.height(5.dp))
    if (selected != null && !worn) {
      ParchmentButton(
        "Salvage for ◆${Blacksmith.salvageValue(selected)}",
        {
          // Auto-advance to the next bagged item so a run of junk can be salvaged tap-tap-tap.
          val next = BagSelection.afterRemovingId(hero.bag, selected.id)
          vm.salvage(selected)
          selectedId = next
        },
        Modifier.fillMaxWidth(),
      )
    } else {
      ParchmentButton(if (worn) "Unequip to salvage" else "Salvage", {}, Modifier.fillMaxWidth(), enabled = false)
    }
  }
  ModalFrame(onDismiss = vm::closeModal) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
      val narrow = maxWidth < NARROW_MODAL
      // Session 9: compact phones (< 700 dp of dialog) slim the detail and bench panels so the 6-wide bag and
      // the 7 worn slots keep every column, and the bench tabs fall back to their icons.
      val compact = maxWidth < 700.dp
      Column(Modifier.fillMaxSize()) {
        DialogHeader(
          NpcKind.BLACKSMITH, keeper.keeperName.let { if (narrow) it.substringAfterLast(' ') + "'s Forge" else it }, "\"Bring me shards and coin, ${hero.profile.name}, and I'll make that gear sing.\"",
          hero, vm::closeModal, narrow = narrow,
        )
        Spacer(Modifier.height(6.dp))
        if (Chronicle.canReforge(hero) || crownJustReforged) {
          CrownTurnInCard(hero, reforged = crownJustReforged, narrow = narrow) {
            vm.reforgeCrown()
            if (vm.engine?.hero?.story?.crownReforged == true) crownJustReforged = true
          }
          Spacer(Modifier.height(6.dp))
        }
        if (narrow) {
          tabs(ForgeTab.entries.size)
          Spacer(Modifier.height(6.dp))
          Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Garrick's jobs need no item: the whole height is theirs.
            if (!jobsTab) {
              SectionBox(Modifier.fillMaxWidth().weight(1.05f)) { gear(true) }
              SectionBox(Modifier.fillMaxWidth().weight(0.85f)) { detail() }
            }
            SectionBox(Modifier.fillMaxWidth().weight(1.1f)) { work() }
          }
        } else {
          Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionBox(Modifier.weight(1f).fillMaxHeight()) { gear(false) }
            SectionBox(Modifier.width(if (compact) 172.dp else 210.dp).fillMaxHeight()) { detail() }
            SectionBox(Modifier.width(if (compact) 214.dp else 250.dp).fillMaxHeight()) {
              tabs(2)
              Spacer(Modifier.height(5.dp))
              work()
            }
          }
        }
      }
    }
  }
}

/** Session 54: Garrick's Runes tab: work a slotted Crown-Rune with orbs, or break it down for shards. Session 55: runes are never made here, only found. */
@Composable
private fun ColumnScope.RuneBench(vm: GameViewModel, hero: HeroState, selected: Item?, onSelect: (Long?) -> Unit) {
  val rune = selected?.takeIf { it.rune != null }
  DetailColumn(ForgeTab.RUNES, Modifier.weight(1f), spacing = 5.dp) {
    // The four colours there are to find.
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      CrownRune.entries.forEach { RuneIcon(it, Modifier.weight(1f).height(36.dp)) }
    }
    if (rune == null) {
      Text(
        "Rare drop from Rift Guardians & ${com.example.froddom.domain.Act2State.ACT_NUMERAL}+ bosses. Slot one to work it with your orbs, or to salvage it.", color = Palette.Parchment, fontSize = 11.sp,
        lineHeight = 14.sp, fontWeight = FontWeight.Bold,
      )
    }
    // Orbs work a rune as they do gear. (A rune is never Normal, so Transmutation has no use here.)
    CraftOrb.entries.filter { it != CraftOrb.TRANSMUTATION && it != CraftOrb.STARFALL }.forEach { orb ->
      OrbCard(orb, rune, hero, onUse = { if (rune != null) vm.craftOrb(rune, orb) }, onBuy = { vm.buyOrb(orb) }, empty = "Slot a Crown-Rune first.")
    }
  }
  Spacer(Modifier.height(5.dp))
  ParchmentButton(
    if (rune != null) "Salvage for ◆${Blacksmith.salvageValue(rune)}" else "Salvage",
    {
      if (rune != null) {
        val next = BagSelection.afterRemovingId(hero.bag.filter { it.rune != null }, rune.id)
        vm.salvage(rune)
        onSelect(next)
      }
    },
    Modifier.fillMaxWidth(), enabled = rune != null,
  )
}

@Composable
private fun ForgeActionCard(action: ForgeAction, item: Item?, hero: HeroState, onForge: () -> Unit) {
  val shape = RoundedCornerShape(9.dp)
  val blocker = if (item == null) "Pick an item first." else Blacksmith.blocker(action, item, hero)
  val restricted = item != null && Blacksmith.restriction(action, item) != null
  val cost = item?.let { Blacksmith.cost(action, it) }
  val detail = when {
    blocker != null -> blocker
    else -> "+${item!!.temper} → +${item.temper + 1}: every stat +${Blacksmith.TEMPER_PCT_PER_RANK}% " +
      "(total +${(item.temper + 1) * Blacksmith.TEMPER_PCT_PER_RANK}%)."
  }
  Column(
    Modifier.fillMaxWidth().clip(shape).background(Color(0xFF3A2814)).border(1.5.dp, if (blocker == null) Palette.Ember else Color(0xFF6B5A40), shape)
      .padding(horizontal = 7.dp, vertical = 5.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        "${action.icon} ${action.displayName}", color = if (restricted) Palette.ParchmentDark else Palette.Gold, fontFamily = MedievalFont,
        fontWeight = FontWeight.Black, fontSize = 14.sp, lineHeight = 16.sp, maxLines = 1, softWrap = false, modifier = Modifier.weight(1f),
      )
      if (cost != null && !restricted) {
        GlyphText(
          "●${cost.gold}", color = if (hero.gold >= cost.gold) Palette.Gold else Palette.Bad, fontSize = 12.sp, fontWeight = FontWeight.Black,
          maxLines = 1, softWrap = false,
        )
        Spacer(Modifier.width(5.dp))
        GlyphText(
          "◆${cost.shards}", color = if (hero.forgeShards >= cost.shards) ShardColor else Palette.Bad, fontSize = 12.sp,
          fontWeight = FontWeight.Black, maxLines = 1, softWrap = false,
        )
      }
    }
    if (item != null && action == ForgeAction.TEMPER) {
      // Temper rank pips: filled for each rank already hammered in, out of the cap.
      Row(verticalAlignment = Alignment.CenterVertically) {
        val cap = Blacksmith.maxTemper(item)
        repeat(cap) { i ->
          GlyphText(
            if (i < item.temper) "★" else "☆", color = if (i < item.temper) Palette.Ember else Palette.ParchmentDark, fontSize = 15.sp,
            lineHeight = 17.sp, maxLines = 1, softWrap = false,
          )
        }
        Spacer(Modifier.width(6.dp))
        Text(
          if (item.temper >= cap) "Max temper" else "Rank ${item.temper}/$cap",
          color = if (item.temper >= cap) Palette.Gold else Palette.Parchment, fontSize = 11.sp, fontWeight = FontWeight.Bold,
          maxLines = 1, softWrap = false,
        )
      }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        detail, color = if (blocker == null) Palette.Parchment else Palette.ParchmentDark, fontSize = 10.sp, lineHeight = 12.sp,
        maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
      )
      Spacer(Modifier.width(4.dp))
      ParchmentButton(action.displayName, onForge, primary = true, enabled = blocker == null)
    }
  }
}

/** One orb on the bench: icon, name and count; what it does (or why it can't); Use and Buy buttons. */
@Composable
private fun OrbCard(orb: CraftOrb, item: Item?, hero: HeroState, onUse: () -> Unit, onBuy: () -> Unit, empty: String = "Slot an item first.") {
  val shape = RoundedCornerShape(9.dp)
  val blocker = if (item == null) empty else OrbCrafting.blocker(orb, item, hero)
  val color = Color(orb.color)
  var armed by remember(item) { mutableStateOf(false) } // Session 98: a seal is for good, so a Starfall asks first
  val asks = orb == CraftOrb.STARFALL
  Column(
    Modifier.fillMaxWidth().clip(shape).background(Color(0xFF3A2814)).border(1.5.dp, if (blocker == null) color else Color(0xFF6B5A40), shape)
      .padding(horizontal = 7.dp, vertical = 4.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        "${orb.icon} ${orb.displayName}", color = color, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 13.sp,
        lineHeight = 15.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
      )
      Text("×${hero.orbs[orb]}", color = Palette.Parchment, fontWeight = FontWeight.Black, fontSize = 13.sp, maxLines = 1, softWrap = false)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        blocker ?: if (item?.isMap == true) RiftCrests.orbEffect(orb) else orb.description, color = if (blocker == null) Palette.Parchment else Palette.ParchmentDark, fontSize = 10.sp,
        lineHeight = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
      )
      Spacer(Modifier.width(4.dp))
      SmallButton(if (asks && armed) "Sure?" else "Use", { if (asks && !armed) armed = true else { armed = false; onUse() } }, enabled = blocker == null, primary = true)
      if (orb.forSale) {
        Spacer(Modifier.width(4.dp))
        SmallButton("◆${orb.shardPrice}", onBuy, enabled = hero.forgeShards >= orb.shardPrice)
      }
    }
  }
}

@Composable
private fun SmallButton(text: String, onClick: () -> Unit, enabled: Boolean, primary: Boolean = false) {
  val shape = RoundedCornerShape(8.dp)
  val bg = when {
    !enabled -> Color(0xFF6E624A)
    primary -> Palette.Ember
    else -> Palette.ParchmentDark
  }
  Box(
    Modifier.clip(shape).background(bg).border(1.5.dp, Palette.Ink, shape).clickable(enabled = enabled, onClick = onClick)
      .padding(horizontal = 8.dp, vertical = 5.dp),
    contentAlignment = Alignment.Center,
  ) {
    GlyphText(
      text, color = Palette.Ink.copy(alpha = if (enabled) 1f else 0.55f), fontWeight = FontWeight.Black, fontSize = 12.sp, lineHeight = 14.sp,
      maxLines = 1, softWrap = false,
    )
  }
}

/**
 * Session 13: the Rift Stone: pick a tier (1 to the highest unlocked), preview the rolled biome and modifiers,
 * reroll them, and open the Rift plain or Empowered (◆ shards for one more modifier and better Relic / orb drops).
 */
@Composable
fun RiftDialog(vm: GameViewModel) {
  @Suppress("UNUSED_VARIABLE") val v = vm.heroVersion
  val g = vm.engine ?: return
  val hero = g.hero
  val maxTier = Rifts.freeTier(hero)
  val plan = g.riftPlan ?: return // rolled by the engine when the Rift Stone is touched
  val violet = Color(0xFFC77DFF)
  BoxWithConstraints(
    Modifier.fillMaxSize().background(Color(0x99000000))
      .modalScrim(vm::closeModal)
      .windowInsetsPadding(WindowInsets.safeDrawing).padding(10.dp),
    contentAlignment = Alignment.Center,
  ) {
    // Session 15: the Rift Ledger sits in its own column beside the offer on landscape phones, below it otherwise.
    val wide = maxWidth >= 600.dp
    val compact = maxWidth < 760.dp
    Column(
      Modifier.widthIn(max = if (wide) 840.dp else 560.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).swallowTaps().background(Color(0xFF1E1A2A))
        .border(3.dp, violet, RoundedCornerShape(16.dp)).padding(12.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
          Text(
            "Shattered Crown Rifts", color = Color(0xFFE6C8FF), fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 19.sp,
            lineHeight = 21.sp, maxLines = 1, softWrap = false,
          )
          Text(
            if (Rifts.pastGate(hero)) Rifts.pastGateHint
            else "Fill the Rift's bar to call its Guardian, and slay it.", color = Color(0xFFCFC0E0),
            fontSize = 11.sp, lineHeight = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, // Session 98: two on an upright phone
          )
        }
        Spacer(Modifier.width(8.dp))
        GuideButton(vm)
        Spacer(Modifier.width(6.dp))
        CloseButton(vm::closeModal)
      }
      Spacer(Modifier.height(6.dp))
      LedgerMasteryBanner(hero, short = !wide)
      // Session 55: past the gate the header says it all, and the altar needs the room.
      if (!Rifts.pastGate(hero)) {
        Spacer(Modifier.height(4.dp))
        RiftUnlockBanner(hero)
      }
      Spacer(Modifier.height(6.dp))
      if (wide) {
        Row(Modifier.weight(1f, fill = false)) {
          // Session 55: the Open buttons stay in sight below a long Crest.
          Column(Modifier.weight(1f)) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) { RiftOffer(vm, hero, plan, maxTier, violet, compact) }
            RiftOpenRow(vm, hero, plan, compact)
          }
          Spacer(Modifier.width(10.dp))
          Column(
            Modifier.width(if (compact) 280.dp else 300.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF262034)).padding(8.dp),
          ) {
            RiftLedgerHeader(maxTier)
            val listState = androidx.compose.foundation.lazy.rememberLazyListState(initialFirstVisibleItemIndex = (plan.tier - 3).coerceAtLeast(0))
            androidx.compose.foundation.lazy.LazyColumn(Modifier.weight(1f, fill = false), state = listState) {
              items(maxTier, key = { it + 1 }) { i -> RiftLedgerRow(vm, hero, i + 1, i + 1 == plan.tier) }
              if (Rifts.pastGate(hero)) RiftCrests.TIERS.let { t -> items(t.count(), key = { t.first + it }) { i -> RiftLedgerRow(vm, hero, t.first + i, t.first + i == plan.tier) } }
              val locked = Rifts.lockedTiers(hero).toList()
              items(locked.size, key = { locked[it] }) { i -> RiftLockedRow(locked[i]) }
            }
          }
        }
      } else {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
          RiftOffer(vm, hero, plan, maxTier, violet, compact)
          RiftOpenRow(vm, hero, plan, compact)
          Spacer(Modifier.height(8.dp))
          Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF262034)).padding(8.dp)) {
            RiftLedgerHeader(maxTier)
            for (t in 1..maxTier) RiftLedgerRow(vm, hero, t, t == plan.tier)
            if (Rifts.pastGate(hero)) for (t in RiftCrests.TIERS) RiftLedgerRow(vm, hero, t, t == plan.tier)
            for (t in Rifts.lockedTiers(hero)) RiftLockedRow(t)
          }
        }
      }
    }
  }
}

/** Session 15: the persistent Rift Mastery Bonus, at the top of the Rift Stone screen. */
@Composable
private fun LedgerMasteryBanner(hero: HeroState, short: Boolean) {
  val done = hero.rift.ledgerComplete.size
  val pct = Rifts.masteryBonusPct(hero)
  Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF33284A))
      .border(1.dp, Palette.Gold.copy(alpha = 0.6f), RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 5.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    GlyphText("✦", color = Palette.Gold, fontSize = 15.sp, maxLines = 1, softWrap = false)
    Spacer(Modifier.width(6.dp))
    Text(
      if (short) "Mastery: +$pct% Loot & Shards" else "Rift Mastery Bonus: +$pct% Rift Loot & Shard Quantity", color = Palette.Gold, fontFamily = MedievalFont,
      fontWeight = FontWeight.Black, fontSize = 13.sp, lineHeight = 15.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    Spacer(Modifier.width(6.dp))
    Text(
      if (short) "$done × ${Rifts.MASTERY_BONUS_PER_TIER}%" else "$done tier${if (done == 1) "" else "s"} complete · +${Rifts.MASTERY_BONUS_PER_TIER}% each", color = Color(0xFFCFC0E0),
      fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, softWrap = false,
    )
  }
}

/** The tier stepper, the rolled biome and modifiers, and the Open buttons. */
@Composable
private fun RiftOffer(vm: GameViewModel, hero: HeroState, plan: com.example.froddom.domain.RiftPlan, maxTier: Int, violet: Color, compact: Boolean) {
  val crest = if (plan.crest == null) null else hero.bag.firstOrNull { it.id == plan.crestId }
  Row(verticalAlignment = Alignment.CenterVertically) {
    ParchmentButton("−", { vm.planRift(plan.tier - 1) }, enabled = plan.tier > 1)
    Spacer(Modifier.width(8.dp))
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
      Text(
        "Rift Tier ${plan.tier}" + (if (crest != null) " · ${crest.rarity.displayName} Crest" else ""), color = if (crest != null) Color(crest.rarity.color) else Palette.Gold, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 18.sp,
        lineHeight = 20.sp, maxLines = 1, softWrap = false,
      )
      Text(
        (if (crest != null) "Used up on opening" else "Highest free: T$maxTier") + " · Monsters Lv ${plan.monsterLevel} · Max iLvl ${plan.itemLevel}", color = Color(0xFFCFC0E0),
        fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
      )
    }
    Spacer(Modifier.width(8.dp))
    ParchmentButton("+", { vm.planRift(plan.tier + 1) }, enabled = plan.tier < maxTier)
  }
  Spacer(Modifier.height(6.dp))
  if (Rifts.pastGate(hero)) {
    CrestShelf(hero, plan.crestId.takeIf { crest != null }, onPick = vm::insertCrest)
    CombineRow(MapSynthesis.CREST_TIERS.mapNotNull { t -> MapSynthesis.crests(hero, t)?.let { t to it } }, { "Combine ${MapSynthesis.COST}× T$it → 1× T${it + 1} Crest" }, Color(0xFFB0523A)) { vm.combineCrests(it) }
    Spacer(Modifier.height(6.dp))
  }
  Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF2A2238)).padding(horizontal = 10.dp, vertical = 6.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        plan.biome.displayName, color = violet, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 15.sp,
        lineHeight = 17.sp, maxLines = 1, softWrap = false, modifier = Modifier.weight(1f),
      )
      plan.crest?.fate?.let { SealedTag(it) }
    }
    Text(
      plan.biome.flavor, color = Color(0xFFCFC0E0), fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, softWrap = false,
      overflow = TextOverflow.Ellipsis,
    )
    Spacer(Modifier.height(4.dp))
    if (crest != null) CrestModifiers(plan.modifiers, plan.juice, power = plan.power)
    else plan.modifiers.forEach { m ->
      GlyphText(
        "◆ ${m.label}", color = Palette.Parchment, fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1,
        softWrap = false, overflow = TextOverflow.Ellipsis,
      )
    }
    GlyphText(
      "Empower (◆${Rifts.EMPOWER_COST}): +1 modifier, better Relic & orb odds, ticks both Ledger boxes.", color = Color(0xFFB8A8D0),
      fontSize = 10.sp, lineHeight = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
    )
    // Session 50: say so before a hero who has outgrown the tier goes in for the XP.
    val kept = Progression.levelGapXp(plan.monsterLevel, hero.level)
    if (kept < 1f) Text(
      "You have outgrown this tier (Lv ${plan.monsterLevel}): ${((1f - kept) * 100).roundToInt()}% less XP.", color = Color(0xFFFFB38A), fontSize = 10.sp,
      lineHeight = 12.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
    )
  }
  if (crest != null) {
    Spacer(Modifier.height(6.dp))
    CrestOrbs(crest, hero) { vm.craftOrb(crest, it) }
  }
}

/** Reroll (or take the Crest out) and the two ways to open the Rift. */
@Composable
private fun RiftOpenRow(vm: GameViewModel, hero: HeroState, plan: com.example.froddom.domain.RiftPlan, compact: Boolean) {
  val crest = if (plan.crest == null) null else hero.bag.firstOrNull { it.id == plan.crestId }
  Spacer(Modifier.height(8.dp))
  fun blocked(empower: Boolean) = (if (crest != null) Rifts.crestBlocker(hero, crest, empower) else Rifts.blocker(hero, plan.tier, empower)) != null
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    if (crest == null) ParchmentButton("Reroll", { vm.planRift(plan.tier) }) else ParchmentButton("Take Out", { vm.planRift(Rifts.defaultTier(hero)) })
    ParchmentButton("Open Rift", { vm.openRift(false) }, Modifier.spot("openRift"), primary = true, enabled = !blocked(false))
    ParchmentButton(
      if (compact) "Empower ◆${Rifts.EMPOWER_COST}" else "Empower ◆${Rifts.EMPOWER_COST} & Open", { vm.openRift(true) }, primary = true,
      enabled = !blocked(true),
    )
  }
}

@Composable
private fun RiftLedgerHeader(maxTier: Int) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Text(
      "Rift Ledger", color = Color(0xFFE6C8FF), fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 15.sp,
      lineHeight = 17.sp, maxLines = 1, softWrap = false, modifier = Modifier.weight(1f),
    )
    Text("$maxTier free · tap to pick", color = Color(0xFFB8A8D0), fontSize = 10.sp, maxLines = 1, softWrap = false)
  }
  Spacer(Modifier.height(4.dp))
}

/** One Ledger tier: its number and level, and the Standard / Empowered clear boxes. Tapping it picks the tier. */
@Composable
private fun RiftLedgerRow(vm: GameViewModel, hero: HeroState, tier: Int, selected: Boolean) {
  val std = tier in hero.rift.standardClears
  val emp = tier in hero.rift.empoweredClears
  val both = std && emp
  // Session 55: a Crest's tier is picked by setting the hero's best-worked Crest of it.
  val crests = if (tier > Rifts.GATE_TIER) hero.bag.filter { it.crest?.tier == tier } else null
  Row(
    Modifier.fillMaxWidth().padding(vertical = 1.dp).clip(RoundedCornerShape(8.dp))
      .background(if (selected) Color(0xFF4A3A66) else Color(0xFF2E2640))
      .then(if (selected) Modifier.border(1.dp, Palette.Gold, RoundedCornerShape(8.dp)) else Modifier)
      .clickable(enabled = crests == null || crests.isNotEmpty()) { if (crests == null) vm.planRift(tier) else vm.insertCrest(crests.maxBy { it.crest!!.mods.size }) }.padding(horizontal = 8.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      "T$tier", color = if (both) Palette.Gold else Palette.Parchment, fontFamily = MedievalFont, fontWeight = FontWeight.Black,
      fontSize = 14.sp, maxLines = 1, softWrap = false, modifier = Modifier.width(38.dp),
    )
    if (crests == null) {
      Text(
        "Lv ${Rifts.monsterLevel(tier)}", color = Color(0xFFB8A8D0), fontSize = 10.sp, maxLines = 1, softWrap = false,
        modifier = Modifier.width(36.dp),
      )
    } else {
      CrestIcon(tier, Modifier.size(16.dp))
      Text("×${crests.size}", color = if (crests.isEmpty()) Color(0xFF8A7AA0) else Palette.Parchment, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
    }
    Spacer(Modifier.weight(1f))
    LedgerTick(std, "Standard", Color(0xFF8FD46A))
    Spacer(Modifier.width(8.dp))
    LedgerTick(emp, "Empowered", Color(0xFFC77DFF))
  }
}

/** A tick box: [ticked] fills it with [color] and a check mark. */
@Composable
private fun LedgerTick(ticked: Boolean, label: String, color: Color) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Box(
      Modifier.size(16.dp).clip(RoundedCornerShape(3.dp)).background(if (ticked) color else Color(0xFF1A1624))
        .border(1.5.dp, if (ticked) color else Color(0xFF6A5A80), RoundedCornerShape(3.dp)),
      contentAlignment = Alignment.Center,
    ) {
      if (ticked) GlyphText("✓", color = Color(0xFF1A1208), fontSize = 12.sp, lineHeight = 12.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
    }
    Spacer(Modifier.width(4.dp))
    Text(label, color = if (ticked) color else Color(0xFF9A8AB0), fontSize = 10.sp, maxLines = 1, softWrap = false)
  }
}

/** Session 50: a sealed tier under the open ones: a lock, what waits there, and what opens it. */
@Composable
private fun RiftLockedRow(tier: Int) {
  val dim = Color(0xFF8A7AA0)
  Row(
    Modifier.fillMaxWidth().padding(vertical = 1.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF221C30)).padding(horizontal = 8.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text("T$tier", color = dim, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 14.sp, maxLines = 1, softWrap = false, modifier = Modifier.width(38.dp))
    Text(
      "Lv ${Rifts.monsterLevel(tier)} · iLvl ${Rifts.itemLevel(tier, LootGenerator.STARFALL_ITEM_LEVEL)}", color = dim, fontSize = 10.sp, lineHeight = 12.sp,
      maxLines = 1, softWrap = false,
    )
    Spacer(Modifier.weight(1f))
    GlyphIcon(Glyph.LOCK, Palette.Gold.copy(alpha = 0.8f), 13.dp)
    Spacer(Modifier.width(4.dp))
    Text(Rifts.lockReason(tier), color = Color(0xFFB8A8D0), fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, softWrap = false)
  }
}

/** Session 50: how the next Rift Tiers and better loot are unlocked ([Rifts.unlockHint]). */
@Composable
private fun RiftUnlockBanner(hero: HeroState) {
  Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF2A2238)).padding(horizontal = 10.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    GlyphIcon(Glyph.LOCK, Palette.Gold, 13.dp)
    Spacer(Modifier.width(6.dp))
    Text(
      Rifts.unlockHint(hero), color = Color(0xFFE6C8FF), fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 13.sp,
      maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
    )
  }
}

/** The Ancient Waystone menu: every waystone (town + region entrances), with Travel for attuned ones and where you stand marked. */
@Composable
fun WaystoneDialog(vm: GameViewModel) {
  @Suppress("UNUSED_VARIABLE") val v = vm.heroVersion
  val g = vm.engine ?: return
  val hero = g.hero
  val here = Waystone.entries.minByOrNull { g.world.waystonePos(it).dist(g.pos) }
  // Session 49: a tab for each Act (and Dev, for the tester), opening on the Act the hero stands in.
  var tab by remember { mutableStateOf(g.zone.actTab) }
  Box(
    Modifier.fillMaxSize().background(Color(0x99000000))
      .modalScrim(vm::closeModal)
      .windowInsetsPadding(WindowInsets.safeDrawing).padding(10.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      Modifier.widthIn(max = 560.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).swallowTaps().background(Color(0xFF1E2A30))
        .border(3.dp, Color(0xFF5FE8FF), RoundedCornerShape(16.dp)).padding(12.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
          Text(
            "Ancient Waystone", color = Color(0xFF9FEFFF), fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 19.sp,
            lineHeight = 21.sp, maxLines = 1, softWrap = false,
          )
          Text(
            when (tab) {
              ActTab.ACT_I -> "${StoryAct.MARCH} (${StoryAct.QUESTS}). Touch the runes to travel."
              ActTab.ACT_II -> "${Act2State.ACT_TITLE}. Touch the runes to travel."
              ActTab.ACT_III -> "${Act3State.ACT_TITLE}. Touch the runes to travel."
              ActTab.ACT_IV -> "${Act4State.ACT_TITLE}. Touch the runes to travel."
              ActTab.DEV -> "The tester's own road."
            }, color = Color(0xFFB8D0D6),
            fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
          )
        }
        Spacer(Modifier.width(8.dp))
        CloseButton(vm::closeModal)
      }
      Spacer(Modifier.height(6.dp))
      ActTabs(ActTab.waystones(hero), tab) { tab = it }
      Spacer(Modifier.height(6.dp))
      // Session 9: scrolls on short phones (the stones + the Reset Region strip).
      // Session 17: listed in campaign order (Oakhaven, Causeway, Abbey, Foundry, Highroad).
      Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
      // Session 43: the hidden tester's way to the Trap Proving Ground (Session 49: under its own tab, from any stone).
      if (tab == ActTab.DEV && hero.provingGround) ProvingGroundRow(vm, g.provingBlocker() == null)
      Waystone.inTab(tab).forEach { w ->
        val attuned = Waystone.attuned(hero, w)
        val blocker = Waystone.travelBlocker(hero, w)
        val isHere = w == here
        Row(
          Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(10.dp))
            .background(if (isHere) Color(0xFF2E4A52) else Color(0xFF26343A)).padding(horizontal = 10.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(if (attuned) "◈" else "◇", color = if (attuned) Color(0xFF5FE8FF) else Color(0xFF6A7A80), fontSize = 20.sp, maxLines = 1, softWrap = false)
          Spacer(Modifier.width(8.dp))
          Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text(
                w.displayName, color = if (attuned) Palette.Parchment else Color(0xFF8A9AA0), fontFamily = MedievalFont, fontWeight = FontWeight.Black,
                fontSize = 15.sp, lineHeight = 17.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
              )
              Waystone.levels(w)?.let { band ->
                Spacer(Modifier.width(6.dp))
                Text(
                  "Lv ${band.first}–${band.last}", color = Color(0xFF9FEFFF), fontSize = 11.sp, fontWeight = FontWeight.Bold,
                  maxLines = 1, softWrap = false,
                )
              }
            }
            Text(
              listOfNotNull(Waystone.quest(w), if (attuned) w.region else "Undiscovered: walk up to this waystone to attune it.").joinToString(" · "), color = Color(0xFFB8D0D6), fontSize = 10.sp,
              lineHeight = 12.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
            )
          }
          Spacer(Modifier.width(8.dp))
          when {
            isHere -> Text("You are here", color = Color(0xFF9FEFFF), fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            else -> ParchmentButton("Travel", { vm.travel(w) }, primary = true, enabled = blocker == null)
          }
        }
      }
      // Session 51: each Act's combat regions under its own tab.
      if (ResetArea.inTab(tab).isNotEmpty()) {
        Spacer(Modifier.height(6.dp))
        ResetRegionStrip(vm, g, tab)
      }
      }
    }
  }
}

/** Session 49: the row of Act tabs atop the Waystone menu and the Quests view. */
@Composable
fun ActTabs(tabs: List<ActTab>, selected: ActTab, onPick: (ActTab) -> Unit) {
  Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    tabs.forEach { t -> TabChip(t.label, selected == t, horizontalPadding = 18.dp, fontSize = 13.sp) { onPick(t) } }
  }
}

/** Session 43: the Trap Proving Ground's row under the waystone menu's Dev tab (the TESTING43 hero only). */
@Composable
private fun ProvingGroundRow(vm: GameViewModel, open: Boolean) {
  Row(
    Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF3A3020))
      .border(1.dp, Palette.Gold, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    GlyphText("⚙", color = Palette.Gold, fontSize = 20.sp, maxLines = 1, softWrap = false)
    Spacer(Modifier.width(8.dp))
    Column(Modifier.weight(1f)) {
      Text(
        "Trap Proving Ground", color = Palette.Parchment, fontFamily = MedievalFont, fontWeight = FontWeight.Black,
        fontSize = 15.sp, lineHeight = 17.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
      )
      Text(
        "Dev arena · three trap courses · Lv ${com.example.froddom.engine.ProvingGround.LEVEL}", color = Color(0xFFE8D8A8), fontSize = 10.sp,
        lineHeight = 12.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
      )
    }
    Spacer(Modifier.width(8.dp))
    ParchmentButton("Travel", { vm.enterProvingGround() }, primary = true, enabled = open)
  }
}

/**
 * Session 9: regions keep their state across town trips; this strip lets the hero deliberately re-roll
 * one (fresh layout, every pack and boss back). The first tap arms a region, the second confirms.
 */
@Composable
private fun ResetRegionStrip(vm: GameViewModel, g: com.example.froddom.engine.GameEngine, tab: ActTab) {
  var armed by remember(tab) { mutableStateOf<ResetArea?>(null) }
  Text(
    "Reset Region", color = Color(0xFF9FEFFF), fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 14.sp,
    lineHeight = 16.sp, maxLines = 1, softWrap = false,
  )
  Text(
    if (tab != ActTab.ACT_I) "Reset one to bring back every foe, Elite and beaten boss. Its loot is lost, and your Town Portal closes."
    else "Reset one for a fresh layout and every foe back. Its loot is lost, and your Town Portal closes.",
    color = Color(0xFFB8D0D6), fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
  )
  Spacer(Modifier.height(4.dp))
  // Session 17: five areas (the Causeway apart from Briar Hollow); tighter gaps and a 12 sp label keep all
  // five on one row down to the 640 dp compact phone.
  // Session 79: Act II has six, so an upright phone has them three to a row.
  BoxWithConstraints(Modifier.fillMaxWidth()) {
    val areas = ResetArea.inTab(tab)
    val perRow = if (maxWidth < NARROW_MODAL) 3 else areas.size
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      for (row in areas.chunked(perRow)) Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
        row.forEach { r ->
          val label = if (armed == r) "Confirm?" else "↻ " + r.shortName
          ParchmentButton(
            label,
            {
              if (armed == r) { armed = null; vm.resetArea(r) } else armed = r
            },
            Modifier.weight(1f), primary = armed == r, enabled = g.areaUnlocked(r), fontSize = 12.sp,
          )
        }
      }
    }
  }
}

/**
 * Session 20: the Sun-Seed Crown as a quest turn-in at the top of Garrick's dialog. It shows once Act IV is handed in
 * to Aldous with all three Cursed Shards held (the gold "?" over Garrick); turning in reforges the Crown, and the card
 * stays for the rest of the visit as a celebration ([reforged]).
 */
@Composable
private fun CrownTurnInCard(hero: HeroState, reforged: Boolean, narrow: Boolean, onTurnIn: () -> Unit) {
  val shape = RoundedCornerShape(12.dp)
  Row(
    Modifier.fillMaxWidth().clip(shape).background(Brush.horizontalGradient(listOf(Color(0xFF5A3A0C), Color(0xFF3A2814), Color(0xFF2E2240))))
      .border(2.dp, Palette.Gold, shape).padding(horizontal = 10.dp, vertical = 5.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(if (reforged) "👑" else "?", color = Palette.Gold, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 24.sp, maxLines = 1, softWrap = false)
    Spacer(Modifier.width(8.dp))
    if (!reforged && !narrow) {
      repeat(CrownShard.entries.size) { ShardIcon(true, Modifier.size(18.dp, 22.dp)) }
      Spacer(Modifier.width(8.dp))
    }
    Column(Modifier.weight(1f)) {
      Text(
        if (reforged) "The Sun-Seed Crown is whole again!" else "Quest complete: ${Chronicle.CROWN_QUEST_TITLE}",
        color = Palette.Gold, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 15.sp, lineHeight = 17.sp,
        maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
      )
      Text(
        if (reforged) "The Rift Stone by the waystone stirs, but sleeps on until Archon Solarius falls. The Crown (iLvl ${Chronicle.CROWN_ITEM_LEVEL} Relic helm) is in your bag."
        else "\"All three Cursed Shards, ${hero.profile.name}... Stand back. Only Sun-Seed fire welds a curse this deep.\"",
        color = if (reforged) Color(0xFFE6C8FF) else Palette.Parchment, fontSize = 11.sp, lineHeight = 13.sp,
        maxLines = 2, overflow = TextOverflow.Ellipsis,
      )
      if (!reforged && narrow) { Spacer(Modifier.height(4.dp)); ParchmentButton("Reforge the Crown", onTurnIn, Modifier.fillMaxWidth(), primary = true) }
    }
    if (!reforged && !narrow) {
      Spacer(Modifier.width(8.dp))
      ParchmentButton("Reforge the Crown", onTurnIn, primary = true)
    }
  }
}

/** Session 20: one Orb Exchange recipe with its Trade button. */
@Composable
private fun OrbExchangeCard(trade: OrbExchange, hero: HeroState, onTrade: () -> Unit) {
  val shape = RoundedCornerShape(9.dp)
  val blocker = trade.blocker(hero)
  val color = Color(trade.get.color)
  Row(
    Modifier.fillMaxWidth().clip(shape).background(Color(0xFF3A2814)).border(1.5.dp, if (blocker == null) color else Color(0xFF6B5A40), shape)
      .padding(horizontal = 7.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f)) {
      Text(
        trade.label, color = color, fontWeight = FontWeight.Black, fontSize = 13.sp, lineHeight = 15.sp, maxLines = 1, softWrap = false,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        blocker ?: trade.description,
        color = if (blocker == null) Palette.Parchment else Palette.ParchmentDark, fontSize = 10.sp, lineHeight = 12.sp,
        maxLines = 2, overflow = TextOverflow.Ellipsis,
      )
    }
    Spacer(Modifier.width(4.dp))
    SmallButton("Trade", onTrade, enabled = blocker == null, primary = true)
  }
}
