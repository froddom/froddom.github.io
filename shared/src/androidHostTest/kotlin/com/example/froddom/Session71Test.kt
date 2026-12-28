package com.example.froddom

import com.example.froddom.domain.Act2State
import com.example.froddom.domain.Act3State
import com.example.froddom.domain.Act4State
import com.example.froddom.domain.ActTab
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.ResetArea
import com.example.froddom.domain.RiftCrests
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.Waystone
import com.example.froddom.engine.AiState
import com.example.froddom.engine.AstralCauseway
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
import com.example.froddom.engine.Interaction
import com.example.froddom.engine.AurelionFight
import com.example.froddom.engine.AurelionPose
import com.example.froddom.engine.CloseBlow
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.StarCrownObservatory
import com.example.froddom.engine.Tempest
import com.example.froddom.domain.ChaseUnique
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.Slot
import com.example.froddom.domain.UniqueMight
import com.example.froddom.sim.BotPilot
import com.example.froddom.sim.PilotSkill
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.Telegraph
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import com.example.froddom.ui.CreatureArt
import com.example.froddom.ui.SpriteId
import com.example.froddom.ui.SpriteManifest
import com.example.froddom.ui.townBadges
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 71: Act IV's end: the Star-Crown Observatory, Celestial Sovereign Aurelion and his Astral Tempest, Quest XV, the late bosses' close blows, and Lyra and her props in their own art. */
class Session71Test {
  private val dt = 1f / 60f
  private val root = generateSequence(File(".").absoluteFile) { it.parentFile }.first { File(it, "raw_sprites").exists() }
  private val drawables = File(root, "shared/src/commonMain/composeResources/drawable")
  private val deepDone = Act2State(
    descentOpen = true, introSeen = true, lantern = QuestStage.COMPLETE, ambushes = 3, galleries = QuestStage.COMPLETE, geodes = 3, kragSlain = true, vesperaSlain = true,
  )
  private val spireDone = Act3State(
    ascended = true, ascent = QuestStage.COMPLETE, beaconMask = 7, captainSlain = true, climbed = true, chime = QuestStage.COMPLETE, bellMask = 7, corvusSlain = true,
    summited = true, crown = QuestStage.COMPLETE, solariusSlain = true,
  )
  /** Quest XIV handed in, the Star-Gate not yet passed. */
  private val relieved = Act4State(entered = true, fragments = QuestStage.COMPLETE, aeliraSlain = true, causeway = true, warden = QuestStage.COMPLETE, malakorSlain = true)

  private fun engine(h: HeroState, seed: Long = 11L): GameEngine = GameEngine(h, seed = seed, championOdds = ChampionOdds.NONE, wandererChance = 0f)
  private fun pilgrim(act4: Act4State = relieved, level: Int = 48) =
    hero(level = level).copy(act2 = deepDone, act3 = spireDone, act4 = act4).let { it.copy(story = it.story.copy(crownReforged = true)) }.attune(Waystone.STARFALL_SANCTUM)
  private fun GameEngine.tick(seconds: Float, move: Vec2 = Vec2.ZERO) = repeat((seconds / dt).toInt()) { update(dt, move, false) }
  private fun GameEngine.clear(keep: Enemy? = null) = enemies.forEach { if (it !== keep) { it.hp = 0f; it.state = AiState.DEAD; it.respawnTimer = Float.POSITIVE_INFINITY } }

  // ============================================================== 1. The two sheets

