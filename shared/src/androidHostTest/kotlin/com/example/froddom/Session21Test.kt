package com.example.froddom

import com.example.froddom.domain.ClassBaseMode
import com.example.froddom.domain.ClassBases
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.Item
import com.example.froddom.domain.ItemSet
import com.example.froddom.domain.LootFilter
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.Skill
import com.example.froddom.domain.SkillSlot
import com.example.froddom.domain.SkirmisherTraits
import com.example.froddom.domain.Slot
import com.example.froddom.domain.StarterKit
import com.example.froddom.domain.Stats
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.FloatKind
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.ProjectileKind
import com.example.froddom.engine.SpriteAnimation
import com.example.froddom.engine.SpriteMotion
import com.example.froddom.engine.SpritePose
import com.example.froddom.engine.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

/**
 * Session 21: the 4th playable hero, the Weasel Skirmisher ("Whisper"): class stats, starter kit and saves, the four
 * skills (Viper Slash Venom, Shadow-Step Lunge, Fan of Thorns, Smoke & Cloak), class-base affinity and the 3-piece
 * Night-Weasel's Whisper set.
 */
class Session21Test {

  private val weasel = HeroClass.WEASEL_SKIRMISHER

  /** A Weasel on a quiet stretch of the Briar trail with every creature parked, and [n] creatures put back in play. */
  private fun skirmish(level: Int = 8, seed: Long = 21L): GameEngine {
    val g = plainEngine(hero(weasel, level), seed)
    g.toTheHollow()
    return g
  }

  /** A sturdy, stunned target creature [offset] from the hero (stunned so it neither moves nor hits back). */
  private fun GameEngine.dummy(index: Int, offset: Vec2, type: EnemyType = EnemyType.BRIAR_BOAR): Enemy {
    val e = enemies.filter { it.type == type && !it.minion && !it.rift }[index]
    e.pos = pos + offset
    e.stunTimer = 999f
    e.hp = 1e6f
    return e
  }

  private fun GameEngine.tick(n: Int) = repeat(n) {
    hp = stats.maxHp.toFloat()
    update(1 / 60f, Vec2.ZERO, attackHeld = false)
  }

  // ============================================================== 1. Creation, stats, saves

  @Test fun theWeaselIsTheFourthPlayableClassWithItsOwnSkillKit() {
    assertEquals(4, HeroClass.entries.size)
    assertEquals("Whisper", weasel.defaultName)
    assertEquals("Weasel Skirmisher", weasel.displayName)
    assertEquals(
      listOf(Skill.VIPER_SLASH, Skill.FAN_OF_THORNS, Skill.SMOKE_AND_CLOAK, Skill.SHADOW_STEP_LUNGE),
      SkillSlot.entries.map { weasel.skill(it) },
    )
    assertEquals(4.5f, Skill.SHADOW_STEP_LUNGE.cooldown, 0f)
    assertEquals(6f, Skill.FAN_OF_THORNS.cooldown, 0f)
    assertEquals(11f, Skill.SMOKE_AND_CLOAK.cooldown, 0f)
    assertFalse(weasel.usesRage)
    assertFalse("a melee hero: attack speed drives Viper Slash", weasel.isCaster)
    val p = HeroProfile.create("", weasel)
    assertEquals("Whisper", p.name)
  }

