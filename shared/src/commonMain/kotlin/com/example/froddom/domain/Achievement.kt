package com.example.froddom.domain

import com.example.froddom.engine.Bestiary

/** Session 115: what the Achievements page can be narrowed to; [short] is what an upright phone writes on the chip. */
enum class AchievementKind(val label: String, val short: String = label) {
  VISIONS("Exploration & Visions", "Visions"), BESTIARY("Bestiary", "Beasts"), UNTOUCHED("Untouchable", "Untouched"), JUICED("Juiced Maps", "Juiced"), MILESTONES("Class & Sockets", "Heroes")
}

/**
 * Session 115: the account's achievements, whichever heroes earned them. [goal] is how far the bar goes and [count] how far along [Deeds] are; those without a [count] are feats, done in one go and noted by
 * their own name in [Deeds.feats]. Names are saved: append, never rename.
 */
enum class Achievement(val kind: AchievementKind, val title: String, val text: String, val goal: Int = 1, private val count: ((Deeds) -> Int)? = null) {
  STAR_CARTOGRAPHER(AchievementKind.VISIONS, "Star Cartographer", "Complete every Vision on the Star Chart.", StarChart.visions.size, { it.stars }),
  FULL_CLEAR(AchievementKind.VISIONS, "Nothing Left Standing", "In one Vision of Tier $FULL_CLEAR_TIER or higher, slay every creature and its Guardian."),

  FULL_BESTIARY(AchievementKind.BESTIARY, "Every Page Inked", "Defeat every beast and boss in the Bestiary.", Bestiary.entries.size, { it.pages }),

  UNTOUCHED_ABBOT(AchievementKind.UNTOUCHED, "Out of the Bone Circle", untouched("Abbot Hollowbone")),
  UNTOUCHED_BRAMBLEHEART(AchievementKind.UNTOUCHED, "Not a Scratch", untouched("Thorn-Warden Brambleheart")),
  UNTOUCHED_THALASSOR(AchievementKind.UNTOUCHED, "Dry Feet", untouched("Thalassor")),
  UNTOUCHED_MYCELIA(AchievementKind.UNTOUCHED, "Clean Lungs", untouched("Mycelia")),
  UNTOUCHED_VESPER_IX(AchievementKind.UNTOUCHED, "Ahead of the Beam", untouched("Vesper-IX")),
  UNTOUCHED_PYRRHUS(AchievementKind.UNTOUCHED, "Cool in the Noon", untouched("Pyrrhus")),
  UNTOUCHED_NYX_VAEL(AchievementKind.UNTOUCHED, "Between the Stars", untouched("Nyx-Vael")),
  UNTOUCHED_AETHERION(AchievementKind.UNTOUCHED, "Beyond the Apex", untouched("Aetherion")),

  JUICED_I(AchievementKind.JUICED, "Juiced I", juiced("Tier 1 to 5")),
  JUICED_II(AchievementKind.JUICED, "Juiced II", juiced("Tier 6 to 10")),
  JUICED_III(AchievementKind.JUICED, "Juiced III", juiced("Tier 11 to 15")),

  FOUR_CROWNS(AchievementKind.MILESTONES, "Four Paths to the Sun", "Finish ${Act3State.ACT_NUMERAL} with the Cat, the Mole, the Bear and the Weasel.", HeroClass.entries.size, { d -> HeroClass.entries.count { it.name in d.classes } }),
  THREE_JEWELS(AchievementKind.MILESTONES, "Crown Jeweller", "Have a Jewel in all three Sockets of one hero.");

  fun progress(d: Deeds): Int = if (name in d.unlocked) goal else (count?.invoke(d) ?: if (name in d.feats) 1 else 0).coerceIn(0, goal)
  fun done(d: Deeds): Boolean = name in d.unlocked || progress(d) >= goal

