package com.example.froddom

import com.example.froddom.domain.ActPacing
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.Equipment
import com.example.froddom.domain.ForgeAction
import com.example.froddom.domain.ForgeResult
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.QuestBoard
import com.example.froddom.domain.QuestGiver
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RegionQuest
import com.example.froddom.domain.RegionQuestState
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SideObjective
import com.example.froddom.domain.SideQuest
import com.example.froddom.domain.Slot
import com.example.froddom.domain.StoryAct
import com.example.froddom.engine.AttackKind
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.HazardKind
import com.example.froddom.engine.Lair
import com.example.froddom.engine.MonsterMod
import com.example.froddom.engine.MonsterRank
import com.example.froddom.engine.ScrapVortex
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.Zone
import kotlin.math.PI
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Session 11 playtest fixes: Foreman Ironwhisker's Collapsing Scrap-Vortex (3 safe gaps), smoothed
 * Act-to-Act levels (the Abbey opens at Lv 7), Garrick's "First Strike on the Anvil" onboarding quest
 * and always-on champion health bars.
 */
class Session11Test {

  private val third = (2.0 * PI / 3.0).toFloat()

  // ===================================================================== 1. The Scrap-Vortex

  @Test fun theVortexHoldsDuringItsFuseThenContractsOntoTheForeman() {
    assertEquals(ScrapVortex.START_RADIUS, ScrapVortex.radiusAt(0f), 0f)
    assertEquals(ScrapVortex.START_RADIUS, ScrapVortex.radiusAt(ScrapVortex.FUSE), 0f)
    assertEquals(ScrapVortex.END_RADIUS, ScrapVortex.radiusAt(ScrapVortex.LIFE), 1e-4f)
    assertEquals("~2.4 s of contraction", 2.4f, ScrapVortex.CONTRACT, 0f)
    val mid = ScrapVortex.radiusAt(ScrapVortex.FUSE + ScrapVortex.CONTRACT / 2f)
    assertEquals((ScrapVortex.START_RADIUS + ScrapVortex.END_RADIUS) / 2f, mid, 1e-3f)
    assertFalse("harmless while it gathers", ScrapVortex.live(ScrapVortex.FUSE * 0.5f))
    assertTrue(ScrapVortex.live(ScrapVortex.FUSE + 0.1f))
    // It closes faster than any hero walks, so it can't simply be outrun.
    assertTrue((ScrapVortex.START_RADIUS - ScrapVortex.END_RADIUS) / ScrapVortex.CONTRACT > 4.6f)
  }

  @Test fun exactlyThreeEvenlySpacedSafeGaps() {
    val c = Vec2(0f, 0f)
    val gaps = ScrapVortex.gapCentres(0.4f)
    assertEquals(3, gaps.size)
    gaps.zipWithNext().forEach { (a, b) -> assertEquals(third, b - a, 1e-4f) }
    // Sample the ring at 1° steps: three separate safe arcs, each about GAP_WIDTH wide.
    val safe = (0 until 360).map { d ->
      val a = Math.toRadians(d.toDouble()).toFloat()
      ScrapVortex.inGap(c, 0.4f, Vec2.fromAngle(a, 5f))
    }
    val runs = (0 until 360).count { safe[it] && !safe[(it + 359) % 360] }
    assertEquals(3, runs)
    val safeDeg = safe.count { it }
    assertEquals(Math.toDegrees(3.0 * ScrapVortex.GAP_WIDTH).toFloat(), safeDeg.toFloat(), 4f)
  }

  @Test fun theRingStrikesOnItsArcsButNotInsideAGap() {
    val c = Vec2(10f, 10f)
    val rot = 0f
    val atAge = ScrapVortex.FUSE + 1.0f
    val r = ScrapVortex.radiusAt(atAge)
    val inGap = c + Vec2.fromAngle(0f, r) // a gap's centre line
    val onArc = c + Vec2.fromAngle(third / 2f, r) // half-way between two gaps: solid scrap
    val dt = 1 / 60f
    assertFalse("safe in the gap", ScrapVortex.sweeps(c, rot, atAge - dt, atAge, inGap, GameEngine.HERO_RADIUS))
    assertTrue("struck on the arc", ScrapVortex.sweeps(c, rot, atAge - dt, atAge, onArc, GameEngine.HERO_RADIUS))
    // Far from the band (well inside or outside it) nothing happens yet.
    assertFalse(ScrapVortex.sweeps(c, rot, atAge - dt, atAge, c + Vec2.fromAngle(third / 2f, r - 3f), GameEngine.HERO_RADIUS))
    assertFalse(ScrapVortex.sweeps(c, rot, atAge - dt, atAge, c + Vec2.fromAngle(third / 2f, r + 3f), GameEngine.HERO_RADIUS))
    // During the fuse the full-size ring is only a telegraph.
    val outer = c + Vec2.fromAngle(third / 2f, ScrapVortex.START_RADIUS)
    assertFalse(ScrapVortex.sweeps(c, rot, 0.1f, 0.2f, outer, GameEngine.HERO_RADIUS))
    // A big frame step can't tunnel past the hero: the whole swept band counts.
    val mid = c + Vec2.fromAngle(third / 2f, ScrapVortex.radiusAt(ScrapVortex.FUSE + 1.2f))
    assertTrue(ScrapVortex.sweeps(c, rot, ScrapVortex.FUSE + 0.8f, ScrapVortex.FUSE + 1.6f, mid, GameEngine.HERO_RADIUS))
  }

