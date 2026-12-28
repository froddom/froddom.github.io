package com.example.froddom

import androidx.compose.ui.geometry.Size
import com.example.froddom.domain.Act2State
import com.example.froddom.domain.Act3State
import com.example.froddom.domain.Act4State
import com.example.froddom.domain.ChartState
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.StarChart
import com.example.froddom.domain.StarTier
import com.example.froddom.domain.StarTodo
import com.example.froddom.domain.Vision
import com.example.froddom.domain.VisionBiome
import com.example.froddom.domain.VisionBlueprint
import com.example.froddom.domain.VisionGuardian
import com.example.froddom.domain.VisionRealm
import com.example.froddom.engine.AiState
import com.example.froddom.engine.AirMood
import com.example.froddom.engine.Atmosphere
import com.example.froddom.engine.AttackKind
import com.example.froddom.engine.Bestiary
import com.example.froddom.engine.BestiaryKind
import com.example.froddom.engine.BossPose
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.GameEvent
import com.example.froddom.engine.GuardianPose
import com.example.froddom.engine.GuardianStance
import com.example.froddom.engine.HazardKind
import com.example.froddom.engine.Hit
import com.example.froddom.engine.OrganicGen
import com.example.froddom.engine.ProjectileKind
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.VisionCast
import com.example.froddom.engine.VisionGuardianFight
import com.example.froddom.engine.WaystonePad
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import com.example.froddom.ui.ChartLayout
import com.example.froddom.ui.CreatureArt
import com.example.froddom.ui.SpriteId
import com.example.froddom.ui.SpriteManifest
import com.example.froddom.ui.styleOf
import com.example.froddom.ui.wrapAtSpaces
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 99: the six Vision Realms, their wings and Waystone Pads, their creatures and Guardians, and what a Star-Lens says of its star. */
class Session99Test {
  private val dt = 1f / 60f
  private val root = generateSequence(File(".").absoluteFile) { it.parentFile }.first { File(it, "raw_sprites").exists() }
  private val drawables = File(root, "shared/src/commonMain/composeResources/drawable")
  private val x0 = World.VISION_X.toInt()

  private fun starwalker() = hero(level = 50).let { it.copy(story = it.story.copy(crownReforged = true), chart = ChartState(StarChart.visions.map { v -> v.id }.toSet(), 68)) }.riftsOpen().copy(
    act2 = Act2State(descentOpen = true, introSeen = true, lantern = QuestStage.COMPLETE, ambushes = 3, galleries = QuestStage.COMPLETE, geodes = 3, kragSlain = true, vesperaSlain = true),
    act3 = Act3State(
      ascended = true, ascent = QuestStage.COMPLETE, beaconMask = 7, captainSlain = true, climbed = true, chime = QuestStage.COMPLETE, bellMask = 7, corvusSlain = true,
      summited = true, crown = QuestStage.COMPLETE, solariusSlain = true,
    ),
    act4 = Act4State(entered = true, aurelionSlain = true),
  )
  private fun enter(v: Vision): GameEngine = GameEngine(starwalker(), seed = 11L, championOdds = ChampionOdds.NONE, wandererChance = 0f).apply {
    placeHero(world.astrolabe + Vec2(0f, 1f))
    assertTrue(v.name, openVision(v, giveLens(v).id))
  }
  private fun GameEngine.tick(seconds: Float) = repeat((seconds / dt).toInt()) { update(dt, Vec2.ZERO, false) }
  private fun starOf(g: VisionGuardian) = StarChart.visions.first { it.guardian == g }

  // ============================================================== 1. The realms

