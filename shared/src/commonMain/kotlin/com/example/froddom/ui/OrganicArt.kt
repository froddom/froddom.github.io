package com.example.froddom.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import com.example.froddom.domain.RiftBiome
import com.example.froddom.domain.VisionBiome
import com.example.froddom.engine.Bevel
import com.example.froddom.engine.OrganicMap
import com.example.froddom.engine.ScatterKind
import com.example.froddom.engine.SpritePose
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/*
 * Session 74: the ground of Visions and Rifts. Painted once, in squares of [OrganicGround.CHUNK] tiles, onto bitmaps: rock, the floor worn into it, shadows, trails,
 * scatter and the walls' faces, with the 45° bevels run through as slopes. Each frame then only lays down the few squares in view. The textures
 * come from tools/make_ground_textures.py, near-grey, and are tinted by the biome's [GroundStyle].
 */

/** One biome's ground. [path] is laid thinly along the trails; [accents] are the sprites strewn at small size among the scatter. */
internal class GroundStyle(
  val floor: String, val floorTint: Color, val path: String, val pathTint: Color, val rockTint: Color, val face: String, val faceTint: Color,
  val mossTint: Color, val accents: List<SpriteId>, val pool: Color, val void: Color,
  /** Session 99: what lies between the wings of land in place of solid rock, or null. */
  val deep: Deep? = null,
)

/** Session 99: the open deep round a realm's islands: its [color], the light along the shore, and [flecks] of light on it (long ones lie flat, as waves do). */
internal class Deep(val color: Color, val shore: Color, val fleck: Color, val flecks: Int, val waves: Boolean = false)

private const val FLAGS = "ground_flags"
private const val COBBLES = "ground_cobbles"
private const val EARTH = "ground_earth"
private const val MARBLE = "ground_marble"
private const val ROCK = "ground_rock"
private const val ROUGH = "ground_face_rough"
private const val BRICK = "ground_face_brick"
private const val SCATTER = "ground_scatter"

