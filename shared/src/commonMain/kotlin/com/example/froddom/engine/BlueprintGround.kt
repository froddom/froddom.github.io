package com.example.froddom.engine

import com.example.froddom.domain.VisionBlueprint
import com.example.froddom.domain.VisionHazard
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/** Ground that gathers light (or worse) and bursts, over and over: an astral well, a void fissure ([radius] is half its length, along [angle]), a spore vent. */
class Vent(val kind: HazardKind, val pos: Vec2, val radius: Float, val angle: Float)

/** Session 77: what a blueprint lays in a Vision besides its ground, camps and props. */
class VisionExtras(
  val slag: List<SlagPool> = emptyList(), val bog: List<BogPool> = emptyList(), val traps: List<FloorTrap> = emptyList(), val vents: List<Vent> = emptyList(),
  /** Its shrines and chests: ids from [IDS] up, apart from those of the campaign's. */
  val npcs: List<Npc> = emptyList(),
) {
  companion object {
    const val IDS = 10_000
    val NONE = VisionExtras()
  }
}

/** Session 77: a hand-laid [VisionBlueprint] as the engine's own ground, props and hazards, set in the Vision box. */
object BlueprintGround {
  private const val CLEAVER_DEPTH = 0.8f

  private fun at(s: VisionBlueprint.Spot) = Vec2(World.VISION_X + s.x, s.y)

  fun map(b: VisionBlueprint): OrganicMap {
    val w = OrganicGen.W
    val h = OrganicGen.H
    return OrganicMap(
      World.VISION_X.toInt(), w, h, BooleanArray(w * h) { b.isFloor(it % w, it / w) },
      Array(w * h) { i -> b.rockCorner(i % w, i / w)?.let { (dx, dy) -> Bevel.entries.first { it.rockX == dx && it.rockY == dy } } ?: Bevel.NONE },
      at(b.spawn), at(b.arena), b.arenaRadius, b.packs.map { at(it.at) }, emptyList(), b.scatter.map { Scatter(at(it.at), it.kind, it.variant, it.size) },
      b.trails.map { t -> t.map(::at) },
      pads = b.pads.groupBy { it.link }.flatMap { (link, two) -> WaystonePad.pair(at(two[0].at), at(two[1].at), link) },
    )
  }

  fun props(b: VisionBlueprint): List<Obstacle> = b.props.map { Obstacle(at(it.at), it.radius, it.kind, it.variant) }

  fun extras(b: VisionBlueprint, level: Int): VisionExtras {
    fun of(k: VisionHazard) = b.hazards.filter { it.kind == k }
    val vents = b.hazards.mapNotNull { h ->
      val kind = when (h.kind) {
        VisionHazard.ASTRAL_WELL -> HazardKind.ASTRAL_WELL
        VisionHazard.VOID_FISSURE -> HazardKind.VOID_FISSURE
        VisionHazard.SPORE_BLOOM -> HazardKind.SPORE_BLOOM
        VisionHazard.ROCKFALL -> HazardKind.ROCKFALL
        VisionHazard.STARFALL -> HazardKind.STARFALL
        VisionHazard.SLAG_POOL, VisionHazard.BLIGHT_POOL, VisionHazard.SPIKE_PLATE, VisionHazard.CLEAVER -> return@mapNotNull null
      }
      Vent(kind, at(h.at), h.radius, h.angle)
    }
    val plates = of(VisionHazard.SPIKE_PLATE).map { h ->
      // On the grid, in the bank its place in the checkerboard gives it, so that plates laid side by side always leave a way through.
      val x = floor(h.at.x - Traps.PLATE / 2f + 0.5f)
      val y = floor(h.at.y - Traps.PLATE / 2f + 0.5f)
      val left = World.VISION_X + x
      val bank = ((x / Traps.PLATE).toInt() + (y / Traps.PLATE).toInt()) % 2
      Traps.plate(Area(left, y, left + Traps.PLATE, y + Traps.PLATE), level, bank, 0f, TrapPattern.CHECKERBOARD, 0, 0, 0)
    }
    val cleavers = of(VisionHazard.CLEAVER).mapIndexed { i, h ->
      val upright = abs(sin(h.angle)) > abs(cos(h.angle))
      val c = at(h.at)
      val rx = if (upright) CLEAVER_DEPTH / 2f else h.radius
      val ry = if (upright) h.radius else CLEAVER_DEPTH / 2f
      Traps.cleaver(Area(c.x - rx, c.y - ry, c.x + rx, c.y + ry), level, offset = -(i % 4) * 1.3f)
    }
    return VisionExtras(
      slag = of(VisionHazard.SLAG_POOL).map { SlagPool(at(it.at), it.radius) },
      bog = of(VisionHazard.BLIGHT_POOL).mapIndexed { i, h -> BogPool(at(h.at), h.radius, mirror = i % 2 == 1) },
      traps = plates + cleavers, vents = vents,
      npcs = b.chests.mapIndexed { i, c -> Npc(NpcKind.TREASURE_CHEST, at(c), VisionExtras.IDS + i) } +
        b.shrines.mapIndexed { i, s -> Npc(NpcKind.SHRINE, at(s.at), VisionExtras.IDS + i, s.kind.ordinal) },
    )
  }
}
