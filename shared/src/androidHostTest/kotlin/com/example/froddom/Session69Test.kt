package com.example.froddom

import com.example.froddom.domain.Act2State
import com.example.froddom.domain.Act3State
import com.example.froddom.domain.Act4State
import com.example.froddom.domain.ActTab
import com.example.froddom.domain.AffixType
import com.example.froddom.domain.CasterGear
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.OrbCrafting
import com.example.froddom.domain.PassiveTree
import com.example.froddom.domain.Progression
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.ResetArea
import com.example.froddom.domain.RiftCrests
import com.example.froddom.domain.Rifts
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.StarterKit
import com.example.froddom.domain.UniqueItems
import com.example.froddom.domain.UniqueMight
import com.example.froddom.domain.Waystone
import com.example.froddom.engine.AeliraFight
import com.example.froddom.engine.AeliraPose
import com.example.froddom.engine.AiState
import com.example.froddom.engine.AttackKind
import com.example.froddom.engine.Bestiary
import com.example.froddom.engine.BossPose
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.GameEvent
import com.example.froddom.engine.Hazard
import com.example.froddom.engine.HazardKind
import com.example.froddom.engine.Hit
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.ProjectileKind
import com.example.froddom.engine.StarfallSanctum
import com.example.froddom.engine.Telegraph
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import com.example.froddom.ui.CreatureArt
import com.example.froddom.ui.SpriteId
import com.example.froddom.ui.SpriteManifest
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 69: Level 50, iLvl 41–50, Rift Tiers 13–15, and Act IV's first chapter: the Starfall Sanctum, Star-Seer Aelira and Quest XIII. */
class Session69Test {
  private val dt = 1f / 60f
  private val deepDone = Act2State(
    descentOpen = true, introSeen = true, lantern = QuestStage.COMPLETE, ambushes = 3, galleries = QuestStage.COMPLETE, geodes = 3, kragSlain = true, vesperaSlain = true,
  )
  private val chimeDone = Act3State(
    ascended = true, ascent = QuestStage.COMPLETE, beaconMask = 7, captainSlain = true, climbed = true, chime = QuestStage.COMPLETE, bellMask = 7, corvusSlain = true,
  )
  private val spireDone = chimeDone.copy(summited = true, crown = QuestStage.COMPLETE, solariusSlain = true)

  private fun engine(h: HeroState): GameEngine = GameEngine(h, seed = 11L, championOdds = ChampionOdds.NONE, wandererChance = 0f)
  private fun pilgrim(act4: Act4State = Act4State(), act3: Act3State = spireDone, level: Int = 44) =
    hero(level = level).copy(act2 = deepDone, act3 = act3, act4 = act4).let { it.copy(story = it.story.copy(crownReforged = true)) }.attune(Waystone.SUNSTONE_APPROACH)
  private fun GameEngine.tick(seconds: Float) = repeat((seconds / dt).toInt()) { update(dt, Vec2.ZERO, false) }
  private fun GameEngine.fell(e: Enemy) = damageEnemy(e, Hit(1e7f, false), lifeOnHit = false)
  private fun GameEngine.clear(keep: Enemy? = null) = enemies.forEach { if (it !== keep) { it.hp = 0f; it.state = AiState.DEAD; it.respawnTimer = Float.POSITIVE_INFINITY } }

  // ============================================================== 1. Level 50

  @Test fun everyLevelToFiftyPaysOnePassivePoint() {
    assertEquals(50, Progression.MAX_LEVEL)
    assertEquals("Levels to 40 cost what they did", listOf(17_980, 31_980), listOf(29, 39).map { Progression.xpToNext(it) })
    (1..49).map { Progression.xpToNext(it) }.zipWithNext { a, b -> assertTrue("$a $b", b > a) }
    for (l in 40..50) assertEquals("Lv $l", l - 1, hero(level = l).unspentPoints)
    // From 40 on, through the engine: ten more levels, ten more points, and then no more.
    val g = plainEngine(hero(level = 40))
    for (l in 41..50) {
      g.gainXp(Progression.xpToNext(g.hero.level) - g.hero.xp)
      assertEquals(l, g.hero.level)
      assertEquals(l - 1, g.hero.unspentPoints)
    }
    g.gainXp(10_000_000)
    assertEquals(50, g.hero.level)
  }

