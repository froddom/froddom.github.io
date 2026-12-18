package com.example.froddom.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.froddom.domain.HeroClass
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.SpriteAnimation
import com.example.froddom.engine.SpriteFrame
import com.example.froddom.engine.SpriteMotion
import com.example.froddom.engine.SpritePose
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.froddom.resources.Res
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.decodeToImageBitmap

/**
 * The hand-inked 2-frame characters (4 frames for the heroes, Session 26) sliced from raw_sprites/ by tools/slice_sprites.py. [heightTiles]
 * is how tall the idle body stands in world tiles; the action frame uses the same pixel scale so the
 * two line up (the slicer registers their feet anchors).
 */
enum class SpriteId(val base: String, val heightTiles: Float, val hasRunAndHurt: Boolean = false, val single: Boolean = false) {
  // Session 26: every hero has a 4-frame sheet (idle, run, action, hurt).
  CAT_PALADIN("sprite_cat_paladin", 1.45f, hasRunAndHurt = true),
  MOLE_WARLOCK("sprite_mole_warlock", 1.45f, hasRunAndHurt = true),
  TEDDY_GUARDIAN("sprite_teddy_guardian", 1.5f, hasRunAndHurt = true),
  /** Session 21: a 4-frame sheet (idle, action = Twin-Dirk Slash, run = Run/Dash, hurt = Smoke/Hurt). */
  WEASEL_SKIRMISHER("sprite_weasel_skirmisher", 1.4f, hasRunAndHurt = true),
  THORNRAT("sprite_thornrat", 0.78f),
  BRISTLEBOAR("sprite_bristleboar", 1.2f),
  RAT_KNIGHT("sprite_rat_knight", 1.25f),
  CANDLE_WRAITH("sprite_candle_wraith", 1.45f),
  STONE_GARGOYLE("sprite_stone_gargoyle", 1.55f),
  RAT_SAPPER("sprite_rat_sapper", 1.1f),
  CINDER_ELEMENTAL("sprite_cinder_elemental", 1.55f),
  GRIMFANG("sprite_grimfang", 2.0f),
  ABBOT_HOLLOWBONE("sprite_abbot_hollowbone", 2.3f),
  FOREMAN_IRONWHISKER("sprite_foreman_ironwhisker", 2.5f),
  INQUISITOR_VANE("sprite_inquisitor_vane", 2.5f),
  ELDER_ALDOUS("sprite_elder_aldous", 1.55f),
  QUARTERMASTER_BRAMWELL("sprite_quartermaster_bramwell", 1.6f),
  GARRICK("sprite_garrick", 1.65f),
  // Session 8 town props (row 0 resting, row 1 lit): the heights are the idle silhouettes in tiles.
  CAMPFIRE("sprite_campfire", 1.75f),
  STASH_CHEST("sprite_stash_chest", 0.95f),
  WAYSTONE("sprite_waystone", 2.45f),
  /** Session 26 portals, one frame each, saved under the bare name: the carved arch of the permanent lair portals ... */
  STONE_PORTAL("sprite_waystone_portal", 2.45f, single = true),
  /** ... and the smaller freestanding vortex of the temporary ones (a slain boss's Town Portal, a Rift's exits). */
  TOWN_PORTAL("sprite_town_portal", 1.85f, single = true),
  ;

  fun frameName(pose: SpritePose): String = if (single) base else when (pose) {
    SpritePose.IDLE -> "${base}_idle"
    SpritePose.ACTION -> "${base}_action"
    // Session 21: only 4-frame sheets have these; a 2-frame sprite shows its action frame instead.
    SpritePose.RUN -> if (hasRunAndHurt) "${base}_run" else "${base}_action"
    SpritePose.HURT -> if (hasRunAndHurt) "${base}_hurt" else "${base}_idle"
  }

