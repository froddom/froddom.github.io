package com.example.froddom

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.example.froddom.domain.Act2State
import com.example.froddom.domain.Act3State
import com.example.froddom.domain.Act4State
import com.example.froddom.domain.ChartState
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.ForgeResult
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.OrbPouch
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RiftBiome
import com.example.froddom.domain.RiftCrests
import com.example.froddom.domain.RiftModifier
import com.example.froddom.domain.Rifts
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.Slot
import com.example.froddom.domain.StarChart
import com.example.froddom.domain.StarLens
import com.example.froddom.domain.StarLenses
import com.example.froddom.domain.Vision
import com.example.froddom.domain.VisionBiome
import com.example.froddom.domain.VisionGuardian
import com.example.froddom.domain.VisionRealm
import com.example.froddom.domain.VisionShape
import com.example.froddom.engine.AiState
import com.example.froddom.engine.Bevel
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.GameEvent
import com.example.froddom.engine.Hit
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.OrganicGen
import com.example.froddom.engine.OrganicMap
import com.example.froddom.engine.RiftGen
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.VisionCast
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import com.example.froddom.ui.ChartCamera
import com.example.froddom.ui.ChartLayout
import java.io.File
import kotlin.math.abs
import kotlin.math.floor
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 74: the second endgame (Star-Lenses, the Star Chart, Visions) and the organic ground under it and the Rifts. */
class Session74Test {
  private val dt = 1f / 60f
  private val root = generateSequence(File(".").absoluteFile) { it.parentFile }.first { File(it, "raw_sprites").exists() }
  private val deepDone = Act2State(descentOpen = true, introSeen = true, lantern = QuestStage.COMPLETE, ambushes = 3, galleries = QuestStage.COMPLETE, geodes = 3, kragSlain = true, vesperaSlain = true)
  private val spireDone = Act3State(
    ascended = true, ascent = QuestStage.COMPLETE, beaconMask = 7, captainSlain = true, climbed = true, chime = QuestStage.COMPLETE, bellMask = 7, corvusSlain = true,
    summited = true, crown = QuestStage.COMPLETE, solariusSlain = true,
  )

  private fun reforged(level: Int = 21, chart: ChartState = ChartState()) = hero(level = level).let { it.copy(story = it.story.copy(crownReforged = true), chart = chart).riftsOpen() }
  private fun starwalker(chart: ChartState = ChartState()) = reforged(50, chart).copy(act2 = deepDone, act3 = spireDone, act4 = Act4State(entered = true, aurelionSlain = true))
  private val allLit = ChartState(StarChart.visions.map { it.id }.toSet(), 68)
  private fun engine(h: HeroState, seed: Long = 11L): GameEngine = GameEngine(h, seed = seed, championOdds = ChampionOdds.NONE, wandererChance = 0f)
  private fun GameEngine.atAstrolabe() = apply { placeHero(world.astrolabe + Vec2(0f, 1f)) }
  private fun GameEngine.tick(seconds: Float) = repeat((seconds / dt).toInt()) { update(dt, Vec2.ZERO, false) }
  private fun GameEngine.fell(e: Enemy) = damageEnemy(e, Hit(1e9f, false), lifeOnHit = false)
  private fun GameEngine.enter(v: Vision, mods: List<RiftModifier> = emptyList()) = assertTrue(v.name, atAstrolabe().openVision(v, giveLens(v, mods).id))
  /** Fells the Rift's creatures until its Guardian comes. */
  private fun GameEngine.callGuardian() {
    for (e in enemies.filter { it.rift && !it.vision && !it.riftGuardian && it.alive }) if (!riftGuardian.alive) { fell(e); tick(dt) }
    drops.clear()
    assertTrue(riftGuardian.alive)
  }
  private val vault = StarChart.vision("moss_vault")!!

  // ============================================================== 1. The chart

