package com.example.froddom.engine

import com.example.froddom.domain.Skill

/** Session 63: how a blow aimed at the hero ended. */
enum class BlowEnd { LANDED, ABSORBED, BLOCKED, DODGED, EVADED }

/**
 * Session 63: one blow aimed at the hero. [cause] is the attack, hazard or trap ([AttackKind], [HazardKind] and so on, by name); [raw] what it was
 * worth after Level-Gap scaling but before any defence, [taken] the health it cost and [absorbed] what the Patchwork Shield soaked up.
 */
class Blow(val cause: String, val source: Enemy?, val end: BlowEnd, val raw: Float, val taken: Float = 0f, val absorbed: Float = 0f)

/**
 * Session 63: a listener on [GameEngine.combatLog], told what each skill really did. The game itself never sets one: the balance bot does. It only
 * listens: nothing here may change the engine, draw from its random streams or depend on being there.
 *
 * `origin` is what dealt the damage or gave the health: a [Skill]'s name or one of [Origin]'s.
 */
interface CombatLog {
  fun cast(skill: Skill, mana: Float, rage: Float)
  /** Health really taken off [e] (no overkill). A venom tick's origin is [Origin.VENOM]: whoever listens knows from [venom] whose it is. */
  fun dealt(origin: String, e: Enemy, amount: Float, crit: Boolean)
  /** A Venom stack is about to go on [e]. */
  fun venom(origin: String, e: Enemy)
  /** Health given back, and what of it a full bar wasted. [onHit] is Life on Hit, whose origin is the skill that struck. */
  fun healed(origin: String, amount: Float, wasted: Float, onHit: Boolean = false)
  /** Rage or mana gained outside the steady trickle. */
  fun restored(origin: String, amount: Float)
  /** Health a skill cost its caster (Overcharged Arcanist). */
  fun burned(origin: String, amount: Float)
  /** What Smoke & Cloak's sure Critical Strike is worth over the hit's own odds, before armour. */
  fun sureCrit(amount: Float)
  fun blow(b: Blow)
}

/** Session 63: the [CombatLog] origins that are no skill's. */
object Origin {
  const val VENOM = "VENOM"
  const val FLASK = "FLASK"
  const val BULWARK = "RIGHTEOUS_BULWARK"
  const val SPORE_PULSE = "SPORE_PULSE"
  const val CONDUIT = "LANTERN_CONDUIT"
  const val QUAKE = "GEODE_SHOCKWAVE"
  const val EMBERS = "EMBER_STEP"
  const val SUN_LANTERN = "SUN_LANTERN"
  const val SUNLANCE = "SUNLANCE"
  const val SHADE = "CLOCKWORK_SHADE"
  /** Session 71: the Astral Tempest's burning, a late boss's blow at arm's length, and Sanctuary Dome. */
  const val TEMPEST = "ASTRAL_TEMPEST"
  const val CLOSE_BLOW = "CLOSE_BLOW"
  const val DOME = "SANCTUARY_DOME"
  const val TWIN_VOLLEY = "TWIN_VOLLEY"
  const val BLOWS_TAKEN = "BLOWS_TAKEN"
  const val KILL = "KILL"
  const val OTHER = "OTHER"
}
