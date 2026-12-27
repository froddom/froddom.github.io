package com.example.froddom

import com.example.froddom.domain.Act2State
import com.example.froddom.domain.Act3State
import com.example.froddom.domain.ActPacing
import com.example.froddom.domain.ActTab
import com.example.froddom.domain.AffixType
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.Progression
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.ResetArea
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.Slot
import com.example.froddom.domain.Waystone
import com.example.froddom.engine.AiState
import com.example.froddom.engine.AttackKind
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.Deepdelve
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.GameEvent
import com.example.froddom.engine.Hit
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.ProjectileKind
import com.example.froddom.engine.SpireGround
import com.example.froddom.engine.SunstoneApproach
import com.example.froddom.engine.Telegraph
import com.example.froddom.engine.TrackKind
import com.example.froddom.engine.TrackTrap
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import java.io.File
import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 60: level cap 40, iLvl 31–34, the Smooth-Patrolling Track Traps, Act III's Sunstone Approach and Quest X, and waking in the right Act's hub. */
class Session60Test {
  private val root: File = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "gradle.properties").exists() && File(it, "shared").isDirectory }
  private val dt = 0.05f

  private val deepDone = Act2State(
    descentOpen = true, introSeen = true, lantern = QuestStage.COMPLETE, ambushes = 3, galleries = QuestStage.COMPLETE, geodes = 3, kragSlain = true, vesperaSlain = true,
  )
  private fun engine(h: HeroState): GameEngine = GameEngine(h, seed = 11L, championOdds = ChampionOdds.NONE, wandererChance = 0f)
  private fun victor(level: Int = 31) = hero(level = level).copy(act2 = deepDone)
  private fun ascended(level: Int = 32) = victor(level).copy(act3 = Act3State(ascended = true))
  private fun GameEngine.tick(n: Int = 1, move: Vec2 = Vec2.ZERO) = repeat(n) { update(dt, move, false) }
  private fun GameEngine.toasts() = events.filterIsInstance<GameEvent.Toast>().map { it.text }
  private fun GameEngine.fell(e: Enemy) = damageEnemy(e, Hit(1e7f, false), lifeOnHit = false)
  private fun GameEngine.clearGarrison(keep: EnemyType? = null) = garrison().forEach { if (it.type != keep) { it.hp = 0f; it.state = AiState.DEAD; it.respawnTimer = Float.POSITIVE_INFINITY } }

  // ---- 1. Level 40 and iLvl 31–34 ----

  @Test fun everyLevelToFortyPaysItsPoint() {
    assertTrue(Progression.MAX_LEVEL >= 40) // 50 since Session 69
    for (l in 30 until 40) assertTrue("Lv $l", Progression.xpToNext(l) > Progression.xpToNext(l - 1))
    // No jump at the old cap: each step costs a few percent more than the last.
    for (l in 28 until 40) assertTrue("Lv $l", Progression.xpToNext(l).toFloat() / Progression.xpToNext(l - 1) < 1.08f)
    val g = engine(ascended(30))
    val before = g.hero.unspentPoints
    val need = (30 until 40).sumOf { Progression.xpToNext(it) }
    g.gainXp(need)
    assertEquals(40, g.hero.level)
    assertEquals(before + 10, g.hero.unspentPoints)
    assertEquals(40, SaveCodec.decode(SaveCodec.encode(g.hero))!!.level)
  }

  @Test fun actThreeGearIsAGenuineStepUp() {
    for (type in AffixType.entries) {
      val ranges = (28..34).map { LootGenerator.affixRange(type, it, Rarity.RARE) }
      ranges.zipWithNext { a, b -> assertTrue("$type $a $b", b.first >= a.first && b.last >= a.last) }
    }
    for (type in listOf(AffixType.MAX_HP, AffixType.ARMOUR)) {
      fun mid(l: Int) = LootGenerator.affixRange(type, l, Rarity.RARE).let { (it.first + it.last) / 2f }
      assertTrue("$type: ${mid(30)} to ${mid(34)}", mid(34) / mid(30) > 1.2f)
    }
    // Nothing at or under iLvl 30 has changed.
    assertEquals(1f, LootGenerator.sunstoneScale(30), 0f)
    assertEquals(1.16f, LootGenerator.sunstoneScale(34), 1e-4f)
    val r = Random(5)
    repeat(300) { assertTrue(GameEngine.lootLevel(EnemyType.SUN_FALCONER, r) in 31..34) }
  }

  @Test fun theCeilingRisesWithTheAscent() {
    assertEquals(30, victor().itemCeiling)
    assertEquals(34, ascended().itemCeiling)
    val g = engine(ascended())
    g.clearGarrison(keep = EnemyType.GATE_CAPTAIN)
    g.fell(g.gateCaptain)
    val gear = g.drops.mapNotNull { it.item }.filter { it.slot in Slot.GEAR && it.unique == null }
    assertTrue(gear.isNotEmpty())
    gear.forEach { assertTrue("${it.name} iLvl ${it.itemLevel}", it.itemLevel in 31..34) }
  }

  // ---- 2. Smooth-Patrolling Track Traps ----

  @Test fun trackTrapsGlideAndPendulumsSwingBetweenTheirEnds() {
    for (t in World(3).tracks) {
      val step = 1f / 60f
      var prev = t.posAt(0f)
      var near = Float.MAX_VALUE
      var far = 0f
      var i = 1
      while (i * step < t.period * 2.2f) {
        val p = t.posAt(i * step)
        // Never faster than its pace; a pendulum (Session 88) is half pi times that at the bottom of its swing.
        assertTrue(p.dist(prev) <= t.speed * (if (t.kind == TrackKind.SUN_PENDULUM) 1.5709f else 1f) * step + 1e-3f)
        assertTrue("on its track", abs(p.dist(t.from) + p.dist(t.to) - t.length) < 1e-2f)
        near = minOf(near, p.dist(t.from))
        far = maxOf(far, p.dist(t.from))
        prev = p
        i++
      }
      assertTrue("reaches both ends", near < 0.08f && far > t.length - 0.08f)
      assertTrue("comes round again", t.posAt(1.3f).dist(t.posAt(1.3f + t.period)) < 0.01f)
    }
  }

  @Test fun sawbladesRunInActTwoAndPendulumsSwingInActThreeAllOnOpenFloor() {
    val w = World(3)
    assertEquals(setOf(Zone.PETRIFIED_VAULTS, Zone.CRYSTAL_GALLERIES, Zone.RUNESAW_HALLS), w.tracks.filter { it.kind == TrackKind.DWARVEN_SAWBLADE }.map { w.zoneAt(it.center) }.toSet())
    assertEquals(setOf(Zone.SUNSTONE_APPROACH, Zone.CLOCKWORK_BELFRY, Zone.GILDED_MEWS, Zone.SUNSTONE_SUMMIT), w.tracks.filter { it.kind == TrackKind.SUN_PENDULUM }.map { w.zoneAt(it.center) }.toSet())
    for (t in w.tracks) {
      for (k in 0..20) {
        val p = t.from + (t.to - t.from) * (k / 20f)
        assertFalse("${t.kind} $p", w.isSolidAt(p))
        assertTrue("${t.kind} $p runs through a prop", w.fixedObstacles.none { it.pos.dist(p) < it.radius + 0.5f })
      }
      assertTrue("clear of doors and stones", w.fixedNpcs.none { it.pos.dist(t.center) < 2f })
      assertFalse(w.inOutpost(t.from) || w.inOutpost(t.to))
    }
  }

  @Test fun aTrackTrapStrikesOnceAndThrowsTheHeroOffItsTrack() {
    for (kind in TrackKind.entries - TrackKind.GEODE_WHEEL) { // Session 88: no wheel is laid any more
      val g = engine(ascended())
      g.enemies.forEach { it.hp = 0f; it.state = AiState.DEAD; it.respawnTimer = Float.POSITIVE_INFINITY }
      val t = g.world.tracks.first { it.kind == kind }
      val side = Vec2(-t.dir.y, t.dir.x)
      g.placeHero(t.center + side * 0.3f)
      val full = g.hp
      var n = 0
      while (g.hp == full) { assertTrue("never struck", n++ < 200); g.tick() }
      val blow = full - g.hp
      assertTrue("$kind dealt $blow", blow > 0f)
      g.tick(20)
      assertTrue("$kind threw them clear", g.pos.dist(t.center) > kind.radius + GameEngine.HERO_RADIUS)
      assertFalse(g.world.isSolidAt(g.pos))
      if (kind == TrackKind.SUN_PENDULUM) assertTrue("it burns", full - g.hp > blow) else assertFalse(g.burning)
      g.tick(60)
      val rested = g.hp
      g.tick((t.period / dt).toInt() + 5)
      assertTrue("$kind struck again where it threw them", g.hp >= rested)
    }
  }

  @Test fun aDashCannotCarryTheHeroThroughAMovingBlade() {
    val t = TrackTrap(TrackKind.GEODE_WHEEL, Vec2(0f, 0f), Vec2(6f, 0f), 25)
    val at = t.posAt(0.5f)
    assertTrue(t.strikes(at - Vec2(0f, 2f), at + Vec2(0f, 2f), 0.4f, 0.5f, 0.016f))
    assertFalse(t.strikes(at + Vec2(3f, -2f), at + Vec2(3f, 2f), 0.4f, 0.5f, 0.016f))
  }

  /** Every pendulum's crossing can be walked: a hero who sets off as it passes gets over untouched. */
  @Test fun everyTrackCanBeCrossedOnFootWithTiming() {
    for (t in World(3).tracks) {
      val side = Vec2(-t.dir.y, t.dir.x)
      val clear = t.kind.radius + GameEngine.HERO_RADIUS + 0.1f
      val ok = (0 until 60).any { s ->
        val start = s * t.period / 60f
        listOf(0f, 0.5f, 1f).any { lane ->
          val foot = t.from + (t.to - t.from) * lane
          val walk = 3.4f
          (0..(2 * clear / walk / 0.02f).toInt()).none { k ->
            val at = foot + side * (-clear + walk * k * 0.02f)
            t.posAt(start + k * 0.02f).dist(at) <= t.kind.radius + GameEngine.HERO_RADIUS
          }
        }
      }
      assertTrue("${t.kind} at ${t.center}", ok)
    }
  }

  // ---- 3. The lift, two ways ----

  @Test fun theLiftIsSealedUntilVesperaFallsAndNeverMovesUnasked() {
    val g = engine(hero(level = 30).copy(act2 = deepDone.copy(vesperaSlain = false)))
    g.placeHero(g.world.liftReturn)
    g.interact()
    assertTrue(g.toasts().toString(), Act3State.LIFT_SEALED in g.toasts())
    assertFalse(g.ascendLift())
    assertEquals(Zone.DEEPDELVE_HOLD, g.zone)

    val v = engine(victor())
    v.placeHero(v.world.liftReturn)
    v.events.clear()
    v.interact()
    assertEquals(GameEvent.OpenNpc(NpcKind.SUNSTONE_LIFT), v.events.filterIsInstance<GameEvent.OpenNpc>().single())
    v.tick(40)
    assertEquals("asking moves nobody", Zone.DEEPDELVE_HOLD, v.zone)
    assertFalse(v.hero.act3.ascended)
    assertEquals("Ascend to The Sunstone Approach? (Act III · Recommended Lv 31+)", Act3State.LIFT_PROMPT)
  }

  @Test fun vesperasFallLeavesTheHeroWhereTheyStand() {
    val g = engine(hero(level = 30).copy(act2 = deepDone.copy(vesperaSlain = false, mycelium = QuestStage.COMPLETE, valveMask = 7, vaults = QuestStage.COMPLETE, sealMask = 7, throne = QuestStage.ACTIVE, tendrils = 3)))
    g.placeHero(g.world.throne(Deepdelve.VESPERA_HOME) + Vec2(0f, 4f))
    g.fell(g.vespera)
    g.tick(60)
    assertEquals(Zone.HOLLOW_THRONE, g.zone)
    assertFalse(g.hero.act3.ascended)
    assertTrue(Act3State.liftOpen(g.hero))
    assertTrue(g.hero.act2.pipDialogue("Tibb"), "Sunstone Lift" in g.hero.act2.pipDialogue("Tibb"))
    assertTrue("Sunstone Lift" in g.hero.act2.turnInThrone().pipDialogue("Tibb"))
  }

  @Test fun travelIsTwoWayFromTheFirstMoment() {
    val g = engine(victor())
    g.placeHero(g.world.liftReturn)
    assertTrue(g.ascendLift())
    assertEquals(Zone.SUNSTONE_APPROACH, g.zone)
    assertTrue(g.inHaven)
    assertTrue(Waystone.SUNSTONE_APPROACH in g.hero.waystones)
    assertTrue(g.areaUnlocked(ResetArea.APPROACH))
    // Down by the lift, up by the waystone, and back by the waystone.
    g.placeHero(g.world.spire(SunstoneApproach.LIFT) + Vec2(1f, 0f))
    g.interact()
    assertEquals(Zone.DEEPDELVE_HOLD, g.zone)
    assertTrue(g.world.hold(Deepdelve.SUN_LIFT).dist(g.pos) < 3f)
    g.placeHero(g.world.waystoneArrival(Waystone.DEEPDELVE))
    g.tick()
    assertTrue(g.travel(Waystone.SUNSTONE_APPROACH))
    assertTrue(g.world.inOutpost(g.pos))
    assertTrue(g.travel(Waystone.DEEPDELVE))
    assertEquals(Zone.DEEPDELVE_HOLD, g.zone)
    assertEquals(listOf(Waystone.SUNSTONE_APPROACH, Waystone.CLOCKWORK_BELFRY, Waystone.GILDED_MEWS, Waystone.SPIRE_SUMMIT), Waystone.inTab(ActTab.ACT_III))
  }

  // ---- The Sunstone Approach ----

  @Test fun everythingInTheApproachCanBeReachedOnFoot() {
    val w = World(3)
    val from = w.spireArrival
    for (n in w.fixedNpcs) if (w.zoneAt(n.pos) == Zone.SUNSTONE_APPROACH) assertTrue("${n.kind}", w.walkable(from, n.pos))
    for ((t, p) in SunstoneApproach.CAMPS) assertTrue("$t at $p", w.walkable(from, w.spire(p)) && w.resolve(w.spire(p), t.radius).dist(w.spire(p)) < 0.05f)
    assertTrue(EnemyType.entries.filter { it.zone == Zone.SUNSTONE_APPROACH }.all { it.level in ActPacing.ACT_VI_APPROACH })
    assertEquals(34, w.enemiesTop())
    // Its walls and cliffs are painted only where nobody can stand.
    for (x in 0 until SunstoneApproach.W.toInt()) for (y in 0 until SunstoneApproach.H.toInt()) {
      assertEquals("$x, $y", SunstoneApproach.ground.at(x, y) == SpireGround.Kind.FLOOR, w.isCryptFloor(World.SPIRE_X.toInt() + x, y))
    }
  }
  private fun World.enemiesTop() = SunstoneApproach.CAMPS.maxOf { it.first.level }

  @Test fun theHearthOutpostIsSafe() {
    val g = engine(ascended())
    g.placeHero(g.world.spire(Vec2(16.8f, 26f)))
    val e = g.garrison().first { it.type == EnemyType.SUN_FALCONER }
    e.pos = g.world.spire(Vec2(19.6f, 27.4f))
    e.home = e.pos
    e.state = AiState.CHASE
    val full = g.hp
    g.tick(80)
    assertEquals(full, g.hp, 0f)
    assertFalse(g.world.inOutpost(e.pos))
    assertEquals(0, g.dangerGap())
    assertNull(g.respecBlocker()?.takeIf { "haven" in it })
  }

  private fun duel(type: EnemyType, gap: Float): Pair<GameEngine, Enemy> {
    val g = engine(ascended())
    g.clearGarrison(keep = type)
    val e = g.garrison().first { it.type == type }
    g.garrison().forEach { if (it !== e) { it.hp = 0f; it.state = AiState.DEAD } }
    e.pos = g.world.spire(Vec2(71f, 28f))
    e.home = e.pos
    g.placeHero(e.pos + Vec2(gap, 0f))
    e.state = AiState.CHASE
    return g to e
  }

  @Test fun theFalconerDashesInForTwoCutsAndCallsHisBirdDown() {
    val (g, e) = duel(EnemyType.SUN_FALCONER, 4f)
    e.diveTimer = 99f
    var n = 0
    while (e.pendingAttack != AttackKind.FALCON_DASH) { g.hp = g.stats.maxHp.toFloat(); assertTrue("never dashed", n++ < 200); g.tick() }
    assertTrue(e.telegraph() is Telegraph.Line)
    val hits = mutableListOf<Float>()
    var hp = g.hp
    repeat(26) { g.tick(); if (g.hp < hp - 5f) hits += hp - g.hp; hp = g.hp }
    assertEquals("two cuts: $hits", 2, hits.size)

    val (g2, e2) = duel(EnemyType.SUN_FALCONER, 6f)
    e2.diveTimer = 0f
    g2.tick()
    assertEquals(AttackKind.SUN_DIVE, e2.pendingAttack)
    val mark = e2.telegraph() as Telegraph.Circle
    assertTrue(mark.center.dist(g2.pos) < 0.2f)
    val full = g2.hp
    g2.tick(20)
    assertTrue("stood under it", g2.hp < full)
  }

  @Test fun theBellRingsAfterExactlyASecondAndTheWardenIsNeverShoved() {
    val (g, e) = duel(EnemyType.BELL_WARDEN, 2.2f)
    e.slamTimer = 0f
    g.tick()
    assertEquals(AttackKind.BELL_SHOCKWAVE, e.pendingAttack)
    assertEquals(1f, e.windupTotal(), 0f)
    assertEquals(Enemy.BELL_RADIUS, (e.telegraph() as Telegraph.Circle).radius, 0f)
    val full = g.hp
    g.tick(18)
    assertEquals(full, g.hp, 0f)
    g.tick(4)
    assertTrue(g.hp < full)
    assertTrue(EnemyType.BELL_WARDEN.immovable && EnemyType.GATE_CAPTAIN.immovable)
    assertFalse(EnemyType.SUN_FALCONER.immovable)
  }

  @Test fun theArbalestBoltFliesTheLineItShowedAndPassesThrough() {
    val (g, e) = duel(EnemyType.HIGHREACH_CROSSBOW, 5f)
    var n = 0
    while (e.pendingAttack != AttackKind.ARBALEST_BOLT) { assertTrue(n++ < 100); g.tick() }
    val lane = e.telegraph() as Telegraph.Line
    assertTrue(lane.to.dist(lane.from) > 5f)
    val full = g.hp
    while (g.projectiles.none { it.kind == ProjectileKind.ARBALEST_BOLT }) { assertTrue(n++ < 200); g.tick() }
    val bolt = g.projectiles.first { it.kind == ProjectileKind.ARBALEST_BOLT }
    while (g.hp == full) { assertTrue(n++ < 300); g.tick() }
    val once = g.hp
    assertFalse("it flies on", bolt.dead)
    g.tick(6)
    assertTrue(bolt.pos.x > g.pos.x + 1f)
    assertEquals("one wound a bolt", once, g.hp, 0f)

    // Step out of the line once it is drawn, and it misses.
    val (g2, e2) = duel(EnemyType.HIGHREACH_CROSSBOW, 5f)
    n = 0
    while (e2.pendingAttack != AttackKind.ARBALEST_BOLT) { assertTrue(n++ < 100); g2.tick() }
    g2.placeHero(g2.pos + Vec2(0f, 2.5f))
    val whole = g2.hp
    while (e2.pendingAttack == AttackKind.ARBALEST_BOLT) g2.tick()
    g2.tick(8)
    assertEquals(whole, g2.hp, 0f)
  }

  // ---- Quest X ----

  @Test fun theAscentToHighreachFromFirstWordToReward() {
    val g = engine(ascended())
    g.placeHero(g.world.spire(SunstoneApproach.JUNIPER) + Vec2(0f, 0.9f))
    g.interact()
    assertTrue(g.events.any { it == GameEvent.OpenNpc(NpcKind.JUNIPER) })
    assertNull(g.turnInAscent())
    assertTrue(g.acceptAscent())
    assertFalse(g.acceptAscent())
    // A beacon won't take while its garrison stands.
    assertFalse(g.lightBeacon(0))
    for (i in 0 until Act3State.BEACONS) {
      val at = g.world.spire(SunstoneApproach.BEACONS[i])
      val guards = g.garrison().filter { it.home.dist(at) < SunstoneApproach.BEACON_GUARD }
      assertTrue("beacon $i: ${guards.size}", guards.size >= 2)
      guards.forEach { g.fell(it) }
      g.placeHero(at + Vec2(0f, 1f))
      g.drops.clear()
      g.interact()
      assertTrue("beacon $i", g.hero.act3.beaconLit(i))
      assertFalse(g.lightBeacon(i))
    }
    assertEquals(QuestStage.ACTIVE, g.hero.act3.ascent)
    g.fell(g.gateCaptain)
    assertEquals(QuestStage.READY_TO_TURN_IN, g.hero.act3.ascent)
    // It is all in the save.
    assertEquals(g.hero.act3, SaveCodec.decode(SaveCodec.encode(g.hero))!!.act3)
    val gold = g.hero.gold
    val reward = g.turnInAscent()
    assertNotNull(reward)
    assertTrue(reward!!.itemLevel == 33 || reward.unique != null)
    assertTrue(reward.rarity >= Rarity.RARE)
    assertEquals(gold + Act3State.ASCENT_GOLD, g.hero.gold)
    assertEquals(QuestStage.COMPLETE, g.hero.act3.ascent)
    assertNull(g.turnInAscent())
  }

  @Test fun whatIsDoneBeforeTheQuestIsTakenCounts() {
    val s = Act3State(ascended = true).lightBeacon(0).lightBeacon(1).lightBeacon(2).captainFell()
    assertEquals(QuestStage.NOT_STARTED, s.ascent)
    assertEquals(QuestStage.READY_TO_TURN_IN, s.acceptAscent().ascent)
    assertEquals(Act3State(), Act3State.decode("rubbish"))
    assertEquals(Act3State(), Act3State.decode(null))
    assertEquals(Act3State(), Act3State().acceptAscent())
  }

  @Test fun theApproachResetsAndKeepsItsBeacons() {
    val g = engine(ascended().copy(act3 = Act3State(ascended = true, beaconMask = 3, captainSlain = true)))
    g.clearGarrison()
    g.placeHero(g.world.waystoneArrival(Waystone.SUNSTONE_APPROACH))
    assertTrue(g.resetArea(ResetArea.APPROACH))
    assertTrue(g.garrison().all { it.alive })
    assertEquals(2, g.hero.act3.beacons)
  }

  // ---- Saving and resuming ----

  private fun resumed(g: GameEngine): GameEngine = engine(SaveCodec.decode(SaveCodec.encode(g.saveState()))!!)

  @Test fun aSaveInActTwoOrThreeWakesInThatActsHub() {
    val deep = listOf(
      Waystone.FUNGAL_WILDS, Waystone.CRYSTAL_GALLERIES, Waystone.SUNKEN_MYCELIUM, Waystone.PETRIFIED_VAULTS, Waystone.HOLLOW_THRONE, Waystone.DEEPDELVE,
    )
    for (w in deep) {
      val g = engine(ascended())
      g.placeHero(g.world.waystoneArrival(w))
      assertTrue("crossing over is worth a save", g.dirty)
      val r = resumed(g)
      assertEquals("$w", Zone.DEEPDELVE_HOLD, r.zone)
      assertTrue(r.pos.dist(r.world.waystoneArrival(Waystone.DEEPDELVE)) < 0.01f)
    }
    val g = engine(ascended())
    g.placeHero(g.world.spire(SunstoneApproach.CAPTAIN))
    val r = resumed(g)
    assertEquals(Zone.SUNSTONE_APPROACH, r.zone)
    assertTrue("at the Hearth Outpost, not among the garrison", r.world.inOutpost(r.pos) && r.inHaven)
    r.tick(20)
    assertEquals(Zone.SUNSTONE_APPROACH, r.zone)
    // Saved again without moving, it still wakes there.
    assertEquals(Zone.SUNSTONE_APPROACH, resumed(r).zone)
  }

  @Test fun actOneAndOlderSavesStillWakeInOakhaven() {
    val g = engine(ascended())
    g.placeHero(g.world.waystoneArrival(Waystone.DEEPDELVE))
    g.placeHero(g.world.waystoneArrival(Waystone.ABBEY_CAUSEWAY))
    assertEquals(Zone.OAKHAVEN_WATCH, resumed(g).zone)
    val old = SaveCodec.encode(ascended()).lines().filterNot { it.startsWith("resume=") || it.startsWith("act3=") }.joinToString("\n")
    val h = SaveCodec.decode(old)!!
    assertEquals(Waystone.OAKHAVEN, h.resumeAt)
    assertEquals(Act3State(), h.act3)
    val bad = SaveCodec.encode(ascended()).replace("resume=OAKHAVEN", "resume=HOLLOW_THRONE")
    assertEquals("only ever a hub", Waystone.OAKHAVEN, SaveCodec.decode(bad)!!.resumeAt)
  }

  // ---- The sprites ----

  @Test fun theNewSpritesAreSlicedAtTheirSizes() {
    val dir = File(root, "shared/src/commonMain/composeResources/drawable")
    val manifest = File(root, "shared/src/commonMain/kotlin/com/example/froddom/ui/SpriteManifest.kt").readText()
    val sheet = listOf("sprite_enemy_sun_falconer", "sprite_enemy_bell_warden", "sprite_enemy_highreach_crossbow", "sprite_prop_sunstone_beacon")
    for (name in sheet + listOf("sprite_trap_geode_wheel", "sprite_trap_sun_pendulum", "sprite_prop_sun_banner", "sprite_prop_sunstone_lift")) {
      val b = File(dir, "$name.webp").readBytes()
      assertEquals(name, "RIFF", String(b, 0, 4, Charsets.ISO_8859_1))
      assertEquals(name, "WEBP", String(b, 8, 4, Charsets.ISO_8859_1))
      val (w, h) = Regex("\"$name\" to SpriteFrameMeta\\((\\d+), (\\d+),").find(manifest)!!.destructured
      if (name in sheet) assertEquals("$name fits 128 px", 128, maxOf(w.toInt(), h.toInt()))
      assertTrue(b.size in 1500..60_000)
    }
    val raw = File(root, "tools/slice_sprites.py").readText()
    assertTrue("act3_spire_enemies" in raw && "act3_track_props" in raw)
  }
}
