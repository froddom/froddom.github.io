package com.example.froddom.ui


import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.text.TextStyle
import androidx.compose.runtime.DisposableEffect
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.layout
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.froddom.domain.AbbeyQuestState
import com.example.froddom.domain.Apex
import com.example.froddom.domain.CausewayQuestState
import com.example.froddom.domain.ControlOffsets
import com.example.froddom.domain.GameSettings
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.Act2State
import com.example.froddom.domain.Act3State
import com.example.froddom.domain.Act4State
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.RegionQuest
import com.example.froddom.engine.CombatEngine
import com.example.froddom.domain.QuestState
import com.example.froddom.domain.GraphicsQuality
import com.example.froddom.domain.ScreenOrientation
import com.example.froddom.domain.SealKey
import com.example.froddom.domain.SkillSlot
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette
import kotlinx.coroutines.delay
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.time.TimeSource

@Composable
fun GameScreen(vm: GameViewModel) {
  val state by vm.state.collectAsStateWithLifecycle()
  val engine = vm.engine ?: return

  // Swallow back (incl. accidental edge swipes): close modal → pause → only a second back leaves.
  PlatformBackHandler { if (vm.onBack()) vm.exitToTitle() }
  LaunchedEffect(state.exitArmed) {
    if (state.exitArmed) {
      delay(2500)
      vm.disarmExit()
    }
  }
  LaunchedEffect(vm) { vm.runFrames() }
  LaunchedEffect(engine) { vm.offerCampaignGuide() } // Session 104

  // Session 85: room for every plate, label and damage number of a crowded fight (the default is 8 layouts).
  val tm = rememberTextMeasurer(cacheSize = WORLD_TEXTS)
  val cam = remember { Camera() }
  vm.camera = cam
  val browser = LocalPlatform.current.graphics
  val light = browser != null && vm.settings.graphics.light(browser.touch) // Session 114
  val showFps = vm.settings.showFps
  // Session 8: where the top HUD panels sit (root px), so world labels never draw under them.
  val hudRects = remember { HashMap<String, Rect>() }
  @Composable
  fun Modifier.hud(key: String): Modifier {
    DisposableEffect(key) { onDispose { hudRects.remove(key) } } // Session 102: a button that has gone holds no label off
    return onGloballyPositioned { hudRects[key] = it.boundsInRoot() }
  }

  // Session 85: every touch is noticed on its way down (never consumed), so a menu answers at once though the loop behind it runs slow.
  val noticed = Modifier.pointerInput(vm) { awaitPointerEventScope { while (true) { awaitPointerEvent(PointerEventPass.Initial); vm.stir() } } }
  Box(Modifier.fillMaxSize().background(Palette.Forest).then(noticed)) {
    // The world canvas reads vm.frameTick in the draw phase: it redraws every frame without
    // recomposing anything else.
    // Session 24: in the browser's mouse + keyboard mode the world itself takes clicks (move / attack / talk / loot;
    // hold to steer). Touch play keeps the thumbstick, so the canvas ignores pointers there.
    val worldInput = if (vm.desktopControls) Modifier.pointerInput(Unit) {
      awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = true)
        if (!currentEvent.buttons.isPrimaryPressed && down.type == PointerType.Mouse) return@awaitEachGesture
        vm.pointerDown(cam.toWorld(down.position.x, down.position.y))
        while (true) {
          val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
          if (!c.pressed) break
          vm.pointerDrag(cam.toWorld(c.position.x, c.position.y))
        }
        vm.pointerUp()
      }
    } else Modifier
    // Session 112: the world on a layer of its own, and the HUD on another: a frame of the one no longer goes through every panel, border and label of the other.
    Canvas(Modifier.fillMaxSize().onSizeChanged { vm.meter.canvas = it.toSize() }.graphicsLayer().then(worldInput)) {
      @Suppress("UNUSED_VARIABLE") val tick = vm.frameTick
      val began = if (showFps) TimeSource.Monotonic.markNow() else null
      Thrift.on = light
      cam.follow(engine.pos, engine.world, size, engine.time)
      drawWorld(engine, cam, tm, hudRects.values, shake = vm.settings.screenShake, pick = vm.lootTarget)
      if (began != null) { vm.meter.paint(began.elapsedNow().inWholeMicroseconds / 1000f) }
    }

    if (vm.automapOpen && state.modal == Modal.NONE && !state.paused) AutomapOverlay(vm)

    val moving = state.paused && state.modal == Modal.NONE && vm.movingControls && !vm.desktopControls // Session 116
    if (moving) Box(Modifier.fillMaxSize().background(Color(0x99000000)))

    // Controls & HUD live inside the cutout / gesture-safe area.
    val safe = WindowInsets.safeDrawing.union(WindowInsets.systemGestures)
    val face = remember(engine) { derivedStateOf { vm.frameTick; floor(engine.time * FramePacing.AMBIENT_FPS) / FramePacing.AMBIENT_FPS } } // Session 112: the portrait breathes as every other one does
    BoxWithConstraints(Modifier.fillMaxSize().graphicsLayer().windowInsetsPadding(safe).padding(horizontal = 6.dp, vertical = 4.dp).padding(top = if (showFps) Thrift.METER_ROOM else 0.dp)) {
      val hud = vm.hud
      val steady = hud.steady(0) // Session 112: for all but the hero panel, whose bars change many times a second
      val worldTime = remember(face) { { face.value } }
      // Session 9: a narrow landscape phone (< 720 dp, e.g. 640 × 360 dp) gets smaller panels.
      val compact = maxWidth < COMPACT_HUD_WIDTH
      val narrow = maxWidth < NARROW_MODAL // Session 87: an upright phone
      val desktop = vm.desktopControls
      // Session 116: where the touch controls stand, moved ones too.
      val offsets = vm.controls.of(TouchLayout.upright(maxWidth.value, maxHeight.value))
      val touch = remember(maxWidth, maxHeight, offsets) { TouchLayout.of(maxWidth.value, maxHeight.value, offsets) }
      if (!desktop) {
        val area = touch.stickArea
        FloatingThumbstick(
          onMove = { vm.stick = it },
          modifier = Modifier.align(Alignment.BottomStart).offset(x = area.x.dp).size(area.width.dp, area.height.dp),
          hidden = vm.padActive && !moving,
          rest = { Offset((touch.stick.centerX - area.x).dp.toPx(), (area.bottom - touch.stick.centerY).dp.toPx()) },
        )
        Spacer(Modifier.offset(touch.stick.x.dp, touch.stick.y.dp).size(TouchLayout.STICK_SIZE.dp).spot("touch_stick"))
      }
      // Session 87: upright, the four buttons stand two by two, the purse hangs under the hero panel and the tracker has a line of its own.
      if (narrow) Column(Modifier.align(Alignment.TopStart).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Column(Modifier.weight(1f, fill = false).hud("hero"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            HeroPanel(hud, Modifier.graphicsLayer(), true, worldTime)
            Purse(steady, true)
          }
          UprightButtons(steady, vm.settings.audible, vm.padActive, vm::toggleMute, { vm.openDrawer() }, { vm.openLootFilter() }, vm::pause, Modifier.padding(start = 6.dp).hud("buttons"))
        }
        Spacer(Modifier.height(4.dp))
        CenterTracker(steady, Modifier.hud("tracker"), true, light)
      }
      // Session 36: one Row on every screen, so the tracker gets exactly the gap between the hero panel and the purse.
      else Row(Modifier.align(Alignment.TopStart).fillMaxWidth()) {
        HeroPanel(hud, Modifier.hud("hero").graphicsLayer(), compact, worldTime)
        Box(Modifier.weight(1f).padding(horizontal = if (compact) 4.dp else 8.dp), contentAlignment = Alignment.TopCenter) {
          CenterTracker(steady, Modifier.hud("tracker"), compact, light)
        }
        TopRightButtons(steady, vm.settings.audible, vm.padActive, onMute = vm::toggleMute, onBag = { vm.openDrawer() }, onFilter = { vm.openLootFilter() }, onPause = vm::pause, modifier = Modifier.hud("buttons"), compact = compact)
      }
      Minimap(
        vm, if (compact) 92.dp else 116.dp, if (compact) 54.dp else 84.dp, light,
        Modifier.align(Alignment.TopEnd).padding(top = if (narrow) UPRIGHT_MAP_TOP else if (compact) 84.dp else 52.dp).hud("minimap"),
      )
      val buttons = hud.steady(hud.heroClass.skill(SkillSlot.SKILL_1).rageCost, bars = false)
      if (desktop) DesktopHotkeyBar(vm, buttons, hints = maxWidth >= NARROW_MODAL, Modifier.align(Alignment.BottomCenter), barModifier = Modifier.hud("hotkeys"), interactModifier = Modifier.hud("interact"))
      else ActionCluster(vm, buttons, touch, moving, Modifier.matchParentSize()) { Modifier.hud(it).spot("touch_$it") }
      val chips = if (hud.dangerGap >= CombatEngine.LEVEL_GAP_THRESHOLD || hud.blessing != null) 19.dp else 0.dp
      val hint = vm.shownHint
      // Session 107: a town hint hangs clear of the hero panel and an upright phone's minimap, and the toasts under it.
      if (hint != null) Column(
        Modifier.align(Alignment.TopCenter).padding(top = if (narrow) HINT_TOP_UPRIGHT else HINT_TOP), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        TownHintBanner(vm, hint, narrow, Modifier.hud("hint"))
        Toasts(state.toasts, Modifier)
      }
      else Toasts(state.toasts, Modifier.align(Alignment.TopCenter).padding(top = chips + (if (narrow) UPRIGHT_TOP else 0.dp) + if (hud.bossHpPct != null) (if (hud.bossMods != null) 128.dp else 116.dp) else 78.dp))
      if (moving) MoveControls(touch, { vm.moveControls(touch.upright, it) }, vm::saveControls, { vm.moveControls(touch.upright, ControlOffsets.DEFAULT) }, vm::cancelMoveControls)
    }

    if (showFps) FrameMeterView(vm, if (browser != null) vm.settings.graphics.label else "Native", Modifier.align(Alignment.TopStart).windowInsetsPadding(safe).padding(start = 6.dp, top = 4.dp)) // Session 114

    ZoneBanner(
      state.banner, state.bannerSub, state.bannerId,
      Modifier.align(Alignment.BottomCenter).padding(bottom = if (vm.desktopControls) DESKTOP_BAR_CLEARANCE else 28.dp),
    )

    val dead by remember(vm) { derivedStateOf { vm.hud.dead } } // Session 112: read by itself, or the whole screen would be composed anew with every point of health
    if (dead) {
      Box(Modifier.fillMaxSize().background(Color(0x99300000)), contentAlignment = Alignment.Center) {
        OutlinedTitle("You have fallen", 40)
      }
    }

    vm.heroVersion // a completed star, and the lenses' badges are drawn again
    CompositionLocalProvider(LocalStarChart provides engine.hero.chart) {
      when (state.modal) {
        Modal.DRAWER -> HeroDrawer(vm, state.drawerTab)
        Modal.ELDER -> ElderDialog(vm)
        Modal.MERCHANT -> MerchantDialog(vm)
        Modal.STASH -> StashDialog(vm)
        Modal.BLACKSMITH -> BlacksmithDialog(vm)
        Modal.WAYSTONE -> WaystoneDialog(vm)
        Modal.RIFT -> RiftDialog(vm)
        Modal.STAR_CHART -> StarChartDialog(vm)
        Modal.LOOT_FILTER -> LootFilterDialog(vm)
        Modal.PIP -> PipDialog(vm)
        Modal.JUNIPER -> JuniperDialog(vm)
        Modal.ASTRONOMER -> AstronomerDialog(vm)
        Modal.SUN_LIFT -> SunLiftDialog(vm)
        Modal.CAMPAIGN_GUIDE -> CampaignGuideDialog(vm)
        Modal.ACHIEVEMENTS -> AchievementsDialog(vm)
        Modal.NONE -> Unit
      }
    }
    if (vm.guideOpen && state.modal != Modal.NONE) EndgameGuideDialog(vm) // Session 97
    if (state.paused && state.modal == Modal.NONE && !moving) PauseOverlay(
      state.exitArmed, vm.settings, onSound = vm::setSound, onShake = vm::setScreenShake, onFocus = vm::setPauseOnFocusLoss, onFps = vm::setShowFps, onVolume = vm::setSoundVolume, onOrientation = vm::setOrientation, onGraphics = if (LocalPlatform.current.graphics != null) vm::setGraphics else null, onGuide = vm::openCampaignGuide, hintsSeen = vm.seenTownHints.isNotEmpty(), onResetHints = vm::resetTownHints, onBag = vm::openBagFromPause, onAchievements = { vm.openAchievements(fromDrawer = false) }, onMoveControls = if (vm.desktopControls) null else vm::startMoveControls, onResume = vm::resume, onExit = vm::exitToTitle,
      // Session 43: only the hidden TESTING43 Cat gets the Trap Proving Ground button; everyone else's pause menu is unchanged.
      onProvingGround = if (vm.engine?.hero?.provingGround == true) vm::enterProvingGround else null,
    )
  }
}

