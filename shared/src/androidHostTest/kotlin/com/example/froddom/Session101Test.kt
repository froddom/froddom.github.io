package com.example.froddom

import androidx.compose.ui.geometry.Size
import com.example.froddom.domain.ChartState
import com.example.froddom.domain.GameSettings
import com.example.froddom.domain.StarChart
import com.example.froddom.domain.Vision
import com.example.froddom.domain.VisionBlueprint
import com.example.froddom.domain.VisionRealm
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.GameEvent
import com.example.froddom.engine.OrganicGen
import com.example.froddom.engine.OrganicMap
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.VisionCast
import com.example.froddom.engine.WaystonePad
import com.example.froddom.engine.World
import com.example.froddom.ui.Camera
import com.example.froddom.ui.GroundGrid
import com.example.froddom.ui.OrganicGround
import com.example.froddom.ui.OrganicSquares
import java.io.File
import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 101: one projection for the ground and all that stands on it, a camera that doesn't care how time is cut, Twin-Isles, and a game that plays on under a screen recorder's bar. */
class Session101Test {
  private val root = File("").absoluteFile.let { d -> generateSequence(d) { it.parentFile }.first { File(it, "settings.gradle.kts").exists() } }
  private val views = listOf(Size(1280f, 720f), Size(2340f, 1080f), Size(360f, 800f), Size(1080f, 2340f))

  // ============================================================== 1. The view

  @Test fun theGroundNeverSlidesUnderTheHeroHoweverTheCameraMoves() {
    val hero = Vec2(World.VISION_X + 61.37f, 52.81f)
    for (size in views) {
      val cam = Camera().apply { width = size.width; height = size.height; unit = Camera.unitFor(size.width, size.height) }
      val id = OrganicSquares.id(61 / OrganicGround.CHUNK, 52 / OrganicGround.CHUNK)
      val seen = mutableSetOf<Float>()
      var from: Pair<Float, Float>? = null
      var square: Any? = null
      repeat(400) { i ->
        cam.center = hero + Vec2(-2f + i * 0.0137f, 1.5f - i * 0.0071f) // never the same fraction of a pixel twice running
        val tile = OrganicSquares(World.VISION_X.toInt(), OrganicGen.W, OrganicGen.H, cam).at(id)
        val gap = cam.sx(hero.x) - tile.left to cam.sy(hero.y) - tile.top
        val was = from ?: gap.also { from = it }
        assertEquals("$size across at step $i", was.first, gap.first, 2e-3f)
        assertEquals("$size down at step $i", was.second, gap.second, 2e-3f)
        assertEquals("the square itself never changes its size", square ?: tile.size.also { square = it }, tile.size)
        seen += cam.sx(hero.x)
        // The campaign's squares lie by the very same corner.
        val g = GroundGrid(World(3).overworld.takeIf { i == 0 } ?: return@repeat, cam.unit, size.width, size.height, cam.center)
        assertEquals(cam.left to cam.top, g.left to g.top)
      }
      assertTrue("and it did scroll", seen.size > 50)
    }
  }

  @Test fun theMiddleOfTheViewIsWhereTheCameraLooksAndTapsLandWhereTheySeem() {
    for (size in views) {
      val cam = Camera().apply { width = size.width; height = size.height; unit = Camera.unitFor(size.width, size.height); center = Vec2(1203.317f, 44.713f) }
      assertEquals(size.width / 2f, cam.sx(cam.center.x), 0.51f)
      assertEquals(size.height / 2f, cam.sy(cam.center.y), 0.51f)
      val p = Vec2(1207.25f, 41.5f)
      assertTrue(cam.toWorld(cam.sx(p.x), cam.sy(p.y)).dist(p) < 2e-3f)
    }
  }

