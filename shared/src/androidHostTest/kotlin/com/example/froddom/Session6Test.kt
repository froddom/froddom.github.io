package com.example.froddom

import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SaveSlots
import com.example.froddom.domain.Skill
import com.example.froddom.domain.SkillSlot
import com.example.froddom.domain.Waystone
import com.example.froddom.engine.AiState
import com.example.froddom.engine.AttackKind
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.Champions
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.HazardKind
import com.example.froddom.engine.Hit
import com.example.froddom.engine.Interaction
import com.example.froddom.engine.Lair
import com.example.froddom.engine.MonsterMod
import com.example.froddom.engine.MonsterRank
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.ProjectileKind
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 6: class differentiation, solid bodies, fair leashing, respawns, dual lair portals, rarity and mana. */
class Session6Test {

  private fun GameEngine.firstOf(type: EnemyType, skip: Int = 0) = enemies.filter { it.type == type }[skip]

  /** Puts [e] at [at], stunned (it neither moves nor attacks) and at full health. */
  private fun place(e: Enemy, at: Vec2) {
    e.pos = at
    e.stunTimer = 99f
  }

  // =====================================================================================
  // 1. Dual Boss-Lair portals
  // =====================================================================================

  @Test fun everyLairHasAReturnPointOutsideItsPortalAndATownPortalSpotInItsArena() {
    val w = World()
    for (l in Lair.entries) {
      val layout = w.lair(l)
      assertEquals("${l.name} returns to its parent region", l.bossType.zone, w.zoneAt(layout.returnPoint))
      assertFalse(w.isSolidAt(layout.returnPoint))
      assertTrue("${l.name} return point is walkable", w.resolve(layout.returnPoint, GameEngine.HERO_RADIUS).dist(layout.returnPoint) < 0.3f)
      val portal = w.lairPortal(l)
      assertTrue("just outside the lair's portal", layout.returnPoint.dist(portal) in GameEngine.TALK_RADIUS..4f)
      assertTrue(layout.inArena(layout.townPortal))
      assertFalse(w.isSolidAt(layout.townPortal))
      assertEquals(l.zone, w.zoneAt(layout.townPortal))
    }
  }

  private fun slayGrimfang(): GameEngine {
    val g = plainEngine(hero(level = 6))
    g.acceptQuest()
    assertTrue(g.enterLair(Lair.ROOT_DEN))
    g.park(except = setOf(g.boss.id))
    g.boss.stunTimer = 999f
    val layout = g.world.lair(Lair.ROOT_DEN)
    g.walk(layout.bossHome + Vec2(-5f, 0f))
    assertTrue(g.world.isSealed(Lair.ROOT_DEN))
    assertFalse("no Town Portal while the boss lives", g.world.npcs.any { it.kind == NpcKind.TOWN_PORTAL })
    g.damageEnemy(g.boss, Hit(1e6f, false), lifeOnHit = false)
    g.idle(1)
    return g
  }

  @Test fun slayingTheBossOpensAGoldenTownPortalHome() {
    val g = slayGrimfang()
    val layout = g.world.lair(Lair.ROOT_DEN)
    assertFalse("the seal crumbles", g.world.isSealed(Lair.ROOT_DEN))
    assertTrue(g.world.townPortalOpen(Lair.ROOT_DEN))
    val tp = g.world.npcs.single { it.kind == NpcKind.TOWN_PORTAL }
    // Session 16: it opens beside where he fell, clear of his loot (no longer at the fixed layout spot).
    assertEquals(g.world.townPortalPos(Lair.ROOT_DEN), tp.pos)
    assertTrue(layout.inArena(tp.pos))
    assertEquals(Lair.ROOT_DEN, tp.lair)
    g.drops.clear()
    g.walk(tp.pos + Vec2(0f, 1.2f))
    val near = g.interaction()
    assertTrue(near is Interaction.WithNpc && near.npc.kind == NpcKind.TOWN_PORTAL)
    g.interact()
    assertEquals(Zone.OAKHAVEN_WATCH, g.zone)
    assertTrue("beside the way back (Session 30)", g.pos.dist(g.world.returnPortalArrival) < 0.6f)
    assertFalse("the boss stays dead behind you", g.boss.alive)
  }

