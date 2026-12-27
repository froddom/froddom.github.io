package com.example.froddom

import com.example.froddom.domain.Act2State
import com.example.froddom.domain.Act3State
import com.example.froddom.domain.Act4State
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.SkillSlot
import com.example.froddom.domain.Waystone
import com.example.froddom.engine.AiState
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.ClockworkBelfry
import com.example.froddom.engine.CorvusFight
import com.example.froddom.engine.Deepdelve
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.GildedMews
import com.example.froddom.engine.Hit
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.ObstacleKind
import com.example.froddom.engine.RunesawHalls
import com.example.froddom.engine.SunstoneApproach
import com.example.froddom.engine.TrackKind
import com.example.froddom.engine.TrackTrap
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import com.example.froddom.ui.SpriteId
import com.example.froddom.ui.SpriteManifest
import kotlin.math.PI
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Session 88: the Act II and III playtest fixes: parked sawblades, slots from wall to wall, archways in their walls, pendulums under arches of their own, bodies that stay on the
 * floor, a Town Portal to the right Act's hub, no hearth in the Belfry, and guards of a finished objective that stay down.
 */
class Session88Test {
  private val dt = 1f / 60f
  private val w = World(3)
  private val deepDone = Act2State(descentOpen = true, introSeen = true, lantern = QuestStage.COMPLETE, ambushes = 3, galleries = QuestStage.COMPLETE, geodes = 3, kragSlain = true)
  private val spireOpen = Act3State(ascended = true, ascent = QuestStage.COMPLETE, beaconMask = 7, captainSlain = true, climbed = true, chime = QuestStage.COMPLETE, bellMask = 7, corvusSlain = true)

  private fun engine(h: HeroState) = GameEngine(h, seed = 11L, championOdds = ChampionOdds.NONE, wandererChance = 0f)
  private fun hero88(c: HeroClass = HeroClass.PALADIN, a2: Act2State = deepDone, a3: Act3State = spireOpen) =
    hero(level = 38).copy(profile = hero().profile.copy(heroClass = c), act2 = a2, act3 = a3, act4 = Act4State(entered = true))
  private fun GameEngine.clear() = enemies.forEach { it.hp = 0f; it.state = AiState.DEAD; it.respawnTimer = Float.POSITIVE_INFINITY }
  private fun GameEngine.step(n: Int = 1) = repeat(n) { update(dt, Vec2.ZERO, false) }
  private val saws get() = w.tracks.filter { it.kind == TrackKind.DWARVEN_SAWBLADE }
  private val blades get() = w.tracks.filter { it.kind == TrackKind.SUN_PENDULUM }

  // ---- 1. Parked blades ----

  @Test fun aStoppedBladeStandsParkedInItsSlotAndItsTwinAtTheOtherEnd() {
    for (pair in w.tracks.filter { it.bank >= 0 }.groupBy { it.bank }.values) {
      assertEquals(2, pair.size)
      for (t in pair) {
        assertTrue("in its slot", abs(t.parked.dist(t.from) + t.parked.dist(t.to) - t.length) < 1e-3f)
        assertFalse(w.isSolidAt(t.parked))
      }
      assertTrue("one to either side", abs(pair[0].parked.x - pair[1].parked.x) > pair[0].length / 2f)
    }
    w.brakeMask = 1
    assertEquals(2, w.tracks.count { w.stilled(it) })
    w.brakeMask = 0
  }

  // ---- 2 and 3. The Root-Vaults' sawblades, and slots from wall to wall ----

  @Test fun theRootVaultsWheelsAreSawbladesHalfAsFastAgain() {
    assertTrue(w.tracks.none { it.kind == TrackKind.GEODE_WHEEL })
    val vault = w.tracks.filter { w.zoneAt(it.center) == Zone.PETRIFIED_VAULTS }
    assertEquals(2, vault.size)
    for (t in vault) {
      assertEquals(TrackKind.DWARVEN_SAWBLADE, t.kind)
      assertEquals(1.5f, t.speed / TrackKind.GEODE_WHEEL.speed, 0.01f)
    }
  }

