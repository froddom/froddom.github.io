package com.example.froddom

import com.example.froddom.engine.TrackKind
import com.example.froddom.engine.TrackTrap
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.ui.BLADE_TILE
import com.example.froddom.ui.SpriteId
import com.example.froddom.ui.SpriteManifest
import java.io.File
import kotlin.math.abs
import kotlin.math.atan2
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
        assertTrue("in line with its chain at $k", s.down.dist(arm.normalized()) < 1e-3f)
        assertTrue("turned, neither bent nor mirrored", s.across.dist(Vec2(s.down.y, -s.down.x)) < 1e-3f)
      }
    }
  }

  @Test fun leftCentreRightAndBack() {
    val (left, centre, right, back) = listOf(0f, 0.25f, 0.5f, 0.75f).map { across.swingAt(across.clock(it)) }
    assertTrue("out to the left, its left end up", left.ring.x < -0.6f && left.across.y > 0.4f)
    assertTrue("out to the right, its right end up", right.ring.x > 0.6f && right.across.y < -0.4f)
    for (s in listOf(centre, back)) { assertEquals(0f, s.ring.x, 0.01f); assertTrue(s.across.dist(Vec2(1f, 0f)) < 0.01f) }
    for (s in listOf(left, centre, right, back)) assertEquals(1f, s.size, 0f)
  }

  @Test fun awayBottomTowardAndBack() {
    val (away, bottom, toward, back) = listOf(0f, 0.25f, 0.5f, 0.75f).map { upDown.swingAt(upDown.clock(it)) }
    assertTrue("its chain drawn out as it comes", (away.ring - pivot).length < 0.8f && bottom.ring.dist(pivot) in 1.2f..1.35f && toward.ring.dist(pivot) > 1.6f)
    assertTrue("from the upper left down to the right", away.ring.x < -0.2f && toward.ring.x > 0.2f)
    assertTrue(away.size < bottom.size && bottom.size < toward.size)
    assertTrue("the same going back", bottom.across.dist(back.across) < 0.02f && bottom.down.dist(back.down) < 0.02f)
    assertTrue("hanging, its arm is straight down", bottom.down.dist(Vec2(0f, 1f)) < 0.02f)
  }

  /** Its near tip leads down the beam, and on the way back its far one: never its flat. */
  @Test fun overABridgeTheBladeLiesAlongItsBeam() {
    val beam = Math.toDegrees(atan2(upDown.dir.y, upDown.dir.x).toDouble())
    for (k in 0 until 40) {
      val s = upDown.swingAt(upDown.clock(k / 40f))
      val lies = Math.toDegrees(atan2(s.tips.y, s.tips.x).toDouble())
      assertTrue("$lies against the beam's $beam at $k", abs(lies - beam) < 20.0)
      assertTrue("its ring and collar keep their shape at $k", s.down.length in 0.7f..1.3f)
      assertTrue("a blade, not a line, at $k", abs(s.across.x * s.down.y - s.across.y * s.down.x) > 0.4f)
    }
  }

  @Test fun theOtherDiagonalIsTheMirrorImage() {
    val other = blade(upDown.center + Vec2(0f, 1.25f), upDown.center - Vec2(0f, 1.25f))
    fun Vec2.flipped() = Vec2(-x, y)
    for (k in 0 until 20) {
      val s = upDown.swingAt(upDown.clock(k / 20f))
      val o = other.swingAt(other.clock(k / 20f + 0.5f))
      assertTrue("painted coming down to the left, so mirrored to the right", s.across.x < 0f && o.across.x > 0f)
      assertTrue("$k", s.ring.flipped().dist(o.ring) < 0.01f && s.down.flipped().dist(o.down) < 0.01f && s.tips.flipped().dist(o.tips) < 0.01f)
      assertEquals(s.near, o.near, 0.01f)
    }
  }

  @Test fun nothingOfItJumps() {
    for (t in listOf(across, upDown)) {
      var last = t.swingAt(t.clock(0f))
      for (k in 1..200) {
        val s = t.swingAt(t.clock(k / 200f))
        assertTrue("$k", s.ring.dist(last.ring) < 0.06f && s.across.dist(last.across) < 0.04f && s.down.dist(last.down) < 0.04f)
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

  @Test fun bothPicturesAreCutToOneScaleAndReachTheFloor() {
    for ((id, t) in listOf(SpriteId.PENDULUM_SIDE to across, SpriteId.PENDULUM_DEPTH to upDown)) {
      val f = SpriteManifest.frames.getValue(id.base)
      assertTrue(File("src/commonMain/composeResources/drawable/${id.base}.webp").exists())
      assertEquals("$id, ring to edge", TrackTrap.ARM, t.chain + (f.height - f.anchorY) / BLADE_TILE, 0.12f)
      assertTrue("$id's ring is at its top", f.anchorY in 15f..35f)
      assertEquals("$id is a tile and a half wide", 1.5f, f.width / BLADE_TILE, 0.12f)
    }
  }
}
