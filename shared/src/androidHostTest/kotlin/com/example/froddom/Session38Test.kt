package com.example.froddom

import com.example.froddom.domain.Affix
import com.example.froddom.domain.AffixType
import com.example.froddom.domain.Chronicle
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.Equipment
import com.example.froddom.domain.Flask
import com.example.froddom.domain.ForgeResult
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.OrbCrafting
import com.example.froddom.domain.OrbPouch
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RegionQuestState
import com.example.froddom.domain.RelicLegend
import com.example.froddom.domain.Rifts
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SkillSlot
import com.example.froddom.domain.Slot
import com.example.froddom.domain.Stats
import com.example.froddom.domain.StoryState
import com.example.froddom.domain.UniqueItems
import com.example.froddom.domain.UniquePower
import com.example.froddom.domain.UniqueSource
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hit
import com.example.froddom.engine.ProjectileKind
import com.example.froddom.engine.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.random.Random

/** Session 38: rarer, level-gated Uniques with rule-breaking powers, the Orb of Unmaking, and Shadow Clones kept on this side of the wall. */
class Session38Test {
  private fun relic(power: UniquePower, slot: Slot = Slot.RING): Item {
    val legend = RelicLegend.entries.first { it.power == power }
    return Item(5000L + power.ordinal, legend.displayName, slot, Rarity.RELIC, 20, Stats(), emptyList())
  }

  private fun wearing(heroClass: HeroClass, vararg powers: UniquePower): HeroState = hero(heroClass, 20).copy(
    equipment = Equipment(powers.mapIndexed { i, p -> Slot.entries[i].let { it to relic(p, it) } }.toMap()),
  )

  /** An engine in the Hollow with every creature parked, and [count] sturdy rats in a row to the hero's east. */
  private fun lineUp(h: HeroState, count: Int, first: Float = 2f, gap: Float = 1.2f): Pair<GameEngine, List<Enemy>> {
    val g = plainEngine(h)
    g.toTheHollow()
    val rats = g.enemies.filter { it.type == EnemyType.BRIAR_RAT && !it.pooled }.take(count)
    rats.forEachIndexed { i, e ->
      e.pos = g.pos + Vec2(first + gap * i, 0f)
      e.hp = 1e6f
      e.stunTimer = 999f
    }
    return g to rats
  }
  private fun GameEngine.run(seconds: Float) = repeat((seconds * 60).toInt()) { update(1 / 60f, Vec2.ZERO, attackHeld = false) }
  private fun lost(e: Enemy) = 1e6f - e.hp

  // ---- 1. Drop rates and item level gates ----

  @Test fun uniquesDropAQuarterAsOftenAtAnyMagicFind() {
    val n = 400_000
    for ((mf, before) in listOf(0 to 0.006f, 20 to 0.009f, 60 to 0.015f, 100 to 0.021f)) {
      val gen = LootGenerator(Random(38))
      val share = (1..n).count { gen.rollRarity(mf) == Rarity.RELIC } / n.toFloat()
      assertEquals("+$mf magic find", before / 4f, share, before * 0.04f)
      assertEquals(before / 4f, LootGenerator.relicWeight(mf) / LootGenerator.RARITY_ROLL.toFloat(), 1e-6f)
    }
    // The Rift Guardians' bonus Uniques too: they were 14% and 17% at Tier 1.
    val plan = Rifts.roll(1, Random(1)).copy(empowered = false)
    assertEquals(0.035f, GameEngine.guardianRelicChance(plan), 1e-5f)
    assertEquals(0.0425f, GameEngine.guardianUniqueChance(plan), 1e-5f)
  }

  @Test fun theRollsThatAreNoLongerUniquesBecomeRaresAndTheRestAreUnchanged() {
    val new = LootGenerator(Random(4))
    val old = Random(4)
    repeat(50_000) {
      val roll = old.nextInt(1000)
      val was = if (roll < 6) Rarity.RELIC else if (roll / 10 < 12) Rarity.RARE else if (roll / 10 < 40) Rarity.MAGIC else Rarity.NORMAL
      val now = new.rollRarity()
      if (was == Rarity.RELIC) assertTrue(now == Rarity.RELIC || now == Rarity.RARE) else assertEquals(was, now)
    }
  }

