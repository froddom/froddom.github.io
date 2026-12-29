package com.example.froddom.engine

import com.example.froddom.domain.Vision
import com.example.froddom.domain.VisionBiome
import com.example.froddom.domain.VisionGuardian
import com.example.froddom.domain.VisionRealm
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
    VisionBiome.CELESTIAL_APEX -> listOf(EnemyType.SERAPH_HOUND, EnemyType.ZENITH_WEAVER, EnemyType.SUN_WARDEN, EnemyType.ECLIPSE_HERALD) // Session 103
    VisionBiome.WHISPERING_GLADE, VisionBiome.TIDEWORN_COAST, VisionBiome.SUNKEN_ROOT, VisionBiome.CLOCKWORK_BELFRY, VisionBiome.SUNSTONE_SPIRE -> creatures(b.realm)
  }

  /** Session 99: a realm's own four, in the order of their sheet. */
  fun creatures(r: VisionRealm): List<EnemyType> = when (r) {
    VisionRealm.WHISPERING_GLADE -> listOf(EnemyType.BRIAR_WOLF, EnemyType.THORN_SPRITE, EnemyType.GLADE_HEDGE_KNIGHT, EnemyType.SAPLING_TREANT)
    VisionRealm.TIDEWORN_COAST -> listOf(EnemyType.BARNACLE_CORSAIR, EnemyType.SALT_WRAITH, EnemyType.ANCHOR_BRUTE, EnemyType.TIDE_GUNNER)
    VisionRealm.SUNKEN_ROOT_VAULT -> listOf(EnemyType.CHITIN_SCARAB, EnemyType.SPORE_WEAVER, EnemyType.ROOT_CRAWLER, EnemyType.CAVERN_GOLEM)
    VisionRealm.CLOCKWORK_BELFRY -> listOf(EnemyType.CLOCKWORK_HOUND, EnemyType.RUNE_AUTOMATON, EnemyType.GEAR_SENTINEL, EnemyType.STEAM_JUGGERNAUT)
    VisionRealm.SUNSTONE_SPIRE -> listOf(EnemyType.SUN_ACOLYTE, EnemyType.EMBER_DRAKE, EnemyType.DAWN_BLADE, EnemyType.RADIANT_CONSTRUCT)
    VisionRealm.STARFALL_SANCTUM -> listOf(EnemyType.VOID_STALKER, EnemyType.STAR_WRAITH, EnemyType.ECLIPSED_KNIGHT, EnemyType.ASTRAL_TITAN)
  }

  /** What [v]'s packs are drawn from where its blueprint names nobody: its realm's four, or the tileset's old garrison in a blueprint from before there were realms. */
  fun creatures(v: Vision): List<EnemyType> = if (v.blueprint?.ownRealm == false) creatures(v.biome) else creatures(v.realm)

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
    VisionGuardian.BRAMBLEHEART -> EnemyType.BRAMBLEHEART
    VisionGuardian.THALASSOR -> EnemyType.THALASSOR
    VisionGuardian.MYCELIA -> EnemyType.MYCELIA
    VisionGuardian.VESPER_IX -> EnemyType.VESPER_IX
    VisionGuardian.PYRRHUS -> EnemyType.PYRRHUS
    VisionGuardian.NYX_VAEL -> EnemyType.NYX_VAEL
    VisionGuardian.AETHERION -> EnemyType.AETHERION
  }

  /** Session 77: the creatures a blueprint may camp in any Vision: every biome's, and the Briar's toads and boars. */
  val PLACEABLE: List<EnemyType> = (VisionBiome.entries.flatMap { creatures(it) } + VisionRealm.entries.flatMap { creatures(it) } + EnemyType.BRIAR_TOAD + EnemyType.BRIAR_BOAR).distinct()
  /** And the solid props it may stand there: all but the Star-Crown Throne, which is drawn only in its own hall. */
  val PROPS: List<ObstacleKind> = ObstacleKind.entries - ObstacleKind.STAR_THRONE - ObstacleKind.SUN_POST

  /** The bosses that fight differently from half health on ([Enemy.phaseSeen]). */
  val TWO_PHASED = setOf(EnemyType.ARCHON_SOLARIUS, EnemyType.STAR_SEER_AELIRA, EnemyType.LORD_MALAKOR, EnemyType.SOVEREIGN_AURELION) + VisionGuardianFight.TYPES + EnemyType.AETHERION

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
    VisionBiome.STARFALL_SANCTUM, VisionBiome.ASTRAL_CAUSEWAY, VisionBiome.STAR_CROWN, VisionBiome.CELESTIAL_APEX -> listOf(ObstacleKind.STAR_CRYSTAL, ObstacleKind.STAR_CRYSTAL, ObstacleKind.BROKEN_COLUMN, ObstacleKind.LANTERN)
    VisionBiome.WHISPERING_GLADE -> listOf(ObstacleKind.BUSH, ObstacleKind.BUSH, ObstacleKind.BROKEN_COLUMN, ObstacleKind.ROCK, ObstacleKind.LANTERN)
    VisionBiome.TIDEWORN_COAST -> listOf(ObstacleKind.ROCK, ObstacleKind.ROCK, ObstacleKind.RUBBLE, ObstacleKind.GRAVESTONE, ObstacleKind.LANTERN)
    VisionBiome.SUNKEN_ROOT -> listOf(ObstacleKind.CAVE_MUSHROOMS, ObstacleKind.CAVE_MUSHROOMS, ObstacleKind.CAVE_CRYSTAL, ObstacleKind.RUBBLE)
    VisionBiome.CLOCKWORK_BELFRY -> listOf(ObstacleKind.COG_HEAP, ObstacleKind.COG_HEAP, ObstacleKind.LANTERN, ObstacleKind.BROKEN_COLUMN)
    VisionBiome.SUNSTONE_SPIRE -> listOf(ObstacleKind.BROKEN_COLUMN, ObstacleKind.BROKEN_COLUMN, ObstacleKind.LANTERN, ObstacleKind.RUBBLE)
  }

  /** The ground of [v]: its blueprint's, or what grows from its seed. */
  fun ground(v: Vision): OrganicMap = v.blueprint?.let(BlueprintGround::map) ?: OrganicGen.vision(v.seed, v.shape, World.VISION_X.toInt(), v.twinIsle)

  /** The props of [v], in the same nooks every time (Session 77: or where its blueprint stands them). */
  fun props(v: Vision, map: OrganicMap): List<Obstacle> {
    v.blueprint?.let { return BlueprintGround.props(it) }
    val rnd = Random(v.seed + 74)
    val kinds = kinds(v.biome)
    return map.nooks.map { p ->
      val kind = kinds[rnd.nextInt(kinds.size)]
      Obstacle(p, if (kind == ObstacleKind.LANTERN) 0.15f else if (kind == ObstacleKind.GRAVESTONE) 0.3f else SureMath.grid(0.38 + rnd.unit() * 0.08), kind, rnd.nextInt(3))
    }
  }

  /**
   * Session 100: who camps at [camp] of [v], how many and where, is the star's own as its ground is: the same draws from its seed on every platform and every visit. Each camp has a stream
   * to itself, so a pack made larger by its map gains creatures at the end and the next pack stays as it was. What a map rolls anew is only which packs are champions.
   */
  fun rolls(v: Vision, camp: Int): Random = Random(v.seed * 1009 + 100 + camp)

  /** Where in its camp the creature of the draws [turn] and [reach] (0 to 1 each) stands, off its middle; the first of a pack stands on it. */
  fun stand(turn: Float, reach: Float): Vec2 = Pt.fromAngle(turn.toDouble() * 6.2832, 1.3 + reach.toDouble() * 2.1).let { Vec2(SureMath.offEdge(it.x), SureMath.offEdge(it.y)) }
}
