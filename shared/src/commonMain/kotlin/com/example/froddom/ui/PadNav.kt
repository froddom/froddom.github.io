package com.example.froddom.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable as plainClickable
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.horizontalScroll as plainHorizontalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.verticalScroll as plainVerticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.TraversableNode
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.node.traverseAncestors
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.relocation.bringIntoView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.example.froddom.ui.theme.Palette
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/*
 * Session 109: the menus by gamepad. Everything in `ui/` that can be tapped or scrolled is made with THIS file's [clickable], [verticalScroll] and [horizontalScroll] (same names, so a
 * call reads as ever; never import Compose's own, Session109Test looks), which also tell [PadNav] where it is. The D-pad or the left stick moves a mark from one to the next, the Cross taps
 * it, the right stick scrolls. A canvas with things to tap on it names them with [padPoints].
 */

internal fun Modifier.clickable(enabled: Boolean = true, first: Boolean = false, onClick: () -> Unit): Modifier =
  then(PadTargetElement(enabled, first, onClick, null)).plainClickable(enabled = enabled, onClick = onClick)

internal fun Modifier.verticalScroll(state: ScrollState): Modifier = padScroll(state).plainVerticalScroll(state)
internal fun Modifier.horizontalScroll(state: ScrollState): Modifier = padScroll(state, sideways = true).plainHorizontalScroll(state)

/** For a lazy list, which has no modifier of its own to stand in for. */
internal fun Modifier.padScroll(state: ScrollableState, sideways: Boolean = false): Modifier = then(PadScrollElement(state, sideways))

/** A dialog over everything before it: a pad stays inside the newest. */
internal fun Modifier.padLayer(): Modifier = then(PadLayerElement)

/** A slider: left and right turn it a notch down or up. */
internal fun Modifier.padAdjust(onStep: (Int) -> Unit): Modifier = then(PadTargetElement(true, false, {}, onStep))

/** Something to tap on a canvas: its [id], middle and radius in the canvas' own pixels, and what a tap does. */
internal class PadPoint(val id: String, val at: Offset, val radius: Float, val onClick: () -> Unit)

/** The things on a canvas; [onReach] slides one that is out of sight into view. */
internal fun Modifier.padPoints(points: (Size) -> List<PadPoint>, onReach: (Size, PadPoint) -> Unit): Modifier = then(PadPointsElement(points, onReach))

private const val LAYER = "padLayer"
private const val SCROLL = "padScroll"

private object PadLayerElement : ModifierNodeElement<PadLayerNode>() {
  override fun create() = PadLayerNode()
  override fun update(node: PadLayerNode) = Unit
  override fun hashCode() = 1
  override fun equals(other: Any?) = other === this
  override fun InspectorInfo.inspectableProperties() = Unit
}

internal class PadLayerNode : Modifier.Node(), TraversableNode {
  override val traverseKey: Any get() = LAYER
  override fun onAttach() { PadNav.layers += this }
  override fun onDetach() { PadNav.layers -= this }
}

private data class PadScrollElement(val state: ScrollableState, val sideways: Boolean) : ModifierNodeElement<PadScrollNode>() {
  override fun create() = PadScrollNode(state, sideways)
  override fun update(node: PadScrollNode) { node.state = state; node.sideways = sideways }
  override fun InspectorInfo.inspectableProperties() = Unit
}

internal class PadScrollNode(var state: ScrollableState, var sideways: Boolean) : Modifier.Node(), TraversableNode {
  override val traverseKey: Any get() = SCROLL
  override fun onAttach() { PadNav.scrolls += this }
  override fun onDetach() { PadNav.scrolls -= this }
}

private data class PadTargetElement(val enabled: Boolean, val first: Boolean, val onClick: () -> Unit, val adjust: ((Int) -> Unit)?) : ModifierNodeElement<PadTargetNode>() {
  override fun create() = PadTargetNode(enabled, first, onClick, adjust)
  override fun update(node: PadTargetNode) { node.enabled = enabled; node.first = first; node.onClick = onClick; node.adjust = adjust }
  override fun InspectorInfo.inspectableProperties() = Unit
}

