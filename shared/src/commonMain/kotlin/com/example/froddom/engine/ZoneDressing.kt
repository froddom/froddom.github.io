package com.example.froddom.engine

/**
 * Session 4's seeded semi-procedural layer. The key landmarks of every wild zone (its entrance,
 * Ancient Waystone, Boss Lair portal, region gates and the hand-placed creature camps) never move;
 * what [World.redress] re-rolls on each zone reset (a campfire rest, or a new session) is the
 * "dressing" around them: interior obstacle clusters, destructible crates and barrels, treasure
 * chests, one Combat Shrine per zone, the Foundry's slag pools, and where each zone's elite
 * (Magic / Rare) camp makes its stand. The same seed always gives the same dressing.
 */
class ZoneDressing(
  val seed: Long,
  val obstacles: List<Obstacle>,
  val breakables: List<Breakable>,
  val chests: List<Vec2>,
  val shrines: List<Pair<ShrineKind, Vec2>>,
  val slagPools: List<SlagPool>,
  val eliteSites: Map<Zone, Vec2>,
) {
  companion object {
    /** The zones that get dressed. Oakhaven and the Boss Lairs are always hand-made. */
    val ZONES = listOf(Zone.BRIAR_HOLLOW, Zone.SUNKEN_CRYPTS, Zone.COPPERMILL_FOUNDRY, Zone.KINGS_HIGHROAD)
    /** Session 27: every zone whose layout is re-rolled: [ZONES] plus the Abbey Causeway (clusters, crates and camps only). */
    val LAYOUT_ZONES = ZONES + Zone.ABBEY_CAUSEWAY
  }
}

enum class BreakableKind { CRATE, BARREL }

/** A destructible crate or barrel: one hit from any skill smashes it open. Solid until broken. */
class Breakable(val id: Int, val pos: Vec2, val kind: BreakableKind, val zone: Zone) {
  var broken = false
  /** Session 27: the engine time it burst at (the renderer plays the splinter burst before the broken heap). */
  var brokenAt = -9f

  /**
   * Session 30: how solid the broken heap looks at engine [time]: it settles in as the splinters fly clear, lies [HEAP_SECONDS],
   * then fades out over [HEAP_FADE], so it never hides what fell out of it. 0 before it breaks and once it is gone.
   */
  fun heapAlpha(time: Float): Float {
    if (!broken) return 0f
    val t = time - brokenAt
    return if (t < BURST_SECONDS) ((t / BURST_SECONDS - 0.45f) / 0.55f).coerceIn(0f, 1f) else (1f - (t - BURST_SECONDS - HEAP_SECONDS) / HEAP_FADE).coerceIn(0f, 1f)
  }

  companion object {
    const val RADIUS = 0.36f
    /** Seconds the splinter-burst frame shows before the broken heap. */
    const val BURST_SECONDS = 0.25f
    const val HEAP_SECONDS = 2f
    const val HEAP_FADE = 0.5f
  }
}

/** A pool of molten slag on the Foundry floor: it burns whoever stands in it (Session 4). */
data class SlagPool(val pos: Vec2, val radius: Float)

/**
 * Combat Shrines: pray at one for a [Blessing.SECONDS]-long blessing. One use each until the next zone reset.
 * Enum ordinals are carried in [Npc.variant] (not persisted).
 */
enum class ShrineKind(val displayName: String, val icon: String, val color: Long, val description: String) {
  HASTE("Shrine of Haste", "»", 0xFF7FE6FF, "+${Blessing.HASTE_PCT}% move, attack and cast speed"),
  SMITING("Shrine of Smiting", "⚔", 0xFFFF5A4A, "+${Blessing.SMITING_PCT}% damage"),
  FORTUNE("Shrine of Fortune", "✪", 0xFF6FE88A, "+${Blessing.FORTUNE_MAGIC_FIND} magic find, double gold"),
}

/** Shrine blessing numbers. */
object Blessing {
  const val SECONDS = 30f
  const val HASTE_PCT = 30
  const val SMITING_PCT = 40
  const val FORTUNE_MAGIC_FIND = 60
}

/**
 * A slot in a zone's elite camp: a fixed creature type standing at [offset] from the camp's (moving) site. Session 39: a side cellar
 * holds two champion packs; [pack] 1 is the second (in its south alcove), rolled as a band of its own.
 */
data class EliteSlot(val zone: Zone, val type: EnemyType, val offset: Vec2, val pack: Int = 0)
