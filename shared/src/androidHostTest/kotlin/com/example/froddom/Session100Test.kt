package com.example.froddom

import com.example.froddom.domain.ChartState
import com.example.froddom.domain.StarChart
import com.example.froddom.domain.Vision
import com.example.froddom.domain.VisionBlueprints
import com.example.froddom.domain.VisionGuardian
import com.example.froddom.domain.VisionShape
import com.example.froddom.engine.AiState
import com.example.froddom.engine.AttackKind
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.HazardKind
import com.example.froddom.engine.MapPressure
import com.example.froddom.engine.OrganicGen
import com.example.froddom.engine.ProjectileKind
import com.example.froddom.engine.SureMath
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.VisionCast
import com.example.froddom.engine.VisionPrint
import com.example.froddom.engine.World
import java.io.File
import kotlin.math.PI
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 100: a Vision is the same place on every platform, and the Guardians of Tiers 11–15 stand a little above their packs. */
class Session100Test {
  private val dt = 1f / 60f
  private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "CLAUDE.md").exists() && File(it, "gradle.properties").exists() }
  private val catalog by lazy { File(root, "tools/visions_catalog.json").readText() }
  private val kept by lazy { Regex("\"(\\w+)\": \"([0-9a-f]{8}(?:-[0-9a-f]{8}){4})\"").findAll(catalog).associate { it.groupValues[1] to it.groupValues[2] } }

  private fun enter(v: Vision, seed: Long = 11L): GameEngine = GameEngine(
    hero(level = 50).copy(chart = ChartState(StarChart.visions.map { it.id }.toSet(), 68)).riftsOpen(), seed = seed, championOdds = ChampionOdds.NONE, wandererChance = 0f,
  ).apply {
    lightAllStars()
    placeHero(world.astrolabe + Vec2(0f, 1f))
    assertTrue(v.name, openVision(v, giveLens(v).id))
  }

  // ============================================================== 1. The same place everywhere

  @Test fun theSineIsASineAndTheGridIsExact() {
    for (i in -4000..4000) {
      val x = i * 0.013
      assertEquals(kotlin.math.sin(x), SureMath.sin(x), 1e-14)
      assertEquals(kotlin.math.cos(x), SureMath.cos(x), 1e-14)
    }
    assertEquals(1.0, SureMath.sin(PI / 2), 1e-15)
    for (v in listOf(0.0, 1234.567, 1999.9999, 7.015625)) {
      assertEquals("whole steps", 0.0, (SureMath.grid(v).toDouble() * SureMath.GRID).rem(1.0), 0.0)
      assertNotEquals("never between two tiles", 0.0, SureMath.offEdge(v).toDouble().rem(1.0), 1e-9)
      assertEquals(v, SureMath.offEdge(v).toDouble(), 0.5 / SureMath.GRID + 1e-9)
    }
  }

  /** The catalog holds the prints; `tools/test_vision_layouts.mjs` holds both web editions to the same ones. */
  @Test fun everyStarGrowsTheLayoutItsPrintSays() {
    assertEquals(68, StarChart.grown.size)
    assertEquals(StarChart.grown.map { it.id }.toSet(), kept.keys)
    val world = World(3)
    val fresh = StarChart.grown.associate { it.id to VisionPrint.of(it, world) }
    for ((id, print) in fresh) assertEquals("$id: if it was meant to change, run ./gradlew exportVisions", kept[id], print)
    assertEquals("no two alike", 68, fresh.values.map { it.substringBefore('-') }.toSet().size)
    // Every place is one a Float holds to the last bit.
    for (v in StarChart.grown) OrganicGen.vision(v.seed, v.shape, World.VISION_X.toInt()).let { m ->
      for (p in m.camps + m.nooks + m.entrance + m.arena + m.trails.flatten() + m.scatter.map { it.pos } + m.pads.map { it.at }) for (c in listOf(p.x, p.y)) assertEquals("${v.id} $p", 0f, (c * SureMath.GRID).rem(1f), 0f)
    }
  }

  /** What told the platforms apart: 32-bit sums that Kotlin/JS doesn't round, each platform's own sine, and a draw inside a comparator. */
  @Test fun theGeneratorUsesNothingAPlatformDoesItsOwnWay() {
    val text = File(root, "shared/src/commonMain/kotlin/com/example/froddom/engine/OrganicGen.kt").readText()
    val body = text.substringAfter("object OrganicGen {").lines().filterNot { "const val" in it }.joinToString("\n") { it.substringBefore("//") }
    assertFalse("the platform's sine", Regex("import kotlin\\.math\\.(sin|cos|tan|atan2|pow|exp|hypot)\\b").containsMatchIn(text))
    assertFalse("a Float", Regex("\\bFloat\\b|\\d f?\\.toFloat|(?<!\\w)\\d+(\\.\\d+)?f\\b|nextFloat").containsMatchIn(body))
    assertFalse("a hash's order", Regex("\\bHash(Set|Map)\\b|hashSetOf|hashMapOf").containsMatchIn(body.replace("LinkedHashMap", "")))
    assertFalse("a draw in a comparator", Regex("(sortedBy|sortBy|sortedWith|compareBy)[^\\n]*rnd").containsMatchIn(body))
  }

  @Test fun theSamePacksCampThereOnEveryVisit() {
    for (v in VisionShape.entries.map { s -> StarChart.grown.first { it.shape == s } }) {
      fun camped(seed: Long) = enter(v, seed).let { g ->
        val want = g.visionRun!!.map.camps.flatMapIndexed { i, c -> VisionPrint.pack(v, i).map { (t, off) -> t to g.world.campSpot(c + off, t.radius) } }
        g.enemies.filter { it.vision && it.alive && !it.riftGuardian }.also { all -> assertEquals("${v.id}: what the print says", want, all.map { it.type to it.home }) }
      }
      val a = camped(11L)
      val b = camped(12L)
      assertEquals(v.id, a.map { it.type to it.home }, b.map { it.type to it.home })
      assertNotEquals("${v.id}: but the champions are rolled anew", a.map { it.rank to it.mods }, b.map { it.rank to it.mods })
    }
  }

  @Test fun aVisionLaidFromTheEditorsCatalogIsTheOneThatGrows() {
    val entries = Regex("(?s)\n    \\{\n.*?\n    \\}(?=,?\n)").findAll(catalog.substringAfter("\"visions\": [")).map { it.value }.toList()
    val world = World(3)
    for ((v, text) in StarChart.grown.zip(entries)) {
      val laid = v.laid(VisionBlueprints.read(v.id, text).blueprint!!)
      // All but its ways: a blueprint has no wings.
      assertEquals(v.id, kept.getValue(v.id).split('-').filterIndexed { i, _ -> i != 1 }, VisionPrint.of(laid, world).split('-').filterIndexed { i, _ -> i != 1 })
      val m = VisionCast.ground(v)
      val w = VisionCast.ground(laid)
      assertEquals(v.id, listOf(m.entrance, m.arena) + m.pads.map { it.at }, listOf(w.entrance, w.arena) + w.pads.map { it.at })
      assertEquals(v.id, m.trails, w.trails)
    }
  }

  // ============================================================== 2. The Guardians of Tiers 11–15

  private val more = mapOf(11 to 1.12f, 12 to 1.15f, 13 to 1.18f, 14 to 1.20f, 15 to 1.22f)

  @Test fun aHighVisionsGuardianStandsAboveItsPacks() {
    for (tier in 1..15) {
      val g = enter(StarChart.ofTier(tier).first())
      val e = g.visionGuardian
      val packs = MapPressure.of(tier, vision = true)
      val x = more[tier] ?: 1f
      val level = StarChart.monsterLevel(tier)
      assertEquals("T$tier health", 5200f * CombatEngine.levelHpScale(level) * (1f + 0.08f * (tier - 1)) * packs.toughness * x, e.maxHp, 5f)
      assertEquals("T$tier at full health", e.maxHp, e.hp, 0.5f)
      assertEquals("T$tier slams", packs.slams * x, e.might, 1e-4f)
      assertEquals("T$tier blows sized by its damage", e.damage * x, e.feat, 0.01f)
      assertEquals("T$tier plain blows are as they were", 46f * CombatEngine.levelDamageScale(level) * packs.might, e.damage, 0.5f)
      if (tier < 11) assertEquals("T$tier is untouched", listOf(packs.toughness, packs.might, packs.slams, 1f), e.pressure.let { listOf(it.toughness, it.might, it.slams, it.feats) })
      for (c in g.enemies.filter { it.vision && it.alive && !it.riftGuardian }) assertEquals("T$tier: its packs are as they were", listOf(packs.toughness, packs.might, packs.slams, 1f), c.pressure.let { listOf(it.toughness, it.might, it.slams, it.feats) })
    }
  }

  @Test fun riftsAndTheCampaignKnowNothingOfIt() {
    val g = enter(StarChart.ofTier(15).first())
    for (e in g.enemies.filter { !it.rift && !it.vision }) assertEquals("${e.type}", e.damage, e.feat, 0f)
    val r = GameEngine(hero(level = 50).riftsOpen(), seed = 5L)
    r.placeHero(r.world.riftStone + Vec2(0f, 1f))
    assertTrue(r.insertCrest(r.giveCrest(15).id) && r.openRift())
    assertEquals(MapPressure.RIFT_PEAK.toughness, MapPressure.guardian(r.riftRun!!.plan).toughness, 0f)
    assertEquals(1f, MapPressure.guardian(r.riftRun!!.plan).feats, 0f)
  }

  /** [who] as the Guardian of a Tier 15 star, awake, with the hero before it. */
  private fun duel(who: VisionGuardian): Pair<GameEngine, Enemy> {
    val g = enter(StarChart.visions.first { it.guardian == who })
    val e = g.visionGuardian
    g.enemies.filter { it.vision && it !== e }.forEach { it.hp = 0f; it.state = AiState.DEAD }
    val v = StarChart.ofTier(15).first()
    e.pressure = MapPressure.guardian(StarChart.plan(g.giveLens(v), 50)!!)
    e.pos = g.visionRun!!.map.arena
    e.home = e.pos
    e.hp = e.maxHp
    g.placeHero(e.pos + Vec2(4f, 0f))
    e.state = AiState.CHASE
    e.attackTimer = 0f
    return g to e
  }

  @Test fun itsToldAttacksCarryItAndItsBroodDoesNot() {
    duel(VisionGuardian.BRAMBLEHEART).let { (g, e) ->
      var t = 0f
      while (t < 12f && g.projectiles.none { it.kind == ProjectileKind.BRIAR_THORN }) { g.hp = g.stats.maxHp.toFloat(); g.update(dt, Vec2.ZERO, false); t += dt }
      assertEquals("thorns", e.damage * 1.22f * 0.8f, g.projectiles.first { it.kind == ProjectileKind.BRIAR_THORN }.damage, 0.5f)
      while (t < 24f && g.hazards.none { it.kind == HazardKind.BRIAR_BURST }) { g.hp = g.stats.maxHp.toFloat(); g.update(dt, Vec2.ZERO, false); t += dt }
      assertEquals("rings", CombatEngine.bossSlamHit(AttackKind.BRIAR_RING, e.level) * MapPressure.VISION_PEAK.slams * 1.22f, g.hazards.first { it.kind == HazardKind.BRIAR_BURST }.damage, 0.5f)
    }
    duel(VisionGuardian.MYCELIA).let { (g, e) ->
      e.hp = e.maxHp * 0.45f
      var t = 0f
      while (t < 22f && g.liveSwarmers().isEmpty()) { g.hp = g.stats.maxHp.toFloat(); g.update(dt, Vec2.ZERO, false); t += dt }
      assertTrue(g.liveSwarmers().isNotEmpty())
      for (m in g.liveSwarmers()) assertSame("no more than the packs", e.pressure.pack, m.pressure)
      assertEquals(MapPressure.VISION_PEAK.toughness, e.pressure.pack.toughness, 0f)
    }
  }
}
