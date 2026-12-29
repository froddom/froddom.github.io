package com.example.froddom.sim

import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.SkillSlot
import com.example.froddom.engine.AiState
import com.example.froddom.engine.Area
import com.example.froddom.engine.AstralCauseway
import com.example.froddom.engine.AurelionFight
import com.example.froddom.engine.CavePaths
import com.example.froddom.engine.CombatEngine
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hazard
import com.example.froddom.engine.HazardKind
import com.example.froddom.engine.ScrapVortex
import com.example.froddom.engine.Telegraph
import com.example.froddom.engine.Tempest
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.ApexFight
import com.example.froddom.engine.VisionGuardianFight
import com.example.froddom.engine.VoidWave
import java.util.IdentityHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.random.Random

/**
 * How well the bot plays: how long it takes to react to a telegraph, and the share of them it notices at all. Session 71: [seesBolts] at once, or only after [reaction] like all else.
 */
class PilotSkill(val reaction: Float = 0.25f, val attention: Float = 0.85f, val seesBolts: Boolean = true) {
  companion object {
    /** Session 71: `balanceSim --humanReaction`: nothing at all, bolts included, is dodged sooner than 0.35 s after it shows. */
    val HUMAN = PilotSkill(reaction = 0.35f, seesBolts = false)
  }
}

/**
 * Session 62: the balance bot's hands. Each [step] looks at what a player sees (telegraphs, ground hazards, bolts, bodies), picks a thumbstick
 * direction and presses the class's buttons: the engine does everything else, exactly as it does for a person.
 */
class BotPilot(val g: GameEngine, private val random: Random, private val skill: PilotSkill = PilotSkill()) {
  /** When each threat registers, in engine time; never, for one that is missed. */
  private val noticed = IdentityHashMap<Any, Float>()
  private val windups = HashMap<Int, Pair<Any?, Float>>()
  private var thinkAt = 0f
  private var move = Vec2.ZERO
  private var route: List<Vec2> = emptyList()
  private var routeAt = -9f
  /** The danger where the hero stands and at the best place in reach, as of the last thought. */
  private var dangerHere = 0f
  private var dangerBest = 0f

  private val caster = g.hero.heroClass.isCaster

  /** Quest V: never stray from this. */
  var anchor: (() -> Vec2)? = null

  fun forget() { noticed.clear(); windups.clear(); route = emptyList(); thinkAt = 0f }

  /** One frame of fighting [target], or of holding still beside nothing. */
  fun step(target: Enemy?, dt: Float = DT) {
    if (g.heroDead || g.helpless) {
      g.update(dt, Vec2.ZERO, false)
      return
    }
    notice()
    if (g.time >= thinkAt) {
      thinkAt = g.time + THINK
      think(target)
      press(target)
    }
    val reach = if (caster) GameEngine.BOLT_RANGE - 1f else MELEE + 0.5f
    // Session 71: nobody fights through the Astral Tempest.
    val attack = target != null && storm() == null && g.enemies.let { target.pos.dist(g.pos) < reach + target.type.radius || g.nearestEnemy(reach) != null }
    g.update(dt, move, attack)
  }

  private fun notice() {
    for (h in g.hazards) if (h !in noticed) noticed[h] = roll()
    // Session 71: the sky going dark is missed by nobody; it only takes them a moment.
    g.tempest?.let { if (it !in noticed) noticed[it] = g.time + skill.reaction }
    if (!skill.seesBolts) for (b in g.projectiles) if (!b.fromHero && b !in noticed) noticed[b] = g.time + skill.reaction
    if (noticed.size > 400) noticed.keys.retainAll(g.hazards.toSet() + g.projectiles + listOfNotNull(g.tempest))
    for (e in g.enemies) {
      if (e.state != AiState.WINDUP) { if (e.id in windups) windups.remove(e.id); continue }
      if (windups[e.id]?.first != e.pendingAttack) windups[e.id] = e.pendingAttack to roll()
    }
  }

  private fun roll(): Float = if (random.nextFloat() < skill.attention) g.time + skill.reaction else Float.MAX_VALUE

  /** The Astral Tempest, once it has been taken in. */
  private fun storm(): Tempest? = g.tempest?.takeIf { g.time >= (noticed[it] ?: Float.MAX_VALUE) }

