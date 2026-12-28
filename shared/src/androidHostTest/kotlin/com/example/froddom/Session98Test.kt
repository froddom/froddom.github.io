package com.example.froddom

import com.example.froddom.domain.AttunedStars
import com.example.froddom.domain.ChartState
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.ForgeResult
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.MapSynthesis
import com.example.froddom.domain.OrbCrafting
import com.example.froddom.domain.OrbPouch
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RiftCrest
import com.example.froddom.domain.RiftCrests
import com.example.froddom.domain.RiftJuice
import com.example.froddom.domain.RiftModifier
import com.example.froddom.domain.RiftPlan
import com.example.froddom.domain.Rifts
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.Slot
import com.example.froddom.domain.StarChart
import com.example.froddom.domain.StarLens
import com.example.froddom.domain.StarLenses
import com.example.froddom.domain.StarOffering
import com.example.froddom.domain.StarTier
import com.example.froddom.domain.Starfall
import com.example.froddom.domain.StarfallFate
import com.example.froddom.domain.Stats
import com.example.froddom.domain.Unlock
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hit
import com.example.froddom.engine.MonsterRank
import com.example.froddom.engine.Vec2
import kotlin.math.roundToInt
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 98: Attuned Stars, the Orb of Starfall and its Star-Seal, and the Sundered Guard. */
class Session98Test {
  private val brutal = RiftModifier.entries.filter { it.brutal }
  private val worked = listOf(RiftModifier.REFLECT_PHYSICAL, RiftModifier.MONSTER_CRIT, RiftModifier.MONSTER_LIFE, RiftModifier.PACK_SIZE)
  private val vault = StarChart.vision("moss_vault")!!

  private fun lit(n: Int) = ChartState(StarChart.visions.take(n).map { it.id }.toSet(), n)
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
  private fun crest(tier: Int, mods: List<RiftModifier> = worked, fate: StarfallFate? = null) =
    RiftCrests.of(tier, emptyList(), 1L).copy(rarity = Rarity.RARE, crest = RiftCrest(tier, mods, fate))
  private fun lens(id: String, mods: List<RiftModifier> = worked, fate: StarfallFate? = null) =
    StarLenses.of(StarChart.vision(id)!!, emptyList(), 2L).copy(rarity = Rarity.RARE, lens = StarLens(id, mods, fate))
  private fun rift(tier: Int, mods: List<RiftModifier> = worked, fate: StarfallFate? = null) = Rifts.fromCrest(crest(tier, mods, fate), 50, 1L)!!
  private fun sight(id: String, mods: List<RiftModifier> = worked, fate: StarfallFate? = null) = StarChart.plan(lens(id, mods, fate), 50)!!

  // ============================================================== 1. Attuned Stars

  @Test fun slotsOpenAtTwentyFortyAndSixtyStars() {
    for ((n, slots, next) in listOf(Triple(0, 0, 20), Triple(19, 0, 20), Triple(20, 1, 40), Triple(39, 1, 40), Triple(40, 2, 60), Triple(59, 2, 60), Triple(60, 3, null), Triple(68, 3, null))) {
      assertEquals("$n lit", slots, AttunedStars.slots(lit(n)))
      assertEquals("$n lit", next, AttunedStars.nextAt(lit(n)))
    }
  }

  private fun HeroState.with(vararg stars: Int): HeroState = stars.fold(this) { h, i -> AttunedStars.toggled(h, StarChart.visions[i])!! }

