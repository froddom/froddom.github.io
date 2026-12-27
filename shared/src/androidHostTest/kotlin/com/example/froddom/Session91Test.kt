package com.example.froddom

import androidx.compose.ui.geometry.Size
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.ui.Camera
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 91: the camera stands closer on an upright screen, and exactly where it stood on any other. */
class Session91Test {
  private val town = Vec2(14f, 20f)

  private fun camera(w: Float, h: Float) = Camera().also { it.follow(town, World(), Size(w, h), 0f) }

  @Test fun landscapeAndSquareViewsAreExactlyAsTheyWere() {
    val views = listOf(
      640f to 360f, 844f to 340f, 844f to 390f, 1024f to 768f, 1280f to 720f, 1920f to 1080f, 2400f to 1080f, 2532f to 1020f, 3200f to 900f, 800f to 800f, 801f to 800f,
    )
    for ((w, h) in views) assertEquals("$w x $h", minOf(w / 27f, h / 12.5f), camera(w, h).unit, 0f)
  }

  @Test fun anUprightPhoneSeesTheWorldCloser() {
    // With the browser's bars and without them, in CSS pixels and in a phone's own.
    for ((w, h) in listOf(360f to 800f, 1080f to 2400f, 412f to 915f, 390f to 844f, 390f to 664f, 360f to 640f)) {
      val zoom = camera(w, h).unit / (w / 27f)
      assertTrue("$w x $h: $zoom", zoom in 1.55f..1.65f)
    }
    val cam = camera(360f, 800f)
    assertEquals(21.7f, cam.unit, 0.05f)
    assertEquals(16.6f, cam.width / cam.unit, 0.05f)
  }

  @Test fun theZoomGrowsWithTheAspectAndNeverJumps() {
    assertEquals(1f, Camera.uprightZoom(1f), 0f)
    var last = 1f
    for (i in 0..400) {
      val z = Camera.uprightZoom(1f + i * 0.005f)
      assertTrue("at ${1f + i * 0.005f}: $last -> $z", z >= last && z - last < 0.006f)
      last = z
    }
    assertEquals(1.65f, last, 1e-4f)
    assertEquals(camera(800f, 800f).unit, camera(799f, 800f).unit, 0.1f)
  }

  @Test fun aTapStillLandsOnTheTileItTouches() {
    val cam = camera(360f, 800f)
    val at = cam.s(Vec2(16f, 21f))
    val back = cam.toWorld(at.x, at.y)
    assertEquals(16f, back.x, 1e-3f)
    assertEquals(21f, back.y, 1e-3f)
  }
}
