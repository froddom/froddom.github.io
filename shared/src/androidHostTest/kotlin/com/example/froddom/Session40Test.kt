package com.example.froddom

import com.example.froddom.audio.SfxSynth
import com.example.froddom.audio.SoundEngine
import com.example.froddom.audio.SoundOutput
import com.example.froddom.engine.AiState
import com.example.froddom.engine.BogPool
import com.example.froddom.engine.BogPools
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.HazardKind
import com.example.froddom.engine.MonsterRank
import com.example.froddom.engine.SoundCue
import com.example.froddom.engine.TrapKind
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import com.example.froddom.ui.HazardArt
import com.example.froddom.ui.SpriteId
import com.example.froddom.ui.SpriteManifest
import java.io.File
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 40: hand-inked ground hazards, blight bog puddles, a name over every creature in a fight, and grounded foley. */
class Session40Test {
  // ---- 1. hazard sprites ----

  @Test fun eachGroundHazardWearsItsInkedSprite() {
    assertEquals(SpriteId.POOL_MOLTEN, HazardArt.of(HazardKind.SLAG_POOL))
    assertEquals(SpriteId.POOL_VOID, HazardArt.of(HazardKind.JUDGMENT_CIRCLE))
    assertEquals(SpriteId.GRATE_EMBER, HazardArt.of(TrapKind.FIRE_JET))
    assertEquals(SpriteId.POOL_MOLTEN, HazardArt.SLAG_DRESSING)
    assertEquals(SpriteId.POOL_BLIGHT, HazardArt.BOG)
    // The telegraphs that are rings, waves or flames keep their code-drawn art (Session 41 inked the spike grates).
    for (k in listOf(HazardKind.BONE_RING, HazardKind.SCRAP_RING, HazardKind.VOID_WAVE, HazardKind.FLAME_TRAIL, HazardKind.MOLTEN_NOVA, HazardKind.ARCANE_ORB)) {
      assertNull("$k", HazardArt.of(k))
    }
    assertEquals(SpriteId.TRAP_SPIKES_RETRACTED, HazardArt.of(TrapKind.SPIKES))
  }

  @Test fun theFourHazardSpritesAreSlicedWithTheirManifestEntries() {
    val drawable = projectFile("shared/src/commonMain/composeResources/drawable")
    val ids = listOf(SpriteId.POOL_MOLTEN, SpriteId.GRATE_EMBER, SpriteId.POOL_BLIGHT, SpriteId.POOL_VOID)
    assertEquals(listOf("sprite_pool_molten", "sprite_grate_ember", "sprite_pool_blight", "sprite_pool_void"), ids.map { it.base })
    for (id in ids) {
      assertTrue(id.single)
      val meta = SpriteManifest.frames[id.base] ?: error("$id is not in the manifest")
      assertEquals("$id is 160 px across", 160, maxOf(meta.width, meta.height))
      assertTrue("$id lies flat: wider than it is deep", meta.width > meta.height)
      assertTrue("$id is anchored mid-footprint", meta.anchorY in meta.height * 0.4f..meta.height * 0.65f)
      assertTrue("$id ships as WebP", File(drawable, "${id.base}.webp").isFile)
    }
    assertTrue(projectFile("raw_sprites/hazard_pools.png").isFile)
  }

  // ---- 2. blight bog puddles ----

  private fun pools(w: World): List<BogPool> = buildList { BogPools.forEach(w, 0f, 0f, w.width, w.height) { add(it) } }

  @Test fun bogPuddlesLieOnOpenGroundInTheHollowTheFenAndTheAbbeyOnly() {
    val zones = mutableSetOf<Zone>()
    for (seed in 1..12) {
      val w = World(seed)
      val all = pools(w)
      assertEquals("seed $seed: the same every time", all, pools(w))
      for (p in all) {
        val zone = w.zoneAt(p.pos)
        zones += zone
        assertTrue("seed $seed: $zone", BogPools.lieIn(zone))
        assertTrue(p.radius in BogPools.MIN_RADIUS..BogPools.MAX_RADIUS)
        val ix = floor(p.pos.x).toInt()
        val iy = floor(p.pos.y).toInt()
        assertFalse("seed $seed: ${p.pos} in a wall or thicket", w.isSolidTile(ix, iy))
        assertEquals("seed $seed: ${p.pos} on a road", 0, w.roadAt(ix, iy))
        assertTrue("seed $seed: ${p.pos} under a trunk or rock", w.obstacles.none { it.pos.dist(p.pos) < p.radius + it.radius })
        assertTrue("seed $seed: ${p.pos} by an NPC", w.npcs.none { it.pos.dist(p.pos) < p.radius + 1f })
        assertFalse("seed $seed: in Oakhaven", w.inHubYard(p.pos))
      }
    }
    assertEquals(setOf(Zone.BRIAR_HOLLOW, Zone.ABBEY_CAUSEWAY, Zone.SUNKEN_CRYPTS), zones)
  }

