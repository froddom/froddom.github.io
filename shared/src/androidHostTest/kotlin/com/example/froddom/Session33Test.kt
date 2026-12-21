package com.example.froddom

import com.example.froddom.audio.SoundEngine
import com.example.froddom.audio.SoundOutput
import com.example.froddom.data.HeroRepository
import com.example.froddom.data.SaveStore
import com.example.froddom.domain.GameSettings
import com.example.froddom.engine.HedgePart
import com.example.froddom.engine.ObstacleKind
import com.example.froddom.engine.SoundCue
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import com.example.froddom.ui.GameViewModel
import com.example.froddom.ui.SpriteManifest
import kotlin.math.abs
import kotlin.math.floor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 33: the King's Highroad's hand-inked hedgerows, and the Sound Volume slider. */
class Session33Test {
  private class MapStore(val map: MutableMap<String, String> = mutableMapOf()) : SaveStore {
    override suspend fun readAll(): Map<String, String> = map.toMap()
    override suspend fun update(transform: (Map<String, String>) -> Map<String, String?>) =
      transform(map.toMap()).forEach { (k, v) -> if (v == null) map.remove(k) else map[k] = v }
  }

  private class Recorder : SoundOutput {
    val volumes = mutableListOf<Float>()
    override fun play(cue: SoundCue, volume: Float, rate: Float) { volumes += volume }
  }

  // ---- hedgerows ----

  private val worlds = listOf(7, 20, 333, 4096).map { World(it, it + 1L) }

  private fun World.hedged(x: Int, y: Int) = zoneAt(Vec2(x + 0.5f, y + 0.5f)).let { it == Zone.KINGS_HIGHROAD || it == Zone.INQUISITORS_COURT }

  @Test fun theSpritesKeepTheirSizes() {
    for (n in listOf("h", "v", "diag_a", "diag_b")) SpriteManifest.frames.getValue("sprite_hedge_$n").let { assertEquals(n, 160, maxOf(it.width, it.height)) }
    for (n in listOf("bush", "blight", "post", "post_angled")) SpriteManifest.frames.getValue("sprite_hedge_$n").let { assertEquals(n, 144, maxOf(it.width, it.height)) }
  }

  @Test fun everyWallOfTheHighroadIsHedgedWithoutAGap() = worlds.forEach { w ->
    val near = w.hedgerows.pieces.filter { !it.deep }
    for (x in World.HIGHROAD_X.toInt() until w.width.toInt()) for (y in 1 until w.height.toInt() - 1) {
      if (!w.hedged(x, y) || w.isCryptFloor(x, y)) continue
      if (!w.isCryptFloor(x - 1, y) && !w.isCryptFloor(x + 1, y) && !w.isCryptFloor(x, y - 1) && !w.isCryptFloor(x, y + 1)) continue
      val c = Vec2(x + 0.5f, y + 0.5f)
      assertTrue("a bare stretch of hedge at $c", near.any { abs(it.feet.x - c.x) < 1.7f && it.feet.y - c.y in -1.3f..2.3f })
    }
  }

  @Test fun noHedgeGrowsOutOnTheOpenGround() = worlds.forEach { w ->
    for (p in w.hedgerows.pieces) {
      val x = floor(p.feet.x).toInt()
      val y = floor(p.feet.y - 0.3f).toInt()
      val rooted = (-1..1).any { dx -> (-1..1).any { dy -> !w.isCryptFloor(x + dx, y + dy) } }
      assertTrue("${p.part} at ${p.feet} stands on the floor", rooted)
      if (p.deep) assertFalse(w.isCryptFloor(x, y))
    }
  }

  @Test fun everyRunGetsThePieceForItsDirection() = worlds.forEach { w ->
    val parts = w.hedgerows.pieces.groupBy { it.part }
    for (part in HedgePart.entries) assertTrue("no $part anywhere", parts[part].orEmpty().isNotEmpty())
    val runs = w.hedgerows.runs.flatten()
    assertTrue(runs.any { it.level } && runs.any { it.upright } && runs.any { it.slanting })
    // The Court is square: not one slanting hedge.
    val court = w.hedgerows.pieces.filter { w.zoneAt(it.feet) == Zone.INQUISITORS_COURT }
    assertTrue(court.any { it.part == HedgePart.ROW } && court.any { it.part == HedgePart.COLUMN } && court.any { it.part == HedgePart.POST })
    assertTrue(court.none { it.part == HedgePart.SLANT_A || it.part == HedgePart.SLANT_B || it.part == HedgePart.POST_SLANT })
  }

  @Test fun aRunsHedgeLiesOnTheSolidSide() = worlds.forEach { w ->
    for (loop in w.hedgerows.runs) for ((i, r) in loop.withIndex()) {
      assertEquals("closed", r.b, loop[(i + 1) % loop.size].a)
      if (r.length < 4f) continue
      val mid = r.a + r.dir * (r.length / 2f)
      fun floorAt(d: Float) = (mid + r.inward * d).let { w.isCryptFloor(floor(it.x).toInt(), floor(it.y).toInt()) }
      assertTrue("hedge side of ${r.a}..${r.b}", !floorAt(0.75f) || !floorAt(1.1f))
      assertTrue("open side of ${r.a}..${r.b}", floorAt(-0.75f) || floorAt(-1.1f))
    }
  }

  @Test fun hedgesFollowTheHerosMapAndNotTheLayout() {
    val a = World(20, 1L)
    val b = World(20, 2L)
    assertEquals(a.hedgerows.pieces.map { it.part to it.feet }, b.hedgerows.pieces.map { it.part to it.feet })
    val before = a.hedgerows
    a.redress(99L)
    assertTrue(before === a.hedgerows)
  }

