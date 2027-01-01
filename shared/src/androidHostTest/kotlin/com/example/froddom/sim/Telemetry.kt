package com.example.froddom.sim

import com.example.froddom.domain.CritOverflow
import com.example.froddom.domain.ActTab
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.Keystone
import com.example.froddom.domain.Skill
import com.example.froddom.domain.SkillSlot
import com.example.froddom.domain.Slot
import com.example.froddom.domain.StatKind
import com.example.froddom.domain.Stats
import com.example.froddom.domain.UniqueMight
import com.example.froddom.domain.UniquePower
import com.example.froddom.engine.Blow
import com.example.froddom.engine.BlowEnd
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.CombatLog
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.HazardKind
import com.example.froddom.engine.Origin
import com.example.froddom.engine.AttackKind
import com.example.froddom.engine.EnemyType

/** Session 63: everything one skill did and cost, summed over some fights. The four times say what its button was up to. */
class SkillUse {
  var casts = 0
  var mana = 0f
  var rage = 0f
  var damage = 0f
  /** The part of [damage] that its Venom did. */
  var venom = 0f
  var healed = 0f
  var overheal = 0f
  /** Life on Hit that its blows brought in. */
  var onHit = 0f
  var hpCost = 0f
  var absorbed = 0f
  /** Blows it dodged or evaded, and the health they would have cost after armour. */
  var dodges = 0
  var prevented = 0f
  var restored = 0f
  /** Before armour; part of whichever hit it went into, so never added to [damage]. */
  var sureCrit = 0f
  /** The caster's Max HP and mana regeneration, summed over the casts. */
  var maxHpSum = 0f
  var regenSum = 0f
  var onCooldown = 0f
  /** Ready, but the mana or Rage for it isn't there. */
  var starved = 0f
  /** Ready and affordable, and not pressed: the bot had no use for it. */
  var held = 0f

  val seconds: Float get() = onCooldown + starved + held

  fun add(o: SkillUse) {
    casts += o.casts; mana += o.mana; rage += o.rage; damage += o.damage; venom += o.venom; healed += o.healed; overheal += o.overheal; onHit += o.onHit
    hpCost += o.hpCost; absorbed += o.absorbed; dodges += o.dodges; prevented += o.prevented; restored += o.restored; sureCrit += o.sureCrit
    maxHpSum += o.maxHpSum; regenSum += o.regenSum; onCooldown += o.onCooldown; starved += o.starved; held += o.held
  }
}

/** Session 63: a stretch of fighting: each skill's part in it, and what no skill can claim ([Origin]). */
class Tally {
  val skills = HashMap<Skill, SkillUse>()
  val otherDamage = HashMap<String, Float>()
  val otherHealing = HashMap<String, Float>()
  var seconds = 0f
  /** Seconds each of the hero's [Playstyles.WINDOWS] was open, and seconds fought with its Keystone taken. */
  val windows = HashMap<Keystone, Float>()
  val windowTime = HashMap<Keystone, Float>()

  fun of(s: Skill) = skills.getOrPut(s) { SkillUse() }
  val damage: Float get() = skills.values.map { it.damage }.sum() + otherDamage.values.sum()

  fun add(o: Tally) {
    for ((s, u) in o.skills) of(s).add(u)
    for ((k, v) in o.otherDamage) otherDamage.merge(k, v, Float::plus)
    for ((k, v) in o.otherHealing) otherHealing.merge(k, v, Float::plus)
    for ((k, v) in o.windows) windows.merge(k, v, Float::plus)
    for ((k, v) in o.windowTime) windowTime.merge(k, v, Float::plus)
    seconds += o.seconds
  }
}

