package com.example.froddom.engine

/**
 * Session 29: the fog over one [Area]'s automap, in [CELL]-tile cells: shrouded until the hero has been near, then clear for good.
 * The wild regions' fogs are saved with the hero ([com.example.froddom.domain.Exploration]); a lair's, a cellar's or a Rift's
 * lasts for the session.
 */
class Fog(val area: Area, seen: BooleanArray? = null) {
  val cols = ((area.right - area.left) / CELL).toInt()
  val rows = ((area.bottom - area.top) / CELL).toInt()
  val cells: BooleanArray = seen?.copyOf(cols * rows) ?: BooleanArray(cols * rows)
  /** The cells uncovered since the automap last drew itself. */
  val fresh = ArrayList<Int>()
  val explored: Int get() = cells.count { it }
  /** The uncovered cells' bounds (left, top, right, bottom, in world tiles), so the big map can zoom to what there is to see. */
  var bounds: Area? = null
    private set

  init {
    for (i in cells.indices) if (cells[i]) grow(i)
  }

  private fun grow(i: Int) {
    val l = area.left + (i % cols) * CELL
    val t = area.top + (i / cols) * CELL
    val b = bounds
    if (b == null) bounds = Area(l, t, l + CELL, t + CELL)
    else if (l < b.left || t < b.top || l + CELL > b.right || t + CELL > b.bottom) {
      bounds = Area(minOf(b.left, l), minOf(b.top, t), maxOf(b.right, l + CELL), maxOf(b.bottom, t + CELL))
    }
  }

  /** Has the cell at tile ([x], [y]) (world coordinates) been uncovered? */
  fun seenAt(x: Float, y: Float): Boolean = clear(((x - area.left) / CELL).toInt(), ((y - area.top) / CELL).toInt())
  fun seenAt(p: Vec2): Boolean = seenAt(p.x, p.y)

  fun clear(col: Int, row: Int): Boolean = col in 0 until cols && row in 0 until rows && cells[row * cols + col]

  /** A cleared cell with fog beside it: the edge of what the hero has seen, drawn dimmer. */
  fun edge(col: Int, row: Int): Boolean {
    for (dx in -1..1) for (dy in -1..1) {
      val x = col + dx
      val y = row + dy
      if (x in 0 until cols && y in 0 until rows && !cells[y * cols + x]) return true
    }
    return false
  }

  /** Clears the fog within [SIGHT] tiles of [p]; true if any of it was new. */
  fun reveal(p: Vec2): Boolean {
    val cx = (p.x - area.left) / CELL
    val cy = (p.y - area.top) / CELL
    val r = SIGHT / CELL
    var changed = false
    for (y in (cy - r).toInt().coerceAtLeast(0)..(cy + r).toInt().coerceAtMost(rows - 1)) for (x in (cx - r).toInt().coerceAtLeast(0)..(cx + r).toInt().coerceAtMost(cols - 1)) {
      val i = y * cols + x
      val dx = x + 0.5f - cx
      val dy = y + 0.5f - cy
      if (cells[i] || dx * dx + dy * dy > r * r) continue
      cells[i] = true
      fresh += i
      grow(i)
      changed = true
    }
    return changed
  }

  companion object {
    const val CELL = 2f
    const val SIGHT = 10f
  }
}

/** Where a side clearing's mini-event stands (Session 29). */
enum class EventStage { DORMANT, ACTIVE, CLEARED, LOOTED }

/**
 * Session 29: one region's mini-event. [npc] is its Cursed Blight Totem or Gilded Ambush Chest; [left] is who is still to fall
 * (the slain stay slain if the hero runs and comes back).
 */
class WildEvent(val npc: Npc, val region: Zone, val wave: List<EnemyType>) {
  var stage = EventStage.DORMANT
  var left: List<EnemyType> = wave
  val totem: Boolean get() = npc.kind == NpcKind.BLIGHT_TOTEM

  fun reset() {
    stage = EventStage.DORMANT
    left = wave
  }

  companion object {
    /** The ambush each region springs: its leader (a champion) first. */
    val WAVES: Map<Zone, List<EnemyType>> = mapOf(
      Zone.BRIAR_HOLLOW to listOf(EnemyType.BRIAR_BOAR, EnemyType.BRIAR_RAT, EnemyType.BRIAR_RAT, EnemyType.BRIAR_TOAD),
      Zone.SUNKEN_CRYPTS to listOf(EnemyType.ABBEY_RAT_KNIGHT, EnemyType.ABBEY_RAT_KNIGHT, EnemyType.CANDLE_WRAITH),
      Zone.COPPERMILL_FOUNDRY to listOf(EnemyType.CINDER_ELEMENTAL, EnemyType.CLOCKWORK_SAPPER, EnemyType.CLOCKWORK_SAPPER),
      Zone.KINGS_HIGHROAD to listOf(EnemyType.HEDGE_KNIGHT, EnemyType.OWL_MAGUS, EnemyType.HEDGE_KNIGHT),
    )
    val POOL: Int = WAVES.values.maxOf { it.size }
  }
}
