package com.example.froddom.sim

import com.example.froddom.domain.Act2State
import com.example.froddom.domain.Act3State
import com.example.froddom.domain.ActTab
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.Blacksmith
import com.example.froddom.domain.ForgeAction
import com.example.froddom.domain.ForgeResult
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.ItemSet
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.OrbCrafting
import com.example.froddom.domain.OrbPouch
import com.example.froddom.domain.PassiveTree
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RegionQuest
import com.example.froddom.domain.RiftModifier
import com.example.froddom.domain.RiftCrests
import com.example.froddom.domain.Rifts
import com.example.froddom.domain.Slot
import com.example.froddom.domain.StarChart
import com.example.froddom.domain.StarterKit
import com.example.froddom.domain.Vision
import com.example.froddom.engine.AiState
import com.example.froddom.engine.ClockworkBelfry
import com.example.froddom.engine.Deepdelve
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.GameEvent
import com.example.froddom.engine.GildedMews
import com.example.froddom.engine.Lair
import com.example.froddom.engine.RunesawHalls
import com.example.froddom.engine.SunstoneApproach
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import kotlin.math.PI
import kotlin.random.Random

/** The bosses the balance report covers, in campaign order. */
enum class SimBoss(val title: String, val zone: Zone) {
  GRIMFANG("Grimfang", Zone.BRIAR_HOLLOW),
  ABBOT("Abbot Hollowbone", Zone.SUNKEN_CRYPTS),
  FOREMAN("Foreman Ironwhisker", Zone.COPPERMILL_FOUNDRY),
  VANE("Inquisitor Vane", Zone.KINGS_HIGHROAD),
  KRAG("Krag", Zone.CRYSTAL_GALLERIES),
  HRUNGAR("Hrungar", Zone.RUNESAW_HALLS), // Session 79
  VESPERA("Matriarch Vespera", Zone.PETRIFIED_VAULTS),
  CORVUS("Belfry Master Corvus", Zone.CLOCKWORK_BELFRY),
  YSOLDE("Marshal Ysolde", Zone.GILDED_MEWS), // Session 79
  SOLARIUS("Archon Solarius", Zone.SUNSTONE_SUMMIT), // Session 65
  AELIRA("Star-Seer Aelira", Zone.STARFALL_SANCTUM), // Session 69
  MALAKOR("Lord Malakor", Zone.ASTRAL_CAUSEWAY), // Session 70
  AURELION("Sovereign Aurelion", Zone.STAR_CROWN_OBSERVATORY); // Session 71

  companion object { val LATE = listOf(SOLARIUS, AELIRA, MALAKOR, AURELION) }
}

/** One boss in one campaign. [shards] to [uniques] are what was earned since the boss before (or the start). */
class BossRecord(
  val boss: SimBoss, val arrivalLevel: Int, val attempts: Int, val won: Boolean, val bossDeaths: Int, val roadDeaths: Int,
  /** Seconds from the boss waking to the end of the fight, for every attempt that got that far. */
  val fights: List<Float>,
  val shards: Int, val orbs: Int, val runes: Int, val uniques: Int,
  /** Session 75: Set pieces found since the boss before, and how many of one set were worn into the fight. */
  val sets: Int = 0, val worn: Int = 0,
)

/** Session 75: one Rift the bot ran: [won] if its Guardian fell. [sets] is the Set pieces it paid. */
class RiftRecord(val tier: Int, val heroLevel: Int, val won: Boolean, val deaths: Int, val seconds: Float, val sets: Int)

/** Session 90: one try at holding the Great Sun-Standard (Quest XIII): won, or fell with [waves] waves called. [low] is the least life the hero had in it, as a share of Max HP. */
class HoldTry(val won: Boolean, val died: Boolean, val seconds: Float, val waves: Int, val flasks: Int, val low: Float, val helped: Boolean)

/** Session 75: Act IV as the same hero plays it after [rifts], the four free tiers at the end of Act III ([CampaignBot.DETOUR]). */
class DetourResult(val rifts: List<RiftRecord>, val levelAfter: Int, val bosses: List<BossRecord>, val log: CampaignLog,
  /** Session 78: all of [rifts] together, and the Act IV that followed. */
  val riftLeg: Leg, val actFour: Leg)

/**
 * Session 78: one stretch of a campaign (an Act up to its last quest's reward, or the detour's Rifts) on the simulation's clock. Everything the bot lived through is in it: packs, bosses, lost attempts, levelling
 * up again after them, looting, waking and warming up, also what it was given help with. The walking is not, as the bot is set down beside each pack.
 */
class Leg(val seconds: Float, val startLevel: Int, val endLevel: Int, val deaths: Int, val flasks: Int)

class CampaignResult(val preset: BuildPreset, val seed: Int, val bosses: List<BossRecord>, val endLevel: Int, val notes: List<String>, val gameSeconds: Float, val log: CampaignLog,
  /** Session 75: the same hero's Act IV with a detour through the Rifts first, and a run at each of [CampaignBot.LADDER]'s tiers after Aurelion. */
  val detour: DetourResult? = null, val ladder: List<RiftRecord> = emptyList(),
  /** Session 78: Acts I to IV, straight through. */
  val acts: Map<ActTab, Leg> = emptyMap(),
  /** Session 82: the same hero's climb of each endgame ladder, both from the moment Aurelion's quest was paid. */
  val climbs: Map<Ladder, Climb> = emptyMap(),
  /** Session 83: the same climbs again from the same moment, on crafted Rare maps. */
  val rareClimbs: Map<Ladder, Climb> = emptyMap(),
  /** Session 84: the same hero again from the same moment, farming. */
  val farming: Farming? = null,
  /** Session 90: every try at Quest XIII's hold. */
  val holds: List<HoldTry> = emptyList()) {
  fun climbs(kind: MapKind): Map<Ladder, Climb> = if (kind == MapKind.PLAIN) climbs else rareClimbs
}

