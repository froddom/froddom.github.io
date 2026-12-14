package com.example.froddom.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily

/** Comic-medieval palette: ink outlines, parchment panels, forest greens, ember golds. */
object Palette {
  val Ink = Color(0xFF1A1208)
  val Parchment = Color(0xFFF3E3BC)
  val ParchmentDark = Color(0xFFE0C98F)
  val Leather = Color(0xFF5A3A1E)
  val LeatherDark = Color(0xFF3A2410)
  val Forest = Color(0xFF14200F)
  val Moss = Color(0xFF2E5426)
  val Gold = Color(0xFFFFC53D)
  val Ember = Color(0xFFF08A24)
  val Blood = Color(0xFFD6362B)
  val Mana = Color(0xFF3D7BFF)
  /** Session 6: the Teddy Guardian's Stuffing Rage bar. */
  val Rage = Color(0xFFE8752A)
  val Xp = Color(0xFFE8C547)
  val Good = Color(0xFF3BB54A)
  val Bad = Color(0xFFE0453A)
  val HudBg = Color(0xCC1A1208)
  val Void = Color(0xFFA070FF)
}

val MedievalFont: FontFamily = FontFamily.Serif

@Composable
fun FroddomTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = darkColorScheme(
      primary = Palette.Ember,
      onPrimary = Palette.Ink,
      secondary = Palette.Gold,
      background = Palette.Forest,
      surface = Palette.LeatherDark,
      onSurface = Palette.Parchment,
    ),
    content = content,
  )
}
