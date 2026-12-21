package com.example.froddom

import com.example.froddom.domain.Act2State
import com.example.froddom.domain.DevPreset
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.RegionQuestState
import com.example.froddom.domain.QuestState
import com.example.froddom.domain.AbbeyQuestState
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.Waystone
import com.example.froddom.engine.Bestiary
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.Deepdelve
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.HazardKind
import com.example.froddom.engine.Hit
import com.example.froddom.engine.Lair
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.ObstacleKind
import com.example.froddom.engine.AiState
import com.example.froddom.engine.AttackKind
import com.example.froddom.engine.ProjectileKind
import com.example.froddom.engine.TrackPhase
import com.example.froddom.engine.TrackProgram
import com.example.froddom.engine.TrapPattern
import com.example.froddom.engine.TrapPhase
import com.example.froddom.engine.Traps
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import com.example.froddom.ui.CreatureArt
import com.example.froddom.ui.SpriteId
import com.example.froddom.ui.SpriteManifest
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Session 45: the S-bend sequenced track (3-phase fixed mechanical program, corner pillars, refuge alcoves), the 12 × 6 checkerboard halls on a
 * 4.4 s cycle, the eight Act II sprites, Deepdelve Lantern-Hold and its Descent Stair, Quest V's escort and Quest VI's geode ward.
 */
class Session45Test {

  private val world = World()

  // ============================================================== 1. The S-bend track and its 3-phase program

  private fun course1() = world.trapsIn(Zone.PROVING_GROUND).filter { it.pattern == TrapPattern.SEQUENCED_TRACK }

  @Test fun courseOneIsAnSBendOfTwoByTwoPlatesWithCornerPillarsAndRefuges() {
    val track = course1()
    assertEquals(Traps.PG_TRACK.size, track.size)
    assertTrue("one program drives the whole track", track.map { it.program }.toSet().size == 1)
    for (t in track) assertEquals("2 × 2 plates", 2f, t.box.right - t.box.left, 1e-4f)
    for (t in track) assertEquals("2 × 2 plates", 2f, t.box.bottom - t.box.top, 1e-4f)
    // Plates run in order, each touching the next: a single-file track.
    val byRow = track.sortedBy { it.row }
    assertEquals((0 until track.size).toList(), byRow.map { it.row })
    for ((a, b) in byRow.zipWithNext()) assertEquals("plates ${a.row}→${b.row} touch", 2f, a.center.dist(b.center), 1e-3f)
    // Two 90° bends going opposite ways round: an S.
    val line = Traps.PG_TRACK_LINE
    assertEquals(listOf(90f, 90f), world.provingCourses[0].turns.map { Math.round(it).toFloat() })
    fun cross(a: Vec2, b: Vec2, c: Vec2) = (b.x - a.x) * (c.y - b.y) - (b.y - a.y) * (c.x - b.x)
    assertTrue("the bends turn opposite ways", cross(line[0], line[1], line[2]) * cross(line[1], line[2], line[3]) < 0f)
    // A solid stone pillar stands in each bend's inner corner pocket.
    val pillars = world.fixedObstacles.filter { it.kind == ObstacleKind.PILLAR && world.zoneAt(it.pos) == Zone.PROVING_GROUND }
    assertEquals(2, pillars.size)
    for ((p, pocket) in pillars.zip(Traps.PG_POCKETS)) {
      val local = Vec2(p.pos.x - World.PROVING_X, p.pos.y)
      assertTrue("pillar $local in $pocket", local.x in pocket.left..pocket.right && local.y in pocket.top..pocket.bottom)
      assertTrue("pillars are solid", world.resolve(p.pos, 0.3f).dist(p.pos) > 0.3f)
    }
    // The refuge alcoves: floor a tile deep off the track, clear of every plate.
    assertTrue(Traps.PG_REFUGES.size >= 4)
    for (r in Traps.PG_REFUGES) {
      val mid = Vec2(World.PROVING_X + (r.left + r.right) / 2f, (r.top + r.bottom) / 2f)
      assertFalse("refuge $r is floor", world.isSolidAt(mid))
      assertTrue("refuge $r holds no plate", track.none { mid.x in it.box.left..it.box.right && mid.y in it.box.top..it.box.bottom })
      assertTrue("refuge $r is beside the track", track.any { it.center.dist(mid) < 2.6f })
    }
  }

