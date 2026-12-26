package com.example.froddom.ui


import com.example.froddom.BuildInfo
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
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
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
import com.example.froddom.domain.Skill
import com.example.froddom.domain.SkillSlot
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette

private val DuskSky = Brush.verticalGradient(listOf(Color(0xFF2A1F3D), Color(0xFF5A3A4A), Color(0xFFB0604A)))

/** Painted dusk-forest backdrop shared by the title and creation screens. */
@Composable
fun ForestBackdrop() {
  Canvas(Modifier.fillMaxSize()) {
    drawRect(DuskSky)
    // Session 87: on an upright screen the moon hangs clear above the title.
    if (size.height > size.width) drawCircle(Color(0xFFFFE3A0), size.width * 0.12f, Offset(size.width * 0.78f, size.height * 0.17f))
    else drawCircle(Color(0xFFFFE3A0), size.height * 0.12f, Offset(size.width * 0.78f, size.height * 0.28f))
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
  /** Session 24: Import Saves replaced the stored saves, so the slots must be re-read. */
  onSavesImported: () -> Unit = {},
) {
  // Which slot is asking "Delete for good?"; a second tap on the red button confirms.
  var confirmDelete by remember { mutableStateOf<Int?>(null) }
  BoxWithConstraints(Modifier.fillMaxSize()) {
    // Session 9: compact phones (~360 dp tall landscape, e.g. 720×1280 @ xhdpi) get a smaller header.
    val compact = maxHeight < 400.dp
    // Session 87: an upright phone gets two cards a row under the corner buttons, which stay on one line.
    val narrow = maxWidth < NARROW_MODAL
    val perRow = if (narrow) 2 else SLOTS_PER_ROW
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
        slots.chunked(perRow).forEachIndexed { row, rowSlots ->
          Row(Modifier.fillMaxWidth().weight(1f, fill = false), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            rowSlots.forEachIndexed { col, hero ->
              val i = row * perRow + col
              SlotCard(
                slot = i, hero = hero, narrow = narrow, confirming = confirmDelete == i, modifier = Modifier.weight(1f),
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
        "🧰 Shared Stash: $stashCount/${SharedStash.CAPACITY} items${if (narrow) "" else ", shared by every hero in Oakhaven Watch"}",
        color = Palette.ParchmentDark, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
      )
    }
    // Session 25: a quiet build label ("v0.25 · 1a2b3c4", generated at build time) in the free top-left corner, so a
    // phone or a cached web page shows at a glance which build it is running.
    Text(
      BuildInfo.LABEL, color = Palette.ParchmentDark.copy(alpha = 0.6f), fontSize = 10.sp, lineHeight = 12.sp,
      maxLines = 1, softWrap = false,
      modifier = Modifier.align(Alignment.TopStart).windowInsetsPadding(WindowInsets.safeDrawing).padding(top = 8.dp, start = 12.dp),
    )
    // Session 8: a clean way out of the game from the Character Select header (saves are already on disk here).
    // Session 24: the browser edition has no Exit (a tab can't close itself) but backs up / restores its saves here. Session 62: Android does
    // both, so there the two save buttons take the other corner, under the build label, clear of the title.
    val platform = LocalPlatform.current
    val corner = Modifier.align(Alignment.TopEnd).windowInsetsPadding(WindowInsets.safeDrawing).padding(top = 10.dp, end = 16.dp)
    platform.exitApp?.let { exit -> TitleHeaderButton("🚪", "Exit", onClick = exit, modifier = corner) }
    platform.saveTransfer?.let { transfer ->
      var status by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
      LaunchedEffect(status) { if (status != null) { delay(4500); status = null } }
      val left = platform.exitApp != null
      val side = if (!left) corner else
        Modifier.align(Alignment.TopStart).windowInsetsPadding(WindowInsets.safeDrawing).padding(top = 23.dp, start = 12.dp)
      Column(side, horizontalAlignment = if (left) Alignment.Start else Alignment.End, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          TitleHeaderButton("📤", if (compact || narrow) "Export" else "Export Saves", onClick = {
            transfer.exportSaves { ok, message -> status = ok to message }
          })
          TitleHeaderButton("📥", if (compact || narrow) "Import" else "Import Saves", onClick = {
            transfer.importSaves { ok, message ->
              if (ok) onSavesImported()
              status = ok to message
            }
          })
        }
        status?.let { (ok, message) ->
          Text(
            message, color = if (ok) Color(0xFF8FD16A) else Color(0xFFE0453A), fontSize = 11.sp, lineHeight = 13.sp,
            fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xDD1A1208))
              .padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
      }
    }
  }
}

/** A title-header button (Exit on Android; Export / Import Saves): a small dark-wood plaque with a glyph. */
@Composable
private fun TitleHeaderButton(glyph: String, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
  Row(
    modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xCC2A1A0E)).border(2.dp, Palette.Gold.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
      .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 5.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(glyph, fontSize = 13.sp, lineHeight = 15.sp, maxLines = 1, softWrap = false)
    Spacer(Modifier.width(6.dp))
    Text(
      label, color = Palette.Parchment, fontFamily = MedievalFont, fontWeight = FontWeight.Bold,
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
  narrow: Boolean,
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
    val stashed = hero.stash.values.sumOf { it.size } // Session 76: the hero's own stash tabs go with them
    Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
      Portrait(hero.heroClass, Modifier.size(if (narrow) 40.dp else 50.dp), flourishEvery = 5f, phase = slot * 1.3f)
      Spacer(Modifier.width(6.dp))
      Column(Modifier.weight(1f)) {
        Text(
          hero.profile.name, color = Palette.Gold, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 14.sp,
          lineHeight = 16.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        )
        Text(
          "${if (narrow) "" else "Slot ${slot + 1} · "}Lv ${hero.level} ${hero.heroClass.title}", color = Palette.Parchment, fontSize = 11.sp, lineHeight = 13.sp,
          fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        )
        GlyphText(
          "● ${hero.gold}  ◆ ${hero.forgeShards}", color = Palette.ParchmentDark, fontSize = 10.sp, lineHeight = 12.sp,
          maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        )
        Text(
          if (confirming && stashed > 0) "Also deletes $stashed stashed item${if (stashed == 1) "" else "s"}!" else slotQuestLine(hero),
          color = if (confirming && stashed > 0) Palette.Bad else Palette.ParchmentDark, fontSize = 10.sp, lineHeight = 12.sp, maxLines = if (narrow) 2 else 1, softWrap = narrow,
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
    com.example.froddom.domain.Rifts.pastGate(hero) -> "Endgame · Rifts to Tier ${com.example.froddom.domain.Rifts.maxTier(hero)}"
    hero.act4.entered -> com.example.froddom.domain.Act4State.ACT_TITLE
    hero.act3.ascended -> com.example.froddom.domain.Act3State.ACT_TITLE
    hero.story.crownReforged -> com.example.froddom.domain.Act2State.ACT_TITLE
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

/**
 * Session 22: "Choose Your Hero" as a master-detail screen. Three columns share the width: a class picker
 * (~36%: four roomy rows, round portrait + full class name), the selected hero's spotlight (~40%: animated sprite,
 * title, summary, base stats and all four skills) and the name panel (~24%). Titles are sized to fit their column
 * ([FitText]) instead of ellipsizing, so nothing truncates at 2400 × 1080 or on a 640 × 360 dp compact phone.
 */
@Composable
fun HeroCreationScreen(slotNumber: Int, initialClass: HeroClass, onBack: () -> Unit, onCreate: (String, HeroClass) -> Unit) {
  PlatformBackHandler(onBack = onBack)
  var heroClass by rememberSaveable { mutableStateOf(initialClass) }
  var name by rememberSaveable { mutableStateOf(initialClass.defaultName) }
  var nameEdited by rememberSaveable { mutableStateOf(false) }
  val focus = LocalFocusManager.current
  Box(Modifier.fillMaxSize()) {
    ForestBackdrop()
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 12.dp, vertical = 8.dp)) {
      val compact = maxWidth < 760.dp || maxHeight < 330.dp
      val gap = if (compact) 6.dp else 10.dp
      Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          ParchmentButton("‹ Back", onBack)
          Spacer(Modifier.width(12.dp))
          OutlinedTitle("Choose Your Hero", if (compact) 22 else 26)
          Spacer(Modifier.width(12.dp))
          Text("Slot $slotNumber", color = Palette.ParchmentDark, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
        }
        Spacer(Modifier.height(if (compact) 6.dp else 8.dp))
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(gap)) {
          Column(Modifier.weight(0.36f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
            HeroClass.entries.forEach { c ->
              ClassPickerRow(c, c == heroClass, compact, Modifier.fillMaxWidth().weight(1f)) {
                heroClass = c
                if (!nameEdited) name = c.defaultName
              }
            }
          }
          HeroSpotlight(heroClass, compact, Modifier.weight(0.40f).fillMaxHeight())
          NamePanel(
            name = name, heroClass = heroClass, compact = compact, modifier = Modifier.weight(0.24f).fillMaxHeight(),
            onName = { name = it.take(HeroProfile.MAX_NAME_LENGTH); nameEdited = true },
            onRandom = { name = NameGenerator.nextFor(heroClass); nameEdited = true },
            onDone = { focus.clearFocus() },
            onEnter = { focus.clearFocus(); onCreate(name, heroClass) },
          )
        }
      }
    }
  }
}

/**
 * One line of text set at the largest size from [maxSp] down to [minSp] that fits the width it is given (measured,
 * with a small slack for the medieval face's overhanging last glyph), so a title never ellipsizes or clips.
 */
@Composable
private fun FitText(
  text: String, maxSp: Int, minSp: Int, color: Color, modifier: Modifier = Modifier,
  fontFamily: androidx.compose.ui.text.font.FontFamily? = MedievalFont, fontWeight: FontWeight = FontWeight.Black,
) {
  val measurer = rememberTextMeasurer()
  BoxWithConstraints(modifier) {
    val slack = with(LocalDensity.current) { 4.dp.roundToPx() }
    val avail = if (constraints.hasBoundedWidth) constraints.maxWidth - slack else Int.MAX_VALUE
    // Measure with the same style Text will use (Material 3's LocalTextStyle adds letter spacing).
    val base = LocalTextStyle.current
    fun styleAt(s: Int) = base.merge(
      TextStyle(color = color, fontFamily = fontFamily, fontWeight = fontWeight, fontSize = s.sp, lineHeight = (s + 4).sp),
    )
    val sp = remember(text, avail, maxSp, minSp, fontFamily, fontWeight, base) {
      (maxSp downTo minSp).firstOrNull { s ->
        measurer.measure(text, styleAt(s), maxLines = 1, softWrap = false).size.width <= avail
      } ?: minSp
    }
    Text(text, style = styleAt(sp), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
  }
}

private fun statLine(c: HeroClass): String {
  val s = c.baseStats
  return "HP ${s.maxHp} • ${if (c.usesRage) "Rage 0–${HeroClass.MAX_RAGE}" else "MP ${s.maxMana}"} • Armour ${s.armour}"
}

private fun skillMeta(sk: Skill): String = when {
  sk.slot == SkillSlot.ATTACK -> "Attack"
  sk.slot == SkillSlot.DASH -> "Dash · ${cd(sk.cooldown)}"
  sk.rageCost > 0 -> "${sk.rageCost}+ Rage · ${cd(sk.cooldown)}"
  sk.manaCost > 0 -> "${sk.manaCost} MP · ${cd(sk.cooldown)}"
  else -> cd(sk.cooldown)
}

private fun cd(secs: Float): String = if (secs % 1f == 0f) "${secs.toInt()} s" else "$secs s"

/** A class picker row: the round portrait badge, the full class name and its stat line. */
@Composable
private fun ClassPickerRow(c: HeroClass, selected: Boolean, compact: Boolean, modifier: Modifier, onClick: () -> Unit) {
  val shape = RoundedCornerShape(12.dp)
  BoxWithConstraints(
    modifier.clip(shape).background(if (selected) Color(0xFF5A3A1E) else Color(0xCC2A1C10))
      .border(if (selected) 3.dp else 2.dp, if (selected) Palette.Gold else Palette.Ink, shape)
      .clickable(onClick = onClick).padding(horizontal = if (compact) 6.dp else 10.dp, vertical = 4.dp),
    contentAlignment = Alignment.CenterStart,
  ) {
    val badge = minOf(maxHeight, if (compact) 46.dp else 58.dp)
    Row(verticalAlignment = Alignment.CenterVertically) {
      Portrait(c, Modifier.size(badge), flourishEvery = if (selected) 3f else 0f, phase = c.ordinal * 0.7f)
      Spacer(Modifier.width(if (compact) 6.dp else 10.dp))
      Column(Modifier.weight(1f)) {
        FitText(c.displayName, if (compact) 15 else 18, 10, if (selected) Palette.Gold else Palette.Parchment, Modifier.fillMaxWidth())
        FitText(
          statLine(c), if (compact) 10 else 12, 8, Palette.ParchmentDark, Modifier.fillMaxWidth(),
          fontFamily = null, fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}

/** The selected hero, large: animated sprite, title, summary, base stats and all four signature skills. */
@Composable
private fun HeroSpotlight(c: HeroClass, compact: Boolean, modifier: Modifier) {
  val shape = RoundedCornerShape(14.dp)
  Column(
    modifier.clip(shape).background(Color(0xE62A1C10)).border(3.dp, Palette.Gold, shape)
      .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = if (compact) 6.dp else 10.dp),
  ) {
    Row(Modifier.fillMaxWidth().height(if (compact) 102.dp else 106.dp), verticalAlignment = Alignment.CenterVertically) {
      // key: a fresh clock per class, so the new hero greets with its action pose straight away.
      androidx.compose.runtime.key(c) {
        SpriteFigure(
          SpriteId.of(c),
          Modifier.fillMaxHeight().width(if (compact) 76.dp else 104.dp).clip(RoundedCornerShape(10.dp)).background(Color(0x553B5A2E)),
          feetY = 0.96f, bodyFraction = 0.88f, flourishEvery = 2.4f, flourishSecs = 0.7f, fitWidth = true,
        ) {
          val r = size.height * 0.27f
          drawContext.transform.translate(size.width / 2f, size.height * 0.96f)
          when (c) {
            HeroClass.PALADIN -> drawCatPaladin(r, Stroke(r * 0.12f))
            HeroClass.WARLOCK -> drawMoleWarlock(r, Stroke(r * 0.12f), 0f)
            HeroClass.TEDDY_GUARDIAN -> drawTeddyGuardian(r, Stroke(r * 0.12f), 0f)
            HeroClass.WEASEL_SKIRMISHER -> drawWeaselSkirmisher(r, Stroke(r * 0.12f), 0f)
          }
        }
      }
      Spacer(Modifier.width(if (compact) 8.dp else 12.dp))
      Column(Modifier.weight(1f)) {
        FitText(c.displayName, if (compact) 17 else 22, 11, Palette.Gold, Modifier.fillMaxWidth())
        FitText(statLine(c), if (compact) 11 else 13, 8, Palette.Parchment, Modifier.fillMaxWidth(), fontFamily = null, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(2.dp))
        Text(
          c.blurb, color = Palette.ParchmentDark, fontSize = if (compact) 9.5.sp else 11.sp, lineHeight = if (compact) 11.sp else 13.sp,
          maxLines = if (compact) 6 else 4, overflow = TextOverflow.Ellipsis,
        )
      }
    }
    Spacer(Modifier.height(if (compact) 3.dp else 4.dp))
    Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.Gold.copy(alpha = 0.45f)))
    Spacer(Modifier.height(if (compact) 2.dp else 3.dp))
    // The four skills share the rest of the height; the scroll is only a safety net on unusually short screens.
    Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 3.dp)) {
      c.skills.forEach { sk ->
        Row(verticalAlignment = Alignment.Top) {
          Box(
            Modifier.size(if (compact) 20.dp else 26.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF5A3A1E))
              .border(1.dp, Palette.Gold, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
          ) { Text(sk.icon, color = Palette.Gold, fontSize = if (compact) 11.sp else 14.sp, maxLines = 1, softWrap = false) }
          Spacer(Modifier.width(if (compact) 5.dp else 8.dp))
          Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text(
                sk.displayName, color = Palette.Gold, fontSize = if (compact) 11.sp else 13.sp, lineHeight = if (compact) 12.sp else 14.sp,
                fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
              )
              Spacer(Modifier.width(6.dp))
              Text(
                skillMeta(sk), color = Palette.ParchmentDark, fontSize = if (compact) 9.sp else 10.sp, lineHeight = if (compact) 12.sp else 14.sp,
                maxLines = 1, softWrap = false,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Text(
              sk.description, color = Palette.Parchment.copy(alpha = 0.85f), fontSize = if (compact) 9.5.sp else 11.sp,
              lineHeight = if (compact) 11.sp else 13.sp,
            )
          }
        }
      }
    }
  }
}

/** The right-hand panel: name field, random-name dice and the Enter Froddom button. */
@Composable
private fun NamePanel(
  name: String, heroClass: HeroClass, compact: Boolean, modifier: Modifier,
  onName: (String) -> Unit, onRandom: () -> Unit, onDone: () -> Unit, onEnter: () -> Unit,
) {
  val shape = RoundedCornerShape(14.dp)
  Column(
    modifier.clip(shape).background(Palette.Parchment).border(3.dp, Palette.Ink, shape)
      .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = if (compact) 8.dp else 12.dp),
    verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
  ) {
    FitText("Name your hero", if (compact) 16 else 19, 11, Palette.Ink, Modifier.fillMaxWidth().padding(end = 2.dp))
    // Session 45: on the web a real DOM <input> stands over this field (NativeNameInput), so a phone's keyboard opens when it is tapped.
    val native = LocalPlatform.current.nativeTextInput
    if (native != null) NativeNameInput(native, name, heroClass.defaultName, onName, onDone)
    OutlinedTextField(
      value = name,
      onValueChange = onName,
      readOnly = native != null,
      singleLine = true,
      placeholder = { Text(heroClass.defaultName, maxLines = 1, softWrap = false) },
      keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
      keyboardActions = KeyboardActions(onDone = { onDone() }),
      colors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Palette.Ink, unfocusedTextColor = Palette.Ink, focusedBorderColor = Palette.Ember,
        unfocusedBorderColor = Palette.Leather, cursorColor = Palette.Ink,
      ),
      modifier = Modifier.fillMaxWidth().then(if (native != null) Modifier.onGloballyPositioned { c ->
        val b = c.boundsInRoot()
        native.place(b.left, b.top, b.width, b.height)
      } else Modifier),
    )
    ParchmentButton(
      if (compact) "🎲 Random" else "🎲 Random name", onRandom, Modifier.fillMaxWidth(), fontSize = if (compact) 13.sp else 14.sp,
    )
    Text(
      "Up to ${HeroProfile.MAX_NAME_LENGTH} letters.", color = Palette.Leather, fontSize = 11.sp, lineHeight = 13.sp,
      maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
    )
    Spacer(Modifier.weight(1f))
    ParchmentButton("Enter Froddom ›", onEnter, Modifier.fillMaxWidth(), primary = true, fontSize = if (compact) 13.sp else 15.sp)
  }
}


/**
 * Session 45: keeps the platform's native name field ([NativeTextInput], the web's DOM `<input>`) open over the Compose one while the
 * name panel is on screen, both ways in step: typing there updates [name]; 🎲 Random (or the class's default) shows there.
 */
@Composable
private fun NativeNameInput(native: NativeTextInput, name: String, placeholder: String, onName: (String) -> Unit, onDone: () -> Unit) {
  val change by rememberUpdatedState(onName)
  val done by rememberUpdatedState(onDone)
  DisposableEffect(native) {
    native.open(placeholder, HeroProfile.MAX_NAME_LENGTH, { change(it) }, { done() })
    onDispose { native.close() }
  }
  LaunchedEffect(native, name) { native.setText(name) }
  LaunchedEffect(native, placeholder) { native.setPlaceholder(placeholder) }
}
