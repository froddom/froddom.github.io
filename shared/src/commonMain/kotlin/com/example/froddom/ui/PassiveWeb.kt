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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.froddom.domain.BuildGuide
import com.example.froddom.domain.BuildGuides
import com.example.froddom.domain.CrownRunes
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.LooseRune
import com.example.froddom.domain.JewelSocket
import com.example.froddom.domain.PassiveNode
import com.example.froddom.domain.PassiveTree
import com.example.froddom.domain.RespecPrompt
import com.example.froddom.domain.StatKind
import com.example.froddom.domain.RuneSwap
import com.example.froddom.domain.SharedStash
import com.example.froddom.domain.Stats
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette
import kotlinx.coroutines.delay
import kotlin.math.abs

/** Session 53: how the Passive Web is being looked at: [zoom] 1 shows the whole web, and [pan] slides it (pixels). */
data class WebCamera(val zoom: Float = 1f, val pan: Offset = Offset.Zero) {
  companion object {
    const val MAX_ZOOM = 3.5f
    const val STEP = 1.35f
  }
}

/**
 * Session 53: the Passive Web laid out on a [size] canvas under [camera] (pure). The whole web, outer ring included, always fits at zoom 1,
 * stretched to the canvas' shape; the pan stops at the web's own edges, so it can't be lost off screen. Session 94: with a [heroClass], that class's Endgame
 * Masteries lie on it too.
 */
class WebLayout(private val size: Size, private val density: Float, private val camera: WebCamera, heroClass: HeroClass? = null) {
  private val masteries = heroClass?.let { PassiveTree.masteriesOf(it) } ?: emptyList()
  val places: List<PassiveNode> = Places + masteries

  private val halfX = (size.width / 2f - PAD_X * density).coerceAtLeast(1f)
  private val halfY = (size.height / 2f - (if (size.height > TALL * density) PAD_Y_TALL else PAD_Y) * density).coerceAtLeast(1f)
  private val unitX = halfX / PassiveTree.RING_X * camera.zoom
  private val unitY = halfY / PassiveTree.RING_Y * camera.zoom
  private val pan = clamped(camera.pan, camera.zoom)

  /** How large nodes and their text are drawn: 1 on a canvas (or a zoom) with room for full-size nodes. */
  val scale: Float = (minOf(unitX, unitY) / density / FULL_SIZE_UNIT).coerceIn(0.6f, 1.3f)

  /** Neighbours on the ring stand too close for long names side by side: those take two lines. */
  val narrow: Boolean = unitX * 0.44f < NARROW_GAP * density

  fun at(x: Float, y: Float) = Offset(
    size.width / 2f + pan.x + (x - PassiveTree.CENTER_X) * unitX,
    size.height / 2f + pan.y + (y - PassiveTree.CENTER_Y) * unitY,
  )
  fun at(n: PassiveNode): Offset = at(n.x, n.y)

  fun radius(n: PassiveNode): Float = density * scale * when {
    n.socket -> SOCKET_R
    n.keystone != null -> KEYSTONE_R
    n.maxRank > 1 -> CAPSTONE_R
    else -> NODE_R
  }

  /**
   * Session 94: where the rank badge of [n], [w] by [h], goes: on the side that faces the web's centre. A Mastery at the ring's left or right has neighbours above and
   * below, so its badge lies beside it: outward, where the canvas' margin is, but inward for the one at mid-height, which stands farthest out.
   */
  fun badge(n: PassiveNode, w: Float, h: Float): Rect {
    val p = at(n)
    val r = radius(n) * BADGE_SEAT
    val dx = n.x - PassiveTree.CENTER_X
    val dy = n.y - PassiveTree.CENTER_Y
    if (!n.mastery || abs(dx) < 0.6f) return Rect(Offset(p.x - w / 2f, if (dy < 0f) p.y + r else p.y - r - h), Size(w, h))
    val toRight = (dx > 0f) == (abs(dy) > 0.1f)
    val x = if (toRight) p.x + r else p.x - r - w
    return Rect(Offset(if (p.x in 0f..size.width) x.coerceIn(1f, (size.width - w - 1f).coerceAtLeast(1f)) else x, p.y - h / 2f), Size(w, h))
  }

  /**
   * Session 104: where the link from [a] to [b] bends (the control point of its curve), or null if it runs straight. A Mastery stands in the middle of some links, and no road leads through
   * it: drawn straight, Falcon's Eye to Deadeye Hawk looked like two links by way of Dawnblade. Such a link goes round, on the side away from the Mastery's rank badge.
   */
  fun bend(a: PassiveNode, b: PassiveNode): Offset? {
    val from = at(a); val to = at(b)
    val mid = (from + to) / 2f
    val m = masteries.firstOrNull { (at(it) - mid).getDistance() < radius(it) } ?: return null
    val along = to - from
    val side = Offset(-along.y, along.x) / along.getDistance()
    val badge = badge(m, 1f, 1f).center - at(m)
    val away = if (side.x * badge.x + side.y * badge.y > 0f) -1f else 1f
    return mid + side * (away * 2f * (radius(m) + CLEAR * density * scale)) // a curve comes half as far as its control point
  }

  /** Session 54: how far a Jewel Socket reaches in x and y: a circle in the layout, stretched with the canvas. */
  val reach: Size get() = Size(PassiveTree.SOCKET_RADIUS * unitX, PassiveTree.SOCKET_RADIUS * unitY)

  /** The node or Jewel Socket under a tap, with a finger's slack. */
  fun hit(tap: Offset): PassiveNode? =
    places.minByOrNull { (at(it) - tap).getDistance() - radius(it) }?.takeIf { (at(it) - tap).getDistance() < radius(it) + 14 * density }

  /** [camera] zoomed by [factor] about [point] (which stays put under the finger or cursor), then slid by [slide]. */
  fun moved(point: Offset, factor: Float, slide: Offset = Offset.Zero): WebCamera {
    val zoom = (camera.zoom * factor).coerceIn(1f, WebCamera.MAX_ZOOM)
    val rel = point - Offset(size.width / 2f, size.height / 2f)
    return WebCamera(zoom, clamped(rel - (rel - pan) * (zoom / camera.zoom) + slide, zoom))
  }

