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
import com.example.froddom.engine.MalakorFight
import com.example.froddom.engine.MalakorPose
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.StarfallSanctum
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

/** Session 70: Astronomer Lyra's name, Act IV's own creature and Crest art, and its second chapter: the Astral Causeway, Lord Malakor and Quest XIV. */
class Session70Test {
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
  /** Quest XIII handed in, the Star-Road not yet walked. */
  private val told = Act4State(entered = true, fragments = QuestStage.COMPLETE, aeliraSlain = true)

  private fun engine(h: HeroState): GameEngine = GameEngine(h, seed = 11L, championOdds = ChampionOdds.NONE, wandererChance = 0f)
  private fun pilgrim(act4: Act4State = told, level: Int = 46) =
    hero(level = level).copy(act2 = deepDone, act3 = spireDone, act4 = act4).let { it.copy(story = it.story.copy(crownReforged = true)) }.attune(Waystone.STARFALL_SANCTUM)
  private fun GameEngine.tick(seconds: Float, move: Vec2 = Vec2.ZERO) = repeat((seconds / dt).toInt()) { update(dt, move, false) }
  private fun GameEngine.clear(keep: Enemy? = null) = enemies.forEach { if (it !== keep) { it.hp = 0f; it.state = AiState.DEAD; it.respawnTimer = Float.POSITIVE_INFINITY } }

  // ============================================================== 1. Astronomer Lyra

  @Test fun actFourHasNoVesperOfItsOwn() {
    assertEquals("Astronomer Lyra", NpcKind.ASTRONOMER.displayName)
    assertEquals("the Act I gatekeeper keeps the name", "Gatekeeper Vesper", EnemyType.GATEKEEPER_VESPER.displayName)
    val stages = QuestStage.entries
    for (f in stages) for (w in stages) assertFalse("$f $w", "Vesper" in Act4State(entered = true, fragments = f, warden = w).lyraDialogue("Wren"))
    assertTrue("Lyra" in Act4State(entered = true).lyraDialogue("Wren"))
    val source = File(root, "shared/src")
    val kotlin = source.walkTopDown().filter { it.extension == "kt" && it.name != "Session70Test.kt" }.toList()
    assertTrue(kotlin.size > 100)
    val named = Regex("Astronomer Vesper|vesperDialogue|Vesper, astronomer|Vesper's (fire|charts)")
    assertEquals(emptyList<String>(), kotlin.filter { named.containsMatchIn(it.readText()) }.map { it.name })
    for (own in listOf("domain/Act4.kt", "engine/StarfallSanctum.kt", "engine/AstralCauseway.kt", "engine/AeliraFight.kt", "engine/MalakorFight.kt", "ui/StarfallArt.kt"))
      assertFalse(own, Regex("Vesper\\b").containsMatchIn(File(source, "commonMain/kotlin/com/example/froddom/$own").readText()))
  }

  // ============================================================== 2. The three sheets

  @Test fun theNewSheetsReplaceTheStandIns() {
    val slicer = File(root, "tools/slice_sprites.py").readText()
    val stand = slicer.substringAfter("\nRECOLOURS = {").substringBefore("\n}")
    val owned = listOf("sprite_enemy_starfall_stargazer", "sprite_enemy_astral_golem", "sprite_enemy_owl_knight", "sprite_crest_tier13", "sprite_crest_tier14", "sprite_crest_tier15")
    for (s in owned) {
      assertFalse("$s is its own art", "\"$s\"" in stand)
      assertTrue(s, "Prop(\"$s\"" in slicer && File(drawables, "$s.webp").exists())
    }
    for (sheet in listOf("sheet_malakor", "sheet_act4_enemies", "sheet_rift_crests_13_15")) assertTrue(sheet, File(root, "raw_sprites/$sheet.png").exists() && "\"$sheet\": (" in slicer)
    assertEquals(owned.size, owned.map { File(drawables, "$it.webp").readBytes().toList() }.toSet().size)
    assertEquals(0f, CreatureArt.of(EnemyType.STARFALL_STARGAZER).hover, 0f)
  }