@Composable
private fun HeroPanel(hud: HudState, modifier: Modifier, compact: Boolean = false, worldTime: () -> Float) {
  Row(
    modifier.clip(RoundedCornerShape(12.dp)).background(Palette.HudBg).border(2.dp, Palette.Ink, RoundedCornerShape(12.dp)).padding(6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Portrait(hud.heroClass, Modifier.size(50.dp), time = worldTime)
    Spacer(Modifier.width(6.dp))
    Column(Modifier.widthIn(max = if (compact) 124.dp else 150.dp).fillMaxWidth()) {
      Text(
        hud.name, color = Palette.Parchment, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 15.sp,
        lineHeight = 17.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
      )
      Text(
        "Lv ${hud.level} ${hud.heroClass.title}", color = Palette.Gold, fontSize = 11.sp, lineHeight = 13.sp,
        fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
      )
      Spacer(Modifier.height(2.dp))
      StatBar(hud.hp, hud.maxHp, Palette.Blood, "${hud.hp}/${hud.maxHp}", 13)
      Spacer(Modifier.height(2.dp))
      if (hud.usesRage) {
        StatBar(hud.rage, HeroClass.MAX_RAGE, Palette.Rage, "Rage ${hud.rage}/${HeroClass.MAX_RAGE}", 11)
      } else {
        StatBar(hud.mana, hud.maxMana, Palette.Mana, "${hud.mana}/${hud.maxMana}", 11)
      }
      Spacer(Modifier.height(2.dp))
      StatBar(hud.xpPct, 100, Palette.Xp, null, 4)
    }
  }
}

@Composable
fun StatBar(value: Int, max: Int, color: Color, label: String?, heightDp: Int, modifier: Modifier = Modifier) {
  Box(
    modifier.fillMaxWidth().height(heightDp.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFF2A1A10))
      .drawBehind { drawRect(color, size = size.copy(width = size.width * (value.toFloat() / max.coerceAtLeast(1)).coerceIn(0f, 1f))) },
    contentAlignment = Alignment.Center,
  ) {
    if (label != null) {
      Text(
        label, color = Color.White, fontSize = (heightDp - 3).coerceAtLeast(7).sp, lineHeight = (heightDp - 1).sp,
        fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
      )
    }
  }
}

