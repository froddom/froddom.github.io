package com.example.froddom

import com.example.froddom.domain.Act2State
import com.example.froddom.domain.Act3State
import com.example.froddom.domain.ActTab
import com.example.froddom.domain.AffixType
import com.example.froddom.domain.CrownRune
import com.example.froddom.domain.CrownRunes
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.LootFilter
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.ResetArea
import com.example.froddom.domain.RiftBiome
import com.example.froddom.domain.RiftCrests
import com.example.froddom.domain.RiftPlan
import com.example.froddom.domain.Rifts
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SkillSlot
import com.example.froddom.domain.Slot
import com.example.froddom.domain.Waystone
import com.example.froddom.engine.AiState
import com.example.froddom.engine.AttackKind
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.GameEvent
import com.example.froddom.engine.Hit
import com.example.froddom.engine.SolariusFight
import com.example.froddom.engine.SpireGround
import com.example.froddom.engine.SunstoneSummit
import com.example.froddom.engine.Telegraph
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import com.example.froddom.ui.SpriteId
import com.example.froddom.ui.SpriteManifest
import com.example.froddom.engine.SpritePose
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 65: the Mole's early-versus-late spell curve, iLvl 38–40, Rift Tiers 9–12, and the Sunstone Spire Summit with Archon Solarius and Quest XII. */
class Session65Test {
  private val dt = 1f / 60f
  private val deepDone = Act2State(
    descentOpen = true, introSeen = true, lantern = QuestStage.COMPLETE, ambushes = 3, galleries = QuestStage.COMPLETE, geodes = 3, kragSlain = true, vesperaSlain = true,
  )
  private val chimeDone = Act3State(
    ascended = true, ascent = QuestStage.COMPLETE, beaconMask = 7, captainSlain = true, climbed = true, chime = QuestStage.COMPLETE, bellMask = 7, corvusSlain = true,
  )

  private fun engine(h: HeroState): GameEngine = GameEngine(h, seed = 11L, championOdds = ChampionOdds.NONE, wandererChance = 0f)
  private fun climber(act3: Act3State = chimeDone, level: Int = 40) = hero(level = level).copy(act2 = deepDone, act3 = act3).attune(Waystone.SUNSTONE_APPROACH)
  private fun GameEngine.tick(seconds: Float) = repeat((seconds / dt).toInt()) { update(dt, Vec2.ZERO, false) }
  private fun GameEngine.fell(e: Enemy) = damageEnemy(e, Hit(1e7f, false), lifeOnHit = false)
  private fun GameEngine.clear(keep: Enemy? = null) = enemies.forEach { if (it !== keep) { it.hp = 0f; it.state = AiState.DEAD; it.respawnTimer = Float.POSITIVE_INFINITY } }

  // ============================================================== 1. The Mole

  @Test fun brambleHexIsBackToItsOldDamageAndSiphonKeepsItsOwn() {
    assertEquals("v0.63's", 0.4f, GameEngine.HEX_DAMAGE, 1e-5f)
    assertEquals(2.08f, GameEngine.SIPHON_DAMAGE, 1e-5f)
    for (level in listOf(4, 10, 13)) {
      val ticks = (1..14).mapNotNull { seed ->
        val g = plainEngine(hero(HeroClass.WARLOCK, level), seed = seed.toLong()).also { it.toTheHollow() }
        val e = g.enemies.first { it.type == EnemyType.BRIAR_RAT }.apply { pos = g.pos + Vec2(3f, 0f); stunTimer = 999f; hp = 1e6f; state = AiState.CHASE }
        assertTrue(g.useSkill(SkillSlot.SKILL_1))
        assertTrue(e.alive)
        val plain = (g.hero.heroClass.baseDamage + g.stats.flatDamage) * (1f + (g.stats.damagePct + g.stats.spellPowerPct) / 100f)
        (g.hexFields.last().tickDamage / plain).takeIf { it < 0.4f * 1.1f + 1e-3f }
      }
      assertEquals("Lv $level", 0.4f, ticks.average().toFloat(), 0.03f)
    }
  }

