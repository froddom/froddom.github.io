package com.example.froddom

import com.example.froddom.domain.Act2State
import com.example.froddom.domain.ActTab
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.ResetArea
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.Waystone
import com.example.froddom.engine.AiState
import com.example.froddom.engine.AttackKind
import com.example.froddom.engine.CavePaths
import com.example.froddom.engine.CavePropKind
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.Deepdelve
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.GameEvent
import com.example.froddom.engine.HazardKind
import com.example.froddom.engine.Hit
import com.example.froddom.engine.KragTactics
import com.example.froddom.engine.LanternFlare
import com.example.froddom.engine.MonsterRank
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.ObstacleKind
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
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
 * Session 51: the open Sluice-Valve, Krag's hunt (wall-angle flanking, Seismic Fissures, walking round corners), Pip's portal home and his
 * Lantern Flare's burst, the Hold without fence stakes, and Region Reset in all four Act II combat regions.
 */
class Session51Test {
  private val root: File = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "gradle.properties").exists() && File(it, "shared").isDirectory }
  private fun source(path: String) = File(root, "shared/src/commonMain/kotlin/com/example/froddom/$path").readText()

  private fun engine(h: HeroState, odds: ChampionOdds = ChampionOdds.NONE) = GameEngine(h, seed = 11L, championOdds = odds, wandererChance = 0f)
  private fun GameEngine.tick(n: Int = 1, move: Vec2 = Vec2.ZERO) = repeat(n) { update(0.05f, move, false) }
  private fun GameEngine.slayIt(e: Enemy) = damageEnemy(e, Hit(1e9f, false), lifeOnHit = false)
  private fun GameEngine.heal() { hp = stats.maxHp.toFloat() }
  private fun GameEngine.quiet(vararg keep: EnemyType) =
    enemies.forEach { if (it.type !in keep) { it.hp = 0f; it.state = AiState.DEAD; it.respawnTimer = Float.POSITIVE_INFINITY } }

  private val actDone = Act2State(
    descentOpen = true, introSeen = true, lantern = QuestStage.COMPLETE, ambushes = 3, galleries = QuestStage.COMPLETE, geodes = 3, kragSlain = true,
    mycelium = QuestStage.COMPLETE, valveMask = 7, vaults = QuestStage.COMPLETE, sealMask = 7, throne = QuestStage.COMPLETE, tendrils = 3, vesperaSlain = true,
  )

  // ============================================================== 1. The open Sluice-Valve

  @Test fun aTurnedValveWearsItsOpenSpriteAtOnceAndFromASave() {
    val g = engine(hero(level = 28).copy(act2 = actDone.copy(mycelium = QuestStage.ACTIVE, valveMask = 0, throne = QuestStage.NOT_STARTED, tendrils = 0, vesperaSlain = false)))
    fun sprites(e: GameEngine) = (0 until 3).map { SpriteId.valve(e.hero.act2.valveTurned(it)).base }
    val shut = "sprite_prop_sluice_valve"
    val open = "sprite_prop_sluice_valve_open"
    assertEquals(listOf(shut, shut, shut), sprites(g))
    g.quiet()
    g.placeHero(g.world.mycelium(Deepdelve.VALVES[1]) + Vec2(0f, 1.4f))
    g.interact()
    assertEquals(listOf(shut, open, shut), sprites(g))
    assertEquals("restored from the save", listOf(shut, open, shut), sprites(engine(SaveCodec.decode(SaveCodec.encode(g.hero))!!)))
    assertTrue("the renderer asks for it", "drawProp(SpriteId.valve(turned = !active)" in source("ui/WorldRenderer.kt"))
    val f = File(root, "shared/src/commonMain/composeResources/drawable/$open.webp")
    assertTrue(f.length() in 2_000..40_000)
    assertEquals(160, SpriteManifest.frames.getValue(open).let { maxOf(it.width, it.height) })
    assertTrue(File(root, "raw_sprites/sluice_valve_open.png").exists() && open in File(root, "tools/slice_sprites.py").readText())
  }

  // ============================================================== 2. Krag's hunt

  /** Krag alone in his galleries, awake, his slam [slam] s off and his fists stilled. */
  private fun kragAt(krag: Vec2, hero: Vec2, slam: Float = 99f, geodes: Boolean = false): GameEngine {
    val g = engine(hero(level = 25))
    g.placeHero(g.world.gallery(hero))
    if (geodes) g.quiet(EnemyType.KRAG, EnemyType.BLIGHT_GEODE) else g.quiet(EnemyType.KRAG)
    g.krag.apply {
      pos = g.world.gallery(krag)
      state = AiState.CHASE
      specialTimer = slam
      attackTimer = 999f
      lungeStepTimer = 0f
    }
    return g
  }

  private fun GameEngine.behind(geodes: List<Vec2> = emptyList()) = KragTactics.wallBehind(world, pos, (pos - krag.pos).normalized(), geodes)

  @Test fun heWorksRoundToPutTheHeroBetweenHimselfAndTheWall() {
    // The hero 2.5 tiles off the hall's north wall, Krag west of them: open hall behind the hero to begin with.
    val g = kragAt(Vec2(18.5f, 14.8f + 4f), Vec2(22f, 14.8f))
    g.krag.pos = g.world.gallery(Vec2(18.5f, 14.8f))
    assertTrue("not lined up yet: ${g.behind()}", g.behind() > KragTactics.WALL_REACH)
    repeat(80) { g.heal(); g.tick() }
    assertTrue("a wall at the hero's back: ${g.behind()}", g.behind() <= KragTactics.WALL_REACH)
    assertTrue("south of the hero", g.krag.pos.y > g.pos.y + 1f)
    assertTrue("still in reach", g.krag.pos.dist(g.pos) < Enemy.GEODE_SLAM_RADIUS)
  }

  @Test fun aStandingGeodeServesAsHisWall() {
    val geode = Deepdelve.GEODES[1]
    val g = kragAt(geode + Vec2(-3.0f, -3.4f), geode + Vec2(0f, -2.6f), geodes = true)
    repeat(100) { g.heal(); g.tick() }
    val rocks = g.geodes().map { it.pos }
    assertTrue("something behind the hero: ${g.behind(rocks)}", g.behind(rocks) <= KragTactics.WALL_REACH)
  }

  @Test fun heSlamsSoonerWithAWallBehindTheHero() {
    // 2 s before the slam is ready in the open.
    val open = kragAt(Deepdelve.KRAG_HOME, Deepdelve.KRAG_HOME + Vec2(3f, 0f), slam = 2f)
    open.tick()
    assertEquals(AiState.CHASE, open.krag.state)
    val wall = kragAt(Vec2(25f, 16.5f), Vec2(25f, 17f), slam = 2f)
    wall.krag.pos = wall.world.gallery(Vec2(20.5f, 17f))
    wall.placeHero(wall.world.gallery(Vec2(17.5f, 17f)))
    wall.tick()
    assertEquals(AttackKind.GEODE_SLAM, wall.krag.pendingAttack)
  }

  @Test fun heLungesInButAHeroOnTheMoveStillOutrunsHim() {
    val g = kragAt(Deepdelve.KRAG_HOME, Deepdelve.KRAG_HOME + Vec2(4.6f, 0f))
    val from = g.krag.pos
    g.tick(6)
    assertTrue("a quick step in: ${g.krag.pos.dist(from)}", g.krag.pos.dist(from) > 1.2f)
    // Down the length of the hall: the gap grows.
    val run = kragAt(Vec2(20f, 32f), Vec2(20f, 28.5f))
    val gap = run.krag.pos.dist(run.pos)
    run.tick(50, move = Vec2(0f, -1f))
    assertTrue("$gap → ${run.krag.pos.dist(run.pos)}", run.krag.pos.dist(run.pos) > gap + 1.5f)
  }

  @Test fun theSlamLeavesAFissureThatBurnsForThreeAndAHalfSeconds() {
    val g = kragAt(Deepdelve.KRAG_HOME, Deepdelve.KRAG_HOME + Vec2(2.5f, 0f), slam = 0f)
    var guard = 0
    while (g.hazards.none { it.kind == HazardKind.SEISMIC_FISSURE } && guard++ < 60) g.tick()
    val h = g.hazards.single { it.kind == HazardKind.SEISMIC_FISSURE }
    assertEquals(3.5f, h.total, 0f)
    assertEquals("on the slam's own footprint", Enemy.GEODE_SLAM_RADIUS, h.radius, 0f)
    // Krag is held still so only the ground can hurt.
    fun lost(at: Vec2, ticks: Int): Float {
      var sum = 0f
      g.placeHero(at) // a teleport clears the ground, so the fissure is put back
      if (h.timeLeft > 0f) g.hazards += h
      repeat(ticks) {
        g.krag.stunTimer = 9f
        g.heal()
        val before = g.hp
        g.tick()
        sum += before - g.hp
      }
      return sum
    }
    val inside = h.pos + Vec2.fromAngle(h.angle, 2.6f)
    assertTrue(g.inFissure(h, inside))
    val bite = CombatEngine.mitigate(h.damage * 0.5f * CombatEngine.gapDamageTaken(h.level, g.hero.level), g.stats.armour)
    val burnt = lost(inside, 21)
    assertTrue("it burns twice in a second: $burnt, $bite a bite", burnt > bite * 1.5f && burnt < bite * 2.6f)
    assertEquals("behind him the ground is whole", 0f, lost(h.pos - Vec2.fromAngle(h.angle, 2.6f), 15), 0.01f)
    assertTrue("still open after ~2 s", h in g.hazards)
    lost(inside, 40)
    assertTrue("closed", g.hazards.none { it.kind == HazardKind.SEISMIC_FISSURE })
    assertEquals(0f, lost(inside, 20), 0.01f)
    val art = source("ui/WorldRenderer.kt").substringAfter("private fun DrawScope.drawFissure").substringBefore("private val FissureAmber")
    assertFalse("light only", "drawLine" in art || "Stroke" in art || "drawPath" in art || "drawArc" in art)
  }

  @Test fun everyGeodeGalleryIsAtLeastFiveTilesWideAllTheWay() {
    val w = World()
    val wide = CavePaths(w, w.galleryBox, 2.5f)
    for (geode in Deepdelve.GEODES) {
      // To the mouth of its gallery and in, a body 5 tiles across.
      val inside = Deepdelve.GALLERY_ROOMS.first { geode.x.toInt() in it[0] until it[2] && geode.y.toInt() in it[1] until it[3] }
      val route = wide.route(w.gallery(Deepdelve.KRAG_HOME), w.gallery(geode))
      assertTrue("a 5-tile way to $geode", route.isNotEmpty())
      val end = route.last() - w.gallery(Vec2.ZERO)
      assertTrue("$end is inside $geode's gallery", end.x > inside[0] && end.x < inside[2] && end.y > inside[1] && end.y < inside[3])
    }
  }

  @Test fun heWalksRoundEveryCornerWithoutWedgingOrTeleporting() {
    // From the hall into each gallery and from gallery to gallery, the hero waiting out of sight behind the geode.
    val stops = listOf(Vec2(29.8f, 5f), Vec2(48.6f, 13f), Vec2(43f, 7.4f), Vec2(26.2f, 41.4f), Vec2(50f, 26.5f), Vec2(42f, 16.8f))
    val starts = listOf(Deepdelve.KRAG_HOME, Vec2(38f, 20f), Vec2(42.5f, 24f), Vec2(26f, 9.5f), Vec2(30f, 36.5f))
    for (from in starts) for (to in stops) {
      val g = kragAt(from, to, geodes = true)
      val k = g.krag
      val straight = k.pos.dist(g.pos)
      var last = k.pos
      var ticks = 0
      while (ticks < 700 && !(k.pos.dist(g.pos) < Enemy.GEODE_SLAM_RADIUS && g.world.lineOfSight(k.pos, g.pos))) {
        g.heal()
        g.tick()
        k.specialTimer = 99f
        assertTrue("a jump of ${k.pos.dist(last)} from $from to $to", k.pos.dist(last) < 0.6f)
        assertEquals("keeps up the chase $from → $to at ${k.pos - g.world.gallery(Vec2.ZERO)}", AiState.CHASE, k.state)
        last = k.pos
        ticks++
      }
      assertTrue("$from → $to: stuck at ${k.pos - g.world.gallery(Vec2.ZERO)} after $ticks", ticks < 700)
      assertTrue("no dawdling: $ticks ticks for $straight tiles", ticks < straight * 2f / k.type.speed * 20f + 60)
    }
  }

  @Test fun heWalksHomeRoundTheCornersToo() {
    val g = kragAt(Vec2(47f, 14f), Vec2(4.6f, 23f), geodes = true)
    g.placeHero(g.world.holdArrival)
    var last = g.krag.pos
    repeat(460) {
      g.tick()
      assertTrue(g.krag.pos.dist(last) < 0.6f)
      last = g.krag.pos
    }
    assertTrue("home: ${g.krag.pos.dist(g.krag.home)}", g.krag.pos.dist(g.krag.home) < 3f)
  }

  // ============================================================== 3 and 4. Pip's portal and his Lantern Flare

  private fun wilds(): GameEngine {
    val g = engine(hero(level = 24).copy(act2 = Act2State(descentOpen = true, introSeen = true, lantern = QuestStage.ACTIVE)))
    g.placeHero(g.world.wildsArrival)
    g.quiet()
    g.tick()
    return g
  }

  /** Walks Pip on, beating every ambush, until [until]. */
  private fun GameEngine.escortOn(until: () -> Boolean) {
    var guard = 0
    while (!until() && guard++ < 8000) {
      escort?.let { placeHero(world.resolve(it.pos + Vec2(0.6f, 0.4f), 0.4f)) }
      heal()
      tick()
      if (!until()) escortAmbushers().filter { it.alive }.forEach { slayIt(it) }
    }
    assertTrue(until())
  }

  @Test fun atTheWatchpostPipOpensAPortalToTheHoldAndStepsThrough() {
    val g = wilds()
    assertNull(g.world.fieldPortal)
    g.escortOn { g.hero.act2.lantern == QuestStage.READY_TO_TURN_IN }
    assertNull(g.escort)
    val portal = g.world.npcs.single { it.kind == NpcKind.FIELD_PORTAL }
    assertEquals(Zone.FUNGAL_WILDS, g.world.zoneAt(portal.pos))
    assertTrue("beside the Watchpost", portal.pos.dist(g.world.watchpost) < 3.5f)
    assertEquals("Deepdelve Lantern-Hold", g.portalHub)
    assertTrue(g.events.any { it is GameEvent.Banner && "Town Portal" in (it.sub ?: "") })
    assertTrue("he says goodbye", g.floats.any { "We did it" in it.text })
    val pip = g.pipFarewell!!
    val from = pip.pos
    g.tick(20)
    assertEquals("a moment for his words", 0f, pip.pos.dist(from), 0f)
    g.tick(60)
    assertNull("gone through", g.pipFarewell)
    assertTrue("home for the turn-in", g.pipAtHome())
    // The hero may stay and explore, and the portal waits; then one step home.
    assertEquals(Zone.FUNGAL_WILDS, g.zone)
    assertTrue(g.hero.act2.galleriesOpen)
    g.placeHero(portal.pos + Vec2(0f, 1f))
    assertEquals("To the Hold", g.interaction()?.label)
    g.interact()
    assertEquals(Zone.DEEPDELVE_HOLD, g.zone)
    assertNotNull(g.turnInLantern())
  }

  @Test fun theFlareBurstsForTwoThirdsOfASecondBelowHalfHealth() {
    val g = wilds()
    g.escortOn { g.escort!!.ambush == 0 }
    val pip = g.escort!!
    val foe = g.escortAmbushers().first { it.alive }
    foe.pos = pip.pos + Vec2(1f, 0f)
    pip.hp = Deepdelve.PIP_HP * 0.56f
    g.tick()
    assertNull("not above half", pip.flareProgress(g.time))
    pip.hp = Deepdelve.PIP_HP * 0.49f
    g.tick()
    assertNotNull(pip.flareProgress(g.time))
    assertTrue("golden sparks over the stunned", foe.dazzled && foe.stunTimer > 1.3f)
    g.tick(10)
    assertNotNull("still bursting at 0.5 s", pip.flareProgress(g.time))
    g.tick(4)
    assertNull("over by 0.7 s", pip.flareProgress(g.time))
    g.tick(20)
    assertFalse("the sparks go with the stun", foe.dazzled)
    assertTrue("no hard-edged ring", "WARD_PULSE" !in source("engine/GameEngine.kt").substringAfter("private fun lanternFlare").substringBefore("private fun resetEscortRun"))
  }

  @Test fun theBurstIsAHopASwellAndAWaveOfMotes() {
    assertEquals(0.65f, LanternFlare.SECONDS, 0f)
    assertTrue(LanternFlare.MOTES in 24..32)
    assertEquals(1f, LanternFlare.scale(0f), 0f)
    assertEquals(1f, LanternFlare.scale(1f), 0f)
    assertEquals(1.18f, (0..100).maxOf { LanternFlare.scale(it / 100f) }, 0.001f)
    assertTrue((0..100).maxOf { LanternFlare.hop(it / 100f) } > 0.2f)
    assertTrue((1..100).all { LanternFlare.reach(it / 100f) >= LanternFlare.reach((it - 1) / 100f) })
    assertEquals("out to the knockback's edge", Deepdelve.FLARE_RADIUS, LanternFlare.reach(1f), 0.001f)
    val end = List(LanternFlare.MOTES) { LanternFlare.mote(it, 1f) }
    assertTrue(end.all { it.offset.length in 3f..5.6f && it.alpha == 0f })
  }

  // ============================================================== 5. No fence stakes in the Hold

  @Test fun noFenceStakesStandInTheLanternHold() {
    val w = World()
    val allowed = setOf(
      ObstacleKind.CAVE_MUSHROOMS, ObstacleKind.CAVE_CRYSTAL, ObstacleKind.MINE_CART, ObstacleKind.SMITHY, ObstacleKind.ANVIL, ObstacleKind.FORGE,
      ObstacleKind.STALL, ObstacleKind.STORE_CRATE, ObstacleKind.STORE_BARREL, ObstacleKind.LANTERN,
    )
    assertEquals(emptySet<ObstacleKind>(), w.fixedObstacles.filter { w.zoneAt(it.pos) == Zone.DEEPDELVE_HOLD }.map { it.kind }.toSet() - allowed)
    assertTrue(CavePropKind.entries.none { "TIMBER" in it.name } && ObstacleKind.entries.none { "TIMBER" in it.name })
    assertTrue("no palisade piece near the caverns", w.palisade.pieces.none { w.zoneAt(it.feet).isDeep })
    assertFalse("the palisade is drawn in Oakhaven only", "PALISADE" in source("ui/WorldRenderer.kt"))
  }

  // ============================================================== 6. Region Reset in Act II

  private val deep = mapOf(
    ResetArea.WILDS to Zone.FUNGAL_WILDS, ResetArea.GALLERIES to Zone.CRYSTAL_GALLERIES,
    ResetArea.HALLS to Zone.RUNESAW_HALLS, // Session 79
    ResetArea.MYCELIUM to Zone.SUNKEN_MYCELIUM, ResetArea.VAULTS to Zone.PETRIFIED_VAULTS, ResetArea.THRONE to Zone.HOLLOW_THRONE,
  )
  private fun atHoldStone(h: HeroState, odds: ChampionOdds = ChampionOdds.NONE) = engine(h, odds).also { it.placeHero(it.world.waystoneArrival(Waystone.DEEPDELVE)) }

  @Test fun everyCombatRegionOfEveryActCanBeResetAndNoHub() {
    // The rule in DESIGN_STANDARDS.md: a zone without a reset area is a hub, or an arena that is made anew on every visit.
    val without = Zone.entries.filter { GameEngine.resetAreaOf(it) == null }.toSet()
    assertEquals(setOf(Zone.OAKHAVEN_WATCH, Zone.DEEPDELVE_HOLD, Zone.SHATTERED_RIFT, Zone.STAR_VISION, Zone.PROVING_GROUND), without)
    assertEquals(deep.keys.toList(), ResetArea.inTab(ActTab.ACT_II))
    for ((area, z) in deep) assertEquals(area, GameEngine.resetAreaOf(z))
    assertTrue(Zone.DEEPDELVE_HOLD.safe)
    assertTrue("Every non-hub combat region in every Act must be registered in the Region Reset system" in File(root, "DESIGN_STANDARDS.md").readText().replace(Regex("\\s+"), " "))
    assertTrue("ResetArea.inTab(tab)" in source("ui/NpcDialogs.kt"))
  }

  @Test fun aResetBringsBackEveryFoeOfThatRegionAlone() {
    for ((area, z) in deep) {
      val g = atHoldStone(hero(level = 29).copy(act2 = actDone))
      val wards = setOf(EnemyType.BLIGHT_GEODE, EnemyType.VOID_TENDRIL, EnemyType.AMBER_CHRYSALIS)
      val all = g.deepResidents()
      all.forEach { it.hp = 0f; it.state = AiState.DEAD; it.respawnTimer = Float.POSITIVE_INFINITY }
      g.dropGold(5, g.world.wilds(Vec2(30f, 14f)))
      assertTrue("$area", g.resetArea(area))
      for (e in all) {
        val here = g.world.zoneAt(e.home) == z
        assertEquals("$area: ${e.type} of ${g.world.zoneAt(e.home)}", here && e.type !in wards, e.alive)
        if (e.alive) { assertEquals(e.maxHp, e.hp, 0f); assertEquals(e.home, e.pos) }
      }
      assertEquals("its loot is gone", area != ResetArea.WILDS, g.drops.isNotEmpty())
      assertEquals("the hero stays in the Hold", Zone.DEEPDELVE_HOLD, g.zone)
      assertEquals("quests and valves untouched", actDone, g.hero.act2)
      assertTrue(g.world.canalDrained)
    }
  }

  @Test fun elitesAreRolledAfreshOnReset() {
    val g = atHoldStone(hero(level = 29).copy(act2 = actDone), ChampionOdds(magicPack = 1f, rare = 0f))
    for ((area, z) in deep) {
      val pack = (g.deepResidents() + g.hallsGarrison()).filter { g.world.zoneAt(it.home) == z && !it.type.isTotem && !it.type.isBoss && !it.type.alwaysNamed && it.type != EnemyType.KRAG }
      pack.forEach { it.promote(MonsterRank.NORMAL); g.slayIt(it) }
      assertTrue(g.resetArea(area))
      assertTrue("$area has Elites again", pack.any { it.alive && it.isChampion })
    }
  }

  @Test fun kragComesBackUnwardedOnceHisQuestIsWon() {
    val g = atHoldStone(hero(level = 25).copy(act2 = actDone))
    fun fightKrag(): Enemy {
      val k = g.krag
      g.placeHero(g.world.gallery(Deepdelve.KRAG_HOME + Vec2(3f, 0f)))
      assertTrue(k.alive)
      assertFalse("no geodes to break again", g.kragWarded())
      g.slayIt(k)
      assertFalse(k.alive)
      return k
    }
    fightKrag()
    g.placeHero(g.world.waystoneArrival(Waystone.DEEPDELVE))
    assertTrue(g.resetArea(ResetArea.GALLERIES))
    assertEquals(g.krag.maxHp, g.krag.hp, 0f)
    fightKrag()
    // With his quest still to be won, the geodes stand again: there is still something to do.
    val early = atHoldStone(hero(level = 25).copy(act2 = Act2State(descentOpen = true, lantern = QuestStage.COMPLETE, galleries = QuestStage.ACTIVE)))
    early.geodes().forEach { early.slayIt(it) }
    assertTrue(early.resetArea(ResetArea.GALLERIES))
    assertTrue(early.kragWarded())
  }

  @Test fun vesperaComesBackReadyToFightAndStaysSoThroughADeathAndAReload() {
    val g = atHoldStone(hero(level = 29).copy(act2 = actDone))
    g.slayIt(g.vespera)
    assertTrue(g.resetArea(ResetArea.THRONE))
    fun awake(e: GameEngine): Boolean {
      e.placeHero(e.world.throne(Deepdelve.VESPERA_HOME) + Vec2(-6f, 0f))
      e.tick(2)
      return e.vespera.alive && e.vespera.awake && !e.vesperaWarded()
    }
    assertTrue(awake(g))
    g.hurtHero(1e9f, null, pierce = true)
    repeat(200) { g.tick() }
    assertFalse(g.heroDead)
    assertTrue("after a death", awake(g))
    assertTrue("after a reload", awake(engine(SaveCodec.decode(SaveCodec.encode(g.hero))!!)))
    // Before her fall, Tendrils still standing stay to be severed.
    val early = atHoldStone(hero(level = 29).copy(act2 = actDone.copy(throne = QuestStage.ACTIVE, tendrils = 1, vesperaSlain = false)))
    assertTrue(early.resetArea(ResetArea.THRONE))
    assertEquals(2, early.tendrils().count { it.alive })
  }

  @Test fun aRegionOpensForResetWithItsWayInAndResettingTheWildsRestartsPip() {
    val fresh = atHoldStone(hero(level = 22).copy(act2 = Act2State(descentOpen = true)))
    assertEquals(listOf(ResetArea.WILDS), ResetArea.inTab(ActTab.ACT_II).filter { fresh.areaUnlocked(it) })
    assertFalse(fresh.resetArea(ResetArea.THRONE))
    assertTrue(ResetArea.inTab(ActTab.ACT_II).none { atHoldStone(hero(level = 5)).areaUnlocked(it) })
    val g = wilds()
    g.escortOn { g.escort!!.ambush == 1 }
    g.placeHero(g.world.waystoneArrival(Waystone.FUNGAL_WILDS))
    assertTrue(g.resetArea(ResetArea.WILDS))
    assertNull(g.escort)
    assertTrue(g.escortAmbushers().none { it.alive })
    g.tick()
    assertEquals(g.world.pipRoad[0], g.escort!!.pos)
    assertEquals(0, g.hero.act2.ambushes)
  }

  @Test fun versionIs051OrLater() {
    val v = Regex("froddom.version=0\\.(\\d+)").find(File(root, "gradle.properties").readText())!!.groupValues[1].toInt()
    assertTrue(v >= 51)
    assertTrue("archived in Session 57", File(root, "CHANGELOG.md").readText().contains("## Session 51"))
  }
}