@Composable
fun Portrait(heroClass: HeroClass, modifier: Modifier = Modifier, flourishEvery: Float = 0f, phase: Float = 0f, forceAction: Boolean = false, time: (() -> Float)? = null) {
  // Session 7: the hand-inked sprite, framed head-and-shoulders and breathing; vector art until it loads.
  val crop = PortraitCrop.of(heroClass)
  SpriteFigure(
    SpriteId.of(heroClass), modifier.clip(CircleShape).background(Color(0xFF3B5A2E)).border(2.dp, Palette.Gold, CircleShape),
    feetY = crop.feetY, bodyFraction = crop.bodyFraction, feetX = crop.feetX, phase = phase, flourishEvery = flourishEvery,
    forceAction = forceAction, clock = time,
  ) {
    val r = size.minDimension * 0.22f
    val ink = Stroke(r * 0.12f)
    drawContext.transform.translate(size.width / 2f - r * 0.15f, size.height * 0.5f + r * 2.1f)
    when (heroClass) {
      HeroClass.PALADIN -> drawCatPaladin(r, ink)
      HeroClass.WARLOCK -> drawMoleWarlock(r, ink, 0f)
      HeroClass.TEDDY_GUARDIAN -> drawTeddyGuardian(r, ink, 0f)
      HeroClass.WEASEL_SKIRMISHER -> drawWeaselSkirmisher(r, ink, 0f)
    }
  }
}

/**
 * How a hero's sprite sits in the round [Portrait] badge (save slots, HUD, Hero Sheet): feet at ([feetX], [feetY]) of
 * the badge and the idle body [bodyFraction] of its height, so only the head and shoulders show.
 * Session 22: the weasel's hooded head leans far forward of its feet (about 43 sheet px right of the feet anchor,
 * 125 px above it, on a 158 px body), so the shared crop pushed its face off the right edge and showed the cape
 * instead. Its crop shifts the feet left and down and zooms in slightly, putting the face at about (0.5, 0.42).
 * Session 26: the new 4-frame heroes each get their own crop, measured the same way from the face on the idle frame.
 */
internal data class PortraitCrop(val feetX: Float, val feetY: Float, val bodyFraction: Float) {
  companion object {
    private val CAT = PortraitCrop(feetX = 0.415f, feetY = 1.69f, bodyFraction = 1.5f)
    private val MOLE = PortraitCrop(feetX = 0.23f, feetY = 1.45f, bodyFraction = 1.35f)
    private val BEAR = PortraitCrop(feetX = 0.46f, feetY = 1.755f, bodyFraction = 1.55f)
    private val WEASEL = PortraitCrop(feetX = 0.09f, feetY = 1.62f, bodyFraction = 1.52f)

    fun of(c: HeroClass): PortraitCrop = when (c) {
      HeroClass.PALADIN -> CAT
      HeroClass.WARLOCK -> MOLE
      HeroClass.TEDDY_GUARDIAN -> BEAR
      HeroClass.WEASEL_SKIRMISHER -> WEASEL
    }
  }
}

/** The tracker line once the first two quests are done: whichever of quests 3 and 4 is in play. */
/** Session 8: "Key ✔" once the region's Lair Seal Key is held (the Foundry's is a lever). */
private fun keyMark(hud: HudState, k: SealKey): String = "${if (k == SealKey.WORKS) "Lever" else "Key"} ${if (k in hud.keys) "✔" else "✘"}"

private fun regionLine(hud: HudState): String {
  val f = hud.foundryQuest
  val h = hud.highroadQuest
  return when {
    f.stage == QuestStage.NOT_STARTED || (f.stage == QuestStage.COMPLETE && h.stage == QuestStage.NOT_STARTED) -> "Elder Aldous has a new task"
    f.stage == QuestStage.READY_TO_TURN_IN || h.stage == QuestStage.READY_TO_TURN_IN -> "Return to Elder Aldous!"
    f.stage == QuestStage.ACTIVE ->
      "Foundry ${f.kills}/${RegionQuest.FOUNDRY.requiredKills} · ${keyMark(hud, SealKey.WORKS)} · Foreman ${if (f.bossSlain) "✔" else "✘"}"
    h.stage == QuestStage.ACTIVE ->
      "Highroad ${h.kills}/${RegionQuest.HIGHROAD.requiredKills} · ${keyMark(hud, SealKey.COURT)} · Vane ${if (h.bossSlain) "✔" else "✘"}"
    else -> "Froddom is safe"
  }
}

/** Session 45: the tracker line below Vane's Court: whichever of Quests V to IX is in play. */
private fun act2Line(a: Act2State): String = when {
  a.lantern == QuestStage.NOT_STARTED -> "Pip the Lamplighter needs you"
  a.lantern == QuestStage.ACTIVE -> "Escort Pip · Ambushes ${a.ambushes}/${Act2State.AMBUSHES}"
  listOf(a.lantern, a.galleries, a.halls, a.mycelium, a.vaults, a.throne).any { it == QuestStage.READY_TO_TURN_IN } -> "Return to Pip!"
  a.galleries == QuestStage.NOT_STARTED -> "Pip has a new task"
  a.galleries == QuestStage.ACTIVE -> "Geodes ${a.geodes}/${Act2State.GEODES} · Krag ${if (a.kragSlain) "✔" else "✘"}"
  a.halls == QuestStage.NOT_STARTED -> "Pip has a new task" // Session 79
  a.halls == QuestStage.ACTIVE && a.mycelium == QuestStage.NOT_STARTED -> "Rune-Brakes ${a.brakes}/${Act2State.BRAKES} · Hrungar ${if (a.hrungarSlain) "✔" else "✘"}"
  a.mycelium == QuestStage.NOT_STARTED -> "Pip has a new task"
  a.mycelium == QuestStage.ACTIVE -> "Sluice-Valves ${a.valves}/${Act2State.VALVES}"
  a.vaults == QuestStage.NOT_STARTED -> "Pip has a new task"
  a.vaults == QuestStage.ACTIVE -> if (a.relicKey) "Return to Pip!" else "Hunt Gorrath · Relic Key ✘"
  a.throne == QuestStage.NOT_STARTED -> "Pip has a new task"
  a.throne == QuestStage.ACTIVE -> "Tendrils ${a.tendrils}/${Act2State.TENDRILS} · Vespera ${if (a.vesperaSlain) "✔" else "✘"}"
  a.halls == QuestStage.ACTIVE -> "Rune-Brakes ${a.brakes}/${Act2State.BRAKES} · Hrungar ${if (a.hrungarSlain) "✔" else "✘"}"
  else -> "The Glow-Root shines again"
}

/** Session 60: the tracker line in Act III: Quest X. */
private fun act4Line(a: Act4State): String = when (a.fragments) { // Session 69: Quest XIII
  QuestStage.NOT_STARTED -> "Speak with Astronomer Lyra in the Lee"
  QuestStage.ACTIVE -> "Defeat Star-Seer Aelira ${if (a.aeliraSlain) "✔" else "✘"}"
  QuestStage.READY_TO_TURN_IN -> "Return to Astronomer Lyra!"
  QuestStage.COMPLETE -> when (a.warden) { // Session 70: Quest XIV
    QuestStage.NOT_STARTED -> "Astronomer Lyra has a new task"
    QuestStage.ACTIVE -> "Defeat Lord Malakor ${if (a.malakorSlain) "✔" else "✘"}"
    QuestStage.READY_TO_TURN_IN -> "Return to Astronomer Lyra!"
    QuestStage.COMPLETE -> when (a.crown) { // Session 71: Quest XV
      QuestStage.NOT_STARTED -> "Astronomer Lyra has a new task"
      QuestStage.ACTIVE -> "Defeat Sovereign Aurelion ${if (a.aurelionSlain) "✔" else "✘"}"
      QuestStage.READY_TO_TURN_IN -> "Return to Astronomer Lyra!"
      QuestStage.COMPLETE -> "The heavens are at peace"
    }
  }
}