  @Test fun fortyNinePointsFitTheWebAndAreSaved() {
    var h = StarterKit.newHero(HeroProfile.create("Wren", HeroClass.PALADIN)).copy(level = 50)
    repeat(49) { h = PassiveTree.nodes.firstNotNullOf { n -> h.allocate(n.id) } }
    assertEquals(0, h.unspentPoints)
    assertTrue(PassiveTree.nodes.none { h.allocate(it.id) != null })
    val back = SaveCodec.decode(SaveCodec.encode(h))!!
    assertEquals(50 to 49, back.level to back.pointsSpent)
    assertEquals(h.passives, back.passives)
  }

  // ============================================================== 2. iLvl 41–50

  @Test fun gearKeepsGrowingToItemLevelFifty() {
    assertEquals("as it was", 1.40f, LootGenerator.sunstoneScale(40), 1e-4f)
    assertEquals(1.80f, LootGenerator.sunstoneScale(50), 1e-4f)
    assertEquals("and no further", 1.80f, LootGenerator.sunstoneScale(60), 1e-4f)
    for (type in AffixType.entries) (40..50).map { LootGenerator.affixRange(type, it, Rarity.RARE) }.zipWithNext { a, b -> assertTrue("$type $a $b", b.first >= a.first && b.last >= a.last) }
    for (type in listOf(AffixType.MAX_HP, AffixType.ARMOUR, AffixType.FLAT_DAMAGE)) assertTrue("$type", LootGenerator.affixRange(type, 50, Rarity.RARE).last > LootGenerator.affixRange(type, 40, Rarity.RARE).last * 1.15f)
    val r = Random(5)
    for (t in listOf(EnemyType.STARFALL_STARGAZER, EnemyType.STAR_SEER_AELIRA)) assertTrue(List(400) { GameEngine.lootLevel(t, r) }.all { it in 41..44 })
  }

  @Test fun wandsStavesAndTomesClimbOnToo() {
    assertEquals(74, CasterGear.spellPower(40))
    assertEquals(84, CasterGear.spellPower(50))
    for (name in LootGenerator.BASES.filter { it.caster }.map { it.name }) {
      val b = LootGenerator.base(name)!!
      assertTrue(name, b.implicit(50).spellPowerPct > b.implicit(40).spellPowerPct)
    }
  }

  @Test fun uniquesReachItemLevelFifty() {
    val g = LootGenerator(Random(3)).also { it.ceiling = LootGenerator.STARFALL_ITEM_LEVEL }
    val tops = HashMap<String, Int>()
    repeat(4000) { g.roll(itemLevel = 50, minRarity = Rarity.RELIC, magicFind = 300).let { i -> if (i.unique != null) tops[i.name] = maxOf(tops[i.name] ?: 0, i.itemLevel) } }
    assertTrue("$tops", tops.size >= 5 && tops.values.count { it == 50 } >= 4)
    assertTrue(tops.values.all { it <= 50 })
  }

  @Test fun orbsWorkOnAnItemLevelFiftyRare() {
    val g = LootGenerator(Random(9)).also { it.ceiling = 50 }
    val rare = generateSequence { g.roll(itemLevel = 50, minRarity = Rarity.RARE, magicFind = 0) }.first { it.rarity == Rarity.RARE && it.unique == null }
    assertEquals(50, rare.itemLevel)
    val made = List(60) { OrbCrafting.apply(CraftOrb.CHAOS, rare, g) }
    assertTrue(made.all { it.itemLevel == 50 })
  }

  @Test fun theCeilingRisesWithActFour() {
    assertEquals(40, pilgrim(act3 = spireDone.copy(crown = QuestStage.READY_TO_TURN_IN)).itemCeiling)
    assertEquals("Quest XII handed in", 50, pilgrim().itemCeiling)
    assertEquals("or the bridge crossed", 50, pilgrim(Act4State(entered = true), spireDone.copy(crown = QuestStage.ACTIVE)).itemCeiling)
  }

