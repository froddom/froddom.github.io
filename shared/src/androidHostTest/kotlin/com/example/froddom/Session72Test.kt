package com.example.froddom

import com.example.froddom.data.HeroRepository
import com.example.froddom.data.SaveFile
import com.example.froddom.data.SaveStore
import com.example.froddom.domain.Act2State
import com.example.froddom.domain.Act3State
import com.example.froddom.domain.Act4State
import com.example.froddom.domain.AffixType
import com.example.froddom.domain.AtlasMod
import com.example.froddom.domain.AtlasPerk
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.CrownRunes
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.OrbCrafting
import com.example.froddom.domain.OrbPouch
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RespecPrompt
import com.example.froddom.domain.RiftAtlas
import com.example.froddom.domain.RiftBiome
import com.example.froddom.domain.RiftCrest
import com.example.froddom.domain.RiftCrests
import com.example.froddom.domain.RiftModifier
import com.example.froddom.domain.RiftPlan
import com.example.froddom.domain.RiftRolls
import com.example.froddom.domain.RiftState
import com.example.froddom.domain.Rifts
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SaveSlots
import com.example.froddom.domain.StarterKit
import com.example.froddom.domain.StatKind
import com.example.froddom.domain.Stats
import com.example.froddom.domain.StoryState
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.HazardKind
import com.example.froddom.engine.Hit
import com.example.froddom.engine.Vec2
import com.example.froddom.sim.BuildPreset
import com.example.froddom.sim.GearAttributes
import com.example.froddom.sim.StatRole
import com.example.froddom.ui.GameViewModel
import java.lang.reflect.Modifier
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 72: the Respec button that lost its second tap, the Rift Stone's rolled modifiers, and the account's Shattered Crown Atlas. */
@OptIn(ExperimentalCoroutinesApi::class)
class Session72Test {
  private class MapStore(val map: MutableMap<String, String> = mutableMapOf()) : SaveStore {
    override suspend fun readAll(): Map<String, String> = map.toMap()
    override suspend fun update(transform: (Map<String, String>) -> Map<String, String?>) =
      transform(map.toMap()).forEach { (k, v) -> if (v == null) map.remove(k) else map[k] = v }
  }

  private val deep = Act2State(
    descentOpen = true, introSeen = true, lantern = QuestStage.COMPLETE, ambushes = 3, galleries = QuestStage.COMPLETE, geodes = 3, kragSlain = true,
    mycelium = QuestStage.COMPLETE, valveMask = 7, vaults = QuestStage.COMPLETE, sealMask = 7, throne = QuestStage.COMPLETE, tendrils = 3, vesperaSlain = true,
  )

  /** A hero whose Rift Stone opens every tier there is. */
  private fun veteran(gold: Int = 50_000, shards: Int = 5_000): HeroState = endgameHero(50).copy(
    story = StoryState(crownReforged = true), rift = RiftState(highestTier = 15), act2 = deep, act3 = Act3State.decode("true,COMPLETE,7,true,true,COMPLETE,7,true,true,COMPLETE,true"),
    act4 = Act4State.decode("true,COMPLETE,true,true,COMPLETE,true,true,ACTIVE,false"), gold = gold, forgeShards = shards, orbs = OrbPouch(CraftOrb.entries.associateWith { 50 }), bag = emptyList(),
  )

  private fun atTheStone(h: HeroState = veteran(), seed: Long = 5, atlas: RiftAtlas = RiftAtlas()) =
    GameEngine(h, seed = seed, initialAtlas = atlas).also { it.placeHero(it.world.riftStone + Vec2(0f, 1.2f)) }

  /** The offer at [tier]: a Crest past Tier 4, else the free Rift. */
  private fun GameEngine.offer(tier: Int) { if (tier > Rifts.GATE_TIER) assertTrue(insertCrest(giveCrest(tier).id)) else selectRiftTier(tier) }

  /** A Rift of [tier] open with exactly [mods] rolled onto it. */
  private fun opened(tier: Int, mods: List<AtlasMod>, seed: Long = 5, atlas: RiftAtlas = RiftAtlas()): GameEngine {
    val g = if (tier > Rifts.GATE_TIER) {
      val crest = RiftCrests.of(tier, emptyList(), 77L).let { it.copy(crest = it.crest!!.copy(atlas = mods)) }
      atTheStone(veteran().copy(bag = listOf(crest), nextItemId = 100), seed, atlas).also { assertTrue(it.insertCrest(77L)) }
    } else veteran().let { h -> atTheStone(h.copy(rift = h.rift.copy(rolls = if (mods.isEmpty()) emptyMap() else mapOf(tier to mods))), seed, atlas) }.also { it.selectRiftTier(tier) }
    assertTrue(g.openRift())
    return g
  }

