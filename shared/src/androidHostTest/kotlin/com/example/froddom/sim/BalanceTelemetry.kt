package com.example.froddom.sim

import com.example.froddom.domain.ActTab
import com.example.froddom.domain.AffixType
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.PassiveTree
import com.example.froddom.domain.Skill
import com.example.froddom.domain.SkillSlot
import com.example.froddom.domain.StatKind
import com.example.froddom.domain.Stats
import com.example.froddom.engine.CombatEngine
import java.util.Locale

/** Session 63: just enough JSON for the report: maps, lists, strings, numbers, booleans and null. */
object Json {
  fun write(v: Any?): String = StringBuilder().also { put(it, v) }.toString()

  private fun put(b: StringBuilder, v: Any?) {
    when (v) {
      null -> b.append("null")
      is Boolean -> b.append(v)
      is Int, is Long -> b.append(v)
      is Number -> v.toDouble().let { d -> b.append(if (!d.isFinite()) "null" else if (d == Math.rint(d) && Math.abs(d) < 1e9) d.toLong().toString() else String.format(Locale.ROOT, "%.4f", d)) }
      is Map<*, *> -> { b.append('{'); v.entries.forEachIndexed { i, (k, x) -> if (i > 0) b.append(','); text(b, k.toString()); b.append(':'); put(b, x) }; b.append('}') }
      is Iterable<*> -> { b.append('['); v.forEachIndexed { i, x -> if (i > 0) b.append(','); put(b, x) }; b.append(']') }
      else -> text(b, v.toString())
    }
  }

  private fun text(b: StringBuilder, s: String) {
    b.append('"')
    for (c in s) when { c == '"' || c == '\\' -> b.append('\\').append(c); c < ' ' -> b.append("\\u%04x".format(c.code)); else -> b.append(c) }
    b.append('"')
  }
}

/** Session 63: a verdict on a skill, and the numbers it rests on. */
class SkillFlag(val kind: Kind, val why: String) {
  enum class Kind { BROKEN, MANA_NEGATIVE, LIFE_NEGATIVE, POOR_TRADE, LOW_IMPACT, OVERHEALS }
}

/** Session 64: what fighting packs came to, over many [PackLog]s: the report's non-boss benchmark, and what the guardrail tests hold. */
class PackPace(val packs: List<PackLog>) {
  private fun mean(of: (PackLog) -> Float) = if (packs.isEmpty()) 0f else packs.map(of).average().toFloat()
  private fun share(n: Int, of: Int) = if (of == 0) 0f else n.toFloat() / of
  val count = packs.size
  val seconds = mean { it.seconds }
  val foes = mean { it.foes.size.toFloat() }
  /** Health lost a pack, as a share of Max HP; what a shield soaked is apart. */
  val taken = mean { it.takenShare }
  val soaked = mean { it.soaked / it.maxHp }
  val casts = mean { it.casts.toFloat() }
  val attacks = mean { it.attacks.toFloat() }
  /** The share of packs that killed the hero, and of packs that took a quarter of its life or more. */
  val deathRisk = share(packs.count { it.died }, count)
  val hurt = share(packs.count { it.takenShare >= 0.25f }, count)
  /** Of all creatures slain, those one cast felled from full health; of the packs of three or more, those one cast wiped out. */
  val oneShot = share(packs.sumOf { it.oneShot.size }, packs.sumOf { it.slain.size })
  val wiped = packs.filter { it.slain.size >= PackLog.PACK }.let { big -> share(big.count { it.wiped }, big.size) }

  fun json(): Map<String, Any?> = linkedMapOf(
    "packs" to count, "seconds" to seconds, "foes" to foes, "taken" to taken, "soaked" to soaked, "casts" to casts, "attacks" to attacks, "deathRisk" to deathRisk, "hurt" to hurt, "oneShot" to oneShot, "wiped" to wiped,
  )

  companion object {
    fun of(all: List<CampaignResult>, act: ActTab, elite: Boolean? = null) = PackPace(all.flatMap { it.log.engagements }.filter { it.act == act && (elite == null || it.elite == elite) })
  }
}

/** Session 63: makes `build/reports/balance_sim.json` out of the campaigns: guides, stat sheets, the skill audit, and why each lost fight was lost. */
class BalanceTelemetry(private val presets: List<BuildPreset>, private val good: List<CampaignResult>, private val runs: Int) {
  private val byPreset = good.groupBy { it.preset }