  @Test fun theProgramPlaysAlternatingThenTwoOffOneOnThenTheCascade() {
    val p = TrackProgram(18)
    val order = mutableListOf<TrackPhase>()
    var t = 0f
    while (t < p.period) {
      p.movementAt(t)?.let { if (order.lastOrNull() != it) order += it }
      t += 0.05f
    }
    assertEquals(listOf(TrackPhase.ALTERNATING, TrackPhase.TWO_OFF_ONE_ON, TrackPhase.CASCADE), order)
    // It repeats.
    for (s in listOf(0.3f, 7.1f, 19.9f)) assertEquals(p.movementAt(s), p.movementAt(s + p.period))
  }

  private fun harmful(p: TrackProgram, t: Float) = (0 until p.plates).filter { p.phase(it, t) == TrapPhase.ACTIVE }

  @Test fun phaseOneAlternatesTheBanksWithAFullSecondOfShelter() {
    val p = TrackProgram(18)
    val span = p.span(TrackPhase.ALTERNATING)
    var flatRun = 0f
    var bestFlat = 0f
    var t = span.start + 0.005f
    while (t < span.endInclusive) {
      val live = harmful(p, t)
      // Neighbours never both up: every other plate.
      assertTrue("at $t: $live", live.zipWithNext().none { (a, b) -> b == a + 1 })
      assertTrue("at $t one bank at a time", live.map { it % 2 }.toSet().size <= 1)
      if (live.isEmpty()) { flatRun += 0.01f; bestFlat = maxOf(bestFlat, flatRun) } else flatRun = 0f
      t += 0.01f
    }
    assertEquals("both banks flat together for a full second", TrackProgram.OVERLAP, bestFlat, 0.03f)
    assertEquals(1.0f, TrackProgram.OVERLAP, 0f)
  }

  @Test fun phaseTwoKeepsTwoPlatesFlatBehindEachLiveOneAndShiftsForward() {
    val p = TrackProgram(18)
    val span = p.span(TrackPhase.TWO_OFF_ONE_ON)
    val liveSets = mutableListOf<Int>()
    var t = span.start + 0.005f
    while (t < span.endInclusive) {
      val live = harmful(p, t)
      if (live.isNotEmpty()) {
        assertEquals("one plate in three", 1, live.map { it % 3 }.toSet().size)
        assertTrue("two flat plates between live ones", live.zipWithNext().all { (a, b) -> b - a == 3 })
        if (liveSets.lastOrNull() != live.first() % 3) liveSets += live.first() % 3
      }
      t += 0.01f
    }
    // The live plate moves forward one plate a step: 0, 1, 2, 0, 1, 2.
    assertEquals(listOf(0, 1, 2, 0, 1, 2), liveSets)
  }

  @Test fun phaseThreeIsARollingWallWhereEachPlateRisesBeforeTheLastRetracts() {
    val p = TrackProgram(18)
    val span = p.span(TrackPhase.CASCADE)
    var sawPair = false
    var front = -1
    var t = span.start + 0.005f
    while (t < span.endInclusive) {
      val live = harmful(p, t)
      if (live.zipWithNext().any { (a, b) -> b == a + 1 }) sawPair = true
      if (live.isNotEmpty()) {
        assertTrue("the wall only rolls forward", live.max() >= front)
        front = live.max()
        assertTrue("a wall, not the whole track", live.size <= 2)
      }
      t += 0.01f
    }
    assertTrue("plate n + 1 rises before plate n retracts", sawPair)
    assertEquals(17, front)
    assertTrue(TrackProgram.CASCADE_STEP < TrackProgram.UP)
  }

  @Test fun theCausewayAndTrialWingsRunTheSequencedTrackToo() {
    assertTrue(world.trapsIn(Zone.ABBEY_CAUSEWAY).any { it.pattern == TrapPattern.SEQUENCED_TRACK })
    // Each Causeway bridge has a refuge alcove a tile deep beside it.
    for (local in listOf(Vec2(42f, 18.5f), Vec2(49.5f, 13f))) assertFalse("refuge $local", world.isSolidAt(Vec2(World.CAUSEWAY_X + local.x, local.y)))
  }

  // ============================================================== 2. The 12 × 6 checkerboard halls on a 4.4 s cycle