  @Test fun baseStatsAreFastCritEvasiveAndFragile() {
    val s = weasel.baseStats
    assertEquals(SkirmisherTraits.ATTACK_SPEED_PCT, s.attackSpeedPct)
    assertEquals(22, s.attackSpeedPct) // Session 22: was 35
    assertEquals(HeroClass.PALADIN.baseStats.critChance + 12, s.critChance)
    assertEquals(12, s.evasionPct)
    assertEquals(HeroClass.PALADIN.moveSpeed * 1.08f, weasel.moveSpeed, 1e-4f) // Session 22: was 1.15
    // Session 22: a 1.22x attack rate (was 1.35x): Viper Slash's 0.4 s swing comes round every ~0.328 s ungeared.
    assertEquals(0.4f / 1.22f, CombatEngine.attackInterval(Skill.VIPER_SLASH.cooldown, s.attackSpeedPct), 1e-4f)
    // Balanced by the thinnest melee hide: less HP and armour than the Paladin and Guardian at every level.
    for (lv in listOf(1, 10, 25)) {
      val w = hero(weasel, lv).stats
      for (other in listOf(HeroClass.PALADIN, HeroClass.TEDDY_GUARDIAN)) {
        val o = hero(other, lv).stats
        assertTrue("HP at Lv $lv vs $other", w.maxHp < o.maxHp)
        assertTrue("armour at Lv $lv vs $other", w.armour < o.armour)
      }
      assertTrue("still sturdier than the glass-cannon Warlock", w.maxHp > hero(HeroClass.WARLOCK, lv).stats.maxHp)
    }
    // Level scaling: +11 HP and +1 armour a level.
    assertEquals(s.maxHp + 11 * 9, hero(weasel, 10).stats.maxHp)
    assertEquals(s.armour + 9, hero(weasel, 10).stats.armour)
    // The engine's run speed is 1.08x the Paladin's (Session 22: was 1.15x).
    assertEquals(plainEngine(hero(HeroClass.PALADIN)).heroMoveSpeed() * 1.08f, plainEngine(hero(weasel)).heroMoveSpeed(), 1e-3f)
  }

  @Test fun aNewWeaselStartsInAFangDirkAndTunicWearableAtLevelOne() {
    val h = StarterKit.newHero(HeroProfile.create("Whisper", weasel))
    val dirk = assertNotNull(h.equipment[Slot.MAIN_HAND]).let { h.equipment[Slot.MAIN_HAND]!! }
    val tunic = h.equipment[Slot.CHEST]!!
    assertEquals(StarterKit.DIRK_NAME, dirk.name)
    assertEquals("Fang-Dirk", dirk.baseName)
    assertEquals(StarterKit.TUNIC_NAME, tunic.name)
    assertEquals(1, dirk.requiredLevel)
    assertEquals(1, tunic.requiredLevel)
    assertEquals(3L, h.nextItemId)
    assertTrue("the dirk's native implicit counts", h.stats.attackSpeedPct > weasel.baseStats.attackSpeedPct)
    // A Fang-Dirk off the ground still needs Lv 4: only the starter piece is exempt.
    val dropped = Item(99, "Fang-Dirk", Slot.MAIN_HAND, Rarity.NORMAL, 4, LootGenerator.base("Fang-Dirk")!!.implicit(4), emptyList(), "Fang-Dirk")
    assertEquals(4, dropped.requiredLevel)
    // Other classes start bare, as before.
    for (c in listOf(HeroClass.PALADIN, HeroClass.WARLOCK, HeroClass.TEDDY_GUARDIAN)) {
      assertTrue(StarterKit.newHero(HeroProfile.create("", c)).equipment.items.isEmpty())
    }
  }

  @Test fun aWeaselRoundTripsThroughTheSaveCodec() {
    val h = StarterKit.newHero(HeroProfile.create("Whisper", weasel)).copy(level = 7, gold = 321)
    val back = SaveCodec.decode(SaveCodec.encode(h))
    assertNotNull(back)
    back!!
    assertEquals(weasel, back.heroClass)
    assertEquals("Whisper", back.profile.name)
    assertEquals(7, back.level)
    assertEquals(h.equipment, back.equipment)
    assertEquals(h.stats, back.stats)
    assertEquals(1, back.equipment[Slot.MAIN_HAND]!!.requiredLevel)
  }

  // ============================================================== 2. The four skills

  @Test fun viperSlashStrikesTwiceAndStacksVenomThatTicks() {
    val g = skirmish()
    val e = g.dummy(0, Vec2(1.2f, 0f))
    var swings = 0
    while (e.venomStacks < 3 && swings < 200) {
      g.tick(30)
      assertTrue(g.useSkill(SkillSlot.ATTACK))
      swings++
    }
    assertTrue("Venom stacks up over a flurry ($swings swings)", e.venomStacks >= 3)
    assertTrue(e.venomStacks <= GameEngine.VENOM_MAX_STACKS)
    // Stacks cap at 5 and every application refreshes the timer.
    repeat(10) { g.applyVenom(e, 5f) }
    assertEquals(GameEngine.VENOM_MAX_STACKS, e.venomStacks)
    assertEquals(GameEngine.VENOM_DURATION, e.venomTimer, 1e-4f)
    // It ticks: 5 stacks drain HP over a second with no further hits, shown as Venom numbers.
    val before = e.hp
    g.tick(61)
    assertTrue("Venom drained ${before - e.hp}", before - e.hp > 0f)
    assertTrue(g.floats.any { it.kind == FloatKind.VENOM })
    // And it wears off.
    g.tick(60 * 5)
    assertEquals(0, e.venomStacks)
  }