  @Test fun lyraAndHerPropsAreInTheirOwnArt() {
    val slicer = File(root, "tools/slice_sprites.py").readText()
    assertEquals("nothing is recoloured any more", "", slicer.substringAfter("\nRECOLOURS = {").substringBefore("\n}").trim())
    val own = mapOf(SpriteId.ASTRONOMER to "sprite_npc_astronomer", SpriteId.STAR_CRYSTAL to "sprite_prop_star_crystal", SpriteId.STAR_BANNER to "sprite_prop_star_banner", SpriteId.STARLIGHT_LIFT to "sprite_prop_starlight_lift")
    val sheet = slicer.substringAfter("\"sheet_act4_npc_props\": (4, 1").substringBefore("\n  ]")
    for ((id, name) in own) {
      assertEquals(name, id.base)
      assertTrue("$name is one painted frame", id.single && "Prop(\"$name\"" in sheet && File(drawables, "$name.webp").exists() && SpriteManifest.frames[name] != null)
    }
    assertEquals(4, own.values.map { File(drawables, "$it.webp").readBytes().toList() }.toSet().size)
    for (old in listOf("idle", "action")) assertFalse("the stand-in is gone", File(drawables, "sprite_npc_astronomer_$old.webp").exists() || "sprite_npc_astronomer_$old" in SpriteManifest.frames)
    for (s in listOf("sheet_act4_finale_boss", "sheet_act4_npc_props", "act4_astral_crown")) assertTrue(s, File(root, "raw_sprites/$s.png").exists())
  }

  @Test fun hisFourPosesAreSlicedAndOfOneSize() {
    val poses = AurelionPose.entries.map { SpriteId.boss(it) }
    assertEquals(listOf("sprite_boss_aurelion", "sprite_boss_aurelion_star_lance", "sprite_boss_aurelion_nova", "sprite_boss_aurelion_phase2"), poses.map { it.base })
    assertEquals(4, poses.map { File(drawables, "${it.base}.webp").readBytes().toList() }.toSet().size)
    val scale = poses.map { it.heightTiles / SpriteManifest.frames.getValue(it.base).bodyHeight }
    for (s in scale) assertEquals(scale.first(), s, scale.first() * 0.01f)
    assertTrue("\"sheet_act4_finale_boss\": (2, 2" in File(root, "tools/slice_sprites.py").readText())
    assertEquals(SpriteId.AURELION, CreatureArt.of(EnemyType.SOVEREIGN_AURELION).sprite)
    assertEquals(AurelionPose.IDLE, BossPose.resting(EnemyType.SOVEREIGN_AURELION))
  }

  // ============================================================== 2. The way in, and the place

  @Test fun theStarGateOpensWithQuestFourteen() {
    for (stage in listOf(QuestStage.NOT_STARTED, QuestStage.ACTIVE, QuestStage.READY_TO_TURN_IN)) {
      val g = engine(pilgrim(relieved.copy(warden = stage, malakorSlain = stage == QuestStage.READY_TO_TURN_IN)))
      assertFalse("$stage", g.enterObservatory())
      assertFalse("$stage", g.areaUnlocked(ResetArea.OBSERVATORY))
      assertFalse("$stage", Waystone.STAR_CROWN in g.hero.waystones)
    }
    val g = engine(pilgrim())
    g.clear()
    val gate = g.world.npcs.single { it.kind == NpcKind.STAR_GATE }
    g.placeHero(gate.pos + Vec2(0f, 1.1f))
    assertTrue(g.interaction() is Interaction.WithNpc)
    g.interact()
    g.tick(0.05f)
    assertEquals(Zone.STAR_CROWN_OBSERVATORY, g.zone)
    assertTrue(g.inHaven && g.world.onPorch(g.pos) && g.hero.act4.observatory && Waystone.STAR_CROWN in g.hero.waystones)
    assertEquals(48..50, g.zone.levels)
    assertEquals(ActTab.ACT_IV, g.zone.actTab)
    assertTrue(g.areaUnlocked(ResetArea.OBSERVATORY))
    // And back again.
    g.placeHero(g.world.npcs.single { it.kind == NpcKind.STAR_GATE_RETURN }.pos + Vec2(0f, 1.1f))
    g.interact()
    g.tick(0.05f)
    assertEquals(Zone.ASTRAL_CAUSEWAY, g.zone)
  }

