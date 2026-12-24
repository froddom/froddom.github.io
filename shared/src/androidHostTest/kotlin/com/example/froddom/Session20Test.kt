package com.example.froddom

import com.example.froddom.domain.AbbeyQuestState
import com.example.froddom.domain.Chronicle
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.OrbCrafting
import com.example.froddom.domain.OrbExchange
import com.example.froddom.domain.OrbPouch
import com.example.froddom.domain.QuestBadge
import com.example.froddom.domain.QuestBadges
import com.example.froddom.domain.QuestGiver
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.QuestState
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RegionQuest
import com.example.froddom.domain.RegionQuestState
import com.example.froddom.domain.RiftState
import com.example.froddom.domain.Rifts
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.StoryState
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hit
import com.example.froddom.engine.LootDrop
import com.example.froddom.engine.Vec2
import com.example.froddom.ui.ForgeTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Session 20: the Sun-Seed Crown as a quest turn-in at Garrick, Empowered Rift clears ticking both Rift Ledger boxes,
 * the Ledger / Mastery renaming, guaranteed Oak-Galls of Regal from Rift Guardians and Garrick's Orb Exchange.
 */
class Session20Test {

  private fun GameEngine.slay(e: Enemy) = damageEnemy(e, Hit(1e7f, false), lifeOnHit = false)

  private fun GameEngine.frames(n: Int) = repeat(n) {
    hp = stats.maxHp.toFloat()
    update(1 / 60f, Vec2.ZERO, attackHeld = false)
  }

  /** All four Acts done except the Highroad quest stage, which the caller sets. */
  private fun finale(highroad: QuestStage) = hero(level = 25).copy(
    quest = QuestState(QuestStage.COMPLETE, QuestState.REQUIRED_KILLS, true),
    abbeyQuest = AbbeyQuestState(QuestStage.COMPLETE, AbbeyQuestState.REQUIRED_KILLS, true),
    foundryQuest = RegionQuestState(QuestStage.COMPLETE, RegionQuest.FOUNDRY.requiredKills, true),
    highroadQuest = RegionQuestState(highroad, RegionQuest.HIGHROAD.requiredKills, true),
  )

  private fun crowned() = finale(QuestStage.COMPLETE).copy(story = StoryState(crownReforged = true), forgeShards = 200).riftsOpen()

  /** Opens [tier], fills it and slays its Guardian; returns the Guardian's drops. */
  private fun GameEngine.guardianDrops(tier: Int, empower: Boolean): List<LootDrop> {
    placeHero(world.riftStone + Vec2(0f, 1.2f))
    selectRiftTier(tier)
    assertTrue(openRift(empower))
    val run = riftRun!!
    addRiftProgress(run.goal)
    frames(1)
    val before = drops.size
    slay(riftGuardian)
    assertTrue(run.guardianSlain)
    return drops.drop(before)
  }

  // ============================================================== 1. The Crown as a turn-in at Garrick

  @Test fun garrickShowsTheTurnInBadgeOnlyOnceTheHighroadQuestIsHandedIn() {
    // Vane slain (all three shards held) but the Highroad quest not yet turned in to Aldous: no Crown yet.
    val pending = finale(QuestStage.READY_TO_TURN_IN)
    assertEquals(3, Chronicle.shards(pending).size)
    assertFalse(Chronicle.canReforge(pending))
    assertTrue("no Crown turn-in yet", QuestBadges.of(pending, QuestGiver.BLACKSMITH) != QuestBadge.TURN_IN)

    val ready = finale(QuestStage.COMPLETE)
    assertTrue(Chronicle.canReforge(ready))
    assertEquals(QuestBadge.TURN_IN, QuestBadges.of(ready, QuestGiver.BLACKSMITH))
    assertEquals("Reforge the Sun-Seed Crown", Chronicle.CROWN_QUEST_TITLE)
  }

  @Test fun turningInAtGarrickReforgesTheCrown() {
    val g = plainEngine(finale(QuestStage.COMPLETE))
    assertFalse(Rifts.unlocked(g.hero))
    val crown = g.reforgeCrown()
    assertNotNull(crown)
    assertEquals(Chronicle.CROWN_NAME, crown!!.name)
    assertEquals(Rarity.RELIC, crown.rarity)
    assertTrue(g.hero.bag.any { it.id == crown.id })
    assertTrue(g.hero.story.crownReforged)
    assertFalse("Session 75: the Rift Stone sleeps until Solarius falls", Rifts.unlocked(g.hero))
    assertFalse(Chronicle.canReforge(g.hero))
    assertTrue("the Crown badge is gone", QuestBadges.of(g.hero, QuestGiver.BLACKSMITH) != QuestBadge.TURN_IN)
    assertNull("only once", g.reforgeCrown())
    // Before the Highroad turn-in the engine refuses too.
    assertNull(plainEngine(finale(QuestStage.READY_TO_TURN_IN)).reforgeCrown())
  }

  @Test fun garrickNoLongerHasACrownTab() {
    assertEquals(listOf(ForgeTab.ANVIL, ForgeTab.ORBS, ForgeTab.RUNES, ForgeTab.QUESTS), ForgeTab.entries.toList())
    assertTrue(ForgeTab.entries.none { it.name == "CROWN" || "Crown" in it.label })
  }

  // ============================================================== 2. Empowered clears tick both Ledger boxes