  /** Something to keep out of: how bad it is to be at a place [0] seconds from now. */
  private fun interface Threat { fun at(p: Vec2, tau: Float): Float }

  private fun threats(): List<Threat> {
    val out = ArrayList<Threat>()
    for (e in g.enemies) {
      if (!e.alive || e.pos.dist(g.pos) > SIGHT) continue
      if (e.state == AiState.WINDUP && g.time >= (windups[e.id]?.second ?: Float.MAX_VALUE)) {
        val t = e.telegraph() ?: continue
        val left = e.windupTimer
        out += Threat { p, tau -> depth(t, p).let { if (it <= 0f) 0f else (6f + 3f * it) * (if (tau >= left - 0.12f) 1f else 0.25f) } }
      } else if (e.state == AiState.LUNGING) {
        val to = e.pos + e.lungeDir * 3f
        out += Threat { p, _ -> if (toSegment(p, e.pos, to) < e.type.radius + 0.7f) 5f else 0f }
      }
      if (caster && !e.type.ranged && e.damage > 0f && e.state != AiState.IDLE) {
        out += Threat { p, _ -> (3.2f - p.dist(e.pos)).coerceAtLeast(0f) * 0.9f }
      }
    }
    for (h in g.hazards) if (g.time >= (noticed[h] ?: Float.MAX_VALUE) && (h.sweep != null || h.pos.dist(g.pos) < h.radius + SIGHT)) hazard(h)?.let { out += it }
    for (b in g.projectiles) {
      if (b.fromHero || b.dead || b.pos.dist(g.pos) > 9f || !skill.seesBolts && g.time < (noticed[b] ?: Float.MAX_VALUE)) continue
      out += Threat { p, tau -> if (toSegment(p, b.pos + b.vel * (tau - 0.12f).coerceAtLeast(0f), b.pos + b.vel * (tau + 0.06f)) < b.radius + 0.5f) 4f else 0f }
    }
    storm()?.let { t -> out += Threat { p, _ -> (p.dist(t.dome) - Tempest.DOME_RADIUS + 0.5f).let { if (it <= 0f) 0f else 4f + 2f * it } } }
    return out
  }