private fun act3Line(a: Act3State, hold: HoldHud?): String = if (hold != null) (if (hold.held) "Hold the winch! ${hold.pct}%" else "Back to the winch! ${hold.pct}%") else when (a.ascent) {
  QuestStage.NOT_STARTED -> "Speak with Juniper at the Hearth Outpost"
  QuestStage.ACTIVE -> "Sunstone Beacons ${a.beacons}/${Act3State.BEACONS} · Gate Captain ${if (a.captainSlain) "✔" else "✘"}"
  QuestStage.READY_TO_TURN_IN -> "Return to Juniper!"
  QuestStage.COMPLETE -> when (a.chime) { // Session 61: Quest XI
    QuestStage.NOT_STARTED -> "Juniper has a new task"
    QuestStage.ACTIVE -> "Chime-Bells ${a.bells}/${Act3State.BELLS} · Corvus ${if (a.corvusSlain) "✔" else "✘"}"
    QuestStage.READY_TO_TURN_IN -> "Return to Juniper!"
    QuestStage.COMPLETE -> if (a.mews == QuestStage.COMPLETE || a.crown == QuestStage.ACTIVE || a.crown == QuestStage.READY_TO_TURN_IN) crownLine(a) else when (a.mews) { // Session 79: Quest XIII
      QuestStage.NOT_STARTED -> "Juniper has a new task"
      QuestStage.ACTIVE -> "Great Standard ${if (a.coloursStruck) "✔" else "✘"} · Ysolde ${if (a.ysoldeSlain) "✔" else "✘"}"
      else -> "Return to Juniper!"
    }
  }
}

private fun crownLine(a: Act3State): String = when (a.crown) { // Session 65: Quest XIV
  QuestStage.NOT_STARTED -> "Juniper has a new task"
  QuestStage.ACTIVE -> "Defeat Archon Solarius ${if (a.solariusSlain) "✔" else "✘"}"
  QuestStage.READY_TO_TURN_IN -> "Return to Juniper!"
  QuestStage.COMPLETE -> "The Sunstone Throne is empty"
}

@Composable
private fun CenterTracker(hud: HudState, modifier: Modifier, compact: Boolean = false, light: Boolean = false) {
  Column(modifier.widthIn(max = 540.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    val q = hud.quest
    val a = hud.abbeyQuest
    val cw = hud.causewayQuest
    val line = when {
      q.stage == QuestStage.NOT_STARTED -> "Speak with Elder Aldous"
      q.stage == QuestStage.ACTIVE ->
        "Briar ${q.briarKills}/${QuestState.REQUIRED_KILLS} · ${keyMark(hud, SealKey.ROOT_DEN)} · Grimfang ${if (q.grimfangSlain) "✔" else "✘"}"
      q.stage == QuestStage.READY_TO_TURN_IN || a.stage == QuestStage.READY_TO_TURN_IN || cw.stage == QuestStage.READY_TO_TURN_IN ->
        "Return to Elder Aldous!"
      // Session 13: the Causeway bridge quest, while it runs.
      cw.stage == QuestStage.ACTIVE && a.stage == QuestStage.NOT_STARTED ->
        "Causeway ${cw.kills}/${CausewayQuestState.REQUIRED_KILLS} · Vesper ${if (cw.gatekeeperSlain) "✔" else "✘"}"
      a.stage == QuestStage.NOT_STARTED -> "Elder Aldous has a new task"
      a.stage == QuestStage.ACTIVE ->
        "Crypt ${a.cryptKills}/${AbbeyQuestState.REQUIRED_KILLS} · ${keyMark(hud, SealKey.OSSUARY)} · Abbot ${if (a.abbotSlain) "✔" else "✘"}"
      else -> regionLine(hud)
    }.let { if (hud.zone.isDeep) act2Line(hud.act2) else if (hud.zone.isSpire) act3Line(hud.act3, hud.hold) else if (hud.zone.isAstral) act4Line(hud.act4) else it }
    // Session 13: one slim, see-through pill (≈ 65% opaque) so the hero and anything just north of the
    // camera centre stay visible through it. Inside a Rift it shows the tier, modifiers and progress instead.
    val rift = hud.rift
    fun faint(c: Color) = if (light) c.copy(alpha = c.alpha * TRACKER_ALPHA) else c // Session 114: each part by itself, without a layer for the whole
    Column(
      Modifier.graphicsLayer { if (!light) alpha = TRACKER_ALPHA }.clip(RoundedCornerShape(8.dp)).background(faint(Palette.HudBg))
        .padding(horizontal = 8.dp, vertical = 1.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      val title = if (rift?.vision != null) "Vision T${rift.tier} · ${rift.vision}" else if (rift != null) "Rift T${rift.tier} · ${rift.biome}" else hud.place
      val sub = when {
        rift == null -> line
        rift.vision != null -> if (rift.guardianSlain) (if (rift.tier == Apex.TIER) "Aetherion has fallen" else "Star lit") + (if (rift.left > 0) " · ${rift.left} ${if (rift.left == 1) "creature" else "creatures"} left" else " · take the portal home") else "Find ${rift.guardian}"
        rift.guardianSlain -> "Rift closed · take the portal home"
        rift.guardianUp -> "Slay the Rift Guardian!"
        else -> (if (rift.empowered) "✦ " else "") + rift.mods
      }
      // Session 102: one size for both halves, the largest of a few at which the whole line fits the gap.
      val tm = rememberTextMeasurer()
      BoxWithConstraints {
        fun titleStyle(k: Float) = TextStyle(
          fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 11.sp * k, lineHeight = 13.sp, letterSpacing = if (k < 1f) (-0.1).sp else TextUnit.Unspecified,
        )
        val base = LocalTextStyle.current
        fun subStyle(k: Float) = base.merge(TextStyle(fontSize = 10.sp * k, lineHeight = 12.sp, letterSpacing = if (k < 1f) 0.sp else TextUnit.Unspecified))
        val tail = "  ·  $sub"
        val k = remember(title, tail, constraints.maxWidth, base) {
          TRACKER_SIZES.firstOrNull { k ->
            tm.measure(title, base.merge(titleStyle(k)), softWrap = false, maxLines = 1).size.width + tm.measure(tail, subStyle(k), softWrap = false, maxLines = 1).size.width + 2 <= constraints.maxWidth
          } ?: TRACKER_SIZES.last()
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            title, color = faint(if (rift != null) Color(0xFFD9A8FF) else if (hud.town) Palette.Good else Color(0xFFE07A5F)), style = base.merge(titleStyle(k)),
            maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, modifier = if (rift != null) Modifier else Modifier.weight(1f, fill = false),
          )
          Text(
            tail, color = faint(Palette.Parchment), style = subStyle(k), maxLines = 1, softWrap = false,
            // Session 36: the quest line is kept whole and the region's name gives way; in a Rift or a Vision its name is (Session 102).
            overflow = TextOverflow.Ellipsis, modifier = if (rift != null) Modifier.weight(1f, fill = false) else Modifier,
          )
        }
      }
      if (rift != null && rift.vision == null) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 2.dp)) {
          Box(Modifier.width(150.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFF2A1A36))) {
            Box(
              Modifier.fillMaxHeight().fillMaxWidth(rift.progressPct / 100f).clip(RoundedCornerShape(3.dp))
                .background(if (rift.progressPct >= 100) Palette.Gold else Color(0xFFB45CFF)),
            )
          }
          Text(
            " ${rift.progressPct}%", color = Color(0xFFE6C8FF), fontSize = 9.sp, lineHeight = 10.sp, fontWeight = FontWeight.Black,
            maxLines = 1, softWrap = false,
          )
        }
      }
    }
    if (hud.dangerGap >= CombatEngine.LEVEL_GAP_THRESHOLD || hud.blessing != null) {
      Spacer(Modifier.height(3.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        if (hud.dangerGap >= CombatEngine.LEVEL_GAP_THRESHOLD) {
          GlyphText(
            if (compact) "⚠ Under-leveled +${hud.dangerGap}" else "⚠ Danger: Under-leveled (+${hud.dangerGap})", color = Color(0xFFFFB4A8),
            fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xB0581A14)).padding(horizontal = 7.dp, vertical = 2.dp),
          )
        }
        hud.blessing?.let { b ->
          Text(
            "${b.icon} ${b.displayName.removePrefix("Shrine of ")} ${hud.blessingSecs}s", color = Color(b.color), fontSize = 10.sp,
            lineHeight = 12.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Palette.HudBg).padding(horizontal = 7.dp, vertical = 2.dp),
          )
        }
      }
    }
    val boss = hud.bossHpPct
    if (boss != null) {
      Spacer(Modifier.height(4.dp))
      Text(
        hud.bossName.orEmpty(), color = if (hud.bossIsWanderer) StarTeal else if (hud.bossIsRare) Color(0xFFFFD23A) else Color(0xFFFF8C1A), fontFamily = MedievalFont,
        fontWeight = FontWeight.Black, fontSize = 12.sp, lineHeight = 14.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
      )
      if (hud.bossMods != null) {
        Text(
          hud.bossMods, color = Palette.Parchment, fontSize = 9.sp, lineHeight = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1,
          softWrap = false, overflow = TextOverflow.Ellipsis,
        )
      }
      StatBar(boss, 100, if (hud.bossIsWanderer) Color(0xFF2FA89C) else if (hud.bossIsRare) Color(0xFFC89A1A) else Color(0xFF9B3AB0), null, 8, Modifier.widthIn(max = 240.dp))
    }
  }
}

