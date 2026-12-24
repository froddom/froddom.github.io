package com.example.froddom

import com.example.froddom.domain.Act2State
import com.example.froddom.domain.Act3State
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.RiftCrests
import com.example.froddom.engine.AiState
import com.example.froddom.engine.AttackKind
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.PoseTrack
import com.example.froddom.engine.SolariusPose
import com.example.froddom.engine.SunstoneSummit
import com.example.froddom.engine.Vec2
import com.example.froddom.ui.CreatureArt
import com.example.froddom.ui.SpriteId
import com.example.froddom.ui.SpriteManifest
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 66: Archon Solarius's four hand-inked poses, the Clockwork Sentinel's two, the Tier 9-12 Crests' own icons, and the rule that every boss has its poses. */
class Session66Test {
  private val dt = 1f / 60f
  private val root: File = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "gradle.properties").exists() && File(it, "shared").isDirectory }
  private val drawables = File(root, "shared/src/commonMain/composeResources/drawable")
  private val poses = SolariusPose.entries.map { SpriteId.solarius(it) }
  private val sentinel = listOf(SpriteId.CLOCKWORK_SENTINEL, SpriteId.SENTINEL_STRIKE)

  private fun atTheThrone(health: Float): GameEngine {
    val act2 = Act2State(
      descentOpen = true, introSeen = true, lantern = QuestStage.COMPLETE, ambushes = 3, galleries = QuestStage.COMPLETE, geodes = 3, kragSlain = true, vesperaSlain = true,
    )
    val act3 = Act3State(
      ascended = true, ascent = QuestStage.COMPLETE, beaconMask = 7, captainSlain = true, climbed = true, chime = QuestStage.COMPLETE, bellMask = 7, corvusSlain = true,
    )
    val g = GameEngine(hero(level = 40).copy(act2 = act2, act3 = act3), seed = 11L, championOdds = ChampionOdds.NONE, wandererChance = 0f)
    g.enemies.forEach { if (it !== g.solarius) { it.hp = 0f; it.state = AiState.DEAD; it.respawnTimer = Float.POSITIVE_INFINITY } }
    g.placeHero(g.world.summit(SunstoneSummit.SOLARIUS) + Vec2(0f, 3f))
    g.solarius.hp = g.solarius.maxHp * health
    return g
  }

  @Test fun everyPoseIsItsOwnSlicedSprite() {
    val names = (poses + sentinel).map { it.base }
    assertEquals(6, names.toSet().size)
    val bytes = names.map { File(drawables, "$it.webp").readBytes().toList() }
    assertEquals("no frame is a copy", 6, bytes.toSet().size)
    for (n in names) assertNotNull(n, SpriteManifest.frames[n])
    assertFalse("Vane's recolour is gone", SpriteManifest.frames.keys.any { "archon_solarius" in it } || File(drawables, "sprite_archon_solarius_idle.webp").exists())
    val slicer = File(root, "tools/slice_sprites.py").readText()
    for (sheet in listOf("sheet_solarius", "sheet_clockwork_sentinel", "sheet_rift_crests_9_12")) {
      assertTrue(File(root, "raw_sprites/$sheet.png").exists())
      assertTrue(sheet, "\"$sheet\": (" in slicer)
    }
    // Session 69: only the Starfall Sanctum's astronomer and furnishings are recoloured (Session 70: its creatures have their sheet) (stand-ins until they have a sheet), never a boss, nor anything of Act III's.
    val recoloured = Regex("\"(sprite_\\w+)\": \\(").findAll(slicer.substringAfter("\nRECOLOURS = {").substringBefore("\n}")).map { it.groupValues[1] }.toList()
    assertTrue("$recoloured", recoloured.size == 4 && recoloured.none { "boss" in it || it in names })
  }

  @Test fun nobodyGrowsOrShrinksAsThePoseChanges() {
    for (group in listOf(poses, sentinel)) {
      val scale = group.map { it.heightTiles / SpriteManifest.frames.getValue(it.base).bodyHeight }
      for (s in scale) assertEquals("$group", scale.first(), s, scale.first() * 0.01f)
    }
  }

  @Test fun theTopCrestsHaveIconsOfTheirOwn() {
    val icons = RiftCrests.TIERS.map { File(drawables, "${SpriteId.crest(it).base}.webp").readBytes().toList() }
    assertEquals(11, icons.toSet().size)
    for (t in 9..12) assertTrue(SpriteManifest.frames.getValue("sprite_crest_tier$t").let { maxOf(it.width, it.height) } in 120..128)
  }

  @Test fun solariusChangesPoseWithHisFight() {
    val wanted = mapOf(
      AttackKind.SOLAR_LANCE to SpriteId.SOLARIUS_CHANNEL, AttackKind.SUN_RING to SpriteId.SOLARIUS_CHANNEL, AttackKind.SUN_COLLAPSE to SpriteId.SOLARIUS_CHANNEL,
      AttackKind.SUN_SWEEP to SpriteId.SOLARIUS_SWEEP,
    )
    for ((health, rest) in listOf(1f to SpriteId.ARCHON_SOLARIUS, 0.45f to SpriteId.SOLARIUS_PHASE_TWO)) {
      val g = atTheThrone(health)
      val s = g.solarius
      val attacks = mutableSetOf<AttackKind>()
      var rested = false
      repeat((16f / dt).toInt()) {
        g.hp = g.stats.maxHp.toFloat()
        s.hp = s.maxHp * health
        g.liveSentinels().forEach { it.stunTimer = 9f }
        g.update(dt, Vec2.ZERO, false)
        val kind = s.pendingAttack
        if (s.state == AiState.WINDUP && kind != null) {
          attacks += kind
          assertEquals("$kind", wanted.getValue(kind), CreatureArt.of(s).sprite)
        } else if (s.awake && s.sinceAction > SolariusPose.HOLD) {
          rested = true
          assertEquals("at rest, $health", rest, CreatureArt.of(s).sprite)
        }
      }
      assertTrue("$health", rested)
      assertEquals("$health", if (health < 0.5f) wanted.keys else setOf(AttackKind.SOLAR_LANCE, AttackKind.SUN_SWEEP), attacks)
    }
  }

  @Test fun onePoseMeltsIntoTheNext() {
    val t = PoseTrack()
    t.step(SolariusPose.IDLE, dt)
    assertEquals(1f, t.blend, 0f)
    t.step(SolariusPose.CHANNEL, dt)
    assertEquals(SolariusPose.IDLE to SolariusPose.CHANNEL, t.before to t.now)
    assertEquals(0f, t.blend, 0f)
    t.step(SolariusPose.CHANNEL, SolariusPose.BLEND / 2f)
    assertEquals(0.5f, t.blend, 1e-4f)
    repeat(20) { t.step(SolariusPose.CHANNEL, dt) }
    assertEquals(1f, t.blend, 0f)
    t.reset()
    assertEquals(SolariusPose.IDLE, t.now)
  }

  @Test fun aSentinelLevelsItsHalberdOnlyToStrike() {
    val e = atTheThrone(1f).enemies.first { it.type == EnemyType.CLOCKWORK_SENTINEL }
    e.reset()
    e.state = AiState.CHASE
    assertEquals(SpriteId.CLOCKWORK_SENTINEL, CreatureArt.of(e).sprite)
    e.state = AiState.WINDUP
    assertEquals(SpriteId.SENTINEL_STRIKE, CreatureArt.of(e).sprite)
    e.state = AiState.CHASE
    e.sinceAction = 0.1f
    assertEquals(SpriteId.SENTINEL_STRIKE, CreatureArt.of(e).sprite)
    e.sinceAction = 1f
    assertEquals(SpriteId.CLOCKWORK_SENTINEL, CreatureArt.of(e).sprite)
  }
}
