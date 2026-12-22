package com.example.froddom.engine

/** Session 32: how hard a phone buzzes with a [SoundCue]: [millis] long at [amplitude] (1..255). Kept short: a tap, not a rattle. */
enum class Haptic(val millis: Long, val amplitude: Int) { TICK(14, 70), THUD(24, 130), SWELL(60, 110), QUAKE(110, 190) }

/**
 * Session 32: the moments of play that make a sound. The engine only queues them ([GameEngine.cues]); the UI hands them to the
 * platform's `SoundEngine`. [volume] is its place in the mix and [gap] the least time (s) between two of the same, so a cleave
 * through a pack is one good thump instead of eight on top of each other. Session 40: every volume came down by a third or more, so
 * the foley sits under the play rather than on top of it.
 */
enum class SoundCue(val volume: Float, val gap: Float, val haptic: Haptic? = null) {
  /** A blade, paw or hammer cutting the air. */
  SWING(0.22f, 0.09f),
  /** A bolt, knife or crescent let fly. */
  LOOSE(0.24f, 0.09f),
  HIT(0.36f, 0.06f),
  SPELL(0.26f, 0.08f),
  CRIT(0.5f, 0.1f, Haptic.TICK),
  SPLINTER(0.42f, 0.07f, Haptic.THUD),
  COIN(0.24f, 0.07f),
  /** A Rare, Set or Relic piece hits the ground (or the pack). */
  LOOT(0.34f, 0.25f),
  SHRINE(0.34f, 0.4f),
  PORTAL(0.34f, 0.4f),
  GULP(0.32f, 0.2f),
  LEVEL_UP(0.46f, 0.8f, Haptic.SWELL),
  BOSS_DOWN(0.58f, 1.5f, Haptic.QUAKE),
  /** Session 39: an Ancient Waystone attuning or carrying the hero (Session 40: two quiet clicks of stone on iron, no harp). */
  WAYSTONE(0.3f, 0.4f),
  /** Session 43: a spike plate's ratchet catching as its 1.2 s warning starts: a dry mechanical click. */
  TRAP_CLICK(0.2f, 0.25f),
  /** Session 43: heavy spikes slamming up and locking: a short metallic clank. */
  TRAP_CLANK(0.32f, 0.25f),
  /** Session 55: a jackpot (Starlight Exalt, Crown-Rune, Rift Crest, any Unique) hits the ground: one clear bell, the only bright sound in the game. */
  CHASE_DROP(0.6f, 0.35f, Haptic.SWELL),
}
