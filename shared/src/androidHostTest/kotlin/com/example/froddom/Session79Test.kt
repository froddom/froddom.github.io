package com.example.froddom

import com.example.froddom.domain.AbbeyQuestState
import com.example.froddom.domain.CausewayQuestState
import com.example.froddom.domain.Act2State
import com.example.froddom.domain.Act3State
import com.example.froddom.domain.Act4State
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Progression
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.QuestState
import com.example.froddom.domain.RegionQuest
import com.example.froddom.domain.ResetArea
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.Waystone
import com.example.froddom.engine.ActPressure
import com.example.froddom.engine.AiState
import com.example.froddom.engine.AttackKind
import com.example.froddom.engine.Bestiary
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.Deepdelve
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.GildedMews
import com.example.froddom.engine.Hit
import com.example.froddom.engine.RunesawHalls
import com.example.froddom.engine.SpireGround
import com.example.froddom.engine.TrackKind
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import com.example.froddom.ui.SpriteBank
import com.example.froddom.ui.SpriteId
import com.example.froddom.ui.SpriteManifest
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 79: quests that pay under half a level, the Runesaw Halls, the Gilded Mews, the paired sawblades, the Acts' pressure and the lantern alcove. */
class Session79Test {
  private val dt = 1f / 60f
  private val w = World(3)
  private val kragDown = Act2State(descentOpen = true, introSeen = true, lantern = QuestStage.COMPLETE, ambushes = 3, galleries = QuestStage.COMPLETE, geodes = 3, kragSlain = true)
  private val corvusDown = Act3State(
    ascended = true, ascent = QuestStage.COMPLETE, beaconMask = 7, captainSlain = true, climbed = true, chime = QuestStage.COMPLETE, bellMask = 7, corvusSlain = true,
  )

  private fun engine(h: HeroState): GameEngine = GameEngine(h, seed = 11L, championOdds = ChampionOdds.NONE, wandererChance = 0f)
  private fun delver(a: Act2State = kragDown) = engine(hero(level = 26).copy(act2 = a))
  private fun climber(a: Act3State = corvusDown) = engine(hero(level = 38).unkillable().copy(act2 = kragDown.copy(vesperaSlain = true), act3 = a))
  private fun GameEngine.fell(e: Enemy) = damageEnemy(e, Hit(1e8f, false), lifeOnHit = false)
  private fun GameEngine.clear() = enemies.forEach { it.hp = 0f; it.state = AiState.DEAD; it.respawnTimer = Float.POSITIVE_INFINITY }

  // ---- 1. Quest XP ----

  /** Every main quest, and the level the balance bot hands it in at. */
  private val rewards = listOf(
    QuestState.REWARD_XP to 5, CausewayQuestState.REWARD_XP to 6, AbbeyQuestState.REWARD_XP to 10, RegionQuest.FOUNDRY.rewardXp to 14, RegionQuest.HIGHROAD.rewardXp to 19,
    Act2State.LANTERN_XP to 21, Act2State.GALLERIES_XP to 24, Act2State.HALLS_XP to 26, Act2State.MYCELIUM_XP to 28, Act2State.VAULTS_XP to 31, Act2State.THRONE_XP to 34,
    Act3State.ASCENT_XP to 35, Act3State.CHIME_XP to 37, Act3State.MEWS_XP to 39, Act3State.CROWN_XP to 41,
    Act4State.FRAGMENTS_XP to 44, Act4State.WARDEN_XP to 46, Act4State.CROWN_XP to 48,
  )

  @Test fun everyMainQuestPaysUnderHalfALevel() {
    for ((xp, level) in rewards) {
      assertTrue("Lv $level: $xp of ${Progression.xpToNext(level)}", xp.toFloat() / Progression.xpToNext(level) in Progression.TURN_IN_RANGE)
      // Nobody gains two levels for a quest, not even three levels behind.
      assertTrue(xp < Progression.xpToNext(level - 3) + Progression.xpToNext(level - 2))
    }
    rewards.map { it.first }.take(15).zipWithNext { a, b -> assertTrue("$a then $b", b > a) }
  }