  // ============================================================== 3. Tiers 13–15

  @Test fun theLadderRunsToTierFifteen() {
    assertEquals(5..15, RiftCrests.TIERS)
    assertEquals(listOf(40, 44, 47, 50), (12..15).map { RiftCrests.itemLevel(it) })
    assertEquals(listOf(40, 44, 47, 50), (12..15).map { Rifts.monsterLevel(it) })
    assertEquals(listOf(31, 41, 41, 41), (12..15).map { Rifts.itemFloor(it, 50) })
    assertEquals("held to the hero's ceiling", 40, Rifts.itemLevel(15, 40))
    assertEquals(3, (13..15).map { SpriteId.crest(it) }.toSet().size)
    assertEquals(SpriteId.CREST_TIER15, SpriteId.crest(15))
  }

  @Test fun theirCrestsWaitForQuestTwelve() {
    for (tier in 13..15) {
      val crest = RiftCrests.of(tier, emptyList(), tier.toLong())
      val early = pilgrim(act3 = spireDone.copy(crown = QuestStage.READY_TO_TURN_IN)).copy(rift = pilgrim().rift.copy(highestTier = 12), bag = listOf(crest))
      assertTrue("$tier", "Act IV" in Rifts.crestBlocker(early, crest, false).orEmpty())
      assertNull("$tier", Rifts.crestBlocker(pilgrim().copy(rift = early.rift, bag = listOf(crest)), crest, false))
      assertFalse("$tier", "Act IV" in Rifts.crestBlocker(pilgrim().copy(rift = early.rift, bag = listOf(crest)), crest, false).orEmpty())
    }
    val r = Random(4)
    val field = List(900) { RiftCrests.sanctumTier(r) }.groupingBy { it }.eachCount()
    val hers = List(900) { RiftCrests.aeliraTier(r) }.groupingBy { it }.eachCount()
    assertEquals(setOf(13, 14, 15), field.keys)
    assertEquals(setOf(13, 14, 15), hers.keys)
    assertTrue("hers run higher", hers.getValue(15) > field.getValue(15))
  }

  @Test fun aHeroCanGetToFifty() {
    val h = pilgrim().copy(rift = pilgrim().rift.copy(highestTier = 12))
    val g = GameEngine(h, seed = 11L, championOdds = ChampionOdds.NONE, wandererChance = 0f)
    g.placeHero(g.world.npcs.first { it.kind == NpcKind.RIFT_STONE }.pos + Vec2(0f, 1f))
    g.offerRift(13)
    assertTrue(g.openRift())
    val foes = g.enemies.filter { it.rift && it.alive }
    val paid = foes.sumOf { g.killXp(it) }
    val need = (44..49).sumOf { Progression.xpToNext(it) }.toFloat()
    val rifts = need / paid
    val clears = need / g.starfallKeepers().sumOf { g.killXp(it) }
    println("A Tier 13 Rift: ${foes.size} foes of Lv ${foes.first().level}, $paid XP; Level 44 to 50 is $rifts of them, or $clears clears of the Sanctum")
    assertTrue(foes.all { it.level >= 44 })
    assertTrue("$rifts", rifts in 20f..75f && clears in 8f..20f)
  }

  // ============================================================== 4. The way in, and the place

