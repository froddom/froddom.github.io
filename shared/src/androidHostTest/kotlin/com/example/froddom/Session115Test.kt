package com.example.froddom

import com.example.froddom.data.HeroRepository
import com.example.froddom.data.SaveFile
import com.example.froddom.data.SaveStore
import com.example.froddom.domain.Achievement
import com.example.froddom.domain.AchievementKind
import com.example.froddom.domain.Act3State
import com.example.froddom.domain.Act4State
import com.example.froddom.domain.Apex
import com.example.froddom.domain.ApexState
import com.example.froddom.domain.ChartState
import com.example.froddom.domain.CritOverflow
import com.example.froddom.domain.CrownRune
import com.example.froddom.domain.CrownRunes
import com.example.froddom.domain.Deeds
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.PassiveTree
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RiftModifier
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SaveSlots
import com.example.froddom.domain.Slot
import com.example.froddom.domain.StarChart
import com.example.froddom.domain.StarLenses
import com.example.froddom.domain.StarOffering
import com.example.froddom.domain.StarterKit
import com.example.froddom.domain.Stats
import com.example.froddom.domain.Unlock
import com.example.froddom.domain.Vision
import com.example.froddom.domain.VisionRealm
import com.example.froddom.engine.AiState
import com.example.froddom.engine.AttackKind
import com.example.froddom.engine.Bestiary
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.GameEvent
import com.example.froddom.engine.Hit
import com.example.froddom.engine.Untouched
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.VisionCast
import com.example.froddom.ui.DrawerTab
import com.example.froddom.ui.GameViewModel
import com.example.froddom.ui.Modal
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 115: Crit Chance past its cap as Critical Strike Damage, and the account's achievements. */
@OptIn(ExperimentalCoroutinesApi::class)
class Session115Test {
  private val dt = 1f / 60f

  // ============================================================== 1. Crit Overflow

  @Test fun upToTheCapNothingIsConverted() {
    for (raw in -5..75) {
      assertEquals(0, CritOverflow.damagePct(raw))
      assertEquals(raw.coerceAtLeast(0), CritOverflow.chance(raw))
      assertNull(CritOverflow.note(raw))
    }
    assertEquals(CombatEngine.MAX_CRIT, CritOverflow.CAP)
  }

  @Test fun everyTwoPercentPastItAreOneOfDamage() {
    assertEquals(listOf(0, 1, 1, 2, 30, 77), listOf(76, 77, 78, 79, 135, 230).map(CritOverflow::damagePct))
    for (raw in 76..400) { assertEquals(75, CritOverflow.chance(raw)); assertEquals((raw - 75) / 2, CritOverflow.damagePct(raw)) }
  }

  @Test fun theSheetSaysBoth() {
    assertEquals("75% (135% raw → +30% Crit Dmg)", CritOverflow.describe(135))
    assertEquals("75%", CritOverflow.describe(75))
    assertEquals("40%", CritOverflow.describe(40))
    assertEquals("230% raw → +77% Crit Dmg", CritOverflow.note(230))
  }

  /** The mean blow of a plain swing and of a critical one, over many, of a hero with [crit] % on their sheet. */
  private fun blows(crit: Int, overflow: Boolean): Triple<Float, Float, Float> {
    val ring = Item(900L, "Ring of Test", Slot.RING, Rarity.NORMAL, 1, Stats(critChance = crit, flatDamage = 1000), emptyList(), "Gold Signet")
    val bare = HeroState(HeroProfile.create("Critter", HeroClass.PALADIN), level = 20)
    val h = bare.copy(equipment = bare.equipment.equip(ring).first).let { w -> w.copy(equipment = bare.equipment.equip(ring.copy(implicit = Stats(critChance = crit - (w.stats.critChance - crit), flatDamage = 1000))).first) }
    assertEquals(crit, h.stats.critChance)
    val g = GameEngine(h, seed = 5L, championOdds = ChampionOdds.NONE, wandererChance = 0f).also { it.critOverflow = overflow }
    val hit = GameEngine::class.java.declaredMethods.single { it.name == "hit" && it.parameterCount == 3 }.apply { isAccessible = true }
    val all = List(4000) { hit.invoke(g, 1f, com.example.froddom.engine.DamageTag.PLAIN, CombatEngine.CRIT_MULTIPLIER) as Hit }
    return Triple(all.filter { !it.crit }.map { it.amount }.average().toFloat(), all.filter { it.crit }.map { it.amount }.average().toFloat(), all.count { it.crit } / 4000f)
  }

