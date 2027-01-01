package com.example.froddom.sim

import com.example.froddom.domain.AffixType
import com.example.froddom.domain.CritOverflow
import com.example.froddom.domain.CrownRune
import com.example.froddom.domain.CrownRunes
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.PassiveTree
import com.example.froddom.domain.Rarity
import java.io.File
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.random.Random

/**
 * Session 115: `./gradlew critCheck [-Pruns=N]`: the crit and Threefold Crown builds without [CritOverflow] and with it. Every campaign is played twice from the same seed; the hero of the one without then farms, and as they
 * stand, and again with three crit jewels in their sockets, goes to Tier 15 Visions, plain and Rare, the very same ones both ways.
 */
object CritCheck {
  val BUILDS = listOf("cat_hawk", "weasel_hawk", "bear_bloodthirsty_berserker", "bear_threefold_crown", "cat_threefold_crown", "mole_threefold_crown", "weasel_threefold_crown")
  private const val TRIES = 6

  /** [hero] with the best crit jewels of [ROLLS] in all three sockets: Emerald Gale, or for the Mole Amethyst Void-Heart. Null if a socket is shut. */
  fun stacked(hero: HeroState, seed: Int): HeroState? {
    if (PassiveTree.sockets.any { !it.open(hero.passives) }) return null
    val dice = Random(seed * 115L + 7)
    val rune = if (hero.heroClass == HeroClass.WARLOCK) CrownRune.AMETHYST_VOID else CrownRune.EMERALD_GALE
    return PassiveTree.sockets.foldIndexed(hero) { i, h, s ->
      val best = (1..ROLLS).map { CrownRunes.roll(rune, h.itemCeiling, Rarity.RARE, 9_000_000L + i, dice, prime = true) }.maxBy { r -> r.affixes.filter { it.type == AffixType.CRIT_CHANCE }.sumOf { it.value } * 100 + r.amplify }
      h.copy(runes = h.runes + (s.id to best))
    }
  }
  private const val ROLLS = 200

  private class Cell(val crits: List<Int>, val before: Map<MapKind, List<ClimbRun>>, val after: Map<MapKind, List<ClimbRun>>)
  private class Result(val preset: BuildPreset, val before: CampaignResult, val after: CampaignResult, val own: Cell, val stacked: Cell?)

  private fun one(p: BuildPreset, seed: Int): Result {
    val first = CampaignBot(p, seed, overflow = false)
    val before = first.acts()
    val after = CampaignBot(p, seed, overflow = true).acts()
    val hero = first.farmedHero()
    fun cell(h: HeroState) = Cell(listOf(h.stats.critChance), MapKind.entries.associateWith { CampaignBot(p, seed, overflow = false).topVisions(h, it, TRIES) }, MapKind.entries.associateWith { CampaignBot(p, seed, overflow = true).topVisions(h, it, TRIES) })
    return Result(p, before, after, cell(hero), stacked(hero, seed)?.let(::cell))
  }

  private fun String.fmt(vararg a: Any?) = format(Locale.ROOT, *a)
  private fun trial(r: List<ClimbRun>) = FarmBenchmark.Trial(r)

  @JvmStatic fun main(args: Array<String>) {
    val opts = args.toList().windowed(2, 2).associate { it[0] to it[1] }
    val runs = opts["--runs"]?.toInt() ?: 12
    val presets = BuildPreset.ALL.filter { it.id in BUILDS }
    check(presets.size == BUILDS.size) { "no such build: ${BUILDS - presets.map { it.id }.toSet()}" }
    val pool = Executors.newFixedThreadPool((Runtime.getRuntime().availableProcessors() - 2).coerceIn(1, 14)) { Thread(it).apply { isDaemon = true } }
    val done = (1..runs).flatMap { seed -> presets.map { p -> pool.submit(Callable { one(p, seed) }) } }.map { it.get() }
    pool.shutdownNow()
    val text = buildString {
      appendLine("CRIT OVERFLOW, before → after. $runs campaigns a build, $TRIES Tier 15 Visions of each kind a hero and side (the same stars, modifiers and dice), after ${Farming.LAST} farmed maps.")
      for (own in listOf(true, false)) {
        appendLine()
        appendLine(if (own) "AS FARMED" else "CRIT-JEWEL STACKING (three crit jewels, best of $ROLLS rolls each)")
        appendLine("%-30s %-16s %6s  %-26s %-26s".fmt("", "Raw crit % (min-max)", "Bonus", "T15 Plain: won %, clear s", "T15 Rare: won %, clear s"))
        fun row(name: String, cells: List<Cell>) {
          if (cells.isEmpty()) return
          val crit = cells.flatMap { it.crits }
          appendLine("%-30s %4.0f (%d-%d)%8s +%4.1f%%  %s".fmt(name, crit.average(), crit.min(), crit.max(), "", crit.map { CritOverflow.damagePct(it) }.average(), MapKind.entries.joinToString("   ") { k ->
            val b = trial(cells.flatMap { it.before.getValue(k) }); val a = trial(cells.flatMap { it.after.getValue(k) })
            // Clear times of the maps both sides won, so that a hard map won only now doesn't make the rest look slow.
            val pairs = cells.flatMap { it.before.getValue(k).zip(it.after.getValue(k)) }.filter { (x, y) -> x.won && y.won }
            "%5.1f → %5.1f, %5.1f → %5.1f (both won: %5.1f → %5.1f) n=%d".fmt(b.win, a.win, b.seconds ?: 0f, a.seconds ?: 0f, pairs.map { it.first.seconds }.average(), pairs.map { it.second.seconds }.average(), b.tries)
          }))
        }
        for (p in presets) row(p.name, done.filter { it.preset == p }.mapNotNull { if (own) it.own else it.stacked })
        row("(all)", done.mapNotNull { if (own) it.own else it.stacked })
      }
      appendLine()
      appendLine("CAMPAIGN, Acts I to IV: boss attempts won %, boss deaths a campaign, mean boss fight s, end level")
      fun campaign(name: String, r: List<Result>) = appendLine("%-30s %s".fmt(name, listOf(r.map { it.before }, r.map { it.after }).let { (b, a) ->
        fun win(c: List<CampaignResult>) = c.flatMap { it.bosses }.let { x -> 100.0 * x.count { it.won } / x.sumOf { it.attempts } }
        fun deaths(c: List<CampaignResult>) = c.map { x -> x.bosses.sumOf { it.bossDeaths } }.average()
        fun time(c: List<CampaignResult>) = c.flatMap { it.bosses }.flatMap { it.fights }.average()
        "%5.1f → %5.1f   %5.2f → %5.2f   %5.1f → %5.1f   %4.1f → %4.1f".fmt(win(b), win(a), deaths(b), deaths(a), time(b), time(a), b.map { it.endLevel }.average(), a.map { it.endLevel }.average())
      }))
      for (p in presets) campaign(p.name, done.filter { it.preset == p })
      campaign("(all)", done)
    }
    println(text)
    opts["--out"]?.let { File(it).apply { parentFile?.mkdirs() }.writeText(text) }
  }
}
