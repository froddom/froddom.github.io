package com.example.froddom

import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.SkillSlot
import com.example.froddom.domain.Waystone
import com.example.froddom.engine.Breakable
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Lair
import com.example.froddom.engine.ShrineKind
import com.example.froddom.engine.SpritePose
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.WildPaths
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import com.example.froddom.engine.ZoneDressing
import com.example.froddom.ui.CreatureArt
import com.example.froddom.ui.SpriteBank
import com.example.froddom.ui.SpriteId
import com.example.froddom.ui.SpriteManifest
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 27: world-prop sprites, no vector creatures, generous crate smashing and wilds laid out anew each trip. */
class Session27Test {
  private val drawables = listOf("src/commonMain/composeResources/drawable", "shared/src/commonMain/composeResources/drawable")
    .map(::File).first { it.isDirectory }

  // ---------------------------------------------------------------- sprites

  @Test fun everyCreaturePoseIsAHandInkedFrame() {
    for (t in EnemyType.entries) for (pose in SpritePose.entries) {
      val name = CreatureArt.of(t).sprite.frameName(pose)
      assertTrue("$t $pose: $name is not in the manifest", name in SpriteManifest.frames)
      assertTrue("$t $pose: $name.webp is missing", File(drawables, "$name.webp").length() > 0)
    }
    assertEquals(SpriteId.ABBOT_HOLLOWBONE, CreatureArt.of(EnemyType.ABBOT_HOLLOWBONE).sprite)
  }

  @Test fun aFrameThatFailedToLoadIsStoodInForByAnother() {
    val abbot = SpriteId.ABBOT_HOLLOWBONE
    val action = abbot.frameName(SpritePose.ACTION)
    for (pose in SpritePose.entries) {
      assertEquals("only his action frame loaded: $pose", action, SpriteBank.frameFor(abbot, pose, setOf(action)))
      assertNull(SpriteBank.frameFor(abbot, pose, emptySet()))
    }
    val all = SpriteManifest.frames.keys
    assertEquals(action, SpriteBank.frameFor(abbot, SpritePose.ACTION, all))
    assertEquals(abbot.frameName(SpritePose.IDLE), SpriteBank.frameFor(abbot, SpritePose.IDLE, all))
  }

  @Test fun everySpriteIsSlicedAndEveryShrineHasItsGem() {
    for (id in SpriteId.entries) assertTrue("$id", File(drawables, "${id.frameName(SpritePose.IDLE)}.webp").exists() && id.frameName(SpritePose.IDLE) in SpriteManifest.frames)
    assertEquals(3, ShrineKind.entries.map { SpriteId.shrine(it, active = true) }.toSet().size)
    assertTrue(ShrineKind.entries.all { SpriteId.shrine(it, active = false) == SpriteId.SHRINE_SPENT })
    for (n in listOf("exit_stairs", "crypt_entrance", "waystone_arch_empty", "rift_stone_active", "sluice_gate_open")) {
      assertTrue(n, SpriteManifest.frames.getValue("sprite_$n").let { maxOf(it.width, it.height) } <= 192)
    }
    // Session 45: the Act II cavern props were asked for at 160 px (sprite_prop_glow_mushrooms etc.); the older props stay at 128.
    val cavern = setOf("sprite_prop_glow_mushrooms", "sprite_prop_crystal_spire", "sprite_prop_mine_cart", "sprite_prop_blight_geode",
      "sprite_prop_sealed_gate", "sprite_prop_void_tendril", "sprite_prop_sluice_valve", // these three: Session 49
      "sprite_prop_boarded_shaft", "sprite_prop_wall_brace", "sprite_prop_wall_lantern_front", "sprite_prop_pickaxe_rubble", // Session 50
      "sprite_prop_sluice_valve_open", // Session 51
      "sprite_prop_amber_chrysalis", "sprite_prop_petrified_arch", // Session 52
    )
    // Session 61: the hand-inked lift and banner stand almost three tiles tall, and the Great Bell too.
    val tall = mapOf("sprite_prop_sunstone_lift" to 208, "sprite_prop_sun_banner" to 192, "sprite_prop_chime_bell" to 176,
      "sprite_prop_starlight_lift" to 240, "sprite_prop_star_banner" to 256, "sprite_prop_star_crystal" to 208, "sprite_prop_wall_lantern_front" to 256,
      "sprite_prop_sun_lintel" to 480, "sprite_prop_sun_post" to 320, "sprite_prop_sun_beam" to 396) // Session 88: a pendulum's archway, wider than its walkway; Session 71: in their own art
    for ((n, m) in SpriteManifest.frames) if ("_prop_" in n || "_shrine_" in n) assertTrue(n, maxOf(m.width, m.height) <= tall[n] ?: if (n in cavern) 160 else 128)
  }

