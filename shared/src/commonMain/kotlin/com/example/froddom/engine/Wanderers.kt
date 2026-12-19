package com.example.froddom.engine

import com.example.froddom.domain.ItemBase
import com.example.froddom.domain.LootGenerator
import kotlin.math.PI
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Session 35: the Woodland Wanderers. Each of the four Quest regions has one ultra-rare visitor of its own. Every time a region is laid out
 * afresh (a new session, a campfire rest, its Reset Region) there is a [CHANCE] that its Wanderer has stopped in one of the side
 * glades, off the main road. It alone can drop its exclusive base ([baseOf]).
 */
object Wanderers {
  /** The odds that a freshly laid out region has its Wanderer. */
  const val CHANCE = 0.05f

  /** The odds that a slain Wanderer leaves its exclusive base. */
  const val BASE_CHANCE = 0.40f

  /** How far from the glade's middle it may settle, and how near (and in sight) the hero must be to notice it. */
  const val GLADE_REACH = 4.5f
  const val NOTICE_RANGE = 9f
  private const val TRIES = 28

  /** Region → its Wanderer, in campaign order (also the order of the engine's pool). */
  val BY_ZONE: Map<Zone, EnemyType> = linkedMapOf(
    Zone.BRIAR_HOLLOW to EnemyType.GILDED_NIFFLER_MOLE,
    Zone.SUNKEN_CRYPTS to EnemyType.LUNAR_SILKMOTH,
    Zone.COPPERMILL_FOUNDRY to EnemyType.CLOCKWORK_RELIC_SCARAB,
    Zone.KINGS_HIGHROAD to EnemyType.MOSS_STAG_BEETLE,
  )

  /** The base only [type] drops. */
  fun baseOf(type: EnemyType): ItemBase = LootGenerator.WANDERER_BASES.first { it.wanderer == type.displayName }

  /** The side glades of [zone]: ordinary clearings the main road does not run through. */
  fun glades(world: World, zone: Zone): List<Site> {
    val map = world.regionMap(zone) ?: return emptyList()
    return map.sites.filterIndexed { i, s -> s.role == SiteRole.GLADE && i !in map.spine }
  }

  /**
   * Where [type] settles in [zone]: in a random side glade, on open ground in sight of its middle, as far as it can from the camps at
   * [homes] and off the Foundry's slag. Falls back to the next glade if one is too crowded.
   */
  fun spot(world: World, zone: Zone, type: EnemyType, homes: List<Vec2>, random: Random): Vec2? {
    for (glade in glades(world, zone).shuffled(random)) {
      val c = glade.center
      val best = List(TRIES) {
        c + Vec2.fromAngle(random.nextFloat() * 2f * PI.toFloat(), sqrt(random.nextFloat()) * GLADE_REACH)
      }.filter { p ->
        !world.isSolidAt(p) && world.zoneAt(p) == zone && world.resolve(p, type.radius).dist(p) < 0.05f && world.lineOfSight(c, p) &&
          world.slagPools.none { it.pos.dist(p) < it.radius + type.radius + 0.5f }
      }.maxByOrNull { p -> homes.minOfOrNull { it.dist(p) } ?: 0f }
      if (best != null) return best
    }
    return null
  }
}
