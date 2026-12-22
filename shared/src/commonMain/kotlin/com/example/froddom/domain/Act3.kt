package com.example.froddom.domain

/**
 * Session 60: **Act III: The Sunstone Spire**, Chapter 1. Matriarch Vespera's fall unseals the **Sunstone Lift** on the Lantern-Hold's upper shelf;
 * riding it is always the hero's own choice (a prompt, [LIFT_PROMPT]), and a second lift leads back down.
 *
 * - **Quest X, The Ascent to Highreach** (Lv 31–34), from Juniper the Beacon-Keeper at the Hearth Outpost: light the three Sunstone Beacons along
 *   **The Sunstone Approach**, each once its garrison is down, and defeat the Watchtower's Gate Captain.
 *
 * Saved as `act3=<ascended>,<ascent stage>,<beacon mask>,<captainSlain>` (additive: missing or corrupt reads the defaults).
 */
data class Act3State(
  /** The hero has ridden the lift at least once: the Act is open, its waystone answers and items reach iLvl [LootGenerator.ACT3_ITEM_LEVEL]. */
  val ascended: Boolean = false,
  val ascent: QuestStage = QuestStage.NOT_STARTED,
  /** Which Sunstone Beacons burn (a bit each). */
  val beaconMask: Int = 0,
  val captainSlain: Boolean = false,
) {
  val beacons: Int get() = (0 until BEACONS).count { beaconLit(it) }
  fun beaconLit(i: Int): Boolean = beaconMask and (1 shl i) != 0

  fun ascend(): Act3State = if (ascended) this else copy(ascended = true)
  fun acceptAscent(): Act3State = if (ascended && ascent == QuestStage.NOT_STARTED) copy(ascent = QuestStage.ACTIVE).settle() else this
  /** Beacon [i] lit, and the Captain's fall: both kept even before the quest is taken. */
  fun lightBeacon(i: Int): Act3State = if (i !in 0 until BEACONS) this else copy(beaconMask = beaconMask or (1 shl i)).settle()
  fun captainFell(): Act3State = copy(captainSlain = true).settle()
  fun turnInAscent(): Act3State = if (ascent == QuestStage.READY_TO_TURN_IN) copy(ascent = QuestStage.COMPLETE) else this
  private fun settle(): Act3State = if (ascent == QuestStage.ACTIVE && beacons >= BEACONS && captainSlain) copy(ascent = QuestStage.READY_TO_TURN_IN) else this

  fun encode(): String = "$ascended,${ascent.name},$beaconMask,$captainSlain"

  /** What Juniper says at the Hearth Outpost. */
  fun juniperDialogue(name: String): String = when (ascent) {
    QuestStage.NOT_STARTED ->
      "You came up from the Hold? Then cousin Pip was right about you, $name! I'm Juniper, keeper of the Sunstone Beacons, or I was, until Highreach shut its " +
        "gates and turned its garrison on the road. Light the three beacons along the citadel approach, and bring down the Gate Captain at the Watchtower. " +
        "Mind the sun-blades on the bridges, they never stop swinging. (Lv ${ActPacing.ACT_VI_APPROACH.first}–${ActPacing.ACT_VI_APPROACH.last})"
    QuestStage.ACTIVE ->
      "$beacons of $BEACONS beacons lit. " + (if (beacons < BEACONS) "Clear the garrison round each one first: a beacon won't take with crossbows trained on it." else "The whole cliff is shining!") +
        (if (captainSlain) " And the Gate Captain is down!" else " The Gate Captain holds the Watchtower yard, at the east end.")
    QuestStage.READY_TO_TURN_IN -> "Three beacons burning and the Watchtower silent! They'll see that light all the way down to the Hold. This was the armoury's best, $name. It's yours."
    QuestStage.COMPLETE -> "The road to Highreach is lit, $name, and it stays lit. The fire here is always warm, and the lift goes both ways."
  }

  companion object {
    const val ACT_NUMERAL = "Act III"
    const val ACT_TITLE = "$ACT_NUMERAL: The Sunstone Spire"
    const val BEACONS = 3
    const val ASCENT_TITLE = "The Ascent to Highreach"
    const val ASCENT_NUMERAL = "Quest X"
    const val ASCENT_GOLD = 6500
    const val ASCENT_SHARDS = 180
    const val ASCENT_XP = 52000
    const val ASCENT_ITEM_LEVEL = 33
    val LIFT_PROMPT = "Ascend to The Sunstone Approach? ($ACT_NUMERAL · Recommended Lv ${ActPacing.ACT_VI_APPROACH.first}+)"
    const val LIFT_SEALED = "The Sunstone Lift is sealed, its amber dark. Something in the deep holds it shut: Matriarch Vespera."

    /** The lift runs once Vespera has fallen. */
    fun liftOpen(h: HeroState): Boolean = h.act2.vesperaSlain || h.act3.ascended

    fun decode(s: String?): Act3State {
      val p = s?.split(",") ?: return Act3State()
      if (p.size < 4) return Act3State()
      return Act3State(
        ascended = p[0] == "true",
        ascent = QuestStage.entries.firstOrNull { it.name == p[1] } ?: return Act3State(),
        beaconMask = (p[2].toIntOrNull() ?: 0) and ((1 shl BEACONS) - 1),
        captainSlain = p[3] == "true",
      )
    }
  }
}
