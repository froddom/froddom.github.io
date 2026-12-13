package com.example.froddom.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.random.Random

enum class Zone(val displayName: String, val safe: Boolean) {
  OAKHAVEN_WATCH("Oakhaven Watch", true),
  BRIAR_HOLLOW("Briar Hollow", false),
}

enum class ObstacleKind { TREE, PINE, ROCK, BUSH, TENT, STALL, THORNS }

/** A round blocker (tree trunk, rock, tent...). */
data class Obstacle(val pos: Vec2, val radius: Float, val kind: ObstacleKind, val variant: Int = 0)

/** An axis-aligned blocker: the Oakhaven palisade. */
data class Wall(val left: Float, val top: Float, val right: Float, val bottom: Float)

enum class NpcKind(val displayName: String, val prompt: String) {
  ELDER("Elder Badger Aldous", "Talk"),
  QUARTERMASTER("Quartermaster Bramwell", "Trade"),
  CAMPFIRE("Healing Campfire", "Rest"),
}

data class Npc(val kind: NpcKind, val pos: Vec2)

data class SpawnPoint(val type: EnemyType, val pos: Vec2)

/**
 * The seamless world: the walled Oakhaven Watch hub camp on the west, its east gate opening onto
 * the Briar Hollow wilderness, which ends in Grimfang's thorn ring. Layout is fixed; tree scatter
 * is seeded so it is the same every run.
 */
class World(seed: Int = 7) {
  val width = 76f
  val height = 40f

  val hub = Wall(2f, 10f, 22f, 30f)
  val gateTop = 17.2f
  val gateBottom = 22.8f
  val campfire = Vec2(13f, 20f)
  val heroSpawn = Vec2(15.5f, 20.5f)
  val bossArena = Vec2(67f, 20f)
  val bossArenaRadius = 7.5f

  val npcs = listOf(
    Npc(NpcKind.ELDER, Vec2(8.5f, 14.5f)),
    Npc(NpcKind.QUARTERMASTER, Vec2(8.5f, 25.5f)),
    Npc(NpcKind.CAMPFIRE, campfire),
  )

  val walls: List<Wall> = run {
    val t = 0.5f
    listOf(
      Wall(hub.left, hub.top - t, hub.right + t, hub.top + t),
      Wall(hub.left, hub.bottom - t, hub.right + t, hub.bottom + t),
      Wall(hub.left - t, hub.top, hub.left + t, hub.bottom),
      Wall(hub.right - t, hub.top, hub.right + t, gateTop),
      Wall(hub.right - t, gateBottom, hub.right + t, hub.bottom),
    )
  }

  /** The dirt trail through the Hollow, for rendering and for keeping trees off it. */
  val trail: List<Vec2> = listOf(
    Vec2(14f, 20f), Vec2(22f, 20f), Vec2(29f, 20.5f), Vec2(36f, 17f), Vec2(43f, 20f),
    Vec2(50f, 23f), Vec2(56f, 20f), Vec2(61f, 20f), Vec2(67f, 20f),
  )

  val spawns: List<SpawnPoint> = listOf(
    // Camp 1: thornrats near the gate
    SpawnPoint(EnemyType.BRIAR_RAT, Vec2(30f, 15f)), SpawnPoint(EnemyType.BRIAR_RAT, Vec2(31.5f, 14f)),
    SpawnPoint(EnemyType.BRIAR_RAT, Vec2(32f, 16f)),
    // Camp 2: toads and a rat in the southern glade
    SpawnPoint(EnemyType.BRIAR_TOAD, Vec2(32f, 28f)), SpawnPoint(EnemyType.BRIAR_TOAD, Vec2(34f, 29.5f)),
    SpawnPoint(EnemyType.BRIAR_RAT, Vec2(33f, 26.5f)),
    // Camp 3: boar wallow on the trail
    SpawnPoint(EnemyType.BRIAR_BOAR, Vec2(42f, 21f)), SpawnPoint(EnemyType.BRIAR_RAT, Vec2(40.5f, 22.5f)),
    SpawnPoint(EnemyType.BRIAR_RAT, Vec2(43.5f, 22.5f)),
    // Camp 4: northern ridge
    SpawnPoint(EnemyType.BRIAR_TOAD, Vec2(47f, 9f)), SpawnPoint(EnemyType.BRIAR_TOAD, Vec2(50f, 10f)),
    SpawnPoint(EnemyType.BRIAR_BOAR, Vec2(48.5f, 11.5f)),
    // Camp 5: southern thicket
    SpawnPoint(EnemyType.BRIAR_RAT, Vec2(50f, 31f)), SpawnPoint(EnemyType.BRIAR_RAT, Vec2(52f, 32f)),
    SpawnPoint(EnemyType.BRIAR_RAT, Vec2(51f, 29.5f)), SpawnPoint(EnemyType.BRIAR_TOAD, Vec2(53.5f, 30f)),
    // Camp 6: the approach to the thorn ring
    SpawnPoint(EnemyType.BRIAR_BOAR, Vec2(57f, 25f)), SpawnPoint(EnemyType.BRIAR_TOAD, Vec2(58f, 15.5f)),
    SpawnPoint(EnemyType.BRIAR_TOAD, Vec2(56f, 16.5f)),
    // Grimfang
    SpawnPoint(EnemyType.GRIMFANG, Vec2(68f, 20f)),
  )

