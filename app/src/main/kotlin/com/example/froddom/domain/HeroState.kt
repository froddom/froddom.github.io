package com.example.froddom.domain

/**
 * Everything about a hero that survives between sessions: profile, level, XP, gold, gear, bag,
 * passives, flask and quest. Immutable; every change returns a copy.
 */
data class HeroState(
  val profile: HeroProfile,
  val level: Int = 1,
  val xp: Int = 0,
  val gold: Int = 25,
  val equipment: Equipment = Equipment(),
  val bag: List<Item> = emptyList(),
  val passives: Set<String> = emptySet(),
  val flask: Flask = Flask(),
  val quest: QuestState = QuestState(),
  val nextItemId: Long = 1L,
) {
  val heroClass: HeroClass get() = profile.heroClass
  val stats: Stats get() = Progression.stats(heroClass, level, equipment, passives)

  /** One point per level gained, minus the ones already spent. */
  val unspentPoints: Int get() = (level - 1) - passives.size
  val xpToNext: Int get() = Progression.xpToNext(level)
  val bagFull: Boolean get() = bag.size >= BAG_CAPACITY

  /** Adds XP, levelling up as many times as it covers. Returns the new state and levels gained. */
  fun gainXp(amount: Int): Pair<HeroState, Int> {
    var lvl = level
    var x = xp + amount
    var gained = 0
    while (lvl < Progression.MAX_LEVEL && x >= Progression.xpToNext(lvl)) {
      x -= Progression.xpToNext(lvl)
      lvl++
      gained++
    }
    if (lvl >= Progression.MAX_LEVEL) x = 0
    return copy(level = lvl, xp = x) to gained
  }

  fun allocate(nodeId: String): HeroState? =
    if (PassiveTree.canAllocate(nodeId, passives, unspentPoints)) copy(passives = passives + nodeId) else null

  fun addToBag(item: Item): HeroState? = if (bagFull) null else copy(bag = bag + item)

  /** Moves [item] from the bag into its slot; the replaced piece goes back into the bag. */
  fun equip(item: Item): HeroState? {
    if (bag.none { it.id == item.id }) return null
    val (eq, old) = equipment.equip(item)
    val newBag = bag.filterNot { it.id == item.id } + listOfNotNull(old)
    return copy(equipment = eq, bag = newBag)
  }

  fun unequip(slot: Slot): HeroState? {
    if (bagFull) return null
    val (eq, old) = equipment.unequip(slot)
    old ?: return null
    return copy(equipment = eq, bag = bag + old)
  }

  fun sell(item: Item): HeroState? =
    if (bag.none { it.id == item.id }) null else copy(bag = bag.filterNot { it.id == item.id }, gold = gold + item.sellPrice)

  fun buy(item: Item): HeroState? =
    if (gold < item.buyPrice || bagFull) null else copy(gold = gold - item.buyPrice, bag = bag + item)

  /** The stat sheet change from equipping [item] instead of what is in its slot. */
  fun deltaIfEquipped(item: Item): Stats {
    val (eq, _) = equipment.equip(item)
    return Progression.stats(heroClass, level, eq, passives) - stats
  }

  companion object {
    const val BAG_CAPACITY = 24
  }
}
