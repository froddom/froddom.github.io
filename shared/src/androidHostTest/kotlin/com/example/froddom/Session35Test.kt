package com.example.froddom

import com.example.froddom.domain.Equipment
import com.example.froddom.domain.ItemSet
import com.example.froddom.domain.LootFilter
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.MinRarity
import com.example.froddom.domain.OrbCrafting
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.QuestLedger
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.QuestState
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.ResetArea
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.Slot
import com.example.froddom.domain.Stats
import com.example.froddom.engine.Bestiary
import com.example.froddom.engine.BestiaryKind
import com.example.froddom.engine.Blessing
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.GameEvent
import com.example.froddom.engine.Hit
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.SpritePose
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.Wanderers
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import com.example.froddom.ui.CreatureArt
import com.example.froddom.ui.SpriteManifest
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 35: the Woodland Wanderers, the bases only they drop, and the Journal's Bestiary. */
class Session35Test {
  private val drawables = listOf("src/commonMain/composeResources/drawable", "shared/src/commonMain/composeResources/drawable")
    .map(::File).first { it.isDirectory }
  private val types = EnemyType.entries.filter { it.isWanderer }
  private val world = World()

  private fun engine(chance: Float, seed: Long = 7L, level: Int = 25, w: World = world) =
    GameEngine(veteranHero(level), w, seed = seed, championOdds = ChampionOdds.NONE, wandererChance = chance)

  private fun GameEngine.slay(e: Enemy) = damageEnemy(e, Hit(1e7f, false), lifeOnHit = false)

  // ================================================================== who, where and how often

  @Test fun eachQuestRegionHasItsOwnWandererWithItsOwnSprite() {
    assertEquals(
      mapOf(
        Zone.BRIAR_HOLLOW to "sprite_wanderer_mole", Zone.SUNKEN_CRYPTS to "sprite_wanderer_moth",
        Zone.COPPERMILL_FOUNDRY to "sprite_wanderer_scarab", Zone.KINGS_HIGHROAD to "sprite_wanderer_stag",
      ),
      Wanderers.BY_ZONE.mapValues { CreatureArt.of(it.value).sprite.base },
    )
    assertEquals(types.toSet(), Wanderers.BY_ZONE.values.toSet())
    for ((zone, t) in Wanderers.BY_ZONE) {
      assertEquals(zone, t.zone)
      val name = CreatureArt.of(t).sprite.frameName(SpritePose.ACTION)
      val m = SpriteManifest.frames.getValue(name)
      assertEquals(name, 160, maxOf(m.width, m.height))
      assertTrue(name, File(drawables, "$name.webp").length() in 1..20_000)
    }
  }

  @Test fun aWandererVisitsAboutOneFreshRegionInTwenty() {
    assertEquals(0.05f, Wanderers.CHANCE, 0f)
    val visits = HashMap<Zone, Int>()
    val rounds = 6000
    var rolled = 0
    // Every engine start lays all four regions out; each campfire rest does so again.
    for (seed in 1L..12L) {
      val g = GameEngine(veteranHero(25), world, seed = seed)
      repeat(rounds / 12) {
        if (it > 0) g.rest()
        rolled++
        g.wanderers().forEach { e -> visits[e.type.zone] = (visits[e.type.zone] ?: 0) + 1 }
      }
    }
    assertEquals(rounds, rolled)
    // 6000 rolls per region at 5%: 300 ± 17 (one sigma).
    for (z in Wanderers.BY_ZONE.keys) assertEquals("$z", 0.05f, visits.getValue(z) / rounds.toFloat(), 0.012f)
  }

  @Test fun itRestsInASideGladeOffTheMainRoadOnOpenGround() {
    for (mapSeed in 1..6) {
      val w = World(mapSeed, mapSeed * 31L)
      for (seed in 1L..4L) {
        val g = engine(1f, seed, w = w)
        assertEquals(types.toSet(), g.wanderers().map { it.type }.toSet())
        for (e in g.wanderers()) {
          val tag = "$mapSeed/$seed ${e.type}"
          assertEquals(tag, e.type.zone, w.zoneAt(e.home))
          val map = w.regionMap(e.type.zone)!!
          val i = map.sites.indices.minByOrNull { map.sites[it].center.dist(e.home) }!!
          assertTrue("$tag: a side glade", Wanderers.glades(w, e.type.zone).any { it.center.dist(e.home) <= Wanderers.GLADE_REACH + 0.01f })
          assertTrue("$tag: off the main road", Wanderers.glades(w, e.type.zone).none { map.sites.indexOf(it) in map.spine } && i >= 0)
          assertTrue("$tag: not in a wall", w.resolve(e.home, e.type.radius).dist(e.home) < 0.1f)
          assertTrue("$tag: off the slag", w.slagPools.none { it.pos.dist(e.home) < it.radius + e.type.radius })
        }
      }
    }
  }

