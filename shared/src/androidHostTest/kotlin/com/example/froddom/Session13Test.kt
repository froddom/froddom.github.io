package com.example.froddom

import com.example.froddom.domain.AffixType
import com.example.froddom.domain.Blacksmith
import com.example.froddom.domain.CausewayQuestState
import com.example.froddom.domain.Chronicle
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.ForgeAction
import com.example.froddom.domain.ForgeResult
import com.example.froddom.domain.ForgingPotential
import com.example.froddom.domain.HuntRegion
import com.example.froddom.domain.Item
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.OrbCrafting
import com.example.froddom.domain.OrbPouch
import com.example.froddom.domain.ParodyRelic
import com.example.froddom.domain.QuestBadge
import com.example.froddom.domain.QuestBadges
import com.example.froddom.domain.QuestGiver
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RegionQuest
import com.example.froddom.domain.RegionQuestState
import com.example.froddom.domain.RiftModifier
import com.example.froddom.domain.RiftState
import com.example.froddom.domain.Rifts
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.Slot
import com.example.froddom.domain.StoryState
import com.example.froddom.domain.Waystone
import com.example.froddom.domain.acceptCausewayQuest
import com.example.froddom.engine.AiState
import com.example.froddom.engine.AttackKind
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hit
import com.example.froddom.engine.Lair
import com.example.froddom.engine.MonsterRank
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.RiftGen
import com.example.froddom.engine.Telegraph
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Session 13: the Abbey Causeway bridge region, Grimfang's recurring charge, Vane's Shadow-Step and Shadow
 * Clones, the Shattered Crown Rifts, parody Relics, the Forging Potential rework, the Moonstone of
 * Refinement and 5-rank Tempering.
 */
class Session13Test {

  private fun GameEngine.slay(e: Enemy) = damageEnemy(e, Hit(1e7f, false), lifeOnHit = false)

  private fun GameEngine.frames(n: Int, keepAlive: Boolean = true) = repeat(n) {
    if (keepAlive) hp = stats.maxHp.toFloat()
    update(1 / 60f, Vec2.ZERO, attackHeld = false)
  }

  /** Every floor tile reachable from [from] (4-connected), as `x * 1000 + y`. */
  private fun reachable(w: World, from: Vec2): Set<Int> {
    val seen = HashSet<Int>()
    val queue = ArrayDeque<Pair<Int, Int>>()
    val sx = from.x.toInt()
    val sy = from.y.toInt()
    queue += sx to sy
    seen += sx * 1000 + sy
    while (queue.isNotEmpty()) {
      val (x, y) = queue.removeFirst()
      for ((dx, dy) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
        val nx = x + dx
        val ny = y + dy
        if (w.isSolidTile(nx, ny) || !seen.add(nx * 1000 + ny)) continue
        queue += nx to ny
      }
    }
    return seen
  }

  private fun key(p: Vec2) = p.x.toInt() * 1000 + p.y.toInt()

  // ============================================================== 1. The Abbey Causeway

  @Test fun theCausewayIsALevelFiveToSixBridgeWithItsGatekeeper() {
    val g = plainEngine(veteranHero(5))
    val w = g.world
    assertEquals(Zone.ABBEY_CAUSEWAY, w.zoneAt(w.causewayArrival))
    assertEquals(Zone.ABBEY_CAUSEWAY, w.zoneAt(w.postern))
    assertEquals(5..6, Zone.ABBEY_CAUSEWAY.levels)
    val creatures = g.enemies.filter { it.type.zone == Zone.ABBEY_CAUSEWAY }
    assertTrue("a full region of creatures: ${creatures.size}", creatures.size >= 20)
    assertTrue(creatures.all { it.level in 5..6 })
    assertEquals(
      setOf(EnemyType.FEN_LURKER, EnemyType.BOG_SPITTER, EnemyType.RUIN_TUSKER, EnemyType.GATEKEEPER_VESPER),
      creatures.map { it.type }.toSet(),
    )
    // Gatekeeper Vesper is a Named Rare even with champions switched off, and stands at the postern.
    val vesper = creatures.single { it.type == EnemyType.GATEKEEPER_VESPER }
    assertEquals(MonsterRank.RARE, vesper.rank)
    assertEquals("Gatekeeper Vesper", vesper.displayName)
    assertTrue(vesper.home.dist(w.postern) < 4f)
    assertEquals(EnemyType.ABBEY_RAT_KNIGHT, EnemyType.GATEKEEPER_VESPER.art)  // her kin; Session 34 gave her a look of her own
    // Everything is reachable on foot from the landing: every creature, the postern and the waystone.
    val reach = reachable(w, w.causewayArrival)
    creatures.forEach { assertTrue("${it.type} at ${it.home} is reachable", key(it.home) in reach) }
    assertTrue(key(w.postern + Vec2(-1f, 0f)) in reach)
    assertTrue(key(w.waystonePos(Waystone.ABBEY_CAUSEWAY)) in reach)
    assertEquals(Zone.ABBEY_CAUSEWAY, w.zoneAt(w.waystoneArrival(Waystone.ABBEY_CAUSEWAY)))
  }

