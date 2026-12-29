package com.example.froddom

import com.example.froddom.domain.ChartBonus
import com.example.froddom.domain.ChartState
import com.example.froddom.domain.CrownRunes
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.MapSynthesis
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RiftCrest
import com.example.froddom.domain.RiftCrests
import com.example.froddom.domain.RiftBiome
import com.example.froddom.domain.RiftModifier
import com.example.froddom.domain.RiftPlan
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.Slot
import com.example.froddom.domain.StarChart
import com.example.froddom.domain.StarLens
import com.example.froddom.domain.StarLenses
import com.example.froddom.domain.StarOffering
import com.example.froddom.domain.StarTier
import com.example.froddom.domain.Unlock
import com.example.froddom.domain.Vision
import com.example.froddom.domain.VisionSummary
import com.example.froddom.engine.AiState
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hit
import com.example.froddom.engine.MonsterRank
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.Zone
import com.example.froddom.ui.GuideCards
import java.io.File
import java.util.Locale
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 97: the map sustain curve, three maps into one, the Star-Offerings and their tray, and the endgame guide. */
class Session97Test {
  private val brutal = RiftModifier.entries.filter { it.brutal }
  /** What a Thistle of Chaos commonly gives: four, two of them brutal. */
  private val worked = listOf(RiftModifier.REFLECT_PHYSICAL, RiftModifier.MONSTER_CRIT, RiftModifier.MONSTER_LIFE, RiftModifier.PACK_SIZE)
  private val vault = StarChart.vision("moss_vault")!!

  private fun rift(tier: Int, mods: List<RiftModifier> = emptyList(), empowered: Boolean = false) =
    RiftPlan(tier, RiftBiome.THORNWILD, mods, 1L, empowered = empowered, crest = if (tier > 4) RiftCrest(tier, mods) else null)
  private fun sight(v: Vision, mods: List<RiftModifier> = emptyList(), vararg burned: StarOffering) = StarChart.plan(StarLenses.of(v, mods, 1L), 50, burned.toSet())!!
  private fun sight(tier: Int, mods: List<RiftModifier> = emptyList(), vararg burned: StarOffering) = sight(StarChart.ofTier(tier).first(), mods, *burned)

  private fun walker(chart: ChartState = ChartState(), aurelion: Boolean = true): HeroState =
    endgameHero(50).unkillable().riftsOpen(aurelion).copy(chart = chart, nextItemId = 100, heralds = Unlock.entries.toSet())
  private fun engine(h: HeroState = walker(), seed: Long = 7L) = GameEngine(h, seed = seed, championOdds = ChampionOdds.NONE)
  private fun GameEngine.atStone() = apply { placeHero(world.riftStone + Vec2(0f, 1f)) }
  private fun GameEngine.atAstrolabe() = apply { placeHero(world.astrolabe + Vec2(0f, 1f)) }
  private fun GameEngine.fell(e: Enemy) {
    var blows = 0
    while (e.alive && blows++ < 5) damageEnemy(e, Hit(1e12f, false), lifeOnHit = false)
    assertFalse(e.alive)
  }
  private val every = ChartState(StarChart.visions.map { it.id }.toSet(), 68)
  private val mastered = StarChart.visions.fold(ChartState()) { c, v -> c.completed(v, StarTier.RARE) }

  // ============================================================== 1. The curve

  @Test fun theBaseOddsAreAsWritten() {
    assertEquals(0.16f, RiftCrests.guardianChance(rift(5)), 1e-5f)
    assertEquals(0.20f, RiftCrests.guardianChance(rift(5, empowered = true)), 1e-5f)
    assertEquals(0.28f, StarLenses.chance(StarLenses.RIFT_GUARDIAN_CHANCE, rift(5)), 1e-5f)
    assertEquals("an Empower raises Crests alone", 0.28f, StarLenses.chance(StarLenses.RIFT_GUARDIAN_CHANCE, rift(5, empowered = true)), 1e-5f)
    assertEquals(0.24f, StarLenses.crestChance(StarLenses.CREST_CHANCE, sight(1)), 1e-5f)
    assertEquals(0.34f, StarLenses.chance(StarLenses.VISION_GUARDIAN_CHANCE, sight(1)), 1e-5f)
    val j = rift(5, worked).mapJuice
    assertEquals(RiftCrest(5, worked).juice.crests, j)
    assertEquals(0.16f * (1 + j / 100f), RiftCrests.guardianChance(rift(5, worked)), 1e-5f)
    // And the ceilings, with everything there is on top.
    val top = mastered.mapBonus
    assertTrue(listOf(5, 10, 15).all { RiftCrests.guardianChance(rift(it, brutal, true), top) <= 0.75f })
    assertEquals(0.75f, RiftCrests.guardianChance(rift(5, brutal, true), top), 1e-5f)
    assertEquals(0.85f, StarLenses.chance(StarLenses.RIFT_GUARDIAN_CHANCE, rift(5, brutal), top), 1e-5f)
    assertEquals(0.80f, StarLenses.crestChance(StarLenses.CREST_CHANCE, sight(1, brutal), top), 1e-5f)
    assertEquals(0.85f, StarLenses.chance(StarLenses.VISION_GUARDIAN_CHANCE, sight(1, brutal), top), 1e-5f)
  }

