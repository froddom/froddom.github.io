package com.example.froddom.domain

import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Session 7's overarching story, "The Crown of the Hollow King". High Inquisitor Vane shattered the
 * Sun-Seed Crown, Froddom's ancient ward, into three Cursed Shards to wake the Hollow King beneath the
 * realm. Each of the four quest regions is one Act; the shards come from the last three bosses, and
 * Garrick reforges the Crown once all three are home, which opens the repeatable Blighted Hunts.
 *
 * Session 30: the four regions together are the campaign's one Act, "Act I: The Oakhaven March" ([MARCH]), and each [StoryAct] is
 * one of its Quests I–IV; the endgame's Shattered Crown Rifts follow it. (The enum keeps its name: saves persist it.)
 *
 * Story progress is mostly derived from the quest states (so pre-Session 7 saves slot straight in);
 * only the Act intros already shown, the reforged Crown and the Blighted Hunts are stored, as
 * [StoryState] (save keys `story=` / `hunt=`).
 */
enum class StoryAct(
  val numeral: String,
  val title: String,
  val regionName: String,
  val bossName: String,
  /** The atmospheric line under the Act Intro Banner. */
  val intro: String,
) {
  I(
    "Quest I", "Shadows in the Briar", "Briar Hollow", "Grimfang the Blighted Stoat",
    "The thorns have teeth again. Something carried rot into the Hollow, and it wore a Watch-seal.",
  ),
  II(
    "Quest II", "Whispers Beneath the Nave", "Sunken Abbey Crypts", "Abbot Hollowbone",
    "Under the drowned nave the candles burn backwards, and the dead keep vigil over a stolen shard.",
  ),
  III(
    "Quest III", "Smoke Over the Coppermill", "The Coppermill Foundry", "Foreman Ironwhisker",
    "The furnaces never sleep now. Vane's war-engines march out of the smoke, one gear at a time.",
  ),
  IV(
    "Quest IV", "March on the Blighted Highroad", "King's Blighted Highroad", "High Inquisitor Vane",
    "The King's own road runs black to the Inquisitor's Court. At its end waits the last shard, and Vane.",
  ),
  ;

  /** "Quest II — Whispers Beneath the Nave". */
  val heading: String get() = "$numeral — $title"
  /** "Act I: The Oakhaven March · Quest II — Whispers Beneath the Nave". */
  val fullHeading: String get() = "$MARCH · $heading"

  /** The intro banner's title and line: the first quest opens the Act itself. */
  val bannerTitle: String get() = if (this == I) MARCH else heading
  val bannerLine: String get() = if (this == I) "$heading. $intro" else intro

  companion object {
    const val MARCH = "Act I: The Oakhaven March"
    const val QUESTS = "Quests I–IV"
    const val ENDGAME = "Shattered Crown Rifts"
  }
}

/** The three Cursed Shards of the Sun-Seed Crown, one per boss from Act II on. */
enum class CrownShard(val displayName: String, val act: StoryAct, val keeper: String) {
  FIRST("First Crown Shard", StoryAct.II, "Abbot Hollowbone"),
  SECOND("Second Crown Shard", StoryAct.III, "Foreman Ironwhisker"),
  FINAL("Final Crown Shard", StoryAct.IV, "High Inquisitor Vane"),
}

/** The four regions a Blighted Hunt can send the hero back into. Names are persisted (`hunt=`). */
enum class HuntRegion(val regionName: String, val bossName: String, val creatureNoun: String) {
  BRIAR_HOLLOW("Briar Hollow", "Grimfang", "blighted briar-beasts"),
  SUNKEN_ABBEY("Sunken Abbey Crypts", "Abbot Hollowbone", "blighted crypt-kin"),
  COPPERMILL("The Coppermill Foundry", "Foreman Ironwhisker", "blighted constructs"),
  HIGHROAD("King's Blighted Highroad", "High Inquisitor Vane", "blighted highroad horrors"),
}

