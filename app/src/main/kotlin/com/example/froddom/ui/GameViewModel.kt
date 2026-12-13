package com.example.froddom.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.froddom.data.HeroRepository
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.QuestState
import com.example.froddom.domain.SkillSlot
import com.example.froddom.domain.Slot
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.GameEvent
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.Zone
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Screen { LOADING, TITLE, CREATION, GAME }

enum class Modal { NONE, ELDER, MERCHANT, DRAWER }

enum class DrawerTab(val label: String) { GEAR("Hero & Bag"), PASSIVES("Passive Web"), QUEST("Quest") }

data class Toast(val text: String, val color: Long = 0xFFF3E3BC, val id: Long)

/** Screen-level state: which screen, which modal, pause/back guard, and the transient toasts. */
data class AppState(
  val screen: Screen = Screen.LOADING,
  val savedHero: HeroState? = null,
  val modal: Modal = Modal.NONE,
  val drawerTab: DrawerTab = DrawerTab.GEAR,
  val paused: Boolean = false,
  val exitArmed: Boolean = false,
  val toasts: List<Toast> = emptyList(),
  val banner: String? = null,
  val bannerId: Long = 0,
)

/** Everything the HUD overlay shows; rebuilt every frame but only recomposes when it changes. */
data class HudState(
  val name: String = "",
  val heroClass: HeroClass = HeroClass.PALADIN,
  val level: Int = 1,
  val hp: Int = 1,
  val maxHp: Int = 1,
  val mana: Int = 0,
  val maxMana: Int = 1,
  val xpPct: Int = 0,
  val gold: Int = 0,
  val flaskCharges: Int = 3,
  val unspentPoints: Int = 0,
  val interactLabel: String? = null,
  val zone: Zone = Zone.OAKHAVEN_WATCH,
  val quest: QuestState = QuestState(),
  val bossHpPct: Int? = null,
  val dead: Boolean = false,
  val aegis: Boolean = false,
)

/**
 * Owns the [GameEngine] and drives it from the Compose frame clock ([onFrame], main thread). The
 * canvas re-reads the engine whenever [frameTick] changes; the HUD reads [hud]; screens and modals
 * read [state]. Progress is saved to DataStore whenever the hero changes (throttled) and on exit.
 */
class GameViewModel(app: Application) : AndroidViewModel(app) {
  private val repo = HeroRepository.get(app)

  private val _state = MutableStateFlow(AppState())
  val state: StateFlow<AppState> = _state.asStateFlow()

  var engine: GameEngine? = null
    private set

  /** Bumped once per simulated frame; read inside draw lambdas so only the canvas redraws. */
  var frameTick by mutableLongStateOf(0L)
    private set
  var hud by mutableStateOf(HudState())
    private set
  /** Bumped when the hero's bag/gear/passives change, so drawers re-read [GameEngine.hero]. */
  var heroVersion by mutableLongStateOf(0L)
    private set

  // Touch input, written by the controls.
  var stick: Vec2 = Vec2.ZERO
  var attackHeld = false

  private var lastFrameNanos = 0L
  private var lastHero: HeroState? = null
  private var saveCooldown = 0f
  private var toastId = 0L

  init {
    viewModelScope.launch {
      val saved = repo.load()
      _state.update { it.copy(screen = Screen.TITLE, savedHero = saved) }
    }
  }

  // ---------------------------------------------------------------- navigation

  fun openCreation() = _state.update { it.copy(screen = Screen.CREATION) }
  fun backToTitle() = _state.update { it.copy(screen = Screen.TITLE) }

  fun createHero(rawName: String, heroClass: HeroClass) {
    val hero = HeroState(HeroProfile.create(rawName, heroClass))
    viewModelScope.launch { repo.save(hero) }
    startGame(hero)
  }

  fun continueGame() {
    val saved = _state.value.savedHero ?: return
    startGame(saved)
  }