  @Test fun everyStarLiesInOneOfSixRealmsAndEveryTierShowsSeveral() {
    assertEquals(6, VisionRealm.entries.size)
    for (t in 1..15) assertTrue("tier $t", StarChart.ofTier(t).map { it.realm }.toSet().size >= 4)
    for (r in VisionRealm.entries) {
      assertTrue("$r", StarChart.visions.count { it.realm == r } in 9..14)
      assertTrue("$r from low tiers to high", StarChart.visions.filter { it.realm == r }.let { l -> l.minOf { it.tier } <= 4 && l.maxOf { it.tier } >= 13 })
      assertTrue(r.flavor.isNotBlank() && r.displayName.isNotBlank())
      assertEquals(r, r.tileset.realm)
      assertNotNull("$r has open ground between its islands", styleOf(r.tileset).deep)
      assertTrue("$r keeps its own Guardian", StarChart.visions.any { it.realm == r && it.guardian == r.guardian })
    }
    assertEquals("each its own air", 6, VisionRealm.entries.map(Atmosphere::moodOf).toSet().size)
    assertFalse(AirMood.NONE in VisionRealm.entries.map(Atmosphere::moodOf))
    // The older tilesets have no deep: they are drawn as they were.
    for (b in VisionBiome.entries.filter { b -> VisionRealm.entries.none { it.tileset == b } }) assertNull("$b", styleOf(b).deep)
  }

  @Test fun aVisionIsFilledWithItsRealmsFourAndSaysWhereItLies() {
    assertEquals("24 of them, none shared", 24, VisionRealm.entries.flatMap { VisionCast.creatures(it) }.toSet().size)
    for (r in VisionRealm.entries) {
      val v = StarChart.visions.first { it.realm == r }
      val g = enter(v)
      val foes = g.enemies.filter { it.vision && it.alive && !it.type.isBoss }.map { it.type }.toSet()
      assertTrue("$r: $foes", foes.isNotEmpty() && VisionCast.creatures(r).containsAll(foes))
      assertEquals(r, g.world.visionRealm)
      assertTrue(g.events.filterIsInstance<GameEvent.Banner>().any { r.displayName in it.sub.orEmpty() && r.flavor in it.sub.orEmpty() && it.title == v.name })
    }
  }

  // ============================================================== 2. The pictures

  @Test fun everyNewSpriteIsSlicedMappedAndSmall() {
    val slicer = File(root, "tools/slice_sprites.py").readText()
    val sheets = listOf(
      "thalassor_kraken", "tideworn_pirates", "brambleheart_boss", "whispering_glade_enemies", "mycelia_boss", "sunken_root_enemies", "vesper_ix_boss", "clockwork_belfry_enemies",
      "pyrrhus_boss", "sunstone_spire_enemies", "nyx_vael_boss", "starfall_sanctum_enemies",
    )
    for (s in sheets) assertTrue(s, File(root, "raw_sprites/${s}_sheet.png").exists() && "\"${s}_sheet\"" in slicer)
    val beasts = VisionRealm.entries.flatMap { VisionCast.creatures(it) }.map { CreatureArt.of(it).sprite }
    val poses = GuardianPose.entries.map(SpriteId::boss)
    assertEquals(24, poses.size)
    assertEquals("48 pictures, each used once", 48, (beasts + poses).toSet().size)
    var bytes = 0L
    for (id in beasts + poses) {
      val f = SpriteManifest.frames.getValue(id.base)
      val file = File(drawables, "${id.base}.webp")
      assertTrue(id.base, file.exists())
      bytes += file.length()
      assertTrue("${id.base} ${f.width} x ${f.height}", maxOf(f.width, f.height) <= if (id in poses) 256 else 160)
    }
    assertTrue("$bytes bytes in all", bytes < 1_300_000)
    for (t in VisionGuardianFight.TYPES) assertEquals(SpriteId.boss(GuardianPose.of(t)), CreatureArt.of(t).sprite)
  }

  @Test fun everyOneOfThemHasItsOwnPage() {
    val new = VisionRealm.entries.flatMap { VisionCast.creatures(it) } + VisionGuardianFight.TYPES
    for (t in new) assertNotNull("$t", Bestiary.of(t))
    assertEquals(VisionGuardianFight.TYPES.toSet(), Bestiary.entries.filter { it.kind == BestiaryKind.GUARDIAN }.map { it.type }.toSet())
  }

