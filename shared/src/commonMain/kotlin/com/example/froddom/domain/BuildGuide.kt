package com.example.froddom.domain

/**
 * Session 94: one way to build a class: where each passive point goes from Level 2 to 50, shown on the Passive Web as a Build Suggestion. The balance bot
 * (`sim/BuildPresets.kt`) spends its points by the same [path], so what is suggested is what is benchmarked.
 *
 * A node's id stands once per rank. Every path fills its core branches first and then its [masteries], from about Level 37.
 */
class BuildGuide(val id: String, val name: String, val heroClass: HeroClass, val keystones: Set<Keystone>, val summary: String, path: String) {
  val path: List<String> = path.trim().split(Regex("\\s+"))

  /** The Endgame Masteries it takes, the more important first, and the ranks in each. */
  val masteries: List<Pair<PassiveNode, Int>> = this.path.mapNotNull { PassiveTree.node(it)?.takeIf { n -> n.mastery } }.groupingBy { it }.eachCount().toList()

  /** The level at which the first point goes into a Mastery. */
  val masteryLevel: Int get() = path.indexOfFirst { PassiveTree.node(it)?.mastery == true } + 2

  /** [name] without its class, which every guide on the panel shares. */
  val shortName: String get() = name.substringAfter(' ')

  /**
   * Where [hero]'s next point should go: the first step of the path they haven't taken and can reach. A hero who strayed from it is led back by the road that is open
   * to them. Null once nothing of it is left to take. It is told even while no point is there to spend.
   */
  fun next(hero: HeroState): String? {
    val asked = HashMap<String, Int>()
    return path.firstOrNull { id ->
      val rank = asked.getOrElse(id) { 0 } + 1
      asked[id] = rank
      hero.rank(id) < rank && PassiveTree.canAllocate(id, hero.passives, 1, hero.passiveRanks, hero.heroClass)
    }
  }

  /** How many of the path's points [hero] has spent on it. */
  fun taken(hero: HeroState): Int = path.groupingBy { it }.eachCount().entries.sumOf { (id, ranks) -> minOf(hero.rank(id), ranks) }
}

object BuildGuides {
  private val BEAR = HeroClass.TEDDY_GUARDIAN
  private val CAT = HeroClass.PALADIN
  private val MOLE = HeroClass.WARLOCK
  private val WEASEL = HeroClass.WEASEL_SKIRMISHER

  /** [n] ranks of each. */
  private fun ranks(vararg masteries: Pair<String, Int>) = masteries.joinToString(" ", " ") { (id, n) -> List(n) { id }.joinToString(" ") }

