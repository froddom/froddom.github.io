package com.example.froddom.engine

import com.example.froddom.domain.Achievement
import com.example.froddom.domain.Apex
import com.example.froddom.domain.CrownRunes
import com.example.froddom.domain.AbbeyQuestState
import com.example.froddom.domain.CausewayQuestState
import com.example.froddom.domain.ChaseUnique
import com.example.froddom.domain.UniqueMight
import com.example.froddom.domain.UniquePower
import com.example.froddom.domain.UniqueSource
import com.example.froddom.domain.RiftBiome
import com.example.froddom.domain.RiftModifier
import com.example.froddom.domain.DropTier
import com.example.froddom.domain.Progression
import com.example.froddom.domain.RiftCrests
import com.example.froddom.domain.RiftPlan
import com.example.froddom.domain.Rifts
import com.example.froddom.domain.acceptCausewayQuest
import com.example.froddom.domain.BlightedHunt
import com.example.froddom.domain.Chronicle
import com.example.froddom.domain.HuntRegion
import com.example.froddom.domain.ResetArea
import com.example.froddom.domain.ChartBonus
import com.example.froddom.domain.StarChart
import com.example.froddom.domain.StarTier
import com.example.froddom.domain.StarLenses
import com.example.froddom.domain.AttunedStars
import com.example.froddom.domain.Starfall
import com.example.froddom.domain.StarfallFate
import com.example.froddom.domain.StarOffering
import com.example.froddom.domain.MapSynthesis
import com.example.froddom.domain.StoryAct
import com.example.froddom.domain.PackRank
import com.example.froddom.domain.Vision
import com.example.froddom.domain.VisionBlueprint
import com.example.froddom.domain.Blacksmith
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.CritOverflow
import com.example.froddom.domain.Flask
import com.example.froddom.domain.ForgeAction
import com.example.froddom.domain.ForgeResult
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.Keystone
import com.example.froddom.domain.LootFilter
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.OrbCrafting
import com.example.froddom.domain.OrbExchange
import com.example.froddom.domain.QuestBoard
import com.example.froddom.domain.acceptAbbeyQuest
import com.example.froddom.domain.acceptBriarQuest
import com.example.froddom.domain.acceptRegionQuest
import com.example.froddom.domain.QuestRegion
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.QuestState
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RegionQuest
import com.example.froddom.domain.SealKey
import com.example.froddom.domain.SideObjective
import com.example.froddom.domain.SideQuest
import com.example.froddom.domain.SharedStash
import com.example.froddom.domain.StashTab
import com.example.froddom.domain.Skill
import com.example.froddom.domain.SkillSlot
import com.example.froddom.domain.Slot
import com.example.froddom.domain.Stats
import com.example.froddom.domain.Unlock
import com.example.froddom.domain.Waystone
import com.example.froddom.domain.Act2State
import com.example.froddom.domain.ActTab
import com.example.froddom.domain.Act3State
import com.example.froddom.domain.Act4State
import com.example.froddom.domain.DevPreset
import com.example.froddom.domain.ElderStep
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.random.Random

sealed interface GameEvent {
  data class LevelUp(val level: Int) : GameEvent
  data class ZoneEntered(val zone: Zone) : GameEvent
  /** Session 7: the first time the hero walks into the region of the Act in play. */
  data class ActIntro(val act: StoryAct) : GameEvent
  data class Toast(val text: String) : GameEvent
  /** Session 35: the first [type] this hero has slain: its Bestiary page is inked in. */
  data class BestiaryPage(val type: EnemyType) : GameEvent
  /** Session 115: the hero has just done the feat behind [achievement]. It may not be the account's first time. */
  data class Feat(val achievement: Achievement) : GameEvent
  /** Session 35: a Woodland Wanderer is in sight, or has left its exclusive base behind (shown in starlight teal). */
  /** Session 39: [rift] marks a Rift Base (a violet toast instead of starlight teal). */
  /** Session 54: [tint] overrides both (a Crown-Rune's own colour). */
  data class Starlight(val text: String, val rift: Boolean = false, val tint: Long? = null) : GameEvent
  data class OpenNpc(val kind: NpcKind) : GameEvent
  data class LootPicked(val item: Item) : GameEvent
  data object HeroDied : GameEvent
  data class BossSlain(val type: EnemyType) : GameEvent
  data class ChampionSlain(val name: String) : GameEvent
  data class WaystoneAttuned(val waystone: Waystone) : GameEvent
  /** Session 8: a Wing Warden fell and dropped its Lair Seal Key. */
  data class SealKeyClaimed(val key: SealKey) : GameEvent
  /** Session 8: a side quest's token was vacuumed up (progress after it). */
  /** [accepted] is false for a token picked up before its quest was taken (Session 12: it still counts later). */
  data class QuestToken(val quest: SideQuest, val progress: Int, val accepted: Boolean = true) : GameEvent
  /** Session 13: a big ribbon banner (a Rift opening, its Guardian, its closing). */
  data class Banner(val title: String, val sub: String?) : GameEvent
}

/** What the context button would do right now. */
sealed interface Interaction {
  val label: String
  data class WithNpc(val npc: Npc, override val label: String = npc.kind.prompt) : Interaction
  /**
   * Session 24: names the nearest item ("Pick up Fang-Dirk"); [more] counts the other shown items also within reach,
   * which the button adds as "+N more" (each press picks up the nearest one, or, Session 111, the one [GameEngine.cycleLoot] went to).
   */
  data class PickUp(val drop: LootDrop, val more: Int = 0) : Interaction {
    override val label: String get() = "Pick up ${drop.item?.name ?: "loot"}"
  }
}

/**
 * The real-time ARPG simulation. Pure Kotlin: the UI calls [update] once per frame with the
 * thumbstick vector, and the action methods ([useSkill], [drinkFlask], [interact], ...) on taps.
 * Persistent progress lives in [hero] (a [HeroState]) and the account-wide [stash]; everything
 * else is per-session.
 */
class GameEngine(
  initial: HeroState,
  val world: World = World(),
  seed: Long = 1L,
  initialStash: SharedStash = SharedStash(),
  /** Magic-pack / Named-Rare odds; tests that need plain creatures pass [ChampionOdds.NONE]. */
  val championOdds: ChampionOdds = ChampionOdds.DEFAULT,
  /** Session 35: the odds of each region's Woodland Wanderer per layout (tests pass 0 or 1). */
  val wandererChance: Float = Wanderers.CHANCE,
  /** Session 39: the odds of each side cellar being a Trial Gauntlet per layout (tests pass 0 or 1). */
  val trialChance: Float = Traps.TRIAL_CHANCE,
) {
  private val random = Random(seed)
  /** Champion rolls draw from their own stream, so they never shift combat or loot rolls. */
  private val championRandom = Random(seed * 31 + 7)
  /** Zone dressing re-rolls draw from their own stream too (Session 4). */
  private val layoutRandom = Random(seed * 131 + 17)
  /** Session 6: respawn timers draw from their own stream too, so they never shift loot rolls. */
  private val respawnRandom = Random(seed * 53 + 29)
  /** Session 12: quest tokens for quests not yet accepted roll here, so the loot/AI streams are unchanged. */
  private val tokenRandom = Random(seed * 71 + 13)
  /** Session 13: Grimfang's charge clock and Vane's Shadow-Steps / clones roll here (combat and loot streams unchanged). */
  private val bossRandom = Random(seed * 97 + 41)
  /** Session 13: Shattered Crown Rift plans, layouts, packs and Rift loot roll here. */
  private val riftRandom = Random(seed * 89 + 3)
  /** Session 35: the Woodland Wanderers' visits, glades and spoils roll here, so every other stream is unchanged. */
  private val wandererRandom = Random(seed * 113 + 61)
  /** Session 38: Orbs of Unmaking roll here, so every other drop comes out as before. */
  private val unmakingRandom = Random(seed * 127 + 83)
  /** Session 39: Trial Gauntlet cellars, Vane's circles and waves, and the Rift-exclusive bases roll here, so every other stream is unchanged. */
  private val trialRandom = Random(seed * 139 + 47)
  private val riftBaseRandom = Random(seed * 151 + 19)
  /** Session 49: Vespera's falling ceiling. */
  private val finaleRandom = Random(seed * 157 + 29)
  /** Session 50: how far under its ceiling each drop's item level lands ([DropTier]), and which early-Rift materials are held back. */
  private val levelRandom = Random(seed * 163 + 37)
  private val materialRandom = Random(seed * 167 + 43)
  /** Session 54: dropped Crown-Runes, on their own stream. */
  private val runeRandom = Random(seed * 173 + 59)
  /** Session 55: Rift Crests, Exalts from Act II's bosses, and the crits of a Crest's creatures, on their own stream. */
  private val crestRandom = Random(seed * 179 + 67)
  /** Session 56: Krag's and Vespera's own Uniques, on their own stream. */
  private val uniqueRandom = Random(seed * 181 + 71)
  /** Session 60: which of Act III's garrison are champions. */
  private val spireRandom = Random(seed * 191 + 79)
  /** Session 61: the Clockwork Belfry's champions. */
  private val belfryRandom = Random(seed * 193 + 83)
  /** Session 65: and the Summit's. */
  private val summitRandom = Random(seed * 197 + 89)
  /** Session 69: and the Starfall Sanctum's. */
  private val starfallRandom = Random(seed * 199 + 97)
  /** Session 70: and the Astral Causeway's. */
  private val starRoadRandom = Random(seed * 211 + 101)
  /** Session 71: and the Star-Crown Observatory's. */
  private val observatoryRandom = Random(seed * 223 + 103)
  /** Session 79: and the Runesaw Halls' and the Gilded Mews'. */
  private val hallsRandom = Random(seed * 227 + 107)
  private val mewsRandom = Random(seed * 229 + 109)
  /** Session 74: Visions' packs, and Star-Lenses wherever they drop. */
  private val visionRandom = Random(seed * 227 + 107)
  /** Session 75: the Set pieces of the Rifts, the Visions and the late bosses. */
  private val setRandom = Random(seed * 229 + 109)
  private val loot = LootGenerator(random, initial.nextItemId)

  var hero: HeroState = initial
    private set
  var stats: Stats = initial.stats
    private set
  /** Session 38: the powers of the Uniques worn, kept up by [setHero]. */
  var powers: Set<UniquePower> = initial.powers
    private set
  /** Session 56: the item level each power works at ([UniqueMight]). */
  private var powerLevels: Map<UniquePower, Int> = initial.equipment.powerLevels
  /** The Shared Stash Chest; the ViewModel persists it whenever [stashDirty] is set. */
  var stash: SharedStash = initialStash
    private set

  // ---- Hero body ----
  /** Session 60: a saved game wakes the hero in the safe hub of the Act they left off in ([HeroState.resumeAt]). */
  var pos: Vec2 = world.resumeSpot(initial.resumeAt)
    private set
  var facing: Float = 0f
    private set
  var hp: Float = stats.maxHp.toFloat()
    internal set
  var mana: Float = stats.maxMana.toFloat()
    private set
  var dashTimer = 0f
    private set
  /** Stuffing Roar's Patchwork Absorb Shield, or (Session 64) Soul Siphon's Blood-Ward: HP points, and the time left. */
  var shield = 0f
    private set
  var shieldTimer = 0f
    private set
  /** Fluff Cyclone spin time left. */
  var cycloneTimer = 0f
    private set
  /** Session 6: the Teddy Guardian's Stuffing Rage, 0..[HeroClass.MAX_RAGE]; always 0 for the other heroes. */
  var rage = 0f
    private set
  /** Damage multiplier of each pulse of the current Fluff Cyclone (set by the Rage it spent). */
  var cyclonePower = 0f
    private set
  /** Stuffing Roar's Thorns: while above 0, creatures that hit the bear take damage back. */
  var thornsTimer = 0f
    private set
  /** Session 6: the Paladin's next Sunbeam Slash in the combo (0, 1, or 2 = the crescent finisher). */
  var comboStep = 0
    private set
  private var lastSlashTime = -10f
  /** Seconds since the hero last dealt or took damage: Rage drains once this passes [RAGE_IDLE_DELAY]. */
  var sinceCombat = 99f
    private set
  /** 0..1 through a Belly-Flop Leap, or null when not leaping (the renderer arcs the hero). */
  val leapProgress: Float? get() = if (leaping && dashTotal > 0f) (1f - dashTimer / dashTotal).coerceIn(0f, 1f) else null
  var deadTimer = 0f
    private set
  var walking = false
    private set
  /** Session 7 sprites: seconds since the hero's last skill (the action frame holds for 0.22 s). */
  var sinceAction = 99f
    private set
  /** Session 7 sprites: hit-flash timer, set whenever a blow lands on the hero. */
  var hurtFlash = 0f
    private set
  /** Session 7: seconds since each town NPC (by index in [World.npcs]) last greeted the hero. */
  val npcGreet = HashMap<Int, Float>()
  private val npcInRange = HashSet<Int>()
  var time = 0f
    private set
  val heroDead: Boolean get() = deadTimer > 0f
  private val cooldowns = FloatArray(SkillSlot.entries.size)
  private val cooldownTotals = FloatArray(SkillSlot.entries.size) { 1f }
  private var dashDir = Vec2.ZERO
  private var dashSpeed = DASH_SPEED
  private var dashTotal = 0f
  private var leaping = false
  private var cycloneTick = 0f
  private var invulnTimer = 0f

  // ---- Session 63: the balance bot's ears ([CombatLog]); null in the game itself ----
  var combatLog: CombatLog? = null
  /** What the damage and healing being dealt right now comes from, and what is about to hurt the hero when no creature's own swing is. */
  private var origin = Origin.OTHER
  private var threat: String? = null

  private inline fun from(what: String, body: () -> Unit) {
    val was = origin
    origin = what
    body()
    origin = was
  }

  private inline fun threatened(by: String, body: () -> Unit) {
    val was = threat
    threat = by
    body()
    threat = was
  }

  /** Seconds since the hero last lost health (Session 26: also holds the flinch frame a moment past the hit flash). */
  var sinceHurt = 10f
    private set
  private var manaToastCooldown = 0f
  /** Chilled by a Chilling champion: slower until this runs out. */
  var chillTimer = 0f
    private set
  /** Swift Scavenger's post-kill haste. */
  var hasteTimer = 0f
    private set
  /** Session 39: slowed by a spike grate ([Traps.SPIKE_SLOW]) until this runs out. */
  var trapSlowTimer = 0f
    private set
  /** Session 49: slowed by a Shadow Clone's blade ([CLONE_SLOW]) until this runs out. */
  var cloneSlowTimer = 0f
    private set
  /** Session 52: a Spore-Mire Stalker's venom, and a Void-Root Tendril's pulse. Only the heavier of the two slows. */
  var toxinTimer = 0f
    private set
  var pulseSlowTimer = 0f
    private set
  /** Session 50: stunned by being thrown into a wall: no walking, skills, flask or talk until this runs out. */
  var heroStunTimer = 0f
    private set
  /** Session 50: Krag's Geode Slam throwing the hero: which way, how many tiles are left, and the level of the blow. */
  private var knockDir = Vec2.ZERO
  private var knockLeft = 0f
  private var knockLevel = 0
  private var knockMight = 1f
  private var knockSlams = true
  /** Session 50: thrown through the air or stunned: the hero can do nothing. */
  val helpless: Boolean get() = knockLeft > 0f || heroStunTimer > 0f
  /**
   * Session 41: a Guillotine Cleaver's Bleed: while [bleedTimer] runs, every second the hero spends moving costs [bleedPerSecond]
   * (taken every [Traps.BLEED_TICK] s, past armour). Standing still stops the bleeding; a sip of the Healing Flask stanches it.
   */
  var bleedTimer = 0f
    private set
  var bleedPerSecond = 0f
    private set
  private var bleedPending = 0f
  private var bleedTick = 0f
  /** Session 41: which beat each cleaver (by index in [World.traps]) last slammed in, for its sound. */
  private val cleaverSlams = HashMap<Int, Long>()
  /** Session 43: the last ratchet click / clank heard from each spike plate (beat × 2, +1 once exposed). */
  private val plateSounds = HashMap<Int, Long>()
  /** Which beat each spike grate (by index in [World.traps]) last struck the hero in, and the fire jets' shared burn clock. */
  private val trapStruck = HashMap<Int, Long>()
  /** Session 42: where the hero stood when the traps last looked, so a dash or blink is checked along the whole way it covered. */
  private var trapFrom: Vec2? = null
  private var fireTick = 0f
  /** Session 38: Wind-Stride's Haste, Twin Volley's count of basic attacks, and time toward Passive Flask Recharge's next charge. */
  var windTimer = 0f
    private set
  /** Session 56: the Void-Root Striders' haste, and the breathers between two Geode Shockwaves, two Spore-Pulses and two sears of the Sun-Lantern. */
  var snareTimer = 0f
    private set
  private var quakeTimer = 0f
  private var pulseTimer = 0f
  private var searTimer = 0f
  /** Geode Shockwaves on their way (where, and how hard): they burst after every loop that struck the blows is done ([settleQuakes]). */
  private val quakes = ArrayList<Pair<Vec2, Float>>()
  /** Session 67: sunlances on their way, like the quakes; the blows counted towards the next; the shades waiting to strike (where, when, how hard). */
  private val sunlances = ArrayList<Pair<Vec2, Float>>()
  private var sunBlows = 0
  private var lanceTimer = 0f
  private val shades = ArrayList<Triple<Vec2, Float, Float>>()
  private var lastLightTimer = 0f
  /** Session 71: Sanctuary Dome (Aurelion's Astral Crown): where it stands, and how long still. */
  var domeAt: Vec2 = Vec2.ZERO
    private set
  var domeTimer = 0f
    private set
  private var basicAttacks = 0
  private var flaskTimer = 0f
  /** The Ember-Step trail still being drawn out behind a dash. */
  private var laying: EmberTrail? = null
  /** Session 21 (Weasel Skirmisher): Shadow-Step Lunge's and Smoke & Cloak's Evasion buffs, and the sure crit. */
  var lungeEvasionTimer = 0f
    private set
  var cloakTimer = 0f
    private set
  /** Smoke & Cloak: the next hero hit is a guaranteed Critical Strike. */
  var sureCrit = false
    private set
  /** Seconds since Smoke & Cloak was cast (the sprite shows its smoke pose briefly). */
  var sinceSmoke = 99f
    private set
  /** The Combat Shrine blessing on the hero (Session 4), and how long it has left. */
  var blessing: ShrineKind? = null
    private set
  var blessingTimer = 0f
    private set

  // ---- World contents ----
  /**
   * Elite camp creatures come after the fixed spawns, and Grimfang's minion pool after them (Session 8).
   * Session 13 appends Vane's Shadow Clone pool, the Shattered Crown Rift pool and the Rift Guardian.
   */
  private val eliteStart = world.spawns.size
  private val minionStart = eliteStart + world.eliteSlots.size
  private val cloneStart = minionStart + MINION_POOL
  /** Session 39: Vane's court: three Inquisitor Acolytes and two Mirror Projections. */
  private val courtStart = cloneStart + VANE_CLONE_POOL
  private val riftStart = courtStart + COURT_POOL
  private val ambushStart = riftStart + RIFT_POOL + 1
  private val wandererStart = ambushStart + WildEvent.POOL
  /** Session 43: the Trap Proving Ground's two slow patrol guards, after the Wanderers. */
  private val provingStart = wandererStart + Wanderers.BY_ZONE.size
  /** Session 45: Act II's residents (the Fungal Wilds' and Crystal Galleries' packs, the three Blight-Geodes, Krag), then Quest V's ambush pool. */
  private val deepStart = provingStart + world.provingPatrols.size
  private val deepSpawns: List<SpawnPoint> =
    Deepdelve.WILDS_CAMPS.map { (t, p) -> SpawnPoint(t, world.wilds(p)) } + Deepdelve.GALLERY_CAMPS.map { (t, p) -> SpawnPoint(t, world.gallery(p)) } +
      Deepdelve.GEODES.map { SpawnPoint(EnemyType.BLIGHT_GEODE, world.gallery(it)) } + SpawnPoint(EnemyType.KRAG, world.gallery(Deepdelve.KRAG_HOME)) +
      // Session 49: the Sunken Mycelium's guards and the Hollow Throne.
      Deepdelve.MYCELIUM_CAMPS.map { (t, p) -> SpawnPoint(t, world.mycelium(p)) } +
      Deepdelve.TENDRILS.map { SpawnPoint(EnemyType.VOID_TENDRIL, world.throne(it)) } + SpawnPoint(EnemyType.VESPERA, world.throne(Deepdelve.VESPERA_HOME)) +
      // Session 52: the Petrified Root-Vaults (Session 89: no seals any more), then the Throne's island and Tendril guards.
      Deepdelve.VAULTS_CAMPS.map { (t, p) -> SpawnPoint(t, world.vaults(p)) } +
      Deepdelve.ISLAND_GUARDS.map { (t, p) -> SpawnPoint(t, world.throne(p)) } +
      Deepdelve.TENDRIL_GUARDS.flatten().map { (t, p) -> SpawnPoint(t, world.throne(p)) }
  private val escortStart = deepStart + deepSpawns.size
  /** Session 49: the Cave-Newts Vespera calls (summons: no loot, no quest credit). */
  private val broodStart = escortStart + Deepdelve.AMBUSH_POOL
  /** Session 55: more Rift creatures, for the bigger packs behind a Crest. */
  private val surplusStart = broodStart + Deepdelve.VESPERA_NEWTS
  /** Session 58: the Crystal-Shell Beetles Krag calls (summons: no loot, no quest credit). */
  private val beetleStart = surplusStart + RIFT_SURPLUS
  /** Session 60: Act III's residents, the Sunstone Approach's garrison. */
  private val spireStart = beetleStart + KragFight.POOL
  /** Session 61: the Clockwork Belfry's garrison, Corvus last. */
  private val belfryStart = spireStart + SunstoneApproach.CAMPS.size
  /** Session 65: the Summit's garrison, Solarius last; and the Clockwork Sentinels he calls. */
  private val summitStart = belfryStart + ClockworkBelfry.CAMPS.size + 1
  private val sentinelStart = summitStart + SunstoneSummit.CAMPS.size + 1
  /** Session 69: the Starfall Sanctum's keepers, Aelira last. */
  private val starfallStart = sentinelStart + SolariusFight.SENTINELS
  /** Session 70: the Astral Causeway's garrison, Malakor last. */
  private val starRoadStart = starfallStart + StarfallSanctum.CAMPS.size + 1
  /** Session 71: the Star-Crown Observatory's garrison, Aurelion last, and then his Astral Minions. */
  private val observatoryStart = starRoadStart + AstralCauseway.CAMPS.size + 1
  private val astralMinionStart = observatoryStart + StarCrownObservatory.CAMPS.size + 1
  /** Session 79: the Runesaw Halls' garrison, Hrungar last, and the Gilded Mews', Ysolde last. */
  private val hallsStart = astralMinionStart + AurelionFight.MINIONS
  private val mewsStart = hallsStart + RunesawHalls.CAMPS.size + 1
  private val visionStart = mewsStart + GildedMews.CAMPS.size + 1
  /** Session 89: the falconers who come for the Great Sun-Standard ([StandardHold]), after the Visions' pool. */
  private val holdStart = visionStart + VISION_POOL + 1
  /** Session 99: Mycelia's Chitin Swarmers. */
  private val swarmStart = holdStart + StandardHold.POOL
  val enemies: List<Enemy> = world.spawns.mapIndexed { i, s -> Enemy(i, s.type, s.pos) } +
    world.eliteSlots.mapIndexed { i, slot -> Enemy(world.spawns.size + i, slot.type, world.eliteHome(slot)) } +
    List(MINION_POOL) { i -> dormant(Enemy(minionStart + i, EnemyType.BRIAR_RAT, world.lair(Lair.ROOT_DEN).bossHome)).apply { minion = true } } +
    List(VANE_CLONE_POOL) { i ->
      dormant(Enemy(cloneStart + i, EnemyType.VANE_SHADOW, world.lair(Lair.INQUISITORS_COURT).bossHome)).apply { minion = true }
    } +
    List(COURT_POOL) { i ->
      val type = if (i < ACOLYTES) EnemyType.INQUISITOR_ACOLYTE else EnemyType.VANE_MIRROR
      dormant(Enemy(courtStart + i, type, world.lair(Lair.INQUISITORS_COURT).bossHome)).apply { minion = true }
    } +
    List(RIFT_POOL + 1) { i ->
      dormant(Enemy(riftStart + i, EnemyType.RIFT_SHADE, world.riftBox.let { Vec2(it.left + 4f, 40f) })).apply {
        rift = true
        riftGuardian = i == RIFT_POOL
      }
    } +
    List(WildEvent.POOL) { i -> dormant(Enemy(ambushStart + i, EnemyType.BRIAR_RAT, world.events.first().pos)).apply { ambusher = true } } +
    Wanderers.BY_ZONE.entries.mapIndexed { i, (z, type) -> dormant(Enemy(wandererStart + i, type, Wanderers.glades(world, z).first().center)) } +
    world.provingPatrols.mapIndexed { i, beat ->
      dormant(Enemy(provingStart + i, EnemyType.INQUISITION_SENTRY, beat.first())).apply { proving = true; patrolBeat = beat }
    } +
    deepSpawns.mapIndexed { i, sp -> Enemy(deepStart + i, sp.type, sp.pos).apply { flankSide = if (i % 2 == 0) 1f else -1f } } +
    List(Deepdelve.AMBUSH_POOL) { i ->
      dormant(Enemy(escortStart + i, EnemyType.CAVE_NEWT, world.pipRoad.first())).apply { escortAmbusher = true; flankSide = if (i % 2 == 0) 1f else -1f }
    } +
    List(Deepdelve.VESPERA_NEWTS) { i ->
      dormant(Enemy(broodStart + i, EnemyType.CAVE_NEWT, world.throne(Deepdelve.VESPERA_HOME))).apply { minion = true; flankSide = if (i % 2 == 0) 1f else -1f }
    } +
    List(RIFT_SURPLUS) { i -> dormant(Enemy(surplusStart + i, EnemyType.RIFT_SHADE, world.riftBox.let { Vec2(it.left + 4f, 40f) })).apply { rift = true } } +
    List(KragFight.POOL) { i -> dormant(Enemy(beetleStart + i, EnemyType.CRYSTAL_BEETLE, world.gallery(Deepdelve.KRAG_HOME))).apply { minion = true } } +
    SunstoneApproach.CAMPS.mapIndexed { i, (t, p) -> Enemy(spireStart + i, t, world.spire(p)).apply { flankSide = if (i % 2 == 0) 1f else -1f } } +
    (ClockworkBelfry.CAMPS + (EnemyType.BELFRY_MASTER to ClockworkBelfry.CORVUS)).mapIndexed { i, (t, p) -> Enemy(belfryStart + i, t, world.belfry(p)).apply { flankSide = if (i % 2 == 0) 1f else -1f } } +
    (SunstoneSummit.CAMPS + (EnemyType.ARCHON_SOLARIUS to SunstoneSummit.SOLARIUS)).mapIndexed { i, (t, p) -> Enemy(summitStart + i, t, world.summit(p)).apply { flankSide = if (i % 2 == 0) 1f else -1f } } +
    List(SolariusFight.SENTINELS) { i -> dormant(Enemy(sentinelStart + i, EnemyType.CLOCKWORK_SENTINEL, world.summit(SunstoneSummit.SOLARIUS))).apply { minion = true } } +
    (StarfallSanctum.CAMPS + (EnemyType.STAR_SEER_AELIRA to StarfallSanctum.AELIRA)).mapIndexed { i, (t, p) -> Enemy(starfallStart + i, t, world.starfall(p)).apply { flankSide = if (i % 2 == 0) 1f else -1f } } +
    (AstralCauseway.CAMPS + (EnemyType.LORD_MALAKOR to AstralCauseway.MALAKOR)).mapIndexed { i, (t, p) -> Enemy(starRoadStart + i, t, world.starRoad(p)).apply { flankSide = if (i % 2 == 0) 1f else -1f } } +
    (StarCrownObservatory.CAMPS + (EnemyType.SOVEREIGN_AURELION to StarCrownObservatory.AURELION)).mapIndexed { i, (t, p) -> Enemy(observatoryStart + i, t, world.observatory(p)).apply { flankSide = if (i % 2 == 0) 1f else -1f } } +
    List(AurelionFight.MINIONS) { i -> dormant(Enemy(astralMinionStart + i, EnemyType.ASTRAL_MINION, world.observatory(StarCrownObservatory.AURELION))).apply { minion = true } } +
    (RunesawHalls.CAMPS + (EnemyType.LAST_SMELTER to RunesawHalls.HRUNGAR)).mapIndexed { i, (t, p) -> Enemy(hallsStart + i, t, world.halls(p)).apply { flankSide = if (i % 2 == 0) 1f else -1f } } +
    (GildedMews.CAMPS + (EnemyType.FALCON_MARSHAL to GildedMews.YSOLDE)).mapIndexed { i, (t, p) -> Enemy(mewsStart + i, t, world.mews(p)).apply { flankSide = if (i % 2 == 0) 1f else -1f } } +
    List(VISION_POOL + 1) { i ->
      dormant(Enemy(visionStart + i, EnemyType.RIFT_SHADE, world.visionBox.let { Vec2(it.left + 4f, 40f) })).apply {
        rift = true
        vision = true
        riftGuardian = i == VISION_POOL
      }
    } +
    List(StandardHold.POOL) { i ->
      dormant(Enemy(holdStart + i, EnemyType.SUN_FALCONER, world.mews(GildedMews.STANDARD))).apply { minion = true; flankSide = if (i % 2 == 0) 1f else -1f }
    } +
    List(VisionGuardianFight.BROOD_MOST) { i -> dormant(Enemy(swarmStart + i, EnemyType.CHITIN_SCARAB, world.visionBox.let { Vec2(it.left + 4f, 40f) })).apply { minion = true } }
  /** Session 29: the side clearings' mini-events, by region ([Npc.id]). */
  val wildEvents: List<WildEvent> = world.events.map { n -> ZoneDressing.ZONES[n.id].let { WildEvent(n, it, WildEvent.WAVES.getValue(it)) } }
  /** The automap's fog over every area visited this session, wild regions starting from what the hero's save has uncovered. */
  private val fogs = HashMap<Area, Fog>()
  private val mapped = HashMap<ResetArea, Fog>()
  private var fogTimer = 0f
  private fun dormant(e: Enemy): Enemy = e.apply { hp = 0f; state = AiState.DEAD }
  fun isElite(e: Enemy): Boolean = e.id in eliteStart until minionStart
  /** Grimfang's summoned Thornrats that are up right now. */
  fun liveMinions(): List<Enemy> = enemies.filter { it.minion && it.alive && it.type == EnemyType.BRIAR_RAT }
  /** Session 13: High Inquisitor Vane's Shadow Clones that are up right now. */
  fun liveClones(): List<Enemy> = enemies.filter { it.minion && it.alive && it.type == EnemyType.VANE_SHADOW }
  /** Session 39: the Inquisitor Acolytes channelling Vane's ward, and his Mirror Projections, that are up right now. */
  fun liveAcolytes(): List<Enemy> = enemies.filter { it.minion && it.alive && it.type == EnemyType.INQUISITOR_ACOLYTE }
  fun liveMirrors(): List<Enemy> = enemies.filter { it.minion && it.alive && it.type == EnemyType.VANE_MIRROR }
  private val courtPool: List<Enemy> get() = enemies.subList(courtStart, courtStart + COURT_POOL)
  /** Session 13: the Rift creature pool (Guardian last). */
  private val riftPool: List<Enemy> get() = enemies.subList(riftStart, riftStart + RIFT_POOL) + enemies.subList(surplusStart, surplusStart + RIFT_SURPLUS)
  val riftGuardian: Enemy get() = enemies[riftStart + RIFT_POOL]
  /** Session 74: a Vision's creatures, and its Guardian. */
  private val visionPool: List<Enemy> get() = enemies.subList(visionStart, visionStart + VISION_POOL)
  private val swarm: List<Enemy> get() = enemies.subList(swarmStart, swarmStart + VisionGuardianFight.BROOD_MOST)
  fun liveSwarmers(): List<Enemy> = swarm.filter { it.alive }
  val visionGuardian: Enemy get() = enemies[visionStart + VISION_POOL]
  /** Combat Shrines (by [Npc.id]) prayed at since the last zone reset. */
  val usedShrines = mutableSetOf<Int>()
  val projectiles = mutableListOf<Projectile>()
  val hexFields = mutableListOf<HexField>()
  /** Session 6: the Paladin's Sanctuary Ward (at most one). */
  val wards = mutableListOf<SanctuaryWard>()
  /** Session 21: the Weasel's Smoke & Cloak clouds (at most one). */
  val smokes = mutableListOf<SmokeCloud>()
  /** Session 56: the Void-Root Snares on the ground. */
  val snares = mutableListOf<VoidSnare>()
  /** Session 38: burning Ember-Step trails. */
  val embers = mutableListOf<EmberTrail>()
  val effects = mutableListOf<Fx>()
  val floats = mutableListOf<FloatingText>()
  val drops = mutableListOf<LootDrop>()
  val hazards = mutableListOf<Hazard>()

  // Frame-loop snapshots. A loop that can run gameplay callbacks (hurtHero, damageEnemy -> kill) walks a
  // copy of its list taken when the loop starts: a kill may append a Molten death nova, a lethal hit
  // clears projectiles/hazards/wards, and mutating a list mid-iteration throws ConcurrentModificationException.
  // New entities spawned during the loop are picked up next frame. The buffers are reused, so no per-frame garbage.
  private val hazardPass = ArrayList<Hazard>()
  private val projectilePass = ArrayList<Projectile>()
  private val hexPass = ArrayList<HexField>()
  private val wardPass = ArrayList<SanctuaryWard>()
  private val emberPass = ArrayList<EmberTrail>()

  /** Runs [action] over a snapshot of [list] held in [buffer] (see [hazardPass]). */
  private inline fun <T> forEachSnapshot(list: List<T>, buffer: ArrayList<T>, action: (T) -> Unit) {
    buffer.clear()
    buffer.addAll(list)
    try {
      for (x in buffer) action(x)
    } finally {
      buffer.clear()
    }
  }
  /** Treasure chests (by [Npc.id]) opened since the last campfire rest. */
  val openedChests = mutableSetOf<Int>()
  var shopStock: List<Item> = emptyList()
    private set
  var zone: Zone = world.zoneAt(pos)
    private set
  val events = ArrayDeque<GameEvent>()
  /** Session 32: the sounds this frame calls for, drained by the UI like [events]. One of each at most, so it never grows. */
  val cues = ArrayDeque<SoundCue>()
  private fun cue(c: SoundCue) { if (c !in cues) cues += c }

  /** True when [hero] changed since the last [markSaved]. */
  var dirty = false
    private set
  /** True when [stash] changed since the last [markSaved]. */
  var stashDirty = false
    private set
  private var nextDropId = 1

  /** Session 35: the Wanderers the hero has already been told of ([noticeWanderers]). */
  private val noticed = mutableSetOf<Int>()

  /** Session 27: the areas walked since their layout was last rolled (see [freshenWilds]). */
  private val trodden = mutableSetOf<ResetArea>()
  /** Session 52: which Tendrils the hero has severed this session. */
  private val severed = mutableSetOf<Int>()

  init {
    // Session 39: the side cellars' creatures stand two levels above their region ("Pit-style" side rooms).
    for (e in enemies) if (!e.pooled && world.zoneAt(e.home).isCellar) {
      e.levelBonus = Cellar.LEVEL_BONUS
      e.hp = e.maxHp
    }
    // Session 52: the Hollow Throne's guards know their post.
    islandGuards().forEachIndexed { i, e -> e.post = world.throneIslands[i] }
    tendrilGuards().forEachIndexed { i, e -> e.guardOf = i / 2 }
    (islandGuards() + tendrilGuards()).forEach { e ->
      e.levelBonus = Deepdelve.THRONE_GUARD_BONUS
      e.hp = e.maxHp
    }
    // Session 61: the Belfry's garrison is the Approach's, three levels on.
    belfryGarrison().forEach { e ->
      if (e.type != EnemyType.BELFRY_MASTER) e.levelBonus = ClockworkBelfry.GARRISON_BONUS
      e.hp = e.maxHp
    }
    // Session 65: and the Summit's, six.
    summitGarrison().forEach { e ->
      if (e.type != EnemyType.ARCHON_SOLARIUS) e.levelBonus = SunstoneSummit.GARRISON_BONUS
      e.hp = e.maxHp
    }
    // Session 70: the Astral Causeway's is the Starfall Sanctum's, four on.
    roadGarrison().forEach { e ->
      if (e.type != EnemyType.LORD_MALAKOR) e.levelBonus = AstralCauseway.GARRISON_BONUS
      e.hp = e.maxHp
    }
    // Session 71: and the Observatory's, seven.
    observatoryGarrison().forEach { e ->
      if (e.type != EnemyType.SOVEREIGN_AURELION) e.levelBonus = StarCrownObservatory.GARRISON_BONUS
      e.hp = e.maxHp
    }
    // Session 79: the cave folk who moved into the Runesaw Halls, and the Mews' garrison.
    hallsGarrison().forEach { e ->
      if (e.type.zone != Zone.RUNESAW_HALLS) e.levelBonus = RunesawHalls.CAVE_BONUS
      e.hp = e.maxHp
    }
    mewsGarrison().forEach { e ->
      if (e.type != EnemyType.FALCON_MARSHAL) e.levelBonus = GildedMews.GARRISON_BONUS
      e.hp = e.maxHp
    }
    // Session 89: Gorrath walks his Vaults.
    rootWarden.round = Deepdelve.WARDEN_ROUND.map(world::vaults)
    syncAct2()
    restockShop()
    redressZones()
    rollChampions(enemies)
    keepWardsDown()
  }

  /** Session 39: rolls whether [c] is laid out as a Trial Gauntlet ([Traps.TRIAL_CHANCE]) on its own stream. */
  private fun rollTrial(c: Cellar) = world.setTrial(c, trialRandom.nextFloat() < trialChance)

  /** Re-rolls every wild zone's dressing and moves the elite camps to their new sites. */
  private fun redressZones() {
    world.redress(layoutRandom.nextLong())
    trodden.clear()
    for (e in enemies) if (rehome(e)) e.reset()
    Wanderers.BY_ZONE.keys.forEach { rollWanderer(it) }
    world.cellars.forEach { rollTrial(it) }
  }

  /** Session 27: gives [e] its home under the current layout; false for creatures of the pools (they have none). */
  private fun rehome(e: Enemy): Boolean {
    e.home = when {
      e.id < eliteStart -> world.spawnHome(e.id)
      isElite(e) -> world.eliteHome(world.eliteSlots[e.id - eliteStart])
      else -> return false
    }
    return true
  }

  // ---- Session 35: the Woodland Wanderers ----

  /** The Woodland Wanderers about right now (usually none). */
  fun wanderers(): List<Enemy> = enemies.subList(wandererStart, provingStart).filter { it.alive }
  private fun wandererOf(z: Zone): Enemy? = Wanderers.BY_ZONE.keys.indexOf(z).takeIf { it >= 0 }?.let { enemies[wandererStart + it] }

  /** A region freshly laid out: whoever was there has moved on, and [wandererChance] of the time its Wanderer comes by. */
  private fun rollWanderer(z: Zone) {
    val e = wandererOf(z) ?: return
    dormant(e)
    noticed -= e.id
    if (wandererRandom.nextFloat() < wandererChance) settleWanderer(e, z)
  }

  private fun settleWanderer(e: Enemy, z: Zone) {
    val homes = enemies.filter { !it.pooled && world.zoneAt(it.home) == z }.map { it.home }
    e.home = Wanderers.spot(world, z, e.type, homes, wandererRandom) ?: return
    e.reset()
  }

  /** The first time the hero lays eyes on a Wanderer, a word of starlight says so. */
  private fun noticeWanderers() {
    for (i in wandererStart until provingStart) {
      val e = enemies[i]
      if (!e.alive || e.id in noticed || e.pos.dist(pos) > Wanderers.NOTICE_RANGE || !world.lineOfSight(pos, e.pos)) continue
      noticed += e.id
      events += GameEvent.Starlight("✦ A Woodland Wanderer: the ${e.type.displayName}!")
      cue(SoundCue.SHRINE)
    }
  }

  /**
   * A Wanderer's spoils: [Wanderers.BASE_CHANCE] of the time its exclusive base; otherwise something Magic or better.
   * Always a purse (the Niffler-Mole's sack is three times as full), an orb and, past Briar Hollow, Forge Shards.
   */
  private fun dropWandererSpoils(e: Enemy, mf: Int) {
    val lvl = dropLevel(e)
    if (wandererRandom.nextFloat() < Wanderers.BASE_CHANCE) {
      val item = loot.rollWandererBase(Wanderers.baseOf(e.type).name, lvl)
      dropItem(item, e.pos + Vec2(0f, 0.5f))
      float("RARE BASE!", e.pos + Vec2(0f, -1.7f), FloatKind.INFO, 2f)
      events += GameEvent.Starlight("✦ Rare Base! ${item.baseName}")
      cue(SoundCue.LOOT)
    } else {
      dropItem(loot.roll(itemLevel = lvl, areaLevel = lootCeiling(e), minRarity = Rarity.MAGIC, magicFind = 15 + mf), e.pos + Vec2(0f, 0.5f))
    }
    val purse = e.type.level * 6 + wandererRandom.nextInt(e.type.level * 4)
    dropGold(if (e.type == EnemyType.GILDED_NIFFLER_MOLE) purse * 3 else purse, e.pos + Vec2(0.7f, 0.2f))
    if (e.type.zone != Zone.BRIAR_HOLLOW) dropShards(e.type.level / 2 + wandererRandom.nextInt(5), e.pos + Vec2(-0.7f, 0.2f))
    dropOrb(campaignOrb(e.type.zone), e.pos + Vec2(0.4f, -0.5f))
  }

  // ---- Session 27: every trip out of town finds the wilds laid out anew ----

  /**
   * Once the hero is back in Oakhaven's square (from where no changing ground is in sight, [WildPaths.HOME_X]), every
   * area they walked gets a fresh layout for the next trip out.
   */
  private fun freshenWilds() {
    if (zone != Zone.OAKHAVEN_WATCH) {
      resetAreaOf(zone)?.let { trodden += it }
      return
    }
    if (trodden.isEmpty() || pos.x > FRESHEN_MAX_X || pos.y < FRESHEN_MIN_Y) return
    // Session 30: a region a Town Portal still leads back to is kept just as it was left, until that portal is gone.
    val held = world.returnPortalTo?.let { resetAreaOf(world.zoneAt(it)) }
    val due = trodden.filter { it != held }
    due.forEach { relay(it) }
    trodden -= due.toSet()
  }

  /**
   * Re-rolls [area]'s layout but keeps the hero's progress there (Session 9's persistent regions): the slain stay slain, the
   * wounded keep their wounds, and as many chests, shrines and crates as were used up are already used up. Unclaimed
   * loot stays where it lies, nudged clear of anything now standing on it.
   */
  private fun relay(area: ResetArea) {
    val wild = ZoneDressing.LAYOUT_ZONES.firstOrNull { resetAreaOf(it) == area } ?: return
    val locals = enemies.filter { !it.pooled && world.zoneAt(it.home) == wild }
    val opened = openedChests.count { it < VisionExtras.IDS && world.zoneAt(world.chests[it]) == wild }
    val prayed = usedShrines.count { it < VisionExtras.IDS && world.zoneAt(world.dressing.shrines[it].second) == wild }
    val smashed = world.breakables.count { it.zone == wild && it.broken }
    redressZone(wild)
    openedChests += world.chests.indices.filter { world.zoneAt(world.chests[it]) == wild }.take(opened)
    usedShrines += world.dressing.shrines.indices.filter { world.zoneAt(world.dressing.shrines[it].second) == wild }.take(prayed)
    world.breakables.filter { it.zone == wild }.take(smashed).forEach { it.broken = true }
    for (e in locals) {
      rehome(e)
      if (!e.alive) continue
      val wounds = e.hp
      e.reset()
      e.hp = wounds
    }
    // Session 35: a Wanderer still about only moves to another glade (no new roll: a walk home and back is not a fresh region).
    wandererOf(wild)?.takeIf { it.alive }?.let { e ->
      val wounds = e.hp
      settleWanderer(e, wild)
      e.hp = wounds
    }
    for (d in drops) if (world.zoneAt(d.pos) == wild) d.pos = world.resolve(d.pos, HERO_RADIUS)
  }

  /** Re-rolls one wild zone, carrying the other zones' opened chests and used shrines over to their new ids. */
  private fun redressZone(wild: Zone) {
    val remap = world.redressZone(wild, layoutRandom.nextLong())
    val chests = openedChests.mapNotNull { if (it < VisionExtras.IDS) remap.chestIds[it] else it } // an open Vision's stay as they are
    openedChests.clear(); openedChests += chests
    val shrines = usedShrines.mapNotNull { if (it < VisionExtras.IDS) remap.shrineIds[it] else it }
    usedShrines.clear(); usedShrines += shrines
  }

  /**
   * Champion rolls: the usual Magic-pack / Named-Rare odds for everyone, then each zone's elite camp is
   * forced to be a Magic pack or a Named Rare's band (unless champions are switched off entirely).
   */
  private fun rollChampions(list: List<Enemy>) {
    // Session 8: the Wing Wardens are always Named Rares, under their own names (Session 13: and Gatekeeper Vesper).
    list.filter { it.type.alwaysNamed && !it.pooled }.forEach { it.promote(MonsterRank.RARE, emptyList(), it.type.displayName) }
    val common = list.filter { !it.pooled && !it.type.alwaysNamed && !it.type.isTotem }
    val halls = common.filter { it.id in hallsStart until mewsStart } // Session 79: on a stream of their own, like every later region's
    Champions.roll(common.filter { !it.type.zone.isSpire && !it.type.zone.isAstral && it.id !in hallsStart until mewsStart }, championOdds, championRandom)
    Champions.roll(halls, ChampionOdds(magicPack = championOdds.magicPack * BELFRY_ELITES, rare = championOdds.rare * BELFRY_ELITES), hallsRandom)
    val spire = common.filter { it.type.zone.isSpire && !it.type.isBoss }.groupBy { world.zoneAt(it.home) }
    val approach = spire[Zone.SUNSTONE_APPROACH].orEmpty()
    val belfry = spire[Zone.CLOCKWORK_BELFRY].orEmpty()
    Champions.roll(approach, championOdds, spireRandom) // Session 60: on a stream of their own
    // Session 61: the Belfry's packs are picked troops, twice as often champions.
    Champions.roll(belfry, ChampionOdds(magicPack = championOdds.magicPack * BELFRY_ELITES, rare = championOdds.rare * BELFRY_ELITES), belfryRandom)
    Champions.roll(spire[Zone.SUNSTONE_SUMMIT].orEmpty(), ChampionOdds(magicPack = championOdds.magicPack * BELFRY_ELITES, rare = championOdds.rare * BELFRY_ELITES), summitRandom) // Session 65
    Champions.roll(spire[Zone.GILDED_MEWS].orEmpty(), ChampionOdds(magicPack = championOdds.magicPack * BELFRY_ELITES, rare = championOdds.rare * BELFRY_ELITES), mewsRandom) // Session 79
    // Session 69: and the Sanctum's.
    val astral = common.filter { it.type.zone.isAstral && !it.type.isBoss }.groupBy { world.zoneAt(it.home) }
    Champions.roll(astral[Zone.STARFALL_SANCTUM].orEmpty(), ChampionOdds(magicPack = championOdds.magicPack * BELFRY_ELITES, rare = championOdds.rare * BELFRY_ELITES), starfallRandom)
    // Session 70: the Causeway's elites, thicker still.
    Champions.roll(astral[Zone.ASTRAL_CAUSEWAY].orEmpty(), ChampionOdds(magicPack = championOdds.magicPack * ROAD_ELITES, rare = championOdds.rare * ROAD_ELITES), starRoadRandom)
    Champions.roll(astral[Zone.STAR_CROWN_OBSERVATORY].orEmpty(), ChampionOdds(magicPack = championOdds.magicPack * ROAD_ELITES, rare = championOdds.rare * ROAD_ELITES), observatoryRandom) // Session 71
    if (championOdds.magicPack + championOdds.rare <= 0f) return
    val elites = list.filter { isElite(it) }
    if (elites.size == 1) {
      elites.first().promote(MonsterRank.MAGIC, Champions.rollMods(championRandom, 1))
      return
    }
    elites.groupBy { world.eliteSlots[it.id - eliteStart].zone }.values.forEach { Champions.promoteElite(it, championRandom) }
  }

  /** Grimfang, the Briar Hollow's boss (in his Root-Den). */
  val boss: Enemy get() = enemies.first { it.type == EnemyType.GRIMFANG }
  /** Abbot Hollowbone, the crypts' boss (in the Ossuary Sanctum). */
  val abbot: Enemy get() = enemies.first { it.type == EnemyType.ABBOT_HOLLOWBONE }
  /** Session 4 bosses. */
  val foreman: Enemy get() = enemies.first { it.type == EnemyType.FOREMAN_IRONWHISKER }
  val inquisitor: Enemy get() = enemies.first { it.type == EnemyType.INQUISITOR_VANE }
  fun bossOf(lair: Lair): Enemy = enemies.first { it.type == lair.bossType }

  /** The foe whose health bar the HUD should show: a boss or Named Rare that is engaged, alive and close by. */
  fun engagedBoss(): Enemy? = enemies.filter {
    val sealedIn = (it.type.isBoss && world.lairAt(it.pos)?.let { l -> world.isSealed(l) } == true) || it.riftGuardian
    (it.type.isBoss || it.rank == MonsterRank.RARE || it.isWanderer) && it.alive && (it.hp < it.maxHp || sealedIn || it.awake) && it.pos.dist(pos) < 14f &&
      world.zoneAt(it.pos) == zone
  }.minByOrNull { if (it.type.isBoss) 0f else it.pos.dist(pos) }

  val chilled: Boolean get() = chillTimer > 0f

  /** Is the hero standing on their Sanctuary Ward? */
  fun inWard(): Boolean = wards.any { it.contains(pos, HERO_RADIUS) }

  fun cooldownFraction(slot: SkillSlot): Float = (cooldowns[slot.ordinal] / cooldownTotals[slot.ordinal]).coerceIn(0f, 1f)

  fun markSaved() { dirty = false; stashDirty = false }

  /** Hero state with the loot id counter folded in, ready to persist. */
  fun saveState(): HeroState =
    hero.copy(nextItemId = loot.nextId, exploration = mapped.entries.fold(hero.exploration) { ex, (area, fog) -> ex.with(area, fog.cells) })

  // =====================================================================================
  // Session 29: the automap
  // =====================================================================================

  /** The automap of the area the hero is in. */
  fun fog(): Fog {
    val area = world.areaAt(pos)
    return fogs.getOrPut(area) {
      // Only the wild regions are remembered (a lair and a cellar are small, a Rift is never the same twice).
      val region = if (zone == Zone.OAKHAVEN_WATCH) ResetArea.BRIAR else if (zone.mapped) resetAreaOf(zone) else null
      if (region == null) Fog(area) else Fog(area).let { blank -> Fog(area, hero.exploration.cells(region, blank.cells.size)) }.also { mapped[region] = it }
    }
  }

  /** Lifts the fog around the hero, a few times a second. */
  private fun explore(dt: Float) {
    fogTimer -= dt
    if (fogTimer > 0f) return
    fogTimer = FOG_TICK
    if (fog().reveal(pos) && zone.mapped) dirty = true
  }

  // =====================================================================================
  // Frame update
  // =====================================================================================

  fun update(dtRaw: Float, move: Vec2, attackHeld: Boolean) {
    val dt = dtRaw.coerceIn(0f, 0.05f)
    time += dt
    lootPick?.let { if (it !in drops || !lootReachable(it)) lootPick = null }
    ageEffects(dt)
    if (heroDead) {
      deadTimer -= dt
      if (deadTimer <= 0f) respawnHero()
      return
    }
    for (i in cooldowns.indices) cooldowns[i] = (cooldowns[i] - dt).coerceAtLeast(0f)
    thornsTimer = (thornsTimer - dt).coerceAtLeast(0f)
    invulnTimer = (invulnTimer - dt).coerceAtLeast(0f)
    shieldTimer = (shieldTimer - dt).coerceAtLeast(0f)
    if (shieldTimer <= 0f) shield = 0f
    chillTimer = (chillTimer - dt).coerceAtLeast(0f)
    cloneSlowTimer = (cloneSlowTimer - dt).coerceAtLeast(0f)
    toxinTimer = (toxinTimer - dt).coerceAtLeast(0f)
    pulseSlowTimer = (pulseSlowTimer - dt).coerceAtLeast(0f)
    heroStunTimer = (heroStunTimer - dt).coerceAtLeast(0f)
    hasteTimer = (hasteTimer - dt).coerceAtLeast(0f)
    windTimer = (windTimer - dt).coerceAtLeast(0f)
    snareTimer = (snareTimer - dt).coerceAtLeast(0f)
    quakeTimer = (quakeTimer - dt).coerceAtLeast(0f)
    lanceTimer = (lanceTimer - dt).coerceAtLeast(0f)
    lastLightTimer = (lastLightTimer - dt).coerceAtLeast(0f)
    if (domeTimer > 0f) {
      domeTimer = (domeTimer - dt).coerceAtLeast(0f)
      if (inDome()) from(Origin.DOME) { healHero(stats.maxHp * UniqueMight.domeHealPct(mightOf(UniquePower.SANCTUARY_DOME)) / 100f * dt / DOME_SECONDS, quiet = true) }
    }
    pulseTimer = (pulseTimer - dt).coerceAtLeast(0f)
    stepTimer = (stepTimer - dt).coerceAtLeast(0f)
    lungeEvasionTimer = (lungeEvasionTimer - dt).coerceAtLeast(0f)
    cloakTimer = (cloakTimer - dt).coerceAtLeast(0f)
    sinceSmoke += dt
    blessingTimer = (blessingTimer - dt).coerceAtLeast(0f)
    if (blessingTimer <= 0f) blessing = null
    manaToastCooldown -= dt
    sinceHurt += dt
    sinceCombat += dt
    sinceAction += dt
    hurtFlash = (hurtFlash - dt).coerceAtLeast(0f)
    greetNpcs(dt)
    updateHeralds(dt)

    moveHero(dt, move)
    updateBleed(dt)
    regen(dt)
    updateFlask(dt)
    updateRage(dt)
    updateCyclone(dt)
    if (attackHeld) useSkill(SkillSlot.ATTACK)

    for (e in enemies) if (!asleep(e)) updateEnemy(e, dt)
    separateEnemies()
    updateProjectiles(dt)
    updateHexFields(dt)
    updateWards(dt)
    updateEmbers(dt)
    updateSmokes(dt)
    updateSnares(dt)
    updateSunLantern(dt)
    updateVenom(dt)
    updateHazards(dt)
    updateTraps(dt)
    updateDeep(dt)
    updateSolarius(dt)
    updateWells(dt)
    updateAelira()
    updateFissures(dt)
    updateMalakor()
    updateAurelion(dt)
    walkStarRoad()
    for (e in enemies) if (e.alive) BossPose.of(e)?.let { e.poses.step(it, dt); e.closeTimer = (e.closeTimer - dt).coerceAtLeast(0f) } // Session 68: every many-posed boss, in a Rift too
    updateBurn(dt)
    updateSlag(dt)
    updateVents(dt)
    updateBossMechanics(dt)
    pickUpCurrency(dt)
    attuneNearbyWaystones()
    updateLairs()
    updateHeroPortal()
    updateBossPortals()
    updateRift()
    updateVision()
    updatePads(dt)
    settleQuakes()
    settleSunlances()
    settleShades()
    settleReflected()
    updateEvents()
    updateHold(dt)
    noticeWanderers()
    freshenWilds()
    explore(dt)
  }

  /** Session 29: an idle, unhurt creature far from the hero does nothing at all, so a region three times the size costs no more. */
  private fun asleep(e: Enemy): Boolean =
    e.alive && e.state == AiState.IDLE && e.hp >= e.maxHp && !(e.round != null && zone == e.type.zone) && (abs(e.pos.x - pos.x) > SLEEP_RANGE || abs(e.pos.y - pos.y) > SLEEP_RANGE)

  /** The hero's current run speed: gear and passives, Swift Scavenger haste, and Chill. */
  fun heroMoveSpeed(): Float {
    val haste = (if (hasteTimer > 0f) Keystone.SCAVENGER_HASTE_PCT else 0) + blessed(ShrineKind.HASTE, Blessing.HASTE_PCT) + windHaste()
    val chill = if (chillTimer > 0f) MonsterMod.CHILL_SLOW else 1f
    val spikes = if (trapSlowTimer > 0f) Traps.SPIKE_SLOW else 1f
    return CombatEngine.moveSpeed(hero.heroClass.moveSpeed, stats.moveSpeedPct + haste) * chill * spikes * (if (cloneSlowTimer > 0f) CLONE_SLOW else 1f) *
      (if (toxinTimer > 0f) TOXIN_SLOW else if (pulseSlowTimer > 0f) PULSE_SLOW else 1f) *
      curse(RiftModifier.TEMPORAL_CHAINS, RiftModifier.CHAINS_SCALE)
  }

  /** [amount] while the hero carries [kind]'s blessing, else 0. */
  private fun blessed(kind: ShrineKind, amount: Int): Int = if (blessing == kind) amount else 0

  /**
   * How far the toughest creature around outlevels the hero (also counting the area's own floor
   * level): 2 or more means Level-Gap scaling is on and the HUD warns "Danger: Under-leveled".
   */
  fun dangerGap(): Int {
    if (inHaven || heroDead) return 0
    var gap = (openMap?.plan?.monsterLevel ?: zone.levels.first) - hero.level
    for (e in enemies) {
      if (e.alive && e.pos.dist(pos) < DANGER_RADIUS && world.zoneAt(e.pos) == zone) gap = maxOf(gap, e.level - hero.level)
    }
    return gap.coerceAtLeast(0)
  }

  val underLeveled: Boolean get() = dangerGap() >= CombatEngine.LEVEL_GAP_THRESHOLD

  private fun moveHero(dt: Float, move: Vec2) {
    val m = if (move.length > 1f) move.normalized() else move
    if (helpless) {
      walking = false
      if (knockLeft > 0f) flyBack(dt)
    } else if (dashTimer > 0f) {
      val step = minOf(dt, dashTimer)
      dashTimer -= step
      // Sub-step fast movement so a dash can't tunnel through a crypt wall.
      var left = dashSpeed * step
      while (left > 0f) {
        val s = minOf(left, 0.3f)
        // Session 27: a dash bowls straight through crates and barrels (a leap clears them and smashes where it lands).
        if (!leaping) smash(pos + dashDir * s, HERO_RADIUS)
        pos = world.resolve(pos + dashDir * s, HERO_RADIUS)
        left -= s
      }
      walking = true
      if (dashTimer <= 0f && leaping) land()
    } else {
      walking = m.length > 0.1f
      if (walking) {
        // Session 6: creatures are solid. Walking into one stops the hero; it never shoves them aside.
        pos = blockedByEnemies(pos + m * (heroMoveSpeed() * dt))
        facing = m.angle
      }
    }
    pos = world.resolve(pos, HERO_RADIUS)
    val z = world.zoneAt(pos)
    if (z != zone) enterZone(z)
  }

  /**
   * Session 50: throws the hero [distance] tiles along [dir]; whatever they were doing is broken off. Session 52: only Krag's throw
   * [slams] them into what stands in the way; a lesser one just ends there.
   */
  private fun knockBack(dir: Vec2, level: Int, distance: Float = KNOCK_DISTANCE, slams: Boolean = true, might: Float = 1f) {
    knockDir = dir
    knockLeft = distance
    knockSlams = slams
    knockLevel = level
    knockMight = might
    dashTimer = 0f
    leaping = false
    cycloneTimer = 0f
  }

  /** The throw, step by step: it glances along a wall, but one square in its way (or a standing Blight-Geode) ends it in a [wallSlam]. */
  private fun flyBack(dt: Float) {
    var left = minOf(KNOCK_SPEED * dt, knockLeft)
    while (left > 1e-3f) {
      val s = minOf(left, 0.2f)
      val next = pos + knockDir * s
      val held = world.resolve(next, HERO_RADIUS)
      val gone = held - pos
      val hitGeode = enemies.any { it.type == EnemyType.BLIGHT_GEODE && it.alive && it.pos.dist(next) < it.type.radius + HERO_RADIUS && it.pos.dist(next) < it.pos.dist(pos) }
      if (hitGeode || gone.x * knockDir.x + gone.y * knockDir.y < s * 0.5f) {
        if (knockSlams) wallSlam() else knockLeft = 0f
        return
      }
      pos = held
      left -= s
      knockLeft -= s
    }
    if (knockLeft <= 1e-3f) knockLeft = 0f
  }

  /** Session 50: thrown into rock, a pillar or a geode: bonus damage and [WALL_STUN] seconds of stun. */
  private fun wallSlam() {
    knockLeft = 0f
    effects += Fx(FxKind.BOSS_SLAM, pos + knockDir * HERO_RADIUS, 0f, 1.6f, 0.4f)
    cue(SoundCue.SPLINTER)
    float("Wall Slam!", pos + Vec2(0f, -1.7f), FloatKind.CALLOUT, 1.3f)
    threatened("WALL_SLAM") { hurtHero(CombatEngine.referenceHeroHp(knockLevel) * CombatEngine.WALL_SLAM_SHARE * knockMight, null, knockLevel) }
    if (!heroDead) heroStunTimer = WALL_STUN
  }

  private fun steady() {
    knockLeft = 0f
    heroStunTimer = 0f
  }

  /**
   * Session 6 solid bodies: pushes a hero circle at [p] back out of every live creature (twice, so a
   * ring of them corners the hero). Dashes, leaps and blinks skip this: they are the way out.
   */
  private fun enterZone(z: Zone) {
    zone = z
    heraldTimer = 0f // the place's own banner first
    events += GameEvent.ZoneEntered(z)
    rememberHub()
    // Session 45: a Lv 21+ hero (or the TESTING43 tester) finds the Court's forgotten mole-stair on arrival.
    if (z == Zone.INQUISITORS_COURT && (hero.level >= Act2State.DESCENT_LEVEL || DevPreset.isTester(hero.profile))) {
      openDescent("In the antechamber's corner, a forgotten mole-stair yawns open: the Deepdelve Descent Stair.")
    }
    actOf(z)?.let { act ->
      if (Chronicle.shouldIntro(hero, act)) {
        setHero(Chronicle.markIntro(hero, act))
        events += GameEvent.ActIntro(act)
      }
    }
  }

  /** Session 60: keeps the hub this hero would wake in (its Act's, [Waystone.hub]) in step with the Act they are in. */
  private fun rememberHub() {
    val hub = wakeHub
    if (hero.resumeAt != hub) setHero(hero.copy(resumeAt = hub))
    // Whoever stands up here has ascended, whichever way they came (the tester's waystones answer without the lift).
    if (zone.isSpire && !hero.act3.ascended) setHero(hero.copy(act3 = hero.act3.ascend()))
    if (zone == Zone.CLOCKWORK_BELFRY && !hero.act3.climbed) setHero(hero.copy(act3 = hero.act3.climb()))
    if (zone == Zone.SUNSTONE_SUMMIT && !hero.act3.summited) setHero(hero.copy(act3 = hero.act3.summit()))
    if (zone.isAstral && !hero.act4.entered) setHero(hero.copy(act4 = hero.act4.enter())) // Session 69
    if (zone == Zone.ASTRAL_CAUSEWAY && !hero.act4.causeway) setHero(hero.copy(act4 = hero.act4.walkRoad())) // Session 70
    if (zone == Zone.STAR_CROWN_OBSERVATORY && !hero.act4.observatory) setHero(hero.copy(act4 = hero.act4.passGate())) // Session 71
  }

  private fun blockedByEnemies(p: Vec2): Vec2 {
    var q = p
    repeat(2) {
      for (e in enemies) {
        if (!e.alive || e.veiled) continue
        val min = e.type.radius + HERO_RADIUS
        val d = q - e.pos
        if (d.x > min || d.x < -min || d.y > min || d.y < -min) continue
        val len = d.length
        if (len < min) q = e.pos + (if (len < 1e-4f) Vec2(1f, 0f) else d / len) * min
      }
    }
    return q
  }

  /** Mana regained per second: a flat 2.5 plus 2% of Max Mana, times the class's regen (Warlock ×0.6). */
  fun manaRegenPerSecond(): Float = hero.heroClass.manaRegenMultiplier * (MANA_REGEN_FLAT + stats.maxMana * MANA_REGEN_PCT)

  /** Session 74: the map the hero stands in, a Rift or a Vision, or null outside both. */
  val openMap: RiftRun? get() = if (zone == Zone.SHATTERED_RIFT) riftRun else if (zone == Zone.STAR_VISION) visionRun else null

  /** Session 55: is the hero inside a Rift whose Crest (Session 74: or a Vision whose Star-Lens) carries [m]? */
  fun cursed(m: RiftModifier): Boolean = openMap?.plan?.has(m) == true
  /** Session 98: the multiplier of [m] in here ([RiftPlan.mult]), 1 without it. */
  private fun curse(m: RiftModifier, scale: Float): Float = openMap?.plan?.mult(m, scale) ?: 1f
  private val mapPower: Float get() = openMap?.plan?.power ?: 1f

  private fun regen(dt: Float) {
    if (cursed(RiftModifier.NO_REGEN)) return
    mana = (mana + manaRegenPerSecond() * dt).coerceAtMost(stats.maxMana.toFloat())
    val perSec = when {
      world.townHearths.any { pos.dist(it) < CAMPFIRE_RADIUS } -> stats.maxHp * 0.12f
      inHaven -> stats.maxHp * 0.03f
      sinceHurt > 5f -> 1f
      else -> 0f
    } + stats.lifeRegen // Session 35: the Amber-Root Carapace mends without pause
    hp = (hp + perSec * dt).coerceAtMost(stats.maxHp.toFloat())
  }

  private fun ageEffects(dt: Float) {
    effects.forEach { it.age += dt }
    effects.removeAll { it.age >= it.duration }
    floats.forEach { it.age += dt }
    floats.removeAll { it.done }
    drops.forEach { it.age += dt }
    for (e in enemies) {
      e.animTime += dt
      e.hitFlash = (e.hitFlash - dt).coerceAtLeast(0f)
    }
  }

  // =====================================================================================
  // Hero actions
  // =====================================================================================

  fun useSkill(slot: SkillSlot): Boolean {
    if (heroDead || helpless) return false
    val skill = hero.heroClass.skill(slot)
    if (cooldowns[slot.ordinal] > 0f) return false
    if (inTown && slot != SkillSlot.DASH) return false
    if (slot == SkillSlot.ATTACK && cycloneTimer > 0f) return false // busy spinning
    if (skill.rageCost > 0 && rage < skill.rageCost) {
      if (manaToastCooldown <= 0f) {
        float("Need ${skill.rageCost} Rage!", pos, FloatKind.INFO)
        manaToastCooldown = 1f
      }
      return false
    }
    val cost = manaCost(skill)
    if (mana < cost) {
      if (manaToastCooldown <= 0f) {
        float("No mana!", pos, FloatKind.INFO)
        manaToastCooldown = 1f
      }
      return false
    }
    overcharged = hero.has(Keystone.ELDRITCH_OVERCHARGE) && mana > stats.maxMana / 2f
    mana -= cost
    combatLog?.cast(skill, cost.toFloat(), if (skill.rageCost > 0) rage else 0f)
    val cd = when (slot) {
      SkillSlot.ATTACK -> CombatEngine.attackInterval(
        skill.cooldown, (if (hero.heroClass.isCaster) stats.castSpeedPct else stats.attackSpeedPct) + blessed(ShrineKind.HASTE, Blessing.HASTE_PCT) + windHaste(),
      )
      // Session 13: Cooldown Reduction (Harlequin's Nightcap) shortens the skills, never the basic attack.
      // Session 64: Judgment Lance is cast at the pace of the Paladin's sword arm, so Attack Speed shortens its wait as well.
      else -> (if (skill == Skill.JUDGMENT_LANCE) CombatEngine.attackInterval(skill.cooldown, stats.attackSpeedPct + blessed(ShrineKind.HASTE, Blessing.HASTE_PCT) + windHaste()) else skill.cooldown) * (1f - stats.cooldownReductionPct.coerceIn(0, MAX_COOLDOWN_REDUCTION) / 100f)
    } / curse(RiftModifier.TEMPORAL_CHAINS, RiftModifier.CHAINS_SCALE)
    cooldowns[slot.ordinal] = cd
    cooldownTotals[slot.ordinal] = cd
    sinceAction = 0f
    val from = pos
    castSkill = slot != SkillSlot.ATTACK
    from(skill.name) {
      perform(skill)
      keystoneCast(slot)
    }
    if (slot == SkillSlot.ATTACK) countAttack() else if (slot == SkillSlot.DASH) stride(from)
    return true
  }

  // ---- Session 38: Unique powers ----

  fun has(p: UniquePower): Boolean = p in powers

  private fun mightOf(p: UniquePower): Int = powerLevels[p] ?: 0

  /** Wind-Stride's Haste or (Session 56) the Void-Root Striders': the stronger of the two. */
  private fun windHaste(): Int =
    maxOf(if (windTimer > 0f) WIND_HASTE_PCT else 0, if (snareTimer > 0f) UniqueMight.snareHastePct(mightOf(UniquePower.VOID_SNARE)) else 0)

  // ---- Session 56: the chase Uniques ----

  /** Light of Oakhaven: how much harder the hero's lingering auras (Ward, Hex, Siphon, Cyclone, ember trail) burn. */
  private fun auraScale(): Float = if (has(UniquePower.SUN_LANTERN)) 1f + UniqueMight.lanternAuraPct(mightOf(UniquePower.SUN_LANTERN)) / 100f else 1f

  /** Light of Oakhaven: the scale on every creature's odds of dropping gear. */
  internal fun itemQuantity(): Float = if (has(UniquePower.SUN_LANTERN)) 1f + UniqueMight.lanternQuantityPct(mightOf(UniquePower.SUN_LANTERN)) / 100f else 1f

  /** Crown-Shatterer: more damage, inside a Shattered Crown Rift only. */
  internal fun shattererDamage(): Float =
    if (has(UniquePower.CROWN_SHATTER) && openMap != null) 1f + UniqueMight.signetRiftPct(mightOf(UniquePower.CROWN_SHATTER)) / 100f else 1f

  /** The powers that answer a blow of the hero's landing on [e] (never one of venom's ticks). */
  private fun chaseHit(e: Enemy, hit: Hit) {
    if (hit.crit && has(UniquePower.GEODE_SHOCKWAVE) && quakeTimer <= 0f) {
      quakeTimer = QUAKE_GAP
      quakes += e.pos to hit.amount * UniqueMight.shockwavePct(mightOf(UniquePower.GEODE_SHOCKWAVE)) / 100f
    }
    if (has(UniquePower.SUNLANCE) && origin != Origin.SUNLANCE && ++sunBlows >= SUNLANCE_EVERY && lanceTimer <= 0f) {
      sunBlows = 0
      lanceTimer = SUNLANCE_GAP
      sunlances += e.pos to hit.amount * UniqueMight.sunlancePct(mightOf(UniquePower.SUNLANCE)) / 100f
    }
    // A caster's every blow is a spell; anyone else's are those of their skills, not the basic attack.
    if (e.alive && has(UniquePower.LUMINOUS_VENOM) && (hero.heroClass.isCaster || castSkill)) {
      applyVenom(e, hit.amount * UniqueMight.venomPct(mightOf(UniquePower.LUMINOUS_VENOM)) / 100f)
    }
  }

  private fun settleQuakes() {
    if (quakes.isEmpty()) return
    val due = quakes.toList()
    quakes.clear()
    if (heroDead) return
    for ((at, amount) in due) {
      effects += Fx(FxKind.GEODE_QUAKE, at, 0f, QUAKE_RADIUS, 0.55f)
      cue(SoundCue.SPLINTER)
      smash(at, QUAKE_RADIUS - BREAK_REACH)
      for (e in liveEnemies()) {
        if (e.pos.dist(at) > QUAKE_RADIUS + e.type.radius || !world.lineOfSight(at, e.pos)) continue
        from(Origin.QUAKE) { damageEnemy(e, Hit(amount, false), lifeOnHit = false) }
        // A boss can't be kept from ever finishing a swing.
        if (e.alive && !e.type.isBoss && !e.riftGuardian && e.type != EnemyType.KRAG) stun(e, QUAKE_STAGGER)
      }
    }
  }

  /** Session 71: does the hero stand in the dome their own Flask raised? */
  fun inDome(): Boolean = domeTimer > 0f && !heroDead && has(UniquePower.SANCTUARY_DOME) && pos.dist(domeAt) <= DOME_REACH

  /** Session 67, Lance of Daybreak: sunlight falls where every [SUNLANCE_EVERY]th blow landed. */
  private fun settleSunlances() {
    if (sunlances.isEmpty()) return
    val due = sunlances.toList()
    sunlances.clear()
    if (heroDead) return
    for ((at, amount) in due) {
      effects += Fx(FxKind.SUNLANCE, at, 0f, SUNLANCE_RADIUS, 0.45f)
      strikeAround(at, SUNLANCE_RADIUS, amount, Origin.SUNLANCE)
    }
  }

  /** Session 67, Clockwork Shade: each shade strikes once its moment has come. */
  private fun settleShades() {
    if (shades.isEmpty()) return
    val due = shades.filter { it.second <= time }
    shades.removeAll(due)
    if (heroDead) return
    for ((at, _, amount) in due) {
      effects += Fx(FxKind.SHADE_STRIKE, at, 0f, SHADE_RADIUS, 0.45f)
      cue(SoundCue.HIT)
      val dash = SkillSlot.DASH.ordinal
      if (strikeAround(at, SHADE_RADIUS, amount, Origin.SHADE)) cooldowns[dash] = (cooldowns[dash] - SHADE_REFUND).coerceAtLeast(0f)
    }
  }

  /** One plain blow of [amount] to every foe within [radius] of [at] and in its sight. True if there was one. */
  private fun strikeAround(at: Vec2, radius: Float, amount: Float, by: String): Boolean {
    var struck = false
    for (e in liveEnemies()) {
      if (e.pos.dist(at) > radius + e.type.radius || !world.lineOfSight(at, e.pos)) continue
      struck = true
      from(by) { damageEnemy(e, Hit(amount, false), lifeOnHit = false) }
    }
    return struck
  }

  /** Session 67, The Last Light: the blow that has just left the hero badly hurt lights the Dawnplate. */
  private fun lastLight() {
    if (!has(UniquePower.LAST_LIGHT) || lastLightTimer > 0f || hp <= 0f || hp >= stats.maxHp * LAST_LIGHT_BELOW) return
    lastLightTimer = LAST_LIGHT_GAP
    shield = maxOf(shield, stats.maxHp * UniqueMight.lastLightPct(mightOf(UniquePower.LAST_LIGHT)) / 100f)
    shieldTimer = maxOf(shieldTimer, LAST_LIGHT_SECONDS)
    effects += Fx(FxKind.LAST_LIGHT, pos, 0f, 1.6f, 0.8f)
    float("The Last Light!", pos + Vec2(0f, -1.1f), FloatKind.SHIELD)
  }

  /** Spore-Pulse: a blocked blow bursts into spores. */
  private fun sporePulse() {
    if (!has(UniquePower.SPORE_PULSE) || pulseTimer > 0f) return
    pulseTimer = SPORE_PULSE_GAP
    effects += Fx(FxKind.SPORE_PULSE, pos, 0f, SPORE_PULSE_RADIUS, 0.6f)
    for (e in liveEnemies()) if (e.pos.dist(pos) <= SPORE_PULSE_RADIUS + e.type.radius) applySlow(e, SPORE_PULSE_SLOW_FOES, SPORE_PULSE_SECONDS)
    val mend = stats.maxHp * UniqueMight.sporeHealPct(mightOf(UniquePower.SPORE_PULSE)) / 100f
    from(Origin.SPORE_PULSE) { healHero(mend) }
    if (shield > 0f) shield += mend // a Patchwork Shield is stitched up by as much
  }

  private fun updateSnares(dt: Float) {
    for (s in snares) {
      s.timeLeft -= dt
      for (e in enemies) if (e.alive && s.contains(e.pos, e.type.radius)) applySlow(e, SNARE_SLOW, 0.3f)
    }
    snares.removeAll { it.timeLeft <= 0f }
  }

  /** Light of Oakhaven: the lantern sears whatever stands in its light, once a second. */
  private fun updateSunLantern(dt: Float) {
    searTimer = (searTimer - dt).coerceAtLeast(0f)
    if (searTimer > 0f || !has(UniquePower.SUN_LANTERN) || inTown || heroDead) return
    searTimer = SEAR_TICK
    val near = liveEnemies().filter { it.pos.dist(pos) <= SEAR_RADIUS + it.type.radius && world.lineOfSight(pos, it.pos) }
    if (near.isEmpty()) return
    // Like the embers: straight from the maths, never a crit, nor Smoke & Cloak's sure one.
    val h = CombatEngine.heroHit(stats.copy(critChance = 0), hero.heroClass, hero.heroClass.baseDamage, UniqueMight.lanternSearPct(mightOf(UniquePower.SUN_LANTERN)) / 100f, random)
    from(Origin.SUN_LANTERN) { for (e in near) damageEnemy(e, Hit(h.amount * shattererDamage(), false), lifeOnHit = false, venom = true) }
  }

  /** Attacks Pierce also lengthens and widens the melee swings: a swing's reach (or arc) with it. */
  private fun swing(size: Float): Float = if (has(UniquePower.ATTACKS_PIERCE)) size * PIERCE_SWING else size

  /** Twin Volley: every [TWIN_EVERY]th basic attack looses a second Void Bolt alongside the first or, in melee, a shockwave. */
  private fun countAttack() {
    if (!has(UniquePower.TWIN_VOLLEY)) { basicAttacks = 0; return }
    if (++basicAttacks % TWIN_EVERY != 0) return
    val ahead = Vec2.fromAngle(facing)
    projectiles += if (hero.heroClass.isCaster) voidBolt(pos + ahead * 0.5f + Vec2(-ahead.y, ahead.x) * TWIN_OFFSET, Origin.TWIN_VOLLEY) else {
      val h = hit(SHOCKWAVE_DAMAGE)
      Projectile(
        pos + ahead * 0.5f, ahead * SHOCKWAVE_SPEED, SHOCKWAVE_RANGE, SHOCKWAVE_RADIUS, h.amount, fromHero = true, crit = h.crit,
        kind = ProjectileKind.SHOCKWAVE, ramps = has(UniquePower.ATTACKS_PIERCE), origin = Origin.TWIN_VOLLEY,
      )
    }
  }

  private fun voidBolt(at: Vec2, by: String = Skill.VOID_BOLT.name): Projectile {
    val h = hit(CombatEngine.voidBoltScale(hero.level), DamageTag.SHADOW)
    return Projectile(at, Vec2.fromAngle(facing, BOLT_SPEED), BOLT_RANGE, 0.3f, h.amount, fromHero = true, crit = h.crit, ramps = has(UniquePower.ATTACKS_PIERCE), origin = by)
  }

  /** Wind-Stride and Ember-Step answer the movement skill that has just left [from] (a blink has already landed, a dash is under way). */
  private fun stride(from: Vec2) {
    if (has(UniquePower.WIND_STRIDE)) {
      windTimer = WIND_SECONDS
      float("Wind-Stride!", pos, FloatKind.INFO)
    }
    if (has(UniquePower.VOID_SNARE)) {
      snareTimer = SNARE_HASTE_SECONDS
      if (!inTown) snares += VoidSnare(from, SNARE_RADIUS, SNARE_SECONDS)
    }
    if (has(UniquePower.CLOCKWORK_SHADE) && !inTown) {
      // Like the embers, straight from the maths: a shade never crits, nor uses up Smoke & Cloak's sure one.
      val h = CombatEngine.heroHit(stats.copy(critChance = 0), hero.heroClass, hero.heroClass.baseDamage, UniqueMight.shadePct(mightOf(UniquePower.CLOCKWORK_SHADE)) / 100f, random)
      shades += Triple(from, time + SHADE_DELAY, h.amount * shattererDamage())
      effects += Fx(FxKind.SHADE_WAIT, from, facing, 0.8f, SHADE_DELAY)
    }
    if (has(UniquePower.EMBER_STEP) && !inTown) {
      // Straight from the maths, not [hit]: the embers never crit, nor use up Smoke & Cloak's sure one.
      val h = CombatEngine.heroHit(stats.copy(critChance = 0), hero.heroClass, hero.heroClass.baseDamage, EMBER_DAMAGE, random)
      laying = EmberTrail(from, pos, EMBER_SECONDS, h.amount * auraScale() * shattererDamage()).also { embers += it }
    }
  }

  private fun updateEmbers(dt: Float) {
    laying?.let {
      it.to = pos
      if (dashTimer <= 0f) laying = null
    }
    forEachSnapshot(embers, emberPass) { t ->
      t.timeLeft -= dt
      t.tickTimer -= dt
      if (t.tickTimer > 0f) return@forEachSnapshot
      t.tickTimer = EMBER_TICK
      for (e in liveEnemies()) {
        if (CombatEngine.distToSegment(e.pos, t.from, t.to) <= EMBER_WIDTH / 2f + e.type.radius) from(Origin.EMBERS) { damageEnemy(e, Hit(t.tickDamage, false), lifeOnHit = false) }
      }
    }
    embers.removeAll { it.timeLeft <= 0f }
  }

  private fun clearEmbers() {
    embers.clear()
    laying = null
  }

  /** Passive Flask Recharge: a charge for every [FLASK_RECHARGE_SECONDS] spent fighting (the clock waits while the fighting stops). */
  private fun updateFlask(dt: Float) {
    if (!has(UniquePower.FLASK_RECHARGE) || hero.flask.isFull(hero.maxFlask)) { flaskTimer = 0f; return }
    if (inTown || sinceCombat > FLASK_COMBAT_WINDOW) return
    flaskTimer += dt
    if (flaskTimer < FLASK_RECHARGE_SECONDS) return
    flaskTimer = 0f
    setHero(hero.copy(flask = hero.flask.copy(charges = hero.flask.charges + 1)))
    float("+1 Flask", pos + Vec2(0f, -0.9f), FloatKind.HEAL)
  }

  /** Session 38: an Orb of Unmaking at [chance]. */
  private fun dropUnmaking(chance: Float, at: Vec2) {
    if (unmakingRandom.nextFloat() < chance) dropOrb(CraftOrb.UNMAKING, at)
  }

  private fun aimAt(range: Float): Enemy? {
    val target = nearestEnemy(range)
    if (target != null) facing = (target.pos - pos).angle
    return target
  }

  /** A skill's mana cost after Eldritch Overcharge and Lantern Conduit. */
  fun manaCost(skill: Skill): Int {
    val scale = (if (hero.has(Keystone.ELDRITCH_OVERCHARGE)) Keystone.OVERCHARGE_MANA_COST else 1f) *
      (if (hero.has(Keystone.LANTERN_CONDUIT)) Keystone.CONDUIT_MANA_COST else 1f)
    return if (scale == 1f) skill.manaCost else (skill.manaCost * scale).roundToInt()
  }

  /** Set as each skill fires: Eldritch Overcharge's bonus applies while above half mana. */
  private var overcharged = false

  /** Session 53: the last thing cast was a skill (not the basic attack), for Overcharged Arcanist; and Shadow-Step Skirmisher's window. */
  private var castSkill = false
  internal var stepTimer = 0f
    private set

  /** Session 53: what the outer Keystones make of a hit before its crit roll. */
  private fun keystoneDamage(): Float {
    var m = 1f
    if (hero.has(Keystone.IRONCLAD_BASTION)) m *= Keystone.BASTION_DAMAGE
    if (hero.has(Keystone.BLOODTHIRSTY_VANGUARD)) m *= if (hp < stats.maxHp / 2f) Keystone.VANGUARD_BLOODIED_DAMAGE else Keystone.VANGUARD_DAMAGE
    if (stepTimer > 0f && hero.has(Keystone.SHADOW_STEP_SKIRMISHER)) m *= Keystone.STEP_DAMAGE
    if (castSkill && hero.has(Keystone.OVERCHARGED_ARCANIST)) m *= Keystone.ARCANIST_DAMAGE
    return m
  }

  /** Session 53: what casting [slot] itself does for the outer Keystones (a stroll through a safe zone costs no life). */
  private fun keystoneCast(slot: SkillSlot) {
    if (slot == SkillSlot.DASH) stepTimer = Keystone.STEP_SECONDS
    if (slot == SkillSlot.ATTACK || inTown) return
    if (hero.has(Keystone.LANTERN_CONDUIT)) from(Origin.CONDUIT) { healHero(stats.maxHp * Keystone.CONDUIT_HEAL) }
    if (hero.has(Keystone.OVERCHARGED_ARCANIST)) {
      val before = hp
      hp = (hp - stats.maxHp * Keystone.ARCANIST_BURN).coerceAtLeast(minOf(hp, 1f))
      combatLog?.burned(origin, before - hp)
    }
  }

  /** Session 115: only the balance bot turns it off, to hold the game with it against the game without. */
  internal var critOverflow = true

  /** Session 14: [tag] adds the matching class-base damage stat ([DamageTag.bonusPct]). */
  private fun hit(multiplier: Float, tag: DamageTag = DamageTag.PLAIN, critMultiplier: Float = CombatEngine.CRIT_MULTIPLIER): Hit {
    var m = (if (overcharged) multiplier * Keystone.OVERCHARGE_DAMAGE else multiplier) * keystoneDamage() * shattererDamage()
    if (blessing == ShrineKind.SMITING) m *= 1f + Blessing.SMITING_PCT / 100f
    // Session 21: Smoke & Cloak makes the next hit (whichever skill lands it) a sure Critical Strike.
    val critBonus = if (has(UniquePower.CROWN_SHATTER)) UniqueMight.signetCritPct(mightOf(UniquePower.CROWN_SHATTER)) / 100f else 0f
    // Session 115: and Crit Chance past its cap is Critical Strike Damage ([CritOverflow]).
    val overflow = if (critOverflow) CritOverflow.damagePct(stats.critChance) / 100f else 0f
    val critical = critMultiplier + critBonus + overflow
    val forced = sureCrit
    sureCrit = false
    val h = CombatEngine.heroHit(stats, hero.heroClass, hero.heroClass.baseDamage, m, random, tag, critical, forced)
    if (forced) combatLog?.sureCrit(h.amount * (1f - 1f / critical) * (1f - stats.critChance.coerceIn(0, CombatEngine.MAX_CRIT) / 100f))
    if (!hero.has(Keystone.DEADEYE_HAWK)) return h
    return h.copy(amount = h.amount * if (h.crit) Keystone.HAWK_CRIT else Keystone.HAWK_PLAIN)
  }

  /** What a skill sounds like as it leaves the hero (its blows sound for themselves as they land). */
  private fun soundOf(skill: Skill): SoundCue = when (skill) {
    Skill.VOID_BOLT, Skill.FAN_OF_THORNS -> SoundCue.LOOSE
    Skill.JUDGMENT_LANCE, Skill.SANCTUARY_WARD, Skill.BRAMBLE_HEX, Skill.SOUL_SIPHON, Skill.BURROW_BLINK, Skill.STUFFING_ROAR, Skill.SMOKE_AND_CLOAK -> SoundCue.SPELL
    else -> SoundCue.SWING
  }

  private fun perform(skill: Skill) {
    cue(soundOf(skill))
    when (skill) {
      Skill.SUNBEAM_SLASH -> sunbeamSlash()
      Skill.JUDGMENT_LANCE -> judgmentLance()
      Skill.SANCTUARY_WARD -> {
        wards.clear()
        wards += SanctuaryWard(pos, WARD_RADIUS, WARD_DURATION, hit(WARD_PULSE_DAMAGE * auraScale(), DamageTag.HOLY).amount)
        effects += Fx(FxKind.WARD_PULSE, pos, 0f, WARD_RADIUS, 0.5f)
        float("Sanctuary!", pos, FloatKind.INFO)
      }
      Skill.PAW_STEP_DASH -> startDash(DASH_DISTANCE, DASH_SPEED, leap = false)
      Skill.VOID_BOLT -> {
        // Session 27: with no foe in reach, the bolt seeks the nearest crate; whatever is at arm's length bursts anyway.
        if (aimAt(BOLT_RANGE) == null) nearestBreakable(CRATE_AIM_RANGE)?.let { facing = (it.pos - pos).angle }
        smash(pos, CASTER_SMASH_RADIUS)
        projectiles += voidBolt(pos + Vec2.fromAngle(facing, 0.5f))
      }
      Skill.BRAMBLE_HEX -> {
        val target = aimAt(HEX_CAST_RANGE)
        val at = target?.pos ?: (pos + Vec2.fromAngle(facing, 3.5f))
        hexFields += HexField(at, HEX_RADIUS, HEX_DURATION, hit(HEX_DAMAGE * auraScale(), DamageTag.SHADOW).amount)
      }
      Skill.SOUL_SIPHON -> {
        effects += Fx(FxKind.NOVA, pos, 0f, SIPHON_RADIUS, 0.5f)
        smash(pos, SIPHON_RADIUS)
        var drained = 0f
        for (e in liveEnemies()) {
          if (e.pos.dist(pos) <= SIPHON_RADIUS + e.type.radius) {
            val h = hit(SIPHON_DAMAGE * auraScale(), DamageTag.SHADOW)
            drained += minOf(h.amount, e.hp)
            damageEnemy(e, h, lifeOnHit = true)
          }
        }
        if (drained > 0f) siphonHeal(drained * SIPHON_HEAL)
      }
      Skill.BURROW_BLINK -> {
        effects += Fx(FxKind.BLINK, pos, facing, 1f, 0.4f)
        pos = world.travel(pos, Vec2.fromAngle(facing), BLINK_DISTANCE, HERO_RADIUS)
        invulnTimer = 0.25f
        effects += Fx(FxKind.BLINK, pos, facing, 1f, 0.4f)
      }
      Skill.HEAVY_PAW_SMASH -> {
        val reach = swing(SMASH_RADIUS)
        aimAt(reach + 1.2f)
        effects += Fx(FxKind.BASH, pos, facing, reach, 0.28f)
        smash(pos, reach)
        var struck = 0
        for (e in liveEnemies()) {
          if (CombatEngine.inArc(pos, facing, e.pos, reach, swing(SMASH_ARC), e.type.radius)) {
            damageEnemy(e, hit(1.15f, DamageTag.HEAVY), lifeOnHit = true)
            struck++
            if (e.alive && !e.type.isBoss && !e.type.immovable) e.pos = world.slide(e.pos, e.pos + (e.pos - pos).normalized() * SMASH_KNOCKBACK, e.type.radius)
          }
        }
        gainRage(smashRage(struck))
      }
      Skill.FLUFF_CYCLONE -> {
        // Spends every point of Rage: 30 Rage spins at ×0.97 a pulse, a full 100 at ×1.6.
        val spent = rage
        rage = 0f
        cyclonePower = CYCLONE_BASE + CYCLONE_RAGE_BONUS * spent / HeroClass.MAX_RAGE
        cycloneTimer = CYCLONE_DURATION
        cycloneTick = 0f
        float("Fluff Cyclone! (${spent.roundToInt()} Rage)", pos, FloatKind.INFO)
      }
      Skill.STUFFING_ROAR -> stuffingRoar()
      Skill.BELLY_FLOP_LEAP -> startDash(LEAP_DISTANCE, LEAP_SPEED, leap = true)
      Skill.VIPER_SLASH -> viperSlash()
      Skill.FAN_OF_THORNS -> fanOfThorns()
      Skill.SMOKE_AND_CLOAK -> smokeAndCloak()
      Skill.SHADOW_STEP_LUNGE -> shadowStepLunge()
    }
  }

  /** Session 64: Soul Siphon mends the Mole; what a full bar can't hold becomes a Blood-Ward, which soaks blows for [BLOOD_WARD_SECONDS]. */
  private fun siphonHeal(amount: Float) {
    val over = (amount - (stats.maxHp - hp)).coerceAtLeast(0f)
    val ward = (shield + over).coerceAtMost(maxOf(shield, stats.maxHp * BLOOD_WARD_CAP))
    healHero(amount, kept = if (over > 0f) ward - shield else 0f)
    if (over <= 0f) return
    shield = ward
    shieldTimer = BLOOD_WARD_SECONDS
    float("Blood-Ward", pos + Vec2(0f, -1.1f), FloatKind.SHIELD)
  }

  // ---- Session 21: Weasel Skirmisher ----

  /**
   * Viper Slash: two quick dirk strikes at every foe in a narrow frontal arc. Each strike rolls its own crit at
   * ×[VIPER_CRIT_MULTIPLIER] and has a [VENOM_CHANCE] chance to add a Venom stack.
   */
  private fun viperSlash() {
    val reach = swing(VIPER_RADIUS)
    aimAt(reach + 1.2f)
    effects += Fx(FxKind.VIPER, pos, facing, reach, 0.2f)
    smash(pos, reach)
    for (e in liveEnemies()) {
      if (!CombatEngine.inArc(pos, facing, e.pos, reach, swing(VIPER_ARC), e.type.radius)) continue
      repeat(VIPER_STRIKES) {
        if (!e.alive) return@repeat
        val h = hit(VIPER_STRIKE, critMultiplier = VIPER_CRIT_MULTIPLIER)
        damageEnemy(e, h, lifeOnHit = true)
        if (e.alive && random.nextFloat() < VENOM_CHANCE) applyVenom(e, h.amount * VENOM_SHARE)
      }
    }
  }

  /** Fan of Thorns: five poisoned briar-knives in a cone; each stops at the first creature (unless Attacks Pierce), poisoning and slowing it. */
  private fun fanOfThorns() {
    aimAt(FAN_RANGE)
    val step = FAN_SPREAD / (FAN_KNIVES - 1)
    for (i in 0 until FAN_KNIVES) {
      val a = facing - FAN_SPREAD / 2f + step * i
      val h = hit(FAN_DAMAGE)
      projectiles += Projectile(
        pos + Vec2.fromAngle(a, 0.5f), Vec2.fromAngle(a, FAN_SPEED), FAN_RANGE, FAN_RADIUS, h.amount, fromHero = true, crit = h.crit,
        kind = ProjectileKind.THORN_KNIFE, pierce = has(UniquePower.ATTACKS_PIERCE), venomDps = h.amount * VENOM_SHARE, slowFactor = FAN_SLOW,
        ramps = has(UniquePower.ATTACKS_PIERCE), origin = Skill.FAN_OF_THORNS.name,
      )
    }
  }

  /** Smoke & Cloak: a smoke cloud that slows creatures inside, +[CLOAK_EVASION]% Evasion and a sure crit on the next hit. */
  private fun smokeAndCloak() {
    smokes.clear()
    smokes += SmokeCloud(pos, SMOKE_RADIUS, SMOKE_DURATION)
    effects += Fx(FxKind.SMOKE, pos, 0f, SMOKE_RADIUS, 0.6f)
    cloakTimer = CLOAK_DURATION
    sureCrit = true
    sinceSmoke = 0f
    float("Cloaked!", pos, FloatKind.INFO)
  }

  /**
   * Shadow-Step Lunge: an untouchable dash along the hero's facing (toward the nearest foe when standing still) that
   * slashes every creature in its lane, then +[STEP_LUNGE_EVASION]% Evasion for [STEP_LUNGE_EVASION_SECONDS] s.
   */
  private fun shadowStepLunge() {
    if (!walking) aimAt(STEP_LUNGE_DISTANCE + 1f)
    val dir = Vec2.fromAngle(facing)
    val end = world.travel(pos, dir, STEP_LUNGE_DISTANCE, HERO_RADIUS)
    effects += Fx(FxKind.LUNGE, pos, facing, pos.dist(end), 0.35f)
    for (e in liveEnemies()) {
      if (CombatEngine.distToSegment(e.pos, pos, end) <= STEP_LUNGE_WIDTH / 2f + e.type.radius) damageEnemy(e, hit(STEP_LUNGE_DAMAGE), lifeOnHit = true)
    }
    startDash(pos.dist(end).coerceAtLeast(0.5f), STEP_LUNGE_SPEED, leap = false)
    lungeEvasionTimer = STEP_LUNGE_EVASION_SECONDS
  }

  /** Session 21: the hero's Evasion this instant: gear + class (capped at [MAX_EVASION]) plus the Weasel's skill buffs. */
  fun evasionChance(): Int {
    val buffs = (if (lungeEvasionTimer > 0f) STEP_LUNGE_EVASION else 0) + (if (cloakTimer > 0f) CLOAK_EVASION else 0)
    return (stats.evasionPct.coerceIn(0, MAX_EVASION) + buffs).coerceAtMost(MAX_BUFFED_EVASION)
  }

  /**
   * Session 64: the Evasion that counts against a blow from [source]. A boss reads the hero's ordinary footwork (gear, class, the Lunge), so its rings
   * still ask for a dodge, but inside Smoke & Cloak's three seconds it strikes at smoke: the Cloak's own [CLOAK_EVASION] counts against anyone.
   */
  fun evasionAgainst(source: Enemy): Int = if (!source.type.isBoss) evasionChance() else if (cloakTimer > 0f) CLOAK_EVASION else 0

  /** Adds one Venom stack to [e] (up to [VENOM_MAX_STACKS]) and refreshes its timer; [dps] is per stack per second. */
  internal fun applyVenom(e: Enemy, dps: Float) {
    if (!e.alive || dps <= 0f) return
    if (e.venomStacks == 0) e.venomTick = VENOM_TICK
    combatLog?.venom(origin, e)
    e.venomStacks = (e.venomStacks + 1).coerceAtMost(VENOM_MAX_STACKS)
    e.venomDps = maxOf(e.venomDps, dps)
    e.venomTimer = VENOM_DURATION
  }

  /** A slow of [factor] (movement multiplier) for at least [seconds]; the stronger slow wins while both run. */
  private fun applySlow(e: Enemy, factor: Float, seconds: Float) {
    if (e.slowTimer <= 0f || factor <= e.slowFactor) e.slowFactor = factor
    e.slowTimer = maxOf(e.slowTimer, seconds)
  }

  /** Venom ticks every [VENOM_TICK] s for stacks × dps × tick. Walks the fixed [enemies] list (a kill never resizes it). */
  private fun updateVenom(dt: Float) {
    for (e in enemies) {
      if (e.hexTimer > 0f) e.hexTimer = if (e.alive) (e.hexTimer - dt).coerceAtLeast(0f) else 0f
      if (e.venomStacks <= 0) continue
      if (!e.alive) { e.clearVenom(); continue }
      e.venomTimer -= dt
      e.venomTick -= dt
      if (e.venomTick <= 0f) {
        e.venomTick += VENOM_TICK
        from(Origin.VENOM) { damageEnemy(e, Hit(e.venomStacks * e.venomDps * VENOM_TICK, false), lifeOnHit = false, venom = true) }
      }
      if (e.venomTimer <= 0f) e.clearVenom()
    }
  }

  /** Smoke clouds slow every creature inside them. */
  private fun updateSmokes(dt: Float) {
    for (c in smokes) {
      c.timeLeft -= dt
      for (e in enemies) if (e.alive && c.contains(e.pos, e.type.radius)) applySlow(e, SMOKE_SLOW, 0.3f)
    }
    smokes.removeAll { it.timeLeft <= 0f }
  }

  private fun startDash(distance: Float, speed: Float, leap: Boolean) {
    dashDir = Vec2.fromAngle(facing)
    dashSpeed = speed
    dashTimer = distance / speed
    dashTotal = dashTimer
    leaping = leap
    invulnTimer = dashTimer + 0.1f
    effects += Fx(FxKind.DASH, pos, facing, 1f, 0.3f)
  }

  /** Belly-Flop landing: AoE damage and a short stun around where the leap ends. */
  private fun land() {
    leaping = false
    effects += Fx(FxKind.BELLY_FLOP, pos, 0f, FLOP_RADIUS, 0.45f)
    smash(pos, FLOP_RADIUS)
    for (e in liveEnemies()) {
      if (e.pos.dist(pos) <= FLOP_RADIUS + e.type.radius) {
        from(Skill.BELLY_FLOP_LEAP.name) { damageEnemy(e, hit(1.3f, DamageTag.HEAVY), lifeOnHit = true) }
        if (e.alive) stun(e, if (e.type.isBoss) 0.3f else FLOP_STUN)
      }
    }
  }

  /**
   * Sunbeam Slash: a fast three-strike rhythm. Strikes 1 and 2 are quick arcs; the 3rd hits harder and
   * looses a piercing golden crescent wave. The combo restarts after [COMBO_WINDOW] without a swing.
   */
  private fun sunbeamSlash() {
    if (time - lastSlashTime > COMBO_WINDOW) comboStep = 0
    lastSlashTime = time
    val finisher = comboStep == 2
    comboStep = (comboStep + 1) % 3
    val reach = swing(SLASH_RADIUS)
    aimAt(reach + 1.2f)
    effects += Fx(FxKind.CLEAVE, pos, facing, reach, if (finisher) 0.3f else 0.2f)
    smash(pos, reach)
    for (e in liveEnemies()) {
      if (CombatEngine.inArc(pos, facing, e.pos, reach, swing(SLASH_ARC), e.type.radius)) {
        damageEnemy(e, hit(if (finisher) SLASH_FINISHER else SLASH_HIT), lifeOnHit = true)
      }
    }
    if (finisher) {
      val h = hit(CRESCENT_DAMAGE, DamageTag.HOLY)
      projectiles += Projectile(
        pos + Vec2.fromAngle(facing, 0.6f), Vec2.fromAngle(facing, CRESCENT_SPEED), CRESCENT_RANGE, CRESCENT_RADIUS,
        h.amount, fromHero = true, crit = h.crit, kind = ProjectileKind.CRESCENT, ramps = has(UniquePower.ATTACKS_PIERCE),
        origin = Skill.SUNBEAM_SLASH.name,
      )
    }
  }

  /** Where a Judgment Lance fired from [from] along [dir] stops: its full length, or the first wall. */
  fun lanceEnd(from: Vec2, dir: Vec2): Vec2 {
    var p = from
    var gone = 0f
    while (gone < LANCE_LENGTH) {
      val step = minOf(0.25f, LANCE_LENGTH - gone)
      val next = p + dir * step
      if (world.isSolidAt(next)) break
      p = next
      gone += step
    }
    return p
  }

  /** Judgment Lance: an instant beam of holy light that pierces every creature (and crate) along it. */
  private fun judgmentLance() {
    aimAt(LANCE_LENGTH)
    val end = lanceEnd(pos, Vec2.fromAngle(facing))
    effects += Fx(FxKind.LANCE, pos, facing, pos.dist(end), 0.4f)
    for (b in world.breakables) {
      if (!b.broken && CombatEngine.distToSegment(b.pos, pos, end) <= LANCE_WIDTH / 2f + BREAK_REACH + Breakable.RADIUS && world.lineOfSight(pos, b.pos)) breakOpen(b)
    }
    for (e in liveEnemies()) {
      if (CombatEngine.distToSegment(e.pos, pos, end) <= LANCE_WIDTH / 2f + e.type.radius) damageEnemy(e, hit(LANCE_DAMAGE, DamageTag.HOLY), lifeOnHit = true)
    }
  }

  /**
   * Stuffing Roar: drags every creature within [ROAR_RADIUS] (in sight) up against the bear and
   * staggers it, stitches on a Patchwork Absorb Shield and turns on Thorns, and the roar itself
   * stokes some Rage.
   */
  private fun stuffingRoar() {
    effects += Fx(FxKind.ROAR, pos, 0f, ROAR_RADIUS, 0.6f)
    var pulled = 0
    for (e in liveEnemies()) {
      val d = e.pos - pos
      if (d.length > ROAR_RADIUS + e.type.radius || !world.lineOfSight(pos, e.pos)) continue
      pulled++
      if (e.state == AiState.IDLE || e.state == AiState.RETURN) e.state = AiState.CHASE
      if (e.type.isBoss) continue
      val close = e.type.radius + HERO_RADIUS + 0.15f
      if (d.length > close && !e.type.immovable) e.pos = world.travel(e.pos, (pos - e.pos).normalized(), d.length - close, e.type.radius)
      stun(e, ROAR_STAGGER)
    }
    shield = stats.maxHp * ROAR_SHIELD
    shieldTimer = ROAR_DURATION
    thornsTimer = ROAR_DURATION
    gainRage(ROAR_RAGE + ROAR_RAGE_PER_FOE * pulled)
    float("Stuffing Roar!", pos, FloatKind.INFO)
  }

  private fun gainRage(amount: Float) {
    if (!hero.heroClass.usesRage || amount <= 0f) return
    val before = rage
    rage = (rage + amount).coerceAtMost(HeroClass.MAX_RAGE.toFloat())
    combatLog?.restored(origin, rage - before)
  }

  /** Rage is 0 out of combat: in town at once, elsewhere draining once the fighting stops. */
  private fun updateRage(dt: Float) {
    if (rage <= 0f) return
    if (inTown) rage = 0f
    else if (sinceCombat > RAGE_IDLE_DELAY) rage = (rage - RAGE_DECAY * dt).coerceAtLeast(0f)
  }

  /** Sanctuary Ward: pulses holy damage at creatures inside and lightly heals the hero standing in it. */
  private fun updateWards(dt: Float) {
    forEachSnapshot(wards, wardPass) { w ->
      w.timeLeft -= dt
      w.tickTimer -= dt
      if (w.tickTimer > 0f) return@forEachSnapshot
      w.tickTimer = WARD_TICK
      smash(w.pos, w.radius - BREAK_REACH)
      effects += Fx(FxKind.WARD_PULSE, w.pos, 0f, w.radius, WARD_TICK)
      from(Skill.SANCTUARY_WARD.name) {
        for (e in liveEnemies()) if (w.contains(e.pos, e.type.radius)) damageEnemy(e, Hit(w.tickDamage, false), lifeOnHit = false)
        if (!heroDead && w.contains(pos, HERO_RADIUS)) healHero(stats.maxHp * WARD_HEAL)
      }
    }
    wards.removeAll { it.timeLeft <= 0f }
  }

  /** Fluff Cyclone: a damage pulse around the hero every [CYCLONE_TICK] while the spin lasts. */
  private fun updateCyclone(dt: Float) {
    if (cycloneTimer <= 0f) return
    cycloneTimer = (cycloneTimer - dt).coerceAtLeast(0f)
    cycloneTick -= dt
    if (cycloneTick > 0f) return
    cycloneTick = CYCLONE_TICK
    effects += Fx(FxKind.CYCLONE, pos, time * 12f, CYCLONE_RADIUS, CYCLONE_TICK)
    smash(pos, CYCLONE_RADIUS)
    from(Skill.FLUFF_CYCLONE.name) {
      for (e in liveEnemies()) {
        if (e.pos.dist(pos) <= CYCLONE_RADIUS + e.type.radius) damageEnemy(e, hit(cyclonePower * auraScale(), DamageTag.HEAVY), lifeOnHit = true)
      }
    }
  }

  fun drinkFlask(): Boolean {
    if (heroDead || helpless) return false
    // Session 41: a bleeding hero may always drink: the flask stanches a Guillotine Cleaver's Bleed.
    if (hp >= stats.maxHp && bleedTimer <= 0f) {
      float("Full health", pos, FloatKind.INFO)
      return false
    }
    val f = hero.flask.drink() ?: run {
      float("Flask empty!", pos, FloatKind.INFO)
      return false
    }
    setHero(hero.copy(flask = f))
    if (bleedTimer > 0f) {
      stanchBleed()
      float("Bleeding stanched", pos + Vec2(0f, -1.3f), FloatKind.INFO, 1.0f)
    }
    from(Origin.FLASK) { healHero(stats.maxHp * Flask.HEAL_FRACTION) }
    if (has(UniquePower.SANCTUARY_DOME)) { domeAt = pos; domeTimer = DOME_SECONDS } // Session 71
    effects += Fx(FxKind.HEAL, pos, 0f, 1.2f, 0.6f)
    cue(SoundCue.GULP)
    return true
  }

  /** Session 111: the drop chosen by [cycleLoot], for as long as it lies in reach; null: the nearest is meant. */
  var lootPick: LootDrop? = null
    private set

  private fun lootReachable(d: LootDrop) = d.item != null && d.pos.dist(pos) < PICKUP_RADIUS && lootVisible(d)

  /** Session 111: goes on by [step] among the gear in reach, the rarest first and the nearer first among equals, round and round. False with fewer than two to choose from. */
  fun cycleLoot(step: Int): Boolean {
    val now = (interaction() as? Interaction.PickUp)?.drop ?: return false
    val all = drops.filter(::lootReachable).sortedWith(compareByDescending<LootDrop> { it.item!!.rarity }.thenBy { it.pos.dist(pos) }.thenBy { it.id })
    if (all.size < 2) return false
    lootPick = all[(all.indexOf(now) + step).mod(all.size)]
    return true
  }

  fun forgetLootPick() { lootPick = null }

  /** The nearest NPC or loot within reach, if any. */
  fun interaction(): Interaction? {
    if (heroDead) return null
    val inReach = drops.filter(::lootReachable)
    val drop = lootPick?.takeIf { it in inReach } ?: inReach.minByOrNull { it.pos.dist(pos) }
    if (drop != null) return Interaction.PickUp(drop, more = inReach.size - 1)
    val npc = world.npcs.filter {
      it.pos.dist(pos) < world.promptReach(it) && !(it.kind == NpcKind.TREASURE_CHEST && it.id in openedChests) && !(it.kind == NpcKind.SHRINE && it.id in usedShrines) &&
        !(it.kind == NpcKind.PIP && !pipAtHome()) && !(it.kind == NpcKind.SLUICE_VALVE && hero.act2.valveTurned(it.id)) &&
        !(it.kind == NpcKind.SUNSTONE_BEACON && hero.act3.beaconLit(it.id)) && !(it.kind == NpcKind.CHIME_BELL && hero.act3.bellStilled(it.id)) &&
        !(it.kind in THRONE_PORTALS && !throneOpen(it.kind)) &&
        !(it.kind == NpcKind.SUN_STANDARD && (hero.act3.coloursStruck || standardHold != null)) &&
        eventOf(it)?.let { e -> e.stage == EventStage.ACTIVE || e.stage == EventStage.LOOTED } != true
    }
      .minByOrNull { it.pos.dist(pos) }
    return npc?.let {
      when {
        eventOf(it)?.stage == EventStage.CLEARED -> Interaction.WithNpc(it, "Open")
        // Session 49; Session 88: each Act's own hub.
        it.kind == NpcKind.FIELD_PORTAL && zone.isLateAct -> Interaction.WithNpc(it, hubPrompt(world.heroPortalHub))
        // Session 96: every way home says which town it leads to.
        it.kind == NpcKind.TOWN_PORTAL || it.kind == NpcKind.BOSS_PORTAL || it.kind in THRONE_PORTALS -> Interaction.WithNpc(it, hubPrompt(Waystone.hub(zone.actTab)))
        (it.kind == NpcKind.RIFT_EXIT || it.kind == NpcKind.VISION_EXIT) && it.id == 1 -> Interaction.WithNpc(it, hubPrompt(mapHome))
        it.kind == NpcKind.STAR_ROAD && hero.act4.sanctumCleared -> Interaction.WithNpc(it, "Enter") // Session 70
        it.kind == NpcKind.STAR_GATE && hero.act4.roadCleared -> Interaction.WithNpc(it, "Enter") // Session 71
        // Session 95: what each endgame's station is for, and whether it is open yet.
        it.kind == NpcKind.RIFT_STONE -> Interaction.WithNpc(it, if (Rifts.unlocked(hero)) "Open Rifts" else "Rifts (sealed)")
        it.kind == NpcKind.ASTROLABE -> Interaction.WithNpc(it, if (StarChart.awake(hero)) "Open Visions" else "Visions (sealed)")
        else -> Interaction.WithNpc(it)
      }
    }
  }

  fun interact() {
    if (helpless) return
    when (val i = interaction()) {
      is Interaction.PickUp -> pickUp(i.drop)
      is Interaction.WithNpc -> when (i.npc.kind) {
        NpcKind.CAMPFIRE -> rest()
        NpcKind.CRYPT_ENTRANCE -> enterCrypts()
        NpcKind.CRYPT_EXIT -> teleport(world.cryptReturn)
        NpcKind.TREASURE_CHEST -> openChest(i.npc)
        NpcKind.LAIR_PORTAL -> enterLair(i.npc.lair!!)
        NpcKind.LAIR_EXIT -> leaveLair(i.npc.lair!!)
        NpcKind.TOWN_PORTAL -> takeTownPortal(i.npc.lair!!)
        NpcKind.BOSS_PORTAL, NpcKind.SUMMIT_PORTAL, NpcKind.OBSERVATORY_PORTAL -> takeBossPortal(i.npc)
        NpcKind.FIELD_PORTAL -> takeFieldPortal()
        NpcKind.RETURN_PORTAL -> takeReturnPortal()
        NpcKind.FOUNDRY_GATE -> enterFoundry()
        NpcKind.FOUNDRY_EXIT -> teleport(world.foundryReturn)
        NpcKind.HIGHROAD_GATE -> enterHighroad()
        NpcKind.HIGHROAD_EXIT -> teleport(world.highroadReturn)
        NpcKind.SHRINE -> pray(i.npc)
        NpcKind.PROVING_EXIT -> {
          teleport(world.waystoneArrival(Waystone.OAKHAVEN))
          events += GameEvent.Toast("The proving portal sets you down in Oakhaven Watch.")
        }
        NpcKind.CAUSEWAY_EXIT -> {
          teleport(world.waystoneArrival(Waystone.OAKHAVEN))
          events += GameEvent.Toast("The pilgrims' road carries you home to Oakhaven Watch.")
        }
        NpcKind.ABBEY_POSTERN -> enterPostern()
        NpcKind.CELLAR_DOOR -> teleport(world.cellars[i.npc.id].arrival)
        NpcKind.CELLAR_EXIT -> teleport(world.cellarReturn(world.cellars[i.npc.id]))
        NpcKind.BLIGHT_TOTEM, NpcKind.GILDED_CHEST -> eventOf(i.npc)?.let { if (it.stage == EventStage.CLEARED) openCache(it) else springEvent(it) }
        NpcKind.RIFT_STONE -> if (Rifts.unlocked(hero)) {
          // Session 15: the stone opens on the tier this hero picked last (or their highest).
          if (riftPlan.let { p -> p == null || (p.crest != null && hero.bag.none { it.id == p.crestId }) }) planRift(Rifts.defaultTier(hero))
          events += GameEvent.OpenNpc(NpcKind.RIFT_STONE)
        } else {
          events += GameEvent.Toast(Rifts.COLD)
        }
        NpcKind.RIFT_EXIT -> leaveRift(i.npc.id == 1)
        NpcKind.ASTROLABE -> events += if (StarChart.awake(hero)) GameEvent.OpenNpc(NpcKind.ASTROLABE) else GameEvent.Toast(StarChart.COLD)
        NpcKind.VISION_EXIT -> leaveVision()
        // Session 45: Act II.
        NpcKind.DESCENT_STAIR -> descend()
        NpcKind.HOLD_STAIR -> teleport(world.descentReturn)
        NpcKind.WILDS_TUNNEL -> teleport(world.wildsArrival)
        NpcKind.GALLERY_TUNNEL -> enterGalleries()
        NpcKind.WILDS_EXIT, NpcKind.GALLERY_EXIT -> teleport(world.holdArrival)
        NpcKind.WATCHPOST -> events += GameEvent.Toast(
          if (hero.act2.lantern == QuestStage.READY_TO_TURN_IN || hero.act2.lantern == QuestStage.COMPLETE) "The Lamplighter Watchpost's beacon burns bright and steady."
          else "The Watchpost's beacon is cold. Only Pip knows how to relight it.",
        )
        NpcKind.DEEP_GATE -> enterHalls()
        // Session 79: the Runesaw Halls, between Krag's gate and the Mycelium, and the Gilded Mews, between the Belfry and the Summit.
        NpcKind.HALLS_EXIT -> teleport(world.hallsReturn)
        NpcKind.RUNE_BRAKE -> setBrake(i.npc.id)
        NpcKind.LOWER_GATE -> enterMycelium()
        NpcKind.MEWS_GATE -> enterMews()
        NpcKind.MEWS_EXIT -> teleport(world.mewsReturn)
        NpcKind.SUN_STANDARD -> looseWinch()
        // Session 49: Act II's finale.
        NpcKind.MYCELIUM_EXIT -> teleport(world.myceliumReturn)
        NpcKind.SLUICE_VALVE -> turnValve(i.npc.id)
        // Session 52: the Root-Vaults lie between the Mycelium's bridge and the Throne.
        NpcKind.VAULTS_GATE -> teleport(world.vaultsArrival)
        NpcKind.VAULTS_EXIT -> teleport(if (world.canalDrained) world.vaultsReturn else world.myceliumArrival)
        NpcKind.THRONE_GATE -> enterThrone()
        NpcKind.THRONE_EXIT -> teleport(world.throneReturn)
        // Session 60: the lift up always asks first; the one down just goes.
        NpcKind.SUNSTONE_LIFT -> events += if (Act3State.liftOpen(hero)) GameEvent.OpenNpc(NpcKind.SUNSTONE_LIFT) else GameEvent.Toast(Act3State.LIFT_SEALED)
        NpcKind.RETURN_LIFT -> {
          teleport(world.liftReturn)
          events += GameEvent.Toast("The lift sinks through the cliff and sets you down in Deepdelve Lantern-Hold.")
        }
        NpcKind.SUNSTONE_BEACON -> lightBeacon(i.npc.id)
        NpcKind.BELFRY_GATE -> enterBelfry()
        NpcKind.BELFRY_EXIT -> teleport(world.belfryReturn)
        NpcKind.CHIME_BELL -> stillBell(i.npc.id)
        NpcKind.SUMMIT_GATE -> enterSummit()
        NpcKind.SUMMIT_EXIT -> teleport(world.summitReturn)
        // Session 69: over the Astral Bridge and back, and the arch at its far end.
        NpcKind.STARLIGHT_LIFT -> enterStarfall()
        NpcKind.STARLIGHT_RETURN -> {
          teleport(world.starfallReturn)
          events += GameEvent.Toast("The lift slides back down the starlight and sets you by the Archon's hearth.")
        }
        // Session 70: onto the Astral Causeway and back, and the gate at its far end.
        NpcKind.STAR_ROAD -> enterStarRoad()
        NpcKind.STAR_ROAD_RETURN -> leaveStarRoad()
        NpcKind.STAR_GATE -> enterObservatory() // Session 71
        NpcKind.STAR_GATE_RETURN -> leaveObservatory()
        else -> events += GameEvent.OpenNpc(i.npc.kind)
      }
      null -> Unit
    }
  }

  // =====================================================================================
  // Session 29: the side clearings' mini-events
  // =====================================================================================

  fun eventOf(npc: Npc): WildEvent? =
    if (npc.kind == NpcKind.BLIGHT_TOTEM || npc.kind == NpcKind.GILDED_CHEST) wildEvents[npc.id] else null

  private val ambushers: List<Enemy> get() = enemies.subList(ambushStart, ambushStart + WildEvent.POOL)

  /** The totem is cleansed, or the gilded lid lifted: everything lying in wait for that comes out at once. */
  private fun springEvent(ev: WildEvent) {
    if (ev.stage != EventStage.DORMANT) return
    dismissAmbush()
    ev.stage = EventStage.ACTIVE
    val at = ev.npc.pos
    ev.left.forEachIndexed { i, type ->
      val e = ambushers[i]
      e.type = type
      e.home = world.travel(at, Vec2.fromAngle(i * 2f * PI.toFloat() / ev.left.size + 0.6f), AMBUSH_RADIUS, type.radius)
      e.reset()
      val leads = i == 0 && championOdds != ChampionOdds.NONE
      e.promote(if (leads) MonsterRank.MAGIC else MonsterRank.NORMAL, if (leads) Champions.rollMods(championRandom, 1) else emptyList())
      e.hp = e.maxHp
      e.state = AiState.CHASE
      e.attackTimer = 0.9f + i * 0.2f
      effects += Fx(if (ev.totem) FxKind.SHADOW_STEP else FxKind.DEATH_PUFF, e.pos, 0f, 1.1f, 0.6f)
    }
    float(if (ev.totem) "The blight fights back!" else "Ambush!", at + Vec2(0f, -2f), FloatKind.INFO, 1.6f)
    events += GameEvent.Toast(if (ev.totem) "The totem cracks, and the blight in it takes shape. Put it down!" else "The chest was bait. Ambush!")
  }

  /** Watches the running event: cleared once its wave is down; lost for now if the hero leaves it behind (or wakes up in town). */
  private fun updateEvents() {
    val ev = wildEvents.firstOrNull { it.stage == EventStage.ACTIVE } ?: return
    val up = ambushers.filter { it.alive }
    ev.left = up.map { it.type }
    when {
      up.isEmpty() -> {
        ev.stage = EventStage.CLEARED
        effects += Fx(FxKind.HEAL, ev.npc.pos, 0f, 1.6f, 0.8f)
        float(if (ev.totem) "Cleansed!" else "The way is clear!", ev.npc.pos + Vec2(0f, -2f), FloatKind.GOLD, 1.6f)
        events += GameEvent.Toast(if (ev.totem) "The totem crumbles and leaves a chest behind." else "The ambush is broken. The gilded chest is yours.")
      }
      pos.dist(ev.npc.pos) > EVENT_LEASH -> {
        dismissAmbush()
        ev.stage = EventStage.DORMANT
      }
    }
  }

  private fun dismissAmbush() = ambushers.forEach { if (it.alive) dormant(it) }

  /** The prize: a Rare, something Magic or better, orbs and gold at the region's level. */
  private fun openCache(ev: WildEvent) {
    ev.stage = EventStage.LOOTED
    val lvl = chestLevel(ev.region)
    val at = ev.npc.pos + Vec2(0f, 0.9f)
    dropItem(loot.roll(itemLevel = chestItemLevel(ev.region), areaLevel = ev.region.levels.last, minRarity = Rarity.RARE, magicFind = magicFind()), at + Vec2(-0.7f, 0.5f))
    if (random.nextFloat() < 0.5f) dropItem(loot.roll(itemLevel = chestItemLevel(ev.region), areaLevel = ev.region.levels.last, minRarity = Rarity.MAGIC, magicFind = magicFind()), at + Vec2(0.7f, 0.6f))
    dropOrb(campaignOrb(ev.region), at + Vec2(0f, 0.3f))
    dropUnmaking(OrbCrafting.UNMAKING_CHEST, at + Vec2(-0.2f, 0.9f))
    dropGold(lvl * 4 + random.nextInt(lvl * 4), at + Vec2(0f, 0.8f))
    effects += Fx(FxKind.HEAL, ev.npc.pos, 0f, 1.0f, 0.5f)
    float("Treasure!", ev.npc.pos + Vec2(0f, -1.2f), FloatKind.GOLD, 1.2f)
  }

  /** Through the crypt door, if the Briar Hollow quest has opened it. */
  fun enterCrypts(): Boolean {
    if (!hero.cryptUnlocked) {
      events += GameEvent.Toast("The crypt door is sealed with blighted thorns. Clear the Briar Hollow for Elder Aldous first.")
      return false
    }
    teleport(world.cryptArrival)
    return true
  }

  /** Through the sluice-gate in the Abbot's hall into the Coppermill Foundry, once quest 3 is accepted. */
  fun enterFoundry(): Boolean {
    if (!hero.foundryUnlocked) {
      events += GameEvent.Toast("The sluice-gate is chained shut. Elder Aldous must send you into the Foundry first.")
      return false
    }
    teleport(world.foundryArrival)
    return true
  }

  /** Through the gate at the end of the Foundry onto King's Blighted Highroad, once quest 4 is accepted. */
  fun enterHighroad(): Boolean {
    if (!hero.highroadUnlocked) {
      events += GameEvent.Toast("The Highroad gate is barred with blighted iron. Elder Aldous has not sent you this far yet.")
      return false
    }
    teleport(world.highroadArrival)
    return true
  }

  // =====================================================================================
  // Session 43: the hidden Trap Proving Ground (the TESTING43 Cat only)
  // =====================================================================================

  /** Why the hero can't go to the Trap Proving Ground now, or null if they can. */
  fun provingBlocker(): String? = when {
    !hero.provingGround -> "No such place."
    heroDead -> "Not now."
    zone == Zone.PROVING_GROUND -> "You are in the Proving Ground already."
    world.lairAt(pos)?.let { world.isSealed(it) } == true -> "The seal on the arena holds you here. Win the fight first."
    else -> null
  }

  /** Warps the TESTING43 hero to the Proving Ground's muster hall and stands its two slow guards up on their landings. */
  fun enterProvingGround(): Boolean {
    provingBlocker()?.let { events += GameEvent.Toast(it); return false }
    for (e in provingGuards()) {
      e.home = e.patrolBeat!!.first()
      e.levelBonus = ProvingGround.LEVEL - e.type.level
      e.reset()
      e.hasteMul = ProvingGround.GUARD_PACE
    }
    teleport(world.provingArrival, SoundCue.WAYSTONE)
    events += GameEvent.Toast("The Trap Proving Ground: an S-bend track on a 4-phase sequence whose 3-wave train rolls straight back into Alternating, 3.4 s checkerboard halls and a cleaver lane. The portal by the hall leads home.")
    return true
  }

  /** The Proving Ground's two patrol guards (dead or alive). */
  fun provingGuards(): List<Enemy> = enemies.subList(provingStart, deepStart)

  /** Session 45: is Pip in the Lantern-Hold (not out on the Fungal Wilds road with the hero)? */
  fun pipAtHome(): Boolean = hero.act2.lantern != QuestStage.ACTIVE

  // =====================================================================================
  // Session 45: Act II, the Glow-Root Depths (Deepdelve Lantern-Hold, the Fungal Wilds, the Crystal Galleries)
  // =====================================================================================

  /** Act II's resident creatures (camps, geodes and Krag). */
  fun deepResidents(): List<Enemy> = enemies.subList(deepStart, escortStart)
  /** Quest V's ambush pool. */
  fun escortAmbushers(): List<Enemy> = enemies.subList(escortStart, escortStart + Deepdelve.AMBUSH_POOL)
  val krag: Enemy get() = enemies.first { it.type == EnemyType.KRAG }
  fun geodes(): List<Enemy> = deepResidents().filter { it.type == EnemyType.BLIGHT_GEODE }
  /** Krag is invulnerable while any Corrupted Blight-Geode stands. */
  fun kragWarded(): Boolean = geodes().any { it.alive }

  /** Quest V's escort while it walks: Pip's spot, health, the road waypoint he heads for, and the ambush in progress (if any). */
  class Escort(var pos: Vec2, var waypoint: Int) {
    var hp = Deepdelve.PIP_HP
    /** Session 49: his Lantern Flare is spent for this run, and when it went off ([GameEngine.time]). */
    var flareUsed = false
    var flareAt = -9f
    var ambush = -1
    var walking = false
    var facing = 0f
    /** Session 50: health still to come back on this stretch of road ([Deepdelve.MEND_SHARE] after each ambush). */
    var mend = 0f
    /** Session 51: how far through the Lantern Flare's burst he is at [now] (0–1), or null when it isn't playing. */
    fun flareProgress(now: Float): Float? = ((now - flareAt) / LanternFlare.SECONDS).takeIf { flareUsed && it in 0f..1f }
  }
  var escort: Escort? = null
    private set

  /** Session 51: Pip at the end of his road: a word of thanks, then through the Town Portal he has opened ([Deepdelve.PIP_PORTAL]). */
  class Farewell(var pos: Vec2) {
    var age = 0f
    val walking: Boolean get() = age >= Deepdelve.FAREWELL_SECONDS
  }
  var pipFarewell: Farewell? = null
    private set
  /** Seconds the hero has stood outside Pip's lantern light (the gloom smothers past [Deepdelve.GLOOM_GRACE]). */
  var gloomTimer = 0f
    private set
  private var gloomTick = 0f
  /** Is the hero out in the Fungal Wilds' smothering gloom, away from Pip's lantern? */
  val inGloom: Boolean get() = escort != null && zone == Zone.FUNGAL_WILDS && escort!!.pos.dist(pos) > Deepdelve.LANTERN_RADIUS

  /** Why the Descent Stair stays shut, or null once it is open. */
  fun descentBlocker(): String? =
    if (hero.act2.descentOpen) null else "A forgotten mole-stair, its door rusted fast. Slay High Inquisitor Vane, or come back at Lv ${Act2State.DESCENT_LEVEL}, to force it."

  private fun openDescent(reason: String) {
    if (hero.act2.descentOpen) return
    setHero(hero.copy(act2 = hero.act2.openDescent()))
    events += GameEvent.Toast(reason)
  }

  /** Down the Descent Stair to Deepdelve Lantern-Hold (Act II's banner the first time). */
  fun descend(): Boolean {
    descentBlocker()?.let { events += GameEvent.Toast(it); return false }
    teleport(world.holdArrival, SoundCue.WAYSTONE)
    if (!hero.act2.introSeen) {
      setHero(hero.copy(act2 = hero.act2.copy(introSeen = true)))
      events += GameEvent.Banner(Act2State.ACT_TITLE, "Deepdelve Lantern-Hold: the cavern folk's last lit hall")
    }
    return true
  }

  // ---- Session 49: Act II's finale, and the Elder's way down to it ----

  /** The Elder's first word after the Crown is reforged: the Rifts. He wakes Deepdelve's waystone and flags his second. */
  fun hearRiftTalk(): Boolean = ElderStep.hearRifts(hero)?.let { setHero(it); true } ?: false

  /** The Elder's second: "Go to Act II" ([go]) sets the hero down in Deepdelve Lantern-Hold, "Stay in Act I" leaves them where they are. */
  fun chooseAct(go: Boolean): Boolean {
    if (heroDead) return false
    setHero(ElderStep.choose(hero) ?: return false)
    if (go) descend() else events += GameEvent.Toast("Deepdelve Lantern-Hold now answers at every Ancient Waystone, under ${Act2State.ACT_NUMERAL}.")
    return true
  }

  // ---- Session 79: the Runesaw Halls ----

  /** The Runesaw Halls' garrison, and Hrungar (Quest VII's quarry). */
  fun hallsGarrison(): List<Enemy> = enemies.subList(hallsStart, mewsStart)
  val hrungar: Enemy get() = enemies[mewsStart - 1]

  /** Through the deep gate past Krag's hall into the Runesaw Halls. The waystone on their landing answers at once. */
  fun enterHalls(): Boolean {
    if (!hero.act2.deepGateOpen) {
      events += GameEvent.Toast("A gate of fused crystal. Krag's bulk is wedged against it.")
      return false
    }
    teleport(world.hallsArrival)
    attuneOnArrival(Waystone.RUNESAW_HALLS)
    return true
  }

  private fun attuneOnArrival(w: Waystone) {
    if (w in hero.waystones) return
    setHero(hero.attune(w))
    events += GameEvent.WaystoneAttuned(w)
  }

  /** Quest VII: sets Rune-Brake [i] once the watch posted round it is down. Its bank of blades stops for good, standing in its slots. */
  fun setBrake(i: Int): Boolean {
    if (i !in 0 until Act2State.BRAKES || heroDead) return false
    if (hero.act2.brakeSet(i)) {
      events += GameEvent.Toast("The brake is set, and its runes are cold.")
      return false
    }
    val at = world.halls(RunesawHalls.BRAKES[i])
    if (hallsGarrison().any { it.alive && it.home.dist(at) < RunesawHalls.BRAKE_GUARD }) {
      events += GameEvent.Toast("The mill's watch still guards this brake. Put them down first.")
      return false
    }
    setHero(hero.copy(act2 = hero.act2.setBrake(i)))
    cue(SoundCue.TRAP_CLANK)
    effects += Fx(FxKind.HEAL, at, 0f, 1.8f, 0.8f)
    if (hero.act2.brakes < Act2State.BRAKES) events += GameEvent.Toast("The brake bites, and a pair of blades grinds to a halt. ${hero.act2.brakes} of ${Act2State.BRAKES} set.")
    else events += GameEvent.Banner("The runesaws fall silent!", if (hero.act2.hrungarSlain) "The lower gate to the Sunken Mycelium stands open" else "Hrungar's fire still holds the lower gate shut")
    return true
  }

  fun acceptHalls(): Boolean = takeAct2(hero.act2.acceptHalls(), "${Act2State.HALLS_NUMERAL}: ${Act2State.HALLS_TITLE}. Set the three Rune-Brakes past the deep gate, and slay Hrungar.")

  fun turnInHalls(): Item? {
    if (hero.act2.halls != QuestStage.READY_TO_TURN_IN) return null
    return payAct2(hero.act2.turnInHalls(), Act2State.HALLS_GOLD, Act2State.HALLS_SHARDS, Act2State.HALLS_XP, Act2State.HALLS_ITEM_LEVEL)
  }

  /** Through the Halls' lower gate into the Sunken Mycelium. */
  fun enterMycelium(): Boolean {
    if (!hero.act2.lowerGateOpen) {
      events += GameEvent.Toast(Act2State.LOWER_GATE_SEALED)
      return false
    }
    teleport(world.myceliumArrival)
    return true
  }

  fun acceptMycelium(): Boolean = takeAct2(hero.act2.acceptMycelium(), "${Act2State.MYCELIUM_NUMERAL}: ${Act2State.MYCELIUM_TITLE}. Turn the three Sluice-Valves past the mill's lower gate.")
  fun acceptVaults(): Boolean = takeAct2(hero.act2.acceptVaults(), "${Act2State.VAULTS_NUMERAL}: ${Act2State.VAULTS_TITLE}. Hunt down Gorrath across the bridge and take the ${Act2State.RELIC_KEY}.")
  fun acceptThrone(): Boolean = takeAct2(hero.act2.acceptThrone(), "${Act2State.THRONE_NUMERAL}: ${Act2State.THRONE_TITLE}. Sever the three Tendrils, then slay Matriarch Vespera.")

  private fun takeAct2(next: Act2State, toast: String): Boolean {
    if (next == hero.act2) return false
    setHero(hero.copy(act2 = next))
    events += GameEvent.Toast(toast)
    return true
  }

  fun turnInMycelium(): Item? {
    if (hero.act2.mycelium != QuestStage.READY_TO_TURN_IN) return null
    return payAct2(hero.act2.turnInMycelium(), Act2State.MYCELIUM_GOLD, Act2State.MYCELIUM_SHARDS, Act2State.MYCELIUM_XP, Act2State.MYCELIUM_ITEM_LEVEL)
  }

  fun turnInVaults(): Item? {
    if (hero.act2.vaults != QuestStage.READY_TO_TURN_IN) return null
    return payAct2(hero.act2.turnInVaults(), Act2State.VAULTS_GOLD, Act2State.VAULTS_SHARDS, Act2State.VAULTS_XP, Act2State.VAULTS_ITEM_LEVEL)
  }

  // ---- Session 52: the Petrified Root-Vaults and the Hollow Throne's guards ----

  /** Quest IX's quarry (Session 89): he walks the Vaults with the Relic Key. */
  val rootWarden: Enemy get() = enemies.first { it.type == EnemyType.ROOT_WARDEN }
  /** Who holds the spike hall's islands, and each Tendril's pair (two by two). */
  fun islandGuards(): List<Enemy> = deepResidents().let { d -> d.subList(d.size - TENDRIL_PAIRS - Deepdelve.ISLAND_GUARDS.size, d.size - TENDRIL_PAIRS) }
  fun tendrilGuards(): List<Enemy> = deepResidents().takeLast(TENDRIL_PAIRS)
  /** Void-Surge: how many Tendrils have been severed in this fight, while any still stands to feed the guards. */
  fun voidSurge(): Int = tendrils().count { !it.alive }.let { if (it >= Act2State.TENDRILS) 0 else it }

  /** Through the archway to the Hollow Throne, once Gorrath's Relic Key is taken. */
  fun enterThrone(): Boolean {
    if (!hero.act2.throneOpen) {
      events += GameEvent.Toast(Act2State.THRONE_SEALED)
      return false
    }
    teleport(world.throneArrival)
    return true
  }

  /** Session 89: Gorrath is down: the Relic Key goes straight to the hero, as a Seal Key does. Beaten again, he has none left to give. */
  private fun wardenFell(e: Enemy) {
    if (hero.act2.relicKey) {
      events += GameEvent.Toast("Gorrath falls again.")
      return
    }
    val wasOpen = hero.act2.throneOpen
    setHero(hero.copy(act2 = hero.act2.takeRelicKey()))
    float("${Act2State.RELIC_KEY}!", e.pos + Vec2(0f, -1.8f), FloatKind.GOLD, 2f)
    effects += Fx(FxKind.JUDGEMENT, e.pos, 0f, 2f, 0.6f)
    cue(SoundCue.BOSS_DOWN)
    events += GameEvent.Banner("Gorrath falls!", if (wasOpen) "The ${Act2State.RELIC_KEY} is yours" else "The ${Act2State.RELIC_KEY} is yours: the archway to the Hollow Throne will open to it")
  }

  /** The Hollow Throne's guards take their Void-Surge, and each standing Tendril near the hero gathers its pulse. */
  private fun updateThrone(dt: Float) {
    if (zone != Zone.HOLLOW_THRONE) return
    val surge = voidSurge()
    for (g in tendrilGuards()) g.surge = surge
    if (heroDead) return
    for (t in tendrils()) {
      if (!t.alive) continue
      t.specialTimer -= dt
      if (t.specialTimer > 0f || t.pos.dist(pos) > PULSE_SIGHT || !world.lineOfSight(t.pos, pos)) continue
      t.specialTimer = PULSE_INTERVAL
      hazards += Hazard(
        HazardKind.VOID_PULSE, t.pos, PULSE_RADIUS, PULSE_FUSE + BLOOM_AFTER, CombatEngine.referenceHeroHp(t.level) * CombatEngine.VOID_PULSE_SHARE, t.level,
      )
    }
  }

  // ---- Session 60: Act III, the Sunstone Approach ----

  /** The Sunstone Approach's garrison, and its Gate Captain (Quest X's quarry). */
  fun garrison(): List<Enemy> = enemies.subList(spireStart, spireStart + SunstoneApproach.CAMPS.size)
  val gateCaptain: Enemy get() = garrison().first { it.type == EnemyType.GATE_CAPTAIN }

  /**
   * Up the Sunstone Lift: only ever called once the hero has said yes to [Act3State.LIFT_PROMPT], from beside it. The Hearth Outpost's waystone answers
   * at once, so the way back (it, or the lift down) is open from the first moment.
   */
  fun ascendLift(): Boolean {
    if (heroDead || helpless || world.hold(Deepdelve.SUN_LIFT).dist(pos) > TALK_RADIUS + 0.3f) return false
    if (!Act3State.liftOpen(hero)) {
      events += GameEvent.Toast(Act3State.LIFT_SEALED)
      return false
    }
    val first = !hero.act3.ascended
    teleport(world.spireArrival, SoundCue.WAYSTONE)
    if (first) {
      setHero(hero.copy(act3 = hero.act3.ascend()))
      events += GameEvent.Banner(Act3State.ACT_TITLE, "The Sunstone Approach: golden stone, high wind and open sky")
    }
    if (Waystone.SUNSTONE_APPROACH !in hero.waystones) {
      setHero(hero.attune(Waystone.SUNSTONE_APPROACH))
      events += GameEvent.WaystoneAttuned(Waystone.SUNSTONE_APPROACH)
    }
    return true
  }

  fun acceptAscent(): Boolean {
    val next = hero.act3.acceptAscent()
    if (next == hero.act3) return false
    setHero(hero.copy(act3 = next))
    events += GameEvent.Toast("${Act3State.ASCENT_NUMERAL}: ${Act3State.ASCENT_TITLE}. Light the three Sunstone Beacons and defeat the Gate Captain.")
    return true
  }

  fun turnInAscent(): Item? {
    if (hero.act3.ascent != QuestStage.READY_TO_TURN_IN) return null
    return payQuest(
      hero.copy(act3 = hero.act3.turnInAscent()), Act3State.ASCENT_GOLD, Act3State.ASCENT_SHARDS, Act3State.ASCENT_XP, Act3State.ASCENT_ITEM_LEVEL,
    )
  }

  /** Quest X: lights Sunstone Beacon [i] once the garrison posted round it is down. */
  fun lightBeacon(i: Int): Boolean {
    if (i !in 0 until Act3State.BEACONS || heroDead || hero.act3.beaconLit(i)) return false
    val at = world.spire(SunstoneApproach.BEACONS[i])
    if (garrison().any { it.alive && it.home.dist(at) < SunstoneApproach.BEACON_GUARD }) {
      events += GameEvent.Toast("The garrison still holds this beacon. Put them down first.")
      return false
    }
    setHero(hero.copy(act3 = hero.act3.lightBeacon(i)))
    cue(SoundCue.SHRINE)
    effects += Fx(FxKind.HEAL, at, 0f, 2f, 0.9f)
    if (hero.act3.beacons >= Act3State.BEACONS) events += GameEvent.Banner("The beacons are lit!", "Golden fire burns the length of the Sunstone Approach")
    else events += GameEvent.Toast("The beacon catches, and its light runs along the cliff. ${hero.act3.beacons} of ${Act3State.BEACONS} lit.")
    return true
  }

  // ---- Session 61: the Clockwork Belfry ----

  /** The Belfry's garrison, and its master (Quest XI's quarry). */
  fun belfryGarrison(): List<Enemy> = enemies.subList(belfryStart, belfryStart + ClockworkBelfry.CAMPS.size + 1)
  val corvus: Enemy get() = enemies[belfryStart + ClockworkBelfry.CAMPS.size]

  /** Through the gate behind the Gate Captain, once he has fallen. The waystone at the tower's foot answers at once. */
  fun enterBelfry(): Boolean {
    if (!hero.act3.belfryOpen) {
      events += GameEvent.Toast(Act3State.BELFRY_SEALED)
      return false
    }
    teleport(world.belfryArrival)
    if (Waystone.CLOCKWORK_BELFRY !in hero.waystones) {
      setHero(hero.attune(Waystone.CLOCKWORK_BELFRY))
      events += GameEvent.WaystoneAttuned(Waystone.CLOCKWORK_BELFRY)
    }
    return true
  }

  fun acceptChime(): Boolean {
    val next = hero.act3.acceptChime()
    if (next == hero.act3) return false
    setHero(hero.copy(act3 = next))
    events += GameEvent.Toast("${Act3State.CHIME_NUMERAL}: ${Act3State.CHIME_TITLE}. Still the three Chime-Bells and defeat Belfry Master Corvus.")
    return true
  }

  fun turnInChime(): Item? {
    if (hero.act3.chime != QuestStage.READY_TO_TURN_IN) return null
    return payQuest(hero.copy(act3 = hero.act3.turnInChime()), Act3State.CHIME_GOLD, Act3State.CHIME_SHARDS, Act3State.CHIME_XP, Act3State.CHIME_ITEM_LEVEL)
  }

  /** Quest XI: stills Chime-Bell [i] once the garrison posted round it is down. With the third, the Great Bell falls silent for good. */
  fun stillBell(i: Int): Boolean {
    if (i !in 0 until Act3State.BELLS || heroDead || hero.act3.bellStilled(i)) return false
    val at = world.belfry(ClockworkBelfry.BELLS[i])
    if (belfryGarrison().any { it.alive && it.home.dist(at) < ClockworkBelfry.BELL_GUARD }) {
      events += GameEvent.Toast("The garrison still guards this bell. Put them down first.")
      return false
    }
    setHero(hero.copy(act3 = hero.act3.stillBell(i)))
    cue(SoundCue.TRAP_CLANK)
    effects += Fx(FxKind.HEAL, at, 0f, 1.6f, 0.8f)
    if (hero.act3.greatBellSilent) events += GameEvent.Banner("The Great Bell falls silent!", "For the first time in a year, only wind over the Belfry")
    else events += GameEvent.Toast("The Chime-Bell shivers and hangs still. ${hero.act3.bells} of ${Act3State.BELLS} stilled.")
    return true
  }

  /**
   * Corvus's measure ([CorvusFight]), whenever he is free: a run of talon-dashes (the rest follow in [stepEnemy] as each ends), the chime and its echo (in
   * [resolveAttack]), and between runs a slow circle round the hero, out of reach but open. True unless he has yet to get the hero in sight.
   */
  private fun weave(e: Enemy, dt: Float, speed: Float, toHero: Vec2, dist: Float): Boolean {
    if (!world.lineOfSight(e.pos, pos)) return false
    e.chained = false
    if (e.attackTimer <= 0f) {
      if (dist > CorvusFight.DASH_LENGTH + 1f) return false
      e.chain = CorvusFight.dashes(e.hp / e.maxHp)
      startWindup(e, AttackKind.TALON_DASH)
      return true
    }
    val ahead = toHero.normalized()
    val side = Vec2(-ahead.y, ahead.x) * e.flankSide
    val way = (if (dist < CorvusFight.CIRCLE - 0.4f) side - ahead else if (dist > CorvusFight.CIRCLE + 0.8f) side + ahead else side).normalized()
    if (!world.walkableFor(e, e.pos + way * 0.3f)) e.flankSide = -e.flankSide
    e.pos += way * (speed * 0.6f * dt)
    return true
  }

  /** One of his dashes is over: the next, or (the run done) the chime where he stands. */
  private fun afterTalonDash(e: Enemy) {
    e.chain--
    e.chained = true
    if (heroDead) { e.chain = 0; return }
    startWindup(e, if (e.chain > 0) AttackKind.TALON_DASH else AttackKind.BELL_CHIME)
  }

  // ---- Session 79: the Gilded Mews ----

  /** The Mews' garrison, and Ysolde (Quest XIII's quarry). */
  fun mewsGarrison(): List<Enemy> = enemies.subList(mewsStart, visionStart)
  val ysolde: Enemy get() = enemies[visionStart - 1]

  /** Up the stair behind the Belfry's crown, once Corvus has fallen. The waystone at its head answers at once. */
  fun enterMews(): Boolean {
    if (!hero.act3.mewsOpen) {
      events += GameEvent.Toast(Act3State.MEWS_SEALED)
      return false
    }
    teleport(world.mewsArrival)
    attuneOnArrival(Waystone.GILDED_MEWS)
    return true
  }

  fun acceptMews(): Boolean {
    val next = hero.act3.acceptMews()
    if (next == hero.act3) return false
    setHero(hero.copy(act3 = next))
    events += GameEvent.Toast("${Act3State.MEWS_NUMERAL}: ${Act3State.MEWS_TITLE}. Haul down the Great Sun-Standard of the Gilded Mews and defeat Ysolde.")
    return true
  }

  fun turnInMews(): Item? {
    if (hero.act3.mews != QuestStage.READY_TO_TURN_IN) return null
    return payQuest(hero.copy(act3 = hero.act3.turnInMews()), Act3State.MEWS_GOLD, Act3State.MEWS_SHARDS, Act3State.MEWS_XP, Act3State.MEWS_ITEM_LEVEL)
  }

  // Session 89: Quest XIII's hold.

  /** The Great Sun-Standard on its way down, while the hero holds its winch; null otherwise. */
  var standardHold: StandardHold? = null
    private set
  private val holdPool: List<Enemy> get() = enemies.subList(holdStart, holdStart + StandardHold.POOL)
  /** The falconers who have come for the standard and still stand. */
  fun holdFoes(): List<Enemy> = holdPool.filter { it.alive }

  /** Quest XIII: looses the Great Sun-Standard's winch once the yard's guard is down. From here it has to be held ([StandardHold]). */
  fun looseWinch(): Boolean {
    if (heroDead || hero.act3.coloursStruck || standardHold != null) return false
    val at = world.mews(GildedMews.STANDARD)
    if (mewsGarrison().any { it.alive && it.type != EnemyType.FALCON_MARSHAL && it.home.dist(at) < GildedMews.STANDARD_GUARD }) {
      events += GameEvent.Toast("The yard's guard still stands under the colours. Put them down first.")
      return false
    }
    standardHold = StandardHold(at)
    cue(SoundCue.TRAP_CLANK)
    events += GameEvent.Banner("Hold the winch!", "Stay by the Great Sun-Standard until the colours are down")
    return true
  }

  private fun updateHold(dt: Float) {
    val h = standardHold ?: return
    if (heroDead || zone != Zone.GILDED_MEWS || pos.dist(h.at) > StandardHold.LOST) {
      endHold()
      if (zone == Zone.GILDED_MEWS && !heroDead) events += GameEvent.Toast("The winch runs back, and the Great Sun-Standard flies again.")
      return
    }
    val wasHeld = h.held
    h.step(dt, pos, holdFoes().size)?.let { callFalconers(it) }
    if (wasHeld && !h.held) float("The winch stops!", h.at + Vec2(0f, -2.4f), FloatKind.INFO, 1.4f)
    if (!h.done) return
    for (e in holdFoes()) effects += Fx(FxKind.DEATH_PUFF, e.pos, 0f, 1.2f, 0.5f)
    // Session 90: the Falconer's stars go out with him, or they could fell a hero who has won.
    hazards.removeAll { it.kind == HazardKind.ARCANE_ORB && it.pos.dist(h.at) < StandardHold.LOST }
    endHold()
    setHero(hero.copy(act3 = hero.act3.strikeColours()))
    cue(SoundCue.SPLINTER)
    effects += Fx(FxKind.SMASH, h.at, 0f, 2.2f, 0.6f)
    events += GameEvent.Banner("The colours are struck!", if (hero.act3.summitOpen) "The stair to the Summit stands open" else "Ysolde still holds the flying court")
  }

  private fun callFalconers(w: StandardHold.Wave) {
    val free = holdPool.filter { !it.alive }.iterator()
    fun call(type: EnemyType, from: Vec2, sworn: StandardHold.Sworn? = null) {
      val e = free.next()
      e.type = type
      e.levelBonus = GildedMews.GARRISON_BONUS
      // They live by the mast while they are here, so none turns back half-way.
      e.home = world.mews(GildedMews.STANDARD)
      e.reset()
      e.hpShare = sworn?.toughness ?: 1f
      e.blowShare = sworn?.blows ?: 1f
      e.slamShare = sworn?.slams ?: 1f
      e.promote(if (sworn != null) MonsterRank.RARE else MonsterRank.NORMAL, sworn?.mods.orEmpty(), sworn?.title) // Session 90
      e.pos = world.resolve(world.mews(from), type.radius)
      e.state = AiState.CHASE
      effects += Fx(FxKind.DEATH_PUFF, e.pos, 0f, 1.2f, 0.5f)
    }
    for ((type, from) in w.comers) call(type, from)
    for (s in w.sworn) call(s.type, s.from, s)
    cue(SoundCue.PORTAL)
    if (w !== StandardHold.WAVES.first()) events += GameEvent.Toast(if (w === StandardHold.WAVES.last()) "They come from both sides, and the Sunsworn with them!" else "More falconers, up from the lawn!")
  }

  private fun endHold() {
    standardHold = null
    holdPool.forEach { if (it.alive) dormant(it) }
  }

  // ---- Session 65: the Sunstone Spire Summit ----

  /** The Summit's garrison, and Archon Solarius (Quest XII's quarry). */
  fun summitGarrison(): List<Enemy> = enemies.subList(summitStart, summitStart + SunstoneSummit.CAMPS.size + 1)
  val solarius: Enemy get() = enemies[summitStart + SunstoneSummit.CAMPS.size]
  private val sentinelPool: List<Enemy> get() = enemies.subList(sentinelStart, sentinelStart + SolariusFight.SENTINELS)
  /** The Clockwork Sentinels that stand right now. */
  fun liveSentinels(): List<Enemy> = sentinelPool.filter { it.alive }

  /** Up the last stair, once the Mews' colours are struck and Ysolde is beaten. The waystone at its head answers at once. */
  fun enterSummit(): Boolean {
    if (!hero.act3.summitOpen) {
      events += GameEvent.Toast(Act3State.SUMMIT_SEALED)
      return false
    }
    teleport(world.summitArrival)
    if (Waystone.SPIRE_SUMMIT !in hero.waystones) {
      setHero(hero.attune(Waystone.SPIRE_SUMMIT))
      events += GameEvent.WaystoneAttuned(Waystone.SPIRE_SUMMIT)
    }
    return true
  }

  fun acceptCrown(): Boolean {
    val next = hero.act3.acceptCrown()
    if (next == hero.act3) return false
    setHero(hero.copy(act3 = next))
    events += GameEvent.Toast("${Act3State.CROWN_NUMERAL}: ${Act3State.CROWN_TITLE}. Climb to the Summit and defeat Archon Solarius.")
    return true
  }

  fun turnInCrown(): Item? {
    if (hero.act3.crown != QuestStage.READY_TO_TURN_IN) return null
    val reward = payQuest(hero.copy(act3 = hero.act3.turnInCrown()), Act3State.CROWN_GOLD, Act3State.CROWN_SHARDS, Act3State.CROWN_XP, Act3State.CROWN_ITEM_LEVEL)
    events += GameEvent.Banner("${Act3State.ACT_NUMERAL} complete!", "The Crown of the Sunstone Spire belongs to the morning again")
    return reward
  }

  /** Solarius's thresholds ([SolariusFight]): his Sentinels and his second phase. Out of his Sanctuary there is no fight, and he is whole again. */
  private fun updateSolarius(dt: Float) {
    val s = solarius
    if (!s.alive) return
    if (heroDead || zone != Zone.SUNSTONE_SUMMIT || !world.inThroneSanctuary(pos)) {
      if (s.awake || s.state != AiState.IDLE || s.hp < s.maxHp) {
        s.reset()
        dismissMinions(EnemyType.CLOCKWORK_SENTINEL)
      }
      return
    }
    if (!s.awake) return
    val health = s.hp / s.maxHp
    if (health <= SolariusFight.FIRST_CALL / 100f && s.thresholdsCrossed.add(SolariusFight.FIRST_CALL)) callSentinels(s, SolariusFight.FIRST_SENTINELS)
    if (health <= SolariusFight.PHASE_TWO && s.phaseSeen < 2) {
      s.phaseSeen = 2
      s.beat = 0
      events += GameEvent.Toast("Solarius burns white! When the Sun-Ring opens, stand close or stand far, and then keep out of the middle.")
      float("Archon Solarius is enraged!", s.pos + Vec2(0f, -3f), FloatKind.INFO, 1.6f)
    }
    if (health <= SolariusFight.SECOND_CALL / 100f && s.thresholdsCrossed.add(SolariusFight.SECOND_CALL)) callSentinels(s, SolariusFight.SECOND_SENTINELS)
  }

  /** [n] Clockwork Sentinels step out round him, none of them on top of the hero. */
  private fun callSentinels(s: Enemy, n: Int) {
    val away = (pos - s.pos).angle
    sentinelPool.filter { !it.alive }.take(n).forEachIndexed { i, m ->
      val angle = away + 1.3f + i * (2f * PI.toFloat() - 2.6f) / (n - 1).coerceAtLeast(1)
      m.home = world.resolve(world.travel(s.pos, Vec2.fromAngle(angle), 3.4f, m.type.radius), m.type.radius)
      m.reset()
      m.state = AiState.CHASE
      effects += Fx(FxKind.JUDGEMENT, m.pos, 0f, 1.5f, 0.6f)
    }
    cue(SoundCue.TRAP_CLANK)
    // No banner: it would lie over the ground he is about to burn.
    float("Sentinels, to the Throne!", s.pos + Vec2(0f, -3.6f), FloatKind.INFO, 1.8f)
  }

  /** Solarius, free to act: his next attack, or a few paces of rest in which he closes in or sidles round. */
  private fun holdCourt(e: Enemy, dt: Float, speed: Float, toHero: Vec2, dist: Float): Boolean {
    if (!e.vision && !world.inThroneSanctuary(pos)) return true // updateSolarius sends him home
    e.awake = true
    e.chained = false
    if (e.attackTimer <= 0f) {
      startWindup(e, SolariusFight.next(e.beat++, e.phaseSeen >= 2, dist))
      return true
    }
    closeBlow(e, dist)
    val ahead = toHero.normalized()
    if (dist > SolariusFight.STAND) { e.pos += ahead * (speed * dt); return true }
    val side = Vec2(-ahead.y, ahead.x) * e.flankSide
    if (!world.walkableFor(e, e.pos + side * 0.3f)) e.flankSide = -e.flankSide
    e.pos += side * (speed * 0.4f * dt)
    return true
  }

  // ---- Session 69: Act IV, the Starfall Sanctum ----

  /** The Sanctum's keepers, and Star-Seer Aelira (Quest XIII's quarry). */
  fun starfallKeepers(): List<Enemy> = enemies.subList(starfallStart, starfallStart + StarfallSanctum.CAMPS.size + 1)
  val aelira: Enemy get() = enemies[starfallStart + StarfallSanctum.CAMPS.size]

  /** Over the Astral Bridge, once Solarius has fallen. The waystone in the Astronomer's Lee answers at once. */
  fun enterStarfall(): Boolean {
    if (!Act4State.bridgeOpen(hero)) {
      events += GameEvent.Toast(Act4State.BRIDGE_SEALED)
      return false
    }
    val first = !hero.act4.entered
    teleport(world.starfallArrival, SoundCue.WAYSTONE)
    if (first) {
      setHero(hero.copy(act4 = hero.act4.enter()))
      events += GameEvent.Banner(Act4State.ACT_TITLE, "The Starfall Sanctum: indigo stone, cold light and no ground below")
    }
    if (Waystone.STARFALL_SANCTUM !in hero.waystones) {
      setHero(hero.attune(Waystone.STARFALL_SANCTUM))
      events += GameEvent.WaystoneAttuned(Waystone.STARFALL_SANCTUM)
    }
    return true
  }

  fun acceptFragments(): Boolean {
    val next = hero.act4.acceptFragments()
    if (next == hero.act4) return false
    setHero(hero.copy(act4 = next))
    events += GameEvent.Toast("${Act4State.FRAGMENTS_NUMERAL}: ${Act4State.FRAGMENTS_TITLE}. Defeat Star-Seer Aelira on her dais.")
    return true
  }

  fun turnInFragments(): Item? {
    if (hero.act4.fragments != QuestStage.READY_TO_TURN_IN) return null
    val reward = payQuest(
      hero.copy(act4 = hero.act4.turnInFragments()), Act4State.FRAGMENTS_GOLD, Act4State.FRAGMENTS_SHARDS, Act4State.FRAGMENTS_XP, Act4State.FRAGMENTS_ITEM_LEVEL,
    )
    events += GameEvent.Banner("${Act4State.FRAGMENTS_NUMERAL} complete!", "Beyond Aelira's dais the Star-Road kindles: the way deeper into ${Act4State.ACT_NUMERAL}")
    return reward
  }

  /** Seconds to each Pulsing Astral Well's next gathering, one after another so that no two neighbours burst together. */
  private val wellTimers = FloatArray(StarfallSanctum.WELLS.size) { it * 1.7f % StarfallSanctum.WELL_PERIOD }

  private fun updateWells(dt: Float) {
    if (zone != Zone.STARFALL_SANCTUM) return
    StarfallSanctum.WELLS.forEachIndexed { i, w ->
      wellTimers[i] -= dt
      if (wellTimers[i] > 0f) return@forEachIndexed
      wellTimers[i] += StarfallSanctum.WELL_PERIOD
      val at = world.starfall(w)
      if (heroDead || at.dist(pos) > StarfallSanctum.WELL_EARSHOT) return@forEachIndexed
      val level = zone.levels.first
      hazards += Hazard(
        HazardKind.ASTRAL_WELL, at, StarfallSanctum.WELL_RADIUS, StarfallSanctum.WELL_FUSE + BLOOM_AFTER, CombatEngine.referenceHeroHp(level) * CombatEngine.ASTRAL_WELL_SHARE, level,
      )
    }
  }

  /** Aelira's second phase ([AeliraFight]). Off her dais there is no fight, and she is whole again. */
  private fun updateAelira() {
    val a = aelira
    if (!a.alive) return
    if (heroDead || zone != Zone.STARFALL_SANCTUM || !world.onDais(pos)) {
      if (a.awake || a.state != AiState.IDLE || a.hp < a.maxHp) {
        a.reset()
        hazards.forEach { if (it.kind == HazardKind.STARFALL) it.timeLeft = 0f }
      }
      return
    }
    if (a.awake && a.hp <= a.maxHp * AeliraFight.PHASE_TWO && a.phaseSeen < 2) {
      a.phaseSeen = 2
      a.beat = 0
      events += GameEvent.Toast("Aelira awakens! When the Astral Nova opens round her, stand close or stand far. The stars fall faster now.")
      float("Astral Awakening!", a.pos + Vec2(0f, -3f), FloatKind.INFO, 1.6f)
      effects += Fx(FxKind.SHADOW_SLAM, a.pos, 0f, 3f, 0.6f)
    }
  }

  /** Aelira, free to act: her next attack, or a few paces of rest in which she closes in or sidles round. */
  private fun readTheStars(e: Enemy, dt: Float, speed: Float, toHero: Vec2, dist: Float): Boolean {
    if (!e.vision && !world.onDais(pos)) return true // updateAelira sends her home
    e.awake = true
    if (e.attackTimer <= 0f) {
      startWindup(e, AeliraFight.next(e.beat++, e.phaseSeen >= 2, dist))
      return true
    }
    closeBlow(e, dist)
    val ahead = toHero.normalized()
    if (dist > AeliraFight.STAND) { e.pos += ahead * (speed * dt); return true }
    val side = Vec2(-ahead.y, ahead.x) * e.flankSide
    if (!world.walkableFor(e, e.pos + side * 0.3f)) e.flankSide = -e.flankSide
    e.pos += side * (speed * 0.4f * dt)
    return true
  }

  private fun restAelira(e: Enemy) { e.attackTimer = AeliraFight.BREATHER * (if (e.phaseSeen >= 2) AeliraFight.HASTE else 1f) * e.cooldownMultiplier }

  // ---- Session 70: the Astral Causeway ----

  /** The Causeway's garrison, and Lord Malakor (Quest XIV's quarry). */
  fun roadGarrison(): List<Enemy> = enemies.subList(starRoadStart, starRoadStart + AstralCauseway.CAMPS.size + 1)
  val malakor: Enemy get() = enemies[starRoadStart + AstralCauseway.CAMPS.size]

  /** Through the Star-Road arch, once Quest XIII is handed in. The waystone in the Starlight Sanctuary answers at once. */
  fun enterStarRoad(): Boolean {
    if (!hero.act4.sanctumCleared) {
      events += GameEvent.Toast(Act4State.ROAD_DARK)
      return false
    }
    val first = !hero.act4.causeway
    teleport(world.starRoadArrival, SoundCue.WAYSTONE)
    if (first) {
      setHero(hero.copy(act4 = hero.act4.walkRoad()))
      events += GameEvent.Banner("The Astral Causeway", "A road of star-stone over the abyss, and something keeping it")
    }
    if (Waystone.ASTRAL_CAUSEWAY !in hero.waystones) {
      setHero(hero.attune(Waystone.ASTRAL_CAUSEWAY))
      events += GameEvent.WaystoneAttuned(Waystone.ASTRAL_CAUSEWAY)
    }
    return true
  }

  /** The arch back: it sets the hero down by Lyra's fire, not under Aelira's glaive. */
  private fun leaveStarRoad() {
    teleport(world.starfallArrival, SoundCue.WAYSTONE)
    events += GameEvent.Toast("The Star-Road folds up behind you, and you step out by Lyra's fire.")
  }

  /** A lit arch needs no button: a hero who walks into it is through. Aelira, back on her dais before it, doesn't bar it. */
  private fun walkStarRoad() {
    if (!zone.isAstral || !walking || heroDead || helpless) return
    val arch = world.npcs.firstOrNull { (it.kind == NpcKind.STAR_ROAD && hero.act4.sanctumCleared || it.kind == NpcKind.STAR_ROAD_RETURN || it.kind == NpcKind.STAR_GATE && hero.act4.roadCleared || it.kind == NpcKind.STAR_GATE_RETURN) && it.pos.dist(pos) < it.kind.radius + HERO_RADIUS + 0.12f } ?: return
    val way = (arch.pos - pos).normalized()
    val step = Vec2.fromAngle(facing)
    if (way.x * step.x + way.y * step.y < 0.7f) return
    when (arch.kind) {
      NpcKind.STAR_ROAD -> enterStarRoad()
      NpcKind.STAR_GATE -> enterObservatory()
      NpcKind.STAR_GATE_RETURN -> leaveObservatory()
      else -> leaveStarRoad()
    }
  }

  fun acceptWarden(): Boolean {
    val next = hero.act4.acceptWarden()
    if (next == hero.act4) return false
    setHero(hero.copy(act4 = next))
    events += GameEvent.Toast("${Act4State.WARDEN_NUMERAL}: ${Act4State.WARDEN_TITLE}. Walk through the Star-Road arch behind Aelira's dais.")
    return true
  }

  fun turnInWarden(): Item? {
    if (hero.act4.warden != QuestStage.READY_TO_TURN_IN) return null
    val reward = payQuest(hero.copy(act4 = hero.act4.turnInWarden()), Act4State.WARDEN_GOLD, Act4State.WARDEN_SHARDS, Act4State.WARDEN_XP, Act4State.WARDEN_ITEM_LEVEL)
    events += GameEvent.Banner("${Act4State.WARDEN_NUMERAL} complete!", "Behind Malakor's altar the Star-Gate opens, towards the end of ${Act4State.ACT_NUMERAL}")
    return reward
  }

  /** Seconds to each Pulsing Void Fissure's next opening: they open one after another along the road. */
  private val fissureTimers = FloatArray(AstralCauseway.FISSURES.size) { it * AstralCauseway.FISSURE_ROLL % AstralCauseway.FISSURE_PERIOD }

  private fun updateFissures(dt: Float) {
    if (zone != Zone.ASTRAL_CAUSEWAY) return
    AstralCauseway.FISSURES.forEachIndexed { i, f ->
      fissureTimers[i] -= dt
      if (fissureTimers[i] > 0f) return@forEachIndexed
      fissureTimers[i] += AstralCauseway.FISSURE_PERIOD
      val at = world.starRoad(f.at)
      if (heroDead || at.dist(pos) > AstralCauseway.FISSURE_EARSHOT) return@forEachIndexed
      val level = zone.levels.first
      hazards += Hazard(
        HazardKind.VOID_FISSURE, at, f.half, AstralCauseway.FISSURE_FUSE + BLOOM_AFTER, CombatEngine.referenceHeroHp(level) * CombatEngine.VOID_FISSURE_SHARE, level, f.angle,
      )
    }
  }

  /** Malakor's second phase ([MalakorFight]). Off his altar there is no fight, and he is whole again. */
  private fun updateMalakor() {
    val m = malakor
    if (!m.alive) return
    if (heroDead || zone != Zone.ASTRAL_CAUSEWAY || !world.onAltar(pos)) {
      if (m.awake || m.state != AiState.IDLE || m.hp < m.maxHp) {
        m.reset()
        closeRifts()
      }
      return
    }
    if (m.awake && m.hp <= m.maxHp * MalakorFight.PHASE_TWO && m.phaseSeen < 2) {
      m.phaseSeen = 2
      m.beat = 0
      events += GameEvent.Toast("Malakor shatters! Void Lightning seeks whoever stands still, and his cleaves come faster.")
      float("Void-Shattered Awakening!", m.pos + Vec2(0f, -3f), FloatKind.INFO, 1.6f)
      effects += Fx(FxKind.SHADOW_SLAM, m.pos, 0f, 3.4f, 0.6f)
    }
  }

  private fun closeRifts() = hazards.forEach { if (it.kind == HazardKind.VOID_RIFT || it.kind == HazardKind.VOID_BOLT) it.timeLeft = 0f }

  /** Malakor, free to act: his next attack, or he closes in, and sidles round once he is near. */
  private fun keepTheRoad(e: Enemy, dt: Float, speed: Float, toHero: Vec2, dist: Float): Boolean {
    if (!e.vision && !world.onAltar(pos)) return true // updateMalakor sends him home
    e.awake = true
    if (e.attackTimer <= 0f) {
      val kind = MalakorFight.next(e.beat, e.phaseSeen >= 2, dist, hazards.any { it.kind == HazardKind.VOID_RIFT })
      if (kind != null || e.slamTimer >= MalakorFight.STRIDE) { e.beat++; e.slamTimer = 0f }
      if (kind != null) { startWindup(e, kind); return true }
      e.slamTimer += dt
    }
    closeBlow(e, dist)
    val ahead = toHero.normalized()
    if (dist > MalakorFight.STAND) { e.pos += ahead * (speed * dt); return true }
    val side = Vec2(-ahead.y, ahead.x) * e.flankSide
    if (!world.walkableFor(e, e.pos + side * 0.3f)) e.flankSide = -e.flankSide
    e.pos += side * (speed * 0.35f * dt)
    return true
  }

  // ---- Session 71: the Star-Crown Observatory ----

  /** The Observatory's garrison, and Celestial Sovereign Aurelion (Quest XV's quarry). */
  fun observatoryGarrison(): List<Enemy> = enemies.subList(observatoryStart, observatoryStart + StarCrownObservatory.CAMPS.size + 1)
  val aurelion: Enemy get() = enemies[observatoryStart + StarCrownObservatory.CAMPS.size]
  private val astralPool: List<Enemy> get() = enemies.subList(astralMinionStart, astralMinionStart + AurelionFight.MINIONS)
  fun liveAstralMinions(): List<Enemy> = astralPool.filter { it.alive }
  /** The Astral Tempest while one gathers or rages, or null. */
  var tempest: Tempest? = null
    private set
  private var tempestTick = 0f

  /** Through the Star-Gate, once Quest XIV is handed in. The waystone on the Firmament Porch answers at once. */
  fun enterObservatory(): Boolean {
    if (!hero.act4.roadCleared) {
      events += GameEvent.Toast(Act4State.GATE_DARK)
      return false
    }
    val first = !hero.act4.observatory
    teleport(world.observatoryArrival, SoundCue.WAYSTONE)
    if (first) {
      setHero(hero.copy(act4 = hero.act4.passGate()))
      events += GameEvent.Banner("The Star-Crown Observatory", "Marble adrift among the stars, and the one who hung them")
    }
    if (Waystone.STAR_CROWN !in hero.waystones) {
      setHero(hero.attune(Waystone.STAR_CROWN))
      events += GameEvent.WaystoneAttuned(Waystone.STAR_CROWN)
    }
    return true
  }

  /** The gate back: to the Starlight Sanctuary, not under Malakor's blade. */
  private fun leaveObservatory() {
    teleport(world.starRoadArrival, SoundCue.WAYSTONE)
    events += GameEvent.Toast("The Star-Gate turns you about, and you step out in the Starlight Sanctuary.")
  }

  fun acceptHeavens(): Boolean {
    val next = hero.act4.acceptCrown()
    if (next == hero.act4) return false
    setHero(hero.copy(act4 = next))
    events += GameEvent.Toast("${Act4State.CROWN_NUMERAL}: ${Act4State.CROWN_TITLE}. Pass the Star-Gate behind Malakor's altar.")
    return true
  }

  /** Quest XV's rewards: a piece at iLvl 50, and Aurelion's Astral Crown. Null until he has fallen. */
  fun turnInHeavens(): List<Item>? {
    if (hero.act4.crown != QuestStage.READY_TO_TURN_IN) return null
    val reward = payQuest(hero.copy(act4 = hero.act4.turnInCrown()), Act4State.CROWN_GOLD, Act4State.CROWN_SHARDS, Act4State.CROWN_XP, Act4State.CROWN_ITEM_LEVEL)
    val crown = loot.unique(ChaseUnique.ASTRAL_CROWN, Act4State.CROWN_ITEM_LEVEL)
    setHero(hero.addToBag(crown) ?: hero.also { dropItem(crown, pos + Vec2(0.6f, 0.4f)) })
    events += GameEvent.Banner("${Act4State.ACT_NUMERAL} complete!", "The fallen star is answered for, and the heavens are nobody's again")
    return listOf(reward, crown)
  }

  /** The Astral Minions, his second phase and the Astral Tempest ([AurelionFight]). Away from his Throne there is no fight, and he is whole again. */
  private fun updateAurelion(dt: Float) {
    val a = aurelion
    if (!a.alive) return
    if (heroDead || zone != Zone.STAR_CROWN_OBSERVATORY || !world.atStarCrown(pos)) {
      if (a.awake || a.state != AiState.IDLE || a.hp < a.maxHp || tempest != null) {
        a.reset()
        clearHeavens()
      }
      return
    }
    if (!a.awake) return
    if (a.phaseSeen < 2) {
      if (a.hp <= a.maxHp * AurelionFight.PHASE_TWO) {
        a.phaseSeen = 2
        a.beat = 0
        events += GameEvent.Toast("Aurelion puts on the stars! When the whole hall darkens, stop fighting and get under the golden dome.")
        float("Star-Forged Ascension!", a.pos + Vec2(0f, -3f), FloatKind.INFO, 1.6f)
        effects += Fx(FxKind.JUDGEMENT, a.pos, 0f, 3.4f, 0.7f)
      } else {
        a.summonTimer -= dt
        if (a.summonTimer <= -AurelionFight.MINION_FIRST) {
          a.summonTimer = AurelionFight.MINION_EVERY - AurelionFight.MINION_FIRST
          callAstralMinions(a)
        }
      }
    }
    val due = AurelionFight.TEMPESTS.filter { a.hp <= a.maxHp * it / 100f + 0.5f && it !in a.thresholdsCrossed }
    if (tempest == null && due.isNotEmpty()) {
      a.thresholdsCrossed += due
      beginTempest(a)
    }
    tempest?.let { rage(a, it, dt) }
  }

  private fun callAstralMinions(a: Enemy) {
    val away = (pos - a.pos).angle
    astralPool.filter { !it.alive }.take(AurelionFight.MINIONS_CALLED).forEachIndexed { i, m ->
      m.home = world.resolve(world.travel(a.pos, Vec2.fromAngle(away + (if (i % 2 == 0) 1.7f else -1.7f)), 3.6f, m.type.radius), m.type.radius)
      m.reset()
      m.state = AiState.CHASE
      effects += Fx(FxKind.BLINK, m.pos, 0f, 1.3f, 0.6f)
    }
    cue(SoundCue.SPELL)
    float("Astral Minions! Each one fills a Flask.", a.pos + Vec2(0f, -3.6f), FloatKind.INFO, 1.8f)
  }

  /** He leaves off whatever he was at, and goes to his Throne to weave. */
  private fun beginTempest(a: Enemy) {
    hazards.forEach { if (it.kind == HazardKind.STAR_BEAM) it.timeLeft = 0f }
    effects += Fx(FxKind.BLINK, a.pos, 0f, 1.6f, 0.5f)
    a.pos = a.home
    a.pendingAttack = null
    a.state = AiState.CHASE
    a.storming = true
    effects += Fx(FxKind.JUDGEMENT, a.pos, 0f, 3f, 0.7f)
    tempest = Tempest.raise(pos, world.starCrownFloor, observatoryRandom)
    tempestTick = 0f
    cue(SoundCue.TRAP_CLANK)
    events += GameEvent.Banner("Astral Tempest", "Stop fighting. Get under the golden dome, and stay under it")
  }

  /** One frame of the storm: the dome drifts, the fists fall, and whoever is outside it burns, however well armoured. */
  private fun rage(a: Enemy, t: Tempest, dt: Float) {
    if (t.step(dt)) {
      cue(SoundCue.SPELL)
      hazards += Hazard(HazardKind.HEAVEN_FIST, pos, Tempest.FIST_RADIUS, Tempest.FIST_FUSE + BLOOM_AFTER, CombatEngine.referenceHeroHp(a.level) * CombatEngine.HEAVEN_FIST_SHARE * a.might, a.level)
    }
    if (t.over) {
      tempest = null
      a.storming = false
      a.attackTimer = AurelionFight.BREATHER
      a.beat = 0
      events += GameEvent.Toast("The Tempest breaks, and his ward with it. Now!")
      return
    }
    if (!t.raging || heroDead) return
    tempestTick -= dt
    if (tempestTick > 0f) return
    tempestTick = TEMPEST_TICK
    if (t.shelters(pos)) return
    val burn = stats.maxHp * Tempest.BURN * TEMPEST_TICK
    combatLog?.blow(Blow(Origin.TEMPEST, null, BlowEnd.LANDED, burn, minOf(burn, hp)))
    hp -= burn
    sinceHurt = 0f
    sinceCombat = 0f
    hurtFlash = SpriteAnimation.FLASH_TIME
    float("-${burn.roundToInt()}", pos + Vec2(0f, -0.5f), FloatKind.HURT)
    if (hp <= 0f) heroFalls()
  }

  private fun clearHeavens() {
    tempest = null
    aurelion.storming = false
    dismissMinions(EnemyType.ASTRAL_MINION)
    hazards.forEach { if (it.kind == HazardKind.STAR_BEAM || it.kind == HazardKind.HEAVEN_FIST) it.timeLeft = 0f }
  }

  /** Aurelion, free to act: his next attack, or he closes in and sidles round. While his beam crosses the floor, or he weaves the storm, he stands. */
  private fun holdTheHeavens(e: Enemy, dt: Float, speed: Float, toHero: Vec2, dist: Float): Boolean {
    if (!e.vision && !world.atStarCrown(pos)) return true // updateAurelion sends him home
    e.awake = true
    if (e.storming || hazards.any { it.kind == HazardKind.STAR_BEAM && it.age < it.fuse }) return true
    if (e.attackTimer <= 0f) {
      startWindup(e, AurelionFight.next(e.beat++, e.phaseSeen >= 2))
      return true
    }
    closeBlow(e, dist)
    val ahead = toHero.normalized()
    if (dist > AurelionFight.STAND) { e.pos += ahead * (speed * dt); return true }
    val side = Vec2(-ahead.y, ahead.x) * e.flankSide
    if (!world.walkableFor(e, e.pos + side * 0.3f)) e.flankSide = -e.flankSide
    e.pos += side * (speed * 0.35f * dt)
    return true
  }

  private fun restAurelion(e: Enemy) { e.attackTimer = AurelionFight.breather(e.phaseSeen >= 2) * e.cooldownMultiplier }

  /** Session 71: one of the late bosses, between two great attacks, strikes whoever stands at arm's length ([CloseBlow]). */
  private fun closeBlow(e: Enemy, dist: Float) {
    if (e.closeTimer > 0f || heroDead || dist > CloseBlow.REACH || !world.lineOfSight(e.pos, pos)) return
    e.closeTimer = CloseBlow.EVERY * e.cooldownMultiplier
    effects += Fx(FxKind.CLEAVE, e.pos, (pos - e.pos).angle, dist.coerceIn(1.6f, CloseBlow.REACH), 0.22f)
    cue(SoundCue.SWING)
    threatened(Origin.CLOSE_BLOW) { hurtHero(e.damage, e) }
  }

  private fun restMalakor(e: Enemy) { e.attackTimer = MalakorFight.breather(e.phaseSeen >= 2) * e.cooldownMultiplier; e.slamTimer = 0f }

  /**
   * Session 69: a cornered Stargazer is gone, and back a moment later at the far end of a clear, straight line from where it stood: as far from the hero as there
   * is one, in sight of its old spot and walkable from it (Session 37's rule). False, and nothing happens, with no such line.
   */
  internal fun blinkAway(e: Enemy): Boolean {
    val away = (e.pos - pos).angle
    val spot = (0 until 12).map { k -> away + (k + 1) / 2 * (if (k % 2 == 0) 1 else -1) * PI.toFloat() / 6f }
      .map { world.travel(e.pos, Vec2.fromAngle(it), Enemy.BLINK_LENGTH, e.type.radius) }
      .filter { it.dist(e.pos) > 2.5f && it.dist(pos) > Enemy.CORNERED + 1f && world.areaAt(it) == world.areaAt(e.pos) && !world.inSanctuary(it) && world.lineOfSight(e.pos, it) && world.walkable(e.pos, it) }
      .maxByOrNull { it.dist(pos) } ?: return false
    effects += Fx(FxKind.SHADOW_STEP, e.pos, 0f, 1.2f, 0.5f)
    e.veilTarget = spot
    e.veilTimer = BLINK_VEIL
    e.pendingAttack = null
    return true
  }

  fun turnInThrone(): Item? {
    if (hero.act2.throne != QuestStage.READY_TO_TURN_IN) return null
    return payAct2(hero.act2.turnInThrone(), Act2State.THRONE_GOLD, Act2State.THRONE_SHARDS, Act2State.THRONE_XP, Act2State.THRONE_ITEM_LEVEL)
  }

  /** Quest VII: turns Sluice-Valve [i] once its Salamanders are down. It stills its own catwalk; the third drains the canal. */
  fun turnValve(i: Int): Boolean {
    if (i !in 0 until Act2State.VALVES || heroDead) return false
    val at = world.mycelium(Deepdelve.VALVES[i])
    if (hero.act2.valveTurned(i)) {
      events += GameEvent.Toast("The valve is wide open. The water behind it has gone.")
      return false
    }
    if (enemies.any { it.alive && it.type == EnemyType.CRYSTAL_SALAMANDER && it.home.dist(at) < Deepdelve.VALVE_GUARD }) {
      events += GameEvent.Toast("Crystal Salamanders still guard this Sluice-Valve. Put them down first.")
      return false
    }
    setHero(hero.copy(act2 = hero.act2.turnValve(i)))
    cue(SoundCue.WAYSTONE)
    effects += Fx(FxKind.HEAL, at, 0f, 1.8f, 0.8f)
    if (world.canalDrained) {
      cue(SoundCue.PORTAL)
      events += GameEvent.Banner("The canal drains!", "The sunken bridge to the Petrified Root-Vaults stands clear")
    } else {
      events += GameEvent.Toast("The valve groans open and its catwalk falls still. ${hero.act2.valves} of ${Act2State.VALVES} turned.")
    }
    return true
  }

  val vespera: Enemy get() = enemies.first { it.type == EnemyType.VESPERA }
  fun tendrils(): List<Enemy> = deepResidents().filter { it.type == EnemyType.VOID_TENDRIL }
  /** Vespera can't be harmed, and doesn't stir, while any Void-Root Tendril stands. */
  fun vesperaWarded(): Boolean = tendrils().any { it.alive }
  /** The Cave-Newts Vespera has called that are up now. */
  fun brood(): List<Enemy> = enemies.subList(broodStart, broodStart + Deepdelve.VESPERA_NEWTS).filter { it.alive }

  /** Matriarch Vespera's phase: 1 above [VESPERA_PHASE_2] of her health, 2 down to [VESPERA_PHASE_3], then 3. */
  fun vesperaPhase(v: Enemy = vespera): Int = (v.hp / v.maxHp).let { f -> if (f > VESPERA_PHASE_2) 1 else if (f > VESPERA_PHASE_3) 2 else 3 }

  /**
   * What the hero has done to a boss's ward stays done, through a death, a rest, a region reset and a reload: a severed Tendril (the quest's
   * count is saved) and, Session 51, every Blight-Geode once Krag's quest is won. So a boss fought again is there to be fought at once.
   */
  private fun keepWardsDown() {
    // Session 52: just those the hero cut, when this session saw it (the save only counts them); and their guards don't come back either.
    val cut = if (hero.act2.tendrilsDone) setOf(0, 1, 2) else severed.takeIf { it.size == hero.act2.tendrils } ?: (0 until hero.act2.tendrils).toSet()
    val down = tendrils().filterIndexed { i, _ -> i in cut } + (if (hero.act2.geodesDone) geodes() else emptyList()) +
      (if (hero.act2.tendrilsDone) emptyList() else tendrilGuards().filter { it.guardOf in cut })
    down.forEach { lay(it) }
  }

  /** Down, and not to rise by itself. */
  private fun lay(e: Enemy) {
    e.hp = 0f
    e.state = AiState.DEAD
    e.respawnTimer = Float.POSITIVE_INFINITY
  }

  /**
   * Session 88: the guards posted round every objective already seen to: a stopped Rune-Brake, a turned valve, a broken geode, a lit beacon, a stilled bell, the struck colours.
   * They stay down when the hero wakes from a death, so the way back leads on to what is left. A rest or a region reset brings them back to be hunted again; bosses never count.
   */
  fun clearedGuards(): List<Enemy> {
    val a2 = hero.act2
    val a3 = hero.act3
    fun round(pack: List<Enemy>, spots: List<Vec2>, reach: Float, done: (Int) -> Boolean): List<Enemy> {
      val won = spots.filterIndexed { i, _ -> done(i) }
      return if (won.isEmpty()) emptyList() else pack.filter { e -> !e.type.isBoss && e.type.speed > 0f && won.any { it.dist(e.home) < reach } }
    }
    return round(hallsGarrison() - hrungar, RunesawHalls.BRAKES.map(world::halls), RunesawHalls.BRAKE_GUARD, a2::brakeSet) +
      round(deepResidents().filter { it.type == EnemyType.CRYSTAL_SALAMANDER }, Deepdelve.VALVES.map(world::mycelium), Deepdelve.VALVE_GUARD, a2::valveTurned) +
      round(deepResidents() - krag, Deepdelve.GEODES.map(world::gallery), Deepdelve.GEODE_GUARD) { !geodes()[it].alive } +
      round(garrison() - gateCaptain, SunstoneApproach.BEACONS.map(world::spire), SunstoneApproach.BEACON_GUARD, a3::beaconLit) +
      round(belfryGarrison() - corvus, ClockworkBelfry.BELLS.map(world::belfry), ClockworkBelfry.BELL_GUARD, a3::bellStilled) +
      round(mewsGarrison() - ysolde, listOf(world.mews(GildedMews.STANDARD)), GildedMews.STANDARD_GUARD) { a3.coloursStruck }
  }

  /** A Tendril severed; the last one breaks the ward and wakes her. */
  private fun tendrilSevered(e: Enemy) {
    effects += Fx(FxKind.JUDGEMENT, e.pos, 0f, 1.8f, 0.6f)
    severed += tendrils().indexOfFirst { it.id == e.id }
    val left = tendrils().count { it.alive }
    setHero(hero.copy(act2 = hero.act2.tendrilsSevered(Act2State.TENDRILS - left)))
    if (left > 0) {
      events += GameEvent.Toast("A Void-Root Tendril withers. $left still feed${if (left == 1) "s" else ""} Vespera's ward, and the void surges through the guards!")
      for (g in tendrilGuards()) if (g.alive) effects += Fx(FxKind.SHADOW_STEP, g.pos, 0f, 1.6f, 0.6f)
      return
    }
    cue(SoundCue.SPLINTER)
    vespera.takeIf { it.alive }?.let { effects += Fx(FxKind.BOSS_SLAM, it.pos, 0f, 3f, 0.7f) }
    events += GameEvent.Banner("Vespera's ward is broken!", "The Glow-Queen rises from the Hollow Throne")
  }

  /**
   * Session 49: Matriarch Vespera, the Glow-Queen. She sleeps behind her ward until every Tendril is severed, and settles again (whole) if
   * the hero leaves the Hollow Throne.
   *  1. (100–65%) wide venom-lance sweeps, and Cave-Newts called to her side.
   *  2. (65–30%) spore novas, a burst about her and a ring of blooms further out with safe ground between, and fans of crystal shards.
   *  3. (<30%) the ceiling comes down in telegraphed chunks while she lunges in quick chains of [SERPENT_CHAIN].
   */
  private fun updateVespera(dt: Float) {
    val v = vespera
    if (!v.alive || vesperaWarded()) return
    if (zone != Zone.HOLLOW_THRONE) {
      if (v.awake) calmVespera()
      return
    }
    if (!v.awake) {
      if (pos.x < world.throne(Vec2(Deepdelve.THRONE_ARENA.left, 0f)).x || heroDead) return
      v.awake = true
      v.state = AiState.CHASE
      v.specialTimer = 2f
      v.summonTimer = 3f
    }
    if (v.state == AiState.RETURN || v.state == AiState.IDLE) v.state = AiState.CHASE
    val phase = vesperaPhase(v)
    if (phase != v.phaseSeen) {
      v.phaseSeen = phase
      v.circleTimer = 1.5f
      when (phase) {
        2 -> events += GameEvent.Toast("Vespera's crown blazes. Slip between her spore rings, and mind the crystal!")
        3 -> {
          events += GameEvent.Toast("The cavern shakes! Watch for falling stone, and get out of her path!")
          float("Vespera is enraged!", v.pos + Vec2(0f, -3f), FloatKind.INFO, 1.6f)
        }
      }
    }
    if (v.stunTimer > 0f) return
    if (phase == 1) {
      v.summonTimer -= dt
      if (v.summonTimer <= 0f) {
        v.summonTimer = BROOD_INTERVAL
        callBrood(v)
      }
    }
    if (phase == 3) {
      v.circleTimer -= dt
      if (v.circleTimer <= 0f) {
        v.circleTimer = ROCKFALL_INTERVAL
        shakeCeiling(v)
      }
    }
    v.specialTimer -= dt
    if (v.state != AiState.CHASE || v.specialTimer > 0f) return
    val dist = v.pos.dist(pos)
    val kind = when (phase) {
      1 -> if (dist < Enemy.LANCE_SWEEP_RADIUS) AttackKind.VENOM_LANCE else return
      2 -> { v.specialToggle = !v.specialToggle; if (v.specialToggle) AttackKind.SPORE_NOVA else AttackKind.SHARD_BARRAGE }
      else -> { v.chain = SERPENT_CHAIN - 1; AttackKind.SERPENT_LUNGE }
    }
    v.specialTimer = when (phase) { 1 -> 3.6f; 2 -> 3.2f; else -> 4.4f }
    startWindup(v, kind)
  }

  /** The hero has gone: Vespera settles on her throne, whole again, and her newts with her. */
  private fun calmVespera() {
    vespera.reset()
    dismissMinions(EnemyType.CAVE_NEWT)
  }

  /** Phase 1: two Cave-Newts to her side, never more than [Deepdelve.VESPERA_NEWTS] (internal for tests). */
  internal fun callBrood(v: Enemy): Int {
    val free = enemies.subList(broodStart, broodStart + Deepdelve.VESPERA_NEWTS).filter { !it.alive }.take(BROOD_SIZE)
    free.forEachIndexed { i, n ->
      n.home = world.resolve(v.pos + Vec2.fromAngle((pos - v.pos).angle + (if (i == 0) 1.6f else -1.6f), 2.6f), n.type.radius)
      n.reset()
      n.levelBonus = v.level - n.type.level
      n.hp = n.maxHp
      n.state = AiState.CHASE
      effects += Fx(FxKind.SHADOW_STEP, n.pos, 0f, 1.2f, 0.6f)
    }
    if (free.isNotEmpty()) float("To your Queen!", v.pos + Vec2(0f, -3f), FloatKind.INFO, 1.4f)
    return free.size
  }

  /** Phase 3: [ROCKS] chunks of ceiling, the first over the hero, the rest about them (internal for tests). */
  internal fun shakeCeiling(v: Enemy): List<Hazard> {
    val spots = mutableListOf(pos)
    var tries = 0
    while (spots.size < ROCKS && tries++ < 40) {
      val p = pos + Vec2.fromAngle(finaleRandom.nextFloat() * 2f * PI.toFloat(), 2.6f + finaleRandom.nextFloat() * 5f)
      if (!world.isSolidAt(p) && world.zoneAt(p) == Zone.HOLLOW_THRONE && spots.none { it.dist(p) < ROCK_RADIUS * 1.6f }) spots += p
    }
    float("The cavern trembles!", v.pos + Vec2(0f, -3f), FloatKind.INFO, 1.2f)
    val dmg = CombatEngine.referenceHeroHp(v.level) * ROCK_SHARE * v.might
    return spots.map { Hazard(HazardKind.ROCKFALL, it, ROCK_RADIUS, ROCK_FUSE + BLOOM_AFTER, dmg, v.level) }.also { hazards += it }
  }

  /** The Lantern Flare: Pip's lantern flashes gold, throwing back and stunning everything near him. Once a run. */
  private fun lanternFlare(e: Escort) {
    e.flareUsed = true
    e.flareAt = time
    for (m in enemies) {
      if (!m.alive || m.veiled || m.pos.dist(e.pos) > Deepdelve.FLARE_RADIUS + m.type.radius || world.zoneAt(m.pos) != Zone.FUNGAL_WILDS) continue
      val away = (m.pos - e.pos).normalized().let { if (it == Vec2.ZERO) Vec2(1f, 0f) else it }
      if (m.type.speed > 0f) m.pos = world.travel(m.pos, away, Deepdelve.FLARE_KNOCKBACK, m.type.radius)
      stun(m, Deepdelve.FLARE_STUN)
      m.dazzled = true
    }
    cue(SoundCue.SHRINE)
    float("Lantern Flare!", e.pos + Vec2(0f, -1.6f), FloatKind.CALLOUT, 1.4f)
    events += GameEvent.Toast("Pip's lantern flares gold and hurls them back! It won't do that twice.")
  }

  /** Quest V's run starts over: every ambush ahead of Pip again. */
  private fun resetEscortRun() {
    if (hero.act2.ambushes > 0) hero.act2.escortFailed().let { if (it != hero.act2) setHero(hero.copy(act2 = it)) }
  }

  fun enterGalleries(): Boolean {
    if (!hero.act2.galleriesOpen) {
      events += GameEvent.Toast("Rockfall chokes the tunnel to the Crystal Galleries. Pip knows a way, once his Watchpost burns again.")
      return false
    }
    teleport(world.galleryArrival)
    return true
  }

  /** Pip's dialog actions. */
  fun acceptLantern(): Boolean {
    val next = hero.act2.acceptLantern()
    if (next == hero.act2) return false
    setHero(hero.copy(act2 = next))
    events += GameEvent.Toast("Quest V: ${Act2State.LANTERN_TITLE}. Pip waits at the mouth of the Fungal Wilds: keep inside his lantern's light.")
    return true
  }

  fun acceptGalleries(): Boolean {
    val next = hero.act2.acceptGalleries()
    if (next == hero.act2) return false
    setHero(hero.copy(act2 = next))
    events += GameEvent.Toast("Quest VI: ${Act2State.GALLERIES_TITLE}. Shatter the three Blight-Geodes, then put Krag down.")
    return true
  }

  fun turnInLantern(): Item? {
    if (hero.act2.lantern != QuestStage.READY_TO_TURN_IN) return null
    return payAct2(hero.act2.turnInLantern(), Act2State.LANTERN_GOLD, Act2State.LANTERN_SHARDS, Act2State.LANTERN_XP, Act2State.LANTERN_ITEM_LEVEL)
  }

  fun turnInGalleries(): Item? {
    if (hero.act2.galleries != QuestStage.READY_TO_TURN_IN) return null
    return payAct2(hero.act2.turnInGalleries(), Act2State.GALLERIES_GOLD, Act2State.GALLERIES_SHARDS, Act2State.GALLERIES_XP, Act2State.GALLERIES_ITEM_LEVEL)
  }

  private fun payAct2(state: Act2State, gold: Int, shards: Int, xp: Int, itemLevel: Int): Item = payQuest(hero.copy(act2 = state), gold, shards, xp, itemLevel)

  /** [done] is the hero with the quest handed in: its gold, shards, XP and a Rare (or better) at [itemLevel] on top. */
  private fun payQuest(done: HeroState, gold: Int, shards: Int, xp: Int, itemLevel: Int): Item {
    val reward = loot.roll(itemLevel = itemLevel.coerceAtMost(hero.itemCeiling), minRarity = Rarity.RARE, magicFind = 30)
    var next = done.copy(gold = hero.gold + gold, forgeShards = hero.forgeShards + shards)
    next = next.addToBag(reward) ?: next.also { dropItem(reward, pos) }
    setHero(next)
    gainXp(xp)
    effects += Fx(FxKind.HEAL, pos, 0f, 1.5f, 0.8f)
    return reward
  }

  /** Session 45: Quest V's escort, the gloom, the Act II creatures' tricks and Krag's ward. Runs every frame. */
  private fun updateDeep(dt: Float) {
    updateFarewell(dt)
    if (!zone.isDeep && escort == null) return
    if (zone == Zone.FUNGAL_WILDS && hero.act2.lantern == QuestStage.ACTIVE) {
      if (escort == null) {
        // Session 49: one unbroken run, always from the head of the trail.
        resetEscortRun()
        escort = Escort(world.pipRoad[0], 0)
        gloomTimer = 0f
      }
      updateEscort(dt, escort!!)
    } else if (escort != null) {
      escort = null
      resetEscortRun()
      escortAmbushers().forEach { if (it.alive) dormant(it) }
    }
    updateThrone(dt)
    updateVespera(dt)
    updateKrag(dt)
    if (!inGloom) {
      gloomTimer = 0f
      gloomTick = 0f
    } else {
      gloomTimer += dt
      if (gloomTimer > Deepdelve.GLOOM_GRACE) {
        gloomTick -= dt
        if (gloomTick <= 0f) {
          gloomTick = GLOOM_TICK
          threatened("GLOOM") { hurtHero(Deepdelve.GLOOM_SHARE * CombatEngine.referenceHeroHp(Deepdelve.GLOOM_LEVEL) * GLOOM_TICK, null, Deepdelve.GLOOM_LEVEL) }
          if (gloomTimer - Deepdelve.GLOOM_GRACE < GLOOM_TICK * 1.5f) float("The gloom smothers!", pos + Vec2(0f, -1.6f), FloatKind.INFO, 1.2f)
        }
      }
    }
  }

  private fun updateEscort(dt: Float, e: Escort) {
    val road = world.pipRoad
    if (e.ambush >= 0) {
      e.walking = false
      // Anything that reaches Pip mauls him.
      for (m in enemies) if (m.alive && !m.veiled && m.damage > 0f && m.pos.dist(e.pos) < Deepdelve.MAUL_REACH && world.zoneAt(m.pos) == Zone.FUNGAL_WILDS) {
        e.hp -= m.damage * Deepdelve.MAUL_SHARE * dt
      }
      if (e.hp <= 0f) {
        // Session 49: the run has failed. Pip is back at the head of the trail, whole, and all three ambushes lie ahead again.
        escortAmbushers().forEach { if (it.alive) dormant(it) }
        resetEscortRun()
        escort = Escort(world.pipRoad[0], 0)
        gloomTimer = -GLOOM_RETREAT
        events += GameEvent.Toast("Pip is overwhelmed! He bolts back to the head of the trail. Meet him there to try again.")
        return
      }
      if (!e.flareUsed && e.hp < Deepdelve.PIP_HP * Deepdelve.FLARE_AT) lanternFlare(e)
      if (escortAmbushers().none { it.alive }) {
        val n = e.ambush + 1
        e.ambush = -1
        e.mend = Deepdelve.PIP_HP * Deepdelve.MEND_SHARE
        setHero(hero.copy(act2 = hero.act2.ambushCleared(n)))
        events += GameEvent.Toast("Ambush $n of ${Act2State.AMBUSHES} beaten off. Pip lifts his lantern and walks on.")
      }
      return
    }
    val nextAmbush = hero.act2.ambushes
    if (nextAmbush < Act2State.AMBUSHES && e.waypoint > Deepdelve.AMBUSH_AT[nextAmbush]) {
      springEscortAmbush(e, nextAmbush)
      return
    }
    if (e.waypoint >= road.size) {
      setHero(hero.copy(act2 = hero.act2.escortArrived()))
      escort = null
      cue(SoundCue.SHRINE)
      effects += Fx(FxKind.HEAL, world.watchpost, 0f, 2.2f, 1f)
      openPipPortal(e.pos)
      return
    }
    e.walking = pos.dist(e.pos) < Deepdelve.PIP_FOLLOW
    if (!e.walking) return
    val mended = minOf(e.mend, Deepdelve.PIP_HP * Deepdelve.MEND_SHARE * dt / Deepdelve.MEND_SECONDS)
    e.mend -= mended
    e.hp = (e.hp + mended).coerceAtMost(Deepdelve.PIP_HP)
    val target = road[e.waypoint]
    val d = target - e.pos
    val step = Deepdelve.PIP_SPEED * dt
    if (d.length <= step) {
      e.pos = target
      e.waypoint++
    } else {
      e.pos += d.normalized() * step
      e.facing = d.angle
    }
  }

  /** Session 51: Quest V is done: Pip says his goodbye and opens the way home beside the Watchpost. It is the hero's to use as well. */
  private fun openPipPortal(from: Vec2) {
    pipFarewell = Farewell(from)
    val at = world.wilds(Deepdelve.PIP_PORTAL)
    world.setHeroPortal(at, pos)
    effects += Fx(FxKind.BLINK, at, 0f, 1.4f, 0.5f)
    cue(SoundCue.PORTAL)
    float("We did it! The beacon's lit!", from + Vec2(0f, -1.9f), FloatKind.INFO, 2.4f)
    events += GameEvent.Banner("The Watchpost burns again!", "Pip opens a Town Portal to $portalHub: step through to turn in Quest V")
  }

  private fun updateFarewell(dt: Float) {
    val f = pipFarewell ?: return
    if (zone != Zone.FUNGAL_WILDS) { // the hero went on ahead
      pipFarewell = null
      return
    }
    f.age += dt
    if (!f.walking) return
    val d = world.wilds(Deepdelve.PIP_PORTAL) - f.pos
    val step = Deepdelve.FAREWELL_SPEED * dt
    if (d.length > step) {
      f.pos += d.normalized() * step
    } else {
      pipFarewell = null
      effects += Fx(FxKind.BLINK, world.wilds(Deepdelve.PIP_PORTAL), 0f, 1.2f, 0.5f)
      cue(SoundCue.PORTAL)
    }
  }

  private fun springEscortAmbush(e: Escort, n: Int) {
    e.ambush = n
    e.walking = false
    val wave = Deepdelve.AMBUSH_WAVES[n]
    val pool = escortAmbushers()
    wave.forEachIndexed { i, type ->
      val m = pool[i]
      val a = i * 2f * PI.toFloat() / wave.size + n * 0.7f
      var spot = world.resolve(e.pos + Vec2.fromAngle(a, Deepdelve.AMBUSH_RANGE), type.radius)
      if (world.zoneAt(spot) != Zone.FUNGAL_WILDS || world.isSolidAt(spot)) spot = world.resolve(e.pos + Vec2.fromAngle(a, 2.5f), type.radius)
      m.type = type
      m.home = spot
      m.reset()
      m.state = AiState.CHASE
      effects += Fx(FxKind.DEATH_PUFF, spot, 0f, 1.2f, 0.5f)
    }
    cue(SoundCue.PORTAL)
    events += GameEvent.Banner("Ambush!", "Cave-Newts and Spore-Bats close on Pip's lantern (${n + 1} of ${Act2State.AMBUSHES})")
  }

  /** Spring the next ambush now (tests). */
  internal fun forceEscortWaypoint(i: Int) { escort?.let { it.waypoint = i; it.pos = world.pipRoad[minOf(i, world.pipRoad.lastIndex)] } }

  /** Session 45: a Spore-Wing Bat's swoop, a Cave-Newt's flank and (Session 51) Krag's hunt. Returns true when it moved the creature itself. */
  private fun deepChase(e: Enemy, dt: Float, speed: Float, toHero: Vec2, dist: Float): Boolean {
    if (e.type.isBoss && e.type.zone == Zone.STAR_VISION) return guardRealm(e, dt, speed, toHero, dist)
    when (RealmKin.of(e.type)) { // Session 99: a realm's creatures have their kin's habits
      EnemyType.SUN_FALCONER, EnemyType.FALCON_MARSHAL -> return duel(e, dt, speed, toHero, dist)
      EnemyType.BELFRY_MASTER -> return weave(e, dt, speed, toHero, dist)
      EnemyType.ARCHON_SOLARIUS -> return holdCourt(e, dt, speed, toHero, dist)
      EnemyType.BELL_WARDEN, EnemyType.GATE_CAPTAIN, EnemyType.LAST_SMELTER -> {
        // Session 60: whenever the hammer is wound and the hero inside its ring, the bell comes first.
        e.slamTimer -= dt
        if (e.slamTimer <= 0f && dist < Enemy.BELL_RADIUS - 0.5f && world.lineOfSight(e.pos, pos)) {
          e.slamTimer = Enemy.BELL_INTERVAL * e.cooldownMultiplier
          startWindup(e, AttackKind.BELL_SHOCKWAVE)
          return true
        }
      }
      EnemyType.HIGHREACH_CROSSBOW -> return stalk(e, dt, speed, toHero, dist, AttackKind.ARBALEST_BOLT)
      EnemyType.STAR_SEER_AELIRA -> return readTheStars(e, dt, speed, toHero, dist)
      EnemyType.LORD_MALAKOR -> return keepTheRoad(e, dt, speed, toHero, dist)
      EnemyType.SOVEREIGN_AURELION -> return holdTheHeavens(e, dt, speed, toHero, dist)
      EnemyType.STARFALL_STARGAZER -> {
        e.diveTimer -= dt
        if (dist < Enemy.CORNERED && e.diveTimer <= 0f && blinkAway(e)) {
          e.diveTimer = Enemy.BLINK_INTERVAL * e.cooldownMultiplier
          return true
        }
        return stalk(e, dt, speed, toHero, dist, AttackKind.ASTRAL_BOLT)
      }
      EnemyType.ASTRAL_GOLEM -> {
        e.slamTimer -= dt
        if (e.slamTimer <= 0f && dist < Enemy.QUAKE_RADIUS - 0.6f && world.lineOfSight(e.pos, pos)) {
          e.slamTimer = Enemy.QUAKE_INTERVAL * e.cooldownMultiplier
          startWindup(e, AttackKind.STAR_QUAKE)
          return true
        }
      }
      EnemyType.BROODGUARD, EnemyType.ROOT_WARDEN -> {
        // Session 52: whenever the shield is ready and the hero before it, the slam comes first.
        e.slamTimer -= dt
        if (e.slamTimer <= 0f && dist < Enemy.SHIELD_SLAM_RADIUS && world.lineOfSight(e.pos, pos)) {
          e.slamTimer = Enemy.SHIELD_SLAM_INTERVAL * e.cooldownMultiplier
          startWindup(e, AttackKind.SHIELD_SLAM)
          return true
        }
      }
      EnemyType.SPORE_STALKER -> return stalk(e, dt, speed, toHero, dist)
      EnemyType.SPORE_BAT -> {
        e.sporeTimer -= dt
        if (e.sporeTimer <= 0f && dist < 7f) {
          e.sporeTimer = SPORE_INTERVAL
          hazards += Hazard(HazardKind.SPORE_PUFF, e.pos, SPORE_RADIUS, SPORE_SECONDS, e.damage * SPORE_DPS_SHARE, e.level)
        }
        if (dist > e.type.attackRange + HERO_RADIUS) {
          // Swoops: an S-curve weave across the line to the hero.
          val side = Vec2(-toHero.y, toHero.x).normalized() * (sin(time * 2.6f + e.id) * 1.4f)
          val dir = (toHero.normalized() + side * 0.6f).normalized()
          e.pos += dir * (speed * dt)
          e.facing = dir.angle
          return true
        }
      }
      EnemyType.CAVE_NEWT, EnemyType.VOID_OWL_KNIGHT -> { // Session 69: the Owl-Knight flanks as they do
        if (e.attackTimer <= 0f && dist in 2.0f..(Enemy.SPEAR_DASH_LENGTH + 0.6f) && e.flankTimer > NEWT_FLANK_SECONDS && world.lineOfSight(e.pos, pos)) {
          e.flankTimer = 0f
          startWindup(e, AttackKind.SPEAR_DASH)
          return true
        }
        if (dist > e.type.attackRange + HERO_RADIUS) {
          // Circle out to the hero's flank, then dash in from the side.
          e.flankTimer += dt
          val side = Vec2(-toHero.y, toHero.x).normalized() * e.flankSide
          val goal = pos + side * NEWT_FLANK - toHero.normalized() * 1.2f
          val d = goal - e.pos
          if (d.length > 0.3f) {
            e.pos += d.normalized() * (speed * dt)
            e.facing = toHero.angle
          }
          return true
        }
      }
      EnemyType.KRAG -> return huntWithKrag(e, dt, speed, dist)
      else -> Unit
    }
    return false
  }

  /**
   * Session 60: a Sun-Crested Falconer: the second cut of a pair a beat after the first, his falcon's dive when it is ready, and a dash in for two cuts
   * from anywhere in reach of one, then a spring back out. True when he has done something of his own; otherwise he runs in and cuts like anyone else.
   */
  private fun duel(e: Enemy, dt: Float, speed: Float, toHero: Vec2, dist: Float): Boolean {
    if (e.secondCut > 0f) {
      e.secondCut -= dt
      if (e.secondCut <= 0f) {
        e.secondCut = 0f
        scimitar(e)
        e.attackTimer = e.type.attackCooldown * e.cooldownMultiplier
        e.springTimer = e.attackTimer
      }
      return true
    }
    // Both cuts made, he springs back out and circles there, one dash away, until he is ready to come in again. With no room to, he stands and cuts.
    if (e.springTimer > 0f) {
      e.springTimer -= dt
      val ahead = toHero.normalized()
      val side = Vec2(-ahead.y, ahead.x) * e.flankSide
      val away = dist < Enemy.SPRING_REACH
      val way = (if (away) ahead * -1f + side * 0.6f else side).normalized()
      if (dist < Enemy.FALCON_DASH_LENGTH && world.walkableFor(e, e.pos + way * 0.3f)) {
        e.pos += way * (speed * (if (away) 1f else 0.5f) * dt)
        return true
      }
      if (dist < Enemy.FALCON_DASH_LENGTH) {
        e.flankSide = -e.flankSide
        e.springTimer = 0f
      }
    }
    e.diveTimer -= dt
    val sight = dist < e.type.aggroRange && world.lineOfSight(e.pos, pos)
    if (sight && e.diveTimer <= 0f) {
      e.diveTimer = Enemy.DIVE_INTERVAL * e.cooldownMultiplier
      startWindup(e, AttackKind.SUN_DIVE)
      return true
    }
    if (sight && e.attackTimer <= 0f && dist in 2.2f..Enemy.FALCON_DASH_LENGTH) {
      startWindup(e, AttackKind.FALCON_DASH)
      return true
    }
    return false
  }

  /** One cut of the Falconer's pair, in front of him. */
  private fun scimitar(e: Enemy) {
    e.sinceAction = 0f
    e.lastAttack = AttackKind.TWIN_SLASH
    effects += Fx(FxKind.CLEAVE, e.pos, e.facing, e.type.attackRange + 0.5f, 0.22f)
    if (CombatEngine.inArc(e.pos, e.facing, pos, e.type.attackRange + 0.4f, 2.4f, HERO_RADIUS)) hurtHero(e.damage * Enemy.TWIN_CUT, e)
  }

  /**
   * Session 52: a Spore-Mire Stalker holds the hero at blowpipe range: it gives ground when crowded, closes when far or out of sight, and
   * sidles round in between, a dart whenever one is loaded.
   */
  private fun stalk(e: Enemy, dt: Float, speed: Float, toHero: Vec2, dist: Float, shot: AttackKind = AttackKind.VENOM_DART): Boolean {
    val sight = world.lineOfSight(e.pos, pos)
    val reach = e.type.attackRange + HERO_RADIUS
    if (sight && dist <= reach && e.attackTimer <= 0f) {
      startWindup(e, shot)
      return true
    }
    val ahead = toHero.normalized()
    val side = Vec2(-ahead.y, ahead.x) * e.flankSide
    val way = when {
      !sight || dist > reach -> ahead
      dist < STALK_NEAR -> ahead * -1f + side * 0.5f
      else -> side
    }.normalized()
    val step = way * (speed * (if (sight && dist in STALK_NEAR..reach) 0.55f else 1f) * dt)
    if (sight && !world.walkableFor(e, e.pos + way * 0.3f)) e.flankSide = -e.flankSide
    e.pos += step
    return true
  }

  /** Can [e] stand at [p] without being pushed (a wall, a prop, or the edge of the island it holds)? */
  private fun World.walkableFor(e: Enemy, p: Vec2): Boolean = resolve(p, e.type.radius).dist(p) < 0.05f && e.post?.let { holdPost(e, it, p).dist(p) < 0.05f } != false

  /** Session 52: the nearest spot to [p] on [post] with [e]'s whole body on the stone. */
  private fun holdPost(e: Enemy, post: Area, p: Vec2): Vec2 {
    val r = e.type.radius
    return Vec2(p.x.coerceIn(post.left + r, post.right - r), p.y.coerceIn(post.top + r, post.bottom - r))
  }

  /** Session 51: where Krag's bulk fits in the Crystal Galleries (their walls and props never move). */
  internal val kragPaths: CavePaths by lazy { CavePaths(world, world.galleryBox, EnemyType.KRAG.radius) }
  /** Session 74: where he fits in the hall of a Vision he keeps. */
  private var visionPaths: CavePaths? = null
  private fun pathsOf(e: Enemy): CavePaths = visionPaths?.takeIf { e.vision } ?: kragPaths
  private fun geodeBlocks(): List<CavePaths.Block> = geodes().filter { it.alive }.map { CavePaths.Block(it.pos, it.type.radius) }

  /** Session 58: Krag's called beetles that are up right now. */
  fun kragBrood(): List<Enemy> = enemies.subList(beetleStart, beetleStart + KragFight.POOL).filter { it.alive }

  /**
   * Session 58: Krag's phases ([KragFight]). Each health threshold calls its beetles once a fight, as soon as he is free to swing (not stunned,
   * mid-slam or mid-charge). The fight is over, and the thresholds stand again, once he has gone home and healed whole.
   */
  private fun updateKrag(dt: Float) {
    val k = krag
    if (!k.alive || heroDead || zone != Zone.CRYSTAL_GALLERIES) return
    if (k.state == AiState.IDLE && k.hp >= k.maxHp) {
      if (k.thresholdsCrossed.isNotEmpty()) {
        k.thresholdsCrossed.clear()
        k.chargeTimer = Float.NaN
        k.waveTimer = 0f
        dismissKragBrood()
      }
      return
    }
    k.waveTimer -= dt
    if (k.state != AiState.CHASE || k.stunTimer > 0f || k.waveTimer > 0f) return
    val (at, count) = KragFight.WAVES.firstOrNull { (at, _) -> k.hp <= k.maxHp * at / 100f && at !in k.thresholdsCrossed } ?: return
    k.thresholdsCrossed += at
    k.waveTimer = KragFight.WAVE_GAP
    callBeetles(k, count)
    when (at) {
      75 -> events += GameEvent.Toast("Krag hammers the floor, and beetles dig out of the hall's walls!")
      50 -> events += GameEvent.Toast("Krag is enraged! When he lowers his head, step aside.")
      else -> events += GameEvent.Toast("Krag is desperate, and calls all that is left of his brood!")
    }
  }

  private fun callBeetles(k: Enemy, count: Int) {
    k.sinceAction = 0f
    k.stepped = false
    k.stepLeft = 0f
    k.attackTimer = maxOf(k.attackTimer, 0.6f)
    effects += Fx(FxKind.RAM_DUST, k.pos, 0f, 2.6f, 0.7f)
    cue(SoundCue.SPLINTER)
    float("Krag calls his brood!", k.pos + Vec2(0f, -3f), FloatKind.INFO, 1.4f)
    val free = enemies.subList(beetleStart, beetleStart + KragFight.POOL).filter { !it.alive }.take(count)
    KragFight.broodSpots(world, k.pos, pos, free.size).zip(free).forEach { (spot, b) ->
      b.home = spot
      b.reset()
      b.levelBonus = k.level - b.type.level
      b.hpShare = KragFight.BROOD_HP
      b.hp = b.maxHp
      b.state = AiState.CHASE
      b.facing = (pos - spot).angle
      b.attackTimer = 1f
      effects += Fx(FxKind.RAM_DUST, spot, 0f, 1.3f, 0.7f)
    }
  }

  /** Krag has fallen, or the fight is over: his beetles go back into the rock. */
  private fun dismissKragBrood() {
    kragBrood().forEach { effects += Fx(FxKind.RAM_DUST, it.pos, 0f, 1.2f, 0.6f) }
    dismissMinions(EnemyType.CRYSTAL_BEETLE)
  }

  private fun standingGeodes(): List<Vec2> = geodes().filter { it.alive }.map { it.pos }

  /**
   * Points Krag's lane at the hero; it ends where the first solid thing would stop him. False, and the lane left as it was, when there is no
   * room to run that way: he never charges the rock at his own nose.
   */
  private fun aimBullCharge(e: Enemy, rocks: List<Vec2>): Boolean {
    val dir = (pos - e.pos).normalized().let { if (it == Vec2.ZERO) Vec2.fromAngle(e.facing) else it }
    val far = KragFight.run(world, e.pos, dir, rocks)
    if (far < KragFight.MIN_RUN) return false
    e.facing = dir.angle
    e.lungeDir = dir
    e.pendingTarget = e.pos + dir * far
    return true
  }

  /** Starts a Geode Bull-Charge if there is room to run. */
  private fun startBullCharge(e: Enemy, rocks: List<Vec2>): Boolean {
    if (!aimBullCharge(e, rocks)) return false
    e.chargeTimer = KragFight.INTERVAL
    e.specialTimer = maxOf(e.specialTimer, KragFight.WINDUP + KragFight.BREATHER)
    e.stepLeft = 0f
    e.pendingAttack = AttackKind.BULL_CHARGE
    e.state = AiState.WINDUP
    e.windupTimer = e.windupTotal()
    float("Krag lowers his head!", e.pos + Vec2(0f, -3f), FloatKind.INFO, 1f)
    return true
  }

  /** The run itself, in short steps: it strikes the hero once, throwing them out of the lane, and a wall ends it in a stagger. */
  private fun runBullCharge(e: Enemy, dt: Float) {
    e.sinceAction = 0f
    e.trailTimer -= dt
    if (e.trailTimer <= 0f) {
      e.trailTimer = 0.07f
      effects += Fx(FxKind.RAM_DUST, e.pos, 0f, 0.9f, 0.5f)
    }
    val rocks = standingGeodes()
    var left = minOf(KragFight.SPEED * dt, e.lungeLeft)
    var crashed = false
    while (left > 1e-3f) {
      val s = minOf(left, KragFight.STEP)
      val next = KragFight.step(world, e.laneFrom, e.pos, e.lungeDir, s, rocks)
      if (next == null) {
        crashed = true
        break
      }
      e.pos = next
      e.lungeLeft -= s
      left -= s
      if (e.lungeHit || heroDead || e.pos.dist(pos) >= e.type.radius + HERO_RADIUS + 0.1f) continue
      e.lungeHit = true
      val off = pos - e.pos
      val side = if (e.lungeDir.x * off.y - e.lungeDir.y * off.x >= 0f) 1f else -1f
      // Like the slam: dodged, it throws nobody; blocked, it still does. Never a Wall Slam on top: he runs at walls all the time.
      if (hurtHero(slam(e, AttackKind.BULL_CHARGE), e) && !heroDead) {
        knockBack(Vec2.fromAngle(e.lungeDir.angle + side * KragFight.THROW_ANGLE), e.level, KragFight.THROW, slams = false)
      }
      if (!e.alive) return // thorns
    }
    if (!crashed && e.lungeLeft > 1e-3f) return
    e.lungeLeft = 0f
    e.pendingAttack = null
    e.state = AiState.CHASE
    if (crashed) {
      stun(e, KragFight.STAGGER)
      e.staggered = true
      e.attackTimer = maxOf(e.attackTimer, 0.3f)
      effects += Fx(FxKind.RAM_DUST, e.pos + e.lungeDir * e.type.radius, 0f, 2.4f, 0.8f)
      cue(SoundCue.SPLINTER)
      float("Staggered!", e.pos + Vec2(0f, -3f), FloatKind.CALLOUT, 1f)
    }
  }

  /**
   * Session 51: Krag's hunt ([KragTactics]). His stride stays heavy, but he never lets up: he works round to where a slam would throw the hero
   * into a wall or a geode, steps in with a short lunge from [KragTactics.STEP_RANGE], and slams the sooner once their back is to the rock.
   * Out of sight behind a corner, he walks round it. Returns true when he has moved or begun a slam (false: his fists are free).
   */
  private fun huntWithKrag(e: Enemy, dt: Float, speed: Float, dist: Float): Boolean {
    e.specialTimer -= dt
    e.lungeStepTimer -= dt
    val sight = world.lineOfSight(e.pos, pos)
    val rocks = standingGeodes()
    // Session 58: from half health down, the Bull-Charge takes turns with the slam.
    val charges = e.hp <= e.maxHp * KragFight.CHARGE_AT
    if (charges) e.chargeTimer = if (e.chargeTimer.isNaN()) KragFight.FIRST else e.chargeTimer - dt
    if (sight && dist < Enemy.GEODE_SLAM_RADIUS && (e.specialTimer <= 0f || e.specialTimer <= KragTactics.SLAM_EAGER && KragTactics.backed(world, e.pos, pos, rocks))) {
      e.specialTimer = GEODE_SLAM_INTERVAL
      e.chargeTimer = maxOf(e.chargeTimer, KragFight.BREATHER)
      e.stepLeft = 0f
      startWindup(e, AttackKind.GEODE_SLAM)
      return true
    }
    if (charges && sight && dist < KragFight.RANGE && e.chargeTimer <= 0f && startBullCharge(e, rocks)) return true
    if (e.stepLeft > 0f) {
      val s = minOf(KragTactics.STEP_SPEED * dt, e.stepLeft)
      e.stepLeft -= s
      e.pos += e.stepDir * s
      if (dist < e.type.radius + HERO_RADIUS + 0.2f) e.stepLeft = 0f
      return true
    }
    if (dist <= e.type.attackRange + HERO_RADIUS && e.attackTimer <= 0f) return false
    val blocks = geodeBlocks()
    var goal = pos
    if (sight && dist < KragTactics.FLANK_RANGE) {
      // Where he wants to stand is worked out a few times a second, not every frame.
      e.flankTimer -= dt
      if (e.flankTimer <= 0f || e.flankSpot == null) {
        e.flankTimer = KRAG_THINK
        e.flankSpot = KragTactics.flank(world, pathsOf(e), e.pos, pos, rocks, blocks)?.let { it - pos }
      }
      val spot = e.flankSpot?.let { pos + it }
      if (spot != null) {
        if (spot.dist(e.pos) < 0.25f) return true // he has the hero where he wants them, and waits on the slam
        goal = KragTactics.arc(e.pos, pos, spot).takeIf { pathsOf(e).fits(it, blocks) } ?: spot
      } else if (dist <= KragTactics.STAND) return true
      if (e.lungeStepTimer <= 0f && dist in KragTactics.STEP_MIN..KragTactics.STEP_RANGE) {
        val way = (goal - e.pos).normalized()
        val far = minOf(KragTactics.STEP_LENGTH, goal.dist(e.pos))
        if (far > 0.6f && pathsOf(e).clear(e.pos, e.pos + way * far, blocks)) {
          e.lungeStepTimer = KragTactics.STEP_INTERVAL
          e.stepDir = way
          e.stepLeft = far
          e.stepped = true
          e.sinceAction = 0f
          return true
        }
      }
    } else {
      e.flankSpot = null
    }
    walkKrag(e, goal, speed * dt, dt, blocks)
    return true
  }

  /** Session 51: one stride of Krag's toward [goal]: straight there when the way is clear, else round the corner by [CavePaths.route]. */
  private fun walkKrag(e: Enemy, goal: Vec2, step: Float, dt: Float, blocks: List<CavePaths.Block>) {
    e.routeTimer -= dt
    if (pathsOf(e).clear(e.pos, goal, blocks)) {
      e.route = emptyList()
      e.routeTimer = 0f
    } else if (e.routeTimer <= 0f) {
      e.routeTimer = KRAG_ROUTE
      e.route = pathsOf(e).route(e.pos, goal, blocks)
    }
    while (e.route.isNotEmpty() && e.route.first().dist(e.pos) < 0.2f) e.route = e.route.drop(1)
    val to = e.route.firstOrNull() ?: goal
    val d = to - e.pos
    if (d.length > 1e-3f) e.pos += d.normalized() * minOf(step, d.length)
  }

  /** Session 45: a Crystal-Shell Beetle (or Krag) struck throws a brief fan of crystal splinters back at the hero. */
  private fun crystalReflect(e: Enemy) {
    if (e.type.art != EnemyType.CRYSTAL_BEETLE || !e.alive || e.shardTimer > 0f || heroDead) return
    e.shardTimer = SHARD_COOLDOWN
    val dir = (pos - e.pos).normalized().let { if (it == Vec2.ZERO) Vec2(1f, 0f) else it }
    for (k in -1..1) {
      val d = Vec2.fromAngle(dir.angle + k * SHARD_SPREAD)
      projectiles += Projectile(
        e.pos + d * (e.type.radius + 0.2f), d * SHARD_SPEED, SHARD_RANGE, 0.2f, e.damage * SHARD_SHARE, fromHero = false, source = e,
        kind = ProjectileKind.CRYSTAL_SHARD,
      )
    }
  }

  /** A Blight-Geode shattered: the quest counts it, and the last one breaks Krag's ward. */
  private fun geodeShattered(e: Enemy) {
    effects += Fx(FxKind.JUDGEMENT, e.pos, 0f, 1.6f, 0.6f)
    setHero(hero.copy(act2 = hero.act2.geodeShattered()))
    val left = geodes().count { it.alive }
    if (left == 0) {
      val k = krag
      if (k.alive) {
        stun(k, KRAG_WARD_STUN) // Session 50: it breaks off a slam he was winding up
        effects += Fx(FxKind.BOSS_SLAM, k.pos, 0f, 2.6f, 0.6f)
      }
      events += GameEvent.Banner("Krag's ward shatters!", "The Geode Colossus can be harmed")
    } else {
      events += GameEvent.Toast("A Blight-Geode shatters. $left still pour their blight into Krag's ward.")
    }
  }

  /**
   * Session 13: the Abbey Causeway's postern into the Sunken Abbey: open once the crypts are (the Briar quest's
   * work done) and Gatekeeper Vesper is not standing in it (slain now, or the bridge quest already won).
   */
  fun enterPostern(): Boolean {
    val vesper = enemies.first { it.type == EnemyType.GATEKEEPER_VESPER }
    val cleared = !vesper.alive || hero.causewayQuest.stage == QuestStage.READY_TO_TURN_IN || hero.causewayQuest.stage == QuestStage.COMPLETE
    when {
      !hero.cryptUnlocked -> events += GameEvent.Toast("The postern's thorn-seal holds. Finish Elder Aldous's work in the Briar Hollow first.")
      !cleared -> events += GameEvent.Toast("Gatekeeper Vesper bars the postern. Put the Gatekeeper down first.")
      else -> {
        teleport(world.cryptArrival)
        return true
      }
    }
    return false
  }

  /** Has the hero been sent after [lair]'s boss (its quest accepted)? */
  fun lairQuestOpen(lair: Lair): Boolean = when (lair) {
    Lair.ROOT_DEN -> hero.rootDenUnlocked
    Lair.OSSUARY_SANCTUM -> hero.sanctumUnlocked
    Lair.FOREMANS_WORKS -> hero.foundryUnlocked
    Lair.INQUISITORS_COURT -> hero.highroadUnlocked
  }

  /**
   * Is [lair]'s portal open for this hero? Each opens once its quest is accepted and (Session 8) the
   * hero holds its Lair Seal Key, taken from the region's Wing Warden.
   */
  fun lairOpen(lair: Lair): Boolean = lairQuestOpen(lair) && hero.hasKey(lair.sealKey)

  /**
   * Through a Boss Lair portal, if the hero has been sent there: Grimfang's Root-Den once the
   * Briar Hollow quest is accepted, the Ossuary Sanctum once the Abbey quest is, and so on.
   */
  fun enterLair(lair: Lair): Boolean {
    if (lairQuestOpen(lair) && !hero.hasKey(lair.sealKey)) {
      val k = lair.sealKey
      events += GameEvent.Toast("The ${lair.portalName} is bound by a seal. ${k.wardenName} keeps the ${k.displayName} in ${k.wingName}.")
      return false
    }
    if (!lairOpen(lair)) {
      events += GameEvent.Toast(
        when (lair) {
          Lair.ROOT_DEN -> "Blighted roots knot the portal shut. Speak with Elder Aldous first."
          Lair.OSSUARY_SANCTUM -> "A bone-white ward bars the portal. Elder Aldous must send you after the Abbot first."
          Lair.FOREMANS_WORKS -> "Brass shutters seal the Works. Elder Aldous must send you after the Foreman first."
          Lair.INQUISITORS_COURT -> "A wall of cold light bars the Court. Elder Aldous must send you after Vane first."
        },
      )
      return false
    }
    teleport(world.lair(lair).arrival)
    return true
  }

  /**
   * Session 6 dual portals, Diablo 2 style. The Entry Return Portal in the antechamber steps the hero
   * back out to just outside the lair's portal in its parent region (the lair resets behind them if
   * the boss still lives). It is dark while the arena is sealed, and opens again once the boss falls.
   * Only from beside the portal.
   */
  fun leaveLair(lair: Lair): Boolean {
    if (heroDead || world.lair(lair).exit.dist(pos) > TALK_RADIUS + 0.3f) return false
    if (world.isSealed(lair)) {
      events += GameEvent.Toast("The Return Portal is dark while the arena is sealed.")
      return false
    }
    teleport(world.lair(lair).returnPoint)
    events += GameEvent.Toast("The Return Portal sets you down outside ${lair.portalName}.")
    return true
  }

  /**
   * The Golden Town Portal that opens in the arena when the boss dies: straight home to Oakhaven Watch.
   * Only while it is open and the hero stands beside it. Session 30: it leaves a Return Portal in the square, back to this spot.
   */
  fun takeTownPortal(lair: Lair): Boolean {
    if (heroDead || !world.townPortalOpen(lair) || world.townPortalPos(lair).dist(pos) > TALK_RADIUS + 0.3f) return false
    world.setHeroPortal(null, pos)
    teleport(world.returnPortalArrival)
    events += GameEvent.Toast("The Golden Town Portal carries you home. Its Return Portal stays open by the waystone.")
    return true
  }

  // ---- Session 96: the ways home from Acts II-IV's bosses, each to its own Act's town ----

  /** The bosses who leave a golden portal where they fall. Solarius and Aurelion have their thrones' arches instead. */
  private val portalBosses: List<Enemy> by lazy { listOf(krag, vespera, corvus, aelira, malakor) }
  private val bossPortals = LinkedHashMap<Int, Vec2>()

  /** Opens a golden portal by each of them as they fall, and closes it when they are back (a respawn, a rest, a reset or the hero's own death). */
  private fun updateBossPortals() {
    var changed = false
    for (b in portalBosses) {
      if (b.alive) { if (bossPortals.remove(b.id) != null) changed = true }
      else if (b.id !in bossPortals && zone == world.zoneAt(b.pos)) {
        bossPortals[b.id] = portalSpot(b.pos)
        changed = true
        events += GameEvent.Toast("A golden portal opens, to ${hubName(Waystone.hub(zone.actTab))}.")
      }
    }
    if (changed) world.setBossPortals(bossPortals.values.toList())
  }

  /** Is the arch of this throne ([NpcKind.SUMMIT_PORTAL], [NpcKind.OBSERVATORY_PORTAL]) a way home? For good, once its master has fallen; they may be back on their dais. */
  fun throneOpen(kind: NpcKind): Boolean = if (kind == NpcKind.SUMMIT_PORTAL) hero.act3.solariusSlain else kind == NpcKind.OBSERVATORY_PORTAL && hero.act4.aurelionSlain
  /** Its master is up and fighting: the arch is dark until it is settled. */
  fun throneBarred(kind: NpcKind): Boolean = (if (kind == NpcKind.SUMMIT_PORTAL) solarius else aurelion).let { it.alive && it.state != AiState.IDLE }

  /** Through a fallen boss's portal or a throne's arch, to the town of the Act it stands in. As from Act I's lairs, a Return Portal there leads back. */
  fun takeBossPortal(n: Npc): Boolean {
    if (heroDead || n.pos.dist(pos) > TALK_RADIUS + 0.3f) return false
    if (n.kind in THRONE_PORTALS) {
      if (!throneOpen(n.kind)) return false
      if (throneBarred(n.kind)) { events += GameEvent.Toast("The arch is dark while the fight is on."); return false }
    }
    world.setHeroPortal(null, pos)
    teleport(world.hubPortalArrival)
    events += GameEvent.Toast("The portal carries you to $portalHub. The Return Portal by the waystone leads back.")
    return true
  }

  // =====================================================================================
  // Session 30: the hero's own Town Portal, open both ways (Diablo II)
  // =====================================================================================

  /** Why the hero can't open a Town Portal here, or null if they can. */
  fun townPortalBlocker(): String? = when {
    heroDead -> "Not now."
    zone == Zone.OAKHAVEN_WATCH -> "You are home already. Town Portals are opened out in the wilds."
    zone == Zone.STAR_VISION -> "No Town Portal holds inside a Vision. Leave by its own portal."
    zone == Zone.SHATTERED_RIFT -> "No Town Portal holds inside a Rift. Leave by its own portal."
    zone == Zone.PROVING_GROUND -> "The Proving Ground has its own portal home, by the muster hall."
    zone == Zone.DEEPDELVE_HOLD -> "The Lantern-Hold's waystone will carry you home."
    // Session 88: Acts III and IV have their hubs inside their first regions.
    world.inOutpost(pos) -> "This is the Hearth Outpost already. Town Portals are opened out on the spire."
    world.inLee(pos) -> "This is the Astronomer's Lee already. Town Portals are opened out in the Sanctum."
    world.lairAt(pos)?.let { world.isSealed(it) } == true -> "The seal on the arena smothers the portal. Win the fight first."
    else -> null
  }

  /**
   * Opens a Town Portal beside the hero, and its other end in Oakhaven's square (Session 88: in the hub of the Act it is cast in). There is only ever one: opening it here closes
   * the one before. It stays, both ways, until the next one is opened or a region is reset.
   */
  fun openTownPortal(): Boolean {
    townPortalBlocker()?.let { events += GameEvent.Toast(it); return false }
    val start = facing
    // As near as it fits, in reach, but with its feet clear of the hero and of any doorway or chest.
    val spot = (0 until 3).firstNotNullOfOrNull { ring ->
      val r = 1.35f + ring * 0.25f
      (0 until PORTAL_ANGLES).map { i -> pos + Vec2.fromAngle(start + (i + 1) / 2 * (if (i % 2 == 0) 1 else -1) * (2f * PI.toFloat() / PORTAL_ANGLES), r) }
        .firstOrNull { c ->
          !world.isSolidAt(c) && world.zoneAt(c) == zone && world.resolve(c, PORTAL_BODY).dist(c) < 0.05f && world.lineOfSight(pos, c) &&
            world.npcs.none { it.kind != NpcKind.FIELD_PORTAL && it.pos.dist(c) < 1.6f }
        }
    } ?: run {
      events += GameEvent.Toast("There is no room for a Town Portal here. Step into the open.")
      return false
    }
    world.setHeroPortal(spot, pos)
    effects += Fx(FxKind.BLINK, spot, 0f, 1.4f, 0.5f)
    cue(SoundCue.PORTAL)
    events += GameEvent.Toast("A Town Portal opens to $portalHub. It stays open both ways.")
    return true
  }

  /** Session 88: where the hero's portal leads: the hub of the Act it was cast in ([World.heroPortalHub]). */
  val portalHub: String get() = hubName(world.heroPortalHub)

  /** Session 96: the town whose Rift Stone or Astrolabe opened the map the hero is in: every way out of it, death too, leads back there. */
  var mapHome: Waystone = Waystone.OAKHAVEN
    private set

  /** Home through the hero's own portal. The Return Portal leads to wherever they stood on stepping in. */
  fun takeFieldPortal(): Boolean {
    val at = world.fieldPortal ?: return false
    if (heroDead || at.dist(pos) > TALK_RADIUS + 0.3f) return false
    world.setHeroPortal(at, pos)
    teleport(world.hubPortalArrival)
    events += GameEvent.Toast("Home to $portalHub. The Return Portal by the waystone leads back.")
    return true
  }

  /** Back through the hub's Return Portal to the very spot the hero left from. Both ends stay open. */
  fun takeReturnPortal(): Boolean {
    val to = world.returnPortalTo ?: return false
    if (heroDead || world.hubPortalSpot.dist(pos) > TALK_RADIUS + 0.3f) return false
    teleport(to)
    events += GameEvent.Toast("The Return Portal sets you down where you left.")
    return true
  }

  /** Closes the hero's portal at both ends; true if there was one. */
  private fun closeHeroPortal(): Boolean {
    if (world.returnPortalTo == null) return false
    world.setHeroPortal(null, null)
    return true
  }

  /** A portal into an arena whose boss has come back (a death wakes every foe) would drop the hero into a sealed fight: it closes. */
  private fun updateHeroPortal() {
    val to = world.returnPortalTo ?: return
    val lair = world.lairAt(to) ?: return
    if (world.lair(lair).inArena(to) && bossOf(lair).alive && closeHeroPortal()) {
      events += GameEvent.Toast("${bossOf(lair).type.displayName} stirs again, and the Return Portal fades.")
    }
  }

  /** Ancient Waystone fast travel; the hero must be standing at a waystone. */
  fun travel(to: Waystone): Boolean {
    if (heroDead) return false
    if (!nearWaystone()) {
      events += GameEvent.Toast("Stand by an Ancient Waystone to travel.")
      return false
    }
    Waystone.travelBlocker(hero, to)?.let { events += GameEvent.Toast(it); return false }
    teleport(world.waystoneArrival(to), SoundCue.WAYSTONE)
    return true
  }

  fun nearWaystone(): Boolean =
    world.npcs.any { it.kind == NpcKind.WAYSTONE && it.pos.dist(pos) < TALK_RADIUS + 0.3f }

  private fun attuneNearbyWaystones() {
    for (n in world.npcs) {
      val w = n.waystone ?: continue
      if (w !in hero.waystones && n.pos.dist(pos) < ATTUNE_RADIUS) {
        setHero(hero.attune(w))
        cue(SoundCue.WAYSTONE)
        float("Waystone attuned!", n.pos + Vec2(0f, -1.6f), FloatKind.INFO, 1.4f)
        events += GameEvent.WaystoneAttuned(w)
      }
    }
  }

  /**
   * Seals a lair's gate while the hero is in its arena with the boss alive, and opens it again
   * once the boss falls (or the hero dies or leaves, which also resets the lair).
   */
  private fun updateLairs() {
    for (l in Lair.entries) {
      val b = bossOf(l)
      // The Golden Town Portal stays open from the boss's death until it is back (respawn or rest).
      if (b.alive && world.townPortalOpen(l)) world.setTownPortal(l, false)
      val layout = world.lair(l)
      // Seal on crossing into the arena; once sealed, stay sealed while the hero is anywhere past the gate.
      val inside = if (world.isSealed(l)) pos.x > layout.gateX + 1f else layout.inArena(pos)
      val fight = !heroDead && zone == l.zone && inside && b.alive
      if (fight == world.isSealed(l)) continue
      world.setSealed(l, fight)
      if (fight) {
        events += GameEvent.Toast(
          when (l) {
            Lair.ROOT_DEN -> "Thick roots snap shut behind you. There's no way out but through Grimfang!"
            Lair.OSSUARY_SANCTUM -> "Bone bars slam down behind you. Face the Abbot!"
            Lair.FOREMANS_WORKS -> "A brass shutter clangs down behind you. The Foreman's whistle shrieks!"
            Lair.INQUISITORS_COURT -> "Pale light seals the archway. High Inquisitor Vane passes judgement!"
          },
        )
      } else if (!b.alive) {
        events += GameEvent.Toast("The seal crumbles away. A Golden Town Portal shimmers open, and the Return Portal glows again.")
      }
    }
  }

  /** The boss heals to full and goes home, and the gate opens: what leaving a lair does. */
  fun resetLair(l: Lair) {
    world.setSealed(l, false)
    val b = bossOf(l)
    if (b.alive) b.reset()
    if (l == Lair.ROOT_DEN) dismissMinions(EnemyType.BRIAR_RAT)
    if (l == Lair.INQUISITORS_COURT) dismissVaneSummons()
    hazards.clear()
  }

  /**
   * Grimfang's summoned Thornrats vanish (back into the roots): lair reset, his death, a rest. Session 13: so do
   * Vane's Shadow Clones (court reset, his death, a rest, a collapsed Rift); [type] picks one pool (null = both).
   */
  private fun dismissMinions(type: EnemyType? = null) {
    for (m in enemies) if (m.minion && m.alive && (type == null || m.type == type)) {
      m.hp = 0f
      m.state = AiState.DEAD
      m.pendingAttack = null
    }
  }

  // =====================================================================================
  // Session 8 boss mechanics
  // =====================================================================================

  private fun updateBossMechanics(dt: Float) {
    if (heroDead) return
    val grim = boss
    if (grim.alive && world.isSealed(Lair.ROOT_DEN)) updateGrimfang(grim, dt)
    val ab = abbot
    if (ab.alive && world.isSealed(Lair.OSSUARY_SANCTUM)) updateAbbotRings(ab, dt)
    val fm = foreman
    if (fm.alive && world.isSealed(Lair.FOREMANS_WORKS)) updateForemanVortex(fm, dt)
    val vane = inquisitor
    if (vane.alive && world.isSealed(Lair.INQUISITORS_COURT)) updateVane(vane, dt)
    // Session 13: a Rift Guardian fights with its boss's signature mechanic (Grimfang's charge, the Abbot's
    // rings, the Foreman's vortex, Vane's Shadow-Steps and clones).
    val rg = if (zone == Zone.STAR_VISION) visionGuardian else riftGuardian
    // Session 74: a Vision's waits in its hall until the hero comes in to it.
    if (rg.alive && (zone == Zone.SHATTERED_RIFT || zone == Zone.STAR_VISION && rg.state != AiState.IDLE && rg.state != AiState.RETURN)) when (rg.type) {
      EnemyType.GRIMFANG -> updateGrimfangCharge(rg, dt)
      EnemyType.ABBOT_HOLLOWBONE -> updateAbbotRings(rg, dt)
      EnemyType.FOREMAN_IRONWHISKER -> updateForemanVortex(rg, dt)
      EnemyType.INQUISITOR_VANE -> updateVane(rg, dt)
      else -> Unit
    }
  }

  // =====================================================================================
  // Session 39: timed floor traps (the Causeway and Court gauntlets, Trial Gauntlet cellars)
  // =====================================================================================

  /**
   * A spike grate that is up strikes a hero standing on it once per beat; a fire jet burns everyone in its lane every
   * [Traps.FIRE_TICK] s. Traps hurt only the hero.
   *
   * Session 42: a dash, leap or blink is no longer a free pass. Raised spikes and a slamming Guillotine Cleaver catch the hero
   * anywhere along the way covered since the last frame ([FloorTrap.crosses]), invulnerable or not: a dash is a hop into a
   * retracted pocket, timed, never a skip over live spikes. Grates that are down or trembling stay harmless to cross.
   */
  private fun updateTraps(dt: Float) {
    updateTracks(trapFrom ?: pos, dt)
    trapSlowTimer = (trapSlowTimer - dt).coerceAtLeast(0f)
    fireTick -= dt
    val from = trapFrom ?: pos
    trapFrom = pos
    if (heroDead) return
    val sweep = from.dist(pos).let { it > 1e-3f && it <= TRAP_SWEEP_MAX }
    var burned = false
    world.traps.forEachIndexed { i, t ->
      if (heroDead || t.phaseAt(time) != TrapPhase.ACTIVE) return@forEachIndexed
      val on = t.covers(pos, HERO_RADIUS) || (sweep && t.kind != TrapKind.FIRE_JET && t.crosses(from, pos, HERO_RADIUS))
      if (!on) return@forEachIndexed
      when (t.kind) {
        TrapKind.SPIKES -> {
          val beat = t.beatIndex(time)
          if (trapStruck[i] == beat) return@forEachIndexed
          trapStruck[i] = beat
          effects += Fx(FxKind.SMASH, pos, 0f, 0.8f, 0.3f)
          threatened("SPIKES") { hurtHero(Traps.hit(TrapKind.SPIKES, t.level), null, t.level, pierce = true) }
          if (!heroDead) {
            trapSlowTimer = Traps.SPIKE_SLOW_SECONDS
            float("Spiked!", pos + Vec2(0f, -1.2f), FloatKind.CALLOUT, 0.8f)
            // Session 46: exposed spikes leave a minor Bleed (a cleaver's stronger one is never weakened by it).
            startBleed(t.level, Traps.SPIKE_BLEED_SECONDS, Traps.spikeBleedPerSecond(t.level), callout = false)
          }
        }
        TrapKind.FIRE_JET -> if (fireTick <= 0f) {
          burned = true
          threatened("FIRE_JET") { hurtHero(Traps.hit(TrapKind.FIRE_JET, t.level), null, t.level) }
        }
        TrapKind.CLEAVER -> {
          // Session 41: the blade slams once per beat. Session 42: dashing under it no longer dodges the cut or the Bleed.
          val beat = t.beatIndex(time)
          if (trapStruck[i] == beat) return@forEachIndexed
          trapStruck[i] = beat
          effects += Fx(FxKind.SMASH, pos, 0f, 1.0f, 0.35f)
          threatened("CLEAVER") { hurtHero(Traps.hit(TrapKind.CLEAVER, t.level), null, t.level, pierce = true) }
          if (!heroDead) startBleed(t.level)
        }
      }
    }
    if (burned) fireTick = Traps.FIRE_TICK
    // Session 43: spike plates within earshot click as their ratchet catches (the warning) and clank as the spikes lock up.
    world.traps.forEachIndexed { i, t ->
      if (t.kind != TrapKind.SPIKES || t.center.dist(pos) > CLEAVER_EARSHOT) return@forEachIndexed
      val phase = t.phaseAt(time)
      if (phase == TrapPhase.SAFE) return@forEachIndexed
      val mark = t.beatIndex(time) * 2 + (if (phase == TrapPhase.ACTIVE) 1 else 0)
      if (plateSounds[i] == mark) return@forEachIndexed
      val fresh = plateSounds.put(i, mark) != null
      if (fresh) cue(if (phase == TrapPhase.ACTIVE) SoundCue.TRAP_CLANK else SoundCue.TRAP_CLICK)
    }
    // Session 41: a cleaver within earshot thuds onto its iron slot as it falls.
    world.traps.forEachIndexed { i, t ->
      if (t.kind != TrapKind.CLEAVER || t.phaseAt(time) != TrapPhase.ACTIVE || t.center.dist(pos) > CLEAVER_EARSHOT) return@forEachIndexed
      val beat = t.beatIndex(time)
      if (cleaverSlams[i] == beat) return@forEachIndexed
      cleaverSlams[i] = beat
      cue(SoundCue.SPLINTER)
    }
  }

  /** Session 60: the track traps' own clocks: since each last struck, and which heading it was last heard on. */
  private val trackRest = HashMap<Int, Float>()
  private val trackHeard = HashMap<Int, Float>()
  private var burnTimer = 0f
  private var burnTick = 0f
  private var burnPerSecond = 0f
  /** Session 60: is the hero alight from a Sunstone Pendulum? */
  val burning: Boolean get() = burnTimer > 0f

  /**
   * Session 60: a Geode-Wheel or Sunstone Pendulum that touches the hero deals its blow and throws them off its track ([TrackTrap.throwFrom]); a dash through
   * one is caught like a walk into it ([TrackTrap.strikes] sweeps both). Creatures are spared, as by every trap.
   */
  private fun updateTracks(from: Vec2, dt: Float) {
    if (heroDead) return
    val a = if (from.dist(pos) <= TRAP_SWEEP_MAX) from else pos
    world.tracks.forEachIndexed { i, t ->
      if (heroDead || abs(t.center.x - pos.x) > SLEEP_RANGE || world.stilled(t)) return@forEachIndexed
      val rest = ((trackRest[i] ?: 0f) - dt).coerceAtLeast(0f)
      trackRest[i] = rest
      if (rest <= 0f && t.strikes(a, pos, HERO_RADIUS, time, dt)) {
        trackRest[i] = TrackTrap.REST
        effects += Fx(FxKind.SMASH, pos, 0f, 1f, 0.35f)
        cue(SoundCue.SPLINTER)
        threatened(t.kind.name) { hurtHero(t.hit, null, t.level, pierce = true) }
        if (!heroDead) {
          knockBack(t.throwFrom(pos), t.level, t.knock(pos), slams = false)
          if (t.kind.burnShare > 0f) {
            burnPerSecond = t.burnPerSecond * CombatEngine.gapDamageTaken(t.level, hero.level)
            burnTimer = TrackTrap.BURN_SECONDS
            burnTick = TrackTrap.BURN_TICK
          }
          float(when (t.kind) { TrackKind.GEODE_WHEEL -> "Crushed!"; TrackKind.DWARVEN_SAWBLADE -> "Sliced!"; TrackKind.SUN_PENDULUM -> "Scorched!" }, pos + Vec2(0f, -1.2f), FloatKind.CALLOUT, 0.8f)
        }
      }
      // It is heard as it turns at either end of its track.
      val way = t.headingAt(time)
      if (trackHeard.put(i, way).let { it != null && it != way } && t.posAt(time).dist(pos) < TrackTrap.EARSHOT) cue(SoundCue.TRAP_CLICK)
    }
  }

  private fun updateBurn(dt: Float) {
    if (heroDead) burnTimer = 0f
    if (burnTimer <= 0f) return
    burnTimer = (burnTimer - dt).coerceAtLeast(0f)
    burnTick -= dt
    if (burnTick > 0f) return
    burnTick += TrackTrap.BURN_TICK
    val dmg = burnPerSecond * TrackTrap.BURN_TICK
    combatLog?.blow(Blow("BURN", null, BlowEnd.LANDED, dmg, minOf(dmg, hp)))
    hp -= dmg
    sinceHurt = 0f
    float("-${dmg.roundToInt().coerceAtLeast(1)}", pos + Vec2(0.25f, -0.4f), FloatKind.HURT)
    if (hp <= 0f) heroFalls()
  }

  /**
   * Session 41: a Guillotine Cleaver's cut opens a fresh [Traps.BLEED_SECONDS] s Bleed scaled to the trap's [level]. Session 46: spike
   * plates open a minor one too. The stronger Bleed wins: a weaker one never lowers the rate or shortens a running Bleed.
   */
  private fun startBleed(
    level: Int, seconds: Float = Traps.BLEED_SECONDS, basePerSecond: Float = Traps.bleedPerSecond(level), callout: Boolean = true,
  ) {
    val perSecond = basePerSecond * CombatEngine.gapDamageTaken(level, hero.level)
    val fresh = bleedTimer <= 0f
    if (fresh || perSecond >= bleedPerSecond) {
      bleedPerSecond = perSecond
      bleedTimer = maxOf(bleedTimer, seconds)
    }
    if (fresh) bleedTick = Traps.BLEED_TICK
    if (callout) float("Bleeding!", pos + Vec2(0f, -1.2f), FloatKind.CALLOUT, 0.8f)
  }

  private fun stanchBleed() {
    bleedTimer = 0f
    bleedPerSecond = 0f
    bleedPending = 0f
  }

  /** While bleeding, damage builds up only on frames the hero moves (walking or dashing), and is taken every [Traps.BLEED_TICK] s. */
  private fun updateBleed(dt: Float) {
    if (bleedTimer <= 0f) return
    bleedTimer = (bleedTimer - dt).coerceAtLeast(0f)
    if (walking) bleedPending += bleedPerSecond * dt
    bleedTick -= dt
    if ((bleedTick <= 0f || bleedTimer <= 0f) && bleedPending > 0f) {
      bleedTick = Traps.BLEED_TICK
      val dmg = bleedPending
      bleedPending = 0f
      combatLog?.blow(Blow("BLEED", null, BlowEnd.LANDED, dmg, minOf(dmg, hp)))
      hp -= dmg
      sinceHurt = 0f
      float("-${dmg.roundToInt().coerceAtLeast(1)}", pos + Vec2(0.25f, -0.4f), FloatKind.HURT)
      if (hp <= 0f) heroFalls()
    }
    if (bleedTimer <= 0f) stanchBleed()
  }

  /** Session 41: is the hero bleeding (Session 46: from a Guillotine Cleaver or exposed spikes)? */
  val bleeding: Boolean get() = bleedTimer > 0f

  /** Foreman Ironwhisker's Scrap-Vortex rings in play. */
  fun scrapRings(): List<Hazard> = hazards.filter { it.kind == HazardKind.SCRAP_RING }

  /**
   * Session 11: Foreman Ironwhisker's signature Collapsing Scrap-Vortex ([ScrapVortex]). The first comes
   * [ScrapVortex.FIRST_DELAY] s into the sealed fight, then one every [ScrapVortex.INTERVAL] s
   * ([ScrapVortex.INTERVAL_ENRAGED] below half health), never two at once.
   */
  private fun updateForemanVortex(f: Enemy, dt: Float) {
    if (f.stunTimer > 0f) return
    f.ringTimer += dt
    val wait = when {
      f.vortexCasts == 0 -> ScrapVortex.FIRST_DELAY
      f.enraged -> ScrapVortex.INTERVAL_ENRAGED
      else -> ScrapVortex.INTERVAL
    }
    if (f.ringTimer < wait || hazards.any { it.kind == HazardKind.SCRAP_RING }) return
    castScrapVortex(f)
  }

  /** Raises a Scrap-Vortex around [f] with its 3 gaps at a random rotation. Internal so tests can aim it. */
  internal fun castScrapVortex(f: Enemy, rotation: Float = random.nextFloat() * 2f * PI.toFloat()): Hazard {
    f.ringTimer = 0f
    f.vortexCasts++
    f.sinceAction = 0f
    val dmg = CombatEngine.bossSlamHit(AttackKind.SCRAP_VORTEX, f.level)
    val ring = Hazard(HazardKind.SCRAP_RING, f.pos, ScrapVortex.START_RADIUS, ScrapVortex.LIFE, dmg, f.level, rotation)
    hazards += ring
    float("Scrap-Vortex! Find a gap!", f.pos + Vec2(0f, -2.4f), FloatKind.INFO, 1.6f)
    return ring
  }

  /**
   * Grimfang calls 2–3 Bramble Thornrats out of the roots every [SUMMON_INTERVAL] seconds of the
   * fight, and again as he crosses 60% and 30% health, never keeping more than [MINION_CAP] up.
   */
  private fun updateGrimfang(g: Enemy, dt: Float) {
    updateGrimfangCharge(g, dt)
    val frac = g.hp / g.maxHp
    for (t in SUMMON_THRESHOLDS) {
      if (frac < t / 100f && g.thresholdsCrossed.add(t)) summonThornrats(g, 3)
    }
    g.summonTimer += dt
    if (g.summonTimer >= SUMMON_INTERVAL) {
      g.summonTimer = 0f
      summonThornrats(g, 2 + random.nextInt(2))
    }
  }

  /**
   * Session 13: Grimfang's line charge. Throughout the fight, every [CHARGE_MIN]–[CHARGE_MAX] s (re-rolled
   * each time), he stops whatever he was chasing, digs in for a 0.65 s ground-lane telegraph and charges
   * [Enemy.CHARGE_LENGTH] tiles straight through where the hero stood: at range or toe to toe, so a hero in
   * melee (Bearium) has to step out of the lane just like a Warlock at range. Walls cut the lane short.
   */
  private fun updateGrimfangCharge(g: Enemy, dt: Float) {
    if (g.chargeTimer.isNaN()) g.chargeTimer = nextChargeDelay()
    if (g.stunTimer > 0f) return
    // The clock runs through his bites and slams; the charge goes off as soon as he is free to start one.
    g.chargeTimer -= dt
    if (g.chargeTimer > 0f || g.state != AiState.CHASE) return
    g.chargeTimer = nextChargeDelay()
    startCharge(g)
  }

  /** The next gap between Grimfang's charges: uniform in [CHARGE_MIN, CHARGE_MAX). */
  internal fun nextChargeDelay(): Float = CHARGE_MIN + bossRandom.nextFloat() * (CHARGE_MAX - CHARGE_MIN)

  /** Winds up a charge at the hero's spot (internal so tests can start one); its lane ends at the first wall. */
  internal fun startCharge(g: Enemy) {
    val dir = (pos - g.pos).normalized().let { if (it == Vec2.ZERO) Vec2.fromAngle(g.facing) else it }
    g.pendingAttack = AttackKind.CHARGE
    g.pendingTarget = world.travel(g.pos, dir, Enemy.CHARGE_LENGTH, g.type.radius)
    g.facing = dir.angle
    g.state = AiState.WINDUP
    g.windupTimer = g.windupTotal()
    float("Grimfang lowers his head!", g.pos + Vec2(0f, -2.2f), FloatKind.INFO, 1.0f)
  }

  /**
   * Session 39: High Inquisitor Vane's phase. 1 while his Blight-Shield Ward holds or he is above [VANE_PHASE_2] of his health;
   * 2 down to [VANE_PHASE_3]; then 3. (A Rift Guardian Vane never has the ward.)
   */
  fun vanePhase(v: Enemy = inquisitor): Int {
    val f = v.hp / v.maxHp
    return when {
      v.wardUp || f > VANE_PHASE_2 -> 1
      f > VANE_PHASE_3 -> 2
      else -> 3
    }
  }

  /**
   * Session 39: High Inquisitor Vane, three phases in his Court.
   *  1. (100–65%) Three Inquisitor Acolytes channel a Blight-Shield Ward on him: half damage, and he cannot be driven below 65% while it
   *     holds. Slay the Acolytes and it shatters, stunning him for [WARD_STUN] s: the punish window.
   *  2. (65–30%) Sanctified Judgment Circles glow on the floor for [CIRCLE_FUSE] s and erupt, while Void-Lantern Waves ([VoidWave])
   *     sweep the Court: keep moving between the safe pockets.
   *  3. (<30%) He runs [VANE_HASTE]× faster and presses in (no more Shadow-Steps), while two stationary Mirror Projections on opposite
   *     sides of the Court lob slow, dodgeable criss-crossing bolts. Session 49: [PHASE_3_CLONES] Shadow Clones close in with him, and a cut
   *     from one slows the hero ([CLONE_SLOW]) for [CLONE_SLOW_SECONDS] s.
   * Shadow-Steps (Session 13) come every [STEP_MIN]–[STEP_MAX] s in Phases 1–2. A Rift Guardian Vane is streamlined for tight Rift
   * rooms: Shadow-Steps and Judgment Circles throughout, and his Twin Mirrors below [RIFT_MIRRORS_AT]; no Acolytes, no ward, no waves.
   */
  private fun updateVane(v: Enemy, dt: Float) {
    val court = !v.riftGuardian
    if (court && !v.acolytesCalled) callAcolytes(v)
    if (v.wardUp && liveAcolytes().isEmpty()) shatterWard(v)
    val phase = vanePhase(v)
    if (phase != v.phaseSeen) enterVanePhase(v, phase, court)
    if (!court && !v.mirrorsCalled && v.hp / v.maxHp < RIFT_MIRRORS_AT) summonMirrors(v)
    v.hasteMul = if (court && phase == 3) VANE_HASTE else 1f
    if (v.stepTimer.isNaN()) v.stepTimer = nextStepDelay()
    if (v.veiled || v.stunTimer > 0f) return
    val every = when {
      !court -> RIFT_CIRCLE_INTERVAL
      phase == 2 -> CIRCLE_INTERVAL
      phase == 3 -> CIRCLE_INTERVAL_3
      else -> 0f
    }
    if (every > 0f) {
      v.circleTimer -= dt
      if (v.circleTimer <= 0f) {
        v.circleTimer = every
        castJudgmentCircles(v, if (court) CIRCLES else RIFT_CIRCLES)
      }
    }
    if (court && phase == 2) {
      v.waveTimer -= dt
      if (v.waveTimer <= 0f && hazards.none { it.kind == HazardKind.VOID_WAVE }) {
        v.waveTimer = WAVE_INTERVAL
        castVoidWave(v)
      }
    }
    // Phase 3: no more vanishing. He presses in.
    if (court && phase == 3) return
    v.stepTimer -= dt
    if (v.stepTimer > 0f || v.state != AiState.CHASE) return
    v.stepTimer = nextStepDelay()
    shadowStep(v)
  }

  private fun enterVanePhase(v: Enemy, phase: Int, court: Boolean) {
    v.phaseSeen = phase
    when (phase) {
      1 -> v.circleTimer = if (court) 0f else RIFT_FIRST_CIRCLES
      2 -> {
        v.circleTimer = 1.2f
        v.waveTimer = FIRST_WAVE
        if (court) {
          float("Sanctified Judgment! Keep moving!", v.pos + Vec2(0f, -2.6f), FloatKind.INFO, 1.8f)
          events += GameEvent.Toast("Vane calls down Sanctified Judgment. Move between the safe pockets!")
        }
      }
      3 -> if (court) {
        v.circleTimer = 2.5f
        summonMirrors(v)
        summonClones(v, PHASE_3_CLONES)
        float("Vane quickens!", v.pos + Vec2(0f, -2.6f), FloatKind.INFO, 1.6f)
        events += GameEvent.Toast("Two Mirror Projections rise at the Court's edges, and Vane presses in. Mind the crossing bolts, and his Shadow Clones' slowing blades!")
      }
    }
  }

  /** Session 39: the three Acolytes take their places about the Court and raise Vane's Blight-Shield Ward (internal for tests). */
  internal fun callAcolytes(v: Enemy) {
    v.acolytesCalled = true
    v.wardUp = true
    val l = world.lair(Lair.INQUISITORS_COURT)
    courtPool.take(ACOLYTES).forEachIndexed { i, a ->
      val at = ACOLYTE_SPOTS[i]
      a.home = world.resolve(Vec2(l.originX + at.x, at.y), a.type.radius)
      a.reset()
      a.riftLevel = 0
      a.hp = a.maxHp
      a.state = AiState.CHASE
      a.attackTimer = 1.4f + i * 0.8f
      effects += Fx(FxKind.SHADOW_STEP, a.pos, 0f, 1.2f, 0.6f)
    }
    float("Blight-Shield Ward!", v.pos + Vec2(0f, -2.6f), FloatKind.INFO, 1.8f)
    events += GameEvent.Toast("Three Inquisitor Acolytes shield Vane. Slay them to break his ward!")
  }

  /** Session 39: the last Acolyte falls: the ward shatters and Vane reels for [WARD_STUN] s. */
  private fun shatterWard(v: Enemy) {
    v.wardUp = false
    stun(v, WARD_STUN)
    effects += Fx(FxKind.JUDGEMENT, v.pos, 0f, 2.4f, 0.6f)
    cue(SoundCue.SPLINTER)
    float("Ward shattered!", v.pos + Vec2(0f, -2.6f), FloatKind.CALLOUT, 1.4f)
    events += GameEvent.Toast("The Blight-Shield shatters! Vane is stunned. Strike now!")
  }

  /** Session 39: [count] Sanctified Judgment Circles: the first under the hero, the rest about them on open floor (internal for tests). */
  internal fun castJudgmentCircles(v: Enemy, count: Int): List<Hazard> {
    val dmg = CombatEngine.bossSlamHit(AttackKind.JUDGEMENT, v.level) * CIRCLE_SHARE
    val area = world.zoneAt(v.pos)
    val spots = mutableListOf(pos)
    var tries = 0
    while (spots.size < count && tries++ < 40) {
      val p = pos + Vec2.fromAngle(trialRandom.nextFloat() * 2f * PI.toFloat(), 2.4f + trialRandom.nextFloat() * 4.6f)
      // Open floor the hero can see (never behind a hedge), and in the Court only inside the sealed arena.
      val inPlace = if (v.riftGuardian) world.zoneAt(p) == area else world.lair(Lair.INQUISITORS_COURT).inArena(p)
      if (!world.isSolidAt(p) && inPlace && world.lineOfSight(pos, p) && spots.none { it.dist(p) < CIRCLE_RADIUS * 1.5f }) spots += p
    }
    v.sinceAction = 0f
    return spots.map { Hazard(HazardKind.JUDGMENT_CIRCLE, it, CIRCLE_RADIUS, CIRCLE_FUSE + CIRCLE_AFTER, dmg, v.level) }.also { hazards += it }
  }

  /** Session 39: a Void-Lantern Wave across the Court's arena (internal for tests). */
  internal fun castVoidWave(v: Enemy): Hazard {
    val l = world.lair(Lair.INQUISITORS_COURT)
    val box = Area(l.originX + 12f, 11f, l.originX + LairLayout.LAIR_W - 1f, 29f)
    val sweep = VoidWave.roll(box, trialRandom)
    val center = Vec2((box.left + box.right) / 2f, (box.top + box.bottom) / 2f)
    val wave = Hazard(HazardKind.VOID_WAVE, center, 0f, sweep.life, CombatEngine.bossSlamHit(AttackKind.JUDGEMENT, v.level) * VoidWave.SHARE, v.level, sweep = sweep)
    hazards += wave
    float("Void-Lantern Wave! Find a gap!", v.pos + Vec2(0f, -2.6f), FloatKind.INFO, 1.6f)
    return wave
  }

  /**
   * Session 39: Vane's two Mirror Projections, on opposite sides: by the Court's west and east walls, or (a Rift Guardian) on either
   * side of the hero on open floor that Vane can walk to. Internal for tests; returns how many came.
   */
  internal fun summonMirrors(v: Enemy): Int {
    v.mirrorsCalled = true
    val l = world.lair(Lair.INQUISITORS_COURT)
    val a = trialRandom.nextFloat() * PI.toFloat()
    val mirrors = courtPool.drop(ACOLYTES)
    mirrors.forEachIndexed { i, m ->
      m.reset()
      m.riftLevel = if (v.riftGuardian) v.level else 0
      m.pressure = v.pressure.pack
      m.home = if (v.riftGuardian) mirrorSpot(v, a + i * PI.toFloat(), m.type.radius)
      else world.resolve(Vec2(l.originX + MIRROR_SPOTS_X[i], 20f), m.type.radius)
      m.pos = m.home
      m.hp = m.maxHp
      m.state = AiState.CHASE
      m.attackTimer = 1.2f + i * MIRROR_STAGGER
      effects += Fx(FxKind.SHADOW_STEP, m.pos, 0f, 1.4f, 0.6f)
    }
    float("Mirror Projections!", v.pos + Vec2(0f, -2.4f), FloatKind.INFO, 1.6f)
    return mirrors.size
  }

  /** A Rift Mirror's spot: [MIRROR_DISTANCE] from the hero toward [angle], on open floor both in their sight and walkable from Vane. */
  private fun mirrorSpot(v: Enemy, angle: Float, radius: Float): Vec2 {
    for (dist in floatArrayOf(MIRROR_DISTANCE, MIRROR_DISTANCE * 0.65f)) for (k in 0 until CLONE_ANGLES) {
      val turn = (k + 1) / 2 * (if (k % 2 == 0) 1 else -1)
      val aim = pos + Vec2.fromAngle(angle + turn * 2f * PI.toFloat() / CLONE_ANGLES, dist)
      if (world.isSolidAt(aim)) continue
      val p = world.resolve(aim, radius)
      if (world.lineOfSight(p, pos) && world.walkable(v.pos, p)) return p
    }
    return cloneSpot(v, angle, radius)
  }

  /** Session 39: every summon of Vane's (Shadow Clones, Acolytes, Mirror Projections) vanishes. */
  private fun dismissVaneSummons() {
    dismissMinions(EnemyType.VANE_SHADOW)
    dismissMinions(EnemyType.INQUISITOR_ACOLYTE)
    dismissMinions(EnemyType.VANE_MIRROR)
  }

  internal fun nextStepDelay(): Float = STEP_MIN + bossRandom.nextFloat() * (STEP_MAX - STEP_MIN)

  /** Vane vanishes and marks where he will reappear (internal so tests can force one). Returns the destination. */
  internal fun shadowStep(v: Enemy): Vec2 {
    val dest = stepDestination(v)
    effects += Fx(FxKind.SHADOW_STEP, v.pos, 0f, 1.4f, 0.6f)
    v.veilTarget = dest
    v.veilTimer = STEP_VEIL
    v.pendingAttack = null
    v.sinceAction = 0f
    return dest
  }

  /**
   * A spot 4–9 tiles from the hero on open floor in Vane's arena (or his Rift), not where he stands. Session 37: it must be in
   * the hero's sight and walkable from where he stands, so he never blinks behind a wall; with no such spot he stays put.
   */
  private fun stepDestination(v: Enemy): Vec2 {
    val lair = world.lair(Lair.INQUISITORS_COURT)
    repeat(40) {
      val aim = if (v.riftGuardian) {
        val room = openMap?.layout?.chambers?.let { it[bossRandom.nextInt(it.size)] } ?: return@repeat
        Vec2(room[0] + 1.5f + bossRandom.nextFloat() * (room[2] - room[0] - 3f), room[1] + 1.5f + bossRandom.nextFloat() * (room[3] - room[1] - 3f))
      } else {
        Vec2(lair.originX + 14f + bossRandom.nextFloat() * 11f, 13f + bossRandom.nextFloat() * 14f)
      }
      if (aim.dist(pos) !in 4f..9.5f || aim.dist(v.pos) <= 3f || world.isSolidAt(aim)) return@repeat
      val p = world.resolve(aim, v.type.radius)
      if (world.lineOfSight(p, pos) && world.walkable(v.pos, p)) return p
    }
    return v.pos
  }

  /**
   * Session 38: where a Shadow Clone steps out: [CLONE_DISTANCE] from Vane at [angle], or as near to that as there is open floor both in
   * his sight and walkable from where he stands (Session 37's rule for his own steps). Ground the hero can see too comes first.
   * Boxed in on every side, it steps out of Vane himself.
   */
  internal fun cloneSpot(v: Enemy, angle: Float, radius: Float): Vec2 {
    var hidden: Vec2? = null
    for (dist in floatArrayOf(CLONE_DISTANCE, CLONE_DISTANCE * 0.6f)) for (k in 0 until CLONE_ANGLES) {
      val turn = (k + 1) / 2 * (if (k % 2 == 0) 1 else -1)
      val aim = v.pos + Vec2.fromAngle(angle + turn * 2f * PI.toFloat() / CLONE_ANGLES, dist)
      if (world.isSolidAt(aim)) continue
      val p = world.resolve(aim, radius)
      if (!world.lineOfSight(v.pos, p) || !world.walkable(v.pos, p)) continue
      if (world.lineOfSight(p, pos)) return p
      if (hidden == null) hidden = p
    }
    return hidden ?: v.pos
  }

  /** Raises up to [count] Shadow Clones beside Vane (internal so tests can call it). Returns how many came. */
  internal fun summonClones(v: Enemy, count: Int): Int {
    val free = enemies.filter { it.minion && !it.alive && it.type == EnemyType.VANE_SHADOW }.take(count)
    free.forEachIndexed { i, c ->
      c.home = v.pos
      c.reset()
      c.riftLevel = if (v.riftGuardian) v.level else 0
      c.pressure = v.pressure.pack
      c.pos = cloneSpot(v, bossRandom.nextFloat() * 2f * PI.toFloat() + i * PI.toFloat(), c.type.radius)
      c.hp = c.maxHp
      c.state = AiState.CHASE
      c.attackTimer = 1.0f + i * 0.6f
      effects += Fx(FxKind.SHADOW_STEP, c.pos, 0f, 1.2f, 0.6f)
    }
    if (free.isNotEmpty()) float("Shadow Clones step out of Vane!", v.pos + Vec2(0f, -2.4f), FloatKind.INFO, 1.6f)
    return free.size
  }

  /** Raises up to [count] pooled Thornrats around Grimfang (within the [MINION_CAP]); returns how many came. */
  internal fun summonThornrats(g: Enemy, count: Int): Int {
    val room = (MINION_CAP - liveMinions().size).coerceAtLeast(0)
    val n = minOf(count, room)
    val free = enemies.filter { it.minion && !it.alive && it.type == EnemyType.BRIAR_RAT }.take(n)
    free.forEachIndexed { i, m ->
      val a = random.nextFloat() * 2f * PI.toFloat() + i * 2.1f
      m.home = world.lair(Lair.ROOT_DEN).bossHome
      m.reset()
      m.pos = world.resolve(g.pos + Vec2.fromAngle(a, 1.6f), m.type.radius)
      m.state = AiState.CHASE
      m.attackTimer = 0.8f
      effects += Fx(FxKind.DEATH_PUFF, m.pos, 0f, 0.7f, 0.4f)
    }
    if (free.isNotEmpty()) float("Thornrats burst from the roots!", g.pos + Vec2(0f, -2.2f), FloatKind.INFO, 1.4f)
    return free.size
  }

  /** The Abbot's floor-explosion phase for his health: 1 ring above 50%, 2 below, a rapid chain below 25%. */
  fun abbotRingPhase(e: Enemy = abbot): Int {
    val frac = e.hp / e.maxHp
    return when {
      frac > 0.5f -> 1
      frac > 0.25f -> 2
      else -> 3
    }
  }

  /** Abbot Hollowbone's Ossuary rings in play. */
  fun boneRings(): List<Hazard> = hazards.filter { it.kind == HazardKind.BONE_RING }

  /**
   * Abbot Hollowbone's escalating floor explosions (Session 8). Phase 1 (above 50%): one ring under
   * the hero every [RING_INTERVAL_1] s. Phase 2: two overlapping rings every [RING_INTERVAL_2] s.
   * Phase 3 (below 25%): a ring every [RING_INTERVAL_3] s, so a 3rd ring starts swelling just as the
   * 1st fades.
   */
  private fun updateAbbotRings(a: Enemy, dt: Float) {
    if (a.stunTimer > 0f) return
    a.ringTimer += dt
    val phase = abbotRingPhase(a)
    val interval = when (phase) {
      1 -> RING_INTERVAL_1
      2 -> RING_INTERVAL_2
      else -> RING_INTERVAL_3
    }
    if (a.ringTimer < interval) return
    a.ringTimer = 0f
    val dmg = CombatEngine.bossSlamHit(AttackKind.SHADOW_SLAM, a.level) * RING_SHARE
    val aim = pos
    hazards += Hazard(HazardKind.BONE_RING, aim, RING_RADIUS, RING_LIFE, dmg, a.level)
    if (phase == 2) {
      // The second ring overlaps the first, offset so standing still in the overlap is the worst place to be.
      val off = Vec2.fromAngle(random.nextFloat() * 2f * PI.toFloat(), RING_RADIUS * 0.75f)
      hazards += Hazard(HazardKind.BONE_RING, world.resolve(aim + off, 0.1f), RING_RADIUS, RING_LIFE, dmg, a.level)
    }
    a.sinceAction = 0f
  }

  /** A Combat Shrine's blessing: one prayer per shrine until the next zone reset. */
  internal fun pray(npc: Npc) {
    val kind = npc.shrine ?: return
    if (!usedShrines.add(npc.id)) return
    blessing = kind
    blessingTimer = blessingSeconds()
    effects += Fx(FxKind.SHRINE, npc.pos, 0f, 1.6f, 0.8f)
    cue(SoundCue.SHRINE)
    float(kind.displayName, npc.pos + Vec2(0f, -1.6f), FloatKind.INFO, 1.6f)
    events += GameEvent.Toast("${kind.displayName}: ${kind.description} for ${blessingSeconds().roundToInt()} s.")
  }

  /** How long a Combat Shrine blesses: Session 35's Shrine Duration (the Moon-Silk Cowl) draws it out. */
  fun blessingSeconds(): Float = Blessing.SECONDS * (1f + stats.shrineDurationPct / 100f)

  /**
   * Smashes every intact crate or barrel within [radius] + [BREAK_REACH] of [center] that no wall hides. Session 27: always
   * the full circle and generous, whatever the skill's own arc, so loot boxes never need careful aim.
   */
  private fun smash(center: Vec2, radius: Float) {
    for (b in world.breakables) {
      if (!b.broken && b.pos.dist(center) <= radius + BREAK_REACH + Breakable.RADIUS && world.lineOfSight(center, b.pos)) breakOpen(b)
    }
  }

  /** Session 27: the nearest intact crate or barrel in sight within [range]. */
  private fun nearestBreakable(range: Float): Breakable? =
    world.breakables.filter { !it.broken && it.pos.dist(pos) <= range && world.lineOfSight(pos, it.pos) }.minByOrNull { it.pos.dist(pos) }

  /** A crate or barrel bursts: usually some gold, sometimes an orb or a piece of gear at the area's level. */
  fun breakOpen(b: Breakable) {
    if (b.broken) return
    b.broken = true
    b.brokenAt = time
    effects += Fx(FxKind.SMASH, b.pos, 0f, 0.7f, 0.4f)
    cue(SoundCue.SPLINTER)
    val lvl = b.zone.levels.first + random.nextInt(b.zone.levels.last - b.zone.levels.first + 1)
    if (random.nextFloat() < BREAKABLE_GOLD_CHANCE) dropGold(1 + lvl + random.nextInt(lvl * 2 + 4), b.pos + Vec2(0.2f, 0.3f))
    if (random.nextFloat() < BREAKABLE_ORB_CHANCE * OrbCrafting.ORB_DROP_SCALE) dropOrb(OrbCrafting.randomOrb(loot), b.pos + Vec2(-0.3f, 0.2f))
    if (random.nextFloat() < BREAKABLE_ITEM_CHANCE) dropItem(loot.roll(itemLevel = DropTier.NORMAL.roll(b.zone.levels.last, levelRandom), areaLevel = b.zone.levels.last, magicFind = magicFind()), b.pos)
    // Session 12: every smashed crate is tallied, so the crate quest counts ones broken before it was taken.
    setHero(hero.copy(ledger = hero.ledger.onCrate(huntRegionOf(b.zone))))
    if (huntRegionOf(b.zone) == HuntRegion.BRIAR_HOLLOW) advanceSide { it.objective == SideObjective.CRATES }
  }

  /** The Foundry's slag pools burn whoever wades through them. */
  private fun updateSlag(dt: Float) {
    slagTick -= dt
    if (slagTick > 0f || heroDead || invulnTimer > 0f) return
    val r = visionRun
    if (r != null && zone == Zone.STAR_VISION) { // Session 77: a blueprint's pools, as hot for this level as the Foundry's are for its own
      if (world.visionExtras.slag.any { it.pos.dist(pos) < it.radius + HERO_RADIUS * 0.5f }) {
        slagTick = HAZARD_TICK
        val heat = CombatEngine.referenceHeroHp(r.plan.monsterLevel).toFloat() / CombatEngine.referenceHeroHp(Zone.COPPERMILL_FOUNDRY.levels.first)
        threatened("SLAG_POOL") { hurtHero(SLAG_DAMAGE * heat * HAZARD_TICK, null, r.plan.monsterLevel) }
      }
      return
    }
    if (zone != Zone.COPPERMILL_FOUNDRY) return
    if (world.slagPools.any { it.pos.dist(pos) < it.radius + HERO_RADIUS * 0.5f }) {
      slagTick = HAZARD_TICK
      threatened("SLAG_POOL") { hurtHero(SLAG_DAMAGE * HAZARD_TICK, null, Zone.COPPERMILL_FOUNDRY.levels.first) }
    }
  }
  private var slagTick = 0f

  /** Session 77: a blueprint's wells, fissures and vents gather and burst in turn, like Act IV's. */
  private var ventTimers = FloatArray(0)
  private fun updateVents(dt: Float) {
    val r = visionRun ?: return
    if (zone != Zone.STAR_VISION) return
    world.visionExtras.vents.forEachIndexed { i, v ->
      ventTimers[i] -= dt
      if (ventTimers[i] > 0f) return@forEachIndexed
      ventTimers[i] += VENT_PERIOD
      if (heroDead || v.pos.dist(pos) > StarfallSanctum.WELL_EARSHOT) return@forEachIndexed
      val level = r.plan.monsterLevel
      hazards += Hazard(v.kind, v.pos, v.radius, StarfallSanctum.WELL_FUSE + BLOOM_AFTER, CombatEngine.referenceHeroHp(level) * CombatEngine.ASTRAL_WELL_SHARE, level, v.angle)
    }
  }

  private fun chestLevel(z: Zone): Int = if (huntRegionOf(z) == HuntRegion.BRIAR_HOLLOW && !z.isCellar) 4 else (z.levels.first + z.levels.last) / 2

  /** Session 50: a chest's gear rolls like a champion's, under its zone's ceiling. */
  private fun chestItemLevel(z: Zone): Int = DropTier.ELITE.roll(z.levels.last, levelRandom)

  private fun openChest(npc: Npc) {
    if (!openedChests.add(npc.id)) return
    val z = world.zoneAt(npc.pos)
    mapOfChest(z)?.let { return openVisionChest(npc, it) }
    val lvl = chestLevel(z)
    val at = npc.pos + Vec2(0f, 0.9f)
    repeat(OrbCrafting.scaledCount(loot, 1 + random.nextInt(2), atLeast = 1)) { i -> dropOrb(campaignOrb(z), at + Vec2(-0.6f + i * 1.2f, 0.2f)) }
    dropGold(if (huntRegionOf(z) == HuntRegion.BRIAR_HOLLOW) 8 + random.nextInt(15) else lvl * 3 + random.nextInt(lvl * 4), at + Vec2(0f, 0.5f))
    dropUnmaking(OrbCrafting.UNMAKING_CHEST, at + Vec2(-0.2f, 0.7f))
    // Session 29: a cellar's chest, with champions standing over it, is never without gear.
    if (random.nextFloat() < 0.5f || world.cellars.any { it.zone == z }) dropItem(loot.roll(itemLevel = chestItemLevel(z), areaLevel = z.levels.last, minRarity = Rarity.MAGIC, magicFind = magicFind()), at + Vec2(0.7f, 0.6f))
    world.cellars.firstOrNull { it.zone == z }?.let { dropCellarHoard(it, lvl, at) }
    effects += Fx(FxKind.HEAL, npc.pos, 0f, 1.0f, 0.5f)
    float("Treasure!", npc.pos + Vec2(0f, -1.2f), FloatKind.GOLD, 1.2f)
  }

  private fun mapOfChest(z: Zone): VisionRun? = if (z == Zone.STAR_VISION) visionRun else null

  /** Session 77: a chest a blueprint stands in a Vision: an orb or two, gold, and half the time something Magic or better at the Vision's own level. */
  private fun openVisionChest(npc: Npc, r: VisionRun) {
    val at = npc.pos + Vec2(0f, 0.9f)
    val lvl = r.plan.monsterLevel
    repeat(OrbCrafting.scaledCount(loot, 1 + random.nextInt(2), atLeast = 1)) { i -> dropOrb(OrbCrafting.randomOrb(loot), at + Vec2(-0.6f + i * 1.2f, 0.2f)) }
    dropGold(lvl * 3 + random.nextInt(lvl * 4), at + Vec2(0f, 0.5f))
    if (random.nextFloat() < 0.5f) {
      val level = DropTier.ELITE.roll(r.plan.itemLevel, levelRandom).coerceAtLeast(r.plan.itemFloor)
      dropItem(loot.roll(itemLevel = level, areaLevel = r.plan.itemLevel, minRarity = Rarity.MAGIC, magicFind = magicFind()), at + Vec2(0.7f, 0.6f))
    }
    effects += Fx(FxKind.HEAL, npc.pos, 0f, 1.0f, 0.5f)
    float("Treasure!", npc.pos + Vec2(0f, -1.2f), FloatKind.GOLD, 1.2f)
  }

  /**
   * Session 39: the rest of a side cellar's back-vault hoard: a Rare+ piece (with the cellar's +25% magic find), 1–2 more orbs and Forge
   * Shards; a Trial Gauntlet cellar's vault holds a second Rare+ and one orb more.
   */
  private fun dropCellarHoard(c: Cellar, lvl: Int, at: Vec2) {
    val mf = magicFind() + CELLAR_MAGIC_FIND
    dropItem(loot.roll(itemLevel = chestItemLevel(c.zone), areaLevel = c.zone.levels.last, minRarity = Rarity.RARE, magicFind = mf), at + Vec2(-0.8f, 0.7f))
    val trial = world.isTrial(c)
    repeat(1 + random.nextInt(2) + (if (trial) 1 else 0)) { i -> dropOrb(campaignOrb(c.zone), at + Vec2(-1.2f + i * 0.8f, 1.4f)) }
    dropShards(2 + lvl / 3 + random.nextInt(4), at + Vec2(1.2f, 1.2f))
    if (trial) {
      dropItem(loot.roll(itemLevel = chestItemLevel(c.zone), areaLevel = c.zone.levels.last, minRarity = Rarity.RARE, magicFind = mf + 15), at + Vec2(1.0f, -0.3f))
      float("Trial Hoard!", at + Vec2(0f, -1.6f), FloatKind.GOLD, 1.6f)
    }
  }

  /**
   * Session 39: how a normal creature's gear, orb and Set odds are scaled: ×[CELLAR_DROP_SCALE] in a side cellar, ×[MAIN_PATH_DROP_SCALE]
   * for the common creatures everywhere else outside the Rifts. Champions' own odds and bosses are not trimmed.
   */
  fun dropScale(e: Enemy): Float = when {
    e.inCellar -> CELLAR_DROP_SCALE
    e.rift || e.isChampion || e.type.isBoss -> 1f
    else -> MAIN_PATH_DROP_SCALE
  }

  /** Tests: set the hero down at [at] (pushed clear of walls), as a warp would. */
  internal fun placeHero(at: Vec2) = teleport(at)

  private fun teleport(to: Vec2, sound: SoundCue = SoundCue.PORTAL) {
    val fromLair = world.lairAt(pos)
    val fromRift = zone == Zone.SHATTERED_RIFT && world.zoneAt(to) != Zone.SHATTERED_RIFT
    pos = world.resolve(to, HERO_RADIUS)
    trapFrom = pos
    steady()
    if (fromRift && riftRun != null) collapseRift(null)
    if (visionRun != null && zone == Zone.STAR_VISION && world.zoneAt(to) != Zone.STAR_VISION) collapseVision()
    if (fromLair != null && world.zoneAt(pos) != fromLair.zone) resetLair(fromLair)
    dashTimer = 0f
    leaping = false
    cycloneTimer = 0f
    clearEmbers()
    projectiles.clear()
    hexFields.clear()
    wards.clear()
    smokes.clear()
    snares.clear()
    shades.clear()
    hazards.clear()
    domeTimer = 0f
    effects += Fx(FxKind.BLINK, pos, facing, 1f, 0.4f)
    cue(sound)
    val z = world.zoneAt(pos)
    if (z != zone) enterZone(z)
  }

  private fun pickUp(drop: LootDrop) {
    val item = drop.item ?: return
    val next = hero.addToBag(item)
    if (next == null) {
      events += GameEvent.Toast("Your bag is full: sell, salvage or stash something first.")
      return
    }
    drops.remove(drop)
    setHero(next)
    events += GameEvent.LootPicked(item)
    cue(if (item.rarity >= Rarity.RARE) SoundCue.LOOT else SoundCue.COIN)
  }

  // =====================================================================================
  // Session 13: the Shattered Crown Rifts
  // =====================================================================================

  /** The Rift being run: its plan and layout, the progress toward its Guardian, and how that fight went. */
  open class RiftRun(val plan: RiftPlan, val layout: RiftLayout, val goal: Int) {
    var points = 0
    var guardianSpawned = false
    var guardianSlain = false
    /** 0..100 toward the Guardian. */
    val progressPct: Int get() = (points * 100 / goal.coerceAtLeast(1)).coerceIn(0, 100)
  }

  /** The open Rift (null when none is). */
  var riftRun: RiftRun? = null
    private set
  /** The Rift the Rift Stone is offering next (rolled when its menu opens or the tier changes). */
  var riftPlan: RiftPlan? = null
    private set

  /** Rolls a fresh offer at [tier] (clamped to the free tiers the hero has opened), putting any Crest aside. */
  fun planRift(tier: Int): RiftPlan = Rifts.roll(tier.coerceIn(1, Rifts.freeTier(hero)), riftRandom).copy(itemCeiling = hero.itemCeiling).also { riftPlan = it }

  /** Session 15: the player picked [tier] at the Rift Stone: roll it and remember it on the hero (saved per character). */
  fun selectRiftTier(tier: Int): RiftPlan {
    val plan = planRift(tier)
    setHero(Rifts.select(hero, plan.tier))
    return plan
  }

  /** Session 55: sets the bagged Rift Crest [itemId] in the Rift Stone's altar: the offer becomes its Rift. Nothing is used up until it opens. */
  fun insertCrest(itemId: Long): Boolean {
    val item = hero.bag.firstOrNull { it.id == itemId }
    Rifts.crestBlocker(hero, item, empower = false)?.let { events += GameEvent.Toast(it); return false }
    riftPlan = Rifts.fromCrest(item!!, hero.itemCeiling, riftRandom.nextLong())
    return true
  }

  /** Session 97: three of the bagged Crests of [tier] become one of the next. The altar holds the new one if one of the three lay in it. */
  fun combineCrests(tier: Int): Item? {
    if (heroDead || !nearRiftStone() || !Rifts.pastGate(hero) || MapSynthesis.crests(hero, tier) == null) return null
    val (next, made) = MapSynthesis.combineCrests(hero, tier, loot.reserveId())!!
    setHero(next)
    riftPlan?.let { p -> if (p.crest != null && hero.bag.none { it.id == p.crestId }) insertCrest(made.id) }
    cue(SoundCue.LOOT)
    return made
  }

  fun nearRiftStone(): Boolean = world.riftStones.any { it.dist(pos) < TALK_RADIUS + 0.3f }

  /**
   * Opens the offered Rift (optionally Empowered for [Rifts.EMPOWER_COST] shards: one more modifier, better Relic
   * and orb drops) and steps the hero into it. Needs a woken Rift Stone ([Rifts.unlocked]) underfoot. Session 55: Tiers 5–15
   * use up the Crest in the altar.
   */
  fun openRift(empower: Boolean = false): Boolean {
    if (heroDead || riftRun != null) return false
    if (!nearRiftStone()) {
      events += GameEvent.Toast("Stand by a Rift Stone to open a Rift, in Oakhaven Watch or the Astronomer's Lee.")
      return false
    }
    var offer = riftPlan ?: planRift(Rifts.defaultTier(hero))
    val crest = if (offer.crest == null) null else hero.bag.firstOrNull { it.id == offer.crestId }
    (if (offer.crest == null) Rifts.blocker(hero, offer.tier, empower) else Rifts.crestBlocker(hero, crest, empower))?.let {
      events += GameEvent.Toast(it)
      if (offer.crest != null && crest == null) planRift(Rifts.defaultTier(hero))
      return false
    }
    // As the Crest is now, whatever was worked into it since it was set.
    if (crest != null) offer = Rifts.fromCrest(crest, hero.itemCeiling, offer.seed) ?: offer
    var plan = offer
    if (empower) {
      plan = Rifts.empower(plan, riftRandom)
      setHero(hero.copy(forgeShards = hero.forgeShards - Rifts.EMPOWER_COST))
    }
    setHero((if (crest != null) hero.copy(bag = hero.bag.filterNot { it.id == crest.id }) else Rifts.select(hero, plan.tier)).let { it.copy(rift = it.rift.copy(entered = true)) })
    val layout = RiftGen.generate(plan.seed, World.RIFT_X.toInt())
    // Session 74: the same random chambers and corridors, worn into hollows and bends.
    world.buildRift(layout.rooms, plan.biome, OrganicGen.rift(layout, plan.seed, World.RIFT_X.toInt(), World.RIFT_W.toInt(), World.CLASSIC_H.toInt()))
    fogs.remove(world.riftBox)
    val goal = spawnRiftPacks(plan, layout)
    mapHome = Waystone.hub(zone.actTab)
    riftRun = RiftRun(plan, layout, goal)
    riftPlan = null
    world.setRiftExits(layout.entrance + Vec2(-1.8f, 0f), null)
    teleport(layout.entrance + Vec2(0.6f, 0f))
    effects += Fx(FxKind.RIFT_BURST, pos, 0f, 2.4f, 0.9f)
    events += GameEvent.Banner(
      "Rift Tier ${plan.tier} · ${plan.biome.displayName}",
      (if (plan.empowered) "Empowered · " else "") + plan.modifiers.joinToString(" · ") { if (plan.crest == null) it.label else it.shortAt(plan.power) }.ifEmpty { "No modifiers" },
    )
    return true
  }

  /** The creatures a Rift of [biome] is filled with, and its Guardian. */
  private fun riftCreatures(biome: RiftBiome): List<EnemyType> = when (biome) {
    RiftBiome.THORNWILD -> listOf(EnemyType.FEN_LURKER, EnemyType.BOG_SPITTER, EnemyType.RUIN_TUSKER, EnemyType.BRIAR_RAT)
    RiftBiome.BONECRYPT -> listOf(EnemyType.ABBEY_RAT_KNIGHT, EnemyType.CANDLE_WRAITH, EnemyType.STONE_GARGOYLE)
    RiftBiome.COGFORGE -> listOf(EnemyType.CLOCKWORK_SAPPER, EnemyType.CINDER_ELEMENTAL, EnemyType.BRASS_AUTOMATON)
    RiftBiome.BLIGHTROAD -> listOf(EnemyType.HEDGE_KNIGHT, EnemyType.OWL_MAGUS, EnemyType.DREAD_BADGER)
  }

  fun guardianType(biome: RiftBiome): EnemyType = when (biome) {
    RiftBiome.THORNWILD -> EnemyType.GRIMFANG
    RiftBiome.BONECRYPT -> EnemyType.ABBOT_HOLLOWBONE
    RiftBiome.COGFORGE -> EnemyType.FOREMAN_IRONWHISKER
    RiftBiome.BLIGHTROAD -> EnemyType.INQUISITOR_VANE
  }

  /**
   * Fills every chamber but the first with a pack (3–5 creatures, +35% with Pack Size), some of them Magic packs
   * or led by a Named Rare (with one more modifier under Extra Champion Modifiers). Each biome's table HP and
   * damage are normalised to the Highroad's, then put on the Rift level's curve. Returns the progress goal:
   * [RIFT_GOAL_SHARE] of everything spawned, so a Rift never needs a full clear.
   */
  private fun spawnRiftPacks(plan: RiftPlan, layout: RiftLayout): Int =
    spawnPacks(riftPool, riftCreatures(plan.biome), plan, layout.packRooms.map(layout::center), riftRandom, { riftRandom }) { i, turn, reach ->
      val room = layout.packRooms[i]
      val off = Vec2.fromAngle(turn * 2f * PI.toFloat(), 1.3f + reach * 2.1f)
      Vec2(off.x.coerceIn(-(room[2] - room[0]) / 2f + 1f, (room[2] - room[0]) / 2f - 1f), off.y.coerceIn(-(room[3] - room[1]) / 2f + 1f, (room[3] - room[1]) / 2f - 1f))
    }

  /**
   * A pack at each of [camps], drawn from [pool] and rolled by [plan]. [rolls] is the stream pack i's creatures are drawn from (Session 100: a Vision's own, [VisionCast.rolls]), [ranks] the one that
   * makes it a champion pack or not, and [stand] puts a creature at two draws' angle and distance from the middle of camp i. Session 77: a
   * blueprint's [orders] say, camp by camp, what may stand there, how many and of what rank, where they say anything. Session 97: the [extra] champion packs of a
   * Bramble-Wax Seal come first, so there are always creatures left for them.
   */
  private fun spawnPacks(pool: List<Enemy>, types: List<EnemyType>, plan: RiftPlan, camps: List<Vec2>, ranks: Random, rolls: (Int) -> Random, orders: List<VisionBlueprint.Pack> = emptyList(), extra: List<Vec2> = emptyList(), stand: (Int, Float, Float) -> Vec2): Int {
    pool.forEach { it.promote(MonsterRank.NORMAL); dormant(it) }
    fun hpMul(types: List<EnemyType>) = RIFT_REF_HP / types.map { it.baseHp }.average().toFloat() * plan.mult(RiftModifier.MONSTER_LIFE, RiftModifier.LIFE_MULT)
    fun dmgMul(types: List<EnemyType>) = RIFT_REF_DAMAGE / types.map { it.baseDamage }.average().toFloat() *
      plan.mult(RiftModifier.MONSTER_DAMAGE, RiftModifier.DAMAGE_MULT)
    val speed = plan.mult(RiftModifier.MONSTER_SPEED, RiftModifier.SPEED_MULT)
    val extraMod = if (plan.has(RiftModifier.CHAMPION_MODS)) 1 else 0
    val pressure = MapPressure.of(plan)
    var next = 0
    var total = 0
    for ((at, c) in (extra + camps).withIndex()) {
      val camp = at - extra.size
      val order = orders.getOrNull(camp)
      val kinds = order?.creatures?.ifEmpty { null } ?: types
      val hpMul = hpMul(kinds)
      val dmgMul = dmgMul(kinds)
      val own = rolls(camp)
      val base = (3 + own.nextInt(3)).let { order?.size ?: it }
      val more = plan.packPct
      // Session 96: the Star Chart's own few percent are a chance at one more creature, for rounding would swallow them.
      val stars = if (plan.lens != null) starBonus.packPct else 0f
      val size = (if (more > 0) (base * (100 + more) / 100f).roundToInt() else base) + (if (stars > 0f && chartRandom.nextFloat() < base * stars / 100f) 1 else 0)
      val roll = ranks.nextFloat()
      val rank = if (camp < 0) PackRank.MAGIC else order?.rank ?: PackRank.ANY
      val rare = if (rank == PackRank.ANY) roll < RIFT_RARE_PACK else rank == PackRank.RARE
      val magic = if (rank == PackRank.ANY) !rare && roll < RIFT_RARE_PACK + RIFT_MAGIC_PACK else rank == PackRank.MAGIC
      val packMods = Champions.rollMods(championRandom, 1 + extraMod)
      for (i in 0 until size) {
        if (next >= pool.size) break
        val e = pool[next++]
        e.type = kinds[own.nextInt(kinds.size)]
        val off = if (i == 0) Vec2.ZERO else stand(camp, own.nextFloat(), own.nextFloat())
        e.home = (c + off).let { if (plan.lens != null) world.campSpot(it, e.type.radius) else world.openSpot(it, e.type.radius) }
        e.riftLevel = plan.monsterLevel
        e.pressure = pressure
        e.riftHpMul = hpMul
        e.riftDamageMul = dmgMul
        e.riftSpeedMul = speed
        e.reset()
        when {
          rare && i == 0 -> {
            val mods = Champions.rollMods(championRandom, 2 + championRandom.nextInt(2) + extraMod)
            e.promote(MonsterRank.RARE, mods, Champions.rareName(championRandom, mods))
            e.riftPoints = RIFT_RARE_POINTS
          }
          rare || magic -> {
            e.promote(MonsterRank.MAGIC, packMods)
            e.riftPoints = RIFT_MAGIC_POINTS
          }
          else -> {
            e.promote(MonsterRank.NORMAL)
            e.riftPoints = RIFT_NORMAL_POINTS
          }
        }
        total += e.riftPoints
      }
    }
    return ceil(total * RIFT_GOAL_SHARE).toInt().coerceAtLeast(1)
  }

  /** Raises the Guardian beside the hero once the Rift's progress is full. */
  private fun updateRift() {
    val r = riftRun ?: return
    if (!r.guardianSpawned && r.points >= r.goal && zone == Zone.SHATTERED_RIFT && !heroDead) spawnGuardian(r)
  }

  /**
   * The Rift Guardian: [guardianType]'s boss, empowered to the Rift's level ([RIFT_GUARDIAN_HP] / [RIFT_GUARDIAN_DAMAGE]
   * table values, +[RIFT_GUARDIAN_TIER_HP] HP per tier above 1), stepping out of the air about 4.5 tiles from the hero.
   */
  private fun spawnGuardian(r: RiftRun) {
    r.guardianSpawned = true
    val g = riftGuardian
    sizeGuardian(g, guardianType(r.plan.biome), r.plan)
    var spot = pos
    for (i in 0 until 16) {
      val p = pos + Vec2.fromAngle(facing + i * (2f * PI.toFloat() / 16f), 4.5f)
      if (!world.isSolidAt(p) && world.lineOfSight(pos, p)) { spot = p; break }
    }
    g.home = world.resolve(spot, g.type.radius)
    g.reset()
    g.promote(MonsterRank.NORMAL, emptyList(), "Rift Guardian · ${g.type.displayName.substringBefore(" the ")}")
    g.state = AiState.CHASE
    g.specialTimer = 2.5f
    effects += Fx(FxKind.RIFT_BURST, g.pos, 0f, 2.8f, 0.9f)
    float("The Rift Guardian emerges!", g.pos + Vec2(0f, -2.6f), FloatKind.INFO, 1.8f)
    events += GameEvent.Banner("The Rift Guardian emerges", "${g.type.displayName} · Rift Tier ${r.plan.tier}")
  }

  /** [g] as a [type] of [plan]'s tier: every boss of a tier is as tough and hits as hard as the next, whatever its table says. */
  private fun sizeGuardian(g: Enemy, type: EnemyType, plan: RiftPlan) {
    g.type = type
    g.riftLevel = plan.monsterLevel
    g.pressure = MapPressure.guardian(plan)
    val life = plan.mult(RiftModifier.MONSTER_LIFE, RiftModifier.LIFE_MULT)
    g.riftHpMul = RIFT_GUARDIAN_HP / type.baseHp * (1f + RIFT_GUARDIAN_TIER_HP * (plan.tier - 1)) * life
    g.riftDamageMul = RIFT_GUARDIAN_DAMAGE / type.baseDamage * plan.mult(RiftModifier.MONSTER_DAMAGE, RiftModifier.DAMAGE_MULT)
    g.riftSpeedMul = plan.mult(RiftModifier.MONSTER_SPEED, RiftModifier.SPEED_MULT)
  }

  /** A Rift creature (Session 74: or a Vision's) falls: progress, XP, loot at the Rift's item level, and (the Guardian) the Rift's prize. */
  private fun killRiftCreature(e: Enemy, xp: Int) {
    setHero(hero.copy(flask = hero.flask.onKill(boss = e.riftGuardian, max = hero.maxFlask), ledger = hero.ledger.onRiftKill(e.type.name)))
    gainXp(xp)
    val r = mapOf(e) ?: return
    val vision = r as? VisionRun
    val mf = magicFind()
    val stock = Rifts.materialScale(r.plan.tier)
    if (e.riftGuardian) {
      r.guardianSlain = true
      dismissVaneSummons()
      if (vision != null) dismissSwarm()
      dropGuardianLoot(e, r, mf)
      if (vision != null) return if (Apex.isApex(r.plan)) conquerApex(e, vision) else lightStar(e, vision)
      dropLens(if (hero.chart.cleared == 0 && hero.bag.none { it.lens != null }) 1f else StarLenses.chance(StarLenses.RIFT_GUARDIAN_CHANCE, r.plan, mapBonus), r.plan, e.pos + Vec2(0f, 2.8f))
      setHero(Rifts.complete(hero, r.plan.tier, r.plan.empowered))
      world.setRiftExits(r.layout.entrance + Vec2(-1.8f, 0f), portalSpot(e.pos))
      events += GameEvent.BossSlain(e.type)
      cue(SoundCue.BOSS_DOWN)
      events += GameEvent.Banner(
        "Rift Tier ${r.plan.tier} closed!",
        (if (r.plan.tier == Rifts.GATE_TIER && Rifts.pastGate(hero)) "Higher tiers need a Rift Crest · " else "") + "a portal home shimmers",
      )
      return
    }
    r.points += e.riftPoints
    val juice = r.plan.juice
    val qty = (if (vision != null) starBonus.quantityScale else Rifts.masteryQuantity(hero)) * juice.quantityScale
    val orbs = if (vision != null) starBonus.quantityScale else 1f // Session 96
    if (r.plan.has(RiftModifier.SPORE_MINES)) {
      hazards += Hazard(
        HazardKind.SPORE_BLOOM, e.pos, MINE_RADIUS, MINE_FUSE + BLOOM_AFTER, CombatEngine.referenceHeroHp(e.level) * RiftModifier.MINE_SHARE, e.level,
      )
    }
    when (e.rank) {
      MonsterRank.RARE -> {
        repeat(riftMaterials(r, OrbCrafting.scaledCount(loot, 1 + random.nextInt(2), atLeast = 1))) { riftOrb(r, e.pos + Vec2(-0.5f + it, -0.5f), champion = true) }
        if (OrbCrafting.trophyExalt(loot, boss = false, scale = OrbCrafting.exaltScale(r.plan)) && riftMaterials(r, 1) > 0) dropOrb(CraftOrb.EXALT, e.pos + Vec2(0.9f, -0.6f))
        dropUnmaking(OrbCrafting.UNMAKING_RARE * stock, e.pos + Vec2(0f, -0.9f))
        dropItem(loot.rollBase(dropLevel(e)), e.pos + Vec2(-0.7f, 0.5f))
        dropItem(spoils(e, minRarity = Rarity.MAGIC, magicFind = 15 + mf), e.pos + Vec2(0.7f, 0.5f))
        if (vision == null && r.plan.tier >= LootGenerator.RIFT_BASE_TIER && riftBaseRandom.nextFloat() < RIFT_BASE_NAMED_CHANCE) dropRiftBase(e, e.pos + Vec2(0f, 1.0f))
        if (vision == null) dropCrest(RiftCrests.namedChance(r.plan, mapBonus), e.pos + Vec2(0f, 1.4f)) { RiftCrests.riftTier(r.plan, crestRandom) }
        else dropCrest(StarLenses.crestChance(StarLenses.CREST_NAMED_CHANCE, r.plan, mapBonus), e.pos + Vec2(0f, 1.4f)) { StarLenses.crestTier(r.plan, crestRandom) }
        dropSet(e, setChance(RIFT_RARE_SET_CHANCE, r.plan, prized = true), e.pos + Vec2(0f, -1.6f))
        dropLens(StarLenses.chance(StarLenses.NAMED_CHANCE, r.plan, mapBonus), r.plan, e.pos + Vec2(0f, 1.9f))
        dropOffering(StarOffering.namedChance(r.plan, mapBonus), e.pos + Vec2(0f, -2.2f))
        events += GameEvent.ChampionSlain(e.displayName)
      }
      MonsterRank.MAGIC -> {
        if (random.nextFloat() < MAGIC_ORB_CHANCE * OrbCrafting.ORB_DROP_SCALE * stock * juice.quantityScale * orbs) riftOrb(r, e.pos + Vec2(0.5f, -0.3f), champion = true)
        dropUnmaking(OrbCrafting.UNMAKING_MAGIC * stock, e.pos + Vec2(0f, -0.9f))
        if (random.nextFloat() < MAGIC_BASE_CHANCE * qty) dropItem(loot.rollBase(dropLevel(e)), e.pos + Vec2(-0.5f, -0.3f))
        dropSet(e, setChance(RIFT_MAGIC_SET_CHANCE, r.plan), e.pos + Vec2(0f, 0.7f))
      }
      MonsterRank.NORMAL -> {
        if (random.nextFloat() < e.type.lootChance * LootGenerator.CREATURE_DROP_RATE * RIFT_DROP_BONUS * qty * itemQuantity()) {
          dropItem(spoils(e, magicFind = mf), e.pos)
        }
        if (random.nextFloat() < RIFT_ORB_CHANCE * OrbCrafting.ORB_DROP_SCALE * stock * juice.quantityScale * orbs) riftOrb(r, e.pos + Vec2(0.3f, -0.4f))
      }
    }
    if (random.nextFloat() < 0.5f) dropGold(e.level + random.nextInt(e.level * 2), e.pos + Vec2(0.4f, 0.3f))
    if (random.nextFloat() < CRYPT_SHARD_CHANCE) dropRiftShards(r, masteryScaled(1 + e.level / 6 + random.nextInt(3), qty), e.pos + Vec2(-0.4f, 0.3f))
  }

  /** Session 50: [n] orbs or shards after the early tiers' cut ([Rifts.materialScale]), the odd fraction rolled for; never fewer than [atLeast]. */
  private fun riftMaterials(r: RiftRun, n: Int, atLeast: Int = 0): Int {
    val scale = Rifts.materialScale(r.plan.tier)
    if (scale >= 1f) return n
    val want = n * scale
    val whole = want.toInt()
    return (whole + (if (materialRandom.nextFloat() < want - whole) 1 else 0)).coerceAtLeast(atLeast)
  }

  private fun dropRiftShards(r: RiftRun, n: Int, at: Vec2) {
    val left = riftMaterials(r, if (StarOffering.OWL_INCENSE in r.plan.offerings) (n * StarOffering.INCENSE_SHARDS).roundToInt() else n)
    if (left > 0) dropShards(left, at)
  }

  /** [n] scaled by the Rift Mastery quantity [qty] (Session 15), rounded, never below [n]. */
  private fun masteryScaled(n: Int, qty: Float): Int = (n * qty).roundToInt().coerceAtLeast(n)

  /**
   * A Rift orb: a plain weighted orb (Session 20: Regal-weighted [OrbCrafting.riftChampionOrb] for a [champion]), or
   * in an Empowered Rift half the time one of the boosted endgame orbs.
   */
  private fun riftOrb(r: RiftRun, at: Vec2, champion: Boolean = false) {
    val orb = when {
      r.plan.empowered && random.nextBoolean() -> OrbCrafting.boostedOrb(loot)
      champion -> OrbCrafting.riftChampionOrb(loot)
      else -> OrbCrafting.randomOrb(loot)
    }
    dropOrb(orb, at)
  }

  /**
   * The Guardian's hoard: a Rare+ and a Magic+ on the boss curve under the Rift's item level, boosted
   * odds at a Relic and at a parody Relic, boosted endgame orbs (Moonstone, Chaos, Exalt), gold and shards.
   * Empowered Rifts raise every one of those odds.
   */
  private fun dropGuardianLoot(e: Enemy, r: RiftRun, mf: Int) {
    val stock = Rifts.materialScale(r.plan.tier)
    val emp = r.plan.empowered
    val at = e.pos
    val vision = r is VisionRun
    val qty = (if (vision) starBonus.quantityScale else Rifts.masteryQuantity(hero)) * r.plan.juice.quantityScale
    dropItem(spoils(e, minRarity = Rarity.RARE, magicFind = 40 + mf), at + Vec2(-0.8f, 0.2f))
    dropItem(spoils(e, minRarity = Rarity.MAGIC, magicFind = 20 + mf), at + Vec2(0.8f, 0.3f))
    val apex = if (Apex.isApex(r.plan)) Apex.UNIQUE_SCALE else 1f // Session 103
    if (random.nextFloat() < guardianRelicChance(r.plan) * apex) dropItem(spoils(e, minRarity = Rarity.RELIC), at + Vec2(0f, -0.9f))
    // Session 56: a second try for a Unique (it was a parody Relic of any level), like the first out of what Rifts favour at this item level.
    if (random.nextFloat() < guardianUniqueChance(r.plan) * apex) dropItem(spoils(e, minRarity = Rarity.RELIC), at + Vec2(-1.2f, -0.6f))
    dropSet(e, setChance(GUARDIAN_SET_CHANCE + (if (emp) EMPOWER_SET_BONUS else 0f), r.plan, prized = true), at + Vec2(1.2f, -0.6f))
    // Session 15 Rift Mastery Bonus: its share of an extra Magic+ item (a full one past +100%), more orbs and shards.
    // Session 55: a Crest's item quantity adds to it, and can be worth several.
    var extra = qty - 1f
    var spot = 0
    do {
      if (random.nextFloat() < extra) dropItem(spoils(e, minRarity = Rarity.MAGIC, magicFind = 20 + mf), at + Vec2(0.7f * spot++, 1.9f))
      extra -= 1f
    } while (extra > 0f)
    val orbs = masteryScaled((2 + r.plan.tier / 3).coerceAtMost(6) + (if (emp) 1 else 0), qty)
    repeat(riftMaterials(r, orbs)) { dropOrb(OrbCrafting.boostedOrb(loot), at + Vec2(-1.5f + it % 6 * 0.6f, 1.4f + it / 6 * 0.35f)) }
    // Session 20: guaranteed Oak-Galls of Regal (1–2, Empowered 2–3, +1 per 10 tiers). Session 50: an early tier's cut never takes the guaranteed ones.
    repeat(riftMaterials(r, OrbCrafting.guardianRegals(loot, r.plan.tier, emp), atLeast = if (emp) 2 else 1)) { dropOrb(CraftOrb.REGAL, at + Vec2(-1.2f + it * 0.6f, 2.2f)) }
    if (random.nextFloat() < (GUARDIAN_MOONSTONE + (if (emp) EMPOWER_ORB_BONUS else 0f)) * stock) dropOrb(CraftOrb.MOONSTONE, at + Vec2(1.5f, 1.0f))
    // Session 55: from Tier 3 up the Thistles of Chaos come steadily, to work Rift Crests with.
    if (random.nextFloat() < (if (r.plan.tier >= STEADY_CHAOS_TIER) STEADY_CHAOS else GUARDIAN_CHAOS * stock) + (if (emp) EMPOWER_ORB_BONUS else 0f) * stock) dropOrb(CraftOrb.CHAOS, at + Vec2(1.8f, 0.2f))
    if (random.nextFloat() < OrbCrafting.guardianExaltChance(r.plan)) dropOrb(CraftOrb.EXALT, at + Vec2(-1.8f, 0.2f))
    dropUnmaking((OrbCrafting.UNMAKING_GUARDIAN + (if (emp) EMPOWER_ORB_BONUS else 0f)) * stock, at + Vec2(-1.5f, 1.0f))
    dropGold(e.level * 14 + random.nextInt(e.level * 8), at + Vec2(0f, 1.0f))
    dropRiftShards(r, masteryScaled(6 + r.plan.tier * 2 + random.nextInt(6), qty), at + Vec2(0.5f, -0.4f))
    // Session 39: from Tier 5, a chance at one of the three Rift Bases (rolled on its own stream, after everything else).
    if (!vision && r.plan.tier >= LootGenerator.RIFT_BASE_TIER && riftBaseRandom.nextFloat() < riftBaseChance(r.plan)) dropRiftBase(e, at + Vec2(1.9f, 1.7f))
    dropRune(e, CrownRunes.guardianChance(r.plan), prime = r.plan.tier > Rifts.GATE_TIER, at + Vec2(-1.9f, 1.7f))
    if (vision) dropCrest(StarLenses.crestChance(StarLenses.CREST_CHANCE, r.plan, mapBonus), at + Vec2(1.9f, -0.9f)) { StarLenses.crestTier(r.plan, crestRandom) }
    else dropCrest(RiftCrests.guardianChance(r.plan, mapBonus), at + Vec2(1.9f, -0.9f)) { RiftCrests.riftTier(r.plan, crestRandom) }
    // Session 97: a Star-Offering, and what the ones burned for this Vision promised.
    dropOffering(StarOffering.guardianChance(r.plan, mapBonus), at + Vec2(-1.9f, -1.0f))
    if (StarOffering.GILDED_ACORN in r.plan.offerings) dropItem(spoils(e, minRarity = Rarity.RARE, magicFind = 40 + mf), at + Vec2(0f, -1.9f))
    if (StarOffering.STARLIGHT_COMPASS in r.plan.offerings) dropOrb(OrbCrafting.boostedOrb(loot), at + Vec2(-2.1f, 1.0f))
    dropStarfall(Starfall.guardianChance(r.plan), at + Vec2(1.2f, -1.6f))
  }

  /** Session 98: an Orb of Starfall at [chance], on its own stream; none before the Astrolabe wakes. */
  private fun dropStarfall(chance: Float, at: Vec2) {
    if (StarChart.awake(hero) && sealRandom.nextFloat() < chance) dropOrb(CraftOrb.STARFALL, at)
  }

  /** Session 103: an Apex Star-Key at [chance], on its own stream; none before the Astrolabe wakes. */
  private fun dropApexKey(chance: Float, at: Vec2) {
    if (chance <= 0f || !StarChart.awake(hero) || apexRandom.nextFloat() >= chance) return
    val drop = LootDrop(nextDropId++, at, null, apexKey = true)
    drops += drop
    announceChase(drop)
  }

  /** Session 54: [e]'s Crown-Rune, at [chance]: rolled on its own stream after everything else, on the boss curve under the usual ceilings. */
  private fun dropRune(e: Enemy, chance: Float, prime: Boolean, at: Vec2) {
    if (runeRandom.nextFloat() >= chance) return
    val item = CrownRunes.rollDrop(minOf(dropLevel(e, runeRandom), hero.itemCeiling), prime, loot.reserveId(), runeRandom)
    dropItem(item, at)
  }

  /** Session 75: a piece of a Set at [chance], on its own stream: the endgame's sets come mostly this way. */
  private fun dropSet(e: Enemy, chance: Float, at: Vec2) {
    if (setRandom.nextFloat() >= chance) return
    val table = LootGenerator(setRandom, loot.reserveId()).also { it.ceiling = hero.itemCeiling }
    dropItem(table.rollSetItem(dropLevel(e, setRandom), heroClass = hero.heroClass), at)
  }

  /** [base], raised by the item quantity the open map's modifiers pay, and doubled by Owl-Feather Incense for a Guardian or a Named Rare ([prized]). */
  private fun setChance(base: Float, plan: RiftPlan, prized: Boolean = false): Float =
    (base * plan.juice.quantityScale * (if (prized && StarOffering.OWL_INCENSE in plan.offerings) StarOffering.INCENSE_SCALE else 1f)).coerceAtMost(MAX_SET_CHANCE)

  /** Session 97: a Star-Offering at [chance], on its own stream; none before the Astrolabe wakes. */
  private fun dropOffering(chance: Float, at: Vec2) {
    if (!StarChart.awake(hero) || offeringRandom.nextFloat() >= chance) return
    dropOffering(StarOffering.roll(offeringRandom), at)
  }

  internal fun dropOffering(o: StarOffering, at: Vec2) {
    val drop = LootDrop(nextDropId++, at, null, offering = o)
    drops += drop
    announceChase(drop)
  }

  /** Session 55: a Rift Crest at [chance], its tier picked by [tier]; none before the hero can use one ([Rifts.pastGate]). */
  private fun dropCrest(chance: Float, at: Vec2, tier: () -> Int) {
    if (!Rifts.pastGate(hero) || crestRandom.nextFloat() >= chance) return
    dropItem(RiftCrests.rollDrop(tier(), loot.reserveId(), crestRandom), at)
  }

  /** Tests: puts a Rift Crest of [tier] with [mods] in the hero's bag. */
  internal fun giveCrest(tier: Int, mods: List<RiftModifier> = emptyList()): Item =
    RiftCrests.of(tier, mods, loot.reserveId()).also { setHero(hero.copy(bag = hero.bag + it)) }

  /** Session 39: a Rift Base on the ground, announced like a Wanderer's trophy. */
  private fun dropRiftBase(e: Enemy, at: Vec2) {
    val item = loot.rollRiftBase(itemLevel = dropLevel(e))
    dropItem(item, at)
    float("RIFT BASE!", at + Vec2(0f, -1.7f), FloatKind.INFO, 2f)
    events += GameEvent.Starlight("✦ Rift Base! ${item.baseName}", rift = true)
    cue(SoundCue.LOOT)
  }

  /**
   * The Rift's portals: the entrance one abandons an unfinished Rift (its floor loot is lost); after the Guardian
   * falls, either portal takes the hero home to the town they opened it from ([mapHome]) and the Rift seals.
   */
  fun leaveRift(victoryPortal: Boolean): Boolean {
    val r = riftRun ?: return false
    if (heroDead) return false
    val home = world.waystoneArrival(mapHome)
    val done = r.guardianSlain
    teleport(home) // collapses the Rift (see teleport)
    events += GameEvent.Toast(
      if (done || victoryPortal) "The portal carries you to ${hubName(mapHome)}. Behind you the Rift folds shut, its shard-light spent."
      else "You step back out. Unfinished, the Rift collapses behind you (anything left on its floor is lost).",
    )
    return true
  }

  /** Tears the open Rift down: its creatures, floor loot, hazards and portals vanish and the box is rock again. */
  private fun collapseRift(message: String?) {
    riftRun = null
    for (e in enemies) if (e.rift && !e.vision) {
      e.type = EnemyType.RIFT_SHADE
      e.promote(MonsterRank.NORMAL)
      dormant(e)
    }
    dismissVaneSummons()
    val box = world.riftBox
    drops.removeAll { it.pos.x >= box.left }
    hazards.removeAll { it.pos.x >= box.left }
    projectiles.removeAll { it.pos.x >= box.left }
    world.buildRift(emptyList(), null)
    world.setRiftExits(null, null)
    if (message != null) events += GameEvent.Toast(message)
  }

  /** Tests: the Rift's progress points, as if that many creatures had fallen. */
  internal fun addRiftProgress(points: Int) {
    riftRun?.let { it.points += points }
  }

  // =====================================================================================
  // Session 74: Visions (the Star Chart's fixed places, opened with a Star-Lens at the Starlight Astrolabe)
  // =====================================================================================

  /** Session 96: what the stars this hero has completed at Magic and Rare add to every Vision. The balance bot leaves it out ([chartBonus]), so its figures stay comparable. */
  val starBonus: ChartBonus get() = if (chartBonus) hero.chart.bonus else ChartBonus()
  internal var chartBonus = true
  /** Session 97: and to the odds of a Crest, a Star-Lens or a Star-Offering in any Rift or Vision. */
  val mapBonus: Float get() = if (chartBonus) hero.chart.mapBonus else 0f
  private val offeringRandom = Random(seed * 239 + 127)
  private val chartRandom = Random(seed * 233 + 113)
  /** Session 98: the Orbs of Starfall. */
  private val sealRandom = Random(seed * 241 + 131)
  /** Session 99: where a realm Guardian's bursts fall. */
  private val realmRandom = Random(seed * 251 + 137)
  /** Session 103: Apex Star-Keys, Aetherion's own spoils, and where his pillars fall. */
  private val apexRandom = Random(seed * 257 + 139)

  /** The Vision being walked. Its [map] is always the same for the same [vision]; who camps where in it is not. */
  class VisionRun(plan: RiftPlan, val vision: Vision, val map: OrganicMap) : RiftRun(
    // Its hall is the one "chamber" a Guardian's own tricks look for.
    plan, map.arena.let { a -> (map.arenaRadius - 1f).toInt().let { r -> intArrayOf(a.x.toInt() - r, a.y.toInt() - r, a.x.toInt() + r, a.y.toInt() + r) } }.let { RiftLayout(listOf(it), map.entrance, listOf(it)) }, 1,
  )

  /** The open Vision (null when none is). */
  var visionRun: VisionRun? = null
    private set

  /** The open map creature [e] belongs to. */
  private fun mapOf(e: Enemy): RiftRun? = if (e.vision) visionRun else if (e.rift) riftRun else null

  fun nearAstrolabe(): Boolean = world.astrolabes.any { it.dist(pos) < TALK_RADIUS + 0.3f }

  /** Why the Star-Lens [itemId] can't open [vision] now, or null if it can. */
  fun visionBlocker(vision: Vision, itemId: Long?, offerings: Set<StarOffering> = emptySet()): String? = when {
    heroDead || visionRun != null -> "Not now."
    !nearAstrolabe() -> "Stand by a Starlight Astrolabe to open a Vision, in Oakhaven Watch or the Astronomer's Lee."
    else -> StarChart.blocker(hero, vision, hero.bag.firstOrNull { it.id == itemId }) ?: StarChart.trayBlocker(hero, offerings)
  }

  /** Session 97: the endgame guide has been shown. */
  fun guideSeen() { if (!hero.endgameGuideSeen) setHero(hero.copy(endgameGuideSeen = true)) }

  /** Session 104: and the new player's. */
  fun campaignGuideSeen() { if (!hero.campaignGuideSeen) setHero(hero.copy(campaignGuideSeen = true)) }

  /** Session 97: three of the bagged Star-Lenses of [tier] become one of the next. */
  fun synthesizeLens(tier: Int): Item? {
    if (heroDead || !nearAstrolabe() || !StarChart.awake(hero) || MapSynthesis.lenses(hero, tier) == null) return null
    val (next, made) = MapSynthesis.combineLenses(hero, tier, loot.reserveId(), offeringRandom)!!
    setHero(next)
    cue(SoundCue.LOOT)
    return made
  }

  /** Session 103: and three of Tier 15 an Apex Star-Key. */
  fun synthesizeApexKey(): Boolean {
    if (heroDead || !nearAstrolabe() || !StarChart.awake(hero)) return false
    setHero(MapSynthesis.combineKey(hero) ?: return false)
    cue(SoundCue.LOOT)
    return true
  }

  /** Session 98: attunes the lit star [v], or lets it go: false if there is no slot for it ([AttunedStars.blocker]). */
  fun toggleAttuned(v: Vision): Boolean = AttunedStars.toggled(hero, v)?.let { setHero(it); true } ?: false

  /** Uses up the Star-Lens [itemId] and one of each of the [offerings] in the tray, and steps the hero into [vision]. */
  fun openVision(vision: Vision, itemId: Long, offerings: Set<StarOffering> = emptySet()): Boolean {
    visionBlocker(vision, itemId, offerings)?.let { events += GameEvent.Toast(it); return false }
    val plan = StarChart.plan(hero.bag.first { it.id == itemId }, hero.itemCeiling, offerings)!!
    enter(vision, plan, hero.copy(bag = hero.bag.filterNot { it.id == itemId }))
    return true
  }

  /** Session 103: why the Celestial Apex can't be entered now, or null if it can. */
  fun apexBlocker(offerings: Set<StarOffering> = emptySet()): String? = when {
    heroDead || visionRun != null -> "Not now."
    !nearAstrolabe() -> "Stand by a Starlight Astrolabe, in Oakhaven Watch or the Astronomer's Lee."
    else -> Apex.blocker(hero, offerings)
  }

  /** Session 103: uses up an Apex Star-Key and the [offerings], and steps the hero into Aetherion's Sanctum. */
  fun openApex(offerings: Set<StarOffering> = emptySet()): Boolean {
    apexBlocker(offerings)?.let { events += GameEvent.Toast(it); return false }
    enter(Apex.vision, Apex.plan(hero.itemCeiling, offerings), Apex.addKeys(hero, -1))
    return true
  }

  /** Lays [vision] as [plan] says and steps the hero into it, [paid] being them without what opened it. The plan's offerings are burned here. */
  private fun enter(vision: Vision, plan: RiftPlan, paid: HeroState) {
    val offerings = plan.offerings
    val map = VisionCast.ground(vision)
    val laid = vision.blueprint // Session 77: a Vision laid by hand
    setHero(offerings.fold(paid) { h, o -> h.addOffering(o, -1) })
    world.buildVision(map, vision.biome, VisionCast.props(vision, map), laid?.let { BlueprintGround.extras(it, plan.monsterLevel) } ?: VisionExtras.NONE, vision.realm)
    ventTimers = FloatArray(world.visionExtras.vents.size) { it * VENT_ROLL % VENT_PERIOD }
    fogs.remove(world.visionBox)
    mapHome = Waystone.hub(zone.actTab)
    val run = VisionRun(plan, vision, map)
    visionRun = run
    spawnPacks(visionPool, VisionCast.creatures(vision), plan, map.camps, visionRandom, { VisionCast.rolls(vision, it) }, laid?.packs.orEmpty(), if (StarOffering.BRAMBLE_WAX in offerings) extraCamps(map) else emptyList()) { _, turn, reach -> VisionCast.stand(turn, reach) }
    val g = visionGuardian
    sizeGuardian(g, VisionCast.guardian(vision.guardian), plan)
    g.home = world.openSpot(map.arena, g.type.radius)
    g.reset()
    g.promote(MonsterRank.NORMAL, emptyList(), vision.guardianName)
    g.specialTimer = 2.5f
    run.guardianSpawned = true
    visionPaths = if (g.type == EnemyType.KRAG) map.arena.let { a -> CavePaths(world, Area(a.x - 14f, a.y - 14f, a.x + 14f, a.y + 14f), g.type.radius) } else null
    world.setVisionExits(world.openSpot(map.entrance + Vec2(-1.6f, 0f), 0.3f), null)
    teleport(map.entrance + Vec2(0.6f, 0f))
    effects += Fx(FxKind.RIFT_BURST, pos, 0f, 2.4f, 0.9f)
    events += GameEvent.Banner(vision.name, "${vision.realmLine}, Tier ${vision.tier} · ${vision.realm.flavor}")
    events += GameEvent.Toast("Find ${vision.guardian.displayName}.")
  }

  /** Session 97: where a Bramble-Wax Seal's packs stand: on the trails, as far as may be from the camps and each other, and clear of the door and the Guardian's hall. */
  private fun extraCamps(map: OrganicMap): List<Vec2> {
    val spots = (map.trails.flatten() + map.nooks).filter { it.dist(map.entrance) >= OrganicGen.QUIET && it.dist(map.arena) >= map.arenaRadius + 5f && !world.isSolidAt(it) }.ifEmpty { map.camps }
    val out = mutableListOf<Vec2>()
    repeat(StarOffering.EXTRA_PACKS) { out += spots.maxBy { s -> (map.camps + out).minOf { it.dist(s) } } }
    return out
  }

  /** Half health changes how the later bosses fight. In their own halls their own rules see to it; here this does. */
  /** Session 99: seconds until any Waystone Pad answers again, and the one the hero was set down on and has not yet left. */
  private var padRest = 0f
  private var padHeld: WaystonePad? = null
  /** Pads used, for the tests and the web's debug hook. */
  var padHops = 0
    private set

  /**
   * Session 99: a step onto an Astral Waystone Pad, and the hero stands on its partner. Not mid-dash or mid-leap (it answers as they land), never the pad they were just set down on
   * until they have stepped off it, and none at all for [WaystonePad.COOLDOWN] seconds. What was fought is left behind; nothing on the ground is cleared, as a warp would.
   */
  private fun updatePads(dt: Float) {
    padRest = (padRest - dt).coerceAtLeast(0f)
    val pads = world.visionPads
    if (pads.isEmpty() || zone != Zone.STAR_VISION || heroDead) return
    padHeld?.let { if (it.at.dist(pos) > WaystonePad.CLEAR) padHeld = null }
    if (padRest > 0f || helpless || leaping || dashTimer > 0f) return
    val pad = pads.firstOrNull { it != padHeld && it.at.dist(pos) <= WaystonePad.TRIGGER } ?: return
    effects += Fx(FxKind.BLINK, pad.at, facing, 1f, 0.4f)
    pos = world.resolve(pad.to, HERO_RADIUS)
    trapFrom = pos
    steady()
    padHeld = pads.first { it.at == pad.to }
    padRest = WaystonePad.COOLDOWN
    padHops++
    effects += Fx(FxKind.BLINK, pos, facing, 1.3f, 0.4f)
    cue(SoundCue.PORTAL)
  }

  private fun updateVision() {
    if (visionRun == null || heroDead) return
    val g = visionGuardian
    if (!g.alive || g.type !in VisionCast.TWO_PHASED || g.phaseSeen >= 2 || g.hp > g.maxHp / 2f) return
    g.phaseSeen = 2
    g.beat = 0
    val eclipse = g.type == EnemyType.AETHERION // Session 103
    float(if (eclipse) "Eclipsed Fracture!" else "The stars burn brighter!", g.pos + Vec2(0f, -3f), FloatKind.INFO, 1.6f)
    effects += Fx(FxKind.SHADOW_SLAM, g.pos, 0f, if (eclipse) 5f else 3f, 0.6f)
    if (eclipse) cue(SoundCue.CHASE_DROP)
  }

  /** The Guardian has fallen: its star is lit and the paths from it open. Session 97: no lens is sure any more; those that are found favour the stars it is joined to. */
  private fun lightStar(e: Enemy, r: VisionRun) {
    dropApexKey(Apex.keyChance(r.plan), e.pos + Vec2(-0.9f, 2.8f)) // Session 103
    val opened = StarChart.opens(hero.chart, r.vision)
    val first = r.vision.id !in hero.chart.lit
    val done = StarTier.of(r.plan.lensRarity)
    val better = !hero.chart.has(r.vision.id, done)
    setHero(StarChart.light(hero, r.vision, r.plan.lensRarity))
    if (better && done != StarTier.PLAIN) events += GameEvent.Starlight("${r.vision.name} completed at ${done.label}. Every Vision now has ${hero.chart.bonus.line}.")
    dropLens(StarLenses.chance(StarLenses.VISION_GUARDIAN_CHANCE, r.plan, mapBonus), r.plan, e.pos + Vec2(0f, 2.8f))
    if (StarOffering.STARLIGHT_COMPASS in r.plan.offerings) dropLens(StarLenses.chance(StarOffering.COMPASS_CHANCE, r.plan, mapBonus), r.plan, e.pos + Vec2(0.9f, 2.8f))
    world.setVisionExits(world.npcs.firstOrNull { it.kind == NpcKind.VISION_EXIT }?.pos, portalSpot(e.pos))
    events += GameEvent.BossSlain(e.type)
    cue(SoundCue.BOSS_DOWN)
    events += GameEvent.Banner(
      if (first) "${r.vision.name}'s star is lit!" else "${r.vision.name} cleared!",
      (if (opened.isEmpty()) "" else "${opened.size} new Vision${if (opened.size == 1) "" else "s"} on the Star Chart · ") + "a portal home shimmers",
    )
  }

  /**
   * Session 103: Aetherion has fallen. No star is lit, for there is none: the first time it is the trophy, a sure Unique and a sure Orb of Starfall; every time Tier 15 lenses, and good odds at a
   * Star-Offering and another Orb of Starfall. (His Uniques' odds are in [dropGuardianLoot].)
   */
  private fun conquerApex(e: Enemy, r: VisionRun) {
    val first = !hero.apex.conqueror
    setHero(Apex.won(hero))
    hazards.removeAll { it.kind in ApexFight.HAZARDS } // no pillar of his bursts under a winner at their spoils
    val at = e.pos
    if (first) {
      dropItem(spoils(e, minRarity = Rarity.RELIC), at + Vec2(0f, 2.6f))
      dropOrb(CraftOrb.STARFALL, at + Vec2(-1.2f, 2.8f))
    }
    repeat(Apex.LENSES) {
      dropItem(StarLenses.rollDrop(StarChart.ofTier(StarChart.TIERS).random(apexRandom), loot.reserveId(), apexRandom), at + Vec2(-0.6f + 1.2f * it, 3.4f))
    }
    if (apexRandom.nextFloat() < Apex.offeringChance(r.plan)) dropOffering(StarOffering.roll(apexRandom), at + Vec2(1.2f, 2.8f))
    if (!first && apexRandom.nextFloat() < Apex.starfallChance(r.plan)) dropOrb(CraftOrb.STARFALL, at + Vec2(-1.2f, 2.8f))
    world.setVisionExits(world.npcs.firstOrNull { it.kind == NpcKind.VISION_EXIT }?.pos, portalSpot(at))
    events += GameEvent.BossSlain(e.type)
    cue(SoundCue.BOSS_DOWN)
    if (first) events += GameEvent.Starlight("Trophy: ${Apex.TROPHY}. It is yours for good.", tint = Apex.COLOR)
    events += GameEvent.Banner(if (first) "${Apex.TROPHY}!" else "Aetherion falls again!", (if (first) "Aetherion, the Celestial Apex, has fallen · " else "") + "a portal home shimmers")
  }

  /** Session 74: a Star-Lens at [chance], found at [tier] ([StarLenses.pick]); none before the Astrolabe wakes. */
  private fun dropLens(chance: Float, at: Vec2, inside: Vision? = null, tier: () -> Int) {
    if (!StarChart.awake(hero) || visionRandom.nextFloat() >= chance) return
    dropItem(StarLenses.rollDrop(StarLenses.pick(hero, tier(), visionRandom, inside), loot.reserveId(), visionRandom), at)
  }
  /** Session 97: one found in [plan]'s map. */
  private fun dropLens(chance: Float, plan: RiftPlan, at: Vec2) = dropLens(chance, at, StarChart.vision(plan.lens?.visionId)) { RiftCrests.foundTier(plan, visionRandom) }

  /** The late campaign's lenses: from Acts III and IV's champions, and (at far better odds) their bosses. */
  private fun dropCampaignLens(e: Enemy) {
    if (!e.type.zone.isSpire && !e.type.zone.isAstral) return
    val chance = if (e.type.isBoss || e.type == EnemyType.BELFRY_MASTER) StarLenses.BOSS_CHANCE
    else if (e.rank == MonsterRank.RARE) StarLenses.NAMED_CHANCE else if (e.rank == MonsterRank.MAGIC) StarLenses.MAGIC_CHANCE else return
    dropLens(chance, e.pos + Vec2(0f, 2.9f)) { StarChart.reach(hero) - (if (visionRandom.nextFloat() < 0.35f) 1 else 0) }
  }

  /** Tests: puts a Star-Lens of [vision] with [mods] in the hero's bag. */
  internal fun giveLens(vision: Vision, mods: List<RiftModifier> = emptyList()): Item =
    StarLenses.of(vision, mods, loot.reserveId()).also { setHero(hero.copy(bag = hero.bag + it)) }

  /** Tests: [n] Apex Star-Keys. */
  internal fun giveApexKeys(n: Int) = setHero(Apex.addKeys(hero, n))

  /** Tests: every star of the chart is lit. */
  internal fun lightAllStars() = setHero(hero.copy(chart = hero.chart.copy(lit = StarChart.visions.mapTo(HashSet()) { it.id })))

  /** Out by either portal: home to the town of the Astrolabe that opened it ([mapHome]). The Vision folds away; its star stays lit if its Guardian fell. */
  fun leaveVision(): Boolean {
    val r = visionRun ?: return false
    if (heroDead) return false
    teleport(world.waystoneArrival(mapHome)) // folds the Vision away (see teleport)
    events += GameEvent.Toast(if (r.guardianSlain) "The portal carries you to ${hubName(mapHome)}." else if (Apex.isApex(r.plan)) "You step back out. The key is spent, and Aetherion waits." else "You step back out. The lens is spent, and ${r.vision.name}'s star stays dark.")
    return true
  }

  private fun collapseVision() {
    visionRun = null
    visionPaths = null
    for (e in enemies) if (e.vision) {
      e.type = EnemyType.RIFT_SHADE
      e.promote(MonsterRank.NORMAL)
      dormant(e)
    }
    dismissVaneSummons()
    swarm.forEach(::dormant)
    padHeld = null
    val left = world.visionBox.left
    drops.removeAll { it.pos.x >= left }
    hazards.removeAll { it.pos.x >= left }
    projectiles.removeAll { it.pos.x >= left }
    world.buildVision(null, null)
    world.setVisionExits(null, null)
    openedChests.removeAll { it >= VisionExtras.IDS }
    usedShrines.removeAll { it >= VisionExtras.IDS }
  }

  // =====================================================================================
  // Session 9: persistent regions + Reset Region
  // =====================================================================================

  /** The region the hero is in (a lair counts as its region), or null in Oakhaven Watch. */
  fun heroRegion(): HuntRegion? = huntRegionOf(zone)

  private fun regionOfHome(e: Enemy): HuntRegion? = huntRegionOf(world.zoneAt(e.home))

  /** Can [region] be reset from a waystone? Only once the hero can get there. */
  fun regionUnlocked(region: HuntRegion): Boolean = when (region) {
    HuntRegion.BRIAR_HOLLOW -> true
    HuntRegion.SUNKEN_ABBEY -> hero.cryptUnlocked
    HuntRegion.COPPERMILL -> hero.foundryUnlocked
    HuntRegion.HIGHROAD -> hero.highroadUnlocked
  }

  /** Session 17: can [area] be reset? The Causeway opens with the First Waystone Key (Grimfang slain). */
  fun areaUnlocked(area: ResetArea): Boolean = when (area) {
    ResetArea.CAUSEWAY -> hero.causewayUnlocked
    // Session 51: Act II's, once their way in is open or their own waystone answers.
    ResetArea.WILDS -> hero.act2.descentOpen || Waystone.FUNGAL_WILDS in hero.waystones
    ResetArea.GALLERIES -> hero.act2.galleriesOpen || Waystone.CRYSTAL_GALLERIES in hero.waystones
    ResetArea.HALLS -> hero.act2.deepGateOpen || Waystone.RUNESAW_HALLS in hero.waystones
    ResetArea.MEWS -> hero.act3.mewsOpen || Waystone.GILDED_MEWS in hero.waystones
    ResetArea.MYCELIUM -> hero.act2.lowerGateOpen || Waystone.SUNKEN_MYCELIUM in hero.waystones
    ResetArea.VAULTS -> hero.act2.canalDrained || Waystone.PETRIFIED_VAULTS in hero.waystones
    ResetArea.THRONE -> hero.act2.throneOpen || Waystone.HOLLOW_THRONE in hero.waystones
    ResetArea.APPROACH -> hero.act3.ascended || Waystone.SUNSTONE_APPROACH in hero.waystones
    ResetArea.BELFRY -> hero.act3.belfryOpen || Waystone.CLOCKWORK_BELFRY in hero.waystones
    ResetArea.SUMMIT -> hero.act3.summitOpen || Waystone.SPIRE_SUMMIT in hero.waystones
    ResetArea.SANCTUM -> Act4State.bridgeOpen(hero) || Waystone.STARFALL_SANCTUM in hero.waystones
    ResetArea.STAR_ROAD -> hero.act4.sanctumCleared || Waystone.ASTRAL_CAUSEWAY in hero.waystones
    ResetArea.OBSERVATORY -> hero.act4.roadCleared || Waystone.STAR_CROWN in hero.waystones
    else -> area.huntRegion?.let { regionUnlocked(it) } == true
  }

  /** Resets [region]'s main area (Briar Hollow for Act I; the Causeway has its own [ResetArea]). */
  fun resetRegion(region: HuntRegion): Boolean = resetArea(ResetArea.of(region))

  /**
   * Waystone "Reset Region": every creature, champion pack, Wing Warden and boss of [area] comes back
   * (champions re-rolled), its wild zone gets a fresh seeded layout (crates, chests, shrine, slag, elite
   * camp site), its lairs reset with their Golden Town Portals closed, and unclaimed loot on its floor is
   * lost. Other areas are untouched (Session 17: Briar Hollow and the Abbey Causeway reset separately).
   * Session 51: Act II's combat regions too. Their halls are hand-made, so only what lives there comes back; turned valves stay
   * turned, and a boss whose quest is won stands ready with its wards already down ([keepWardsDown]).
   * The hero must stand at a waystone.
   */
  fun resetArea(area: ResetArea): Boolean {
    if (heroDead) return false
    if (!nearWaystone()) {
      events += GameEvent.Toast("Stand by an Ancient Waystone to reset a region.")
      return false
    }
    if (!areaUnlocked(area)) {
      events += GameEvent.Toast("${area.areaName} is still sealed to you.")
      return false
    }
    val inRegion = { p: Vec2 -> resetAreaOf(world.zoneAt(p)) == area }
    if (area == ResetArea.BRIAR) dismissMinions()
    val back = enemies.filter { !it.pooled && inRegion(it.home) }
    ZoneDressing.LAYOUT_ZONES.firstOrNull { resetAreaOf(it) == area }?.let { redressZone(it) }
    for (e in back) {
      rehome(e)
      e.reset()
    }
    rollChampions(back)
    Wanderers.BY_ZONE.keys.filter { resetAreaOf(it) == area }.forEach { rollWanderer(it) }
    Lair.entries.filter { resetAreaOf(it.zone) == area }.forEach { resetLair(it); world.setTownPortal(it, false) }
    // Session 29: its cellar is stocked again and its mini-event lies in wait again.
    world.cellars.filter { resetAreaOf(it.zone) == area }.forEach { c ->
      rollTrial(c)
      openedChests.removeAll { it < VisionExtras.IDS && world.zoneAt(world.chests[it]) == c.zone }
      world.breakables.forEach { if (it.zone == c.zone) it.broken = false }
    }
    if (area.tab != ActTab.ACT_I) resetDeep(area, inRegion)
    wildEvents.filter { resetAreaOf(it.region) == area }.forEach { if (it.stage == EventStage.ACTIVE) dismissAmbush(); it.reset() }
    drops.removeAll { inRegion(it.pos) }
    hazards.removeAll { inRegion(it.pos) }
    closeHeroPortal()
    if (inRegion(pos)) pos = world.resolve(pos, HERO_RADIUS)
    effects += Fx(FxKind.BLINK, pos, facing, 1.4f, 0.5f)
    events += GameEvent.Toast("The waystone hums: ${area.areaName} stirs anew. ${if (area.tab != ActTab.ACT_I) "Every foe returns." else "Fresh paths, and every foe returns."}")
    return true
  }

  /** Session 51: what only an Act II region has: Pip's run, Vespera's newts, chests outside the dressed zones, and wards already broken. */
  private fun resetDeep(area: ResetArea, inRegion: (Vec2) -> Boolean) {
    if (area == ResetArea.WILDS && escort != null) {
      escortAmbushers().forEach { if (it.alive) dormant(it) }
      escort = null
      resetEscortRun()
    }
    if (area == ResetArea.WILDS) pipFarewell = null
    if (area == ResetArea.THRONE) dismissMinions(EnemyType.CAVE_NEWT)
    if (area == ResetArea.GALLERIES) dismissMinions(EnemyType.CRYSTAL_BEETLE)
    openedChests.removeAll { it < VisionExtras.IDS && inRegion(world.chests[it]) }
    projectiles.removeAll { inRegion(it.pos) }
    keepWardsDown()
  }

  /** Campfire rest: full heal, flask refill, the wilds repopulate and the Quartermaster restocks. */
  fun rest() {
    hp = stats.maxHp.toFloat()
    mana = stats.maxMana.toFloat()
    setHero(hero.copy(flask = hero.flask.refill(hero.maxFlask)))
    enemies.forEach { if (!it.pooled) it.reset() }
    dismissMinions()
    // Session 30: a rest resets every region, so the way back into one closes too.
    val portalClosed = closeHeroPortal()
    redressZones()
    rollChampions(enemies.filter { !it.pooled })
    keepWardsDown()
    Lair.entries.forEach { resetLair(it); world.setTownPortal(it, false) }
    openedChests.removeAll { it < VisionExtras.IDS }
    usedShrines.removeAll { it < VisionExtras.IDS }
    dismissAmbush()
    escortAmbushers().forEach { if (it.alive) dormant(it) }
    escort = null
    wildEvents.forEach { it.reset() }
    projectiles.clear()
    hexFields.clear()
    wards.clear()
    smokes.clear()
    snares.clear()
    restockShop()
    effects += Fx(FxKind.HEAL, pos, 0f, 1.5f, 0.8f)
    events += GameEvent.Toast("You rest by the fire. Wounds mended, flask refilled; the wilds stir again" + (if (portalClosed) ", and your portal fades." else "."))
  }

  // ---- Menu actions (called from the drawers) ----

  /** Session 12: main quests start from the hero's lifetime tallies ([QuestLedger]), so early clears count. */
  fun acceptQuest() = setHero(hero.acceptBriarQuest())

  fun turnInQuest(): Item? {
    if (hero.quest.stage != QuestStage.READY_TO_TURN_IN) return null
    val reward = loot.roll(itemLevel = hero.level + 1, minRarity = Rarity.RARE, slot = Slot.AMULET)
    var next = hero.copy(quest = hero.quest.turnIn(), gold = hero.gold + QuestState.REWARD_GOLD)
    next = next.addToBag(reward) ?: next.also { dropItem(reward, pos) }
    setHero(next)
    gainXp(QuestState.REWARD_XP)
    return reward
  }

  /** Session 13: "Breach the Causeway" is offered once the Briar Hollow quest is turned in. */
  fun acceptCausewayQuest(): Boolean {
    if (!hero.causewayOffered || hero.causewayQuest.stage != QuestStage.NOT_STARTED) return false
    setHero(hero.acceptCausewayQuest())
    return true
  }

  /** Pays out the bridge quest: gold, XP and a Rare at iLvl [CausewayQuestState.REWARD_ITEM_LEVEL]. */
  fun turnInCausewayQuest(): Item? {
    if (hero.causewayQuest.stage != QuestStage.READY_TO_TURN_IN) return null
    val reward = loot.roll(itemLevel = CausewayQuestState.REWARD_ITEM_LEVEL, minRarity = Rarity.RARE)
    var next = hero.copy(causewayQuest = hero.causewayQuest.turnIn(), gold = hero.gold + CausewayQuestState.REWARD_GOLD)
    next = next.addToBag(reward) ?: next.also { dropItem(reward, pos) }
    setHero(next)
    gainXp(CausewayQuestState.REWARD_XP)
    return reward
  }

  /** Quest #2 is only offered once the Briar Hollow quest is turned in. */
  fun acceptAbbeyQuest(): Boolean {
    if (hero.quest.stage != QuestStage.COMPLETE || hero.abbeyQuest.stage != QuestStage.NOT_STARTED) return false
    setHero(hero.acceptAbbeyQuest())
    return true
  }

  fun turnInAbbeyQuest(): Item? {
    if (hero.abbeyQuest.stage != QuestStage.READY_TO_TURN_IN) return null
    val reward = loot.roll(itemLevel = AbbeyQuestState.REWARD_ITEM_LEVEL, minRarity = Rarity.RELIC)
    var next = hero.copy(
      abbeyQuest = hero.abbeyQuest.turnIn(),
      gold = hero.gold + AbbeyQuestState.REWARD_GOLD,
      forgeShards = hero.forgeShards + AbbeyQuestState.REWARD_SHARDS,
    )
    next = next.addToBag(reward) ?: next.also { dropItem(reward, pos) }
    setHero(next)
    gainXp(AbbeyQuestState.REWARD_XP)
    return reward
  }

  /** Quests 3 and 4: offered by the Elder in turn once the previous quest is turned in. */
  fun acceptRegionQuest(q: RegionQuest): Boolean {
    if (!hero.regionQuestOffered(q) || hero.regionQuest(q).stage != QuestStage.NOT_STARTED) return false
    setHero(hero.acceptRegionQuest(q))
    return true
  }

  fun turnInRegionQuest(q: RegionQuest): Item? {
    val state = hero.regionQuest(q)
    if (state.stage != QuestStage.READY_TO_TURN_IN) return null
    val reward = loot.roll(itemLevel = q.rewardItemLevel, minRarity = Rarity.RELIC)
    var next = hero.withRegionQuest(q, state.turnIn()).let {
      it.copy(gold = it.gold + q.rewardGold, forgeShards = it.forgeShards + q.rewardShards)
    }
    next = next.addToBag(reward) ?: next.also { dropItem(reward, pos) }
    setHero(next)
    gainXp(q.rewardXp)
    return reward
  }

  // ---- Session 7: "The Crown of the Hollow King" ----

  /** Garrick welds the three Cursed Shards into the Sun-Seed Crown: a Relic helm, and the Blighted Hunts open. */
  fun reforgeCrown(): Item? {
    var next = Chronicle.reforge(hero) ?: return null
    val crown = loot.roll(itemLevel = Chronicle.CROWN_ITEM_LEVEL, minRarity = Rarity.RELIC, slot = Slot.HEAD, parodies = false).copy(name = Chronicle.CROWN_NAME)
    next = next.addToBag(crown) ?: next.also { dropItem(crown, pos) }
    setHero(next)
    effects += Fx(FxKind.HEAL, pos, 0f, 1.5f, 0.8f)
    return crown
  }

  fun acceptHunt(): BlightedHunt? = Chronicle.acceptHunt(hero)?.let { setHero(it); it.story.hunt }

  /** Pays out a finished Blighted Hunt: gold and shards (via [Chronicle.turnInHunt]), XP, orbs and a Rare or Relic. */
  fun turnInHunt(): Pair<BlightedHunt, Item>? {
    val hunt = hero.story.hunt?.takeIf { it.complete } ?: return null
    var next = Chronicle.turnInHunt(hero) ?: return null
    repeat(hunt.rewardOrbs) { next = next.copy(orbs = next.orbs.add(OrbCrafting.randomOrb(loot))) }
    val reward = loot.roll(itemLevel = hunt.lootItemLevel, minRarity = if (hunt.rewardRelic) Rarity.RELIC else Rarity.RARE)
    next = next.addToBag(reward) ?: next.also { dropItem(reward, pos) }
    setHero(next)
    gainXp(hunt.rewardXp)
    return hunt to reward
  }

  /** The running hunt's blight on [source]'s blows: ×1 unless it lives in the hunted region. */
  private fun blightOf(source: Enemy?): Float {
    val hunt = hero.story.hunt ?: return 1f
    return if (source != null && !source.rift && huntRegionOf(source.type.zone) == hunt.region) hunt.damageTakenMultiplier else 1f
  }

  /** Session 50: which item-level curve [e]'s spoils roll on. */
  private fun dropTier(e: Enemy): DropTier = when {
    e.riftGuardian || e.type.isBoss || e.type == EnemyType.KRAG -> DropTier.BOSS
    e.isChampion || e.isWanderer -> DropTier.ELITE
    else -> DropTier.NORMAL
  }

  /** Session 50: a fresh item level for one of [e]'s drops: under the open Rift's ceiling, or its zone's. */
  private fun dropLevel(e: Enemy, random: Random = levelRandom): Int {
    val r = mapOf(e)
    return if (r != null) dropTier(e).roll(r.plan.itemLevel, random).coerceAtLeast(r.plan.itemFloor) else astralLevel(e, lootLevel(e.type, random, dropTier(e), e.levelBonus))
  }

  /** Session 70: the Astral Causeway spans three levels, not the Sanctum's four, so its garrison's bonus alone would run past its top. */
  private fun astralLevel(e: Enemy, level: Int): Int = world.zoneAt(e.home).let { if (it == Zone.ASTRAL_CAUSEWAY || it == Zone.STAR_CROWN_OBSERVATORY) level.coerceIn(it.levels) else level }

  /**
   * Session 56: one random piece of [e]'s spoils, at its own [dropLevel] (or [atLeast]). If it comes up a Unique, the place's ceiling decides
   * which ones can fall, and who [e] is which are likelier.
   */
  private fun spoils(e: Enemy, minRarity: Rarity = Rarity.NORMAL, magicFind: Int = 0, atLeast: Int = 0): Item {
    val level = maxOf(dropLevel(e), atLeast)
    return loot.roll(itemLevel = level, minRarity = minRarity, magicFind = magicFind, areaLevel = maxOf(lootCeiling(e), atLeast), source = uniqueSource(e))
  }

  private fun lootCeiling(e: Enemy): Int = mapOf(e)?.plan?.itemLevel ?: astralLevel(e, e.type.zone.levels.last + e.levelBonus)

  private fun uniqueSource(e: Enemy): UniqueSource? = when {
    e.rift -> UniqueSource.RIFT
    e.type == EnemyType.KRAG -> UniqueSource.KRAG
    e.type == EnemyType.VESPERA -> UniqueSource.VESPERA
    e.type == EnemyType.BELFRY_MASTER -> UniqueSource.CORVUS
    e.type == EnemyType.ARCHON_SOLARIUS -> UniqueSource.SOLARIUS
    e.type == EnemyType.SOVEREIGN_AURELION -> UniqueSource.AURELION
    else -> null
  }

  /** Session 56: Krag's and Vespera's (Session 67: and Corvus's) own chance at a Unique, mostly one they favour: rolled after everything else on its own stream. */
  private fun dropBossUnique(e: Enemy, chance: Float, at: Vec2) {
    if (uniqueRandom.nextFloat() >= chance) return
    val table = LootGenerator(uniqueRandom, loot.reserveId()).also { it.ceiling = hero.itemCeiling }
    table.rollUnique(dropLevel(e, uniqueRandom), areaLevel = lootCeiling(e), source = uniqueSource(e))?.let { dropItem(it, at) }
  }

  private fun huntItemLevel(e: Enemy): Int {
    val hunt = hero.story.hunt ?: return 0
    return if (!e.rift && huntRegionOf(e.type.zone) == hunt.region) hunt.lootItemLevel else 0
  }

  /** Is [e] one of the creatures the running Blighted Hunt wants (the renderer tints them)? */
  fun isHunted(e: Enemy): Boolean = !e.rift && hero.story.hunt?.region?.let { it == huntRegionOf(e.type.zone) } == true

  /**
   * Session 95: tells the hero, once each, that Rifts and then Visions have opened ([Unlock]). It waits [HERALD_DELAY] seconds with nothing going on, so the banner never lies over
   * a fight nor takes the place of the fallen boss's own.
   */
  private fun updateHeralds(dt: Float) {
    val news = Unlock.due(hero)
    val apex = news == null && Apex.due(hero) // Session 103: after them, the last there is, and with it the first key
    if (news == null && !apex || openMap != null || minOf(sinceCombat, sinceHurt) < HERALD_CALM) { heraldTimer = 0f; return }
    heraldTimer += dt
    if (heraldTimer < HERALD_DELAY) return
    heraldTimer = 0f
    if (news == null) {
      setHero(Apex.opened(hero))
      events += GameEvent.Banner("${Apex.TITLE} is open!", "Tier ${Apex.TIER} waits at the heart of the Star Chart")
      events += GameEvent.Starlight("You are given an ${Apex.KEY}. Aetherion is waiting.", tint = Apex.COLOR)
      cue(SoundCue.WAYSTONE)
      return
    }
    setHero(hero.copy(heralds = hero.heralds + news))
    events += GameEvent.Banner(news.title, news.line)
    events += GameEvent.Starlight(news.toast, tint = news.color)
    cue(SoundCue.WAYSTONE)
  }
  private var heraldTimer = 0f

  /** Town NPCs wave when the hero walks up to them (once per approach). */
  private fun greetNpcs(dt: Float) {
    world.npcs.forEachIndexed { i, n ->
      if (n.kind != NpcKind.ELDER && n.kind != NpcKind.QUARTERMASTER && n.kind != NpcKind.BLACKSMITH) return@forEachIndexed
      npcGreet[i] = (npcGreet[i] ?: 99f) + dt
      val near = n.pos.dist(pos) < GREET_RADIUS
      if (near && npcInRange.add(i)) npcGreet[i] = 0f
      if (!near) npcInRange.remove(i)
    }
  }

  fun equip(item: Item): Boolean = hero.equip(item)?.let { setHero(it); true } ?: false
  fun unequip(slot: Slot): Boolean = hero.unequip(slot)?.let { setHero(it); true } ?: false
  fun sell(item: Item): Boolean = hero.sell(item)?.let { setHero(it); true } ?: false
  fun allocate(nodeId: String): Boolean = hero.allocate(nodeId)?.let { setHero(it); true } ?: false

  /** Session 53: why the Passive Web can't be unlearned right now, or null. Only in a safe zone, so no build is swapped mid-fight. */
  fun respecBlocker(): String? = when {
    hero.passives.isEmpty() -> "No passive points spent yet."
    !inHaven -> "Return to a safe haven to respec."
    hero.gold < hero.respecCost -> "A respec costs ${hero.respecCost} gold."
    else -> null
  }

  fun respec(): Boolean = if (respecBlocker() != null) false else hero.respec()?.let { setHero(it); true } ?: false

  /** Session 54: the Passive Web's Jewel Sockets. */
  fun socketRune(socketId: String, item: Item): Boolean = hero.socketRune(socketId, item)?.let { setHero(it); true } ?: false
  /** Session 104: a Crown-Rune out of the bag or the stash changes places with the one in [socketId] ([com.example.froddom.domain.RuneSwap]). */
  fun swapRune(socketId: String, place: com.example.froddom.domain.RunePlace): Boolean {
    if (com.example.froddom.domain.RuneSwap.blocker(hero, stash, socketId, place) != null) return false
    val (h, s) = com.example.froddom.domain.RuneSwap.swap(hero, stash, socketId, place, if (place is com.example.froddom.domain.RunePlace.Chest) loot.reserveId() else 0L) ?: return false
    if (s != stash) { stash = s; stashDirty = true }
    setHero(h)
    return true
  }
  fun unsocketRune(socketId: String): Boolean = hero.unsocketRune(socketId)?.let { setHero(it); true } ?: false

  private fun crafted(result: ForgeResult): ForgeResult {
    if (result is ForgeResult.Success) setHero(QuestBoard.crafted(result.hero))
    return result
  }

  fun buy(item: Item): Boolean {
    if (item !in shopStock) return false
    val next = hero.buy(item) ?: return false
    shopStock = shopStock - item
    setHero(next)
    return true
  }

  /** Breaks a bagged item into Forge Shards; returns the shards gained (0 if nothing happened). */
  fun salvage(item: Item): Int {
    val (next, shards) = Blacksmith.salvage(hero, item.id) ?: return 0
    setHero(next)
    return shards
  }

  /** Temper / Imbue / Reforge at Garrick's anvil. */
  fun forge(item: Item, action: ForgeAction): ForgeResult {
    val result = Blacksmith.forge(hero, item.id, action, random)
    if (result is ForgeResult.Success) setHero(QuestBoard.crafted(result.hero))
    return result
  }

  /** Uses one Crafting Orb on an item (bagged or worn) at Garrick's Orb Bench. */
  fun craftOrb(item: Item, orb: CraftOrb): ForgeResult {
    val result = OrbCrafting.craft(hero, item.id, orb, loot)
    if (result is ForgeResult.Success) {
      setHero(QuestBoard.crafted(result.hero))
      // Session 55: a Crest worked while it is set in the altar changes the Rift on offer.
      riftPlan?.let { p -> if (p.crest != null && p.crestId == item.id) riftPlan = Rifts.fromCrest(result.item, hero.itemCeiling, p.seed) }
    }
    return result
  }

  /** Trades Forge Shards for one orb at Garrick's. */
  fun buyOrb(orb: CraftOrb): Boolean = OrbCrafting.buy(hero, orb)?.let { setHero(it); true } ?: false

  /** Session 20: Garrick's Orb Exchange (5 Transmutation → 1 Alteration, 5 Alteration + ◆5 → 1 Regal). */
  fun exchangeOrbs(trade: OrbExchange): Boolean = trade.apply(hero)?.let { setHero(it); true } ?: false

  /** Puts a bagged item into [tab] of the stash chest. False if it is locked or full. */
  fun deposit(item: Item, tab: StashTab = StashTab.SHARED): Boolean {
    if (tab.personal) return tab.deposit(hero, item.id)?.let { setHero(it); true } ?: false
    val (h, s) = stash.deposit(hero, item.id) ?: return false
    stash = s
    stashDirty = true
    setHero(h)
    return true
  }

  fun withdraw(index: Int, tab: StashTab = StashTab.SHARED): Item? {
    if (hero.bagFull) return null
    if (tab.personal) {
      if (index !in tab.items(hero).indices) return null
      setHero(tab.withdraw(hero, index, loot.reserveId()) ?: return null)
      return hero.bag.last()
    }
    val (h, s) = stash.withdraw(hero, index, loot.reserveId()) ?: return null
    stash = s
    stashDirty = true
    setHero(h)
    return h.bag.last()
  }

  private fun restockShop() {
    val lvl = hero.level.coerceAtLeast(1)
    shopStock = Slot.GEAR.map { loot.roll(itemLevel = lvl, minRarity = Rarity.MAGIC, slot = it, magicFind = 15) }
  }

  // =====================================================================================
  // Hero bookkeeping
  // =====================================================================================

  private fun setHero(next: HeroState) {
    // Session 76: a finished Act opens another of the hero's own stash tabs.
    if (StashTab.completedActs(next) > StashTab.completedActs(hero)) {
      StashTab.PERSONAL.lastOrNull { it.unlocked(next) }?.let { events += GameEvent.Toast("Your stash has a new personal tab: ${it.label}.") }
    }
    val oldMaxHp = stats.maxHp
    // Session 38: a charge the flask no longer holds (the +1 Max Flask Charge taken off) is spilt; putting it on only makes room.
    val room = next.maxFlask
    hero = if (next.flask.charges > room) next.copy(flask = next.flask.copy(charges = room)) else next
    stats = next.stats
    powerLevels = next.equipment.powerLevels
    powers = powerLevels.keys
    if (stats.maxHp > oldMaxHp) hp += (stats.maxHp - oldMaxHp)
    hp = hp.coerceAtMost(stats.maxHp.toFloat())
    mana = mana.coerceAtMost(stats.maxMana.toFloat())
    dirty = true
    syncAct2()
  }

  /** Session 49: keeps the loot's item-level ceiling and the Mycelium's valves (its catwalks and bridge) in step with the hero. */
  private fun syncAct2() {
    loot.ceiling = hero.itemCeiling
    world.brakeMask = hero.act2.brakeMask // Session 79
    if (world.valveMask == hero.act2.valveMask) return
    world.setValves(hero.act2.valveMask)
    // The traps are told apart by their place in the list, which has just changed.
    trapStruck.clear()
    plateSounds.clear()
    cleaverSlams.clear()
  }

  internal fun gainXp(amount: Int) {
    val (next, levels) = hero.gainXp(amount)
    setHero(next)
    if (levels > 0) {
      hp = stats.maxHp.toFloat()
      mana = stats.maxMana.toFloat()
      effects += Fx(FxKind.LEVEL_UP, pos, 0f, 2f, 1.2f)
      events += GameEvent.LevelUp(hero.level)
      floats += FloatingText("LEVEL UP!", pos + Vec2(0f, -2.6f), FloatKind.LEVEL, 1.9f)
      cue(SoundCue.LEVEL_UP)
    }
  }

  /** [kept]: what of the healing past a full bar was put to use after all (the Blood-Ward), so the log doesn't call it wasted. */
  private fun healHero(amount: Float, kept: Float = 0f, quiet: Boolean = false) {
    if (amount <= 0f) return
    val before = hp
    hp = (hp + amount).coerceAtMost(stats.maxHp.toFloat())
    combatLog?.healed(origin, hp - before, (amount - (hp - before) - kept).coerceAtLeast(0f))
    val healed = (hp - before).roundToInt()
    if (healed > 0 && !quiet) float("+$healed", pos + Vec2(0f, -0.6f), FloatKind.HEAL)
  }

  /**
   * Enemy damage to the hero: Level-Gap scaling by the attacker's [level], dodge while dashing, block,
   * armour, then (Session 6) Sanctuary Ward retaliation, Stuffing Roar's Thorns, the Patchwork shield.
   * Every blow that connects stokes the Teddy Guardian's Rage. False if it was dodged (Session 50); a blocked blow still counts as landing.
   */
  fun hurtHero(rawHit: Float, source: Enemy?, level: Int = source?.level ?: 0, pierce: Boolean = false): Boolean {
    if (heroDead) return false
    // Session 55: a Crest's creatures may crit.
    val crit = source != null && cursed(RiftModifier.MONSTER_CRIT) && crestRandom.nextFloat() < RiftModifier.CRIT_CHANCE * mapPower
    val raw = rawHit * CombatEngine.gapDamageTaken(level, hero.level) * blightOf(source) * (if (crit) curse(RiftModifier.MONSTER_CRIT, RiftModifier.CRIT_MULT) else 1f)
    // Session 42: a trap's strike ([pierce]) lands through a movement skill's invulnerability.
    if (invulnTimer > 0f && !pierce) {
      float("DODGE", pos + Vec2(0f, -0.5f), FloatKind.DODGE)
      logBlow(source, BlowEnd.DODGED, raw)
      return false
    }
    // Session 14: Evasion (Shadow Hood) slips a creature's blow entirely (never a floor hazard's); rolled only when the hero has any, so the
    // random stream is unchanged. Session 64: against a boss only Smoke & Cloak's own share counts (evasionAgainst).
    val evasion = if (source != null) evasionAgainst(source) else 0
    if (evasion > 0 && source != null && random.nextInt(100) < evasion) {
      float("DODGE", pos + Vec2(0f, -0.5f), FloatKind.DODGE)
      logBlow(source, BlowEnd.EVADED, raw)
      return false
    }
    noteStruck(source)
    sinceCombat = 0f
    hurtFlash = SpriteAnimation.FLASH_TIME
    from(Origin.BLOWS_TAKEN) { gainRage(RAGE_ON_HURT + (RAGE_HURT_SCALE * raw / stats.maxHp.coerceAtLeast(1)).coerceAtMost(RAGE_HURT_CAP)) }
    if (stats.blockChance > 0 && random.nextInt(100) < sunderedBlock(stats.blockChance.coerceAtMost(CombatEngine.MAX_BLOCK))) {
      float("BLOCKED", pos + Vec2(0f, -0.5f), FloatKind.SHIELD)
      logBlow(source, BlowEnd.BLOCKED, raw)
      sporePulse()
      if (hero.has(Keystone.RIGHTEOUS_BULWARK)) from(Origin.BULWARK) {
        healHero(stats.maxHp * Keystone.BULWARK_HEAL)
        if (source != null && source.alive) damageEnemy(source, Hit(raw, false), lifeOnHit = false)
      }
      return true
    }
    var dmg = CombatEngine.mitigate(raw, sunderedArmour())
    if (hero.has(Keystone.IRON_STUFFING)) dmg *= Keystone.IRON_DAMAGE_TAKEN
    if (hero.has(Keystone.IRONCLAD_BASTION)) dmg *= Keystone.BASTION_DAMAGE_TAKEN
    if (hero.has(Keystone.BLOODTHIRSTY_VANGUARD)) dmg *= Keystone.VANGUARD_DAMAGE_TAKEN
    // Session 13: Damage Reduction (Harlequin's Nightcap, String of Whiskers), capped.
    if (stats.damageReductionPct > 0) dmg *= 1f - stats.damageReductionPct.coerceAtMost(MAX_DAMAGE_REDUCTION) / 100f
    if (inDome()) dmg *= 1f - UniqueMight.domePct(mightOf(UniquePower.SANCTUARY_DOME)) / 100f // Session 71
    if (source != null && source.has(MonsterMod.CHILLING) && !hero.has(Keystone.IRON_STUFFING)) {
      if (chillTimer <= 0f) float("Chilled", pos + Vec2(0f, -1.1f), FloatKind.SHIELD)
      chillTimer = MonsterMod.CHILL_SECONDS
    }
    if (source != null && source.alive && inWard()) {
      from(Skill.SANCTUARY_WARD.name) { damageEnemy(source, hit(WARD_RETALIATION, DamageTag.HOLY), lifeOnHit = false) }
    }
    if (source != null && source.alive && thornsTimer > 0f) {
      from(Skill.STUFFING_ROAR.name) { damageEnemy(source, Hit(raw * THORNS_REFLECT, false), lifeOnHit = false) }
    }
    var soaked = 0f
    if (shield > 0f) {
      val absorbed = minOf(shield, dmg)
      soaked = absorbed
      shield -= absorbed
      dmg -= absorbed
      if (shield <= 0.01f) { shield = 0f; shieldTimer = 0f }
      float("(${absorbed.roundToInt().coerceAtLeast(1)})", pos + Vec2(0.3f, -0.9f), FloatKind.SHIELD)
      if (dmg <= 0f) {
        logBlow(source, BlowEnd.ABSORBED, raw, absorbed = soaked)
        return true
      }
    }
    if (world.atStarCrown(pos)) dmg = dmg.coerceAtMost(stats.maxHp * AurelionFight.WORST_BLOW) // Session 71
    logBlow(source, BlowEnd.LANDED, raw, minOf(dmg, hp), soaked)
    hp -= dmg
    sinceHurt = 0f
    if (source != null && source.alive && source.has(MonsterMod.VAMPIRIC)) {
      source.hp = (source.hp + dmg * MonsterMod.VAMPIRIC_LEECH).coerceAtMost(source.maxHp)
    }
    float("-${dmg.roundToInt().coerceAtLeast(1)}" + (if (crit) "!" else ""), pos + Vec2(0f, -0.5f), FloatKind.HURT)
    if (hp <= 0f) heroFalls() else lastLight()
    return true
  }

  /** Session 115: a blow has struck. If it was one of the attacks an [Untouched] feat forbids, that boss can't be felled untouched any more. */
  private fun noteStruck(source: Enemy?) {
    val by = threat
    val owner = by?.let(Untouched::ownerOf)
    if (owner != null) { (visionRun?.let { visionGuardian } ?: riftRun?.let { riftGuardian } ?: enemies.firstOrNull { it.type == owner && it.alive })?.takeIf { it.type == owner }?.struck = true; return }
    val rule = source?.let { Untouched.of(it.type) } ?: return
    // A close blow is no told attack; a bolt is part of the one that loosed it.
    if (by != null && !by.endsWith(BOLT) || (by == null && (source.pendingAttack ?: source.lastAttack) !in rule.attacks)) return
    source.struck = true
  }

  /** Session 115: the open Vision's own creatures still standing, its Guardian and their summons left out. */
  val visionLeft: Int get() = if (visionRun == null) 0 else visionPool.count { it.alive }

  /** Session 115: [e] has fallen in the open Vision: is it a juiced map completed, or the last creature of it? */
  private fun visionFeats(e: Enemy) {
    val run = visionRun?.takeIf { it.guardianSlain } ?: return
    if (e === visionGuardian) Achievement.juiced(run.plan)?.let { events += GameEvent.Feat(it) }
    if (run.plan.tier >= Achievement.CLEAR_TIER && visionLeft == 0) events += GameEvent.Feat(Achievement.FULL_CLEAR)
  }

  /** Session 63: tells [combatLog] of a blow. Outside [threatened], a creature's own swing is the cause: the one under way, or the one it just resolved. */
  private fun logBlow(source: Enemy?, end: BlowEnd, raw: Float, taken: Float = 0f, absorbed: Float = 0f) {
    val log = combatLog ?: return
    log.blow(Blow(threat ?: source?.let { it.pendingAttack ?: it.lastAttack }?.name ?: Origin.OTHER, source, end, raw, taken, absorbed))
  }

  /** Session 98: the hero's armour and Block Chance as they count in here: less on a map with a Sundered Guard. */
  private fun sunderedArmour(): Int = if (cursed(RiftModifier.SUNDERED_GUARD)) (stats.armour * curse(RiftModifier.SUNDERED_GUARD, RiftModifier.SUNDERED_ARMOUR)).roundToInt() else stats.armour
  private fun sunderedBlock(chance: Int): Int =
    if (cursed(RiftModifier.SUNDERED_GUARD)) (chance - StarfallFate.scaled(RiftModifier.SUNDERED_BLOCK, mapPower)).coerceAtLeast(0) else chance

  /** Session 55: physical damage the Rift's creatures have thrown back since the last step ([RiftModifier.REFLECT_PHYSICAL]). */
  private var reflected = 0f

  /**
   * Lands what was [reflected] as one blow, after every loop that dealt it is done. It can't be dodged or blocked, but armour and shields count,
   * and one moment never takes more than [RiftModifier.REFLECT_CAP] of the hero's Max HP.
   */
  private fun settleReflected() {
    val raw = reflected
    reflected = 0f
    if (raw <= 0f || heroDead || !cursed(RiftModifier.REFLECT_PHYSICAL)) return
    var dmg = CombatEngine.mitigate(raw, sunderedArmour()).coerceAtMost(stats.maxHp * RiftModifier.REFLECT_CAP)
    val absorbed = minOf(shield, dmg)
    shield -= absorbed
    dmg -= absorbed
    if (dmg <= 0f) return
    combatLog?.blow(Blow("REFLECTED", null, BlowEnd.LANDED, raw, minOf(dmg, hp), absorbed))
    hp -= dmg
    sinceHurt = 0f
    float("-${dmg.roundToInt().coerceAtLeast(1)}", pos + Vec2(0.4f, -0.7f), FloatKind.HURT)
    if (hp <= 0f) heroFalls()
  }

  /** The hero's HP has run out: the death and everything it clears (Session 41: pulled out of [hurtHero] for the Bleed). */
  private fun heroFalls() {
    run {
      hp = 0f
      deadTimer = RESPAWN_DELAY
      projectiles.forEach { it.dead = true } // a projectile loop may be mid-pass (see forEachSnapshot)
      projectiles.clear()
      shield = 0f
      cycloneTimer = 0f
      chillTimer = 0f
      thornsTimer = 0f
      rage = 0f
      hazards.clear()
      wards.clear()
      smokes.clear()
      snares.clear()
      lungeEvasionTimer = 0f
      cloakTimer = 0f
      sureCrit = false
      windTimer = 0f
      snareTimer = 0f
      quakes.clear()
      sunlances.clear()
      shades.clear()
      lastLightTimer = 0f
      domeTimer = 0f
      stepTimer = 0f
      stanchBleed()
      trapSlowTimer = 0f
      cloneSlowTimer = 0f
      toxinTimer = 0f
      pulseSlowTimer = 0f
      steady()
      clearEmbers()
      val lost = hero.gold / 10
      setHero(hero.copy(gold = hero.gold - lost))
      events += GameEvent.HeroDied
    }
  }

  /** Session 61: where a hero who falls here wakes: their Act's hub, as a saved game does ([Waystone.hub]). From the Proving Ground, Oakhaven; from a Rift or a Vision, [mapHome]. */
  val wakeHub: Waystone get() = if (zone == Zone.SHATTERED_RIFT || zone == Zone.STAR_VISION) mapHome else Waystone.hub(zone.actTab)

  private fun respawnHero() {
    deadTimer = 0f
    endHold() // Session 89: the colours fly again
    val hub = wakeHub
    if (riftRun != null) collapseRift("The Rift collapses behind you, and you wake in ${hubName(hub)}.")
    visionRun?.let {
      collapseVision()
      events += GameEvent.Toast(if (Apex.isApex(it.plan)) "The Sanctum fades. Aetherion waits." else "The Vision fades. Its star stays dark.")
    }
    pos = world.resumeSpot(hub)
    trapFrom = pos
    hp = stats.maxHp.toFloat()
    mana = stats.maxMana.toFloat()
    val shattered = if (hero.act2.galleries == QuestStage.ACTIVE) geodes().filter { !it.alive } else emptyList()
    enemies.forEach { if (!it.pooled && (!it.alive || it.state != AiState.IDLE)) it.reset() } // Session 61: whatever it was in the middle of
    shattered.forEach { lay(it) } // Session 88: a Blight-Geode the quest has counted stays broken
    wanderers().forEach { it.reset() } // Session 35: a living Wanderer goes back to its glade; a slain one stays slain
    escortAmbushers().forEach { if (it.alive) dormant(it) }
    escort = null
    resetEscortRun()
    calmVespera()
    if (krag.alive) krag.reset() // Session 58: the fight is over, whatever he was in the middle of
    dismissMinions(EnemyType.CRYSTAL_BEETLE)
    tendrils().forEach { it.reset() }
    keepWardsDown()
    clearedGuards().forEach { lay(it) }
    Lair.entries.forEach { resetLair(it) }
    hexFields.clear()
    zone = world.zoneAt(pos)
    events += GameEvent.ZoneEntered(zone)
    rememberHub()
  }

  // =====================================================================================
  // Damage to enemies
  // =====================================================================================

  private fun liveEnemies() = enemies.filter { it.alive }

  fun nearestEnemy(range: Float): Enemy? =
    enemies.filter { it.alive && !it.veiled && it.pos.dist(pos) <= range + it.type.radius && world.lineOfSight(pos, it.pos) }
      .minByOrNull { it.pos.dist(pos) }

  private fun stun(e: Enemy, seconds: Float) {
    e.stunTimer = maxOf(e.stunTimer, seconds)
    if (e.state == AiState.WINDUP || e.state == AiState.LUNGING) {
      e.state = AiState.CHASE
      e.pendingAttack = null
    }
  }

  /** Session 49: does [e]'s tower shield stand between it and [from]? Not while it is stunned or has lowered the shield to thrust. */
  fun shieldFaces(e: Enemy, from: Vec2): Boolean = e.type == EnemyType.CRYSTAL_SALAMANDER && e.alive && e.stunTimer <= 0f && e.state != AiState.WINDUP &&
    abs(CombatEngine.angleDiff((from - e.pos).angle, e.facing)) <= SHIELD_ARC / 2f

  /** The hero's [hit] on [e], after Level-Gap scaling and the creature's armour. */
  fun damageEnemy(e: Enemy, hit: Hit, lifeOnHit: Boolean, venom: Boolean = false) {
    if (!e.alive || e.veiled) return
    // Session 45: Krag shrugs off everything while a Blight-Geode still pours blight into his ward.
    if (e.type == EnemyType.KRAG && !e.vision && kragWarded()) {
      e.hitFlash = 0.12f
      if (e.state == AiState.IDLE) e.state = AiState.CHASE
      if (time - critCalledAt >= CALLOUT_GAP) {
        critCalledAt = time
        floats += FloatingText("WARDED", e.pos + Vec2(0f, -1.9f), FloatKind.CALLOUT, 0.9f, 0f)
      }
      return
    }
    if (e.type == EnemyType.VESPERA && vesperaWarded()) {
      e.hitFlash = 0.12f
      if (time - critCalledAt >= CALLOUT_GAP) {
        critCalledAt = time
        floats += FloatingText("WARDED", e.pos + Vec2(0f, -2.6f), FloatKind.CALLOUT, 0.9f, 0f)
      }
      return
    }
    // Session 49: a Crystal Salamander's tower shield turns most of a frontal blow aside (poison already in it still bites).
    val shielded = !venom && shieldFaces(e, pos)
    if (shielded && time - critCalledAt >= CALLOUT_GAP) {
      critCalledAt = time
      float("BLOCKED", e.pos + Vec2(0f, -1.7f), FloatKind.SHIELD, 0.9f)
    }
    // Session 39: Vane's Blight-Shield Ward halves every hit and holds him at 65% until the Acolytes fall.
    val amount = CombatEngine.mitigate(hit.amount * CombatEngine.gapDamageDealt(e.level, hero.level), e.type.armour) * (if (e.wardUp) WARD_DAMAGE_TAKEN else 1f) *
      (if (shielded) SHIELD_LEAK else 1f) * (if (e.storming) AurelionFight.TEMPEST_WARD else 1f)
    if (e.rift && !venom && !hero.heroClass.isCaster && cursed(RiftModifier.REFLECT_PHYSICAL)) reflected += minOf(amount, e.hp) * RiftModifier.REFLECT_SHARE * mapPower
    val before = e.hp
    e.hp -= amount
    if (e.wardUp) e.hp = e.hp.coerceAtLeast(e.maxHp * VANE_PHASE_2)
    // Session 71: no blow, however great, carries Aurelion past an Astral Tempest that has yet to come.
    if (e.type == EnemyType.SOVEREIGN_AURELION && !e.rift) AurelionFight.TEMPESTS.firstOrNull { it !in e.thresholdsCrossed }?.let { e.maxHp * it / 100f }?.let { floor -> if (before >= floor) e.hp = e.hp.coerceAtLeast(floor) }
    if (e.storming && !venom && time - critCalledAt >= CALLOUT_GAP) {
      critCalledAt = time
      floats += FloatingText("SHIELDED", e.pos + Vec2(0f, -2.6f), FloatKind.CALLOUT, 0.9f, 0f)
    }
    combatLog?.dealt(origin, e, (before - e.hp.coerceAtLeast(0f)).coerceAtLeast(0f), hit.crit)
    e.hitFlash = 0.12f
    if (!venom) {
      e.impactAt = time
      e.impactAngle = (e.pos - pos).angle
      e.impactCrit = hit.crit
    }
    e.calmTimer = 0f
    sinceCombat = 0f
    // Session 6: no leash immunity. A creature struck on its way home turns to fight while within its leash.
    if (e.state == AiState.IDLE || (e.state == AiState.RETURN && e.pos.dist(e.home) < leashOf(e))) e.state = AiState.CHASE
    val label = amount.roundToInt().coerceAtLeast(1).toString()
    val way = (e.pos - pos).angle
    val drift = if (venom) 0f else if (e.pos.x >= pos.x) 0.55f else -0.55f // knocked away from the hero
    float(
      if (hit.crit) "$label!" else label, e.pos + Vec2(0f, -0.7f),
      if (hit.crit) FloatKind.CRIT else if (venom) FloatKind.VENOM else FloatKind.DAMAGE, drift = drift, angle = way,
    )
    if (hit.crit && time - critCalledAt >= CALLOUT_GAP) {
      // One shout per flurry: a cleave that crits five times still reads as one "CRIT!".
      critCalledAt = time
      floats += FloatingText("CRIT!", e.pos + Vec2(0f, -1.75f), FloatKind.CALLOUT, 0.9f, drift)
    }
    if (!venom) cue(if (hit.crit) SoundCue.CRIT else if (hero.heroClass.isCaster) SoundCue.SPELL else SoundCue.HIT)
    if (lifeOnHit && stats.lifeOnHit > 0) {
      val was = hp
      hp = (hp + stats.lifeOnHit).coerceAtMost(stats.maxHp.toFloat())
      combatLog?.healed(origin, hp - was, stats.lifeOnHit - (hp - was), onHit = true)
    }
    if (!venom) chaseHit(e, hit)
    if (e.hp <= 0f) kill(e) else if (!venom) crystalReflect(e)
  }

  /**
   * XP for slaying [e]: its rank-scaled XP, trimmed for the first region's creatures (Session 10, [CombatEngine.xpScale]) and, since
   * Session 30's extra packs, for every common creature of the four wild regions ([CombatEngine.WILD_PACK_XP]).
   * Session 57: a Rift's creatures and Guardian are cut by [Rifts.BASE_XP] instead. Session 75: and all of them by how far the hero has outgrown them
   * ([Progression.levelGapXp]).
   */
  fun killXp(e: Enemy): Int =
    (e.xp * CombatEngine.xpScale(e.level) * (if (e.rift) Rifts.BASE_XP else packXp(e.type) * ActPressure.of(e.type.zone).xp) * (if (e.inCellar) CELLAR_XP else 1f) *
      Progression.levelGapXp(if (e.rift) e.level else maxOf(e.level, minOf(e.level + ActPressure.of(e.type.zone).slack, hero.level)), hero.level, elite = dropTier(e) != DropTier.NORMAL)).roundToInt().coerceAtLeast(1)

  /** Magic find: the Swift Scavenger keystone, a Shrine of Fortune, a Rift's modifiers and (Session 35) the Wanderers' trophies. */
  internal fun magicFind(): Int =
    stats.magicFindPct + (if (hero.has(Keystone.SWIFT_SCAVENGER)) Keystone.SCAVENGER_MAGIC_FIND else 0) + blessed(ShrineKind.FORTUNE, Blessing.FORTUNE_MAGIC_FIND) +
      // Session 13: a Rift's "+50% Loot & Relic Rarity" (and an Empower) while inside it.
      (openMap?.let { r ->
        r.plan.lootRarity + (if (r.plan.empowered) EMPOWER_MAGIC_FIND else 0)
      } ?: 0)

  private fun kill(e: Enemy) {
    val newPage = !e.minion && !e.proving && Bestiary.of(e.type) != null && !Bestiary.discovered(hero, e.type)
    e.hp = 0f
    e.state = AiState.DEAD
    e.pendingAttack = null
    e.respawnTimer = respawnDelay(e)
    if (e.type == EnemyType.INQUISITOR_VANE) dismissVaneSummons()
    if (e.type == EnemyType.INQUISITOR_VANE && !e.rift) openDescent("Vane's fall shakes the Court: a forgotten mole-stair in the antechamber cracks open. The Deepdelve Descent Stair!")
    effects += Fx(FxKind.DEATH_PUFF, e.pos, 0f, e.type.radius * 2f, 0.5f)
    val xp = killXp(e)
    // Below the damage numbers and their shouts, so the last blow and its reward never print over each other.
    float("+$xp XP", e.pos + Vec2(0f, 0.45f), FloatKind.XP, 1.3f)
    if (e.has(MonsterMod.MOLTEN)) {
      hazards += Hazard(HazardKind.MOLTEN_NOVA, e.pos, Champions.NOVA_RADIUS, Champions.NOVA_FUSE, e.damage * Champions.NOVA_DAMAGE, e.level)
    }
    if (hero.has(Keystone.SWIFT_SCAVENGER)) hasteTimer = Keystone.SCAVENGER_HASTE_SECONDS
    if (has(UniquePower.LUMINOUS_VENOM)) {
      val was = mana
      mana = (mana + UniqueMight.manaOnKill(mightOf(UniquePower.LUMINOUS_VENOM))).coerceAtMost(stats.maxMana.toFloat())
      combatLog?.restored(Origin.KILL, mana - was)
    }
    if (newPage) events += GameEvent.BestiaryPage(e.type)
    if (!e.struck && !e.minion && !e.proving) Untouched.of(e.type)?.let { events += GameEvent.Feat(it.achievement) } // Session 115
    if (e.rift) {
      killRiftCreature(e, xp)
      if (e.vision) visionFeats(e)
      return
    }
    if (e.proving) {
      // Session 43: a Proving Ground guard is a sparring partner: a little XP, no loot, no quest or ledger credit.
      gainXp(xp / 2)
      return
    }
    if (e.minion) {
      // Grimfang's summons: a little XP and a flask tick, but no loot and no quest credit. Session 71: an Astral Minion fills a whole charge.
      val drink = e.type == EnemyType.ASTRAL_MINION && !hero.flask.isFull(hero.maxFlask)
      if (drink) float("+1 Flask", e.pos + Vec2(0f, -1.2f), FloatKind.INFO, 1.2f)
      setHero(hero.copy(flask = if (drink) hero.flask.copy(charges = hero.flask.charges + 1) else hero.flask.onKill(max = hero.maxFlask)))
      gainXp(xp / 2)
      return
    }
    if (e.type == EnemyType.GRIMFANG) dismissMinions(EnemyType.BRIAR_RAT)
    if (e.type.zone.isLateAct) {
      killDeepCreature(e, xp)
      return
    }
    var next = hero.copy(
      flask = hero.flask.onKill(boss = e.type.isBoss, max = hero.maxFlask),
      // Session 12: lifetime tallies, kept whether or not a quest is running.
      ledger = hero.ledger.onKill(huntRegionOf(e.type.zone), e.type.name, e.type.isBoss, e.isChampion, e.rank == MonsterRank.RARE),
    )
    next = when (e.type.zone) {
      Zone.SUNKEN_CRYPTS -> next.copy(abbeyQuest = if (e.type.isBoss) next.abbeyQuest.onAbbotSlain() else next.abbeyQuest.onCryptKill())
      // Session 13: the Abbey Causeway counts for its bridge quest (Gatekeeper Vesper is its "boss").
      Zone.ABBEY_CAUSEWAY -> next.copy(
        causewayQuest = if (e.type == EnemyType.GATEKEEPER_VESPER) next.causewayQuest.onGatekeeperSlain() else next.causewayQuest.onKill(),
      )
      Zone.COPPERMILL_FOUNDRY, Zone.KINGS_HIGHROAD -> {
        val q = if (e.type.zone == Zone.COPPERMILL_FOUNDRY) RegionQuest.FOUNDRY else RegionQuest.HIGHROAD
        val st = next.regionQuest(q)
        next.withRegionQuest(q, if (e.type.isBoss) st.onBossSlain(q) else st.onKill(q))
      }
      else -> next.copy(quest = if (e.type.isBoss) next.quest.onGrimfangSlain() else next.quest.onBriarKill())
    }
    huntRegionOf(e.type.zone)?.let { next = Chronicle.onKill(next, it, e.type.isBoss) }
    // Session 8: a Wing Warden drops its Lair Seal Key straight into the hero's pack.
    val key = e.type.wardenKey
    if (key != null && key !in next.sealKeys) {
      next = next.copy(sealKeys = next.sealKeys + key)
      float("${key.icon} ${key.displayName}!", e.pos + Vec2(0f, -1.8f), FloatKind.GOLD, 2f)
      events += GameEvent.SealKeyClaimed(key)
    }
    next = QuestBoard.advance(next) { q ->
      when (q.objective) {
        SideObjective.KILLS -> e.type in killTargets(q)
        SideObjective.CHAMPIONS -> e.isChampion
        SideObjective.NAMED_RARES -> e.rank == MonsterRank.RARE
        else -> false
      }
    }
    setHero(next)
    gainXp(xp)
    // Session 39: a side cellar's spoils come with +25% magic find.
    val mf = magicFind() + (if (e.inCellar) CELLAR_MAGIC_FIND else 0)
    dropQuestTokens(e)

    when {
      e.isWanderer -> dropWandererSpoils(e, mf)
      e.type.isBoss && e.type != EnemyType.GRIMFANG -> {
        // The Abbot, the Foreman and the Inquisitor: loot under their region's ceiling, scaled gold and shards.
        val lvl = e.type.level
        dropItem(spoils(e, minRarity = Rarity.RARE, magicFind = 20 + mf), e.pos + Vec2(-0.7f, 0.2f))
        dropItem(spoils(e, minRarity = Rarity.MAGIC, magicFind = 10 + mf), e.pos + Vec2(0.7f, 0.3f))
        dropGold(lvl * 12 + random.nextInt(lvl * 8), e.pos + Vec2(0f, 0.9f))
        dropShards(lvl / 2 + random.nextInt(6), e.pos + Vec2(0.4f, -0.5f))
        repeat(OrbCrafting.scaledCount(loot, 3, atLeast = 1)) { dropOrb(OrbCrafting.randomOrb(loot), e.pos + Vec2(-1f + it, 1.4f)) }
        if (OrbCrafting.trophyExalt(loot, boss = true)) dropOrb(CraftOrb.EXALT, e.pos + Vec2(1.2f, -0.4f))
        dropUnmaking(OrbCrafting.UNMAKING_BOSS, e.pos + Vec2(0f, -0.9f))
        if (random.nextFloat() < BOSS_SET_CHANCE) dropItem(loot.rollSetItem(dropLevel(e), heroClass = hero.heroClass), e.pos + Vec2(-1.2f, -0.4f))
        openBossTownPortal(e)
        events += GameEvent.BossSlain(e.type)
        cue(SoundCue.BOSS_DOWN)
      }
      e.type.isBoss -> {
        dropItem(spoils(e, minRarity = Rarity.RARE, magicFind = 10 + mf), e.pos + Vec2(-0.6f, 0.2f))
        dropItem(spoils(e, minRarity = Rarity.MAGIC, magicFind = mf), e.pos + Vec2(0.6f, 0.3f))
        dropGold(60 + random.nextInt(50), e.pos + Vec2(0f, 0.8f))
        repeat(OrbCrafting.scaledCount(loot, 2, atLeast = 1)) { dropOrb(OrbCrafting.randomOrb(loot), e.pos + Vec2(-0.5f + it, 1.3f)) }
        if (OrbCrafting.trophyExalt(loot, boss = true)) dropOrb(CraftOrb.EXALT, e.pos + Vec2(1.1f, -0.4f))
        dropUnmaking(OrbCrafting.UNMAKING_BOSS, e.pos + Vec2(0f, -0.9f))
        if (random.nextFloat() < BOSS_SET_CHANCE) dropItem(loot.rollSetItem(dropLevel(e), heroClass = hero.heroClass), e.pos + Vec2(-1.1f, -0.4f))
        openBossTownPortal(e)
        events += GameEvent.BossSlain(e.type)
        cue(SoundCue.BOSS_DOWN)
      }
      else -> {
        dropChampionLoot(e, mf)
        // Session 39: gear and orbs come less often on the main roads and twice as often in the side cellars ([dropScale]).
        val scale = dropScale(e)
        if (random.nextFloat() < e.type.lootChance * LootGenerator.CREATURE_DROP_RATE * scale * itemQuantity()) {
          dropItem(spoils(e, magicFind = mf, atLeast = huntItemLevel(e)), e.pos)
        }
        val deep = e.type.zone != Zone.BRIAR_HOLLOW
        if (random.nextFloat() < 0.5f) {
          val gold = if (deep) e.level + random.nextInt(e.level * 2) else 2 + random.nextInt(8)
          dropGold(gold, e.pos + Vec2(0.4f, 0.3f))
        }
        if (deep && random.nextFloat() < CRYPT_SHARD_CHANCE) {
          dropShards(1 + e.level / 6 + random.nextInt(3), e.pos + Vec2(-0.4f, 0.3f))
        }
        val orbChance = (if (deep) CRYPT_ORB_CHANCE else ORB_CHANCE) * OrbCrafting.ORB_DROP_SCALE * scale
        if (!e.isChampion && random.nextFloat() < orbChance) dropOrb(campaignOrb(e.type.zone), e.pos + Vec2(0.3f, -0.4f))
        if (!e.isChampion && random.nextFloat() < SET_CHANCE * scale) dropItem(loot.rollSetItem(dropLevel(e), heroClass = hero.heroClass), e.pos + Vec2(-0.3f, -0.4f))
      }
    }
  }

  /** Session 45: an Act II creature's death: Bestiary tally, Quest VI credit, XP and loot at its level. */
  private fun killDeepCreature(e: Enemy, xp: Int) {
    dropCampaignLens(e)
    setHero(
      hero.copy(
        flask = hero.flask.onKill(max = hero.maxFlask),
        ledger = hero.ledger.onKill(null, e.type.name, e.type.isBoss, e.isChampion, e.rank == MonsterRank.RARE),
      ),
    )
    gainXp(xp)
    when (e.type) {
      EnemyType.BLIGHT_GEODE -> {
        geodeShattered(e)
        dropShards(2 + random.nextInt(3), e.pos)
        return
      }
      EnemyType.VOID_TENDRIL -> {
        tendrilSevered(e)
        dropShards(3 + random.nextInt(3), e.pos)
        return
      }
      EnemyType.GATE_CAPTAIN -> {
        // Session 60: Quest X's quarry; his spoils are a Named Rare's, below, and a boss's purse.
        setHero(hero.copy(act3 = hero.act3.captainFell()))
        dropItem(spoils(e, minRarity = Rarity.RARE, magicFind = magicFind() + 20), e.pos + Vec2(0f, 1f))
        dropGold(450 + random.nextInt(250), e.pos + Vec2(-0.4f, 1.3f))
        dropShards(12 + random.nextInt(8), e.pos + Vec2(0.5f, -0.6f))
        events += GameEvent.Banner("The Gate Captain falls!", "The Watchtower stands silent over the Sunstone Approach")
        cue(SoundCue.BOSS_DOWN)
      }
      EnemyType.LAST_SMELTER -> {
        // Session 79: Quest VII's quarry, paid as Aurek is.
        setHero(hero.copy(act2 = hero.act2.hrungarFell()))
        dropItem(spoils(e, minRarity = Rarity.RARE, magicFind = magicFind() + 15), e.pos + Vec2(0f, 1f))
        dropGold(320 + random.nextInt(180), e.pos + Vec2(-0.4f, 1.3f))
        dropShards(9 + random.nextInt(6), e.pos + Vec2(0.5f, -0.6f))
        events += GameEvent.Banner("Hrungar's fire goes out!", if (hero.act2.lowerGateOpen) "The lower gate to the Sunken Mycelium stands open" else "The Rune-Brakes still wait: ${hero.act2.brakes} of ${Act2State.BRAKES} set")
        cue(SoundCue.BOSS_DOWN)
      }
      EnemyType.FALCON_MARSHAL -> {
        // Session 79: Quest XIII's.
        setHero(hero.copy(act3 = hero.act3.ysoldeFell()))
        dropItem(spoils(e, minRarity = Rarity.RARE, magicFind = magicFind() + 25), e.pos + Vec2(0f, 1f))
        dropGold(600 + random.nextInt(300), e.pos + Vec2(-0.4f, 1.3f))
        dropShards(16 + random.nextInt(8), e.pos + Vec2(0.5f, -0.6f))
        events += GameEvent.Banner("The Falcon-Marshal yields!", if (hero.act3.summitOpen) "The stair to the Summit stands open" else "Her colours still fly over the jess yard")
        cue(SoundCue.BOSS_DOWN)
      }
      EnemyType.BELFRY_MASTER -> {
        // Session 61: Quest XI's quarry: a Named Rare's spoils, below, and more than Aurek's on top.
        setHero(hero.copy(act3 = hero.act3.corvusFell(), flask = hero.flask.refill(hero.maxFlask)))
        val mf = magicFind() + 25
        dropItem(spoils(e, minRarity = Rarity.RARE, magicFind = mf), e.pos + Vec2(-0.9f, 1f))
        dropItem(spoils(e, minRarity = Rarity.MAGIC, magicFind = mf), e.pos + Vec2(0.9f, 1.2f))
        dropCrest(RiftCrests.CORVUS_CHANCE, e.pos + Vec2(1.7f, 0.2f)) { RiftCrests.spireTier(e.type.zone.levels.first, crestRandom) } // Session 65
        dropBossUnique(e, CORVUS_UNIQUE_CHANCE, e.pos + Vec2(0f, 2.3f)) // Session 67
        dropGold(600 + random.nextInt(300), e.pos + Vec2(-0.4f, 1.6f))
        dropShards(16 + random.nextInt(8), e.pos + Vec2(0.5f, -0.6f))
        events += GameEvent.Banner("Belfry Master Corvus falls!", if (hero.act3.greatBellSilent) "The stair to the Gilded Mews stands open" else "But the Great Bell rings on: its Chime-Bells drive it yet")
        cue(SoundCue.BOSS_DOWN)
      }
      EnemyType.ARCHON_SOLARIUS -> {
        // Session 65: Quest XII's quarry, the last boss of the campaign.
        val first = !hero.act3.solariusSlain
        setHero(hero.copy(act3 = hero.act3.solariusFell(), flask = hero.flask.refill(hero.maxFlask)))
        dismissMinions(EnemyType.CLOCKWORK_SENTINEL)
        val mf = magicFind() + 35
        dropItem(spoils(e, minRarity = Rarity.RARE, magicFind = mf), e.pos + Vec2(-0.9f, 0.3f))
        dropItem(spoils(e, minRarity = Rarity.RARE, magicFind = mf), e.pos + Vec2(0.9f, 0.3f))
        dropItem(spoils(e, minRarity = Rarity.MAGIC, magicFind = mf), e.pos + Vec2(0f, 1.2f))
        dropGold(1100 + random.nextInt(500), e.pos + Vec2(0f, 1.9f))
        dropShards(32 + random.nextInt(12), e.pos + Vec2(0.5f, -0.6f))
        repeat(4) { dropOrb(OrbCrafting.randomOrb(loot), e.pos + Vec2(-1.5f + it, 1.7f)) }
        dropUnmaking(OrbCrafting.UNMAKING_BOSS, e.pos + Vec2(0f, -1f))
        dropRune(e, CrownRunes.VESPERA_CHANCE, prime = true, e.pos + Vec2(-1.8f, 1.1f))
        if (crestRandom.nextFloat() < OrbCrafting.BOSS_EXALT_CHANCE) dropOrb(CraftOrb.EXALT, e.pos + Vec2(1.8f, -0.4f))
        dropCrest(RiftCrests.SOLARIUS_CHANCE, e.pos + Vec2(1.8f, 1.1f)) { RiftCrests.solariusTier(crestRandom) }
        dropBossUnique(e, SOLARIUS_UNIQUE_CHANCE, e.pos + Vec2(0f, 2.6f))
        dropSet(e, LATE_BOSS_SET_CHANCE, e.pos + Vec2(-1.8f, -0.4f))
        events += GameEvent.BossSlain(e.type)
        events += if (first) GameEvent.Banner("Archon Solarius falls!", "Bring word to Juniper · Oakhaven's Rift Stone wakes: Tiers 1–${Rifts.GATE_TIER}")
        else GameEvent.Banner("Archon Solarius falls again!", "The Sunstone Throne stands empty")
        cue(SoundCue.BOSS_DOWN)
        return
      }
      EnemyType.STAR_SEER_AELIRA -> {
        // Session 69: Quest XIII's quarry.
        val first = !hero.act4.aeliraSlain
        setHero(hero.copy(act4 = hero.act4.aeliraFell(), flask = hero.flask.refill(hero.maxFlask)))
        hazards.forEach { if (it.kind == HazardKind.STARFALL) it.timeLeft = 0f }
        val mf = magicFind() + 40
        dropItem(spoils(e, minRarity = Rarity.RARE, magicFind = mf), e.pos + Vec2(-0.9f, 0.3f))
        dropItem(spoils(e, minRarity = Rarity.RARE, magicFind = mf), e.pos + Vec2(0.9f, 0.3f))
        dropItem(spoils(e, minRarity = Rarity.MAGIC, magicFind = mf), e.pos + Vec2(0f, 1.2f))
        dropGold(1400 + random.nextInt(600), e.pos + Vec2(0f, 1.9f))
        dropShards(38 + random.nextInt(14), e.pos + Vec2(0.5f, -0.6f))
        repeat(4) { dropOrb(OrbCrafting.randomOrb(loot), e.pos + Vec2(-1.5f + it, 1.7f)) }
        dropUnmaking(OrbCrafting.UNMAKING_BOSS, e.pos + Vec2(0f, -1f))
        dropRune(e, CrownRunes.VESPERA_CHANCE, prime = true, e.pos + Vec2(-1.8f, 1.1f))
        if (crestRandom.nextFloat() < OrbCrafting.BOSS_EXALT_CHANCE) dropOrb(CraftOrb.EXALT, e.pos + Vec2(1.8f, -0.4f))
        dropCrest(RiftCrests.AELIRA_CHANCE, e.pos + Vec2(1.8f, 1.1f)) { RiftCrests.aeliraTier(crestRandom) }
        dropBossUnique(e, AELIRA_UNIQUE_CHANCE, e.pos + Vec2(0f, 2.6f))
        dropOffering(StarOffering.BOSS_CHANCE, e.pos + Vec2(0f, -2f))
        dropSet(e, LATE_BOSS_SET_CHANCE, e.pos + Vec2(-1.8f, -0.4f))
        dropStarfall(Starfall.BOSS_CHANCE, e.pos + Vec2(1.2f, -1.6f))
        events += GameEvent.BossSlain(e.type)
        events += if (first) GameEvent.Banner("Star-Seer Aelira falls!", "The fragments are yours. Bring them to Astronomer Lyra in the Lee")
        else GameEvent.Banner("Star-Seer Aelira falls again!", "The sky over the Sanctum is quiet")
        cue(SoundCue.BOSS_DOWN)
        return
      }
      EnemyType.LORD_MALAKOR -> {
        // Session 70: Quest XIV's quarry.
        val first = !hero.act4.malakorSlain
        setHero(hero.copy(act4 = hero.act4.malakorFell(), flask = hero.flask.refill(hero.maxFlask)))
        closeRifts()
        val mf = magicFind() + 45
        dropItem(spoils(e, minRarity = Rarity.RARE, magicFind = mf), e.pos + Vec2(-0.9f, 0.3f))
        dropItem(spoils(e, minRarity = Rarity.RARE, magicFind = mf), e.pos + Vec2(0.9f, 0.3f))
        dropItem(spoils(e, minRarity = Rarity.MAGIC, magicFind = mf), e.pos + Vec2(0f, 1.2f))
        dropGold(1600 + random.nextInt(700), e.pos + Vec2(0f, 1.9f))
        dropShards(42 + random.nextInt(16), e.pos + Vec2(0.5f, -0.6f))
        repeat(4) { dropOrb(OrbCrafting.randomOrb(loot), e.pos + Vec2(-1.5f + it, 1.7f)) }
        dropUnmaking(OrbCrafting.UNMAKING_BOSS, e.pos + Vec2(0f, -1f))
        dropRune(e, CrownRunes.VESPERA_CHANCE, prime = true, e.pos + Vec2(-1.8f, 1.1f))
        if (crestRandom.nextFloat() < OrbCrafting.BOSS_EXALT_CHANCE) dropOrb(CraftOrb.EXALT, e.pos + Vec2(1.8f, -0.4f))
        dropCrest(RiftCrests.MALAKOR_CHANCE, e.pos + Vec2(1.8f, 1.1f)) { RiftCrests.malakorTier(crestRandom) }
        dropBossUnique(e, MALAKOR_UNIQUE_CHANCE, e.pos + Vec2(0f, 2.6f))
        dropOffering(StarOffering.BOSS_CHANCE, e.pos + Vec2(0f, -2f))
        dropSet(e, LATE_BOSS_SET_CHANCE, e.pos + Vec2(-1.8f, -0.4f))
        dropStarfall(Starfall.BOSS_CHANCE, e.pos + Vec2(1.2f, -1.6f))
        events += GameEvent.BossSlain(e.type)
        events += if (first) GameEvent.Banner("Lord Malakor falls!", "The Star-Road has no Warden. Bring word to Astronomer Lyra in the Lee")
        else GameEvent.Banner("Lord Malakor falls again!", "The altar stands empty")
        cue(SoundCue.BOSS_DOWN)
        return
      }
      EnemyType.SOVEREIGN_AURELION -> {
        // Session 71: Quest XV's quarry, the last boss of Act IV.
        val first = !hero.act4.aurelionSlain
        setHero(hero.copy(act4 = hero.act4.aurelionFell(), flask = hero.flask.refill(hero.maxFlask)))
        clearHeavens()
        val mf = magicFind() + 60
        dropItem(spoils(e, minRarity = Rarity.RARE, magicFind = mf), e.pos + Vec2(-0.9f, 0.3f))
        dropItem(spoils(e, minRarity = Rarity.RARE, magicFind = mf), e.pos + Vec2(0.9f, 0.3f))
        dropItem(spoils(e, minRarity = Rarity.RARE, magicFind = mf), e.pos + Vec2(0f, 1.2f))
        dropGold(2200 + random.nextInt(900), e.pos + Vec2(0f, 1.9f))
        dropShards(56 + random.nextInt(20), e.pos + Vec2(0.5f, -0.6f))
        repeat(5) { dropOrb(OrbCrafting.randomOrb(loot), e.pos + Vec2(-2f + it, 1.7f)) }
        dropUnmaking(OrbCrafting.UNMAKING_BOSS, e.pos + Vec2(0f, -1f))
        dropRune(e, CrownRunes.VESPERA_CHANCE, prime = true, e.pos + Vec2(-1.8f, 1.1f))
        if (crestRandom.nextFloat() < OrbCrafting.BOSS_EXALT_CHANCE) dropOrb(CraftOrb.EXALT, e.pos + Vec2(1.8f, -0.4f))
        // Session 75: his first fall opens both endgames, and leaves the key to each: the lowest Crest there is, and a lens for a first star.
        if (first) {
          dropItem(RiftCrests.of(RiftCrests.TIERS.first, emptyList(), loot.reserveId()), e.pos + Vec2(1.8f, 1.1f))
          dropLens(1f, e.pos + Vec2(-1.8f, 2.4f)) { 1 }
          dropOffering(StarOffering.BRAMBLE_WAX, e.pos + Vec2(0f, -2f))
        } else {
          dropCrest(RiftCrests.AURELION_CHANCE, e.pos + Vec2(1.8f, 1.1f)) { RiftCrests.aurelionTier(crestRandom) }
          dropOffering(StarOffering.BOSS_CHANCE, e.pos + Vec2(0f, -2f))
        }
        dropStarfall(Starfall.BOSS_CHANCE, e.pos + Vec2(1.2f, -1.6f))
        dropApexKey(Apex.AURELION_KEY_CHANCE, e.pos + Vec2(1.2f, 2.8f)) // Session 103
        dropBossUnique(e, AURELION_UNIQUE_CHANCE, e.pos + Vec2(0f, 2.6f))
        dropSet(e, LATE_BOSS_SET_CHANCE, e.pos + Vec2(-1.8f, -0.4f))
        events += GameEvent.BossSlain(e.type)
        events += if (first) GameEvent.Banner("Aurelion falls!", "Bring word to Astronomer Lyra · Rift Tiers ${RiftCrests.TIERS.first}–${RiftCrests.TIERS.last} and the Star Chart open")
        else GameEvent.Banner("Aurelion falls again!", "The Star-Crown Throne stands empty")
        cue(SoundCue.BOSS_DOWN)
        return
      }
      EnemyType.ROOT_WARDEN -> wardenFell(e)
      EnemyType.VESPERA -> {
        // Session 49: her fall raises the item-level ceiling first, so her own spoils can reach iLvl 30.
        val first = !hero.act2.vesperaSlain
        setHero(hero.copy(act2 = hero.act2.vesperaFell(), flask = hero.flask.refill(hero.maxFlask)))
        dismissMinions(EnemyType.CAVE_NEWT)
        hazards.forEach { it.timeLeft = 0f }
        val mf = magicFind() + 30
        dropItem(spoils(e, minRarity = Rarity.RARE, magicFind = mf), e.pos + Vec2(-0.9f, 0.3f))
        dropItem(spoils(e, minRarity = Rarity.RARE, magicFind = mf), e.pos + Vec2(0.9f, 0.3f))
        dropItem(spoils(e, minRarity = Rarity.MAGIC, magicFind = mf), e.pos + Vec2(0f, 1.2f))
        dropGold(700 + random.nextInt(400), e.pos + Vec2(0f, 1.9f))
        dropShards(24 + random.nextInt(10), e.pos + Vec2(0.5f, -0.6f))
        repeat(4) { dropOrb(OrbCrafting.randomOrb(loot), e.pos + Vec2(-1.5f + it, 1.7f)) }
        dropUnmaking(OrbCrafting.UNMAKING_BOSS, e.pos + Vec2(0f, -1f))
        dropRune(e, CrownRunes.VESPERA_CHANCE, prime = true, e.pos + Vec2(-1.8f, 1.1f))
        if (crestRandom.nextFloat() < OrbCrafting.BOSS_EXALT_CHANCE) dropOrb(CraftOrb.EXALT, e.pos + Vec2(1.8f, -0.4f))
        dropCrest(RiftCrests.VESPERA_CHANCE, e.pos + Vec2(1.8f, 1.1f)) { RiftCrests.vesperaTier(crestRandom) }
        dropBossUnique(e, VESPERA_UNIQUE_CHANCE, e.pos + Vec2(0f, 2.6f))
        events += GameEvent.BossSlain(e.type)
        events += if (first) GameEvent.Banner("The Glow-Queen falls!", "Items now reach iLvl ${LootGenerator.VESPERA_ITEM_LEVEL}")
        else GameEvent.Banner("The Glow-Queen falls again!", "The Glow-Root shines on")
        cue(SoundCue.BOSS_DOWN)
        return
      }
      EnemyType.KRAG -> {
        val first = !hero.act2.kragSlain
        dismissKragBrood()
        hazards.forEach { if (it.kind == HazardKind.SEISMIC_FISSURE) it.timeLeft = 0f }
        setHero(hero.copy(act2 = hero.act2.kragFell(), flask = hero.flask.refill(hero.maxFlask)))
        val mf = magicFind() + 20
        dropItem(spoils(e, minRarity = Rarity.RARE, magicFind = mf), e.pos + Vec2(-0.8f, 0.3f))
        dropItem(spoils(e, minRarity = Rarity.MAGIC, magicFind = mf), e.pos + Vec2(0.8f, 0.3f))
        dropGold(400 + random.nextInt(250), e.pos + Vec2(0f, 1f))
        dropShards(14 + random.nextInt(8), e.pos + Vec2(0.5f, -0.6f))
        repeat(3) { dropOrb(OrbCrafting.randomOrb(loot), e.pos + Vec2(-1f + it, 1.5f)) }
        dropUnmaking(OrbCrafting.UNMAKING_BOSS, e.pos + Vec2(0f, -1f))
        dropRune(e, CrownRunes.KRAG_CHANCE, prime = true, e.pos + Vec2(-1.7f, 1.1f))
        if (crestRandom.nextFloat() < OrbCrafting.BOSS_EXALT_CHANCE) dropOrb(CraftOrb.EXALT, e.pos + Vec2(1.7f, -0.4f))
        dropCrest(RiftCrests.KRAG_CHANCE, e.pos + Vec2(1.7f, 1.1f)) { RiftCrests.kragTier(crestRandom) }
        dropBossUnique(e, KRAG_UNIQUE_CHANCE, e.pos + Vec2(0f, 2.3f))
        events += if (first) GameEvent.Banner("Krag, the Geode Colossus, falls!", "The deeper cavern gate grinds open")
        else GameEvent.Banner("Krag, the Geode Colossus, falls again!", "The deep gate stands open")
        cue(SoundCue.BOSS_DOWN)
        return
      }
      else -> Unit
    }
    val mf = magicFind()
    dropChampionLoot(e, mf)
    if (e.isChampion) dropCrest(if (e.rank == MonsterRank.RARE) RiftCrests.NAMED_CHANCE else RiftCrests.MAGIC_CHANCE, e.pos + Vec2(0f, 1.4f)) {
      if (world.zoneAt(e.home) == Zone.STAR_CROWN_OBSERVATORY) RiftCrests.observatoryTier(crestRandom) else if (world.zoneAt(e.home) == Zone.ASTRAL_CAUSEWAY) RiftCrests.causewayTier(crestRandom) else if (e.type.zone.isAstral) RiftCrests.sanctumTier(crestRandom) else if (e.type.zone.isSpire) RiftCrests.spireTier(e.type.zone.levels.first + e.levelBonus, crestRandom) else RiftCrests.TIERS.first // Session 65
    }
    if (random.nextFloat() < e.type.lootChance * LootGenerator.CREATURE_DROP_RATE * MAIN_PATH_DROP_SCALE * itemQuantity()) {
      dropItem(spoils(e, magicFind = mf), e.pos)
    }
    if (random.nextFloat() < 0.5f) dropGold(e.level + random.nextInt(e.level * 2), e.pos + Vec2(0.4f, 0.3f))
    if (random.nextFloat() < CRYPT_SHARD_CHANCE) dropShards(1 + e.level / 6 + random.nextInt(3), e.pos + Vec2(-0.4f, 0.3f))
    if (!e.isChampion && random.nextFloat() < CRYPT_ORB_CHANCE * OrbCrafting.ORB_DROP_SCALE * MAIN_PATH_DROP_SCALE) dropOrb(campaignOrb(world.zoneAt(e.home)), e.pos + Vec2(0.3f, -0.4f))
  }

  /** Session 16: a slain lair boss opens its Golden Town Portal at [portalSpot], clear of the loot it just dropped. */
  private fun openBossTownPortal(e: Enemy) {
    val lair = Lair.entries.firstOrNull { it.bossType == e.type } ?: return
    val layout = world.lair(lair)
    world.setTownPortal(lair, true, portalSpot(e.pos) { layout.inArena(it) })
  }

  /**
   * Session 16: where a return portal opens after a boss or Rift Guardian dies at [death]: [PORTAL_OFFSET] tiles away
   * (stepping out to [PORTAL_MAX_OFFSET] if needed), on open floor in the same zone, in sight of the death spot, and at
   * least [PORTAL_LOOT_CLEARANCE] from every item, coin, shard and orb on the ground, so no spot within pickup reach of
   * a drop is also within talking reach of the portal (tapping Loot never warps the hero home). The first ring angle
   * points away from the hero, so the loot lies between them and the portal. Falls back to the clearest candidate.
   */
  internal fun portalSpot(death: Vec2, extra: (Vec2) -> Boolean = { true }): Vec2 {
    val zone = world.zoneAt(death)
    val away = death - pos
    val start = if (away.length > 1e-3f) atan2(away.y, away.x) else 0f
    val nearDrops = drops.filter { it.pos.dist(death) < PORTAL_MAX_OFFSET + PORTAL_LOOT_CLEARANCE }.map { it.pos }
    fun clearance(c: Vec2) = nearDrops.minOfOrNull { it.dist(c) } ?: Float.MAX_VALUE
    var best: Vec2? = null
    var bestClear = -1f
    var r = PORTAL_OFFSET
    while (r <= PORTAL_MAX_OFFSET + 1e-3f) {
      for (i in 0 until PORTAL_ANGLES) {
        // Alternate either side of the "away" direction: 0, +1, −1, +2, −2 ... steps.
        val k = (i + 1) / 2 * (if (i % 2 == 0) 1 else -1)
        val a = start + k * (2f * PI.toFloat() / PORTAL_ANGLES)
        val c = death + Vec2(cos(a), sin(a)) * r
        if (world.isSolidAt(c) || world.zoneAt(c) != zone || !extra(c)) continue
        if (world.resolve(c, PORTAL_BODY).dist(c) > 0.05f || !world.lineOfSight(death, c)) continue
        val clear = clearance(c)
        if (clear >= PORTAL_LOOT_CLEARANCE) return c
        if (clear > bestClear) { best = c; bestClear = clear }
      }
      r += 0.5f
    }
    return best ?: world.resolve(death + Vec2(0f, 1.4f), PORTAL_BODY)
  }

  /**
   * Champion spoils: Magic pack members often drop an orb and sometimes a crafting base; a Named Rare always drops 1–2 orbs, a
   * crafting base and a Magic+ item (Session 50: all on the higher [DropTier.ELITE] curve), and has the best odds at a Set piece.
   */
  private fun dropChampionLoot(e: Enemy, mf: Int) {
    if (!e.isChampion) return
    // Session 39: a cellar champion drops under a ceiling 2 levels higher, with twice the odds.
    val more = if (e.inCellar) CELLAR_DROP_SCALE else 1f
    when (e.rank) {
      MonsterRank.MAGIC -> {
        if (random.nextFloat() < MAGIC_ORB_CHANCE * OrbCrafting.ORB_DROP_SCALE * more) dropOrb(campaignOrb(world.zoneAt(e.home)), e.pos + Vec2(0.5f, -0.3f))
        dropUnmaking(OrbCrafting.UNMAKING_MAGIC, e.pos + Vec2(0f, -0.9f))
        if (random.nextFloat() < MAGIC_BASE_CHANCE * more) dropItem(loot.rollBase(dropLevel(e)), e.pos + Vec2(-0.5f, -0.3f))
        if (random.nextFloat() < MAGIC_SET_CHANCE * more) dropItem(loot.rollSetItem(dropLevel(e), heroClass = hero.heroClass), e.pos + Vec2(0f, -0.7f))
      }
      MonsterRank.RARE -> {
        repeat(OrbCrafting.scaledCount(loot, 1 + random.nextInt(2), atLeast = 1)) { dropOrb(campaignOrb(world.zoneAt(e.home)), e.pos + Vec2(-0.5f + it, -0.5f)) }
        if (OrbCrafting.trophyExalt(loot, boss = false)) dropOrb(CraftOrb.EXALT, e.pos + Vec2(0.9f, -0.6f))
        dropUnmaking(OrbCrafting.UNMAKING_RARE, e.pos + Vec2(0f, -0.9f))
        dropItem(loot.rollBase(dropLevel(e)), e.pos + Vec2(-0.7f, 0.5f))
        dropItem(spoils(e, minRarity = Rarity.MAGIC, magicFind = 15 + mf), e.pos + Vec2(0.7f, 0.5f))
        if (random.nextFloat() < RARE_SET_CHANCE * more) dropItem(loot.rollSetItem(dropLevel(e), heroClass = hero.heroClass), e.pos + Vec2(0f, 0.9f))
        events += GameEvent.ChampionSlain(e.displayName)
      }
      MonsterRank.NORMAL -> Unit
    }
  }

  /**
   * Respawn timers. Session 10: with [AUTO_RESPAWN] off (the default) normal creatures, champions and
   * Wing Wardens never come back on their own ([Float.POSITIVE_INFINITY]): a cleared wing stays cleared
   * until the waystone's Reset Region, a campfire rest or a death. Bosses keep [BOSS_RESPAWN]. With it
   * on, the Session 6 windows apply: [ENEMY_RESPAWN_MIN]–[ENEMY_RESPAWN_MAX] s for a normal creature,
   * [CHAMPION_RESPAWN_MIN]–[CHAMPION_RESPAWN_MAX] s for a champion.
   */
  fun respawnDelay(e: Enemy): Float = when {
    e.type.isBoss -> BOSS_RESPAWN
    !AUTO_RESPAWN -> Float.POSITIVE_INFINITY
    e.isChampion -> CHAMPION_RESPAWN_MIN + respawnRandom.nextFloat() * (CHAMPION_RESPAWN_MAX - CHAMPION_RESPAWN_MIN)
    else -> ENEMY_RESPAWN_MIN + respawnRandom.nextFloat() * (ENEMY_RESPAWN_MAX - ENEMY_RESPAWN_MIN)
  }

  /** Session 89: an orb from a creature or chest of [z]: Acts I–III's own weights ([OrbCrafting.campaignOrb]), everyone's elsewhere. */
  internal fun campaignOrb(z: Zone): CraftOrb =
    if (z.isAstral || z == Zone.SHATTERED_RIFT || z == Zone.STAR_VISION || z == Zone.PROVING_GROUND) OrbCrafting.randomOrb(loot) else OrbCrafting.campaignOrb(loot)

  internal fun dropOrb(orb: CraftOrb, at: Vec2) {
    val drop = LootDrop(nextDropId++, at, null, orb = orb)
    drops += drop
    if (drop.isChase) announceChase(drop)
  }

  /** Session 55: a jackpot has hit the ground: its bright chime (over everything else) and a toast; the pillar and plate are the renderer's. */
  private fun announceChase(d: LootDrop) {
    cue(SoundCue.CHASE_DROP)
    events += GameEvent.Starlight("✦ ${d.chaseName}!", tint = d.chaseColor)
  }

  internal fun dropItem(item: Item, at: Vec2) {
    val drop = LootDrop(nextDropId++, at, item)
    drops += drop
    if (drop.isChase) announceChase(drop) else if (item.rarity >= Rarity.RARE && lootVisible(drop)) cue(SoundCue.LOOT)
  }

  internal fun dropGold(amount: Int, at: Vec2) {
    val gold = findScaled(if (blessing == ShrineKind.FORTUNE) amount * 2 else amount)
    drops += LootDrop(nextDropId++, at, null, gold = gold)
  }

  internal fun dropShards(amount: Int, at: Vec2) {
    drops += LootDrop(nextDropId++, at, null, shards = findScaled(amount))
  }

  /** Session 13: Gold & Shard Find (the Stone of Gordon) grows every gold and shard drop. */
  private fun findScaled(amount: Int): Int =
    if (stats.findPct <= 0) amount else (amount * (1f + stats.findPct / 100f)).roundToInt().coerceAtLeast(amount)

  /** Session 8: a side quest's token (scout tag, censer, ember core, ledger) for the magnet to collect. */
  private fun dropToken(q: SideQuest, at: Vec2) {
    drops += LootDrop(nextDropId++, at, null, token = q)
  }

  /**
   * Each running token quest whose creatures [e] belongs to may drop its token. Session 12: so may a token
   * quest on offer but not yet taken (rolled on [tokenRandom]); those tokens are tallied in the hero's
   * [com.example.froddom.domain.QuestLedger] and count the moment the quest is accepted.
   */
  private fun dropQuestTokens(e: Enemy) {
    for ((q, st) in hero.sideQuests) {
      if (q.objective != SideObjective.TOKENS || st.stage != QuestStage.ACTIVE) continue
      if (e.type.art !in killTargets(q) && e.type !in killTargets(q)) continue
      val pending = drops.count { it.token == q }
      if (st.progress + pending >= q.target) continue
      if (random.nextFloat() < tokenChance(q)) dropToken(q, e.pos + Vec2(0f, 0.6f))
    }
    for (q in SideQuest.entries) {
      if (q.objective != SideObjective.TOKENS || QuestBoard.state(hero, q).stage != QuestStage.NOT_STARTED || !q.available(hero)) continue
      if (e.type.art !in killTargets(q) && e.type !in killTargets(q)) continue
      val pending = drops.count { it.token == q }
      if (hero.ledger.tokens(q) + pending >= q.target) continue
      if (tokenRandom.nextFloat() < tokenChance(q)) dropToken(q, e.pos + Vec2(0f, 0.6f))
    }
  }

  /**
   * Session 14 Loot Filter (was Session 8's "Hide Normal Gear"): gear the hero's [LootFilter] rejects is neither
   * drawn nor offered to the Loot button (it stays on the ground, so loosening the filter shows it again). Gold,
   * shards, orbs and quest tokens are never filtered, nor are Set and Relic items.
   */
  fun lootVisible(d: LootDrop): Boolean = d.item?.let { hero.lootFilter.shows(it, hero.heroClass) } ?: true

  /** Whether [d] gets the Loot Filter's gold class-base star. */
  fun lootHighlighted(d: LootDrop): Boolean = d.item?.let { hero.lootFilter.highlights(it, hero.heroClass) } == true

  fun setLootFilter(filter: LootFilter) {
    if (hero.lootFilter != filter) setHero(hero.copy(lootFilter = filter))
  }

  /** How close gold, shards and orbs must be to be picked up (Swift Scavenger widens it). */
  fun currencyPickupRadius(): Float =
    GOLD_PICKUP_RADIUS * (if (hero.has(Keystone.SWIFT_SCAVENGER)) Keystone.SCAVENGER_PICKUP else 1f) * pickupScale()

  /** Session 35: Gold Pickup Radius (the Gilded Dowsing Satchel) widens both the reach and the magnet. */
  private fun pickupScale(): Float = 1f + stats.pickupRadiusPct / 100f

  /** Session 8 Auto-Currency Magnet: how far away gold, shards, orbs and quest tokens start drifting in. */
  fun magnetRadius(): Float = MAGNET_RADIUS * (if (hero.has(Keystone.SWIFT_SCAVENGER)) Keystone.SCAVENGER_PICKUP else 1f) * pickupScale()

  /**
   * Gold, Forge Shards, Crafting Orbs and quest tokens are vacuumed up: within [magnetRadius] they fly
   * to the hero, and within [currencyPickupRadius] they are collected, with no Loot tap.
   */
  private fun pickUpCurrency(dt: Float) {
    val reach = currencyPickupRadius()
    val magnet = magnetRadius()
    var near: MutableList<LootDrop>? = null
    for (d in drops) {
      if (!d.isCurrency || d.age <= (if (d.isChase) CHASE_LINGER else 0.3f)) continue
      val dist = d.pos.dist(pos)
      if (dist < reach) {
        (near ?: mutableListOf<LootDrop>().also { near = it }) += d
      } else if (dist < magnet && !heroDead) {
        val speed = MAGNET_SPEED * (1f + (magnet - dist) / magnet)
        d.pos = d.pos + (pos - d.pos).normalized() * minOf(speed * dt, dist)
      }
    }
    for (d in near ?: return) {
      drops.remove(d)
      var next = hero.copy(gold = hero.gold + d.gold, forgeShards = hero.forgeShards + d.shards)
      if (d.orb != null) next = next.copy(orbs = next.orbs.add(d.orb))
      if (d.offering != null) next = next.addOffering(d.offering)
      if (d.apexKey) next = Apex.addKeys(next, 1)
      if (d.token != null) next = QuestBoard.advance(next.copy(ledger = next.ledger.onToken(d.token))) { it == d.token }
      setHero(next)
      cue(SoundCue.COIN)
      if (d.gold > 0) float("+${d.gold} gold", d.pos, FloatKind.GOLD)
      if (d.shards > 0) float("+${d.shards} shards", d.pos + Vec2(0f, -0.4f), FloatKind.SHARDS)
      if (d.orb != null) float("+${d.orb.displayName}", d.pos + Vec2(0f, -0.7f), FloatKind.ORB, 1.3f)
      if (d.apexKey) float("+${Apex.KEY}", d.pos + Vec2(0f, -0.7f), FloatKind.ORB, 1.3f)
      if (d.offering != null) float("+${d.offering.displayName}", d.pos + Vec2(0f, -0.7f), FloatKind.ORB, 1.3f)
      if (d.token != null) {
        val st = QuestBoard.state(hero, d.token)
        val active = st.stage == QuestStage.ACTIVE || st.stage == QuestStage.READY_TO_TURN_IN
        val progress = if (active) st.progress else minOf(hero.ledger.tokens(d.token), d.token.target)
        float("+${d.token.tokenName} ($progress/${d.token.target})", d.pos + Vec2(0f, -0.7f), FloatKind.ORB, 1.4f)
        events += GameEvent.QuestToken(d.token, progress, accepted = active)
      }
    }
  }

  // ---- Session 8: the side-quest board ----

  fun acceptSideQuest(q: SideQuest): Boolean = QuestBoard.accept(hero, q)?.let { setHero(it); true } ?: false

  /** Pays a finished side quest: gold and shards, XP and random orbs. Returns the orbs given, or null. */
  fun turnInSideQuest(q: SideQuest): List<CraftOrb>? {
    var next = QuestBoard.turnIn(hero, q) ?: return null
    val orbs = List(q.rewardOrbs) { OrbCrafting.randomOrb(loot) }
    orbs.forEach { next = next.copy(orbs = next.orbs.add(it)) }
    setHero(next)
    gainXp(q.rewardXp)
    return orbs
  }

  private fun advanceSide(which: (SideQuest) -> Boolean) {
    val next = QuestBoard.advance(hero, which = which)
    if (next !== hero) setHero(next)
  }

  /** When the last "CRIT!" went up, and the last DODGE (standing in a floor hazard mid-dash would stack them). */
  private var critCalledAt = -9f
  private var dodgedAt = -9f

  private fun float(text: String, at: Vec2, kind: FloatKind, duration: Float = 0.9f, drift: Float = 0f, angle: Float = Float.NaN) {
    val jitter = Vec2((random.nextFloat() - 0.5f) * 0.5f, 0f)
    if (kind == FloatKind.DODGE) {
      if (time - dodgedAt < CALLOUT_GAP) return
      dodgedAt = time
    }
    floats += FloatingText(text, at + jitter, kind, duration, drift, angle)
    if (floats.size > MAX_FLOATS) floats.removeAt(0)
  }

  // =====================================================================================
  // Creature AI
  // =====================================================================================

  private fun heroTargetable(): Boolean = !heroDead && !inHaven

  /** Session 95: does the hero stand in one of the four towns ([World.isTown])? There they may sell from the Pack, and only stroll and dash. */
  val inTown: Boolean get() = zone.safe || world.isTown(pos)

  /** Session 95: the townsperson of [kind] nearest the hero: whose stall or forge a dialog is showing. */
  fun keeper(kind: NpcKind): Npc = world.fixedNpcs.filter { it.kind == kind }.minBy { it.pos.dist(pos) }

  /** Session 60: is the hero somewhere no creature will touch them: a hub, the Hearth Outpost inside Act III's first region, or (Session 61) the Belfry's Mid-Spire Landing? */
  val inHaven: Boolean get() = zone.safe || world.inSanctuary(pos)

  /**
   * Session 87: the hero stands in a haven and nothing at all is going on: no blow, cast, spin, dash or fall in the last moments, nothing in the air or burning on the
   * ground, no creature near and none on the prowl within sight. Only how often the game is drawn hangs on it (`GameViewModel.idling`), never a rule.
   */
  val tranquil: Boolean get() = inHaven && !heroDead && !walking && dashTimer <= 0f && cycloneTimer <= 0f && minOf(sinceCombat, sinceAction, sinceHurt) > TRANQUIL_SECONDS &&
    projectiles.isEmpty() && hazards.isEmpty() && hexFields.isEmpty() && wards.isEmpty() && smokes.isEmpty() && snares.isEmpty() && embers.isEmpty() && effects.isEmpty() &&
    enemies.none { it.alive && it.pos.dist(pos) < if (it.state == AiState.IDLE) TRANQUIL_NEAR else TRANQUIL_PROWL }

  /**
   * Session 88: puts [e], who stood at [before], where its step may really take it: along the walls and never through one, out of Oakhaven and the sanctuaries, and on its island if it
   * holds one. Every creature comes through here. The ones with a mind of their own ([deepChase]) used to skip it, and walked out over the spire's open sky.
   */
  private fun settle(e: Enemy, before: Vec2) {
    if (e.pos == before && (e.stunTimer > 0f || e.type.speed <= 0f || e.veiled)) return
    val r = e.type.radius
    // A blink or a pop home is no walk: it need only end on open floor.
    var p = if (e.pos.dist(before) > LONGEST_STEP) world.resolve(e.pos, r) else world.slide(before, e.pos, r)
    p = world.pushOutOfHub(p, r) // Creatures never set foot in Oakhaven Watch.
    if (world.inSanctuary(p)) p = world.pushOutOfSanctuary(p, r) // Session 60: nor in the Hearth Outpost (61: nor on the Belfry's landing)
    e.post?.let { p = holdPost(e, it, p) } // Session 52: an island's guard never leaves it
    e.pos = if (world.isSolidAt(p)) (if (world.isSolidAt(before)) world.openSpot(p, r) else before) else p
  }

  private fun updateEnemy(e: Enemy, dt: Float) {
    e.sinceAction += dt
    val before = e.pos
    stepEnemy(e, dt)
    if (e.alive) settle(e, before)
    e.moving = e.alive && e.pos.dist(before) > 0.02f * dt
  }

  /**
   * Session 30: where a trail patrol is headed just now: a point of its trail within [PATROL_REACH] of its home, the same one for the
   * whole pack and a new one every [PATROL_SECONDS]. Null for everyone who keeps to a camp.
   */
  private fun patrolStop(e: Enemy): Vec2? {
    // Session 43: a Proving Ground guard walks its landing there and back.
    e.patrolBeat?.let { beat -> return if ((time / PROVING_PATROL_SECONDS).toInt() % 2 == 0) beat.last() else beat.first() }
    val beat = (if (e.id < eliteStart) world.beatOf(e.id) else null) ?: return null
    val stretch = beat.filter { it.dist(e.home) < PATROL_REACH }.ifEmpty { return null }
    // There and back again: the far end of the stretch, then the near one.
    return if ((time / PATROL_SECONDS).toInt() % 2 == 0) stretch.last() else stretch.first()
  }

  /** Session 89: on to the next stop of its round, a pause there, and on again. Its home is the last stop it reached, so it can be led no further from there than anyone from a camp. */
  private fun walkRound(e: Enemy, dt: Float, speed: Float) {
    val stops = e.round ?: return
    val to = stops[e.roundStop]
    val d = to - e.pos
    if (d.length > ROUND_REACH) {
      e.pos += d.normalized() * (speed * Deepdelve.WARDEN_STRIDE * dt)
      e.facing = d.angle
      e.wanderTimer = Deepdelve.WARDEN_PAUSE
      return
    }
    e.home = to
    e.wanderTimer -= dt
    if (e.wanderTimer <= 0f) e.roundStop = (e.roundStop + 1) % stops.size
  }

  private fun stepEnemy(e: Enemy, dt: Float) {
    if (!e.alive) {
      if (e.type == EnemyType.VOID_TENDRIL) return // Session 49: Tendrils never regrow by themselves
      if (e.pooled) return // pooled summons only come back when called; Rift creatures die with their Rift
      // Session 9: a region's clock only runs while the hero is in it, so a town trip (to sell, salvage or
      // stash) doesn't repopulate it. Only [resetRegion], a campfire rest or a death brings everyone back.
      if (regionOfHome(e) != heroRegion()) return
      e.respawnTimer -= dt
      if (e.respawnTimer <= 0f && e.home.dist(pos) > 14f) {
        e.reset()
        rollChampions(listOf(e))
      }
      return
    }
    if (e.veilTimer > 0f) {
      // Session 13: Vane between the two ends of a Shadow-Step: gone, then back with a burst of violet smoke.
      e.veilTimer -= dt
      if (e.veilTimer <= 0f) {
        e.veilTimer = 0f
        e.pos = e.veilTarget
        e.state = AiState.CHASE
        e.attackTimer = maxOf(e.attackTimer, 0.5f)
        e.sinceAction = 0f
        effects += Fx(FxKind.SHADOW_STEP, e.pos, 0f, 1.6f, 0.6f)
      }
      return
    }
    if (e.stunTimer > 0f) {
      e.stunTimer -= dt
      if (e.stunTimer <= 0f) {
        e.dazzled = false
        e.staggered = false
      }
      return
    }
    // Session 45: a Blight-Geode is inert crystal; a beetle's splinter volley has a cooldown.
    if (e.type.isTotem) return
    if (e.type == EnemyType.VESPERA && !e.awake) return // Session 49: asleep behind her ward
    e.shardTimer = (e.shardTimer - dt).coerceAtLeast(0f)
    val slow = if (e.slowTimer > 0f) e.slowFactor else 1f
    e.slowTimer = (e.slowTimer - dt).coerceAtLeast(0f)
    val speed = e.type.speed * slow * (if (e.enraged) 1.2f else 1f) * e.speedMultiplier * e.hasteMul
    val toHero = pos - e.pos
    val dist = toHero.length
    val leash = leashOf(e)
    // Session 6 leash regen: slow (8% Max HP/s), and only once it has been left alone for 2.5 s.
    if (e.state == AiState.RETURN || e.state == AiState.IDLE) {
      e.calmTimer += dt
      if (e.calmTimer >= LEASH_REGEN_DELAY && e.hp < e.maxHp) e.hp = (e.hp + e.maxHp * LEASH_REGEN_PCT * dt).coerceAtMost(e.maxHp)
    }

    when (e.state) {
      AiState.IDLE -> {
        if (e.struck && e.hp >= e.maxHp) e.struck = false // Session 115: healed and calm again, its next fight is a new one
        // Gargoyles and brass automatons stand still until something wakes them.
        if (e.round != null) walkRound(e, dt, speed)
        else if (e.type != EnemyType.STONE_GARGOYLE && e.type != EnemyType.BRASS_AUTOMATON) {
          e.wanderTimer -= dt
          if (e.wanderTimer <= 0f) {
            e.wanderTimer = 2f + random.nextFloat() * 3f
            e.wanderTarget = (patrolStop(e) ?: e.home) + Vec2((random.nextFloat() - 0.5f) * 3f, (random.nextFloat() - 0.5f) * 3f)
            // Session 43: the Proving Ground's guards keep to their beat (no jitter off it, so never into the fen).
            e.patrolBeat?.let { e.wanderTarget = patrolStop(e)!!; e.wanderTimer = 0.5f }
          }
          val d = e.wanderTarget - e.pos
          if (d.length > 0.2f) {
            e.pos += d.normalized() * (speed * (if (e.patrolBeat != null || e.id < eliteStart && world.beatOf(e.id) != null) PATROL_PACE else 0.35f) * dt)
            e.facing = d.angle
          }
        }
        if (heroTargetable() && dist < e.type.aggroRange && world.lineOfSight(e.pos, pos)) e.state = AiState.CHASE
      }
      AiState.CHASE -> {
        if (!heroTargetable() || e.pos.dist(e.home) > leash || world.zoneAt(e.pos) != zone || e.post != null && dist > POST_SIGHT) {
          e.state = AiState.RETURN
          e.returnTimer = 0f
          e.calmTimer = 0f
          return
        }
        if (e.type == EnemyType.CRYSTAL_SALAMANDER) {
          // Session 49: heavy behind its shield, it turns slowly, so a quick hero gets round its guard.
          val turn = CombatEngine.angleDiff(toHero.angle, e.facing)
          e.facing += turn.coerceIn(-SHIELD_TURN * dt, SHIELD_TURN * dt)
        } else {
          e.facing = toHero.angle
        }
        e.attackTimer -= dt
        championPowers(e, dt, dist)
        if (e.type.isBoss && e.type != EnemyType.VESPERA && e.type != EnemyType.ARCHON_SOLARIUS && e.type != EnemyType.STAR_SEER_AELIRA && e.type != EnemyType.LORD_MALAKOR && e.type != EnemyType.SOVEREIGN_AURELION && e.type.zone != Zone.STAR_VISION) {
          e.specialTimer -= dt
          val inReach = when (e.type) {
            EnemyType.ABBOT_HOLLOWBONE -> dist < Enemy.BONE_NOVA_RADIUS - 0.6f
            // Session 13: his old long-range lunge became the recurring line charge (updateGrimfangCharge).
            EnemyType.GRIMFANG -> dist < Enemy.BOSS_SLAM_RADIUS + 0.4f
            else -> dist < 9f
          }
          if (e.specialTimer <= 0f && inReach) {
            startWindup(e, bossSpecial(e, dist))
            e.specialTimer = if (e.enraged) 3.8f else 5.5f
            return
          }
        }
        if (deepChase(e, dt, speed, toHero, dist)) return
        val reach = e.type.attackRange + HERO_RADIUS
        if (e.type == EnemyType.VANE_SHADOW) {
          // Session 49: a Shadow Clone throws its bolts on the way in, then cuts at arm's length.
          val close = dist <= CLONE_REACH + HERO_RADIUS
          if (e.attackTimer <= 0f && dist <= reach) startWindup(e, if (close) AttackKind.SLASH else AttackKind.WISP)
          else if (!close) e.pos += toHero.normalized() * (speed * dt)
        } else if (e.type == EnemyType.CRYSTAL_SALAMANDER) {
          if (dist > reach) e.pos += toHero.normalized() * (speed * dt)
          else if (e.attackTimer <= 0f && abs(CombatEngine.angleDiff(toHero.angle, e.facing)) < THRUST_AIM) thrustInFormation(e)
        } else if (dist <= reach) {
          if (e.type.ranged && dist < 3.5f) {
            e.pos -= toHero.normalized() * (speed * 0.8f * dt) // keep its distance
          }
          if (e.attackTimer <= 0f) startWindup(e, basicAttack(e.type))
        } else {
          e.pos += toHero.normalized() * (speed * dt)
        }
      }
      AiState.WINDUP -> {
        // Session 58: Krag's lane follows the hero until just before he runs.
        if (e.pendingAttack == AttackKind.BULL_CHARGE && e.windupTimer > KragFight.LOCK) aimBullCharge(e, standingGeodes())
        e.windupTimer -= dt
        if (e.windupTimer <= 0f) resolveAttack(e)
      }
      AiState.LUNGING -> if (e.pendingAttack == AttackKind.BULL_CHARGE) runBullCharge(e, dt) else {
        val step = minOf(LUNGE_SPEED * dt, e.lungeLeft)
        if (e.pendingAttack == AttackKind.BLAZING_DASH) burnBehind(e, step)
        e.pos += e.lungeDir * step
        e.lungeLeft -= step
        if (!e.lungeHit && e.pos.dist(pos) < e.type.radius + HERO_RADIUS + 0.3f) {
          e.lungeHit = true
          if (e.pendingAttack == AttackKind.SERPENT_LUNGE || e.pendingAttack == AttackKind.BLAZING_DASH) hurtHero(slam(e, e.pendingAttack!!), e)
          else if (e.pendingAttack == AttackKind.FALCON_DASH) {
            // Session 60: the dash ends in the first cut; the second follows a beat later (duel).
            e.lungeLeft = 0f
            scimitar(e)
          }
          else hurtHero(e.feat * (if (e.pendingAttack == AttackKind.CHARGE) CHARGE_HIT else if (e.pendingAttack == AttackKind.SPEAR_DASH) Enemy.SPEAR_DASH_HIT else if (e.pendingAttack == AttackKind.TALON_DASH) CorvusFight.DASH_HIT else 1.8f), e)
        }
        // The charge stops at the first wall rather than grinding along it.
        if (world.isSolidAt(e.pos + e.lungeDir * (e.type.radius + 0.2f))) e.lungeLeft = 0f
        if (e.lungeLeft <= 0f && e.pendingAttack == AttackKind.FALCON_DASH) e.secondCut = Enemy.CUT_GAP
        val talon = e.lungeLeft <= 0f && e.pendingAttack == AttackKind.TALON_DASH
        if (e.lungeLeft <= 0f) e.pendingAttack = null
        if (e.lungeLeft <= 0f) e.state = AiState.CHASE
        if (talon) { afterTalonDash(e); return }
        // Session 49: Vespera's lunges come in a quick chain, each aimed anew.
        if (e.lungeLeft <= 0f && e.chain > 0) {
          e.chain--
          startWindup(e, AttackKind.SERPENT_LUNGE)
        }
      }
      AiState.RETURN -> {
        val d = e.home - e.pos
        e.returnTimer += dt
        if (d.length < 0.4f) {
          e.state = AiState.IDLE
        } else if (e.type == EnemyType.KRAG) {
          walkKrag(e, e.home, speed * 1.3f * dt, dt, geodeBlocks()) // Session 51: on foot all the way, round every corner
          e.facing = ((e.route.firstOrNull() ?: e.home) - e.pos).angle
        } else if (e.returnTimer > RETURN_GIVE_UP) {
          e.snapHome() // stuck behind a wall or pillar: pop home (wounds and all) rather than grind against it
          return
        } else {
          e.pos += d.normalized() * (speed * 1.3f * dt)
          e.facing = d.angle
        }
        if (heroTargetable() && dist < e.type.aggroRange * 0.6f && e.pos.dist(e.home) < leash * 0.5f && world.lineOfSight(e.pos, pos)) {
          e.state = AiState.CHASE
        }
      }
      AiState.DEAD -> Unit
    }
  }

  /** How far a creature chases from home before going back (Session 6: +40%, 18.2 tiles; bosses 15.4). */
  fun leashOf(e: Enemy): Float = if (e.type == EnemyType.KRAG) KragTactics.LEASH else if (e.type.isBoss) BOSS_LEASH_RADIUS else if (e.guardOf >= 0) GUARD_LEASH else LEASH_RADIUS

  /** Molten champions leave burning footprints; Arcane ones loose slow orbs that home in on the hero and burst on touch. */
  private fun championPowers(e: Enemy, dt: Float, dist: Float) {
    if (e.has(MonsterMod.MOLTEN)) {
      e.trailTimer -= dt
      if (e.trailTimer <= 0f) {
        e.trailTimer = Champions.TRAIL_INTERVAL
        hazards += Hazard(HazardKind.FLAME_TRAIL, e.pos, Champions.TRAIL_RADIUS, Champions.TRAIL_SECONDS, e.damage * Champions.TRAIL_DAMAGE, e.level)
      }
    }
    if (e.has(MonsterMod.ARCANE)) {
      e.orbTimer -= dt
      if (e.orbTimer <= 0f && dist < 9f && world.lineOfSight(e.pos, pos)) {
        e.orbTimer = Champions.ORB_INTERVAL
        hazards += Hazard(HazardKind.ARCANE_ORB, e.pos + (pos - e.pos).normalized() * 0.6f, Champions.ORB_RADIUS, Champions.ORB_SECONDS, e.damage * Champions.ORB_DAMAGE, e.level)
      }
    }
    if (hazards.size > MAX_HAZARDS) hazards.subList(0, hazards.size - MAX_HAZARDS).clear()
  }

  private var realmBurstAt = -9f
  private var cloudAt = -9f

  private fun updateHazards(dt: Float) {
    forEachSnapshot(hazards, hazardPass) { h ->
      h.timeLeft -= dt
      threat = h.kind.name // Session 63: until the end of this pass
      when (h.kind) {
        HazardKind.FLAME_TRAIL, HazardKind.SLAG_POOL, HazardKind.SPORE_PUFF -> {
          h.tick -= dt
          if (h.tick <= 0f && !heroDead && h.pos.dist(pos) < h.radius + HERO_RADIUS) {
            h.tick = HAZARD_TICK
            hurtHero(h.damage * HAZARD_TICK, null, h.level)
          }
        }
        // Session 51: a bite every HAZARD_TICK while the hero stands on the split ground, never through a wall.
        HazardKind.SEISMIC_FISSURE -> {
          h.tick -= dt
          if (h.tick <= 0f && !heroDead && inFissure(h, pos)) {
            h.tick = HAZARD_TICK
            hurtHero(h.damage * HAZARD_TICK, null, h.level)
          }
        }
        HazardKind.MOLTEN_NOVA -> if (h.timeLeft <= 0f) {
          effects += Fx(FxKind.BOSS_SLAM, h.pos, 0f, h.radius, 0.45f)
          if (!heroDead && h.pos.dist(pos) <= h.radius + HERO_RADIUS) hurtHero(h.damage, null, h.level)
        }
        HazardKind.BONE_RING -> if (h.tick == 0f && h.total - h.timeLeft >= RING_FUSE) {
          h.tick = 1f // burst once; the rest of its life is the fade
          effects += Fx(FxKind.SHADOW_SLAM, h.pos, 0f, h.radius, 0.5f)
          if (!heroDead && h.pos.dist(pos) <= h.radius + HERO_RADIUS) hurtHero(h.damage, abbot.takeIf { it.alive }, h.level)
        }
        HazardKind.SCRAP_RING -> if (h.tick == 0f && !heroDead) {
          // Swept over this frame (gaps are safe), it strikes once; a dash's invulnerability dodges it.
          if (ScrapVortex.sweeps(h.pos, h.angle, h.age - dt, h.age, pos, HERO_RADIUS)) {
            h.tick = 1f
            effects += Fx(FxKind.BOSS_SLAM, pos, 0f, 0.9f, 0.4f)
            hurtHero(h.damage, foreman.takeIf { it.alive }, h.level)
          }
        }
        // Session 39: Vane's Sanctified Judgment Circles erupt once their glow runs out; his Void-Lantern Wave strikes whoever it passes.
        HazardKind.JUDGMENT_CIRCLE -> if (h.tick == 0f && h.age >= CIRCLE_FUSE) {
          h.tick = 1f
          effects += Fx(FxKind.JUDGEMENT, h.pos, 0f, h.radius, 0.5f)
          if (!heroDead && h.pos.dist(pos) <= h.radius + HERO_RADIUS) hurtHero(h.damage, null, h.level)
        }
        HazardKind.SPORE_BLOOM, HazardKind.ROCKFALL, HazardKind.STARFALL, HazardKind.ASTRAL_WELL, HazardKind.VOID_BOLT, HazardKind.HEAVEN_FIST -> if (h.tick == 0f && h.age >= h.fuse) {
          h.tick = 1f
          effects += Fx(if (h.kind == HazardKind.ROCKFALL) FxKind.BOSS_SLAM else FxKind.SHADOW_SLAM, h.pos, 0f, h.radius, 0.45f)
          if (!heroDead && h.pos.dist(pos) <= h.radius + HERO_RADIUS) hurtHero(h.damage, null, h.level)
        }
        // Session 99: the realm Guardians'. Bursts that lie side by side and go off together strike a hero once between them.
        HazardKind.BRIAR_BURST, HazardKind.BRINE_SPOUT, HazardKind.WIND_MINE, HazardKind.SUN_PILLAR, HazardKind.RIFT_METEOR, HazardKind.CROWN_PILLAR -> if (h.tick == 0f && h.age >= h.fuse) {
          h.tick = 1f
          if (!heroDead && h.pos.dist(pos) <= h.radius + HERO_RADIUS && time - realmBurstAt > BURST_GRACE) {
            realmBurstAt = time
            hurtHero(h.damage, null, h.level)
          }
        }
        HazardKind.SPORE_CLOUD -> if (h.age >= VisionGuardianFight.CLOUD_FUSE) {
          h.tick -= dt
          if (h.tick <= 0f && !heroDead && h.pos.dist(pos) < h.radius) {
            h.tick = HAZARD_TICK
            // Two clouds are no worse than one.
            if (time - cloudAt > HAZARD_TICK * 0.9f) { cloudAt = time; hurtHero(h.damage * HAZARD_TICK, null, h.level) }
          }
        }
        HazardKind.BRASS_BEAM -> if (h.tick == 0f && !heroDead && h.age - dt < h.fuse &&
          VisionGuardianFight.beamStrikes(h.pos, h.angle, h.way, h.age - dt, h.age, pos, HERO_RADIUS) && world.lineOfSight(h.pos, pos)) {
          h.tick = 1f
          hurtHero(h.damage, visionGuardian.takeIf { it.alive }, h.level)
        }
        // Session 103: Aetherion's three. The beam and the ring strike once each, and neither through a wall.
        HazardKind.PRISM_BEAM -> if (h.tick == 0f && !heroDead && h.age - dt < h.fuse &&
          ApexFight.beamStrikes(h.pos, h.angle, h.way, h.age - dt, h.age, h.fuse, pos, HERO_RADIUS) && world.lineOfSight(h.pos, pos)) {
          h.tick = 1f
          hurtHero(h.damage, visionGuardian.takeIf { it.alive }, h.level)
        }
        HazardKind.ECLIPSE_RING -> if (h.tick == 0f && !heroDead && h.age - dt < h.fuse && ApexFight.novaStrikes(h.pos.dist(pos), h.age - dt, h.age, HERO_RADIUS) && world.lineOfSight(h.pos, pos)) {
          h.tick = 1f
          hurtHero(h.damage, visionGuardian.takeIf { it.alive }, h.level)
        }
        // Session 71: the Star-Lance strikes once whoever it passes over; a dash's invulnerability slips it.
        HazardKind.STAR_BEAM -> if (h.tick == 0f && !heroDead && h.age - dt < h.fuse && AurelionFight.beamStrikes(h.pos, h.angle, h.way, h.age - dt, h.age, pos, HERO_RADIUS)) {
          h.tick = 1f
          hurtHero(h.damage, aurelion.takeIf { it.alive }, h.level)
        }
        // Session 70: a crack strikes along its whole length; a rift drags at the hero until it bursts.
        HazardKind.VOID_FISSURE -> if (h.tick == 0f && h.age >= h.fuse) {
          h.tick = 1f
          if (!heroDead && AstralCauseway.strikes(h.pos, h.angle, h.radius, pos, HERO_RADIUS)) hurtHero(h.damage, null, h.level)
        }
        HazardKind.VOID_RIFT -> if (h.age < h.fuse) {
          if (!heroDead && !helpless && dashTimer <= 0f) pos = world.resolve(pos + MalakorFight.pull(h.pos, pos, dt), HERO_RADIUS)
        } else if (h.tick == 0f) {
          h.tick = 1f
          effects += Fx(FxKind.SHADOW_SLAM, h.pos, 0f, h.radius, 0.5f)
          cue(SoundCue.SPLINTER)
          if (!heroDead && h.pos.dist(pos) <= h.radius + HERO_RADIUS) hurtHero(h.damage, null, h.level)
        }
        // Session 52: a Tendril's pulse throws back and slows whoever is still in its light when it bursts (not through a wall).
        HazardKind.VOID_PULSE -> if (h.tick == 0f && h.age >= h.fuse) {
          h.tick = 1f
          effects += Fx(FxKind.SHADOW_SLAM, h.pos, 0f, h.radius, 0.45f)
          if (!heroDead && h.pos.dist(pos) <= h.radius + HERO_RADIUS && world.lineOfSight(h.pos, pos) && hurtHero(h.damage, null, h.level) && !heroDead) {
            pulseSlowTimer = PULSE_SLOW_SECONDS
            knockBack((pos - h.pos).normalized().let { if (it == Vec2.ZERO) Vec2(0f, 1f) else it }, h.level, PULSE_KNOCK, slams = false)
          }
        }
        HazardKind.VOID_WAVE -> if (h.tick == 0f && !heroDead) {
          val sweep = h.sweep
          if (sweep != null && VoidWave.sweeps(sweep, h.age - dt, h.age, pos, HERO_RADIUS)) {
            h.tick = 1f
            effects += Fx(FxKind.SHADOW_SLAM, pos, 0f, 0.9f, 0.4f)
            hurtHero(h.damage, null, h.level)
          }
        }
        // Session 92: one blow and it is spent, as a bolt is (a dodged or blocked one too); a wall, trunk or pillar bursts it as well.
        HazardKind.ARCANE_ORB -> if (!heroDead) {
          h.pos = h.pos + (pos - h.pos).normalized() * (Champions.ORB_SPEED * dt)
          val touches = h.pos.dist(pos) <= h.radius + HERO_RADIUS
          if (touches || world.blocksProjectile(h.pos)) {
            h.timeLeft = 0f // gone at the end of this very pass
            effects += Fx(FxKind.SHADOW_STEP, h.pos, 0f, h.radius, 0.4f)
            if (touches) hurtHero(h.damage, null, h.level)
          }
        }
      }
    }
    threat = null
    hazards.removeAll { it.timeLeft <= 0f }
  }

  /** Session 51: is [p] on the ground a Geode Slam has split (the slam's own arc)? */
  fun inFissure(h: Hazard, p: Vec2): Boolean =
    CombatEngine.inArc(h.pos, h.angle, p, h.radius, Enemy.GEODE_SLAM_ARC, HERO_RADIUS) && world.lineOfSight(h.pos, p)

  private fun basicAttack(t: EnemyType): AttackKind = if (t == EnemyType.VANE_SHADOW || t == EnemyType.VANE_MIRROR) AttackKind.WISP else when (RealmKin.of(t).art) {
    EnemyType.BRIAR_TOAD -> AttackKind.SPIT
    EnemyType.BRIAR_BOAR -> AttackKind.GORE
    EnemyType.ABBEY_RAT_KNIGHT -> AttackKind.SLASH
    EnemyType.CANDLE_WRAITH -> AttackKind.WISP
    EnemyType.STONE_GARGOYLE, EnemyType.BRASS_AUTOMATON, EnemyType.CLOCKWORK_SENTINEL -> AttackKind.STONE_SWIPE
    EnemyType.CINDER_ELEMENTAL, EnemyType.OWL_MAGUS -> AttackKind.WISP
    EnemyType.HEDGE_KNIGHT, EnemyType.FOREMAN_IRONWHISKER, EnemyType.INQUISITOR_VANE -> AttackKind.SLASH
    EnemyType.DREAD_BADGER -> AttackKind.GORE
    EnemyType.LUNAR_SILKMOTH -> AttackKind.WISP
    EnemyType.CLOCKWORK_RELIC_SCARAB -> AttackKind.SLASH
    EnemyType.MOSS_STAG_BEETLE -> AttackKind.GORE
    EnemyType.CRYSTAL_SALAMANDER -> AttackKind.HALBERD_THRUST
    EnemyType.VESPERA, EnemyType.BROODGUARD, EnemyType.BELL_WARDEN -> AttackKind.SLASH
    EnemyType.SUN_FALCONER -> AttackKind.TWIN_SLASH
    EnemyType.HIGHREACH_CROSSBOW -> AttackKind.ARBALEST_BOLT
    EnemyType.SPORE_STALKER -> AttackKind.VENOM_DART
    EnemyType.STARFALL_STARGAZER -> AttackKind.ASTRAL_BOLT
    EnemyType.VOID_OWL_KNIGHT, EnemyType.ASTRAL_MINION, EnemyType.STAR_SEER_AELIRA, EnemyType.LORD_MALAKOR, EnemyType.SOVEREIGN_AURELION -> AttackKind.SLASH
    EnemyType.ASTRAL_GOLEM, EnemyType.GEAR_SENTINEL -> AttackKind.STONE_SWIPE
    EnemyType.BARNACLE_CORSAIR, EnemyType.ECLIPSED_KNIGHT -> AttackKind.SLASH
    else -> AttackKind.BITE
  }

  /** Grimfang slams up close and lunges from range; the Abbot novas up close and shadow-slams from range. */
  private fun bossSpecial(e: Enemy, dist: Float): AttackKind = when (e.type) {
    // Session 8: at range the Abbot's floor explosions are his escalating Ossuary rings (updateAbbotRings).
    EnemyType.ABBOT_HOLLOWBONE -> AttackKind.BONE_NOVA
    // Session 11: his up-close Steam Vent nova gave way to the Scrap-Vortex (updateForemanVortex); he lobs slag at any range.
    EnemyType.FOREMAN_IRONWHISKER -> AttackKind.SLAG_BARRAGE
    EnemyType.INQUISITOR_VANE -> if (dist < Enemy.RADIANT_NOVA_RADIUS - 0.6f) AttackKind.RADIANT_NOVA else AttackKind.JUDGEMENT
    else -> if (dist < Enemy.BOSS_SLAM_RADIUS + 0.4f) AttackKind.BLIGHT_SLAM else AttackKind.LUNGE
  }

  private fun startWindup(e: Enemy, kind: AttackKind) {
    e.pendingAttack = kind
    e.pendingTarget = pos
    e.facing = (pos - e.pos).angle
    e.state = AiState.WINDUP
    // Session 49: a lunge's lane stops at the first wall, and is drawn so.
    if (kind == AttackKind.SERPENT_LUNGE) {
      val dir = (pos - e.pos).normalized().let { if (it == Vec2.ZERO) Vec2.fromAngle(e.facing) else it }
      e.pendingTarget = world.travel(e.pos, dir, Enemy.SERPENT_LUNGE_LENGTH, e.type.radius)
    }
    // Session 60: so do the Falconer's dash and the Sentinel's bolt; where they are aimed now is where they go.
    if (kind == AttackKind.TALON_DASH) e.pendingTarget = world.travel(e.pos, Vec2.fromAngle(e.facing), CorvusFight.DASH_LENGTH, e.type.radius)
    // Session 65: Solarius's second volley keeps the first one's aim, so it comes down the gaps.
    if (kind == AttackKind.SOLAR_LANCE) {
      if (e.chained) e.facing = e.lanceAim else e.lanceAim = e.facing
      e.rays = SolariusFight.lances(e.chained).map { world.travel(e.pos, Vec2.fromAngle(e.facing + it), SolariusFight.LANCE_LENGTH, 0.1f) }
    }
    // Session 99: Thalassor's second lash keeps the first one's aim too; Vesper-IX's beam is shown where it will start, and turns away from there; Pyrrhus's lane ends at a wall.
    if (kind == AttackKind.TIDAL_LASH) {
      if (e.chained) e.facing = e.lanceAim else e.lanceAim = e.facing
      e.rays = VisionGuardianFight.lashes(e.chained).map { world.travel(e.pos, Vec2.fromAngle(e.facing + it), VisionGuardianFight.LASH_LENGTH, 0.1f) }
    }
    if (kind == AttackKind.BRASS_BEAM) {
      e.lanceAim = e.facing + e.flankSide * VisionGuardianFight.BEAM_LEAD
      e.rays = listOf(world.travel(e.pos, Vec2.fromAngle(e.lanceAim), VisionGuardianFight.BEAM_LENGTH, 0.1f))
    }
    // Session 103: Aetherion's starts to one side of the hero and turns towards them.
    if (kind == AttackKind.PRISM_BEAM) {
      e.lanceAim = e.facing + e.flankSide * ApexFight.BEAM_LEAD
      e.rays = listOf(world.travel(e.pos, Vec2.fromAngle(e.lanceAim), ApexFight.BEAM_LENGTH, 0.1f))
    }
    if (kind == AttackKind.BLAZING_DASH) e.pendingTarget = world.travel(e.pos, Vec2.fromAngle(e.facing), VisionGuardianFight.DASH_LENGTH, e.type.radius)
    if (kind == AttackKind.FALCON_DASH || kind == AttackKind.ARBALEST_BOLT) {
      val bolt = kind == AttackKind.ARBALEST_BOLT
      e.pendingTarget = world.travel(e.pos, Vec2.fromAngle(e.facing), if (bolt) Enemy.BOLT_LANE else Enemy.FALCON_DASH_LENGTH, if (bolt) 0.1f else e.type.radius)
    }
    e.windupTimer = e.windupTotal()
  }

  /** Session 49: a Crystal Salamander thrusts, and every one beside it that is free to thrusts with it, down lanes side by side. */
  private fun thrustInFormation(lead: Enemy) {
    for (m in enemies) {
      if (m.type != EnemyType.CRYSTAL_SALAMANDER || !m.alive || m.state != AiState.CHASE || m.stunTimer > 0f || m.pos.dist(lead.pos) > FORMATION) continue
      m.pendingAttack = AttackKind.HALBERD_THRUST
      m.pendingTarget = pos
      m.facing = lead.facing
      m.state = AiState.WINDUP
      m.windupTimer = m.windupTotal()
    }
  }

  private fun resolveAttack(e: Enemy) {
    val kind = e.pendingAttack
    e.pendingAttack = null
    e.lastAttack = kind
    e.stepped = false
    e.sinceAction = 0f
    e.state = AiState.CHASE
    e.attackTimer = e.type.attackCooldown * (if (e.enraged) 0.75f else 1f) * e.cooldownMultiplier
    val dmg = e.damage
    when (kind) {
      AttackKind.BITE, AttackKind.SLASH -> {
        val clone = e.type == EnemyType.VANE_SHADOW
        if (e.pos.dist(pos) <= (if (clone) CLONE_REACH else e.type.attackRange) + HERO_RADIUS + 0.35f) {
          val before = sinceHurt
          hurtHero(dmg, e)
          // Session 49: a cut that lands (not dodged, blocked or shrugged off) leaves the hero slowed.
          if (clone && !heroDead && sinceHurt < before) {
            if (cloneSlowTimer <= 0f) float("Slowed", pos + Vec2(0f, -1.1f), FloatKind.SHIELD)
            cloneSlowTimer = CLONE_SLOW_SECONDS
          }
        }
      }
      AttackKind.HALBERD_THRUST -> {
        val way = Vec2.fromAngle(e.facing)
        val rel = pos - e.pos
        val along = rel.x * way.x + rel.y * way.y
        val off = abs(rel.x * way.y - rel.y * way.x)
        if (along > 0f && along <= Enemy.THRUST_LENGTH + HERO_RADIUS && off <= Enemy.THRUST_WIDTH / 2f + HERO_RADIUS) hurtHero(dmg * THRUST_HIT, e)
      }
      AttackKind.VENOM_LANCE -> {
        effects += Fx(FxKind.CLEAVE, e.pos, e.facing, Enemy.LANCE_SWEEP_RADIUS, 0.35f)
        if (CombatEngine.inArc(e.pos, e.facing, pos, Enemy.LANCE_SWEEP_RADIUS, Enemy.LANCE_SWEEP_ARC, HERO_RADIUS)) hurtHero(slam(e, kind), e)
      }
      AttackKind.GEODE_SLAM -> {
        effects += Fx(FxKind.BOSS_SLAM, e.pos + Vec2.fromAngle(e.facing, Enemy.GEODE_SLAM_RADIUS * 0.5f), 0f, Enemy.GEODE_SLAM_RADIUS * 0.5f, 0.5f)
        effects += Fx(FxKind.CLEAVE, e.pos, e.facing, Enemy.GEODE_SLAM_RADIUS, 0.35f)
        // Session 51: whatever it hits, the ground it lands on stays split and burning.
        hazards += Hazard(
          HazardKind.SEISMIC_FISSURE, e.pos, Enemy.GEODE_SLAM_RADIUS, FISSURE_SECONDS, CombatEngine.referenceHeroHp(e.level) * CombatEngine.FISSURE_SHARE * e.might, e.level, e.facing,
        ).apply { tick = HAZARD_TICK }
        // A dodged slam throws nobody; a blocked one still does.
        if (CombatEngine.inArc(e.pos, e.facing, pos, Enemy.GEODE_SLAM_RADIUS, Enemy.GEODE_SLAM_ARC, HERO_RADIUS) && hurtHero(slam(e, kind), e) && !heroDead) {
          knockBack((pos - e.pos).normalized().let { if (it == Vec2.ZERO) Vec2.fromAngle(e.facing) else it }, e.level, might = e.might)
        }
      }
      AttackKind.SHIELD_SLAM -> {
        effects += Fx(FxKind.CLEAVE, e.pos, e.facing, Enemy.SHIELD_SLAM_RADIUS, 0.3f)
        // Session 52: as with Krag's, a dodged slam throws nobody.
        if (CombatEngine.inArc(e.pos, e.facing, pos, Enemy.SHIELD_SLAM_RADIUS, Enemy.SHIELD_SLAM_ARC, HERO_RADIUS) && hurtHero(dmg * Enemy.SHIELD_SLAM_HIT, e) && !heroDead) {
          knockBack((pos - e.pos).normalized().let { if (it == Vec2.ZERO) Vec2.fromAngle(e.facing) else it }, e.level, SHIELD_KNOCK, slams = false)
        }
      }
      AttackKind.FALCON_DASH -> {
        e.state = AiState.LUNGING
        e.pendingAttack = AttackKind.FALCON_DASH
        val lane = e.pendingTarget - e.pos
        e.lungeDir = lane.normalized().let { if (it == Vec2.ZERO) Vec2.fromAngle(e.facing) else it }
        e.lungeLeft = lane.length
        e.lungeHit = false
        effects += Fx(FxKind.DASH, e.pos, e.lungeDir.angle, 1f, 0.3f)
      }
      AttackKind.TALON_DASH -> {
        e.state = AiState.LUNGING
        e.pendingAttack = AttackKind.TALON_DASH
        val lane = e.pendingTarget - e.pos
        e.lungeDir = lane.normalized().let { if (it == Vec2.ZERO) Vec2.fromAngle(e.facing) else it }
        e.lungeLeft = lane.length
        e.lungeHit = false
        effects += Fx(FxKind.DASH, e.pos, e.lungeDir.angle, 1.2f, 0.3f)
      }
      AttackKind.BELL_CHIME, AttackKind.CHIME_ECHO -> {
        val echo = kind == AttackKind.CHIME_ECHO
        effects += Fx(FxKind.JUDGEMENT, e.pos, 0f, if (echo) CorvusFight.ECHO_OUTER else CorvusFight.CHIME_RADIUS, 0.55f)
        cue(SoundCue.TRAP_CLANK)
        val d = e.pos.dist(pos)
        if ((if (echo) CorvusFight.echoStrikes(d) else d <= CorvusFight.CHIME_RADIUS + HERO_RADIUS) && world.lineOfSight(e.pos, pos)) hurtHero(slam(e, kind), e)
        e.attackTimer = CorvusFight.BREATHER * e.cooldownMultiplier
        if (!echo && !heroDead && CorvusFight.echoes(e.hp / e.maxHp, hero.act3.greatBellSilent)) startWindup(e, AttackKind.CHIME_ECHO)
      }
      AttackKind.SOLAR_LANCE -> {
        for (end in e.rays) effects += Fx(FxKind.LANCE, e.pos, (end - e.pos).angle, e.pos.dist(end), 0.4f)
        cue(SoundCue.SPELL)
        if (e.rays.any { SolariusFight.lanceStrikes(e.pos, it, pos, HERO_RADIUS) }) hurtHero(slam(e, kind), e)
        if (e.phaseSeen >= 2 && !e.chained && !heroDead) { e.chained = true; startWindup(e, AttackKind.SOLAR_LANCE) } else restSolarius(e)
      }
      AttackKind.SUN_SWEEP -> {
        effects += Fx(FxKind.CLEAVE, e.pos, e.facing, SolariusFight.SWEEP_RADIUS, 0.35f)
        if (CombatEngine.inArc(e.pos, e.facing, pos, SolariusFight.SWEEP_RADIUS, SolariusFight.SWEEP_ARC, HERO_RADIUS)) hurtHero(slam(e, kind), e)
        restSolarius(e)
      }
      AttackKind.SUN_RING, AttackKind.SUN_COLLAPSE -> {
        val ring = kind == AttackKind.SUN_RING
        effects += Fx(FxKind.JUDGEMENT, e.pos, 0f, if (ring) SolariusFight.RING_OUTER else SolariusFight.CORE_RADIUS, 0.55f)
        cue(SoundCue.SPELL)
        val d = e.pos.dist(pos)
        if (if (ring) SolariusFight.ringStrikes(d) else d <= SolariusFight.CORE_RADIUS + HERO_RADIUS) hurtHero(slam(e, kind), e)
        if (ring && !heroDead) startWindup(e, AttackKind.SUN_COLLAPSE) else restSolarius(e)
      }
      AttackKind.CRESCENT_SWEEP -> {
        effects += Fx(FxKind.CLEAVE, e.pos, e.facing, AeliraFight.SWEEP_RADIUS, 0.35f)
        cue(SoundCue.SWING)
        if (CombatEngine.inArc(e.pos, e.facing, pos, AeliraFight.SWEEP_RADIUS, AeliraFight.SWEEP_ARC, HERO_RADIUS)) hurtHero(slam(e, kind), e)
        restAelira(e)
      }
      AttackKind.METEOR_CALL -> {
        val late = e.phaseSeen >= 2
        cue(SoundCue.SPELL)
        AeliraFight.stars(pos, if (walking) Vec2.fromAngle(facing) else Vec2.ZERO, e.pos).forEachIndexed { i, aim ->
          // Never through a wall: a star aimed off the dais lands at its edge.
          val way = aim - pos
          val at = if (i == 0) aim else world.travel(pos, way.normalized(), way.length, 0.1f)
          hazards += Hazard(HazardKind.STARFALL, at, AeliraFight.METEOR_RADIUS, AeliraFight.fuse(i, late) + BLOOM_AFTER, slam(e, kind), e.level)
        }
        restAelira(e)
      }
      AttackKind.ASTRAL_NOVA -> {
        effects += Fx(FxKind.SHADOW_SLAM, e.pos, 0f, AeliraFight.RING_OUTER, 0.55f)
        cue(SoundCue.SPELL)
        if (AeliraFight.ringStrikes(e.pos.dist(pos))) hurtHero(slam(e, kind), e)
        restAelira(e)
      }
      AttackKind.HEAVEN_TOUCH -> {
        effects += Fx(FxKind.JUDGEMENT, e.pendingTarget, 0f, AurelionFight.TOUCH_RADIUS, 0.6f)
        effects += Fx(FxKind.BOSS_SLAM, e.pendingTarget, 0f, AurelionFight.TOUCH_RADIUS, 0.5f)
        cue(SoundCue.SPLINTER)
        if (pos.dist(e.pendingTarget) <= AurelionFight.TOUCH_RADIUS + HERO_RADIUS) hurtHero(slam(e, kind), e)
        restAurelion(e)
      }
      AttackKind.STAR_LANCE -> {
        cue(SoundCue.SPELL)
        val way = e.flankSide
        hazards += Hazard(
          HazardKind.STAR_BEAM, e.pos, AurelionFight.LANCE_LENGTH, AurelionFight.LANCE_SWEEP + BLOOM_AFTER, slam(e, kind), e.level, e.facing - way * AurelionFight.LANCE_ARC / 2f, way = way,
        )
        e.flankSide = -way
        restAurelion(e)
      }
      AttackKind.VOID_CLEAVE -> {
        effects += Fx(FxKind.CLEAVE, e.pos, e.facing, MalakorFight.CLEAVE_RADIUS, 0.35f)
        cue(SoundCue.SWING)
        if (CombatEngine.inArc(e.pos, e.facing, pos, MalakorFight.CLEAVE_RADIUS, MalakorFight.CLEAVE_ARC, HERO_RADIUS)) hurtHero(slam(e, kind), e)
        restMalakor(e)
      }
      AttackKind.ASTRAL_RIFT -> {
        cue(SoundCue.SPELL)
        hazards += Hazard(HazardKind.VOID_RIFT, e.pendingTarget, MalakorFight.RIFT_RADIUS, MalakorFight.RIFT_FUSE + BLOOM_AFTER, slam(e, kind), e.level)
        restMalakor(e)
      }
      AttackKind.VOID_LIGHTNING -> {
        cue(SoundCue.SPELL)
        MalakorFight.bolts(pos, if (walking) Vec2.fromAngle(facing) else Vec2.ZERO, e.pos).forEachIndexed { i, aim ->
          val way = aim - pos
          val at = if (i == 0) aim else world.travel(pos, way.normalized(), way.length, 0.1f)
          hazards += Hazard(HazardKind.VOID_BOLT, at, MalakorFight.BOLT_RADIUS, MalakorFight.boltFuse(i) + BLOOM_AFTER, slam(e, kind), e.level)
        }
        restMalakor(e)
      }
      AttackKind.STAR_QUAKE -> {
        effects += Fx(FxKind.BOSS_SLAM, e.pos, 0f, Enemy.QUAKE_RADIUS, 0.5f)
        cue(SoundCue.SPLINTER)
        if (e.pos.dist(pos) <= Enemy.QUAKE_RADIUS + HERO_RADIUS && world.lineOfSight(e.pos, pos)) hurtHero(slam(e, kind), e)
      }
      AttackKind.ASTRAL_BOLT -> {
        val dir = (pos - e.pos).normalized().let { if (it == Vec2.ZERO) Vec2.fromAngle(e.facing) else it }
        cue(SoundCue.SPELL)
        projectiles += Projectile(e.pos + dir * 0.6f, dir * ASTRAL_BOLT_SPEED, ASTRAL_BOLT_RANGE, 0.26f, dmg, fromHero = false, source = e, kind = ProjectileKind.ASTRAL_BOLT)
      }
      AttackKind.TWIN_SLASH -> {
        scimitar(e)
        e.secondCut = Enemy.CUT_GAP
      }
      AttackKind.SUN_DIVE -> {
        effects += Fx(FxKind.JUDGEMENT, e.pendingTarget, 0f, Enemy.SUN_DIVE_RADIUS, 0.4f)
        if (e.pendingTarget.dist(pos) <= Enemy.SUN_DIVE_RADIUS + HERO_RADIUS) hurtHero(dmg * Enemy.SUN_DIVE_HIT, e)
      }
      AttackKind.BELL_SHOCKWAVE -> {
        effects += Fx(FxKind.JUDGEMENT, e.pos, 0f, Enemy.BELL_RADIUS, 0.55f)
        cue(SoundCue.TRAP_CLANK)
        if (e.pos.dist(pos) <= Enemy.BELL_RADIUS + HERO_RADIUS && world.lineOfSight(e.pos, pos)) hurtHero(slam(e, kind), e)
      }
      AttackKind.ARBALEST_BOLT -> {
        val dir = Vec2.fromAngle(e.facing)
        cue(SoundCue.SWING)
        projectiles += Projectile(e.pos + dir * 0.6f, dir * ARBALEST_SPEED, Enemy.BOLT_LANE, 0.25f, dmg, fromHero = false, source = e, kind = ProjectileKind.ARBALEST_BOLT)
      }
      AttackKind.VENOM_DART -> {
        val dir = (pos - e.pos).normalized().let { if (it == Vec2.ZERO) Vec2.fromAngle(e.facing) else it }
        projectiles += Projectile(e.pos + dir * 0.6f, dir * DART_SPEED, DART_RANGE, 0.2f, dmg, fromHero = false, source = e, kind = ProjectileKind.VENOM_DART)
      }
      AttackKind.SPORE_NOVA -> {
        effects += Fx(FxKind.SHADOW_SLAM, e.pos, 0f, Enemy.SPORE_NOVA_RADIUS, 0.55f)
        if (e.pos.dist(pos) <= Enemy.SPORE_NOVA_RADIUS + HERO_RADIUS) hurtHero(slam(e, kind), e)
        // The ring behind the burst: the ground between the two is safe.
        for (i in 0 until BLOOMS) {
          val p = e.pos + Vec2.fromAngle(e.facing + i * 2f * PI.toFloat() / BLOOMS, BLOOM_RING)
          if (!world.isSolidAt(p)) hazards += Hazard(HazardKind.SPORE_BLOOM, p, BLOOM_RADIUS, BLOOM_FUSE + BLOOM_AFTER, slam(e, kind) * 0.8f, e.level)
        }
      }
      AttackKind.SHARD_BARRAGE -> for (volley in 0 until 2) for (i in 0 until BARRAGE) {
        val a = e.facing + Enemy.BARRAGE_ARC * ((i + 0.5f * volley) / (BARRAGE - 0.5f) - 0.5f)
        val d = Vec2.fromAngle(a)
        projectiles += Projectile(
          e.pos + d * 1.2f, d * (if (volley == 0) BARRAGE_SPEED else BARRAGE_SPEED * 0.68f), 15f, 0.24f, dmg * 0.7f, fromHero = false, source = e,
          kind = ProjectileKind.CRYSTAL_SHARD,
        )
      }
      AttackKind.SERPENT_LUNGE -> {
        e.state = AiState.LUNGING
        e.pendingAttack = AttackKind.SERPENT_LUNGE
        val lane = e.pendingTarget - e.pos
        e.lungeDir = lane.normalized().let { if (it == Vec2.ZERO) Vec2.fromAngle(e.facing) else it }
        e.lungeLeft = lane.length
        e.lungeHit = false
        effects += Fx(FxKind.DASH, e.pos, e.lungeDir.angle, 1.4f, 0.35f)
      }
      AttackKind.SPIT, AttackKind.WISP -> {
        val dir = (pos - e.pos).normalized()
        if (e.type == EnemyType.VANE_MIRROR) {
          // Session 39: a Mirror Projection's fan of three slow shadow bolts, crossing its twin's from the far side of the Court.
          for (k in -1..1) {
            val d = Vec2.fromAngle(dir.angle + k * MIRROR_SPREAD)
            projectiles += Projectile(e.pos + d * 0.7f, d * MIRROR_BOLT_SPEED, MIRROR_BOLT_RANGE, 0.32f, dmg, fromHero = false, source = e, kind = ProjectileKind.SHADOW)
          }
        } else {
          val speed = if (kind == AttackKind.WISP) WISP_SPEED else SPIT_SPEED
          val shadow = e.type == EnemyType.VANE_SHADOW || e.type == EnemyType.INQUISITOR_ACOLYTE
          projectiles += Projectile(
            e.pos + dir * 0.5f, dir * speed, if (e.type == EnemyType.INQUISITOR_ACOLYTE) 13f else 9f, 0.25f, dmg, fromHero = false, source = e,
            kind = if (shadow) ProjectileKind.SHADOW else ProjectileKind.NORMAL,
          )
        }
      }
      AttackKind.GORE -> if (CombatEngine.inArc(e.pos, e.facing, pos, Enemy.BOAR_GORE_RADIUS, 2.2f, HERO_RADIUS)) hurtHero(dmg, e)
      AttackKind.STONE_SWIPE -> {
        effects += Fx(FxKind.BOSS_SLAM, e.pos + Vec2.fromAngle(e.facing, 1.2f), 0f, 1.2f, 0.35f)
        if (CombatEngine.inArc(e.pos, e.facing, pos, Enemy.GARGOYLE_SWIPE_RADIUS, Enemy.GARGOYLE_SWIPE_ARC, HERO_RADIUS)) hurtHero(dmg, e)
      }
      AttackKind.BLIGHT_SLAM -> {
        effects += Fx(FxKind.BOSS_SLAM, e.pos, 0f, Enemy.BOSS_SLAM_RADIUS, 0.5f)
        if (e.pos.dist(pos) <= Enemy.BOSS_SLAM_RADIUS + HERO_RADIUS) hurtHero(slam(e, kind), e)
      }
      AttackKind.LUNGE -> {
        e.state = AiState.LUNGING
        e.lungeDir = (e.pendingTarget - e.pos).normalized().let { if (it == Vec2.ZERO) Vec2(-1f, 0f) else it }
        e.lungeLeft = Enemy.BOSS_LUNGE_LENGTH
        e.lungeHit = false
      }
      AttackKind.BONE_NOVA -> {
        effects += Fx(FxKind.BONE_NOVA, e.pos, 0f, Enemy.BONE_NOVA_RADIUS, 0.55f)
        if (e.pos.dist(pos) <= Enemy.BONE_NOVA_RADIUS + HERO_RADIUS) hurtHero(slam(e, kind), e)
        for (i in 0 until Enemy.BONE_SHARDS) {
          val dir = Vec2.fromAngle(i * 2f * PI.toFloat() / Enemy.BONE_SHARDS + e.animTime)
          projectiles += Projectile(e.pos + dir * Enemy.BONE_NOVA_RADIUS, dir * BONE_SHARD_SPEED, 7f, 0.22f, e.feat * 0.8f, fromHero = false, source = e)
        }
      }
      AttackKind.SHADOW_SLAM -> {
        effects += Fx(FxKind.SHADOW_SLAM, e.pendingTarget, 0f, Enemy.SHADOW_SLAM_RADIUS, 0.5f)
        if (e.pendingTarget.dist(pos) <= Enemy.SHADOW_SLAM_RADIUS + HERO_RADIUS) hurtHero(slam(e, kind), e)
      }
      AttackKind.STEAM_VENT -> {
        effects += Fx(FxKind.STEAM, e.pos, 0f, Enemy.STEAM_VENT_RADIUS, 0.6f)
        if (e.pos.dist(pos) <= Enemy.STEAM_VENT_RADIUS + HERO_RADIUS) hurtHero(slam(e, kind), e)
      }
      AttackKind.SLAG_BARRAGE -> {
        effects += Fx(FxKind.BOSS_SLAM, e.pendingTarget, 0f, Enemy.SLAG_RADIUS, 0.45f)
        if (e.pendingTarget.dist(pos) <= Enemy.SLAG_RADIUS + HERO_RADIUS) hurtHero(slam(e, kind), e)
        hazards += Hazard(HazardKind.SLAG_POOL, e.pendingTarget, Enemy.SLAG_RADIUS * 0.7f, Enemy.SLAG_POOL_SECONDS, e.feat * 0.7f, e.level)
      }
      AttackKind.RADIANT_NOVA -> {
        effects += Fx(FxKind.JUDGEMENT, e.pos, 0f, Enemy.RADIANT_NOVA_RADIUS, 0.55f)
        if (e.pos.dist(pos) <= Enemy.RADIANT_NOVA_RADIUS + HERO_RADIUS) hurtHero(slam(e, kind), e)
        for (i in 0 until Enemy.BONE_SHARDS) {
          val dir = Vec2.fromAngle(i * 2f * PI.toFloat() / Enemy.BONE_SHARDS + e.animTime)
          projectiles += Projectile(e.pos + dir * Enemy.RADIANT_NOVA_RADIUS, dir * BONE_SHARD_SPEED, 7f, 0.22f, e.feat * 0.8f, fromHero = false, source = e)
        }
      }
      AttackKind.JUDGEMENT -> {
        effects += Fx(FxKind.JUDGEMENT, e.pendingTarget, 0f, Enemy.JUDGEMENT_RADIUS, 0.5f)
        if (e.pendingTarget.dist(pos) <= Enemy.JUDGEMENT_RADIUS + HERO_RADIUS) hurtHero(slam(e, kind), e)
      }
      AttackKind.SCRAP_VORTEX -> castScrapVortex(e) // cast on its own clock, never wound up, but complete
      AttackKind.CHARGE -> {
        // Session 13: Grimfang barrels down the telegraphed lane to its (wall-clipped) end.
        e.state = AiState.LUNGING
        e.pendingAttack = AttackKind.CHARGE
        val lane = e.pendingTarget - e.pos
        e.lungeDir = lane.normalized().let { if (it == Vec2.ZERO) Vec2.fromAngle(e.facing) else it }
        e.lungeLeft = lane.length
        e.lungeHit = false
        effects += Fx(FxKind.DASH, e.pos, e.lungeDir.angle, 1.2f, 0.35f)
      }
      AttackKind.BULL_CHARGE -> {
        // Session 58: down the locked lane at full tilt; what stops him, if anything, he finds out on the way (runBullCharge).
        e.state = AiState.LUNGING
        e.pendingAttack = AttackKind.BULL_CHARGE
        e.laneFrom = e.pos
        e.lungeLeft = KragFight.LENGTH
        e.lungeHit = false
        e.trailTimer = 0f
        cue(SoundCue.SWING)
      }
      AttackKind.SPEAR_DASH -> {
        // Session 45: the Cave-Newt's flint-spear dash down its short telegraphed lane.
        e.state = AiState.LUNGING
        e.pendingAttack = AttackKind.SPEAR_DASH
        e.lungeDir = (e.pendingTarget - e.pos).normalized().let { if (it == Vec2.ZERO) Vec2.fromAngle(e.facing) else it }
        e.lungeLeft = Enemy.SPEAR_DASH_LENGTH
        e.lungeHit = false
        e.flankSide = -e.flankSide
      }
      in VisionGuardianFight.ATTACKS -> realmAttack(e, kind!!)
      in ApexFight.ATTACKS -> apexAttack(e, kind!!)
      else -> Unit
    }
  }

  // ---- Session 99: the realm Guardians ([VisionGuardianFight] has every number) ----

  /** A realm Guardian, free to act: its next great attack once it has rested, a blow at whoever stands too near, and otherwise it closes in and sidles round. */
  private fun guardRealm(e: Enemy, dt: Float, speed: Float, toHero: Vec2, dist: Float): Boolean {
    if (e.secondCut > 0f) { e.secondCut = (e.secondCut - dt).coerceAtLeast(0f); return true } // it stands while its beam turns
    if (e.attackTimer <= 0f && world.lineOfSight(e.pos, pos)) {
      e.chained = false
      val late = e.phaseSeen >= 2
      startWindup(e, if (e.type == EnemyType.AETHERION) ApexFight.next(e.beat++, late) else VisionGuardianFight.next(e.type, e.beat++, late, liveSwarmers().size))
      return true
    }
    closeBlow(e, dist)
    val ahead = toHero.normalized()
    if (dist > VisionGuardianFight.STAND) { e.pos += ahead * (speed * dt); return true }
    val side = Vec2(-ahead.y, ahead.x) * e.flankSide
    if (!world.walkableFor(e, e.pos + side * 0.3f)) e.flankSide = -e.flankSide
    e.pos += side * (speed * 0.35f * dt)
    return true
  }

  private fun restRealm(e: Enemy) { e.attackTimer = VisionGuardianFight.breather(e.phaseSeen >= 2) * e.cooldownMultiplier }

  /** Lays [bursts] of [kind], each [radius] wide and as hard as [attack], along clear ground from [from]: never through a wall or over the water. */
  private fun burst(e: Enemy, attack: AttackKind, kind: HazardKind, radius: Float, from: Vec2, bursts: List<VisionGuardianFight.Burst>) {
    for (b in bursts) {
      val way = b.at - from
      val at = if (way.length < 0.1f) from else world.travel(from, way.normalized(), way.length, 0.1f)
      hazards += Hazard(kind, at, radius, b.fuse + BLOOM_AFTER, slam(e, attack), e.level)
    }
  }

  private fun realmAttack(e: Enemy, kind: AttackKind) {
    val late = e.phaseSeen >= 2
    val heading = if (walking) Vec2.fromAngle(facing) else Vec2.ZERO
    val turn = realmRandom.nextFloat() * 2f * PI.toFloat()
    restRealm(e)
    when (kind) {
      AttackKind.THORN_VOLLEY -> {
        cue(SoundCue.SWING)
        for (i in 0 until VisionGuardianFight.VOLLEY) {
          val d = Vec2.fromAngle(e.facing + VisionGuardianFight.VOLLEY_ARC * (i / (VisionGuardianFight.VOLLEY - 1f) - 0.5f))
          projectiles += Projectile(e.pos + d * 1.1f, d * VisionGuardianFight.VOLLEY_SPEED, 13f, 0.24f, e.feat * VisionGuardianFight.VOLLEY_HIT, fromHero = false, source = e, kind = ProjectileKind.BRIAR_THORN)
        }
      }
      AttackKind.BRIAR_RING -> {
        cue(SoundCue.SPLINTER)
        // Only where there is ground for it: a thorn that would come up in the wall does not come up at the foot of it.
        for (b in VisionGuardianFight.briars(e.pos, turn)) if (!world.isSolidAt(b.at) && world.lineOfSight(e.pos, b.at))
          hazards += Hazard(HazardKind.BRIAR_BURST, b.at, VisionGuardianFight.THORN_RADIUS, b.fuse + BLOOM_AFTER, slam(e, kind), e.level)
      }
      AttackKind.TIDAL_LASH -> {
        cue(SoundCue.SWING)
        for (end in e.rays) effects += Fx(FxKind.TIDE, e.pos, (end - e.pos).angle, e.pos.dist(end), 0.5f)
        if (e.rays.any { VisionGuardianFight.lashStrikes(e.pos, it, pos, HERO_RADIUS) }) hurtHero(slam(e, kind), e)
        if (!e.chained && !heroDead) { e.chained = true; startWindup(e, AttackKind.TIDAL_LASH) } else e.chained = false
      }
      AttackKind.BRINE_GEYSER -> {
        cue(SoundCue.SPELL)
        burst(e, kind, HazardKind.BRINE_SPOUT, VisionGuardianFight.GEYSER_RADIUS, pos, VisionGuardianFight.geysers(pos, heading, turn, late))
      }
      AttackKind.SPORE_MORTAR -> {
        cue(SoundCue.SPELL)
        for (aim in VisionGuardianFight.mortars(pos, heading, turn, late)) {
          val way = aim - pos
          val at = if (way.length < 0.1f) pos else world.travel(pos, way.normalized(), way.length, 0.1f)
          hazards += Hazard(
            HazardKind.SPORE_CLOUD, at, VisionGuardianFight.CLOUD_RADIUS, VisionGuardianFight.CLOUD_FUSE + VisionGuardianFight.CLOUD_SECONDS,
            CombatEngine.referenceHeroHp(e.level) * VisionGuardianFight.CLOUD_SHARE * e.might, e.level,
          )
        }
      }
      AttackKind.BROOD_CALL -> callSwarm(e)
      AttackKind.BRASS_BEAM -> {
        cue(SoundCue.SPELL)
        val way = e.flankSide
        hazards += Hazard(
          HazardKind.BRASS_BEAM, e.pos, VisionGuardianFight.BEAM_LENGTH, VisionGuardianFight.BEAM_SWEEP + BLOOM_AFTER, slam(e, kind), e.level, e.lanceAim, way = way,
        )
        e.flankSide = -way
        e.secondCut = VisionGuardianFight.BEAM_SWEEP
      }
      AttackKind.WINDUP_MINES -> {
        cue(SoundCue.TRAP_CLICK)
        burst(e, kind, HazardKind.WIND_MINE, VisionGuardianFight.MINE_RADIUS, e.pos, VisionGuardianFight.mines(e.pos, pos, turn))
      }
      AttackKind.SOLAR_PILLARS -> {
        cue(SoundCue.SPELL)
        burst(e, kind, HazardKind.SUN_PILLAR, VisionGuardianFight.PILLAR_RADIUS, pos, VisionGuardianFight.pillars(pos, heading, turn, late))
      }
      AttackKind.BLAZING_DASH -> {
        cue(SoundCue.SWING)
        e.state = AiState.LUNGING
        e.pendingAttack = AttackKind.BLAZING_DASH
        val lane = e.pendingTarget - e.pos
        e.lungeDir = lane.normalized().let { if (it == Vec2.ZERO) Vec2.fromAngle(e.facing) else it }
        e.lungeLeft = lane.length
        e.lungeHit = false
        e.trailTimer = 0f
        effects += Fx(FxKind.DASH, e.pos, e.lungeDir.angle, 1.4f, 0.35f)
      }
      AttackKind.VOID_NOVA -> {
        effects += Fx(FxKind.SHADOW_SLAM, e.pos, 0f, VisionGuardianFight.NOVA_OUTER, 0.55f)
        cue(SoundCue.SPLINTER)
        if (VisionGuardianFight.novaStrikes(e.pos.dist(pos), HERO_RADIUS) && world.lineOfSight(e.pos, pos)) hurtHero(slam(e, kind), e)
      }
      AttackKind.STARFALL_METEORS -> {
        cue(SoundCue.SPELL)
        burst(e, kind, HazardKind.RIFT_METEOR, VisionGuardianFight.METEOR_RADIUS, pos, VisionGuardianFight.meteors(pos, turn, late))
      }
      else -> Unit
    }
  }

  /** Session 103: Aetherion's three great attacks land ([ApexFight]). */
  private fun apexAttack(e: Enemy, kind: AttackKind) {
    val late = e.phaseSeen >= 2
    e.attackTimer = ApexFight.breather(late) * e.cooldownMultiplier
    when (kind) {
      AttackKind.PRISM_BEAM -> {
        cue(SoundCue.SPELL)
        val way = -e.flankSide
        hazards += Hazard(HazardKind.PRISM_BEAM, e.pos, ApexFight.BEAM_LENGTH, ApexFight.sweep(late) + BLOOM_AFTER, slam(e, kind), e.level, e.lanceAim, way = way)
        e.flankSide = way
        e.secondCut = ApexFight.sweep(late)
      }
      AttackKind.CROWN_SLAM -> {
        cue(SoundCue.SPLINTER)
        effects += Fx(FxKind.SHADOW_SLAM, e.pos, 0f, 2.2f, 0.45f)
        // A pillar that would come down past the edge of the hall does not come down at the edge instead.
        for (b in ApexFight.crown(e.pos, pos, apexRandom.nextFloat() * 2f * PI.toFloat(), late)) if (!world.isSolidAt(b.at))
          hazards += Hazard(HazardKind.CROWN_PILLAR, b.at, ApexFight.PILLAR_RADIUS, b.fuse + BLOOM_AFTER, slam(e, kind), e.level)
      }
      AttackKind.ECLIPSE_NOVA -> {
        cue(SoundCue.SPLINTER)
        hazards += Hazard(HazardKind.ECLIPSE_RING, e.pos, ApexFight.NOVA_OUTER, ApexFight.NOVA_SECONDS + BLOOM_AFTER, slam(e, kind), e.level)
      }
      else -> Unit
    }
  }

  /** Pyrrhus's dash leaves fire down its lane, a patch every [VisionGuardianFight.FIRE_STEP] tiles. */
  private fun burnBehind(e: Enemy, step: Float) {
    e.trailTimer -= step
    if (e.trailTimer > 0f) return
    e.trailTimer = VisionGuardianFight.FIRE_STEP
    hazards += Hazard(
      HazardKind.FLAME_TRAIL, e.pos, VisionGuardianFight.FIRE_RADIUS, VisionGuardianFight.FIRE_SECONDS, CombatEngine.referenceHeroHp(e.level) * VisionGuardianFight.FIRE_SHARE * e.might, e.level,
    )
  }

  /** Mycelia's Brood Call: up to [VisionGuardianFight.BROOD] Chitin Swarmers dig out round her. They are summons: no loot, and gone with her. */
  private fun callSwarm(e: Enemy) {
    cue(SoundCue.PORTAL)
    float("The brood wakes!", e.pos + Vec2(0f, -3f), FloatKind.INFO, 1.5f)
    val up = liveSwarmers().size
    swarm.filterNot { it.alive }.take(minOf(VisionGuardianFight.BROOD, VisionGuardianFight.BROOD_MOST - up)).forEachIndexed { i, m ->
      m.home = world.openSpot(world.travel(e.pos, Vec2.fromAngle(e.facing + 1.2f + i * 1.9f), 2.8f, m.type.radius), m.type.radius)
      m.riftLevel = e.riftLevel
      m.pressure = e.pressure.pack
      m.riftHpMul = RIFT_REF_HP / m.type.baseHp
      m.riftDamageMul = e.riftDamageMul * e.type.baseDamage / m.type.baseDamage
      m.riftSpeedMul = e.riftSpeedMul
      m.hpShare = VisionGuardianFight.BROOD_HP
      m.blowShare = VisionGuardianFight.BROOD_BLOW
      m.reset()
      m.promote(MonsterRank.NORMAL, emptyList(), "Chitin Swarmer")
      m.state = AiState.CHASE
      effects += Fx(FxKind.DEATH_PUFF, m.pos, 0f, 1.2f, 0.5f)
    }
  }

  private fun dismissSwarm() = liveSwarmers().forEach {
    effects += Fx(FxKind.DEATH_PUFF, it.pos, 0f, 0.9f, 0.4f)
    dormant(it)
  }

  private fun restSolarius(e: Enemy) { e.attackTimer = (if (e.phaseSeen >= 2) SolariusFight.BREATHER_HURT else SolariusFight.BREATHER) * e.cooldownMultiplier }

  /** Session 5: a boss's telegraphed slam / nova ring lands for a share of an on-level hero's Max HP. */
  private fun slam(e: Enemy, kind: AttackKind): Float = CombatEngine.bossSlamHit(kind, e.level) * e.might

  private fun separateEnemies() {
    val live = enemies.filter { it.alive && !it.veiled && abs(it.pos.x - pos.x) <= SLEEP_RANGE && abs(it.pos.y - pos.y) <= SLEEP_RANGE }
    for (i in live.indices) for (j in i + 1 until live.size) {
      val a = live[i]
      val b = live[j]
      val d = b.pos - a.pos
      val min = a.type.radius + b.type.radius
      val len = d.length
      if (len in 1e-4f..min) {
        // Session 39: rooted bodies (Vane's Acolytes and Mirrors) are never shoved; whoever bumps them takes the whole step.
        // Session 58: nor is Krag in mid-charge: he shoulders his own beetles out of the lane.
        val aFixed = a.type.speed <= 0f || a.pendingAttack == AttackKind.BULL_CHARGE
        val bFixed = b.type.speed <= 0f || b.pendingAttack == AttackKind.BULL_CHARGE
        if (aFixed && bFixed) continue
        val share = if (aFixed || bFixed) 1f else 0.5f
        val push = d.normalized() * ((min - len) * share)
        if (!aFixed) a.pos = world.slide(a.pos, a.pos - push, a.type.radius)
        if (!bFixed) b.pos = world.slide(b.pos, b.pos + push, b.type.radius)
      }
    }
    // Enemies don't stand inside the hero either: they stop at the hero's body (the hero never shoves them, see moveHero).
    for (e in live) {
      val d = e.pos - pos
      val min = e.type.radius + HERO_RADIUS
      if (d.length in 1e-4f..min && e.state != AiState.LUNGING && e.type.speed > 0f) e.pos = world.slide(e.pos, pos + d.normalized() * min, e.type.radius)
    }
  }

  private fun updateProjectiles(dt: Float) {
    forEachSnapshot(projectiles, projectilePass) { p ->
      if (p.dead) return@forEachSnapshot // cleared mid-loop (the hero fell)
      val step = p.vel * dt
      p.pos += step
      p.range -= step.length
      if (p.range <= 0f) p.dead = true
      if (world.blocksProjectile(p.pos)) p.dead = true
      if (!p.fromHero && world.inSanctuary(p.pos)) p.dead = true // Session 60: nothing is shot into the Hearth Outpost
      if (p.fromHero) {
        for (b in world.breakables) if (!b.broken && b.pos.dist(p.pos) <= Breakable.RADIUS + p.radius + SHOT_REACH && world.lineOfSight(p.pos, b.pos)) breakOpen(b)
        for (e in enemies) {
          if (!e.alive || e.id in p.hitIds || p.dead) continue
          if (e.pos.dist(p.pos) <= e.type.radius + p.radius) {
            val through = if (p.ramps) minOf(p.hitIds.size, PIERCE_RAMP_FOES) else 0
            p.hitIds += e.id
            from(p.origin) { damageEnemy(e, Hit(p.damage * (1f + PIERCE_RAMP * through), p.crit), lifeOnHit = true) }
            smash(p.pos, p.radius) // Session 27: the impact takes the crates beside the creature with it
            // Session 21: the Weasel's briar-knives poison and slow, and stop at the first creature.
            if (e.alive && p.venomDps > 0f) from(p.origin) { applyVenom(e, p.venomDps) }
            if (e.alive && p.slowFactor < 1f) applySlow(e, p.slowFactor, FAN_SLOW_SECONDS)
            if (!p.pierce) p.dead = true
          }
        }
      } else if (!heroDead && !p.dead && pos.dist(p.pos) <= HERO_RADIUS + p.radius && p.hitIds.add(HERO_HIT)) {
        // Session 60: an arbalest bolt goes on through the hero, having struck them once.
        if (p.kind != ProjectileKind.ARBALEST_BOLT) p.dead = true
        val before = sinceHurt
        threatened(p.kind.name + BOLT) { hurtHero(p.damage, p.source) }
        // Session 52: a dart that breaks the skin (not dodged, blocked or shrugged off) leaves its venom in the hero's legs.
        if (p.kind == ProjectileKind.VENOM_DART && !heroDead && sinceHurt < before) {
          if (toxinTimer <= 0f) float("Envenomed", pos + Vec2(0f, -1.1f), FloatKind.SHIELD)
          toxinTimer = TOXIN_SECONDS
        }
      }
    }
    projectiles.removeAll { it.dead }
  }

  private fun updateHexFields(dt: Float) {
    forEachSnapshot(hexFields, hexPass) { h ->
      h.timeLeft -= dt
      h.tickTimer -= dt
      val tick = h.tickTimer <= 0f
      if (tick) {
        h.tickTimer = HEX_TICK
        smash(h.pos, h.radius - BREAK_REACH)
      }
      for (e in enemies) {
        if (!e.alive || e.pos.dist(h.pos) > h.radius + e.type.radius) continue
        applySlow(e, 0.5f, 0.3f)
        // Session 43: the Hex's damage over time shows as a pip under the creature's health bar while it stands in the rune.
        e.hexTimer = maxOf(e.hexTimer, HEX_TICK + 0.1f)
        if (tick) from(Skill.BRAMBLE_HEX.name) { damageEnemy(e, Hit(h.tickDamage, false), lifeOnHit = false) }
      }
    }
    hexFields.removeAll { it.timeLeft <= 0f }
  }

  companion object {
    // ---- Session 45: Act II ----
    const val GLOOM_TICK = 0.5f
    const val SPORE_INTERVAL = 2.2f
    const val SPORE_RADIUS = 1.25f
    const val SPORE_SECONDS = 4.5f
    const val SPORE_DPS_SHARE = 0.4f
    const val NEWT_FLANK = 2.6f
    const val NEWT_FLANK_SECONDS = 1.1f
    const val SHARD_COOLDOWN = 0.9f
    const val SHARD_SPEED = 7.5f
    const val SHARD_RANGE = 4.5f
    const val SHARD_SPREAD = 0.32f
    const val SHARD_SHARE = 0.3f
    const val KRAG_WARD_STUN = 2.5f
    // ---- Session 50: Krag's Geode Slam: seconds between slams, how far and fast it throws, and the stun of hitting a wall ----
    const val GEODE_SLAM_INTERVAL = 6.5f
    /** Session 51: the Seismic Fissure a slam leaves behind, and how often Krag thinks over where to stand and which way to walk. */
    const val FISSURE_SECONDS = 3.5f
    const val KRAG_THINK = 0.25f
    const val KRAG_ROUTE = 0.35f
    const val KNOCK_DISTANCE = 3.8f
    const val KNOCK_SPEED = 13f
    const val WALL_STUN = 1.25f
    // ---- Session 49: Act II's finale ----
    /** After a failed run the gloom holds off this long (on top of its usual grace), time to walk back to Pip. */
    const val GLOOM_RETREAT = 25f
    /** The Salamander's shield: how wide it covers, what gets through, how fast it turns (radians a second), and its thrust. */
    const val SHIELD_ARC = 2.4f
    const val SHIELD_LEAK = 0.15f
    const val SHIELD_TURN = 1.5f
    const val THRUST_AIM = 0.35f
    const val THRUST_HIT = 1.4f
    const val FORMATION = 3.4f
    /** Matriarch Vespera. */
    const val VESPERA_PHASE_2 = 0.65f
    const val VESPERA_PHASE_3 = 0.30f
    const val BROOD_INTERVAL = 11f
    const val BROOD_SIZE = 2
    const val BLOOMS = 10
    const val BLOOM_RING = 6.6f
    const val BLOOM_RADIUS = 1.5f
    const val BLOOM_FUSE = 1.1f
    const val BLOOM_AFTER = 0.35f
    const val BARRAGE = 7
    const val BARRAGE_SPEED = 8.5f
    const val SERPENT_CHAIN = 3
    const val ROCKS = 5
    const val ROCK_RADIUS = 1.7f
    const val ROCK_FUSE = 1.25f
    const val ROCK_SHARE = 0.5f
    const val ROCKFALL_INTERVAL = 3.6f
    // ---- Session 52: the Root-Vaults' creatures and the Hollow Throne's guards ----
    /** A Stalker's dart, and its venom: this much of the hero's speed is left, for this long. */
    const val DART_SPEED = 9f
    const val DART_RANGE = 10f
    // ---- Session 60 ----
    const val ARBALEST_SPEED = 16f
    /** The hero's mark in [Projectile.hitIds] on a bolt that has been through them. */
    private const val HERO_HIT = -1
    const val TOXIN_SLOW = 0.65f
    const val TOXIN_SECONDS = 2f
    /** Nearer than this a Stalker gives ground. */
    /** Session 61: how many times as often the Belfry's packs are champions. */
    const val BELFRY_ELITES = 2.5f
    const val STALK_NEAR = 4.5f
    /** How far a Broodguard's shield-slam throws the hero. */
    const val SHIELD_KNOCK = 3.2f
    /** A standing Tendril's pulse: seen from this near, this wide, its wind-up and rest, its throw, and what it leaves of the hero's speed. */
    const val PULSE_SIGHT = 6.5f
    const val PULSE_RADIUS = 4.2f
    const val PULSE_FUSE = 1.2f
    const val PULSE_INTERVAL = 6f
    const val PULSE_KNOCK = 2.6f
    const val PULSE_SLOW = 0.7f
    const val PULSE_SLOW_SECONDS = 1.5f
    /** A Tendril's guards don't stray from it; an island's lose interest past this. */
    const val GUARD_LEASH = 10f
    const val POST_SIGHT = 13f
    private const val TENDRIL_PAIRS = 6
    const val HERO_RADIUS = 0.4f
    /** Session 41: a Guillotine Cleaver this close to the hero is heard slamming. */
    const val CLEAVER_EARSHOT = 11f
    // Session 27: generous crate smashing: past every swing, blast and impact by this much (tiles) ...
    const val BREAK_REACH = 0.8f
    /** ... past a projectile's own body in flight, and within this of a caster throwing a basic bolt. */
    const val SHOT_REACH = 0.35f
    const val CASTER_SMASH_RADIUS = 1.4f
    /** A basic bolt with no foe in reach aims at a crate this near. */
    const val CRATE_AIM_RANGE = 6f
    /** Session 27: how far into town the hero must be before the walked wilds are laid out anew, unseen. */
    const val FRESHEN_MAX_X = 17f
    const val FRESHEN_MIN_Y = 15f
    // Ginger Cat Paladin (Session 6)
    const val SLASH_RADIUS = 2.0f
    val SLASH_ARC = (PI * 0.7).toFloat()
    const val SLASH_HIT = 0.85f
    const val SLASH_FINISHER = 1.25f
    /** Seconds without a swing before the Sunbeam Slash combo starts over. */
    const val COMBO_WINDOW = 1.1f
    /** Session 10: −25% (was 1.0). */
    const val CRESCENT_DAMAGE = 0.75f
    const val CRESCENT_SPEED = 12f
    const val CRESCENT_RANGE = 7f
    const val CRESCENT_RADIUS = 0.6f
    const val LANCE_LENGTH = 9f
    const val LANCE_WIDTH = 1.0f
    /** Session 64: +60% (Session 10: 1.64). */
    const val LANCE_DAMAGE = 2.624f
    const val WARD_RADIUS = 3.0f
    const val WARD_DURATION = 6f
    const val WARD_TICK = 0.5f
    const val WARD_PULSE_DAMAGE = 0.45f
    /** Max HP healed per Ward pulse while standing in it (Session 10: 1.8% a second, ~11% over the whole Ward; was 0.012). */
    const val WARD_HEAL = 0.009f
    /** A creature that strikes the Paladin on the Ward takes a hit of this multiplier back (Session 10: −25%, was 0.8). */
    const val WARD_RETALIATION = 0.6f
    const val DASH_DISTANCE = 4.5f
    const val DASH_SPEED = 22f
    const val BOLT_SPEED = 14f
    const val BOLT_RANGE = 10f
    const val HEX_CAST_RANGE = 8f
    const val HEX_RADIUS = 2.3f
    const val HEX_DURATION = 4f
    const val HEX_TICK = 0.5f
    /** Each tick, as a multiple of the Mole's whole hit (base, Spell Power and all). Session 64 made it 0.5; Session 65 put it back: the Mole's late power is Void Bolt's ([CombatEngine.voidBoltScale]). */
    const val HEX_DAMAGE = 0.4f
    const val SIPHON_RADIUS = 3.4f
    /** Session 64: +60% (was 1.3). */
    const val SIPHON_DAMAGE = 2.08f
    const val SIPHON_HEAL = 0.35f
    /** Session 64: Soul Siphon's overhealing as a shield: its cap, as a share of Max HP, and how long it holds. */
    const val BLOOD_WARD_CAP = 0.25f
    const val BLOOD_WARD_SECONDS = 4f
    const val BLINK_DISTANCE = 5f
    /** Session 42: the longest move between two frames the traps sweep (a blink or dash; anything longer is a warp). */
    const val TRAP_SWEEP_MAX = 8f
    // Teddy Bear Guardian (Session 6: Stuffing Rage)
    const val SMASH_RADIUS = 1.9f
    val SMASH_ARC = (PI * 0.62).toFloat()
    const val SMASH_KNOCKBACK = 0.6f
    /** Session 7: Rage for the first foe a Paw-Smash connects with... */
    const val RAGE_PER_SMASH_HIT = 8f
    /** ...and for each extra foe in the cleave (was another 8): a 3-foe swing gives 18, not 24. */
    const val RAGE_PER_EXTRA_FOE = 5f
    /** Only this many creatures per Paw-Smash build Rage (up to 24 a swing). */
    const val RAGE_SMASH_TARGETS = 3

    /**
     * Rage from one Heavy Paw-Smash that struck [struck] foes (Session 7 pacing): 8 for the first, +5
     * per extra foe, counting at most [RAGE_SMASH_TARGETS]. Big packs fill the bar 25% slower than in
     * Session 6, so a 30–70 Rage Cyclone is a real choice against saving up for a full 100.
     */
    fun smashRage(struck: Int): Float =
      if (struck <= 0) 0f else RAGE_PER_SMASH_HIT + RAGE_PER_EXTRA_FOE * (minOf(struck, RAGE_SMASH_TARGETS) - 1)
    /** Rage per blow that connects (blocked or shielded too), plus a share of the hit's size. */
    const val RAGE_ON_HURT = 6f
    const val RAGE_HURT_SCALE = 50f
    const val RAGE_HURT_CAP = 14f
    /** Seconds after the last blow dealt or taken before Rage drains, and how fast it drains. */
    const val RAGE_IDLE_DELAY = 3f
    const val RAGE_DECAY = 15f
    const val CYCLONE_DURATION = 3f
    const val CYCLONE_TICK = 0.35f
    const val CYCLONE_RADIUS = 2.4f
    const val CYCLONE_BASE = 0.7f
    const val CYCLONE_RAGE_BONUS = 0.9f
    const val ROAR_RADIUS = 5.5f
    const val ROAR_STAGGER = 0.5f
    const val ROAR_SHIELD = 0.40f
    const val ROAR_DURATION = 6f
    const val ROAR_RAGE = 10f
    const val ROAR_RAGE_PER_FOE = 4f
    /** Thorns: a creature that hits the bear while the Roar lasts takes this share of its raw hit back. */
    const val THORNS_REFLECT = 0.75f
    const val LEAP_DISTANCE = 5f
    const val LEAP_SPEED = 13f
    const val FLOP_RADIUS = 2.2f
    const val FLOP_STUN = 0.8f
    // Creatures
    const val SPIT_SPEED = 7.5f
    const val WISP_SPEED = 6.5f
    const val BONE_SHARD_SPEED = 6.5f
    const val LUNGE_SPEED = 16f
    /** Session 88: further than any creature walks, dashes or charges in one frame (0.05 s at [STEP_LUNGE_SPEED]): past this it was a blink. */
    const val LONGEST_STEP = 1.3f
    const val RETURN_GIVE_UP = 6f
    /** Session 6 leashing: +40% tether, and slow regen that waits 2.5 s after disengaging. */
    const val LEASH_RADIUS = 13f * 1.4f
    const val BOSS_LEASH_RADIUS = 11f * 1.4f
    const val LEASH_REGEN_DELAY = 2.5f
    const val LEASH_REGEN_PCT = 0.08f
    // Mana
    const val MANA_REGEN_FLAT = 2.5f
    const val MANA_REGEN_PCT = 0.02f
    // Pickups, NPCs, respawns
    const val PICKUP_RADIUS = 1.6f
    const val GOLD_PICKUP_RADIUS = 1.1f
    /** Session 8 Auto-Currency Magnet: currency within this many tiles drifts to the hero, this fast. */
    const val MAGNET_RADIUS = 3.6f
    const val MAGNET_SPEED = 7f
    /** Session 96: the two thrones' arches. */
    val THRONE_PORTALS = setOf(NpcKind.SUMMIT_PORTAL, NpcKind.OBSERVATORY_PORTAL)
    /** Session 96: a town by its waystone ([Waystone.hub]), as it reads in a sentence, and on the button that leads there. */
    fun hubName(w: Waystone): String = when (w) {
      Waystone.DEEPDELVE -> Zone.DEEPDELVE_HOLD.displayName
      Waystone.SUNSTONE_APPROACH -> "the Hearth Outpost"
      Waystone.STARFALL_SANCTUM -> "the Astronomer's Lee"
      else -> Zone.OAKHAVEN_WATCH.displayName
    }
    fun hubPrompt(w: Waystone): String = when (w) {
      Waystone.DEEPDELVE -> "To the Hold"
      Waystone.SUNSTONE_APPROACH -> "To the Outpost"
      Waystone.STARFALL_SANCTUM -> "To the Lee"
      else -> "To Oakhaven"
    }
    const val TALK_RADIUS = 2.4f
    /** Session 64: the same in Oakhaven's square, where the stations stand close: no spot is in reach of two ([World.promptReach]). */
    const val TOWN_TALK_RADIUS = 1.9f
    /** Session 16: return portals open this far from a slain boss / Rift Guardian ([portalSpot]). */
    const val PORTAL_OFFSET = 4f
    const val PORTAL_MAX_OFFSET = 6.5f
    /** No spot within [PICKUP_RADIUS] of a drop may be within [TALK_RADIUS] of the portal. */
    const val PORTAL_LOOT_CLEARANCE = PICKUP_RADIUS + TALK_RADIUS
    const val PORTAL_ANGLES = 16
    const val PORTAL_BODY = 0.6f
    const val CAMPFIRE_RADIUS = 3.5f
    const val RESPAWN_DELAY = 3f
    /** Session 10: off, so only bosses respawn on a timer (see [respawnDelay]). */
    const val AUTO_RESPAWN = false
    const val ENEMY_RESPAWN_MIN = 90f
    const val ENEMY_RESPAWN_MAX = 120f
    const val CHAMPION_RESPAWN_MIN = 180f
    const val CHAMPION_RESPAWN_MAX = 210f
    const val BOSS_RESPAWN = 180f
    const val CRYPT_SHARD_CHANCE = 0.3f
    const val MAX_FLOATS = 40
    /** Least time (s) between two "CRIT!" or two "DODGE" callouts. */
    const val CALLOUT_GAP = 0.3f
    const val MAX_HAZARDS = 60
    const val HAZARD_TICK = 0.5f
    const val ATTUNE_RADIUS = 5.4f // Session 29: passing by on the road is near enough: the stones stand beside it now.
    // Session 3 drop odds (Set chances cut by ~60% in Session 6)
    const val ORB_CHANCE = 0.04f
    const val CRYPT_ORB_CHANCE = 0.07f
    const val SET_CHANCE = 0.003f
    const val MAGIC_ORB_CHANCE = 0.35f
    const val MAGIC_BASE_CHANCE = 0.25f
    const val MAGIC_SET_CHANCE = 0.012f
    const val RARE_SET_CHANCE = 0.04f
    const val BOSS_SET_CHANCE = 0.08f
    // Session 75: the bosses of iLvl 37 and up; a Rift's or Vision's Guardian, Named Rares and Magic champions (a map's quantity raises these three).
    const val LATE_BOSS_SET_CHANCE = 0.25f
    const val GUARDIAN_SET_CHANCE = 0.35f
    const val EMPOWER_SET_BONUS = 0.10f
    const val RIFT_RARE_SET_CHANCE = 0.06f
    const val RIFT_MAGIC_SET_CHANCE = 0.015f
    const val MAX_SET_CHANCE = 0.95f
    // Session 4
    const val DANGER_RADIUS = 13f
    // ---- Session 29 ----
    const val FOG_TICK = 0.2f
    const val SLEEP_RANGE = 42f
    /** Session 95: see [updateHeralds]. */
    const val HERALD_DELAY = 6f
    private const val HERALD_CALM = 2f
    /** Session 87: see [tranquil]: how long ago the last blow or cast, and how near an idle or a roused creature may be. */
    const val TRANQUIL_SECONDS = 1f
    const val TRANQUIL_NEAR = 9f
    const val TRANQUIL_PROWL = 18f
    const val AMBUSH_RADIUS = 3.4f
    /** Run this far from a mini-event and it settles down again (the slain stay slain). */
    const val EVENT_LEASH = 20f
    const val BREAKABLE_GOLD_CHANCE = 0.65f
    const val BREAKABLE_ORB_CHANCE = 0.06f
    const val BREAKABLE_ITEM_CHANCE = 0.1f
    /** Slag pool burn, raw damage per second (Session 6: doubled from 36). */
    const val SLAG_DAMAGE = 72f

    /**
     * Item level of a normal creature's drop: Briar creatures 2–4 (as before); everywhere deeper,
     * from one below the creature's level to two above (the Abbey drops iLvl 8–15, the Foundry
     * 13–20, the Highroad 18–25).
     */
    // ---- Session 8: Grimfang's Thornrat summons and the Abbot's Ossuary rings ----
    /** Pooled minions (and the most that can be up at once), the summon clock, and the HP thresholds (%). */
    const val MINION_POOL = 6
    const val MINION_CAP = 6
    const val SUMMON_INTERVAL = 11f
    val SUMMON_THRESHOLDS = listOf(60, 30)
    /** An Ossuary ring swells for [RING_FUSE] s, bursts, and fades out by [RING_LIFE] s. */
    const val RING_FUSE = 1.3f
    const val RING_LIFE = 2.0f
    const val RING_RADIUS = 2.3f
    /** Each ring lands for this share of the old Shadow Slam (so two overlapping ones are lethal). */
    const val RING_SHARE = 0.7f
    const val RING_INTERVAL_1 = 4.5f
    const val RING_INTERVAL_2 = 3.4f
    /** Phase 3 chains rings so the 3rd starts swelling just as the 1st fades (0.9 s apart, 2 s lives). */
    const val RING_INTERVAL_3 = RING_LIFE * 0.45f

    // ---- Session 13 ----
    /** Grimfang's line charge: a fresh gap of [CHARGE_MIN]–[CHARGE_MAX] s each time, landing for damage × [CHARGE_HIT]. */
    const val CHARGE_MIN = 4.5f
    const val CHARGE_MAX = 8.5f
    const val CHARGE_HIT = 2.4f
    /** Vane's Shadow-Step every [STEP_MIN]–[STEP_MAX] s, with a [STEP_VEIL] s arrival telegraph. */
    const val STEP_MIN = 7f
    const val STEP_MAX = 10f
    const val STEP_VEIL = 0.5f
    /** Vane's Shadow Clones (Session 13): a pool of [VANE_CLONE_POOL]. Session 39 retired them from his fight for the Acolytes and Mirrors. */
    const val VANE_CLONE_POOL = 4
    const val CLONE_DISTANCE = 2.2f
    const val CLONE_ANGLES = 12

    // ---- Session 39: Vane's three phases ----
    /** His HP shares (of Max) where Phase 2 and Phase 3 begin. */
    const val VANE_PHASE_2 = 0.65f
    const val VANE_PHASE_3 = 0.30f
    /** The Blight-Shield Ward: hits on him are ×this; breaking it stuns him this long. */
    const val WARD_DAMAGE_TAKEN = 0.5f
    const val WARD_STUN = 2.5f
    /** Acolytes in the pool, then Mirror Projections. */
    const val ACOLYTES = 3
    const val COURT_POOL = ACOLYTES + 2
    /** Where the Acolytes stand, lair-local (the Court's arena is x 12–27, y 11–29). */
    val ACOLYTE_SPOTS = listOf(Vec2(14.6f, 13.4f), Vec2(25.0f, 13.4f), Vec2(19.6f, 27.0f))
    /** The Mirror Projections by the Court's west and east walls (lair-local x, at y 20). */
    val MIRROR_SPOTS_X = listOf(13.4f, 26.0f)
    const val MIRROR_STAGGER = 1.3f
    const val MIRROR_BOLT_SPEED = 3.6f
    const val MIRROR_BOLT_RANGE = 24f
    val MIRROR_SPREAD = (PI / 14).toFloat()
    const val MIRROR_DISTANCE = 5f
    /** Phase 3 haste. */
    const val VANE_HASTE = 1.35f
    /** Sanctified Judgment Circles: how many, how big, the warning glow, how long the burst lingers, and their hit (× his Judgement). */
    const val CIRCLES = 4
    const val CIRCLE_RADIUS = 2.1f
    const val CIRCLE_FUSE = 1.5f
    const val CIRCLE_AFTER = 0.35f
    /** Session 49: +38% (was 0.55). */
    const val CIRCLE_SHARE = 0.76f
    /** Session 49: the Shadow Clones of Phase 3: how many, their blade's reach, and the slow a cut leaves. */
    const val PHASE_3_CLONES = 2
    const val CLONE_REACH = 1.3f
    const val CLONE_SLOW = 0.75f
    const val CLONE_SLOW_SECONDS = 1.5f
    const val CIRCLE_INTERVAL = 4.6f
    const val CIRCLE_INTERVAL_3 = 6.5f
    /** Void-Lantern Waves (Phase 2): the first comes this soon, then one every [WAVE_INTERVAL] s, never two at once. */
    const val FIRST_WAVE = 3.5f
    const val WAVE_INTERVAL = 7.5f
    /** The Rift Guardian Vane: fewer circles, less often, his Twin Mirrors below this share of his health. */
    const val RIFT_CIRCLES = 3
    const val RIFT_CIRCLE_INTERVAL = 6f
    const val RIFT_FIRST_CIRCLES = 3f
    const val RIFT_MIRRORS_AT = 0.5f
    // ---- Session 38: Unique powers ([UniquePower]) ----
    /** Attacks Pierce: melee reach and arc, and a projectile's extra damage per foe passed through, up to this many foes. */
    const val PIERCE_SWING = 1.3f
    const val PIERCE_RAMP = 0.2f
    const val PIERCE_RAMP_FOES = 3
    const val TWIN_EVERY = 3
    /** The second bolt flies this far to the side of the first: near enough that both strike the same foe. */
    const val TWIN_OFFSET = 0.5f
    const val SHOCKWAVE_DAMAGE = 0.8f
    const val SHOCKWAVE_SPEED = 10f
    const val SHOCKWAVE_RANGE = 5.5f
    const val SHOCKWAVE_RADIUS = 0.6f
    const val WIND_SECONDS = 2f
    const val WIND_HASTE_PCT = 30
    const val EMBER_SECONDS = 3f
    const val EMBER_TICK = 0.5f
    const val EMBER_DAMAGE = 0.35f
    const val EMBER_WIDTH = 1.6f
    // ---- Session 56: the chase Uniques ([UniqueMight] has what grows with item level) ----
    const val QUAKE_RADIUS = 2.6f
    const val QUAKE_STAGGER = 0.4f
    const val QUAKE_GAP = 1f
    const val SPORE_PULSE_RADIUS = 3.2f
    const val SPORE_PULSE_SLOW_FOES = 0.55f
    const val SPORE_PULSE_SECONDS = 2f
    const val SPORE_PULSE_GAP = 1f
    const val SNARE_RADIUS = 1.8f
    const val SNARE_SECONDS = 3.5f
    const val SNARE_SLOW = 0.45f
    const val SNARE_HASTE_SECONDS = 2f
    const val SEAR_RADIUS = 3f
    const val SEAR_TICK = 1f
    /** Krag's and Vespera's extra chance at a Unique. */
    const val KRAG_UNIQUE_CHANCE = 0.06f
    const val VESPERA_UNIQUE_CHANCE = 0.08f
    /** Session 67: Corvus's and the Archon's (his was Vespera's), each mostly his own pinnacle Unique. */
    const val CORVUS_UNIQUE_CHANCE = 0.08f
    const val SOLARIUS_UNIQUE_CHANCE = 0.1f
    /** Session 69: Aelira's, of any deep Unique; the Stargazer's bolt, and how long its blink takes. */
    const val AELIRA_UNIQUE_CHANCE = 0.1f
    /** Session 70: Malakor's, likewise; and how often the Causeway's packs are champions. */
    const val MALAKOR_UNIQUE_CHANCE = 0.1f
    const val ROAD_ELITES = 3.5f
    /** Session 71: Aurelion's, mostly his own Crown; how often the Tempest bites; and Sanctuary Dome's span and reach. */
    const val AURELION_UNIQUE_CHANCE = 0.18f
    const val TEMPEST_TICK = 0.25f
    const val DOME_SECONDS = 4f
    const val DOME_REACH = 2.6f
    const val ASTRAL_BOLT_SPEED = 12.5f
    const val ASTRAL_BOLT_RANGE = 14f
    const val BLINK_VEIL = 0.4f
    // The pinnacle Uniques' powers.
    const val SUNLANCE_EVERY = 4
    const val SUNLANCE_GAP = 0.5f
    const val SUNLANCE_RADIUS = 2f
    const val SHADE_DELAY = 0.8f
    const val SHADE_RADIUS = 2.6f
    const val SHADE_REFUND = 1f
    const val LAST_LIGHT_BELOW = 0.4f
    const val LAST_LIGHT_SECONDS = 5f
    const val LAST_LIGHT_GAP = 20f
    const val FLASK_RECHARGE_SECONDS = 8f
    /** Recharge counts as "in combat" until this long after the last blow dealt or taken. */
    const val FLASK_COMBAT_WINDOW = 3f
    /** Caps on the parody Relics' Cooldown Reduction and Damage Reduction. */
    const val MAX_COOLDOWN_REDUCTION = 40
    const val MAX_DAMAGE_REDUCTION = 50
    /** Session 14: Evasion cap, in percent (Shadow Hood implicits). */
    const val MAX_EVASION = 30
    /** Session 21: Evasion with the Weasel's Lunge / Cloak buffs on top of the capped base never passes this. */
    const val MAX_BUFFED_EVASION = 75
    // ---- Session 21: Weasel Skirmisher ----
    const val VIPER_RADIUS = 1.75f
    val VIPER_ARC = (PI * 0.55).toFloat()
    const val VIPER_STRIKES = 2
    const val VIPER_STRIKE = 0.55f
    /** What ends the name of a blow a projectile dealt, in [threat]. */
    private const val BOLT = "_BOLT"
    const val VIPER_CRIT_MULTIPLIER = 1.95f // Session 22: was 2.2
    const val VENOM_CHANCE = 0.3f
    /** Venom per stack per second, as a share of the hit that applied it. */
    const val VENOM_SHARE = 0.18f
    const val VENOM_MAX_STACKS = 5
    const val VENOM_DURATION = 4f
    const val VENOM_TICK = 0.5f
    const val FAN_KNIVES = 5
    val FAN_SPREAD = (PI / 3).toFloat()
    const val FAN_RANGE = 8f
    const val FAN_SPEED = 15f
    const val FAN_RADIUS = 0.3f
    /** Session 64: +45% (was 0.75). The knives' Venom is a share of their hit, so it grows with it. */
    const val FAN_DAMAGE = 1.0875f
    const val FAN_SLOW = 0.7f
    const val FAN_SLOW_SECONDS = 2.5f
    const val SMOKE_RADIUS = 3f
    const val SMOKE_DURATION = 4f
    const val SMOKE_SLOW = 0.6f
    const val CLOAK_DURATION = 3f
    const val CLOAK_EVASION = 35
    const val STEP_LUNGE_DISTANCE = 5f
    const val STEP_LUNGE_SPEED = 24f
    const val STEP_LUNGE_WIDTH = 1.3f
    const val STEP_LUNGE_DAMAGE = 1.4f
    const val STEP_LUNGE_EVASION = 25
    const val STEP_LUNGE_EVASION_SECONDS = 2f
    /** The Rift creature pool, pack points, champion odds and the share of all points that summons the Guardian. */
    const val RIFT_POOL = 64
    const val RIFT_SURPLUS = 56
    /** Session 74: enough for [OrganicGen.MAX_CAMPS] packs of 5, half as large again. */
    const val VISION_POOL = 150
    /** Session 99: seconds between two bursts of a realm Guardian's that can both strike. */
    private const val BURST_GRACE = 0.18f
    /** Session 77: from one burst of a blueprint's vent to its next, and how long after it the next vent along opens. */
    const val VENT_PERIOD = 5.4f
    const val VENT_ROLL = 1.7f
    /** Session 55: a Spore-Mine left by a fallen creature: its reach, and the seconds before it bursts. */
    const val MINE_RADIUS = 1.6f
    const val MINE_FUSE = 1.2f
    /** Session 55: how long an Exalt lies in its light before the magnet may take it. */
    const val CHASE_LINGER = 2.4f
    const val RIFT_NORMAL_POINTS = 1
    const val RIFT_MAGIC_POINTS = 3
    const val RIFT_RARE_POINTS = 8
    const val RIFT_MAGIC_PACK = 0.22f
    const val RIFT_RARE_PACK = 0.10f
    const val RIFT_GOAL_SHARE = 0.7f
    /** Every biome's creatures are normalised to the Highroad's table HP / damage before the Rift-level curve. */
    const val RIFT_REF_HP = 750f
    const val RIFT_REF_DAMAGE = 55f
    const val RIFT_DROP_BONUS = 1.5f
    const val RIFT_ORB_CHANCE = 0.08f
    const val RIFT_GUARDIAN_HP = 5200f
    const val RIFT_GUARDIAN_DAMAGE = 46f
    const val RIFT_GUARDIAN_TIER_HP = 0.08f
    /** Extra magic find inside an Empowered Rift. */
    const val EMPOWER_MAGIC_FIND = 30
    /** The Guardian's bonus endgame-orb odds, and how much an Empower adds to each. */
    const val GUARDIAN_MOONSTONE = 0.5f
    const val GUARDIAN_CHAOS = 0.4f
    const val STEADY_CHAOS_TIER = 3
    const val STEADY_CHAOS = 0.75f
    const val EMPOWER_ORB_BONUS = 0.25f

    /** Session 38: a Rift Guardian's Uniques are a quarter as likely as they were, like every other Relic roll. */
    const val GUARDIAN_UNIQUE_SCALE = 0.25f

    /** Odds of a bonus Relic from a Rift Guardian: 3.5% at Tier 1, +0.5% per tier, ≤ 10%, +3.75% Empowered. */
    fun guardianRelicChance(plan: RiftPlan): Float = GUARDIAN_UNIQUE_SCALE * ((0.12f + 0.02f * plan.tier).coerceAtMost(0.4f) + (if (plan.empowered) 0.15f else 0f))

    /** Odds of a second bonus Unique from a Rift Guardian (a parody Relic until Session 56): 4.25% at Tier 1, +0.5% per tier, ≤ 11.25%, +2.5% Empowered. */
    fun guardianUniqueChance(plan: RiftPlan): Float = GUARDIAN_UNIQUE_SCALE * ((0.15f + 0.02f * plan.tier).coerceAtMost(0.45f) + (if (plan.empowered) 0.1f else 0f))

    /** Session 30: how far along its trail a patrol walks from home, how long each way, and its pace. */
    const val PATROL_REACH = 6.5f
    const val PATROL_SECONDS = 9f
    const val PATROL_PACE = 0.45f
    /** Session 89: near enough to a stop of a round to have reached it. */
    const val ROUND_REACH = 0.4f
    /** Session 43: a Proving Ground guard turns at each end of its landing this often. */
    const val PROVING_PATROL_SECONDS = 6f

    /** [CombatEngine.WILD_PACK_XP] for the common creatures of the four wild regions; bosses, Wardens and the Causeway pay in full. */
    fun packXp(t: EnemyType): Float = if (t.zone in ZoneDressing.ZONES && !t.isBoss && !t.isWarden && !t.isWanderer && t != EnemyType.VANE_SHADOW) CombatEngine.WILD_PACK_XP else 1f

    /** Which creatures a side quest's kills (or tokens) come from. */
    fun killTargets(q: SideQuest): Set<EnemyType> = KILL_TARGETS.getValue(q)

    /** Session 12: the creature lists live on [SideQuest.creatures] (by name) so the domain ledger can credit them. */
    private val KILL_TARGETS: Map<SideQuest, Set<EnemyType>> =
      SideQuest.entries.associateWith { q -> q.creatures.map { EnemyType.valueOf(it) }.toSet() }

    /** A token quest's drop odds per matching kill. */
    fun tokenChance(q: SideQuest): Float = when (q.region) {
      QuestRegion.BRIAR -> 0.35f
      else -> 0.45f
    }

    /** How close the hero must come for a town NPC to wave (Session 7). */
    const val GREET_RADIUS = 2.6f

    /** The Act each region (and its Boss Lair) belongs to. */
    fun actOf(z: Zone): StoryAct? = when (z) {
      // Session 13: the Causeway is Act I's epilogue (it resets and persists with Briar Hollow).
      Zone.BRIAR_HOLLOW, Zone.ROOT_DEN, Zone.ABBEY_CAUSEWAY, Zone.BRIAR_CELLAR -> StoryAct.I
      Zone.SUNKEN_CRYPTS, Zone.OSSUARY_SANCTUM, Zone.ABBEY_CELLAR -> StoryAct.II
      Zone.COPPERMILL_FOUNDRY, Zone.FOREMANS_WORKS, Zone.FOUNDRY_CELLAR -> StoryAct.III
      Zone.KINGS_HIGHROAD, Zone.INQUISITORS_COURT, Zone.HIGHROAD_CELLAR -> StoryAct.IV
      Zone.OAKHAVEN_WATCH, Zone.SHATTERED_RIFT, Zone.STAR_VISION, Zone.PROVING_GROUND, Zone.DEEPDELVE_HOLD, Zone.FUNGAL_WILDS, Zone.CRYSTAL_GALLERIES,
      Zone.SUNKEN_MYCELIUM, Zone.HOLLOW_THRONE, Zone.PETRIFIED_VAULTS, Zone.SUNSTONE_APPROACH, Zone.CLOCKWORK_BELFRY, Zone.SUNSTONE_SUMMIT, Zone.STARFALL_SANCTUM, Zone.ASTRAL_CAUSEWAY, Zone.STAR_CROWN_OBSERVATORY,
      Zone.RUNESAW_HALLS, Zone.GILDED_MEWS -> null
    }

    /** The Blighted Hunt region a creature's home zone belongs to (bosses carry their region's zone). */
    /** Session 17: the waystone Reset Region area [z] belongs to (the Causeway apart from Briar Hollow). */
    fun resetAreaOf(z: Zone): ResetArea? = when (z) {
      Zone.ABBEY_CAUSEWAY -> ResetArea.CAUSEWAY
      Zone.FUNGAL_WILDS -> ResetArea.WILDS
      Zone.CRYSTAL_GALLERIES -> ResetArea.GALLERIES
      Zone.RUNESAW_HALLS -> ResetArea.HALLS
      Zone.GILDED_MEWS -> ResetArea.MEWS
      Zone.SUNKEN_MYCELIUM -> ResetArea.MYCELIUM
      Zone.PETRIFIED_VAULTS -> ResetArea.VAULTS
      Zone.HOLLOW_THRONE -> ResetArea.THRONE
      Zone.SUNSTONE_APPROACH -> ResetArea.APPROACH
      Zone.CLOCKWORK_BELFRY -> ResetArea.BELFRY
      Zone.SUNSTONE_SUMMIT -> ResetArea.SUMMIT
      Zone.STARFALL_SANCTUM -> ResetArea.SANCTUM
      Zone.ASTRAL_CAUSEWAY -> ResetArea.STAR_ROAD
      Zone.STAR_CROWN_OBSERVATORY -> ResetArea.OBSERVATORY
      else -> huntRegionOf(z)?.let { ResetArea.of(it) }
    }

    fun huntRegionOf(z: Zone): HuntRegion? = when (actOf(z)) {
      StoryAct.I -> HuntRegion.BRIAR_HOLLOW
      StoryAct.II -> HuntRegion.SUNKEN_ABBEY
      StoryAct.III -> HuntRegion.COPPERMILL
      StoryAct.IV -> HuntRegion.HIGHROAD
      null -> null
    }

    /**
     * Session 50: the item level of one drop from [type]: on [tier]'s curve under its zone's top level (+[bonus] in a side cellar). The hero's
     * own ceiling ([HeroState.itemCeiling]) is applied on top by [LootGenerator].
     */
    fun lootLevel(type: EnemyType, random: Random, tier: DropTier = DropTier.NORMAL, bonus: Int = 0): Int = tier.roll(type.zone.levels.last + bonus, random)
      .let { if (type.zone.isSpire || type.zone.isAstral) it.coerceAtLeast(type.zone.levels.first + bonus) else it } // Session 60: Act III's gear is iLvl 31–34, never less (61: 34–37 in the Belfry)

    // ---- Session 39: drop rates ----
    /** Common creatures on the main roads (outside the side cellars and the Rifts) drop gear, orbs and Sets this much as often. */
    const val MAIN_PATH_DROP_SCALE = 0.65f
    /** A side cellar's creatures and champions: this much the odds, and this much extra magic find. */
    const val CELLAR_DROP_SCALE = 2.0f
    /**
     * Session 39: a side cellar holds two champion packs at +2 levels (twice the bodies, each worth more), so its creatures give half XP:
     * the cellar pays about what it did before in XP and far more in loot (`RegionLevelPacingTest` keeps a full clear within a level of v0.28).
     */
    const val CELLAR_XP = 0.5f
    const val CELLAR_MAGIC_FIND = 25
    /** Rift Bases: a Guardian's odds at Tier 5+ (more when Empowered), and a Rift Named Rare's. */
    const val RIFT_BASE_GUARDIAN_CHANCE = 0.3f
    const val RIFT_BASE_EMPOWERED_BONUS = 0.15f
    const val RIFT_BASE_NAMED_CHANCE = 0.05f
    fun riftBaseChance(plan: RiftPlan): Float = if (plan.tier < LootGenerator.RIFT_BASE_TIER) 0f else RIFT_BASE_GUARDIAN_CHANCE + (if (plan.empowered) RIFT_BASE_EMPOWERED_BONUS else 0f)
  }
}
