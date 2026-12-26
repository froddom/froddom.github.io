package com.example.froddom.sim

import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Slot
import java.util.Locale

/** Session 84: one farmed map, and the Uniques and Set pieces it paid. */
class FarmRun(val ladder: Ladder, val run: ClimbRun, val uniques: Int, val sets: Int)

/** What a hero wears: averages over the pieces worn, and how many of them are Uniques and Set pieces. [power] is [BuildPreset.power]. */
class Gear(val level: Int, val itemLevel: Float, val temper: Float, val uniques: Int, val sets: Int, val power: Float) {
  companion object {
    fun of(p: BuildPreset, h: HeroState): Gear {
      val worn = Slot.GEAR.mapNotNull { h.equipment[it] }
      return Gear(h.level, worn.map { it.itemLevel }.average().toFloat(), worn.map { it.temper }.average().toFloat(), worn.count { it.unique != null }, worn.count { it.set != null }, p.power(h))
    }
  }
}

/** A hero after [after] farmed maps: [farmed] is all of them so far, [trials] the Tier 15 maps tried as they stood. */
class Checkpoint(val after: Int, val gear: Gear, val trials: Map<Pair<Ladder, MapKind>, List<ClimbRun>>, val farmed: List<FarmRun>, val orbsUsed: Int)

/** One hero's farming from the end of Act IV ([CampaignBot.farm]). */
class Farming(val preset: BuildPreset, val seed: Int, val stops: List<Checkpoint>) {
  companion object {
    /** Farmed maps behind the hero each time Tier 15 is tried. */
    val CHECKPOINTS = listOf(0, 15, 40)
    val LAST = CHECKPOINTS.last()
    val TIERS = 8..12
    /** Tier 15 maps of each ladder and kind, at each checkpoint of each campaign. */
    const val TRIES = 4
  }
}

/** Session 84: what 0, 15 and 40 farmed maps are worth at Tier 15, build by build. */
class FarmBenchmark(good: List<CampaignResult>) {
  private val all = good.mapNotNull { it.farming }

  /** Some heroes' tries at one kind of Tier 15 map. [seconds] is a cleared map's, [deaths] is per try. */
  class Trial(runs: List<ClimbRun>) {
    val tries = runs.size
    val win = 100f * runs.count { it.won } / runs.size
    val seconds = runs.filter { it.won }.map { it.seconds }.let { if (it.isEmpty()) null else it.average().toFloat() }
    val deaths = runs.sumOf { it.deaths }.toFloat() / runs.size
    val stalled = runs.count { !it.won && it.deaths == 0 }
    fun json() = mapOf("tries" to tries, "win" to win, "seconds" to seconds, "deaths" to deaths, "stalled" to stalled)
  }

  /** Some heroes at one checkpoint. [power]: 100 is the same hero before farming (median). */
  class Stop(heroes: List<Farming>, i: Int) {
    private val here = heroes.map { it.stops[i] }
    private fun mean(of: (Gear) -> Number) = here.map { of(it.gear).toDouble() }.average().toFloat()
    val after = here.first().after
    val level = mean { it.level }
    val itemLevel = mean { it.itemLevel }
    val temper = mean { it.temper }
    val uniques = mean { it.uniques }
    val sets = mean { it.sets }
    val power = heroes.map { 100f * it.stops[i].gear.power / it.stops[0].gear.power }.sorted().let { (it[(it.size - 1) / 2] + it[it.size / 2]) / 2f }
    val orbs = here.map { it.orbsUsed }.average().toFloat()
    val farmWin = here.flatMap { it.farmed }.let { f -> if (f.isEmpty()) null else 100f * f.count { it.run.won } / f.size }
    val foundUniques = here.map { h -> h.farmed.sumOf { it.uniques } }.average().toFloat()
    val foundSets = here.map { h -> h.farmed.sumOf { it.sets } }.average().toFloat()
    val trials = Ladder.entries.associateWith { l -> MapKind.entries.associateWith { k -> Trial(here.flatMap { it.trials.getValue(l to k) }) } }
    fun json() = mapOf(
      "after" to after, "level" to level, "itemLevel" to itemLevel, "temper" to temper, "uniques" to uniques, "sets" to sets, "power" to power, "orbs" to orbs, "farmWin" to farmWin,
      "foundUniques" to foundUniques, "foundSets" to foundSets, "trials" to trials.entries.associate { (l, k) -> l.name to k.entries.associate { it.key.name to it.value.json() } },
    )
  }

