package com.example.froddom

import com.example.froddom.data.HeroRepository
import com.example.froddom.data.SaveStore
import com.example.froddom.domain.ChartState
import com.example.froddom.domain.Chronicle
import com.example.froddom.domain.ElderStep
import com.example.froddom.domain.ForgeAction
import com.example.froddom.domain.ForgeResult
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RiftState
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SaveSlots
import com.example.froddom.domain.SkillSlot
import com.example.froddom.domain.Slot
import com.example.froddom.domain.StoryState
import com.example.froddom.domain.Unlock
import com.example.froddom.domain.Waystone
import com.example.froddom.domain.elderDialogue
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.GameEvent
import com.example.froddom.engine.Hit
import com.example.froddom.engine.Interaction
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.ui.Camera
import com.example.froddom.ui.GameViewModel
import com.example.froddom.ui.plateLift
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Session 95: the Hearth Outpost and the Astronomer's Lee are towns with a trader and a forge, and Rifts and Visions announce themselves when they open. */
@OptIn(ExperimentalCoroutinesApi::class)
class Session95Test {
  private val w = World(1)
  private val outpost = "The Hearth Outpost" to w.spireArrival
  private val lee = "The Astronomer's Lee" to w.starfallArrival
  private val newTowns = listOf(outpost, lee)
  private fun folk(town: Vec2) = w.fixedNpcs.filter { w.isTown(it.pos) && w.areaAt(it.pos) == w.areaAt(town) }

  private fun rich(level: Int = 40): HeroState {
    val loot = LootGenerator(Random(5), 500)
    val h = endgameHero(level).copy(gold = 100_000, forgeShards = 5_000, nextItemId = 900)
    return h.copy(bag = List(4) { loot.roll(itemLevel = 30, minRarity = Rarity.RARE, slot = Slot.MAIN_HAND) })
  }
  private fun GameEngine.run(seconds: Float) = repeat((seconds * 60).toInt()) { update(1f / 60f, Vec2.ZERO, false) }

  // ---- 1. Towns ----

  @Test fun theFourHubsAreTownsAndTheRestStopsAreNot() {
    for (at in listOf(w.heroSpawn, w.holdArrival, outpost.second, lee.second)) assertTrue("$at", w.isTown(at) && (w.zoneAt(at).safe || w.inSanctuary(at)))
    assertEquals(newTowns.map { it.first }, newTowns.map { w.townName(it.second) })
    assertNull(w.townName(w.heroSpawn))
    for (z in listOf(Waystone.CLOCKWORK_BELFRY, Waystone.SPIRE_SUMMIT, Waystone.ASTRAL_CAUSEWAY, Waystone.STAR_CROWN)) assertFalse("$z", w.isTown(w.waystoneArrival(z)))
    assertFalse("out of the Outpost's door", w.isTown(w.spire(Vec2(20f, 26f))))
    assertFalse("out of the Lee's", w.isTown(w.starfall(Vec2(26f, 96f))))
  }

  @Test fun everyTownHasATraderAForgeAStashAHearthAndAWaystone() {
    for (at in listOf(w.heroSpawn, w.holdArrival, outpost.second, lee.second)) {
      val kinds = folk(at).map { it.kind }
      for (k in listOf(NpcKind.QUARTERMASTER, NpcKind.BLACKSMITH, NpcKind.STASH, NpcKind.CAMPFIRE, NpcKind.WAYSTONE)) assertEquals("$k at $at", 1, kinds.count { it == k })
    }
    val keepers = w.fixedNpcs.filter { it.kind == NpcKind.QUARTERMASTER || it.kind == NpcKind.BLACKSMITH }
    assertEquals("each has a name of their own", keepers.size, keepers.map { it.keeperName }.toSet().size)
  }

