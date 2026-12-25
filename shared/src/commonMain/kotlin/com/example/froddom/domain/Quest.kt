package com.example.froddom.domain

enum class QuestStage { NOT_STARTED, ACTIVE, READY_TO_TURN_IN, COMPLETE }

/**
 * "Clear the Briar Hollow" from Elder Badger Aldous: defeat [REQUIRED_KILLS] Briar creatures and
 * slay Grimfang the Blighted Stoat, then return to the Elder. Kills only count while ACTIVE.
 */
data class QuestState(
  val stage: QuestStage = QuestStage.NOT_STARTED,
  val briarKills: Int = 0,
  val grimfangSlain: Boolean = false,
) {
  val objectivesMet: Boolean get() = briarKills >= REQUIRED_KILLS && grimfangSlain

  /** Session 12: [kills] / [bossSlain] are the hero's work before accepting ([QuestLedger]); they count at once. */
  fun accept(kills: Int = 0, bossSlain: Boolean = false): QuestState = if (stage == QuestStage.NOT_STARTED) {
    copy(stage = QuestStage.ACTIVE, briarKills = maxOf(briarKills, kills).coerceIn(0, REQUIRED_KILLS), grimfangSlain = grimfangSlain || bossSlain).settle()
  } else this

  fun onBriarKill(): QuestState =
    if (stage == QuestStage.ACTIVE) copy(briarKills = (briarKills + 1).coerceAtMost(REQUIRED_KILLS)).settle() else this

  fun onGrimfangSlain(): QuestState = if (stage == QuestStage.ACTIVE) copy(grimfangSlain = true).settle() else this

  fun turnIn(): QuestState = if (stage == QuestStage.READY_TO_TURN_IN) copy(stage = QuestStage.COMPLETE) else this

  private fun settle(): QuestState = if (stage == QuestStage.ACTIVE && objectivesMet) copy(stage = QuestStage.READY_TO_TURN_IN) else this

  /** Elder Aldous's lines for this stage, addressing the hero by name. */
  fun elderDialogue(heroName: String): String = when (stage) {
    QuestStage.NOT_STARTED ->
      "Ah, $heroName! Thank the old oaks you've come. The Briar Hollow beyond our gate has turned " +
        "rotten: thorn-rats, spitting toads and bristle boars, all stirred up by Grimfang the Blighted " +
        "Stoat. Clear out $REQUIRED_KILLS of the Briar creatures and slay Grimfang, and Oakhaven will be in your debt."
    QuestStage.ACTIVE ->
      "Keep at it, $heroName. $briarKills of $REQUIRED_KILLS Briar creatures down" +
        (if (grimfangSlain) ", and Grimfang is no more!" else ". Grimfang has dug his Root-Den under the thorn ring at the far east of the Hollow: step through the portal there.")
    QuestStage.READY_TO_TURN_IN ->
      "You've done it, $heroName! And what's this you took from the stoat? The First Waystone Key, and orders sealed " +
        "in violet wax... signed by High Inquisitor Vane. Gods of the oak. The Sun-Seed Crown didn't fail: he broke it. Take this, with my thanks."
    QuestStage.COMPLETE ->
      "Oakhaven sings of $heroName now. Rest by the fire whenever the woods grow dark again."
  }

  companion object {
    const val REQUIRED_KILLS = 10
    const val TITLE = "Clear the Briar Hollow"
    const val REWARD_GOLD = 150
    val REWARD_XP = Progression.turnInXp(5)
  }
}

/**
 * Quest #2, "Cleanse the Sunken Abbey": offered by Elder Aldous once the Briar Hollow is clear.
 * Defeat [REQUIRED_KILLS] crypt creatures and Abbot Hollowbone, then report back for gold, Forge
 * Shards and a guaranteed Relic. Kills only count while ACTIVE.
 */