  @Test fun onlyAFreshRegionRollsAgain() {
    val g = engine(1f)
    val mole = g.wanderers().single { it.type == EnemyType.GILDED_NIFFLER_MOLE }
    g.slay(mole)
    assertFalse(mole.alive)
    g.idle(600)
    assertFalse("never comes back by itself", mole.alive)
    // Reset Region rolls that region's Wanderer and no other.
    val moth = g.wanderers().single { it.type == EnemyType.LUNAR_SILKMOTH }
    val mothHome = moth.home
    g.placeHero(g.world.npcs.first { it.kind == NpcKind.WAYSTONE }.pos + Vec2(0f, 1.2f))
    assertTrue(g.resetArea(ResetArea.BRIAR))
    assertTrue(mole.alive)
    assertEquals(mothHome, moth.home)
    // A rest rolls them all; with no luck nobody is left.
    val none = engine(0f)
    assertTrue(none.wanderers().isEmpty())
    none.rest()
    assertTrue(none.wanderers().isEmpty())
  }

  @Test fun theHeroIsToldOfAWandererOnce() {
    val g = engine(1f)
    val mole = g.wanderers().single { it.type == EnemyType.GILDED_NIFFLER_MOLE }
    assertTrue("a bar and a plate from the first", mole.showsHealthBar && !mole.isChampion && !mole.isElite)
    g.park(except = setOf(mole.id))
    g.placeHero(mole.home + Vec2(0.9f, 0f))
    g.idle(5)
    g.idle(60)
    assertEquals(1, g.events.count { it is GameEvent.Starlight })
  }

  @Test fun otherCreaturesAndTheirRollsAreUntouched() {
    // The same seed with and without Wanderers: every other creature is who and where it was (so arrival levels cannot move).
    fun census(chance: Float) = GameEngine(veteranHero(25), World(), seed = 11L, wandererChance = chance).let { g ->
      g.rest()
      g.enemies.filter { !it.pooled }.map { listOf(it.type, it.home, it.rank, it.mods, it.title) }
    }
    assertEquals(census(0f), census(1f))
    assertTrue("pooled, so RegionLevelPacingTest never counts them", engine(1f).wanderers().all { it.pooled })
  }

  // ================================================================== the Rare Bases

  @Test fun theFourBasesCarryExactlyTheirUtilityImplicits() {
    val want = mapOf(
      EnemyType.GILDED_NIFFLER_MOLE to Triple("Gilded Dowsing Satchel", Slot.OFF_HAND, Stats(magicFindPct = 22, pickupRadiusPct = 30)),
      EnemyType.LUNAR_SILKMOTH to Triple("Moon-Silk Cowl", Slot.HEAD, Stats(moveSpeedPct = 15, shrineDurationPct = 25)),
      EnemyType.CLOCKWORK_RELIC_SCARAB to Triple("Filigree Chrono-Bracers", Slot.RING, Stats(cooldownReductionPct = 14, magicFindPct = 15)),
      EnemyType.MOSS_STAG_BEETLE to Triple("Amber-Root Carapace", Slot.CHEST, Stats(armourPct = 18, lifeRegen = 5)),
    )
    assertEquals(types.toSet(), want.keys)
    for ((t, w) in want) {
      val b = Wanderers.baseOf(t)
      assertEquals(w.first, b.name)
      assertEquals(w.second, b.slot)
      for (lvl in listOf(1, 12, 25)) assertEquals(w.third, b.implicit(lvl))
    }
    assertEquals("+18% Armour", Stats(armourPct = 18).lines().single().text)
    assertEquals("+5 Life Regen/sec", Stats(lifeRegen = 5).lines().single().text)
  }

