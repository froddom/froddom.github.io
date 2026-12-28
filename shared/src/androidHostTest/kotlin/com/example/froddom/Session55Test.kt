package com.example.froddom

import com.example.froddom.audio.SfxSynth
import com.example.froddom.audio.SoundEngine
import com.example.froddom.audio.SoundOutput
import com.example.froddom.domain.Act2State
import com.example.froddom.domain.Blacksmith
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.CrownRune
import com.example.froddom.domain.CrownRunes
import com.example.froddom.domain.ForgeAction
import com.example.froddom.domain.ForgeResult
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.LootFilter
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.MinRarity
import com.example.froddom.domain.OrbCrafting
import com.example.froddom.domain.OrbPouch
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RiftBiome
import com.example.froddom.domain.RiftCrest
import com.example.froddom.domain.RiftCrests
import com.example.froddom.domain.RiftModifier
import com.example.froddom.domain.RiftPlan
import com.example.froddom.domain.RiftState
import com.example.froddom.domain.Rifts
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SharedStash
import com.example.froddom.domain.Slot
import com.example.froddom.domain.Stats
import com.example.froddom.domain.StoryState
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.GameEvent
import com.example.froddom.engine.HazardKind
import com.example.froddom.engine.Hit
import com.example.froddom.engine.LootDrop
import com.example.froddom.engine.MonsterRank
import com.example.froddom.engine.SoundCue
import com.example.froddom.engine.Vec2
import com.example.froddom.ui.CHASE_PILLAR
import com.example.froddom.ui.lootPillarHeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.random.Random

