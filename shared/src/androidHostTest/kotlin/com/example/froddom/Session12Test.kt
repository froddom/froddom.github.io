package com.example.froddom

import com.example.froddom.domain.AbbeyQuestState
import com.example.froddom.domain.ActPacing
import com.example.froddom.domain.BlightedHunt
import com.example.froddom.domain.HuntRegion
import com.example.froddom.domain.QuestBadge
import com.example.froddom.domain.QuestBadges
import com.example.froddom.domain.QuestBoard
import com.example.froddom.domain.QuestGiver
import com.example.froddom.domain.QuestLedger
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.QuestState
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RegionQuest
import com.example.froddom.domain.RegionQuestState
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SideQuest
import com.example.froddom.domain.SideQuestState
import com.example.froddom.domain.StoryState
import com.example.froddom.domain.acceptBriarQuest
import com.example.froddom.domain.requiredLevelFor
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hit
import com.example.froddom.engine.MonsterMod
import com.example.froddom.engine.MonsterRank
import com.example.froddom.engine.Zone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Session 12: retroactive quest credit (a lifetime [QuestLedger] seeds every quest on acceptance), the
 * town "?" / "!" badges for all main and side quests, and the Act II–IV Quest Relic levels.
 */
class Session12Test {

  private fun GameEngine.slay(e: com.example.froddom.engine.Enemy) = damageEnemy(e, Hit(1e7f, false), lifeOnHit = false)

  // ============================================================ 1. Retroactive quest credit

  @Test fun clearingTheHollowBeforeMeetingTheElderGrantsFullProgressOnAccept() {
    val g = plainEngine(hero(level = 3))
    assertEquals(QuestStage.NOT_STARTED, g.hero.quest.stage)
    g.enemies.filter { it.type.zone == Zone.BRIAR_HOLLOW && !it.type.isBoss && !it.minion }
      .take(QuestState.REQUIRED_KILLS + 2).forEach { g.slay(it) }
    assertEquals("kills don't touch an unaccepted quest", 0, g.hero.quest.briarKills)
    assertEquals(QuestState.REQUIRED_KILLS + 2, g.hero.ledger.kills(HuntRegion.BRIAR_HOLLOW))

    g.acceptQuest()
    assertEquals(QuestState.REQUIRED_KILLS, g.hero.quest.briarKills)
    assertEquals("Grimfang still waits in his Root-Den", QuestStage.ACTIVE, g.hero.quest.stage)
    g.slay(g.boss)
    assertEquals(QuestStage.READY_TO_TURN_IN, g.hero.quest.stage)
  }

  @Test fun aFullClearIncludingTheBossIsReadyToTurnInTheMomentItIsAccepted() {
    var ledger = QuestLedger()
    repeat(QuestState.REQUIRED_KILLS) { ledger = ledger.onKill(HuntRegion.BRIAR_HOLLOW, "BRIAR_RAT", boss = false, champion = false, namedRare = false) }
    ledger = ledger.onKill(HuntRegion.BRIAR_HOLLOW, "GRIMFANG", boss = true, champion = false, namedRare = false)
    val h = hero().copy(ledger = ledger).acceptBriarQuest()
    assertEquals(QuestStage.READY_TO_TURN_IN, h.quest.stage)
    assertTrue(h.cryptUnlocked)
    // A pure QuestState without credit keeps the old rule.
    assertEquals(0, QuestState().onBriarKill().accept().briarKills)
  }

  @Test fun abbeyKillsBeforeTheSecondQuestCountWhenItIsTaken() {
    val g = plainEngine(veteranHero(level = 9))
    g.enemies.filter { it.type.zone == Zone.SUNKEN_CRYPTS && !it.type.isBoss }.take(7).forEach { g.slay(it) }
    assertTrue(g.acceptAbbeyQuest())
    assertEquals(7, g.hero.abbeyQuest.cryptKills)
    assertEquals(QuestStage.ACTIVE, g.hero.abbeyQuest.stage)
  }

