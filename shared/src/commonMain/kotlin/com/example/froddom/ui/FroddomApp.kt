package com.example.froddom.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.froddom.domain.HeroClass

@Composable
fun FroddomApp(vm: GameViewModel) {
  val state by vm.state.collectAsStateWithLifecycle()
  Box(Modifier.fillMaxSize().padSetDownByHand(vm)) {
    when (state.screen) {
      Screen.LOADING -> ForestBackdrop()
      Screen.TITLE -> TitleScreen(
        slots = state.slots,
        stashCount = state.stash.items.size,
        onPlay = vm::playSlot,
        onCreate = vm::openCreation,
        onDelete = vm::deleteSlot,
        onSavesImported = vm::reloadSaves,
      )
      Screen.CREATION -> HeroCreationScreen(
        slotNumber = state.activeSlot + 1,
        initialClass = HeroClass.PALADIN,
        onBack = vm::backToTitle,
        onCreate = vm::createHero,
      )
      Screen.GAME -> GameScreen(vm)
    }
    PadCursor(vm, menu = state.screen != Screen.GAME || state.resting)
  }
}

/** Session 109: a touch, a click or a mouse that really moves (a menu opening under a resting one is no move) brings the hints of touch and keyboard back. Never consumed. */
private fun Modifier.padSetDownByHand(vm: GameViewModel) = pointerInput(vm) {
  awaitPointerEventScope {
    var rest: Offset? = null
    while (true) {
      val e = awaitPointerEvent(PointerEventPass.Initial)
      if (!vm.padActive) { rest = null; continue }
      val at = e.changes.firstOrNull()?.position ?: continue
      val from = rest ?: at.also { rest = it }
      if (e.type == PointerEventType.Press || e.type == PointerEventType.Scroll || (at - from).getDistance() > 6.dp.toPx()) { vm.padSetDown(); rest = null }
    }
  }
}