  @Test fun theCheckerboardHallsAreTwelveBySixOnAFourPointFourCycleWithAFullSecondShared() {
    assertEquals(2.2f, Traps.CHECKER_SAFE, 0f)
    assertEquals(1.0f, Traps.CHECKER_WARN, 0f)
    assertEquals(1.2f, Traps.CHECKER_UP, 0f)
    assertEquals(4.4f, Traps.CHECKER_CYCLE, 1e-5f)
    val halls = world.trapsIn(Zone.PROVING_GROUND).filter { it.pattern == TrapPattern.CHECKERBOARD }.groupBy { it.box.left < World.PROVING_X + Traps.PG_HALL_B }
    assertEquals(2, halls.size)
    for ((_, plates) in halls) {
      assertEquals("6 × 3 plates", 18, plates.size)
      val w = plates.maxOf { it.box.right } - plates.minOf { it.box.left }
      val h = plates.maxOf { it.box.bottom } - plates.minOf { it.box.top }
      assertEquals(12f, w, 1e-3f)
      assertEquals(6f, h, 1e-3f)
      // Banks never exposed together; both flat for two full 1.0 s windows a cycle.
      var shared = 0f
      var run = 0f
      var best = 0f
      var t = 0.0005f
      while (t < Traps.CHECKER_CYCLE) {
        val live = plates.filter { it.harmful(t) }
        assertTrue("at $t", live.map { it.bank }.toSet().size <= 1)
        if (live.isEmpty()) { shared += 0.001f; run += 0.001f; best = maxOf(best, run) } else run = 0f
        t += 0.001f
      }
      assertEquals(2f * Traps.CHECKER_OVERLAP, shared, 0.02f)
      assertEquals(1.0f, Traps.CHECKER_OVERLAP, 0f)
      assertTrue("a full second at once", best >= 0.98f)
    }
    // Vane's Court plazas are checkerboards on the same 4.4 s beat.
    assertTrue(world.trapsIn(Zone.INQUISITORS_COURT).filter { it.pattern == TrapPattern.CHECKERBOARD }.all { it.cycle == Traps.CHECKER_CYCLE })
  }

  // ============================================================== 3. The eight Act II sprites

  @Test fun allEightActTwoSpritesAreSlicedAndWired() {
    val drawables = listOf("src", "shared/src").map(::File).first { File(it, "commonMain").isDirectory }.let { File(it, "commonMain/composeResources/drawable") }
    val names = listOf(
      "sprite_npc_lamplighter", "sprite_enemy_cave_newt", "sprite_enemy_crystal_beetle", "sprite_enemy_spore_bat",
      "sprite_prop_glow_mushrooms", "sprite_prop_crystal_spire", "sprite_prop_mine_cart", "sprite_prop_blight_geode",
    )
    for (n in names) {
      assertTrue("$n.webp", File(drawables, "$n.webp").length() > 1000)
      val m = SpriteManifest.frames.getValue(n)
      assertEquals("$n is 160 px on its long side", 160, maxOf(m.width, m.height))
      assertTrue("$n is wired", SpriteId.entries.any { it.base == n })
    }
    assertEquals(SpriteId.LAMPLIGHTER, SpriteId.of(NpcKind.PIP))
    assertEquals(SpriteId.CAVE_NEWT, CreatureArt.of(EnemyType.CAVE_NEWT).sprite)
    assertEquals(SpriteId.CRYSTAL_BEETLE, CreatureArt.of(EnemyType.CRYSTAL_BEETLE).sprite)
    assertEquals(SpriteId.CRYSTAL_BEETLE, CreatureArt.of(EnemyType.KRAG).sprite)
    assertEquals(SpriteId.SPORE_BAT, CreatureArt.of(EnemyType.SPORE_BAT).sprite)
    assertEquals(SpriteId.BLIGHT_GEODE, CreatureArt.of(EnemyType.BLIGHT_GEODE).sprite)
    val props = world.fixedObstacles.filter { world.zoneAt(it.pos).isDeep }.map { it.kind }.toSet()
    assertEquals(setOf(ObstacleKind.CAVE_MUSHROOMS, ObstacleKind.CAVE_CRYSTAL, ObstacleKind.MINE_CART), props)
    // The raw sheets are committed with the source.
    val raw = File(drawables, "../../../../../raw_sprites")
    for (sheet in listOf("act2_cavern_creatures.png", "act2_cavern_props.png")) assertTrue(sheet, File(raw, sheet).exists())
  }

  // ============================================================== 4. Deepdelve Lantern-Hold and the Descent Stair

