package com.example.froddom

import com.example.froddom.engine.ActPressure
import com.example.froddom.domain.ActTab
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.Item
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.SealKey
import com.example.froddom.domain.Skill
import com.example.froddom.domain.SkillSlot
import com.example.froddom.domain.Slot
import com.example.froddom.domain.Stats
import com.example.froddom.domain.Waystone
import com.example.froddom.engine.AiState
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.AttackKind
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Interaction
import com.example.froddom.engine.Npc
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.ObstacleKind
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.sim.BalanceSim
import com.example.froddom.sim.BuildPreset
import com.example.froddom.sim.PackLog
import com.example.froddom.sim.PackPace
import java.io.File
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 64: the flagged skills, the glass-cannon Mole, tougher Act II and III bosses, the pack guardrail and Oakhaven's roomier square. */
class Session64Test {

  // ============================================================== 1. Skills

  /** A hero out on the trail, everything else parked, with [gear] on top. */
  private fun fighter(c: HeroClass, level: Int = 20, gear: Stats = Stats.ZERO, seed: Long = 7L): GameEngine {
    val ring = Item(1, "Test Ring", Slot.RING, Rarity.RELIC, 1, gear, emptyList())
    val h = hero(c, level)
    return plainEngine(h.copy(equipment = h.equipment.copy(items = h.equipment.items + (Slot.RING to ring))), seed).also { it.toTheHollow() }
  }

  /** [n]th creature, set down [at] tiles from the hero, stunned, unarmoured by its type and with health to spare. */
  private fun GameEngine.dummy(at: Vec2, type: EnemyType = EnemyType.BRIAR_RAT): Enemy {
    val e = enemies.first { it.type == type }
    e.pos = pos + at; e.stunTimer = 999f; e.hp = 1e6f; e.state = AiState.CHASE
    return e
  }

  private fun GameEngine.damageOf(slot: SkillSlot, e: Enemy, frames: Int): Float {
    val before = e.hp
    assertTrue(useSkill(slot))
    idle(frames)
    return before - e.hp
  }

  /** What a plain hit at a multiplier of 1 comes to before the ±10 % and the crit roll. */
  private fun GameEngine.plainHit(): Float =
    (hero.heroClass.baseDamage + stats.flatDamage) * (1f + (stats.damagePct + (if (hero.heroClass.isCaster) stats.spellPowerPct else 0)) / 100f)

  /** The mean of many casts that didn't crit, as a multiple of the class's plain hit. */
  private fun multiple(c: HeroClass, slot: SkillSlot, frames: Int): Float {
    val hits = (1..60).mapNotNull { seed ->
      val g = plainEngine(hero(c, 20), seed = seed.toLong()).also { it.toTheHollow() }
      val e = g.dummy(Vec2(1.6f, 0f))
      val dealt = g.damageOf(slot, e, frames)
      (dealt / g.plainHit() / CombatEngine.gapDamageDealt(e.level, 20)).takeUnless { e.impactCrit }
    }
    assertTrue(hits.size > 20)
    return hits.average().toFloat()
  }

  @Test fun theFlaggedSkillsHitAsMuchHarderAsPromised() {
    assertEquals(1.3f * 1.6f, GameEngine.SIPHON_DAMAGE, 1e-4f)
    assertEquals("Session 65 took the Hex's quarter back", 0.4f, GameEngine.HEX_DAMAGE, 1e-4f)
    assertEquals(0.75f * 1.45f, GameEngine.FAN_DAMAGE, 1e-4f)
    assertEquals(1.64f * 1.6f, GameEngine.LANCE_DAMAGE, 1e-4f)
    // And in play: one Siphon, one Lance.
    assertEquals(1.3f * 1.6f, multiple(HeroClass.WARLOCK, SkillSlot.SKILL_2, 1), 0.12f)
    assertEquals(1.64f * 1.6f, multiple(HeroClass.PALADIN, SkillSlot.SKILL_1, 1), 0.15f)
  }