  companion object {
    fun of(c: HeroClass): SpriteId = when (c) {
      HeroClass.PALADIN -> CAT_PALADIN
      HeroClass.WARLOCK -> MOLE_WARLOCK
      HeroClass.TEDDY_GUARDIAN -> TEDDY_GUARDIAN
      HeroClass.WEASEL_SKIRMISHER -> WEASEL_SKIRMISHER
    }

    /** The creatures that have sheets; the rest (toad, automaton, hedge-knight, owl, dread badger) stay vector. */
    fun of(t: EnemyType): SpriteId? = when (t) {
      EnemyType.BRIAR_RAT -> THORNRAT
      EnemyType.BRIAR_BOAR -> BRISTLEBOAR
      EnemyType.GRIMFANG -> GRIMFANG
      EnemyType.ABBEY_RAT_KNIGHT -> RAT_KNIGHT
      EnemyType.CANDLE_WRAITH -> CANDLE_WRAITH
      EnemyType.STONE_GARGOYLE -> STONE_GARGOYLE
      EnemyType.ABBOT_HOLLOWBONE -> ABBOT_HOLLOWBONE
      EnemyType.CLOCKWORK_SAPPER -> RAT_SAPPER
      EnemyType.CINDER_ELEMENTAL -> CINDER_ELEMENTAL
      EnemyType.FOREMAN_IRONWHISKER -> FOREMAN_IRONWHISKER
      EnemyType.INQUISITOR_VANE -> INQUISITOR_VANE
      else -> null
    }

    fun of(k: NpcKind): SpriteId? = when (k) {
      NpcKind.ELDER -> ELDER_ALDOUS
      NpcKind.QUARTERMASTER -> QUARTERMASTER_BRAMWELL
      NpcKind.BLACKSMITH -> GARRICK
      else -> null
    }

    /** Session 8: the hand-inked props (their two frames are states, not an animation). Portals are drawn by drawStonePortal / drawVortexPortal. */
    fun prop(k: NpcKind): SpriteId? = when (k) {
      NpcKind.CAMPFIRE -> CAMPFIRE
      NpcKind.STASH, NpcKind.TREASURE_CHEST -> STASH_CHEST
      NpcKind.WAYSTONE -> WAYSTONE
      else -> null
    }
  }
}

/**
 * Decoded sprite frames, loaded once off the main thread ([load]). Until they arrive (or if a drawable
 * is missing) every draw call reports false and the caller falls back to its vector art. [images] is
 * Compose state, so canvases and portraits redraw when the bank fills.
 */
object SpriteBank {
  var images by mutableStateOf<Map<String, ImageBitmap>>(emptyMap())
    private set

  /**
   * Session 24: decodes every frame from the shared Compose resources (`composeResources/drawable/<name>.webp`), the same
   * bytes on Android and on the web. A frame that fails to load is skipped (its creature draws as vector art).
   */
  @OptIn(ExperimentalResourceApi::class)
  suspend fun load() {
    if (images.isNotEmpty()) return
    val loaded = withContext(Dispatchers.Default) {
      SpriteManifest.frames.keys.mapNotNull { name ->
        runCatching { Res.readBytes("drawable/$name.webp").decodeToImageBitmap() }.getOrNull()?.let { name to it }
      }.toMap()
    }
    images = loaded
  }

  fun has(id: SpriteId): Boolean = images.containsKey(id.frameName(SpritePose.IDLE))
}

/**
 * Draws [id] posed as [f] with its feet at [feet]. [unit] is screen px per world tile; [sizeMul] scales
 * the whole sprite (champions, portraits). Returns false, drawing nothing, if the frames aren't loaded.
 */