  // ============================================================== 3. The way in, and the place

  @Test fun theStarRoadOpensWithQuestThirteen() {
    for (stage in listOf(QuestStage.NOT_STARTED, QuestStage.ACTIVE, QuestStage.READY_TO_TURN_IN)) {
      val g = engine(pilgrim(Act4State(entered = true, fragments = stage, aeliraSlain = stage == QuestStage.READY_TO_TURN_IN)))
      assertFalse("$stage", g.enterStarRoad())
      assertFalse("$stage", g.areaUnlocked(ResetArea.STAR_ROAD))
      assertFalse("$stage", Waystone.ASTRAL_CAUSEWAY in g.hero.waystones)
    }
    val g = engine(pilgrim())
    g.clear()
    val arch = g.world.npcs.single { it.kind == NpcKind.STAR_ROAD }
    g.placeHero(arch.pos + Vec2(0f, 1.2f))
    assertEquals("Enter", (g.interaction() as Interaction.WithNpc).let { it.label })
    g.interact()
    g.tick(0.05f)
    arrived(g)
  }

  private fun arrived(g: GameEngine) {
    assertEquals(Zone.ASTRAL_CAUSEWAY, g.zone)
    assertTrue(g.inHaven && g.world.inStarSanctuary(g.pos) && g.hero.act4.causeway && Waystone.ASTRAL_CAUSEWAY in g.hero.waystones)
    assertEquals(1, g.events.filterIsInstance<GameEvent.WaystoneAttuned>().size)
    assertEquals(ActTab.ACT_IV, g.zone.actTab)
    assertEquals(45..47, g.zone.levels)
    assertTrue(g.areaUnlocked(ResetArea.STAR_ROAD))
  }

  @Test fun walkingIntoTheArchIsEnoughBothWays() {
    val g = engine(pilgrim())
    g.clear()
    val arch = g.world.npcs.single { it.kind == NpcKind.STAR_ROAD }
    g.placeHero(arch.pos + Vec2(0f, 3f))
    g.tick(0.5f, Vec2(1f, 0f))
    assertEquals("passing by is not walking in", Zone.STARFALL_SANCTUM, g.zone)
    g.placeHero(arch.pos + Vec2(0f, 3f))
    repeat(180) { if (g.zone == Zone.STARFALL_SANCTUM) g.update(dt, Vec2(0f, -1f), false) }
    g.tick(0.05f)
    arrived(g)
    g.tick(0.5f)
    assertEquals("and there they stay", Zone.ASTRAL_CAUSEWAY, g.zone)
    val back = g.world.npcs.single { it.kind == NpcKind.STAR_ROAD_RETURN }
    g.placeHero(back.pos + Vec2(0f, 2f))
    repeat(180) { if (g.zone == Zone.ASTRAL_CAUSEWAY) g.update(dt, Vec2(0f, -1f), false) }
    assertTrue("by Lyra's fire", g.world.inLee(g.pos))
    // Aelira is on her dais again after a reload: she doesn't bar a road that is open.
    val again = engine(pilgrim(told.walkRoad()))
    again.clear(keep = again.aelira)
    again.placeHero(arch.pos + Vec2(0f, 3f))
    repeat(180) { if (again.zone == Zone.STARFALL_SANCTUM) { again.hp = again.stats.maxHp.toFloat(); again.update(dt, Vec2(0f, -1f), false) } }
    assertTrue(again.aelira.alive && again.zone == Zone.ASTRAL_CAUSEWAY)
    // A dark arch is only an arch.
    val shut = engine(pilgrim(Act4State(entered = true)))
    shut.clear()
    shut.placeHero(arch.pos + Vec2(0f, 2f))
    shut.tick(2f, Vec2(0f, -1f))
    assertEquals(Zone.STARFALL_SANCTUM, shut.zone)
  }