  @Test fun higherTiersResist() {
    for ((tier, share) in listOf(1 to 1f, 4 to 1f, 5 to 1f, 10 to 0.775f, 15 to 0.55f)) assertEquals("Rift $tier", share, RiftCrests.resistance(rift(tier)), 1e-5f)
    for ((tier, share) in listOf(1 to 1f, 2 to 1f, 8 to 0.73f, 15 to 0.415f)) assertEquals("star $tier", share, RiftCrests.resistance(sight(tier)), 1e-5f)
    assertEquals(0.16f * 0.55f, RiftCrests.guardianChance(rift(15)), 1e-5f)
    assertEquals(0.34f * 0.415f, StarLenses.chance(StarLenses.VISION_GUARDIAN_CHANCE, sight(15)), 1e-5f)
    assertEquals("named ones' too", 0.05f * 0.415f, StarLenses.chance(StarLenses.NAMED_CHANCE, sight(15)), 1e-5f)
    assertEquals(0.01f * 0.55f, RiftCrests.namedChance(rift(15)), 1e-5f)
  }

  @Test fun aStarPaysForMapsOnlyAtTheCompletionItsTierAsks() {
    for (t in 1..15) {
      val v = StarChart.ofTier(t).first()
      val need = if (t <= 3) StarTier.PLAIN else if (t <= 7) StarTier.MAGIC else StarTier.RARE
      for (done in StarTier.entries) assertEquals("Tier $t at $done", if (done >= need) 0.008f else 0f, ChartState().completed(v, done).mapBonus, 1e-6f)
    }
    assertEquals(0.544f, mastered.mapBonus, 1e-5f)
    assertEquals("+54.4% Map Drops", mastered.mapLine)
    assertEquals("Plain alone: the 14 stars of Tiers 1 to 3", 14 * 0.008f, every.mapBonus, 1e-5f)
    assertEquals("+0.0% Map Drops", ChartState().mapLine)
    // It is one more factor, in Rifts and Visions alike, and the balance bot goes without.
    assertEquals(0.16f * 1.544f, RiftCrests.guardianChance(rift(5), mastered.mapBonus), 1e-5f)
    val g = engine(walker(mastered))
    assertEquals(0.544f, g.mapBonus, 1e-5f)
    g.chartBonus = false
    assertEquals(0f, g.mapBonus, 0f)
  }

  @Test fun plainMapsDriftDownAndWorkedOnesClimb() {
    assertEquals(0.06f, RiftCrests.climbChance(rift(8)), 1e-5f)
    assertEquals(0.14f, RiftCrests.climbChance(rift(8, empowered = true)), 1e-5f)
    assertEquals(0.12f, RiftCrests.climbChance(sight(8)), 1e-5f)
    val j = rift(8, worked).mapJuice
    assertEquals(0.06f + 0.0022f * j, RiftCrests.climbChance(rift(8, worked)), 1e-5f)
    assertEquals(0.45f, RiftCrests.climbChance(rift(8, brutal, true)), 1e-5f)
    assertEquals(0.50f, RiftCrests.climbChance(sight(8, brutal)), 1e-5f)
    fun drift(p: RiftPlan) = Random(4).let { r -> List(20_000) { RiftCrests.foundTier(p, r) - p.tier } }
    for (p in listOf(rift(9), sight(9))) assertTrue(drift(p).average().toFloat() in -0.45f..-0.15f)
    for (p in listOf(rift(9, brutal), sight(9, brutal))) assertTrue(drift(p).average() > 0.12)
    assertEquals(setOf(-1, 0, 1), drift(rift(9)).toSet())
    val prism = drift(sight(9, emptyList(), StarOffering.SUNSTONE_PRISM))
    assertEquals(setOf(-1, 0, 1, 2), prism.toSet())
    // +35 J is 7.7 points of climb, and the Prism's own 15% come on top.
    assertEquals((0.12f + 0.077f) * 0.15f, prism.count { it == 2 } / 20_000f, 0.01f)
  }