  @Test fun everySlotRunsFromWallToWallSoNobodyWalksRoundABlade() {
    assertEquals(12, saws.size)
    for (t in saws) {
      val at = "${w.zoneAt(t.center)} ${t.center}"
      for ((end, out) in listOf(t.from to -1f, t.to to 1f)) {
        assertTrue("$at: rock past the end", w.isSolidAt(end + Vec2(out * 1.05f, 0f)))
        // No hero fits between the blade at the end of its slot and the rock.
        val hugging = w.resolve(end + Vec2(out * 0.9f, 0f), GameEngine.HERO_RADIUS)
        assertTrue("$at: a gap", hugging.dist(end) < t.kind.radius + GameEngine.HERO_RADIUS)
        for (dy in listOf(-0.7f, 0f, 0.7f)) assertTrue("$at: the rock is as deep as the blade", w.isSolidAt(end + Vec2(out * 1.05f, dy)))
      }
    }
  }

  /** With the slots' own rows walled up, nothing behind them can be reached: there is no other way in. */
  @Test fun theOnlyWayToWhatABladeGuardsLeadsAcrossItsSlot() {
    fun cutOff(from: Vec2, to: Vec2, rows: Set<Pair<IntRange, Int>>): Boolean {
      val seen = HashSet<Pair<Int, Int>>()
      val queue = ArrayDeque(listOf(from.x.toInt() to from.y.toInt()))
      while (queue.isNotEmpty()) {
        val (x, y) = queue.removeFirst()
        if (!seen.add(x to y)) continue
        for ((a, b) in listOf(x - 1 to y, x + 1 to y, x to y - 1, x to y + 1)) if (!w.isSolidTile(a, b) && rows.none { (r, row) -> b == row && a in r }) queue += a to b
      }
      return (to.x.toInt() to to.y.toInt()) !in seen
    }
    fun rows(z: Zone) = saws.filter { w.zoneAt(it.center) == z }
      .map { (it.from.x - 1f).toInt()..(it.to.x + 1f).toInt() to it.center.y.toInt() }
    fun check(z: Zone, from: Vec2, goals: List<Vec2>) {
      for (g in goals) assertTrue(w.walkable(from, g))
      for ((i, g) in goals.withIndex()) {
        val near = rows(z).sortedBy { abs(it.second - g.y) + abs((it.first.first + it.first.last) / 2f - g.x) }
        assertTrue("$z goal $i", cutOff(from, g, setOf(near[0])) && cutOff(from, g, setOf(near[1])) || z == Zone.PETRIFIED_VAULTS && cutOff(from, g, setOf(near[0])))
      }
    }
    check(Zone.CRYSTAL_GALLERIES, w.galleryArrival, Deepdelve.GEODES.take(2).map { w.gallery(it + Vec2(0f, 1.4f)) })
    check(Zone.PETRIFIED_VAULTS, w.vaultsArrival, listOf(Vec2(26f, 9f), Vec2(26f, 41f)).map(w::vaults))
    check(Zone.RUNESAW_HALLS, w.hallsArrival, listOf(Vec2(26f, 7f), Vec2(26f, 46f), Vec2(53f, 8f)).map(w::halls))
  }

  // ---- 4. Archways ----