/** Session 13: the zone tracker's opacity, so it never fully hides what is north of the camera centre. */
private const val TRACKER_ALPHA = 0.65f

/** Session 102: the tracker's letters, as shares of their full size. */
private val TRACKER_SIZES = listOf(1f, 0.94f, 0.88f, 0.82f)

/** Below this HUD width the top bar switches to its compact Row layout (Session 9). */
private val COMPACT_HUD_WIDTH = 720.dp

/** Session 87: how far down an upright phone's three top lines reach: the buttons, then the tracker under them, then the minimap. */
private val UPRIGHT_TOP = 60.dp
private val UPRIGHT_MAP_TOP = 126.dp

/** Session 107: how far down a town hint hangs. */
private val HINT_TOP = 82.dp
private val HINT_TOP_UPRIGHT = 186.dp

@Composable
private fun Purse(hud: HudState, compact: Boolean) {
  Box(Modifier.clip(RoundedCornerShape(10.dp)).background(Palette.HudBg).padding(horizontal = 8.dp, vertical = if (compact) 3.dp else 6.dp)) {
    PurseText(hud.gold, hud.shards, if (compact) 12 else 14)
  }
}

/** Session 87: the four buttons of an upright phone, two by two (in one line the pause button was off the screen). */
@Composable
private fun UprightButtons(hud: HudState, sound: Boolean, pad: Boolean, onMute: () -> Unit, onBag: () -> Unit, onFilter: () -> Unit, onPause: () -> Unit, modifier: Modifier) {
  Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      HudIconButton("🎒", if (hud.unspentPoints > 0) "+${hud.unspentPoints}" else null, onBag, pad = PadButton.L3.takeIf { pad })
      HudIconButton("⏸", null, onPause)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      HudIconButton("🔍", if (hud.lootFilterOn) "On" else null, onFilter)
      MuteButton(sound, 44.dp, onMute)
    }
  }
}

@Composable
private fun TopRightButtons(
  hud: HudState, sound: Boolean, pad: Boolean, onMute: () -> Unit, onBag: () -> Unit, onFilter: () -> Unit, onPause: () -> Unit, modifier: Modifier,
  compact: Boolean = false,
) {
  val purse = @Composable { Purse(hud, compact) }
  val buttons = @Composable {
    // Session 14: the Loot Filter pane, badged "On" while it hides anything.
    HudIconButton("🔍", if (hud.lootFilterOn) "On" else null, onFilter)
    HudIconButton("🎒", if (hud.unspentPoints > 0) "+${hud.unspentPoints}" else null, onBag, pad = PadButton.L3.takeIf { pad })
    HudIconButton("⏸", null, onPause)
  }
  if (compact) {
    // Session 14: on compact phones the purse sits above the three buttons, so the tracker keeps its width.
    Column(modifier, horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { buttons() }
      // Session 32: the quick mute shares the purse's line, so the row above keeps its width.
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        purse()
        MuteButton(sound, 26.dp, onMute)
      }
    }
  } else {
    Row(modifier, verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      // Session 32: the quick mute hangs under the purse, so the zone tracker keeps its width.
      Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        purse()
        MuteButton(sound, 28.dp, onMute)
      }
      buttons()
    }
  }
}

/** Session 32: the HUD's quick mute: a speaker with its sound waves, or crossed out. Drawn, so it needs no emoji in the web fonts. */
@Composable
private fun MuteButton(sound: Boolean, height: Dp, onClick: () -> Unit) {
  Canvas(
    Modifier.size(44.dp, height).clip(RoundedCornerShape(10.dp)).background(if (sound) Palette.Leather else Color(0xFF3A2A22))
      .border(2.dp, Palette.Ink, RoundedCornerShape(10.dp))
      .semantics { contentDescription = if (sound) "Mute sound" else "Unmute sound" }
      .focusProperties { canFocus = false }.clickable(onClick = onClick),
  ) {
    val s = minOf(size.height * 0.62f, 24.dp.toPx())
    val l = center.x - s * 0.5f
    val col = if (sound) Palette.Parchment else Palette.ParchmentDark.copy(alpha = 0.8f)
    val speaker = Path().apply {
      moveTo(l, center.y - s * 0.17f); lineTo(l + s * 0.2f, center.y - s * 0.17f); lineTo(l + s * 0.5f, center.y - s * 0.45f)
      lineTo(l + s * 0.5f, center.y + s * 0.45f); lineTo(l + s * 0.2f, center.y + s * 0.17f); lineTo(l, center.y + s * 0.17f); close()
    }
    drawPath(speaker, col)
    val line = s * 0.1f
    if (sound) {
      for (r in listOf(0.22f, 0.42f)) drawArc(
        col, -48f, 96f, false, Offset(l + s * (0.56f - r), center.y - s * r), Size(s * r * 2f, s * r * 2f), style = Stroke(line, cap = StrokeCap.Round),
      )
    } else {
      for (d in listOf(-1f, 1f)) drawLine(Color(0xFFFF6A4A), Offset(l + s * 0.64f, center.y - d * s * 0.2f), Offset(l + s * 1.04f, center.y + d * s * 0.2f), line * 1.2f, StrokeCap.Round)
    }
  }
}

@Composable
private fun HudIconButton(icon: String, badge: String?, onClick: () -> Unit, pad: PadButton? = null) {
  Box(Modifier.size(46.dp)) {
    Box(
      Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(Palette.Leather).border(2.dp, Palette.Ink, RoundedCornerShape(10.dp))
        // Session 30: never keeps the keyboard focus after a click, so no key can press it again mid-fight.
        .focusProperties { canFocus = false }.clickable(onClick = onClick),
      contentAlignment = Alignment.Center,
    ) {
      // Session 44: drawn, not an emoji (the web's emoji fallback font is not always used).
      val glyph = Glyph.of(icon)
      if (glyph != null) GlyphIcon(glyph, Palette.Parchment, 24.dp) else Text(icon, fontSize = 20.sp, maxLines = 1, softWrap = false)
    }
    if (pad != null) Box(Modifier.align(Alignment.TopStart).offset(x = (-3).dp, y = (-3).dp)) { PadBadge(pad, 15.dp) } // Session 112
    if (badge != null) {
      Box(
        Modifier.align(Alignment.BottomEnd).offset(x = 4.dp, y = 4.dp).clip(RoundedCornerShape(8.dp)).background(Palette.Gold)
          .border(1.5.dp, Palette.Ink, RoundedCornerShape(8.dp)).padding(horizontal = 4.dp),
      ) { Text(badge, color = Palette.Ink, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false) }
    }
  }
}

