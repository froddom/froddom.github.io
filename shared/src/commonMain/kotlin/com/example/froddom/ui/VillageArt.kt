package com.example.froddom.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.example.froddom.engine.Obstacle
import com.example.froddom.engine.ObstacleKind
import com.example.froddom.engine.PalisadePart
import com.example.froddom.engine.PalisadePiece
import com.example.froddom.engine.SpriteFrame
import com.example.froddom.engine.SpritePose
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.treeHeight
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/*
 * Session 28: the hand-inked woods (oak, pine, golden oak, berry bush) and Oakhaven's buildings (cottages, the smithy with its
 * furnace and anvil, Bramwell's stall, the well). Offsets below are in tiles from a sprite's feet, measured on the sheets.
 */

/** Which tree grows from a trunk: pines, green oaks, and one oak in three turned golden. */
internal fun treeSprite(o: Obstacle): SpriteId = when {
  o.kind == ObstacleKind.PINE -> SpriteId.TREE_PINE
  o.variant % 3 == 2 -> SpriteId.TREE_AUTUMN
  else -> SpriteId.TREE_OAK
}

/** Half the trees are mirrored, by where they stand, so a grove doesn't repeat itself. */
private fun mirrored(o: Obstacle) = (o.pos.x * 7.3f + o.pos.y * 3.1f).toInt() % 2 == 0

/** Session 114: by itself, so that [Thrift] can lay a whole wood's down in one go, before the first trunk. */
internal fun DrawScope.treeShadow(o: Obstacle, c: Offset, u: Float) = o.treeHeight().let { h -> shadow(c, u * h * 0.36f, u * h * 0.13f) }

internal fun DrawScope.drawTree(o: Obstacle, c: Offset, u: Float, time: Float, alpha: Float) {
  val h = o.treeHeight()
  if (!Thrift.on) treeShadow(o, c, u)
  val sway = 0.55f * sin(time * 0.9f + o.pos.x * 1.7f + o.pos.y)
  drawSprite(treeSprite(o), SpriteFrame(SpritePose.IDLE, facingRight = !mirrored(o), tiltDeg = sway), c, u, h, alpha = alpha)
}

/** A woodland bush: in berry, or (Session 33, two in five) a round flowering one. */
internal fun DrawScope.drawBush(o: Obstacle, c: Offset, u: Float) {
  val flowering = ((o.pos.x * 5.1f + o.pos.y * 11.3f).toInt() * 31 ushr 2) % 5 < 2
  if (flowering) drawProp(SpriteId.HEDGE_BUSH, c, u, u * o.radius * 1.4f, sizeMul = o.radius / 0.56f, mirror = mirrored(o))
  else drawProp(SpriteId.BUSH_BERRY, c, u, u * o.radius * 1.5f, sizeMul = o.radius * 1.75f, mirror = mirrored(o))
}

/** Lazy puffs of chimney smoke rising from [at]. */
private fun DrawScope.drawSmoke(at: Offset, u: Float, time: Float, seed: Float, alpha: Float) {
  for (k in 0 until 4) {
    val p = (time * 0.22f + k / 4f + seed).let { it - floor(it) }
    val drift = Offset(u * (0.5f * p + 0.1f * sin(p * 6f + k)), -u * 1.25f * p)
    drawGlow(at + drift, u * (0.16f + 0.3f * p), Color(0xFFE4DED2), 0.6f * alpha * (1f - p) * minOf(1f, p * 6f))
  }
}

/** A firelight flicker: two slow waves and a quick one. */
private fun flicker(time: Float) = 0.8f + 0.1f * sin(time * 7.1f) + 0.06f * sin(time * 11.7f) + 0.04f * sin(time * 23f)