  /** In the Foreman's Works with a gearless hero (no shield block), the Foreman stunned so only the vortex acts. */
  private fun inTheWorks(): Pair<GameEngine, Enemy> {
    val h = endgameHero(16).copy(equipment = Equipment(), foundryQuest = RegionQuestState().accept(RegionQuest.FOUNDRY))
    val g = plainEngine(h)
    assertTrue(g.enterLair(Lair.FOREMANS_WORKS))
    val f = g.foreman
    g.park(except = setOf(f.id))
    f.pos = g.world.lair(Lair.FOREMANS_WORKS).arenaCenter
    f.stunTimer = 999f
    return g to f
  }

  private fun GameEngine.rideOut() = repeat(((ScrapVortex.LIFE + 0.3f) * 60).toInt()) { update(1 / 60f, Vec2.ZERO, false) }

  @Test fun inTheEngineAGapIsSafeAndASolidArcHurts() {
    val (g, f) = inTheWorks()
    g.placeHero(f.pos + Vec2.fromAngle(third, 5f)) // the 2nd gap's centre line
    val full = g.hp
    val ring = g.castScrapVortex(f, rotation = 0f)
    assertEquals(HazardKind.SCRAP_RING, ring.kind)
    assertEquals(CombatEngine.bossSlamHit(AttackKind.SCRAP_VORTEX, f.level), ring.damage, 1e-3f)
    g.rideOut()
    assertEquals("the ring passed by through the gap", full, g.hp, 1e-3f)
    assertTrue("and it is gone", g.scrapRings().isEmpty())

    g.placeHero(f.pos + Vec2.fromAngle(third / 2f, 5f)) // solid scrap
    g.castScrapVortex(f, rotation = 0f)
    g.rideOut()
    val lost = full - g.hp
    assertTrue("heavy damage on the arc: $lost of $full", lost > full * 0.4f)
    // It strikes once, not every frame it overlaps.
    assertTrue(lost < full * 0.95f)
  }

  @Test fun theForemanCastsItOnHisOwnClockInTheSealedFight() {
    val (g, f) = inTheWorks()
    f.stunTimer = 0f
    f.pos = g.world.lair(Lair.FOREMANS_WORKS).bossHome
    g.walk(g.world.lair(Lair.FOREMANS_WORKS).bossHome + Vec2(-4f, 0f))
    assertTrue(g.world.isSealed(Lair.FOREMANS_WORKS))
    var seen = false
    repeat(((ScrapVortex.FIRST_DELAY + 0.5f) * 60).toInt()) {
      g.update(1 / 60f, Vec2.ZERO, false)
      if (g.scrapRings().isNotEmpty()) seen = true
    }
    assertTrue("a Scrap-Vortex within ${ScrapVortex.FIRST_DELAY} s", seen)
    assertTrue("centred on the Foreman", g.scrapRings().isEmpty() || g.scrapRings().first().pos.dist(f.pos) < 4f)
    assertEquals(1, f.vortexCasts)
  }

  @Test fun theSteamVentNovaIsRetired() {
    val (g, f) = inTheWorks()
    f.stunTimer = 0f
    g.placeHero(f.pos + Vec2(1.5f, 0f))
    f.specialTimer = 0f
    f.state = com.example.froddom.engine.AiState.CHASE
    g.update(1 / 60f, Vec2.ZERO, false)
    assertTrue(f.pendingAttack != AttackKind.STEAM_VENT)
    // The vortex is a full boss ring: ~3/4 of an on-level hero's Max HP before armour.
    assertEquals(0.76f, CombatEngine.bossSlamShare(AttackKind.SCRAP_VORTEX)!!, 0f)
  }

  // ===================================================================== 2. Act-to-Act pacing

