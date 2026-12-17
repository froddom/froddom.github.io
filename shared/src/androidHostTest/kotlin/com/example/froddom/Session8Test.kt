package com.example.froddom

import com.example.froddom.domain.AbbeyQuestState
import com.example.froddom.domain.AffixType
import com.example.froddom.domain.Blacksmith
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.ForgeAction
import com.example.froddom.domain.ForgeResult
import com.example.froddom.domain.ForgingPotential
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.LootFilter
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.MinRarity
import com.example.froddom.domain.OrbCrafting
import com.example.froddom.domain.OrbPouch
import com.example.froddom.domain.QuestBoard
import com.example.froddom.domain.QuestGiver
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.QuestState
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SealKey
import com.example.froddom.domain.SideQuest
import com.example.froddom.domain.SideQuestState
import com.example.froddom.domain.Slot
import com.example.froddom.domain.Waystone
import com.example.froddom.engine.AiState
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.GameEvent
import com.example.froddom.engine.Hit
import com.example.froddom.engine.Interaction
import com.example.froddom.engine.Lair
import com.example.froddom.engine.MonsterRank
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Session 8: Forging Potential, the trimmed affix rolls and steeper monster curve, Grimfang's Thornrat
 * summons, the Abbot's escalating Ossuary rings, Lair Seal Keys held by Wing Wardens, deeper waystones,
 * the 13-quest board, the currency magnet and the Hide Normal Gear filter.
 */
class Session8Test {

  // ================================================================== Forging Potential

  @Test fun everyItemRollsAForgingBudgetOf20To38() {
    val gen = LootGenerator(Random(8))
    val items = List(600) { gen.roll(itemLevel = 1 + it % 25) }
    assertTrue(items.all { it.forgingPotential in ForgingPotential.MIN..ForgingPotential.MAX })
    assertTrue("budgets vary", items.map { it.forgingPotential }.toSet().size > 12)
    // Derived from the item itself, so it never shifts a seeded loot stream and survives copies.
    val one = items.first()
    assertEquals(ForgingPotential.initial(one.id, one.itemLevel), one.forgingPotential)
    assertEquals(one.forgingPotential, one.copy(temper = 1).forgingPotential)
  }

  // Session 13: heavy crafts (Regal, Exalt, Chaos, Moonstone, Temper) now spend 3–6 (Session8 spent 3–9); see Session13Test
  // for the light Transmutation / Alteration crafts.
  @Test fun eachHeavyCraftSpendsThreeToSixOrNothingOnACriticalCraft() {
    val rnd = Random(3)
    val spends = List(4000) { ForgingPotential.roll(rnd) }
    val crits = spends.filter { it.critical }
    assertTrue("critical crafts cost nothing", crits.all { it.cost == 0 })
    assertTrue("normal crafts spend 3–6", spends.filter { !it.critical }.all { it.cost in ForgingPotential.COST_MIN..ForgingPotential.COST_MAX })
    assertTrue("every cost from 3 to 6 shows up", spends.filter { !it.critical }.map { it.cost }.toSet() == (3..6).toSet())
    val rate = crits.size / 4000f
    assertTrue("about 10% Critical Crafts: $rate", rate in 0.08f..0.12f)
  }