  @Test fun aLensFoundInAVisionFavoursTheDarkStarsJoinedToIt() {
    val inside = StarChart.visions.first { v -> v.tier == 5 && StarChart.linked(v).any { it.tier == 6 } }
    // Every star up to Tier 5 is lit, so all of Tier 6 lies open and dark.
    val h = walker(ChartState(StarChart.visions.filter { it.tier <= 5 }.map { it.id }.toSet(), 9))
    val six = StarChart.ofTier(6)
    val joined = six.filter { it in StarChart.linked(inside) }
    assertTrue(joined.size in 1 until six.size)
    for (v in six) assertEquals(if (v in joined) 9 else 3, StarLenses.weight(h, v, inside))
    assertEquals("a lit neighbour is nothing special", 1, StarLenses.weight(h, StarChart.linked(inside).first { it.tier <= 5 }, inside))
    val r = Random(5)
    val got = List(12_000) { StarLenses.pick(h, 6, r, inside) }.groupingBy { it }.eachCount()
    val total = joined.size * 3 + (six.size - joined.size)
    for (v in six) assertEquals(v.name, (if (v in joined) 3f else 1f) / total, got.getValue(v) / 12_000f, 0.02f)
    // In a Rift all four are alike.
    val rift = List(12_000) { StarLenses.pick(h, 6, r) }.groupingBy { it }.eachCount()
    for (v in six) assertEquals(1f / six.size, rift.getValue(v) / 12_000f, 0.02f)
  }

  /** Aurelion's keys, the net under a hero without a lens, and no more certain lens behind a first star. */
  @Test fun whatIsStillSureAndWhatIsNot() {
    val g = engine(walker(aurelion = false).let { it.copy(act4 = it.act4.copy(entered = true)) })
    g.placeHero(g.aurelion.pos + Vec2(3f, 0f))
    var blows = 0
    while (g.aurelion.alive && blows++ < 6) {
      g.damageEnemy(g.aurelion, Hit(1e12f, false), lifeOnHit = false)
      do { g.hp = g.stats.maxHp.toFloat(); g.update(1 / 60f, Vec2.ZERO, false) } while (g.tempest != null)
    }
    val left = g.drops.toList()
    assertEquals(listOf(5 to Rarity.NORMAL), left.mapNotNull { d -> d.item?.takeIf { it.crest != null }?.let { it.crest!!.tier to it.rarity } })
    assertEquals(listOf(1), left.mapNotNull { it.item?.lens?.vision?.tier })
    assertEquals(listOf(StarOffering.BRAMBLE_WAX), left.mapNotNull { it.offering } + g.hero.starOfferings.keys)

    fun lenses(chart: ChartState, held: Boolean) = (1L..25L).count { seed ->
      val e = engine(walker(chart), seed).atStone()
      if (held) e.giveLens(vault)
      e.selectRiftTier(1); assertTrue(e.openRift())
      e.addRiftProgress(e.riftRun!!.goal); e.idle(2)
      e.fell(e.riftGuardian)
      e.drops.any { it.item?.lens != null }
    }
    assertEquals("no Vision cleared and no lens", 25, lenses(ChartState(), held = false))
    assertTrue(lenses(ChartState(), held = true) in 1..15)
    assertTrue(lenses(ChartState(setOf("moss_vault"), 1), held = false) in 1..15)

    val first = (1L..60L).count { seed ->
      val e = engine(seed = seed).atAstrolabe()
      assertTrue(e.openVision(vault, e.giveLens(vault).id))
      e.fell(e.visionGuardian)
      assertEquals(setOf("moss_vault"), e.hero.chart.lit)
      e.drops.any { it.item?.lens != null }
    }
    assertTrue("$first of 60 first stars", first in 10..32)
  }

  /**
   * What a map pays back in maps, on average: the Guardians' part and the Named Rares', at the rate [NAMED] of them a map. Printed, so a change can be read off.
   */
  @Test fun theSustainCurveNeedsTheChart() {
    fun visions(tier: Int, mods: List<RiftModifier>, atlas: Float) = sight(tier, mods).let { p ->
      StarLenses.chance(StarLenses.VISION_GUARDIAN_CHANCE, p, atlas) + NAMED * StarLenses.chance(StarLenses.NAMED_CHANCE, p, atlas) to
        StarLenses.crestChance(StarLenses.CREST_CHANCE, p, atlas) + NAMED * StarLenses.crestChance(StarLenses.CREST_NAMED_CHANCE, p, atlas)
    }
    fun rifts(tier: Int, mods: List<RiftModifier>, atlas: Float) = rift(tier, mods).let { p ->
      StarLenses.chance(StarLenses.RIFT_GUARDIAN_CHANCE, p, atlas) + NAMED * StarLenses.chance(StarLenses.NAMED_CHANCE, p, atlas) to
        RiftCrests.guardianChance(p, atlas) + NAMED * RiftCrests.namedChance(p, atlas)
    }
    println("Maps back per map (lens + crest), ${"%.1f".format(Locale.ROOT, NAMED)} Named Rares a map; J ${sight(1, worked).mapJuice} worked, ${sight(1, brutal).mapJuice} full")
    for ((name, of) in listOf("Vision" to ::visions, "Rift" to ::rifts)) for (tier in listOf(1, 5, 8, 10, 12, 15).filter { name == "Vision" || it >= 5 }) {
      println("%-6s T%-2d".format(name, tier) + listOf("plain" to emptyList(), "worked" to worked, "full" to brutal).joinToString("") { (k, m) ->
        listOf(0f, 0.544f).joinToString(" ->", "  $k") { a -> of(tier, m, a).let { (l, c) -> " %.2f+%.2f=%.2f".format(Locale.ROOT, l, c, l + c) } }
      })
    }
    fun sum(p: Pair<Float, Float>) = p.first + p.second
    for (tier in 1..15) {
      assertTrue("plain, no chart: Vision $tier", sum(visions(tier, emptyList(), 0f)) < 0.8f)
      if (tier > 1) assertTrue(sum(visions(tier, worked, 0f)) <= sum(visions(tier - 1, worked, 0f)))
    }
    for (tier in 5..15) assertTrue("plain, no chart: Rift $tier", sum(rifts(tier, emptyList(), 0f)) < 0.65f)
    for (of in listOf(::visions, ::rifts)) {
      assertTrue("the top runs dry without the chart", sum(of(15, worked, 0f)) < 0.75f)
      assertTrue("and pays half again as much with it", sum(of(15, worked, 0.544f)) > 1.5f * sum(of(15, worked, 0f)))
      assertTrue("a full lens and a full chart keep Tier 15 going", sum(of(15, brutal, 0.544f)) > 1f)
    }
  }