  @Test fun orStepBackOutThroughTheEntryReturnPortalIntoTheZone() {
    val g = slayGrimfang()
    val layout = g.world.lair(Lair.ROOT_DEN)
    // The way back through the corridor is open again, and the Return Portal glows.
    g.walk(layout.exit + Vec2(1f, 0f))
    assertTrue("walked back past the gate", g.pos.dist(layout.exit + Vec2(1f, 0f)) < 0.3f)
    g.interact()
    assertEquals(Zone.BRIAR_HOLLOW, g.zone)
    assertTrue("just outside the Root-Den portal", g.pos.dist(layout.returnPoint) < 0.6f)
    // The Town Portal waits in the arena until the boss is back; a campfire rest revives him and closes it.
    assertTrue(g.world.townPortalOpen(Lair.ROOT_DEN))
    g.rest()
    assertFalse(g.world.townPortalOpen(Lair.ROOT_DEN))
    assertTrue(g.world.npcs.none { it.kind == NpcKind.TOWN_PORTAL })
  }

  @Test fun theReturnPortalIsDarkWhileTheArenaIsSealedAndTheTownPortalClosesWhenTheBossRespawns() {
    val g = plainEngine(hero(level = 6))
    g.acceptQuest()
    assertTrue(g.enterLair(Lair.ROOT_DEN))
    g.park(except = setOf(g.boss.id))
    g.boss.stunTimer = 999f
    g.walk(g.world.lair(Lair.ROOT_DEN).exit + Vec2(1f, 0f))
    g.world.setSealed(Lair.ROOT_DEN, true)
    assertFalse("dark while sealed", g.leaveLair(Lair.ROOT_DEN))
    assertEquals(Zone.ROOT_DEN, g.zone)
    g.world.setSealed(Lair.ROOT_DEN, false)
    assertFalse("no Town Portal to take before victory", g.takeTownPortal(Lair.ROOT_DEN))

    val won = slayGrimfang()
    won.walk(won.world.townPortalPos(Lair.ROOT_DEN) + Vec2(0f, 1.2f))
    assertTrue(won.takeTownPortal(Lair.ROOT_DEN))
    won.boss.respawnTimer = 0.01f
    won.idle(2)
    // Session 9: a region's respawn clock is frozen while the hero is in town.
    assertFalse("Grimfang stays slain during a town trip", won.boss.alive)
    assertTrue(won.world.townPortalOpen(Lair.ROOT_DEN))
    won.park()
    won.walk(Vec2(26f, 20f))
    won.idle(2)
    assertTrue("Grimfang is back once the hero is in Briar Hollow again", won.boss.alive)
    assertFalse(won.world.townPortalOpen(Lair.ROOT_DEN))
  }

  // =====================================================================================
  // 2. Teddy Bear Guardian: Stuffing Rage, Rage-powered Cyclone, Stuffing Roar
  // =====================================================================================

  @Test fun theBearHasRageInsteadOfMana() {
    val cls = HeroClass.TEDDY_GUARDIAN
    assertTrue(cls.usesRage)
    assertEquals(0, cls.baseStats.maxMana)
    assertEquals(0, cls.manaPerLevel)
    assertEquals(listOf(Skill.HEAVY_PAW_SMASH, Skill.FLUFF_CYCLONE, Skill.STUFFING_ROAR, Skill.BELLY_FLOP_LEAP), cls.skills)
    assertTrue(cls.skills.all { it.manaCost == 0 })
    assertEquals(30, Skill.FLUFF_CYCLONE.rageCost)
    assertFalse(HeroClass.PALADIN.usesRage || HeroClass.WARLOCK.usesRage)
    val g = plainEngine(hero(HeroClass.TEDDY_GUARDIAN, 5))
    assertEquals("0 out of combat", 0f, g.rage, 0f)
    // In town Rage is always 0.
    g.hurtHero(10f, null)
    g.idle(1)
    assertEquals(0f, g.rage, 0f)
    // The other heroes never build Rage.
    val pal = plainEngine(hero())
    pal.toTheHollow()
    pal.hurtHero(30f, null)
    assertEquals(0f, pal.rage, 0f)
  }