  @Test fun viperSlashCritsHarderThanOtherHits() {
    val st = Stats(flatDamage = 10)
    val plain = CombatEngine.heroHit(st, weasel, 8, 1f, Random(3))
    val crit = CombatEngine.heroHit(st, weasel, 8, 1f, Random(3), critMultiplier = GameEngine.VIPER_CRIT_MULTIPLIER, forceCrit = true)
    assertFalse(plain.crit)
    assertTrue(crit.crit)
    assertEquals(GameEngine.VIPER_CRIT_MULTIPLIER, crit.amount / plain.amount, 1e-3f)
    assertTrue(GameEngine.VIPER_CRIT_MULTIPLIER > CombatEngine.CRIT_MULTIPLIER)
    // Session 22: trimmed from 2.2x.
    assertEquals(1.95f, GameEngine.VIPER_CRIT_MULTIPLIER, 1e-4f)
  }

  @Test fun shadowStepLungeDashesThroughALineOfFoesAndGrantsEvasion() {
    val g = skirmish()
    val near = g.dummy(0, Vec2(1.5f, 0f))
    val far = g.dummy(1, Vec2(3.5f, 0.2f))
    val aside = g.dummy(2, Vec2(2f, 3f))
    val start = g.pos
    assertEquals(SkirmisherTraits.EVASION, g.evasionChance())
    assertTrue(g.useSkill(SkillSlot.DASH))
    assertTrue("untouchable while dashing", g.dashTimer > 0f)
    assertEquals(SkirmisherTraits.EVASION + GameEngine.STEP_LUNGE_EVASION, g.evasionChance())
    assertTrue("pierces the first foe", near.hp < 1e6f)
    assertTrue("and the one behind it", far.hp < 1e6f)
    assertEquals("not one off to the side", 1e6f, aside.hp, 0f)
    g.tick(30)
    assertTrue("a real dash: moved ${g.pos.dist(start)}", g.pos.dist(start) > 3f)
    g.tick(120)
    assertEquals("the buff lasts 2 s", SkirmisherTraits.EVASION, g.evasionChance())
  }

  @Test fun fanOfThornsLoosesFivePoisonedKnivesInACone() {
    val g = skirmish()
    val target = g.dummy(0, Vec2(4f, 0f))
    assertTrue(g.useSkill(SkillSlot.SKILL_1))
    val knives = g.projectiles.filter { it.kind == ProjectileKind.THORN_KNIFE }
    assertEquals(5, knives.size)
    assertTrue(knives.all { it.fromHero && !it.pierce && it.venomDps > 0f && it.slowFactor == GameEngine.FAN_SLOW })
    val angles = knives.map { it.vel.angle }.sorted()
    assertEquals("a 60-degree cone", GameEngine.FAN_SPREAD, angles.last() - angles.first(), 1e-3f)
    assertTrue("centred on the target", abs(angles.sum() / 5f) < 0.05f)
    g.tick(30)
    assertTrue(target.hp < 1e6f)
    assertTrue("poisoned", target.venomStacks >= 1)
    assertTrue("slowed 30%", target.slowTimer > 0f)
    assertEquals(0.7f, target.slowFactor, 1e-4f)
    // The knives that struck are spent (they don't pierce); the outer ones that missed fly on.
    val live = g.projectiles.filter { it.kind == ProjectileKind.THORN_KNIFE }
    assertTrue("${live.size} knives left", live.size < 5)
    assertTrue(live.none { target.id in it.hitIds })
  }

