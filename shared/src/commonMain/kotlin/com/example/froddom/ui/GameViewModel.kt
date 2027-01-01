package com.example.froddom.ui

import com.example.froddom.domain.Act2State
import com.example.froddom.domain.Act3State
import com.example.froddom.domain.Act4State
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.froddom.audio.SoundEngine
import com.example.froddom.data.HeroRepository
import com.example.froddom.domain.Achievement
import com.example.froddom.domain.Deeds
import com.example.froddom.domain.DevPreset
import com.example.froddom.domain.AbbeyQuestState
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.LootFilter
import com.example.froddom.domain.ForgeAction
import com.example.froddom.domain.ControlOffsets
import com.example.froddom.domain.GameSettings
import com.example.froddom.domain.TouchControls
import com.example.froddom.domain.GuidePager
import com.example.froddom.domain.RunePlace
import com.example.froddom.domain.RuneSwap
import com.example.froddom.domain.GraphicsQuality
import com.example.froddom.domain.ScreenOrientation
import com.example.froddom.domain.SeenGuides
import com.example.froddom.domain.TownHint
import com.example.froddom.domain.TownScene
import com.example.froddom.domain.ForgeResult
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.StarterKit
import com.example.froddom.domain.ResetArea
import com.example.froddom.domain.Item
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.QuestState
import com.example.froddom.domain.RegionQuest
import com.example.froddom.domain.SideQuest
import com.example.froddom.domain.RegionQuestState
import com.example.froddom.domain.SaveSlots
import com.example.froddom.domain.RespecPrompt
import com.example.froddom.domain.SharedStash
import com.example.froddom.domain.StashTab
import com.example.froddom.domain.SkillSlot
import com.example.froddom.domain.Slot
import com.example.froddom.domain.Waystone
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.MonsterRank
import com.example.froddom.engine.Breakable
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.GameEvent
import com.example.froddom.engine.LootDrop
import com.example.froddom.engine.Npc
import com.example.froddom.engine.Interaction
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.ShrineKind
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.Zone
import kotlin.math.roundToInt
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

enum class Screen { LOADING, TITLE, CREATION, GAME }

/** Session 14: [LOOT_FILTER] is the Loot Filter pane (from the HUD's 🔍 button or the Bag's filter chip). */
enum class Modal { NONE, ELDER, MERCHANT, DRAWER, STASH, BLACKSMITH, WAYSTONE, RIFT, LOOT_FILTER, PIP, JUNIPER, SUN_LIFT, ASTRONOMER, STAR_CHART, CAMPAIGN_GUIDE, ACHIEVEMENTS }

/** Session 24: the desktop keyboard's game actions (the web maps WASD / arrows, Space / 1–4, E, F, Q, I, C, K, L, J, N and Esc). */
enum class GameKey { UP, DOWN, LEFT, RIGHT, ATTACK, SKILL_1, SKILL_2, DASH, INTERACT, LOOT, FLASK, PORTAL, PACK, HERO_SHEET, PASSIVES, QUESTS, CHRONICLE, BESTIARY, MAP, ESCAPE, CYCLE_LOOT }

/** Session 24: what a desktop mouse click asked for: a foe to attack, someone or something to use, an item to pick up. */
private sealed interface ClickTarget {
  data class Foe(val enemy: Enemy) : ClickTarget
  data class Use(val npc: Npc) : ClickTarget
  data class Smash(val crate: Breakable) : ClickTarget
  data class Loot(val drop: LootDrop) : ClickTarget
}

/** Session 35: [StarTeal] as a toast colour. */
private const val STARLIGHT = 0xFF74F2E4
/** Session 39: Rift Bases. */
private const val RIFT_VIOLET = 0xFFC77DFF

/** The Hero & Bag drawer's tabs. Session 82: [short] is what an upright phone writes on them, so that all five fit on one line. */
enum class DrawerTab(val label: String, val short: String = label) {
  GEAR("Hero & Bag", "Hero"), PASSIVES("Passive Web", "Passives"), QUEST("Quest"), CHRONICLE("Chronicle"), BESTIARY("Bestiary")
}

/** Session 115: with a [heading] it is an achievement's, a card of two lines that stays a little longer. */
data class Toast(val text: String, val color: Long = 0xFFF3E3BC, val id: Long, val heading: String? = null)

/** Screen-level state: which screen, which modal, pause/back guard, and the transient toasts. */
data class AppState(
  val screen: Screen = Screen.LOADING,
  /** The six save slots (null = empty), as last loaded or saved. */
  val slots: List<HeroState?> = List(SaveSlots.COUNT) { null },
  val stash: SharedStash = SharedStash(),
  /** The slot being played, or the empty slot a new hero is being created in. */
  val activeSlot: Int = 0,
  val modal: Modal = Modal.NONE,
  val drawerTab: DrawerTab = DrawerTab.GEAR,
  val paused: Boolean = false,
  val exitArmed: Boolean = false,
  /** Session 14: the Loot Filter pane (Session 115: or the Achievements) was opened from the drawer, so closing it reopens that. */
  val filterFromDrawer: Boolean = false,
  val toasts: List<Toast> = emptyList(),
  val banner: String? = null,
  val bannerId: Long = 0,
  /** Session 7 Act Intro Banners: the atmospheric line under the Act title (null for plain zone banners). */
  val bannerSub: String? = null,
) {
  /** Session 85: the world stands still, behind a menu or the pause overlay: nothing of it needs drawing again. */
  val resting: Boolean get() = paused || modal != Modal.NONE
}

/** Everything the HUD overlay shows; rebuilt every frame but only recomposes when it changes. (Session 112: nothing in it is ever changed in place, so a panel handed an equal one is skipped.) */
@Immutable
data class HudState(
  val name: String = "",
  val heroClass: HeroClass = HeroClass.PALADIN,
  val level: Int = 1,
  val hp: Int = 1,
  val maxHp: Int = 1,
  val mana: Int = 0,
  val maxMana: Int = 1,
  /** Session 6: the Teddy Guardian shows a Stuffing Rage bar (0–100) where the others show mana. */
  val usesRage: Boolean = false,
  val rage: Int = 0,
  val xpPct: Int = 0,
  val gold: Int = 0,
  val shards: Int = 0,
  val flaskCharges: Int = 3,
  /** Session 38: 4 with a "+1 Max Flask Charge" Unique. */
  val flaskMax: Int = 3,
  val unspentPoints: Int = 0,
  /** Session 14: whether the Loot Filter hides anything (the HUD's 🔍 button shows "On"). */
  val lootFilterOn: Boolean = false,
  val interactLabel: String? = null,
  /** Session 24: for a loot pickup, the item's rarity colour (the button's accent) and how many more items are in reach. */
  val interactAccent: Long? = null,
  val interactItem: String? = null,
  val interactMore: Int = 0,
  /** Session 109: whether a gamepad's Cross would do that just now, or strike. */
  val crossUses: Boolean = false,
  /** Session 111: the Cross picks up, and there are several drops for the D-pad to go round. */
  val lootCycles: Boolean = false,
  val zone: Zone = Zone.OAKHAVEN_WATCH,
  /** Session 95: does the hero stand in a town ([com.example.froddom.engine.World.isTown]), and what the tracker calls the place. */
  val town: Boolean = true,
  val place: String = Zone.OAKHAVEN_WATCH.displayName,
  val quest: QuestState = QuestState(),
  val abbeyQuest: AbbeyQuestState = AbbeyQuestState(),
  val bossName: String? = null,
  val bossHpPct: Int? = null,
  /** The tracked foe is a Named Rare champion (gold bar) rather than a boss. */
  val bossIsRare: Boolean = false,
  /** Session 35: the bar shows a Woodland Wanderer (starlight teal). */
  val bossIsWanderer: Boolean = false,
  val bossMods: String? = null,
  val dead: Boolean = false,
  /** Standing on the Paladin's Sanctuary Ward. */
  val warded: Boolean = false,
  val chilled: Boolean = false,
  /** Session 4: quests 3 & 4, Level-Gap danger, and a shrine blessing with its seconds left. */
  /** Session 8: the Lair Seal Keys the hero holds (for the tracker's key marks). */
  val keys: Set<com.example.froddom.domain.SealKey> = emptySet(),
  val foundryQuest: RegionQuestState = RegionQuestState(),
  val highroadQuest: RegionQuestState = RegionQuestState(),
  /** Session 45: Act II progress, for the tracker below Vane's Court. */
  val act2: Act2State = Act2State(),
  val act3: Act3State = Act3State(),
  val act4: Act4State = Act4State(),
  /** Session 89: the Great Sun-Standard's winch while the hero holds it. */
  val hold: HoldHud? = null,
  val dangerGap: Int = 0,
  val blessing: ShrineKind? = null,
  val blessingSecs: Int = 0,
  /** Session 13: the Bridge quest, and the open Rift (tier, biome, modifier tags, 0–100 progress, Guardian up / slain). */
  val causewayQuest: com.example.froddom.domain.CausewayQuestState = com.example.froddom.domain.CausewayQuestState(),
  val rift: RiftHud? = null,
) {
  /**
   * Session 112: the same without the hero's own bars, which change many times a second in a fight and which only the hero panel shows: handed this, the tracker, the purse and the buttons stand still meanwhile.
   * Of the Rage only whether there is [enough] is left. Without [bars] (for the buttons) a boss's health, a blessing's seconds and the winch go too.
   */
  fun steady(enough: Int, bars: Boolean = true): HudState = copy(
    hp = 1, maxHp = 1, mana = 0, maxMana = 1, xpPct = 0, rage = if (rage >= enough) HeroClass.MAX_RAGE else 0,
    bossHpPct = if (bars) bossHpPct else null, blessingSecs = if (bars) blessingSecs else 0, hold = if (bars) hold else null, rift = if (bars) rift else null,
  )
}

/** Session 89: how far the winch has wound, and whether the hero stands by it. */
data class HoldHud(val pct: Int, val held: Boolean)

/** Session 13: what the top-centre tracker shows inside a Shattered Crown Rift. */
data class RiftHud(
  val tier: Int,
  val biome: String,
  val mods: String,
  val empowered: Boolean,
  val progressPct: Int,
  val guardianUp: Boolean,
  val guardianSlain: Boolean,
  /** Session 74: the Vision this is instead of a Rift, and who keeps it. */
  val vision: String? = null,
  val guardian: String = "",
  /** Session 115: the Vision's creatures still standing once its Guardian is down, while slaying them all would earn [Achievement.FULL_CLEAR]. */
  val left: Int = 0,
)

