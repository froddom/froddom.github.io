package com.example.froddom

import com.example.froddom.domain.Act2State
import com.example.froddom.domain.Act3State
import com.example.froddom.domain.Act4State
import com.example.froddom.domain.ChartBonus
import com.example.froddom.domain.ChartState
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.ForgeResult
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.OrbPouch
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RegionQuestState
import com.example.froddom.domain.RiftModifier
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SealKey
import com.example.froddom.domain.StarChart
import com.example.froddom.domain.StarLenses
import com.example.froddom.domain.StarTier
import com.example.froddom.domain.StoryState
import com.example.froddom.domain.Unlock
import com.example.froddom.domain.Waystone
import com.example.froddom.domain.elderDialogue
import com.example.froddom.engine.AiState
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.GameEvent
import com.example.froddom.engine.Hit
import com.example.froddom.engine.Interaction
import com.example.froddom.engine.Lair
import com.example.froddom.engine.Npc
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import com.example.froddom.ui.WAYS_OUT
import com.example.froddom.ui.plateLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 96: every way out leads somewhere sensible and says where; Regal on any Magic map; stars completed at Plain, Magic and Rare; the endgame's stations in two towns. */
class Session96Test {
  private val done = QuestStage.COMPLETE

  /** A hero to whom every door in the game is open. */
  private fun finished(): HeroState = endgameHero(50).copy(
    causewayQuest = endgameHero(50).causewayQuest.copy(stage = done),
    foundryQuest = RegionQuestState(done, 99, true), highroadQuest = RegionQuestState(done, 99, true), sealKeys = SealKey.entries.toSet(), story = StoryState(crownReforged = true),
    act2 = Act2State(true, true, done, 3, done, 3, true, done, 7, done, 3, true, true, true, done, 7, done, 7, true),
    act3 = Act3State(true, done, 7, true, true, done, 7, true, true, done, true, done, 7, true),
    act4 = Act4State(true, done, true, true, done, true, true, done, true),
    waystones = Waystone.entries.toSet(), heralds = Unlock.entries.toSet(), nextItemId = 900, orbs = OrbPouch().add(CraftOrb.REGAL, 5),
  ).unkillable()

  private fun engine(h: HeroState = finished()) = GameEngine(h, World(1), seed = 3)
  private fun GameEngine.run(seconds: Float) = repeat((seconds * 60).toInt()) { update(1f / 60f, Vec2.ZERO, false) }
  private fun GameEngine.quiet() = enemies.forEach { it.hp = 0f; it.state = AiState.DEAD; it.respawnTimer = Float.POSITIVE_INFINITY }

  /** Sets the hero down beside [n], where the button offers it, and presses it. */
  private fun GameEngine.use(n: Npc) {
    val at = (4..9).flatMap { r -> (0 until 16).map { n.pos + Vec2.fromAngle(1.5708f + it * 0.3927f, r * 0.25f) } }.firstOrNull { p ->
      if (world.isSolidAt(p) || world.areaAt(p) != world.areaAt(n.pos)) return@firstOrNull false
      placeHero(p)
      (interaction() as? Interaction.WithNpc)?.npc == n
    }
    assertNotNull("${n.kind} ${n.id} is offered nowhere", at)
    interact()
  }

  // ---- 1. The audit ----

