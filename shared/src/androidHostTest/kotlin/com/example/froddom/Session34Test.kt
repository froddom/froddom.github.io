package com.example.froddom

import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.RegionQuestState
import com.example.froddom.domain.RiftBiome
import com.example.froddom.domain.StoryState
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.MonsterRank
import com.example.froddom.engine.SpritePose
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import com.example.froddom.ui.CreatureArt
import com.example.froddom.ui.SpriteId
import com.example.froddom.ui.SpriteManifest
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 34: bespoke Wing Warden sprites, and elites of the Causeway and the Rifts that wear them. */
class Session34Test {
  private val drawables = listOf("src/commonMain/composeResources/drawable", "shared/src/commonMain/composeResources/drawable")
    .map(::File).first { it.isDirectory }

  private val wardens = mapOf(
    EnemyType.THORNHIDE_WARDEN to "sprite_warden_briar", EnemyType.GRAVEKNELL_WARDEN to "sprite_warden_abbey",
    EnemyType.COGSWORTH_WARDEN to "sprite_warden_foundry", EnemyType.BRIARMAW_WARDEN to "sprite_warden_highroad",
  )

  private fun crowned() = endgameHero(25).copy(
    foundryQuest = RegionQuestState(QuestStage.COMPLETE, 14, true),
    highroadQuest = RegionQuestState(QuestStage.COMPLETE, 16, true),
    story = StoryState(crownReforged = true),
  ).riftsOpen()

  @Test fun everyWingWardenWearsItsOwnSpriteInEveryPose() {
    assertEquals(EnemyType.entries.filter { it.isWarden }.toSet(), wardens.keys)
    val g = GameEngine(crowned(), World(), seed = 5, championOdds = ChampionOdds.NONE)
    for ((type, name) in wardens) {
      val e = g.enemies.single { it.type == type }
      assertTrue("$type", e.isElite)
      for (pose in SpritePose.entries) assertEquals(name, CreatureArt.of(e).sprite.frameName(pose))
      assertTrue(name, File(drawables, "$name.webp").length() > 0)
      val m = SpriteManifest.frames.getValue(name)
      assertEquals(name, 176, maxOf(m.width, m.height))
    }
    // No plain creature or boss shares them.
    val others = EnemyType.entries.filter { !it.alwaysNamed }.map { CreatureArt.of(it).sprite.base }
    assertTrue(others.none { it in wardens.values })
  }

  @Test fun aNewLookLeavesTheWardensFightingAndCountingAsTheirKin() {
    assertEquals(EnemyType.BRIAR_BOAR, EnemyType.THORNHIDE_WARDEN.art)
    assertEquals(EnemyType.ABBEY_RAT_KNIGHT, EnemyType.GRAVEKNELL_WARDEN.art)
    assertEquals(EnemyType.CLOCKWORK_SAPPER, EnemyType.COGSWORTH_WARDEN.art)
    assertEquals(EnemyType.HEDGE_KNIGHT, EnemyType.BRIARMAW_WARDEN.art)
  }

  @Test fun causewayElitesWearWardenMailButQuestRegionsKeepItForTheKeyBearer() {
    assertEquals("in her own art since Session 80", SpriteId.VESPER, CreatureArt.of(EnemyType.GATEKEEPER_VESPER).sprite)
    fun look(t: EnemyType, rank: MonsterRank) = CreatureArt.of(Enemy(1, t, Vec2.ZERO).also { it.promote(rank) }).sprite
    for (t in EnemyType.entries.filter { it.zone == Zone.ABBEY_CAUSEWAY && !it.alwaysNamed }) {
      assertEquals(SpriteId.WARDEN_BRIAR, look(t, MonsterRank.RARE))
      assertEquals(CreatureArt.of(t).sprite, look(t, MonsterRank.MAGIC))
      assertEquals(CreatureArt.of(t).sprite, look(t, MonsterRank.NORMAL))
    }
    assertEquals(SpriteId.BRISTLEBOAR, look(EnemyType.BRIAR_BOAR, MonsterRank.RARE))
    assertEquals(SpriteId.SMELTER_GOLEM, look(EnemyType.BRASS_AUTOMATON, MonsterRank.RARE))
  }

  @Test fun riftNamedRaresWearTheWardenOfTheirBiome() {
    val want = mapOf(
      RiftBiome.THORNWILD to SpriteId.WARDEN_BRIAR, RiftBiome.BONECRYPT to SpriteId.WARDEN_ABBEY,
      RiftBiome.COGFORGE to SpriteId.WARDEN_FOUNDRY, RiftBiome.BLIGHTROAD to SpriteId.WARDEN_HIGHROAD,
    )
    val seen = mutableSetOf<RiftBiome>()
    for (seed in 1L..60L) {
      if (seen.size == want.size) break
      val g = GameEngine(crowned(), World(), seed = seed)
      g.placeHero(g.world.riftStone + Vec2(0f, 1.2f))
      g.interact()
      assertTrue(g.openRift())
      val biome = g.riftRun!!.plan.biome
      for (e in g.enemies.filter { it.rift && it.alive }) {
        assertEquals(e.rank == MonsterRank.RARE, e.isElite)
        assertEquals(e.isElite, CreatureArt.of(e).sprite in want.values)
        if (e.isElite) { assertEquals(want[biome], CreatureArt.of(e).sprite); seen += biome }
      }
      assertFalse(CreatureArt.of(g.guardianType(biome)).sprite in want.values)
    }
    assertEquals(want.keys, seen)
  }

  @Test fun theHighroadsHedgeLitterNeverSpillsOverTheCauseway() {
    val w = World()
    fun litter(view: com.example.froddom.engine.Area, xs: IntRange) = xs.sumOf { x -> (0 until World.WORLD_H.toInt()).count { w.isHedgeGround(x, it, view) } }
    val west = World.CAUSEWAY_X.toInt()
    assertEquals(0, litter(w.areaAt(w.vesperHome), west - 3..west + 30)) // the view's edge column lies in Vane's Court
    val road = World.HIGHROAD_X.toInt()
    assertTrue(litter(w.areaAt(w.enemyHome(EnemyType.BRIARMAW_WARDEN)), road..road + 90) > 100)
  }

  private fun World.enemyHome(t: EnemyType) = spawnHome(spawns.indexOfFirst { it.type == t })
}