  @Test fun itsWaystoneAnswersFromOakhaven() {
    val stone = Waystone.STAR_CROWN
    assertNotNull(Waystone.travelBlocker(pilgrim(), stone))
    val g = engine(pilgrim(relieved.passGate()).attune(stone))
    g.placeHero(g.world.npcs.first { it.waystone == Waystone.OAKHAVEN }.pos + Vec2(0f, 1f))
    assertTrue(g.travel(stone))
    assertEquals(Zone.STAR_CROWN_OBSERVATORY, g.zone)
    assertTrue(g.inHaven)
    assertEquals(48..50, Waystone.levels(stone))
    assertEquals("Quest XVII", Waystone.quest(stone))
  }

  @Test fun everythingInTheObservatoryCanBeReachedOnFoot() {
    val w = World()
    val spots = StarCrownObservatory.CAMPS.map { it.second } + StarCrownObservatory.AURELION + StarCrownObservatory.WAYSTONE
    for (p in spots) assertTrue("$p", w.walkable(w.observatoryArrival, w.resolve(w.observatory(p) + Vec2(0f, 0.9f), 0.35f)))
    for ((t, p) in StarCrownObservatory.CAMPS) {
      assertTrue("$t at $p", p.dist(StarCrownObservatory.ARRIVAL) > t.aggroRange && !w.onPorch(w.observatory(p)) && !w.atStarCrown(w.observatory(p)))
      for (o in w.obstacles) if (o.pos.dist(w.observatory(p)) < 6f) assertTrue("$t in ${o.kind} at $p", o.pos.dist(w.observatory(p)) > o.radius + t.radius)
    }
    val folk = w.npcs.filter { w.zoneAt(it.pos) == Zone.STAR_CROWN_OBSERVATORY }
    assertEquals(setOf(NpcKind.STAR_GATE_RETURN, NpcKind.CAMPFIRE, NpcKind.STASH, NpcKind.WAYSTONE, NpcKind.OBSERVATORY_PORTAL), folk.map { it.kind }.toSet())
    for (a in folk) for (b in folk) if (a !== b) assertTrue("${a.kind} ${b.kind}", a.pos.dist(b.pos) > 3.5f)
  }

  @Test fun itsGarrisonIsOfLevels48To50AndSoIsWhatItDrops() {
    val g = engine(pilgrim(relieved.passGate()))
    assertTrue(g.observatoryGarrison().all { it.level in 48..50 && it.hp == it.maxHp && !it.inCellar })
    assertTrue("the Causeway's own are untouched", g.roadGarrison().all { it.level in 45..47 })
    assertEquals(50, g.aurelion.level)
    assertNotNull(Bestiary.of(EnemyType.SOVEREIGN_AURELION))
    g.placeHero(g.world.observatory(Vec2(47f, 50f)))
    repeat(20) { for (e in g.observatoryGarrison()) if (e.type != EnemyType.SOVEREIGN_AURELION) { if (!e.alive) e.reset(); g.damageEnemy(e, Hit(1e7f, false), lifeOnHit = false) } }
    val gear = g.drops.mapNotNull { it.item }.filter { !it.isMap && it.rune == null }
    assertTrue("${gear.size}", gear.size > 30)
    assertEquals(emptyList<Int>(), gear.filter { it.rarity != Rarity.RELIC && it.itemLevel !in 48..50 }.map { it.itemLevel })
    val r = Random(4)
    assertTrue(List(600) { RiftCrests.observatoryTier(r) }.all { it in 10..12 } && List(600) { RiftCrests.aurelionTier(r) }.all { it in 11..13 })
  }

  @Test fun aHeroWhoFallsThereWakesByLyrasFire() {
    val g = engine(pilgrim(relieved.passGate()))
    g.clear()
    g.placeHero(g.world.observatory(Vec2(47f, 50f)))
    g.tick(0.1f)
    g.hurtHero(1e9f, null)
    g.tick(GameEngine.RESPAWN_DELAY + 0.2f)
    assertTrue(g.world.inLee(g.pos))
  }

  // ============================================================== 3. Celestial Sovereign Aurelion

