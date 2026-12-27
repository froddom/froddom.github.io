package com.example.froddom.domain

enum class PassiveBranch(val displayName: String, val color: Long) {
  VALOR("Paladin Valor", 0xFFFFB13B),
  HEXCRAFT("Warlock Hexcraft", 0xFFB07CFF),
  SWIFTNESS("Wayfarer Swiftness", 0xFF5FD38A),
  STUFFING("Stuffing & Grit", 0xFFE88AA0),
  /** Session 53: the three themes of the outer Mastery Ring. */
  MARTIAL("Martial Mastery", 0xFFE8694A),
  PRECISION("Precision Mastery", 0xFF6FC8E8),
  LANTERN("Arcane & Lantern Mastery", 0xFFF2D66B),
}

/**
 * The Major Keystones: four at the inner web's corners and (Session 53) three opposing pairs on the outer Mastery Ring, where taking one
 * locks its [rival]. Each is build-defining: a strong rule change
 * (applied by the engine) paired with a drawback in its node's [PassiveNode.bonus].
 */
enum class Keystone(val nodeId: String, val displayName: String, val description: String) {
  RIGHTEOUS_BULWARK(
    "vk", "Righteous Bulwark",
    "Blocking a hit heals 4% of max HP and hurls the whole blow back at the attacker.",
  ),
  ELDRITCH_OVERCHARGE(
    "hk", "Eldritch Overcharge",
    "+15% damage while above half mana, but every skill costs 50% more mana.",
  ),
  SWIFT_SCAVENGER(
    "sk", "Swift Scavenger",
    "Gold, shards and orbs fly to you from 2.5× as far, +25% item rarity, and kills grant 2 s of +20% move speed.",
  ),
  IRON_STUFFING(
    "gk", "Iron Stuffing",
    "Take 15% less damage from every hit and shrug off Chill.",
  ),
  IRONCLAD_BASTION(
    "mk1", "Ironclad Bastion",
    "Take 18% less damage from every hit, but deal 10% less damage.",
  ),
  BLOODTHIRSTY_VANGUARD(
    "mk2", "Bloodthirsty Vanguard",
    "+12% damage, or +30% while below half HP, but take 12% more damage from every hit.",
  ),
  DEADEYE_HAWK(
    "pk1", "Deadeye Hawk",
    "Critical Strikes hit 30% harder, but every other hit lands 10% softer.",
  ),
  SHADOW_STEP_SKIRMISHER(
    "pk2", "Shadow-Step Skirmisher",
    "Your movement skill grants +25% damage for 3 s.",
  ),
  LANTERN_CONDUIT(
    "lk1", "Lantern Conduit",
    "Skills cost 35% less mana, and each one heals 2% of max HP (basic attacks don't).",
  ),
  OVERCHARGED_ARCANIST(
    "lk2", "Overcharged Arcanist",
    "Skills hit 25% harder, but each one burns 3% of max HP (never your last). Basic attacks do neither.",
  ),
  ;

  /** Session 53: the opposing Keystone that this one locks, and is locked by (null for the four inner ones). */
  val rival: Keystone?
    get() = when (this) {
      IRONCLAD_BASTION -> BLOODTHIRSTY_VANGUARD
      BLOODTHIRSTY_VANGUARD -> IRONCLAD_BASTION
      DEADEYE_HAWK -> SHADOW_STEP_SKIRMISHER
      SHADOW_STEP_SKIRMISHER -> DEADEYE_HAWK
      LANTERN_CONDUIT -> OVERCHARGED_ARCANIST
      OVERCHARGED_ARCANIST -> LANTERN_CONDUIT
      else -> null
    }

