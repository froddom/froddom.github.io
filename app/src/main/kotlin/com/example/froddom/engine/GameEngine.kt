package com.example.froddom.engine

import com.example.froddom.domain.AbbeyQuestState
import com.example.froddom.domain.Blacksmith
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.Flask
import com.example.froddom.domain.ForgeAction
import com.example.froddom.domain.ForgeResult
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.Keystone
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.OrbCrafting
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.QuestState
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RegionQuest
import com.example.froddom.domain.SharedStash
import com.example.froddom.domain.Skill
import com.example.froddom.domain.SkillSlot
import com.example.froddom.domain.Slot
import com.example.froddom.domain.Stats
import com.example.froddom.domain.Waystone
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.random.Random

sealed interface GameEvent {
  data class LevelUp(val level: Int) : GameEvent
  data class ZoneEntered(val zone: Zone) : GameEvent
  data class Toast(val text: String) : GameEvent
  data class OpenNpc(val kind: NpcKind) : GameEvent
  data class LootPicked(val item: Item) : GameEvent
  data object HeroDied : GameEvent
  data class BossSlain(val type: EnemyType) : GameEvent
  data class ChampionSlain(val name: String) : GameEvent
  data class WaystoneAttuned(val waystone: Waystone) : GameEvent
}

/** What the context button would do right now. */
sealed interface Interaction {
  val label: String
  data class WithNpc(val npc: Npc) : Interaction {
    override val label: String get() = npc.kind.prompt
  }
  data class PickUp(val drop: LootDrop) : Interaction {
    override val label: String get() = "Pick up"
  }
}

/**
 * The real-time ARPG simulation. Pure Kotlin: the UI calls [update] once per frame with the
 * thumbstick vector, and the action methods ([useSkill], [drinkFlask], [interact], ...) on taps.
 * Persistent progress lives in [hero] (a [HeroState]) and the account-wide [stash]; everything
 * else is per-session.
 */