  @Test fun orbCraftsDrainForgingPotentialUntilTheItemLocksButStaysWearable() {
    val gen = LootGenerator(Random(21))
    val magic = generateSequence { gen.roll(itemLevel = 3, minRarity = Rarity.MAGIC, slot = Slot.MAIN_HAND) }.first { it.rarity == Rarity.MAGIC }
    var hero = hero(level = 5).copy(bag = listOf(magic), orbs = OrbPouch().add(CraftOrb.ALTERATION, 99))
    val loot = LootGenerator(Random(5))
    var fp = magic.forgingPotential
    var crafts = 0
    var lockedReason: String? = null
    while (crafts < 80) {
      when (val r = OrbCrafting.craft(hero, magic.id, CraftOrb.ALTERATION, loot)) {
        is ForgeResult.Success -> {
          if (r.critical) assertEquals(0, r.spent) else assertTrue(r.spent in 1..3) // Session 13: Alteration is a light craft
          assertEquals("FP drops by exactly what was spent", (fp - r.spent).coerceAtLeast(0), r.item.forgingPotential)
          fp = r.item.forgingPotential
          hero = r.hero
          crafts++
        }
        is ForgeResult.Failure -> { lockedReason = r.reason; break }
      }
    }
    assertEquals("crafting stops only at 0 FP", ForgingPotential.LOCKED, lockedReason)
    assertEquals(0, fp)
    assertTrue("a 25–38 budget buys roughly 10–40 light crafts: $crafts", crafts in 8..40)
    val spent = hero.findItem(magic.id)!!
    assertTrue(ForgingPotential.locked(spent))
    assertEquals("no orb is used up on a locked item", 99 - crafts, hero.orbs[CraftOrb.ALTERATION])
    // Locked items refuse the Temper too, but can still be worn.
    val temper = Blacksmith.forge(hero.copy(gold = 99_999, forgeShards = 999), magic.id, ForgeAction.TEMPER)
    assertEquals(ForgingPotential.LOCKED, (temper as ForgeResult.Failure).reason)
    assertNotNull("still fully wearable", hero.equip(spent))
  }

  @Test fun temperingSpendsForgingPotentialToo() {
    val gen = LootGenerator(Random(2))
    val item = gen.roll(itemLevel = 6, minRarity = Rarity.MAGIC)
    val rich = hero(level = 9).copy(bag = listOf(item), gold = 99_999, forgeShards = 999)
    val r = Blacksmith.forge(rich, item.id, ForgeAction.TEMPER, Random(1)) as ForgeResult.Success
    assertEquals(1, r.item.temper)
    assertEquals(item.forgingPotential - r.spent, r.item.forgingPotential)
  }

  @Test fun forgingPotentialSealKeysSideQuestsAndTheFilterAreSaved() {
    val gen = LootGenerator(Random(4))
    val item = gen.roll(itemLevel = 9).copy(forgingPotential = 7)
    val hero = hero(level = 9, keys = false).copy(
      bag = listOf(item),
      sealKeys = setOf(SealKey.ROOT_DEN, SealKey.WORKS),
      sideQuests = mapOf(SideQuest.SCOUT_TAGS to SideQuestState(QuestStage.ACTIVE, 3), SideQuest.CHAMPION_BOUNTY to SideQuestState(QuestStage.COMPLETE, 3)),
      lootFilter = LootFilter(minRarity = MinRarity.MAGIC),
    )
    val back = SaveCodec.decode(SaveCodec.encode(hero))!!
    assertEquals(7, back.bag.single().forgingPotential)
    assertEquals(setOf(SealKey.ROOT_DEN, SealKey.WORKS), back.sealKeys)
    assertEquals(hero.sideQuests, back.sideQuests)
    assertEquals(MinRarity.MAGIC, back.lootFilter.minRarity)
    // A Session 7 save (no keys=/side=/filters=, 9-field items) decodes to the defaults.
    val old = SaveCodec.encode(hero(level = 3, keys = false).copy(bag = listOf(item)))
      .lines().filterNot { it.startsWith("keys=") || it.startsWith("side=") || it.startsWith("filters=") }.joinToString("\n")
    val legacy = SaveCodec.decode(old)!!
    assertTrue(legacy.sealKeys.isEmpty() && legacy.sideQuests.isEmpty() && !legacy.lootFilter.active)
  }

  // ================================================================== Affixes and monster scaling

  @Test fun affixRollsAreAboutAThirdSmaller() {
    assertEquals(0.62f, LootGenerator.AFFIX_SCALE, 0f)
    val gen = LootGenerator(Random(11))
    for (type in AffixType.entries) for (level in listOf(5, 15, 25)) {
      // Session 10's extra flat damage / Max HP cut is tested in Session10Test; factor it out here.
      val oldMid = (type.min + type.perLevel * level) * LootGenerator.coreAffixScale(type, level)
      val avg = List(400) { gen.rollValue(type, level, Rarity.MAGIC) }.average().toFloat()
      val ratio = avg / oldMid
      // 35–40% smaller (whole-number rounding blurs the tiny lines a little).
      assertTrue("$type L$level: $avg vs old $oldMid ($ratio)", ratio in 0.5f..0.7f)
    }
  }