data class AbbeyQuestState(
  val stage: QuestStage = QuestStage.NOT_STARTED,
  val cryptKills: Int = 0,
  val abbotSlain: Boolean = false,
) {
  val objectivesMet: Boolean get() = cryptKills >= REQUIRED_KILLS && abbotSlain

  fun accept(kills: Int = 0, bossSlain: Boolean = false): AbbeyQuestState = if (stage == QuestStage.NOT_STARTED) {
    copy(stage = QuestStage.ACTIVE, cryptKills = maxOf(cryptKills, kills).coerceIn(0, REQUIRED_KILLS), abbotSlain = abbotSlain || bossSlain).settle()
  } else this

  fun onCryptKill(): AbbeyQuestState =
    if (stage == QuestStage.ACTIVE) copy(cryptKills = (cryptKills + 1).coerceAtMost(REQUIRED_KILLS)).settle() else this

  fun onAbbotSlain(): AbbeyQuestState = if (stage == QuestStage.ACTIVE) copy(abbotSlain = true).settle() else this

  fun turnIn(): AbbeyQuestState = if (stage == QuestStage.READY_TO_TURN_IN) copy(stage = QuestStage.COMPLETE) else this

  private fun settle(): AbbeyQuestState =
    if (stage == QuestStage.ACTIVE && objectivesMet) copy(stage = QuestStage.READY_TO_TURN_IN) else this

  fun elderDialogue(heroName: String): String = when (stage) {
    QuestStage.NOT_STARTED ->
      "Vane's orders speak of three Cursed Shards of the Sun-Seed Crown, hidden where the Hollow King's servants keep watch. " +
        "The first lies in the Sunken Abbey, north-east past the Watch road; your Waystone Key breaks its thorn-seal. The Abbey has woken: rat-knights in rusted mail, wraiths of candle-smoke, and stone gargoyles " +
        "that should never move. Their master is Abbot Hollowbone. Put down $REQUIRED_KILLS of his crypt-kin " +
        "and the Abbot himself. Mind you, it's no place for anyone under level 8."
    QuestStage.ACTIVE ->
      "$cryptKills of $REQUIRED_KILLS crypt creatures destroyed" +
        (if (abbotSlain) ", and the Abbot's bones are dust. Well done!" else ". Hollowbone waits in the Ossuary Sanctum, through the portal in the deepest hall east of the pillared nave. Watch the ground: his bone-nova and shadow-slam glow before they strike.")
    QuestStage.READY_TO_TURN_IN ->
      "The bells of the Sunken Abbey have fallen silent, and you carry the First Crown Shard. Keep it close, $heroName. Here: gold, shards for Garrick's forge, and a Relic from our oldest vault."
    QuestStage.COMPLETE ->
      "Two shadows lifted from Froddom, $heroName. The Watch will remember."
  }

  companion object {
    const val REQUIRED_KILLS = 12
    const val TITLE = "Cleanse the Sunken Abbey"
    const val REWARD_GOLD = 300
    const val REWARD_SHARDS = 30
    val REWARD_XP = Progression.turnInXp(10)
    /** Session 12: was 15; iLvl 10 is Req Lv 9, wearable right after the Abbot (Lv 13) falls. */
    const val REWARD_ITEM_LEVEL = 10
  }
}

/**
 * Session 13 bridge quest, "Breach the Causeway": offered by Elder Aldous once the Briar Hollow quest is turned
 * in. The Abbey Causeway (Lv 5–6) is reached through Oakhaven's waystone with the First Waystone Key: slay
 * [REQUIRED_KILLS] of its creatures and Gatekeeper Vesper at the Abbey postern, for gold, XP and a Rare upgrade
 * that carry a Lv 5 hero into the Sunken Abbey (Lv 7). Saved as `causeway=`.
 */
data class CausewayQuestState(
  val stage: QuestStage = QuestStage.NOT_STARTED,
  val kills: Int = 0,
  val gatekeeperSlain: Boolean = false,
) {
  val objectivesMet: Boolean get() = kills >= REQUIRED_KILLS && gatekeeperSlain

  fun accept(kills: Int = 0, bossSlain: Boolean = false): CausewayQuestState = if (stage == QuestStage.NOT_STARTED) {
    copy(stage = QuestStage.ACTIVE, kills = maxOf(this.kills, kills).coerceIn(0, REQUIRED_KILLS), gatekeeperSlain = gatekeeperSlain || bossSlain).settle()
  } else this

  fun onKill(): CausewayQuestState =
    if (stage == QuestStage.ACTIVE) copy(kills = (kills + 1).coerceAtMost(REQUIRED_KILLS)).settle() else this

  fun onGatekeeperSlain(): CausewayQuestState = if (stage == QuestStage.ACTIVE) copy(gatekeeperSlain = true).settle() else this

  fun turnIn(): CausewayQuestState = if (stage == QuestStage.READY_TO_TURN_IN) copy(stage = QuestStage.COMPLETE) else this

  private fun settle(): CausewayQuestState =
    if (stage == QuestStage.ACTIVE && objectivesMet) copy(stage = QuestStage.READY_TO_TURN_IN) else this

  fun encode(): String = "${stage.name},$kills,$gatekeeperSlain"

  fun elderDialogue(heroName: String): String = when (stage) {
    QuestStage.NOT_STARTED ->
      "That Waystone Key you took from Grimfang, $heroName: it hums toward the old Abbey Causeway, the pilgrims' road across " +
        "the fen to the Abbey's postern gate. Our waystone can carry you there now. The ruins have filled with fen-lurkers, " +
        "bog-spitters and tuskers, and Gatekeeper Vesper holds the postern for Vane. Put down $REQUIRED_KILLS of the fen-kin and the " +
        "Gatekeeper. You'll come back a level stronger, and better armed for the crypts (Lv ${ActPacing.CAUSEWAY.first}–${ActPacing.CAUSEWAY.last})."
    QuestStage.ACTIVE ->
      "$kills of $REQUIRED_KILLS Causeway creatures down" +
        (if (gatekeeperSlain) ", and Vesper's lantern is out. Finish the count." else ". Gatekeeper Vesper waits at the postern, at the Causeway's far east end.")
    QuestStage.READY_TO_TURN_IN ->
      "The postern stands open, $heroName, and the road to the Sunken Abbey with it. Take this, and go carefully: the crypts are worse."
    QuestStage.COMPLETE -> "The Causeway is ours. The pilgrims' lanterns burn again."
  }

  companion object {
    const val REQUIRED_KILLS = 10
    const val TITLE = "Breach the Causeway"
    const val REWARD_GOLD = 120
    val REWARD_XP = Progression.turnInXp(6)
    /** A Rare at iLvl 7: the gear step between Act I and the Abbey. */
    const val REWARD_ITEM_LEVEL = 7
    /** The Causeway's creatures (by `EnemyType` name), for retroactive credit from the [QuestLedger]. */
    val CREATURES = listOf("FEN_LURKER", "BOG_SPITTER", "RUIN_TUSKER", "INQUISITION_SENTRY")
    const val GATEKEEPER = "GATEKEEPER_VESPER"

    fun decode(s: String?): CausewayQuestState = s?.split(",")?.let {
      runCatching { CausewayQuestState(QuestStage.valueOf(it[0]), it[1].toInt().coerceAtLeast(0), it[2].toBoolean()) }.getOrNull()
    } ?: CausewayQuestState()
  }
}