  fun stops(of: BuildPreset? = null): List<Stop> = all.filter { of == null || it.preset == of }.let { f -> if (f.isEmpty()) emptyList() else Farming.CHECKPOINTS.indices.map { Stop(f, it) } }

  fun report(presets: List<BuildPreset>): String = buildString {
    if (all.isEmpty()) return@buildString
    val marks = Farming.CHECKPOINTS.joinToString(" → ")
    appendLine("FARMING BENCHMARK, Tier ${Ladder.TOP} after $marks farmed maps. From the end of Act IV each hero farms Tiers ${Farming.TIERS.first}–${Farming.TIERS.last}, Rifts and Visions by turns, on maps with the modifiers they drop with; a lost map is spent. Only what drops there is worn, tempered and crafted with.")
    appendLine("At each stop: ${Farming.TRIES} Tier ${Ladder.TOP} maps of each kind a campaign, each by a fresh copy of the hero. Power = the sheet's damage and staying power together, 100 = the same hero before farming (median).")
    for (l in Ladder.entries.reversed()) for (k in MapKind.entries) {
      appendLine()
      appendLine("%-31s %-19s %-21s %-19s".fmt("T${Ladder.TOP} ${l.map}, ${k.label}".uppercase(), "Won %", "Clear s", "Deaths a try"))
      fun line(name: String, s: List<Stop>) = s.map { it.trials.getValue(l).getValue(k) }.let { t ->
        appendLine("  %-29s %-19s %-21s %-19s".fmt(name, t.joinToString(" → ") { "%.0f".fmt(it.win) }, t.joinToString(" → ") { c -> c.seconds?.let { "%.0f".fmt(it) } ?: "–" }, t.joinToString(" → ") { "%.2f".fmt(it.deaths) }))
      }
      for (p in presets) stops(p).let { if (it.isNotEmpty()) line(p.name, it) }
      line("(all builds)", stops())
    }
    appendLine()
    appendLine("%-31s %-21s %-21s %-19s %-19s %-19s %-19s %-13s %-12s".fmt("THE HERO", "Lv", "Item level", "Temper", "Uniques worn", "Set pieces worn", "Power", "Orbs used", "Farmed won %"))
    fun hero(name: String, s: List<Stop>) {
      fun row(digits: Int, of: (Stop) -> Float?) = s.joinToString(" → ") { x -> of(x)?.let { "%.${digits}f".fmt(it) } ?: "–" }
      appendLine("  %-29s %-21s %-21s %-19s %-19s %-19s %-19s %-13s %-12s".fmt(name, row(1) { it.level }, row(1) { it.itemLevel }, row(1) { it.temper }, row(1) { it.uniques }, row(1) { it.sets }, row(0) { it.power }, row(0) { it.orbs }, row(0) { it.farmWin }))
    }
    for (p in presets) stops(p).let { if (it.isNotEmpty()) hero(p.name, it) }
    hero("(all builds)", stops())
  }

  fun json(presets: List<BuildPreset>): Map<String, Any?>? = if (all.isEmpty()) null else mapOf(
    "tiers" to listOf(Farming.TIERS.first, Farming.TIERS.last), "top" to Ladder.TOP, "tries" to Farming.TRIES, "rareMods" to CampaignBot.RARE_MODS, "all" to stops().map { it.json() },
    "builds" to presets.mapNotNull { p -> stops(p).let { s -> if (s.isEmpty()) null else mapOf("id" to p.id, "name" to p.name, "stops" to s.map { it.json() }) } },
  )

  private fun String.fmt(vararg a: Any?) = format(Locale.ROOT, *a)
}
