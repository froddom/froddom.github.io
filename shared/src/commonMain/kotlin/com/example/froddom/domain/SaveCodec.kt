package com.example.froddom.domain

/**
 * Plain-text save format for [HeroState] (one string in DataStore). Line-based so it is easy to
 * read in a debugger; unknown or corrupt input decodes to null rather than crashing.
 *
 * ```
 * v1
 * name=<escaped>
 * class=PALADIN
 * level=3 ...
 * item=<slot|bag>;id;slot;rarity;ilvl;name;implicit;affix:val,affix:val
 * ```
 *
 * Session 2 added keys to v1 without a version bump (`shards=`, `quest2=`), and Session 3 added
 * `orbs=`, `waystones=`, a 12th stat (Block Chance) and an 8th item field (the base name). Session 4
 * added `quest3=` / `quest4=` and a 9th item field (temper rank); Session 7 added `story=` (Act intros
 * seen as a bitmask, Crown reforged, hunts completed) and `hunt=` (the running Blighted Hunt). Session 8 added
 * `keys=` (Lair Seal Keys), `side=` (side quests), `filters=` (loot filter) and a 10th item field (Forging
 * Potential); Session 12 `tally=`; Session 13 `causeway=` (the bridge quest), `rift=` (highest Rift Tier, Rifts
 * closed) and three more stat values (Damage Reduction, Cooldown Reduction, Find); Session 14 four more (Holy, Shadow,
 * Heavy Hit, Evasion) and `filters=` became the Loot Filter (`rarity:..,ilvl:..,slots:..,class:..`, old `hideNormal` = Magic+; Session 25 writes `gear:` for the slot groups, with the new Off-Hand group); Session 53 `ranks=` (Capstone ranks above the first, `pc1:3,mc1:2`); Session 54 `item=socket:<id>;` lines (Crown-Runes in the Passive Web) and an 11th item field (a rune's amplification); Session 55 a 12th (a Rift Crest's `tier:MOD.MOD`); Session 62 `uid=` ([HeroState.saveId]); Session 97 `offerings=` (the Star-Offerings' pouch) and `guide=` (the endgame guide seen); Session 103 `apex=keys;wins;opened` ([ApexState]); Session 104 `campaign=` (the new player's guide seen): every key and field is optional and defaults sensibly, so older saves load unchanged. The shared stash is its own `stash1`
 * document of `item=` lines.
 */
object SaveCodec {
  private const val VERSION = "v1"
  private const val SOCKET = "socket:"
  /** Session 76: `item=stash:<1..4>;`, an item in one of the hero's own stash tabs. */
  private const val STASH = "stash:"