  // ---- 2. The Runesaw Halls ----

  @Test fun theHallsFromFirstWordToReward() {
    val g = delver()
    assertFalse("the Mycelium waits for the Halls", g.acceptMycelium())
    assertFalse(g.enterMycelium())
    assertNull(g.turnInHalls())
    assertTrue(g.acceptHalls())
    assertTrue(g.enterHalls())
    assertEquals(Zone.RUNESAW_HALLS, g.zone)
    assertTrue(Waystone.RUNESAW_HALLS in g.hero.waystones)
    assertFalse("guarded", g.setBrake(0))
    g.clear()
    for (i in 0 until Act2State.BRAKES) {
      assertTrue(g.world.tracks.filter { it.bank == i }.let { it.size == 2 && it.none { t -> g.world.stilled(t) } })
      assertTrue(g.setBrake(i))
      assertTrue("brake $i stops its pair", g.world.tracks.filter { it.bank == i }.all { g.world.stilled(it) })
      assertFalse(g.setBrake(i))
    }
    assertFalse("Hrungar still keeps the gate", g.hero.act2.lowerGateOpen)
    g.hrungar.let { it.state = AiState.CHASE; it.hp = it.maxHp }
    g.fell(g.hrungar)
    assertTrue(g.hero.act2.hrungarSlain && g.hero.act2.lowerGateOpen)
    assertEquals(QuestStage.READY_TO_TURN_IN, g.hero.act2.halls)
    val gold = g.hero.gold
    assertNotNull(g.turnInHalls())
    assertEquals(gold + Act2State.HALLS_GOLD, g.hero.gold)
    assertTrue(g.acceptMycelium())
    assertTrue(g.enterMycelium())
    assertEquals(Zone.SUNKEN_MYCELIUM, g.zone)
    assertEquals(g.hero.act2, SaveCodec.decode(SaveCodec.encode(g.hero))!!.act2)
  }

  @Test fun aBladeThatIsStoppedCutsNobody() {
    val g = delver(kragDown.copy(brakeMask = 7, halls = QuestStage.ACTIVE))
    g.clear()
    val t = g.world.tracks.first { it.bank == 1 }
    g.placeHero(t.center)
    val full = g.hp
    repeat((t.period / dt).toInt() + 10) { g.update(dt, Vec2.ZERO, false) }
    assertEquals(full, g.hp, 0f)
  }

  // ---- 3. The Gilded Mews ----

  @Test fun theMewsFromFirstWordToReward() {
    assertFalse("Corvus holds the stair", climber(corvusDown.copy(chime = QuestStage.ACTIVE, corvusSlain = false)).enterMews())
    val g = climber()
    assertFalse("the Crown waits for the Mews", g.acceptCrown())
    assertFalse(g.enterSummit())
    assertTrue(g.acceptMews())
    assertTrue(g.enterMews())
    assertEquals(Zone.GILDED_MEWS, g.zone)
    assertFalse("guarded", g.looseWinch())
    g.clear()
    // Session 89: one Great Standard, held for (the hold itself is in `Session89Test`).
    g.placeHero(g.world.mews(GildedMews.STANDARD) + Vec2(0f, 1.5f))
    assertTrue(g.looseWinch())
    assertFalse(g.looseWinch())
    var n = 0
    while (g.standardHold != null) { assertTrue(n++ < 60 / dt); g.hp = g.stats.maxHp.toFloat(); g.update(dt, Vec2.ZERO, false) }
    assertTrue(g.hero.act3.coloursStruck)
    assertFalse(g.hero.act3.summitOpen)
    g.ysolde.let { it.state = AiState.CHASE; it.hp = it.maxHp }
    g.fell(g.ysolde)
    assertTrue(g.hero.act3.summitOpen)
    assertNotNull(g.turnInMews())
    assertTrue(g.acceptCrown())
    assertTrue(g.enterSummit())
    assertEquals(g.hero.act3, SaveCodec.decode(SaveCodec.encode(g.hero))!!.act3)
  }

  // ---- 4. Both places ----

