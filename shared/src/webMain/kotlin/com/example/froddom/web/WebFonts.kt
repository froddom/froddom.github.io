package com.example.froddom.web

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import com.example.froddom.resources.Res
import com.example.froddom.ui.theme.FontRoles
import com.example.froddom.ui.theme.Palette
import org.jetbrains.compose.resources.ExperimentalResourceApi

/**
 * Session 24: loads the fonts Android draws Froddom with (subset by tools/make_web_fonts.py) before the first screen:
 * Roboto for the UI, Noto Serif for [com.example.froddom.ui.theme.MedievalFont], and Noto Sans Symbols / Noto Color Emoji
 * preloaded as fallbacks for the HUD glyphs. If a font fails to load the game still starts (that text falls back).
 */
@OptIn(ExperimentalResourceApi::class)
@Composable
fun WebFonts(content: @Composable () -> Unit) {
  val resolver = LocalFontFamilyResolver.current
  var ready by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) {
    suspend fun font(name: String, weight: FontWeight, style: FontStyle = FontStyle.Normal) =
      runCatching { Font(name, Res.readBytes("files/fonts/$name.ttf"), weight, style) }
        .onFailure { println("Froddom: font $name failed to load: $it") }.getOrNull()
    fun family(vararg fonts: androidx.compose.ui.text.font.Font?) = fonts.filterNotNull().takeIf { it.isNotEmpty() }?.let { FontFamily(it) }

    val sans = family(
      font("roboto-400", FontWeight.Normal), font("roboto-500", FontWeight.Medium), font("roboto-700", FontWeight.Bold),
      font("roboto-900", FontWeight.Black), font("roboto-400-italic", FontWeight.Normal, FontStyle.Italic),
      font("roboto-700-italic", FontWeight.Bold, FontStyle.Italic),
    )
    val serif = family(
      font("notoserif-400", FontWeight.Normal), font("notoserif-700", FontWeight.Bold),
      font("notoserif-400-italic", FontWeight.Normal, FontStyle.Italic), font("notoserif-700-italic", FontWeight.Bold, FontStyle.Italic),
    )
    // The fallback chain, in Android's order: the text faces, then the symbol fonts, then colour emoji.
    listOfNotNull(
      sans, serif,
      family(font("notosanssymbols", FontWeight.Normal)), family(font("notosanssymbols2", FontWeight.Normal)),
      family(font("notocoloremoji", FontWeight.Normal)),
    ).forEach { runCatching { resolver.preload(it) } }
    if (sans != null) FontRoles.sans = sans
    if (serif != null) FontRoles.serif = serif
    ready = true
  }
  if (ready) PhoneProportions(content) else Box(Modifier.fillMaxSize().background(Palette.Forest))
}

/**
 * Session 24: Froddom is laid out for a landscape phone (~914 × 411 dp, Pixel-class). A desktop window is many more CSS
 * pixels than that, which would leave the HUD and dialogs tiny beside the world (the camera scales the world to fit).
 * Scale the density so the window holds the phone's 914 dp across (or 411 dp tall, whichever is tighter): the same
 * proportions as on Android. Never below 1×, so phones and small windows are unchanged.
 */
@Composable
private fun PhoneProportions(content: @Composable () -> Unit) {
  BoxWithConstraints(Modifier.fillMaxSize()) {
    val base = LocalDensity.current
    val scale = maxOf(1f, minOf(maxWidth.value / DESIGN_WIDTH_DP, maxHeight.value / DESIGN_HEIGHT_DP))
    CompositionLocalProvider(LocalDensity provides Density(base.density * scale, base.fontScale)) { content() }
  }
}

private const val DESIGN_WIDTH_DP = 914f
private const val DESIGN_HEIGHT_DP = 411f
