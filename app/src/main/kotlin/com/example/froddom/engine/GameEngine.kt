package com.example.froddom.engine

import com.example.froddom.domain.Flask
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.QuestState
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.Skill
import com.example.froddom.domain.SkillSlot
import com.example.froddom.domain.Slot
import com.example.froddom.domain.Stats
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
  data object BossSlain : GameEvent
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
 * Persistent progress lives in [hero] (a [HeroState]); everything else is per-session.
 */
class GameEngine(initial: HeroState, val world: World = World(), seed: Long = 1L) {
  private val random = Random(seed)
  private val loot = LootGenerator(random, initial.nextItemId)

  var hero: HeroState = initial
    private set
  var stats: Stats = initial.stats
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
  private var invulnTimer = 0f
  private var sinceHurt = 10f
  private var manaToastCooldown = 0f

  // ---- World contents ----
  val enemies: List<Enemy> = world.spawns.mapIndexed { i, s -> Enemy(i, s.type, s.pos) }
  val projectiles = mutableListOf<Projectile>()
  val hexFields = mutableListOf<HexField>()
  val effects = mutableListOf<Fx>()
  val floats = mutableListOf<FloatingText>()
  val drops = mutableListOf<LootDrop>()
  var shopStock: List<Item> = emptyList()
    private set
  var zone: Zone = world.zoneAt(pos)
    private set
  val events = ArrayDeque<GameEvent>()

  /** True when [hero] changed since the last [markSaved]. */
  var dirty = false
    private set
  private var nextDropId = 1

  init {
    restockShop()
  }

  val boss: Enemy get() = enemies.first { it.type.isBoss }

  fun cooldownFraction(slot: SkillSlot): Float = (cooldowns[slot.ordinal] / cooldownTotals[slot.ordinal]).coerceIn(0f, 1f)

  fun markSaved() { dirty = false }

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
    manaToastCooldown -= dt
    sinceHurt += dt

    moveHero(dt, move)
    regen(dt)
    if (attackHeld) useSkill(SkillSlot.ATTACK)

