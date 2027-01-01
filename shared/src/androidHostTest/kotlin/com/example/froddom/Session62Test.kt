package com.example.froddom

import com.example.froddom.data.FlatJson
import com.example.froddom.data.SaveFile
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Keystone
import com.example.froddom.domain.PassiveTree
import com.example.froddom.domain.Progression
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SaveSlots
import com.example.froddom.domain.SealKey
import com.example.froddom.domain.SharedStash
import com.example.froddom.domain.Slot
import com.example.froddom.domain.StarterKit
import com.example.froddom.domain.Waystone
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Lair
import com.example.froddom.sim.BalanceSim
import com.example.froddom.sim.BuildPreset
import com.example.froddom.sim.CampaignBot
import com.example.froddom.sim.SimBoss
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 62: the portable save file (Android, web and `tools/save_tool.py`) and the balance bot. */
class Session62Test {
  private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "tools/save_tool.py").exists() }

  private fun python(vararg args: String, code: Int = 0): String {
    val p = ProcessBuilder(listOf("python3", "-B") + args).directory(root).redirectErrorStream(true).start()
    p.outputStream.close()
    val said = p.inputStream.bufferedReader().readText()
    assertTrue("python3 hangs", p.waitFor(60, TimeUnit.SECONDS))
    assertEquals(said, code, p.exitValue())
    return said
  }

  private fun tool(vararg args: String) = python("tools/save_tool.py", *args)

  /** A geared, half-built hero with awkward characters in it. */
  private fun veteran(): HeroState {
    val g = GameEngine(hero(HeroClass.TEDDY_GUARDIAN, level = 22).copy(profile = HeroProfile.create("O'Bear-Ünder", HeroClass.TEDDY_GUARDIAN), saveId = "00000000000a", gold = 77), seed = 3L)
    listOf("g1", "g2", "g4", "g8", "mc2", "mc2", "mk1").forEach { assertTrue(it, g.allocate(it)) }
    g.acceptQuest()
    val loot = com.example.froddom.domain.LootGenerator(Random(5))
    var h = g.hero
    repeat(6) { h = h.addToBag(loot.roll(itemLevel = 12, magicFind = 200))!! }
    h.bag.toList().forEach { i -> h = h.equip(i) ?: h }
    return h
  }

  private fun store(h: HeroState) = mapOf(
    SaveSlots.slotKey(0) to SaveCodec.encode(h), SaveSlots.slotKey(2) to SaveCodec.encode(hero(level = 3)), SaveSlots.STASH_KEY to SaveCodec.encodeStash(SharedStash()), "settings" to "not a save",
  )

  // ---------------------------------------------------------------- the file

  @Test
  fun exportAndImportGiveBackTheSameSaves() {
    val saves = store(veteran())
    val file = SaveFile.read(SaveFile.export(saves, "2026-12-23T10:00:00.000Z")) as SaveFile.Read.Good
    assertEquals(saves - "settings", file.entries)
    assertEquals(listOf("O'Bear-Ünder", "Tester"), file.names)
    val changes = file.changes()
    assertEquals("every slot is replaced, the empty ones too", SaveFile.SAVE_KEYS.toSet() + SaveSlots.MIGRATED_KEY, changes.keys)
    assertNull(changes[SaveSlots.slotKey(1)])
    assertEquals("froddom-saves-2026-12-23.json", SaveFile.name("2026-12-23T10:00:00.000Z"))
    // A browser's own store entry is taken as well.
    assertEquals(file.entries, (SaveFile.read(FlatJson.encode(saves)) as SaveFile.Read.Good).entries)
  }

  @Test
  fun damagedOrForeignFilesChangeNothing() {
    for (bad in listOf("", "{", "[]", "{}", "null", "hello", """{"format":"froddom-saves"}""", """{"a":"b"}""", """{"hero_slot_1":5}""", """{"hero_slot_1":"v1"} x""", "[".repeat(5000))) {
      assertTrue(bad.take(40), SaveFile.read(bad) is SaveFile.Read.Bad)
    }
    val broken = SaveFile.export(store(veteran()) + (SaveSlots.slotKey(4) to "v1\nlevel=x"), "2026")
    assertTrue((SaveFile.read(broken) as SaveFile.Read.Bad).reason.contains("Slot 5"))
  }

  @Test
  fun jsonStringsSurviveEveryCharacter() {
    val odd = (0..0x7F).map { it.toChar() }.joinToString("") + "é\u2028\u2029😀\\n\\u0041"
    assertEquals(mapOf(odd to odd), FlatJson.parse(FlatJson.encode(mapOf(odd to odd)))!!.strings)
    assertEquals("A/é\b", FlatJson.parse("""{ "k" : "\u0041\/\u00e9\b" , "n":-1.5e3, "l":[1,{"x":null}], "t":true}""")!!.strings["k"])
  }

  @Test
  fun aHeroKeepsItsSaveId() {
    val h = hero().copy(saveId = SaveSlots.newId(Random(1)))
    assertEquals(12, h.saveId.length)
    assertEquals(h, SaveCodec.decode(SaveCodec.encode(h)))
    assertFalse("older saves stay as they were", SaveCodec.encode(hero()).contains("uid="))
    assertNotEquals(SaveSlots.newId(), SaveSlots.newId())
  }

  // ---------------------------------------------------------------- tools/save_tool.py

  @Test
  fun exportCloneEditImport() {
    val was = veteran()
    val file = File.createTempFile("froddom", ".json")
    try {
      file.writeText(SaveFile.export(store(was), "2026-12-23T10:00:00.000Z"))
      assertTrue(tool("inspect", file.path).contains("O'Bear-Ünder, Level 22 Teddy Bear Guardian"))
      tool("clone", file.path, "--slot", "1", "--new-name", "Second Bear")
      tool("edit", file.path, "--slot", "2", "--level", "33", "--act", "3", "--gold", "4321", "--shards", "55", "--orbs", "7")
      val back = SaveFile.read(file.readText()) as SaveFile.Read.Good
      assertEquals(listOf("O'Bear-Ünder", "Second Bear", "Tester"), back.names)
      assertEquals("the original is untouched", was, SaveCodec.decode(back.entries.getValue(SaveSlots.slotKey(0))))
      val h = SaveCodec.decode(back.entries.getValue(SaveSlots.slotKey(1)))!!
      assertEquals(listOf(33, 4321, 55), listOf(h.level, h.gold, h.forgeShards))
      assertTrue(CraftOrb.entries.all { h.orbs[it] == 7 })
      assertEquals(was.passives to was.passiveRanks, h.passives to h.passiveRanks)
      assertEquals(was.equipment to was.bag, h.equipment to h.bag)
      assertEquals(32 - was.pointsSpent, h.unspentPoints)
      assertNotEquals(was.saveId, h.saveId)
      assertEquals(Waystone.SUNSTONE_APPROACH, h.resumeAt)
      assertEquals(SealKey.entries.toSet(), h.sealKeys)
      assertTrue(h.act2.vesperaSlain && h.act2.throne == QuestStage.COMPLETE && h.act3.ascended && h.act3.ascent == QuestStage.NOT_STARTED)
      // The game really wakes it there, and Quest X is on offer.
      val g = GameEngine(h, seed = 1L)
      assertEquals(com.example.froddom.engine.Zone.SUNSTONE_APPROACH, g.zone)
      assertTrue(g.acceptAscent())
    } finally {
      file.delete()
      File(file.path + ".bak").delete()
    }
  }

  @Test
  fun everyActTheToolMovesToCanBePlayedOn() {
    for (act in 1..3) {
      val file = File.createTempFile("froddom", ".json")
      try {
        file.writeText(SaveFile.export(mapOf(SaveSlots.slotKey(0) to SaveCodec.encode(hero(level = 30, keys = false))), "2026"))
        tool("edit", file.path, "--slot", "1", "--act", "$act")
        val h = SaveCodec.decode((SaveFile.read(file.readText()) as SaveFile.Read.Good).entries.getValue(SaveSlots.slotKey(0)))!!
        val g = GameEngine(h, seed = 1L)
        assertEquals(act - 1, g.zone.actTab.ordinal)
        assertTrue(if (act == 1) !h.act2.descentOpen else if (act == 2) g.acceptLantern() else g.acceptAscent())
      } finally {
        file.delete()
        File(file.path + ".bak").delete()
      }
    }
  }

  /** The tool keeps its own copy of these; this is what stops the two drifting apart. */
  @Test
  fun theToolKnowsTheGamesConstants() {
    val s = FlatJson.parse(tool("schema"))!!
    assertEquals(SaveFile.SAVE_KEYS.joinToString(","), s.strings["saveKeys"])
    assertEquals(SaveFile.ACCOUNT_KEYS.joinToString(","), s.strings["accountKeys"])
    assertEquals(HeroClass.entries.associate { it.name to it.displayName }, s.objects["classes"])
    assertEquals(CraftOrb.entries.joinToString(",") { it.name }, s.strings["orbs"])
    assertEquals(Keystone.entries.associate { it.nodeId to it.displayName }, s.objects["keystones"])
    assertEquals(PassiveTree.sockets.associate { it.id to it.node.name }, s.objects["sockets"])
    assertEquals(SealKey.entries.map { it.name }.toSet(), s.strings["sealKeys"]!!.split(",").toSet())
    assertEquals(Slot.GEAR.map { it.name }.sorted().joinToString(","), s.strings["gear"])
    assertEquals(Waystone.entries.map { it.name }.toSet(), s.objects["waystones"]!!.values.flatMap { it.split(",") }.toSet())
    val text = tool("schema")
    assertTrue(text.contains("\"stashTabs\": ${com.example.froddom.domain.StashTab.PERSONAL.size},") && text.contains("\"stashSlots\": ${com.example.froddom.domain.StashTab.SLOTS},"))
    assertTrue(text.contains("\"maxLevel\": ${Progression.MAX_LEVEL},") && text.contains("\"maxName\": ${HeroProfile.MAX_NAME_LENGTH},"))
  }

  @Test
  fun theToolsOwnTestsPass() {
    val said = python("-m", "unittest", "discover", "-s", "tools")
    assertTrue(said, said.trimEnd().endsWith("OK"))
  }

  // ---------------------------------------------------------------- the balance bot

  @Test
  fun everyPresetCanTakeItsWholePathOnePointALevel() {
    assertEquals(BuildPreset.ALL.size, BuildPreset.ALL.map { it.id }.toSet().size)
    for (p in BuildPreset.ALL) {
      var h = StarterKit.newHero(HeroProfile.create("Path", p.heroClass))
      assertEquals("${p.id} spends every point", Progression.MAX_LEVEL - 1, p.path.size)
      p.path.forEachIndexed { i, id -> h = checkNotNull(h.copy(level = i + 2).allocate(id)) { "${p.id}: point ${i + 1}, $id" } }
      assertEquals(p.id, p.keystones, h.keystones)
    }
    assertEquals("every Keystone has a build", Keystone.entries.toSet(), BuildPreset.ALL.flatMap { it.keystones }.toSet())
    assertEquals(HeroClass.entries.toSet(), BuildPreset.ALL.map { it.heroClass }.toSet())
  }

  @Test
  fun theFiveBearsAreThere() {
    val bears = listOf("bear_ironclad_bastion", "bear_bloodthirsty_berserker", "bear_righteous_bulwark", "bear_bulwark_vanguard_hybrid", "bear_threefold_crown")
    assertEquals(bears, BuildPreset.matching("bear").map { it.id })
    for (b in bears) assertEquals(listOf(b), BuildPreset.matching(b).map { it.id })
    assertTrue(BuildPreset.matching("no such build").isEmpty())
  }

  /** The bot in the ring with real bosses: the fight moves, ends in time, and leaves the engine sane. */
  @Test(timeout = 60_000)
  fun theBotFightsRealBossesToAnEnd() {
    for (p in BuildPreset.ALL) {
      for (who in listOf<(GameEngine) -> Enemy>({ it.bossOf(Lair.INQUISITORS_COURT) }, { it.krag }, { it.corvus })) {
        val bot = CampaignBot(p, seed = 4, start = StarterKit.newHero(HeroProfile.create("Duel", p.heroClass)).copy(level = 25, sealKeys = SealKey.entries.toSet()))
        bot.g.geodes().forEach { it.state = com.example.froddom.engine.AiState.DEAD; it.respawnTimer = 1e9f }
        val boss = who(bot.g)
        val (won, seconds) = bot.duel(boss, limit = 40f)
        assertTrue("${p.id} and ${boss.displayName} never met", seconds > 0.5f && (boss.hp < boss.maxHp || bot.g.heroDead))
        assertTrue("the clock ran on: $seconds", seconds <= 40.1f)
        assertEquals(won, !boss.alive)
        assertTrue(bot.g.hp.isFinite() && boss.hp.isFinite() && bot.g.pos.x.isFinite())
      }
    }
  }

  @Test(timeout = 90_000)
  fun aWholeCampaignRunsAndRepeatsExactly() {
    val p = BuildPreset.matching("bear_bulwark_vanguard_hybrid")
    val one = BalanceSim.play(p, 1, farm = false).single()
    assertNull(one.second)
    val r = assertNotNull(one.first).let { one.first!! }
    assertEquals(SimBoss.entries, r.bosses.map { it.boss })
    assertTrue(r.bosses.all { it.attempts in 1..CampaignBot.MAX_ATTEMPTS && it.fights.size <= it.attempts })
    assertTrue("levels only rise", r.bosses.zipWithNext().all { (a, b) -> a.arrivalLevel <= b.arrivalLevel })
    assertTrue(r.bosses.sumOf { it.shards } > 0 && r.bosses.sumOf { it.orbs } > 0)
    val again = BalanceSim.play(p, 1, farm = false)
    assertEquals("the same seed plays the same campaign", BalanceSim.report(p, listOf(one), 1), BalanceSim.report(p, again, 1))
    for (b in SimBoss.entries) assertTrue(BalanceSim.report(p, again, 1).contains(b.title.uppercase()))
  }
}
