package com.example.froddom

import com.example.froddom.domain.HuntRegion
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.Waystone
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hit
import com.example.froddom.engine.Lair
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Session 9: regions keep their state across town trips until the waystone's Reset Region. */
class Session9Test {

  private fun abbeyEngine(): GameEngine {
    return plainEngine(endgameHero(16).attune(Waystone.SUNKEN_ABBEY))
  }

  private fun GameEngine.slay(e: Enemy) = damageEnemy(e, Hit(1e7f, false), lifeOnHit = false)

  private fun GameEngine.warp(to: Waystone) {
    hopNear(world.waystoneArrival(if (zone == Zone.OAKHAVEN_WATCH) Waystone.OAKHAVEN else Waystone.SUNKEN_ABBEY))
    assertTrue("standing at a waystone", nearWaystone())
    assertTrue("warp to $to", travel(to))
  }

  /** Crypt creatures (not the boss) whose homes are far from the Abbey stone, so nothing respawns "behind" the hero. */
  private fun GameEngine.farCryptCreatures(): List<Enemy> = enemies.filter {
    !it.minion && !it.type.isBoss && world.zoneAt(it.home) == Zone.SUNKEN_CRYPTS &&
      it.home.dist(world.waystoneArrival(Waystone.SUNKEN_ABBEY)) > 20f
  }.take(6)

  @Test fun townTripKeepsAClearedRegionClearedUntilResetRegion() {
    val g = abbeyEngine()
    g.walk(g.world.waystoneArrival(Waystone.OAKHAVEN))
    g.warp(Waystone.SUNKEN_ABBEY)
    assertEquals(Zone.SUNKEN_CRYPTS, g.zone)

    // Clear part of the crypts, slay the Abbot, open a chest and leave a piece of gear on the floor.
    val slain = g.farCryptCreatures()
    assertEquals(6, slain.size)
    slain.forEach { g.slay(it) }
    g.slay(g.abbot)
    val chest = g.world.npcs.first { it.kind == NpcKind.TREASURE_CHEST && g.world.zoneAt(it.pos) == Zone.SUNKEN_CRYPTS }
    g.park()
    g.hopNear(chest.pos)
    g.interact()
    assertTrue("chest opened", chest.id in g.openedChests)
    val gear = LootGenerator(Random(3)).roll(12)
    g.dropItem(gear, g.pos + Vec2(0.6f, 0f))
    val cryptDrops = { g.drops.count { g.world.zoneAt(it.pos) == Zone.SUNKEN_CRYPTS } }
    val dropsBefore = cryptDrops()
    // A Briar Hollow creature slain too, to prove a reset only touches its own region.
    val briar = g.enemies.first { !it.minion && !it.type.isBoss && g.world.zoneAt(it.home) == Zone.BRIAR_HOLLOW }
    g.slay(briar)

    // Home to sell and stash: far longer than any respawn timer (normal 90–120 s, bosses 180 s).
    g.hopNear(g.world.waystoneArrival(Waystone.SUNKEN_ABBEY))
    g.warp(Waystone.OAKHAVEN)
    assertEquals(Zone.OAKHAVEN_WATCH, g.zone)
    g.idle(60 * 260)

    g.warp(Waystone.SUNKEN_ABBEY)
    assertEquals(Zone.SUNKEN_CRYPTS, g.zone)
    assertTrue("cleared creatures stay defeated", slain.none { it.alive })
    assertFalse("the Abbot stays slain", g.abbot.alive)
    assertTrue("his Golden Town Portal is still open", g.world.townPortalOpen(Lair.OSSUARY_SANCTUM))
    // Session 27: the trip re-rolls the layout, so it is the number of looted chests that carries over.
    assertEquals("one crypt chest is still looted", 1, g.openedChests.count { g.world.zoneAt(g.world.chests[it]) == Zone.SUNKEN_CRYPTS })
    assertTrue("the gear is still on the floor", g.drops.any { it.item == gear })
    assertEquals("every crypt drop is still there", dropsBefore, cryptDrops())
    assertFalse(briar.alive)

    // Reset Region at the Abbey stone: everything in the Abbey returns, the Briar is untouched.
    val briarDressing = g.world.obstacles.filter { g.world.zoneAt(it.pos) == Zone.BRIAR_HOLLOW }
    val cryptDressing = g.world.obstacles.filter { g.world.zoneAt(it.pos) == Zone.SUNKEN_CRYPTS }
    assertTrue(g.nearWaystone())
    assertTrue(g.resetRegion(HuntRegion.SUNKEN_ABBEY))
    assertTrue("every cleared creature is back at full health", slain.all { it.alive && it.hp == it.maxHp && it.pos == it.home })
    assertTrue("the Abbot is back", g.abbot.alive)
    assertFalse("his portal closed", g.world.townPortalOpen(Lair.OSSUARY_SANCTUM))
    assertTrue("no crypt chest is marked opened", g.openedChests.none { id ->
      g.world.zoneAt(g.world.npcs.first { it.kind == NpcKind.TREASURE_CHEST && it.id == id }.pos) == Zone.SUNKEN_CRYPTS
    })
    assertTrue("loot left in the region is gone", g.drops.none { g.world.zoneAt(it.pos) == Zone.SUNKEN_CRYPTS })
    assertNotEquals("the crypts get a fresh layout", cryptDressing, g.world.obstacles.filter { g.world.zoneAt(it.pos) == Zone.SUNKEN_CRYPTS })
    assertEquals("the Briar keeps its layout", briarDressing, g.world.obstacles.filter { g.world.zoneAt(it.pos) == Zone.BRIAR_HOLLOW })
    assertFalse("other regions keep their dead", briar.alive)
  }

