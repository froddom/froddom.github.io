package com.example.froddom.domain

/**
 * Session 12: the hero's lifetime tallies, counted from character creation whether or not a quest is
 * running. Accepting a main or side quest seeds its progress from them ([creditFor] and the
 * `QuestBoard.accept` / main-quest accept paths), so a hero who clears a region before talking to its
 * quest-giver is never soft-locked now that cleared regions stay cleared (Session 10).
 *
 * Creatures are keyed by their `EnemyType` name (the domain layer can't see the engine), quest tokens
 * by their [SideQuest]. Saved as `tally=` (see [encode]); old saves without it start from zero.
 */
data class QuestLedger(
  /** Non-boss, non-summon kills per region (Wing Wardens included, like the main quests count them). */
  val regionKills: Map<HuntRegion, Int> = emptyMap(),
  val bossKills: Map<HuntRegion, Int> = emptyMap(),
  /** Kills per creature type name (`EnemyType.name`), for the side quests that want one kind. */
  val creatureKills: Map<String, Int> = emptyMap(),
  val championKills: Int = 0,
  val namedRareKills: Int = 0,
  /** Crates and barrels smashed per region. */
  val crates: Map<HuntRegion, Int> = emptyMap(),
  /** Successful Tempers and orb crafts at Garrick's forge. */
  val crafts: Int = 0,
  /** Quest tokens picked up per token quest. */
  val tokens: Map<SideQuest, Int> = emptyMap(),
  /** Session 35: kills inside Shattered Crown Rifts, by creature. They count for the Bestiary and for nothing else. */
  val riftKills: Map<String, Int> = emptyMap(),
) {
  fun kills(region: HuntRegion): Int = regionKills[region] ?: 0
  fun bossSlain(region: HuntRegion): Boolean = (bossKills[region] ?: 0) > 0
  fun kills(creature: String): Int = creatureKills[creature] ?: 0
  /** Every [creature] ever slain, in the wilds or in a Rift (the Bestiary's count). */
  fun allKills(creature: String): Int = kills(creature) + (riftKills[creature] ?: 0)
  fun onRiftKill(creature: String): QuestLedger = copy(riftKills = riftKills.bump(creature))
  fun tokens(q: SideQuest): Int = tokens[q] ?: 0
  fun crates(region: HuntRegion): Int = crates[region] ?: 0

  /** One kill. [region] is null for creatures outside the four regions; summons are never recorded. */
  fun onKill(region: HuntRegion?, creature: String, boss: Boolean, champion: Boolean, namedRare: Boolean): QuestLedger {
    var next = copy(
      creatureKills = creatureKills.bump(creature),
      championKills = championKills + if (champion) 1 else 0,
      namedRareKills = namedRareKills + if (namedRare) 1 else 0,
    )
    if (region != null) {
      next = if (boss) next.copy(bossKills = bossKills.bump(region)) else next.copy(regionKills = regionKills.bump(region))
    }
    return next
  }

  fun onCrate(region: HuntRegion?): QuestLedger = if (region == null) this else copy(crates = crates.bump(region))
  fun onCraft(): QuestLedger = copy(crafts = crafts + 1)
  fun onToken(q: SideQuest): QuestLedger = copy(tokens = tokens.bump(q))

  /** How much of [q]'s objective the hero has already done (uncapped; the quest caps it at its target). */
  fun creditFor(q: SideQuest): Int = when (q.objective) {
    SideObjective.TOKENS -> tokens(q)
    SideObjective.KILLS -> q.creatures.sumOf { kills(it) }
    SideObjective.CHAMPIONS -> championKills
    SideObjective.NAMED_RARES -> namedRareKills
    SideObjective.CRATES -> q.region.hunt?.let { crates(it) } ?: HuntRegion.entries.sumOf { crates(it) }
    SideObjective.CRAFT -> crafts
  }

  /**
   * The `tally=` save value: comma-separated `kind:key:count` entries, e.g.
   * `R:BRIAR_HOLLOW:12,B:BRIAR_HOLLOW:1,C:STONE_GARGOYLE:4,X:BRIAR_HOLLOW:6,T:SCOUT_TAGS:2,champ::3,named::1,craft::2`.
   */
  fun encode(): String = buildList {
    regionKills.forEach { (r, n) -> add("R:${r.name}:$n") }
    bossKills.forEach { (r, n) -> add("B:${r.name}:$n") }
    creatureKills.entries.sortedBy { it.key }.forEach { (c, n) -> add("C:$c:$n") }
    riftKills.entries.sortedBy { it.key }.forEach { (c, n) -> add("F:$c:$n") }
    crates.forEach { (r, n) -> add("X:${r.name}:$n") }
    tokens.forEach { (q, n) -> add("T:${q.name}:$n") }
    if (championKills > 0) add("champ::$championKills")
    if (namedRareKills > 0) add("named::$namedRareKills")
    if (crafts > 0) add("craft::$crafts")
  }.joinToString(",")

  companion object {
    /** Missing, unknown or corrupt entries are skipped, so an old or damaged save starts from zero tallies. */
    fun decode(s: String?): QuestLedger {
      var l = QuestLedger()
      for (part in s.orEmpty().split(",")) {
        val p = part.split(":")
        if (p.size != 3) continue
        val n = p[2].toIntOrNull()?.takeIf { it >= 0 } ?: continue
        val region = HuntRegion.entries.firstOrNull { it.name == p[1] }
        l = when (p[0]) {
          "R" -> region?.let { l.copy(regionKills = l.regionKills + (it to n)) } ?: l
          "B" -> region?.let { l.copy(bossKills = l.bossKills + (it to n)) } ?: l
          "X" -> region?.let { l.copy(crates = l.crates + (it to n)) } ?: l
          "C" -> if (p[1].isNotEmpty()) l.copy(creatureKills = l.creatureKills + (p[1] to n)) else l
          "F" -> if (p[1].isNotEmpty()) l.copy(riftKills = l.riftKills + (p[1] to n)) else l
          "T" -> SideQuest.entries.firstOrNull { it.name == p[1] }?.let { l.copy(tokens = l.tokens + (it to n)) } ?: l
          "champ" -> l.copy(championKills = n)
          "named" -> l.copy(namedRareKills = n)
          "craft" -> l.copy(crafts = n)
          else -> l
        }
      }
      return l
    }

    private fun <K> Map<K, Int>.bump(k: K): Map<K, Int> = this + (k to (this[k] ?: 0) + 1)
  }
}

