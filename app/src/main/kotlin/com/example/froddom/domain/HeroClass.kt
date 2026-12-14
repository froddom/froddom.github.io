package com.example.froddom.domain

/** The four hero abilities bound to the action buttons. */
enum class SkillSlot { ATTACK, SKILL_1, SKILL_2, DASH }

/**
 * A hero ability. [cooldown] is in seconds (the basic attack's cooldown is its attack interval,
 * shortened by attack or cast speed); [manaCost] is spent on use.
 */
enum class Skill(
  val displayName: String,
  val icon: String,
  val slot: SkillSlot,
  val cooldown: Float,
  val manaCost: Int,
  val description: String,
) {
  SUNBEAM_CLEAVE("Sunbeam Cleave", "⚔", SkillSlot.ATTACK, 0.55f, 0, "Wide golden arc that hits every foe in front."),
  CONSECRATED_SLAM("Consecrated Slam", "✸", SkillSlot.SKILL_1, 5f, 20, "Pounds the ground: heavy AoE damage and a 1.5 s stun."),
  AEGIS_OF_PURR("Aegis of Purr", "🛡", SkillSlot.SKILL_2, 12f, 25, "6 s: take 35% less damage and reflect half of every hit."),
  PAW_STEP_DASH("Paw-Step Dash", "»", SkillSlot.DASH, 2.5f, 0, "Nimble dash; untouchable while moving."),

  VOID_BOLT("Void Bolt", "✦", SkillSlot.ATTACK, 0.6f, 0, "Piercing bolt of void that passes through every foe in line."),
  BRAMBLE_HEX("Bramble Hex", "❋", SkillSlot.SKILL_1, 4f, 18, "Thorny rune: slows foes 50% and deals damage over 4 s."),
  SOUL_SIPHON("Soul Siphon", "◎", SkillSlot.SKILL_2, 8f, 30, "Draining nova; heals for 35% of the damage dealt."),
  BURROW_BLINK("Burrow Blink", "↯", SkillSlot.DASH, 3.5f, 0, "Tunnel underground and pop up further ahead."),

  BUTTON_BASH("Button-Bash", "◉", SkillSlot.ATTACK, 0.65f, 0, "Swings a giant button shield: hits the foes in front and knocks them back."),
  FLUFF_CYCLONE("Fluff Cyclone", "🌀", SkillSlot.SKILL_1, 7f, 22, "3 s whirling spin you can steer, shredding everything around you."),
  MENDING_STITCH("Mending Stitch", "✚", SkillSlot.SKILL_2, 10f, 28, "Heals 25% max HP and stitches on a shield that absorbs 30% max HP for 6 s."),
  BELLY_FLOP_LEAP("Belly-Flop Leap", "⤼", SkillSlot.DASH, 4f, 0, "Untouchable leap that lands with a stunning belly-flop."),
}

/**
 * The three playable heroes. Base stats are level 1; [hpPerLevel] / [manaPerLevel] / [armourPerLevel]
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
) {
  PALADIN(
    displayName = "Ginger Cat Paladin",
    title = "Paladin",
    defaultName = "Sir Marmalade",
    blurb = "Sturdy, sun-blessed melee tank: heavy armour, cleaving arcs and a purring shield.",
    baseStats = Stats(maxHp = 140, maxMana = 60, armour = 18, critChance = 5),
    hpPerLevel = 14,
    manaPerLevel = 4,
    armourPerLevel = 2,
    baseDamage = 9, // Session 5: was 11 (−20% early melee punch)
    moveSpeed = 4.4f,
    skills = listOf(Skill.SUNBEAM_CLEAVE, Skill.CONSECRATED_SLAM, Skill.AEGIS_OF_PURR, Skill.PAW_STEP_DASH),
  ),
  WARLOCK(
    displayName = "Mole Warlock",
    title = "Warlock",
    defaultName = "Pip",
    blurb = "Fragile tunneller of the deep dark: piercing void bolts, hexes and life-draining novas.",
    // Session 5 glass cannon: Max HP 90 → 63 and HP/level 9 → 6 (−30%); survives by kiting and blinking.
    baseStats = Stats(maxHp = 63, maxMana = 120, armour = 6, spellPowerPct = 10, critChance = 5),
    hpPerLevel = 6,
    manaPerLevel = 10,
    armourPerLevel = 1,
    baseDamage = 10,
    moveSpeed = 4.2f,
    skills = listOf(Skill.VOID_BOLT, Skill.BRAMBLE_HEX, Skill.SOUL_SIPHON, Skill.BURROW_BLINK),
  ),
  TEDDY_GUARDIAN(
    displayName = "Teddy Bear Guardian",
    title = "Guardian",
    defaultName = "Bearium",
    blurb = "Stitched-together patchwork bruiser: button-bashes, a steerable fluff cyclone and self-mending seams.",
    baseStats = Stats(maxHp = 165, maxMana = 70, armour = 14, critChance = 4),
    hpPerLevel = 16,
    manaPerLevel = 5,
    armourPerLevel = 2,
    baseDamage = 8, // Session 5: was 10 (−20% early melee punch)
    moveSpeed = 4.3f,
    skills = listOf(Skill.BUTTON_BASH, Skill.FLUFF_CYCLONE, Skill.MENDING_STITCH, Skill.BELLY_FLOP_LEAP),
  );

  fun skill(slot: SkillSlot): Skill = skills.first { it.slot == slot }

  /** Melee heroes scale basic damage with attack speed; casters with cast speed. */
  val isCaster: Boolean get() = this == WARLOCK

  companion object {
    fun fromId(id: String?): HeroClass? = entries.firstOrNull { it.name == id }
  }
}