/**
 * One repeatable endgame Blighted Hunt (unlocked by reforging the Sun-Seed Crown): cull
 * [requiredKills] creatures of [region] and slay its boss again, while the Hollow King's blight makes
 * that region's creatures hit [damageTakenMultiplier]× harder. Each hunt turned in raises the tier.
 */
data class BlightedHunt(
  val region: HuntRegion,
  val tier: Int,
  val kills: Int = 0,
  val bossSlain: Boolean = false,
) {
  val requiredKills: Int get() = BASE_KILLS + KILLS_PER_TIER * min(tier, 5)
  val complete: Boolean get() = kills >= requiredKills && bossSlain

  fun onKill(): BlightedHunt = copy(kills = (kills + 1).coerceAtMost(requiredKills))
  fun onBossSlain(): BlightedHunt = copy(bossSlain = true)

  /** How much harder the hunted region's creatures hit: +12% per tier, at most ×2.5. */
  val damageTakenMultiplier: Float get() = (1f + 0.12f * tier).coerceAtMost(2.5f)
  /** Item level of the hunted region's drops while the hunt runs (capped at the game's top iLvl). */
  val lootItemLevel: Int get() = (20 + tier).coerceAtMost(MAX_ITEM_LEVEL)

  val rewardGold: Int get() = 300 + 150 * tier
  val rewardShards: Int get() = 20 + 10 * tier
  val rewardXp: Int get() = 2500 * tier
  /** Random Crafting Orbs paid out on turn-in. */
  val rewardOrbs: Int get() = min(1 + tier / 2, 5)
  /** Every third tier pays a Relic instead of a Rare. */
  val rewardRelic: Boolean get() = tier % 3 == 0

  fun encode(): String = "${region.name},$tier,$kills,$bossSlain"

  companion object {
    const val BASE_KILLS = 10
    const val KILLS_PER_TIER = 2
    const val MAX_ITEM_LEVEL = 25

    /** The hunt offered after [huntsCompleted] earlier ones: regions rotate, the tier climbs. */
    fun next(huntsCompleted: Int): BlightedHunt =
      BlightedHunt(HuntRegion.entries[huntsCompleted.coerceAtLeast(0) % HuntRegion.entries.size], huntsCompleted.coerceAtLeast(0) + 1)

    fun decode(s: String?): BlightedHunt? = s?.takeIf { it.isNotBlank() }?.split(",")?.let {
      runCatching {
        BlightedHunt(HuntRegion.valueOf(it[0]), it[1].toInt().coerceAtLeast(1), it[2].toInt().coerceAtLeast(0), it[3].toBoolean())
      }.getOrNull()
    }
  }
}

/** The stored part of the story: intros shown, the reforged Crown, and the Blighted Hunts. */
data class StoryState(
  val introsSeen: Set<StoryAct> = emptySet(),
  val crownReforged: Boolean = false,
  val huntsCompleted: Int = 0,
  val hunt: BlightedHunt? = null,
) {
  fun encode(): String = "${introsSeen.sumOf { 1 shl it.ordinal }},$crownReforged,$huntsCompleted"

  companion object {
    fun decode(story: String?, hunt: String?): StoryState {
      val p = story?.split(",")
      val mask = p?.getOrNull(0)?.toIntOrNull() ?: 0
      return StoryState(
        introsSeen = StoryAct.entries.filter { mask and (1 shl it.ordinal) != 0 }.toSet(),
        crownReforged = p?.getOrNull(1)?.toBooleanStrictOrNull() ?: false,
        huntsCompleted = (p?.getOrNull(2)?.toIntOrNull() ?: 0).coerceAtLeast(0),
        hunt = BlightedHunt.decode(hunt),
      )
    }
  }
}

/** One chapter of the Chronicle; locked chapters show only their title. */
data class ChronicleEntry(val act: StoryAct?, val title: String, val text: String, val unlocked: Boolean)

/** Story queries over a [HeroState]: the current Act, the Crown Shards, the Chronicle and the endgame. */
object Chronicle {
  const val CROWN_NAME = "The Sun-Seed Crown"
  const val CROWN_ITEM_LEVEL = 25