  /** The drawn places themselves: the hero on the screen, and how far the floor moved under them, whole pixels both. */
  @Test fun walkingOnTheHeroNeitherTremblesNorDoesTheFloor() {
    val world = World(3)
    val rnd = Random(9)
    for (size in views) for (heading in listOf(Vec2(1f, 0f), Vec2(0f, 1f), Vec2(0.7071f, 0.7071f), Vec2(-0.7071f, 0.7071f))) for (even in listOf(true, false)) {
      val cam = Camera()
      var p = Vec2(world.visionBox.left + 73f, 40f)
      var t = 1f
      cam.follow(p, world, size, t)
      val at = mutableListOf<Pair<Float, Float>>()
      repeat(500) { i ->
        val dt = if (even) 1 / 60f else listOf(1 / 60f, 1 / 30f)[rnd.nextInt(2)]
        t += dt
        p += heading * (4.7f * dt)
        cam.follow(p, world, size, t)
        val h = cam.hero(p)
        assertEquals("on a whole pixel", 0f, h.x % 1f + h.y % 1f, 0f)
        assertTrue("its feet are where it stands", abs(h.x - cam.sx(p.x)) <= 0.51f && abs(h.y - cam.sy(p.y)) <= 0.51f)
        assertTrue("and the camera looks where it should", abs(cam.sx(cam.center.x) - size.width / 2f) <= 1.02f)
        if (i > 100) at += h.x to h.y
      }
      val moves = at.zipWithNext().count { (a, b) -> a != b }
      assertTrue("$size $heading even $even: the hero moved on the screen $moves times", moves <= 4)
    }
    // At an area's edge the view is still, though the hero walks.
    val cam = Camera()
    var x = world.visionBox.left + 1f
    cam.follow(Vec2(x, 60f), world, views[0], 1f)
    val corner = cam.left
    for (i in 1..60) { x += 0.05f * (if (i > 30) -1 else 1); cam.follow(Vec2(x, 60f), world, views[0], 1f + i / 60f); assertEquals("the edge of the map holds the view", corner, cam.left) }
    // A shaken frame leaves nothing behind.
    val was = cam.left to cam.top
    cam.nudged(Vec2(0.11f, -0.07f)) { assertTrue(cam.left != was.first) }
    assertEquals(was, cam.left to cam.top)
  }

  /** How far ahead of the camera a hero walking 5 tiles a second is, after each frame. */
  private fun leads(frames: List<Float>): List<Float> {
    val world = World(3)
    val cam = Camera()
    var x = world.visionBox.left + 40f
    var t = 1f
    cam.follow(Vec2(x, 60f), world, views[0], t)
    return frames.map { dt -> t += dt; x += 5f * dt; cam.follow(Vec2(x, 60f), world, views[0], t); x - cam.center.x }
  }

  @Test fun aWalkingHeroStandsStillOnTheScreenHoweverUnevenTheFrames() {
    val rnd = Random(5)
    val uneven = leads(List(400) { listOf(1 / 60f, 1 / 60f, 1 / 30f, 1 / 20f)[rnd.nextInt(4)] }).drop(120)
    val unit = Camera.unitFor(views[0].width, views[0].height)
    assertTrue("${(uneven.max() - uneven.min()) * unit} px", (uneven.max() - uneven.min()) * unit < 0.1f)
    // And at the same moment they are at the same place, at 60, 30 or 20 frames a second.
    val at = listOf(60, 30, 20).map { fps -> leads(List(fps / 2) { 1f / fps }).last() }
    for (l in at) assertEquals(at[0], l, 2e-3f)
    assertEquals("a seventh of a second behind", 5f / 7f, uneven.last(), 2e-3f)
  }

  @Test fun standingStillTheCameraComesToRestOnTheHero() {
    val world = World(3)
    val cam = Camera()
    val a = Vec2(world.visionBox.left + 40f, 60f)
    cam.follow(a, world, views[0], 1f)
    var last = 0f
    for (i in 1..120) {
      cam.follow(a + Vec2(1f, 0f), world, views[0], 1f + i / 60f)
      assertTrue("never past them, never back", cam.center.x >= last && cam.center.x <= a.x + 1f + 1e-3f)
      last = cam.center.x
    }
    assertEquals(a.x + 1f, cam.center.x, 1e-3f)
  }

  @Test fun theSquaresCoverTheViewAndTheOnesBeyondItComeOneByOne() {
    for (size in views) {
      val cam = Camera().apply { width = size.width; height = size.height; unit = Camera.unitFor(size.width, size.height) }
      for (c in listOf(Vec2(20.3f, 14.2f), Vec2(70.7f, 61.9f), Vec2(130.1f, 118.8f))) {
        cam.center = c + Vec2(World.VISION_X, 0f)
        val view = OrganicSquares(World.VISION_X.toInt(), OrganicGen.W, OrganicGen.H, cam)
        val seen = view.squares()
        val rects = seen.map(view::at)
        val edge = view.at(OrganicSquares.id(0, 0)).let { it.left to it.top }
        for (x in 0 until size.width.toInt() step 7) for (y in 0 until size.height.toInt() step 7) {
          val inMap = x >= edge.first && y >= edge.second && cam.toWorld(x + 0.5f, y + 0.5f).let { it.x < World.VISION_X + OrganicGen.W - 0.1f && it.y < OrganicGen.H - 0.1f }
          assertEquals("$size $c at $x, $y", if (inMap) 1 else rects.count { r -> x in r.left until r.right && y in r.top until r.bottom }, rects.count { r -> x in r.left until r.right && y in r.top until r.bottom })
        }
        assertTrue(view.squares(1).containsAll(seen))
        assertEquals(seen.size, seen.toSet().size)
      }
    }
  }

  // ============================================================== 2. Twin-Isles

