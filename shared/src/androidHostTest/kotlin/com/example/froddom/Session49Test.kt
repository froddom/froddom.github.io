package com.example.froddom

import com.example.froddom.engine.RunesawHalls
import com.example.froddom.domain.Act2State
import com.example.froddom.domain.ActPacing
import com.example.froddom.domain.ActTab
import com.example.froddom.domain.DevPreset
import com.example.froddom.domain.ElderStep
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.QuestBadge
import com.example.froddom.domain.QuestBadges
import com.example.froddom.domain.QuestGiver
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RegionQuest
import com.example.froddom.domain.RegionQuestState
import com.example.froddom.domain.RiftState
import com.example.froddom.domain.Rifts
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.Slot
import com.example.froddom.domain.Waystone
import com.example.froddom.domain.elderDialogue
import com.example.froddom.engine.AiState
import com.example.froddom.engine.AttackKind
import com.example.froddom.engine.Bestiary
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.Deepdelve
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.GameEvent
import com.example.froddom.engine.HazardKind
import com.example.froddom.engine.Hit
import com.example.froddom.engine.Lair
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.ObstacleKind
import com.example.froddom.engine.ProjectileKind
import com.example.froddom.engine.TrapPattern
import com.example.froddom.engine.TrapPhase
import com.example.froddom.engine.Traps
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import com.example.froddom.ui.Act2Badge
import com.example.froddom.ui.CreatureArt
import com.example.froddom.ui.SpriteId
import com.example.froddom.ui.SpriteManifest
import java.io.File
import kotlin.math.PI
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Session 49: Act II's finale (Quests VII and VIII, Matriarch Vespera, Rift Tiers 5–8 and iLvl 30), the single-run escort, the act-aware
 * Town Portal, the furnished Lantern-Hold, Act tabs, the Elder's way down, Vane's harder circles and slowing clones, TESTING43 at Lv 29.
 */
