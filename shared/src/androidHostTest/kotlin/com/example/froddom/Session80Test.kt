package com.example.froddom

import com.example.froddom.domain.Act2State
import com.example.froddom.domain.Act3State
import com.example.froddom.domain.Equipment
import com.example.froddom.domain.Item
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.Slot
import com.example.froddom.domain.Stats
import com.example.froddom.engine.AiState
import com.example.froddom.engine.AttackKind
import com.example.froddom.engine.AurekPose
import com.example.froddom.engine.Bestiary
import com.example.froddom.engine.BossPose
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.GorrathPose
import com.example.froddom.engine.HrungarPose
import com.example.froddom.engine.MinibossPoses
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.VesperPose
import com.example.froddom.engine.YsoldePose
import com.example.froddom.ui.CreatureArt
import com.example.froddom.ui.SpriteId
import com.example.froddom.ui.SpriteManifest
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 80: the five minibosses' own art: four poses each, their Bestiary portraits and a second phase that is a change of looks only. */
class Session80Test {
  private val dt = 1f / 60f
  private val root: File = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "gradle.properties").exists() && File(it, "shared").isDirectory }
  private val drawables = File(root, "shared/src/commonMain/composeResources/drawable")

  /** Each one's sheet and poses: idle, attack, cast, second phase. */
  private val cast: Map<EnemyType, Pair<String, List<BossPose>>> = mapOf(
    EnemyType.GATEKEEPER_VESPER to ("vesper" to VesperPose.entries), EnemyType.LAST_SMELTER to ("hrungar" to HrungarPose.entries),
    EnemyType.ROOT_WARDEN to ("gorrath" to GorrathPose.entries), EnemyType.GATE_CAPTAIN to ("aurek" to AurekPose.entries),
    EnemyType.FALCON_MARSHAL to ("ysolde" to YsoldePose.entries),
  )

  @Test fun everyPoseIsItsOwnSlicedSprite() {
    assertEquals(MinibossPoses.TYPES, cast.keys)
    val slicer = File(root, "tools/slice_sprites.py").readText()
    val seen = mutableSetOf<List<Byte>>()
    for ((type, look) in cast) {
      val (name, poses) = look
      val ids = poses.map { SpriteId.boss(it) }
      assertEquals(listOf("", "_attack", "_cast", "_phase2").map { "sprite_miniboss_$name$it" }, ids.map { it.base })
      for (id in ids) {
        val m = SpriteManifest.frames[id.base]
        assertNotNull(id.base, m)
        assertTrue(id.base, maxOf(m!!.width, m.height) in 200..288)
        assertTrue("no frame is a copy", seen.add(File(drawables, "${id.base}.webp").readBytes().toList()))
      }
      val scale = ids.map { it.heightTiles / SpriteManifest.frames.getValue(it.base).bodyHeight }
      for (s in scale) assertEquals("$type changes size", scale.first(), s, scale.first() * 0.01f)
      assertTrue(name, File(root, "raw_sprites/sheet_$name.png").exists() && "\"sheet_$name\": (2, 2" in slicer)
    }
    assertEquals(20, seen.size)
  }

  @Test fun eachHasABestiaryPortraitNobodyElseWears() {
    for ((type, look) in cast) {
      assertNotNull("$type", Bestiary.of(type))
      // The portrait is the resting look of the type.
      val portrait = CreatureArt.of(type).sprite
      assertEquals("sprite_miniboss_${look.first}", portrait.base)
      assertEquals(look.second.first(), BossPose.resting(type))
      assertTrue("$type", EnemyType.entries.filter { it != type }.none { CreatureArt.of(it).sprite == portrait })
    }
    // Their kin keep the art they lent.
    assertEquals(SpriteId.WARDEN_ABBEY, CreatureArt.of(EnemyType.GRAVEKNELL_WARDEN).sprite)
    assertEquals(SpriteId.BROODGUARD, CreatureArt.of(EnemyType.BROODGUARD).sprite)
    assertEquals(SpriteId.BELL_WARDEN, CreatureArt.of(EnemyType.BELL_WARDEN).sprite)
    assertEquals(SpriteId.SUN_FALCONER, CreatureArt.of(EnemyType.SUN_FALCONER).sprite)
  }

  @Test fun theSecondPhaseShowsAtHalfHealthAndChangesNothingElse() {
    for ((type, look) in cast) {
      val e = Enemy(1, type, Vec2.ZERO)
      fun at(share: Float) = e.apply { hp = maxHp * share }.let { CreatureArt.of(it).sprite.base }
      val idle = "sprite_miniboss_${look.first}"
      assertEquals(idle, at(1f))
      assertEquals(idle, at(0.51f))
      fun fight(share: Float): List<Any> { at(share); return listOf(e.maxHp, e.damage, e.phaseSeen, e.enraged, e.cooldownMultiplier) + AttackKind.entries.map { k -> e.pendingAttack = k; e.windupTotal() }.also { e.pendingAttack = null } }
      val whole = fight(1f)
      assertEquals("${idle}_phase2", at(0.5f))
      assertEquals("${idle}_phase2", at(0.1f))
      assertEquals("$type fights as before", whole, fight(0.5f))
      assertEquals("$type fights as before", whole, fight(0.1f))
      assertEquals("healed, it stands down", idle, at(1f))
    }
  }

  private val act2 = Act2State(descentOpen = true, introSeen = true, lantern = QuestStage.COMPLETE, ambushes = 3, galleries = QuestStage.COMPLETE, geodes = 3, kragSlain = true)

  /** One of them fells a hero in his shirt with a blow or two. */
  private val plate = Item(1, "Test Plate", Slot.CHEST, Rarity.NORMAL, 50, Stats(maxHp = 90_000), emptyList())

  /** Every pose [type] wears in 16 seconds beside the hero at [health]. */
  private fun fight(type: EnemyType, health: Float): Set<BossPose> {
    val g = GameEngine(hero(level = 50).copy(equipment = Equipment(mapOf(Slot.CHEST to plate)), act2 = act2, act3 = Act3State(ascended = true)), seed = 11L, championOdds = ChampionOdds.NONE, wandererChance = 0f)
    val b = g.enemies.first { it.type == type }
    g.enemies.forEach { if (it !== b) { it.hp = 0f; it.state = AiState.DEAD; it.respawnTimer = Float.POSITIVE_INFINITY } }
    g.placeHero(g.world.resolve(b.home + Vec2(-2.4f, 0f), 0.4f))
    b.state = AiState.CHASE
    b.diveTimer = 0f // Ysolde's bird is slow to come round again
    val seen = mutableSetOf<BossPose>()
    var fades = 0
    repeat((16 / dt).toInt()) {
      g.hp = g.stats.maxHp.toFloat()
      b.hp = b.maxHp * health
      g.update(dt, Vec2.ZERO, false)
      assertTrue("$type felled the hero", !g.heroDead)
      val pose = BossPose.of(b)!!
      seen += pose
      assertEquals(SpriteId.boss(pose), CreatureArt.of(b).sprite)
      assertEquals("the renderer follows", pose, b.poses.now)
      if (b.poses.blend < 1f) fades++
      if (b.state != AiState.WINDUP && b.sinceAction > BossPose.HOLD) assertEquals("$type at rest, $health", cast.getValue(type).second[if (health <= 0.5f) 3 else 0], pose)
    }
    assertTrue("$type: $fades frames of melting", fades > 10)
    return seen
  }

  @Test fun eachWearsAllFourInItsFight() {
    for ((type, look) in cast) {
      val (idle, attack, casting, hurt) = look.second
      assertEquals("$type", setOf(idle, attack, casting), fight(type, 1f))
      assertEquals("$type", setOf(attack, casting, hurt), fight(type, 0.45f))
    }
  }

  @Test fun theArtsOwnBlowsMatchTheFight() {
    fun wearing(type: EnemyType, kind: AttackKind, landed: Boolean = false) = BossPose.of(
      Enemy(1, type, Vec2.ZERO).apply { if (landed) { lastAttack = kind; sinceAction = 0f } else { pendingAttack = kind; state = AiState.WINDUP } },
    )
    assertEquals(VesperPose.LANTERN, wearing(EnemyType.GATEKEEPER_VESPER, AttackKind.SLASH))
    assertEquals(VesperPose.SWEEP, wearing(EnemyType.GATEKEEPER_VESPER, AttackKind.SLASH, landed = true))
    assertEquals(HrungarPose.LIFT, wearing(EnemyType.LAST_SMELTER, AttackKind.BELL_SHOCKWAVE))
    assertEquals(HrungarPose.SLAM, wearing(EnemyType.LAST_SMELTER, AttackKind.BELL_SHOCKWAVE, landed = true))
    assertEquals(GorrathPose.SHIELD_SLAM, wearing(EnemyType.ROOT_WARDEN, AttackKind.SHIELD_SLAM))
    assertEquals(GorrathPose.AXE_RAISED, wearing(EnemyType.ROOT_WARDEN, AttackKind.SLASH))
    assertEquals(AurekPose.LIFT, wearing(EnemyType.GATE_CAPTAIN, AttackKind.BELL_SHOCKWAVE))
    assertEquals(AurekPose.SWING, wearing(EnemyType.GATE_CAPTAIN, AttackKind.SLASH))
    assertEquals(YsoldePose.FALCON_CALL, wearing(EnemyType.FALCON_MARSHAL, AttackKind.SUN_DIVE))
    assertEquals(YsoldePose.TWIN_CUT, wearing(EnemyType.FALCON_MARSHAL, AttackKind.FALCON_DASH))
  }
}