  private fun courtHero(level: Int) = hero(level = level).copy(
    quest = QuestState(QuestStage.COMPLETE, QuestState.REQUIRED_KILLS, true),
    abbeyQuest = AbbeyQuestState(QuestStage.COMPLETE, AbbeyQuestState.REQUIRED_KILLS, true),
    foundryQuest = RegionQuestState(QuestStage.COMPLETE, 14, true),
    highroadQuest = RegionQuestState(QuestStage.ACTIVE, 0, false),
  )

  private fun engine(h: HeroState) = GameEngine(h, seed = 11L, championOdds = ChampionOdds.NONE, wandererChance = 0f)

  private fun GameEngine.use(kind: NpcKind) {
    val n = world.npcs.first { it.kind == kind && it.id == 0 }
    placeHero(n.pos + Vec2(0f, 0.6f))
    interact()
    update(0.016f, Vec2.ZERO, false)
  }

  @Test fun theDescentStairOpensForVaneSlainOrALevelTwentyOneHeroAndAttunesDeepdelve() {
    // A Lv 20 hero entering the Court finds it sealed; the waystone can't take anyone there either.
    val low = engine(courtHero(20))
    assertNotNull(Waystone.travelBlocker(low.hero, Waystone.DEEPDELVE))
    assertTrue(low.enterLair(Lair.INQUISITORS_COURT))
    assertFalse(low.hero.act2.descentOpen)
    low.use(NpcKind.DESCENT_STAIR)
    assertEquals(Zone.INQUISITORS_COURT, low.zone)
    // Lv 21 on entering the Court: the stair yawns open.
    val g = engine(courtHero(21))
    assertTrue(g.enterLair(Lair.INQUISITORS_COURT))
    assertTrue(g.hero.act2.descentOpen)
    assertEquals(Zone.INQUISITORS_COURT, g.world.zoneAt(g.world.descentStair))
    g.use(NpcKind.DESCENT_STAIR)
    assertEquals(Zone.DEEPDELVE_HOLD, g.zone)
    assertTrue(g.hero.act2.introSeen)
    // The Hold's services: waystone, stash, smith, trader, hearth, Pip, and both tunnels.
    val hold = g.world.npcs.filter { g.world.zoneAt(it.pos) == Zone.DEEPDELVE_HOLD }.map { it.kind }.toSet()
    assertTrue(hold.containsAll(listOf(NpcKind.WAYSTONE, NpcKind.STASH, NpcKind.BLACKSMITH, NpcKind.QUARTERMASTER, NpcKind.CAMPFIRE, NpcKind.PIP, NpcKind.WILDS_TUNNEL, NpcKind.GALLERY_TUNNEL, NpcKind.HOLD_STAIR)))
    assertTrue(Zone.DEEPDELVE_HOLD.safe)
    // Walking up to its waystone attunes it, and then Oakhaven's stone warps there.
    assertFalse(Waystone.attuned(g.hero, Waystone.DEEPDELVE))
    g.placeHero(g.world.waystoneArrival(Waystone.DEEPDELVE))
    g.update(0.016f, Vec2.ZERO, false)
    assertTrue(Waystone.attuned(g.hero, Waystone.DEEPDELVE))
    assertNull(Waystone.travelBlocker(g.hero, Waystone.DEEPDELVE))
    assertTrue(g.travel(Waystone.OAKHAVEN))
    assertTrue(g.travel(Waystone.DEEPDELVE))
    assertEquals(Zone.DEEPDELVE_HOLD, g.zone)
    // The stair goes back up to the Court; the Hold refuses Town Portals (its waystone is the way home).
    g.use(NpcKind.HOLD_STAIR)
    assertEquals(Zone.INQUISITORS_COURT, g.zone)
    // Slaying Vane opens it for anyone.
    val v = engine(courtHero(18))
    v.enterLair(Lair.INQUISITORS_COURT)
    assertFalse(v.hero.act2.descentOpen)
    v.inquisitor.wardUp = false
    v.damageEnemy(v.inquisitor, Hit(1e9f, false), false)
    assertTrue(v.hero.act2.descentOpen)
  }