  @Test fun theLiftWakesWhenSolariusFalls() {
    val shut = engine(pilgrim(act3 = chimeDone.summit()))
    shut.placeHero(shut.world.starfallReturn)
    assertFalse(shut.enterStarfall())
    assertEquals(Zone.SUNSTONE_SUMMIT, shut.zone)
    shut.fell(shut.solarius)
    assertTrue("she need not wait for the hand-in", shut.enterStarfall())

    val g = engine(pilgrim(level = 41))
    g.placeHero(g.world.starfallReturn)
    val lift = g.world.npcs.single { it.kind == NpcKind.STARLIGHT_LIFT }
    assertTrue(g.world.atRest(lift.pos) && g.world.walkable(g.world.summitArrival, g.world.starfallReturn))
    assertTrue(g.enterStarfall())
    g.tick(0.05f)
    assertEquals(Zone.STARFALL_SANCTUM, g.zone)
    assertTrue(g.inHaven && g.hero.act4.entered && Waystone.STARFALL_SANCTUM in g.hero.waystones)
    assertEquals(1, g.events.filterIsInstance<GameEvent.WaystoneAttuned>().size)
    assertEquals(ActTab.ACT_IV, g.zone.actTab)
    assertEquals(41..44, g.zone.levels)
    // And there by stone from Oakhaven.
    val home = engine(g.hero.copy(resumeAt = Waystone.OAKHAVEN))
    home.placeHero(home.world.npcs.first { it.waystone == Waystone.OAKHAVEN }.pos + Vec2(0f, 1f))
    assertTrue(home.travel(Waystone.STARFALL_SANCTUM))
    assertEquals(Zone.STARFALL_SANCTUM, home.zone)
  }

  @Test fun everythingInTheSanctumCanBeReachedOnFoot() {
    val w = World()
    val all = StarfallSanctum.CAMPS.map { it.second } + StarfallSanctum.WELLS + StarfallSanctum.AELIRA + StarfallSanctum.EXIT + StarfallSanctum.VESPER + StarfallSanctum.WAYSTONE + (StarfallSanctum.STAR_ROAD + Vec2(0f, 1.4f))
    for (p in all) assertTrue("$p", !w.isSolidAt(w.starfall(p)) && w.walkable(w.starfallArrival, w.resolve(w.starfall(p) + Vec2(0f, 0.9f), 0.35f)))
    for ((t, p) in StarfallSanctum.CAMPS) assertTrue("$t at $p", p.dist(StarfallSanctum.ARRIVAL) > t.aggroRange && !w.inLee(w.starfall(p)) && !w.onDais(w.starfall(p)))
    for (p in StarfallSanctum.WELLS) assertTrue("no well by the fire, nor in her fight", !w.inLee(w.starfall(p)) && !w.onDais(w.starfall(p)))
    val folk = w.npcs.filter { w.zoneAt(it.pos) == Zone.STARFALL_SANCTUM && it.kind != NpcKind.STAR_ROAD }
    for (a in folk) for (b in folk) if (a !== b) assertTrue("${a.kind} ${b.kind}", a.pos.dist(b.pos) > 3.5f)
  }

  @Test fun itsKeepersAreItsOwnLevelAndHaveTheirPages() {
    val g = engine(pilgrim(Act4State(entered = true)))
    assertTrue(g.starfallKeepers().all { it.level in 41..44 && !it.inCellar && it.hp == it.maxHp })
    assertEquals(setOf(EnemyType.STARFALL_STARGAZER, EnemyType.VOID_OWL_KNIGHT, EnemyType.ASTRAL_GOLEM, EnemyType.STAR_SEER_AELIRA), g.starfallKeepers().map { it.type }.toSet())
    for (t in g.starfallKeepers().map { it.type }.toSet()) assertNotNull("$t", Bestiary.entries.firstOrNull { it.type == t })
    assertTrue(g.areaUnlocked(ResetArea.SANCTUM))
    assertEquals(ResetArea.SANCTUM, GameEngine.resetAreaOf(Zone.STARFALL_SANCTUM))
  }

  @Test fun aHeroWakesByVespersFire() {
    val g = engine(pilgrim(Act4State(entered = true)))
    g.placeHero(g.world.starfall(Vec2(48f, 61f)))
    g.clear()
    g.tick(0.1f)
    assertEquals(Waystone.STARFALL_SANCTUM, g.hero.resumeAt)
    g.hurtHero(1e9f, null)
    g.tick(GameEngine.RESPAWN_DELAY + 0.2f)
    assertTrue(g.world.inLee(g.pos))
    assertTrue(engine(SaveCodec.decode(SaveCodec.encode(g.hero))!!).let { it.world.inLee(it.pos) })
  }