/**
 * Session 4's two high-level regional quests from Elder Aldous, chained after the Abbey: each asks for
 * [requiredKills] creatures of its region and its Boss Lair's master. [minLevel] is the level the Elder
 * recommends. Enum names are not persisted (each quest has its own save key). Session 12 lowered the Relic
 * rewards' [rewardItemLevel] (20 / 25 → 14 / 18, Req Lv 13 / 17) to sit inside each Act's level band.
 */
enum class RegionQuest(
  val title: String,
  val regionName: String,
  val areaLevels: IntRange,
  val requiredKills: Int,
  val creatureNoun: String,
  val bossName: String,
  val rewardGold: Int,
  val rewardShards: Int,
  val rewardXp: Int,
  val rewardItemLevel: Int,
) {
  FOUNDRY(
    "Stoke Out the Coppermill", "The Coppermill Foundry", ActPacing.ACT_III, 14, "foundry constructs", "Foreman Ironwhisker",
    rewardGold = 550, rewardShards = 45, rewardXp = Progression.turnInXp(14), rewardItemLevel = 14,
  ),
  HIGHROAD(
    "Reclaim the King's Highroad", "King's Blighted Highroad", ActPacing.ACT_IV, 16, "highroad horrors", "High Inquisitor Vane",
    rewardGold = 900, rewardShards = 70, rewardXp = Progression.turnInXp(19), rewardItemLevel = 18,
  ),
  ;

  fun dialogue(state: RegionQuestState, heroName: String): String = when (state.stage) {
    QuestStage.NOT_STARTED -> when (this) {
      FOUNDRY ->
        "The Abbey's bells are quiet, $heroName, but listen: hammering, under the hall where the Abbot fell. " +
          "The old Coppermill Foundry has fired its furnaces again. Clockwork rat-sappers, living cinders and " +
          "brass automatons, all driven by Foreman Ironwhisker. Break $requiredKills of his $creatureNoun and the " +
          "Foreman himself, wreck the war-engines he builds for Vane, and take the Second Crown Shard that feeds his furnace. The sluice-gate is in the Abbot's hall. It's no place for anyone under level ${areaLevels.first}."
      HIGHROAD ->
        "Past the Foundry's far gallery runs the King's Highroad, the old royal causeway, and it has turned. " +
          "Blighted hedge-knights hold the toll-gates, owl-magi curse the milestones, and dread badgers dig " +
          "under the road. High Inquisitor Vane rules them from his Court, and he holds the Final Crown Shard. Put down $requiredKills $creatureNoun and Vane. " +
          "Only heroes of level ${areaLevels.first} and up should try."
    }
    QuestStage.ACTIVE ->
      "${state.kills} of $requiredKills $creatureNoun destroyed" +
        (if (state.bossSlain) ", and $bossName is beaten! Come back when the count is done." else ". $bossName waits behind the Boss Lair portal at the far end of $regionName.")
    QuestStage.READY_TO_TURN_IN ->
      "$regionName is ours again, $heroName, and the ${if (this == FOUNDRY) "Second" else "Final"} Crown Shard with it. " +
        "Gold, shards for Garrick, and a Relic fit for a legend: take them."
    QuestStage.COMPLETE -> when (this) {
      FOUNDRY -> "The Coppermill is cold and quiet. Froddom owes you, $heroName."
      HIGHROAD -> "The King's Highroad is open again, $heroName. Every road in Froddom will carry your name."
    }
  }
}

