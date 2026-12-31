package com.example.froddom.ui

import com.example.froddom.engine.Vec2
import kotlin.math.abs

/*
 * Session 109: gamepads. This file is pure: what a pad's buttons and sticks mean. Android (`AndroidPad.kt`, fed by MainActivity) and the web (`WebPad.kt`, polled each frame) both hand
 * [GameViewModel.onPad] a [PadState]; how a pad walks through the menus is in `PadNav.kt`.
 */

/** A pad's buttons by their W3C "standard gamepad" [index], as a DualSense names them; [label] is what a badge writes on it (null: its shape is drawn, or it has none). */
enum class PadButton(val index: Int, val label: String? = null) {
  CROSS(0), CIRCLE(1), SQUARE(2), TRIANGLE(3), L1(4, "L1"), R1(5, "R1"), L2(6, "L2"), R2(7, "R2"), CREATE(8, "Create"), OPTIONS(9, "Options"), L3(10, "L3"), R3(11, "R3"),
  UP(12), DOWN(13), LEFT(14), RIGHT(15), TOUCHPAD(17, "Touchpad");

  val bit: Int get() = 1 shl index
}

/** What a button asks for. [PRIMARY] is the Cross's: use what stands beside the hero, else the basic attack. */
enum class PadAction { PRIMARY, ATTACK, SKILL_1, SKILL_2, DASH, FLASK, PORTAL, PAUSE, MINIMAP, PACK, CONFIRM, BACK, PREVIOUS_TAB, NEXT_TAB, FOLLOW_HINT, DISMISS_HINT, CLOSE_MAP, CYCLE_LOOT }

/** Session 111: how much of the map is shown, in the order the pad goes through it: the corner minimap, the big automap over the world, and neither (only the minimap's "Map" tab is left). */
enum class MapView {
  CORNER, FULL, HIDDEN;

  val next: MapView get() = entries[(ordinal + 1) % entries.size]
}

/** What the player last used, which is what the HUD's hints are written for. */
enum class InputMode { TOUCH, MOUSE, GAMEPAD }

/** One reading of a pad: the held buttons as [PadButton.bit]s, and both sticks past their deadzone, at most 1 long. */
data class PadState(val buttons: Int = 0, val left: Vec2 = Vec2.ZERO, val right: Vec2 = Vec2.ZERO) {
  fun held(b: PadButton): Boolean = buttons and b.bit != 0

  /** The way the hero is sent: the left stick, else the D-pad. */
  val move: Vec2 get() = if (left.length > 0f) left else Vec2(
    (if (held(PadButton.RIGHT)) 1f else 0f) - (if (held(PadButton.LEFT)) 1f else 0f), (if (held(PadButton.DOWN)) 1f else 0f) - (if (held(PadButton.UP)) 1f else 0f),
  ).normalized()

  /** The same as a step through a menu: a stick has to be pushed well over, and the stronger axis counts. */
  val step: PadStep? get() = move.let { m ->
    if (maxOf(abs(m.x), abs(m.y)) < Pad.MENU_PUSH) null
    else if (abs(m.x) > abs(m.y)) (if (m.x > 0f) PadStep.RIGHT else PadStep.LEFT) else if (m.y > 0f) PadStep.DOWN else PadStep.UP
  }

  val neutral: Boolean get() = this == NEUTRAL

  companion object { val NEUTRAL = PadState() }
}

enum class PadStep(val dx: Int, val dy: Int) { UP(0, -1), DOWN(0, 1), LEFT(-1, 0), RIGHT(1, 0) }

object Pad {
  /** How far a stick may rest off its centre before it counts. */
  const val DEADZONE = 0.18f
  /** How far a trigger is pulled before it is a press. */
  const val TRIGGER = 0.3f
  /** How far past the deadzone the stick goes before a menu moves. */
  const val MENU_PUSH = 0.5f
  /** Seconds a direction is held before it repeats in a menu, and from one repeat to the next. */
  const val REPEAT_AFTER = 0.36f
  const val REPEAT_EVERY = 0.11f
  /** A foe this near (tiles, past its own girth) makes the Cross an attack, whatever there is to use or pick up. */
  const val FOE_CLOSE = 3f
  /** Session 111: over several drops, Up and Down on the D-pad choose among them; held this long (seconds), they walk after all. */
  const val LOOT_HOLD = 0.25f

  /** A stick's raw axes: nothing inside the round [DEADZONE], then from 0 at its rim to 1 at the edge, so that a slight push is a slow step in any direction. */
  fun stick(x: Float, y: Float): Vec2 {
    val raw = Vec2(x, y)
    val length = raw.length
    if (!(length > DEADZONE)) return Vec2.ZERO // a NaN too
    return raw * (((length - DEADZONE) / (1f - DEADZONE)).coerceAtMost(1f) / length)
  }

