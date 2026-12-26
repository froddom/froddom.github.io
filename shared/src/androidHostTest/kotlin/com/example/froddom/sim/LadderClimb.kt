package com.example.froddom.sim

import com.example.froddom.domain.RiftModifier
import com.example.froddom.domain.Rifts
import com.example.froddom.domain.StarChart
import java.util.Locale

/** Session 82: the two endgame ladders a hero can climb once Aurelion has fallen. */
enum class Ladder(val label: String, val map: String, val monsterLevel: (Int) -> Int) {
  RIFTS("Rift Ladder", "Rift", Rifts::monsterLevel),
  VISIONS("Star Chart", "Vision", StarChart::monsterLevel);

  companion object { const val TOP = StarChart.TIERS }
}

/** Session 83: what opens a climb's maps: white Crests and Star-Lenses, or Rare ones with [CampaignBot.RARE_MODS] modifiers. */
enum class MapKind(val label: String) { PLAIN("Plain"), RARE("Crafted Rare") }

/** One try at a map of [tier], begun at [heroLevel], under [mods] (its Crest's or lens's; Rift Tiers 1–4 take no Crest). [met]: the hero got as far as fighting its Guardian. [seconds] run from the fire to the last of the loot. */
class ClimbRun(val tier: Int, val heroLevel: Int, val won: Boolean, val deaths: Int, val met: Boolean, val seconds: Float, val mods: List<RiftModifier> = emptyList())

/** One hero's way up [ladder], until Tier 15 fell or one tier beat them [CampaignBot.CLIMB_TRIES] times. */
class Climb(val ladder: Ladder, val startLevel: Int, val endLevel: Int, val runs: List<ClimbRun>, val orbsUsed: Int) {
  val cleared: Int get() = runs.filter { it.won }.maxOfOrNull { it.tier } ?: 0
  val reached: Int get() = runs.last().tier
}

/** Session 82: how far each build gets up each ladder in one pass, with no farming, and how the way there went. Session 83: with plain maps and with crafted Rare ones. */
class LadderClimb(private val good: List<CampaignResult>) {
  enum class Band(val tiers: IntRange) {
    LOW(1..4), MIDDLE(5..8), HIGH(9..12), TOP(13..15);
    val label: String get() = "T${tiers.first}–${tiers.last}"
  }

  /** Some climbs' runs at some tiers. Averages are over the climbs that got there; [seconds] is a cleared map's. */
  class Stretch(climbs: List<Climb>, tiers: IntRange) {
    private val runs = climbs.flatMap { it.runs }.filter { it.tier in tiers }
    val climbs = climbs.count { c -> c.runs.any { it.tier in tiers } }
    /** Climbs that ended here. */
    val ended = climbs.count { it.reached in tiers && it.cleared < it.reached }
    val attempts = runs.size
    val win = if (runs.isEmpty()) 0f else 100f * runs.count { it.won } / runs.size
    val seconds = runs.filter { it.won }.map { it.seconds }.let { if (it.isEmpty()) null else it.average().toFloat() }
    val deaths = if (this.climbs == 0) 0f else runs.sumOf { it.deaths }.toFloat() / this.climbs
    val level = if (runs.isEmpty()) 0f else runs.map { it.heroLevel }.average().toFloat()
    /** The share of the lost tries that ended before the Guardian was met. */
    val lostOnTheWay = runs.filter { !it.won }.let { l -> if (l.isEmpty()) null else 100f * l.count { !it.met } / l.size }
    /** Tries lost with the hero still standing: the Guardian outlasted [CampaignBot.FIGHT_LIMIT]. */
    val stalled = runs.count { !it.won && it.deaths == 0 }
    fun json() = mapOf("climbs" to climbs, "ended" to ended, "attempts" to attempts, "win" to win, "seconds" to seconds, "deaths" to deaths, "level" to level, "lostOnTheWay" to lostOnTheWay, "stalled" to stalled)
  }