private fun primaryFill(cls: HeroClass) = when (cls) {
  HeroClass.PALADIN -> Color(0xFFC77A1E)
  HeroClass.WARLOCK -> Color(0xFF6A3FB0)
  HeroClass.TEDDY_GUARDIAN -> Color(0xFFB0605A)
  HeroClass.WEASEL_SKIRMISHER -> Color(0xFF7A3E6E)
}

/** Session 24: how far the desktop hotkey bar (and the context button over it) reaches up from the bottom edge. */
private val DESKTOP_BAR_CLEARANCE = 116.dp

/**
 * Session 24 (web, mouse + keyboard): the thumbstick and round skill cluster fold into one slim bar at the bottom centre:
 * the same four skills and the flask (still clickable, with cooldown sweeps), each captioned with its key, plus the
 * drawer hotkeys. The context button ("✋ Talk", "✋ Pick up …") sits just above it with its E / F key.
 */
@Composable
private fun DesktopHotkeyBar(vm: GameViewModel, hud: HudState, hints: Boolean, modifier: Modifier, barModifier: Modifier = Modifier, interactModifier: Modifier = Modifier) {
  val g = vm.engine ?: return
  val cls = hud.heroClass
  val inCombat = !hud.town
  val sweeps = remember(g) { SkillSlot.entries.map { slot -> derivedStateOf { vm.frameTick; g.cooldownFraction(slot) }.let { sweep -> { sweep.value } } } } // Session 112: a button is only drawn again while its own shade moves
  val cd: (SkillSlot) -> () -> Float = { sweeps[it.ordinal] }
  Column(modifier.padding(bottom = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    hud.interactLabel?.let { label ->
      InteractButton(
        label, vm::interact, Modifier.padding(bottom = 6.dp).then(interactModifier), item = hud.interactItem,
        accent = hud.interactAccent?.let { Color(it) }, more = hud.interactMore, keyHint = if (vm.padActive) null else if (hud.interactItem != null) "F" else "E", pad = PadButton.CROSS.takeIf { hud.crossUses }, cycle = hud.lootCycles,
      )
    }
    Row(
      barModifier.clip(RoundedCornerShape(14.dp)).background(Palette.HudBg).border(2.dp, Palette.Ink, RoundedCornerShape(14.dp))
        .padding(horizontal = 8.dp, vertical = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      @Composable
      fun Slot(key: String, action: PadAction, button: @Composable () -> Unit) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          button()
          if (vm.padActive) PadBadges(vm.badges(action), Modifier.padding(top = 2.dp), 15.dp)
          else Text(key, color = Palette.Gold, fontSize = 10.sp, lineHeight = 11.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
        }
      }
      val attack = cls.skill(SkillSlot.ATTACK)
      Slot("Space / 1", PadAction.ATTACK) {
        ActionButton(attack.icon, attack.shortLabel, 46.dp, primaryFill(cls), cd(SkillSlot.ATTACK), enabled = inCombat, onHold = { vm.attackHeld = it })
      }
      val s1 = cls.skill(SkillSlot.SKILL_1)
      Slot("2", PadAction.SKILL_1) {
        ActionButton(
          s1.icon, s1.shortLabel, 46.dp, Color(0xFF8A5A2A), cd(SkillSlot.SKILL_1), enabled = inCombat && hud.rage >= s1.rageCost,
          onPress = { vm.useSkill(SkillSlot.SKILL_1) },
        )
      }
      val s2 = cls.skill(SkillSlot.SKILL_2)
      Slot("3", PadAction.SKILL_2) {
        ActionButton(s2.icon, s2.shortLabel, 46.dp, Color(0xFF2F6A8A), cd(SkillSlot.SKILL_2), enabled = inCombat, onPress = { vm.useSkill(SkillSlot.SKILL_2) })
      }
      val dash = cls.skill(SkillSlot.DASH)
      Slot("4", PadAction.DASH) {
        ActionButton(dash.icon, dash.shortLabel, 46.dp, Color(0xFF3E6B3A), cd(SkillSlot.DASH), onPress = { vm.useSkill(SkillSlot.DASH) })
      }
      Slot("Q", PadAction.FLASK) {
        ActionButton(
          "⚱", "Flask", 46.dp, Color(0xFFA0282A), { 0f }, enabled = hud.flaskCharges > 0, badge = hud.flaskCharges.toString(), pips = hud.flaskCharges to hud.flaskMax,
          onPress = vm::drinkFlask,
        )
      }
      // Session 30: the hero's own way home, and back.
      Slot("T", PadAction.PORTAL) { ActionButton("🌀", "Portal", 46.dp, Color(0xFF2E4F9A), { 0f }, enabled = inCombat, onPress = vm::openTownPortal) }
      // Session 104: in the upright frame of a desktop browser there is no room beside the buttons for these.
      if (hints) Column(Modifier.padding(start = 4.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        (if (vm.padActive) listOf("Left Stick / D-Pad  Move", "Touchpad / L3  Hero & Bag", "R3 / Create  Map", "Options  Pause") else listOf("WASD / click  Move", "I / C  Hero & Bag · K  Passives", "L  Quests · J  Chronicle", "N  Bestiary · M  Map · Esc  Pause")).forEach {
          Text(it, color = Palette.ParchmentDark, fontSize = 10.sp, lineHeight = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
        }
      }
    }
  }
}

@Composable
private fun ActionCluster(vm: GameViewModel, hud: HudState, layout: TouchLayout, moving: Boolean, modifier: Modifier, placed: @Composable (String) -> Modifier) {
  val g = vm.engine ?: return
  val cls = hud.heroClass
  val inCombat = !hud.town
  val sweeps = remember(g) { SkillSlot.entries.map { slot -> derivedStateOf { vm.frameTick; g.cooldownFraction(slot) }.let { sweep -> { sweep.value } } } } // Session 112: a button is only drawn again while its own shade moves
  val cd: (SkillSlot) -> () -> Float = { sweeps[it.ordinal] }
  val primary = primaryFill(cls)
  fun pads(a: PadAction) = if (vm.padActive) vm.badges(a) else emptyList()
  // Session 116: [TouchLayout] says where each of them stands.
  fun size(b: TouchButton) = layout.place(b).size.dp
  Box(modifier) {
    fun at(b: TouchButton) = layout.place(b).let { Modifier.align(Alignment.BottomEnd).offset(x = (-it.right).dp, y = (-it.bottom).dp) }
    val attack = cls.skill(SkillSlot.ATTACK)
    ActionButton(
      attack.icon, attack.shortLabel, size(TouchButton.ATTACK), primary, cd(SkillSlot.ATTACK), at(TouchButton.ATTACK).then(placed("attack")),
      enabled = inCombat, pads = pads(PadAction.ATTACK), onHold = { vm.attackHeld = it },
    )
    val s1 = cls.skill(SkillSlot.SKILL_1)
    ActionButton(
      s1.icon, s1.shortLabel, size(TouchButton.SKILL_1), Color(0xFF8A5A2A), cd(SkillSlot.SKILL_1),
      at(TouchButton.SKILL_1).then(placed("skill1")),
      // The Rage-powered Cyclone greys out until the bear has the Rage to spin.
      enabled = inCombat && hud.rage >= s1.rageCost, pads = pads(PadAction.SKILL_1),
      onPress = { vm.useSkill(SkillSlot.SKILL_1) },
    )
    val s2 = cls.skill(SkillSlot.SKILL_2)
    ActionButton(
      s2.icon, s2.shortLabel, size(TouchButton.SKILL_2), Color(0xFF2F6A8A), cd(SkillSlot.SKILL_2),
      at(TouchButton.SKILL_2).then(placed("skill2")), enabled = inCombat, pads = pads(PadAction.SKILL_2),
      onPress = { vm.useSkill(SkillSlot.SKILL_2) },
    )
    val dash = cls.skill(SkillSlot.DASH)
    ActionButton(
      dash.icon, dash.shortLabel, size(TouchButton.DASH), Color(0xFF3E6B3A), cd(SkillSlot.DASH),
      at(TouchButton.DASH).then(placed("dash")), pads = pads(PadAction.DASH),
      onPress = { vm.useSkill(SkillSlot.DASH) },
    )
    ActionButton(
      "⚱", "Flask", size(TouchButton.FLASK), Color(0xFFA0282A), { 0f },
      at(TouchButton.FLASK).then(placed("flask")),
      enabled = hud.flaskCharges > 0, badge = hud.flaskCharges.toString(), pips = hud.flaskCharges to hud.flaskMax, pads = pads(PadAction.FLASK), onPress = vm::drinkFlask,
    )
    // Session 30: opens the Town Portal, out in the wilds only.
    if (inCombat || moving) {
      ActionButton(
        "🌀", "Portal", size(TouchButton.PORTAL), Color(0xFF2E4F9A), { 0f }, at(TouchButton.PORTAL).then(placed("portal")), pads = pads(PadAction.PORTAL),
        onPress = vm::openTownPortal,
      )
    }
    val label = hud.interactLabel
    if (label != null && !moving) {
      InteractButton(
        label, vm::interact, Modifier.layout { m, c ->
          val p = m.measure(c.copy(minWidth = 0, minHeight = 0))
          val to = layout.interact(p.width / density, p.height / density)
          layout(p.width, p.height) { p.place((to.x * density).roundToInt(), (to.y * density).roundToInt()) }
        }.then(placed("interact")),
        item = hud.interactItem, accent = hud.interactAccent?.let { Color(it) }, more = hud.interactMore, pad = PadButton.CROSS.takeIf { hud.crossUses }, cycle = hud.lootCycles,
      )
    }
  }
}

@Composable
private fun Toasts(toasts: List<Toast>, modifier: Modifier) {
  Column(modifier.widthIn(max = 420.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
    toasts.forEach { t ->
      if (t.heading != null) return@forEach AchievementPopup(t.heading, t.text)
      Box(Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xDD1A1208)).padding(horizontal = 10.dp, vertical = 4.dp)) {
        Text(
          t.text, color = Color(t.color), fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

private val BannerRibbon = Brush.horizontalGradient(listOf(Color.Transparent, Color(0xCC120A06), Color(0xCC120A06), Color.Transparent))

/** Session 85: how many text layouts the world keeps. */
private const val WORLD_TEXTS = 128

@Composable
private fun ZoneBanner(text: String?, sub: String?, id: Long, modifier: Modifier) {
  val alpha = remember { Animatable(0f) }
  LaunchedEffect(id) {
    if (text == null) return@LaunchedEffect
    alpha.snapTo(0f)
    alpha.animateTo(1f, tween(if (sub != null) 700 else 400))
    delay(if (sub != null) 3400 else 1600)
    alpha.animateTo(0f, tween(if (sub != null) 1100 else 700))
  }
  if (text == null || alpha.value <= 0f) return
  if (sub == null) {
    OutlinedTitle(text, 28, modifier, alpha.value)
    return
  }
  // Session 7 Act Intro Banner: a dark ribbon with the Act title and one atmospheric line.
  // Session 96: on an upright phone it takes the whole width, and a long title is set smaller, so it is never cut off at the end.
  BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    val narrow = maxWidth < 480.dp
    val room = if (narrow) maxWidth - 20.dp else maxWidth * 0.78f - 48.dp
    Column(
      Modifier.fillMaxWidth(if (narrow) 1f else 0.78f).graphicsLayer { this.alpha = alpha.value }
        .background(BannerRibbon)
        .padding(vertical = 8.dp, horizontal = if (narrow) 10.dp else 24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      OutlinedTitle(text, (room.value / (text.length * TITLE_EM)).toInt().coerceIn(14, 26))
      Spacer(Modifier.height(2.dp))
      Text(
        sub, color = Palette.Parchment, fontFamily = MedievalFont, fontStyle = FontStyle.Italic, fontSize = 14.sp, lineHeight = 17.sp,
        textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

/** The width of a letter of the medieval face, black, in ems, on the wide side. */
private const val TITLE_EM = 0.56f

/** Big comic title text with a fake ink outline (shadow copies). */
@Composable
fun OutlinedTitle(text: String, sizeSp: Int, modifier: Modifier = Modifier, alpha: Float = 1f, color: Color = Palette.Gold) {
  Box(modifier) {
    for ((dx, dy) in listOf(-2 to -2, 2 to -2, -2 to 2, 2 to 2, 0 to 3)) {
      Text(
        text, Modifier.offset(dx.dp, dy.dp), color = Palette.Ink.copy(alpha = alpha), fontSize = sizeSp.sp, lineHeight = (sizeSp + 6).sp,
        fontFamily = MedievalFont, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false,
      )
    }
    Text(
      text, color = color.copy(alpha = alpha), fontSize = sizeSp.sp, lineHeight = (sizeSp + 6).sp, fontFamily = MedievalFont,
      fontWeight = FontWeight.Black, maxLines = 1, softWrap = false,
    )
  }
}

@Composable
private fun PauseOverlay(
  exitArmed: Boolean, settings: GameSettings, onSound: (Boolean) -> Unit, onShake: (Boolean) -> Unit, onFocus: (Boolean) -> Unit, onFps: (Boolean) -> Unit, onVolume: (Float, Boolean) -> Unit,
  onOrientation: (ScreenOrientation) -> Unit, onGraphics: ((GraphicsQuality) -> Unit)?, onGuide: () -> Unit, hintsSeen: Boolean, onResetHints: () -> Unit, onBag: () -> Unit, onAchievements: () -> Unit, onMoveControls: (() -> Unit)?, onResume: () -> Unit, onExit: () -> Unit,
  onProvingGround: (() -> Unit)? = null,
) {
  BoxWithConstraints(
    Modifier.fillMaxSize().background(Color(0xAA000000)).modalScrim(),
    contentAlignment = Alignment.Center,
  ) {
    val low = maxHeight < 430.dp // Session 104: a phone on its side, where one more row would not fit
    val narrow = maxWidth < NARROW_MODAL
    val tight = maxWidth < 880.dp // Session 111: no room for the hints' button in the top row (Session 115: nor beside the Achievements)
    Column(
      Modifier.clip(RoundedCornerShape(16.dp)).background(Palette.Parchment).border(3.dp, Palette.Ink, RoundedCornerShape(16.dp))
        .padding(horizontal = if (narrow) 14.dp else 28.dp, vertical = if (low) 8.dp else 16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(if (low) 6.dp else 10.dp),
    ) {
      Text("Paused", fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = if (low) 20.sp else 28.sp, lineHeight = if (low) 23.sp else 34.sp, color = Palette.Ink, maxLines = 1, softWrap = false)
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ParchmentButton("Resume", onResume, Modifier.widthIn(min = 110.dp), primary = true)
        ParchmentButton("Hero & Bag", onBag, Modifier.spot("pauseBag")) // Session 111
        if (!narrow) ParchmentButton("? Player Guide", onGuide, Modifier.spot("playerGuide"))
        if (!narrow) ParchmentButton("Achievements", onAchievements, Modifier.spot("pauseAchievements")) // Session 115
        if (!tight) ResetHints(hintsSeen, onResetHints)
      }
      if (narrow) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ParchmentButton("? Player Guide", onGuide, Modifier.spot("playerGuide"))
        ParchmentButton("Achievements", onAchievements, Modifier.spot("pauseAchievements"))
      }
      if (tight && !low) ResetHints(hintsSeen, onResetHints)
      // Session 32: the options, for every hero on this device.
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingToggle("Sound (SFX)", settings.sound, onSound)
        SettingToggle("Screen Shake", settings.screenShake, onShake)
        if (tight && low) ResetHints(hintsSeen, onResetHints)
      }
      val fps = @Composable { SettingToggle("Show FPS", settings.showFps, onFps, Modifier.spot("showFps")) } // Session 114
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingToggle("Pause on Overlay / Focus Loss", settings.pauseOnFocusLoss, onFocus) // Session 101
        if (!narrow) fps()
      }
      val move = @Composable { if (onMoveControls != null) ParchmentButton("Move Controls", onMoveControls, Modifier.spot("moveControls")) } // Session 116
      if (narrow) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { fps(); move() }
      // Session 112: side by side where a phone on its side has no room for another row.
      val turn = @Composable { Choice("Screen Orientation", ScreenOrientation.entries, settings.orientation, narrow || low && onGraphics != null, { it.label }, { "turn${it.name}" }, onOrientation) }
      val finish = @Composable { if (onGraphics != null) Choice("Graphics Quality", GraphicsQuality.entries, settings.graphics, narrow || low, { it.label }, { "gfx${it.name}" }, onGraphics) }
      if (low && onGraphics != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { turn(); finish() } else { turn(); finish() }
      VolumeSlider(settings, onVolume)
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (onProvingGround != null) ParchmentButton("⚙ Trap Proving Ground", onProvingGround)
        if (!narrow) move()
        ParchmentButton("Save & Return to Title", onExit)
        if (!narrow) ApplyGraphics(settings)
      }
      if (narrow) ApplyGraphics(settings)
      if (exitArmed) {
        Text(
          "Swipe back again to return to the title", color = Palette.Leather, fontSize = 12.sp, maxLines = 1, softWrap = false,
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}

/** Session 112: there while the chosen Graphics Quality waits for the page to be loaded again (the hero is saved as it goes). */
@Composable
private fun ApplyGraphics(settings: GameSettings) {
  val switch = LocalPlatform.current.graphics ?: return
  if (switch.waits(settings.graphics)) ParchmentButton("Reload to Apply Graphics", switch.reload, Modifier.spot("gfxReload"), primary = true)
}

/** Session 107: brings the town hints back for the whole account, and says so in its own place: toasts lie under this menu. */
@Composable
private fun ResetHints(seen: Boolean, onReset: () -> Unit) =
  ParchmentButton(if (seen) "Reset First-Time Hints" else "First-Time Hints are On", onReset, Modifier.spot("resetHints"), enabled = seen)

/** Session 104: one of a few (Auto, Landscape or Portrait; Session 112: Auto, High or Performance); under its [title] if [narrow], beside it elsewhere. */
@Composable
private fun <T> Choice(title: String, all: List<T>, now: T, narrow: Boolean, label: (T) -> String, spot: (T) -> String, onChoose: (T) -> Unit) {
  val shape = RoundedCornerShape(10.dp)
  val name = @Composable {
    Text(title, color = Palette.Ink, fontFamily = MedievalFont, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 16.sp, maxLines = 1, softWrap = false)
  }
  val choices = @Composable {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
      all.forEach { o ->
        val on = o == now
        Text(
          label(o), color = if (on) Palette.Ink else Palette.Parchment, fontWeight = FontWeight.Black, fontSize = 12.sp, lineHeight = 15.sp, maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
          modifier = Modifier.spot(spot(o)).clip(RoundedCornerShape(6.dp)).background(if (on) Palette.Gold else Color(0xFF6A5A48)).clickable { onChoose(o) }.widthIn(min = 48.dp).padding(horizontal = 9.dp, vertical = 5.dp),
        )
      }
    }
  }
  val frame = Modifier.clip(shape).background(Palette.ParchmentDark).border(2.dp, Palette.Ink, shape).padding(horizontal = 10.dp, vertical = 5.dp)
  if (narrow) Column(frame, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) { name(); choices() }
  else Row(frame, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { name(); choices() }
}

/** Session 109: what a gamepad turns the volume by. */
private const val VOLUME_NOTCH = 0.05f

/** Session 33: the Sound Volume, 0–100%: tap or drag anywhere along the groove. Greyed while muted, but still settable. */
@Composable
private fun VolumeSlider(settings: GameSettings, onVolume: (Float, Boolean) -> Unit) {
  val shape = RoundedCornerShape(10.dp)
  val change by rememberUpdatedState(onVolume)
  Row(
    Modifier.width(330.dp).clip(shape).background(Palette.ParchmentDark).border(2.dp, Palette.Ink, shape).padding(horizontal = 10.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      "Sound Volume", color = Palette.Ink, fontFamily = MedievalFont, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 16.sp,
      maxLines = 1, softWrap = false,
    )
    val level = settings.volumePercent / 100f
    Canvas(
      Modifier.weight(1f).height(34.dp).spot("volume").padAdjust { change((level + it * VOLUME_NOTCH).coerceIn(0f, 1f), true) }.pointerInput(Unit) {
        val knob = 9.dp.toPx()
        fun at(x: Float) = ((x - knob) / (size.width - 2 * knob)).coerceIn(0f, 1f)
        awaitEachGesture {
          val down = awaitFirstDown()
          down.consume()
          var v = at(down.position.x)
          change(v, false)
          while (true) {
            val p = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
            p.consume()
            if (!p.pressed) break
            v = at(p.position.x)
            change(v, false)
          }
          change(v, true)
        }
      },
    ) {
      val knob = 9.dp.toPx()
      val y = size.height / 2f
      val x = knob + (size.width - 2 * knob) * level
      val end = Offset(size.width - knob, y)
      drawLine(Palette.Ink, Offset(knob, y), end, 10.dp.toPx(), StrokeCap.Round)
      drawLine(Color(0xFF6A5A48), Offset(knob, y), end, 6.dp.toPx(), StrokeCap.Round)
      if (level > 0f) drawLine(if (settings.sound) Palette.Gold else Color(0xFF9A8C74), Offset(knob, y), Offset(x, y), 6.dp.toPx(), StrokeCap.Round)
      drawCircle(Palette.Ink, knob, Offset(x, y))
      drawCircle(if (settings.sound) Palette.Gold else Color(0xFFB5A88E), knob - 2.dp.toPx(), Offset(x, y))
    }
    Text(
      "${settings.volumePercent}%", color = Palette.Ink, fontWeight = FontWeight.Black, fontSize = 12.sp, lineHeight = 15.sp, maxLines = 1, softWrap = false,
      textAlign = TextAlign.End, modifier = Modifier.width(38.dp),
    )
  }
}

/** Session 32: one of the Pause menu's switches: its name and a brass ON / grey OFF tab. */
@Composable
private fun SettingToggle(label: String, on: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
  val shape = RoundedCornerShape(10.dp)
  Row(
    modifier.clip(shape).background(Palette.ParchmentDark).border(2.dp, Palette.Ink, shape).clickable { onChange(!on) }.padding(horizontal = 10.dp, vertical = 7.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      label, color = Palette.Ink, fontFamily = MedievalFont, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 16.sp,
      maxLines = 1, softWrap = false,
    )
    Text(
      if (on) "ON" else "OFF", color = if (on) Palette.Ink else Palette.Parchment, fontWeight = FontWeight.Black, fontSize = 12.sp, lineHeight = 15.sp,
      maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
      modifier = Modifier.width(38.dp).clip(RoundedCornerShape(6.dp)).background(if (on) Palette.Gold else Color(0xFF6A5A48)).padding(vertical = 1.dp),
    )
  }
}