  /** One hero's maps from Aurelion on: how many of them were free Tier 4 Rifts for want of any other, and the stars lit and highest star tier after each. */
  private class Career(val free: Int, val lit: List<Int>, val top: List<Int>, val rare: Int)

  /**
   * [maps] won in a row, opened in the best order there is: a lens for a dark star, then a Crest, then a lens for a lit one, and with nothing left a free Rift of Tier 4. Every Crest and lens
   * is worked to [mods] first, and three of a kind are combined once a tier's dark stars can't use them. The drops are the game's own odds and picks.
   */
  private fun career(mods: List<RiftModifier>, maps: Int, named: Float, seed: Int): Career {
    val r = Random(seed)
    var h = walker().copy(bag = listOf(RiftCrests.of(5, emptyList(), 1L), StarLenses.of(vault, emptyList(), 2L)))
    var id = 10L
    var free = 0
    val lit = mutableListOf<Int>()
    val top = mutableListOf<Int>()
    fun lensFor(p: RiftPlan, inside: Vision?) = StarLenses.of(StarLenses.pick(h, RiftCrests.foundTier(p, r), r, inside), emptyList(), id++)
    fun roll(chance: Float) = r.nextFloat() < chance
    repeat(maps) {
      while (true) {
        val t = MapSynthesis.LENS_TIERS.firstOrNull { t -> h.bag.count { it.lens?.vision?.tier == t && it.lens?.visionId in h.chart.lit } >= 3 } ?: break
        h = MapSynthesis.combineLenses(h, t, id++, r)!!.first
      }
      val usable = h.bag.filter { i -> i.lens != null && StarChart.open(h.chart, i.lens!!.vision) }
      val item = usable.filter { it.lens!!.visionId !in h.chart.lit }.maxByOrNull { it.lens!!.vision.tier } ?: h.bag.filter { it.crest != null }.maxByOrNull { it.crest!!.tier } ?: usable.maxByOrNull { it.lens!!.vision.tier }
      if (item != null) h = h.copy(bag = h.bag - item)
      val v = item?.lens?.vision
      val p = if (v != null) sight(v, mods) else rift(item?.crest?.tier ?: 4, if (item == null) emptyList() else mods)
      if (item == null) free++
      val got = mutableListOf<Item>()
      if (v != null) h = h.copy(chart = h.chart.completed(v, if (mods.size >= 3) StarTier.RARE else StarTier.PLAIN))
      val a = h.chart.mapBonus
      val rares = named.toInt() + (if (roll(named % 1f)) 1 else 0)
      if (v != null) {
        if (roll(StarLenses.chance(StarLenses.VISION_GUARDIAN_CHANCE, p, a))) got += lensFor(p, v)
        if (roll(StarLenses.crestChance(StarLenses.CREST_CHANCE, p, a))) got += RiftCrests.of(StarLenses.crestTier(p, r), emptyList(), id++)
      } else {
        if (roll(if (h.chart.cleared == 0 && h.bag.none { it.lens != null }) 1f else StarLenses.chance(StarLenses.RIFT_GUARDIAN_CHANCE, p, a))) got += lensFor(p, null)
        if (roll(RiftCrests.guardianChance(p, a))) got += RiftCrests.of(RiftCrests.riftTier(p, r), emptyList(), id++)
      }
      repeat(rares) { if (roll(StarLenses.chance(StarLenses.NAMED_CHANCE, p, a))) got += lensFor(p, v) }
      h = h.copy(bag = h.bag + got)
      lit += h.chart.lit.size
      top += h.chart.lit.maxOfOrNull { StarChart.vision(it)!!.tier } ?: 0
    }
    return Career(free, lit, top, h.chart.rare.size)
  }