  /** Where each fixed way out must lead: the place on the map it joins, or (the last bosses' arches, Act IV's guarded gates) the nearest safe ground. */
  private fun expected(n: Npc, w: World): Pair<Zone, Vec2?> = when (n.kind) {
    NpcKind.CRYPT_ENTRANCE, NpcKind.ABBEY_POSTERN -> Zone.SUNKEN_CRYPTS to null
    NpcKind.CRYPT_EXIT -> Zone.BRIAR_HOLLOW to w.cryptDoor
    NpcKind.FOUNDRY_GATE -> Zone.COPPERMILL_FOUNDRY to null
    NpcKind.FOUNDRY_EXIT -> Zone.SUNKEN_CRYPTS to w.foundryGate
    NpcKind.HIGHROAD_GATE -> Zone.KINGS_HIGHROAD to null
    NpcKind.HIGHROAD_EXIT -> Zone.COPPERMILL_FOUNDRY to w.highroadGate
    NpcKind.CAUSEWAY_EXIT, NpcKind.PROVING_EXIT -> Zone.OAKHAVEN_WATCH to w.waystonePos(Waystone.OAKHAVEN)
    NpcKind.LAIR_PORTAL -> n.lair!!.zone to w.lair(n.lair!!).exit
    NpcKind.LAIR_EXIT -> w.zoneAt(w.lairPortal(n.lair!!)) to w.lairPortal(n.lair!!)
    NpcKind.CELLAR_DOOR -> w.cellars[n.id].zone to w.cellars[n.id].exit
    NpcKind.CELLAR_EXIT -> w.cellars[n.id].region to w.cellarDoor(w.cellars[n.id])
    NpcKind.DESCENT_STAIR -> Zone.DEEPDELVE_HOLD to w.holdStair
    NpcKind.HOLD_STAIR -> Zone.INQUISITORS_COURT to w.descentStair
    NpcKind.WILDS_TUNNEL -> Zone.FUNGAL_WILDS to null
    NpcKind.GALLERY_TUNNEL -> Zone.CRYSTAL_GALLERIES to null
    NpcKind.WILDS_EXIT, NpcKind.GALLERY_EXIT -> Zone.DEEPDELVE_HOLD to null
    NpcKind.DEEP_GATE -> Zone.RUNESAW_HALLS to null
    NpcKind.HALLS_EXIT -> Zone.CRYSTAL_GALLERIES to w.deepGate
    NpcKind.LOWER_GATE -> Zone.SUNKEN_MYCELIUM to null
    NpcKind.MYCELIUM_EXIT -> Zone.RUNESAW_HALLS to at(w, NpcKind.LOWER_GATE)
    NpcKind.VAULTS_GATE -> Zone.PETRIFIED_VAULTS to null
    NpcKind.VAULTS_EXIT -> Zone.SUNKEN_MYCELIUM to at(w, NpcKind.VAULTS_GATE)
    NpcKind.THRONE_GATE -> Zone.HOLLOW_THRONE to null
    NpcKind.THRONE_EXIT -> Zone.PETRIFIED_VAULTS to null
    NpcKind.RETURN_LIFT -> Zone.DEEPDELVE_HOLD to at(w, NpcKind.SUNSTONE_LIFT)
    NpcKind.BELFRY_GATE -> Zone.CLOCKWORK_BELFRY to null
    NpcKind.BELFRY_EXIT -> Zone.SUNSTONE_APPROACH to at(w, NpcKind.BELFRY_GATE)
    NpcKind.MEWS_GATE -> Zone.GILDED_MEWS to null
    NpcKind.MEWS_EXIT -> Zone.CLOCKWORK_BELFRY to at(w, NpcKind.MEWS_GATE)
    NpcKind.SUMMIT_GATE -> Zone.SUNSTONE_SUMMIT to null
    NpcKind.SUMMIT_EXIT -> Zone.GILDED_MEWS to at(w, NpcKind.SUMMIT_GATE)
    NpcKind.STARLIGHT_LIFT -> Zone.STARFALL_SANCTUM to at(w, NpcKind.ASTRONOMER)
    NpcKind.STARLIGHT_RETURN -> Zone.SUNSTONE_SUMMIT to at(w, NpcKind.STARLIGHT_LIFT)
    NpcKind.STAR_ROAD, NpcKind.STAR_GATE_RETURN -> Zone.ASTRAL_CAUSEWAY to at(w, NpcKind.STAR_ROAD_RETURN)
    NpcKind.STAR_ROAD_RETURN -> Zone.STARFALL_SANCTUM to at(w, NpcKind.ASTRONOMER)
    NpcKind.STAR_GATE -> Zone.STAR_CROWN_OBSERVATORY to at(w, NpcKind.STAR_GATE_RETURN)
    NpcKind.SUMMIT_PORTAL -> Zone.SUNSTONE_APPROACH to at(w, NpcKind.JUNIPER)
    NpcKind.OBSERVATORY_PORTAL -> Zone.STARFALL_SANCTUM to at(w, NpcKind.ASTRONOMER)
    else -> error("${n.kind} is in nobody's table")
  }
  private fun at(w: World, k: NpcKind) = w.fixedNpcs.first { it.kind == k }.pos