  val ALL: List<BuildGuide> = listOf(
    BuildGuide(
      "bear_ironclad_bastion", "Bear Ironclad Bastion", BEAR, setOf(Keystone.IRONCLAD_BASTION, Keystone.IRON_STUFFING),
      "The slow wall: two Keystones that soften every blow. Roar, Cyclone, and leap out of slams.",
      "g1 g2 g3 g4 g5 g6 g7 g8 gk mk1 mc2 mc2 mc2 v1 v3 v4 v2 v7 v8 v5 v6 s1 s3 s4 s2 s7 mc1 mc1 mc1 pc1 pc1 pc1 s5 s6 s8" + ranks("bear2" to 8, "bear1" to 6),
    ),
    BuildGuide(
      "bear_bloodthirsty_berserker", "Bear Bloodthirsty Berserker", BEAR, setOf(Keystone.BLOODTHIRSTY_VANGUARD),
      "Fast paws and Life on Hit. Hits hardest below half life, and takes more from every blow.",
      "g1 g2 g3 g4 s1 s2 s3 s4 s5 s7 mc1 mk2 mc1 mc1 g8 g7 v1 v3 v4 v8 s8 pc2 pc2 pc2 s6 mc2 mc2 mc2 g5 v2 v7 v6 pc1 pc1 pc1" + ranks("bear1" to 8, "bear3" to 6),
    ),
    BuildGuide(
      "bear_righteous_bulwark", "Bear Righteous Bulwark", BEAR, setOf(Keystone.RIGHTEOUS_BULWARK),
      "Shield in paw: every block mends 4% of Max HP and throws the blow back.",
      "g1 g2 g4 v1 v2 v3 v4 v5 v6 v7 v8 vk g8 g3 mc2 mc2 mc2 g6 g5 g7 pc1 pc1 pc1 s1 s3 s4 s2 s6 s7 mc1 mc1 mc1 s5 s8 pc2" + ranks("bear2" to 8, "bear1" to 6),
    ),
    BuildGuide(
      "bear_bulwark_vanguard_hybrid", "Bear Bulwark-Vanguard Hybrid", BEAR, setOf(Keystone.RIGHTEOUS_BULWARK, Keystone.BLOODTHIRSTY_VANGUARD),
      "Blocks and reflects while healthy, then fights on as the Berserker below half life.",
      "v1 v2 v3 v4 v5 v6 v7 v8 vk g1 g2 g3 g4 s1 s2 s3 s4 s5 s6 s7 mc1 mk2 mc1 mc1 g8 mc2 mc2 mc2 g5 g7 g6 s8 pc2 pc2 pc2" + ranks("bear1" to 8, "bear2" to 6),
    ),
    BuildGuide(
      "cat_bulwark", "Cat Righteous Bulwark", CAT, setOf(Keystone.RIGHTEOUS_BULWARK),
      "Hold the Sanctuary Ward and let them come: blocks heal you and strike back.",
      "v1 v3 v4 v2 v5 v7 vk v8 g1 g3 g4 g8 v6 mc2 mc2 mc2 g2 g6 pc1 pc1 pc1 g5 g7 s1 s3 s4 s2 s6 s7 s5 mc1 mc1 mc1 s8 pc2" + ranks("cat2" to 8, "cat1" to 6),
    ),
    BuildGuide(
      "cat_hawk", "Cat Deadeye Hawk", CAT, setOf(Keystone.DEADEYE_HAWK),
      "Critical Strikes are everything. Line foes up for the crescent and Lance, and keep the dash for slams.",
      "v1 v3 v4 v8 pc1 pc1 pc1 pk1 v6 s1 s2 s4 s6 s3 g1 g3 g4 g8 v2 v7 s8 pc2 pc2 pc2 mc2 mc2 mc2 g2 g5 g7 s7 mc1 mc1 mc1 lc1" + ranks("cat1" to 8, "cat3" to 6),
    ),
    BuildGuide(
      "mole_arcanist", "Mole Overcharged Arcanist", MOLE, setOf(Keystone.OVERCHARGED_ARCANIST),
      "Skills hit 25% harder and burn your own life. Hex and pierce from range, Siphon when hurt.",
      "h1 h2 h4 h8 h3 g1 g3 g4 g8 lc2 lc2 lc2 lk2 h6 v1 v2 v4 v7 g2 g5 g7 mc2 mc2 mc2 v3 s1 s2 s4 s8 h5 h7 lc1 lc1 lc1 v5" + ranks("mole2" to 8, "mole1" to 6),
    ),
    BuildGuide(
      "mole_conduit", "Mole Lantern Conduit", MOLE, setOf(Keystone.LANTERN_CONDUIT),
      "Every skill heals and costs less mana, so keep Hex, Siphon and Blink all moving.",
      "h1 h2 h4 h8 v1 v2 v4 v7 lc1 lc1 lc1 lk1 g1 g3 g4 g8 h3 h6 lc2 lc2 lc2 mc2 mc2 mc2 g2 g5 g7 v5 v3 h7 h5 s1 s2 s4 s8" + ranks("mole3" to 8, "mole1" to 6),
    ),
    BuildGuide(
      "mole_overcharge", "Mole Eldritch Overcharge", MOLE, setOf(Keystone.ELDRITCH_OVERCHARGE),
      "Stay above half mana for 15% more damage: live off Void Bolts and spend skills with care.",
      "h1 h2 h4 h8 hk h3 g1 g3 g4 g8 h6 h5 v1 v2 v4 v7 lc2 lc2 lc2 h7 g2 g5 g7 mc2 mc2 mc2 lc1 lc1 lc1 v5 v3 s1 s2 s4 s8" + ranks("mole1" to 8, "mole2" to 6),
    ),
    BuildGuide(
      "weasel_shadow", "Weasel Shadow-Step", WEASEL, setOf(Keystone.SHADOW_STEP_SKIRMISHER),
      "Lunge through every pack: each one opens 3 s of 25% more damage.",
      "s1 s3 s4 s8 g1 g3 g4 g8 pc2 pc2 pc2 pk2 v1 v3 v4 v8 s2 s7 mc1 mc1 mc1 mc2 mc2 mc2 g2 g5 g7 s6 v6 v2 v7 pc1 pc1 pc1 v5" + ranks("weasel1" to 8, "weasel2" to 6),
    ),
    BuildGuide(
      "weasel_hawk", "Weasel Deadeye Hawk", WEASEL, setOf(Keystone.DEADEYE_HAWK),
      "Cloak, then strike: a sure crit that lands 30% harder. Quick, deadly and thin-skinned.",
      "s1 s2 s4 s3 v1 v3 v4 v8 pc1 pc1 pc1 pk1 s6 v6 g1 g3 g4 g8 s8 pc2 pc2 pc2 mc2 mc2 mc2 s7 mc1 mc1 mc1 g2 g5 g7 v2 v7 v5" + ranks("weasel1" to 8, "weasel3" to 6),
    ),
    BuildGuide(
      "weasel_scavenger", "Weasel Swift Scavenger", WEASEL, setOf(Keystone.SWIFT_SCAVENGER),
      "The farmer: loot flies to you, and every kill quickens your feet towards the next pack.",
      "s1 s3 s4 s8 sk g1 g3 g4 g8 v1 v3 v4 v8 s2 s7 mc1 mc1 mc1 mc2 mc2 mc2 pc2 pc2 pc2 g2 g5 g7 s6 v6 v2 v7 pc1 pc1 pc1 v5" + ranks("weasel1" to 8, "weasel2" to 6),
    ),
  )

  fun of(id: String?): BuildGuide? = ALL.firstOrNull { it.id == id }
  fun forClass(c: HeroClass): List<BuildGuide> = ALL.filter { it.heroClass == c }
}