  @Test fun itsWaystoneAnswersFromOakhaven() {
    val stone = Waystone.ASTRAL_CAUSEWAY
    assertNotNull(Waystone.travelBlocker(pilgrim(), stone))
    val g = engine(pilgrim(told.walkRoad()).attune(stone))
    g.placeHero(g.world.npcs.first { it.waystone == Waystone.OAKHAVEN }.pos + Vec2(0f, 1f))
    assertTrue(g.travel(stone))
    assertEquals(Zone.ASTRAL_CAUSEWAY, g.zone)
    assertTrue(g.inHaven)
    assertEquals(ActTab.ACT_IV, Waystone.tab(stone))
    assertEquals(listOf(Waystone.STARFALL_SANCTUM, stone, Waystone.STAR_CROWN), Waystone.inTab(ActTab.ACT_IV))
    assertEquals(45..47, Waystone.levels(stone))
    assertEquals("Quest XIV", Waystone.quest(stone))
  }

  @Test fun everythingOnTheCausewayCanBeReachedOnFoot() {
    val w = World()
    val spots = AstralCauseway.CAMPS.map { it.second } + AstralCauseway.FISSURES.map { it.at } + AstralCauseway.MALAKOR + AstralCauseway.EXIT + AstralCauseway.WAYSTONE + (AstralCauseway.STAR_GATE + Vec2(0f, 1.4f))
    for (p in spots) assertTrue("$p", !w.isSolidAt(w.starRoad(p)) && w.walkable(w.starRoadArrival, w.resolve(w.starRoad(p) + Vec2(0f, 0.9f), 0.35f)))
    for ((t, p) in AstralCauseway.CAMPS) {
      assertTrue("$t at $p", p.dist(AstralCauseway.ARRIVAL) > t.aggroRange && !w.inStarSanctuary(w.starRoad(p)) && !w.onAltar(w.starRoad(p)))
      for (o in w.obstacles) if (o.pos.dist(w.starRoad(p)) < 6f) assertTrue("$t in ${o.kind} at $p", o.pos.dist(w.starRoad(p)) > o.radius + t.radius)
    }
    for (f in AstralCauseway.FISSURES) for (e in AstralCauseway.ends(f.at, f.angle, f.half).toList()) {
      assertTrue("a crack lies in the stone it splits: ${f.at}", !w.isSolidAt(w.starRoad(e)))
      assertTrue("none by the fire, nor in his fight", !w.inStarSanctuary(w.starRoad(e)) && !w.onAltar(w.starRoad(e)))
    }
    val folk = w.npcs.filter { w.zoneAt(it.pos) == Zone.ASTRAL_CAUSEWAY }
    assertEquals(setOf(NpcKind.STAR_ROAD_RETURN, NpcKind.STAR_GATE, NpcKind.CAMPFIRE, NpcKind.STASH, NpcKind.WAYSTONE), folk.map { it.kind }.toSet())
    for (a in folk) for (b in folk) if (a !== b) assertTrue("${a.kind} ${b.kind}", a.pos.dist(b.pos) > 3.5f)
    assertEquals("the Sanctum still ends where it did", Zone.STARFALL_SANCTUM, w.zoneAt(w.starfall(StarfallSanctum.LYRA)))
  }

  @Test fun itsGarrisonIsTheSanctumsFourLevelsOn() {
    val g = engine(pilgrim())
    assertTrue(g.roadGarrison().size > g.starfallKeepers().size)
    assertTrue(g.roadGarrison().all { it.level in 45..47 && !it.inCellar && it.hp == it.maxHp })
    assertTrue("the Sanctum's own are untouched", g.starfallKeepers().all { it.level in 41..44 })
    assertEquals(setOf(EnemyType.STARFALL_STARGAZER, EnemyType.VOID_OWL_KNIGHT, EnemyType.ASTRAL_GOLEM, EnemyType.LORD_MALAKOR), g.roadGarrison().map { it.type }.toSet())
    assertNotNull(Bestiary.of(EnemyType.LORD_MALAKOR))
    assertEquals(ResetArea.STAR_ROAD, GameEngine.resetAreaOf(Zone.ASTRAL_CAUSEWAY))
    // Its champions are many, and they are real ones.
    val packs = (1L..12L).map { s -> GameEngine(pilgrim(), seed = s, wandererChance = 0f).let { e -> e.roadGarrison().count { it.isChampion } to e.starfallKeepers().count { it.isChampion } } }
    println("Champions on the Causeway, and in the Sanctum: $packs")
    assertTrue(packs.sumOf { it.first } > packs.sumOf { it.second })
  }

