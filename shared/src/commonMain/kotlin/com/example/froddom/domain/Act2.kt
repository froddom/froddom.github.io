package com.example.froddom.domain

/**
 * Session 45: **Act II: The Glow-Root Depths** (Part 1). Below Vane's Court a forgotten mole-stair, the **Deepdelve Descent Stair**,
 * leads down to **Deepdelve Lantern-Hold**, the cavern folk's lantern-lit sanctuary. Two quests from Pip the Mole Lamplighter:
 *
 * - **Quest V, The Lost Lamplighter** (an escort, Lv 21–23): walk Pip through **The Fungal Wilds** to the Lamplighter Watchpost. Pip's
 *   amber lantern keeps the suffocating gloom off the hero; three scripted ambushes of Cave-Newts and Spore-Bats spring along the road.
 * - **Quest VI, The Crystal Galleries** (sabotage and a mini-boss, Lv 23–25): shatter the three Corrupted Blight-Geodes that ward
 *   **Krag, the Geode Colossus**, then slay him to open the deeper cavern gate.
 *
 * Saved as `act2=<descentOpen>,<introSeen>,<lantern stage>,<ambushes>,<galleries stage>,<geodes>,<kragSlain>` (additive: an older save
 * reads the defaults, and so does a corrupt line).
 */
