package com.example.froddom.domain

/**
 * Session 14: the class-flavored signature bases ([ItemBase.signature]) and which of them each class prefers
 * ([ItemBase.classes]). The Loot Filter's class-base option highlights or keeps these.
 */
object ClassBases {
  /** Every signature base, in [LootGenerator.BASES] order. */
  val ALL: List<ItemBase> get() = LootGenerator.BASES.filter { it.signature }

  /** The signature bases [heroClass] prefers. */
  fun preferred(heroClass: HeroClass): List<ItemBase> = ALL.filter { heroClass in it.classes }

  /** Whether [item] is on one of [heroClass]'s preferred signature bases. */
  fun isPreferred(item: Item, heroClass: HeroClass): Boolean =
    LootGenerator.base(item.baseName)?.let { heroClass in it.classes } == true

  /** The signature base [item] is made on, if any. */
  fun signatureOf(item: Item): ItemBase? = LootGenerator.base(item.baseName)?.takeIf { it.signature }
}

/** The Loot Filter's rarity floor. */
enum class MinRarity(val label: String, val floor: Rarity) {
  ALL("All", Rarity.NORMAL),
  MAGIC("Magic+", Rarity.MAGIC),
  RARE("Rare+", Rarity.RARE),
}

/**
 * The Loot Filter's slot groups. Names are persisted: never rename one. Session 25 split the off hand (shields,
 * wands, tomes, the Wind-Up Burrito) out of [WEAPONS] into its own [OFF_HAND] toggle; see [LootFilter.decode] for
 * how older saves carry over.
 */
enum class SlotGroup(val label: String, val icon: String, val slots: Set<Slot>) {
  WEAPONS("Weapon", "🗡", setOf(Slot.MAIN_HAND)),
  OFF_HAND("Off-Hand", "🛡", setOf(Slot.OFF_HAND)),
  HELMS("Helms", "🎩", setOf(Slot.HEAD)),
  CHEST("Chest", "🥋", setOf(Slot.CHEST)),
  BOOTS("Boots", "🥾", setOf(Slot.BOOTS)),
  RINGS("Rings", "💍", setOf(Slot.RING)),
  AMULETS("Amulets", "📿", setOf(Slot.AMULET)),
  ;

  companion object {
    /** [slot]'s group (gear only: a Crown-Rune or Rift Crest has none). */
    fun of(slot: Slot): SlotGroup = entries.first { slot in it.slots }
  }
}

/**
 * The class-base option: [OFF]; [HIGHLIGHT] marks the hero's preferred signature bases on the ground with a gold
 * star and always shows them; [ONLY] also hides every other main-hand weapon and helm (other slots follow the
 * normal rules).
 */
enum class ClassBaseMode(val label: String) { OFF("Off"), HIGHLIGHT("Highlight"), ONLY("Only") }

/**
 * Session 14 Loot Filter (replaces Session 8's "Hide Normal Gear"), saved per hero as `filters=`. Gear that fails it is
 * neither drawn nor offered to the Loot button and stays on the ground, so loosening the filter shows it again.
 * Safety overrides: Set and Relic items always show, and so do orbs, Forge Shards, gold and quest tokens (they are
 * not items, see [shows]).
 */