  // ---------------------------------------------------------------- crates and barrels

  /** An engine with the hero standing [gap] tiles from an intact, lonely crate in the Hollow, and no foe anywhere near. */
  private fun besideCrate(c: HeroClass, gap: Float, seed: Long = 11L): Pair<GameEngine, Breakable> {
    val g = plainEngine(endgameHero(heroClass = c), seed)
    val spot = g.world.breakables.filter { it.zone == Zone.BRIAR_HOLLOW }.firstNotNullOf { b ->
      (0 until 16).map { b.pos + Vec2.fromAngle(it * 0.3927f, gap) }
        
        // A clear lane between the two: no trunk to stop a bolt (Session 30's thickets crowd the glades).
        .firstOrNull { p -> g.world.resolve(p, GameEngine.HERO_RADIUS).dist(p) < 0.01f && (0..20).none { k -> g.world.blocksProjectile(p + (b.pos - p) * (k / 20f)) } }?.let { b to it }
    }
    g.placeHero(spot.second)
    g.enemies.forEach { it.pos = Vec2(3f, 76f); it.stunTimer = 999f }
    return g to spot.first
  }

  @Test fun everyBasicAttackSmashesACrateInReachWhicheverWayTheHeroFaces() {
    for (c in HeroClass.entries) {
      val (g, b) = besideCrate(c, 1.7f)
      // One small step away from it, so the hero faces the other way.
      g.update(1 / 60f, (g.pos - b.pos).normalized(), attackHeld = false)
      assertTrue(g.useSkill(SkillSlot.ATTACK))
      g.idle(1)
      assertTrue("$c's swing breaks a crate behind it", b.broken)
      assertTrue("it bursts now", g.time - b.brokenAt < Breakable.BURST_SECONDS)
    }
  }

  @Test fun aVoidBoltSeeksACrateWhenNoFoeIsNear() {
    val (g, b) = besideCrate(HeroClass.WARLOCK, 4f)
    g.useSkill(SkillSlot.ATTACK)
    g.idle(40)
    assertTrue(b.broken || g.world.breakables.any { it.broken })
  }

  @Test fun dashesAndBlastsTakeCratesWithThem() {
    val blasts = mapOf(
      HeroClass.PALADIN to SkillSlot.DASH, HeroClass.WARLOCK to SkillSlot.SKILL_2, HeroClass.TEDDY_GUARDIAN to SkillSlot.DASH,
      HeroClass.WEASEL_SKIRMISHER to SkillSlot.DASH,
    )
    for ((c, slot) in blasts) {
      val (g, b) = besideCrate(c, 2.2f)
      g.update(1 / 60f, (b.pos - g.pos).normalized(), attackHeld = false)
      assertTrue("$c", g.useSkill(slot))
      g.idle(60)
      assertTrue("$c's $slot", b.broken)
    }
  }

  @Test fun cratesOutOfReachStand() {
    val (g, b) = besideCrate(HeroClass.PALADIN, 4.5f)
    g.useSkill(SkillSlot.ATTACK)
    g.idle(5)
    assertFalse(b.broken)
  }

  // ---------------------------------------------------------------- layouts