  @Test fun smokeAndCloakSlowsFoesBoostsEvasionAndForcesTheNextCrit() {
    val g = skirmish()
    val inside = g.dummy(0, Vec2(1.2f, 0f))
    assertTrue(g.useSkill(SkillSlot.SKILL_2))
    assertEquals(1, g.smokes.size)
    assertTrue(g.sureCrit)
    assertEquals(SkirmisherTraits.EVASION + GameEngine.CLOAK_EVASION, g.evasionChance())
    g.tick(2)
    assertTrue("slowed in the smoke", inside.slowTimer > 0f)
    assertEquals(GameEngine.SMOKE_SLOW, inside.slowFactor, 1e-4f)
    // The very next hit is a Critical Strike, whatever the crit roll says.
    val before = g.floats.size
    assertTrue(g.useSkill(SkillSlot.ATTACK))
    val firstHit = g.floats.drop(before).first { it.kind == FloatKind.CRIT || it.kind == FloatKind.DAMAGE }
    assertEquals(FloatKind.CRIT, firstHit.kind)
    assertFalse("spent", g.sureCrit)
    // The cloak lasts 3 s.
    g.tick(60 * 3 + 5)
    assertEquals(SkirmisherTraits.EVASION, g.evasionChance())
  }

  @Test fun theSureCritHoldsAcrossSeeds() {
    for (seed in 1L..25L) {
      val g = skirmish(seed = seed)
      g.dummy(0, Vec2(1.2f, 0f))
      assertTrue(g.useSkill(SkillSlot.SKILL_2))
      g.tick(25)
      val before = g.floats.size
      assertTrue(g.useSkill(SkillSlot.ATTACK))
      assertEquals("seed $seed", FloatKind.CRIT, g.floats.drop(before).first { it.kind == FloatKind.CRIT || it.kind == FloatKind.DAMAGE }.kind)
    }
  }

  @Test fun evasionSlipsBlowsAtTheBuffedRateAndABossOnlyInTheCloak() {
    fun evadeRate(cloak: Boolean, type: EnemyType = EnemyType.BRIAR_RAT): Float {
      val g = skirmish(level = 20, seed = 5L)
      val src = g.dummy(0, Vec2(6f, 6f), type)
      if (cloak) assertTrue(g.useSkill(SkillSlot.SKILL_2))
      var evaded = 0
      repeat(3000) {
        g.hp = g.stats.maxHp.toFloat()
        g.hurtHero(1f, src)
        if (g.hp >= g.stats.maxHp) evaded++
      }
      return evaded / 3000f
    }
    assertEquals(0.12f, evadeRate(cloak = false), 0.03f)
    assertEquals(0.47f, evadeRate(cloak = true), 0.04f)
    assertEquals("bosses see through ordinary footwork", 0f, evadeRate(cloak = false, type = EnemyType.GRIMFANG), 0f)
    assertEquals("but not the smoke (Session 64)", 0.35f, evadeRate(cloak = true, type = EnemyType.GRIMFANG), 0.04f)
  }

  @Test fun theFourFrameSpriteRunsDashesAndFlinchesInItsOwnFrames() {
    val walk = (0 until 12).map { SpriteAnimation.pose(SpriteMotion(time = it / 12f, moving = true, facingRight = true, runFrames = true)) }.toSet()
    assertEquals(setOf(SpritePose.IDLE, SpritePose.RUN), walk)
    assertEquals(SpritePose.RUN, SpriteAnimation.pose(SpriteMotion(0f, moving = true, facingRight = true, runFrames = true, dashing = true)))
    assertEquals(SpritePose.HURT, SpriteAnimation.pose(SpriteMotion(0f, moving = false, facingRight = true, runFrames = true, hurt = true)))
    assertEquals(SpritePose.ACTION, SpriteAnimation.pose(SpriteMotion(0f, moving = true, facingRight = true, sinceAction = 0.05f, runFrames = true)))
    // 2-frame characters are unchanged.
    val old = (0 until 12).map { SpriteAnimation.pose(SpriteMotion(time = it / 12f, moving = true, facingRight = true)) }.toSet()
    assertEquals(setOf(SpritePose.IDLE, SpritePose.ACTION), old)
    assertEquals(SpritePose.IDLE, SpriteAnimation.pose(SpriteMotion(0f, moving = false, facingRight = true, hurt = true)))
  }

  // ============================================================== 3. Class bases and the 3-piece set

  private val gen = LootGenerator(Random(21))

  private fun signature(name: String, iLvl: Int = 10): Item {
    val base = LootGenerator.base(name)!!
    return Item(gen.reserveId(), name, base.slot, Rarity.MAGIC, iLvl, base.implicit(iLvl), emptyList(), name)
  }