  @Test fun theHeroSellsBuysSalvagesAndTempersInBothNewTowns() {
    for ((name, at) in newTowns) {
      val g = GameEngine(rich(), World(1), seed = 3)
      g.placeHero(at)
      assertTrue(name, g.inTown && g.inHaven)
      for ((kind, label) in listOf(NpcKind.QUARTERMASTER to "Trade", NpcKind.BLACKSMITH to "Forge")) {
        val keeper = folk(at).single { it.kind == kind }
        // Walked up to from every open side, it is they who are offered.
        val sides = (0 until 8).map { keeper.pos + Vec2.fromAngle(it * 0.785f, 1.1f) }.filter { !g.world.isSolidAt(it) && g.world.resolve(it, 0.35f).dist(it) < 0.05f }
        assertTrue("$name: $kind can be reached", sides.size >= 3)
        for (s in sides) { g.placeHero(s); assertEquals("$name at $s", keeper, (g.interaction() as Interaction.WithNpc).npc) }
        assertEquals(label, g.interaction()!!.label)
        g.events.clear(); g.interact()
        assertTrue(g.events.any { it == GameEvent.OpenNpc(kind) })
        assertEquals(keeper.keeperName, g.keeper(kind).keeperName)
      }
      val gold = g.hero.gold
      assertTrue(g.sell(g.hero.bag[0])); assertTrue(g.hero.gold > gold)
      assertTrue(g.buy(g.shopStock.first()))
      val shards = g.hero.forgeShards
      assertTrue(g.salvage(g.hero.bag[0]) > 0); assertTrue(g.hero.forgeShards > shards)
      val blade = g.hero.bag[0]
      val r = g.forge(blade, ForgeAction.TEMPER)
      assertTrue("$name: $r", r is ForgeResult.Success)
      assertEquals(blade.temper + 1, g.hero.bag.first { it.id == blade.id }.temper)
    }
  }

  @Test fun theFacilitiesStandClearOfOneAnother() {
    for ((name, at) in newTowns) {
      val f = folk(at)
      for (a in f) for (b in f) if (a !== b && a.kind.ordinal < b.kind.ordinal) assertTrue("$name: ${a.kind} and ${b.kind} ${a.pos.dist(b.pos)}", a.pos.dist(b.pos) >= 3.3f)
      for (n in f) for (o in w.fixedObstacles) if (o.pos.dist(n.pos) < 4f && n.kind != NpcKind.WAYSTONE)
        assertTrue("$name: ${n.kind} in a ${o.kind}", o.pos.dist(n.pos) > o.radius + 0.3f)
      val props = w.fixedObstacles.filter { w.isTown(it.pos) && w.areaAt(it.pos) == w.areaAt(at) }
      for (a in props) for (b in props) if (a !== b) assertTrue("$name: a ${a.kind} in a ${b.kind}", a.pos.dist(b.pos) >= (a.radius + b.radius) * 0.95f)
      // On foot from where the hero arrives to each of them, and out of the door.
      val reach = Reach(w, at)
      for (n in f) assertTrue("$name: no way to ${n.kind}", reach.near(n.pos))
    }
  }

  /** Walkable half-tile steps from a point. */
  private class Reach(w: World, from: Vec2) {
    private val seen = HashSet<Pair<Int, Int>>()
    private val at = ArrayList<Vec2>()
    init {
      val queue = ArrayDeque(listOf(0 to 0))
      while (queue.isNotEmpty()) {
        val (x, y) = queue.removeFirst()
        if (!seen.add(x to y)) continue
        val p = from + Vec2(x * 0.5f, y * 0.5f)
        if (!w.isTown(p) || w.isSolidAt(p) || w.resolve(p, 0.35f).dist(p) > 0.1f) continue
        at += p
        for ((dx, dy) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) queue += (x + dx) to (y + dy)
      }
    }
    fun near(p: Vec2) = at.any { it.dist(p) < 1.6f }
  }

  /** The renderer's own plates, their letters measured generously, on a wide view and an upright phone. */
  @Test fun theNamePlatesOverlapNowhere() {
    val names = mapOf(NpcKind.CAMPFIRE to "Astronomer's Hearth", NpcKind.STASH to "Stash Chest", NpcKind.JUNIPER to "Juniper the Beacon-Keeper", NpcKind.ASTRONOMER to "Astronomer Lyra",
      NpcKind.RETURN_LIFT to "Lift to the Lantern-Hold", NpcKind.STARLIGHT_RETURN to "Lift to the Spire Summit")
    class Plate(val who: String, val l: Float, val t: Float, val r: Float, val b: Float)
    for ((width, height) in listOf(1280f to 720f, 360f to 800f)) {
      val u = Camera.unitFor(width, height)
      for ((town, at) in newTowns) {
        val plates = folk(at).map { n ->
          val label = n.waystone?.let { "Waystone · ${it.displayName}" } ?: names[n.kind] ?: n.keeperName
          val half = (label.length * 6.6f + 12f) / 2f
          val bottom = n.pos.y * u - plateLift(n.kind) * u + 2f
          Plate(label, n.pos.x * u - half, bottom - 19f, n.pos.x * u + half, bottom)
        }
        for (a in plates) for (b in plates) if (a !== b)
          assertFalse("$town ${width.toInt()}: ${a.who} over ${b.who}", a.l < b.r && b.l < a.r && a.t < b.b && b.t < a.b)
      }
    }
  }

