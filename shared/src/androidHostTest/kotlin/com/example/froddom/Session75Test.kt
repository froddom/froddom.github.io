package com.example.froddom

import com.example.froddom.engine.ActPressure
import com.example.froddom.domain.Act2State
import com.example.froddom.domain.Blacksmith
import com.example.froddom.domain.ChartState
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.CrownRunes
import com.example.froddom.domain.ForgeAction
import com.example.froddom.domain.ForgeResult
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.ItemSet
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.OrbCrafting
import com.example.froddom.domain.OrbPouch
import com.example.froddom.domain.PassiveTree
import com.example.froddom.domain.Progression
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RiftCrests
import com.example.froddom.domain.Rifts
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SetPiece
import com.example.froddom.domain.Slot
import com.example.froddom.domain.StarChart
import com.example.froddom.domain.StarLenses
import com.example.froddom.domain.Stats
import com.example.froddom.domain.StoryState
import com.example.froddom.domain.UniqueItems
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.GameEvent
import com.example.froddom.engine.Hit
import com.example.froddom.engine.MonsterRank
import com.example.froddom.engine.Vec2
import com.example.froddom.sim.BuildPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt
import kotlin.random.Random

/** Session 75: the Sets' own levels, weights and rules, the endgame Sets, XP by level difference, and the Rifts' and Star Chart's new levels and gates. */
class Session75Test {
  private val early = ItemSet.entries.filter { !it.endgame }
  private val late = ItemSet.entries.filter { it.endgame }
  private fun gen(seed: Int = 1) = LootGenerator(Random(seed)).also { it.ceiling = 50 }
  private fun crowned(level: Int = 42) = endgameHero(level).copy(story = StoryState(crownReforged = true), act2 = Act2State(descentOpen = true, introSeen = true, vesperaSlain = true), forgeShards = 5000, gold = 1_000_000)
  private fun GameEngine.fell(e: Enemy) = damageEnemy(e, Hit(1e9f, false), lifeOnHit = false)

  // ============================================================== 1. Sets: levels and weights

  @Test fun everySetHasItsOwnLevels() {
    assertEquals(mapOf("MARMALADE_SUNDAY_BEST" to 5..22, "BURROW_MASTER_NIGHTWEAR" to 5..22, "BEARIUM_PATCHWORK_REGALIA" to 5..22, "NIGHT_WEASEL_WHISPER" to 8..24), early.associate { it.name to it.window })
    assertTrue(late.size == 4 && late.all { it.window == 35..50 })
    for (group in listOf(early, late)) assertEquals("one for every class", HeroClass.entries.toSet(), group.map { it.forClass }.toSet())
    for (level in 1..50) {
      val can = ItemSet.droppableAt(level)
      assertEquals("iLvl $level", ItemSet.entries.filter { level >= it.minItemLevel && level <= it.maxItemLevel }, can)
      val got = gen(level).let { g -> List(200) { g.rollSetItem(level) } }
      assertTrue(got.all { it.itemLevel == level })
      assertEquals("iLvl $level: only these fall, and a Rare where there are none", can.toSet(), got.mapNotNull { it.set }.toSet())
      if (can.isEmpty()) assertTrue(got.all { it.rarity == Rarity.RARE })
    }
    assertTrue("no early Set in the endgame, no endgame Set in Acts I and II", early.none { it in ItemSet.droppableAt(35) } && late.none { it in ItemSet.droppableAt(24) })
  }

  @Test fun commonPiecesFallFourTimesAsOftenAsTheChase() {
    for (s in late) {
      val chase = s.pieces.single { it.weight == SetPiece.CHASE }
      assertTrue("${s.name}: a weapon or a chest", chase.slot == Slot.MAIN_HAND || chase.slot == Slot.CHEST)
      assertEquals("the common ones: boots, gauntlets, helm", setOf(Slot.BOOTS, Slot.RING, Slot.HEAD), s.pieces.filter { it.weight == SetPiece.CORE }.map { it.slot }.toSet())
      val g = gen(3)
      val n = 13_000
      val got = List(n) { g.rollSetItem(44, s).name }.groupingBy { it }.eachCount()
      for (p in s.pieces) assertEquals(p.name, p.weight / 3.25f, got.getValue(p.name) / n.toFloat(), 0.015f)
    }
    assertTrue("an early set has no chase", early.all { s -> s.pieces.all { it.weight == SetPiece.CORE } })
  }

