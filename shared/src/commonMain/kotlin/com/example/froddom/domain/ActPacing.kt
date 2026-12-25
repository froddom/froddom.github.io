package com.example.froddom.domain

/**
 * Session 11 Act-to-Act level pacing. A full Act I ends around Level [ACT_ONE_END_LEVEL] (Session 10),
 * so each later Act now opens [SWEET_SPOT_GAP] levels above where the hero should be when it begins: a
 * challenge (Level-Gap scaling just switches on) without a grind. Before Session 11 the Abbey opened at
 * Lv 9, the Foundry at 13 and the Highroad at 18, a four-level wall after Act I.
 *
 * Every band's first level is its weakest creature; its last is the region's boss. The Zones, the
 * creature table, the region quests and the zone-entry danger toast all read these.
 */
object ActPacing {
  const val ACT_ONE_END_LEVEL = 5
  /** How far above the arriving hero an Act's first creatures sit: the "-2 levels" sweet spot. */
  const val SWEET_SPOT_GAP = 2

  val ACT_I: IntRange = 2..6
  /**
   * Session 13: the Abbey Causeway, the Lv 5–6 bridge from Act I to the Sunken Abbey (Lv 7), opened by the
   * First Waystone Key that Grimfang carried. Its creatures are Lv 5, Gatekeeper Vesper Lv 6.
   */
  val CAUSEWAY: IntRange = 5..6
  val ACT_II: IntRange = 7..13
  val ACT_III: IntRange = 11..16
  val ACT_IV: IntRange = 15..21
  /** Session 45: Act II, the Glow-Root Depths (Part 1): Quest V's Fungal Wilds (Lv 21–23) and Quest VI's Crystal Galleries (23–25, Krag). */
  val ACT_V_LANTERN: IntRange = 21..23
  val ACT_V_GALLERIES: IntRange = 23..25
  /** Session 79: Quest VII's Runesaw Halls, between Krag's gate and the Mycelium (Hrungar is their top level). */
  val ACT_V_HALLS: IntRange = 25..27
  /** Session 49: Act II's finale: Quest VIII's Sunken Mycelium and Quest X's Hollow Throne (Matriarch Vespera is its top level). */
  val ACT_V_MYCELIUM: IntRange = 26..28
  /** Session 52: Quest IX's Petrified Root-Vaults, between the two. */
  val ACT_V_VAULTS: IntRange = 27..29
  val ACT_V_THRONE: IntRange = 28..30
  /** Session 60: Act III, Chapter 1: Quest XI's Sunstone Approach (the Gate Captain is its top level). */
  val ACT_VI_APPROACH: IntRange = 31..34
  /** Session 61: Chapter 2: Quest XII's Clockwork Belfry (Belfry Master Corvus is its top level). */
  val ACT_VI_BELFRY: IntRange = 34..37
  /** Session 79: between those two: Quest XIII's Gilded Mews (Ysolde is their top level). */
  val ACT_VI_MEWS: IntRange = 36..38
  /** Session 65: Chapter 3, the finale: Quest XIV's Sunstone Spire Summit (Archon Solarius is its top level). */
  val ACT_VI_SUMMIT: IntRange = 37..40
  /** Session 69: Act IV, Chapter 1: Quest XV's Starfall Sanctum (Star-Seer Aelira is its top level). */
  val ACT_VII_SANCTUM: IntRange = 41..44
  /** Session 70: Chapter 2: Quest XVI's Astral Causeway (Lord Malakor is its top level). */
  val ACT_VII_CAUSEWAY: IntRange = 45..47
  /** Session 71: Chapter 3, the Act's finale: Quest XVII's Star-Crown Observatory (Aurelion is its top level). */
  val ACT_VII_OBSERVATORY: IntRange = 48..50

  /** The creature-level band of [act]'s region. */
  fun band(act: StoryAct): IntRange = when (act) {
    StoryAct.I -> ACT_I
    StoryAct.II -> ACT_II
    StoryAct.III -> ACT_III
    StoryAct.IV -> ACT_IV
  }

  /** The level an Act's region recommends on arrival (its weakest creature's level). */
  fun startLevel(act: StoryAct): Int = band(act).first

  /** The level of [act]'s boss (the band's top). */
  fun bossLevel(act: StoryAct): Int = band(act).last
}