  @Test fun everyFixedWayOutLeadsToThePlaceItJoins() {
    val w = World(1)
    val ways = w.fixedNpcs.filter { it.kind in WAYS_OUT && it.kind != NpcKind.SUNSTONE_LIFT } // the lift up asks first, below
    val g = engine()
    for (n in ways) {
      g.quiet()
      val (zone, by) = expected(n, g.world)
      g.use(n)
      assertEquals("${n.kind} ${n.id}: ${g.events.lastOrNull()}", zone, g.zone)
      if (by != null) assertTrue("${n.kind} ${n.id} sets the hero down ${g.pos.dist(by)} from $by", g.pos.dist(by) < 11f)
      assertFalse("${n.kind}: in a wall", g.world.isSolidAt(g.pos))
    }
    val lift = g.world.fixedNpcs.single { it.kind == NpcKind.SUNSTONE_LIFT }
    g.events.clear(); g.use(lift)
    assertTrue(g.events.any { it == GameEvent.OpenNpc(NpcKind.SUNSTONE_LIFT) })
  }

  /** Every kind that moves a hero is in the audit: those that stand always, and those that come and go. */
  @Test fun noWayOutIsLeftOutOfTheAudit() {
    val passing = setOf(NpcKind.TOWN_PORTAL, NpcKind.BOSS_PORTAL, NpcKind.FIELD_PORTAL, NpcKind.RETURN_PORTAL, NpcKind.RIFT_EXIT, NpcKind.VISION_EXIT)
    assertEquals(WAYS_OUT, World(1).fixedNpcs.map { it.kind }.filter { it in WAYS_OUT }.toSet() + passing)
    val still = setOf(
      NpcKind.ELDER, NpcKind.QUARTERMASTER, NpcKind.CAMPFIRE, NpcKind.STASH, NpcKind.BLACKSMITH, NpcKind.WAYSTONE, NpcKind.TREASURE_CHEST, NpcKind.SHRINE, NpcKind.RIFT_STONE, NpcKind.ASTROLABE,
      NpcKind.BLIGHT_TOTEM, NpcKind.GILDED_CHEST, NpcKind.PIP, NpcKind.WATCHPOST, NpcKind.SLUICE_VALVE, NpcKind.JUNIPER, NpcKind.SUNSTONE_BEACON, NpcKind.CHIME_BELL, NpcKind.ASTRONOMER,
      NpcKind.RUNE_BRAKE, NpcKind.SUN_STANDARD,
    )
    assertEquals("a new way out belongs in WAYS_OUT and in the audit", NpcKind.entries.toSet(), WAYS_OUT + still)
  }

  @Test fun everyPlateNamesWhereItsPortalLeadsAndFitsAPhone() {
    val g = engine()
    g.quiet()
    fun plate(k: NpcKind) = plateLabel(g, g.world.npcs.first { it.kind == k })
    assertEquals("Observatory Portal — Astronomer's Lee", plate(NpcKind.OBSERVATORY_PORTAL))
    assertEquals("Summit Portal — Hearth Outpost", plate(NpcKind.SUMMIT_PORTAL))
    assertEquals("Star-Road — Astronomer's Lee", plate(NpcKind.STAR_ROAD_RETURN))
    assertEquals("Star-Gate — Starlight Sanctuary", plate(NpcKind.STAR_GATE_RETURN))
    for (n in g.world.npcs.filter { it.kind in WAYS_OUT }) {
      val label = plateLabel(g, n)
      assertTrue(label, label.length in 8..51) // 51 letters are what 340 of a phone's 360 dp hold
      assertFalse(label, "Leave" in label)
      val name = (if (n.kind == NpcKind.SUNSTONE_LIFT || n.kind == NpcKind.STARLIGHT_LIFT) null else expected(n, g.world).first.displayName) ?: continue // the lifts name the Act they climb to
      // A word of the place's own name, or its town's.
      val words = name.split(' ', '\'', '-').filter { it.length > 4 } + listOf("Lee", "Outpost", "Sanctuary", "Lantern", "Vane", "Crypts", "Causeway", "Watchtower")
      assertTrue("${n.kind}: '$label' for $name", n.kind == NpcKind.DESCENT_STAIR || n.kind == NpcKind.LAIR_PORTAL || words.any { it in label })
    }
  }

