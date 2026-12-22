package com.example.froddom

import androidx.compose.ui.geometry.Size
import com.example.froddom.domain.Act2State
import com.example.froddom.domain.Affix
import com.example.froddom.domain.AffixType
import com.example.froddom.domain.Blacksmith
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.CrownRune
import com.example.froddom.domain.CrownRunes
import com.example.froddom.domain.DevPreset
import com.example.froddom.domain.ForgeAction
import com.example.froddom.domain.ForgeResult
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.Keystone
import com.example.froddom.domain.LootFilter
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.MinRarity
import com.example.froddom.domain.OrbCrafting
import com.example.froddom.domain.OrbPouch
import com.example.froddom.domain.PassiveTree
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RegionQuestState
import com.example.froddom.domain.RiftBiome
import com.example.froddom.domain.RiftPlan
import com.example.froddom.domain.RiftState
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.Slot
import com.example.froddom.domain.Stats
import com.example.froddom.domain.StoryState
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hit
import com.example.froddom.engine.Vec2
import com.example.froddom.ui.SpriteId
import com.example.froddom.ui.SpriteManifest
import com.example.froddom.ui.WebCamera
import com.example.froddom.ui.WebLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.random.Random

/** Session 54: the Crown-Runes (sprites, drops, Garrick's bench), the Passive Web's Jewel Sockets, and Act II's later quest rewards. */
class Session54Test {
  private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "CLAUDE.md").exists() && File(it, "gradle.properties").exists() }
  private fun rune(kind: CrownRune = CrownRune.CRIMSON_VALOR, level: Int = 28, rarity: Rarity = Rarity.RARE, id: Long = 900, seed: Int = 1) =
    CrownRunes.roll(kind, level, rarity, id, Random(seed))
  private fun HeroState.take(vararg ids: String) = ids.fold(this) { h, id -> h.allocate(id) ?: error("couldn't take $id") }

  /** A Lv 30 hero on the road to Deadeye Hawk: pc1 at 2/3, pk1, and v8 and pk1 within the Precision Socket. */
  private fun hawk() = hero(level = 30).take("v1", "v2", "v4", "v8", "pc1", "pc1", "pk1")

  // ============================================================== 1. Sprites

  @Test fun theFourJewelsAreSlicedAt128AsLossyWebP() {
    val names = mapOf(
      CrownRune.CRIMSON_VALOR to "sprite_rune_crimson_valor", CrownRune.EMERALD_GALE to "sprite_rune_emerald_gale",
      CrownRune.SAPPHIRE_LANTERN to "sprite_rune_sapphire_lantern", CrownRune.AMETHYST_VOID to "sprite_rune_amethyst_void",
    )
    assertEquals(CrownRune.entries.toSet(), names.keys)
    for ((rune, name) in names) {
      assertEquals(name, SpriteId.rune(rune).base)
      val f = SpriteManifest.frames.getValue(name)
      assertEquals(name, 128, maxOf(f.width, f.height))
      val bytes = String(File(root, "shared/src/commonMain/composeResources/drawable/$name.webp").readBytes(), Charsets.ISO_8859_1)
      assertTrue(name, bytes.startsWith("RIFF") && "VP8 " in bytes && "VP8L" !in bytes && bytes.length < 20_000)
    }
    assertTrue(File(root, "raw_sprites/crown_runes.png").exists())
    assertTrue("\"crown_runes\": (2, 2, 128" in File(root, "tools/slice_sprites.py").readText())
  }

  // ============================================================== 2. Rolls

  @Test fun runesRollFromTheirOwnPoolAndGrowWithItemLevel() {
    for (kind in CrownRune.entries) {
      for (rarity in listOf(Rarity.MAGIC, Rarity.RARE)) for (seed in 1..60) {
        val r = rune(kind, rarity = rarity, seed = seed)
        assertEquals(kind, r.rune)
        assertEquals(Slot.CROWN_RUNE, r.slot)
        assertTrue(r.affixes.size in if (rarity == Rarity.RARE) 3..3 else 1..2)
        assertEquals("distinct", r.affixes.size, r.affixes.map { it.type }.toSet().size)
        for (a in r.affixes) assertTrue("$kind $a", a.type in kind.pool && a.value in LootGenerator.itemAffixRange(r, a.type))
        assertTrue(r.amplify in CrownRunes.amplifyRange(28))
      }
      val (low, high) = kind.implicit(15).lines() to kind.implicit(30).lines()
      assertTrue("$kind", low.zip(high).all { (a, b) -> b.value > a.value })
    }
    assertTrue(CrownRunes.amplifyRange(30).last > CrownRunes.amplifyRange(22).last && CrownRunes.amplifyRange(30).last <= CrownRunes.MAX_AMPLIFY)
    fun mean(prime: Boolean) = (1..2000).map { CrownRunes.roll(CrownRune.EMERALD_GALE, 28, Rarity.MAGIC, 1, Random(it), prime).amplify }.average()
    assertTrue("bosses and high tiers amplify more", mean(true) > mean(false) + 1)
  }

  // ============================================================== 3. Drops

  private val deep = Act2State(
    descentOpen = true, introSeen = true, lantern = QuestStage.COMPLETE, ambushes = 3, galleries = QuestStage.COMPLETE, geodes = 3, kragSlain = true,
    mycelium = QuestStage.COMPLETE, valveMask = 7, vaults = QuestStage.COMPLETE, sealMask = 7, throne = QuestStage.COMPLETE, tendrils = 3, vesperaSlain = true,
  )

  private fun bossRunes(type: EnemyType, kills: Int): List<Item> {
    val g = GameEngine(hero(level = 30).copy(act2 = deep), seed = 5)
    val e = g.enemies.first { it.type == type }
    return (1..kills).flatMap {
      e.reset()
      g.damageEnemy(e, Hit(1e9f, false), lifeOnHit = false)
      assertFalse("$type fell", e.alive)
      g.drops.mapNotNull { d -> d.item }.filter { i -> i.rune != null }.also { g.drops.clear(); g.events.clear() }
    }
  }

  @Test fun kragAndVesperaDropRunesAsRareChaseLoot() {
    for ((type, chance, top) in listOf(Triple(EnemyType.KRAG, 0.25f, 25), Triple(EnemyType.VESPERA, 0.30f, 30))) {
      val got = bossRunes(type, 600)
      assertEquals("$type", chance, got.size / 600f, 0.06f)
      assertEquals("every colour", CrownRune.entries.toSet(), got.map { it.rune }.toSet())
      assertTrue("$type", got.all { it.itemLevel in top - 5..top } && got.any { it.itemLevel == top })
      assertEquals("no two share an id", got.size, got.map { it.id }.toSet().size)
    }
  }

  @Test fun otherCreaturesNeverDropRunes() {
    for (t in listOf(EnemyType.ROOT_WARDEN, EnemyType.BROODGUARD, EnemyType.INQUISITOR_VANE)) assertTrue("$t", bossRunes(t, 60).isEmpty())
  }

  @Test fun riftGuardiansDropThemByTier() {
    fun plan(t: Int, emp: Boolean = false) = RiftPlan(t, RiftBiome.entries.first(), emptyList(), 1L, emp)
    for (t in 1..4) assertEquals(0.12f, CrownRunes.guardianChance(plan(t)), 0f)
    for (t in 5..8) { assertEquals(0.25f, CrownRunes.guardianChance(plan(t)), 0f); assertEquals(0.30f, CrownRunes.guardianChance(plan(t, true)), 0f) }
    val done = RegionQuestState(QuestStage.COMPLETE, 16, true)
    val h = endgameHero(30).copy(foundryQuest = done, highroadQuest = done, story = StoryState(crownReforged = true), rift = RiftState(highestTier = 8), act2 = deep)
    fun haul(tier: Int, runs: Long) = (1L..runs).flatMap { seed ->
      val g = GameEngine(h, seed = seed)
      g.placeHero(g.world.riftStone + Vec2(0f, 1.2f))
      g.selectRiftTier(tier)
      assertTrue(g.openRift())
      g.addRiftProgress(g.riftRun!!.goal)
      g.idle(1)
      g.damageEnemy(g.riftGuardian!!, Hit(1e9f, false), lifeOnHit = false)
      g.drops.mapNotNull { it.item }.filter { it.rune != null }
    }
    val early = haul(4, 50)
    val late = haul(8, 50)
    assertTrue("${early.size} and ${late.size} of 50", early.size in 1..14 && late.size in 5..24)
    assertTrue(early.all { it.itemLevel in 17..22 } && late.all { it.itemLevel in 25..30 })
  }

  // ============================================================== 4. Garrick's bench

  @Test fun garrickForgesAMagicRuneForShardsAndGold() {
    val h = hero(level = 24).copy(gold = 200, forgeShards = 30)
    val g = plainEngine(h)
    val r = g.forgeRune() as ForgeResult.Success
    assertNotNull(r.item.rune)
    assertEquals(Rarity.MAGIC to 24, r.item.rarity to r.item.itemLevel)
    assertEquals(listOf(r.item), g.hero.bag)
    assertEquals(50 to 5, g.hero.gold to g.hero.forgeShards)
    assertTrue("too poor for a second", g.forgeRune() is ForgeResult.Failure)
    assertEquals("nothing taken", 50 to 5, g.hero.gold to g.hero.forgeShards)
    assertNotNull(CrownRunes.forgeBlocker(h.copy(gold = 149)))
    assertNotNull(CrownRunes.forgeBlocker(h.copy(bag = List(HeroState.BAG_CAPACITY) { rune(id = it + 1L) })))
  }

  @Test fun theColourIsAnEvenRollAndNoOrbChangesIt() {
    val rich = hero(level = 28).copy(gold = 1000, forgeShards = 1000)
    val random = Random(12)
    val forged = (1..4000).map { (CrownRunes.forge(rich, 1, random) as ForgeResult.Success).item.rune!! }.groupingBy { it }.eachCount()
    val dropped = (1..4000).map { CrownRunes.rollDrop(28, true, 1, random).rune!! }.groupingBy { it }.eachCount()
    for (c in CrownRune.entries) {
      assertEquals("forged $c", 0.25f, forged.getValue(c) / 4000f, 0.03f)
      assertEquals("dropped $c", 0.25f, dropped.getValue(c) / 4000f, 0.03f)
      var r = rune(c, rarity = Rarity.MAGIC)
      val loot = LootGenerator(Random(3))
      repeat(60) {
        val orb = CraftOrb.entries.filter { OrbCrafting.restriction(it, r) == null }.random(random)
        r = OrbCrafting.apply(orb, r, loot)
        assertEquals("$orb", c to c.displayName, r.rune to r.name)
      }
    }
  }

  @Test fun everyOrbWorksOnARuneAsItDoesOnGear() {
    val magic = rune(rarity = Rarity.MAGIC, seed = 3).copy(affixes = rune(seed = 3).affixes.take(1), forgingPotential = 500)
    val g = plainEngine(hero(level = 28).copy(bag = listOf(magic), orbs = OrbPouch(CraftOrb.entries.associateWith { 9 })))
    fun use(orb: CraftOrb): Item {
      val before = g.hero.bag.single()
      val held = g.hero.orbs[orb]
      val r = g.craftOrb(before, orb)
      assertTrue("$orb: $r", r is ForgeResult.Success)
      val now = g.hero.bag.single()
      assertEquals("one orb", held - 1, g.hero.orbs[orb])
      assertEquals("$orb keeps the jewel", listOf<Any?>(before.rune, before.name, before.implicit, before.amplify, before.id), listOf<Any?>(now.rune, now.name, now.implicit, now.amplify, now.id))
      assertTrue("$orb", now.affixes.all { it.type in CrownRune.CRIMSON_VALOR.pool && it.value in LootGenerator.itemAffixRange(now.copy(rarity = Rarity.RARE), it.type).let { r2 -> 1..r2.last } })
      assertEquals(now.affixes.size, now.affixes.map { it.type }.toSet().size)
      return now
    }
    fun refused(orb: CraftOrb) {
      val before = g.hero
      assertTrue("$orb", g.craftOrb(before.bag.single(), orb) is ForgeResult.Failure)
      assertEquals(before, g.hero)
    }
    listOf(CraftOrb.TRANSMUTATION, CraftOrb.CHAOS, CraftOrb.EXALT).forEach { refused(it) }
    val regal = use(CraftOrb.REGAL)
    assertEquals(Rarity.RARE, regal.rarity)
    assertEquals("keeps one, adds one", magic.affixes, regal.affixes.dropLast(1))
    listOf(CraftOrb.REGAL, CraftOrb.ALTERATION).forEach { refused(it) }
    val full = use(CraftOrb.EXALT)
    assertEquals(regal.affixes, full.affixes.dropLast(1))
    refused(CraftOrb.EXALT) // three is a rune's limit
    assertEquals(full.affixes.map { it.type }, use(CraftOrb.MOONSTONE).affixes.map { it.type })
    assertEquals(2, use(CraftOrb.UNMAKING).affixes.size)
    repeat(5) { assertEquals(3, use(CraftOrb.CHAOS).affixes.size) }
    val h = plainEngine(g.hero.copy(bag = listOf(magic)))
    val seen = (1..8).map { h.craftOrb(h.hero.bag.single(), CraftOrb.ALTERATION); h.hero.bag.single() }
    assertTrue(seen.all { it.rarity == Rarity.MAGIC && it.affixes.size in 1..2 } && seen.map { it.affixes }.toSet().size > 1)
    assertNotNull("a spent rune is locked", OrbCrafting.restriction(CraftOrb.MOONSTONE, magic.copy(forgingPotential = 0)))
  }

  @Test fun runesSalvageAndRefuseTheTemper() {
    val r = rune()
    val g = plainEngine(hero(level = 28).copy(bag = listOf(r), forgeShards = 1))
    assertNotNull(Blacksmith.restriction(ForgeAction.TEMPER, r))
    val shards = g.salvage(r)
    assertTrue(shards > 0)
    assertEquals(1 + shards, g.hero.forgeShards)
    assertTrue(g.hero.bag.isEmpty())
    assertTrue("a rune salvages for less than a forging costs", Blacksmith.salvageValue(rune(level = 30)) < CrownRunes.FORGE_SHARDS)
  }

  @Test fun aRuneIsNeverWornSoldAsGearOrFiltered() {
    val r = rune(rarity = Rarity.MAGIC)
    val h = hero(level = 30).copy(bag = listOf(r))
    assertNotNull(h.equipBlocker(r))
    assertNull(h.equip(r))
    assertFalse(Slot.CROWN_RUNE in Slot.GEAR)
    assertEquals(7, Slot.GEAR.size)
    assertTrue(plainEngine().shopStock.all { it.rune == null })
    assertTrue(LootFilter(minRarity = MinRarity.RARE, minItemLevel = 30, slots = emptySet()).shows(r, HeroClass.PALADIN))
  }

  // ============================================================== 5. The Jewel Sockets

  @Test fun threeSocketsStandBetweenTheRivalsAndReachSixNodesEach() {
    assertEquals(listOf("jl", "jm", "jp"), PassiveTree.sockets.map { it.id })
    for (s in PassiveTree.sockets) {
      val (a, b) = s.beside
      assertEquals("between rivals", b, a.rival)
      assertEquals(s.id, 6, s.within.size)
      assertTrue(s.within.map { it.id }.containsAll(listOf(a.nodeId, b.nodeId)))
      for (n in PassiveTree.nodes) assertEquals(n.id, hypot(n.x - s.node.x, n.y - s.node.y) <= PassiveTree.SOCKET_RADIUS, n in s.within)
      assertNull("no point goes into one", PassiveTree.node(s.id))
      assertNull(hero(level = 30).allocate(s.id))
    }
    // Two mirror each other over the middle; the third lies on it, level with the centre.
    val (l, m, p) = PassiveTree.sockets.map { it.node }
    assertEquals(l.x, m.x, 1e-5f); assertEquals(1f, l.y + m.y, 1e-5f); assertEquals(0.5f, p.y, 1e-5f)
  }

  @Test fun eitherKeystoneOpensASocket() {
    for (s in PassiveTree.sockets) {
      assertFalse(s.open(emptySet()))
      assertFalse(s.open(PassiveTree.nodes.map { it.id }.toSet() - s.beside.map { it.nodeId }.toSet()))
      for (k in s.beside) assertTrue(s.open(setOf(k.nodeId)))
    }
    val h = hero(level = 30).copy(bag = listOf(rune()))
    assertTrue("Deadeye Hawk" in h.socketBlocker("jp", h.bag[0])!!)
    assertNull(h.socketRune("jp", h.bag[0]))
  }

  @Test fun aRuneGoesInSwapsAndComesOut() {
    val a = rune(CrownRune.CRIMSON_VALOR, id = 901)
    val b = rune(CrownRune.EMERALD_GALE, id = 902)
    val gear = LootGenerator(Random(2), 950).roll(20, Rarity.RARE)
    val g = plainEngine(hawk().copy(bag = listOf(a, b, gear)))
    val bare = g.stats
    assertFalse("only runes fit", g.socketRune("jp", gear))
    assertFalse("a closed socket", g.socketRune("jl", a))
    assertFalse("no such socket", g.socketRune("zz", a))
    assertTrue(g.socketRune("jp", a))
    assertEquals(mapOf("jp" to a), g.hero.runes)
    assertEquals(listOf(b, gear), g.hero.bag)
    assertTrue(g.stats != bare)
    assertTrue(g.socketRune("jp", b))
    assertEquals(b, g.hero.runes["jp"])
    assertEquals("the old one is back in the bag", listOf(gear, a), g.hero.bag)
    assertTrue(g.unsocketRune("jp"))
    assertFalse("already empty", g.unsocketRune("jp"))
    assertEquals(bare, g.stats)
    assertEquals(setOf(a, b, gear), g.hero.bag.toSet())
    // A full bag holds the rune in its socket, but a swap still works.
    val full = hawk().copy(runes = mapOf("jp" to a), bag = List(HeroState.BAG_CAPACITY - 1) { gear.copy(id = 1000L + it) } + b)
    assertNull(full.unsocketRune("jp"))
    assertEquals(HeroState.BAG_CAPACITY, full.socketRune("jp", b)!!.bag.size)
    assertNotNull("too high a rune", hawk().copy(level = 20, bag = listOf(a)).socketBlocker("jp", a))
  }

  @Test fun theRuneAmplifiesOnlyTheGainsOfAllocatedNodesInReach() {
    val jp = PassiveTree.socket("jp")!!
    val base = Item(900, "Crimson Valor Crown-Rune", Slot.CROWN_RUNE, Rarity.MAGIC, 28, Stats(maxHp = 40), listOf(Affix(AffixType.ARMOUR, 9)), "Crimson Valor Crown-Rune", amplify = 20)
    val h = hawk()
    // v8 gives +9% damage; Deadeye Hawk +8% crit and -6% move speed. The Capstone, v1, v2 and v4 are out of reach.
    assertEquals(setOf("v8", "pk1"), CrownRunes.reached(jp, h.passives).map { it.id }.toSet())
    val extra = CrownRunes.amplified(jp, base, h.passives, h.passiveRanks)
    assertEquals(Stats(damagePct = 2, critChance = 2), extra) // 1.8 and 1.6, rounded; the drawback stays as it was
    assertEquals(h.stats + Stats(maxHp = 40, armour = 9) + extra, h.copy(runes = mapOf("jp" to base)).stats)
    // The sum is rounded, not each node: s6 (+3 crit, +1 damage) joins with v6 (+3 damage).
    val more = h.passives + setOf("v3", "v6", "s6", "s8")
    val sum = CrownRunes.amplified(jp, base, more, h.passiveRanks)
    assertEquals(((8 + 3) * 0.2f).roundToInt(), sum.critChance)
    assertEquals(((3 + 1) * 0.2f).roundToInt(), sum.flatDamage)
    assertEquals((7 * 0.2f).roundToInt(), sum.attackSpeedPct)
    assertEquals("scales with the roll", Stats(damagePct = 4, critChance = 3), CrownRunes.amplified(jp, base.copy(amplify = 40), h.passives, h.passiveRanks))
  }

  @Test fun everySocketWorksAtOnce() {
    val keys = setOf(Keystone.LANTERN_CONDUIT, Keystone.IRONCLAD_BASTION, Keystone.DEADEYE_HAWK).map { it.nodeId }.toSet()
    val h = hero(level = 30).copy(passives = keys)
    val runes = PassiveTree.sockets.mapIndexed { i, s -> s.id to rune(CrownRune.entries[i], id = 900L + i) }.toMap()
    val want = PassiveTree.sockets.fold(h.stats) { acc, s -> acc + runes.getValue(s.id).stats + CrownRunes.amplified(s, runes.getValue(s.id), keys, emptyMap()) }
    assertEquals(want, h.copy(runes = runes).stats)
  }

  @Test fun aRespecPutsTheRuneToSleepAndLosesNothing() {
    val r = rune()
    val h = hawk().copy(runes = mapOf("jp" to r), gold = 5000)
    val fresh = h.respec()!!
    assertEquals(mapOf("jp" to r), fresh.runes)
    assertEquals("it gives nothing", fresh.copy(runes = emptyMap()).stats, fresh.stats)
    assertEquals("and can be taken out", listOf(r), fresh.unsocketRune("jp")!!.bag)
    assertEquals("or woken again", h.stats, fresh.take("v1", "v2", "v4", "v8", "pc1", "pc1", "pk1").stats)
  }

  // ============================================================== 6. Saves

  @Test fun socketedAndBaggedRunesSurviveASave() {
    val h = hawk().copy(
      runes = mapOf("jp" to rune(CrownRune.AMETHYST_VOID, id = 7)), bag = listOf(rune(CrownRune.SAPPHIRE_LANTERN, rarity = Rarity.MAGIC, id = 8)), nextItemId = 9,
    )
    val back = SaveCodec.decode(SaveCodec.encode(h))!!
    assertEquals(h, back)
    assertEquals(h.stats, back.stats)
    val g = plainEngine(hawk().copy(bag = listOf(rune())))
    assertTrue(g.socketRune("jp", g.hero.bag[0]))
    assertEquals(g.hero.runes, SaveCodec.decode(SaveCodec.encode(g.hero))!!.runes)
  }

  @Test fun olderSavesHaveNoRunesAndTamperedOnesLoseNothing() {
    val plain = SaveCodec.encode(hawk())
    assertFalse("socket:" in plain)
    assertTrue(SaveCodec.decode(plain)!!.runes.isEmpty())
    val text = SaveCodec.encode(hawk().copy(runes = mapOf("jp" to rune())))
    val line = text.lines().first { "item=socket:jp" in it }
    val odd = SaveCodec.decode(text + line.replace("socket:jp", "socket:nope") + "\n" + line.replace("socket:jp", "worn") + "\n" + line + "\n")!!
    assertEquals(setOf("jp"), odd.runes.keys)
    assertEquals(3, odd.bag.size)
    assertTrue(odd.equipment.items.isEmpty())
    assertEquals(CrownRunes.MAX_AMPLIFY, SaveCodec.decode(text.replace(line, line.substringBeforeLast(';') + ";9999"))!!.runes["jp"]!!.amplify)
  }

  // ============================================================== 7. Quest rewards, the tester, the web's layout, the APK

  @Test fun theMyceliumPaysItemLevel27AndTheVaults29() {
    assertEquals(27 to 29, Act2State.MYCELIUM_ITEM_LEVEL to Act2State.VAULTS_ITEM_LEVEL)
    val ready = deep.copy(mycelium = QuestStage.READY_TO_TURN_IN, vaults = QuestStage.READY_TO_TURN_IN, throne = QuestStage.NOT_STARTED, vesperaSlain = false)
    val g = plainEngine(hero(level = 28).copy(act2 = ready))
    val seven = g.turnInMycelium()!!
    val eight = g.turnInVaults()!!
    assertEquals(27 to 29, seven.itemLevel to eight.itemLevel)
    assertTrue(seven.rarity >= Rarity.RARE && eight.rarity >= Rarity.RARE)
    assertEquals(listOf(seven, eight), g.hero.bag)
  }

  @Test fun theTesterCarriesOneOfEach() {
    val t = DevPreset.newHero(HeroProfile.create("TESTING43", HeroClass.PALADIN))
    assertEquals(CrownRune.entries.toList(), t.bag.map { it.rune })
    assertEquals(listOf("jm", "jp"), PassiveTree.sockets.filter { it.open(t.passives) }.map { it.id })
    assertTrue(t.bag.all { t.socketBlocker("jp", it) == null })
    assertEquals(t, DevPreset.promote(t))
    val old = DevPreset.promote(t.copy(bag = emptyList()))
    assertEquals(4, old.bag.map { it.id }.toSet().size)
    assertEquals(old, DevPreset.promote(old))
    val set = t.socketRune("jp", t.bag[0])!!.copy(bag = emptyList())
    assertEquals("a socketed rune counts", set, DevPreset.promote(set))
  }

  @Test fun socketsFitEveryScreenAndTakeTheirTaps() {
    for (s in listOf(Size(960f, 600f), Size(560f, 280f), Size(370f, 250f), Size(360f, 480f))) {
      val web = WebLayout(s, 1f, WebCamera())
      for (j in PassiveTree.sockets.map { it.node }) {
        val p = web.at(j)
        val r = web.radius(j)
        assertTrue("${j.id} on $s", p.x - r >= 0f && p.y - r >= 0f && p.x + r <= s.width && p.y + r <= s.height)
        assertEquals(j.id, web.hit(p)?.id)
        for (n in PassiveTree.nodes) assertTrue("${j.id} and ${n.id} on $s", (web.at(n) - p).getDistance() > r + web.radius(n))
      }
    }
  }

  @Test fun theReleaseApkIsNamedForItsVersion() {
    val v = Regex("froddom.version=0\\.(\\d+)").find(File(root, "gradle.properties").readText())!!.groupValues[1].toInt()
    assertTrue(v >= 54)
    assertTrue("froddom-v\$v-release.apk" in File(root, "app/build.gradle.kts").readText())
    assertTrue(File(root, "CLAUDE.md").readText().let { "## Session 54" in it && it.length < 35_000 })
  }
}
