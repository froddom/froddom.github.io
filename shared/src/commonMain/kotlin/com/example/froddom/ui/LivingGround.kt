package com.example.froddom.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.froddom.engine.Vec2
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/*
 * Session 102: the campaign's ground, painted as a Vision's is (OrganicArt): textures that run on across the tiles, broad drifts of tone, soft edges between one
 * kind of ground and the next, and small things growing on it. All of it lies in the world by [groundHash], so two squares of [CampaignGround] always meet.
 */

/** What a stretch of ground is made of: a near-grey [texture] (or its mean, [grey], while it loads) in a [tint]. */
internal class Ground(val texture: String, val tint: Color, val grey: Float) {
  val plain get() = Color(tint.red * grey, tint.green * grey, tint.blue * grey)
}

/** [tone]: the colour the ground is to have on the whole. */
private fun ground(texture: String, grey: Float, tone: Color) =
  Ground(texture, Color((tone.red / grey).coerceAtMost(1f), (tone.green / grey).coerceAtMost(1f), (tone.blue / grey).coerceAtMost(1f)), grey)
internal fun grass(tone: Long) = ground("ground_grass", 0.695f, Color(tone))
internal fun earth(tone: Long) = ground("ground_earth", 0.69f, Color(tone))
internal fun flags(tone: Long) = ground("ground_flags", 0.62f, Color(tone))
internal fun cobbles(tone: Long) = ground("ground_cobbles", 0.54f, Color(tone))
internal fun marble(tone: Long) = ground("ground_marble", 0.78f, Color(tone))
internal fun rock(tone: Long) = ground("ground_rock", 0.376f, Color(tone))

/** The rows of `ground_meadow` (tools/make_meadow_textures.py) and, from [MOSS] on, of the Visions' `ground_scatter`. */
internal enum class Growth(val sheet: String, val row: Int) {
  TUFT("ground_meadow", 0), CLOVER("ground_meadow", 1), FLOWERS("ground_meadow", 2), LEAVES("ground_meadow", 3), LILY("ground_meadow", 4), REEDS("ground_meadow", 5),
  CRACK("ground_scatter", 0), MOSS("ground_scatter", 1), ROOTS("ground_scatter", 2), PEBBLES("ground_scatter", 3),
}

internal fun groundHash(x: Int, y: Int, salt: Int = 0): Int {
  var h = x * 374761393 + y * 668265263 + salt * 1442695041
  h = (h xor (h ushr 13)) * 1274126177
  return (h xor (h ushr 16)) and 0x7fffffff
}
/** A share, 0 up to 1, out of ten bits of a [groundHash] from bit [from] (up to 20) on. */
internal fun share(h: Int, from: Int): Float = ((h ushr from) and 1023) / 1024f

/** Smooth noise, 0 to 1, over cells [size] tiles wide: where the clover, the flowers and the leaves gather. */
internal fun drift(x: Float, y: Float, size: Float, salt: Int): Float {
  val gx = floor(x / size)
  val gy = floor(y / size)
  fun ease(t: Float) = t * t * (3f - 2f * t)
  val tx = ease(x / size - gx)
  val ty = ease(y / size - gy)
  fun at(dx: Int, dy: Int) = share(groundHash(gx.toInt() + dx, gy.toInt() + dy, salt), 8)
  return (at(0, 0) * (1 - tx) + at(1, 0) * tx) * (1 - ty) + (at(0, 1) * (1 - tx) + at(1, 1) * tx) * ty
}

/**
 * The tones of one texture, painted small ([Tones.PX] pixels a tile: they are all soft-edged) before the texture goes over the lot at once. Laying each tone at full size with its own
 * copy of the texture took 150 ms a square in a browser.
 */
internal class Tones(private val scope: DrawScope, val cam: Camera) {
  var any = false
    private set

  /** All of it in [g]. */
  fun fill(g: Ground, alpha: Float = 1f) { any = true; scope.drawRect(g.tint, alpha = alpha) }

  /** One dab of [g], [r] tiles wide to its rim, about [p]: solid at heart, soft at the rim. */
  fun dab(g: Ground, p: Vec2, r: Float, alpha: Float = 1f) {
    if (!cam.visible(p, r)) return
    any = true
    scope.spot(dabs.getOrPut(g.tint) { soft(g.tint, 0.5f, 0.45f) }, p, r, alpha)
  }

  /** Every tile that [has] it, each under its own uneven dab, so that no tile's edge is left. [inner] fills the tiles themselves out too. */
  inline fun region(g: Ground, r: Float, alpha: Float = 1f, inner: Boolean = false, has: (Int, Int) -> Boolean) = GroundPaint.forTiles(cam, 2) { x, y -> if (has(x, y)) tile(g, r, alpha, inner, x, y) }