  private fun clamped(p: Offset, zoom: Float): Offset {
    val maxX = halfX * (zoom - 1f)
    val maxY = halfY * (zoom - 1f)
    return Offset(p.x.coerceIn(-maxX, maxX), p.y.coerceIn(-maxY, maxY))
  }

  companion object {
    /** Margins (dp) that leave room for the outer ring's nodes and names. */
    const val PAD_X = 34f
    const val PAD_Y = 36f
    /** A canvas over [TALL] dp high has full-size nodes, and room for two-line names over them. */
    const val PAD_Y_TALL = 46f
    const val TALL = 400f
    const val NARROW_GAP = 125f
    const val FULL_SIZE_UNIT = 215f
    const val NODE_R = 12f
    const val CAPSTONE_R = 16f
    const val KEYSTONE_R = 19f
    const val SOCKET_R = 15f
    /** How far a link stays off the Mastery it goes round. */
    const val CLEAR = 7f
    /** Where on a node's radius its rank badge begins. */
    const val BADGE_SEAT = 0.72f
    private val Places = PassiveTree.nodes + PassiveTree.sockets.map { it.node }
  }
}

/** Two-letter stat glyph shown inside a passive node: its first stat, or a Capstone's largest. */
private fun nodeGlyph(n: PassiveNode): String = when (n.bonus.lines().let { l -> if (n.maxRank > 1) l.maxByOrNull { it.value } else l.firstOrNull() }?.kind) {
  StatKind.MAX_HP -> "HP"
  StatKind.MAX_MANA -> "MP"
  StatKind.ARMOUR -> "AR"
  StatKind.FLAT_DAMAGE -> "+D"
  StatKind.DAMAGE_PCT -> "D%"
  StatKind.SPELL_POWER -> "SP"
  StatKind.ATTACK_SPEED -> "AS"
  StatKind.CAST_SPEED -> "CS"
  StatKind.CRIT -> "CR"
  StatKind.MOVE_SPEED -> "MS"
  StatKind.LIFE_ON_HIT -> "LH"
  StatKind.BLOCK -> "BL"
  StatKind.DAMAGE_REDUCTION -> "DR"
  StatKind.COOLDOWN_REDUCTION -> "CD"
  StatKind.FIND -> "GF"
  StatKind.HOLY_DAMAGE -> "HD"
  StatKind.SHADOW_DAMAGE -> "SD"
  StatKind.HEAVY_HIT -> "HH"
  StatKind.EVASION -> "EV"
  StatKind.MAGIC_FIND -> "MF"
  StatKind.PICKUP_RADIUS -> "PR"
  StatKind.SHRINE_DURATION -> "SH"
  StatKind.LIFE_REGEN -> "LR"
  StatKind.ARMOUR_PCT -> "A%"
  StatKind.MAX_HP_PCT -> "H%"
  null -> ""
}

private val NodeDark = Color(0xFF1A120A)
private val LinkDark = Color(0xFF5A4A30)
private val LockRed = Color(0xFFB8503C)

/** The Passive Web tab: the web beside its detail pane, or above it where the window is taller than wide. */
@Composable
fun PassiveTab(vm: GameViewModel, hero: HeroState) {
  var selectedId by remember { mutableStateOf<String?>(null) }
  var camera by remember { mutableStateOf(WebCamera()) }
  var canvas by remember { mutableStateOf(Size.Zero) }
  val density = LocalDensity.current.density
  // Session 94: the Build Suggestions, in the pane's place of a node's detail; the chosen one marks its next node on the web.
  var guides by remember { mutableStateOf(false) }
  val guide = BuildGuides.of(vm.guideId)?.takeIf { it.heroClass == hero.heroClass }
  val zoomBy = { factor: Float -> camera = WebLayout(canvas, density, camera).moved(Offset(canvas.width / 2f, canvas.height / 2f), factor) }
  val web: @Composable (Modifier) -> Unit = { m ->
    SectionBox(m) { WebCanvas(hero, selectedId, guide?.next(hero), { camera }, { camera = it }, { canvas = it }, { selectedId = it; guides = false }) }
  }
  val pane: @Composable (Modifier) -> Unit = { m ->
    NodePane(vm, hero, selectedId, guide, guides, { guides = !guides; selectedId = null }, camera.zoom, zoomBy, { camera = WebCamera() }, m)
  }
  BoxWithConstraints(Modifier.fillMaxSize()) {
    if (maxHeight > maxWidth) {
      Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        web(Modifier.weight(1f).fillMaxWidth())
        pane(Modifier.height(250.dp).fillMaxWidth())
      }
    } else {
      Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        web(Modifier.weight(1f).fillMaxHeight())
        pane(Modifier.width(250.dp).fillMaxHeight())
      }
    }
  }
}

@Composable
private fun WebCanvas(
  hero: HeroState, selectedId: String?, suggestedId: String?, camera: () -> WebCamera, onCamera: (WebCamera) -> Unit, onSize: (Size) -> Unit, onSelect: (String) -> Unit,
) {
  val tm = rememberTextMeasurer(cacheSize = 96)
  val heroClass = hero.heroClass
  val density = LocalDensity.current.density
  Canvas(
    Modifier.fillMaxSize().clipToBounds().onSizeChanged { onSize(Size(it.width.toFloat(), it.height.toFloat())) }
      // One finger (or the mouse) slides, two pinch, the wheel zooms about the cursor.
      .pointerInput(Unit) {
        detectTransformGestures { centroid, slide, zoom, _ ->
          onCamera(WebLayout(Size(size.width.toFloat(), size.height.toFloat()), density, camera()).moved(centroid, zoom, slide))
        }
      }
      .pointerInput(Unit) {
        awaitPointerEventScope {
          while (true) {
            val e = awaitPointerEvent()
            val c = e.changes.firstOrNull()
            if (e.type != PointerEventType.Scroll || c == null || c.scrollDelta.y == 0f) continue
            val factor = if (c.scrollDelta.y < 0f) WHEEL_STEP else 1f / WHEEL_STEP
            onCamera(WebLayout(Size(size.width.toFloat(), size.height.toFloat()), density, camera()).moved(c.position, factor))
            c.consume()
          }
        }
      }
      .pointerInput(heroClass) {
        detectTapGestures { tap -> WebLayout(Size(size.width.toFloat(), size.height.toFloat()), density, camera(), heroClass).hit(tap)?.let { onSelect(it.id) } }
      }
      .padPoints(
        points = { s -> WebLayout(s, density, camera(), heroClass).let { web -> web.places.map { n -> PadPoint(n.id, web.at(n), web.radius(n)) { onSelect(n.id) } } } },
        onReach = { s, p -> onCamera(WebLayout(s, density, camera()).moved(Offset.Zero, 1f, Offset(s.width / 2f, s.height / 2f) - p.at)) },
      ),
  ) {
    drawWeb(hero, selectedId, suggestedId, WebLayout(size, density, camera(), heroClass), tm)
  }
}

