package com.example.froddom.engine

/**
 * Session 80: the four poses of each miniboss with a sheet of their own. They are looks only: nothing in the engine reads them, and the second phase is a change of
 * sprite at half health, with no change to the fight.
 */
object MinibossPoses {
  /** From this share of its health down a miniboss at rest wears its second-phase pose. */
  const val HURT_AT = 0.5f
  val TYPES = setOf(EnemyType.GATEKEEPER_VESPER, EnemyType.LAST_SMELTER, EnemyType.ROOT_WARDEN, EnemyType.GATE_CAPTAIN, EnemyType.FALCON_MARSHAL)

  /** [cast] while [casting] says so of the attack it is in, [attack] through the rest of one; at rest [idle], or [hurt] from half health. */
  internal inline fun <T> pick(e: Enemy, idle: T, attack: T, cast: T, hurt: T, casting: (AttackKind) -> Boolean): T {
    val kind = BossPose.attackOf(e)
    return when {
      kind != null -> if (casting(kind)) cast else attack
      e.hp <= e.maxHp * HURT_AT -> hurt
      else -> idle
    }
  }
}

/** Gatekeeper Vesper: halberd grounded, sweeping it, holding up her lantern as she winds up, or from half health hoodless with her wings spread. */
enum class VesperPose : BossPose {
  IDLE, SWEEP, LANTERN, UNHOODED;

  companion object {
    fun of(e: Enemy): VesperPose = MinibossPoses.pick(e, IDLE, SWEEP, LANTERN, UNHOODED) { e.state == AiState.WINDUP }
  }
}

/** Hrungar: leaning on his maul, driving it into the floor, lifting it to ring the floor, or from half health split with fire. */
enum class HrungarPose : BossPose {
  IDLE, SLAM, LIFT, MOLTEN;

  companion object {
    fun of(e: Enemy): HrungarPose = MinibossPoses.pick(e, IDLE, SLAM, LIFT, MOLTEN) { it == AttackKind.BELL_SHOCKWAVE && e.state == AiState.WINDUP }
  }
}

/** Gorrath: behind his shield, slamming it (or his axe come down), axe raised for a cut, or from half health with his wing-cases open. */
enum class GorrathPose : BossPose {
  IDLE, SHIELD_SLAM, AXE_RAISED, UNSEALED;

  companion object {
    fun of(e: Enemy): GorrathPose = MinibossPoses.pick(e, IDLE, SHIELD_SLAM, AXE_RAISED, UNSEALED) { it != AttackKind.SHIELD_SLAM && e.state == AiState.WINDUP }
  }
}

/** Aurek: bell-hammer shouldered, swinging it, lifting it to toll, or from half health bareheaded with his clockwork bursting. */
enum class AurekPose : BossPose {
  IDLE, SWING, LIFT, UNWOUND;

  companion object {
    fun of(e: Enemy): AurekPose = MinibossPoses.pick(e, IDLE, SWING, LIFT, UNWOUND) { it == AttackKind.BELL_SHOCKWAVE && e.state == AiState.WINDUP }
  }
}

/** Ysolde: her falcon on her wrist, cutting in with both scimitars, calling the bird down, or from half health with wings and blades alight. */
enum class YsoldePose : BossPose {
  IDLE, TWIN_CUT, FALCON_CALL, SUNLIT;

  companion object {
    fun of(e: Enemy): YsoldePose = MinibossPoses.pick(e, IDLE, TWIN_CUT, FALCON_CALL, SUNLIT) { it == AttackKind.SUN_DIVE }
  }
}