internal fun styleOf(b: VisionBiome): GroundStyle = when (b) {
  VisionBiome.MOSS_HOLLOW -> GroundStyle(EARTH, Color(0xFF93A05C), COBBLES, Color(0xFFC9B288), Color(0xFF7F9A60), ROUGH, Color(0xFF9A8F6C), Color.White, listOf(SpriteId.HEDGE_BUSH, SpriteId.RUBBLE), Color(0xFFB9D070), Color(0xFF1D2716))
  VisionBiome.BONECRYPT -> GroundStyle(FLAGS, Color(0xFFA79C92), FLAGS, Color(0xFFD9CBB4), Color(0xFF8A7F92), BRICK, Color(0xFF9C8FA6), Color(0xFFC9D6B8), listOf(SpriteId.TOMBSTONE, SpriteId.RUBBLE), Color(0xFFD8C6A0), Color(0xFF17131C))
  VisionBiome.COPPERMILL -> GroundStyle(FLAGS, Color(0xFFB08B6C), COBBLES, Color(0xFFCB9A6C), Color(0xFF94705C), BRICK, Color(0xFFC08058), Color(0xFFCFC090), listOf(SpriteId.RUBBLE), Color(0xFFFFA45C), Color(0xFF1C120E))
  VisionBiome.HIGHROAD -> GroundStyle(EARTH, Color(0xFF8E8568), COBBLES, Color(0xFFC2B69E), Color(0xFF7C7A58), ROUGH, Color(0xFF948A74), Color(0xFFDCD8A8), listOf(SpriteId.HEDGE_BUSH, SpriteId.RUBBLE), Color(0xFFC8A0D8), Color(0xFF1B1A14))
  VisionBiome.FUNGAL_GROTTO -> GroundStyle(EARTH, Color(0xFF9A8878), EARTH, Color(0xFFC9B094), Color(0xFF7E8A8C), ROUGH, Color(0xFF8E9A96), Color(0xFFA8E8D8), listOf(SpriteId.GLOW_MUSHROOMS), Color(0xFF6FE0C8), Color(0xFF10181A))
  VisionBiome.CRYSTAL_GALLERY -> GroundStyle(FLAGS, Color(0xFFA08FAC), EARTH, Color(0xFFC4AFC8), Color(0xFF8878A0), ROUGH, Color(0xFFA68FC0), Color(0xFFC8B8F0), listOf(SpriteId.CRYSTAL_SPIRE), Color(0xFFC79BFF), Color(0xFF15101E))
  VisionBiome.ROOT_VAULT -> GroundStyle(FLAGS, Color(0xFFA89478), EARTH, Color(0xFFC0A47C), Color(0xFF8C7254), ROUGH, Color(0xFFAE8E66), Color(0xFFE8DC98), listOf(SpriteId.GLOW_MUSHROOMS, SpriteId.RUBBLE), Color(0xFFFFC46C), Color(0xFF1A130C))
  VisionBiome.SUNSTONE_TERRACE -> GroundStyle(FLAGS, Color(0xFFD8C190), MARBLE, Color(0xFFF2DEB0), Color(0xFFBC9A64), BRICK, Color(0xFFDDB878), Color(0xFFF0F0B8), listOf(SpriteId.RUBBLE), Color(0xFFFFE2A0), Color(0xFF3A2A16))
  VisionBiome.SUNSTONE_BELFRY -> GroundStyle(COBBLES, Color(0xFFCBAA74), FLAGS, Color(0xFFE2C08A), Color(0xFFA47C48), BRICK, Color(0xFFCC9A58), Color(0xFFE0DCA0), listOf(SpriteId.RUBBLE), Color(0xFFFFD080), Color(0xFF2C1D0E))
  VisionBiome.SPIRE_SUMMIT -> GroundStyle(MARBLE, Color(0xFFD9C49C), FLAGS, Color(0xFFEBD6A6), Color(0xFFC0A270), BRICK, Color(0xFFE8C684), Color(0xFFF0F0C0), listOf(SpriteId.RUBBLE), Color(0xFFFFF0C0), Color(0xFF3A2C18))
  VisionBiome.STARFALL_SANCTUM -> GroundStyle(
    FLAGS, Color(0xFF6A66A6), MARBLE, Color(0xFF8A84D0), Color(0xFF4C4884), BRICK, Color(0xFF6E68B4), Color(0xFFA8C8FF), listOf(SpriteId.STAR_CRYSTAL), Color(0xFF9C8CFF), Color(0xFF0C0A20),
    Deep(Color(0xFF0A081C), Color(0xFF8E7CFF), Color(0xFFDCE4FF), 9),
  )
  VisionBiome.ASTRAL_CAUSEWAY -> GroundStyle(COBBLES, Color(0xFF7D78B8), FLAGS, Color(0xFF938ACC), Color(0xFF6A5CA0), ROUGH, Color(0xFF8676C4), Color(0xFFB8B0FF), listOf(SpriteId.STAR_CRYSTAL, SpriteId.RUBBLE), Color(0xFFA98BFF), Color(0xFF110C28))
  VisionBiome.STAR_CROWN -> GroundStyle(MARBLE, Color(0xFF8D97BC), FLAGS, Color(0xFFC2AE86), Color(0xFF7480AC), BRICK, Color(0xFFA6B0D6), Color(0xFFB8D0F0), listOf(SpriteId.STAR_CRYSTAL), Color(0xFFF2D592), Color(0xFF10142E))
  // Session 103: gold laid over obsidian, and the light of everything below it along the edge.
  VisionBiome.CELESTIAL_APEX -> GroundStyle(
    MARBLE, Color(0xFF564A58), MARBLE, Color(0xFFF2C868), Color(0xFF4A3C48), BRICK, Color(0xFFC89A4C), Color(0xFFFFE6A8), listOf(SpriteId.STAR_CRYSTAL), Color(0xFFFFD98A), Color(0xFF0A0714),
    Deep(Color(0xFF080512), Color(0xFFFFCF6B), Color(0xFFFFF0CC), 12),
  )
  VisionBiome.WHISPERING_GLADE -> GroundStyle(
    EARTH, Color(0xFF8FAE5A), FLAGS, Color(0xFFC8C89A), Color(0xFF71935A), ROUGH, Color(0xFF94A472), Color(0xFFFFFFFF), listOf(SpriteId.HEDGE_BUSH, SpriteId.RUBBLE), Color(0xFFE6E07A), Color(0xFF14210F),
    Deep(Color(0xFF152A16), Color(0xFFB8D070), Color(0xFFD8E88A), 4),
  )
  VisionBiome.TIDEWORN_COAST -> GroundStyle(
    EARTH, Color(0xFFD6C294), FLAGS, Color(0xFFB9C6C0), Color(0xFF8FA6A4), ROUGH, Color(0xFFA9BAB2), Color(0xFF8FD8B8), listOf(SpriteId.RUBBLE), Color(0xFF8FE8E0), Color(0xFF0E2C34),
    Deep(Color(0xFF17505C), Color(0xFFC8F4EE), Color(0xFF9FE4E0), 5, waves = true),
  )
  VisionBiome.SUNKEN_ROOT -> GroundStyle(
    EARTH, Color(0xFF7C86A8), EARTH, Color(0xFFA6A0C4), Color(0xFF5E6A96), ROUGH, Color(0xFF7884B4), Color(0xFF8CF0DC), listOf(SpriteId.GLOW_MUSHROOMS), Color(0xFF5FE8D8), Color(0xFF0E1230),
    Deep(Color(0xFF0D1030), Color(0xFF52D8D0), Color(0xFF7CF0E0), 6),
  )
  VisionBiome.CLOCKWORK_BELFRY -> GroundStyle(
    COBBLES, Color(0xFFC48C5C), FLAGS, Color(0xFFE8B878), Color(0xFF96683F), BRICK, Color(0xFFC88448), Color(0xFFE0D0A0), listOf(SpriteId.RUBBLE), Color(0xFFFFC060), Color(0xFF1E120A),
    Deep(Color(0xFF1A0F09), Color(0xFFE89848), Color(0xFFFFB860), 4),
  )
  VisionBiome.SUNSTONE_SPIRE -> GroundStyle(
    MARBLE, Color(0xFFE8CE9A), MARBLE, Color(0xFFFFE8B8), Color(0xFFC89A62), BRICK, Color(0xFFE8AC68), Color(0xFFF4F0B8), listOf(SpriteId.RUBBLE), Color(0xFFFFDC90), Color(0xFF3C1A10),
    Deep(Color(0xFF441A10), Color(0xFFFFD070), Color(0xFFFFE4A0), 5),
  )
}

