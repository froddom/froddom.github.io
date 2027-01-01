package com.example.froddom.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Session 44: the HUD's symbols drawn as vectors, so they never depend on a fallback font. On some web browsers the Noto Symbols /
 * Color Emoji fallbacks are not used and every ⚔ ⚱ 🌀 ✋ ● ◆ came out as a missing-glyph box. Each [Glyph] owns the characters it
 * replaces; [GlyphIcon] draws one on its own and [GlyphText] swaps them for inline vectors inside a line of text.
 */
enum class Glyph(vararg val chars: String) {
  SWORDS("⚔"), STARBURST("✷"), HOLY_CROSS("✙"), CHEVRONS("»"), SPARK("✦"), FLOWER("❋"), RINGS("◎"), ZIGZAG("↯"), ORB("◉"),
  SPIRAL("🌀"), SUNBURST("❂"), LEAP("⤼"), CADUCEUS("⚚"), FAN("⁂"), CLOUD("☁"), ARROW("➶"),
  FLASK("⚱"), HAND("✋"), COIN("●"), SHARD("◆"), MAGNIFIER("🔍"), PACK("🎒"), PAUSE("⏸"), WARNING("⚠"), GEAR("⚙"),
  STAR("★"), CHECK("✔", "✓"), DICE("🎲"), LOCK("🔒"), TROPHY("🏆");

  companion object {
    private val byChar: Map<String, Glyph> = entries.flatMap { g -> g.chars.map { it to g } }.toMap()

    /** The glyph drawn for [text] (one symbol, an emoji presentation selector allowed), or null. */
    fun of(text: String): Glyph? = byChar[text.replace(VS16, "").trim()]

    /** Every character [GlyphText] draws as a vector. */
    val handled: Set<String> get() = byChar.keys

    internal const val VS16 = "\uFE0F"
  }
}

/** Session 44: one [glyph] in [tint], filling [size] (a square). */
@Composable
fun GlyphIcon(glyph: Glyph, tint: Color, size: Dp, modifier: Modifier = Modifier) {
  Canvas(modifier.size(size)) { drawGlyph(glyph, tint) }
}

/**
 * Session 44: [Text] whose [Glyph] characters are drawn as inline vectors in the text's colour (each 1 em square), so a line like
 * "● 120" or "✋ Talk" reads the same on every browser. Text without any of them is a plain [Text].
 */
@Composable
fun GlyphText(
  text: String,
  modifier: Modifier = Modifier,
  color: Color = Color.Unspecified,
  fontSize: TextUnit = TextUnit.Unspecified,
  fontWeight: FontWeight? = null,
  fontFamily: FontFamily? = null,
  lineHeight: TextUnit = TextUnit.Unspecified,
  textAlign: TextAlign? = null,
  overflow: TextOverflow = TextOverflow.Clip,
  softWrap: Boolean = true,
  maxLines: Int = Int.MAX_VALUE,
) {
  val parts = remember(text) { glyphRuns(text) }
  if (parts.none { it is GlyphRun.Icon }) {
    Text(
      text, modifier, color = color, fontSize = fontSize, fontWeight = fontWeight, fontFamily = fontFamily, lineHeight = lineHeight, textAlign = textAlign,
      overflow = overflow, softWrap = softWrap, maxLines = maxLines,
    )
    return
  }
  val tint = if (color != Color.Unspecified) color else LocalTextStyle.current.color.takeIf { it != Color.Unspecified } ?: Color.White
  val annotated: AnnotatedString = buildAnnotatedString {
    for (p in parts) when (p) {
      is GlyphRun.Plain -> append(p.text)
      is GlyphRun.Icon -> appendInlineContent(p.glyph.name, p.glyph.chars.first())
    }
  }
  val inline = parts.filterIsInstance<GlyphRun.Icon>().map { it.glyph }.distinct().associate { g ->
    g.name to InlineTextContent(Placeholder(1.em, 1.em, PlaceholderVerticalAlign.TextCenter)) {
      Canvas(Modifier.fillMaxSize()) { drawGlyph(g, tint) }
    }
  }
  Text(
    annotated, modifier, color = color, fontSize = fontSize, fontWeight = fontWeight, fontFamily = fontFamily, lineHeight = lineHeight, textAlign = textAlign,
    overflow = overflow, softWrap = softWrap, maxLines = maxLines, inlineContent = inline,
  )
}