data class LootFilter(
  val minRarity: MinRarity = MinRarity.ALL,
  /** Hide non-Set/non-Relic gear below this item level (0 = off). */
  val minItemLevel: Int = 0,
  val slots: Set<SlotGroup> = SlotGroup.entries.toSet(),
  val classBases: ClassBaseMode = ClassBaseMode.OFF,
) {
  /** Whether the filter hides anything at all (the Bag chip lights up). */
  val active: Boolean get() = this != LootFilter()

  /** Whether gear [item] is shown to a [heroClass] hero. */
  fun shows(item: Item, heroClass: HeroClass): Boolean {
    if (item.slot !in Slot.GEAR) return true // Session 54: a Crown-Rune is never hidden (Session 55: nor a Rift Crest)
    if (item.rarity.handcrafted || item.isRareBase || item.isRiftBase) return true // Session 35: nor can it hide a Wanderer's trophy
    val preferred = ClassBases.isPreferred(item, heroClass)
    if (classBases != ClassBaseMode.OFF && preferred) return true
    if (item.rarity < minRarity.floor) return false
    if (item.itemLevel < minItemLevel) return false
    if (SlotGroup.of(item.slot) !in slots) return false
    if (classBases == ClassBaseMode.ONLY && (item.slot == Slot.MAIN_HAND || item.slot == Slot.HEAD)) return false
    return true
  }

  /** Whether a dropped [item] gets the gold class-base star on the ground. */
  fun highlights(item: Item, heroClass: HeroClass): Boolean =
    classBases != ClassBaseMode.OFF && ClassBases.isPreferred(item, heroClass)

  fun withMinItemLevel(level: Int): LootFilter = copy(minItemLevel = level.coerceIn(0, MAX_ITEM_LEVEL))
  fun toggle(group: SlotGroup): LootFilter = copy(slots = if (group in slots) slots - group else slots + group)

  /**
   * `rarity:MAGIC,ilvl:5,gear:HELMS/RINGS,class:HIGHLIGHT`. Session 25 writes the slot groups under `gear:` (it was
   * `slots:`), so [decode] can tell a save that knows the Off-Hand toggle from an older one that does not.
   */
  fun encode(): String =
    "rarity:${minRarity.name},ilvl:$minItemLevel,$GEAR_KEY:${slots.sortedBy { it.ordinal }.joinToString("/") { it.name }},class:${classBases.name}"

  companion object {
    const val MAX_ITEM_LEVEL = LootGenerator.STARFALL_ITEM_LEVEL
    /** Session 25's slot-group key (see [encode]); [LEGACY_SLOTS_KEY] is the Session 14–24 one. */
    const val GEAR_KEY = "gear"
    const val LEGACY_SLOTS_KEY = "slots"

    private fun groups(text: String): Set<SlotGroup> =
      text.split("/").mapNotNull { n -> SlotGroup.entries.firstOrNull { it.name == n } }.toSet()

    /**
     * The slot groups of a Session 14–24 `slots:` list. Back then [SlotGroup.WEAPONS] covered both hands, so the new
     * [SlotGroup.OFF_HAND] follows it: on in the default (every save that never touched the filter), and off only
     * where the hero had already hidden weapons, so every filter keeps showing exactly what it showed before.
     */
    internal fun legacySlots(text: String): Set<SlotGroup> {
      val old = groups(text)
      return if (SlotGroup.WEAPONS in old) old + SlotGroup.OFF_HAND else old - SlotGroup.OFF_HAND
    }

    /**
     * Decodes [encode]; Session 8's `hideNormal` reads as Magic+, missing or empty text as the open default, and
     * every unknown or corrupt part falls back to its default. A pre-Session-25 `slots:` list gains the Off-Hand
     * toggle through [legacySlots]; with no slot list at all every group (Off-Hand included) is on.
     */
    fun decode(text: String?): LootFilter {
      if (text.isNullOrBlank()) return LootFilter()
      val parts = text.split(",")
      if ("hideNormal" in parts) return LootFilter(minRarity = MinRarity.MAGIC)
      val kv = parts.mapNotNull { p -> p.indexOf(':').takeIf { it > 0 }?.let { p.substring(0, it) to p.substring(it + 1) } }.toMap()
      return LootFilter(
        minRarity = MinRarity.entries.firstOrNull { it.name == kv["rarity"] } ?: MinRarity.ALL,
        minItemLevel = (kv["ilvl"]?.toIntOrNull() ?: 0).coerceIn(0, MAX_ITEM_LEVEL),
        slots = kv[GEAR_KEY]?.let(::groups) ?: kv[LEGACY_SLOTS_KEY]?.let(::legacySlots) ?: SlotGroup.entries.toSet(),
        classBases = ClassBaseMode.entries.firstOrNull { it.name == kv["class"] } ?: ClassBaseMode.OFF,
      )
    }
  }
}
