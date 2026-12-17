package com.example.froddom.ui

import androidx.compose.runtime.Composable

/** The browser has no back gesture inside the canvas: Esc reaches `GameViewModel.onBack` through the key handler. */
@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) = Unit