  @Test fun noUniqueDropsBelowItsItemLevel() {
    val gen = LootGenerator(Random(7))
    for (lvl in 1..25) {
      val seen = List(400) { gen.roll(lvl, minRarity = Rarity.RELIC) }
      for (item in seen) {
        assertTrue("${item.name} at iLvl $lvl", item.uniqueMinLevel in 1..lvl)
        assertNotNull(item.name, item.power)
        RelicLegend.of(item)?.let { assertTrue("${item.name} as ${item.slot}", it.slots.isEmpty() || item.slot in it.slots) }
      }
      // Session 56: nor above the last one of its window.
      for (item in seen) assertTrue("${item.name} at iLvl $lvl", lvl in item.unique!!.window)
      assertEquals("Attacks Pierce at iLvl $lvl", lvl >= 17, seen.any { it.power == UniquePower.ATTACKS_PIERCE })
    }
    val names = (1..30).flatMap { lvl -> List(400) { gen.roll(lvl, minRarity = Rarity.RELIC, source = UniqueSource.RIFT).name } }.toSet()
    assertEquals("every Unique still drops", UniqueItems.ALL.filter { it.minItemLevel <= 29 }.map { it.displayName }.toSet(), names)
  }

  @Test fun everySlotAlwaysHasAUniqueToOffer() {
    val gen = LootGenerator(Random(8))
    for (slot in Slot.GEAR) for (lvl in 1..25) assertEquals(slot, gen.roll(lvl, Rarity.RELIC, slot, parodies = false).slot)
    assertTrue(RelicLegend.entries.filter { it.power == UniquePower.ATTACKS_PIERCE }.all { it.minItemLevel >= 17 })
    assertEquals("every power is on something", UniquePower.entries.toSet(), UniqueItems.ALL.map { it.power }.toSet())
  }

  @Test fun anOldLowLevelCopyStillAsksForItsUniquesLevel() {
    val old = Item(1, RelicLegend.THOUSAND_THORNS.displayName, Slot.MAIN_HAND, Rarity.RELIC, 5, Stats(), emptyList())
    assertEquals(16, old.requiredLevel)
    assertNotNull(hero(level = 15).equipBlocker(old))
    assertNull(hero(level = 16).equipBlocker(old))
  }

  @Test fun onlyUniquesHavePowers() {
    val gen = LootGenerator(Random(9))
    repeat(500) { assertNull(gen.roll(25, minRarity = Rarity.RARE).takeIf { it.rarity == Rarity.RARE }?.power) }
    assertNull(gen.rollSetItem(20).power)
    val crown = gen.roll(25, Rarity.RELIC, Slot.HEAD, parodies = false).copy(name = Chronicle.CROWN_NAME)
    assertEquals(UniquePower.EXTRA_FLASK, crown.power)
    // Saved by name alone.
    val h = wearing(HeroClass.WARLOCK, UniquePower.ATTACKS_PIERCE, UniquePower.EMBER_STEP)
    assertEquals(h.powers, SaveCodec.decode(SaveCodec.encode(h))!!.powers)
  }

  // ---- 2. Powers ----

  @Test fun briarKnivesPierceEveryFoeInLine() {
    fun struck(h: HeroState): List<Enemy> {
      val (g, rats) = lineUp(h, 4)
      assertTrue(g.useSkill(SkillSlot.SKILL_1))
      val middle = g.projectiles.filter { it.kind == ProjectileKind.THORN_KNIFE }[2]
      g.projectiles.retainAll { it === middle }
      g.run(0.8f)
      return rats.filter { lost(it) > 0f }
    }
    assertEquals("the knife stops at the first foe", 1, struck(hero(HeroClass.WEASEL_SKIRMISHER, 20)).size)
    assertEquals("and now passes through all four", 4, struck(wearing(HeroClass.WEASEL_SKIRMISHER, UniquePower.ATTACKS_PIERCE)).size)
  }

  @Test fun aPiercingBoltHitsHarderForEveryFoePassed() {
    fun blows(h: HeroState): List<Float> {
      val (g, rats) = lineUp(h, 5)
      assertTrue(g.useSkill(SkillSlot.ATTACK))
      g.run(0.8f)
      return rats.map { lost(it) }
    }
    val plain = blows(hero(HeroClass.WARLOCK, 20))
    assertTrue("Void Bolts always pierced", plain.all { it > 0f && it == plain[0] })
    val power = blows(wearing(HeroClass.WARLOCK, UniquePower.ATTACKS_PIERCE))
    for ((i, ramp) in listOf(1f, 1.2f, 1.4f, 1.6f, 1.6f).withIndex()) assertEquals("foe ${i + 1}", ramp, power[i] / power[0], 0.02f)
  }