  @Test fun monstersGetSteeperFromLevelThree() {
    assertEquals(1f, CombatEngine.levelHpScale(1), 0f)
    assertEquals(1f, CombatEngine.levelHpScale(2), 0f)
    assertEquals(1.15f, CombatEngine.levelHpScale(3), 1e-4f)
    assertEquals(1.12f, CombatEngine.levelDamageScale(3), 1e-4f)
    assertEquals(1.30f, CombatEngine.levelHpScale(4), 1e-4f)
    assertEquals(1.24f, CombatEngine.levelDamageScale(4), 1e-4f)
    // Four steady steps to Lv 6: ×1.6 HP, ×1.48 damage (Session 10 keeps climbing after that; see Session10Test).
    assertEquals(1.6f, CombatEngine.levelHpScale(6), 1e-4f)
    assertEquals(1.48f, CombatEngine.levelDamageScale(6), 1e-4f)
    for (t in EnemyType.entries) {
      assertEquals(t.name, (t.baseHp * CombatEngine.levelHpScale(t.level)).roundToInt(), t.maxHp)
      if (t.level <= 2) assertEquals(t.baseHp, t.maxHp) else assertTrue(t.name, t.maxHp > t.baseHp)
    }
    assertEquals("a Lv 2 Thornrat is unchanged", EnemyType.BRIAR_RAT.baseHp, EnemyType.BRIAR_RAT.maxHp)
    assertTrue("a Lv 4 Bristleboar is 30% tougher", EnemyType.BRIAR_BOAR.maxHp == (EnemyType.BRIAR_BOAR.baseHp * 1.3f).roundToInt())
  }

  @Test fun salvageAndOrbDropsAreScarcer() {
    assertEquals(0.6f, Blacksmith.SALVAGE_SCALE, 0f)
    assertEquals(0.65f, OrbCrafting.ORB_DROP_SCALE, 0f)
    val loot = LootGenerator(Random(6))
    val counts = List(4000) { OrbCrafting.scaledCount(loot, 3) }
    assertEquals("about 35% fewer orbs", 3 * 0.65f, counts.average().toFloat(), 0.08f)
    assertTrue("a guaranteed orb stays guaranteed", List(500) { OrbCrafting.scaledCount(loot, 2, atLeast = 1) }.all { it >= 1 })
  }

  // ================================================================== Grimfang's Thornrats

  /** Through the Root-Den portal into the sealed arena, everything else parked, Grimfang stunned. */
  private fun grimfangArena(): GameEngine {
    val g = plainEngine(hero(level = 7))
    g.acceptQuest()
    assertTrue(g.enterLair(Lair.ROOT_DEN))
    g.park(except = setOf(g.boss.id))
    g.boss.stunTimer = 999f
    g.walk(g.world.lair(Lair.ROOT_DEN).bossHome + Vec2(-5f, 0f))
    assertTrue(g.world.isSealed(Lair.ROOT_DEN))
    assertTrue("the first wave needs the full 11 s", g.boss.summonTimer < GameEngine.SUMMON_INTERVAL)
    assertTrue(g.liveMinions().isEmpty())
    g.boss.summonTimer = 0f // the clock runs from the gate sealing; restart it for exact timing
    return g
  }

  @Test fun grimfangCallsTwoOrThreeThornratsEveryElevenSeconds() {
    val g = grimfangArena()
    g.idle((GameEngine.SUMMON_INTERVAL * 60).toInt() - 20)
    assertTrue("nothing before 11 s", g.liveMinions().isEmpty())
    g.idle(30)
    val first = g.liveMinions()
    assertTrue("2–3 Thornrats: ${first.size}", first.size in 2..3)
    assertTrue(first.all { it.type == EnemyType.BRIAR_RAT && it.minion && it.state == AiState.CHASE })
    assertTrue("they burst out beside him", first.all { it.pos.dist(g.boss.pos) < 3f })
    assertTrue("summons are never champions", first.all { !it.isChampion })
    g.idle((GameEngine.SUMMON_INTERVAL * 60).toInt() + 5)
    assertTrue("another wave at 22 s", g.liveMinions().size > first.size || g.liveMinions().size == GameEngine.MINION_CAP)
  }

