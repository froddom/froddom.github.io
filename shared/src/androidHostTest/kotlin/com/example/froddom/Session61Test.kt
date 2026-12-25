package com.example.froddom

import com.example.froddom.domain.Act2State
import com.example.froddom.domain.Act3State
import com.example.froddom.domain.ActTab
import com.example.froddom.domain.AffixType
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.LootFilter
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.ResetArea
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.Slot
import com.example.froddom.domain.Waystone
import com.example.froddom.engine.AiState
import com.example.froddom.engine.AttackKind
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.ClockworkBelfry
import com.example.froddom.engine.CorvusFight
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.GameEvent
import com.example.froddom.engine.Hit
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.SpireGround
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 61: waking in the fallen Act's own hub, the hand-inked track props, iLvl 35–37, and the Clockwork Belfry with Corvus and Quest XI. */
class Session61Test {
  private val root: File = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "gradle.properties").exists() && File(it, "shared").isDirectory }
  private val dt = 1f / 60f
  private val deepDone = Act2State(
    descentOpen = true, introSeen = true, lantern = QuestStage.COMPLETE, ambushes = 3, galleries = QuestStage.COMPLETE, geodes = 3, kragSlain = true, vesperaSlain = true,
  )
  private val ascentDone = Act3State(ascended = true, ascent = QuestStage.COMPLETE, beaconMask = 7, captainSlain = true)

  private fun engine(h: HeroState): GameEngine = GameEngine(h, seed = 11L, championOdds = ChampionOdds.NONE, wandererChance = 0f)
  private fun climber(act3: Act3State = ascentDone, level: Int = 35) = hero(level = level).copy(act2 = deepDone, act3 = act3).attune(Waystone.SUNSTONE_APPROACH)
  private fun GameEngine.tick(seconds: Float) = repeat((seconds / dt).toInt()) { update(dt, Vec2.ZERO, false) }
  private fun GameEngine.fell(e: Enemy) = damageEnemy(e, Hit(1e7f, false), lifeOnHit = false)
  private fun GameEngine.clear(keep: Enemy? = null) = enemies.forEach { if (it !== keep) { it.hp = 0f; it.state = AiState.DEAD; it.respawnTimer = Float.POSITIVE_INFINITY } }
  private fun GameEngine.toasts() = events.filterIsInstance<GameEvent.Toast>().map { it.text }

  // ---- 1. Where the fallen wake ----

  private fun wakes(from: Vec2, h: HeroState = climber()): GameEngine = engine(h).apply {
    placeHero(from)
    tick(0.1f)
    clear()
    hurtHero(1e9f, null)
    assertTrue(heroDead)
    tick(GameEngine.RESPAWN_DELAY + 0.2f)
    assertFalse(heroDead)
  }

  @Test fun aDeathInActTwoWakesInTheLanternHold() {
    val w = World(11)
    for (s in listOf(Waystone.FUNGAL_WILDS, Waystone.CRYSTAL_GALLERIES, Waystone.SUNKEN_MYCELIUM, Waystone.PETRIFIED_VAULTS, Waystone.HOLLOW_THRONE)) {
      val g = wakes(w.waystoneArrival(s))
      assertEquals("$s", Zone.DEEPDELVE_HOLD, g.zone)
      assertTrue(g.pos.dist(g.world.resumeSpot(Waystone.DEEPDELVE)) < 0.6f)
      assertEquals(Waystone.DEEPDELVE, g.hero.resumeAt)
    }
  }

  @Test fun aDeathInActThreeWakesAtTheHearthOutpost() {
    val w = World(11)
    for (at in listOf(w.spire(Vec2(40f, 26f)), w.belfryArrival, w.belfry(Vec2(36f, 36f)))) {
      val g = wakes(at)
      assertEquals("$at", Zone.SUNSTONE_APPROACH, g.zone)
      assertTrue(g.world.inOutpost(g.pos) && g.inHaven)
      assertEquals(g.stats.maxHp.toFloat(), g.hp, 0.5f)
      assertEquals(Waystone.SUNSTONE_APPROACH, g.hero.resumeAt)
    }
  }

  @Test fun aDeathInActOneStillWakesInOakhaven() {
    val w = World(11)
    for (s in listOf(Waystone.BRIAR_CROSSING, Waystone.ABBEY_CAUSEWAY, Waystone.SUNKEN_ABBEY, Waystone.COPPERMILL_FOUNDRY, Waystone.KINGS_HIGHROAD)) {
      assertEquals("$s", Zone.OAKHAVEN_WATCH, wakes(w.waystoneArrival(s)).zone)
    }
  }

  // ---- 2. The sprites and the item levels ----

  @Test fun theTrackPropsAreTheSuppliedArtAndTheWheelKeepsItsOwn() {
    val dir = File(root, "shared/src/commonMain/composeResources/drawable")
    val manifest = File(root, "shared/src/commonMain/kotlin/com/example/froddom/ui/SpriteManifest.kt").readText()
    val sizes = mapOf(
      "sprite_trap_geode_wheel" to (152 to 160), "sprite_trap_sun_pendulum" to (177 to 192), "sprite_prop_sun_banner" to (103 to 192), "sprite_prop_sunstone_lift" to (183 to 208),
      "sprite_prop_chime_bell" to (118 to 166),
    )
    for ((name, size) in sizes) {
      val b = File(dir, "$name.webp").readBytes()
      assertEquals(name, "RIFF", String(b, 0, 4, Charsets.ISO_8859_1))
      assertEquals(name, "WEBP", String(b, 8, 4, Charsets.ISO_8859_1))
      assertTrue("$name is whole", b.size in 1500..60_000)
      assertTrue(name, "\"$name\" to SpriteFrameMeta(${size.first}, ${size.second}," in manifest)
    }
    // Nothing paints over the supplied sheet any more; the wheel has one of its own.
    assertFalse(File(root, "tools/make_track_props.py").exists())
    assertTrue(File(root, "raw_sprites/act3_track_props.png").exists() && File(root, "raw_sprites/act3_geode_wheel.png").exists())
    assertFalse("act3_track_props.png\")" in File(root, "tools/make_geode_wheel.py").readText())
  }

  @Test fun gearKeepsGrowingToItemLevelThirtySeven() {
    assertEquals(1.16f, LootGenerator.sunstoneScale(34), 1e-4f)
    assertEquals(1.20f, LootGenerator.sunstoneScale(35), 1e-4f)
    assertEquals(1.24f, LootGenerator.sunstoneScale(36), 1e-4f)
    assertEquals(1.28f, LootGenerator.sunstoneScale(37), 1e-4f)
    for (type in AffixType.entries) {
      (30..37).map { LootGenerator.affixRange(type, it, Rarity.RARE) }.zipWithNext { a, b -> assertTrue("$type $a $b", b.first >= a.first && b.last >= a.last) }
    }
    for (type in listOf(AffixType.MAX_HP, AffixType.ARMOUR)) for (l in 35..37) {
      fun mid(i: Int) = LootGenerator.affixRange(type, i, Rarity.RARE).let { (it.first + it.last) / 2f }
      val step = mid(l) / mid(l - 1)
      assertTrue("$type iLvl $l grows by $step", step in 1.02f..1.12f)
    }
    assertEquals(50, LootFilter.MAX_ITEM_LEVEL) // Session 69
    val r = Random(5)
    val got = List(400) { GameEngine.lootLevel(EnemyType.SUN_FALCONER, r, bonus = ClockworkBelfry.GARRISON_BONUS) }
    assertTrue(got.all { it in 34..37 } && 37 in got && 34 in got)
    assertTrue(List(400) { GameEngine.lootLevel(EnemyType.BELFRY_MASTER, r) }.all { it in 34..37 })
  }

  @Test fun theCeilingRisesOnlyInTheBelfry() {
    val g = engine(climber())
    assertEquals(34, g.hero.itemCeiling)
    g.placeHero(g.world.spire(com.example.froddom.engine.SunstoneApproach.BELFRY_RETURN))
    assertTrue(g.enterBelfry())
    g.tick(0.05f)
    assertEquals(37, g.hero.itemCeiling)
    g.clear(keep = g.corvus)
    g.fell(g.corvus)
    val gear = g.drops.mapNotNull { it.item }.filter { it.slot in Slot.GEAR && it.unique == null }
    assertTrue(gear.isNotEmpty())
    gear.forEach { assertTrue("${it.name} iLvl ${it.itemLevel}", it.itemLevel in 34..37) }
  }

  // ---- 3. The Clockwork Belfry ----

  @Test fun theGateOpensWhenTheGateCaptainFalls() {
    val g = engine(climber(Act3State(ascended = true)))
    g.placeHero(g.world.spire(com.example.froddom.engine.SunstoneApproach.BELFRY_RETURN))
    assertFalse(g.enterBelfry())
    assertTrue(g.toasts().any { it == Act3State.BELFRY_SEALED })
    assertFalse(g.areaUnlocked(ResetArea.BELFRY))
    g.fell(g.gateCaptain)
    assertTrue(g.enterBelfry())
    assertEquals(Zone.CLOCKWORK_BELFRY, g.zone)
    assertTrue(Waystone.CLOCKWORK_BELFRY in g.hero.waystones)
    assertTrue(g.areaUnlocked(ResetArea.BELFRY))
  }

  @Test fun theBelfryWaystoneTravelsBothWays() {
    assertEquals(listOf(Waystone.SUNSTONE_APPROACH, Waystone.CLOCKWORK_BELFRY, Waystone.GILDED_MEWS, Waystone.SPIRE_SUMMIT), Waystone.inTab(ActTab.ACT_III))
    assertEquals(34..37, Waystone.levels(Waystone.CLOCKWORK_BELFRY))
    val g = engine(climber())
    g.placeHero(g.world.spire(com.example.froddom.engine.SunstoneApproach.BELFRY_RETURN))
    assertNotNull(Waystone.travelBlocker(g.hero, Waystone.CLOCKWORK_BELFRY))
    g.enterBelfry()
    g.placeHero(g.world.waystoneArrival(Waystone.CLOCKWORK_BELFRY))
    assertTrue(g.travel(Waystone.SUNSTONE_APPROACH))
    assertEquals(Zone.SUNSTONE_APPROACH, g.zone)
    assertTrue(g.travel(Waystone.CLOCKWORK_BELFRY))
    assertEquals(Zone.CLOCKWORK_BELFRY, g.zone)
  }

  @Test fun everythingInTheBelfryCanBeReachedOnFoot() {
    val w = World(3)
    val from = w.belfryArrival
    val here = w.fixedNpcs.filter { w.zoneAt(it.pos) == Zone.CLOCKWORK_BELFRY }
    assertEquals(3, here.count { it.kind == NpcKind.CHIME_BELL })
    for (n in here) assertTrue("${n.kind}", w.walkable(from, n.pos))
    for ((t, p) in ClockworkBelfry.CAMPS + (EnemyType.BELFRY_MASTER to ClockworkBelfry.CORVUS)) {
      assertTrue("$t at $p", w.walkable(from, w.belfry(p)) && w.resolve(w.belfry(p), t.radius).dist(w.belfry(p)) < 0.05f)
    }
    for (x in 0 until ClockworkBelfry.W.toInt()) for (y in 0 until ClockworkBelfry.H.toInt()) {
      assertEquals("$x, $y", ClockworkBelfry.ground.at(x, y) == SpireGround.Kind.FLOOR, w.isCryptFloor(World.BELFRY_X.toInt() + x, y))
    }
    // The foot of the tower and the landing are clear of the garrison's eyes and of blades.
    for ((t, p) in ClockworkBelfry.CAMPS) assertTrue("$t at $p", p.dist(ClockworkBelfry.ARRIVAL) > t.aggroRange && !w.onLanding(w.belfry(p)))
    for (t in w.tracks) assertFalse(w.onLanding(t.from) || w.onLanding(t.to))
  }

  @Test fun theGarrisonStandsThreeLevelsHigher() {
    val g = engine(climber())
    assertTrue(g.belfryGarrison().all { it.level in 34..37 && !it.inCellar && it.hp == it.maxHp })
    assertEquals(37, g.corvus.level)
    assertEquals(setOf(EnemyType.SUN_FALCONER, EnemyType.BELL_WARDEN, EnemyType.HIGHREACH_CROSSBOW, EnemyType.BELFRY_MASTER), g.belfryGarrison().map { it.type }.toSet())
    assertTrue(g.garrison().all { it.level in 31..34 })
  }

  @Test fun theMidSpireLandingIsSafe() {
    val g = engine(climber())
    g.placeHero(g.world.belfry(ClockworkBelfry.HEARTH) + Vec2(0f, 1f))
    g.tick(0.05f)
    assertTrue(g.inHaven)
    val e = g.belfryGarrison().first()
    for ((p, side) in listOf(Vec2(36f, 54f) to -1, Vec2(36f, 64f) to 1)) {
      e.pos = g.world.belfry(p)
      e.state = AiState.CHASE
      g.tick(0.05f)
      assertFalse(g.world.onLanding(e.pos))
      assertTrue("it is put out on its own side", if (side < 0) e.pos.y < 53.5f else e.pos.y > 64.5f)
    }
    assertEquals(g.hp, g.stats.maxHp.toFloat(), 0.5f)
  }

  // ---- 4. Belfry Master Corvus ----

  /** Alone with Corvus on the crown, the hero unkillable; [n] seconds of his fight as (attack, seconds it wound up). */
  private fun duel(act3: Act3State, health: Float, seconds: Float, at: (GameEngine) -> Unit = {}): List<AttackKind> {
    val g = engine(climber(act3.climb(), level = 38)) // Session 79: on his level, or his first dash ends an unarmoured hero
    val c = g.corvus
    g.placeHero(g.world.belfry(ClockworkBelfry.CORVUS) + Vec2(0f, 4f))
    g.clear(keep = c)
    val seen = ArrayList<AttackKind>()
    var last: AttackKind? = null
    repeat((seconds / dt).toInt()) {
      g.hp = g.stats.maxHp.toFloat()
      c.hp = c.maxHp * health
      g.update(dt, Vec2.ZERO, false)
      val now = if (c.state == AiState.WINDUP) c.pendingAttack else null
      if (now != null && now != last) seen += now else if (now != null && c.stateJustBegan(last)) seen += now
      last = now
      at(g)
    }
    return seen
  }
  private fun Enemy.stateJustBegan(last: AttackKind?) = last == null

  @Test fun corvusWeavesDashesWithTimedChimes() {
    val silent = ascentDone.copy(bellMask = 7)
    val fresh = duel(silent, 1f, 12f)
    assertEquals(listOf(AttackKind.TALON_DASH, AttackKind.TALON_DASH, AttackKind.BELL_CHIME), fresh.take(3))
    assertEquals(AttackKind.TALON_DASH, fresh[3])
    assertFalse(AttackKind.CHIME_ECHO in fresh)
    val hurt = duel(silent, 0.4f, 12f)
    assertEquals(listOf(AttackKind.TALON_DASH, AttackKind.TALON_DASH, AttackKind.TALON_DASH, AttackKind.BELL_CHIME, AttackKind.CHIME_ECHO), hurt.take(5))
    // While a Chime-Bell rings, the Great Bell answers from the first.
    val rung = duel(ascentDone.copy(bellMask = 3), 1f, 12f)
    assertEquals(listOf(AttackKind.TALON_DASH, AttackKind.TALON_DASH, AttackKind.BELL_CHIME, AttackKind.CHIME_ECHO), rung.take(4))
  }

  @Test fun theChimeAndItsEchoCanBothBeStoodClearOf() {
    // The two rings leave a way through: the echo's safe middle lies inside the chime, and there is time to walk between them.
    val step = CorvusFight.CHIME_RADIUS + GameEngine.HERO_RADIUS - CorvusFight.ECHO_INNER
    assertTrue(step > 0f && step / 3.4f < CorvusFight.ECHO_WINDUP - 0.4f)
    assertFalse(CorvusFight.echoStrikes(2f))
    assertTrue(CorvusFight.echoStrikes(5f))
    assertFalse(CorvusFight.echoStrikes(8f))
    assertTrue(CorvusFight.CHIME_WINDUP >= 0.9f && CorvusFight.CHAINED_WINDUP >= 0.35f)
  }

  @Test fun corvusStandsHisGroundsAndRestsBetweenRuns() {
    var idle = 0f
    var longest = 0f
    duel(ascentDone.copy(bellMask = 7), 1f, 14f) { g ->
      val c = g.corvus
      assertTrue("he keeps to the tower: ${c.pos}", g.world.isCryptFloor(c.pos.x.toInt(), c.pos.y.toInt()))
      idle = if (c.state == AiState.CHASE) idle + dt else 0f
      longest = maxOf(longest, idle)
    }
    assertTrue("breather $longest", longest > 1.4f)
  }

  @Test fun aDeathResetsCorvus() {
    val g = engine(climber(ascentDone.climb()))
    g.clear(keep = g.corvus)
    g.placeHero(g.corvus.pos + Vec2(0f, 4f))
    g.corvus.hp = g.corvus.maxHp * 0.3f
    g.tick(0.3f)
    g.hurtHero(1e9f, null)
    g.tick(GameEngine.RESPAWN_DELAY + 0.2f)
    assertEquals(g.corvus.maxHp, g.corvus.hp, 0.5f)
    assertEquals(AiState.IDLE, g.corvus.state)
    assertNull(g.corvus.pendingAttack)
  }

  // ---- 5. Quest XI ----

  @Test fun theResonantChimeFromFirstWordToReward() {
    val early = engine(climber(ascentDone.copy(ascent = QuestStage.READY_TO_TURN_IN)))
    assertFalse("only after Quest X", early.acceptChime())
    val g = engine(climber())
    assertTrue(g.acceptChime())
    assertEquals(QuestStage.ACTIVE, g.hero.act3.chime)
    assertNull(g.turnInChime())
    g.placeHero(g.world.spire(com.example.froddom.engine.SunstoneApproach.BELFRY_RETURN))
    g.enterBelfry()
    assertFalse("guarded", g.stillBell(0))
    g.belfryGarrison().forEach { if (it !== g.corvus) { it.hp = 0f; it.state = AiState.DEAD; it.respawnTimer = Float.POSITIVE_INFINITY } }
    for (i in 0 until Act3State.BELLS) {
      g.placeHero(g.world.belfry(ClockworkBelfry.BELLS[i]) + Vec2(0f, 0.8f))
      g.interact()
      assertTrue("bell $i", g.hero.act3.bellStilled(i))
    }
    assertTrue(g.hero.act3.greatBellSilent)
    assertTrue(g.events.filterIsInstance<GameEvent.Banner>().any { "Great Bell" in it.title })
    assertEquals(QuestStage.ACTIVE, g.hero.act3.chime)
    g.fell(g.corvus)
    assertEquals(QuestStage.READY_TO_TURN_IN, g.hero.act3.chime)
    val gold = g.hero.gold
    val reward = g.turnInChime()!!
    assertTrue(reward.rarity >= Rarity.RARE)
    if (reward.unique == null) assertEquals(Act3State.CHIME_ITEM_LEVEL, reward.itemLevel)
    assertEquals(gold + Act3State.CHIME_GOLD, g.hero.gold)
    assertEquals(QuestStage.COMPLETE, g.hero.act3.chime)
    assertEquals(g.hero.act3, SaveCodec.decode(SaveCodec.encode(g.hero))!!.act3)
  }

  @Test fun olderActThreeSavesStillLoad() {
    val old = Act3State.decode("true,COMPLETE,7,true")
    assertEquals(ascentDone, old)
    assertTrue(old.belfryOpen)
    assertEquals(QuestStage.NOT_STARTED, old.chime)
    assertEquals(Act3State(), Act3State.decode("nonsense"))
    assertEquals(ascentDone, Act3State.decode("true,COMPLETE,7,true,x,y,z,w"))
  }

  @Test fun theBelfryResetsAndKeepsItsSilence() {
    val g = engine(climber(ascentDone.copy(bellMask = 7, corvusSlain = true).climb()).attune(Waystone.CLOCKWORK_BELFRY))
    g.clear()
    g.placeHero(g.world.waystoneArrival(Waystone.CLOCKWORK_BELFRY))
    g.tick(0.05f)
    assertTrue(g.resetArea(ResetArea.BELFRY))
    assertTrue(g.belfryGarrison().all { it.alive })
    assertFalse(g.garrison().any { it.alive })
    assertTrue(g.hero.act3.greatBellSilent)
  }
}
