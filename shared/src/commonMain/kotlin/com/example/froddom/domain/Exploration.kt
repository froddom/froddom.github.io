package com.example.froddom.domain

import kotlin.io.encoding.Base64

/**
 * Session 29: what a hero's automap has uncovered, for good: one bitmap of 2 × 2-tile cells per wild region, as URL-safe Base64
 * text (bit i of the region's cells, row by row). Saved as `explored=<MAPS>;<AREA>:<bits>;...`; a bitmap drawn for another
 * generation of maps, or a damaged one, is forgotten rather than shown wrongly.
 */
data class Exploration(val seen: Map<ResetArea, String> = emptyMap()) {
  /** The cells [area]'s automap has uncovered, as [size] flags. */
  fun cells(area: ResetArea, size: Int): BooleanArray {
    val out = BooleanArray(size)
    val bytes = seen[area]?.let { runCatching { BITS.decode(it) }.getOrNull() } ?: return out
    for (i in 0 until minOf(size, bytes.size * 8)) out[i] = bytes[i shr 3].toInt() shr (i and 7) and 1 == 1
    return out
  }

  fun with(area: ResetArea, cells: BooleanArray): Exploration {
    val bytes = ByteArray(cells.indexOfLast { it } / 8 + 1)
    for (i in cells.indices) if (cells[i]) bytes[i shr 3] = (bytes[i shr 3].toInt() or (1 shl (i and 7))).toByte()
    return Exploration(seen + (area to BITS.encode(bytes)))
  }

  fun encode(): String = (listOf("$MAPS") + seen.entries.map { "${it.key.name}:${it.value}" }).joinToString(";")

  companion object {
    /** Bump when [com.example.froddom.engine.WildernessGen] starts drawing different maps: old automaps no longer fit. */
    const val MAPS = 2 // Session 30: winding trails
    private val BITS = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT)

    fun decode(s: String?): Exploration {
      val parts = s.orEmpty().split(";")
      if (parts.first() != "$MAPS") return Exploration()
      return Exploration(
        parts.drop(1).mapNotNull { p ->
          val area = ResetArea.entries.firstOrNull { it.name == p.substringBefore(":") } ?: return@mapNotNull null
          val bits = p.substringAfter(":", "")
          if (runCatching { BITS.decode(bits) }.isFailure) null else area to bits
        }.toMap(),
      )
    }
  }
}