  @Test fun onlyLitStarsAndNeverMoreThanThereAreSlots() {
    val stars = StarChart.visions
    assertNull("no slot yet", AttunedStars.toggled(walker(lit(19)), stars[0]))
    val one = walker(lit(20))
    assertNull("a dark star", AttunedStars.toggled(one, stars[30]))
    assertEquals(listOf(3), one.with(3).attunedStars)
    assertNull("the one slot is taken", AttunedStars.toggled(one.with(3), stars[4]))
    assertEquals("let go, and another", listOf(4), one.with(3, 3, 4).attunedStars)
    val all = walker(lit(68)).with(5, 60, 12)
    assertEquals(listOf(5, 60, 12), all.attunedStars)
    assertNull("never a fourth", AttunedStars.toggled(all, stars[1]))
    assertNotNull(AttunedStars.blocker(all, stars[1]))
    val g = engine(one)
    assertTrue(g.toggleAttuned(stars[3]) && !g.toggleAttuned(stars[4]) && AttunedStars.has(g.hero, stars[3]))
    g.atAstrolabe()
    assertTrue(g.openVision(stars[1], g.giveLens(stars[1]).id))
    g.fell(g.visionGuardian)
    assertEquals("a cleared Vision keeps them", listOf(3), g.hero.attunedStars)
    assertTrue(g.toggleAttuned(stars[3]) && g.hero.attunedStars.isEmpty())
  }

  @Test fun attunedStarsAreSavedByIdAndOldSavesHaveNone() {
    val ids = StarChart.visions.map { it.id }
    val h = walker(lit(60)).with(7, 2)
    val text = SaveCodec.encode(h)
    assertTrue("attuned=${ids[7]},${ids[2]}\n" in text)
    assertEquals(listOf(7, 2), SaveCodec.decode(text)!!.attunedStars)
    val old = SaveCodec.encode(walker(lit(60)))
    assertFalse("nothing to say, nothing written", "attuned=" in old)
    assertTrue(SaveCodec.decode(old)!!.attunedStars.isEmpty())
    // What can't be so: a dark star, an unknown one, one twice, more than there are slots for.
    assertEquals(listOf(1, 2), AttunedStars.decode("${ids[50]},no_such_star,${ids[1]},${ids[1]},${ids[2]},${ids[3]}", lit(40)))
  }

  @Test fun anAttunedStarIsShownThreeTimesAsOften() {
    val five = StarChart.ofTier(5)
    val h = walker(lit(68)).with(StarChart.index(five[1]))
    assertEquals(listOf(1, 3, 1, 1, 1), five.map { StarLenses.weight(h, it, null) })
    val r = Random(5)
    val got = List(14_000) { StarLenses.pick(h, 5, r) }.groupingBy { it }.eachCount()
    for (v in five) assertEquals(v.name, (if (v == five[1]) 3f else 1f) / 7f, got.getValue(v) / 14_000f, 0.02f)
    assertTrue("only within its tier", List(500) { StarLenses.pick(h, 6, r) }.all { it.tier == 6 })
    // On top of the weights there were: were a dark star attuned, it would count nine times.
    val dark = walker(ChartState(StarChart.visions.filter { it.tier <= 5 }.map { it.id }.toSet(), 9)).copy(attunedStars = listOf(StarChart.index(StarChart.ofTier(6)[0])))
    assertEquals(listOf(9, 3, 3, 3), StarChart.ofTier(6).map { StarLenses.weight(dark, it, null) })
    // Nobody attuned: the same picks as ever from the same stream.
    assertEquals(List(50) { i -> five.random(Random(i)) }, List(50) { i -> StarLenses.pick(walker(lit(68)), 5, Random(i)) })
  }

  // ============================================================== 2. The Orb of Starfall

  @Test fun theFourFatesComeAtTheirOdds() {
    val r = Random(3)
    fun share(tier: Int) = List(20_000) { Starfall.roll(tier, r) }.groupingBy { it }.eachCount().mapValues { it.value / 20_000f }
    val low = share(9)
    for ((f, p) in listOf(StarfallFate.SUPERNOVA to 0.25f, StarfallFate.ASCENSION to 0.25f, StarfallFate.UNCHANGED to 0.30f, StarfallFate.VOID_FRACTURE to 0.20f)) assertEquals(f.name, p, low.getValue(f), 0.012f)
    assertEquals(4, low.size)
    val top = share(15)
    assertEquals(0.25f, top.getValue(StarfallFate.ZENITH), 0.012f)
    assertFalse(StarfallFate.ASCENSION in top)
  }