  private fun GameEngine.slay(e: Enemy) = damageEnemy(e, Hit(1e9f, false), lifeOnHit = false)
  private fun GameEngine.callGuardians() { addRiftProgress(100_000); update(0.016f, Vec2.ZERO, false) }

  private fun withMain(body: () -> Unit) {
    Dispatchers.setMain(UnconfinedTestDispatcher())
    try { body() } finally { Dispatchers.resetMain() }
  }

  // ============================================================== 1. Respec, then Confirm

  private val spent = setOf("v1", "v2", "v3", "h1", "h2")

  private fun playing(h: HeroState, store: MapStore = MapStore()): GameViewModel {
    store.map[SaveSlots.MIGRATED_KEY] = "1"
    store.map[SaveSlots.slotKey(0)] = SaveCodec.encode(h)
    return GameViewModel(HeroRepository(store)).also { it.playSlot(0) }
  }

  @Test fun respecThenConfirmRefundsEveryPointAndTakesTheGold() = withMain {
    val vm = playing(endgameHero(20).copy(passives = spent, passiveRanks = emptyMap(), gold = 500))
    vm.tapRespec()
    assertTrue("armed", vm.respecPrompt.armed)
    assertEquals("nothing spent yet", spent, vm.engine!!.hero.passives)
    assertEquals(500, vm.engine!!.hero.gold)
    vm.tapRespec()
    val h = vm.engine!!.hero
    assertEquals(emptySet<String>(), h.passives)
    assertEquals(19, h.unspentPoints)
    assertEquals(500 - 50, h.gold)
    assertFalse(vm.respecPrompt.armed)
    assertNotNull("and it says so on the pane", vm.respecPrompt.note)
    vm.tapRespec()
    assertEquals("a third tap takes nothing", 450, vm.engine!!.hero.gold)
  }

  @Test fun aRespecThatCannotHappenSaysWhyInsteadOfAskingToConfirm() = withMain {
    val vm = playing(endgameHero(20).copy(passives = spent, passiveRanks = emptyMap(), gold = 49))
    vm.tapRespec()
    assertFalse(vm.respecPrompt.armed)
    assertTrue(vm.respecPrompt.note!!, "50 gold" in vm.respecPrompt.note!!)
    assertEquals(spent, vm.engine!!.hero.passives)
    // Something came up between the two taps (a haven left): told, and no longer armed.
    val (next, go) = RespecPrompt(armed = true).tapped("Return to a safe haven to respec.")
    assertFalse(go)
    assertEquals(RespecPrompt(note = "Return to a safe haven to respec."), next)
  }

  // ============================================================== 2. The Rift Stone's rolls

  @Test fun everyTierCanBeEmpoweredForGoldAndShards() {
    for (tier in 1..Rifts.STARFALL_TIER) {
      val g = atTheStone(seed = 40L + tier)
      g.offer(tier)
      val before = g.hero
      val seed = g.riftPlan!!.seed
      assertTrue("Tier $tier", g.rollRiftMods())
      val plan = g.riftPlan!!
      assertEquals(tier, plan.tier)
      assertTrue("Tier $tier: ${plan.atlas}", plan.atlas.size in 1..3 && plan.atlas.distinct() == plan.atlas)
      assertEquals(before.gold - RiftRolls.gold(tier), g.hero.gold)
      assertEquals(before.forgeShards - RiftRolls.shards(tier), g.hero.forgeShards)
      assertEquals("the same Rift, only harder", seed, plan.seed)
      assertTrue(plan.juice.quantity > 0 && plan.juice.rarity > 0 && plan.juice.runes > 0)
      // It is on the save, whatever tier it is.
      val loaded = SaveCodec.decode(SaveCodec.encode(g.hero))!!
      assertEquals(plan.atlas, if (tier > Rifts.GATE_TIER) loaded.bag.single { it.crest != null }.crest!!.atlas else loaded.rift.rolls[tier])
      assertTrue(g.openRift())
      assertEquals(plan.atlas, g.riftRun!!.plan.atlas)
      assertTrue("used up", g.hero.rift.rolls.isEmpty() && g.hero.bag.none { it.crest != null })
    }
    assertTrue("dearer the higher", RiftRolls.gold(15) > RiftRolls.gold(1) && RiftRolls.shards(15) > RiftRolls.shards(1))
  }