  private fun audience(off: Vec2 = Vec2(0f, 6f), seed: Long = 11L): GameEngine = engine(pilgrim(relieved.passGate()), seed).also { g ->
    g.clear(keep = g.aurelion)
    g.placeHero(g.world.observatory(StarCrownObservatory.AURELION) + off)
  }

  /** Alone with him, the hero unkillable, he held at [health]: every attack he winds up in [seconds]. */
  private fun duel(health: Float, seconds: Float, at: (GameEngine) -> Unit = {}): List<AttackKind> {
    val g = audience()
    val a = g.aurelion
    if (health < 0.45f) a.thresholdsCrossed += AurelionFight.TEMPESTS
    val seen = ArrayList<AttackKind>()
    var was = false
    repeat((seconds / dt).toInt()) {
      g.hp = g.stats.maxHp.toFloat()
      a.hp = a.maxHp * health
      g.update(dt, Vec2.ZERO, false)
      val now = a.state == AiState.WINDUP
      if (now && !was) seen += a.pendingAttack!!
      was = now
      at(g)
    }
    return seen
  }

  @Test fun theTouchOfTheHeavensIsHeavySlowAndCanBeWalkedOutOf() {
    assertEquals(1.5f, AurelionFight.TOUCH_WINDUP, 0f)
    val g = audience(Vec2(0f, 2.6f))
    val a = g.aurelion
    val full = g.stats.maxHp.toFloat()
    var wound = 0f
    var mark: Telegraph.Circle? = null
    // Standing toe to toe and never moving: struck, once the whole windup has run, and hard.
    for (i in 0 until 1200) {
      if (a.state != AiState.WINDUP) g.hp = full
      val before = g.hp
      g.update(dt, Vec2.ZERO, false)
      if (a.state == AiState.WINDUP && a.pendingAttack == AttackKind.HEAVEN_TOUCH) { wound += dt; mark = a.telegraph() as Telegraph.Circle }
      if (wound > 0f && g.hp < before - full * 0.2f) break
      if (a.state != AiState.WINDUP && mark != null) break
    }
    assertEquals(1.5f, wound, 0.06f)
    assertEquals(AurelionFight.TOUCH_RADIUS, mark!!.radius, 1e-4f)
    assertTrue("a heavy blow: ${g.hp / full}", g.hp < full * 0.75f)
    // But no blow of his fells anyone from full health.
    val frail = audience()
    frail.hp = frail.stats.maxHp.toFloat()
    frail.hurtHero(1e6f, frail.aurelion)
    assertEquals(1f - AurelionFight.WORST_BLOW, frail.hp / frail.stats.maxHp, 0.01f)
    // Even 0.35 s late and from the middle of it, there is time to walk.
    assertTrue((AurelionFight.TOUCH_RADIUS + GameEngine.HERO_RADIUS) / g.heroMoveSpeed() + PilotSkill.HUMAN.reaction < AurelionFight.TOUCH_WINDUP)
  }

  @Test fun theStarLanceSweepsTheHalfMoonItShowed() {
    var arc: Telegraph.Arc? = null
    var beam: Hazard? = null
    val seen = duel(1f, 16f) { g ->
      (g.aurelion.telegraph() as? Telegraph.Arc)?.let { arc = it }
      g.hazards.firstOrNull { it.kind == HazardKind.STAR_BEAM }?.let { if (beam == null) beam = it }
    }
    assertEquals(setOf(AttackKind.HEAVEN_TOUCH, AttackKind.STAR_LANCE), seen.toSet())
    val b = beam!!
    assertEquals(AurelionFight.LANCE_LENGTH, arc!!.radius, 1e-3f)
    val end = AurelionFight.beam(b.angle, b.way, AurelionFight.LANCE_SWEEP)
    assertEquals(AurelionFight.LANCE_ARC, kotlin.math.abs(end - b.angle), 1e-4f)
    val at = b.pos
    fun hit(angle: Float, was: Float, now: Float, far: Float = 5f) = AurelionFight.beamStrikes(at, b.angle, b.way, was, now, at + Vec2.fromAngle(angle, far), GameEngine.HERO_RADIUS)
    assertTrue("where it begins", hit(b.angle, 0f, 0.05f))
    assertFalse("the far edge, not yet", hit(end, 0f, 0.05f))
    assertTrue("but at the last", hit(end, 1.2f, 1.25f))
    assertFalse("behind him never", hit(b.angle + b.way * (AurelionFight.LANCE_ARC / 2f + 3.14f), 0f, 1.25f))
    assertFalse("nor out of its reach", hit(b.angle, 0f, 1.25f, AurelionFight.LANCE_LENGTH + 1f))
  }

