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
   * Where [hero]'s next point should go: the first step of the path they haven't taken, or, if they strayed and it doesn't join the nodes they hold, the first node of the
   * shortest road there ([roadTo]), so it can always be taken. A step that no road leads to (its rival Keystone is held) is passed over. Null once nothing of the path is
   * left to take. It is told even while no point is there to spend.
   */
  fun next(hero: HeroState): String? {
    val asked = HashMap<String, Int>()
    return path.firstNotNullOfOrNull { id ->
      val rank = asked.getOrElse(id) { 0 } + 1
      asked[id] = rank
      if (hero.rank(id) < rank) roadTo(id, hero) else null
    }
  }

  /**
   * Session 104: the first node to take on the shortest road to [target]: itself where it joins what [hero] holds. Of two roads as short, the one over the path's own nodes. No road
   * leads through a Keystone, which changes how a hero fights, or a Mastery, where none goes on; a Mastery is reached by its Capstone. Null if there is none.
   */
  private fun roadTo(target: String, hero: HeroState): String? {
    fun open(id: String) = PassiveTree.canAllocate(id, hero.passives, 1, hero.passiveRanks, hero.heroClass)
    if (open(target)) return target
    val node = PassiveTree.node(target) ?: return null
    if (target in hero.passives || PassiveTree.lockedBy(target, hero.passives) != null || node.mastery && node.heroClass != hero.heroClass) return null
    node.requires?.let { return if (it in hero.passives) null else roadTo(it, hero) }
    val seen = hashSetOf(target)
    var edge = listOf(target)
    while (edge.isNotEmpty()) {
      edge = edge.flatMap { PassiveTree.neighbours(it) }.filter { PassiveTree.node(it)?.keystone == null && it !in hero.passives && seen.add(it) }
      edge.filter(::open).minByOrNull { if (it in path) 0 else 1 }?.let { return it }
    }
    return null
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
    // The three-socket builds: one Keystone of each outer pair, for a Crown-Rune in every Jewel Socket.
    BuildGuide(
      "bear_threefold_crown", "Bear Threefold Crown", BEAR, setOf(Keystone.RIGHTEOUS_BULWARK, Keystone.IRONCLAD_BASTION, Keystone.DEADEYE_HAWK, Keystone.OVERCHARGED_ARCANIST),
      "Three Jewel Sockets: a shield-bearer whose Crown-Runes, sure crits and burning Cyclone make up for the slow paws.",
      "g1 g2 g4 v1 v2 v3 v4 v5 v6 v7 v8 vk g8 g3 mc2 mc2 mc2 mk1 g6 g5 g7 pc1 pc1 pc1 s1 s3 s4 s7 mc1 mc1 mc1 s8 pk1 lc2 lk2" + ranks("bear2" to 8, "bear1" to 6),
    ),
    BuildGuide(
      "cat_threefold_crown", "Cat Threefold Crown", CAT, setOf(Keystone.RIGHTEOUS_BULWARK, Keystone.IRONCLAD_BASTION, Keystone.DEADEYE_HAWK, Keystone.OVERCHARGED_ARCANIST),
      "Three Jewel Sockets: the Bulwark's blocks, with a rune behind every slash and a Lance that burns.",
      "v1 v3 v4 v2 v5 v7 vk v8 g1 g3 g4 g8 v6 mc2 mc2 mc2 mk1 g2 g6 pc1 pc1 pc1 g5 g7 s1 s3 s4 s7 mc1 mc1 mc1 s8 pk1 lc2 lk2" + ranks("cat2" to 8, "cat1" to 6),
    ),
    BuildGuide(
      "mole_threefold_crown", "Mole Threefold Crown", MOLE, setOf(Keystone.ELDRITCH_OVERCHARGE, Keystone.IRONCLAD_BASTION, Keystone.DEADEYE_HAWK, Keystone.OVERCHARGED_ARCANIST),
      "Three Jewel Sockets: Void Bolts from above half mana, a thicker hide, and crits that land 30% harder.",
      "h1 h2 h4 h8 hk h3 g1 g3 g4 g8 h6 h5 v1 v2 v4 v7 lc2 lc2 lc2 lk2 h7 g7 g5 mc2 mc2 mc2 mk1 lc1 lc1 lc1 s1 s2 s4 pc1 pk1" + ranks("mole1" to 8, "mole2" to 6),
    ),
    BuildGuide(
      "weasel_threefold_crown", "Weasel Threefold Crown", WEASEL, setOf(Keystone.IRONCLAD_BASTION, Keystone.DEADEYE_HAWK, Keystone.OVERCHARGED_ARCANIST),
      "Three Jewel Sockets: the Hawk in a harder pelt, with a rune for every fang.",
      "s1 s2 s4 s3 v1 v3 v4 v8 pc1 pc1 pc1 pk1 s6 v6 g1 g3 g4 g8 s8 pc2 pc2 pc2 mc2 mc2 mc2 mk1 s7 mc1 mc1 mc1 g7 g5 v7 lc2 lk2" + ranks("weasel1" to 8, "weasel3" to 6),
    ),
  )

  fun of(id: String?): BuildGuide? = ALL.firstOrNull { it.id == id }
  fun forClass(c: HeroClass): List<BuildGuide> = ALL.filter { it.heroClass == c }
}