  @Test fun aSupernovaAddsTwoModifiersPastTheCap() {
    val r = Random(1)
    for (n in 4..6) for (item in listOf(crest(7, brutal.take(n)), lens("moss_vault", brutal.take(n)))) {
      val made = Starfall.sealed(item, StarfallFate.SUPERNOVA, walker(), r)
      val mods = (made.crest?.mods ?: made.lens?.mods)!!
      assertEquals(n + 2, mods.distinct().size)
      assertEquals("the old ones stay", brutal.take(n), mods.take(n))
      val juice = (made.crest?.juice ?: made.lens?.juice)!!
      val plain = RiftJuice.of(mods)
      assertEquals(plain.copy(quantity = plain.quantity + 25, crests = plain.crests + 30), juice)
    }
  }

  @Test fun anAscensionRaisesTheTier() {
    val r = Random(2)
    val c = Starfall.sealed(crest(7), StarfallFate.ASCENSION, walker(), r)
    assertEquals(RiftCrest(8, worked, StarfallFate.ASCENSION), c.crest)
    assertEquals("Rift Crest (Tier 8)" to RiftCrests.itemLevel(8), c.name to c.itemLevel)
    assertEquals(RiftJuice.of(worked), c.crest!!.juice)
    val l = Starfall.sealed(lens("moss_vault"), StarfallFate.ASCENSION, walker(lit(5)), r)
    assertEquals(2, l.lens!!.vision.tier)
    assertTrue("a star the hero can open", StarChart.open(lit(5), l.lens!!.vision))
    assertEquals(StarLenses.name(l.lens!!.vision), l.name)
    assertEquals(worked, l.lens!!.mods)
  }

  @Test fun atTierFifteenItRerollsWithNumbersAQuarterHigher() {
    val z = Starfall.sealed(crest(15), StarfallFate.ZENITH, walker(), Random(4)).crest!!
    assertEquals(15 to 4, z.tier to z.mods.size)
    fun up(n: Int) = (n * 1.25f).roundToInt()
    RiftJuice.of(z.mods).let { assertEquals(RiftJuice(up(it.quantity), up(it.packSize), up(it.runes), up(it.crests)), z.juice) }
    assertEquals("+44% Pack Size", RiftModifier.PACK_SIZE.labelAt(1.25f))
    assertEquals("+1 Champ Mod", RiftModifier.CHAMPION_MODS.shortAt(1.25f))
    for (m in RiftModifier.entries) assertEquals(m.label, m.labelAt(1f))
    val p = rift(15, RiftModifier.entries.take(6), StarfallFate.ZENITH)
    assertEquals(1.5f, p.mult(RiftModifier.MONSTER_LIFE, RiftModifier.LIFE_MULT), 1e-5f)
    assertEquals(0.75f, rift(15, listOf(RiftModifier.TEMPORAL_CHAINS), StarfallFate.ZENITH).mult(RiftModifier.TEMPORAL_CHAINS, RiftModifier.CHAINS_SCALE), 1e-5f)
    assertEquals(63, p.lootRarity)
    assertEquals(44 + p.juice.packSize, p.packPct)
    // And in play: the same Crest, struck and not.
    fun foes(fate: StarfallFate?): Enemy {
      val g = engine(walker().copy(bag = listOf(crest(15, listOf(RiftModifier.MONSTER_LIFE), fate).copy(id = 90L)))).atStone()
      assertTrue(g.insertCrest(90L) && g.openRift())
      return g.enemies.first { it.rift && it.alive && it.rank == MonsterRank.NORMAL }
    }
    assertEquals(1.5f / 1.4f, foes(StarfallFate.ZENITH).riftHpMul / foes(null).riftHpMul, 1e-3f)
  }

