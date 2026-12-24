package com.example.froddom.domain

/**
 * Session 72: the Passive Web's two-step Respec button, as a pure state. A first tap arms it and a second one spends the gold; a respec that can't
 * happen says why at once, on the pane itself (as a toast the reason lay hidden behind the drawer, and Confirm seemed dead).
 */
data class RespecPrompt(val armed: Boolean = false, val note: String? = null) {
  /** The prompt after a tap, and whether the respec goes ahead. [blocker] is why it can't right now, or null. */
  fun tapped(blocker: String?): Pair<RespecPrompt, Boolean> = when {
    blocker != null -> RespecPrompt(note = blocker) to false
    armed -> RespecPrompt() to true
    else -> RespecPrompt(armed = true) to false
  }

  companion object {
    /** How long it stays armed. */
    const val SECONDS = 6
  }
}