class GameEngine(
  initial: HeroState,
  val world: World = World(),
  seed: Long = 1L,
  initialStash: SharedStash = SharedStash(),
  /** Magic-pack / Named-Rare odds; tests that need plain creatures pass [ChampionOdds.NONE]. */
  val championOdds: ChampionOdds = ChampionOdds.DEFAULT,
) {
  private val random = Random(seed)
  /** Champion rolls draw from their own stream, so they never shift combat or loot rolls. */
  private val championRandom = Random(seed * 31 + 7)
  /** Zone dressing re-rolls draw from their own stream too (Session 4). */
  private val layoutRandom = Random(seed * 131 + 17)
  private val loot = LootGenerator(random, initial.nextItemId)

  var hero: HeroState = initial
    private set
  var stats: Stats = initial.stats
    private set
  /** The Shared Stash Chest; the ViewModel persists it whenever [stashDirty] is set. */
  var stash: SharedStash = initialStash
    private set

  // ---- Hero body ----
  var pos: Vec2 = world.heroSpawn
    private set
  var facing: Float = 0f
    private set
  var hp: Float = stats.maxHp.toFloat()
    private set
  var mana: Float = stats.maxMana.toFloat()
    private set
  var aegisTimer = 0f
    private set
  var dashTimer = 0f
    private set
  /** Mending Stitch's absorb shield (HP points) and its remaining time. */
  var shield = 0f
    private set
  var shieldTimer = 0f
    private set
  /** Fluff Cyclone spin time left. */
  var cycloneTimer = 0f
    private set
  /** 0..1 through a Belly-Flop Leap, or null when not leaping (the renderer arcs the hero). */
  val leapProgress: Float? get() = if (leaping && dashTotal > 0f) (1f - dashTimer / dashTotal).coerceIn(0f, 1f) else null
  var deadTimer = 0f
    private set
  var walking = false
    private set
  var time = 0f
    private set
  val heroDead: Boolean get() = deadTimer > 0f
  private val cooldowns = FloatArray(SkillSlot.entries.size)
  private val cooldownTotals = FloatArray(SkillSlot.entries.size) { 1f }
  private var dashDir = Vec2.ZERO
  private var dashSpeed = DASH_SPEED
  private var dashTotal = 0f
  private var leaping = false
  private var cycloneTick = 0f
  private var invulnTimer = 0f
  private var sinceHurt = 10f
  private var manaToastCooldown = 0f
  /** Chilled by a Chilling champion: slower until this runs out. */
  var chillTimer = 0f
    private set
  /** Swift Scavenger's post-kill haste. */
  var hasteTimer = 0f
    private set
  /** The Combat Shrine blessing on the hero (Session 4), and how long it has left. */
  var blessing: ShrineKind? = null
    private set
  var blessingTimer = 0f
    private set

  // ---- World contents ----
  val enemies: List<Enemy> = world.spawns.mapIndexed { i, s -> Enemy(i, s.type, s.pos) } +
    world.eliteSlots.mapIndexed { i, slot -> Enemy(world.spawns.size + i, slot.type, world.eliteHome(slot)) }
  /** Elite camp creatures come after the fixed spawns. */
  private val eliteStart = world.spawns.size
  fun isElite(e: Enemy): Boolean = e.id >= eliteStart
  /** Combat Shrines (by [Npc.id]) prayed at since the last zone reset. */
  val usedShrines = mutableSetOf<Int>()
  val projectiles = mutableListOf<Projectile>()
  val hexFields = mutableListOf<HexField>()
  val effects = mutableListOf<Fx>()
  val floats = mutableListOf<FloatingText>()
  val drops = mutableListOf<LootDrop>()
  val hazards = mutableListOf<Hazard>()
  /** Treasure chests (by [Npc.id]) opened since the last campfire rest. */
  val openedChests = mutableSetOf<Int>()
  var shopStock: List<Item> = emptyList()
    private set
  var zone: Zone = world.zoneAt(pos)
    private set
  val events = ArrayDeque<GameEvent>()

  /** True when [hero] changed since the last [markSaved]. */
  var dirty = false
    private set
  /** True when [stash] changed since the last [markSaved]. */
  var stashDirty = false
    private set
  private var nextDropId = 1

  init {
    restockShop()
    redressZones()
    rollChampions(enemies)
  }

  /** Re-rolls every wild zone's dressing and moves the elite camps to their new sites. */
  private fun redressZones() {
    world.redress(layoutRandom.nextLong())
    for (e in enemies) if (isElite(e)) {
      e.home = world.eliteHome(world.eliteSlots[e.id - eliteStart])
      e.reset()
    }
  }

  /**
   * Champion rolls: the usual Magic-pack / Named-Rare odds for everyone, then each zone's elite camp is
   * forced to be a Magic pack or a Named Rare's band (unless champions are switched off entirely).
   */
  private fun rollChampions(list: List<Enemy>) {
    Champions.roll(list, championOdds, championRandom)
    if (championOdds.magicPack + championOdds.rare <= 0f) return
    val elites = list.filter { isElite(it) }
    if (elites.size == 1) {
      elites.first().promote(MonsterRank.MAGIC, Champions.rollMods(championRandom, 1))
      return
    }
    elites.groupBy { world.eliteSlots[it.id - eliteStart].zone }.values.forEach { Champions.promoteElite(it, championRandom) }
  }

  /** Grimfang, the Briar Hollow's boss (in his Root-Den). */
  val boss: Enemy get() = enemies.first { it.type == EnemyType.GRIMFANG }
  /** Abbot Hollowbone, the crypts' boss (in the Ossuary Sanctum). */
  val abbot: Enemy get() = enemies.first { it.type == EnemyType.ABBOT_HOLLOWBONE }
  /** Session 4 bosses. */
  val foreman: Enemy get() = enemies.first { it.type == EnemyType.FOREMAN_IRONWHISKER }
  val inquisitor: Enemy get() = enemies.first { it.type == EnemyType.INQUISITOR_VANE }
  fun bossOf(lair: Lair): Enemy = enemies.first { it.type == lair.bossType }

  /** The foe whose health bar the HUD should show: a boss or Named Rare that is engaged, alive and close by. */
  fun engagedBoss(): Enemy? = enemies.filter {
    val sealedIn = it.type.isBoss && world.lairAt(it.pos)?.let { l -> world.isSealed(l) } == true
    (it.type.isBoss || it.rank == MonsterRank.RARE) && it.alive && (it.hp < it.maxHp || sealedIn) && it.pos.dist(pos) < 14f &&
      world.zoneAt(it.pos) == zone
  }.minByOrNull { if (it.type.isBoss) 0f else it.pos.dist(pos) }

  val chilled: Boolean get() = chillTimer > 0f

  fun cooldownFraction(slot: SkillSlot): Float = (cooldowns[slot.ordinal] / cooldownTotals[slot.ordinal]).coerceIn(0f, 1f)

  fun markSaved() { dirty = false; stashDirty = false }

  /** Hero state with the loot id counter folded in, ready to persist. */
  fun saveState(): HeroState = hero.copy(nextItemId = loot.nextId)

  // =====================================================================================
  // Frame update
  // =====================================================================================

  fun update(dtRaw: Float, move: Vec2, attackHeld: Boolean) {
    val dt = dtRaw.coerceIn(0f, 0.05f)
    time += dt
    ageEffects(dt)
    if (heroDead) {
      deadTimer -= dt
      if (deadTimer <= 0f) respawnHero()
      return
    }
    for (i in cooldowns.indices) cooldowns[i] = (cooldowns[i] - dt).coerceAtLeast(0f)
    aegisTimer = (aegisTimer - dt).coerceAtLeast(0f)
    invulnTimer = (invulnTimer - dt).coerceAtLeast(0f)
    shieldTimer = (shieldTimer - dt).coerceAtLeast(0f)
    if (shieldTimer <= 0f) shield = 0f
    chillTimer = (chillTimer - dt).coerceAtLeast(0f)
    hasteTimer = (hasteTimer - dt).coerceAtLeast(0f)
    blessingTimer = (blessingTimer - dt).coerceAtLeast(0f)
    if (blessingTimer <= 0f) blessing = null
    manaToastCooldown -= dt
    sinceHurt += dt

    moveHero(dt, move)
    regen(dt)
    updateCyclone(dt)
    if (attackHeld) useSkill(SkillSlot.ATTACK)

    for (e in enemies) updateEnemy(e, dt)
    separateEnemies()
    updateProjectiles(dt)
    updateHexFields(dt)
    updateHazards(dt)
    updateSlag(dt)
    pickUpCurrency()
    attuneNearbyWaystones()
    updateLairs()
  }

  /** The hero's current run speed: gear and passives, Swift Scavenger haste, and Chill. */
  fun heroMoveSpeed(): Float {
    val haste = (if (hasteTimer > 0f) Keystone.SCAVENGER_HASTE_PCT else 0) + blessed(ShrineKind.HASTE, Blessing.HASTE_PCT)
    val chill = if (chillTimer > 0f) MonsterMod.CHILL_SLOW else 1f
    return CombatEngine.moveSpeed(hero.heroClass.moveSpeed, stats.moveSpeedPct + haste) * chill
  }

  /** [amount] while the hero carries [kind]'s blessing, else 0. */
  private fun blessed(kind: ShrineKind, amount: Int): Int = if (blessing == kind) amount else 0

  /**
   * How far the toughest creature around outlevels the hero (also counting the area's own floor
   * level): 2 or more means Level-Gap scaling is on and the HUD warns "Danger: Under-leveled".
   */
  fun dangerGap(): Int {
    if (zone.safe || heroDead) return 0
    var gap = zone.levels.first - hero.level
    for (e in enemies) {
      if (e.alive && e.pos.dist(pos) < DANGER_RADIUS && world.zoneAt(e.pos) == zone) gap = maxOf(gap, e.level - hero.level)
    }
    return gap.coerceAtLeast(0)
  }

  val underLeveled: Boolean get() = dangerGap() >= CombatEngine.LEVEL_GAP_THRESHOLD

  private fun moveHero(dt: Float, move: Vec2) {
    val m = if (move.length > 1f) move.normalized() else move
    if (dashTimer > 0f) {
      val step = minOf(dt, dashTimer)
      dashTimer -= step
      // Sub-step fast movement so a dash can't tunnel through a crypt wall.
      var left = dashSpeed * step
      while (left > 0f) {
        val s = minOf(left, 0.3f)
        pos = world.resolve(pos + dashDir * s, HERO_RADIUS)
        left -= s
      }
      walking = true
      if (dashTimer <= 0f && leaping) land()
    } else {
      walking = m.length > 0.1f
      if (walking) {
        pos += m * (heroMoveSpeed() * dt)
        facing = m.angle
      }
    }
    pos = world.resolve(pos, HERO_RADIUS)
    val z = world.zoneAt(pos)
    if (z != zone) {
      zone = z
      events += GameEvent.ZoneEntered(z)
    }
  }

  private fun regen(dt: Float) {
    mana = (mana + (2.5f + stats.maxMana * 0.02f) * dt).coerceAtMost(stats.maxMana.toFloat())
    val perSec = when {
      pos.dist(world.campfire) < CAMPFIRE_RADIUS -> stats.maxHp * 0.12f
      zone.safe -> stats.maxHp * 0.03f
      sinceHurt > 5f -> 1f
      else -> 0f
    }
    hp = (hp + perSec * dt).coerceAtMost(stats.maxHp.toFloat())
  }

  private fun ageEffects(dt: Float) {
    effects.forEach { it.age += dt }
    effects.removeAll { it.age >= it.duration }
    floats.forEach { it.age += dt; it.pos = it.pos + Vec2(0f, -0.9f * dt) }
    floats.removeAll { it.age >= it.duration }
    drops.forEach { it.age += dt }
    for (e in enemies) {
      e.animTime += dt
      e.hitFlash = (e.hitFlash - dt).coerceAtLeast(0f)
    }
  }

  // =====================================================================================
  // Hero actions
  // =====================================================================================

  fun useSkill(slot: SkillSlot): Boolean {
    if (heroDead) return false
    val skill = hero.heroClass.skill(slot)
    if (cooldowns[slot.ordinal] > 0f) return false
    if (zone.safe && slot != SkillSlot.DASH) return false
    if (slot == SkillSlot.ATTACK && cycloneTimer > 0f) return false // busy spinning
    val cost = manaCost(skill)
    if (mana < cost) {
      if (manaToastCooldown <= 0f) {
        float("No mana!", pos, FloatKind.INFO)
        manaToastCooldown = 1f
      }
      return false
    }
    overcharged = hero.has(Keystone.ELDRITCH_OVERCHARGE) && mana > stats.maxMana / 2f
    mana -= cost
    val cd = when (slot) {
      SkillSlot.ATTACK -> CombatEngine.attackInterval(
        skill.cooldown, (if (hero.heroClass.isCaster) stats.castSpeedPct else stats.attackSpeedPct) + blessed(ShrineKind.HASTE, Blessing.HASTE_PCT),
      )
      else -> skill.cooldown
    }
    cooldowns[slot.ordinal] = cd
    cooldownTotals[slot.ordinal] = cd
    perform(skill)
    return true
  }

  private fun aimAt(range: Float): Enemy? {
    val target = nearestEnemy(range)
    if (target != null) facing = (target.pos - pos).angle
    return target
  }

  /** A skill's mana cost after Eldritch Overcharge. */
  fun manaCost(skill: Skill): Int =
    if (hero.has(Keystone.ELDRITCH_OVERCHARGE)) (skill.manaCost * Keystone.OVERCHARGE_MANA_COST).roundToInt() else skill.manaCost

  /** Set as each skill fires: Eldritch Overcharge's bonus applies while above half mana. */
  private var overcharged = false

  private fun hit(multiplier: Float): Hit {
    var m = if (overcharged) multiplier * Keystone.OVERCHARGE_DAMAGE else multiplier
    if (blessing == ShrineKind.SMITING) m *= 1f + Blessing.SMITING_PCT / 100f
    return CombatEngine.heroHit(stats, hero.heroClass, hero.heroClass.baseDamage, m, random)
  }

  private fun perform(skill: Skill) {
    when (skill) {
      Skill.SUNBEAM_CLEAVE -> {
        aimAt(CLEAVE_RADIUS + 1.2f)
        effects += Fx(FxKind.CLEAVE, pos, facing, CLEAVE_RADIUS, 0.25f)
        smash(pos, CLEAVE_RADIUS, facing, CLEAVE_ARC)
        for (e in liveEnemies()) {
          if (CombatEngine.inArc(pos, facing, e.pos, CLEAVE_RADIUS, CLEAVE_ARC, e.type.radius)) damageEnemy(e, hit(1f), lifeOnHit = true)
        }
      }
      Skill.CONSECRATED_SLAM -> {
        effects += Fx(FxKind.SLAM, pos, 0f, SLAM_RADIUS, 0.45f)
        smash(pos, SLAM_RADIUS)
        for (e in liveEnemies()) {
          if (e.pos.dist(pos) <= SLAM_RADIUS + e.type.radius) {
            damageEnemy(e, hit(1.6f), lifeOnHit = true)
            if (e.alive) stun(e, if (e.type.isBoss) 0.6f else SLAM_STUN)
          }
        }
      }
      Skill.AEGIS_OF_PURR -> {
        aegisTimer = AEGIS_DURATION
        float("Aegis!", pos, FloatKind.INFO)
      }
      Skill.PAW_STEP_DASH -> startDash(DASH_DISTANCE, DASH_SPEED, leap = false)
      Skill.VOID_BOLT -> {
        aimAt(BOLT_RANGE)
        val h = hit(1f)
        projectiles += Projectile(
          pos + Vec2.fromAngle(facing, 0.5f), Vec2.fromAngle(facing, BOLT_SPEED), BOLT_RANGE, 0.3f,
          h.amount, fromHero = true, crit = h.crit,
        )
      }
      Skill.BRAMBLE_HEX -> {
        val target = aimAt(HEX_CAST_RANGE)
        val at = target?.pos ?: (pos + Vec2.fromAngle(facing, 3.5f))
        hexFields += HexField(at, HEX_RADIUS, HEX_DURATION, hit(0.4f).amount)
      }
      Skill.SOUL_SIPHON -> {
        effects += Fx(FxKind.NOVA, pos, 0f, SIPHON_RADIUS, 0.5f)
        smash(pos, SIPHON_RADIUS)
        var drained = 0f
        for (e in liveEnemies()) {
          if (e.pos.dist(pos) <= SIPHON_RADIUS + e.type.radius) {
            val h = hit(1.3f)
            drained += minOf(h.amount, e.hp)
            damageEnemy(e, h, lifeOnHit = true)
          }
        }
        if (drained > 0f) healHero(drained * SIPHON_HEAL)
      }
      Skill.BURROW_BLINK -> {
        effects += Fx(FxKind.BLINK, pos, facing, 1f, 0.4f)
        pos = world.travel(pos, Vec2.fromAngle(facing), BLINK_DISTANCE, HERO_RADIUS)
        invulnTimer = 0.25f
        effects += Fx(FxKind.BLINK, pos, facing, 1f, 0.4f)
      }
      Skill.BUTTON_BASH -> {
        aimAt(BASH_RADIUS + 1.2f)
        effects += Fx(FxKind.BASH, pos, facing, BASH_RADIUS, 0.28f)
        smash(pos, BASH_RADIUS, facing, BASH_ARC)
        for (e in liveEnemies()) {
          if (CombatEngine.inArc(pos, facing, e.pos, BASH_RADIUS, BASH_ARC, e.type.radius)) {
            damageEnemy(e, hit(1.15f), lifeOnHit = true)
            if (e.alive && !e.type.isBoss) e.pos = world.resolve(e.pos + (e.pos - pos).normalized() * BASH_KNOCKBACK, e.type.radius)
          }
        }
      }
      Skill.FLUFF_CYCLONE -> {
        cycloneTimer = CYCLONE_DURATION
        cycloneTick = 0f
        float("Fluff Cyclone!", pos, FloatKind.INFO)
      }
      Skill.MENDING_STITCH -> {
        healHero(stats.maxHp * STITCH_HEAL)
        shield = stats.maxHp * STITCH_SHIELD
        shieldTimer = STITCH_DURATION
        effects += Fx(FxKind.STITCH, pos, 0f, 1.3f, 0.7f)
      }
      Skill.BELLY_FLOP_LEAP -> startDash(LEAP_DISTANCE, LEAP_SPEED, leap = true)
    }
  }

  private fun startDash(distance: Float, speed: Float, leap: Boolean) {
    dashDir = Vec2.fromAngle(facing)
    dashSpeed = speed
    dashTimer = distance / speed
    dashTotal = dashTimer
    leaping = leap
    invulnTimer = dashTimer + 0.1f
    effects += Fx(FxKind.DASH, pos, facing, 1f, 0.3f)
  }

  /** Belly-Flop landing: AoE damage and a short stun around where the leap ends. */
  private fun land() {
    leaping = false
    effects += Fx(FxKind.BELLY_FLOP, pos, 0f, FLOP_RADIUS, 0.45f)
    smash(pos, FLOP_RADIUS)
    for (e in liveEnemies()) {
      if (e.pos.dist(pos) <= FLOP_RADIUS + e.type.radius) {
        damageEnemy(e, hit(1.3f), lifeOnHit = true)
        if (e.alive) stun(e, if (e.type.isBoss) 0.3f else FLOP_STUN)
      }
    }
  }

  /** Fluff Cyclone: a damage pulse around the hero every [CYCLONE_TICK] while the spin lasts. */
  private fun updateCyclone(dt: Float) {
    if (cycloneTimer <= 0f) return
    cycloneTimer = (cycloneTimer - dt).coerceAtLeast(0f)
    cycloneTick -= dt
    if (cycloneTick > 0f) return
    cycloneTick = CYCLONE_TICK
    effects += Fx(FxKind.CYCLONE, pos, time * 12f, CYCLONE_RADIUS, CYCLONE_TICK)
    smash(pos, CYCLONE_RADIUS)
    for (e in liveEnemies()) {
      if (e.pos.dist(pos) <= CYCLONE_RADIUS + e.type.radius) damageEnemy(e, hit(0.6f), lifeOnHit = true)
    }
  }

  fun drinkFlask(): Boolean {
    if (heroDead) return false
    if (hp >= stats.maxHp) {
      float("Full health", pos, FloatKind.INFO)
      return false
    }
    val f = hero.flask.drink() ?: run {
      float("Flask empty!", pos, FloatKind.INFO)
      return false
    }
    setHero(hero.copy(flask = f))
    healHero(stats.maxHp * Flask.HEAL_FRACTION)
    effects += Fx(FxKind.HEAL, pos, 0f, 1.2f, 0.6f)
    return true
  }

  /** The nearest NPC or loot within reach, if any. */
  fun interaction(): Interaction? {
    if (heroDead) return null
    val drop = drops.filter { it.item != null && it.pos.dist(pos) < PICKUP_RADIUS }.minByOrNull { it.pos.dist(pos) }
    if (drop != null) return Interaction.PickUp(drop)
    val npc = world.npcs.filter {
      it.pos.dist(pos) < TALK_RADIUS && !(it.kind == NpcKind.TREASURE_CHEST && it.id in openedChests) && !(it.kind == NpcKind.SHRINE && it.id in usedShrines)
    }
      .minByOrNull { it.pos.dist(pos) }
    return npc?.let { Interaction.WithNpc(it) }
  }

  fun interact() {
    when (val i = interaction()) {
      is Interaction.PickUp -> pickUp(i.drop)
      is Interaction.WithNpc -> when (i.npc.kind) {
        NpcKind.CAMPFIRE -> rest()
        NpcKind.CRYPT_ENTRANCE -> enterCrypts()
        NpcKind.CRYPT_EXIT -> teleport(world.cryptReturn)
        NpcKind.TREASURE_CHEST -> openChest(i.npc)
        NpcKind.LAIR_PORTAL -> enterLair(i.npc.lair!!)
        NpcKind.LAIR_EXIT -> leaveLair(i.npc.lair!!)
        NpcKind.FOUNDRY_GATE -> enterFoundry()
        NpcKind.FOUNDRY_EXIT -> teleport(world.foundryReturn)
        NpcKind.HIGHROAD_GATE -> enterHighroad()
        NpcKind.HIGHROAD_EXIT -> teleport(world.highroadReturn)
        NpcKind.SHRINE -> pray(i.npc)
        else -> events += GameEvent.OpenNpc(i.npc.kind)
      }
      null -> Unit
    }
  }

  /** Through the crypt door, if the Briar Hollow quest has opened it. */
  fun enterCrypts(): Boolean {
    if (!hero.cryptUnlocked) {
      events += GameEvent.Toast("The crypt door is sealed with blighted thorns. Clear the Briar Hollow for Elder Aldous first.")
      return false
    }
    teleport(world.cryptArrival)
    return true
  }

  /** Through the sluice-gate in the Abbot's hall into the Coppermill Foundry, once quest 3 is accepted. */
  fun enterFoundry(): Boolean {
    if (!hero.foundryUnlocked) {
      events += GameEvent.Toast("The sluice-gate is chained shut. Elder Aldous must send you into the Foundry first.")
      return false
    }
    teleport(world.foundryArrival)
    return true
  }

  /** Through the gate at the end of the Foundry onto King's Blighted Highroad, once quest 4 is accepted. */
  fun enterHighroad(): Boolean {
    if (!hero.highroadUnlocked) {
      events += GameEvent.Toast("The Highroad gate is barred with blighted iron. Elder Aldous has not sent you this far yet.")
      return false
    }
    teleport(world.highroadArrival)
    return true
  }

  /** Is [lair]'s portal open for this hero? Each opens once its quest is accepted. */
  fun lairOpen(lair: Lair): Boolean = when (lair) {
    Lair.ROOT_DEN -> hero.rootDenUnlocked
    Lair.OSSUARY_SANCTUM -> hero.sanctumUnlocked
    Lair.FOREMANS_WORKS -> hero.foundryUnlocked
    Lair.INQUISITORS_COURT -> hero.highroadUnlocked
  }

  /**
   * Through a Boss Lair portal, if the hero has been sent there: Grimfang's Root-Den once the
   * Briar Hollow quest is accepted, the Ossuary Sanctum once the Abbey quest is, and so on.
   */
  fun enterLair(lair: Lair): Boolean {
    if (!lairOpen(lair)) {
      events += GameEvent.Toast(
        when (lair) {
          Lair.ROOT_DEN -> "Blighted roots knot the portal shut. Speak with Elder Aldous first."
          Lair.OSSUARY_SANCTUM -> "A bone-white ward bars the portal. Elder Aldous must send you after the Abbot first."
          Lair.FOREMANS_WORKS -> "Brass shutters seal the Works. Elder Aldous must send you after the Foreman first."
          Lair.INQUISITORS_COURT -> "A wall of cold light bars the Court. Elder Aldous must send you after Vane first."
        },
      )
      return false
    }
    teleport(world.lair(lair).arrival)
    return true
  }

  /**
   * Out of a lair through its exit stone, home to Oakhaven Watch (the lair resets behind the hero).
   * Session 5: exit stones are not waystones, so farming a boss again means fighting back down
   * through its region from the nearest waystone. Only from beside the exit stone.
   */
  fun leaveLair(lair: Lair): Boolean {
    if (heroDead || world.lair(lair).exit.dist(pos) > TALK_RADIUS + 0.3f) return false
    teleport(world.waystoneArrival(Waystone.OAKHAVEN))
    events += GameEvent.Toast("The exit stone carries you home to Oakhaven Watch.")
    return true
  }

  /** Ancient Waystone fast travel; the hero must be standing at a waystone. */
  fun travel(to: Waystone): Boolean {
    if (heroDead) return false
    if (!nearWaystone()) {
      events += GameEvent.Toast("Stand by an Ancient Waystone to travel.")
      return false
    }
    Waystone.travelBlocker(hero, to)?.let { events += GameEvent.Toast(it); return false }
    teleport(world.waystoneArrival(to))
    return true
  }

  fun nearWaystone(): Boolean =
    world.npcs.any { it.kind == NpcKind.WAYSTONE && it.pos.dist(pos) < TALK_RADIUS + 0.3f }

  private fun attuneNearbyWaystones() {
    for (n in world.npcs) {
      val w = n.waystone ?: continue
      if (w !in hero.waystones && n.pos.dist(pos) < ATTUNE_RADIUS) {
        setHero(hero.attune(w))
        float("Waystone attuned!", n.pos + Vec2(0f, -1.6f), FloatKind.INFO, 1.4f)
        events += GameEvent.WaystoneAttuned(w)
      }
    }
  }

  /**
   * Seals a lair's gate while the hero is in its arena with the boss alive, and opens it again
   * once the boss falls (or the hero dies or leaves, which also resets the lair).
   */
  private fun updateLairs() {
    for (l in Lair.entries) {
      val b = bossOf(l)
      val layout = world.lair(l)
      // Seal on crossing into the arena; once sealed, stay sealed while the hero is anywhere past the gate.
      val inside = if (world.isSealed(l)) pos.x > layout.gateX + 1f else layout.inArena(pos)
      val fight = !heroDead && zone == l.zone && inside && b.alive
      if (fight == world.isSealed(l)) continue
      world.setSealed(l, fight)
      if (fight) {
        events += GameEvent.Toast(
          when (l) {
            Lair.ROOT_DEN -> "Thick roots snap shut behind you. There's no way out but through Grimfang!"
            Lair.OSSUARY_SANCTUM -> "Bone bars slam down behind you. Face the Abbot!"
            Lair.FOREMANS_WORKS -> "A brass shutter clangs down behind you. The Foreman's whistle shrieks!"
            Lair.INQUISITORS_COURT -> "Pale light seals the archway. High Inquisitor Vane passes judgement!"
          },
        )
      } else if (!b.alive) {
        events += GameEvent.Toast("The seal crumbles away. The way back is open.")
      }
    }
  }

  /** The boss heals to full and goes home, and the gate opens: what leaving a lair does. */
  fun resetLair(l: Lair) {
    world.setSealed(l, false)
    val b = bossOf(l)
    if (b.alive) b.reset()
    hazards.clear()
  }

  /** A Combat Shrine's blessing: one prayer per shrine until the next zone reset. */
  internal fun pray(npc: Npc) {
    val kind = npc.shrine ?: return
    if (!usedShrines.add(npc.id)) return
    blessing = kind
    blessingTimer = Blessing.SECONDS
    effects += Fx(FxKind.SHRINE, npc.pos, 0f, 1.6f, 0.8f)
    float(kind.displayName, npc.pos + Vec2(0f, -1.6f), FloatKind.INFO, 1.6f)
    events += GameEvent.Toast("${kind.displayName}: ${kind.description} for ${Blessing.SECONDS.toInt()} s.")
  }

  /** Smashes every intact crate or barrel inside a circle (or, with [facing], an arc) around [center]. */
  private fun smash(center: Vec2, radius: Float, facing: Float? = null, arc: Float = 0f) {
    for (b in world.breakables) {
      if (b.broken) continue
      val inside = if (facing == null) b.pos.dist(center) <= radius + Breakable.RADIUS
      else CombatEngine.inArc(center, facing, b.pos, radius, arc, Breakable.RADIUS)
      if (inside) breakOpen(b)
    }
  }

  /** A crate or barrel bursts: usually some gold, sometimes an orb or a piece of gear at the area's level. */
  fun breakOpen(b: Breakable) {
    if (b.broken) return
    b.broken = true
    effects += Fx(FxKind.SMASH, b.pos, 0f, 0.7f, 0.4f)
    val lvl = b.zone.levels.first + random.nextInt(b.zone.levels.last - b.zone.levels.first + 1)
    if (random.nextFloat() < BREAKABLE_GOLD_CHANCE) dropGold(1 + lvl + random.nextInt(lvl * 2 + 4), b.pos + Vec2(0.2f, 0.3f))
    if (random.nextFloat() < BREAKABLE_ORB_CHANCE) dropOrb(OrbCrafting.randomOrb(loot), b.pos + Vec2(-0.3f, 0.2f))
    if (random.nextFloat() < BREAKABLE_ITEM_CHANCE) dropItem(loot.roll(itemLevel = lvl, magicFind = magicFind()), b.pos)
  }

  /** The Foundry's slag pools burn whoever wades through them. */
  private fun updateSlag(dt: Float) {
    slagTick -= dt
    if (slagTick > 0f || heroDead || zone != Zone.COPPERMILL_FOUNDRY || invulnTimer > 0f) return
    if (world.slagPools.any { it.pos.dist(pos) < it.radius + HERO_RADIUS * 0.5f }) {
      slagTick = HAZARD_TICK
      hurtHero(SLAG_DAMAGE * HAZARD_TICK, null, Zone.COPPERMILL_FOUNDRY.levels.first)
    }
  }
  private var slagTick = 0f

  private fun chestLevel(z: Zone): Int = if (z == Zone.BRIAR_HOLLOW) 4 else (z.levels.first + z.levels.last) / 2

  private fun openChest(npc: Npc) {
    if (!openedChests.add(npc.id)) return
    val z = world.zoneAt(npc.pos)
    val lvl = chestLevel(z)
    val at = npc.pos + Vec2(0f, 0.9f)
    repeat(1 + random.nextInt(2)) { i -> dropOrb(OrbCrafting.randomOrb(loot), at + Vec2(-0.6f + i * 1.2f, 0.2f)) }
    dropGold(if (z == Zone.BRIAR_HOLLOW) 8 + random.nextInt(15) else lvl * 3 + random.nextInt(lvl * 4), at + Vec2(0f, 0.5f))
    if (random.nextFloat() < 0.5f) dropItem(loot.roll(itemLevel = lvl, minRarity = Rarity.MAGIC, magicFind = magicFind()), at + Vec2(0.7f, 0.6f))
    effects += Fx(FxKind.HEAL, npc.pos, 0f, 1.0f, 0.5f)
    float("Treasure!", npc.pos + Vec2(0f, -1.2f), FloatKind.GOLD, 1.2f)
  }

  private fun teleport(to: Vec2) {
    val fromLair = world.lairAt(pos)
    pos = world.resolve(to, HERO_RADIUS)
    if (fromLair != null && world.zoneAt(pos) != fromLair.zone) resetLair(fromLair)
    dashTimer = 0f
    leaping = false
    cycloneTimer = 0f
    projectiles.clear()
    hexFields.clear()
    hazards.clear()
    effects += Fx(FxKind.BLINK, pos, facing, 1f, 0.4f)
    val z = world.zoneAt(pos)
    if (z != zone) {
      zone = z
      events += GameEvent.ZoneEntered(z)
    }
  }

  private fun pickUp(drop: LootDrop) {
    val item = drop.item ?: return
    val next = hero.addToBag(item)
    if (next == null) {
      events += GameEvent.Toast("Your bag is full: sell, salvage or stash something first.")
      return
    }
    drops.remove(drop)
    setHero(next)
    events += GameEvent.LootPicked(item)
  }

  /** Campfire rest: full heal, flask refill, the wilds repopulate and the Quartermaster restocks. */
  fun rest() {
    hp = stats.maxHp.toFloat()
    mana = stats.maxMana.toFloat()
    setHero(hero.copy(flask = hero.flask.refill()))
    enemies.forEach { it.reset() }
    redressZones()
    rollChampions(enemies)
    Lair.entries.forEach { resetLair(it) }
    openedChests.clear()
    usedShrines.clear()
    projectiles.clear()
    hexFields.clear()
    restockShop()
    effects += Fx(FxKind.HEAL, pos, 0f, 1.5f, 0.8f)
    events += GameEvent.Toast("You rest by the fire. Wounds mended, flask refilled; the wilds stir again.")
  }

  // ---- Menu actions (called from the drawers) ----

  fun acceptQuest() = setHero(hero.copy(quest = hero.quest.accept()))

  fun turnInQuest(): Item? {
    if (hero.quest.stage != QuestStage.READY_TO_TURN_IN) return null
    val reward = loot.roll(itemLevel = hero.level + 1, minRarity = Rarity.RARE, slot = Slot.AMULET)
    var next = hero.copy(quest = hero.quest.turnIn(), gold = hero.gold + QuestState.REWARD_GOLD)
    next = next.addToBag(reward) ?: next.also { dropItem(reward, pos) }
    setHero(next)
    gainXp(QuestState.REWARD_XP)
    return reward
  }

  /** Quest #2 is only offered once the Briar Hollow quest is turned in. */
  fun acceptAbbeyQuest(): Boolean {
    if (hero.quest.stage != QuestStage.COMPLETE || hero.abbeyQuest.stage != QuestStage.NOT_STARTED) return false
    setHero(hero.copy(abbeyQuest = hero.abbeyQuest.accept()))
    return true
  }

  fun turnInAbbeyQuest(): Item? {
    if (hero.abbeyQuest.stage != QuestStage.READY_TO_TURN_IN) return null
    val reward = loot.roll(itemLevel = AbbeyQuestState.REWARD_ITEM_LEVEL, minRarity = Rarity.RELIC)
    var next = hero.copy(
      abbeyQuest = hero.abbeyQuest.turnIn(),
      gold = hero.gold + AbbeyQuestState.REWARD_GOLD,
      forgeShards = hero.forgeShards + AbbeyQuestState.REWARD_SHARDS,
    )
    next = next.addToBag(reward) ?: next.also { dropItem(reward, pos) }
    setHero(next)
    gainXp(AbbeyQuestState.REWARD_XP)
    return reward
  }

  /** Quests 3 and 4: offered by the Elder in turn once the previous quest is turned in. */
  fun acceptRegionQuest(q: RegionQuest): Boolean {
    if (!hero.regionQuestOffered(q) || hero.regionQuest(q).stage != QuestStage.NOT_STARTED) return false
    setHero(hero.withRegionQuest(q, hero.regionQuest(q).accept(q)))
    return true
  }

  fun turnInRegionQuest(q: RegionQuest): Item? {
    val state = hero.regionQuest(q)
    if (state.stage != QuestStage.READY_TO_TURN_IN) return null
    val reward = loot.roll(itemLevel = q.rewardItemLevel, minRarity = Rarity.RELIC)
    var next = hero.withRegionQuest(q, state.turnIn()).let {
      it.copy(gold = it.gold + q.rewardGold, forgeShards = it.forgeShards + q.rewardShards)
    }
    next = next.addToBag(reward) ?: next.also { dropItem(reward, pos) }
    setHero(next)
    gainXp(q.rewardXp)
    return reward
  }

  fun equip(item: Item): Boolean = hero.equip(item)?.let { setHero(it); true } ?: false
  fun unequip(slot: Slot): Boolean = hero.unequip(slot)?.let { setHero(it); true } ?: false
  fun sell(item: Item): Boolean = hero.sell(item)?.let { setHero(it); true } ?: false
  fun allocate(nodeId: String): Boolean = hero.allocate(nodeId)?.let { setHero(it); true } ?: false

  fun buy(item: Item): Boolean {
    if (item !in shopStock) return false
    val next = hero.buy(item) ?: return false
    shopStock = shopStock - item
    setHero(next)
    return true
  }

  /** Breaks a bagged item into Forge Shards; returns the shards gained (0 if nothing happened). */
  fun salvage(item: Item): Int {
    val (next, shards) = Blacksmith.salvage(hero, item.id) ?: return 0
    setHero(next)
    return shards
  }

  /** Temper / Imbue / Reforge at Garrick's anvil. */
  fun forge(item: Item, action: ForgeAction): ForgeResult {
    val result = Blacksmith.forge(hero, item.id, action)
    if (result is ForgeResult.Success) setHero(result.hero)
    return result
  }

  /** Uses one Crafting Orb on an item (bagged or worn) at Garrick's Orb Bench. */
  fun craftOrb(item: Item, orb: CraftOrb): ForgeResult {
    val result = OrbCrafting.craft(hero, item.id, orb, loot)
    if (result is ForgeResult.Success) setHero(result.hero)
    return result
  }

  /** Trades Forge Shards for one orb at Garrick's. */
  fun buyOrb(orb: CraftOrb): Boolean = OrbCrafting.buy(hero, orb)?.let { setHero(it); true } ?: false

  fun deposit(item: Item): Boolean {
    val (h, s) = stash.deposit(hero, item.id) ?: return false
    stash = s
    stashDirty = true
    setHero(h)
    return true
  }

  fun withdraw(index: Int): Item? {
    if (hero.bagFull) return null
    val (h, s) = stash.withdraw(hero, index, loot.reserveId()) ?: return null
    stash = s
    stashDirty = true
    setHero(h)
    return h.bag.last()
  }

  private fun restockShop() {
    val lvl = hero.level.coerceAtLeast(1)
    shopStock = Slot.entries.map { loot.roll(itemLevel = lvl, minRarity = Rarity.MAGIC, slot = it, magicFind = 15) }
  }

  // =====================================================================================
  // Hero bookkeeping
  // =====================================================================================

  private fun setHero(next: HeroState) {
    val oldMaxHp = stats.maxHp
    hero = next
    stats = next.stats
    if (stats.maxHp > oldMaxHp) hp += (stats.maxHp - oldMaxHp)
    hp = hp.coerceAtMost(stats.maxHp.toFloat())
    mana = mana.coerceAtMost(stats.maxMana.toFloat())
    dirty = true
  }

  private fun gainXp(amount: Int) {
    val (next, levels) = hero.gainXp(amount)
    setHero(next)
    if (levels > 0) {
      hp = stats.maxHp.toFloat()
      mana = stats.maxMana.toFloat()
      effects += Fx(FxKind.LEVEL_UP, pos, 0f, 2f, 1.2f)
      events += GameEvent.LevelUp(hero.level)
    }
  }

  private fun healHero(amount: Float) {
    if (amount <= 0f) return
    val before = hp
    hp = (hp + amount).coerceAtMost(stats.maxHp.toFloat())
    val healed = (hp - before).roundToInt()
    if (healed > 0) float("+$healed", pos + Vec2(0f, -0.6f), FloatKind.HEAL)
  }

  /**
   * Enemy damage to the hero: Level-Gap scaling by the attacker's [level], dodge while dashing, block,
   * armour, the Aegis cut and reflect, then the stitch shield.
   */
  fun hurtHero(rawHit: Float, source: Enemy?, level: Int = source?.level ?: 0) {
    if (heroDead) return
    val raw = rawHit * CombatEngine.gapDamageTaken(level, hero.level)
    if (invulnTimer > 0f) {
      float("Dodge", pos, FloatKind.INFO)
      return
    }
    if (stats.blockChance > 0 && random.nextInt(100) < stats.blockChance.coerceAtMost(CombatEngine.MAX_BLOCK)) {
      float("Block", pos + Vec2(0f, -0.5f), FloatKind.SHIELD)
      if (hero.has(Keystone.RIGHTEOUS_BULWARK)) {
        healHero(stats.maxHp * Keystone.BULWARK_HEAL)
        if (source != null && source.alive) damageEnemy(source, Hit(raw, false), lifeOnHit = false)
      }
      return
    }
    var dmg = CombatEngine.mitigate(raw, stats.armour)
    if (hero.has(Keystone.IRON_STUFFING)) dmg *= Keystone.IRON_DAMAGE_TAKEN
    if (source != null && source.has(MonsterMod.CHILLING) && !hero.has(Keystone.IRON_STUFFING)) {
      if (chillTimer <= 0f) float("Chilled", pos + Vec2(0f, -1.1f), FloatKind.SHIELD)
      chillTimer = MonsterMod.CHILL_SECONDS
    }
    if (aegisTimer > 0f) {
      dmg *= CombatEngine.AEGIS_DAMAGE_TAKEN
      if (source != null && source.alive) {
        damageEnemy(source, Hit(raw * CombatEngine.AEGIS_REFLECT, false), lifeOnHit = false)
      }
    }
    if (shield > 0f) {
      val absorbed = minOf(shield, dmg)
      shield -= absorbed
      dmg -= absorbed
      if (shield <= 0.01f) { shield = 0f; shieldTimer = 0f }
      float("(${absorbed.roundToInt().coerceAtLeast(1)})", pos + Vec2(0.3f, -0.9f), FloatKind.SHIELD)
      if (dmg <= 0f) return
    }
    hp -= dmg
    sinceHurt = 0f
    if (source != null && source.alive && source.has(MonsterMod.VAMPIRIC)) {
      source.hp = (source.hp + dmg * MonsterMod.VAMPIRIC_LEECH).coerceAtMost(source.maxHp)
    }
    float("-${dmg.roundToInt().coerceAtLeast(1)}", pos + Vec2(0f, -0.5f), FloatKind.HURT)
    if (hp <= 0f) {
      hp = 0f
      deadTimer = RESPAWN_DELAY
      projectiles.clear()
      shield = 0f
      cycloneTimer = 0f
      chillTimer = 0f
      hazards.clear()
      val lost = hero.gold / 10
      setHero(hero.copy(gold = hero.gold - lost))
      events += GameEvent.HeroDied
    }
  }

  private fun respawnHero() {
    deadTimer = 0f
    pos = world.heroSpawn
    hp = stats.maxHp.toFloat()
    mana = stats.maxMana.toFloat()
    enemies.forEach { if (!it.alive || it.state == AiState.RETURN || it.state == AiState.CHASE) it.reset() }
    Lair.entries.forEach { resetLair(it) }
    hexFields.clear()
    zone = world.zoneAt(pos)
    events += GameEvent.ZoneEntered(zone)
  }

  // =====================================================================================
  // Damage to enemies
  // =====================================================================================

  private fun liveEnemies() = enemies.filter { it.alive }

  fun nearestEnemy(range: Float): Enemy? =
    enemies.filter { it.alive && it.pos.dist(pos) <= range + it.type.radius && world.lineOfSight(pos, it.pos) }
      .minByOrNull { it.pos.dist(pos) }

  private fun stun(e: Enemy, seconds: Float) {
    e.stunTimer = maxOf(e.stunTimer, seconds)
    if (e.state == AiState.WINDUP || e.state == AiState.LUNGING) {
      e.state = AiState.CHASE
      e.pendingAttack = null
    }
  }

  /** The hero's [hit] on [e], after Level-Gap scaling and the creature's armour. */
  fun damageEnemy(e: Enemy, hit: Hit, lifeOnHit: Boolean) {
    if (!e.alive) return
    val amount = CombatEngine.mitigate(hit.amount * CombatEngine.gapDamageDealt(e.level, hero.level), e.type.armour)
    e.hp -= amount
    e.hitFlash = 0.12f
    if (e.state == AiState.IDLE) e.state = AiState.CHASE
    val label = amount.roundToInt().coerceAtLeast(1).toString()
    float(if (hit.crit) "$label!" else label, e.pos + Vec2(0f, -0.7f), if (hit.crit) FloatKind.CRIT else FloatKind.DAMAGE)
    if (lifeOnHit && stats.lifeOnHit > 0) hp = (hp + stats.lifeOnHit).coerceAtMost(stats.maxHp.toFloat())
    if (e.hp <= 0f) kill(e)
  }

  /** Magic find from gear-less sources: the Swift Scavenger keystone. */
  private fun magicFind(): Int =
    (if (hero.has(Keystone.SWIFT_SCAVENGER)) Keystone.SCAVENGER_MAGIC_FIND else 0) + blessed(ShrineKind.FORTUNE, Blessing.FORTUNE_MAGIC_FIND)

  private fun kill(e: Enemy) {
    e.hp = 0f
    e.state = AiState.DEAD
    e.pendingAttack = null
    e.respawnTimer = if (e.type.isBoss) BOSS_RESPAWN else ENEMY_RESPAWN
    effects += Fx(FxKind.DEATH_PUFF, e.pos, 0f, e.type.radius * 2f, 0.5f)
    float("+${e.xp} XP", e.pos + Vec2(0f, -1.2f), FloatKind.XP, 1.3f)
    if (e.has(MonsterMod.MOLTEN)) {
      hazards += Hazard(HazardKind.MOLTEN_NOVA, e.pos, Champions.NOVA_RADIUS, Champions.NOVA_FUSE, e.damage * 2f, e.level)
    }
    if (hero.has(Keystone.SWIFT_SCAVENGER)) hasteTimer = Keystone.SCAVENGER_HASTE_SECONDS
    var next = hero.copy(flask = hero.flask.onKill(boss = e.type.isBoss))
    next = when (e.type.zone) {
      Zone.SUNKEN_CRYPTS -> next.copy(abbeyQuest = if (e.type.isBoss) next.abbeyQuest.onAbbotSlain() else next.abbeyQuest.onCryptKill())
      Zone.COPPERMILL_FOUNDRY, Zone.KINGS_HIGHROAD -> {
        val q = if (e.type.zone == Zone.COPPERMILL_FOUNDRY) RegionQuest.FOUNDRY else RegionQuest.HIGHROAD
        val st = next.regionQuest(q)
        next.withRegionQuest(q, if (e.type.isBoss) st.onBossSlain(q) else st.onKill(q))
      }
      else -> next.copy(quest = if (e.type.isBoss) next.quest.onGrimfangSlain() else next.quest.onBriarKill())
    }
    setHero(next)
    gainXp(e.xp)
    val mf = magicFind()

    when {
      e.type.isBoss && e.type != EnemyType.GRIMFANG -> {
        // The Abbot, the Foreman and the Inquisitor: loot at their own level, scaled gold and shards.
        val lvl = e.type.level
        dropItem(loot.roll(itemLevel = lvl, minRarity = Rarity.RARE, magicFind = 20 + mf), e.pos + Vec2(-0.7f, 0.2f))
        dropItem(loot.roll(itemLevel = lvl, minRarity = Rarity.MAGIC, magicFind = 10 + mf), e.pos + Vec2(0.7f, 0.3f))
        dropGold(lvl * 12 + random.nextInt(lvl * 8), e.pos + Vec2(0f, 0.9f))
        dropShards(lvl / 2 + random.nextInt(6), e.pos + Vec2(0.4f, -0.5f))
        repeat(3) { dropOrb(OrbCrafting.randomOrb(loot), e.pos + Vec2(-1f + it, 1.4f)) }
        if (OrbCrafting.trophyExalt(loot, boss = true)) dropOrb(CraftOrb.EXALT, e.pos + Vec2(1.2f, -0.4f))
        if (random.nextFloat() < BOSS_SET_CHANCE) dropItem(loot.rollSetItem(e.type.level), e.pos + Vec2(-1.2f, -0.4f))
        events += GameEvent.BossSlain(e.type)
      }
      e.type.isBoss -> {
        dropItem(loot.roll(itemLevel = BOSS_ITEM_LEVEL, minRarity = Rarity.RARE, magicFind = 10 + mf), e.pos + Vec2(-0.6f, 0.2f))
        dropItem(loot.roll(itemLevel = BOSS_ITEM_LEVEL, minRarity = Rarity.MAGIC, magicFind = mf), e.pos + Vec2(0.6f, 0.3f))
        dropGold(60 + random.nextInt(50), e.pos + Vec2(0f, 0.8f))
        repeat(2) { dropOrb(OrbCrafting.randomOrb(loot), e.pos + Vec2(-0.5f + it, 1.3f)) }
        if (OrbCrafting.trophyExalt(loot, boss = true)) dropOrb(CraftOrb.EXALT, e.pos + Vec2(1.1f, -0.4f))
        if (random.nextFloat() < BOSS_SET_CHANCE) dropItem(loot.rollSetItem(BOSS_ITEM_LEVEL), e.pos + Vec2(-1.1f, -0.4f))
        events += GameEvent.BossSlain(e.type)
      }
      else -> {
        dropChampionLoot(e, mf)
        if (random.nextFloat() < e.type.lootChance * LootGenerator.CREATURE_DROP_RATE) dropItem(loot.roll(itemLevel = lootLevel(e.type, random), magicFind = mf), e.pos)
        val deep = e.type.zone != Zone.BRIAR_HOLLOW
        if (random.nextFloat() < 0.5f) {
          val gold = if (deep) e.level + random.nextInt(e.level * 2) else 2 + random.nextInt(8)
          dropGold(gold, e.pos + Vec2(0.4f, 0.3f))
        }
        if (deep && random.nextFloat() < CRYPT_SHARD_CHANCE) {
          dropShards(1 + e.level / 6 + random.nextInt(3), e.pos + Vec2(-0.4f, 0.3f))
        }
        val orbChance = if (deep) CRYPT_ORB_CHANCE else ORB_CHANCE
        if (!e.isChampion && random.nextFloat() < orbChance) dropOrb(OrbCrafting.randomOrb(loot), e.pos + Vec2(0.3f, -0.4f))
        if (!e.isChampion && random.nextFloat() < SET_CHANCE) dropItem(loot.rollSetItem(lootLevel(e.type, random)), e.pos + Vec2(-0.3f, -0.4f))
      }
    }
  }

  /**
   * Champion spoils: Magic pack members often drop an orb and sometimes a crafting base a level
   * above the area; a Named Rare always drops 1–2 orbs, a crafting base two levels up and a Magic+
   * item, and has the best odds at a Set piece.
   */
  private fun dropChampionLoot(e: Enemy, mf: Int) {
    if (!e.isChampion) return
    val lvl = lootLevel(e.type, random)
    when (e.rank) {
      MonsterRank.MAGIC -> {
        if (random.nextFloat() < MAGIC_ORB_CHANCE) dropOrb(OrbCrafting.randomOrb(loot), e.pos + Vec2(0.5f, -0.3f))
        if (random.nextFloat() < MAGIC_BASE_CHANCE) dropItem(loot.rollBase(lvl + 1), e.pos + Vec2(-0.5f, -0.3f))
        if (random.nextFloat() < MAGIC_SET_CHANCE) dropItem(loot.rollSetItem(lvl + 1), e.pos + Vec2(0f, -0.7f))
      }
      MonsterRank.RARE -> {
        repeat(1 + random.nextInt(2)) { dropOrb(OrbCrafting.randomOrb(loot), e.pos + Vec2(-0.5f + it, -0.5f)) }
        if (OrbCrafting.trophyExalt(loot, boss = false)) dropOrb(CraftOrb.EXALT, e.pos + Vec2(0.9f, -0.6f))
        dropItem(loot.rollBase(lvl + 2), e.pos + Vec2(-0.7f, 0.5f))
        dropItem(loot.roll(itemLevel = lvl + 2, minRarity = Rarity.MAGIC, magicFind = 15 + mf), e.pos + Vec2(0.7f, 0.5f))
        if (random.nextFloat() < RARE_SET_CHANCE) dropItem(loot.rollSetItem(lvl + 2), e.pos + Vec2(0f, 0.9f))
        events += GameEvent.ChampionSlain(e.displayName)
      }
      MonsterRank.NORMAL -> Unit
    }
  }

  private fun dropOrb(orb: CraftOrb, at: Vec2) {
    drops += LootDrop(nextDropId++, at, null, orb = orb)
  }

  private fun dropItem(item: Item, at: Vec2) {
    drops += LootDrop(nextDropId++, at, item)
  }

  private fun dropGold(amount: Int, at: Vec2) {
    val gold = if (blessing == ShrineKind.FORTUNE) amount * 2 else amount
    drops += LootDrop(nextDropId++, at, null, gold = gold)
  }

  private fun dropShards(amount: Int, at: Vec2) {
    drops += LootDrop(nextDropId++, at, null, shards = amount)
  }

  /** How close gold, shards and orbs must be to be picked up (Swift Scavenger widens it). */
  fun currencyPickupRadius(): Float =
    GOLD_PICKUP_RADIUS * (if (hero.has(Keystone.SWIFT_SCAVENGER)) Keystone.SCAVENGER_PICKUP else 1f)

  /** Gold, Forge Shards and Crafting Orbs are picked up just by walking over them. */
  private fun pickUpCurrency() {
    val reach = currencyPickupRadius()
    val near = drops.filter { it.item == null && it.age > 0.3f && it.pos.dist(pos) < reach }
    for (d in near) {
      drops.remove(d)
      var next = hero.copy(gold = hero.gold + d.gold, forgeShards = hero.forgeShards + d.shards)
      if (d.orb != null) next = next.copy(orbs = next.orbs.add(d.orb))
      setHero(next)
      if (d.gold > 0) float("+${d.gold} gold", d.pos, FloatKind.GOLD)
      if (d.shards > 0) float("+${d.shards} shards", d.pos + Vec2(0f, -0.4f), FloatKind.SHARDS)
      if (d.orb != null) float("+${d.orb.displayName}", d.pos + Vec2(0f, -0.7f), FloatKind.ORB, 1.3f)
    }
  }

  private fun float(text: String, at: Vec2, kind: FloatKind, duration: Float = 0.9f) {
    val jitter = Vec2((random.nextFloat() - 0.5f) * 0.5f, 0f)
    floats += FloatingText(text, at + jitter, kind, duration)
    if (floats.size > MAX_FLOATS) floats.removeAt(0)
  }

  // =====================================================================================
  // Creature AI
  // =====================================================================================

  private fun heroTargetable(): Boolean = !heroDead && !zone.safe

  private fun updateEnemy(e: Enemy, dt: Float) {
    if (!e.alive) {
      e.respawnTimer -= dt
      if (e.respawnTimer <= 0f && e.home.dist(pos) > 14f) {
        e.reset()
        rollChampions(listOf(e))
      }
      return
    }
    if (e.stunTimer > 0f) {
      e.stunTimer -= dt
      return
    }
    val slow = if (e.slowTimer > 0f) 0.5f else 1f
    e.slowTimer = (e.slowTimer - dt).coerceAtLeast(0f)
    val speed = e.type.speed * slow * (if (e.enraged) 1.2f else 1f) * e.speedMultiplier
    val toHero = pos - e.pos
    val dist = toHero.length
    val leash = if (e.type.isBoss) 11f else 13f

    when (e.state) {
      AiState.IDLE -> {
        // Gargoyles and brass automatons stand still until something wakes them.
        if (e.type != EnemyType.STONE_GARGOYLE && e.type != EnemyType.BRASS_AUTOMATON) {
          e.wanderTimer -= dt
          if (e.wanderTimer <= 0f) {
            e.wanderTimer = 2f + random.nextFloat() * 3f
            e.wanderTarget = e.home + Vec2((random.nextFloat() - 0.5f) * 3f, (random.nextFloat() - 0.5f) * 3f)
          }
          val d = e.wanderTarget - e.pos
          if (d.length > 0.2f) {
            e.pos += d.normalized() * (speed * 0.35f * dt)
            e.facing = d.angle
          }
        }
        if (heroTargetable() && dist < e.type.aggroRange && world.lineOfSight(e.pos, pos)) e.state = AiState.CHASE
      }
      AiState.CHASE -> {
        if (!heroTargetable() || e.pos.dist(e.home) > leash || world.zoneAt(e.pos) != zone) {
          e.state = AiState.RETURN
          e.returnTimer = 0f
          return
        }
        e.facing = toHero.angle
        e.attackTimer -= dt
        championPowers(e, dt, dist)
        if (e.type.isBoss) {
          e.specialTimer -= dt
          if (e.specialTimer <= 0f && dist < 9f) {
            startWindup(e, bossSpecial(e, dist))
            e.specialTimer = if (e.enraged) 3.8f else 5.5f
            return
          }
        }
        val reach = e.type.attackRange + HERO_RADIUS
        if (dist <= reach) {
          if (e.type.ranged && dist < 3.5f) {
            e.pos -= toHero.normalized() * (speed * 0.8f * dt) // keep its distance
          }
          if (e.attackTimer <= 0f) startWindup(e, basicAttack(e.type))
        } else {
          e.pos += toHero.normalized() * (speed * dt)
        }
      }
      AiState.WINDUP -> {
        e.windupTimer -= dt
        if (e.windupTimer <= 0f) resolveAttack(e)
      }
      AiState.LUNGING -> {
        val step = minOf(LUNGE_SPEED * dt, e.lungeLeft)
        e.pos += e.lungeDir * step
        e.lungeLeft -= step
        if (!e.lungeHit && e.pos.dist(pos) < e.type.radius + HERO_RADIUS + 0.3f) {
          e.lungeHit = true
          hurtHero(e.damage * 1.8f, e)
        }
        if (e.lungeLeft <= 0f) e.state = AiState.CHASE
      }
      AiState.RETURN -> {
        val d = e.home - e.pos
        e.returnTimer += dt
        e.hp = (e.hp + e.maxHp * 0.4f * dt).coerceAtMost(e.maxHp)
        if (d.length < 0.4f) {
          e.state = AiState.IDLE
        } else if (e.returnTimer > RETURN_GIVE_UP) {
          e.reset() // stuck behind a wall or pillar: snap home rather than grind against it
          return
        } else {
          e.pos += d.normalized() * (speed * 1.3f * dt)
          e.facing = d.angle
        }
        if (heroTargetable() && dist < e.type.aggroRange * 0.6f && e.pos.dist(e.home) < leash * 0.5f && world.lineOfSight(e.pos, pos)) {
          e.state = AiState.CHASE
        }
      }
      AiState.DEAD -> Unit
    }
    // Creatures never set foot in Oakhaven Watch.
    e.pos = world.pushOutOfHub(world.resolve(e.pos, e.type.radius), e.type.radius)
  }

  /** Molten champions leave burning footprints; Arcane ones loose slow, pulsing orbs at the hero. */
  private fun championPowers(e: Enemy, dt: Float, dist: Float) {
    if (e.has(MonsterMod.MOLTEN)) {
      e.trailTimer -= dt
      if (e.trailTimer <= 0f) {
        e.trailTimer = Champions.TRAIL_INTERVAL
        hazards += Hazard(HazardKind.FLAME_TRAIL, e.pos, Champions.TRAIL_RADIUS, Champions.TRAIL_SECONDS, e.damage * 0.6f, e.level)
      }
    }
    if (e.has(MonsterMod.ARCANE)) {
      e.orbTimer -= dt
      if (e.orbTimer <= 0f && dist < 9f && world.lineOfSight(e.pos, pos)) {
        e.orbTimer = Champions.ORB_INTERVAL
        hazards += Hazard(HazardKind.ARCANE_ORB, e.pos + (pos - e.pos).normalized() * 0.6f, Champions.ORB_RADIUS, Champions.ORB_SECONDS, e.damage * 0.6f, e.level)
      }
    }
    if (hazards.size > MAX_HAZARDS) hazards.subList(0, hazards.size - MAX_HAZARDS).clear()
  }

  private fun updateHazards(dt: Float) {
    for (h in hazards) {
      h.timeLeft -= dt
      when (h.kind) {
        HazardKind.FLAME_TRAIL, HazardKind.SLAG_POOL -> {
          h.tick -= dt
          if (h.tick <= 0f && !heroDead && h.pos.dist(pos) < h.radius + HERO_RADIUS) {
            h.tick = HAZARD_TICK
            hurtHero(h.damage * HAZARD_TICK, null, h.level)
          }
        }
        HazardKind.MOLTEN_NOVA -> if (h.timeLeft <= 0f) {
          effects += Fx(FxKind.BOSS_SLAM, h.pos, 0f, h.radius, 0.45f)
          if (!heroDead && h.pos.dist(pos) <= h.radius + HERO_RADIUS) hurtHero(h.damage, null, h.level)
        }
        HazardKind.ARCANE_ORB -> {
          if (!heroDead) h.pos = h.pos + (pos - h.pos).normalized() * (Champions.ORB_SPEED * dt)
          h.tick -= dt
          if (h.tick <= 0f) {
            h.tick = Champions.ORB_PULSE
            if (!heroDead && h.pos.dist(pos) <= h.radius + HERO_RADIUS) hurtHero(h.damage, null, h.level)
          }
        }
      }
    }
    hazards.removeAll { it.timeLeft <= 0f }
  }

  private fun basicAttack(type: EnemyType): AttackKind = when (type) {
    EnemyType.BRIAR_TOAD -> AttackKind.SPIT
    EnemyType.BRIAR_BOAR -> AttackKind.GORE
    EnemyType.ABBEY_RAT_KNIGHT -> AttackKind.SLASH
    EnemyType.CANDLE_WRAITH -> AttackKind.WISP
    EnemyType.STONE_GARGOYLE, EnemyType.BRASS_AUTOMATON -> AttackKind.STONE_SWIPE
    EnemyType.CINDER_ELEMENTAL, EnemyType.OWL_MAGUS -> AttackKind.WISP
    EnemyType.HEDGE_KNIGHT, EnemyType.FOREMAN_IRONWHISKER, EnemyType.INQUISITOR_VANE -> AttackKind.SLASH
    EnemyType.DREAD_BADGER -> AttackKind.GORE
    else -> AttackKind.BITE
  }

  /** Grimfang slams up close and lunges from range; the Abbot novas up close and shadow-slams from range. */
  private fun bossSpecial(e: Enemy, dist: Float): AttackKind = when (e.type) {
    EnemyType.ABBOT_HOLLOWBONE -> if (dist < Enemy.BONE_NOVA_RADIUS - 0.6f) AttackKind.BONE_NOVA else AttackKind.SHADOW_SLAM
    EnemyType.FOREMAN_IRONWHISKER -> if (dist < Enemy.STEAM_VENT_RADIUS - 0.4f) AttackKind.STEAM_VENT else AttackKind.SLAG_BARRAGE
    EnemyType.INQUISITOR_VANE -> if (dist < Enemy.RADIANT_NOVA_RADIUS - 0.6f) AttackKind.RADIANT_NOVA else AttackKind.JUDGEMENT
    else -> if (dist < Enemy.BOSS_SLAM_RADIUS + 0.4f) AttackKind.BLIGHT_SLAM else AttackKind.LUNGE
  }

  private fun startWindup(e: Enemy, kind: AttackKind) {
    e.pendingAttack = kind
    e.pendingTarget = pos
    e.facing = (pos - e.pos).angle
    e.state = AiState.WINDUP
    e.windupTimer = e.windupTotal()
  }

  private fun resolveAttack(e: Enemy) {
    val kind = e.pendingAttack
    e.pendingAttack = null
    e.state = AiState.CHASE
    e.attackTimer = e.type.attackCooldown * (if (e.enraged) 0.75f else 1f) * e.cooldownMultiplier
    val dmg = e.damage
    when (kind) {
      AttackKind.BITE, AttackKind.SLASH -> if (e.pos.dist(pos) <= e.type.attackRange + HERO_RADIUS + 0.35f) hurtHero(dmg, e)
      AttackKind.SPIT, AttackKind.WISP -> {
        val dir = (pos - e.pos).normalized()
        val speed = if (kind == AttackKind.WISP) WISP_SPEED else SPIT_SPEED
        projectiles += Projectile(e.pos + dir * 0.5f, dir * speed, 9f, 0.25f, dmg, fromHero = false, source = e)
      }
      AttackKind.GORE -> if (CombatEngine.inArc(e.pos, e.facing, pos, Enemy.BOAR_GORE_RADIUS, 2.2f, HERO_RADIUS)) hurtHero(dmg, e)
      AttackKind.STONE_SWIPE -> {
        effects += Fx(FxKind.BOSS_SLAM, e.pos + Vec2.fromAngle(e.facing, 1.2f), 0f, 1.2f, 0.35f)
        if (CombatEngine.inArc(e.pos, e.facing, pos, Enemy.GARGOYLE_SWIPE_RADIUS, Enemy.GARGOYLE_SWIPE_ARC, HERO_RADIUS)) hurtHero(dmg, e)
      }
      AttackKind.BLIGHT_SLAM -> {
        effects += Fx(FxKind.BOSS_SLAM, e.pos, 0f, Enemy.BOSS_SLAM_RADIUS, 0.5f)
        if (e.pos.dist(pos) <= Enemy.BOSS_SLAM_RADIUS + HERO_RADIUS) hurtHero(slam(e, kind), e)
      }
      AttackKind.LUNGE -> {
        e.state = AiState.LUNGING
        e.lungeDir = (e.pendingTarget - e.pos).normalized().let { if (it == Vec2.ZERO) Vec2(-1f, 0f) else it }
        e.lungeLeft = Enemy.BOSS_LUNGE_LENGTH
        e.lungeHit = false
      }
      AttackKind.BONE_NOVA -> {
        effects += Fx(FxKind.BONE_NOVA, e.pos, 0f, Enemy.BONE_NOVA_RADIUS, 0.55f)
        if (e.pos.dist(pos) <= Enemy.BONE_NOVA_RADIUS + HERO_RADIUS) hurtHero(slam(e, kind), e)
        for (i in 0 until Enemy.BONE_SHARDS) {
          val dir = Vec2.fromAngle(i * 2f * PI.toFloat() / Enemy.BONE_SHARDS + e.animTime)
          projectiles += Projectile(e.pos + dir * Enemy.BONE_NOVA_RADIUS, dir * BONE_SHARD_SPEED, 7f, 0.22f, dmg * 0.8f, fromHero = false, source = e)
        }
      }
      AttackKind.SHADOW_SLAM -> {
        effects += Fx(FxKind.SHADOW_SLAM, e.pendingTarget, 0f, Enemy.SHADOW_SLAM_RADIUS, 0.5f)
        if (e.pendingTarget.dist(pos) <= Enemy.SHADOW_SLAM_RADIUS + HERO_RADIUS) hurtHero(slam(e, kind), e)
      }
      AttackKind.STEAM_VENT -> {
        effects += Fx(FxKind.STEAM, e.pos, 0f, Enemy.STEAM_VENT_RADIUS, 0.6f)
        if (e.pos.dist(pos) <= Enemy.STEAM_VENT_RADIUS + HERO_RADIUS) hurtHero(slam(e, kind), e)
      }
      AttackKind.SLAG_BARRAGE -> {
        effects += Fx(FxKind.BOSS_SLAM, e.pendingTarget, 0f, Enemy.SLAG_RADIUS, 0.45f)
        if (e.pendingTarget.dist(pos) <= Enemy.SLAG_RADIUS + HERO_RADIUS) hurtHero(slam(e, kind), e)
        hazards += Hazard(HazardKind.SLAG_POOL, e.pendingTarget, Enemy.SLAG_RADIUS * 0.7f, Enemy.SLAG_POOL_SECONDS, dmg * 0.7f, e.level)
      }
      AttackKind.RADIANT_NOVA -> {
        effects += Fx(FxKind.JUDGEMENT, e.pos, 0f, Enemy.RADIANT_NOVA_RADIUS, 0.55f)
        if (e.pos.dist(pos) <= Enemy.RADIANT_NOVA_RADIUS + HERO_RADIUS) hurtHero(slam(e, kind), e)
        for (i in 0 until Enemy.BONE_SHARDS) {
          val dir = Vec2.fromAngle(i * 2f * PI.toFloat() / Enemy.BONE_SHARDS + e.animTime)
          projectiles += Projectile(e.pos + dir * Enemy.RADIANT_NOVA_RADIUS, dir * BONE_SHARD_SPEED, 7f, 0.22f, dmg * 0.8f, fromHero = false, source = e)
        }
      }
      AttackKind.JUDGEMENT -> {
        effects += Fx(FxKind.JUDGEMENT, e.pendingTarget, 0f, Enemy.JUDGEMENT_RADIUS, 0.5f)
        if (e.pendingTarget.dist(pos) <= Enemy.JUDGEMENT_RADIUS + HERO_RADIUS) hurtHero(slam(e, kind), e)
      }
      null -> Unit
    }
  }

  /** Session 5: a boss's telegraphed slam / nova ring lands for a share of an on-level hero's Max HP. */
  private fun slam(e: Enemy, kind: AttackKind): Float = CombatEngine.bossSlamHit(kind, e.level)

  private fun separateEnemies() {
    val live = enemies.filter { it.alive }
    for (i in live.indices) for (j in i + 1 until live.size) {
      val a = live[i]
      val b = live[j]
      val d = b.pos - a.pos
      val min = a.type.radius + b.type.radius
      val len = d.length
      if (len in 1e-4f..min) {
        val push = d.normalized() * ((min - len) / 2f)
        a.pos = world.resolve(a.pos - push, a.type.radius)
        b.pos = world.resolve(b.pos + push, b.type.radius)
      }
    }
    // Enemies don't stand inside the hero either.
    for (e in live) {
      val d = e.pos - pos
      val min = e.type.radius + HERO_RADIUS
      if (d.length in 1e-4f..min && e.state != AiState.LUNGING) e.pos = world.resolve(pos + d.normalized() * min, e.type.radius)
    }
  }

  private fun updateProjectiles(dt: Float) {
    for (p in projectiles) {
      val step = p.vel * dt
      p.pos += step
      p.range -= step.length
      if (p.range <= 0f) p.dead = true
      if (world.blocksProjectile(p.pos)) p.dead = true
      if (p.fromHero) {
        for (b in world.breakables) if (!b.broken && b.pos.dist(p.pos) <= Breakable.RADIUS + p.radius) breakOpen(b)
        for (e in enemies) {
          if (!e.alive || e.id in p.hitIds) continue
          if (e.pos.dist(p.pos) <= e.type.radius + p.radius) {
            p.hitIds += e.id
            damageEnemy(e, Hit(p.damage, p.crit), lifeOnHit = true)
          }
        }
      } else if (!heroDead && pos.dist(p.pos) <= HERO_RADIUS + p.radius) {
        p.dead = true
        hurtHero(p.damage, p.source)
      }
    }
    projectiles.removeAll { it.dead }
  }

  private fun updateHexFields(dt: Float) {
    for (h in hexFields) {
      h.timeLeft -= dt
      h.tickTimer -= dt
      val tick = h.tickTimer <= 0f
      if (tick) h.tickTimer = HEX_TICK
      for (e in enemies) {
        if (!e.alive || e.pos.dist(h.pos) > h.radius + e.type.radius) continue
        e.slowTimer = 0.3f
        if (tick) damageEnemy(e, Hit(h.tickDamage, false), lifeOnHit = false)
      }
    }
    hexFields.removeAll { it.timeLeft <= 0f }
  }

  companion object {
    const val HERO_RADIUS = 0.4f
    const val CLEAVE_RADIUS = 2.1f
    val CLEAVE_ARC = (PI * 0.8).toFloat()
    const val SLAM_RADIUS = 2.8f
    const val SLAM_STUN = 1.5f
    const val AEGIS_DURATION = 6f
    const val DASH_DISTANCE = 4.5f
    const val DASH_SPEED = 22f
    const val BOLT_SPEED = 14f
    const val BOLT_RANGE = 10f
    const val HEX_CAST_RANGE = 8f
    const val HEX_RADIUS = 2.3f
    const val HEX_DURATION = 4f
    const val HEX_TICK = 0.5f
    const val SIPHON_RADIUS = 3.4f
    const val SIPHON_HEAL = 0.35f
    const val BLINK_DISTANCE = 5f
    // Teddy Bear Guardian
    const val BASH_RADIUS = 1.9f
    val BASH_ARC = (PI * 0.62).toFloat()
    const val BASH_KNOCKBACK = 0.6f
    const val CYCLONE_DURATION = 3f
    const val CYCLONE_TICK = 0.35f
    const val CYCLONE_RADIUS = 2.0f
    const val STITCH_HEAL = 0.25f
    const val STITCH_SHIELD = 0.30f
    const val STITCH_DURATION = 6f
    const val LEAP_DISTANCE = 5f
    const val LEAP_SPEED = 13f
    const val FLOP_RADIUS = 2.2f
    const val FLOP_STUN = 0.8f
    // Creatures
    const val SPIT_SPEED = 7.5f
    const val WISP_SPEED = 6.5f
    const val BONE_SHARD_SPEED = 6.5f
    const val LUNGE_SPEED = 16f
    const val RETURN_GIVE_UP = 6f
    // Pickups, NPCs, respawns
    const val PICKUP_RADIUS = 1.6f
    const val GOLD_PICKUP_RADIUS = 1.1f
    const val TALK_RADIUS = 2.4f
    const val CAMPFIRE_RADIUS = 3.5f
    const val RESPAWN_DELAY = 3f
    const val ENEMY_RESPAWN = 60f
    const val BOSS_RESPAWN = 180f
    const val ZONE_ITEM_LEVEL = 2
    const val BOSS_ITEM_LEVEL = 6
    const val CRYPT_SHARD_CHANCE = 0.3f
    const val MAX_FLOATS = 40
    const val MAX_HAZARDS = 60
    const val HAZARD_TICK = 0.5f
    const val ATTUNE_RADIUS = 3.0f
    // Session 3 drop odds
    const val ORB_CHANCE = 0.04f
    const val CRYPT_ORB_CHANCE = 0.07f
    const val SET_CHANCE = 0.008f
    const val MAGIC_ORB_CHANCE = 0.35f
    const val MAGIC_BASE_CHANCE = 0.25f
    const val MAGIC_SET_CHANCE = 0.03f
    const val RARE_SET_CHANCE = 0.10f
    const val BOSS_SET_CHANCE = 0.2f
    // Session 4
    const val DANGER_RADIUS = 13f
    const val BREAKABLE_GOLD_CHANCE = 0.65f
    const val BREAKABLE_ORB_CHANCE = 0.06f
    const val BREAKABLE_ITEM_CHANCE = 0.1f
    /** Slag pool burn, raw damage per second. */
    const val SLAG_DAMAGE = 36f

    /**
     * Item level of a normal creature's drop: Briar creatures 2–4 (as before); everywhere deeper,
     * from one below the creature's level to two above (the Abbey drops iLvl 8–15, the Foundry
     * 13–20, the Highroad 18–25).
     */
    fun lootLevel(type: EnemyType, random: Random): Int = when (type.zone) {
      Zone.BRIAR_HOLLOW -> ZONE_ITEM_LEVEL + random.nextInt(3)
      else -> type.level - 1 + random.nextInt(4)
    }
  }
}