  @Test fun aHeroStillClimbsTheChart() {
    // Session 100: 120 visits, for 24 swing by a quarter either way.
    val named = (1L..120L).map { s -> engine(walker(every), s).atAstrolabe().let { g -> val v = StarChart.visions[(s * 11 % 68).toInt()]; g.openVision(v, g.giveLens(v).id); g.enemies.count { it.vision && it.alive && it.rank == MonsterRank.RARE } } }.average().toFloat()
    println("%.2f Named Rares a Vision".format(Locale.ROOT, named))
    assertEquals(NAMED, named, 0.5f)
    val at = listOf(50, 100, 200, 400)
    val runs = listOf("plain" to emptyList(), "worked" to worked, "full" to brutal).associate { (name, mods) -> name to List(60) { career(mods, 400, named, 100 + it) } }
    for ((name, c) in runs) println("%-7s".format(name) + at.joinToString("  ") { n -> "after %d maps: %.0f stars, Tier %.1f".format(Locale.ROOT, n, c.map { it.lit[n - 1] }.average(), c.map { it.top[n - 1] }.average()) } + "  free Rifts %.0f of 400".format(Locale.ROOT, c.map { it.free }.average()))
    fun stars(name: String, n: Int) = runs.getValue(name).map { it.lit[n - 1] }.average()
    assertTrue("work pays", stars("worked", 200) > 1.5 * stars("plain", 200) && stars("full", 200) > stars("worked", 200))
    assertTrue("plain maps send a hero back to the free Rifts", runs.getValue("plain").map { it.free }.average() > 60)
    assertTrue("nobody is stuck", runs.getValue("plain").all { it.lit[399] >= 5 } && runs.getValue("worked").all { it.top[399] >= 8 })
  }

  // ============================================================== 2. Three into one

  @Test fun threeCrestsMakeOneOfTheNextTier() {
    val g = engine()
    val rare = g.giveCrest(7, worked)
    val magic = g.giveCrest(7, listOf(RiftModifier.PACK_SIZE))
    val whites = List(2) { g.giveCrest(7) }
    val other = g.giveCrest(8)
    assertNull("only at the Rift Stone", g.also { it.placeHero(it.world.cryptReturn) }.combineCrests(7))
    g.atStone()
    assertNull("one is not enough", g.combineCrests(8))
    assertTrue(g.insertCrest(whites[0].id))
    val made = g.combineCrests(7)!!
    assertEquals(8 to Rarity.NORMAL, made.crest!!.tier to made.rarity)
    assertEquals("the plainest went first", setOf(rare.id, other.id, made.id), g.hero.bag.map { it.id }.toSet())
    assertTrue(magic.id !in g.hero.bag.map { it.id })
    assertEquals("the altar holds the new one", made.id, g.riftPlan!!.crestId)
    assertEquals(8, g.riftPlan!!.tier)
    assertNull(g.combineCrests(7))
    repeat(3) { g.giveCrest(15) }
    assertNull("nothing above the last", g.combineCrests(15))
    assertEquals(5..14, MapSynthesis.CREST_TIERS.first..MapSynthesis.CREST_TIERS.last)
    assertEquals(1..14, MapSynthesis.LENS_TIERS.first..MapSynthesis.LENS_TIERS.last)
    val early = engine(walker(aurelion = false)).atStone()
    repeat(3) { early.giveCrest(5) }
    assertNull("not before Aurelion", early.combineCrests(5))
    // A full bag is no hindrance.
    val full = engine().atStone()
    repeat(HeroState.BAG_CAPACITY) { full.giveCrest(5) }
    assertNotNull(full.combineCrests(5))
    assertEquals(HeroState.BAG_CAPACITY - 2, full.hero.bag.size)
  }

  @Test fun threeLensesMakeOneOfTheNextTierADarkOneFirst() {
    val two = StarChart.ofTier(2)
    val lit = StarChart.ofTier(1).map { it.id }.toSet() + two.drop(1).map { it.id }
    val seen = (1L..12L).map { seed ->
      val g = engine(walker(ChartState(lit, 9)), seed)
      StarChart.ofTier(1).take(3).forEach { g.giveLens(it) }
      assertNull("only at an Astrolabe", g.also { it.placeHero(it.world.cryptReturn) }.synthesizeLens(1))
      g.atAstrolabe()
      val made = g.synthesizeLens(1)!!
      assertEquals(listOf(made), g.hero.bag)
      assertEquals(Rarity.NORMAL, made.rarity)
      assertNull(g.synthesizeLens(1))
      made.lens!!.vision
    }
    assertEquals("the one dark star of its tier", setOf(two[0]), seen.toSet())
    val r = Random(3)
    val all = walker(every)
    assertEquals("all lit: any", two.toSet(), List(200) { MapSynthesis.star(all, 2, r) }.toSet())
    // Nothing of that tier open yet: a star one step past those that are.
    val fresh = walker()
    repeat(100) { MapSynthesis.star(fresh, 2, r).let { v -> assertTrue(v.name, v.tier == 2 && StarChart.linked(v).any { StarChart.open(fresh.chart, it) }) } }
    for (t in 2..15) assertEquals(t, MapSynthesis.star(fresh, t, r).tier)
  }

