package com.example.froddom.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.QuestStage
import com.example.froddom.engine.AiState
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.FloatKind
import com.example.froddom.engine.FxKind
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.Obstacle
import com.example.froddom.engine.ObstacleKind
import com.example.froddom.engine.Telegraph
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/** Smooth-follow camera: world units → screen pixels. About 20 tiles across in landscape. */
class Camera {
  var center = Vec2(0f, 0f)
  var unit = 100f
  var width = 1f
  var height = 1f
  private var lastTime = -1f

  fun follow(target: Vec2, world: World, size: Size, time: Float) {
    width = size.width
    height = size.height
    unit = minOf(size.width / 27f, size.height / 12.5f)
    val dt = if (lastTime < 0f) 1f else (time - lastTime).coerceIn(0f, 0.1f)
    lastTime = time
    val k = if (dt >= 1f) 1f else (dt * 7f).coerceAtMost(1f)
    var c = center + (target - center) * k
    if (center.dist(target) > 12f) c = target // teleports (respawn)
    val halfW = width / unit / 2f
    val halfH = height / unit / 2f
    c = Vec2(c.x.coerceIn(halfW, world.width - halfW), c.y.coerceIn(halfH, world.height - halfH))
    center = c
  }

  fun sx(x: Float) = (x - center.x) * unit + width / 2f
  fun sy(y: Float) = (y - center.y) * unit + height / 2f
  fun s(p: Vec2) = Offset(sx(p.x), sy(p.y))
  fun visible(p: Vec2, margin: Float = 3f): Boolean {
    val halfW = width / unit / 2f + margin
    val halfH = height / unit / 2f + margin
    return abs(p.x - center.x) < halfW && abs(p.y - center.y) < halfH
  }
}

private val GrassA = Color(0xFF4E7A35)
private val GrassB = Color(0xFF557F39)
private val GrassC = Color(0xFF486F31)
private val YardA = Color(0xFF9C7A4C)
private val YardB = Color(0xFF94724A)
private val Blight = Color(0xFF4A3A4F)
private val Dirt = Color(0xFFA8844E)
private val DirtEdge = Color(0xFF6E5430)
private val Log = Color(0xFF7A5230)
private val LogDark = Color(0xFF4E321B)

private fun hash(x: Int, y: Int): Int {
  var h = x * 374761393 + y * 668265263
  h = (h xor (h ushr 13)) * 1274126177
  return h xor (h ushr 16)
}

/** Draws the whole scene for one frame. */
fun DrawScope.drawWorld(g: GameEngine, cam: Camera, tm: TextMeasurer) {
  val u = cam.unit
  val ink = Stroke(width = u * 0.055f)
  drawGround(g.world, cam)
  drawTrail(g.world, cam)
  drawPalisade(g.world, cam, ink)

  // Ground-level effects: hex runes, telegraphs, loot
  for (h in g.hexFields) {
    val c = cam.s(h.pos)
    val pulse = 0.85f + 0.15f * sin(g.time * 6f)
    drawCircle(Color(0x5540A040), h.radius * u * pulse, c)
    drawCircle(Color(0xFF7FD860), h.radius * u * pulse, c, style = Stroke(u * 0.06f))
    for (i in 0 until 6) {
      val a = i / 6f * 2f * PI.toFloat() + g.time
      val p = c + Offset(cos(a), sin(a)) * (h.radius * u * 0.6f)
      drawThorn(p, u * 0.35f, a)
    }
  }
  for (e in g.enemies) {
    val t = e.telegraph() ?: continue
    drawTelegraph(t, cam)
  }
  for (d in g.drops) {
    if (!cam.visible(d.pos)) continue
    val c = cam.s(d.pos)
    if (d.item == null) {
      for (i in 0 until 3) drawCircle(Palette.Gold, u * 0.12f, c + Offset((i - 1) * u * 0.12f, -i * u * 0.04f))
      drawCircle(Palette.Ink, u * 0.12f, c, style = Stroke(u * 0.03f))
    } else {
      val col = Color(d.item.rarity.color)
      val beam = (1f - (d.age / 1.2f).coerceAtMost(1f)) * 0.6f + 0.25f
      drawRect(col.copy(alpha = beam * 0.5f), Offset(c.x - u * 0.08f, c.y - u * 1.6f), Size(u * 0.16f, u * 1.6f))
      drawItemGlyph(d.item.slot.ordinal, c, u * 0.3f, col)
    }
  }

  // Y-sorted bodies
  val questMarker = g.hero.quest.stage.let { it == QuestStage.NOT_STARTED || it == QuestStage.READY_TO_TURN_IN }
  val bodies = ArrayList<Pair<Float, DrawScope.() -> Unit>>(128)
  for (o in g.world.obstacles) if (cam.visible(o.pos)) bodies += o.pos.y to { drawObstacle(o, cam, ink, g.time, if (g.heroDead) null else g.pos) }
  for (n in g.world.npcs) if (cam.visible(n.pos)) bodies += n.pos.y to { drawNpc(n.kind, cam.s(n.pos), u, ink, g.time, questMarker) }
  for (e in g.enemies) if (e.alive && cam.visible(e.pos)) bodies += e.pos.y to { drawEnemy(e, cam, ink) }
  if (!g.heroDead) bodies += g.pos.y to { drawHero(g, cam, ink) }
  bodies.sortBy { it.first }
  bodies.forEach { it.second(this) }

  // NPC name plates
  for (n in g.world.npcs) {
    if (!cam.visible(n.pos)) continue
    val label = when (n.kind) {
      NpcKind.ELDER -> "Elder Aldous"
      NpcKind.QUARTERMASTER -> "Quartermaster"
      NpcKind.CAMPFIRE -> "Healing Campfire"
    }
    val style = TextStyle(color = Palette.Parchment, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = MedievalFont)
    val layout = tm.measure(label, style, softWrap = false, maxLines = 1)
    val c = cam.s(n.pos)
    val tl = Offset(c.x - layout.size.width / 2f, c.y - u * (if (n.kind == NpcKind.ELDER) 2.3f else 1.75f) - layout.size.height)
    drawRoundRect(
      Color(0xAA1A1208), tl - Offset(6f, 2f), Size(layout.size.width + 12f, layout.size.height + 4f),
      androidx.compose.ui.geometry.CornerRadius(8f, 8f),
    )
    drawText(layout, topLeft = tl)
  }

  // Projectiles & effects
  for (p in g.projectiles) {
    val c = cam.s(p.pos)
    if (p.fromHero) {
      val tail = c - Offset(p.vel.x, p.vel.y) * (u * 0.025f)
      drawLine(Palette.Void.copy(alpha = 0.5f), tail, c, u * 0.3f, StrokeCap.Round)
      drawCircle(Color(0xFF2A0F4A), p.radius * u * 1.1f, c)
      drawCircle(Palette.Void, p.radius * u * 0.7f, c)
    } else {
      drawCircle(Color(0xFF9BD14A), p.radius * u, c)
      drawCircle(Palette.Ink, p.radius * u, c, style = Stroke(u * 0.03f))
    }
  }
  for (fx in g.effects) drawFx(fx.kind, cam.s(fx.pos), fx.angle, fx.radius * u, fx.progress, u)

  // Floating damage numbers & labels
  for (f in g.floats) {
    if (!cam.visible(f.pos)) continue
    val alpha = (1f - f.age / f.duration).coerceIn(0f, 1f)
    val (color, size) = when (f.kind) {
      FloatKind.DAMAGE -> Color.White to 15
      FloatKind.CRIT -> Palette.Gold to 20
      FloatKind.HURT -> Color(0xFFFF5A4A) to 16
      FloatKind.HEAL -> Color(0xFF6BFF7A) to 15
      FloatKind.XP -> Color(0xFFB9A2FF) to 13
      FloatKind.GOLD -> Palette.Gold to 13
      FloatKind.INFO -> Palette.Parchment to 13
    }
    val style = TextStyle(color = color.copy(alpha = alpha), fontSize = size.sp, fontWeight = FontWeight.Black, fontFamily = MedievalFont)
    val layout = tm.measure(f.text, style, softWrap = false, maxLines = 1)
    val c = cam.s(f.pos)
    val tl = Offset(c.x - layout.size.width / 2f, c.y - layout.size.height / 2f)
    drawText(tm, f.text, tl + Offset(2f, 2f), style.copy(color = Color.Black.copy(alpha = alpha * 0.8f)), softWrap = false, maxLines = 1)
    drawText(layout, topLeft = tl)
  }
}

