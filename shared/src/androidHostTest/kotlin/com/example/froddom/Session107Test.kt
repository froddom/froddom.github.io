package com.example.froddom

import com.example.froddom.data.FlatJson
import com.example.froddom.data.HeroRepository
import com.example.froddom.data.SaveFile
import com.example.froddom.data.SaveStore
import com.example.froddom.domain.Act4State
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.Equipment
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.PassiveTree
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RiftCrests
import com.example.froddom.domain.RiftState
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SaveSlots
import com.example.froddom.domain.SharedStash
import com.example.froddom.domain.SideQuest
import com.example.froddom.domain.QuestBoard
import com.example.froddom.domain.Slot
import com.example.froddom.domain.StashTab
import com.example.froddom.domain.StarterKit
import com.example.froddom.domain.TownHint
import com.example.froddom.domain.TownScene
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Vec2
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

/** Session 107: the five first-time town hints, each seen once an account. */
@OptIn(ExperimentalCoroutinesApi::class)
class Session107Test {
  private class MapStore(val map: MutableMap<String, String> = mutableMapOf()) : SaveStore {
    override suspend fun readAll(): Map<String, String> = map.toMap()
    override suspend fun update(transform: (Map<String, String>) -> Map<String, String?>) =
      transform(map.toMap()).forEach { (k, v) -> if (v == null) map.remove(k) else map[k] = v }
  }

  private val store = MapStore()
  private val account get() = TownHint.decode(store.map[TownHint.KEY])
  private val all = TownHint.entries.map { it.name }.toSet()
  private fun hero(name: String = "Sprig") = StarterKit.newHero(HeroProfile.create(name, HeroClass.PALADIN)).copy(gold = 0, campaignGuideSeen = true, endgameGuideSeen = true)
  private fun put(slot: Int, h: HeroState) { store.map[SaveSlots.MIGRATED_KEY] = "1"; store.map[SaveSlots.slotKey(slot)] = SaveCodec.encode(h) }

  private fun game(body: (GameViewModel) -> Unit) {
    Dispatchers.setMain(UnconfinedTestDispatcher())
    try { body(GameViewModel(HeroRepository(store))) } finally { Dispatchers.resetMain() }
  }
  private var clock = 1_000_000_000L
  private fun GameViewModel.run(seconds: Float = 2f) = repeat((seconds * 20).toInt()) { clock += 50_000_000L; onFrame(clock) }

  private fun piece(slot: Slot, id: Long, rarity: Rarity = Rarity.MAGIC, level: Int = 1): Item =
    LootGenerator(Random(id)).roll(itemLevel = level, minRarity = rarity, slot = slot).copy(id = id).let { if (rarity == Rarity.NORMAL) it.copy(rarity = Rarity.NORMAL, affixes = emptyList()) else it }
  private fun dressed(h: HeroState, vararg but: Slot) = h.copy(level = 50, passives = setOf(PassiveTree.nodesFor(h.heroClass).first().id), equipment = Equipment((Slot.GEAR - but.toSet()).associateWith { piece(it, 900L + it.ordinal) }))
  private fun crest(id: Long = 77L) = RiftCrests.of(5, emptyList(), id)
  private fun next(h: HeroState, stock: List<Item> = emptyList(), seen: Set<String> = emptySet(), town: Boolean = true, shared: SharedStash = SharedStash()) = TownHint.next(TownScene(h, town, stock, shared), seen)

  // ---------------------------------------------------------------- the five conditions

  @Test fun unspentPassives() {
    assertNull(next(hero())); assertNull("one point", next(hero().copy(level = 2)))
    assertEquals(TownHint.UNSPENT_PASSIVES, next(hero().copy(level = 3)))
    val spent = hero().copy(level = 9, passives = setOf(PassiveTree.nodesFor(HeroClass.PALADIN).first().id))
    assertTrue(spent.unspentPoints >= 2); assertNull("the web has been found", next(spent))
  }

