package com.example.froddom.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.ui.platform.LocalContext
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.froddom.domain.Chronicle
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.NameGenerator
import com.example.froddom.domain.SharedStash
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette

/** Painted dusk-forest backdrop shared by the title and creation screens. */
@Composable
fun ForestBackdrop() {
  Canvas(Modifier.fillMaxSize()) {
    drawRect(Brush.verticalGradient(listOf(Color(0xFF2A1F3D), Color(0xFF5A3A4A), Color(0xFFB0604A))))
    drawCircle(Color(0xFFFFE3A0), size.height * 0.12f, Offset(size.width * 0.78f, size.height * 0.28f))
    val layers = listOf(Color(0xFF2A3A24) to 0.55f, Color(0xFF1F2C1A) to 0.68f, Color(0xFF14200F) to 0.8f)
    layers.forEachIndexed { li, (col, base) ->
      val path = Path().apply {
        moveTo(0f, size.height)
        var x = 0f
        val step = size.width / (14 + li * 4)
        var i = 0
        while (x <= size.width + step) {
          val peak = size.height * (base - 0.12f - ((i * 37 + li * 11) % 7) * 0.012f)
          lineTo(x, size.height * base)
          lineTo(x + step / 2f, peak)
          x += step
          i++
        }
        lineTo(size.width, size.height)
        close()
      }
      drawPath(path, col)
    }
    drawRect(Color(0xFF14200F), Offset(0f, size.height * 0.8f), Size(size.width, size.height * 0.2f))
  }
}

@Composable
fun TitleScreen(
  slots: List<HeroState?>,
  stashCount: Int,
  onPlay: (Int) -> Unit,
  onCreate: (Int) -> Unit,
  onDelete: (Int) -> Unit,
) {
  // Which slot is asking "Delete for good?"; a second tap on the red button confirms.
  var confirmDelete by remember { mutableStateOf<Int?>(null) }
  BoxWithConstraints(Modifier.fillMaxSize()) {
    // Session 9: compact phones (~360 dp tall landscape, e.g. 720×1280 @ xhdpi) get a smaller header.
    val compact = maxHeight < 400.dp
    ForestBackdrop()
    Column(
      Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 16.dp, vertical = if (compact) 4.dp else 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      OutlinedTitle("FRODDOM", if (compact) 30 else 38)
      Text(
        "Tales of the Briar Hollow", color = Palette.Parchment, fontFamily = MedievalFont, fontWeight = FontWeight.Bold,
        fontSize = 13.sp, lineHeight = 15.sp, maxLines = 1, softWrap = false,
      )
      Spacer(Modifier.height(if (compact) 4.dp else 8.dp))
      // Session 6: six save slots in a 2 × 3 grid (two rows of three), sized for a ~411 dp tall landscape phone.
      // Session 9: the grid only takes the height left after the header and footer, and each card shrinks
      // from 132 dp toward [SLOT_MIN_HEIGHT], so the stash footer never falls off a short screen.
      Column(
        Modifier.widthIn(max = 900.dp).fillMaxWidth().weight(1f, fill = false),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
      ) {
        slots.chunked(SLOTS_PER_ROW).forEachIndexed { row, rowSlots ->
          Row(Modifier.fillMaxWidth().weight(1f, fill = false), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            rowSlots.forEachIndexed { col, hero ->
              val i = row * SLOTS_PER_ROW + col
              SlotCard(
                slot = i, hero = hero, confirming = confirmDelete == i, modifier = Modifier.weight(1f),
                onPlay = { confirmDelete = null; onPlay(i) },
                onCreate = { confirmDelete = null; onCreate(i) },
                onDelete = {
                  if (confirmDelete == i) { onDelete(i); confirmDelete = null } else confirmDelete = i
                },
                onCancelDelete = { confirmDelete = null },
              )
            }
          }
        }
      }
      Spacer(Modifier.height(6.dp))
      Text(
        "🧰 Shared Stash Chest: $stashCount/${SharedStash.CAPACITY} items, shared by every hero in Oakhaven Watch",
        color = Palette.ParchmentDark, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
      )
    }
    // Session 8: a clean way out of the game from the Character Select header (saves are already on disk here).
    val activity = LocalContext.current as? Activity
    TitleExitButton(
      onExit = { activity?.finish() },
      modifier = Modifier.align(Alignment.TopEnd).windowInsetsPadding(WindowInsets.safeDrawing).padding(top = 10.dp, end = 16.dp),
    )
  }
}

/** The title header's Exit button: a small dark-wood plaque with a door glyph. */
@Composable
private fun TitleExitButton(onExit: () -> Unit, modifier: Modifier = Modifier) {
  Row(
    modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xCC2A1A0E)).border(2.dp, Palette.Gold.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
      .clickable(onClick = onExit).padding(horizontal = 12.dp, vertical = 5.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text("🚪", fontSize = 13.sp, lineHeight = 15.sp, maxLines = 1, softWrap = false)
    Spacer(Modifier.width(6.dp))
    Text(
      "Exit", color = Palette.Parchment, fontFamily = MedievalFont, fontWeight = FontWeight.Bold,
      fontSize = 14.sp, lineHeight = 16.sp, maxLines = 1, softWrap = false,
    )
  }
}