  @Test fun anEmpoweredClearTicksStandardAndEmpoweredForThatTier() {
    val g = GameEngine(crowned(), seed = 5)
    g.guardianDrops(1, empower = true)
    assertTrue(g.leaveRift(victoryPortal = true))
    assertEquals(setOf(1), g.hero.rift.standardClears)
    assertEquals(setOf(1), g.hero.rift.empoweredClears)
    assertEquals(setOf(1), g.hero.rift.ledgerComplete)
    assertEquals(Rifts.MASTERY_BONUS_PER_TIER, Rifts.masteryBonusPct(g.hero))
    // A Standard clear still ticks only Standard.
    val s = Rifts.complete(crowned(), 3, empowered = false)
    assertEquals(setOf(3), s.rift.standardClears)
    assertTrue(s.rift.empoweredClears.isEmpty())
  }

  @Test fun oldSavesWithEmpoweredOnlyTiersBackfillTheirStandardBox() {
    val old = RiftState.decode("6,8,4,1-2,2.4")
    assertEquals(setOf(1, 2, 4), old.standardClears)
    assertEquals(setOf(2, 4), old.ledgerComplete)
    val h = crowned().copy(rift = old)
    assertEquals(h.rift, SaveCodec.decode(SaveCodec.encode(h))!!.rift)
  }

  // ============================================================== 3. Oak-Galls of Regal

  @Test fun theRegalIsTheOakGall() {
    assertEquals("Oak-Gall of Regal", CraftOrb.REGAL.displayName)
  }

  @Test fun everyRiftGuardianDropsGuaranteedRegals() {
    for (seed in 1L..8L) {
      val std = GameEngine(crowned(), seed = seed).guardianDrops(1, empower = false).count { it.orb == CraftOrb.REGAL }
      assertTrue("standard T1 seed $seed: $std Regals", std >= 1)
      val emp = GameEngine(crowned(), seed = seed).guardianDrops(1, empower = true).count { it.orb == CraftOrb.REGAL }
      assertTrue("empowered T1 seed $seed: $emp Regals", emp >= 2)
    }
    val rng = LootGenerator(Random(9))
    repeat(200) {
      assertTrue(OrbCrafting.guardianRegals(rng, 1, false) in 1..2)
      assertTrue(OrbCrafting.guardianRegals(rng, 1, true) in 2..3)
      assertTrue(OrbCrafting.guardianRegals(rng, 12, true) in 3..4)
    }
  }

  @Test fun riftChampionsFavourRegalsFromTierOne() {
    val champ = OrbCrafting.RIFT_CHAMPION_WEIGHTS
    val champShare = champ.getValue(CraftOrb.REGAL).toFloat() / champ.values.sum()
    val plainShare = CraftOrb.REGAL.dropWeight.toFloat() / CraftOrb.entries.sumOf { it.dropWeight }
    assertTrue("champion Regal share $champShare vs $plainShare", champShare >= 3 * plainShare)
    val rng = LootGenerator(Random(4))
    val regals = (1..2000).count { OrbCrafting.riftChampionOrb(rng) == CraftOrb.REGAL }
    assertTrue("rolled $regals / 2000", regals in 450..680)
  }

  // ============================================================== 4. Garrick's Orb Exchange

  @Test fun fiveAlterationsAndFiveShardsBecomeOneRegal() {
    val h = hero().copy(orbs = OrbPouch().add(CraftOrb.ALTERATION, 7).add(CraftOrb.TRANSMUTATION, 5), forgeShards = 6)
    val g = plainEngine(h)
    assertTrue(g.exchangeOrbs(OrbExchange.ALTERATION_TO_REGAL))
    assertEquals(2, g.hero.orbs[CraftOrb.ALTERATION])
    assertEquals(1, g.hero.orbs[CraftOrb.REGAL])
    assertEquals(1, g.hero.forgeShards)
    // Not enough Alterations or shards: refused, nothing spent.
    assertFalse(g.exchangeOrbs(OrbExchange.ALTERATION_TO_REGAL))
    assertEquals(2, g.hero.orbs[CraftOrb.ALTERATION])
    assertNotNull(OrbExchange.ALTERATION_TO_REGAL.blocker(g.hero))
    // Five Acorns of Transmutation → one Bramble of Alteration (no shards).
    assertTrue(g.exchangeOrbs(OrbExchange.TRANSMUTATION_TO_ALTERATION))
    assertEquals(0, g.hero.orbs[CraftOrb.TRANSMUTATION])
    assertEquals(3, g.hero.orbs[CraftOrb.ALTERATION])
    assertEquals(1, g.hero.forgeShards)
    val broke = hero().copy(orbs = OrbPouch().add(CraftOrb.ALTERATION, 9), forgeShards = 4)
    assertNull("needs the 5 shards too", OrbExchange.ALTERATION_TO_REGAL.apply(broke))
    assertEquals("5 🌿 + ◆5 → 1 🟠", OrbExchange.ALTERATION_TO_REGAL.label)
    assertEquals("5 Brambles of Alteration + ◆5 → Oak-Gall of Regal", OrbExchange.ALTERATION_TO_REGAL.description)
    assertEquals("5 Acorns of Transmutation → Bramble of Alteration", OrbExchange.TRANSMUTATION_TO_ALTERATION.description)
  }
}