  @Test fun theHerosOwnSetIsLikelier() {
    val r = Random(8)
    val mine = List(6000) { ItemSet.pickAt(44, HeroClass.WARLOCK, r)!! }.count { it.forClass == HeroClass.WARLOCK } / 6000f
    assertEquals(0.5f, mine, 0.03f)
    assertNull(ItemSet.pickAt(30, HeroClass.WARLOCK, r))
  }

  @Test fun endgamePiecesAreRealGearWithFourFixedLinesAndThreeBonuses() {
    for (s in late) {
      assertEquals(listOf(2, 3, 4), s.bonuses.map { it.pieces })
      var h = hero(s.forClass, 50)
      for ((n, p) in s.pieces.withIndex()) {
        val i = gen(n).setItem(p, 50)
        assertEquals(p.affixes, i.affixes.map { it.type })
        assertEquals(4, i.affixes.toSet().size)
        i.affixes.forEach { a -> assertTrue("${p.name} ${a.type}", a.value in LootGenerator.itemAffixRange(i, a.type)) }
        assertEquals(p.slot, i.slot)
        h = h.copy(bag = listOf(i))
        assertNull("${s.forClass} can wear ${p.name}", h.equipBlocker(i))
        h = h.equip(i)!!
        assertEquals(s.bonuses.filter { it.pieces <= n + 1 }.fold(Stats.ZERO) { a, b -> a + b.stats }, ItemSet.bonus(h.equipment))
      }
      assertEquals(h.equipment, SaveCodec.decode(SaveCodec.encode(h))!!.equipment)
    }
  }

  // ============================================================== 2. Sets: temper, runes and no orbs

  @Test fun aSetPieceCanBeTemperedButNoOrbWorksOnIt() {
    for (s in ItemSet.entries) {
      val item = gen(4).setItem(s.pieces.last(), s.maxItemLevel)
      val h = crowned(50).copy(profile = hero(s.forClass).profile, bag = listOf(item), orbs = OrbPouch(CraftOrb.entries.associateWith { 9 }))
      for (orb in CraftOrb.entries) {
        assertEquals(OrbCrafting.SET_PIECE, OrbCrafting.restriction(orb, item))
        assertTrue("$orb", OrbCrafting.craft(h, item.id, orb, gen()) is ForgeResult.Failure)
      }
      assertNull(Blacksmith.blocker(ForgeAction.TEMPER, item, h))
      var now = h
      repeat(Blacksmith.maxTemper(item)) { now = (Blacksmith.forge(now, item.id, ForgeAction.TEMPER, Random(1)) as ForgeResult.Success).hero }
      val done = now.bag.single()
      assertTrue(done.temperPct > 0 && done.stats != item.stats)
      assertEquals(item.affixes, done.affixes)
      assertEquals(s, done.set)
    }
    // A Relic still takes the Moonstone, and only that.
    val relic = gen().roll(20, Rarity.RELIC)
    assertEquals(listOf(CraftOrb.MOONSTONE), CraftOrb.entries.filter { OrbCrafting.restriction(it, relic) == null })
  }

  /** Froddom's sockets are the Passive Web's: a Crown-Rune there and a Set worn add up, neither in the other's way. */
  @Test fun runesInTheWebsSocketsWorkBesideASet() {
    val s = ItemSet.DAWNGUARD_VIGIL
    val g = gen(6)
    var h = hero(s.forClass, 50)
    for (p in s.pieces) { val i = g.setItem(p, 50); h = h.copy(bag = listOf(i)).equip(i)!! }
    val socket = PassiveTree.sockets.first()
    val bare = h.copy(passives = h.passives + socket.beside.first().nodeId)
    val rune = CrownRunes.roll(com.example.froddom.domain.CrownRune.entries.first(), 50, Rarity.RARE, 990L, Random(3))
    val set = bare.copy(runes = mapOf(socket.id to rune))
    assertTrue("the rune adds its lines", set.stats != bare.stats)
    assertEquals(ItemSet.bonus(bare.equipment), ItemSet.bonus(set.equipment))
    assertEquals(4, set.equipment.piecesOf(s))
  }