/** Session 63: one attempt at a boss, as far as it matters for why it was lost. */
class FightLog(val boss: SimBoss, val attempt: Int, val heroLevel: Int, val bossLevel: Int, val maxHp: Float) {
  var won = false
  var timedOut = false
  /** The hero fell to what stands before the boss, never having met it. */
  var onTheWay = false
  var seconds = 0f
  /** The share of the boss's health still there at the end. */
  var bossLeft = 1f
  /** Health lost to each cause, and how often each blow came, was blocked, dodged or evaded. */
  val taken = HashMap<String, Float>()
  var blows = 0
  var blocked = 0
  var dodged = 0
  var mechanics = 0f
  var healed = 0f
  var flasks = 0
  /** Seconds in which a skill was ready but there was no mana for it. */
  var starved = 0f
  /** What struck the last blow, what it cost, and the health lost in the last [BURST] seconds. */
  var killer = ""
  var killerFrom = ""
  var lastBlow = 0f
  var burst = 0f
  /** Session 71: the most health a single blow cost, and whether one ever felled the hero from (nearly) full health. */
  var biggest = 0f
  var oneShot = false
  private val recent = ArrayDeque<Pair<Float, Float>>()

  val total: Float get() = taken.values.sum()

  internal fun hit(b: Blow, now: Float) {
    blows++
    if (b.end == BlowEnd.BLOCKED) blocked++
    if (b.end == BlowEnd.DODGED || b.end == BlowEnd.EVADED) dodged++
    if (b.taken <= 0f) return
    taken.merge(b.cause, b.taken, Float::plus)
    if (isMechanic(b)) mechanics += b.taken
    biggest = maxOf(biggest, b.taken)
    if (b.taken >= maxHp * 0.95f) oneShot = true
    recent += now to b.taken
    while (recent.first().first < now - BURST) recent.removeFirst()
    burst = recent.map { it.second }.sum()
    killer = b.cause
    killerFrom = b.source?.type?.displayName.orEmpty()
    lastBlow = b.taken
  }

  companion object {
    const val BURST = 2f
    private val HAZARDS = HazardKind.entries.map { it.name }.toSet() + "WALL_SLAM" + Origin.TEMPEST
    private val PLAIN = setOf(AttackKind.BITE, AttackKind.SLASH, AttackKind.WISP, AttackKind.GORE, AttackKind.SPIT, AttackKind.STONE_SWIPE).map { it.name }.toSet()

    /** A telegraphed attack or ground hazard, that good footwork avoids; anything else is ordinary blows and bolts. */
    fun isMechanic(b: Blow): Boolean {
      if (b.cause in HAZARDS) return true
      if (b.cause == Origin.CLOSE_BLOW) return false // Session 71
      if (b.cause.endsWith("_BOLT") && b.cause != AttackKind.ARBALEST_BOLT.name || b.cause in PLAIN) return false
      return b.source?.type?.let { it.isBoss || it == EnemyType.KRAG } == true
    }
  }
}

/**
 * Session 64: one engagement away from the bosses: the hero is set down beside a creature and fights until it and whoever joined in are dead. What it
 * took says whether ordinary map clearing is still a fight: [seconds], blows ([taken] and [soaked] health), casts, and how much of it one cast did.
 */
class PackLog(val act: ActTab, val heroLevel: Int, val maxHp: Float) {
  /** A champion or a named creature was in it. */
  var elite = false
  var seconds = 0f
  var died = false
  /** Session 90: what struck last, and from whom. */
  var killer = ""
  var cleared = false
  var taken = 0f
  var soaked = 0f
  /** Basic attacks, and casts of the two skills. */
  var attacks = 0
  var casts = 0
  val foes = HashSet<Int>()
  val slain = HashSet<Int>()
  /** Felled from (nearly) full health by a single cast of one of [INSTANT]. */
  val oneShot = HashSet<Int>()
  /** The most creatures a single cast felled that way. */
  var bestCast = 0
  private var strike: Skill? = null
  private val struck = HashMap<Int, Float>()
  private var felled = 0

  val takenShare: Float get() = taken / maxHp
  /** A real pack, wiped out by one press of a button. */
  val wiped: Boolean get() = slain.size >= PACK && bestCast >= slain.size

  internal fun cast(s: Skill) {
    if (s.slot == SkillSlot.ATTACK) attacks++ else if (s.slot != SkillSlot.DASH) casts++
    if (s in INSTANT) { strike = s; struck.clear(); felled = 0 }
  }

