package com.example.froddom.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.froddom.data.HeroRepository
import com.example.froddom.domain.AbbeyQuestState
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.LootFilter
import com.example.froddom.domain.ForgeAction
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
import com.example.froddom.domain.SharedStash
import com.example.froddom.domain.SkillSlot
import com.example.froddom.domain.Slot
import com.example.froddom.domain.Waystone
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.MonsterRank
import com.example.froddom.engine.GameEvent
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.ShrineKind
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.Zone
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Screen { LOADING, TITLE, CREATION, GAME }

/** Session 14: [LOOT_FILTER] is the Loot Filter pane (from the HUD's 🔍 button or the Bag's filter chip). */
enum class Modal { NONE, ELDER, MERCHANT, DRAWER, STASH, BLACKSMITH, WAYSTONE, RIFT, LOOT_FILTER }

enum class DrawerTab(val label: String) { GEAR("Hero & Bag"), PASSIVES("Passive Web"), QUEST("Quest"), CHRONICLE("Chronicle") }

data class Toast(val text: String, val color: Long = 0xFFF3E3BC, val id: Long)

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
  /** Session 14: the Loot Filter pane was opened from the Bag, so closing it reopens the drawer. */
  val filterFromDrawer: Boolean = false,
  val toasts: List<Toast> = emptyList(),
  val banner: String? = null,
  val bannerId: Long = 0,
  /** Session 7 Act Intro Banners: the atmospheric line under the Act title (null for plain zone banners). */
  val bannerSub: String? = null,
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
  /** Session 6: the Teddy Guardian shows a Stuffing Rage bar (0–100) where the others show mana. */
  val usesRage: Boolean = false,
  val rage: Int = 0,
  val xpPct: Int = 0,
  val gold: Int = 0,
  val shards: Int = 0,
  val flaskCharges: Int = 3,
  val unspentPoints: Int = 0,
  /** Session 14: whether the Loot Filter hides anything (the HUD's 🔍 button shows "On"). */
  val lootFilterOn: Boolean = false,
  val interactLabel: String? = null,
  val zone: Zone = Zone.OAKHAVEN_WATCH,
  val quest: QuestState = QuestState(),
  val abbeyQuest: AbbeyQuestState = AbbeyQuestState(),
  val bossName: String? = null,
  val bossHpPct: Int? = null,
  /** The tracked foe is a Named Rare champion (gold bar) rather than a boss. */
  val bossIsRare: Boolean = false,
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
  val dangerGap: Int = 0,
  val blessing: ShrineKind? = null,
  val blessingSecs: Int = 0,
  /** Session 13: the Bridge quest, and the open Rift (tier, biome, modifier tags, 0–100 progress, Guardian up / slain). */
  val causewayQuest: com.example.froddom.domain.CausewayQuestState = com.example.froddom.domain.CausewayQuestState(),
  val rift: RiftHud? = null,
)

