package com.example.froddom

import com.example.froddom.domain.Item
import com.example.froddom.domain.Keystone
import com.example.froddom.domain.Rarity
import com.example.froddom.engine.AiState
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.Champions
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.HazardKind
import com.example.froddom.engine.Hit
import com.example.froddom.engine.MonsterMod
import com.example.froddom.engine.MonsterRank
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChampionMonsterTest {

  private fun enemies() = World().spawns.mapIndexed { i, s -> Enemy(i, s.type, s.pos) }

  @Test fun magicPacksShareOneModifierPerCamp() {
    val es = enemies()
    Champions.roll(es, ChampionOdds(magicPack = 1f, rare = 0f), Random(4))
    val minions = es.filter { !it.type.isBoss && !it.type.isWarden } // Wardens are always Named Rares
    assertTrue(minions.all { it.rank == MonsterRank.MAGIC && it.mods.size == 1 })
    // The three thornrats of camp 1 are one pack: one shared modifier.
    val camp1 = minions.take(3)
    assertEquals(1, camp1.map { it.mods }.toSet().size)
    assertTrue("several different packs", minions.map { it.mods.first() }.toSet().size > 1)
    assertTrue("bosses are never champions", es.filter { it.type.isBoss }.all { it.rank == MonsterRank.NORMAL })
    camp1.forEach { assertTrue(it.displayName.startsWith(it.mods.first().displayName)) }
  }

  @Test fun namedRaresRollTwoOrThreeModsAndAWoodlandTitle() {
    val es = enemies()
    Champions.roll(es, ChampionOdds(magicPack = 0f, rare = 1f), Random(9))
    val rares = es.filter { it.rank == MonsterRank.RARE }
    assertTrue(rares.size >= 8)
    rares.forEach {
      assertTrue(it.mods.size in 2..3)
      assertEquals("modifiers are distinct", it.mods.size, it.mods.toSet().size)
      val title = it.title
      assertNotNull(title)
      assertEquals(title, it.displayName)
      assertTrue("'$title' is a two-part woodland name", title!!.split(" ").size >= 2)
    }
    val names = List(200) { Champions.rareName(Random(it), listOf(MonsterMod.MOLTEN)) }
    assertTrue(names.any { it.endsWith(" the Molten") })
    assertTrue(names.any { !it.contains(" the ") })
    // Re-rolling with no odds clears every champion.
    Champions.roll(es, ChampionOdds.NONE, Random(1))
    assertTrue(es.all { it.rank == MonsterRank.NORMAL && it.mods.isEmpty() && it.title == null && it.hp == it.type.maxHp.toFloat() })
  }

  @Test fun championsAreTougherHitHarderAndPayMoreXp() {
    val e = Enemy(0, EnemyType.BRIAR_BOAR, Vec2(40f, 20f))
    e.promote(MonsterRank.MAGIC, listOf(MonsterMod.EXTRA_FAST))
    assertEquals(EnemyType.BRIAR_BOAR.maxHp * MonsterRank.MAGIC.hpMultiplier, e.maxHp, 0.01f)
    assertEquals(e.maxHp, e.hp, 0.01f)
    assertTrue(e.damage > EnemyType.BRIAR_BOAR.damage)
    assertTrue(e.xp > EnemyType.BRIAR_BOAR.xp)
    e.promote(MonsterRank.RARE, listOf(MonsterMod.MOLTEN, MonsterMod.VAMPIRIC), "Baroness Bog-Rot")
    assertTrue(e.maxHp > EnemyType.BRIAR_BOAR.maxHp * MonsterRank.MAGIC.hpMultiplier)
    assertEquals("Baroness Bog-Rot", e.displayName)
  }

  /** A single creature promoted with [mods], chasing a hero standing on the Briar trail. */
  private fun duel(mods: List<MonsterMod>, rank: MonsterRank = MonsterRank.RARE, keystone: Keystone? = null): Pair<GameEngine, Enemy> {
    var h = hero(level = 6)
    if (keystone != null) h = h.copy(passives = h.passives + keystone.nodeId)
    val g = plainEngine(h)
    val spot = g.toTheHollow()
    val e = g.enemies.first { it.type == EnemyType.BRIAR_RAT }
    g.park(except = setOf(e.id))
    e.promote(rank, mods, if (rank == MonsterRank.RARE) "Snotwhisker the Test" else null)
    e.pos = spot + Vec2(3f, 0f)
    e.stunTimer = 0f
    e.state = AiState.CHASE
    return g to e
  }

  @Test fun moltenLeavesAFlameTrailAndADeathNova() {
    val (g, e) = duel(listOf(MonsterMod.MOLTEN))
    e.pos = g.pos + Vec2(6f, 0f)
    g.idle(40)
    assertTrue("flames behind it", g.hazards.any { it.kind == HazardKind.FLAME_TRAIL })
    e.pos = g.pos + Vec2(1f, 0f)
    g.damageEnemy(e, Hit(1e6f, false), lifeOnHit = false)
    val nova = g.hazards.firstOrNull { it.kind == HazardKind.MOLTEN_NOVA }
    assertNotNull("a telegraphed nova where it died", nova)
    val hp = g.hp
    g.idle(70)
    assertTrue("standing in the nova burns", g.hp < hp)
    assertTrue(g.hazards.none { it.kind == HazardKind.MOLTEN_NOVA })
  }

  @Test fun chillingHitsSlowTheHero() {
    val (g, e) = duel(listOf(MonsterMod.CHILLING))
    val before = g.heroMoveSpeed()
    g.hurtHero(5f, e)
    assertTrue(g.chilled)
    assertEquals(before * MonsterMod.CHILL_SLOW, g.heroMoveSpeed(), 0.001f)
    e.stunTimer = 999f // no more chilling hits
    g.idle((MonsterMod.CHILL_SECONDS * 60).toInt() + 5)
    assertFalse("the chill wears off", g.chilled)
  }

  @Test fun vampiricHitsHealTheAttacker() {
    val (g, e) = duel(listOf(MonsterMod.VAMPIRIC))
    e.hp = e.maxHp / 2f
    val hp = e.hp
    g.hurtHero(20f, e)
    assertTrue("leeched life back", e.hp > hp)
  }

  @Test fun extraFastChampionsOutrunPlainOnes() {
    val (g, fast) = duel(listOf(MonsterMod.EXTRA_FAST), MonsterRank.MAGIC)
    val start = g.pos + Vec2(8f, 0f)
    fast.pos = start
    g.idle(30)
    val fastGain = start.dist(g.pos) - fast.pos.dist(g.pos)

    val (g2, slow) = duel(emptyList(), MonsterRank.NORMAL)
    val start2 = g2.pos + Vec2(8f, 0f)
    slow.pos = start2
    g2.idle(30)
    val slowGain = start2.dist(g2.pos) - slow.pos.dist(g2.pos)
    assertTrue("fast $fastGain vs plain $slowGain", fastGain > slowGain * 1.3f)
  }

  @Test fun arcaneChampionsLoosePulsingOrbs() {
    val (g, e) = duel(listOf(MonsterMod.ARCANE))
    e.orbTimer = 0f
    e.pos = g.pos + Vec2(5f, 0f)
    g.idle(2)
    val orb = g.hazards.firstOrNull { it.kind == HazardKind.ARCANE_ORB }
    assertNotNull(orb)
    val d0 = orb!!.pos.dist(g.pos)
    e.stunTimer = 999f
    g.idle(60)
    assertTrue("the orb drifts after the hero", orb.pos.dist(g.pos) < d0)
    val hp = g.hp
    g.idle(200)
    assertTrue("its pulses hurt once it arrives", g.hp < hp)
  }

  @Test fun raresDropOrbsAndHigherLevelCraftingBases() {
    repeat(5) { seed ->
      val (g, e) = duel(listOf(MonsterMod.MOLTEN, MonsterMod.CHILLING))
      g.drops.clear()
      g.damageEnemy(e, Hit(1e6f, false), lifeOnHit = false)
      assertTrue("seed $seed: orbs", g.drops.count { it.orb != null } >= 1)
      val items: List<Item> = g.drops.mapNotNull { it.item }
      val bases = items.filter { it.rarity == Rarity.NORMAL }
      assertTrue("a white crafting base", bases.isNotEmpty())
      assertTrue("bases drop above the Hollow's usual iLvl 2-4", bases.all { it.itemLevel >= GameEngine.ZONE_ITEM_LEVEL + 2 })
      assertTrue(items.any { it.rarity >= Rarity.MAGIC })
    }
  }

  @Test fun theDefaultOddsSpawnSomeChampionsButNeverBosses() {
    val counts = (1L..20L).map { seed ->
      val g = GameEngine(hero(), seed = seed)
      assertTrue(g.enemies.filter { it.type.isBoss }.none { it.isChampion })
      g.enemies.count { it.isChampion }
    }
    assertTrue("champions appear: $counts", counts.sum() > 0)
    assertTrue("but most creatures are plain: $counts", counts.average() < GameEngine(hero()).enemies.size / 2.0)
  }
}
