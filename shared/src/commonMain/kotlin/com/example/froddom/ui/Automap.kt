package com.example.froddom.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.froddom.domain.Waystone
import com.example.froddom.engine.Area
import com.example.froddom.engine.EventStage
import com.example.froddom.engine.Fog
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Npc
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.ObstacleKind
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Session 29: the Diablo II-style automap: a small shrouded map under the top-right buttons, and (tapped, or M / Tab) the same map
 * large on see-through parchment while the game plays on. Both share one picture per area, a pixel a tile, to which only the
 * freshly uncovered cells are ever added.
 */

/** The current area's picture: painted cell by cell as the fog lifts, dimmer along the edge of what has been seen. */
internal class AutomapPicture {
  private var fog: Fog? = null
  var image: ImageBitmap? = null
    private set
  private var canvas: androidx.compose.ui.graphics.Canvas? = null
  /**
   * Session 114: [image] as it is drawn: a finished copy. A browser hands a picture that may still change to the graphics card anew every frame, and this one did, all 65 KB of it, as long as the minimap was open.
   * [lying] is the same on the minimap's own dark ground, so that [Thrift] can draw it see-through without a layer.
   */
  var shown: ImageBitmap? = null
    private set
  var lying: ImageBitmap? = null
    private set
  private val pace = Pace(COPY_EVERY)

  /** Brings the copies up to date at [time] (the engine's seconds), a few times a second at most while the fog lifts. */
  fun copy(time: Float, onGround: Boolean) {
    val img = image ?: return
    if (pace.due(time)) { shown = null; lying = null }
    if (shown == null) shown = finished(img, null)
    if (onGround && lying == null) lying = finished(img, Shroud.copy(alpha = 1f))
  }

  private fun finished(img: ImageBitmap, ground: Color?): ImageBitmap = ImageBitmap(img.width, img.height).also {
    val c = androidx.compose.ui.graphics.Canvas(it)
    if (ground != null) c.drawRect(0f, 0f, img.width.toFloat(), img.height.toFloat(), Paint().apply { color = ground })
    c.drawImage(img, Offset.Zero, Paint())
    it.settle()
  }

  /** Lazy on purpose: the view model owns this picture, and the Kotlin/JS web build makes it before Skia has loaded. */
  private val paint by lazy { Paint().apply { blendMode = BlendMode.Src; isAntiAlias = false } }
  private var thorns: Set<Int> = emptySet()

  fun refresh(world: World, f: Fog) {
    if (fog !== f) {
      fog = f
      pace.now()
      val w = (f.area.right - f.area.left).toInt()
      image = ImageBitmap(w, (f.area.bottom - f.area.top).toInt()).also { canvas = androidx.compose.ui.graphics.Canvas(it) }
      thorns = if (f.area != world.overworld) emptySet() else
        world.obstacles.filter { it.kind == ObstacleKind.THORNS && it.pos.x < World.BRIAR_WIDTH }.map { it.pos.y.toInt() * TILE_ROW + it.pos.x.toInt() }.toSet()
      f.fresh.clear()
      for (i in f.cells.indices) if (f.cells[i]) paintCell(world, f, i % f.cols, i / f.cols)
      return
    }
    if (f.fresh.isEmpty()) return
    pace.changed()
    // A fresh cell may take its neighbours off the fog's edge.
    val redo = HashSet<Int>(f.fresh.size * 2)
    for (i in f.fresh) for (dx in -1..1) for (dy in -1..1) {
      val x = i % f.cols + dx
      val y = i / f.cols + dy
      if (f.clear(x, y)) redo += y * f.cols + x
    }
    f.fresh.clear()
    for (i in redo) paintCell(world, f, i % f.cols, i / f.cols)
  }

  private fun paintCell(world: World, f: Fog, col: Int, row: Int) {
    val c = canvas ?: return
    val dim = if (f.edge(col, row)) 0.5f else 1f
    val cell = Fog.CELL.toInt()
    for (dx in 0 until cell) for (dy in 0 until cell) {
      val x = col * cell + dx
      val y = row * cell + dy
      val color = tile(world, f.area.left.toInt() + x, f.area.top.toInt() + y)
      paint.color = color.copy(alpha = color.alpha * dim)
      c.drawRect(x.toFloat(), y.toFloat(), x + 1f, y + 1f, paint)
    }
  }