  @Test fun pawSmashCleavesAndTakingHitsBuildRageWhichDrainsOutOfCombat() {
    val g = plainEngine(hero(HeroClass.TEDDY_GUARDIAN, 5))
    val spot = g.toTheHollow()
    // Four rats in front: only three count toward Rage.
    val rats = g.enemies.filter { it.type == EnemyType.BRIAR_RAT }.take(4)
    listOf(Vec2(1.2f, 0f), Vec2(1.1f, 0.35f), Vec2(1.1f, -0.35f), Vec2(1.6f, 0.1f)).forEachIndexed { i, o -> place(rats[i], spot + o) }
    assertTrue(g.useSkill(SkillSlot.ATTACK))
    assertTrue("all four struck", rats.all { it.hp < it.maxHp })
    assertEquals("Session 7: 3 counted foes give 8 + 5 + 5", GameEngine.smashRage(4), g.rage, 0.01f)
    // Being struck builds more: a flat amount plus a share of the hit's size.
    val before = g.rage
    g.hurtHero(40f, null)
    val gained = g.rage - before
    assertEquals(GameEngine.RAGE_ON_HURT + GameEngine.RAGE_HURT_SCALE * 40f / g.stats.maxHp, gained, 0.05f)
    // Out of combat it holds for RAGE_IDLE_DELAY, then drains to 0.
    g.park()
    g.idle(((GameEngine.RAGE_IDLE_DELAY - 0.5f) * 60).toInt())
    assertEquals(before + gained, g.rage, 0.01f)
    g.idle(6 * 60)
    assertEquals(0f, g.rage, 0f)
  }

  @Test fun fluffCycloneSpendsAllRageAndHitsHarderTheMoreItSpent() {
    val g = plainEngine(hero(HeroClass.TEDDY_GUARDIAN, 5))
    val spot = g.toTheHollow()
    val boars = g.enemies.filter { it.type == EnemyType.BRIAR_BOAR }.take(3)
    repeat(6) { // Session 7 pacing: 18 Rage per 3-foe swing, so a full bar takes 6 swings (was 5)
      boars.forEachIndexed { i, b -> place(b, spot + Vec2(1.3f, (i - 1) * 0.7f)); b.hp = b.maxHp }
      g.useSkill(SkillSlot.ATTACK)
      g.idle(45)
    }
    assertEquals("Rage caps at 100", HeroClass.MAX_RAGE.toFloat(), g.rage, 0.01f)
    assertTrue("full-Rage Cyclone", g.useSkill(SkillSlot.SKILL_1))
    assertEquals(0f, g.rage, 0f)
    assertEquals(GameEngine.CYCLONE_BASE + GameEngine.CYCLONE_RAGE_BONUS, g.cyclonePower, 0.001f)
    assertTrue("a full-Rage spin out-hits the old ×0.6 pulse by over 2.5×", g.cyclonePower > 0.6f * 2.5f)

    val low = plainEngine(hero(HeroClass.TEDDY_GUARDIAN, 5))
    low.toTheHollow()
    low.hurtHero(60f, null)
    low.hurtHero(60f, null)
    val spent = low.rage
    assertTrue("two hits ≈ 38 Rage: $spent", spent in 30f..40f)
    assertTrue("low-Rage Cyclone", low.useSkill(SkillSlot.SKILL_1))
    assertEquals(GameEngine.CYCLONE_BASE + GameEngine.CYCLONE_RAGE_BONUS * spent / 100f, low.cyclonePower, 0.001f)
    assertTrue(low.cyclonePower < g.cyclonePower)
  }