  /** Every tile that can be walked to from [from]. */
  private fun walk(m: OrganicMap, from: Vec2): Set<Pair<Int, Int>> {
    val seen = HashSet<Pair<Int, Int>>()
    val queue = ArrayDeque(listOf(from.x.toInt() to from.y.toInt())).also { seen += it.first() }
    while (queue.isNotEmpty()) { val (x, y) = queue.removeFirst(); for (n in listOf(x + 1 to y, x - 1 to y, x to y + 1, x to y - 1)) if (m.isFloor(n.first, n.second) && seen.add(n)) queue += n }
    return seen
  }
  private operator fun Set<Pair<Int, Int>>.contains(p: Vec2) = p.x.toInt() to p.y.toInt() in this

  @Test fun twelveStarsAreTwinIslesTwoInEveryRealmFromTheFirstTierToTheLast() {
    val twins = StarChart.grown.filter { it.twinIsle }
    assertEquals(12, twins.size)
    assertEquals("every id is a star", StarChart.TWIN_ISLES, twins.map { it.id }.toSet())
    for (r in VisionRealm.entries) assertEquals("$r", 2, twins.count { it.realm == r })
    assertEquals("no two in one tier", 12, twins.map { it.tier }.toSet().size)
    assertEquals(1 to 15, twins.minOf { it.tier } to twins.maxOf { it.tier })
  }

  @Test fun onlyTwinIslesHavePadsAndExactlyOnePair() {
    assertTrue("four tenths larger than the 104 x 92 of old", OrganicGen.W >= 104 * 1.39f && OrganicGen.H >= 92 * 1.39f)
    for (v in StarChart.grown) {
      val m = VisionCast.ground(v)
      val home = walk(m, m.entrance)
      assertEquals("${v.id}: islands", if (v.twinIsle) 2 else 1, m.wings.size)
      if (!v.twinIsle) {
        assertTrue("${v.id}: no pads", m.pads.isEmpty())
        assertEquals("${v.id}: one landmass", m.floorTiles, home.size)
        assertTrue(v.id, m.arena in home && m.camps.all { it in home })
        assertTrue("${v.id}: the Guardian is a journey away", m.entrance.dist(m.arena) > 35f)
        continue
      }
      assertEquals("${v.id}: one pair", 2, m.pads.size)
      val (a, b) = m.pads
      assertEquals("there and back", a.at to a.to, b.to to b.at)
      val far = walk(m, b.at)
      assertTrue("${v.id}: a pad on either island", a.at in home && b.at in far)
      assertFalse("${v.id}: and no land between them", b.at in home || m.arena in home)
      assertTrue("${v.id}: the Guardian on the second", m.arena in far)
      assertEquals("${v.id}: two islands and no third", m.floorTiles, home.size + far.size)
      assertTrue("${v.id}: both worth walking", home.size > 900 && far.size > 700)
      assertTrue("${v.id}: packs on both", m.camps.count { it in home } >= 5 && m.camps.count { it in far } >= 3)
      assertTrue("${v.id}: the pad isn't at the door", a.at.dist(m.entrance) > 25f)
      assertTrue("${v.id}: nor the other at the Guardian's feet", b.at.dist(m.arena) > 25f)
      assertTrue("${v.id}: nobody camps where it lands", m.camps.none { it.dist(b.at) < 9f })
      assertTrue("${v.id}: nor on the pad that leads there", m.camps.none { it.dist(a.at) < 5f })
      for (p in m.pads) assertTrue("${v.id}: a pad on open ground", (-1..1).all { dy -> (-1..1).all { dx -> m.isFloor(p.at.x.toInt() + dx, p.at.y.toInt() + dy) } })
      // Open water between them, not a crack.
      val near = far.filter { (x, y) -> (-3..3).any { dy -> (-3..3).any { dx -> x + dx to y + dy in home } } }
      assertTrue("${v.id}: $near", near.isEmpty())
    }
  }

  private fun enter(v: Vision): GameEngine = GameEngine(
    hero(level = 50).copy(chart = ChartState(StarChart.visions.map { it.id }.toSet(), 68)).riftsOpen(), seed = 11L, championOdds = ChampionOdds.NONE, wandererChance = 0f,
  ).apply { placeHero(world.astrolabe + Vec2(0f, 1f)); assertTrue(v.name, openVision(v, giveLens(v).id)) }

  @Test fun aTwinIsleSaysSoAndItsPadCarriesTheHeroOver() {
    for (v in StarChart.visions) assertEquals(v.id, v.twinIsle, "Twin-Isle" in v.realmLine)
    val v = StarChart.visions.first { it.twinIsle }
    val g = enter(v)
    assertTrue(g.events.filterIsInstance<GameEvent.Banner>().any { it.title == v.name && it.sub.orEmpty().startsWith("${v.realm.displayName} · Twin-Isle, Tier ${v.tier}") })
    val pad = g.world.visionPads.first()
    g.enemies.filter { it.vision }.forEach { it.hp = 0f; it.state = com.example.froddom.engine.AiState.DEAD }
    g.placeHero(pad.at)
    g.update(1 / 60f, Vec2.ZERO, false)
    assertTrue(g.pos.dist(pad.to) < 0.5f)
    val plain = enter(StarChart.visions.first { !it.twinIsle })
    assertTrue(plain.world.visionPads.isEmpty())
    assertTrue(plain.events.filterIsInstance<GameEvent.Banner>().none { "Twin-Isle" in it.sub.orEmpty() })
  }

