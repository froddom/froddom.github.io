package com.example.froddom.domain

enum class PassiveBranch(val displayName: String, val color: Long) {
  VALOR("Paladin Valor", 0xFFFFB13B),
  HEXCRAFT("Warlock Hexcraft", 0xFFB07CFF),
  SWIFTNESS("Wayfarer Swiftness", 0xFF5FD38A),
  STUFFING("Stuffing & Grit", 0xFFE88AA0),
}

/**
 * One node of the passive web. [x] / [y] are normalised (0..1) layout coordinates for the UI.
 * [root] nodes touch the web's centre and can always be taken first.
 */
data class PassiveNode(
  val id: String,
  val name: String,
  val branch: PassiveBranch,
  val bonus: Stats,
  val x: Float,
  val y: Float,
  val root: Boolean = false,
)

/**
 * The 16-node, 4-branch passive skill web, one branch per quadrant around the centre. A node can be
 * allocated when the hero has a point to spend, does not already own it, and it is a root or links
 * to a node they own. Node ids are persisted in saves: never rename one.
 */
object PassiveTree {
  /** Normalised centre of the web, where the four roots meet. */
  const val CENTER_X = 0.5f
  const val CENTER_Y = 0.5f

  val nodes: List<PassiveNode> = listOf(
    // Upper-left: Valor
    PassiveNode("v1", "Stout Heart", PassiveBranch.VALOR, Stats(maxHp = 25), 0.38f, 0.38f, root = true),
    PassiveNode("v2", "Iron Fur", PassiveBranch.VALOR, Stats(armour = 12), 0.27f, 0.20f),
    PassiveNode("v3", "Lionheart", PassiveBranch.VALOR, Stats(damagePct = 12), 0.14f, 0.36f),
    PassiveNode("v4", "Sunforged", PassiveBranch.VALOR, Stats(maxHp = 40, armour = 15), 0.08f, 0.10f),
    // Upper-right: Hexcraft
    PassiveNode("h1", "Deep Well", PassiveBranch.HEXCRAFT, Stats(maxMana = 25), 0.62f, 0.38f, root = true),
    PassiveNode("h2", "Hexweaver", PassiveBranch.HEXCRAFT, Stats(spellPowerPct = 15), 0.73f, 0.20f),
    PassiveNode("h3", "Quickened Runes", PassiveBranch.HEXCRAFT, Stats(castSpeedPct = 12), 0.86f, 0.36f),
    PassiveNode("h4", "Void Heart", PassiveBranch.HEXCRAFT, Stats(spellPowerPct = 20, maxMana = 20), 0.92f, 0.10f),
    // Lower-left: Swiftness
    PassiveNode("s1", "Fleet Paws", PassiveBranch.SWIFTNESS, Stats(moveSpeedPct = 8), 0.38f, 0.62f, root = true),
    PassiveNode("s2", "Keen Eye", PassiveBranch.SWIFTNESS, Stats(critChance = 6), 0.27f, 0.80f),
    PassiveNode("s3", "Twin Fangs", PassiveBranch.SWIFTNESS, Stats(attackSpeedPct = 12), 0.14f, 0.64f),
    PassiveNode("s4", "Bloodthorn", PassiveBranch.SWIFTNESS, Stats(lifeOnHit = 3, critChance = 4), 0.08f, 0.90f),
    // Lower-right: Stuffing & Grit (the Teddy Guardian's home branch, open to everyone)
    PassiveNode("g1", "Stuffed Seams", PassiveBranch.STUFFING, Stats(maxHp = 30), 0.62f, 0.62f, root = true),
    PassiveNode("g2", "Thick Felt", PassiveBranch.STUFFING, Stats(armour = 14, maxHp = 10), 0.73f, 0.80f),
    PassiveNode("g3", "Button Grit", PassiveBranch.STUFFING, Stats(lifeOnHit = 2, damagePct = 6), 0.86f, 0.64f),
    PassiveNode("g4", "Unbreakable Bear", PassiveBranch.STUFFING, Stats(maxHp = 50, armour = 10, damagePct = 8), 0.92f, 0.90f),
  )

  /** Undirected links: each branch is a little diamond, and roots plus cross links make it one web. */
  val links: List<Pair<String, String>> = listOf(
    "v1" to "v2", "v1" to "v3", "v2" to "v4", "v3" to "v4",
    "h1" to "h2", "h1" to "h3", "h2" to "h4", "h3" to "h4",
    "s1" to "s2", "s1" to "s3", "s2" to "s4", "s3" to "s4",
    "g1" to "g2", "g1" to "g3", "g2" to "g4", "g3" to "g4",
    // Roots ring the centre.
    "v1" to "h1", "h1" to "g1", "g1" to "s1", "s1" to "v1",
    // Cross links between neighbouring branches.
    "v3" to "s3", "v2" to "h2", "h3" to "g3", "s2" to "g2",
  )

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
}