  internal fun dealt(origin: String, e: Enemy, amount: Float) {
    if (e.damage <= 0f) return // a totem fights nobody
    foes += e.id
    if (e.isChampion || e.isElite) elite = true
    val mine = origin == strike?.name
    if (mine) struck.merge(e.id, amount, Float::plus)
    if (e.hp > 0f || !slain.add(e.id)) return
    if (mine && struck.getValue(e.id) >= e.maxHp * WHOLE) { oneShot += e.id; felled++; bestCast = maxOf(bestCast, felled) }
  }

  companion object {
    /** The skills that land all at once. Hex, Ward, Roar and Cyclone work over seconds. */
    val INSTANT = setOf(Skill.FAN_OF_THORNS, Skill.JUDGMENT_LANCE, Skill.SOUL_SIPHON)
    const val WHOLE = 0.95f
    const val PACK = 3
  }
}

/** Session 63: a hero's whole stat sheet as it first stands before a boss. [values] keeps [KEYS]' order. */
class StatSheet(val boss: SimBoss, val values: Map<String, Float>, val weapon: String, /** What a middling Rare affix's worth of each [StatKind] adds to the build's gear score. */ val affixWorth: Map<String, Float>) {
  companion object {
    val KEYS = listOf(
      "level", "maxHp", "maxMana", "manaRegen", "weaponDamage", "flatDamage", "damagePct", "spellPowerPct", "schoolPct", "attackSpeedPct", "castSpeedPct", "attacksPerSecond",
      "critChance", "critMultiplier", "armour", "armourReductionPct", "damageReductionPct", "blockChance", "evasion", "lifeOnHit", "lifeRegen", "moveSpeedPct", "tilesPerSecond", "cooldownReductionPct",
    )

    fun of(boss: SimBoss, g: GameEngine, preset: BuildPreset): StatSheet {
      val s = g.stats
      val hero = g.hero
      val c = hero.heroClass
      val weapon = hero.equipment[Slot.MAIN_HAND]
      val steel = weapon?.implicit?.scaledPct(weapon.temperPct)?.flatDamage ?: 0
      val basic = c.skill(SkillSlot.ATTACK)
      val signet = if (UniquePower.CROWN_SHATTER in hero.equipment.powerLevels) UniqueMight.signetCritPct(hero.equipment.powerLevels.getValue(UniquePower.CROWN_SHATTER)) / 100f else 0f
      val crit = ((if (basic == Skill.VIPER_SLASH) GameEngine.VIPER_CRIT_MULTIPLIER else CombatEngine.CRIT_MULTIPLIER) + signet + CritOverflow.damagePct(s.critChance) / 100f) * (if (hero.has(Keystone.DEADEYE_HAWK)) Keystone.HAWK_CRIT else 1f)
      val blow = CombatEngine.typicalHit(hero.level)
      val v = listOf(
        hero.level, s.maxHp, s.maxMana, if (c.usesRage) 0f else g.manaRegenPerSecond(), c.baseDamage + steel, s.flatDamage - steel, s.damagePct, s.spellPowerPct,
        s.holyDamagePct + s.shadowDamagePct + s.heavyHitPct, s.attackSpeedPct, s.castSpeedPct,
        1f / CombatEngine.attackInterval(basic.cooldown, if (c.isCaster) s.castSpeedPct else s.attackSpeedPct),
        s.critChance.coerceIn(0, CombatEngine.MAX_CRIT), crit, s.armour, (1f - CombatEngine.mitigate(blow, s.armour) / blow) * 100f,
        s.damageReductionPct.coerceAtMost(GameEngine.MAX_DAMAGE_REDUCTION), s.blockChance.coerceAtMost(CombatEngine.MAX_BLOCK), s.evasionPct.coerceIn(0, GameEngine.MAX_EVASION),
        s.lifeOnHit, s.lifeRegen, s.moveSpeedPct, CombatEngine.moveSpeed(c.moveSpeed, s.moveSpeedPct), s.cooldownReductionPct.coerceAtMost(GameEngine.MAX_COOLDOWN_REDUCTION),
      ).map { it.toFloat() }
      // Session 67: a set order is told as it stands, not as this hero has filled it (their Crit Chance may be near its cap).
      val from = if (preset.priorities.isEmpty()) s else Stats.ZERO
      // Session 72: every attribute there is, also those no random affix rolls. % Armour needs Armour to work on, and % Max HP life.
      val worth = StatKind.entries.associate { it.name to preset.worth(hero, if (it == StatKind.ARMOUR_PCT || it == StatKind.MAX_HP_PCT) s else from, it) }
      return StatSheet(boss, KEYS.zip(v).toMap(), weapon?.baseName.orEmpty().ifEmpty { "none" }, worth)
    }
  }
}