  @Test fun nothingElseCanEverDropOne() {
    assertTrue(LootGenerator.BASES.none { LootGenerator.isWandererBase(it.name) || it.wanderer.isNotEmpty() })
    val loot = LootGenerator(Random(3))
    for (lvl in 1..40) repeat(150) {
      assertFalse(loot.roll(lvl, magicFind = 60).isRareBase)
      assertFalse(loot.rollBase(lvl).isRareBase)
      assertFalse(loot.rollSetItem(lvl).isRareBase)
    }
    for (set in ItemSet.entries) assertTrue(set.pieces.none { LootGenerator.isWandererBase(it.baseName) })
    // Every creature, Warden and boss felled over several seeds; and the Quartermaster's shelves.
    var dropped = 0
    for (seed in 1L..8L) {
      val g = GameEngine(veteranHero(25), World(), seed = seed, wandererChance = 0f)
      for (e in g.enemies.filter { !it.pooled }) g.slay(e)
      dropped += g.drops.count { it.item != null }
      assertTrue(g.drops.none { it.item?.isRareBase == true })
      repeat(10) { g.rest(); assertTrue(g.shopStock.none { it.isRareBase }) }
    }
    assertTrue("a fair sample: $dropped", dropped > 300)
  }

  @Test fun itsOwnWandererDropsItAboutTwoTimesInFive() {
    assertEquals(0.4f, Wanderers.BASE_CHANCE, 0f)
    val g = engine(1f)
    val won = HashMap<EnemyType, Int>()
    val rounds = 400
    val rarities = HashMap<Rarity, Int>()
    repeat(rounds) {
      g.rest()
      for (e in g.wanderers()) {
        g.drops.clear()
        g.slay(e)
        assertTrue("never empty-handed", g.drops.any { it.item != null } && g.drops.any { it.gold > 0 } && g.drops.any { it.orb != null })
        for (item in g.drops.mapNotNull { it.item }.filter { it.isRareBase }) {
          assertEquals(Wanderers.baseOf(e.type).name, item.baseName)
          assertTrue("$item", item.baseName in item.name && item.affixes.isNotEmpty() && item.requiredLevel <= e.type.level + 2)
          rarities[item.rarity] = (rarities[item.rarity] ?: 0) + 1
          won[e.type] = (won[e.type] ?: 0) + 1
        }
      }
    }
    for (t in types) assertEquals("$t", 0.4f, won.getValue(t) / rounds.toFloat(), 0.09f)
    assertEquals(setOf(Rarity.MAGIC, Rarity.RARE), rarities.keys)
  }

  @Test fun theImplicitsReallyWork() {
    fun wearing(t: EnemyType): GameEngine {
      val item = LootGenerator(Random(1), 900).rollWandererBase(Wanderers.baseOf(t).name, 12).copy(affixes = emptyList())
      return plainEngine(veteranHero(25).copy(equipment = Equipment(mapOf(item.slot to item))))
    }
    val bare = plainEngine(veteranHero(25))
    val satchel = wearing(EnemyType.GILDED_NIFFLER_MOLE)
    assertEquals(bare.magicFind() + 22, satchel.magicFind())
    assertEquals(bare.magnetRadius() * 1.3f, satchel.magnetRadius(), 1e-3f)
    assertEquals(bare.currencyPickupRadius() * 1.3f, satchel.currencyPickupRadius(), 1e-3f)

    val cowl = wearing(EnemyType.LUNAR_SILKMOTH)
    assertEquals(bare.stats.moveSpeedPct + 15, cowl.stats.moveSpeedPct)
    cowl.pray(cowl.world.npcs.first { it.kind == NpcKind.SHRINE })
    assertEquals(Blessing.SECONDS * 1.25f, cowl.blessingTimer, 1e-3f)

    val bracers = wearing(EnemyType.CLOCKWORK_RELIC_SCARAB)
    assertEquals(14, bracers.stats.cooldownReductionPct)
    assertEquals(bare.magicFind() + 15, bracers.magicFind())

    val carapace = wearing(EnemyType.MOSS_STAG_BEETLE)
    assertEquals(Math.round(bare.stats.armour * 1.18f), carapace.stats.armour)
    // Two seconds in the wilds just after a blow: the bare hero mends nothing, the carapace 5 a second.
    fun mended(g: GameEngine): Float {
      g.park()
      g.placeHero(Vec2(26f, 20f))
      g.hurtHero(60f, null)
      val hp = g.hp
      g.idle(120)
      return g.hp - hp
    }
    assertEquals(0f, mended(bare), 1e-2f)
    assertEquals(10f, mended(carapace), 0.2f)
  }

