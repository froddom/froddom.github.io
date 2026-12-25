package com.example.froddom.sim

import com.example.froddom.domain.ActTab
import java.util.Locale

/** Session 78: how long each Act takes, the levels it begins and ends at, and its deaths and flasks: straight into Act IV, and with the Rift detour first. */
class ActTimes(good: List<CampaignResult>) {
  /** What the tables have a row or a column for. [of] reads it off one campaign. */
  enum class Part(val label: String, val upTo: String, val of: (CampaignResult) -> Leg) {
    ACT_I("Act I", "High Inquisitor Vane", { it.acts.getValue(ActTab.ACT_I) }),
    ACT_II("Act II", "Matriarch Vespera", { it.acts.getValue(ActTab.ACT_II) }),
    ACT_III("Act III", "Archon Solarius", { it.acts.getValue(ActTab.ACT_III) }),
    ACT_IV("Act IV", "Celestial Sovereign Aurelion", { it.acts.getValue(ActTab.ACT_IV) }),
    CAMPAIGN("Campaign", "straight to Act IV", { sum(ACT_I.of(it), ACT_II.of(it), ACT_III.of(it), ACT_IV.of(it)) }),
    RIFTS("Rift detour", "Tiers ${CampaignBot.DETOUR.first}–${CampaignBot.DETOUR.last}", { it.detour!!.riftLeg }),
    ACT_IV_RIFTS("Act IV after it", "Celestial Sovereign Aurelion", { it.detour!!.actFour }),
    CAMPAIGN_RIFTS("Campaign", "with the detour", { sum(ACT_I.of(it), ACT_II.of(it), ACT_III.of(it), RIFTS.of(it), ACT_IV_RIFTS.of(it)) });

    val whole: Boolean get() = this == CAMPAIGN || this == CAMPAIGN_RIFTS
    /** The campaign its share is taken of. */
    val total: Part get() = if (ordinal <= CAMPAIGN.ordinal) CAMPAIGN else CAMPAIGN_RIFTS
  }

  /** Some campaigns' legs of one [part]. The averages' shares add up to 100 %, the medians' need not. */
  class Pace(val part: Part, campaigns: List<CampaignResult>) {
    private val legs = campaigns.map(part.of)
    val seconds = mean { it.seconds }
    val median = legs.map { it.seconds }.median()
    val shortest = legs.minOf { it.seconds }
    val longest = legs.maxOf { it.seconds }
    val share = seconds / campaigns.map { part.total.of(it).seconds }.average().toFloat()
    val startLevel = mean { it.startLevel.toFloat() }
    val endLevel = mean { it.endLevel.toFloat() }
    val startMedian = legs.map { it.startLevel.toFloat() }.median()
    val endMedian = legs.map { it.endLevel.toFloat() }.median()
    val deaths = mean { it.deaths.toFloat() }
    val deathsMedian = legs.map { it.deaths.toFloat() }.median()
    val flasks = mean { it.flasks.toFloat() }
    val flasksMedian = legs.map { it.flasks.toFloat() }.median()

    private fun mean(of: (Leg) -> Float) = legs.map(of).average().toFloat()

    fun json(): Map<String, Any?> = linkedMapOf(
      "part" to part.name, "label" to part.label, "upTo" to part.upTo, "whole" to part.whole, "seconds" to seconds, "median" to median, "shortest" to shortest, "longest" to longest, "share" to share,
      "startLevel" to startLevel, "endLevel" to endLevel, "startMedian" to startMedian, "endMedian" to endMedian, "deaths" to deaths, "deathsMedian" to deathsMedian, "flasks" to flasks, "flasksMedian" to flasksMedian,
    )
  }

  private val timed = good.filter { it.acts.isNotEmpty() && it.detour != null }

  /** Every part of [of]'s campaigns, or of all builds' together. */
  fun paces(of: BuildPreset? = null): List<Pace> = timed.filter { of == null || it.preset == of }.let { r -> if (r.isEmpty()) emptyList() else Part.entries.map { Pace(it, r) } }

  fun report(presets: List<BuildPreset>): String = buildString {
    if (timed.isEmpty()) return@buildString
    appendLine("ACT PACING, all ${timed.size} campaigns. Simulated minutes:seconds up to the Act's last quest reward: packs, bosses, lost attempts, levelling up again, looting and waking, but no walking.")
    appendLine("%-49s %8s %8s %17s %7s %13s %13s %7s %7s %7s %7s".fmt("", "Mean", "Median", "Shortest–longest", "Share", "Lv, mean", "Lv, median", "Deaths", "median", "Flasks", "median"))
    for (p in paces()) appendLine("  %-47s %8s %8s %17s %6.1f%% %13s %13s %7.1f %7.1f %7.1f %7.1f".fmt(
      "${p.part.label} (${p.part.upTo})", clock(p.seconds), clock(p.median), "${clock(p.shortest)}–${clock(p.longest)}", 100 * p.share, "%.1f → %.1f".fmt(p.startLevel, p.endLevel), "%.0f → %.0f".fmt(p.startMedian, p.endMedian),
      p.deaths, p.deathsMedian, p.flasks, p.flasksMedian))
    for (part in Part.entries) {
      appendLine()
      appendLine("%-45s %8s %8s %7s %13s %7s %7s".fmt("${part.label}, ${part.upTo}".uppercase(), "Mean", "Median", "Share", "Lv", "Deaths", "Flasks"))
      for (b in presets) paces(b).getOrNull(part.ordinal)?.let { p ->
        appendLine("  %-43s %8s %8s %6.1f%% %13s %7.1f %7.1f".fmt(b.name, clock(p.seconds), clock(p.median), 100 * p.share, "%.1f → %.1f".fmt(p.startLevel, p.endLevel), p.deaths, p.flasks))
      }
    }
  }

  fun json(presets: List<BuildPreset>): Map<String, Any?>? = if (timed.isEmpty()) null else mapOf(
    "campaigns" to timed.size, "overall" to paces().map { it.json() },
    "builds" to presets.map { it to paces(it) }.filter { it.second.isNotEmpty() }.map { (b, p) -> mapOf("id" to b.id, "name" to b.name, "parts" to p.map { it.json() }) },
  )

  companion object {
    /** "75:09": minutes and seconds, never hours. */
    fun clock(seconds: Float): String = Math.round(seconds).let { "%d:%02d".fmt(it / 60, it % 60) }

    /** Legs played one after another. */
    fun sum(vararg legs: Leg) = Leg(legs.map { it.seconds }.sum(), legs.first().startLevel, legs.last().endLevel, legs.sumOf { it.deaths }, legs.sumOf { it.flasks })

    private fun List<Float>.median(): Float = sorted().let { if (it.size % 2 == 1) it[it.size / 2] else (it[it.size / 2 - 1] + it[it.size / 2]) / 2f }
    private fun String.fmt(vararg a: Any?) = format(Locale.ROOT, *a)
  }
}
