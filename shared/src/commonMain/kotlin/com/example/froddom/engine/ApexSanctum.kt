package com.example.froddom.engine

import com.example.froddom.domain.PackRank
import com.example.froddom.domain.VisionBiome
import com.example.froddom.domain.VisionBlueprint
import com.example.froddom.domain.VisionBlueprint.Bit
import com.example.froddom.domain.VisionBlueprint.Pack
import com.example.froddom.domain.VisionBlueprint.Prop
import com.example.froddom.domain.VisionBlueprint.Spot
import com.example.froddom.domain.VisionGuardian
import kotlin.math.abs

/**
 * Session 103: the Celestial Apex Sanctum: gold and obsidian afloat in starlight. From the landing in the south a bridge runs to the first court; there the way parts round a great diamond, a court at
 * each corner and one of Aetherion's Vanguard in each; and from the last a bridge climbs to the dais. Laid by rule in whole tiles, so it is the same place on every platform, as a [VisionBlueprint], so
 * everything that knows one (ground, props, the walk check, the editor) knows this.
 */
object ApexSanctum {
  const val W = 61
  const val H = 101
  private const val MID = 30
  const val DAIS_Y = 20
  const val DAIS = 13
  private const val RING_Y = 62
  private const val RING = 16
  private const val COURT = 7
  private const val LANDING_Y = 94

  /** An eight-sided floor of half-width [r] about ([cx], [cy]). */
  private fun court(x: Int, y: Int, cx: Int, cy: Int, r: Int): Boolean {
    val dx = abs(x - cx)
    val dy = abs(y - cy)
    return dx <= r && dy <= r && dx + dy <= r + (r + 1) / 2
  }

  /** The four courts, in the order they are come to: the south one, west and east, the north one. */
  private val COURTS = listOf(MID to RING_Y + RING, MID - RING to RING_Y, MID + RING to RING_Y, MID to RING_Y - RING)

  private fun open(x: Int, y: Int): Boolean =
    court(x, y, MID, DAIS_Y, DAIS) || court(x, y, MID, LANDING_Y, 5) || COURTS.any { (cx, cy) -> court(x, y, cx, cy, COURT) } ||
      abs(abs(x - MID) + abs(y - RING_Y) - RING) <= 3 || // the diamond's four ways
      abs(x - MID) <= 2 && (y in DAIS_Y..RING_Y - RING || y in RING_Y + RING..LANDING_Y)

  /** `#` nothing, `.` floor, and the four cut corners ([VisionBlueprint.BEVELS]) wherever two sides of a tile lie open to the deep. */
  val tiles: List<String> = List(H) { y ->
    buildString {
      for (x in 0 until W) append(
        if (!open(x, y)) VisionBlueprint.ROCK
        else VisionBlueprint.BEVELS.entries.firstOrNull { (_, d) -> !open(x + d.first, y) && !open(x, y + d.second) && open(x - d.first, y) && open(x, y - d.second) }?.key ?: VisionBlueprint.FLOOR,
      )
    }
  }

  private fun at(x: Int, y: Int) = Spot(x + 0.5f, y + 0.5f)

  private val packs = listOf(
    Pack(at(COURTS[0].first, COURTS[0].second), PackRank.NORMAL, listOf(EnemyType.SERAPH_HOUND, EnemyType.ZENITH_WEAVER), 5),
    Pack(at(COURTS[1].first, COURTS[1].second), PackRank.MAGIC, listOf(EnemyType.SUN_WARDEN, EnemyType.ZENITH_WEAVER), 5),
    Pack(at(COURTS[2].first, COURTS[2].second), PackRank.MAGIC, listOf(EnemyType.ECLIPSE_HERALD, EnemyType.SERAPH_HOUND), 5),
    Pack(at(COURTS[3].first, COURTS[3].second), PackRank.RARE, listOf(EnemyType.SERAPH_HOUND, EnemyType.ZENITH_WEAVER, EnemyType.SUN_WARDEN, EnemyType.ECLIPSE_HERALD), 6),
  )

  /** Lanterns and star crystals along the edges, in pairs either side of the way; nothing at all within the dais but by its rim. */
  private val props: List<Prop> = buildList {
    fun pair(kind: ObstacleKind, dx: Int, y: Int, radius: Float, cx: Int = MID) { add(Prop(kind, at(cx - dx, y), radius, 0)); add(Prop(kind, at(cx + dx, y), radius, 1)) }
    pair(ObstacleKind.STAR_CRYSTAL, 12, DAIS_Y - 5, 0.4f)
    pair(ObstacleKind.STAR_CRYSTAL, 12, DAIS_Y + 5, 0.4f)
    pair(ObstacleKind.STAR_CRYSTAL, 6, DAIS_Y - 11, 0.4f)
    pair(ObstacleKind.LANTERN, 4, DAIS_Y + 12, 0.15f)
    for ((cx, cy) in COURTS) { pair(ObstacleKind.LANTERN, 5, cy - 4, 0.15f, cx); pair(ObstacleKind.BROKEN_COLUMN, 5, cy + 4, 0.4f, cx) }
    pair(ObstacleKind.STAR_CRYSTAL, 4, LANDING_Y + 1, 0.4f)
  }

  /** Cracks and small crystals, by whole-number arithmetic on the tile. */
  private val scatter: List<Bit> = buildList {
    for (y in 1 until H - 1) for (x in 1 until W - 1) {
      if (!open(x, y)) continue
      val h = (x * 73 + y * 151 + x * y * 7) % 97
      val edge = !open(x - 1, y) || !open(x + 1, y) || !open(x, y - 1) || !open(x, y + 1)
      if (edge && h % 7 == 0) add(Bit(ScatterKind.ACCENT, at(x, y), 0, 0.75f + h % 4 * 0.125f))
      else if (h % 31 == 0) add(Bit(ScatterKind.CRACK, at(x, y), h % 3, 0.75f + h % 5 * 0.125f))
    }
  }

  private val trails: List<List<Spot>> = listOf(
    listOf(at(MID, LANDING_Y), at(MID, 87), at(MID, RING_Y + RING)),
    listOf(at(MID, RING_Y + RING), at(MID - 8, RING_Y + 8), at(MID - RING, RING_Y), at(MID - 8, RING_Y - 8), at(MID, RING_Y - RING)),
    listOf(at(MID, RING_Y + RING), at(MID + 8, RING_Y + 8), at(MID + RING, RING_Y), at(MID + 8, RING_Y - 8), at(MID, RING_Y - RING)),
    listOf(at(MID, RING_Y - RING), at(MID, 38), at(MID, DAIS_Y + 6), at(MID, DAIS_Y)),
  )

  val blueprint: VisionBlueprint = VisionBlueprint(
    "celestial_apex", VisionBiome.CELESTIAL_APEX, VisionGuardian.AETHERION, W, H, tiles, at(MID, LANDING_Y + 1), at(MID, DAIS_Y), 11.5f, packs, props, scatter, trails, emptyList(), emptyList(), emptyList(),
  )
}
