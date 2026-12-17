package com.example.froddom.domain

import kotlin.random.Random

/** Who the player is: the chosen class and their custom name. */
data class HeroProfile(val name: String, val heroClass: HeroClass) {
  init {
    require(name.isNotBlank()) { "Hero name must not be blank" }
    require(name.length <= MAX_NAME_LENGTH) { "Hero name too long" }
  }

  companion object {
    const val MAX_NAME_LENGTH = 16

    /** Builds a profile from raw typed text, falling back to the class default for a blank name. */
    fun create(rawName: String, heroClass: HeroClass): HeroProfile =
      HeroProfile(sanitizeName(rawName).ifEmpty { heroClass.defaultName }, heroClass)

    /**
     * Keeps letters, digits, spaces, apostrophes and hyphens; collapses runs of spaces; trims; and
     * cuts to [MAX_NAME_LENGTH]. Returns "" if nothing usable remains.
     */
    fun sanitizeName(raw: String): String {
      val kept = raw.filter { it.isLetterOrDigit() || it == ' ' || it == '\'' || it == '-' }
      return kept.trim().replace(Regex(" {2,}"), " ").take(MAX_NAME_LENGTH).trim()
    }
  }
}

/** 🎲 Random medieval-critter names: "Sir Bramblewhisker", "Lady Nettle Mossfoot", "Old Tumbletuft". */
object NameGenerator {
  private val titles = listOf("Sir", "Dame", "Lady", "Lord", "Old", "Brother", "Sister", "Squire", "Mother", "Friar")
  private val firsts = listOf(
    "Bramble", "Nettle", "Hazel", "Thistle", "Acorn", "Rowan", "Fennel", "Clover", "Pippin", "Bracken",
    "Juniper", "Tansy", "Barley", "Wren", "Sorrel", "Tumble", "Mugwort", "Basil", "Hob", "Moss",
  )
  private val lasts = listOf(
    "whisker", "paw", "tail", "burrow", "tuft", "fur", "nose", "claw", "button", "bottom",
    "foot", "snout", "mane", "puff", "wick",
  )

  /** Teddy Bear Guardians come from the toy chest, not the hedgerow. */
  val TEDDY_NAMES = listOf("Bearium", "Sir Buttons", "Patchwork Pete", "Captain Cuddles", "Major Fluff", "Lady Thimble")

  /** A random name suited to [heroClass]: teddies get toy-chest names, everyone else critter names. */
  fun nextFor(heroClass: HeroClass, random: Random = Random.Default): String =
    if (heroClass == HeroClass.TEDDY_GUARDIAN) TEDDY_NAMES.random(random) else next(random)

  fun next(random: Random = Random.Default): String {
    repeat(20) {
      val first = firsts.random(random)
      val last = lasts.random(random)
      val name = when (random.nextInt(3)) {
        0 -> "${titles.random(random)} $first$last"
        1 -> "$first ${lasts.random(random).replaceFirstChar { it.uppercase() }}${last}"
        else -> "${titles.random(random)} $first"
      }
      if (name.length <= HeroProfile.MAX_NAME_LENGTH) return name
    }
    return "Sir ${firsts.random(random)}"
  }
}
