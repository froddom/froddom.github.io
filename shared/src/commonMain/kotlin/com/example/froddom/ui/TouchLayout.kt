package com.example.froddom.ui

import com.example.froddom.domain.ControlOffsets
import kotlin.math.roundToInt

/** Session 116: a rectangle of the HUD's safe area, in dp from its top left corner. */
internal data class ControlBox(val x: Float, val y: Float, val width: Float, val height: Float) {
  val right: Float get() = x + width
  val bottom: Float get() = y + height
  val centerX: Float get() = x + width / 2f
  val centerY: Float get() = y + height / 2f
  fun overlaps(o: ControlBox): Boolean = x < o.right && o.x < right && y < o.bottom && o.y < bottom
  fun contains(px: Float, py: Float): Boolean = px in x..right && py in y..bottom
}

internal enum class TouchButton { ATTACK, SKILL_1, SKILL_2, DASH, FLASK, PORTAL }

/** A round button: how far its right and lower edges lie from those of its cluster, and how wide it is. */
internal data class ButtonPlace(val right: Float, val bottom: Float, val size: Float)

/**
 * Session 116: where the thumbstick and the action buttons stand in a HUD area of [width] x [height] dp, moved by the player's own [offsets] but never off the screen.
 * On its side a screen has the arc it always had. An upright phone has a cluster that keeps to its right half: two tiers of three (Ward and Dash over the skill and the strike, the Portal over the Flask), or,
 * where the system's own gestures leave too narrow an area for that, three tiers of two.
 */
internal class TouchLayout private constructor(val width: Float, val height: Float, offsets: ControlOffsets) {
  val upright: Boolean = upright(width, height)
  private val compact = upright && width / 2f < ARC.width
  private val shape: Cluster = if (!compact) ARC else if (width / 2f >= TWO_TIERS.width) TWO_TIERS else THREE_TIERS
  private val lift = if (compact) UPRIGHT_LIFT else 0f

  /** All the action buttons together. */
  val cluster: ControlBox = ControlBox(
    (width - shape.width + offsets.actionsX).within(width - shape.width), (height - lift - shape.height + offsets.actionsY).within(height - shape.height), shape.width, shape.height,
  )
  /** The ring the thumbstick shows while no thumb is on it. */
  val stick: ControlBox = ControlBox(
    (STICK_MARGIN + offsets.stickX).within(width - STICK_SIZE), (height - STICK_MARGIN - STICK_SIZE + offsets.stickY).within(height - STICK_SIZE), STICK_SIZE, STICK_SIZE,
  )
  /** Wherever in here a thumb lands, the stick is under it. It goes with the ring and always reaches down to the lower edge. */
  val stickArea: ControlBox = run {
    val wide = width * STICK_AREA_WIDTH
    val top = minOf(height * (1f - STICK_AREA_HEIGHT), (stick.y - STICK_MARGIN).coerceAtLeast(0f))
    ControlBox((stick.x - STICK_MARGIN).within(width - wide), top, wide, height - top)
  }

  /** What [offsets] really come to, the screen's edges held to. */
  val effective: ControlOffsets = ControlOffsets(
    (stick.x - STICK_MARGIN).roundToInt(), (stick.y - (height - STICK_MARGIN - STICK_SIZE)).roundToInt(),
    (cluster.x - (width - shape.width)).roundToInt(), (cluster.y - (height - lift - shape.height)).roundToInt(),
  )

  /** [b]'s place from the area's own lower right corner. */
  fun place(b: TouchButton): ButtonPlace = shape.places.getValue(b).let { it.copy(right = it.right + width - cluster.right, bottom = it.bottom + height - cluster.bottom) }

  fun box(b: TouchButton): ControlBox = place(b).let { ControlBox(width - it.right - it.size, height - it.bottom - it.size, it.size, it.size) }

  /** Where the "Talk" / "Pick up" pill of [w] x [h] dp goes: on the arc's shoulder while it has room there, else over the cluster, else under it. */
  fun interact(w: Float, h: Float): ControlBox {
    val beside = cluster.right - SHOULDER_RIGHT - w
    if (!compact && beside >= 0f) return ControlBox(beside, cluster.bottom - SHOULDER_BOTTOM - h, w, h)
    val over = cluster.y - PILL_GAP - h
    return ControlBox((cluster.right - w).within(width - w), if (over >= 0f) over else (cluster.bottom + PILL_GAP).within(height - h), w, h)
  }

  /** Move Controls' panel of [w] x [h] dp: in the middle, or at the top or the foot if something to drag is there. */
  fun panel(w: Float, h: Float): ControlBox {
    val x = ((width - w) / 2f).coerceAtLeast(0f)
    val tries = listOf((height - h) / 2f, 0f, height - h).map { ControlBox(x, it.coerceAtLeast(0f), w, h) }
    return tries.firstOrNull { !it.overlaps(stick) && !it.overlaps(cluster) } ?: tries.first()
  }

  private class Cluster(val places: Map<TouchButton, ButtonPlace>) {
    val width = places.values.maxOf { it.right + it.size }
    val height = places.values.maxOf { it.bottom + it.size }
  }

  companion object {
    const val STICK_SIZE = 112f
    private const val STICK_MARGIN = 28f
    private const val STICK_AREA_WIDTH = 0.42f
    private const val STICK_AREA_HEIGHT = 0.72f
    /** An upright phone's buttons stand this much higher, clear of the system's gesture bar. */
    const val UPRIGHT_LIFT = 20f
    private const val SHOULDER_RIGHT = 150f
    private const val SHOULDER_BOTTOM = 100f
    private const val PILL_GAP = 8f

    private val ARC = Cluster(mapOf(
      TouchButton.ATTACK to ButtonPlace(0f, 0f, 84f), TouchButton.SKILL_1 to ButtonPlace(96f, 4f, 62f), TouchButton.SKILL_2 to ButtonPlace(78f, 76f, 62f),
      TouchButton.DASH to ButtonPlace(12f, 98f, 58f), TouchButton.FLASK to ButtonPlace(172f, 4f, 54f), TouchButton.PORTAL to ButtonPlace(238f, 4f, 46f),
    ))
    private val TWO_TIERS = Cluster(mapOf(
      TouchButton.ATTACK to ButtonPlace(0f, 0f, 66f), TouchButton.SKILL_1 to ButtonPlace(71f, 0f, 50f), TouchButton.FLASK to ButtonPlace(126f, 0f, 46f),
      TouchButton.DASH to ButtonPlace(8f, 73f, 50f), TouchButton.SKILL_2 to ButtonPlace(71f, 59f, 50f), TouchButton.PORTAL to ButtonPlace(127f, 56f, 44f),
    ))
    private val THREE_TIERS = Cluster(mapOf(
      TouchButton.ATTACK to ButtonPlace(0f, 0f, 66f), TouchButton.SKILL_1 to ButtonPlace(72f, 0f, 50f), TouchButton.DASH to ButtonPlace(8f, 74f, 50f),
      TouchButton.SKILL_2 to ButtonPlace(72f, 59f, 50f), TouchButton.FLASK to ButtonPlace(74f, 118f, 46f), TouchButton.PORTAL to ButtonPlace(11f, 133f, 44f),
    ))

    fun upright(width: Float, height: Float): Boolean = height > width

    fun of(width: Float, height: Float, offsets: ControlOffsets = ControlOffsets.DEFAULT) = TouchLayout(width, height, offsets)

    /** Between 0 and [most], and 0 where there is no room at all. */
    private fun Float.within(most: Float): Float = coerceIn(0f, most.coerceAtLeast(0f))
  }
}
