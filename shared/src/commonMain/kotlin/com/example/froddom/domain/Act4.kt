package com.example.froddom.domain

/**
 * Session 69: **Act IV: The Fallen Star**. Archon Solarius's fall wakes the **Starlight Lift** in his Throne Sanctuary, which crosses the Astral Bridge to an
 * observatory hung in the night above the Spire. Its quests are Astronomer Lyra's, beside the stone.
 *
 * - Chapter 1, **Quest XIII, Fragments of the Fallen Star** (Lv 41–44): defeat Star-Seer Aelira at the far end of **The Starfall Sanctum**.
 *
 * - Chapter 2 (Session 70), **Quest XIV, Warden of the Star-Road** (Lv 45–47): through the arch behind her dais, defeat Lord Malakor on **The Astral Causeway**.
 *
 * Saved as `act4=<entered>,<fragments stage>,<aeliraSlain>,<causeway>,<warden stage>,<malakorSlain>` (additive: missing or corrupt reads the defaults).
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
) {
  /** Chapter 1 is told, and the Star-Road arch is lit. */
  val sanctumCleared: Boolean get() = fragments == QuestStage.COMPLETE
  /** Chapter 2 is told, and the Star-Gate stands open towards the Act's finale. */
  val roadCleared: Boolean get() = warden == QuestStage.COMPLETE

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
  private fun settle(): Act4State = copy(
    fragments = if (fragments == QuestStage.ACTIVE && aeliraSlain) QuestStage.READY_TO_TURN_IN else fragments,
    warden = if (warden == QuestStage.ACTIVE && malakorSlain) QuestStage.READY_TO_TURN_IN else warden,
  )

  fun encode(): String = "$entered,${fragments.name},$aeliraSlain,$causeway,${warden.name},$malakorSlain"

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
      QuestStage.COMPLETE ->
        "There's a gate behind his altar, and it stands open tonight. I have pointed every glass I own at it and seen only my own eye. Whatever the star fell out of is through there. " +
          "Give me time to read it, $name. Until then the Rift Stone has Crests of Tiers ${Rifts.SUMMIT_TIER + 1} to ${Rifts.STARFALL_TIER} to answer."
    }
  }

  companion object {
    const val ACT_NUMERAL = "Act IV"
    const val ACT_TITLE = "$ACT_NUMERAL: The Fallen Star"
    const val FRAGMENTS_TITLE = "Fragments of the Fallen Star"
    const val FRAGMENTS_NUMERAL = "Quest XIII"
    const val FRAGMENTS_GOLD = 15000
    const val FRAGMENTS_SHARDS = 380
    const val FRAGMENTS_XP = 100000
    const val FRAGMENTS_ITEM_LEVEL = 44
    const val BRIDGE_SEALED = "The Starlight Lift hangs dark. While Archon Solarius holds the sun up here, no star will answer it."

    const val ROAD_DARK = "An arch of cold star-metal, and nothing in it but the night. It is waiting for something."

    // Session 70: Chapter 2.
    const val WARDEN_TITLE = "Warden of the Star-Road"
    const val WARDEN_NUMERAL = "Quest XIV"
    const val WARDEN_GOLD = 17000
    const val WARDEN_SHARDS = 420
    const val WARDEN_XP = 150000
    const val WARDEN_ITEM_LEVEL = 47
    const val GATE_DARK = "A greater arch, cold and shut. It was made to be opened from this side, and only once its Warden is relieved."
    const val GATE_OPEN = "The Star-Gate stands open, and the dark in it looks back. $ACT_NUMERAL's finale (Lv 48–50) lies through here, once Lyra has read the way."

    /** The Starlight Lift runs once Solarius has fallen. */
    fun bridgeOpen(h: HeroState): Boolean = h.act3.solariusSlain || h.act4.entered

    /** Quest XII handed in, or the bridge crossed: gear reaches iLvl [LootGenerator.STARFALL_ITEM_LEVEL] and the Crests of Tiers 13–15 are about. */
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
      )
    }
  }
}