  @Test fun anAstralWellGathersThenBursts() {
    val g = engine(pilgrim(Act4State(entered = true)))
    g.clear()
    val at = g.world.starfall(StarfallSanctum.WELLS[0])
    g.placeHero(at)
    var warned = 0f
    var h: Hazard? = null
    repeat((StarfallSanctum.WELL_PERIOD * 1.5f / dt).toInt()) {
      g.hp = g.stats.maxHp.toFloat()
      g.update(dt, Vec2.ZERO, false)
      g.hazards.firstOrNull { it.kind == HazardKind.ASTRAL_WELL && it.pos.dist(at) < 0.01f }?.let { w ->
        h = w
        if (w.age < w.fuse - dt) { warned = w.age; assertEquals("not before it bursts", g.stats.maxHp.toFloat(), g.hp, 0.01f) } else if (g.hp < g.stats.maxHp) return@repeat
      }
    }
    assertNotNull(h)
    assertTrue(warned > 1.3f)
    // Two paces and a bit is enough, and there is the time for it.
    assertTrue((StarfallSanctum.WELL_RADIUS + GameEngine.HERO_RADIUS) / 3.4f < StarfallSanctum.WELL_FUSE - 0.5f)
    // The fire's corner has none.
    g.placeHero(g.world.starfallArrival)
    g.hazards.clear()
    val full = g.stats.maxHp.toFloat()
    g.hp = full
    g.tick(8f)
    assertEquals(full, g.hp, 0.5f)
  }

  // ============================================================== 5. Its creatures

  private fun meet(type: EnemyType, off: Vec2): Pair<GameEngine, Enemy> {
    val g = engine(pilgrim(Act4State(entered = true)))
    val e = g.starfallKeepers().first { it.type == type }
    g.clear(keep = e)
    g.placeHero(g.world.starfall(Vec2(47f, 90f)))
    e.pos = g.pos + off
    e.state = AiState.CHASE
    return g to e
  }

  @Test fun aCorneredStargazerBlinksAwayInSight() {
    val (g, e) = meet(EnemyType.STARFALL_STARGAZER, Vec2(1.5f, 0f))
    val from = e.pos
    g.update(dt, Vec2.ZERO, false)
    assertTrue(e.veiled)
    repeat(40) { g.hp = g.stats.maxHp.toFloat(); g.update(dt, Vec2.ZERO, false) }
    assertFalse(e.veiled)
    assertTrue(e.pos.dist(from) > 2.4f && e.pos.dist(g.pos) > Enemy.CORNERED && g.world.walkable(from, e.pos) && !g.world.inLee(e.pos))
    // It cannot at once again, and from there it shoots.
    var shot = false
    repeat(240) { g.hp = g.stats.maxHp.toFloat(); g.update(dt, Vec2.ZERO, false); shot = shot || g.projectiles.any { it.kind == ProjectileKind.ASTRAL_BOLT } }
    assertTrue(shot)
  }

  @Test fun theGolemsQuakeIsToldAndCanBeLeft() {
    val (g, e) = meet(EnemyType.ASTRAL_GOLEM, Vec2(2f, 0f))
    var t: Telegraph? = null
    for (i in 0 until 600) { g.hp = g.stats.maxHp.toFloat(); g.update(dt, Vec2.ZERO, false); if (e.pendingAttack == AttackKind.STAR_QUAKE && e.state == AiState.WINDUP) { t = e.telegraph(); break } }
    assertEquals(Enemy.QUAKE_RADIUS, (t as Telegraph.Circle).radius, 1e-4f)
    assertEquals(Enemy.QUAKE_WINDUP, e.windupTotal(), 1e-4f)
    g.placeHero(e.pos + Vec2(Enemy.QUAKE_RADIUS + 1.2f, 0f))
    g.hp = g.stats.maxHp.toFloat()
    g.tick(Enemy.QUAKE_WINDUP + 0.1f)
    assertEquals(g.stats.maxHp.toFloat(), g.hp, 0.5f)
  }

  // ============================================================== 6. Star-Seer Aelira