  @Test fun aRollThatCannotBePaidTakesNothing() {
    for (h in listOf(veteran(gold = RiftRolls.gold(8) - 1), veteran(shards = RiftRolls.shards(8) - 1))) {
      val g = atTheStone(h)
      g.offer(8)
      val before = g.hero
      assertNotNull(RiftRolls.blocker(before, g.riftPlan!!))
      assertFalse(g.rollRiftMods())
      assertEquals(before, g.hero)
    }
  }

  @Test fun rollsGiveOneToThreeModifiersAndEveryKindComesUp() {
    val r = Random(3)
    val rolls = List(4000) { RiftRolls.roll(r) }
    assertEquals(AtlasMod.entries.toSet(), rolls.flatten().toSet())
    val share = (1..3).map { n -> rolls.count { it.size == n } / 4000f }
    assertEquals(0.50f, share[0], 0.03f); assertEquals(0.35f, share[1], 0.03f); assertEquals(0.15f, share[2], 0.03f)
  }

  @Test fun aFreeTierKeepsItsRollThroughARerollAndAnotherTier() {
    val g = atTheStone()
    g.selectRiftTier(4)
    assertTrue(g.rollRiftMods())
    val mods = g.riftPlan!!.atlas
    g.selectRiftTier(2)
    assertEquals(emptyList<AtlasMod>(), g.riftPlan!!.atlas)
    g.selectRiftTier(4)
    assertEquals(mods, g.riftPlan!!.atlas)
  }

  @Test fun orbsLeaveTheRolledModifiersOnACrest() {
    val rolled = RiftCrests.of(9, emptyList(), 5L).let { it.copy(crest = it.crest!!.copy(atlas = listOf(AtlasMod.TWIN_GUARDIANS))) }
    val magic = RiftCrests.crafted(CraftOrb.TRANSMUTATION, rolled, Random(1))
    assertTrue(magic.crest!!.mods.isNotEmpty())
    assertEquals(listOf(AtlasMod.TWIN_GUARDIANS), magic.crest!!.atlas)
    // Old Crests, and ones nothing was rolled onto, are written as before.
    assertEquals("7:NO_REGEN", RiftCrest(7, listOf(RiftModifier.NO_REGEN)).encode())
    assertEquals(RiftCrest(7, listOf(RiftModifier.NO_REGEN)), RiftCrest.decode("7:NO_REGEN"))
    assertEquals(RiftCrest(7, emptyList(), listOf(AtlasMod.SWARMING)), RiftCrest.decode("7::SWARMING.NONSENSE.SWARMING"))
    assertEquals("1,0,0,,", RiftState().encode())
  }

  @Test fun swarmingFillsTheRift() {
    for (tier in listOf(2, 14)) {
      fun foes(mods: List<AtlasMod>) = (1L..4L).sumOf { s -> opened(tier, mods, s).enemies.count { it.rift && it.alive } }
      assertTrue(foes(listOf(AtlasMod.SWARMING)) > foes(emptyList()) * 1.2f)
    }
  }

  @Test fun rolledModifiersRaiseRarityAndRuneChances() {
    val plain = RiftPlan(12, RiftBiome.THORNWILD, emptyList(), 1L, crest = RiftCrest(12))
    for (m in AtlasMod.entries) assertTrue("$m", CrownRunes.guardianChance(plain.copy(atlas = listOf(m))) > CrownRunes.guardianChance(plain))
    assertEquals(opened(12, emptyList()).magicFind() + AtlasMod.pays(listOf(AtlasMod.TWIN_GUARDIANS)).rarity, opened(12, listOf(AtlasMod.TWIN_GUARDIANS)).magicFind())
    assertEquals(OrbCrafting.exaltScale(plain), OrbCrafting.exaltScale(plain.copy(atlas = emptyList())), 0f)
  }