  @Test fun everyArchwayInANorthWallHasItsThresholdOnTheFootOfThatWall() {
    val gates = setOf(NpcKind.GALLERY_TUNNEL, NpcKind.FOUNDRY_GATE, NpcKind.HIGHROAD_GATE, NpcKind.BELFRY_GATE, NpcKind.MEWS_GATE, NpcKind.SUMMIT_GATE, NpcKind.THRONE_GATE, NpcKind.VAULTS_GATE)
    for (seed in 1..6) {
      val world = World(seed)
      val spots = world.fixedNpcs.filter { it.kind in gates }.map { it.kind.name to it.pos } + world.fixedObstacles.filter { it.kind == ObstacleKind.PETRIFIED_ARCH }.map { it.kind.name to it.pos }
      assertEquals(gates.size + 4, spots.size)
      for ((name, p) in spots) {
        val floor = p.y - p.y.toInt()
        assertTrue("$name $p stands $floor out from the wall", floor in 0f..0.1f)
        for (dx in listOf(-0.9f, 0f, 0.9f)) assertTrue("$name $p: wall behind it", world.isSolidAt(p + Vec2(dx, -0.5f)) && !world.isSolidAt(p + Vec2(dx, 0.5f)))
      }
    }
  }

  @Test fun theMovedGatesAreStillInReach() {
    for (at in listOf(w.vaults(Deepdelve.VAULT_THRONE_GATE), w.mycelium(Deepdelve.VAULTS_GATE), w.mews(GildedMews.SUMMIT_GATE), w.spire(SunstoneApproach.BELFRY_GATE), w.hold(Deepdelve.GALLERY_TUNNEL))) {
      val front = w.resolve(at + Vec2(0f, 0.8f), GameEngine.HERO_RADIUS)
      assertFalse(w.isSolidAt(front))
      assertTrue("$at", front.dist(at) < GameEngine.TALK_RADIUS)
    }
  }

  // ---- 5. Pendulums ----

  @Test fun everyPendulumSwingsInPlaceUnderAnArchwayOnSolidFloor() {
    assertTrue(blades.size >= 30)
    for (t in blades) {
      assertEquals("a swing, not a journey", 2.5f, t.length, 0.01f)
      assertEquals(2, t.posts.size)
      assertTrue("its pivot is over the middle of the arch", ((t.posts[0] + t.posts[1]) * 0.5f).dist(t.center) < 1e-3f)
      for (post in t.posts) assertTrue("$post is solid", w.fixedObstacles.any { it.kind == ObstacleKind.SUN_POST && it.pos.dist(post) < 1e-3f })
      for (k in 0..24) assertFalse("over open sky at ${t.center}", w.isSolidAt(t.from + (t.to - t.from) * (k / 24f)))
      // Its middle is the same at every swing, and it hangs at either end, as a pendulum does.
      assertTrue(t.posAt(t.period * 0.25f - t.offset + t.period * 9f).dist(t.center) < 0.02f)
      val quarter = t.period / 40f
      val atEnd = t.posAt(t.period * 9f - t.offset).dist(t.posAt(t.period * 9f - t.offset + quarter))
      val atBottom = t.posAt(t.period * 9.25f - t.offset).dist(t.posAt(t.period * 9.25f - t.offset + quarter))
      assertTrue("$atEnd $atBottom", atBottom > atEnd * 5f)
      assertTrue("the chain reaches", TrackTrap.PIVOT > t.length / 2f + 1f)
    }
    for (id in listOf(SpriteId.SUN_LINTEL, SpriteId.SUN_POST, SpriteId.SUN_BEAM)) assertNotNull(SpriteManifest.frames[id.base])
  }

  @Test fun aWalkwaysArchLeavesNoWayRoundItsBlade() {
    for (t in blades) {
      val across = t.posts.map { p -> p to (p - t.center).normalized() }
      if (across.any { (p, out) -> !w.isSolidAt(p + out * 0.5f) }) continue // the arcades on the open terraces
      for ((post, out) in across) assertTrue("${t.center}", w.isSolidAt(post + out * 0.3f))
    }
  }

  // ---- 6. Nobody leaves the floor ----