  companion object {
    const val CLEAR_TIER = FULL_CLEAR_TIER
    /** The fewest modifiers on the Star-Lens of a juiced map; with them goes a full tray, [StarOffering.SOCKETS] Star-Offerings. */
    const val JUICED_MODS = 6

    /** The bracket a Vision run as [plan] counts for, or null if it isn't juiced to the full. (The Celestial Apex has no bracket: it takes no lens.) */
    fun juiced(plan: RiftPlan): Achievement? =
      if (Apex.isApex(plan) || plan.modifiers.size < JUICED_MODS || plan.offerings.size < StarOffering.SOCKETS) null
      else if (plan.tier <= 5) JUICED_I else if (plan.tier <= 10) JUICED_II else JUICED_III
  }
}

private const val FULL_CLEAR_TIER = 10
private fun untouched(boss: String) = "Defeat $boss without being struck by any attack shown on the ground beforehand."
private fun juiced(tiers: String) = "Complete a $tiers Vision with 6 modifiers on its Star-Lens and 3 Star-Offerings burned."

/**
 * Session 115: what the account has done, all its heroes together, kept under [KEY] beside the Shared Stash. It only ever grows: a deleted hero's deeds stay, and a backup's are added to it. Names this version doesn't
 * know are kept.
 */
data class Deeds(
  /** Visions completed ([Vision.id]), creatures felled (their type's name), classes past Act III, feats ([Achievement] names) and achievements already given. */
  val visions: Set<String> = emptySet(), val beasts: Set<String> = emptySet(), val classes: Set<String> = emptySet(), val feats: Set<String> = emptySet(), val unlocked: Set<String> = emptySet(),
) {
  operator fun plus(o: Deeds): Deeds = if (o.within(this)) this else
    Deeds(visions + o.visions, beasts + o.beasts, classes + o.classes, feats + o.feats, unlocked + o.unlocked)
  private fun within(d: Deeds) = d.visions.containsAll(visions) && d.beasts.containsAll(beasts) && d.classes.containsAll(classes) && d.feats.containsAll(feats) && d.unlocked.containsAll(unlocked)

  val stars: Int get() = StarChart.visions.count { it.id in visions }
  val pages: Int get() = Bestiary.entries.count { it.type.name in beasts }
  val earned: Int get() = Achievement.entries.count { it.name in unlocked }

  /** These deeds with every achievement they have earned given, and those that are new. */
  fun settled(): Pair<Deeds, List<Achievement>> {
    val fresh = Achievement.entries.filter { it.name !in unlocked && it.done(this) }
    return (if (fresh.isEmpty()) this else copy(unlocked = unlocked + fresh.map { it.name })) to fresh
  }

  fun encode(): String = fields.joinToString(";") { (k, of) -> "$k=" + of(this).sorted().joinToString(",") }

  companion object {
    const val KEY = "account_deeds"
    private val fields: List<Pair<String, (Deeds) -> Set<String>>> =
      listOf("visions" to { it.visions }, "beasts" to { it.beasts }, "classes" to { it.classes }, "feats" to { it.feats }, "unlocked" to { it.unlocked })

    fun decode(text: String?): Deeds {
      val parts = text.orEmpty().split(';').associate { it.substringBefore('=').trim() to it.substringAfter('=', "").split(',').map { n -> n.trim() }.filter { n -> n.isNotEmpty() }.toSet() }
      fun of(k: String) = parts[k].orEmpty()
      return Deeds(of("visions"), of("beasts"), of("classes"), of("feats"), of("unlocked"))
    }

    fun feat(a: Achievement) = Deeds(feats = setOf(a.name))

    /** What [h]'s own save proves, also from before achievements were kept. */
    fun of(h: HeroState): Deeds = Deeds(
      visions = h.chart.lit,
      beasts = Bestiary.entries.filter { Bestiary.discovered(h, it.type) }.mapTo(HashSet()) { it.type.name },
      classes = if (StashTab.completedActs(h) >= 3) setOf(h.heroClass.name) else emptySet(),
      feats = if (PassiveTree.sockets.all { it.id in h.runes && it.open(h.passives) }) setOf(Achievement.THREE_JEWELS.name) else emptySet(),
    )
  }
}