  @Test fun embersBurstWhereCreaturesFall() {
    val g = opened(6, listOf(AtlasMod.VOLATILE_EMBERS))
    val e = g.enemies.first { it.rift && it.alive && !it.isChampion }
    val at = e.pos
    g.slay(e)
    val h = g.hazards.single { it.kind == HazardKind.MOLTEN_NOVA }
    assertEquals(at, h.pos)
    assertTrue(h.damage > 0f)
    assertTrue(opened(6, emptyList()).let { p -> p.slay(p.enemies.first { it.rift && it.alive && !it.isChampion }); p.hazards.none { it.kind == HazardKind.MOLTEN_NOVA } })
  }

  @Test fun onlyElitesAreHasted() {
    val g = (1L..20L).map { opened(9, listOf(AtlasMod.HASTED_ELITES), it) }.first { g -> g.enemies.any { it.rift && it.alive && it.isChampion } }
    for (e in g.enemies.filter { it.rift && it.alive }) {
      assertEquals(if (e.isChampion) AtlasMod.HASTE_MOVE else 1f, e.riftSpeedMul, 1e-4f)
      assertEquals(if (e.isChampion) AtlasMod.HASTE_COOLDOWN else 1f, e.riftCooldownMul, 1e-4f)
    }
    g.callGuardians()
    assertEquals(AtlasMod.HASTE_MOVE, g.riftGuardian.riftSpeedMul, 1e-4f)
  }

  @Test fun starsFallOnTheHeroUntilTheGuardianDoes() {
    val g = opened(13, listOf(AtlasMod.ASTRAL_STARFALL))
    for (e in g.enemies) if (e.rift) e.hp = 0f
    var seen = 0
    repeat(60 * 8) { g.update(1f / 60f, Vec2.ZERO, false); if (g.hazards.any { it.kind == HazardKind.STARFALL }) seen++ }
    assertTrue("a star is coming", seen > 0)
    g.callGuardians()
    g.slay(g.riftGuardian)
    repeat(60 * 3) { g.update(1f / 60f, Vec2.ZERO, false) }
    repeat(60 * 8) { g.update(1f / 60f, Vec2.ZERO, false); assertTrue(g.hazards.none { it.kind == HazardKind.STARFALL }) }
  }

  @Test fun bothTwinsMustFallInEveryBiome() {
    val biomes = mutableSetOf<RiftBiome>()
    for (seed in 1L..40L) {
      if (biomes.size == RiftBiome.entries.size) break
      val g = opened(3, listOf(AtlasMod.TWIN_GUARDIANS), seed)
      if (!biomes.add(g.riftRun!!.plan.biome)) continue
      g.callGuardians()
      val (a, b) = g.riftGuardian to g.riftTwin
      assertTrue(a.alive && b.alive)
      assertNotEquals("two signatures", a.type, b.type)
      repeat(120) { g.update(1f / 60f, Vec2.ZERO, false); }
      if (g.heroDead) continue
      val closed = g.hero.rift.completed
      g.slay(if (seed % 2 == 0L) a else b)
      assertFalse(g.riftRun!!.guardianSlain)
      assertEquals(closed, g.hero.rift.completed)
      g.slay(if (seed % 2 == 0L) b else a)
      assertTrue(g.riftRun!!.guardianSlain)
      assertEquals("closed once", closed + 1, g.hero.rift.completed)
      assertTrue(g.leaveRift(true))
      assertFalse("nothing left behind", a.alive || b.alive)
    }
    assertEquals(RiftBiome.entries.toSet(), biomes)
    val one = opened(3, emptyList()).also { it.callGuardians() }
    assertTrue(one.riftGuardian.alive && !one.riftTwin.alive)
  }

  // ============================================================== 3. The Atlas

  @Test fun onlyHighRiftsEarnPoints() {
    for (tier in 1..Rifts.STARFALL_TIER) {
      val g = opened(tier, emptyList(), seed = 90L + tier)
      g.callGuardians()
      g.slay(g.riftGuardian)
      val want = if (tier < 10) 0 else if (tier <= 12) 1 else 2
      assertEquals("Tier $tier", want, g.atlas.points)
      assertEquals("Tier $tier", want > 0, g.atlasDirty)
    }
  }

