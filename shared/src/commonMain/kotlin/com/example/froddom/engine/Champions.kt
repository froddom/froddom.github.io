package com.example.froddom.engine

import kotlin.random.Random

/** Champion tiers: Magic packs (blue aura) and Named Rares (golden-crimson ring, Session 34). */
enum class MonsterRank(val displayName: String, val hpMultiplier: Float, val damageMultiplier: Float, val xpMultiplier: Float, val color: Long) {
  NORMAL("Normal", 1f, 1f, 1f, 0xFFFFFFFF),
  MAGIC("Magic", 1.7f, 1.2f, 2.2f, 0xFF6FA8FF),
  RARE("Rare", 3.0f, 1.4f, 4.5f, 0xFFFFD23A),
}

/** Champion combat modifiers. Magic packs share one; Named Rares roll two or three. */
enum class MonsterMod(val displayName: String, val epithet: String, val color: Long) {
  MOLTEN("Molten", "the Molten", 0xFFFF7A2A),
  ARCANE("Arcane", "the Starlit", 0xFF9C7BFF),
  CHILLING("Chilling", "the Frostbitten", 0xFF8FDCFF),
  EXTRA_FAST("Extra Fast", "the Quick", 0xFFFFF07A),
  VAMPIRIC("Vampiric", "the Bloodsipper", 0xFFE0405A),
  ;

  companion object {
    const val FAST_MOVE = 1.45f
    const val FAST_COOLDOWN = 0.65f
    /** Fraction of the damage a Vampiric hit deals that heals the attacker. */
    const val VAMPIRIC_LEECH = 0.8f
    const val CHILL_SECONDS = 2f
    /** Move-speed multiplier while Chilled. */
    const val CHILL_SLOW = 0.65f
  }
}

/** Per-spawn-group odds of a Magic pack or a Named Rare. */
data class ChampionOdds(val magicPack: Float, val rare: Float) {
  companion object {
    /** Session 6: 7% Magic packs and 2.5% Named Rares (were 18% / 10%), so champions are memorable. */
    val DEFAULT = ChampionOdds(magicPack = 0.07f, rare = 0.025f)
    val NONE = ChampionOdds(0f, 0f)
  }
}

/** Champion rolling and naming. Pure; randomness is injected. */
object Champions {
  /** Creatures whose homes are this close share a pack (and a Magic modifier). */
  const val PACK_RADIUS = 4.5f
  const val TRAIL_INTERVAL = 0.4f
  const val TRAIL_SECONDS = 2.6f
  const val TRAIL_RADIUS = 0.55f
  const val NOVA_FUSE = 1.0f
  const val NOVA_RADIUS = 2.4f
  const val ORB_INTERVAL = 4f
  const val ORB_SECONDS = 6f
  const val ORB_SPEED = 1.7f
  const val ORB_RADIUS = 0.9f
  const val ORB_PULSE = 0.9f
  /**
   * Session 6 lethal floors: a Molten death nova lands for this × the champion's damage (was 2×), and
   * flame-trail burns and Arcane orb pulses for this share of it (was 0.6) — about double before.
   */
  const val NOVA_DAMAGE = 4f
  const val TRAIL_DAMAGE = 1.2f
  const val ORB_DAMAGE = 1.2f

  private val GIVEN = listOf(
    "Snotwhisker", "Mudgrub", "Thistlebum", "Gristlechop", "Muckpaw", "Sootfang", "Wartnose", "Rotwhisker", "Grubgnaw", "Bramblebelly",
  )
  private val TITLES = listOf("Baroness", "Lord", "Old Mother", "Sir", "Duchess", "Abbess", "Count", "Squire")
  private val SURNAMES = listOf("Bog-Rot", "Mildew", "Thornback", "Gloomwort", "Mossgrave", "Fungleaf", "Ditchwater", "Grimsoot")

  /** "Snotwhisker the Molten" (named for its first modifier) or "Baroness Bog-Rot". */
  fun rareName(random: Random, mods: List<MonsterMod>): String =
    if (mods.isNotEmpty() && random.nextBoolean()) "${GIVEN.random(random)} ${mods.first().epithet}"
    else "${TITLES.random(random)} ${SURNAMES.random(random)}"

  /** [count] distinct modifiers. */
  fun rollMods(random: Random, count: Int): List<MonsterMod> = MonsterMod.entries.shuffled(random).take(count)

  /**
   * An elite camp (Session 4): either a Named Rare leading a Magic-pack escort that shares one of its
   * modifiers, or a plain Magic pack. Always champions.
   */
  fun promoteElite(pack: List<Enemy>, random: Random) {
    if (pack.isEmpty()) return
    if (random.nextFloat() < ELITE_RARE_CHANCE) {
      val mods = rollMods(random, 2 + random.nextInt(2))
      pack.first().promote(MonsterRank.RARE, mods, rareName(random, mods))
      pack.drop(1).forEach { it.promote(MonsterRank.MAGIC, listOf(mods.first())) }
    } else {
      val mod = rollMods(random, 1)
      pack.forEach { it.promote(MonsterRank.MAGIC, mod) }
    }
  }

  /** Session 6: an elite camp is led by a Named Rare 25% of the time (was 45%); otherwise a Magic pack. */
  const val ELITE_RARE_CHANCE = 0.25f

  /**
   * Rolls champions over [enemies] (bosses excluded): creatures are grouped into packs by home
   * distance, then each pack may become a Magic pack (one shared modifier) or have its leader
   * become a Named Rare with 2–3 modifiers. Everyone else is reset to normal.
   */
  fun roll(enemies: List<Enemy>, odds: ChampionOdds, random: Random) {
    val pending = enemies.filter { !it.type.isBoss && !it.type.isWarden && !it.minion }.toMutableList()
    pending.forEach { it.promote(MonsterRank.NORMAL) }
    while (pending.isNotEmpty()) {
      val lead = pending.removeAt(0)
      val pack = listOf(lead) + pending.filter { it.home.dist(lead.home) < PACK_RADIUS && it.type.zone == lead.type.zone }
      pending.removeAll(pack)
      val r = random.nextFloat()
      when {
        r < odds.rare -> {
          val mods = rollMods(random, 2 + random.nextInt(2))
          lead.promote(MonsterRank.RARE, mods, rareName(random, mods))
        }
        r < odds.rare + odds.magicPack -> {
          val mod = rollMods(random, 1)
          pack.forEach { it.promote(MonsterRank.MAGIC, mod) }
        }
      }
    }
  }
}