  /** One build's climbs (or everyone's) of one ladder. */
  class Way(val climbs: List<Climb>) {
    val highest = climbs.map { it.cleared }
    val mean = highest.average().toFloat()
    val median = highest.sorted().let { if (it.size % 2 == 1) it[it.size / 2].toFloat() else (it[it.size / 2 - 1] + it[it.size / 2]) / 2f }
    val worst = highest.min()
    val best = highest.max()
    val topped = highest.count { it == Ladder.TOP }
    val startLevel = climbs.map { it.startLevel }.average().toFloat()
    val endLevel = climbs.map { it.endLevel }.average().toFloat()
    val orbs = climbs.map { it.orbsUsed }.average().toFloat()
    val bands = Band.entries.map { Stretch(climbs, it.tiers) }
    val tiers = (1..Ladder.TOP).map { Stretch(climbs, it..it) }
    /** The first tier where under half of the tries were won, or whoever got there died [REPEATED] times or more on average. Null if there is none. */
    val wall: Int? = tiers.indexOfFirst { it.attempts > 0 && (it.win < STRUGGLE || it.deaths >= REPEATED) }.takeIf { it >= 0 }?.plus(1)

    fun json() = mapOf(
      "climbs" to climbs.size, "mean" to mean, "median" to median, "worst" to worst, "best" to best, "topped" to topped, "wall" to wall, "startLevel" to startLevel, "endLevel" to endLevel, "orbs" to orbs,
      "bands" to bands.map { it.json() }, "tiers" to tiers.map { it.json() },
    )
  }

  /** Session 83: the crafted Rare tries that had [mod] among their modifiers. The other three count as well, so this ranks modifiers rather than pricing them. */
  class Toll(val mod: RiftModifier, runs: List<ClimbRun>) {
    private val under = runs.filter { mod in it.mods }
    val tries = under.size
    val lost = if (under.isEmpty()) 0f else 100f * under.count { !it.won } / under.size
    fun json() = mapOf("tries" to tries, "lost" to lost)
  }

  fun tolls(ladder: Ladder? = null): List<Toll> = good.flatMap { it.rareClimbs.values }.filter { ladder == null || it.ladder == ladder }.flatMap { it.runs }.let { r -> RiftModifier.entries.map { Toll(it, r) } }

  fun way(ladder: Ladder, of: BuildPreset? = null, kind: MapKind = MapKind.PLAIN): Way? = good.filter { of == null || it.preset == of }.mapNotNull { it.climbs(kind)[ladder] }.let { if (it.isEmpty()) null else Way(it) }

