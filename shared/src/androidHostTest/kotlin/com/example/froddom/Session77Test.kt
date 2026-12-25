package com.example.froddom

import com.example.froddom.catalog.VisionCatalog
import com.example.froddom.domain.Act2State
import com.example.froddom.domain.Act3State
import com.example.froddom.domain.Act4State
import com.example.froddom.domain.ChartState
import com.example.froddom.domain.Json
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.StarChart
import com.example.froddom.domain.Vision
import com.example.froddom.domain.VisionBiome
import com.example.froddom.domain.VisionBlueprint
import com.example.froddom.domain.VisionBlueprints
import com.example.froddom.domain.VisionGuardian
import com.example.froddom.engine.Bevel
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.HazardKind
import com.example.froddom.engine.MonsterRank
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.ObstacleKind
import com.example.froddom.engine.OrganicGen
import com.example.froddom.engine.TrapKind
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.VisionCast
import com.example.froddom.engine.VisionExtras
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import java.io.File
import java.util.Base64
import java.util.zip.GZIPInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 77: Visions laid by hand (blueprints), and the catalog the Vision editor works from. */
class Session77Test {
  private val dt = 1f / 60f
  private val root = generateSequence(File(".").absoluteFile) { it.parentFile }.first { File(it, "raw_sprites").exists() }
  private val vault = StarChart.grown.first { it.id == "moss_vault" }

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
  private fun local(x: Float, y: Float) = Vec2(World.VISION_X + x, y)

  /** A hall 40 × 20 with a bend of rock in it, in another tileset and under another Guardian than the Moss-Vault's own. */
  private fun hall(
    edit: (Array<CharArray>) -> Unit = {}, id: String = "moss_vault", extra: String = "", boss: String = """{"type": "KRAG", "x": 33.5, "y": 10.5, "radius": 6}""",
    packs: String = """[{"x": 12.5, "y": 5.5, "rank": "RARE", "creatures": ["ASTRAL_GOLEM"], "size": 4}, {"x": 20.5, "y": 15.5, "rank": "NORMAL", "size": 2}]""",
  ): String {
    val t = Array(20) { y -> CharArray(40) { x -> if (x in 1..38 && y in 1..18) '.' else '#' } }
    t[1][1] = 'q'
    for (y in 1..12) t[y][25] = '#'
    edit(t)
    return """{"format": "froddom-vision-blueprint", "version": 1, "id": "$id", "tileset": "STARFALL_SANCTUM", "tiles": [${t.joinToString { "\"${String(it)}\"" }}],
      "spawn": {"x": 3.5, "y": 10.5}, "guardian": $boss, "packs": $packs $extra}"""
  }
  private fun read(text: String) = VisionBlueprints.read("moss_vault", text)
  private fun sound(text: String): VisionBlueprint = read(text).let { r -> r.blueprint ?: error(r.errors.joinToString()) }

  // ============================================================== 1. A blueprint in the game

  @Test fun aBlueprintStandsInForWhatWouldGrow() {
    val laid = vault.laid(
      sound(
        hall(
          extra = """, "props": [{"kind": "STAR_CRYSTAL", "x": 8.5, "y": 14.5, "radius": 0.5, "variant": 1}], "shrines": [{"kind": "SMITING", "x": 6.5, "y": 6.5}],
            "chests": [{"x": 36.5, "y": 3.5}], "trails": [[[3.5, 10.5], [20, 15]]], "scatter": [["MOSS", 5.5, 5.5, 1, 1.2]],
            "hazards": [{"kind": "SLAG_POOL", "x": 15.5, "y": 10.5}, {"kind": "SPIKE_PLATE", "x": 18, "y": 6}, {"kind": "CLEAVER", "x": 30, "y": 16, "angle": 1.5708}, {"kind": "ASTRAL_WELL", "x": 9, "y": 11}]""",
        ),
      ),
    )
    assertEquals(VisionBiome.STARFALL_SANCTUM to VisionGuardian.KRAG, laid.biome to laid.guardian)
    assertEquals("still the same star", vault.name to vault.tier, laid.name to laid.tier)
    val g = enter(laid)
    val w = g.world
    val run = g.visionRun!!
    assertEquals(Zone.STAR_VISION, g.zone)
    assertTrue("at the blueprint's spawn", g.pos.dist(local(3.5f, 10.5f)) < 1f)
    for (y in 0 until OrganicGen.H) for (x in 0 until OrganicGen.W) {
      val floor = x in 1..38 && y in 1..18 && !(x == 25 && y <= 12)
      assertEquals("$x,$y", floor, run.map.isFloor(World.VISION_X.toInt() + x, y))
    }
    assertEquals(Bevel.NW, run.map.bevel(World.VISION_X.toInt() + 1, 1))
    assertTrue("the hero can walk from the spawn to the Guardian", w.walkable(g.pos, run.map.arena))
    assertEquals(local(33.5f, 10.5f), run.map.arena)
    assertEquals("Krag waits at the far end", local(33.5f, 10.5f), g.enemies.single { it.vision && it.alive && it.type == EnemyType.KRAG }.home)
    val camp = g.enemies.filter { it.vision && it.alive && it.type != EnemyType.KRAG }
    val golems = camp.filter { it.home.dist(local(12.5f, 5.5f)) < 5f }
    assertEquals(4, golems.size)
    assertTrue(golems.all { it.type == EnemyType.ASTRAL_GOLEM } && golems.count { it.rank == MonsterRank.RARE } == 1)
    val others = camp - golems.toSet()
    assertEquals(2, others.size)
    assertTrue("the tileset's own where the pack names none", others.all { it.type in VisionCast.creatures(VisionBiome.STARFALL_SANCTUM) && it.rank == MonsterRank.NORMAL })
    assertTrue(w.obstacles.any { it.kind == ObstacleKind.STAR_CRYSTAL && it.pos == local(8.5f, 14.5f) })
    assertEquals(setOf(TrapKind.SPIKES, TrapKind.CLEAVER), w.traps.filter { it.box.left >= World.VISION_X }.map { it.kind }.toSet())
    assertEquals(1, w.visionExtras.slag.size)
    g.tick(0.5f)
    assertTrue("the well gathers", g.hazards.any { it.kind == HazardKind.ASTRAL_WELL })
    // The pool burns whoever stands in it.
    g.placeHero(local(15.5f, 10.5f))
    val before = g.hp
    g.tick(0.7f)
    assertTrue(g.hp < before)
  }