  @Test fun voidBoltGrowsTwoPercentALevelPastFourteen() {
    for (l in 1..14) assertEquals("Lv $l", 1f, CombatEngine.voidBoltScale(l), 1e-6f)
    assertEquals(1.02f, CombatEngine.voidBoltScale(15), 1e-5f)
    assertEquals(1.22f, CombatEngine.voidBoltScale(25), 1e-5f)
    assertEquals(1.44f, CombatEngine.voidBoltScale(36), 1e-5f)
    for (l in 37..40) assertEquals("Lv $l", 1.46f, CombatEngine.voidBoltScale(l), 1e-5f)
  }

  @Test fun theBoltInFlightCarriesTheCurve() {
    fun bolt(level: Int): Float = (1..20).mapNotNull { seed ->
      val g = plainEngine(hero(HeroClass.WARLOCK, level), seed = seed.toLong()).also { it.toTheHollow() }
      repeat(3) { g.update(dt, Vec2.ZERO, true) }
      val b = g.projectiles.firstOrNull { it.fromHero } ?: return@mapNotNull null
      val plain = (g.hero.heroClass.baseDamage + g.stats.flatDamage) * (1f + (g.stats.damagePct + g.stats.spellPowerPct) / 100f)
      (b.damage / plain).takeUnless { b.crit }
    }.also { assertTrue("${it.size}", it.size > 8) }.average().toFloat()
    assertEquals(1f, bolt(14), 0.06f)
    assertEquals(1.22f, bolt(25), 0.07f)
    assertEquals(1.46f, bolt(40), 0.08f)
  }

  // ============================================================== 2. Loot

  @Test fun gearKeepsGrowingToItemLevelForty() {
    assertEquals(1.28f, LootGenerator.sunstoneScale(37), 1e-4f)
    assertEquals(1.32f, LootGenerator.sunstoneScale(38), 1e-4f)
    assertEquals(1.40f, LootGenerator.sunstoneScale(40), 1e-4f)
    assertEquals("and no further", 1.40f, LootGenerator.sunstoneScale(45), 1e-4f)
    for (type in AffixType.entries) {
      (30..40).map { LootGenerator.affixRange(type, it, Rarity.RARE) }.zipWithNext { a, b -> assertTrue("$type $a $b", b.first >= a.first && b.last >= a.last) }
    }
    for (type in listOf(AffixType.MAX_HP, AffixType.ARMOUR)) for (l in 38..40) {
      fun mid(i: Int) = LootGenerator.affixRange(type, i, Rarity.RARE).let { (it.first + it.last) / 2f }
      assertTrue("$type iLvl $l", mid(l) / mid(l - 1) in 1.02f..1.12f)
    }
    assertEquals(40, LootFilter.MAX_ITEM_LEVEL)
    val r = Random(5)
    val got = List(400) { GameEngine.lootLevel(EnemyType.SUN_FALCONER, r, bonus = SunstoneSummit.GARRISON_BONUS) } + List(400) { GameEngine.lootLevel(EnemyType.ARCHON_SOLARIUS, r) }
    assertTrue(got.all { it in 37..40 } && 40 in got && 37 in got)
  }

  @Test fun theCeilingRisesOnlyAtTheSummit() {
    val g = engine(climber())
    assertEquals(37, g.hero.itemCeiling)
    g.placeHero(g.world.summitReturn)
    assertTrue(g.enterSummit())
    g.tick(0.05f)
    assertEquals(40, g.hero.itemCeiling)
  }

  // ============================================================== 3. Rift Tiers 9–12

  private fun plan(tier: Int, ceiling: Int = 40, empowered: Boolean = false) =
    RiftPlan(tier, RiftBiome.THORNWILD, emptyList(), 5L, empowered = empowered, itemCeiling = ceiling, crest = RiftCrests.of(tier, emptyList(), 1L).crest)