  @Test fun theChartHoldsSixtyEightNamedStarsInFifteenTiers() {
    assertEquals(68, StarChart.visions.size)
    for (t in 1..15) assertTrue("tier $t", StarChart.ofTier(t).size in 4..5)
    assertEquals(68, StarChart.visions.map { it.id }.toSet().size)
    assertEquals(68, StarChart.visions.map { it.name }.toSet().size)
    assertEquals("every Vision its own ground", 68, StarChart.visions.map { it.seed }.toSet().size)
    // Session 99: every star lies in one of six realms; the older tilesets are the map editor's.
    assertEquals(VisionRealm.entries.toSet(), StarChart.visions.map { it.realm }.toSet())
    assertEquals(VisionRealm.entries.map { it.tileset }.toSet(), StarChart.visions.map { it.biome }.toSet())
    assertEquals(VisionGuardian.entries.toSet() - VisionGuardian.AETHERION, StarChart.visions.map { it.guardian }.toSet())
    assertEquals(VisionShape.entries.toSet(), StarChart.visions.map { it.shape }.toSet())
    assertEquals("Tier 1 Moss-Vault Vision Lens", StarLenses.name(vault))
    assertEquals("Tier 1 Old Quarry Vision Lens", StarLenses.name(StarChart.vision("old_quarry")!!))
  }

  @Test fun everyLineJoinsNeighboursAndEveryStarCanBeReached() {
    for ((a, b) in StarChart.links) assertTrue("$a-$b", StarChart.vision(b)!!.tier - StarChart.vision(a)!!.tier in 0..1)
    for (v in StarChart.visions) {
      if (v.tier < 15) assertTrue("${v.id} leads on", StarChart.linked(v).any { it.tier == v.tier + 1 })
      if (v.tier > 1) assertTrue("${v.id} has a way in", StarChart.linked(v).any { it.tier == v.tier - 1 })
    }
    // Lighting whatever is open, again and again, lights them all, and never a star out of turn.
    var chart = ChartState()
    while (chart.lit.size < 68) {
      val next = StarChart.visions.first { it.id !in chart.lit && StarChart.open(chart, it) }
      chart = chart.copy(lit = chart.lit + next.id)
    }
    assertEquals(StarChart.ofTier(1), StarChart.visions.filter { StarChart.open(ChartState(), it) })
  }

  @Test fun theChartIsSavedAndOldSavesHaveNone() {
    val lens = StarLenses.of(vault, listOf(RiftModifier.NO_REGEN, RiftModifier.MONSTER_LIFE), 7L)
    val h = reforged(chart = ChartState(setOf("moss_vault", "old_quarry"), 5)).copy(bag = listOf(lens))
    val back = SaveCodec.decode(SaveCodec.encode(h))!!
    assertEquals(h.chart, back.chart)
    assertEquals(lens, back.bag.single())
    assertFalse("a hero who never used it saves no line for it", "chart=" in SaveCodec.encode(reforged()))
    assertEquals(ChartState(), SaveCodec.decode(SaveCodec.encode(reforged()))!!.chart)
    assertEquals(ChartState(setOf("moss_vault"), 1), ChartState.decode("x;moss_vault,no_such_star"))
    assertNull(StarLens.decode("no_such_star:"))
  }

  // ============================================================== 2. Star-Lenses

  @Test fun orbsWorkALensAsTheyWorkACrest() {
    val g = engine(reforged().copy(orbs = OrbPouch(CraftOrb.entries.associateWith { 50 })))
    g.atAstrolabe()
    fun use(orb: CraftOrb): Boolean {
      return g.craftOrb(g.hero.bag.single { it.lens != null }, orb) is ForgeResult.Success
    }
    fun lens() = g.hero.bag.single { it.lens != null }
    g.giveLens(vault)
    assertEquals(Rarity.NORMAL, lens().rarity)
    assertFalse("a plain lens has nothing to alter", use(CraftOrb.ALTERATION))
    assertTrue(use(CraftOrb.TRANSMUTATION))
    assertEquals(Rarity.MAGIC, lens().rarity)
    assertTrue(lens().lens!!.mods.size in 1..2)
    assertTrue(use(CraftOrb.ALTERATION))
    assertTrue(use(CraftOrb.REGAL))
    assertEquals(Rarity.RARE, lens().rarity)
    val was = lens().lens!!.mods.size
    if (was < RiftCrests.MAX_MODS) { assertTrue(use(CraftOrb.EXALT)); assertEquals(was + 1, lens().lens!!.mods.size) }
    assertTrue(use(CraftOrb.CHAOS))
    assertTrue(lens().lens!!.mods.size >= RiftCrests.MIN_RARE_MODS)
    assertTrue("danger pays", lens().lens!!.juice.quantity > 0 && lens().lens!!.juice.crests > 0)
    assertTrue(use(CraftOrb.UNMAKING))
    assertEquals("still the same Vision", "moss_vault", lens().lens!!.visionId)
    assertFalse(Slot.STAR_LENS in Slot.GEAR)
    assertNotNull(g.hero.equipBlocker(lens()))
  }

