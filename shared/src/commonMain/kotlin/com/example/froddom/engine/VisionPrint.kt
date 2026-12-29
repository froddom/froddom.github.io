package com.example.froddom.engine

import com.example.froddom.domain.Vision
import kotlin.math.floor

/**
 * Session 100: a Vision in five short hashes, `floor-ways-packs-props-dressing`: what a phone, either web edition and the editor's catalog must all agree on. The floor is its tiles and 45° corners;
 * the ways its door, the Guardian's hall, wings, walkways and Waystone Pads; the packs every creature of a plain map, by kind and place. Read by `Session100Test`, and in a browser by `froddom.visions()`.
 */
object VisionPrint {
  private class Hash {
    private var h = -2128831035
    fun add(n: Int) { for (k in 0..24 step 8) h = (h xor ((n ushr k) and 0xFF)) * 16777619 }
    fun add(f: Float) = add(floor(f.toDouble() * SureMath.GRID + 0.5).toInt())
    fun add(p: Vec2) { add(p.x); add(p.y) }
    override fun toString() = h.toUInt().toString(16).padStart(8, '0')
  }
  private fun hash(fill: Hash.() -> Unit) = Hash().apply(fill).toString()

  /** The creatures of camp [camp] as a plain map (no modifier, no star's bonus) finds them: what stands there, and how far off the camp's middle. */
  fun pack(v: Vision, camp: Int): List<Pair<EnemyType, Vec2>> {
    val rnd = VisionCast.rolls(v, camp)
    val kinds = VisionCast.creatures(v)
    return List(3 + rnd.nextInt(3)) { i -> kinds[rnd.nextInt(kinds.size)] to (if (i == 0) Vec2.ZERO else VisionCast.stand(rnd.nextFloat(), rnd.nextFloat())) }
  }

  /** [world] is a scratch one: [v] is laid in it, and stays there. */
  fun of(v: Vision, world: World): String {
    val m = VisionCast.ground(v)
    val props = VisionCast.props(v, m)
    world.buildVision(m, v.biome, props, realm = v.realm)
    return listOf(
      hash { for (y in 0 until m.h) for (x in m.originX until m.originX + m.w) add(if (m.isFloor(x, y)) 1 + m.bevel(x, y).ordinal else 0) },
      hash { add(m.entrance); add(m.arena); for (w in m.wings) { add(w.left); add(w.top); add(w.right); add(w.bottom) }; for (p in m.pads) { add(p.at); add(p.to); add(p.link[0].code) }; for (t in m.trails) { add(t.size); t.forEach(::add) } },
      hash { m.camps.forEachIndexed { i, c -> add(c); for ((t, off) in pack(v, i)) { add(t.ordinal); add(world.campSpot(c + off, t.radius)) } } },
      hash { for (o in props) { add(o.pos); add(o.radius); add(o.kind.ordinal); add(o.variant) } },
      hash { for (s in m.scatter) { add(s.pos); add(s.kind.ordinal); add(s.variant); add(s.size) } },
    ).joinToString("-")
  }
}