  @Test fun theLadderRunsToTierTwelve() {
    assertEquals(5..12, RiftCrests.TIERS)
    assertEquals(listOf(27, 28, 29, 30, 33, 36, 38, 40), RiftCrests.TIERS.map { Rifts.itemLevel(it, 40) })
    assertEquals(listOf(24, 25, 26, 27, 33, 36, 38, 40), RiftCrests.TIERS.map { Rifts.monsterLevel(it) })
    assertEquals(listOf(34, 36, 38, 40), (9..12).map { Rifts.levelCeiling(it) })
    (1..30).map { Rifts.monsterLevel(it) }.zipWithNext { a, b -> assertTrue(b > a) }
    for (t in 9..12) {
      assertEquals(31, plan(t).itemFloor)
      assertEquals("held to a hero who never climbed", 30, plan(t, ceiling = 30).itemFloor)
      assertTrue(Rifts.itemLevel(t, 40) in 31..40)
    }
    assertEquals(1, plan(8).itemFloor)
    // Higher-tier Crown-Runes, still under the cap.
    assertTrue(CrownRunes.amplifyRange(40).last > CrownRunes.amplifyRange(30).last && CrownRunes.amplifyRange(40).last <= CrownRunes.MAX_AMPLIFY)
    assertEquals(4, CrownRune.entries.size)
    // Each has a picture of its own.
    assertEquals(8, RiftCrests.TIERS.map { SpriteId.crest(it) }.toSet().size)
    for (t in RiftCrests.TIERS) assertNotNull(SpriteManifest.frames[SpriteId.crest(t).frameName(SpritePose.IDLE)])
  }

  @Test fun theirCrestsFallInActThreeAndFromTierEightUp() {
    fun tiers(level: Int): Set<Int> = Random(3).let { r -> List(600) { RiftCrests.spireTier(level, r) }.toSet() }
    assertEquals(setOf(9, 10), tiers(31))
    assertEquals(setOf(9, 10, 11), tiers(34))
    assertEquals(setOf(9, 10, 11, 12), tiers(37))
    val r = Random(4)
    assertEquals(setOf(10, 11, 12), List(600) { RiftCrests.solariusTier(r) }.toSet())
    assertEquals(setOf(7, 8, 9), List(600) { RiftCrests.riftTier(plan(8), r) }.toSet())
    assertEquals("Tier 12 is the last", setOf(11, 12), List(600) { RiftCrests.riftTier(plan(12), r) }.toSet())
    assertTrue("Act II's own still stop at 8", List(600) { RiftCrests.vesperaTier(r) }.all { it in 5..8 })
    // And in play: Solarius's first fall always leaves one.
    val g = engine(climber())
    g.placeHero(g.world.summitReturn)
    g.enterSummit()
    g.tick(0.05f)
    g.clear(keep = g.solarius)
    g.fell(g.solarius)
    assertTrue(g.drops.mapNotNull { it.item?.crest }.any { it.tier in 10..12 })
    val gear = g.drops.mapNotNull { it.item }.filter { it.slot in Slot.GEAR && it.unique == null }
    assertTrue(gear.size >= 3)
    gear.forEach { assertTrue("${it.name} iLvl ${it.itemLevel}", it.itemLevel in 37..40) }
  }

  @Test fun everyNewCrestLaunchesItsRift() {
    for (tier in 9..12) {
      val g = engine(climber(chimeDone.summit()).let { it.copy(story = it.story.copy(crownReforged = true)) })
      g.placeHero(g.world.riftStone + Vec2(0f, 1f))
      val crest = g.giveCrest(tier)
      assertTrue(g.insertCrest(crest.id))
      assertTrue("Tier $tier", g.openRift())
      assertEquals(Zone.SHATTERED_RIFT, g.zone)
      assertEquals(tier, g.riftRun!!.plan.tier)
      val pack = g.enemies.filter { it.rift && it.alive }
      assertTrue(pack.isNotEmpty() && pack.all { it.level == Rifts.monsterLevel(tier) })
      g.tick(0.2f)
      repeat(3) { round -> pack.drop(round * 8).take(8).forEach { if (it.alive) g.fell(it) } }
      g.drops.mapNotNull { it.item }.filter { it.slot in Slot.GEAR && it.unique == null }.forEach { assertTrue("Tier $tier: iLvl ${it.itemLevel}", it.itemLevel in 31..Rifts.itemLevel(tier, 40)) }
    }
  }

  // ============================================================== 4. The Summit