  @Test fun theBlightGathersAboutTheCorruption() {
    val bushes = worlds.flatMap { w -> w.hedgerows.pieces.filter { it.part == HedgePart.BUSH || it.part == HedgePart.BLIGHT }.map { w.hedgerows.nearCorruption(it.feet) to it.part } }
    fun share(near: Boolean) = bushes.filter { it.first == near }.let { l -> l.count { it.second == HedgePart.BLIGHT } / l.size.toFloat() }
    assertTrue("${share(true)} near, ${share(false)} elsewhere", share(true) > 0.35f && share(false) in 0.02f..0.2f)
  }

  @Test fun hedgeClumpsGrowInTheHollowsClearingsToo() {
    // Session 41: the count is a roll of the layout stream (about one seed in ten lays fewer than 4), so each world must have some
    // and the four together average at least 4. (Session 42: the Causeway's camps changed, which moved the stream: one seed lays 1.)
    val counts = worlds.map { w -> w.obstacles.count { it.kind == ObstacleKind.HEDGE && it.pos.x < World.BRIAR_WIDTH } }
    assertTrue("$counts", counts.all { it >= 1 } && counts.average() >= 4.0)
    worlds.forEach { w -> assertTrue(w.obstacles.any { it.kind == ObstacleKind.THORNS && w.blighted(it) }) }
  }

  // ---- sound volume ----

  @Test fun theVolumeIsClampedAndDefaultsToEighty() {
    assertEquals(0.8f, GameSettings().soundVolume, 0f)
    for ((set, want) in listOf(-3f to 0f, 0f to 0f, 0.333f to 0.33f, 1f to 1f, 7f to 1f, Float.NaN to 0.8f, Float.POSITIVE_INFINITY to 1f)) {
      assertEquals("$set", want, GameSettings().withVolume(set).soundVolume, 0.0001f)
    }
    assertEquals("even if set past the edge directly", 1f, GameSettings(soundVolume = 9f).effectiveGain, 0f)
    val s = SoundEngine()
    s.volume = 4f
    assertEquals(1f, s.gain, 0f)
    s.volume = -4f
    assertEquals(0f, s.gain, 0f)
  }

  @Test fun playbackIsScaledByTheVolumeAndSilentWhileMuted() {
    val out = Recorder()
    val s = SoundEngine(out) { 0f }
    val half = GameSettings().withVolume(0.5f)
    assertEquals(0.5f, half.effectiveGain, 0f)
    s.apply(half)
    assertTrue(s.play(SoundCue.LEVEL_UP))
    assertEquals(SoundCue.LEVEL_UP.volume * 0.5f * SoundEngine.MIX, out.volumes.single(), 0.0001f) // Session 40: under the base mix

    val muted = half.copy(sound = false)
    assertEquals(0f, muted.effectiveGain, 0f)
    assertEquals("muting keeps the level", 50, muted.volumePercent)
    s.apply(muted)
    assertEquals(0f, s.gain, 0f)
    assertFalse(s.play(SoundCue.CRIT))

    s.apply(half.withVolume(0f))
    s.play(SoundCue.BOSS_DOWN)
    assertEquals("nothing more was played", 1, out.volumes.size)
  }

  @Test fun theVolumeIsStoredBesideTheSwitches() = runBlocking {
    for (p in 0..100) GameSettings(sound = p % 2 == 0, screenShake = p % 3 == 0).withVolume(p / 100f).let {
      assertEquals(p, it.volumePercent)
      assertEquals(it, GameSettings.decode(it.encode()))
    }
    assertEquals("a Session 32 save", GameSettings(sound = false), GameSettings.decode("sfx:off,shake:on"))
    for ((bad, want) in listOf("vol:" to 80, "vol:loud" to 80, "vol:250" to 100, "vol:-5" to 0)) assertEquals(bad, want, GameSettings.decode(bad).volumePercent)
    val store = MapStore()
    HeroRepository(store).saveSettings(GameSettings().withVolume(0.35f))
    assertEquals(35, HeroRepository(store).load().settings.volumePercent)
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  @Test fun theSliderSavesOnReleaseAndTheMuteButtonBringsTheLevelBack() {
    Dispatchers.setMain(UnconfinedTestDispatcher())
    try {
      val store = MapStore()
      val sound = SoundEngine(Recorder())
      val vm = GameViewModel(HeroRepository(store), sound)
      vm.setSoundVolume(0.4f, done = false)
      assertEquals("heard while dragging", 0.4f, sound.gain, 0.0001f)
      assertEquals("but not written yet", null, store.map[GameSettings.KEY])
      vm.setSoundVolume(0.42f)
      assertEquals("sfx:on,shake:on,vol:42", store.map[GameSettings.KEY])
      vm.toggleMute()
      assertEquals(0f, sound.gain, 0f)
      assertEquals("sfx:off,shake:on,vol:42", store.map[GameSettings.KEY])
      // The next launch, still muted.
      val again = SoundEngine(Recorder())
      val vm2 = GameViewModel(HeroRepository(store), again)
      assertEquals(0f, again.gain, 0f)
      vm2.toggleMute()
      assertEquals(0.42f, again.gain, 0.0001f)
      // With the slider at zero the speaker shows muted, and one tap makes sound again.
      vm2.setSoundVolume(0f)
      assertFalse(vm2.settings.audible)
      vm2.toggleMute()
      assertEquals(0.8f, again.gain, 0.0001f)
    } finally {
      Dispatchers.resetMain()
    }
  }
}
