package com.example.froddom.domain

enum class PassiveBranch(val displayName: String, val color: Long) {
  VALOR("Paladin Valor", 0xFFFFB13B),
  HEXCRAFT("Warlock Hexcraft", 0xFFB07CFF),
  SWIFTNESS("Wayfarer Swiftness", 0xFF5FD38A),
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
 * The 12-node, 3-branch passive skill web. A node can be allocated when the hero has a point to
 * spend, does not already own it, and it is a root or links to a node they own.
 */
object PassiveTree {
  val nodes: List<PassiveNode> = listOf(
    PassiveNode("v1", "Stout Heart", PassiveBranch.VALOR, Stats(maxHp = 25), 0.40f, 0.40f, root = true),
    PassiveNode("v2", "Iron Fur", PassiveBranch.VALOR, Stats(armour = 12), 0.28f, 0.26f),
    PassiveNode("v3", "Lionheart", PassiveBranch.VALOR, Stats(damagePct = 12), 0.14f, 0.38f),
    PassiveNode("v4", "Sunforged", PassiveBranch.VALOR, Stats(maxHp = 40, armour = 15), 0.10f, 0.12f),

    PassiveNode("h1", "Deep Well", PassiveBranch.HEXCRAFT, Stats(maxMana = 25), 0.60f, 0.40f, root = true),
    PassiveNode("h2", "Hexweaver", PassiveBranch.HEXCRAFT, Stats(spellPowerPct = 15), 0.72f, 0.26f),
    PassiveNode("h3", "Quickened Runes", PassiveBranch.HEXCRAFT, Stats(castSpeedPct = 12), 0.86f, 0.38f),
    PassiveNode("h4", "Void Heart", PassiveBranch.HEXCRAFT, Stats(spellPowerPct = 20, maxMana = 20), 0.90f, 0.12f),

    PassiveNode("s1", "Fleet Paws", PassiveBranch.SWIFTNESS, Stats(moveSpeedPct = 8), 0.50f, 0.62f, root = true),
    PassiveNode("s2", "Keen Eye", PassiveBranch.SWIFTNESS, Stats(critChance = 6), 0.36f, 0.76f),
    PassiveNode("s3", "Twin Fangs", PassiveBranch.SWIFTNESS, Stats(attackSpeedPct = 12), 0.64f, 0.76f),
    PassiveNode("s4", "Bloodthorn", PassiveBranch.SWIFTNESS, Stats(lifeOnHit = 3, critChance = 4), 0.50f, 0.92f),
  )

  /** Undirected links; the cross-branch ones (v3–s2, h3–s3, v2–h2) make it a web, not three lines. */
  val links: List<Pair<String, String>> = listOf(
    "v1" to "v2", "v2" to "v3", "v2" to "v4", "v3" to "v4",
    "h1" to "h2", "h2" to "h3", "h2" to "h4", "h3" to "h4",
    "s1" to "s2", "s1" to "s3", "s2" to "s4", "s3" to "s4",
    "v1" to "s1", "h1" to "s1", "v1" to "h1",
    "v3" to "s2", "h3" to "s3", "v2" to "h2",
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