  fun encode(s: HeroState): String = buildString {
    appendLine(VERSION)
    appendLine("name=${esc(s.profile.name)}")
    appendLine("class=${s.heroClass.name}")
    if (s.saveId.isNotEmpty()) appendLine("uid=${s.saveId}")
    appendLine("level=${s.level}")
    appendLine("xp=${s.xp}")
    appendLine("gold=${s.gold}")
    appendLine("passives=${s.passives.sorted().joinToString(",")}")
    if (s.passiveRanks.isNotEmpty()) appendLine("ranks=${PassiveTree.encodeRanks(s.passiveRanks)}")
    appendLine("flask=${s.flask.charges},${s.flask.killProgress}")
    appendLine("quest=${s.quest.stage.name},${s.quest.briarKills},${s.quest.grimfangSlain}")
    appendLine("nextItemId=${s.nextItemId}")
    appendLine("shards=${s.forgeShards}")
    appendLine("quest2=${s.abbeyQuest.stage.name},${s.abbeyQuest.cryptKills},${s.abbeyQuest.abbotSlain}")
    appendLine("orbs=${s.orbs.encode()}")
    appendLine("waystones=${Waystone.encode(s.waystones)}")
    appendLine("quest3=${s.foundryQuest.encode()}")
    appendLine("quest4=${s.highroadQuest.encode()}")
    appendLine("story=${s.story.encode()}")
    s.story.hunt?.let { appendLine("hunt=${it.encode()}") }
    appendLine("keys=${SealKey.encode(s.sealKeys)}")
    appendLine("side=${QuestBoard.encode(s.sideQuests)}")
    appendLine("tally=${s.ledger.encode()}")
    appendLine("causeway=${s.causewayQuest.encode()}")
    appendLine("explored=${s.exploration.encode()}")
    appendLine("rift=${s.rift.encode()}")
    if (s.chart != ChartState()) appendLine("chart=${s.chart.encode()}")
    if (s.starOfferings.isNotEmpty()) appendLine("offerings=${StarOffering.encode(s.starOfferings)}")
    if (s.endgameGuideSeen) appendLine("guide=true")
    if (s.campaignGuideSeen) appendLine("campaign=true")
    if (s.attunedStars.isNotEmpty()) appendLine("attuned=${AttunedStars.encode(s.attunedStars)}")
    if (s.apex != ApexState()) appendLine("apex=${s.apex.encode()}")
    appendLine("filters=${s.lootFilter.encode()}")
    appendLine("act2=${s.act2.encode()}")
    appendLine("act3=${s.act3.encode()}")
    appendLine("act4=${s.act4.encode()}")
    appendLine("resume=${s.resumeAt.name}")
    appendLine("heralds=${Unlock.encode(s.heralds)}")
    s.equipment.items.values.forEach { appendLine("item=worn;" + item(it)) }
    s.runes.forEach { (socket, rune) -> appendLine("item=$SOCKET$socket;" + item(rune)) }
    s.bag.forEach { appendLine("item=bag;" + item(it)) }
    StashTab.PERSONAL.forEach { tab -> tab.items(s).forEach { appendLine("item=$STASH${tab.number};" + item(it)) } }
  }