  private fun GameEngine.fell(e: Enemy) {
    placeHero(e.pos + Vec2(0f, 3f))
    var tries = 0
    while (e.alive && tries++ < 60) { damageEnemy(e, Hit(1e9f, false), lifeOnHit = false); run(0.5f) }
    assertFalse("${e.type}", e.alive)
    run(0.2f)
  }

  @Test fun aLaterActsBossLeavesAPortalToThatActsTown() {
    for ((boss, town) in listOf<Pair<(GameEngine) -> Enemy, String>>(
      { g: GameEngine -> g.krag } to "Hold", { g: GameEngine -> g.vespera } to "Hold", { g: GameEngine -> g.corvus } to "Outpost", { g: GameEngine -> g.aelira } to "Lee", { g: GameEngine -> g.malakor } to "Lee",
    )) {
      val g = engine()
      val b = boss(g)
      g.enemies.forEach { if (it !== b) { it.hp = 0f; it.state = AiState.DEAD; it.respawnTimer = Float.POSITIVE_INFINITY } }
      g.run(0.1f)
      g.world.setBossPortals(emptyList())
      g.fell(b)
      val portal = g.world.npcs.last { it.kind == NpcKind.BOSS_PORTAL }
      assertEquals(g.world.zoneAt(b.pos), g.world.zoneAt(portal.pos))
      g.placeHero(portal.pos + Vec2(0f, 0.6f))
      assertEquals("${b.type}", "To the $town", (g.interaction() as Interaction.WithNpc).label)
      val from = g.pos
      g.interact()
      assertTrue("${b.type}: ${g.zone}", g.world.isTown(g.pos))
      assertEquals(Waystone.hub(g.world.zoneAt(b.pos).actTab), Waystone.hub(g.zone.actTab))
      // And back, as from Act I's lairs.
      assertTrue(g.takeReturnPortal())
      assertTrue(g.pos.dist(from) < 0.5f)
      // It goes with the boss's return.
      b.reset(); g.run(0.1f)
      assertTrue(g.world.npcs.none { it.kind == NpcKind.BOSS_PORTAL && it.pos == portal.pos })
    }
  }

  @Test fun theThronesArchesOpenOnlyOnceTheirMastersHaveFallen() {
    val before = finished().let { it.copy(act3 = it.act3.copy(solariusSlain = false), act4 = it.act4.copy(aurelionSlain = false)) }
    for (kind in GameEngine.THRONE_PORTALS) {
      val shut = engine(before)
      shut.quiet()
      val arch = shut.world.npcs.single { it.kind == kind }
      shut.placeHero(arch.pos + Vec2(0f, 0.9f))
      assertNull("$kind", shut.interaction())
      // A master who is back up on their dais bars it only while they fight.
      val g = engine()
      val master = if (kind == NpcKind.SUMMIT_PORTAL) g.solarius else g.aurelion
      g.placeHero(arch.pos + Vec2(0f, 0.9f))
      master.state = AiState.CHASE
      assertTrue(g.throneBarred(kind) && !g.takeBossPortal(arch))
      master.state = AiState.IDLE
      assertTrue(g.takeBossPortal(arch) && g.world.isTown(g.pos))
    }
  }