  @Test fun astralMinionsComeInHisFirstPhaseAndEachFillsAFlask() {
    var most = 0
    duel(1f, 45f) { g -> most = maxOf(most, g.liveAstralMinions().size) }
    assertEquals(AurelionFight.MINIONS, most)
    val g = audience()
    val full = g.stats.maxHp.toFloat()
    repeat(1200) { if (g.liveAstralMinions().isEmpty()) { g.hp = full; g.update(dt, Vec2.ZERO, false) } }
    val m = g.liveAstralMinions()
    assertEquals(AurelionFight.MINIONS_CALLED, m.size)
    for (e in m) assertTrue(g.world.atStarCrown(e.pos) && !g.world.isSolidAt(e.pos))
    while (g.hero.flask.charges > 0) { g.hp = 1f; g.drinkFlask(); g.tick(1.2f); g.hp = full }
    val alive = g.liveAstralMinions()
    alive.forEachIndexed { i, e ->
      g.damageEnemy(e, Hit(1e7f, false), lifeOnHit = false)
      assertEquals(i + 1, g.hero.flask.charges)
    }
  }

  @Test fun heChangesPoseWithHisFightAndOneMeltsIntoTheNext() {
    val seen = HashSet<BossPose>()
    var melting = false
    for (health in listOf(1f, 0.4f)) duel(health, 16f) { g ->
      val a = g.aurelion
      if (a.state == AiState.WINDUP) assertEquals("${a.pendingAttack}", if (a.pendingAttack == AttackKind.STAR_LANCE) AurelionPose.STAR_LANCE else AurelionPose.NOVA, a.poses.now)
      if (a.poses.blend in 0.05f..0.95f && a.poses.before != a.poses.now) melting = true
      seen += a.poses.now
      assertEquals(SpriteId.boss(a.poses.now), CreatureArt.of(a).sprite)
    }
    assertEquals(AurelionPose.entries.toSet<BossPose>(), seen)
    assertTrue(melting)
  }

  // ============================================================== 4. The Astral Tempest

  /** The storm at 45 %, just begun. */
  private fun storm(seed: Long = 11L): GameEngine = audience(seed = seed).also { g ->
    g.tick(0.3f)
    g.aurelion.hp = g.aurelion.maxHp * 0.46f
    g.tick(0.1f)
    assertNull(g.tempest)
    g.damageEnemy(g.aurelion, Hit(1e7f, false), lifeOnHit = false)
    g.update(dt, Vec2.ZERO, false)
  }

  @Test fun itComesTwiceAndNoBlowSkipsIt() {
    assertEquals(listOf(45, 20), AurelionFight.TEMPESTS)
    val g = storm()
    val a = g.aurelion
    val full = g.stats.maxHp.toFloat()
    assertTrue(a.alive && a.storming && g.tempest != null)
    assertEquals("held at the threshold", 0.45f, a.hp / a.maxHp, 0.01f)
    // Warded: a fifth of a blow gets through.
    val before = a.hp
    val open = audience().let { o -> o.tick(0.3f); val h = o.aurelion.hp; o.damageEnemy(o.aurelion, Hit(2000f, false), lifeOnHit = false); h - o.aurelion.hp }
    g.damageEnemy(a, Hit(2000f, false), lifeOnHit = false)
    assertEquals(open * 0.2f, before - a.hp, open * 0.02f)
    var seconds = 0f
    var raged = 0f
    while (g.tempest != null && seconds < 20f) { g.hp = full; if (g.tempest!!.raging) raged += dt; g.update(dt, Vec2.ZERO, false); seconds += dt }
    assertEquals("seven seconds of it", 7f, raged, 0.1f)
    assertFalse(a.storming)
    g.damageEnemy(a, Hit(1e7f, false), lifeOnHit = false)
    g.update(dt, Vec2.ZERO, false)
    assertTrue(a.alive && a.storming)
    assertEquals(0.2f, a.hp / a.maxHp, 0.01f)
    while (g.tempest != null) { g.hp = full; g.update(dt, Vec2.ZERO, false) }
    g.damageEnemy(a, Hit(1e7f, false), lifeOnHit = false)
    assertFalse("and then he can fall", a.alive)
  }

