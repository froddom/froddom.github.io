package com.example.froddom

import com.example.froddom.data.HeroRepository
import com.example.froddom.data.SaveStore
import com.example.froddom.domain.DevPreset
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SaveSlots
import com.example.froddom.domain.Skill
import com.example.froddom.domain.Slot
import com.example.froddom.domain.Waystone
import com.example.froddom.engine.Lair
import com.example.froddom.ui.Glyph
import com.example.froddom.ui.GlyphRun
import com.example.froddom.ui.GameViewModel
import com.example.froddom.ui.Screen
import com.example.froddom.ui.glyphRuns
import java.io.File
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

/** Session 44: TESTING43 of any class starts (and stays) at Level 22; the HUD's symbols are drawn vectors, never font glyphs. */
@OptIn(ExperimentalCoroutinesApi::class)
class Session44Test {
  private class MapStore(val map: MutableMap<String, String> = mutableMapOf()) : SaveStore {
    override suspend fun readAll(): Map<String, String> = map.toMap()
    override suspend fun update(transform: (Map<String, String>) -> Map<String, String?>) =
      transform(map.toMap()).forEach { (k, v) -> if (v == null) map.remove(k) else map[k] = v }
  }

  private fun <T> withMain(block: () -> T): T {
    Dispatchers.setMain(UnconfinedTestDispatcher())
    try { return block() } finally { Dispatchers.resetMain() }
  }

  private fun assertTester(h: HeroState, where: String) {
    assertEquals("$where: level", DevPreset.LEVEL, h.level)
    assertEquals("$where: gold", DevPreset.GOLD, h.gold)
    assertEquals(2500, h.gold)
    assertTrue("$where: Proving Ground", h.provingGround)
    assertEquals("$where: passives", 28, h.pointsSpent)
    assertEquals(0, h.unspentPoints)
    assertEquals(DevPreset.BOOTS, h.equipment[Slot.BOOTS]?.name)
    assertEquals(DevPreset.CLOAK, h.equipment[Slot.CHEST]?.name)
    assertEquals("$where: 7 Rares worn", 7, h.equipment.items.size)
    for (item in h.equipment.items.values) assertTrue("${item.name} wearable", item.requiredLevel <= h.level)
    for (w in Waystone.entries) assertTrue("$where: $w", Waystone.attuned(h, w))
    val g = com.example.froddom.engine.GameEngine(h, seed = 5)
    assertTrue("$where: Vane's Court", g.lairOpen(Lair.INQUISITORS_COURT))
    assertNull("$where: Proving Ground open", g.provingBlocker())
  }

  @Test fun creatingTesting43ThroughTheViewModelSavesAPresetTesterOfAnyClass() = withMain {
    val names = listOf("TESTING43", "testing43", "  Testing43 ", "tEsTiNg43")
    for ((i, cls) in HeroClass.entries.withIndex()) {
      val store = MapStore()
      val vm = GameViewModel(HeroRepository(store))
      assertEquals(Screen.TITLE, vm.state.value.screen)
      vm.openCreation(i % SaveSlots.COUNT)
      vm.createHero(names[i % names.size], cls)
      assertEquals(Screen.GAME, vm.state.value.screen)
      // What the HUD plays with...
      val live = vm.engine!!.hero
      assertEquals(cls, live.profile.heroClass)
      assertTester(live, "$cls live")
      // ...what was written to the save...
      val saved = SaveCodec.decode(store.map[SaveSlots.slotKey(i % SaveSlots.COUNT)]!!)
      assertTester(saved!!, "$cls saved")
      // ...and what the next launch loads and plays.
      val vm2 = GameViewModel(HeroRepository(store))
      vm2.playSlot(i % SaveSlots.COUNT)
      assertTester(vm2.engine!!.hero, "$cls reloaded")
    }
  }

  @Test fun theTesterWieldsItsOwnClassWeapon() {
    for (cls in HeroClass.entries) {
      val h = DevPreset.newHero(HeroProfile.create("TESTING43", cls))
      assertEquals(DevPreset.weaponBase(cls), h.equipment[Slot.MAIN_HAND]?.baseName)
    }
  }