  private fun hazard(h: Hazard): Threat? {
    fun blast(fuse: Float) = if (h.tick != 0f || h.age >= fuse) null else (fuse - h.age).let { left ->
      Threat { p, tau -> (h.radius + 0.55f - p.dist(h.pos)).let { if (it <= 0f) 0f else (6f + 3f * it) * (if (tau >= left - 0.12f) 1f else 0.25f) } }
    }
    return when (h.kind) {
      HazardKind.FLAME_TRAIL, HazardKind.SLAG_POOL, HazardKind.SPORE_PUFF, HazardKind.ARCANE_ORB ->
        Threat { p, _ -> (h.radius + 0.5f - p.dist(h.pos)).let { if (it <= 0f) 0f else 1.5f + it } }
      HazardKind.SEISMIC_FISSURE -> Threat { p, _ -> if (g.inFissure(h, p)) 2.5f else 0f }
      HazardKind.MOLTEN_NOVA -> blast(h.total)
      HazardKind.BONE_RING -> blast(GameEngine.RING_FUSE)
      HazardKind.JUDGMENT_CIRCLE -> blast(GameEngine.CIRCLE_FUSE)
      HazardKind.SPORE_BLOOM, HazardKind.ROCKFALL, HazardKind.VOID_PULSE, HazardKind.STARFALL, HazardKind.ASTRAL_WELL, HazardKind.VOID_BOLT, HazardKind.HEAVEN_FIST -> blast(h.fuse)
      // Session 99: the realm Guardians'.
      HazardKind.BRIAR_BURST, HazardKind.BRINE_SPOUT, HazardKind.WIND_MINE, HazardKind.SUN_PILLAR, HazardKind.RIFT_METEOR, HazardKind.CROWN_PILLAR -> blast(h.fuse)
      HazardKind.SPORE_CLOUD -> Threat { p, tau ->
        (h.radius + 0.5f - p.dist(h.pos)).let { if (it <= 0f) 0f else (2f + it) * (if (h.age + tau >= VisionGuardianFight.CLOUD_FUSE - 0.12f) 1f else 0.25f) }
      }
      HazardKind.BRASS_BEAM -> if (h.tick != 0f || h.age >= h.fuse) null else Threat { p, tau ->
        val at = h.age + tau
        if (at - 0.15f < h.fuse && VisionGuardianFight.beamStrikes(h.pos, h.angle, h.way, at - 0.15f, at + 0.2f, p, 0.6f)) 9f else 0f
      }
      // Session 103: Aetherion's beam, and his Nova where its front will be.
      HazardKind.PRISM_BEAM -> if (h.tick != 0f || h.age >= h.fuse) null else Threat { p, tau ->
        val at = h.age + tau
        if (at - 0.15f < h.fuse && ApexFight.beamStrikes(h.pos, h.angle, h.way, at - 0.15f, at + 0.2f, h.fuse, p, 0.6f)) 9f else 0f
      }
      HazardKind.ECLIPSE_RING -> if (h.tick != 0f || h.age >= h.fuse) null else Threat { p, tau ->
        val at = h.age + tau
        if (at - 0.15f < h.fuse && ApexFight.novaStrikes(p.dist(h.pos), at - 0.15f, at + 0.2f, 0.6f)) 9f else 0f
      }
      // Session 71: the Star-Lance is where it will be, not where it is.
      HazardKind.STAR_BEAM -> if (h.age >= h.fuse) null else Threat { p, tau ->
        if (h.age + tau - 0.15f < h.fuse && AurelionFight.beamStrikes(h.pos, h.angle, h.way, h.age + tau - 0.15f, h.age + tau + 0.2f, p, 0.6f)) 9f else 0f
      }
      // Session 70: a crack strikes along its length; a rift drags, so a player keeps well clear of it.
      HazardKind.VOID_FISSURE -> if (h.tick != 0f || h.age >= h.fuse) null else (h.fuse - h.age).let { left ->
        Threat { p, tau -> if (AstralCauseway.strikes(h.pos, h.angle, h.radius, p, 0.55f)) (if (tau >= left - 0.12f) 7f else 1.75f) else 0f }
      }
      HazardKind.VOID_RIFT -> if (h.tick != 0f || h.age >= h.fuse) null else (h.fuse - h.age).let { left ->
        Threat { p, tau -> (h.radius + 1.6f - p.dist(h.pos)).let { if (it <= 0f) 0f else (6f + 3f * it) * (if (tau >= left - 0.12f) 1f else 0.4f) } }
      }
      HazardKind.SCRAP_RING -> if (h.tick != 0f) null else Threat { p, tau ->
        if (ScrapVortex.sweeps(h.pos, h.angle, h.age + tau - 0.15f, h.age + tau + 0.15f, p, 0.45f)) 9f
        // Get in line with a gap before it closes in.
        else if (ScrapVortex.inGap(h.pos, h.angle, p)) 0f
        else ScrapVortex.gapCentres(h.angle).minOf { ScrapVortex.angleDiff((p - h.pos).angle, it) } * 1.2f + 0.8f
      }
      HazardKind.VOID_WAVE -> if (h.tick != 0f) null else h.sweep?.let { s ->
        Threat { p, tau ->
          val along = if (s.alongX) p.x else p.y
          val across = if (s.alongX) p.y else p.x
          val ahead = (along - VoidWave.front(s, h.age)) * (if (s.to >= s.from) 1f else -1f)
          if (VoidWave.sweeps(s, h.age + tau - 0.12f, h.age + tau + 0.12f, p, 0.45f)) 9f
          else if (ahead < -0.5f || ahead > 9f || VoidWave.inGap(s, across, 0.45f)) 0f
          else s.gaps.minOf { abs(across - it) } * 0.5f + 0.4f
        }
      }
    }
  }

  /** How far inside [t]'s shape (with the hero's body and a little room) [p] lies; 0 outside. */
  private fun depth(t: Telegraph, p: Vec2): Float = when (t) {
    is Telegraph.Circle -> t.radius + ROOM - p.dist(t.center)
    is Telegraph.Ring -> p.dist(t.center).let { d -> if (d < t.inner - ROOM || d > t.outer + ROOM) 0f else minOf(d - t.inner + ROOM, t.outer + ROOM - d) }
    is Telegraph.Rays -> t.ends.maxOf { t.width / 2f + ROOM - toSegment(p, t.from, it) } // Session 65
    is Telegraph.Line -> t.width / 2f + ROOM - toSegment(p, t.from, t.to + (t.to - t.from).normalized() * 0.6f)
    is Telegraph.Arc -> {
      val d = p.dist(t.center)
      val off = abs(CombatEngine.angleDiff((p - t.center).angle, t.facing))
      if (d > t.radius + ROOM || off > t.arc / 2f + 0.25f) 0f else minOf(t.radius + ROOM - d, (t.arc / 2f + 0.25f - off) * d.coerceAtLeast(0.5f))
    }
  }.coerceAtLeast(0f)

