package com.example.froddom

import com.example.froddom.engine.BladeView
import com.example.froddom.engine.TrackKind
import com.example.froddom.engine.TrackTrap
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.ui.BLADE_TILE
import com.example.froddom.ui.SpriteManifest
import com.example.froddom.ui.spriteOf
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 108: a pendulum's blade lies in the plane it swings in: its arm points back to the pivot and one of its sharp ends leads, out and back. */
class Session108Test {
  private val blades = World(3).tracks.filter { it.kind == TrackKind.SUN_PENDULUM }
  private val pivot = Vec2(0f, -TrackTrap.PIVOT)

  /** The clock at [part] of a swing there (0 to 0.5) and back (0.5 to 1). */
  private fun TrackTrap.clock(part: Float) = period * (4f + part) - offset
  private fun blade(from: Vec2, to: Vec2) = TrackTrap(TrackKind.SUN_PENDULUM, from, to, 30)
  private val across = blade(Vec2(0f, 0f), Vec2(2.5f, 0f))
  private val upDown = blade(Vec2(0f, 0f), Vec2(0f, 2.5f))

  @Test fun bothWaysOfSwingingAreInTheWorld() {
    assertTrue(blades.any { it.oblique })
    assertTrue(blades.any { !it.oblique })
  }

  @Test fun overABridgeItSwingsAlongItsBeamRoundTheSameMiddle() {
    val beam = (upDown.posts[1] - upDown.posts[0]).normalized()
    assertTrue(upDown.dir.dist(beam) < 1e-3f)
    assertEquals("the same swing", 2.5f, upDown.length, 0f)
    assertEquals("at the same pace", across.period, upDown.period, 0f)
    assertTrue(upDown.center.dist(Vec2(0f, 1.25f)) < 1e-3f)
    assertTrue("its arch stands where it stood", upDown.posts[0].dist(Vec2(-1.1f, -0.75f)) < 1e-3f && upDown.posts[1].dist(Vec2(1.1f, 3.25f)) < 1e-3f)
    for (t in blades.filter { it.oblique }) for (x in listOf(-0.3f, 0.3f)) {
      val way = t.throwFrom(t.center + Vec2(x, 0f))
      assertTrue("thrown along the bridge, to their own side", way.y == 0f && way.x * x > 0f)
    }
  }

  @Test fun theBladeHangsFromItsPivotAllThroughTheSwing() {
    for (t in blades) for (k in 0 until 40) {
      val s = t.swingAt(t.clock(k / 40f))
      val arm = s.ring - pivot
      assertTrue("under its pivot at $k", arm.y > 0.3f)
      if (!s.oblique) {
        assertEquals("a stiff arm", t.chain, arm.length, 1e-3f)
        val turn = s.turnOf(BladeView.SIDE) * PI.toFloat() / 180f
        // The painted blade hangs straight down; turned clockwise it points along its chain.
        assertTrue("in line with its chain at $k", Vec2(-sin(turn), cos(turn)).dist(arm.normalized()) < 1e-3f)
      }
    }
  }

  @Test fun leftCentreRightAndBack() {
    val (left, centre, right, back) = listOf(0f, 0.25f, 0.5f, 0.75f).map { across.swingAt(across.clock(it)) }
    assertTrue("out to the left, its left end up", left.ring.x < -0.6f && left.turnOf(BladeView.SIDE) > 25f)
    assertTrue("out to the right, its right end up", right.ring.x > 0.6f && right.turnOf(BladeView.SIDE) < -25f)
    for (s in listOf(centre, back)) { assertEquals(0f, s.ring.x, 0.01f); assertEquals(0f, s.turnOf(BladeView.SIDE), 0.5f) }
    for (s in listOf(left, centre, right, back)) { assertEquals(1f, s.share(BladeView.SIDE), 0f); assertEquals(1f, s.size, 0f) }
  }

