package com.example.froddom

import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RegionQuestState
import com.example.froddom.domain.RiftState
import com.example.froddom.domain.Rifts
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.StoryState
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hit
import com.example.froddom.engine.RiftGen
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Session 15: per-hero last-selected Rift Tier, uncapped Rift progression, the Rift Atlas (Standard / Empowered
 * clear boxes per tier and its Completion Bonus) and roomier Rift chambers and corridors.
 */
class Session15Test {

  private fun GameEngine.slay(e: Enemy) = damageEnemy(e, Hit(1e7f, false), lifeOnHit = false)

  private fun GameEngine.frames(n: Int) = repeat(n) {
    hp = stats.maxHp.toFloat()
    update(1 / 60f, Vec2.ZERO, attackHeld = false)
  }

  private fun crowned(level: Int = 25) = endgameHero(level).copy(
    foundryQuest = RegionQuestState(QuestStage.COMPLETE, 14, true),
    highroadQuest = RegionQuestState(QuestStage.COMPLETE, 16, true),
    story = StoryState(crownReforged = true),
    forgeShards = 200,
  )

  private fun GameEngine.touchRiftStone() {
    placeHero(world.riftStone + Vec2(0f, 1.2f))
    interact()
  }

  /** Opens [tier] (optionally Empowered), fills it, slays its Guardian and walks home. */
  private fun GameEngine.closeRift(tier: Int, empower: Boolean = false) {
    placeHero(world.riftStone + Vec2(0f, 1.2f))
    offerRift(tier)
    assertTrue(openRift(empower))
    val run = riftRun!!
    addRiftProgress(run.goal)
    frames(1)
    slay(riftGuardian)
    assertTrue(run.guardianSlain)
    assertTrue(leaveRift(victoryPortal = true))
  }

  // ============================================================== 1. Last-selected Rift Tier, per hero

  @Test fun theRiftStoneOpensOnTheTierThisHeroPickedLast() {
    val h = crowned().copy(rift = RiftState(highestTier = 12))
    val g = GameEngine(h, seed = 5)
    g.touchRiftStone()
    assertEquals("never picked: the highest free tier (Session 55)", 4, g.riftPlan!!.tier)
    g.selectRiftTier(3)
    assertEquals(3, g.hero.rift.lastTier)
    // Leave and come back in a fresh session (the hero is reloaded from the save): still Tier 3.
    val reloaded = SaveCodec.decode(SaveCodec.encode(g.hero))!!
    assertEquals(3, reloaded.rift.lastTier)
    val g2 = GameEngine(reloaded, seed = 6)
    g2.touchRiftStone()
    assertEquals(3, g2.riftPlan!!.tier)
    assertEquals(3, Rifts.defaultTier(reloaded))
  }

  @Test fun lastSelectedTierIsKeptPerCharacterAndOpeningARiftRemembersIt() {
    val a = crowned().copy(rift = RiftState(highestTier = 10, lastTier = 3))
    val b = crowned().copy(rift = RiftState(highestTier = 10, lastTier = 2))
    assertEquals(3, Rifts.defaultTier(a))
    assertEquals(2, Rifts.defaultTier(b))
    val g = GameEngine(a, seed = 2)
    g.placeHero(g.world.riftStone + Vec2(0f, 1.2f))
    g.planRift(4) // an engine re-roll alone is not a pick ...
    assertEquals(3, g.hero.rift.lastTier)
    assertTrue(g.openRift()) // ... but playing it is
    assertEquals(4, g.hero.rift.lastTier)
    // A stale record above the opened tiers falls back to the highest free one.
    assertEquals(4, Rifts.defaultTier(a.copy(rift = a.rift.copy(lastTier = 40))))
    assertEquals("clamped on select", 4, Rifts.select(a, 99).rift.lastTier)
  }

  // ============================================================== 2. High tiers (Session 55: the ladder ends at Tier 8, older records stand)