/** The Rifts: the campaign's stone, bruised violet. */
private fun styleOf(b: RiftBiome): GroundStyle = when (b) {
  RiftBiome.THORNWILD -> GroundStyle(EARTH, Color(0xFF8E8674), COBBLES, Color(0xFFB4A48E), Color(0xFF6C6A78), ROUGH, Color(0xFF8A7C92), Color(0xFFD0D8A8), listOf(SpriteId.HEDGE_BUSH, SpriteId.RUBBLE), Color(0xFFB45CFF), Color(0xFF14101C))
  RiftBiome.BONECRYPT -> GroundStyle(FLAGS, Color(0xFF968CA2), FLAGS, Color(0xFFB4A8B8), Color(0xFF75688A), BRICK, Color(0xFF8E7EA6), Color(0xFFC0C8C0), listOf(SpriteId.RUBBLE), Color(0xFFB45CFF), Color(0xFF120E1A))
  RiftBiome.COGFORGE -> GroundStyle(FLAGS, Color(0xFFA48478), COBBLES, Color(0xFFB88E78), Color(0xFF80606C), BRICK, Color(0xFFAA7468), Color(0xFFC8B8A0), listOf(SpriteId.RUBBLE), Color(0xFFD070D0), Color(0xFF180E16))
  RiftBiome.BLIGHTROAD -> GroundStyle(COBBLES, Color(0xFF8C86A0), EARTH, Color(0xFFAAA0B4), Color(0xFF6A5C80), ROUGH, Color(0xFF8674A0), Color(0xFFC4B8E0), listOf(SpriteId.CRYSTAL_SPIRE, SpriteId.RUBBLE), Color(0xFFB45CFF), Color(0xFF120C1C))
}