  @Test fun attacksPierceLengthensAndWidensMeleeSwings() {
    for (c in listOf(HeroClass.PALADIN, HeroClass.TEDDY_GUARDIAN, HeroClass.WEASEL_SKIRMISHER)) {
      fun far(h: HeroState): Boolean {
        val reach = when (c) { HeroClass.PALADIN -> GameEngine.SLASH_RADIUS; HeroClass.TEDDY_GUARDIAN -> GameEngine.SMASH_RADIUS; else -> GameEngine.VIPER_RADIUS }
        val (g, rats) = lineUp(h, 1, first = reach * 1.15f + EnemyType.BRIAR_RAT.radius)
        g.useSkill(SkillSlot.ATTACK)
        return lost(rats[0]) > 0f
      }
      assertFalse("$c reaches that far bare-handed", far(hero(c, 20)))
      assertTrue("$c", far(wearing(c, UniquePower.ATTACKS_PIERCE)))
    }
  }

  @Test fun everyThirdBasicAttackIsDoubled() {
    for (c in HeroClass.entries) {
      val (g, _) = lineUp(wearing(c, UniquePower.TWIN_VOLLEY), 1)
      val extra = (1..6).map {
        g.run(1.5f) // well past the swing's cooldown (and the Sunbeam combo's window), every bolt gone
        g.projectiles.clear()
        assertTrue(g.useSkill(SkillSlot.ATTACK))
        if (c.isCaster) g.projectiles.size - 1 else g.projectiles.count { it.kind == ProjectileKind.SHOCKWAVE }
      }
      assertEquals("$c", listOf(0, 0, 1, 0, 0, 1), extra)
    }
    // Both bolts strike a lone foe.
    val (g, rats) = lineUp(wearing(HeroClass.WARLOCK, UniquePower.TWIN_VOLLEY), 1, first = 4f)
    repeat(2) { g.useSkill(SkillSlot.ATTACK); g.run(1.5f) }
    val before = lost(rats[0])
    g.useSkill(SkillSlot.ATTACK)
    g.run(1f)
    assertTrue("${lost(rats[0]) - before} against ${before / 2} a bolt", lost(rats[0]) - before > 1.5f * before / 2)
  }

  @Test fun windStrideHastensTheHeroForTwoSeconds() {
    val (g, _) = lineUp(wearing(HeroClass.PALADIN, UniquePower.WIND_STRIDE), 0)
    val base = g.heroMoveSpeed()
    assertTrue(g.useSkill(SkillSlot.DASH))
    assertEquals(base * 1.3f, g.heroMoveSpeed(), 0.01f)
    g.run(1.9f)
    assertTrue(g.heroMoveSpeed() > base)
    g.run(0.2f)
    assertEquals(base, g.heroMoveSpeed(), 0.001f)
  }

  @Test fun emberStepBurnsTheWayTheHeroWent() {
    for (c in HeroClass.entries) {
      val (g, rats) = lineUp(wearing(c, UniquePower.EMBER_STEP), 1)
      val start = g.pos
      rats[0].pos = start + Vec2(0f, 6f)
      g.update(1 / 60f, Vec2(1f, 0f), attackHeld = false) // face east
      assertTrue("$c", g.useSkill(SkillSlot.DASH))
      g.run(0.5f)
      val t = g.embers.single()
      assertTrue("$c: the trail follows the hero: ${t.from} to ${t.to}, hero ${g.pos}", t.to.dist(g.pos) < 0.2f && t.from.dist(t.to) > 2f)
      rats[0].pos = (t.from + t.to) * 0.5f
      g.run(1.2f)
      assertTrue("$c: standing on it burns", lost(rats[0]) > 0f)
      g.run(2f)
      assertTrue(g.embers.isEmpty())
    }
  }