  val obstacles: List<Obstacle> = buildObstacles(Random(seed))

  fun zoneAt(p: Vec2): Zone = if (p.x < hub.right + 0.8f) Zone.OAKHAVEN_WATCH else Zone.BRIAR_HOLLOW

  fun inHubInterior(p: Vec2) = p.x in hub.left..hub.right && p.y in hub.top..hub.bottom

  /** Pushes a circle of [radius] at [p] out of every obstacle and wall, and inside the map. */
  fun resolve(p: Vec2, radius: Float): Vec2 {
    var x = p.x
    var y = p.y
    repeat(2) {
      for (o in obstacles) {
        val dx = x - o.pos.x
        val dy = y - o.pos.y
        val min = o.radius + radius
        val d2 = dx * dx + dy * dy
        if (d2 < min * min) {
          val d = kotlin.math.sqrt(d2)
          if (d < 1e-4f) { x += min; continue }
          x = o.pos.x + dx / d * min
          y = o.pos.y + dy / d * min
        }
      }
      for (n in npcs) {
        val min = (if (n.kind == NpcKind.CAMPFIRE) 0.7f else 0.45f) + radius
        val dx = x - n.pos.x
        val dy = y - n.pos.y
        val d2 = dx * dx + dy * dy
        if (d2 < min * min && d2 > 1e-8f) {
          val d = kotlin.math.sqrt(d2)
          x = n.pos.x + dx / d * min
          y = n.pos.y + dy / d * min
        }
      }
      for (w in walls) {
        if (x + radius > w.left && x - radius < w.right && y + radius > w.top && y - radius < w.bottom) {
          val pushL = (x + radius) - w.left
          val pushR = w.right - (x - radius)
          val pushT = (y + radius) - w.top
          val pushB = w.bottom - (y - radius)
          val m = minOf(pushL, pushR, pushT, pushB)
          when (m) {
            pushL -> x -= pushL
            pushR -> x += pushR
            pushT -> y -= pushT
            else -> y += pushB
          }
        }
      }
    }
    x = x.coerceIn(0.8f + radius, width - 0.8f - radius)
    y = y.coerceIn(0.8f + radius, height - 0.8f - radius)
    return Vec2(x, y)
  }

  private fun distToTrail(p: Vec2): Float {
    var best = Float.MAX_VALUE
    for (i in 0 until trail.size - 1) best = minOf(best, CombatEngine.distToSegment(p, trail[i], trail[i + 1]))
    return best
  }

  private fun buildObstacles(rnd: Random): List<Obstacle> {
    val out = mutableListOf<Obstacle>()
    // Hub furniture
    out += Obstacle(Vec2(5f, 13f), 1.1f, ObstacleKind.TENT, 0)
    out += Obstacle(Vec2(5f, 19.5f), 1.1f, ObstacleKind.TENT, 1)
    out += Obstacle(Vec2(5f, 27f), 1.1f, ObstacleKind.TENT, 2)
    out += Obstacle(Vec2(8.5f, 27.4f), 0.9f, ObstacleKind.STALL)
    out += Obstacle(Vec2(18.5f, 12.5f), 0.6f, ObstacleKind.BUSH)
    out += Obstacle(Vec2(18.5f, 27.5f), 0.6f, ObstacleKind.BUSH)
    // Grimfang's thorn ring, open to the west
    val ringCount = 26
    for (i in 0 until ringCount) {
      val a = (i.toFloat() / ringCount) * 2f * PI.toFloat()
      if (abs(a - PI.toFloat()) < 0.42f) continue
      out += Obstacle(bossArena + Vec2.fromAngle(a, bossArenaRadius), 0.75f, ObstacleKind.THORNS, i % 3)
    }
    // Forest scatter
    var tries = 0
    while (tries++ < 2600) {
      val p = Vec2(rnd.nextFloat() * width, rnd.nextFloat() * height)
      val edge = p.x < 1.5f || p.y < 2.5f || p.y > height - 2.5f || p.x > width - 2.5f
      val inHubYard = p.x in (hub.left - 1.5f)..(hub.right + 2.5f) && p.y in (hub.top - 1.5f)..(hub.bottom + 1.5f)
      if (inHubYard) continue
      if (!edge) {
        if (distToTrail(p) < 2.6f) continue
        if (p.dist(bossArena) < bossArenaRadius + 1.6f) continue
        if (spawns.any { it.pos.dist(p) < 3.2f }) continue
        if (rnd.nextFloat() > 0.16f) continue
      }
      val r = if (edge) 0.9f else 0.45f + rnd.nextFloat() * 0.35f
      if (out.any { it.pos.dist(p) < it.radius + r + 0.5f }) continue
      val kind = when (rnd.nextInt(10)) {
        in 0..4 -> ObstacleKind.TREE
        in 5..7 -> ObstacleKind.PINE
        8 -> ObstacleKind.ROCK
        else -> ObstacleKind.BUSH
      }
      out += Obstacle(p, if (kind == ObstacleKind.BUSH) r * 0.8f else r, kind, rnd.nextInt(3))
    }
    return out
  }
}