  private fun List<Float>.median(): Float = if (isEmpty()) 0f else sorted().let { if (it.size % 2 == 1) it[it.size / 2] else (it[it.size / 2 - 1] + it[it.size / 2]) / 2f }
  private fun List<Float>.mean(): Float = if (isEmpty()) 0f else sum() / size
  private fun ratio(a: Float, b: Float): Float = if (b <= 0f) 0f else a / b
  private fun n(v: Float, digits: Int = 0) = String.format(Locale.ROOT, "%.${digits}f", v)
  private fun pct(v: Float) = "${n(v * 100f)} %"

  // ---------------------------------------------------------------- stat sheets

  class Checkpoint(val boss: SimBoss, val stats: Map<String, Float>, val weapon: String, val affixWorth: Map<String, Float>)

  /** Each build's average sheet before each boss. */
  val sheets: Map<BuildPreset, Map<SimBoss, Checkpoint>> = presets.associateWith { p ->
    byPreset[p].orEmpty().flatMap { it.log.sheets }.groupBy { it.boss }.mapValues { (b, s) ->
      Checkpoint(
        b, StatSheet.KEYS.associateWith { k -> s.map { it.values.getValue(k) }.mean() }, s.groupingBy { it.weapon }.eachCount().maxByOrNull { it.value }!!.key,
        s[0].affixWorth.keys.associateWith { k -> s.map { it.affixWorth.getValue(k) }.mean() },
      )
    }
  }

  private fun middling(b: SimBoss, key: String): Float = sheets.values.mapNotNull { it[b]?.stats?.get(key) }.median()

  // ---------------------------------------------------------------- the skill audit

  /** What a build's skill came to over [tally], in the terms the flags are set in. */
  inner class SkillLine(val skill: Skill, val use: SkillUse, tally: Tally, basic: SkillUse) {
    val casts = use.casts
    private val c = casts.coerceAtLeast(1).toFloat()
    val damagePerCast = use.damage / c
    val damageShare = ratio(use.damage, tally.damage)
    /** Seconds of the basic attack, at the pace it had in these same fights, that a cast's damage (with the sure crit it hands the next hit) is worth. */
    val worthSeconds = ratio((use.damage + use.sureCrit) / c, ratio(basic.damage, tally.seconds))
    val healPerCast = (use.healed + use.onHit) / c
    val maxHp = use.maxHpSum / c
    /** Health a cast gave back or kept, less what it cost, as a share of Max HP. */
    val lifePerCast = ratio((use.healed + use.onHit + use.absorbed + use.prevented - use.hpCost) / c, maxHp)
    val overhealShare = ratio(use.overheal, use.healed + use.overheal)
    val manaPerCast = use.mana / c
    val damagePerMana = ratio(use.damage, use.mana)
    /** Mana a second to keep it on cooldown, over the mana a second that comes back: above 1 it can't be kept up even alone. */
    val upkeep = ratio(manaPerCast / skill.cooldown, use.regenSum / c)
    val cooldownShare = ratio(use.onCooldown, use.seconds)
    val starvedShare = ratio(use.starved, use.seconds)
    val heldShare = ratio(use.held, use.seconds)
    val castsPerMinute = ratio(casts.toFloat(), tally.seconds) * 60f
  }

  fun lines(t: Tally): List<SkillLine> = t.skills.keys.sortedBy { it.ordinal }.let { all ->
    val basic = all.first { it.slot == SkillSlot.ATTACK }.let { t.of(it) }
    all.map { SkillLine(it, t.of(it), t, basic) }
  }

  fun bossTally(p: BuildPreset, b: SimBoss? = null): Tally = Tally().also { sum -> for (r in byPreset[p].orEmpty()) for ((k, t) in r.log.bosses) if (b == null || k == b) sum.add(t) }
  fun packTally(p: BuildPreset): Tally = Tally().also { sum -> for (r in byPreset[p].orEmpty()) sum.add(r.log.packs) }