  @Test fun theLootFilterPrefersFangDirksAndShadowHoodsForTheWeasel() {
    assertEquals(listOf("Fang-Dirk", "Shadow Hood"), ClassBases.preferred(weasel).map { it.name })
    assertEquals(listOf("Sun-Scepter", "Full Visor", "Runed Circlet"), ClassBases.preferred(HeroClass.PALADIN).map { it.name })
    assertEquals(listOf("Bramble-Staff", "Runed Circlet", "Shadow Hood"), ClassBases.preferred(HeroClass.WARLOCK).map { it.name })
    val dirk = signature("Fang-Dirk")
    val hood = signature("Shadow Hood")
    val scepter = signature("Sun-Scepter")
    val highlight = LootFilter(classBases = ClassBaseMode.HIGHLIGHT)
    assertTrue(highlight.highlights(dirk, weasel))
    assertTrue(highlight.highlights(hood, weasel))
    assertFalse(highlight.highlights(scepter, weasel))
    assertFalse("the Paladin no longer stars Fang-Dirks", highlight.highlights(dirk, HeroClass.PALADIN))
    val only = LootFilter(classBases = ClassBaseMode.ONLY)
    assertTrue(only.shows(dirk, weasel))
    assertTrue(only.shows(hood, weasel))
    assertFalse("ONLY hides other weapons", only.shows(scepter, weasel))
    assertFalse(only.shows(dirk, HeroClass.PALADIN))
    // The class-base override beats a rarity floor.
    val strict = LootFilter(minRarity = com.example.froddom.domain.MinRarity.RARE, classBases = ClassBaseMode.HIGHLIGHT)
    assertTrue(strict.shows(dirk, weasel))
  }

  @Test fun nightWeaselsWhisperIsAThreePieceWeaselSet() {
    val set = ItemSet.NIGHT_WEASEL_WHISPER
    assertEquals(weasel, set.forClass)
    assertEquals(listOf(Slot.HEAD, Slot.CHEST, Slot.BOOTS), set.pieces.map { it.slot })
    assertEquals(listOf("Night-Weasel's Hood", "Night-Weasel's Jerkin", "Night-Weasel's Pawboots"), set.pieces.map { it.name })
    set.pieces.forEach { assertNotNull("${it.baseName} is a real base", LootGenerator.base(it.baseName)) }
    assertEquals(listOf(2, 3), set.bonuses.map { it.pieces })

    val pieces = set.pieces.map { gen.setItem(it, 20) }
    var h = hero(weasel, 25)
    val bare = h.stats
    h = h.copy(bag = pieces)
    pieces.take(2).forEach { h = h.equip(it)!! }
    assertEquals(2, h.equipment.piecesOf(set))
    assertEquals(set.bonuses[0].stats, ItemSet.bonus(h.equipment))
    h = h.equip(pieces[2])!!
    assertEquals(set.bonuses[0].stats + set.bonuses[1].stats, ItemSet.bonus(h.equipment))
    assertTrue(h.stats.evasionPct >= bare.evasionPct + 8)
    assertTrue(h.stats.attackSpeedPct >= bare.attackSpeedPct + 15)
    // The 2-of-3 tooltip lines light up in turn.
    assertEquals(listOf(true, false), set.tooltipLines(2).map { it.second })
  }

  @Test fun theWeaselSetDropsOnlyInTheEndgamePool() {
    assertFalse(ItemSet.NIGHT_WEASEL_WHISPER in ItemSet.droppableAt(ItemSet.ENDGAME_LEVEL - 1))
    assertTrue(ItemSet.NIGHT_WEASEL_WHISPER in ItemSet.droppableAt(ItemSet.ENDGAME_LEVEL))
    assertEquals(3, ItemSet.droppableAt(1).size)
    val early = List(600) { gen.rollSetItem(10) }.map { it.set }.toSet()
    assertFalse(ItemSet.NIGHT_WEASEL_WHISPER in early)
    val late = List(600) { gen.rollSetItem(22) }.map { it.set }.toSet()
    assertEquals(ItemSet.entries.toSet(), late)
    // Set pieces save and load like the others.
    val piece = gen.setItem(ItemSet.NIGHT_WEASEL_WHISPER.pieces[1], 18)
    val h = hero(weasel, 20).copy(bag = listOf(piece))
    assertEquals(piece, SaveCodec.decode(SaveCodec.encode(h))!!.bag.single())
  }
}
