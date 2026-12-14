package com.example.froddom.engine

import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.Item

/**
 * Every creature. [windup] is the telegraph time before an attack lands; [attackRange] is how close
 * they want to be ([ranged] ones keep their distance and shoot from it). [level] is the creature's
 * area level: it sets the item level of what it drops. [zone] is the quest region a kill counts for
 * (the bosses keep their region's zone even though they now live in their own lairs).
 */
enum class EnemyType(
  val displayName: String,
  val maxHp: Int,
  val damage: Int,
  val speed: Float,
  val radius: Float,
  val aggroRange: Float,
  val attackRange: Float,
  val attackCooldown: Float,
  val windup: Float,
  val xp: Int,
  val lootChance: Float,
  val level: Int,
  val zone: Zone,
  val isBoss: Boolean = false,
  val ranged: Boolean = false,
) {
  BRIAR_RAT("Briar Thornrat", 34, 5, 3.4f, 0.36f, 6.5f, 0.95f, 1.1f, 0.3f, 12, 0.2f, 2, Zone.BRIAR_HOLLOW),
  BRIAR_TOAD("Briar Spittoad", 26, 7, 2.2f, 0.42f, 8.5f, 6.0f, 2.1f, 0.5f, 15, 0.25f, 3, Zone.BRIAR_HOLLOW, ranged = true),
  BRIAR_BOAR("Briar Bristleboar", 100, 15, 2.1f, 0.62f, 5.5f, 1.35f, 2.4f, 0.75f, 32, 0.45f, 4, Zone.BRIAR_HOLLOW),
  GRIMFANG("Grimfang the Blighted Stoat", 700, 11, 2.7f, 0.8f, 9f, 1.5f, 1.3f, 0.4f, 200, 1f, 6, Zone.BRIAR_HOLLOW, isBoss = true),

  ABBEY_RAT_KNIGHT("Abbey Rat-Knight", 175, 16, 3.1f, 0.45f, 7f, 1.1f, 1.25f, 0.4f, 55, 0.3f, 9, Zone.SUNKEN_CRYPTS),
  CANDLE_WRAITH("Candle-Wraith", 120, 18, 2.5f, 0.42f, 9f, 6.5f, 2.0f, 0.55f, 60, 0.3f, 10, Zone.SUNKEN_CRYPTS, ranged = true),
  STONE_GARGOYLE("Stone Gargoyle", 340, 30, 1.9f, 0.65f, 5f, 1.5f, 2.6f, 0.8f, 95, 0.5f, 12, Zone.SUNKEN_CRYPTS),
  ABBOT_HOLLOWBONE("Abbot Hollowbone", 2600, 20, 2.5f, 0.85f, 10f, 1.6f, 1.4f, 0.45f, 900, 1f, 15, Zone.SUNKEN_CRYPTS, isBoss = true),
}

enum class AttackKind { BITE, SPIT, GORE, BLIGHT_SLAM, LUNGE, SLASH, WISP, STONE_SWIPE, BONE_NOVA, SHADOW_SLAM }

enum class AiState { IDLE, CHASE, WINDUP, LUNGING, RETURN, DEAD }

/** A telegraphed attack zone shown on the ground before it lands. */
sealed interface Telegraph {
  val progress: Float
  data class Circle(val center: Vec2, val radius: Float, override val progress: Float) : Telegraph
  data class Line(val from: Vec2, val to: Vec2, val width: Float, override val progress: Float) : Telegraph
  data class Arc(val center: Vec2, val facing: Float, val radius: Float, val arc: Float, override val progress: Float) : Telegraph
}

class Enemy(val id: Int, val type: EnemyType, val home: Vec2) {
  var pos: Vec2 = home
  var hp: Float = type.maxHp.toFloat()
  /** Champion status (Magic pack member or Named Rare), rolled on every (re)spawn. */
  var rank: MonsterRank = MonsterRank.NORMAL
    private set
  var mods: List<MonsterMod> = emptyList()
    private set
  /** A Named Rare's generated title, e.g. "Snotwhisker the Molten". */
  var title: String? = null
    private set
  var trailTimer = 0f
  var orbTimer = 2f
  var state: AiState = AiState.IDLE
  var facing: Float = 0f
  var attackTimer = 0.6f
  var windupTimer = 0f
  var pendingAttack: AttackKind? = null
  var pendingTarget: Vec2 = Vec2.ZERO
  var stunTimer = 0f
  var slowTimer = 0f
  var hitFlash = 0f
  var wanderTarget: Vec2 = home
  var wanderTimer = 0f
  var respawnTimer = 0f
  var specialTimer = 4f
  var specialToggle = false
  var lungeLeft = 0f
  var lungeDir: Vec2 = Vec2.ZERO
  var lungeHit = false
  var animTime = 0f
  var returnTimer = 0f

  val alive: Boolean get() = state != AiState.DEAD
  val enraged: Boolean get() = type.isBoss && hp < maxHp * 0.5f
  val maxHp: Float get() = type.maxHp * rank.hpMultiplier
  val damage: Float get() = type.damage * rank.damageMultiplier
  val xp: Int get() = (type.xp * rank.xpMultiplier).toInt()
  fun has(mod: MonsterMod) = mod in mods
  val speedMultiplier: Float get() = if (has(MonsterMod.EXTRA_FAST)) MonsterMod.FAST_MOVE else 1f
  val cooldownMultiplier: Float get() = if (has(MonsterMod.EXTRA_FAST)) MonsterMod.FAST_COOLDOWN else 1f
  val isChampion: Boolean get() = rank != MonsterRank.NORMAL
  /** What the nameplate and boss bar say. */
  val displayName: String
    get() = title ?: if (rank == MonsterRank.MAGIC && mods.isNotEmpty()) "${mods.first().displayName} ${type.displayName}" else type.displayName