  // ============================================================== 3. Sets: how strong

  /** Measured with the bot's own gear score, on heroes in good Rares (best of 8 a slot) and in top ones (five affixes, best of 60). */
  @Test fun setsAreStrongForTheirLevelsButNotPastTopRares() {
    class Worth(val two: Float, val whole: Float, val wholeOnCrafted: Float)
    fun worth(p: BuildPreset, set: ItemSet, level: Int, r: Random): Worth {
      val g = LootGenerator(r).also { it.ceiling = 50 }
      fun dressed(n: Int, crafted: Boolean): HeroState {
        var h = hero(p.heroClass, level).copy(act2 = Act2State(vesperaSlain = true)).riftsOpen()
        repeat(2) {
          for (slot in Slot.GEAR) {
            val pool = List(n) { g.roll(level, Rarity.RARE, slot) }.filter { it.rarity == Rarity.RARE }
              .map { i -> if (crafted) generateSequence(i) { OrbCrafting.apply(CraftOrb.EXALT, it, g) }.first { it.affixes.size >= 5 } else i }.filter { h.canEquip(it) }
            val best = pool.maxByOrNull { p.gain(h, it) } ?: continue
            if (p.gain(h, best) > 0f) h = h.copy(bag = listOf(best)).equip(best)!!.copy(bag = emptyList())
          }
        }
        return h
      }
      fun gain(h: HeroState, k: Int) = p.total(set.pieces.take(k).fold(h) { was, piece -> g.setItem(piece, level).let { was.copy(bag = listOf(it)).equip(it)!!.copy(bag = emptyList()) } }) - p.total(h)
      val good = dressed(8, false)
      return Worth(gain(good, 2), gain(good, set.pieces.size), gain(dressed(60, true), set.pieces.size))
    }
    val r = Random(5)
    for ((level, sets) in listOf(16 to early, 44 to late)) for (s in sets) {
      val w = BuildPreset.ALL.filter { it.heroClass == s.forClass }.map { worth(it, s, level, r) }
      val (two, whole, top) = Triple(w.map { it.two }.average(), w.map { it.whole }.average(), w.map { it.wholeOnCrafted }.average())
      println("%-28s Lv %d: 2 pieces %+.2f, whole %+.2f, whole against five-affix Rares %+.2f".format(s.name, level, two, whole, top))
      assertTrue("${s.name}: two pieces hold their own ($two)", two > -0.15)
      assertTrue("${s.name}: whole it is a real step up ($whole)", whole > 0.3)
      assertTrue("${s.name}: about level with top Rares, not past them ($top)", top in -0.45..0.35)
    }
  }

  // ============================================================== 4. Uniques

  @Test fun uniquesCoverEveryLevelAndSlot() {
    println("Uniques by iLvl: " + (1..50).map { UniqueItems.eligible(it).size })
    for (l in 1..50) for (slot in Slot.GEAR) assertTrue("iLvl $l, $slot", UniqueItems.eligible(l, slot).isNotEmpty())
    for (l in 4..50) assertTrue("iLvl $l", UniqueItems.eligible(l).size >= 2)
    for (n in listOf("The Hearth-Warden's Mantle", "The Lantern-Keeper's Promise", "The Starfarer's Coat", "The Falling Star's Tail")) {
      val u = UniqueItems.ALL.single { it.displayName == n }
      val i = gen(2).unique(u, u.minItemLevel)
      assertEquals(u, UniqueItems.of(i))
      val h = hero(level = 50).copy(bag = listOf(i))
      assertEquals(h, SaveCodec.decode(SaveCodec.encode(h)))
    }
  }

  // ============================================================== 5. XP by level difference

  @Test fun xpFallsOffFromTwoLevelsBelowTheHero() {
    val steps = mapOf(5 to 1f, 1 to 1f, 0 to 1f, -1 to 1f, -2 to 0.5f, -3 to 0.25f, -4 to 0.1f, -5 to 0.1f, -40 to 0.1f)
    for ((d, kept) in steps) for (hero in listOf(41, 50)) assertEquals("$d at Lv $hero", kept, Progression.levelGapXp(hero + d, hero), 0f)
    assertEquals("elites and bosses above the hero pay a tenth more", 1.1f, Progression.levelGapXp(43, 42, elite = true), 1e-6f)
    for ((d, kept) in steps) if (d <= 0) assertEquals("but not level with them or under", kept, Progression.levelGapXp(42 + d, 42, elite = true), 0f)
  }