  fun report(presets: List<BuildPreset>): String = buildString {
    if (good.none { it.climbs.isNotEmpty() }) return@buildString
    appendLine("STRAIGHT LADDER CLIMBS, Tier 1 to ${Ladder.TOP}, from the end of Act IV: one cleared map a tier, no farming, up to ${CampaignBot.CLIMB_TRIES} tries at a tier before the climb is over. Crests and Star-Lenses are handed out: plain on one climb, Rare with ${CampaignBot.RARE_MODS} modifiers on the other. Rift Tiers 1–${Rifts.GATE_TIER} take no Crest, so there the two are the same.")
    appendLine("Highest = the highest tier cleared, per climb. Struggles = the first tier with under ${STRUGGLE.toInt()} % of tries won, or ${REPEATED.toInt()}+ deaths a climb. Bands: tries won · seconds a cleared map · deaths a climb · hero level (climbs that got there).")
    for (l in Ladder.entries) {
      appendLine()
      appendLine("%-31s %-15s %-15s %-17s  %s".fmt("${l.label.uppercase()}: PLAIN | RARE", "Highest", "T15", "Struggles", Band.entries.joinToString(" ") { "%-45s".fmt(it.label) }))
      fun both(name: String, of: BuildPreset?) {
        val ways = MapKind.entries.mapNotNull { way(l, of, it) }
        if (ways.size < MapKind.entries.size) return
        fun pair(show: (Way) -> String) = ways.joinToString(" | ", transform = show)
        appendLine("  %-29s %-15s %-15s %-17s  %s".fmt(name, pair { "%.1f".fmt(it.mean) }, pair { "${it.topped}/${it.climbs.size}" }, pair { w -> w.wall?.let { "T$it" } ?: "never" }, Band.entries.joinToString(" ") { b ->
          "%-45s".fmt(pair { w -> w.bands[b.ordinal].let { if (it.attempts == 0) "–" else "%.1f%% %s s %.2f d".fmt(it.win, it.seconds?.let { s -> "%.0f".fmt(s) } ?: "–", it.deaths) } })
        }))
      }
      for (p in presets) both(p.name, p)
      both("(all builds)", null)
    }
    if (good.any { it.rareClimbs.isNotEmpty() }) {
      appendLine()
      appendLine("%-56s %16s %16s %16s".fmt("LOST TRIES BY MODIFIER, crafted Rare maps", "Both", "Rifts", "Visions"))
      val rifts = tolls(Ladder.RIFTS)
      val visions = tolls(Ladder.VISIONS)
      for (t in tolls().sortedByDescending { it.lost }) appendLine("  %-54s %s".fmt(t.mod.label, listOf(t, rifts[t.mod.ordinal], visions[t.mod.ordinal]).joinToString(" ") { "%16s".fmt("%.1f%% of %d".fmt(it.lost, it.tries)) }))
    }
    for (l in Ladder.entries) for (k in MapKind.entries) {
      appendLine()
      appendLine("%-31s %7s %6s %7s %5s %9s %13s %5s  %s".fmt("${l.label}, ${k.label}".uppercase(), "Highest", "median", "range", "T15", "Struggles", "Lv", "Orbs", Band.entries.joinToString(" ") { "%-34s".fmt(it.label) }))
      fun line(name: String, w: Way) = appendLine("  %-29s %7.1f %6.1f %7s %5s %9s %13s %5.0f  %s".fmt(
        name, w.mean, w.median, "${w.worst}–${w.best}", "${w.topped}/${w.climbs.size}", w.wall?.let { "T$it" } ?: "never", "%.1f → %.1f".fmt(w.startLevel, w.endLevel), w.orbs,
        w.bands.joinToString(" ") { b -> "%-34s".fmt(if (b.attempts == 0) "–" else "%3.0f%% · %s s · %.1f d · Lv %.1f (%d)".fmt(b.win, b.seconds?.let { "%.0f".fmt(it) } ?: "–", b.deaths, b.level, b.climbs)) }))
      for (p in presets) way(l, p, k)?.let { line(p.name, it) }
      way(l, kind = k)?.let { w ->
        line("(all builds)", w)
        appendLine("  %-6s %7s %7s %7s %7s %7s %7s %7s %7s %11s".fmt("Tier", "Foe Lv", "Hero", "Climbs", "Won %", "Sec", "Deaths", "Ended", "Stalled", "On the way"))
        w.tiers.forEachIndexed { i, t -> if (t.attempts > 0) appendLine("  %-6d %7d %7.1f %7d %7.0f %7s %7.2f %7d %7d %11s".fmt(
          i + 1, l.monsterLevel(i + 1), t.level, t.climbs, t.win, t.seconds?.let { "%.0f".fmt(it) } ?: "–", t.deaths, t.ended, t.stalled, t.lostOnTheWay?.let { "%.0f%%".fmt(it) } ?: "–")) }
      }
    }
  }

  fun json(presets: List<BuildPreset>): Map<String, Any?>? = if (good.none { it.climbs.isNotEmpty() }) null else mapOf(
    "tries" to CampaignBot.CLIMB_TRIES, "struggle" to STRUGGLE, "repeated" to REPEATED, "rareMods" to CampaignBot.RARE_MODS, "bands" to Band.entries.map { it.label },
    "modifiers" to tolls().sortedByDescending { it.lost }.map { t -> mapOf("label" to t.mod.label, "brutal" to t.mod.brutal, "both" to t.json()) + Ladder.entries.associate { it.name to tolls(it)[t.mod.ordinal].json() } },
    "ladders" to Ladder.entries.map { l ->
      mapOf(
        "id" to l.name, "label" to l.label, "map" to l.map, "monsterLevels" to (1..Ladder.TOP).map(l.monsterLevel), "all" to way(l)!!.json(),
        "builds" to builds(l, presets, MapKind.PLAIN), "rare" to mapOf("all" to way(l, kind = MapKind.RARE)!!.json(), "builds" to builds(l, presets, MapKind.RARE)),
      )
    },
  )

  private fun builds(l: Ladder, presets: List<BuildPreset>, kind: MapKind) = presets.mapNotNull { p -> way(l, p, kind)?.let { mapOf("id" to p.id, "name" to p.name) + it.json() } }

  companion object {
    const val STRUGGLE = 50f
    const val REPEATED = 2f
    private fun String.fmt(vararg a: Any?) = format(Locale.ROOT, *a)
  }
}