  @Test fun bothPlacesCanBeWalkedAndNothingStandsInAWall() {
    val halls = w.hallsArrival
    for (p in RunesawHalls.BRAKES.map { it + Vec2(0f, 1.2f) } + RunesawHalls.HRUNGAR + RunesawHalls.GATE_RETURN + RunesawHalls.CAMPS.map { it.second }) {
      assertTrue("Halls $p", !w.isSolidAt(w.halls(p)) && w.walkable(halls, w.halls(p)))
    }
    val mews = w.mewsArrival
    for (p in listOf(GildedMews.STANDARD + Vec2(0f, 1.2f)) + GildedMews.YSOLDE + GildedMews.SUMMIT_RETURN + GildedMews.CAMPS.map { it.second }) {
      assertTrue("Mews $p", !w.isSolidAt(w.mews(p)) && w.walkable(mews, w.mews(p)))
    }
    for (x in 0 until GildedMews.W.toInt()) for (y in 0 until GildedMews.H.toInt()) {
      assertEquals("$x, $y", GildedMews.ground.at(x, y) == SpireGround.Kind.FLOOR, w.isCryptFloor(World.MEWS_X.toInt() + x, y))
    }
    assertFalse("two places, not one", w.walkable(halls, mews))
    for ((t, p) in RunesawHalls.CAMPS) assertTrue("$t at the door", p.dist(RunesawHalls.ARRIVAL) > t.aggroRange)
    for ((t, p) in GildedMews.CAMPS) assertTrue("$t at the door", p.dist(GildedMews.ARRIVAL) > t.aggroRange)
    assertEquals(ResetArea.HALLS, GameEngine.resetAreaOf(Zone.RUNESAW_HALLS))
    assertEquals(ResetArea.MEWS, GameEngine.resetAreaOf(Zone.GILDED_MEWS))
    for (t in listOf(EnemyType.RUNEBOUND_AUTOMATON, EnemyType.LAST_SMELTER, EnemyType.FALCON_MARSHAL)) assertNotNull("$t", Bestiary.of(t))
  }

  @Test fun aSaveFromBeforeTheTwoChaptersKeepsItsGatesOpen() {
    // v0.78 lines, which end where the new fields begin.
    val deep = Act2State.decode(kragDown.copy(mycelium = QuestStage.ACTIVE, valveMask = 1).encode().split(",").dropLast(3).joinToString(","))
    assertTrue(deep.lowerGateOpen && deep.halls == QuestStage.NOT_STARTED && deep.mycelium == QuestStage.ACTIVE)
    val spire = Act3State.decode(corvusDown.copy(summited = true, crown = QuestStage.ACTIVE).encode().split(",").dropLast(3).joinToString(","))
    assertTrue(spire.summitOpen && spire.mews == QuestStage.NOT_STARTED)
    // The chapters are still there to be played.
    assertEquals(QuestStage.ACTIVE, deep.acceptHalls().halls)
    assertEquals(QuestStage.ACTIVE, spire.acceptMews().mews)
    // And one who has only just felled Krag has them to play first.
    assertFalse(kragDown.lowerGateOpen)
    assertFalse(corvusDown.summitOpen)
  }

  // ---- 5. The sawblades ----

  @Test fun kragsHallHasTwoPairsOfSawbladesThatDriftInAndOutOfStep() {
    val saws = w.tracks.filter { it.kind == TrackKind.DWARVEN_SAWBLADE && w.zoneAt(it.center) == Zone.CRYSTAL_GALLERIES }
    assertEquals(4, saws.size)
    for ((a, b) in saws.chunked(2).map { it[0] to it[1] }) {
      assertTrue("parallel", abs(a.dir.x * b.dir.y - a.dir.y * b.dir.x) < 1e-4f)
      assertEquals(Deepdelve.SAW_GAP, abs(a.center.y - b.center.y), 0.01f)
      assertTrue("a little out of line", abs(a.center.x - b.center.x) in 0.4f..1.5f)
      assertTrue("each at its own pace", a.speed != b.speed && a.period != b.period)
      // Room to stand between them, whatever either is doing.
      assertTrue(Deepdelve.SAW_GAP / 2f > a.kind.radius + GameEngine.HERO_RADIUS)
      // Now the two are side by side, now at opposite ends.
      val apart = (0..600).map { abs((a.posAt(it * 0.1f) - b.posAt(it * 0.1f)).x) }
      assertTrue(apart.min() < 0.9f && apart.max() > 4f)
    }
    assertTrue("every pair in the mill too", w.tracks.filter { it.bank >= 0 }.groupBy { it.bank }.values.all { it.size == 2 && it[0].speed != it[1].speed })
    for (t in w.tracks.filter { it.kind == TrackKind.DWARVEN_SAWBLADE }) assertEquals("the slot runs across the screen, so the cut is level", 0f, t.dir.y, 0f)
  }