  companion object {
    const val BULWARK_HEAL = 0.04f
    const val OVERCHARGE_DAMAGE = 1.15f
    const val OVERCHARGE_MANA_COST = 1.5f
    const val SCAVENGER_PICKUP = 2.5f
    const val SCAVENGER_MAGIC_FIND = 25
    const val SCAVENGER_HASTE_PCT = 20
    const val SCAVENGER_HASTE_SECONDS = 2f
    const val IRON_DAMAGE_TAKEN = 0.85f
    const val BASTION_DAMAGE_TAKEN = 0.82f
    const val BASTION_DAMAGE = 0.9f
    const val VANGUARD_DAMAGE = 1.12f
    const val VANGUARD_BLOODIED_DAMAGE = 1.3f
    const val VANGUARD_DAMAGE_TAKEN = 1.12f
    const val HAWK_CRIT = 1.3f
    const val HAWK_PLAIN = 0.9f
    const val STEP_DAMAGE = 1.25f
    const val STEP_SECONDS = 3f
    const val CONDUIT_MANA_COST = 0.65f
    const val CONDUIT_HEAL = 0.02f
    const val ARCANIST_DAMAGE = 1.25f
    const val ARCANIST_BURN = 0.03f

    fun of(nodeId: String): Keystone? = entries.firstOrNull { it.nodeId == nodeId }
  }
}

/**
 * One node of the passive web. [x] / [y] are normalised layout coordinates for the UI: 0..1 for the inner web, a little beyond it on every
 * side for the outer ring ([outer]). A Capstone takes up to [maxRank] points, and [bonus] is what each rank gives.
 * [root] nodes touch the web's centre and can always be taken first; [keystone] nodes sit at the
 * outer corners.
 */
data class PassiveNode(
  val id: String,
  val name: String,
  val branch: PassiveBranch,
  val bonus: Stats,
  val x: Float,
  val y: Float,
  val root: Boolean = false,
  val keystone: Keystone? = null,
  val outer: Boolean = false,
  val maxRank: Int = 1,
  /** Session 54: a [JewelSocket]'s place on the web, not a passive: it takes no point. */
  val socket: Boolean = false,
  /** Session 94: an Endgame Mastery belongs to this class alone ... */
  val heroClass: HeroClass? = null,
  /** ... and opens once this node (a Capstone of the ring) is allocated. */
  val requires: String? = null,
) {
  val mastery: Boolean get() = requires != null
}

/**
 * Session 54: a Jewel Socket on the ring's rim, between two rival Keystones: allocating either one ([beside]) opens it. A [CrownRune] set in it
 * amplifies the allocated passives [within] [PassiveTree.SOCKET_RADIUS]. Its id is persisted.
 */
data class JewelSocket(val node: PassiveNode, val beside: List<Keystone>, val within: List<PassiveNode>) {
  val id: String get() = node.id
  fun open(allocated: Set<String>): Boolean = beside.any { it.nodeId in allocated }
}

/**
 * The 36-node, 4-branch passive web: nine nodes per quadrant around the centre, ending in a Major
 * Keystone at each outer corner. A node can be allocated when the hero has a point to spend, does
 * not already own it, and it is a root or links to a node they own. Node ids are persisted in
 * saves: never rename one (positions are layout only and may move).
 *
 * Session 53: the Act II Mastery Ring wraps it with 12 more nodes ([outerNodes]): six Capstones of [CAPSTONE_RANKS] ranks and three pairs of
 * opposing Keystones ([Keystone.rival]). Each Capstone hangs off the inner web's rim; each outer Keystone is reached through a Capstone.
 *
 * Session 94: each class has three Endgame Masteries of [MASTERY_RANKS] ranks more ([masteries]), on the ring by its home corner. A hero sees only their own
 * ([nodesFor]); [nodes] and [links] are the web every class shares.
 */
object PassiveTree {
  /** Normalised centre of the web, where the four roots meet. */
  const val CENTER_X = 0.5f
  const val CENTER_Y = 0.5f