  @Test fun unchangedAddsFifteenJuice() {
    val made = Starfall.sealed(crest(9), StarfallFate.UNCHANGED, walker(), Random(1))
    assertEquals(RiftCrest(9, worked, StarfallFate.UNCHANGED), made.crest)
    assertEquals(RiftJuice.of(worked).let { it.copy(crests = it.crests + 15) }, made.crest!!.juice)
  }

  @Test fun theVoidRollsSixModifiersThreeOfThemDangerousAndDoublesTheJuice() {
    val r = Random(6)
    val dangerous = setOf(RiftModifier.REFLECT_PHYSICAL, RiftModifier.NO_REGEN, RiftModifier.SUNDERED_GUARD, RiftModifier.SPORE_MINES, RiftModifier.MONSTER_CRIT, RiftModifier.TEMPORAL_CHAINS)
    val seen = mutableSetOf<RiftModifier>()
    repeat(300) {
      val c = Starfall.sealed(crest(11), StarfallFate.VOID_FRACTURE, walker(), r).crest!!
      assertEquals(6, c.mods.distinct().size)
      assertTrue(c.mods.count { it in dangerous } >= 3)
      assertEquals(RiftJuice.of(c.mods).let { it.copy(crests = it.crests * 2) }, c.juice)
      seen += c.mods
    }
    assertEquals(RiftModifier.entries.toSet(), seen)
  }

  @Test fun aSealIsForGoodAndOnlyForRareMaps() {
    val pouch = OrbPouch(CraftOrb.entries.associateWith { 5 })
    val magic = RiftCrests.of(8, worked.take(1), 11L)
    val white = RiftCrests.of(8, emptyList(), 12L)
    val rare = RiftCrests.of(8, worked, 13L)
    val sight = StarLenses.of(vault, worked, 14L)
    val gear = LootGenerator(Random(1)).roll(20, Rarity.RARE, slot = Slot.CHEST)
    val h = walker().copy(bag = listOf(magic, white, rare, sight, gear), orbs = pouch)
    for (i in listOf(magic, white, gear)) assertNotNull(i.name, OrbCrafting.restriction(CraftOrb.STARFALL, i))
    for (i in listOf(rare, sight)) {
      val done = OrbCrafting.craft(h, i.id, CraftOrb.STARFALL, LootGenerator(Random(5))) as ForgeResult.Success
      assertEquals(4, done.hero.orbs[CraftOrb.STARFALL])
      assertTrue(done.item.crest?.starSealed ?: done.item.lens!!.starSealed)
      assertEquals(Rarity.RARE, done.item.rarity)
      for (o in CraftOrb.entries) {
        assertTrue("$o", "Star-Sealed" in OrbCrafting.restriction(o, done.item)!!)
        assertTrue(OrbCrafting.craft(done.hero, i.id, o, LootGenerator(Random(5))) is ForgeResult.Failure)
      }
    }
    assertFalse(CraftOrb.STARFALL.forSale)
    // Three into one takes a sealed map last.
    val sealed = crest(8, worked, StarfallFate.UNCHANGED)
    val more = List(3) { RiftCrests.of(8, worked, 20L + it) }
    assertTrue(sealed !in MapSynthesis.crests(walker().copy(bag = listOf(sealed) + more), 8)!!)
  }

  @Test fun aStarfallInTheAltarChangesTheRiftOnOffer() {
    val fates = (1L..40L).map { seed ->
      val g = engine(walker().copy(orbs = OrbPouch().add(CraftOrb.STARFALL)), seed).atStone()
      val c = g.giveCrest(9, worked)
      assertTrue(g.insertCrest(c.id))
      assertTrue(g.craftOrb(c, CraftOrb.STARFALL) is ForgeResult.Success)
      val now = g.hero.bag.single().crest!!
      assertEquals(now, g.riftPlan!!.crest)
      assertTrue(g.openRift())
      assertEquals(now.juice, g.riftRun!!.plan.juice)
      assertEquals(now.mods, g.riftRun!!.plan.modifiers)
      now.fate!!
    }.toSet()
    assertEquals(setOf(StarfallFate.SUPERNOVA, StarfallFate.ASCENSION, StarfallFate.UNCHANGED, StarfallFate.VOID_FRACTURE), fates)
  }