  @Test fun townRulesHoldInTheNewTowns() {
    for ((name, at) in newTowns) {
      val g = GameEngine(rich(), World(1), seed = 3)
      g.placeHero(at)
      g.run(0.1f)
      assertFalse("$name: no blow is struck in town", g.useSkill(SkillSlot.ATTACK))
      assertTrue("but a dash is free", g.useSkill(SkillSlot.DASH))
      assertNotNull("no Town Portal is opened in town", g.townPortalBlocker())
      g.placeHero(g.world.townHearths.first { g.world.areaAt(it) == g.world.areaAt(at) } + Vec2(0f, 1.2f))
      g.hp = 1f; g.run(1f)
      assertTrue("$name: the hearth warms as Oakhaven's does", g.hp > g.stats.maxHp * 0.1f)
      g.run(5f)
      assertTrue("$name is quiet", g.tranquil)
    }
  }

  // ---- 2. What has opened ----

  private fun GameEngine.news() = events.filterIsInstance<GameEvent.Banner>().filter { b -> Unlock.entries.any { it.title == b.title } }.map { it.title }

  @Test fun solariusFallAnnouncesRiftsOnceAfterHisOwnBanner() {
    val g = GameEngine(rich().unkillable(), World(1), seed = 3)
    g.placeHero(g.solarius.pos + Vec2(0f, 2f))
    g.damageEnemy(g.solarius, Hit(1e9f, false), lifeOnHit = false)
    var tries = 0
    while (!g.hero.act3.solariusSlain && tries++ < 40) { g.run(0.5f); g.damageEnemy(g.solarius, Hit(1e9f, false), lifeOnHit = false) }
    assertTrue(g.hero.act3.solariusSlain)
    assertTrue(g.events.any { it is GameEvent.Banner && "Solarius falls" in it.title })
    assertEquals("not over his own banner", emptyList<String>(), g.news())
    g.enemies.forEach { if (it !== g.solarius) { it.hp = 0f; it.state = com.example.froddom.engine.AiState.DEAD } }
    g.run(12f)
    assertEquals(listOf(Unlock.RIFTS.title), g.news())
    assertTrue(g.events.any { it is GameEvent.Starlight && "Rift Stone" in it.text })
    assertEquals(setOf(Unlock.RIFTS), g.hero.heralds)
    g.run(20f)
    assertEquals("once", 1, g.news().size)
  }

  @Test fun aurelionsFallAnnouncesVisionsAndTheStarChart() {
    val h = rich(50).riftsOpen().copy(heralds = setOf(Unlock.RIFTS))
    val g = GameEngine(h, World(1), seed = 3)
    g.run(GameEngine.HERALD_DELAY - 2f)
    assertEquals(emptyList<String>(), g.news())
    g.run(5f)
    assertEquals(listOf(Unlock.VISIONS.title), g.news())
    assertTrue("Star Chart" in Unlock.VISIONS.line && "Oakhaven" in Unlock.VISIONS.line && "Rift Stone in Oakhaven" in Unlock.RIFTS.line)
  }

  @Test fun nothingIsAnnouncedBeforeItsTime() {
    // Neither Abbot Hollowbone nor the whole of Act I opens the Rifts: Tier 1 is Lv 38 (Session 75).
    val h = rich(20).copy(story = StoryState(crownReforged = true))
    assertNull(Unlock.due(h))
    assertEquals(Unlock.RIFTS, Unlock.due(h.riftsOpen(aurelion = false)))
    assertNull(Unlock.due(h.riftsOpen(aurelion = false).copy(heralds = setOf(Unlock.RIFTS))))
    assertEquals(Unlock.VISIONS, Unlock.due(h.riftsOpen().copy(heralds = setOf(Unlock.RIFTS))))
  }