  /** What [line] does badly in boss fights. [others] are the build's other skills. The basic attack is the yardstick and is never flagged. */
  fun flags(line: SkillLine, others: List<SkillLine>): List<SkillFlag> = buildList {
    if (line.skill.slot == SkillSlot.ATTACK) return@buildList
    val u = line.use
    val seconds = u.seconds
    val nothing = u.damage + u.healed + u.onHit + u.absorbed + u.prevented + u.sureCrit <= 0f
    if (seconds > 60f && line.casts == 0) add(SkillFlag(SkillFlag.Kind.BROKEN, "never went off in ${n(seconds)} s of boss fights"))
    else if (line.casts >= MIN_CASTS && nothing) add(SkillFlag(SkillFlag.Kind.BROKEN, "${line.casts} casts did no damage, healed nothing and stopped nothing"))
    // A movement skill earns its keep by where it puts the hero, which no tally shows: only a broken one is called out.
    if (line.casts < MIN_CASTS || line.skill.slot == SkillSlot.DASH) return@buildList
    if (line.upkeep > 1f && line.starvedShare >= STARVED) {
      add(SkillFlag(SkillFlag.Kind.MANA_NEGATIVE, "cast on cooldown it burns ${n(line.upkeep, 1)}x the mana that comes back; ${pct(line.starvedShare)} of the fight it was ready with no mana for it"))
    }
    if (u.hpCost > u.healed + u.onHit && u.hpCost > 0f && line.skill.heals) {
      add(SkillFlag(SkillFlag.Kind.LIFE_NEGATIVE, "gives back ${n(line.healPerCast)} HP a cast and costs ${n(u.hpCost / line.casts)}"))
    }
    val rival = others.filter { it.skill.slot != SkillSlot.ATTACK && it.casts >= MIN_CASTS && it.manaPerCast > 0f }.maxByOrNull { it.damagePerMana }
    if (u.damage > 0f && line.manaPerCast > 0f && rival != null && line.damagePerMana * POOR < rival.damagePerMana && line.lifePerCast < WORTHY_LIFE) {
      add(SkillFlag(SkillFlag.Kind.POOR_TRADE, "${n(line.damagePerMana, 1)} damage a point of mana against ${rival.skill.displayName}'s ${n(rival.damagePerMana, 1)}, and only ${n(line.lifePerCast * 100f, 1)} % of Max HP a cast"))
    }
    if (line.worthSeconds < LOW_SECONDS && line.lifePerCast < LOW_LIFE) {
      add(SkillFlag(SkillFlag.Kind.LOW_IMPACT, "a cast on a ${n(line.skill.cooldown)} s cooldown is worth ${n(line.worthSeconds, 1)} s of ${others.first { it.skill.slot == SkillSlot.ATTACK }.skill.displayName} " +
        "(${pct(line.damageShare)} of the build's damage) and ${n(line.lifePerCast * 100f, 1)} % of Max HP"))
    }
    if (line.overhealShare > WASTE && line.healPerCast > 0f) add(SkillFlag(SkillFlag.Kind.OVERHEALS, "${pct(line.overhealShare)} of its healing lands on a full bar"))
  }

  private val Skill.heals: Boolean get() = this == Skill.SOUL_SIPHON || this == Skill.SANCTUARY_WARD

  // ---------------------------------------------------------------- why fights are lost

  enum class Cause(val words: String) {
    ON_THE_WAY("fell to the guards before the boss"),
    TOO_SLOW("DPS race too slow (time ran out)"),
    BURST("burst damage spike / low Max HP"),
    MECHANIC("died to the boss's telegraphed mechanics"),
    OUT_OF_MANA("ran out of mana mid-fight"),
    ATTRITION("sustained ordinary blows / low armour or block"),
  }

  fun causeOf(f: FightLog): Cause = when {
    f.onTheWay -> Cause.ON_THE_WAY
    f.timedOut -> Cause.TOO_SLOW
    f.burst >= f.maxHp * BURST_SHARE -> Cause.BURST
    f.total > 0f && f.mechanics / f.total >= 0.5f -> Cause.MECHANIC
    f.seconds > 0f && f.starved / f.seconds >= DRY -> Cause.OUT_OF_MANA
    else -> Cause.ATTRITION
  }

  class Diagnosis(val preset: BuildPreset, val boss: SimBoss, val win: Float, val deaths: Float, val causes: Map<Cause, Int>, val killers: Map<String, Int>, val bottlenecks: List<String>, val text: String, val facts: Map<String, Any?>)

  private fun fights(p: BuildPreset, b: SimBoss) = byPreset[p].orEmpty().flatMap { r -> r.log.fights.filter { it.boss == b } }