fun DrawScope.drawSprite(
  id: SpriteId, f: SpriteFrame, feet: Offset, unit: Float, sizeMul: Float = 1f, flashColor: Color = Color.White, alpha: Float = 1f,
  colorFilter: ColorFilter? = null, blendMode: BlendMode = BlendMode.SrcOver,
): Boolean {
  val images = SpriteBank.images
  val idleMeta = SpriteManifest.frames[id.frameName(SpritePose.IDLE)] ?: return false
  val name = id.frameName(f.pose).takeIf { images.containsKey(it) } ?: id.frameName(SpritePose.IDLE)
  val img = images[name] ?: return false
  val meta = SpriteManifest.frames[name] ?: return false
  // Screen px per sheet px, fixed by the idle body so both frames share one scale.
  val s = id.heightTiles * sizeMul * unit / idleMeta.bodyHeight
  val dstOffset = IntOffset((-meta.anchorX * s).roundToInt(), (-meta.anchorY * s).roundToInt())
  val dstSize = IntSize((meta.width * s).roundToInt().coerceAtLeast(1), (meta.height * s).roundToInt().coerceAtLeast(1))
  val src = IntSize(meta.width, meta.height)
  withTransform({
    translate(feet.x + f.offsetX * unit, feet.y + f.offsetY * unit)
    rotate(if (f.facingRight) f.tiltDeg else -f.tiltDeg, pivot = Offset.Zero)
    scale(if (f.facingRight) f.scaleX else -f.scaleX, f.scaleY, pivot = Offset.Zero)
  }) {
    drawImage(
      img, IntOffset.Zero, src, dstOffset, dstSize, alpha = alpha, colorFilter = colorFilter, blendMode = blendMode,
      filterQuality = FilterQuality.Medium,
    )
    if (f.flash > 0f) {
      drawImage(
        img, IntOffset.Zero, src, dstOffset, dstSize, alpha = alpha,
        colorFilter = ColorFilter.tint(flashColor.copy(alpha = 0.8f * f.flash), BlendMode.SrcAtop), filterQuality = FilterQuality.Medium,
      )
    }
  }
  return true
}

/**
 * An animated sprite for menus (title save slots, hero creation, the Hero Sheet, NPC dialogs): idle
 * breathing, plus an action flourish of [flourishSecs] every [flourishEvery] seconds (offset by
 * [phase] so a row of cards doesn't move in lockstep). [feetY] and [bodyFraction] frame it: feet at that
 * fraction of the height, body [bodyFraction] of the height tall. Session 26: [fitWidth] centres the whole idle frame
 * instead of its feet and shrinks it if need be, so a wide pose (a raised sword, a hammer) isn't cut off at the sides. Falls back to [fallback] (vector art).
 */
@Composable
fun SpriteFigure(
  id: SpriteId,
  modifier: Modifier,
  feetY: Float = 0.94f,
  bodyFraction: Float = 0.86f,
  feetX: Float = 0.5f,
  phase: Float = 0f,
  flourishEvery: Float = 4f,
  flourishSecs: Float = 0.45f,
  forceAction: Boolean = false,
  fitWidth: Boolean = false,
  fallback: DrawScope.() -> Unit = {},
) {
  val clock = rememberInfiniteTransition(label = "sprite-clock")
  val time by clock.animateFloat(
    0f, 3600f, infiniteRepeatable(tween(3_600_000, easing = LinearEasing), RepeatMode.Restart), label = "sprite-time",
  )
  Canvas(modifier) {
    val t = time + phase
    val cycle = if (flourishEvery > 0f) t % flourishEvery else Float.MAX_VALUE
    val since = if (forceAction) 0.05f else if (cycle < flourishSecs) cycle * SpriteAnimation.ACTION_HOLD / flourishSecs else Float.MAX_VALUE
    val f = SpriteAnimation.frame(SpriteMotion(time = t, moving = false, facingRight = true, sinceAction = since))
    // Menus hold the action pose for the whole flourish, but keep the snappy stretch easing.
    val posed = if (forceAction || cycle < flourishSecs) f.copy(pose = SpritePose.ACTION) else f
    var unit = size.height * bodyFraction / id.heightTiles
    var x = size.width * feetX
    val idle = SpriteManifest.frames[id.frameName(SpritePose.IDLE)]
    if (fitWidth && idle != null) {
      unit = minOf(unit, size.width * 0.96f * idle.bodyHeight / (idle.width * id.heightTiles))
      x = size.width / 2f + (idle.anchorX - idle.width / 2f) * id.heightTiles * unit / idle.bodyHeight
    }
    if (!drawSprite(id, posed, Offset(x, size.height * feetY), unit)) fallback()
  }
}
