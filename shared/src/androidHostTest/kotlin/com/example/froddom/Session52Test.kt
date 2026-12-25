package com.example.froddom

import com.example.froddom.domain.Act2State
import com.example.froddom.domain.ActPacing
import com.example.froddom.domain.ActTab
import com.example.froddom.domain.DevPreset
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.ResetArea
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.Waystone
import com.example.froddom.engine.AiState
import com.example.froddom.engine.AttackKind
import com.example.froddom.engine.Bestiary
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.Deepdelve
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.GameEvent
import com.example.froddom.engine.HazardKind
import com.example.froddom.engine.Hit
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.ProjectileKind
import com.example.froddom.engine.TrapPhase
import com.example.froddom.engine.Traps
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.VesperaPose
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import com.example.froddom.ui.CreatureArt
import com.example.froddom.ui.SpriteId
import com.example.froddom.ui.SpriteManifest
import java.io.File
import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Session 52: Vespera's cast and lunge sprites, the Petrified Root-Vaults and their Wardens (Quest VIII), and the Hollow Throne's four
 * islands, Tendril guards, pulses and Void-Surge.
 */
class Session52Test {
  private val root: File = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "gradle.properties").exists() && File(it, "shared").isDirectory }
  private val drawables = File(root, "shared/src/commonMain/composeResources/drawable")

  private fun engine(h: HeroState, odds: ChampionOdds = ChampionOdds.NONE) = GameEngine(h, seed = 11L, championOdds = odds, wandererChance = 0f)
  private fun GameEngine.tick(n: Int = 1, move: Vec2 = Vec2.ZERO) = repeat(n) { update(0.05f, move, false) }
  private fun GameEngine.slayIt(e: Enemy) = damageEnemy(e, Hit(1e9f, false), lifeOnHit = false)
  private fun GameEngine.heal() { hp = stats.maxHp.toFloat() }
  private fun GameEngine.quiet(vararg keep: Enemy) =
    enemies.forEach { e -> if (keep.none { it === e }) { e.hp = 0f; e.state = AiState.DEAD; e.respawnTimer = Float.POSITIVE_INFINITY } }
  private fun GameEngine.use(kind: NpcKind, id: Int? = null) {
    val n = world.npcs.first { it.kind == kind && world.zoneAt(it.pos).isDeep && (id == null || it.id == id) }
    placeHero(n.pos + Vec2(0f, 1f))
    interact()
  }

  private val drained = Act2State(
    descentOpen = true, introSeen = true, lantern = QuestStage.COMPLETE, ambushes = 3, galleries = QuestStage.COMPLETE, geodes = 3, kragSlain = true,
    mycelium = QuestStage.COMPLETE, valveMask = 7,
  )
  private val atThrone = drained.copy(vaults = QuestStage.COMPLETE, sealMask = 7, throne = QuestStage.ACTIVE)

  // ============================================================== 1. The six sprites

  @Test fun allSixNewSpritesAreSlicedAtTheirSizeAsLossyWebP() {
    val sizes = mapOf(
      SpriteId.VESPERA_CAST to ("sprite_boss_vespera_cast" to 200), SpriteId.VESPERA_LUNGE to ("sprite_boss_vespera_lunge" to 200),
      SpriteId.AMBER_CHRYSALIS to ("sprite_prop_amber_chrysalis" to 160), SpriteId.BROODGUARD to ("sprite_enemy_broodguard" to 160),
      SpriteId.SPORE_STALKER to ("sprite_enemy_spore_stalker" to 160), SpriteId.PETRIFIED_ARCH to ("sprite_prop_petrified_arch" to 160),
    )
    for ((id, want) in sizes) {
      val (name, px) = want
      assertEquals(name, id.base)
      val f = SpriteManifest.frames.getValue(name)
      assertEquals(name, px, maxOf(f.width, f.height))
      val bytes = File(drawables, "$name.webp").readBytes()
      assertTrue("$name is a lossy WebP", String(bytes, Charsets.ISO_8859_1).let { it.startsWith("RIFF") && "VP8 " in it.take(400_000) && "VP8L" !in it })
    }
    for (sheet in listOf("vespera_cast", "vespera_lunge", "petrified_root_vaults")) {
      assertTrue(File(root, "raw_sprites/$sheet.png").exists())
      assertTrue(sheet, "\"$sheet\": (" in File(root, "tools/slice_sprites.py").readText())
    }
  }

  // ============================================================== 2. Vespera's poses

  private fun vesperaAwake(share: Float): GameEngine {
    val g = engine(hero(level = 30).copy(act2 = atThrone.copy(tendrils = 3)))
    g.quiet(g.vespera)
    g.placeHero(g.vespera.pos + Vec2(-4f, 0f))
    g.vespera.hp = g.vespera.maxHp * share
    return g
  }

  private fun GameEngine.vesperaSprite() = CreatureArt.of(vespera).sprite

  @Test fun vesperaWearsHerCastSpriteForLancesNovasAndBarragesAndHerIdleOneBetween() {
    for ((share, kinds) in listOf(0.9f to setOf(AttackKind.VENOM_LANCE), 0.5f to setOf(AttackKind.SPORE_NOVA, AttackKind.SHARD_BARRAGE))) {
      val g = vesperaAwake(share)
      assertEquals("asleep", SpriteId.VESPERA, g.vesperaSprite())
      val seen = mutableSetOf<AttackKind>()
      var idle = false
      repeat(400) {
        g.heal(); g.vespera.hp = g.vespera.maxHp * share
        g.tick()
        val v = g.vespera
        val kind = v.pendingAttack
        if (v.state == AiState.WINDUP && kind in kinds) {
          seen += kind!!
          assertEquals("$kind", SpriteId.VESPERA_CAST, g.vesperaSprite())
        } else if (v.state == AiState.CHASE && v.sinceAction > VesperaPose.HOLD) {
          idle = true
          assertEquals(SpriteId.VESPERA, g.vesperaSprite())
        }
      }
      assertEquals(kinds, seen)
      assertTrue(idle)
    }
  }

  @Test fun vesperaWearsHerLungeSpriteThroughTheWindUpAndTheLungeFacingItsWay() {
    for (side in listOf(-1f, 1f)) {
      val g = vesperaAwake(0.2f)
      g.placeHero(g.vespera.pos + Vec2(5f * side, 0f))
      var wound = false
      var flew = false
      repeat(300) {
        g.heal(); g.vespera.hp = g.vespera.maxHp * 0.2f
        g.tick()
        val v = g.vespera
        if (v.pendingAttack != AttackKind.SERPENT_LUNGE) return@repeat
        assertEquals(SpriteId.VESPERA_LUNGE, g.vesperaSprite())
        if (v.state == AiState.WINDUP) wound = true
        if (v.state == AiState.LUNGING) {
          flew = true
          // The renderer mirrors a sprite by its creature's facing: she must face the way she flies.
          assertTrue("faces her lunge", Vec2.fromAngle(v.facing).let { it.x * v.lungeDir.x + it.y * v.lungeDir.y } > 0.95f)
        }
      }
      assertTrue(wound && flew)
    }
  }

  // ============================================================== 3. The Petrified Root-Vaults

  @Test fun theVaultsLieBetweenTheMyceliumAndTheThrone() {
    val z = Zone.PETRIFIED_VAULTS
    assertEquals(27..29, z.levels)
    assertTrue(z.isDeep && z.underground && !z.safe)
    val g = engine(hero(level = 28).copy(act2 = drained))
    g.quiet()
    val w = g.world
    g.use(NpcKind.VAULTS_GATE)
    assertEquals(z, g.zone)
    g.use(NpcKind.THRONE_GATE)
    assertEquals("the archway is sealed", z, g.zone)
    assertTrue(g.events.any { it is GameEvent.Toast && "0 of 3" in it.text })
    g.use(NpcKind.VAULTS_EXIT)
    assertEquals(Zone.SUNKEN_MYCELIUM, g.zone)
    assertTrue("by the bridge's far landing", g.pos.dist(w.mycelium(Deepdelve.VAULTS_GATE)) < 4f)
    // Everything in it is on open floor, and there is a way to all of it.
    val spots = Deepdelve.SEALS.map { it + Vec2(0f, 1.6f) } + Deepdelve.VAULTS_CHESTS.map { it + Vec2(0f, 1f) } + Deepdelve.VAULTS_CAMPS.map { it.second } +
      listOf(Deepdelve.VAULT_THRONE_RETURN, Deepdelve.VAULTS_ARRIVAL)
    for (s in spots) {
      assertFalse("$s", w.isSolidAt(w.vaults(s)))
      assertTrue("a way to $s", w.walkable(w.vaultsArrival, w.vaults(s)))
    }
    assertEquals("archways", 4, w.fixedObstacles.count { it.kind.name == "PETRIFIED_ARCH" && w.zoneAt(it.pos) == z })
    assertTrue("mine workings", w.wallProps.count { it.zone == z } >= 6)
    assertEquals(w.vaultsBox, w.areaAt(w.vaultsArrival))
  }

  @Test fun theCanalUnderWaterKeepsTheVaultsShut() {
    val w = World(3)
    w.setValves(3)
    assertFalse(w.walkable(w.myceliumArrival, w.mycelium(Deepdelve.VAULTS_RETURN)))
    w.setValves(7)
    assertTrue(w.walkable(w.myceliumArrival, w.mycelium(Deepdelve.VAULTS_RETURN)))
  }

  @Test fun gearInTheVaultsRollsRightSkewedUnderItemLevel29() {
    val r = Random(5)
    for (t in listOf(EnemyType.BROODGUARD, EnemyType.SPORE_STALKER, EnemyType.ROOT_WARDEN)) {
      assertEquals(Zone.PETRIFIED_VAULTS, t.zone)
      val rolls = List(6000) { GameEngine.lootLevel(t, r) }
      assertEquals(29, rolls.max())
      assertEquals(24, rolls.min())
      assertTrue("the ceiling is rare", rolls.count { it == 29 } < rolls.size * 0.08)
      assertTrue("most land three or more below", rolls.count { it <= 26 } > rolls.size * 0.62)
    }
  }

  @Test fun itsChestsOpenOnceAndAreStockedAgainByAReset() {
    val g = engine(hero(level = 28).copy(act2 = drained, waystones = Waystone.entries.toSet()))
    g.quiet()
    val chests = g.world.npcs.filter { it.kind == NpcKind.TREASURE_CHEST && g.world.zoneAt(it.pos) == Zone.PETRIFIED_VAULTS }
    assertEquals(3, chests.size)
    for (c in chests) {
      assertEquals("ids are chest indices", c.pos, g.world.chests[c.id])
      g.placeHero(c.pos + Vec2(0f, 0.9f))
      g.interact()
      assertTrue(c.id in g.openedChests)
    }
    assertTrue(g.drops.isNotEmpty())
    // Another region laid out anew keeps them open (chest ids are indices, and these come first).
    g.placeHero(g.world.waystoneArrival(Waystone.BRIAR_CROSSING))
    assertTrue(g.resetArea(ResetArea.BRIAR))
    assertTrue(chests.all { it.id in g.openedChests && g.world.chests[it.id] == it.pos })
    g.placeHero(g.world.waystoneArrival(Waystone.PETRIFIED_VAULTS))
    assertTrue(g.resetArea(ResetArea.VAULTS))
    assertTrue(chests.none { it.id in g.openedChests })
  }

  // ============================================================== 4. Quest VIII: The Root-Vault Wardens

  @Test fun threeSealsShatteredOpenTheArchwayToTheThrone() {
    val g = engine(hero(level = 28).copy(act2 = drained))
    assertFalse("the Throne's quest waits for the Vaults'", g.acceptThrone())
    assertTrue(g.acceptVaults())
    assertFalse(g.acceptVaults())
    val seals = g.seals()
    assertEquals(3, seals.size)
    assertEquals(EnemyType.ROOT_WARDEN, g.rootWarden.type)
    assertTrue("an Elite", g.rootWarden.isElite && g.rootWarden.showsNameTag)
    for (s in seals) {
      val near = g.deepResidents().filter { it.alive && it.home.dist(s.home) < 9f }
      assertTrue("guarded by Broodguards", near.any { it.type.art == EnemyType.BROODGUARD })
      assertTrue("and Stalkers", near.any { it.type == EnemyType.SPORE_STALKER })
    }
    g.placeHero(g.world.vaultsArrival)
    // The Warden's own seal holds while he lives.
    val his = seals[Deepdelve.WARDEN_SEAL]
    g.slayIt(his)
    assertTrue(his.alive && his.hp == his.maxHp && g.sealWarded(his))
    g.slayIt(seals[0])
    assertEquals(1, g.hero.act2.seals)
    g.slayIt(g.rootWarden)
    assertFalse(g.sealWarded(his))
    g.slayIt(his)
    assertEquals(2, g.hero.act2.seals)
    assertFalse(g.hero.act2.throneOpen)
    assertFalse(g.enterThrone())
    // Two down survive a save, and just those two.
    val again = engine(SaveCodec.decode(SaveCodec.encode(g.hero))!!)
    assertEquals(listOf(false, true, false), again.seals().map { it.alive })
    assertEquals(QuestStage.ACTIVE, again.hero.act2.vaults)
    again.placeHero(again.world.vaultsArrival)
    again.slayIt(again.seals()[1])
    assertTrue(again.events.any { it is GameEvent.Banner && "Seals are broken" in it.title })
    assertEquals(QuestStage.READY_TO_TURN_IN, again.hero.act2.vaults)
    assertTrue(again.hero.act2.throneOpen)
    again.use(NpcKind.THRONE_GATE)
    assertEquals(Zone.HOLLOW_THRONE, again.zone)
    again.use(NpcKind.THRONE_EXIT)
    assertEquals(Zone.PETRIFIED_VAULTS, again.zone)
    val gold = again.hero.gold
    assertNotNull(again.turnInVaults())
    assertNull(again.turnInVaults())
    assertEquals(gold + Act2State.VAULTS_GOLD, again.hero.gold)
    assertTrue(again.acceptThrone())
  }

  @Test fun anOlderSaveKeepsItsWayToTheThroneAndIsOfferedTheVaults() {
    // A v0.51 line has fourteen fields.
    val old = Act2State.decode(atThrone.copy(vaults = QuestStage.NOT_STARTED, sealMask = 0).encode().split(",").take(14).joinToString(","))
    assertEquals(QuestStage.ACTIVE, old.throne)
    assertEquals(QuestStage.NOT_STARTED, old.vaults)
    assertEquals(0, old.sealMask)
    assertTrue(old.throneOpen)
    assertEquals(QuestStage.ACTIVE, old.acceptVaults().vaults)
    assertFalse(drained.throneOpen)
    val full = atThrone.copy(sealMask = 5)
    assertEquals(full, Act2State.decode(full.encode()))
  }

  // ============================================================== 5. Waystone, TESTING43, Region Reset, Bestiary

  @Test fun theVaultsAreOnTheWaystoneMenuTheTestersMapAndTheResetStrip() {
    val tab = Waystone.inTab(ActTab.ACT_II)
    assertEquals(tab.indexOf(Waystone.SUNKEN_MYCELIUM) + 1, tab.indexOf(Waystone.PETRIFIED_VAULTS))
    assertEquals(tab.indexOf(Waystone.HOLLOW_THRONE) - 1, tab.indexOf(Waystone.PETRIFIED_VAULTS))
    assertEquals(ActPacing.ACT_V_VAULTS, Waystone.levels(Waystone.PETRIFIED_VAULTS))
    assertEquals("saved ordinals never move", 11, Waystone.PETRIFIED_VAULTS.ordinal)
    val tester = DevPreset.newHero(HeroProfile("TESTING43", HeroClass.PALADIN))
    assertTrue(Waystone.PETRIFIED_VAULTS in tester.waystones)
    val older = tester.copy(waystones = tester.waystones - Waystone.PETRIFIED_VAULTS)
    assertTrue("an older tester gains it", Waystone.PETRIFIED_VAULTS in DevPreset.promote(older).waystones)
    assertTrue(ResetArea.VAULTS in ResetArea.inTab(ActTab.ACT_II))
    assertEquals(ResetArea.VAULTS, GameEngine.resetAreaOf(Zone.PETRIFIED_VAULTS))
    assertFalse(engine(hero(level = 28).copy(act2 = drained.copy(valveMask = 3, mycelium = QuestStage.ACTIVE))).areaUnlocked(ResetArea.VAULTS))
    assertTrue(engine(hero(level = 28).copy(act2 = drained)).areaUnlocked(ResetArea.VAULTS))
  }

  @Test fun aResetBringsBackTheWardenButNeverAShatteredSeal() {
    val g = engine(hero(level = 28).copy(act2 = drained.copy(vaults = QuestStage.ACTIVE, sealMask = 1), waystones = Waystone.entries.toSet()))
    g.quiet()
    g.placeHero(g.world.waystoneArrival(Waystone.PETRIFIED_VAULTS))
    assertTrue(g.resetArea(ResetArea.VAULTS))
    assertTrue(g.rootWarden.alive)
    assertEquals(listOf(false, true, true), g.seals().map { it.alive })
    g.rest()
    assertEquals(listOf(false, true, true), g.seals().map { it.alive })
  }

  @Test fun everyNewCreatureHasABestiaryPageAndItsOwnLook() {
    for (t in listOf(EnemyType.BROODGUARD, EnemyType.SPORE_STALKER, EnemyType.ROOT_WARDEN, EnemyType.AMBER_CHRYSALIS)) assertNotNull("$t", Bestiary.of(t))
    assertEquals(SpriteId.BROODGUARD, CreatureArt.of(EnemyType.BROODGUARD).sprite)
    assertEquals("in his own art since Session 80", SpriteId.GORRATH, CreatureArt.of(EnemyType.ROOT_WARDEN).sprite)
    assertEquals(SpriteId.SPORE_STALKER, CreatureArt.of(EnemyType.SPORE_STALKER).sprite)
    assertEquals(SpriteId.AMBER_CHRYSALIS, CreatureArt.of(EnemyType.AMBER_CHRYSALIS).sprite)
  }

  // ============================================================== 6. The Broodguard and the Stalker

  /** The hero in the nave with one creature of [type], [gap] tiles to its west. */
  private fun duel(type: EnemyType, gap: Float): Pair<GameEngine, Enemy> {
    val g = engine(hero(level = 28).copy(act2 = drained))
    val e = g.enemies.first { it.type == type && g.world.zoneAt(it.home) == Zone.PETRIFIED_VAULTS }
    g.quiet(e)
    e.home = g.world.vaults(Vec2(30f, 25f)); e.pos = e.home
    g.placeHero(e.pos + Vec2(-gap, 0f))
    return g to e
  }

  @Test fun aBroodguardTelegraphsItsShieldSlamThenThrowsTheHeroBack() {
    val (g, e) = duel(EnemyType.BROODGUARD, 2f)
    var warned = 0
    while (e.pendingAttack != AttackKind.SHIELD_SLAM && g.time < 6f) g.tick()
    assertEquals(AttackKind.SHIELD_SLAM, e.pendingAttack)
    assertNotNull("drawn on the ground", e.telegraph())
    while (e.pendingAttack == AttackKind.SHIELD_SLAM) { warned++; g.heal(); g.tick() }
    assertTrue("time to step aside: ${warned * 0.05f}s", warned * 0.05f >= 0.7f)
    val from = g.pos
    assertTrue(g.helpless)
    g.tick(8)
    val thrown = g.pos.dist(from)
    assertTrue("thrown $thrown tiles", thrown > 2f)
    assertTrue("away from it", g.pos.x < from.x)
    assertEquals("no wall-slam stun", 0f, g.heroStunTimer, 0f)
    assertFalse(g.helpless)
  }

  @Test fun aHeroWhoStepsOutOfTheArcIsNotThrown() {
    val (g, e) = duel(EnemyType.BROODGUARD, 2f)
    while (e.pendingAttack != AttackKind.SHIELD_SLAM && g.time < 6f) g.tick()
    val behind = e.pos + Vec2.fromAngle(e.facing) * -2f
    g.placeHero(behind)
    val hp = g.hp
    while (e.pendingAttack == AttackKind.SHIELD_SLAM) g.tick()
    assertFalse(g.helpless)
    assertTrue(g.hp >= hp)
  }

  @Test fun aStalkerKeepsItsDistanceAndItsDartsSlowForTwoSeconds() {
    assertEquals(2f, GameEngine.TOXIN_SECONDS, 0f)
    val (g, e) = duel(EnemyType.SPORE_STALKER, 2f)
    val free = g.heroMoveSpeed()
    var darts = false
    var slowed = 0f
    repeat(160) {
      g.heal()
      g.tick()
      if (g.projectiles.any { it.kind == ProjectileKind.VENOM_DART }) darts = true
      if (g.toxinTimer > 0f) {
        slowed = maxOf(slowed, g.toxinTimer)
        assertEquals(free * GameEngine.TOXIN_SLOW, g.heroMoveSpeed(), 0.01f)
      }
    }
    assertTrue(darts)
    assertEquals(2f, slowed, 0.06f)
    assertTrue("it backs off from ${e.pos.dist(g.pos)}", e.pos.dist(g.pos) > 3.6f)
    assertFalse(g.world.isSolidAt(e.pos))
  }

  // ============================================================== 7. The Hollow Throne's four islands

  @Test fun fourIslandsStandClearOfTheAlternatingSpikes() {
    val w = World(3)
    val plates = w.trapsIn(Zone.HOLLOW_THRONE)
    assertEquals(4, w.throneIslands.size)
    val whole = ((Deepdelve.CHECKER.right - Deepdelve.CHECKER.left) * (Deepdelve.CHECKER.bottom - Deepdelve.CHECKER.top) / 4f).toInt()
    assertEquals(whole - 4 * 4, plates.size)
    assertTrue(plates.all { it.bank == (it.row + it.col) % 2 })
    for (i in w.throneIslands) {
      for (p in plates) {
        assertFalse("a plate under an island", p.box.left < i.right && p.box.right > i.left && p.box.top < i.bottom && p.box.bottom > i.top)
      }
      val mid = Vec2((i.left + i.right) / 2f, (i.top + i.bottom) / 2f)
      assertFalse(w.isSolidAt(mid))
      assertTrue("spikes on every side", listOf(Vec2(-3f, 0f), Vec2(3f, 0f), Vec2(0f, -3f), Vec2(0f, 3f)).all { d -> plates.any { it.box.has(mid + d + Vec2(0.1f, 0.1f)) } })
      // The gap to the nearest other island is within a movement skill.
      val gap = w.throneIslands.filter { it !== i }.minOf { o ->
        val dx = maxOf(0f, o.left - i.right, i.left - o.right)
        val dy = maxOf(0f, o.top - i.bottom, i.top - o.bottom)
        Vec2(dx, dy).length
      }
      assertTrue("a dash away: $gap", gap in 2f..4f)
    }
    // Still a checkerboard that opens: never both banks up at once.
    var t = 0f
    while (t < Traps.CHECKER_CYCLE) {
      assertTrue(plates.filter { it.phaseAt(t) == TrapPhase.ACTIVE }.map { it.bank }.toSet().size <= 1)
      t += 0.05f
    }
  }

  private fun throne(act2: Act2State = atThrone) = engine(hero(level = 30).copy(act2 = act2))

  @Test fun eachIslandIsHeldByADefenderWhoNeverLeavesIt() {
    val g = throne()
    val guards = g.islandGuards()
    assertEquals(4, guards.size)
    assertEquals(2, guards.count { it.type == EnemyType.BROODGUARD })
    assertEquals(2, guards.count { it.type == EnemyType.SPORE_STALKER })
    guards.forEachIndexed { i, e -> assertTrue(g.world.throneIslands[i].has(e.home)); assertEquals(g.world.throneIslands[i], e.post) }
    g.quiet(*guards.toTypedArray())
    g.placeHero(g.world.throne(Vec2(20f, 22f)))
    repeat(200) {
      g.heal()
      g.tick(1, Vec2(if (it / 20 % 2 == 0) 0.4f else -0.4f, 0f))
      for (e in guards) assertTrue("${e.type} at ${e.pos}", e.post!!.let { p -> e.pos.x in p.left..p.right && e.pos.y in p.top..p.bottom })
    }
    assertTrue("they fight from there", guards.any { it.lastAttack != null })
  }

  @Test fun aShieldSlamShovesTheHeroOffTheStoneOntoLiveSpikes() {
    val g = throne()
    val e = g.islandGuards()[0]
    val isle = e.post!!
    var hit = false
    for (start in 0 until 12) {
      g.quiet(e)
      e.reset()
      g.heal()
      g.tick(start * 5)
      g.placeHero(Vec2(isle.left + 0.6f, e.pos.y))
      while (e.pendingAttack != AttackKind.SHIELD_SLAM && e.lastAttack != AttackKind.SHIELD_SLAM) { g.heal(); g.placeHero(Vec2(isle.left + 0.6f, e.pos.y)); g.tick() }
      while (e.pendingAttack == AttackKind.SHIELD_SLAM) { g.heal(); g.tick() }
      g.tick(8)
      assertFalse("off the island", isle.has(g.pos))
      if (g.trapSlowTimer > 0f && g.bleeding) hit = true
      if (hit) break
    }
    assertTrue("the spikes it lands on bite", hit)
  }

  // ============================================================== 8. Tendril guards, pulses and Void-Surge

  @Test fun everyTendrilHasItsOwnBroodguardAndStalker() {
    val g = throne()
    g.tendrils().forEachIndexed { i, t ->
      val pair = g.tendrilGuards().filter { it.guardOf == i }
      assertEquals(setOf(EnemyType.BROODGUARD, EnemyType.SPORE_STALKER), pair.map { it.type }.toSet())
      assertTrue(pair.all { it.home.dist(t.pos) < 5f && !g.world.isSolidAt(it.home) && g.world.zoneAt(it.home) == Zone.HOLLOW_THRONE })
      assertTrue("no plate underfoot", pair.all { e -> g.world.trapsIn(Zone.HOLLOW_THRONE).none { it.box.has(e.home) } })
    }
  }

  @Test fun everySeveredTendrilStacksVoidSurgeOnTheGuardsStillStanding() {
    val g = throne()
    val last = g.tendrilGuards().filter { it.guardOf == 2 }
    g.quiet(*(last + g.tendrils()).toTypedArray())
    g.placeHero(g.world.throneArrival)
    g.tick()
    val e = last.first()
    val damage = e.damage
    val speed = e.speedMultiplier
    val rest = e.cooldownMultiplier
    assertEquals(0, e.surge)
    for (n in 1..2) {
      g.slayIt(g.tendrils()[n - 1])
      g.tick()
      assertEquals(n, g.voidSurge())
      assertTrue(last.all { it.surge == n })
      assertEquals("+25% damage a stack", damage * (1f + 0.25f * n), e.damage, 0.01f)
      assertEquals("+15% speed a stack", speed * (1f + 0.15f * n), e.speedMultiplier, 0.001f)
      assertEquals("+15% attack speed a stack", rest / (1f + 0.15f * n), e.cooldownMultiplier, 0.001f)
    }
    assertTrue("the glow reads it", "0.32f * e.surge" in File(root, "shared/src/commonMain/kotlin/com/example/froddom/ui/WorldRenderer.kt").readText())
    g.slayIt(g.tendrils()[2])
    g.tick()
    assertEquals("nothing left to feed them", 0, e.surge)
  }

  @Test fun aStandingTendrilsPulseIsTelegraphedThenThrowsAndSlows() {
    val g = throne()
    val t = g.tendrils()[0]
    g.quiet(t)
    g.placeHero(t.pos + Vec2(0f, 2.2f))
    while (g.hazards.isEmpty() && g.time < 6f) g.tick()
    val pulse = g.hazards.single { it.kind == HazardKind.VOID_PULSE }
    assertTrue("over a second's warning", pulse.fuse >= 1f)
    val at = g.pos
    while (pulse.age < pulse.fuse - 0.06f) g.tick()
    assertEquals("harmless until it bursts", 0f, g.pulseSlowTimer, 0f)
    g.tick(8)
    assertTrue(g.pulseSlowTimer > 0f)
    assertTrue("thrown", g.pos.dist(t.pos) > at.dist(t.pos) + 1.5f)
    // Out of its reach, or with the Tendril down, nothing comes.
    g.slayIt(t)
    g.hazards.clear()
    g.tick(200)
    assertTrue(g.hazards.none { it.kind == HazardKind.VOID_PULSE })
  }

  @Test fun aSeveredTendrilAndItsGuardsStayDownThroughADeathButTheOthersReturn() {
    val g = throne()
    g.placeHero(g.world.throneArrival)
    g.slayIt(g.tendrils()[1])
    g.enemies.filter { it.alive && it.type == EnemyType.SPORE_STALKER }.forEach { g.slayIt(it) }
    g.hurtHero(1e9f, null, 30)
    g.tick(120)
    assertFalse(g.heroDead)
    assertEquals(listOf(true, false, true), g.tendrils().map { it.alive })
    assertTrue(g.tendrilGuards().all { it.alive == (it.guardOf != 1) })
    assertEquals(1, g.hero.act2.tendrils)
  }

  @Test fun theGuardsStandALevelAboveTheirKinWithoutCountingAsCellarCreatures() {
    val g = throne()
    for (e in g.islandGuards() + g.tendrilGuards()) {
      assertEquals(e.type.level + 1, e.level)
      assertFalse(e.inCellar)
      assertTrue(e.level in ActPacing.ACT_V_THRONE)
    }
    assertTrue(abs(g.seals()[0].level - 28) <= 1)
  }
}