  /** The Act the hero is playing: the first whose quest isn't turned in; null once all four are. */
  fun currentAct(h: HeroState): StoryAct? = StoryAct.entries.firstOrNull { !actComplete(h, it) }

  fun actComplete(h: HeroState, act: StoryAct): Boolean = when (act) {
    StoryAct.I -> h.quest.stage == QuestStage.COMPLETE
    StoryAct.II -> h.abbeyQuest.stage == QuestStage.COMPLETE
    StoryAct.III -> h.foundryQuest.stage == QuestStage.COMPLETE
    StoryAct.IV -> h.highroadQuest.stage == QuestStage.COMPLETE
  }

  /** Has the hero taken up this Act's quest (or finished it)? */
  fun actStarted(h: HeroState, act: StoryAct): Boolean = when (act) {
    StoryAct.I -> h.quest.stage != QuestStage.NOT_STARTED
    StoryAct.II -> h.abbeyQuest.stage != QuestStage.NOT_STARTED
    StoryAct.III -> h.foundryQuest.stage != QuestStage.NOT_STARTED
    StoryAct.IV -> h.highroadQuest.stage != QuestStage.NOT_STARTED
  }

  /** Act I's prize: Grimfang carried the First Waystone Key and Vane's sealed orders. */
  fun waystoneKeyFound(h: HeroState): Boolean = h.quest.grimfangSlain || h.quest.stage == QuestStage.COMPLETE

  fun hasShard(h: HeroState, s: CrownShard): Boolean = when (s) {
    CrownShard.FIRST -> h.abbeyQuest.abbotSlain || h.abbeyQuest.stage == QuestStage.COMPLETE
    CrownShard.SECOND -> h.foundryQuest.bossSlain || h.foundryQuest.stage == QuestStage.COMPLETE
    CrownShard.FINAL -> h.highroadQuest.bossSlain || h.highroadQuest.stage == QuestStage.COMPLETE
  }

  fun shards(h: HeroState): List<CrownShard> = CrownShard.entries.filter { hasShard(h, it) }

  /**
   * Garrick can reforge the Crown once all three shards are home (and he hasn't already). Session 20: it is a quest
   * turn-in at Garrick ("Reforge the Sun-Seed Crown"), offered only once the Highroad quest is turned in to Aldous.
   */
  fun canReforge(h: HeroState): Boolean =
    !h.story.crownReforged && actComplete(h, StoryAct.IV) && shards(h).size == CrownShard.entries.size

  /** Session 20: the title of Garrick's Crown turn-in card. */
  const val CROWN_QUEST_TITLE = "Reforge the Sun-Seed Crown"

  /** Marks the Crown reforged; null if the shards aren't all held or it is already done. */
  fun reforge(h: HeroState): HeroState? = if (canReforge(h)) h.copy(story = h.story.copy(crownReforged = true)) else null

  /** The repeatable Blighted Hunts open once the Sun-Seed Crown is whole again. */
  fun huntsUnlocked(h: HeroState): Boolean = h.story.crownReforged

  /** Starts the next Blighted Hunt; null if hunts are locked or one is already running. */
  fun acceptHunt(h: HeroState): HeroState? =
    if (!huntsUnlocked(h) || h.story.hunt != null) null else h.copy(story = h.story.copy(hunt = BlightedHunt.next(h.story.huntsCompleted)))

  /** Hunt progress for a kill in [region] (no change outside the hunted region or without a hunt). */
  fun onKill(h: HeroState, region: HuntRegion, boss: Boolean): HeroState {
    val hunt = h.story.hunt ?: return h
    if (hunt.region != region) return h
    return h.copy(story = h.story.copy(hunt = if (boss) hunt.onBossSlain() else hunt.onKill()))
  }

  /** Closes a completed hunt (rewards are paid by the engine); null if there is none to turn in. */
  fun turnInHunt(h: HeroState): HeroState? {
    val hunt = h.story.hunt?.takeIf { it.complete } ?: return null
    return h.copy(
      story = h.story.copy(hunt = null, huntsCompleted = h.story.huntsCompleted + 1),
      gold = h.gold + hunt.rewardGold,
      forgeShards = h.forgeShards + hunt.rewardShards,
    )
  }