  @Test fun testing43StartsWithTheDescentOpenAndCanWalkStraightDown() {
    val t = DevPreset.newHero(HeroProfile.create("TESTING43", HeroClass.WARLOCK))
    assertTrue(t.act2.descentOpen)
    assertTrue(Waystone.DEEPDELVE in t.waystones)
    assertNull(Waystone.travelBlocker(t, Waystone.DEEPDELVE))
    val g = engine(t)
    g.placeHero(g.world.waystoneArrival(Waystone.OAKHAVEN))
    assertTrue(g.travel(Waystone.DEEPDELVE))
    g.use(NpcKind.WILDS_TUNNEL)
    assertEquals(Zone.FUNGAL_WILDS, g.zone)
  }

  @Test fun actTwoStateSavesAndLoadsAndToleratesOldOrBrokenLines() {
    val s = Act2State(descentOpen = true, introSeen = true, lantern = QuestStage.COMPLETE, ambushes = 3, galleries = QuestStage.ACTIVE, geodes = 2)
    val h = hero(level = 23).copy(act2 = s)
    assertEquals(s, SaveCodec.decode(SaveCodec.encode(h))!!.act2)
    val old = SaveCodec.encode(hero()).lines().filterNot { it.startsWith("act2=") }.joinToString("\n")
    assertEquals(Act2State(), SaveCodec.decode(old)!!.act2)
    assertEquals(Act2State(), Act2State.decode("true,nonsense"))
  }

  // ============================================================== 5. Quest V: The Lost Lamplighter (escort + ambushes)

  private fun intoWilds(act2: Act2State): GameEngine {
    val g = engine(hero(level = 22).copy(act2 = act2))
    g.use(NpcKind.DESCENT_STAIR)
    g.use(NpcKind.WILDS_TUNNEL)
    assertEquals(Zone.FUNGAL_WILDS, g.zone)
    // Clear the resident packs so only the scripted ambushes come.
    for (e in g.deepResidents()) if (g.world.zoneAt(e.pos) == Zone.FUNGAL_WILDS) g.damageEnemy(e, Hit(1e9f, false), false)
    return g
  }

  @Test fun pipWalksTheRoadOnlyWithTheHeroNearAndThreeAmbushesSpringInTurn() {
    val g = engine(hero(level = 22).copy(act2 = Act2State(descentOpen = true)))
    g.use(NpcKind.DESCENT_STAIR)
    g.use(NpcKind.PIP)
    assertTrue(g.acceptLantern())
    assertEquals(QuestStage.ACTIVE, g.hero.act2.lantern)
    assertFalse("Pip leaves the Hold for the road", g.pipAtHome())
    val w = intoWilds(g.hero.act2)
    w.update(0.016f, Vec2.ZERO, false)
    val pip = w.escort!!
    assertTrue("Pip sets out from the tunnel mouth", w.world.pipRoad.first().dist(pip.pos) < 0.1f)
    // Far away, Pip waits.
    w.placeHero(w.world.wilds(Vec2(2f, 16f)))
    val start = pip.pos
    repeat(60) { w.update(0.05f, Vec2.ZERO, false) }
    if (w.pos.dist(pip.pos) > Deepdelve.PIP_FOLLOW) assertEquals(start, pip.pos)
    // Walk with him: ambush 1, 2, 3, each sprung once Pip passes its waypoint, and he stands still while it lasts.
    var sprung = 0
    var guard = 0
    while (w.hero.act2.lantern == QuestStage.ACTIVE && guard++ < 6000) {
      w.placeHero(w.world.resolve(pip.pos + Vec2(0.6f, 0.4f), 0.4f))
      w.hp = w.stats.maxHp.toFloat()
      w.update(0.05f, Vec2.ZERO, false)
      if (pip.ambush >= 0) {
        sprung++
        assertEquals("ambush ${pip.ambush} in order", w.hero.act2.ambushes, pip.ambush)
        val wave = w.escortAmbushers().filter { it.alive }
        assertEquals(Deepdelve.AMBUSH_WAVES[pip.ambush].size, wave.size)
        assertTrue(wave.all { it.state == AiState.CHASE })
        val held = pip.pos
        w.update(0.05f, Vec2.ZERO, false)
        assertEquals("Pip stops for the fight", held, pip.pos)
        for (m in wave) w.damageEnemy(m, Hit(1e9f, false), false)
        w.update(0.05f, Vec2.ZERO, false)
        assertEquals(-1, pip.ambush)
      }
    }
    assertEquals(3, sprung)
    assertEquals(3, w.hero.act2.ambushes)
    assertEquals(QuestStage.READY_TO_TURN_IN, w.hero.act2.lantern)
    assertNull("Pip goes home", w.escort)
    assertTrue(w.hero.act2.galleriesOpen)
    // Turn in to Pip back in the Hold.
    w.use(NpcKind.WILDS_EXIT)
    val gold = w.hero.gold
    assertNotNull(w.turnInLantern())
    assertEquals(QuestStage.COMPLETE, w.hero.act2.lantern)
    assertEquals(gold + Act2State.LANTERN_GOLD, w.hero.gold)
  }

