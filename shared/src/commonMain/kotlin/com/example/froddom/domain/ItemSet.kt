package com.example.froddom.domain

import kotlin.random.Random

/**
 * One named piece of a [ItemSet]: its slot, the base it is cut from, and its fixed affixes. Session 75: [weight] is how often it falls beside the
 * set's other pieces: [CORE] for the common ones, [CHASE] for the one an endgame set is hunted for.
 */
data class SetPiece(val name: String, val slot: Slot, val baseName: String, val affixes: List<AffixType>, val weight: Float = CORE) {
  companion object {
    /** [weight] of a common piece, and of the one that completes an endgame set. */
    const val CORE = 1f
    const val CHASE = 0.25f
  }
}

/** A set bonus tier: active while at least [pieces] pieces of the set are worn. */
data class SetBonus(val pieces: Int, val stats: Stats)

/**
 * Themed woodland Set items (green). Each tier of [bonuses] adds to the ones before it. Piece names are unique across sets and identify a Set item in
 * saves (a Set item's [Item.name] is its piece name), so never rename one.
 *
 * Session 75: a set drops only at item levels inside its [window], as a Unique does: the first four belong to Acts I and II, the four [endgame] ones
 * to iLvl [ENDGAME_LEVEL]-50. Between the two a Set drop is a Rare ([LootGenerator.rollSetItem]). An endgame set is three common pieces, always
 * boots, gauntlets (worn in the ring's place: Froddom has no glove slot) and a helm, and one [SetPiece.CHASE] piece that completes it. Like a Unique it can be tempered and never
 * worked with an orb. Worn whole it comes close to four Rares crafted to five affixes, and passes four as they drop (`Session75Test` holds it there).
 */