  /** Upper-left-quadrant layout (distance from the centre in x and y), mirrored per branch. Index = node number − 1. */
  private val TEMPLATE = listOf(
    0.10f to 0.11f, // 1 root
    0.20f to 0.28f, // 2
    0.29f to 0.14f, // 3
    0.31f to 0.32f, // 4
    0.08f to 0.42f, // 5 (toward the neighbouring branch above/below)
    0.44f to 0.10f, // 6 (toward the neighbouring branch beside)
    0.22f to 0.45f, // 7
    0.45f to 0.27f, // 8
    0.44f to 0.45f, // keystone
  )

  private fun signs(b: PassiveBranch): Pair<Float, Float> = when (b) {
    PassiveBranch.VALOR -> -1f to -1f
    PassiveBranch.HEXCRAFT -> 1f to -1f
    PassiveBranch.SWIFTNESS -> -1f to 1f
    PassiveBranch.STUFFING -> 1f to 1f
    else -> error("$b lies on the outer ring")
  }

  private fun n(id: String, name: String, branch: PassiveBranch, slot: Int, bonus: Stats): PassiveNode {
    val (dx, dy) = TEMPLATE[slot - 1]
    val (sx, sy) = signs(branch)
    return PassiveNode(
      id, name, branch, bonus, CENTER_X + sx * dx, CENTER_Y + sy * dy, root = slot == 1, keystone = Keystone.of(id),
    )
  }

  val innerNodes: List<PassiveNode> = run {
    val v = PassiveBranch.VALOR
    val h = PassiveBranch.HEXCRAFT
    val s = PassiveBranch.SWIFTNESS
    val g = PassiveBranch.STUFFING
    // Session 10: every regular node is ~35% lower (Radiant Fury +15% → +9% damage) so early points
    // feel steady without snowballing. Keystones are unchanged.
    listOf(
      // Upper-left: Valor
      n("v1", "Stout Heart", v, 1, Stats(maxHp = 16)),
      n("v2", "Iron Fur", v, 2, Stats(armour = 8)),
      n("v3", "Lionheart", v, 3, Stats(damagePct = 8)),
      n("v4", "Sunforged", v, 4, Stats(maxHp = 26, armour = 10)),
      n("v5", "Shieldwall", v, 5, Stats(blockChance = 3, armour = 7)),
      n("v6", "Sun-Kissed Blade", v, 6, Stats(flatDamage = 3)),
      n("v7", "Paladin's Resolve", v, 7, Stats(maxHp = 23, lifeOnHit = 1)),
      n("v8", "Radiant Fury", v, 8, Stats(damagePct = 9)),
      n("vk", "Righteous Bulwark", v, 9, Stats(blockChance = 12, armour = 25, attackSpeedPct = -10)),
      // Upper-right: Hexcraft
      n("h1", "Deep Well", h, 1, Stats(maxMana = 16)),
      n("h2", "Hexweaver", h, 2, Stats(spellPowerPct = 10)),
      n("h3", "Quickened Runes", h, 3, Stats(castSpeedPct = 8)),
      n("h4", "Void Heart", h, 4, Stats(spellPowerPct = 13, maxMana = 13)),
      n("h5", "Moonlit Study", h, 5, Stats(maxMana = 20, castSpeedPct = 3)),
      n("h6", "Witchfire", h, 6, Stats(spellPowerPct = 8, critChance = 2)),
      n("h7", "Runic Ward", h, 7, Stats(armour = 7, maxMana = 13)),
      n("h8", "Hex Mastery", h, 8, Stats(spellPowerPct = 12)),
      n("hk", "Eldritch Overcharge", h, 9, Stats(spellPowerPct = 30)),
      // Lower-left: Swiftness
      n("s1", "Fleet Paws", s, 1, Stats(moveSpeedPct = 5)),
      n("s2", "Keen Eye", s, 2, Stats(critChance = 4)),
      n("s3", "Twin Fangs", s, 3, Stats(attackSpeedPct = 8)),
      n("s4", "Bloodthorn", s, 4, Stats(lifeOnHit = 2, critChance = 3)),
      n("s5", "Hare's Leap", s, 5, Stats(moveSpeedPct = 4, attackSpeedPct = 3)),
      n("s6", "Pinpoint", s, 6, Stats(critChance = 3, flatDamage = 1)),
      n("s7", "Scavenger's Nose", s, 7, Stats(moveSpeedPct = 3, maxHp = 10)),
      n("s8", "Flurry", s, 8, Stats(attackSpeedPct = 7, castSpeedPct = 5)),
      n("sk", "Swift Scavenger", s, 9, Stats(moveSpeedPct = 10, maxHp = -20)),
      // Lower-right: Stuffing & Grit (the Teddy Guardian's home branch, open to everyone)
      n("g1", "Stuffed Seams", g, 1, Stats(maxHp = 20)),
      n("g2", "Thick Felt", g, 2, Stats(armour = 9, maxHp = 7)),
      n("g3", "Button Grit", g, 3, Stats(lifeOnHit = 1, damagePct = 4)),
      n("g4", "Unbreakable Bear", g, 4, Stats(maxHp = 33, armour = 7, damagePct = 5)),
      n("g5", "Double Stitching", g, 5, Stats(maxHp = 23)),
      n("g6", "Button Bulwark", g, 6, Stats(armour = 12, blockChance = 2)),
      n("g7", "Cuddle Grip", g, 7, Stats(lifeOnHit = 2)),
      n("g8", "Overstuffed", g, 8, Stats(maxHp = 29, damagePct = 4)),
      n("gk", "Iron Stuffing", g, 9, Stats(maxHp = 60, moveSpeedPct = -15)),
    )
  }

