package com.example.froddom.domain

/** One named piece of a [ItemSet]: its slot, the base it is cut from, and its three fixed affixes. */
data class SetPiece(val name: String, val slot: Slot, val baseName: String, val affixes: List<AffixType>)

/** A set bonus tier: active while at least [pieces] pieces of the set are worn. */
data class SetBonus(val pieces: Int, val stats: Stats)

/**
 * Themed woodland Set items (green). Wearing 2 pieces of a set grants its first bonus, 4 pieces
 * (3 for Session 21's Night-Weasel's Whisper) the second as well. Piece names are unique across sets and identify a Set item in saves (a Set
 * item's [Item.name] is its piece name), so never rename one.
 */
enum class ItemSet(
  val displayName: String,
  val forClass: HeroClass,
  val pieces: List<SetPiece>,
  val bonuses: List<SetBonus>,
  /** Session 21: random Set drops roll this set only at this item level or above (the endgame sets). */
  val minItemLevel: Int = 1,
) {
  MARMALADE_SUNDAY_BEST(
    "Lord Marmalade's Sunday Best", HeroClass.PALADIN,
    listOf(
      SetPiece("Tea-Stained Tabard", Slot.CHEST, "Quilted Gambeson", listOf(AffixType.MAX_HP, AffixType.ARMOUR, AffixType.LIFE_ON_HIT)),
      SetPiece("Tin-Lid Buckler", Slot.OFF_HAND, "Acorn Buckler", listOf(AffixType.ARMOUR, AffixType.MAX_HP, AffixType.CRIT_CHANCE)),
      SetPiece("Butter-Knife of Justice", Slot.MAIN_HAND, "Thorn Sword", listOf(AffixType.FLAT_DAMAGE, AffixType.ATTACK_SPEED, AffixType.CRIT_CHANCE)),
      SetPiece("Velvet Slippers", Slot.BOOTS, "Mossy Sandals", listOf(AffixType.MOVE_SPEED, AffixType.MAX_HP, AffixType.ARMOUR)),
    ),
    listOf(
      SetBonus(2, Stats(armour = 40, blockChance = 8)),
      SetBonus(4, Stats(damagePct = 25, maxHp = 60, lifeOnHit = 5)),
    ),
  ),
  BURROW_MASTER_NIGHTWEAR(
    "Burrow-Master's Nightwear", HeroClass.WARLOCK,
    listOf(
      SetPiece("Moth-Eaten Nightcap", Slot.HEAD, "Wool Hood", listOf(AffixType.MAX_MANA, AffixType.CAST_SPEED, AffixType.MAX_HP)),
      SetPiece("Abyssal Trowel", Slot.MAIN_HAND, "Willow Wand", listOf(AffixType.FLAT_DAMAGE, AffixType.CAST_SPEED, AffixType.CRIT_CHANCE)),
      SetPiece("Candle-Wax Robe", Slot.CHEST, "Rabbit-Hide Robe", listOf(AffixType.MAX_MANA, AffixType.MAX_HP, AffixType.ARMOUR)),
      SetPiece("Slipper-Claws", Slot.BOOTS, "Hobnail Boots", listOf(AffixType.MOVE_SPEED, AffixType.CAST_SPEED, AffixType.LIFE_ON_HIT)),
    ),
    listOf(
      SetBonus(2, Stats(spellPowerPct = 20, maxMana = 40)),
      SetBonus(4, Stats(castSpeedPct = 20, critChance = 10, spellPowerPct = 30)),
    ),
  ),
  BEARIUM_PATCHWORK_REGALIA(
    "Bearium's Patchwork Regalia", HeroClass.TEDDY_GUARDIAN,
    listOf(
      SetPiece("Spare Button Band", Slot.RING, "Copper Band", listOf(AffixType.MAX_HP, AffixType.LIFE_ON_HIT, AffixType.ARMOUR)),
      SetPiece("Stuffing-Packed Bracers", Slot.OFF_HAND, "Acorn Buckler", listOf(AffixType.ARMOUR, AffixType.MAX_HP, AffixType.ATTACK_SPEED)),
      SetPiece("Woollen Great-Scarf", Slot.AMULET, "Bone Charm", listOf(AffixType.MAX_HP, AffixType.MOVE_SPEED, AffixType.CRIT_CHANCE)),
      SetPiece("Thimble-Studded Mitts", Slot.MAIN_HAND, "Oak Cudgel", listOf(AffixType.FLAT_DAMAGE, AffixType.ATTACK_SPEED, AffixType.LIFE_ON_HIT)),
    ),
    listOf(
      SetBonus(2, Stats(maxHp = 60, lifeOnHit = 4)),
      SetBonus(4, Stats(maxHp = 100, damagePct = 20, armour = 30)),
    ),
  ),
  /**
   * Session 21: the Weasel Skirmisher's 3-piece endgame set (Hood, Jerkin, Boots), dropping from iLvl
   * 15 ([ENDGAME_LEVEL]: late Act III onward and every Rift). 2 pieces: Evasion and crit; all 3: speed and damage.
   */
  NIGHT_WEASEL_WHISPER(
    "Night-Weasel's Whisper", HeroClass.WEASEL_SKIRMISHER,
    listOf(
      SetPiece("Night-Weasel's Hood", Slot.HEAD, "Shadow Hood", listOf(AffixType.CRIT_CHANCE, AffixType.MAX_HP, AffixType.ATTACK_SPEED)),
      SetPiece("Night-Weasel's Jerkin", Slot.CHEST, "Chainmoss Hauberk", listOf(AffixType.MAX_HP, AffixType.ARMOUR, AffixType.LIFE_ON_HIT)),
      SetPiece("Night-Weasel's Pawboots", Slot.BOOTS, "Hare-Hide Boots", listOf(AffixType.MOVE_SPEED, AffixType.CRIT_CHANCE, AffixType.FLAT_DAMAGE)),
    ),
    listOf(
      SetBonus(2, Stats(evasionPct = 8, critChance = 6)),
      SetBonus(3, Stats(attackSpeedPct = 15, damagePct = 25, moveSpeedPct = 8)),
    ),
    minItemLevel = 15, // ENDGAME_LEVEL
  );

  /** Tooltip lines: "2-Piece: +40 Armour, +8% Block Chance" with whether [worn] pieces activate it. */
  fun tooltipLines(worn: Int): List<Pair<String, Boolean>> =
    bonuses.map { b -> "${b.pieces}-Piece: " + b.stats.lines().joinToString(", ") { it.text } to (worn >= b.pieces) }

  /** Bonus stats for [worn] pieces: every tier whose piece count is met. */
  fun bonusFor(worn: Int): Stats = Stats.sum(bonuses.filter { worn >= it.pieces }.map { it.stats })

  companion object {
    /** Session 21: the item level the endgame sets start dropping at. */
    const val ENDGAME_LEVEL = 15

    /** The sets a random Set drop at [itemLevel] can be. */
    fun droppableAt(itemLevel: Int): List<ItemSet> = entries.filter { itemLevel >= it.minItemLevel }

    /** Set items roll their fixed affixes this much higher than a Rare would. */
    const val AFFIX_BOOST = 1.2f

    private val byPiece: Map<String, ItemSet> = entries.flatMap { s -> s.pieces.map { it.name to s } }.toMap()

    fun ofPiece(name: String): ItemSet? = byPiece[name]
    fun piece(name: String): SetPiece? = byPiece[name]?.pieces?.firstOrNull { it.name == name }

    /** Every active set bonus for what is worn. */
    fun bonus(eq: Equipment): Stats = Stats.sum(entries.map { it.bonusFor(eq.piecesOf(it)) })
  }
}