  @Test fun riftGuardiansFeedTheChartAndVisionGuardiansFeedTheRifts() {
    var lenses = 0
    val runs = 40
    for (s in 1L..runs) {
      val g = engine(reforged(25, ChartState(setOf("moss_vault"), 1)), s)
      g.placeHero(g.world.riftStone + Vec2(0f, 1f))
      g.selectRiftTier(1)
      assertTrue(g.openRift())
      g.callGuardian()
      g.fell(g.riftGuardian)
      lenses += g.drops.count { it.item?.lens != null }
      assertTrue(g.drops.mapNotNull { it.item?.lens }.all { StarChart.open(g.hero.chart, it.vision) })
    }
    println("Rift Guardians: $lenses lenses in $runs runs")
    assertTrue("$lenses", lenses in 4..19) // Session 97: 28%, was 55%
    var crests = 0
    for (s in 1L..runs) {
      val g = engine(starwalker(allLit), s)
      g.enter(StarChart.ofTier(10)[1], listOf(RiftModifier.MONSTER_LIFE, RiftModifier.MONSTER_DAMAGE))
      g.fell(g.visionGuardian)
      crests += g.drops.count { it.item?.crest != null }
      assertTrue(g.drops.mapNotNull { it.item?.crest?.tier }.all { it in 9..11 })
    }
    println("Vision Guardians: $crests crests in $runs runs")
    assertTrue("$crests", crests in 2..16) // Session 97: 24% x Map Juice x Tier 10's share, was 40%
    // The first Guardian of all always leaves a lens; before Aurelion falls (Session 75) there are none.
    val first = engine(reforged())
    first.placeHero(first.world.riftStone + Vec2(0f, 1f))
    first.selectRiftTier(1)
    first.openRift()
    first.callGuardian()
    first.fell(first.riftGuardian)
    assertEquals(1, first.drops.count { it.item?.lens?.vision?.tier == 1 })
  }

  @Test fun theLateCampaignDropsLensesToo() {
    fun count(h: HeroState, boss: (GameEngine) -> Enemy) = (1L..30L).sumOf { s ->
      val g = engine(h, s)
      boss(g).let { g.placeHero(it.pos + Vec2(3f, 0f)); g.fell(it) }
      g.drops.count { it.item?.lens != null }
    }
    val corvus = count(starwalker()) { it.corvus }
    val aelira = count(starwalker()) { it.aelira }
    println("Corvus $corvus, Aelira $aelira lenses in 30")
    assertTrue("$corvus", corvus in 10..26)
    assertTrue("$aelira", aelira in 10..26)
    assertEquals("no Astrolabe, no lenses", 0, count(starwalker().riftsOpen(aurelion = false)) { it.corvus })
    // Whatever is found can be opened by the one who found it.
    val r = Random(3)
    val h = reforged(chart = ChartState(setOf("moss_vault"), 1))
    repeat(300) { StarLenses.pick(h, 15, r).let { v -> assertTrue(v.name, StarChart.open(h.chart, v) && v.tier <= 2) } }
    assertEquals(15, StarChart.reach(starwalker(allLit)))
  }

  // ============================================================== 3. Opening, and lighting

