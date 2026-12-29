package com.example.froddom

import com.example.froddom.domain.Act2State
import com.example.froddom.domain.Act3State
import com.example.froddom.domain.Affix
import com.example.froddom.domain.AffixType
import com.example.froddom.domain.CasterGear
import com.example.froddom.domain.ChaseUnique
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.Item
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.OrbCrafting
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.Slot
import com.example.froddom.domain.Stats
import com.example.froddom.engine.AiState
import com.example.froddom.engine.AttackKind
import com.example.froddom.engine.BossPose
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.ClockworkBelfry
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.CorvusPose
import com.example.froddom.engine.DamageTag
import com.example.froddom.engine.Deepdelve
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.KragPose
import com.example.froddom.engine.MinibossPoses
import com.example.froddom.engine.SolariusPose
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.VisionGuardianFight
import com.example.froddom.ui.CreatureArt
import com.example.froddom.ui.SpriteId
import com.example.froddom.ui.SpriteManifest
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 68: wands, staves and tomes that are a caster's best weapons, and Krag's and Belfry Master Corvus's four hand-inked poses each. */
class Session68Test {
  private val dt = 1f / 60f
  private val root: File = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "gradle.properties").exists() && File(it, "shared").isDirectory }
  private val drawables = File(root, "shared/src/commonMain/composeResources/drawable")

  // ---- 1. Caster gear ----

  private val wands = listOf("Willow Wand", "Hazel Wand", "Elderwood Wand")
  private val offHands = listOf("Toadstool Tome", "Mushroom Grimoire", "Starbound Codex")
  private val casterBases = wands + "Bramble-Staff" + offHands
  private fun base(name: String) = LootGenerator.base(name)!!
  private fun generator(seed: Int = 1) = LootGenerator(Random(seed)).also { it.ceiling = LootGenerator.SUMMIT_ITEM_LEVEL }
  private fun plain(name: String, level: Int) = base(name).let { Item(1, name, it.slot, Rarity.NORMAL, level, it.implicit(level), emptyList(), name) }

  @Test fun theCasterBasesAreTheHandHeldOnesWithSpellPower() {
    val all = LootGenerator.BASES + LootGenerator.UNIQUE_BASES + LootGenerator.WANDERER_BASES + LootGenerator.RIFT_BASES
    assertEquals((casterBases + listOf("Venom-Spire", "Sun-Lantern", "Daybreak Spire")).toSet(), all.filter { it.caster }.map { it.name }.toSet())
  }

  /** What each gave in v0.67. */
  @Test fun nothingGotWorseAndTheEarlyLevelsStayModerate() {
    val before: Map<String, (Int) -> Stats> = mapOf(
      "Willow Wand" to { Stats(flatDamage = 2 + it, castSpeedPct = 5) },
      "Hazel Wand" to { Stats(flatDamage = 3 + it, castSpeedPct = 10, spellPowerPct = 5) },
      "Elderwood Wand" to { Stats(flatDamage = 4 + it, castSpeedPct = 15, spellPowerPct = 12) },
      "Bramble-Staff" to { Stats(flatDamage = 3 + it + it / 4, spellPowerPct = 5 + it / 3, shadowDamagePct = 10 + it / 2) },
      "Toadstool Tome" to { Stats(maxMana = 10 + 3 * it) },
      "Mushroom Grimoire" to { Stats(maxMana = 15 + 4 * it, spellPowerPct = 8) },
      "Starbound Codex" to { Stats(maxMana = 20 + 5 * it, spellPowerPct = 15) },
      "Venom-Spire" to { Stats(flatDamage = 4 + it + it / 4, spellPowerPct = 14 + it / 2, castSpeedPct = 8 + it / 3) },
      "Sun-Lantern" to { Stats(maxMana = 20 + 4 * it, spellPowerPct = 6 + it / 3, magicFindPct = 4 + it / 3) },
      "Daybreak Spire" to { Stats(flatDamage = 4 + it + it / 4, spellPowerPct = 20 + it * 5 / 8, castSpeedPct = 10 + it / 3) },
      "Heartwood Maul" to { Stats(flatDamage = 10 + 2 * it) },
    )
    for ((name, old) in before) for (level in base(name).minLevel..40) {
      val now = base(name).implicit(level)
      assertEquals("$name $level: only Spell Power moved", old(level), now.copy(spellPowerPct = old(level).spellPowerPct))
      val gained = now.spellPowerPct - old(level).spellPowerPct
      assertTrue("$name $level: $gained", if (level <= 10) gained in 0..3 else gained >= 0)
    }
    for (name in casterBases) {
      val b = base(name)
      (b.minLevel until 40).forEach { assertTrue("$name $it", b.implicit(it + 1).spellPowerPct >= b.implicit(it).spellPowerPct) }
      assertTrue("$name climbs", b.implicit(40).spellPowerPct >= b.implicit(12).spellPowerPct + 12)
    }
    // A better tier is still the better base.
    for (line in listOf(wands, offHands)) for (level in listOf(12, 20, 30, 40)) line.map { base(it).implicit(level).spellPowerPct }.let { assertEquals("$level", it.sorted(), it); assertEquals(3, it.toSet().size) }
  }

  /** What a Mole of [level] deals a second with [hands], over a body of ordinary gear and passives (as the balance bot's Moles wore in v0.67). */
  private fun dps(level: Int, vararg hands: Item): Float {
    val body = Stats(flatDamage = level * 5 / 2, spellPowerPct = 60 + level * 2, castSpeedPct = level * 5 / 2, critChance = level)
    val s = hands.fold(body) { a, i -> a + i.stats }
    val random = Random(5)
    val hit = (1..4000).map { CombatEngine.heroHit(s, HeroClass.WARLOCK, HeroClass.WARLOCK.baseDamage, 1f, random, DamageTag.SHADOW).amount }.average().toFloat()
    return hit * (1f + s.castSpeedPct / 100f)
  }

  @Test fun aCastersHandsOutdoAMaul() {
    for (level in listOf(20, 24, 30, 34, 37, 40)) {
      val maul = plain("Heartwood Maul", level)
      val tome = plain("Starbound Codex", level)
      for (weapon in listOf("Elderwood Wand", "Bramble-Staff")) {
        val w = plain(weapon, level)
        val pair = dps(level, w, tome)
        assertTrue("$weapon and Codex at $level: $pair against ${dps(level, maul)}", pair > dps(level, maul) * 1.1f)
        // The maul is no two-hander, so it can be held beside a tome as well: from iLvl 24 it loses even so.
        if (level >= 24) assertTrue("$weapon at $level: ${dps(level, w)} against ${dps(level, maul)}", dps(level, w) > dps(level, maul) && pair > dps(level, maul, tome))
      }
    }
    assertTrue(dps(40, plain("Elderwood Wand", 40)) > dps(40, plain("Heartwood Maul", 40)) * 1.1f)
    // The pinnacle staff is still the best there is.
    val dawn = generator().unique(ChaseUnique.DAYBREAK_STAFF, 40)
    assertTrue(casterBases.take(4).all { dps(40, dawn) > dps(40, plain(it, 40)) * 1.3f })
  }

  /** How many of [n] Rares on [name] carry each affix. */
  private fun rates(name: String, n: Int = 3000): Map<AffixType, Float> = generator(3).let { g ->
    val seen = List(n) { g.rollAffixes(4, 30, Rarity.RARE, base(name)).also { l -> assertEquals(4, l.map { a -> a.type }.toSet().size) } }.flatten()
    AffixType.entries.associateWith { t -> seen.count { it.type == t } / n.toFloat() }
  }

  @Test fun casterBasesRollCasterAffixes() {
    val maul = rates("Heartwood Maul")
    assertEquals(0f, maul.getValue(AffixType.SPELL_POWER), 0f)
    for (t in AffixType.ROLLABLE) assertEquals("$t", 4f / 9f, maul.getValue(t), 0.05f)
    for (name in casterBases) {
      val r = rates(name)
      for (t in listOf(AffixType.SPELL_POWER, AffixType.CAST_SPEED, AffixType.CRIT_CHANCE)) assertTrue("$name $t ${r[t]}", r.getValue(t) > 0.56f)
      assertTrue("$name ${r[AffixType.ATTACK_SPEED]}", r.getValue(AffixType.ATTACK_SPEED) < 0.08f)
      assertTrue(r.filterKeys { it !in CasterGear.WEIGHTS }.values.all { it == 0f })
    }
  }

  @Test fun dropsAndOrbsDrawFromTheSamePool() {
    val g = generator(9)
    val drops = List(6000) { g.roll(30, Rarity.RARE, slot = Slot.MAIN_HAND) }.filter { it.rarity == Rarity.RARE }
    val (caster, plain) = drops.partition { base(it.baseName).caster }
    fun List<Item>.share(t: AffixType) = count { i -> i.affixes.any { it.type == t } } / size.toFloat()
    assertTrue(caster.size > 500 && caster.share(AffixType.SPELL_POWER) > 0.5f && caster.share(AffixType.CAST_SPEED) > 1.4f * plain.share(AffixType.CAST_SPEED))
    assertEquals(0f, plain.share(AffixType.SPELL_POWER), 0f)
    for ((orb, from) in listOf(CraftOrb.TRANSMUTATION to Rarity.NORMAL, CraftOrb.ALTERATION to Rarity.MAGIC, CraftOrb.REGAL to Rarity.MAGIC, CraftOrb.CHAOS to Rarity.RARE, CraftOrb.EXALT to Rarity.RARE)) {
      val old = if (from == Rarity.NORMAL) emptyList() else listOf(Affix(AffixType.MAX_HP, 20))
      fun made(name: String) = List(400) { OrbCrafting.apply(orb, plain(name, 30).copy(rarity = from, affixes = old), g) }
      assertTrue("$orb", made("Elderwood Wand").count { i -> i.affixes.any { it.type == AffixType.SPELL_POWER } } > 50)
      assertTrue("$orb", made("Heartwood Maul").none { i -> i.affixes.any { it.type == AffixType.SPELL_POWER } })
    }
    // A full item takes every type once, then there is none left.
    assertNull(g.pickAffixType(CasterGear.WEIGHTS.keys, base("Elderwood Wand")))
    val wand = caster.first { i -> i.affixes.any { it.type == AffixType.SPELL_POWER } }
    assertEquals(wand, SaveCodec.decode(SaveCodec.encode(endgameHero(40).copy(bag = listOf(wand))))!!.bag.single())
    wand.affixes.forEach { assertTrue("$it", it.value in LootGenerator.itemAffixRange(wand, it.type)) }
  }

  /** A wand's own stream leaves the rolls after it alone, and saves from before still know their wands. */
  @Test fun oldSeedsAndOldSavesHold() {
    val a = generator(5)
    val b = generator(5)
    a.rollAffixes(4, 20, Rarity.RARE, base("Elderwood Wand"))
    b.rollAffixes(4, 20, Rarity.RARE)
    assertEquals(b.nextInt(0, 1_000_000), a.nextInt(0, 1_000_000))
    val old = Item(1, "Willow Wand", Slot.MAIN_HAND, Rarity.NORMAL, 3, Stats(flatDamage = 5, castSpeedPct = 5), emptyList())
    assertEquals("Willow Wand", LootGenerator.baseOf(old)?.name)
    assertEquals("Toadstool Tome", LootGenerator.baseOf(Item(1, "Toadstool Tome", Slot.OFF_HAND, Rarity.NORMAL, 3, Stats(maxMana = 19), emptyList()))?.name)
    assertEquals("Oak Cudgel", LootGenerator.baseOf(old.copy(implicit = Stats(flatDamage = 6)))?.name)
  }

  // ---- 2. Krag's and Corvus's poses ----

  private val krag = KragPose.entries.map { SpriteId.boss(it) }
  private val corvus = CorvusPose.entries.map { SpriteId.boss(it) }

  @Test fun everyPoseIsItsOwnSlicedSprite() {
    val names = (krag + corvus).map { it.base }
    assertEquals(8, names.toSet().size)
    assertEquals("no frame is a copy", 8, names.map { File(drawables, "$it.webp").readBytes().toList() }.toSet().size)
    for (n in names) assertNotNull(n, SpriteManifest.frames[n])
    for (group in listOf(krag, corvus)) {
      val scale = group.map { it.heightTiles / SpriteManifest.frames.getValue(it.base).bodyHeight }
      for (s in scale) assertEquals("nobody changes size: $group", scale.first(), s, scale.first() * 0.01f)
    }
    val slicer = File(root, "tools/slice_sprites.py").readText()
    for (sheet in listOf("sheet_krag", "sheet_corvus")) assertTrue(sheet, File(root, "raw_sprites/$sheet.png").exists() && "\"$sheet\": (2, 2" in slicer)
    assertEquals(SpriteId.KRAG, CreatureArt.of(EnemyType.KRAG).sprite)
    assertEquals(SpriteId.CORVUS, CreatureArt.of(EnemyType.BELFRY_MASTER).sprite)
    assertEquals(setOf(EnemyType.KRAG, EnemyType.BELFRY_MASTER, EnemyType.ARCHON_SOLARIUS, EnemyType.STAR_SEER_AELIRA, EnemyType.LORD_MALAKOR, EnemyType.SOVEREIGN_AURELION) + MinibossPoses.TYPES + VisionGuardianFight.TYPES + EnemyType.AETHERION, EnemyType.entries.filter { BossPose.resting(it) != null }.toSet())
  }

  private val act2 = Act2State(descentOpen = true, introSeen = true, lantern = QuestStage.COMPLETE, ambushes = 3, galleries = QuestStage.ACTIVE, geodes = 3)

  /** [boss] alone with a hero [off] from its [home], awake at [health]. */
  private fun duel(level: Int, a2: Act2State, a3: Act3State, boss: (GameEngine) -> Enemy, home: (GameEngine) -> Vec2, off: Vec2, health: Float): GameEngine {
    val g = GameEngine(hero(level = level).copy(act2 = a2, act3 = a3), seed = 11L, championOdds = ChampionOdds.NONE, wandererChance = 0f)
    val b = boss(g)
    g.enemies.forEach { if (it !== b) { it.hp = 0f; it.state = AiState.DEAD; it.respawnTimer = Float.POSITIVE_INFINITY } }
    g.placeHero(home(g) + off)
    b.pos = home(g)
    b.state = AiState.CHASE
    b.hp = b.maxHp * health
    return g
  }

  /** Fights on for [seconds] at [health]; every pose worn, having checked the attacks' own ([wanted]), the rest pose and the renderer's cross-fade. */
  private fun watch(g: GameEngine, b: Enemy, health: Float, seconds: Int, wanted: Map<AttackKind, BossPose>, rest: BossPose): Set<BossPose> {
    val seen = mutableSetOf<BossPose>()
    var fades = 0
    repeat((seconds / dt).toInt()) {
      g.hp = g.stats.maxHp.toFloat()
      b.hp = b.maxHp * health
      g.enemies.forEach { if (it !== b && it.alive) it.stunTimer = 9f }
      g.update(dt, Vec2.ZERO, false)
      val pose = BossPose.of(b)!!
      seen += pose
      assertEquals(SpriteId.boss(pose), CreatureArt.of(b).sprite)
      assertEquals("the renderer follows", pose, b.poses.now)
      if (b.poses.blend < 1f) { fades++; assertTrue(b.poses.before != b.poses.now) }
      val kind = b.pendingAttack
      if (kind != null && (b.state == AiState.WINDUP || b.state == AiState.LUNGING)) assertEquals("$kind", wanted.getValue(kind), pose)
      else if (b.sinceAction > BossPose.HOLD) assertEquals("at rest, $health", rest, pose)
    }
    assertTrue("$fades frames of melting", fades > 10)
    return seen
  }

  @Test fun kragChangesPoseWithHisFight() {
    val wanted = mapOf(AttackKind.GEODE_SLAM to KragPose.SLAM, AttackKind.BULL_CHARGE to KragPose.CHARGE, AttackKind.BITE to KragPose.SLAM)
    fun fight(health: Float, off: Vec2, rest: KragPose) =
      duel(25, act2, Act3State(), { it.krag }, { it.world.gallery(Deepdelve.KRAG_HOME) }, off, health).let { watch(it, it.krag, health, 14, wanted, rest) }
    assertEquals(setOf(KragPose.IDLE, KragPose.SLAM), fight(1f, Vec2(2.5f, 0f), KragPose.IDLE))
    val hurt = fight(0.45f, Vec2(6f, 0f), KragPose.ENRAGED) + fight(0.45f, Vec2(2.5f, 0f), KragPose.ENRAGED)
    assertEquals(setOf(KragPose.SLAM, KragPose.CHARGE, KragPose.ENRAGED), hurt)
  }

  @Test fun corvusChangesPoseWithHisFight() {
    val wanted = mapOf(AttackKind.TALON_DASH to CorvusPose.DASH, AttackKind.BELL_CHIME to CorvusPose.TOLL, AttackKind.CHIME_ECHO to CorvusPose.TOLL)
    val done = act2.copy(galleries = QuestStage.COMPLETE, kragSlain = true, vesperaSlain = true)
    val climbed = Act3State(ascended = true, ascent = QuestStage.COMPLETE, beaconMask = 7, captainSlain = true, climbed = true, chime = QuestStage.ACTIVE)
    for ((health, rest) in listOf(1f to CorvusPose.IDLE, 0.45f to CorvusPose.SHADOW_FLOCK)) {
      val g = duel(38, done, climbed, { it.corvus }, { it.world.belfry(ClockworkBelfry.CORVUS) }, Vec2(0f, 4f), health)
      assertEquals(setOf(rest, CorvusPose.DASH, CorvusPose.TOLL), watch(g, g.corvus, health, 14, wanted, rest))
    }
  }

  @Test fun aLungeStepIsNoSlamAndAResetStandsHimDown() {
    val g = duel(25, act2, Act3State(), { it.krag }, { it.world.gallery(Deepdelve.KRAG_HOME) }, Vec2(6f, 0f), 1f)
    val k = g.krag
    k.lastAttack = AttackKind.GEODE_SLAM
    k.sinceAction = 0f
    assertEquals(KragPose.SLAM, KragPose.of(k))
    k.stepped = true
    assertEquals(KragPose.IDLE, KragPose.of(k))
    k.poses.step(KragPose.SLAM, dt)
    k.reset()
    assertEquals(KragPose.IDLE to KragPose.IDLE, k.poses.before to k.poses.now)
    assertEquals(SolariusPose.IDLE, g.solarius.poses.now)
    assertEquals(CorvusPose.IDLE, g.corvus.poses.now)
  }

  // ---- 3. The rule ----

  @Test fun noBossIsExcusedFromTheArtRuleAnyMore() {
    val rules = File(root, "DESIGN_STANDARDS.md").readText()
    assertTrue("multiple dedicated sprite poses" in rules)
    assertFalse("fall short" in rules)
    assertFalse("sprite, tinted" in File(root, "CLAUDE.md").readText())
  }
}