/** Session 13: what the top-centre tracker shows inside a Shattered Crown Rift. */
data class RiftHud(
  val tier: Int,
  val biome: String,
  val mods: String,
  val empowered: Boolean,
  val progressPct: Int,
  val guardianUp: Boolean,
  val guardianSlain: Boolean,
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
    viewModelScope.launch { SpriteBank.load(app) }
    viewModelScope.launch {
      val snap = repo.load() // migrates a single-hero save into Slot 1 on first run
      _state.update { it.copy(screen = Screen.TITLE, slots = snap.slots, stash = snap.stash) }
    }
  }

  // ---------------------------------------------------------------- navigation

  fun openCreation(slot: Int) = _state.update { it.copy(screen = Screen.CREATION, activeSlot = slot) }
  fun backToTitle() = _state.update { it.copy(screen = Screen.TITLE) }

  fun createHero(rawName: String, heroClass: HeroClass) {
    val slot = _state.value.activeSlot
    if (_state.value.slots[slot] != null) return // never overwrite a hero from the creation screen
    // Session 21: the Weasel Skirmisher starts in a Fang-Dirk and Tunic (StarterKit); the others start bare.
    val hero = StarterKit.newHero(HeroProfile.create(rawName, heroClass))
    viewModelScope.launch { repo.saveSlot(slot, hero) }
    startGame(slot, hero)
  }

  fun playSlot(slot: Int) {
    val saved = _state.value.slots.getOrNull(slot) ?: return
    startGame(slot, saved)
  }

  /** Deletes the hero in [slot] (the title screen asks for confirmation first). The shared stash is kept. */
  fun deleteSlot(slot: Int) {
    _state.update { s -> s.copy(slots = s.slots.toMutableList().also { it[slot] = null }) }
    viewModelScope.launch { repo.deleteSlot(slot) }
  }

  private fun startGame(slot: Int, hero: HeroState) {
    engine = GameEngine(hero, seed = System.nanoTime(), initialStash = _state.value.stash)
    lastFrameNanos = 0L
    stick = Vec2.ZERO
    attackHeld = false
    _state.update {
      it.copy(
        screen = Screen.GAME, activeSlot = slot, slots = it.slots.withSlot(slot, hero), modal = Modal.NONE, paused = false,
        exitArmed = false, toasts = emptyList(),
      )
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
    engine = null
    _state.update { AppState(screen = Screen.TITLE, slots = it.slots, stash = it.stash, activeSlot = it.activeSlot) }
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
    if (g.stashDirty) {
      saveNow() // the stash is shared by every slot: never let a transfer sit unsaved
    } else if (g.dirty) {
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
    val boss = g.engagedBoss()
    hud = HudState(
      keys = com.example.froddom.domain.SealKey.entries.filter { h.hasKey(it) }.toSet(),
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
      unspentPoints = h.unspentPoints,
      lootFilterOn = h.lootFilter.active,
      interactLabel = g.interaction()?.label,
      zone = g.zone,
      quest = h.quest,
      abbeyQuest = h.abbeyQuest,
      bossName = boss?.displayName,
      bossHpPct = boss?.let { (it.hp * 100 / it.maxHp).roundToInt().coerceAtLeast(1) },
      bossIsRare = boss?.rank == MonsterRank.RARE,
      bossMods = boss?.takeIf { it.mods.isNotEmpty() }?.mods?.joinToString(" · ") { it.displayName },
      dead = g.heroDead,
      warded = g.inWard(),
      chilled = g.chilled,
      foundryQuest = h.foundryQuest,
      highroadQuest = h.highroadQuest,
      dangerGap = g.dangerGap(),
      blessing = g.blessing,
      blessingSecs = kotlin.math.ceil(g.blessingTimer).toInt(),
      causewayQuest = h.causewayQuest,
      rift = g.riftRun?.let { r ->
        RiftHud(
          r.plan.tier, r.plan.biome.displayName, r.plan.modifiers.joinToString(" · ") { it.short }, r.plan.empowered,
          r.progressPct, r.guardianSpawned && !r.guardianSlain, r.guardianSlain,
        )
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
        is GameEvent.ActIntro -> showBanner(e.act.heading, e.act.intro)
        is GameEvent.Banner -> showBanner(e.title, e.sub)
        is GameEvent.Toast -> toast(e.text)
        is GameEvent.LootPicked -> toast("Picked up ${e.item.name}", e.item.rarity.color)
        is GameEvent.OpenNpc -> {
          stick = Vec2.ZERO
          attackHeld = false
          val modal = when (e.kind) {
            NpcKind.ELDER -> Modal.ELDER
            NpcKind.QUARTERMASTER -> Modal.MERCHANT
            NpcKind.STASH -> Modal.STASH
            NpcKind.BLACKSMITH -> Modal.BLACKSMITH
            NpcKind.WAYSTONE -> Modal.WAYSTONE
            NpcKind.RIFT_STONE -> Modal.RIFT
            else -> null
          }
          if (modal != null) _state.update { it.copy(modal = modal) }
        }
        GameEvent.HeroDied -> toast("You have fallen... Oakhaven's fire calls you back.", 0xFFE0453A)
        is GameEvent.BossSlain -> toast("${e.type.displayName} is slain!", 0xFFFF8C1A)
        is GameEvent.ChampionSlain -> toast("Champion slain: ${e.name}!", 0xFFFFD23A)
        is GameEvent.WaystoneAttuned -> toast("Ancient Waystone attuned: ${e.waystone.displayName}", 0xFF7FE6FF)
        is GameEvent.SealKeyClaimed -> toast("${e.key.icon} ${e.key.displayName} claimed: the lair door yields!", 0xFFFFD23A)
        is GameEvent.QuestToken -> if (e.accepted && e.progress >= e.quest.target) toast("${e.quest.title}: all ${e.quest.target} found. Return to ${e.quest.giver.displayName}.", 0xFF8FD16A)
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
  fun closeModal() = _state.update {
    // Session 14: the Loot Filter pane opened from the Bag goes back to the drawer.
    if (it.modal == Modal.LOOT_FILTER && it.filterFromDrawer) it.copy(modal = Modal.DRAWER, filterFromDrawer = false)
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

  fun equip(item: Item) = engine?.let { g ->
    val blocker = g.hero.equipBlocker(item)
    g.equip(item).also { if (!it) toast(blocker ?: "Can't equip that.", if (blocker != null) 0xFFE0453A else 0xFFF3E3BC) }
  }
  fun unequip(slot: Slot) = engine?.unequip(slot)?.also { if (!it) toast("Your bag is full.") }
  fun sell(item: Item) = engine?.sell(item)
  fun buy(item: Item) = engine?.buy(item)?.also { if (!it) toast("Not enough gold, or your bag is full.") }
  fun allocate(id: String) = engine?.allocate(id)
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
    toast("The Rift Stone by the well wakes: Shattered Crown Rifts are open.", 0xFFB98CFF)
  }

  // ---- Session 13: the Abbey Causeway bridge quest and the Shattered Crown Rifts ----
  fun acceptCausewayQuest() {
    if (engine?.acceptCausewayQuest() == true) toast("Quest accepted: ${com.example.froddom.domain.CausewayQuestState.TITLE}", 0xFFFFC53D)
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
      toast("${orb.displayName}: ${r.item.name}", r.item.rarity.color)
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
    if (engine?.buyOrb(orb) == true) toast("Bought ${orb.displayName} for ◆${orb.shardPrice}", orb.color)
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

  /** Session 9: the waystone's Reset Region. The menu closes on success so the confirmation toast is seen. */
  fun resetArea(area: ResetArea) {
    val g = engine ?: return
    if (g.resetArea(area)) _state.update { it.copy(modal = Modal.NONE) }
    drainEvents(g)
  }

  fun deposit(item: Item) {
    if (engine?.deposit(item) != true) toast("The stash chest is full.")
  }

  fun withdraw(index: Int): Item? = engine?.withdraw(index).also { if (it == null) toast("Your bag is full.") }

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

  private fun showBanner(text: String, sub: String? = null) =
    _state.update { it.copy(banner = text, bannerSub = sub, bannerId = it.bannerId + 1) }

  fun saveNow() {
    val g = engine ?: return
    saveCooldown = SAVE_INTERVAL
    val snapshot = g.saveState()
    val stash = g.stash
    val slot = _state.value.activeSlot
    g.markSaved()
    _state.update { it.copy(slots = it.slots.withSlot(slot, snapshot), stash = stash) }
    viewModelScope.launch { repo.saveSlot(slot, snapshot, stash) }
  }

  private fun List<HeroState?>.withSlot(slot: Int, hero: HeroState) = toMutableList().also { it[slot] = hero }

  companion object {
    const val TOAST_MS = 3200L
    const val SAVE_INTERVAL = 3f
  }
}