  @Test fun theGloomSmothersAHeroWhoStraysFromPipsLanternAndAKnockedOutPipStartsOver() {
    val w = intoWilds(Act2State(descentOpen = true, lantern = QuestStage.ACTIVE))
    w.update(0.016f, Vec2.ZERO, false)
    val pip = w.escort!!
    w.placeHero(w.world.resolve(pip.pos + Vec2(1f, 0f), 0.4f))
    repeat(40) { w.update(0.05f, Vec2.ZERO, false) }
    assertFalse(w.inGloom)
    val full = w.stats.maxHp.toFloat()
    w.hp = full
    w.placeHero(w.world.wilds(Vec2(40f, 13f)))
    w.update(0.05f, Vec2.ZERO, false)
    assertTrue(w.inGloom)
    repeat(20) { w.update(0.05f, Vec2.ZERO, false) } // inside the 1.5 s grace
    assertEquals(full, w.hp, 1f)
    repeat(40) { w.update(0.05f, Vec2.ZERO, false) }
    assertTrue("the gloom bites past its grace", w.hp < full - 1f)
    // Progress resumes from the last ambush beaten off.
    val resumed = intoWilds(Act2State(descentOpen = true, lantern = QuestStage.ACTIVE, ambushes = 2))
    resumed.update(0.016f, Vec2.ZERO, false)
    assertEquals(resumed.world.pipRoad[Deepdelve.AMBUSH_AT[1]], resumed.escort!!.pos)
  }

  // ============================================================== 6. Quest VI: three Blight-Geodes and Krag's ward

  @Test fun kragIsWardedUntilAllThreeGeodesShatterThenFallsAndOpensTheDeepGate() {
    val g = engine(hero(level = 25).copy(act2 = Act2State(descentOpen = true, introSeen = true, lantern = QuestStage.COMPLETE, ambushes = 3)))
    g.use(NpcKind.DESCENT_STAIR)
    g.use(NpcKind.PIP)
    assertTrue(g.acceptGalleries())
    g.use(NpcKind.GALLERY_TUNNEL)
    assertEquals(Zone.CRYSTAL_GALLERIES, g.zone)
    val krag = g.krag
    assertTrue("Krag is a Named Rare mini-boss", krag.isElite)
    assertEquals(3, g.geodes().size)
    assertTrue(g.geodes().all { g.world.zoneAt(it.pos) == Zone.CRYSTAL_GALLERIES })
    // Invulnerable while any geode stands.
    assertTrue(g.kragWarded())
    g.damageEnemy(krag, Hit(1e9f, false), false)
    assertEquals(krag.maxHp, krag.hp, 0f)
    for ((i, geo) in g.geodes().withIndex()) {
      assertTrue(g.kragWarded())
      g.damageEnemy(geo, Hit(1e9f, false), false)
      assertEquals(i + 1, g.hero.act2.geodes)
      if (i < 2) { g.damageEnemy(krag, Hit(1e9f, false), false); assertEquals(krag.maxHp, krag.hp, 0f) }
    }
    assertFalse(g.kragWarded())
    assertTrue("the shattered ward stuns him", krag.stunTimer > 0f)
    assertFalse(g.hero.act2.deepGateOpen)
    g.damageEnemy(krag, Hit(1e9f, false), false)
    assertFalse(krag.alive)
    assertTrue(g.hero.act2.kragSlain)
    assertTrue(g.hero.act2.deepGateOpen)
    assertEquals(QuestStage.READY_TO_TURN_IN, g.hero.act2.galleries)
    g.use(NpcKind.GALLERY_EXIT)
    assertNotNull(g.turnInGalleries())
    assertEquals(QuestStage.COMPLETE, g.hero.act2.galleries)
    // A rest at the Lantern Hearth raises the geodes again, so Krag is warded anew.
    g.rest()
    assertTrue(g.kragWarded())
  }