  @Test fun creaturesNoLongerTimeBackInEvenInTheRegion() {
    val g = abbeyEngine()
    g.walk(g.world.waystoneArrival(Waystone.OAKHAVEN))
    g.warp(Waystone.SUNKEN_ABBEY)
    val slain = g.farCryptCreatures()
    slain.forEach { g.slay(it) }
    g.park()
    g.enemies.filter { it.alive }.forEach { it.stunTimer = 999f }
    g.idle(60 * 130) // past the old 90–120 s Session 6 respawn window, hero far from their homes
    // Session 10: no automatic mid-clear respawns; only Reset Region, a rest or a death brings them back.
    assertTrue("cleared wings stay cleared", slain.none { it.alive })
  }

  @Test fun resetRegionNeedsAWaystoneAndAnOpenRegion() {
    val g = plainEngine(hero())
    // Session 18: the compact square puts the spawn within reach of the stone, so step over to Bramwell's counter.
    g.placeHero(g.world.quartermaster + Vec2(0f, 0.9f))
    assertFalse("by Bramwell's counter, not the stone", g.resetRegion(HuntRegion.BRIAR_HOLLOW))
    g.walk(g.world.waystoneArrival(Waystone.OAKHAVEN))
    assertFalse("the crypts are still thorn-sealed", g.resetRegion(HuntRegion.SUNKEN_ABBEY))
    assertFalse(g.regionUnlocked(HuntRegion.HIGHROAD))
    val rat = g.enemies.first { !it.minion && !it.type.isBoss && g.world.zoneAt(it.home) == Zone.BRIAR_HOLLOW }
    g.slay(rat)
    assertTrue(g.resetRegion(HuntRegion.BRIAR_HOLLOW))
    assertTrue(rat.alive)
  }

  @Test fun resetRegionReRollsOnlyThatZonesDressing() {
    val g = plainEngine(veteranHero())
    g.walk(g.world.waystoneArrival(Waystone.OAKHAVEN))
    val cryptSite = g.world.dressing.eliteSites.getValue(Zone.SUNKEN_CRYPTS)
    val cryptCrates = g.world.breakables.filter { it.zone == Zone.SUNKEN_CRYPTS }.map { it.pos }
    val sites = mutableSetOf<Vec2>()
    repeat(3) {
      assertTrue(g.resetRegion(HuntRegion.BRIAR_HOLLOW))
      sites += g.world.dressing.eliteSites.getValue(Zone.BRIAR_HOLLOW)
      assertEquals(World.WILD_CHESTS, g.world.chests.count { g.world.zoneAt(it) == Zone.BRIAR_HOLLOW })
      assertTrue("crate ids stay list indices", g.world.breakables.withIndex().all { (i, b) -> b.id == i })
    }
    assertTrue("the Briar's elite camp moves", sites.size > 1)
    assertEquals(cryptSite, g.world.dressing.eliteSites.getValue(Zone.SUNKEN_CRYPTS))
    assertEquals(cryptCrates, g.world.breakables.filter { it.zone == Zone.SUNKEN_CRYPTS }.map { it.pos })
  }
}
