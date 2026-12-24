package com.example.froddom

import com.example.froddom.domain.AffixType
import com.example.froddom.domain.ChaseUnique
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.ParodyRelic
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RelicLegend
import com.example.froddom.domain.Rifts
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SkillSlot
import com.example.froddom.domain.Slot
import com.example.froddom.domain.StarterKit
import com.example.froddom.domain.StatKind
import com.example.froddom.domain.UniqueItems
import com.example.froddom.domain.UniqueMight
import com.example.froddom.domain.UniqueSource
import com.example.froddom.engine.AiState
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.FxKind
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hit
import com.example.froddom.engine.Vec2
import com.example.froddom.sim.BuildPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

/** Session 67: Uniques up to iLvl 40, the three pinnacle Uniques, the Moles' gear order in the balance bot, tests on several JVMs. */
class Session67Test {
  private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "tools/generate_balance_report.py").exists() }
  private val pinnacle = listOf(ChaseUnique.DAYBREAK_STAFF, ChaseUnique.MIDNIGHT_ESCAPEMENT, ChaseUnique.DAWNPLATE)
  private fun generator(seed: Int = 67) = LootGenerator(Random(seed), 900).also { it.ceiling = LootGenerator.SUMMIT_ITEM_LEVEL }
  private fun unique(u: ChaseUnique, level: Int = 40): Item = generator(5).unique(u, level)
  private fun wearing(heroClass: HeroClass, u: ChaseUnique): HeroState = endgameHero(40, heroClass).let { it.copy(equipment = it.equipment.equip(unique(u)).first) }

  private fun field(h: HeroState, count: Int): Pair<GameEngine, List<Enemy>> {
    val g = plainEngine(h)
    g.toTheHollow()
    val rats = g.enemies.filter { it.type == EnemyType.BRIAR_RAT && !it.pooled }.take(count)
    rats.forEachIndexed { i, e -> e.pos = g.pos + Vec2(1.2f + 0.6f * i, 0f); e.hp = 1e6f; e.stunTimer = 999f }
    return g to rats
  }
  private fun lost(e: Enemy) = 1e6f - e.hp

  // ---- 1. Uniques at iLvl 31-40 ----

  @Test fun uniquesDropAtTheirOwnLevelUpToForty() {
    val gen = generator()
    for (source in listOf(null, UniqueSource.CORVUS, UniqueSource.SOLARIUS, UniqueSource.RIFT)) for (level in 31..40) repeat(80) {
      val item = gen.roll(level, Rarity.RELIC, areaLevel = level, source = source)
      assertEquals(level, item.itemLevel)
      val u = assertNotNull(item.unique).let { item.unique!! }
      assertTrue(item.name, level in u.window && (source == UniqueSource.RIFT || !u.riftOnly))
      assertTrue(item.name, item.requiredLevel <= 40)
      item.affixes.forEach { a -> assertTrue("${item.name} $a", a.value in LootGenerator.itemAffixRange(item, a.type)) }
      assertEquals(item, SaveCodec.decode(SaveCodec.encode(endgameHero(40).copy(bag = listOf(item))))!!.bag.single())
    }
    for (u in listOf(RelicLegend.THOUSAND_THORNS, RelicLegend.CROWN_OF_THE_HOLLOW_OAK, ParodyRelic.STONE_OF_GORDON) + ChaseUnique.entries) assertEquals(u.displayName, 50, u.maxItemLevel) // Session 69
    // Act I's still stop where they did, and a hero's own ceiling still holds.
    assertEquals(21, RelicLegend.GRIMFANGS_BANE.maxItemLevel)
    assertEquals(30, LootGenerator(Random(1)).also { it.ceiling = 30 }.roll(38, Rarity.RELIC, areaLevel = 38).itemLevel)
  }

  @Test fun anItemLevelPastThirtyIsWorthHaving() {
    fun mean(level: Int, k: StatKind) = generator(level).let { g -> List(200) { k.of(g.unique(ChaseUnique.VENOM_SPIRE_STAFF, level).stats) }.average() }
    for (k in listOf(StatKind.SPELL_POWER, StatKind.DAMAGE_PCT, StatKind.CAST_SPEED, StatKind.CRIT)) assertTrue("$k", mean(40, k) > mean(30, k) * 1.15)
  }

  /** What an iLvl 30 Unique did before, it still does; past that its power grows at half the pace. */
  @Test fun theOldPowersAreUnchangedAtThirtyAndGoOnGrowing() {
    assertEquals(listOf(56, 15, 12, 6, 36, 40, 41, 10, 35, 20), listOf(
      UniqueMight.shockwavePct(30), UniqueMight.venomPct(30), UniqueMight.manaOnKill(30), UniqueMight.sporeHealPct(30), UniqueMight.snareHastePct(30), UniqueMight.lanternSearPct(30),
      UniqueMight.lanternAuraPct(30), UniqueMight.lanternQuantityPct(30), UniqueMight.signetCritPct(30), UniqueMight.signetRiftPct(30),
    ))
    assertEquals(listOf(40, 48, 56, 66), listOf(22, 26, 30, 40).map(UniqueMight::shockwavePct))
    for (m in listOf<(Int) -> Int>(UniqueMight::shockwavePct, UniqueMight::venomPct, UniqueMight::snareHastePct, UniqueMight::signetCritPct)) {
      assertTrue(m(40) > m(30))
      (30..39).forEach { assertTrue(m(it + 1) >= m(it)) }
      assertTrue(m(50) >= m(40)) // Session 69: on to iLvl 50, at half that pace again
      assertEquals(m(50), m(55))
    }
  }

  /** The deepest places' own ceilings reach the new levels: Belfry 37, Summit 40, Rift Tiers 9-12. */
  @Test fun actThreeAndTheDeepRiftsReachTheirLevels() {
    assertEquals(listOf(33, 36, 38, 40), (9..12).map { Rifts.itemLevel(it, LootGenerator.SUMMIT_ITEM_LEVEL) })
    val names = (9..12).associateWith { t -> Rifts.itemLevel(t, 40).let { top -> UniqueItems.eligible(top, source = UniqueSource.RIFT) } }
    assertFalse(ChaseUnique.DAWNPLATE in names.getValue(9))
    for (t in 10..12) assertTrue(ChaseUnique.DAWNPLATE in names.getValue(t))
    for (t in 11..12) assertTrue(names.getValue(t).containsAll(pinnacle))
  }

  // ---- 2. The pinnacle Uniques ----

  @Test fun thePinnacleUniquesAreWhatTheyShouldBe() {
    assertEquals(listOf(37..50, 35..50, 36..50), pinnacle.map { it.window })
    assertEquals(listOf(Slot.MAIN_HAND, Slot.AMULET, Slot.CHEST), pinnacle.map { it.slot })
    for (u in pinnacle) {
      val item = unique(u)
      assertEquals(u.displayName, item.name)
      assertEquals(u.lines, item.affixes.map { it.type })
      assertEquals(u.power, item.power)
      assertEquals(u.slot, item.slot)
      assertTrue(item.requiredLevel in 34..40)
      assertTrue(u.flavor.isNotEmpty() && u.power.describe(u.minItemLevel) != u.power.describe(40))
      assertTrue("no creature rolls its base", LootGenerator.BASES.none { it.name == u.baseName })
    }
    // The caster's staff outdoes Vespera's at the same level in Spell Power, and its line is no random one.
    assertTrue(unique(ChaseUnique.DAYBREAK_STAFF).stats.spellPowerPct > 1.5f * unique(ChaseUnique.VENOM_SPIRE_STAFF).stats.spellPowerPct)
    assertFalse(AffixType.SPELL_POWER in AffixType.ROLLABLE)
  }

  @Test fun eachBossFavoursHisOwn() {
    fun share(source: UniqueSource?, u: ChaseUnique, level: Int = 38) = generator(11).let { g -> List(3000) { g.roll(level, Rarity.RELIC, source = source) }.count { ChaseUnique.of(it) == u } / 3000f }
    assertTrue(share(UniqueSource.SOLARIUS, ChaseUnique.DAYBREAK_STAFF) > 2.5f * share(null, ChaseUnique.DAYBREAK_STAFF))
    assertTrue(share(UniqueSource.CORVUS, ChaseUnique.MIDNIGHT_ESCAPEMENT, 36) > 2.5f * share(null, ChaseUnique.MIDNIGHT_ESCAPEMENT, 36))
    assertEquals(0f, share(null, ChaseUnique.DAWNPLATE), 0f)
    assertTrue(share(UniqueSource.RIFT, ChaseUnique.DAWNPLATE) > 0.1f)
  }

  /** The real kill, over and over: both bosses' own tables reach the engine's drops. */
  @Test fun theBossesReallyDropThem() {
    val h = endgameHero(40).copy(
      act2 = com.example.froddom.domain.Act2State(descentOpen = true, vesperaSlain = true),
      act3 = com.example.froddom.domain.Act3State(
        ascended = true, ascent = QuestStage.COMPLETE, beaconMask = 7, captainSlain = true, climbed = true, chime = QuestStage.COMPLETE, bellMask = 7, corvusSlain = true, summited = true,
      ),
    )
    val g = plainEngine(h)
    for ((boss, u) in listOf(g.solarius to ChaseUnique.DAYBREAK_STAFF, g.corvus to ChaseUnique.MIDNIGHT_ESCAPEMENT)) {
      var found: Item? = null
      var kills = 0
      while (found == null && kills++ < 400) {
        g.placeHero(boss.home + Vec2(0f, 1.5f))
        boss.pos = boss.home; boss.hp = 1f; boss.state = AiState.CHASE
        g.damageEnemy(boss, Hit(1e7f, false), lifeOnHit = false)
        assertFalse(boss.alive)
        val uniques = g.drops.mapNotNull { it.item }.filter { it.unique != null }
        assertTrue(uniques.map { "${it.name} ${it.itemLevel}" }.toString(), uniques.all { it.itemLevel in 31..40 && !it.unique!!.riftOnly })
        found = uniques.firstOrNull { ChaseUnique.of(it) == u }
        g.drops.clear(); g.events.clear(); g.cues.clear()
      }
      assertNotNull("${u.displayName} in $kills kills", found)
      assertTrue(found!!.itemLevel in u.window)
    }
  }

  @Test fun everyFourthBlowCallsASunlance() {
    val (g, rats) = field(wearing(HeroClass.WARLOCK, ChaseUnique.DAYBREAK_STAFF), 2)
    repeat(3) { g.damageEnemy(rats[0], Hit(1000f, false), lifeOnHit = false) }
    g.idle(1)
    assertEquals(0f, lost(rats[1]), 0f)
    val one = lost(rats[0]) / 3f
    g.damageEnemy(rats[0], Hit(1000f, false), lifeOnHit = false)
    g.idle(1)
    assertTrue(g.effects.any { it.kind == FxKind.SUNLANCE })
    assertEquals(one * UniqueMight.sunlancePct(40) / 100f, lost(rats[1]), one * 0.02f)
    // The sunlance's own blows don't count towards the next, and it can't come twice at once.
    val before = lost(rats[1])
    repeat(8) { g.damageEnemy(rats[0], Hit(1000f, false), lifeOnHit = false) }
    g.idle(1)
    assertEquals(before, lost(rats[1]), 0f)
    g.idle(40)
    g.damageEnemy(rats[0], Hit(1000f, false), lifeOnHit = false)
    g.idle(1)
    assertTrue(lost(rats[1]) > before)
  }

  @Test fun theShadeStrikesAMomentAfterTheDash() {
    for (c in HeroClass.entries) {
      val (g, rats) = field(wearing(c, ChaseUnique.MIDNIGHT_ESCAPEMENT), 1)
      val from = g.pos
      rats[0].pos = from + Vec2(-1f, 0f)
      g.idle(1)
      assertTrue("$c", g.useSkill(SkillSlot.DASH))
      val after = lost(rats[0])
      g.idle(30)
      assertTrue("$c: not yet", g.effects.any { it.kind == FxKind.SHADE_WAIT } && g.effects.none { it.kind == FxKind.SHADE_STRIKE })
      rats[0].pos = from + Vec2(-1f, 0f)
      val landed = lost(rats[0])
      val cd = g.cooldownFraction(SkillSlot.DASH)
      g.idle(25)
      assertTrue("$c struck: $after $landed ${lost(rats[0])}", lost(rats[0]) > landed && g.effects.any { it.kind == FxKind.SHADE_STRIKE })
      assertTrue("$c: a second back", g.cooldownFraction(SkillSlot.DASH) < cd - 0.1f || g.cooldownFraction(SkillSlot.DASH) == 0f)
    }
  }

  @Test fun theLastLightShinesOnceAndNeverUndoesADeath() {
    val (g, _) = field(wearing(HeroClass.PALADIN, ChaseUnique.DAWNPLATE), 1)
    val max = g.stats.maxHp.toFloat()
    fun strike(share: Float) { g.hurtHero(share * max * 6f, null) }
    g.hp = max * 0.9f
    g.hurtHero(1f, null)
    assertEquals(0f, g.shield, 0f)
    g.hp = max * 0.42f
    var tries = 0
    while (g.shield == 0f && tries++ < 200) { g.hp = max * 0.42f; g.hurtHero(max * 0.12f, null) }
    assertEquals(max * UniqueMight.lastLightPct(40) / 100f, g.shield, 1f)
    assertTrue(g.hp < max * 0.4f && g.effects.any { it.kind == FxKind.LAST_LIGHT })
    g.idle(60 * 6)
    assertEquals("five seconds", 0f, g.shield, 0f)
    g.hp = max * 0.3f
    g.hurtHero(1f, null)
    assertEquals("not again so soon", 0f, g.shield, 0f)
    g.hp = 1f
    while (!g.heroDead) strike(1f)
    assertEquals(0f, g.shield, 0f)
  }

  // ---- 3. The Moles' gear in the balance bot ----

  private val moles = BuildPreset.ALL.filter { it.heroClass == HeroClass.WARLOCK }
  /** A middling Rare affix of [t] at [h]'s level, unrounded: small whole numbers (6 % or 7 % Crit Chance) would blur the order. */
  private fun worth(p: BuildPreset, h: HeroState, t: AffixType): Float =
    (p.score(h, h.stats + t.toStats(10)) - p.score(h, h.stats)) / 10f * LootGenerator.affixMid(t, h.level) * LootGenerator.AFFIX_SCALE * LootGenerator.coreAffixScale(t, h.level)

  @Test fun molesGearBySpellPowerFirst() {
    assertEquals(3, moles.size)
    val order = listOf(AffixType.SPELL_POWER, AffixType.CAST_SPEED, AffixType.CRIT_CHANCE, AffixType.MAX_HP, AffixType.MAX_MANA, AffixType.ARMOUR, AffixType.FLAT_DAMAGE, AffixType.LIFE_ON_HIT)
    for (p in moles) for (level in listOf(12, 20, 30, 40)) {
      val h = StarterKit.newHero(HeroProfile.create("Mole", HeroClass.WARLOCK)).copy(level = level)
      val w = order.map { worth(p, h, it) }
      assertEquals("${p.id} Lv $level $w", w.sortedDescending(), w)
      assertEquals(w.size, w.toSet().size)
      assertEquals(0f, worth(p, h, AffixType.ATTACK_SPEED), 0f)
    }
    // Everyone else still weighs what a stat does.
    assertTrue(BuildPreset.ALL.filter { it.heroClass != HeroClass.WARLOCK }.all { it.priorities.isEmpty() })
  }

  @Test fun aMoleTakesTheWandOverTheMaul() {
    val gen = generator()
    fun plain(base: String, level: Int) = LootGenerator.base(base)!!.let { b -> Item(1, base, b.slot, Rarity.NORMAL, level, b.implicit(level), emptyList(), base) }
    for (level in listOf(12, 20, 30, 40)) {
      val h = StarterKit.newHero(HeroProfile.create("Mole", HeroClass.WARLOCK)).copy(level = level)
      for (p in moles) {
        val maul = p.gain(h, plain("Heartwood Maul", level))
        for (staff in listOf("Elderwood Wand", "Bramble-Staff")) assertTrue("${p.id} Lv $level $staff", p.gain(h, plain(staff, level)) > maul)
      }
      val bear = BuildPreset.matching("bear_ironclad_bastion").single()
      val b = h.copy(profile = HeroProfile.create("Bear", HeroClass.TEDDY_GUARDIAN))
      assertTrue(bear.gain(b, plain("Heartwood Maul", level)) > bear.gain(b, plain("Elderwood Wand", level)))
    }
    assertTrue(moles.all { p -> endgameHero(40, HeroClass.WARLOCK).let { h -> p.gain(h, gen.unique(ChaseUnique.DAYBREAK_STAFF, 40)) > p.gain(h, gen.unique(ChaseUnique.GEODE_BREAKER_MAUL, 40)) } })
  }

  // ---- 4. The build ----

  @Test fun testsRunOnSeveralJvms() {
    assertTrue(File(root, "shared/build.gradle.kts").readText().contains("maxParallelForks = (Runtime.getRuntime().availableProcessors() / 2).coerceAtLeast(2).coerceAtMost(4)"))
  }
}