  fun tile(g: Ground, r: Float, alpha: Float, inner: Boolean, x: Int, y: Int) {
    val h = groundHash(x, y, 5)
    dab(g, Vec2(x + 0.3f + 0.4f * share(h, 3), y + 0.3f + 0.4f * share(h, 13)), r * (0.86f + 0.28f * share(h, 8)), alpha)
    if (inner) scope.drawRect(g.tint, cam.s(Vec2(x.toFloat(), y.toFloat())), Size(cam.unit, cam.unit), alpha = alpha * 0.8f)
  }

  /** Broad drifts of [g], in [some] of a hundred cells of 4 x 4 tiles, wherever [on] says. */
  fun drifts(g: Ground, salt: Int, some: Int = 55, alpha: Float = 0.6f, on: (Vec2) -> Boolean = { true }) {
    val from = cam.toWorld(0f, 0f)
    val to = cam.toWorld(cam.width, cam.height)
    val brush = drifting.getOrPut(g.tint) { soft(g.tint, 0f, 0.4f) }
    for (gy in floor(from.y / 4f).toInt() - 2..floor(to.y / 4f).toInt() + 2) for (gx in floor(from.x / 4f).toInt() - 2..floor(to.x / 4f).toInt() + 2) {
      val h = groundHash(gx, gy, salt)
      if (h % 100 >= some) continue
      val at = Vec2((gx + share(h, 4)) * 4f, (gy + share(h, 14)) * 4f)
      if (!on(at)) continue
      any = true
      // Two overlapping pools, the lesser off to one side: never a plain disc.
      scope.spot(brush, at, 2f + 2.2f * share(h, 9), alpha)
      scope.spot(brush, at + Vec2(2.2f * share(h, 11) - 1.1f, 1.6f * share(h, 17) - 0.8f), 1.4f + 1.4f * share(h, 6), alpha * 0.85f)
    }
  }

  /** What [paint] draws in [g]'s colour, laid on as one: inside it a stroke may replace another instead of adding to it. */
  fun whole(g: Ground, paint: DrawScope.(Color) -> Unit) = scope.drawIntoCanvas {
    any = true
    it.saveLayer(Rect(Offset.Zero, scope.size), layer)
    scope.paint(g.tint)
    it.restore()
  }

  private fun DrawScope.spot(brush: Brush, p: Vec2, r: Float, alpha: Float) = withTransform({
    translate(cam.sx(p.x), cam.sy(p.y))
    scale(r * cam.unit / SPOT, r * cam.unit / SPOT, pivot = Offset.Zero)
  }) { drawCircle(brush, SPOT, Offset.Zero, alpha = alpha) }

  companion object {
    /** Pixels to a tile. */
    const val PX = 16
    private const val SPOT = 100f
    private val layer by lazy { Paint() }
    private val dabs = HashMap<Color, Brush>()
    private val drifting = HashMap<Color, Brush>()
    /** Whole as far out as [heart], [half] as strong midway to the rim. */
    private fun soft(c: Color, heart: Float, half: Float) =
      Brush.radialGradient(0f to c, heart to c, (1f + heart) / 2f to c.copy(alpha = half), 1f to c.copy(alpha = 0f), center = Offset.Zero, radius = SPOT)
  }
}

internal object GroundPaint {
  /** Texture pixels to a tile, and tiles until a texture repeats. */
  private const val PX = 64
  private const val REPEAT = 6

  /** How many of the textures have loaded: a ground painted before the last of them is painted again. */
  val loaded: Int get() = SpriteBank.GROUND.count { it in SpriteBank.images }

  private val paints = HashMap<ImageBitmap, Paint>()
  /** The same with the texture brought down to a middling grey, which an overlay leaves as light as it was. */
  private val grains = HashMap<ImageBitmap, Paint>()
  private val whole by lazy { Paint() }
  private val map by lazy { Paint().apply { filterQuality = FilterQuality.Low } }
  private val art by lazy { Paint().apply { filterQuality = FilterQuality.Medium } }
  private val small = CanvasDrawScope()

