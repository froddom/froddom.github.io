package com.example.froddom.ui

import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned

/** Session 104: where some buttons are just now, in pixels, for the browser checks (`froddom.state().spots`), so that a row that moves doesn't break them. What is scrolled out of sight is empty. */
object Spots {
  val now: MutableMap<String, Rect> = mutableMapOf()
}

internal fun Modifier.spot(name: String): Modifier = composed {
  DisposableEffect(name) { onDispose { Spots.now.remove(name) } }
  onGloballyPositioned { Spots.now[name] = it.boundsInRoot() }
}