  /** Alone with her, the hero unkillable, she held at [health]: every attack she winds up in [seconds]. */
  private fun duel(health: Float, seconds: Float, off: Vec2 = Vec2(0f, 6.5f), at: (GameEngine) -> Unit = {}): List<AttackKind> {
    val g = engine(pilgrim(Act4State(entered = true)))
    val s = g.aelira
    g.clear(keep = s)
    g.placeHero(g.world.starfall(StarfallSanctum.AELIRA) + off)
    val seen = ArrayList<AttackKind>()
    var was = false
    repeat((seconds / dt).toInt()) {
      g.hp = g.stats.maxHp.toFloat()
      s.hp = s.maxHp * health
      g.update(dt, Vec2.ZERO, false)
      val now = s.state == AiState.WINDUP
      if (now && !was) seen += s.pendingAttack!!
      was = now
      at(g)
    }
    return seen
  }

  @Test fun sheCallsStarsAndSweepsAndFromHalfHealthBurnsTheRing() {
    val fresh = duel(1f, 16f)
    assertEquals(AttackKind.METEOR_CALL, fresh.first())
    assertTrue("$fresh", AttackKind.CRESCENT_SWEEP in fresh && AttackKind.ASTRAL_NOVA !in fresh)
    val hurt = duel(0.45f, 16f)
    assertEquals("$hurt", AttackKind.ASTRAL_NOVA, hurt.first { it != AttackKind.METEOR_CALL })
    assertTrue("$hurt", hurt.toSet().size == 3)
    assertTrue("faster too: ${hurt.size} against ${fresh.size}", hurt.size > fresh.size)
  }

  @Test fun threeStarsFallOneAfterAnother() {
    var call: List<Hazard>? = null
    duel(1f, 5f) { g -> g.hazards.filter { it.kind == HazardKind.STARFALL }.let { if (call == null && it.isNotEmpty()) call = it } }
    val stars = call!!
    assertEquals(AeliraFight.METEORS, stars.size)
    assertEquals(listOf(1.15f, 1.55f, 1.95f), stars.map { it.fuse }.map { (it * 100).toInt() / 100f })
    assertEquals(3, stars.map { it.pos }.toSet().size)
    var late: List<Hazard>? = null
    duel(0.45f, 8f) { g -> g.hazards.filter { it.kind == HazardKind.STARFALL }.let { if (late == null && it.isNotEmpty()) late = it } }
    for ((a, b) in stars.zip(late!!)) assertTrue("the cadence quickens", b.fuse < a.fuse * 0.8f)
    // The first can be walked out of even then.
    assertTrue((AeliraFight.METEOR_RADIUS + GameEngine.HERO_RADIUS) / 3.4f < AeliraFight.fuse(0, true) + 0.05f)
  }

  @Test fun theNovaIsSafeCloseAndFar() {
    assertFalse(AeliraFight.ringStrikes(2.5f))
    assertTrue(AeliraFight.ringStrikes(5f))
    assertFalse(AeliraFight.ringStrikes(8.8f))
    var ring: Telegraph.Ring? = null
    var arc: Telegraph.Arc? = null
    duel(0.45f, 12f) { g -> when (val t = g.aelira.telegraph()) { is Telegraph.Ring -> ring = t; is Telegraph.Arc -> arc = t; else -> Unit } }
    assertEquals(AeliraFight.RING_INNER to AeliraFight.RING_OUTER, ring!!.inner to ring.outer)
    assertEquals(AeliraFight.SWEEP_RADIUS, arc!!.radius, 1e-4f)
  }

  @Test fun offHerDaisThereIsNoFightAndSheIsWholeAgain() {
    val g = engine(pilgrim(Act4State(entered = true)))
    val s = g.aelira
    g.clear(keep = s)
    g.placeHero(g.world.starfall(StarfallSanctum.AELIRA) + Vec2(0f, 5f))
    g.tick(0.5f)
    assertTrue(s.awake)
    s.hp = s.maxHp * 0.3f
    g.tick(0.1f)
    assertEquals(2, s.phaseSeen)
    g.placeHero(g.world.starfall(Vec2(48f, 47f)))
    g.tick(0.1f)
    assertEquals(s.maxHp, s.hp, 0.5f)
    assertEquals(AiState.IDLE, s.state)
    assertTrue(s.phaseSeen < 2 && g.hazards.none { it.kind == HazardKind.STARFALL })
  }

