package com.example.froddom.domain

/** Session 115: Crit Chance counts up to [CAP] percent; what a sheet has beyond it is Critical Strike Damage instead, [PER_POINT] percent of it for each +1%. */
object CritOverflow {
  const val CAP = 75
  const val PER_POINT = 2

  /** The Crit Chance the dice are thrown with, of [raw] percent on the sheet. */
  fun chance(raw: Int): Int = raw.coerceIn(0, CAP)

  /** What [raw] percent adds to Critical Strike Damage, in percent: nothing up to [CAP], and whole steps of [PER_POINT] only. */
  fun damagePct(raw: Int): Int = (raw - CAP).coerceAtLeast(0) / PER_POINT

  /** The Hero Sheet's second line, or null while nothing is over the cap. */
  fun note(raw: Int): String? = if (raw <= CAP) null else "$raw% raw → +${damagePct(raw)}% Crit Dmg"

  /** The whole of it in one line: "75% (135% raw → +30% Crit Dmg)", or only "40%". */
  fun describe(raw: Int): String = "${chance(raw)}%" + (note(raw)?.let { " ($it)" } ?: "")
}
