package com.example.froddom.domain

/**
 * Session 69: **Act IV: The Fallen Star**. Archon Solarius's fall wakes the **Starlight Lift** in his Throne Sanctuary, which crosses the Astral Bridge to an
 * observatory hung in the night above the Spire. Its quests are Astronomer Lyra's, beside the stone.
 *
 * - Chapter 1, **Quest XV, Fragments of the Fallen Star** (Lv 41–44): defeat Star-Seer Aelira at the far end of **The Starfall Sanctum**.
 *
 * - Chapter 2 (Session 70), **Quest XVI, Warden of the Star-Road** (Lv 45–47): through the arch behind her dais, defeat Lord Malakor on **The Astral Causeway**.
 * - Chapter 3 and the finale (Session 71), **Quest XVII, Crown of the Fallen Heavens** (Lv 48–50): through the Star-Gate behind his altar, defeat Celestial Sovereign Aurelion in
 *   **The Star-Crown Observatory**.
 *
 * Saved as `act4=<entered>,<fragments stage>,<aeliraSlain>,<causeway>,<warden stage>,<malakorSlain>,<observatory>,<crown stage>,<aurelionSlain>` (additive: missing or corrupt reads the defaults).
 */
data class Act4State(
  /** The hero has crossed the Astral Bridge: the Act is open and its waystone answers. */
  val entered: Boolean = false,
  val fragments: QuestStage = QuestStage.NOT_STARTED,
  val aeliraSlain: Boolean = false,
  /** Session 70: the hero has walked the Star-Road: the Astral Causeway's waystone answers. */
  val causeway: Boolean = false,
  val warden: QuestStage = QuestStage.NOT_STARTED,
  val malakorSlain: Boolean = false,
  /** Session 71: the hero has stepped through the Star-Gate: the Observatory's waystone answers. */
  val observatory: Boolean = false,
  val crown: QuestStage = QuestStage.NOT_STARTED,
  val aurelionSlain: Boolean = false,
) {
  /** Chapter 1 is told, and the Star-Road arch is lit. */
  val sanctumCleared: Boolean get() = fragments == QuestStage.COMPLETE
  /** Chapter 2 is told, and the Star-Gate stands open towards the Act's finale. */
  val roadCleared: Boolean get() = warden == QuestStage.COMPLETE
  /** The Act is told to its end. */
  val complete: Boolean get() = crown == QuestStage.COMPLETE

  fun enter(): Act4State = if (entered) this else copy(entered = true)
  fun acceptFragments(): Act4State = if (entered && fragments == QuestStage.NOT_STARTED) copy(fragments = QuestStage.ACTIVE).settle() else this
  /** A Star-Seer who fell before the quest was taken stays fallen. */
  fun aeliraFell(): Act4State = copy(aeliraSlain = true).settle()
  fun turnInFragments(): Act4State = if (fragments == QuestStage.READY_TO_TURN_IN) copy(fragments = QuestStage.COMPLETE) else this
  fun walkRoad(): Act4State = if (causeway) this else copy(causeway = true)
  fun acceptWarden(): Act4State = if (sanctumCleared && warden == QuestStage.NOT_STARTED) copy(warden = QuestStage.ACTIVE).settle() else this
  /** Likewise a Warden. */
  fun malakorFell(): Act4State = copy(malakorSlain = true).settle()
  fun turnInWarden(): Act4State = if (warden == QuestStage.READY_TO_TURN_IN) copy(warden = QuestStage.COMPLETE) else this
  fun passGate(): Act4State = if (observatory) this else copy(observatory = true)
  fun acceptCrown(): Act4State = if (roadCleared && crown == QuestStage.NOT_STARTED) copy(crown = QuestStage.ACTIVE).settle() else this
  /** Likewise a Sovereign. */
  fun aurelionFell(): Act4State = copy(aurelionSlain = true).settle()
  fun turnInCrown(): Act4State = if (crown == QuestStage.READY_TO_TURN_IN) copy(crown = QuestStage.COMPLETE) else this
  private fun settle(): Act4State = copy(
    fragments = if (fragments == QuestStage.ACTIVE && aeliraSlain) QuestStage.READY_TO_TURN_IN else fragments,
    warden = if (warden == QuestStage.ACTIVE && malakorSlain) QuestStage.READY_TO_TURN_IN else warden,
    crown = if (crown == QuestStage.ACTIVE && aurelionSlain) QuestStage.READY_TO_TURN_IN else crown,
  )

  fun encode(): String = "$entered,${fragments.name},$aeliraSlain,$causeway,${warden.name},$malakorSlain,$observatory,${crown.name},$aurelionSlain"

  /** What Astronomer Lyra says in the Sanctum's lee. */
  fun lyraDialogue(name: String): String = when (fragments) {
    QuestStage.NOT_STARTED ->
      "Careful of the edge, it goes down further than arithmetic. Lyra, astronomer. You put out a sun to get here, $name, so you'll have seen what fell the same night: a star, " +
        "in a thousand pieces. Our Star-Seer, Aelira, gathered them up, and now she hears it talking. Keep off the Astral Wells when they brighten, " +
        "and take the fragments from her. (Lv ${ActPacing.ACT_VII_SANCTUM.first}–${ActPacing.ACT_VII_SANCTUM.last})"
    QuestStage.ACTIVE ->
      "Aelira keeps the great dais at the far end of the terraces. Her glaive takes a wide half-moon in front of her, so get behind it. When she looks up, look down: " +
        "three stars fall, and they fall on you. Past half her strength the ring she burns is safe only close in or far out."
    QuestStage.READY_TO_TURN_IN -> "The whole sky went quiet. You have them, $name? All of them? Then take this. It fell with the star, and I've never known who it was meant for until now."
    QuestStage.COMPLETE -> when (warden) {
      QuestStage.NOT_STARTED ->
        "I've laid the fragments out as they fell. They don't make a star, $name. They make a map. The arch behind her dais is lit, and past it a road runs over nothing at all. " +
          "Lord Malakor was set to guard it, before the void got into him through the cracks in his own armour. He guards it still, from everyone. " +
          "Walk through and relieve him. (Lv ${ActPacing.ACT_VII_CAUSEWAY.first}–${ActPacing.ACT_VII_CAUSEWAY.last})"
      QuestStage.ACTIVE ->
        "The road has cracked across, and the cracks open one after another: wait for one, then cross. Malakor stands at the altar. If he opens a rift under you, walk, and don't stop walking until " +
          "it bursts. Past half his strength he calls the lightning, and swings before you've got your breath back."
      QuestStage.READY_TO_TURN_IN -> "He laid the sword down? Himself? ...Then he's off duty at last, and so is the road. This was his, $name, from when he still knew what he was keeping. Take it."
      QuestStage.COMPLETE -> when (crown) {
        QuestStage.NOT_STARTED ->
          "There's a gate behind his altar, and it stands open tonight. I've read it, $name. The star never fell. It was thrown. Aurelion sits through there, who wove the heavens and has taken against " +
            "what he made. Aelira heard him. Malakor let him in. Take the crown off him before he throws another. (Lv ${ActPacing.ACT_VII_OBSERVATORY.first}–${ActPacing.ACT_VII_OBSERVATORY.last})"
        QuestStage.ACTIVE ->
          "When he lifts both hands, stop hitting him and move: the sky comes down where you stood. His little ones carry starlight, and it fills a Flask. Then twice the whole hall will burn, and there will be one " +
            "gold dome. Forget him. He'll barely feel you. Stay under it, go where it goes, and step out from under his fists."
        QuestStage.READY_TO_TURN_IN -> "I counted them just now, $name. The stars. They're all there. Not one of them moved. He left you this, whether he meant to or not, and I've added what I had put by."
        QuestStage.COMPLETE ->
          "You did it, $name. Aurelion has fallen, and every star is back where it belongs. Two roads are open to you now. The Rift Stone takes Rift Crests, for the higher Rifts: Tiers ${Rifts.GATE_TIER + 1} to ${Rifts.STARFALL_TIER}. " +
            "The Starlight Astrolabe turns the Star Chart: set a Star-Lens in it to open a Vision, and beat the Guardian there to light its star. " +
            "Both stand here in the Lee, either side of the waystone, and there is another pair in Oakhaven Watch."
      }
    }
  }

  companion object {
    const val ACT_NUMERAL = "Act IV"
    const val ACT_TITLE = "$ACT_NUMERAL: The Fallen Star"
    const val FRAGMENTS_TITLE = "Fragments of the Fallen Star"
    const val FRAGMENTS_NUMERAL = "Quest XV"
    const val FRAGMENTS_GOLD = 15000
    const val FRAGMENTS_SHARDS = 380
    val FRAGMENTS_XP = Progression.turnInXp(44)
    const val FRAGMENTS_ITEM_LEVEL = 44
    const val BRIDGE_SEALED = "The Starlight Lift hangs dark. While Archon Solarius holds the sun up here, no star will answer it."

    const val ROAD_DARK = "An arch of cold star-metal, and nothing in it but the night. It is waiting for something."

    // Session 70: Chapter 2.
    const val WARDEN_TITLE = "Warden of the Star-Road"
    const val WARDEN_NUMERAL = "Quest XVI"
    const val WARDEN_GOLD = 17000
    const val WARDEN_SHARDS = 420
    val WARDEN_XP = Progression.turnInXp(46)
    const val WARDEN_ITEM_LEVEL = 47
    const val GATE_DARK = "A greater arch, cold and shut. It was made to be opened from this side, and only once its Warden is relieved."

    // Session 71: Chapter 3, the Act's finale.
    const val CROWN_TITLE = "Crown of the Fallen Heavens"
    const val CROWN_NUMERAL = "Quest XVII"
    const val CROWN_GOLD = 24000
    const val CROWN_SHARDS = 520
    val CROWN_XP = Progression.turnInXp(48)
    const val CROWN_ITEM_LEVEL = LootGenerator.STARFALL_ITEM_LEVEL

    /** The Starlight Lift runs once Solarius has fallen. */
    fun bridgeOpen(h: HeroState): Boolean = h.act3.solariusSlain || h.act4.entered

    /** Quest XIV handed in, or the bridge crossed: gear reaches iLvl [LootGenerator.STARFALL_ITEM_LEVEL] and the Crests of Tiers 13–15 are about. */
    fun open(h: HeroState): Boolean = h.act3.complete || h.act4.entered

    fun decode(s: String?): Act4State {
      val p = s?.split(",") ?: return Act4State()
      return Act4State(
        entered = p[0] == "true",
        fragments = QuestStage.entries.firstOrNull { it.name == p.getOrNull(1) } ?: return Act4State(),
        aeliraSlain = p.getOrNull(2) == "true",
        causeway = p.getOrNull(3) == "true",
        warden = QuestStage.entries.firstOrNull { it.name == p.getOrNull(4) } ?: QuestStage.NOT_STARTED,
        malakorSlain = p.getOrNull(5) == "true",
        observatory = p.getOrNull(6) == "true",
        crown = QuestStage.entries.firstOrNull { it.name == p.getOrNull(7) } ?: QuestStage.NOT_STARTED,
        aurelionSlain = p.getOrNull(8) == "true",
      )
    }
  }
}
