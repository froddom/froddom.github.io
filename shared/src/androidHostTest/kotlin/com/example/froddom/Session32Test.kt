package com.example.froddom

import com.example.froddom.audio.SfxSynth
import com.example.froddom.audio.SoundEngine
import com.example.froddom.audio.SoundOutput
import com.example.froddom.data.HeroRepository
import com.example.froddom.data.SaveStore
import com.example.froddom.domain.GameSettings
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.LootFilter
import com.example.froddom.domain.MinRarity
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.SaveSlots
import com.example.froddom.domain.StoryAct
import com.example.froddom.domain.Waystone
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.FloatKind
import com.example.froddom.engine.FloatingText
import com.example.froddom.engine.Fx
import com.example.froddom.engine.FxKind
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Haptic
import com.example.froddom.engine.Hit
import com.example.froddom.engine.ObstacleKind
import com.example.froddom.engine.ScreenShake
import com.example.froddom.engine.SoundCue
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.Wayside
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import com.example.froddom.ui.GameViewModel
import com.example.froddom.ui.SpriteId
import com.example.froddom.ui.SpriteManifest
import com.example.froddom.ui.automapTitle
import com.example.froddom.ui.pillarSprite
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 32: pillars and braziers, honest waystone steps, Quest I–IV labels, sound, haptics, directional shake and callouts. */
class Session32Test {
  private class MapStore(val map: MutableMap<String, String> = mutableMapOf()) : SaveStore {
    override suspend fun readAll(): Map<String, String> = map.toMap()
    override suspend fun update(transform: (Map<String, String>) -> Map<String, String?>) =
      transform(map.toMap()).forEach { (k, v) -> if (v == null) map.remove(k) else map[k] = v }
  }

  private class Recorder : SoundOutput {
    val played = mutableListOf<SoundCue>()
    val buzzed = mutableListOf<Haptic>()
    var silenced = 0
    var woken = 0
    override fun play(cue: SoundCue, volume: Float, rate: Float) { played += cue }
    override fun buzz(haptic: Haptic) { buzzed += haptic }
    override fun silence() { silenced++ }
    override fun wake() { woken++ }
  }

  private fun engine(c: HeroClass = HeroClass.PALADIN) =
    GameEngine(HeroState(HeroProfile.create("Tester", c)), seed = 5, championOdds = ChampionOdds.NONE)

  // ---- 1. props ----

  @Test fun theNewPropsAreShippedAtTheirSizes() {
    for ((id, px) in listOf(SpriteId.PILLAR_ABBEY to 160, SpriteId.PILLAR_RUINED to 144, SpriteId.BRAZIER to 128, SpriteId.PILLAR_FOUNDRY to 160)) {
      val m = SpriteManifest.frames.getValue(id.base)
      assertEquals(id.base, px, maxOf(m.width, m.height))
    }
  }

  @Test fun theCoppermillHasIronColumnsAndTheRuinsAMixOfWholeAndBroken() {
    val w = World(7)
    val columns = setOf(ObstacleKind.PILLAR, ObstacleKind.BROKEN_COLUMN, ObstacleKind.BRASS_PILLAR)
    val byZone = w.obstacles.filter { it.kind in columns }.groupBy { w.zoneAt(it.pos) }.mapValues { (_, os) -> os.map { pillarSprite(it) } }
    assertEquals(setOf(SpriteId.PILLAR_FOUNDRY), byZone.getValue(Zone.COPPERMILL_FOUNDRY).toSet())
    for (z in listOf(Zone.SUNKEN_CRYPTS, Zone.KINGS_HIGHROAD)) {
      assertEquals("$z", setOf(SpriteId.PILLAR_ABBEY, SpriteId.PILLAR_RUINED), byZone.getValue(z).toSet())
    }
    assertTrue(byZone.filterKeys { it != Zone.COPPERMILL_FOUNDRY }.values.flatten().none { it == SpriteId.PILLAR_FOUNDRY })
  }