private fun DrawScope.drawGround(world: World, cam: Camera) {
  val u = cam.unit
  val halfW = cam.width / u / 2f + 1
  val halfH = cam.height / u / 2f + 1
  val x0 = floor(cam.center.x - halfW).toInt().coerceAtLeast(0)
  val x1 = ceil(cam.center.x + halfW).toInt().coerceAtMost(world.width.toInt())
  val y0 = floor(cam.center.y - halfH).toInt().coerceAtLeast(0)
  val y1 = ceil(cam.center.y + halfH).toInt().coerceAtMost(world.height.toInt())
  drawRect(GrassA)
  for (ix in x0 until x1) for (iy in y0 until y1) {
    val h = hash(ix, iy)
    val p = Vec2(ix + 0.5f, iy + 0.5f)
    val color = when {
      world.inHubInterior(p) -> if (h and 1 == 0) YardA else YardB
      p.dist(world.bossArena) < world.bossArenaRadius -> Blight
      else -> when ((h ushr 3) % 3) { 0 -> GrassA; 1 -> GrassB; else -> GrassC }
    }
    val tl = Offset(cam.sx(ix.toFloat()), cam.sy(iy.toFloat()))
    drawRect(color, tl, Size(u + 1f, u + 1f))
    if (!world.inHubInterior(p) && (h ushr 6) % 5 == 0) {
      // grass tuft or flower
      val fx = tl.x + ((h ushr 9) % 80) / 100f * u + u * 0.1f
      val fy = tl.y + ((h ushr 14) % 80) / 100f * u + u * 0.1f
      if ((h ushr 20) % 4 == 0) {
        val petal = if ((h ushr 22) % 2 == 0) Color(0xFFF7E27A) else Color(0xFFF4A6C8)
        drawCircle(petal, u * 0.07f, Offset(fx, fy))
      } else {
        val tuft = Color(0xFF34561F)
        drawLine(tuft, Offset(fx, fy), Offset(fx - u * 0.06f, fy - u * 0.16f), u * 0.035f)
        drawLine(tuft, Offset(fx, fy), Offset(fx + u * 0.06f, fy - u * 0.16f), u * 0.035f)
      }
    }
  }
}