  @Test fun aSlideNeverCrossesAWallOrTheOpenSky() {
    val r = 0.45f
    val spots = listOf(w.spire(Vec2(24f, 26f)), w.spire(Vec2(55f, 26f)), w.spire(Vec2(39f, 14.5f)), w.belfry(Vec2(36f, 96f)), w.mews(Vec2(46f, 31f)), w.vaults(Vec2(26f, 13f)), w.halls(Vec2(26f, 12f)))
    for (from in spots) for (k in 0 until 48) for (reach in listOf(0.6f, 2.6f, 6f, 12f)) {
      val to = w.slide(from, from + Vec2.fromAngle(k * PI.toFloat() / 24f, reach), r)
      assertFalse("$from $k $reach -> $to", w.isSolidAt(to))
      assertTrue(w.walkable(from, to))
      assertTrue("no further than it was thrown", to.dist(from) < reach + 0.8f)
    }
  }

  @Test fun aSmashCannotKnockAFoeOffTheBridge() {
    val g = engine(hero88(HeroClass.TEDDY_GUARDIAN))
    g.clear()
    val e = g.garrison().first { it.type == EnemyType.BELL_WARDEN }
    val edge = g.world.spire(Vec2(24f, 24f + e.type.radius + 0.02f))
    repeat(40) {
      g.placeHero(g.world.spire(Vec2(24f, 25.8f)))
      e.state = AiState.CHASE
      e.hp = e.maxHp * 50f
      e.pos = edge
      g.useSkill(SkillSlot.SKILL_1)
      g.step(12)
      assertFalse("${e.pos}", g.world.isSolidAt(e.pos))
      assertTrue(g.world.resolve(e.pos, e.type.radius).dist(e.pos) < 0.1f)
    }
  }

  /** Falconers, crossbows, newts and bats have moves of their own, and used to make them straight through walls. */
  @Test fun noCreatureEverStandsOffTheFloorWhileItHunts() {
    val hunts = listOf(
      Vec2(24f, 26f) to w::spire, Vec2(39f, 14.6f) to w::spire, Vec2(39f, 34f) to w::spire, Vec2(55f, 26f) to w::spire, Vec2(36f, 71f) to w::belfry, Vec2(17f, 83f) to w::belfry,
      Vec2(31f, 16f) to w::mews, Vec2(46f, 31f) to w::mews, Vec2(26f, 13f) to w::halls, Vec2(26f, 13f) to w::vaults, Vec2(31f, 14.5f) to w::wilds,
    )
    for ((at, to) in hunts) {
      val g = engine(hero88())
      val stand = to(at)
      g.placeHero(stand)
      val pack = g.enemies.filter { it.alive && it.type.speed > 0f && !it.pooled && it.home.dist(stand) < 16f }.sortedBy { it.home.dist(stand) }.take(12)
      assertTrue("$at", pack.isNotEmpty())
      repeat(600) { i ->
        pack.forEach { if (it.state == AiState.IDLE || it.state == AiState.RETURN) it.state = AiState.CHASE }
        g.hp = g.stats.maxHp.toFloat()
        if (i % 40 == 0) g.placeHero(stand)
        g.step()
        for (e in pack) assertFalse("${e.type} at ${e.pos}, hunting at $stand", e.alive && g.world.isSolidAt(e.pos))
      }
    }
  }

  // ---- 7. The Town Portal ----