  @Test fun outsideTheDomeIsDeathAndInsideItTheStormCannotTouch() {
    for (seed in 1L..6L) {
      val g = storm(seed)
      val full = g.stats.maxHp.toFloat()
      val t = g.tempest!!
      // While it gathers it harms nobody, and there is time to walk to the dome.
      assertTrue("${g.pos.dist(t.dome)}", (g.pos.dist(t.dome) - Tempest.DOME_RADIUS).coerceAtLeast(0f) / g.heroMoveSpeed() + 0.35f < Tempest.GATHER)
      g.hazards.clear()
      g.hp = full
      while (t.age < Tempest.GATHER - 2 * dt) { g.update(dt, Vec2.ZERO, false); g.hazards.clear() }
      assertEquals(full, g.hp, full * 0.02f)
      // Inside: nothing, if the fists are left out of it.
      repeat(60) { g.placeHero(t.dome); g.hazards.clear(); g.update(dt, Vec2.ZERO, false) }
      assertTrue(t.raging)
      assertEquals(full, g.hp, full * 0.02f)
      // Outside, a full life bar lasts little more than two seconds.
      var burned = 0f
      while (!g.heroDead && burned < 4f) {
        g.placeHero(t.dome + (g.world.observatory(StarCrownObservatory.AURELION) + Vec2(0f, 6f) - t.dome).normalized() * (Tempest.DOME_RADIUS + 1.5f))
        g.hazards.clear()
        g.update(dt, Vec2.ZERO, false); burned += dt
      }
      assertTrue("$burned", g.heroDead && burned in 1.6f..3f)
    }
  }

  @Test fun theDomeDriftsSlowlyAndNeverLeavesTheThrone() {
    for (seed in 1L..200L) {
      val r = Random(seed)
      val w = Vec2(74f + 34f * r.nextFloat(), 10f + 28f * r.nextFloat())
      val t = Tempest.raise(w, StarCrownObservatory.THRONE, r)
      var was = t.dome
      var way = 0f
      var fists = 0
      while (!t.over) {
        val raging = t.raging
        if (t.step(dt)) fists++
        val moved = t.dome.dist(was)
        if (!raging && !t.raging) assertEquals("it waits", 0f, moved, 0f)
        assertTrue("$moved", moved <= Tempest.DRIFT * dt * 1.01f)
        way += moved
        was = t.dome
        assertTrue("$seed ${t.dome}", t.dome.x - Tempest.DOME_RADIUS > 72f && t.dome.x + Tempest.DOME_RADIUS < 110f && t.dome.y - Tempest.DOME_RADIUS > 8f && t.dome.y + Tempest.DOME_RADIUS < 40f)
      }
      assertTrue("$way", way > Tempest.DRIFT * 5f)
      assertTrue("$fists", fists >= 4)
    }
    assertTrue(Tempest.DRIFT < 3.4f / 2f)
    // A fist can be stepped out of without leaving the dome, wherever in it one stands.
    assertTrue(Tempest.DOME_RADIUS > Tempest.FIST_RADIUS + GameEngine.HERO_RADIUS + 1f)
    assertTrue((Tempest.FIST_RADIUS + GameEngine.HERO_RADIUS) / 3.4f + 0.35f < Tempest.FIST_FUSE)
  }

