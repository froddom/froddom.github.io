package com.example.froddom.domain

/**
 * Session 60: **Act III: The Sunstone Spire**. Matriarch Vespera's fall unseals the **Sunstone Lift** on the Lantern-Hold's upper shelf;
 * riding it is always the hero's own choice (a prompt, [LIFT_PROMPT]), and a second lift leads back down. Both quests are Juniper the Beacon-Keeper's, at
 * the Hearth Outpost.
 *
 * - Chapter 1, **Quest X, The Ascent to Highreach** (Lv 31–34): light the three Sunstone Beacons along **The Sunstone Approach**, each once its garrison is
 *   down, and defeat the Watchtower's Gate Captain, whose fall opens the belfry gate behind him.
 * - Chapter 2 (Session 61), **Quest XI, The Resonant Chime** (Lv 34–37): still the three Chime-Bells that drive the corrupted Great Bell of **The Clockwork
 *   Belfry**, and defeat Belfry Master Corvus at its crown.
 *
 * Saved as `act3=<ascended>,<ascent stage>,<beacon mask>,<captainSlain>[,<climbed>,<chime stage>,<bell mask>,<corvusSlain>]` (additive: missing or corrupt
 * reads the defaults).
 */
data class Act3State(
  /** The hero has ridden the lift at least once: the Act is open, its waystone answers and items reach iLvl [LootGenerator.ACT3_ITEM_LEVEL]. */
  val ascended: Boolean = false,
  val ascent: QuestStage = QuestStage.NOT_STARTED,
  /** Which Sunstone Beacons burn (a bit each). */
  val beaconMask: Int = 0,
  val captainSlain: Boolean = false,
  /** Session 61: the hero has set foot in the Clockwork Belfry: items reach iLvl [LootGenerator.BELFRY_ITEM_LEVEL]. */
  val climbed: Boolean = false,
  val chime: QuestStage = QuestStage.NOT_STARTED,
  /** Which Chime-Bells are stilled (a bit each). */
  val bellMask: Int = 0,
  val corvusSlain: Boolean = false,
) {
  val beacons: Int get() = (0 until BEACONS).count { beaconLit(it) }
  fun beaconLit(i: Int): Boolean = beaconMask and (1 shl i) != 0
  val bells: Int get() = (0 until BELLS).count { bellStilled(it) }
  fun bellStilled(i: Int): Boolean = bellMask and (1 shl i) != 0
  /** The Great Bell has nothing left to drive it. */
  val greatBellSilent: Boolean get() = bells >= BELLS
  /** The gate at the back of the Watchtower yard: its keeper is down. */
  val belfryOpen: Boolean get() = captainSlain || climbed

  fun ascend(): Act3State = if (ascended) this else copy(ascended = true)
  fun climb(): Act3State = if (climbed) this else copy(ascended = true, climbed = true)
  fun acceptAscent(): Act3State = if (ascended && ascent == QuestStage.NOT_STARTED) copy(ascent = QuestStage.ACTIVE).settle() else this
  /** Beacon [i] lit, and the Captain's fall: both kept even before the quest is taken. */
  fun lightBeacon(i: Int): Act3State = if (i !in 0 until BEACONS) this else copy(beaconMask = beaconMask or (1 shl i)).settle()
  fun captainFell(): Act3State = copy(captainSlain = true).settle()
  fun turnInAscent(): Act3State = if (ascent == QuestStage.READY_TO_TURN_IN) copy(ascent = QuestStage.COMPLETE) else this
  /** Quest XI follows Quest X; what is done in the Belfry before it is taken counts too. */
  fun acceptChime(): Act3State = if (ascent == QuestStage.COMPLETE && chime == QuestStage.NOT_STARTED) copy(chime = QuestStage.ACTIVE).settle() else this
  fun stillBell(i: Int): Act3State = if (i !in 0 until BELLS) this else copy(bellMask = bellMask or (1 shl i)).settle()
  fun corvusFell(): Act3State = copy(corvusSlain = true).settle()
  fun turnInChime(): Act3State = if (chime == QuestStage.READY_TO_TURN_IN) copy(chime = QuestStage.COMPLETE) else this
  private fun settle(): Act3State {
    val a = if (ascent == QuestStage.ACTIVE && beacons >= BEACONS && captainSlain) copy(ascent = QuestStage.READY_TO_TURN_IN) else this
    return if (a.chime == QuestStage.ACTIVE && a.greatBellSilent && a.corvusSlain) a.copy(chime = QuestStage.READY_TO_TURN_IN) else a
  }

  fun encode(): String = "$ascended,${ascent.name},$beaconMask,$captainSlain,$climbed,${chime.name},$bellMask,$corvusSlain"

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
    QuestStage.COMPLETE -> chimeDialogue(name)
  }

  private fun chimeDialogue(name: String): String = when (chime) {
    QuestStage.NOT_STARTED ->
      "Do you hear it, $name? The Great Bell of the Clockwork Belfry. It used to ring the hours. Now something has got into the works, and every garrison on the Spire " +
        "marches to it. Aurek's gate stands open behind the Watchtower: climb the tower, still the three Chime-Bells that drive it, and stop Belfry Master Corvus, " +
        "who winds it. He strikes on the beat, so learn the beat. (Lv ${ActPacing.ACT_VI_BELFRY.first}–${ActPacing.ACT_VI_BELFRY.last})"
    QuestStage.ACTIVE ->
      "$bells of $BELLS Chime-Bells stilled. " +
        (if (!greatBellSilent) "One hangs in each chime-house off the lower terrace, and one on the upper. While any still rings, the Great Bell answers every stroke Corvus makes." else "Listen! Not a sound. He has only his own bell now.") +
        (if (corvusSlain) " And Corvus has fallen!" else " Corvus holds the crown of the tower.")
    QuestStage.READY_TO_TURN_IN -> "It's quiet. $name, it's quiet! I'd forgotten you could hear the wind up here. The bell-founders left this in my keeping for whoever stopped it."
    QuestStage.COMPLETE -> "The hours are our own again, $name. The road is lit and the belfry is still. The fire here is always warm, and the lift goes both ways."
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
    const val BELLS = 3
    const val CHIME_TITLE = "The Resonant Chime"
    const val CHIME_NUMERAL = "Quest XI"
    const val CHIME_GOLD = 8000
    const val CHIME_SHARDS = 220
    const val CHIME_XP = 64000
    const val CHIME_ITEM_LEVEL = 36
    val LIFT_PROMPT = "Ascend to The Sunstone Approach? ($ACT_NUMERAL · Recommended Lv ${ActPacing.ACT_VI_APPROACH.first}+)"
    const val LIFT_SEALED = "The Sunstone Lift is sealed, its amber dark. Something in the deep holds it shut: Matriarch Vespera."
    const val BELFRY_SEALED = "The belfry gate is barred from within. Aurek, the Gate Captain, holds this yard: bring him down first."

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
        climbed = p.getOrNull(4) == "true",
        chime = QuestStage.entries.firstOrNull { it.name == p.getOrNull(5) } ?: QuestStage.NOT_STARTED,
        bellMask = (p.getOrNull(6)?.toIntOrNull() ?: 0) and ((1 shl BELLS) - 1),
        corvusSlain = p.getOrNull(7) == "true",
      )
    }
  }
}