  @Test fun braziersStandOnTheFloorAgainstAWallAndClearOfDoors() {
    val w = World(7)
    assertTrue(w.torches.isNotEmpty())
    for (t in w.torches) {
      val feet = w.brazierFeet(t)
      assertTrue("behind $t is wall", w.isSolidTile(t.x.toInt(), t.y.toInt()))
      assertFalse("$feet is floor", w.isSolidTile(feet.x.toInt(), feet.y.toInt()))
      assertTrue("no door at $feet", w.fixedNpcs.none { it.pos.dist(t) < 1.9f })
    }
  }

  // ---- 2. waystone daises ----

  @Test fun aStepIsOnlyLaidWhereItReachesARoadYouCanSee() {
    var laid = 0
    for (seed in 1..40) {
      val w = World(seed)
      w.waysides.forEachIndexed { i, side ->
        val step = w.waysideSteps[i]
        when (val z = w.zoneAt(side.stone)) {
          Zone.SUNKEN_CRYPTS, Zone.COPPERMILL_FOUNDRY, Zone.KINGS_HIGHROAD -> assertNull("$z: a closed dais, no step", step)
          else -> if (step != null) {
            laid++
            assertTrue("$z seed $seed: past the kerb", step.dist(side.stone) >= Wayside.RADIUS)
            assertTrue("$z seed $seed: short", step.dist(side.stone) <= Wayside.RADIUS + Wayside.MAX_STEP)
            val middle = w.paths.flatMap { p -> p.zipWithNext().flatMap { (a, b) -> (0..8).map { a + (b - a) * (it / 8f) } } }.minBy { it.dist(step) }
            assertTrue("$z seed $seed: it ends on the dirt", middle.dist(step) < Wayside.DIRT_HALF * com.example.froddom.engine.WildPaths.width(middle))
          }
        }
      }
    }
    assertTrue("the Hollow's stones are joined to their trails ($laid of 40)", laid >= 38)
  }

  // ---- 3. Quest I–IV ----

  @Test fun regionsAreQuestsAndOnlyTheCampaignIsAnAct() {
    assertEquals(listOf("Quest I", "Quest II", "Quest III", "Quest IV"), StoryAct.entries.map { it.numeral })
    for (a in StoryAct.entries) {
      assertEquals("${a.numeral} — ${a.title}", a.heading)
      assertFalse(a.heading.contains("Act "))
      assertEquals("${StoryAct.MARCH} · ${a.heading}", a.fullHeading)
    }
    assertEquals("Quest I · Briar Hollow", automapTitle(Zone.BRIAR_HOLLOW))
    assertEquals("Quest II · Sunken Abbey Crypts", automapTitle(Zone.SUNKEN_CRYPTS))
    assertEquals("Quest III · The Coppermill Foundry", automapTitle(Zone.COPPERMILL_FOUNDRY))
    assertTrue(automapTitle(Zone.KINGS_HIGHROAD).startsWith("Quest IV · "))
    assertEquals("Quest II", Waystone.quest(Waystone.SUNKEN_ABBEY))
  }