  @Test fun grimfangSummonsAt60And30PercentAndNeverFloodsTheRoom() {
    val g = grimfangArena()
    val grim = g.boss
    grim.hp = grim.maxHp * 0.59f
    g.idle(1)
    assertEquals("crossing 60% calls three at once", 3, g.liveMinions().size)
    g.idle(1)
    assertEquals("each threshold only fires once", 3, g.liveMinions().size)
    grim.hp = grim.maxHp * 0.29f
    g.idle(1)
    assertEquals(6, g.liveMinions().size)
    // The cap holds however often he calls.
    repeat(5) { g.summonThornrats(grim, 3) }
    assertEquals(GameEngine.MINION_CAP, g.liveMinions().size)

    // A summoned Thornrat gives no loot and no quest credit.
    val kills = g.hero.quest.briarKills
    val drops = g.drops.size
    val rat = g.liveMinions().first()
    g.damageEnemy(rat, Hit(1e6f, false), lifeOnHit = false)
    assertFalse(rat.alive)
    assertEquals(kills, g.hero.quest.briarKills)
    assertEquals(drops, g.drops.size)
    g.idle(60 * 200)
    assertFalse("pooled summons never respawn by themselves", rat.alive)

    // They crumble back into the roots when Grimfang falls.
    g.damageEnemy(grim, Hit(1e7f, false), lifeOnHit = false)
    assertTrue(g.liveMinions().isEmpty())
  }

  @Test fun leavingTheDenDismissesTheThornrats() {
    val g = grimfangArena()
    g.boss.hp = g.boss.maxHp * 0.5f
    g.idle(1)
    assertTrue(g.liveMinions().isNotEmpty())
    g.resetLair(Lair.ROOT_DEN)
    assertTrue(g.liveMinions().isEmpty())
    assertEquals(g.boss.maxHp, g.boss.hp, 0.01f)
  }

  // ================================================================== Abbot Hollowbone's rings

  private fun abbotArena(): Pair<GameEngine, Enemy> {
    val g = plainEngine(veteranHero(18).copy(abbeyQuest = AbbeyQuestState().accept()), seed = 12)
    assertTrue(g.enterLair(Lair.OSSUARY_SANCTUM))
    val abbot = g.abbot
    g.park(except = setOf(abbot.id))
    abbot.stunTimer = 999f
    g.walk(g.world.lair(Lair.OSSUARY_SANCTUM).bossHome + Vec2(-4f, 0f))
    assertTrue(g.world.isSealed(Lair.OSSUARY_SANCTUM))
    abbot.stunTimer = 0f
    return g to abbot
  }

  /** Keeps the Abbot across the arena (no Bone Nova, no melee) while the hero sidesteps every ring. */
  private fun GameEngine.ringFrames(abbot: Enemy, frames: Int, onFrame: () -> Unit = {}) {
    val home = world.lair(Lair.OSSUARY_SANCTUM).bossHome
    repeat(frames) { i ->
      abbot.pos = home + Vec2(3f, 0f)
      abbot.specialTimer = 99f
      abbot.attackTimer = 99f
      val dir = if ((i / 50) % 2 == 0) Vec2(0f, 1f) else Vec2(0f, -1f)
      update(1 / 60f, dir, false)
      onFrame()
    }
  }