  fun decode(text: String?): HeroState? = runCatching {
    if (text == null) return null
    val lines = text.lines().filter { it.isNotBlank() }
    if (lines.firstOrNull() != VERSION) return null
    val kv = mutableMapOf<String, String>()
    val worn = mutableListOf<Item>()
    val runes = mutableMapOf<String, Item>()
    val bag = mutableListOf<Item>()
    val stash = mutableMapOf<StashTab, List<Item>>()
    for (line in lines.drop(1)) {
      val eq = line.indexOf('=')
      if (eq < 0) continue
      val key = line.substring(0, eq)
      val value = line.substring(eq + 1)
      if (key == "item") {
        val where = value.substringBefore(';')
        val item = parseItem(value.substringAfter(';')) ?: continue
        val socket = where.removePrefix(SOCKET).takeIf { where.startsWith(SOCKET) && PassiveTree.socket(it) != null && it !in runes && item.rune != null }
        val tab = if (where.startsWith(STASH)) StashTab.personal(where.removePrefix(STASH).toIntOrNull()) else null
        if (tab != null) stash[tab] = (stash[tab].orEmpty() + item).take(StashTab.SLOTS)
        else if (socket != null) runes[socket] = item else if (where == "worn" && item.slot in Slot.GEAR) worn += item else bag += item
      } else kv[key] = value
    }
    val heroClass = HeroClass.fromId(kv["class"]) ?: return null
    val profile = HeroProfile.create(unesc(kv["name"] ?: ""), heroClass)
    val flask = kv["flask"]?.split(",")?.let { Flask(it[0].toInt().coerceIn(0, Flask.MAX_CHARGES + 1), it[1].toInt()) } ?: Flask()
    val quest = kv["quest"]?.split(",")?.let { QuestState(QuestStage.valueOf(it[0]), it[1].toInt(), it[2].toBoolean()) } ?: QuestState()
    val quest2 = kv["quest2"]?.split(",")?.let { AbbeyQuestState(QuestStage.valueOf(it[0]), it[1].toInt(), it[2].toBoolean()) }
      ?: AbbeyQuestState()
    val level = (kv["level"]?.toInt() ?: 1).coerceIn(1, Progression.MAX_LEVEL)
    val passives = PassiveTree.rightful(PassiveTree.withoutRivals(kv["passives"].orEmpty().split(",").filter { PassiveTree.node(it) != null }), heroClass)
    val ranks = PassiveTree.decodeRanks(kv["ranks"], passives)
    val affordable = PassiveTree.spent(passives, ranks) <= level - 1
    val hero = HeroState(
      profile = profile,
      level = level,
      xp = kv["xp"]?.toInt() ?: 0,
      gold = kv["gold"]?.toInt() ?: 0,
      equipment = Equipment(worn.associateBy { it.slot }),
      bag = bag.take(HeroState.BAG_CAPACITY),
      passives = if (affordable) passives else emptySet(),
      passiveRanks = if (affordable) ranks else emptyMap(),
      flask = flask,
      quest = quest,
      nextItemId = kv["nextItemId"]?.toLong() ?: ((worn + runes.values + bag + stash.values.flatten()).maxOfOrNull { it.id } ?: 0L) + 1,
      forgeShards = (kv["shards"]?.toInt() ?: 0).coerceAtLeast(0),
      abbeyQuest = quest2,
      orbs = OrbPouch.decode(kv["orbs"]),
      waystones = Waystone.decode(kv["waystones"]),
      foundryQuest = RegionQuestState.decode(kv["quest3"]),
      highroadQuest = RegionQuestState.decode(kv["quest4"]),
      story = StoryState.decode(kv["story"], kv["hunt"]),
      sealKeys = SealKey.decode(kv["keys"]),
      sideQuests = QuestBoard.decode(kv["side"]),
      ledger = QuestLedger.decode(kv["tally"]),
      causewayQuest = CausewayQuestState.decode(kv["causeway"]),
      exploration = Exploration.decode(kv["explored"]),
      rift = RiftState.decode(kv["rift"]),
      chart = ChartState.decode(kv["chart"]),
      lootFilter = LootFilter.decode(kv["filters"]),
      act2 = Act2State.decode(kv["act2"]),
      act3 = Act3State.decode(kv["act3"]),
      act4 = Act4State.decode(kv["act4"]),
      resumeAt = ActTab.QUESTS.map { Waystone.hub(it) }.firstOrNull { it.name == kv["resume"] } ?: Waystone.OAKHAVEN,
      runes = runes,
      saveId = kv["uid"].orEmpty().filter { it.isLetterOrDigit() }.take(32),
      stash = stash,
      starOfferings = StarOffering.decode(kv["offerings"]),
      endgameGuideSeen = kv["guide"] == "true",
      campaignGuideSeen = kv["campaign"] == "true",
      attunedStars = AttunedStars.decode(kv["attuned"], ChartState.decode(kv["chart"])),
      apex = ApexState.decode(kv["apex"]),
      heralds = Unlock.decode(kv["heralds"], RiftState.decode(kv["rift"]), ChartState.decode(kv["chart"])),
    )
    hero.copy(flask = flask.copy(charges = minOf(flask.charges, hero.maxFlask)))
  }.getOrNull()

  private const val STASH_VERSION = "stash1"

  fun encodeStash(stash: SharedStash): String = buildString {
    appendLine(STASH_VERSION)
    stash.items.forEach { appendLine("item=stash;" + item(it)) }
  }

  /** The chest's contents; missing, unknown or corrupt text decodes to an empty chest (bad lines are skipped). */
  fun decodeStash(text: String?): SharedStash {
    val lines = text?.lines()?.filter { it.isNotBlank() } ?: return SharedStash()
    if (lines.firstOrNull() != STASH_VERSION) return SharedStash()
    val items = lines.drop(1).filter { it.startsWith("item=") }
      .mapNotNull { parseItem(it.removePrefix("item=").substringAfter(';')) }
    return SharedStash(items.take(SharedStash.CAPACITY))
  }