  @Test fun sideQuestsFromAllThreeGiversStartFromTheLedger() {
    val g = plainEngine(veteranHero(level = 14))
    // Garrick: gargoyles shattered before taking Gargoyle Grit.
    g.enemies.filter { it.type == EnemyType.STONE_GARGOYLE }.take(4).forEach { g.slay(it) }
    // Bramwell: champions slain before taking Champion Bounties.
    g.enemies.filter { it.type == EnemyType.ABBEY_RAT_KNIGHT }.take(3).forEach {
      it.promote(MonsterRank.MAGIC, listOf(MonsterMod.EXTRA_FAST))
      g.slay(it)
    }
    // Elder: a Named Rare before taking The Named Ones.
    g.enemies.first { it.type == EnemyType.CANDLE_WRAITH && it.alive }.let {
      it.promote(MonsterRank.RARE, listOf(MonsterMod.VAMPIRIC, MonsterMod.MOLTEN), "Wick the Unquenched")
      g.slay(it)
    }
    assertTrue(g.acceptSideQuest(SideQuest.GARGOYLE_GRIT))
    assertTrue(g.acceptSideQuest(SideQuest.CHAMPION_BOUNTY))
    assertTrue(g.acceptSideQuest(SideQuest.NAMED_ONES))
    assertEquals(QuestStage.READY_TO_TURN_IN, QuestBoard.state(g.hero, SideQuest.GARGOYLE_GRIT).stage)
    assertEquals(QuestStage.READY_TO_TURN_IN, QuestBoard.state(g.hero, SideQuest.CHAMPION_BOUNTY).stage)
    assertEquals(1, QuestBoard.state(g.hero, SideQuest.NAMED_ONES).progress)
    assertEquals(QuestStage.ACTIVE, QuestBoard.state(g.hero, SideQuest.NAMED_ONES).stage)
  }

  @Test fun cratesAndTokensCollectedEarlyCountToo() {
    val g = plainEngine(hero(level = 5))
    g.toTheHollow()
    g.world.breakables.filter { it.zone == Zone.BRIAR_HOLLOW }.take(5).forEach { g.breakOpen(it) }
    g.enemies.filter { it.type.zone == Zone.BRIAR_HOLLOW && !it.type.isBoss && !it.minion }.forEach { g.slay(it) }
    val tokens = g.drops.filter { it.token == SideQuest.SCOUT_TAGS }
    assertTrue("Scout Tags drop while the quest is on offer", tokens.isNotEmpty())
    tokens.map { it.pos }.distinct().forEach { g.placeHero(it); g.idle(30) }
    val found = g.hero.ledger.tokens(SideQuest.SCOUT_TAGS)
    assertTrue(found > 0)
    assertTrue(g.acceptSideQuest(SideQuest.SCOUT_TAGS))
    assertEquals(minOf(found, SideQuest.SCOUT_TAGS.target), QuestBoard.state(g.hero, SideQuest.SCOUT_TAGS).progress)
    assertTrue(g.acceptSideQuest(SideQuest.SUPPLY_CRATES))
    assertEquals(5, QuestBoard.state(g.hero, SideQuest.SUPPLY_CRATES).progress)
  }

  @Test fun theLedgerSavesAndOldSavesStartFromZero() {
    val l = QuestLedger()
      .onKill(HuntRegion.SUNKEN_ABBEY, "STONE_GARGOYLE", boss = false, champion = true, namedRare = true)
      .onKill(HuntRegion.SUNKEN_ABBEY, "ABBOT_HOLLOWBONE", boss = true, champion = false, namedRare = false)
      .onCrate(HuntRegion.BRIAR_HOLLOW).onCraft().onToken(SideQuest.EMBER_CORES)
    val back = SaveCodec.decode(SaveCodec.encode(hero().copy(ledger = l)))!!
    assertEquals(l, back.ledger)
    // A Session 11 save has no tally= line: it decodes to empty tallies.
    val old = SaveCodec.encode(hero()).lines().filterNot { it.startsWith("tally=") }.joinToString("\n")
    assertEquals(QuestLedger(), SaveCodec.decode(old)!!.ledger)
    // Garbage entries are skipped, good ones survive.
    assertEquals(3, QuestLedger.decode("R:BRIAR_HOLLOW:3,R:NOWHERE:9,C::4,junk,craft::-2,T:NOT_A_QUEST:1").kills(HuntRegion.BRIAR_HOLLOW))
    assertEquals(QuestLedger(), QuestLedger.decode("%%%"))
  }