  /** A reading from the raw axes. */
  fun state(buttons: Int, lx: Float, ly: Float, rx: Float, ry: Float) = PadState(buttons, stick(lx, ly), stick(rx, ry))

  /** What [b] does in the world, or in a [menu] (any dialog, the pause menu and the title screens). The D-pad and the sticks have no entry: they steer. */
  fun action(b: PadButton, menu: Boolean): PadAction? = if (menu) when (b) {
    PadButton.CROSS -> PadAction.CONFIRM
    PadButton.CIRCLE -> PadAction.BACK
    PadButton.L1 -> PadAction.PREVIOUS_TAB
    PadButton.R1 -> PadAction.NEXT_TAB
    PadButton.OPTIONS -> PadAction.PAUSE
    PadButton.TOUCHPAD, PadButton.L3 -> PadAction.PACK
    else -> null
  } else when (b) {
    PadButton.CROSS -> PadAction.PRIMARY
    PadButton.SQUARE -> PadAction.SKILL_1
    PadButton.TRIANGLE -> PadAction.SKILL_2
    PadButton.CIRCLE -> PadAction.DASH
    PadButton.L1 -> PadAction.FLASK
    // A hero has four skills: the basic attack, two of the class and the dash. R1 and R2 (skill slots 3 and 4) are the first and the last of them, for the shoulder finger.
    PadButton.R1 -> PadAction.ATTACK
    PadButton.R2 -> PadAction.DASH
    PadButton.L2 -> PadAction.PORTAL
    PadButton.OPTIONS -> PadAction.PAUSE
    // Session 111: two buttons, since an OS may keep Create / Share for its screenshots.
    PadButton.R3, PadButton.CREATE -> PadAction.MINIMAP
    PadButton.TOUCHPAD -> PadAction.PACK
    // Session 111: with fewer than two drops to choose from it opens Hero & Bag, since some browsers never see the touchpad's click.
    PadButton.L3 -> PadAction.CYCLE_LOOT
    else -> null
  }

  /** Session 110: what [b] does while a town hint's banner is up, or null where it does what it always does: the Cross takes the banner's main button (its quick [way], if it has one), the Circle "Got It". */
  fun answer(b: PadButton, way: Boolean): PadAction? = when (b) {
    PadButton.CROSS -> if (way) PadAction.FOLLOW_HINT else PadAction.DISMISS_HINT
    PadButton.CIRCLE -> PadAction.DISMISS_HINT
    else -> null
  }

  /** Session 111: what [b] does while the big automap lies over the world, or null where it does what it always does: the Circle closes it. */
  fun overMap(b: PadButton): PadAction? = if (b == PadButton.CIRCLE) PadAction.CLOSE_MAP else null

  /** The badges of an action's HUD button. */
  fun badges(a: PadAction): List<PadButton> = PadButton.entries.filter { action(it, menu = false) == a || a == PadAction.ATTACK && it == PadButton.CROSS }

  fun mode(pad: Boolean, mouse: Boolean): InputMode = if (pad) InputMode.GAMEPAD else if (mouse) InputMode.MOUSE else InputMode.TOUCH
}

/** Which of several things on screen a step leads to. */
object PadGrid {
  data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val cx: Float get() = (left + right) / 2f
    val cy: Float get() = (top + bottom) / 2f
  }

  /** The best of [others] [step]ward of [from], or null: near beats far, and straight ahead beats aside. */
  fun next(from: Box, step: PadStep, others: List<Box>): Int? {
    var best: Int? = null
    var least = Float.MAX_VALUE
    for ((i, o) in others.withIndex()) {
      val sideways = step.dx != 0
      val ahead = if (sideways) (o.cx - from.cx) * step.dx else (o.cy - from.cy) * step.dy
      if (ahead < 1f) continue
      val gap = when (step) {
        PadStep.RIGHT -> o.left - from.right
        PadStep.LEFT -> from.left - o.right
        PadStep.DOWN -> o.top - from.bottom
        PadStep.UP -> from.top - o.bottom
      }
      val aside = if (sideways) maxOf(o.top - from.bottom, from.top - o.bottom, 0f) else maxOf(o.left - from.right, from.left - o.right, 0f)
      // One that lies beside [from] on the other axis as well as along this one is that axis's step: Left from a button must not climb to the row over it.
      if (gap < -1f && aside > 0f) continue
      val off = if (sideways) abs(o.cy - from.cy) else abs(o.cx - from.cx)
      val cost = maxOf(gap, 0f) + ahead * 0.2f + aside * 2.5f + off * 0.25f
      if (cost < least) { least = cost; best = i }
    }
    return best
  }

  /** The one of [others] nearest to [from]: where the mark goes when what it was on has gone. */
  fun nearest(from: Box, others: List<Box>): Int? = others.indices.minByOrNull { i -> others[i].let { (it.cx - from.cx).let { d -> d * d } + (it.cy - from.cy).let { d -> d * d } } }
}