  @Test fun actTwoStartsAtLevelSevenJustAboveAnActOneFinisher() {
    assertEquals(7, ActPacing.startLevel(StoryAct.II))
    assertEquals(ActPacing.ACT_ONE_END_LEVEL + ActPacing.SWEET_SPOT_GAP, Zone.SUNKEN_CRYPTS.levels.first)
    assertEquals(7, EnemyType.ABBEY_RAT_KNIGHT.level)
    assertEquals(11, Zone.COPPERMILL_FOUNDRY.levels.first)
    assertEquals(15, Zone.KINGS_HIGHROAD.levels.first)
    assertEquals(11..16, RegionQuest.FOUNDRY.areaLevels)
    assertEquals(15..21, RegionQuest.HIGHROAD.areaLevels)
    // Every region's creatures sit inside its Act band, its boss on top.
    for ((zone, act) in listOf(Zone.SUNKEN_CRYPTS to StoryAct.II, Zone.COPPERMILL_FOUNDRY to StoryAct.III, Zone.KINGS_HIGHROAD to StoryAct.IV)) {
      val band = ActPacing.band(act)
      EnemyType.entries.filter { it.zone == zone }.forEach { assertTrue("${it.name} Lv ${it.level} in $band", it.level in band) }
      assertEquals(band.last, EnemyType.entries.first { it.zone == zone && it.isBoss }.level)
    }
    // The Acts still climb: each starts above the last and each boss outlevels the one before.
    StoryAct.entries.map { ActPacing.band(it) }.zipWithNext().forEach { (a, b) -> assertTrue(b.first > a.first && b.last > a.last) }
  }

  @Test fun aLevelFiveHeroEntersTheAbbeyAtTheSweetSpot() {
    val g = plainEngine(veteranHero(level = ActPacing.ACT_ONE_END_LEVEL))
    assertTrue(g.enterCrypts())
    assertEquals("the Abbey's floor is exactly 2 levels up", 2, Zone.SUNKEN_CRYPTS.levels.first - g.hero.level)
    assertTrue("the HUD's danger chip still flags the challenge", g.dangerGap() >= 2)
    // At +2 the gap is a nudge, not a wall (it was ×0.52 dealt against the old Lv 9 floor).
    assertEquals(0.92f, CombatEngine.gapDamageDealt(EnemyType.ABBEY_RAT_KNIGHT.level, 5), 1e-4f)
    assertEquals(1.15f, CombatEngine.gapDamageTaken(EnemyType.ABBEY_RAT_KNIGHT.level, 5), 1e-4f)
    // Abbey creatures give full XP now that only Act I (Lv ≤ 6) is trimmed.
    assertEquals(1f, CombatEngine.xpScale(EnemyType.ABBEY_RAT_KNIGHT.level), 0f)
    assertEquals(CombatEngine.EARLY_CREATURE_XP, CombatEngine.xpScale(EnemyType.GRIMFANG.level), 0f)
  }

  // ===================================================================== 3. First Strike on the Anvil

  private fun plainWhite(h: HeroState): Item {
    val gen = LootGenerator(Random(3), nextId = h.nextItemId)
    return generateSequence { gen.roll(itemLevel = 2, slot = Slot.MAIN_HAND) }.first { it.rarity == Rarity.NORMAL }
  }

  @Test fun garrickOffersFirstStrikeToABrandNewHero() {
    val fresh = hero()
    val q = SideQuest.FIRST_STRIKE
    assertEquals(QuestGiver.BLACKSMITH, q.giver)
    assertEquals(SideObjective.CRAFT, q.objective)
    assertTrue("on offer from the start", q.available(fresh))
    assertTrue(q in QuestBoard.board(fresh, QuestGiver.BLACKSMITH))
    assertTrue("Garrick flags it", QuestBoard.needsAttention(fresh, QuestGiver.BLACKSMITH))

    val accepted = QuestBoard.accept(fresh, q)
    assertNotNull(accepted)
    accepted!!
    assertEquals(QuestStage.ACTIVE, QuestBoard.state(accepted, q).stage)
    assertEquals("starter Forge Shards", fresh.forgeShards + q.starterShards, accepted.forgeShards)
    assertTrue(q.starterShards > 0)
    assertEquals("a starter Acorn of Transmutation", fresh.orbs[CraftOrb.TRANSMUTATION] + 1, accepted.orbs[CraftOrb.TRANSMUTATION])
    assertEquals(null, QuestBoard.accept(accepted, q)) // no second kit
  }

