package com.example.froddom.domain

/**
 * Session 21: the Weasel Skirmisher's innate edges (+12% crit, 12% Evasion). Session 22 trimmed the early game:
 * attack speed ×1.35 → ×1.22 and run speed ×1.15 → ×1.08 the Paladin's.
 */
object SkirmisherTraits {
  const val ATTACK_SPEED_PCT = 22
  const val CRIT_BONUS = 12
  const val EVASION = 12
  const val MOVE_MULTIPLIER = 1.08f
}

/** The four hero abilities bound to the action buttons. */
enum class SkillSlot { ATTACK, SKILL_1, SKILL_2, DASH }

/**
 * A hero ability. [cooldown] is in seconds (the basic attack's cooldown is its attack interval,
 * shortened by attack or cast speed); [manaCost] is spent on use. Session 6: the Teddy Guardian has
 * no mana: his skills cost Stuffing Rage instead ([rageCost], 0..[HeroClass.MAX_RAGE]).
 */
enum class Skill(
  val displayName: String,
  val icon: String,
  val slot: SkillSlot,
  val cooldown: Float,
  val manaCost: Int,
  val description: String,
  val rageCost: Int = 0,
) {
  // ---- Ginger Cat Paladin (Session 6: agile holy duelist) ----
  SUNBEAM_SLASH("Sunbeam Slash", "⚔", SkillSlot.ATTACK, 0.42f, 0, "Fast 3-hit combo; every 3rd strike looses a piercing golden crescent."),
  JUDGMENT_LANCE("Judgment Lance", "✷", SkillSlot.SKILL_1, 4f, 18, "A piercing beam of holy light that lances every foe in a line. Attack Speed readies it sooner."),
  SANCTUARY_WARD("Sanctuary Ward", "✙", SkillSlot.SKILL_2, 12f, 28, "6 s consecrated ground: pulses holy damage, heals you inside and smites whoever strikes you."),
  PAW_STEP_DASH("Paw-Step Dash", "»", SkillSlot.DASH, 2.5f, 0, "Nimble dash through foes; untouchable while moving."),

  // ---- Mole Warlock (Session 6: tighter mana, pricier hex and siphon) ----
  VOID_BOLT("Void Bolt", "✦", SkillSlot.ATTACK, 0.6f, 0, "Piercing bolt of void that passes through every foe in line. +2% damage per level past Lv 14, up to +46%."),
  BRAMBLE_HEX("Bramble Hex", "❋", SkillSlot.SKILL_1, 4f, 22, "Thorny rune: slows foes 50% and deals damage over 4 s."),
  SOUL_SIPHON("Soul Siphon", "◎", SkillSlot.SKILL_2, 8f, 36, "Draining nova; heals for 35% of the damage dealt. Healing past full life becomes a 4 s Blood-Ward (up to 25% of Max HP)."),
  BURROW_BLINK("Burrow Blink", "↯", SkillSlot.DASH, 3.5f, 0, "Tunnel underground and pop up further ahead."),

  // ---- Teddy Bear Guardian (Session 6: Stuffing-Rage juggernaut) ----
  HEAVY_PAW_SMASH("Heavy Paw-Smash", "◉", SkillSlot.ATTACK, 0.65f, 0, "Heavy frontal cleave that knocks foes back; every foe hit builds Stuffing Rage."),
  FLUFF_CYCLONE("Fluff Cyclone", "🌀", SkillSlot.SKILL_1, 6f, 0, "Spends all your Rage (30+) on a 3 s steerable whirlwind: the more Rage, the harder it hits.", rageCost = 30),
  STUFFING_ROAR("Stuffing Roar", "❂", SkillSlot.SKILL_2, 12f, 0, "Roar that drags nearby foes in, stitches on a thick Patchwork shield and bristles with Thorns for 6 s."),
  BELLY_FLOP_LEAP("Belly-Flop Leap", "⤼", SkillSlot.DASH, 4f, 0, "Untouchable leap over foes that lands with a stunning belly-flop."),

  // ---- Weasel Skirmisher (Session 21: evasive crit duelist with stacking Venom) ----
  VIPER_SLASH("Viper Slash", "⚚", SkillSlot.ATTACK, 0.4f, 0, "Rapid twin-dirk strikes: crits bite harder, and each strike may leave stacking Venom."),
  FAN_OF_THORNS("Fan of Thorns", "⁂", SkillSlot.SKILL_1, 6f, 14, "A cone of 5 poisoned briar-knives: each applies Venom and slows 30%."),
  SMOKE_AND_CLOAK("Smoke & Cloak", "☁", SkillSlot.SKILL_2, 11f, 20, "Smoke cloud slows nearby foes; +35% Evasion for 3 s, even against bosses, and your next hit is a sure Critical Strike."),
  SHADOW_STEP_LUNGE("Shadow-Step Lunge", "➶", SkillSlot.DASH, 4.5f, 0, "Untouchable dash that slashes every foe in its line, then +25% Evasion for 2 s."),
}

/**
 * The four playable heroes (Session 21 added the Weasel Skirmisher). Base stats are level 1; [hpPerLevel] / [manaPerLevel] / [armourPerLevel]
 * are added each level.
 * [baseDamage] is the unarmed hit of the hero's basic attack before gear.
 */