  @Test fun aCritLandsForTheOverflowAndNothingElseChanges() {
    for ((crit, multiplier) in listOf(60 to 1.75f, 75 to 1.75f, 135 to 2.05f, 230 to 2.52f)) {
      val (plain, critical, share) = blows(crit, true)
      assertEquals("$crit%", multiplier, critical / plain, 0.02f)
      assertEquals("$crit%", CritOverflow.chance(crit) / 100f, share, 0.03f)
    }
    val (off, on) = blows(135, false) to blows(135, true)
    assertEquals("the same dice, the same plain blows", off.first, on.first, 0f)
    assertEquals(1.75f, off.second / off.first, 0.02f)
    assertEquals(off.third, on.third, 0f)
  }

  // ============================================================== 2. The Visions

  private fun walker(): HeroState = hero(level = 50).riftsOpen().unkillable().copy(act4 = Act4State(entered = true, aurelionSlain = true), heralds = Unlock.entries.toSet())
    .copy(chart = ChartState(StarChart.visions.map { it.id }.toSet(), 68), apex = ApexState(keys = 2, opened = true))
  private fun engine() = GameEngine(walker(), seed = 11L, championOdds = ChampionOdds.NONE, wandererChance = 0f).apply { placeHero(world.astrolabe + Vec2(0f, 1f)) }
  private fun enter(v: Vision, mods: Int = 0, offerings: Int = 0): GameEngine = engine().apply {
    val burned = StarOffering.entries.take(offerings).toSet()
    burned.forEach { o -> giveOffering(o) }
    assertTrue(v.name, openVision(v, giveLens(v, RiftModifier.entries.take(mods)).id, burned))
  }
  private fun GameEngine.giveOffering(o: StarOffering) { GameEngine::class.java.declaredMethods.single { it.name.startsWith("setHero") }.apply { isAccessible = true }.invoke(this, hero.addOffering(o, 1)) }
  private fun GameEngine.boss(): Enemy = enemies.single { it.vision && it.alive && it.riftGuardian }
  private fun GameEngine.fell(e: Enemy) = damageEnemy(e, Hit(1e12f, false), lifeOnHit = false)
  private val GameEngine.feats get() = events.filterIsInstance<GameEvent.Feat>().map { it.achievement }.toSet()

  @Test fun aJuicedMapCountsForItsTiersBracket() {
    val brackets = mapOf(1 to Achievement.JUICED_I, 5 to Achievement.JUICED_I, 6 to Achievement.JUICED_II, 10 to Achievement.JUICED_II, 11 to Achievement.JUICED_III, 15 to Achievement.JUICED_III)
    for ((tier, a) in brackets) {
      val g = enter(StarChart.ofTier(tier).first(), 6, 3)
      assertEquals(6, g.visionRun!!.plan.modifiers.size)
      assertTrue("not before its Guardian falls", g.feats.isEmpty())
      g.fell(g.boss())
      assertEquals("Tier $tier", setOf(a), g.feats.filter { it.kind == AchievementKind.JUICED }.toSet())
    }
  }