  @Test fun aTrophyIsSavedCraftedAndNeverFilteredAway() {
    val loot = LootGenerator(Random(5), 50)
    for (b in LootGenerator.WANDERER_BASES) {
      val item = loot.rollWandererBase(b.name, 16)
      val hero = veteranHero(25).copy(bag = listOf(item))
      assertEquals(item, SaveCodec.decode(SaveCodec.encode(hero))!!.bag.single())
      assertTrue(LootFilter(minRarity = MinRarity.RARE, minItemLevel = 30, slots = emptySet()).shows(item, hero.heroClass))
      val magic = item.copy(rarity = Rarity.MAGIC, affixes = item.affixes.take(1))
      val regal = OrbCrafting.apply(CraftOrb.REGAL, magic, loot)
      assertTrue("still a trophy: ${regal.name}", regal.isRareBase && b.name in regal.name && regal.implicit == item.implicit)
    }
    // A pre-Session 35 item line has 19 stats; the five new ones read as 0.
    val text = SaveCodec.encode(veteranHero(25).copy(bag = listOf(loot.roll(12))))
    val old = text.replace(Regex("((?:-?\\d+,){18}-?\\d+)(?:,0){5}"), "$1")
    assertTrue(old != text)
    assertEquals(SaveCodec.decode(text), SaveCodec.decode(old))
  }

  // ================================================================== the Bestiary

  @Test fun everyCreatureHasOnePageWithArtLoreAndADrop() {
    val missing = EnemyType.entries - Bestiary.entries.map { it.type }.toSet()
    assertEquals("only summons, the idle Rift form and (Session 89) the retired Chrysalis Seal have none", setOf(EnemyType.VANE_SHADOW, EnemyType.RIFT_SHADE, EnemyType.INQUISITOR_ACOLYTE, EnemyType.VANE_MIRROR, EnemyType.CLOCKWORK_SENTINEL, EnemyType.ASTRAL_MINION, EnemyType.AMBER_CHRYSALIS), missing.toSet())
    assertEquals(Bestiary.entries.size, Bestiary.entries.map { it.type }.toSet().size)
    assertEquals(4, Bestiary.entries.count { it.kind == BestiaryKind.WANDERER })
    assertEquals(4, Bestiary.entries.count { it.kind == BestiaryKind.WARDEN })
    assertEquals("Session 49: Vespera is the fifth, Session 65: Solarius the sixth, Session 69: Aelira the seventh, Session 70: Malakor the eighth, Session 71: Aurelion the ninth", 9, Bestiary.entries.count { it.kind == BestiaryKind.BOSS })
    for (e in Bestiary.entries) {
      assertTrue("${e.type}", e.lore.length > 40 && e.drop.isNotEmpty() && e.region.isNotEmpty())
      assertNotNull("${e.type}", SpriteManifest.frames[CreatureArt.of(e.type).sprite.frameName(SpritePose.IDLE)])
    }
    assertEquals(Bestiary.entries.size, Bestiary.entries.map { it.lore }.toSet().size)
    for (t in types) assertTrue(Wanderers.baseOf(t).name in Bestiary.of(t)!!.drop)
  }

  @Test fun aPageIsBlankUntilTheFirstDefeatThenCounts() {
    val g = plainEngine(hero(keys = false))
    assertEquals(0, Bestiary.discoveredCount(g.hero))
    val rats = g.enemies.filter { !it.pooled && it.type == EnemyType.BRIAR_RAT }.take(3)
    g.slay(rats[0])
    assertTrue(Bestiary.discovered(g.hero, EnemyType.BRIAR_RAT))
    assertFalse(Bestiary.discovered(g.hero, EnemyType.BRIAR_TOAD))
    assertEquals(1, Bestiary.discoveredCount(g.hero))
    g.slay(rats[1]); g.slay(rats[2])
    assertEquals(3, Bestiary.kills(g.hero, EnemyType.BRIAR_RAT))
    assertEquals("announced once", 1, g.events.count { it is GameEvent.BestiaryPage })
    assertEquals(3, Bestiary.kills(SaveCodec.decode(SaveCodec.encode(g.hero))!!, EnemyType.BRIAR_RAT))

    val w = engine(1f)
    for (e in w.wanderers()) w.slay(e)
    for (t in types) assertEquals(1, Bestiary.kills(w.hero, t))
  }

  @Test fun riftKillsCountForTheBestiaryAndNothingElse() {
    val l = QuestLedger().onRiftKill("STONE_GARGOYLE").onRiftKill("STONE_GARGOYLE")
    assertEquals(0, l.kills("STONE_GARGOYLE"))
    assertEquals(2, l.allKills("STONE_GARGOYLE"))
    assertEquals(l, QuestLedger.decode(l.encode()))
  }

  @Test fun anOlderHerosProvenVictoriesAreInkedIn() {
    val old = hero(keys = false).copy(quest = QuestState(QuestStage.COMPLETE, 10, true))
    assertEquals(1, Bestiary.kills(old, EnemyType.GRIMFANG))
    assertFalse(Bestiary.discovered(old, EnemyType.ABBOT_HOLLOWBONE))
  }
}