/** Progress on a [RegionQuest]: same shape as the Abbey quest. Kills only count while ACTIVE. */
data class RegionQuestState(
  val stage: QuestStage = QuestStage.NOT_STARTED,
  val kills: Int = 0,
  val bossSlain: Boolean = false,
) {
  fun objectivesMet(q: RegionQuest): Boolean = kills >= q.requiredKills && bossSlain

  fun accept(q: RegionQuest, kills: Int = 0, bossSlain: Boolean = false): RegionQuestState = if (stage == QuestStage.NOT_STARTED) {
    copy(stage = QuestStage.ACTIVE, kills = maxOf(this.kills, kills).coerceIn(0, q.requiredKills), bossSlain = this.bossSlain || bossSlain).settle(q)
  } else this

  fun onKill(q: RegionQuest): RegionQuestState =
    if (stage == QuestStage.ACTIVE) copy(kills = (kills + 1).coerceAtMost(q.requiredKills)).settle(q) else this

  fun onBossSlain(q: RegionQuest): RegionQuestState = if (stage == QuestStage.ACTIVE) copy(bossSlain = true).settle(q) else this

  fun turnIn(): RegionQuestState = if (stage == QuestStage.READY_TO_TURN_IN) copy(stage = QuestStage.COMPLETE) else this

  private fun settle(q: RegionQuest): RegionQuestState =
    if (stage == QuestStage.ACTIVE && objectivesMet(q)) copy(stage = QuestStage.READY_TO_TURN_IN) else this

  fun encode(): String = "${stage.name},$kills,$bossSlain"

  companion object {
    fun decode(s: String?): RegionQuestState = s?.split(",")?.let {
      runCatching { RegionQuestState(QuestStage.valueOf(it[0]), it[1].toInt().coerceAtLeast(0), it[2].toBoolean()) }.getOrNull()
    } ?: RegionQuestState()
  }
}

/** What Elder Aldous says: the earliest quest in the chain that isn't turned in yet. */
fun elderDialogue(hero: HeroState): String {
  val name = hero.profile.name
  return when {
    hero.quest.stage != QuestStage.COMPLETE -> hero.quest.elderDialogue(name)
    // Session 13: the Causeway bridge comes first, unless the hero already went on into the Abbey.
    hero.causewayOffered && hero.causewayQuest.stage != QuestStage.COMPLETE &&
      (hero.abbeyQuest.stage == QuestStage.NOT_STARTED || hero.causewayQuest.stage == QuestStage.READY_TO_TURN_IN) ->
      hero.causewayQuest.elderDialogue(name)
    hero.abbeyQuest.stage != QuestStage.COMPLETE -> hero.abbeyQuest.elderDialogue(name)
    hero.foundryQuest.stage != QuestStage.COMPLETE -> RegionQuest.FOUNDRY.dialogue(hero.foundryQuest, name)
    hero.highroadQuest.stage != QuestStage.COMPLETE -> RegionQuest.HIGHROAD.dialogue(hero.highroadQuest, name)
    else -> ElderStep.next(hero)?.let { ElderStep.dialogue(it, name) } ?: Chronicle.epilogueDialogue(hero)
  }
}

/**
 * The Healing Flask: 3 charges, or 4 with Session 38's "+1 Max Flask Charge" Uniques, so whatever fills it takes the hero's
 * [HeroState.maxFlask]. Kills refill it ([KILLS_PER_CHARGE] kills per charge).
 */
data class Flask(val charges: Int = MAX_CHARGES, val killProgress: Int = 0) {
  fun isFull(max: Int = MAX_CHARGES): Boolean = charges >= max

  fun drink(): Flask? = if (charges > 0) copy(charges = charges - 1) else null

  fun onKill(boss: Boolean = false, max: Int = MAX_CHARGES): Flask {
    if (isFull(max)) return copy(killProgress = 0)
    if (boss) return refill(max)
    val progress = killProgress + 1
    return if (progress >= KILLS_PER_CHARGE) Flask(charges + 1, 0) else copy(killProgress = progress)
  }

  fun refill(max: Int = MAX_CHARGES): Flask = Flask(max, 0)

  companion object {
    const val MAX_CHARGES = 3
    const val KILLS_PER_CHARGE = 3
    /** Fraction of max HP restored per sip. */
    const val HEAL_FRACTION = 0.45f
  }
}