  @Test fun theAbbotsRingsEscalateOneTwoThree() {
    val (g, abbot) = abbotArena()
    assertEquals(1, g.abbotRingPhase(abbot))
    abbot.ringTimer = GameEngine.RING_INTERVAL_1 - 0.01f
    g.ringFrames(abbot, 2)
    assertEquals("above 50%: a single ring", 1, g.boneRings().size)

    g.hazards.clear()
    abbot.hp = abbot.maxHp * 0.45f
    assertEquals(2, g.abbotRingPhase(abbot))
    abbot.ringTimer = GameEngine.RING_INTERVAL_2 - 0.01f
    g.ringFrames(abbot, 2)
    val pair = g.boneRings()
    assertEquals("below 50%: two rings at once", 2, pair.size)
    assertTrue("the two rings overlap", pair[0].pos.dist(pair[1].pos) < pair[0].radius + pair[1].radius)

    g.hazards.clear()
    abbot.hp = abbot.maxHp * 0.2f
    assertEquals(3, g.abbotRingPhase(abbot))
    abbot.ringTimer = GameEngine.RING_INTERVAL_3 - 0.01f
    var most = 0
    var thirdBornAsFirstFades = false
    g.ringFrames(abbot, (GameEngine.RING_LIFE * 60).toInt() + 30) {
      val rings = g.boneRings()
      most = maxOf(most, rings.size)
      if (rings.size == 3) {
        val oldest = rings.minByOrNull { it.timeLeft }!!
        val newest = rings.maxByOrNull { it.timeLeft }!!
        // The newest is just swelling while the oldest is in its last moments.
        if (oldest.timeLeft < 0.35f && newest.total - newest.timeLeft < 0.35f) thirdBornAsFirstFades = true
      }
    }
    assertEquals("below 25%: three rings in play", 3, most)
    assertTrue("a 3rd ring starts as the 1st fades", thirdBornAsFirstFades)
    assertTrue("the chain is fast", GameEngine.RING_INTERVAL_3 < GameEngine.RING_INTERVAL_2 / 3f)
  }

  @Test fun aRingBurstsOnceAfterItsFuseAndCanBeDodged() {
    val (g, abbot) = abbotArena()
    abbot.ringTimer = GameEngine.RING_INTERVAL_1 - 0.01f
    val hp = g.hp
    // Stand still under the first ring: it bursts after the fuse.
    val home = g.world.lair(Lair.OSSUARY_SANCTUM).bossHome
    repeat((GameEngine.RING_FUSE * 60).toInt() + 6) {
      abbot.pos = home + Vec2(3f, 0f)
      abbot.specialTimer = 99f
      abbot.attackTimer = 99f
      g.update(1 / 60f, Vec2.ZERO, false)
    }
    assertTrue("standing in the ring hurts", g.hp < hp)
    assertTrue("it lands for a big share of an on-level hero", hp - g.hp > CombatEngine.referenceHeroHp(abbot.level) * 0.15f)
  }

  // ================================================================== Seal Keys, Wardens, deep waystones

  @Test fun eachLairDoorNeedsTheSealKeyItsWingWardenHolds() {
    val g = plainEngine(hero(level = 7, keys = false))
    g.acceptQuest()
    assertFalse("quest accepted but no key", g.enterLair(Lair.ROOT_DEN))
    assertTrue("the hero is told who has it", g.events.any { it is GameEvent.Toast && it.text.contains("Old Thornhide") })
    val warden = g.enemies.single { it.type == EnemyType.THORNHIDE_WARDEN }
    assertEquals(MonsterRank.RARE, warden.rank)
    assertEquals("named, gets the boss bar", "Old Thornhide, Warden of the Fen", warden.displayName)
    assertEquals(Zone.BRIAR_HOLLOW, g.world.zoneAt(warden.pos))
    assertTrue("in a side wing, away from the trail to the den", warden.pos.dist(g.world.lairPortal(Lair.ROOT_DEN)) > 20f)
    g.damageEnemy(warden, Hit(1e6f, false), lifeOnHit = false)
    assertTrue(SealKey.ROOT_DEN in g.hero.sealKeys)
    assertTrue(g.events.any { it is GameEvent.SealKeyClaimed && it.key == SealKey.ROOT_DEN })
    assertTrue(g.enterLair(Lair.ROOT_DEN))
    assertEquals(Zone.ROOT_DEN, g.zone)
  }

  @Test fun everyRegionHasAWardenForItsLair() {
    val w = World()
    for (l in Lair.entries) {
      val key = l.sealKey
      val warden = EnemyType.entries.single { it.wardenKey == key }
      assertEquals(l.bossType.zone, warden.zone)
      assertTrue(warden.isWarden && !warden.isBoss)
      val spawn = w.spawns.single { it.type == warden }
      assertEquals("${warden.name} lives in its region", warden.zone, w.zoneAt(spawn.pos))
      assertTrue("${warden.name} is well away from the boss door", spawn.pos.dist(w.lairPortal(l)) > 15f)
    }
    // Wardens are always Named Rares, even with champions switched off.
    assertTrue(plainEngine().enemies.filter { it.type.isWarden }.all { it.rank == MonsterRank.RARE })
  }

