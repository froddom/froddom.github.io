package com.example.froddom

import com.example.froddom.engine.Breakable
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import kotlin.math.ceil
import kotlin.math.floor
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

/**
 * Flood-fills a 0.25-tile grid of where the hero's body fits (walls, tile rock, obstacles, crates,
 * NPCs) from [from], and checks every target is reached. Session 29: only the area [from] lies in (regions never join on foot).
 */
internal fun assertReachable(w: World, from: Vec2, targets: List<Pair<String, Vec2>>, label: String) {
  val step = 0.25f
  val r = GameEngine.HERO_RADIUS * 0.9f
  val area = w.areaAt(from)
  val cols = ceil((area.right - area.left) / step).toInt()
  val rows = ceil((area.bottom - area.top) / step).toInt()
  val origin = Vec2(area.left, area.top)
  val blocked = BooleanArray(cols * rows)
  fun idx(x: Int, y: Int) = y * cols + x
  for (x in 0 until cols) for (y in 0 until rows) {
    val p = origin + Vec2(x * step + step / 2f, y * step + step / 2f)
    if (w.isSolidAt(p) || listOf(Vec2(r, 0f), Vec2(-r, 0f), Vec2(0f, r), Vec2(0f, -r)).any { w.isSolidAt(p + it) }) blocked[idx(x, y)] = true
    if (w.walls.any { p.x > it.left - r && p.x < it.right + r && p.y > it.top - r && p.y < it.bottom + r }) blocked[idx(x, y)] = true
  }
  val circles = w.obstacles.map { it.pos to it.radius } + w.breakables.map { it.pos to Breakable.RADIUS } + w.npcs.map { it.pos to it.kind.radius }
  for ((at, rad) in circles) {
    val c = at - origin
    val reach = rad + r
    for (x in floor((c.x - reach) / step).toInt()..ceil((c.x + reach) / step).toInt()) for (y in floor((c.y - reach) / step).toInt()..ceil((c.y + reach) / step).toInt()) {
      if (x !in 0 until cols || y !in 0 until rows) continue
      if (Vec2(x * step + step / 2f, y * step + step / 2f).dist(c) < reach) blocked[idx(x, y)] = true
    }
  }
  fun cell(p: Vec2) = idx(((p.x - area.left) / step).toInt(), ((p.y - area.top) / step).toInt())
  val seen = BooleanArray(cols * rows)
  val start = cell(from)
  assertFalse("$label: start blocked", blocked[start])
  val queue = ArrayDeque(listOf(start))
  seen[start] = true
  while (queue.isNotEmpty()) {
    val i = queue.removeFirst()
    val x = i % cols
    val y = i / cols
    for ((dx, dy) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
      val nx = x + dx
      val ny = y + dy
      if (nx !in 0 until cols || ny !in 0 until rows) continue
      val n = idx(nx, ny)
      if (!blocked[n] && !seen[n]) { seen[n] = true; queue += n }
    }
  }
  for ((name, t) in targets) {
    // Reached if any open cell within 1.2 tiles of the target was reached (NPCs are solid themselves).
    val ok = (-5..5).any { dx -> (-5..5).any { dy ->
      val p = t + Vec2(dx * step, dy * step)
      p.dist(t) <= 1.2f && p.x > area.left && p.y > area.top && p.x < area.right && p.y < area.bottom && seen[cell(p)]
    } }
    assertTrue("$label: can't reach $name at $t", ok)
  }
}
