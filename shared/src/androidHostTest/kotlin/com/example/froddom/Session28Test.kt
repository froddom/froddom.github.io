package com.example.froddom

import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Obstacle
import com.example.froddom.engine.ObstacleKind
import com.example.froddom.engine.SpritePose
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import com.example.froddom.ui.CreatureArt
import com.example.froddom.ui.SpriteId
import com.example.froddom.ui.SpriteManifest
import com.example.froddom.ui.treeSprite
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 28: a sheet of its own for every creature art, hand-inked woods and village, and the web edition's boot guard. */
class Session28Test {
  private fun dir(path: String) = listOf(path, "shared/$path").map(::File).first { it.exists() }
  private val drawables = dir("src/commonMain/composeResources/drawable")

  @Test fun everyCreatureAndBossHasItsOwnWebpAndNoneIsAStandIn() {
    val arts = EnemyType.entries.filter { it.art == it }
    val sprites = arts.map { CreatureArt.of(it).sprite }
    assertEquals("two kinds of creature share a sprite", sprites.size, sprites.toSet().size)
    for (t in EnemyType.entries) {
      val look = CreatureArt.of(t)
      // Session 34: the Wardens and Vesper have looks of their own (Session34Test).
      // Session 66: so do the Clockwork Sentinels, whose artOf only says whose side-quest tokens they count for (Session66Test).
      if (!t.alwaysNamed && t != EnemyType.CLOCKWORK_SENTINEL) assertEquals("$t wears its kin's own art", CreatureArt.of(t.art).sprite, look.sprite)
      for (pose in SpritePose.entries) {
        val name = look.sprite.frameName(pose)
        assertTrue("$t $pose: $name", name in SpriteManifest.frames && File(drawables, "$name.webp").length() > 0)
      }
    }
    val bespoke = mapOf(
      EnemyType.BRIAR_TOAD to "sprite_spittoad", EnemyType.BRASS_AUTOMATON to "sprite_brass_automaton",
      EnemyType.HEDGE_KNIGHT to "sprite_hedge_knight", EnemyType.OWL_MAGUS to "sprite_owl_magus", EnemyType.DREAD_BADGER to "sprite_dread_badger",
    )
    for ((t, name) in bespoke) assertEquals(name, CreatureArt.of(t).sprite.frameName(SpritePose.IDLE))
  }

  @Test fun onlyChampionAutomataAreSmelterGolems() {
    for (t in EnemyType.entries) {
      val champion = CreatureArt.of(t, champion = true).sprite
      assertEquals("$t", if (t == EnemyType.BRASS_AUTOMATON) SpriteId.SMELTER_GOLEM else CreatureArt.of(t).sprite, champion)
    }
  }

  @Test fun theNewFramesKeepToTheirSizes() {
    val longest = mapOf(
      192 to listOf("tree_oak", "tree_pine", "tree_autumn"), 128 to listOf("bush_berry"),
      224 to listOf("village_cottage", "village_smithy", "village_stall", "village_well"), 144 to listOf("smithy_anvil"), 176 to listOf("smithy_furnace"),
      160 to listOf("owl_magus", "dread_badger", "brass_automaton", "smelter_golem", "hedge_knight", "spittoad"),
    )
    for ((px, names) in longest) for (n in names) {
      val m = SpriteManifest.frames.getValue("sprite_$n")
      assertEquals(n, px, maxOf(m.width, m.height))
    }
  }

  @Test fun theWoodsGrowAllThreeTrees() {
    val woods = World(layoutSeed = 4).layout.forest
    assertEquals(setOf(SpriteId.TREE_OAK, SpriteId.TREE_PINE, SpriteId.TREE_AUTUMN), woods.filter { it.kind == ObstacleKind.TREE || it.kind == ObstacleKind.PINE }.map(::treeSprite).toSet())
    assertTrue(woods.any { it.kind == ObstacleKind.BUSH })
  }

  @Test fun theVillageIsBuiltRoundItsFolkWithTheStreetsClear() {
    val w = World()
    fun one(k: ObstacleKind): Obstacle = w.fixedObstacles.single { it.kind == k && w.zoneAt(it.pos) == Zone.OAKHAVEN_WATCH } // Session 49: the Lantern-Hold has its own forge
    // Session 64: the well stands in the western cottage yard, off the plaza.
    assertTrue(w.well.dist(w.campfire) > w.plazaRadius + 2f && w.well.x < w.stash.x)
    // Garrick's anvil is at his right hand, his furnace near, the smithy behind both.
    assertTrue(w.anvil.x > w.garrick.x && w.anvil.dist(w.garrick) < 1.6f)
    assertTrue(w.forge.dist(w.garrick) < 4.4f && w.smithy.y < w.anvil.y && w.smithy.y < w.forge.y)
    assertEquals(4, w.fixedObstacles.count { it.kind == ObstacleKind.COTTAGE })
    for (k in listOf(ObstacleKind.STALL, ObstacleKind.SMITHY, ObstacleKind.FORGE, ObstacleKind.ANVIL, ObstacleKind.WELL)) one(k)
    // Both streets, gate to fire, are open to a hero walking down their middle.
    for (street in w.hubPaths) for (i in 0 until street.size - 1) {
      val (a, b) = street[i] to street[i + 1]
      for (s in 0..40) {
        val p = a + (b - a) * (s / 40f)
        if (p.dist(w.campfire) < 1.2f) continue
        assertTrue("the street is blocked at $p", w.resolve(p, GameEngine.HERO_RADIUS).dist(p) < 0.01f)
      }
    }
  }

  @Test fun theWebPageCanAlwaysFallBackOrExplainItself() {
    val page = File(dir("src/webMain/resources"), "index.html").readText()
    for (needed in listOf(
      "background:#1E1610", "viewport-fit=cover", "apple-mobile-web-app-capable", "Lighting the Oakhaven lanterns", "WebAssembly.validate",
      "'froddom-js.js'", "'froddom.js'", "unhandledrejection", "webglcontextlost", "'caches', { configurable: true, value: undefined }", "id=\"failed\"", "@BUILD@",
    )) assertTrue(needed, needed in page)
    // The loading screen goes when the game has drawn, not when its script has merely run.
    assertTrue("froddomBoot.ready()" in File(dir("src/webMain/kotlin"), "com/example/froddom/web/Main.kt").readText())
  }
}
