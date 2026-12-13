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
    Screen.TITLE -> TitleScreen(state.savedHero, onContinue = vm::continueGame, onNewHero = vm::openCreation)
    Screen.CREATION -> HeroCreationScreen(
      initialClass = state.savedHero?.heroClass ?: HeroClass.PALADIN,
      onBack = vm::backToTitle,
      onCreate = vm::createHero,
    )
    Screen.GAME -> GameScreen(vm)
  }
}