  @Test fun aLevelOneTesterSaveIsRebuiltWhenPlayed() = withMain {
    // A TESTING43 made before the preset (or a non-Cat one from v0.43) was saved at Level 1.
    val store = MapStore()
    val old = HeroState(HeroProfile.create("Testing43", HeroClass.WARLOCK))
    store.map[SaveSlots.slotKey(2)] = SaveCodec.encode(old)
    store.map["slots_migrated"] = "1"
    val vm = GameViewModel(HeroRepository(store))
    vm.playSlot(2)
    assertTester(vm.engine!!.hero, "promoted")
    assertTester(SaveCodec.decode(store.map.getValue(SaveSlots.slotKey(2)))!!, "promoted and saved")
    // Anyone else, and a tester already at 29, is untouched.
    val other = HeroState(HeroProfile.create("Marmalade", HeroClass.PALADIN))
    assertTrue(DevPreset.promote(other) === other)
    val levelled = DevPreset.newHero(HeroProfile.create("TESTING43", HeroClass.PALADIN)).copy(level = 29, gold = 9)
    assertTrue(DevPreset.promote(levelled) === levelled)
  }

  @Test fun theTesterPassivesAreLegal() {
    var h = HeroState(HeroProfile.create("Marmalade", HeroClass.PALADIN), level = DevPreset.LEVEL)
    for (id in DevPreset.PASSIVES) h = h.allocate(id) ?: error("couldn't take $id")
    assertEquals(DevPreset.LEVEL - 1, h.pointsSpent)
  }

  // ---- glyphs ----

  @Test fun everyHudSymbolIsADrawnGlyph() {
    for (s in Skill.entries) assertNotNull("${s.displayName} ${s.icon}", Glyph.of(s.icon))
    for (c in listOf("⚱", "🌀", "✋", "●", "◆", "🔍", "🎒", "⏸", "⚠", "⚙", "★", "✔", "✓", "🎲", "⚙\uFE0F")) assertNotNull(c, Glyph.of(c))
    assertNull(Glyph.of("A"))
  }

  @Test fun glyphTextCutsSymbolsOutOfALine() {
    assertEquals(listOf(GlyphRun.Icon(Glyph.COIN), GlyphRun.Plain(" 2500")), glyphRuns("● 2500"))
    assertEquals(listOf(GlyphRun.Icon(Glyph.HAND), GlyphRun.Plain(" Travel")), glyphRuns("✋ Travel"))
    assertEquals(
      listOf(GlyphRun.Plain("Empower "), GlyphRun.Icon(Glyph.SHARD), GlyphRun.Plain("10")), glyphRuns("Empower ◆10"),
    )
    assertEquals(listOf(GlyphRun.Icon(Glyph.DICE), GlyphRun.Plain(" Random")), glyphRuns("🎲 Random"))
    assertEquals(listOf(GlyphRun.Icon(Glyph.GEAR), GlyphRun.Plain(" Trap")), glyphRuns("⚙\uFE0F Trap"))
    assertEquals(listOf(GlyphRun.Plain("Plain text")), glyphRuns("Plain text"))
  }

  @Test fun theHudDrawsItsSymbols() {
    val ui = File(projectRoot(), "shared/src/commonMain/kotlin/com/example/froddom/ui")
    val controls = File(ui, "Controls.kt").readText()
    assertTrue(controls.contains("GlyphIcon(glyph, Color.White"))
    assertTrue(controls.contains("GlyphText(\n        \"✋ \$label\""))
    assertTrue(controls.contains("GlyphText(\n      \"✋ Pick up \""))
    val screen = File(ui, "GameScreen.kt").readText()
    assertTrue(screen.contains("GlyphIcon(glyph, Palette.Parchment"))
    val items = File(ui, "ItemViews.kt").readText()
    assertTrue(items.contains("GlyphText(\"● \$gold\""))
    assertTrue(items.contains("GlyphText(\"◆ \$shards\""))
    // No HUD-symbol literal is handed to a plain Text anywhere in the UI.
    val plainText = Regex("""(?<![A-Za-z.])Text\(\s*(?:if \([^)]*\) )?"([^"]*)"""")
    for (f in ui.listFiles()!!.filter { it.extension == "kt" && it.name != "Glyphs.kt" }) {
      for (m in plainText.findAll(f.readText())) {
        val lit = m.groupValues[1]
        assertTrue("${f.name}: Text(\"$lit\")", Glyph.handled.none { lit.contains(it) })
      }
    }
  }

  @Test fun versionIs044OrLater() {
    val v = Regex("froddom.version=0\\.(\\d+)").find(File(projectRoot(), "gradle.properties").readText())!!.groupValues[1].toInt()
    assertTrue(v >= 44)
    assertTrue("archived in Session 55", File(projectRoot(), "CHANGELOG.md").readText().contains("## Session 44"))
  }

  private fun projectRoot(): File {
    var dir: File? = File("").absoluteFile
    while (dir != null && !File(dir, "shared").isDirectory) dir = dir.parentFile
    return dir ?: error("no project root")
  }
}