  // ============================================================== 3. Star-Offerings

  @Test fun offeringsAreScarceAndWeighted() {
    assertEquals(listOf(35, 25, 20, 12, 8), StarOffering.entries.map { it.weight })
    assertEquals(listOf("Bramble-Wax Seal", "Gilded Acorn-Relic", "Sunstone Prism", "Owl-Feather Incense", "Starlight Compass"), StarOffering.entries.map { it.displayName })
    val r = Random(9)
    val got = List(20_000) { StarOffering.roll(r) }.groupingBy { it }.eachCount()
    for (o in StarOffering.entries) assertEquals(o.name, o.weight / 100f, got.getValue(o) / 20_000f, 0.015f)
    assertEquals(0.14f, StarOffering.guardianChance(sight(15)), 1e-5f)
    assertEquals(0.08f, StarOffering.guardianChance(rift(15)), 1e-5f)
    assertEquals(0.10f, StarOffering.guardianChance(rift(5, empowered = true)), 1e-5f)
    assertEquals(0f, StarOffering.guardianChance(rift(4)), 0f)
    assertEquals(0f, StarOffering.namedChance(rift(4)), 0f)
    assertEquals(0.012f, StarOffering.namedChance(sight(3)), 1e-6f)
    assertEquals(0.14f * 1.544f, StarOffering.guardianChance(sight(3), 0.544f), 1e-5f)
    assertEquals(0.35f, StarOffering.guardianChance(sight(3, brutal), 0.544f), 1e-5f)
    assertEquals(0.22f, StarOffering.guardianChance(rift(9, brutal, true), 0.544f), 1e-5f)
    assertEquals("a Prism is for maps alone", 0.14f, StarOffering.guardianChance(sight(3, emptyList(), StarOffering.SUNSTONE_PRISM)), 1e-5f)
  }

  @Test fun offeringsAreFoundInPlayAndGoIntoTheirPouch() {
    fun found(runs: Int, seedOf: (Long) -> GameEngine) = (1L..runs).count { s -> seedOf(s).drops.any { it.offering != null } }
    val visions = found(120) { s -> engine(walker(mastered), s).atAstrolabe().also { g -> assertTrue(g.openVision(vault, g.giveLens(vault, worked).id)); g.fell(g.visionGuardian) } }
    val chance = StarOffering.guardianChance(sight(1, worked), 0.544f)
    assertEquals("$visions of 120", chance, visions / 120f, 0.13f)
    val bosses = found(80) { s -> engine(seed = s).also { g -> g.placeHero(g.aelira.pos + Vec2(3f, 0f)); g.fell(g.aelira) } }
    assertTrue("Aelira: $bosses of 80", bosses in 4..22)
    assertEquals("not before Aurelion", 0, found(40) { s -> engine(walker(aurelion = false).let { it.copy(act4 = it.act4.copy(entered = true)) }, s).also { g -> g.placeHero(g.aelira.pos + Vec2(3f, 0f)); g.fell(g.aelira) } })

    val g = engine(walker().copy(bag = List(HeroState.BAG_CAPACITY) { RiftCrests.of(5, emptyList(), 200L + it) }))
    g.placeHero(g.world.cryptReturn)
    g.dropOffering(StarOffering.OWL_INCENSE, g.pos + Vec2(0.5f, 0f))
    val drop = g.drops.single { it.offering != null }
    assertTrue(drop.isChase && drop.isCurrency && drop.chaseName == "Owl-Feather Incense" && drop.chaseColor == StarOffering.OWL_INCENSE.color)
    g.idle(240)
    assertEquals("the full bag doesn't matter", mapOf(StarOffering.OWL_INCENSE to 1), g.hero.starOfferings)
    assertEquals(HeroState.BAG_CAPACITY, g.hero.bag.size)
  }

