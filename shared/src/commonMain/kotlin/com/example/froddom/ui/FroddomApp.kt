package com.example.froddom.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.froddom.domain.HeroClass

@Composable
fun FroddomApp(vm: GameViewModel) {
  val state by vm.state.collectAsStateWithLifecycle()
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
}