private data class PadPointsElement(val points: (Size) -> List<PadPoint>, val onReach: (Size, PadPoint) -> Unit) : ModifierNodeElement<PadPointsNode>() {
  override fun create() = PadPointsNode(points, onReach)
  override fun update(node: PadPointsNode) { node.points = points; node.onReach = onReach }
  override fun InspectorInfo.inspectableProperties() = Unit
}

internal sealed class PadNode : Modifier.Node() {
  override fun onAttach() { PadNav.nodes += this }
  override fun onDetach() { PadNav.nodes -= this }

  val layer: PadLayerNode? get() { var found: PadLayerNode? = null; traverseAncestors(LAYER) { found = it as PadLayerNode; false }; return found }
  val scrolls: List<PadScrollNode> get() = buildList { traverseAncestors(SCROLL) { add(it as PadScrollNode); true } }
}

internal class PadTargetNode(var enabled: Boolean, var first: Boolean, var onClick: () -> Unit, var adjust: ((Int) -> Unit)?) : PadNode()
internal class PadPointsNode(var points: (Size) -> List<PadPoint>, var onReach: (Size, PadPoint) -> Unit) : PadNode()

/** The mark a pad moves about the open menu. One for the app, like [Spots]. */
internal object PadNav {
  val layers = mutableListOf<PadLayerNode>()
  val scrolls = mutableListOf<PadScrollNode>()
  val nodes = mutableListOf<PadNode>()

  /** One thing the mark can stand on. [box] is where it would be if nothing cut it off; [seen] says whether enough of it shows. */
  private class Spot(val node: PadNode, val point: PadPoint?, val box: Rect, val seen: Boolean) {
    val key: Any get() = point?.let { node to it.id } ?: node
  }

  private var key: Any? = null
  private var last: Rect? = null
  private var layer: PadLayerNode? = null
  /** Asked again and again while the mark is moving: a press wakes the loop that draws it. */
  val wake = Channel<Unit>(Channel.CONFLATED)

  private fun Rect.box() = PadGrid.Box(left, top, right, bottom)

  private fun spots(): List<Spot> {
    val top = layers.lastOrNull { it.isAttached }
    if (top !== layer) { layer = top; key = null; last = null } // another dialog: its own first thing
    return nodes.filter { it.isAttached && it.layer === top }.flatMap { n ->
      val c = n.requireLayoutCoordinates()
      if (!c.isAttached) return@flatMap emptyList()
      val full = Rect(c.positionInRoot(), c.size.toSize())
      val shown = c.boundsInRoot()
      when (n) {
        is PadTargetNode -> if (!n.enabled || full.width < 1f || full.height < 1f) emptyList() else listOf(Spot(n, null, full, shown.width > full.width * 0.5f && shown.height > full.height * 0.5f))
        is PadPointsNode -> n.points(full.size).map { p ->
          val at = full.topLeft + p.at
          Spot(n, p, Rect(at, p.radius), shown.contains(at))
        }
      }
    }
  }

  /** What the mark stands on; if that has gone, what is nearest to where it was; to begin with the menu's main button, else what is topmost and leftmost. */
  private fun focus(all: List<Spot>): Spot? {
    all.firstOrNull { it.key == key }?.let { last = it.box; return it }
    val seen = all.filter { it.seen }
    val now = last?.let { l -> PadGrid.nearest(l.box(), seen.map { it.box.box() })?.let(seen::get) }
      ?: seen.firstOrNull { (it.node as? PadTargetNode)?.first == true } ?: seen.minByOrNull { it.box.center.y * 3f + it.box.center.x }
    key = now?.key
    last = now?.box
    return now
  }

  /** Where the mark is, in root pixels, or null where there is nothing to stand on. */
  fun mark(): Rect? = focus(spots())?.takeIf { it.seen }?.box