  @Test fun eightModifiersAreAMapThatCanBePlayed() {
    val eight = brutal + RiftModifier.PACK_SIZE + RiftModifier.MONSTER_SPEED
    for (seed in 1L..4L) {
      val l = lens("last_horizon", eight, StarfallFate.SUPERNOVA).copy(id = 90L)
      val g = engine(walker(lit(68)).copy(bag = listOf(l)), seed).atAstrolabe()
      assertTrue(g.openVision(l.lens!!.vision, 90L))
      val foes = g.enemies.filter { it.vision && it.alive && !it.riftGuardian }
      assertTrue("${foes.size}", foes.size in 40..GameEngine.VISION_POOL && foes.none { g.world.isSolidAt(it.pos) })
      g.fell(g.visionGuardian)
      assertEquals(StarTier.RARE, g.hero.chart.tier("last_horizon"))
    }
  }

  @Test fun theSealIsSavedAndOldMapsHaveNone() {
    val eight = brutal + RiftModifier.PACK_SIZE + RiftModifier.MONSTER_SPEED
    val maps = StarfallFate.entries.flatMap { f -> val m = if (f == StarfallFate.SUPERNOVA) eight else worked; listOf(crest(15, m, f), lens("last_horizon", m, f)) } + crest(9) + lens("moss_vault")
    val h = walker().copy(bag = maps.mapIndexed { i, m -> m.copy(id = 1L + i) }, orbs = OrbPouch().add(CraftOrb.STARFALL, 3))
    val back = SaveCodec.decode(SaveCodec.encode(h))!!
    assertEquals(h.bag.map { it.crest to it.lens }, back.bag.map { it.crest to it.lens })
    assertEquals(3, back.orbs[CraftOrb.STARFALL])
    assertEquals("nothing new on a map without a seal", "9:" + worked.joinToString(".") { it.name }, RiftCrest(9, worked).encode())
    assertFalse(RiftCrest.decode("9:NO_REGEN")!!.starSealed)
    assertEquals("v0.72's third field is no seal", RiftCrest(9, listOf(RiftModifier.NO_REGEN)), RiftCrest.decode("9:NO_REGEN:12.4"))
    assertEquals("six without a Supernova", 6, RiftCrest.decode("9:" + eight.joinToString(".") { it.name })!!.mods.size)
  }

  @Test fun guardiansAndTheLastBossesLeaveThem() {
    assertEquals(0.10f, Starfall.guardianChance(sight("moss_vault", emptyList())), 1e-6f)
    assertEquals(0.06f, Starfall.guardianChance(rift(5, emptyList())), 1e-6f)
    assertEquals(0f, Starfall.guardianChance(RiftPlan(4, com.example.froddom.domain.RiftBiome.THORNWILD, emptyList(), 1L)), 0f)
    val j = RiftJuice.of(worked).crests
    assertEquals(0.10f * (1 + j / 100f), Starfall.guardianChance(sight("moss_vault")), 1e-6f)
    assertEquals(0.06f * (1 + j / 100f), Starfall.guardianChance(rift(12)), 1e-6f)
    fun found(runs: Int, play: (GameEngine) -> Unit, aurelion: Boolean = true) =
      (1L..runs).count { s -> engine(walker(aurelion = aurelion).let { it.copy(act4 = it.act4.copy(entered = true)) }, s).also(play).drops.any { it.orb == CraftOrb.STARFALL } } / runs.toFloat()
    assertEquals(Starfall.guardianChance(sight("moss_vault")), found(240, { g -> g.atAstrolabe(); assertTrue(g.openVision(vault, g.giveLens(vault, worked).id)); g.fell(g.visionGuardian) }), 0.085f)
    for (boss in listOf<(GameEngine) -> Enemy>({ it.aelira }, { it.malakor })) {
      val slay = { g: GameEngine -> g.placeHero(boss(g).pos + Vec2(3f, 0f)); g.fell(boss(g)) }
      assertEquals(0.12f, found(240, slay), 0.07f)
      assertEquals("not before the Astrolabe wakes", 0f, found(60, slay, aurelion = false), 0f)
    }
  }