  @Test fun summonsAreNeverTallied() {
    val g = plainEngine(hero(level = 5).copy(quest = QuestState(QuestStage.ACTIVE)))
    val grim = g.boss
    g.summonThornrats(grim, 2)
    g.liveMinions().forEach { g.slay(it) }
    assertEquals(0, g.hero.ledger.kills(HuntRegion.BRIAR_HOLLOW))
    assertEquals(0, g.hero.ledger.kills("BRIAR_RAT"))
  }

  // ============================================================ 2. Town badges cover side quests

  @Test fun aSideQuestReadyToHandInShowsAQuestionMark() {
    val ready = hero().copy(sideQuests = mapOf(SideQuest.SUPPLY_CRATES to SideQuestState(QuestStage.READY_TO_TURN_IN, 8)))
    assertEquals(QuestBadge.TURN_IN, QuestBadges.of(ready, QuestGiver.QUARTERMASTER))
    assertEquals("?", QuestBadge.TURN_IN.glyph)
    // "?" beats the "!" of Bramwell's other offered quests (Scout Tags, Champion Bounties).
    assertEquals(QuestStage.NOT_STARTED, QuestBoard.state(ready, SideQuest.SCOUT_TAGS).stage)

    val garrick = veteranHero(10).copy(sideQuests = mapOf(SideQuest.GARGOYLE_GRIT to SideQuestState(QuestStage.READY_TO_TURN_IN, 4)))
    assertEquals(QuestBadge.TURN_IN, QuestBadges.of(garrick, QuestGiver.BLACKSMITH))

    // The Elder's main quest is mid-way, but his side quest is done: "?".
    val elder = hero().copy(
      quest = QuestState(QuestStage.ACTIVE, 3),
      sideQuests = mapOf(SideQuest.NAMED_ONES to SideQuestState(QuestStage.READY_TO_TURN_IN, 2)),
    )
    assertEquals(QuestBadge.TURN_IN, QuestBadges.of(elder, QuestGiver.ELDER))
  }

  @Test fun aSideQuestOnOfferShowsAnExclamationMark() {
    val fresh = hero()
    assertEquals("!", QuestBadge.AVAILABLE.glyph)
    assertEquals(QuestBadge.AVAILABLE, QuestBadges.of(fresh, QuestGiver.QUARTERMASTER))
    assertEquals("First Strike is on offer", QuestBadge.AVAILABLE, QuestBadges.of(fresh, QuestGiver.BLACKSMITH))
    assertEquals(QuestBadge.AVAILABLE, QuestBadges.of(fresh, QuestGiver.ELDER))

    // Bramwell with every quest running (none offered, none ready): no badge.
    val busy = fresh.copy(sideQuests = SideQuest.of(QuestGiver.QUARTERMASTER).filter { it.available(fresh) }
      .associateWith { SideQuestState(QuestStage.ACTIVE, 0) })
    assertNull(QuestBadges.of(busy, QuestGiver.QUARTERMASTER))

    // The Elder's main quest is running, but a side quest of his is on offer: "!".
    val elder = fresh.copy(quest = QuestState(QuestStage.ACTIVE, 3))
    assertEquals(QuestBadge.AVAILABLE, QuestBadges.of(elder, QuestGiver.ELDER))
    // Once the Named Ones is also taken, he has nothing new: no badge.
    val elderBusy = elder.copy(sideQuests = mapOf(SideQuest.NAMED_ONES to SideQuestState(QuestStage.ACTIVE, 0)))
    assertNull(QuestBadges.of(elderBusy, QuestGiver.ELDER))

    // A newly opened region puts Garrick's Abbey job on offer again.
    val firstDone = fresh.copy(sideQuests = mapOf(SideQuest.FIRST_STRIKE to SideQuestState(QuestStage.COMPLETE, 1)))
    assertNull(QuestBadges.of(firstDone, QuestGiver.BLACKSMITH))
    assertEquals(QuestBadge.AVAILABLE, QuestBadges.of(firstDone.copy(quest = QuestState(QuestStage.COMPLETE, 10, true)), QuestGiver.BLACKSMITH))
  }

