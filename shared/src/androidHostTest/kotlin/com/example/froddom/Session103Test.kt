package com.example.froddom

import com.example.froddom.domain.Act4State
import com.example.froddom.domain.Apex
import com.example.froddom.domain.ApexState
import com.example.froddom.domain.ChartState
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.MapSynthesis
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.StarChart
import com.example.froddom.domain.StarLens
import com.example.froddom.domain.StarLenses
import com.example.froddom.domain.StarOffering
import com.example.froddom.domain.Unlock
import com.example.froddom.domain.VisionBiome
import com.example.froddom.domain.VisionBlueprint
import com.example.froddom.domain.VisionGuardian
import com.example.froddom.domain.VisionRealm
import com.example.froddom.engine.AiState
import com.example.froddom.engine.ApexFight
import com.example.froddom.engine.ApexPose
import com.example.froddom.engine.ApexSanctum
import com.example.froddom.engine.AttackKind
import com.example.froddom.engine.Bestiary
import com.example.froddom.engine.BestiaryKind
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.GameEvent
import com.example.froddom.engine.HazardKind
import com.example.froddom.engine.Hit
import com.example.froddom.engine.MapPressure
import com.example.froddom.engine.MonsterRank
import com.example.froddom.engine.RealmKin
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.VisionCast
import com.example.froddom.engine.VisionPrint
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import com.example.froddom.ui.ChartCamera
import com.example.froddom.ui.ChartLayout
import com.example.froddom.ui.CreatureArt
import com.example.froddom.ui.SpriteId
import com.example.froddom.ui.SpriteManifest
import com.example.froddom.ui.styleOf
import androidx.compose.ui.geometry.Size
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 103: the Celestial Apex: its way in, its keys, its Sanctum, Aetherion's two phases, what he pays, and the trophy. */
class Session103Test {
  private val dt = 1f / 60f
  private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "CLAUDE.md").exists() && File(it, "gradle.properties").exists() }
  private val vanguard = listOf(EnemyType.SERAPH_HOUND, EnemyType.ZENITH_WEAVER, EnemyType.SUN_WARDEN, EnemyType.ECLIPSE_HERALD)

  private fun walker(): HeroState = hero(level = 50).riftsOpen().copy(act4 = Act4State(entered = true, aurelionSlain = true), heralds = Unlock.entries.toSet())
  private fun HeroState.felled(vararg g: VisionGuardian) = g.fold(this) { h, one -> h.copy(ledger = h.ledger.onRiftKill(one.name)) }
  private fun HeroState.stars(n: Int) = copy(chart = ChartState(StarChart.visions.take(n).map { it.id }.toSet(), n))
  private fun ready(keys: Int = 1) = walker().stars(68).copy(apex = ApexState(keys = keys, opened = true))
  private fun engine(h: HeroState, seed: Long = 11L) = GameEngine(h, seed = seed, championOdds = ChampionOdds.NONE, wandererChance = 0f).apply { placeHero(world.astrolabe + Vec2(0f, 1f)) }
  private fun GameEngine.tick(seconds: Float) = repeat((seconds / dt).toInt()) { update(dt, Vec2.ZERO, false) }
  private fun GameEngine.boss(): Enemy = enemies.single { it.vision && it.alive && it.type.isBoss }

  // ============================================================== 1. The way in

  @Test fun sixGuardiansOrFiftyStarsOpenTheWay() {
    assertEquals(6, Apex.GUARDIANS.size)
    val none = walker()
    assertFalse(Apex.unlocked(none))
    assertEquals("0/6 Guardians Defeated", Apex.progress(none))
    val four = none.felled(*Apex.GUARDIANS.take(4).toTypedArray()).felled(Apex.GUARDIANS[0])
    assertEquals("one felled twice is one", "4/6 Guardians Defeated", Apex.progress(four))
    assertFalse(Apex.unlocked(four))
    assertFalse("the campaign's bosses don't count", Apex.unlocked(four.felled(VisionGuardian.KRAG, VisionGuardian.VANE)))
    assertTrue(Apex.unlocked(four.felled(*Apex.GUARDIANS.drop(4).toTypedArray())))
    assertFalse(Apex.unlocked(none.stars(49)))
    assertTrue(Apex.unlocked(none.stars(50)))
    assertFalse("never before the Astrolabe wakes", Apex.unlocked(hero(level = 50).stars(50)))
  }

  @Test fun openingIsToldOnceAndBringsAKey() {
    val g = GameEngine(walker().stars(50), World(1), seed = 3)
    g.tick(GameEngine.HERALD_DELAY - 2f)
    assertEquals(0, g.hero.apex.keys)
    g.tick(5f)
    assertEquals(ApexState(keys = 1, opened = true), g.hero.apex)
    g.tick(20f)
    assertEquals("once", 1, g.hero.apex.keys)
    assertEquals(1, g.events.filterIsInstance<GameEvent.Banner>().count { it.title == "The Celestial Apex is open!" })
    val shut = GameEngine(walker().stars(49), World(1), seed = 3).apply { tick(12f) }
    assertEquals(ApexState(), shut.hero.apex)
  }

  @Test fun aVisitTakesAKeyAndTheOfferingsAndSaysWhatIsLacking() {
    val shut = engine(walker().stars(10))
    assertTrue("6 realm Guardians or light 50 stars" in shut.apexBlocker()!!)
    val keyless = engine(ready(keys = 0))
    assertEquals("Needs an Apex Star-Key.", keyless.apexBlocker())
    assertFalse(keyless.openApex())
    assertNull(keyless.visionRun)
    val o = StarOffering.BRAMBLE_WAX
    assertTrue(o.displayName in engine(ready()).apexBlocker(setOf(o))!!)
    val g = engine(ready(keys = 2).addOffering(o, 2))
    assertTrue(g.openApex(setOf(o)))
    assertEquals(1, g.hero.apex.keys)
    assertEquals(1, g.hero.offerings(o))
    assertEquals(Zone.STAR_VISION, g.zone)
    assertEquals(16, g.visionRun!!.plan.tier)
    // Left again: the key is spent, and nothing is won.
    assertTrue(g.leaveVision())
    assertEquals(ApexState(keys = 1, opened = true), g.hero.apex)
  }

  // ============================================================== 2. Keys

  @Test fun keysComeFromTheTopTwoTiersGuardiansByMapJuice() {
    fun plan(tier: Int, offerings: Set<StarOffering> = emptySet()) = StarChart.plan(StarLenses.of(StarChart.ofTier(tier).first(), emptyList(), 1), 50, offerings)!!
    for (t in 1..13) assertEquals(0f, Apex.keyChance(plan(t)), 0f)
    for (t in 14..15) assertEquals(0.25f, Apex.keyChance(plan(t)), 1e-6f)
    val juicy = plan(15, setOf(StarOffering.SUNSTONE_PRISM))
    assertTrue(juicy.mapJuice > 0)
    assertEquals(0.25f * (1f + juicy.mapJuice / 100f), Apex.keyChance(juicy), 1e-5f)
    assertEquals("not from Aetherion", 0f, Apex.keyChance(Apex.plan(50)), 0f)
    assertEquals(0.15f, Apex.AURELION_KEY_CHANCE, 0f)
    // And in play: about a quarter of them, and none below.
    fun drops(tier: Int) = (0 until 60).count { seed ->
      val g = engine(ready(), seed.toLong())
      val v = StarChart.ofTier(tier).first()
      assertTrue(g.openVision(v, g.giveLens(v).id))
      g.damageEnemy(g.boss(), Hit(1e12f, false), lifeOnHit = false)
      g.drops.any { it.apexKey }
    }
    assertTrue(drops(15).toString(), drops(15) in 7..24)
    assertEquals(0, drops(13))
  }

  @Test fun threeTopLensesMakeAKeyAndOneOffTheGroundIsCounted() {
    val g = engine(ready(keys = 0))
    val top = StarChart.ofTier(15).first()
    repeat(2) { g.giveLens(top) }
    g.giveLens(StarChart.ofTier(14).first())
    assertFalse("two are too few", g.synthesizeApexKey())
    val worked = g.giveLens(top, listOf(com.example.froddom.domain.RiftModifier.MONSTER_LIFE))
    g.giveLens(top)
    assertTrue(g.synthesizeApexKey())
    assertEquals(1, g.hero.apex.keys)
    assertEquals("the plain ones go first", setOf(worked.id), g.hero.bag.filter { it.lens?.vision?.tier == 15 }.map { it.id }.toSet())
    assertEquals(1, g.hero.bag.count { it.lens?.vision?.tier == 14 })
    assertNull(MapSynthesis.combineKey(g.hero))
    assertEquals("no star is above Tier 15", 1 until 15, MapSynthesis.LENS_TIERS)
  }

  // ============================================================== 3. The Sanctum

  @Test fun theSanctumIsOneFixedPlaceApartFromTheChart() {
    val v = Apex.vision
    assertEquals(68, StarChart.visions.size)
    assertNull("no star", StarChart.vision(Apex.ID))
    assertNull("and no lens in any save shows it", StarLens.decode("${Apex.ID}:"))
    // The same on every platform: whole numbers only. `tools/test_apex.mjs` holds both web editions to this print.
    assertEquals(PRINT, VisionPrint.of(v, World(3)))
    assertEquals(PRINT, VisionPrint.of(v, World(99)))
    val m = VisionCast.ground(v)
    assertEquals(4, m.camps.size)
    assertTrue("they lie on the way to the dais", m.camps.all { it.y < m.entrance.y && it.y > m.arena.y })
    assertNotNull("open sky round it", styleOf(VisionBiome.CELESTIAL_APEX).deep)
    // Written out as the editor writes them, the game's own reader finds nothing wrong with it: every pack, and the dais, can be walked to.
    val b = ApexSanctum.blueprint
    fun spot(s: VisionBlueprint.Spot) = "\"x\": ${s.x}, \"y\": ${s.y}"
    val file = """{"format": "${VisionBlueprint.FORMAT}", "version": 1, "id": "moss_vault", "tileset": "${b.biome}", "tiles": [${b.tiles.joinToString { "\"$it\"" }}], "spawn": {${spot(b.spawn)}},
      "guardian": {"type": "${b.guardian}", ${spot(b.arena)}, "radius": ${b.arenaRadius}},
      "packs": [${b.packs.joinToString { p -> "{${spot(p.at)}, \"rank\": \"${p.rank}\", \"size\": ${p.size}, \"creatures\": [${p.creatures.joinToString { "\"$it\"" }}]}" }}],
      "props": [${b.props.joinToString { "{\"kind\": \"${it.kind}\", ${spot(it.at)}, \"radius\": ${it.radius}, \"variant\": ${it.variant}}" }}]}"""
    val read = VisionBlueprint.parse(file)
    assertEquals(emptyList<String>(), read.errors)
    assertEquals("a hand-laid map may have him and them", VisionGuardian.AETHERION, read.blueprint!!.guardian)
    assertEquals(vanguard.toSet(), read.blueprint!!.packs.flatMap { it.creatures }.toSet())
  }

  @Test fun fourPacksOfTheVanguardStandBeforeHim() {
    val g = engine(ready())
    assertTrue(g.openApex())
    val foes = g.enemies.filter { it.vision && it.alive && !it.type.isBoss }
    assertEquals(21, foes.size)
    assertEquals(vanguard.toSet(), foes.map { it.type }.toSet())
    assertEquals(vanguard, VisionCast.creatures(VisionBiome.CELESTIAL_APEX))
    assertTrue(foes.any { it.rank == MonsterRank.RARE } && foes.any { it.rank == MonsterRank.MAGIC })
    val b = g.boss()
    assertEquals(EnemyType.AETHERION, b.type)
    assertTrue(b.pos.dist(g.visionRun!!.map.arena) < 1f)
    for (t in vanguard) assertTrue("$t has a kin's habits", RealmKin.of(t) != t)
    // Above Tier 15's Guardians; Tiers 1 to 15 are as they were.
    fun plan(t: Int) = StarChart.plan(StarLenses.of(StarChart.ofTier(t).first(), emptyList(), 1), 50)!!
    assertEquals(3.4f * 1.22f, MapPressure.guardian(plan(15)).toughness, 1e-3f)
    assertEquals(1.4f * 1.22f, MapPressure.guardian(plan(15)).slams, 1e-3f)
    val apex = MapPressure.guardian(Apex.plan(50))
    assertTrue(apex.toughness > MapPressure.guardian(plan(15)).toughness && apex.slams > MapPressure.guardian(plan(15)).slams)
    assertEquals(MapPressure.of(plan(15)).might, MapPressure.of(Apex.plan(50)).might, 0f)
  }

  // ============================================================== 4. Aetherion

  /** Aetherion awake on his dais, everyone else gone, a hero with [life] before him. */
  private fun duel(): Pair<GameEngine, Enemy> {
    val g = engine(ready().unkillable())
    assertTrue(g.openApex())
    val e = g.boss()
    g.enemies.filter { it.vision && it !== e && it.alive }.forEach { g.damageEnemy(it, Hit(1e12f, false), lifeOnHit = false) }
    g.placeHero(e.pos + Vec2(4f, 0f))
    e.state = AiState.CHASE
    e.attackTimer = 0f
    return g to e
  }

  private class Seen(val attacks: List<AttackKind>, val told: Map<AttackKind, Float>, val poses: Set<ApexPose>, val laid: Set<HazardKind>)
  private fun watch(g: GameEngine, e: Enemy, seconds: Float): Seen {
    val attacks = mutableListOf<AttackKind>()
    val told = mutableMapOf<AttackKind, Float>()
    val poses = mutableSetOf<ApexPose>()
    val laid = mutableSetOf<HazardKind>()
    var was: AttackKind? = null
    repeat((seconds / dt).toInt()) {
      if (g.pos.dist(e.pos) > 9f) g.placeHero(e.pos + Vec2(4f, 0f))
      g.update(dt, Vec2.ZERO, false)
      val now = e.pendingAttack.takeIf { e.state == AiState.WINDUP && it in ApexFight.ATTACKS }
      if (now != null && now != was) { attacks += now; told.getOrPut(now) { e.windupTotal() } }
      was = now
      poses += e.poses.now as ApexPose
      g.hazards.forEach { laid += it.kind }
    }
    return Seen(attacks, told, poses, laid)
  }

  @Test fun heFightsWholeUntilHalfHealthAndEclipsedAfter() {
    val (g, e) = duel()
    val whole = watch(g, e, 22f)
    assertEquals(setOf(AttackKind.PRISM_BEAM, AttackKind.CROWN_SLAM), whole.attacks.toSet())
    assertTrue("by turns: ${whole.attacks}", whole.attacks.zipWithNext().all { (a, b) -> a != b })
    assertEquals(setOf(ApexPose.IDLE, ApexPose.BEAM, ApexPose.SLAM), whole.poses)
    assertTrue(HazardKind.PRISM_BEAM in whole.laid && HazardKind.CROWN_PILLAR in whole.laid && HazardKind.ECLIPSE_RING !in whole.laid)
    assertTrue(e.phaseSeen < 2)
    e.hp = e.maxHp * 0.499f
    val late = watch(g, e, 26f)
    assertEquals(2, e.phaseSeen)
    assertEquals(ApexFight.ATTACKS, late.attacks.toSet())
    assertTrue(HazardKind.ECLIPSE_RING in late.laid)
    assertEquals("the fractured pose, whatever he does", ApexPose.ECLIPSED, e.poses.now)
    for (k in listOf(AttackKind.PRISM_BEAM, AttackKind.CROWN_SLAM)) assertEquals("15% faster", whole.told.getValue(k) / 1.15f, late.told.getValue(k), 1e-3f)
    assertEquals(ApexFight.breather(false) / 1.15f, ApexFight.breather(true), 1e-5f)
    assertEquals(ApexFight.sweep(false) / 1.15f, ApexFight.sweep(true), 1e-5f)
    g.damageEnemy(e, Hit(1e12f, false), lifeOnHit = false)
    assertTrue("nothing of his goes on after him", g.hazards.none { it.kind in ApexFight.HAZARDS })
    for (t in whole.told + late.told) assertTrue("$t is told in time", t.value >= 0.8f)
  }

  @Test fun everyAttackLeavesAPlaceToStand() {
    // The Nova: his feet, and beyond its reach; anywhere between it passes over.
    fun struck(d: Float) = (0 until 100).any { i -> ApexFight.novaStrikes(d, i * 0.011f, (i + 1) * 0.011f, 0.35f) }
    assertFalse(struck(1.2f)); assertFalse(struck(2f)); assertFalse(struck(9.2f))
    for (d in listOf(3f, 4.5f, 6f, 8f)) assertTrue("$d", struck(d))
    assertFalse("not before it gets there", ApexFight.novaStrikes(7f, 0f, 0.2f, 0.35f))
    // The Beam: starts well clear of the hero, comes round to them, and can be outrun close in.
    val at = Vec2(0f, 0f)
    val hero = Vec2(4f, 0f)
    assertFalse(ApexFight.beamStrikes(at, ApexFight.BEAM_LEAD, -1f, 0f, 0.3f, 3f, hero, 0.35f))
    assertTrue(ApexFight.beamStrikes(at, ApexFight.BEAM_LEAD, -1f, 1.1f, 1.4f, 3f, hero, 0.35f))
    assertTrue("outrun at 3 tiles even in the eclipse", ApexFight.BEAM_ARC / ApexFight.sweep(true) * 3f < 4.4f)
    // The Crown: between any two pillars of a ring there is room for a hero.
    val crown = ApexFight.crown(at, Vec2(20f, 0f), 0.3f, late = false).dropLast(1)
    for (ring in crown.groupBy { it.fuse }.values) {
      assertTrue(ring.size >= 4)
      val gap = ring.zipWithNext { a, b -> a.at.dist(b.at) }.min() - 2 * ApexFight.PILLAR_RADIUS
      assertTrue("$gap", gap > 0.7f)
    }
    assertEquals("ring after ring", 3, crown.map { it.fuse }.toSet().size)
  }

  // ============================================================== 5. What he pays

  private fun slay(h: HeroState, seed: Long): GameEngine = engine(h, seed).apply {
    assertTrue(openApex())
    damageEnemy(boss(), Hit(1e12f, false), lifeOnHit = false)
  }

  @Test fun theFirstWinIsATrophyForGoodAndASureUniqueAndStarfall() {
    for (seed in 1L..8L) {
      val g = slay(ready(), seed)
      assertEquals(ApexState(keys = 0, wins = 1, opened = true), g.hero.apex)
      assertTrue(g.hero.apex.conqueror)
      assertTrue("a Unique", g.drops.any { it.item?.rarity == Rarity.RELIC })
      assertTrue("an Orb of Starfall", g.drops.any { it.orb == CraftOrb.STARFALL })
      assertEquals("no star is lit", 68, g.hero.chart.lit.size)
      assertTrue(Apex.ID !in g.hero.chart.lit)
      assertTrue(g.events.any { it is GameEvent.Banner && it.title == "Apex Conqueror!" })
      assertTrue(g.leaveVision())
    }
  }

  @Test fun everyWinPaysTopLensesAndTheRestPaysWell() {
    val again = ready().copy(apex = ApexState(keys = 1, wins = 1, opened = true))
    var offerings = 0
    var starfall = 0
    for (seed in 1L..80L) {
      val g = slay(again, seed)
      assertEquals(2, g.hero.apex.wins)
      assertTrue(g.drops.count { it.item?.lens?.vision?.tier == 15 } >= Apex.LENSES)
      if (g.drops.any { it.offering != null }) offerings++
      if (g.drops.any { it.orb == CraftOrb.STARFALL }) starfall++
    }
    assertTrue("$offerings of 80", offerings >= 36)
    assertTrue("$starfall of 80", starfall in 22..60)
    assertEquals(3f, Apex.UNIQUE_SCALE, 0f)
  }

  @Test fun theTrophyAndTheKeysAreSavedAndAnOlderSaveHasNeither() {
    val h = ready().copy(apex = ApexState(keys = 3, wins = 2, opened = true))
    val text = SaveCodec.encode(h)
    assertTrue("apex=3;2;true" in text)
    assertEquals(h.apex, SaveCodec.decode(text)!!.apex)
    assertTrue(SaveCodec.decode(text)!!.apex.conqueror)
    assertFalse("nothing to say, nothing said", "apex=" in SaveCodec.encode(walker()))
    val old = SaveCodec.decode(text.lines().filterNot { it.startsWith("apex=") }.joinToString("\n"))!!
    assertEquals(ApexState(), old.apex)
    assertTrue("and a hero who has earned it is told on their next visit", Apex.due(old))
    for (bad in listOf("", "x;y;z", "-4;-1;true", ";;", "1")) assertNotNull(ApexState.decode(bad))
    assertEquals(ApexState(opened = true), ApexState.decode("-4;-1;true"))
  }

  // ============================================================== 6. Pictures, pages and the editor

  @Test fun theEightSpritesAreSlicedMappedAndSmall() {
    val slicer = File(root, "tools/slice_sprites.py").readText()
    for (s in listOf("aetherion_apex_boss_sheet", "celestial_apex_enemies_sheet")) assertTrue(s, File(root, "raw_sprites/$s.png").exists() && "\"$s\"" in slicer)
    val poses = ApexPose.entries.map(SpriteId::boss)
    val beasts = vanguard.map { CreatureArt.of(it).sprite }
    assertEquals("eight pictures, each used once", 8, (poses + beasts).toSet().size)
    for (id in poses + beasts) {
      val f = SpriteManifest.frames.getValue(id.base)
      assertTrue(id.base, File(root, "shared/src/commonMain/composeResources/drawable/${id.base}.webp").length() in 1_000..60_000)
      assertTrue("${id.base} ${f.width} x ${f.height}", maxOf(f.width, f.height) <= if (id in poses) 256 else 160)
    }
    assertEquals(SpriteId.AETHERION, CreatureArt.of(EnemyType.AETHERION).sprite)
    for (art in listOf("apex_key", "apex_trophy")) assertTrue(File(root, "shared/src/commonMain/composeResources/drawable/$art.webp").exists())
    for (t in vanguard + EnemyType.AETHERION) assertNotNull("$t has a page", Bestiary.of(t))
    assertEquals(BestiaryKind.PINNACLE, Bestiary.of(EnemyType.AETHERION)!!.kind)
  }

  @Test fun theMapEditorCanPlaceAndShowThemAll() {
    val catalog = File(root, "tools/visions_catalog.json").readText()
    for (t in vanguard) assertTrue("$t", t in VisionCast.PLACEABLE && "\"${t.name}\"" in catalog)
    assertTrue("\"AETHERION\"" in catalog && "\"CELESTIAL_APEX\"" in catalog)
    for (p in ApexPose.entries) assertTrue("$p", "\"${SpriteId.boss(p).base}\"" in catalog)
    assertEquals(EnemyType.AETHERION, VisionCast.guardian(VisionGuardian.AETHERION))
    assertEquals(VisionRealm.STARFALL_SANCTUM, VisionBiome.CELESTIAL_APEX.realm)
  }

  @Test fun theNodeStandsClearOfEveryStar() {
    for ((size, density) in listOf(Size(860f, 560f) to 1f, Size(680f, 700f) to 2f, Size(400f, 260f) to 1f)) for (zoom in listOf(1f, 2f, 3.5f, 5f)) {
      val m = ChartLayout(size, density, ChartCamera(zoom, ChartLayout.APEX_X, ChartLayout.APEX_Y))
      val near = StarChart.visions.minOf { (m.at(it) - m.apex()).getDistance() }
      assertTrue("$size at $zoom: $near against ${m.apexRadius()}", near > m.apexRadius() + m.radius() * 0.8f)
      assertTrue(m.hitsApex(m.apex()))
      for (v in StarChart.visions) if (!m.hitsApex(m.at(v))) assertEquals(v.id, m.hit(m.at(v))?.id)
    }
  }

  companion object { const val PRINT = "7aa10be5-758f35bd-6d2e6109-8cf43cce-4315742f" }
}