  /** Points a Capstone takes, and what unlearning a point costs. */
  const val CAPSTONE_RANKS = 3
  const val RESPEC_GOLD_PER_POINT = 10

  /** How far the outer ring reaches from the centre, in x and y. */
  const val RING_X = 0.72f
  const val RING_Y = 0.68f

  /** The ring's gaps beside its corner nodes, halfway along the line between two neighbours. */
  private const val SIDE_X = 0.69f
  private const val TOP_Y = 0.67f

  /** The Mastery Ring, clockwise from the top left of centre. */
  val outerNodes: List<PassiveNode> = run {
    val m = PassiveBranch.MARTIAL
    val p = PassiveBranch.PRECISION
    val l = PassiveBranch.LANTERN
    fun capstone(id: String, name: String, branch: PassiveBranch, dx: Float, dy: Float, perRank: Stats) =
      PassiveNode(id, name, branch, perRank, CENTER_X + dx, CENTER_Y + dy, outer = true, maxRank = CAPSTONE_RANKS)
    fun keystone(k: Keystone, branch: PassiveBranch, dx: Float, dy: Float, bonus: Stats) =
      PassiveNode(k.nodeId, k.displayName, branch, bonus, CENTER_X + dx, CENTER_Y + dy, keystone = k, outer = true)
    listOf(
      capstone("lc1", "Hearthlight", l, -0.22f, -RING_Y, Stats(maxMana = 15, lifeRegen = 2, cooldownReductionPct = 2)),
      keystone(Keystone.LANTERN_CONDUIT, l, 0.22f, -RING_Y, Stats(maxMana = 30, lifeRegen = 4, damagePct = -12)),
      keystone(Keystone.OVERCHARGED_ARCANIST, l, 0.66f, -0.66f, Stats(spellPowerPct = 15, castSpeedPct = 8)),
      capstone("lc2", "Glow-Root", l, RING_X, -0.22f, Stats(spellPowerPct = 10, castSpeedPct = 3)),
      capstone("mc2", "Heartwood", m, RING_X, 0.22f, Stats(maxHp = 30, armour = 10)),
      keystone(Keystone.IRONCLAD_BASTION, m, 0.66f, 0.66f, Stats(maxHp = 60, armour = 40)),
      keystone(Keystone.BLOODTHIRSTY_VANGUARD, m, 0.22f, RING_Y, Stats(attackSpeedPct = 6, lifeOnHit = 7)),
      capstone("mc1", "Warbrand", m, -0.22f, RING_Y, Stats(flatDamage = 2, damagePct = 8)),
      capstone("pc2", "Windrunner", p, -0.66f, 0.66f, Stats(attackSpeedPct = 5, moveSpeedPct = 2)),
      keystone(Keystone.SHADOW_STEP_SKIRMISHER, p, -RING_X, 0.22f, Stats(maxHp = -50, moveSpeedPct = 8, evasionPct = 12)),
      keystone(Keystone.DEADEYE_HAWK, p, -RING_X, -0.22f, Stats(critChance = 8, moveSpeedPct = -6)),
      capstone("pc1", "Falcon's Eye", p, -0.66f, -0.66f, Stats(flatDamage = 2, critChance = 3)),
    )
  }

