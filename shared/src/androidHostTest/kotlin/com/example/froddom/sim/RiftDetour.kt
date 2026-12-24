package com.example.froddom.sim

import com.example.froddom.domain.ItemSet
import com.example.froddom.domain.Rifts
import java.util.Locale
import kotlin.random.Random

/** Session 75: what four Rifts at the end of Act III are worth in Act IV, how a hero fares on the Crest tiers after it, and how long the endgame's sets take to find. */
class RiftDetour(private val good: List<CampaignResult>) {
  /** One late boss for some heroes, one way: as they came to it, and how they did. */
  class Arm(records: List<BossRecord>, tallies: List<Tally>) {
    val level = records.map { it.arrivalLevel }.mean()
    val attempts = records.sumOf { it.attempts }
    val win = if (attempts == 0) 0f else 100f * records.count { it.won } / attempts
    val deaths = records.map { it.bossDeaths }.mean()
    val seconds = records.flatMap { it.fights }.let { if (it.isEmpty()) 0f else it.average().toFloat() }
    val dps = tallies.sumOf { it.seconds.toDouble() }.let { s -> if (s <= 0) 0f else (tallies.sumOf { it.damage.toDouble() } / s).toFloat() }
    val worn = records.map { it.worn }.mean()
    fun json() = mapOf("level" to level, "attempts" to attempts, "win" to win, "deaths" to deaths, "seconds" to seconds, "dps" to dps, "worn" to worn)
  }

  class Tier(val tier: Int, val runs: List<RiftRecord>) {
    val monster = Rifts.monsterLevel(tier)
    val level = runs.map { it.heroLevel }.mean()
    val win = 100f * runs.count { it.won } / runs.size
    val deaths = runs.map { it.deaths }.mean()
    val seconds = runs.map { it.seconds }.average().toFloat()
    val sets = runs.map { it.sets }.mean()
    fun json() = mapOf("tier" to tier, "monsterLevel" to monster, "itemLevel" to Rifts.itemLevel(tier), "heroLevel" to level, "win" to win, "deaths" to deaths, "seconds" to seconds, "sets" to sets, "runs" to runs.size)
  }

  private val both = good.filter { it.detour != null }

  fun straight(b: SimBoss, of: BuildPreset? = null) = pick(of).let { r -> Arm(r.flatMap { it.bosses }.filter { it.boss == b }, r.mapNotNull { it.log.bosses[b] }) }
  fun detour(b: SimBoss, of: BuildPreset? = null) = pick(of).let { r -> Arm(r.flatMap { it.detour!!.bosses }.filter { it.boss == b }, r.mapNotNull { it.detour!!.log.bosses[b] }) }
  private fun pick(of: BuildPreset?) = both.filter { of == null || it.preset == of }

  /** The tiers of the detour, then the ladder's. */
  val tiers: List<Tier> = (both.flatMap { it.detour!!.rifts } + good.flatMap { it.ladder }).groupBy { it.tier }.toSortedMap().map { (t, r) -> Tier(t, r) }
  val levelAfter: Float = both.map { it.detour!!.levelAfter }.mean()

  /** Set pieces a closed Rift pays. */
  val setsARift: Float = tiers.flatMap { it.runs }.filter { it.won }.map { it.sets }.mean()

  /** How many Rifts until 2, 3 and 4 different pieces of the hero's own endgame set are found, at [setsARift]: the median of many hunts. */
  fun hunts(): Map<Int, Int> {
    if (setsARift <= 0f) return emptyMap()
    val random = Random(75)
    val found = List(HUNTS) { i ->
      val mine = ItemSet.entries.filter { it.endgame }.let { it[i % it.size] }
      val have = HashSet<String>()
      val at = IntArray(5)
      var rifts = 0
      while (have.size < 4) {
        rifts++
        var n = setsARift
        while (n > 0f) {
          if (random.nextFloat() < n) ItemSet.pickAt(ItemSet.ENDGAME_LEVEL, mine.forClass, random)!!.let { s -> val p = s.pick(random); if (s == mine && have.add(p.name)) at[have.size] = rifts }
          n -= 1f
        }
      }
      at
    }
    return (2..4).associateWith { k -> found.map { it[k] }.sorted()[HUNTS / 2] }
  }

  fun report(presets: List<BuildPreset>): String = buildString {
    if (both.isEmpty()) return@buildString
    val row = "%-31s %6.1f %6.1f %7.0f %7.0f %8.0f %8.0f %7.0f %7.0f %7.2f %7.2f"
    appendLine("POST-ACT III RIFT DETOUR. The same heroes at the end of Act III go straight on (A) or run Rift Tiers ${CampaignBot.DETOUR.first}–${CampaignBot.DETOUR.last} once each first (B; they leave them at Lv %.1f).".fmt(levelAfter))
    appendLine("DPS = damage a second over every fight with the boss. Set = pieces of one set worn into it.")
    appendLine("%-31s %6s %6s %7s %7s %8s %8s %7s %7s %7s %7s".fmt("", "Lv A", "Lv B", "Win A", "Win B", "DPS A", "DPS B", "Sec A", "Sec B", "Set A", "Set B"))
    fun line(name: String, a: Arm, b: Arm) = appendLine(row.fmt(name, a.level, b.level, a.win, b.win, a.dps, b.dps, a.seconds, b.seconds, a.worn, b.worn))
    for (b in ACT_IV) line("  ${b.title}", straight(b), detour(b))
    appendLine("  Aurelion, build by build")
    for (p in presets) if (both.any { it.preset == p }) line("    ${p.name}", straight(SimBoss.AURELION, p), detour(SimBoss.AURELION, p))
    appendLine()
    appendLine("RIFTS. Tiers ${CampaignBot.DETOUR.first}–${CampaignBot.DETOUR.last} on the detour (up to 3 tries), the rest once each with a plain Crest after Aurelion, in what the campaign left on.")
    appendLine("%-8s %7s %7s %6s %7s %7s %7s %7s".fmt("Tier", "Foe Lv", "iLvl", "Hero", "Win %", "Deaths", "Sec", "Sets"))
    for (t in tiers) appendLine("  %-6d %7d %7d %6.1f %7.0f %7.2f %7.0f %7.2f".fmt(t.tier, t.monster, Rifts.itemLevel(t.tier), t.level, t.win, t.deaths, t.seconds, t.sets))
    hunts().let { h -> if (h.isNotEmpty()) appendLine("At %.2f Set pieces a closed Rift, a hero's own endgame set has 2 pieces after %d Rifts, 3 after %d and all 4 after %d (medians).".fmt(setsARift, h[2], h[3], h[4])) }
  }

  fun json(presets: List<BuildPreset>): Map<String, Any?>? = if (both.isEmpty()) null else mapOf(
    "levelAfter" to levelAfter, "setsARift" to setsARift, "hunts" to hunts(),
    "bosses" to ACT_IV.map { mapOf("boss" to it.name, "straight" to straight(it).json(), "detour" to detour(it).json()) },
    "builds" to presets.filter { p -> both.any { it.preset == p } }.map { p -> mapOf("id" to p.id, "name" to p.name, "straight" to straight(SimBoss.AURELION, p).json(), "detour" to detour(SimBoss.AURELION, p).json()) },
    "tiers" to tiers.map { it.json() },
  )

  companion object {
    val ACT_IV = listOf(SimBoss.AELIRA, SimBoss.MALAKOR, SimBoss.AURELION)
    private const val HUNTS = 2000
    private fun List<Int>.mean(): Float = if (isEmpty()) 0f else average().toFloat()
    private fun String.fmt(vararg a: Any?) = format(Locale.ROOT, *a)
  }
}
