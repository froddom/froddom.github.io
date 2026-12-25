package com.example.froddom.domain

/**
 * The 20-slot Shared tab of the stash chest (Session 76: beside each hero's own [StashTab]s). Every save slot sees the same chest, so heroes
 * can hand gear to each other. Immutable; transfers return new copies of both hero and stash.
 *
 * Item ids are per-hero counters, so an item coming out of the chest is given a fresh id from the
 * receiving hero's counter: ids never collide in a bag even if two heroes' items shared one.
 */
data class SharedStash(val items: List<Item> = emptyList()) {
  val isFull: Boolean get() = items.size >= CAPACITY

  /** Moves the bagged item [itemId] from [hero] into the chest. Null if not in the bag or the chest is full. */
  fun deposit(hero: HeroState, itemId: Long): Pair<HeroState, SharedStash>? {
    if (isFull) return null
    val item = hero.bag.firstOrNull { it.id == itemId } ?: return null
    return hero.copy(bag = hero.bag.filterNot { it.id == itemId }) to SharedStash(items + item)
  }

  /**
   * Moves the chest item at [index] into [hero]'s bag under the id [newId]. Null if the index is
   * out of range or the bag is full.
   */
  fun withdraw(hero: HeroState, index: Int, newId: Long): Pair<HeroState, SharedStash>? {
    val item = items.getOrNull(index) ?: return null
    val next = hero.addToBag(item.copy(id = newId)) ?: return null
    return next to SharedStash(items.filterIndexed { i, _ -> i != index })
  }

  companion object {
    const val CAPACITY = 20
  }
}