/**
 * Session 101: which squares ([OrganicGround.CHUNK] tiles wide) of a map [w] × [h] tiles, its left edge at [originX], a view needs, and where each lies: on whole pixels off the camera's own
 * origin. A square is so always the same size, whichever way the view scrolls, and always the same distance from whatever stands on it.
 */
internal class OrganicSquares(private val originX: Int, private val w: Int, private val h: Int, private val cam: Camera) {
  /** The squares within [ahead] squares of the view, as ids, those nearest its middle first. */
  fun squares(ahead: Int = 0): List<Int> {
    fun first(edge: Int, from: Int) = floor((-edge / cam.unit - from) / OrganicGround.CHUNK).toInt() - ahead
    fun last(edge: Int, size: Float, from: Int) = floor(((size - edge) / cam.unit - from) / OrganicGround.CHUNK).toInt() + ahead
    val cols = first(cam.left, originX).coerceAtLeast(0)..last(cam.left, cam.width, originX).coerceAtMost((w - 1) / OrganicGround.CHUNK)
    val rows = first(cam.top, 0).coerceAtLeast(0)..last(cam.top, cam.height, 0).coerceAtMost((h - 1) / OrganicGround.CHUNK)
    val mx = (cols.first + cols.last) / 2f
    val my = (rows.first + rows.last) / 2f
    return rows.flatMap { y -> cols.map { x -> id(x, y) } }.sortedBy { maxOf(abs(col(it) - mx) * cam.height, abs(row(it) - my) * cam.width) }
  }

  fun at(id: Int): IntRect = IntRect(
    x(col(id)), y(row(id)), x(col(id) + 1), y(row(id) + 1),
  )
  private fun x(c: Int) = cam.left + ((originX + c * OrganicGround.CHUNK).toDouble() * cam.unit).roundToInt()
  private fun y(c: Int) = cam.top + ((c * OrganicGround.CHUNK).toDouble() * cam.unit).roundToInt()

  companion object {
    fun id(col: Int, row: Int) = row * 1000 + col
    fun col(id: Int) = id % 1000
    fun row(id: Int) = id / 1000
  }
}

internal object OrganicGround {
  /** Session 101: 4 tiles, not 8, a quarter of the work each: they are painted one a frame before they are wanted, so walking on never waits for them. */
  internal const val CHUNK = 4
  /** Pixels a tile: the textures' own scale. */
  private const val PX = 64
  private const val SIDE = CHUNK * PX
  /** How many squares may be painted in one frame where the view already lacks them (a new view); the rest of it is dark rock for a frame or two. */
  private const val A_FRAME = 20
  /** How many stay painted besides those in and about the view (a quarter of a megabyte each). */
  private const val SPARE = 24

  private var map: OrganicMap? = null
  private var look: Any? = null
  /** In the order last seen. */
  private val chunks = LinkedHashMap<Int, ImageBitmap>()
  private val painter by lazy { Painter() }

