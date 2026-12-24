package com.example.froddom

import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Rarity
import com.example.froddom.engine.AirMood
import com.example.froddom.engine.Atmosphere
import com.example.froddom.engine.FloatKind
import com.example.froddom.engine.FloatingText
import com.example.froddom.engine.Fx
import com.example.froddom.engine.FxKind
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hit
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.ScreenShake
import com.example.froddom.engine.SpriteAnimation
import com.example.froddom.engine.SpriteMotion
import com.example.froddom.engine.SpritePose
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.Zone
import com.example.froddom.ui.PortraitCrop
import com.example.froddom.ui.SpriteBank
import com.example.froddom.ui.SpriteId
import com.example.froddom.ui.SpriteManifest
import com.example.froddom.ui.lootPillarHeight
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 26: four-frame heroes, the three tiers of portal art and the renderer's procedural polish. */
class Session26Test {
  private val drawables = listOf("src/commonMain/composeResources/drawable", "shared/src/commonMain/composeResources/drawable")
    .map(::File).first { it.isDirectory }

  @Test fun everyHeroHasFourFramesOnDiskAndInTheManifest() {
    for (c in HeroClass.entries) {
      val id = SpriteId.of(c)
      assertTrue("$c runs and flinches in its own frames", id.hasRunAndHurt)
      val names = SpritePose.entries.map { id.frameName(it) }.toSet()
      assertEquals(4, names.size)
      for (n in names) {
        val m = SpriteManifest.frames.getValue(n)
        assertTrue("$n fits 192 px", maxOf(m.width, m.height) <= 192)
        assertTrue("$n is shipped", File(drawables, "$n.webp").isFile)
      }
    }
  }

  @Test fun waystonesArchesAndTownPortalsEachHaveTheirOwnSprite() {
    assertEquals(SpriteId.WAYSTONE, SpriteId.prop(NpcKind.WAYSTONE))
    assertEquals(setOf("sprite_waystone_portal"), SpritePose.entries.map { SpriteId.STONE_PORTAL.frameName(it) }.toSet())
    assertEquals(setOf("sprite_town_portal"), SpritePose.entries.map { SpriteId.TOWN_PORTAL.frameName(it) }.toSet())
    val town = SpriteManifest.frames.getValue("sprite_town_portal")
    assertTrue("the vortex is at most 160 px", maxOf(town.width, town.height) <= 160)
    assertTrue("and stands smaller than the arch", SpriteId.TOWN_PORTAL.heightTiles < SpriteId.STONE_PORTAL.heightTiles)
    // Nothing unlisted is shipped, and nothing listed is missing.
    assertEquals(SpriteManifest.frames.keys + SpriteBank.GROUND, drawables.listFiles()!!.filter { it.extension == "webp" }.map { it.nameWithoutExtension }.toSet())
  }

  @Test fun portraitsFrameTheFaceNotTheFeet() {
    for (c in HeroClass.entries) {
      val p = PortraitCrop.of(c)
      val topOfBody = p.feetY - p.bodyFraction
      assertTrue("$c: head starts inside the badge", topOfBody in 0f..0.3f)
      assertTrue("$c: feet are cropped away", p.feetY > 1.3f)
    }
  }

  @Test fun theStrideLeansThreeToFiveDegreesAndSpringsOnTheRunFrame() {
    val frames = (0 until 120).map { SpriteAnimation.frame(SpriteMotion(time = it / 120f, moving = true, facingRight = true, runFrames = true)) }
    assertTrue(frames.all { it.tiltDeg in 2.99f..5.01f })
    assertTrue(frames.maxOf { it.tiltDeg } - frames.minOf { it.tiltDeg } > 1.5f)
    val run = frames.filter { it.pose == SpritePose.RUN }.minOf { it.offsetY }
    val idle = frames.filter { it.pose == SpritePose.IDLE }.minOf { it.offsetY }
    assertTrue("the run frame springs higher", run < idle && idle < 0f)
    assertTrue("a subtle bounce", run >= -SpriteAnimation.RUN_HOP - 1e-4f)
    val hurt = SpriteAnimation.frame(SpriteMotion(0f, moving = true, facingRight = true, runFrames = true, hurt = true))
    assertTrue("a flinch rocks back", hurt.tiltDeg < 0f)
  }

  private fun motes(z: Zone, time: Float): List<Triple<Float, Float, Float>> = buildList {
    Atmosphere.forEachMote(Atmosphere.moodOf(z), 20f, 10f, 47f, 22.5f, time) { _, x, y, glow -> add(Triple(x, y, glow)) }
  }