  @Test fun herFourPosesAreSlicedAndOfOneSize() {
    val poses = AeliraPose.entries.map { SpriteId.boss(it) }
    assertEquals(4, poses.toSet().size)
    val root = generateSequence(File(".").absoluteFile) { it.parentFile }.first { File(it, "raw_sprites").exists() }
    val drawables = File(root, "shared/src/commonMain/composeResources/drawable")
    assertEquals(4, poses.map { File(drawables, "${it.base}.webp").readBytes().toList() }.toSet().size)
    val scale = poses.map { it.heightTiles / SpriteManifest.frames.getValue(it.base).bodyHeight }
    for (s in scale) assertEquals(scale.first(), s, scale.first() * 0.01f)
    assertTrue(File(root, "raw_sprites/sheet_aelira.png").exists() && "\"sheet_aelira\": (2, 2" in File(root, "tools/slice_sprites.py").readText())
    assertEquals(SpriteId.AELIRA, CreatureArt.of(EnemyType.STAR_SEER_AELIRA).sprite)
    assertEquals(AeliraPose.IDLE, BossPose.resting(EnemyType.STAR_SEER_AELIRA))
  }

  @Test fun sheChangesPoseWithHerFightAndOneMeltsIntoTheNext() {
    val wanted = mapOf(AttackKind.CRESCENT_SWEEP to AeliraPose.SWEEP, AttackKind.METEOR_CALL to AeliraPose.CHANNEL, AttackKind.ASTRAL_NOVA to AeliraPose.CHANNEL)
    val seen = HashSet<BossPose>()
    var melting = false
    for (health in listOf(1f, 0.45f)) duel(health, 14f) { g ->
      val s = g.aelira
      if (s.state == AiState.WINDUP) assertEquals("${s.pendingAttack}", wanted.getValue(s.pendingAttack!!), s.poses.now)
      if (s.poses.blend in 0.05f..0.95f && s.poses.before != s.poses.now) melting = true
      seen += s.poses.now
      assertEquals(SpriteId.boss(s.poses.now), CreatureArt.of(s).sprite)
    }
    assertEquals(AeliraPose.entries.toSet<BossPose>(), seen)
    assertTrue(melting)
  }

  // ============================================================== 7. Quest XIII

  @Test fun fragmentsOfTheFallenStarFromFirstWordToReward() {
    assertFalse("only beside the stone", engine(pilgrim()).acceptFragments())
    val g = engine(pilgrim())
    g.placeHero(g.world.starfallReturn)
    assertTrue(g.enterStarfall())
    assertTrue("Aelira" in g.hero.act4.vesperDialogue("Wren"))
    assertTrue(g.acceptFragments())
    assertNull(g.turnInFragments())
    g.placeHero(g.world.starfall(StarfallSanctum.AELIRA) + Vec2(0f, 5f))
    g.tick(0.05f)
    g.fell(g.aelira)
    assertEquals(QuestStage.READY_TO_TURN_IN, g.hero.act4.fragments)
    assertTrue("her first fall leaves a Crest", g.drops.any { it.item?.crest?.tier in 13..15 })
    val gold = g.hero.gold
    val reward = g.turnInFragments()!!
    assertTrue(reward.rarity >= Rarity.RARE)
    if (reward.unique == null) assertEquals(44, reward.itemLevel)
    assertEquals(gold + Act4State.FRAGMENTS_GOLD, g.hero.gold)
    assertTrue(g.hero.act4.sanctumCleared)
    assertNull("once", g.turnInFragments())
    assertEquals(g.hero.act4, SaveCodec.decode(SaveCodec.encode(g.hero))!!.act4)
  }

  @Test fun sheMayFallEarlyAndOlderSavesLoad() {
    assertEquals(QuestStage.READY_TO_TURN_IN, Act4State(entered = true).aeliraFell().acceptFragments().fragments)
    val old = SaveCodec.encode(pilgrim()).lines().filterNot { it.startsWith("act4=") }.joinToString("\n")
    assertEquals(Act4State(), SaveCodec.decode(old)!!.act4)
    assertEquals(Act4State(), Act4State.decode("rubbish"))
  }
}