  @Test fun aTownPortalAndAFallLeadToTheActsOwnTown() {
    for ((stone, hub) in listOf(Waystone.SUNKEN_ABBEY to Waystone.OAKHAVEN, Waystone.HOLLOW_THRONE to Waystone.DEEPDELVE, Waystone.GILDED_MEWS to Waystone.SUNSTONE_APPROACH, Waystone.STAR_CROWN to Waystone.STARFALL_SANCTUM)) {
      val g = engine()
      g.quiet()
      g.placeHero(g.world.waystoneArrival(stone))
      assertEquals(hub, g.wakeHub)
      assertTrue(g.openTownPortal())
      val field = g.world.npcs.single { it.kind == NpcKind.FIELD_PORTAL }
      assertTrue(plateLabel(g, field).endsWith(GameEngine.hubName(hub).removePrefix("the ")))
      g.placeHero(field.pos)
      assertTrue(g.takeFieldPortal() && g.world.isTown(g.pos))
      assertEquals(hub, Waystone.hub(g.zone.actTab))
      assertTrue(plateLabel(g, g.world.npcs.single { it.kind == NpcKind.RETURN_PORTAL }).startsWith("Return Portal — "))
    }
  }

  @Test fun aGoldenPortalStillLeadsHomeFromActIsLairs() {
    val g = engine()
    for (l in Lair.entries) {
      g.quiet()
      g.world.setTownPortal(l, true)
      g.use(g.world.npcs.single { it.kind == NpcKind.TOWN_PORTAL && it.lair == l })
      assertEquals(Zone.OAKHAVEN_WATCH, g.zone)
      g.world.setTownPortal(l, false)
    }
  }

  // ---- 2. The two stations, in both towns ----

  private val lee = Zone.STARFALL_SANCTUM
  private fun towns(w: World) = listOf(Triple(Zone.OAKHAVEN_WATCH, w.riftStones[0], w.astrolabes[0]), Triple(lee, w.riftStones[1], w.astrolabes[1]))

  @Test fun riftsAndVisionsOpenInOakhavenAndInTheLeeAndLeadBackThere() {
    for (i in 0..1) for (death in listOf(false, true)) {
      val g = engine()
      val (zone, stone, astrolabe) = towns(g.world)[i]
      assertTrue(g.world.isTown(stone) && g.world.isTown(astrolabe))
      g.quiet()
      g.use(g.world.npcs.single { it.kind == NpcKind.RIFT_STONE && it.pos == stone })
      assertTrue(g.events.any { it == GameEvent.OpenNpc(NpcKind.RIFT_STONE) })
      g.selectRiftTier(1)
      assertTrue(g.openRift())
      assertEquals(Zone.SHATTERED_RIFT, g.zone)
      val town = GameEngine.hubName(g.mapHome).removePrefix("the ")
      assertEquals("Rift Portal — $town", plateLabel(g, g.world.npcs.first { it.kind == NpcKind.RIFT_EXIT }))
      assertEquals("a save made in here wakes there", g.mapHome, g.hero.resumeAt)
      if (death) { g.hurtHero(1e12f, null, level = 50); g.run(12f) } else assertTrue(g.leaveRift(false))
      assertEquals("Rift, death $death", zone, g.zone)
      assertTrue(g.world.isTown(g.pos) && g.riftRun == null)

      val v = StarChart.vision("moss_vault")!!
      g.use(g.world.npcs.single { it.kind == NpcKind.ASTROLABE && it.pos == astrolabe })
      assertTrue(g.events.any { it == GameEvent.OpenNpc(NpcKind.ASTROLABE) })
      assertTrue(g.openVision(v, g.giveLens(v).id))
      assertEquals("Vision Portal — $town", plateLabel(g, g.world.npcs.first { it.kind == NpcKind.VISION_EXIT }))
      if (death) { g.hurtHero(1e12f, null, level = 50); g.run(12f) } else assertTrue(g.leaveVision())
      assertEquals("Vision, death $death", zone, g.zone)
      assertTrue(g.world.isTown(g.pos) && g.visionRun == null)
    }
  }