  @Test fun oakhavensWaystoneReachesTheCausewayOnlyAfterGrimfang() {
    val fresh = plainEngine(hero(level = 3))
    assertFalse(Waystone.attuned(fresh.hero, Waystone.ABBEY_CAUSEWAY))
    fresh.placeHero(fresh.world.waystoneArrival(Waystone.OAKHAVEN))
    assertFalse(fresh.travel(Waystone.ABBEY_CAUSEWAY))
    assertNotNull(Waystone.travelBlocker(fresh.hero, Waystone.ABBEY_CAUSEWAY))

    val vet = veteranHero(5) // Grimfang slain, quest 1 handed in
    assertTrue(Chronicle.waystoneKeyFound(vet))
    assertTrue("the First Waystone Key attunes it", Waystone.attuned(vet, Waystone.ABBEY_CAUSEWAY))
    val g = plainEngine(vet)
    g.placeHero(g.world.waystoneArrival(Waystone.OAKHAVEN))
    assertTrue(g.travel(Waystone.ABBEY_CAUSEWAY))
    assertEquals(Zone.ABBEY_CAUSEWAY, g.zone)
    // And home again on foot through the pilgrims' road.
    assertTrue(g.world.npcs.any { it.kind == NpcKind.CAUSEWAY_EXIT && g.world.zoneAt(it.pos) == Zone.ABBEY_CAUSEWAY })
  }

  @Test fun breachTheCausewayIsAldousBridgeQuestIntoTheCrypts() {
    val g = plainEngine(veteranHero(5))
    assertTrue(g.hero.causewayOffered)
    assertEquals("the Elder offers it", QuestBadge.AVAILABLE, QuestBadges.of(g.hero, QuestGiver.ELDER))
    assertTrue(com.example.froddom.domain.elderDialogue(g.hero).contains("Causeway"))
    assertTrue(g.acceptCausewayQuest())
    assertEquals(QuestStage.ACTIVE, g.hero.causewayQuest.stage)
    g.park()
    val fen = g.enemies.filter { it.type.zone == Zone.ABBEY_CAUSEWAY && it.type != EnemyType.GATEKEEPER_VESPER }.take(10)
    fen.forEach { g.slay(it) }
    assertEquals(10, g.hero.causewayQuest.kills)
    assertEquals(QuestStage.ACTIVE, g.hero.causewayQuest.stage)
    // The postern stays barred while Vesper stands.
    g.placeHero(g.world.postern + Vec2(-1.2f, 0f))
    assertFalse(g.enterPostern())
    g.slay(g.enemies.single { it.type == EnemyType.GATEKEEPER_VESPER })
    assertEquals(QuestStage.READY_TO_TURN_IN, g.hero.causewayQuest.stage)
    assertTrue("the postern opens into the crypts", g.enterPostern())
    assertEquals(Zone.SUNKEN_CRYPTS, g.zone)
    val gold = g.hero.gold
    val reward = g.turnInCausewayQuest()
    assertNotNull(reward)
    assertTrue(reward!!.rarity >= Rarity.RARE)
    assertEquals(CausewayQuestState.REWARD_ITEM_LEVEL, reward.itemLevel)
    assertEquals(gold + CausewayQuestState.REWARD_GOLD, g.hero.gold)
    assertEquals(QuestStage.COMPLETE, g.hero.causewayQuest.stage)
    // Then the Abbey is next.
    assertTrue(g.acceptAbbeyQuest())
  }

  @Test fun causewayKillsBeforeAcceptingCountRetroactively() {
    val g = plainEngine(veteranHero(5))
    g.park()
    g.enemies.filter { it.type == EnemyType.FEN_LURKER }.take(4).forEach { g.slay(it) }
    g.slay(g.enemies.single { it.type == EnemyType.GATEKEEPER_VESPER })
    val h = g.hero.acceptCausewayQuest()
    assertEquals(4, h.causewayQuest.kills)
    assertTrue(h.causewayQuest.gatekeeperSlain)
  }