/** Session 55: Rift Crests (drops, orbs, saves, the Rifts they open), the Exalt's jackpot odds, and the chase drops' pillar and chime. */
class Session55Test {
  private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "CLAUDE.md").exists() && File(it, "gradle.properties").exists() }
  private val brutal = RiftModifier.entries.filter { it.brutal }
  private val deep = Act2State(
    descentOpen = true, introSeen = true, lantern = QuestStage.COMPLETE, ambushes = 3, galleries = QuestStage.COMPLETE, geodes = 3, kragSlain = true,
    mycelium = QuestStage.COMPLETE, valveMask = 7, vaults = QuestStage.COMPLETE, sealMask = 7, throne = QuestStage.COMPLETE, tendrils = 3, vesperaSlain = true,
  )

  private fun champion(heroClass: HeroClass = HeroClass.PALADIN, slain: Boolean = true) = endgameHero(30, heroClass).copy(
    story = StoryState(crownReforged = true), rift = RiftState(highestTier = if (slain) 8 else 4), act2 = if (slain) deep else Act2State(), forgeShards = 500,
    orbs = OrbPouch(CraftOrb.entries.associateWith { 50 }),
  ).riftsOpen(aurelion = slain)

  private fun atTheStone(h: HeroState = champion(), seed: Long = 5) = GameEngine(h, seed = seed).also { it.placeHero(it.world.riftStone + Vec2(0f, 1.2f)) }
  private fun inRift(tier: Int, mods: List<RiftModifier>, h: HeroState = champion(), seed: Long = 5): GameEngine =
    atTheStone(h, seed).also { it.offerRift(tier, mods); assertTrue(it.openRift()); it.park(); it.events.clear(); it.cues.clear() }

  private fun GameEngine.slayIt(e: Enemy) = damageEnemy(e, Hit(1e9f, false), lifeOnHit = false)
  private fun GameEngine.foe() = enemies.first { it.rift && it.alive && !it.riftGuardian }
  private fun plan(tier: Int, mods: List<RiftModifier>, emp: Boolean = false) = RiftPlan(tier, RiftBiome.THORNWILD, mods, 1L, emp, crest = RiftCrest(tier, mods))
  private fun free(tier: Int, emp: Boolean = false) = RiftPlan(tier, RiftBiome.THORNWILD, emptyList(), 1L, emp)

  // ============================================================== 1. The altar

  @Test fun tiersOneToFourStayFreeAndFiveToEightNeedACrest() {
    val g = atTheStone()
    for (t in 1..4) assertEquals(t, g.selectRiftTier(t).tier)
    for (t in 5..12) assertEquals("no Crest, no Tier $t", 4, g.selectRiftTier(t).tier)
    for (t in 5..8) assertNotNull(Rifts.blocker(g.hero, t, false))
    repeat(30) { assertTrue("no brutal modifier in a free Rift", g.selectRiftTier(4).modifiers.none { it.brutal }) }
    assertTrue(g.openRift())
  }

  @Test fun aCrestIsUsedUpOnlyWhenItsRiftOpensAndAppliesEveryModifier() {
    val g = atTheStone()
    val mods = listOf(RiftModifier.REFLECT_PHYSICAL, RiftModifier.NO_REGEN, RiftModifier.PACK_SIZE, RiftModifier.MONSTER_CRIT)
    val crest = g.giveCrest(7, mods)
    val other = g.giveCrest(8)
    assertTrue(g.insertCrest(crest.id))
    assertEquals("setting it costs nothing", setOf(crest, other), g.hero.bag.toSet())
    val offer = g.riftPlan!!
    assertEquals(7 to mods, offer.tier to offer.modifiers)
    assertTrue(g.insertCrest(crest.id))
    assertEquals("the biome is the Crest's own", offer.biome, g.riftPlan!!.biome)
    assertTrue(g.openRift())
    assertEquals("used up", listOf(other), g.hero.bag)
    val run = g.riftRun!!
    assertEquals(7 to mods, run.plan.tier to run.plan.modifiers)
    for (m in RiftModifier.entries) assertEquals("$m", m in mods, g.cursed(m))
    assertEquals(45, run.plan.itemLevel)
    assertEquals("free tiers are still what the stone remembers", 0, g.hero.rift.lastTier)
    assertTrue(g.leaveRift(victoryPortal = false))
    assertFalse("gone with the Rift", g.cursed(RiftModifier.NO_REGEN))
    assertEquals("an abandoned Crest doesn't come back", listOf(other), g.hero.bag)
  }

  @Test fun aLostCrestOrAColdStoneOpensNothing() {
    val g = atTheStone()
    val crest = g.giveCrest(6)
    assertTrue(g.insertCrest(crest.id))
    g.salvage(crest)
    assertFalse(g.openRift())
    assertNull(g.riftRun)
    assertNull("back to a free tier", g.riftPlan!!.crest)
    val early = atTheStone(champion(slain = false))
    assertFalse("before Aurelion falls (Session 75; it was Vespera)", early.insertCrest(early.giveCrest(5).id))
    assertFalse("not a Crest", g.insertCrest(12345L))
  }

  @Test fun anEmpoweredCrestAddsAPlainModifierAndTicksBothBoxes() {
    val g = atTheStone()
    g.offerRift(8, brutal)
    assertTrue(g.openRift(empower = true))
    val p = g.riftRun!!.plan
    assertEquals(brutal, p.modifiers.dropLast(1))
    assertFalse(p.modifiers.last().brutal)
    assertEquals("the juice is the Crest's alone", RiftCrest(8, brutal).juice, p.juice)
    g.addRiftProgress(g.riftRun!!.goal)
    g.idle(1)
    g.slayIt(g.riftGuardian)
    assertTrue(8 in g.hero.rift.ledgerComplete)
    assertEquals(8, g.hero.rift.highestTier)
  }

  // ============================================================== 2. The brutal modifiers

  @Test fun reflectBitesWeaponsAndSparesSpells() {
    fun lost(c: HeroClass, mods: List<RiftModifier>): Float {
      val g = inRift(7, mods, champion(c))
      val e = g.foe().also { it.hp = it.maxHp }
      val before = g.hp
      g.damageEnemy(e, Hit(400f, false), lifeOnHit = false)
      assertEquals("it lands after the blow", before, g.hp, 0f)
      g.idle(1)
      return before - g.hp
    }
    assertTrue(lost(HeroClass.PALADIN, listOf(RiftModifier.REFLECT_PHYSICAL)) > 5f)
    assertEquals(0f, lost(HeroClass.WARLOCK, listOf(RiftModifier.REFLECT_PHYSICAL)), 0.1f)
    assertEquals(0f, lost(HeroClass.PALADIN, emptyList()), 0.1f)
    val g = inRift(7, listOf(RiftModifier.REFLECT_PHYSICAL))
    repeat(8) { g.enemies.filter { it.rift && it.alive }.forEach { e -> g.slayIt(e) } }
    g.idle(1)
    assertTrue("one moment takes a quarter at most", g.hp >= g.stats.maxHp * 0.74f)
  }

  @Test fun nothingRegeneratesUnderNoRegen() {
    fun mended(mods: List<RiftModifier>): Pair<Float, Float> {
      val g = inRift(6, mods)
      assertTrue(g.stats.maxMana > 0)
      g.hp = 50f
      g.useSkill(com.example.froddom.domain.SkillSlot.SKILL_1)
      val mana = g.mana
      g.idle(600)
      return g.hp - 50f to g.mana - mana
    }
    assertEquals(0f to 0f, mended(listOf(RiftModifier.NO_REGEN)))
    assertTrue(mended(emptyList()).let { it.first > 0f && it.second > 0f })
  }

  @Test fun aSunderedGuardLetsMoreThrough() {
    val armour = LootGenerator(Random(1)).roll(20, Rarity.RARE, slot = Slot.CHEST).copy(implicit = Stats(armour = 600, damageReductionPct = 20), affixes = emptyList())
    val h = champion().let { it.copy(equipment = it.equipment.equip(armour).first) }
    fun taken(mods: List<RiftModifier>) = inRift(6, mods, h).let { g -> val b = g.hp; g.hurtHero(200f, null); b - g.hp }
    // Session 98: it was "-35% All Player Resistances", which took from Damage Reduction as well; Session98Test has the exact numbers.
    assertTrue(taken(listOf(RiftModifier.SUNDERED_GUARD)) > taken(emptyList()) * 1.05f)
  }

  @Test fun theFallenLeaveSporeMinesThatBurst() {
    val g = inRift(6, listOf(RiftModifier.SPORE_MINES))
    val e = g.foe()
    e.pos = g.pos + Vec2(0.5f, 0f)
    g.slayIt(e)
    assertEquals(1, g.hazards.count { it.kind == HazardKind.SPORE_BLOOM })
    val before = g.hp
    g.idle(60)
    assertEquals("a second to step away", before, g.hp, 2f)
    g.idle(30)
    assertTrue("then it bursts", g.hp < before - 20f)
    val calm = inRift(6, emptyList())
    calm.slayIt(calm.foe())
    assertTrue(calm.hazards.isEmpty())
  }

  @Test fun creaturesCritUnderTheCritModifier() {
    fun blows(mods: List<RiftModifier>): List<Float> {
      val g = inRift(5, mods)
      val e = g.foe()
      return (1..400).map { g.hp = g.stats.maxHp.toFloat(); val b = g.hp; g.hurtHero(20f, e); b - g.hp }.filter { it > 0f }
    }
    assertEquals(1, blows(emptyList()).toSet().size)
    val b = blows(listOf(RiftModifier.MONSTER_CRIT))
    assertEquals(2, b.toSet().size)
    assertEquals(0.45f, b.count { it == b.max() } / b.size.toFloat(), 0.09f)
  }

  @Test fun temporalChainsSlowTheHeroAFifth() {
    val slow = inRift(5, listOf(RiftModifier.TEMPORAL_CHAINS))
    val free = inRift(5, emptyList())
    assertEquals(free.heroMoveSpeed() * 0.8f, slow.heroMoveSpeed(), 0.001f)
  }

  // ============================================================== 3. Juice

  @Test fun rewardsClimbSteeplyWithNumberAndDanger() {
    val plain = RiftModifier.PLAIN
    val steps = (0..6).map { RiftCrest(8, brutal.take(it)).juice }
    for ((a, b) in steps.zipWithNext()) assertTrue("$a then $b", b.quantity > a.quantity && b.packSize > a.packSize && b.runes > a.runes && b.crests > a.crests)
    val gains = steps.zipWithNext { a, b -> b.quantity - a.quantity }
    assertTrue("each slot is worth more than the first: $gains", gains.drop(1).all { it > gains[0] * 0.9f } && gains.last() > gains.first() * 1.5f)
    assertTrue("danger pays about double", RiftCrest(8, brutal.take(3)).juice.quantity > 1.6f * RiftCrest(8, plain.take(3)).juice.quantity)
    assertEquals("a free Rift has none", 0, free(4).juice.quantity)
    for (p in listOf(plan(8, brutal), plan(8, brutal, true))) {
      assertTrue(CrownRunes.guardianChance(p) > 2.5f * CrownRunes.guardianChance(plan(8, emptyList())) && CrownRunes.guardianChance(p) <= 0.8f)
      assertTrue(RiftCrests.guardianChance(p) > 2.5f * RiftCrests.guardianChance(plan(8, emptyList())))
      assertTrue("no run is sure to pay for the next", RiftCrests.guardianChance(p) <= 0.85f)
      assertTrue(RiftCrests.climbChance(p) > RiftCrests.climbChance(plan(8, emptyList())) + 0.3f)
    }
  }

  @Test fun aJuicedCrestHasMoreCreaturesAndMoreLoot() {
    fun run(mods: List<RiftModifier>): Pair<Double, Double> {
      val runs = (1L..12L).map { seed ->
        val g = inRift(7, mods, seed = seed)
        val foes = g.enemies.filter { it.rift && it.alive }
        foes.forEach { g.slayIt(it) }
        g.addRiftProgress(g.riftRun!!.goal)
        g.hazards.clear()
        g.idle(1)
        g.slayIt(g.riftGuardian)
        foes.size to g.drops.count { it.item != null || it.orb != null }
      }
      return runs.map { it.first }.average() to runs.map { it.second }.average()
    }
    val (foes, loot) = run(emptyList())
    val (moreFoes, moreLoot) = run(brutal)
    assertTrue("creatures $foes -> $moreFoes", moreFoes > foes * 1.5)
    assertTrue("drops $loot -> $moreLoot", moreLoot > loot * 2)
  }

  // ============================================================== 4. Crests are scarce

  private fun crestsFrom(type: EnemyType, kills: Int): List<Item> {
    val g = GameEngine(champion(), seed = 5)
    val e = g.enemies.first { it.type == type }
    return (1..kills).flatMap {
      e.reset()
      g.slayIt(e)
      g.drops.mapNotNull { d -> d.item }.filter { i -> i.crest != null }.also { g.drops.clear(); g.events.clear() }
    }
  }

  @Test fun vesperaAndKragLeaveThemNowAndThen() {
    for ((type, chance) in listOf(EnemyType.VESPERA to 0.35f, EnemyType.KRAG to 0.15f)) {
      val got = crestsFrom(type, 600)
      assertEquals("$type", chance, got.size / 600f, 0.06f)
      val tiers = got.groupingBy { it.crest!!.tier }.eachCount()
      assertTrue("$type $tiers", tiers.keys.all { it in 5..8 } && tiers.getValue(5) > tiers.getValue(6) && tiers.getValue(6) > (tiers[7] ?: 0))
      assertEquals(got.size, got.map { it.id }.toSet().size)
    }
    assertTrue("Act I's bosses have none", crestsFrom(EnemyType.INQUISITOR_VANE, 60).isEmpty())
  }

  /** Session 75: she no longer leaves the first one (Aurelion does). */
  @Test fun nothingLeavesACrestBeforeAurelionFalls() {
    for (seed in 1L..8L) {
      val g = GameEngine(champion().copy(act2 = deep.copy(vesperaSlain = false)).riftsOpen(aurelion = false), seed = seed)
      g.slayIt(g.vespera)
      assertTrue(g.drops.none { it.item?.isMap == true })
    }
  }

  @Test fun guardiansPayMoreForDangerAndNothingBeforeAurelion() {
    fun haul(tier: Int, mods: List<RiftModifier>, runs: Long, h: HeroState = champion()) = (1L..runs).flatMap { seed ->
      val g = inRift(tier, mods, h, seed)
      g.addRiftProgress(g.riftRun!!.goal)
      g.idle(1)
      g.slayIt(g.riftGuardian)
      g.drops.mapNotNull { it.item?.crest }
    }
    val early = haul(4, emptyList(), 60)
    val bare = haul(7, emptyList(), 60)
    val juiced = haul(7, brutal, 60)
    assertTrue("Tier 4: ${early.size} of 60", early.size in 1..16 && early.all { it.tier == 5 })
    assertTrue("bare Tier 7: ${bare.size} of 60", bare.size in 2..18)
    assertTrue("juiced Tier 7: ${juiced.size} of 60", juiced.size in 16..37) // Session 97: 16% before Map Juice, was 25%
    assertTrue("and higher", juiced.map { it.tier }.average() > bare.map { it.tier }.average() && juiced.any { it.tier == 8 })
    assertTrue(haul(4, emptyList(), 40, champion(slain = false)).isEmpty())
  }

  @Test fun eliteResidentsOfActTwoSeldomCarryOne() {
    val g = GameEngine(champion(), seed = 9)
    val e = g.deepResidents().first { it.type == EnemyType.BROODGUARD }
    var got = 0
    repeat(3000) {
      e.reset()
      e.promote(MonsterRank.RARE, emptyList(), "Test")
      g.slayIt(e)
      got += g.drops.count { it.item?.crest != null }
      g.drops.clear(); g.events.clear()
    }
    assertTrue("$got of 3000", got in 30..95)
  }

  // ============================================================== 5. Orbs on Crests

  @Test fun everyOrbWorksOnACrest() {
    val g = atTheStone()
    val made = g.giveCrest(7)
    fun now() = g.hero.bag.single()
    fun use(orb: CraftOrb): Item {
      val held = g.hero.orbs[orb]
      val r = g.craftOrb(now(), orb)
      assertTrue("$orb: $r", r is ForgeResult.Success)
      assertEquals(held - 1, g.hero.orbs[orb])
      val i = now()
      assertEquals("same Crest", listOf<Any>(made.id, made.name, 7, made.forgingPotential), listOf<Any>(i.id, i.name, i.crest!!.tier, i.forgingPotential))
      assertEquals("no modifier twice", i.crest!!.mods.size, i.crest!!.mods.toSet().size)
      return i
    }
    fun refused(vararg orbs: CraftOrb) = orbs.forEach { val h = g.hero; assertTrue("$it", g.craftOrb(now(), it) is ForgeResult.Failure); assertEquals(h, g.hero) }

    refused(CraftOrb.ALTERATION, CraftOrb.REGAL, CraftOrb.CHAOS, CraftOrb.EXALT, CraftOrb.MOONSTONE, CraftOrb.UNMAKING)
    // An Acorn wakes it with 1 or 2; the Bramble (the game's Orb of Augmentation) fills or rerolls the pair.
    val magic = use(CraftOrb.TRANSMUTATION)
    assertTrue(magic.rarity == Rarity.MAGIC && magic.crest!!.mods.size in 1..2)
    refused(CraftOrb.TRANSMUTATION, CraftOrb.CHAOS, CraftOrb.EXALT)
    val one = magic.copy(crest = RiftCrest(7, magic.crest!!.mods.take(1)))
    assertNull("Session 96: a Regal takes one modifier or two", OrbCrafting.restriction(CraftOrb.REGAL, one))
    val two = OrbCrafting.apply(CraftOrb.ALTERATION, one, LootGenerator(Random(3)))
    assertEquals("keeps the first, adds the second", one.crest!!.mods, two.crest!!.mods.dropLast(1))
    assertEquals(2, use(CraftOrb.ALTERATION).crest!!.mods.size)
    val pair = now()
    val regal = use(CraftOrb.REGAL)
    assertEquals(Rarity.RARE, regal.rarity)
    assertEquals(pair.crest!!.mods, regal.crest!!.mods.dropLast(1))
    refused(CraftOrb.TRANSMUTATION, CraftOrb.ALTERATION, CraftOrb.REGAL)
    var last = regal
    for (n in 4..6) {
      val e = use(CraftOrb.EXALT)
      assertEquals(last.crest!!.mods, e.crest!!.mods.dropLast(1))
      assertEquals(n, e.crest!!.mods.size)
      assertTrue("a high-reward one", e.crest!!.mods.last().brutal)
      last = e
    }
    refused(CraftOrb.EXALT) // six is the limit
    assertEquals(5, use(CraftOrb.UNMAKING).crest!!.mods.size)
    val rerolls = (1..40).map { use(CraftOrb.CHAOS).crest!!.mods }
    assertTrue(rerolls.all { it.size in 4..6 } && rerolls.toSet().size > 30)
    assertTrue("a bricking modifier can be rolled away", rerolls.any { RiftModifier.REFLECT_PHYSICAL !in it })
  }

  @Test fun aCrestWorkedInTheAltarChangesTheOffer() {
    val g = atTheStone()
    g.offerRift(8, listOf(RiftModifier.REFLECT_PHYSICAL, RiftModifier.NO_REGEN, RiftModifier.TEMPORAL_CHAINS))
    val before = g.riftPlan!!
    assertTrue(g.craftOrb(g.hero.bag.single(), CraftOrb.CHAOS) is ForgeResult.Success)
    val mods = g.hero.bag.single().crest!!.mods
    assertEquals(mods, g.riftPlan!!.modifiers)
    assertEquals(before.biome to before.seed, g.riftPlan!!.biome to g.riftPlan!!.seed)
    assertTrue(g.openRift())
    assertEquals(mods, g.riftRun!!.plan.modifiers)
  }

  // ============================================================== 6. Saves, bag, stash

  @Test fun workedCrestsSurviveASave() {
    val g = atTheStone()
    g.giveCrest(5)
    g.giveCrest(6, brutal.take(2))
    val c = g.giveCrest(8, brutal.take(3))
    g.craftOrb(c, CraftOrb.EXALT)
    val back = SaveCodec.decode(SaveCodec.encode(g.hero))!!
    assertEquals(g.hero, back)
    assertEquals(4, back.bag.last().crest!!.mods.size)
    val stash = SharedStash(g.hero.bag)
    assertEquals(stash, SaveCodec.decodeStash(SaveCodec.encodeStash(stash)))
    val text = SaveCodec.encode(g.hero)
    val line = text.lines().last { "RIFT_CREST" in it }
    val odd = SaveCodec.decode(text.replace(line, line.substringBeforeLast(';') + ";8:NOPE.NO_REGEN.NO_REGEN"))!!.bag.last()
    assertEquals(RiftCrest(8, listOf(RiftModifier.NO_REGEN)), odd.crest)
    assertEquals("an unreadable Crest keeps its tier", RiftCrest(8), SaveCodec.decode(text.replace(line, line.substringBeforeLast(';')))!!.bag.last().crest)
    assertTrue("gear is written as before", ";8:" !in SaveCodec.encode(champion()))
  }

  @Test fun aCrestIsNeverWornFilteredOrTempered() {
    val c = RiftCrests.of(6, emptyList(), 9)
    val h = champion().copy(bag = listOf(c))
    assertNull(h.equip(c))
    assertEquals(7, Slot.GEAR.size)
    assertTrue(LootFilter(minRarity = MinRarity.RARE, minItemLevel = 30, slots = emptySet()).shows(c, HeroClass.PALADIN))
    assertNotNull(Blacksmith.restriction(ForgeAction.TEMPER, c))
  }

  // ============================================================== 7. The Exalt is a jackpot

  @Test fun exaltOddsFollowTheChaseCurve() {
    for (t in 1..4) assertEquals(0.01f, OrbCrafting.guardianExaltChance(free(t)), 1e-6f)
    for (t in 5..8) assertEquals(0.01f, OrbCrafting.guardianExaltChance(plan(t, emptyList())), 1e-6f)
    val heavy = listOf(brutal, brutal.take(5) + RiftModifier.MONSTER_DAMAGE)
    for (mods in heavy) for (t in 7..8) for (emp in listOf(false, true)) assertTrue(OrbCrafting.guardianExaltChance(plan(t, mods, emp)) in 0.03f..0.04f)
    assertTrue("lower tiers stay under 2%", OrbCrafting.guardianExaltChance(plan(6, brutal, true)) <= 0.02f)
    assertTrue(OrbCrafting.guardianExaltChance(plan(8, brutal.take(2) + RiftModifier.PLAIN.take(2))) in 0.015f..0.03f)
    assertEquals(0.01f, OrbCrafting.BOSS_EXALT_CHANCE, 0f)
    for (w in listOf(OrbCrafting.BOOSTED_WEIGHTS, OrbCrafting.RIFT_CHAMPION_WEIGHTS)) assertFalse(CraftOrb.EXALT in w)
    assertNull("not for sale at any price", OrbCrafting.buy(champion().copy(forgeShards = 99_999), CraftOrb.EXALT))
  }

  @Test fun bossesReallyDropOneInAHundredAndChaosIsSteady() {
    val g = GameEngine(champion(), seed = 21)
    var exalts = 0
    val bosses = listOf(EnemyType.GRIMFANG, EnemyType.ABBOT_HOLLOWBONE, EnemyType.KRAG, EnemyType.VESPERA).map { t -> g.enemies.first { it.type == t && !it.rift } }
    repeat(1500) {
      for (b in bosses) { b.reset(); g.slayIt(b) }
      exalts += g.drops.count { it.orb == CraftOrb.EXALT }
      g.drops.clear(); g.events.clear()
    }
    assertEquals(0.01f, exalts / 6000f, 0.005f)
    val chaos = (1L..40L).sumOf { seed ->
      val r = inRift(3, emptyList(), seed = seed)
      r.addRiftProgress(r.riftRun!!.goal)
      r.idle(1)
      r.slayIt(r.riftGuardian)
      r.drops.count { it.orb == CraftOrb.CHAOS }
    }
    assertTrue("$chaos Thistles from 40 Tier 3 Guardians", chaos >= 40)
  }

  @Test fun crownRunesAreFoundNeverMade() {
    val src = File(root, "shared/src/commonMain/kotlin").walk().filter { it.extension == "kt" }.joinToString("\n") { it.readText() }
    for (gone in listOf("forgeRune", "Forge a Crown-Rune", "FORGE_SHARDS", "FORGE_GOLD")) assertFalse(gone, gone in src)
    assertTrue("Rare drop from Rift Guardians & " in src)
    val rune = CrownRunes.roll(CrownRune.EMERALD_GALE, 28, Rarity.RARE, 7, Random(1))
    val g = plainEngine(champion().copy(bag = listOf(rune)))
    assertTrue("orbs still work a found one", g.craftOrb(rune, CraftOrb.CHAOS) is ForgeResult.Success)
    assertTrue("and it still salvages", g.salvage(g.hero.bag.single()) > 0)
  }

  // ============================================================== 8. The pillar and the chime

  @Test fun jackpotsAreMarkedAnnouncedAndHeard() {
    val rune = CrownRunes.roll(CrownRune.EMERALD_GALE, 28, Rarity.RARE, 7, Random(1))
    val chase = listOf<Pair<String, (GameEngine) -> Unit>>(
      "Starlight Exalt" to { it.dropOrb(CraftOrb.EXALT, it.pos + Vec2(2f, 0f)) },
      rune.name to { it.dropItem(rune, it.pos) },
      "Rift Crest (Tier 5)" to { it.dropItem(RiftCrests.of(5, emptyList(), 8), it.pos) },
      "Rift Crest (Tier 8)" to { it.dropItem(RiftCrests.of(8, brutal, 9), it.pos) },
    )
    for ((name, drop) in chase) {
      val g = plainEngine(champion())
      drop(g)
      val d = g.drops.single()
      assertTrue(name, d.isChase)
      assertEquals(name, d.chaseName)
      assertTrue(name, SoundCue.CHASE_DROP in g.cues && SoundCue.LOOT !in g.cues)
      assertTrue(name, g.events.any { it is GameEvent.Starlight && name in it.text })
      assertTrue(name, g.lootVisible(d))
    }
    assertEquals(Rarity.RARE.color, LootDrop(1, Vec2.ZERO, RiftCrests.of(8, brutal, 9)).chaseColor)
    val g = plainEngine(champion())
    g.dropOrb(CraftOrb.CHAOS, g.pos)
    g.dropItem(LootGenerator(Random(2)).rollSetItem(28), g.pos) // (Session 56: a Unique is a jackpot too)
    assertTrue(g.drops.none { it.isChase } && SoundCue.CHASE_DROP !in g.cues)
    assertTrue("taller than a Relic's", CHASE_PILLAR > lootPillarHeight(Rarity.RELIC) * 1.5f)
  }

  @Test fun anExaltLingersInItsLightBeforeTheMagnetTakesIt() {
    val g = plainEngine(champion())
    val held = g.hero.orbs[CraftOrb.EXALT]
    g.dropOrb(CraftOrb.EXALT, g.pos)
    g.idle(120)
    assertEquals(1, g.drops.size)
    g.idle(60)
    assertTrue(g.drops.isEmpty())
    assertEquals(held + 1, g.hero.orbs[CraftOrb.EXALT])
  }

  @Test fun theChimeRingsClearAndObeysTheSoundSwitch() {
    val s = SfxSynth.render(SoundCue.CHASE_DROP)
    assertEquals(setOf(SoundCue.CHASE_DROP), SfxSynth.CHIMES)
    val rate = SfxSynth.RATE
    fun power(f: Double, from: Int, n: Int): Double { // one Goertzel-style bin
      var re = 0.0; var im = 0.0
      for (i in 0 until n) { val a = 2 * Math.PI * f * i / rate; re += s[from + i] * Math.cos(a); im += s[from + i] * Math.sin(a) }
      return Math.hypot(re, im) / n
    }
    val at = rate / 5
    val note = power(1174.7, at, 4000)
    assertTrue("a pitched bell, not noise", listOf(800.0, 1000.0, 1450.0, 3000.0).all { note > 8 * power(it, at, 4000) })
    fun loud(t: Float) = (0 until 400).maxOf { abs(s[(t * rate).toInt() + it]) }
    assertTrue("it rings on: ${loud(0.5f)}", loud(0.5f) > 0.1f)
    assertTrue("and dies away", loud(1.25f) < 0.05f && abs(s.last()) < 0.01f)
    assertTrue("louder in the mix than any blow", SoundCue.entries.all { it == SoundCue.CHASE_DROP || it.volume < SoundCue.CHASE_DROP.volume })
    val heard = mutableListOf<SoundCue>()
    val engine = SoundEngine(object : SoundOutput { override fun play(cue: SoundCue, volume: Float, rate: Float) { heard += cue } }) { 0f }
    engine.enabled = false
    assertFalse(engine.play(SoundCue.CHASE_DROP))
    engine.enabled = true
    assertTrue(engine.play(SoundCue.CHASE_DROP))
    assertEquals(listOf(SoundCue.CHASE_DROP), heard)
  }

  @Test fun theVersionAndNotesAreKept() {
    val v = Regex("froddom.version=0\\.(\\d+)").find(File(root, "gradle.properties").readText())!!.groupValues[1].toInt()
    assertTrue(v >= 55)
    assertTrue(File(root, "CLAUDE.md").readText().length < 35_000)
    assertTrue("archived in Session 61", File(root, "CHANGELOG.md").readText().contains("## Session 55"))
  }
}