  // ============================================================== 3. The tray's line

  @Test fun theTraySaysWhatItsOfferingsAdd() {
    assertEquals("", StarOffering.summary(emptySet()))
    assertEquals("+30% Pack Size · +40% Item Quantity · +35% Loot Rarity · +35% Map Juice (J)", StarOffering.summary(setOf(StarOffering.BRAMBLE_WAX, StarOffering.GILDED_ACORN, StarOffering.SUNSTONE_PRISM)))
    assertEquals("2× Crown-Rune/Set · Extra Guardian Lens", StarOffering.summary(setOf(StarOffering.OWL_INCENSE, StarOffering.STARLIGHT_COMPASS)))
    for (a in StarOffering.entries) for (b in StarOffering.entries) for (c in StarOffering.entries) assertTrue(StarOffering.summary(setOf(a, b, c), short = true).length <= 56)
  }

  // ============================================================== 4. Sundered Guard

  @Test fun sunderedGuardTakesFromArmourAndBlock() {
    assertEquals("its old place", 8, RiftModifier.SUNDERED_GUARD.ordinal)
    assertEquals(RiftJuice(18, 8, 26, 20), RiftModifier.SUNDERED_GUARD.pays)
    assertEquals("maps saved under its old name", listOf(RiftModifier.SUNDERED_GUARD, RiftModifier.NO_REGEN), RiftCrest.decode("9:LESS_RESISTANCE.NO_REGEN")!!.mods)
    assertEquals(listOf(RiftModifier.SUNDERED_GUARD), StarLens.decode("moss_vault:LESS_RESISTANCE")!!.mods)
    fun inRift(mods: List<RiftModifier>, worn: Stats): GameEngine {
      val chest = LootGenerator(Random(1)).roll(20, Rarity.RARE, slot = Slot.CHEST).copy(implicit = worn, affixes = emptyList())
      val g = engine(walker().let { it.copy(equipment = it.equipment.equip(chest).first) }).atStone()
      assertTrue(g.insertCrest(g.giveCrest(6, mods).id) && g.openRift())
      return g
    }
    // Armour: exactly what three quarters of it lets through. Damage Reduction counts in full.
    fun taken(mods: List<RiftModifier>, worn: Stats) = inRift(mods, worn).let { g -> val b = g.hp; var n = 0; while (g.hp == b && n++ < 50) g.hurtHero(4000f, null); g.stats.armour to b - g.hp }
    val worn = Stats(armour = 600, damageReductionPct = 20)
    val (armour, plain) = taken(emptyList(), worn)
    val (_, sundered) = taken(listOf(RiftModifier.SUNDERED_GUARD), worn)
    assertEquals(CombatEngine.mitigate(4000f, (armour * 0.75f).roundToInt()) / CombatEngine.mitigate(4000f, armour), sundered / plain, 0.01f)
    // Block: ten points lower.
    fun blocked(mods: List<RiftModifier>): Float {
      val g = inRift(mods, Stats(blockChance = 30))
      val n = 6000
      return (1..n).count { g.hp = g.stats.maxHp.toFloat(); val b = g.hp; g.hurtHero(4000f, null); g.hp == b } / n.toFloat()
    }
    assertEquals(0.10f, blocked(emptyList()) - blocked(listOf(RiftModifier.SUNDERED_GUARD)), 0.03f)
  }
}