  @Test fun aPortalLeadsToTheHubOfItsOwnActAndBackToTheSpot() {
    val spots = listOf<Triple<(World) -> Vec2, Waystone, String>>(
      Triple({ it.spire(Vec2(38f, 26f)) }, Waystone.SUNSTONE_APPROACH, "the Hearth Outpost"),
      Triple({ it.belfryArrival }, Waystone.SUNSTONE_APPROACH, "the Hearth Outpost"),
      Triple({ it.mewsArrival }, Waystone.SUNSTONE_APPROACH, "the Hearth Outpost"),
      Triple({ it.summitArrival }, Waystone.SUNSTONE_APPROACH, "the Hearth Outpost"),
      Triple({ it.starRoadArrival }, Waystone.STARFALL_SANCTUM, "the Astronomer's Lee"),
      Triple({ it.wildsArrival }, Waystone.DEEPDELVE, "Deepdelve Lantern-Hold"),
      Triple({ it.cryptArrival }, Waystone.OAKHAVEN, "Oakhaven Watch"),
    )
    for ((at, hub, name) in spots) {
      val g = engine(hero88())
      g.clear()
      g.placeHero(at(g.world))
      g.step()
      val zone = g.zone
      assertNull("$zone", g.townPortalBlocker())
      assertTrue(g.openTownPortal())
      assertEquals(name, g.portalHub)
      assertEquals(hub, g.world.heroPortalHub)
      assertEquals("the same hub as a death's", hub, g.wakeHub)
      val from = g.pos
      assertTrue(g.takeFieldPortal())
      g.step()
      assertTrue("$zone: in the hub", if (hub == Waystone.SUNSTONE_APPROACH) g.world.inOutpost(g.pos) else if (hub == Waystone.STARFALL_SANCTUM) g.world.inLee(g.pos) else g.zone.safe)
      assertTrue(g.inHaven)
      val back = g.world.npcs.single { it.kind == NpcKind.RETURN_PORTAL }
      assertTrue("on open floor", !g.world.isSolidAt(back.pos) && g.world.fixedNpcs.none { it.pos.dist(back.pos) < 1.6f } && g.pos.dist(back.pos) < GameEngine.TALK_RADIUS)
      assertTrue(g.takeReturnPortal())
      assertEquals(zone, g.zone)
      assertTrue("the exact spot", g.pos.dist(from) < 0.05f)
    }
  }

  @Test fun noPortalIsOpenedInsideAHubItWouldLeadTo() {
    val g = engine(hero88())
    g.placeHero(g.world.spireArrival)
    assertNotNull(g.townPortalBlocker())
    g.placeHero(g.world.starfallArrival)
    assertNotNull(g.townPortalBlocker())
  }

  // ---- 8. The Belfry's hearth ----

  @Test fun noHearthBurnsInTheClockworkBelfry() {
    val hearths = w.fixedNpcs.filter { it.kind == NpcKind.CAMPFIRE }
    assertTrue(hearths.none { w.zoneAt(it.pos) == Zone.CLOCKWORK_BELFRY })
    assertTrue("the Outpost keeps its own", hearths.any { w.inOutpost(it.pos) })
    assertTrue("the landing is still a haven with a stash", w.onLanding(w.belfry(ClockworkBelfry.STASH)))
  }

  // ---- 9. Guards of a finished objective ----

  private fun GameEngine.die() {
    hp = 1f
    var n = 0
    hurtHero(1e9f, null)
    while (heroDead) { assertTrue(n++ < 1200); step() }
  }

  private fun List<Enemy>.near(at: Vec2, reach: Float) = filter { it.home.dist(at) < reach && it.type.speed > 0f && !it.type.isBoss }