  @Test fun brambleHexTakesTheSameShareOnSpellPowerToo() {
    fun tick(spellPower: Int): Float = (1..40).map { seed ->
      val g = fighter(HeroClass.WARLOCK, gear = Stats(spellPowerPct = spellPower), seed = seed.toLong())
      g.dummy(Vec2(3f, 0f))
      assertTrue(g.useSkill(SkillSlot.SKILL_1))
      // Out of the crit roll: a plain tick is under the least a crit can be.
      g.hexFields.last().tickDamage / g.plainHit()
    }.filter { it < 0.4f * 1.1f + 1e-3f }.average().toFloat()
    assertEquals(0.4f, tick(0), 0.03f)
    assertEquals("the same share of a hit however much Spell Power", 0.4f, tick(200), 0.03f)
  }

  @Test fun fanOfThornsVenomGrowsWithItsKnives() {
    val g = fighter(HeroClass.WEASEL_SKIRMISHER)
    g.dummy(Vec2(3f, 0f))
    assertTrue(g.useSkill(SkillSlot.SKILL_1))
    val knives = g.projectiles.filter { it.fromHero }
    assertEquals(GameEngine.FAN_KNIVES, knives.size)
    for (k in knives) {
      assertEquals("+45% once, not twice", k.damage * GameEngine.VENOM_SHARE, k.venomDps, 1e-3f)
      val plain = k.damage / (if (k.crit) CombatEngine.CRIT_MULTIPLIER else 1f) / g.plainHit()
      assertTrue("$plain", plain in 1.0875f * 0.89f..1.0875f * 1.11f)
    }
  }

  @Test fun attackSpeedReadiesJudgmentLanceSooner() {
    fun wait(gear: Stats): Float {
      val g = fighter(HeroClass.PALADIN, gear = gear)
      assertTrue(g.useSkill(SkillSlot.SKILL_1))
      var t = 0f
      while (g.cooldownFraction(SkillSlot.SKILL_1) > 0f) { g.idle(1); t += 1 / 60f }
      return t
    }
    assertEquals(4f, wait(Stats.ZERO), 0.05f)
    assertEquals(4f / 1.6f, wait(Stats(attackSpeedPct = 60)), 0.05f)
    assertEquals("Cooldown Reduction still counts", 4f / 1.6f * 0.8f, wait(Stats(attackSpeedPct = 60, cooldownReductionPct = 20)), 0.05f)
    // Only the Lance: the Ward keeps its 12 s.
    val g = fighter(HeroClass.PALADIN, gear = Stats(attackSpeedPct = 60))
    assertTrue(g.useSkill(SkillSlot.SKILL_2))
    g.idle(60 * 11)
    assertTrue(g.cooldownFraction(SkillSlot.SKILL_2) > 0f)
  }

  @Test fun smokeAndCloakSlipsBossBlowsAndNothingElseDoes() {
    fun slipped(boss: EnemyType, cloak: Boolean): Float {
      val g = fighter(HeroClass.WEASEL_SKIRMISHER, gear = Stats(evasionPct = 18))
      val b = g.enemies.first { it.type == boss }
      if (cloak) assertTrue(g.useSkill(SkillSlot.SKILL_2))
      assertEquals(if (cloak) GameEngine.CLOAK_EVASION else 0, g.evasionAgainst(b))
      return (1..3000).count { g.hp = g.stats.maxHp.toFloat(); g.hurtHero(1f, b); g.hp >= g.stats.maxHp } / 3000f
    }
    for (boss in listOf(EnemyType.GRIMFANG, EnemyType.ABBOT_HOLLOWBONE, EnemyType.VESPERA)) {
      assertEquals("$boss, cloaked", 0.35f, slipped(boss, true), 0.04f)
      assertEquals("$boss, in the open", 0f, slipped(boss, false), 0f)
    }
  }