  @Test fun noStringOnScreenCallsARegionAnAct() {
    val root = listOf("src", "shared/src").map(::File).first { File(it, "commonMain").isDirectory }
    val label = Regex("""\bAct (IV|I{1,3}|[1-4])\b""")
    val strings = Regex(""""(?:[^"\\]|\\.)*"""")
    val found = listOf("commonMain", "webMain", "androidMain").flatMap { File(root, it).walk().filter { f -> f.extension == "kt" || f.extension == "html" } }
      .flatMap { f -> f.readLines().map { it.trim() }.filterNot { it.startsWith("*") || it.startsWith("/") }.map { it.substringBefore(" // ") }.flatMap { l -> strings.findAll(l).map { it.value } } }
      .filter { label.containsMatchIn(it) }
    // Session 45: Act II (the Glow-Root Depths) is a real second Act; its numeral is spelled out once, in Act2State.
    // Session 49: the Act tabs and the Elder's two buttons name the Acts themselves, never a region.
    val acts = setOf("\"${com.example.froddom.domain.ActTab.ACT_I.label}\"", "\"${com.example.froddom.domain.ElderStep.GO}\"", "\"${com.example.froddom.domain.ElderStep.STAY}\"",
      "\"${com.example.froddom.domain.Act3State.ACT_NUMERAL}\"", "\"${com.example.froddom.domain.Act4State.ACT_NUMERAL}\"") // Sessions 60 and 69: as Act II's, spelled out once
    assertEquals(listOf("\"${StoryAct.MARCH}\"", "\"${com.example.froddom.domain.Act2State.ACT_NUMERAL}\""), found.filterNot { it in acts })
  }

  // ---- 4. sound & haptics ----

  @Test fun everySoundIsSynthesizedCleanAndAlwaysTheSame() {
    for (cue in SoundCue.entries) {
      val s = SfxSynth.render(cue)
      assertTrue("$cue lasts 25 ms to 2.5 s", s.size in SfxSynth.RATE / 40..SfxSynth.RATE * 5 / 2) // Session 40: short foley grains
      assertTrue("$cue is finite", s.all { it.isFinite() })
      assertEquals("$cue is mastered", SfxSynth.PEAK, s.maxOf { abs(it) }, 0.02f)
      assertTrue("$cue starts and ends without a click", abs(s.first()) < 0.2f && abs(s.last()) < 0.001f)
      assertTrue("$cue is deterministic", s.contentEquals(SfxSynth.render(cue)))
    }
  }

  @Test fun theSoundEngineMutesCompletelyAndNeverStutters() {
    val out = Recorder()
    var t = 0f
    val s = SoundEngine(out) { t }
    assertTrue(s.play(SoundCue.CRIT))
    assertEquals(listOf(Haptic.TICK), out.buzzed)
    assertFalse("the same thud in the same instant", s.play(SoundCue.CRIT))
    assertTrue("another sound is fine", s.play(SoundCue.HIT))
    t += 1f
    assertTrue(s.play(SoundCue.CRIT))

    s.enabled = false
    assertEquals("whatever was ringing is cut off", 1, out.silenced)
    val before = out.played.size to out.buzzed.size
    for (cue in SoundCue.entries) { t += 5f; assertFalse(s.play(cue)) }
    assertEquals("muted: no sound and no buzz gets through", before, out.played.size to out.buzzed.size)

    s.enabled = true
    assertEquals(1, out.woken)
    assertTrue(s.play(SoundCue.LEVEL_UP))
  }

  @Test fun hapticsMarkOnlyTheBigMoments() = assertEquals(
    setOf(SoundCue.CRIT, SoundCue.SPLINTER, SoundCue.BOSS_DOWN, SoundCue.LEVEL_UP, SoundCue.CHASE_DROP), SoundCue.entries.filter { it.haptic != null }.toSet(),
  )

  @Test fun playCallsForItsSounds() {
    val g = engine()
    fun heard(): Set<SoundCue> = g.cues.toSet().also { g.cues.clear() }
    heard()
    g.breakOpen(g.world.breakables.first { !it.broken })
    assertTrue(SoundCue.SPLINTER in heard())
    val foe = g.enemies.first { it.type == EnemyType.BRIAR_BOAR }
    g.damageEnemy(foe, Hit(1f, false), lifeOnHit = false)
    assertEquals(setOf(SoundCue.HIT), heard())
    g.damageEnemy(foe, Hit(1f, true), lifeOnHit = false)
    assertEquals(setOf(SoundCue.CRIT), heard())
    g.damageEnemy(foe, Hit(1f, false), lifeOnHit = false, venom = true)
    assertEquals("poison is silent", emptySet<SoundCue>(), heard())
    g.dropItem(com.example.froddom.domain.LootGenerator(kotlin.random.Random(1)).roll(itemLevel = 5, minRarity = Rarity.RARE), g.pos)
    assertEquals(setOf(SoundCue.LOOT), heard())
    g.hurtHero(40f, null)
    heard()
    assertTrue(g.drinkFlask())
    assertEquals(setOf(SoundCue.GULP), heard())
    g.damageEnemy(g.enemies.first { it.type == EnemyType.GRIMFANG }, Hit(1e6f, false), lifeOnHit = false)
    assertTrue(SoundCue.BOSS_DOWN in heard())
  }

  @Test fun gearTheLootFilterHidesDoesNotChime() {
    val g = engine()
    val rare = com.example.froddom.domain.LootGenerator(kotlin.random.Random(1)).roll(itemLevel = 5, minRarity = Rarity.RARE)
    g.setLootFilter(LootFilter(minItemLevel = 30))
    g.cues.clear()
    g.dropItem(rare.copy(rarity = Rarity.RARE), g.pos)
    assertFalse(SoundCue.LOOT in g.cues)
    assertEquals(MinRarity.ALL, LootFilter().minRarity)
  }

  // ---- persistence of both switches ----

  @Test fun settingsDefaultToOnAndSurviveARoundTrip() {
    for (bad in listOf(null, "", "nonsense", "sfx:,shake", "sfx:maybe")) assertEquals("$bad", GameSettings(), GameSettings.decode(bad))
    for (a in listOf(true, false)) for (b in listOf(true, false)) GameSettings(a, b).let { assertEquals(it, GameSettings.decode(it.encode())) }
  }

  @Test fun settingsAreStoredBesideTheHeroesAndTouchNothingElse() = runBlocking {
    val store = MapStore(mutableMapOf(SaveSlots.STASH_KEY to "stash1"))
    val repo = HeroRepository(store)
    assertEquals("both on by default", GameSettings(), repo.load().settings)
    repo.saveSettings(GameSettings(sound = false, screenShake = false))
    assertEquals(GameSettings(sound = false, screenShake = false), HeroRepository(store).load().settings)
    assertEquals("stash1", store.map[SaveSlots.STASH_KEY])
    assertTrue(GameSettings.KEY !in (0 until SaveSlots.COUNT).map { SaveSlots.slotKey(it) })
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  @Test fun theSwitchesInThePauseMenuAreSavedAndMuteTheEngine() {
    Dispatchers.setMain(UnconfinedTestDispatcher())
    try {
      val store = MapStore()
      val sound = SoundEngine(Recorder())
      val vm = GameViewModel(HeroRepository(store), sound)
      assertTrue(vm.settings.sound && vm.settings.screenShake && sound.enabled)
      vm.setSound(false)
      vm.setScreenShake(false)
      assertFalse(sound.enabled)
      assertEquals("sfx:off,shake:off,vol:80", store.map[GameSettings.KEY])
      // The next launch.
      val again = SoundEngine(Recorder())
      val vm2 = GameViewModel(HeroRepository(store), again)
      assertFalse(vm2.settings.sound || vm2.settings.screenShake || again.enabled)
      vm2.setSound(true)
      assertTrue(again.enabled)
      assertEquals("sfx:on,shake:off,vol:80", store.map[GameSettings.KEY])
    } finally {
      Dispatchers.resetMain()
    }
  }

  // ---- 5. shake & callouts ----

  @Test fun theCameraKicksAlongTheBlowAndStaysStillWhenSwitchedOff() {
    val here = Vec2(10f, 10f)
    val crit = FloatingText("9!", here, FloatKind.CRIT, angle = 0f)
    val slam = Fx(FxKind.BOSS_SLAM, Vec2(10f, 7f), 0f, 3.2f, 0.5f)
    val level = Fx(FxKind.LEVEL_UP, here, 0f, 2f, 1.2f)
    fun now(fx: List<Fx>, f: List<FloatingText>, on: Boolean = true, time: Float = 0f) = ScreenShake.current(on, time, here, fx, f)
    now(emptyList(), listOf(crit)).let { assertTrue("east, with the blow: $it", it.x > 0.04f && abs(it.y) < it.x) }
    now(listOf(slam), emptyList()).let { assertTrue("south, away from the slam: $it", it.y > 0.05f && abs(it.x) < it.y) }
    now(listOf(level), emptyList()).let { assertTrue("up, on a level: $it", it.y < -0.05f) }
    assertEquals(Vec2.ZERO, now(emptyList(), emptyList()))
    for (i in 0 until 60) {
      listOf(slam, level).forEach { it.age = i / 60f }
      crit.age = i / 60f
      val all = now(listOf(slam, level), listOf(crit), time = i / 60f)
      assertTrue("bounded", all.length <= ScreenShake.MAX_TILES + 1e-5f)
      assertEquals("off is off", Vec2.ZERO, now(listOf(slam, level), listOf(crit), on = false, time = i / 60f))
    }
    assertEquals("and it dies away", Vec2.ZERO, now(listOf(slam, level), listOf(crit)))
  }

  @Test fun aCalloutPopsArcsFadesAndIsGone() {
    val at = Vec2(5f, 5f)
    val f = FloatingText("CRIT!", at, FloatKind.CALLOUT, 0.8f, drift = 0.4f)
    assertTrue("it starts where the blow landed", f.pos.dist(at) < 0.02f)
    assertTrue("oversized", f.scale > 1.5f)
    assertEquals(1f, f.alpha, 0f)
    var last = f.alpha
    var top = at.y
    var before = f.pos
    while (!f.done) {
      f.age += 1 / 60f
      assertTrue("smooth", f.pos.dist(before) < 0.12f)
      assertTrue("never brightens again", f.alpha <= last + 1e-6f)
      last = f.alpha
      before = f.pos
      top = minOf(top, f.pos.y)
    }
    assertEquals(0f, f.alpha, 1e-4f)
    assertEquals(1f, f.scale, 0f)
    assertTrue("tossed up ...", at.y - top > 0.9f)
    assertTrue("... and over", f.pos.y > top + 0.2f && f.pos.x > at.x + 0.39f)
    val xp = FloatingText("+5 XP", at, FloatKind.XP, 1.3f).also { it.age = 1.3f }
    assertEquals("XP just rises", at.y - FloatingText.RISE, xp.pos.y, 1e-4f)
  }

  @Test fun theFightCallsOutCritsDodgesAndBlocksOnce() {
    val g = engine()
    val foe = g.enemies.first { it.type == EnemyType.BRIAR_BOAR }
    repeat(3) { g.damageEnemy(foe, Hit(1f, true), lifeOnHit = false) }
    assertEquals("one shout for the flurry", 1, g.floats.count { it.text == "CRIT!" })
    assertEquals("every number still shows", 3, g.floats.count { it.kind == FloatKind.CRIT })
    assertTrue(g.floats.filter { it.kind == FloatKind.CRIT }.all { !it.angle.isNaN() && abs(it.angle) <= PI.toFloat() + 1e-3f })
    g.placeHero(g.world.spawns.first().pos)
    g.useSkill(com.example.froddom.domain.SkillSlot.DASH)
    repeat(4) { g.hurtHero(5f, null) }
    assertEquals(1, g.floats.count { it.text == "DODGE" && it.kind == FloatKind.DODGE })
    repeat(200) { g.update(1 / 60f, Vec2.ZERO, false) }
    assertTrue("they are cleared away", g.floats.none { it.text == "CRIT!" || it.text == "DODGE" })
  }

  @Test fun levellingUpIsAnnouncedOverTheHero() {
    val g = engine()
    g.damageEnemy(g.enemies.first { it.type == EnemyType.GRIMFANG }, Hit(1e6f, false), lifeOnHit = false)
    assertTrue(g.hero.level > 1)
    val f = g.floats.firstOrNull { it.kind == FloatKind.LEVEL }
    assertNotNull(f)
    assertEquals("LEVEL UP!", f!!.text)
    assertTrue(g.floats.any { it.kind == FloatKind.XP && it.text.startsWith("+") && it.text.endsWith("XP") })
    assertTrue(SoundCue.LEVEL_UP in g.cues)
  }
}
