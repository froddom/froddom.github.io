package com.example.froddom.domain

/**
 * Session 8 multi-wing expeditions. Each Boss Lair's portal is bound by a seal: the matching Lair Seal
 * Key (or lever) is carried by that region's Wing Warden, a named mini-boss deep in the side wing,
 * so a hero has to explore the expedition rather than sprint to the boss. Enum names are persisted
 * (`keys=`). Heroes who beat a boss before Session 8 count as holding its key ([SealKey.held]).
 */
enum class SealKey(val displayName: String, val wardenName: String, val wingName: String, val icon: String) {
  ROOT_DEN("Rootbound Seal Key", "Old Thornhide", "the Bogwater Fen", "🗝"),
  OSSUARY("Ossuary Seal Key", "Sexton Graveknell", "the Drowned Cloister", "🗝"),
  WORKS("Brass Sluice Lever", "Overseer Cogsworth", "the Overseer's Vault", "⚙"),
  COURT("Hedge-Keep Seal", "Castellan Briarmaw", "the Hedge-Maze Keep", "🗝"),
  ;

  /** Does [hero] hold this key: claimed from its Warden, or (old saves) the boss already beaten? */
  fun held(hero: HeroState): Boolean = this in hero.sealKeys || when (this) {
    ROOT_DEN -> hero.quest.grimfangSlain || hero.quest.stage == QuestStage.COMPLETE
    OSSUARY -> hero.abbeyQuest.abbotSlain || hero.abbeyQuest.stage == QuestStage.COMPLETE
    WORKS -> hero.foundryQuest.bossSlain || hero.foundryQuest.stage == QuestStage.COMPLETE
    COURT -> hero.highroadQuest.bossSlain || hero.highroadQuest.stage == QuestStage.COMPLETE
  }

  companion object {
    fun decode(s: String?): Set<SealKey> = s.orEmpty().split(",").mapNotNull { id -> entries.firstOrNull { it.name == id } }.toSet()
    fun encode(keys: Set<SealKey>): String = entries.filter { it in keys }.joinToString(",") { it.name }
  }
}

/** Who hands out a side quest (and takes it back for the reward). */
enum class QuestGiver(val displayName: String) {
  ELDER("Elder Aldous"),
  QUARTERMASTER("Quartermaster Bramwell"),
  BLACKSMITH("Forge-Badger Garrick"),
}

/**
 * What a side quest counts. The engine decides which creatures drop a [TOKENS] quest's token.
 * Session 11: [CRAFT] counts successful Tempers and orb crafts at Garrick's forge.
 */
enum class SideObjective { TOKENS, KILLS, CHAMPIONS, NAMED_RARES, CRATES, CRAFT }

/** Where a side quest sends the hero; it is offered once that region is open. */
enum class QuestRegion(val displayName: String) {
  BRIAR("Briar Hollow"),
  ABBEY("Sunken Abbey Crypts"),
  FOUNDRY("The Coppermill Foundry"),
  HIGHROAD("King's Blighted Highroad"),
  ANYWHERE("Anywhere in Froddom"),
}

/**
 * Session 8's Quest Board: side quests from Elder Aldous, Quartermaster Bramwell and Forge-Badger
 * Garrick, alongside the four main quests. [target] is how many [objective] counts are needed; a
 * [SideObjective.TOKENS] quest's [tokenName] drops from its region's creatures while it runs.
 * Enum names are persisted (`side=`).
 */