  @Test fun stuffingRoarPullsFoesInShieldsTheBearAndTurnsOnThorns() {
    val g = plainEngine(hero(HeroClass.TEDDY_GUARDIAN, 5))
    val spot = g.toTheHollow()
    val rats = g.enemies.filter { it.type == EnemyType.BRIAR_RAT }.take(4)
    val offsets = listOf(Vec2(4f, 0f), Vec2(-3.5f, 1f), Vec2(0f, -4.2f), Vec2(8f, 0f))
    offsets.forEachIndexed { i, o -> place(rats[i], spot + o); rats[i].stunTimer = 0f; rats[i].state = AiState.IDLE }
    assertTrue(g.useSkill(SkillSlot.SKILL_2))
    for (r in rats.take(3)) {
      assertTrue("pulled up against the bear: ${r.pos.dist(g.pos)}", r.pos.dist(g.pos) < r.type.radius + GameEngine.HERO_RADIUS + 0.4f)
      assertTrue("staggered", r.stunTimer > 0f)
      assertEquals(AiState.CHASE, r.state)
    }
    assertEquals("out of reach stays put", spot + offsets[3], rats[3].pos)
    assertEquals(g.stats.maxHp * GameEngine.ROAR_SHIELD, g.shield, 0.01f)
    assertEquals(GameEngine.ROAR_DURATION, g.thornsTimer, 0.001f)
    assertEquals(GameEngine.ROAR_RAGE + GameEngine.ROAR_RAGE_PER_FOE * 3, g.rage, 0.01f)
    // Thorns: the attacker takes 75% of its raw hit back; the Patchwork shield eats the blow.
    val hp = g.hp
    g.hurtHero(20f, rats[0])
    assertEquals(rats[0].maxHp - 20f * GameEngine.THORNS_REFLECT, rats[0].hp, 0.01f)
    assertEquals("the shield took it", hp, g.hp, 0.001f)
  }

  // =====================================================================================
  // 3. Ginger Cat Paladin: 3-hit Sunbeam Slash combo, Judgment Lance, Sanctuary Ward
  // =====================================================================================

  @Test fun sunbeamSlashIsAFastThreeHitComboWhoseThirdStrikeFiresAPiercingCrescent() {
    assertTrue("faster than the old 0.55 s Cleave", Skill.SUNBEAM_SLASH.cooldown < 0.55f)
    val g = plainEngine(hero())
    val spot = g.toTheHollow()
    val (a, b, c) = g.enemies.filter { it.type == EnemyType.BRIAR_BOAR }.take(3)
    place(a, spot + Vec2(1.3f, 0f)); place(b, spot + Vec2(4f, 0f)); place(c, spot + Vec2(6f, 0f))
    assertEquals(0, g.comboStep)
    assertTrue(g.useSkill(SkillSlot.ATTACK))
    assertEquals(1, g.comboStep)
    g.idle(30)
    assertTrue(g.useSkill(SkillSlot.ATTACK))
    assertEquals(2, g.comboStep)
    assertTrue("no wave on strikes 1 and 2", g.projectiles.isEmpty())
    assertEquals("the far boars are out of slash reach", b.maxHp, b.hp, 0f)
    g.idle(30)
    assertTrue(g.useSkill(SkillSlot.ATTACK))
    assertEquals("the combo loops", 0, g.comboStep)
    assertEquals(ProjectileKind.CRESCENT, g.projectiles.single().kind)
    g.idle(60)
    assertTrue("the crescent pierced the first far boar", b.hp < b.maxHp)
    assertTrue("and the one behind it", c.hp < c.maxHp)
  }

  @Test fun theSlashComboStartsOverAfterAPause() {
    val g = plainEngine(hero())
    val spot = g.toTheHollow()
    place(g.firstOf(EnemyType.BRIAR_BOAR), spot + Vec2(1.3f, 0f))
    g.useSkill(SkillSlot.ATTACK)
    g.idle(30)
    g.useSkill(SkillSlot.ATTACK)
    assertEquals(2, g.comboStep)
    g.idle(((GameEngine.COMBO_WINDOW + 0.3f) * 60).toInt())
    g.useSkill(SkillSlot.ATTACK)
    assertEquals("restarted at strike 1, so this was strike 1", 1, g.comboStep)
    assertTrue(g.projectiles.isEmpty())
  }

  @Test fun judgmentLanceIsAPiercingDirectionalBeam() {
    val g = plainEngine(hero())
    val spot = g.toTheHollow()
    val boars = g.enemies.filter { it.type == EnemyType.BRIAR_BOAR }.take(4)
    place(boars[0], spot + Vec2(3f, 0f))
    place(boars[1], spot + Vec2(7f, 0.3f))
    place(boars[2], spot + Vec2(-3f, 2.2f)) // off the line (and behind)
    place(boars[3], spot + Vec2(GameEngine.LANCE_LENGTH + 1.5f, 0f)) // past the beam's end
    val mana = g.mana
    assertTrue(g.useSkill(SkillSlot.SKILL_1))
    assertEquals(mana - Skill.JUDGMENT_LANCE.manaCost, g.mana, 0.01f)
    assertTrue(boars[0].hp < boars[0].maxHp)
    assertTrue("pierces through to the second", boars[1].hp < boars[1].maxHp)
    assertEquals(boars[2].maxHp, boars[2].hp, 0f)
    assertEquals(boars[3].maxHp, boars[3].hp, 0f)
    // In the crypts the beam stops at the first wall.
    val crypt = plainEngine(veteranHero())
    val from = crypt.world.cryptArrival
    assertTrue(crypt.lanceEnd(from, Vec2(-1f, 0f)).dist(from) < GameEngine.LANCE_LENGTH - 2f)
  }