  @Test fun whatFallsThereIsOfItsOwnLevels() {
    val g = engine(pilgrim())
    g.placeHero(g.world.starRoad(Vec2(52f, 57f)))
    repeat(30) {
      for (e in g.roadGarrison()) {
        if (!e.alive) { e.reset(); e.hp = 1f }
        g.damageEnemy(e, Hit(1e7f, false), lifeOnHit = false)
      }
    }
    val gear = g.drops.mapNotNull { it.item }.filter { it.crest == null && it.rune == null }
    assertTrue("${gear.size}", gear.size > 60)
    assertEquals(emptyList<Int>(), gear.filter { it.rarity != Rarity.RELIC && it.itemLevel !in 45..47 }.map { it.itemLevel })
    val r = Random(4)
    val field = List(900) { RiftCrests.causewayTier(r) }.groupingBy { it }.eachCount()
    val his = List(900) { RiftCrests.malakorTier(r) }.groupingBy { it }.eachCount()
    assertEquals(setOf(13, 14, 15), field.keys)
    assertTrue(his.getValue(15) > field.getValue(15))
  }

  @Test fun aHeroWhoFallsThereWakesByLyrasFire() {
    val g = engine(pilgrim(told.walkRoad()))
    g.clear()
    g.placeHero(g.world.starRoad(Vec2(52f, 57f)))
    g.tick(0.1f)
    assertEquals(Waystone.STARFALL_SANCTUM, g.hero.resumeAt)
    g.hurtHero(1e9f, null)
    g.tick(GameEngine.RESPAWN_DELAY + 0.2f)
    assertTrue(g.world.inLee(g.pos))
  }

  @Test fun aFissureWellsUpThenStrikesAlongItsLength() {
    val g = engine(pilgrim(told.walkRoad()))
    g.clear()
    val f = AstralCauseway.FISSURES[0]
    val at = g.world.starRoad(f.at)
    val full = g.stats.maxHp.toFloat()
    fun hurtAt(p: Vec2): Float? { // how long the crack that struck had been told
      g.placeHero(p)
      g.hazards.clear()
      repeat((AstralCauseway.FISSURE_PERIOD * 1.5f / dt).toInt()) {
        g.hp = full
        g.update(dt, Vec2.ZERO, false)
        if (g.hp < full * 0.95f) return g.hazards.filter { it.kind == HazardKind.VOID_FISSURE }.maxOf { it.age }
      }
      return null
    }
    val ends = AstralCauseway.ends(at, f.angle, f.half)
    for (p in listOf(at, ends.first, ends.second)) hurtAt(p).let { assertTrue("$p $it", it != null && it >= AstralCauseway.FISSURE_FUSE - 0.05f) }
    assertNull("there is a way round", hurtAt(ends.second + Vec2(0f, 2.4f)))
    assertNull(hurtAt(at + Vec2(-2f, 0f)))
    assertNull("and none in the sanctuary", hurtAt(g.world.starRoadArrival))
    assertTrue("time to step off it", (AstralCauseway.FISSURE_WIDTH + GameEngine.HERO_RADIUS) / 3.4f < AstralCauseway.FISSURE_FUSE - 0.6f)
    assertTrue("and between two bursts to cross", AstralCauseway.FISSURE_PERIOD - AstralCauseway.FISSURE_FUSE > 2f)
  }