  private fun item(i: Item): String = listOf(
    i.id.toString(), i.slot.name, i.rarity.name, i.itemLevel.toString(), esc(i.name),
    statsToString(i.implicit), i.affixes.joinToString(",") { "${it.type.name}:${it.value}" }, esc(i.baseName),
    i.temper.toString(), i.forgingPotential.toString(),
  ).joinToString(";") + (if (i.amplify > 0 || i.isMap) ";${i.amplify}" else "") + ((i.crest?.encode() ?: i.lens?.encode())?.let { ";$it" } ?: "")

  private fun parseItem(s: String): Item? = runCatching {
    val p = s.split(";")
    val id = p[0].toLong()
    val itemLevel = p[3].toInt()
    val slot = Slot.valueOf(p[1])
    // Session 55: a Crest whose modifiers can't be read keeps its tier, which its item level gives away.
    val crest = if (slot != Slot.RIFT_CREST) null else RiftCrest.decode(p.getOrNull(11)) ?: RiftCrest(RiftCrests.TIERS.firstOrNull { RiftCrests.itemLevel(it) == itemLevel } ?: RiftCrests.TIERS.first)
    // Session 74: a Star-Lens is its Vision, so one that can't be read (a Vision no longer on the chart) is dropped.
    val lens = if (slot != Slot.STAR_LENS) null else StarLens.decode(p.getOrNull(11)) ?: return null
    Item(
      id = id,
      slot = slot,
      rarity = Rarity.valueOf(p[2]),
      // Session 75: a map is worth what its tier is worth now, whatever it was when it dropped.
      itemLevel = crest?.let { RiftCrests.itemLevel(it.tier) } ?: lens?.let { StarLenses.itemLevel(it.vision) } ?: itemLevel,
      name = unesc(p[4]),
      implicit = statsFromString(p[5]),
      affixes = p.getOrNull(6).orEmpty().split(",").filter { it.isNotEmpty() }.map {
        Affix(AffixType.valueOf(it.substringBefore(':')), it.substringAfter(':').toInt())
      },
      baseName = unesc(p.getOrNull(7).orEmpty()),
      temper = (p.getOrNull(8)?.toIntOrNull() ?: 0).coerceIn(0, Blacksmith.MAX_TEMPER),
      // Session 8: the 10th field; older items get their deterministic starting potential.
      forgingPotential = p.getOrNull(9)?.toIntOrNull()?.coerceIn(0, ForgingPotential.MAX) ?: ForgingPotential.initial(id, itemLevel),
      amplify = (p.getOrNull(10)?.toIntOrNull() ?: 0).coerceIn(0, CrownRunes.MAX_AMPLIFY),
      crest = crest,
      lens = lens,
    )
  }.getOrNull()

  /** Session 94: % Max HP, which no item rolls, is written only where there is some, so an older save's lines stay as they were. */
  private fun statsToString(s: Stats) = StatKind.entries.filter { it != StatKind.MAX_HP_PCT || s.maxHpPct != 0 }.joinToString(",") { it.of(s).toString() }

  private fun statsFromString(s: String): Stats {
    val v = s.split(",").map { it.toInt() }
    fun at(i: Int) = v.getOrElse(i) { 0 } // Session 1–2 saves have 11 values (no Block Chance); pre-Session 13 saves 12; pre-Session 14 saves 15; pre-Session 35 saves 19; pre-Session 94 saves 24
    return Stats(at(0), at(1), at(2), at(3), at(4), at(5), at(6), at(7), at(8), at(9), at(10), at(11), at(12), at(13), at(14), at(15), at(16), at(17), at(18),
      at(19), at(20), at(21), at(22), at(23), at(24))
  }

  private fun esc(s: String) = s.replace("%", "%25").replace(";", "%3B").replace("\n", "%0A").replace(",", "%2C")
  private fun unesc(s: String) = s.replace("%2C", ",").replace("%0A", "\n").replace("%3B", ";").replace("%25", "%")
}