  @Test fun causewayAndRiftProgressSurviveASaveAndOldSavesDefault() {
    val h = veteranHero(6).copy(
      causewayQuest = CausewayQuestState(QuestStage.ACTIVE, 7, true),
      rift = RiftState(highestTier = 4, completed = 9),
    )
    val back = SaveCodec.decode(SaveCodec.encode(h))!!
    assertEquals(h.causewayQuest, back.causewayQuest)
    assertEquals(h.rift, back.rift)
    val old = SaveCodec.encode(veteranHero(6)).lines().filterNot { it.startsWith("causeway=") || it.startsWith("rift=") }.joinToString("\n")
    val decoded = SaveCodec.decode(old)!!
    assertEquals(CausewayQuestState(), decoded.causewayQuest)
    assertEquals(RiftState(), decoded.rift)
    assertEquals(RiftState(), RiftState.decode("garbage"))
  }

  // ============================================================== 2. Grimfang's recurring charge

  private fun inTheDen(): Pair<GameEngine, Enemy> {
    val g = plainEngine(hero(level = 7).copy(quest = com.example.froddom.domain.QuestState().accept()))
    assertTrue(g.enterLair(Lair.ROOT_DEN))
    val b = g.boss
    g.park(except = setOf(b.id))
    val layout = g.world.lair(Lair.ROOT_DEN)
    b.pos = layout.arenaCenter
    b.stunTimer = 0f
    b.state = AiState.CHASE
    return g to b
  }

  @Test fun grimfangsChargeClockIsRandomisedBetweenFourAndAHalfAndEightAndAHalfSeconds() {
    val (g, _) = inTheDen()
    val delays = List(400) { g.nextChargeDelay() }
    assertTrue(delays.all { it >= GameEngine.CHARGE_MIN && it < GameEngine.CHARGE_MAX })
    assertTrue("spread out", delays.max() - delays.min() > 3.5f)
    assertTrue(delays.map { (it * 10).toInt() }.toSet().size > 25)
  }

  @Test fun grimfangChargesAgainAndAgainEvenWhenTheHeroIsInMelee() {
    val (g, b) = inTheDen()
    g.placeHero(b.pos + Vec2(1.2f, 0f)) // toe to toe
    var charges = 0
    var wasCharging = false
    var firstAt = -1
    var laneSeen: Telegraph.Line? = null
    for (f in 0 until 60 * 30) {
      // Stay in his face: the test hero follows him around the arena.
      if (g.pos.dist(b.pos) > 2.2f) g.placeHero(b.pos + Vec2(1.2f, 0f))
      g.frames(1)
      val charging = b.pendingAttack == AttackKind.CHARGE && b.state == AiState.WINDUP
      if (charging && !wasCharging) {
        charges++
        if (firstAt < 0) firstAt = f
        val t = b.telegraph()
        assertTrue("a lane telegraph", t is Telegraph.Line && t.charge)
        laneSeen = t as Telegraph.Line
        assertEquals(Enemy.CHARGE_WINDUP, b.windupTotal(), 1e-4f)
      }
      wasCharging = charging
    }
    assertTrue("the first charge comes within the clock (+ a swing): ${firstAt / 60f}s", firstAt in 0..(60 * 10))
    assertTrue("he keeps charging through the fight: $charges in 30 s", charges >= 3)
    assertTrue("the lane is drawn ahead of him", laneSeen!!.from.dist(laneSeen.to) > 2f)
  }

  @Test fun aChargeRunsTheLaneAndHitsHard() {
    val (g, b) = inTheDen()
    g.placeHero(b.pos + Vec2(5f, 0f))
    g.startCharge(b)
    assertEquals(AttackKind.CHARGE, b.pendingAttack)
    val start = b.pos
    val full = g.hp
    repeat((Enemy.CHARGE_WINDUP * 60).toInt() + 50) { g.update(1 / 60f, Vec2.ZERO, false) }
    assertTrue("he crossed the arena: ${b.pos.dist(start)}", b.pos.dist(start) > 6f)
    assertTrue("standing in the lane hurts", g.hp < full)
  }

  // ============================================================== 3. Vane: Shadow-Step and Shadow Clones