data class Act2State(
  /** The Deepdelve Descent Stair in Vane's Court is open (Vane slain, or the Court entered at Lv 21+ or as TESTING43). */
  val descentOpen: Boolean = false,
  /** The "Act II" banner has been shown (on the first visit to the Hold). */
  val introSeen: Boolean = false,
  val lantern: QuestStage = QuestStage.NOT_STARTED,
  /** Quest V: how many of the three ambushes on the Fungal Wilds road have been beaten off. */
  val ambushes: Int = 0,
  val galleries: QuestStage = QuestStage.NOT_STARTED,
  /** Quest VI: Blight-Geodes shattered (0..3) and Krag slain. */
  val geodes: Int = 0,
  val kragSlain: Boolean = false,
) {
  /** The deeper cavern gate in the Crystal Galleries stands open once Krag has fallen. */
  val deepGateOpen: Boolean get() = kragSlain
  /** The Crystal Galleries' tunnel opens once Pip is home safe (Quest V turned in, or ready to be). */
  val galleriesOpen: Boolean get() = lantern == QuestStage.READY_TO_TURN_IN || lantern == QuestStage.COMPLETE

  fun openDescent(): Act2State = if (descentOpen) this else copy(descentOpen = true)

  // ---- Quest V ----
  fun acceptLantern(): Act2State = if (descentOpen && lantern == QuestStage.NOT_STARTED) copy(lantern = QuestStage.ACTIVE, ambushes = 0) else this
  fun ambushCleared(n: Int): Act2State = if (lantern == QuestStage.ACTIVE) copy(ambushes = maxOf(ambushes, n.coerceIn(0, AMBUSHES))) else this
  /** Pip reached the Watchpost with every ambush beaten off. */
  fun escortArrived(): Act2State = if (lantern == QuestStage.ACTIVE && ambushes >= AMBUSHES) copy(lantern = QuestStage.READY_TO_TURN_IN) else this
  fun turnInLantern(): Act2State = if (lantern == QuestStage.READY_TO_TURN_IN) copy(lantern = QuestStage.COMPLETE) else this

  // ---- Quest VI ----
  fun acceptGalleries(): Act2State =
    if (lantern == QuestStage.COMPLETE && galleries == QuestStage.NOT_STARTED) copy(galleries = QuestStage.ACTIVE).settle() else this
  fun geodeShattered(): Act2State = if (galleries == QuestStage.ACTIVE) copy(geodes = (geodes + 1).coerceAtMost(GEODES)).settle() else this
  /** Krag falls (always recorded, so the deeper gate opens even if he is slain before the quest is taken). */
  fun kragFell(): Act2State = copy(kragSlain = true).settle()
  fun turnInGalleries(): Act2State = if (galleries == QuestStage.READY_TO_TURN_IN) copy(galleries = QuestStage.COMPLETE) else this
  private fun settle(): Act2State =
    if (galleries == QuestStage.ACTIVE && kragSlain && geodes >= GEODES) copy(galleries = QuestStage.READY_TO_TURN_IN) else this

  fun encode(): String = "$descentOpen,$introSeen,${lantern.name},$ambushes,${galleries.name},$geodes,$kragSlain"

  /** What Pip says, by where the two quests stand. */
  fun pipDialogue(heroName: String): String = when {
    !descentOpen -> "Who's there? No one comes down the old stair..."
    lantern == QuestStage.NOT_STARTED ->
      "A surface-walker, here in the Lantern-Hold! I'm Pip, $heroName, the Hold's last Lamplighter. Vane's blight crept down the roots and " +
        "snuffed every lamp on the Fungal Wilds road. Walk me out to the Lamplighter Watchpost so I can relight the beacon? Stay inside my " +
        "lantern's light, mind: the gloom out there smothers. And the newts and spore-bats will come for us. (Lv ${ActPacing.ACT_V_LANTERN.first}–${ActPacing.ACT_V_LANTERN.last})"
    lantern == QuestStage.ACTIVE ->
      "I'll wait for you at the mouth of the Fungal Wilds. Keep close: my lantern is all that holds the gloom back. ($ambushes of $AMBUSHES ambushes beaten off)"
    lantern == QuestStage.READY_TO_TURN_IN -> "The Watchpost beacon burns again! I scurried home through the mole-runs. Here, $heroName, you've earned this."
    galleries == QuestStage.NOT_STARTED ->
      "Now the worse news. Past the Watchpost the Crystal Galleries have gone violet. Three Blight-Geodes pour their corruption into " +
        "Krag, the old Geode Colossus, and while they stand nothing can scratch his shell. Shatter all three, then put Krag down: the " +
        "deeper cavern gate behind him is the way to the Glow-Root's heart. (Lv ${ActPacing.ACT_V_GALLERIES.first}–${ActPacing.ACT_V_GALLERIES.last})"
    galleries == QuestStage.ACTIVE ->
      "$geodes of $GEODES Blight-Geodes shattered" + (if (geodes >= GEODES) ". Krag's ward is down: finish him!" else ". Krag's crystal ward holds while any of them stands.") +
        (if (kragSlain) " (Krag has fallen.)" else "")
    galleries == QuestStage.READY_TO_TURN_IN -> "Krag is rubble and the deep gate stands open! The Glow-Root's heart lies below, $heroName. Take this, with the Hold's thanks."
    else -> "The deep gate is open. What waits below the Glow-Root... we'll face it together, when you're ready."
  }

  companion object {
    const val AMBUSHES = 3
    const val GEODES = 3
    const val LANTERN_TITLE = "The Lost Lamplighter"
    const val GALLERIES_TITLE = "The Crystal Galleries"
    const val LANTERN_NUMERAL = "Quest V"
    const val GALLERIES_NUMERAL = "Quest VI"
    /** Session 45: the second campaign really is an Act (the four regions before it are Quests of Act I, "The Oakhaven March"). */
    const val ACT_NUMERAL = "Act II"
    const val ACT_TITLE = "$ACT_NUMERAL: The Glow-Root Depths"
    /** Rewards: gold, Forge Shards, XP and an item of this level. */
    const val LANTERN_GOLD = 1400
    const val LANTERN_SHARDS = 40
    const val LANTERN_XP = 14000
    const val LANTERN_ITEM_LEVEL = 23
    const val GALLERIES_GOLD = 2200
    const val GALLERIES_SHARDS = 70
    const val GALLERIES_XP = 22000
    const val GALLERIES_ITEM_LEVEL = 25
    /** The level that opens the Descent Stair on entering Vane's Court (with Vane still standing). */
    const val DESCENT_LEVEL = 21

    fun decode(s: String?): Act2State {
      val p = s?.split(",") ?: return Act2State()
      if (p.size < 7) return Act2State()
      fun stage(v: String) = QuestStage.entries.firstOrNull { it.name == v }
      return Act2State(
        descentOpen = p[0] == "true",
        introSeen = p[1] == "true",
        lantern = stage(p[2]) ?: return Act2State(),
        ambushes = p[3].toIntOrNull()?.coerceIn(0, AMBUSHES) ?: return Act2State(),
        galleries = stage(p[4]) ?: return Act2State(),
        geodes = p[5].toIntOrNull()?.coerceIn(0, GEODES) ?: return Act2State(),
        kragSlain = p[6] == "true",
      )
    }
  }
}