  /** Lays the ground in view; false when the camera is over no organic map. */
  fun draw(scope: DrawScope, world: World, cam: Camera): Boolean {
    val m = world.organicAt(floor(cam.center.x).toInt()) ?: return false
    val vision = floor(cam.center.x).toInt() >= World.VISION_X.toInt()
    val key: Any = (if (vision) world.visionBiome else world.riftBiome) ?: return false
    val style = if (key is VisionBiome) styleOf(key) else styleOf(key as RiftBiome)
    if (map !== m || look != key) {
      map = m
      look = key
      chunks.clear()
    }
    scope.drawRect(style.void)
    val textures = SpriteBank.images
    if (SCATTER !in textures || ROCK !in textures || style.floor !in textures || style.path !in textures || style.face !in textures) {
      chunks.clear()
      return true
    }
    val view = OrganicSquares(m.originX, m.w, m.h, cam)
    fun paint(id: Int) = painter.paint(m, style, textures, OrganicSquares.col(id) * CHUNK, OrganicSquares.row(id) * CHUNK, SIDE, PX)
    val seen = view.squares()
    var left = A_FRAME
    var idle = true
    for (id in seen) {
      val img = chunks.remove(id) ?: run { idle = false; if (left-- > 0) paint(id) else null } ?: continue
      chunks[id] = img
      val at = view.at(id)
      scope.drawImage(img, IntOffset.Zero, IntSize(SIDE, SIDE), at.topLeft, at.size, filterQuality = FilterQuality.Medium)
    }
    // With nothing lacking, one square just beyond the view's edge.
    val near = view.squares(ahead = 1)
    if (idle) near.firstOrNull { it !in chunks }?.let { chunks[it] = paint(it) }
    if (chunks.size > near.size + SPARE) near.toSet().let { keep -> chunks.keys.filter { it !in keep }.take(chunks.size - near.size - SPARE).forEach(chunks::remove) }
    return true
  }

  /** Paints one square. Everything is in the map's own pixels ([PX] a tile), so textures and strokes run on across the squares' edges. */
  private class Painter {
    private val textured = HashMap<Pair<String, Color>, Paint>()
    private val line = Paint().apply { style = PaintingStyle.Stroke; strokeCap = StrokeCap.Round; strokeJoin = StrokeJoin.Round; isAntiAlias = true }
    private val fill = Paint().apply { isAntiAlias = true }
    private val art = Paint().apply { filterQuality = FilterQuality.Medium }

    private fun texture(images: Map<String, ImageBitmap>, name: String, tint: Color, alpha: Float = 1f): Paint = textured.getOrPut(name to tint) {
      Paint().apply {
        shader = ImageShader(images.getValue(name), TileMode.Repeated, TileMode.Repeated)
        colorFilter = ColorFilter.tint(tint, BlendMode.Modulate)
        isAntiAlias = true
      }
    }.also { it.alpha = alpha }

    private fun Canvas.stroke(p: Path, color: Color, width: Float) {
      line.color = color
      line.strokeWidth = width
      drawPath(p, line)
    }