  @Test fun aHeroWhoStaysInTheDomeAndStepsAsidePlaysItThroughAHumanSecondLate() {
    var lived = 0
    for (seed in 1L..10L) {
      val g = storm(seed)
      val pilot = BotPilot(g, Random(seed), PilotSkill(reaction = 0.35f, attention = 1f, seesBolts = false))
      g.hp = g.stats.maxHp.toFloat()
      while (g.tempest != null && !g.heroDead) pilot.step(g.aurelion)
      if (!g.heroDead) lived++
    }
    assertTrue("$lived of 10", lived >= 9)
  }

  @Test fun leavingTheThroneEndsTheStormAndMakesHimWhole() {
    val g = storm()
    g.placeHero(g.world.observatory(Vec2(47f, 24f)))
    g.tick(0.1f)
    assertNull(g.tempest)
    assertEquals(g.aurelion.maxHp, g.aurelion.hp, 0.5f)
    assertFalse(g.aurelion.storming || g.aurelion.awake)
    assertTrue(g.aurelion.thresholdsCrossed.isEmpty() && g.liveAstralMinions().isEmpty() && g.hazards.none { it.kind == HazardKind.HEAVEN_FIST })
  }

  // ============================================================== 5. The late bosses' numbers

  @Test fun theLateBossesStrikeByHandAndMalakorHasLessHealth() {
    assertEquals(86_700f, EnemyType.LORD_MALAKOR.baseHp.toFloat(), 0f) // 102 000 before
    // 82, 92 and 94 before, and 15 % more now.
    assertEquals(listOf(94, 106, 108), listOf(EnemyType.ARCHON_SOLARIUS, EnemyType.STAR_SEER_AELIRA, EnemyType.LORD_MALAKOR).map { it.baseDamage.toInt() })
    // Between two great attacks he strikes whoever stands by him: light blows, not oftener than every 1.6 s, and none at whoever keeps away.
    fun blows(off: Vec2): Pair<Int, Float> {
      val g = audience(off)
      val a = g.aurelion
      val full = g.stats.maxHp.toFloat()
      var n = 0
      var worst = 0f
      repeat((20f / dt).toInt()) {
        g.hp = full
        val calm = a.state != AiState.WINDUP && g.hazards.isEmpty()
        a.stunTimer = 0f
        g.placeHero(a.pos + off)
        if (a.state == AiState.WINDUP) { a.state = AiState.CHASE; a.pendingAttack = null; a.attackTimer = 3f }
        if (a.attackTimer < 1f) a.attackTimer = 3f
        a.summonTimer = 9f
        g.hazards.clear()
        g.update(dt, Vec2.ZERO, false)
        if (calm && g.hp < full - 1f) { n++; worst = maxOf(worst, (full - g.hp) / full) }
      }
      return n to worst
    }
    val (near, worst) = blows(Vec2(0f, 2.8f))
    assertTrue("$near", near in 8..13)
    assertTrue("$worst of a hero with no armour on", worst < 0.5f)
    assertEquals(0, blows(Vec2(0f, CloseBlow.REACH + 3f)).first)
  }

  // ============================================================== 6. Quest XV and the Astral Crown

