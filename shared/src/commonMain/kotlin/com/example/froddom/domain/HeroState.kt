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
  /** Session 53: the ranks of the outer ring's Capstones (2..3) and, Session 94, of the Endgame Masteries (2..8) above the first (node id to rank); a node in [passives] alone is at rank 1. */
  val passiveRanks: Map<String, Int> = emptyMap(),
  val flask: Flask = Flask(),
  val quest: QuestState = QuestState(),
  val nextItemId: Long = 1L,
  val forgeShards: Int = 0,
  val abbeyQuest: AbbeyQuestState = AbbeyQuestState(),
  /** Session 3: the Woodland Crafting Orb pouch and the attuned Ancient Waystones. */
  val orbs: OrbPouch = OrbPouch(),
  val waystones: Set<Waystone> = Waystone.DEFAULT,
  /** Session 4: quests 3 (the Coppermill Foundry) and 4 (King's Blighted Highroad). */
  val foundryQuest: RegionQuestState = RegionQuestState(),
  val highroadQuest: RegionQuestState = RegionQuestState(),
  /** Session 7: "The Crown of the Hollow King": Act intros seen, the reforged Crown, Blighted Hunts. */
  val story: StoryState = StoryState(),
  /** Session 8: Lair Seal Keys claimed from Wing Wardens and the side-quest log. */
  val sealKeys: Set<SealKey> = emptySet(),
  val sideQuests: Map<SideQuest, SideQuestState> = emptyMap(),
  /** Session 12: lifetime kill / crate / craft / token tallies that seed quests on acceptance. */
  val ledger: QuestLedger = QuestLedger(),
  /** Session 13: the Abbey Causeway bridge quest, and the Shattered Crown Rift record. */
  val causewayQuest: CausewayQuestState = CausewayQuestState(),
  val rift: RiftState = RiftState(),
  /** Session 74: the stars lit on the Star Chart. */
  val chart: ChartState = ChartState(),
  /** Session 14: the Loot Filter pane's settings (replaces Session 8's "Hide Normal Gear"). */
  val lootFilter: LootFilter = LootFilter(),
  /** Session 29: what the automap has uncovered of each wild region. */
  val exploration: Exploration = Exploration(),
  /** Session 45: Act II, the Glow-Root Depths: the Descent Stair, Quests V and VI. */
  val act2: Act2State = Act2State(),
  /** Session 60: Act III (the Sunstone Lift ridden, Quest X), and the hub of the Act the hero is in ([Waystone.hub]): where a saved game wakes them. */
  val act3: Act3State = Act3State(),
  /** Session 69: Act IV (the Astral Bridge crossed, Quest XIII). */
  val act4: Act4State = Act4State(),
  val resumeAt: Waystone = Waystone.OAKHAVEN,
  /** Session 54: the Crown-Runes set in the Passive Web's Jewel Sockets (socket id to rune). */
  val runes: Map<String, Item> = emptyMap(),
  /** Session 62: tells one saved hero from another, whatever they are called ([SaveSlots.newId]); a copy made by `tools/save_tool.py` gets its own. Empty on older saves. */
  val saveId: String = "",
  /** Session 76: what lies in this hero's own tabs of the stash chest. */
  val stash: Map<StashTab, List<Item>> = emptyMap(),
  /** Session 95: the endgames this hero has been told are open. */
  val heralds: Set<Unlock> = emptySet(),
  /** Session 97: the pouch of Star-Offerings, and whether the endgame guide had been seen when this hero was saved. Session 105: the account decides ([SeenGuides]); this only tells it. */
  val starOfferings: Map<StarOffering, Int> = emptyMap(),
  val endgameGuideSeen: Boolean = false,
  /** Session 104: and the new player's guide. */
  val campaignGuideSeen: Boolean = false,
  /** Session 98: the stars of the chart the hero has attuned ([AttunedStars]). */
  val attunedStars: List<Int> = emptyList(),
  /** Session 103: Apex Star-Keys, and the trophy. */
  val apex: ApexState = ApexState(),
) {
  fun offerings(o: StarOffering): Int = starOfferings[o] ?: 0
  /** Session 97: [n] more (or fewer) of [o] in the pouch. */
  fun addOffering(o: StarOffering, n: Int = 1): HeroState =
    (offerings(o) + n).let { left -> copy(starOfferings = if (left > 0) starOfferings + (o to left) else starOfferings - o) }

  /** Session 29: picks this hero's own maps of the wild regions: the same every time they are played, so the automap stays true. */
  val mapSeed: Int get() = (profile.name + "/" + heroClass.name).fold(7) { h, c -> h * 31 + c.code } and 0xFFFFFF
  val heroClass: HeroClass get() = profile.heroClass
  /** Session 49: the highest item level that drops or is made for this hero: 29 (Session 53, was 25), or 30 once Matriarch Vespera has fallen; Session 60: 34 once Act III is reached; Session 61: 37 once the Clockwork Belfry is; Session 65: 40 at the Summit; Session 69: 50 once Act IV is open. */
  val itemCeiling: Int get() = if (Act4State.open(this)) LootGenerator.STARFALL_ITEM_LEVEL else if (act3.summited) LootGenerator.SUMMIT_ITEM_LEVEL else if (act3.climbed) LootGenerator.BELFRY_ITEM_LEVEL else if (act3.ascended) LootGenerator.ACT3_ITEM_LEVEL else if (act2.vesperaSlain) LootGenerator.VESPERA_ITEM_LEVEL else LootGenerator.MAX_ITEM_LEVEL
  /** Session 43: the hidden TESTING43 Cat ([DevPreset]): only this hero sees the Trap Proving Ground. */
  val provingGround: Boolean get() = DevPreset.isTester(profile)
  val stats: Stats get() = Progression.stats(heroClass, level, equipment, passives, passiveRanks, runes)
  /** Session 38: the Unique powers at work, and how many charges the Healing Flask holds with them. */
  val powers: Set<UniquePower> get() = equipment.powers
  val maxFlask: Int get() = Flask.MAX_CHARGES + if (UniquePower.EXTRA_FLASK in powers) 1 else 0
  /** The Major Keystones the hero has allocated. */
  val keystones: Set<Keystone> get() = PassiveTree.keystones(passives)
  fun has(k: Keystone): Boolean = k.nodeId in passives

  fun hasKey(k: SealKey): Boolean = k.held(this)

  /** Attunes [w] (no change if already attuned). */
  fun attune(w: Waystone): HeroState = if (w in waystones) this else copy(waystones = waystones + w)

  /** One point per level gained, minus the ones already spent. */
  val unspentPoints: Int get() = (level - 1) - pointsSpent
  /** Session 53: every passive point spent, each Capstone rank counting as one. */
  val pointsSpent: Int get() = PassiveTree.spent(passives, passiveRanks)
  fun rank(nodeId: String): Int = PassiveTree.rank(nodeId, passives, passiveRanks)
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

  fun canAllocate(nodeId: String): Boolean = PassiveTree.canAllocate(nodeId, passives, unspentPoints, passiveRanks, heroClass)

  /** Spends a point on [nodeId]: takes it, or (Session 53) raises an owned Capstone or (Session 94) Endgame Mastery by a rank. Null if it can't be. */
  fun allocate(nodeId: String): HeroState? = when {
    !canAllocate(nodeId) -> null
    nodeId in passives -> copy(passiveRanks = passiveRanks + (nodeId to rank(nodeId) + 1))
    else -> copy(passives = passives + nodeId)
  }

  /** Session 53: what unlearning the whole web costs in gold. */
  val respecCost: Int get() = pointsSpent * PassiveTree.RESPEC_GOLD_PER_POINT

  /** Session 53: every point back (Capstone and Mastery ranks and Keystones too) for [respecCost] gold. Null with nothing spent or too little gold. */
  fun respec(): HeroState? =
    if (passives.isEmpty() || gold < respecCost) null else copy(gold = gold - respecCost, passives = emptySet(), passiveRanks = emptyMap())

  fun addToBag(item: Item): HeroState? = if (bagFull) null else copy(bag = bag + item)

  /** Why [item] can't be worn by this hero (its level requirement; Session 56: no bag room for both hands' gear), or null if it can. */
  fun equipBlocker(item: Item): String? = when {
    item.slot == Slot.CROWN_RUNE -> CrownRunes.NOT_WORN
    item.slot == Slot.RIFT_CREST -> RiftCrests.NOT_WORN
    item.slot == Slot.STAR_LENS -> StarLenses.NOT_WORN
    item.requiredLevel > level -> "Requires Lv ${item.requiredLevel}"
    equipment[item.slot] != null && equipment.displacedBy(item) != null && bagFull -> "Needs a free bag slot"
    else -> null
  }

  fun canEquip(item: Item): Boolean = equipBlocker(item) == null

  /**
   * Moves [item] from the bag into its slot; the replaced piece goes back into the bag. Null if it
   * isn't bagged or the hero is below its level requirement. (Gear worn before Session 4 stays worn.)
   */
  fun equip(item: Item): HeroState? {
    if (bag.none { it.id == item.id }) return null
    if (!canEquip(item)) return null
    val other = equipment.displacedBy(item)
    val (eq, old) = equipment.equip(item)
    val newBag = bag.filterNot { it.id == item.id } + listOfNotNull(old, other)
    return copy(equipment = eq, bag = newBag)
  }

  fun unequip(slot: Slot): HeroState? {
    if (bagFull) return null
    val (eq, old) = equipment.unequip(slot)
    old ?: return null
    return copy(equipment = eq, bag = bag + old)
  }

  /** Session 54: why [item] can't be set in the Jewel Socket [socketId], or null if it can. */
  fun socketBlocker(socketId: String, item: Item): String? {
    val socket = PassiveTree.socket(socketId) ?: return "There is no such socket."
    return when {
      item.rune == null -> "Only a Crown-Rune fits a Jewel Socket."
      bag.none { it.id == item.id } -> "That rune isn't in your bag."
      !socket.open(passives) -> "Allocate ${socket.beside.joinToString(" or ") { it.displayName }} to open this socket."
      item.requiredLevel > level -> "Requires Lv ${item.requiredLevel}"
      else -> null
    }
  }

  /** Session 54: sets a bagged Crown-Rune in [socketId]; the rune it replaces takes its place in the bag. Null if [socketBlocker] objects. */
  fun socketRune(socketId: String, item: Item): HeroState? {
    if (socketBlocker(socketId, item) != null) return null
    val rune = bag.first { it.id == item.id }
    return copy(bag = bag.filterNot { it.id == rune.id } + listOfNotNull(runes[socketId]), runes = runes + (socketId to rune))
  }

  /** Takes the rune out of [socketId], open or not. Null if it is empty or the bag is full. */
  fun unsocketRune(socketId: String): HeroState? {
    val rune = runes[socketId] ?: return null
    return if (bagFull) null else copy(bag = bag + rune, runes = runes - socketId)
  }

  fun sell(item: Item): HeroState? =
    if (bag.none { it.id == item.id }) null else copy(bag = bag.filterNot { it.id == item.id }, gold = gold + item.sellPrice)

  fun buy(item: Item): HeroState? =
    if (gold < item.buyPrice || bagFull) null else copy(gold = gold - item.buyPrice, bag = bag + item)

  /** The item with [id], whether bagged or worn. */
  fun findItem(id: Long): Item? = bag.firstOrNull { it.id == id } ?: equipment.items.values.firstOrNull { it.id == id }

  /** Swaps in [updated] wherever the item with its id lives (bag position or worn slot). */
  fun replaceItem(updated: Item): HeroState {
    val inBag = bag.indexOfFirst { it.id == updated.id }
    if (inBag >= 0) return copy(bag = bag.toMutableList().also { it[inBag] = updated })
    val worn = equipment.items.entries.firstOrNull { it.value.id == updated.id } ?: return this
    return copy(equipment = Equipment(equipment.items + (worn.key to updated)))
  }

  /** Grimfang's Root-Den opens once Elder Aldous has sent the hero after him. */
  val rootDenUnlocked: Boolean get() = quest.stage != QuestStage.NOT_STARTED

  /** The Ossuary Sanctum opens once the Abbey quest is accepted (the crypts themselves are gated by [cryptUnlocked]). */
  val sanctumUnlocked: Boolean get() = cryptUnlocked && abbeyQuest.stage != QuestStage.NOT_STARTED

  /** Session 13: the Abbey Causeway opens with the First Waystone Key (Grimfang slain). */
  val causewayUnlocked: Boolean get() = Chronicle.waystoneKeyFound(this)

  /** "Breach the Causeway" is offered once the Briar Hollow quest is turned in. */
  val causewayOffered: Boolean get() = quest.stage == QuestStage.COMPLETE

  /** The Sunken Abbey crypt door opens once the Briar Hollow quest's work is done. */
  val cryptUnlocked: Boolean
    get() = quest.stage == QuestStage.READY_TO_TURN_IN || quest.stage == QuestStage.COMPLETE

  fun regionQuest(q: RegionQuest): RegionQuestState = when (q) {
    RegionQuest.FOUNDRY -> foundryQuest
    RegionQuest.HIGHROAD -> highroadQuest
  }

  fun withRegionQuest(q: RegionQuest, state: RegionQuestState): HeroState = when (q) {
    RegionQuest.FOUNDRY -> copy(foundryQuest = state)
    RegionQuest.HIGHROAD -> copy(highroadQuest = state)
  }

  /** Quest 3 is offered once the Abbey quest is turned in; quest 4 once quest 3 is. */
  fun regionQuestOffered(q: RegionQuest): Boolean = when (q) {
    RegionQuest.FOUNDRY -> abbeyQuest.stage == QuestStage.COMPLETE
    RegionQuest.HIGHROAD -> foundryQuest.stage == QuestStage.COMPLETE
  }

  /** The Foundry's sluice-gate (and Ironwhisker's Works) open once Elder Aldous sends the hero there. */
  val foundryUnlocked: Boolean get() = cryptUnlocked && foundryQuest.stage != QuestStage.NOT_STARTED

  /** The Highroad gate (and the Inquisitor's Court) open once quest 4 is accepted. */
  val highroadUnlocked: Boolean get() = foundryUnlocked && highroadQuest.stage != QuestStage.NOT_STARTED

  /** The stat sheet change from equipping [item] instead of what is in its slot. */
  fun deltaIfEquipped(item: Item): Stats {
    val (eq, _) = equipment.equip(item)
    return Progression.stats(heroClass, level, eq, passives, passiveRanks, runes) - stats
  }

  companion object {
    const val BAG_CAPACITY = 24
  }
}