  /** The middle build's seconds for a win over [b]. */
  private val pace: Map<SimBoss, Float> = SimBoss.entries.associateWith { b -> presets.mapNotNull { p -> fights(p, b).filter { it.won }.map { it.seconds }.takeIf { it.isNotEmpty() }?.mean() }.median() }

  /** Null where the build does well: 80 % of its attempts won, and less than a death a campaign. */
  fun diagnose(p: BuildPreset, b: SimBoss): Diagnosis? {
    val records = byPreset[p].orEmpty().flatMap { r -> r.bosses.filter { it.boss == b } }
    if (records.isEmpty()) return null
    val attempts = records.sumOf { it.attempts }
    val won = records.count { it.won }
    val win = 100f * won / attempts
    val deaths = records.map { it.bossDeaths.toFloat() }.mean()
    if (win >= STRUGGLE_WIN && deaths < STRUGGLE_DEATHS) return null
    val lost = fights(p, b).filter { !it.won }
    if (lost.isEmpty()) return null
    val met = lost.filter { !it.onTheWay }
    val causes = lost.groupingBy { causeOf(it) }.eachCount().toList().sortedByDescending { it.second }.toMap()
    val killers = met.filter { !it.timedOut }.groupingBy { name(it.killer, it.killerFrom, b) }.eachCount().toList().sortedByDescending { it.second }.toMap()
    val taken = HashMap<String, Float>()
    for (f in met) for ((k, v) in f.taken) taken.merge(k, v, Float::plus)
    val total = taken.values.sum()
    val level = lost.map { it.heroLevel.toFloat() }.mean()
    val bossLevel = lost[0].bossLevel
    val hitBy = lost.map { CombatEngine.gapDamageTaken(it.bossLevel, it.heroLevel) }.mean()
    val hits = lost.map { CombatEngine.gapDamageDealt(it.bossLevel, it.heroLevel) }.mean()
    val hp = met.map { it.maxHp }.mean()
    val burst = met.filter { !it.timedOut }.map { ratio(it.burst, it.maxHp) }.mean()
    val last = met.filter { !it.timedOut }.map { ratio(it.lastBlow, it.maxHp) }.mean()
    val left = met.map { it.bossLeft }.mean()
    val lasted = met.map { it.seconds }.mean()
    val dry = ratio(met.map { it.starved }.sum(), met.map { it.seconds }.sum())
    val mechanics = ratio(met.map { it.mechanics }.sum(), total)
    // How long the kill would have taken at the pace of the lost fights.
    val needed = ratio(met.map { it.seconds }.sum(), met.map { 1f - it.bossLeft }.sum())
    val sheet = sheets[p]?.get(b)?.stats.orEmpty()
    val midHp = middling(b, "maxHp"); val midArmour = middling(b, "armour")
    val alone = sheets.size < 3

    val bottlenecks = buildList {
      if (hitBy > 1.01f) add("under-levelled: Lv ${n(level, 1)} against Lv $bossLevel, so blows land x${n(hitBy, 2)} and the hero's own hits x${n(hits, 2)}")
      if (!alone && sheet.getValue("maxHp") < midHp * 0.8f) add("low Max HP: ${n(sheet.getValue("maxHp"))}, ${pct(1f - sheet.getValue("maxHp") / midHp)} under the middle build")
      if (!alone && sheet.getValue("armour") < midArmour * 0.8f) add("low Armour: ${n(sheet.getValue("armour"))} against the middle build's ${n(midArmour)}")
      if (sheet.getValue("blockChance") < 1f && mechanics < 0.5f && total > 0f) add("no Block, with ordinary blows doing ${pct(1f - mechanics)} of the damage")
      if (dry >= 0.35f) add("mana-starved: ${pct(dry)} of the fight a skill was ready with no mana for it")
      if (needed > pace.getValue(b) * 1.5f && pace.getValue(b) > 0f && met.any { it.seconds > 5f }) add("slow damage: at this pace the kill takes ${n(needed)} s, against ${n(pace.getValue(b))} s for the middle build's wins")
    }
    val main = causes.keys.first()
    val top = taken.entries.sortedByDescending { it.value }.take(3)
    val text = buildString {
      append("Won $won of $attempts attempts (${n(win)} %), ${n(deaths, 1)} deaths a campaign")
      records.count { !it.won }.let { if (it > 0) append(", and never won in $it of ${records.size} campaigns") }
      append(". ${if (causes.getValue(main) * 2 > lost.size) "Mostly" else "Most often"} it ${sentence(main)} (${causes.getValue(main)} of ${lost.size} lost fights)")
      if (met.isNotEmpty() && killers.isNotEmpty()) {
        val (k, times) = killers.entries.first()
        append("; the last blow was most often $k ($times of ${killers.values.sum()})")
        append(". In the final two seconds it lost ${pct(burst)} of its ${n(hp)} Max HP, ${pct(last)} to the last blow alone")
      }
      append(". ")
      if (total > 0f) append("Its health went to ${top.joinToString(", ") { "${name(it.key, "", b)} (${pct(it.value / total)})" }}. ")
      if (met.isNotEmpty()) append("Lost fights lasted ${n(lasted)} s and left the boss at ${pct(left)}. ")
      if (bottlenecks.isNotEmpty()) append("Bottlenecks: ${bottlenecks.joinToString("; ")}.")
    }.trim()
    return Diagnosis(
      p, b, win, deaths, causes, killers, bottlenecks, text,
      mapOf(
        "attempts" to attempts, "won" to won, "lostFights" to lost.size, "heroLevel" to level, "bossLevel" to bossLevel, "damageTakenScale" to hitBy, "damageDealtScale" to hits, "maxHp" to hp,
        "burstShare" to burst, "lastBlowShare" to last, "bossLeft" to left, "secondsLasted" to lasted, "secondsNeeded" to needed, "middleWinSeconds" to pace.getValue(b), "starvedShare" to dry,
        "mechanicShare" to mechanics, "blockedShare" to ratio(met.sumOf { it.blocked }.toFloat(), met.sumOf { it.blows }.toFloat()),
        "dodgedShare" to ratio(met.sumOf { it.dodged }.toFloat(), met.sumOf { it.blows }.toFloat()), "flasks" to met.map { it.flasks.toFloat() }.mean(),
        "damageTaken" to taken.entries.sortedByDescending { it.value }.associate { name(it.key, "", b) to ratio(it.value, total) },
      ),
    )
  }