  @Test fun thePouchAndTheGuideAreSavedAndOldSavesHaveNeither() {
    val h = walker().addOffering(StarOffering.BRAMBLE_WAX, 3).addOffering(StarOffering.STARLIGHT_COMPASS).copy(endgameGuideSeen = true)
    val text = SaveCodec.encode(h)
    assertTrue("offerings=BRAMBLE_WAX:3,STARLIGHT_COMPASS:1" in text)
    val back = SaveCodec.decode(text)!!
    assertEquals(h.starOfferings, back.starOfferings)
    assertTrue(back.endgameGuideSeen)
    val old = SaveCodec.encode(walker())
    assertFalse("nothing to say, nothing written", "offerings=" in old || "guide=" in old)
    SaveCodec.decode(old)!!.let { assertTrue(it.starOfferings.isEmpty() && !it.endgameGuideSeen) }
    assertEquals(mapOf(StarOffering.GILDED_ACORN to 2), StarOffering.decode("NO_SUCH:4,GILDED_ACORN:2,OWL_INCENSE:x,SUNSTONE_PRISM:0,BRAMBLE_WAX:-1,,STARLIGHT_COMPASS"))
    assertTrue("the last one spent leaves no trace", h.addOffering(StarOffering.STARLIGHT_COMPASS, -1).starOfferings.keys == setOf(StarOffering.BRAMBLE_WAX))
  }

  @Test fun theTrayTakesThreeDifferentOnesAndBurnsThemOnlyAsTheVisionOpens() {
    val g = engine(StarOffering.entries.drop(1).fold(walker()) { h, o -> h.addOffering(o, 2) }).atAstrolabe()
    val lens = g.giveLens(vault)
    val held = g.hero.starOfferings
    val three = setOf(StarOffering.GILDED_ACORN, StarOffering.SUNSTONE_PRISM, StarOffering.OWL_INCENSE)
    assertNotNull("four", g.visionBlocker(vault, lens.id, three + StarOffering.STARLIGHT_COMPASS))
    assertTrue("Bramble-Wax Seal" in g.visionBlocker(vault, lens.id, setOf(StarOffering.BRAMBLE_WAX))!!)
    assertFalse(g.openVision(vault, lens.id, setOf(StarOffering.BRAMBLE_WAX)))
    assertFalse("a lens for another star", g.openVision(StarChart.vision("old_quarry")!!, lens.id, three))
    assertEquals("a refusal costs nothing", held, g.hero.starOfferings)
    assertEquals(listOf(lens), g.hero.bag)
    assertTrue(g.openVision(vault, lens.id, three))
    for (o in StarOffering.entries) assertEquals(o.name, if (o == StarOffering.BRAMBLE_WAX) 0 else if (o in three) 1 else 2, g.hero.offerings(o))
    assertEquals(three, g.visionRun!!.plan.offerings)
    assertTrue(g.hero.bag.isEmpty())
    g.leaveVision()
    g.atAstrolabe()
    assertTrue("and without any", g.openVision(vault, g.giveLens(vault).id))
    assertTrue(g.visionRun!!.plan.offerings.isEmpty())
  }

  @Test fun theSummaryAddsUpLensOfferingsAndChart() {
    assertEquals(VisionSummary(0f, 0f, 0, 0), VisionSummary.of(sight(1), ChartBonus()))
    val all = sight(1, listOf(RiftModifier.PACK_SIZE, RiftModifier.LOOT_RARITY), StarOffering.BRAMBLE_WAX, StarOffering.GILDED_ACORN, StarOffering.SUNSTONE_PRISM)
    val lens = StarLens("moss_vault", listOf(RiftModifier.PACK_SIZE, RiftModifier.LOOT_RARITY)).juice
    val s = VisionSummary.of(all, mastered.bonus)
    assertEquals(35 + lens.packSize + 30 + 6.8f, s.packSize, 1e-3f)
    assertEquals(((1 + (lens.quantity + 40) / 100f) * 1.136f - 1) * 100, s.quantity, 1e-2f)
    assertEquals(50 + 35, s.rarity)
    assertEquals(lens.crests + 35, s.mapJuice)
    // What the engine goes by.
    val g = engine(walker(mastered).addOffering(StarOffering.GILDED_ACORN)).atAstrolabe()
    val before = g.magicFind()
    assertTrue(g.openVision(vault, g.giveLens(vault).id, setOf(StarOffering.GILDED_ACORN)))
    assertEquals(before + 35, g.magicFind())
  }

