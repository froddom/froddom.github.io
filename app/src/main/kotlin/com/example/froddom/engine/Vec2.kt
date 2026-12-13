package com.example.froddom.engine

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** World-space vector; 1 unit = 1 map tile. +x is east, +y is south (screen-down). */
data class Vec2(val x: Float, val y: Float) {
  operator fun plus(o: Vec2) = Vec2(x + o.x, y + o.y)
  operator fun minus(o: Vec2) = Vec2(x - o.x, y - o.y)
  operator fun times(s: Float) = Vec2(x * s, y * s)
  operator fun div(s: Float) = Vec2(x / s, y / s)
  val length: Float get() = sqrt(x * x + y * y)
  val angle: Float get() = atan2(y, x)
  fun dist(o: Vec2): Float = (this - o).length
  fun dot(o: Vec2): Float = x * o.x + y * o.y
  fun normalized(): Vec2 {
    val l = length
    return if (l < 1e-5f) ZERO else Vec2(x / l, y / l)
  }

  companion object {
    val ZERO = Vec2(0f, 0f)
    fun fromAngle(a: Float, len: Float = 1f) = Vec2(cos(a) * len, sin(a) * len)
  }
}