  @Test fun whatWasAnnouncedIsSavedAndVeteransAreNotTold() {
    val h = rich(50).riftsOpen()
    assertEquals(setOf(Unlock.RIFTS), SaveCodec.decode(SaveCodec.encode(h.copy(heralds = setOf(Unlock.RIFTS))))!!.heralds)
    fun old(s: HeroState) = SaveCodec.decode(SaveCodec.encode(s).lines().filterNot { it.startsWith("heralds=") }.joinToString("\n"))!!
    assertEquals("an old save that has done neither is told of both", emptySet<Unlock>(), old(h).heralds)
    assertEquals(Unlock.entries.toSet(), old(h.copy(rift = RiftState(completed = 2), chart = ChartState(cleared = 1))).heralds)
    assertEquals(emptySet<Unlock>(), SaveCodec.decode(SaveCodec.encode(h).replace("heralds=", "heralds=NONSENSE"))!!.heralds)
  }

  private class MapStore(val map: MutableMap<String, String>) : SaveStore {
    override suspend fun readAll(): Map<String, String> = map.toMap()
    override suspend fun update(transform: (Map<String, String>) -> Map<String, String?>) =
      transform(map.toMap()).forEach { (k, v) -> if (v == null) map.remove(k) else map[k] = v }
  }

  @Test fun theBannerAndTheToastReachTheScreenAndTheHudKnowsTheTown() {
    Dispatchers.setMain(UnconfinedTestDispatcher())
    try {
      val h = rich(50).riftsOpen(aurelion = false).copy(resumeAt = Waystone.SUNSTONE_APPROACH)
      val vm = GameViewModel(HeroRepository(MapStore(mutableMapOf(SaveSlots.MIGRATED_KEY to "1", SaveSlots.slotKey(0) to SaveCodec.encode(h))))).also { it.playSlot(0) }
      var nanos = 1_000_000_000L
      repeat(60 * 8) { nanos += 16_666_667; vm.onFrame(nanos) }
      assertEquals(Unlock.RIFTS.title, vm.state.value.banner)
      assertEquals(Unlock.RIFTS.line, vm.state.value.bannerSub)
      assertTrue(vm.state.value.toasts.any { it.text == Unlock.RIFTS.toast })
      assertTrue(vm.hud.town)
      assertEquals("The Hearth Outpost", vm.hud.place)
    } finally { Dispatchers.resetMain() }
  }

  // ---- 3. Who points the way ----

  @Test fun theElderAndTheStationsPointToBoth() {
    val afterActI = endgameHero(20).copy(
      foundryQuest = com.example.froddom.domain.RegionQuestState(com.example.froddom.domain.QuestStage.COMPLETE, 99, true),
      highroadQuest = com.example.froddom.domain.RegionQuestState(com.example.froddom.domain.QuestStage.COMPLETE, 99, true), story = StoryState(crownReforged = true),
    )
    assertTrue(ElderStep.dialogue(ElderStep.RIFTS, "Ann").let { "Solarius" in it && "Act III" in it && "Rifts" in it })
    val told = afterActI.copy(act2 = afterActI.act2.copy(riftTalkHeard = true, actChoiceMade = true))
    assertTrue(elderDialogue(told).let { "Solarius" in it && "Rifts" in it })
    assertTrue(elderDialogue(told.riftsOpen(aurelion = false)).let { "at the Rift Stone" in it && "Aurelion" in it && "Star Chart" in it })
    assertTrue(elderDialogue(told.riftsOpen()).let { "Starlight Astrolabe" in it && "Star-Lens" in it && "Vision" in it })

    fun label(h: HeroState, at: (World) -> Vec2) = GameEngine(h, World(1), seed = 3).let { it.placeHero(at(it.world) + Vec2(0f, 1.3f)); it.interaction()!!.label }
    assertEquals(listOf("Rifts (sealed)", "Open Rifts"), listOf(told, told.riftsOpen()).map { h -> label(h) { it.riftStone } })
    assertEquals(listOf("Visions (sealed)", "Open Visions"), listOf(told, told.riftsOpen()).map { h -> label(h) { it.astrolabe } })
    val page = { h: HeroState -> Chronicle.entries(h).map { it.title } }
    assertEquals(listOf("The Rift Stone Wakes", "The Star Chart Turns"), page(told.riftsOpen()) - page(told).toSet())
  }
}
