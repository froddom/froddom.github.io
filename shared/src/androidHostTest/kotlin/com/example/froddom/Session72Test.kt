package com.example.froddom

import com.example.froddom.data.HeroRepository
import com.example.froddom.data.SaveStore
import com.example.froddom.domain.AffixType
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.RespecPrompt
import com.example.froddom.domain.RiftCrest
import com.example.froddom.domain.RiftModifier
import com.example.froddom.domain.RiftState
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SaveSlots
import com.example.froddom.domain.StarterKit
import com.example.froddom.domain.StatKind
import com.example.froddom.domain.Stats
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.GameEngine
import com.example.froddom.sim.BuildPreset
import com.example.froddom.sim.GearAttributes
import com.example.froddom.sim.StatRole
import com.example.froddom.ui.GameViewModel
import java.lang.reflect.Modifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 72: the Respec button that lost its second tap, and a gear score that knows every item attribute. */
@OptIn(ExperimentalCoroutinesApi::class)
class Session72Test {
  private class MapStore(val map: MutableMap<String, String> = mutableMapOf()) : SaveStore {
    override suspend fun readAll(): Map<String, String> = map.toMap()
    override suspend fun update(transform: (Map<String, String>) -> Map<String, String?>) =
      transform(map.toMap()).forEach { (k, v) -> if (v == null) map.remove(k) else map[k] = v }
  }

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

  /** Session 73 took the rolled modifiers and the Atlas out again: what v0.72 saved of them is dropped, and nothing else with it. */
  @Test fun savesFromVersion72LoadWithoutTheirRolls() {
    val mods = listOf(RiftModifier.NO_REGEN, RiftModifier.PACK_SIZE)
    assertEquals(RiftCrest(7, mods), RiftCrest.decode("7:NO_REGEN.PACK_SIZE:SWARMING.TWIN_GUARDIANS"))
    assertEquals(RiftCrest(15), RiftCrest.decode("15::SWARMING"))
    assertEquals(RiftState.decode("15,3,4,1-4,2"), RiftState.decode("15,3,4,1-4,2,4:SWARMING"))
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
