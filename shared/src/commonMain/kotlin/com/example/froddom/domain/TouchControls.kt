package com.example.froddom.domain

/** Session 116: how far the player has dragged the thumbstick and the action buttons from where they stand by themselves, in whole dp to the right and down. */
data class ControlOffsets(val stickX: Int = 0, val stickY: Int = 0, val actionsX: Int = 0, val actionsY: Int = 0) {
  fun encode(): String = "$stickX/$stickY/$actionsX/$actionsY"

  companion object {
    val DEFAULT = ControlOffsets()
    /** Farther than any screen is wide: what lies beyond was never saved by the game. */
    private const val FARTHEST = 4000

    /** Anything unreadable is [DEFAULT]. */
    fun decode(text: String?): ControlOffsets {
      val n = text.orEmpty().split('/').map { it.toIntOrNull()?.takeIf { v -> v in -FARTHEST..FARTHEST } ?: return DEFAULT }
      return if (n.size == 4) ControlOffsets(n[0], n[1], n[2], n[3]) else DEFAULT
    }
  }
}

/** Session 116: the [ControlOffsets] of an upright screen and those of one on its side: neither ever touches the other. */
data class TouchControls(val portrait: ControlOffsets = ControlOffsets.DEFAULT, val landscape: ControlOffsets = ControlOffsets.DEFAULT) {
  fun of(upright: Boolean): ControlOffsets = if (upright) portrait else landscape
  fun with(upright: Boolean, o: ControlOffsets): TouchControls = if (upright) copy(portrait = o) else copy(landscape = o)
}
