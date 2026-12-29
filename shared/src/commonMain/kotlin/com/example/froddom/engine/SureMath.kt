package com.example.froddom.engine

import kotlin.math.floor
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Session 100: arithmetic that comes to the very same bits on Android, the JVM, Wasm and JS, for ground that must be the same place everywhere ([OrganicGen], [VisionCast]).
 *
 * What differs between them: Kotlin/JS keeps a `Float` in 64 bits and rounds none of its sums, and every platform has its own sine. So: **[Double] only** (whose `+ - * /`, square root and
 * [floor] are exact to the last bit by the standard), the [sin] and [cos] here, and results set on a [grid] that a `Float` holds exactly. A random draw belongs in no comparator either: how often a
 * sort asks is the platform's own affair.
 */
object SureMath {
  private const val TWO_OVER_PI = 0.6366197723675814
  /** π/2 in two parts, so that taking whole quarter turns off loses nothing. */
  private const val QUARTER = 1.5707963267341256
  private const val QUARTER_REST = 6.077100506506192e-11

  /** Good to the last few bits for the few turns a layout asks for. */
  fun sin(x: Double): Double = turned(x, 0)
  fun cos(x: Double): Double = turned(x, 1)

  private fun turned(x: Double, ahead: Int): Double {
    val k = floor(x * TWO_OVER_PI + 0.5)
    val r = (x - k * QUARTER) - k * QUARTER_REST
    return when ((k.toInt() + ahead) and 3) { 0 -> sine(r); 1 -> cosine(r); 2 -> -sine(r); else -> -cosine(r) }
  }

  /** The two series, for an eighth of a turn either way. */
  private fun sine(r: Double): Double {
    val z = r * r
    return r + r * z * (-1.66666666666666324348e-01 + z * (8.33333333332248946124e-03 + z * (-1.98412698298579493134e-04 + z * (2.75573137070700676789e-06 + z * (-2.50507602534068634195e-08 + z * 1.58969099521155010221e-10)))))
  }
  private fun cosine(r: Double): Double {
    val z = r * r
    return 1.0 - 0.5 * z + z * z * (4.16666666666666019037e-02 + z * (-1.38888888888741095749e-03 + z * (2.48015872894767294178e-05 + z * (-2.75573143513906633035e-07 + z * (2.08757232129817482790e-09 + z * -1.13596475577881948265e-11)))))
  }

  /** Steps to a tile: every multiple of 1/[GRID] in the world is a `Float` to the last bit, and five decimals write it out whole. */
  const val GRID = 32
  fun grid(v: Double): Float = (floor(v * GRID + 0.5) / GRID).toFloat()
  /** As [grid], but never on the edge between two tiles, where a later rounding might tip it either way. */
  fun offEdge(v: Double): Float = ((floor(v * GRID) + 0.5) / GRID).toFloat()
}

/** Session 100: a [Vec2] in [SureMath]'s arithmetic. */
internal data class Pt(val x: Double, val y: Double) {
  operator fun plus(o: Pt) = Pt(x + o.x, y + o.y)
  operator fun minus(o: Pt) = Pt(x - o.x, y - o.y)
  operator fun times(s: Double) = Pt(x * s, y * s)
  fun dist(o: Pt): Double { val dx = x - o.x; val dy = y - o.y; return sqrt(dx * dx + dy * dy) }

  companion object {
    fun fromAngle(a: Double, len: Double) = Pt(SureMath.cos(a) * len, SureMath.sin(a) * len)
  }
}

/** 0 up to 1, in 24 bits: the draw [Random.nextFloat] makes, exact in either width. */
internal fun Random.unit(): Double = nextFloat().toDouble()