  @Test fun aMapShortOfAModifierOrAnOfferingIsNotJuiced() {
    for ((mods, offerings) in listOf(5 to 3, 6 to 2, 0 to 3, 6 to 0)) {
      val g = enter(StarChart.ofTier(6).first(), mods, offerings)
      g.fell(g.boss())
      assertTrue("$mods modifiers, $offerings offerings", g.feats.none { it.kind == AchievementKind.JUICED })
    }
    val full = StarOffering.entries.take(3).toSet()
    fun plan(tier: Int, mods: Int) = StarChart.plan(StarLenses.of(StarChart.ofTier(tier).first(), RiftModifier.entries.take(mods), 1), 50, full)!!
    assertEquals(Achievement.JUICED_III, Achievement.juiced(plan(15, 6)))
    assertEquals("more than six will do", Achievement.JUICED_III, Achievement.juiced(plan(15, 6).copy(modifiers = RiftModifier.entries.take(8))))
    assertNull(Achievement.juiced(Apex.plan(50, full)))
  }

  @Test fun aFullClearNeedsEveryCreatureAndTheGuardianFromTierTen() {
    for (tier in listOf(9, 10, 15)) for (guardianLast in listOf(true, false)) {
      val g = enter(StarChart.ofTier(tier).first())
      val boss = g.boss()
      if (!guardianLast) g.fell(boss)
      val pack = g.enemies.filter { it.vision && !it.riftGuardian && it.alive }
      assertEquals(pack.size, g.visionLeft)
      pack.dropLast(1).forEach { g.fell(it) }
      if (guardianLast) { g.fell(pack.last()); assertFalse(Achievement.FULL_CLEAR in g.feats); g.fell(boss) }
      else { assertFalse("one is left", Achievement.FULL_CLEAR in g.feats); g.fell(pack.last()) }
      assertEquals("Tier $tier, Guardian last: $guardianLast", tier >= 10, Achievement.FULL_CLEAR in g.feats)
    }
  }

  // ============================================================== 3. Untouched

  /** The boss of [t], awake, and the hero four tiles from it with nobody else about. */
  private fun duel(t: EnemyType): Pair<GameEngine, Enemy> {
    val g = if (t == EnemyType.AETHERION) engine().apply { assertTrue(openApex()) } else enter(StarChart.visions.first { VisionCast.guardian(it.guardian) == t })
    val e = g.boss()
    assertEquals(t, e.type)
    g.enemies.filter { it.vision && it !== e && it.alive }.forEach { g.fell(it) }
    g.placeHero(e.pos + Vec2(4f, 0f))
    e.state = AiState.CHASE
    e.attackTimer = 0f
    g.events.clear()
    return g to e
  }
  private fun GameEngine.keepNear(e: Enemy) { hp = stats.maxHp.toFloat(); if (pos.dist(e.pos) > 7f) placeHero(e.pos + Vec2(4f, 0f)) }

  @Test fun theAbbotTheSixAndAetherionEachHaveOne() {
    assertEquals(setOf(EnemyType.ABBOT_HOLLOWBONE, EnemyType.AETHERION) + VisionRealm.entries.map { VisionCast.guardian(it.guardian) }, Untouched.TYPES)
    assertEquals(Achievement.entries.filter { it.kind == AchievementKind.UNTOUCHED }.toSet(), Untouched.TYPES.map { Untouched.of(it)!!.achievement }.toSet())
    assertNull(Untouched.of(EnemyType.GRIMFANG))
  }

  @Test fun aBossFelledBeforeItStrikesIsFelledUntouched() {
    for (t in Untouched.TYPES) {
      val (g, e) = duel(t)
      g.fell(e)
      assertTrue("$t", Untouched.of(t)!!.achievement in g.feats)
    }
  }

  @Test fun everyAttackAGuardianTellsIsInItsRuleAndStandingInThemSpoilsTheFeat() {
    for (t in Untouched.TYPES) {
      val (g, e) = duel(t)
      val told = mutableSetOf<AttackKind>()
      var time = 0f
      while (time < 30f) {
        g.keepNear(e)
        e.hp = e.maxHp * 0.45f // all it can do
        if (e.telegraph() != null) told += e.pendingAttack!!
        g.update(dt, Vec2.ZERO, false)
        time += dt
      }
      assertTrue("$t tells $told", (told.isNotEmpty() || t == EnemyType.MYCELIA) && Untouched.of(t)!!.attacks.containsAll(told))
      assertTrue("$t struck a hero who never stepped aside", e.struck)
      g.fell(e)
      assertFalse("$t", Untouched.of(t)!!.achievement in g.feats)
    }
  }