private const val WHEEL_STEP = 1.15f

private fun DrawScope.drawWeb(hero: HeroState, selectedId: String?, suggestedId: String?, web: WebLayout, tm: TextMeasurer) {
  val s = web.scale
  val masteries = PassiveTree.masteriesOf(hero.heroClass)
  val all = PassiveTree.nodes + masteries
  val centre = web.at(PassiveTree.CENTER_X, PassiveTree.CENTER_Y)
  drawAuras(hero, selectedId, web)
  PassiveTree.nodes.filter { it.root }.forEach { drawLine(Color(0xFF8A7A5A), centre, web.at(it), 3.dp.toPx() * s) }
  PassiveTree.links.forEach { (a, b) ->
    val lit = a in hero.passives && b in hero.passives
    // Session 104: the way to the suggested node is marked from what the hero holds.
    val asked = !lit && (a == suggestedId && b in hero.passives || b == suggestedId && a in hero.passives)
    val from = PassiveTree.node(a)!!; val to = PassiveTree.node(b)!!
    val color = if (lit) Palette.Gold else if (asked) Palette.Good else LinkDark
    val width = (if (lit || asked) 4f else 2.5f).dp.toPx() * s
    val bend = web.bend(from, to)
    if (bend == null) drawLine(color, web.at(from), web.at(to), width)
    else drawPath(Path().apply { moveTo(web.at(from).x, web.at(from).y); quadraticTo(bend.x, bend.y, web.at(to).x, web.at(to).y) }, color, style = Stroke(width))
  }
  // Session 94: each Mastery's short tie to the Capstone that opens it, over the ring's own line.
  masteries.forEach { m ->
    val lit = m.id in hero.passives
    drawLine(if (lit) Palette.Gold else Color(m.branch.color).copy(alpha = if (m.requires in hero.passives) 0.9f else 0.45f), web.at(PassiveTree.node(m.requires!!)!!), web.at(m), (if (lit) 4f else 3f).dp.toPx() * s)
  }
  // Rival Keystones: a broken red tie that no point ever travels along.
  val dash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx() * s, 5.dp.toPx() * s))
  PassiveTree.outerNodes.forEach { n ->
    val rival = n.keystone?.rival?.takeIf { it > n.keystone } ?: return@forEach
    drawLine(LockRed.copy(alpha = 0.8f), web.at(n), web.at(PassiveTree.node(rival.nodeId)!!), 2.dp.toPx() * s, pathEffect = dash)
  }
  drawCircle(Palette.Parchment, 8.dp.toPx() * s, centre)
  // Session 94: a ring of light about the node the chosen Build Suggestion takes next.
  suggestedId?.let { PassiveTree.node(it) }?.let { n ->
    val r = web.radius(n) + 5.dp.toPx() * s
    drawCircle(Palette.Good.copy(alpha = 0.3f), r, web.at(n), style = Stroke(6.dp.toPx() * s))
    drawCircle(Palette.Good, r, web.at(n), style = Stroke(2.dp.toPx() * s))
  }
  all.forEach { n -> drawNode(hero, n, n.id == selectedId, web, tm) }
  PassiveTree.sockets.forEach { drawSocket(hero, it, it.id == selectedId, web) }
  // Names last, so no node or line runs over one. The selected node's goes on top of all.
  val plates = NamePlates(hero, web, tm, this, all)
  all.filter { it.id != selectedId && (it.outer && s >= NAMES_FROM || it.keystone != null && s >= INNER_NAMES_FROM) }.forEach { drawName(hero, it, web, tm, plates, always = false) }
  // (A chosen Jewel Socket, or a Mastery with no room for its name, is named in the pane: its neighbours stand too close above and below for a label here.)
  selectedId?.let { PassiveTree.node(it) }?.let { drawName(hero, it, web, tm, plates, always = !it.mastery) }
}

/** Session 94: what the names on the web must keep clear of: every node with its badge, and the names already [placed]. */
private class NamePlates(hero: HeroState, web: WebLayout, tm: TextMeasurer, scope: DrawScope, nodes: List<PassiveNode>) {
  /** A node's circle (a Keystone's diamond lies inside its own) and its rank badge. */
  class Body(val node: PassiveNode, val at: Offset, val radius: Float, val badge: Rect?) {
    fun touches(r: Rect): Boolean =
      (Offset(at.x.coerceIn(r.left, r.right), at.y.coerceIn(r.top, r.bottom)) - at).getDistance() < radius || badge?.overlaps(r) == true
  }

  val bodies: Map<String, Body> = (nodes + PassiveTree.sockets.map { it.node }).associate { n ->
    n.id to Body(n, web.at(n), web.radius(n), if (n.maxRank > 1) scope.badgeOf(hero, n, web, tm).second else null)
  }
  val placed = ArrayList<Rect>()