  @Test fun elderBadgeStillCoversHuntsAndTheMainChain() {
    val endgame = endgameHero().copy(
      foundryQuest = RegionQuestState(QuestStage.COMPLETE, 14, true),
      highroadQuest = RegionQuestState(QuestStage.COMPLETE, 16, true),
      sideQuests = SideQuest.of(QuestGiver.ELDER).associateWith { SideQuestState(QuestStage.COMPLETE, it.target) },
    )
    assertNull(QuestBadges.of(endgame, QuestGiver.ELDER))
    // Session 49: the reforged Crown gives him his two-step talk first; once it is had, the badge clears.
    assertEquals(QuestBadge.AVAILABLE, QuestBadges.of(endgame.copy(story = StoryState(crownReforged = true)), QuestGiver.ELDER))
    val crowned = endgame.copy(story = StoryState(crownReforged = true), act2 = com.example.froddom.domain.Act2State(riftTalkHeard = true, actChoiceMade = true))
    // Session 13: new Blighted Hunts gave way to the Rift Stone's Rifts, so the Elder has nothing new to offer...
    assertNull(QuestBadges.of(crowned, QuestGiver.ELDER))
    // ...but an old save's running hunt still shows, and its bounty is still his to pay.
    val hunted = crowned.copy(story = crowned.story.copy(hunt = BlightedHunt.next(0).copy(kills = 99, bossSlain = true)))
    assertEquals(QuestBadge.TURN_IN, QuestBadges.of(hunted, QuestGiver.ELDER))
    // The Abbey quest on offer after quest 1 is handed in.
    assertEquals(QuestBadge.AVAILABLE, QuestBadges.of(veteranHero().copy(
      sideQuests = SideQuest.of(QuestGiver.ELDER).associateWith { SideQuestState(QuestStage.ACTIVE, 0) },
    ), QuestGiver.ELDER))
  }

  // ============================================================ 3. Quest Relic levels

  @Test fun actTwoToFourQuestRelicsMatchTheActBands() {
    assertEquals(10, AbbeyQuestState.REWARD_ITEM_LEVEL)
    assertEquals(14, RegionQuest.FOUNDRY.rewardItemLevel)
    assertEquals(18, RegionQuest.HIGHROAD.rewardItemLevel)
    // Wearable by a hero at or below each Act's boss level (a Relic on a Tier 3 base is the worst case).
    listOf(AbbeyQuestState.REWARD_ITEM_LEVEL to ActPacing.ACT_II, RegionQuest.FOUNDRY.rewardItemLevel to ActPacing.ACT_III,
      RegionQuest.HIGHROAD.rewardItemLevel to ActPacing.ACT_IV).forEach { (ilvl, band) ->
      val worst = (1..3).maxOf { tier -> requiredLevelFor(ilvl, Rarity.RELIC, tier) }
      assertTrue("iLvl $ilvl needs Lv $worst, boss is Lv ${band.last}", worst < band.last)
    }
  }

  @Test fun theAbbeyRelicIsHandedOutAtItsNewLevel() {
    val g = plainEngine(veteranHero(level = 10).copy(abbeyQuest = AbbeyQuestState(QuestStage.READY_TO_TURN_IN, 12, true)))
    val relic = g.turnInAbbeyQuest()!!
    assertEquals(10, relic.itemLevel)
    assertEquals(Rarity.RELIC, relic.rarity)
    assertTrue("a Lv 10 hero can wear it", g.hero.canEquip(relic))
  }
}
