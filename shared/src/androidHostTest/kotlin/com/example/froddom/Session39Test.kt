package com.example.froddom

import com.example.froddom.audio.SfxSynth
import com.example.froddom.domain.AbbeyQuestState
import com.example.froddom.domain.ItemSet
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.QuestState
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RegionQuest
import com.example.froddom.domain.RegionQuestState
import com.example.froddom.domain.RiftModifier
import com.example.froddom.domain.RiftPlan
import com.example.froddom.domain.RiftBiome
import com.example.froddom.domain.Rifts
import com.example.froddom.domain.Slot
import com.example.froddom.domain.StoryState
import com.example.froddom.engine.AiState
import com.example.froddom.engine.Area
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.FloorTrap
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.HazardKind
import com.example.froddom.engine.Hit
import com.example.froddom.engine.Lair
import com.example.froddom.engine.SoundCue
import com.example.froddom.engine.TrapKind
import com.example.froddom.engine.TrapPattern
import com.example.froddom.engine.TrapPhase
import com.example.froddom.engine.Traps
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.VoidWave
import com.example.froddom.engine.World
import com.example.froddom.engine.Cellar
import com.example.froddom.engine.GameEvent
import com.example.froddom.engine.Zone
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Session 39: warmer hit and waystone sounds, High Inquisitor Vane's three-phase Court fight (and his streamlined Rift Guardian),
 * timed floor traps (the Causeway and Court gauntlets, Trial Gauntlet cellars), bigger and richer side cellars, main-path drop
 * trims, the iLvl 25 ceiling and the three Rift Bases.
 */
class Session39Test {

  private fun GameEngine.slay(e: Enemy) = damageEnemy(e, Hit(1e7f, false), lifeOnHit = false)

  private fun GameEngine.frames(n: Int, keepAlive: Boolean = true) = repeat(n) {
    if (keepAlive) hp = stats.maxHp.toFloat()
    update(1 / 60f, Vec2.ZERO, attackHeld = false)
  }

  // ============================================================== 1. Sound

  @Test fun theHitIsAShortWarmThumpAndTheWaystoneAChime() {
    val hit = SfxSynth.render(SoundCue.HIT)
    val chime = SfxSynth.render(SoundCue.WAYSTONE)
    val rate = SfxSynth.RATE.toFloat()
    // Session 40: grounded foley: the thump is a 25-80 ms grain and the waystone two quiet stone clicks, not a ringing chime.
    assertTrue("a short thump: ${hit.size / rate} s", hit.size / rate in 0.025f..0.085f)
    assertTrue("a click, not a chime that rings out: ${chime.size / rate} s", chime.size / rate in 0.025f..0.085f)
    // No ringing tail: the thump's last fifth is all but silent next to its body.
    val peak = hit.maxOf { kotlin.math.abs(it) }
    val tail = hit.takeLast(hit.size / 5).maxOf { kotlin.math.abs(it) }
    assertTrue("decays: tail $tail vs peak $peak", tail < peak * 0.2f)
    // Warm: few zero crossings (low pitch), unlike a ringing pan.
    val crossings = hit.toList().zipWithNext().count { (a, b) -> (a < 0f) != (b < 0f) }
    val hz = crossings / 2f / (hit.size / rate)
    assertTrue("mostly low-frequency: about $hz Hz", hz < 700f)
    // Waystones chime on attune and travel, not the shrine's blessing.
    assertEquals(null, SoundCue.WAYSTONE.haptic)
  }