  private fun inTheCourt(): Pair<GameEngine, Enemy> {
    val h = endgameHero(21).copy(
      foundryQuest = RegionQuestState(QuestStage.COMPLETE, 14, true),
      highroadQuest = RegionQuestState().accept(RegionQuest.HIGHROAD),
    )
    val g = plainEngine(h)
    assertTrue(g.enterLair(Lair.INQUISITORS_COURT))
    val v = g.inquisitor
    g.park(except = setOf(v.id))
    v.pos = g.world.lair(Lair.INQUISITORS_COURT).arenaCenter
    v.stunTimer = 0f
    v.state = AiState.CHASE
    g.placeHero(v.pos + Vec2(-4f, 0f))
    g.frames(2)
    assertTrue(g.world.isSealed(Lair.INQUISITORS_COURT))
    return g to v
  }

  @Test fun vaneShadowStepsEverySevenToTenSecondsWithAHalfSecondArrival() {
    val (g, v) = inTheCourt()
    val delays = List(300) { g.nextStepDelay() }
    assertTrue(delays.all { it >= GameEngine.STEP_MIN && it < GameEngine.STEP_MAX })
    // A forced step: gone at once (untargetable), back 0.5 s later 4–9.5 tiles from the hero.
    val dest = g.shadowStep(v)
    assertTrue(v.veiled)
    val hp = v.hp
    g.damageEnemy(v, Hit(500f, false), lifeOnHit = false)
    assertEquals("can't be hit mid-step", hp, v.hp, 0f)
    g.frames((GameEngine.STEP_VEIL * 60).toInt() + 2)
    assertFalse(v.veiled)
    assertTrue("he stepped out where the ring closed: ${v.pos} vs $dest", v.pos.dist(dest) < 0.4f)
    assertTrue("${g.pos.dist(dest)}", g.pos.dist(dest) in 3.5f..10f)
    // And on his own clock during the fight.
    var steps = 0
    var was = false
    repeat(60 * 22) {
      if (v.stunTimer <= 0f) v.state = if (v.state == AiState.RETURN) AiState.CHASE else v.state
      g.frames(1)
      if (v.veiled && !was) steps++
      was = v.veiled
    }
    assertTrue("he steps 2+ times in 22 s: $steps", steps >= 2)
  }

  @Test fun vaneSplitsIntoTwoShadowClonesAtSixtyFiveAndThirtyFivePercent() {
    val (g, v) = inTheCourt()
    v.stepTimer = 999f // no steps during this test
    assertEquals(0, g.liveClones().size)
    v.hp = v.maxHp * 0.66f
    g.frames(1)
    assertEquals(0, g.liveClones().size)
    v.hp = v.maxHp * 0.64f
    g.frames(1)
    val first = g.liveClones()
    assertEquals(2, first.size)
    assertTrue("clones are much frailer than Vane", first.all { it.maxHp < v.maxHp * 0.15f })
    assertTrue("and hit softer", first.all { it.damage < v.damage })
    assertTrue(first.all { it.type.ranged && it.minion })
    v.hp = v.maxHp * 0.34f
    g.frames(1)
    assertEquals(4, g.liveClones().size)
    // They stay until slain: one falls, three remain; no more come at the same threshold.
    g.slay(g.liveClones().first())
    g.frames(30)
    assertEquals(3, g.liveClones().size)
    // Vane's death takes the rest with him.
    g.slay(v)
    assertEquals(0, g.liveClones().size)
  }

  // ============================================================== 4. Shattered Crown Rifts

  private fun crowned(level: Int = 25) = endgameHero(level).copy(
    foundryQuest = RegionQuestState(QuestStage.COMPLETE, 14, true),
    highroadQuest = RegionQuestState(QuestStage.COMPLETE, 16, true),
    story = StoryState(crownReforged = true),
    forgeShards = 100,
  )

  @Test fun riftModifiersRollTwoToThreeAndEmpowerAddsOne() {
    val rnd = Random(4)
    repeat(200) {
      val plan = Rifts.roll(1 + it % 5, rnd)
      assertTrue(plan.modifiers.size in 2..3)
      assertEquals(plan.modifiers.size, plan.modifiers.toSet().size)
      val emp = Rifts.empower(plan, rnd)
      assertTrue(emp.empowered)
      assertEquals(plan.modifiers.size + 1, emp.modifiers.size)
      assertEquals(emp.modifiers.size, emp.modifiers.toSet().size)
    }
    val seen = List(300) { Rifts.roll(1, rnd) }.flatMap { it.modifiers }.toSet()
    assertEquals(RiftModifier.entries.toSet(), seen)
  }