  @Test fun theLastStairOpensWhenCorvusFalls() {
    val g = engine(climber(chimeDone.copy(chime = QuestStage.ACTIVE, corvusSlain = false)))
    g.placeHero(g.world.summitReturn)
    assertFalse(g.enterSummit())
    assertTrue(g.events.filterIsInstance<GameEvent.Toast>().any { it.text == Act3State.SUMMIT_SEALED })
    assertFalse(g.areaUnlocked(ResetArea.SUMMIT))
    assertNotNull(Waystone.travelBlocker(g.hero, Waystone.SPIRE_SUMMIT))
    g.fell(g.corvus)
    assertTrue(g.enterSummit())
    assertEquals(Zone.SUNSTONE_SUMMIT, g.zone)
    assertTrue(g.areaUnlocked(ResetArea.SUMMIT))
    assertEquals(listOf(Waystone.SUNSTONE_APPROACH, Waystone.CLOCKWORK_BELFRY, Waystone.SPIRE_SUMMIT), Waystone.inTab(ActTab.ACT_III))
    assertEquals(37..40, Waystone.levels(Waystone.SPIRE_SUMMIT))
    g.clear()
    g.placeHero(g.world.waystoneArrival(Waystone.SPIRE_SUMMIT))
    assertTrue(g.travel(Waystone.SUNSTONE_APPROACH))
    assertTrue(g.travel(Waystone.SPIRE_SUMMIT))
    assertEquals(Zone.SUNSTONE_SUMMIT, g.zone)
  }

  @Test fun everythingAtTheSummitCanBeReachedOnFoot() {
    val w = World(3)
    val from = w.summitArrival
    for (n in w.fixedNpcs.filter { w.zoneAt(it.pos) == Zone.SUNSTONE_SUMMIT }) assertTrue("${n.kind}", w.walkable(from, n.pos))
    for ((t, p) in SunstoneSummit.CAMPS + (EnemyType.ARCHON_SOLARIUS to SunstoneSummit.SOLARIUS)) {
      assertTrue("$t at $p", w.walkable(from, w.summit(p)) && w.resolve(w.summit(p), t.radius).dist(w.summit(p)) < 0.05f)
    }
    for (x in 0 until SunstoneSummit.W.toInt()) for (y in 0 until SunstoneSummit.H.toInt()) {
      assertEquals("$x, $y", SunstoneSummit.ground.at(x, y) == SpireGround.Kind.FLOOR, w.isCryptFloor(World.SUMMIT_X.toInt() + x, y))
    }
    for ((t, p) in SunstoneSummit.CAMPS) assertTrue("$t at $p", p.dist(SunstoneSummit.ARRIVAL) > t.aggroRange && !w.atRest(w.summit(p)) && !w.inThroneSanctuary(w.summit(p)))
    for (t in w.tracks) assertFalse(w.atRest(t.from) || w.atRest(t.to) || w.inThroneSanctuary(t.from))
    assertTrue(w.walkable(w.belfryArrival, w.summitReturn))
    // The three regions of the Spire never answer for one another.
    assertTrue(w.atRest(w.summit(SunstoneSummit.HEARTH)) && !w.onLanding(w.summit(SunstoneSummit.HEARTH)) && !w.inOutpost(w.summit(SunstoneSummit.HEARTH)))
  }

  @Test fun theGarrisonStandsSixLevelsHigherAndTheRestIsSafe() {
    val g = engine(climber())
    assertTrue(g.summitGarrison().all { it.level in 37..40 && !it.inCellar && it.hp == it.maxHp })
    assertEquals(40, g.solarius.level)
    assertTrue(g.belfryGarrison().all { it.level in 34..37 })
    g.placeHero(g.world.summit(SunstoneSummit.HEARTH) + Vec2(0f, 1f))
    g.tick(0.05f)
    assertTrue(g.inHaven)
    val e = g.summitGarrison().first()
    e.pos = g.world.summit(Vec2(48f, 45.5f))
    e.state = AiState.CHASE
    g.tick(0.05f)
    assertFalse(g.world.atRest(e.pos))
  }

  // ============================================================== 5. Archon Solarius

