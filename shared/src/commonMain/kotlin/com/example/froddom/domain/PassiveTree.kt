package com.example.froddom.domain

enum class PassiveBranch(val displayName: String, val color: Long) {
  VALOR("Paladin Valor", 0xFFFFB13B),
  HEXCRAFT("Warlock Hexcraft", 0xFFB07CFF),
  SWIFTNESS("Wayfarer Swiftness", 0xFF5FD38A),
  STUFFING("Stuffing & Grit", 0xFFE88AA0),
}

/**
 * The four Major Keystones at the web's outer corners. Each is build-defining: a strong rule change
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
  ;

  companion object {
    const val BULWARK_HEAL = 0.04f
    const val OVERCHARGE_DAMAGE = 1.15f
    const val OVERCHARGE_MANA_COST = 1.5f
    const val SCAVENGER_PICKUP = 2.5f
    const val SCAVENGER_MAGIC_FIND = 25
    const val SCAVENGER_HASTE_PCT = 20
    const val SCAVENGER_HASTE_SECONDS = 2f
    const val IRON_DAMAGE_TAKEN = 0.85f

    fun of(nodeId: String): Keystone? = entries.firstOrNull { it.nodeId == nodeId }
  }
}

/**
 * One node of the passive web. [x] / [y] are normalised (0..1) layout coordinates for the UI.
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
)

/**
 * The 36-node, 4-branch passive web: nine nodes per quadrant around the centre, ending in a Major
 * Keystone at each outer corner. A node can be allocated when the hero has a point to spend, does
 * not already own it, and it is a root or links to a node they own. Node ids are persisted in
 * saves: never rename one (positions are layout only and may move).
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
  }

  private fun n(id: String, name: String, branch: PassiveBranch, slot: Int, bonus: Stats): PassiveNode {
    val (dx, dy) = TEMPLATE[slot - 1]
    val (sx, sy) = signs(branch)
    return PassiveNode(
      id, name, branch, bonus, CENTER_X + sx * dx, CENTER_Y + sy * dy, root = slot == 1, keystone = Keystone.of(id),
    )
  }

  val nodes: List<PassiveNode> = run {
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
  }

  private val byId = nodes.associateBy { it.id }

  fun node(id: String): PassiveNode? = byId[id]

  fun neighbours(id: String): Set<String> =
    links.mapNotNull { (a, b) -> if (a == id) b else if (b == id) a else null }.toSet()

  fun canAllocate(id: String, allocated: Set<String>, points: Int): Boolean {
    val node = byId[id] ?: return false
    if (points <= 0 || id in allocated) return false
    return node.root || neighbours(id).any { it in allocated }
  }

  fun bonus(allocated: Set<String>): Stats = Stats.sum(allocated.mapNotNull { byId[it]?.bonus })

  /** The Major Keystones among [allocated] nodes. */
  fun keystones(allocated: Set<String>): Set<Keystone> = allocated.mapNotNull { Keystone.of(it) }.toSet()
}