  /** Whether [plate] covers nothing. A shared node's name in its own place ([usual]) only has to clear the Masteries: the rest of the web is laid out around it. */
  fun free(plate: Rect, usual: Boolean): Boolean = bodies.values.none { (it.node.mastery || !usual) && it.touches(plate) } && (usual || placed.none { it.overlaps(plate) })
}

/** The rank badge of [n] and where it lies. */
private fun DrawScope.badgeOf(hero: HeroState, n: PassiveNode, web: WebLayout, tm: TextMeasurer): Pair<TextLayoutResult, Rect> {
  val s = web.scale
  val rank = hero.rank(n.id)
  val text = tm.measure(
    "$rank/${n.maxRank}",
    TextStyle(
      color = if (rank == n.maxRank) Palette.Ink else if (rank > 0) Palette.Gold else Palette.ParchmentDark, fontSize = (9 * s).sp, lineHeight = (11 * s).sp, fontWeight = FontWeight.Black,
    ),
    softWrap = false, maxLines = 1,
  )
  return text to web.badge(n, text.size.width + 8.dp.toPx() * s, text.size.height + 1.dp.toPx() * s)
}

/** Below these scales the outer ring's nodes, and the inner corner Keystones, are named only while selected. */
private const val NAMES_FROM = 0.66f
private const val INNER_NAMES_FROM = 0.75f

/**
 * Session 54: under everything, the light each Crown-Rune casts over its socket's radius, and a halo behind every allocated passive it
 * amplifies. A chosen socket shows its reach too, in pale light, while it is empty or asleep.
 */
private fun DrawScope.drawAuras(hero: HeroState, selectedId: String?, web: WebLayout) {
  for (s in PassiveTree.sockets) {
    val rune = hero.runes[s.id]?.rune
    val awake = rune != null && s.open(hero.passives)
    val chosen = s.id == selectedId
    if (!awake && !chosen) continue
    val color = if (awake) Color(rune.color) else Palette.Parchment
    val c = web.at(s.node)
    scale(web.reach.width / web.reach.height, 1f, c) {
      val r = web.reach.height
      // Brightest at the jewel, a faint swell near the rim so the reach can be read, then nothing.
      val a = if (!awake) 0.55f else if (chosen) 1.3f else 1f
      drawCircle(
        Brush.radialGradient(
          0f to color.copy(alpha = 0.30f * a), 0.5f to color.copy(alpha = 0.13f * a), 0.88f to color.copy(alpha = 0.12f * a), 1f to color.copy(alpha = 0f), center = c, radius = r,
        ),
        r, c,
      )
    }
    for (n in CrownRunes.reached(s, hero.passives)) {
      val p = web.at(n)
      val r = web.radius(n) * 1.9f
      drawCircle(Brush.radialGradient(0.45f to color.copy(alpha = if (awake) 0.75f else 0.4f), 1f to color.copy(alpha = 0f), center = p, radius = r), r, p)
    }
  }
}

/** Session 54: a Jewel Socket: a dark well, gold-rimmed once open, with the jewel's sprite in it (faint while the socket is closed). */
private fun DrawScope.drawSocket(hero: HeroState, s: JewelSocket, selected: Boolean, web: WebLayout) {
  val p = web.at(s.node)
  val r = web.radius(s.node)
  val open = s.open(hero.passives)
  val rune = hero.runes[s.id]?.rune
  drawCircle(Brush.radialGradient(0f to Color(0xFF050302), 0.7f to NodeDark, 1f to Color(0xFF3A2A18), center = p, radius = r), r, p)
  drawCircle(
    if (selected) Color.White else if (open) Palette.Gold else Color(s.node.branch.color).copy(alpha = 0.45f), r, p, style = Stroke((if (selected || open) 2.5f else 1.5f).dp.toPx() * web.scale),
  )
  if (rune != null) drawRune(rune, p, r * 2.5f, if (open) 1f else 0.4f)
  else if (!open) (r * 0.5f).let { g -> inset(p.x - g, p.y - g, size.width - p.x - g, size.height - p.y - g) { drawGlyph(Glyph.LOCK, Palette.ParchmentDark.copy(alpha = 0.7f)) } }
}

private fun DrawScope.drawNode(hero: HeroState, n: PassiveNode, selected: Boolean, web: WebLayout, tm: TextMeasurer) {
  val p = web.at(n)
  val r = web.radius(n)
  val s = web.scale
  val rank = hero.rank(n.id)
  val owned = rank > 0
  val available = hero.canAllocate(n.id)
  val locked = PassiveTree.lockedBy(n.id, hero.passives) != null
  val branch = Color(n.branch.color)
  val ring = when {
    selected -> Color.White
    locked -> LockRed
    available -> Palette.Gold
    n.keystone != null -> if (owned) Palette.Gold else Palette.Gold.copy(alpha = 0.5f)
    owned -> Palette.Ink
    else -> branch.copy(alpha = 0.5f)
  }
  val stroke = Stroke((if (available || selected) 3.5f else if (n.keystone != null) 2.5f else 2f).dp.toPx() * s)
  if (n.keystone != null) {
    // Keystones: a big gilded diamond; a locked one is dark, rimmed in red, with a padlock.
    val d = Path().apply { moveTo(p.x, p.y - r); lineTo(p.x + r, p.y); lineTo(p.x, p.y + r); lineTo(p.x - r, p.y); close() }
    if (owned) drawCircle(branch.copy(alpha = 0.35f), r * 1.35f, p)
    drawPath(d, if (owned) branch else NodeDark)
    drawPath(d, ring, style = stroke)
    if (locked) {
      val g = r * 0.52f
      inset(p.x - g, p.y - g, size.width - p.x - g, size.height - p.y - g) { drawGlyph(Glyph.LOCK, LockRed) }
    } else drawCircle(if (owned) Palette.Ink else if (available) Palette.Gold else Palette.Gold.copy(alpha = 0.5f), 4.dp.toPx() * s, p)
    return
  }
  drawCircle(if (owned) branch else NodeDark, r, p)
  drawCircle(ring, r, p, style = stroke)
  if (n.mastery) {
    // Session 94: a Mastery's inner ring is eight notches, one lit for each rank.
    val inner = r * 0.76f
    val step = 360f / n.maxRank
    for (i in 0 until n.maxRank) drawArc(
      if (i < rank) Palette.Ink else branch.copy(alpha = if (owned) 0f else 0.6f), -90f + step * i + 7f, step - 14f, false, p - Offset(inner, inner), Size(inner * 2f, inner * 2f), style = Stroke(2.5.dp.toPx() * s),
    )
  } else if (n.maxRank > 1) drawCircle(if (owned) Palette.Ink.copy(alpha = 0.6f) else branch.copy(alpha = 0.5f), r * 0.76f, p, style = Stroke(1.dp.toPx() * s))
  val glyph = tm.measure(
    nodeGlyph(n), TextStyle(color = if (owned) Palette.Ink else branch.copy(alpha = 0.9f), fontSize = (8 * s).sp, lineHeight = (10 * s).sp, fontWeight = FontWeight.Black),
    softWrap = false, maxLines = 1,
  )
  drawText(glyph, topLeft = p - Offset(glyph.size.width / 2f, glyph.size.height / 2f))
  if (n.maxRank > 1) {
    // The rank badge ([WebLayout.badge]): the name takes another side.
    val full = rank == n.maxRank
    val (badge, place) = badgeOf(hero, n, web, tm)
    val box = place.size
    val at = place.topLeft
    val corner = CornerRadius(box.height / 2f)
    drawRoundRect(if (full) Palette.Gold else NodeDark, at, box, corner)
    drawRoundRect(if (owned) Palette.Gold else branch.copy(alpha = 0.6f), at, box, corner, style = Stroke(1.2.dp.toPx() * s))
    drawText(badge, topLeft = at + Offset((box.width - badge.size.width) / 2f, (box.height - badge.size.height) / 2f))
  }
}