  // ============================================================== 3. The ground

  @Test fun everyVisionIsTwoOrThreeWingsJoinedOnFootAndByPads() {
    assertTrue("four tenths larger than the 104 x 92 of old", OrganicGen.W >= 104 * 1.39f && OrganicGen.H >= 92 * 1.39f)
    val counts = mutableSetOf<Int>()
    for (v in StarChart.grown) {
      val m = OrganicGen.vision(v.seed, v.shape, x0)
      counts += m.wings.size
      assertTrue("${v.id}: ${m.wings.size} wings", m.wings.size in 2..3)
      for (i in m.wings.indices) for (j in 0 until i) m.wings[i].let { a -> m.wings[j].let { b -> assertTrue("${v.id}: wings $j and $i apart", a.right < b.left || b.right < a.left || a.bottom < b.top || b.bottom < a.top) } }
      val links = m.pads.groupBy { it.link }
      assertTrue("${v.id}: a pair for every way over", links.size >= m.wings.size - 1)
      for ((link, two) in links) {
        assertEquals("${v.id} $link", 2, two.size)
        assertEquals("${v.id} $link leads there and back", two[0].at to two[0].to, two[1].to to two[1].at)
        assertTrue("${v.id} $link is a way worth taking", two[0].at.dist(two[1].at) > 8f)
      }
      for (p in m.pads) assertTrue("${v.id}: a pad on open ground", (-1..1).all { dy -> (-1..1).all { dx -> m.isFloor(p.at.x.toInt() + dx, p.at.y.toInt() + dy) } })
      for ((i, p) in m.pads.withIndex()) for (q in m.pads.drop(i + 1)) assertTrue("${v.id}: pads apart", p.at.dist(q.at) > 2 * WaystonePad.CLEAR)
      // The pads are a short cut: all of it can still be walked.
      val seen = HashSet<Pair<Int, Int>>()
      val queue = ArrayDeque(listOf(m.entrance.x.toInt() to m.entrance.y.toInt())).also { seen += it.first() }
      while (queue.isNotEmpty()) { val (x, y) = queue.removeFirst(); for (n in listOf(x + 1 to y, x - 1 to y, x to y + 1, x to y - 1)) if (m.isFloor(n.first, n.second) && seen.add(n)) queue += n }
      for (p in m.pads.map { it.at } + m.camps + m.arena) assertTrue("${v.id}: $p", p.x.toInt() to p.y.toInt() in seen)
    }
    assertEquals(setOf(2, 3), counts)
  }

  @Test fun aPadCarriesTheHeroToItsPartnerOnceUntilTheyStepOff() {
    val v = StarChart.visions.first { it.realm == VisionRealm.TIDEWORN_COAST }
    val g = enter(v)
    g.enemies.filter { it.vision && !it.type.isBoss && it.alive }.forEach { g.damageEnemy(it, Hit(1e9f, false), lifeOnHit = false) }
    val pad = g.world.visionPads.first()
    g.placeHero(pad.at)
    g.update(dt, Vec2.ZERO, false)
    assertTrue("on its partner", g.pos.dist(pad.to) < 0.5f)
    assertEquals(1, g.padHops)
    g.tick(2f)
    assertEquals("and stays there", 1, g.padHops)
    // Off it, past the 0.4 seconds, and on again: back.
    g.placeHero(pad.to + Vec2(WaystonePad.CLEAR + 0.2f, 0f)); g.update(dt, Vec2.ZERO, false)
    g.placeHero(pad.to); g.update(dt, Vec2.ZERO, false)
    assertEquals(2, g.padHops)
    assertTrue(g.pos.dist(pad.at) < 0.5f)
    // Straight off and on again, inside the cooldown, nothing happens; after it, it does.
    g.placeHero(pad.at + Vec2(WaystonePad.CLEAR + 0.2f, 0f)); g.update(dt, Vec2.ZERO, false)
    g.placeHero(pad.at); g.update(dt, Vec2.ZERO, false)
    assertEquals("0.4 s of quiet", 2, g.padHops)
    g.tick(WaystonePad.COOLDOWN + 0.05f)
    assertEquals(3, g.padHops)
  }