  @Test fun overhealingBecomesABloodWard() {
    // Full life and a hard hit: the Ward is capped at a quarter of Max HP, soaks blows, and fades after 4 s.
    val g = fighter(HeroClass.WARLOCK, gear = Stats(flatDamage = 400))
    val cap = g.stats.maxHp * 0.25f
    g.hp = g.stats.maxHp.toFloat()
    g.dummy(Vec2(1.5f, 0f))
    assertTrue(g.useSkill(SkillSlot.SKILL_2))
    assertEquals(cap, g.shield, 0.01f)
    g.hurtHero(cap / 2f, null)
    assertEquals("life untouched", g.stats.maxHp.toFloat(), g.hp, 0f)
    assertTrue(g.shield in 0.01f..cap)
    g.idle((3.8f * 60).toInt())
    assertTrue("still up", g.shield > 0f)
    g.idle(20)
    assertEquals("4 s", 0f, g.shield, 0f)

    // Badly hurt, the healing all goes to life: no Ward.
    val low = fighter(HeroClass.WARLOCK)
    low.hp = 1f
    low.dummy(Vec2(1.5f, 0f))
    assertTrue(low.useSkill(SkillSlot.SKILL_2))
    assertTrue(low.hp > 1f && low.hp < low.stats.maxHp)
    assertEquals(0f, low.shield, 0f)

    // Slightly hurt: exactly what the bar couldn't hold.
    val some = fighter(HeroClass.WARLOCK)
    some.hp = some.stats.maxHp - 3f
    val foe = some.dummy(Vec2(1.5f, 0f))
    val before = foe.hp
    assertTrue(some.useSkill(SkillSlot.SKILL_2))
    assertEquals(some.stats.maxHp.toFloat(), some.hp, 0f)
    assertTrue(some.shield > 0f && some.shield <= (before - foe.hp) * GameEngine.SIPHON_HEAL * 1.5f)
  }

  @Test fun theMoleIsAsFragileAsEver() {
    assertEquals(63, HeroClass.WARLOCK.baseStats.maxHp)
    assertEquals(6, HeroClass.WARLOCK.hpPerLevel)
  }

  // ============================================================== 2. Bosses

  @Test fun grimfangAndTheAbbotAreUntouched() {
    // v0.63's numbers, written out.
    for ((t, hp, dmg) in listOf(Triple(EnemyType.GRIMFANG, 1120, 16), Triple(EnemyType.ABBOT_HOLLOWBONE, 6768, 46))) {
      assertEquals("$t", hp, t.maxHp)
      assertEquals("$t", dmg, t.damage)
      assertEquals("$t", 1f, t.toughness, 0f)
      assertEquals("$t", 1f, t.might, 0f)
      val e = plainEngine().enemies.first { it.type == t }
      assertEquals("$t", hp.toFloat(), e.maxHp, 0f)
      assertEquals("$t", 1f, e.might, 0f)
    }
    assertEquals(11 to 700, EnemyType.GRIMFANG.let { it.baseDamage to it.baseHp })
    assertEquals(27 to 3600, EnemyType.ABBOT_HOLLOWBONE.let { it.baseDamage to it.baseHp })
    assertEquals(210f * 0.70f, CombatEngine.bossSlamHit(AttackKind.BLIGHT_SLAM, 6), 0.01f)
    assertEquals(308f * 0.72f, CombatEngine.bossSlamHit(AttackKind.BONE_NOVA, 13), 0.01f)
    assertEquals(308f * 0.78f, CombatEngine.bossSlamHit(AttackKind.SHADOW_SLAM, 13), 0.01f)
  }

  @Test fun onlyKragVesperaAndCorvusGrewAndTheirActsWithThem() {
    val grown = mapOf(EnemyType.KRAG to (1.6f to 1f), EnemyType.VESPERA to (2f to 1.2f), EnemyType.BELFRY_MASTER to (1.17f to 1.25f))
    for (t in EnemyType.entries) {
      if (t in setOf(EnemyType.LAST_SMELTER, EnemyType.FALCON_MARSHAL)) continue // Session 79's own
      val act = ActPressure.of(t.zone) // Session 79
      val (hp, dmg) = (grown[t] ?: (1f to 1f)).let { (h, d) -> h * act.toughness to d * (if (t.isBoss) act.bosses else act.might) }
      assertEquals("$t", (t.baseHp * hp * CombatEngine.levelHpScale(t.level)).roundToInt(), t.maxHp)
      assertEquals("$t", (t.baseDamage * dmg * CombatEngine.levelDamageScale(t.level)).roundToInt(), t.damage)
    }
    assertEquals(listOf(2600 to 70, 10400 to 60, 4300 to 84), grown.keys.map { it.baseHp to it.baseDamage })
  }