  @Test fun aLensOpensItsOwnStarOnly() {
    val g = engine(reforged())
    val lens = g.giveLens(vault)
    assertTrue("only at the Astrolabe", "Stand by" in g.visionBlocker(vault, lens.id).orEmpty())
    g.atAstrolabe()
    assertNull(g.visionBlocker(vault, lens.id))
    assertNotNull(g.visionBlocker(StarChart.vision("old_quarry")!!, lens.id))
    assertNotNull(g.visionBlocker(vault, null))
    val far = StarChart.ofTier(5).first()
    assertTrue("No lit star" in g.visionBlocker(far, g.giveLens(far).id).orEmpty())
    assertFalse(g.openVision(far, g.hero.bag.last().id))
    assertEquals(2, g.hero.bag.count { it.lens != null })
    val early = engine(reforged(chart = allLit).riftsOpen(aurelion = false)).atAstrolabe()
    val late = StarChart.ofTier(13).first()
    assertTrue("Aurelion" in early.visionBlocker(late, early.giveLens(late).id).orEmpty())
    assertTrue(g.openVision(vault, lens.id))
    assertEquals("used up", 1, g.hero.bag.count { it.lens != null })
    assertEquals(Zone.STAR_VISION, g.zone)
    // The Astrolabe is a station like the others, and dark until Aurelion falls.
    val dark = engine(hero(level = 5)).atAstrolabe()
    assertNotNull(dark.visionBlocker(vault, null))
  }

  @Test fun everyTierOpensAndItsGuardianLightsTheWay() {
    for (t in 1..15) for (v in StarChart.ofTier(t)) {
      val before = ChartState(StarChart.visions.filter { it.tier < t }.map { it.id }.toSet(), 3)
      val g = engine(starwalker(before))
      g.enter(v, listOf(RiftModifier.MONSTER_LIFE))
      val run = g.visionRun!!
      assertEquals(t, run.plan.tier)
      val pack = g.enemies.filter { it.vision && it.alive && !it.riftGuardian }
      assertTrue("${v.name}: ${pack.size} foes", pack.size in 35..150)
      assertTrue(pack.all { it.level == StarChart.monsterLevel(t) && g.world.zoneAt(it.pos) == Zone.STAR_VISION && !g.world.isSolidAt(it.pos) })
      val boss = g.visionGuardian
      assertEquals(VisionCast.guardian(v.guardian), boss.type)
      assertTrue(boss.alive && boss.pos.dist(run.map.arena) < 3f)
      val opens = StarChart.opens(g.hero.chart, v)
      g.fell(boss)
      assertTrue(v.id in g.hero.chart.lit)
      assertEquals(4, g.hero.chart.cleared)
      assertTrue(opens.all { StarChart.open(g.hero.chart, it) && !StarChart.open(before, it) })
      // Session 97: a lens for a way it opened is no longer sure ([Session97Test]); whatever is found can be opened.
      assertTrue(v.name, g.drops.mapNotNull { it.item?.lens?.vision }.all { StarChart.open(g.hero.chart, it) })
      assertTrue("a way home", g.world.npcs.any { it.kind == NpcKind.VISION_EXIT && it.id == 1 })
      assertEquals("Rifts are untouched", before.lit.size + 1, g.hero.chart.lit.size)
      assertTrue(g.leaveVision())
      assertEquals(Zone.OAKHAVEN_WATCH, g.zone)
      assertNull(g.visionRun)
      assertTrue(g.enemies.none { it.vision && it.alive })
      assertTrue(g.world.npcs.none { it.kind == NpcKind.VISION_EXIT })
    }
  }