  // ============================================================== 4. Lord Malakor

  /** Alone with him, the hero unkillable, he held at [health]: every attack he winds up in [seconds]. */
  private fun duel(health: Float, seconds: Float, off: Vec2 = Vec2(0f, 6.5f), at: (GameEngine) -> Unit = {}): List<AttackKind> {
    val g = engine(pilgrim(told.walkRoad()))
    val m = g.malakor
    g.clear(keep = m)
    g.placeHero(g.world.starRoad(AstralCauseway.MALAKOR) + off)
    val seen = ArrayList<AttackKind>()
    var was = false
    repeat((seconds / dt).toInt()) {
      g.hp = g.stats.maxHp.toFloat()
      m.hp = m.maxHp * health
      g.update(dt, Vec2.ZERO, false)
      val now = m.state == AiState.WINDUP
      if (now && !was) seen += m.pendingAttack!!
      was = now
      at(g)
    }
    return seen
  }

  @Test fun heOpensARiftAndCleavesAndFromHalfHealthCallsLightning() {
    val fresh = duel(1f, 18f)
    assertEquals(AttackKind.ASTRAL_RIFT, fresh.first())
    assertEquals("$fresh", setOf(AttackKind.ASTRAL_RIFT, AttackKind.VOID_CLEAVE), fresh.toSet())
    val hurt = duel(0.5f, 18f)
    assertEquals("$hurt", AttackKind.VOID_LIGHTNING, hurt.first { it != AttackKind.ASTRAL_RIFT })
    assertEquals("$hurt", setOf(AttackKind.ASTRAL_RIFT, AttackKind.VOID_CLEAVE, AttackKind.VOID_LIGHTNING), hurt.toSet())
    assertTrue("faster: ${hurt.size} against ${fresh.size}", hurt.size > fresh.size)
    assertTrue(MalakorFight.cleaveWindup(true) < MalakorFight.cleaveWindup(false) && MalakorFight.breather(true) < MalakorFight.breather(false))
    assertTrue("still time to see it", MalakorFight.cleaveWindup(true) > 0.6f)
  }

  @Test fun theCleaveIsAWideCrescentBeforeHim() {
    var arc: Telegraph.Arc? = null
    duel(1f, 14f) { g -> (g.malakor.telegraph() as? Telegraph.Arc)?.let { arc = it } }
    assertEquals(MalakorFight.CLEAVE_RADIUS, arc!!.radius, 1e-4f)
    assertTrue(arc.arc > 2.4f && arc.arc < 3.14f)
  }

  @Test fun theRiftIsToldDragsAndBursts() {
    var mark: Telegraph.Circle? = null
    var rift: Hazard? = null
    var most = 0
    val g = engine(pilgrim(told.walkRoad()))
    val m = g.malakor
    g.clear(keep = m)
    g.placeHero(g.world.starRoad(AstralCauseway.MALAKOR) + Vec2(0f, 9f))
    val full = g.stats.maxHp.toFloat()
    for (i in 0 until 400) {
      g.hp = full
      g.update(dt, Vec2.ZERO, false)
      (m.telegraph() as? Telegraph.Circle)?.let { mark = it }
      rift = g.hazards.firstOrNull { it.kind == HazardKind.VOID_RIFT }
      most = maxOf(most, g.hazards.count { it.kind == HazardKind.VOID_RIFT })
      if (rift != null) break
    }
    val r = rift!!
    assertEquals(MalakorFight.RIFT_RADIUS, mark!!.radius, 1e-4f)
    assertEquals("where he marked it", 0f, r.pos.dist(mark!!.center), 1e-3f)
    // It drags whoever stands near, and only so far.
    m.stunTimer = 60f
    fun stand(at: Vec2) { g.placeHero(at); g.hazards += r } // a warp clears the ground
    stand(r.pos + Vec2(6f, 0f))
    g.tick(0.5f)
    assertEquals(6f - MalakorFight.RIFT_PULL * 0.5f, g.pos.dist(r.pos), 0.1f)
    // From its middle, warned, a hero walks out of it; one who stands is struck when it bursts and not before.
    val speed = g.heroMoveSpeed()
    assertTrue("$speed", (speed - MalakorFight.RIFT_PULL) * (MalakorFight.RIFT_FUSE - 0.1f) + speed * (MalakorFight.RIFT_WINDUP - 0.4f) > MalakorFight.RIFT_RADIUS + GameEngine.HERO_RADIUS)
    stand(r.pos)
    g.hp = full
    var at = 0f
    while (g.hp >= full * 0.95f && at < 3f) { g.update(dt, Vec2.ZERO, false); at = r.age }
    assertEquals(MalakorFight.RIFT_FUSE, at, 0.05f)
    assertEquals(1, most)
    assertEquals(Vec2.ZERO, MalakorFight.pull(Vec2.ZERO, Vec2(MalakorFight.RIFT_REACH + 0.1f, 0f), dt))
  }