  @Test fun beatenBossesKeepTheirDoorsOpenForOldSaves() {
    val old = hero(level = 12, keys = false).copy(quest = QuestState(QuestStage.COMPLETE, QuestState.REQUIRED_KILLS, true))
    assertTrue(old.hasKey(SealKey.ROOT_DEN))
    assertFalse(old.hasKey(SealKey.OSSUARY))
  }

  @Test fun regionsAreTwiceAsBigWithSouthernWings() {
    val w = World()
    assertEquals(80f, w.height, 0f)
    val wings = listOf(
      "Bogwater Fen" to Vec2(56f, 64f),
      "Drowned Cloister" to Vec2(World.CRYPT_X + 29f, 69f),
      "Graveknell's reliquary" to Vec2(World.CRYPT_X + 47.5f, 68f),
      "Flooded Cisterns" to Vec2(World.FOUNDRY_X + 26f, 69f),
      "Overseer's Vault" to Vec2(World.FOUNDRY_X + 49f, 51f),
      "Hedge-Maze Keep" to Vec2(World.HIGHROAD_X + 40f, 70f),
    )
    for ((name, p) in wings) assertFalse("$name is open floor", w.isSolidAt(p))
  }

  @Test fun waystonesStandDeepByTheBossThreshold() {
    val w = World()
    for ((stone, arrival, lair) in listOf(
      Triple(Waystone.SUNKEN_ABBEY, w.cryptArrival, Lair.OSSUARY_SANCTUM),
      Triple(Waystone.COPPERMILL_FOUNDRY, w.foundryArrival, Lair.FOREMANS_WORKS),
      Triple(Waystone.KINGS_HIGHROAD, w.highroadArrival, Lair.INQUISITORS_COURT),
    )) {
      val p = w.waystonePos(stone)
      assertTrue("$stone deep in the region", p.dist(arrival) > 30f)
      assertTrue("$stone by the lair door", p.dist(w.lairPortal(lair)) < 11f)
      assertEquals(lair.bossType.zone, w.zoneAt(p))
    }
  }

  // ================================================================== The quest board

  @Test fun thirteenQuestsFromThreeGivers() {
    assertTrue("4 main + 9 side quests", 4 + SideQuest.entries.size >= 13)
    for (giver in QuestGiver.entries) assertTrue("$giver has quests", SideQuest.of(giver).size >= 2)
    assertEquals(SideQuest.entries.size, SideQuest.entries.map { it.title }.toSet().size)
    // Tokens: scout tags, cursed censers, ember cores, toll ledgers; plus crates, kills and champion bounties.
    assertEquals(setOf("Scout Tag", "Cursed Censer", "Ember Core", "Toll Ledger"), SideQuest.entries.mapNotNull { it.tokenName }.toSet())
    assertTrue(SideQuest.entries.all { it.rewardXp > 0 && it.objectiveText.contains("%d") })
  }

  @Test fun sideQuestsUnlockWithTheirRegion() {
    val g = plainEngine(hero(level = 4))
    assertTrue(g.acceptSideQuest(SideQuest.SCOUT_TAGS))
    assertFalse("already running", g.acceptSideQuest(SideQuest.SCOUT_TAGS))
    assertFalse("the Abbey is still sealed", g.acceptSideQuest(SideQuest.CURSED_CENSERS))
    assertTrue(QuestBoard.needsAttention(g.hero, QuestGiver.QUARTERMASTER))
    val vet = plainEngine(veteranHero())
    assertTrue(vet.acceptSideQuest(SideQuest.CURSED_CENSERS))
    assertFalse(vet.acceptSideQuest(SideQuest.EMBER_CORES))
  }

