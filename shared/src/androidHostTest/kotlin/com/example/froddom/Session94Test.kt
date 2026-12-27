package com.example.froddom

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.example.froddom.domain.BuildGuides
import com.example.froddom.domain.CrownRunes
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Keystone
import com.example.froddom.domain.PassiveTree
import com.example.froddom.domain.Progression
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.StatKind
import com.example.froddom.domain.Stats
import com.example.froddom.engine.CombatEngine
import com.example.froddom.sim.BuildPreset
import com.example.froddom.ui.WebCamera
import com.example.froddom.ui.WebLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.roundToInt

/** Session 94: the Endgame Masteries, three a class of eight ranks, and the twelve Build Suggestions the game and the balance bot share. */
class Session94Test {
  private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "CLAUDE.md").exists() && File(it, "gradle.properties").exists() }

  private fun HeroState.take(vararg ids: String) = ids.fold(this) { h, id -> h.allocate(id) ?: error("couldn't take $id") }

  /** The road to each Capstone a Mastery hangs on. */
  private val roads = mapOf(
    "lc1" to listOf("v1", "v2", "v4", "v7", "lc1"), "lc2" to listOf("h1", "h2", "h4", "h8", "lc2"), "mc2" to listOf("g1", "g2", "g4", "g8", "mc2"),
    "mc1" to listOf("s1", "s2", "s4", "s7", "mc1"), "pc2" to listOf("s1", "s2", "s4", "s8", "pc2"), "pc1" to listOf("v1", "v2", "v4", "v8", "pc1"),
  )

  // ============================================================== 1. The nodes

  @Test fun everyClassHasThreeMasteriesOfEightRanks() {
    assertEquals(12, PassiveTree.masteries.size)
    assertEquals("ids of their own", PassiveTree.nodes.size + 12, (PassiveTree.nodes + PassiveTree.masteries).map { it.id }.toSet().size)
    for (c in HeroClass.entries) {
      val own = PassiveTree.masteriesOf(c)
      assertEquals(3, own.size)
      for (m in own) {
        assertEquals(m.id, 8, m.maxRank)
        assertEquals("${m.id} opens with a Capstone", 3, PassiveTree.node(m.requires!!)!!.maxRank)
        assertTrue(m.id, PassiveTree.node(m.id) === m && m in PassiveTree.nodesFor(c))
      }
      assertEquals("points for all of them past Level 50", true, own.sumOf { it.maxRank } >= 10)
    }
  }

  @Test fun aMasteryOpensWithItsCapstoneAndLeadsNowhere() {
    for (m in PassiveTree.masteries) {
      val c = m.heroClass!!
      val road = roads.getValue(m.requires!!)
      val near = hero(c, level = 50).take(*road.dropLast(1).toTypedArray())
      assertFalse(m.id, near.canAllocate(m.id))
      assertNull(m.id, near.allocate(m.id))
      val h = near.take(road.last())
      assertTrue("${m.id} opens at the Capstone's first rank", h.canAllocate(m.id))
      for (other in HeroClass.entries - c) assertFalse("${m.id} is not for $other", hero(other, level = 50).take(*road.toTypedArray()).canAllocate(m.id))
      // Nothing new is in reach because of it.
      fun open(x: HeroState) = PassiveTree.nodesFor(c).filter { it.id !in x.passives && x.canAllocate(it.id) }.map { it.id }.toSet()
      assertEquals(open(h) - m.id, open(h.take(m.id)))
    }
  }

  @Test fun eightRanksTakeEightPointsAndScaleTheSheet() {
    for (m in PassiveTree.masteries) {
      var h = hero(m.heroClass!!, level = 50).take(*roads.getValue(m.requires!!).toTypedArray())
      val before = h.stats
      for (rank in 1..8) {
        val points = h.unspentPoints
        h = h.take(m.id)
        assertEquals(rank, h.rank(m.id))
        assertEquals(points - 1, h.unspentPoints)
        // Percentages on Max HP and Armour work on the whole of them; everything else is added.
        val add = m.bonus.map { it * rank }
        assertEquals("${m.id} at $rank", before.maxHp + (before.maxHp * add.maxHpPct / 100f).roundToInt(), h.stats.maxHp)
        assertEquals("${m.id} at $rank", before.armour + (before.armour * add.armourPct / 100f).roundToInt(), h.stats.armour)
        assertEquals("${m.id} at $rank", (before + add).copy(maxHp = 0, armour = 0), h.stats.copy(maxHp = 0, armour = 0))
        assertEquals("saved", h, SaveCodec.decode(SaveCodec.encode(h)))
      }
      assertFalse(h.canAllocate(m.id))
      assertNull("no ninth rank", h.allocate(m.id))
    }
    assertEquals("+3% Max HP", Stats(maxHpPct = 3).lines().single().text)
  }

  /**
   * Each rank against the v0.93 bot's sheets at Aurelion (Level 46, the middle of the class's builds): damage ranks by what they add to a blow or its pace, staying ones by
   * the life or the share of a blow they save, sustaining ones by the blow and the healing.
   */
  @Test fun aRankIsWorthTwoAndAHalfToFourAndAHalfPercent() {
    val sheets = mapOf(
      HeroClass.PALADIN to Stats(damagePct = 104, holyDamagePct = 15, attackSpeedPct = 129, armour = 1050, blockChance = 32, damageReductionPct = 7, lifeOnHit = 66),
      HeroClass.WARLOCK to Stats(spellPowerPct = 310, shadowDamagePct = 11, castSpeedPct = 185, damageReductionPct = 3, lifeRegen = 8),
      HeroClass.WEASEL_SKIRMISHER to Stats(damagePct = 87, attackSpeedPct = 182, evasionPct = 19, damageReductionPct = 3, lifeOnHit = 73),
      HeroClass.TEDDY_GUARDIAN to Stats(damagePct = 87, heavyHitPct = 21, attackSpeedPct = 133, armour = 983, damageReductionPct = 5, lifeOnHit = 88),
    )
    for (m in PassiveTree.masteries) {
      val c = m.heroClass!!
      val s = sheets.getValue(c)
      val b = m.bonus
      val holy = 0.4f // the share of a Cat's blows that are holy
      val power = if (c.isCaster) s.spellPowerPct + s.shadowDamagePct.toFloat() else s.damagePct + s.heavyHitPct + s.holyDamagePct * holy
      val more = if (c.isCaster) b.spellPowerPct.toFloat() else b.damagePct + b.heavyHitPct + b.holyDamagePct * holy
      val pace = if (c.isCaster) b.castSpeedPct / (100f + s.castSpeedPct) else b.attackSpeedPct / (100f + s.attackSpeedPct)
      val damage = (1f + more / (100f + power)) * (1f + pace) - 1f
      val blow = CombatEngine.typicalHit(46)
      val armour = if (b.armourPct == 0) 1f else CombatEngine.mitigate(blow, s.armour) / CombatEngine.mitigate(blow, (s.armour * (1f + b.armourPct / 100f)).roundToInt())
      val taken = armour * (100f - s.blockChance) / (100f - s.blockChance - b.blockChance) * (100f - s.damageReductionPct) / (100f - s.damageReductionPct - b.damageReductionPct) *
        (100f - s.evasionPct) / (100f - s.evasionPct - b.evasionPct)
      val staying = (1f + b.maxHpPct / 100f) * taken - 1f
      // Regeneration counts beside the 30-odd life a Mole wins back with every hit.
      val healing = b.lifeOnHit / s.lifeOnHit.coerceAtLeast(1).toFloat() + b.lifeRegen / 80f
      val worth = 100f * (damage + staying + healing * 0.5f)
      assertTrue("${m.id} is worth $worth %", worth in 2.4f..4.6f)
    }
  }

  @Test fun aRespecGivesEveryRankBack() {
    for (c in HeroClass.entries) for (g in BuildGuides.forClass(c)) {
      val h = g.path.fold(hero(c, level = 50).copy(gold = 1000)) { x, id -> x.take(id) }
      assertEquals(49, h.pointsSpent)
      assertEquals(0, h.unspentPoints)
      assertEquals("a rank costs what any point does", 490, h.respecCost)
      val free = h.respec()!!
      assertEquals(49, free.unspentPoints)
      assertEquals(510, free.gold)
      assertTrue(free.passives.isEmpty() && free.passiveRanks.isEmpty())
      assertEquals(hero(c, level = 50).stats, free.stats)
      for (m in PassiveTree.masteriesOf(c)) { assertEquals(0, free.rank(m.id)); assertFalse(free.canAllocate(m.id)) }
      assertEquals("and can be spent again", h.copy(gold = 510), g.path.fold(free) { x, id -> x.take(id) })
      assertNull(h.copy(gold = 489).respec())
      val home = plainEngine(h)
      assertTrue(home.respec())
      assertEquals(49, home.hero.unspentPoints)
    }
  }

  @Test fun tamperedMasteriesAreMended() {
    fun load(c: String, passives: String, ranks: String, level: Int = 50) = SaveCodec.decode("v1\nname=A\nclass=$c\nlevel=$level\npassives=$passives\nranks=$ranks\n")!!
    val road = "v1,v2,v4,v8,pc1"
    assertEquals("held to eight", 8, load("PALADIN", "$road,cat1", "cat1:30").rank("cat1"))
    assertEquals("another class's", 0, load("WARLOCK", "$road,cat1", "cat1:5").rank("cat1"))
    val loose = load("PALADIN", "v1,v2,cat1,cat3", "cat1:5,cat3:2")
    assertEquals("without its Capstone", setOf("v1", "v2"), loose.passives)
    assertTrue(loose.passiveRanks.isEmpty())
    assertEquals("ranks count against the level", 0, load("PALADIN", "$road,cat1", "cat1:8", level = 12).pointsSpent)
  }

  @Test fun aSocketedRuneReachesTheMasteryBesideIt() {
    val beside = PassiveTree.sockets.associate { s -> s.id to s.within.filter { it.mastery }.map { it.id } }
    assertEquals(mapOf("jl" to listOf("mole1"), "jm" to listOf("bear2"), "jp" to emptyList()), beside)
    val jl = PassiveTree.socket("jl")!!
    assertTrue("mole1" !in CrownRunes.reached(jl, setOf("lc2", "lk2")).map { it.id })
    assertTrue("mole1" in CrownRunes.reached(jl, setOf("lc2", "lk2", "mole1")).map { it.id })
  }

  @Test fun oldSavesKeepTheirStats() {
    val zeros24 = List(24) { "0" }.joinToString(",")
    val h = SaveCodec.decode("v1\nname=A\nclass=PALADIN\nlevel=5\nitem=worn;1;RING;MAGIC;4;Old;5,$zeros24".dropLast(2) + ";;Gold Signet;0;10\n")!!
    assertEquals(5, h.equipment.items.values.single().implicit.maxHp)
    assertEquals(0, h.equipment.items.values.single().implicit.maxHpPct)
    assertEquals("appended last", StatKind.MAX_HP_PCT, StatKind.entries.last())
  }

  // ============================================================== 2. On the canvas

  /** The web's canvas on a desktop, a phone held sideways, a small one, and upright phones. */
  private val screens = listOf(Size(960f, 600f), Size(930f, 560f), Size(560f, 280f), Size(370f, 250f), Size(360f, 480f), Size(330f, 460f))

  @Test fun noNodeOrBadgeCoversAnother() {
    for (c in HeroClass.entries) for (s in screens) {
      val web = WebLayout(s, 1f, WebCamera(), c)
      val nodes = PassiveTree.nodesFor(c) + PassiveTree.sockets.map { it.node }
      for (n in nodes) assertEquals("a tap on $s finds it", n.id, web.hit(web.at(n))?.id)
      // A badge is three figures of about 0.6 em, 9 sp high, in a small pill.
      val badges = nodes.filter { it.maxRank > 1 }.associate { it.id to web.badge(it, 24f * web.scale, 12f * web.scale) }
      for (m in PassiveTree.masteriesOf(c)) {
        val p = web.at(m)
        val r = web.radius(m)
        assertTrue("${m.id} lies on $s", p.x - r >= 0f && p.y - r >= 0f && p.x + r <= s.width && p.y + r <= s.height)
        for (n in nodes) if (n.id != m.id) {
          assertTrue("${m.id} and ${n.id} on $s", (web.at(n) - p).getDistance() > r + web.radius(n))
          assertFalse("${m.id}'s badge and ${n.id} on $s", badges.getValue(m.id).overlaps(Rect(web.at(n), web.radius(n))))
          badges[n.id]?.let { b ->
            assertFalse("${n.id}'s badge and ${m.id} on $s", b.overlaps(Rect(p, r)))
            assertFalse("the badges of ${m.id} and ${n.id} on $s", b.overlaps(badges.getValue(m.id)))
          }
        }
        badges.getValue(m.id).let { b -> assertTrue("${m.id}'s badge lies on $s", b.left >= 0f && b.top >= 0f && b.right <= s.width && b.bottom <= s.height) }
      }
    }
  }

  // ============================================================== 3. The Build Suggestions

  @Test fun allTwelveGuidesFillTheirBranchesAndThenTheirMasteries() {
    assertEquals(12, BuildGuides.ALL.size)
    assertEquals(BuildGuides.ALL.map { it.id }, BuildPreset.ALL.map { it.id })
    assertEquals(listOf(4, 2, 3, 3), listOf(HeroClass.TEDDY_GUARDIAN, HeroClass.PALADIN, HeroClass.WARLOCK, HeroClass.WEASEL_SKIRMISHER).map { BuildGuides.forClass(it).size })
    for (g in BuildGuides.ALL) {
      assertEquals(g.id, Progression.MAX_LEVEL - 1, g.path.size)
      assertEquals("${g.id}: the bot spends as the panel says", g.path, BuildPreset.ALL.single { it.id == g.id }.path)
      var h = hero(g.heroClass, level = 1)
      g.path.forEachIndexed { i, id ->
        h = h.copy(level = i + 2)
        assertEquals("${g.id}: the suggestion at Lv ${i + 2}", id, g.next(h))
        h = checkNotNull(h.allocate(id)) { "${g.id}: $id at Lv ${i + 2}" }
      }
      assertNull(g.next(h))
      assertEquals(49, g.taken(h))
      assertEquals(g.id, g.keystones, h.keystones)
      // Two Masteries, one of them to the top, and nothing else once they have begun.
      assertEquals(g.id, listOf(8, 6), g.masteries.map { it.second })
      assertTrue(g.id, g.masteries.all { it.first.heroClass == g.heroClass })
      assertTrue("${g.id} from Lv ${g.masteryLevel}", g.masteryLevel in 36..40)
      assertTrue(g.id, g.path.drop(g.masteryLevel - 2).all { PassiveTree.node(it)!!.mastery })
      assertTrue(g.id, g.summary.isNotBlank() && g.name.endsWith(g.shortName))
    }
    for (m in PassiveTree.masteries) assertTrue("${m.id} is in some guide", BuildGuides.ALL.any { g -> g.masteries.any { it.first == m } })
  }

  @Test fun aGuideLeadsAStrayedHeroBack() {
    val g = BuildGuides.of("cat_hawk")!!
    val strayed = hero(HeroClass.PALADIN, level = 20).take("s1", "s2", "s4", "s7", "mc1", "mk2")
    val back = generateSequence(strayed) { h -> g.next(h)?.takeIf { h.unspentPoints > 0 }?.let { h.take(it) } }.last()
    assertEquals(0, back.unspentPoints)
    assertTrue(back.has(Keystone.DEADEYE_HAWK))
    // A rival Keystone in the way is stepped over, not asked for.
    val rival = hero(HeroClass.PALADIN, level = 50).take("s1", "s2", "s4", "s8", "pc2", "pk2")
    assertFalse("pk1" in generateSequence(rival) { h -> g.next(h)?.takeIf { h.unspentPoints > 0 }?.let { h.take(it) } }.last().passives)
    assertNotNull("told with no point to spend", g.next(hero(HeroClass.PALADIN, level = 1)))
    assertNull(BuildGuides.of("nope"))
  }

  @Test fun versionIs094OrLater() {
    assertTrue(Regex("froddom.version=0\\.(\\d+)").find(File(root, "gradle.properties").readText())!!.groupValues[1].toInt() >= 94)
  }
}