  @Test fun awayBottomTowardAndBack() {
    val order = listOf(0f to BladeView.AWAY, 0.25f to BladeView.BOTTOM, 0.5f to BladeView.TOWARD, 0.75f to BladeView.BOTTOM, 1f to BladeView.AWAY)
    for ((part, view) in order) upDown.swingAt(upDown.clock(part)).let {
      assertEquals("$part", 1f, it.share(view), 1e-3f)
      assertEquals("as it was painted at $part", 0f, it.turnOf(view), 1f)
    }
    val (away, bottom, toward) = listOf(0f, 0.25f, 0.5f).map { upDown.swingAt(upDown.clock(it)) }
    assertTrue("its chain drawn out as it comes", (away.ring - pivot).length < 0.8f && bottom.ring.dist(pivot) in 1.2f..1.35f && toward.ring.dist(pivot) > 1.6f)
    assertTrue("from the upper left down to the right", away.ring.x < -0.2f && toward.ring.x > 0.2f)
    assertTrue(away.size < bottom.size && bottom.size < toward.size)
  }

  /** The views are painted coming down to the left: mirrored exactly where the blade comes down to the right. */
  @Test fun theOtherDiagonalIsTheMirrorImage() {
    val other = blade(upDown.center + Vec2(0f, 1.25f), upDown.center - Vec2(0f, 1.25f))
    assertTrue(upDown.swingAt(0f).mirrored)
    assertFalse(other.swingAt(0f).mirrored)
    for (k in 0 until 20) {
      val s = upDown.swingAt(upDown.clock(k / 20f))
      val o = other.swingAt(other.clock(k / 20f + 0.5f))
      assertTrue("$k", Vec2(-s.ring.x, s.ring.y).dist(o.ring) < 0.01f && abs(s.near - o.near) < 0.01f)
      for (v in BladeView.entries) assertEquals(s.turnOf(v), o.turnOf(v), 0.5f)
    }
    for (t in blades.filter { it.oblique }) assertEquals(t.posts.maxBy { it.y }.x > t.center.x, t.swingAt(0f).mirrored)
  }

  @Test fun oneViewPassesSmoothlyIntoTheNext() {
    for (t in listOf(across, upDown)) {
      var last = t.swingAt(t.clock(0f))
      val both = (0 until 200).count { k -> BladeView.entries.count { v -> t.swingAt(t.clock(k / 200f)).share(v) > 0f } > 1 }
      assertTrue("never two blades for long: $both", both <= 20)
      for (k in 1..200) {
        val s = t.swingAt(t.clock(k / 200f))
        assertEquals(1f, BladeView.entries.sumOf { s.share(it).toDouble() }.toFloat(), 1e-4f)
        assertTrue("one of them is solid at $k", BladeView.entries.any { s.share(it) >= 0.5f })
        for (v in BladeView.entries) {
          assertTrue("$v jumps at $k", abs(s.share(v) - last.share(v)) < 0.5f)
          assertTrue("$v spins at $k", abs(s.turnOf(v) - last.turnOf(v)) < 2f)
        }
        val leans = BladeView.entries.filter { s.share(it) > 0f }.map { s.turnOf(it) + it.tilt }
        assertTrue("both lean alike at $k", leans.max() - leans.min() < 0.01f)
        assertTrue("the blade jumps at $k", s.ring.dist(last.ring) < 0.06f)
        last = s
      }
    }
  }

  @Test fun theBladeHangsRightOverWhatItStrikes() {
    for (t in blades) for (k in 0 until 40) {
      val at = t.clock(k / 40f)
      val body = t.posAt(at) - t.center
      val s = t.swingAt(at)
      // Its edge, an arm's length down the line of its chain, is over the middle of the body that strikes.
      val edge = pivot + (s.ring - pivot) * (TrackTrap.ARM / t.chain)
      assertEquals(body.x, edge.x, 1e-3f)
      assertTrue("${body.y - edge.y} over the floor", body.y - edge.y in 0.05f..0.4f)
    }
  }

  @Test fun theFourViewsAreCutToOneScaleAndReachTheFloor() {
    val frames = BladeView.entries.associateWith { SpriteManifest.frames.getValue(spriteOf(it).base) }
    for ((view, f) in frames) {
      assertTrue(File("src/commonMain/composeResources/drawable/${spriteOf(view).base}.webp").exists())
      assertEquals("$view, ring to edge", TrackTrap.ARM, (if (view == BladeView.SIDE) across else upDown).chain + (f.height - f.anchorY) / BLADE_TILE, 0.12f)
      assertTrue("$view's ring is at its top", f.anchorY in 15f..35f)
      assertEquals("$view is a tile and a half wide", 1.5f, f.width / BLADE_TILE, 0.12f)
    }
  }
}