private const val SLOTS_PER_ROW = 3
private val SLOT_MIN_HEIGHT = 112.dp

/** One compact save-slot card: portrait + four one-line facts on top, the buttons underneath. */
@Composable
private fun SlotCard(
  slot: Int,
  hero: HeroState?,
  confirming: Boolean,
  modifier: Modifier,
  onPlay: () -> Unit,
  onCreate: () -> Unit,
  onDelete: () -> Unit,
  onCancelDelete: () -> Unit,
) {
  val shape = RoundedCornerShape(12.dp)
  Column(
    modifier.heightIn(min = SLOT_MIN_HEIGHT, max = 132.dp).fillMaxHeight().clip(shape).background(if (hero != null) Color(0xE65A3A1E) else Color(0xB32A1C10))
      .border(if (hero != null) 3.dp else 2.dp, if (hero != null) Palette.Gold else Palette.Ink, shape).padding(horizontal = 8.dp, vertical = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    if (hero == null) {
      Text(
        "Slot ${slot + 1}", color = Palette.ParchmentDark, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold,
        maxLines = 1, softWrap = false,
      )
      Spacer(Modifier.weight(1f))
      Text(
        "Empty Slot", color = Palette.Parchment, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 16.sp,
        lineHeight = 18.sp, maxLines = 1, softWrap = false,
      )
      Spacer(Modifier.weight(1f))
      ParchmentButton("Create Hero", onCreate, Modifier.fillMaxWidth(), primary = true)
      return@Column
    }
    Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
      Portrait(hero.heroClass, Modifier.size(50.dp), flourishEvery = 5f, phase = slot * 1.3f)
      Spacer(Modifier.width(6.dp))
      Column(Modifier.weight(1f)) {
        Text(
          hero.profile.name, color = Palette.Gold, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 14.sp,
          lineHeight = 16.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        )
        Text(
          "Slot ${slot + 1} · Lv ${hero.level} ${hero.heroClass.title}", color = Palette.Parchment, fontSize = 11.sp, lineHeight = 13.sp,
          fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        )
        Text(
          "● ${hero.gold}  ◆ ${hero.forgeShards}", color = Palette.ParchmentDark, fontSize = 10.sp, lineHeight = 12.sp,
          maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        )
        Text(
          slotQuestLine(hero), color = Palette.ParchmentDark, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, softWrap = false,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    if (confirming) {
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        ParchmentButton("Keep", onCancelDelete, Modifier.weight(1f))
        DangerButton("Delete ${hero.profile.name}?", onDelete, Modifier.weight(1.6f))
      }
    } else {
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        ParchmentButton("Play ›", onPlay, Modifier.weight(1f), primary = true)
        DangerButton("🗑", onDelete)
      }
    }
  }
}

private fun slotQuestLine(hero: HeroState): String {
  // Session 7: the slot shows where the hero stands in "The Crown of the Hollow King".
  Chronicle.currentAct(hero)?.let { return it.heading }
  return when {
    hero.story.hunt != null -> "Blighted Hunt · Tier ${hero.story.hunt.tier}"
    hero.story.crownReforged -> "Endgame · Rift Tier ${com.example.froddom.domain.Rifts.maxTier(hero)}"
    else -> "Epilogue · Reforge the Sun-Seed Crown"
  }
}

@Composable
private fun DangerButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
  val shape = RoundedCornerShape(10.dp)
  Box(
    modifier.clip(shape).background(Palette.Blood).border(2.dp, Palette.Ink, shape).clickable(onClick = onClick)
      .padding(horizontal = 12.dp, vertical = 8.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text, color = Color.White, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 14.sp, lineHeight = 16.sp,
      maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
fun HeroCreationScreen(slotNumber: Int, initialClass: HeroClass, onBack: () -> Unit, onCreate: (String, HeroClass) -> Unit) {
  BackHandler(onBack = onBack)
  var heroClass by rememberSaveable { mutableStateOf(initialClass) }
  var name by rememberSaveable { mutableStateOf(initialClass.defaultName) }
  var nameEdited by rememberSaveable { mutableStateOf(false) }
  val focus = LocalFocusManager.current
  Box(Modifier.fillMaxSize()) {
    ForestBackdrop()
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 12.dp, vertical = 8.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        ParchmentButton("‹ Back", onBack)
        Spacer(Modifier.width(12.dp))
        OutlinedTitle("Choose Your Hero", 26)
        Spacer(Modifier.width(12.dp))
        Text("Slot $slotNumber", color = Palette.ParchmentDark, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
      }
      Spacer(Modifier.height(8.dp))
      // Session 21: four classes share the row, so the name panel slims down on narrower screens.
      BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
      val namePanel = if (maxWidth < 760.dp) 168.dp else 206.dp
      Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(if (maxWidth < 760.dp) 5.dp else 8.dp)) {
        HeroClass.entries.forEach { c ->
          ClassCard(c, c == heroClass, Modifier.weight(1f).fillMaxHeight()) {
            heroClass = c
            if (!nameEdited) name = c.defaultName
          }
        }
        Column(
          Modifier.width(namePanel).fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(Palette.Parchment)
            .border(3.dp, Palette.Ink, RoundedCornerShape(14.dp)).padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text("Name your hero", fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 17.sp, color = Palette.Ink, maxLines = 1, softWrap = false)
          Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
              value = name,
              onValueChange = { name = it.take(HeroProfile.MAX_NAME_LENGTH); nameEdited = true },
              singleLine = true,
              placeholder = { Text(heroClass.defaultName, maxLines = 1, softWrap = false) },
              keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
              keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
              colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Palette.Ink, unfocusedTextColor = Palette.Ink, focusedBorderColor = Palette.Ember,
                unfocusedBorderColor = Palette.Leather, cursorColor = Palette.Ink,
              ),
              modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            Box(
              Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)).background(Palette.Gold).border(2.dp, Palette.Ink, RoundedCornerShape(10.dp))
                .clickable { name = NameGenerator.nextFor(heroClass); nameEdited = true },
              contentAlignment = Alignment.Center,
            ) { Text("🎲", fontSize = 24.sp, maxLines = 1, softWrap = false) }
          }
          Text(
            "Up to ${HeroProfile.MAX_NAME_LENGTH} letters. Tap 🎲 for a random name.", color = Palette.Leather, fontSize = 11.sp,
            lineHeight = 14.sp,
          )
          Spacer(Modifier.weight(1f))
          ParchmentButton(
            "Enter Froddom ›", { focus.clearFocus(); onCreate(name, heroClass) }, Modifier.fillMaxWidth(), primary = true,
          )
        }
      }
      }
    }
  }
}

