package com.example.froddom.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.froddom.engine.SpriteFrame
import com.example.froddom.engine.SpritePose
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Session 79: the south faces of every dungeon's stone walls, in hand-inked brick (`ground_wall_bricks`, tools/make_wall_bricks.py: cut from the sheet the
 * lantern alcove was painted on), tinted for each place, and the straight-on lantern alcoves let into them with the light they throw.
 */
internal object WallBricks {
  const val TEXTURE = "ground_wall_bricks"
  /** The texture: this many tiles across and down, at [PX] a tile. */
  private const val ACROSS = 8
  private const val DOWN = 4
  private const val PX = 96

  /** Tile ([ix], [iy])'s share of the brickwork, on whole pixels so no hairline shows between two tiles; false until it has loaded. */
  fun draw(scope: DrawScope, ix: Int, iy: Int, tl: Offset, u: Float, tint: ColorFilter): Boolean {
    val img = SpriteBank.images[TEXTURE] ?: return false
    val x = tl.x.roundToInt()
    val y = tl.y.roundToInt()
    scope.drawImage(
      img, IntOffset(ix.mod(ACROSS) * PX, iy.mod(DOWN) * PX), IntSize(PX, PX), IntOffset(x, y),
      IntSize((tl.x + u).roundToInt() - x, (tl.y + u).roundToInt() - y), colorFilter = tint, filterQuality = FilterQuality.Medium,
    )
    return true
  }

  fun tint(c: Color): ColorFilter = ColorFilter.tint(c, BlendMode.Modulate)
}

/** Act I's dungeons, whose walls face the floor with [FACE_ROWS] tiles of brick (the Highroad has its hedges, the caverns their own tall walls). */
internal fun brickTint(zone: Zone): ColorFilter? = when (zone) {
  Zone.SUNKEN_CRYPTS, Zone.ABBEY_CELLAR, Zone.HIGHROAD_CELLAR -> CryptBrick
  Zone.OSSUARY_SANCTUM -> SanctumBrick
  Zone.ROOT_DEN, Zone.BRIAR_CELLAR -> DenBrick
  Zone.COPPERMILL_FOUNDRY, Zone.FOREMANS_WORKS, Zone.FOUNDRY_CELLAR -> FoundryBrick
  else -> null
}
private val CryptBrick = WallBricks.tint(Color(0xFFA9A4B0))
private val SanctumBrick = WallBricks.tint(Color(0xFFBDB3A6))
private val DenBrick = WallBricks.tint(Color(0xFFA08870))
private val FoundryBrick = WallBricks.tint(Color(0xFFC08A70))

internal const val FACE_ROWS = 2

/** Which row of a wall's face tile ([ix], [iy]) is: 1 at the floor, up to [FACE_ROWS]; 0 = no face (floor, or the dark rock behind). */
internal fun faceRow(world: World, ix: Int, iy: Int): Int {
  if (!world.isSolidTile(ix, iy)) return 0
  for (row in 1..FACE_ROWS) if (!world.isSolidTile(ix, iy + row)) return if (world.gateAt(ix, iy + row) == null) row else 0
  return 0
}

/** One tile of such a wall: brick, shaded towards its foot, under a worn capstone where the dark rock begins. */
internal fun DrawScope.drawBrickFace(ix: Int, iy: Int, row: Int, top: Boolean, tl: Offset, u: Float, tint: ColorFilter, cap: Color): Boolean {
  if (!WallBricks.draw(this, ix, iy, tl, u, tint)) return false
  if (row == 1) {
    for (k in 1..4) drawRect(FootShade, tl + Offset(0f, u * (1f - 0.09f * k)), Size(u + 1f, u * 0.09f * k + 1f))
  }
  if (top) {
    drawRect(cap, tl, Size(u + 1f, u * 0.13f))
    drawRect(CapLight, tl, Size(u + 1f, u * 0.045f))
    drawRect(CapShade, tl + Offset(0f, u * 0.13f), Size(u + 1f, u * 0.05f))
    drawRect(CapShade, tl + Offset(0f, u * 0.13f), Size(u + 1f, u * 0.12f))
  }
  return true
}
private val FootShade = Color(0x2C06040A)
private val CapLight = Color(0x38FFF0D0)
private val CapShade = Color(0x66060408)

/**
 * The foot of the lantern alcove let into the Act I dungeon wall over face tile ([ix], [iy]), or null: one in every second gap between two braziers (which
 * stand at every fourth tile, `World.torches`), wherever the wall runs straight and full height behind it and nothing stands before it.
 */