/** [n]'s name on a dark plate, held inside the canvas. Session 94: where it would cover a node, a badge or another name it moves to another side, or is left out unless [always]. */
private fun DrawScope.drawName(hero: HeroState, n: PassiveNode, web: WebLayout, tm: TextMeasurer, plates: NamePlates, always: Boolean) {
  val p = web.at(n)
  val r = web.radius(n)
  val gap = 2.dp.toPx()
  val color = when {
    PassiveTree.lockedBy(n.id, hero.passives) != null -> Color(0xFFD8907E)
    n.keystone != null -> Palette.Gold
    else -> Palette.Parchment
  }
  val sp = 10f * web.scale.coerceIn(0.8f, 1.1f)
  // A long name at the ring's sides takes two lines, so it doesn't reach into the inner web; on a narrow web every long one does.
  val side = n.outer && abs(n.x - PassiveTree.CENTER_X) > PassiveTree.RING_X - 0.01f
  val text = if (n.outer && (side || web.narrow) && n.name.length > 14) n.name.replaceFirst(' ', '\n') else n.name
  val style = TextStyle(
    color = color, fontSize = sp.sp, lineHeight = (sp + 2f).sp, fontWeight = FontWeight.Black, fontFamily = MedievalFont, textAlign = TextAlign.Center,
  )
  // Outer nodes and the corner Keystones are named on their outward side, where the web has nothing else; the rest on their inward side.
  val above = (n.y < PassiveTree.CENTER_Y) == (n.outer || n.keystone != null)
  if (p.x < -r || p.y < -r || p.x > size.width + r || p.y > size.height + r) return
  val pad = 3.dp.toPx()
  val body = plates.bodies.getValue(n.id)
  /** Every place for [layout], the best first. */
  fun places(layout: TextLayoutResult): List<Rect> {
    val w = layout.size.width + 2 * pad
    val h = layout.size.height.toFloat()
    fun plate(x: Float, y: Float) = Rect(Offset(x.coerceIn(0f, (size.width - w).coerceAtLeast(0f)), y.coerceIn(0f, (size.height - h).coerceAtLeast(0f))), Size(w, h))
    val x = p.x - w / 2f
    if (!n.mastery) plate(x, if (above) p.y - r - gap - h else p.y + r + gap).let { if (plates.free(it, usual = true)) return listOf(it) }
    val top = plate(x, minOf(p.y - r, body.badge?.top ?: p.y) - gap - h)
    val foot = plate(x, maxOf(p.y + r, body.badge?.bottom ?: p.y) + gap)
    val left = plate(minOf(p.x - r, body.badge?.left ?: p.x) - gap - w, p.y - h / 2f)
    val right = plate(maxOf(p.x + r, body.badge?.right ?: p.x) + gap, p.y - h / 2f)
    val sides = listOf(if (above) top else foot, if (above) foot else top, left, right)
    return sides.filter { plates.free(it, usual = false) }.ifEmpty { if (always) sides.take(1) else emptyList() }
  }
  var layout = tm.measure(text, style, softWrap = false, maxLines = 2)
  var place = places(layout).firstOrNull()
  // A Mastery's name that fits nowhere in one line may in two.
  if (n.mastery && ' ' in n.name && (place == null || !plates.free(place, usual = false))) {
    val folded = tm.measure(n.name.replaceFirst(' ', '\n'), style, softWrap = false, maxLines = 2)
    places(folded).firstOrNull()?.takeIf { plates.free(it, usual = false) }?.let { layout = folded; place = it }
  }
  val at = place ?: return
  plates.placed += at
  drawRoundRect(Color(0xE02A1C10), at.topLeft, at.size, CornerRadius(4.dp.toPx()))
  drawText(layout, topLeft = at.topLeft + Offset(pad, 0f))
}