  private fun think(target: Enemy?) {
    val threats = threats()
    val speed = g.heroMoveSpeed()
    val goal: Vec2?
    val keep: Float
    val hold = anchor?.invoke()
    val storm = storm()
    when {
      storm != null -> { route = emptyList(); goal = storm.dome; keep = 1.2f }
      hold != null && (target == null || hold.dist(target.pos) > 6f || hold.dist(g.pos) > 5f) -> { goal = hold; keep = 1.5f }
      target == null -> { goal = null; keep = 0f }
      g.world.lineOfSight(g.pos, target.pos) -> { route = emptyList(); goal = target.pos; keep = target.type.radius + (if (caster) 5.5f else MELEE_KEEP) }
      else -> { goal = wayTo(target.pos); keep = 0f }
    }
    var best = Float.MAX_VALUE
    var bestMove = Vec2.ZERO
    for (i in -1 until DIRECTIONS) {
      val d = if (i < 0) Vec2.ZERO else Vec2.fromAngle(i * 2f * PI.toFloat() / DIRECTIONS)
      var danger = 0f
      var p = g.pos
      var last = 0f
      var at = g.pos
      for (tau in TAUS) {
        if (i >= 0) p = g.world.resolve(p + d * (speed * (tau - last)), GameEngine.HERO_RADIUS)
        last = tau
        if (tau <= 0.41f) at = p
        for (t in threats) danger += t.at(p, tau)
      }
      if (i < 0) dangerHere = danger
      var cost = danger
      if (goal != null) cost += abs(at.dist(goal) - keep).let { if (keep == 0f || it > 0.35f) it else 0f } * (if (keep == 0f) 1.5f else 0.8f)
      if (i >= 0) {
        cost += 0.05f
        if (at.dist(g.pos) < speed * 0.2f) cost += 0.6f // a wall
        if (move != Vec2.ZERO && d.x * move.x + d.y * move.y < 0f) cost += 0.1f
      }
      if (cost < best) { best = cost; bestMove = d; dangerBest = danger }
    }
    move = bestMove
  }

  private fun wayTo(to: Vec2): Vec2 {
    if (g.time - routeAt > 0.6f || route.isEmpty()) {
      routeAt = g.time
      val c = (g.pos + to) * 0.5f
      val r = maxOf(abs(g.pos.x - to.x), abs(g.pos.y - to.y)) / 2f + 10f
      route = if (r > 40f) emptyList() else CavePaths(g.world, Area(c.x - r, c.y - r, c.x + r, c.y + r), GameEngine.HERO_RADIUS).route(g.pos, to)
    }
    return route.dropWhile { it.dist(g.pos) < 0.6f }.also { route = it }.firstOrNull() ?: to
  }

  private fun ready(s: SkillSlot) = g.cooldownFraction(s) <= 0f

