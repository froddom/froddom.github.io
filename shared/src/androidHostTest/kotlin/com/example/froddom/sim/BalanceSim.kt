package com.example.froddom.sim

import com.example.froddom.BuildInfo
import com.example.froddom.domain.ActTab
import java.io.File
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.system.exitProcess

/** Session 62: `./gradlew balanceSim [--runs N] [--preset name] [--acts N] [--humanReaction]`: every preset plays the campaign N times, and this is what came of it. */
object BalanceSim {
  /** What the numbers are held against to be called out. */
  private const val EASY_WIN = 95f
  private const val HARD_WIN = 40f
  private const val LONG_FIGHT = 150f
  private const val SHORT_FIGHT = 12f
  private const val WIN_GAP = 35f
  private const val TIME_RATIO = 1.8f
  private val MARKS = mapOf("▲" to "struggles with", "▼" to "breezes through", "+" to "is slow to beat", "-" to "is quick to beat")

  @JvmStatic
  fun main(args: Array<String>) {
    val human = "--humanReaction" in args // Session 71: the one option that takes no value
    val skill = if (human) PilotSkill.HUMAN else PilotSkill()
    val opts = args.filter { it != "--humanReaction" }.windowed(2, 2).associate { it[0] to it[1] }
    val runs = opts["--runs"]?.let { it.toIntOrNull()?.takeIf { n -> n in 1..1000 } ?: fail("--runs takes a number from 1 to 1000, not \"$it\"") } ?: 5
    // Session 90: only the first so many Acts, and no endgame: a tenth of the work.
    val acts = opts["--acts"]?.let { it.toIntOrNull()?.takeIf { n -> n in 1..4 } ?: fail("--acts takes a number from 1 to 4, not \"$it\"") } ?: 4
    val presets = BuildPreset.matching(opts["--preset"])
    if (presets.isEmpty()) fail("no preset matches \"${opts["--preset"]}\". There are:\n" + BuildPreset.ALL.joinToString("\n") { "  %-30s %s".format(it.id, it.name) })
    val started = System.nanoTime()
    val results = play(presets, runs, skill, last = acts)
    val text = "The bot dodges %.2f s after a danger shows%s.\n".fmt(skill.reaction, if (human) " (--humanReaction)" else "") + report(presets, results, runs, acts) + "\nPlayed in ${(System.nanoTime() - started) / 1_000_000_000} s.\n"
    println(text)
    opts["--out"]?.let { File(it).apply { parentFile?.mkdirs() }.writeText(text); println("Also written to $it") }
    if (acts == 4) opts["--json"]?.let { File(it).apply { parentFile?.mkdirs() }.writeText(json(presets, results, runs)); println("Telemetry written to $it") }
    if (results.any { it.second != null }) exitProcess(1)
  }

  /** Session 63: everything the report needs, as JSON ([BalanceTelemetry]). */
  fun json(presets: List<BuildPreset>, results: List<Pair<CampaignResult?, String?>>, runs: Int): String =
    Json.write(BalanceTelemetry(presets, results.mapNotNull { it.first }, runs).document(BuildInfo.VERSION)) + "\n"

  private fun fail(why: String): Nothing { System.err.println("balanceSim: $why"); exitProcess(2) }

  /** Every campaign, on all but two of the machine's cores; a campaign that broke down comes back as its error. Session 84: without [farm] the farming benchmark, half of the work, is left out (for the tests of other things). */
  fun play(presets: List<BuildPreset>, runs: Int, skill: PilotSkill = PilotSkill(), farm: Boolean = true, last: Int = 4): List<Pair<CampaignResult?, String?>> {
    val pool = Executors.newFixedThreadPool((Runtime.getRuntime().availableProcessors() - 2).coerceIn(1, 14)) { Thread(it).apply { isDaemon = true } }
    try {
      // Long and short campaigns are mixed: by run, then by preset.
      val jobs = (1..runs).flatMap { seed -> presets.map { p -> pool.submit(Callable {
        try { CampaignBot(p, seed, skill).play(farm, last) to null } catch (e: Exception) { null to "${p.id} #$seed: $e\n    at ${e.stackTrace.take(4).joinToString("\n    at ")}" }
      }) } }
      return jobs.map { it.get() }
    } finally {
      pool.shutdownNow()
    }
  }

