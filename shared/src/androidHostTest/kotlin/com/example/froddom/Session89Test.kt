package com.example.froddom

import com.example.froddom.domain.Act2State
import com.example.froddom.domain.Act3State
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.OrbCrafting
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.SaveCodec
import com.example.froddom.engine.ActPressure
import com.example.froddom.engine.AiState
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.CorvusFight
import com.example.froddom.engine.Deepdelve
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.GameEvent
import com.example.froddom.engine.GildedMews
import com.example.froddom.engine.Hit
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.StandardHold
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.Zone
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 89: Corvus's Max HP, the Regal's share of Acts I–III's orbs, Gorrath's round with the Relic Key and the hold at the Great Sun-Standard. */
class Session89Test {
  private val dt = 1f / 60f
  private val drained = Act2State(
    descentOpen = true, introSeen = true, lantern = QuestStage.COMPLETE, ambushes = 3, galleries = QuestStage.COMPLETE, geodes = 3, kragSlain = true,
    mycelium = QuestStage.COMPLETE, valveMask = 7, vaults = QuestStage.ACTIVE, halls = QuestStage.COMPLETE, brakeMask = 7, hrungarSlain = true,
  )
  private val corvusDown = Act3State(
    ascended = true, ascent = QuestStage.COMPLETE, beaconMask = 7, captainSlain = true, climbed = true, chime = QuestStage.COMPLETE, bellMask = 7, corvusSlain = true, mews = QuestStage.ACTIVE,
  )

  private fun engine(h: HeroState) = GameEngine(h, seed = 11L, championOdds = ChampionOdds.NONE, wandererChance = 0f)
  private fun delver(a2: Act2State = drained) = engine(hero(level = 29).copy(act2 = a2)).also { it.placeHero(it.world.vaultsArrival) }
  private fun climber(a3: Act3State = corvusDown) = engine(hero(level = 38).unkillable().copy(act2 = drained, act3 = a3)).also { it.placeHero(it.world.mews(GildedMews.STANDARD) + Vec2(0f, 1.5f)) }
  private fun GameEngine.clear(keep: Enemy? = null) = enemies.forEach { if (it !== keep) { it.hp = 0f; it.state = AiState.DEAD; it.respawnTimer = Float.POSITIVE_INFINITY } }
  private fun GameEngine.fell(e: Enemy) = damageEnemy(e, Hit(1e8f, false), lifeOnHit = false)
  /** A frame with a hero nothing can kill. */
  private fun GameEngine.step() { hp = stats.maxHp.toFloat(); update(dt, Vec2.ZERO, false) }
  private fun GameEngine.banner(title: String) = events.any { it is GameEvent.Banner && title in it.title }

  // ---- 1. Corvus ----

  @Test fun corvusHasSixtyThousandHpAndEverythingElseHeHad() {
    val c = engine(hero(level = 37).copy(act3 = corvusDown.copy(corvusSlain = false))).corvus
    assertEquals(60_000f, c.maxHp, 100f)
    assertEquals(0.585f, c.maxHp / 102_582f, 0.001f)
    // What strikes, how hard and how soon.
    assertEquals(listOf(4300, 84, 320, 37), listOf(c.type.baseHp, c.type.baseDamage, c.type.armour, c.level))
    assertEquals(1.25f * ActPressure.ACT_III.slams, c.might, 1e-5f)
    assertEquals(1.25f * ActPressure.ACT_III.might, c.type.might, 1e-5f)
    assertEquals(
      listOf(0.5f, 0.36f, 0.95f, 0.9f, 1.7f, 0.5f),
      listOf(CorvusFight.DASH_WINDUP, CorvusFight.CHAINED_WINDUP, CorvusFight.CHIME_WINDUP, CorvusFight.ECHO_WINDUP, CorvusFight.BREATHER, CorvusFight.HURT),
    )
    assertEquals(2 to 3, CorvusFight.dashes(0.51f) to CorvusFight.dashes(0.5f))
    // A Vision's Corvus is sized by the Vision.
    c.riftLevel = 50
    assertEquals(4300 * com.example.froddom.engine.CombatEngine.levelHpScale(50) * c.rank.hpMultiplier, c.maxHp, 1f)
  }

