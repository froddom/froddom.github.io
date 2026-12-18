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
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.froddom.domain.HeroClass
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.ShrineKind
import com.example.froddom.engine.SpriteAnimation
import com.example.froddom.engine.SpriteFrame
import com.example.froddom.engine.SpriteMotion
import com.example.froddom.engine.SpritePose
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
  // Session 27 world props, one frame each. Frames of one sheet share its scale, so each pair's heights keep the sheet's ratio.
  EXIT_STAIRS("sprite_exit_stairs", 2.35f, single = true),
  CRYPT_ENTRANCE("sprite_crypt_entrance", 3.0f, single = true),
  /** The stone arch of a sealed lair portal: the same size as [STONE_PORTAL], with nothing in it. */
  WAYSTONE_ARCH_EMPTY("sprite_waystone_arch_empty", 2.45f, single = true),
  RIFT_STONE_DORMANT("sprite_rift_stone_dormant", 2.6f, single = true),
  RIFT_STONE_ACTIVE("sprite_rift_stone_active", 2.6f, single = true),
  SLUICE_GATE_CHAINED("sprite_sluice_gate_chained", 3.1f, single = true),
  SLUICE_GATE_OPEN("sprite_sluice_gate_open", 3.1f, single = true),
  RUBBLE("sprite_prop_rubble", 0.72f, single = true),
  TOMBSTONE("sprite_prop_tombstone", 0.95f, single = true),
  BARREL("sprite_prop_barrel", 0.98f, single = true),
  BARREL_BURST("sprite_prop_barrel_burst", 0.85f, single = true),
  BARREL_BROKEN("sprite_prop_barrel_broken", 0.72f, single = true),
  CRATE("sprite_prop_crate", 0.86f, single = true),
  CRATE_BURST("sprite_prop_crate_burst", 0.85f, single = true),
  CRATE_BROKEN("sprite_prop_crate_broken", 0.7f, single = true),
  SHRINE_HASTE("sprite_shrine_haste", 1.95f, single = true),
  SHRINE_POWER("sprite_shrine_power", 1.95f, single = true),
  SHRINE_RENEWAL("sprite_shrine_renewal", 1.95f, single = true),
  SHRINE_SPENT("sprite_shrine_spent", 1.61f, single = true),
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

    /** Session 27: each Combat Shrine's gem: cyan for Haste, crimson for Smiting, emerald for Fortune; grey once spent. */
    fun shrine(k: ShrineKind, active: Boolean): SpriteId = if (!active) SHRINE_SPENT else when (k) {
      ShrineKind.HASTE -> SHRINE_HASTE
      ShrineKind.SMITING -> SHRINE_POWER
      ShrineKind.FORTUNE -> SHRINE_RENEWAL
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
 * Session 27: the hand-inked art every creature wears. [tint] and [size] dress a sheet up as a creature that has none of
 * its own, so no creature ever falls back to vector art.
 */
class CreatureLook(val sprite: SpriteId, val tint: ColorFilter? = null, val size: Float = 1f)

object CreatureArt {
  /** Recolours by luminance [keep]ing that share of the paint's own hue, then scaling each channel. */
  private fun dye(r: Float, g: Float, b: Float, keep: Float): ColorFilter {
    val k = 1f - keep
    fun row(m: Float, own: Int) = FloatArray(5) { i -> if (i > 2) 0f else m * (k * LUMA[i] + (if (i == own) keep else 0f)) }
    return ColorFilter.colorMatrix(ColorMatrix(row(r, 0) + row(g, 1) + row(b, 2) + floatArrayOf(0f, 0f, 0f, 1f, 0f)))
  }
  private val LUMA = floatArrayOf(0.3f, 0.59f, 0.11f)

  // A bog-green spitter, a brass statue, a knight grown over with blighted hedge, a dusk-feathered magus, a black-furred brute.
  private val Spittoad = CreatureLook(SpriteId.THORNRAT, dye(0.9f, 1.2f, 0.55f, 0.4f), 1.05f)
  private val Automaton = CreatureLook(SpriteId.STONE_GARGOYLE, dye(1.75f, 1.2f, 0.5f, 0.2f), 1.1f)
  private val HedgeKnight = CreatureLook(SpriteId.RAT_KNIGHT, dye(0.85f, 1.2f, 0.75f, 0.35f), 1.15f)
  private val OwlMagus = CreatureLook(SpriteId.INQUISITOR_VANE, dye(0.8f, 1.15f, 1.6f, 0.3f), 0.64f)
  private val DreadBadger = CreatureLook(SpriteId.BRISTLEBOAR, dye(0.85f, 0.7f, 1.05f, 0.35f), 1.25f)
  private val own = SpriteId.entries.associateWith { CreatureLook(it) }

  fun of(t: EnemyType): CreatureLook = when (t.art) {
    EnemyType.BRIAR_RAT -> own.getValue(SpriteId.THORNRAT)
    EnemyType.BRIAR_TOAD -> Spittoad
    EnemyType.BRIAR_BOAR -> own.getValue(SpriteId.BRISTLEBOAR)
    EnemyType.GRIMFANG -> own.getValue(SpriteId.GRIMFANG)
    EnemyType.ABBEY_RAT_KNIGHT -> own.getValue(SpriteId.RAT_KNIGHT)
    EnemyType.CANDLE_WRAITH -> own.getValue(SpriteId.CANDLE_WRAITH)
    EnemyType.STONE_GARGOYLE -> own.getValue(SpriteId.STONE_GARGOYLE)
    EnemyType.ABBOT_HOLLOWBONE -> own.getValue(SpriteId.ABBOT_HOLLOWBONE)
    EnemyType.CLOCKWORK_SAPPER -> own.getValue(SpriteId.RAT_SAPPER)
    EnemyType.CINDER_ELEMENTAL -> own.getValue(SpriteId.CINDER_ELEMENTAL)
    EnemyType.BRASS_AUTOMATON -> Automaton
    EnemyType.FOREMAN_IRONWHISKER -> own.getValue(SpriteId.FOREMAN_IRONWHISKER)
    EnemyType.HEDGE_KNIGHT -> HedgeKnight
    EnemyType.OWL_MAGUS -> OwlMagus
    EnemyType.DREAD_BADGER -> DreadBadger
    EnemyType.INQUISITOR_VANE -> own.getValue(SpriteId.INQUISITOR_VANE)
    else -> error("$t has no art: give it an artOf or a look") // CreatureArt covers every EnemyType.art (Session27Test)
  }
}

/**
 * Decoded sprite frames, loaded once off the main thread ([load]). Until they arrive (or if a drawable
 * is missing) every draw call reports false and the caller falls back to its vector art (creatures: a shade). [images] is
 * Compose state, so canvases and portraits redraw when the bank fills.
 */
object SpriteBank {
  var images by mutableStateOf<Map<String, ImageBitmap>>(emptyMap())
    private set

  /**
   * Session 24: decodes every frame from the shared Compose resources (`composeResources/drawable/<name>.webp`), the same
   * bytes on Android and on the web. Session 27: a frame that fails (one dropped request among the web's 71) is fetched
   * again, after a longer wait each time. Losing it for good used to leave the Abbot without his idle frame, flickering
   * between his action sprite and the vector art.
   */
  suspend fun load() {
    if (images.isNotEmpty()) return
    for (attempt in 0 until LOAD_ATTEMPTS) {
      val missing = SpriteManifest.frames.keys - images.keys
      if (missing.isEmpty()) return
      if (attempt > 0) delay(500L shl (attempt - 1))
      val loaded = withContext(Dispatchers.Default) { missing.mapNotNull { name -> decode(name)?.let { name to it } } }
      images = images + loaded
    }
  }

  @OptIn(ExperimentalResourceApi::class)
  private suspend fun decode(name: String): ImageBitmap? =
    runCatching { Res.readBytes("drawable/$name.webp").decodeToImageBitmap() }.getOrNull()

  private const val LOAD_ATTEMPTS = 7

  /** Session 27: the loaded frame nearest to [id]'s [pose]: its own, else the idle one, else any other of the same sprite. */
  fun frameFor(id: SpriteId, pose: SpritePose, loaded: Set<String> = images.keys): String? =
    id.frameName(pose).takeIf { it in loaded } ?: SpritePose.entries.firstNotNullOfOrNull { p -> id.frameName(p).takeIf { it in loaded } }

  fun has(id: SpriteId): Boolean = frameFor(id, SpritePose.IDLE) != null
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
  val name = SpriteBank.frameFor(id, f.pose, images.keys) ?: return false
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