/** The Blighted-Hunt region a side quest sends the hero to; null for "anywhere". */
val QuestRegion.hunt: HuntRegion?
  get() = when (this) {
    QuestRegion.BRIAR -> HuntRegion.BRIAR_HOLLOW
    QuestRegion.ABBEY -> HuntRegion.SUNKEN_ABBEY
    QuestRegion.FOUNDRY -> HuntRegion.COPPERMILL
    QuestRegion.HIGHROAD -> HuntRegion.HIGHROAD
    QuestRegion.ANYWHERE -> null
  }

/** Session 12: the gold quest badge over a town NPC. [TURN_IN] ("?") wins over [AVAILABLE] ("!"). */
enum class QuestBadge(val glyph: String) { AVAILABLE("!"), TURN_IN("?") }

/**
 * Which badge each quest-giver shows: "?" while any of their main or side quests (or a finished Blighted
 * Hunt, for the Elder) waits to be handed in, else "!" while one is on offer, else none.
 */
object QuestBadges {
  fun of(hero: HeroState, giver: QuestGiver): QuestBadge? {
    val stages = QuestBoard.board(hero, giver).map { QuestBoard.state(hero, it).stage } + mainStages(hero, giver)
    return when {
      stages.any { it == QuestStage.READY_TO_TURN_IN } -> QuestBadge.TURN_IN
      stages.any { it == QuestStage.NOT_STARTED } -> QuestBadge.AVAILABLE
      else -> null
    }
  }

  /**
   * The Elder's main-quest chain (only the next quest on offer counts as NOT_STARTED) plus his Blighted
   * Hunts, mapped onto quest stages. The other givers have only side quests.
   */
  private fun mainStages(hero: HeroState, giver: QuestGiver): List<QuestStage> {
    // Session 20: the reforged Sun-Seed Crown is a quest turn-in at Garrick once Act IV is handed in.
    if (giver == QuestGiver.BLACKSMITH) return if (Chronicle.canReforge(hero)) listOf(QuestStage.READY_TO_TURN_IN) else emptyList()
    if (giver != QuestGiver.ELDER) return emptyList()
    val out = mutableListOf(hero.quest.stage)
    // Session 13: the Causeway bridge counts while it is the next step (or once taken).
    val cw = hero.causewayQuest.stage
    if (hero.causewayOffered && (cw != QuestStage.NOT_STARTED || hero.abbeyQuest.stage == QuestStage.NOT_STARTED)) out += cw
    if (hero.quest.stage == QuestStage.COMPLETE) out += hero.abbeyQuest.stage
    for (q in RegionQuest.entries) if (hero.regionQuestOffered(q)) out += hero.regionQuest(q).stage
    // Session 49: his two-step talk after the Crown is reforged (the Rifts, then the way to Act II).
    if (ElderStep.next(hero) != null) out += QuestStage.NOT_STARTED
    // Session 13: the Shattered Crown Rifts replace new hunts, so only an old save's running hunt still counts.
    hero.story.hunt?.let { out += if (it.complete) QuestStage.READY_TO_TURN_IN else QuestStage.ACTIVE }
    return out
  }
}

/** The region whose tallies a main quest reads. */
val RegionQuest.hunt: HuntRegion
  get() = when (this) {
    RegionQuest.FOUNDRY -> HuntRegion.COPPERMILL
    RegionQuest.HIGHROAD -> HuntRegion.HIGHROAD
  }

/** Session 12 main-quest acceptance: each quest starts from the hero's [QuestLedger] tallies for its region. */
fun HeroState.acceptBriarQuest(): HeroState = copy(
  quest = quest.accept(ledger.kills(HuntRegion.BRIAR_HOLLOW), ledger.bossSlain(HuntRegion.BRIAR_HOLLOW)),
)

/** Session 13: the Causeway's kills and Gatekeeper, counted by creature, seed the bridge quest. */
fun HeroState.acceptCausewayQuest(): HeroState = copy(
  causewayQuest = causewayQuest.accept(
    CausewayQuestState.CREATURES.sumOf { ledger.kills(it) }, ledger.kills(CausewayQuestState.GATEKEEPER) > 0,
  ),
)

fun HeroState.acceptAbbeyQuest(): HeroState = copy(
  abbeyQuest = abbeyQuest.accept(ledger.kills(HuntRegion.SUNKEN_ABBEY), ledger.bossSlain(HuntRegion.SUNKEN_ABBEY)),
)

fun HeroState.acceptRegionQuest(q: RegionQuest): HeroState =
  withRegionQuest(q, regionQuest(q).accept(q, ledger.kills(q.hunt), ledger.bossSlain(q.hunt)))