  @Test fun theOtherActBossesAreAsTheyWere() {
    val hp = mapOf(EnemyType.GRIMFANG to 1f, EnemyType.ABBOT_HOLLOWBONE to 1f, EnemyType.FOREMAN_IRONWHISKER to 1f, EnemyType.INQUISITOR_VANE to 1f, EnemyType.KRAG to 1.6f * 1.3f, EnemyType.VESPERA to 2f * 1.3f)
    for ((t, k) in hp) assertEquals("$t", k, t.toughness, 1e-4f)
    assertEquals(listOf(700, 3600, 5880, 9975, 2600, 10400), hp.keys.map { it.baseHp })
  }

  // ---- 2. Oak-Galls of Regal ----

  private fun share(w: Map<CraftOrb, Int>, o: CraftOrb) = (w[o] ?: 0).toFloat() / w.values.sum()

  @Test fun regalsComeAThirdMoreOftenInTheCampaignAndNothingRarerDoes() {
    val old = CraftOrb.entries.associateWith { it.dropWeight }
    val now = OrbCrafting.CAMPAIGN_WEIGHTS
    assertTrue("${share(now, CraftOrb.REGAL) / share(old, CraftOrb.REGAL)}", share(now, CraftOrb.REGAL) / share(old, CraftOrb.REGAL) in 1.35f..1.40f)
    for (o in listOf(CraftOrb.CHAOS, CraftOrb.MOONSTONE, CraftOrb.EXALT, CraftOrb.UNMAKING)) assertEquals("$o", share(old, o), share(now, o), 1e-6f)
    for (o in listOf(CraftOrb.TRANSMUTATION, CraftOrb.ALTERATION)) assertTrue("$o", share(now, o) / share(old, o) in 0.95f..1f)
    val n = 100_000
    val gen = LootGenerator(Random(9))
    val got = List(n) { OrbCrafting.campaignOrb(gen) }.count { it == CraftOrb.REGAL } / n.toFloat()
    assertEquals(25f / 206f, got, 0.004f)
  }

  @Test fun theBumpEndsWithActThree() {
    val g = engine(hero(level = 40))
    val n = 40_000
    fun rate(z: Zone) = List(n) { g.campaignOrb(z) }.count { it == CraftOrb.REGAL } / n.toFloat()
    for (z in listOf(Zone.BRIAR_HOLLOW, Zone.KINGS_HIGHROAD, Zone.CRYSTAL_GALLERIES, Zone.GILDED_MEWS)) assertEquals("$z", 25f / 206f, rate(z), 0.007f)
    for (z in listOf(Zone.STARFALL_SANCTUM, Zone.STAR_CROWN_OBSERVATORY, Zone.SHATTERED_RIFT, Zone.STAR_VISION)) assertEquals("$z", 9f / 103f, rate(z), 0.007f)
    // The endgame's own tables.
    assertEquals(listOf(28, 15, 9), listOf(OrbCrafting.RIFT_CHAMPION_WEIGHTS[CraftOrb.REGAL], OrbCrafting.BOOSTED_WEIGHTS[CraftOrb.REGAL], CraftOrb.REGAL.dropWeight))
  }

  // ---- 3. Quest IX: Gorrath's round ----

  @Test fun gorrathWalksAllHisVaultsOnOpenFloor() {
    val g = delver()
    val e = g.rootWarden
    g.clear(keep = e)
    val stops = Deepdelve.WARDEN_ROUND.map(g.world::vaults)
    for ((a, b) in stops.zip(stops.drop(1) + stops.first())) assertTrue("$a to $b", !g.world.isSolidAt(a) && g.world.lineOfSight(a, b))
    assertTrue("he never starts on the hero at the door", stops.all { it.dist(g.world.vaultsArrival) > e.type.aggroRange })
    val seen = LinkedHashSet<Int>()
    var laps = 0
    var last = 0
    var t = 0f
    while (laps < 1) {
      assertTrue("stuck at ${e.pos} on the way to stop ${e.roundStop} (${e.state})", t < 180f)
      val before = e.pos
      g.step()
      t += dt
      assertTrue(e.pos.dist(before) < 0.2f && e.state == AiState.IDLE)
      stops.forEachIndexed { i, s -> if (e.pos.dist(s) < 0.6f) seen += i }
      if (e.roundStop == 0 && last != 0) laps++
      last = e.roundStop
    }
    assertEquals(stops.indices.toSet(), seen)
    assertTrue("$t s a round", t in 60f..150f)
  }