  @Test fun theStationsHaveRoomRoundThem() {
    val w = World(1)
    for ((zone, stone, astrolabe) in towns(w)) {
      assertEquals(zone, w.zoneAt(stone))
      assertTrue("$zone", stone.dist(astrolabe) >= 9f)
      for (n in w.fixedNpcs) if (n.pos != stone && n.pos != astrolabe) {
        assertTrue("$zone: ${n.kind} by the Rift Stone, ${n.pos.dist(stone)}", n.pos.dist(stone) >= 3.8f)
        assertTrue("$zone: ${n.kind} by the Astrolabe, ${n.pos.dist(astrolabe)}", n.pos.dist(astrolabe) >= 3.8f)
      }
      for (o in w.fixedObstacles) for (s in listOf(stone, astrolabe)) assertTrue("$zone: a ${o.kind} against it", o.pos.dist(s) >= o.radius + 0.9f)
    }
  }

  // ---- 3. Regal ----

  @Test fun aRegalWorksOnAMagicLensOfOneModifierOrTwo() {
    val v = StarChart.vision("moss_vault")!!
    for (mods in listOf(listOf(RiftModifier.PACK_SIZE), listOf(RiftModifier.PACK_SIZE, RiftModifier.NO_REGEN))) {
      val g = engine(finished().let { h -> h.copy(orbs = OrbPouch().add(CraftOrb.REGAL, 2)) })
      val lens = g.giveLens(v, mods)
      assertEquals(Rarity.MAGIC, lens.rarity)
      val made = (g.craftOrb(lens, CraftOrb.REGAL) as ForgeResult.Success).item
      assertEquals(Rarity.RARE, made.rarity)
      assertEquals("keeps what it had and adds one", mods, made.lens!!.mods.dropLast(1))
      assertEquals(1, g.hero.orbs[CraftOrb.REGAL])
      assertTrue("once", g.craftOrb(made, CraftOrb.REGAL) is ForgeResult.Failure)
      val back = SaveCodec.decode(SaveCodec.encode(g.hero))!!.bag.single { it.lens != null }
      assertEquals(Rarity.RARE to made.lens, back.rarity to back.lens)
    }
    val g = engine(finished().let { h -> h.copy(orbs = OrbPouch().add(CraftOrb.REGAL).add(CraftOrb.TRANSMUTATION)) })
    val plain = g.giveLens(v)
    assertTrue("not on a white one", g.craftOrb(plain, CraftOrb.REGAL) is ForgeResult.Failure)
    val magic = (g.craftOrb(plain, CraftOrb.TRANSMUTATION) as ForgeResult.Success).item
    assertEquals("straight after the Acorn", Rarity.RARE, (g.craftOrb(magic, CraftOrb.REGAL) as ForgeResult.Success).item.rarity)
  }

  // ---- 4. Completions ----

  @Test fun aStarIsCompletedAtItsLensesRarity() {
    val v = StarChart.vision("moss_vault")!!
    val g = engine()
    fun clear(craft: Boolean, mods: List<RiftModifier>): StarTier? {
      g.placeHero(g.world.astrolabe + Vec2(0f, 1f))
      var lens = g.giveLens(v, mods)
      if (craft) { lens = (g.craftOrb(lens, CraftOrb.REGAL) as ForgeResult.Success).item }
      assertTrue(g.openVision(v, lens.id))
      g.damageEnemy(g.visionGuardian, Hit(1e12f, false), lifeOnHit = false)
      assertFalse(g.visionGuardian.alive)
      assertTrue(g.leaveVision())
      return g.hero.chart.tier(v.id)
    }
    assertNull(g.hero.chart.tier(v.id))
    assertEquals(StarTier.PLAIN, clear(false, emptyList()))
    assertEquals(ChartBonus(), g.starBonus)
    assertEquals(StarTier.MAGIC, clear(false, listOf(RiftModifier.PACK_SIZE)))
    assertEquals(ChartBonus(1, 0), g.starBonus)
    assertEquals("a Rare of two modifiers is a Rare", StarTier.RARE, clear(true, listOf(RiftModifier.PACK_SIZE)))
    assertEquals(ChartBonus(2, 1), g.starBonus)
    assertEquals("nothing is lost by a plainer run", StarTier.RARE, clear(false, emptyList()))
    assertEquals(ChartBonus(2, 1), g.starBonus)
    assertEquals(4, g.hero.chart.cleared)
    g.chartBonus = false
    assertEquals("the balance bot's", ChartBonus(), g.starBonus)
  }