  private class Cell(val boss: SimBoss, records: List<BossRecord>) {
    val level = records.map { it.arrivalLevel }.average().toFloat()
    val fights = records.sumOf { it.attempts }
    val win = 100f * records.count { it.won } / fights
    val lost = records.count { !it.won }
    val deaths = records.map { it.bossDeaths }.average().toFloat()
    val road = records.map { it.roadDeaths }.average().toFloat()
    val seconds = records.flatMap { it.fights }.let { if (it.isEmpty()) 0f else it.average().toFloat() }
    val shards = records.map { it.shards }.average().toFloat()
    val orbs = records.map { it.orbs }.average().toFloat()
    val runes = records.map { it.runes }.average().toFloat()
    val uniques = records.map { it.uniques }.average().toFloat()
  }

  private fun List<Float>.median(): Float = sorted().let { if (it.size % 2 == 1) it[it.size / 2] else (it[it.size / 2 - 1] + it[it.size / 2]) / 2f }

  private fun String.fmt(vararg a: Any?) = format(Locale.ROOT, *a)

  /** Session 90: Quest XIII's hold at the Great Sun-Standard, tries with help left out of all but the last column. */
  private fun holds(presets: List<BuildPreset>, good: List<CampaignResult>): String = buildString {
    val held = good.filter { it.holds.isNotEmpty() }
    if (held.isEmpty()) return@buildString
    appendLine("QUEST XIII, the hold at the Great Sun-Standard. Clear = seconds of a won try. Lowest = the least life in a won try, % of Max HP (median). Fell in = deaths by the last wave called.")
    appendLine("%-31s %10s %7s %8s %7s %7s %8s %8s  %s".fmt("", "1st try %", "Tries", "Deaths", "Clear s", "Flasks", "Lowest", "Done %", "Fell in wave 1 / 2 / 3"))
    fun row(name: String, r: List<CampaignResult>) {
      val own = r.map { c -> c.holds.filter { !it.helped } }
      val won = own.flatten().filter { it.won }
      val fell = own.flatten().filter { it.died }
      appendLine("  %-29s %10.0f %7.2f %8.2f %7.1f %7.1f %7.0f%% %8.0f  %s".fmt(
        name, 100f * own.count { it.firstOrNull()?.won == true } / r.size, own.map { it.size }.average(), fell.size.toFloat() / r.size, won.map { it.seconds }.let { if (it.isEmpty()) 0f else it.average().toFloat() },
        won.map { it.flasks }.let { if (it.isEmpty()) 0f else it.average().toFloat() }, 100f * (if (won.isEmpty()) 0f else won.map { it.low }.median()), 100f * own.count { t -> t.any { it.won } } / r.size,
        (1..3).joinToString(" / ") { w -> "${fell.count { it.waves == w }}" }))
    }
    for (p in presets) held.filter { it.preset == p }.let { if (it.isNotEmpty()) row(p.name, it) }
    if (presets.size > 1) row("(all)", held)
    appendLine()
  }

  /** Session 90: deaths Act by Act, everything counted, and each campaign's own. */
  private fun actDeaths(presets: List<BuildPreset>, good: List<CampaignResult>): String = buildString {
    appendLine("DEATHS by Act, per campaign (bosses, packs and holds), then Acts II and III together in every campaign")
    for (p in presets) good.filter { it.preset == p && it.acts.isNotEmpty() }.let { r ->
      if (r.isEmpty()) return@let
      appendLine("  %-29s %s   II+III %5.2f: %s".fmt(p.name, ActTab.QUESTS.mapNotNull { a -> r.mapNotNull { it.acts[a]?.deaths }.takeIf { it.isNotEmpty() }?.let { "%5.2f".fmt(it.average()) } }.joinToString(" "),
        r.map { c -> listOf(ActTab.ACT_II, ActTab.ACT_III).sumOf { c.acts[it]?.deaths ?: 0 } }.average(), r.joinToString(" ") { c -> "${listOf(ActTab.ACT_II, ActTab.ACT_III).sumOf { c.acts[it]?.deaths ?: 0 }}" }))
    }
    appendLine("What felled them in packs and holds, Acts II and III")
    for (p in presets) good.filter { it.preset == p }.flatMap { it.log.engagements }.filter { it.died && it.act != ActTab.ACT_I && it.act != ActTab.ACT_IV }.let { d ->
      if (d.isNotEmpty()) appendLine("  %-29s %s".fmt(p.name, d.groupingBy { it.killer }.eachCount().entries.sortedByDescending { it.value }.take(4).joinToString { "${it.key} ${it.value}" }))
    }
    appendLine()
  }

