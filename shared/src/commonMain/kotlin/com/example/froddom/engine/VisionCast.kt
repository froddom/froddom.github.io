package com.example.froddom.engine

import com.example.froddom.domain.Vision
import com.example.froddom.domain.VisionBiome
import com.example.froddom.domain.VisionGuardian
import kotlin.random.Random

/** Session 74: who and what fills a Vision: its biome's campaign creatures, its Guardian, and the solid props against its walls. */
object VisionCast {
  fun creatures(b: VisionBiome): List<EnemyType> = when (b) {
    VisionBiome.MOSS_HOLLOW -> listOf(EnemyType.FEN_LURKER, EnemyType.BOG_SPITTER, EnemyType.RUIN_TUSKER, EnemyType.BRIAR_RAT)
    VisionBiome.BONECRYPT -> listOf(EnemyType.ABBEY_RAT_KNIGHT, EnemyType.CANDLE_WRAITH, EnemyType.STONE_GARGOYLE)
    VisionBiome.COPPERMILL -> listOf(EnemyType.CLOCKWORK_SAPPER, EnemyType.CINDER_ELEMENTAL, EnemyType.BRASS_AUTOMATON)
    VisionBiome.HIGHROAD -> listOf(EnemyType.HEDGE_KNIGHT, EnemyType.OWL_MAGUS, EnemyType.DREAD_BADGER)
    VisionBiome.FUNGAL_GROTTO -> listOf(EnemyType.SPORE_BAT, EnemyType.CAVE_NEWT, EnemyType.CRYSTAL_BEETLE)
    VisionBiome.CRYSTAL_GALLERY -> listOf(EnemyType.CRYSTAL_BEETLE, EnemyType.CAVE_NEWT, EnemyType.CRYSTAL_SALAMANDER)
    VisionBiome.ROOT_VAULT -> listOf(EnemyType.SPORE_STALKER, EnemyType.CAVE_NEWT, EnemyType.BROODGUARD)
    VisionBiome.SUNSTONE_TERRACE -> listOf(EnemyType.SUN_FALCONER, EnemyType.HIGHREACH_CROSSBOW, EnemyType.BELL_WARDEN)
    VisionBiome.SUNSTONE_BELFRY -> listOf(EnemyType.CLOCKWORK_SENTINEL, EnemyType.HIGHREACH_CROSSBOW, EnemyType.BELL_WARDEN)
    VisionBiome.SPIRE_SUMMIT -> listOf(EnemyType.SUN_FALCONER, EnemyType.HIGHREACH_CROSSBOW, EnemyType.CLOCKWORK_SENTINEL)
    VisionBiome.STARFALL_SANCTUM, VisionBiome.ASTRAL_CAUSEWAY, VisionBiome.STAR_CROWN -> listOf(EnemyType.STARFALL_STARGAZER, EnemyType.VOID_OWL_KNIGHT, EnemyType.ASTRAL_GOLEM)
  }

  fun guardian(g: VisionGuardian): EnemyType = when (g) {
    VisionGuardian.GRIMFANG -> EnemyType.GRIMFANG
    VisionGuardian.HOLLOWBONE -> EnemyType.ABBOT_HOLLOWBONE
    VisionGuardian.IRONWHISKER -> EnemyType.FOREMAN_IRONWHISKER
    VisionGuardian.VANE -> EnemyType.INQUISITOR_VANE
    VisionGuardian.KRAG -> EnemyType.KRAG
    VisionGuardian.CORVUS -> EnemyType.BELFRY_MASTER
    VisionGuardian.SOLARIUS -> EnemyType.ARCHON_SOLARIUS
    VisionGuardian.AELIRA -> EnemyType.STAR_SEER_AELIRA
    VisionGuardian.MALAKOR -> EnemyType.LORD_MALAKOR
    VisionGuardian.AURELION -> EnemyType.SOVEREIGN_AURELION
  }

