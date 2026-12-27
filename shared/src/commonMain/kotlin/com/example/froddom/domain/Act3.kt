package com.example.froddom.domain

/**
 * Session 60: **Act III: The Sunstone Spire**. Matriarch Vespera's fall unseals the **Sunstone Lift** on the Lantern-Hold's upper shelf;
 * riding it is always the hero's own choice (a prompt, [LIFT_PROMPT]), and a second lift leads back down. Both quests are Juniper the Beacon-Keeper's, at
 * the Hearth Outpost.
 *
 * - Chapter 1, **Quest XI, The Ascent to Highreach** (Lv 31–34): light the three Sunstone Beacons along **The Sunstone Approach**, each once its garrison is
 *   down, and defeat the Watchtower's Gate Captain, whose fall opens the belfry gate behind him.
 * - Chapter 2 (Session 61), **Quest XII, The Resonant Chime** (Lv 34–37): still the three Chime-Bells that drive the corrupted Great Bell of **The Clockwork
 *   Belfry**, and defeat Belfry Master Corvus at its crown.
 * - Between them (Session 79), **Quest XIII, Strike the Colours** (Lv 36–38): (Session 89) haul down the Great Sun-Standard of **The Gilded Mews**, holding its winch while the falconers come for it, and defeat Ysolde, the Falcon-Marshal.
 * - Chapter 3 (Session 65), the finale, **Quest XIV, Crown of the Sunstone Spire** (Lv 37–40): The last stair leads to **The Sunstone Spire
 *   Summit**, where Archon Solarius, Warden of the Highreach, holds the Sunstone Throne.
 *
 * Saved as `act3=<ascended>,<ascent stage>,<beacon mask>,<captainSlain>[,<climbed>,<chime stage>,<bell mask>,<corvusSlain>[,<summited>,<crown stage>,<solariusSlain>[,<mews stage>,<standard mask>,<ysoldeSlain>]]]` (additive: missing or corrupt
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
  /** Session 65: the hero has stood on the Spire's Summit: items reach iLvl [LootGenerator.SUMMIT_ITEM_LEVEL]. */
  val summited: Boolean = false,
  val crown: QuestStage = QuestStage.NOT_STARTED,
  val solariusSlain: Boolean = false,
  /** Session 79, Quest XIII: [standardMask] held a bit for each of three Sun-Standards; since Session 89 it is [STRUCK] (all three: the Great Sun-Standard is down) or not. And Ysolde beaten. */
  val mews: QuestStage = QuestStage.NOT_STARTED,
  val standardMask: Int = 0,
  val ysoldeSlain: Boolean = false,
) {
  /** Session 89: the Great Sun-Standard is down. A hero who had struck all three of the old ones has done it; one or two count for nothing now. */
  val coloursStruck: Boolean get() = standardMask == STRUCK
  val beacons: Int get() = (0 until BEACONS).count { beaconLit(it) }
  fun beaconLit(i: Int): Boolean = beaconMask and (1 shl i) != 0
  val bells: Int get() = (0 until BELLS).count { bellStilled(it) }
  fun bellStilled(i: Int): Boolean = bellMask and (1 shl i) != 0
  /** The Great Bell has nothing left to drive it. */
  val greatBellSilent: Boolean get() = bells >= BELLS
  /** The gate at the back of the Watchtower yard: its keeper is down. */
  val belfryOpen: Boolean get() = captainSlain || climbed
  /** Session 79: the stair behind the Belfry's crown, up to the Gilded Mews: Corvus kept its key. */
  val mewsOpen: Boolean get() = corvusSlain || summited
  /** The last stair, at the Mews' far end: open once her colours are struck and Ysolde is beaten (or for a hero who had climbed it before the Mews were built). */
  val summitOpen: Boolean get() = coloursStruck && ysoldeSlain || summited || crown != QuestStage.NOT_STARTED
  /** Session 65: the whole Act is told. */
  val complete: Boolean get() = crown == QuestStage.COMPLETE

  fun ascend(): Act3State = if (ascended) this else copy(ascended = true)
  fun climb(): Act3State = if (climbed) this else copy(ascended = true, climbed = true)
  fun summit(): Act3State = if (summited) this else copy(ascended = true, climbed = true, summited = true)
  fun acceptAscent(): Act3State = if (ascended && ascent == QuestStage.NOT_STARTED) copy(ascent = QuestStage.ACTIVE).settle() else this
  /** Beacon [i] lit, and the Captain's fall: both kept even before the quest is taken. */
  fun lightBeacon(i: Int): Act3State = if (i !in 0 until BEACONS) this else copy(beaconMask = beaconMask or (1 shl i)).settle()
  fun captainFell(): Act3State = copy(captainSlain = true).settle()
  fun turnInAscent(): Act3State = if (ascent == QuestStage.READY_TO_TURN_IN) copy(ascent = QuestStage.COMPLETE) else this
  /** Quest XII follows Quest XI; what is done in the Belfry before it is taken counts too. */
  fun acceptChime(): Act3State = if (ascent == QuestStage.COMPLETE && chime == QuestStage.NOT_STARTED) copy(chime = QuestStage.ACTIVE).settle() else this
  fun stillBell(i: Int): Act3State = if (i !in 0 until BELLS) this else copy(bellMask = bellMask or (1 shl i)).settle()
  fun corvusFell(): Act3State = copy(corvusSlain = true).settle()
  fun turnInChime(): Act3State = if (chime == QuestStage.READY_TO_TURN_IN) copy(chime = QuestStage.COMPLETE) else this
  /** Session 79: Quest XIII follows Quest XII; what is struck in the Mews before it is taken counts too. */
  fun acceptMews(): Act3State = if (chime == QuestStage.COMPLETE && mews == QuestStage.NOT_STARTED) copy(mews = QuestStage.ACTIVE).settle() else this
  fun strikeColours(): Act3State = copy(standardMask = STRUCK).settle()
  fun ysoldeFell(): Act3State = copy(ysoldeSlain = true).settle()
  fun turnInMews(): Act3State = if (mews == QuestStage.READY_TO_TURN_IN) copy(mews = QuestStage.COMPLETE) else this
  /** Quest XIV follows Quest XIII; an Archon who fell before it was taken stays fallen. */
  fun acceptCrown(): Act3State = if (mews == QuestStage.COMPLETE && crown == QuestStage.NOT_STARTED) copy(crown = QuestStage.ACTIVE).settle() else this
  fun solariusFell(): Act3State = copy(solariusSlain = true).settle()
  fun turnInCrown(): Act3State = if (crown == QuestStage.READY_TO_TURN_IN) copy(crown = QuestStage.COMPLETE) else this
  private fun settle(): Act3State {
    val a = if (ascent == QuestStage.ACTIVE && beacons >= BEACONS && captainSlain) copy(ascent = QuestStage.READY_TO_TURN_IN) else this
    val b = if (a.chime == QuestStage.ACTIVE && a.greatBellSilent && a.corvusSlain) a.copy(chime = QuestStage.READY_TO_TURN_IN) else a
    val c = if (b.mews == QuestStage.ACTIVE && b.coloursStruck && b.ysoldeSlain) b.copy(mews = QuestStage.READY_TO_TURN_IN) else b
    return if (c.crown == QuestStage.ACTIVE && c.solariusSlain) c.copy(crown = QuestStage.READY_TO_TURN_IN) else c
  }

  fun encode(): String = "$ascended,${ascent.name},$beaconMask,$captainSlain,$climbed,${chime.name},$bellMask,$corvusSlain,$summited,${crown.name},$solariusSlain,${mews.name},$standardMask,$ysoldeSlain"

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
    // A hero who took the Crown's quest before the Mews were built hears of them once that is told.
    QuestStage.COMPLETE -> if (crown == QuestStage.ACTIVE || crown == QuestStage.READY_TO_TURN_IN) crownDialogue(name) else mewsDialogue(name)
  }

  private fun mewsDialogue(name: String): String = when (mews) {
    QuestStage.NOT_STARTED ->
      "Corvus had the key to one more stair, $name, and it doesn't go where I thought. It goes to the Gilded Mews. Every falcon over Highreach flies from there, and every garrison marches under its " +
        "colours. They all fly from one mast, the Great Sun-Standard in the jess yard. Put its guard down, loose the winch and stay by it till the cloth is on the ground: they'll come at you from the mews-house and the lawn. And beat Ysolde, the Falcon-Marshal. She'll be on you before the bird is. " +
        "(Lv ${ActPacing.ACT_VI_MEWS.first}–${ActPacing.ACT_VI_MEWS.last})"
    QuestStage.ACTIVE ->
      (if (!coloursStruck) "The Great Sun-Standard still flies over the jess yard. The winch only runs while you stand by it, so hold your ground: it runs faster once there's nobody left to stop you." else "Not a scrap of gold left flying!") +
        (if (ysoldeSlain) " And the Marshal has yielded!" else " Ysolde drills in the flying court, at the east end.")
    QuestStage.READY_TO_TURN_IN -> "It's come down, the whole great cloth of it, and the birds are just birds again. One landed here! This was the Marshal's own, $name. She'd want it carried by whoever beat her."
    QuestStage.COMPLETE -> crownDialogue(name)
  }

  private fun crownDialogue(name: String): String = when (crown) {
    QuestStage.NOT_STARTED ->
      "The hours are our own again, $name, and now I can see who was stealing them. Look up! Archon Solarius, Warden of the Highreach. He swore to keep the sun over " +
        "all of Froddom, and then he decided it was his. The last stair stands open at the far end of the Mews. Climb to the Summit, and take the Sunstone Throne from him. " +
        "When he burns a ring round himself, stand close or stand far, and then run: it falls in on him. (Lv ${ActPacing.ACT_VI_SUMMIT.first}–${ActPacing.ACT_VI_SUMMIT.last})"
    QuestStage.ACTIVE ->
      "The stair is at the far end of the Gilded Mews. " + (if (summited) "You've stood up there already! " else "") +
        "Solarius waits in the Throne Sanctuary, past the last bridge. There's a hearth just before it: use it."
    QuestStage.READY_TO_TURN_IN -> "The light changed. Did you see it? It's just morning now, $name, anybody's morning! This is the Crown of the Sunstone Spire's own hoard, and nobody has earned it more."
    QuestStage.COMPLETE ->
      "Three beacons, one quiet bell, one great flag and an empty throne. They'll tell it for a hundred years, and I'll say I knew you, $name. The Rift Stone at Oakhaven woke the moment he " +
        "fell: Rift Tiers 1 to ${Rifts.GATE_TIER} stand open, if you still want a climb. And that lift by the throne, the silver one? It lights up at night now. I don't think it goes down."
  }

  companion object {
    const val ACT_NUMERAL = "Act III"
    const val ACT_TITLE = "$ACT_NUMERAL: The Sunstone Spire"
    const val BEACONS = 3
    const val ASCENT_TITLE = "The Ascent to Highreach"
    const val ASCENT_NUMERAL = "Quest XI"
    const val ASCENT_GOLD = 6500
    const val ASCENT_SHARDS = 180
    val ASCENT_XP = Progression.turnInXp(35)
    const val ASCENT_ITEM_LEVEL = 33
    const val BELLS = 3
    const val CHIME_TITLE = "The Resonant Chime"
    const val CHIME_NUMERAL = "Quest XII"
    const val CHIME_GOLD = 8000
    const val CHIME_SHARDS = 220
    val CHIME_XP = Progression.turnInXp(37)
    const val CHIME_ITEM_LEVEL = 36
    const val CROWN_TITLE = "Crown of the Sunstone Spire"
    const val CROWN_NUMERAL = "Quest XIV"
    /** Every bit of [standardMask]: the colours are struck. */
    const val STRUCK = 7
    const val MEWS_TITLE = "Strike the Colours"
    const val MEWS_NUMERAL = "Quest XIII"
    const val MEWS_GOLD = 9500
    const val MEWS_SHARDS = 260
    val MEWS_XP = Progression.turnInXp(39)
    const val MEWS_ITEM_LEVEL = 37
    const val CROWN_GOLD = 12000
    const val CROWN_SHARDS = 320
    val CROWN_XP = Progression.turnInXp(41)
    const val CROWN_ITEM_LEVEL = 40
    val LIFT_PROMPT = "Ascend to The Sunstone Approach? ($ACT_NUMERAL · Recommended Lv ${ActPacing.ACT_VI_APPROACH.first}+)"
    const val LIFT_SEALED = "The Sunstone Lift is sealed, its amber dark. Something in the deep holds it shut: Matriarch Vespera."
    const val BELFRY_SEALED = "The belfry gate is barred from within. Aurek, the Gate Captain, holds this yard: bring him down first."
    const val MEWS_SEALED = "The stair is locked, and Belfry Master Corvus wears the key. Bring him down first."
    const val SUMMIT_SEALED = "The Summit stair is barred under the Marshal's colours. Haul down the Great Sun-Standard, and defeat Ysolde."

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
        summited = p.getOrNull(8) == "true",
        crown = QuestStage.entries.firstOrNull { it.name == p.getOrNull(9) } ?: QuestStage.NOT_STARTED,
        solariusSlain = p.getOrNull(10) == "true",
        mews = QuestStage.entries.firstOrNull { it.name == p.getOrNull(11) } ?: QuestStage.NOT_STARTED,
        standardMask = (p.getOrNull(12)?.toIntOrNull() ?: 0) and STRUCK,
        ysoldeSlain = p.getOrNull(13) == "true",
      )
    }
  }
}