enum class SideQuest(
  val title: String,
  val giver: QuestGiver,
  val region: QuestRegion,
  val objective: SideObjective,
  val target: Int,
  /** The objective line, with "%d" for the progress count. */
  val objectiveText: String,
  val pitch: String,
  val tokenName: String? = null,
  val rewardGold: Int = 0,
  val rewardShards: Int = 0,
  val rewardXp: Int = 0,
  val rewardOrbs: Int = 0,
  /** Session 11: handed over the moment the quest is accepted (a starter kit), not on turn-in. */
  val starterShards: Int = 0,
  val starterOrb: CraftOrb? = null,
  /**
   * Session 12: the creatures (`EnemyType` names) a [SideObjective.KILLS] quest counts, or a
   * [SideObjective.TOKENS] quest's token drops from. The engine maps them back to its creature table.
   */
  val creatures: List<String> = emptyList(),
) {
  /**
   * Session 11 onboarding: Garrick's first job, on offer from the moment a hero reaches Oakhaven Watch.
   * Accepting hands over a starter kit (Forge Shards and an Acorn of Transmutation); one Temper or orb
   * craft on any item completes it.
   */
  FIRST_STRIKE(
    "First Strike on the Anvil", QuestGiver.BLACKSMITH, QuestRegion.ANYWHERE, SideObjective.CRAFT, 1,
    "Temper an item or slam an orb into one at Garrick's forge (%d/1)",
    "New blood, eh? Every blade in the Hollow is only as good as the smith behind it. Take these shards and an " +
      "Acorn of Transmutation: slam the acorn into a plain white piece on the Orb Bench, or Temper something you wear " +
      "on the Anvil. Strike once and come back to me.",
    rewardGold = 60, rewardXp = 70, rewardOrbs = 1,
    starterShards = 8, starterOrb = CraftOrb.TRANSMUTATION,
  ),
  SCOUT_TAGS(
    "Lost Scout Tags", QuestGiver.QUARTERMASTER, QuestRegion.BRIAR, SideObjective.TOKENS, 5,
    "Recover Watch scout tags (%d/5)",
    "Five of my scouts went into the Hollow and only their mules came back. Their tin tags will be on whatever ate them. Bring the tags home.",
    tokenName = "Scout Tag", rewardGold = 90, rewardXp = 170, rewardOrbs = 1,
    creatures = listOf("BRIAR_RAT", "BRIAR_TOAD", "BRIAR_BOAR"),
  ),
  SUPPLY_CRATES(
    "Stolen Supply Crates", QuestGiver.QUARTERMASTER, QuestRegion.BRIAR, SideObjective.CRATES, 8,
    "Smash open stolen crates and barrels in Briar Hollow (%d/8)",
    "Thornrats dragged off a whole wagon of my stores and stacked it about the Hollow like trophies. Break 'em open; whatever spills out is yours.",
    rewardGold = 70, rewardXp = 115, rewardOrbs = 1,
  ),
  CHAMPION_BOUNTY(
    "Champion Bounties", QuestGiver.QUARTERMASTER, QuestRegion.ANYWHERE, SideObjective.CHAMPIONS, 3,
    "Slay champions: glowing Magic or Named Rare foes (%d/3)",
    "The Watch posts a bounty on anything that glows. Three champion pelts, any region, and the purse is yours.",
    rewardGold = 160, rewardXp = 260, rewardOrbs = 2,
  ),
  CURSED_CENSERS(
    "The Cursed Censers", QuestGiver.ELDER, QuestRegion.ABBEY, SideObjective.TOKENS, 4,
    "Take cursed censers from Candle-Wraiths (%d/4)",
    "The Candle-Wraiths swing censers that burn the Hollow King's incense. Snuff four of them and bring the brass to me before the smoke spreads.",
    tokenName = "Cursed Censer", rewardGold = 220, rewardShards = 12, rewardXp = 650, rewardOrbs = 1,
    creatures = listOf("CANDLE_WRAITH"),
  ),
  GARGOYLE_GRIT(
    "Gargoyle Grit", QuestGiver.BLACKSMITH, QuestRegion.ABBEY, SideObjective.KILLS, 4,
    "Shatter Stone Gargoyles in the Abbey (%d/4)",
    "Gargoyle grit makes the finest whetstone there is. Knock four of the ugly things to gravel for me.",
    rewardShards = 16, rewardXp = 585, rewardOrbs = 1,
    creatures = listOf("STONE_GARGOYLE"),
  ),
  NAMED_ONES(
    "The Named Ones", QuestGiver.ELDER, QuestRegion.ANYWHERE, SideObjective.NAMED_RARES, 2,
    "Slay Named Rare champions or Wing Wardens (%d/2)",
    "Some of the blighted have grown names, and names give them power. Put down two of the named ones, wherever they lurk.",
    rewardGold = 260, rewardXp = 910, rewardOrbs = 2,
  ),
  EMBER_CORES(
    "Ember Core Harvest", QuestGiver.BLACKSMITH, QuestRegion.FOUNDRY, SideObjective.TOKENS, 6,
    "Harvest ember cores from Cinder-Elementals (%d/6)",
    "A Cinder-Elemental's heart burns hotter than any coal I own. Six ember cores and my forge will run for a year.",
    tokenName = "Ember Core", rewardShards = 28, rewardXp = 1170, rewardOrbs = 2,
    creatures = listOf("CINDER_ELEMENTAL"),
  ),
  BRASS_SCRAP(
    "Brass for the Bellows", QuestGiver.BLACKSMITH, QuestRegion.FOUNDRY, SideObjective.KILLS, 5,
    "Scrap Brass Automatons in the Foundry (%d/5)",
    "Those brass brutes are walking ingots. Bring five down and I'll pay you in shards.",
    rewardShards = 24, rewardXp = 1040, rewardOrbs = 1,
    creatures = listOf("BRASS_AUTOMATON"),
  ),
  TOLL_LEDGERS(
    "The Toll-Gate Ledgers", QuestGiver.QUARTERMASTER, QuestRegion.HIGHROAD, SideObjective.TOKENS, 5,
    "Recover toll ledgers from Hedge-Knights (%d/5)",
    "The hedge-knights tax every cart on the King's road and write it all down. Fetch their ledgers and I'll make Vane's coffers pay us back.",
    tokenName = "Toll Ledger", rewardGold = 520, rewardXp = 2080, rewardOrbs = 2,
    creatures = listOf("HEDGE_KNIGHT"),
  ),
  ;

  fun progressText(progress: Int): String = objectiveText.replace("%d", minOf(progress, target).toString())

  /** Is the quest's region open to [hero]? (Briar and "anywhere" quests are on offer from the start.) */
  fun available(hero: HeroState): Boolean = when (region) {
    QuestRegion.BRIAR, QuestRegion.ANYWHERE -> true
    QuestRegion.ABBEY -> hero.cryptUnlocked
    QuestRegion.FOUNDRY -> hero.foundryUnlocked
    QuestRegion.HIGHROAD -> hero.highroadUnlocked
  }

  companion object {
    fun of(giver: QuestGiver): List<SideQuest> = entries.filter { it.giver == giver }
  }
}