    for (e in enemies) updateEnemy(e, dt)
    separateEnemies()
    updateProjectiles(dt)
    updateHexFields(dt)
    pickUpGold()
  }

  private fun moveHero(dt: Float, move: Vec2) {
    val m = if (move.length > 1f) move.normalized() else move
    if (dashTimer > 0f) {
      dashTimer -= dt
      pos += dashDir * (DASH_SPEED * dt)
      walking = true
    } else {
      walking = m.length > 0.1f
      if (walking) {
        pos += m * (CombatEngine.moveSpeed(hero.heroClass.moveSpeed, stats.moveSpeedPct) * dt)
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
    if (mana < skill.manaCost) {
      if (manaToastCooldown <= 0f) {
        float("No mana!", pos, FloatKind.INFO)
        manaToastCooldown = 1f
      }
      return false
    }
    mana -= skill.manaCost
    val cd = when (slot) {
      SkillSlot.ATTACK -> CombatEngine.attackInterval(
        skill.cooldown, if (hero.heroClass.isCaster) stats.castSpeedPct else stats.attackSpeedPct,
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

  private fun perform(skill: Skill) {
    val base = hero.heroClass.baseDamage
    when (skill) {
      Skill.SUNBEAM_CLEAVE -> {
        aimAt(CLEAVE_RADIUS + 1.2f)
        effects += Fx(FxKind.CLEAVE, pos, facing, CLEAVE_RADIUS, 0.25f)
        for (e in liveEnemies()) {
          if (CombatEngine.inArc(pos, facing, e.pos, CLEAVE_RADIUS, CLEAVE_ARC, e.type.radius)) {
            damageEnemy(e, CombatEngine.heroHit(stats, hero.heroClass, base, 1f, random), lifeOnHit = true)
          }
        }
      }
      Skill.CONSECRATED_SLAM -> {
        effects += Fx(FxKind.SLAM, pos, 0f, SLAM_RADIUS, 0.45f)
        for (e in liveEnemies()) {
          if (e.pos.dist(pos) <= SLAM_RADIUS + e.type.radius) {
            damageEnemy(e, CombatEngine.heroHit(stats, hero.heroClass, base, 1.6f, random), lifeOnHit = true)
            if (e.alive) stun(e, if (e.type.isBoss) 0.6f else SLAM_STUN)
          }
        }
      }
      Skill.AEGIS_OF_PURR -> {
        aegisTimer = AEGIS_DURATION
        float("Aegis!", pos, FloatKind.INFO)
      }
      Skill.PAW_STEP_DASH -> {
        dashDir = Vec2.fromAngle(facing)
        dashTimer = DASH_DISTANCE / DASH_SPEED
        invulnTimer = dashTimer + 0.1f
        effects += Fx(FxKind.DASH, pos, facing, 1f, 0.3f)
      }
      Skill.VOID_BOLT -> {
        aimAt(BOLT_RANGE)
        val hit = CombatEngine.heroHit(stats, hero.heroClass, base, 1f, random)
        projectiles += Projectile(
          pos + Vec2.fromAngle(facing, 0.5f), Vec2.fromAngle(facing, BOLT_SPEED), BOLT_RANGE, 0.3f,
          hit.amount, fromHero = true, crit = hit.crit,
        )
      }
      Skill.BRAMBLE_HEX -> {
        val target = aimAt(HEX_CAST_RANGE)
        val at = target?.pos ?: (pos + Vec2.fromAngle(facing, 3.5f))
        val tick = CombatEngine.heroHit(stats, hero.heroClass, base, 0.4f, random).amount
        hexFields += HexField(at, HEX_RADIUS, HEX_DURATION, tick)
      }
      Skill.SOUL_SIPHON -> {
        effects += Fx(FxKind.NOVA, pos, 0f, SIPHON_RADIUS, 0.5f)
        var drained = 0f
        for (e in liveEnemies()) {
          if (e.pos.dist(pos) <= SIPHON_RADIUS + e.type.radius) {
            val hit = CombatEngine.heroHit(stats, hero.heroClass, base, 1.3f, random)
            drained += minOf(hit.amount, e.hp)
            damageEnemy(e, hit, lifeOnHit = true)
          }
        }
        if (drained > 0f) healHero(drained * SIPHON_HEAL)
      }
      Skill.BURROW_BLINK -> {
        effects += Fx(FxKind.BLINK, pos, facing, 1f, 0.4f)
        pos = world.resolve(pos + Vec2.fromAngle(facing, BLINK_DISTANCE), HERO_RADIUS)
        invulnTimer = 0.25f
        effects += Fx(FxKind.BLINK, pos, facing, 1f, 0.4f)
      }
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
    val npc = world.npcs.filter { it.pos.dist(pos) < TALK_RADIUS }.minByOrNull { it.pos.dist(pos) }
    return npc?.let { Interaction.WithNpc(it) }
  }

  fun interact() {
    when (val i = interaction()) {
      is Interaction.PickUp -> pickUp(i.drop)
      is Interaction.WithNpc -> when (i.npc.kind) {
        NpcKind.CAMPFIRE -> rest()
        else -> events += GameEvent.OpenNpc(i.npc.kind)
      }
      null -> Unit
    }
  }

  private fun pickUp(drop: LootDrop) {
    val item = drop.item ?: return
    val next = hero.addToBag(item)
    if (next == null) {
      events += GameEvent.Toast("Your bag is full: sell or drop something first.")
      return
    }
    drops.remove(drop)
    setHero(next)
    events += GameEvent.LootPicked(item)
  }

  /** Campfire rest: full heal, flask refill, the Hollow repopulates and the Quartermaster restocks. */
  fun rest() {
    hp = stats.maxHp.toFloat()
    mana = stats.maxMana.toFloat()
    setHero(hero.copy(flask = hero.flask.refill()))
    enemies.forEach { it.reset() }
    projectiles.clear()
    hexFields.clear()
    restockShop()
    effects += Fx(FxKind.HEAL, pos, 0f, 1.5f, 0.8f)
    events += GameEvent.Toast("You rest by the fire. Wounds mended, flask refilled; the Briar Hollow stirs again.")
  }

  // ---- Menu actions (called from the drawers) ----

  fun acceptQuest() = setHero(hero.copy(quest = hero.quest.accept()))

  fun turnInQuest(): Item? {
    if (hero.quest.stage != com.example.froddom.domain.QuestStage.READY_TO_TURN_IN) return null
    val reward = loot.roll(itemLevel = hero.level + 1, minRarity = Rarity.RARE, slot = Slot.AMULET)
    var next = hero.copy(quest = hero.quest.turnIn(), gold = hero.gold + QuestState.REWARD_GOLD)
    next = next.addToBag(reward) ?: next.also { dropItem(reward, pos) }
    setHero(next)
    gainXp(QuestState.REWARD_XP)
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

  /** Enemy damage to the hero: dodge while dashing, armour, then the Aegis cut and reflect. */
  fun hurtHero(raw: Float, source: Enemy?) {
    if (heroDead) return
    if (invulnTimer > 0f) {
      float("Dodge", pos, FloatKind.INFO)
      return
    }
    var dmg = CombatEngine.mitigate(raw, stats.armour)
    if (aegisTimer > 0f) {
      dmg *= CombatEngine.AEGIS_DAMAGE_TAKEN
      if (source != null && source.alive) {
        damageEnemy(source, Hit(raw * CombatEngine.AEGIS_REFLECT, false), lifeOnHit = false)
      }
    }
    hp -= dmg
    sinceHurt = 0f
    float("-${dmg.roundToInt().coerceAtLeast(1)}", pos + Vec2(0f, -0.5f), FloatKind.HURT)
    if (hp <= 0f) {
      hp = 0f
      deadTimer = RESPAWN_DELAY
      projectiles.clear()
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
    hexFields.clear()
    zone = world.zoneAt(pos)
    events += GameEvent.ZoneEntered(zone)
  }

  // =====================================================================================
  // Damage to enemies
  // =====================================================================================

  private fun liveEnemies() = enemies.filter { it.alive }

  fun nearestEnemy(range: Float): Enemy? =
    enemies.filter { it.alive && it.pos.dist(pos) <= range + it.type.radius }.minByOrNull { it.pos.dist(pos) }

  private fun stun(e: Enemy, seconds: Float) {
    e.stunTimer = maxOf(e.stunTimer, seconds)
    if (e.state == AiState.WINDUP || e.state == AiState.LUNGING) {
      e.state = AiState.CHASE
      e.pendingAttack = null
    }
  }

  fun damageEnemy(e: Enemy, hit: Hit, lifeOnHit: Boolean) {
    if (!e.alive) return
    e.hp -= hit.amount
    e.hitFlash = 0.12f
    if (e.state == AiState.IDLE) e.state = AiState.CHASE
    val label = hit.amount.roundToInt().coerceAtLeast(1).toString()
    float(if (hit.crit) "$label!" else label, e.pos + Vec2(0f, -0.7f), if (hit.crit) FloatKind.CRIT else FloatKind.DAMAGE)
    if (lifeOnHit && stats.lifeOnHit > 0) hp = (hp + stats.lifeOnHit).coerceAtMost(stats.maxHp.toFloat())
    if (e.hp <= 0f) kill(e)
  }

  private fun kill(e: Enemy) {
    e.hp = 0f
    e.state = AiState.DEAD
    e.pendingAttack = null
    e.respawnTimer = if (e.type.isBoss) BOSS_RESPAWN else ENEMY_RESPAWN
    effects += Fx(FxKind.DEATH_PUFF, e.pos, 0f, e.type.radius * 2f, 0.5f)
    float("+${e.type.xp} XP", e.pos + Vec2(0f, -1.2f), FloatKind.XP, 1.3f)
    var next = hero.copy(flask = hero.flask.onKill(boss = e.type.isBoss))
    next = next.copy(quest = if (e.type.isBoss) next.quest.onGrimfangSlain() else next.quest.onBriarKill())
    setHero(next)
    gainXp(e.type.xp)

    if (e.type.isBoss) {
      dropItem(loot.roll(itemLevel = BOSS_ITEM_LEVEL, minRarity = Rarity.RARE, magicFind = 10), e.pos + Vec2(-0.6f, 0.2f))
      dropItem(loot.roll(itemLevel = BOSS_ITEM_LEVEL, minRarity = Rarity.MAGIC), e.pos + Vec2(0.6f, 0.3f))
      dropGold(60 + random.nextInt(50), e.pos + Vec2(0f, 0.8f))
      events += GameEvent.BossSlain
    } else {
      if (random.nextFloat() < e.type.lootChance) {
        dropItem(loot.roll(itemLevel = ZONE_ITEM_LEVEL + random.nextInt(3)), e.pos)
      }
      if (random.nextFloat() < 0.5f) dropGold(2 + random.nextInt(8), e.pos + Vec2(0.4f, 0.3f))
    }
  }

  private fun dropItem(item: Item, at: Vec2) {
    drops += LootDrop(nextDropId++, at, item)
  }

  private fun dropGold(amount: Int, at: Vec2) {
    drops += LootDrop(nextDropId++, at, null, amount)
  }

  private fun pickUpGold() {
    val near = drops.filter { it.item == null && it.age > 0.3f && it.pos.dist(pos) < GOLD_PICKUP_RADIUS }
    for (d in near) {
      drops.remove(d)
      setHero(hero.copy(gold = hero.gold + d.gold))
      float("+${d.gold} gold", d.pos, FloatKind.GOLD)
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

  private fun heroTargetable(): Boolean = !heroDead && pos.x > world.hub.right + 0.6f

  private fun updateEnemy(e: Enemy, dt: Float) {
    if (!e.alive) {
      e.respawnTimer -= dt
      if (e.respawnTimer <= 0f && e.home.dist(pos) > 14f) e.reset()
      return
    }
    if (e.stunTimer > 0f) {
      e.stunTimer -= dt
      return
    }
    val slow = if (e.slowTimer > 0f) 0.5f else 1f
    e.slowTimer = (e.slowTimer - dt).coerceAtLeast(0f)
    val speed = e.type.speed * slow * (if (e.enraged) 1.2f else 1f)
    val toHero = pos - e.pos
    val dist = toHero.length
    val leash = if (e.type.isBoss) 11f else 13f

    when (e.state) {
      AiState.IDLE -> {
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
        if (heroTargetable() && dist < e.type.aggroRange) e.state = AiState.CHASE
      }
      AiState.CHASE -> {
        if (!heroTargetable() || e.pos.dist(e.home) > leash) {
          e.state = AiState.RETURN
          return
        }
        e.facing = toHero.angle
        e.attackTimer -= dt
        if (e.type.isBoss) {
          e.specialTimer -= dt
          if (e.specialTimer <= 0f && dist < 9f) {
            startWindup(e, if (dist < Enemy.BOSS_SLAM_RADIUS + 0.4f) AttackKind.BLIGHT_SLAM else AttackKind.LUNGE)
            e.specialTimer = if (e.enraged) 3.8f else 5.5f
            return
          }
        }
        val reach = e.type.attackRange + HERO_RADIUS
        if (dist <= reach) {
          if (e.type == EnemyType.BRIAR_TOAD && dist < 3.5f) {
            e.pos -= toHero.normalized() * (speed * 0.8f * dt) // keep its distance
          }
          if (e.attackTimer <= 0f) {
            startWindup(e, when (e.type) {
              EnemyType.BRIAR_TOAD -> AttackKind.SPIT
              EnemyType.BRIAR_BOAR -> AttackKind.GORE
              else -> AttackKind.BITE
            })
          }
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
          hurtHero(e.type.damage * 1.8f, e)
        }
        if (e.lungeLeft <= 0f) e.state = AiState.CHASE
      }
      AiState.RETURN -> {
        val d = e.home - e.pos
        e.hp = (e.hp + e.type.maxHp * 0.4f * dt).coerceAtMost(e.type.maxHp.toFloat())
        if (d.length < 0.4f) {
          e.state = AiState.IDLE
        } else {
          e.pos += d.normalized() * (speed * 1.3f * dt)
          e.facing = d.angle
        }
        if (heroTargetable() && dist < e.type.aggroRange * 0.6f && e.pos.dist(e.home) < leash * 0.5f) e.state = AiState.CHASE
      }
      AiState.DEAD -> Unit
    }
    // Creatures never set foot in Oakhaven Watch.
    val resolved = world.resolve(e.pos, e.type.radius)
    e.pos = if (resolved.x < world.hub.right + 1.5f) Vec2(world.hub.right + 1.5f, resolved.y) else resolved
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
    e.attackTimer = e.type.attackCooldown * (if (e.enraged) 0.75f else 1f)
    when (kind) {
      AttackKind.BITE -> if (e.pos.dist(pos) <= e.type.attackRange + HERO_RADIUS + 0.35f) hurtHero(e.type.damage.toFloat(), e)
      AttackKind.SPIT -> {
        val dir = (pos - e.pos).normalized()
        projectiles += Projectile(e.pos + dir * 0.5f, dir * SPIT_SPEED, 9f, 0.25f, e.type.damage.toFloat(), fromHero = false, source = e)
      }
      AttackKind.GORE -> if (CombatEngine.inArc(e.pos, e.facing, pos, Enemy.BOAR_GORE_RADIUS, 2.2f, HERO_RADIUS)) hurtHero(e.type.damage.toFloat(), e)
      AttackKind.BLIGHT_SLAM -> {
        effects += Fx(FxKind.BOSS_SLAM, e.pos, 0f, Enemy.BOSS_SLAM_RADIUS, 0.5f)
        if (e.pos.dist(pos) <= Enemy.BOSS_SLAM_RADIUS + HERO_RADIUS) hurtHero(e.type.damage * 2.6f, e)
      }
      AttackKind.LUNGE -> {
        e.state = AiState.LUNGING
        e.lungeDir = (e.pendingTarget - e.pos).normalized().let { if (it == Vec2.ZERO) Vec2(-1f, 0f) else it }
        e.lungeLeft = Enemy.BOSS_LUNGE_LENGTH
        e.lungeHit = false
      }
      null -> Unit
    }
  }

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
        a.pos -= push
        b.pos += push
      }
    }
    // Enemies don't stand inside the hero either.
    for (e in live) {
      val d = e.pos - pos
      val min = e.type.radius + HERO_RADIUS
      if (d.length in 1e-4f..min && e.state != AiState.LUNGING) e.pos = pos + d.normalized() * min
    }
  }

  private fun updateProjectiles(dt: Float) {
    for (p in projectiles) {
      val step = p.vel * dt
      p.pos += step
      p.range -= step.length
      if (p.range <= 0f) p.dead = true
      if (world.obstacles.any { it.kind != ObstacleKind.BUSH && it.pos.dist(p.pos) < it.radius }) p.dead = true
      if (p.fromHero) {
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
    const val SPIT_SPEED = 7.5f
    const val LUNGE_SPEED = 16f
    const val PICKUP_RADIUS = 1.6f
    const val GOLD_PICKUP_RADIUS = 1.1f
    const val TALK_RADIUS = 2.4f
    const val CAMPFIRE_RADIUS = 3.5f
    const val RESPAWN_DELAY = 3f
    const val ENEMY_RESPAWN = 60f
    const val BOSS_RESPAWN = 180f
    const val ZONE_ITEM_LEVEL = 2
    const val BOSS_ITEM_LEVEL = 6
    const val MAX_FLOATS = 40
  }
}