  @Test fun theBonusStaysSmallAndTheChartIsSaved() {
    val all = StarChart.visions.fold(ChartState()) { c, v -> c.completed(v, StarTier.RARE) }
    assertEquals("+13.6% Items · +6.8% Packs", all.bonus.line)
    assertEquals(1.136f, all.bonus.quantityScale, 1e-4f)
    val some = ChartState().completed(StarChart.vision("moss_vault")!!, StarTier.MAGIC).completed(StarChart.vision("old_quarry")!!, StarTier.RARE).completed(StarChart.vision("resin_vault")!!, StarTier.PLAIN)
    for (c in listOf(all, some, ChartState())) assertEquals(c, ChartState.decode(c.encode()))
    assertEquals(some, SaveCodec.decode(SaveCodec.encode(finished().copy(chart = some)))!!.chart)
    // A chart from before Session 96, and a mangled one.
    assertEquals(ChartState(setOf("moss_vault"), 3), ChartState.decode("3;moss_vault"))
    assertEquals("3;moss_vault", ChartState.decode("3;moss_vault").encode())
    assertEquals(ChartState(setOf("moss_vault"), 3), ChartState.decode("3;moss_vault;no_such_star:R,moss_vault:Q,:M"))
  }

  @Test fun moreCompletedStarsMeanFullerPacks() {
    fun foes(chart: ChartState): Int = (1L..12L).sumOf { seed ->
      val g = GameEngine(finished().copy(chart = chart), World(1), seed = seed)
      val v = StarChart.vision("moss_vault")!!
      g.placeHero(g.world.astrolabe + Vec2(0f, 1f))
      assertTrue(g.openVision(v, g.giveLens(v).id))
      g.enemies.count { it.vision && it.alive }
    }
    val none = foes(ChartState(StarChart.visions.map { it.id }.toSet()))
    val all = foes(StarChart.visions.fold(ChartState()) { c, v -> c.completed(v, StarTier.RARE) })
    assertTrue("$none -> $all", all > none * 1.02f && all < none * 1.12f)
  }

  // ---- 5. What is said ----

  @Test fun lyraAndTheElderSayWhatAurelionsFallOpened() {
    val h = finished()
    for ((who, line) in listOf("Lyra" to h.act4.lyraDialogue("Ann"), "the Elder" to elderDialogue(h))) {
      for (word in listOf("Aurelion", "Tiers 5 to 15", "Rift Stone", "Starlight Astrolabe", "Vision", "Star Chart", "Star-Lens", "Lee", "Ann".takeIf { who == "Lyra" } ?: h.profile.name))
        assertTrue("$who doesn't say $word: $line", word in line)
      assertFalse(who, "echo" in line)
    }
    assertTrue("Oakhaven" in h.act4.lyraDialogue("Ann"))
    val news = Unlock.VISIONS
    for (word in listOf("Visions", "Rift Tiers 5–15")) assertTrue(word, word in news.title)
    for (text in listOf(news.line, news.toast)) for (word in listOf("Rift", "Oakhaven Watch", "Astronomer's Lee")) assertTrue("$word: $text", word in text)
    assertTrue("Star Chart" in news.line)
    for (u in Unlock.entries) assertTrue("two lines of a phone's toast: ${u.toast}", u.toast.length <= 80)
    assertTrue("Rift Stone" in news.toast && "Astrolabe" in news.toast)
  }

  @Test fun theLensNamesItsPlace() {
    val v = StarChart.vision("moss_vault")!!
    assertEquals(StarTier.PLAIN, StarTier.of(StarLenses.of(v, emptyList(), 1).rarity))
    val g = engine()
    g.placeHero(g.world.cryptReturn)
    assertTrue(g.visionBlocker(v, g.giveLens(v).id)!!.let { "Oakhaven" in it && "Lee" in it })
  }
}