  @Test fun everyLayoutMovesTheWoodsAndTheCampsButNeverThePathsOrLandmarks() {
    val worlds = (1L..8L).map { World(layoutSeed = it) }
    val first = worlds.first()
    for (pick in listOf<(World) -> Any>({ it.layout.forest }, { it.layout.homes })) {
      assertEquals(8, worlds.map(pick).toSet().size)
    }
    for (w in worlds) {
      assertEquals(first.fixedNpcs, w.fixedNpcs)
      assertEquals(first.fixedObstacles, w.fixedObstacles)
      // Session 29: the paths belong to the hero's map, so the automap stays true.
      assertEquals(first.paths, w.paths)
      w.spawns.forEachIndexed { i, s ->
        val home = w.spawnHome(i)
        assertEquals("${s.type}", w.zoneAt(s.pos), w.zoneAt(home))
        assertFalse("${s.type} stands in a wall", w.isSolidAt(home))
        if (s.type.isBoss || s.type.alwaysNamed) assertEquals("${s.type} keeps its post", s.pos, home)
      }
      // The hedge is open at every trail that crosses it, and no tree grows on any path.
      assertTrue(w.paths.flatten().filter { kotlin.math.abs(it.y - w.fenHedgeY) < 1f }.all { p -> w.fenGaps.any { p.x in it } })
      for (p in w.paths.flatten().filterNot { w.inHubYard(it) }) {
        assertTrue("a tree on the path at $p", w.layout.forest.none { it.pos.dist(p) < it.radius + 0.9f })
      }
      // Whatever can be seen from Oakhaven's square is the same in every layout.
      assertTrue(w.layout.forest.none { it.pos.x < WildPaths.HOME_X && it.pos.y < WildPaths.HOME_Y })
    }
    for (z in ZoneDressing.LAYOUT_ZONES) {
      assertTrue("$z camps move", worlds.map { w -> w.spawns.indices.filter { w.zoneAt(w.spawns[it].pos) == z }.map { w.spawnHome(it) } }.toSet().size > 4)
    }
  }

  @Test fun theSameSeedGivesTheSameLayout() {
    val a = World(layoutSeed = 42)
    val b = World(layoutSeed = 9).also { it.redress(42) }
    assertEquals(a.layout.forest, b.layout.forest)
    assertEquals(a.layout.homes, b.layout.homes)
  }

  @Test fun aTripToTownLaysTheHollowOutAnewAndKeepsProgress() {
    val g = plainEngine(endgameHero(), seed = 5)
    val w = g.world
    g.placeHero(Vec2(29f, 20.5f))
    g.enemies.forEach { it.stunTimer = 9999f }
    g.idle(2)
    val woods = w.layout.forest
    val abbey = w.obstacles.filter { w.zoneAt(it.pos) == Zone.SUNKEN_CRYPTS }
    val rats = g.enemies.filter { it.type == EnemyType.BRIAR_RAT && !it.minion }.take(4)
    rats.forEach { r -> g.damageEnemy(r, com.example.froddom.engine.Hit(99999f, false), lifeOnHit = false) }
    val hurt = g.enemies.first { it.type == EnemyType.BRIAR_BOAR }.also { it.hp = 20f }
    w.breakables.filter { it.zone == Zone.BRIAR_HOLLOW }.take(3).forEach { g.breakOpen(it) }
    g.idle(60)
    // At the gate nothing changes yet: the Hollow is in plain view.
    g.placeHero(Vec2(20f, 20f))
    g.idle(5)
    assertEquals(woods, w.layout.forest)
    g.walk(w.heroSpawn)
    g.idle(2)
    assertNotEquals("back in the square, the next trip is laid out", woods, w.layout.forest)
    assertTrue("the slain stay slain", rats.none { it.alive })
    assertEquals("wounds stay", 20f, hurt.hp, 0.01f)
    assertEquals("smashed crates are not refilled", 3, w.breakables.count { it.zone == Zone.BRIAR_HOLLOW && it.broken })
    assertEquals("an area not visited is left alone", abbey, w.obstacles.filter { w.zoneAt(it.pos) == Zone.SUNKEN_CRYPTS })
    val second = w.layout.forest
    g.idle(60)
    assertEquals("and only once per trip", second, w.layout.forest)
  }

  @Test fun afterTripsAndResetsTheWardensKeyAndTheBossDoorStayWithinReach() {
    val g = plainEngine(endgameHero(level = 25), seed = 3)
    val w = g.world
    val warden = g.enemies.first { it.type == EnemyType.THORNHIDE_WARDEN }
    repeat(6) { trip ->
      if (trip % 2 == 0) {
        g.placeHero(Vec2(29f, 20.5f)); g.idle(1); g.placeHero(w.heroSpawn); g.idle(1)
      } else {
        g.placeHero(w.waystoneArrival(Waystone.OAKHAVEN))
        assertTrue(g.resetArea(com.example.froddom.domain.ResetArea.BRIAR))
      }
      assertReachable(
        w, w.heroSpawn,
        listOf("Seal Key warden" to warden.home, "Root-Den door" to w.lair(Lair.ROOT_DEN).returnPoint, "crypt door" to w.cryptReturn),
        "trip $trip",
      )
    }
  }
}
