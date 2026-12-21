package com.example.froddom.domain

/**
 * Session 43: a hidden developer preset for proving traps on a real device. A **Ginger Cat Paladin** named **TESTING43** (any case)
 * starts at Level 22 with every passive point spent, fast gear (Swiftstrider Boots, a Scout's Cloak, a solid Sun-Scepter, shield,
 * visor, torc and signet), every waystone attuned and every region of the campaign open up to Vane's Court, and only this hero sees
 * the **Trap Proving Ground** buttons (pause menu and Oakhaven's waystone). Everyone else's menus stay exactly as they were.
 * Nothing is saved for it: it is recognised from the hero's name and class alone.
 */
object DevPreset {
  const val NAME = "TESTING43"
  val CLASS = HeroClass.PALADIN
  const val LEVEL = 22
  const val BOOTS = "Swiftstrider Boots"
  const val CLOAK = "Scout's Cloak"

  /** Is [profile] the dev tester (a Cat named TESTING43, in any case)? */
  fun isTester(profile: HeroProfile): Boolean = profile.heroClass == CLASS && profile.name.trim().equals(NAME, ignoreCase = true)

  /**
   * The passives a Level 22 tester holds (21 points): the whole of Valor and Swiftness short of their keystones, Swift Scavenger, and the
   * near side of Stuffing & Grit. Every node is reachable from a root or an earlier one ([PassiveTree.canAllocate], tested).
   */
  val PASSIVES: List<String> = listOf(
    "v1", "v2", "v3", "v4", "v5", "v6", "v7", "v8",
    "s1", "s2", "s3", "s4", "s5", "s6", "s7", "s8", "sk",
    "g1", "g2", "g4", "g5",
  )

  /** The tester's gear: iLvl 22 Rares on the best bases, two of them built for speed. */
  fun gear(firstId: Long): List<Item> {
    var id = firstId
    fun piece(name: String, base: String, vararg affixes: Pair<AffixType, Int>): Item {
      val b = requireNotNull(LootGenerator.base(base)) { "unknown base $base" }
      return Item(id++, name, b.slot, Rarity.RARE, LEVEL, b.implicit(LEVEL), affixes.map { (t, v) -> Affix(t, v) }, b.name)
    }
    return listOf(
      piece(BOOTS, "Windrunner Boots", AffixType.MOVE_SPEED to 14, AffixType.MAX_HP to 60, AffixType.ARMOUR to 30),
      piece(CLOAK, "Chainmoss Hauberk", AffixType.MOVE_SPEED to 10, AffixType.MAX_HP to 90, AffixType.ARMOUR to 40),
      piece("Proving Sun-Scepter", "Sun-Scepter", AffixType.FLAT_DAMAGE to 22, AffixType.ATTACK_SPEED to 12, AffixType.CRIT_CHANCE to 8),
      piece("Proving Bulwark", "Tower of Bark", AffixType.ARMOUR to 40, AffixType.MAX_HP to 70),
      piece("Proving Visor", "Full Visor", AffixType.MAX_HP to 70, AffixType.ARMOUR to 30),
      piece("Proving Torc", "Heartwood Torc", AffixType.MAX_HP to 60, AffixType.LIFE_ON_HIT to 6),
      piece("Proving Signet", "Gold Signet", AffixType.MAX_HP to 50, AffixType.CRIT_CHANCE to 6),
    )
  }

  /** A fresh TESTING43 hero for [profile]: see the class comment. */
  fun newHero(profile: HeroProfile): HeroState {
    val gear = gear(1L)
    val eq = gear.fold(Equipment()) { e, item -> e.equip(item).first }
    return HeroState(
      profile,
      level = LEVEL,
      gold = 5000,
      forgeShards = 200,
      equipment = eq,
      nextItemId = 1L + gear.size,
      passives = PASSIVES.toSet(),
      quest = QuestState(QuestStage.COMPLETE, QuestState.REQUIRED_KILLS, true),
      causewayQuest = CausewayQuestState(QuestStage.COMPLETE, CausewayQuestState.REQUIRED_KILLS, true),
      abbeyQuest = AbbeyQuestState(QuestStage.COMPLETE, AbbeyQuestState.REQUIRED_KILLS, true),
      foundryQuest = RegionQuestState(QuestStage.COMPLETE, RegionQuest.FOUNDRY.requiredKills, true),
      highroadQuest = RegionQuestState(QuestStage.ACTIVE, 0, false),
      waystones = Waystone.entries.toSet(),
      sealKeys = SealKey.entries.toSet(),
      story = StoryState(introsSeen = StoryAct.entries.toSet()),
    )
  }
}