  @Test fun motesAreFewDeterministicAndDriftWithoutPopping() {
    assertEquals(AirMood.NONE, Atmosphere.moodOf(Zone.SHATTERED_RIFT))
    assertTrue(motes(Zone.KINGS_HIGHROAD, 3f).isEmpty())
    for (z in listOf(Zone.BRIAR_HOLLOW, Zone.SUNKEN_CRYPTS, Zone.COPPERMILL_FOUNDRY)) {
      assertEquals(motes(z, 5f), motes(z, 5f))
      for (i in 0 until 60) {
        val m = motes(z, i * 0.7f)
        assertTrue("$z shows some motes, cheaply: ${m.size}", m.size in 5..100)
        assertTrue(m.all { it.third in 0f..1f })
      }
      // Frame to frame, a mote that is bright enough to see never jumps.
      val mood = Atmosphere.moodOf(z)
      for (cell in 0 until 200) {
        val h = Atmosphere.hash(cell, cell * 7)
        val kind = Atmosphere.kindAt(mood, h) ?: continue
        for (i in 0 until 600) {
          val t = i / 60f
          if (Atmosphere.glow(kind, h, t) < 0.15f) continue
          val dx = Atmosphere.moteX(kind, cell, h, t + 1 / 60f) - Atmosphere.moteX(kind, cell, h, t)
          val dy = Atmosphere.moteY(kind, 0, h, t + 1 / 60f) - Atmosphere.moteY(kind, 0, h, t)
          assertTrue("$kind jumped ($dx, $dy)", abs(dx) < 0.05f && abs(dy) < 0.05f)
        }
      }
    }
  }

  @Test fun theScreenShakesALittleOnCritsAndMoreOnNearbyBossSlams() {
    val here = Vec2(10f, 10f)
    fun crit(age: Float) = FloatingText("9!", here, FloatKind.CRIT).also { it.age = age }
    fun slam(r: Float, at: Vec2 = here, age: Float = 0f) = Fx(FxKind.BOSS_SLAM, at, 0f, r, 0.5f).also { it.age = age }
    assertEquals(0f, ScreenShake.strength(here, emptyList(), listOf(FloatingText("9", here, FloatKind.DAMAGE))), 0f)
    val c = ScreenShake.strength(here, emptyList(), listOf(crit(0f)))
    assertEquals(ScreenShake.CRIT_TILES, c, 1e-5f)
    assertEquals("a flurry of crits never adds up", c, ScreenShake.strength(here, emptyList(), List(9) { crit(0f) }), 1e-5f)
    assertEquals(0f, ScreenShake.strength(here, emptyList(), listOf(crit(ScreenShake.CRIT_TIME))), 0f)
    val s = ScreenShake.strength(here, listOf(slam(3.2f)), emptyList())
    assertTrue(s > c && s <= 0.15f)
    assertEquals("a gargoyle's swipe doesn't count", 0f, ScreenShake.strength(here, listOf(slam(1.2f)), emptyList()), 0f)
    assertTrue("a far slam is fainter", ScreenShake.strength(here, listOf(slam(3.2f, Vec2(18f, 10f))), emptyList()) < s)
    assertEquals(0f, ScreenShake.strength(here, listOf(slam(3.2f, age = ScreenShake.SLAM_TIME)), emptyList()), 0f)
    for (i in 0 until 100) assertTrue(ScreenShake.offset(i / 60f, s).length <= s * 1.5f)
  }

  @Test fun onlyRareSetAndRelicGearRaisesAPillar() {
    assertEquals(setOf(Rarity.RARE, Rarity.RELIC, Rarity.SET), Rarity.entries.filter { lootPillarHeight(it) > 0f }.toSet())
    assertTrue(lootPillarHeight(Rarity.RELIC) > lootPillarHeight(Rarity.RARE))
  }

  @Test fun directHitsLeaveAnImpactButVenomTicksDoNot() {
    val g = GameEngine(HeroState(HeroProfile("Cat", HeroClass.PALADIN)), seed = 4L)
    val e = g.enemies.first { it.alive }
    g.placeHero(e.pos + Vec2(-1.5f, 0f))
    g.damageEnemy(e, Hit(1f, false), lifeOnHit = false, venom = true)
    assertTrue(e.impactAt < 0f)
    g.damageEnemy(e, Hit(1f, true), lifeOnHit = false)
    assertEquals(g.time, e.impactAt, 0f)
    assertTrue(e.impactCrit)
    assertTrue("struck from the west", abs(e.impactAngle) < PI / 4)
  }
}