  fun report(presets: List<BuildPreset>, results: List<Pair<CampaignResult?, String?>>, runs: Int, acts: Int = 4): String = buildString {
    val good = results.mapNotNull { it.first }
    val cells = presets.associateWith { p ->
      good.filter { it.preset == p }.flatMap { it.bosses }.groupBy { it.boss }.mapValues { (b, r) -> Cell(b, r) }
    }.filterValues { it.isNotEmpty() }
    appendLine("FRODDOM BALANCE: ${presets.size} presets, $runs campaign${if (runs == 1) "" else "s"} each, up to ${CampaignBot.MAX_ATTEMPTS} attempts a boss")
    appendLine("Win % = wins / attempts. Deaths = to the boss, per campaign (+ on the road there). Fight = average seconds, won or lost (over ${CampaignBot.FIGHT_LIMIT.toInt()} s is lost).")
    appendLine("Shards, Orbs, Runes, Uniq = earned per campaign since the boss before.  ▲ / ▼ = wins far less / more often than the middle build; + / - = takes far longer / shorter.")
    val outliers = ArrayList<String>()
    for (b in SimBoss.entries) {
      val row = cells.mapNotNull { (p, c) -> c[b]?.let { p to it } }
      if (row.isEmpty()) continue
      val win = row.map { it.second.win }.median()
      val time = row.map { it.second.seconds }.median()
      appendLine()
      appendLine("%-31s %5s %6s %6s %6s %7s %7s %6s %6s %6s".fmt(b.title.uppercase(), "Lv", "Win %", "Deaths", "+road", "Fight s", "Shards", "Orbs", "Runes", "Uniq"))
      for ((p, c) in row) {
        val mark = when {
          row.size < 3 -> " "
          c.win < win - WIN_GAP -> "▲"
          c.win > win + WIN_GAP -> "▼"
          c.seconds > time * TIME_RATIO && c.seconds > 40f -> "+"
          c.seconds < time / TIME_RATIO && time > 40f -> "-"
          else -> " "
        }
        appendLine("%s %-29s %5.1f %6.0f %6.1f %6.1f %7.0f %7.0f %6.1f %6.2f %6.2f".fmt(mark, p.name, c.level, c.win, c.deaths, c.road, c.seconds, c.shards, c.orbs, c.runes, c.uniques))
        if (mark != " ") outliers += "$mark ${p.name} ${MARKS.getValue(mark)} ${b.title}: %.0f %% wins in %.0f s (the middle build: %.0f %% in %.0f s)".fmt(c.win, c.seconds, win, time)
        if (c.lost > 0) outliers += "! ${p.name} never beat ${b.title} in ${c.lost} of $runs campaigns"
      }
      if (row.size > 1) appendLine("  %-29s %5.1f %6.0f %6.1f %6.1f %7.0f".fmt("(median)", row.map { it.second.level }.median(), win, row.map { it.second.deaths }.median(), row.map { it.second.road }.median(), time))
      if (win < HARD_WIN) outliers += "! ${b.title} looks overtuned: the middle build wins %.0f %% of its attempts".fmt(win)
      if (time > LONG_FIGHT) outliers += "! ${b.title} drags: the middle fight lasts %.0f s".fmt(time)
      if (win > EASY_WIN && row.sumOf { it.second.deaths.toDouble() } / row.size < 0.05 || time < SHORT_FIGHT) outliers += "! ${b.title} looks undertuned: %.0f %% wins, %.0f s".fmt(win, time)
    }
    appendLine()
    appendLine("%-31s %6s %6s %6s %7s %7s %6s %6s %6s %6s".fmt("WHOLE CAMPAIGN", "End Lv", "Win %", "Deaths", "Fight s", "Shards", "Orbs", "Runes", "Uniq", "Sim h"))
    for ((p, c) in cells) {
      val mine = good.filter { it.preset == p }
      val all = c.values
      appendLine(
        "  %-29s %6.1f %6.0f %6.1f %7.0f %7.0f %6.1f %6.2f %6.2f %6.1f".fmt(
          p.name, mine.map { it.endLevel }.average(), 100f * mine.sumOf { r -> r.bosses.count { it.won } } / mine.sumOf { r -> r.bosses.sumOf { it.attempts } },
          all.sumOf { (it.deaths + it.road).toDouble() }, all.map { it.seconds }.average(), all.sumOf { it.shards.toDouble() }, all.sumOf { it.orbs.toDouble() },
          all.sumOf { it.runes.toDouble() }, all.sumOf { it.uniques.toDouble() }, mine.map { it.gameSeconds }.average() / 3600f,
        ),
      )
    }
    appendLine()
    append(holds(presets, good))
    append(actDeaths(presets, good))
    if (acts == 4) {
    // Session 71: do the last four still ask something of a hero who dodges as a person does?
    appendLine("LATE BOSSES, all builds together. Flasks and health lost (% of Max HP) are per fight; Untold = the share of it no footwork avoids; Worst = the median and the biggest single blow, % of Max HP.")
    appendLine("%-31s %6s %6s %7s %7s %7s %8s %8s %8s  %s".fmt("", "Fights", "Win %", "Fight s", "Flasks", "Lost %", "Untold", "Worst", "Biggest", "Felled from full · what felled them"))
    for (b in SimBoss.LATE) {
      val f = good.flatMap { r -> r.log.fights.filter { it.boss == b && !it.onTheWay } }
      if (f.isEmpty()) continue
      val killers = f.filter { !it.won && !it.timedOut }.groupingBy { it.killer }.eachCount().entries.sortedByDescending { it.value }.take(3).joinToString { "${it.key} ${it.value}" }
      appendLine("  %-29s %6d %6.0f %7.0f %7.1f %7.0f %7.0f%% %7.0f%% %7.0f%%  %d · %s".fmt(
        b.title, f.size, 100f * f.count { it.won } / f.size, f.map { it.seconds }.median(), f.map { it.flasks }.average(), 100f * f.map { it.total / it.maxHp }.average(),
        100f * f.sumOf { (it.total - it.mechanics).toDouble() } / f.sumOf { it.total.toDouble() }.coerceAtLeast(1.0), 100f * f.map { it.biggest / it.maxHp }.median(), 100f * f.maxOf { it.biggest / it.maxHp },
        f.count { it.oneShot }, killers.ifEmpty { "nobody fell" }))
    }
    appendLine()
    append(ActTimes(good).report(presets)) // Session 78
    appendLine()
    append(RiftDetour(good).report(presets)) // Session 75
    appendLine()
    append(LadderClimb(good).report(presets)) // Session 82
    appendLine()
    append(FarmBenchmark(good).report(presets)) // Session 84
    appendLine()
    appendLine("SETS worn: pieces of one set on the hero at each boss, and Set pieces found on the way there.")
    appendLine("%-31s %s".fmt("", SimBoss.entries.joinToString(" ") { "%9s".fmt(it.title.substringAfterLast(' ').take(9)) }))
    for ((p, _) in cells) appendLine("  %-29s %s".fmt(p.name, SimBoss.entries.joinToString(" ") { b ->
      good.filter { it.preset == p }.flatMap { r -> r.bosses.filter { it.boss == b } }.let { r -> "%4.1f/%4.1f".fmt(r.map { it.worn }.average(), r.map { it.sets }.average()) }
    }))
    appendLine()
    }
    // Session 64: the fights between the bosses.
    appendLine("NORMAL PACKS (no boss). Clear = seconds from being set down beside a pack to its last death. Lost = health lost a pack, % of Max HP. Risk = packs that killed the hero.")
    appendLine("1-cast = creatures one cast of Fan, Lance or Siphon felled from full health; wiped = packs of ${PackLog.PACK}+ that one cast wiped out.")
    for (act in ActTab.QUESTS.take(acts)) {
      appendLine()
      appendLine("%-31s %6s %8s %8s %6s %7s %7s %7s %7s %7s".fmt(act.label.uppercase(), "Packs", "Clear s", "Elite s", "Foes", "Lost %", "Risk %", "Skills", "1-cast", "Wiped"))
      for (p in cells.keys) {
        val mine = good.filter { it.preset == p }
        val a = PackPace.of(mine, act)
        appendLine("  %-29s %6.0f %8.1f %8.1f %6.1f %7.0f %7.1f %7.1f %6.1f%% %6.1f%%".fmt(
          p.name, a.count.toFloat() / mine.size, a.seconds, PackPace.of(mine, act, elite = true).seconds, a.foes, 100 * a.taken, 100 * a.deathRisk, a.casts, 100 * a.oneShot, 100 * a.wiped))
      }
    }
    appendLine()
    appendLine("OUTLIERS")
    outliers.ifEmpty { listOf("none") }.forEach { appendLine("  $it") }
    good.flatMap { r -> r.notes.map { "${r.preset.name}: ${it.substringBefore(" (Lv")}" } }.groupingBy { it }.eachCount().forEach { (n, k) -> appendLine("  ! $n in $k of $runs") }
    val broken = results.mapNotNull { it.second }
    if (broken.isNotEmpty()) { appendLine(); appendLine("BROKEN CAMPAIGNS (${broken.size})"); broken.forEach { appendLine("  $it") } }
  }
}