  @Test fun lootInTheBagAndAnEmptySlot() {
    val boots = piece(Slot.BOOTS, 5)
    assertEquals(TownHint.UNEQUIPPED_BAG_GEAR, next(hero().copy(bag = listOf(boots))))
    assertEquals(TownHint.UNEQUIPPED_BAG_GEAR, next(dressed(hero(), Slot.BOOTS).copy(bag = listOf(boots))))
    assertNull("every slot is filled", next(dressed(hero()).copy(bag = listOf(boots))))
    val high = piece(Slot.BOOTS, 6, level = 30); assertTrue(high.requiredLevel > 1)
    assertNull("too high a level", next(hero().copy(bag = listOf(high))))
    assertNull("a map isn't worn", next(hero().copy(bag = listOf(crest()))))
  }

  @Test fun aWareForAnEmptySlot() {
    val boots = piece(Slot.BOOTS, 5); val price = boots.buyPrice
    assertEquals(TownHint.AFFORDABLE_MERCHANT_SLOT, next(hero().copy(gold = price), listOf(boots)))
    assertNull("a coin short", next(hero().copy(gold = price - 1), listOf(boots)))
    assertNull("sold out", next(hero().copy(gold = price)))
    assertNull("that slot is filled", next(dressed(hero(), Slot.RING).copy(gold = 99999), listOf(boots)))
    assertEquals(TownHint.AFFORDABLE_MERCHANT_SLOT, next(dressed(hero(), Slot.BOOTS).copy(gold = 99999), listOf(boots)))
    assertNull("no room for it", next(dressed(hero(), Slot.BOOTS).copy(gold = 99999, bag = List(HeroState.BAG_CAPACITY) { crest(100L + it) }), listOf(boots)))
    val scene = TownScene(hero().copy(gold = price), true, listOf(boots))
    assertTrue(TownHint.AFFORDABLE_MERCHANT_SLOT.text(scene, "Trader Wick").let { boots.name in it && "Trader Wick" in it && "$price gold" in it })
  }

  @Test fun aTwoHandersOffHandIsNotEmpty() {
    val maul = piece(Slot.MAIN_HAND, 7).copy(baseName = "Geode Great-Maul"); assertTrue(maul.twoHanded)
    val h = dressed(hero(), Slot.OFF_HAND).let { it.copy(equipment = Equipment(it.equipment.items + (Slot.MAIN_HAND to maul)), gold = 99999) }
    assertEquals(emptyList<Slot>(), TownHint.emptySlots(h))
    assertNull(next(h.copy(bag = listOf(piece(Slot.BOOTS, 5))), listOf(piece(Slot.OFF_HAND, 8))))
  }

  @Test fun whiteGearAndAnAcorn() {
    val white = dressed(hero()).let { it.copy(equipment = Equipment(it.equipment.items + (Slot.CHEST to piece(Slot.CHEST, 9, Rarity.NORMAL)))) }
    val acorn = { h: HeroState -> h.copy(orbs = h.orbs.add(CraftOrb.TRANSMUTATION, 1)) }
    assertNull("neither an acorn nor the bench", next(white))
    assertEquals(TownHint.WHITE_GEAR_TRANSMUTE, next(acorn(white)))
    assertNull("nothing white", next(acorn(dressed(hero()))))
    val taken = QuestBoard.accept(white, SideQuest.FIRST_STRIKE)!!
    assertEquals("Garrick's bench is open", TownHint.WHITE_GEAR_TRANSMUTE, next(taken.copy(orbs = white.orbs)))
    assertTrue("Garrick's Orb Bench" in TownHint.WHITE_GEAR_TRANSMUTE.text(TownScene(acorn(white), true), "Garrick"))
  }

