package com.example.froddom.domain

/**
 * Session 69: **Act IV: The Fallen Star**. Archon Solarius's fall wakes the **Starlight Lift** in his Throne Sanctuary, which crosses the Astral Bridge to an
 * observatory hung in the night above the Spire. Its quests are Astronomer Vesper's (no kin of Gatekeeper Vesper of the Causeway), beside the stone.
 *
 * - Chapter 1, **Quest XIII, Fragments of the Fallen Star** (Lv 41–44): defeat Star-Seer Aelira at the far end of **The Starfall Sanctum**.
 *
 * Saved as `act4=<entered>,<fragments stage>,<aeliraSlain>` (additive: missing or corrupt reads the defaults).
 */
data class Act4State(
  /** The hero has crossed the Astral Bridge: the Act is open and its waystone answers. */
  val entered: Boolean = false,
  val fragments: QuestStage = QuestStage.NOT_STARTED,
  val aeliraSlain: Boolean = false,
) {
  /** Chapter 1 is told, and the way on lies open for the next. */
  val sanctumCleared: Boolean get() = fragments == QuestStage.COMPLETE

  fun enter(): Act4State = if (entered) this else copy(entered = true)
  fun acceptFragments(): Act4State = if (entered && fragments == QuestStage.NOT_STARTED) copy(fragments = QuestStage.ACTIVE).settle() else this
  /** A Star-Seer who fell before the quest was taken stays fallen. */
  fun aeliraFell(): Act4State = copy(aeliraSlain = true).settle()
  fun turnInFragments(): Act4State = if (fragments == QuestStage.READY_TO_TURN_IN) copy(fragments = QuestStage.COMPLETE) else this
  private fun settle(): Act4State = if (fragments == QuestStage.ACTIVE && aeliraSlain) copy(fragments = QuestStage.READY_TO_TURN_IN) else this

  fun encode(): String = "$entered,${fragments.name},$aeliraSlain"

  /** What Astronomer Vesper says in the Sanctum's lee. */
  fun vesperDialogue(name: String): String = when (fragments) {
    QuestStage.NOT_STARTED ->
      "Careful of the edge, it goes down further than arithmetic. Vesper, astronomer. You put out a sun to get here, $name, so you'll have seen what fell the same night: a star, " +
        "in a thousand pieces. Our Star-Seer, Aelira, gathered them up, and now she hears it talking. Keep off the Astral Wells when they brighten, " +
        "and take the fragments from her. (Lv ${ActPacing.ACT_VII_SANCTUM.first}–${ActPacing.ACT_VII_SANCTUM.last})"
    QuestStage.ACTIVE ->
      "Aelira keeps the great dais at the far end of the terraces. Her glaive takes a wide half-moon in front of her, so get behind it. When she looks up, look down: " +
        "three stars fall, and they fall on you. Past half her strength the ring she burns is safe only close in or far out."
    QuestStage.READY_TO_TURN_IN -> "The whole sky went quiet. You have them, $name? All of them? Then take this. It fell with the star, and I've never known who it was meant for until now."
    QuestStage.COMPLETE ->
      "I've laid the fragments out as they fell. They don't make a star, $name. They make a map. There is a road beyond her dais, going deeper into the dark, and it wasn't there yesterday. " +
        "Give me time to chart it. Until then the Rift Stone has Crests of Tiers ${Rifts.SUMMIT_TIER + 1} to ${Rifts.STARFALL_TIER} to answer."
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
    const val ROAD_OPEN = "The Star-Road runs on past the edge of Vesper's charts. Give the astronomer time to map it: $ACT_NUMERAL goes on from here."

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
      )
    }
  }
}