    fun paint(m: OrganicMap, s: GroundStyle, images: Map<String, ImageBitmap>, x0: Int, y0: Int, side: Int, px: Int): ImageBitmap {
      val out = ImageBitmap(side, side)
      val c = Canvas(out)
      val u = px.toFloat()
      val n = side / px
      fun ground(x: Int, y: Int) = m.isFloor(m.originX + x, y)
      fun bevel(x: Int, y: Int) = m.bevel(m.originX + x, y)
      c.translate(-x0 * u, -y0 * u)
      val box = Rect(x0 * u - 2f, y0 * u - 2f, (x0 + n) * u + 2f, (y0 + n) * u + 2f)

      // The floor's shape, its outline, and the parts of the outline a wall's face stands on (rock to the north).
      val floor = Path()
      val outline = Path()
      val feet = Path()
      val rims = Path()
      fun edge(ax: Int, ay: Int, bx: Int, by: Int, foot: Boolean) {
        for (p in listOf(outline, if (foot) feet else rims)) { p.moveTo(ax * u, ay * u); p.lineTo(bx * u, by * u) }
      }
      for (y in y0 - 4 until y0 + n + 4) {
        var run = -1
        for (x in x0 - 4..x0 + n + 4) {
          val whole = x < x0 + n + 4 && ground(x, y) && bevel(x, y) == Bevel.NONE
          if (whole && run < 0) run = x
          if (!whole && run >= 0) { floor.addRect(Rect(run * u, y * u, x * u, (y + 1) * u)); run = -1 }
          if (x == x0 + n + 4 || !ground(x, y)) continue
          val b = bevel(x, y)
          when (b) {
            Bevel.NONE -> Unit
            // The floor's half of the tile, a hair over its square edges so it joins its neighbours without a seam.
            Bevel.NW -> { floor.moveTo(x * u, (y + 1) * u); floor.lineTo((x + 1) * u, y * u); floor.lineTo((x + 1) * u, (y + 1) * u); floor.close(); edge(x, y + 1, x + 1, y, true) }
            Bevel.NE -> { floor.moveTo(x * u, y * u); floor.lineTo((x + 1) * u, (y + 1) * u); floor.lineTo(x * u, (y + 1) * u); floor.close(); edge(x, y, x + 1, y + 1, true) }
            Bevel.SE -> { floor.moveTo(x * u, y * u); floor.lineTo((x + 1) * u, y * u); floor.lineTo(x * u, (y + 1) * u); floor.close(); edge(x + 1, y, x, y + 1, false) }
            Bevel.SW -> { floor.moveTo(x * u, y * u); floor.lineTo((x + 1) * u, y * u); floor.lineTo((x + 1) * u, (y + 1) * u); floor.close(); edge(x, y, x + 1, y + 1, false) }
          }
          if (b.rockY != -1 && !ground(x, y - 1)) edge(x, y, x + 1, y, true)
          if (b.rockY != 1 && !ground(x, y + 1)) edge(x, y + 1, x + 1, y + 1, false)
          if (b.rockX != -1 && !ground(x - 1, y)) edge(x, y, x, y + 1, false)
          if (b.rockX != 1 && !ground(x + 1, y)) edge(x + 1, y, x + 1, y + 1, false)
        }
      }

      // Rock: dark in the depths, catching the light toward the edge of the open ground.
      c.drawRect(box, texture(images, ROCK, s.rockTint))
      fill.color = s.void.copy(alpha = 0.62f)
      c.drawRect(box, fill)
      s.deep?.let { d -> depths(c, d, box, x0, y0, n, u, texture(images, ROCK, s.rockTint), outline) }
      c.save()
      if (s.deep == null) for ((w, a) in listOf(5.2f to 0.10f, 3.8f to 0.12f, 2.6f to 0.16f, 1.5f to 0.18f)) {
        val t = texture(images, ROCK, s.rockTint, a * 1.6f)
        t.style = PaintingStyle.Stroke
        t.strokeWidth = w * u
        t.strokeJoin = StrokeJoin.Round
        t.strokeCap = StrokeCap.Round
        c.drawPath(outline, t)
        t.style = PaintingStyle.Fill
      }
      c.restore()

      // The floor.
      c.drawPath(floor, texture(images, s.floor, s.floorTint))
      c.save()
      c.clipPath(floor)
      // Broad patches lighter and darker than the rest, wherever the map's own numbers put them.
      for (gy in floorDiv(y0 - 5, 5)..floorDiv(y0 + n + 5, 5)) for (gx in floorDiv(x0 - 5, 5)..floorDiv(x0 + n + 5, 5)) {
        val h = mix(gx, gy)
        val at = Offset((gx * 5 + (h ushr 3) % 50 / 10f) * u, (gy * 5 + (h ushr 9) % 50 / 10f) * u)
        val r = (2f + (h ushr 15) % 22 / 10f) * u
        fill.color = if (h % 5 < 2) s.pool.copy(alpha = 0.035f) else Color.Black.copy(alpha = 0.05f)
        for (k in 1..4) c.drawCircle(at, r * k / 4f, fill)
      }
      // Where feet have gone.
      val near = Rect((x0 - 4) * u, (y0 - 4) * u, (x0 + n + 4) * u, (y0 + n + 4) * u)
      val trails = Path()
      for (t in m.trails) {
        var last: Vec2? = null
        for (p in t) {
          val a = last
          last = p
          if (a == null) continue
          val ax = (a.x - m.originX) * u
          val bx = (p.x - m.originX) * u
          if (!near.contains(Offset(ax, a.y * u)) && !near.contains(Offset(bx, p.y * u))) continue
          trails.moveTo(ax, a.y * u)
          trails.lineTo(bx, p.y * u)
        }
      }
      for ((w, a) in listOf(2.7f to 0.16f, 2.1f to 0.2f, 1.5f to 0.3f)) {
        val t = texture(images, s.path, s.pathTint, a)
        t.style = PaintingStyle.Stroke
        t.strokeWidth = w * u
        t.strokeJoin = StrokeJoin.Round
        t.strokeCap = StrokeCap.Round
        c.drawPath(trails, t)
        t.style = PaintingStyle.Fill
      }
      // Shade gathers along every wall, deepest at the foot of those with a face.
      for (w in listOf(1.9f, 1.3f, 0.8f, 0.4f)) c.stroke(outline, Color.Black.copy(alpha = 0.075f), w * u)
      for (w in listOf(1.5f, 1.0f, 0.55f)) c.stroke(feet, Color.Black.copy(alpha = 0.11f), w * u)
      c.restore()

      // Scatter, and a biome's own small things.
      val sheet = images.getValue(SCATTER)
      for (g in m.scatter) {
        val gx = g.pos.x - m.originX
        if (gx < x0 - 1.5f || gx > x0 + n + 1.5f || g.pos.y < y0 - 1.5f || g.pos.y > y0 + n + 1.5f) continue
        if (g.kind == ScatterKind.ACCENT) {
          val id = s.accents[g.variant % s.accents.size]
          val name = id.frameName(SpritePose.IDLE)
          val img = images[name] ?: continue
          val meta = SpriteManifest.frames[name] ?: continue
          val k = id.heightTiles * 0.34f * g.size * u / meta.bodyHeight
          fill.color = Color.Black.copy(alpha = 0.16f)
          for (r in 1..2) c.drawOval(Rect(Offset(gx * u, g.pos.y * u), 0.16f * r * u).let { Rect(it.left * 1f, it.center.y - it.height * 0.25f, it.right, it.center.y + it.height * 0.25f) }, fill)
          art.colorFilter = null
          art.alpha = 1f
          c.drawImageRect(
            img, IntOffset.Zero, IntSize(meta.width, meta.height), IntOffset((gx * u - meta.anchorX * k).roundToInt(), (g.pos.y * u - meta.anchorY * k).roundToInt()),
            IntSize((meta.width * k).roundToInt(), (meta.height * k).roundToInt()), art,
          )
          continue
        }
        val size = (g.size * u * (if (g.kind == ScatterKind.PEBBLES) 0.8f else 1.05f)).roundToInt()
        art.colorFilter = when (g.kind) {
          ScatterKind.MOSS -> ColorFilter.tint(s.mossTint, BlendMode.Modulate)
          ScatterKind.PEBBLES -> ColorFilter.tint(s.faceTint, BlendMode.Modulate)
          else -> null
        }
        art.alpha = if (g.kind == ScatterKind.CRACK) 0.75f else 0.92f
        c.drawImageRect(
          sheet, IntOffset(g.variant * 64, g.kind.ordinal * 64), IntSize(64, 64), IntOffset((gx * u - size / 2f).roundToInt(), (g.pos.y * u - size / 2f).roundToInt()), IntSize(size, size), art,
        )
      }

      // The walls: rock again over whatever strayed onto it, then its faces, and an inked rim along every other edge.
      for (y in y0 - 1..y0 + n + 1) for (x in x0 - 1..x0 + n) {
        if (ground(x, y)) {
          val b = bevel(x, y)
          if (b == Bevel.NW || b == Bevel.NE) {
            // The face slants with its foot: a square of wall, sheared.
            val rising = b == Bevel.NW
            c.save()
            c.translate(0f, if (rising) x * u else -x * u)
            c.skew(0f, if (rising) -1f else 1f)
            val top = if (rising) y * u else (y - 1) * u
            c.drawRect(Rect(x * u - 0.5f, top, (x + 1) * u + 0.5f, top + u), texture(images, s.face, s.faceTint.shaded(if (rising) 0.96f else 0.8f)))
            c.restore()
          } else if (b == Bevel.SW || b == Bevel.SE) {
            val corner = Path().apply {
              val cx = if (b == Bevel.SE) x + 1 else x
              moveTo(cx * u, (y + 1) * u); lineTo(cx * u, y * u); lineTo((if (b == Bevel.SE) x else x + 1) * u, (y + 1) * u); close()
            }
            c.drawPath(corner, texture(images, ROCK, s.rockTint))
          }
        } else if (ground(x, y + 1)) {
          val b = bevel(x, y + 1)
          if (b != Bevel.NW && b != Bevel.NE) c.drawRect(Rect(x * u - 0.5f, y * u, (x + 1) * u + 0.5f, (y + 1) * u), texture(images, s.face, s.faceTint.shaded(0.9f)))
        }
      }
      c.stroke(feet, Color(0xB0100A0C), u * 0.05f)
      c.stroke(rims, Color(0xD0120C0E), u * 0.17f)
      c.stroke(rims, s.faceTint.copy(alpha = 0.85f), u * 0.055f)
      return out
    }