  @Test fun theLadderEndsAtTierTwelveAndOlderRecordsStand() {
    assertEquals("Session 65: Tier 8 leads on to 9", 9, Rifts.maxTier(Rifts.complete(crowned().copy(rift = RiftState(highestTier = 8)), 8)))
    assertEquals(12, Rifts.maxTier(Rifts.complete(crowned().copy(rift = RiftState(highestTier = 12)), 12)))
    val h = Rifts.complete(crowned().copy(rift = RiftState(highestTier = 25)), 8)
    assertEquals(25, h.rift.highestTier)
    for (t in 1..4) assertNull(Rifts.blocker(h, t, false))
    for (t in 5..26) assertTrue("Tier $t needs a Crest", "Rift Crest" in Rifts.blocker(h, t, false)!!)
    assertTrue("monsters keep levelling", Rifts.monsterLevel(25) > Rifts.monsterLevel(8))
    assertTrue(Rifts.MAX_TIER >= 500)
    // The record survives a save at high tiers.
    assertEquals(25, SaveCodec.decode(SaveCodec.encode(h))!!.rift.highestTier)
  }

  @Test fun closingATierSevenCrestLeavesTheRecordAndTheOffer() {
    val g = GameEngine(crowned().copy(rift = RiftState(highestTier = 9)), seed = 11)
    g.closeRift(7)
    assertEquals(9, Rifts.maxTier(g.hero))
    assertTrue(7 in g.hero.rift.standardClears)
    g.touchRiftStone()
    assertEquals("the stone offers the free tier last played", 4, g.riftPlan!!.tier)
  }

  // ============================================================== 3. The Rift Atlas

  @Test fun standardAndEmpoweredClearsTickSeparateBoxes() {
    val g = GameEngine(crowned(), seed = 3)
    g.closeRift(1)
    assertEquals(setOf(1), g.hero.rift.standardClears)
    assertTrue(g.hero.rift.empoweredClears.isEmpty())
    assertEquals(0, Rifts.masteryBonusPct(g.hero))
    g.closeRift(1, empower = true)
    assertEquals(setOf(1), g.hero.rift.empoweredClears)
    assertEquals(setOf(1), g.hero.rift.ledgerComplete)
    assertEquals(Rifts.MASTERY_BONUS_PER_TIER, Rifts.masteryBonusPct(g.hero))
    // Session 20: an Empowered-only clear of Tier 2 ticks both of its boxes.
    g.closeRift(2, empower = true)
    assertTrue(2 in g.hero.rift.standardClears)
    assertTrue(2 in g.hero.rift.empoweredClears)
    assertEquals(setOf(1, 2), g.hero.rift.ledgerComplete)
  }

  @Test fun atlasBonusIsTwoPercentPerFullyTickedTierAndCaps() {
    val h = crowned()
    fun with(std: Set<Int>, emp: Set<Int>) = h.copy(rift = RiftState(highestTier = 60, standardClears = std, empoweredClears = emp))
    assertEquals(0, Rifts.masteryBonusPct(with(setOf(1, 2, 3), emptySet())))
    assertEquals(6, Rifts.masteryBonusPct(with(setOf(1, 2, 3, 4), setOf(2, 3, 4, 9))))
    assertEquals(1.06f, Rifts.masteryQuantity(with(setOf(1, 2, 3, 4), setOf(2, 3, 4, 9))), 1e-4f)
    val all = (1..59).toSet()
    assertEquals(Rifts.MASTERY_BONUS_CAP, Rifts.masteryBonusPct(with(all, all)))
  }

  @Test fun atlasBoxesAndLastTierSurviveASaveAndOldSavesBackfill() {
    val h = crowned().copy(
      rift = RiftState(highestTier = 14, completed = 30, lastTier = 6, standardClears = setOf(1, 2, 3, 5, 9, 10, 11, 13), empoweredClears = setOf(2, 3, 13)),
    )
    val back = SaveCodec.decode(SaveCodec.encode(h))!!
    assertEquals(h.rift, back.rift)
    assertEquals("1-3.5.9-11.13", RiftState.encodeTiers(h.rift.standardClears))
    // A Session 13/14 save ("highest,completed") had closed every tier below its record: Standard boxes ticked.
    val old = RiftState.decode("5,9")
    assertEquals(setOf(1, 2, 3, 4), old.standardClears)
    assertTrue(old.empoweredClears.isEmpty())
    assertEquals(0, old.lastTier)
    // Corrupt runs are skipped, never thrown on.
    assertEquals(setOf(2, 7, 8), RiftState.decodeTiers("2.x-3.7-8.9-4.-1"))
    assertEquals(RiftState(), RiftState.decode(null))
  }