enum class ItemSet(
  val displayName: String,
  val forClass: HeroClass,
  val pieces: List<SetPiece>,
  val bonuses: List<SetBonus>,
  /** The item levels it drops at. */
  val minItemLevel: Int,
  val maxItemLevel: Int,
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
      SetBonus(2, Stats(armour = 60, blockChance = 8, maxHp = 50, damagePct = 15)),
      SetBonus(4, Stats(damagePct = 45, maxHp = 110, lifeOnHit = 9, attackSpeedPct = 12)),
    ),
    5, 22,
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
      SetBonus(2, Stats(spellPowerPct = 25, maxMana = 40, maxHp = 60)),
      SetBonus(4, Stats(castSpeedPct = 18, critChance = 10, spellPowerPct = 30)),
    ),
    5, 22,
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
      SetBonus(2, Stats(maxHp = 90, lifeOnHit = 6, heavyHitPct = 14)),
      SetBonus(4, Stats(maxHp = 130, damagePct = 40, armour = 60, attackSpeedPct = 10)),
    ),
    5, 22,
  ),
  /** Session 21: the Weasel Skirmisher's 3-piece set (Hood, Jerkin, Boots). 2 pieces: Evasion and crit; all 3: speed and damage. */
  NIGHT_WEASEL_WHISPER(
    "Night-Weasel's Whisper", HeroClass.WEASEL_SKIRMISHER,
    listOf(
      SetPiece("Night-Weasel's Hood", Slot.HEAD, "Shadow Hood", listOf(AffixType.CRIT_CHANCE, AffixType.MAX_HP, AffixType.ATTACK_SPEED)),
      SetPiece("Night-Weasel's Jerkin", Slot.CHEST, "Chainmoss Hauberk", listOf(AffixType.MAX_HP, AffixType.ARMOUR, AffixType.LIFE_ON_HIT)),
      SetPiece("Night-Weasel's Pawboots", Slot.BOOTS, "Hare-Hide Boots", listOf(AffixType.MOVE_SPEED, AffixType.CRIT_CHANCE, AffixType.FLAT_DAMAGE)),
    ),
    listOf(
      SetBonus(2, Stats(evasionPct = 8, critChance = 8, maxHp = 40)),
      SetBonus(3, Stats(attackSpeedPct = 16, damagePct = 28, moveSpeedPct = 8)),
    ),
    8, 24,
  ),

  // ---- Session 75: the endgame sets, one a class: iLvl 35 (the Clockwork Belfry) to 50. ----
  DEN_KINGS_IRONHIDE(
    "The Undying Den-King", HeroClass.TEDDY_GUARDIAN,
    listOf(
      SetPiece("Den-King's Stompers", Slot.BOOTS, "Ironroot Sabatons", listOf(AffixType.MAX_HP, AffixType.ARMOUR, AffixType.MOVE_SPEED, AffixType.DAMAGE_REDUCTION)),
      SetPiece("Den-King's Gauntlets", Slot.RING, "Gold Signet", listOf(AffixType.MAX_HP, AffixType.FLAT_DAMAGE, AffixType.LIFE_ON_HIT, AffixType.ATTACK_SPEED)),
      SetPiece("Den-King's Great-Helm", Slot.HEAD, "Full Visor", listOf(AffixType.MAX_HP, AffixType.ARMOUR, AffixType.SKILL_DAMAGE, AffixType.LIFE_ON_HIT)),
      SetPiece("Den-King's Stonebreaker", Slot.MAIN_HAND, "Oak-Maul", listOf(AffixType.FLAT_DAMAGE, AffixType.SKILL_DAMAGE, AffixType.ATTACK_SPEED, AffixType.CRIT_CHANCE), SetPiece.CHASE),
    ),
    listOf(
      SetBonus(2, Stats(maxHp = 130, armour = 60)),
      SetBonus(3, Stats(heavyHitPct = 20, attackSpeedPct = 15)),
      SetBonus(4, Stats(damagePct = 35, maxHp = 60, damageReductionPct = 3, lifeOnHit = 6)),
    ),
    35, LootGenerator.STARFALL_ITEM_LEVEL,
  ),
  MOONLESS_MASQUERADE(
    "The Moonless Masquerade", HeroClass.WEASEL_SKIRMISHER,
    listOf(
      SetPiece("Moonless Soft-Steps", Slot.BOOTS, "Windrunner Boots", listOf(AffixType.MOVE_SPEED, AffixType.CRIT_CHANCE, AffixType.MAX_HP, AffixType.COOLDOWN_REDUCTION)),
      SetPiece("Moonless Claw-Rings", Slot.RING, "Gold Signet", listOf(AffixType.FLAT_DAMAGE, AffixType.CRIT_CHANCE, AffixType.ATTACK_SPEED, AffixType.MAX_HP)),
      SetPiece("Moonless Mask", Slot.HEAD, "Shadow Hood", listOf(AffixType.SKILL_DAMAGE, AffixType.MAX_HP, AffixType.CRIT_CHANCE, AffixType.LIFE_ON_HIT)),
      SetPiece("Moonless Fang", Slot.MAIN_HAND, "Fang-Dirk", listOf(AffixType.FLAT_DAMAGE, AffixType.SKILL_DAMAGE, AffixType.ATTACK_SPEED, AffixType.CRIT_CHANCE), SetPiece.CHASE),
    ),
    listOf(
      SetBonus(2, Stats(critChance = 8, evasionPct = 8)),
      SetBonus(3, Stats(attackSpeedPct = 20, maxHp = 140)),
      SetBonus(4, Stats(damagePct = 55, critChance = 10, cooldownReductionPct = 10, lifeOnHit = 12)),
    ),
    35, LootGenerator.STARFALL_ITEM_LEVEL,
  ),
  SUNLESS_DEEP_REGALIA(
    "Regalia of the Sunless Deep", HeroClass.WARLOCK,
    listOf(
      SetPiece("Sunless Slippers", Slot.BOOTS, "Windrunner Boots", listOf(AffixType.MOVE_SPEED, AffixType.ARMOUR, AffixType.MAX_HP, AffixType.MAX_MANA)),
      SetPiece("Sunless Digging-Rings", Slot.RING, "Moonstone Ring", listOf(AffixType.SPELL_POWER, AffixType.CRIT_CHANCE, AffixType.MAX_HP, AffixType.CAST_SPEED)),
      SetPiece("Sunless Cowl", Slot.HEAD, "Starweave Circlet", listOf(AffixType.MAX_MANA, AffixType.MAX_HP, AffixType.CAST_SPEED, AffixType.COOLDOWN_REDUCTION)),
      SetPiece("Sunless Vestments", Slot.CHEST, "Midnight Vestments", listOf(AffixType.MAX_MANA, AffixType.MAX_HP, AffixType.ARMOUR, AffixType.DAMAGE_REDUCTION), SetPiece.CHASE),
    ),
    listOf(
      SetBonus(2, Stats(spellPowerPct = 10, maxMana = 60)),
      SetBonus(3, Stats(castSpeedPct = 8, maxHp = 60)),
      SetBonus(4, Stats(shadowDamagePct = 15, critChance = 3, maxHp = 40, cooldownReductionPct = 5)),
    ),
    35, LootGenerator.STARFALL_ITEM_LEVEL,
  ),
  DAWNGUARD_VIGIL(
    "Vigil of the Dawnguard", HeroClass.PALADIN,
    listOf(
      SetPiece("Dawnguard Greaves", Slot.BOOTS, "Ironroot Sabatons", listOf(AffixType.MAX_HP, AffixType.ARMOUR, AffixType.MOVE_SPEED, AffixType.COOLDOWN_REDUCTION)),
      SetPiece("Dawnguard Gauntlets", Slot.RING, "Gold Signet", listOf(AffixType.FLAT_DAMAGE, AffixType.ATTACK_SPEED, AffixType.CRIT_CHANCE, AffixType.MAX_HP)),
      SetPiece("Dawnguard Visor", Slot.HEAD, "Full Visor", listOf(AffixType.MAX_HP, AffixType.ARMOUR, AffixType.SKILL_DAMAGE, AffixType.LIFE_ON_HIT)),
      SetPiece("Dawnguard Cuirass", Slot.CHEST, "Ironbark Plate", listOf(AffixType.MAX_HP, AffixType.ARMOUR, AffixType.DAMAGE_REDUCTION, AffixType.SKILL_DAMAGE), SetPiece.CHASE),
    ),
    listOf(
      SetBonus(2, Stats(holyDamagePct = 25, blockChance = 6)),
      SetBonus(3, Stats(attackSpeedPct = 15, maxHp = 150)),
      SetBonus(4, Stats(damagePct = 36, critChance = 5, armour = 60, lifeOnHit = 8)),
    ),
    35, LootGenerator.STARFALL_ITEM_LEVEL,
  );

  val window: IntRange get() = minItemLevel..maxItemLevel
  /** What [LootGenerator.setItem] adds to a middling affix: early pieces have to carry two Acts on three lines, the endgame ones have four and more bonuses. */
  val affixBoost: Float get() = if (endgame) AFFIX_BOOST else EARLY_BOOST
  /** One of Session 75's, whose last piece is the chase. */
  val endgame: Boolean get() = minItemLevel >= ENDGAME_LEVEL

  /** A piece of it, drawn by [SetPiece.weight]. */
  fun pick(random: Random): SetPiece {
    var r = random.nextFloat() * pieces.sumOf { it.weight.toDouble() }.toFloat()
    for (p in pieces) {
      r -= p.weight
      if (r < 0f) return p
    }
    return pieces.first()
  }

  /** Tooltip lines: "2-Piece: +40 Armour, +8% Block Chance" with whether [worn] pieces activate it. */
  fun tooltipLines(worn: Int): List<Pair<String, Boolean>> =
    bonuses.map { b -> "${b.pieces}-Piece: " + b.stats.lines().joinToString(", ") { it.text } to (worn >= b.pieces) }

  /** Bonus stats for [worn] pieces: every tier whose piece count is met. */
  fun bonusFor(worn: Int): Stats = Stats.sum(bonuses.filter { worn >= it.pieces }.map { it.stats })

  companion object {
    /** Session 75: the item level the endgame sets start dropping at (it was 15, for Night-Weasel's Whisper, from Session 21). */
    const val ENDGAME_LEVEL = 35
    /** How much likelier a Set drop is to be the hero's own class's. */
    const val OWN_CLASS = 3

    /** The sets a random Set drop at [itemLevel] can be. */
    fun droppableAt(itemLevel: Int): List<ItemSet> = entries.filter { itemLevel in it.window }

    /** One of the sets that drop at [itemLevel], [OWN_CLASS] times as often one of [heroClass]'s; null where none does. */
    fun pickAt(itemLevel: Int, heroClass: HeroClass?, random: Random): ItemSet? =
      droppableAt(itemLevel).flatMap { s -> List(if (s.forClass == heroClass) OWN_CLASS else 1) { s } }.randomOrNull(random)

    /** Set items roll their fixed affixes this much higher than a Rare would (the early ones more: [affixBoost]). */
    const val AFFIX_BOOST = 1.2f
    const val EARLY_BOOST = 1.5f

    private val byPiece: Map<String, ItemSet> = entries.flatMap { s -> s.pieces.map { it.name to s } }.toMap()

    fun ofPiece(name: String): ItemSet? = byPiece[name]
    fun piece(name: String): SetPiece? = byPiece[name]?.pieces?.firstOrNull { it.name == name }

    /** Every active set bonus for what is worn. */
    fun bonus(eq: Equipment): Stats = Stats.sum(entries.map { it.bonusFor(eq.piecesOf(it)) })
  }
}