/**
 * Session 63: the balance bot's notes on one campaign. It hears every blow, cast and heal from the engine ([CombatLog]) and files them under the boss
 * being fought ([bosses]) or under the packs ([packs]). Fights the bot is given help in ([mute]) are not written down.
 */
class CampaignLog(private val g: GameEngine) : CombatLog {
  val bosses = LinkedHashMap<SimBoss, Tally>()
  val packs = Tally()
  val fights = ArrayList<FightLog>()
  /** Session 64: every pack fought without help. */
  val engagements = ArrayList<PackLog>()
  private var pack: PackLog? = null
  val sheets = ArrayList<StatSheet>()
  var mute = false
  /** Session 78: every flask drunk since the start, [mute] or not. */
  var flasks = 0
    private set
  private var fight: FightLog? = null
  private var tally = packs
  /** Whose Venom is in each creature: the stacks each skill has put on since it was last clean. */
  private val poison = HashMap<Int, HashMap<String, Int>>()
  private val skills = g.hero.heroClass.skills
  private val dash = g.hero.heroClass.skill(SkillSlot.DASH)

  fun begin(boss: SimBoss, attempt: Int, level: Int) {
    if (mute) return
    fight = FightLog(boss, attempt, g.hero.level, level, g.stats.maxHp.toFloat()).also { fights += it }
    tally = bosses.getOrPut(boss) { Tally() }
  }

  fun end(won: Boolean, seconds: Float, bossLeft: Float, onTheWay: Boolean = false) {
    fight?.let {
      it.won = won; it.seconds = seconds; it.bossLeft = if (won) 0f else bossLeft.coerceIn(0f, 1f)
      it.onTheWay = onTheWay
      it.timedOut = !won && !g.heroDead
    }
    fight = null
    tally = packs
  }

  fun beginPack(act: ActTab) { pack = if (mute) null else PackLog(act, g.hero.level, g.stats.maxHp.toFloat()) }

  fun endPack(seconds: Float, cleared: Boolean) {
    pack?.let { it.seconds = seconds; it.died = g.heroDead; it.cleared = cleared && !g.heroDead; if (it.foes.isNotEmpty()) engagements += it }
    pack = null
  }

  fun sheet(boss: SimBoss, preset: BuildPreset) { sheets += StatSheet.of(boss, g, preset) }

  /** Once a frame while fighting: what each skill's button is doing. */
  fun sample(dt: Float) {
    if (mute || g.heroDead) return
    tally.seconds += dt
    var short = false
    for (s in skills) {
      val u = tally.of(s)
      val broke = g.mana < g.manaCost(s) || g.rage < s.rageCost
      if (g.cooldownFraction(s.slot) > 0f) u.onCooldown += dt else if (broke) { u.starved += dt; short = short || s.manaCost > 0 } else u.held += dt
    }
    for (k in Playstyles.WINDOWS.keys) if (g.hero.has(k)) {
      val open = when (k) {
        Keystone.SHADOW_STEP_SKIRMISHER -> g.stepTimer > 0f
        Keystone.ELDRITCH_OVERCHARGE -> g.mana > g.stats.maxMana / 2f
        else -> g.hp < g.stats.maxHp / 2f
      }
      tally.windows.merge(k, if (open) dt else 0f, Float::plus)
      tally.windowTime.merge(k, dt, Float::plus)
    }
    if (short) fight?.let { it.starved += dt }
  }