  @Test fun everyKillInTheGameFollowsIt() {
    fun paid(level: Int, rank: MonsterRank = MonsterRank.NORMAL, foe: (GameEngine) -> Enemy): Pair<Int, Int> {
      val g = plainEngine(crowned(level))
      val e = foe(g)
      if (rank != MonsterRank.NORMAL) e.promote(rank, emptyList(), "Test")
      return g.killXp(e) to e.level
    }
    val wild = { g: GameEngine -> g.starfallKeepers().first { !it.isChampion } }
    val lv = paid(42, foe = wild).second
    val full = paid(lv, foe = wild).first
    for ((d, kept) in listOf(1 to 1f, 2 to 0.5f, 3 to 0.25f, 4 to 0.1f, 6 to 0.1f)) assertEquals("$d above", full * kept, paid(lv + d + ActPressure.ACT_IV.slack, // Session 79
      foe = wild).first.toFloat(), 1f)
    val champion = paid(lv, MonsterRank.RARE, wild).first
    assertEquals(champion * 1.1f, paid(lv - 1, MonsterRank.RARE, wild).first.toFloat(), 1f)
    val boss = { g: GameEngine -> g.aelira }
    assertEquals(paid(44, foe = boss).first * 1.1f, paid(43, foe = boss).first.toFloat(), 1f)
    assertEquals(paid(44, foe = boss).first * 0.1f, paid(48 + ActPressure.ACT_IV.slack, foe = boss).first.toFloat(), 1f)
  }

  // ============================================================== 6. Rift levels and gates

  @Test fun theLadderRunsFrom38To54() {
    assertEquals(listOf(38, 39, 41, 42), (1..4).map { Rifts.monsterLevel(it) })
    assertEquals((43..52).toList() + 54, (5..15).map { Rifts.monsterLevel(it) })
    for (t in 1..15) {
      assertEquals(minOf(50, Rifts.monsterLevel(t)), Rifts.itemLevel(t))
      assertEquals(Rifts.monsterLevel(t) - 5, Rifts.itemFloor(t))
    }
    assertEquals(45, StarChart.monsterLevel(1))
    assertEquals(55, StarChart.monsterLevel(15))
    (1..15).map { StarChart.monsterLevel(it) }.zipWithNext { a, b -> assertTrue(b >= a) }
  }

  @Test fun tiersOneToFourOpenWhenSolariusFalls() {
    val before = crowned()
    assertFalse(Rifts.unlocked(before))
    assertEquals(0, Rifts.maxTier(before))
    for (t in 1..15) assertEquals(Rifts.COLD, Rifts.blocker(before, t, false))
    val g = plainEngine(before.copy(act3 = before.act3.copy(ascended = true, climbed = true, corvusSlain = true, summited = true)))
    g.placeHero(g.solarius.pos + Vec2(3f, 0f))
    g.fell(g.solarius)
    assertTrue(g.hero.act3.solariusSlain)
    assertTrue(g.events.any { it is GameEvent.Banner && "Tiers 1–4" in (it.sub ?: "") })
    assertTrue("no Crest or lens yet", g.drops.none { it.item?.isMap == true })
    for (t in 1..4) assertNull("Tier $t", Rifts.blocker(g.hero, t, false))
    for (t in 5..15) assertTrue("Aurelion" in Rifts.blocker(g.hero, t, false)!!)
    assertEquals(5..15, Rifts.lockedTiers(g.hero))
    assertFalse(StarChart.awake(g.hero))
    g.placeHero(g.world.riftStone + Vec2(0f, 1f))
    for (t in 1..4) assertEquals(t, g.selectRiftTier(t).tier)
    assertEquals("held to Tier 4", 4, g.selectRiftTier(9).tier)
    assertTrue(g.openRift())
    val foes = g.enemies.filter { it.rift && it.alive }
    assertTrue(foes.isNotEmpty() && foes.all { it.level == 42 })
  }