  @Test fun theirBigTelegraphedBlowsGrewToo() {
    val g = plainEngine(hero(HeroClass.PALADIN, 40))
    val rocks = g.shakeCeiling(g.vespera)
    assertEquals(CombatEngine.referenceHeroHp(30) * GameEngine.ROCK_SHARE * 1.2f * ActPressure.ACT_II.slams, rocks[0].damage, 0.01f)
    assertEquals(ActPressure.ACT_II.slams, g.krag.might, 1e-5f)
    assertEquals(1.25f * ActPressure.ACT_III.slams, g.corvus.might, 1e-5f)
    // Borrowed by a Rift, a creature is sized by the Rift alone.
    val k = g.krag
    k.riftLevel = 25
    assertEquals(1f, k.might, 0f)
    assertEquals(k.type.baseHp * CombatEngine.levelHpScale(25) * k.rank.hpMultiplier, k.maxHp, 0.5f)
  }

  // ============================================================== 3. Packs

  /**
   * The guardrail: whole campaigns of the builds whose secondary skills were buffed. Clearing the map has to stay a fight in every Act: several casts
   * or swings a pack, blows that tell, and hardly ever a pack gone at one press of a button.
   */
  @Test(timeout = 180_000)
  fun normalPacksAreStillFights() {
    val builds = BuildPreset.ALL.filter { it.heroClass != HeroClass.TEDDY_GUARDIAN }
    val played = BalanceSim.play(builds, 2, farm = false)
    played.forEach { assertNull(it.second) }
    val all = played.map { it.first!! }
    for (c in builds.map { it.heroClass }.distinct()) for (act in ActTab.QUESTS) {
      val p = PackPace.of(all.filter { it.preset.heroClass == c }, act)
      val what = "$c in $act: ${p.json()}"
      assertTrue(what, p.count >= (if (act == ActTab.ACT_IV) 20 else 40)) // Session 69: Act IV is one region so far
      assertTrue("too quick: $what", p.seconds >= 3.5f)
      assertTrue("too few presses: $what", p.attacks + p.casts >= 4f)
      assertTrue("no threat: $what", p.taken + p.soaked >= 0.06f)
      assertTrue("one-shot: $what", p.oneShot <= 0.10f)
      assertTrue("wiped at a press: $what", p.wiped <= 0.05f)
      val elite = PackPace.of(all.filter { it.preset.heroClass == c }, act, elite = true)
      assertTrue("elites take longer: $what", elite.seconds > p.seconds)
    }
  }

  @Test fun aPackLogKnowsAOneShotWhenItSeesOne() {
    val g = fighter(HeroClass.PALADIN)
    val rats = g.enemies.filter { it.type == EnemyType.BRIAR_RAT }.take(3)
    val log = PackLog(ActTab.ACT_I, 20, 100f)
    log.cast(Skill.JUDGMENT_LANCE)
    for (r in rats) { val was = r.hp; r.hp = 0f; log.dealt(Skill.JUDGMENT_LANCE.name, r, was) }
    assertEquals(3, log.oneShot.size)
    assertTrue(log.wiped)
    // Half by the sword first: no one-shot, though the Lance ends it.
    val slow = PackLog(ActTab.ACT_I, 20, 100f)
    val r = rats[0]
    slow.cast(Skill.SUNBEAM_SLASH); r.hp = r.maxHp / 2f; slow.dealt(Skill.SUNBEAM_SLASH.name, r, r.maxHp / 2f)
    slow.cast(Skill.JUDGMENT_LANCE); r.hp = 0f; slow.dealt(Skill.JUDGMENT_LANCE.name, r, r.maxHp / 2f)
    assertEquals(1, slow.slain.size)
    assertTrue(slow.oneShot.isEmpty())
    assertFalse(slow.wiped)
  }