  @Test fun theFourthFlaskCharge() {
    val ring = relic(UniquePower.EXTRA_FLASK)
    val g = plainEngine(hero(level = 20).copy(bag = listOf(ring)))
    assertEquals(3, g.hero.maxFlask)
    g.rest()
    assertEquals(3, g.hero.flask.charges)
    assertTrue(g.equip(ring))
    assertEquals(4, g.hero.maxFlask)
    assertEquals("putting it on only makes room", 3, g.hero.flask.charges)
    g.toTheHollow()
    repeat(Flask.KILLS_PER_CHARGE) { i ->
      val rat = g.enemies.filter { it.type == EnemyType.BRIAR_RAT && it.alive && !it.pooled }[0]
      g.damageEnemy(rat, Hit(1e7f, false), lifeOnHit = false)
      assertEquals("after ${i + 1} kills", if (i == 2) 4 else 3, g.hero.flask.charges)
    }
    assertEquals(4, SaveCodec.decode(SaveCodec.encode(g.hero))!!.flask.charges)
    // Four sips, not five; a rest fills all four.
    repeat(4) { g.hp = 1f; assertTrue("sip ${it + 1}", g.drinkFlask()) }
    g.hp = 1f
    assertFalse(g.drinkFlask())
    g.rest()
    assertEquals(4, g.hero.flask.charges)
    // Taken off, the fourth is spilt, and no save can smuggle it back.
    assertTrue(g.unequip(Slot.RING))
    assertEquals(3, g.hero.flask.charges)
    assertEquals(3, SaveCodec.decode(SaveCodec.encode(g.hero).replace("flask=3,", "flask=4,"))!!.flask.charges)
  }

  @Test fun theFlaskRefillsEveryEightSecondsOfFighting() {
    val (g, rats) = lineUp(wearing(HeroClass.PALADIN, UniquePower.FLASK_RECHARGE).copy(flask = Flask(0)), 1, first = 5f)
    g.run(20f)
    assertEquals("nothing out of combat", 0, g.hero.flask.charges)
    fun fight(seconds: Int) = repeat(seconds) { g.damageEnemy(rats[0], Hit(1f, false), lifeOnHit = false); g.run(1f) }
    fight(7)
    assertEquals(0, g.hero.flask.charges)
    fight(2)
    assertEquals(1, g.hero.flask.charges)
    fight(40)
    assertEquals("never past full", 3, g.hero.flask.charges)
  }

  // ---- 3. Orb of Unmaking ----

  private fun rare(vararg types: AffixType, rarity: Rarity = Rarity.RARE) =
    LootGenerator(Random(2)).roll(15, Rarity.RARE, Slot.RING).copy(id = 77, name = "Gloom Coil", rarity = rarity, affixes = types.mapIndexed { i, t -> Affix(t, i + 5) })

  @Test fun unmakingRemovesExactlyOneAffixAtRandom() {
    val item = rare(AffixType.MAX_HP, AffixType.CRIT_CHANCE, AffixType.ARMOUR, AffixType.MAX_MANA)
    val gone = mutableMapOf<AffixType, Int>()
    for (seed in 0 until 400) {
      val h = hero(level = 20).copy(bag = listOf(item), orbs = OrbPouch().add(CraftOrb.UNMAKING, 2))
      val r = OrbCrafting.craft(h, item.id, CraftOrb.UNMAKING, LootGenerator(Random(seed))) as ForgeResult.Success
      assertEquals(3, r.item.affixes.size)
      assertTrue("the rest keep their values and order", item.affixes.filter { it in r.item.affixes } == r.item.affixes)
      assertEquals(Rarity.RARE, r.item.rarity)
      assertEquals(item.name, r.item.name)
      assertEquals(1, r.hero.orbs[CraftOrb.UNMAKING])
      val type = (item.affixes - r.item.affixes.toSet()).single().type
      gone[type] = (gone[type] ?: 0) + 1
    }
    assertEquals(4, gone.size)
    assertTrue("each about as likely: $gone", gone.values.all { it in 60..140 })
  }

  @Test fun unmakingTakesMagicAndRareItemsOnly() {
    val gen = LootGenerator(Random(3))
    assertNull(OrbCrafting.restriction(CraftOrb.UNMAKING, rare(AffixType.MAX_HP)))
    assertNotNull(OrbCrafting.restriction(CraftOrb.UNMAKING, rare()))
    assertNotNull(OrbCrafting.restriction(CraftOrb.UNMAKING, gen.rollBase(10)))
    assertNotNull(OrbCrafting.restriction(CraftOrb.UNMAKING, gen.rollSetItem(16)))
    assertNotNull(OrbCrafting.restriction(CraftOrb.UNMAKING, gen.roll(20, Rarity.RELIC)))
    // A Magic item's name follows the affixes it has left.
    val magic = rare(AffixType.MAX_HP, AffixType.CRIT_CHANCE, rarity = Rarity.MAGIC)
    val left = OrbCrafting.apply(CraftOrb.UNMAKING, magic, gen)
    assertEquals(LootGenerator.magicName(magic.baseName, left.affixes), left.name)
    assertEquals(1, left.affixes.size)
    val pouch = OrbPouch().add(CraftOrb.UNMAKING, 3)
    assertEquals(pouch, OrbPouch.decode(pouch.encode()))
  }