  /** Alone with him, the hero unkillable, he held at [health]: every attack he winds up in [seconds]. */
  private fun duel(health: Float, seconds: Float, at: (GameEngine) -> Unit = {}): List<AttackKind> {
    val g = engine(climber(chimeDone.summit()))
    val s = g.solarius
    g.clear(keep = s)
    g.placeHero(g.world.summit(SunstoneSummit.SOLARIUS) + Vec2(0f, 6.5f))
    val seen = ArrayList<AttackKind>()
    var last: Pair<AttackKind?, Float> = null to 0f
    repeat((seconds / dt).toInt()) {
      g.hp = g.stats.maxHp.toFloat()
      s.hp = s.maxHp * health
      g.liveSentinels().forEach { it.stunTimer = 9f }
      g.update(dt, Vec2.ZERO, false)
      val now = (if (s.state == AiState.WINDUP) s.pendingAttack else null) to s.windupTimer
      if (now.first != null && (now.first != last.first || now.second > last.second)) seen += now.first!!
      last = now
      at(g)
    }
    return seen
  }

  @Test fun heOpensWithLancesAndBurnsTheRingFromHalfHealth() {
    val fresh = duel(1f, 12f)
    assertEquals(AttackKind.SOLAR_LANCE, fresh.first())
    assertFalse(AttackKind.SUN_RING in fresh || AttackKind.SUN_COLLAPSE in fresh)
    val hurt = duel(0.45f, 16f)
    val ring = hurt.indexOf(AttackKind.SUN_RING)
    assertTrue("$hurt", ring in 0..1)
    assertEquals("$hurt", listOf(AttackKind.SUN_RING, AttackKind.SUN_COLLAPSE, AttackKind.SOLAR_LANCE, AttackKind.SOLAR_LANCE), hurt.subList(ring, ring + 4))
    assertTrue(AttackKind.SUN_SWEEP in duel(1f, 14f))
  }

  @Test fun hisLancesLeaveGapsAndTheSecondVolleyFillsThem() {
    val volleys = ArrayList<Telegraph.Rays>()
    duel(0.45f, 14f) { g -> (g.solarius.telegraph() as? Telegraph.Rays)?.let { t -> if (volleys.lastOrNull()?.ends != t.ends) volleys += t } }
    val (first, second) = volleys.zipWithNext().first { (a, b) -> a.ends.size == 3 && b.ends.size == 4 }
    // Where a hero 6.5 tiles off stands between two beams of the first, the second strikes.
    val mid = ((first.ends[0] - first.from).normalized() + (first.ends[1] - first.from).normalized()).normalized()
    val gap = first.from + mid * 6.5f
    assertFalse(first.ends.any { SolariusFight.lanceStrikes(first.from, it, gap, GameEngine.HERO_RADIUS) })
    assertTrue(second.ends.any { SolariusFight.lanceStrikes(second.from, it, gap, GameEngine.HERO_RADIUS) })
  }

  @Test fun theSunRingIsSafeCloseAndFarThenFallsIn() {
    assertFalse(SolariusFight.ringStrikes(2f))
    assertTrue(SolariusFight.ringStrikes(5f))
    assertFalse(SolariusFight.ringStrikes(8.5f))
    assertTrue("whoever stood close has to come out", SolariusFight.CORE_RADIUS > SolariusFight.RING_INNER)
    val step = SolariusFight.CORE_RADIUS + GameEngine.HERO_RADIUS - 2.6f
    assertTrue("and has the time to", step / 3.4f < SolariusFight.CORE_WINDUP - 0.3f)
    var ring: Telegraph.Ring? = null
    var core: Telegraph.Circle? = null
    duel(0.45f, 8f) { g -> when (val t = g.solarius.telegraph()) { is Telegraph.Ring -> ring = t; is Telegraph.Circle -> core = t; else -> Unit } }
    assertEquals(SolariusFight.RING_INNER, ring!!.inner, 1e-4f)
    assertEquals(SolariusFight.CORE_RADIUS, core!!.radius, 1e-4f)
  }