  @Test fun riftTiersUnlockOneAtATimeAndHuntsCountTowardThem() {
    val h = crowned()
    assertTrue(Rifts.unlocked(h))
    assertFalse(Rifts.unlocked(endgameHero()))
    assertEquals(1, Rifts.maxTier(h))
    assertNull(Rifts.blocker(h, 1, false))
    assertNotNull(Rifts.blocker(h, 2, false))
    val after = Rifts.complete(h, 1)
    assertEquals(2, Rifts.maxTier(after))
    assertEquals(1, after.rift.completed)
    assertEquals("closing a low tier never lowers the record", 2, Rifts.maxTier(Rifts.complete(after, 1)))
    // Backward compatibility: an old save's finished Blighted Hunts count toward the tier.
    assertEquals(4, Rifts.maxTier(h.copy(story = h.story.copy(huntsCompleted = 3))))
    assertNotNull("empowering costs shards", Rifts.blocker(h.copy(forgeShards = 3), 1, true))
    assertEquals(20, Rifts.itemLevel(1))
    assertTrue(Rifts.itemLevel(10) >= 29)
  }

  @Test fun riftLayoutsAreProceduralAndFullyConnected() {
    val fingerprints = mutableSetOf<String>()
    for (seed in 1L..25L) {
      val layout = RiftGen.generate(seed, World.RIFT_X.toInt())
      assertTrue(layout.chambers.size in RiftGen.MIN_CHAMBERS..RiftGen.MAX_CHAMBERS)
      val w = World()
      w.buildRift(layout.rooms, null)
      val reach = reachable(w, layout.entrance)
      layout.chambers.forEach { r -> assertTrue("seed $seed: chamber reachable", key(layout.center(r)) in reach) }
      assertTrue("stays in the Rift box", layout.rooms.all { it[0] >= World.RIFT_X.toInt() && it[2] <= (World.RIFT_X + World.RIFT_W).toInt() })
      fingerprints += layout.chambers.joinToString { it.joinToString(",") }
    }
    assertTrue("different every time", fingerprints.size >= 20)
  }

  private fun openRift(g: GameEngine, empower: Boolean = false): GameEngine.RiftRun {
    g.placeHero(g.world.riftStone + Vec2(0f, 1.2f))
    g.planRift(1)
    assertTrue(g.openRift(empower))
    return g.riftRun!!
  }

  @Test fun aRiftFillsToOneHundredPercentThenItsGuardianAppearsBesideTheHero() {
    val g = GameEngine(crowned(), seed = 3)
    // Away from the Rift Stone it refuses.
    assertFalse(g.openRift())
    val run = openRift(g)
    assertEquals(Zone.SHATTERED_RIFT, g.zone)
    assertEquals(1, run.plan.tier)
    val pack = g.enemies.filter { it.rift && it.alive }
    assertTrue("packs fill the Rift: ${pack.size}", pack.size >= 20)
    assertTrue(pack.all { it.level == run.plan.monsterLevel })
    assertTrue("creatures of its biome", pack.all { GameEngine.huntRegionOf(it.type.zone) == run.plan.biome.region })
    assertTrue("champion packs roll", pack.any { it.isChampion })
    assertTrue(run.goal < pack.sumOf { it.riftPoints })
    assertEquals(0, run.progressPct)
    // Killing raises progress.
    g.slay(pack.first())
    assertTrue(run.points > 0)
    assertFalse(run.guardianSpawned)
    g.addRiftProgress(run.goal)
    assertEquals(100, run.progressPct)
    g.frames(1)
    assertTrue(run.guardianSpawned)
    val guardian = g.riftGuardian
    assertTrue(guardian.alive)
    assertEquals(g.guardianType(run.plan.biome), guardian.type)
    assertTrue("near the hero: ${guardian.pos.dist(g.pos)}", guardian.pos.dist(g.pos) < 6f)
    assertTrue("empowered to the tier", guardian.maxHp > EnemyType.INQUISITOR_VANE.maxHp * 0.5f && guardian.level == run.plan.monsterLevel)
    assertEquals("the HUD bar tracks it", guardian, g.engagedBoss())
  }