  @Test fun sanctuaryWardPulsesHolyDamageAndHealsTheCatStandingInIt() {
    val g = plainEngine(hero(level = 5))
    val spot = g.toTheHollow()
    val boar = g.firstOf(EnemyType.BRIAR_BOAR)
    place(boar, spot + Vec2(2f, 0f))
    g.hurtHero(60f, null)
    val wounded = g.hp
    assertTrue(g.useSkill(SkillSlot.SKILL_2))
    assertEquals(1, g.wards.size)
    g.idle(60)
    assertTrue("pulsed holy damage", boar.hp < boar.maxHp)
    assertTrue("healed inside: ${g.hp} vs $wounded", g.hp >= wounded + g.stats.maxHp * GameEngine.WARD_HEAL * 2 - 0.5f)
    g.idle((GameEngine.WARD_DURATION * 60).toInt())
    assertTrue("the ward fades", g.wards.isEmpty())
  }

  // =====================================================================================
  // 4. Solid monster collision
  // =====================================================================================

  @Test fun walkingIntoACreatureStopsTheHeroInsteadOfShovingIt() {
    val g = plainEngine(hero())
    val spot = g.toTheHollow()
    val boar = g.firstOf(EnemyType.BRIAR_BOAR)
    val at = spot + Vec2(2f, 0f)
    place(boar, at)
    val body = boar.type.radius + GameEngine.HERO_RADIUS
    var closest = Float.MAX_VALUE
    repeat(90) {
      g.update(1 / 60f, Vec2(1f, 0f), false)
      closest = minOf(closest, g.pos.dist(boar.pos))
    }
    assertEquals("the boar was not pushed", at, boar.pos)
    assertTrue("the hero never walked into its body: $closest", closest >= body - 0.01f)
    // Head-on, the hero is stopped dead at its body.
    g.walk(spot)
    val dead = spot + Vec2(1.5f, 0f)
    boar.pos = dead
    val y = g.pos.y
    boar.pos = Vec2(dead.x, y)
    repeat(60) { g.update(1 / 60f, Vec2(1f, 0f), false) }
    assertEquals(Vec2(dead.x, y), boar.pos)
    assertEquals(dead.x - body, g.pos.x, 0.02f)
  }

  @Test fun aRingOfCreaturesCornersTheHeroUntilADashBreaksOut() {
    val g = plainEngine(hero())
    val spot = g.toTheHollow()
    val boars = g.enemies.filter { it.type == EnemyType.BRIAR_BOAR }.take(4)
    val ring = listOf(Vec2(1.1f, 0f), Vec2(-1.1f, 0f), Vec2(0f, 1.1f), Vec2(0f, -1.1f))
    ring.forEachIndexed { i, o -> place(boars[i], spot + o) }
    for (dir in listOf(Vec2(1f, 0f), Vec2(-1f, 0f), Vec2(0f, 1f), Vec2(0f, -1f), Vec2(0.7f, 0.7f), Vec2(-0.7f, 0.7f), Vec2(0.7f, -0.7f), Vec2(-0.7f, -0.7f))) {
      repeat(60) { g.update(1 / 60f, dir, false) }
      assertTrue("cornered (walking $dir): ${g.pos.dist(spot)}", g.pos.dist(spot) < 0.6f)
    }
    // Face east (pressing into the east boar) and Paw-Step Dash straight through the pack.
    g.update(1 / 60f, Vec2(1f, 0f), false)
    assertTrue(g.useSkill(SkillSlot.DASH))
    g.idle(30)
    assertTrue("dashed out past the ring: ${g.pos}", g.pos.x > spot.x + 2.5f)
  }