  /** The web every class shares: the inner web and the Mastery Ring, without the classes' own [masteries]. */
  val nodes: List<PassiveNode> = innerNodes + outerNodes

  /** Session 94: what an Endgame Mastery takes. */
  const val MASTERY_RANKS = 8

  /**
   * Session 94: the Endgame Masteries, three a class: one for damage, one for staying power, one to sustain. Each stands in a gap of the ring beside the Capstone it
   * [requires][PassiveNode.requires], at the class's home corner, and is a leaf: no road leads on from one. Two classes may use the same gap, as a hero sees only their own.
   *
   * A rank is worth 2.5–4.5 % of what a hero of Level 45–50 deals, or can take (`Session94Test`); a Mole's line reads higher because their Spell Power stands near +330 %.
   * All of them are shares but Life on Hit and Life Regen, so eight ranks taken early are no better than eight taken late.
   */
  val masteries: List<PassiveNode> = run {
    fun mastery(id: String, name: String, c: HeroClass, requires: String, dx: Float, dy: Float, perRank: Stats) =
      PassiveNode(id, name, node(requires, outerNodes).branch, perRank, CENTER_X + dx, CENTER_Y + dy, outer = true, maxRank = MASTERY_RANKS, heroClass = c, requires = requires)
    val cat = HeroClass.PALADIN
    val mole = HeroClass.WARLOCK
    val weasel = HeroClass.WEASEL_SKIRMISHER
    val bear = HeroClass.TEDDY_GUARDIAN
    listOf(
      mastery("cat1", "Dawnblade", cat, "pc1", -SIDE_X, -0.44f, Stats(damagePct = 5, holyDamagePct = 4)),
      mastery("cat2", "Sunlit Plate", cat, "pc1", -0.44f, -TOP_Y, Stats(armourPct = 3, blockChance = 1)),
      mastery("cat3", "Nine Lives", cat, "lc1", 0f, -RING_Y, Stats(damageReductionPct = 1, lifeOnHit = 3)),
      mastery("mole1", "Umbral Zenith", mole, "lc2", SIDE_X, -0.44f, Stats(spellPowerPct = 7, castSpeedPct = 3)),
      mastery("mole2", "Deep Burrow", mole, "lc2", RING_X, 0f, Stats(maxHpPct = 4)),
      mastery("mole3", "Moonwell", mole, "lc1", 0f, -RING_Y, Stats(damageReductionPct = 1, lifeRegen = 3)),
      mastery("weasel1", "Quickthorn", weasel, "pc2", -SIDE_X, 0.44f, Stats(damagePct = 4, attackSpeedPct = 3)),
      mastery("weasel2", "Smoke Pelt", weasel, "pc2", -0.44f, TOP_Y, Stats(maxHpPct = 3, evasionPct = 1)),
      mastery("weasel3", "Blood Moon", weasel, "mc1", 0f, RING_Y, Stats(damageReductionPct = 1, lifeOnHit = 3)),
      mastery("bear1", "Thunderpaw", bear, "mc1", 0f, RING_Y, Stats(damagePct = 4, heavyHitPct = 3)),
      mastery("bear2", "Mountain Hide", bear, "mc2", SIDE_X, 0.44f, Stats(maxHpPct = 3, armourPct = 2)),
      mastery("bear3", "Honeyed Rest", bear, "mc2", RING_X, 0f, Stats(damageReductionPct = 1, lifeOnHit = 4)),
    )
  }