  @Test fun eachOfItsHazardsSpoilsItAndNobodyElsesDoes() {
    for (t in Untouched.TYPES) for (k in Untouched.of(t)!!.hazards) assertEquals(t, Untouched.ownerOf(k.name))
    assertNull(Untouched.ownerOf("SPIKES"))
    val (g, e) = duel(EnemyType.BRAMBLEHEART)
    fun blow(attack: AttackKind?) { e.struck = false; e.pendingAttack = null; e.lastAttack = attack; g.hp = g.stats.maxHp.toFloat(); g.hurtHero(1f, e) }
    blow(AttackKind.THORN_VOLLEY); assertTrue(e.struck)
    blow(AttackKind.SLASH); assertFalse("a plain swing", e.struck)
    blow(null); assertFalse(e.struck)
    val wolf = g.enemies.first { it.type != e.type && !it.alive }
    e.struck = false; wolf.lastAttack = AttackKind.THORN_VOLLEY; g.hurtHero(1f, wolf); assertFalse("somebody else's blow", e.struck)
  }

  @Test fun aDodgedBlowIsNoneAndAFreshFightStartsClean() {
    val g = GameEngine(endgameHero(16).unkillable(), seed = 3L, championOdds = ChampionOdds.NONE, wandererChance = 0f)
    val abbot = g.abbot
    abbot.lastAttack = AttackKind.BONE_NOVA
    val invulnerable = GameEngine::class.java.getDeclaredField("invulnTimer").apply { isAccessible = true }
    invulnerable.setFloat(g, 1f)
    assertFalse(g.hurtHero(5f, abbot)); assertFalse("dodged", abbot.struck)
    invulnerable.setFloat(g, 0f)
    assertTrue(g.hurtHero(5f, abbot)); assertTrue(abbot.struck)
    abbot.reset(); assertFalse(abbot.struck)
    g.fell(abbot); assertTrue(Achievement.UNTOUCHED_ABBOT in g.feats)
  }

  // ============================================================== 4. The account

  private class MapStore(val map: MutableMap<String, String> = mutableMapOf()) : SaveStore {
    override suspend fun readAll(): Map<String, String> = map.toMap()
    override suspend fun update(transform: (Map<String, String>) -> Map<String, String?>) = transform(map.toMap()).forEach { (k, v) -> if (v == null) map.remove(k) else map[k] = v }
  }
  private val store = MapStore()
  private val kept get() = Deeds.decode(store.map[Deeds.KEY])
  private fun fresh(name: String, c: HeroClass = HeroClass.PALADIN) = StarterKit.newHero(HeroProfile.create(name, c)).copy(campaignGuideSeen = true, endgameGuideSeen = true)
  private fun put(slot: Int, h: HeroState) { store.map[SaveSlots.MIGRATED_KEY] = "1"; store.map[SaveSlots.slotKey(slot)] = SaveCodec.encode(h) }
  private fun game(body: (GameViewModel) -> Unit) {
    Dispatchers.setMain(UnconfinedTestDispatcher())
    try { body(GameViewModel(HeroRepository(store))) } finally { Dispatchers.resetMain() }
  }
  private var clock = 1_000_000_000L
  private fun GameViewModel.run(seconds: Float = 0.5f) = repeat((seconds * 20).toInt()) { clock += 50_000_000L; onFrame(clock) }
  private val GameViewModel.popups get() = state.value.toasts.filter { it.heading != null }.map { it.text }
  private fun sunward(name: String, c: HeroClass) = fresh(name, c).copy(act3 = Act3State(solariusSlain = true))