class Session49Test {
  private val root: File = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "gradle.properties").exists() && File(it, "shared").isDirectory }
  private fun source(path: String) = File(root, "shared/src/commonMain/kotlin/com/example/froddom/$path").readText()

  private val deepDone = Act2State(
    descentOpen = true, introSeen = true, lantern = QuestStage.COMPLETE, ambushes = 3, galleries = QuestStage.COMPLETE, geodes = 3, kragSlain = true,
  )

  private fun engine(h: HeroState) = GameEngine(h, seed = 11L, championOdds = ChampionOdds.NONE, wandererChance = 0f)
  private fun GameEngine.tick(n: Int = 1) = repeat(n) { update(0.05f, Vec2.ZERO, false) }
  private fun GameEngine.slayIt(e: Enemy) = damageEnemy(e, Hit(1e9f, false), lifeOnHit = false)
  private fun GameEngine.toasts() = events.filterIsInstance<GameEvent.Toast>().map { it.text }
  private fun GameEngine.use(kind: NpcKind, id: Int = 0) {
    val n = world.npcs.first { it.kind == kind && it.id == id }
    placeHero(n.pos + Vec2(0f, 0.6f))
    interact()
    update(0.016f, Vec2.ZERO, false)
  }
  /** Everyone but [keep] is put to sleep for good. */
  private fun GameEngine.quiet(vararg keep: EnemyType) = enemies.forEach { if (it.type !in keep) { it.hp = 0f; it.state = AiState.DEAD; it.respawnTimer = Float.POSITIVE_INFINITY } }

  // ============================================================== 1. Quest V: one unbroken run, and the Lantern Flare

  private fun wilds(): GameEngine {
    val g = engine(hero(level = 24).copy(act2 = Act2State(descentOpen = true, introSeen = true, lantern = QuestStage.ACTIVE)))
    g.placeHero(g.world.wildsArrival)
    g.quiet()
    g.tick()
    return g
  }

  /** Walks Pip on until ambush [n] springs. */
  private fun GameEngine.walkToAmbush(n: Int) {
    var guard = 0
    while (escort!!.ambush != n && guard++ < 6000) {
      placeHero(world.resolve(escort!!.pos + Vec2(0.6f, 0.4f), 0.4f))
      hp = stats.maxHp.toFloat()
      tick()
      if (escort!!.ambush in 0 until n) { escortAmbushers().filter { it.alive }.forEach { slayIt(it) }; tick() }
    }
    assertEquals(n, escort!!.ambush)
  }

  @Test fun pipHasTenPercentMoreHealthAndAFallSendsTheWholeRunBackToTheTrailhead() {
    assertEquals(1400f * 1.1f, Deepdelve.PIP_HP, 0.01f)
    val g = wilds()
    g.walkToAmbush(2)
    assertEquals(2, g.hero.act2.ambushes)
    val foe = g.escortAmbushers().first { it.alive }
    foe.pos = g.escort!!.pos
    g.escort!!.flareUsed = true
    g.escort!!.hp = 0.5f
    g.tick()
    // He is at the head of the trail, whole, with every ambush ahead of him again and his flare ready.
    val pip = g.escort!!
    assertEquals(g.world.pipRoad.first(), pip.pos)
    assertEquals(0, pip.waypoint)
    assertEquals(Deepdelve.PIP_HP, pip.hp, 0f)
    assertEquals(-1, pip.ambush)
    assertFalse(pip.flareUsed)
    assertEquals(0, g.hero.act2.ambushes)
    assertEquals("still on the quest: try again at once", QuestStage.ACTIVE, g.hero.act2.lantern)
    assertTrue(g.escortAmbushers().none { it.alive })
    // Straight into another run, from ambush 1.
    g.walkToAmbush(0)
  }

  @Test fun leavingTheWildsOrAnOldCheckpointAlsoStartsTheRunOver() {
    val g = wilds()
    g.walkToAmbush(1)
    assertEquals(1, g.hero.act2.ambushes)
    g.placeHero(g.world.holdArrival)
    g.tick()
    assertNull(g.escort)
    assertEquals(0, g.hero.act2.ambushes)
    // A save made halfway along before Session 49.
    val old = engine(hero(level = 24).copy(act2 = Act2State(descentOpen = true, lantern = QuestStage.ACTIVE, ambushes = 2)))
    old.placeHero(old.world.wildsArrival)
    old.tick()
    assertEquals(old.world.pipRoad.first(), old.escort!!.pos)
    assertEquals(0, old.hero.act2.ambushes)
  }

  @Test fun theLanternFlareThrowsBackAndStunsOnceARunBelowHalfHealth() {
    val g = wilds()
    g.walkToAmbush(0)
    val pip = g.escort!!
    val foes = g.escortAmbushers().filter { it.alive }
    foes.forEachIndexed { i, e -> e.pos = g.world.resolve(pip.pos + Vec2.fromAngle(i * 2.1f, 0.9f), e.type.radius) }
    val before = foes.associateWith { it.pos.dist(pip.pos) }
    pip.hp = Deepdelve.PIP_HP * 0.52f
    g.tick()
    assertFalse("not above half", pip.flareUsed)
    pip.hp = Deepdelve.PIP_HP * 0.5f
    foes.forEachIndexed { i, e -> e.pos = g.world.resolve(pip.pos + Vec2.fromAngle(i * 2.1f, 0.9f), e.type.radius) }
    g.tick()
    assertTrue(pip.flareUsed)
    for (e in foes) {
      assertEquals("stunned for 1.5 s", 1.5f, e.stunTimer, 0.06f)
      assertTrue("${e.type} thrown back: ${before[e]} → ${e.pos.dist(pip.pos)}", e.pos.dist(pip.pos) > before.getValue(e) + 1f)
    }
    // Only once: the next time he is hurt nothing happens.
    foes.forEach { it.stunTimer = 0f; it.pos = pip.pos }
    pip.hp = Deepdelve.PIP_HP * 0.3f
    g.tick()
    assertTrue(foes.all { it.stunTimer <= 0f })
  }

  // ============================================================== 2. The act-aware Town Portal

  @Test fun aPortalFromAnyActTwoRegionLeadsToTheLanternHoldAndBackToTheSameSpot() {
    val spots = listOf(
      Zone.FUNGAL_WILDS to { w: World -> w.wildsArrival }, Zone.CRYSTAL_GALLERIES to { w: World -> w.galleryArrival },
      Zone.SUNKEN_MYCELIUM to { w: World -> w.myceliumArrival }, Zone.HOLLOW_THRONE to { w: World -> w.throneArrival },
    )
    for ((zone, at) in spots) {
      val g = engine(hero(level = 28).copy(act2 = deepDone))
      g.placeHero(at(g.world))
      g.quiet()
      assertEquals(zone, g.zone)
      assertNull(g.townPortalBlocker())
      assertTrue("$zone", g.openTownPortal())
      assertEquals("Deepdelve Lantern-Hold", g.portalHub)
      assertEquals("To the Hold", g.interaction()?.label)
      val from = g.pos
      g.placeHero(g.world.fieldPortal!!)
      g.placeHero(from)
      assertTrue(g.takeFieldPortal())
      assertEquals("$zone's portal", Zone.DEEPDELVE_HOLD, g.zone)
      assertTrue("beside its other end", g.pos.dist(g.world.hubPortalSpot) < 1.6f)
      val back = g.world.npcs.single { it.kind == NpcKind.RETURN_PORTAL }
      assertEquals(Zone.DEEPDELVE_HOLD, g.world.zoneAt(back.pos))
      assertTrue(g.takeReturnPortal())
      assertEquals(zone, g.zone)
      assertTrue("the exact spot", g.pos.dist(from) < 0.05f)
    }
  }

  @Test fun actOnePortalsStillLeadToOakhavenAndAnActTwoOneReplacesThem() {
    val g = engine(hero(level = 28).copy(act2 = deepDone))
    g.placeHero(g.world.cryptArrival)
    g.quiet()
    assertTrue(g.openTownPortal())
    assertEquals("Oakhaven Watch", g.portalHub)
    assertTrue(g.takeFieldPortal())
    assertEquals(Zone.OAKHAVEN_WATCH, g.zone)
    assertTrue(g.pos.dist(g.world.returnPortalArrival) < 0.6f)
    // Now one from the caverns: the only Return Portal moves to the Hold.
    g.placeHero(g.world.wildsArrival)
    assertTrue(g.openTownPortal())
    assertEquals(Zone.DEEPDELVE_HOLD, g.world.zoneAt(g.world.npcs.single { it.kind == NpcKind.RETURN_PORTAL }.pos))
  }

  // ============================================================== 3. Art: sealed gate, floors, the furnished Hold

  @Test fun theFiveNewSpritesAreSlicedAtTheirSizesAndWired() {
    val drawables = File(root, "shared/src/commonMain/composeResources/drawable")
    val sizes = mapOf(
      "sprite_prop_sealed_gate" to 160, "sprite_boss_vespera" to 200, "sprite_prop_void_tendril" to 160, "sprite_prop_sluice_valve" to 160,
      "sprite_enemy_crystal_salamander" to 160,
    )
    for ((n, px) in sizes) {
      assertTrue("$n.webp", File(drawables, "$n.webp").length() > 1000)
      val m = SpriteManifest.frames.getValue(n)
      assertEquals("$n long side", px, maxOf(m.width, m.height))
      assertTrue("$n is wired", SpriteId.entries.any { it.base == n })
    }
    assertEquals(SpriteId.VESPERA, CreatureArt.of(EnemyType.VESPERA).sprite)
    assertEquals(SpriteId.VOID_TENDRIL, CreatureArt.of(EnemyType.VOID_TENDRIL).sprite)
    assertEquals(SpriteId.CRYSTAL_SALAMANDER, CreatureArt.of(EnemyType.CRYSTAL_SALAMANDER).sprite)
    for (sheet in listOf("sealed_gate.png", "act2_finale_boss.png")) assertTrue(sheet, File(root, "raw_sprites/$sheet").exists())
    val slicer = File(root, "tools/slice_sprites.py").readText()
    for (n in sizes.keys) assertTrue("$n is in the slicer", n in slicer)
  }

  @Test fun sealedDoorwaysAndArenaGatesDrawThePortcullisNotCodeDrawnThorns() {
    val props = source("ui/PropArt.kt")
    val door = props.substringAfter("fun DrawScope.drawCryptEntrance").substringBefore("/** The Coppermill sluice-gate")
    assertTrue("drawSealedGate" in door && "SpriteId.SEALED_GATE" in door)
    assertFalse("no zigzag lines or thorn spikes across the doorway", "drawLine" in door || "drawThornSpike" in door)
    val world = source("ui/WorldRenderer.kt")
    assertTrue("sealed lairs too", "drawSealedGate(cam.s(at)" in world)
    assertFalse("Knotted roots" in world || "Bone portcullis" in world)
    // The cavern floor and walls are laid without a single line, and Krag's and Vespera's wards are light, not beams.
    val floor = world.substringAfter("private fun DrawScope.drawCaveFloor").substringBefore("Bioluminescent light in the caverns")
    assertFalse("drawLine" in floor)
    val wards = world.substringAfter("private fun DrawScope.drawGeodeWard")
    assertFalse("drawLine" in wards)
    assertTrue(File(root, "CLAUDE.md").readText().contains("NEVER draw cartoony vector props, zigzags, beams, or barricades in Compose Canvas code"))
  }

  @Test fun hollisHasAForgeAndWickAMarketAndEveryoneCanStillBeReached() {
    val w = World()
    fun near(at: Vec2, r: Float = 6f) = w.fixedObstacles.filter { it.pos.dist(w.hold(at)) < r }.map { it.kind }
    val smith = near(Deepdelve.HOLD_SMITH)
    for (k in listOf(ObstacleKind.ANVIL, ObstacleKind.FORGE, ObstacleKind.SMITHY, ObstacleKind.LANTERN)) assertTrue("$k by Hollis", k in smith)
    val trader = near(Deepdelve.HOLD_TRADER)
    for (k in listOf(ObstacleKind.STALL, ObstacleKind.STORE_CRATE, ObstacleKind.STORE_BARREL, ObstacleKind.MINE_CART, ObstacleKind.LANTERN)) assertTrue("$k by Wick", k in trader)
    val hold = w.fixedObstacles.filter { w.zoneAt(it.pos) == Zone.DEEPDELVE_HOLD }.groupingBy { it.kind }.eachCount()
    assertTrue("$hold", hold.getValue(ObstacleKind.CAVE_CRYSTAL) >= 3 && hold.getValue(ObstacleKind.CAVE_MUSHROOMS) >= 4)
    // Nothing is buried in a wall, on an NPC, or in the way of the portal.
    for (o in w.fixedObstacles.filter { w.zoneAt(it.pos).isDeep }) {
      assertFalse("${o.kind} at ${o.pos} in the rock", w.isSolidAt(o.pos))
      for (n in w.npcs.filter { w.zoneAt(it.pos).isDeep }) assertTrue("${o.kind} on ${n.kind}", n.pos.dist(o.pos) > o.radius + 0.35f)
    }
    val g = engine(hero(level = 28).copy(act2 = deepDone))
    g.placeHero(g.world.hold(Deepdelve.HOLD_PORTAL) + Vec2(0f, 1.2f))
    for (n in g.world.npcs.filter { g.world.zoneAt(it.pos) == Zone.DEEPDELVE_HOLD }) {
      val stands = (0 until 16).map { n.pos + Vec2.fromAngle(it * PI.toFloat() / 8f, 1.1f) }
      assertTrue("a path to ${n.kind} ${n.id}", stands.any { !g.world.isSolidAt(it) && g.world.resolve(it, 0.4f).dist(it) < 0.05f && g.world.walkable(g.pos, it) })
    }
  }

  // ============================================================== 4. Act tabs

  @Test fun waystonesAndQuestsAreTabbedByActAndOpenOnTheActTheHeroStandsIn() {
    val plain = hero(level = 20)
    val tester = DevPreset.newHero(HeroProfile.create("TESTING43", HeroClass.PALADIN))
    assertEquals(listOf(ActTab.ACT_I, ActTab.ACT_II, ActTab.ACT_III, ActTab.ACT_IV), ActTab.waystones(plain))
    assertEquals(listOf(ActTab.ACT_I, ActTab.ACT_II, ActTab.ACT_III, ActTab.ACT_IV, ActTab.DEV), ActTab.waystones(tester))
    assertEquals(listOf("Act I", "Act II", "Act III", "Act IV"), ActTab.QUESTS.map { it.label })
    assertEquals(listOf(Waystone.OAKHAVEN, Waystone.BRIAR_CROSSING, Waystone.ABBEY_CAUSEWAY, Waystone.SUNKEN_ABBEY, Waystone.COPPERMILL_FOUNDRY, Waystone.KINGS_HIGHROAD), Waystone.inTab(ActTab.ACT_I))
    assertEquals(
      listOf(Waystone.DEEPDELVE, Waystone.FUNGAL_WILDS, Waystone.CRYSTAL_GALLERIES, Waystone.RUNESAW_HALLS, Waystone.SUNKEN_MYCELIUM, Waystone.PETRIFIED_VAULTS, Waystone.HOLLOW_THRONE), Waystone.inTab(ActTab.ACT_II),
    )
    assertEquals("every stone is on one tab", Waystone.entries.toSet(), (Waystone.inTab(ActTab.ACT_I) + Waystone.inTab(ActTab.ACT_II) + Waystone.inTab(ActTab.ACT_III) + Waystone.inTab(ActTab.ACT_IV)).toSet())
    for (z in Zone.entries) assertEquals("$z", if (z.isDeep) ActTab.ACT_II else if (z.isSpire) ActTab.ACT_III else if (z.isAstral) ActTab.ACT_IV else ActTab.ACT_I, z.actTab)
    // Both screens use the tabs and start from the hero's zone; the Proving Ground row is on the Dev tab only.
    val dialogs = source("ui/NpcDialogs.kt")
    assertTrue("mutableStateOf(g.zone.actTab)" in dialogs && "ActTabs(ActTab.waystones(hero), tab)" in dialogs)
    assertTrue("if (tab == ActTab.DEV && hero.provingGround) ProvingGroundRow" in dialogs)
    val drawer = source("ui/HeroDrawer.kt")
    assertTrue("QuestTab(hero, g.zone.actTab)" in drawer && "ActTabs(ActTab.QUESTS, tab)" in drawer)
  }

  @Test fun everyActTwoRegionHasAWaystoneThatAttunesAndCarries() {
    val g = engine(hero(level = 28).copy(act2 = deepDone))
    g.quiet()
    val zones = mapOf(
      Waystone.FUNGAL_WILDS to Zone.FUNGAL_WILDS, Waystone.CRYSTAL_GALLERIES to Zone.CRYSTAL_GALLERIES, Waystone.SUNKEN_MYCELIUM to Zone.SUNKEN_MYCELIUM,
      Waystone.HOLLOW_THRONE to Zone.HOLLOW_THRONE,
    )
    for ((w, z) in zones) {
      assertFalse(Waystone.attuned(g.hero, w))
      g.placeHero(g.world.waystoneArrival(w))
      assertEquals(z, g.zone)
      assertFalse("$w's arrival is open floor", g.world.isSolidAt(g.pos))
      g.tick()
      assertTrue("$w attunes", Waystone.attuned(g.hero, w))
    }
    for ((w, z) in zones) { assertTrue(g.travel(w)); assertEquals(z, g.zone) }
  }

  // ============================================================== 5. The Elder's two steps

  private fun crowned(): HeroState = endgameHero(22).let { h ->
    h.copy(
      foundryQuest = RegionQuestState(QuestStage.COMPLETE, 14, true), highroadQuest = RegionQuestState(QuestStage.COMPLETE, 16, true),
      story = h.story.copy(crownReforged = true),
    )
  }

  @Test fun theElderExplainsTheRiftsThenOffersTheWayDown() {
    val before = endgameHero(22).let { h -> h.copy(story = h.story.copy(crownReforged = false)) }
    assertNull(ElderStep.next(before))
    val h = crowned()
    assertEquals(QuestBadge.AVAILABLE, QuestBadges.of(h, QuestGiver.ELDER))
    assertEquals(ElderStep.RIFTS, ElderStep.next(h))
    assertTrue("Shattered Crown Rifts" in elderDialogue(h))
    val g = engine(h)
    assertFalse("not before the first talk", g.chooseAct(true))
    assertTrue(g.hearRiftTalk())
    assertEquals("a second ! at once", QuestBadge.AVAILABLE, QuestBadges.of(g.hero, QuestGiver.ELDER))
    assertEquals(ElderStep.ACT_II, ElderStep.next(g.hero))
    assertTrue("Waystone" in elderDialogue(g.hero) && "Deepdelve Lantern-Hold" in elderDialogue(g.hero))
    assertEquals("Go to Act II" to "Stay in Act I", ElderStep.GO to ElderStep.STAY)
    val dialogs = source("ui/NpcDialogs.kt")
    assertTrue("ElderStep.GO" in dialogs && "ElderStep.STAY" in dialogs)
    // His steps survive a save.
    assertEquals(g.hero.act2, SaveCodec.decode(SaveCodec.encode(g.hero))!!.act2)
  }

  @Test fun goTeleportsToTheHoldAndStayLeavesItsWaystoneReady() {
    val go = engine(crowned())
    go.hearRiftTalk()
    assertTrue(go.chooseAct(go = true))
    assertEquals(Zone.DEEPDELVE_HOLD, go.zone)
    assertTrue(Waystone.attuned(go.hero, Waystone.DEEPDELVE))
    assertTrue(go.hero.act2.introSeen)
    assertNull(ElderStep.next(go.hero))

    val stay = engine(crowned())
    stay.hearRiftTalk()
    val at = stay.pos
    assertTrue(stay.chooseAct(go = false))
    assertEquals(Zone.OAKHAVEN_WATCH, stay.zone)
    assertEquals(at, stay.pos)
    assertNull(ElderStep.next(stay.hero))
    assertNull(Waystone.travelBlocker(stay.hero, Waystone.DEEPDELVE))
    stay.placeHero(stay.world.waystoneArrival(Waystone.OAKHAVEN))
    assertTrue(stay.travel(Waystone.DEEPDELVE))
    // The Descent Stair still works, as the other way down.
    stay.use(NpcKind.HOLD_STAIR)
    assertEquals(Zone.INQUISITORS_COURT, stay.zone)
    stay.use(NpcKind.DESCENT_STAIR)
    assertEquals(Zone.DEEPDELVE_HOLD, stay.zone)
  }

  // ============================================================== 6. Vane

  private fun court(): Pair<GameEngine, Enemy> {
    val g = engine(endgameHero(21).copy(foundryQuest = RegionQuestState(QuestStage.COMPLETE, 14, true), highroadQuest = RegionQuestState().accept(RegionQuest.HIGHROAD)))
    assertTrue(g.enterLair(Lair.INQUISITORS_COURT))
    g.quiet(EnemyType.INQUISITOR_VANE)
    val v = g.inquisitor
    v.pos = g.world.lair(Lair.INQUISITORS_COURT).arenaCenter
    v.state = AiState.CHASE
    v.stepTimer = 999f
    g.placeHero(v.pos + Vec2(-4f, 0f))
    g.tick(2)
    return g to v
  }

  @Test fun judgmentCirclesHitBetweenThirtyFiveAndFortyPercentHarder() {
    assertTrue("${GameEngine.CIRCLE_SHARE / 0.55f}", GameEngine.CIRCLE_SHARE / 0.55f in 1.35f..1.40f)
    val (g, v) = court()
    val c = g.castJudgmentCircles(v, 1).single()
    assertEquals(CombatEngine.bossSlamHit(AttackKind.JUDGEMENT, v.level) * GameEngine.CIRCLE_SHARE, c.damage, 0.5f)
  }

  @Test fun phaseThreeCallsClonesWhoseBladesSlowForASecondAndAHalf() {
    val (g, v) = court()
    g.liveAcolytes().forEach { g.slayIt(it) }
    g.tick()
    v.hp = v.maxHp * 0.25f
    g.tick()
    assertEquals(GameEngine.PHASE_3_CLONES, g.liveClones().size)
    // One clone, toe to toe; everyone else away.
    val clone = g.liveClones().first()
    g.quiet(EnemyType.VANE_SHADOW)
    g.liveClones().drop(1).forEach { it.hp = 0f; it.state = AiState.DEAD }
    val free = g.heroMoveSpeed()
    clone.pos = g.pos + Vec2(1f, 0f)
    clone.attackTimer = 0f
    var t = 0
    while (g.cloneSlowTimer <= 0f && t++ < 200) { g.hp = g.stats.maxHp.toFloat(); g.projectiles.clear(); g.hazards.clear(); g.tick() }
    assertTrue("a clone's cut slows", g.cloneSlowTimer > 0f)
    assertEquals(1.5f, g.cloneSlowTimer, 0.06f)
    assertEquals(free * 0.75f, g.heroMoveSpeed(), 0.01f)
    clone.hp = 0f; clone.state = AiState.DEAD
    g.tick(31)
    assertEquals("and wears off", free, g.heroMoveSpeed(), 0.01f)
  }

  // ============================================================== 7. The Crystal Salamander

  @Test fun theSalamanderBlocksFromTheFrontAndIsOpenFromBehindOrMidThrust() {
    val g = engine(hero(level = 28).copy(act2 = deepDone))
    g.placeHero(g.world.myceliumArrival)
    g.quiet(EnemyType.CRYSTAL_SALAMANDER)
    val s = g.enemies.first { it.type == EnemyType.CRYSTAL_SALAMANDER }
    g.placeHero(s.pos + Vec2(0f, 2f))
    fun hit(): Float { s.hp = s.maxHp; g.damageEnemy(s, Hit(1000f, false), lifeOnHit = false); return s.maxHp - s.hp }
    s.state = AiState.CHASE
    s.facing = (g.pos - s.pos).angle
    val front = hit()
    s.facing += PI.toFloat()
    val back = hit()
    assertEquals(GameEngine.SHIELD_LEAK, front / back, 0.01f)
    s.facing = (g.pos - s.pos).angle
    s.state = AiState.WINDUP
    assertEquals("the shield is down as it thrusts", back, hit(), 0.5f)
    s.state = AiState.CHASE
    s.stunTimer = 1f
    assertEquals("and while it is stunned", back, hit(), 0.5f)
  }

  @Test fun salamandersThrustTogetherInFormation() {
    val g = engine(hero(level = 28).copy(act2 = deepDone))
    g.placeHero(g.world.myceliumArrival)
    g.quiet(EnemyType.CRYSTAL_SALAMANDER)
    val pair = g.enemies.filter { it.type == EnemyType.CRYSTAL_SALAMANDER }.take(2)
    pair[1].pos = g.world.resolve(pair[0].pos + Vec2(1.2f, 0f), pair[1].type.radius)
    g.enemies.filter { it.type == EnemyType.CRYSTAL_SALAMANDER && it !in pair }.forEach { it.hp = 0f; it.state = AiState.DEAD }
    g.placeHero((pair[0].pos + pair[1].pos) * 0.5f + Vec2(0f, 2.2f))
    pair.forEach { it.state = AiState.CHASE; it.facing = PI.toFloat() / 2f; it.attackTimer = 0f }
    pair[1].attackTimer = 5f
    g.tick()
    assertTrue("both thrust at once", pair.all { it.state == AiState.WINDUP && it.pendingAttack == AttackKind.HALBERD_THRUST })
    assertEquals("side by side", pair[0].facing, pair[1].facing, 0f)
    assertNotNull(pair[0].telegraph())
    val full = g.hp
    g.tick(20)
    assertTrue("the thrust lands down its lane", g.hp < full)
  }

  // ============================================================== 8. Quest VII: three valves drain the canal

  @Test fun threeValvesDrainTheCanalAndRaiseTheBridge() {
    val g = engine(hero(level = 28).copy(act2 = deepDone.copy(halls = QuestStage.COMPLETE, brakeMask = 7, hrungarSlain = true)))
    // The gate past the Galleries is open once Krag has fallen.
    g.placeHero(g.world.gallery(Deepdelve.DEEP_GATE) + Vec2(-1f, 0f))
    g.use(NpcKind.DEEP_GATE)
    assertEquals("Session 79: the Runesaw Halls lie between", Zone.RUNESAW_HALLS, g.zone)
    g.placeHero(g.world.halls(RunesawHalls.GATE) + Vec2(-1f, 0f))
    g.use(NpcKind.LOWER_GATE)
    assertEquals(Zone.SUNKEN_MYCELIUM, g.zone)
    assertTrue(g.acceptMycelium())
    val w = g.world
    val far = w.vaultsReturn
    assertFalse("black water bars the way", w.walkable(w.myceliumArrival, far))
    for (v in Deepdelve.VALVES) assertTrue("valve $v can be reached", w.walkable(w.myceliumArrival, w.mycelium(v) + Vec2(0f, 1.2f)))
    assertEquals(3, Deepdelve.CATWALKS.size)
    for (i in 0 until Act2State.VALVES) {
      val at = w.mycelium(Deepdelve.VALVES[i])
      val guards = g.enemies.filter { it.type == EnemyType.CRYSTAL_SALAMANDER && it.home.dist(at) < Deepdelve.VALVE_GUARD }
      assertTrue("Salamanders guard valve $i", guards.size >= 2)
      g.use(NpcKind.SLUICE_VALVE, i)
      assertEquals("guarded", i, g.hero.act2.valves)
      guards.forEach { g.slayIt(it) }
      val waves = w.trapsIn(Zone.SUNKEN_MYCELIUM).size
      g.use(NpcKind.SLUICE_VALVE, i)
      assertEquals(i + 1, g.hero.act2.valves)
      assertEquals("its catwalk falls still", waves - Deepdelve.CATWALKS[i].size, w.trapsIn(Zone.SUNKEN_MYCELIUM).size)
      assertEquals(i == 2, w.canalDrained)
    }
    assertTrue("the bridge is up", w.walkable(w.myceliumArrival, far))
    assertEquals(QuestStage.READY_TO_TURN_IN, g.hero.act2.mycelium)
    assertEquals(QuestBadge.TURN_IN, Act2Badge.of(g.hero))
    assertNotNull(g.turnInMycelium())
    assertEquals(QuestStage.COMPLETE, g.hero.act2.mycelium)
    g.use(NpcKind.VAULTS_GATE) // Session 52: the Root-Vaults lie across the bridge, the Throne beyond them
    assertEquals(Zone.PETRIFIED_VAULTS, g.zone)
    // The drained canal survives a save, and a new session opens with the bridge up.
    val again = engine(SaveCodec.decode(SaveCodec.encode(g.hero))!!)
    assertTrue(again.world.canalDrained)
    assertTrue(again.world.trapsIn(Zone.SUNKEN_MYCELIUM).isEmpty())
  }

  @Test fun aHeroCanWalkEachCatwalkBehindTheRollingWave() {
    for (plates in Deepdelve.CATWALKS) {
      val traps = Traps.rollingWave(plates, 26)
      assertTrue(traps.all { it.pattern == TrapPattern.ROLLING_WAVE })
      assertTrue("never all flat", (0 until 640).all { k -> traps.any { it.phaseAt(k * 0.005f) != TrapPhase.SAFE } })
      // Walking a plate (2 tiles) every ROLL_STEP, under every class's speed: some moment to step on sees them across untouched.
      assertTrue(Traps.PLATE / Traps.ROLL_STEP < HeroClass.entries.minOf { it.moveSpeed })
      val safe = (0 until 64).count { s ->
        val start = s * 0.05f
        traps.withIndex().all { (i, t) -> (0..12).all { k -> t.phaseAt(start + (i + k / 12f) * Traps.ROLL_STEP) != TrapPhase.ACTIVE } }
      }
      assertTrue("safe starts: $safe of 64", safe >= 12)
    }
  }

  // ============================================================== 9. Quest VIII: Matriarch Vespera

  private fun throneRoom(h: HeroState = hero(level = 30).copy(act2 = deepDone.copy(mycelium = QuestStage.COMPLETE, valveMask = 7, throne = QuestStage.ACTIVE))): GameEngine {
    val g = engine(h)
    g.placeHero(g.world.throneArrival)
    g.quiet(EnemyType.VESPERA, EnemyType.VOID_TENDRIL)
    return g
  }

  @Test fun theAntechamberIsAnAlternatingCheckerboardWithATendrilBeyondIt() {
    val g = throneRoom()
    val plates = g.world.trapsIn(Zone.HOLLOW_THRONE)
    assertTrue(plates.isNotEmpty() && plates.all { it.pattern == TrapPattern.CHECKERBOARD && it.bank == (it.row + it.col) % 2 })
    assertEquals(3, g.tendrils().size)
    for (t in g.tendrils()) {
      assertTrue("a way to the tendril", g.world.walkable(g.world.throneArrival, t.pos + Vec2(0f, 1.4f)) || g.world.walkable(g.world.throneArrival, t.pos + Vec2(0f, -1.4f)))
      assertTrue("off the plates", plates.none { t.pos.x in it.box.left..it.box.right && t.pos.y in it.box.top..it.box.bottom })
    }
    assertTrue(g.world.walkable(g.world.throneArrival, g.world.throne(Deepdelve.VESPERA_HOME) + Vec2(-3f, 0f)))
  }

  @Test fun severingAllThreeTendrilsBreaksVesperasWard() {
    val g = throneRoom()
    val v = g.vespera
    g.placeHero(v.pos + Vec2(-5f, 0f))
    g.tick(20)
    assertTrue(g.vesperaWarded())
    assertFalse("she sleeps behind it", v.awake)
    val full = v.hp
    g.damageEnemy(v, Hit(1e9f, false), lifeOnHit = false)
    assertEquals(full, v.hp, 0f)
    for (k in 1..3) {
      assertTrue(g.vesperaWarded())
      g.slayIt(g.tendrils().first { it.alive })
      assertEquals(k, g.hero.act2.tendrils)
    }
    assertFalse(g.vesperaWarded())
    assertTrue(g.events.any { it is GameEvent.Banner && "ward is broken" in it.title })
    g.tick(2)
    assertTrue("she wakes", v.awake && v.state != AiState.IDLE)
    g.damageEnemy(v, Hit(500f, false), lifeOnHit = false)
    assertTrue(v.hp < full)
    // Walk out on her and she settles, whole again; the ward stays broken.
    g.placeHero(g.world.myceliumArrival)
    g.tick()
    assertEquals(full, v.hp, 0f)
    assertFalse(v.awake)
    assertFalse(g.vesperaWarded())
  }

  @Test fun severedTendrilsStaySeveredThroughAReloadAndTheFight() {
    val g = throneRoom()
    g.tendrils().take(2).forEach { g.slayIt(it) }
    val again = throneRoom(SaveCodec.decode(SaveCodec.encode(g.hero))!!)
    assertEquals(1, again.tendrils().count { it.alive })
    again.slayIt(again.tendrils().first { it.alive })
    // A minute and a half in her arena: no Tendril regrows to ward her again.
    again.placeHero(again.vespera.pos + Vec2(-6f, 0f))
    repeat(1800) { again.hp = again.stats.maxHp.toFloat(); again.update(0.05f, Vec2.ZERO, false) }
    again.tendrils().forEach { it.respawnTimer = 0f }
    again.tick()
    assertFalse(again.vesperaWarded())
    again.rest()
    assertFalse("a campfire rest keeps them down", again.vesperaWarded())
  }

  /** Fights on at [share] of her health for [seconds], the hero kept whole near [offset]; returns the attacks, hazards and shots seen. */
  private fun fight(share: Float, seconds: Int, offset: Float): Triple<Set<AttackKind>, Set<HazardKind>, Int> {
    val g = throneRoom()
    g.tendrils().forEach { g.slayIt(it) }
    val v = g.vespera
    val attacks = mutableSetOf<AttackKind>()
    val hazards = mutableSetOf<HazardKind>()
    var shards = 0
    g.placeHero(v.pos + Vec2(-offset, 0f))
    repeat(seconds * 20) {
      v.hp = v.maxHp * share
      g.hp = g.stats.maxHp.toFloat()
      g.tick()
      v.pendingAttack?.let { attacks += it }
      g.hazards.forEach { hazards += it.kind }
      shards = maxOf(shards, g.projectiles.count { it.kind == ProjectileKind.CRYSTAL_SHARD && !it.fromHero })
      if (g.brood().isNotEmpty()) attacks += AttackKind.SPEAR_DASH // marks the newts' coming
      assertTrue(g.brood().size <= Deepdelve.VESPERA_NEWTS)
    }
    return Triple(attacks, hazards, shards)
  }

  @Test fun vesperaFightsInThreePhases() {
    val g = throneRoom()
    val v = g.vespera
    for ((share, phase) in listOf(1f to 1, 0.66f to 1, 0.64f to 2, 0.31f to 2, 0.29f to 3)) { v.hp = v.maxHp * share; assertEquals("$share", phase, g.vesperaPhase()) }
    val one = fight(0.9f, 14, 3f)
    assertTrue("lance sweeps: ${one.first}", AttackKind.VENOM_LANCE in one.first)
    assertTrue("and Cave-Newts", AttackKind.SPEAR_DASH in one.first)
    assertFalse(AttackKind.SPORE_NOVA in one.first || HazardKind.ROCKFALL in one.second)
    val two = fight(0.5f, 14, 5f)
    assertTrue("${two.first}", AttackKind.SPORE_NOVA in two.first && AttackKind.SHARD_BARRAGE in two.first)
    assertTrue("a ring of blooms", HazardKind.SPORE_BLOOM in two.second)
    assertTrue("a barrage: ${two.third}", two.third >= GameEngine.BARRAGE)
    val three = fight(0.2f, 14, 5f)
    assertTrue("${three.first}", AttackKind.SERPENT_LUNGE in three.first)
    assertTrue("the ceiling falls", HazardKind.ROCKFALL in three.second)
    // There is safe ground between the nova and its ring.
    assertTrue(GameEngine.BLOOM_RING - GameEngine.BLOOM_RADIUS - Enemy.SPORE_NOVA_RADIUS > 2 * GameEngine.HERO_RADIUS)
  }

  @Test fun herFallCompletesTheActRaisesTheCeilingAndLeavesTheRiftsShut() {
    val g = throneRoom()
    assertEquals("Session 53 (was 25)", 29, g.hero.itemCeiling)
    g.tendrils().forEach { g.slayIt(it) }
    g.placeHero(g.vespera.pos + Vec2(-3f, 0f))
    g.tick()
    g.slayIt(g.vespera)
    assertTrue(g.hero.act2.vesperaSlain)
    assertEquals(QuestStage.READY_TO_TURN_IN, g.hero.act2.throne)
    assertEquals(30, g.hero.itemCeiling)
    assertEquals("Session 75: Solarius and Aurelion open those", 0, Rifts.maxTier(g.hero))
    val gear = g.drops.mapNotNull { it.item }.filter { it.rarity != Rarity.SET }
    assertTrue("Session 50: her spoils roll under iLvl 30: ${gear.map { it.itemLevel }}", gear.size >= 3 && gear.all { it.itemLevel in 26..30 })
    assertTrue(g.events.any { it is GameEvent.Banner && "iLvl 30" in (it.sub ?: "") })
    assertEquals(30, g.turnInThrone()!!.itemLevel)
    assertEquals(QuestStage.COMPLETE, g.hero.act2.throne)
    assertTrue(Bestiary.discovered(g.hero, EnemyType.VESPERA))
    // Session 75: the Rifts wait for the end of Act III, and pay up to the hero's own ceiling.
    val crowned = g.hero.copy(story = g.hero.story.copy(crownReforged = true))
    for (t in 1..4) assertEquals(Rifts.COLD, Rifts.blocker(crowned, t, empower = false))
    assertTrue(g.drops.none { it.item?.isMap == true })
  }

  // ============================================================== 10. Rift gate and the iLvl 30 ceiling

  /** Session 75: for Aurelion now, not for her. */
  @Test fun riftTiersFiveUpWaitForTheEndOfTheCampaignButOldRecordsStand() {
    val h = crowned().copy(act2 = deepDone.copy(vesperaSlain = true), rift = RiftState(highestTier = 4)).riftsOpen(aurelion = false)
    assertEquals("Tier 4 closed: the chart ends there", 4, Rifts.maxTier(Rifts.complete(h, 4)))
    assertTrue("Aurelion" in Rifts.blocker(h, 5, empower = false)!!)
    val slain = h.riftsOpen()
    assertEquals(15, Rifts.maxTier(slain))
    assertTrue("Session 55: by Crest", "Rift Crest" in Rifts.blocker(slain, 5, empower = false)!!)
    val veteran = h.copy(rift = RiftState(highestTier = 11))
    assertEquals(11, Rifts.complete(veteran, 8).rift.highestTier)
  }

  @Test fun lootStopsAtTheHerosOwnCeiling() {
    val loot = LootGenerator(Random(3))
    assertEquals(29, loot.roll(40).itemLevel)
    loot.ceiling = 30
    repeat(50) { assertEquals(30, loot.roll(40).itemLevel); assertEquals(30, loot.rollBase(33).itemLevel); assertEquals(30, loot.rollRiftBase().itemLevel) }
    // A white iLvl 30 base keeps its level through the forge and the orbs, so crafting reaches 30 with it.
    assertTrue(hero().copy(act2 = Act2State(vesperaSlain = true)).itemCeiling == LootGenerator.VESPERA_ITEM_LEVEL)
  }

  @Test fun theFinaleSavesAndOldOrTamperedLinesLoad() {
    val s = deepDone.copy(mycelium = QuestStage.ACTIVE, valveMask = 5, throne = QuestStage.NOT_STARTED, tendrils = 2, riftTalkHeard = true)
    assertEquals(s, Act2State.decode(s.encode()))
    assertEquals(2, s.valves)
    assertEquals("a Session 45 save", deepDone, Act2State.decode("true,true,COMPLETE,3,COMPLETE,3,true"))
    assertEquals(3, Act2State.decode("true,true,COMPLETE,3,COMPLETE,3,true,ACTIVE,255,oops,99,true").let { it.valves })
    assertEquals(3, Act2State.decode("true,true,COMPLETE,3,COMPLETE,3,true,ACTIVE,255,oops,99,true").tendrils)
  }

  @Test fun theBestiaryAndLevelBandsCoverTheFinale() {
    for (t in listOf(EnemyType.CRYSTAL_SALAMANDER, EnemyType.VOID_TENDRIL, EnemyType.VESPERA)) assertNotNull("$t", Bestiary.of(t))
    assertTrue(EnemyType.CRYSTAL_SALAMANDER.level in ActPacing.ACT_V_MYCELIUM)
    assertEquals(ActPacing.ACT_V_THRONE.last, EnemyType.VESPERA.level)
    assertEquals(26..28, ActPacing.ACT_V_MYCELIUM)
    assertEquals(28..30, ActPacing.ACT_V_THRONE)
  }

  // ============================================================== 11. TESTING43 at Lv 29

  @Test fun theTesterIsLevelTwentyNineWithTwentyEightPassivesAndBothActsWaystones() {
    for (c in HeroClass.entries) {
      val t = DevPreset.newHero(HeroProfile.create("TESTING43", c))
      assertEquals(29, t.level)
      assertEquals(28, t.pointsSpent)
      assertEquals("every point spent", 0, t.unspentPoints)
      var taken = t.copy(passives = emptySet(), passiveRanks = emptyMap())
      for (id in DevPreset.PASSIVES) { val next = taken.allocate(id); assertTrue("$id is reachable", next != null); taken = next!! }
      assertEquals(t.passives to t.passiveRanks, taken.passives to taken.passiveRanks)
      val worn = t.equipment.items.values
      assertTrue(worn.all { it.itemLevel == 28 && it.rarity == Rarity.RARE })
      assertTrue("movement boots", t.equipment.items.getValue(Slot.BOOTS).stats.moveSpeedPct > 0)
      assertTrue("movement cloak", t.equipment.items.getValue(Slot.CHEST).stats.moveSpeedPct > 0)
      assertEquals(Waystone.entries.toSet(), t.waystones)
      for (w in Waystone.entries) assertNull("$w", Waystone.travelBlocker(t, w))
      assertTrue(t.provingGround)
    }
  }

  @Test fun anOlderTesterIsPromotedWhenLoaded() {
    val old = DevPreset.newHero(HeroProfile.create("TESTING43", HeroClass.PALADIN)).copy(level = 22, waystones = setOf(Waystone.OAKHAVEN))
    val now = DevPreset.promote(old)
    assertEquals(29, now.level)
    assertEquals(Waystone.entries.toSet(), now.waystones)
    assertEquals("a Lv 29 tester is left alone", now, DevPreset.promote(now))
    assertEquals("nobody else is touched", 22, DevPreset.promote(hero(level = 22)).level)
  }

  @Test fun versionIs049OrLater() {
    val v = Regex("froddom.version=0\\.(\\d+)").find(File(root, "gradle.properties").readText())!!.groupValues[1].toInt()
    assertTrue(v >= 49)
    assertTrue("archived in Session 56", File(root, "CHANGELOG.md").readText().contains("## Session 49"))
  }
}