  @Test fun thePinnacleBossesPayWellOnceAndSlowlyAfter() {
    var a = RiftAtlas()
    val solarius = List(7) { a = a.solariusFell(); a.earned }
    assertEquals(listOf(2, 2, 2, 3, 3, 3, 4), solarius)
    assertEquals("each has its own count", 6, a.aurelionFell().earned)
    val g = atTheStone()
    g.slay(g.enemies.single { it.type == com.example.froddom.engine.EnemyType.ARCHON_SOLARIUS })
    assertEquals(2, g.atlas.earned)
    assertEquals(1, g.atlas.solariusFalls)
  }

  @Test fun pointsClimbTheTreeInOrderAndFillItExactly() {
    var a = RiftAtlas(earned = 3)
    assertNull("the upper node waits", a.allocate("uq2"))
    repeat(3) { a = a.allocate("uq1")!! }
    assertEquals(0, a.points)
    assertNull("no points left", a.allocate("uq2"))
    assertEquals(30, a.percent(AtlasPerk.UNIQUES))
    repeat(60) { a = a.closed(15) }
    assertEquals(RiftAtlas.MAX_POINTS, a.earned)
    for (n in RiftAtlas.NODES) repeat(n.maxRank) { a = a.allocate(n.id) ?: a }
    assertEquals(0, a.points)
    for (n in RiftAtlas.NODES) assertEquals(n.maxRank, a.rank(n.id))
    assertEquals(a, RiftAtlas.decode(a.encode()))
    assertEquals(RiftAtlas(), RiftAtlas.decode("rubbish"))
    assertEquals("overspent ranks come back as points", 1, RiftAtlas.decode("1,0,0,0,uq2:2.rn1:3").spent)
  }

  @Test fun itsPerksReachTheRift() {
    var full = RiftAtlas(earned = RiftAtlas.MAX_POINTS)
    for (n in RiftAtlas.NODES) repeat(n.maxRank) { full = full.allocate(n.id)!! }
    for (tier in listOf(4, 12)) {
      fun foes(a: RiftAtlas) = (1L..4L).sumOf { s -> opened(tier, emptyList(), s, a).enemies.count { it.rift && it.alive } }
      assertTrue(foes(full) > foes(RiftAtlas()) * 1.2f)
    }
    fun hoard(a: RiftAtlas): Pair<Int, Int> {
      var relics = 0
      // One hero closing Rift after Rift: a fresh engine for each took most of this test's time.
      val g = atTheStone(atlas = a)
      repeat(150) {
        g.offer(11)
        assertTrue(g.openRift())
        g.callGuardians()
        g.drops.clear()
        g.slay(g.riftGuardian)
        relics += g.drops.count { it.item?.rarity == Rarity.RELIC }
        assertTrue(g.leaveRift(true))
        g.placeHero(g.world.riftStone + Vec2(0f, 1.2f))
      }
      val r = Random(8)
      val rare = (1..2000).count { CrownRunes.rollDrop(38, true, 1L, r, rarer = a.percent(AtlasPerk.RUNE_TIER) / 100f).rarity == Rarity.RARE }
      return relics to rare
    }
    val (r0, c0) = hoard(RiftAtlas())
    val (r1, c1) = hoard(full)
    assertTrue("Relics $r0 -> $r1", r1 > r0 + 15)
    assertEquals(0.30f, (c1 - c0) / 2000f, 0.05f)
  }

  @Test fun everyHeroSharesTheAtlasAndBackupsCarryIt() = withMain {
    val store = MapStore()
    store.map[RiftAtlas.KEY] = RiftAtlas(earned = 4).encode()
    store.map[SaveSlots.slotKey(1)] = SaveCodec.encode(veteran())
    val vm = playing(veteran(), store)
    vm.allocateAtlas("pk1")
    vm.exitToTitle()
    vm.playSlot(1)
    assertEquals(1, vm.engine!!.atlas.rank("pk1"))
    assertEquals(3, vm.engine!!.atlas.points)
    val saved = RiftAtlas.decode(store.map[RiftAtlas.KEY])
    assertEquals(1, saved.rank("pk1"))
    val back = SaveFile.read(SaveFile.export(store.map, "2026-12-24T00:00:00Z")) as SaveFile.Read.Good
    assertEquals(saved.encode(), back.changes()[RiftAtlas.KEY])
    val old = SaveFile.read(SaveFile.export(store.map - RiftAtlas.KEY, "2026-12-24T00:00:00Z")) as SaveFile.Read.Good
    assertFalse("an older backup doesn't wipe it", RiftAtlas.KEY in old.changes())
  }