  @Test fun severalQuestsRunAtOnceAndPayOut() {
    val g = plainEngine(hero(level = 5))
    g.toTheHollow()
    listOf(SideQuest.SCOUT_TAGS, SideQuest.SUPPLY_CRATES, SideQuest.CHAMPION_BOUNTY, SideQuest.NAMED_ONES).forEach { assertTrue(g.acceptSideQuest(it)) }

    // Stolen crates: smash Briar crates and barrels.
    g.world.breakables.filter { it.zone == Zone.BRIAR_HOLLOW }.take(SideQuest.SUPPLY_CRATES.target).forEach { g.breakOpen(it) }
    assertEquals(QuestStage.READY_TO_TURN_IN, QuestBoard.state(g.hero, SideQuest.SUPPLY_CRATES).stage)

    // Scout tags drop from Briar creatures and the magnet collects them.
    val briar = g.enemies.filter { it.type.zone == Zone.BRIAR_HOLLOW && !it.type.isBoss && !it.type.isWarden && !it.minion && !g.isElite(it) }
    for (e in briar) {
      if (QuestBoard.state(g.hero, SideQuest.SCOUT_TAGS).stage != QuestStage.ACTIVE) break
      g.placeHero(e.pos + Vec2(0f, 1.2f))
      g.damageEnemy(e, Hit(1e6f, false), lifeOnHit = false)
      g.idle(45)
    }
    assertEquals(QuestStage.READY_TO_TURN_IN, QuestBoard.state(g.hero, SideQuest.SCOUT_TAGS).stage)
    assertTrue(g.events.any { it is GameEvent.QuestToken && it.quest == SideQuest.SCOUT_TAGS })

    // Champion bounties and the Named Ones: a Magic champion counts for one, a Warden for both.
    val magic = briar.first { !it.alive }.let { g.enemies.first { e -> e.alive && e.type.zone == Zone.BRIAR_HOLLOW && !e.type.isBoss && !e.type.isWarden && !e.minion } }
    magic.promote(MonsterRank.MAGIC)
    g.damageEnemy(magic, Hit(1e6f, false), lifeOnHit = false)
    assertEquals(1, QuestBoard.state(g.hero, SideQuest.CHAMPION_BOUNTY).progress)
    assertEquals(0, QuestBoard.state(g.hero, SideQuest.NAMED_ONES).progress)
    g.damageEnemy(g.enemies.single { it.type == EnemyType.THORNHIDE_WARDEN }, Hit(1e6f, false), lifeOnHit = false)
    assertEquals(2, QuestBoard.state(g.hero, SideQuest.CHAMPION_BOUNTY).progress)
    assertEquals(1, QuestBoard.state(g.hero, SideQuest.NAMED_ONES).progress)

    // Turn-in pays gold, XP and orbs, once.
    val before = g.hero
    val orbs = g.turnInSideQuest(SideQuest.SUPPLY_CRATES)
    assertNotNull(orbs)
    assertEquals(SideQuest.SUPPLY_CRATES.rewardOrbs, orbs!!.size)
    assertEquals(before.gold + SideQuest.SUPPLY_CRATES.rewardGold, g.hero.gold)
    assertTrue(g.hero.xp > before.xp || g.hero.level > before.level)
    assertEquals(before.orbs.total + orbs.size, g.hero.orbs.total)
    assertEquals(QuestStage.COMPLETE, QuestBoard.state(g.hero, SideQuest.SUPPLY_CRATES).stage)
    assertNull("paid once", g.turnInSideQuest(SideQuest.SUPPLY_CRATES))
    assertNull("not ready yet", g.turnInSideQuest(SideQuest.CHAMPION_BOUNTY))
  }