  private fun sentence(c: Cause) = when (c) {
    Cause.ON_THE_WAY -> "fell to the guards before it met the boss"
    Cause.TOO_SLOW -> "ran out of time: too little damage"
    Cause.BURST -> "died to a sudden burst of damage"
    Cause.MECHANIC -> "was worn down by telegraphed attacks it failed to avoid"
    Cause.OUT_OF_MANA -> "ran dry of mana and was then worn down"
    Cause.ATTRITION -> "was worn down by ordinary blows"
  }

  /** "Bone Ring", "the Abbot's ordinary melee"... */
  private fun name(cause: String, from: String, b: SimBoss): String {
    val plain = when (cause) {
      "BITE", "SLASH", "GORE", "STONE_SWIPE" -> "ordinary melee"
      "NORMAL_BOLT", "SHADOW_BOLT" -> "bolts"
      else -> cause.lowercase().split('_').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
    }
    return if (from.isEmpty() || from.contains(b.title.substringAfterLast(' '))) plain else "$plain ($from)"
  }

  // ---------------------------------------------------------------- the document

  fun document(version: String): Map<String, Any?> = linkedMapOf(
    "format" to "froddom-balance", "schema" to 1, "version" to version, "runs" to runs, "maxAttempts" to CampaignBot.MAX_ATTEMPTS, "fightLimit" to CampaignBot.FIGHT_LIMIT,
    "thresholds" to mapOf("struggleWin" to STRUGGLE_WIN, "struggleDeaths" to STRUGGLE_DEATHS, "starved" to STARVED, "lowSeconds" to LOW_SECONDS, "lowLife" to LOW_LIFE, "waste" to WASTE, "burst" to BURST_SHARE, "poor" to POOR, "worthyLife" to WORTHY_LIFE, "minCasts" to MIN_CASTS),
    "bosses" to SimBoss.entries.map { b -> mapOf("id" to b.name, "name" to b.title, "level" to good.flatMap { it.log.fights }.firstOrNull { it.boss == b }?.bossLevel) },
    "skills" to Skill.entries.map { s -> mapOf("id" to s.name, "name" to s.displayName, "class" to HeroClass.entries.first { s in it.skills }.displayName, "slot" to s.slot.name, "cooldown" to s.cooldown, "mana" to s.manaCost, "rage" to s.rageCost, "description" to s.description) },
    "builds" to presets.filter { it in byPreset }.map { build(it) },
  )

