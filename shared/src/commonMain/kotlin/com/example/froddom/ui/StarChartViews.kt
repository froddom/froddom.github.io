package com.example.froddom.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RiftCrests
import com.example.froddom.domain.RiftJuice
import com.example.froddom.domain.Rifts
import com.example.froddom.domain.Apex
import com.example.froddom.domain.StarChart
import com.example.froddom.domain.ChartBonus
import com.example.froddom.domain.ChartState
import com.example.froddom.domain.AttunedStars
import com.example.froddom.domain.MapSynthesis
import com.example.froddom.domain.StarLens
import com.example.froddom.domain.StarOffering
import com.example.froddom.domain.VisionSummary
import com.example.froddom.domain.StarTier
import com.example.froddom.domain.StarTodo
import com.example.froddom.domain.Vision
import com.example.froddom.domain.VisionRealm
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/*
 * Session 74: the Star Chart, at the Starlight Astrolabe: 68 Visions in fifteen tiers on a midnight sky to slide and zoom, and beside it the chosen
 * star, the lenses that show it, the orbs to work them with, and the button that opens it. There is nothing on it to buy or to put points in.
 */

private val Sky = Color(0xFF0B1030)
private val SkyDeep = Color(0xFF050716)
private val SkyVeil = veil(0f to Color(0xFF1B2358), 0.55f to Sky, 1f to SkyDeep)
internal val StarGold = Color(0xFFFFE08A)
internal val Moon = Color(0xFFBFD2FF)
internal val Faint = Color(0xFF7C88B8)
internal val PaneBlue = Color(0xFF141A3C)

/** How the chart is looked at: its [zoom], and the place on it ([x] tiers, [y] lanes) that is in the middle. */
data class ChartCamera(val zoom: Float, val x: Float, val y: Float)

/**
 * The chart laid out on a [size] canvas (pure). Tiers run left to right, or from the bottom up on a canvas taller than wide. At zoom 1 all fifteen
 * fit; the middle can't leave the chart, so it can't be lost off screen.
 */
class ChartLayout(private val size: Size, private val density: Float, camera: ChartCamera) {
  val upright: Boolean = size.height > size.width
  private val along = if (upright) size.height else size.width
  private val across = if (upright) size.width else size.height
  val camera = ChartCamera(camera.zoom.coerceIn(1f, MAX_ZOOM), camera.x.coerceIn(1f, StarChart.TIERS.toFloat()), camera.y.coerceIn(-DRIFT, LANES + DRIFT))
  /** Pixels from tier to tier, and from lane to lane. */
  val tierGap: Float = ((along - 2 * PAD * density) / (StarChart.TIERS - 1)).coerceAtLeast(1f) * this.camera.zoom
  private val laneGap: Float = minOf(((across - 2 * PAD * density) / LANES).coerceAtLeast(1f) * this.camera.zoom, tierGap * 1.5f)
  /** 1 where stars and names have full room. */
  val scale: Float = (minOf(tierGap, laneGap) / (FULL_GAP * density)).coerceIn(0.42f, 1.35f)
  val named: Boolean = scale >= NAMES_FROM

  private val cx = held(this.camera.x, 1f, StarChart.TIERS.toFloat(), tierGap, along)
  private val cy = held(this.camera.y, -DRIFT, LANES + DRIFT, laneGap, across)

  /** The camera's place between [from] and [to], kept where the chart's edge would come inside the canvas'; all of it in view, the chart is centred. */
  private fun held(at: Float, from: Float, to: Float, gap: Float, room: Float): Float {
    val spare = ((to - from) * gap - (room - 2 * PAD * density)) / 2f / gap
    val mid = (from + to) / 2f
    return if (spare <= 0f) mid else at.coerceIn(mid - spare, mid + spare)
  }

  fun at(x: Float, y: Float): Offset {
    val a = (x - cx) * tierGap
    val b = (y - cy) * laneGap
    return if (upright) Offset(size.width / 2f + b, size.height / 2f - a) else Offset(size.width / 2f + a, size.height / 2f + b)
  }
  /** Session 103: the heart of the chart is the Celestial Apex's, so the stars stand a little out of its way: the nearer, the farther, and those well off it not at all to speak of. */
  fun at(v: Vision): Offset {
    val c = apex()
    val d = at(v.x, v.y) - c
    val r = d.getDistance()
    val room = CLEARING * minOf(tierGap, laneGap)
    return if (r < 1f) c + Offset(room, 0f) else c + d * (sqrt(r * r + room * room) / r)
  }
  fun radius(): Float = STAR_R * density * scale
  /** Session 103: where the Celestial Apex's node is, and how large. */
  fun apex(): Offset = at(APEX_X, APEX_Y)
  fun apexRadius(): Float = radius() * 2.3f
  fun hitsApex(tap: Offset): Boolean = (apex() - tap).getDistance() < apexRadius() + 6 * density

  /** The star under a tap, with a finger's slack. */
  fun hit(tap: Offset): Vision? = StarChart.visions.minByOrNull { (at(it) - tap).getDistance() }?.takeIf { (at(it) - tap).getDistance() < radius() + 16 * density }

  /** Zoomed by [factor] about [point], which stays put under the finger or cursor, then slid by [slide]. */
  fun moved(point: Offset, factor: Float, slide: Offset = Offset.Zero): ChartCamera {
    val rel = point - Offset(size.width / 2f, size.height / 2f)
    val zoom = (camera.zoom * factor).coerceIn(1f, MAX_ZOOM)
    val to = ChartLayout(size, density, camera.copy(zoom = zoom))
    fun a(o: Offset) = if (upright) -o.y else o.x
    fun b(o: Offset) = if (upright) o.x else o.y
    val x = cx + a(rel) / tierGap - (a(rel) + a(slide)) / to.tierGap
    val y = cy + b(rel) / laneGap - (b(rel) + b(slide)) / to.laneGap
    // Clamped to what will be shown, so a slide back takes hold at once.
    return ChartLayout(size, density, ChartCamera(zoom, x, y)).let { ChartCamera(zoom, it.cx, it.cy) }
  }

  companion object {
    const val LANES = 4f
    /** Session 99: how far past the outer lanes a star may drift ([Vision.y]): the chart slides that far too, or the outermost could never come wholly into view. */
    const val DRIFT = 0.75f
    const val MAX_ZOOM = 5f
    const val PAD = 48f
    const val FULL_GAP = 104f
    const val STAR_R = 13f
    const val NAMES_FROM = 0.68f
    const val APEX_X = (1 + StarChart.TIERS) / 2f
    const val APEX_Y = LANES / 2f
    private const val CLEARING = 0.95f
    /** Opens close enough to read the names, about [on]. */
    fun opening(size: Size, density: Float, on: Vision): ChartCamera {
      val whole = ChartLayout(size, density, ChartCamera(1f, on.x, on.y))
      return ChartCamera((FULL_GAP * density / whole.tierGap).coerceIn(1f, MAX_ZOOM), on.x, on.y)
    }
  }
}