  @Test fun aGuardianFightsInItsOwnHallAndTheFightRunsClean() {
    for (v in listOf("moss_vault", "pilgrims_ossuary", "old_quarry", "hedge_knights_rest", "sporelight_grotto", "sunstone_belfry", "noonday_spire", "fallen_star_crater", "eclipse_throne", "heavens_anvil")) {
      val vision = StarChart.vision(v)!!
      val g = engine(starwalker(allLit).let { it.copy(equipment = it.equipment) })
      g.enter(vision)
      val boss = g.visionGuardian
      for (e in g.enemies) if (e.vision && e !== boss) { e.hp = 0f; e.state = AiState.DEAD }
      g.placeHero(boss.pos + Vec2(5f, 0f).let { d -> if (g.world.isSolidAt(boss.pos + d)) Vec2(-5f, 0f) else d })
      val lifeBefore = g.hp
      var hurt = 0f
      var acted = false
      repeat((14f / dt).toInt()) {
        g.hp = g.stats.maxHp.toFloat()
        val was = g.hp
        g.update(dt, Vec2.ZERO, false)
        hurt += (was - g.hp).coerceAtLeast(0f)
        if (boss.state != AiState.IDLE) acted = true
        assertTrue("${vision.name}: ${boss.pos}", g.world.zoneAt(boss.pos) == Zone.STAR_VISION)
      }
      assertTrue("${vision.name} woke", acted)
      assertTrue("${vision.name} hurt the hero ($hurt of $lifeBefore)", hurt > 0f)
      boss.hp = boss.maxHp * 0.4f
      g.hp = g.stats.maxHp.toFloat()
      g.tick(1f)
      if (boss.type in VisionCast.TWO_PHASED) assertEquals(2, boss.phaseSeen)
    }
  }

  @Test fun leavingOrDyingLeavesTheStarDark() {
    val g = engine(reforged())
    g.enter(vault)
    assertNotNull(g.townPortalBlocker())
    assertTrue(g.leaveVision())
    assertEquals(ChartState(), g.hero.chart)
    val d = engine(reforged())
    d.enter(vault)
    d.hurtHero(1e9f, null, level = 50)
    assertTrue(d.heroDead)
    d.tick(12f)
    assertFalse(d.heroDead)
    assertNull(d.visionRun)
    assertEquals(Zone.OAKHAVEN_WATCH, d.zone)
    assertEquals(ChartState(), d.hero.chart)
  }

  @Test fun aVisionAndARiftNeverMeddleWithEachOther() {
    val g = engine(starwalker(allLit))
    g.enter(vault, listOf(RiftModifier.NO_REGEN))
    assertTrue(g.cursed(RiftModifier.NO_REGEN))
    assertNull(g.riftRun)
    g.leaveVision()
    assertFalse(g.cursed(RiftModifier.NO_REGEN))
    g.placeHero(g.world.riftStone + Vec2(0f, 1f))
    g.selectRiftTier(1)
    assertTrue(g.openRift())
    val rift = g.hero.rift
    assertNull(g.visionRun)
    assertTrue(g.enemies.none { it.vision && it.alive })
    assertTrue(g.leaveRift(false))
    assertEquals(rift, g.hero.rift)
    assertEquals(allLit, g.hero.chart)
  }

  @Test fun thereIsNothingToSpendOnEitherStation() {
    val source = File(root, "shared/src/commonMain/kotlin/com/example/froddom")
    val chart = File(source, "ui/StarChartViews.kt").readText() + File(source, "domain/StarChart.kt").readText()
    for (word in listOf("allocate", "\"+1\"", "perk", "unspent", "refund")) assertFalse(word, word in chart.lowercase())
    assertEquals("only what is lit and how (Session 96), and a count", setOf("lit", "cleared", "magic", "rare"), ChartState::class.java.declaredFields.map { it.name }.filter { it != "Companion" && !it.startsWith("$") }.toSet())
    val rift = File(source, "ui/NpcDialogs.kt").readText().substringAfter("fun RiftDialog(").substringBefore("@Composable\nfun ")
    for (word in listOf("Star", "Lens", "Vision")) assertFalse("the Rift Stone keeps to Rifts: $word", word in rift.substringBefore("private fun RiftLedgerRow"))
    for (doc in listOf("CLAUDE.md", "DESIGN_STANDARDS.md")) File(root, doc).readText().let { d ->
      assertTrue(doc, "two separate, mutually feeding endgames" in d.replace(Regex("\\s+"), " "))
      assertTrue(doc, "Starlight Astrolabe" in d && "Star-Lens" in d)
    }
  }

