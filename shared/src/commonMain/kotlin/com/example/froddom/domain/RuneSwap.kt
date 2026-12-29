package com.example.froddom.domain

/** Session 104: where a loose Crown-Rune lies: in the bag, by its id, or in a tab of the stash chest, by its place there (ids in the Shared tab are other heroes'). */
sealed interface RunePlace {
  val label: String
  data class Bag(val id: Long) : RunePlace { override val label: String get() = "Bag" }
  data class Chest(val tab: StashTab, val index: Int) : RunePlace { override val label: String get() = tab.label }
}

/** A Crown-Rune the hero could set, and where it lies. */
data class LooseRune(val item: Item, val place: RunePlace)

/**
 * Session 104: a Crown-Rune in the bag or the stash held against the ones in the Passive Web's Jewel Sockets, and changed for one of them straight away. Pure. The two trade places, so it
 * works with a full bag and a full chest; into an empty socket the rune simply goes, and leaves its own place free.
 */
object RuneSwap {
  const val NO_SOCKET = "Open a Jewel Socket first: allocate a Keystone of the outer ring."

  /** The open sockets in the order they are compared with: the weakest rune first (its rarity, then its item level, then what it amplifies), empty sockets last. */
  fun sockets(h: HeroState): List<JewelSocket> = PassiveTree.sockets.filter { it.open(h.passives) }.sortedWith(
    compareBy<JewelSocket> { it.id !in h.runes }.thenBy { h.runes[it.id]?.rarity?.ordinal ?: 0 }.thenBy { h.runes[it.id]?.itemLevel ?: 0 }.thenBy { h.runes[it.id]?.amplify ?: 0 },
  )

  /** All that [item] gives in [socket]: its own stats, and its share of the allocated passives in reach. */
  fun gives(h: HeroState, socket: JewelSocket, item: Item?): Stats = if (item == null) Stats.ZERO else item.stats + CrownRunes.amplified(socket, item, h.passives, h.passiveRanks)

  /** What the hero gains and loses by [item] taking the place of whatever is in [socket]. */
  fun delta(h: HeroState, socket: JewelSocket, item: Item): Stats = gives(h, socket, item) - gives(h, socket, h.runes[socket.id])

  /** Every loose Crown-Rune within the hero's reach: the bag's, their own tabs' and the Shared one's. */
  fun loose(h: HeroState, shared: SharedStash): List<LooseRune> =
    h.bag.filter { it.rune != null }.map { LooseRune(it, RunePlace.Bag(it.id)) } +
      StashTab.entries.flatMap { tab -> tab.contents(h, shared).mapIndexedNotNull { i, it -> if (it.rune != null) LooseRune(it, RunePlace.Chest(tab, i)) else null } }

  private fun StashTab.contents(h: HeroState, shared: SharedStash): List<Item> = if (personal) items(h) else shared.items

  fun find(h: HeroState, shared: SharedStash, place: RunePlace): Item? = when (place) {
    is RunePlace.Bag -> h.bag.firstOrNull { it.id == place.id }
    is RunePlace.Chest -> place.tab.contents(h, shared).getOrNull(place.index)
  }

  /** Why the rune at [place] can't go into the socket [socketId], or null if it can. */
  fun blocker(h: HeroState, shared: SharedStash, socketId: String, place: RunePlace): String? {
    val item = find(h, shared, place)
    val socket = PassiveTree.socket(socketId)
    return when {
      item == null -> "That rune is no longer there."
      item.rune == null -> "Only a Crown-Rune fits a Jewel Socket."
      socket == null -> "There is no such socket."
      !socket.open(h.passives) -> NO_SOCKET
      item.requiredLevel > h.level -> "Requires Lv ${item.requiredLevel}"
      else -> null
    }
  }

  /** The rune at [place] and the one in [socketId] change places. A rune out of the chest comes under [newId], as anything taken from there does. Null if [blocker] objects. */
  fun swap(h: HeroState, shared: SharedStash, socketId: String, place: RunePlace, newId: Long): Pair<HeroState, SharedStash>? {
    if (blocker(h, shared, socketId, place) != null) return null
    val item = find(h, shared, place)!!
    val out = h.runes[socketId]
    fun List<Item>.trade(at: Int): List<Item> = flatMapIndexed { i, it -> if (i == at) listOfNotNull(out) else listOf(it) }
    return when (place) {
      is RunePlace.Bag -> h.copy(bag = h.bag.trade(h.bag.indexOfFirst { it.id == item.id }), runes = h.runes + (socketId to item)) to shared
      is RunePlace.Chest -> {
        val runes = h.runes + (socketId to item.copy(id = newId))
        if (place.tab.personal) h.copy(stash = h.stash + (place.tab to place.tab.items(h).trade(place.index)), runes = runes) to shared
        else h.copy(runes = runes) to SharedStash(shared.items.trade(place.index))
      }
    }
  }
}