  private fun tile(w: World, ix: Int, iy: Int): Color {
    if (ix < World.BRIAR_WIDTH.toInt()) {
      val p = Vec2(ix + 0.5f, iy + 0.5f)
      return when {
        w.inHubInterior(p) -> if (p.dist(w.campfire) < w.plazaRadius) Cobbles else Yard
        w.inHubYard(p) -> Wall
        iy * TILE_ROW + ix in thorns -> Thorn
        w.roadAt(ix, iy) > 0 -> Road
        w.inThicket(ix, iy) -> Thicket
        w.inGlade(ix, iy) -> Glade
        else -> Woods
      }
    }
    if (w.isCryptFloor(ix, iy)) return if (w.roadAt(ix, iy) == 2) Road else Floor
    val rim = w.isCryptFloor(ix - 1, iy) || w.isCryptFloor(ix + 1, iy) || w.isCryptFloor(ix, iy - 1) || w.isCryptFloor(ix, iy + 1)
    return if (rim) Wall else Rock
  }

  private companion object {
    const val TILE_ROW = 1000
    const val COPY_EVERY = 0.2f
    val Woods = Color(0xFF566B38)
    val Thicket = Color(0xFF2F4224)
    val Glade = Color(0xFF82974F)
    val Road = Color(0xFFF0D59C)
    val Floor = Color(0xFFAE9A76)
    val Wall = Color(0xFF3A2A1A)
    val Rock = Color(0x662A2018)
    val Thorn = Color(0xFF6A3A6A)
    val Yard = Color(0xFFB08A58)
    val Cobbles = Color(0xFFC4BAA4)
  }
}

/** Session 114: work that is put off until [every] seconds after it was last done, unless it is wanted [now]. */
internal class Pace(private val every: Float) {
  private var stale = true
  private var at = Float.NEGATIVE_INFINITY
  fun changed() { stale = true }
  fun now() { stale = true; at = Float.NEGATIVE_INFINITY }
  /** Is it time to do it? Then it counts as done. A clock that was set back (another hero's) doesn't hold it up. */
  fun due(time: Float): Boolean {
    if (!stale || time - at < every && time >= at) return false
    stale = false
    at = time
    return true
  }
}

private val Shroud = Color(0xE6140F0C)
private val StoneBlue = Color(0xFF5FE0FF)
private val GateRed = Color(0xFFE8402E)
private val RelicAmber = Color(0xFFFFB347)
private val EventViolet = Color(0xFFCB84FF)

/** Draws the picture and its landmarks into [box], [scale] px a tile, with world point [center] in the middle. */
private fun DrawScope.drawAutomap(g: GameEngine, pic: AutomapPicture, box: Rect, center: Vec2, scale: Float, icon: Float, onGround: Boolean = false) {
  val fog = g.fog()
  pic.refresh(g.world, fog)
  pic.copy(g.time, onGround)
  val img = (if (onGround) pic.lying else pic.shown) ?: return
  fun at(p: Vec2) = box.center + Offset((p.x - center.x) * scale, (p.y - center.y) * scale)
  clipRect(box.left, box.top, box.right, box.bottom) {
    val tl = at(Vec2(fog.area.left, fog.area.top))
    val corner = IntOffset(tl.x.roundToInt(), tl.y.roundToInt())
    val spread = IntSize((img.width * scale).roundToInt(), (img.height * scale).roundToInt())
    if (onGround) { // the dark ground past the picture's edges, never under it
      val l = corner.x.toFloat().coerceIn(box.left, box.right); val r = (corner.x + spread.width).toFloat().coerceIn(l, box.right)
      val t = corner.y.toFloat().coerceIn(box.top, box.bottom); val b = (corner.y + spread.height).toFloat().coerceIn(t, box.bottom)
      for (edge in listOf(Rect(box.left, box.top, l, box.bottom), Rect(r, box.top, box.right, box.bottom), Rect(l, box.top, r, t), Rect(l, b, r, box.bottom)))
        if (edge.width > 0f && edge.height > 0f) drawRect(Shroud.copy(alpha = MINIMAP_ALPHA), edge.topLeft, edge.size)
    }
    drawImage(img, dstOffset = corner, dstSize = spread, alpha = if (onGround) MINIMAP_ALPHA else 1f, filterQuality = FilterQuality.Low)
    for (n in g.world.npcs) {
      if (g.world.areaAt(n.pos) != fog.area || !fog.seenAt(n.pos)) continue
      val p = at(n.pos)
      if (box.inflate(icon).contains(p)) drawLandmark(g, n, p, icon)
    }
    // Session 99: a Vision's Waystone Pads, each pair in its own light.
    for (w in g.world.visionPads) if (g.world.areaAt(w.at) == fog.area && fog.seenAt(w.at)) at(w.at).let { p ->
      if (box.inflate(icon).contains(p)) {
        drawCircle(Palette.Ink, icon * 1.5f, p)
        drawCircle(padColor(w.link), icon * 1.1f, p, style = Stroke(icon * 0.5f))
        drawCircle(Color.White, icon * 0.24f, p)
      }
    }
    // Session 89: Gorrath, wherever his round has taken him, for as long as he has the Relic Key.
    relicKeyAt(g)?.let { drawKeyMark(at(it), icon * 1.2f) }
    if (!g.heroDead) drawHeroArrow(at(g.pos), icon * 1.25f, g.facing)
  }
}

