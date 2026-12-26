package com.example.froddom.sim

import com.example.froddom.domain.Equipment
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.Keystone
import com.example.froddom.domain.PassiveTree
import com.example.froddom.domain.Slot
import com.example.froddom.domain.StatKind
import com.example.froddom.domain.Stats
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.GameEngine
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Session 62: how one of the balance bot's heroes is built: the order its passive points go in ([path]; a Capstone's id once per rank, one id a
 * level; Session 69: the last line of ten is Levels 41-50) and what it looks for in gear.
 *
 * [offense] and [defense] weigh a relative gain in damage and in staying power, so +10 % of either is worth the same at any level; [extras] are
 * the stats this build is after for themselves, in score per point.
 */
class BuildPreset(
  val id: String,
  val name: String,
  val heroClass: HeroClass,
  val keystones: Set<Keystone>,
  path: String,
  val offense: Float,
  val defense: Float,
  val extras: (Stats) -> Float = { 0f },
  /** What this build thinks of a weapon or shield for its kind alone. */
  val taste: (Item) -> Float = { 0f },
  /** Session 63: [taste] in words, for the balance report. */
  val tasteNote: String = "",
  /** Session 67: a fixed order of stats to gear by, in place of [offense] and [defense] (see [ranked]). Empty for a build that weighs what each stat does. */
  val priorities: Map<StatKind, Float> = emptyMap(),
  /**
   * Session 72: the share of the build's damage that waits on a skill's cooldown, which is what Cooldown Reduction speeds up (never the basic attack). Measured over
   * 15 campaigns' boss fights: Bears 0.62 (Fluff Cyclone), Cats 0.32 (Lance and Ward), Weasels 0.18 (Fan of Thorns). It was 0.4 for everyone.
   */
  val cooldownShare: Float = 0f,
) {
  val path: List<String> = path.trim().split(Regex("\\s+"))

  /** Session 72: the sheet is first cut to what the game counts ([counted]). */
  fun score(hero: HeroState, s: Stats): Float = counted(s).let { if (priorities.isNotEmpty()) ranked(hero.level, it) + extras(it) else modelled(hero, it) }

  private fun counted(s: Stats) = s.copy(
    critChance = s.critChance.coerceIn(0, CombatEngine.MAX_CRIT), blockChance = s.blockChance.coerceIn(0, CombatEngine.MAX_BLOCK), damageReductionPct = s.damageReductionPct.coerceIn(0, GameEngine.MAX_DAMAGE_REDUCTION),
    evasionPct = s.evasionPct.coerceIn(0, GameEngine.MAX_EVASION), cooldownReductionPct = s.cooldownReductionPct.coerceIn(0, GameEngine.MAX_COOLDOWN_REDUCTION),
  )

  /**
   * Session 67: every stat counted in middling affixes of the hero's level ([GearAttributes.unit]), times its weight in [priorities], so the order holds at every level.
   * A stat past its cap is worth nothing more.
   */
  private fun ranked(level: Int, s: Stats): Float = priorities.entries.sumOf { (k, w) ->
    // Session 72: the sheet's Armour without what % Armour made of it, which has its own place in the order.
    val v = if (k == StatKind.ARMOUR) (s.armour * 100f / (100f + s.armourPct)).roundToInt() else k.of(s)
    (w * v / GearAttributes.unit(k, level)).toDouble()
  }.toFloat() * RANKED_SCALE

  /** Session 72: what helps no fight only settles a tie between pieces that are otherwise as good. */
  private fun utility(s: Stats): Float = (s.findPct + s.magicFindPct) * 0.0002f + (s.pickupRadiusPct + s.shrineDurationPct) * 0.0001f

  /** Session 72: what a middling Rare affix's worth of [k] adds to the score of a hero whose sheet is [s]. */
  fun worth(hero: HeroState, s: Stats, k: StatKind): Float =
    score(hero, GearAttributes.worn(s, k, GearAttributes.unit(k, hero.level).roundToInt().coerceAtLeast(1))) - score(hero, s)

  private fun modelled(hero: HeroState, s: Stats): Float =
    offense * ln(damage(hero, s).coerceAtLeast(1f)) + defense * ln(endurance(hero, s)) + s.moveSpeedPct * 0.002f + s.lifeOnHit * 0.012f + s.lifeRegen * 0.01f + utility(s) +
      (if (hero.heroClass.usesRage) 0f else MANA_WORTH * ln(s.maxMana.coerceAtLeast(1).toFloat())) + extras(s)

  /**
   * Session 84: how strong [hero] stands, for telling one sheet from another of the same build: the geometric mean of what they deal and what they can take ([damage], [endurance]).
   * Skills, a set's or Unique's power, Life on Hit and level gaps are not in it.
   */
  fun power(hero: HeroState): Float = counted(hero.stats).let { sqrt(damage(hero, it) * endurance(hero, it)) }

  /** Damage a second, as far as the sheet tells. */
  private fun damage(hero: HeroState, s: Stats): Float {
    val caster = hero.heroClass.isCaster
    val power = if (caster) s.spellPowerPct + s.shadowDamagePct else s.damagePct
    val speed = if (caster) s.castSpeedPct else s.attackSpeedPct
    val school = when (hero.heroClass) {
      HeroClass.PALADIN -> s.holyDamagePct * 0.4f
      HeroClass.TEDDY_GUARDIAN -> s.heavyHitPct * 1f
      else -> 0f
    }
    val crit = s.critChance / 100f
    return (hero.heroClass.baseDamage + s.flatDamage) * (1f + (power + school) / 100f) * (1f + speed / 100f) *
      (1f + crit * (CombatEngine.CRIT_MULTIPLIER - 1f)) * (1f - cooldownShare + cooldownShare / (1f - s.cooldownReductionPct / 100f))
  }

  /** Max HP over the share of a middling blow that gets through. */
  private fun endurance(hero: HeroState, s: Stats): Float {
    val blow = CombatEngine.referenceHeroHp(hero.level) * 0.15f
    val taken = (CombatEngine.mitigate(blow, s.armour) / blow) * (1f - s.blockChance / 100f) *
      (1f - s.damageReductionPct / 100f) * (1f - s.evasionPct / 200f) // no help against a boss
    return s.maxHp.coerceAtLeast(1) / taken.coerceAtLeast(0.05f)
  }

  /** Session 75: what [hero] is worth as they stand, sets and all: for weighing several pieces at once. */
  fun total(hero: HeroState): Float = score(hero, hero.stats) + liking(hero.equipment)

  /** What wearing [item] would add, the other hand emptied for it if it must be. A Unique's power is worth a little on its own. */
  fun gain(hero: HeroState, item: Item): Float =
    score(hero, hero.stats + hero.deltaIfEquipped(item)) - score(hero, hero.stats) + liking(hero.equipment.equip(item).first) - liking(hero.equipment)

  private fun liking(e: Equipment): Float = e.items.values.sumOf { (taste(it) + if (it.power != null) 0.08f else 0f).toDouble() }.toFloat()

  companion object {
    /** Slow, hard-hitting weapons, and quick ones. The only true two-hander is the deep caverns' Geode Great-Maul ([Item.twoHanded]). */
    val HEAVY = setOf("Oak Cudgel", "Ironbark Mace", "Heartwood Maul", "Oak-Maul", "Geode Great-Maul")
    val FAST = setOf("Thorn Sword", "Briar Rapier", "Moonsteel Sabre", "Fang-Dirk")

    /** Session 67: brings a middling affix of a top priority to what one is worth to the other builds, so gain()'s thresholds and a Unique's bonus mean the same. */
    private const val RANKED_SCALE = 0.2f

    /** Session 72: only 0 to 2 % of a Cat's or Weasel's boss fight is spent short of mana, so a deeper well (and the 2 % of it that comes back a second) is worth little. */
    private const val MANA_WORTH = 0.02f

    /**
     * Session 67: how a Mole gears: Spell Power, Cast Speed, Crit Chance, Max HP, Max Mana, Armour. A chosen order, not what the damage formula says: Flat Damage
     * is added to a spell's base too, but it comes mostly from mauls and cudgels, which a caster has no business with. Attack Speed does nothing for one.
     */
    val CASTER: Map<StatKind, Float> = linkedMapOf(
      StatKind.SPELL_POWER to 1f, StatKind.SHADOW_DAMAGE to 1f, StatKind.DAMAGE_PCT to 1f, StatKind.CAST_SPEED to 0.92f, StatKind.CRIT to 0.84f, StatKind.MAX_HP to 0.76f, StatKind.MAX_MANA to 0.5f,
      StatKind.ARMOUR to 0.42f, StatKind.FLAT_DAMAGE to 0.36f, StatKind.LIFE_ON_HIT to 0.3f, StatKind.COOLDOWN_REDUCTION to 0.5f, StatKind.DAMAGE_REDUCTION to 0.5f, StatKind.EVASION to 0.3f, StatKind.BLOCK to 0.3f,
      StatKind.MOVE_SPEED to 0.15f, StatKind.LIFE_REGEN to 0.2f, StatKind.MAGIC_FIND to 0.03f, StatKind.FIND to 0.03f, StatKind.PICKUP_RADIUS to 0.015f, StatKind.SHRINE_DURATION to 0.015f,
      StatKind.ARMOUR_PCT to 0.42f,
      // Nothing for a Mole:
      StatKind.ATTACK_SPEED to 0f, StatKind.HOLY_DAMAGE to 0f, StatKind.HEAVY_HIT to 0f,
    )

    private fun shieldBearer(i: Item): Float = if (i.twoHanded) -0.6f else if (i.slot == Slot.OFF_HAND && i.implicit.blockChance > 0) 0.2f else 0f

    val ALL: List<BuildPreset> = listOf(
      // The four Bears to compare side by side: each path is the build itself, then (last line) where its later points go.
      BuildPreset(
        "bear_ironclad_bastion", "Bear Ironclad Bastion", HeroClass.TEDDY_GUARDIAN, setOf(Keystone.IRONCLAD_BASTION, Keystone.IRON_STUFFING),
        "g1 g2 g3 g4 g5 g6 g7 g8 gk mk1 mc2 mc2 mc2 " +
          "v1 v3 v4 v2 v7 v8 v5 v6 s1 s3 s4 s2 s7 mc1 mc1 mc1 pc1 pc1 pc1 s5 s6 s8 h1 h3 h6 h2 " +
          "pc2 pc2 pc2 lc1 lc1 lc1 h4 h7 h5 h8",
        offense = 1f, defense = 1.4f, cooldownShare = 0.62f, extras = { it.moveSpeedPct * 0.004f }, taste = { if (it.twoHanded) 0.35f else if (it.baseName in HEAVY) 0.12f else 0f }, tasteNote = "the two-handed Geode Great-Maul, else a heavy mace or maul",
      ),
      BuildPreset(
        "bear_bloodthirsty_berserker", "Bear Bloodthirsty Berserker", HeroClass.TEDDY_GUARDIAN, setOf(Keystone.BLOODTHIRSTY_VANGUARD),
        "g1 g2 g3 g4 s1 s2 s3 s4 s5 s7 mc1 mk2 mc1 mc1 " +
          "g8 g7 v1 v3 v4 v8 s8 pc2 pc2 pc2 s6 mc2 mc2 mc2 g5 v2 v7 v6 pc1 pc1 pc1 g6 v5 h1 h3 " +
          "lc1 lc1 lc1 h6 h4 h7 h2 h5 h8 lc2",
        offense = 1.4f, defense = 0.8f, cooldownShare = 0.62f, extras = { it.attackSpeedPct * 0.003f + it.critChance * 0.004f + it.lifeOnHit * 0.02f },
        taste = { if (it.twoHanded) -0.4f else if (it.baseName in FAST) 0.15f else 0f }, tasteNote = "a quick sword or dirk (never a two-hander)",
      ),
      BuildPreset(
        "bear_righteous_bulwark", "Bear Righteous Bulwark", HeroClass.TEDDY_GUARDIAN, setOf(Keystone.RIGHTEOUS_BULWARK),
        "g1 g2 g4 v1 v2 v3 v4 v5 v6 v7 v8 vk " +
          "g8 g3 mc2 mc2 mc2 g6 g5 g7 pc1 pc1 pc1 s1 s3 s4 s2 s6 s7 mc1 mc1 mc1 s5 h1 h3 h6 h2 h4 h5 " +
          "s8 pc2 pc2 pc2 lc1 lc1 lc1 h7 h8 lc2",
        offense = 0.9f, defense = 1.2f, cooldownShare = 0.62f, extras = { it.blockChance * 0.015f + it.flatDamage * 0.002f }, taste = ::shieldBearer, tasteNote = "any shield (never a two-hander)",
      ),
      BuildPreset(
        "bear_bulwark_vanguard_hybrid", "Bear Bulwark-Vanguard Hybrid", HeroClass.TEDDY_GUARDIAN, setOf(Keystone.RIGHTEOUS_BULWARK, Keystone.BLOODTHIRSTY_VANGUARD),
        "v1 v2 v3 v4 v5 v6 v7 v8 vk g1 g2 g3 g4 s1 s2 s3 s4 s5 s6 s7 mc1 mk2 mc1 mc1 " +
          "g8 mc2 mc2 mc2 g5 g7 g6 s8 pc2 pc2 pc2 pc1 pc1 pc1 h1 " +
          "lc1 lc1 lc1 h6 h5 h7 h2 h3 h4 h8",
        offense = 1.1f, defense = 1.1f, cooldownShare = 0.62f, extras = { it.blockChance * 0.015f + it.attackSpeedPct * 0.002f + it.lifeOnHit * 0.02f }, taste = ::shieldBearer, tasteNote = "any shield (never a two-hander)",
      ),
      BuildPreset(
        "cat_bulwark", "Cat Righteous Bulwark", HeroClass.PALADIN, setOf(Keystone.RIGHTEOUS_BULWARK),
        "v1 v3 v4 v2 v5 v7 vk v8 g1 g3 g4 g8 v6 mc2 mc2 mc2 g2 g6 pc1 pc1 pc1 g5 g7 s1 s3 s4 s2 s6 s7 s5 mc1 mc1 mc1 h1 h3 h6 h2 h4 h5 " +
          "s8 pc2 pc2 pc2 lc1 lc1 lc1 h7 h8 lc2",
        offense = 1f, defense = 1.2f, cooldownShare = 0.32f, extras = { it.blockChance * 0.012f },
      ),
      BuildPreset(
        "cat_hawk", "Cat Deadeye Hawk", HeroClass.PALADIN, setOf(Keystone.DEADEYE_HAWK),
        "v1 v3 v4 v8 pc1 pc1 pc1 pk1 v6 s1 s2 s4 s6 s3 g1 g3 g4 g8 v2 v7 s8 pc2 pc2 pc2 mc2 mc2 mc2 g2 g5 g7 s7 mc1 mc1 mc1 v5 s5 g6 h1 h3 " +
          "lc1 lc1 lc1 h6 h4 h7 h2 h5 h8 lc2",
        offense = 1.4f, defense = 0.9f, cooldownShare = 0.32f, extras = { it.critChance * 0.006f },
      ),
      BuildPreset(
        "mole_arcanist", "Mole Overcharged Arcanist", HeroClass.WARLOCK, setOf(Keystone.OVERCHARGED_ARCANIST),
        "h1 h2 h4 h8 h3 g1 g3 g4 g8 lc2 lc2 lc2 lk2 h6 v1 v2 v4 v7 g2 g5 g7 mc2 mc2 mc2 v3 s1 s2 s4 s8 h5 h7 lc1 lc1 lc1 v5 g6 s3 s6 s7 " +
          "v8 mc1 mc1 mc1 pc1 pc1 pc1 s5 v6 pc2",
        offense = 1.2f, defense = 1.2f, priorities = CASTER,
      ),
      BuildPreset(
        "mole_conduit", "Mole Lantern Conduit", HeroClass.WARLOCK, setOf(Keystone.LANTERN_CONDUIT),
        "h1 h2 h4 h8 v1 v2 v4 v7 lc1 lc1 lc1 lk1 g1 g3 g4 g8 h3 h6 lc2 lc2 lc2 mc2 mc2 mc2 g2 g5 g7 v5 v3 h7 h5 s1 s2 s4 s8 g6 s3 s6 s7 " +
          "v8 mc1 mc1 mc1 pc1 pc1 pc1 s5 v6 pc2",
        offense = 1.1f, defense = 1.3f, priorities = CASTER, extras = { it.cooldownReductionPct * 0.0045f },
      ),
      BuildPreset(
        "mole_overcharge", "Mole Eldritch Overcharge", HeroClass.WARLOCK, setOf(Keystone.ELDRITCH_OVERCHARGE),
        "h1 h2 h4 h8 hk h3 g1 g3 g4 g8 h6 h5 v1 v2 v4 v7 lc2 lc2 lc2 h7 g2 g5 g7 mc2 mc2 mc2 lc1 lc1 lc1 v5 v3 s1 s2 s4 s8 g6 s3 s6 s7 " +
          "v8 mc1 mc1 mc1 pc1 pc1 pc1 s5 v6 pc2",
        offense = 1.2f, defense = 1.1f, priorities = CASTER, extras = { it.maxMana * 0.0002f },
      ),
      BuildPreset(
        "weasel_shadow", "Weasel Shadow-Step", HeroClass.WEASEL_SKIRMISHER, setOf(Keystone.SHADOW_STEP_SKIRMISHER),
        "s1 s3 s4 s8 g1 g3 g4 g8 pc2 pc2 pc2 pk2 v1 v3 v4 v8 s2 s7 mc1 mc1 mc1 mc2 mc2 mc2 g2 g5 g7 s6 v6 v2 v7 pc1 pc1 pc1 v5 s5 g6 h1 h3 " +
          "lc1 lc1 lc1 h6 h4 h7 h2 h5 h8 lc2",
        // The lunge's +25 % window is up two thirds of the time, and all of it at 33 % Cooldown Reduction: another 0.17 on top of the Weasel's 0.18.
        offense = 1.2f, defense = 1f, cooldownShare = 0.35f, extras = { it.evasionPct * 0.006f },
      ),
      BuildPreset(
        "weasel_hawk", "Weasel Deadeye Hawk", HeroClass.WEASEL_SKIRMISHER, setOf(Keystone.DEADEYE_HAWK),
        "s1 s2 s4 s3 v1 v3 v4 v8 pc1 pc1 pc1 pk1 s6 v6 g1 g3 g4 g8 s8 pc2 pc2 pc2 mc2 mc2 mc2 s7 mc1 mc1 mc1 g2 g5 g7 v2 v7 v5 s5 g6 h1 h3 " +
          "lc1 lc1 lc1 h6 h4 h7 h2 h5 h8 lc2",
        offense = 1.4f, defense = 0.9f, cooldownShare = 0.18f, extras = { it.critChance * 0.006f },
      ),
      BuildPreset(
        "weasel_scavenger", "Weasel Swift Scavenger", HeroClass.WEASEL_SKIRMISHER, setOf(Keystone.SWIFT_SCAVENGER),
        "s1 s3 s4 s8 sk g1 g3 g4 g8 v1 v3 v4 v8 s2 s7 mc1 mc1 mc1 mc2 mc2 mc2 pc2 pc2 pc2 g2 g5 g7 s6 v6 v2 v7 pc1 pc1 pc1 v5 s5 g6 h1 h3 " +
          "lc1 lc1 lc1 h6 h4 h7 h2 h5 h8 lc2",
        offense = 1.2f, defense = 1f, cooldownShare = 0.18f, extras = { (it.magicFindPct + it.findPct) * 0.002f },
      ),
    )

    /** Presets whose id or name holds every word of [query] ("bear", "vanguard", "Bear Iron"...), or all of them. */
    fun matching(query: String?): List<BuildPreset> {
      if (query.isNullOrBlank() || query == "all") return ALL
      ALL.firstOrNull { it.id == query }?.let { return listOf(it) }
      val words = query.lowercase().split(Regex("[\\s,_-]+")).filter { it.isNotEmpty() }
      return ALL.filter { p -> words.all { it in p.name.lowercase() || it in p.id } }
    }
  }
}