  @Test fun sentinelsAnswerAtSixtyAndThirtyPercent() {
    val g = engine(climber(chimeDone.summit()))
    val s = g.solarius
    g.clear(keep = s)
    g.placeHero(g.world.summit(SunstoneSummit.SOLARIUS) + Vec2(0f, 5f))
    fun hold(health: Float) { g.hp = g.stats.maxHp.toFloat(); s.hp = s.maxHp * health; g.update(dt, Vec2.ZERO, false) }
    repeat(30) { hold(0.61f) }
    assertEquals(0, g.liveSentinels().size)
    repeat(3) { hold(0.6f) }
    assertEquals(2, g.liveSentinels().size)
    repeat(30) { hold(0.4f) }
    assertEquals("once", 2, g.liveSentinels().size)
    repeat(3) { hold(0.3f) }
    assertEquals(5, g.liveSentinels().size)
    assertTrue(g.liveSentinels().all { it.minion && it.level == 40 && g.world.inThroneSanctuary(it.pos) })
    // They go with him.
    g.fell(s)
    assertEquals(0, g.liveSentinels().size)
  }

  @Test fun outsideHisSanctuaryThereIsNoFightAndHeIsWholeAgain() {
    val g = engine(climber(chimeDone.summit()))
    val s = g.solarius
    g.clear(keep = s)
    g.placeHero(g.world.summit(SunstoneSummit.SOLARIUS) + Vec2(0f, 5f))
    g.tick(0.5f)
    assertTrue(s.awake)
    s.hp = s.maxHp * 0.25f
    g.tick(0.1f)
    assertEquals(5, g.liveSentinels().size)
    g.placeHero(g.world.summit(Vec2(48f, 31f)))
    g.tick(0.1f)
    assertEquals(s.maxHp, s.hp, 0.5f)
    assertEquals(AiState.IDLE, s.state)
    assertEquals(0, g.liveSentinels().size)
    // Nor does a death leave him wounded.
    g.placeHero(g.world.summit(SunstoneSummit.SOLARIUS) + Vec2(0f, 5f))
    g.tick(0.5f)
    s.hp = s.maxHp * 0.25f
    g.tick(0.1f)
    g.hurtHero(1e9f, null)
    g.tick(GameEngine.RESPAWN_DELAY + 0.2f)
    assertEquals(s.maxHp, s.hp, 0.5f)
    assertEquals(Zone.SUNSTONE_APPROACH, g.zone)
  }

  // ============================================================== 6. Quest XII

  @Test fun theCrownOfTheSunstoneSpireFromFirstWordToReward() {
    assertFalse("only after Quest XI", engine(climber(chimeDone.copy(chime = QuestStage.READY_TO_TURN_IN))).acceptCrown())
    val g = engine(climber())
    assertTrue(Act3State.CROWN_NUMERAL == "Quest XII" && "Solarius" in g.hero.act3.juniperDialogue("Wren"))
    assertTrue(g.acceptCrown())
    assertNull(g.turnInCrown())
    g.placeHero(g.world.summitReturn)
    assertTrue(g.enterSummit())
    g.tick(0.05f)
    g.fell(g.solarius)
    assertEquals(QuestStage.READY_TO_TURN_IN, g.hero.act3.crown)
    val gold = g.hero.gold
    val reward = g.turnInCrown()!!
    assertTrue(reward.rarity >= Rarity.RARE)
    if (reward.unique == null) assertEquals(40, reward.itemLevel)
    assertEquals(gold + Act3State.CROWN_GOLD, g.hero.gold)
    assertTrue(g.hero.act3.complete)
    assertTrue(g.events.filterIsInstance<GameEvent.Banner>().any { "complete" in it.title })
    assertEquals(g.hero.act3, SaveCodec.decode(SaveCodec.encode(g.hero))!!.act3)
  }

  @Test fun anArchonWhoFellEarlyCountsAndOlderSavesLoad() {
    assertEquals(QuestStage.READY_TO_TURN_IN, chimeDone.solariusFell().acceptCrown().crown)
    val old = Act3State.decode("true,COMPLETE,7,true,true,COMPLETE,7,true")
    assertEquals(chimeDone, old)
    assertTrue(old.summitOpen && !old.summited && old.crown == QuestStage.NOT_STARTED)
  }
}