private fun DrawScope.drawLandmark(g: GameEngine, n: Npc, p: Offset, r: Float) {
  when (n.kind) {
    NpcKind.WAYSTONE -> drawStoneMark(p, r, if (Waystone.attuned(g.hero, n.waystone!!)) StoneBlue else Color(0xFF8FA0A6))
    NpcKind.SHRINE -> drawShrineMark(p, r, if (n.id in g.usedShrines) Color(0xFF8A857C) else Color(n.shrine!!.color))
    NpcKind.CELLAR_DOOR -> drawDoorMark(p, r, Color(0xFF8A5AC0))
    NpcKind.LAIR_PORTAL -> drawDoorMark(p, r * 1.3f, GateRed)
    NpcKind.BLIGHT_TOTEM, NpcKind.GILDED_CHEST -> if (g.eventOf(n)?.stage != EventStage.LOOTED) drawEventMark(p, r)
    NpcKind.CRYPT_ENTRANCE, NpcKind.CRYPT_EXIT, NpcKind.FOUNDRY_GATE, NpcKind.FOUNDRY_EXIT, NpcKind.HIGHROAD_GATE, NpcKind.HIGHROAD_EXIT, NpcKind.CAUSEWAY_EXIT,
    NpcKind.ABBEY_POSTERN, NpcKind.CELLAR_EXIT, NpcKind.LAIR_EXIT, NpcKind.RIFT_EXIT, NpcKind.VISION_EXIT, NpcKind.MYCELIUM_EXIT, NpcKind.THRONE_GATE, NpcKind.THRONE_EXIT, NpcKind.VAULTS_GATE, NpcKind.VAULTS_EXIT, NpcKind.TOWN_PORTAL, NpcKind.SUNSTONE_LIFT, NpcKind.RETURN_LIFT, NpcKind.BELFRY_GATE, NpcKind.BELFRY_EXIT, NpcKind.SUMMIT_GATE, NpcKind.SUMMIT_EXIT, NpcKind.HALLS_EXIT, NpcKind.LOWER_GATE, NpcKind.MEWS_GATE, NpcKind.MEWS_EXIT,
    NpcKind.BOSS_PORTAL, NpcKind.STARLIGHT_LIFT, NpcKind.STARLIGHT_RETURN, NpcKind.STAR_ROAD, NpcKind.STAR_ROAD_RETURN, NpcKind.STAR_GATE, NpcKind.STAR_GATE_RETURN,
    -> drawDoorMark(p, r * 0.9f, Color(0xFFF3E3BC))
    NpcKind.SUMMIT_PORTAL, NpcKind.OBSERVATORY_PORTAL -> if (g.throneOpen(n.kind)) drawDoorMark(p, r * 0.9f, Color(0xFFF3E3BC))
    NpcKind.FIELD_PORTAL, NpcKind.RETURN_PORTAL -> drawDoorMark(p, r, Color(0xFF6FB8FF))
    NpcKind.SLUICE_VALVE -> drawDot(p, r * 0.7f, if (g.hero.act2.valveTurned(n.id)) Color(0xFF8FE8E0) else Color(0xFFFFC25E))
    NpcKind.RUNE_BRAKE -> drawDot(p, r * 0.7f, if (g.hero.act2.brakeSet(n.id)) Color(0xFF9A8F78) else Color(0xFFFF9A3A)) // Session 79
    NpcKind.SUN_STANDARD -> drawDot(p, r * 1.1f, if (g.hero.act3.coloursStruck) Color(0xFF9A8F78) else Color(0xFFFFC53D))
    NpcKind.SUNSTONE_BEACON -> drawDot(p, r * 0.8f, if (g.hero.act3.beaconLit(n.id)) Color(0xFFFFC53D) else Color(0xFF9A8F78))
    NpcKind.CHIME_BELL -> drawDot(p, r * 0.8f, if (g.hero.act3.bellStilled(n.id)) Color(0xFF9A8F78) else Color(0xFFC79BFF))
    NpcKind.CAMPFIRE -> drawDot(p, r * 0.6f, Color(0xFFFF9A3A))
    else -> Unit
  }
}