  /** [g]'s texture, untinted, over everything that a clip lets through. */
  private fun Canvas.texture(g: Ground, cam: Camera, size: Size, alpha: Float, blend: BlendMode) {
    val img = SpriteBank.images[g.texture]
    if (img == null) {
      if (blend != BlendMode.Modulate) return
      whole.color = Color(g.grey, g.grey, g.grey)
      whole.blendMode = blend
      drawRect(Rect(Offset.Zero, size), whole)
      return
    }
    val grain = blend == BlendMode.Overlay
    val paint = (if (grain) grains else paints).getOrPut(img) {
      Paint().apply {
        shader = ImageShader(img, TileMode.Repeated, TileMode.Repeated)
        filterQuality = FilterQuality.Low
        if (grain) colorFilter = ColorFilter.tint((0.5f / g.grey).let { Color(it, it, it) }, BlendMode.Modulate)
      }
    }
    paint.alpha = alpha
    paint.blendMode = blend
    // Counted from a whole repeat near the view, so the numbers stay small however far east it lies.
    val ox = floor(-cam.sx(0f) / cam.unit / REPEAT) * REPEAT
    val oy = floor(-cam.sy(0f) / cam.unit / REPEAT) * REPEAT
    val k = cam.unit / PX
    val left = -cam.sx(ox) / k
    val top = -cam.sy(oy) / k
    save()
    translate(cam.sx(ox), cam.sy(oy))
    scale(k, k)
    drawRect(Rect(left - 1f, top - 1f, left + size.width / k + 1f, top + size.height / k + 1f), paint)
    restore()
  }

  /** The [tones] alone, at the view's own size: (the small picture, where its corner lies, how many times larger it is drawn), or null where there are none. */
  private fun DrawScope.toned(cam: Camera, tones: Tones.() -> Unit): Triple<ImageBitmap, Offset, Float>? {
    val from = cam.toWorld(0f, 0f)
    val to = cam.toWorld(size.width, size.height)
    // On the world's own lattice of small pixels, with two to spare all round: the next square's picture runs on from this one's.
    val x0 = floor(from.x * Tones.PX).toInt() - 2
    val y0 = floor(from.y * Tones.PX).toInt() - 2
    val w = ceil(to.x * Tones.PX).toInt() + 2 - x0
    val h = ceil(to.y * Tones.PX).toInt() + 2 - y0
    val img = ImageBitmap(w, h)
    val at = Camera().apply { unit = Tones.PX.toFloat(); width = w.toFloat(); height = h.toFloat(); center = Vec2((x0 + w / 2f) / Tones.PX, (y0 + h / 2f) / Tones.PX) }
    var any = false
    small.draw(this, layoutDirection, Canvas(img), Size(w.toFloat(), h.toFloat())) { any = Tones(this, at).apply(tones).any }
    if (!any) return null
    img.settle()
    return Triple(img, Offset(cam.sx(x0.toFloat() / Tones.PX), cam.sy(y0.toFloat() / Tones.PX)), cam.unit / Tones.PX)
  }

  private fun Canvas.picture(t: Triple<ImageBitmap, Offset, Float>) {
    save()
    translate(t.second.x, t.second.y)
    scale(t.third, t.third)
    drawImage(t.first, Offset.Zero, map)
    restore()
  }

  /** Ground of [g]'s texture in all its [tones]: over everything if [filled] (the tones begin with a [Tones.fill]), else only as strongly as they lie. */
  fun lay(scope: DrawScope, g: Ground, cam: Camera, filled: Boolean = false, tones: Tones.() -> Unit) {
    val t = scope.toned(cam, tones) ?: return
    scope.drawIntoCanvas { c ->
      if (!filled) { whole.color = Color.Black; whole.blendMode = BlendMode.SrcOver; c.saveLayer(Rect(Offset.Zero, scope.size), whole) }
      c.picture(t)
      c.texture(g, cam, scope.size, 1f, BlendMode.Modulate)
      if (!filled) c.restore()
    }
  }

  /** [tones] as plain colour over what is there, and [g]'s grain worked into it. */
  fun wear(scope: DrawScope, g: Ground, cam: Camera, alpha: Float, tones: Tones.() -> Unit) {
    val t = scope.toned(cam, tones)
    scope.drawIntoCanvas { c -> c.texture(g, cam, scope.size, alpha, BlendMode.Overlay); if (t != null) c.picture(t) }
  }

  inline fun forTiles(cam: Camera, margin: Int, body: (Int, Int) -> Unit) {
    val from = cam.toWorld(0f, 0f)
    val to = cam.toWorld(cam.width, cam.height)
    for (y in floor(from.y).toInt() - margin until ceil(to.y).toInt() + margin) for (x in floor(from.x).toInt() - margin until ceil(to.x).toInt() + margin) body(x, y)
  }

