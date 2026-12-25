package com.example.froddom.domain

/**
 * Session 76: the tabs of the stash chest, [SLOTS] slots each. The personal ones belong to one hero and are saved with them ([HeroState.stash]): the first
 * from the start, one more for each Act that hero completes. [SHARED] is the [SharedStash] every save slot sees. The names are not saved; [number] is.
 */
enum class StashTab(val number: Int, val label: String, private val acts: Int, private val how: String) {
  PERSONAL_1(1, "Tab 1", 0, ""),
  PERSONAL_2(2, "Tab 2", 1, "High Inquisitor Vane"),
  PERSONAL_3(3, "Tab 3", 2, "Matriarch Vespera"),
  PERSONAL_4(4, "Tab 4", 3, "Archon Solarius"),
  SHARED(0, "Shared", 0, "");

  val personal: Boolean get() = this != SHARED
  private val act: String get() = "Act " + "I".repeat(acts)
  /** Under a locked tab: "After Act II". */
  val lockCaption: String get() = "After $act"
  /** The tooltip of a locked tab. */
  val lockText: String get() = "Unlocks after $act: defeat $how."

  /** Has [h] earned this tab? */
  fun unlocked(h: HeroState): Boolean = completedActs(h) >= acts

  /** Whether [h] can look into it: earned, or (a save changed by hand) holding something that must not be out of reach. */
  fun open(h: HeroState): Boolean = unlocked(h) || items(h).isNotEmpty()

  /** What [h] keeps in this personal tab ([SHARED] is not the hero's: see [SharedStash]). */
  fun items(h: HeroState): List<Item> = h.stash[this].orEmpty()

  /** Moves the bagged item [itemId] into this personal tab. Null if it is locked or full, or the item isn't in the bag. */
  fun deposit(h: HeroState, itemId: Long): HeroState? {
    if (!personal || !unlocked(h) || items(h).size >= SLOTS) return null
    val item = h.bag.firstOrNull { it.id == itemId } ?: return null
    return h.copy(bag = h.bag.filterNot { it.id == itemId }, stash = h.stash + (this to items(h) + item))
  }

  /** Moves the item at [index] of this personal tab into the bag under the id [newId]. Null if there is none or the bag is full. */
  fun withdraw(h: HeroState, index: Int, newId: Long): HeroState? {
    if (!personal) return null
    val item = items(h).getOrNull(index) ?: return null
    return h.copy(stash = h.stash + (this to items(h).filterIndexed { i, _ -> i != index })).addToBag(item.copy(id = newId))
  }

  companion object {
    const val SLOTS = SharedStash.CAPACITY
    val PERSONAL: List<StashTab> = entries.filter { it.personal }
    fun personal(number: Int?): StashTab? = PERSONAL.firstOrNull { it.number == number }

    /**
     * How many Acts' final bosses [h] has beaten, up to the three that open a tab. An Act counts once its last boss has fallen, as at the Rift Stone, its
     * quest turned in or not; a later Act's boss counts for the Acts before it, so a hero from an old save has every tab they have earned.
     */
    fun completedActs(h: HeroState): Int = when {
      h.act3.solariusSlain || h.act3.complete || h.act4.aurelionSlain || h.act4.complete -> 3
      h.act2.vesperaSlain -> 2
      h.highroadQuest.bossSlain || h.highroadQuest.stage == QuestStage.COMPLETE -> 1
      else -> 0
    }
  }
}