private fun DrawScope.drawDot(p: Offset, r: Float, color: Color) {
  drawCircle(Palette.Ink, r * 1.35f, p)
  drawCircle(color, r, p)
}

private fun DrawScope.drawInked(path: Path, r: Float, color: Color) {
  drawPath(path, Palette.Ink, style = Stroke(r * 0.55f))
  drawPath(path, color)
}

/** A waystone: an upright diamond. */
private fun DrawScope.drawStoneMark(p: Offset, r: Float, color: Color) =
  drawInked(Path().apply { moveTo(p.x, p.y - r * 1.3f); lineTo(p.x + r * 0.85f, p.y); lineTo(p.x, p.y + r * 1.3f); lineTo(p.x - r * 0.85f, p.y); close() }, r, color)

/** A shrine: a cross of light. */
private fun DrawScope.drawShrineMark(p: Offset, r: Float, color: Color) {
  for ((w, c) in listOf(r * 1.1f to Palette.Ink, r * 0.6f to color)) {
    val k = if (c == color) r else r * 1.25f
    drawLine(c, p - Offset(0f, k), p + Offset(0f, k), w)
    drawLine(c, p - Offset(k, 0f), p + Offset(k, 0f), w)
  }
}

/** A way through: an arched door. */
private fun DrawScope.drawDoorMark(p: Offset, r: Float, color: Color) =
  drawInked(
    Path().apply {
      moveTo(p.x - r * 0.75f, p.y + r); lineTo(p.x - r * 0.75f, p.y - r * 0.2f)
      quadraticTo(p.x - r * 0.7f, p.y - r, p.x, p.y - r * 1.1f)
      quadraticTo(p.x + r * 0.7f, p.y - r, p.x + r * 0.75f, p.y - r * 0.2f); lineTo(p.x + r * 0.75f, p.y + r); close()
    },
    r, color,
  )

/** Session 89: where Gorrath and his Relic Key are, for the maps of the Vaults, or null. */
private fun relicKeyAt(g: GameEngine): Vec2? = if (g.zone == Zone.PETRIFIED_VAULTS && !g.hero.act2.relicKey && g.rootWarden.alive) g.rootWarden.pos else null

/** Session 89: a key: its bow, its shaft and two teeth. */
private fun DrawScope.drawKeyMark(p: Offset, r: Float) {
  for ((w, color) in listOf(r * 0.95f to Palette.Ink, r * 0.45f to RelicAmber)) {
    drawCircle(color, r * 0.55f, p - Offset(0f, r * 0.7f), style = Stroke(w))
    drawLine(color, p - Offset(0f, r * 0.1f), p + Offset(0f, r * 1.4f), w)
    for (y in listOf(0.75f, 1.3f)) drawLine(color, p + Offset(0f, r * y), p + Offset(r * 0.7f, r * y), w)
  }
}

/** A mini-event: a four-pointed star. */
private fun DrawScope.drawEventMark(p: Offset, r: Float) =
  drawInked(
    Path().apply {
      for (i in 0 until 8) {
        val a = i * PI.toFloat() / 4f - PI.toFloat() / 2f
        val d = if (i % 2 == 0) r * 1.35f else r * 0.5f
        val q = p + Offset(cos(a) * d, sin(a) * d)
        if (i == 0) moveTo(q.x, q.y) else lineTo(q.x, q.y)
      }
      close()
    },
    r, EventViolet,
  )

