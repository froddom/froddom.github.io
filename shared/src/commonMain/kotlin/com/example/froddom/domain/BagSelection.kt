package com.example.froddom.domain

/**
 * Bag selection rules for the sell / salvage benches (Session 4): after the item in bag slot [index]
 * is sold or salvaged, the next occupied slot to its right is selected (index + 1 until the bag's
 * capacity), or failing that the nearest occupied slot to its left (index − 1 down to 0). The
 * selection is cleared only when nothing else is left. Works on the bag as it was *before* the
 * removal, so it doesn't matter whether the bag compacts afterwards; returns the item id to select.
 */
object BagSelection {
  fun afterRemoving(bag: List<Item?>, index: Int, capacity: Int = HeroState.BAG_CAPACITY): Long? {
    for (j in index + 1 until capacity) bag.getOrNull(j)?.let { return it.id }
    for (j in index - 1 downTo 0) bag.getOrNull(j)?.let { return it.id }
    return null
  }

  /** As [afterRemoving], for the item with [itemId]; null if it isn't in the bag (nothing to advance from). */
  fun afterRemovingId(bag: List<Item?>, itemId: Long, capacity: Int = HeroState.BAG_CAPACITY): Long? {
    val index = bag.indexOfFirst { it?.id == itemId }
    return if (index < 0) null else afterRemoving(bag, index, capacity)
  }
}
