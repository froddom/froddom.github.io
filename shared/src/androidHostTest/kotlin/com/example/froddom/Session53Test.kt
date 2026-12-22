package com.example.froddom

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.example.froddom.domain.Act2State
import com.example.froddom.domain.DevPreset
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.Keystone
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.PassiveTree
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.Rifts
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.Skill
import com.example.froddom.domain.SkillSlot
import com.example.froddom.domain.Slot
import com.example.froddom.domain.Stats
import com.example.froddom.domain.Waystone
import com.example.froddom.engine.AiState
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hit
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.Zone
import com.example.froddom.ui.WebCamera
import com.example.froddom.ui.WebLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Session 53: the pre-Vespera iLvl cap of 29, and the Passive Web's outer Mastery Ring: Capstone ranks, rival Keystones, respecs, the camera. */
class Session53Test {
  private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "CLAUDE.md").exists() && File(it, "gradle.properties").exists() }
  private val drained = Act2State(
    descentOpen = true, introSeen = true, lantern = QuestStage.COMPLETE, ambushes = 3, galleries = QuestStage.COMPLETE, geodes = 3, kragSlain = true,
    mycelium = QuestStage.COMPLETE, valveMask = 7,
  )

  private fun HeroState.take(vararg ids: String) = ids.fold(this) { h, id -> h.allocate(id) ?: error("couldn't take $id") }
  private fun HeroState.with(k: Keystone) = copy(passives = passives + k.nodeId)

  /** Inner steps to each Capstone, and the Keystone past it. */
  private val roads = mapOf(
    Keystone.LANTERN_CONDUIT to listOf("v1", "v2", "v4", "v7", "lc1"),
    Keystone.OVERCHARGED_ARCANIST to listOf("h1", "h2", "h4", "h8", "lc2"),
    Keystone.IRONCLAD_BASTION to listOf("g1", "g2", "g4", "g8", "mc2"),
    Keystone.BLOODTHIRSTY_VANGUARD to listOf("s1", "s2", "s4", "s7", "mc1"),
    Keystone.SHADOW_STEP_SKIRMISHER to listOf("s1", "s2", "s4", "s8", "pc2"),
    Keystone.DEADEYE_HAWK to listOf("v1", "v2", "v4", "v8", "pc1"),
  )

  // ============================================================== 1. The iLvl 29 cap

  @Test fun vaultsAndThroneSpoilsReachItemLevel29AndNever30BeforeVespera() {
    for (type in listOf(EnemyType.BROODGUARD, EnemyType.CRYSTAL_SALAMANDER, EnemyType.ROOT_WARDEN)) {
      val levels = mutableSetOf<Int>()
      for (seed in 1L..4L) {
        val g = GameEngine(hero(level = 29).copy(act2 = drained), seed = seed)
        assertEquals(29, g.hero.itemCeiling)
        val e = g.enemies.first { it.type == type && !it.pooled }
        repeat(150) {
          e.reset()
          g.damageEnemy(e, Hit(1e7f, false), lifeOnHit = false)
          g.drops.mapNotNullTo(levels) { it.item?.takeIf { i -> i.rarity != Rarity.SET }?.itemLevel }
          g.drops.clear()
        }
      }
      assertTrue("$type: $levels", levels.any { it in 26..29 })
      assertTrue("$type: $levels", levels.max() <= 29)
      if (type.zone == Zone.PETRIFIED_VAULTS) assertEquals("$type", 29, levels.max())
    }
  }

  @Test fun vaultChestsPayAboveTheOldCap() {
    val levels = (1L..12L).flatMap { seed ->
      val g = GameEngine(hero(level = 28).copy(act2 = drained, waystones = Waystone.entries.toSet()), seed = seed)
      g.enemies.forEach { it.state = AiState.DEAD }
      for (c in g.world.npcs.filter { it.kind == NpcKind.TREASURE_CHEST && g.world.zoneAt(it.pos) == Zone.PETRIFIED_VAULTS }) {
        g.placeHero(c.pos + Vec2(0f, 0.9f)); g.interact()
      }
      g.drops.mapNotNull { it.item?.itemLevel }
    }
    assertTrue("$levels", levels.max() == 29 && levels.count { it > 25 } > levels.size / 2)
  }

  @Test fun aRareAtItemLevel29IsWornInTheVaultsAndThirtyWaitsForVespera() {
    val loot = LootGenerator(kotlin.random.Random(4))
    val rare = generateSequence { loot.roll(40, minRarity = Rarity.RARE) }.first { it.rarity == Rarity.RARE }
    assertEquals(29, rare.itemLevel)
    val h = hero(level = 27).copy(bag = listOf(rare))
    assertNull(h.equipBlocker(rare))
    assertEquals(rare, h.equip(rare)!!.equipment[rare.slot])
    assertEquals(30, h.copy(act2 = drained.copy(vesperaSlain = true)).itemCeiling)
    loot.ceiling = h.copy(act2 = drained.copy(vesperaSlain = true)).itemCeiling
    assertEquals(30, loot.roll(40).itemLevel)
  }

  @Test fun earlyRiftsStayAtItemLevel22AndTheGateStands() {
    val h = hero(level = 28).copy(act2 = drained)
    val g = GameEngine(h, seed = 2)
    for (ceiling in listOf(29, 30)) for (t in 1..4) assertEquals(22, Rifts.itemLevel(t, ceiling))
    assertEquals(22, g.planRift(4).itemLevel)
    assertEquals(4, Rifts.maxTier(Rifts.complete(h.copy(rift = h.rift.copy(highestTier = 4)), 4)))
    assertTrue("no tier passes 29 before her fall", (1..60).all { Rifts.itemLevel(it, h.itemCeiling) <= 29 })
    assertEquals(listOf(27, 28, 29, 30), (5..8).map { Rifts.itemLevel(it, 30) })
    assertEquals("Rift Bases still count as iLvl 25 bases", setOf(25), LootGenerator.RIFT_BASES.map { it.minLevel }.toSet())
  }

  // ============================================================== 2. The ring, and old saves

  /** Every inner node as it was in v0.52: id, x, y and its bonus. */
  @Test fun theInnerWebIsUntouched() {
    assertEquals(36, PassiveTree.innerNodes.size)
    val template = listOf(.10f to .11f, .20f to .28f, .29f to .14f, .31f to .32f, .08f to .42f, .44f to .10f, .22f to .45f, .45f to .27f, .44f to .45f)
    for ((b, sx, sy) in listOf(Triple("v", -1, -1), Triple("h", 1, -1), Triple("s", -1, 1), Triple("g", 1, 1))) for (i in 0..8) {
      val n = PassiveTree.node(b + if (i == 8) "k" else "${i + 1}")!!
      assertEquals(n.id, 0.5f + sx * template[i].first, n.x, 1e-5f)
      assertEquals(n.id, 0.5f + sy * template[i].second, n.y, 1e-5f)
      assertEquals(1, n.maxRank)
      assertFalse(n.outer)
    }
    // Pinned from v0.52: the whole inner web at once.
    assertEquals(
      Stats(
        maxHp = 227, maxMana = 62, armour = 85, flatDamage = 4, damagePct = 30, spellPowerPct = 73, attackSpeedPct = 8, castSpeedPct = 16,
        critChance = 12, moveSpeedPct = 7, lifeOnHit = 6, blockChance = 17,
      ),
      PassiveTree.bonus(PassiveTree.innerNodes.map { it.id }.toSet()),
    )
  }

  @Test fun aSaveFromBeforeTheRingLoadsUnchanged() {
    val old = listOf(
      "v1", "v2", "v3", "v4", "v5", "v6", "v7", "v8", "s1", "s2", "s3", "s4", "s5", "s6", "s7", "s8", "sk", "g1", "g2", "g3", "g4", "g5", "g6", "g7", "g8", "h1", "h2", "h3",
    )
    val h = SaveCodec.decode("v1\nname=Marmalade\nclass=PALADIN\nlevel=29\npassives=${old.joinToString(",")}\n")!!
    assertEquals(old.toSet(), h.passives)
    assertTrue(h.passiveRanks.isEmpty())
    assertEquals(28, h.pointsSpent)
    assertEquals(0, h.unspentPoints)
    assertEquals(setOf(Keystone.SWIFT_SCAVENGER), h.keystones)
    assertFalse("nothing new is written until a Capstone is raised", "ranks=" in SaveCodec.encode(h))
    // One more level reaches the ring from what they hold.
    assertEquals(1, h.copy(level = 30).allocate("pc1")!!.rank("pc1"))
  }

  @Test fun twelveNodesRingTheWeb() {
    assertEquals(12, PassiveTree.outerNodes.size)
    val capstones = PassiveTree.outerNodes.filter { it.maxRank > 1 }
    val keystones = PassiveTree.outerNodes.filter { it.keystone != null }
    assertEquals(6 to 6, capstones.size to keystones.size)
    assertTrue(capstones.all { it.maxRank == 3 })
    assertEquals("12 points past the first in each", 12, capstones.sumOf { it.maxRank - 1 })
    assertEquals("three themes of four", listOf(4, 4, 4), PassiveTree.outerNodes.groupBy { it.branch }.values.map { it.size })
    assertEquals(48, PassiveTree.nodes.map { it.id }.toSet().size)
    for (n in PassiveTree.outerNodes) assertTrue("${n.id} lies outside the inner web", n.x !in 0f..1f || n.y !in 0f..1f)
    // Every Capstone hangs off the inner rim; rivals are never linked.
    for (c in capstones) assertTrue(c.id, PassiveTree.neighbours(c.id).any { !PassiveTree.node(it)!!.outer })
    for (k in keystones) assertFalse(k.id, k.keystone!!.rival!!.nodeId in PassiveTree.neighbours(k.id))
    for ((a, b) in PassiveTree.links) { assertNotNull(a, PassiveTree.node(a)); assertNotNull(b, PassiveTree.node(b)) }
  }

  // ============================================================== 3. Capstone ranks

  @Test fun everyCapstoneTakesThreePointsAndScales() {
    for (c in PassiveTree.outerNodes.filter { it.maxRank > 1 }) {
      val road = roads.values.first { it.last() == c.id }
      var h = hero(level = 30).take(*road.dropLast(1).toTypedArray())
      val before = h.stats
      assertEquals(0, h.rank(c.id))
      for (rank in 1..3) {
        val points = h.unspentPoints
        h = h.take(c.id)
        assertEquals("${c.id} $rank/3", rank, h.rank(c.id))
        assertEquals(points - 1, h.unspentPoints)
        assertEquals("${c.id} at $rank", before + c.bonus.map { it * rank }, h.stats)
        assertEquals("saved", h, SaveCodec.decode(SaveCodec.encode(h)))
      }
      assertFalse(h.canAllocate(c.id))
      assertNull("no fourth rank", h.allocate(c.id))
    }
  }

  @Test fun aCapstoneNeedsARoadAndAPoint() {
    assertNull(hero(level = 30).allocate("pc1"))
    val h = hero(level = 6).take("v1", "v2", "v4", "v8", "pc1")
    assertEquals(0, h.unspentPoints)
    assertNull("no point for rank 2", h.allocate("pc1"))
    assertNull("an ordinary node has no ranks", hero(level = 9).take("v1").allocate("v1"))
  }

  @Test fun tamperedRanksAndRivalsAreMended() {
    fun load(level: Int, passives: String, ranks: String) = SaveCodec.decode("v1\nname=A\nclass=PALADIN\nlevel=$level\npassives=$passives\nranks=$ranks\n")!!
    val h = load(30, "v1,v2,v4,v8,pc1,pk1,pk2", "pc1:9,v1:3,mc1:2,nope:2,pk1:x,,pc1")
    assertEquals(mapOf("pc1" to 3), h.passiveRanks)
    assertEquals(setOf(Keystone.DEADEYE_HAWK), h.keystones)
    assertEquals("ranks count against the level", 0, load(6, "v1,v2,v4,v8,pc1", "pc1:3").pointsSpent)
  }

  // ============================================================== 4. Rival Keystones and the respec

  @Test fun eachKeystoneLocksItsRivalUntilARespec() {
    val outer = Keystone.entries.filter { it.rival != null }
    assertEquals(6, outer.size)
    for (k in outer) {
      val rival = k.rival!!
      assertEquals(k, rival.rival)
      val both = (roads.getValue(k) + roads.getValue(rival)).distinct().toTypedArray()
      val h = hero(level = 30).take(*both).copy(gold = 1000)
      assertTrue("both are open", h.canAllocate(k.nodeId) && h.canAllocate(rival.nodeId))
      val chosen = h.take(k.nodeId)
      assertTrue(chosen.unspentPoints > 0)
      assertFalse("$k locks $rival", chosen.canAllocate(rival.nodeId))
      assertNull(chosen.allocate(rival.nodeId))
      assertEquals(k, PassiveTree.lockedBy(rival.nodeId, chosen.passives))
      assertNull(PassiveTree.lockedBy(k.nodeId, chosen.passives))
      // The other pairs stay open to the hero.
      assertTrue(outer.filter { it != k && it != rival }.all { PassiveTree.lockedBy(it.nodeId, chosen.passives) == null })
      val fresh = chosen.respec()!!
      assertEquals(29, fresh.unspentPoints)
      assertEquals(1000 - chosen.pointsSpent * PassiveTree.RESPEC_GOLD_PER_POINT, fresh.gold)
      assertTrue(fresh.passives.isEmpty() && fresh.passiveRanks.isEmpty())
      assertEquals(setOf(rival), fresh.take(*both).take(rival.nodeId).keystones)
    }
  }

  @Test fun aRespecNeedsASafeHavenAndGold() {
    val h = hero(level = 10).take("v1", "v2").copy(gold = 19)
    assertNull(h.respec())
    val g = plainEngine(h.copy(gold = 50))
    g.toTheHollow()
    assertNotNull(g.respecBlocker())
    assertFalse(g.respec())
    val home = plainEngine(h.copy(gold = 50))
    assertNull(home.respecBlocker())
    assertTrue(home.respec())
    assertEquals(30, home.hero.gold)
    assertEquals(9, home.hero.unspentPoints)
    assertNotNull("nothing left to unlearn", home.respecBlocker())
    assertNotNull(plainEngine(h).respecBlocker())
  }

  // ============================================================== 5. What the outer Keystones do

  /** The first blow of [slot] on a sturdy foe beside the hero, with the crit chance [crit]. */
  private fun blow(k: Keystone?, slot: SkillSlot = SkillSlot.ATTACK, crit: Int = 0, hpShare: Float = 1f, before: (GameEngine) -> Unit = {}): Float {
    // The Keystones' own stats are cancelled out, so only their rule differs.
    val cancel = k?.let { PassiveTree.node(it.nodeId)!!.bonus.map { v -> -v } } ?: Stats.ZERO
    val charm = Item(1, "Charm", Slot.AMULET, Rarity.NORMAL, 1, Stats(critChance = crit - HeroClass.PALADIN.baseStats.critChance) + cancel, emptyList())
    var h = hero(level = 6).copy(bag = listOf(charm))
    if (k != null) h = h.with(k)
    val g = plainEngine(h, seed = 11)
    g.equip(charm)
    g.toTheHollow()
    g.hp = g.stats.maxHp * hpShare
    before(g)
    val boar = g.enemies.first { it.type == EnemyType.BRIAR_BOAR }
    boar.pos = g.pos + Vec2(1.2f, 0f)
    boar.state = AiState.IDLE
    val hp = boar.hp
    assertTrue(g.useSkill(slot))
    var frames = 0
    while (boar.hp == hp && frames++ < 60) g.update(1 / 60f, Vec2.ZERO, false)
    return hp - boar.hp
  }

  @Test fun offensiveKeystonesScaleTheHerosHits() {
    val plain = blow(null)
    assertTrue(plain > 0f)
    assertEquals(plain * Keystone.BASTION_DAMAGE, blow(Keystone.IRONCLAD_BASTION), 0.05f)
    assertEquals(plain * Keystone.VANGUARD_DAMAGE, blow(Keystone.BLOODTHIRSTY_VANGUARD), 0.05f)
    assertEquals(plain * Keystone.VANGUARD_BLOODIED_DAMAGE, blow(Keystone.BLOODTHIRSTY_VANGUARD, hpShare = 0.4f), 0.05f)
    assertEquals(plain * Keystone.HAWK_PLAIN, blow(Keystone.DEADEYE_HAWK), 0.05f)
    assertEquals("the basic attack is no skill", plain, blow(Keystone.OVERCHARGED_ARCANIST), 0.05f)
    assertEquals(plain, blow(Keystone.SHADOW_STEP_SKIRMISHER), 0.05f)
    assertEquals(blow(null, SkillSlot.SKILL_1) * Keystone.ARCANIST_DAMAGE, blow(Keystone.OVERCHARGED_ARCANIST, SkillSlot.SKILL_1), 0.05f)
  }

  @Test fun theMovementSkillOpensShadowStepsWindow() {
    val g = plainEngine(hero(level = 6).with(Keystone.SHADOW_STEP_SKIRMISHER))
    g.toTheHollow()
    assertEquals(0f, g.stepTimer, 0f)
    assertTrue(g.useSkill(SkillSlot.DASH))
    assertEquals(Keystone.STEP_SECONDS, g.stepTimer, 0.001f)
    g.idle((Keystone.STEP_SECONDS * 60).toInt() + 3)
    assertEquals(0f, g.stepTimer, 0f)
  }

  @Test fun defensiveSidesChangeWhatTheHeroTakes() {
    fun taken(k: Keystone?): Float {
      val bonus = k?.let { PassiveTree.node(it.nodeId)!!.bonus } ?: Stats.ZERO
      val charm = Item(1, "Charm", Slot.AMULET, Rarity.NORMAL, 1, bonus.map { -it }, emptyList())
      val g = plainEngine(hero(level = 6).copy(bag = listOf(charm), passives = setOfNotNull(k?.nodeId)))
      g.equip(charm)
      val hp = g.hp
      g.hurtHero(20f, null)
      return hp - g.hp
    }
    val plain = taken(null)
    assertEquals(plain * Keystone.BASTION_DAMAGE_TAKEN, taken(Keystone.IRONCLAD_BASTION), 0.05f)
    assertEquals(plain * Keystone.VANGUARD_DAMAGE_TAKEN, taken(Keystone.BLOODTHIRSTY_VANGUARD), 0.05f)
  }

  @Test fun conduitMendsAndSavesManaWhileArcanistBurnsButNeverKills() {
    val skill = HeroClass.PALADIN.skill(SkillSlot.SKILL_1)
    fun cast(k: Keystone, hp: Float): Pair<GameEngine, Float> {
      val g = plainEngine(hero(level = 6).with(k), seed = 3)
      g.toTheHollow()
      g.enemies.forEach { it.state = AiState.DEAD }
      g.hp = hp
      assertTrue(g.useSkill(SkillSlot.SKILL_1))
      return g to g.hp
    }
    val (conduit, mended) = cast(Keystone.LANTERN_CONDUIT, 50f)
    assertEquals(50f + conduit.stats.maxHp * Keystone.CONDUIT_HEAL, mended, 0.01f)
    assertEquals((skill.manaCost * 0.65f).let { Math.round(it) }, conduit.manaCost(skill))
    val (arcanist, burnt) = cast(Keystone.OVERCHARGED_ARCANIST, 50f)
    assertEquals(50f - arcanist.stats.maxHp * Keystone.ARCANIST_BURN, burnt, 0.01f)
    assertEquals(1f, cast(Keystone.OVERCHARGED_ARCANIST, 1.5f).second, 0f)
    assertEquals(0.5f, cast(Keystone.OVERCHARGED_ARCANIST, 0.5f).second, 0f)
  }

  // ============================================================== 6. TESTING43

  @Test fun theTesterShowsARivalChoiceAndRanks() {
    for (c in HeroClass.entries) {
      val t = DevPreset.newHero(HeroProfile.create("TESTING43", c))
      assertEquals(28, t.pointsSpent)
      assertEquals(0, t.unspentPoints)
      assertEquals(setOf(Keystone.SWIFT_SCAVENGER, Keystone.DEADEYE_HAWK, Keystone.BLOODTHIRSTY_VANGUARD), t.keystones)
      assertEquals(listOf(3, 2, 1), listOf("pc1", "mc1", "mc2").map { t.rank(it) })
      assertEquals(t, SaveCodec.decode(SaveCodec.encode(t)))
    }
  }

  @Test fun aTesterOnTheOldPresetGetsTheNewBuildAndARespecIsLeftAlone() {
    val t = DevPreset.newHero(HeroProfile.create("TESTING43", HeroClass.PALADIN))
    val old = (1..8).flatMap { listOf("v$it", "s$it", "g$it") }.toSet() + setOf("sk", "h1", "h2", "h3")
    val now = DevPreset.promote(t.copy(passives = old, passiveRanks = emptyMap(), gold = 7))
    assertEquals(t.copy(gold = 7), now)
    val own = t.respec()!!.take("v1")
    assertEquals(own, DevPreset.promote(own))
  }

  // ============================================================== 7. The camera

  private val screens = listOf(Size(960f, 600f), Size(560f, 280f), Size(370f, 250f), Size(360f, 480f))

  @Test fun theWholeRingFitsEveryScreenAndNoNodesOverlap() {
    for (s in screens) {
      val web = WebLayout(s, 1f, WebCamera())
      for (n in PassiveTree.nodes) {
        val p = web.at(n)
        val r = web.radius(n)
        assertTrue("${n.id} on $s", p.x - r >= 0f && p.y - r >= 0f && p.x + r <= s.width && p.y + r <= s.height)
        assertEquals("a tap finds it", n.id, web.hit(p)?.id)
      }
      for (a in PassiveTree.nodes) for (b in PassiveTree.nodes) if (a.id < b.id) {
        assertTrue("${a.id} and ${b.id} on $s", (web.at(a) - web.at(b)).getDistance() > web.radius(a) + web.radius(b))
      }
    }
  }

  @Test fun zoomHoldsThePointUnderTheFingerAndPanStopsAtTheEdges() {
    val s = Size(560f, 280f)
    val fit = WebLayout(s, 1f, WebCamera())
    val falcon = PassiveTree.node("v4")!!
    val at = fit.at(falcon)
    val near = fit.moved(at, 2f)
    assertEquals(2f, near.zoom, 0.001f)
    assertTrue((WebLayout(s, 1f, near).at(falcon) - at).getDistance() < 0.01f)
    // Dragged far off, the ring's edge still stands at the margin.
    val far = WebLayout(s, 1f, near).moved(at, 1f, Offset(9999f, 9999f))
    assertEquals(fit.at(PassiveTree.node("pk1")!!).x, WebLayout(s, 1f, far).at(PassiveTree.node("pk1")!!).x, 0.01f)
    assertEquals("no panning at fit", WebCamera(), fit.moved(at, 1f, Offset(50f, 50f)))
    assertEquals(WebCamera.MAX_ZOOM, fit.moved(at, 99f).zoom, 0f)
    assertEquals("back to fit recentres", WebCamera(), WebLayout(s, 1f, far).moved(at, 0.01f))
  }

  @Test fun versionIs053OrLater() {
    val v = Regex("froddom.version=0\\.(\\d+)").find(File(root, "gradle.properties").readText())!!.groupValues[1].toInt()
    assertTrue(v >= 53)
    assertTrue("archived in Session 59", File(root, "CHANGELOG.md").readText().contains("## Session 53"))
  }
}