  /** Session 77: the creatures a blueprint may camp in any Vision: every biome's, and the Briar's toads and boars. */
  val PLACEABLE: List<EnemyType> = (VisionBiome.entries.flatMap { creatures(it) } + EnemyType.BRIAR_TOAD + EnemyType.BRIAR_BOAR).distinct()
  /** And the solid props it may stand there: all but the Star-Crown Throne, which is drawn only in its own hall. */
  val PROPS: List<ObstacleKind> = ObstacleKind.entries - ObstacleKind.STAR_THRONE - ObstacleKind.SUN_POST

  /** The bosses that fight differently from half health on ([Enemy.phaseSeen]). */
  val TWO_PHASED = setOf(EnemyType.ARCHON_SOLARIUS, EnemyType.STAR_SEER_AELIRA, EnemyType.LORD_MALAKOR, EnemyType.SOVEREIGN_AURELION)

  internal fun kinds(b: VisionBiome): List<ObstacleKind> = when (b) {
    VisionBiome.MOSS_HOLLOW -> listOf(ObstacleKind.BUSH, ObstacleKind.BUSH, ObstacleKind.ROCK, ObstacleKind.BROKEN_COLUMN)
    VisionBiome.BONECRYPT -> listOf(ObstacleKind.GRAVESTONE, ObstacleKind.GRAVESTONE, ObstacleKind.RUBBLE, ObstacleKind.BROKEN_COLUMN, ObstacleKind.LANTERN)
    VisionBiome.COPPERMILL -> listOf(ObstacleKind.COG_HEAP, ObstacleKind.RUBBLE, ObstacleKind.LANTERN)
    VisionBiome.HIGHROAD -> listOf(ObstacleKind.BUSH, ObstacleKind.BROKEN_COLUMN, ObstacleKind.RUBBLE, ObstacleKind.GRAVESTONE)
    VisionBiome.FUNGAL_GROTTO -> listOf(ObstacleKind.CAVE_MUSHROOMS, ObstacleKind.CAVE_MUSHROOMS, ObstacleKind.RUBBLE)
    VisionBiome.CRYSTAL_GALLERY -> listOf(ObstacleKind.CAVE_CRYSTAL, ObstacleKind.CAVE_CRYSTAL, ObstacleKind.RUBBLE)
    VisionBiome.ROOT_VAULT -> listOf(ObstacleKind.CAVE_MUSHROOMS, ObstacleKind.BROKEN_COLUMN, ObstacleKind.RUBBLE, ObstacleKind.LANTERN)
    VisionBiome.SUNSTONE_TERRACE, VisionBiome.SPIRE_SUMMIT -> listOf(ObstacleKind.BROKEN_COLUMN, ObstacleKind.RUBBLE, ObstacleKind.LANTERN)
    VisionBiome.SUNSTONE_BELFRY -> listOf(ObstacleKind.COG_HEAP, ObstacleKind.LANTERN, ObstacleKind.BROKEN_COLUMN)
    VisionBiome.STARFALL_SANCTUM, VisionBiome.ASTRAL_CAUSEWAY, VisionBiome.STAR_CROWN -> listOf(ObstacleKind.STAR_CRYSTAL, ObstacleKind.STAR_CRYSTAL, ObstacleKind.BROKEN_COLUMN, ObstacleKind.LANTERN)
  }

  /** The ground of [v]: its blueprint's, or what grows from its seed. */
  fun ground(v: Vision): OrganicMap = v.blueprint?.let(BlueprintGround::map) ?: OrganicGen.vision(v.seed, v.shape, World.VISION_X.toInt())

  /** The props of [v], in the same nooks every time (Session 77: or where its blueprint stands them). */
  fun props(v: Vision, map: OrganicMap): List<Obstacle> {
    v.blueprint?.let { return BlueprintGround.props(it) }
    val rnd = Random(v.seed + 74)
    val kinds = kinds(v.biome)
    return map.nooks.map { p ->
      val kind = kinds[rnd.nextInt(kinds.size)]
      Obstacle(p, if (kind == ObstacleKind.LANTERN) 0.15f else if (kind == ObstacleKind.GRAVESTONE) 0.3f else 0.38f + rnd.nextFloat() * 0.08f, kind, rnd.nextInt(3))
    }
  }
}
