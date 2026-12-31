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

/**
 * Session 86: which squares of ground a view needs. The ground is one great picture at the screen's own scale, cut into squares [sideFor] pixels wide that
 * start at the world's corner ([left], [top] on the screen: the camera's own whole pixel, Session 101), so a square is laid down pixel for pixel: never scaled, never blurred, and never parted from its neighbours by a seam.
 */
internal class GroundGrid(area: Area, private val unit: Float, width: Float, height: Float, val left: Int, val top: Int) {
  constructor(area: Area, unit: Float, width: Float, height: Float, center: Vec2) : this(area, unit, width, height, Camera.origin(width, center.x, unit), Camera.origin(height, center.y, unit))
  private val side = sideFor(unit)
  private val w = width
  private val h = height
  private val cols = square(area.left * unit.toDouble())..square(area.right * unit.toDouble() - 1)
  private val rows = square(area.top * unit.toDouble())..square(area.bottom * unit.toDouble() - 1)

  /** The squares of the area within [ahead] pixels of the view, as [id]s. */
  fun squares(ahead: Int = 0): List<Int> = span(ahead).let { s -> buildList { for (cy in s.top..s.bottom) for (cx in s.left..s.right) add(id(cx, cy)) } }

  /** The first and the last of [squares]' columns and rows. */
  data class Span(val left: Int, val top: Int, val right: Int, val bottom: Int)
  fun span(ahead: Int = 0) = Span(
    maxOf(cols.first, square(-left - ahead.toDouble())), maxOf(rows.first, square(-top - ahead.toDouble())),
    minOf(cols.last, square(w - left + ahead - 1.0)), minOf(rows.last, square(h - top + ahead - 1.0)),
  )

  private fun square(px: Double) = floor(px / side).toInt()

  fun at(id: Int) = IntOffset(left + col(id) * side, top + row(id) * side)

  /** The view's middle as it is once the ground lies on whole pixels: at most half a pixel from the camera's own. */
  val center: Vec2 get() = Vec2(((w / 2.0 - left) / unit).toFloat(), ((h / 2.0 - top) / unit).toFloat())

  companion object {
    /** Session 102: 256, not 512: the painted ground is four times the work, and a walking hero has one square painted a frame. */
    const val SIDE = 256
    /**
     * Session 112: half that where a tile is drawn small (a phone's browser at a capped pixel ratio): a square of 256 pixels would hold three times the ground there, and the frame that paints one stood still for it.
     */
    fun sideFor(unit: Float): Int = if (unit < 56f) SIDE / 2 else SIDE
    private const val COLS = 4096
    fun id(cx: Int, cy: Int) = cy * COLS + cx
    fun col(id: Int) = id % COLS
    fun row(id: Int) = id / COLS
    /** The middle of square [id], in tiles. */
    fun middle(id: Int, unit: Float) = sideFor(unit).let { side -> Vec2(((col(id) + 0.5) * side / unit).toFloat(), ((row(id) + 0.5) * side / unit).toFloat()) }
  }
}

/** Session 86: the squares already painted, and which to paint next. A [T] is a picture (anything at all in a test). */
internal class GroundSquares<T : Any> {
  /** In the order last wanted. */
  private val done = LinkedHashMap<Int, T>()
  /** Session 102: painted before the ground last changed: shown until they are painted again, one a frame. */
  private val stale = HashSet<Int>()
  val size get() = done.size

  /**
   * Paints what [grid]'s view still lacks, [A_FRAME] squares at most, or, when it lacks nothing, one square that will soon be wanted. Returns the squares
   * in view, or null while some are still missing.
   */
  fun ready(grid: GroundGrid, paint: (Int) -> T): List<Pair<Int, T>>? {
    // Session 112: most steps of a walk cross into no new square: with all of them painted there is nothing to look for.
    val span = grid.span()
    val reach = grid.span(AHEAD)
    settled?.let { if (span == lastSpan && reach == lastReach) return it }
    val seen = grid.squares()
    val near = grid.squares(AHEAD)
    val missing = seen.filter { it !in done }
    for (id in missing.take(A_FRAME)) done[id] = paint(id)
    if (missing.isEmpty()) (seen.firstOrNull { it in stale } ?: near.firstOrNull { it !in done || it in stale })?.let { done[it] = paint(it); stale -= it }
    for (id in near) done.remove(id)?.let { done[id] = it }
    // Only ever squares out of reach: dropping one that is near would have it painted again on the next frame, and so on for ever.
    while (done.size > near.size + SPARE) done.keys.first().let { done.remove(it); stale -= it }
    if (missing.size > A_FRAME) return null
    val ready = seen.map { it to done.getValue(it) }
    lastSpan = span
    lastReach = reach
    settled = ready.takeIf { near.all { it in done && it !in stale } }
    return ready
  }

  private var settled: List<Pair<Int, T>>? = null
  private var lastSpan: GroundGrid.Span? = null
  private var lastReach: GroundGrid.Span? = null

  /** The ground has changed, though not where it lies: a closing gate or a drained canal must not stop the game while the whole view is painted anew. */
  fun wither() { stale += done.keys; settled = null }

  fun clear() { done.clear(); stale.clear(); settled = null }

  companion object {
    const val A_FRAME = 12
    /** Squares this near the view (pixels) are painted before they are needed. */
    const val AHEAD = 128
    /** How many farther off are kept (a quarter of a megabyte each), for a hero who turns back. */
    const val SPARE = 16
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
  private data class Key(val world: World, val area: Area, val unit: Float, val version: Int, val textures: Int)

  private var key: Key? = null
  private val squares = GroundSquares<ImageBitmap>()
  private val brush = CanvasDrawScope()

  fun draw(scope: DrawScope, world: World, cam: Camera) {
    val area = world.areaAt(cam.center)
    val now = Key(world, area, cam.unit, world.groundVersion, GroundPaint.loaded)
    if (now != key) {
      if (key?.copy(version = now.version, textures = now.textures) == now) squares.wither() else squares.clear()
      key = now
    }
    val grid = GroundGrid(area, cam.unit, scope.size.width, scope.size.height, cam.left, cam.top)
    val ready = squares.ready(grid) { paint(scope, world, area, cam.unit, it) }
    if (ready == null) {
      // A whole new view, not all painted yet: this frame's ground is drawn stroke by stroke, exactly where the squares will lie. Never a hole.
      scope.paintGround(world, cam, area)
      return
    }
    val whole = GroundGrid.sideFor(cam.unit).let { IntSize(it, it) }
    for ((id, square) in ready) scope.drawImage(square, Corner, whole, grid.at(id), whole, filterQuality = FilterQuality.None)
  }

  /** Lets go of every square (the camera is over a Rift or a Vision). */
  fun release() {
    key = null
    squares.clear()
  }

  private fun paint(scope: DrawScope, world: World, area: Area, unit: Float, id: Int): ImageBitmap {
    val pixels = GroundGrid.sideFor(unit)
    val out = ImageBitmap(pixels, pixels)
    val side = pixels.toFloat()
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
}