/** Progress on one side quest. Counts only move while [QuestStage.ACTIVE]. */
data class SideQuestState(val stage: QuestStage = QuestStage.NOT_STARTED, val progress: Int = 0) {
  /** Session 12: [credit] is what the hero already did before accepting (from [QuestLedger.creditFor]). */
  fun accept(q: SideQuest, credit: Int = 0): SideQuestState =
    if (stage == QuestStage.NOT_STARTED) copy(stage = QuestStage.ACTIVE, progress = maxOf(progress, credit).coerceIn(0, q.target)).settle(q) else this
  fun advance(q: SideQuest, by: Int = 1): SideQuestState =
    if (stage == QuestStage.ACTIVE) copy(progress = (progress + by).coerceAtMost(q.target)).settle(q) else this
  fun turnIn(): SideQuestState = if (stage == QuestStage.READY_TO_TURN_IN) copy(stage = QuestStage.COMPLETE) else this
  private fun settle(q: SideQuest) = if (stage == QuestStage.ACTIVE && progress >= q.target) copy(stage = QuestStage.READY_TO_TURN_IN) else this
}

/** The side-quest log on a hero: pure rules over [HeroState.sideQuests]. */
object QuestBoard {
  fun state(hero: HeroState, q: SideQuest): SideQuestState = hero.sideQuests[q] ?: SideQuestState()

  fun accept(hero: HeroState, q: SideQuest): HeroState? {
    if (!q.available(hero) || state(hero, q).stage != QuestStage.NOT_STARTED) return null
    return hero.copy(
      sideQuests = hero.sideQuests + (q to state(hero, q).accept(q, hero.ledger.creditFor(q))),
      forgeShards = hero.forgeShards + q.starterShards,
      orbs = q.starterOrb?.let { hero.orbs.add(it) } ?: hero.orbs,
    )
  }

  /** Session 11: a Temper or orb craft just succeeded on [hero]; every running [SideObjective.CRAFT] quest moves on. */
  fun crafted(hero: HeroState): HeroState =
    advance(hero.copy(ledger = hero.ledger.onCraft())) { it.objective == SideObjective.CRAFT }

  /** Every active quest matching [which] moves on by [by]. */
  fun advance(hero: HeroState, by: Int = 1, which: (SideQuest) -> Boolean): HeroState {
    val moved = hero.sideQuests.filter { (q, st) -> st.stage == QuestStage.ACTIVE && which(q) }
    if (moved.isEmpty()) return hero
    return hero.copy(sideQuests = hero.sideQuests + moved.mapValues { (q, st) -> st.advance(q, by) })
  }

  /** Marks [q] complete and pays its gold and shards (XP and orbs are paid by the engine); null if not ready. */
  fun turnIn(hero: HeroState, q: SideQuest): HeroState? {
    val st = state(hero, q)
    if (st.stage != QuestStage.READY_TO_TURN_IN) return null
    return hero.copy(
      sideQuests = hero.sideQuests + (q to st.turnIn()),
      gold = hero.gold + q.rewardGold,
      forgeShards = hero.forgeShards + q.rewardShards,
    )
  }

  /** Quests a [giver] has for the hero right now: on offer, running or ready to hand in. */
  fun board(hero: HeroState, giver: QuestGiver): List<SideQuest> = SideQuest.of(giver).filter { it.available(hero) }

  /** Does [giver] have a side quest to offer or to take back (Garrick's Quests-tab "!")? See [QuestBadges] for the world badge. */
  fun needsAttention(hero: HeroState, giver: QuestGiver): Boolean = board(hero, giver).any {
    val st = state(hero, it).stage
    st == QuestStage.NOT_STARTED || st == QuestStage.READY_TO_TURN_IN
  }

  /** The `side=` save value: "SCOUT_TAGS:ACTIVE:3,CHAMPION_BOUNTY:COMPLETE:3". */
  fun encode(m: Map<SideQuest, SideQuestState>): String =
    SideQuest.entries.mapNotNull { q -> m[q]?.takeIf { it.stage != QuestStage.NOT_STARTED }?.let { "${q.name}:${it.stage.name}:${it.progress}" } }.joinToString(",")

  fun decode(s: String?): Map<SideQuest, SideQuestState> = s.orEmpty().split(",").mapNotNull { part ->
    val p = part.split(":")
    if (p.size != 3) return@mapNotNull null
    val q = SideQuest.entries.firstOrNull { it.name == p[0] } ?: return@mapNotNull null
    val stage = QuestStage.entries.firstOrNull { it.name == p[1] } ?: return@mapNotNull null
    val progress = p[2].toIntOrNull()?.coerceIn(0, q.target) ?: return@mapNotNull null
    q to SideQuestState(stage, progress)
  }.toMap()
}