  @Test fun bogPuddlesAreScenery() {
    // Nothing about them is stored or rolled: the engine's hazards and the world's own lists know nothing of them.
    val g = GameEngine(endgameHero(10), World(3), seed = 3, championOdds = ChampionOdds.NONE)
    val p = pools(g.world).first { g.world.zoneAt(it.pos) == Zone.BRIAR_HOLLOW }
    g.placeHero(p.pos)
    // Nobody about but the hero and the puddle.
    for (e in g.enemies) if (e.pos.dist(p.pos) < 30f) { e.hp = 0f; e.state = AiState.DEAD }
    val hp = g.hp
    repeat(120) { g.update(1f / 60f, Vec2.ZERO, false) }
    assertTrue("standing in one hurts nobody", g.hp >= hp)
    assertTrue(g.hazards.none { it.pos.dist(p.pos) < 0.1f })
  }

  // ---- 3. a name over every creature in a fight ----

  @Test fun aPlainCreatureShowsItsNameWheneverItsHealthBarShows() {
    val rat = Enemy(1, EnemyType.BRIAR_RAT, Vec2.ZERO)
    assertFalse("unhurt, no bar and no label", rat.showsHealthBar || rat.showsNameLabel)
    rat.hp -= 1f
    assertTrue("wounded: its bar and its name", rat.showsHealthBar && rat.showsNameLabel)
    assertFalse("but no champion plate", rat.showsNameTag)
    assertEquals(EnemyType.BRIAR_RAT.displayName, rat.displayName)
    rat.hp = 0f
    rat.state = AiState.DEAD
    assertFalse("the dead are nameless again", rat.showsNameLabel)

    // Champions, Wardens and Wanderers keep their own plate (never both).
    val magic = Enemy(2, EnemyType.HEDGE_KNIGHT, Vec2.ZERO).also { it.promote(MonsterRank.MAGIC) }
    val warden = Enemy(3, EnemyType.BRIARMAW_WARDEN, Vec2.ZERO)
    val mole = Enemy(4, EnemyType.GILDED_NIFFLER_MOLE, Vec2.ZERO)
    for (e in listOf(magic, warden, mole)) {
      e.hp -= 1f
      assertTrue(e.displayName, e.showsNameTag && e.showsHealthBar && !e.showsNameLabel)
    }
    // Bosses use the HUD's boss bar.
    val boss = Enemy(5, EnemyType.GRIMFANG, Vec2.ZERO).also { it.hp -= 1f }
    assertFalse(boss.showsHealthBar || boss.showsNameLabel)
  }

  @Test fun everyWoundedCommonerInAnyRegionIsNamed() {
    val g = GameEngine(endgameHero(25), World(), seed = 5, championOdds = ChampionOdds.NONE)
    val commons = g.enemies.filter { it.alive && !it.type.isBoss && !it.isChampion && !it.type.alwaysNamed && !it.isWanderer }
    assertTrue(commons.size > 50)
    for (e in commons) {
      e.hp -= 1f
      assertTrue(e.type.name, e.showsNameLabel && e.displayName.isNotBlank())
    }
  }

  // ---- 4. grounded foley ----

  /** How long a take is audible: up to its last sample above 2% of full scale (s). */
  private fun audible(s: FloatArray): Float = (s.indexOfLast { abs(it) > 0.02f } + 1).toFloat() / SfxSynth.RATE

  /** How bright a take is: the RMS of its sample-to-sample change over its own RMS (a pure tone at f Hz gives 2 sin(pi f / RATE)). */
  private fun brightness(s: FloatArray): Float {
    var e = 0.0
    var d = 0.0
    for (i in 1 until s.size) { e += s[i] * s[i]; d += (s[i] - s[i - 1]).let { it * it } }
    return sqrt(d / e).toFloat()
  }

  @Test fun everyCueIsAShortDarkFoleyTexture() {
    for (cue in SoundCue.entries) {
      val s = SfxSynth.render(cue)
      val long = audible(s)
      if (cue in SfxSynth.CHIMES) continue // Session 55: the jackpot's bell is meant to ring (Session55Test)
      if (cue in SfxSynth.MOMENTS) assertTrue("$cue: a moment of a few grains, $long s", long <= 0.4f)
      else assertTrue("$cue: one grain of 25-80 ms, $long s", long in 0.025f..SfxSynth.GRAIN_MAX + 0.005f)
      // Below a 1.6 kHz tone's brightness: no chimes, whistles or bright sweeps.
      assertTrue("$cue is low-passed (${brightness(s)})", brightness(s) < 0.45f)
    }
  }

  @Test fun theWholeMixSitsLower() {
    assertEquals(0.7f, SoundEngine.MIX, 0f)
    for (cue in SoundCue.entries) assertTrue("$cue at ${cue.volume}", cue.volume <= 0.6f)
    val heard = mutableListOf<Float>()
    val s = SoundEngine(object : SoundOutput {
      override fun play(cue: SoundCue, volume: Float, rate: Float) { heard += volume }
    }) { 0f }
    assertTrue(s.play(SoundCue.BOSS_DOWN))
    assertEquals(SoundCue.BOSS_DOWN.volume * s.volume * SoundEngine.MIX, heard.single(), 0.0001f)
    assertTrue("the loudest cue at the default volume stays under a third of full scale", heard.single() < 0.34f)
  }

  private fun projectFile(path: String): File {
    var dir: File? = File("").absoluteFile
    while (dir != null && !File(dir, "raw_sprites").isDirectory) dir = dir.parentFile
    return File(dir ?: error("no project root"), path)
  }
}