  private fun node(id: String, among: List<PassiveNode>) = among.first { it.id == id }

  fun masteriesOf(c: HeroClass): List<PassiveNode> = masteries.filter { it.heroClass == c }

  /** Everything a hero of class [c] can put a point into: the shared web and their own Masteries. */
  fun nodesFor(c: HeroClass): List<PassiveNode> = nodes + masteriesOf(c)

  /** Undirected links: each branch is a diamond growing outward to its keystone; roots and cross links make one web. */
  val links: List<Pair<String, String>> = buildList {
    for (b in listOf("v", "h", "s", "g")) {
      addAll(
        listOf(
          "${b}1" to "${b}2", "${b}1" to "${b}3", "${b}2" to "${b}4", "${b}3" to "${b}4",
          "${b}2" to "${b}5", "${b}3" to "${b}6", "${b}5" to "${b}7", "${b}4" to "${b}7",
          "${b}4" to "${b}8", "${b}6" to "${b}8", "${b}7" to "${b}k", "${b}8" to "${b}k",
        ),
      )
    }
    // Roots ring the centre.
    addAll(listOf("v1" to "h1", "h1" to "g1", "g1" to "s1", "s1" to "v1"))
    // Cross links between neighbouring branches (inner ring from Session 1, outer ring from Session 3).
    addAll(listOf("v3" to "s3", "v2" to "h2", "h3" to "g3", "s2" to "g2"))
    addAll(listOf("v5" to "h5", "s5" to "g5", "v6" to "s6", "h6" to "g6"))
    // Session 53: the Mastery Ring. Each Capstone hangs off the inner rim...
    addAll(listOf("lc1" to "v7", "lc2" to "h8", "mc2" to "g8", "mc1" to "s7", "pc2" to "s8", "pc1" to "v8"))
    // ...the outer Keystones off their Capstones (rivals are never linked)...
    addAll(listOf("lk1" to "lc1", "lk2" to "lc2", "mk1" to "mc2", "mk2" to "mc1", "pk2" to "pc2", "pk1" to "pc1"))
    // ...and the ring closes between the themes, and at the inner corner Keystones.
    addAll(listOf("lc1" to "pc1", "lc2" to "mc2", "mc1" to "pc2", "vk" to "pc1", "hk" to "lk2", "gk" to "mk1", "sk" to "pc2"))
  }

  /** Session 54: how far a socketed Crown-Rune reaches, in layout units (an ellipse on a stretched canvas). */
  const val SOCKET_RADIUS = 0.42f

  /** The three Jewel Sockets, each halfway between a theme's rival Keystones and reaching six nodes (Session 94: and the one Mastery beside it, the Mole's or the Bear's). Kept out of [nodes]: no point goes into one. */
  val sockets: List<JewelSocket> = run {
    fun socket(id: String, name: String, a: Keystone, b: Keystone): JewelSocket {
      val na = nodes.first { it.id == a.nodeId }
      val nb = nodes.first { it.id == b.nodeId }
      val at = PassiveNode(id, name, na.branch, Stats.ZERO, (na.x + nb.x) / 2f, (na.y + nb.y) / 2f, outer = true, socket = true)
      return JewelSocket(at, listOf(a, b), (nodes + masteries).filter { n -> (n.x - at.x) * (n.x - at.x) + (n.y - at.y) * (n.y - at.y) <= SOCKET_RADIUS * SOCKET_RADIUS })
    }
    listOf(
      socket("jl", "Lantern Socket", Keystone.LANTERN_CONDUIT, Keystone.OVERCHARGED_ARCANIST),
      socket("jm", "Martial Socket", Keystone.IRONCLAD_BASTION, Keystone.BLOODTHIRSTY_VANGUARD),
      socket("jp", "Precision Socket", Keystone.DEADEYE_HAWK, Keystone.SHADOW_STEP_SKIRMISHER),
    )
  }