  /** Makes this creature a champion of [rank] with [mods] (full health), or a plain one with [MonsterRank.NORMAL]. */
  fun promote(rank: MonsterRank, mods: List<MonsterMod> = emptyList(), title: String? = null) {
    this.rank = rank
    this.mods = mods
    this.title = title
    hp = maxHp
  }

  fun telegraph(): Telegraph? {
    if (state != AiState.WINDUP) return null
    val total = windupTotal()
    val p = (1f - windupTimer / total).coerceIn(0f, 1f)
    return when (pendingAttack) {
      AttackKind.BLIGHT_SLAM -> Telegraph.Circle(pos, BOSS_SLAM_RADIUS, p)
      AttackKind.LUNGE -> Telegraph.Line(pos, pos + (pendingTarget - pos).normalized() * BOSS_LUNGE_LENGTH, 1.5f, p)
      AttackKind.GORE -> Telegraph.Arc(pos, facing, BOAR_GORE_RADIUS, 2.2f, p)
      AttackKind.STONE_SWIPE -> Telegraph.Arc(pos, facing, GARGOYLE_SWIPE_RADIUS, GARGOYLE_SWIPE_ARC, p)
      AttackKind.BONE_NOVA -> Telegraph.Circle(pos, BONE_NOVA_RADIUS, p)
      AttackKind.SHADOW_SLAM -> Telegraph.Circle(pendingTarget, SHADOW_SLAM_RADIUS, p)
      else -> null
    }
  }

  fun windupTotal(): Float {
    val base = when (pendingAttack) {
      AttackKind.BLIGHT_SLAM -> 1.2f
      AttackKind.LUNGE -> 0.9f
      AttackKind.BONE_NOVA -> 1.4f
      AttackKind.SHADOW_SLAM -> 1.1f
      else -> type.windup
    }
    return if (enraged) base * 0.75f else base
  }

  fun reset() {
    pos = home; hp = maxHp; state = AiState.IDLE; stunTimer = 0f; slowTimer = 0f; trailTimer = 0f; orbTimer = 2f
    pendingAttack = null; attackTimer = 0.6f; specialTimer = 4f; lungeLeft = 0f; returnTimer = 0f
  }

  companion object {
    const val BOSS_SLAM_RADIUS = 3.2f
    const val BOSS_LUNGE_LENGTH = 7.5f
    const val BOAR_GORE_RADIUS = 2.0f
    const val GARGOYLE_SWIPE_RADIUS = 2.4f
    const val GARGOYLE_SWIPE_ARC = 2.4f
    const val BONE_NOVA_RADIUS = 4.2f
    const val SHADOW_SLAM_RADIUS = 2.3f
    /** Bone shards flung outward when the bone-nova lands. */
    const val BONE_SHARDS = 12
  }
}

class Projectile(
  var pos: Vec2,
  val vel: Vec2,
  var range: Float,
  val radius: Float,
  val damage: Float,
  val fromHero: Boolean,
  val crit: Boolean = false,
  val source: Enemy? = null,
) {
  val hitIds = mutableSetOf<Int>()
  var dead = false
}

/** Bramble Hex rune on the ground: slows and ticks damage to enemies inside. */
class HexField(val pos: Vec2, val radius: Float, var timeLeft: Float, val tickDamage: Float) {
  var tickTimer = 0f
}

enum class FxKind {
  CLEAVE, SLAM, NOVA, DASH, BLINK, LEVEL_UP, HEAL, BOSS_SLAM, DEATH_PUFF,
  BASH, CYCLONE, STITCH, BELLY_FLOP, BONE_NOVA, SHADOW_SLAM,
}

/** A short-lived visual effect; the renderer draws it from [kind], [progress] and the geometry. */
class Fx(val kind: FxKind, val pos: Vec2, val angle: Float, val radius: Float, val duration: Float) {
  var age = 0f
  val progress: Float get() = (age / duration).coerceIn(0f, 1f)
}

enum class FloatKind { DAMAGE, CRIT, HURT, HEAL, XP, GOLD, INFO, SHARDS, SHIELD, ORB }

class FloatingText(val text: String, var pos: Vec2, val kind: FloatKind, val duration: Float = 1.0f) {
  var age = 0f
}

/** Something lying on the ground: a gear piece, a pile of gold, a few Forge Shards or a Crafting Orb. */
class LootDrop(val id: Int, val pos: Vec2, val item: Item?, val gold: Int = 0, val shards: Int = 0, val orb: CraftOrb? = null) {
  var age = 0f
}

enum class HazardKind { FLAME_TRAIL, MOLTEN_NOVA, ARCANE_ORB }

/**
 * A champion's ground hazard. A [HazardKind.FLAME_TRAIL] patch burns [damage] per second while the
 * hero stands in it; a [HazardKind.MOLTEN_NOVA] is a telegraphed blast that lands once when its
 * fuse runs out; an [HazardKind.ARCANE_ORB] drifts after the hero, pulsing [damage] every
 * [Champions.ORB_PULSE] seconds.
 */
class Hazard(val kind: HazardKind, var pos: Vec2, val radius: Float, var timeLeft: Float, val damage: Float) {
  val total = timeLeft
  var tick = 0f
  val progress: Float get() = (1f - timeLeft / total).coerceIn(0f, 1f)
}