/** The thatched cottage; every other one is mirrored. Its windows glow, and its chimney smokes. */
internal fun DrawScope.drawCottage(c: Offset, u: Float, time: Float, variant: Int, alpha: Float) {
  val side = if (variant % 2 == 0) 1f else -1f
  shadow(c, u * 1.75f, u * 0.6f)
  drawSprite(SpriteId.VILLAGE_COTTAGE, SpriteFrame(SpritePose.IDLE, facingRight = side > 0f), c, u, alpha = alpha)
  val glow = 0.2f * alpha * flicker(time * 0.5f + variant)
  drawGlow(c + Offset(-side * u * 0.84f, -u * 0.58f), u * 0.5f, WindowLight, glow)
  drawGlow(c + Offset(side * u * 1.02f, -u * 0.82f), u * 0.4f, WindowLight, glow)
  drawSmoke(c + Offset(-side * u * 0.48f, -u * 2.28f), u, time, variant * 0.29f, alpha)
}

/** The open-sided smithy behind Garrick, its own hearth burning at the back. */
internal fun DrawScope.drawSmithy(c: Offset, u: Float, time: Float, alpha: Float) {
  shadow(c, u * 1.7f, u * 0.6f)
  drawSprite(SpriteId.VILLAGE_SMITHY, Plain, c, u, alpha = alpha)
  drawGlow(c + Offset(u * 0.5f, -u * 0.62f), u * 0.7f, HearthLight, 0.34f * alpha * flicker(time + 3f))
  drawSmoke(c + Offset(u * 0.48f, -u * 2.16f), u, time, 0.4f, alpha)
}

/** The smithy's big furnace: hearth light on the ground, a flickering mouth, sparks and smoke from the chimney. */
internal fun DrawScope.drawSmithyFurnace(c: Offset, u: Float, time: Float, alpha: Float) {
  val heat = flicker(time)
  drawGlowOval(c + Offset(u * 0.3f, u * 0.1f), u * 1.7f, u * 0.7f, HearthLight, 0.34f * heat)
  shadow(c, u * 0.95f, u * 0.36f)
  drawSprite(SpriteId.SMITHY_FURNACE, Plain, c, u, alpha = alpha)
  val mouth = c + Offset(u * 0.24f, -u * 0.62f)
  drawGlow(mouth, u * 0.42f, Color(0xFFFFD36A), 0.4f * heat * alpha)
  drawGlow(mouth, u * (1.15f + 0.1f * heat), HearthLight, 0.38f * heat * alpha)
  for (k in 0 until 5) {
    val p = (time * 0.5f + k / 5f).let { it - floor(it) }
    drawCircle(Color(0xFFFFB347), u * 0.03f, mouth + Offset(u * (0.1f + 0.22f * sin(k * 2.4f + p * 4f)), -u * 1.1f * p), alpha = (1f - p) * 0.9f * alpha)
  }
  drawSmoke(c + Offset(0f, -u * 1.9f), u, time, 0.15f, alpha)
}

/** Garrick's hammer falls once per this many seconds. */
internal const val STRIKE_SECONDS = 1.2f
internal fun strikeCycle(time: Float): Float = (time % STRIKE_SECONDS) / STRIKE_SECONDS

/** The horned anvil on its stump; sparks fly as Garrick's hammer lands. */
internal fun DrawScope.drawAnvil(c: Offset, u: Float, time: Float) {
  shadow(c, u * 0.46f, u * 0.2f)
  drawSprite(SpriteId.SMITHY_ANVIL, Plain, c, u)
  val cycle = strikeCycle(time)
  if (cycle >= 0.15f) return
  val face = c + Offset(0f, -u * 0.78f)
  val p = cycle / 0.15f
  drawGlow(face, u * 0.4f, HearthLight, 0.5f * (1f - p))
  for (i in 0 until 7) {
    val a = -PI.toFloat() / 2f + (i - 3) * 0.42f
    drawCircle(Color(0xFFFFD34A), u * 0.035f, face + Offset(cos(a), sin(a)) * (u * (0.12f + 0.4f * p)), alpha = 1f - p)
  }
}

