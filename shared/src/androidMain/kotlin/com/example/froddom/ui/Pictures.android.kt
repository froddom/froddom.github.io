package com.example.froddom.ui

import androidx.compose.ui.graphics.ImageBitmap

/** Uploads it ahead of its first drawing; Android already keeps a bitmap's copy for as long as nothing paints on it. */
internal actual fun ImageBitmap.settle() = prepareToDraw()