  @Test fun anOrbCraftCompletesItAndGarrickPays() {
    val base = hero()
    val white = plainWhite(base)
    val g = plainEngine(base.copy(bag = listOf(white), nextItemId = white.id + 1))
    assertTrue(g.acceptSideQuest(SideQuest.FIRST_STRIKE))
    val r = g.craftOrb(white, CraftOrb.TRANSMUTATION) // the starter acorn
    assertTrue("$r", r is ForgeResult.Success)
    assertEquals(QuestStage.READY_TO_TURN_IN, QuestBoard.state(g.hero, SideQuest.FIRST_STRIKE).stage)
    assertEquals(0, g.hero.orbs[CraftOrb.TRANSMUTATION])

    val gold = g.hero.gold
    val orbs = g.turnInSideQuest(SideQuest.FIRST_STRIKE)
    assertNotNull(orbs)
    assertEquals(SideQuest.FIRST_STRIKE.rewardOrbs, orbs!!.size)
    assertEquals(gold + SideQuest.FIRST_STRIKE.rewardGold, g.hero.gold)
    assertEquals(QuestStage.COMPLETE, QuestBoard.state(g.hero, SideQuest.FIRST_STRIKE).stage)
    assertFalse(QuestBoard.needsAttention(g.hero, QuestGiver.BLACKSMITH))
  }

  @Test fun aTemperCompletesItToo() {
    val base = hero()
    val white = plainWhite(base)
    val g = plainEngine(base.copy(bag = listOf(white), nextItemId = white.id + 1, gold = 500))
    assertTrue(g.acceptSideQuest(SideQuest.FIRST_STRIKE))
    assertEquals(QuestStage.ACTIVE, QuestBoard.state(g.hero, SideQuest.FIRST_STRIKE).stage)
    val r = g.forge(white, ForgeAction.TEMPER)
    assertTrue("$r", r is ForgeResult.Success)
    assertEquals(QuestStage.READY_TO_TURN_IN, QuestBoard.state(g.hero, SideQuest.FIRST_STRIKE).stage)
  }

  /** Session 12 changed this rule: a craft made before accepting is tallied and completes the quest on accept. */
  @Test fun craftingBeforeAcceptingCountsOnAcceptAndProgressSaves() {
    val base = hero()
    val white = plainWhite(base)
    val g = plainEngine(base.copy(bag = listOf(white), nextItemId = white.id + 1, orbs = base.orbs.add(CraftOrb.TRANSMUTATION)))
    assertTrue(g.craftOrb(white, CraftOrb.TRANSMUTATION) is ForgeResult.Success)
    assertEquals(QuestStage.NOT_STARTED, QuestBoard.state(g.hero, SideQuest.FIRST_STRIKE).stage)
    assertTrue(g.acceptSideQuest(SideQuest.FIRST_STRIKE))
    val back = SaveCodec.decode(SaveCodec.encode(g.hero))!!
    assertEquals(QuestStage.READY_TO_TURN_IN, QuestBoard.state(back, SideQuest.FIRST_STRIKE).stage)
    assertEquals(1, back.ledger.crafts)
  }

  // ===================================================================== 4. Champion health bars

  @Test fun everyMagicAndRareChampionShowsItsHealthBar() {
    val g = plainEngine(veteranHero(level = 9))
    val crypt = g.enemies.filter { it.type == EnemyType.ABBEY_RAT_KNIGHT || it.type == EnemyType.STONE_GARGOYLE }
    val magic = crypt[0]
    val rare = crypt[1]
    val plain = crypt[2]
    magic.promote(MonsterRank.MAGIC, listOf(MonsterMod.MOLTEN))
    rare.promote(MonsterRank.RARE, listOf(MonsterMod.EXTRA_FAST, MonsterMod.VAMPIRIC), "Gristle the Unbowed")
    assertEquals(magic.maxHp, magic.hp, 0f)
    assertTrue("a Crypt Magic champion at full health", magic.showsHealthBar)
    assertTrue("a Named Rare at full health", rare.showsHealthBar)
    assertFalse("a plain creature at full health keeps it hidden", plain.showsHealthBar)
    plain.hp -= 1f
    assertTrue("until wounded", plain.showsHealthBar)
    assertFalse("bosses use the HUD bar", g.abbot.showsHealthBar)
    // Every Wing Warden is a Named Rare and wears one too.
    g.enemies.filter { it.type.isWarden }.forEach { assertTrue(it.type.name, it.showsHealthBar) }
    // ...and with the default champion odds every rolled champion anywhere does.
    val rolled = GameEngine(veteranHero(level = 9), seed = 11)
    val champs = rolled.enemies.filter { it.isChampion }
    assertTrue(champs.any { it.rank == MonsterRank.MAGIC })
    champs.forEach { assertTrue("${it.displayName} in ${it.type.zone}", it.showsHealthBar) }
    magic.hp = 0f
    magic.state = com.example.froddom.engine.AiState.DEAD
    assertFalse("the dead don't", magic.showsHealthBar)
  }
}