@Composable
private fun ClassCard(c: HeroClass, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
  val shape = RoundedCornerShape(14.dp)
  // Session 21: four cards to a row. Narrow cards set the class name and stat line smaller, so neither ellipsizes.
  BoxWithConstraints(modifier) {
  val narrow = maxWidth < 175.dp
  val tiny = maxWidth < 120.dp
  Column(
    Modifier.fillMaxSize()
      .clip(shape).background(if (selected) Color(0xFF5A3A1E) else Color(0xCC2A1C10))
      .border(if (selected) 4.dp else 2.dp, if (selected) Palette.Gold else Palette.Ink, shape)
      .clickable(onClick = onClick).padding(if (tiny) 5.dp else 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Session 7: the full hand-inked hero; the chosen one shows off its action pose.
    SpriteFigure(
      SpriteId.of(c), Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(10.dp)).background(Color(0x553B5A2E)),
      feetY = 0.97f, bodyFraction = 0.9f, phase = c.ordinal * 0.7f, flourishEvery = if (selected) 2.2f else 0f, flourishSecs = 0.7f,
    ) {
      val r = size.height * 0.27f
      drawContext.transform.translate(size.width / 2f, size.height * 0.97f)
      when (c) {
        HeroClass.PALADIN -> drawCatPaladin(r, Stroke(r * 0.12f))
        HeroClass.WARLOCK -> drawMoleWarlock(r, Stroke(r * 0.12f), 0f)
        HeroClass.TEDDY_GUARDIAN -> drawTeddyGuardian(r, Stroke(r * 0.12f), 0f)
        HeroClass.WEASEL_SKIRMISHER -> drawWeaselSkirmisher(r, Stroke(r * 0.12f), 0f)
      }
    }
    Spacer(Modifier.height(4.dp))
    Text(
      if (tiny) c.title else c.displayName, color = if (selected) Palette.Gold else Palette.Parchment, fontFamily = MedievalFont,
      fontWeight = FontWeight.Black, fontSize = if (narrow) 12.sp else 15.sp, lineHeight = if (narrow) 15.sp else 18.sp,
      maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
    )
    Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
      Text(c.blurb, color = Palette.ParchmentDark, fontSize = 11.sp, lineHeight = 14.sp)
      Spacer(Modifier.height(4.dp))
      val s = c.baseStats
      Text(
        if (narrow) "HP ${s.maxHp} · ${if (c.usesRage) "Rage" else "MP ${s.maxMana}"} · Arm ${s.armour}"
        else "HP ${s.maxHp} · ${if (c.usesRage) "Rage 0–${HeroClass.MAX_RAGE}" else "Mana ${s.maxMana}"} · Armour ${s.armour}",
        color = Palette.Parchment, fontSize = if (narrow) 10.sp else 11.sp, fontWeight = FontWeight.Bold,
        maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
      )
      Spacer(Modifier.height(4.dp))
      c.skills.forEach { sk ->
        Spacer(Modifier.height(3.dp))
        Text(
          "${sk.icon} ${sk.displayName}", color = Palette.Gold, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold,
          maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        )
        Text(sk.description, color = Palette.ParchmentDark, fontSize = 10.sp, lineHeight = 13.sp)
      }
    }
  }
}
}