  @Test fun crownOfTheFallenHeavensFromFirstWordToReward() {
    assertFalse("after Quest XIV", engine(pilgrim(relieved.copy(warden = QuestStage.READY_TO_TURN_IN))).acceptHeavens())
    val g = engine(pilgrim())
    assertNotNull(townBadges(g.hero)[NpcKind.ASTRONOMER])
    assertTrue("Aurelion" in g.hero.act4.lyraDialogue("Wren"))
    assertTrue(g.acceptHeavens())
    assertFalse("once", g.acceptHeavens())
    assertNull(g.turnInHeavens())
    assertTrue(g.enterObservatory())
    g.clear(keep = g.aurelion)
    g.placeHero(g.world.observatory(StarCrownObservatory.AURELION) + Vec2(0f, 5f))
    var blows = 0
    while (g.aurelion.alive && blows < 5) {
      g.damageEnemy(g.aurelion, Hit(1e7f, false), lifeOnHit = false)
      blows++
      do { g.hp = g.stats.maxHp.toFloat(); g.update(dt, Vec2.ZERO, false) } while (g.tempest != null)
    }
    assertEquals("both storms, then the last blow", 3, blows)
    assertEquals(QuestStage.READY_TO_TURN_IN, g.hero.act4.crown)
    // Session 75: it opens both endgames, and leaves the key to each.
    assertEquals(listOf(5), g.drops.mapNotNull { it.item?.crest?.tier })
    assertEquals(listOf(1), g.drops.mapNotNull { it.item?.lens?.vision?.tier })
    val gold = g.hero.gold
    val reward = g.turnInHeavens()!!
    assertEquals(2, reward.size)
    assertTrue(reward[0].rarity >= Rarity.RARE)
    if (reward[0].unique == null) assertEquals(50, reward[0].itemLevel)
    assertEquals(50, Act4State.CROWN_ITEM_LEVEL)
    val crown = reward[1]
    assertEquals(ChaseUnique.ASTRAL_CROWN, crown.unique)
    assertEquals("Aurelion's Astral Crown", crown.name)
    assertEquals(50, crown.itemLevel)
    assertTrue(crown in g.hero.bag || g.drops.any { it.item == crown })
    assertEquals(gold + Act4State.CROWN_GOLD, g.hero.gold)
    assertTrue(g.hero.act4.complete)
    assertTrue(g.events.any { it is GameEvent.Banner && "Act IV complete" in it.title })
    assertNull("once", g.turnInHeavens())
    assertNull("nothing left to ask", townBadges(g.hero)[NpcKind.ASTRONOMER])
    assertEquals(g.hero.act4, SaveCodec.decode(SaveCodec.encode(g.hero))!!.act4)
  }

  @Test fun heMayFallEarlyAndAnOlderSaveLoads() {
    assertEquals(QuestStage.READY_TO_TURN_IN, relieved.passGate().aurelionFell().acceptCrown().crown)
    assertEquals("v0.70's line", relieved, Act4State.decode("true,COMPLETE,true,true,COMPLETE,true"))
    assertEquals(relieved.copy(observatory = true), Act4State.decode("true,COMPLETE,true,true,COMPLETE,true,true,rubbish"))
  }

  @Test fun theAstralCrownIsAnILvl48To50HelmWhoseFlaskRaisesADome() {
    val u = ChaseUnique.ASTRAL_CROWN
    assertEquals(48..50, u.window)
    assertEquals(Slot.HEAD, u.slot)
    assertEquals("sprite_unique_astral_crown", SpriteId.unique(u).base)
    val crown = LootGenerator(Random(5)).also { it.ceiling = 50 }.unique(u, 50)
    val h = pilgrim(relieved.passGate(), level = 50).let { it.copy(equipment = it.equipment.equip(crown).first) }
    fun hurt(domed: Boolean): Float {
      val g = engine(h)
      g.clear()
      g.placeHero(g.world.observatory(Vec2(47f, 50f)))
      g.hp = g.stats.maxHp * 0.4f
      if (domed) { assertTrue(g.drinkFlask()); assertTrue(g.inDome()) }
      val before = g.hp
      g.hurtHero(200f, null)
      return before - g.hp
    }
    assertEquals(1f - UniqueMight.domePct(50) / 100f, hurt(true) / hurt(false), 0.02f)
    val g = engine(h)
    g.clear()
    g.placeHero(g.world.observatory(Vec2(47f, 50f)))
    g.hp = 1f
    g.drinkFlask()
    g.tick(GameEngine.DOME_SECONDS - 0.2f)
    assertTrue(g.inDome())
    g.tick(0.4f)
    assertFalse(g.inDome())
  }
}