  @Test fun heGivesChaseAndGoesBackToHisRound() {
    val g = delver()
    val e = g.rootWarden
    g.clear(keep = e)
    while (e.roundStop != 3) g.step()
    g.placeHero(e.pos + Vec2(-5f, 0f))
    repeat(10) { g.step() }
    assertTrue("${e.state}", e.state != AiState.IDLE && e.state != AiState.RETURN)
    g.placeHero(g.world.vaultsArrival)
    var n = 0
    while (e.state != AiState.IDLE) { assertTrue("${e.state} ${e.pos}", n++ < 60 * 40); g.step() }
    val at = e.roundStop
    n = 0
    while (e.roundStop == at) { assertTrue(n++ < 60 * 40); g.step() }
  }

  @Test fun hisFallAloneWinsTheKeyAndTheArchway() {
    val g = delver()
    assertFalse(g.enterThrone())
    assertTrue(g.events.any { it is GameEvent.Toast && it.text == Act2State.THRONE_SEALED })
    assertTrue("no seal stands anywhere", g.enemies.none { it.type == EnemyType.AMBER_CHRYSALIS })
    g.fell(g.rootWarden)
    assertTrue(g.banner("Gorrath falls"))
    assertTrue(g.hero.act2.relicKey && g.hero.act2.throneOpen)
    assertEquals(QuestStage.READY_TO_TURN_IN, g.hero.act2.vaults)
    assertEquals(g.hero.act2, SaveCodec.decode(SaveCodec.encode(g.hero))!!.act2)
    assertNotNull(g.turnInVaults())
    // Before the quest is taken it counts as well.
    val early = delver(drained.copy(vaults = QuestStage.NOT_STARTED, mycelium = QuestStage.COMPLETE))
    early.fell(early.rootWarden)
    assertTrue(early.acceptVaults())
    assertEquals(QuestStage.READY_TO_TURN_IN, early.hero.act2.vaults)
  }

  // ---- 4. Quest XIII: the hold ----

  @Test fun theWinchWaitsForTheYardsGuardThenHasToBeHeld() {
    val g = climber()
    assertFalse(g.looseWinch())
    assertNull(g.standardHold)
    g.clear()
    g.world.npcs.single { it.kind == NpcKind.SUN_STANDARD }
    g.interact()
    val h = g.standardHold!!
    assertTrue("the prompt is gone while it winds", g.interaction() == null)
    g.step()
    assertEquals(3, g.holdFoes().size)
    assertTrue(g.holdFoes().all { it.state == AiState.CHASE && it.level in 36..38 && it.minion })
    var most = 0
    var t = 0f
    while (g.standardHold != null) { g.step(); t += dt; most = maxOf(most, g.holdFoes().size); assertTrue(t < 60f) }
    assertEquals("nobody was killed: the whole time, and all three waves", StandardHold.SECONDS, t, 0.5f)
    assertEquals(StandardHold.POOL, most)
    assertEquals(3, h.waves)
    assertTrue(g.holdFoes().isEmpty())
    assertTrue(g.hero.act3.coloursStruck && g.banner("colours are struck"))
    assertFalse("Ysolde is still to be beaten", g.hero.act3.summitOpen)
    assertFalse("once is enough", g.looseWinch())
    assertEquals(g.hero.act3, SaveCodec.decode(SaveCodec.encode(g.hero))!!.act3)
  }

  @Test fun aStrongHeroIsNotKeptWaiting() {
    val g = climber()
    g.clear()
    assertTrue(g.looseWinch())
    var t = 0f
    val called = HashSet<Int>()
    while (g.standardHold != null) {
      g.step()
      g.holdFoes().forEach { called += it.id * 10 + (g.standardHold?.waves ?: 0); g.fell(it) }
      t += dt
    }
    assertEquals(StandardHold.POOL, called.size)
    assertEquals(StandardHold.SECONDS / StandardHold.RUSH, t, 1f)
    assertTrue("summons leave no loot", g.drops.isEmpty())
  }