internal fun alcoveFoot(world: World, ix: Int, iy: Int): Vec2? {
  if ((ix - World.BRIAR_WIDTH.toInt() + iy) % 8 != 2) return null
  for (x in ix - 1..ix + 1) if (faceRow(world, x, iy) != 1 || faceRow(world, x, iy - 1) != 2) return null
  val foot = Vec2(ix + 0.5f, iy + 1f)
  if (world.npcs.any { it.pos.x in foot.x - 2f..foot.x + 2f && it.pos.y in foot.y - 1f..foot.y + 2.4f }) return null
  return foot
}

/** Every alcove of the Act I dungeon in view. */
private inline fun DrawScope.forAlcoves(world: World, zone: Zone, cam: Camera, action: (Vec2) -> Unit) {
  if (brickTint(zone) == null) return
  val halfW = cam.width / cam.unit / 2f + 3f
  val halfH = cam.height / cam.unit / 2f + 3f
  for (iy in floor(cam.center.y - halfH).toInt()..floor(cam.center.y + halfH).toInt()) for (ix in floor(cam.center.x - halfW).toInt()..floor(cam.center.x + halfW).toInt()) {
    if (ix < World.BRIAR_WIDTH.toInt() || brickTint(world.zoneAt(Vec2(ix + 0.5f, iy + 0.5f))) == null) continue
    alcoveFoot(world, ix, iy)?.let(action)
  }
}

/** Their light on the bricks about them (kept off the floor's own shade), their light on the flags, then the stone itself. */
internal fun DrawScope.drawDungeonAlcoves(world: World, zone: Zone, cam: Camera, time: Float) = forAlcoves(world, zone, cam) { foot ->
  val u = cam.unit
  val c = cam.s(foot)
  val f = 1f + 0.05f * sin(time * 5.3f + foot.x) + 0.03f * sin(time * 11.7f + foot.x * 2f)
  clipRect(c.x - u * 3f, c.y - u * FACE_ROWS, c.x + u * 3f, c.y) { drawGlowOval(c - Offset(0f, u * 0.95f), u * 2.6f * f, u * 1.9f * f, AlcoveLight, 0.42f) }
  drawGlowOval(c + Offset(0f, u * 0.35f), u * 1.9f * f, u * 0.95f * f, AlcoveLight, 0.26f)
  drawAlcove(c - Offset(0f, u * 0.1f), u, ALCOVE_LOW)
}

/** And its warmth through the crypts' gloom, over everything. */
internal fun DrawScope.drawAlcoveHalos(world: World, zone: Zone, cam: Camera, time: Float) = forAlcoves(world, zone, cam) { foot ->
  val u = cam.unit
  drawGlowOval(cam.s(foot) - Offset(0f, u * 0.85f), u * 1.7f, u * 1.35f, AlcoveLight, 0.2f + 0.02f * sin(time * 5.3f + foot.x), BlendMode.Plus)
  drawLanternFlame(cam.s(foot) - Offset(0f, u * 0.1f), u, ALCOVE_LOW, time, foot.x)
}

/** The flame in the glass, over the gloom that would grey it: a small bright heart in a wider glow that fills the niche. [foot] is the alcove's sill. */
internal fun DrawScope.drawLanternFlame(foot: Offset, u: Float, sizeMul: Float, time: Float, seed: Float) {
  val f = 1f + 0.08f * sin(time * 7.1f + seed) + 0.05f * sin(time * 13.3f + seed * 2f)
  val at = foot - Offset(0f, u * 0.68f * sizeMul)
  drawGlowOval(at, u * 0.62f * f, u * 0.8f * f, AlcoveLight, 0.42f, BlendMode.Plus)
  drawGlowOval(at, u * 0.2f * f, u * 0.26f * f, Color(0xFFFFE3A8), 0.75f, BlendMode.Plus)
}

/** The alcove itself, [sizeMul] of its height in the caverns' tall walls; its sill at [foot]. */
internal fun DrawScope.drawAlcove(foot: Offset, u: Float, sizeMul: Float = 1f) {
  drawSprite(SpriteId.WALL_LANTERN, SpriteFrame(SpritePose.IDLE, facingRight = true), foot, u, sizeMul)
}
private const val ALCOVE_LOW = 0.86f
internal val AlcoveLight = Color(0xFFFFB45A)