  // ============================================================== 3. The editor's rule: a pair of pads is a way

  /** Two islands, x 1–27 and x 33–58, with a gap of rock; [pads] as the file has them. */
  private fun islands(pads: String): VisionBlueprint.Read {
    val rows = (0 until 20).joinToString { y -> "\"" + (0 until 60).joinToString("") { x -> if (y in 1..18 && x in 1..58 && x !in 28..32) "." else "#" } + "\"" }
    return VisionBlueprint.parse(
      """{"format": "froddom-vision-blueprint", "version": 1, "id": "moss_vault", "tileset": "TIDEWORN_COAST", "tiles": [$rows], "spawn": {"x": 4.5, "y": 9.5}, "guardian": {"type": "THALASSOR", "x": 50.5, "y": 9.5, "radius": 6},
        "packs": [{"x": 15.5, "y": 9.5}, {"x": 40.5, "y": 14.5}], "chests": [{"x": 56.5, "y": 3.5}], "pads": [$pads]}""",
    )
  }
  private fun pad(x: Float, y: Float, link: String) = """{"x": $x, "y": $y, "link": "$link"}"""

  @Test fun twoIslandsLinkedByAPairOfPadsCanBePlayed() {
    assertTrue("with no way over", islands("").errors.any { "guardian can't be reached" in it })
    assertEquals("linked", emptyList<String>(), islands(pad(20.5f, 9.5f, "A") + "," + pad(38.5f, 9.5f, "A")).errors)
    assertEquals("whichever is laid first", emptyList<String>(), islands(pad(38.5f, 9.5f, "A") + "," + pad(20.5f, 9.5f, "A")).errors)
    assertTrue("a lone pad leads nowhere", islands(pad(20.5f, 9.5f, "A")).errors.any { "guardian can't be reached" in it })
    assertTrue("nor do two that aren't a pair", islands(pad(20.5f, 9.5f, "A") + "," + pad(38.5f, 9.5f, "B")).errors.any { "guardian can't be reached" in it })
    assertTrue("nor a pair on one island", islands(pad(20.5f, 9.5f, "A") + "," + pad(10.5f, 9.5f, "A")).errors.any { "guardian can't be reached" in it })
  }

  /** The editor judges in JavaScript what the game judges in Kotlin; `tools/test_vision_editor.mjs` plays it. */
  @Test fun everyGrownTwinIsleIsASoundBlueprint() {
    val catalog = File(root, "tools/visions_catalog.json").readText()
    val entries = Regex("(?s)\n    \\{\n.*?\n    \\}(?=,?\n)").findAll(catalog.substringAfter("\"visions\": [")).map { it.value }.toList()
    for ((v, text) in StarChart.grown.zip(entries)) {
      assertEquals("${v.id}: run ./gradlew exportVisions", v.twinIsle, "\"twinIsle\": true" in text)
      if (v.twinIsle) assertEquals(v.id, emptyList<String>(), VisionBlueprint.parse(text).errors)
    }
  }

  // ============================================================== 4. Under a screen recorder's bar

  @Test fun theSettingIsOffUntilAskedForAndIsKept() {
    assertFalse(GameSettings().pauseOnFocusLoss)
    assertFalse("an older save", GameSettings.decode("sfx:on,shake:on,vol:80").pauseOnFocusLoss)
    assertFalse("focus" in GameSettings().encode())
    for (on in listOf(true, false)) for (map in listOf(true, false)) GameSettings(minimap = map, pauseOnFocusLoss = on).let { assertEquals(it, GameSettings.decode(it.encode())) }
  }

  @Test fun onlyLeavingTheScreenPausesTheGame() {
    val main = File(root, "app/src/main/kotlin/com/example/froddom/MainActivity.kt").readText()
    assertFalse("never in onPause", "fun onPause" in main)
    assertTrue(Regex("fun onStop\\(\\) \\{[^}]*vm\\.pause\\(\\)").containsMatchIn(main))
    val web = File(root, "shared/src/webMain/kotlin/com/example/froddom/web/Main.kt").readText()
    assertTrue("document.visibilityState === 'hidden') onHidden()" in web)
    assertTrue("a blur only lets the keys go", "onBlur = vm::focusLost" in web && "('blur', () => onBlur())" in web)
  }
}