  private fun skill(origin: String): SkillUse? = NAMED[origin]?.let { tally.of(it) }

  override fun cast(skill: Skill, mana: Float, rage: Float) {
    if (mute) return
    pack?.cast(skill)
    val u = tally.of(skill)
    u.casts++; u.mana += mana; u.rage += rage
    u.maxHpSum += g.stats.maxHp; u.regenSum += g.manaRegenPerSecond()
  }

  override fun dealt(origin: String, e: Enemy, amount: Float, crit: Boolean) {
    if (mute) return
    pack?.dealt(origin, e, amount)
    if (origin == Origin.VENOM) {
      val by = poison[e.id].orEmpty()
      val all = by.values.sum()
      if (all > 0) {
        for ((o, n) in by) (amount * n / all).let { part -> skill(o)?.let { it.damage += part; it.venom += part } ?: tally.otherDamage.merge(o, part, Float::plus) }
        return
      }
    }
    skill(origin)?.let { it.damage += amount } ?: tally.otherDamage.merge(origin, amount, Float::plus)
  }

  override fun venom(origin: String, e: Enemy) {
    val by = poison.getOrPut(e.id) { HashMap() }
    if (e.venomStacks == 0) by.clear()
    by.merge(origin, 1, Int::plus)
  }

  override fun healed(origin: String, amount: Float, wasted: Float, onHit: Boolean) {
    if (origin == Origin.FLASK) flasks++
    if (mute) return
    fight?.let { it.healed += amount; if (origin == Origin.FLASK) it.flasks++ }
    val u = skill(origin)
    if (u == null) tally.otherHealing.merge(origin, amount, Float::plus) else if (onHit) u.onHit += amount else { u.healed += amount; u.overheal += wasted }
  }

  override fun restored(origin: String, amount: Float) { if (!mute) skill(origin)?.let { it.restored += amount } }
  override fun burned(origin: String, amount: Float) { if (!mute) skill(origin)?.let { it.hpCost += amount } }
  override fun sureCrit(amount: Float) { if (!mute) tally.of(Skill.SMOKE_AND_CLOAK).sureCrit += amount }

  override fun blow(b: Blow) {
    if (mute) return
    fight?.hit(b, g.time)
    pack?.let { it.taken += b.taken; it.soaked += b.absorbed; if (b.taken > 0f) it.killer = "${b.source?.type?.displayName ?: "?"} ${b.cause}" }
    // The Guardian's Patchwork, or (Session 64) the Mole's Blood-Ward.
    if (b.absorbed > 0f) tally.of(if (g.hero.heroClass == HeroClass.WARLOCK) Skill.SOUL_SIPHON else Skill.STUFFING_ROAR).absorbed += b.absorbed
    val saved = CombatEngine.mitigate(b.raw, g.stats.armour)
    if (b.end == BlowEnd.DODGED) tally.of(dash).let { it.dodges++; it.prevented += saved }
    if (b.end == BlowEnd.EVADED) {
      // The skills' share of the Evasion that slipped it.
      val cloak = if (g.cloakTimer > 0f) GameEngine.CLOAK_EVASION else 0
      // Session 64: only the Cloak's share counts against a boss.
      val boss = b.source?.type?.isBoss == true
      val lunge = if (g.lungeEvasionTimer > 0f && !boss) GameEngine.STEP_LUNGE_EVASION else 0
      val all = ((if (boss) 0 else g.stats.evasionPct.coerceIn(0, GameEngine.MAX_EVASION)) + cloak + lunge).coerceAtLeast(1).toFloat()
      if (cloak > 0) tally.of(Skill.SMOKE_AND_CLOAK).let { it.dodges++; it.prevented += saved * cloak / all }
      if (lunge > 0) tally.of(Skill.SHADOW_STEP_LUNGE).let { it.dodges++; it.prevented += saved * lunge / all }
    }
  }

  private companion object { val NAMED = Skill.entries.associateBy { it.name } }
}