  @Test fun slayingTheGuardianDropsEndgameLootUnlocksTheNextTierAndOpensAPortalHome() {
    val g = GameEngine(crowned(), seed = 8)
    val run = openRift(g)
    g.addRiftProgress(run.goal)
    g.frames(1)
    val before = g.drops.size
    g.slay(g.riftGuardian)
    assertTrue(run.guardianSlain)
    assertEquals(2, g.hero.rift.highestTier)
    val loot = g.drops.drop(before)
    val items = loot.mapNotNull { it.item }
    assertTrue("a Rare+ at the Rift's item level", items.any { it.rarity >= Rarity.RARE && it.itemLevel >= 20 })
    assertTrue("orbs", loot.count { it.orb != null } >= 2)
    val portal = g.world.npcs.single { it.kind == NpcKind.RIFT_EXIT && it.id == 1 }
    assertEquals(Zone.SHATTERED_RIFT, g.world.zoneAt(portal.pos))
    assertTrue(g.leaveRift(victoryPortal = true))
    assertEquals(Zone.OAKHAVEN_WATCH, g.zone)
    assertNull(g.riftRun)
    assertTrue("the Rift collapses behind the hero", g.enemies.none { it.rift && it.alive })
    assertTrue(g.world.npcs.none { it.kind == NpcKind.RIFT_EXIT })
    // Tier 2 can be opened now.
    assertNull(Rifts.blocker(g.hero, 2, false))
  }

  @Test fun empoweringCostsShardsAndAddsAModifier() {
    val g = GameEngine(crowned(), seed = 5)
    val shards = g.hero.forgeShards
    val run = openRift(g, empower = true)
    assertTrue(run.plan.empowered)
    assertTrue(run.plan.modifiers.size >= 3)
    assertEquals(shards - Rifts.EMPOWER_COST, g.hero.forgeShards)
    assertTrue(GameEngine.guardianParodyChance(run.plan) > GameEngine.guardianParodyChance(run.plan.copy(empowered = false)))
  }

  @Test fun dyingInARiftCollapsesItAndTheEntrancePortalAbandonsIt() {
    val g = GameEngine(crowned(), seed = 6)
    openRift(g)
    assertTrue(g.world.npcs.any { it.kind == NpcKind.RIFT_EXIT && it.id == 0 })
    assertTrue(g.leaveRift(victoryPortal = false))
    assertNull(g.riftRun)
    assertEquals(1, g.hero.rift.highestTier)
    assertTrue(g.enemies.none { it.rift && it.alive })
    // An old save's hunt line still decodes and runs.
    val legacy = SaveCodec.decode(SaveCodec.encode(crowned()) + "\nhunt=SUNKEN_ABBEY,2,5,false")!!
    assertEquals(HuntRegion.SUNKEN_ABBEY, legacy.story.hunt?.region)
  }

  // ============================================================== 5. Parody Relics

  @Test fun parodyRelicsJoinTheRelicPool() {
    val gen = LootGenerator(Random(13))
    val relics = List(1200) { gen.roll(itemLevel = 22, minRarity = Rarity.RELIC) }
    val parodies = relics.mapNotNull { ParodyRelic.of(it) }
    assertTrue("about 1 Relic in ${ParodyRelic.POOL_ODDS}: ${parodies.size}", parodies.size in 120..300)
    assertEquals(ParodyRelic.entries.toSet(), parodies.toSet())
    for (p in ParodyRelic.entries) {
      val item = gen.parodyRelic(p, 24)
      assertEquals(p.displayName, item.name)
      assertEquals(p.slot, item.slot)
      assertEquals(Rarity.RELIC, item.rarity)
      assertEquals(p.affixes, item.affixes.map { it.type })
      assertTrue(p.flavor.isNotBlank())
      item.affixes.forEach { a -> assertTrue(a.value in LootGenerator.itemAffixRange(item, a.type)) }
    }
    val gordon = gen.parodyRelic(ParodyRelic.STONE_OF_GORDON, 24).stats
    assertTrue(gordon.damagePct > 0 && gordon.critChance > 0 && gordon.findPct > 0)
    val nightcap = gen.parodyRelic(ParodyRelic.HARLEQUINS_NIGHTCAP, 24).stats
    assertTrue(nightcap.damageReductionPct > 0 && nightcap.maxHp > 0 && nightcap.cooldownReductionPct > 0)
    val burrito = gen.parodyRelic(ParodyRelic.WIND_UP_BURRITO, 24).stats
    assertTrue(burrito.attackSpeedPct > 0 && burrito.castSpeedPct > 0 && burrito.flatDamage > 0)
    val whiskers = gen.parodyRelic(ParodyRelic.STRING_OF_WHISKERS, 24).stats
    assertTrue(whiskers.lifeOnHit > 0 && whiskers.damageReductionPct > 0 && whiskers.armour > 0)
    // Never on the Sun-Seed Crown, and the unique lines never roll on ordinary gear.
    assertTrue(List(400) { gen.roll(itemLevel = 25, minRarity = Rarity.RELIC, parodies = false) }.none { ParodyRelic.of(it) != null })
    assertTrue(AffixType.ROLLABLE.none { it.unique })
    assertTrue(List(2000) { gen.roll(itemLevel = 20, minRarity = Rarity.RARE) }.filter { ParodyRelic.of(it) == null }
      .flatMap { it.affixes }.none { it.type.unique })
  }

