package com.example.froddom.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.froddom.engine.Area
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Session 86: which squares of ground a view needs. The ground is one great picture at the screen's own scale, cut into squares [SIDE] pixels wide that
 * start at the world's corner, so a square is laid down pixel for pixel: never scaled, never blurred, and never parted from its neighbours by a seam.
 */
internal class GroundGrid(area: Area, private val unit: Float, width: Float, height: Float, center: Vec2) {
  /** Where the world's corner lies on the screen, on a whole pixel. */
  val left: Int = (width / 2.0 - center.x.toDouble() * unit).roundToInt()
  val top: Int = (height / 2.0 - center.y.toDouble() * unit).roundToInt()
  private val w = width
  private val h = height
  private val cols = square(area.left * unit.toDouble())..square(area.right * unit.toDouble() - 1)
  private val rows = square(area.top * unit.toDouble())..square(area.bottom * unit.toDouble() - 1)

  /** The squares of the area within [ahead] pixels of the view, as [id]s. */
  fun squares(ahead: Int = 0): List<Int> = buildList {
    for (cy in maxOf(rows.first, square(-top - ahead.toDouble()))..minOf(rows.last, square(h - top + ahead - 1.0))) {
      for (cx in maxOf(cols.first, square(-left - ahead.toDouble()))..minOf(cols.last, square(w - left + ahead - 1.0))) add(id(cx, cy))
    }
  }

  fun at(id: Int) = IntOffset(left + col(id) * SIDE, top + row(id) * SIDE)

  /** The view's middle as it is once the ground lies on whole pixels: at most half a pixel from the camera's own. */
  val center: Vec2 get() = Vec2(((w / 2.0 - left) / unit).toFloat(), ((h / 2.0 - top) / unit).toFloat())

  companion object {
    const val SIDE = 512
    private const val COLS = 4096
    fun id(cx: Int, cy: Int) = cy * COLS + cx
    fun col(id: Int) = id % COLS
    fun row(id: Int) = id / COLS
    private fun square(px: Double) = floor(px / SIDE).toInt()
    /** The middle of square [id], in tiles. */
    fun middle(id: Int, unit: Float) = Vec2(((col(id) + 0.5) * SIDE / unit).toFloat(), ((row(id) + 0.5) * SIDE / unit).toFloat())
  }
}

/** Session 86: the squares already painted, and which to paint next. A [T] is a picture (anything at all in a test). */
internal class GroundSquares<T : Any> {
  /** In the order last wanted. */
  private val done = LinkedHashMap<Int, T>()
  val size get() = done.size

  /**
   * Paints what [grid]'s view still lacks, [A_FRAME] squares at most, or, when it lacks nothing, one square that will soon be wanted. Returns the squares
   * in view, or null while some are still missing.
   */
  fun ready(grid: GroundGrid, paint: (Int) -> T): List<Pair<Int, T>>? {
    val seen = grid.squares()
    val near = grid.squares(AHEAD)
    val missing = seen.filter { it !in done }
    for (id in missing.take(A_FRAME)) done[id] = paint(id)
    if (missing.isEmpty()) near.firstOrNull { it !in done }?.let { done[it] = paint(it) }
    for (id in near) done.remove(id)?.let { done[id] = it }
    // Only ever squares out of reach: dropping one that is near would have it painted again on the next frame, and so on for ever.
    while (done.size > near.size + SPARE) done.remove(done.keys.first())
    return if (missing.size > A_FRAME) null else seen.map { it to done.getValue(it) }
  }

  fun clear() = done.clear()

  companion object {
    const val A_FRAME = 3
    /** Squares this near the view (pixels) are painted before they are needed. */
    const val AHEAD = 192
    /** How many farther off are kept (a megabyte each), for a hero who turns back. */
    const val SPARE = 4
  }
}

/**
 * Session 86: the campaign's own ground (grass, trails, cobbles, flagstones, cavern floors, canals, walls' faces, the citadels' masonry), painted once, a
 * square at a time, and laid down as pictures from then on, as [OrganicGround] does for Visions and Rifts. The painting itself is [paintGround], the
 * same strokes that used to be drawn anew each frame. Nothing that moves, glows or flickers is in it.
 *
 * Everything the ground depends on is in the [Key]: a gate closing, the canal draining, another region or a resized window starts it afresh.
 */
internal object CampaignGround {
  private data class Key(val world: World, val area: Area, val unit: Float, val version: Int, val bricks: Boolean)

  private var key: Key? = null
  private val squares = GroundSquares<ImageBitmap>()
  private val brush = CanvasDrawScope()

  fun draw(scope: DrawScope, world: World, cam: Camera) {
    val area = world.areaAt(cam.center)
    val now = Key(world, area, cam.unit, world.groundVersion, WallBricks.TEXTURE in SpriteBank.images)
    if (now != key) {
      key = now
      squares.clear()
    }
    val grid = GroundGrid(area, cam.unit, scope.size.width, scope.size.height, cam.center)
    val ready = squares.ready(grid) { paint(scope, world, area, cam.unit, it) }
    if (ready == null) {
      // A whole new view, not all painted yet: this frame's ground is drawn stroke by stroke, exactly where the squares will lie. Never a hole.
      val still = cam.center
      cam.center = grid.center
      scope.paintGround(world, cam, area)
      cam.center = still
      return
    }
    for ((id, square) in ready) scope.drawImage(square, Corner, Whole, grid.at(id), Whole, filterQuality = FilterQuality.None)
  }

  /** Lets go of every square (the camera is over a Rift or a Vision). */
  fun release() {
    key = null
    squares.clear()
  }

  private fun paint(scope: DrawScope, world: World, area: Area, unit: Float, id: Int): ImageBitmap {
    val out = ImageBitmap(GroundGrid.SIDE, GroundGrid.SIDE)
    val side = GroundGrid.SIDE.toFloat()
    val cam = Camera()
    cam.center = GroundGrid.middle(id, unit)
    cam.unit = unit
    cam.width = side
    cam.height = side
    brush.draw(scope, scope.layoutDirection, Canvas(out), Size(side, side)) { paintGround(world, cam, area) }
    out.settle()
    return out
  }

  private val Corner = IntOffset.Zero
  private val Whole = IntSize(GroundGrid.SIDE, GroundGrid.SIDE)
}