  // =====================================================================================
  // 5. Fair leashing
  // =====================================================================================

  @Test fun theLeashIsFortyPercentLongerAndAChasingCreatureStillHoldsAt15Tiles() {
    assertEquals(13f * 1.4f, GameEngine.LEASH_RADIUS, 0.001f)
    assertEquals(11f * 1.4f, GameEngine.BOSS_LEASH_RADIUS, 0.001f)
    val g = plainEngine(hero())
    val spot = g.toTheHollow()
    val rat = g.firstOf(EnemyType.BRIAR_RAT)
    rat.pos = spot + Vec2(3f, 0f)
    rat.home = rat.pos + Vec2(15f, 0f)
    rat.state = AiState.CHASE
    rat.stunTimer = 0f
    g.update(1 / 60f, Vec2.ZERO, false)
    assertEquals("13 tiles used to be the limit", AiState.CHASE, rat.state)
    rat.home = rat.pos + Vec2(19f, 0f)
    g.update(1 / 60f, Vec2.ZERO, false)
    assertEquals(AiState.RETURN, rat.state)
  }

  @Test fun leashedCreaturesTakeDamageAndOnlyRegenerateSlowlyAfterADelay() {
    val g = plainEngine(hero(level = 4)) // on level (no gap scaling); idles in Oakhaven, so nothing re-aggroes
    val boar = g.firstOf(EnemyType.BRIAR_BOAR)
    boar.pos = boar.home + Vec2(12f, 0f)
    boar.hp = boar.maxHp * 0.5f
    boar.state = AiState.RETURN
    boar.calmTimer = 0f
    // No leash invulnerability: hits land in full.
    g.damageEnemy(boar, Hit(10f, false), lifeOnHit = false)
    val hp = boar.hp
    assertEquals(boar.maxHp * 0.5f - 10f, hp, 0.01f)
    boar.state = AiState.RETURN
    g.idle(((GameEngine.LEASH_REGEN_DELAY - 0.3f) * 60).toInt())
    assertEquals("no regen during the first 2.5 s", hp, boar.hp, 0.01f)
    g.idle(90)
    val gained = boar.hp - hp
    // ~1.3 s of regen at 8% Max HP a second: nowhere near the old 40%/s full heal.
    assertTrue("slow regen: $gained", gained > boar.maxHp * 0.08f * 1.0f && gained < boar.maxHp * 0.08f * 1.6f)
    assertTrue(boar.hp < boar.maxHp)
  }

  // =====================================================================================
  // 6. Slower respawns
  // =====================================================================================

  @Test fun clearedCreaturesStayDeadForMinutes() {
    val g = plainEngine(hero())
    val rats = g.enemies.filter { it.type == EnemyType.BRIAR_RAT }.take(6)
    rats.take(3).forEach { g.damageEnemy(it, Hit(1e6f, false), lifeOnHit = false) }
    rats.drop(3).forEach { it.promote(MonsterRank.MAGIC, listOf(MonsterMod.EXTRA_FAST)); g.damageEnemy(it, Hit(1e6f, false), lifeOnHit = false) }
    // Session 10: auto-respawn is off, so neither normal creatures nor champions ever time back in.
    assertFalse(GameEngine.AUTO_RESPAWN)
    for (r in rats) assertEquals(Float.POSITIVE_INFINITY, r.respawnTimer, 0f)
    assertTrue(GameEngine.ENEMY_RESPAWN_MIN >= 90f && GameEngine.CHAMPION_RESPAWN_MIN >= 180f)
    g.idle(85 * 60)
    assertTrue("still cleared after 85 s", rats.none { it.alive })
  }

  // =====================================================================================
  // 7. Lethal floors, unchanged bosses
  // =====================================================================================