  private fun build(p: BuildPreset): Map<String, Any?> {
    val mine = byPreset.getValue(p)
    val fightTally = bossTally(p)
    return linkedMapOf(
      "id" to p.id, "name" to p.name, "class" to p.heroClass.displayName, "usesRage" to p.heroClass.usesRage, "campaigns" to mine.size, "endLevel" to mine.map { it.endLevel.toFloat() }.mean(),
      "guide" to guide(p),
      "playstyle" to Playstyles.ALL.getValue(p.id).let { mapOf("roaming" to it.roaming, "bosses" to it.bosses, "botDiffers" to it.botDiffers) },
      "windows" to fightTally.windows.entries.associate { (k, s) -> Playstyles.WINDOWS.getValue(k) to ratio(s, fightTally.windowTime.getValue(k)) },
      "checkpoints" to SimBoss.entries.mapNotNull { sheets.getValue(p)[it] }.map { mapOf("boss" to it.boss.name, "weapon" to it.weapon, "stats" to it.stats) },
      "bosses" to SimBoss.entries.mapNotNull { b -> boss(p, b) },
      "packs" to ActTab.QUESTS.associate { act ->
        act.name to mapOf("all" to PackPace.of(mine, act).json(), "normal" to PackPace.of(mine, act, elite = false).json(), "elite" to PackPace.of(mine, act, elite = true).json())
      },
      "skills" to mapOf("bosses" to skills(fightTally, true), "packs" to skills(packTally(p), false)),
      "otherDamage" to share(fightTally.otherDamage, fightTally.damage), "otherHealing" to fightTally.otherHealing.entries.sortedByDescending { it.value }.associate { it.key to it.value / mine.size },
      "bossSeconds" to fightTally.seconds, "notes" to mine.flatMap { r -> r.notes.map { it.substringBefore(" (Lv") } }.groupingBy { it }.eachCount(),
    )
  }

  private fun share(m: Map<String, Float>, of: Float) = m.entries.sortedByDescending { it.value }.associate { it.key to ratio(it.value, of) }

  private fun boss(p: BuildPreset, b: SimBoss): Map<String, Any?>? {
    val r = byPreset.getValue(p).flatMap { it.bosses }.filter { it.boss == b }
    if (r.isEmpty()) return null
    val attempts = r.sumOf { it.attempts }
    val d = diagnose(p, b)
    val t = bossTally(p, b)
    val wins = fights(p, b).filter { it.won }
    return linkedMapOf(
      "boss" to b.name, "arrivalLevel" to r.map { it.arrivalLevel.toFloat() }.mean(), "attempts" to attempts, "win" to 100f * r.count { it.won } / attempts, "neverBeaten" to r.count { !it.won },
      "deaths" to r.map { it.bossDeaths.toFloat() }.mean(), "roadDeaths" to r.map { it.roadDeaths.toFloat() }.mean(), "seconds" to r.flatMap { it.fights }.mean(), "winSeconds" to wins.map { it.seconds }.mean(),
      "damagePerSecond" to ratio(t.damage, t.seconds),
      "skills" to skills(t, false),
      "diagnosis" to d?.let { mapOf("text" to it.text, "causes" to it.causes.entries.associate { (c, k) -> c.words to k }, "killers" to it.killers, "bottlenecks" to it.bottlenecks, "facts" to it.facts) },
    )
  }