  /** One growth, [size] tiles wide, about [p]. */
  fun grow(scope: DrawScope, cam: Camera, kind: Growth, variant: Int, p: Vec2, size: Float, alpha: Float = 1f) {
    val sheet = SpriteBank.images[kind.sheet] ?: return
    if (!cam.visible(p, size)) return
    val side = (size * cam.unit).roundToInt()
    art.alpha = alpha
    scope.drawIntoCanvas {
      it.drawImageRect(
        sheet, IntOffset(variant.mod(4) * PX, kind.row * PX), IntSize(PX, PX), IntOffset((cam.sx(p.x) - side / 2f).roundToInt(), (cam.sy(p.y) - side / 2f).roundToInt()), IntSize(side, side), art,
      )
    }
  }

  /** [paint] inside [shape] only. */
  inline fun clipped(scope: DrawScope, shape: Path, paint: DrawScope.() -> Unit) {
    scope.drawIntoCanvas { it.save(); it.clipPath(shape) }
    scope.paint()
    scope.drawIntoCanvas { it.restore() }
  }

  /** [paint] on the tiles that [has] picks only. */
  inline fun clipTiles(scope: DrawScope, cam: Camera, crossinline has: (Int, Int) -> Boolean, paint: DrawScope.() -> Unit) {
    val shape = Path()
    forTiles(cam, 1) { x, y -> if (has(x, y)) shape.addRect(square(cam, x, y)) }
    if (!shape.isEmpty) clipped(scope, shape, paint)
  }

  /** Tile ([x], [y]) and a hair more, so that no line of light shows between it and the next. */
  fun square(cam: Camera, x: Int, y: Int) = Rect(cam.sx(x.toFloat()), cam.sy(y.toFloat()), cam.sx(x + 1f) + 0.6f, cam.sy(y + 1f) + 0.6f)

  /**
   * A paved or trodden floor: [g]'s texture in all its [tones] over every tile that [has] it, with a soft [shade] along every edge, deepest at the foot of the wall behind it.
   * [more] is drawn on the floor before the shade falls on it, and never beyond its edge. A [bank] stands out of the water: a stone side and a pale rim.
   */
  fun floor(scope: DrawScope, cam: Camera, g: Ground, tones: Tones.() -> Unit, shade: Float = 1f, bank: Boolean = false, has: (Int, Int) -> Boolean, more: DrawScope.() -> Unit = {}) {
    val u = cam.unit
    val floor = Path()
    val edge = Path()
    val feet = Path()
    val sides = Path()
    forTiles(cam, 3) { x, y ->
      if (!has(x, y)) return@forTiles
      floor.addRect(square(cam, x, y))
      val l = cam.sx(x.toFloat())
      val t = cam.sy(y.toFloat())
      val r = cam.sx(x + 1f)
      val b = cam.sy(y + 1f)
      if (!has(x, y - 1)) { edge.line(l, t, r, t); feet.line(l, t, r, t) }
      if (!has(x, y + 1)) { edge.line(l, b, r, b); sides.addRect(Rect(l, b, r + 0.6f, b + u * 0.3f)) }
      if (!has(x - 1, y)) edge.line(l, t, l, b)
      if (!has(x + 1, y)) edge.line(r, t, r, b)
    }
    if (floor.isEmpty) return
    if (bank) {
      for (w in listOf(1.5f, 1.0f, 0.55f)) scope.stroke(edge, Color.Black.copy(alpha = 0.13f), w * u)
      clipped(scope, sides) { lay(this, g, cam, filled = true) { fill(g) }; drawRect(Color.Black, alpha = 0.5f) }
    }
    clipped(scope, floor) {
      lay(this, g, cam, filled = true, tones = tones)
      more()
      for (w in listOf(1.9f, 1.3f, 0.8f, 0.4f)) stroke(edge, Color.Black.copy(alpha = 0.075f * shade), w * u)
      for (w in listOf(1.5f, 1.0f, 0.55f)) stroke(feet, Color.Black.copy(alpha = 0.13f * shade), w * u)
    }
    if (bank) {
      scope.stroke(edge, Color(0xFF2A2A20), 0.13f * u)
      scope.stroke(edge, g.plain.copy(alpha = 0.9f), 0.05f * u)
    }
  }

  private fun Path.line(ax: Float, ay: Float, bx: Float, by: Float) { moveTo(ax, ay); lineTo(bx, by) }

  private val pen by lazy { Paint().apply { style = PaintingStyle.Stroke; strokeCap = StrokeCap.Round; strokeJoin = StrokeJoin.Round } }
  private fun DrawScope.stroke(p: Path, color: Color, width: Float) = drawIntoCanvas {
    pen.color = color
    pen.strokeWidth = width
    it.drawPath(p, pen)
  }
}