  @Test fun theLightningStrikesFiveSpotsOneAfterAnother() {
    var call: List<Hazard>? = null
    duel(0.45f, 6f) { g -> g.hazards.filter { it.kind == HazardKind.VOID_BOLT }.let { if (call == null && it.isNotEmpty()) call = it } }
    val bolts = call!!
    assertEquals(MalakorFight.BOLTS, bolts.size)
    bolts.zipWithNext { a, b -> assertTrue(b.fuse > a.fuse) }
    for (a in bolts) for (b in bolts) if (a !== b) assertTrue("no two on one spot", a.pos.dist(b.pos) > MalakorFight.BOLT_RADIUS + GameEngine.HERO_RADIUS)
    assertTrue("the first can be walked out of", (MalakorFight.BOLT_RADIUS + GameEngine.HERO_RADIUS) / 3.4f < MalakorFight.boltFuse(0) - 0.3f)
    var early = false
    duel(1f, 14f) { g -> early = early || g.hazards.any { it.kind == HazardKind.VOID_BOLT } }
    assertFalse(early)
  }

  @Test fun offHisAltarThereIsNoFightAndHeIsWholeAgain() {
    val g = engine(pilgrim(told.walkRoad()))
    val m = g.malakor
    g.clear(keep = m)
    g.placeHero(g.world.starRoad(AstralCauseway.MALAKOR) + Vec2(0f, 5f))
    g.tick(0.5f)
    assertTrue(m.awake)
    m.hp = m.maxHp * 0.5f
    g.tick(0.05f)
    assertEquals("at half, not under it", 2, m.phaseSeen)
    g.tick(1.5f)
    g.placeHero(g.world.starRoad(Vec2(49f, 27f)))
    g.tick(0.1f)
    assertEquals(m.maxHp, m.hp, 0.5f)
    assertEquals(AiState.IDLE, m.state)
    assertTrue(m.phaseSeen < 2 && g.hazards.none { it.kind == HazardKind.VOID_RIFT || it.kind == HazardKind.VOID_BOLT })
  }

  @Test fun hisFourPosesAreSlicedAndOfOneSize() {
    val poses = MalakorPose.entries.map { SpriteId.boss(it) }
    assertEquals(4, poses.toSet().size)
    assertEquals(4, poses.map { File(drawables, "${it.base}.webp").readBytes().toList() }.toSet().size)
    val scale = poses.map { it.heightTiles / SpriteManifest.frames.getValue(it.base).bodyHeight }
    for (s in scale) assertEquals(scale.first(), s, scale.first() * 0.01f)
    assertTrue("\"sheet_malakor\": (2, 2" in File(root, "tools/slice_sprites.py").readText())
    assertEquals(SpriteId.MALAKOR, CreatureArt.of(EnemyType.LORD_MALAKOR).sprite)
    assertEquals(MalakorPose.IDLE, BossPose.resting(EnemyType.LORD_MALAKOR))
  }