  private fun skills(t: Tally, judged: Boolean): List<Map<String, Any?>> {
    if (t.skills.isEmpty()) return emptyList()
    val all = lines(t)
    return all.map { l ->
      val u = l.use
      linkedMapOf<String, Any?>(
        "skill" to l.skill.name, "casts" to l.casts, "castsPerMinute" to l.castsPerMinute, "mana" to u.mana, "rage" to u.rage, "manaPerCast" to l.manaPerCast, "damage" to u.damage, "venom" to u.venom,
        "damagePerCast" to l.damagePerCast, "damageShare" to l.damageShare, "damagePerMana" to l.damagePerMana, "worthSeconds" to l.worthSeconds, "healed" to u.healed, "onHit" to u.onHit, "healPerCast" to l.healPerCast,
        "overhealShare" to l.overhealShare, "hpCost" to u.hpCost, "absorbed" to u.absorbed, "dodges" to u.dodges, "prevented" to u.prevented, "restored" to u.restored, "sureCrit" to u.sureCrit,
        "lifePerCast" to l.lifePerCast, "upkeep" to l.upkeep, "cooldownShare" to l.cooldownShare, "starvedShare" to l.starvedShare, "heldShare" to l.heldShare,
      ).also { m -> if (judged) m["flags"] = flags(l, all - l).map { mapOf("kind" to it.kind.name, "why" to it.why) } }
    }
  }

  private fun guide(p: BuildPreset): Map<String, Any?> {
    val ranks = HashMap<String, Int>()
    val last = SimBoss.entries.last { it in sheets.getValue(p) }
    val worth = sheets.getValue(p).getValue(last).affixWorth
    return linkedMapOf(
      "path" to p.path.mapIndexed { i, id ->
        val node = PassiveTree.node(id)!!
        mapOf("level" to i + 2, "id" to id, "name" to node.name, "rank" to ranks.merge(id, 1, Int::plus), "ranks" to node.maxRank, "keystone" to (node.keystone != null), "bonus" to node.bonus.lines().map { it.text })
      },
      "keystones" to p.keystones.map { mapOf("name" to it.displayName, "description" to it.description, "bonus" to PassiveTree.node(it.nodeId)!!.bonus.lines().map { l -> l.text }, "level" to p.path.indexOf(it.nodeId) + 2) },
      "rotation" to BotPilot.rotation(p.heroClass),
      "weights" to mapOf("offense" to p.offense, "defense" to p.defense, "extras" to extras(p)),
      "taste" to p.tasteNote,
      "priorities" to p.priorities.entries.sortedByDescending { it.value }.map { it.key.label },
      "affixWorth" to worth.entries.sortedByDescending { it.value }.map { mapOf("affix" to AffixType.valueOf(it.key).let { t -> t.toStats(1).lines().single().kind.label }, "worth" to it.value) },
      "affixWorthAt" to last.name,
    )
  }

  /** A build's own liking for a stat, on top of what it does for damage and staying power: score a point, read off by asking. */
  private fun extras(p: BuildPreset): Map<String, Float> = ONE_OF_EACH.mapNotNull { (k, s) -> (p.extras(s) - p.extras(Stats.ZERO)).takeIf { it != 0f }?.let { k.label to it } }.toMap()

  companion object {
    const val STRUGGLE_WIN = 80f
    const val STRUGGLE_DEATHS = 1f
    /** Fewer casts than this say nothing about a skill. */
    const val MIN_CASTS = 20
    /** Ready but unaffordable for this share of the fight. */
    const val STARVED = 0.2f
    const val DRY = 0.5f
    /** A cast worth less than this many seconds of the basic attack, and this share of Max HP, hardly matters. */
    const val LOW_SECONDS = 1f
    const val LOW_LIFE = 0.05f
    const val WORTHY_LIFE = 0.10f
    const val POOR = 2f
    const val WASTE = 0.5f
    /** This much of Max HP gone within [FightLog.BURST] seconds of dying is a burst. */
    const val BURST_SHARE = 0.6f
    private val ONE_OF_EACH: Map<StatKind, Stats> = listOf(
      Stats(maxHp = 1), Stats(maxMana = 1), Stats(armour = 1), Stats(flatDamage = 1), Stats(damagePct = 1), Stats(spellPowerPct = 1), Stats(attackSpeedPct = 1), Stats(castSpeedPct = 1), Stats(critChance = 1),
      Stats(moveSpeedPct = 1), Stats(lifeOnHit = 1), Stats(blockChance = 1), Stats(damageReductionPct = 1), Stats(cooldownReductionPct = 1), Stats(findPct = 1), Stats(holyDamagePct = 1), Stats(shadowDamagePct = 1),
      Stats(heavyHitPct = 1), Stats(evasionPct = 1), Stats(magicFindPct = 1), Stats(pickupRadiusPct = 1), Stats(shrineDurationPct = 1), Stats(lifeRegen = 1), Stats(armourPct = 1),
    ).associateBy { it.lines().single().kind }
  }
}