  @Test fun itsShrinesAndChestsWorkOnceAndGoWithIt() {
    val g = enter(vault.laid(sound(hall(packs = "[]", extra = """, "shrines": [{"kind": "HASTE", "x": 6.5, "y": 6.5}], "chests": [{"x": 8.5, "y": 3.5}]"""))))
    val chest = g.world.npcs.single { it.kind == NpcKind.TREASURE_CHEST && it.id >= VisionExtras.IDS }
    val shrine = g.world.npcs.single { it.kind == NpcKind.SHRINE && it.id >= VisionExtras.IDS }
    g.placeHero(chest.pos + Vec2(0f, 0.8f)); g.drops.clear()
    g.interact()
    assertTrue(chest.id in g.openedChests && g.drops.isNotEmpty())
    val n = g.drops.size
    g.interact()
    assertEquals("once only", n, g.drops.size)
    g.placeHero(shrine.pos + Vec2(0f, 0.8f)); g.interact()
    assertTrue(shrine.id in g.usedShrines)
    g.placeHero(g.world.astrolabe + Vec2(0f, 1f)) // out: the Vision folds up behind the hero
    g.rest() // and every region is laid again
    g.tick(0.2f)
    if (g.visionRun == null) assertTrue(g.openedChests.none { it >= VisionExtras.IDS } && g.world.visionExtras.npcs.isEmpty())
    // The next one, grown as ever, has none of it.
    g.placeHero(g.world.astrolabe + Vec2(0f, 1f))
    val quarry = StarChart.grown.first { it.id == "old_quarry" }
    assertTrue(g.openVision(quarry, g.giveLens(quarry).id))
    assertTrue(g.world.visionExtras === VisionExtras.NONE && g.world.traps.none { it.box.left >= World.VISION_X })
    assertTrue(g.openedChests.none { it >= VisionExtras.IDS })
  }

  @Test fun aSpikePlateAlwaysLeavesAWayThrough() {
    val plates = (0 until 4).joinToString { i -> """{"kind": "SPIKE_PLATE", "x": ${9 + 2 * i}, "y": 9}""" }
    val g = enter(vault.laid(sound(hall(extra = """, "hazards": [$plates]"""))))
    val traps = g.world.traps.filter { it.box.left >= World.VISION_X }
    assertEquals(4, traps.size)
    assertEquals("neighbours in turn", listOf(0, 1, 0, 1), traps.sortedBy { it.box.left }.map { it.bank })
  }

  // ============================================================== 2. What may not be laid

  private fun fault(text: String): String = read(text).let { assertNull(it.blueprint); assertTrue(it.errors.isNotEmpty()); it.errors.joinToString(" ") }