/** The star to look at first: one a carried lens can open, else the highest dark star within reach. */
internal fun firstStar(h: HeroState): Vision {
  val held = h.bag.mapNotNull { it.lens?.vision }.filter { StarChart.open(h.chart, it) }
  val dark = StarChart.visions.filter { StarChart.open(h.chart, it) && it.id !in h.chart.lit }
  return held.filter { it.id !in h.chart.lit }.maxByOrNull { it.tier } ?: held.maxByOrNull { it.tier } ?: dark.maxByOrNull { it.tier } ?: StarChart.visions.last()
}

private fun lensesOf(h: HeroState, v: Vision): List<Item> = h.bag.filter { it.lens?.visionId == v.id }.sortedByDescending { it.lens!!.mods.size }

@Composable
fun StarChartDialog(vm: GameViewModel) {
  @Suppress("UNUSED_VARIABLE") val version = vm.heroVersion
  val g = vm.engine ?: return
  val hero = g.hero
  var starId by remember { mutableStateOf(firstStar(hero).id) }
  var atApex by remember { mutableStateOf(false) } // Session 103: the Celestial Apex is chosen, not a star
  var lensId by remember { mutableStateOf<Long?>(null) }
  var camera by remember { mutableStateOf<ChartCamera?>(null) }
  var canvas by remember { mutableStateOf(Size.Zero) }
  val density = LocalDensity.current.density
  val star = StarChart.vision(starId)!!
  val lens = if (atApex) null else hero.bag.firstOrNull { it.id == lensId && it.lens?.visionId == starId } ?: lensesOf(hero, star).firstOrNull()
  fun look(): ChartCamera = camera ?: ChartLayout.opening(canvas, density, star)
  fun choose(v: Vision, item: Item? = null) { starId = v.id; lensId = item?.id; atApex = false }
  val zoomBy = { f: Float -> if (canvas.width > 0f) camera = ChartLayout(canvas, density, look()).moved(Offset(canvas.width / 2f, canvas.height / 2f), f) }
  BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xCC02030C)).modalScrim(vm::closeModal).windowInsetsPadding(WindowInsets.safeDrawing).padding(8.dp)) {
    val upright = maxWidth < NARROW_MODAL
    val short = maxHeight < SHORT_CHART
    Column(Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)).swallowTaps().background(Color(0xFF0E1330)).border(3.dp, Color(0xFFB08A46), RoundedCornerShape(16.dp)).padding(if (short) 6.dp else 8.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        // Session 99: on a phone on its side the two lines beside the title are one, for the pane needs the height.
        if (short && !upright) Row(Modifier.weight(1f).padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("The Star Chart", color = StarGold, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 17.sp, lineHeight = 19.sp, maxLines = 1, softWrap = false)
          if (hero.apex.conqueror) TrophyBadge()
          Text(
            "${hero.chart.lit.size} of ${StarChart.visions.size} stars lit · ${hero.chart.mapLine}", color = if (hero.chart.mapStars > 0) StarGold else Moon, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1, softWrap = false,
            overflow = TextOverflow.Ellipsis,
          )
        } else Column(Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("The Star Chart", color = StarGold, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 19.sp, lineHeight = 21.sp, maxLines = 1, softWrap = false)
            if (hero.apex.conqueror && !upright) TrophyBadge()
          }
          if (hero.apex.conqueror && upright) TrophyBadge(Modifier.padding(top = 1.dp))
          if (!upright) ChartLines(hero, upright = false)
        }
        ZoomButton("−") { zoomBy(1f / 1.4f) }
        Spacer(Modifier.width(6.dp))
        ZoomButton("+") { zoomBy(1.4f) }
        Spacer(Modifier.width(6.dp))
        GuideButton(vm)
        Spacer(Modifier.width(6.dp))
        CloseButton(vm::closeModal)
      }
      if (upright) ChartLines(hero, upright = true) // the buttons leave no room beside them
      Spacer(Modifier.height(if (short) 4.dp else 6.dp))
      val sky: @Composable (Modifier) -> Unit = { m ->
        Box(m.clip(RoundedCornerShape(10.dp)).border(1.5.dp, Color(0xFF3C4A8A), RoundedCornerShape(10.dp))) {
          SkyCanvas(hero, if (atApex) Apex.ID else starId, ::look, { camera = it }, { canvas = it }, { atApex = true }) { choose(it) }
          // Session 103: and a way to it from wherever the chart has been slid.
          if (!atApex) ApexSign(hero, Modifier.align(Alignment.BottomCenter).padding(6.dp)) { atApex = true; camera = look().copy(x = ChartLayout.APEX_X, y = ChartLayout.APEX_Y) }
        }
      }
      // Session 98: a tap on an attuned star turns the chart to it.
      val attuned: @Composable (Boolean) -> Unit = { names -> AttunedBar(hero, names) { v -> choose(v); camera = look().copy(x = v.x, y = v.y) } }
      val pane: @Composable (Boolean, Modifier) -> Unit = { withTray, m -> if (atApex) ApexPane(vm, hero, withTray, m) else StarPane(vm, hero, star, lens, { choose(it.lens!!.vision, it); camera = look().copy(x = it.lens.vision.x, y = it.lens.vision.y) }, withTray, m) }
      BoxWithConstraints(Modifier.weight(1f)) {
        val high = maxHeight
        val wide = maxWidth
        if (high > wide) Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          attuned(false)
          sky(Modifier.weight(1f).fillMaxWidth())
          pane(true, Modifier.height(if (high > 640.dp) 496.dp else 340.dp).fillMaxWidth())
        } else Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          // Session 97: the tray lies under the sky where that is wide enough, else in the pane.
          val strip = wide >= 760.dp && high >= 330.dp // Session 99: and high enough, or the sky is a slot between two bars
          Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            attuned(wide >= 760.dp)
            sky(Modifier.weight(1f).fillMaxWidth())
            if (strip) OfferingTray(hero, lens, vm.trayOf(hero), strip = true, apex = atApex, onToggle = vm::toggleOffering)
          }
          pane(!strip, Modifier.width(if (wide < 760.dp) 250.dp else 310.dp).fillMaxHeight())
        }
      }
    }
  }
}

