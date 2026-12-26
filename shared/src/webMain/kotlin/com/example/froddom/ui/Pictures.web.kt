package com.example.froddom.ui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap

/** Skia copies a bitmap that might still change every time it is drawn, and uploads the copy. */
internal actual fun ImageBitmap.settle() {
  asSkiaBitmap().setImmutable()
}