/** Session 44: [text] cut into plain runs and [Glyph]s (pure, tested). */
sealed interface GlyphRun {
  data class Plain(val text: String) : GlyphRun
  data class Icon(val glyph: Glyph) : GlyphRun
}

fun glyphRuns(text: String): List<GlyphRun> {
  val out = mutableListOf<GlyphRun>()
  val plain = StringBuilder()
  var i = 0
  while (i < text.length) {
    val c = text[i]
    val n = if (c.isHighSurrogate() && i + 1 < text.length) 2 else 1
    val ch = text.substring(i, i + n)
    i += n
    if (ch == Glyph.VS16) continue
    val g = Glyph.of(ch)
    if (g == null) { plain.append(ch); continue }
    if (plain.isNotEmpty()) { out += GlyphRun.Plain(plain.toString()); plain.clear() }
    out += GlyphRun.Icon(g)
  }
  if (plain.isNotEmpty()) out += GlyphRun.Plain(plain.toString())
  return out
}

// ------------------------------------------------------------------------------------------------ drawing

/** Draws [g] in [tint] centred in the current draw area, on a unit square of side min(width, height). */
fun DrawScope.drawGlyph(g: Glyph, tint: Color) {
  val s = minOf(size.width, size.height)
  val ox = (size.width - s) / 2f
  val oy = (size.height - s) / 2f
  fun p(x: Float, y: Float) = Offset(ox + x * s, oy + y * s)
  fun line(a: Offset, b: Offset, w: Float, c: Color = tint) = drawLine(c, a, b, w * s, StrokeCap.Round)
  fun poly(pts: List<Offset>, c: Color = tint) = drawPath(Path().apply { moveTo(pts[0].x, pts[0].y); for (q in pts.drop(1)) lineTo(q.x, q.y); close() }, c)
  fun star(cx: Float, cy: Float, outer: Float, inner: Float, points: Int, turn: Float = 0f, c: Color = tint) {
    val path = Path()
    for (k in 0 until points * 2) {
      val r = if (k % 2 == 0) outer else inner
      val a = turn + k * PI.toFloat() / points - PI.toFloat() / 2f
      val q = p(cx + r * cos(a), cy + r * sin(a))
      if (k == 0) path.moveTo(q.x, q.y) else path.lineTo(q.x, q.y)
    }
    path.close(); drawPath(path, c)
  }
  val dark = Color.Black.copy(alpha = 0.35f)
  when (g) {
    Glyph.SWORDS -> for (d in listOf(1f, -1f)) {
      val tipX = 0.5f + d * 0.36f; val hiltX = 0.5f - d * 0.26f
      line(p(hiltX, 0.76f), p(tipX, 0.14f), 0.085f)
      line(p(hiltX - d * 0.13f, 0.6f), p(hiltX + d * 0.03f, 0.74f), 0.07f) // guard
      line(p(hiltX, 0.76f), p(hiltX - d * 0.08f, 0.88f), 0.08f) // grip
    }
    Glyph.STARBURST -> star(0.5f, 0.5f, 0.46f, 0.18f, 8)
    Glyph.HOLY_CROSS -> {
      line(p(0.5f, 0.1f), p(0.5f, 0.9f), 0.2f); line(p(0.16f, 0.4f), p(0.84f, 0.4f), 0.2f)
      line(p(0.5f, 0.18f), p(0.5f, 0.82f), 0.06f, dark); line(p(0.24f, 0.4f), p(0.76f, 0.4f), 0.06f, dark)
    }
    Glyph.CHEVRONS -> for (x in listOf(0.18f, 0.48f)) {
      drawPath(Path().apply { val a = p(x, 0.22f); val b = p(x + 0.26f, 0.5f); val c = p(x, 0.78f); moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y) },
        tint, style = Stroke(0.12f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    Glyph.SPARK -> star(0.5f, 0.5f, 0.48f, 0.13f, 4)
    Glyph.FLOWER -> {
      for (k in 0 until 8) { val a = k * PI.toFloat() / 4f; drawCircle(tint, 0.14f * s, p(0.5f + 0.27f * cos(a), 0.5f + 0.27f * sin(a))) }
      drawCircle(tint, 0.16f * s, p(0.5f, 0.5f)); drawCircle(dark, 0.08f * s, p(0.5f, 0.5f))
    }
    Glyph.RINGS -> { drawCircle(tint, 0.4f * s, p(0.5f, 0.5f), style = Stroke(0.08f * s)); drawCircle(tint, 0.2f * s, p(0.5f, 0.5f), style = Stroke(0.08f * s)) }
    Glyph.ZIGZAG -> {
      drawPath(Path().apply {
        val pts = listOf(p(0.62f, 0.08f), p(0.34f, 0.5f), p(0.62f, 0.5f), p(0.4f, 0.86f))
        moveTo(pts[0].x, pts[0].y); for (q in pts.drop(1)) lineTo(q.x, q.y)
      }, tint, style = Stroke(0.1f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
      poly(listOf(p(0.4f, 0.94f), p(0.26f, 0.76f), p(0.5f, 0.8f)))
    }
    Glyph.ORB -> { drawCircle(tint, 0.42f * s, p(0.5f, 0.5f), style = Stroke(0.07f * s)); drawCircle(tint, 0.25f * s, p(0.5f, 0.5f)) }
    Glyph.SPIRAL -> {
      val path = Path()
      val steps = 60
      for (k in 0..steps) {
        val t = k / steps.toFloat()
        val a = t * 2.6f * 2f * PI.toFloat()
        val r = 0.05f + 0.38f * t
        val q = p(0.5f + r * cos(a), 0.5f + r * sin(a))
        if (k == 0) path.moveTo(q.x, q.y) else path.lineTo(q.x, q.y)
      }
      drawPath(path, tint, style = Stroke(0.09f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    Glyph.SUNBURST -> {
      for (k in 0 until 8) { val a = k * PI.toFloat() / 4f; line(p(0.5f + 0.3f * cos(a), 0.5f + 0.3f * sin(a)), p(0.5f + 0.46f * cos(a), 0.5f + 0.46f * sin(a)), 0.08f) }
      drawCircle(tint, 0.22f * s, p(0.5f, 0.5f), style = Stroke(0.08f * s)); drawCircle(tint, 0.09f * s, p(0.5f, 0.5f))
    }
    Glyph.LEAP -> {
      drawArc(tint, 200f, 140f, false, p(0.12f, 0.24f), Size(0.76f * s, 0.76f * s), style = Stroke(0.1f * s, cap = StrokeCap.Round))
      poly(listOf(p(0.92f, 0.64f), p(0.7f, 0.56f), p(0.86f, 0.42f)))
      line(p(0.1f, 0.86f), p(0.9f, 0.86f), 0.07f)
    }
    Glyph.CADUCEUS -> {
      line(p(0.5f, 0.08f), p(0.5f, 0.92f), 0.08f)
      for (d in listOf(1f, -1f)) drawPath(Path().apply {
        val a = p(0.5f, 0.78f); moveTo(a.x, a.y)
        val c1 = p(0.5f + d * 0.3f, 0.66f); val m = p(0.5f, 0.52f); quadraticTo(c1.x, c1.y, m.x, m.y)
        val c2 = p(0.5f - d * 0.3f, 0.38f); val e = p(0.5f, 0.24f); quadraticTo(c2.x, c2.y, e.x, e.y)
      }, tint, style = Stroke(0.07f * s, cap = StrokeCap.Round))
      drawCircle(tint, 0.07f * s, p(0.5f, 0.12f))
    }
    Glyph.FAN -> for (k in -2..2) {
      val a = -PI.toFloat() / 2f + k * 0.26f
      val tip = p(0.5f + 0.42f * cos(a), 0.86f + 0.74f * sin(a))
      line(p(0.5f, 0.86f), tip, 0.07f)
      drawCircle(tint, 0.055f * s, tip)
    }
    Glyph.CLOUD -> {
      drawCircle(tint, 0.17f * s, p(0.3f, 0.58f)); drawCircle(tint, 0.23f * s, p(0.5f, 0.45f)); drawCircle(tint, 0.18f * s, p(0.7f, 0.58f))
      drawRect(tint, p(0.3f, 0.58f), Size(0.4f * s, 0.17f * s))
    }
    Glyph.ARROW -> { line(p(0.14f, 0.86f), p(0.78f, 0.22f), 0.09f); poly(listOf(p(0.9f, 0.1f), p(0.56f, 0.2f), p(0.8f, 0.44f))); line(p(0.14f, 0.86f), p(0.06f, 0.7f), 0.06f); line(p(0.14f, 0.86f), p(0.3f, 0.94f), 0.06f) }
    Glyph.FLASK -> {
      drawCircle(tint, 0.3f * s, p(0.5f, 0.62f))
      drawRect(tint, p(0.4f, 0.16f), Size(0.2f * s, 0.3f * s))
      drawRect(tint, p(0.34f, 0.1f), Size(0.32f * s, 0.09f * s))
      drawCircle(dark, 0.19f * s, p(0.5f, 0.66f)); drawCircle(tint.copy(alpha = 0.9f), 0.06f * s, p(0.42f, 0.56f))
    }
    Glyph.HAND -> {
      for ((k, x) in listOf(0.3f, 0.43f, 0.56f, 0.69f).withIndex()) {
        val top = if (k == 1 || k == 2) 0.12f else 0.2f
        line(p(x, top), p(x, 0.56f), 0.11f)
      }
      line(p(0.24f, 0.62f), p(0.12f, 0.42f), 0.11f) // thumb
      drawRoundRect(tint, p(0.24f, 0.44f), Size(0.51f * s, 0.44f * s), androidx.compose.ui.geometry.CornerRadius(0.16f * s))
    }
    Glyph.COIN -> {
      drawCircle(tint, 0.4f * s, p(0.5f, 0.5f))
      drawCircle(dark, 0.27f * s, p(0.5f, 0.5f), style = Stroke(0.06f * s))
      drawCircle(Color.White.copy(alpha = 0.45f), 0.08f * s, p(0.38f, 0.37f))
    }
    Glyph.SHARD -> {
      poly(listOf(p(0.5f, 0.06f), p(0.86f, 0.5f), p(0.5f, 0.94f), p(0.14f, 0.5f)))
      poly(listOf(p(0.5f, 0.06f), p(0.5f, 0.94f), p(0.14f, 0.5f)), c = Color.White.copy(alpha = 0.25f))
    }
    Glyph.MAGNIFIER -> {
      line(p(0.6f, 0.6f), p(0.88f, 0.88f), 0.14f)
      drawCircle(tint.copy(alpha = 0.25f), 0.27f * s, p(0.42f, 0.42f))
      drawCircle(tint, 0.27f * s, p(0.42f, 0.42f), style = Stroke(0.09f * s))
    }
    Glyph.PACK -> {
      drawArc(tint, 180f, 180f, false, p(0.34f, 0.08f), Size(0.32f * s, 0.26f * s), style = Stroke(0.07f * s))
      drawRoundRect(tint, p(0.18f, 0.22f), Size(0.64f * s, 0.7f * s), androidx.compose.ui.geometry.CornerRadius(0.16f * s))
      drawRoundRect(dark, p(0.3f, 0.52f), Size(0.4f * s, 0.26f * s), androidx.compose.ui.geometry.CornerRadius(0.06f * s))
      line(p(0.18f, 0.42f), p(0.82f, 0.42f), 0.05f, dark)
    }
    Glyph.PAUSE -> { drawRect(tint, p(0.24f, 0.18f), Size(0.18f * s, 0.64f * s)); drawRect(tint, p(0.58f, 0.18f), Size(0.18f * s, 0.64f * s)) }
    Glyph.WARNING -> {
      drawPath(Path().apply { val a = p(0.5f, 0.08f); val b = p(0.94f, 0.88f); val c = p(0.06f, 0.88f); moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); close() },
        tint, style = Stroke(0.08f * s, join = StrokeJoin.Round))
      line(p(0.5f, 0.36f), p(0.5f, 0.62f), 0.09f); drawCircle(tint, 0.05f * s, p(0.5f, 0.76f))
    }
    Glyph.GEAR -> {
      for (k in 0 until 8) { val a = k * PI.toFloat() / 4f; line(p(0.5f + 0.24f * cos(a), 0.5f + 0.24f * sin(a)), p(0.5f + 0.42f * cos(a), 0.5f + 0.42f * sin(a)), 0.13f) }
      drawCircle(tint, 0.3f * s, p(0.5f, 0.5f)); drawCircle(dark, 0.11f * s, p(0.5f, 0.5f))
    }
    Glyph.STAR -> star(0.5f, 0.54f, 0.46f, 0.19f, 5)
    Glyph.CHECK -> drawPath(Path().apply { val a = p(0.14f, 0.52f); val b = p(0.4f, 0.78f); val c = p(0.88f, 0.2f); moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y) },
      tint, style = Stroke(0.13f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    Glyph.LOCK -> {
      drawArc(tint, 180f, 180f, false, p(0.29f, 0.1f), Size(0.42f * s, 0.5f * s), style = Stroke(0.1f * s))
      line(p(0.29f, 0.35f), p(0.29f, 0.48f), 0.1f); line(p(0.71f, 0.35f), p(0.71f, 0.48f), 0.1f)
      drawRoundRect(tint, p(0.16f, 0.44f), Size(0.68f * s, 0.48f * s), androidx.compose.ui.geometry.CornerRadius(0.09f * s))
      drawCircle(dark, 0.075f * s, p(0.5f, 0.64f)); line(p(0.5f, 0.66f), p(0.5f, 0.78f), 0.06f, dark)
    }
    Glyph.TROPHY -> { // Session 115: a cup with two ears on its foot
      val ear = Stroke(0.08f * s)
      drawArc(tint, 90f, 180f, false, p(0.08f, 0.16f), Size(0.3f * s, 0.32f * s), style = ear)
      drawArc(tint, -90f, 180f, false, p(0.62f, 0.16f), Size(0.3f * s, 0.32f * s), style = ear)
      drawPath(Path().apply {
        val a = p(0.24f, 0.08f)
        moveTo(a.x, a.y); p(0.76f, 0.08f).let { lineTo(it.x, it.y) }
        p(0.56f, 0.64f).let { e -> p(0.76f, 0.52f).let { c -> quadraticTo(c.x, c.y, e.x, e.y) } }
        p(0.44f, 0.64f).let { lineTo(it.x, it.y) }
        p(0.24f, 0.52f).let { c -> quadraticTo(c.x, c.y, a.x, a.y) }
        close()
      }, tint)
      drawRect(tint, p(0.45f, 0.62f), Size(0.1f * s, 0.16f * s))
      drawRect(tint, p(0.28f, 0.78f), Size(0.44f * s, 0.12f * s))
    }
    Glyph.DICE -> {
      drawRoundRect(tint, p(0.12f, 0.12f), Size(0.76f * s, 0.76f * s), androidx.compose.ui.geometry.CornerRadius(0.16f * s))
      for ((x, y) in listOf(0.3f to 0.3f, 0.5f to 0.5f, 0.7f to 0.7f, 0.7f to 0.3f, 0.3f to 0.7f)) drawCircle(dark, 0.07f * s, p(x, y))
    }
  }
}