  @Test fun theFirstRift() {
    val h = dressed(hero()).copy(act4 = Act4State(aurelionSlain = true))
    assertNull("no Crest", next(h))
    assertEquals(TownHint.FIRST_RIFT_READY, next(h.copy(bag = listOf(crest()))))
    assertEquals("in a tab of the stash", TownHint.FIRST_RIFT_READY, next(h.copy(stash = mapOf(StashTab.PERSONAL_2 to listOf(crest())))))
    assertEquals("in the Shared tab", TownHint.FIRST_RIFT_READY, next(h, shared = SharedStash(listOf(crest()))))
    assertNull("Aurelion stands", next(dressed(hero()).copy(bag = listOf(crest()))))
    assertNull("a Rift closed", next(h.copy(bag = listOf(crest()), rift = RiftState(completed = 1))))
    assertNull("a Rift opened", next(h.copy(bag = listOf(crest()), rift = RiftState(entered = true))))
    assertEquals("a tier only looked at", TownHint.FIRST_RIFT_READY, next(h.copy(bag = listOf(crest()), rift = RiftState(lastTier = 3))))
  }

  @Test fun openingARiftIsRemembered() {
    val g = GameEngine(dressed(hero()).copy(act4 = Act4State(aurelionSlain = true)), seed = 5)
    g.placeHero(g.world.riftStones.first() + Vec2(0f, 1f)); assertTrue(g.openRift())
    val back = SaveCodec.decode(SaveCodec.encode(g.hero))!!
    assertTrue(back.rift.entered && back.rift.everOpened); assertEquals(g.hero.rift, back.rift)
    assertEquals("an older save's line reads as before", RiftState(3, 2, 1, setOf(1, 2)), RiftState.decode("3,2,1,1-2,"))
  }

  // ---------------------------------------------------------------- town only, one at a time, in order

  /** One hero whom all five fit. */
  private fun everything(): Pair<HeroState, List<Item>> {
    val h = hero().copy(level = 50, gold = 99999, act4 = Act4State(aurelionSlain = true), bag = listOf(piece(Slot.BOOTS, 5), crest()),
      equipment = Equipment(mapOf(Slot.CHEST to piece(Slot.CHEST, 9, Rarity.NORMAL))))
    return h.copy(orbs = h.orbs.add(CraftOrb.TRANSMUTATION, 1)) to listOf(piece(Slot.RING, 6))
  }

  @Test fun inOrderAndOneAtATime() {
    val (h, stock) = everything(); val seen = mutableSetOf<String>(); val order = mutableListOf<TownHint>()
    TownHint.entries.forEach { assertTrue("$it", it.due(TownScene(h, true, stock))) }
    while (true) { val n = next(h, stock, seen) ?: break; order += n; seen += n.name }
    assertEquals(
      listOf(TownHint.UNSPENT_PASSIVES, TownHint.UNEQUIPPED_BAG_GEAR, TownHint.AFFORDABLE_MERCHANT_SLOT, TownHint.WHITE_GEAR_TRANSMUTE, TownHint.FIRST_RIFT_READY), order,
    )
  }

  @Test fun neverOutsideATown() {
    val (h, stock) = everything()
    for (n in TownHint.entries) assertNull("$n", next(h, stock, all - n.name, town = false))
    put(0, h)
    game { vm ->
      vm.playSlot(0); vm.run(); assertEquals(TownHint.UNSPENT_PASSIVES, vm.hint)
      val g = vm.engine!!; val home = g.pos
      g.placeHero(g.world.causewayCourse.waypoints.first()); assertFalse(g.inTown); vm.run()
      assertNull("out of town", vm.hint); assertEquals("and not seen for it", emptySet<String>(), account)
      g.placeHero(home); vm.run(); assertEquals("back again", TownHint.UNSPENT_PASSIVES, vm.hint)
      assertTrue(g.openRift().not()); g.placeHero(g.world.riftStones.first() + Vec2(0f, 1f)); assertTrue(g.openRift()); vm.run(0.2f)
      assertNull("in a Rift", vm.hint)
    }
  }