private fun DrawScope.drawHeroArrow(p: Offset, r: Float, facing: Float) = rotate(facing * 180f / PI.toFloat(), p) {
  drawInked(Path().apply { moveTo(p.x + r * 1.1f, p.y); lineTo(p.x - r * 0.8f, p.y - r * 0.8f); lineTo(p.x - r * 0.35f, p.y); lineTo(p.x - r * 0.8f, p.y + r * 0.8f); close() }, r, Palette.Gold)
}

/**
 * The minimap: a window on the automap around the hero. Tap it for the big one. Session 36: the world shows through it, and the
 * button in its corner folds it away to a "Map" tab (and back); [modifier] places whichever is there.
 */
@Composable
internal fun Minimap(vm: GameViewModel, width: Dp, height: Dp, light: Boolean, modifier: Modifier) {
  val g = vm.engine ?: return
  val pic = vm.automap
  if (!vm.settings.minimap) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
      if (vm.padActive && !vm.automapOpen) PadBadge(PadButton.R3, 15.dp)
      MinimapToggle("Map", "Show the minimap", vm::toggleMinimap, Modifier)
    }
    return
  }
  val slow = remember(g) { derivedStateOf { vm.frameTick; floor(g.time * FramePacing.AMBIENT_FPS) } }
  Box(modifier) {
    Box(
      // Session 114: see-through as a whole takes a render target of its own every frame; a phone's browser draws the picture, which has the ground in it, see-through instead. (CompositingStrategy.ModulateAlpha does nothing in a browser.)
      Modifier.size(width, height).graphicsLayer { if (!light) alpha = MINIMAP_ALPHA }.clip(RoundedCornerShape(10.dp))
        .then(if (light) Modifier else Modifier.background(Shroud.copy(alpha = 1f))).border(2.dp, (if (vm.automapOpen) Palette.Gold else Palette.Ink).let { if (light) it.copy(alpha = MINIMAP_ALPHA) else it }, RoundedCornerShape(10.dp))
        .focusProperties { canFocus = false }.clickable(onClick = vm::toggleAutomap),
    ) {
      Canvas(Modifier.fillMaxSize()) {
        if (light) slow.value else vm.frameTick
        val scale = size.width / MINIMAP_TILES
        val c = g.fog().area.clampView(g.pos, size.width / scale / 2f, size.height / scale / 2f)
        drawAutomap(g, pic, Rect(Offset.Zero, size), c, scale, 3.6.dp.toPx(), onGround = light)
      }
    }
    MinimapToggle("−", "Hide the minimap", vm::toggleMinimap, Modifier.align(Alignment.TopEnd))
    // Session 111: the pad's button for the map; the big one, while it is up, wears it in its heading.
    if (vm.padActive && !vm.automapOpen) Box(Modifier.align(Alignment.BottomStart).padding(4.dp)) { PadBadge(PadButton.R3, 15.dp) }
  }
}

/** Session 36: the minimap's opacity: portals, loot and foes behind it stay visible. */
internal const val MINIMAP_ALPHA = 0.68f

@Composable
private fun MinimapToggle(label: String, what: String, onClick: () -> Unit, modifier: Modifier) {
  // The touch area is a little larger than the button drawn in it.
  Box(
    modifier.semantics { contentDescription = what }.focusProperties { canFocus = false }.clickable(onClick = onClick).padding(start = 8.dp, bottom = 8.dp),
  ) {
    Text(
      label, color = Palette.Parchment, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false,
      modifier = Modifier.clip(RoundedCornerShape(7.dp)).background(Palette.Leather).border(1.5.dp, Palette.Ink, RoundedCornerShape(7.dp))
        .padding(horizontal = 7.dp, vertical = 2.dp),
    )
  }
}

/** Session 32: the automap's heading: "Quest II · Sunken Abbey Crypts" (the square shares its sheet with Quest I's Hollow). */
internal fun automapTitle(zone: Zone): String =
  GameEngine.actOf(zone)?.let { "${it.numeral} · ${zone.displayName}" } ?: if (zone == Zone.OAKHAVEN_WATCH) "Oakhaven Watch & Briar Hollow" else zone.displayName

