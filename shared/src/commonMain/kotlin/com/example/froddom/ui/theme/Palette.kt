package com.example.froddom.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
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

/**
 * Session 24: the faces Froddom's text is set in. Android keeps the system's (Serif is Noto Serif, Default is Roboto);
 * the browser build, whose Skia has no system fonts, points both roles at the same fonts bundled with it (`WebFonts`).
 */
object FontRoles {
  var serif: FontFamily = FontFamily.Serif
  var sans: FontFamily = FontFamily.Default
}

val MedievalFont: FontFamily get() = FontRoles.serif

private fun Typography.withFamily(f: FontFamily) = Typography(
  displayLarge = displayLarge.copy(fontFamily = f), displayMedium = displayMedium.copy(fontFamily = f),
  displaySmall = displaySmall.copy(fontFamily = f), headlineLarge = headlineLarge.copy(fontFamily = f),
  headlineMedium = headlineMedium.copy(fontFamily = f), headlineSmall = headlineSmall.copy(fontFamily = f),
  titleLarge = titleLarge.copy(fontFamily = f), titleMedium = titleMedium.copy(fontFamily = f), titleSmall = titleSmall.copy(fontFamily = f),
  bodyLarge = bodyLarge.copy(fontFamily = f), bodyMedium = bodyMedium.copy(fontFamily = f), bodySmall = bodySmall.copy(fontFamily = f),
  labelLarge = labelLarge.copy(fontFamily = f), labelMedium = labelMedium.copy(fontFamily = f), labelSmall = labelSmall.copy(fontFamily = f),
)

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
    typography = if (FontRoles.sans == FontFamily.Default) Typography() else Typography().withFamily(FontRoles.sans),
    content = content,
  )
}