/**
 * Owns the [GameEngine] and drives it from the Compose frame clock ([onFrame], main thread). The
 * canvas re-reads the engine whenever [frameTick] changes; the HUD reads [hud]; screens and modals
 * read [state]. Progress is saved through [HeroRepository] (DataStore on Android, localStorage on the web) whenever the hero changes (throttled) and on exit.
 */
class GameViewModel(
  private val repo: HeroRepository,
  /** Session 32: the platform's sound (silent unless an entry point passes a real one: tests stay quiet). */
  internal val sound: SoundEngine = SoundEngine(),
) : ViewModel() {

  private val _state = MutableStateFlow(AppState())
  val state: StateFlow<AppState> = _state.asStateFlow()

  var engine: GameEngine? = null
    private set

  /** Bumped once per simulated frame; read inside draw lambdas so only the canvas redraws. Session 85: it stands still while the world does ([AppState.resting]). */
  var frameTick by mutableLongStateOf(0L)
    private set
  var hud by mutableStateOf(HudState())
    private set
  /** Bumped when the hero's bag/gear/passives change, so drawers re-read [GameEngine.hero]. */
  var heroVersion by mutableLongStateOf(0L)
    private set

  /** Session 32: the Sound (SFX) and Screen Shake switches (Session 33: and the Sound Volume), shared by every hero and saved the moment they change. */
  var settings by mutableStateOf(GameSettings())
    private set

  /** Session 114: what Show FPS shows. */
  internal val meter = FrameMeter()

  /** Session 112: [settings] are the player's, no longer only the defaults. */
  var settingsLoaded by mutableStateOf(false)
    private set

  fun setSound(on: Boolean) {
    applySettings(settings.copy(sound = on))
    if (on) sound.play(com.example.froddom.engine.SoundCue.COIN) // so the switch is heard to work
  }
  /** Session 33: the HUD's speaker button. */
  fun toggleMute() {
    applySettings(settings.toggleMute())
    sound.play(com.example.froddom.engine.SoundCue.COIN)
  }
  /** Session 33: the volume slider: heard at once while dragging, saved (and sampled) once it is let go ([done]). */
  fun setSoundVolume(v: Float, done: Boolean = true) {
    settings = settings.withVolume(v)
    sound.apply(settings)
    if (!done) return
    saveSettings()
    sound.play(com.example.froddom.engine.SoundCue.COIN)
  }
  /** Session 36: the corner minimap's "−" / "Map" button. */
  fun toggleMinimap() = applySettings(settings.toggleMinimap())
  fun setPauseOnFocusLoss(on: Boolean) = applySettings(settings.copy(pauseOnFocusLoss = on))
  fun setOrientation(o: ScreenOrientation) = applySettings(settings.copy(orientation = o)) // Session 104
  fun setGraphics(q: GraphicsQuality) = applySettings(settings.copy(graphics = q)) // Session 112
  fun setShowFps(on: Boolean) { meter.clear(); applySettings(settings.copy(showFps = on)) } // Session 114

  /** Session 116: Move Controls is open (over the pause), and this is how the controls stand in it; nothing is kept before [saveControls]. */
  private var controlsDraft by mutableStateOf<TouchControls?>(null)
  val movingControls: Boolean get() = controlsDraft != null
  /** Where the touch controls stand now. */
  val controls: TouchControls get() = controlsDraft ?: settings.controls
  fun startMoveControls() { if (_state.value.paused) controlsDraft = settings.controls }
  fun moveControls(upright: Boolean, to: ControlOffsets) { controlsDraft = controlsDraft?.with(upright, to) }
  fun saveControls() { controlsDraft?.let { applySettings(settings.copy(controls = it)) }; controlsDraft = null }
  /** Back to the pause menu, the controls as they were. True if Move Controls was open. */
  fun cancelMoveControls(): Boolean = movingControls.also { controlsDraft = null }

  fun setScreenShake(on: Boolean) = applySettings(settings.copy(screenShake = on))

  private fun applySettings(next: GameSettings) {
    if (next == settings) return
    settings = next
    sound.apply(next)
    saveSettings()
  }

  private fun saveSettings() {
    val now = settings
    viewModelScope.launch { repo.saveSettings(now) }
  }

  override fun onCleared() = sound.release()

  // Touch input, written by the controls.
  var stick: Vec2 = Vec2.ZERO
  var attackHeld = false

  /**
   * Session 24: the browser edition's mouse + keyboard mode. True swaps the thumbstick and the round skill cluster for a
   * compact hotkey bar and lets the world canvas take clicks. The web sets it from the pointer type; Android leaves it off.
   */
  var desktopControls by mutableStateOf(false)

  // ---------------------------------------------------------------- Session 109: a gamepad

  /** The pad was the last thing used: the HUD's hints are its buttons', and the menus show its mark ([PadNav]). */
  var padActive by mutableStateOf(false)
    private set
  val inputMode: InputMode get() = Pad.mode(padActive, desktopControls)
  private var pad = PadState.NEUTRAL
  /** The Cross or R1 is held down and strikes. A press that used something, or answered a menu, never does. */
  private var padAttack = false
  private var padStepHeld = 0f
  /** Session 111: how long Up or Down has been held since it chose a drop, or -1: it walks. */
  private var lootHold = -1f
  /** Where the mark is, for the browser checks. */
  internal var padMark: androidx.compose.ui.geometry.Rect? = null

  /** A new reading of the pad, from either platform. Buttons act as they go down; the sticks and the D-pad are read by [steer] and [padMenuFrame]. */
  fun onPad(next: PadState) {
    val before = pad
    if (next == before) return
    pad = next
    stir()
    val shown = padActive // a menu's mark is only just coming into sight: the press that brings it neither moves it nor taps with it
    if (next.buttons and before.buttons.inv() != 0 || next.left.length > 0f || next.right.length > 0f) padActive = true
    if (!next.held(PadButton.CROSS) && !next.held(PadButton.R1)) padAttack = false
    val step = next.step
    if (step != before.step) {
      padStepHeld = 0f
      if (step != null && shown && inMenu()) PadNav.step(step)
    }
    if (next.buttons and before.buttons.inv() != 0) sound.gesture() // Session 110: a browser that has heard no click or key yet opens its sound now
    val up = next.held(PadButton.UP); val down = next.held(PadButton.DOWN)
    if (!up && !down) lootHold = -1f
    else if (step != null && step.dy != 0 && next.left == Vec2.ZERO && before.move == Vec2.ZERO && !steeredOtherwise() && shownHint == null && !inMenu() && crossUses() && cycleLoot(step.dy)) lootHold = 0f
    for (b in PadButton.entries) if (next.held(b) && !before.held(b)) (shownHint?.let { Pad.answer(b, it.action != null) } ?: (if (mapOverWorld) Pad.overMap(b) else null) ?: Pad.action(b, inMenu()))?.let { if (shown || it != PadAction.CONFIRM) padAction(it) }
    PadNav.wake.trySend(Unit)
  }

  /** The hand is on the glass, the mouse or the keyboard again. */
  fun padSetDown() { padActive = false }

  /** The badges of an action's HUD button: while a town hint is up, the Cross and the Circle are its own, and under the big automap the Circle is the map's. */
  internal fun badges(a: PadAction): List<PadButton> = Pad.badges(a).filter { (shownHint == null || Pad.answer(it, true) == null) && (!mapOverWorld || Pad.overMap(it) == null) }

  private fun inMenu() = !(_state.value.screen == Screen.GAME && canAct())

  private fun padAction(a: PadAction) {
    val st = _state.value
    when (a) {
      PadAction.FOLLOW_HINT -> followHint()
      PadAction.DISMISS_HINT -> dismissHint()
      PadAction.PRIMARY -> if (crossUses()) interact() else padAttack = true
      PadAction.ATTACK -> padAttack = true
      PadAction.SKILL_1 -> useSkill(SkillSlot.SKILL_1)
      PadAction.SKILL_2 -> useSkill(SkillSlot.SKILL_2)
      PadAction.DASH -> useSkill(SkillSlot.DASH)
      PadAction.FLASK -> drinkFlask()
      PadAction.PORTAL -> openTownPortal()
      PadAction.MINIMAP -> showMap(mapView.next)
      PadAction.CLOSE_MAP -> showMap(MapView.CORNER)
      PadAction.PACK -> if (st.screen == Screen.GAME && !st.paused) toggleDrawer(DrawerTab.GEAR)
      PadAction.PAUSE -> if (st.screen == Screen.GAME) escape()
      PadAction.CONFIRM -> PadNav.click()
      PadAction.BACK -> when {
        st.screen == Screen.CREATION -> backToTitle()
        st.screen != Screen.GAME -> Unit
        st.modal != Modal.NONE -> closeModal()
        cancelMoveControls() -> Unit
        else -> resume()
      }
      PadAction.PREVIOUS_TAB, PadAction.NEXT_TAB -> if (st.modal == Modal.DRAWER) {
        val tabs = DrawerTab.entries
        setDrawerTab(tabs[(st.drawerTab.ordinal + (if (a == PadAction.NEXT_TAB) 1 else tabs.size - 1)) % tabs.size])
      }
    }
  }

  /** Would the Cross use or pick up what is beside the hero? Not with a foe at close quarters: there it always strikes. */
  private fun crossUses(): Boolean = engine?.let { g -> g.interaction() != null && g.enemies.none { it.alive && !it.veiled && it.pos.dist(g.pos) < it.type.radius + Pad.FOE_CLOSE } } == true

  private fun cycleLoot(step: Int): Boolean = canAct() && engine?.cycleLoot(step) == true

  /** Session 111: the drop the HUD's button would pick up, where there are several and a pad or a key goes round them: the world draws a cyan border about its name. */
  internal var lootTarget: LootDrop? = null
    private set

  /** One frame of an open menu: a held direction repeats, the right stick scrolls. True while there is more of either to come. */
  internal fun padMenuFrame(dt: Float, density: Float): Boolean {
    val step = pad.step
    if (step != null) {
      val was = padStepHeld
      padStepHeld += dt
      if (padStepHeld >= Pad.REPEAT_AFTER && (was < Pad.REPEAT_AFTER || padStepHeld >= Pad.REPEAT_AFTER + Pad.REPEAT_EVERY)) {
        padStepHeld = Pad.REPEAT_AFTER
        PadNav.step(step)
      }
    }
    val roll = pad.right.y
    if (roll != 0f) PadNav.scroll(roll * dt * SCROLL_DP * density)
    return step != null || roll != 0f
  }

  /** Session 29: the big parchment automap is laid over the world (which plays on beneath it). */
  var automapOpen by mutableStateOf(false)
    private set
  /** The picture the minimap and the big automap share (each fresh cell is painted once). */
  internal val automap = AutomapPicture()
  fun toggleAutomap() {
    automapOpen = !automapOpen && engine != null
  }
  /** Session 111: which of the map's three states is on; the pad goes round them. */
  val mapView: MapView get() = if (automapOpen) MapView.FULL else if (settings.minimap) MapView.CORNER else MapView.HIDDEN
  private val mapOverWorld: Boolean get() = automapOpen && !inMenu()
  private fun showMap(v: MapView) {
    automapOpen = v == MapView.FULL && engine != null
    if (v != MapView.FULL) applySettings(settings.copy(minimap = v == MapView.CORNER))
  }
  /** Session 24: the world camera as last drawn (screen ↔ world for the web's read-only `window.froddom.state()`). */
  internal var camera: Camera? = null
  private val heldKeys = mutableSetOf<GameKey>()
  private var keyAttack = false
  private var mouseHeld = false
  private var walkTo: Vec2? = null
  private var clickTarget: ClickTarget? = null
  /** Seconds left before a click order nobody can reach (behind a wall, across water) is dropped. */
  private var clickTimer = 0f

  private var lastFrameNanos = 0L
  private var lastHero: HeroState? = null
  private var saveCooldown = 0f
  private var toastId = 0L

  /** Session 105: the guides the player has seen, with whichever hero: neither opens by itself again for any of them. (Up here: the load that [init] starts fills it.) */
  var guides by mutableStateOf(SeenGuides())
    private set

  /** Session 107: the [TownHint]s this account has seen, with whichever hero. (Up here for the same reason.) */
  var seenTownHints by mutableStateOf(emptySet<String>())
    private set

  /** Session 115: what the account has done, all its heroes together, with the achievements given for it. */
  var deeds by mutableStateOf(Deeds())
    private set
  /** Achievements earned but not yet told of: that waits until nothing lies over the world. */
  private val untold = ArrayDeque<Achievement>()

  init {
    viewModelScope.launch { SpriteBank.load() }
    reloadSaves()
  }

  /** Reads every slot and the stash (the first run migrates a single-hero save into Slot 1). Session 24: also after Import Saves. */
  fun reloadSaves() {
    viewModelScope.launch {
      val snap = repo.load()
      settings = snap.settings
      settingsLoaded = true
      guides += snap.guides
      seenTownHints = snap.seenTownHints
      noteDeeds(snap.deeds, always = true)
      sound.apply(snap.settings)
      _state.update { it.copy(screen = if (it.screen == Screen.LOADING) Screen.TITLE else it.screen, slots = snap.slots, stash = snap.stash) }
    }
  }

  /** Session 115: adds [more] to the account's deeds, gives what they earn, and keeps both at once. [always]: even if it is nothing new to this session (it may be to the store). */
  private fun noteDeeds(more: Deeds, always: Boolean = false) {
    val (next, fresh) = (deeds + more).settled()
    if (next == deeds && !always) return
    deeds = next
    untold += fresh
    if (next != Deeds()) viewModelScope.launch { repo.saveDeeds(next) }
  }

  /** One popup each, or, when an old account is given a whole row of them, one for all. */
  private fun tellAchievements() {
    if (untold.isEmpty() || _state.value.resting) return
    if (untold.size > MOST_POPUPS) popup("${untold.size} achievements unlocked", "For what your heroes have already done")
    else untold.forEach { popup("Achievement unlocked", it.title) }
    untold.clear()
  }

  private fun popup(heading: String, text: String) {
    toast(text, ACHIEVEMENT_GOLD, heading)
    sound.play(com.example.froddom.engine.SoundCue.LEVEL_UP)
  }

  /** Session 115: the Achievements, over the drawer (and back to it) or from the pause menu, which it closes. */
  fun openAchievements(fromDrawer: Boolean) {
    if (engine == null) return
    releaseAllInput()
    _state.update { it.copy(modal = Modal.ACHIEVEMENTS, filterFromDrawer = fromDrawer) }
    if (!fromDrawer) resume()
  }

  // ---------------------------------------------------------------- navigation

  fun openCreation(slot: Int) = _state.update { it.copy(screen = Screen.CREATION, activeSlot = slot) }
  fun backToTitle() = _state.update { it.copy(screen = Screen.TITLE) }

  fun createHero(rawName: String, heroClass: HeroClass) {
    val slot = _state.value.activeSlot
    if (_state.value.slots[slot] != null) return // never overwrite a hero from the creation screen
    // Session 21: the Weasel Skirmisher starts in a Fang-Dirk and Tunic (StarterKit); the others start bare.
    // Session 43: a hero named TESTING43 is the hidden dev tester (Level 22, fast gear, the Trap Proving Ground); Session 44: any class.
    val profile = HeroProfile.create(rawName, heroClass)
    val hero = (if (DevPreset.isTester(profile)) DevPreset.newHero(profile) else StarterKit.newHero(profile)).copy(saveId = SaveSlots.newId())
    viewModelScope.launch { repo.saveSlot(slot, hero) }
    startGame(slot, hero)
  }

  fun playSlot(slot: Int) {
    val saved = _state.value.slots.getOrNull(slot) ?: return
    // Session 44: a TESTING43 saved below Level 22 (before the preset, or a non-Cat one from v0.43) is rebuilt and saved at once.
    val hero = DevPreset.promote(saved)
    if (hero !== saved) viewModelScope.launch { repo.saveSlot(slot, hero) }
    startGame(slot, hero)
  }

  /** Deletes the hero in [slot] (the title screen asks for confirmation first). The shared stash is kept. */
  fun deleteSlot(slot: Int) {
    _state.update { s -> s.copy(slots = s.slots.toMutableList().also { it[slot] = null }) }
    viewModelScope.launch { repo.deleteSlot(slot) }
  }

  private fun startGame(slot: Int, hero: HeroState) {
    // Session 29: the hero's own maps, with a fresh layout of camps, woods and crates for this session.
    engine = GameEngine(
      hero, com.example.froddom.engine.World(hero.mapSeed), seed = kotlin.random.Random.nextLong(), initialStash = _state.value.stash,
    )
    automapOpen = false
    stashTab = StashTab.PERSONAL_1
    lastFrameNanos = 0L
    clearHint()
    stir()
    stick = Vec2.ZERO
    attackHeld = false
    _state.update {
      it.copy(
        screen = Screen.GAME.also { guideOpen = false; tray = emptySet() }, activeSlot = slot, slots = it.slots.withSlot(slot, hero), modal = Modal.NONE, paused = false,
        exitArmed = false, toasts = emptyList(),
      )
    }
    // Session 60: a hero left in Act II or III wakes in that Act's hub.
    val at = engine!!.zone
    showBanner(at.displayName, when (hero.resumeAt) { Waystone.SUNSTONE_APPROACH -> "The Hearth Outpost"; Waystone.STARFALL_SANCTUM -> "The Astronomer's Lee"; else -> null })
    val name = hero.profile.name
    toast(
      if (at != Zone.OAKHAVEN_WATCH) "Welcome back to ${at.displayName}, $name." else when (hero.quest.stage) {
        QuestStage.NOT_STARTED -> "Welcome to Oakhaven Watch, $name. Elder Aldous wishes to speak with you."
        QuestStage.READY_TO_TURN_IN -> "Welcome back, $name. Elder Aldous awaits your report."
        else -> "Welcome back to Oakhaven Watch, $name."
      },
    )
    heroVersion++
    refreshHud()
  }

  fun exitToTitle() {
    controlsDraft = null
    saveNow()
    stir()
    engine = null
    clearHint()
    _state.update { AppState(screen = Screen.TITLE, slots = it.slots, stash = it.stash, activeSlot = it.activeSlot) }
  }

  // ---------------------------------------------------------------- frame loop

  /** Session 85: a touch or key while the world rests, so what it did shows at once and not at the next slow beat. */
  private val stirred = Channel<Unit>(Channel.CONFLATED)
  fun stir() {
    quiet = 0f
    _idling.value = false // Session 87: full speed from this very moment
    stirred.trySend(Unit)
  }

  /** Session 87: seconds since anything was touched or happened, counted only where the hero is safe. */
  private var quiet = 0f
  private val _idling = MutableStateFlow(false)
  /** Session 87: the hero stands about in a haven: 30 frames a second do ([FramePacing.IDLE_FPS]), and Android lets the panel itself drop to 30 Hz. */
  val idling: StateFlow<Boolean> = _idling.asStateFlow()

  /** Is a thumb, key or mouse steering the hero, or an order they gave still being walked out? */
  private fun steered() = stick.length > 0.05f || attackHeld || keyAttack || mouseHeld || pad.move.length > 0f || padAttack || steeredOtherwise()
  /** By a key, or by an order the mouse gave. */
  private fun steeredOtherwise() = heldKeys.isNotEmpty() || walkTo != null || clickTarget != null

  private fun watchForIdling(g: GameEngine, dt: Float) {
    quiet = if (steered() || !g.tranquil) 0f else quiet + dt
    _idling.value = quiet > FramePacing.IDLE_AFTER
  }

  /** Session 85: the frame loop, for as long as the game is on screen: 60 frames a second at most in play (30 while [idling]), a slow beat behind a menu or the pause overlay. */
  suspend fun runFrames() {
    val limiter = FrameLimiter()
    while (true) {
      if (_state.value.resting) {
        withFrameNanos(::onFrame)
        withTimeoutOrNull(FramePacing.RESTING_MS) { merge(_state.filterNot { it.resting }, stirred.receiveAsFlow()).first() }
      } else {
        val (start, nap) = withFrameNanos {
          limiter.idle = _idling.value
          if (limiter.due(it)) onFrame(it)
          clock.elapsedNow() to limiter.napMs(it)
        }
        val left = nap - (clock.elapsedNow() - start).inWholeMilliseconds
        if (left > 0L) { if (limiter.idle) withTimeoutOrNull(left) { stirred.receive() } else delay(left) }
      }
    }
  }

  private var rested = false

  fun onFrame(nanos: Long) {
    val g = engine ?: return
    val dt = if (lastFrameNanos == 0L) 0f else (nanos - lastFrameNanos) / 1e9f
    lastFrameNanos = nanos
    val s = _state.value
    if (!s.resting) {
      // The first frame after a rest is an ordinary one: the slow beat's long step isn't played.
      val step = FramePacing.step(dt, rested) // Session 114: one step a frame, never longer than MAX_STEP
      val began = if (settings.showFps) clock.elapsedNow() else null
      val (move, attack) = steer(g, step)
      g.update(step, move, attackHeld || keyAttack || padAttack || attack)
      watchForIdling(g, step)
      if (began != null) meter.frame(nanos, (clock.elapsedNow() - began).inWholeMicroseconds / 1000f)
    } else {
      meter.rest()
      quiet = 0f
      _idling.value = false
    }
    rested = s.resting
    var changed = !s.resting
    drainEvents(g)
    watchHints(g, dt)
    while (g.cues.isNotEmpty()) sound.play(g.cues.removeFirst())
    if (g.hero !== lastHero) {
      lastHero = g.hero
      heroVersion++
      noteDeeds(Deeds.of(g.hero))
      changed = true // the world behind a menu may show it (what the Loot Filter hides, a quest-giver's badge)
    }
    if (g.stashDirty) {
      saveNow() // the stash is shared by every slot: never let a transfer sit unsaved
    } else if (g.dirty) {
      saveCooldown -= dt
      if (saveCooldown <= 0f) saveNow()
    }
    expireToasts()
    tellAchievements()
    refreshHud()
    if (changed) frameTick++
  }

  // Session 112: worked out when they change, not every frame.
  private var keysHero: HeroState? = null
  private var sealKeys: Set<com.example.froddom.domain.SealKey> = emptySet()
  private fun keysOf(h: HeroState): Set<com.example.froddom.domain.SealKey> {
    if (h !== keysHero) { keysHero = h; sealKeys = com.example.froddom.domain.SealKey.entries.filter { h.hasKey(it) }.toSet() }
    return sealKeys
  }
  private var modsPlan: com.example.froddom.domain.RiftPlan? = null
  private var modsLine = ""
  private fun modsOf(plan: com.example.froddom.domain.RiftPlan): String {
    if (plan !== modsPlan) { modsPlan = plan; modsLine = plan.modifiers.joinToString(" · ") { it.shortAt(plan.power) }.ifEmpty { "No modifiers" } }
    return modsLine
  }

  private fun refreshHud() {
    val g = engine ?: return
    val h = g.hero
    val boss = g.engagedBoss()
    val interaction = g.interaction()
    val crossed = padActive && shownHint == null && crossUses()
    val several = (interaction as? Interaction.PickUp)?.takeIf { it.more > 0 }
    lootTarget = several?.drop?.takeIf { crossed || g.lootPick != null }
    hud = HudState(
      keys = keysOf(h),
      name = h.profile.name,
      heroClass = h.heroClass,
      level = h.level,
      hp = g.hp.roundToInt(),
      maxHp = g.stats.maxHp,
      mana = g.mana.roundToInt(),
      maxMana = g.stats.maxMana,
      usesRage = h.heroClass.usesRage,
      rage = g.rage.roundToInt(),
      xpPct = (h.xp * 100 / h.xpToNext.coerceAtLeast(1)),
      gold = h.gold,
      shards = h.forgeShards,
      flaskCharges = h.flask.charges,
      flaskMax = h.maxFlask,
      unspentPoints = h.unspentPoints,
      lootFilterOn = h.lootFilter.active,
      interactLabel = interaction?.label,
      interactAccent = (interaction as? Interaction.PickUp)?.drop?.item?.let { if (it.isRareBase) STARLIGHT else if (it.isRiftBase) RIFT_VIOLET else it.rune?.color ?: it.rarity.color },
      interactItem = (interaction as? Interaction.PickUp)?.drop?.item?.let { if (it.isRareBase || it.isRiftBase) "✦ ${it.name}" else it.name },
      interactMore = (interaction as? Interaction.PickUp)?.more ?: 0,
      crossUses = crossed,
      lootCycles = crossed && several != null,
      zone = g.zone,
      town = g.inTown,
      place = g.world.townName(g.pos) ?: g.zone.displayName,
      quest = h.quest,
      abbeyQuest = h.abbeyQuest,
      // Session 39: Vane's boss bar names his phase ("Warded" while the Acolytes' Blight-Shield holds).
      bossName = boss?.let { b ->
        if (b.type == com.example.froddom.engine.EnemyType.INQUISITOR_VANE && !b.riftGuardian) {
          "${b.displayName} · " + (if (b.wardUp) "Warded" else "Phase ${g.vanePhase(b)}")
        } else b.displayName
      },
      bossHpPct = boss?.let { (it.hp * 100 / it.maxHp).roundToInt().coerceAtLeast(1) },
      bossIsRare = boss?.rank == MonsterRank.RARE,
      bossIsWanderer = boss?.isWanderer == true,
      bossMods = boss?.takeIf { it.mods.isNotEmpty() }?.mods?.joinToString(" · ") { it.displayName },
      dead = g.heroDead,
      warded = g.inWard(),
      chilled = g.chilled,
      foundryQuest = h.foundryQuest,
      highroadQuest = h.highroadQuest,
      act2 = h.act2,
      act3 = h.act3,
      hold = g.standardHold?.let { HoldHud((it.progress * 100).toInt(), it.held) },
      act4 = h.act4,
      dangerGap = g.dangerGap(),
      blessing = g.blessing,
      blessingSecs = kotlin.math.ceil(g.blessingTimer).toInt(),
      causewayQuest = h.causewayQuest,
      rift = g.riftRun?.let { r ->
        RiftHud(
          r.plan.tier, r.plan.biome.displayName, modsOf(r.plan), r.plan.empowered,
          r.progressPct, r.guardianSpawned && !r.guardianSlain, r.guardianSlain,
        )
      } ?: g.visionRun?.let { r ->
        RiftHud(r.plan.tier, r.vision.biome.displayName, "", false, 0, !r.guardianSlain, r.guardianSlain, r.vision.name, r.vision.guardian.displayName,
          left = if (r.guardianSlain && r.plan.tier >= Achievement.CLEAR_TIER && Achievement.FULL_CLEAR.name !in deeds.unlocked) g.visionLeft else 0)
      },
    )
  }

  private fun drainEvents(g: GameEngine) {
    while (g.events.isNotEmpty()) {
      when (val e = g.events.removeFirst()) {
        is GameEvent.LevelUp -> toast("Level ${e.level}! +1 Passive Point", 0xFFFFC53D)
        is GameEvent.ZoneEntered -> {
          showBanner(e.zone.displayName)
          val gap = e.zone.levels.first - g.hero.level
          if (!e.zone.safe && gap >= com.example.froddom.engine.CombatEngine.LEVEL_GAP_THRESHOLD) {
            toast("Danger: ${e.zone.displayName} is Lv ${e.zone.levels.first}+. You are Lv ${g.hero.level}.", 0xFFE0453A)
          }
        }
        is GameEvent.ActIntro -> showBanner(e.act.bannerTitle, e.act.bannerLine)
        is GameEvent.Banner -> showBanner(e.title, e.sub)
        is GameEvent.Toast -> toast(e.text)
        is GameEvent.LootPicked ->
          if (e.item.isRareBase) toast("✦ Rare Base: ${e.item.name}", STARLIGHT)
          else if (e.item.isRiftBase) toast("✦ Rift Base: ${e.item.name}", RIFT_VIOLET) else toast("Picked up ${e.item.name}", e.item.rune?.color ?: e.item.rarity.color)
        is GameEvent.Feat -> noteDeeds(Deeds.feat(e.achievement))
        is GameEvent.Starlight -> toast(e.text, e.tint ?: if (e.rift) RIFT_VIOLET else STARLIGHT)
        is GameEvent.BestiaryPage -> toast("Bestiary: a page on the ${e.type.displayName.substringBefore(',')} is inked in.", 0xFFE8C9A0)
        is GameEvent.OpenNpc -> {
          stick = Vec2.ZERO
          attackHeld = false
          padAttack = false
          val modal = when (e.kind) {
            NpcKind.ELDER -> Modal.ELDER
            NpcKind.QUARTERMASTER -> Modal.MERCHANT
            NpcKind.STASH -> Modal.STASH
            NpcKind.BLACKSMITH -> Modal.BLACKSMITH
            NpcKind.WAYSTONE -> Modal.WAYSTONE
            NpcKind.RIFT_STONE -> Modal.RIFT
            NpcKind.ASTROLABE -> Modal.STAR_CHART
            NpcKind.PIP -> Modal.PIP
            NpcKind.JUNIPER -> Modal.JUNIPER
            NpcKind.SUNSTONE_LIFT -> Modal.SUN_LIFT
            NpcKind.ASTRONOMER -> Modal.ASTRONOMER
            else -> null
          }
          forgeAtBench = modal == Modal.BLACKSMITH && hint == TownHint.WHITE_GEAR_TRANSMUTE
          if (modal != null) _state.update { it.copy(modal = modal) }
          // Session 97: the endgame guide shows itself once, at the first station that is past Aurelion.
          val g = engine
          if (g != null && (modal == Modal.STAR_CHART || modal == Modal.RIFT) && com.example.froddom.domain.StarChart.awake(g.hero) && !guides.endgame) showGuide()
        }
        GameEvent.HeroDied -> toast(
          when (engine?.wakeHub) { // Session 61: each Act's own fire
            Waystone.DEEPDELVE -> "You have fallen... The Lantern-Hold's fire calls you back."
            Waystone.SUNSTONE_APPROACH -> "You have fallen... The Hearth Outpost's fire calls you back."
            Waystone.STARFALL_SANCTUM -> "You have fallen... Astronomer Lyra's fire calls you back."
            else -> "You have fallen... Oakhaven's fire calls you back."
          }, 0xFFE0453A,
        )
        is GameEvent.BossSlain -> toast("${e.type.displayName} is slain!", 0xFFFF8C1A)
        is GameEvent.ChampionSlain -> toast("Champion slain: ${e.name}!", 0xFFFFD23A)
        is GameEvent.WaystoneAttuned -> toast("Ancient Waystone attuned: ${e.waystone.displayName}", 0xFF7FE6FF)
        is GameEvent.SealKeyClaimed -> toast("${e.key.icon} ${e.key.displayName} claimed: the lair door yields!", 0xFFFFD23A)
        is GameEvent.QuestToken -> if (e.accepted && e.progress >= e.quest.target) toast("${e.quest.title}: all ${e.quest.target} found. Return to ${e.quest.giver.displayName}.", 0xFF8FD16A)
      }
    }
  }

  // ---------------------------------------------------------------- Session 24: keyboard & mouse (web)

  /** A key went down or up. Movement and attack are held; everything else fires once per press ([repeat] presses are ignored). */
  fun onKey(key: GameKey, down: Boolean, repeat: Boolean = false) {
    stir()
    if (down) padSetDown()
    when (key) {
      GameKey.UP, GameKey.DOWN, GameKey.LEFT, GameKey.RIGHT -> {
        if (down) { heldKeys += key; cancelClickOrder() } else heldKeys -= key
        return
      }
      GameKey.ATTACK -> { keyAttack = down && canAct(); return }
      else -> Unit
    }
    if (!down || repeat || _state.value.screen != Screen.GAME) return
    when (key) {
      GameKey.SKILL_1 -> useSkill(SkillSlot.SKILL_1)
      GameKey.SKILL_2 -> useSkill(SkillSlot.SKILL_2)
      GameKey.DASH -> useSkill(SkillSlot.DASH)
      GameKey.INTERACT -> interact()
      GameKey.LOOT -> if (canAct() && engine?.interaction() is Interaction.PickUp) interact()
      GameKey.FLASK -> drinkFlask()
      GameKey.PORTAL -> openTownPortal()
      GameKey.PACK, GameKey.HERO_SHEET -> toggleDrawer(DrawerTab.GEAR)
      GameKey.PASSIVES -> toggleDrawer(DrawerTab.PASSIVES)
      GameKey.QUESTS -> toggleDrawer(DrawerTab.QUEST)
      GameKey.CHRONICLE -> toggleDrawer(DrawerTab.CHRONICLE)
      GameKey.BESTIARY -> toggleDrawer(DrawerTab.BESTIARY)
      // Session 111: Tab goes round the drops in reach; with nothing to choose it is the map's, as before.
      GameKey.CYCLE_LOOT -> if (!cycleLoot(1)) onKey(GameKey.MAP, down = true)
      GameKey.MAP -> if (_state.value.modal == Modal.NONE && !_state.value.paused) toggleAutomap()
      GameKey.ESCAPE -> escape()
      else -> Unit
    }
  }

  /** Esc closes the open dialog, else toggles the pause menu (its Exit button leaves to the title). */
  private fun escape() {
    val st = _state.value
    when {
      st.modal != Modal.NONE -> closeModal()
      cancelMoveControls() -> Unit
      st.paused -> resume()
      automapOpen -> toggleAutomap()
      else -> pause()
    }
  }

  /** Drops every held key and mouse order (the browser tab lost focus, so the key-ups may never arrive). */
  fun releaseAllInput() {
    heldKeys.clear()
    keyAttack = false
    padAttack = false
    mouseHeld = false
    stick = Vec2.ZERO
    attackHeld = false
    cancelClickOrder()
  }

  private fun toggleDrawer(tab: DrawerTab) {
    val st = _state.value
    when {
      st.modal == Modal.DRAWER && st.drawerTab == tab -> closeModal()
      st.modal == Modal.NONE || st.modal == Modal.DRAWER -> openDrawer(tab)
    }
  }

  /**
   * Desktop mouse press at world point [at]: on a foe, walk into reach and attack it until it falls; on an NPC, portal,
   * chest or shrine, walk up and use it; on shown gear, walk over and pick it up; otherwise walk there.
   */
  fun pointerDown(at: Vec2) {
    val g = engine ?: return
    if (!canAct()) return
    mouseHeld = true
    clickTimer = CLICK_ORDER_SECONDS
    walkTo = null
    val foe = g.enemies.filter { it.alive && !it.veiled && it.pos.dist(at) < it.type.radius + 0.55f }.minByOrNull { it.pos.dist(at) }
    val drop = g.drops.filter { it.item != null && g.lootVisible(it) && it.pos.dist(at) < 0.9f }.minByOrNull { it.pos.dist(at) }
    val npc = g.world.npcs.filter { it.pos.dist(at) < 1.3f }.minByOrNull { it.pos.dist(at) }
    // Session 27: a crate or barrel (its art stands a little above its footing).
    val crate = g.world.breakables.filter { !it.broken && (it.pos + Vec2(0f, -0.35f)).dist(at) < 0.75f }.minByOrNull { it.pos.dist(at) }
    if (foe == null && drop != null) g.forgetLootPick() // the one clicked on is meant now
    clickTarget = when {
      foe != null -> ClickTarget.Foe(foe)
      drop != null -> ClickTarget.Loot(drop)
      npc != null -> ClickTarget.Use(npc)
      crate != null -> ClickTarget.Smash(crate)
      else -> null
    }
    if (clickTarget == null) walkTo = at
  }

  /** The held mouse moved: a plain walk follows the cursor (hold to steer). */
  fun pointerDrag(at: Vec2) {
    if (mouseHeld && clickTarget == null && canAct()) {
      walkTo = at
      clickTimer = CLICK_ORDER_SECONDS
    }
  }

  fun pointerUp() { mouseHeld = false }

  private fun cancelClickOrder() {
    walkTo = null
    clickTarget = null
  }

  /** The frame's movement and extra attack input: thumbstick, then keys, then the mouse's standing order. */
  private fun steer(g: GameEngine, dt: Float): Pair<Vec2, Boolean> {
    if (stick.length > 0.05f) { cancelClickOrder(); return stick to false }
    pad.move.let {
      if (it.length > 0f) {
        cancelClickOrder()
        if (lootHold in 0f..Pad.LOOT_HOLD && it.x == 0f && pad.left == Vec2.ZERO) { lootHold += dt; return Vec2.ZERO to false } // Session 111: it chose a drop
        lootHold = -1f
        return it to false
      }
    }
    val keys = Vec2(
      (if (GameKey.RIGHT in heldKeys) 1f else 0f) - (if (GameKey.LEFT in heldKeys) 1f else 0f),
      (if (GameKey.DOWN in heldKeys) 1f else 0f) - (if (GameKey.UP in heldKeys) 1f else 0f),
    )
    if (keys.length > 0f) return keys.normalized() to false
    clickTimer -= dt
    if (clickTimer <= 0f || g.heroDead) { cancelClickOrder(); return Vec2.ZERO to false }
    fun toward(p: Vec2) = (p - g.pos).normalized()
    return when (val t = clickTarget) {
      is ClickTarget.Foe -> {
        val e = t.enemy
        if (!e.alive || e.veiled) { cancelClickOrder(); Vec2.ZERO to false }
        else {
          val reach = if (g.hero.heroClass.isCaster) CASTER_CLICK_REACH else e.type.radius + MELEE_CLICK_REACH
          if (g.pos.dist(e.pos) <= reach) {
            clickTimer = CLICK_ORDER_SECONDS // trading blows never times out; a chase that gets nowhere (a wall, water) does
            Vec2.ZERO to true
          } else toward(e.pos) to false
        }
      }
      is ClickTarget.Loot -> when {
        t.drop !in g.drops -> { cancelClickOrder(); Vec2.ZERO to false }
        (g.interaction() as? Interaction.PickUp)?.drop === t.drop -> { cancelClickOrder(); interact(); Vec2.ZERO to false }
        else -> toward(t.drop.pos) to false
      }
      is ClickTarget.Use -> when {
        (g.interaction() as? Interaction.WithNpc)?.npc == t.npc -> { cancelClickOrder(); interact(); Vec2.ZERO to false }
        else -> toward(t.npc.pos) to false
      }
      is ClickTarget.Smash -> {
        val b = t.crate
        when {
          b.broken -> { cancelClickOrder(); Vec2.ZERO to false }
          g.pos.dist(b.pos) <= (if (g.hero.heroClass.isCaster) GameEngine.CRATE_AIM_RANGE - 1f else CRATE_CLICK_REACH) -> Vec2.ZERO to true
          else -> toward(b.pos) to false
        }
      }
      null -> {
        val dest = walkTo
        when {
          dest == null -> Vec2.ZERO to false
          g.pos.dist(dest) < 0.2f -> { if (!mouseHeld) walkTo = null; Vec2.ZERO to false }
          else -> toward(dest) to false
        }
      }
    }
  }

  // ---------------------------------------------------------------- controls

  fun useSkill(slot: SkillSlot) { if (canAct()) engine?.useSkill(slot) }
  fun drinkFlask() { if (canAct()) engine?.drinkFlask() }
  fun openTownPortal() { if (canAct()) engine?.openTownPortal() }
  fun interact() { if (canAct()) engine?.interact() }
  private fun canAct() = _state.value.let { !it.paused && it.modal == Modal.NONE }

  fun openDrawer(tab: DrawerTab = _state.value.drawerTab) {
    stick = Vec2.ZERO
    attackHeld = false
    _state.update { it.copy(modal = Modal.DRAWER, drawerTab = tab) }
  }

  /** Session 111: the pause menu's Hero & Bag. Closing it plays on. */
  fun openBagFromPause() {
    if (engine == null) return
    openDrawer(DrawerTab.GEAR)
    resume()
  }

  fun setDrawerTab(tab: DrawerTab) = _state.update { it.copy(drawerTab = tab) }

  /** Session 97: the endgame guide lies over the Rift Stone's or the Astrolabe's dialog, and closes first. */
  var guideOpen by mutableStateOf(false)
    private set
  fun showGuide() { guidePager = GuidePager(GuidePager.ENDGAME); guideOpen = true; engine?.guideSeen(); seen(SeenGuides(endgame = true)) }

  private fun seen(guide: SeenGuides) {
    if (guides + guide == guides) return
    guides += guide
    viewModelScope.launch { repo.saveGuides(guides) }
  }

  /** Session 104: the page the open guide is at, the endgame's or the new player's: only one of them can be up. */
  var guidePager by mutableStateOf(GuidePager(GuidePager.ENDGAME))
    private set
  fun guideNext() { guidePager = guidePager.next() }
  fun guideBack() { guidePager = guidePager.back() }
  /** How far the open page's words run past their room, in pixels: 0 on every screen the game is made for (the browser checks read it). */
  internal var guideOverflow = 0

  /** Session 104: the new player's guide, from the pause menu's "?" or by itself. The world rests behind it. */
  fun openCampaignGuide() {
    if (engine == null) return
    releaseAllInput()
    guidePager = GuidePager(GuidePager.CAMPAIGN)
    _state.update { it.copy(modal = Modal.CAMPAIGN_GUIDE) }
  }
  /** The game has come on screen: a player who hasn't seen that guide is shown it, once. */
  fun offerCampaignGuide() {
    if (engine == null) return
    if (!guides.campaign && _state.value.modal == Modal.NONE) openCampaignGuide()
  }

  // ---------------------------------------------------------------- Session 107: the first-time town hints

  /** The one hint on show, or null. It stays until it is answered, no longer fits, or the hero leaves town. */
  var hint by mutableStateOf<TownHint?>(null)
    private set
  /** Seconds before another may show: two never swap places under a thumb. */
  private var hintWait = HINT_GAP
  private var lastScene: TownScene? = null
  /** The forge opens at its Orb Bench, with the white piece laid on it. */
  internal var forgeAtBench = false
    private set

  /** Session 110: the [hint] if its banner is on screen, over the open world. */
  val shownHint: TownHint? get() = hint?.takeIf { canAct() && !automapOpen && !hud.dead }

  private fun clearHint() { hint = null; hintWait = HINT_GAP; lastScene = null }
  private fun sceneOf(g: GameEngine) = TownScene(g.hero, g.inTown && !g.heroDead, g.shopStock, g.stash)

  private fun watchHints(g: GameEngine, dt: Float) {
    val s = _state.value
    // Going there unprompted is an answer too.
    hint?.let { if (placeOf(it, s)) hintSeen(it) }
    if (s.resting || TownHint.entries.all { it.name in seenTownHints }) return
    val scene = sceneOf(g)
    if (!scene.inTown) { if (hint != null || lastScene != null) clearHint(); return }
    if (hintWait > 0f) { hintWait -= dt; return }
    if (lastScene?.let { it.hero === scene.hero && it.stock === scene.stock && it.shared === scene.shared } == true) return
    lastScene = scene
    val now = hint
    if (now == null) hint = TownHint.next(scene, seenTownHints) else if (!now.due(scene)) clearHint()
  }

  /** Is what [h] points to open? */
  private fun placeOf(h: TownHint, s: AppState): Boolean = when (h) {
    TownHint.UNSPENT_PASSIVES -> s.modal == Modal.DRAWER && s.drawerTab == DrawerTab.PASSIVES
    TownHint.UNEQUIPPED_BAG_GEAR -> s.modal == Modal.DRAWER && s.drawerTab == DrawerTab.GEAR
    TownHint.AFFORDABLE_MERCHANT_SLOT -> s.modal == Modal.MERCHANT
    TownHint.WHITE_GEAR_TRANSMUTE -> s.modal == Modal.BLACKSMITH
    TownHint.FIRST_RIFT_READY -> s.modal == Modal.RIFT
  }

  private fun hintSeen(h: TownHint) {
    clearHint()
    seenTownHints = seenTownHints + h.name
    val seen = seenTownHints
    viewModelScope.launch { repo.saveTownHints(seen) }
  }

  fun hintText(h: TownHint): String = engine?.let { g ->
    h.text(sceneOf(g), g.keeper(if (h == TownHint.WHITE_GEAR_TRANSMUTE) NpcKind.BLACKSMITH else NpcKind.QUARTERMASTER).keeperName)
  }.orEmpty()

  /** "Got It". */
  fun dismissHint() { hint?.let(::hintSeen) }

  /** The banner's other button: straight to what it speaks of. */
  fun followHint() {
    val h = hint ?: return
    if (!canAct() || engine?.inTown != true) return
    hintSeen(h)
    releaseAllInput()
    forgeAtBench = h == TownHint.WHITE_GEAR_TRANSMUTE
    when (h) {
      TownHint.UNSPENT_PASSIVES -> openDrawer(DrawerTab.PASSIVES)
      TownHint.UNEQUIPPED_BAG_GEAR -> openDrawer(DrawerTab.GEAR)
      TownHint.AFFORDABLE_MERCHANT_SLOT -> _state.update { it.copy(modal = Modal.MERCHANT) }
      TownHint.WHITE_GEAR_TRANSMUTE -> _state.update { it.copy(modal = Modal.BLACKSMITH) }
      TownHint.FIRST_RIFT_READY -> Unit
    }
  }

  /** The pause menu's "Reset First-Time Hints": every one may show again, for every hero. */
  fun resetTownHints() {
    clearHint()
    seenTownHints = emptySet()
    viewModelScope.launch { repo.saveTownHints(emptySet()) }
  }

  /** Session 97: the Star-Offerings set in the Astrolabe's tray. Nothing is used up before the Vision opens. */
  var tray by mutableStateOf<Set<com.example.froddom.domain.StarOffering>>(emptySet())
    private set
  /** Session 103: into the Celestial Apex with a key and what is in the tray. */
  fun openApex() {
    val g = engine ?: return
    if (g.openApex(trayOf(g.hero))) {
      tray = emptySet()
      _state.update { it.copy(modal = Modal.NONE) }
      saveNow()
    }
    drainEvents(g)
  }
  fun synthesizeApexKey() { if (engine?.synthesizeApexKey() == true) { heroVersion++; saveNow() } }

  /** Those of them the hero still has. */
  fun trayOf(hero: HeroState): Set<com.example.froddom.domain.StarOffering> = tray.filterTo(LinkedHashSet()) { hero.offerings(it) > 0 }
  /** Into the tray, or out of it again. A full tray takes no more. */
  fun toggleOffering(o: com.example.froddom.domain.StarOffering) {
    val hero = engine?.hero ?: return
    val now = trayOf(hero)
    tray = if (o in now) now - o else if (hero.offerings(o) > 0 && now.size < com.example.froddom.domain.StarOffering.SOCKETS) now + o else now
  }

  fun closeModal() {
    if (guideOpen) { guideOpen = false; return }
    // Session 104: read to the end, skipped or waved away: it won't open by itself again.
    val read = _state.value.modal == Modal.CAMPAIGN_GUIDE
    leaveModal()
    if (read) { engine?.campaignGuideSeen(); seen(SeenGuides(campaign = true)); saveNow() }
  }

  private fun leaveModal() = _state.update {
    // Session 14: the Loot Filter pane opened from the Bag goes back to the drawer.
    if ((it.modal == Modal.LOOT_FILTER || it.modal == Modal.ACHIEVEMENTS) && it.filterFromDrawer) it.copy(modal = Modal.DRAWER, filterFromDrawer = false)
    else it.copy(modal = Modal.NONE, filterFromDrawer = false)
  }

  /** Session 14: opens the Loot Filter pane; [fromDrawer] returns to the Hero & Bag drawer when it closes. */
  fun openLootFilter(fromDrawer: Boolean = false) {
    stick = Vec2.ZERO
    attackHeld = false
    _state.update { it.copy(modal = Modal.LOOT_FILTER, filterFromDrawer = fromDrawer) }
  }

  fun pause() {
    stick = Vec2.ZERO
    attackHeld = false
    _state.update { it.copy(paused = true) }
    saveNow()
  }

  /**
   * The notification shade, a call, a screen recorder's bar or another window has the focus, and the game can still be seen. Session 101: it plays on, unless the player has asked for a
   * pause ([GameSettings.pauseOnFocusLoss]); only leaving the screen always pauses (Android's `onStop`, a hidden browser tab).
   */
  fun focusLost() {
    releaseAllInput()
    val s = _state.value
    if (settings.pauseOnFocusLoss && s.screen == Screen.GAME && !s.resting) pause()
  }

  fun resume() { controlsDraft = null; _state.update { it.copy(paused = false, exitArmed = false) } }

  /**
   * Back / edge-swipe guard: closes a modal first; otherwise the first back pauses and arms exit,
   * and only a second back while armed leaves to the title screen. Returns true to leave.
   */
  fun onBack(): Boolean {
    val s = _state.value
    when {
      s.modal != Modal.NONE -> closeModal()
      cancelMoveControls() -> Unit
      s.exitArmed -> return true
      automapOpen && !s.paused -> toggleAutomap()
      else -> {
        pause()
        _state.update { it.copy(exitArmed = true) }
      }
    }
    return false
  }

  fun disarmExit() = _state.update { it.copy(exitArmed = false) }

  // ---------------------------------------------------------------- drawers & NPCs

  fun equip(item: Item) = engine?.let { g ->
    val blocker = g.hero.equipBlocker(item)
    g.equip(item).also { if (!it) toast(blocker ?: "Can't equip that.", if (blocker != null) 0xFFE0453A else 0xFFF3E3BC) }
  }
  fun unequip(slot: Slot) = engine?.unequip(slot)?.also { if (!it) toast("Your bag is full.") }
  fun sell(item: Item) = engine?.sell(item)
  fun buy(item: Item) = engine?.buy(item)?.also { if (!it) toast("Not enough gold, or your bag is full.") }
  fun allocate(id: String) = engine?.allocate(id)
  /** Session 94: the Build Suggestion the hero follows on the Passive Web, by its [com.example.froddom.domain.BuildGuide.id]; not saved. */
  var guideId by mutableStateOf<String?>(null)
  /** Session 72: the Passive Web's Respec button ([RespecPrompt]). */
  var respecPrompt by mutableStateOf(RespecPrompt())
    private set
  fun tapRespec() {
    val g = engine ?: return
    val (next, go) = respecPrompt.tapped(g.respecBlocker())
    respecPrompt = if (go && g.respec()) RespecPrompt(note = "Every passive point is yours again.") else next
  }
  fun clearRespecPrompt() { respecPrompt = RespecPrompt() }
  /** Session 54: the Passive Web's Jewel Sockets. */
  fun runeBlocker(socketId: String, place: RunePlace): String? = engine?.let { RuneSwap.blocker(it.hero, it.stash, socketId, place) }
  /** Session 104: out of the bag or the stash, the replaced rune going back where this one lay. Hero and Shared tab are saved at once and together, so no rune is ever in both or neither. */
  fun swapRune(socketId: String, place: RunePlace): Boolean {
    val g = engine ?: return false
    if (!g.swapRune(socketId, place)) return false
    g.hero.runes[socketId]?.let { toast("${it.name} set.", it.rune?.color ?: it.rarity.color) }
    heroVersion++
    saveNow()
    return true
  }
  fun unsocketRune(socketId: String) { if (engine?.unsocketRune(socketId) == false) toast("Your bag is full.") }

  fun acceptQuest() {
    engine?.acceptQuest()
    toast("Quest accepted: ${QuestState.TITLE}", 0xFFFFC53D)
  }

  fun acceptAbbeyQuest() {
    if (engine?.acceptAbbeyQuest() == true) toast("Quest accepted: ${AbbeyQuestState.TITLE}", 0xFFFFC53D)
  }

  fun acceptRegionQuest(q: RegionQuest) {
    if (engine?.acceptRegionQuest(q) == true) toast("Quest accepted: ${q.title}", 0xFFFFC53D)
  }

  fun turnInRegionQuest(q: RegionQuest) {
    val reward = engine?.turnInRegionQuest(q) ?: return
    toast("Quest complete! +${q.rewardGold} gold, +${q.rewardShards} shards, +${q.rewardXp} XP", 0xFFFFC53D)
    toast("Reward: ${reward.name}", reward.rarity.color)
  }

  fun turnInAbbeyQuest() {
    val reward = engine?.turnInAbbeyQuest() ?: return
    toast(
      "Quest complete! +${AbbeyQuestState.REWARD_GOLD} gold, +${AbbeyQuestState.REWARD_SHARDS} shards, +${AbbeyQuestState.REWARD_XP} XP",
      0xFFFFC53D,
    )
    toast("Reward: ${reward.name}", reward.rarity.color)
  }

  // ---------------------------------------------------------------- Session 7 story

  fun reforgeCrown() {
    val crown = engine?.reforgeCrown() ?: return
    toast("Quest complete: ${com.example.froddom.domain.Chronicle.CROWN_QUEST_TITLE}", 0xFFFFC53D)
    toast("Reward: ${crown.name}", crown.rarity.color)
    // Session 95: these said the Rifts and the Star Chart were open, which they haven't been at this point since Session 75.
    toast("The Rift Stone stirs. Its Rifts open when Archon Solarius falls, at the end of ${Act3State.ACT_NUMERAL}.", 0xFFB98CFF)
    toast("Elder Aldous has seen the Crown's light and is waiting for you.", 0xFFFFC53D)
  }

  // ---- Session 13: the Abbey Causeway bridge quest and the Shattered Crown Rifts ----
  fun acceptCausewayQuest() {
    if (engine?.acceptCausewayQuest() == true) toast("Quest accepted: ${com.example.froddom.domain.CausewayQuestState.TITLE}", 0xFFFFC53D)
  }

  // ---- Session 45: Pip's Quests V and VI ----
  fun acceptLantern() {
    if (engine?.acceptLantern() == true) toast("Quest accepted: ${Act2State.LANTERN_TITLE}", 0xFFFFC53D)
  }

  fun acceptGalleries() {
    if (engine?.acceptGalleries() == true) toast("Quest accepted: ${Act2State.GALLERIES_TITLE}", 0xFFFFC53D)
  }

  fun turnInLantern() {
    val reward = engine?.turnInLantern() ?: return
    toast("Quest complete! +${Act2State.LANTERN_GOLD} gold, +${Act2State.LANTERN_XP} XP", 0xFFFFC53D)
    toast("Reward: ${reward.name}", reward.rarity.color)
  }

  fun turnInGalleries() {
    val reward = engine?.turnInGalleries() ?: return
    toast("Quest complete! +${Act2State.GALLERIES_GOLD} gold, +${Act2State.GALLERIES_XP} XP", 0xFFFFC53D)
    toast("Reward: ${reward.name}", reward.rarity.color)
  }

  // ---- Session 49: Quests VII to IX, and the Elder's way down to Act II ----
  fun acceptMycelium() {
    if (engine?.acceptMycelium() == true) toast("Quest accepted: ${Act2State.MYCELIUM_TITLE}", 0xFFFFC53D)
  }

  fun acceptThrone() {
    if (engine?.acceptThrone() == true) toast("Quest accepted: ${Act2State.THRONE_TITLE}", 0xFFFFC53D)
  }

  fun turnInMycelium() {
    val reward = engine?.turnInMycelium() ?: return
    toast("Quest complete! +${Act2State.MYCELIUM_GOLD} gold, +${Act2State.MYCELIUM_XP} XP", 0xFFFFC53D)
    toast("Reward: ${reward.name}", reward.rarity.color)
  }

  fun acceptVaults() {
    if (engine?.acceptVaults() == true) toast("Quest accepted: ${Act2State.VAULTS_TITLE}", 0xFFFFC53D)
  }

  fun turnInVaults() {
    val reward = engine?.turnInVaults() ?: return
    toast("Quest complete! +${Act2State.VAULTS_GOLD} gold, +${Act2State.VAULTS_XP} XP", 0xFFFFC53D)
    toast("Reward: ${reward.name}", reward.rarity.color)
  }

  fun turnInThrone() {
    val reward = engine?.turnInThrone() ?: return
    toast("Quest complete! +${Act2State.THRONE_GOLD} gold, +${Act2State.THRONE_XP} XP", 0xFFFFC53D)
    toast("Reward: ${reward.name}", reward.rarity.color)
  }

  // ---- Session 60: the Sunstone Lift and Quest X ----
  /** The hero has said yes to the lift's prompt. */
  fun ascendLift() {
    if (engine?.ascendLift() == true) closeModal()
  }

  fun acceptAscent() {
    if (engine?.acceptAscent() == true) toast("Quest accepted: ${Act3State.ASCENT_TITLE}", 0xFFFFC53D)
  }

  fun turnInAscent() {
    val reward = engine?.turnInAscent() ?: return
    toast("Quest complete! +${Act3State.ASCENT_GOLD} gold, +${Act3State.ASCENT_XP} XP", 0xFFFFC53D)
    toast("Reward: ${reward.name}", reward.rarity.color)
  }

  // ---- Session 61: Quest XI ----
  fun acceptChime() {
    if (engine?.acceptChime() == true) toast("Quest accepted: ${Act3State.CHIME_TITLE}", 0xFFFFC53D)
  }

  fun turnInChime() {
    val reward = engine?.turnInChime() ?: return
    toast("Quest complete! +${Act3State.CHIME_GOLD} gold, +${Act3State.CHIME_XP} XP", 0xFFFFC53D)
    toast("Reward: ${reward.name}", reward.rarity.color)
  }

  // ---- Session 79: Quests VII and XIII ----
  fun acceptHalls() {
    if (engine?.acceptHalls() == true) toast("Quest accepted: ${Act2State.HALLS_TITLE}", 0xFFFFC53D)
  }

  fun turnInHalls() {
    val reward = engine?.turnInHalls() ?: return
    toast("Quest complete! +${Act2State.HALLS_GOLD} gold, +${Act2State.HALLS_XP} XP", 0xFFFFC53D)
    toast("Reward: ${reward.name}", reward.rarity.color)
  }

  fun acceptMews() {
    if (engine?.acceptMews() == true) toast("Quest accepted: ${Act3State.MEWS_TITLE}", 0xFFFFC53D)
  }

  fun turnInMews() {
    val reward = engine?.turnInMews() ?: return
    toast("Quest complete! +${Act3State.MEWS_GOLD} gold, +${Act3State.MEWS_XP} XP", 0xFFFFC53D)
    toast("Reward: ${reward.name}", reward.rarity.color)
  }

  // ---- Session 65: Quest XIV ----
  fun acceptCrown() {
    if (engine?.acceptCrown() == true) toast("Quest accepted: ${Act3State.CROWN_TITLE}", 0xFFFFC53D)
  }

  fun turnInCrown() {
    val reward = engine?.turnInCrown() ?: return
    toast("Quest complete! +${Act3State.CROWN_GOLD} gold, +${Act3State.CROWN_XP} XP", 0xFFFFC53D)
    toast("Reward: ${reward.name}", reward.rarity.color)
  }

  // ---- Session 69: Quest XIII ----
  fun acceptFragments() {
    if (engine?.acceptFragments() == true) toast("Quest accepted: ${Act4State.FRAGMENTS_TITLE}", 0xFFBFD6FF)
  }

  fun turnInFragments() {
    val reward = engine?.turnInFragments() ?: return
    toast("Quest complete! +${Act4State.FRAGMENTS_GOLD} gold, +${Act4State.FRAGMENTS_XP} XP", 0xFFFFC53D)
    toast("Reward: ${reward.name}", reward.rarity.color)
  }

  // ---- Session 70: Quest XIV ----
  fun acceptWarden() {
    if (engine?.acceptWarden() == true) toast("Quest accepted: ${Act4State.WARDEN_TITLE}", 0xFFBFD6FF)
  }

  fun turnInWarden() {
    val reward = engine?.turnInWarden() ?: return
    toast("Quest complete! +${Act4State.WARDEN_GOLD} gold, +${Act4State.WARDEN_XP} XP", 0xFFFFC53D)
    toast("Reward: ${reward.name}", reward.rarity.color)
  }

  // ---- Session 71: Quest XV ----
  fun acceptHeavens() {
    if (engine?.acceptHeavens() == true) toast("Quest accepted: ${Act4State.CROWN_TITLE}", 0xFFBFD6FF)
  }

  fun turnInHeavens() {
    val rewards = engine?.turnInHeavens() ?: return
    toast("Quest complete! +${Act4State.CROWN_GOLD} gold, +${Act4State.CROWN_XP} XP", 0xFFFFC53D)
    rewards.forEach { toast("Reward: ${it.name}", it.rarity.color) }
  }

  fun hearRiftTalk() {
    if (engine?.hearRiftTalk() == true) heroVersion++
  }

  /** "Go to Act II" or "Stay in Act I": either closes the Elder's dialog; going sets the hero down in the Lantern-Hold. */
  fun chooseAct(go: Boolean) {
    val g = engine ?: return
    if (g.chooseAct(go)) {
      _state.update { it.copy(modal = Modal.NONE) }
      saveNow()
    }
    drainEvents(g)
  }

  fun turnInCausewayQuest() {
    val reward = engine?.turnInCausewayQuest() ?: return
    val q = com.example.froddom.domain.CausewayQuestState
    toast("Quest complete! +${q.REWARD_GOLD} gold, +${q.REWARD_XP} XP", 0xFFFFC53D)
    toast("Reward: ${reward.name}", reward.rarity.color)
  }

  /** Re-rolls the Rift Stone's offer at [tier], and (Session 15) remembers it as this hero's last-selected tier. */
  fun planRift(tier: Int) {
    engine?.selectRiftTier(tier)
    heroVersion++
  }

  /** Session 55: sets a bagged Rift Crest in the Rift Stone's altar. */
  fun insertCrest(item: Item) {
    val g = engine ?: return
    g.insertCrest(item.id)
    heroVersion++
    drainEvents(g)
  }

  /** Session 74: through the Star Chart into [vision], by [lens]. */
  fun openVision(vision: com.example.froddom.domain.Vision, lens: Item) {
    val g = engine ?: return
    if (g.openVision(vision, lens.id, trayOf(g.hero))) {
      tray = emptySet()
      _state.update { it.copy(modal = Modal.NONE) }
      saveNow()
    }
    drainEvents(g)
  }

  /** Session 97: three maps of a tier into one of the next; the new one, or null if it can't be done. */
  fun combineCrests(tier: Int): Item? = engine?.combineCrests(tier).also { heroVersion++ }
  fun synthesizeLens(tier: Int): Item? = engine?.synthesizeLens(tier).also { heroVersion++ }

  /** Session 98: attunes a lit star of the chart, or lets it go. */
  fun toggleAttuned(v: com.example.froddom.domain.Vision) { if (engine?.toggleAttuned(v) == true) { heroVersion++; saveNow() } }

  fun openRift(empower: Boolean) {
    val g = engine ?: return
    if (g.openRift(empower)) {
      _state.update { it.copy(modal = Modal.NONE) }
      saveNow()
    }
    drainEvents(g)
  }

  fun acceptHunt() {
    val hunt = engine?.acceptHunt() ?: return
    toast("Blighted Hunt (tier ${hunt.tier}): ${hunt.region.regionName}", 0xFFB98CFF)
  }

  fun turnInHunt() {
    val (hunt, reward) = engine?.turnInHunt() ?: return
    toast("Hunt complete! +${hunt.rewardGold} gold, +${hunt.rewardShards} shards, +${hunt.rewardXp} XP, ${hunt.rewardOrbs} orbs", 0xFFFFC53D)
    toast("Reward: ${reward.name}", reward.rarity.color)
  }

  fun salvage(item: Item) {
    val shards = engine?.salvage(item) ?: 0
    if (shards > 0) toast("Salvaged ${item.name}: +$shards Forge Shards", 0xFFC89BFF)
  }

  /** Runs a forge action; returns the reworked item on success (toasting the reason otherwise). */
  fun forge(item: Item, action: ForgeAction): Item? = when (val r = engine?.forge(item, action)) {
    is ForgeResult.Success -> {
      toast("${action.displayName}: ${r.item.name} is now +${r.item.temper}/${com.example.froddom.domain.Blacksmith.maxTemper(r.item)}", r.item.rarity.color)
      potentialToast(r)
      r.item
    }
    is ForgeResult.Failure -> { toast(r.reason); null }
    null -> null
  }

  /** Slams one Crafting Orb into [item] at the Orb Bench; returns the crafted item on success. */
  fun craftOrb(item: Item, orb: CraftOrb): Item? = when (val r = engine?.craftOrb(item, orb)) {
    is ForgeResult.Success -> {
      toast("${orb.displayName}: " + (com.example.froddom.domain.RiftCrests.fateOf(r.item)?.label ?: r.item.name), r.item.rarity.color)
      potentialToast(r)
      r.item
    }
    is ForgeResult.Failure -> { toast(r.reason); null }
    null -> null
  }

  /** Session 20: Garrick's Orb Exchange. */
  fun exchangeOrbs(trade: com.example.froddom.domain.OrbExchange) {
    if (engine?.exchangeOrbs(trade) == true) toast("Traded ${trade.label}: +1 ${trade.get.displayName}", trade.get.color)
    else toast(trade.blocker(engine?.hero ?: return) ?: "Can't trade right now.")
  }

  fun buyOrb(orb: CraftOrb) {
    if (!orb.forSale) toast("Garrick has never had a ${orb.displayName} to sell.")
    else if (engine?.buyOrb(orb) == true) toast("Bought ${orb.displayName} for ◆${orb.shardPrice}", orb.color)
    else toast("Not enough Forge Shards (need ${orb.shardPrice}).")
  }

  /** Warps to an attuned Ancient Waystone and closes the waystone menu. */
  fun travel(to: Waystone) {
    val g = engine ?: return
    if (g.travel(to)) {
      _state.update { it.copy(modal = Modal.NONE) }
      saveNow()
    } else {
      drainEvents(g)
    }
  }

  /** Session 43: the TESTING43 hero's Trap Proving Ground button (pause menu, a waystone's Dev tab). */
  fun enterProvingGround() {
    val g = engine ?: return
    if (g.enterProvingGround()) {
      _state.update { it.copy(modal = Modal.NONE, paused = false, exitArmed = false) }
      saveNow()
    }
    drainEvents(g)
  }

  /** Session 9: the waystone's Reset Region. The menu closes on success so the confirmation toast is seen. */
  fun resetArea(area: ResetArea) {
    val g = engine ?: return
    if (g.resetArea(area)) _state.update { it.copy(modal = Modal.NONE) }
    drainEvents(g)
  }

  /** Session 76: the stash tab last looked at. The dialog says why a move was refused itself (a toast would lie under it). */
  var stashTab by mutableStateOf(StashTab.PERSONAL_1)

  fun deposit(item: Item, tab: StashTab): Boolean = engine?.deposit(item, tab) == true

  fun withdraw(index: Int, tab: StashTab): Item? = engine?.withdraw(index, tab)

  fun turnInQuest() {
    val g = engine ?: return
    if (g.hero.quest.stage != QuestStage.READY_TO_TURN_IN) return
    val reward = g.turnInQuest()
    toast("Quest complete! +${QuestState.REWARD_GOLD} gold, +${QuestState.REWARD_XP} XP", 0xFFFFC53D)
    if (reward != null) toast("Reward: ${reward.name}", reward.rarity.color)
  }

  // ---------------------------------------------------------------- helpers

  /** Session 8: what a craft cost in Forging Potential (a Critical Craft costs nothing). */
  private fun potentialToast(r: ForgeResult.Success) {
    if (r.item.isMap) return // Session 55: orbs on a Rift Crest (74: or a Star-Lens) spend none
    val fp = r.item.forgingPotential
    when {
      r.critical -> toast("✦ Critical Craft! No Forging Potential spent ($fp left)", 0xFF7FE6FF)
      fp == 0 -> toast("Forging Potential spent (−${r.spent}): the item is now locked against crafting", 0xFFFF8C1A)
      else -> toast("Forging Potential −${r.spent} ($fp left)", 0xFFB8C8D8)
    }
  }

  // ---- Session 8: side quests and the loot filter ----

  fun acceptSideQuest(q: SideQuest) {
    if (engine?.acceptSideQuest(q) != true) return
    toast("Quest accepted: ${q.title}", 0xFFFFC53D)
    // Session 11: a starter kit (Garrick's First Strike on the Anvil).
    val kit = listOfNotNull(q.starterShards.takeIf { it > 0 }?.let { "◆$it Forge Shards" }, q.starterOrb?.displayName)
    if (kit.isNotEmpty()) toast("Received: ${kit.joinToString(" + ")}", 0xFF7FE6FF)
  }

  fun turnInSideQuest(q: SideQuest) {
    val orbs = engine?.turnInSideQuest(q) ?: return
    val parts = listOfNotNull(
      q.rewardGold.takeIf { it > 0 }?.let { "+$it gold" },
      q.rewardShards.takeIf { it > 0 }?.let { "+$it shards" },
      "+${q.rewardXp} XP",
    )
    toast("${q.title} complete! ${parts.joinToString(", ")}", 0xFFFFC53D)
    if (orbs.isNotEmpty()) toast("Reward: ${orbs.joinToString(", ") { it.displayName }}", 0xFF7FE6FF)
  }

  /** Session 14: applies a Loot Filter change (saved with the hero; the pane re-reads it via [heroVersion]). */
  fun setLootFilter(filter: LootFilter) {
    engine?.setLootFilter(filter)
  }

  private fun toast(text: String, color: Long = 0xFFF3E3BC, heading: String? = null) {
    val t = Toast(text, color, ++toastId, heading)
    _state.update { it.copy(toasts = (it.toasts + t).takeLast(3)) }
    toastTimes[t.id] = clock.elapsedNow().inWholeMilliseconds
  }

  private val toastTimes = mutableMapOf<Long, Long>()
  /** Session 24: a monotonic clock for toast lifetimes (System.currentTimeMillis is JVM-only). */
  private val clock = kotlin.time.TimeSource.Monotonic.markNow()

  private val Toast.lasts: Long get() = if (heading != null) ACHIEVEMENT_MS else TOAST_MS

  private fun expireToasts() {
    val now = clock.elapsedNow().inWholeMilliseconds
    val s = _state.value
    if (s.toasts.any { now - (toastTimes[it.id] ?: 0) > it.lasts }) {
      _state.update { st -> st.copy(toasts = st.toasts.filter { now - (toastTimes[it.id] ?: 0) <= it.lasts }) }
      toastTimes.keys.retainAll(_state.value.toasts.map { it.id }.toSet())
    }
  }

  private fun showBanner(text: String, sub: String? = null) =
    _state.update { it.copy(banner = text, bannerSub = sub, bannerId = it.bannerId + 1) }

  fun saveNow() {
    val g = engine ?: return
    saveCooldown = SAVE_INTERVAL
    val snapshot = guides.toldTo(g.saveState())
    val stash = g.stash
    val slot = _state.value.activeSlot
    g.markSaved()
    _state.update { it.copy(slots = it.slots.withSlot(slot, snapshot), stash = stash) }
    viewModelScope.launch { repo.saveSlot(slot, snapshot, stash) }
  }

  private fun List<HeroState?>.withSlot(slot: Int, hero: HeroState) = toMutableList().also { it[slot] = hero }

  companion object {
    /** Session 24: how close a click-to-attack walks before swinging (melee: past the foe's body) or casting. */
    const val MELEE_CLICK_REACH = 1.15f
    /** Session 109: how fast the right stick scrolls a list, in dp a second. */
    const val SCROLL_DP = 700f
    const val CRATE_CLICK_REACH = 1.6f
    const val CASTER_CLICK_REACH = 6.5f
    /** Session 107: the pause before a town hint, and between two. */
    private const val HINT_GAP = 1.2f
    const val CLICK_ORDER_SECONDS = 6f
    const val TOAST_MS = 3200L
    /** Session 115: an achievement's popup stays longer, and more than a few at once are told as one. */
    const val ACHIEVEMENT_MS = 6000L
    private const val MOST_POPUPS = 2
    private const val ACHIEVEMENT_GOLD = 0xFFFFD76A
    const val SAVE_INTERVAL = 3f
  }
}