/** How many tiles the minimap shows across. */
private const val MINIMAP_TILES = 46f

/** The big automap on see-through parchment. It takes no touches: the thumbstick, the skills and clicks on the world all work beneath it. */
@Composable
internal fun AutomapOverlay(vm: GameViewModel) {
  val g = vm.engine ?: return
  val pic = vm.automap
  BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.union(WindowInsets.systemGestures)), contentAlignment = Alignment.TopCenter) {
    val compact = maxHeight < 380.dp
    val bar = if (vm.desktopControls) 84.dp else 10.dp
    // Session 111: an upright phone's three top lines and the minimap reach this far down; its heading lay beneath them.
    val narrow = maxWidth < NARROW_MODAL
    val top = if (narrow) 188.dp else 34.dp
    Column(
      // Below the zone tracker, between the thumbstick's rest and the skills.
      Modifier.padding(top = top, bottom = bar).fillMaxWidth(if (narrow) 0.94f else 0.62f).height(maxHeight - top - bar).clip(RoundedCornerShape(14.dp))
        .background(Palette.Parchment.copy(alpha = 0.6f)).border(2.dp, Palette.Ink.copy(alpha = 0.75f), RoundedCornerShape(14.dp)).padding(6.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      val zone = vm.hud.zone
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          automapTitle(zone), color = Palette.Ink, fontFamily = MedievalFont, modifier = Modifier.weight(1f, fill = false),
          fontWeight = FontWeight.Black, fontSize = 14.sp, lineHeight = 17.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        )
        if (vm.padActive) PadBadge(PadButton.R3, 15.dp)
      }
      Box(Modifier.weight(1f).fillMaxWidth().padding(top = 3.dp)) {
      Canvas(Modifier.fillMaxSize()) {
        @Suppress("UNUSED_VARIABLE") val tick = vm.frameTick
        val fog = g.fog()
        val seen = (fog.bounds ?: fog.area).let { b -> relicKeyAt(g)?.let { k -> Area(minOf(b.left, k.x), minOf(b.top, k.y), maxOf(b.right, k.x), maxOf(b.bottom, k.y)) } ?: b }
        drawRoundRect(Color(0x3A6B4A24), cornerRadius = CornerRadius(8.dp.toPx()))
        // Zoomed to what has been explored, never closer than a minimap's view and a half.
        val w = (seen.right - seen.left + 8f).coerceAtLeast(MINIMAP_TILES * 1.5f)
        val h = (seen.bottom - seen.top + 8f).coerceAtLeast(MINIMAP_TILES * 0.6f)
        val scale = minOf(size.width / w, size.height / h)
        drawAutomap(g, pic, Rect(Offset.Zero, size), Vec2((seen.left + seen.right) / 2f, (seen.top + seen.bottom) / 2f), scale, 5.dp.toPx())
      }
      // Down the left side, clear of the hero panel, the skills and the interact button.
      Column(Modifier.align(Alignment.CenterStart).padding(start = 6.dp, top = if (compact) 36.dp else 0.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        LegendMark("Waystone") { p, r -> drawStoneMark(p, r, StoneBlue) }
        LegendMark("Shrine") { p, r -> drawShrineMark(p, r, Color(0xFF6BFF7A)) }
        LegendMark("Cellar") { p, r -> drawDoorMark(p, r, Color(0xFF8A5AC0)) }
        LegendMark("Event") { p, r -> drawEventMark(p, r) }
        LegendMark("Boss") { p, r -> drawDoorMark(p, r, GateRed) }
        if (relicKeyAt(g) != null) LegendMark("Gorrath") { p, r -> drawKeyMark(p - Offset(0f, r * 0.3f), r) }
      }
      }
    }
  }
}

@Composable
private fun LegendMark(label: String, mark: DrawScope.(Offset, Float) -> Unit) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Canvas(Modifier.size(13.dp)) { mark(Offset(floor(size.width / 2f), size.height / 2f), 4.dp.toPx()) }
    Text(
      label, color = Palette.Ink, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false,
      modifier = Modifier.padding(start = 3.dp),
    )
  }
}
