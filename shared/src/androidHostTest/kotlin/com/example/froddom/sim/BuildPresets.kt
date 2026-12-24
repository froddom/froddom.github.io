package com.example.froddom.sim

import com.example.froddom.domain.AffixType
import com.example.froddom.domain.Equipment
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.Keystone
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.PassiveTree
import com.example.froddom.domain.Slot
import com.example.froddom.domain.StatKind
import com.example.froddom.domain.Stats
import com.example.froddom.engine.CombatEngine
import kotlin.math.ln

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
) {
  val path: List<String> = path.trim().split(Regex("\\s+"))

  fun score(hero: HeroState, s: Stats): Float = if (priorities.isNotEmpty()) ranked(hero.level, s) + extras(s) else modelled(hero, s)

  /**
   * Session 67: every stat counted in middling affixes of the hero's level ([unit]), times its weight in [priorities], so the order holds at every level.
   * A stat past its cap is worth nothing more.
   */
  private fun ranked(level: Int, s: Stats): Float = priorities.entries.sumOf { (k, w) ->
    val v = k.of(s)
    (w * (if (k == StatKind.CRIT) v.coerceIn(0, CombatEngine.MAX_CRIT) else v) / unit(k, level)).toDouble()
  }.toFloat() * RANKED_SCALE

  private fun modelled(hero: HeroState, s: Stats): Float {
    val caster = hero.heroClass.isCaster
    val power = if (caster) s.spellPowerPct + s.shadowDamagePct else s.damagePct
    val speed = if (caster) s.castSpeedPct else s.attackSpeedPct
    val school = when (hero.heroClass) {
      HeroClass.PALADIN -> s.holyDamagePct * 0.4f
      HeroClass.TEDDY_GUARDIAN -> s.heavyHitPct * 1f
      else -> 0f
    }
    val crit = s.critChance.coerceIn(0, 100) / 100f
    val dps = (hero.heroClass.baseDamage + s.flatDamage) * (1f + (power + school) / 100f) * (1f + speed / 100f) *
      (1f + crit * (CombatEngine.CRIT_MULTIPLIER - 1f)) * (1f + s.cooldownReductionPct / 250f)
    val blow = CombatEngine.referenceHeroHp(hero.level) * 0.15f
    val taken = (CombatEngine.mitigate(blow, s.armour) / blow) * (1f - s.blockChance.coerceIn(0, CombatEngine.MAX_BLOCK) / 100f) *
      (1f - s.damageReductionPct.coerceIn(0, 60) / 100f) * (1f - s.evasionPct.coerceIn(0, 60) / 200f)
    val ehp = s.maxHp.coerceAtLeast(1) / taken.coerceAtLeast(0.05f)
    return offense * ln(dps.coerceAtLeast(1f)) + defense * ln(ehp) + s.moveSpeedPct * 0.002f + s.lifeOnHit * 0.012f + s.lifeRegen * 0.01f + extras(s)
  }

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

    /** The affix a stat is measured by. Shadow and plain Damage work on the Mole's spells just as Spell Power does. */
    private val MEASURE = mapOf(
      StatKind.SPELL_POWER to AffixType.SPELL_POWER, StatKind.SHADOW_DAMAGE to AffixType.SPELL_POWER, StatKind.DAMAGE_PCT to AffixType.SPELL_POWER, StatKind.CAST_SPEED to AffixType.CAST_SPEED,
      StatKind.CRIT to AffixType.CRIT_CHANCE, StatKind.MAX_HP to AffixType.MAX_HP, StatKind.MAX_MANA to AffixType.MAX_MANA, StatKind.ARMOUR to AffixType.ARMOUR,
      StatKind.LIFE_ON_HIT to AffixType.LIFE_ON_HIT, StatKind.FLAT_DAMAGE to AffixType.FLAT_DAMAGE, StatKind.MOVE_SPEED to AffixType.MOVE_SPEED,
      StatKind.COOLDOWN_REDUCTION to AffixType.COOLDOWN_REDUCTION, StatKind.DAMAGE_REDUCTION to AffixType.DAMAGE_REDUCTION, StatKind.EVASION to AffixType.DAMAGE_REDUCTION, StatKind.BLOCK to AffixType.CRIT_CHANCE,
    )

    /** How much of [k] one middling Rare affix gives at [level]. */
    private fun unit(k: StatKind, level: Int): Float = MEASURE.getValue(k).let { LootGenerator.affixMid(it, level) * LootGenerator.AFFIX_SCALE * LootGenerator.coreAffixScale(it, level) }

    /**
     * Session 67: how a Mole gears: Spell Power, Cast Speed, Crit Chance, Max HP, Max Mana, Armour. A chosen order, not what the damage formula says: Flat Damage
     * is added to a spell's base too, but it comes mostly from mauls and cudgels, which a caster has no business with. Attack Speed does nothing for one.
     */
    val CASTER: Map<StatKind, Float> = linkedMapOf(
      StatKind.SPELL_POWER to 1f, StatKind.SHADOW_DAMAGE to 1f, StatKind.DAMAGE_PCT to 1f, StatKind.CAST_SPEED to 0.92f, StatKind.CRIT to 0.84f, StatKind.MAX_HP to 0.76f, StatKind.MAX_MANA to 0.5f,
      StatKind.ARMOUR to 0.42f, StatKind.FLAT_DAMAGE to 0.36f, StatKind.LIFE_ON_HIT to 0.3f, StatKind.COOLDOWN_REDUCTION to 0.5f, StatKind.DAMAGE_REDUCTION to 0.5f, StatKind.EVASION to 0.3f, StatKind.BLOCK to 0.3f,
      StatKind.MOVE_SPEED to 0.15f,
    )

    private fun shieldBearer(i: Item): Float = if (i.twoHanded) -0.6f else if (i.slot == Slot.OFF_HAND && i.implicit.blockChance > 0) 0.2f else 0f

    val ALL: List<BuildPreset> = listOf(
      // The four Bears to compare side by side: each path is the build itself, then (last line) where its later points go.
      BuildPreset(
        "bear_ironclad_bastion", "Bear Ironclad Bastion", HeroClass.TEDDY_GUARDIAN, setOf(Keystone.IRONCLAD_BASTION, Keystone.IRON_STUFFING),
        "g1 g2 g3 g4 g5 g6 g7 g8 gk mk1 mc2 mc2 mc2 " +
          "v1 v3 v4 v2 v7 v8 v5 v6 s1 s3 s4 s2 s7 mc1 mc1 mc1 pc1 pc1 pc1 s5 s6 s8 h1 h3 h6 h2 " +
          "pc2 pc2 pc2 lc1 lc1 lc1 h4 h7 h5 h8",
        offense = 1f, defense = 1.4f, extras = { it.moveSpeedPct * 0.004f }, taste = { if (it.twoHanded) 0.35f else if (it.baseName in HEAVY) 0.12f else 0f }, tasteNote = "the two-handed Geode Great-Maul, else a heavy mace or maul",
      ),
      BuildPreset(
        "bear_bloodthirsty_berserker", "Bear Bloodthirsty Berserker", HeroClass.TEDDY_GUARDIAN, setOf(Keystone.BLOODTHIRSTY_VANGUARD),
        "g1 g2 g3 g4 s1 s2 s3 s4 s5 s7 mc1 mk2 mc1 mc1 " +
          "g8 g7 v1 v3 v4 v8 s8 pc2 pc2 pc2 s6 mc2 mc2 mc2 g5 v2 v7 v6 pc1 pc1 pc1 g6 v5 h1 h3 " +
          "lc1 lc1 lc1 h6 h4 h7 h2 h5 h8 lc2",
        offense = 1.4f, defense = 0.8f, extras = { it.attackSpeedPct * 0.003f + it.critChance * 0.004f + it.lifeOnHit * 0.02f },
        taste = { if (it.twoHanded) -0.4f else if (it.baseName in FAST) 0.15f else 0f }, tasteNote = "a quick sword or dirk (never a two-hander)",
      ),
      BuildPreset(
        "bear_righteous_bulwark", "Bear Righteous Bulwark", HeroClass.TEDDY_GUARDIAN, setOf(Keystone.RIGHTEOUS_BULWARK),
        "g1 g2 g4 v1 v2 v3 v4 v5 v6 v7 v8 vk " +
          "g8 g3 mc2 mc2 mc2 g6 g5 g7 pc1 pc1 pc1 s1 s3 s4 s2 s6 s7 mc1 mc1 mc1 s5 h1 h3 h6 h2 h4 h5 " +
          "s8 pc2 pc2 pc2 lc1 lc1 lc1 h7 h8 lc2",
        offense = 0.9f, defense = 1.2f, extras = { it.blockChance * 0.015f + it.flatDamage * 0.002f }, taste = ::shieldBearer, tasteNote = "any shield (never a two-hander)",
      ),
      BuildPreset(
        "bear_bulwark_vanguard_hybrid", "Bear Bulwark-Vanguard Hybrid", HeroClass.TEDDY_GUARDIAN, setOf(Keystone.RIGHTEOUS_BULWARK, Keystone.BLOODTHIRSTY_VANGUARD),
        "v1 v2 v3 v4 v5 v6 v7 v8 vk g1 g2 g3 g4 s1 s2 s3 s4 s5 s6 s7 mc1 mk2 mc1 mc1 " +
          "g8 mc2 mc2 mc2 g5 g7 g6 s8 pc2 pc2 pc2 pc1 pc1 pc1 h1 " +
          "lc1 lc1 lc1 h6 h5 h7 h2 h3 h4 h8",
        offense = 1.1f, defense = 1.1f, extras = { it.blockChance * 0.015f + it.attackSpeedPct * 0.002f + it.lifeOnHit * 0.02f }, taste = ::shieldBearer, tasteNote = "any shield (never a two-hander)",
      ),
      BuildPreset(
        "cat_bulwark", "Cat Righteous Bulwark", HeroClass.PALADIN, setOf(Keystone.RIGHTEOUS_BULWARK),
        "v1 v3 v4 v2 v5 v7 vk v8 g1 g3 g4 g8 v6 mc2 mc2 mc2 g2 g6 pc1 pc1 pc1 g5 g7 s1 s3 s4 s2 s6 s7 s5 mc1 mc1 mc1 h1 h3 h6 h2 h4 h5 " +
          "s8 pc2 pc2 pc2 lc1 lc1 lc1 h7 h8 lc2",
        offense = 1f, defense = 1.2f, extras = { it.blockChance * 0.012f },
      ),
      BuildPreset(
        "cat_hawk", "Cat Deadeye Hawk", HeroClass.PALADIN, setOf(Keystone.DEADEYE_HAWK),
        "v1 v3 v4 v8 pc1 pc1 pc1 pk1 v6 s1 s2 s4 s6 s3 g1 g3 g4 g8 v2 v7 s8 pc2 pc2 pc2 mc2 mc2 mc2 g2 g5 g7 s7 mc1 mc1 mc1 v5 s5 g6 h1 h3 " +
          "lc1 lc1 lc1 h6 h4 h7 h2 h5 h8 lc2",
        offense = 1.4f, defense = 0.9f, extras = { it.critChance * 0.006f },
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
        offense = 1.1f, defense = 1.3f, priorities = CASTER, extras = { it.cooldownReductionPct * 0.006f },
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
        offense = 1.2f, defense = 1f, extras = { it.evasionPct * 0.006f },
      ),
      BuildPreset(
        "weasel_hawk", "Weasel Deadeye Hawk", HeroClass.WEASEL_SKIRMISHER, setOf(Keystone.DEADEYE_HAWK),
        "s1 s2 s4 s3 v1 v3 v4 v8 pc1 pc1 pc1 pk1 s6 v6 g1 g3 g4 g8 s8 pc2 pc2 pc2 mc2 mc2 mc2 s7 mc1 mc1 mc1 g2 g5 g7 v2 v7 v5 s5 g6 h1 h3 " +
          "lc1 lc1 lc1 h6 h4 h7 h2 h5 h8 lc2",
        offense = 1.4f, defense = 0.9f, extras = { it.critChance * 0.006f },
      ),
      BuildPreset(
        "weasel_scavenger", "Weasel Swift Scavenger", HeroClass.WEASEL_SKIRMISHER, setOf(Keystone.SWIFT_SCAVENGER),
        "s1 s3 s4 s8 sk g1 g3 g4 g8 v1 v3 v4 v8 s2 s7 mc1 mc1 mc1 mc2 mc2 mc2 pc2 pc2 pc2 g2 g5 g7 s6 v6 v2 v7 pc1 pc1 pc1 v5 s5 g6 h1 h3 " +
          "lc1 lc1 lc1 h6 h4 h7 h2 h5 h8 lc2",
        offense = 1.2f, defense = 1f, extras = { (it.magicFindPct + it.findPct) * 0.002f },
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
