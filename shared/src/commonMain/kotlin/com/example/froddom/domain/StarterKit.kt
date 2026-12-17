package com.example.froddom.domain

/**
 * Session 21: the gear a brand-new hero walks out of the creation screen wearing. Only the Weasel Skirmisher has a
 * kit: an Apprentice Fang-Dirk (cut on the Fang-Dirk signature base) and a Plum-Dyed Tunic (a Quilted Gambeson),
 * both Normal and iLvl 1. Starter pieces are known by name ([isStarter]) and wearable from Level 1, although the
 * Fang-Dirk base otherwise needs Level 4.
 */
object StarterKit {
  const val DIRK_NAME = "Apprentice Fang-Dirk"
  const val TUNIC_NAME = "Plum-Dyed Tunic"
  private val NAMES = setOf(DIRK_NAME, TUNIC_NAME)

  /** Whether [item] is a Normal starter piece (its level requirement is always 1). */
  fun isStarter(item: Item): Boolean = item.rarity == Rarity.NORMAL && item.itemLevel == 1 && item.name in NAMES

  /** The starter pieces for [heroClass], numbered from item id [firstId]. */
  fun itemsFor(heroClass: HeroClass, firstId: Long): List<Item> = when (heroClass) {
    HeroClass.WEASEL_SKIRMISHER -> listOf(
      piece(firstId, DIRK_NAME, "Fang-Dirk"),
      piece(firstId + 1, TUNIC_NAME, "Quilted Gambeson"),
    )
    else -> emptyList()
  }

  private fun piece(id: Long, name: String, baseName: String): Item {
    val base = requireNotNull(LootGenerator.base(baseName)) { "unknown starter base $baseName" }
    return Item(id, name, base.slot, Rarity.NORMAL, 1, base.implicit(1), emptyList(), base.name)
  }

  /** A fresh level-1 hero for [profile], wearing its class's starter kit. */
  fun newHero(profile: HeroProfile): HeroState {
    val kit = itemsFor(profile.heroClass, 1L)
    val eq = kit.fold(Equipment()) { e, item -> e.equip(item).first }
    return HeroState(profile, equipment = eq, nextItemId = 1L + kit.size)
  }
}
