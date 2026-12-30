package com.example.froddom.domain

/** Session 107: all a [TownHint] looks at: the hero, whether they stand in a town, what its trader has for sale, and the Shared Stash. */
data class TownScene(val hero: HeroState, val inTown: Boolean, val stock: List<Item> = emptyList(), val shared: SharedStash = SharedStash())

/**
 * Session 107: five first steps a new player may miss, each told once an account, in a town, by a small banner. The order is their priority. Which have been seen is the account's
 * (`seenTownHints`, stored under [KEY] beside the Shared Stash as names with commas between), whichever hero was being played. Names are saved: append, never rename.
 */
enum class TownHint(val title: String, /** The banner's second button, or null where the hero has to walk there. */ val action: String?) {
  UNSPENT_PASSIVES("Passive Points to spend", "Open Passives") {
    override fun due(s: TownScene) = s.hero.unspentPoints >= MIN_POINTS && s.hero.passives.isEmpty()
    override fun text(s: TownScene, keeper: String) = "You have ${s.hero.unspentPoints} Passive Points. Spend them in the Passive Web to grow stronger."
  },
  UNEQUIPPED_BAG_GEAR("Loot to wear", "Open Bag") {
    override fun due(s: TownScene) = emptySlots(s.hero).isNotEmpty() && s.hero.bag.any { it.slot in Slot.GEAR && s.hero.canEquip(it) }
    override fun text(s: TownScene, keeper: String) = "Your Bag holds gear you can wear, and you still have an empty slot. Equip it before you set out."
  },
  AFFORDABLE_MERCHANT_SLOT("Something for that empty slot", "Visit Merchant") {
    override fun due(s: TownScene) = offer(s) != null
    override fun text(s: TownScene, keeper: String) =
      offer(s)?.let { "$keeper has something for your empty ${it.slot.displayName} slot: ${it.name}, for ${it.buyPrice} gold." }.orEmpty()
  },
  WHITE_GEAR_TRANSMUTE("White gear can be better", "Orb Bench") {
    override fun due(s: TownScene) = whitePiece(s.hero) != null && (s.hero.orbs[CraftOrb.TRANSMUTATION] > 0 || benchOpen(s.hero))
    override fun text(s: TownScene, keeper: String): String {
      val acorn = CraftOrb.TRANSMUTATION
      return "At $keeper's Orb Bench, " + (if (s.hero.orbs[acorn] > 0) "your ${acorn.displayName}" else "an ${acorn.displayName} (${acorn.shardPrice} Forge Shards)") +
        " turns your white ${whitePiece(s.hero)?.name} Magic."
    }
  },
  FIRST_RIFT_READY("Your first Rift Crest", null) {
    override fun due(s: TownScene) = s.hero.act4.aurelionSlain && !s.hero.rift.everOpened && (s.hero.bag + s.hero.stash.values.flatten() + s.shared.items).any { it.crest != null }
    override fun text(s: TownScene, keeper: String) = "You hold a Rift Crest. Set it in the Shattered Crown Rift Stone, in Oakhaven Watch or the Astronomer's Lee."
  };

  /** Does this hint fit [s]? (Whether they stand in a town is [next]'s to ask.) */
  abstract fun due(s: TownScene): Boolean
  /** The banner's line; [keeper] is what this town's trader or smith is called. */
  abstract fun text(s: TownScene, keeper: String): String

  companion object {
    const val KEY = "town_hints_seen"
    const val MIN_POINTS = 2

    /** The one hint to show now: the first that fits and isn't in [seen]; none outside the towns. */
    fun next(s: TownScene, seen: Set<String>): TownHint? = if (s.inTown) entries.firstOrNull { it.name !in seen && it.due(s) } else null

    /** The slots with nothing in them. An off hand that a two-handed weapon needs isn't empty. */
    fun emptySlots(h: HeroState): List<Slot> = Slot.GEAR.filter { h.equipment[it] == null && !(it == Slot.OFF_HAND && h.equipment[Slot.MAIN_HAND]?.twoHanded == true) }

    /** The cheapest ware for an empty slot that the hero can pay for, carry and wear. */
    fun offer(s: TownScene): Item? =
      if (s.hero.bagFull) null else emptySlots(s.hero).let { empty -> s.stock.filter { it.slot in empty && it.buyPrice <= s.hero.gold && s.hero.canEquip(it) }.minByOrNull { it.buyPrice } }

    /** The first Normal piece worn that an Acorn of Transmutation still works on. */
    fun whitePiece(h: HeroState): Item? = Slot.GEAR.firstNotNullOfOrNull { slot -> h.equipment[slot]?.takeIf { OrbCrafting.restriction(CraftOrb.TRANSMUTATION, it) == null } }

    /** Garrick has shown the hero his bench: his first job has been taken. */
    fun benchOpen(h: HeroState): Boolean = QuestBoard.state(h, SideQuest.FIRST_STRIKE).stage != QuestStage.NOT_STARTED

    fun encode(seen: Set<String>): String = seen.sorted().joinToString(",")
    /** Names this version doesn't know are kept: a later one may have written them. */
    fun decode(text: String?): Set<String> = text.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
  }
}
