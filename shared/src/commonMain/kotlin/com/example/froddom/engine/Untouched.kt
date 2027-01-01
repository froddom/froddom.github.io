package com.example.froddom.engine

import com.example.froddom.domain.Achievement

/**
 * Session 115: the bosses with an "untouched" achievement, and which of their attacks break it: those shown on the ground before they land, with everything they leave in the air or on it. A dodged or evaded one
 * doesn't; a blocked one, or one a shield soaked up, does, for it struck. Their plain swings and close blows, and what their minions do, never count.
 */
class Untouched(val achievement: Achievement, val attacks: Set<AttackKind>, val hazards: Set<HazardKind> = emptySet()) {
  companion object {
    private val BY_TYPE: Map<EnemyType, Untouched> = mapOf(
      EnemyType.ABBOT_HOLLOWBONE to Untouched(Achievement.UNTOUCHED_ABBOT, setOf(AttackKind.BONE_NOVA, AttackKind.SHADOW_SLAM), setOf(HazardKind.BONE_RING)),
      EnemyType.BRAMBLEHEART to realm(Achievement.UNTOUCHED_BRAMBLEHEART, EnemyType.BRAMBLEHEART, HazardKind.BRIAR_BURST),
      EnemyType.THALASSOR to realm(Achievement.UNTOUCHED_THALASSOR, EnemyType.THALASSOR, HazardKind.BRINE_SPOUT),
      EnemyType.MYCELIA to realm(Achievement.UNTOUCHED_MYCELIA, EnemyType.MYCELIA, HazardKind.SPORE_CLOUD),
      EnemyType.VESPER_IX to realm(Achievement.UNTOUCHED_VESPER_IX, EnemyType.VESPER_IX, HazardKind.BRASS_BEAM, HazardKind.WIND_MINE),
      EnemyType.PYRRHUS to realm(Achievement.UNTOUCHED_PYRRHUS, EnemyType.PYRRHUS, HazardKind.SUN_PILLAR),
      EnemyType.NYX_VAEL to realm(Achievement.UNTOUCHED_NYX_VAEL, EnemyType.NYX_VAEL, HazardKind.RIFT_METEOR),
      EnemyType.AETHERION to Untouched(Achievement.UNTOUCHED_AETHERION, ApexFight.ATTACKS, ApexFight.HAZARDS),
    )
    val TYPES: Set<EnemyType> get() = BY_TYPE.keys

    private fun realm(a: Achievement, t: EnemyType, vararg hazards: HazardKind) = Untouched(a, setOf(VisionGuardianFight.first(t), VisionGuardianFight.second(t)), hazards.toSet())

    fun of(t: EnemyType): Untouched? = BY_TYPE[t]
    /** Whose [hazard] is it, by its [HazardKind]'s name? */
    fun ownerOf(hazard: String): EnemyType? = OWNERS[hazard]
    private val OWNERS: Map<String, EnemyType> = BY_TYPE.entries.flatMap { (t, u) -> u.hazards.map { it.name to t } }.toMap()
  }
}