  @Test fun floorExplosionsAndHazardsHitTwiceAsHard() {
    assertEquals(4f, Champions.NOVA_DAMAGE, 0f) // was 2× the champion's damage
    assertEquals(1.2f, Champions.TRAIL_DAMAGE, 0f) // was 0.6
    assertEquals(1.2f, Champions.ORB_DAMAGE, 0f) // was 0.6
    assertEquals(72f, GameEngine.SLAG_DAMAGE, 0f) // was 36
    val g = plainEngine(hero())
    val spot = g.toTheHollow()
    val rat = g.firstOf(EnemyType.BRIAR_RAT)
    rat.promote(MonsterRank.RARE, listOf(MonsterMod.MOLTEN, MonsterMod.ARCANE), "Snotwhisker the Molten")
    rat.pos = spot + Vec2(4f, 0f)
    rat.stunTimer = 0f
    rat.state = AiState.CHASE
    rat.orbTimer = 0f
    g.idle(1)
    val trail = g.hazards.first { it.kind == HazardKind.FLAME_TRAIL }
    assertEquals(rat.damage * 1.2f, trail.damage, 0.01f)
    val orb = g.hazards.first { it.kind == HazardKind.ARCANE_ORB }
    assertEquals(rat.damage * 1.2f, orb.damage, 0.01f)
    g.damageEnemy(rat, Hit(1e6f, false), lifeOnHit = false)
    val nova = g.hazards.single { it.kind == HazardKind.MOLTEN_NOVA }
    assertEquals(rat.damage * 4f, nova.damage, 0.01f)
  }

  @Test fun bossesBarelyChange() {
    // Session 6 base HP; Session 8's level scaling (×1.6 from Lv 6) multiplies it into maxHp.
    assertEquals(5880, EnemyType.FOREMAN_IRONWHISKER.baseHp) // 5600 × 1.05
    assertEquals(9975, EnemyType.INQUISITOR_VANE.baseHp) // 9500 × 1.05
    assertEquals(700, EnemyType.GRIMFANG.baseHp)
    assertEquals(3600, EnemyType.ABBOT_HOLLOWBONE.baseHp)
    // The telegraphed rings keep their Session 5 shares.
    assertEquals(0.70f, CombatEngine.bossSlamShare(AttackKind.BLIGHT_SLAM)!!, 0f)
    assertEquals(0.80f, CombatEngine.bossSlamShare(AttackKind.JUDGEMENT)!!, 0f)
  }

  // =====================================================================================
  // 8. Rarer champions, Relics and Sets
  // =====================================================================================

  @Test fun championsAreGenuinelyRare() {
    assertEquals(0.07f, ChampionOdds.DEFAULT.magicPack, 0f)
    assertEquals(0.025f, ChampionOdds.DEFAULT.rare, 0f)
    // 4000 lone creatures, each its own spawn group.
    val es = List(4000) { Enemy(it, EnemyType.BRIAR_RAT, Vec2(it * 10f, 0f)) }
    Champions.roll(es, ChampionOdds.DEFAULT, Random(66))
    val magic = es.count { it.rank == MonsterRank.MAGIC } / 4000f
    val rare = es.count { it.rank == MonsterRank.RARE } / 4000f
    assertTrue("magic packs ~7%: $magic", magic in 0.055f..0.085f)
    assertTrue("named rares ~2.5%: $rare", rare in 0.017f..0.033f)
    assertTrue(Champions.ELITE_RARE_CHANCE <= 0.25f)
  }

  @Test fun relicsAndSetsDropFarLessOften() {
    val gen = LootGenerator(Random(5))
    val n = 200_000
    val plain = List(n) { gen.rollRarity() }
    val relic = plain.count { it == Rarity.RELIC } / n.toFloat()
    assertTrue("~0.15% Relic (Session 38; was 0.6%, and 2% before that): $relic", relic in 0.001f..0.002f)
    val rare = plain.count { it == Rarity.RARE } / n.toFloat()
    assertTrue("Rares about as common as before: $rare", rare in 0.10f..0.13f)
    assertTrue(plain.none { it == Rarity.SET })
    // A boss's +20 magic find used to make 22% of its drops Relics; now under 1%.
    val boss = List(n) { gen.rollRarity(magicFind = 20) }.count { it == Rarity.RELIC } / n.toFloat()
    assertTrue("boss Relic odds: $boss", boss < 0.003f)
    assertEquals(9, LootGenerator.relicWeight(20))
    // Set pieces: every source cut by ~60%.
    assertTrue(GameEngine.SET_CHANCE <= 0.003f)
    assertTrue(GameEngine.MAGIC_SET_CHANCE <= 0.012f)
    assertTrue(GameEngine.RARE_SET_CHANCE <= 0.04f)
    assertTrue(GameEngine.BOSS_SET_CHANCE <= 0.08f)
  }