  // ============================================================== 4. Organic ground

  /** The floor a body of the hero's size can walk, tile by tile from [from]. */
  private fun reach(m: OrganicMap, from: Vec2): Set<Pair<Int, Int>> {
    val start = floor(from.x).toInt() to floor(from.y).toInt()
    val seen = hashSetOf(start)
    val queue = ArrayDeque(listOf(start))
    while (queue.isNotEmpty()) {
      val (x, y) = queue.removeFirst()
      for ((dx, dy) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) (x + dx to y + dy).let { if (m.isFloor(it.first, it.second) && seen.add(it)) queue += it }
    }
    return seen
  }

  private fun shapeOf(m: OrganicMap, name: String) {
    // Session 101: a Twin-Isle's second island is come to by its pad.
    val open = reach(m, m.entrance) + (m.pads.lastOrNull()?.let { reach(m, it.at) } ?: emptySet())
    assertEquals("$name is all one piece", m.floorTiles, open.size)
    fun at(p: Vec2) = floor(p.x).toInt() to floor(p.y).toInt()
    assertTrue(name, at(m.arena) in open)
    for (c in m.camps) assertTrue("$name camp $c", at(c) in open)
    assertTrue("$name has bevels", open.count { m.bevel(it.first, it.second) != Bevel.NONE } > 30)
    // Not rectangles: a wall runs dead straight for a dozen tiles almost nowhere.
    var longest = 0
    var where = ""
    for (y in 1 until m.h) { var run = 0; for (x in m.originX until m.originX + m.w) { if (m.isFloor(x, y) && !m.isFloor(x, y - 1)) run++ else run = 0; if (run > longest) { longest = run; where = "row $y, up to column ${x - m.originX}" } } }
    assertTrue("$name: a straight wall of $longest at $where", longest <= 13)
    for ((x, y) in open) assertTrue("$name keeps rock round it", x > m.originX && x < m.originX + m.w - 1 && y > 0 && y < m.h - 1)
  }

  @Test fun everyVisionIsConnectedCurvedAndAlwaysTheSame() {
    val seen = HashSet<Int>()
    for (v in StarChart.visions) {
      val a = VisionCast.ground(v)
      val b = VisionCast.ground(v)
      fun print(m: OrganicMap) = buildString { for (y in 0 until m.h) for (x in 0 until m.w) append(m.bevel(m.originX + x, y).ordinal + if (m.isFloor(m.originX + x, y)) 5 else 0) }
      assertEquals("${v.name} never changes", print(a), print(b))
      assertEquals(a.camps, b.camps)
      assertTrue("${v.name} is like no other", seen.add(print(a).hashCode()))
      shapeOf(a, v.name)
      assertTrue("${v.name}: ${a.camps.size} camps", a.camps.size in 10..OrganicGen.MAX_CAMPS)
      assertTrue("${v.name}: a walk to the boss", a.entrance.dist(a.arena) > 22f)
      assertTrue(a.scatter.size > 200)
    }
  }

  @Test fun everyVisionCanBeWalkedFromTheDoorToTheBoss() {
    val world = World(5)
    for (v in StarChart.visions) {
      val m = VisionCast.ground(v)
      world.buildVision(m, v.biome, VisionCast.props(v, m))
      assertTrue("${v.name}: props and bevels leave a way", (listOf(m.entrance) + m.pads.map { it.at } + m.arena).chunked(2).all { (a, b) -> world.walkable(world.openSpot(a, 0.4f), world.openSpot(b, 0.4f)) })
      for (o in VisionCast.props(v, m)) assertTrue("${v.name}: a prop on the floor", m.isFloor(floor(o.pos.x).toInt(), floor(o.pos.y).toInt()))
    }
  }