  @Test fun guardsOfAFinishedObjectiveStayDownWhenTheHeroWakes() {
    class Case(val a2: Act2State, val a3: Act3State, val at: (World) -> Vec2, val pack: (GameEngine) -> List<Enemy>, val spots: (World) -> List<Vec2>, val reach: Float)
    val young = spireOpen.copy(chime = QuestStage.ACTIVE, corvusSlain = false)
    val cases = listOf(
      Case(deepDone, young.copy(bellMask = 3), { it.belfryArrival }, { it.belfryGarrison() - it.corvus }, { x -> ClockworkBelfry.BELLS.map(x::belfry) }, ClockworkBelfry.BELL_GUARD),
      Case(deepDone, spireOpen.copy(ascent = QuestStage.ACTIVE, beaconMask = 3, captainSlain = false), { it.spireArrival }, { it.garrison() - it.gateCaptain }, { x -> SunstoneApproach.BEACONS.map(x::spire) }, SunstoneApproach.BEACON_GUARD),
      Case(deepDone, spireOpen.copy(mews = QuestStage.ACTIVE, standardMask = 3), { it.mewsArrival }, { it.mewsGarrison() - it.ysolde }, { x -> GildedMews.STANDARDS.map(x::mews) }, GildedMews.STANDARD_GUARD),
      Case(deepDone.copy(halls = QuestStage.ACTIVE, brakeMask = 3), spireOpen, { it.hallsArrival }, { it.hallsGarrison() - it.hrungar }, { x -> RunesawHalls.BRAKES.map(x::halls) }, RunesawHalls.BRAKE_GUARD),
      Case(deepDone.copy(vaults = QuestStage.ACTIVE, sealMask = 3), spireOpen, { it.vaultsArrival }, { it.deepResidents() }, { x -> Deepdelve.SEALS.map(x::vaults) }, Deepdelve.SEAL_GUARD),
    )
    for (c in cases) {
      val g = engine(hero88(a2 = c.a2, a3 = c.a3))
      g.clear()
      g.placeHero(c.at(g.world))
      g.step()
      val hunting = g.zone
      g.die()
      val spots = c.spots(g.world)
      val pack = c.pack(g)
      for (i in 0..1) pack.near(spots[i], c.reach).let { p ->
        assertTrue("$hunting $i has guards", p.isNotEmpty())
        assertTrue("$hunting $i: ${p.filter { it.alive }.map { it.type }}", p.none { it.alive })
      }
      val left = pack.near(spots[2], c.reach).filter { e -> spots.take(2).none { it.dist(e.home) < c.reach } }
      assertTrue("$hunting: the last one's are back", left.isNotEmpty() && left.all { it.alive })
      g.step(120)
      assertTrue("and none gets up by itself", (0..1).all { i -> pack.near(spots[i], c.reach).none { it.alive } })
      // A rest still stirs the wilds, to be hunted again.
      g.rest()
      assertTrue(pack.near(spots[0], c.reach).all { it.alive })
    }
  }

  @Test fun aShatteredGeodeIsStillShatteredAfterADeath() {
    val g = engine(hero88(a2 = Act2State(descentOpen = true, introSeen = true, lantern = QuestStage.COMPLETE, ambushes = 3, galleries = QuestStage.ACTIVE, geodes = 1)))
    val (first, second) = g.geodes()
    g.damageEnemy(first, Hit(1e8f, false), lifeOnHit = false)
    assertFalse(first.alive)
    g.placeHero(g.world.galleryArrival)
    g.step()
    g.die()
    assertFalse(first.alive)
    assertTrue(second.alive)
  }

  // ---- C. Corvus, as he is ----

  /** Printed for the session's report, and pinned: nothing here was changed. */
  @Test fun corvusIsLeftExactlyAsHeWas() {
    val g = engine(hero88(a3 = spireOpen.copy(corvusSlain = false)))
    val c = g.corvus
    println("CORVUS lv ${c.level} rank ${c.rank} hp ${c.maxHp} damage ${c.damage} might ${c.might} armour ${c.type.armour} toughness ${c.type.toughness} typeMight ${c.type.might} speed ${c.type.speed}")
    println("CORVUS reference hp ${com.example.froddom.engine.CombatEngine.referenceHeroHp(c.level)} melee ${c.damage} dash ${c.damage * CorvusFight.DASH_HIT}")
    for (k in listOf(com.example.froddom.engine.AttackKind.BELL_CHIME, com.example.froddom.engine.AttackKind.CHIME_ECHO)) println("CORVUS $k ${com.example.froddom.engine.CombatEngine.bossSlamHit(k, c.level) * c.might}")
    assertEquals(37, c.level)
    assertEquals(listOf(4300, 84, 320), listOf(c.type.baseHp, c.type.baseDamage, c.type.armour))
    assertEquals(0.5f, CorvusFight.HURT, 0f)
    assertEquals(0.85f, CorvusFight.DASH_HIT, 0f)
  }
}