  @Test fun everyPageOfTheBestiaryCanBeInked() {
    assertTrue(Bestiary.entries.none { it.type == EnemyType.AMBER_CHRYSALIS })
    val all = Deeds(beasts = Bestiary.entries.map { it.type.name }.toSet())
    assertTrue(Achievement.FULL_BESTIARY.done(all))
    assertFalse(Achievement.FULL_BESTIARY.done(all.copy(beasts = all.beasts - all.beasts.first())))
  }

  @Test fun deedsAreWrittenReadAndOnlyEverAdded() {
    val d = Deeds(setOf("moss_vault", "a_later_star"), setOf("GRIMFANG"), setOf("PALADIN"), setOf("JUICED_I"), setOf("JUICED_I"))
    assertEquals(d, Deeds.decode(d.encode()))
    assertEquals(Deeds(), Deeds.decode(null)); assertEquals(Deeds(), Deeds.decode("rubbish;=;;visions"))
    assertEquals(d, d + Deeds()); assertEquals(d, Deeds() + d)
    assertEquals(setOf("PALADIN", "WARLOCK"), (d + Deeds(classes = setOf("WARLOCK"))).classes)
    assertEquals("a star it doesn't know is kept, not counted", 1, d.stars)
  }

  @Test fun progressIsTheWholeAccountsAndUnlocksOnce() {
    val d = Deeds(visions = StarChart.visions.drop(1).map { it.id }.toSet())
    assertEquals(67, Achievement.STAR_CARTOGRAPHER.progress(d)); assertEquals(68, Achievement.STAR_CARTOGRAPHER.goal)
    assertTrue(d.settled().second.isEmpty())
    val (done, new) = (d + Deeds(visions = setOf(StarChart.visions.first().id))).settled()
    assertEquals(listOf(Achievement.STAR_CARTOGRAPHER), new); assertEquals(1, done.earned)
    assertTrue("not again", done.settled().second.isEmpty())
    assertTrue("once given it stays", Achievement.STAR_CARTOGRAPHER.done(Deeds(unlocked = done.unlocked)))
  }

  @Test fun oldSavesAreGivenWhatTheyProve() {
    HeroClass.entries.forEachIndexed { i, c -> put(i, sunward("Hero$i", c).copy(chart = ChartState(StarChart.visions.filterIndexed { n, _ -> n % 4 == i }.map { it.id }.toSet(), 17))) }
    game { vm ->
      assertEquals(68, vm.deeds.stars)
      assertEquals(setOf(Achievement.STAR_CARTOGRAPHER.name, Achievement.FOUR_CROWNS.name), vm.deeds.unlocked)
      assertEquals("and kept", vm.deeds, kept)
      assertTrue("Solarius is proven by their quests", "ARCHON_SOLARIUS" in vm.deeds.beasts)
      vm.playSlot(0); vm.run()
      assertEquals(listOf("Star Cartographer", "Four Paths to the Sun"), vm.popups)
    }
    game { vm -> vm.playSlot(1); vm.run(); assertTrue("told once an account", vm.popups.isEmpty()) }
  }

  @Test fun aDeletedHerosDeedsStayAndAnotherHeroGoesOnFromThem() {
    put(0, sunward("Cat", HeroClass.PALADIN))
    game { vm -> vm.deleteSlot(0) }
    assertNull(store.map[SaveSlots.slotKey(0)])
    for ((i, c) in (HeroClass.entries - HeroClass.PALADIN).withIndex()) put(i, sunward("Hero$i", c))
    game { vm -> assertTrue(Achievement.FOUR_CROWNS.name in vm.deeds.unlocked) }
  }