  @Test fun riftGuardiansBoostTheParodyOdds() {
    val plan = Rifts.roll(1, Random(1))
    val wild = 1f / ParodyRelic.POOL_ODDS * 0.01f // a Relic (~1%) that happens to be a parody
    assertTrue(GameEngine.guardianParodyChance(plan) > 10 * wild)
    assertTrue(GameEngine.guardianParodyChance(plan.copy(tier = 10)) > GameEngine.guardianParodyChance(plan))
  }

  @Test fun damageReductionAndFindStatsWork() {
    val gen = LootGenerator(Random(2))
    val nightcap = gen.parodyRelic(ParodyRelic.HARLEQUINS_NIGHTCAP, 24)
    val plain = plainEngine(endgameHero(25))
    val capped = plainEngine(endgameHero(25).let { h -> h.copy(equipment = h.equipment.equip(nightcap).first) })
    for (g in listOf(plain, capped)) { g.toTheHollow() }
    val a = plain.hp
    plain.hurtHero(100f, null)
    val b = capped.hp
    capped.hurtHero(100f, null)
    assertTrue("Damage Reduction cuts the hit: ${a - plain.hp} vs ${b - capped.hp}", (b - capped.hp) < (a - plain.hp))
  }

  // ============================================================== 6. Crafting

  @Test fun forgingPotentialScalesWithItemLevel() {
    val gen = LootGenerator(Random(31))
    for ((lvl, band) in listOf(1 to 25..38, 10 to 25..38, 11 to 40..58, 19 to 40..58, 20 to 60..85, 30 to 60..85)) {
      val fps = List(200) { gen.roll(itemLevel = lvl).forgingPotential }
      assertTrue("iLvl $lvl in $band: ${fps.min()}..${fps.max()}", fps.all { it in band })
      assertTrue(fps.toSet().size > 8)
    }
    assertEquals(60..85, ForgingPotential.rangeFor(24))
  }

  @Test fun transmutationAndAlterationAreLightCraftsOfOneToThree() {
    assertEquals(ForgingPotential.Weight.LIGHT, ForgingPotential.weightOf(CraftOrb.ALTERATION))
    assertEquals(ForgingPotential.Weight.LIGHT, ForgingPotential.weightOf(CraftOrb.TRANSMUTATION))
    for (o in listOf(CraftOrb.REGAL, CraftOrb.EXALT, CraftOrb.CHAOS, CraftOrb.MOONSTONE)) {
      assertEquals(ForgingPotential.Weight.HEAVY, ForgingPotential.weightOf(o))
    }
    val rnd = Random(9)
    val spends = List(5000) { ForgingPotential.roll(rnd, ForgingPotential.Weight.LIGHT) }
    assertEquals((1..3).toSet(), spends.filter { !it.critical }.map { it.cost }.toSet())
    val crit = spends.count { it.critical } / 5000f
    assertTrue("20% Critical Crafts: $crit", crit in 0.17f..0.23f)
    assertTrue(spends.filter { it.critical }.all { it.cost == 0 })
    val heavy = List(5000) { ForgingPotential.roll(rnd, ForgingPotential.Weight.HEAVY) }
    assertEquals((3..6).toSet(), heavy.filter { !it.critical }.map { it.cost }.toSet())
    // In practice: an Alteration on a Magic item spends 0–3.
    val gen = LootGenerator(Random(4))
    val magic = generateSequence { gen.roll(itemLevel = 8, minRarity = Rarity.MAGIC) }.first { it.rarity == Rarity.MAGIC }
    var h = hero(level = 8).copy(bag = listOf(magic), orbs = OrbPouch().add(CraftOrb.ALTERATION, 30))
    repeat(10) {
      val r = OrbCrafting.craft(h, magic.id, CraftOrb.ALTERATION, gen) as ForgeResult.Success
      assertTrue(r.spent in 0..3)
      h = r.hero
    }
  }