enum class HeroClass(
  val displayName: String,
  val title: String,
  val defaultName: String,
  val blurb: String,
  val baseStats: Stats,
  val hpPerLevel: Int,
  val manaPerLevel: Int,
  val armourPerLevel: Int,
  val baseDamage: Int,
  val moveSpeed: Float,
  val skills: List<Skill>,
  /** Session 6: multiplier on the passive mana regen (the Warlock's well refills 40% slower). */
  val manaRegenMultiplier: Float = 1f,
  /** Session 6: the Teddy Guardian fights on Stuffing Rage instead of mana. */
  val usesRage: Boolean = false,
) {
  PALADIN(
    displayName = "Ginger Cat Paladin",
    title = "Paladin",
    defaultName = "Sir Marmalade",
    blurb = "Agile holy duelist: a fast three-strike slash combo, a lance of judgment and consecrated sanctuary ground.",
    baseStats = Stats(maxHp = 140, maxMana = 60, armour = 18, critChance = 5),
    hpPerLevel = 14,
    manaPerLevel = 4,
    armourPerLevel = 2,
    baseDamage = 9, // Session 5: was 11 (−20% early melee punch)
    moveSpeed = 4.6f, // Session 6: a light-footed duelist (was 4.4)
    skills = listOf(Skill.SUNBEAM_SLASH, Skill.JUDGMENT_LANCE, Skill.SANCTUARY_WARD, Skill.PAW_STEP_DASH),
  ),
  WARLOCK(
    displayName = "Mole Warlock",
    title = "Warlock",
    defaultName = "Pip",
    blurb = "Fragile tunneller of the deep dark: piercing void bolts, hexes and life-draining novas.",
    // Session 5 glass cannon: Max HP 90 → 63 and HP/level 9 → 6 (−30%); survives by kiting and blinking.
    // Session 6: Max Mana 120 → 78 (−35%) and 10 → 7 per level; regen −40% (manaRegenMultiplier).
    baseStats = Stats(maxHp = 63, maxMana = 78, armour = 6, spellPowerPct = 10, critChance = 5),
    hpPerLevel = 6,
    manaPerLevel = 7,
    armourPerLevel = 1,
    baseDamage = 10,
    moveSpeed = 4.2f,
    skills = listOf(Skill.VOID_BOLT, Skill.BRAMBLE_HEX, Skill.SOUL_SIPHON, Skill.BURROW_BLINK),
    manaRegenMultiplier = 0.6f,
  ),
  TEDDY_GUARDIAN(
    displayName = "Teddy Bear Guardian",
    title = "Guardian",
    defaultName = "Bearium",
    blurb = "Stuffing-Rage juggernaut: heavy paw-smashes and blows taken build Rage for a raging cyclone and a thorny roar.",
    // Session 6: no mana at all; Stuffing Rage (0–100) fuels the Cyclone instead.
    baseStats = Stats(maxHp = 165, maxMana = 0, armour = 14, critChance = 4),
    hpPerLevel = 16,
    manaPerLevel = 0,
    armourPerLevel = 2,
    baseDamage = 8, // Session 5: was 10 (−20% early melee punch)
    moveSpeed = 4.3f,
    skills = listOf(Skill.HEAVY_PAW_SMASH, Skill.FLUFF_CYCLONE, Skill.STUFFING_ROAR, Skill.BELLY_FLOP_LEAP),
    usesRage = true,
  ),
  /**
   * Session 21: the Weasel Skirmisher, a glass-blade duelist. Built-in 1.22× attack speed (+22%; 1.35× before
   * Session 22), +12% crit over the usual 5% and 12% innate Evasion, and 1.08× the Paladin's run speed (was 1.15×); paid for with the lowest melee HP and armour.
   */
  WEASEL_SKIRMISHER(
    displayName = "Weasel Skirmisher",
    title = "Skirmisher",
    defaultName = "Whisper",
    blurb = "Evasive twin-dirk duelist in a plum hood: rapid crits, stacking Venom, briar-knife fans and a cloak of woodland smoke.",
    baseStats = Stats(
      maxHp = 110, maxMana = 50, armour = 9, critChance = 5 + SkirmisherTraits.CRIT_BONUS,
      attackSpeedPct = SkirmisherTraits.ATTACK_SPEED_PCT, evasionPct = SkirmisherTraits.EVASION,
    ),
    hpPerLevel = 11,
    manaPerLevel = 4,
    armourPerLevel = 1,
    baseDamage = 8,
    moveSpeed = 4.6f * SkirmisherTraits.MOVE_MULTIPLIER,
    skills = listOf(Skill.VIPER_SLASH, Skill.FAN_OF_THORNS, Skill.SMOKE_AND_CLOAK, Skill.SHADOW_STEP_LUNGE),
  );

  fun skill(slot: SkillSlot): Skill = skills.first { it.slot == slot }

  /** Melee heroes scale basic damage with attack speed; casters with cast speed. */
  val isCaster: Boolean get() = this == WARLOCK

  companion object {
    /** The top of the Teddy Guardian's Stuffing Rage bar. */
    const val MAX_RAGE = 100
    fun fromId(id: String?): HeroClass? = entries.firstOrNull { it.name == id }
  }
}