/** Bramwell's striped stall, its lantern lit. */
internal fun DrawScope.drawStall(c: Offset, u: Float, time: Float, alpha: Float) {
  shadow(c, u * 1.55f, u * 0.55f)
  drawSprite(SpriteId.VILLAGE_STALL, Plain, c, u, alpha = alpha)
  drawGlow(c + Offset(u * 0.93f, -u * 1.2f), u * 0.4f, WindowLight, 0.4f * alpha * flicker(time * 0.6f + 1f))
}

/** The mossy well, a glint turning on its water. */
internal fun DrawScope.drawWell(c: Offset, u: Float, time: Float, alpha: Float) {
  shadow(c, u * 0.95f, u * 0.4f)
  drawSprite(SpriteId.VILLAGE_WELL, Plain, c, u, alpha = alpha)
  val t = time * 0.8f
  drawGlowOval(c + Offset(u * (0.04f + 0.16f * cos(t)), -u * (0.56f - 0.04f * sin(t))), u * 0.16f, u * 0.05f, Color(0xFFE6FBFF), (0.4f + 0.25f * sin(time * 2.3f)) * alpha)
}

/** A piece of Oakhaven's palisade. Whatever stands between the hero and the eye fades; the gatehouses' and towers' lanterns are lit. */
internal fun DrawScope.drawPalisadePiece(p: PalisadePiece, c: Offset, u: Float, time: Float, hero: Vec2?) {
  val hides = hero != null && hero.y < p.feet.y && hero.y > p.drawn.top && hero.x > p.drawn.left - 0.3f && hero.x < p.drawn.right + 0.3f
  val phase = p.feet.x * 0.7f + p.feet.y
  when (p.part) {
    PalisadePart.ROW -> {
      drawGlowOval(c, u * 1.2f, u * 0.26f, Footing, 0.5f)
      drawSprite(SpriteId.PALISADE_H, Plain, c, u, alpha = if (hides) 0.6f else 1f)
    }
    PalisadePart.COLUMN -> {
      drawGlowOval(c + Offset(0f, -u * 0.6f), u * 0.5f, u * 1f, Footing, 0.4f)
      drawSprite(SpriteId.PALISADE_V, Plain, c, u)
    }
    PalisadePart.TOWER -> {
      val alpha = if (hides) 0.45f else 1f
      shadow(c, u * 1.3f, u * 0.4f)
      drawSprite(SpriteId.PALISADE_TOWER, Plain, c, u, alpha = alpha)
      drawGlow(c + Offset(u * 0.35f, -u * 2.1f), u * 0.5f, WindowLight, 0.42f * alpha * flicker(time * 0.6f + phase))
    }
    PalisadePart.GATE_N -> {
      val alpha = if (hides) 0.45f else 1f
      for (side in listOf(-1f, 1f)) shadow(c + Offset(side * u * 1.35f, 0f), u * 0.85f, u * 0.24f)
      drawSprite(SpriteId.PALISADE_GATE_N, Plain, c, u, alpha = alpha)
      drawGlow(c + Offset(0f, -u * 1.69f), u * 0.75f, WindowLight, 0.5f * alpha * flicker(time * 0.6f + phase))
    }
    PalisadePart.GATE_E -> {
      val alpha = if (hides) 0.4f else 1f
      shadow(c + Offset(0f, -u * 0.1f), u * 0.95f, u * 0.4f)
      drawSprite(SpriteId.PALISADE_GATE_E, Plain, c, u, alpha = alpha)
      drawGlow(c + Offset(-u * 0.7f, -u * 1.48f), u * 0.6f, WindowLight, 0.5f * alpha * flicker(time * 0.6f + phase))
    }
  }
}

private val Footing = Color(0xFF20180E)
private val Plain = SpriteFrame(SpritePose.IDLE, facingRight = true)
private val WindowLight = Color(0xFFFFC25E)
private val HearthLight = Color(0xFFFF8A2E)