  fun socket(id: String): JewelSocket? = sockets.firstOrNull { it.id == id }

  private val byId = (nodes + masteries).associateBy { it.id }

  fun node(id: String): PassiveNode? = byId[id]

  fun neighbours(id: String): Set<String> =
    links.mapNotNull { (a, b) -> if (a == id) b else if (b == id) a else null }.toSet()

  /**
   * Whether a point can go into [id]: a new node, or another rank of an owned Capstone or Mastery. A Keystone whose rival is held stays locked; a Mastery needs
   * its Capstone and a hero of its class.
   */
  fun canAllocate(id: String, allocated: Set<String>, points: Int, ranks: Map<String, Int> = emptyMap(), heroClass: HeroClass? = null): Boolean {
    val node = byId[id] ?: return false
    if (points <= 0 || node.mastery && node.heroClass != heroClass) return false
    if (id in allocated) return rank(id, allocated, ranks) < node.maxRank
    if (lockedBy(id, allocated) != null) return false
    if (node.requires != null) return node.requires in allocated
    return node.root || neighbours(id).any { it in allocated }
  }

  /** The allocated Keystone that locks [id], or null. */
  fun lockedBy(id: String, allocated: Set<String>): Keystone? =
    Keystone.of(id)?.rival?.takeIf { id !in allocated && it.nodeId in allocated }

  /** 0 if [id] isn't allocated, 1 if it is, more for a Capstone or Mastery raised in [ranks]. */
  fun rank(id: String, allocated: Set<String>, ranks: Map<String, Int>): Int = if (id in allocated) ranks[id] ?: 1 else 0

  fun spent(allocated: Set<String>, ranks: Map<String, Int>): Int = allocated.sumOf { rank(it, allocated, ranks) }

  /** What [node] gives at [rank]. */
  fun bonusAt(node: PassiveNode, rank: Int): Stats = node.bonus.map { it * rank }

  fun bonus(allocated: Set<String>, ranks: Map<String, Int> = emptyMap()): Stats =
    Stats.sum(allocated.mapNotNull { id -> byId[id]?.let { bonusAt(it, rank(id, allocated, ranks)) } })

  fun encodeRanks(ranks: Map<String, Int>): String = ranks.entries.sortedBy { it.key }.joinToString(",") { "${it.key}:${it.value}" }

  /** Reads [encodeRanks]' text; anything unknown, unowned or out of range is dropped (or held to the node's top rank). */
  fun decodeRanks(text: String?, allocated: Set<String>): Map<String, Int> = text.orEmpty().split(",").mapNotNull { entry ->
    val id = entry.substringBefore(':')
    val max = byId[id]?.maxRank ?: return@mapNotNull null
    val rank = entry.substringAfter(':', "").toIntOrNull()?.coerceAtMost(max) ?: return@mapNotNull null
    if (id in allocated && rank > 1) id to rank else null
  }.toMap()

  /** [ids] without the second of any two rival Keystones (a tampered save). */
  fun withoutRivals(ids: List<String>): Set<String> =
    ids.fold(emptySet()) { kept, id -> if (lockedBy(id, kept) == null) kept + id else kept }

  /** Session 94: [ids] without the Masteries that a hero of class [c] can't have: another class's, or one whose Capstone isn't held (a tampered save). */
  fun rightful(ids: Set<String>, c: HeroClass): Set<String> = ids.filterTo(LinkedHashSet()) { id -> byId[id]?.let { !it.mastery || it.heroClass == c && it.requires in ids } ?: false }

  /** The Major Keystones among [allocated] nodes. */
  fun keystones(allocated: Set<String>): Set<Keystone> = allocated.mapNotNull { Keystone.of(it) }.toSet()
}