  // ============================================================== 4. Oakhaven Watch

  private val w = World()
  private val stations: List<Npc> = w.fixedNpcs.filter { w.inHubInterior(it.pos) }

  @Test fun noTwoPromptsShareASpotInOakhaven() {
    assertEquals(
      setOf(NpcKind.ELDER, NpcKind.WAYSTONE, NpcKind.CAMPFIRE, NpcKind.STASH, NpcKind.BLACKSMITH, NpcKind.RIFT_STONE, NpcKind.ASTROLABE, NpcKind.QUARTERMASTER),
      stations.map { it.kind }.toSet(),
    )
    val spots = stations.map { it.kind.name to it.pos } + ("RETURN_PORTAL" to w.returnPortalSpot)
    for (i in spots.indices) for (j in i + 1 until spots.size) {
      val d = spots[i].second.dist(spots[j].second)
      assertTrue("${spots[i].first} and ${spots[j].first} are $d apart", d >= 2 * GameEngine.TOWN_TALK_RADIUS)
    }
    for (n in stations) assertEquals(GameEngine.TOWN_TALK_RADIUS, w.promptReach(n), 0f)
    // Every open spot in the yard: at most one station answers, and it is the one the prompt names.
    val g = plainEngine(hero())
    var y = w.hub.top + 1f
    while (y < w.hub.bottom - 1f) {
      var x = w.hub.left + 1f
      while (x < w.hub.right - 1f) {
        val p = Vec2(x, y)
        val near = stations.filter { it.pos.dist(p) < w.promptReach(it) }
        assertTrue("$p: ${near.map { it.kind }}", near.size <= 1)
        if (w.resolve(p, GameEngine.HERO_RADIUS).dist(p) < 0.01f) {
          g.placeHero(p)
          assertEquals("$p", near.singleOrNull(), (g.interaction() as? Interaction.WithNpc)?.npc)
        }
        x += 0.5f
      }
      y += 0.5f
    }
  }

  @Test fun theSquareOpensWithNoPromptAndNothingUnderTheSkillBar() {
    val g = plainEngine(hero())
    g.placeHero(w.heroSpawn)
    assertNull("no prompt at spawn", g.interaction())
    // On a 1280 x 720 page the camera leans 1.35 tiles north and the skill bar starts 4.15 tiles below the hero.
    for (n in stations) assertTrue("${n.kind} is under the bar", n.pos.y - w.heroSpawn.y < 4.1f)
    // A hero coming home through a portal can step straight back.
    g.placeHero(w.returnPortalArrival)
    assertTrue(w.returnPortalArrival.dist(w.returnPortalSpot) < GameEngine.TOWN_TALK_RADIUS)
    assertEquals(w.returnPortalArrival, g.pos)
  }

  @Test fun theWellIsWellOutOfTheWay() {
    assertTrue(stations.minOf { it.pos.dist(w.well) } > 3f)
    val yard = w.fixedObstacles.filter { it.kind == ObstacleKind.COTTAGE && it.pos.dist(w.well) < 4f }
    assertTrue("between the western cottages", yard.any { it.pos.y < w.well.y } && yard.any { it.pos.y > w.well.y })
    assertTrue(w.well.x < w.hub.left + 3f)
    assertEquals(1, w.fixedObstacles.count { it.kind == ObstacleKind.WELL })
  }

  // ============================================================== 5. Docs

  @Test fun theDocsAreInStep() {
    val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "CLAUDE.md").exists() && File(it, "gradle.properties").exists() }
    assertTrue(File(root, "CLAUDE.md").readText().let { it.length < 35_000 })
    assertTrue("archived in Session 69", "## Session 64" in File(root, "CHANGELOG.md").readText())
    assertEquals(4, SealKey.entries.size)
    assertTrue(Waystone.OAKHAVEN in Waystone.entries)
  }
}