@Composable
private fun NodePane(
  vm: GameViewModel, hero: HeroState, selectedId: String?, guide: BuildGuide?, guides: Boolean, toggleGuides: () -> Unit, zoom: Float, zoomBy: (Float) -> Unit, showAll: () -> Unit, modifier: Modifier,
) {
  val prompt = vm.respecPrompt
  LaunchedEffect(prompt) { if (prompt != RespecPrompt()) { delay(RespecPrompt.SECONDS * 1000L); vm.clearRespecPrompt() } }
  DisposableEffect(Unit) { onDispose { vm.clearRespecPrompt() } }
  SectionBox(modifier) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      Box(Modifier.weight(1f)) { SectionTitle("Passive Points: ${hero.unspentPoints}") }
      WebPill(if (guides) "Close" else "Builds", holds = "Builds", modifier = Modifier.spot("builds")) { toggleGuides() }
    }
    // Session 72: why a respec can't happen is said here, where it was asked for, not in a toast behind the drawer.
    Text(
      prompt.note ?: if (prompt.armed) "Unlearn all ${hero.pointsSpent} points for ${hero.respecCost} gold? Tap Confirm."
      else "${hero.pointsSpent} spent. Grow outward from a root by the centre to the outer Mastery Ring.",
      color = if (prompt.note != null || prompt.armed) Palette.Gold else Palette.ParchmentDark, fontSize = 11.sp, lineHeight = 13.sp, minLines = 2, maxLines = 2,
    )
    Spacer(Modifier.height(4.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
      WebPill("-", enabled = zoom > 1.01f) { zoomBy(1f / WebCamera.STEP) }
      WebPill("+", enabled = zoom < WebCamera.MAX_ZOOM - 0.01f) { zoomBy(WebCamera.STEP) }
      WebPill("Fit", enabled = zoom > 1.01f) { showAll() }
      Spacer(Modifier.weight(1f))
      if (hero.passives.isNotEmpty()) {
        // Session 72: Confirm keeps the first label's width: it used to shrink away from under the finger that had just tapped Respec.
        val ask = "Respec · ${hero.respecCost}g"
        WebPill(if (prompt.armed) "Confirm?" else ask, danger = prompt.armed, holds = ask, tall = true, onClick = vm::tapRespec)
      }
    }
    Spacer(Modifier.height(5.dp))
    if (guides) {
      GuidePane(vm, hero, guide, Modifier.weight(1f).fillMaxWidth())
      return@SectionBox
    }
    val socket = selectedId?.let { PassiveTree.socket(it) }
    if (socket != null) {
      SocketDetail(vm, hero, socket, Modifier.weight(1f).fillMaxWidth())
      return@SectionBox
    }
    val node = selectedId?.let { PassiveTree.node(it) }
    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
      if (node == null) WebHelp(hero) else NodeDetail(hero, node)
    }
    if (node != null) {
      val can = hero.canAllocate(node.id)
      val rank = hero.rank(node.id)
      ParchmentButton(
        when {
          PassiveTree.lockedBy(node.id, hero.passives) != null -> "🔒 Locked by its rival"
          rank > 0 && rank == node.maxRank -> if (node.maxRank > 1) "Mastered $rank/${node.maxRank}" else "Allocated"
          can && node.maxRank > 1 -> "Allocate rank ${rank + 1}/${node.maxRank}"
          can -> "Allocate"
          hero.unspentPoints <= 0 -> "No points"
          node.requires != null && node.requires !in hero.passives -> "Needs ${PassiveTree.node(node.requires)!!.name}"
          else -> "Not connected"
        },
        { vm.allocate(node.id) }, Modifier.fillMaxWidth(), primary = can, enabled = can,
      )
    }
  }
}

@Composable
private fun WebHelp(hero: HeroState) {
  Text(
    "Tap a node to inspect it. Drag to move the web; pinch, scroll or use + and - to zoom.\nDiamonds are Keystones; on the outer ring, taking one locks its rival. Ringed Capstones there take up to ${PassiveTree.CAPSTONE_RANKS} points.\nThe notched nodes, ${PassiveTree.masteriesOf(hero.heroClass).joinToString(", ") { it.name }}, are your class's Endgame Masteries of ${PassiveTree.MASTERY_RANKS} ranks.\nBuilds, above, suggests where each point can go.\nThe three round wells are Jewel Sockets for Crown-Runes.",
    color = Palette.Parchment, fontSize = 12.sp, lineHeight = 15.sp,
  )
  val ks = hero.keystones
  if (ks.isNotEmpty()) {
    Spacer(Modifier.height(6.dp))
    ks.forEach { GlyphText("◆ ${it.displayName}", color = Palette.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) }
  }
}