  @Test fun riftsAreWornOrganicTooAndStillRandom() {
    val prints = HashSet<Int>()
    for (s in 1L..40L) {
      val layout = RiftGen.generate(s, World.RIFT_X.toInt())
      val m = OrganicGen.rift(layout, s, World.RIFT_X.toInt(), World.RIFT_W.toInt(), World.CLASSIC_H.toInt())
      shapeOf(m, "Rift $s")
      for (r in layout.chambers) layout.center(r).let { c -> assertTrue("Rift $s chamber", m.isFloor(floor(c.x).toInt(), floor(c.y).toInt())) }
      prints += (0 until m.w * m.h).filter { m.isFloor(m.originX + it % m.w, it / m.w) }.hashCode()
    }
    assertEquals(40, prints.size)
  }

  @Test fun aBevelIsRockOnOneSideAndSlidesTheHeroAlong() {
    val w = World(5)
    val m = VisionCast.ground(vault)
    w.buildVision(m, vault.biome)
    var checked = 0
    for (y in 1 until m.h - 1) for (x in m.originX + 1 until m.originX + m.w - 1) {
      val b = m.bevel(x, y)
      if (b == Bevel.NONE) continue
      val mid = Vec2(x + 0.5f, y + 0.5f)
      val corner = Vec2(b.rockX * 0.3f, b.rockY * 0.3f)
      assertTrue(w.isSolidAt(mid + corner))
      assertFalse(w.isSolidAt(mid - corner))
      assertFalse("pushed out of the corner", w.isSolidAt(w.resolve(mid - corner * 0.2f, 0.35f)))
      checked++
    }
    assertTrue("$checked", checked > 40)
  }

  // ============================================================== 5. The chart on screen

  @Test fun theChartSlidesAndZoomsWithinItsEdges() {
    for ((size, density) in listOf(Size(900f, 560f) to 1f, Size(344f, 380f) to 1f, Size(1000f, 1150f) to 3f, Size(560f, 250f) to 1f)) {
      val whole = ChartLayout(size, density, ChartCamera(1f, 8f, 2f))
      for (v in StarChart.visions) whole.at(v).let { p -> assertTrue("$size ${v.name} $p", p.x in 0f..size.width && p.y in 0f..size.height) }
      val near = ChartLayout.opening(size, density, vault)
      val map = ChartLayout(size, density, near)
      assertTrue("$size opens close enough to read", map.named)
      assertTrue(map.at(vault).let { it.x in 0f..size.width && it.y in 0f..size.height })
      assertEquals(vault, map.hit(map.at(vault)))
      // A slide follows the finger; a zoom keeps what is under it.
      val mid = ChartLayout(size, density, ChartCamera(near.zoom, 8f, 2f))
      val star = StarChart.visions.minBy { (mid.at(it) - Offset(size.width / 2, size.height / 2)).getDistance() }
      val slid = ChartLayout(size, density, mid.moved(Offset(size.width / 2, size.height / 2), 1f, if (mid.upright) Offset(0f, 30f) else Offset(30f, 0f)))
      val by = slid.at(star) - mid.at(star)
      assertEquals(30f, if (mid.upright) by.y else by.x, 0.5f)
      val closer = ChartLayout(size, density, mid.moved(mid.at(star), 1.3f))
      assertTrue("${closer.at(star)} ${mid.at(star)}", (closer.at(star) - mid.at(star)).let { abs(if (mid.upright) it.y else it.x) } < 1f)
      // Flung as far as it goes, there is still a star in sight.
      var cam = near
      repeat(50) { cam = ChartLayout(size, density, cam).moved(Offset.Zero, 1f, Offset(400f, -400f)) }
      ChartLayout(size, density, cam).let { l -> assertTrue(StarChart.visions.any { v -> l.at(v).let { it.x in 0f..size.width && it.y in 0f..size.height } }) }
    }
  }

  @Test fun theGroundsTexturesAreAllThere() {
    val drawables = File(root, "shared/src/commonMain/composeResources/drawable")
    for (n in listOf("flags", "cobbles", "earth", "marble", "rock", "face_rough", "face_brick", "scatter")) assertTrue(n, File(drawables, "ground_$n.webp").length() > 500)
    for (n in listOf("star_lens", "astrolabe_rings")) assertTrue(n, File(drawables, "$n.webp").length() > 500)
  }
}
