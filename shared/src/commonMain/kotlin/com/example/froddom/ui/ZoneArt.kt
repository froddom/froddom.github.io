package com.example.froddom.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.froddom.engine.SlagPool
import com.example.froddom.ui.theme.Palette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// =====================================================================================
// Session 4 art: the Coppermill Foundry, King's Blighted Highroad, their creatures and bosses,
// and the semi-procedural dressing (crates, barrels, shrines, slag). Same conventions as
// WorldRenderer: comic ink outlines, creatures drawn facing right with their feet at the origin.
// =====================================================================================

private val Brass = Color(0xFFC9963A)
private val BrassLight = Color(0xFFE8C26A)
private val BrassDark = Color(0xFF8A6224)
private val Iron = Color(0xFF55545A)
private val Ember = Color(0xFFFF8A2A)
private val Blighted = Color(0xFF6A4A7A)

// ---------------------------------------------------------------- creatures

// ---------------------------------------------------------------- dressing

/** A pool of molten slag (Session 40: the hand-inked pool of raw_sprites/hazard_pools.png). */
internal fun DrawScope.drawSlagPool(p: SlagPool, c: Offset, u: Float, time: Float) = drawMoltenPool(c, p.radius * u, u, time, p.pos.x + p.pos.y)