  /** Records that [act]'s intro banner has been shown. */
  fun markIntro(h: HeroState, act: StoryAct): HeroState =
    if (act in h.story.introsSeen) h else h.copy(story = h.story.copy(introsSeen = h.story.introsSeen + act))

  /** Should entering [act]'s region show its Act Intro Banner? Only for the Act in play, once. */
  fun shouldIntro(h: HeroState, act: StoryAct): Boolean = act == currentAct(h) && act !in h.story.introsSeen

  /** Elder Aldous's framing line for the dialog header. */
  fun elderHeading(h: HeroState): String = currentAct(h)?.fullHeading ?: when {
    canReforge(h) -> "Epilogue — The Crown Remade"
    huntsUnlocked(h) -> "Endgame — ${StoryAct.ENDGAME}"
    else -> "Epilogue — The Crown Remade"
  }

  /** What the Elder says once all four Acts are done (before that, the quest chain speaks). */
  fun epilogueDialogue(h: HeroState): String {
    val name = h.profile.name
    val hunt = h.story.hunt
    return when {
      !h.story.crownReforged ->
        "Vane is fallen and all three Cursed Shards are in your pack, $name. I can feel the Hollow King turning in his sleep. " +
          "Take them to Garrick's forge: only Sun-Seed fire can weld them back into the Crown."
      hunt == null && !Rifts.unlocked(h) ->
        "The Sun-Seed Crown shines over Oakhaven, but the Rift Stone by the waystone sleeps on. Whatever holds it shut sits high in the sun. " +
          "Finish what you have begun below, $name, and above. When Archon Solarius falls, at the end of ${Act3State.ACT_NUMERAL}, the Stone will wake, and its Rifts with it."
      // Session 96: once Aurelion has fallen, what he left open and where, and nothing else.
      hunt == null && StarChart.awake(h) ->
        "Aurelion has fallen, $name, and the stars hang still over Oakhaven. Every bell in the Watch rang for you. Two roads stand open now. " +
          "At the Rift Stone, in the square's north-east corner, a Rift Crest opens the higher Rifts, Tiers ${Rifts.GATE_TIER + 1} to ${Rifts.STARFALL_TIER}; the first ${Rifts.GATE_TIER} need none. " +
          "At the Starlight Astrolabe, in the north-west corner, the Star Chart turns: set a Star-Lens in it to open a Vision, beat its Guardian, and light the chart one star at a time. " +
          "There is a second pair by Lyra's fire, in the Astronomer's Lee."
      hunt == null ->
        "The Sun-Seed Crown shines over Oakhaven, but where Vane broke it the world cracked too. Shattered Crown Rifts open " +
          "at the Rift Stone by the waystone, each one a new maze. No more plodding hunts through old haunts, $name: step through, " +
          "fill the Rift with the blighted dead until its Guardian comes for you, and break it. You may open up to Rift Tier ${Rifts.maxTier(h)}. " +
          "The Starlight Astrolabe across the square is still dark. When Aurelion falls, at the end of ${Act4State.ACT_NUMERAL}, the Star Chart and its Visions will open there."
      hunt.complete ->
        "The blight recoils from ${hunt.region.regionName}. Your bounty, $name, and my thanks."
      else ->
        "Blighted Hunt (tier ${hunt.tier}): ${hunt.kills} of ${hunt.requiredKills} ${hunt.region.creatureNoun} culled" +
          (if (hunt.bossSlain) ", and ${hunt.region.bossName} is down again." else ", and ${hunt.region.bossName} still stirs in his lair.") +
          " The blighted hit ${((hunt.damageTakenMultiplier - 1f) * 100f).roundToInt()}% harder: mind yourself."
    }
  }