/** Session 94: the class's Build Suggestions, or the chosen one: what to take next, its Masteries, and the whole road ten levels at a time. */
@Composable
private fun GuidePane(vm: GameViewModel, hero: HeroState, guide: BuildGuide?, modifier: Modifier) {
  if (guide == null) {
    Column(modifier.verticalScroll(rememberScrollState())) {
      BuildGuides.forClass(hero.heroClass).forEach { g ->
        val shape = RoundedCornerShape(8.dp)
        Column(Modifier.fillMaxWidth().spot("build_${g.id}").clip(shape).background(Palette.Leather).border(1.5.dp, Palette.Ink, shape).clickable { vm.guideId = g.id }.padding(horizontal = 8.dp, vertical = 5.dp)) {
          Text(g.shortName, color = Palette.Gold, fontSize = 13.sp, lineHeight = 15.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
          Text(g.summary, color = Palette.Parchment, fontSize = 11.sp, lineHeight = 13.sp)
          Text(
            "From Lv ${g.masteryLevel}: ${g.masteries.joinToString(", ") { (n, _) -> n.name }}", color = Palette.ParchmentDark, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1, softWrap = false,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Spacer(Modifier.height(5.dp))
      }
    }
    return
  }
  val next = guide.next(hero)?.let { PassiveTree.node(it) }
  Column(modifier) {
    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
          guide.shortName, color = Palette.Gold, fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 14.sp, lineHeight = 17.sp, maxLines = 1, softWrap = false,
          overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        WebPill("Others") { vm.guideId = null }
      }
      Text(
        "${guide.taken(hero)} of ${guide.path.size} points · Masteries from Lv ${guide.masteryLevel}:", color = Palette.ParchmentDark, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, softWrap = false,
        overflow = TextOverflow.Ellipsis,
      )
      guide.masteries.forEach { (n, ranks) ->
        Text("${n.name} ${hero.rank(n.id)}/$ranks", color = Color(n.branch.color), fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
      }
      Spacer(Modifier.height(4.dp))
      Text(guide.summary, color = Palette.Parchment, fontSize = 12.sp, lineHeight = 15.sp)
      guide.path.chunked(GUIDE_LEVELS).forEachIndexed { i, ids ->
        Spacer(Modifier.height(4.dp))
        val from = i * GUIDE_LEVELS + 2
        Text("Lv $from to ${from + ids.size - 1}", color = Palette.ParchmentDark, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, softWrap = false)
        Text(
          ids.groupingBy { it }.eachCount().entries.joinToString(", ") { (id, n) -> PassiveTree.node(id)!!.name + if (n > 1) " ×$n" else "" },
          color = Palette.Parchment, fontSize = 12.sp, lineHeight = 15.sp,
        )
      }
    }
    val can = next != null && hero.unspentPoints > 0
    next?.let { n -> PassiveTree.neighbours(n.id).firstOrNull { it in hero.passives && hero.rank(n.id) == 0 } }?.let {
      Text("${next.name} joins ${PassiveTree.node(it)!!.name}.", color = Palette.Good, fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
    ParchmentButton(
      when {
        next == null -> "Nothing left to take"
        else -> (if (can) "Take " else "Next: ") + next.name + if (next.maxRank > 1) " ${hero.rank(next.id) + 1}/${next.maxRank}" else ""
      },
      { next?.let { vm.allocate(it.id) } }, Modifier.fillMaxWidth().spot("takeNext"), primary = can, enabled = can,
    )
  }
}

private const val GUIDE_LEVELS = 10

/** Session 54: a chosen Jewel Socket: what is in it and what that gives, then every Crown-Rune in the bag and the stash with what it would change, each a tap from being set. */
@Composable
private fun SocketDetail(vm: GameViewModel, hero: HeroState, socket: JewelSocket, modifier: Modifier) {
  val open = socket.open(hero.passives)
  val set = hero.runes[socket.id]
  Column(modifier.verticalScroll(rememberScrollState())) {
    Text(
      socket.node.name, color = Color(socket.node.branch.color), fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 17.sp, lineHeight = 20.sp,
      maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
    )
    val reached = CrownRunes.reached(socket, hero.passives).size
    Text("Jewel Socket · $reached allocated in reach", color = Palette.ParchmentDark, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1, softWrap = false)
    if (!open) GlyphText(
      "🔒 Allocate ${socket.beside.joinToString(" or ") { it.displayName }} to open it." + if (set != null) " Its rune sleeps until then." else "",
      color = Color(0xFFE8907A), fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold,
    )
    // Session 106: what is set and its lore first, then a rule, then what could be set instead.
    socketParts(hero, vm.engine?.stash ?: SharedStash(), socket).forEach { part ->
      when (part) {
        is SocketPart.Jewel -> {
          Spacer(Modifier.height(5.dp))
          RuneRow(part.item, "Remove", enabled = !hero.bagFull) { vm.unsocketRune(socket.id) }
          StatFlow(part.item.stats, faded = !open)
          val extra = CrownRunes.amplified(socket, part.item, hero.passives, hero.passiveRanks)
          // Session 109: what it amplifies stands apart from its own stats, a line to a bonus.
          val reach = inReach(part.item.amplify, extra)
          Column(Modifier.padding(top = 8.dp, bottom = 4.dp).spot("socketReach")) {
            Text(reach.first(), color = ReachCyan, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
            reach.drop(1).forEach {
              Text(it, Modifier.padding(start = 8.dp), color = (if (extra == Stats.ZERO) Palette.ParchmentDark else Palette.Good).copy(alpha = if (open) 1f else 0.65f), fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            }
          }
        }
        is SocketPart.Lore -> Text(
          part.text, Modifier.padding(top = 3.dp).spot("socketLore"), color = Palette.ParchmentDark, fontSize = 11.sp, lineHeight = 14.sp, fontStyle = FontStyle.Italic,
        )
        is SocketPart.Compare -> {
          Box(Modifier.padding(vertical = 7.dp).fillMaxWidth().height(1.dp).background(Palette.Gold.copy(alpha = 0.35f)))
          Text(part.title, Modifier.spot("socketCompare"), color = Palette.Gold, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
        }
        is SocketPart.Loose -> {
          val (rune, place) = part.rune
          Spacer(Modifier.height(5.dp))
          val low = rune.requiredLevel > hero.level
          RuneRow(rune, if (low) "Lv ${rune.requiredLevel}" else if (set == null) "Equip" else "Swap", enabled = open && !low, from = place.label) { vm.swapRune(socket.id, place) }
          RuneDelta(hero, socket, rune, Modifier.padding(start = 6.dp))
        }
        is SocketPart.NoneLoose -> Text(part.text, Modifier.padding(top = 3.dp).spot("socketNone"), color = Palette.ParchmentDark, fontSize = 11.sp, lineHeight = 14.sp)
      }
    }
  }
}

private val ReachCyan = Color(0xFF7FB9C4)

/** Session 109: what a set jewel adds to the passives in its reach: the heading, then a line for each bonus. */
internal fun inReach(amplify: Int, extra: Stats): List<String> = listOf("In reach (+$amplify%):") + extra.lines().map { it.text }.ifEmpty { listOf("Nothing yet") }

/** Session 106: the parts of a Jewel Socket's panel, drawn by [SocketDetail] in the order [socketParts] gives them. */
internal sealed interface SocketPart {
  /** The rune in the socket, with its own stats and what it amplifies. */
  data class Jewel(val item: Item) : SocketPart
  data class Lore(val text: String) : SocketPart
  data class Compare(val title: String) : SocketPart
  /** A rune in the bag or the stash, with what it would change and its button. */
  data class Loose(val rune: LooseRune) : SocketPart
  data class NoneLoose(val text: String) : SocketPart
}

/** The set rune and its lore, then the comparison: every loose rune, or a line saying there is none. An empty socket with nothing to go in it keeps the lore, which says where runes come from. */
internal fun socketParts(hero: HeroState, shared: SharedStash, socket: JewelSocket): List<SocketPart> = buildList {
  val set = hero.runes[socket.id]
  val loose = RuneSwap.loose(hero, shared)
  if (set != null) add(SocketPart.Jewel(set))
  if (set != null || loose.isEmpty()) add(SocketPart.Lore(NO_RUNES_HINT))
  add(SocketPart.Compare("Compare Bag & Stash Jewels"))
  if (loose.isEmpty()) add(SocketPart.NoneLoose(NO_LOOSE_RUNES)) else loose.forEach { add(SocketPart.Loose(it)) }
}

/** One Crown-Rune: its jewel, its short name in its rarity's colour, item level and amplification, and a button. */
@Composable
private fun RuneRow(item: Item, action: String, enabled: Boolean, from: String? = null, onClick: () -> Unit) {
  Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    item.rune?.let { RuneIcon(it, Modifier.size(32.dp)) }
    Spacer(Modifier.width(5.dp))
    Column(Modifier.weight(1f)) {
      Text(
        item.name.removeSuffix(" Crown-Rune"), color = Color(item.rarity.color), fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.Black, maxLines = 1,
        softWrap = false, overflow = TextOverflow.Ellipsis,
      )
      Text(
        (from?.let { "$it · " } ?: "") + "iLvl ${item.itemLevel} · ${if (from == null) "amplifies " else "+"}${item.amplify}%", color = Palette.ParchmentDark, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1,
        softWrap = false, overflow = TextOverflow.Ellipsis,
      )
    }
    Spacer(Modifier.width(4.dp))
    WebPill(action, enabled = enabled, modifier = if (from == null) Modifier else Modifier.spot("equip${item.id}$from"), onClick = onClick)
  }
}

@Composable
private fun NodeDetail(hero: HeroState, node: PassiveNode) {
  val rank = hero.rank(node.id)
  Text(
    node.name, color = Color(node.branch.color), fontFamily = MedievalFont, fontWeight = FontWeight.Black, fontSize = 17.sp, lineHeight = 20.sp,
    maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
  )
  Text(
    (if (node.keystone != null) "Major Keystone · " else if (node.maxRank > 1) "Rank $rank/${node.maxRank} · " else "") + if (node.mastery) "Endgame Mastery" else node.branch.displayName,
    color = Palette.ParchmentDark, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
  )
  Spacer(Modifier.height(4.dp))
  val needs = node.requires?.takeIf { it !in hero.passives }
  if (needs != null) {
    GlyphText("🔒 Opens once you hold ${PassiveTree.node(needs)!!.name}.", color = Color(0xFFE8907A), fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(3.dp))
  }
  val lockedBy = PassiveTree.lockedBy(node.id, hero.passives)
  if (lockedBy != null) {
    GlyphText(
      "🔒 Locked by ${lockedBy.displayName}: you can hold only one of the two. Respec to choose again.",
      color = Color(0xFFE8907A), fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold,
    )
    Spacer(Modifier.height(3.dp))
  }
  node.keystone?.let { k ->
    Text(k.description, color = Palette.Gold, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(3.dp))
  }
  if (node.maxRank == 1) StatLines(node.bonus) else {
    if (rank > 0) StatLines(PassiveTree.bonusAt(node, rank))
    if (rank < node.maxRank) {
      Text(if (rank == 0) "At rank 1:" else "At rank ${rank + 1}:", color = Palette.ParchmentDark, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, softWrap = false)
      StatLines(PassiveTree.bonusAt(node, rank + 1), faded = rank > 0)
    }
  }
  val rival = node.keystone?.rival
  if (rival != null && lockedBy == null) {
    Spacer(Modifier.height(3.dp))
    Text(
      if (rank > 0) "Locks its rival, ${rival.displayName}." else "Taking it locks its rival, ${rival.displayName}.",
      color = Color(0xFFE8907A), fontSize = 11.sp, lineHeight = 14.sp,
    )
  }
}

/** Session 104: the same, several to a line, so that the runes to choose from are in sight below them. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatFlow(stats: Stats, faded: Boolean) = FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) { StatLines(stats, faded) }

@Composable
private fun StatLines(stats: Stats, faded: Boolean = false) {
  stats.lines().forEach {
    Text(
      it.text, color = (if (it.value >= 0) Palette.Good else Palette.Bad).copy(alpha = if (faded) 0.65f else 1f), fontSize = 13.sp, lineHeight = 16.sp,
      fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
    )
  }
}

@Composable
internal fun WebPill(text: String, enabled: Boolean = true, danger: Boolean = false, holds: String? = null, tall: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
  val shape = RoundedCornerShape(8.dp)
  Box(
    modifier.clip(shape).background(if (danger) Palette.Blood else if (enabled) Palette.Leather else Color(0xFF3A3024)).border(1.5.dp, Palette.Ink, shape)
      .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 9.dp, vertical = if (tall) 9.dp else 5.dp),
    contentAlignment = Alignment.Center,
  ) {
    // [holds]: a longer label this pill also carries at times, laid out unseen so its size never changes.
    if (holds != null) Text(holds, color = Color.Transparent, fontWeight = FontWeight.Black, fontSize = 12.sp, lineHeight = 14.sp, maxLines = 1, softWrap = false)
    Text(
      text, color = if (enabled) Palette.Parchment else Color(0xFF8A7A5A), fontWeight = FontWeight.Black, fontSize = 12.sp, lineHeight = 14.sp, maxLines = 1, softWrap = false,
    )
  }
}

/** A Crown-Rune's lore, under its stats in a Jewel Socket: where they come from (they are drop-only since Session 55). */
internal const val NO_RUNES_HINT = "Rare chase drop from Shattered Crown Rift Guardians, Krag, and Vespera."

/** What stands under the comparison's title while neither the bag nor the stash holds a Crown-Rune. */
internal const val NO_LOOSE_RUNES = "No unequipped Jewels in Bag or Stash"