  // ---------------------------------------------------------------- the account

  @Test fun seenByOneHeroSeenForAll() {
    val (h, _) = everything(); put(0, h); put(1, h.copy(profile = HeroProfile.create("Moss", HeroClass.PALADIN)))
    game { vm ->
      vm.playSlot(0); vm.run(); vm.dismissHint(); assertNull(vm.hint)
      assertEquals("saved at once", setOf("UNSPENT_PASSIVES"), account)
      vm.run(0.2f); assertNull("a breath between two", vm.hint); vm.run()
      assertEquals(TownHint.UNEQUIPPED_BAG_GEAR, vm.hint)
      vm.playSlot(1); assertNull(vm.hint); vm.run(); assertEquals("another hero", TownHint.UNEQUIPPED_BAG_GEAR, vm.hint)
      vm.openDrawer(DrawerTab.GEAR); vm.run(0.2f); assertTrue("opening the Bag is an answer", "UNEQUIPPED_BAG_GEAR" in account)
    }
    store.map.remove(SaveSlots.slotKey(0))
    game { vm -> vm.playSlot(1); vm.run(); assertEquals("the next sitting", TownHint.AFFORDABLE_MERCHANT_SLOT, vm.hint) }
  }

  @Test fun theQuickActionsLeadThere() {
    val (h, _) = everything(); put(0, h)
    val places = listOf(Modal.DRAWER, Modal.DRAWER, Modal.MERCHANT, Modal.BLACKSMITH)
    game { vm ->
      vm.playSlot(0)
      for ((n, place) in TownHint.entries.zip(places)) {
        vm.run(); assertEquals(n, vm.hint); assertTrue(vm.hintText(n).isNotEmpty())
        vm.followHint(); assertEquals(place, vm.state.value.modal); assertTrue(n.name in account)
        if (place == Modal.DRAWER) assertEquals(if (n == TownHint.UNSPENT_PASSIVES) DrawerTab.PASSIVES else DrawerTab.GEAR, vm.state.value.drawerTab)
        assertEquals(place == Modal.BLACKSMITH, vm.forgeAtBench)
        vm.run(); assertNull("nothing over a menu", vm.hint); vm.closeModal()
      }
      vm.run(); assertEquals(TownHint.FIRST_RIFT_READY, vm.hint); vm.dismissHint(); vm.run(); assertNull(vm.hint)
      assertEquals(all, account)
      vm.resetTownHints(); assertFalse("nothing is left of it", TownHint.KEY in store.map); vm.run(); assertEquals(TownHint.UNSPENT_PASSIVES, vm.hint)
    }
  }

  @Test fun aBackupCarriesThem() {
    put(0, hero()); store.map[TownHint.KEY] = "UNSPENT_PASSIVES,A_LATER_ONE"
    val text = SaveFile.export(store.map, "2026"); val file = SaveFile.read(text) as SaveFile.Read.Good
    val other = mapOf(TownHint.KEY to "FIRST_RIFT_READY")
    assertEquals(setOf("UNSPENT_PASSIVES", "A_LATER_ONE", "FIRST_RIFT_READY"), TownHint.decode(file.changes(other)[TownHint.KEY]))
    store.map.clear(); runBlocking { store.update { file.changes(it) } }
    assertEquals(setOf("UNSPENT_PASSIVES", "A_LATER_ONE"), runBlocking { HeroRepository(store).load() }.seenTownHints)
    val older = SaveFile.read(SaveFile.export(store.map - TownHint.KEY, "2026")) as SaveFile.Read.Good
    assertFalse("an older backup leaves the account's alone", TownHint.KEY in older.changes(store.map))
    assertTrue("hints alone are no backup", SaveFile.read(FlatJson.encode(mapOf(TownHint.KEY to "X"))) is SaveFile.Read.Bad)
  }
}