  private fun startGame(hero: HeroState) {
    engine = GameEngine(hero, seed = System.nanoTime())
    lastFrameNanos = 0L
    stick = Vec2.ZERO
    attackHeld = false
    _state.update {
      it.copy(screen = Screen.GAME, savedHero = hero, modal = Modal.NONE, paused = false, exitArmed = false, toasts = emptyList())
    }
    showBanner(Zone.OAKHAVEN_WATCH.displayName)
    val name = hero.profile.name
    toast(
      when (hero.quest.stage) {
        QuestStage.NOT_STARTED -> "Welcome to Oakhaven Watch, $name. Elder Aldous wishes to speak with you."
        QuestStage.READY_TO_TURN_IN -> "Welcome back, $name. Elder Aldous awaits your report."
        else -> "Welcome back to Oakhaven Watch, $name."
      },
    )
    heroVersion++
    refreshHud()
  }

  fun exitToTitle() {
    saveNow()
    val hero = engine?.saveState()
    engine = null
    _state.update { AppState(screen = Screen.TITLE, savedHero = hero ?: it.savedHero) }
  }

  // ---------------------------------------------------------------- frame loop

  fun onFrame(nanos: Long) {
    val g = engine ?: return
    val dt = if (lastFrameNanos == 0L) 0f else (nanos - lastFrameNanos) / 1e9f
    lastFrameNanos = nanos
    val s = _state.value
    if (!s.paused && s.modal == Modal.NONE) {
      g.update(dt, stick, attackHeld)
    }
    drainEvents(g)
    if (g.hero !== lastHero) {
      lastHero = g.hero
      heroVersion++
    }
    if (g.dirty) {
      saveCooldown -= dt
      if (saveCooldown <= 0f) saveNow()
    }
    expireToasts()
    refreshHud()
    frameTick++
  }

  private fun refreshHud() {
    val g = engine ?: return
    val h = g.hero
    val boss = g.boss
    val bossNear = boss.alive && boss.hp < boss.type.maxHp && boss.pos.dist(g.pos) < 14f
    hud = HudState(
      name = h.profile.name,
      heroClass = h.heroClass,
      level = h.level,
      hp = g.hp.roundToInt(),
      maxHp = g.stats.maxHp,
      mana = g.mana.roundToInt(),
      maxMana = g.stats.maxMana,
      xpPct = (h.xp * 100 / h.xpToNext.coerceAtLeast(1)),
      gold = h.gold,
      flaskCharges = h.flask.charges,
      unspentPoints = h.unspentPoints,
      interactLabel = g.interaction()?.label,
      zone = g.zone,
      quest = h.quest,
      bossHpPct = if (bossNear) (boss.hp * 100 / boss.type.maxHp).roundToInt().coerceAtLeast(1) else null,
      dead = g.heroDead,
      aegis = g.aegisTimer > 0f,
    )
  }

  private fun drainEvents(g: GameEngine) {
    while (g.events.isNotEmpty()) {
      when (val e = g.events.removeFirst()) {
        is GameEvent.LevelUp -> toast("Level ${e.level}! +1 Passive Point", 0xFFFFC53D)
        is GameEvent.ZoneEntered -> showBanner(e.zone.displayName)
        is GameEvent.Toast -> toast(e.text)
        is GameEvent.LootPicked -> toast("Picked up ${e.item.name}", e.item.rarity.color)
        is GameEvent.OpenNpc -> {
          stick = Vec2.ZERO
          attackHeld = false
          _state.update { it.copy(modal = if (e.kind == NpcKind.ELDER) Modal.ELDER else Modal.MERCHANT) }
        }
        GameEvent.HeroDied -> toast("You have fallen... Oakhaven's fire calls you back.", 0xFFE0453A)
        GameEvent.BossSlain -> toast("Grimfang the Blighted Stoat is slain!", 0xFFFF8C1A)
      }
    }
  }

  // ---------------------------------------------------------------- controls