  @Test fun moonstoneRerollsEveryValueWithinItsRangeAndKeepsTheAffixes() {
    val gen = LootGenerator(Random(17))
    val rare = generateSequence { gen.roll(itemLevel = 18, minRarity = Rarity.RARE) }.first { it.rarity == Rarity.RARE && it.affixes.size >= 3 }
    var h = hero(level = 18).copy(bag = listOf(rare), orbs = OrbPouch().add(CraftOrb.MOONSTONE, 20))
    var changed = 0
    var cur: Item = rare
    repeat(8) {
      val r = OrbCrafting.craft(h, rare.id, CraftOrb.MOONSTONE, gen) as ForgeResult.Success
      assertEquals("same affixes, same order", cur.affixes.map { it.type }, r.item.affixes.map { it.type })
      r.item.affixes.forEach { a ->
        val range = LootGenerator.itemAffixRange(r.item, a.type)
        assertTrue("${a.type} ${a.value} in $range", a.value in range)
      }
      if (r.item.affixes != cur.affixes) changed++
      cur = r.item
      h = r.hero
    }
    assertTrue("values actually move", changed >= 6)
    assertEquals(20 - 8, h.orbs[CraftOrb.MOONSTONE])
    // It also refines Relics and Sets (which refuse every other orb), but not Normal items.
    val relic = gen.roll(itemLevel = 20, minRarity = Rarity.RELIC)
    assertNull(OrbCrafting.restriction(CraftOrb.MOONSTONE, relic))
    assertNull(OrbCrafting.restriction(CraftOrb.MOONSTONE, gen.rollSetItem(16)))
    assertNotNull(OrbCrafting.restriction(CraftOrb.MOONSTONE, gen.rollBase(10)))
    assertNotNull(OrbCrafting.restriction(CraftOrb.CHAOS, relic))
    // The Moonstone is a real, saved orb.
    val saved = SaveCodec.decode(SaveCodec.encode(h))!!
    assertEquals(12, saved.orbs[CraftOrb.MOONSTONE])
  }

  @Test fun affixRangesCoverEveryFreshRoll() {
    val gen = LootGenerator(Random(23))
    repeat(600) {
      val item = gen.roll(itemLevel = 1 + it % 30, minRarity = Rarity.MAGIC)
      item.affixes.forEach { a -> assertTrue("${item.rarity} iLvl ${item.itemLevel} ${a.type} ${a.value}", a.value in LootGenerator.itemAffixRange(item, a.type)) }
    }
  }

  @Test fun riftGuardiansAndEmpoweredRiftsFavourTheEndgameOrbs() {
    val gen = LootGenerator(Random(3))
    val n = 20_000
    val plain = List(n) { OrbCrafting.randomOrb(gen) }.groupingBy { it }.eachCount()
    val boosted = List(n) { OrbCrafting.boostedOrb(gen) }.groupingBy { it }.eachCount()
    for (o in listOf(CraftOrb.MOONSTONE, CraftOrb.CHAOS, CraftOrb.EXALT)) {
      assertTrue("$o: ${plain[o]} vs ${boosted[o]}", (boosted[o] ?: 0) > 3 * (plain[o] ?: 0))
    }
    assertTrue("Moonstones are scarce in the wild", (plain[CraftOrb.MOONSTONE] ?: 0) < n * 0.05)
  }

  @Test fun itemLevelFifteenGearTakesFiveTemperRanks() {
    val gen = LootGenerator(Random(5))
    val high = gen.roll(itemLevel = 15, minRarity = Rarity.MAGIC, slot = Slot.RING)
    val low = gen.roll(itemLevel = 14, minRarity = Rarity.MAGIC, slot = Slot.RING)
    assertEquals(5, Blacksmith.maxTemper(high))
    assertEquals(3, Blacksmith.maxTemper(low))
    for ((item, cap) in listOf(high to 5, low to 3)) {
      var h = hero(level = 16).copy(bag = listOf(item.copy(forgingPotential = 85)), gold = 1_000_000, forgeShards = 10_000)
      repeat(cap) {
        val r = Blacksmith.forge(h, item.id, ForgeAction.TEMPER)
        assertTrue("rank ${it + 1} of $cap: $r", r is ForgeResult.Success)
        h = (r as ForgeResult.Success).hero
      }
      assertEquals(cap, h.bag.single().temper)
      assertTrue("capped at +$cap", Blacksmith.forge(h, item.id, ForgeAction.TEMPER) is ForgeResult.Failure)
    }
  }
}