  @Test fun aBlueprintMayHaveARealmAndPadsAndAnOlderOneHasNeither() {
    fun file(extra: String, cut: Boolean, tileset: String = "COPPERMILL"): String {
      val rows = (0 until 20).joinToString { y -> "\"" + (0 until 60).joinToString("") { x -> if (y in 1..18 && x in 1..58 && !(cut && x in 28..32)) "." else "#" } + "\"" }
      return """{"format": "froddom-vision-blueprint", "version": 1, "id": "moss_vault", "tileset": "$tileset", "tiles": [$rows], "spawn": {"x": 4.5, "y": 9.5},
        "guardian": {"type": "THALASSOR", "x": 50.5, "y": 9.5, "radius": 6}, "packs": [{"x": 15.5, "y": 9.5}] $extra}"""
    }
    val pads = """, "pads": [{"x": 24.5, "y": 9.5, "link": "A"}, {"x": 38.5, "y": 9.5, "link": "A"}]"""
    val old = VisionBlueprint.parse(file("", false)).blueprint!!
    assertTrue(!old.ownRealm && old.pads.isEmpty())
    val vault = StarChart.grown.first { it.id == "moss_vault" }
    assertEquals("an older file keeps its tileset's garrison", VisionCast.creatures(VisionBiome.COPPERMILL), VisionCast.creatures(vault.laid(old)))
    assertTrue("can't be reached" in VisionBlueprint.parse(file("", true)).errors.joinToString())
    val laid = VisionBlueprint.parse(file("""$pads, "realm": "TIDEWORN_COAST"""", true)).let { it.blueprint ?: error(it.errors.joinToString()) }
    val g = enter(vault.laid(laid))
    assertEquals(VisionRealm.TIDEWORN_COAST, g.world.visionRealm)
    assertTrue(g.enemies.filter { it.vision && it.alive && !it.type.isBoss }.all { it.type in VisionCast.creatures(VisionRealm.TIDEWORN_COAST) })
    g.placeHero(Vec2(World.VISION_X + 24.5f, 9.5f)); g.update(dt, Vec2.ZERO, false)
    assertTrue("over the gap", g.pos.dist(Vec2(World.VISION_X + 38.5f, 9.5f)) < 0.5f)
    assertTrue("a link is a pair" in VisionBlueprint.parse(file(""", "pads": [{"x": 24.5, "y": 9.5, "link": "A"}]""", false)).errors.joinToString())
    assertTrue("has no link" in VisionBlueprint.parse(file(""", "pads": [{"x": 24.5, "y": 9.5}]""", false)).errors.joinToString())
    assertTrue("unknown kind ATLANTIS" in VisionBlueprint.parse(file(""", "realm": "ATLANTIS"""", false)).errors.joinToString())
  }

  // ============================================================== 4. The Guardians

  /** [who] awake in its own arena with a sturdy hero [off] from it. */
  private fun duel(who: VisionGuardian, off: Vec2 = Vec2(4f, 0f)): Pair<GameEngine, Enemy> {
    val g = enter(starOf(who))
    val e = g.enemies.single { it.vision && it.alive && it.type == VisionCast.guardian(who) }
    g.enemies.filter { it.vision && it !== e && it.alive }.forEach { g.damageEnemy(it, Hit(1e9f, false), lifeOnHit = false) }
    e.pos = g.visionRun!!.map.arena
    e.home = e.pos
    g.placeHero(e.pos + off)
    e.state = AiState.CHASE
    e.attackTimer = 0f
    return g to e
  }

  @Test fun eachGuardianTellsTwoGreatAttacksOfItsOwnAndPosesForThem() {
    assertEquals("twelve in all", 12, VisionGuardianFight.ATTACKS.size)
    for (who in VisionRealm.entries.map { it.guardian }) {
      val (g, e) = duel(who)
      val seen = mutableMapOf<AttackKind, Float>()
      val poses = mutableSetOf<GuardianStance>()
      val laid = mutableSetOf<HazardKind>()
      val thrown = mutableSetOf<ProjectileKind>()
      if (who == VisionGuardian.MYCELIA) e.hp = e.maxHp * 0.45f // her brood comes from half health
      var brood = 0
      var t = 0f
      while (t < 22f) {
        g.placeHeroIfFallen(e)
        e.pendingAttack?.let { k -> if (e.state == AiState.WINDUP && k in VisionGuardianFight.ATTACKS) seen.getOrPut(k) { e.windupTimer } }
        g.update(dt, Vec2.ZERO, false)
        t += dt
        (e.poses.now as? GuardianPose)?.let { poses += it.stance }
        g.hazards.forEach { laid += it.kind }
        g.projectiles.filter { !it.fromHero }.forEach { thrown += it.kind }
        brood = maxOf(brood, g.liveSwarmers().size)
      }
      val both = setOf(VisionGuardianFight.first(e.type), VisionGuardianFight.second(e.type))
      assertTrue("$who: ${seen.keys}", seen.keys.containsAll(both))
      for (k in both) assertTrue("$who tells $k for ${seen[k]} s", seen.getValue(k) >= 0.6f)
      assertTrue("$who: $poses", poses.containsAll(setOf(GuardianStance.ATTACK, GuardianStance.SLAM)))
      when (who) {
        VisionGuardian.BRAMBLEHEART -> assertTrue(HazardKind.BRIAR_BURST in laid && ProjectileKind.BRIAR_THORN in thrown)
        VisionGuardian.THALASSOR -> assertTrue(HazardKind.BRINE_SPOUT in laid)
        VisionGuardian.MYCELIA -> assertTrue("$laid, $brood", HazardKind.SPORE_CLOUD in laid && brood in 1..VisionGuardianFight.BROOD_MOST)
        VisionGuardian.VESPER_IX -> assertTrue("$laid", HazardKind.BRASS_BEAM in laid && HazardKind.WIND_MINE in laid)
        VisionGuardian.PYRRHUS -> assertTrue("$laid", HazardKind.SUN_PILLAR in laid && HazardKind.FLAME_TRAIL in laid)
        else -> assertTrue("$laid", HazardKind.RIFT_METEOR in laid)
      }
      assertEquals(Zone.STAR_VISION, g.zone)
    }
  }
  private fun GameEngine.placeHeroIfFallen(e: Enemy) { hp = stats.maxHp.toFloat(); if (pos.dist(e.pos) > 9f) placeHero(e.pos + Vec2(4f, 0f)) }

  @Test fun everyTelegraphedShapeHasASafePlace() {
    val at = Vec2(100f, 50f)
    // The Briar-Ring: at its heart, and between the rings' moments.
    val briars = VisionGuardianFight.briars(at, 0f)
    assertEquals(VisionGuardianFight.RINGS, briars.map { it.fuse }.toSet().size)
    assertTrue(briars.none { it.at.dist(at) < VisionGuardianFight.THORN_RADIUS })
    // The Tidal Lash: the second goes down the gaps of the first.
    assertTrue(VisionGuardianFight.lashes(true).none { it in VisionGuardianFight.lashes(false) })
    val end = at + Vec2(10f, 0f)
    assertTrue(VisionGuardianFight.lashStrikes(at, end, at + Vec2(5f, 0.3f), 0.3f))
    assertFalse(VisionGuardianFight.lashStrikes(at, end, at + Vec2(5f, 1.4f), 0.3f))
    // The Void Nova: at her feet, or far off.
    assertFalse(VisionGuardianFight.novaStrikes(1.5f, 0.3f))
    assertTrue(VisionGuardianFight.novaStrikes(4f, 0.3f))
    assertFalse(VisionGuardianFight.novaStrikes(8f, 0.3f))
    // The Brass Beam: strikes where it passes, once, and not behind itself.
    val ahead = at + Vec2.fromAngle(0.5f, 6f)
    assertTrue(VisionGuardianFight.beamStrikes(at, 0f, 1f, 0.2f, 0.45f, ahead, 0.3f))
    assertFalse(VisionGuardianFight.beamStrikes(at, 0f, 1f, 1.5f, 1.6f, ahead, 0.3f))
    assertFalse("beyond its length", VisionGuardianFight.beamStrikes(at, 0f, 1f, 0.2f, 0.45f, at + Vec2.fromAngle(0.5f, 14f), 0.3f))
    // Every burst gives more than half a second's notice.
    for (b in briars + VisionGuardianFight.geysers(at, Vec2.ZERO, 1f, true) + VisionGuardianFight.mines(at, at, 1f) + VisionGuardianFight.pillars(at, Vec2.ZERO, 1f, true) + VisionGuardianFight.meteors(at, 1f, true))
      assertTrue(b.fuse >= 0.5f)
  }

  @Test fun myceliasBroodGoesWithHerAndAGuardianShowsItsWounds() {
    val (g, e) = duel(VisionGuardian.MYCELIA)
    e.hp = e.maxHp * 0.3f
    var t = 0f
    var hurt = false
    while (t < 12f && (g.liveSwarmers().isEmpty() || !hurt)) { g.placeHeroIfFallen(e); g.update(dt, Vec2.ZERO, false); t += dt; hurt = hurt || (e.poses.now as? GuardianPose)?.stance == GuardianStance.HURT }
    assertTrue(g.liveSwarmers().isNotEmpty() && hurt)
    assertTrue(g.liveSwarmers().all { it.minion })
    g.damageEnemy(e, Hit(1e9f, false), lifeOnHit = false)
    assertTrue("they go with her", g.liveSwarmers().isEmpty())
    assertNotNull(BossPose.resting(e.type))
  }

  // ============================================================== 5. The Star Chart and the lenses

  @Test fun aNameIsBrokenOnlyAtItsSpaces() {
    for (v in StarChart.visions) for (room in listOf(20f, 60f, 74f, 96f, 200f)) {
      val lines = wrapAtSpaces(v.name, room) { it.length * 6f }.split('\n')
      assertEquals(v.name, lines.joinToString(" "))
      for (l in lines) assertTrue("$l at $room", l.length * 6f <= room || ' ' !in l)
    }
    assertEquals("Hedge-Knight's\nRest", wrapAtSpaces("Hedge-Knight's Rest", 90f) { it.length * 6f })
  }

  @Test fun theChosenStarOpensWholeWithRoomForItsName() {
    for (size in listOf(Size(360f, 250f), Size(365f, 200f), Size(770f, 380f), Size(330f, 160f))) for (v in StarChart.visions) {
      val map = ChartLayout(size, 1f, ChartLayout.opening(size, 1f, v))
      val p = map.at(v)
      assertTrue("${v.name} at $p on $size", p.x in map.radius()..size.width - map.radius() && p.y in map.radius()..size.height - map.radius() - 24f)
    }
  }

  @Test fun aLensSaysWhatItsStarStillWants() {
    val v = StarChart.visions.first()
    val dark = ChartState()
    assertEquals(StarTodo.UNLIT, dark.todo(v.id))
    assertEquals(StarTodo.NEEDS_RARE, dark.completed(v, StarTier.PLAIN).todo(v.id))
    assertEquals(StarTodo.NEEDS_RARE, dark.completed(v, StarTier.MAGIC).todo(v.id))
    assertNull(dark.completed(v, StarTier.RARE).todo(v.id))
    assertEquals("NEW ★" to "Unlit Star — Clear to light", StarTodo.UNLIT.badge to StarTodo.UNLIT.line)
    assertEquals("★+" to "Needs Rare clear for full Atlas bonus", StarTodo.NEEDS_RARE.badge to StarTodo.NEEDS_RARE.line)
  }
}