  @Test fun aBrokenBlueprintIsRefusedAndSaysWhy() {
    assertTrue("can't be reached" in fault(hall({ t -> for (y in 0..19) t[y][25] = '#' })))
    assertTrue("The guardian is in rock" in fault(hall(boss = """{"type": "KRAG", "x": 25.5, "y": 3.5}""")))
    assertTrue("Unknown guardian" in fault(hall(boss = """{"type": "VESPERA", "x": 33.5, "y": 10.5}""")))
    assertTrue("Pack 1 is in rock" in fault(hall(packs = """[{"x": 60, "y": 5}]""")))
    assertTrue("unknown kind DRAGON" in fault(hall(packs = """[{"x": 12.5, "y": 5.5, "creatures": ["DRAGON"]}]""")))
    assertTrue("the most is 20" in fault(hall(packs = (0..20).joinToString(prefix = "[", postfix = "]") { """{"x": 12.5, "y": 5.5}""" })))
    assertTrue("Unknown tiles: ?" in fault(hall({ it[4][4] = '?' })))
    assertTrue("not of moss_vault" in fault(hall(id = "old_quarry")))
    // A row of props with no gap for a body shuts the way as well as rock does.
    val fence = (0..18).joinToString { """{"kind": "PILLAR", "x": 28.5, "y": ${it + 0.5}, "radius": 0.55}""" }
    assertTrue("The guardian can't be reached" in fault(hall(extra = """, "props": [$fence]""")))
    for (junk in listOf("", "{", "[]", "null", hall().dropLast(1), "$1".repeat(9), "[".repeat(9000))) assertNull(read(junk).blueprint)
  }

  @Test fun theRimIsAlwaysRockAndALooseBevelIsFloor() {
    val b = sound(hall({ t -> for (x in 0 until 40) t[0][x] = '.'; t[9][9] = 'e' }))
    assertFalse(b.isFloor(5, 0))
    assertTrue(b.isFloor(9, 9))
    assertNull(b.rockCorner(9, 9))
  }

  @Test fun jsonIsReadAsWritten() {
    assertEquals(mapOf("a" to listOf(1.0, -2.5, true, null, "x\n\u00e9\"")), Json.parse(""" {"a": [1, -2.5, true, null, "x\n\u00e9\""]} """))
    for (bad in listOf("{\"a\" 1}", "[1,]", "{\"a\":1,}", "\"open", "1 2", "tru", "\"\\q\"")) assertNull(bad, Json.parse(bad))
  }

  // ============================================================== 3. The files and the catalog

  @Test fun everyBlueprintInTheFolderIsSoundAndInUse() {
    val files = File(root, "shared/src/commonMain/resources/vision_blueprints").listFiles { f -> f.extension == "json" }.orEmpty()
    for (f in files) {
      val star = StarChart.vision(f.nameWithoutExtension)
      assertNotNull("${f.name}: there is no such Vision", star)
      val r = VisionBlueprints.read(f.nameWithoutExtension, f.readText())
      assertTrue("${f.name}: ${r.errors.joinToString(" ")}", r.blueprint != null)
      assertNotNull("${f.name} is built in", star!!.blueprint)
      val g = enter(star)
      assertTrue(f.name, g.world.walkable(g.pos, g.visionRun!!.map.arena))
    }
    assertEquals("and only those", files.map { it.nameWithoutExtension }.toSet(), StarChart.visions.filter { it.blueprint != null }.map { it.id }.toSet())
  }

  private val fresh by lazy { VisionCatalog.json() }

  @Test fun theCatalogIsUpToDate() {
    val json = File(root, "tools/visions_catalog.json").readText()
    assertTrue("run ./gradlew exportVisions", fresh == json)
    val packed = File(root, "tools/visions_catalog.js").readText().substringAfter('"').substringBefore('"')
    assertTrue("run ./gradlew exportVisions", GZIPInputStream(Base64.getDecoder().decode(packed).inputStream()).readBytes().decodeToString() == json)
  }

  /** Each of the 68 is itself a sound blueprint, and laid as one it is the very ground that grows. */
  @Test fun everyVisionInTheCatalogLaysTheGroundItCameFrom() {
    val entries = Regex("(?s)\n    \\{\n.*?\n    \\}(?=,?\n)").findAll(fresh.substringAfter("\"visions\": [")).map { it.value }.toList()
    assertEquals(68, entries.size)
    for ((v, text) in StarChart.grown.zip(entries)) {
      val r = VisionBlueprints.read(v.id, text)
      assertTrue("${v.id}: ${r.errors.joinToString(" ")}", r.blueprint != null)
      val laid = v.laid(r.blueprint)
      val a = VisionCast.ground(v)
      val b = VisionCast.ground(laid)
      for (y in 0 until a.h) for (x in a.originX until a.originX + a.w) {
        assertEquals("${v.id} $x,$y", a.isFloor(x, y), b.isFloor(x, y))
        assertEquals("${v.id} $x,$y", a.bevel(x, y), b.bevel(x, y))
      }
      assertTrue(a.entrance.dist(b.entrance) < 0.02f && a.arena.dist(b.arena) < 0.02f)
      assertEquals(a.camps.size, b.camps.size)
      assertEquals(a.scatter.size, b.scatter.size)
      assertEquals(VisionCast.props(v, a).map { it.kind to it.variant }, VisionCast.props(laid, b).map { it.kind to it.variant })
    }
  }
}