  @Test fun theRestAndTheStarChartOpenWhenAurelionFalls() {
    val before = crowned(48).riftsOpen(aurelion = false).let { it.copy(act4 = it.act4.copy(entered = true, aeliraSlain = true, malakorSlain = true)) }
    val crest = RiftCrests.of(5, emptyList(), 900L)
    val lens = StarLenses.of(StarChart.ofTier(1).first(), emptyList(), 901L)
    val held = before.copy(bag = listOf(crest, lens))
    assertTrue("Aurelion" in Rifts.crestBlocker(held, crest, false)!!)
    assertTrue("Aurelion" in StarChart.blocker(held, lens.lens!!.vision, lens)!!)
    val after = held.riftsOpen()
    assertEquals(15, Rifts.maxTier(after))
    assertTrue(Rifts.lockedTiers(after).isEmpty())
    for (t in 5..15) RiftCrests.of(t, emptyList(), 910L + t).let { c -> assertNull("Tier $t", Rifts.crestBlocker(after.copy(bag = listOf(c)), c, false)) }
    assertTrue("a Crest still", "Rift Crest" in Rifts.blocker(after, 5, false)!!)
    assertTrue(StarChart.awake(after))
    assertNull(StarChart.blocker(after, lens.lens!!.vision, lens))
    for (t in 5..15) {
      val g = plainEngine(after)
      g.placeHero(g.world.riftStone + Vec2(0f, 1f))
      g.offerRift(t)
      assertTrue(g.openRift())
      assertTrue(g.enemies.filter { it.rift && it.alive }.all { it.level == Rifts.monsterLevel(t) })
    }
  }

  @Test fun oldRecordsMapsAndStarsAreKeptUntilTheirGateOpens() {
    val crest = RiftCrests.of(7, emptyList(), 55L)
    val old = crowned().copy(rift = com.example.froddom.domain.RiftState(highestTier = 9, standardClears = setOf(1, 9)), chart = ChartState(setOf("moss_vault"), 4), bag = listOf(crest))
    // As v0.74 wrote it: a Tier 7 Crest was iLvl 29.
    val text = SaveCodec.encode(old)
    val loaded = SaveCodec.decode(text)!!
    assertEquals(old.rift, loaded.rift)
    assertEquals(old.chart, loaded.chart)
    assertEquals(crest, loaded.bag.single())
    val stale = SaveCodec.decode(SaveCodec.encode(old.copy(bag = listOf(crest.copy(itemLevel = 29)))))!!
    assertEquals("a map is worth what its tier is worth now", 45, stale.bag.single().itemLevel)
    assertEquals(0, Rifts.maxTier(loaded))
    assertEquals(9, loaded.riftsOpen().rift.highestTier)
  }

  // ============================================================== 7. What the endgame pays

  @Test fun riftGuardiansAndLateBossesDropTheHerosSets() {
    val h = crowned(50).riftsOpen()
    fun sets(n: Long, run: (GameEngine) -> Unit): List<Item> = (1..n).flatMap { s -> plainEngine(h, seed = s).also(run).drops.mapNotNull { it.item }.filter { it.rarity == Rarity.SET } }
    val runs = 80L
    val rift = sets(runs) { g ->
      g.placeHero(g.world.riftStone + Vec2(0f, 1f))
      g.selectRiftTier(4)
      assertTrue(g.openRift())
      g.addRiftProgress(g.riftRun!!.goal)
      g.idle(1)
      g.drops.clear()
      g.fell(g.riftGuardian)
    }
    println("Rift Guardians: ${rift.size} Set pieces in $runs, ${rift.count { it.set!!.forClass == h.heroClass }} of the hero's own")
    assertTrue("${rift.size} in $runs", rift.size in 16..42)
    assertTrue(rift.all { it.set!!.endgame && it.itemLevel in 37..42 })
    val boss = sets(runs) { g -> g.placeHero(g.aelira.pos + Vec2(3f, 0f)); g.fell(g.aelira) }
    println("Aelira: ${boss.size} in $runs")
    assertTrue("${boss.size} in $runs", boss.size in 10..34)
  }
}