  @Test fun aSawbladeThrowsAHeroClearOfItAndItsTwin() {
    for (at in listOf(-1.1f, -0.4f, 0.3f, 1.1f)) {
      val g = delver()
      g.clear()
      val (t, twin) = g.world.tracks.filter { it.kind == TrackKind.DWARVEN_SAWBLADE }.let { it[0] to it[1] }
      g.placeHero(t.center + Vec2(0f, at))
      val full = g.hp
      var n = 0
      while (g.hp == full) { assertTrue("never struck", n++ < 600); g.update(dt, Vec2.ZERO, false) }
      repeat(40) { g.update(dt, Vec2.ZERO, false) }
      for (x in listOf(t, twin)) assertTrue("$at: ${g.pos}", abs(g.pos.y - x.center.y) > x.kind.radius + GameEngine.HERO_RADIUS)
    }
  }

  // ---- 6. Pressure ----

  @Test fun actsTwoAndThreePressHarderButARiftSizesItsOwn() {
    for (a in listOf(ActPressure.ACT_II, ActPressure.ACT_III)) assertTrue(a.toughness > 1.2f && a.might > 1.3f && a.slams in 1f..1.2f)
    assertEquals(1f, EnemyType.BRIAR_RAT.toughness * EnemyType.ABBOT_HOLLOWBONE.might, 0f)
    for (z in Zone.entries) assertEquals(z.isDeep || z.isSpire || z.isAstral, ActPressure.of(z) != ActPressure.ACT_I)
    val e = engine(hero(level = 26)).enemies.first { it.type == EnemyType.CAVE_NEWT }
    val wild = e.maxHp
    e.riftLevel = e.type.level
    assertEquals(wild / ActPressure.ACT_II.toughness, e.maxHp, 1.5f)
  }

  @Test fun abbotHollowboneIsAsHeWas() {
    val a = EnemyType.ABBOT_HOLLOWBONE
    assertEquals(3600 to 27, a.baseHp to a.baseDamage)
    assertEquals(1f to 1f, a.toughness to a.might)
    assertEquals(listOf(1.3f, 2f, 4.5f, 3.4f, 0.7f), listOf(GameEngine.RING_FUSE, GameEngine.RING_LIFE, GameEngine.RING_INTERVAL_1, GameEngine.RING_INTERVAL_2, GameEngine.RING_SHARE))
    val e = engine(hero(level = 10)).abbot
    e.pendingAttack = AttackKind.BONE_NOVA
    assertEquals(1.4f, e.windupTotal(), 0f)
  }

  // ---- 7. The art ----

  @Test fun theLanternAlcoveAndTheSawbladeAreInTheirOwnArt() {
    assertEquals("sprite_prop_wall_lantern_front", SpriteId.WALL_LANTERN.base)
    assertEquals("sprite_trap_dwarven_sawblade", SpriteId.DWARVEN_SAWBLADE.base)
    val saw = SpriteManifest.frames.getValue(SpriteId.DWARVEN_SAWBLADE.base)
    assertTrue("it turns about its hub", abs(saw.anchorX - saw.width / 2f) < 3f && abs(saw.anchorY - saw.height / 2f) < 3f)
    assertTrue("ground_wall_bricks" in SpriteBank.GROUND)
    assertFalse("the angled one is gone", "sprite_prop_wall_alcove" in SpriteManifest.frames)
  }
}