  @Test fun offTheRingItStopsAndOutOfTheYardItRunsBack() {
    val g = climber()
    g.clear()
    val at = g.world.mews(GildedMews.STANDARD)
    assertTrue(g.looseWinch())
    repeat(120) { g.step() }
    g.placeHero(at + Vec2(-9f, 0f))
    g.step()
    val h = g.standardHold!!
    val wound = h.wound
    repeat(60) { g.placeHero(at + Vec2(-9f, 0f)); g.step() }
    assertFalse(h.held)
    assertEquals(wound, h.wound, 0f)
    g.placeHero(at + Vec2(0f, 1.5f))
    repeat(30) { g.step() }
    assertTrue(h.held && h.wound > wound)
    g.placeHero(g.world.mewsArrival)
    g.step()
    assertNull(g.standardHold)
    assertTrue(g.holdFoes().isEmpty() && !g.hero.act3.coloursStruck)
    g.placeHero(at + Vec2(0f, 1.5f))
    assertTrue("and it can be tried again", g.looseWinch())
    assertEquals(0f, g.standardHold!!.wound, 0f)
  }

  @Test fun aFallAtTheWinchStartsItOverAndTheYardStaysClearedOnceItIsWon() {
    val g = climber()
    g.clear()
    assertTrue(g.looseWinch())
    repeat(60) { g.step() }
    g.hp = 1f
    g.hurtHero(1e9f, null)
    var n = 0
    while (g.heroDead) { assertTrue(n++ < 1200); g.update(dt, Vec2.ZERO, false) }
    assertNull(g.standardHold)
    assertTrue(g.holdFoes().isEmpty())
    fun yard(e: GameEngine) = (e.mewsGarrison() - e.ysolde).filter { it.home.dist(e.world.mews(GildedMews.STANDARD)) < GildedMews.STANDARD_GUARD }
    assertEquals("the whole jess yard", 5, yard(g).size)
    assertTrue("they are back: it is still to do", yard(g).all { it.alive })
    val won = climber(corvusDown.strikeColours())
    assertEquals(yard(won).toSet(), won.clearedGuards().filter { won.world.zoneAt(it.home) == Zone.GILDED_MEWS }.toSet())
  }

  // ---- 5. Saves ----

  @Test fun olderSavesKeepWhatTheyFinishedAndStartTheNewObjectiveOtherwise() {
    for (mask in 0..6) {
      assertFalse(Act2State.decode(drained.copy(sealMask = mask).encode()).throneOpen)
      assertFalse(Act3State.decode(corvusDown.copy(standardMask = mask, ysoldeSlain = true).encode()).summitOpen)
    }
    assertTrue(Act2State.decode(drained.copy(sealMask = 7).encode()).throneOpen)
    val a3 = Act3State.decode(corvusDown.copy(standardMask = 7).encode())
    assertTrue(a3.coloursStruck)
    assertEquals(QuestStage.READY_TO_TURN_IN, a3.ysoldeFell().mews)
    // Part-way through, both can still be finished.
    assertEquals(QuestStage.READY_TO_TURN_IN, drained.copy(sealMask = 3).takeRelicKey().vaults)
    assertEquals(QuestStage.READY_TO_TURN_IN, corvusDown.copy(standardMask = 5, ysoldeSlain = true).strikeColours().mews)
  }

  @Test fun theWordsSayWhatThereIsToDo() {
    val pip = drained.copy(vaults = QuestStage.NOT_STARTED).pipDialogue("Tam") + drained.pipDialogue("Tam")
    val juniper = corvusDown.copy(mews = QuestStage.NOT_STARTED).juniperDialogue("Tam") + corvusDown.juniperDialogue("Tam")
    assertTrue("Gorrath" in pip && "Relic Key" in pip && "Seal" !in pip)
    assertTrue("Great Sun-Standard" in juniper && "winch" in juniper && "three" !in juniper)
  }
}