/** Session 99: a chart lower than this (a phone on its side) keeps to one line beside its title, and its pane pins the button alone. */
private val SHORT_CHART = 400.dp

/** How many stars are lit, and what the completions add: to every Vision, and (Session 97) to the map drops of Rifts and Visions alike. */
@Composable
private fun ChartLines(hero: HeroState, upright: Boolean) {
  val chart = hero.chart
  val maps = chart.mapLine
  @Composable fun line(text: String, color: Color) = Text(text, color = color, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
  val worked = if (chart.magic.isEmpty()) "Magic and Rare completions add Items and Packs" else chart.bonus.line
  line("${chart.lit.size} of ${StarChart.visions.size} stars lit" + if (upright) " · $maps" else " · A lens opens its Vision; the Guardian's fall lights the star and the ways on.", if (upright && chart.mapStars > 0) StarGold else Moon)
  if (upright) line(if (chart.magic.isEmpty()) "$worked." else "In Visions: $worked", if (chart.magic.isEmpty()) Moon else StarGold)
  else line("Bonus: $maps · $worked", if (chart.mapStars > 0 || chart.magic.isNotEmpty()) StarGold else Moon)
}

/**
 * Session 98: the Attuned Stars: how many of the open slots are taken, a medal for each of the three (lit in its star's colour, empty, or locked) and what opens the next. [names] are written
 * beside the medals where there is room for them.
 */
@Composable
private fun AttunedBar(hero: HeroState, names: Boolean, onPick: (Vision) -> Unit) {
  val slots = AttunedStars.slots(hero.chart)
  val stars = AttunedStars.of(hero)
  val shape = RoundedCornerShape(8.dp)
  Row(
    Modifier.fillMaxWidth().height(28.dp).clip(shape).background(Color(0xFF141A3C)).border(1.dp, if (stars.isEmpty()) Color(0xFF3C4A8A) else StarGold.copy(alpha = 0.7f), shape).padding(horizontal = 8.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text("Attuned Stars ${stars.size}/$slots", color = StarGold, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
    AttunedStars.UNLOCKED_AT.indices.forEach { i ->
      val v = stars.getOrNull(i)
      Row(
        Modifier.clip(shape).clickable(enabled = v != null) { v?.let(onPick) }.padding(horizontal = 2.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
          if (i >= slots) GlyphIcon(Glyph.LOCK, Faint, 11.dp)
          else Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            if (v != null) { drawGlow(c, size.minDimension * 0.6f, realmColor(v.realm), 0.9f); drawCircle(Color.White, size.minDimension * 0.14f, c) }
            drawCircle(if (v != null) StarGold else Faint, size.minDimension * 0.4f, c, style = Stroke((if (v != null) 1.8f else 1.2f).dp.toPx()))
          }
        }
        if (names && v != null) Text(v.name, color = Color.White, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
      }
    }
    Spacer(Modifier.weight(1f))
    AttunedStars.nextAt(hero.chart)?.let { Text(if (slots == 0) "First slot at $it stars" else "Next slot at $it stars", color = Moon, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1, softWrap = false) }
  }
}

/** Session 98: makes the chosen star an attuned one, or lets it go. What stands in the way is on the button: toasts lie under this dialog. */
@Composable
private fun AttuneButton(hero: HeroState, v: Vision, onToggle: () -> Unit) {
  val on = AttunedStars.has(hero, v)
  val free = AttunedStars.blocker(hero, v) == null
  val shape = RoundedCornerShape(8.dp)
  Box(
    Modifier.height(30.dp).clip(shape).background(if (on) Color(0xFF5A4410) else if (free) Color(0xFF26306A) else Color(0xFF1A1F40)).border(1.5.dp, if (on || free) StarGold else Color(0xFF444C78), shape)
      .clickable(enabled = on || free, onClick = onToggle).padding(horizontal = 9.dp),
    contentAlignment = Alignment.Center,
  ) {
    GlyphText(
      if (on) "★ Attuned" else if (free) "Attune Star" else if (AttunedStars.slots(hero.chart) == 0) "Attune at ${AttunedStars.UNLOCKED_AT.first()}" else "Slots full", color = if (on || free) StarGold else Faint, fontSize = 11.sp, lineHeight = 13.sp,
      fontWeight = FontWeight.Black, maxLines = 1, softWrap = false,
    )
  }
}

@Composable
private fun ZoomButton(text: String, onClick: () -> Unit) = Box(
  Modifier.size(36.dp).clip(RoundedCornerShape(9.dp)).background(Color(0xFF26306A)).border(1.5.dp, Color(0xFF6C7CC4), RoundedCornerShape(9.dp)).clickable(onClick = onClick),
  contentAlignment = Alignment.Center,
) { Text(text, color = Color.White, fontSize = 18.sp, lineHeight = 20.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false) }

// ---- the sky ----

/** Far stars, by how near they seem: as shares of a field that slides slower than the chart. */
private val Dust: List<List<Offset>> = List(3) { k -> Random(740 + k).let { r -> List(150 - k * 45) { Offset(r.nextFloat(), r.nextFloat()) } } }

@Composable
private fun SkyCanvas(hero: HeroState, selected: String, camera: () -> ChartCamera, onCamera: (ChartCamera) -> Unit, onSize: (Size) -> Unit, onApex: () -> Unit, onSelect: (Vision) -> Unit) {
  val tm = rememberTextMeasurer(cacheSize = 160)
  val clock by rememberAmbientClock() // Session 85
  val density = LocalDensity.current.density
  Canvas(
    Modifier.fillMaxSize().clipToBounds().background(Sky).onSizeChanged { onSize(Size(it.width.toFloat(), it.height.toFloat())) }
      // One finger (or the mouse) slides, two pinch, the wheel zooms about the cursor.
      .pointerInput(Unit) {
        detectTransformGestures { centroid, slide, zoom, _ -> onCamera(ChartLayout(Size(size.width.toFloat(), size.height.toFloat()), density, camera()).moved(centroid, zoom, slide)) }
      }
      .pointerInput(Unit) {
        awaitPointerEventScope {
          while (true) {
            val e = awaitPointerEvent()
            val c = e.changes.firstOrNull()
            if (e.type != PointerEventType.Scroll || c == null || c.scrollDelta.y == 0f) continue
            onCamera(ChartLayout(Size(size.width.toFloat(), size.height.toFloat()), density, camera()).moved(c.position, if (c.scrollDelta.y < 0f) 1.15f else 1f / 1.15f))
            c.consume()
          }
        }
      }
      .pointerInput(Unit) {
        detectTapGestures { tap -> ChartLayout(Size(size.width.toFloat(), size.height.toFloat()), density, camera()).let { if (it.hitsApex(tap)) onApex() else it.hit(tap)?.let(onSelect) } }
      }
      .padPoints(
        points = { s -> ChartLayout(s, density, camera()).let { map -> StarChart.visions.map { v -> PadPoint(v.id, map.at(v), map.radius() * 1.4f) { onSelect(v) } } + PadPoint(Apex.ID, map.apex(), map.apexRadius(), onApex) } },
        onReach = { s, p -> onCamera(ChartLayout(s, density, camera()).moved(Offset(s.width / 2f, s.height / 2f), 1f, Offset(s.width / 2f, s.height / 2f) - p.at)) },
      ),
  ) {
    if (size.width > 1f && size.height > 1f) drawSky(hero, selected, ChartLayout(size, density, camera()), clock, tm)
  }
}

private fun DrawScope.drawSky(hero: HeroState, selected: String, map: ChartLayout, time: Float, tm: TextMeasurer) {
  val s = map.scale
  drawVeil(SkyVeil, Offset(size.width * 0.5f, size.height * 0.45f), size.maxDimension * 0.75f)
  // The band of the heavens, and far stars at three depths, each sliding a little less than the chart.
  for (i in 0..5) drawGlow(map.at(1.5f + i * 2.7f, 2f + 1.3f * sin(i * 1.9f)), map.tierGap * 2.4f, if (i % 2 == 0) Color(0xFF4A3FA8) else Color(0xFF2C6AA8), 0.22f)
  val origin = map.at(8f, 2f)
  for ((k, stars) in Dust.withIndex()) {
    val depth = 0.12f + 0.16f * k
    val slide = Offset(origin.x * depth, origin.y * depth)
    val points = stars.map { p -> Offset(wrap(p.x * size.width + slide.x, size.width), wrap(p.y * size.height + slide.y, size.height)) }
    drawPoints(points, PointMode.Points, Color(0xFFD8E2FF).copy(alpha = 0.32f + 0.2f * k), (1f + 0.6f * k).dp.toPx(), StrokeCap.Round)
  }
  // The tiers, along one edge.
  for (t in 1..StarChart.TIERS) {
    val p = map.at(t.toFloat(), 0f)
    val label = tm.measure("$t", TextStyle(color = Faint, fontSize = 11.sp, fontWeight = FontWeight.Black, fontFamily = MedievalFont), softWrap = false, maxLines = 1)
    val c = if (map.upright) Offset(12.dp.toPx(), p.y) else Offset(p.x, 12.dp.toPx())
    drawText(label, topLeft = c - Offset(label.size.width / 2f, label.size.height / 2f))
  }
  val lit = hero.chart.lit
  for ((a, b) in StarChart.links) {
    val from = map.at(StarChart.vision(a)!!)
    val to = map.at(StarChart.vision(b)!!)
    if (maxOf(from.x, to.x) < 0f || minOf(from.x, to.x) > size.width || maxOf(from.y, to.y) < 0f || minOf(from.y, to.y) > size.height) continue
    val ends = (if (a in lit) 1 else 0) + (if (b in lit) 1 else 0)
    when (ends) {
      2 -> { drawLine(StarGold.copy(alpha = 0.22f), from, to, 8.dp.toPx() * s, StrokeCap.Round); drawLine(StarGold, from, to, 2.4f.dp.toPx() * s, StrokeCap.Round) }
      1 -> { drawLine(Moon.copy(alpha = 0.16f + 0.08f * sin(time * 2.4f)), from, to, 7.dp.toPx() * s, StrokeCap.Round); drawLine(Moon, from, to, 1.9f.dp.toPx() * s, StrokeCap.Round) }
      else -> { drawLine(Color(0xFF6A7CC8).copy(alpha = 0.10f), from, to, 5.dp.toPx() * s, StrokeCap.Round); drawLine(Color(0xFF56639E), from, to, 1.3f.dp.toPx() * s.coerceAtLeast(0.7f), StrokeCap.Round) }
    }
  }
  val held = hero.bag.mapNotNull { it.lens?.visionId }.toSet()
  val r = map.radius()
  val shown = StarChart.visions.filter { v -> map.at(v).let { it.x > -r * 5 && it.x < size.width + r * 5 && it.y > -r * 5 && it.y < size.height + r * 5 } }
  drawApexNode(hero, map, selected == Apex.ID, time, tm)
  for (v in shown) drawStar(v, map.at(v), r, hero.chart.tier(v.id), StarChart.open(hero.chart, v), v.id == selected, v.id in held, AttunedStars.has(hero, v), time)
  for (v in shown) if (map.named || v.id == selected) {
    val p = map.at(v)
    val open = StarChart.open(hero.chart, v)
    val style = TextStyle(
      color = if (v.id == selected) Color.White else if (v.id in lit) StarGold else if (open) Moon else Faint, fontSize = (if (map.named) 10.5f * s.coerceIn(0.85f, 1.1f) else 11f).sp,
      lineHeight = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
    )
    val room = maxOf(map.tierGap * (if (map.upright) 1.15f else 1f), 84.dp.toPx())
    val name = tm.measure(wordWrapped(v.name, room, style, tm), style, softWrap = false)
    // Kept whole beside a star in view; one that has slid off takes its name with it.
    val left = p.x - name.size.width / 2f
    val tl = Offset(if (p.x in 0f..size.width) left.coerceIn(2f, maxOf(2f, size.width - name.size.width - 2f)) else left, p.y + r * 1.35f)
    drawText(name, Color(0xFF04050F), tl + Offset(1.2f.dp.toPx(), 1.2f.dp.toPx()), alpha = 0.9f)
    drawText(name, topLeft = tl)
  }
}

/** Session 99: names already broken into lines, by name, room and size of type. */
private val Wrapped = HashMap<Triple<String, Int, Float>, String>()

/**
 * [name] broken into lines no wider than [room], at its spaces and nowhere else: the text layout's own wrapping also breaks after a hyphen, and inside "Knight's" when the word is
 * wider than its box. A word that is wider than [room] by itself keeps its line whole.
 */
internal fun wrapAtSpaces(name: String, room: Float, width: (String) -> Float): String {
  val lines = mutableListOf<String>()
  for (word in name.split(' ')) {
    val longer = lines.lastOrNull()?.let { "$it $word" }
    if (longer != null && width(longer) <= room) lines[lines.lastIndex] = longer else lines += word
  }
  return lines.joinToString("\n")
}

private fun wordWrapped(name: String, room: Float, style: TextStyle, tm: TextMeasurer): String {
  if (Wrapped.size > 600) Wrapped.clear()
  return Wrapped.getOrPut(Triple(name, room.roundToInt(), style.fontSize.value)) {
    wrapAtSpaces(name, room) { tm.measure(it, style, softWrap = false, maxLines = 1, skipCache = true).size.width.toFloat() }
  }
}

private fun wrap(v: Float, room: Float): Float = (v % room).let { if (it < 0f) it + room else it }

internal fun DrawScope.drawStar(v: Vision, c: Offset, r: Float, won: StarTier?, open: Boolean, selected: Boolean, held: Boolean, attuned: Boolean, time: Float) {
  val lit = won != null
  val hue = realmColor(v.realm)
  val beat = 0.5f + 0.5f * sin(time * 2.2f + v.tier * 0.7f + v.lane)
  if (lit) drawGlow(c, r * 3.1f, StarGold, 0.62f + 0.12f * beat) else if (open) drawGlow(c, r * (2.3f + 0.4f * beat), hue, 0.42f + 0.16f * beat)
  drawCircle(Color(0xFF070A20), r, c)
  drawCircle(if (lit) StarGold else if (open) hue else hue.copy(alpha = 0.42f), r, c, style = Stroke(r * (if (lit || open) 0.17f else 0.11f)))
  // The star itself: a point of light, a spark in its own colour while it is still dark.
  if (lit) {
    drawGlow(c, r * 1.05f, Color.White, 1f)
    drawCircle(Color.White, r * 0.42f, c)
  } else {
    drawGlow(c, r * 0.8f, hue, if (open) 0.9f else 0.35f)
    drawCircle(if (open) Color.White.copy(alpha = 0.85f) else hue.copy(alpha = 0.5f), r * 0.17f, c)
  }
  // Session 96: how it has been completed, as three pips along the foot of its ring.
  if (won != null) for (t in StarTier.entries) {
    val a = 1.5708f + (1 - t.ordinal) * 0.62f
    val p = c + Offset(r * kotlin.math.cos(a), r * sin(a))
    drawCircle(Color(0xFF070A20), r * 0.27f, p)
    if (won >= t) drawCircle(tierColor(t), r * 0.19f, p) else drawCircle(tierColor(t).copy(alpha = 0.4f), r * 0.16f, p, style = Stroke(r * 0.06f))
  }
  // Session 98: the halo of an attuned star: a gold ring in starlight, with four sparks going round it.
  if (attuned) {
    val ring = r * 1.95f
    drawGlow(c, r * 3.4f, Moon, 0.4f + 0.16f * beat)
    drawCircle(Moon.copy(alpha = 0.55f), ring + r * 0.16f, c, style = Stroke(r * 0.07f))
    drawCircle(StarGold, ring, c, style = Stroke(r * 0.15f))
    for (k in 0 until 4) {
      val a = time * 0.6f + k * 1.5708f
      val p = c + Offset(ring * kotlin.math.cos(a), ring * sin(a))
      drawGlow(p, r * 0.6f, StarGold, 0.95f)
      drawCircle(Color.White, r * 0.13f, p)
    }
  }
  if (held) drawLensIcon(c + Offset(r * 0.95f, -r * 0.95f), r * 1.35f)
  if (selected) drawCircle(Color.White, r * (1.42f + 0.08f * beat), c, style = Stroke(1.8f.dp.toPx()))
}

// ---- the pane ----

/** The colour of a completion: the rarity of the lens that made it. */
internal fun tierColor(t: StarTier): Color = when (t) {
  StarTier.PLAIN -> Color(0xFFF1EBDD)
  StarTier.MAGIC -> Color(0xFF7FA8FF)
  StarTier.RARE -> Color(0xFFFFE14D)
}

/** Session 96: the three completions of a star: filled once won, an outline until then. */
@Composable
private fun TierPips(hero: HeroState, v: Vision, lens: Item?) = Row(Modifier.padding(top = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
  StarTier.entries.forEach { t ->
    val done = hero.chart.has(v.id, t)
    val color = tierColor(t)
    val shape = RoundedCornerShape(7.dp)
    Box(Modifier.clip(shape).background(if (done) color else Color(0xFF0C1028)).border(1.dp, if (done) color else color.copy(alpha = 0.45f), shape).padding(horizontal = 9.dp, vertical = 2.dp)) {
      Text(t.label, color = if (done) Color(0xFF10142E) else color.copy(alpha = 0.6f), fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
    }
  }
  // What the lens that is set would win.
  val worth = lens?.let { StarTier.of(it.rarity) }
  if (worth != null && !hero.chart.has(v.id, worth)) Text(
    "This lens: ${worth.label}", color = tierColor(worth), fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
  )
}

/** Session 99: a star's Vision Realm, in its own colour. */
@Composable
private fun RealmBadge(v: Vision) {
  val realm = v.realm
  val hue = realmColor(realm)
  val shape = RoundedCornerShape(7.dp)
  Row(
    Modifier.padding(top = 2.dp, bottom = 1.dp).clip(shape).background(hue.copy(alpha = 0.16f)).border(1.dp, hue.copy(alpha = 0.8f), shape).padding(horizontal = 7.dp, vertical = 1.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Box(Modifier.size(6.dp).clip(CircleShape).background(hue))
    Text(v.realmLine, color = hue, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
  }
}

@Composable
private fun RealmFlavor(realm: VisionRealm) = Text(
  realm.flavor, color = Moon.copy(alpha = 0.75f), fontSize = 11.sp, lineHeight = 13.sp, fontStyle = FontStyle.Italic, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp),
)

/**
 * The chosen star. Session 96: its name, its completions and its Guardian stay at the top and the orbs and the button at the bottom; only what lies between them, the lenses and
 * their modifiers, scrolls, and only where the screen is too low for it, so nothing is ever cut in half behind the button.
 */
@Composable
private fun StarPane(vm: GameViewModel, hero: HeroState, v: Vision, lens: Item?, onLens: (Item) -> Unit, withTray: Boolean, modifier: Modifier) {
  val lit = v.id in hero.chart.lit
  val shape = RoundedCornerShape(10.dp)
  val head: @Composable (Boolean, Boolean) -> Unit = { tight, low ->
    Text(v.name, color = if (lit) StarGold else Color.White, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 17.sp, lineHeight = 21.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    Row {
      Text(
        "Tier ${v.tier} · Foes Lv ${StarChart.monsterLevel(v.tier)}" + if (tight) "" else if (lit) " · star lit" else if (StarChart.open(hero.chart, v)) " · star dark" else " · no way yet",
        color = if (lit) StarGold else Moon, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
      )
      // Session 97: the completion that makes this star count for the map drops.
      val need = StarTier.forMaps(v.tier)
      GlyphText(if (hero.chart.has(v.id, need)) "✓ +0.8% Maps" else "${need.label}: +0.8% Maps", color = if (hero.chart.has(v.id, need)) StarGold else tierColor(need), fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, softWrap = false)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) {
        RealmBadge(v)
        Text(if (lit) "Guardian: ${v.guardian.shortName}" else (if (tight) "" else "Guardian: ") + v.guardian.displayName, color = Color(0xFFFFB09A), fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
      }
      if (lit) AttuneButton(hero, v) { vm.toggleAttuned(v) }
    }
    if (!low && !withTray) RealmFlavor(v.realm) // where the tray lies in the pane too, it stands at the foot of what scrolls
    TierPips(hero, v, lens)
  }
  val tray = vm.trayOf(hero)
  val middle: @Composable (Boolean) -> Unit = { low ->
      // Session 99: in a low pane the tray comes first, right under the star, so that its four sockets are in view as the chart opens.
      if (withTray && low) {
        OfferingTray(hero, lens, tray, strip = false, onToggle = vm::toggleOffering)
        Spacer(Modifier.height(5.dp))
      }
      LensShelf(hero, lens?.id, onLens) { t -> vm.synthesizeLens(t)?.let(onLens) }
      Spacer(Modifier.height(6.dp))
      if (withTray && !low) {
        OfferingTray(hero, lens, tray, strip = false, onToggle = vm::toggleOffering)
        Spacer(Modifier.height(6.dp))
      }
      if (lens == null) {
        Text("Needs a ${com.example.froddom.domain.StarLenses.name(v)}.", color = Palette.Parchment, fontSize = 12.sp, lineHeight = 15.sp)
      } else {
        Text(lens.name, color = Color(lens.rarity.color), fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
        StarTodoLine(v)
        // The summary by the button says what they pay with everything else; only the Crown-Runes are said here.
        lens.lens!!.let { l -> if (l.mods.isEmpty()) LensModifiers(l, details = false) else { CrestModifiers(l.mods, RiftJuice(), power = l.fate?.power ?: 1f); Text("+${l.juice.runes}% Crown-Runes", color = Palette.Gold, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false) } }
      }
  }
  val orbs: @Composable () -> Unit = { if (lens != null) CrestOrbs(lens, hero) { orb -> vm.craftOrb(lens, orb)?.let { if (it.lens!!.visionId != v.id) onLens(it) } } }
  BoxWithConstraints(modifier.clip(shape).background(PaneBlue).border(1.5.dp, Color(0xFF3C4A8A), shape)) {
   // Session 97: a phone on its side has room to pin little. Session 99: the button alone; all else scrolls above it.
   val low = maxHeight < 330.dp
   val tight = maxWidth < 260.dp
   val summary: @Composable () -> Unit = {
    if (lens != null) SummaryLines(VisionSummary.of(StarChart.plan(lens, hero.itemCeiling, tray)!!, vm.engine?.starBonus ?: ChartBonus()))
   }
   Column(Modifier.fillMaxSize().padding(horizontal = if (low) 9.dp else 12.dp, vertical = if (low) 6.dp else 10.dp)) {
    if (!low) { head(tight, false); Rule() }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = if (low) 1.dp else 6.dp)) {
      if (low) { head(tight, true); Spacer(Modifier.height(5.dp)) }
      middle(low)
      if (!low && withTray) RealmFlavor(v.realm)
      if (low) { Spacer(Modifier.height(6.dp)); orbs(); Spacer(Modifier.height(6.dp)); summary(); RealmFlavor(v.realm) }
    }
    Rule()
    Spacer(Modifier.height(if (low) 4.dp else 6.dp))
    if (lens != null && !low) {
      orbs()
      Spacer(Modifier.height(6.dp))
      summary()
      Spacer(Modifier.height(6.dp))
    }
    // Session 72's rule: toasts lie under a modal, so what bars the way is said here.
    val refusal = vm.engine?.visionBlocker(v, lens?.id, tray)
    if (refusal != null && lens != null) Text(refusal, color = Color(0xFFFF9A8A), fontSize = 11.sp, lineHeight = 13.sp, maxLines = if (low) 2 else 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = if (low) 3.dp else 5.dp))
    val ready = refusal == null
    Box(
      Modifier.fillMaxWidth().clip(shape).background(if (ready) Color(0xFF3A56C8) else Color(0xFF262C4C)).border(2.dp, if (ready) StarGold else Color(0xFF444C78), shape)
        .clickable(enabled = ready) { vm.openVision(v, lens!!) }.padding(vertical = if (low) 7.dp else 9.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(if (tray.isEmpty() || !ready) "Open Vision" else "Open Vision · burn ${tray.size}", color = if (ready) Color.White else Faint, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 15.sp, lineHeight = 18.sp, maxLines = 1, softWrap = false)
    }
   }
  }
}

// ---- Session 97: the four-socket tray ----

/** The Star-Lens's socket and three for Star-Offerings, and under them the pouch: a tap sets an offering or takes it out again. The last one touched says what it does. */
@Composable
internal fun OfferingTray(hero: HeroState, lens: Item?, tray: Set<StarOffering>, strip: Boolean, apex: Boolean = false, onToggle: (StarOffering) -> Unit) {
  var told by remember { mutableStateOf<StarOffering?>(null) }
  val shape = RoundedCornerShape(8.dp)
  Column(Modifier.fillMaxWidth().clip(shape).background(Color(0xFF0C1028)).border(1.dp, Color(0xFFB08A46), shape).padding(horizontal = 6.dp, vertical = 4.dp)) {
    Text("Astrolabe Tray", color = StarGold, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 12.sp, lineHeight = 14.sp, maxLines = 1, softWrap = false)
    val sockets: @Composable () -> Unit = { Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
      if (apex) Socket(if (hero.apex.keys > 0) StarGold else Faint, hero.apex.keys > 0, glows = hero.apex.keys > 0) { if (hero.apex.keys > 0) ApexIcon("apex_key", Modifier.size(36.dp)) else SocketHint("Key") } // Session 103
      else Socket(lens?.let { Color(it.rarity.color) } ?: Faint, lens != null) { if (lens != null) LensIcon(Modifier.size(34.dp)) else SocketHint("Lens") }
      Text("+", color = Faint, fontSize = 16.sp, lineHeight = 18.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
      for (i in 0 until StarOffering.SOCKETS) tray.elementAtOrNull(i).let { o ->
        Socket(o?.let { Color(it.color) } ?: Faint, o != null, glows = o != null, onClick = o?.let { { told = it; onToggle(it) } }) { if (o != null) OfferingIcon(o, Modifier.size(34.dp)) else SocketHint("Empty") }
      }
    } }
    val pouch: @Composable (Modifier) -> Unit = { m -> Row(m, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      StarOffering.entries.forEach { o ->
        val n = hero.offerings(o)
        val tile = RoundedCornerShape(7.dp)
        Row(
          Modifier.weight(1f).then(if (o in tray) Modifier.halo(Color(o.color)) else Modifier).clip(tile).background(if (o in tray) Color(0xFF33407E) else Color(0xFF1A2148)).border(if (o == told || o in tray) 2.dp else 1.dp, if (o in tray) StarGold else Color(o.color).copy(alpha = if (n > 0) 0.7f else 0.25f), tile)
            .clickable { told = o; onToggle(o) }.padding(vertical = 3.dp),
          horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
        ) {
          OfferingIcon(o, Modifier.size(24.dp).alpha(if (n > 0) 1f else 0.35f))
          Text("×$n", color = if (n > 0) Color.White else Faint, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
        }
      }
    } }
    if (strip) Row(Modifier.padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) { sockets(); pouch(Modifier.weight(1f)) }
    else { Spacer(Modifier.height(3.dp)); sockets(); pouch(Modifier.fillMaxWidth().padding(top = 5.dp)) }
    // Session 98: what the ones that are set come to. The line is there without them too, so nothing moves.
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 5.dp)) {
      Text(
        StarOffering.summary(tray, short = maxWidth < 520.dp).ifEmpty { "No Star-Offering set" }, color = if (tray.isEmpty()) Faint else StarGold, fontSize = if (maxWidth < 260.dp) 10.sp else if (maxWidth < 520.dp) 10.5.sp else 12.sp, lineHeight = 14.sp,
        fontWeight = FontWeight.Black, maxLines = if (maxWidth < 260.dp) 2 else 1, overflow = TextOverflow.Ellipsis,
      )
    }
    val o = told
    Text(
      when {
        o == null -> "Star-Offerings: up to ${StarOffering.SOCKETS} different ones sweeten a Vision, and are used up as it opens. Tap one."
        hero.offerings(o) > 0 && o !in tray && tray.size >= StarOffering.SOCKETS -> "The tray is full: take one out to set the ${o.displayName}."
        else -> "${o.displayName}: ${o.effect}." + if (hero.offerings(o) > 0) "" else " You have none."
      },
      color = if (o == null) Moon else Color(o.color), fontSize = 11.sp, lineHeight = 13.sp, minLines = 2, modifier = Modifier.padding(top = 2.dp),
    )
  }
}

/** Session 98: a soft light in [color] round something set in the tray. */
private fun Modifier.halo(color: Color): Modifier = drawBehind { drawGlowOval(Offset(size.width / 2f, size.height / 2f), size.width * 0.72f, size.height * 0.95f, color, 0.85f) }

@Composable
private fun Socket(color: Color, filled: Boolean, glows: Boolean = false, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) = Box(
  Modifier.size(42.dp).then(if (glows) Modifier.halo(color) else Modifier).clip(RoundedCornerShape(9.dp)).background(if (filled) Color(0xFF26306A) else Color(0xFF080B1E)).border(if (filled) 2.dp else 1.dp, color, RoundedCornerShape(9.dp))
    .clickable(enabled = onClick != null) { onClick?.invoke() },
  contentAlignment = Alignment.Center,
) { content() }

@Composable
private fun SocketHint(text: String) = Text(text, color = Faint, fontSize = 9.sp, lineHeight = 11.sp, maxLines = 1, softWrap = false)

/** What the lens, the offerings and the chart come to together. */
@Composable
internal fun SummaryLines(s: VisionSummary) {
  fun pct(v: Float) = (v * 10).roundToInt().let { if (it % 10 == 0) "+${it / 10}%" else "+${it / 10}.${it % 10}%" }
  Text("${pct(s.packSize)} Pack Size · ${pct(s.quantity)} Item Quantity", color = StarGold, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    Text("+${s.rarity}% Loot Rarity", color = StarGold, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
    JuiceTag(s.mapJuice)
  }
}

/** A hairline between the pane's fixed ends and what scrolls between them. */
@Composable
internal fun Rule() = Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(1.dp).background(Color(0xFF3C4A8A)))

/** Every Star-Lens in the bag, highest tier first: a tap sets it and turns the chart to its star. */
@Composable
private fun LensShelf(hero: HeroState, inserted: Long?, onPick: (Item) -> Unit, onSynthesize: (Int) -> Unit) {
  val lenses = hero.bag.filter { it.lens != null }.sortedWith(compareByDescending<Item> { it.lens!!.vision.tier }.thenBy { it.name }.thenByDescending { it.lens!!.mods.size })
  val shape = RoundedCornerShape(8.dp)
  Column(Modifier.fillMaxWidth().clip(shape).background(Color(0xFF0C1028)).border(1.dp, Color(0xFFB08A46), shape).padding(horizontal = 6.dp, vertical = 4.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      Text("Lenses (${lenses.size})", color = StarGold, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 12.sp, lineHeight = 14.sp, maxLines = 1, softWrap = false)
      CombineRow(MapSynthesis.LENS_TIERS.mapNotNull { t -> MapSynthesis.lenses(hero, t)?.let { t to it } }, { "Synthesize ${MapSynthesis.COST}× T$it → 1× T${it + 1} Lens" }, Color(0xFF6C7CC4), Modifier.weight(1f), onSynthesize)
    }
    if (lenses.isEmpty()) Text("None yet. Rift Guardians leave them, and the champions and bosses of Acts III and IV.", color = Moon, fontSize = 11.sp, lineHeight = 13.sp)
    else Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      lenses.forEach { l -> ItemTile(l, null, l.id == inserted, 40.dp, { onPick(l) }) }
    }
  }
}

@Composable
private fun LensModifiers(lens: StarLens, details: Boolean) {
  if (lens.mods.isEmpty()) Text("No modifiers: a plain Vision, plain rewards.", color = Moon, fontSize = 12.sp, lineHeight = 14.sp) else CrestModifiers(lens.mods, lens.juice, details, lens.fate?.power ?: 1f)
}

/** Session 99: the chart of the hero in play, for whatever draws a Star-Lens anywhere: bag, stash, chart or ground. Null where nobody is playing. */
internal val LocalStarChart = compositionLocalOf<ChartState?> { null }

private fun todoColor(t: StarTodo): Color = if (t == StarTodo.UNLIT) StarGold else Color(0xFF9FC0FF)

/** Session 99: the corner badge of a lens whose star is not yet completed at Rare: bright for one still dark, quiet for one half done. */
@Composable
internal fun StarTodoBadge(todo: StarTodo, modifier: Modifier = Modifier) {
  val new = todo == StarTodo.UNLIT
  val shape = RoundedCornerShape(bottomStart = 6.dp)
  GlyphText(
    todo.badge, modifier.clip(shape).background(if (new) StarGold else Color(0xE6141A3C)).padding(horizontal = 3.dp, vertical = 1.dp), color = if (new) Color(0xFF1A1230) else todoColor(todo),
    fontSize = if (new) 8.sp else 11.sp, lineHeight = if (new) 9.sp else 12.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false,
  )
}

/** Session 99: and what it means, on the lens's card. */
@Composable
private fun StarTodoLine(v: Vision, modifier: Modifier = Modifier) {
  val todo = LocalStarChart.current?.todo(v.id) ?: return
  Text(todo.line, modifier, color = todoColor(todo), fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold)
}

/** A Star-Lens's card, in the bag and on the ground. */
@Composable
fun LensDetail(item: Item, lens: StarLens, modifier: Modifier = Modifier) {
  val v = lens.vision
  Column(modifier) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      LensIcon(Modifier.padding(end = 6.dp).size(46.dp))
      Column(Modifier.weight(1f)) {
        Text(item.name, color = Color(item.rarity.color), fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 16.sp, lineHeight = 19.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text("${item.rarity.displayName} Star-Lens · Monsters Lv ${StarChart.monsterLevel(v.tier)} · Max iLvl ${item.itemLevel}", color = Palette.ParchmentDark, fontSize = 11.sp, lineHeight = 13.sp)
      }
    }
    Text("${v.realmLine} · Guardian: ${v.guardian.displayName}", color = realmColor(v.realm), fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold)
    StarTodoLine(v, Modifier.padding(top = 2.dp))
    lens.fate?.let { SealedBadge(it, Modifier.padding(top = 4.dp)) }
    Spacer(Modifier.height(4.dp))
    LensModifiers(lens, details = true)
    if (lens.mods.isNotEmpty()) Text(
      "Modifiers ${lens.mods.size}/${if (item.rarity == Rarity.RARE) RiftCrests.cap(lens.fate) else 2}", color = Palette.ParchmentDark, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, softWrap = false,
    )
    Spacer(Modifier.height(4.dp))
    Text("Set it on the Star Chart, at the Starlight Astrolabe in Oakhaven Watch or the Astronomer's Lee. It is used up when the Vision opens.", color = Moon, fontSize = 11.sp, lineHeight = 14.sp, fontStyle = FontStyle.Italic)
  }
}

// ---- the art (tools/make_star_art.py) ----

/** The Star-Lens, [size] px across. */
internal fun DrawScope.drawLensIcon(c: Offset, size: Float) {
  val img = SpriteBank.images["star_lens"] ?: return drawCircle(Moon, size * 0.35f, c)
  drawImage(
    img, IntOffset.Zero, IntSize(img.width, img.height), IntOffset((c.x - size / 2f).roundToInt(), (c.y - size / 2f).roundToInt()), IntSize(size.roundToInt().coerceAtLeast(1), size.roundToInt().coerceAtLeast(1)),
    filterQuality = FilterQuality.Medium,
  )
}

/** Session 97: a Star-Offering, [size] px across. */
internal fun DrawScope.drawOffering(o: StarOffering, c: Offset, size: Float) {
  val img = SpriteBank.images["star_offerings"] ?: return drawCircle(Color(o.color), size * 0.3f, c)
  val cell = img.height
  drawImage(
    img, IntOffset(o.ordinal * cell, 0), IntSize(cell, cell), IntOffset((c.x - size / 2f).roundToInt(), (c.y - size / 2f).roundToInt()), IntSize(size.roundToInt().coerceAtLeast(1), size.roundToInt().coerceAtLeast(1)),
    filterQuality = FilterQuality.Medium,
  )
}

@Composable
fun OfferingIcon(o: StarOffering, modifier: Modifier) = Canvas(modifier) { drawOffering(o, Offset(size.width / 2f, size.height / 2f), size.minDimension) }

/** A lens on the ground, in its biome's light. */
internal fun DrawScope.drawLens(lens: StarLens, c: Offset, size: Float) {
  drawGlow(c, size * 0.75f, realmColor(lens.vision.realm), 0.5f)
  drawLensIcon(c, size)
}

@Composable
fun LensIcon(modifier: Modifier) = Canvas(modifier) { drawLensIcon(Offset(size.width / 2f, size.height / 2f), size.minDimension) }

/** The Starlight Astrolabe: a star crystal afloat in brass rings over the astral pedestal. */
internal fun DrawScope.drawAstrolabe(c: Offset, u: Float, time: Float, awake: Boolean) {
  val beat = 0.5f + 0.5f * sin(time * 1.9f)
  shadow(c, u * 0.95f, u * 0.4f)
  drawSunLift(c, u * 0.62f, time, awake, starlit = true)
  val bob = if (awake) u * 0.06f * sin(time * 1.4f) else 0f
  val heart = c + Offset(0f, -u * 1.3f + bob)
  if (awake) drawGlow(heart, u * (1.5f + 0.12f * beat), Color(0xFF7FA8FF), 0.4f + 0.14f * beat)
  val rings = SpriteBank.images["astrolabe_rings"]
  fun ring(front: Boolean) {
    val img = rings ?: return
    val w = (u * 2.05f).roundToInt()
    drawImage(
      img, IntOffset(if (front) 192 else 0, 0), IntSize(192, 192), IntOffset((heart.x - w / 2f).roundToInt(), (heart.y - w / 2f).roundToInt()), IntSize(w, w),
      colorFilter = if (awake) null else ColdBrass, filterQuality = FilterQuality.Medium,
    )
  }
  ring(front = false)
  drawSprite(SpriteId.STAR_CRYSTAL, com.example.froddom.engine.SpriteFrame(com.example.froddom.engine.SpritePose.IDLE, facingRight = true), heart + Offset(0f, u * 0.52f), u, 0.52f, colorFilter = if (awake) null else ColdBrass)
  ring(front = true)
  if (awake) for (k in 0 until 6) {
    val a = time * 0.7f + k * 1.047f
    drawGlow(heart + Offset(u * 0.98f * kotlin.math.cos(a), u * 0.34f * sin(a)), u * 0.11f, Color(0xFFFFF4C8), 0.75f)
  }
}
private val ColdBrass = androidx.compose.ui.graphics.ColorFilter.tint(Color(0xFF6E7488), androidx.compose.ui.graphics.BlendMode.Modulate)