  @Test fun theGalleriesStayShutUntilPipIsHome() {
    val g = engine(hero(level = 23).copy(act2 = Act2State(descentOpen = true, lantern = QuestStage.ACTIVE)))
    g.use(NpcKind.DESCENT_STAIR)
    g.use(NpcKind.GALLERY_TUNNEL)
    assertEquals(Zone.DEEPDELVE_HOLD, g.zone)
    assertFalse(g.acceptGalleries())
  }

  // ============================================================== 7. The three Act II creatures

  @Test fun theCaveCreaturesFlankDashReflectAndLeaveSpores() {
    val g = engine(hero(level = 22).copy(act2 = Act2State(descentOpen = true)))
    g.use(NpcKind.DESCENT_STAIR)
    g.use(NpcKind.WILDS_TUNNEL)
    val residents = g.deepResidents().filter { g.world.zoneAt(it.pos) == Zone.FUNGAL_WILDS }
    // Crystal-Shell Beetle: a hit that doesn't kill throws crystal splinters back at the hero.
    val beetle = residents.first { it.type == EnemyType.CRYSTAL_BEETLE }
    g.placeHero(g.world.resolve(beetle.pos + Vec2(2.5f, 0f), 0.4f))
    g.damageEnemy(beetle, Hit(10f, false), false)
    assertTrue(g.projectiles.any { it.kind == ProjectileKind.CRYSTAL_SHARD && !it.fromHero })
    assertTrue("high armour", EnemyType.CRYSTAL_BEETLE.armour >= 300)
    // Spore-Wing Bat: chasing, it drops lingering spore puffs.
    val bat = residents.first { it.type == EnemyType.SPORE_BAT }
    for (e in residents) if (e !== bat) g.damageEnemy(e, Hit(1e9f, false), false)
    g.placeHero(g.world.resolve(bat.pos + Vec2(-4f, 0f), 0.4f))
    var spores = false
    repeat(120) {
      g.hp = g.stats.maxHp.toFloat()
      g.update(0.05f, Vec2.ZERO, false)
      if (g.hazards.any { it.kind == HazardKind.SPORE_PUFF }) spores = true
    }
    assertTrue(spores)
    assertTrue(EnemyType.SPORE_BAT.speed > EnemyType.CAVE_NEWT.speed - 0.01f)
    // Cave-Newt: circles to the flank, then winds up a spear dash.
    val g2 = engine(hero(level = 22).copy(act2 = Act2State(descentOpen = true)))
    g2.use(NpcKind.DESCENT_STAIR)
    g2.use(NpcKind.WILDS_TUNNEL)
    val rs = g2.deepResidents().filter { g2.world.zoneAt(it.pos) == Zone.FUNGAL_WILDS }
    val newt = rs.first { it.type == EnemyType.CAVE_NEWT }
    for (e in rs) if (e !== newt) g2.damageEnemy(e, Hit(1e9f, false), false)
    g2.placeHero(g2.world.resolve(newt.pos + Vec2(4f, 1f), 0.4f))
    var dashed = false
    repeat(200) {
      g2.hp = g2.stats.maxHp.toFloat()
      g2.update(0.03f, Vec2.ZERO, false)
      if (newt.pendingAttack == AttackKind.SPEAR_DASH) dashed = true
    }
    assertTrue("the newt dashes in", dashed)
  }

  @Test fun everyActTwoCreatureHasABestiaryPageAndItsLevelBand() {
    for (t in listOf(EnemyType.CAVE_NEWT, EnemyType.CRYSTAL_BEETLE, EnemyType.SPORE_BAT, EnemyType.BLIGHT_GEODE, EnemyType.KRAG)) {
      assertNotNull("$t page", Bestiary.of(t))
      assertTrue("$t level ${t.level}", t.level in 21..25)
      assertTrue(t.zone.isDeep)
    }
    assertEquals(21..23, Zone.FUNGAL_WILDS.levels)
    assertEquals(23..25, Zone.CRYSTAL_GALLERIES.levels)
    assertEquals(25, EnemyType.KRAG.level)
  }

  @Test fun versionIs045() {
    val root = listOf(File("."), File("..")).first { File(it, "gradle.properties").exists() }
    assertTrue(File(root, "gradle.properties").readText().contains("froddom.version=0.45"))
    assertTrue(File(root, "CLAUDE.md").readText().contains("## Session 45"))
  }
}