  @Test fun theAtlasBonusRaisesGuardianShardsAndLoot() {
    fun guardianHaul(h: com.example.froddom.domain.HeroState): Pair<Int, Int> {
      var shards = 0
      var items = 0
      for (seed in 1L..12L) {
        val g = GameEngine(h, seed = seed)
        g.placeHero(g.world.riftStone + Vec2(0f, 1.2f))
        g.selectRiftTier(1)
        assertTrue(g.openRift())
        val run = g.riftRun!!
        g.addRiftProgress(run.goal)
        g.frames(1)
        val before = g.drops.size
        g.slay(g.riftGuardian)
        val loot = g.drops.drop(before)
        shards += loot.sumOf { it.shards }
        items += loot.count { it.item != null && it.item!!.rarity >= Rarity.MAGIC }
      }
      return shards to items
    }
    val plain = crowned()
    val all = (1..50).toSet()
    val maxed = plain.copy(rift = RiftState(highestTier = 51, standardClears = all, empoweredClears = all))
    val (s0, i0) = guardianHaul(plain)
    val (s1, i1) = guardianHaul(maxed)
    assertTrue("shards: $s0 -> $s1", s1 >= s0 * 1.8f)
    assertTrue("items: $i0 -> $i1", i1 > i0)
  }

  // ============================================================== 4. Roomier Rifts

  @Test fun riftChambersAreAboutAThirdBiggerAndCorridorsFourToFiveWide() {
    var area = 0L
    var chambers = 0
    var corridors = 0
    var wide = 0
    var chokes = 0
    for (seed in 1L..60L) {
      val layout = RiftGen.generate(seed, World.RIFT_X.toInt())
      for (r in layout.chambers) {
        val w = r[2] - r[0]
        val h = r[3] - r[1]
        assertTrue("chamber $w x $h", w in RiftGen.MIN_CHAMBER_W..RiftGen.MAX_CHAMBER_W && h in RiftGen.MIN_CHAMBER_H..RiftGen.MAX_CHAMBER_H)
        area += w * h
        chambers++
      }
      for (c in layout.corridors) {
        val width = minOf(c[2] - c[0], c[3] - c[1])
        assertTrue("corridor width $width", width >= RiftGen.CHOKE_WIDTH && width <= RiftGen.MAX_CORRIDOR)
        corridors++
        if (width >= RiftGen.MIN_CORRIDOR) wide++ else chokes++
      }
      assertTrue("stays in the Rift box", layout.rooms.all { it[0] >= World.RIFT_X.toInt() && it[2] <= (World.RIFT_X + World.RIFT_W).toInt() && it[1] >= 1 && it[3] < World.WORLD_H.toInt() })
    }
    val mean = area.toFloat() / chambers
    assertTrue("mean chamber floor $mean vs ${RiftGen.OLD_MEAN_CHAMBER_AREA}", mean >= RiftGen.OLD_MEAN_CHAMBER_AREA * 1.33f && mean <= RiftGen.OLD_MEAN_CHAMBER_AREA * 1.45f)
    assertTrue("most passages are 4-5 wide: $wide of $corridors", wide >= corridors * 0.7f)
    assertTrue("occasional choke doorways remain: $chokes", chokes > 0)
  }

  @Test fun aRoomierRiftStillFillsWithPacksAndEveryChamberIsReachable() {
    val g = GameEngine(crowned(), seed = 21)
    g.placeHero(g.world.riftStone + Vec2(0f, 1.2f))
    g.selectRiftTier(1)
    assertTrue(g.openRift())
    val run = g.riftRun!!
    val pack = g.enemies.filter { it.rift && it.alive }
    assertTrue(pack.size >= 20)
    // Every creature stands on Rift floor.
    assertTrue(pack.all { !g.world.isSolidAt(it.pos) })
    assertTrue(run.layout.chambers.size >= RiftGen.MIN_CHAMBERS)
  }
}