  @Test fun aFeatInPlayIsGivenSavedAndShownAfterTheMenuCloses() {
    put(0, fresh("Sprig"))
    game { vm ->
      vm.playSlot(0); vm.run()
      assertEquals(0, vm.deeds.earned)
      vm.openDrawer(DrawerTab.GEAR)
      vm.engine!!.events += GameEvent.Feat(Achievement.JUICED_II)
      vm.run()
      assertTrue(Achievement.JUICED_II.name in kept.unlocked)
      assertTrue("a toast would lie under the drawer", vm.popups.isEmpty())
      vm.closeModal(); vm.run()
      assertEquals(listOf("Juiced II"), vm.popups)
      vm.engine!!.events += GameEvent.Feat(Achievement.JUICED_II); vm.run()
      assertEquals("only once", 1, vm.popups.size)
    }
  }

  @Test fun thePageOpensFromTheDrawerAndThePauseMenu() {
    put(0, fresh("Sprig"))
    game { vm ->
      vm.playSlot(0)
      vm.openDrawer(DrawerTab.CHRONICLE); vm.openAchievements(fromDrawer = true)
      assertEquals(Modal.ACHIEVEMENTS, vm.state.value.modal)
      vm.closeModal(); assertEquals(Modal.DRAWER to DrawerTab.CHRONICLE, vm.state.value.modal to vm.state.value.drawerTab)
      vm.closeModal(); vm.pause(); vm.openAchievements(fromDrawer = false)
      assertEquals(Modal.ACHIEVEMENTS, vm.state.value.modal)
      vm.closeModal(); assertEquals(Modal.NONE, vm.state.value.modal); assertFalse(vm.state.value.paused)
    }
  }

  @Test fun threeJewelsAtOnceAndOnlyInOpenSockets() {
    fun rune(i: Int) = CrownRunes.roll(CrownRune.EMERALD_GALE, 30, Rarity.RARE, 100L + i, Random(i))
    val all = PassiveTree.nodesFor(HeroClass.PALADIN).map { it.id }.toSet()
    val sockets = PassiveTree.sockets
    val h = HeroState(HeroProfile.create("Jewel", HeroClass.PALADIN), level = 50, passives = all)
    assertEquals(3, sockets.size)
    assertTrue(Deeds.of(h.copy(runes = sockets.take(2).mapIndexed { i, s -> s.id to rune(i) }.toMap())).feats.isEmpty())
    val three = h.copy(runes = sockets.mapIndexed { i, s -> s.id to rune(i) }.toMap())
    assertEquals(setOf(Achievement.THREE_JEWELS.name), Deeds.of(three).feats)
    assertTrue("asleep after a respec", Deeds.of(three.copy(passives = emptySet())).feats.isEmpty())
  }

  @Test fun aBackupCarriesThemAndAnImportOnlyAdds() {
    put(0, fresh("Sprig"))
    store.map[Deeds.KEY] = Deeds(feats = setOf("JUICED_I")).encode()
    val good = SaveFile.read(SaveFile.export(store.map, "2027-01-01T00:00:00Z")) as SaveFile.Read.Good
    val here = mapOf(Deeds.KEY to Deeds(feats = setOf("FULL_CLEAR")).encode())
    assertEquals(setOf("JUICED_I", "FULL_CLEAR"), Deeds.decode(good.changes(here)[Deeds.KEY]).feats)
    assertFalse("an older backup leaves them alone", Deeds.KEY in SaveFile.Read.Good(mapOf(SaveSlots.slotKey(0) to "x"), emptyList()).changes(here))
    assertEquals(Deeds(feats = setOf("JUICED_I")), runBlocking { HeroRepository(store).load() }.deeds.copy(beasts = emptySet()))
  }

  @Test fun theListIsSixteenInFiveKindsAndFitsItsCards() {
    assertEquals(mapOf("VISIONS" to 2, "BESTIARY" to 1, "UNTOUCHED" to 8, "JUICED" to 3, "MILESTONES" to 2), Achievement.entries.groupBy { it.kind.name }.mapValues { it.value.size })
    for (a in Achievement.entries) { assertTrue(a.name, a.title.length <= 24 && a.text.length <= 110); assertEquals(0, a.progress(Deeds())) }
  }
}