  private fun press(target: Enemy?) {
    val life = g.hp / g.stats.maxHp
    if (life < FLASK_AT && g.hero.flask.charges > 0) g.drinkFlask()
    // The movement skill is an escape first: untouchable, and quicker than running.
    if (ready(SkillSlot.DASH) && dangerBest > ESCAPE && dangerHere > ESCAPE && move != Vec2.ZERO) {
      g.update(0f, move, false) // face the way out
      g.useSkill(SkillSlot.DASH)
      return
    }
    if (target == null || g.inTown || storm() != null) return
    val near = target.pos.dist(g.pos) - target.type.radius
    val seen = g.world.lineOfSight(g.pos, target.pos)
    val crowd = g.enemies.count { it.alive && it.pos.dist(g.pos) < 5f }
    val big = target.type.isBoss || target.isChampion || crowd >= 3
    if (!seen) return
    when (g.hero.heroClass) {
      HeroClass.PALADIN -> {
        if (near < 6f && ready(SkillSlot.SKILL_1)) g.useSkill(SkillSlot.SKILL_1)
        if (near < 2.5f && (big || life < 0.7f) && ready(SkillSlot.SKILL_2)) g.useSkill(SkillSlot.SKILL_2)
      }
      HeroClass.WARLOCK -> {
        if (g.enemies.any { it.alive && it.pos.dist(g.pos) < 3.2f } && (life < 0.8f || crowd >= 2) && ready(SkillSlot.SKILL_2)) g.useSkill(SkillSlot.SKILL_2)
        if (near < 7.5f && ready(SkillSlot.SKILL_1)) g.useSkill(SkillSlot.SKILL_1)
      }
      HeroClass.TEDDY_GUARDIAN -> {
        if (near < 4f && (big || life < 0.7f) && ready(SkillSlot.SKILL_2)) g.useSkill(SkillSlot.SKILL_2)
        if (near < 2.2f && g.rage >= 60f && ready(SkillSlot.SKILL_1)) g.useSkill(SkillSlot.SKILL_1)
      }
      HeroClass.WEASEL_SKIRMISHER -> {
        if (near < 4f && ready(SkillSlot.SKILL_1)) g.useSkill(SkillSlot.SKILL_1)
        if (near < 2.5f && (big || life < 0.6f) && ready(SkillSlot.SKILL_2)) g.useSkill(SkillSlot.SKILL_2)
      }
    }
    // Close a gap with it when nothing is coming; a Shadow-Step build strikes harder for it.
    if (!caster && ready(SkillSlot.DASH) && near in 2.5f..5.5f && dangerHere < 1f && target.type != EnemyType.BLIGHT_GEODE) {
      g.update(0f, (target.pos - g.pos).normalized(), false)
      g.useSkill(SkillSlot.DASH)
    }
  }

  companion object {
    /** Session 63: [press] in words, first things first, for the balance report. Change them together. */
    fun rotation(c: HeroClass): List<String> {
      val dash = c.skill(SkillSlot.DASH).displayName
      return listOf("Healing Flask below 45 % life", "$dash out of any telegraph or hazard it can't walk out of in time") + when (c) {
        HeroClass.PALADIN -> listOf("Judgment Lance whenever ready within 6 tiles", "Sanctuary Ward in melee against a boss, a champion or 3+ foes, or below 70 % life", "$dash to close a gap of 2.5 to 5.5 tiles")
        HeroClass.WARLOCK -> listOf(
          "Soul Siphon when a foe is within 3.2 tiles and life is below 80 %, or 2+ foes are close (asked before the Hex, so it has first call on the mana)",
          "Bramble Hex whenever ready within 7.5 tiles",
        )
        HeroClass.TEDDY_GUARDIAN -> listOf("Stuffing Roar within 4 tiles of a boss, a champion or 3+ foes, or below 70 % life", "Fluff Cyclone in melee from 60 Rage", "$dash to close a gap of 2.5 to 5.5 tiles")
        HeroClass.WEASEL_SKIRMISHER -> listOf("Fan of Thorns whenever ready within 4 tiles", "Smoke & Cloak in melee against a boss, a champion or 3+ foes, or below 60 % life", "$dash to close a gap of 2.5 to 5.5 tiles")
      } + "${c.skill(SkillSlot.ATTACK).displayName} held down all the while"
    }

    const val DT = 1f / 30f
    private const val THINK = 0.1f
    private const val DIRECTIONS = 16
    private val TAUS = floatArrayOf(0.12f, 0.25f, 0.4f, 0.6f, 0.85f)
    private const val SIGHT = 14f
    private const val MELEE = 1.9f
    private const val MELEE_KEEP = 0.9f
    private const val ROOM = 0.6f
    private const val ESCAPE = 9f
    private const val FLASK_AT = 0.45f

    private fun toSegment(p: Vec2, a: Vec2, b: Vec2): Float {
      val d = b - a
      val l = d.x * d.x + d.y * d.y
      val t = if (l <= 0f) 0f else (((p.x - a.x) * d.x + (p.y - a.y) * d.y) / l).coerceIn(0f, 1f)
      return p.dist(a + d * t)
    }
  }
}