/**
 * Session 62: plays one hero of [preset] from Level 1 through Acts I to IV on the real [GameEngine]: clears most of each region, does the main
 * quests, spends every passive point, wears the best of what drops, tempers it, and fights each boss until it falls.
 *
 * Session 75: at the end of Act III a second bot takes the same hero through Rift Tiers 1–4 and then Act IV, to see what the detour is worth, and after
 * Aurelion the first one tries a Rift at each of a few Crest tiers.
 *
 * Session 82: and from that same moment two more bots climb the Rift ladder and the Star Chart, Tier 1 to 15 ([climb]). Session 83: and two more do it on crafted Rare maps. Session 84: and a fifth farms Tiers 8–12 and is tried at Tier 15 before, along the way and after ([farm]). Only those five work their finds with orbs.
 *
 * What it leaves out: the walking (it is set down a few steps from each pack, so floor and track traps rarely matter), side quests,
 * shopping and (but for the climbs and the farming) orb crafting. A boss that beats it [MAX_ATTEMPTS] times is put to one blow from death so the campaign can go on, and counts as lost.
 */
class CampaignBot(
  val preset: BuildPreset, val seed: Int, private val skill: PilotSkill = PilotSkill(), start: HeroState = StarterKit.newHero(HeroProfile.create("Balance", preset.heroClass)),
  /** Session 115: with or without [GameEngine.critOverflow]. */
  private val overflow: Boolean = true,
) {
  val g: GameEngine = GameEngine(
    start, World(seed * 101, layoutSeed = seed.toLong()), seed = seed * 7919L + preset.id.hashCode(),
  )
  init { g.critOverflow = overflow }
  private val random = Random(seed * 31L + preset.id.hashCode() * 17L)
  val pilot = BotPilot(g, random, skill)
  /** Session 63: what every skill, blow and fight came to. */
  val log = CampaignLog(g).also { g.combatLog = it }

  private val records = ArrayList<BossRecord>()
  val notes = ArrayList<String>()
  private val holds = ArrayList<HoldTry>()
  private var deaths = 0
  private var deathsAtLastBoss = 0
  /** Session 78: seconds simulated. The engine's own clock is a Float, which drifts over a campaign's hours. */
  private var clock = 0.0

  // Earned since the last boss.
  private var shards = 0
  private var orbs = 0
  private var runes = 0
  private var uniques = 0
  private var knownShards = g.hero.forgeShards
  private var knownOrbs = g.hero.orbs.total
  private var sets = 0
  private val knownItems = start.bag.mapTo(HashSet()) { it.id }

  private var nextPassive = start.passives.sumOf { start.passiveRanks[it] ?: 1 }
  private var tidyLevel = 0

  // ---------------------------------------------------------------- the campaign

  /** Session 90: with [last] below 4 the campaign ends with that Act, and there is no endgame. */
  fun play(farm: Boolean = true, last: Int = 4): CampaignResult {
    tidy()
    val acts = LinkedHashMap<ActTab, Leg>()
    acts[ActTab.ACT_I] = leg(::actOne)
    if (last >= 2) acts[ActTab.ACT_II] = leg(::actTwo)
    if (last >= 3) acts[ActTab.ACT_III] = leg(::actThree)
    if (last < 4) return CampaignResult(preset, seed, records, g.hero.level, notes, clock.toFloat(), log, acts = acts, holds = holds)
    val detour = CampaignBot(preset, seed, skill, g.hero, overflow).afterRifts()
    acts[ActTab.ACT_IV] = leg(::actFour)
    val end = g.hero.level
    val seconds = clock.toFloat()
    // Before the Rifts below change the hero. As saved: g.hero alone has a stale nextItemId, and items with the same id get mixed up.
    val rested = g.saveState().copy(orbs = OrbPouch())
    val (climbs, rareClimbs) = MapKind.entries.map { kind -> Ladder.entries.associateWith { CampaignBot(preset, seed, skill, rested, overflow).climb(it, kind) } }
    val farming = if (farm) CampaignBot(preset, seed, skill, rested, overflow).farm() else null
    val ladder = LADDER.map { rift(it, tries = 1) }
    return CampaignResult(preset, seed, records, end, notes, seconds, log, detour, ladder, acts, climbs, rareClimbs, farming, holds)
  }

  /** Session 78: plays [stretch] and says what it took. */
  private fun leg(stretch: () -> Unit): Leg {
    drain()
    val began = clock
    val level = g.hero.level
    val fallen = deaths
    val drunk = log.flasks
    stretch()
    drain()
    return Leg((clock - began).toFloat(), level, g.hero.level, deaths - fallen, log.flasks - drunk)
  }

  /** Session 75: [DETOUR]'s Rifts, then Act IV. */
  private fun afterRifts(): DetourResult {
    val rifts = ArrayList<RiftRecord>()
    val riftLeg = leg { DETOUR.mapTo(rifts) { rift(it, tries = 3) } }
    val actFour = leg(::actFour)
    return DetourResult(rifts, riftLeg.endLevel, records, log, riftLeg, actFour)
  }

  /** Runs a Rift of [tier], up to [tries] times if the hero falls in it. Past the free tiers it is handed a plain Crest. */
  private fun rift(tier: Int, tries: Int): RiftRecord {
    val level = g.hero.level
    val before = deaths
    val had = sets
    val began = g.time
    var won = false
    log.mute = true
    for (n in 1..tries) {
      won = riftOnce(tier).won
      if (won) break
    }
    log.mute = false
    rest()
    temper()
    trace("Rift Tier $tier ${if (won) "closed" else "lost"}, ${deaths - before} deaths, ${sets - had} Set pieces")
    return RiftRecord(tier, level, won, deaths - before, g.time - began, sets - had)
  }

  /** One visit to a map: [won] if its Guardian fell, [met] if the hero got as far as fighting it. */
  private class Visit(val won: Boolean, val met: Boolean)

  private fun riftOnce(tier: Int, mods: List<RiftModifier> = emptyList()): Visit {
    rest()
    place(g.world.riftStone + Vec2(0f, 1.2f))
    if (tier <= Rifts.GATE_TIER) g.planRift(tier) else must("a Tier $tier Crest") { g.insertCrest(g.giveCrest(tier, mods).id) }
    must("a Tier $tier Rift") { g.openRift() }
    val run = g.riftRun!!
    val passedBy = HashSet<Int>()
    var won = false
    while (g.riftRun === run && !run.guardianSpawned) {
      val next = g.enemies.filter { it.rift && !it.riftGuardian && it.alive && it.id !in passedBy }.minByOrNull { it.pos.dist(g.pos) } ?: break
      if (!hunt(next)) passedBy += next.id
    }
    val met = g.riftRun === run && run.guardianSpawned
    if (met) {
      won = duel(g.riftGuardian!!).first
      aftermath()
    }
    if (g.riftRun != null) g.leaveRift(won)
    drain()
    return Visit(won, met)
  }

  /** Session 82: a Vision with a Star-Lens of [mods]: [CLEAR_SHARE] of its creatures, nearest first, then its Guardian in its hall. */
  private fun visionOnce(v: Vision, mods: List<RiftModifier>): Visit {
    rest()
    g.chartBonus = false // Session 96: a farmed chart would lift these figures over the older reports'
    place(g.world.astrolabe + Vec2(0f, 1f))
    must("the Vision of ${v.name}") { g.openVision(v, g.giveLens(v, mods).id) }
    val run = g.visionRun!!
    fun left() = g.enemies.filter { it.vision && !it.riftGuardian && it.alive }
    val total = left().size
    val passedBy = HashSet<Int>()
    while (g.visionRun === run && !g.heroDead && left().size > total * (1f - CLEAR_SHARE)) {
      val next = left().filter { it.id !in passedBy }.minByOrNull { it.pos.dist(g.pos) } ?: break
      if (!hunt(next)) passedBy += next.id
    }
    if (g.visionRun === run && !g.heroDead) recover()
    // Session 83: asked after the breather, which a straggler can end. The Vision is folded away then, and its Guardian only looks felled.
    val met = g.visionRun === run && !g.heroDead
    var won = false
    if (met) {
      won = duel(g.visionGuardian).first
      aftermath()
    }
    if (g.visionRun != null) g.leaveVision()
    drain()
    return Visit(won, met)
  }

  /**
   * Session 82: straight up [ladder], one cleared map a tier and no going back for more. A tier that beats the hero [CLIMB_TRIES] times ends the climb. What drops is worn, tempered and worked with the orbs found on
   * the way ([craft]); the campaign's own unspent orbs stay behind. Every map is opened with a Crest or Star-Lens handed to the hero:
   * plain, or (Session 83) Rare and rolled afresh for every try. Both kinds go up the same stars.
   */
  private fun climb(ladder: Ladder, kind: MapKind): Climb {
    log.mute = true
    crafts = true
    tidy()
    val stars = Random(seed * 8209L + preset.id.hashCode())
    val bench = Random(seed * 8311L + preset.id.hashCode())
    val runs = ArrayList<ClimbRun>()
    val startLevel = g.hero.level
    for (tier in 1..Ladder.TOP) {
      val star = if (ladder == Ladder.VISIONS) StarChart.ofTier(tier).filter { StarChart.open(g.hero.chart, it) }.random(stars) else null
      var won = false
      for (n in 1..CLIMB_TRIES) {
        val level = g.hero.level
        val fallen = deaths
        val began = clock
        val mods = if (kind == MapKind.RARE && (star != null || tier > Rifts.GATE_TIER)) rareMods(bench) else emptyList()
        val visit = if (star != null) visionOnce(star, mods) else riftOnce(tier, mods)
        won = visit.won
        runs += ClimbRun(tier, level, won, deaths - fallen, visit.met, (clock - began).toFloat(), mods)
        rest()
        temper()
        trace("${kind.label} ${ladder.label} Tier $tier${star?.let { " (${it.name})" } ?: ""} try $n: ${if (won) "cleared" else "lost"}${if (visit.met) "" else " before its Guardian"} in ${runs.last().seconds.toInt()} s ${mods.joinToString { it.short }}")
        if (won) break
      }
      if (!won) break
    }
    return Climb(ladder, startLevel, g.hero.level, runs, orbsUsed)
  }

  /**
   * Session 84: [Farming.LAST] maps of Tiers 8–12 one after another, Rifts and Visions by turns, each tier as often as the next. Nothing is made up for the hero: maps are handed over with the modifiers they
   * would have off the ground, a lost one is spent like any other, and what drops is all there is to wear, temper and craft with. At each of [Farming.CHECKPOINTS] the hero as they stand goes to Tier 15 ([trials]).
   */
  private fun farm(tried: Boolean = true): Farming {
    log.mute = true
    crafts = true
    // Every star lit, so that any Vision can be entered: how far a hero has climbed is not what is asked here.
    g.lightAllStars()
    tidy()
    val deals = Random(seed * 8419L + preset.id.hashCode())
    val decks = Ladder.entries.associateWith { ArrayDeque<Int>() }
    val runs = ArrayList<FarmRun>()
    val stops = ArrayList<Checkpoint>()
    for (n in 0..Farming.LAST) {
      if (n in Farming.CHECKPOINTS) stops += Checkpoint(n, Gear.of(preset, g.hero), if (tried) trials(g.saveState()) else emptyMap(), runs.toList(), orbsUsed)
      if (n == Farming.LAST) break
      val ladder = Ladder.entries[n % Ladder.entries.size]
      val deck = decks.getValue(ladder)
      if (deck.isEmpty()) deck += Farming.TIERS.shuffled(deals)
      val tier = deck.removeFirst()
      val hadUniques = uniques
      val hadSets = sets
      val run = visit(ladder, tier, RiftCrests.rollMods(deals), deals)
      rest()
      temper()
      runs += FarmRun(ladder, run, uniques - hadUniques, sets - hadSets)
      trace("farming ${n + 1}: ${ladder.map} Tier $tier ${if (run.won) "cleared" else "lost"} in ${run.seconds.toInt()} s")
    }
    return Farming(preset, seed, stops)
  }

  /** Session 84: [Farming.TRIES] Tier 15 maps of either ladder and kind, each by a fresh copy of [hero], so nothing found in one helps in the next. The same stars and modifiers wait at every checkpoint. */
  private fun trials(hero: HeroState): Map<Pair<Ladder, MapKind>, List<ClimbRun>> = buildMap {
    for (ladder in Ladder.entries) for (kind in MapKind.entries) put(ladder to kind, List(Farming.TRIES) { n ->
      val rolls = Random(seed * 8513L + n * 101L + preset.id.hashCode())
      val mods = if (kind == MapKind.RARE) rareMods(rolls) else emptyList()
      CampaignBot(preset, seed + (n + 1) * TRIAL_SEED, skill, hero, overflow).apply { log.mute = true }.visit(ladder, Ladder.TOP, mods, rolls)
    })
  }

  /** Session 115: Acts I to IV and no more. */
  fun acts(): CampaignResult {
    tidy()
    actOne(); actTwo(); actThree(); actFour()
    return CampaignResult(preset, seed, records, g.hero.level, notes, clock.toFloat(), log)
  }

  /** Session 115: and [Farming.LAST] farmed maps after them: the hero as they stand then. */
  fun farmedHero(): HeroState {
    val rested = g.saveState().copy(orbs = OrbPouch())
    return CampaignBot(preset, seed, skill, rested, overflow).also { it.farm(tried = false) }.g.saveState()
  }

  /** Session 115: [tries] Tier 15 Visions of [kind] by fresh copies of [hero]: the same stars, modifiers and dice whoever asks. */
  fun topVisions(hero: HeroState, kind: MapKind, tries: Int): List<ClimbRun> = List(tries) { n ->
    val rolls = Random(seed * 8513L + n * 101L + preset.id.hashCode())
    val mods = if (kind == MapKind.RARE) rareMods(rolls) else emptyList()
    CampaignBot(preset, seed + (n + 1) * TRIAL_SEED, skill, hero, overflow).apply { log.mute = true }.visit(Ladder.VISIONS, Ladder.TOP, mods, rolls)
  }

  /** One map of [tier], whichever ladder it is on, as a record. */
  private fun visit(ladder: Ladder, tier: Int, mods: List<RiftModifier>, stars: Random): ClimbRun {
    val level = g.hero.level
    val fallen = deaths
    val began = clock
    val visit = if (ladder == Ladder.VISIONS) visionOnce(StarChart.ofTier(tier).random(stars), mods) else riftOnce(tier, mods)
    return ClimbRun(tier, level, visit.won, deaths - fallen, visit.met, (clock - began).toFloat(), mods)
  }

  private fun actOne() {
    g.acceptQuest()
    clear(Zone.BRIAR_HOLLOW, EnemyType.THORNHIDE_WARDEN)
    lair(SimBoss.GRIMFANG, Lair.ROOT_DEN)
    reward(g.turnInQuest())
    must("the Causeway quest") { g.acceptCausewayQuest() }
    clear(Zone.ABBEY_CAUSEWAY, EnemyType.GATEKEEPER_VESPER)
    reward(g.turnInCausewayQuest())
    must("the Abbey quest") { g.acceptAbbeyQuest() }
    clear(Zone.SUNKEN_CRYPTS, EnemyType.GRAVEKNELL_WARDEN)
    lair(SimBoss.ABBOT, Lair.OSSUARY_SANCTUM)
    reward(g.turnInAbbeyQuest())
    must("the Foundry quest") { g.acceptRegionQuest(RegionQuest.FOUNDRY) }
    clear(Zone.COPPERMILL_FOUNDRY, EnemyType.COGSWORTH_WARDEN)
    lair(SimBoss.FOREMAN, Lair.FOREMANS_WORKS)
    reward(g.turnInRegionQuest(RegionQuest.FOUNDRY))
    must("the Highroad quest") { g.acceptRegionQuest(RegionQuest.HIGHROAD) }
    clear(Zone.KINGS_HIGHROAD, EnemyType.BRIARMAW_WARDEN)
    lair(SimBoss.VANE, Lair.INQUISITORS_COURT)
    reward(g.turnInRegionQuest(RegionQuest.HIGHROAD))
    reward(g.reforgeCrown())
    g.hearRiftTalk()
    g.chooseAct(true)
  }

  private fun actTwo() {
    must("the Descent") { g.hero.act2.descentOpen && g.descend() }
    must("Quest V") { g.acceptLantern() }
    clear(Zone.FUNGAL_WILDS)
    escortPip()
    reward(g.turnInLantern())
    must("Quest VI") { g.acceptGalleries() }
    clear(Zone.CRYSTAL_GALLERIES)
    boss(SimBoss.KRAG, { g.krag }) { g.geodes().all { !it.alive || hunt(it) } }
    reward(g.turnInGalleries())
    // Session 79: the Runesaw Halls.
    must("Quest VII") { g.acceptHalls() }
    must("the Runesaw Halls") { g.enterHalls() }
    clear(Zone.RUNESAW_HALLS)
    for (i in 0 until Act2State.BRAKES) objective("Rune-Brake $i", { g.hero.act2.brakeSet(i) }) {
      if (guards(g.hallsGarrison().filter { it.type != EnemyType.LAST_SMELTER }, g.world.halls(RunesawHalls.BRAKES[i]), RunesawHalls.BRAKE_GUARD)) g.setBrake(i)
    }
    boss(SimBoss.HRUNGAR, { g.hrungar }) { true }
    reward(g.turnInHalls())
    must("Quest VIII") { g.acceptMycelium() }
    clear(Zone.SUNKEN_MYCELIUM)
    for (i in 0 until Act2State.VALVES) objective("Sluice-Valve $i", { g.hero.act2.valveTurned(i) }) {
      val at = g.world.mycelium(Deepdelve.VALVES[i])
      if (guards(g.deepResidents().filter { it.type == EnemyType.CRYSTAL_SALAMANDER }, at, Deepdelve.VALVE_GUARD)) g.turnValve(i)
    }
    reward(g.turnInMycelium())
    must("Quest IX") { g.acceptVaults() }
    clear(Zone.PETRIFIED_VAULTS)
    objective("Gorrath and his key", { g.hero.act2.throneOpen }) { hunt(g.rootWarden) }
    reward(g.turnInVaults())
    must("Quest X") { g.acceptThrone() }
    boss(SimBoss.VESPERA, { g.vespera }) {
      g.enterThrone() && g.tendrils().all { t -> !t.alive || (guards(g.tendrilGuards(), t.pos, 7f) && hunt(t)) }
    }
    reward(g.turnInThrone())
  }

  private fun actThree() {
    place(g.world.hold(Deepdelve.SUN_LIFT))
    must("the Sunstone Lift") { g.ascendLift() }
    must("Quest XI") { g.acceptAscent() }
    clear(Zone.SUNSTONE_APPROACH)
    for (i in 0 until Act3State.BEACONS) objective("Beacon $i", { g.hero.act3.beaconLit(i) }) {
      if (guards(g.garrison(), g.world.spire(SunstoneApproach.BEACONS[i]), SunstoneApproach.BEACON_GUARD)) g.lightBeacon(i)
    }
    objective("the Gate Captain", { g.hero.act3.captainSlain }) { hunt(g.gateCaptain) }
    reward(g.turnInAscent())
    must("Quest XII") { g.acceptChime() }
    must("the Belfry") { g.enterBelfry() }
    clear(Zone.CLOCKWORK_BELFRY)
    for (i in 0 until Act3State.BELLS) objective("Chime-Bell $i", { g.hero.act3.bellStilled(i) }) {
      if (guards(g.belfryGarrison().filter { it.type != EnemyType.BELFRY_MASTER }, g.world.belfry(ClockworkBelfry.BELLS[i]), ClockworkBelfry.BELL_GUARD)) g.stillBell(i)
    }
    boss(SimBoss.CORVUS, { g.corvus }) { true }
    reward(g.turnInChime())
    // Session 65: the finale.
    // Session 79: the Gilded Mews.
    must("Quest XIII") { g.acceptMews() }
    must("the Gilded Mews") { g.enterMews() }
    clear(Zone.GILDED_MEWS)
    objective("the Great Sun-Standard", { g.hero.act3.coloursStruck }) {
      if (guards(g.mewsGarrison().filter { it.type != EnemyType.FALCON_MARSHAL }, g.world.mews(GildedMews.STANDARD), GildedMews.STANDARD_GUARD)) holdWinch()
    }
    boss(SimBoss.YSOLDE, { g.ysolde }) { true }
    reward(g.turnInMews())
    must("Quest XIV") { g.acceptCrown() }
    must("the Summit") { g.enterSummit() }
    clear(Zone.SUNSTONE_SUMMIT)
    boss(SimBoss.SOLARIUS, { g.solarius }) { true }
    reward(g.turnInCrown())
  }

  /** Session 69: the Starfall Sanctum; Session 70: the Astral Causeway; Session 71: and the Star-Crown Observatory. */
  private fun actFour() {
    must("the Starlight Lift") { g.enterStarfall() }
    must("Quest XV") { g.acceptFragments() }
    clear(Zone.STARFALL_SANCTUM)
    boss(SimBoss.AELIRA, { g.aelira }) { true }
    reward(g.turnInFragments())
    must("Quest XVI") { g.acceptWarden() }
    must("the Star-Road") { g.enterStarRoad() }
    clear(Zone.ASTRAL_CAUSEWAY)
    boss(SimBoss.MALAKOR, { g.malakor }) { true }
    reward(g.turnInWarden())
    must("Quest XVII") { g.acceptHeavens() }
    must("the Star-Gate") { g.enterObservatory() }
    clear(Zone.STAR_CROWN_OBSERVATORY)
    boss(SimBoss.AURELION, { g.aurelion }) { true }
    reward(g.turnInHeavens()?.first())
  }

  /** With `-Dfroddom.trace=true`: what the bot is about, for working on it. */
  private fun trace(what: String) {
    if (TRACE) println("${preset.id} #$seed %6.0f s  Lv %d  %s  | HP %d armour %d flat %d dmg %d%% as %d%% crit %d block %d loh %d gold %d".format(
      g.time, g.hero.level, what, g.stats.maxHp, g.stats.armour, g.stats.flatDamage, g.stats.damagePct, g.stats.attackSpeedPct, g.stats.critChance, g.stats.blockChance, g.stats.lifeOnHit, g.hero.gold))
  }

  private fun must(what: String, ok: () -> Boolean) = check(ok()) { "${preset.id} #$seed: could not take up $what (Lv ${g.hero.level}, ${g.hero.act2}, ${g.hero.act3})" }

  // ---------------------------------------------------------------- objectives

  /** Works at [go] until [done]; after [MAX_ATTEMPTS] failures whoever stands in the way is weakened, and it is noted. */
  private fun objective(what: String, done: () -> Boolean, go: () -> Unit) {
    var tries = 0
    while (!done()) {
      tries++
      check(tries < MAX_ATTEMPTS * 3) { "${preset.id} #$seed is stuck at $what" }
      if (tries == MAX_ATTEMPTS) notes += "needed help with $what (Lv ${g.hero.level})"
      help(tries >= MAX_ATTEMPTS)
      if (tries > 1) rest() // which brings the region's creatures back, so never without need
      go()
      help(false)
    }
  }

  /** Whoever is being fought stands at one blow from death. */
  private var weaken = false

  /** Help from outside: what comes of it is no measure of the build, so the log stops listening. */
  private fun help(on: Boolean) { weaken = on; log.mute = on }

  private fun guards(all: List<Enemy>, at: Vec2, within: Float): Boolean = all.filter { it.home.dist(at) < within }.all { !it.alive || hunt(it) }

  /** Most of [zone]'s creatures, nearest first, and always its [warden] (who holds the lair's key). */
  private fun clear(zone: Zone, warden: EnemyType? = null, share: Float = CLEAR_SHARE) {
    fun left() = residents(zone).filter { it.alive }
    val total = left().size
    val passedBy = HashSet<Int>()
    var at = left().firstOrNull()?.home ?: return
    while (left().size > total * (1f - share)) {
      val e = left().filter { it.id !in passedBy }.minByOrNull { it.home.dist(at) } ?: break
      at = e.home
      if (!hunt(e)) passedBy += e.id
    }
    trace("cleared $zone: $total creatures")
    if (warden != null) objective(warden.displayName, { g.enemies.none { it.type == warden && it.alive } || warden.wardenKey?.let { it in g.hero.sealKeys } == true }) {
      hunt(g.enemies.first { it.type == warden })
    }
    temper()
  }

  private fun residents(zone: Zone) = g.enemies.filter { !it.pooled && it.type !in BOSSES && it.damage > 0f && g.world.zoneAt(it.home) == zone }

  /** Session 89, Quest XIII: looses the Great Sun-Standard's winch and fights beside it until the colours are down, or the hero is. */
  private fun holdWinch() {
    val at = g.world.mews(GildedMews.STANDARD)
    recover()
    place(at + Vec2(0f, 1.4f))
    if (!g.looseWinch()) return
    pilot.anchor = { at }
    var time = 0f
    val drunk = log.flasks
    var waves = 0
    var low = 1f
    log.beginPack(ActTab.ACT_III)
    while (g.standardHold != null && !g.heroDead && time < 180f) {
      val foe = g.holdFoes().minByOrNull { it.pos.dist(g.pos) }
      if (weaken) g.hp = g.stats.maxHp.toFloat()
      frame(foe)
      time += BotPilot.DT
      waves = g.standardHold?.waves ?: waves
      low = minOf(low, g.hp / g.stats.maxHp)
    }
    pilot.anchor = null
    holds += HoldTry(g.hero.act3.coloursStruck, g.heroDead, time, waves, log.flasks - drunk, low.coerceAtLeast(0f), weaken)
    log.endPack(time, g.hero.act3.coloursStruck)
    trace("held the winch: ${g.hero.act3.coloursStruck} in ${time.toInt()} s")
    aftermath()
  }

  /** Quest V: Pip walks to his Watchpost, and three ambushes have to be beaten off him on the way. */
  private fun escortPip() {
    var tries = 0
    while (g.hero.act2.lantern == QuestStage.ACTIVE) {
      tries++
      check(tries < MAX_ATTEMPTS * 2) { "${preset.id} #$seed: Pip never reached the Watchpost" }
      val help = tries > MAX_ATTEMPTS / 2
      if (tries == MAX_ATTEMPTS / 2 + 1) notes += "Pip needed help on the road (Lv ${g.hero.level})"
      rest()
      place(g.world.pipRoad[0] + Vec2(1f, 0f))
      pilot.anchor = { g.escort?.pos ?: g.pos }
      var time = 0f
      while (time < 420f && !g.heroDead && g.hero.act2.lantern == QuestStage.ACTIVE) {
        val foe = g.enemies.filter { it.alive && !it.veiled && it.damage > 0f && it.state != AiState.IDLE && it.pos.dist(g.pos) < 14f }.minByOrNull { it.pos.dist(g.escort?.pos ?: g.pos) }
        log.mute = help
        if (help) { g.hp = g.stats.maxHp.toFloat(); g.escort?.hp = Deepdelve.PIP_HP }
        frame(foe)
        time += BotPilot.DT
      }
      pilot.anchor = null
      log.mute = false
      aftermath()
    }
  }

  // ---------------------------------------------------------------- bosses

  private fun lair(b: SimBoss, lair: Lair) = boss(b, { g.bossOf(lair) }) { g.enterLair(lair) }

  /** Fights a boss until it falls. [approach] is everything that has to be done first in the same visit; false ends the visit there (a lost attempt if the hero fell). */
  private fun boss(b: SimBoss, who: () -> Enemy, approach: () -> Boolean) {
    val road = deaths - deathsAtLastBoss
    val level = g.hero.level
    val worn = ItemSet.entries.maxOf { g.hero.equipment.piecesOf(it) }
    val fights = ArrayList<Float>()
    val before = deaths
    var attempts = 0
    var won = false
    var visits = 0
    while (true) {
      check(visits++ < MAX_ATTEMPTS * 5) { "${preset.id} #$seed can't get to ${b.title}" }
      rest()
      if (visits == 1) log.sheet(b, preset)
      val helped = attempts >= MAX_ATTEMPTS
      val diedBefore = deaths
      check(attempts < MAX_ATTEMPTS * 2) { "${preset.id} #$seed: ${b.title} won't fall even with help" }
      help(helped)
      val there = approach()
      // Only slow about what guards the boss: that is no fight lost.
      if (!there && !g.heroDead && deaths == diedBefore) { help(false); continue }
      attempts++
      log.begin(b, attempts, who().level)
      if (!there) log.end(false, 0f, 1f, onTheWay = true)
      if (there) {
        val fresh = who().hp / who().maxHp
        val fight = duel(who())
        log.end(fight.first, fight.second, who().hp / who().maxHp)
        trace("${b.title} attempt $attempts: ${if (fight.first) "won" else "lost"} in ${fight.second.toInt()} s (boss ${who().maxHp.toInt()} HP, armour ${who().type.armour}, at ${(fresh * 100).toInt()} % when it began)")
        if (!helped) fights += fight.second
        if (fight.first) { won = !helped; break }
      }
      aftermath()
      help(false)
      // Beaten twice: a player goes and levels before trying again.
      if (!helped && attempts % 2 == 0) { rest(); clear(b.zone, share = FARM_SHARE) }
    }
    help(false)
    aftermath()
    records += BossRecord(b, level, minOf(attempts, MAX_ATTEMPTS), won, deaths - before, road, fights, shards, orbs, runes, uniques, sets, worn)
    deathsAtLastBoss = deaths
    shards = 0; orbs = 0; runes = 0; uniques = 0; sets = 0
    temper()
  }

  /** Won?, and the seconds it took. Also what the balance tests run on its own. */
  fun duel(boss: Enemy, limit: Float = FIGHT_LIMIT): Pair<Boolean, Float> {
    if (boss.type != EnemyType.VESPERA && boss.type != EnemyType.KRAG || boss.pos.dist(g.pos) > 12f) place(spotNear(boss)) // those two are awake already
    pilot.forget()
    var time = 0f
    var idle = 0f
    while (boss.alive && !g.heroDead && time < limit) {
      // What shields the boss goes first, then the boss; the engine aims at whoever is nearest anyway.
      val screen = if (boss.wardUp) g.liveAcolytes().minByOrNull { it.pos.dist(g.pos) } else null
      if (weaken) boss.hp = minOf(boss.hp, 1f)
      frame(screen ?: boss)
      if (boss.state == AiState.IDLE && boss.hp >= boss.maxHp) {
        idle += BotPilot.DT
        if (idle > 3f) { idle = 0f; place(spotNear(boss)) }
      } else {
        time += BotPilot.DT
      }
      if (boss.state == AiState.RETURN) { idle += BotPilot.DT; if (idle > 2f) { idle = 0f; place(spotNear(boss)) } }
    }
    return !boss.alive to time
  }

  // ---------------------------------------------------------------- one pack

  /** Sets the hero down near [target] and fights until it and whoever joined in are dead. False if the hero fell or it took too long. */
  private fun hunt(target: Enemy): Boolean {
    if (!target.alive) return true
    recover()
    place(spotNear(target))
    pilot.forget()
    var time = 0f
    if (target.damage > 0f) log.beginPack(g.world.zoneAt(target.home).actTab)
    while (!g.heroDead && time < PACK_LIMIT) {
      if (weaken) target.hp = minOf(target.hp, 1f)
      val foe = if (target.alive) {
        // A wall of bodies in front of a totem is fought first.
        g.enemies.filter { it.alive && !it.veiled && it.type !in BOSSES && it.damage > 0f && it.state != AiState.IDLE && it.pos.dist(g.pos) < 3.5f }.minByOrNull { it.pos.dist(g.pos) } ?: target
      } else {
        g.enemies.filter { it.alive && it.type !in BOSSES && it.damage > 0f && it.state != AiState.IDLE && it.state != AiState.RETURN && it.pos.dist(g.pos) < 10f }
          .minByOrNull { it.pos.dist(g.pos) } ?: break
      }
      frame(foe)
      time += BotPilot.DT
      if (target.alive && time > 20f && target.pos.dist(g.pos) > 12f) place(spotNear(target))
    }
    val done = !target.alive
    log.endPack(time, done)
    aftermath()
    return done
  }

  private fun frame(target: Enemy?) {
    pilot.step(target)
    clock += BotPilot.DT
    if (target != null) log.sample(BotPilot.DT)
    drain()
  }

  private fun drain() {
    while (true) if ((g.events.removeFirstOrNull() ?: break) is GameEvent.HeroDied) deaths++
    g.cues.clear()
  }

  private fun idle(seconds: Float, until: () -> Boolean = { false }) {
    var t = 0f
    while (t < seconds && !until()) { g.update(0.05f, Vec2.ZERO, false); drain(); t += 0.05f; clock += 0.05 }
  }

  /** Loot what fell and put the new gear to use; after a death, wait to wake. */
  private fun aftermath() {
    if (g.heroDead) { idle(5f) { !g.heroDead }; tidy(); return }
    val here = g.zone
    for (pass in 0..1) for (d in g.drops.toList()) {
      if (d !in g.drops || d.age > 200f || g.world.zoneAt(d.pos) != here || d.pos.dist(g.pos) > 30f) continue
      if (d.item != null && g.hero.bagFull) tidy()
      place(d.pos)
      if (d.item != null) g.interact() else idle(0.4f) { d !in g.drops }
      drain()
      if (g.heroDead) { idle(5f) { !g.heroDead }; break }
    }
    tidy()
  }

  /** Back to the fire on foot when hurt and out of flask: warmth, not a rest, so the region stays cleared. */
  private fun recover() {
    if (g.hp > g.stats.maxHp * 0.65f) return
    if (g.cursed(RiftModifier.NO_REGEN)) return // Session 83: waiting mends nothing there
    if (g.openMap != null) { idle(12f) { g.hp >= g.stats.maxHp * 0.9f }; return } // there is no fire in there: catch a breath
    place(g.world.campfire + Vec2(1.2f, 0.6f))
    idle(20f) { g.hp >= g.stats.maxHp }
  }

  private fun rest() {
    if (g.heroDead) idle(5f) { !g.heroDead }
    place(g.world.campfire + Vec2(1.2f, 0.6f))
    g.rest()
    idle(0.1f)
  }

  private fun place(at: Vec2) {
    g.placeHero(g.world.resolve(at, GameEngine.HERO_RADIUS))
    pilot.forget()
  }

  /** Open ground a few steps from [e], in its own area and in its sight. */
  private fun spotNear(e: Enemy): Vec2 {
    val w = g.world
    val zone = w.zoneAt(e.pos)
    val turn = random.nextFloat() * 2f * PI.toFloat()
    for (r in floatArrayOf(6f, 5f, 4f, 3f, 2f)) for (i in 0 until 12) {
      val p = e.pos + Vec2.fromAngle(turn + i * PI.toFloat() / 6f, r)
      if (!w.isSolidAt(p) && w.zoneAt(p) == zone && !w.inSanctuary(p) && w.resolve(p, GameEngine.HERO_RADIUS).dist(p) < 0.02f && w.lineOfSight(p, e.pos)) return p
    }
    return e.pos
  }

  // ---------------------------------------------------------------- the pack: passives, gear, forge

  private fun reward(item: Item?) {
    check(item != null) { "${preset.id} #$seed: a quest did not pay (Lv ${g.hero.level})" }
    tidy()
  }

  private fun count() {
    val s = g.hero.forgeShards
    val o = g.hero.orbs.total
    shards += (s - knownShards).coerceAtLeast(0); knownShards = s
    orbs += (o - knownOrbs).coerceAtLeast(0); knownOrbs = o
    for (i in g.hero.bag) if (knownItems.add(i.id)) {
      if (i.slot == Slot.CROWN_RUNE) runes++
      if (i.unique != null) uniques++
      if (i.set != null) sets++
    }
  }

  private fun tidy() {
    count()
    while (nextPassive < preset.path.size && g.allocate(preset.path[nextPassive])) nextPassive++
    check(g.hero.unspentPoints == 0 || nextPassive == preset.path.size) { "${preset.id}: ${preset.path[nextPassive]} can't be taken at Lv ${g.hero.level}" }
    wearBest()
    if (crafts) { craft(); wearBest() }
    outfit()
    for (s in PassiveTree.sockets) if (s.open(g.hero.passives)) {
      val worn = g.hero.runes[s.id]
      val rune = g.hero.bag.filter { it.slot == Slot.CROWN_RUNE }.maxByOrNull { it.amplify }
      if (rune != null && (worn == null || rune.amplify > worn.amplify)) g.socketRune(s.id, rune)
    }
    // Keep runes and what is still too high a level but better; the rest pays for the forge.
    for (i in g.hero.bag.toList()) {
      if (i.slot == Slot.CROWN_RUNE && g.hero.bag.count { it.slot == Slot.CROWN_RUNE } <= 6) continue
      if (i.slot in Slot.GEAR && i.requiredLevel > g.hero.level && g.hero.bag.size < 16 && preset.gain(g.hero, i) > 0.02f) continue
      if (keepForSet(i)) continue
      if (i.isMap || i.rarity <= Rarity.MAGIC && g.hero.gold < 400 * g.hero.level) g.sell(i) else g.salvage(i)
    }
    count()
    if (g.hero.level != tidyLevel) { tidyLevel = g.hero.level; temper() }
  }

  /** Wears the best of the bag, one at a time: each change moves what the next is worth. */
  private fun wearBest() {
    while (true) {
      val best = g.hero.bag.filter { it.slot in Slot.GEAR && g.hero.canEquip(it) }.map { it to preset.gain(g.hero, it) }.maxByOrNull { it.second } ?: break
      if (best.second < WORTH_WEARING || !g.equip(best.first)) break
    }
  }

  /** Session 82: whether [tidy] works the finds with orbs, and how many went. */
  private var crafts = false
  private var orbsUsed = 0
  /** For trying an orb in the head first: never the game's own dice. */
  private val fancy = Random(seed * 82L + preset.id.hashCode())

  /**
   * Session 82: the orbs found so far, used as a player would who knows the odds: on a find that is no better than what is worn, while at least [FAIR_ODDS] of its likely results would be (Transmutation, Regal, Chaos), and on
   * what is worn where the average result is a gain (Exalt, Moonstone). Alterations, Unmakings and Crown-Runes are left alone.
   */
  private fun craft() {
    val dice = LootGenerator(fancy).also { it.ceiling = g.hero.itemCeiling }
    fun use(item: Item, orb: CraftOrb): Item? = (g.craftOrb(item, orb) as? ForgeResult.Success)?.item?.also { orbsUsed++ }
    for (found in g.hero.bag.filter { it.slot in Slot.GEAR && it.rarity <= Rarity.RARE && g.hero.canEquip(it) }.sortedByDescending { it.itemLevel }) {
      var item = found
      while (preset.gain(g.hero, item) < WORTH_WEARING) {
        val orb = when (item.rarity) { Rarity.NORMAL -> CraftOrb.TRANSMUTATION; Rarity.MAGIC -> CraftOrb.REGAL; else -> CraftOrb.CHAOS }
        if (OrbCrafting.blocker(orb, item, g.hero) != null) break
        // A white base is judged by the Rare it can become.
        val regal = orb == CraftOrb.TRANSMUTATION && g.hero.orbs[CraftOrb.REGAL] > 0
        val good = (1..GUESSES).count {
          val made = OrbCrafting.apply(orb, item, dice).let { if (regal) OrbCrafting.apply(CraftOrb.REGAL, it, dice) else it }
          preset.gain(g.hero, made) >= WORTH_WEARING
        }
        if (good < GUESSES * FAIR_ODDS) break
        item = use(item, orb) ?: break
      }
      if (preset.gain(g.hero, item) >= WORTH_WEARING) g.equip(item)
    }
    for (slot in Slot.GEAR) for (orb in listOf(CraftOrb.EXALT, CraftOrb.MOONSTONE)) while (true) {
      val worn = g.hero.equipment[slot] ?: break
      if (OrbCrafting.blocker(orb, worn, g.hero) != null || (1..GUESSES).map { preset.gain(g.hero, OrbCrafting.apply(orb, worn, dice)) }.average() < WORTH_WEARING) break
      use(worn, orb) ?: break
    }
  }

  private fun own(set: ItemSet) = set.forClass == preset.heroClass

  /** Session 75: a piece of the class's own set waits in the bag for its fellows, until a better copy or the end of the set's levels. */
  private fun keepForSet(i: Item): Boolean {
    val set = i.set ?: return false
    if (!own(set) || g.hero.bag.size >= 18 || g.hero.level > set.maxItemLevel) return false
    return (g.hero.bag + g.hero.equipment.items.values).none { it.name == i.name && it.id != i.id && (it.itemLevel > i.itemLevel || it.itemLevel == i.itemLevel && it.id < i.id) }
  }

  /** Session 75: [tidy] weighs one piece at a time, which misses what a set gives together: puts on whichever pieces of the class's sets beat what they replace as a group. */
  private fun outfit() {
    for (set in ItemSet.entries.filter(::own)) {
      val spare = g.hero.bag.filter { it.set == set && g.hero.canEquip(it) }.groupBy { it.slot }.map { (_, same) -> same.maxBy { it.itemLevel } }
      if (spare.isEmpty()) continue
      val now = preset.total(g.hero)
      val best = (1 until (1 shl spare.size)).map { mask -> spare.filterIndexed { i, _ -> mask and (1 shl i) != 0 } }
        .maxBy { group -> preset.total(group.fold(g.hero) { h, i -> h.equip(i) ?: h }) }
      if (preset.total(best.fold(g.hero) { h, i -> h.equip(i) ?: h }) > now + 0.01f) best.forEach { g.equip(it) }
    }
  }

  /** Garrick's hammer: weapon first, a rank at a time, on what the hero wears. */
  private fun temper() {
    for (slot in listOf(Slot.MAIN_HAND, Slot.CHEST, Slot.HEAD, Slot.AMULET, Slot.RING, Slot.OFF_HAND, Slot.BOOTS)) while (true) {
      val item = g.hero.equipment[slot] ?: break
      if (Blacksmith.blocker(ForgeAction.TEMPER, item, g.hero) != null) break
      if (g.forge(item, ForgeAction.TEMPER) !is ForgeResult.Success) break
    }
    knownShards = g.hero.forgeShards
  }

  companion object {
    /** Fought only in their own timed fight. (Krag counts as a mini-boss to the engine.) */
    private val BOSSES = EnemyType.entries.filter { it.isBoss }.toSet() + EnemyType.KRAG + EnemyType.LAST_SMELTER + EnemyType.FALCON_MARSHAL
    private val TRACE = java.lang.Boolean.getBoolean("froddom.trace")
    const val MAX_ATTEMPTS = 6
    /** Session 75: the Rifts run at the end of Act III, and the Crest tiers tried after Aurelion. */
    val DETOUR = 1..Rifts.GATE_TIER
    val LADDER = listOf(5, 8, 11, 15)
    /** Session 82: tries at one tier of a climb before it is over. */
    const val CLIMB_TRIES = 3
    /** Session 83: the modifiers of a crafted Rare Crest or Star-Lens: the fewest, and commonest, a Thistle of Chaos gives. */
    const val RARE_MODS = RiftCrests.MIN_RARE_MODS

    /** Session 83: [RARE_MODS] modifiers as the bench rolls them, brutal ones and all: Chaos until it gives that many. (A lens rolls by the same rules.) */
    fun rareMods(random: Random): List<RiftModifier> {
      var crest = RiftCrests.of(RiftCrests.TIERS.first, RiftModifier.entries.take(RARE_MODS), 0L)
      do crest = RiftCrests.crafted(CraftOrb.CHAOS, crest, random) while (crest.crest!!.mods.size != RARE_MODS)
      return crest.crest!!.mods
    }
    /** Session 84: keeps a trial's dice and world apart from every campaign's. */
    private const val TRIAL_SEED = 10_007
    private const val WORTH_WEARING = 0.01f
    private const val GUESSES = 16
    private const val FAIR_ODDS = 0.25f
    const val CLEAR_SHARE = 0.85f
    const val FARM_SHARE = 0.5f
    const val FIGHT_LIMIT = 300f
    const val PACK_LIMIT = 60f
  }
}