    /** Session 99: a realm's open deep: its colour with a breath of the rock's grain in it, flecks of light, a pale line where it meets the land, and the land's own stone shore. */
    private fun depths(c: Canvas, d: Deep, box: Rect, x0: Int, y0: Int, n: Int, u: Float, rock: Paint, outline: Path) {
      fill.color = d.color.copy(alpha = 0.9f)
      c.drawRect(box, fill)
      for (gy in floorDiv(y0 - 3, 3)..floorDiv(y0 + n + 3, 3)) for (gx in floorDiv(x0 - 3, 3)..floorDiv(x0 + n + 3, 3)) {
        for (k in 0 until d.flecks) {
          val h = mix(gx * 13 + k * 7, gy * 11 - k * 5)
          val at = Offset((gx * 3 + h % 300 / 100f) * u, (gy * 3 + (h ushr 9) % 300 / 100f) * u)
          fill.color = d.fleck.copy(alpha = 0.08f + (h ushr 18) % 40 / 100f * (if (d.waves) 0.5f else 1f))
          val r = u * (0.015f + (h ushr 5) % 30 / 1000f)
          if (d.waves) c.drawOval(Rect(at.x - r * 11f, at.y - r * 0.8f, at.x + r * 11f, at.y + r * 0.8f), fill) else c.drawCircle(at, r, fill)
        }
      }
      // The shore: light spilling out over the deep, then the stone the land stands on.
      for ((w, a) in listOf(6.4f to 0.05f, 5.2f to 0.07f, 4.3f to 0.10f)) c.stroke(outline, d.shore.copy(alpha = a), w * u)
      c.stroke(outline, d.shore.copy(alpha = 0.42f), 3.5f * u)
      c.stroke(outline, d.color, 3.32f * u)
      rock.style = PaintingStyle.Stroke
      rock.strokeJoin = StrokeJoin.Round
      rock.strokeCap = StrokeCap.Round
      for ((w, a) in listOf(3.1f to 0.55f, 2.6f to 1f)) {
        rock.alpha = a
        rock.strokeWidth = w * u
        c.drawPath(outline, rock)
      }
      rock.alpha = 1f
      rock.style = PaintingStyle.Fill
      c.stroke(outline, Color.Black.copy(alpha = 0.16f), 2.6f * u)
      c.stroke(outline, Color.Black.copy(alpha = 0.14f), 1.7f * u)
    }

    private fun Color.shaded(k: Float) = Color(red * k, green * k, blue * k, alpha)
    private fun floorDiv(a: Int, b: Int) = floor(a / b.toFloat()).toInt()
    private fun mix(x: Int, y: Int): Int = ((x * 73856093) xor (y * 19349663)).let { abs((it xor (it ushr 13)) * 1274126177 shr 1) } and 0x3fffffff
  }
}