  @Test fun heChangesPoseWithHisFightAndOneMeltsIntoTheNext() {
    val wanted = mapOf(AttackKind.VOID_CLEAVE to MalakorPose.CLEAVE, AttackKind.ASTRAL_RIFT to MalakorPose.CHANNEL, AttackKind.VOID_LIGHTNING to MalakorPose.CHANNEL)
    val seen = HashSet<BossPose>()
    var melting = false
    for (health in listOf(1f, 0.45f)) duel(health, 14f) { g ->
      val m = g.malakor
      if (m.state == AiState.WINDUP) assertEquals("${m.pendingAttack}", wanted.getValue(m.pendingAttack!!), m.poses.now)
      if (m.poses.blend in 0.05f..0.95f && m.poses.before != m.poses.now) melting = true
      seen += m.poses.now
      assertEquals(SpriteId.boss(m.poses.now), CreatureArt.of(m).sprite)
    }
    assertEquals(MalakorPose.entries.toSet<BossPose>(), seen)
    assertTrue(melting)
  }

  // ============================================================== 5. Quest XIV

  @Test fun wardenOfTheStarRoadFromFirstWordToReward() {
    assertFalse("after Quest XIII", engine(pilgrim(told.copy(fragments = QuestStage.READY_TO_TURN_IN))).acceptWarden())
    val g = engine(pilgrim())
    assertNotNull(townBadges(g.hero)[NpcKind.ASTRONOMER])
    assertTrue("Malakor" in g.hero.act4.lyraDialogue("Wren"))
    assertTrue(g.acceptWarden())
    assertFalse("once", g.acceptWarden())
    assertNull(g.turnInWarden())
    assertTrue(g.enterStarRoad())
    g.placeHero(g.world.starRoad(AstralCauseway.MALAKOR) + Vec2(0f, 5f))
    g.tick(0.05f)
    g.damageEnemy(g.malakor, Hit(1e7f, false), lifeOnHit = false)
    assertEquals(QuestStage.READY_TO_TURN_IN, g.hero.act4.warden)
    assertTrue("his first fall leaves a Crest", g.drops.any { it.item?.crest?.tier in 13..15 })
    fun gateSays(): String {
      g.placeHero(g.world.npcs.single { it.kind == NpcKind.STAR_GATE }.pos + Vec2(0f, 1.1f))
      g.drops.clear()
      g.events.clear()
      g.interact()
      return g.events.filterIsInstance<GameEvent.Toast>().single().text
    }
    assertEquals(Act4State.GATE_DARK, gateSays())
    val gold = g.hero.gold
    val reward = g.turnInWarden()!!
    assertTrue(reward.rarity >= Rarity.RARE)
    if (reward.unique == null) assertEquals(47, reward.itemLevel)
    assertEquals(47, Act4State.WARDEN_ITEM_LEVEL)
    assertEquals(gold + Act4State.WARDEN_GOLD, g.hero.gold)
    assertTrue(g.hero.act4.roadCleared)
    g.events.clear()
    g.placeHero(g.world.npcs.single { it.kind == NpcKind.STAR_GATE }.pos + Vec2(0f, 1.1f))
    g.interact()
    assertEquals("the way to the finale (Session 71)", Zone.STAR_CROWN_OBSERVATORY, g.zone)
    assertNull("once", g.turnInWarden())
    assertNotNull("Session 71: and she has Quest XV", townBadges(g.hero)[NpcKind.ASTRONOMER])
    assertEquals(g.hero.act4, SaveCodec.decode(SaveCodec.encode(g.hero))!!.act4)
  }

  @Test fun heMayFallEarlyAndAnOlderSaveLoads() {
    assertEquals(QuestStage.READY_TO_TURN_IN, told.walkRoad().malakorFell().acceptWarden().warden)
    assertEquals("v0.69's line", told, Act4State.decode("true,COMPLETE,true"))
    assertEquals(told.copy(causeway = true), Act4State.decode("true,COMPLETE,true,true,rubbish"))
  }
}