private fun DrawScope.drawTrail(world: World, cam: Camera) {
  val u = cam.unit
  val path = Path()
  world.trail.forEachIndexed { i, p -> if (i == 0) path.moveTo(cam.sx(p.x), cam.sy(p.y)) else path.lineTo(cam.sx(p.x), cam.sy(p.y)) }
  drawPath(path, DirtEdge, style = Stroke(u * 2.1f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
  drawPath(path, Dirt, style = Stroke(u * 1.75f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
  // Campfire ring of stones inside the hub
  val c = cam.s(world.campfire)
  drawCircle(Color(0x33FFB347), u * 3.5f, c)
}

private fun DrawScope.drawPalisade(world: World, cam: Camera, ink: Stroke) {
  val u = cam.unit
  for (w in world.walls) {
    val tl = Offset(cam.sx(w.left), cam.sy(w.top))
    val size = Size((w.right - w.left) * u, (w.bottom - w.top) * u)
    if (tl.x > cam.width || tl.y > cam.height || tl.x + size.width < 0 || tl.y + size.height < 0) continue
    drawRect(Log, tl, size)
    val horizontal = size.width > size.height
    val step = u * 0.45f
    if (horizontal) {
      var x = tl.x
      while (x < tl.x + size.width) {
        drawLine(LogDark, Offset(x, tl.y), Offset(x, tl.y + size.height), u * 0.05f)
        val tip = Path().apply { moveTo(x, tl.y); lineTo(x + step / 2f, tl.y - u * 0.35f); lineTo(x + step, tl.y); close() }
        drawPath(tip, Log)
        drawPath(tip, Palette.Ink, style = Stroke(u * 0.04f))
        x += step
      }
    } else {
      var y = tl.y
      while (y < tl.y + size.height) {
        drawLine(LogDark, Offset(tl.x, y), Offset(tl.x + size.width, y), u * 0.05f)
        y += step
      }
    }
    drawRect(Palette.Ink, tl, size, style = ink)
  }
  // Gate posts + banner
  val gx = world.hub.right
  for (gy in listOf(world.gateTop, world.gateBottom)) {
    val c = cam.s(Vec2(gx, gy))
    drawRect(LogDark, Offset(c.x - u * 0.35f, c.y - u * 1.1f), Size(u * 0.7f, u * 1.3f))
    drawRect(Palette.Ink, Offset(c.x - u * 0.35f, c.y - u * 1.1f), Size(u * 0.7f, u * 1.3f), style = ink)
    drawRect(Color(0xFFB8322A), Offset(c.x - u * 0.25f, c.y - u * 1.0f), Size(u * 0.5f, u * 0.7f))
    drawCircle(Palette.Gold, u * 0.12f, Offset(c.x, c.y - u * 0.7f))
  }
}

private fun DrawScope.drawTelegraph(t: Telegraph, cam: Camera) {
  val u = cam.unit
  val fill = Color(0xFFE0302A).copy(alpha = 0.18f + 0.3f * t.progress)
  val edge = Color(0xFFFF6A4A)
  when (t) {
    is Telegraph.Circle -> {
      val c = cam.s(t.center)
      drawCircle(fill, t.radius * u, c)
      drawCircle(Color(0xFFFF3020).copy(alpha = 0.45f), t.radius * u * t.progress, c)
      drawCircle(edge, t.radius * u, c, style = Stroke(u * 0.06f))
    }
    is Telegraph.Line -> {
      val a = cam.s(t.from)
      val b = cam.s(t.to)
      drawLine(fill, a, b, t.width * u, StrokeCap.Round)
      drawLine(Color(0xFFFF3020).copy(alpha = 0.5f), a, a + (b - a) * t.progress, t.width * u * 0.6f, StrokeCap.Round)
    }
    is Telegraph.Arc -> {
      val c = cam.s(t.center)
      val r = t.radius * u
      val start = Math.toDegrees((t.facing - t.arc / 2f).toDouble()).toFloat()
      val sweep = Math.toDegrees(t.arc.toDouble()).toFloat()
      drawArc(fill, start, sweep, true, Offset(c.x - r, c.y - r), Size(r * 2, r * 2))
      drawArc(edge, start, sweep, true, Offset(c.x - r, c.y - r), Size(r * 2, r * 2), style = Stroke(u * 0.05f))
    }
  }
}

private fun DrawScope.drawThorn(p: Offset, len: Float, angle: Float) {
  val tip = p + Offset(cos(angle), sin(angle)) * len
  val side = Offset(-sin(angle), cos(angle)) * (len * 0.25f)
  val path = Path().apply { moveTo(p.x + side.x, p.y + side.y); lineTo(tip.x, tip.y); lineTo(p.x - side.x, p.y - side.y); close() }
  drawPath(path, Color(0xFF3E7A2A))
  drawPath(path, Palette.Ink, style = Stroke(len * 0.08f))
}

private fun DrawScope.shadow(c: Offset, rx: Float, ry: Float = rx * 0.45f) {
  drawOval(Color(0x55000000), Offset(c.x - rx, c.y - ry), Size(rx * 2, ry * 2))
}

private fun DrawScope.drawObstacle(o: Obstacle, cam: Camera, ink: Stroke, time: Float, hero: Vec2?) {
  val u = cam.unit
  val c = cam.s(o.pos)
  val r = o.radius * u
  // Fade a canopy that would hide the hero standing behind (north of) the trunk.
  val canopyAlpha = if (hero != null && hero.y < o.pos.y && hero.y > o.pos.y - 3.4f && abs(hero.x - o.pos.x) < 1.9f) 0.35f else 1f
  when (o.kind) {
    ObstacleKind.TREE -> {
      shadow(c, r * 1.4f)
      drawRect(Color(0xFF6B4423), Offset(c.x - r * 0.3f, c.y - r * 1.4f), Size(r * 0.6f, r * 1.4f))
      drawRect(Palette.Ink, Offset(c.x - r * 0.3f, c.y - r * 1.4f), Size(r * 0.6f, r * 1.4f), style = ink)
      val greens = listOf(Color(0xFF2F6B2A), Color(0xFF3B7F31), Color(0xFF285E24))
      val top = c + Offset(0f, -r * 2.3f)
      val blobs = listOf(Offset(-r * 0.7f, r * 0.2f), Offset(r * 0.7f, r * 0.2f), Offset(0f, -r * 0.5f), Offset(0f, r * 0.35f))
      for (b in blobs) drawCircle(Palette.Ink, r * 1.05f + u * 0.03f, top + b, alpha = canopyAlpha)
      blobs.forEachIndexed { i, b -> drawCircle(greens[(i + o.variant) % 3], r * 1.05f, top + b, alpha = canopyAlpha) }
      drawCircle(Color(0x33FFFFFF), r * 0.45f, top + Offset(-r * 0.35f, -r * 0.6f), alpha = canopyAlpha)
    }
    ObstacleKind.PINE -> {
      shadow(c, r * 1.2f)
      drawRect(Color(0xFF5A3A1E), Offset(c.x - r * 0.2f, c.y - r * 0.8f), Size(r * 0.4f, r * 0.8f))
      for (i in 0 until 3) {
        val w = r * (1.6f - i * 0.35f)
        val base = c.y - r * (0.6f + i * 0.9f)
        val tri = Path().apply { moveTo(c.x - w, base); lineTo(c.x, base - r * 1.5f); lineTo(c.x + w, base); close() }
        drawPath(tri, if (i % 2 == 0) Color(0xFF1F4D2B) else Color(0xFF265A31), alpha = canopyAlpha)
        drawPath(tri, Palette.Ink, style = ink, alpha = canopyAlpha)
      }
    }
    ObstacleKind.ROCK -> {
      shadow(c, r * 1.1f)
      val path = Path().apply {
        moveTo(c.x - r, c.y); lineTo(c.x - r * 0.7f, c.y - r * 0.9f); lineTo(c.x + r * 0.2f, c.y - r * 1.1f)
        lineTo(c.x + r, c.y - r * 0.4f); lineTo(c.x + r * 0.9f, c.y + r * 0.2f); close()
      }
      drawPath(path, Color(0xFF8A8F94))
      drawLine(Color(0xFFB4B9BE), Offset(c.x - r * 0.5f, c.y - r * 0.7f), Offset(c.x + r * 0.1f, c.y - r * 0.9f), u * 0.06f)
      drawPath(path, Palette.Ink, style = ink)
    }
    ObstacleKind.BUSH -> {
      shadow(c, r * 1.2f)
      for (b in listOf(Offset(-r * 0.6f, 0f), Offset(r * 0.6f, 0f), Offset(0f, -r * 0.5f))) {
        drawCircle(Palette.Ink, r * 0.8f + u * 0.03f, c + b + Offset(0f, -r * 0.3f))
      }
      for (b in listOf(Offset(-r * 0.6f, 0f), Offset(r * 0.6f, 0f), Offset(0f, -r * 0.5f))) {
        drawCircle(Color(0xFF3F8A34), r * 0.8f, c + b + Offset(0f, -r * 0.3f))
      }
      drawCircle(Color(0xFFC0392B), u * 0.06f, c + Offset(-r * 0.3f, -r * 0.5f))
      drawCircle(Color(0xFFC0392B), u * 0.06f, c + Offset(r * 0.4f, -r * 0.2f))
    }
    ObstacleKind.TENT -> {
      shadow(c, r * 1.3f)
      val colors = listOf(Color(0xFFB8322A), Color(0xFF2B5DA8), Color(0xFF3B7F31))
      val tent = Path().apply { moveTo(c.x - r * 1.2f, c.y + r * 0.4f); lineTo(c.x, c.y - r * 1.4f); lineTo(c.x + r * 1.2f, c.y + r * 0.4f); close() }
      drawPath(tent, Palette.Parchment)
      val stripe = Path().apply { moveTo(c.x - r * 0.4f, c.y + r * 0.4f); lineTo(c.x, c.y - r * 1.4f); lineTo(c.x + r * 0.4f, c.y + r * 0.4f); close() }
      drawPath(stripe, colors[o.variant % 3])
      val door = Path().apply { moveTo(c.x - r * 0.25f, c.y + r * 0.4f); lineTo(c.x, c.y - r * 0.3f); lineTo(c.x + r * 0.25f, c.y + r * 0.4f); close() }
      drawPath(door, Color(0xFF2A1A0C))
      drawPath(tent, Palette.Ink, style = ink)
      drawLine(Palette.Ink, Offset(c.x, c.y - r * 1.4f), Offset(c.x, c.y - r * 1.9f), u * 0.05f)
      drawRect(colors[(o.variant + 1) % 3], Offset(c.x, c.y - r * 1.9f), Size(r * 0.45f, r * 0.28f))
    }
    ObstacleKind.STALL -> {
      shadow(c, r * 1.4f)
      drawRect(Log, Offset(c.x - r * 1.3f, c.y - r * 0.6f), Size(r * 2.6f, r * 0.8f))
      drawRect(Palette.Ink, Offset(c.x - r * 1.3f, c.y - r * 0.6f), Size(r * 2.6f, r * 0.8f), style = ink)
      for (i in 0 until 5) {
        drawRect(
          if (i % 2 == 0) Color(0xFFD8B04A) else Color(0xFF2B5DA8),
          Offset(c.x - r * 1.4f + i * r * 0.56f, c.y - r * 1.9f), Size(r * 0.56f, r * 0.5f),
        )
      }
      drawRect(Palette.Ink, Offset(c.x - r * 1.4f, c.y - r * 1.9f), Size(r * 2.8f, r * 0.5f), style = ink)
      drawLine(LogDark, Offset(c.x - r * 1.2f, c.y - r * 1.4f), Offset(c.x - r * 1.2f, c.y - r * 0.6f), u * 0.06f)
      drawLine(LogDark, Offset(c.x + r * 1.2f, c.y - r * 1.4f), Offset(c.x + r * 1.2f, c.y - r * 0.6f), u * 0.06f)
      // wares
      drawCircle(Color(0xFFC0392B), u * 0.1f, Offset(c.x - r * 0.6f, c.y - r * 0.7f))
      drawCircle(Color(0xFF3D7BFF), u * 0.1f, Offset(c.x - r * 0.2f, c.y - r * 0.7f))
      drawRect(Color(0xFFB0B6BC), Offset(c.x + r * 0.2f, c.y - r * 0.85f), Size(u * 0.35f, u * 0.08f))
    }
    ObstacleKind.THORNS -> {
      shadow(c, r * 1.1f)
      drawCircle(Color(0xFF3A2440), r * 0.8f, c + Offset(0f, -r * 0.3f))
      for (i in 0 until 7) {
        val a = -PI.toFloat() / 2f + (i - 3) * 0.45f + sin(time * 1.5f + o.variant + i) * 0.05f
        drawThorn(c + Offset(0f, -r * 0.3f), r * 1.2f, a)
      }
    }
  }
}

fun DrawScope.drawNpc(kind: NpcKind, c: Offset, u: Float, ink: Stroke, time: Float, questMarker: Boolean = false) {
  when (kind) {
    NpcKind.CAMPFIRE -> {
      drawCircle(Color(0x44FFB347), u * (1.1f + 0.08f * sin(time * 7f)), c)
      for (i in 0 until 7) {
        val a = i / 7f * 2f * PI.toFloat()
        drawCircle(Color(0xFF7E7E7E), u * 0.13f, c + Offset(cos(a), sin(a) * 0.6f) * (u * 0.55f))
      }
      drawLine(LogDark, c + Offset(-u * 0.4f, u * 0.1f), c + Offset(u * 0.4f, -u * 0.05f), u * 0.16f, StrokeCap.Round)
      drawLine(Log, c + Offset(-u * 0.4f, -u * 0.05f), c + Offset(u * 0.4f, u * 0.1f), u * 0.16f, StrokeCap.Round)
      val flick = sin(time * 11f) * u * 0.06f
      val outer = Path().apply {
        moveTo(c.x - u * 0.35f, c.y); quadraticTo(c.x - u * 0.3f, c.y - u * 0.6f, c.x + flick, c.y - u * 1.0f)
        quadraticTo(c.x + u * 0.3f, c.y - u * 0.6f, c.x + u * 0.35f, c.y); close()
      }
      drawPath(outer, Color(0xFFF0582A))
      val inner = Path().apply {
        moveTo(c.x - u * 0.18f, c.y); quadraticTo(c.x - u * 0.15f, c.y - u * 0.35f, c.x - flick, c.y - u * 0.6f)
        quadraticTo(c.x + u * 0.15f, c.y - u * 0.35f, c.x + u * 0.18f, c.y); close()
      }
      drawPath(inner, Color(0xFFFFD34A))
    }
    NpcKind.ELDER -> {
      shadow(c, u * 0.45f)
      val bob = sin(time * 2f) * u * 0.02f
      val body = c + Offset(0f, -u * 0.45f + bob)
      drawLine(Color(0xFF6B4423), c + Offset(u * 0.45f, 0f), c + Offset(u * 0.55f, -u * 1.3f), u * 0.08f, StrokeCap.Round)
      drawCircle(Color(0xFF7FD860), u * 0.09f, c + Offset(u * 0.55f, -u * 1.35f))
      drawOval(Color(0xFF6E4B2A), Offset(body.x - u * 0.42f, body.y - u * 0.35f), Size(u * 0.84f, u * 0.8f))
      drawOval(Palette.Ink, Offset(body.x - u * 0.42f, body.y - u * 0.35f), Size(u * 0.84f, u * 0.8f), style = ink)
      val head = body + Offset(0f, -u * 0.5f)
      drawCircle(Color(0xFF9AA0A6), u * 0.32f, head)
      drawOval(Color.White, Offset(head.x - u * 0.08f, head.y - u * 0.32f), Size(u * 0.16f, u * 0.5f))
      drawOval(Color(0xFF222222), Offset(head.x - u * 0.24f, head.y - u * 0.25f), Size(u * 0.12f, u * 0.32f))
      drawOval(Color(0xFF222222), Offset(head.x + u * 0.12f, head.y - u * 0.25f), Size(u * 0.12f, u * 0.32f))
      drawCircle(Palette.Ink, u * 0.32f, head, style = ink)
      drawCircle(Color.Black, u * 0.05f, head + Offset(0f, u * 0.2f))
      // spectacles
      drawCircle(Palette.Gold, u * 0.07f, head + Offset(-u * 0.13f, -u * 0.02f), style = Stroke(u * 0.025f))
      drawCircle(Palette.Gold, u * 0.07f, head + Offset(u * 0.13f, -u * 0.02f), style = Stroke(u * 0.025f))
      if (questMarker) drawQuestMarker(head + Offset(0f, -u * 0.75f + sin(time * 3f) * u * 0.08f), u)
    }
    NpcKind.QUARTERMASTER -> {
      shadow(c, u * 0.45f)
      val body = c + Offset(0f, -u * 0.4f)
      for (i in 0 until 9) {
        val a = PI.toFloat() + i / 8f * PI.toFloat()
        drawThornSpike(body, u * 0.62f, a, Color(0xFF5A3A1E))
      }
      drawCircle(Color(0xFF8A5A30), u * 0.42f, body)
      drawCircle(Palette.Ink, u * 0.42f, body, style = ink)
      drawRect(Color(0xFFE8E2D0), Offset(body.x - u * 0.22f, body.y - u * 0.05f), Size(u * 0.44f, u * 0.42f))
      drawCircle(Color(0xFFF0C9A0), u * 0.22f, body + Offset(u * 0.18f, -u * 0.15f))
      drawCircle(Color.Black, u * 0.04f, body + Offset(u * 0.25f, -u * 0.2f))
      drawCircle(Color.Black, u * 0.05f, body + Offset(u * 0.38f, -u * 0.1f))
      drawCircle(Palette.Gold, u * 0.14f, body + Offset(-u * 0.55f, u * 0.2f))
      drawCircle(Palette.Ink, u * 0.14f, body + Offset(-u * 0.55f, u * 0.2f), style = Stroke(u * 0.03f))
    }
  }
}

private fun DrawScope.drawThornSpike(center: Offset, len: Float, a: Float, color: Color) {
  val tip = center + Offset(cos(a), sin(a)) * len
  val side = Offset(-sin(a), cos(a)) * (len * 0.18f)
  val base = center + Offset(cos(a), sin(a)) * (len * 0.4f)
  val path = Path().apply { moveTo(base.x + side.x, base.y + side.y); lineTo(tip.x, tip.y); lineTo(base.x - side.x, base.y - side.y); close() }
  drawPath(path, color)
  drawPath(path, Palette.Ink, style = Stroke(len * 0.05f))
}

private fun DrawScope.drawQuestMarker(c: Offset, u: Float) {
  val path = Path().apply {
    moveTo(c.x - u * 0.12f, c.y - u * 0.35f); lineTo(c.x + u * 0.12f, c.y - u * 0.35f); lineTo(c.x + u * 0.06f, c.y); lineTo(c.x - u * 0.06f, c.y); close()
  }
  drawPath(path, Palette.Gold)
  drawPath(path, Palette.Ink, style = Stroke(u * 0.03f))
  drawCircle(Palette.Gold, u * 0.07f, c + Offset(0f, u * 0.13f))
  drawCircle(Palette.Ink, u * 0.07f, c + Offset(0f, u * 0.13f), style = Stroke(u * 0.03f))
}

private fun DrawScope.drawEnemy(e: Enemy, cam: Camera, ink: Stroke) {
  val u = cam.unit
  val c = cam.s(e.pos)
  val r = e.type.radius * u
  val right = cos(e.facing) >= 0f
  val moving = e.state == AiState.CHASE || e.state == AiState.RETURN || e.state == AiState.LUNGING
  val bob = if (moving) abs(sin(e.animTime * 12f)) * u * 0.06f else 0f
  val squash = if (e.state == AiState.WINDUP) 1f - 0.12f * sin(e.animTime * 30f) else 1f
  shadow(c, r * 1.1f)
  if (e.type.isBoss) drawCircle(Color(0x449BD14A), r * (1.8f + 0.1f * sin(e.animTime * 4f)), c + Offset(0f, -r * 0.3f))
  translate(c.x, c.y - bob) {
    scale(if (right) 1f else -1f, squash, pivot = Offset.Zero) {
      when (e.type) {
        EnemyType.BRIAR_RAT -> drawRat(r, ink, e.animTime)
        EnemyType.BRIAR_TOAD -> drawToad(r, ink)
        EnemyType.BRIAR_BOAR -> drawBoar(r, ink)
        EnemyType.GRIMFANG -> drawStoat(r, ink, e.enraged)
      }
    }
  }
  if (e.hitFlash > 0f) drawCircle(Color.White.copy(alpha = 0.5f), r * 1.1f, c + Offset(0f, -r * 0.5f))
  if (e.stunTimer > 0f) {
    for (i in 0 until 3) {
      val a = e.animTime * 5f + i * 2.1f
      drawCircle(Palette.Gold, u * 0.07f, c + Offset(cos(a) * r * 0.8f, -r * 2.0f + sin(a) * r * 0.25f))
    }
  }
  if (e.slowTimer > 0f) drawCircle(Color(0x6640A040), r * 1.2f, c, style = Stroke(u * 0.05f))
  if (!e.type.isBoss && e.hp < e.type.maxHp) {
    val w = u * 0.9f
    val top = Offset(c.x - w / 2f, c.y - r * 2.4f - u * 0.1f)
    drawRect(Palette.Ink, top - Offset(2f, 2f), Size(w + 4f, u * 0.12f + 4f))
    drawRect(Color(0xFF5A1010), top, Size(w, u * 0.12f))
    drawRect(Palette.Blood, top, Size(w * (e.hp / e.type.maxHp), u * 0.12f))
  }
}

private fun DrawScope.drawRat(r: Float, ink: Stroke, t: Float) {
  val tail = Path().apply { moveTo(-r * 0.8f, -r * 0.4f); quadraticTo(-r * 1.8f, -r * (0.2f + 0.3f * sin(t * 8f)), -r * 2.0f, -r * 1.0f) }
  drawPath(tail, Color(0xFFE8A0A0), style = Stroke(r * 0.14f, cap = StrokeCap.Round))
  drawOval(Color(0xFF7C7469), Offset(-r, -r * 1.3f), Size(r * 2f, r * 1.3f))
  drawOval(Palette.Ink, Offset(-r, -r * 1.3f), Size(r * 2f, r * 1.3f), style = ink)
  for (i in 0 until 4) drawThornSpike(Offset(-r * 0.4f + i * r * 0.3f, -r * 1.0f), r * 0.9f, -PI.toFloat() / 2f - 0.3f + i * 0.15f, Color(0xFF4F8A35))
  drawCircle(Color(0xFF8C8478), r * 0.55f, Offset(r * 0.85f, -r * 0.85f))
  drawCircle(Palette.Ink, r * 0.55f, Offset(r * 0.85f, -r * 0.85f), style = ink)
  drawCircle(Color(0xFFE8A0A0), r * 0.25f, Offset(r * 0.6f, -r * 1.35f))
  drawCircle(Color(0xFFE02020), r * 0.12f, Offset(r * 1.05f, -r * 0.95f))
  drawCircle(Color(0xFF301010), r * 0.1f, Offset(r * 1.4f, -r * 0.75f))
}

private fun DrawScope.drawToad(r: Float, ink: Stroke) {
  drawOval(Color(0xFF5E8F3A), Offset(-r * 1.1f, -r * 1.3f), Size(r * 2.2f, r * 1.5f))
  drawOval(Palette.Ink, Offset(-r * 1.1f, -r * 1.3f), Size(r * 2.2f, r * 1.5f), style = ink)
  drawOval(Color(0xFFD8D890), Offset(-r * 0.6f, -r * 0.55f), Size(r * 1.4f, r * 0.55f))
  for (b in listOf(Offset(-r * 0.5f, -r * 1.0f), Offset(r * 0.1f, -r * 1.1f), Offset(-r * 0.1f, -r * 0.75f))) drawCircle(Color(0xFF3F6B25), r * 0.13f, b)
  for (x in listOf(r * 0.2f, r * 0.75f)) {
    drawCircle(Color(0xFFF2D43A), r * 0.24f, Offset(x, -r * 1.3f))
    drawCircle(Palette.Ink, r * 0.24f, Offset(x, -r * 1.3f), style = Stroke(r * 0.07f))
    drawCircle(Color.Black, r * 0.1f, Offset(x + r * 0.05f, -r * 1.3f))
  }
  drawArc(Palette.Ink, 10f, 120f, false, Offset(r * 0.1f, -r * 1.0f), Size(r * 1.0f, r * 0.4f), style = Stroke(r * 0.08f))
}

private fun DrawScope.drawBoar(r: Float, ink: Stroke) {
  drawOval(Color(0xFF6B4A32), Offset(-r * 1.1f, -r * 1.5f), Size(r * 2.1f, r * 1.4f))
  drawOval(Palette.Ink, Offset(-r * 1.1f, -r * 1.5f), Size(r * 2.1f, r * 1.4f), style = ink)
  for (i in 0 until 6) drawThornSpike(Offset(-r * 0.7f + i * r * 0.25f, -r * 1.35f), r * 0.6f, -PI.toFloat() / 2f - 0.4f + i * 0.08f, Color(0xFF3A2414))
  drawOval(Color(0xFF7A5640), Offset(r * 0.4f, -r * 1.3f), Size(r * 0.9f, r * 0.8f))
  drawOval(Palette.Ink, Offset(r * 0.4f, -r * 1.3f), Size(r * 0.9f, r * 0.8f), style = ink)
  drawOval(Color(0xFFD99A8A), Offset(r * 1.05f, -r * 1.05f), Size(r * 0.4f, r * 0.35f))
  val tusk = Path().apply { moveTo(r * 0.95f, -r * 0.65f); quadraticTo(r * 1.35f, -r * 0.55f, r * 1.4f, -r * 1.05f); lineTo(r * 1.2f, -r * 0.7f); close() }
  drawPath(tusk, Color(0xFFF7F0DC))
  drawPath(tusk, Palette.Ink, style = Stroke(r * 0.05f))
  drawCircle(Color(0xFFFF3A2A), r * 0.09f, Offset(r * 0.85f, -r * 1.1f))
  for (x in listOf(-r * 0.7f, -r * 0.2f, r * 0.3f, r * 0.7f)) drawRect(Color(0xFF3A2414), Offset(x - r * 0.1f, -r * 0.2f), Size(r * 0.2f, r * 0.25f))
}

private fun DrawScope.drawStoat(r: Float, ink: Stroke, enraged: Boolean) {
  val fur = if (enraged) Color(0xFF7A3A5A) else Color(0xFF6A5A70)
  val body = Path().apply {
    moveTo(-r * 1.6f, -r * 0.4f); quadraticTo(-r * 0.4f, -r * 1.8f, r * 0.9f, -r * 1.3f)
    quadraticTo(r * 1.3f, -r * 0.6f, r * 0.6f, -r * 0.1f); quadraticTo(-r * 0.4f, r * 0.1f, -r * 1.6f, -r * 0.4f); close()
  }
  drawPath(body, fur)
  drawPath(body, Palette.Ink, style = ink)
  drawLine(Color(0xFF2A1A2A), Offset(-r * 1.5f, -r * 0.4f), Offset(-r * 2.1f, -r * 0.9f), r * 0.28f, StrokeCap.Round)
  drawOval(Color(0xFFE8E0D0), Offset(r * 0.1f, -r * 0.9f), Size(r * 0.8f, r * 0.6f))
  drawCircle(fur, r * 0.55f, Offset(r * 0.95f, -r * 1.45f))
  drawCircle(Palette.Ink, r * 0.55f, Offset(r * 0.95f, -r * 1.45f), style = ink)
  drawCircle(Color(0xFFFF2020), r * 0.12f, Offset(r * 1.15f, -r * 1.55f))
  drawCircle(Color(0xFF9BD14A), r * 0.07f, Offset(r * 0.8f, -r * 1.55f))
  // crown of thorns
  for (i in 0 until 5) drawThornSpike(Offset(r * 0.95f, -r * 1.75f), r * 0.75f, -PI.toFloat() / 2f + (i - 2) * 0.35f, Color(0xFF4A2A4A))
  // fangs
  drawLine(Color.White, Offset(r * 1.25f, -r * 1.15f), Offset(r * 1.3f, -r * 0.95f), r * 0.07f)
  drawLine(Color.White, Offset(r * 1.4f, -r * 1.2f), Offset(r * 1.45f, -r * 1.0f), r * 0.07f)
}

private fun DrawScope.drawHero(g: GameEngine, cam: Camera, ink: Stroke) {
  val u = cam.unit
  val c = cam.s(g.pos)
  val r = GameEngine.HERO_RADIUS * u
  val right = cos(g.facing) >= 0f
  val bob = if (g.walking) abs(sin(g.time * 13f)) * u * 0.07f else 0f
  shadow(c, r * 1.2f)
  if (g.aegisTimer > 0f) {
    drawCircle(Palette.Gold.copy(alpha = 0.22f), r * 2.4f, c + Offset(0f, -r))
    drawCircle(Palette.Gold, r * 2.4f, c + Offset(0f, -r), style = Stroke(u * 0.06f))
  }
  translate(c.x, c.y - bob) {
    scale(if (right) 1f else -1f, 1f, pivot = Offset.Zero) {
      when (g.hero.heroClass) {
        HeroClass.PALADIN -> drawCatPaladin(r, ink)
        HeroClass.WARLOCK -> drawMoleWarlock(r, ink, g.time)
      }
    }
  }
  // Facing pointer, so aim is readable.
  val tip = c + Offset(cos(g.facing), sin(g.facing)) * (u * 0.85f)
  drawCircle(Palette.Gold.copy(alpha = 0.7f), u * 0.06f, tip)
}

/** Portrait/body of the Ginger Cat Paladin, centred on the feet at (0,0), facing right. */
fun DrawScope.drawCatPaladin(r: Float, ink: Stroke) {
  // cape
  val cape = Path().apply { moveTo(-r * 0.5f, -r * 1.9f); lineTo(-r * 1.15f, -r * 0.1f); lineTo(r * 0.1f, -r * 0.2f); close() }
  drawPath(cape, Color(0xFFB8322A))
  drawPath(cape, Palette.Ink, style = ink)
  // body w/ armour
  drawOval(Color(0xFFF08A24), Offset(-r * 0.8f, -r * 1.8f), Size(r * 1.6f, r * 1.8f))
  drawOval(Color(0xFFC9D1D9), Offset(-r * 0.6f, -r * 1.55f), Size(r * 1.2f, r * 1.1f))
  drawOval(Palette.Ink, Offset(-r * 0.8f, -r * 1.8f), Size(r * 1.6f, r * 1.8f), style = ink)
  drawLine(Palette.Gold, Offset(0f, -r * 1.45f), Offset(0f, -r * 0.6f), r * 0.12f)
  drawLine(Palette.Gold, Offset(-r * 0.3f, -r * 1.1f), Offset(r * 0.3f, -r * 1.1f), r * 0.12f)
  // head
  val head = Offset(r * 0.15f, -r * 2.35f)
  for (dx in listOf(-r * 0.45f, r * 0.35f)) {
    val ear = Path().apply { moveTo(head.x + dx - r * 0.2f, head.y - r * 0.4f); lineTo(head.x + dx, head.y - r * 1.0f); lineTo(head.x + dx + r * 0.25f, head.y - r * 0.35f); close() }
    drawPath(ear, Color(0xFFF08A24))
    drawPath(ear, Palette.Ink, style = ink)
  }
  drawCircle(Color(0xFFF08A24), r * 0.7f, head)
  drawLine(Color(0xFFC0601A), head + Offset(-r * 0.2f, -r * 0.65f), head + Offset(-r * 0.1f, -r * 0.35f), r * 0.1f)
  drawLine(Color(0xFFC0601A), head + Offset(r * 0.1f, -r * 0.68f), head + Offset(r * 0.1f, -r * 0.38f), r * 0.1f)
  drawOval(Color(0xFFFFF1DC), Offset(head.x - r * 0.05f, head.y - r * 0.05f), Size(r * 0.75f, r * 0.55f))
  drawCircle(Palette.Ink, r * 0.7f, head, style = ink)
  drawCircle(Color(0xFF2A7A2A), r * 0.13f, head + Offset(r * 0.32f, -r * 0.15f))
  drawCircle(Color.Black, r * 0.07f, head + Offset(r * 0.36f, -r * 0.15f))
  drawCircle(Color(0xFFE87A9A), r * 0.08f, head + Offset(r * 0.62f, r * 0.08f))
  drawLine(Palette.Ink, head + Offset(r * 0.6f, r * 0.15f), head + Offset(r * 1.0f, r * 0.05f), r * 0.03f)
  drawLine(Palette.Ink, head + Offset(r * 0.6f, r * 0.2f), head + Offset(r * 1.0f, r * 0.3f), r * 0.03f)
  // sword
  rotate(-35f, pivot = Offset(r * 0.8f, -r * 0.9f)) {
    drawRect(Color(0xFFE6EBF0), Offset(r * 0.72f, -r * 2.9f), Size(r * 0.18f, r * 2.0f))
    drawRect(Palette.Ink, Offset(r * 0.72f, -r * 2.9f), Size(r * 0.18f, r * 2.0f), style = Stroke(r * 0.06f))
    drawRect(Palette.Gold, Offset(r * 0.45f, -r * 0.95f), Size(r * 0.72f, r * 0.14f))
    drawRect(Color(0xFF6B4423), Offset(r * 0.73f, -r * 0.82f), Size(r * 0.16f, r * 0.35f))
  }
}

/** Portrait/body of the Mole Warlock, centred on the feet at (0,0), facing right. */
fun DrawScope.drawMoleWarlock(r: Float, ink: Stroke, time: Float) {
  // staff
  drawLine(Color(0xFF5A3A1E), Offset(r * 0.95f, -r * 0.1f), Offset(r * 1.15f, -r * 3.1f), r * 0.16f, StrokeCap.Round)
  drawCircle(Palette.Void.copy(alpha = 0.35f), r * (0.55f + 0.08f * sin(time * 5f)), Offset(r * 1.15f, -r * 3.25f))
  drawCircle(Palette.Void, r * 0.28f, Offset(r * 1.15f, -r * 3.25f))
  drawCircle(Palette.Ink, r * 0.28f, Offset(r * 1.15f, -r * 3.25f), style = Stroke(r * 0.06f))
  // robe
  val robe = Path().apply { moveTo(-r * 0.9f, 0f); lineTo(-r * 0.55f, -r * 1.9f); lineTo(r * 0.6f, -r * 1.9f); lineTo(r * 0.9f, 0f); close() }
  drawPath(robe, Color(0xFF4B2C7A))
  drawPath(robe, Palette.Ink, style = ink)
  drawLine(Palette.Gold, Offset(-r * 0.75f, -r * 0.15f), Offset(r * 0.75f, -r * 0.15f), r * 0.1f)
  for (i in 0 until 3) drawCircle(Palette.Gold, r * 0.07f, Offset(-r * 0.3f + i * r * 0.3f, -r * 0.9f))
  // head (mole)
  val head = Offset(r * 0.1f, -r * 2.3f)
  drawCircle(Color(0xFF3B3236), r * 0.68f, head)
  drawCircle(Palette.Ink, r * 0.68f, head, style = ink)
  // hood
  drawArc(Color(0xFF3A2160), 180f, 180f, true, Offset(head.x - r * 0.8f, head.y - r * 0.85f), Size(r * 1.6f, r * 1.3f))
  val tip = Path().apply { moveTo(head.x - r * 0.6f, head.y - r * 0.5f); lineTo(head.x - r * 1.2f, head.y - r * 1.3f); lineTo(head.x - r * 0.1f, head.y - r * 0.8f); close() }
  drawPath(tip, Color(0xFF3A2160))
  drawPath(tip, Palette.Ink, style = Stroke(r * 0.06f))
  drawArc(Palette.Ink, 180f, 180f, true, Offset(head.x - r * 0.8f, head.y - r * 0.85f), Size(r * 1.6f, r * 1.3f), style = ink)
  // pink star nose + tiny eye + claws
  drawCircle(Color(0xFFF49AB0), r * 0.2f, head + Offset(r * 0.72f, r * 0.12f))
  for (i in 0 until 5) {
    val a = i / 5f * 2f * PI.toFloat()
    drawCircle(Color(0xFFF49AB0), r * 0.08f, head + Offset(r * 0.72f, r * 0.12f) + Offset(cos(a), sin(a)) * (r * 0.2f))
  }
  drawCircle(Color.Black, r * 0.06f, head + Offset(r * 0.35f, -r * 0.1f))
  drawOval(Color(0xFFF2C6CF), Offset(r * 0.6f, -r * 1.35f), Size(r * 0.42f, r * 0.3f))
}

private fun DrawScope.drawItemGlyph(slot: Int, c: Offset, s: Float, col: Color) {
  val path = Path().apply { moveTo(c.x, c.y - s); lineTo(c.x + s * 0.8f, c.y); lineTo(c.x, c.y + s * 0.6f); lineTo(c.x - s * 0.8f, c.y); close() }
  drawPath(path, col)
  drawPath(path, Palette.Ink, style = Stroke(s * 0.15f))
  drawCircle(Color.White.copy(alpha = 0.7f), s * 0.18f, c + Offset(-s * 0.2f, -s * 0.3f))
}

private fun DrawScope.drawFx(kind: FxKind, c: Offset, angle: Float, r: Float, p: Float, u: Float) {
  val fade = 1f - p
  when (kind) {
    FxKind.CLEAVE -> {
      val start = Math.toDegrees(angle.toDouble()).toFloat() - 72f
      drawArc(Palette.Gold.copy(alpha = 0.55f * fade), start, 144f * (0.4f + 0.6f * p), true, Offset(c.x - r, c.y - r), Size(r * 2, r * 2))
      drawArc(Color.White.copy(alpha = fade), start, 144f * (0.4f + 0.6f * p), false, Offset(c.x - r, c.y - r), Size(r * 2, r * 2), style = Stroke(u * 0.12f))
    }
    FxKind.SLAM -> {
      drawCircle(Palette.Gold.copy(alpha = 0.35f * fade), r * p, c)
      drawCircle(Color.White.copy(alpha = fade), r * p, c, style = Stroke(u * 0.15f * fade + 1f))
      for (i in 0 until 8) {
        val a = i / 8f * 2f * PI.toFloat()
        drawLine(Palette.Gold.copy(alpha = fade), c + Offset(cos(a), sin(a)) * (r * p * 0.5f), c + Offset(cos(a), sin(a)) * (r * p), u * 0.08f)
      }
    }
    FxKind.NOVA -> {
      drawCircle(Palette.Void.copy(alpha = 0.35f * fade), r * p, c)
      drawCircle(Color(0xFFE0B0FF).copy(alpha = fade), r * p, c, style = Stroke(u * 0.12f))
    }
    FxKind.DASH -> {
      for (i in 0 until 3) {
        val back = c - Offset(cos(angle), sin(angle)) * (u * (0.4f + i * 0.4f))
        drawLine(Color.White.copy(alpha = fade * 0.6f), back + Offset(0f, -u * (0.3f + i * 0.2f)), back + Offset(-cos(angle) * u * 0.6f, -u * (0.3f + i * 0.2f)), u * 0.06f)
      }
    }
    FxKind.BLINK -> {
      drawOval(Color(0xFF5A3A1E).copy(alpha = fade), Offset(c.x - u * 0.7f, c.y - u * 0.25f), Size(u * 1.4f, u * 0.5f))
      for (i in 0 until 6) {
        val a = i / 6f * 2f * PI.toFloat()
        drawCircle(Color(0xFF8A6A40).copy(alpha = fade), u * 0.1f, c + Offset(cos(a) * u * 0.8f * p, -abs(sin(a)) * u * 0.8f * p))
      }
    }
    FxKind.LEVEL_UP -> {
      drawCircle(Palette.Gold.copy(alpha = 0.3f * fade), r * (0.5f + p), c + Offset(0f, -u * 0.5f))
      drawRect(Palette.Gold.copy(alpha = 0.35f * fade), Offset(c.x - u * 0.5f, c.y - u * 4f * p - u), Size(u, u * 4f * p + u))
    }
    FxKind.HEAL -> {
      for (i in 0 until 5) {
        val a = i / 5f * 2f * PI.toFloat()
        val pt = c + Offset(cos(a) * r * 0.6f, -u * 1.5f * p - u * 0.3f)
        drawLine(Color(0xFF6BFF7A).copy(alpha = fade), pt - Offset(u * 0.1f, 0f), pt + Offset(u * 0.1f, 0f), u * 0.05f)
        drawLine(Color(0xFF6BFF7A).copy(alpha = fade), pt - Offset(0f, u * 0.1f), pt + Offset(0f, u * 0.1f), u * 0.05f)
      }
    }
    FxKind.BOSS_SLAM -> {
      drawCircle(Color(0xFF9BD14A).copy(alpha = 0.45f * fade), r * (0.6f + 0.4f * p), c)
      drawCircle(Color(0xFF4A2A4A).copy(alpha = fade), r * (0.6f + 0.4f * p), c, style = Stroke(u * 0.15f))
    }
    FxKind.DEATH_PUFF -> {
      for (i in 0 until 6) {
        val a = i / 6f * 2f * PI.toFloat()
        drawCircle(Color(0xFFCCCCCC).copy(alpha = fade * 0.8f), u * 0.2f * (1f + p), c + Offset(cos(a), sin(a)) * (r * p))
      }
    }
  }
}