  /** The Chronicle / Lore tab: every chapter, in order; later ones stay sealed until reached. */
  fun entries(h: HeroState): List<ChronicleEntry> {
    val q1 = h.quest
    val q2 = h.abbeyQuest
    val q3 = h.foundryQuest
    val q4 = h.highroadQuest
    return listOf(
      ChronicleEntry(
        null, "Prologue: The Sun-Seed Crown",
        "For a thousand winters the Sun-Seed Crown kept Froddom green, its light holding the Hollow King asleep beneath the roots. " +
          "Then the Crown went dark. Oakhaven Watch sent for a hero.",
        unlocked = true,
      ),
      ChronicleEntry(
        StoryAct.I, "The Rot Beyond the Gate",
        "Elder Aldous sent you into Briar Hollow, where thorn-rats and bristle-boars had gone mad around Grimfang the Blighted Stoat.",
        q1.stage != QuestStage.NOT_STARTED,
      ),
      ChronicleEntry(
        StoryAct.I, "The Stoat's Cache",
        "In Grimfang's Root-Den lay the First Waystone Key, the old key that breaks the Abbey's thorn-seal, and a letter sealed in " +
          "violet wax: orders signed by High Inquisitor Vane. The Crown was not lost. It was shattered.",
        waystoneKeyFound(h),
      ),
      ChronicleEntry(
        StoryAct.II, "The Sealed Nave",
        "Vane's orders named the Sunken Abbey. Its dead had been woken to guard what he hid there, and Abbot Hollowbone answered him.",
        q2.stage != QuestStage.NOT_STARTED,
      ),
      ChronicleEntry(
        StoryAct.II, "The First Crown Shard",
        "Hollowbone's censer held a sliver of golden light that burned cold to the touch: the First Crown Shard, cursed with the Hollow King's breath.",
        hasShard(h, CrownShard.FIRST),
      ),
      ChronicleEntry(
        StoryAct.III, "Hammers Under the Hall",
        "Beneath the Abbot's hall the Coppermill fires again. Foreman Ironwhisker forges clockwork war-engines for Vane's march.",
        q3.stage != QuestStage.NOT_STARTED,
      ),
      ChronicleEntry(
        StoryAct.III, "The Second Crown Shard",
        "You broke the Foreman and jammed his engines. The Second Crown Shard was the heart of his great furnace, and its fire is out.",
        hasShard(h, CrownShard.SECOND),
      ),
      ChronicleEntry(
        StoryAct.IV, "The Inquisitor's Road",
        "The King's Highroad leads to Vane's Court. Hedge-knights and owl-magi swear to him now, and the Hollow King's whisper grows loud.",
        q4.stage != QuestStage.NOT_STARTED,
      ),
      ChronicleEntry(
        StoryAct.IV, "The Final Crown Shard",
        "High Inquisitor Vane fell clutching the Final Crown Shard. He meant to crown the Hollow King with it. The pieces are yours now.",
        hasShard(h, CrownShard.FINAL),
      ),
      ChronicleEntry(
        null, "The Crown Remade",
        "At Garrick's forge the three shards ran together in Sun-Seed fire. The Crown shines again, but the cracks Vane tore in the world still bleed. The Rift Stone stirs in its sleep.",
        h.story.crownReforged,
      ),
    ) + listOfNotNull(
      // Session 95: not listed as sealed pages before their time.
      ChronicleEntry(
        null, "The Rift Stone Wakes",
        "Archon Solarius fell, and in Oakhaven Watch the Rift Stone opened its eye. Shattered Crown Rifts lead out of it, Tiers 1 to ${Rifts.GATE_TIER}, each a new maze with a Guardian at its heart.",
        true,
      ).takeIf { Rifts.unlocked(h) },
      ChronicleEntry(
        null, "The Star Chart Turns",
        "Aurelion fell, and the Starlight Astrolabes began to turn, in Oakhaven's north-west corner and in the Astronomer's Lee. A Star-Lens set in it opens a Vision, and each Guardian beaten there lights a star. The Rift Stone in either town answers " +
          "Rift Crests now, up to Tier ${Rifts.STARFALL_TIER}.",
        true,
      ).takeIf { StarChart.awake(h) },
    )
  }
}