  @Test fun eachOfferingDoesWhatItSays() {
    fun open(o: StarOffering?, seed: Long, v: Vision = vault, mods: List<RiftModifier> = emptyList()): GameEngine {
      val g = engine(StarOffering.entries.fold(walker(every)) { h, x -> h.addOffering(x) }, seed).atAstrolabe()
      assertTrue(g.openVision(v, g.giveLens(v, mods).id, setOfNotNull(o)))
      return g
    }
    fun GameEngine.foes() = enemies.filter { it.vision && it.alive && !it.riftGuardian }
    // Bramble-Wax: fuller packs, and two more of champions, on open ground.
    val seeds = 1L..20L
    val plain = seeds.map { open(null, it) }
    val waxed = seeds.map { open(StarOffering.BRAMBLE_WAX, it) }
    val more = waxed.sumOf { it.foes().size } / plain.sumOf { it.foes().size }.toFloat()
    assertTrue("$more", more > 1.3f)
    val magic = { gs: List<GameEngine> -> gs.sumOf { g -> g.foes().count { it.rank == MonsterRank.MAGIC } } / 20f }
    assertTrue("${magic(plain)} -> ${magic(waxed)}", magic(waxed) > magic(plain) + 7f)
    // Even the largest lens on every star leaves creatures for the two packs, all of them on the floor.
    for (v in StarChart.visions) {
      val g = open(StarOffering.BRAMBLE_WAX, 3, v, listOf(RiftModifier.PACK_SIZE) + brutal.take(5))
      assertTrue(v.name, g.foes().size in 40..GameEngine.VISION_POOL && g.foes().all { g.world.zoneAt(it.pos) == Zone.STAR_VISION && !g.world.isSolidAt(it.pos) })
    }

    fun hoards(o: StarOffering?) = (1L..60L).map { s -> open(o, s).also { g -> g.fell(g.visionGuardian) }.drops.toList() }
    val base = hoards(null)
    fun List<List<com.example.froddom.engine.LootDrop>>.mean(of: (com.example.froddom.engine.LootDrop) -> Boolean) = sumOf { d -> d.count(of) } / size.toFloat()
    fun gear(i: Item?) = i != null && i.slot in Slot.GEAR && i.rarity >= Rarity.RARE
    val acorn = hoards(StarOffering.GILDED_ACORN)
    assertTrue(acorn.mean { gear(it.item) } > base.mean { gear(it.item) } + 0.9f)
    val owl = hoards(StarOffering.OWL_INCENSE)
    fun set(i: Item?) = i?.rarity == Rarity.SET
    assertEquals(2f, owl.mean { set(it.item) } / base.mean { set(it.item) }, 0.7f)
    assertTrue(owl.sumOf { d -> d.sumOf { it.shards } } > 1.15f * base.sumOf { d -> d.sumOf { it.shards } })
    assertEquals(2 * CrownRunes.guardianChance(sight(5)), CrownRunes.guardianChance(sight(5, emptyList(), StarOffering.OWL_INCENSE)), 1e-5f)
    assertEquals(0.95f, CrownRunes.guardianChance(sight(5, brutal, StarOffering.OWL_INCENSE)), 1e-5f)
    val compass = hoards(StarOffering.STARLIGHT_COMPASS)
    assertEquals(base.mean { it.orb != null } + 1f, compass.mean { it.orb != null }, 0.35f)
    assertEquals(base.mean { it.item?.lens != null } + 0.5f, compass.mean { it.item?.lens != null }, 0.2f)
    // The Prism is in the odds.
    assertEquals(0.34f * 1.35f, StarLenses.chance(StarLenses.VISION_GUARDIAN_CHANCE, sight(1, emptyList(), StarOffering.SUNSTONE_PRISM)), 1e-5f)
    assertEquals(0.24f * 1.35f, StarLenses.crestChance(StarLenses.CREST_CHANCE, sight(1, emptyList(), StarOffering.SUNSTONE_PRISM)), 1e-5f)
  }

  @Test fun noOfferingTouchesACreaturesStats() {
    fun stats(o: Set<StarOffering>): Set<Pair<Float, Float>> {
      val g = engine(StarOffering.entries.fold(walker()) { h, x -> h.addOffering(x) }).atAstrolabe()
      assertTrue(g.openVision(vault, g.giveLens(vault).id, o))
      return g.enemies.filter { it.vision && it.alive && it.rank == MonsterRank.NORMAL }.map { it.maxHp / it.type.baseHp to it.might }.toSet()
    }
    assertEquals(stats(emptySet()), stats(setOf(StarOffering.BRAMBLE_WAX, StarOffering.SUNSTONE_PRISM, StarOffering.GILDED_ACORN)))
  }

  // ============================================================== 4. The guide

  @Test fun theGuideIsThreeCardsAndIsRememberedOnce() {
    assertEquals(listOf("Shattered Crown Rifts & Upgrading Crests", "Visions & The 68-Star Chart", "Star-Offerings, Starfall & The Celestial Apex"), GuideCards.map { it.title })
    for (c in GuideCards) assertTrue(c.title, c.lines.size in 3..5 && c.lines.all { it.length <= 150 })
    val g = engine()
    assertFalse(g.hero.endgameGuideSeen)
    g.guideSeen()
    assertTrue(SaveCodec.decode(SaveCodec.encode(g.hero))!!.endgameGuideSeen)
  }

  @Test fun theOfferingsHaveTheirArt() {
    val art = listOf(File("src/commonMain/composeResources/drawable/star_offerings.webp"), File("shared/src/commonMain/composeResources/drawable/star_offerings.webp")).first { it.exists() }
    assertTrue(art.length() > 5000)
  }

  private companion object {
    /** Named Rares a hero meets on the way through a map: counted in [aHeroStillClimbsTheChart]. */
    const val NAMED = 2f
  }
}