  fun useSkill(slot: SkillSlot) { if (canAct()) engine?.useSkill(slot) }
  fun drinkFlask() { if (canAct()) engine?.drinkFlask() }
  fun interact() { if (canAct()) engine?.interact() }
  private fun canAct() = _state.value.let { !it.paused && it.modal == Modal.NONE }

  fun openDrawer(tab: DrawerTab = _state.value.drawerTab) {
    stick = Vec2.ZERO
    attackHeld = false
    _state.update { it.copy(modal = Modal.DRAWER, drawerTab = tab) }
  }

  fun setDrawerTab(tab: DrawerTab) = _state.update { it.copy(drawerTab = tab) }
  fun closeModal() = _state.update { it.copy(modal = Modal.NONE) }

  fun pause() {
    stick = Vec2.ZERO
    attackHeld = false
    _state.update { it.copy(paused = true) }
    saveNow()
  }

  fun resume() = _state.update { it.copy(paused = false, exitArmed = false) }

  /**
   * Back / edge-swipe guard: closes a modal first; otherwise the first back pauses and arms exit,
   * and only a second back while armed leaves to the title screen. Returns true to leave.
   */
  fun onBack(): Boolean {
    val s = _state.value
    when {
      s.modal != Modal.NONE -> closeModal()
      s.exitArmed -> return true
      else -> {
        pause()
        _state.update { it.copy(exitArmed = true) }
      }
    }
    return false
  }

  fun disarmExit() = _state.update { it.copy(exitArmed = false) }

  // ---------------------------------------------------------------- drawers & NPCs

  fun equip(item: Item) = engine?.equip(item)?.also { if (!it) toast("Can't equip that.") }
  fun unequip(slot: Slot) = engine?.unequip(slot)?.also { if (!it) toast("Your bag is full.") }
  fun sell(item: Item) = engine?.sell(item)
  fun buy(item: Item) = engine?.buy(item)?.also { if (!it) toast("Not enough gold, or your bag is full.") }
  fun allocate(id: String) = engine?.allocate(id)
  fun acceptQuest() {
    engine?.acceptQuest()
    toast("Quest accepted: ${QuestState.TITLE}", 0xFFFFC53D)
  }

  fun turnInQuest() {
    val g = engine ?: return
    if (g.hero.quest.stage != QuestStage.READY_TO_TURN_IN) return
    val reward = g.turnInQuest()
    toast("Quest complete! +${QuestState.REWARD_GOLD} gold, +${QuestState.REWARD_XP} XP", 0xFFFFC53D)
    if (reward != null) toast("Reward: ${reward.name}", reward.rarity.color)
  }

  // ---------------------------------------------------------------- helpers

  private fun toast(text: String, color: Long = 0xFFF3E3BC) {
    val t = Toast(text, color, ++toastId)
    _state.update { it.copy(toasts = (it.toasts + t).takeLast(3)) }
    toastTimes[t.id] = System.currentTimeMillis()
  }

  private val toastTimes = mutableMapOf<Long, Long>()

  private fun expireToasts() {
    val now = System.currentTimeMillis()
    val s = _state.value
    if (s.toasts.any { now - (toastTimes[it.id] ?: 0) > TOAST_MS }) {
      _state.update { st -> st.copy(toasts = st.toasts.filter { now - (toastTimes[it.id] ?: 0) <= TOAST_MS }) }
      toastTimes.keys.retainAll(_state.value.toasts.map { it.id }.toSet())
    }
  }

  private fun showBanner(text: String) = _state.update { it.copy(banner = text, bannerId = it.bannerId + 1) }

  fun saveNow() {
    val g = engine ?: return
    saveCooldown = SAVE_INTERVAL
    val snapshot = g.saveState()
    g.markSaved()
    _state.update { it.copy(savedHero = snapshot) }
    viewModelScope.launch { repo.save(snapshot) }
  }

  companion object {
    const val TOAST_MS = 3200L
    const val SAVE_INTERVAL = 3f
  }
}