  // ---- The balance bot's gear score knows every attribute ----

  private fun fresh(c: HeroClass, level: Int) = StarterKit.newHero(HeroProfile.create("Judge", c)).copy(level = level)

  @Test fun everyNumberAnItemCanCarryIsAnAttribute() {
    val fields = Stats::class.java.declaredFields.filter { it.type == Int::class.java && !Modifier.isStatic(it.modifiers) }.onEach { it.isAccessible = true }
    assertEquals("a field of Stats without a StatKind", StatKind.entries.size, fields.size)
    assertEquals(StatKind.entries.toSet(), GearAttributes.ONE.keys)
    // Each kind reads a field of its own.
    assertEquals(fields.map { it.name }.toSet(), GearAttributes.ONE.values.map { one -> fields.single { it.getInt(one) == 1 }.name }.toSet())
    for (t in AffixType.entries) assertEquals(t.name, 1, t.toStats(10).lines().size)
  }

  @Test fun noItemAttributeIsUnmappedInTheGearScore() {
    val unmapped = ArrayList<String>()
    for (p in BuildPreset.ALL) for (level in listOf(12, 30, 50)) {
      val hero = fresh(p.heroClass, level)
      for (k in StatKind.entries) {
        val worth = p.worth(hero, hero.stats, k)
        val none = GearAttributes.role(k, p.heroClass) == StatRole.NONE
        if (if (none) worth != 0f else worth <= 0f) unmapped += "${p.id} Lv $level $k $worth"
      }
      // A set order names every attribute itself, also those it leaves at nothing.
      if (p.priorities.isNotEmpty()) unmapped += (StatKind.entries - p.priorities.keys).map { "${p.id} $it has no place in the order" }
    }
    assertEquals("attributes the gear score misses", emptyList<String>(), unmapped)
    // Nothing is without use to everyone.
    for (k in StatKind.entries) assertTrue(k.name, HeroClass.entries.any { GearAttributes.role(k, it) != StatRole.NONE })
  }

  @Test fun cooldownReductionIsWorthMoreToThoseWhoLiveByTheirSkills() {
    fun share(id: String) = BuildPreset.matching(id).single().let { p -> fresh(p.heroClass, 50).let { h -> p.worth(h, h.stats, StatKind.COOLDOWN_REDUCTION) / p.worth(h, h.stats, StatKind.DAMAGE_PCT) } }
    assertTrue(share("bear_ironclad_bastion") > share("cat_hawk") && share("cat_hawk") > share("weasel_hawk"))
    assertTrue(share("weasel_shadow") > share("weasel_hawk"))
    assertTrue(share("mole_conduit") > share("mole_arcanist"))
    // For all that, a Mole is after spell damage first.
    for (p in BuildPreset.ALL.filter { it.priorities.isNotEmpty() }) for (level in listOf(12, 30, 50)) {
      val h = fresh(p.heroClass, level)
      val worth = StatKind.entries.associateWith { p.worth(h, h.stats, it) / GearAttributes.unit(it, level).roundToInt().coerceAtLeast(1) * GearAttributes.unit(it, level) }
      val spells = setOf(StatKind.SPELL_POWER, StatKind.SHADOW_DAMAGE, StatKind.DAMAGE_PCT)
      assertTrue("${p.id} Lv $level $worth", spells.minOf { worth.getValue(it) } > (worth - spells).values.max())
    }
  }

  @Test fun theGearScoreStopsWhereTheGameDoes() {
    val caps = mapOf(
      StatKind.CRIT to CombatEngine.MAX_CRIT, StatKind.BLOCK to CombatEngine.MAX_BLOCK, StatKind.DAMAGE_REDUCTION to GameEngine.MAX_DAMAGE_REDUCTION,
      StatKind.EVASION to GameEngine.MAX_EVASION, StatKind.COOLDOWN_REDUCTION to GameEngine.MAX_COOLDOWN_REDUCTION,
    )
    for (p in BuildPreset.ALL) for ((k, cap) in caps) {
      val hero = fresh(p.heroClass, 50)
      assertEquals("${p.id} $k", 0f, p.worth(hero, GearAttributes.worn(hero.stats, k, cap), k), 0f)
    }
  }
}
