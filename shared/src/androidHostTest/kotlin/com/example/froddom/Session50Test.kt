package com.example.froddom

import com.example.froddom.domain.Act2State
import com.example.froddom.domain.DropTier
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RegionQuestState
import com.example.froddom.domain.RiftState
import com.example.froddom.domain.Rifts
import com.example.froddom.domain.SkillSlot
import com.example.froddom.domain.StoryState
import com.example.froddom.engine.AiState
import com.example.froddom.engine.AttackKind
import com.example.froddom.engine.CavernWalls
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.Deepdelve
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hit
import com.example.froddom.engine.Telegraph
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.WallPropKind
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import com.example.froddom.ui.SpriteId
import com.example.froddom.ui.SpriteManifest
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Session 50: item levels on a right-skewed curve under each zone's and Rift Tier's ceiling, leaner early Rifts, the Rift Stone's unlock hint,
 * Pip mending between ambushes, the mine workings in the cavern walls and Krag's Geode Slam.
 */
class Session50Test {
  private val root: File = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "gradle.properties").exists() && File(it, "shared").isDirectory }

  private fun engine(h: HeroState, seed: Long = 11L) = GameEngine(h, seed = seed, championOdds = ChampionOdds.NONE, wandererChance = 0f)
  private fun GameEngine.tick(n: Int = 1, move: Vec2 = Vec2.ZERO) = repeat(n) { update(0.05f, move, false) }
  private fun GameEngine.slayIt(e: Enemy) = damageEnemy(e, Hit(1e9f, false), lifeOnHit = false)
  private fun GameEngine.quiet(vararg keep: EnemyType) =
    enemies.forEach { if (it.type !in keep) { it.hp = 0f; it.state = AiState.DEAD; it.respawnTimer = Float.POSITIVE_INFINITY } }

  private fun crowned(level: Int = 21, tier: Int = 4, vespera: Boolean = false) = endgameHero(level).copy(
    foundryQuest = RegionQuestState(QuestStage.COMPLETE, 14, true), highroadQuest = RegionQuestState(QuestStage.COMPLETE, 16, true),
    story = StoryState(crownReforged = true), rift = RiftState(highestTier = tier), act2 = Act2State(vesperaSlain = vespera), forgeShards = 100,
  ).riftsOpen(aurelion = vespera).let { it.copy(act4 = it.act4.copy(entered = true)) }

  // ============================================================== 1. The item-level curve

  private fun shares(tier: DropTier, ceiling: Int, n: Int = 40_000): Map<Int, Float> {
    val rnd = Random(5)
    return List(n) { ceiling - tier.roll(ceiling, rnd) }.groupingBy { it }.eachCount().mapValues { it.value.toFloat() / n }
  }

  @Test fun dropsRollOnARightSkewedCurveUnderTheCeiling() {
    val s = shares(DropTier.NORMAL, 22)
    assertEquals("never above the ceiling, never more than five below", setOf(0, 1, 2, 3, 4, 5), s.keys)
    assertEquals(0.05f, s.getValue(0), 0.01f)
    assertEquals(0.25f, s.getValue(1) + s.getValue(2), 0.015f)
    assertEquals(0.70f, (3..5).sumOf { s.getValue(it).toDouble() }.toFloat(), 0.015f)
    // One hump: it climbs from the ceiling to its peak at four below, then falls.
    assertTrue((0..3).all { s.getValue(it) < s.getValue(it + 1) } && s.getValue(5) < s.getValue(4))
    assertEquals("low ceilings never fall under iLvl 1", 1, (1..200).minOf { DropTier.NORMAL.roll(2, Random(it)) })
  }

  @Test fun elitesRollOneToTwoHigherAndBossesReachTheCeilingMostOften() {
    fun below(t: DropTier) = shares(t, 30).entries.sumOf { it.key * it.value.toDouble() }
    val normal = below(DropTier.NORMAL)
    assertTrue("the mean sits well under the ceiling: $normal", normal > 2.8)
    assertTrue("elites: ${normal - below(DropTier.ELITE)}", normal - below(DropTier.ELITE) in 1.0..2.0)
    assertTrue(below(DropTier.BOSS) < below(DropTier.ELITE))
    val top = DropTier.entries.map { shares(it, 30).getValue(0) }
    assertTrue("$top", top[0] < top[1] && top[1] < top[2])
  }

  @Test fun campaignCreaturesDropUnderTheirZonesCeiling() {
    val rnd = Random(3)
    for (t in listOf(EnemyType.BRIAR_RAT, EnemyType.ABBEY_RAT_KNIGHT, EnemyType.CAVE_NEWT, EnemyType.CRYSTAL_SALAMANDER)) {
      val top = t.zone.levels.last
      val got = List(4000) { GameEngine.lootLevel(t, rnd) }
      assertEquals("${t.name} can reach $top", top, got.max())
      assertTrue("${t.name}: ${got.average()}", got.average() < top - 2.5)
    }
    assertEquals("a side cellar's ceiling is two higher", 15, List(4000) { GameEngine.lootLevel(EnemyType.ABBEY_RAT_KNIGHT, rnd, bonus = 2) }.max())
  }

  @Test fun campaignBossesRollOnTheBossCurve() {
    val got = (1L..60L).flatMap { seed ->
      val g = engine(veteranHero(14), seed)
      g.drops.clear()
      g.slayIt(g.abbot)
      g.drops.mapNotNull { it.item }
    }
    assertTrue(got.all { it.itemLevel in 9..13 })
    val top = got.count { it.itemLevel == 13 }.toFloat() / got.size
    assertTrue("at the ceiling: $top", top in 0.1f..0.32f)
  }

  // ============================================================== 1b. The Rifts

  /** Opens a Rift at [tier] for each seed, kills everything, and hands back the engines. */
  private fun runs(h: HeroState, tier: Int, n: Int): List<GameEngine> = (1L..n).map { seed ->
    val g = engine(h, seed)
    g.placeHero(g.world.riftStone + Vec2(0f, 1.2f))
    g.offerRift(tier)
    assertTrue(g.openRift())
    g.drops.clear()
    val run = g.riftRun!!
    g.enemies.filter { it.rift && it.alive }.forEach { g.slayIt(it) }
    g.addRiftProgress(run.goal)
    g.tick()
    g.slayIt(g.riftGuardian)
    g
  }

  @Test fun riftDropsNeverPassTheTiersCeilingAndAverageWellUnderIt() {
    assertEquals(listOf(38, 39, 41, 42), (1..4).map { Rifts.itemLevel(it, 50) })
    assertEquals(listOf(43, 44, 45, 46), (5..8).map { Rifts.itemLevel(it, 50) })
    for ((h, tier, top) in listOf(Triple(crowned(), 1, 38), Triple(crowned(), 4, 42), Triple(crowned(28, 8, vespera = true), 5, 43), Triple(crowned(28, 8, vespera = true), 8, 46))) {
      val levels = runs(h, tier, 14).flatMap { g -> g.drops.mapNotNull { it.item } }.filter { !it.isMap }.map { it.itemLevel }
      assertTrue("Tier $tier: ${levels.size} drops", levels.size > 80)
      assertTrue("Tier $tier: ${levels.min()}..${levels.max()}", levels.all { it in top - 5..top })
      assertTrue("Tier $tier mean ${levels.average()}", levels.average() < top - 1.5)
    }
  }

  @Test fun tiersOneToFourPayAThirdFewerMaterials() {
    assertEquals(listOf(0.65f, 0.65f, 0.65f, 0.65f, 1f, 1f), (1..6).map { Rifts.materialScale(it) })
    fun haul(tier: Int) = runs(crowned(28, 8, vespera = true), tier, 40).map { g -> g.drops.sumOf { it.shards } to g.drops.count { it.orb != null } }
    val early = haul(4)
    val late = haul(5)
    // Tier 5's creatures and Guardian pay slightly more to begin with (about 5% of the shards), so the bands sit a little under 0.65.
    val shards = early.sumOf { it.first }.toFloat() / late.sumOf { it.first }
    val orbs = early.sumOf { it.second }.toFloat() / late.sumOf { it.second }
    assertTrue("shards ×$shards", shards in 0.52f..0.74f)
    assertTrue("orbs ×$orbs", orbs in 0.52f..0.78f)
  }

  /** Session 57: by one level past the tier's ceiling now, not by three past its creatures. Session 75: from two levels past its creatures. */
  @Test fun outgrowingARiftCostsMostOfItsXp() {
    fun xp(level: Int): Int {
      val g = engine(crowned(level))
      g.placeHero(g.world.riftStone + Vec2(0f, 1.2f))
      g.selectRiftTier(4)
      assertTrue(g.openRift())
      return g.killXp(g.enemies.first { it.rift && it.alive }.apply { promote(com.example.froddom.engine.MonsterRank.NORMAL) })
    }
    assertEquals(42, Rifts.monsterLevel(4))
    assertEquals(xp(42), xp(43))
    assertEquals(xp(43) * 0.5f, xp(44).toFloat(), 1f)
    assertEquals(xp(43) * 0.1f, xp(46).toFloat(), 1f)
    // Session 75: and the wilds too, in the same steps.
    val rat = { l: Int -> engine(hero(level = l)).let { g -> g.killXp(g.enemies.first { it.type == EnemyType.BRIAR_RAT }) } }
    assertEquals(rat(1) * 0.1f, rat(20).toFloat(), 1f)
  }

  @Test fun theRiftStoneSaysWhatUnlocksTheHigherTiers() {
    val h = crowned(tier = 2)
    assertEquals("Defeat Aurelion to open Tiers 5–15 & Star Chart", Rifts.unlockHint(h))
    assertEquals("Session 75: Tiers 1-4 open all at once", 5..15, Rifts.lockedTiers(h))
    assertEquals("Slay Archon Solarius", Rifts.lockReason(3))
    for (t in 5..15) assertEquals("Slay Aurelion", Rifts.lockReason(t))
    val done = crowned(tier = 8, vespera = true)
    assertTrue("Session 55: past the gate Tiers 5 up wait for Crests, not locks", Rifts.lockedTiers(done).isEmpty())
    assertEquals("Tiers 5–15 open with Rift Crests", Rifts.unlockHint(done))
    val ui = File(root, "shared/src/commonMain/kotlin/com/example/froddom/ui/NpcDialogs.kt").readText()
    assertTrue("RiftUnlockBanner(hero)" in ui && "GlyphIcon(Glyph.LOCK" in ui)
  }

  // ============================================================== 2. Pip

  private fun afterFirstAmbush(hpShare: Float): GameEngine {
    val g = engine(hero(level = 24).copy(act2 = Act2State(descentOpen = true, introSeen = true, lantern = QuestStage.ACTIVE)))
    g.placeHero(g.world.wildsArrival)
    g.quiet()
    g.tick()
    var guard = 0
    while (g.escort!!.ambush != 0 && guard++ < 4000) { g.placeHero(g.world.resolve(g.escort!!.pos + Vec2(0.6f, 0.4f), 0.4f)); g.tick() }
    g.escort!!.hp = Deepdelve.PIP_HP * hpShare
    g.escort!!.flareUsed = true
    g.quiet()
    g.tick()
    assertEquals(-1, g.escort!!.ambush)
    return g
  }

  @Test fun pipMendsTwelvePercentWalkingBetweenAmbushes() {
    val g = afterFirstAmbush(0.5f)
    val pip = g.escort!!
    val start = pip.hp
    // Left behind, he stands still and mends nothing.
    g.placeHero(g.world.wildsArrival)
    g.tick(10)
    assertEquals(start, pip.hp, 0.01f)
    var last = start
    var steepest = 0f
    while (pip.ambush < 0) {
      g.placeHero(g.world.resolve(pip.pos + Vec2(0.6f, 0.4f), 0.4f))
      g.tick()
      steepest = maxOf(steepest, pip.hp - last)
      last = pip.hp
    }
    assertEquals("12% by the next ambush", start + Deepdelve.PIP_HP * 0.12f, pip.hp, 0.5f)
    assertTrue("smoothly: $steepest a frame", steepest < Deepdelve.PIP_HP * 0.0015f)
  }

  @Test fun pipNeverMendsPastFullHealth() {
    val g = afterFirstAmbush(0.95f)
    val pip = g.escort!!
    while (pip.ambush < 0) { g.placeHero(g.world.resolve(pip.pos + Vec2(0.6f, 0.4f), 0.4f)); g.tick() }
    assertEquals(Deepdelve.PIP_HP, pip.hp, 0.01f)
  }

  // ============================================================== 3. The cavern walls

  @Test fun theFourWallPropsAreSliced() {
    for ((id, file) in listOf(
      SpriteId.BOARDED_SHAFT to "sprite_prop_boarded_shaft", SpriteId.WALL_BRACE to "sprite_prop_wall_brace",
      SpriteId.WALL_LANTERN to "sprite_prop_wall_lantern_front", SpriteId.PICKAXE_RUBBLE to "sprite_prop_pickaxe_rubble",
    )) {
      assertEquals(file, id.base)
      val f = File(root, "shared/src/commonMain/composeResources/drawable/$file.webp")
      assertTrue(file, f.exists() && f.length() in 2_000..40_000)
      val m = SpriteManifest.frames[file]
      assertNotNull(file, m)
      assertTrue("$file ${m!!.width}x${m.height}", maxOf(m.width, m.height) in (if (id == SpriteId.WALL_LANTERN) 256..256 else 150..170)) // Session 79: the lantern alcove, in its own art
    }
  }

  @Test fun everyCavernsNorthWallsHoldTheMineWorkings() {
    val w = World(3)
    assertEquals("the same map, the same props", w.wallProps, CavernWalls.lay(World(3)))
    for (z in listOf(Zone.DEEPDELVE_HOLD, Zone.FUNGAL_WILDS, Zone.CRYSTAL_GALLERIES, Zone.SUNKEN_MYCELIUM, Zone.HOLLOW_THRONE, Zone.PETRIFIED_VAULTS)) {
      val here = w.wallProps.filter { it.zone == z }
      assertEquals("$z has every kind: ${here.map { it.kind }}", WallPropKind.entries.toSet(), here.map { it.kind }.toSet())
      for (p in here) {
        assertEquals(z, w.zoneAt(p.pos))
        // Floor before it, rock behind it, all along its width.
        for (x in listOf(p.left + 0.05f, p.pos.x, p.right - 0.05f)) {
          assertFalse("$p stands on floor", w.isSolidAt(Vec2(x, p.pos.y)))
          assertTrue("$p stands against rock", w.isSolidAt(Vec2(x, p.pos.y - 0.5f)))
        }
        assertTrue("$p over a fixture", w.fixedNpcs.none { it.pos.dist(p.pos) < p.kind.width / 2f + 1.5f })
        if (z == Zone.SUNKEN_MYCELIUM) assertTrue("$p stands in rock, not in the canal", w.cavernRockRow(p.pos.x.toInt(), p.pos.y.toInt() - 1) > 0)
        assertTrue("$p over a brazier", w.torches.none { w.brazierFeet(it).dist(p.pos) < p.kind.width / 2f })
      }
      for (a in here) for (b in here) if (a !== b && kotlin.math.abs(a.pos.y - b.pos.y) < 2.5f) assertTrue("$a overlaps $b", a.right <= b.left || b.right <= a.left)
    }
  }

  // ============================================================== 4. Krag's Geode Slam

  /** Krag alone in his hall, awake, ready to slam a hero [offset] from him. */
  private fun kragAt(krag: Vec2, offset: Vec2): GameEngine {
    val g = engine(hero(level = 25))
    g.placeHero(g.world.gallery(krag + offset))
    g.quiet(EnemyType.KRAG)
    val k = g.krag
    k.pos = g.world.gallery(krag)
    k.state = AiState.CHASE
    k.specialTimer = 0f
    k.attackTimer = 99f
    return g
  }

  /** Ticks on until the slam has landed and the throw is over; the HP lost. */
  private fun GameEngine.takeSlam(): Float {
    tick()
    assertEquals(AttackKind.GEODE_SLAM, krag.pendingAttack)
    val before = hp
    var guard = 0
    while (krag.state == AiState.WINDUP && guard++ < 60) tick()
    while (helpless && heroStunTimer <= 0f && guard++ < 60) tick()
    return before - hp
  }

  @Test fun theSlamIsTelegraphedForOverASecondAsAnArc() {
    val g = kragAt(Deepdelve.KRAG_HOME, Vec2(2.5f, 0f))
    g.tick()
    val k = g.krag
    assertEquals(1.1f, k.windupTotal(), 0f)
    val t = k.telegraph() as Telegraph.Arc
    assertEquals(Enemy.GEODE_SLAM_RADIUS, t.radius, 0f)
    // Out of the arc in time: untouched and unthrown.
    val hp = g.hp
    g.placeHero(k.pos + Vec2(-3f, 0f))
    val at = g.pos
    g.tick(26)
    assertEquals(hp, g.hp, 0.01f)
    assertEquals(0f, g.pos.dist(at), 0.05f)
  }

  @Test fun inTheOpenItThrowsTheHeroNearlyFourTilesWithoutAStun() {
    val g = kragAt(Deepdelve.KRAG_HOME, Vec2(2.5f, 0f))
    val from = g.pos
    val lost = g.takeSlam()
    assertTrue("thrown ${g.pos.dist(from)}", g.pos.dist(from) in 3.5f..4.0f)
    assertTrue(g.pos.x > from.x)
    assertTrue("heavy: $lost", lost > 0f)
    assertEquals(0f, g.heroStunTimer, 0f)
    assertFalse(g.helpless)
  }

  @Test fun aWallBehindTheHeroMeansBonusDamageAndAStun() {
    val open = kragAt(Deepdelve.KRAG_HOME, Vec2(2.5f, 0f)).takeSlam()
    // The hall's west wall is at x 15 (north of the passage).
    val g = kragAt(Vec2(19.5f, 17f), Vec2(-2.8f, 0f))
    val from = g.pos
    val lost = g.takeSlam()
    assertTrue("stopped short: ${g.pos.dist(from)}", g.pos.dist(from) < 3f)
    assertTrue("bonus damage: $lost vs $open", lost > open * 1.15f)
    assertTrue(CombatEngine.WALL_SLAM_SHARE > 0f)
    assertEquals(1.25f, g.heroStunTimer, 0.001f)
    assertTrue(g.floats.any { it.text == "Wall Slam!" })
    // Stunned: no walking, no skills, no flask.
    val at = g.pos
    g.tick(5, move = Vec2(1f, 0f))
    assertEquals(0f, g.pos.dist(at), 0.001f)
    assertFalse(g.useSkill(SkillSlot.DASH))
    assertFalse(g.drinkFlask())
    g.tick(21)
    assertFalse(g.helpless)
    g.krag.stunTimer = 9f
    g.tick(5, move = Vec2(0f, 1f))
    assertTrue("free again", g.pos.dist(at) > 0.3f)
  }

  @Test fun aStandingBlightGeodeIsAWallTooAndATeleportEndsTheStun() {
    // At the mouth of the north gallery, inside his leash.
    val g = kragAt(Vec2(28f, 12f), Vec2(0f, -2.4f))
    val e = g.geodes()[0]
    e.reset()
    g.takeSlam()
    assertEquals(1.25f, g.heroStunTimer, 0.001f)
    assertTrue("against the geode: ${g.pos.dist(e.pos)}", g.pos.dist(e.pos) < e.type.radius + GameEngine.HERO_RADIUS + 0.25f)
    g.placeHero(g.world.galleryArrival)
    assertFalse(g.helpless)
  }

  @Test fun breakingHisWardBreaksOffASlam() {
    val g = kragAt(Deepdelve.KRAG_HOME, Vec2(2.5f, 0f))
    val last = g.geodes().first().also { it.reset() }
    g.tick()
    assertEquals(AttackKind.GEODE_SLAM, g.krag.pendingAttack)
    g.slayIt(last)
    assertEquals(AiState.CHASE, g.krag.state)
    assertTrue(g.krag.stunTimer > 2f)
  }

  // ============================================================== 5. Version and docs

  @Test fun versionIs050OrLater() {
    val v = Regex("froddom.version=0\\.(\\d+)").find(File(root, "gradle.properties").readText())!!.groupValues[1].toInt()
    assertTrue(v >= 50)
    assertTrue("archived in Session 57", File(root, "CHANGELOG.md").readText().contains("## Session 50"))
  }
}