  @Test fun unmakingFallsFromElitesChestsBossesAndRiftsButNotCommonCreatures() {
    val gen = LootGenerator(Random(6))
    assertTrue(List(20_000) { OrbCrafting.randomOrb(gen) }.none { it == CraftOrb.UNMAKING })
    fun found(times: Int, act: GameEngine.() -> Unit): Int = (1L..times).count { seed ->
      val g = plainEngine(endgameHero(20), seed)
      g.act()
      g.drops.any { it.orb == CraftOrb.UNMAKING }
    }
    fun GameEngine.slay(e: Enemy) = damageEnemy(e, Hit(1e8f, false), lifeOnHit = false)
    val bosses = found(40) { slay(abbot) }
    assertTrue("bosses: $bosses of 40", bosses in 3..20)
    // Wing Wardens are Named Rares; a whole region's four of them stand for the elites.
    val elites = found(40) { enemies.filter { it.type.isWarden }.forEach { slay(it) } }
    assertTrue("elites: $elites of 40", elites in 5..28)
    val common = found(10) { enemies.filter { !it.pooled && !it.type.isBoss && !it.type.alwaysNamed }.take(60).forEach { slay(it) } }
    assertEquals(0, common)
  }

  // ---- 4. Shadow Clones ----

  @Test fun shadowClonesNeverStepOutBehindAWall() {
    val g = plainEngine(
      endgameHero(25).copy(
        foundryQuest = RegionQuestState(QuestStage.COMPLETE, 14, true), highroadQuest = RegionQuestState(QuestStage.COMPLETE, 16, true),
        story = StoryState(crownReforged = true),
      ).riftsOpen(),
    )
    g.placeHero(g.world.riftStone + Vec2(0f, 1.2f))
    g.planRift(1)
    assertTrue(g.openRift())
    val v = g.riftGuardian
    v.type = EnemyType.INQUISITOR_VANE
    // Two rooms with one tile of rock between them, and no way round.
    val a = g.riftRun!!.layout.chambers[0]
    val (l, t) = a[0] to a[1]
    g.world.buildRift(listOf(intArrayOf(l, t, l + 6, t + 7), intArrayOf(l + 7, t, l + 13, t + 7)), g.riftRun!!.plan.biome)
    val wall = l + 6f
    v.pos = Vec2(wall - 0.9f, t + 3.5f)
    g.placeHero(Vec2(l + 1f, t + 3.5f))
    val r = EnemyType.VANE_SHADOW.radius
    val angles = List(72) { it * 2f * PI.toFloat() / 72 }
    assertTrue("a blind step would cross it", angles.any { g.world.resolve(v.pos + Vec2.fromAngle(it, GameEngine.CLONE_DISTANCE), r).x > wall + 1f })
    for (angle in angles) {
      val p = g.cloneSpot(v, angle, r)
      assertTrue("$angle: $p", p.x < wall && g.world.walkable(v.pos, p) && g.world.lineOfSight(v.pos, p) && g.world.lineOfSight(g.pos, p))
      assertTrue("beside him, not inside him", p.dist(v.pos) > 1f)
    }
    repeat(30) {
      assertEquals(2, g.summonClones(v, 2))
      assertTrue(g.liveClones().all { it.pos.x < wall })
      g.liveClones().forEach { g.damageEnemy(it, Hit(1e8f, false), lifeOnHit = false) }
    }
  }

  @Test fun emberTicksAreAFractionOfASwing() {
    val (g, rats) = lineUp(wearing(HeroClass.PALADIN, UniquePower.EMBER_STEP), 1)
    g.useSkill(SkillSlot.DASH)
    val h = HeroClass.PALADIN
    val swing = h.baseDamage + g.stats.flatDamage
    assertTrue(g.embers.single().tickDamage < swing * CombatEngine.CRIT_MULTIPLIER * 0.5f)
    assertTrue(rats.isNotEmpty())
  }
}
