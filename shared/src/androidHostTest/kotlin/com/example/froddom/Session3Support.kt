package com.example.froddom

import com.example.froddom.domain.Equipment
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.SealKey
import com.example.froddom.domain.Slot
import com.example.froddom.domain.Stats
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.QuestState
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Vec2

/** Shared helpers for the Session 3 tests. */
/**
 * A test hero. Pre-Session-8 tests exercise the lairs themselves, so by default the hero already holds
 * every Lair Seal Key; `Session8Test` passes `keys = false` to test the Wing Warden gate.
 */
internal fun hero(heroClass: HeroClass = HeroClass.PALADIN, level: Int = 1, keys: Boolean = true) =
  HeroState(HeroProfile.create("Tester", heroClass), level = level, sealKeys = if (keys) SealKey.entries.toSet() else emptySet())

/** Session 89: the same hero with a charm of [hp] more Max HP, to stand in a fight without falling. */
internal fun HeroState.unkillable(hp: Int = 5_000_000) =
  copy(equipment = Equipment(mapOf(Slot.AMULET to Item(
    1L, "Charm", Slot.AMULET, Rarity.RARE, 20, Stats(maxHp = hp), emptyList(),
  ))))

/** A hero who has finished the Briar Hollow quest (crypt open). */
internal fun veteranHero(level: Int = 12, heroClass: HeroClass = HeroClass.PALADIN) =
  hero(heroClass, level).copy(quest = QuestState(QuestStage.COMPLETE, QuestState.REQUIRED_KILLS, true))

/** An engine with plain (non-champion) creatures, so tests decide who is a champion. */
internal fun plainEngine(h: HeroState = hero(), seed: Long = 7L) = GameEngine(h, seed = seed, championOdds = ChampionOdds.NONE)

/**
 * Session 8 regions are multi-wing, so a straight-line walk no longer reaches a deep landmark: set the
 * hero down a short step from [target] (same zone) and walk the last stretch.
 */
internal fun GameEngine.hopNear(target: Vec2) {
  placeHero(target + Vec2(1.4f, 0.4f))
  walk(target)
}

internal fun GameEngine.walk(target: Vec2, maxFrames: Int = 3000) {
  repeat(maxFrames) {
    val d = target - pos
    if (d.length < 0.15f) return
    update(1 / 60f, d.normalized(), attackHeld = false)
  }
}

internal fun GameEngine.idle(frames: Int) = repeat(frames) { update(1 / 60f, Vec2.ZERO, attackHeld = false) }

/** Moves every creature (except [except]) far away and stuns it, so a test controls who is in range. */
internal fun GameEngine.park(except: Set<Int> = emptySet()) {
  enemies.forEach { if (it.id !in except) { it.pos = Vec2(70f, 37f); it.stunTimer = 999f } }
}

/** Walks out of town to a quiet spot on the Briar trail (skills work outside the safe zone). */
internal fun GameEngine.toTheHollow(): Vec2 {
  park()
  val spot = Vec2(26f, 20f)
  walk(spot)
  return spot
}

/** Session 4: a hero who has turned in the first two quests (Foundry quest on offer). */
internal fun endgameHero(level: Int = 18, heroClass: HeroClass = HeroClass.PALADIN) =
  veteranHero(level, heroClass).copy(
    abbeyQuest = com.example.froddom.domain.AbbeyQuestState(QuestStage.COMPLETE, com.example.froddom.domain.AbbeyQuestState.REQUIRED_KILLS, true),
  )

/** Session 75: this hero past the end of Act III (the Rift Stone wakes, Tiers 1–4), or with [aurelion] of Act IV (Tiers 5–15 and the Star Chart). */
internal fun HeroState.riftsOpen(aurelion: Boolean = true) =
  copy(act3 = act3.copy(solariusSlain = true), act4 = act4.copy(entered = act4.entered || aurelion, aurelionSlain = aurelion))

/** Session 55: offers a Rift at [tier]: a free one, or (Tiers 5–15) one opened with a Rift Crest carrying [mods]. */
internal fun GameEngine.offerRift(tier: Int, mods: List<com.example.froddom.domain.RiftModifier> = emptyList()): com.example.froddom.domain.RiftPlan {
  if (tier <= com.example.froddom.domain.Rifts.GATE_TIER) return selectRiftTier(tier)
  check(insertCrest(giveCrest(tier, mods).id)) { "the altar refused a Tier $tier Crest: ${events.lastOrNull()}" }
  return riftPlan!!
}

/** Session 100: the version as the APK's `versionCode` counts it: 0.99 is 99, 1.00 is 100. */
internal fun versionStep(root: java.io.File): Int =
  Regex("froddom.version=(\\d+)\\.(\\d+)").find(java.io.File(root, "gradle.properties").readText())!!.destructured.let { (major, minor) -> major.toInt() * 100 + minor.toInt() }
