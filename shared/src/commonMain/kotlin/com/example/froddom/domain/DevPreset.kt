package com.example.froddom.domain

/**
 * Session 43: a hidden developer preset for proving traps on a real device. A hero named **TESTING43** (any case, trimmed; Session 44:
 * of any class, it used to be the Ginger Cat Paladin only) starts at Level 29 with every passive point spent, fast gear (Swiftstrider Boots, a Scout's Cloak, a solid Sun-Scepter, shield,
 * visor, torc and signet), every waystone of both Acts attuned (Session 49), every region of Act I open up to Vane's Court, and only this hero sees
 * the **Trap Proving Ground** buttons (pause menu and Oakhaven's waystone). Everyone else's menus stay exactly as they were.
 * The Proving Ground buttons are recognised from the hero's name alone; the level and gear are saved like any hero's, and a tester
 * saved below Level 29 (made before the preset, or before Session 44 in another class) is rebuilt by [promote] when its slot is played.
 */
object DevPreset {
  const val NAME = "TESTING43"
  const val LEVEL = 29
  const val ITEM_LEVEL = 28
  const val BOOTS = "Swiftstrider Boots"
  const val CLOAK = "Scout's Cloak"

  const val GOLD = 2500
  const val SHARDS = 200

  /** Is [profile] the dev tester (a hero of any class named TESTING43, in any case)? */
  fun isTester(profile: HeroProfile): Boolean = profile.name.trim().equals(NAME, ignoreCase = true)

  /** The tester's main-hand base: its class's signature weapon. */
  fun weaponBase(heroClass: HeroClass): String = when (heroClass) {
    HeroClass.PALADIN -> "Sun-Scepter"
    HeroClass.WARLOCK -> "Bramble-Staff"
    HeroClass.TEDDY_GUARDIAN -> "Oak-Maul"
    HeroClass.WEASEL_SKIRMISHER -> "Fang-Dirk"
  }

  /**
   * The passives a Level 29 tester holds (28 points): the whole of Valor and Swiftness short of their keystones, Swift Scavenger, and
   * all of Stuffing & Grit short of its keystone, with the first three of Hexcraft. Every node is reachable from a root or an earlier one ([PassiveTree.canAllocate], tested).
   */
  val PASSIVES: List<String> = listOf(
    "v1", "v2", "v3", "v4", "v5", "v6", "v7", "v8",
    "s1", "s2", "s3", "s4", "s5", "s6", "s7", "s8", "sk",
    "g1", "g2", "g3", "g4", "g5", "g6", "g7", "g8",
    "h1", "h2", "h3",
  )

  /** The tester's gear: iLvl 28 Rares on the best bases, two of them built for speed. */
  fun gear(firstId: Long, heroClass: HeroClass = HeroClass.PALADIN): List<Item> {
    var id = firstId
    fun piece(name: String, base: String, vararg affixes: Pair<AffixType, Int>): Item {
      val b = requireNotNull(LootGenerator.base(base)) { "unknown base $base" }
      return Item(id++, name, b.slot, Rarity.RARE, ITEM_LEVEL, b.implicit(ITEM_LEVEL), affixes.map { (t, v) -> Affix(t, v) }, b.name)
    }
    return listOf(
      piece(BOOTS, "Windrunner Boots", AffixType.MOVE_SPEED to 16, AffixType.MAX_HP to 78, AffixType.ARMOUR to 38),
      piece(CLOAK, "Chainmoss Hauberk", AffixType.MOVE_SPEED to 12, AffixType.MAX_HP to 115, AffixType.ARMOUR to 50),
      piece("Proving ${weaponBase(heroClass)}", weaponBase(heroClass), AffixType.FLAT_DAMAGE to 28, AffixType.ATTACK_SPEED to 14, AffixType.CRIT_CHANCE to 9),
      piece("Proving Bulwark", "Tower of Bark", AffixType.ARMOUR to 50, AffixType.MAX_HP to 90),
      piece("Proving Visor", "Full Visor", AffixType.MAX_HP to 90, AffixType.ARMOUR to 38),
      piece("Proving Torc", "Heartwood Torc", AffixType.MAX_HP to 78, AffixType.LIFE_ON_HIT to 7),
      piece("Proving Signet", "Gold Signet", AffixType.MAX_HP to 65, AffixType.CRIT_CHANCE to 7),
    )
  }

  /** A fresh TESTING43 hero for [profile]: see the class comment. */
  fun newHero(profile: HeroProfile): HeroState {
    val gear = gear(1L, profile.heroClass)
    val eq = gear.fold(Equipment()) { e, item -> e.equip(item).first }
    return HeroState(
      profile,
      level = LEVEL,
      gold = GOLD,
      forgeShards = SHARDS,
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
      // Session 45: the Deepdelve Descent Stair stands open. Quests V–IX are untouched, so each can be tested; the waystones skip their gates.
      act2 = Act2State(descentOpen = true),
    )
  }

  /**
   * Session 44: the hero a saved slot should play as. A tester below [LEVEL] (saved before the preset existed, or a non-Cat
   * TESTING43 from v0.43, which ignored other classes) is rebuilt as a fresh preset; everyone else is returned unchanged. Session 52: a
   * tester saved before a region was added has its waystone attuned too.
   */
  fun promote(hero: HeroState): HeroState =
    if (isTester(hero.profile) && hero.level < LEVEL) newHero(hero.profile)
    else if (isTester(hero.profile) && hero.waystones.size < Waystone.entries.size) hero.copy(waystones = Waystone.entries.toSet()) else hero
}