  // ============================================================== 2. Vane's three phases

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
    v.stepTimer = 999f
    g.placeHero(v.pos + Vec2(-4f, 0f))
    g.frames(2)
    assertTrue(g.world.isSealed(Lair.INQUISITORS_COURT))
    return g to v
  }

  @Test fun phaseOneIsTheAcolytesWardWhichHalvesDamageAndHoldsHimAtSixtyFivePercent() {
    val (g, v) = inTheCourt()
    assertTrue("the ward rises as the Court seals", v.wardUp)
    assertEquals(1, g.vanePhase(v))
    val acolytes = g.liveAcolytes()
    assertEquals(GameEngine.ACOLYTES, acolytes.size)
    assertTrue(acolytes.all { it.minion && it.type.ranged && g.world.zoneAt(it.pos) == Zone.INQUISITORS_COURT })
    assertTrue("they hold their posts", acolytes.all { it.type.speed == 0f })
    // Half damage while warded (compare the same hit once it falls).
    val before = v.hp
    g.damageEnemy(v, Hit(400f, false), lifeOnHit = false)
    val warded = before - v.hp
    // He cannot be pushed below 65% while it holds: still Phase 1.
    g.damageEnemy(v, Hit(1e7f, false), lifeOnHit = false)
    assertEquals(v.maxHp * GameEngine.VANE_PHASE_2, v.hp, 1f)
    assertTrue(v.alive)
    assertEquals(1, g.vanePhase(v))
    // Two Acolytes down: the ward holds.
    acolytes.take(2).forEach { g.slay(it) }
    g.frames(1)
    assertTrue(v.wardUp)
    assertEquals(0f, v.stunTimer, 0f)
    // The last falls: the ward shatters and Vane is stunned for 2.5 s.
    g.slay(acolytes.last())
    g.frames(1)
    assertFalse(v.wardUp)
    assertTrue("stunned ${v.stunTimer}", v.stunTimer > GameEngine.WARD_STUN - 0.1f)
    assertTrue(g.events.any { it is GameEvent.Toast && "shatters" in it.text })
    // Now a hit lands in full.
    v.hp = v.maxHp
    g.damageEnemy(v, Hit(400f, false), lifeOnHit = false)
    val open = v.maxHp - v.hp
    assertEquals("the ward halved it", 0.5f, warded / open, 0.02f)
  }

  @Test fun phaseTwoCastsJudgmentCirclesAndVoidLanternWaves() {
    val (g, v) = inTheCourt()
    g.liveAcolytes().forEach { g.slay(it) }
    g.frames(1)
    v.hp = v.maxHp * 0.6f
    v.stunTimer = 0f
    v.state = AiState.CHASE
    g.frames(1)
    assertEquals(2, g.vanePhase(v))
    // Within a few seconds, circles under the hero and a wave across the Court.
    var circles = 0
    var waves = 0
    repeat(60 * 6) {
      v.stunTimer = 0f
      if (v.state != AiState.CHASE && v.state != AiState.WINDUP) v.state = AiState.CHASE
      g.frames(1)
      circles = maxOf(circles, g.hazards.count { it.kind == HazardKind.JUDGMENT_CIRCLE })
      waves = maxOf(waves, g.hazards.count { it.kind == HazardKind.VOID_WAVE })
    }
    assertTrue("circles: $circles", circles >= 2)
    assertEquals("a wave, never two at once", 1, waves)
    // Circles fall only on open arena floor in the hero's sight (never in the antechamber, beyond the hedge).
    val l = g.world.lair(Lair.INQUISITORS_COURT)
    repeat(30) {
      g.castJudgmentCircles(v, GameEngine.CIRCLES).forEach { c ->
        assertTrue("${c.pos} in the arena", c.pos.dist(g.pos) < 0.01f || l.inArena(c.pos))
        assertTrue(g.world.lineOfSight(g.pos, c.pos))
      }
      g.hazards.removeAll { it.kind == HazardKind.JUDGMENT_CIRCLE }
    }
    assertTrue("no mirrors yet", g.liveMirrors().isEmpty())
  }

  @Test fun aJudgmentCircleGlowsForItsFuseThenErupts() {
    val (g, v) = inTheCourt()
    g.liveAcolytes().forEach { g.slay(it) }
    g.frames(1)
    v.stunTimer = 999f
    g.hazards.clear()
    val c = g.castJudgmentCircles(v, 1).single()
    assertTrue("the first sits on the hero", c.pos.dist(g.pos) < 0.01f)
    val hp = g.stats.maxHp.toFloat()
    g.hp = hp
    // The glow: harmless for 1.5 s.
    repeat((GameEngine.CIRCLE_FUSE * 60).toInt() - 3) { g.update(1 / 60f, Vec2.ZERO, attackHeld = false) }
    assertEquals(hp, g.hp, 0.01f)
    // Then it erupts once.
    repeat(12) { g.update(1 / 60f, Vec2.ZERO, attackHeld = false) }
    val hit = hp - g.hp
    assertTrue("erupted: $hit", hit > 0f)
    repeat(20) { g.update(1 / 60f, Vec2.ZERO, attackHeld = false) }
    assertEquals("only once", hp - hit, g.hp, 0.5f)
  }

  @Test fun aVoidWaveSweepsTheCourtButItsGapsAreSafe() {
    val rnd = Random(5)
    val box = Area(12f, 11f, 27f, 29f)
    repeat(40) {
      val s = VoidWave.roll(box, rnd)
      assertEquals(VoidWave.GAPS, s.gaps.size)
      // Nothing during the fuse.
      val mid = (s.spanLo + s.spanHi) / 2f
      val p = if (s.alongX) Vec2(s.from, mid) else Vec2(mid, s.from)
      assertFalse(VoidWave.sweeps(s, 0f, VoidWave.FUSE * 0.9f, p, 0.4f))
      // A point in a gap is never hit; a point off the gaps is, as the front passes it.
      val gap = s.gaps.first()
      val alongMid = (s.from + s.to) / 2f
      fun at(across: Float) = if (s.alongX) Vec2(alongMid, across) else Vec2(across, alongMid)
      assertFalse(VoidWave.sweeps(s, 0f, s.life, at(gap), 0.4f))
      val off = generateSequence(s.spanLo + 0.6f) { it + 0.3f }.takeWhile { it < s.spanHi - 0.6f }.first { !VoidWave.inGap(s, it, 0.4f) }
      assertTrue(VoidWave.sweeps(s, 0f, s.life, at(off), 0.4f))
    }
  }

  @Test fun phaseThreeQuickensHimAndRaisesTwoMirrorsOnOppositeSides() {
    val (g, v) = inTheCourt()
    g.liveAcolytes().forEach { g.slay(it) }
    g.frames(1)
    v.stunTimer = 0f
    v.hp = v.maxHp * 0.25f
    g.frames(1)
    assertEquals(3, g.vanePhase(v))
    val mirrors = g.liveMirrors()
    assertEquals(2, mirrors.size)
    val l = g.world.lair(Lair.INQUISITORS_COURT)
    val mid = l.arenaCenter.x
    assertTrue("opposite sides: ${mirrors.map { it.pos }}", (mirrors[0].pos.x - mid) * (mirrors[1].pos.x - mid) < 0f)
    assertTrue(mirrors.all { it.type.speed == 0f && it.type.ranged && g.world.zoneAt(it.pos) == Zone.INQUISITORS_COURT })
    assertEquals(GameEngine.VANE_HASTE, v.hasteMul, 0f)
    // Their bolts are slow: well under a hero's run speed.
    assertTrue(GameEngine.MIRROR_BOLT_SPEED < g.heroMoveSpeed())
    // They fire within a few seconds, in fans.
    var bolts = 0
    repeat(60 * 4) {
      v.stunTimer = 999f
      g.frames(1)
      bolts = maxOf(bolts, g.projectiles.count { !it.fromHero })
    }
    assertTrue("bolts: $bolts", bolts >= 3)
    // His death takes every summon with him.
    g.slay(v)
    assertTrue(g.liveMirrors().isEmpty() && g.liveAcolytes().isEmpty())
  }

  @Test fun leavingTheCourtResetsTheWholeFight() {
    val (g, v) = inTheCourt()
    g.slay(g.liveAcolytes().first())
    g.hurtHero(1e6f, null)
    assertTrue(g.heroDead)
    g.idle((GameEngine.RESPAWN_DELAY * 60).toInt() + 5)
    assertEquals(Zone.OAKHAVEN_WATCH, g.zone)
    // A death resets a living boss: the Acolytes go with it and he will raise his ward afresh.
    assertTrue(g.liveAcolytes().isEmpty())
    assertFalse(v.wardUp)
    assertFalse(v.acolytesCalled)
  }

  // ============================================================== 3. The Rift Guardian Vane

  @Test fun theRiftGuardianVaneHasNoWardButCirclesAndTwinMirrors() {
    val h = endgameHero(25).copy(
      foundryQuest = RegionQuestState(QuestStage.COMPLETE, 14, true),
      highroadQuest = RegionQuestState(QuestStage.COMPLETE, 16, true),
      story = StoryState(crownReforged = true),
    )
    var found = false
    for (seed in 1L..80L) {
      val g = GameEngine(h, seed = seed)
      g.placeHero(g.world.riftStone + Vec2(0f, 1.2f))
      g.planRift(1)
      if (g.riftPlan!!.biome != RiftBiome.BLIGHTROAD) continue
      assertTrue(g.openRift())
      g.addRiftProgress(g.riftRun!!.goal)
      g.frames(2)
      val v = g.riftGuardian
      assertEquals(EnemyType.INQUISITOR_VANE, v.type)
      v.stepTimer = 999f
      g.frames(60 * 4)
      assertFalse("no ward in a Rift", v.wardUp)
      assertTrue(g.liveAcolytes().isEmpty())
      assertTrue("circles come", g.hazards.any { it.kind == HazardKind.JUDGMENT_CIRCLE } || v.circleTimer > 0f)
      assertTrue("no waves in a Rift", g.hazards.none { it.kind == HazardKind.VOID_WAVE })
      v.hp = v.maxHp * 0.45f
      g.frames(2)
      assertEquals(2, g.liveMirrors().size)
      assertTrue(g.liveMirrors().all { g.world.zoneAt(it.pos) == Zone.SHATTERED_RIFT })
      found = true
      break
    }
    assertTrue("a Court-biome Rift rolled", found)
  }

  // ============================================================== 4. Timed floor traps

  @Test fun spikeGratesAndFireJetsRunTheirCycles() {
    val spikes = FloorTrap(TrapKind.SPIKES, Area(0f, 0f, 2f, 2f), 0f, 10)
    // Session 43: the heavy mechanical cycle, 2.6 s flat → 1.2 s warning → 1.4 s exposed (was 2.0 / 0.7 / 1.3 over 4 s).
    assertEquals(5.2f, spikes.cycle, 1e-4f)
    assertEquals(TrapPhase.SAFE, spikes.phaseAt(0.5f))
    assertEquals(TrapPhase.SAFE, spikes.phaseAt(2.59f))
    assertEquals(TrapPhase.WARNING, spikes.phaseAt(2.61f))
    assertEquals(TrapPhase.WARNING, spikes.phaseAt(3.79f))
    assertEquals(TrapPhase.ACTIVE, spikes.phaseAt(3.81f))
    assertEquals(TrapPhase.ACTIVE, spikes.phaseAt(5.19f))
    assertEquals(TrapPhase.SAFE, spikes.phaseAt(5.21f))
    assertEquals(2.6f, Traps.SPIKE_SAFE, 0f)
    assertEquals(1.2f, Traps.SPIKE_WARN, 0f)
    assertEquals(1.4f, Traps.SPIKE_UP, 0f)
    val fire = FloorTrap(TrapKind.FIRE_JET, Area(0f, 0f, 2f, 2f), 0f, 10)
    assertEquals(0.8f, Traps.FIRE_CHARGE, 0f)
    assertEquals(1.2f, Traps.FIRE_JET, 0f)
    assertEquals(TrapPhase.SAFE, fire.phaseAt(1.0f))
    assertEquals(TrapPhase.WARNING, fire.phaseAt(Traps.FIRE_IDLE + 0.4f))
    assertEquals(TrapPhase.ACTIVE, fire.phaseAt(Traps.FIRE_IDLE + 0.9f))
    // Offsets stagger a row of traps.
    assertEquals(TrapPhase.ACTIVE, FloorTrap(TrapKind.SPIKES, Area(0f, 0f, 1f, 1f), 3f, 1).phaseAt(1.0f))
    // Damage follows the trap's level.
    assertTrue(Traps.hit(TrapKind.SPIKES, 20) > Traps.hit(TrapKind.SPIKES, 6))
  }

  private fun onCauseway(): GameEngine {
    val g = plainEngine(endgameHero(8).copy(quest = QuestState(QuestStage.COMPLETE, QuestState.REQUIRED_KILLS, true)))
    g.park()
    return g
  }

  /** Runs the clock until [t] is in [phase] (the hero kept alive and standing where they are). */
  private fun GameEngine.waitFor(t: FloorTrap, phase: TrapPhase) {
    var n = 0
    while (t.phaseAt(time) != phase && n++ < 60 * 8) frames(1)
    assertEquals(phase, t.phaseAt(time))
  }

  @Test fun raisedSpikesStrikeOncePerBeatAndSlow() {
    val g = onCauseway()
    val t = g.world.trapsIn(Zone.ABBEY_CAUSEWAY).first { it.kind == TrapKind.SPIKES }
    g.placeHero(Vec2(t.box.left - 2f, t.center.y))
    g.waitFor(t, TrapPhase.SAFE)
    g.waitFor(t, TrapPhase.WARNING)
    g.placeHero(t.center)
    val speed = g.heroMoveSpeed()
    // Standing on it through the tremor: nothing.
    val full = g.stats.maxHp.toFloat()
    g.hp = full
    while (t.phaseAt(g.time + 1 / 60f) == TrapPhase.WARNING) g.update(1 / 60f, Vec2.ZERO, attackHeld = false)
    assertEquals(full, g.hp, 0.01f)
    assertEquals(0f, g.trapSlowTimer, 0f)
    // It springs: one strike for the beat, then a slow.
    repeat(30) { g.update(1 / 60f, Vec2.ZERO, attackHeld = false) }
    val struck = full - g.hp
    assertTrue("struck: $struck", struck > 0f)
    assertTrue(g.trapSlowTimer > 0f)
    assertEquals(speed * Traps.SPIKE_SLOW, g.heroMoveSpeed(), 0.01f)
    repeat(30) { g.update(1 / 60f, Vec2.ZERO, attackHeld = false) }
    assertEquals("once per beat", full - struck, g.hp, 0.5f)
  }

  @Test fun aFireJetBurnsInTicksOnlyWhileItFlames() {
    // Session 41: the gauntlets no longer lay fire jets (the Labyrinth patterns replaced the strips), so one is laid here by hand.
    val g = onCauseway()
    val spot = g.world.causewayArrival + Vec2(3f, 0f)
    val t = FloorTrap(TrapKind.FIRE_JET, Area(spot.x - 1f, spot.y - 1f, spot.x + 1f, spot.y + 1f), 0f, 6)
    g.world.addTestTrap(t)
    g.placeHero(Vec2(t.box.left - 2f, t.center.y))
    g.waitFor(t, TrapPhase.SAFE)
    g.waitFor(t, TrapPhase.ACTIVE)
    g.placeHero(t.center)
    val full = g.stats.maxHp.toFloat()
    g.hp = full
    var burns = 0
    var last = g.hp
    while (t.phaseAt(g.time) == TrapPhase.ACTIVE) {
      g.update(1 / 60f, Vec2.ZERO, attackHeld = false)
      if (g.hp < last - 0.01f) burns++
      last = g.hp
    }
    assertTrue("several ticks across the 1.2 s jet: $burns", burns in 3..5)
    // Then it is safe to stand in.
    val after = g.hp
    repeat(60) { g.update(1 / 60f, Vec2.ZERO, attackHeld = false) }
    assertTrue(g.hp >= after - 0.01f)
  }

  /** Every floor tile reachable from [from], with tiles under a trap counted as walls. */
  private fun reach(w: World, from: Vec2, traps: List<FloorTrap>, blockTraps: Boolean): Set<Long> {
    val seen = HashSet<Long>()
    val queue = ArrayDeque<Pair<Int, Int>>()
    fun key(x: Int, y: Int) = x.toLong() * 100000 + y
    fun trapped(x: Int, y: Int) = blockTraps && traps.any { it.covers(Vec2(x + 0.5f, y + 0.5f), 0f) }
    queue += from.x.toInt() to from.y.toInt()
    seen += key(from.x.toInt(), from.y.toInt())
    while (queue.isNotEmpty()) {
      val (x, y) = queue.removeFirst()
      for ((dx, dy) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
        val nx = x + dx
        val ny = y + dy
        if (w.isSolidTile(nx, ny) || trapped(nx, ny) || !seen.add(key(nx, ny))) continue
        queue += nx to ny
      }
    }
    return seen
  }

  private fun reaches(w: World, from: Vec2, to: Vec2, traps: List<FloorTrap>, blockTraps: Boolean) =
    (to.x.toInt().toLong() * 100000 + to.y.toInt()) in reach(w, from, traps, blockTraps)

  @Test fun theCausewayGauntletIsTheOnlyWayToTheGatekeeper() {
    val w = World()
    val traps = w.trapsIn(Zone.ABBEY_CAUSEWAY)
    // Session 41: a travelling wave of spike rows and a Guillotine Cleaver at the bridge's end.
    assertTrue("spikes and a cleaver: ${traps.map { it.kind }}", traps.count { it.kind == TrapKind.SPIKES } >= 2 && traps.count { it.kind == TrapKind.CLEAVER } == 2)
    val door = w.postern + Vec2(-1f, 0f)
    assertTrue(reaches(w, w.causewayArrival, door, traps, blockTraps = false))
    assertFalse("mandatory: no way round", reaches(w, w.causewayArrival, door, traps, blockTraps = true))
  }

  @Test fun theCourtsAntechamberIsTrappedToo() {
    val w = World()
    val traps = w.trapsIn(Zone.INQUISITORS_COURT)
    assertTrue(traps.isNotEmpty())
    val l = w.lair(Lair.INQUISITORS_COURT)
    assertTrue(reaches(w, l.arrival, l.arenaCenter, traps, blockTraps = false))
    assertFalse("the way to Vane runs through it", reaches(w, l.arrival, l.arenaCenter, traps, blockTraps = true))
  }

  @Test fun noTrapsInTheRifts() {
    val g = GameEngine(endgameHero(25), seed = 3, trialChance = 1f)
    assertTrue(g.world.trapsIn(Zone.SHATTERED_RIFT).isEmpty())
    assertTrue(g.world.traps.none { g.world.zoneAt(it.center) == Zone.SHATTERED_RIFT || it.box.left in World.RIFT_X..World.RIFT_X + World.RIFT_W })
  }

  // ============================================================== 5. Side cellars

  @Test fun cellarsAreAThirdLargerAndTwoLevelsDeeper() {
    val g = plainEngine(endgameHero())
    val floor = g.world.cellars.first().floorTiles
    assertTrue("$floor vs ${Cellar.OLD_FLOOR_TILES}", floor >= Cellar.OLD_FLOOR_TILES * 1.3f)
    for ((i, c) in g.world.cellars.withIndex()) {
      val region = c.region
      assertEquals(region.levels.first + 2, c.zone.levels.first)
      assertEquals(region.levels.last + 2, c.zone.levels.last)
      val pack = g.enemies.filter { g.world.zoneAt(it.home) == c.zone }
      assertEquals("two champion packs in cellar $i", 6, pack.size)
      for (e in pack) {
        assertTrue(e.inCellar)
        assertEquals(e.type.level + Cellar.LEVEL_BONUS, e.level)
        assertTrue("stronger than its kin", e.maxHp > Enemy(-1, e.type, e.home).maxHp)
      }
    }
  }

  @Test fun trialGauntletsComeAboutOneTimeInThreeAndGuardTheVault() {
    // Forced on: every cellar has three trap rows across its back passage.
    val on = GameEngine(endgameHero(), seed = 2, trialChance = 1f)
    for (c in on.world.cellars) {
      assertTrue(on.world.isTrial(c))
      val traps = on.world.trapsIn(c.zone)
      // Session 41: a travelling wave (7 rows) or a 5 × 4 checkerboard, and a Guillotine Cleaver over the vault's threshold.
      // Session 42: an L of eight wave rows, a 6 × 3 checkerboard and the cleaver before the vault.
      assertEquals(Traps.CELLAR_ROWS * 2 + Traps.CELLAR_CHECKER_ROWS * Traps.CELLAR_CHECKER_COLS + 1, traps.size)
      assertTrue(traps.count { it.kind == TrapKind.CLEAVER } == 1 && traps.any { it.kind == TrapKind.SPIKES })
      assertTrue(reaches(on.world, c.arrival, c.chest + Vec2(0f, 1.2f), traps, blockTraps = false))
      assertFalse("they guard the back chamber", reaches(on.world, c.arrival, c.chest + Vec2(0f, 1.2f), traps, blockTraps = true))
    }
    // Forced off: none.
    val off = GameEngine(endgameHero(), seed = 2, trialChance = 0f)
    off.world.cellars.forEach { assertFalse(off.world.isTrial(it)); assertTrue(off.world.trapsIn(it.zone).isEmpty()) }
    // The default odds: about 35%.
    var trials = 0
    var total = 0
    for (seed in 1L..150L) {
      val g = GameEngine(endgameHero(), seed = seed)
      g.world.cellars.forEach { if (g.world.isTrial(it)) trials++; total++ }
    }
    assertEquals("about ${Traps.TRIAL_CHANCE}: $trials of $total", Traps.TRIAL_CHANCE, trials / total.toFloat(), 0.06f)
  }

  @Test fun cellarsDropTwiceTheLootAndTheMainPathLess() {
    val g = plainEngine(endgameHero())
    val cellar = g.enemies.first { it.inCellar }
    val common = g.enemies.first { !it.inCellar && !it.pooled && !it.type.isBoss && !it.isChampion && g.world.zoneAt(it.home) == Zone.BRIAR_HOLLOW }
    assertEquals(2.0f, g.dropScale(cellar), 0f)
    assertEquals(0.65f, g.dropScale(common), 0f)
    assertEquals(25, GameEngine.CELLAR_MAGIC_FIND)
    // Measured over many kills: commoners on the main path drop gear about 0.65× as often as their table says.
    var drops = 0
    val n = 4000
    repeat(n) {
      val before = g.drops.count { it.item != null }
      common.reset()
      g.slay(common)
      drops += g.drops.count { it.item != null } - before
      g.drops.clear()
    }
    val expected = common.type.lootChance * LootGenerator.CREATURE_DROP_RATE * GameEngine.MAIN_PATH_DROP_SCALE
    assertEquals("gear rate", expected, drops / n.toFloat(), expected * 0.25f + 0.01f)
  }

  // ============================================================== 6. Item levels and Rift Bases

  /** Session 53: the ceiling before Vespera is 29 (was 25). */
  @Test fun itemLevelsStopAtTheCeiling() {
    val loot = LootGenerator(Random(9))
    assertEquals(29, LootGenerator.MAX_ITEM_LEVEL)
    repeat(200) {
      assertEquals(29, loot.roll(40).itemLevel)
      assertEquals(29, loot.rollBase(60).itemLevel)
    }
    assertTrue(loot.rollSetItem(99).itemLevel <= 29)
    assertEquals(22, Rifts.itemLevel(1)) // Session 50 (was 20)
    assertTrue(Rifts.itemLevel(4) < 25)
    for (t in 5..60) assertEquals("Tier $t", minOf(22 + t, 29), Rifts.itemLevel(t))
  }

  @Test fun riftBasesNeverDropOutsideTierFiveRifts() {
    val names = LootGenerator.RIFT_BASES.map { it.name }.toSet()
    assertEquals(setOf("Opaline Signet", "Crown-Guard Greathelm", "Phantom-Weave Cloak"), names)
    val loot = LootGenerator(Random(11))
    repeat(3000) {
      val lvl = 1 + it % 25
      assertFalse(loot.roll(lvl).baseName in names)
      assertFalse(loot.rollBase(lvl).baseName in names)
    }
    assertTrue(LootGenerator.BASES.none { it.name in names })
    // Their implicits, at iLvl 25, tagged.
    val ring = loot.rollRiftBase("Opaline Signet")
    assertTrue(ring.isRiftBase)
    assertEquals(Slot.RING, ring.slot)
    assertEquals(29, ring.itemLevel)
    assertTrue(ring.rarity == Rarity.MAGIC || ring.rarity == Rarity.RARE)
    assertEquals(14, ring.implicit.damagePct)
    assertEquals(10, ring.implicit.magicFindPct)
    loot.rollRiftBase("Crown-Guard Greathelm").let { assertEquals(Slot.HEAD, it.slot); assertEquals(22, it.implicit.armourPct); assertEquals(35, it.implicit.maxHp) }
    loot.rollRiftBase("Phantom-Weave Cloak").let { assertEquals(Slot.CHEST, it.slot); assertEquals(14, it.implicit.evasionPct); assertEquals(12, it.implicit.moveSpeedPct) }
    // Only from Tier 5 up.
    val plan = { t: Int, e: Boolean -> RiftPlan(t, RiftBiome.entries.first(), emptyList<RiftModifier>(), 1L, e) }
    for (t in 1..4) assertEquals(0f, GameEngine.riftBaseChance(plan(t, false)), 0f)
    assertTrue(GameEngine.riftBaseChance(plan(5, false)) > 0f)
    assertTrue(GameEngine.riftBaseChance(plan(5, true)) > GameEngine.riftBaseChance(plan(5, false)))
    // The Loot Filter always shows them.
    assertTrue(com.example.froddom.domain.LootFilter(minRarity = com.example.froddom.domain.MinRarity.RARE, minItemLevel = 30).shows(loot.rollRiftBase().copy(rarity = Rarity.MAGIC), com.example.froddom.domain.HeroClass.PALADIN))
    // Sets never exceed the ceiling either.
    assertTrue(ItemSet.entries.all { it.minItemLevel <= 25 })
  }

  @Test fun riftBasesComeFromTierFiveGuardiansOnly() {
    val h = endgameHero(25).copy(
      foundryQuest = RegionQuestState(QuestStage.COMPLETE, 14, true),
      highroadQuest = RegionQuestState(QuestStage.COMPLETE, 16, true),
      story = StoryState(crownReforged = true),
      rift = com.example.froddom.domain.RiftState(highestTier = 6),
    )
    fun haul(tier: Int, runs: Int): Pair<Int, Int> {
      var rift = 0
      var items = 0
      for (seed in 1L..runs) {
        val g = GameEngine(h, seed = seed)
        g.placeHero(g.world.riftStone + Vec2(0f, 1.2f))
        g.selectRiftTier(tier)
        assertTrue(g.openRift())
        g.addRiftProgress(g.riftRun!!.goal)
        g.frames(1)
        g.slay(g.riftGuardian)
        val got = g.drops.mapNotNull { it.item }
        items += got.size
        rift += got.count { it.isRiftBase }
      }
      return rift to items
    }
    val (low, lowItems) = haul(4, 40)
    assertEquals(0, low)
    assertTrue(lowItems > 0)
    val (high, _) = haul(5, 60)
    assertTrue("Tier 5 Guardians drop Rift Bases: $high in 60", high in 8..32)
  }

  @Test fun nothingAboveTheCeilingFromAnyEngineDrop() {
    val h = endgameHero(25).copy(story = StoryState(crownReforged = true), abbeyQuest = AbbeyQuestState(QuestStage.COMPLETE, AbbeyQuestState.REQUIRED_KILLS, true))
    val g = plainEngine(h)
    g.enemies.filter { !it.pooled }.take(300).forEach { g.slay(it) }
    assertTrue(g.drops.mapNotNull { it.item }.all { it.itemLevel <= 25 })
    assertNotNull(g)
  }
}