  fun step(way: PadStep) {
    val all = spots()
    val from = focus(all) ?: return
    val adjust = (from.node as? PadTargetNode)?.adjust
    if (adjust != null && way.dx != 0) { adjust(way.dx); return }
    val lists = from.node.scrolls
    // What has been scrolled away can only be reached from inside its own list (its place there is somewhere under the rest of the menu).
    val open = all.filter { s -> s !== from && (s.seen || s.node === from.node || lists.isNotEmpty() && s.node.scrolls.any { it in lists }) }
    val to = PadGrid.next(from.box.box(), way, open.map { it.box.box() })?.let(open::get)
    // A long list builds its rows only as they come into sight, and text has nothing to stand on: with nothing more of the list ahead, it scrolls before the mark leaves it.
    val list = lists.firstOrNull { it.sideways == (way.dx != 0) }
    if (list != null && (to == null || list !in to.node.scrolls) && list.canGo(way.dx + way.dy)) { scroll(list, (way.dx + way.dy) * list.requireLayoutCoordinates().size.height * 0.4f); return }
    if (to == null) return
    key = to.key
    last = to.box
    if (to.point != null) { if (!to.seen) (to.node as PadPointsNode).let { it.onReach(it.requireLayoutCoordinates().size.toSize(), to.point) } }
    else to.node.coroutineScope.launch { to.node.bringIntoView() }
  }

  private fun PadScrollNode.canGo(by: Int) = if (by > 0) state.canScrollForward else state.canScrollBackward
  private fun scroll(list: PadScrollNode, by: Float) { list.state.dispatchRawDelta(by) }

  fun click() {
    val on = focus(spots())?.takeIf { it.seen } ?: return
    if (on.point != null) on.point.onClick() else (on.node as? PadTargetNode)?.onClick?.invoke()
  }

  /** The right stick: the list the mark is in, else the largest one that can move. */
  fun scroll(by: Float) {
    if (by == 0f) return
    val here = focus(spots())?.node?.scrolls.orEmpty().filter { !it.sideways }
    val way = if (by > 0f) 1 else -1
    val list = here.firstOrNull { it.canGo(way) } ?: scrolls.filter { s ->
      var on: PadLayerNode? = null
      s.isAttached && !s.sideways && s.canGo(way) && run { s.traverseAncestors(LAYER) { on = it as PadLayerNode; false }; on === layer }
    }.maxByOrNull { s -> s.requireLayoutCoordinates().boundsInRoot().let { it.width * it.height } }
    list?.let { scroll(it, by) }
  }
}

/** The mark itself, over everything, while a pad is in use and a menu is up. It also keeps a held direction going. */
@Composable
internal fun PadCursor(vm: GameViewModel, menu: Boolean) {
  if (!vm.padActive || !menu) return
  var at by remember { mutableStateOf<Rect?>(null) }
  val density = LocalDensity.current.density
  LaunchedEffect(Unit) {
    var before = 0L
    var lively = 0f // seconds of drawing on after a press: a list may still be sliding
    while (true) {
      val now = withFrameNanos { it }
      val dt = if (before == 0L) 0f else ((now - before) / 1e9f).coerceAtMost(0.05f)
      before = now
      if (PadNav.wake.tryReceive().isSuccess) lively = 0.6f
      val busy = vm.padMenuFrame(dt, density)
      at = PadNav.mark()
      vm.padMark = at
      lively -= dt
      if (!busy && lively <= 0f) { before = 0L; if (withTimeoutOrNull(RESTING) { PadNav.wake.receive() } != null) lively = 0.6f }
    }
  }
  val r = at ?: return
  Canvas(Modifier.fillMaxSize()) {
    val o = 3.dp.toPx()
    val corner = CornerRadius(minOf(12.dp.toPx(), r.minDimension / 2f + o))
    val size = Size(r.width + 2 * o, r.height + 2 * o)
    drawRoundRect(Palette.Ink, r.topLeft - Offset(o, o), size, corner, style = Stroke(5.dp.toPx()))
    drawRoundRect(PadMark, r.topLeft - Offset(o, o), size, corner, style = Stroke(2.5.dp.toPx()))
  }
}

/** Milliseconds between two looks at a menu nobody touches: something may have moved by itself. */
private const val RESTING = 250L
private val PadMark = Color(0xFF7FE6FF)