  /** Session 12: tokens also drop while their quest is merely on offer; never once it is handed in. */
  @Test fun questTokensNeverDropOnceTheirQuestIsDone() {
    val done = hero(level = 5).let { it.copy(sideQuests = mapOf(SideQuest.SCOUT_TAGS to SideQuestState(QuestStage.COMPLETE, 5))) }
    val g = plainEngine(done)
    g.toTheHollow()
    g.enemies.filter { it.type.zone == Zone.BRIAR_HOLLOW && !it.type.isBoss && !it.minion }.forEach { g.damageEnemy(it, Hit(1e6f, false), lifeOnHit = false) }
    assertTrue(g.drops.none { it.token != null })
    val fresh = plainEngine(hero(level = 5))
    fresh.toTheHollow()
    fresh.enemies.filter { it.type.zone == Zone.BRIAR_HOLLOW && !it.type.isBoss && !it.minion }.forEach { fresh.damageEnemy(it, Hit(1e6f, false), lifeOnHit = false) }
    assertTrue("only the Hollow's offered token quest drops", fresh.drops.mapNotNull { it.token }.all { it == SideQuest.SCOUT_TAGS })
    assertTrue(fresh.hero.sideQuests.isEmpty())
  }

  @Test fun gargoyleGritCountsOnlyGargoyles() {
    val g = plainEngine(veteranHero(14))
    assertTrue(g.acceptSideQuest(SideQuest.GARGOYLE_GRIT))
    val knight = g.enemies.first { it.type == EnemyType.ABBEY_RAT_KNIGHT }
    g.damageEnemy(knight, Hit(1e6f, false), lifeOnHit = false)
    assertEquals(0, QuestBoard.state(g.hero, SideQuest.GARGOYLE_GRIT).progress)
    g.enemies.filter { it.type == EnemyType.STONE_GARGOYLE }.take(4).forEach { g.damageEnemy(it, Hit(1e7f, false), lifeOnHit = false) }
    assertEquals(QuestStage.READY_TO_TURN_IN, QuestBoard.state(g.hero, SideQuest.GARGOYLE_GRIT).stage)
  }

  // ================================================================== Currency magnet and loot filter

  @Test fun theMagnetPullsCurrencyInWithoutALootTap() {
    val g = plainEngine(hero(level = 3))
    val spot = g.toTheHollow()
    val gold = g.hero.gold
    g.dropGold(40, spot + Vec2(3f, 0f)) // inside the magnet, outside the pickup radius
    g.dropShards(5, spot + Vec2(0f, 2.8f))
    g.dropOrb(CraftOrb.REGAL, spot + Vec2(-2.5f, 0f))
    g.dropGold(77, spot + Vec2(9f, 0f)) // too far: stays put
    assertTrue(3f > g.currencyPickupRadius() && 3f < g.magnetRadius())
    g.idle(60)
    assertEquals(gold + 40, g.hero.gold)
    assertEquals(5, g.hero.forgeShards)
    assertEquals(1, g.hero.orbs[CraftOrb.REGAL])
    assertEquals("the far pile stays", 1, g.drops.count { it.gold == 77 })
    // Items are never vacuumed: they wait for the Loot button.
    g.dropItem(LootGenerator(Random(1)).roll(3), g.pos + Vec2(2f, 0f))
    g.idle(60)
    assertEquals(1, g.drops.count { it.item != null })
  }

  @Test fun hideNormalGearKeepsWhiteDropsOffTheGroundAndTheLootButton() {
    val g = plainEngine(hero(level = 3))
    g.toTheHollow()
    val gen = LootGenerator(Random(3))
    val white: Item = generateSequence { gen.roll(3) }.first { it.rarity == Rarity.NORMAL }
    g.dropItem(white, g.pos + Vec2(0.5f, 0f))
    g.idle(20)
    assertTrue((g.interaction() as Interaction.PickUp).drop.item == white)
    g.setLootFilter(LootFilter(minRarity = MinRarity.MAGIC)) // Session 14: the pane's Magic+ replaces "Hide Normal Gear"
    assertTrue(g.hero.lootFilter.active)
    assertNull("hidden whites are not offered", g.interaction())
    assertFalse(g.lootVisible(g.drops.single()))
    val blue = generateSequence { gen.roll(3, minRarity = Rarity.MAGIC) }.first { it.rarity == Rarity.MAGIC }
    g.dropItem(blue, g.pos + Vec2(0.3f, 0f))
    g.idle(20)
    assertEquals("Magic and better still show", blue, (g.interaction() as Interaction.PickUp).drop.item)
    g.setLootFilter(LootFilter())
    assertTrue("turning it off shows the white again", g.lootVisible(g.drops.first { it.item == white }))
  }
}