  // =====================================================================================
  // 9. Six save slots
  // =====================================================================================

  @Test fun sixIndependentSlotsKeepTheFirstThreeKeys() {
    assertEquals(6, SaveSlots.COUNT)
    assertEquals(listOf("hero_slot_1", "hero_slot_2", "hero_slot_3", "hero_slot_4", "hero_slot_5", "hero_slot_6"), List(6) { SaveSlots.slotKey(it) })
    assertTrue(runCatching { SaveSlots.slotKey(6) }.isFailure)
    // An existing three-slot store reads back untouched, with three new empty slots.
    val heroes = List(3) { hero(HeroClass.entries[it], level = it + 2).copy(gold = 100 * it) }
    val oldStore = heroes.mapIndexed { i, h -> "hero_slot_${i + 1}" to SaveCodec.encode(h) }.toMap() + (SaveSlots.MIGRATED_KEY to "1")
    val slots = SaveSlots.slots(oldStore)
    assertEquals(heroes, slots.take(3))
    assertEquals(listOf(null, null, null), slots.drop(3))
    assertTrue(SaveSlots.migrationEdits(oldStore).isEmpty())
    // Slots 4–6 are independent of the first three.
    val sixth = hero(HeroClass.WARLOCK, 9).copy(gold = 777)
    val newStore = oldStore + ("hero_slot_6" to SaveCodec.encode(sixth))
    assertEquals(heroes, SaveSlots.slots(newStore).take(3))
    assertNull(SaveSlots.slots(newStore)[4])
    assertEquals(sixth, SaveSlots.slots(newStore)[5])
    // A legacy save lands in the first empty slot, even if that is slot 6.
    val five = (0 until 5).associate { SaveSlots.slotKey(it) to SaveCodec.encode(hero()) }
    val legacy = SaveCodec.encode(hero(HeroClass.TEDDY_GUARDIAN, 4))
    assertEquals(legacy, SaveSlots.migrationEdits(five + (SaveSlots.LEGACY_SAVE_KEY to legacy))["hero_slot_6"])
  }

  // =====================================================================================
  // 10. Tighter Warlock mana
  // =====================================================================================

  @Test fun theWarlocksManaWellIsShallowerAndRefillsSlower() {
    val w = HeroClass.WARLOCK
    assertEquals(78, w.baseStats.maxMana) // was 120 (−35%)
    assertEquals(7, w.manaPerLevel) // was 10
    assertEquals(0.6f, w.manaRegenMultiplier, 0f) // −40%
    assertEquals(22, Skill.BRAMBLE_HEX.manaCost) // was 18
    assertEquals(36, Skill.SOUL_SIPHON.manaCost) // was 30
    val g = plainEngine(hero(HeroClass.WARLOCK))
    val oldRegen = 2.5f + 120 * 0.02f
    assertEquals(0.6f * (GameEngine.MANA_REGEN_FLAT + 78 * GameEngine.MANA_REGEN_PCT), g.manaRegenPerSecond(), 0.001f)
    assertTrue("regen is about half what it was: ${g.manaRegenPerSecond()} vs $oldRegen", g.manaRegenPerSecond() < oldRegen * 0.55f)
    // Max Mana matters twice: a deeper well also refills faster (Deep Well: +25 Max Mana).
    val plain2 = plainEngine(hero(HeroClass.WARLOCK, 2))
    val deep = plainEngine(hero(HeroClass.WARLOCK, 2).allocate("h1")!!)
    assertTrue(deep.stats.maxMana > plain2.stats.maxMana)
    assertTrue(deep.manaRegenPerSecond() > plain2.manaRegenPerSecond())
    // The old kit (120 mana, 4.9/s regen, 18-cost Hex) could Hex on every cooldown forever; now it runs dry.
    g.toTheHollow()
    var casts = 0
    repeat(6) {
      if (g.useSkill(SkillSlot.SKILL_1)) casts++
      g.idle((Skill.BRAMBLE_HEX.cooldown * 60).toInt() + 1)
    }
    assertTrue("runs dry within six cooldowns: $casts", casts in 3..5)
  }
}
