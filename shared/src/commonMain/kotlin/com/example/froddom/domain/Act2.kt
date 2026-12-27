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
 * Session 49 finishes the Act, with Pip still the quest giver:
 *
 * - **Quest VII, The Sunken Mycelium** (Lv 26–28), past the deep gate: turn three Sluice-Valves to drain the black-water canal, which
 *   raises the sunken bridge to the Petrified Root-Vaults.
 * - **Quest VIII, The Root-Vault Wardens** (Session 52, Lv 27–29): Session 89: hunt down Gorrath, who walks the Vaults with the one
 *   Amber Relic Key on him, and open the archway to the Hollow Throne (until then: shatter three Chrysalis Seals).
 * - **Quest IX, The Hollow Throne** (Lv 28–30): sever three Void-Root Tendril Totems to break Matriarch Vespera's ward, then slay her.
 *   Her fall raises the item-level ceiling to 30.
 *
 * Quest V is one unbroken run since Session 49: [ambushes] counts this run's and falls back to 0 when it fails.
 *
 * Saved as `act2=<descentOpen>,<introSeen>,<lantern stage>,<ambushes>,<galleries stage>,<geodes>,<kragSlain>,<mycelium stage>,<valve
 * mask>,<throne stage>,<tendrils>,<vesperaSlain>,<riftTalkHeard>,<actChoiceMade>,<vaults stage>,<seal mask>` (additive: an older, shorter line reads the defaults for
 * what it lacks, and a corrupt one for everything).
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
  /** Session 49, Quest VII: which Sluice-Valves have been turned (a bit each). */
  val mycelium: QuestStage = QuestStage.NOT_STARTED,
  val valveMask: Int = 0,
  /** Session 49, Quest IX (VIII until Session 52): Tendril Totems severed (0..3) and Matriarch Vespera slain. */
  val throne: QuestStage = QuestStage.NOT_STARTED,
  val tendrils: Int = 0,
  val vesperaSlain: Boolean = false,
  /** Session 49: the Elder's two steps after the Crown is reforged ([ElderStep]). */
  val riftTalkHeard: Boolean = false,
  val actChoiceMade: Boolean = false,
  /** Session 52, Quest IX. [sealMask] used to hold a bit for each of three Chrysalis Seals; since Session 89 it is [KEY_TAKEN] (all three) or not. */
  val vaults: QuestStage = QuestStage.NOT_STARTED,
  val sealMask: Int = 0,
  /** Session 79, Quest VII: which Rune-Brakes of the Runesaw Halls are set (a bit each), and Hrungar slain. */
  val halls: QuestStage = QuestStage.NOT_STARTED,
  val brakeMask: Int = 0,
  val hrungarSlain: Boolean = false,
) {
  val brakes: Int get() = (0 until BRAKES).count { brakeSet(it) }
  fun brakeSet(i: Int): Boolean = brakeMask and (1 shl i) != 0
  /**
   * Session 79: the Runesaw Halls' lower gate, on to the Sunken Mycelium: open once the blades are still and Hrungar is down. A hero who was past the Mycelium's
   * threshold before the Halls were dug keeps their way in, and can do Pip's quest there whenever they like.
   */
  val lowerGateOpen: Boolean get() = brakes >= BRAKES && hrungarSlain || mycelium != QuestStage.NOT_STARTED || valveMask != 0 || throneOpen
  val valves: Int get() = (0 until VALVES).count { valveTurned(it) }
  fun valveTurned(i: Int): Boolean = valveMask and (1 shl i) != 0
  /** All three valves turned: the canal is drained and the sunken bridge to the Petrified Root-Vaults is up. */
  val canalDrained: Boolean get() = valves >= VALVES
  /** Session 89: Gorrath's Amber Relic Key is the hero's. A hero who had shattered all three seals has as good as taken it; one or two of them count for nothing now. */
  val relicKey: Boolean get() = sealMask == KEY_TAKEN
  /**
   * Session 52: the archway from the Root-Vaults to the Hollow Throne opens to the Relic Key (Session 89). A hero who had already begun (or won) the
   * Throne's quest before the Vaults were dug keeps their way in.
   */
  val throneOpen: Boolean get() = relicKey || throne != QuestStage.NOT_STARTED || vesperaSlain
  /** The deeper cavern gate in the Crystal Galleries stands open once Krag has fallen. */
  val deepGateOpen: Boolean get() = kragSlain
  /** The Crystal Galleries' tunnel opens once Pip is home safe (Quest V turned in, or ready to be). */
  val galleriesOpen: Boolean get() = lantern == QuestStage.READY_TO_TURN_IN || lantern == QuestStage.COMPLETE

  /**
   * Session 51: Quest VI's or IX's objective is met: the wards that led up to its boss are done with for good. From then on Krag and Vespera
   * come back (Reset Region, a rest, a death, a reload) ready to fight, with no Blight-Geode or Tendril to bring down again.
   */
  val geodesDone: Boolean get() = kragSlain && (galleries == QuestStage.READY_TO_TURN_IN || galleries == QuestStage.COMPLETE)
  val tendrilsDone: Boolean get() = vesperaSlain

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
  // ---- Quest VII (Session 79) ----
  fun acceptHalls(): Act2State = if (galleries == QuestStage.COMPLETE && halls == QuestStage.NOT_STARTED) copy(halls = QuestStage.ACTIVE).settle() else this
  /** Rune-Brake [i] set, and Hrungar's fall: both kept even before the quest is taken. */
  fun setBrake(i: Int): Act2State = if (i !in 0 until BRAKES) this else copy(brakeMask = brakeMask or (1 shl i)).settle()
  fun hrungarFell(): Act2State = copy(hrungarSlain = true).settle()
  fun turnInHalls(): Act2State = if (halls == QuestStage.READY_TO_TURN_IN) copy(halls = QuestStage.COMPLETE) else this
  fun turnInGalleries(): Act2State = if (galleries == QuestStage.READY_TO_TURN_IN) copy(galleries = QuestStage.COMPLETE) else this
  private fun settle(): Act2State = copy(
    galleries = if (galleries == QuestStage.ACTIVE && kragSlain && geodes >= GEODES) QuestStage.READY_TO_TURN_IN else galleries,
    halls = if (halls == QuestStage.ACTIVE && brakes >= BRAKES && hrungarSlain) QuestStage.READY_TO_TURN_IN else halls,
    mycelium = if (mycelium == QuestStage.ACTIVE && canalDrained) QuestStage.READY_TO_TURN_IN else mycelium,
    vaults = if (vaults == QuestStage.ACTIVE && relicKey) QuestStage.READY_TO_TURN_IN else vaults,
    throne = if (throne == QuestStage.ACTIVE && vesperaSlain) QuestStage.READY_TO_TURN_IN else throne,
  )
  /** Session 49: Quest V failed (Pip fell, or the hero left him): the next run starts over with every ambush ahead. */
  fun escortFailed(): Act2State = if (lantern == QuestStage.ACTIVE) copy(ambushes = 0) else this

  // ---- Quest VIII ----
  fun acceptMycelium(): Act2State =
    if (halls == QuestStage.COMPLETE && mycelium == QuestStage.NOT_STARTED) copy(mycelium = QuestStage.ACTIVE).settle() else this
  /** Valve [i] turned (kept even before the quest is taken, like Krag's fall). */
  fun turnValve(i: Int): Act2State = if (i !in 0 until VALVES) this else copy(valveMask = valveMask or (1 shl i)).settle()
  fun turnInMycelium(): Act2State = if (mycelium == QuestStage.READY_TO_TURN_IN) copy(mycelium = QuestStage.COMPLETE) else this

  // ---- Quest IX (Session 52) ----
  fun acceptVaults(): Act2State =
    if (mycelium == QuestStage.COMPLETE && vaults == QuestStage.NOT_STARTED) copy(vaults = QuestStage.ACTIVE).settle() else this
  /** Gorrath is down and his key taken (kept even before the quest is taken, like a turned valve). */
  fun takeRelicKey(): Act2State = copy(sealMask = KEY_TAKEN).settle()
  fun turnInVaults(): Act2State = if (vaults == QuestStage.READY_TO_TURN_IN) copy(vaults = QuestStage.COMPLETE) else this

  // ---- Quest X ----
  fun acceptThrone(): Act2State =
    if (vaults == QuestStage.COMPLETE && throne == QuestStage.NOT_STARTED) copy(throne = QuestStage.ACTIVE).settle() else this
  /** [n] totems are down in this visit. */
  fun tendrilsSevered(n: Int): Act2State = copy(tendrils = maxOf(tendrils, n.coerceIn(0, TENDRILS)))
  fun vesperaFell(): Act2State = copy(vesperaSlain = true, tendrils = TENDRILS).settle()
  fun turnInThrone(): Act2State = if (throne == QuestStage.READY_TO_TURN_IN) copy(throne = QuestStage.COMPLETE) else this

  fun encode(): String = "$descentOpen,$introSeen,${lantern.name},$ambushes,${galleries.name},$geodes,$kragSlain," +
    "${mycelium.name},$valveMask,${throne.name},$tendrils,$vesperaSlain,$riftTalkHeard,$actChoiceMade,${vaults.name},$sealMask,${halls.name},$brakeMask,$hrungarSlain"

  /** What Pip says, by where the two quests stand. */
  fun pipDialogue(heroName: String): String = when {
    !descentOpen -> "Who's there? No one comes down the old stair..."
    lantern == QuestStage.NOT_STARTED ->
      "A surface-walker, here in the Lantern-Hold! I'm Pip, $heroName, the Hold's last Lamplighter. Vane's blight crept down the roots and " +
        "snuffed every lamp on the Fungal Wilds road. Walk me out to the Lamplighter Watchpost so I can relight the beacon? Stay inside my " +
        "lantern's light, mind: the gloom out there smothers. And the newts and spore-bats will come for us, three times over, with no place to stop between. (Lv ${ActPacing.ACT_V_LANTERN.first}–${ActPacing.ACT_V_LANTERN.last})"
    lantern == QuestStage.ACTIVE ->
      "I'll wait for you at the mouth of the Fungal Wilds. Keep close: my lantern is all that holds the gloom back. ($ambushes of $AMBUSHES ambushes beaten off)"
    lantern == QuestStage.READY_TO_TURN_IN -> "The Watchpost beacon burns again! What a sight, and what a short walk home through that portal. Here, $heroName, you've earned this."
    galleries == QuestStage.NOT_STARTED ->
      "Now the worse news. Past the Watchpost the Crystal Galleries have gone violet. Three Blight-Geodes pour their corruption into " +
        "Krag, the old Geode Colossus, and while they stand nothing can scratch his shell. Shatter all three, then put Krag down: the " +
        "deeper cavern gate behind him is the way to the Glow-Root's heart. (Lv ${ActPacing.ACT_V_GALLERIES.first}–${ActPacing.ACT_V_GALLERIES.last})"
    galleries == QuestStage.ACTIVE ->
      "$geodes of $GEODES Blight-Geodes shattered" + (if (geodes >= GEODES) ". Krag's ward is down: finish him!" else ". Krag's crystal ward holds while any of them stands.") +
        (if (kragSlain) " (Krag has fallen.)" else "")
    galleries == QuestStage.READY_TO_TURN_IN -> "Krag is rubble and the deep gate stands open! The Glow-Root's heart lies below, $heroName. Take this, with the Hold's thanks."
    throne == QuestStage.READY_TO_TURN_IN -> "Vespera is fallen! Look up, $heroName: the Glow-Root is shining. The Hold will sing of you as long as there are lamps to light. And something else woke: the old Sunstone Lift, up on the north shelf, has come unsealed!"
    halls == QuestStage.READY_TO_TURN_IN -> "Listen to that! Nothing! Two hundred years those saws have been singing, $heroName. The Hold will sleep tonight. Hrungar's own strongbox: it's yours."
    halls == QuestStage.NOT_STARTED ->
      "Behind Krag's gate are the Runesaw Halls, the old dwarven mill. The dwarves went home. The saws didn't. Hrungar, the Last Smelter, still feeds the runes that drive them, " +
        "and the road down to the Mycelium runs right through. Set the three Rune-Brakes, north, south and up in the loft: each one stills a bank of blades. Then put Hrungar's fire out. " +
        "(Lv ${ActPacing.ACT_V_HALLS.first}–${ActPacing.ACT_V_HALLS.last})" +
        (if (vesperaSlain) " The Sunstone Lift on the north shelf will wait for you." else "")
    halls == QuestStage.ACTIVE && mycelium == QuestStage.NOT_STARTED ->
      "$brakes of $BRAKES Rune-Brakes set. The blades run in pairs and never in step: watch both, and step through behind them." + (if (hrungarSlain) " And Hrungar's fire is out!" else " Hrungar keeps the hall at the east end.")
    mycelium == QuestStage.NOT_STARTED ->
      "Past the Runesaw Halls lies the Sunken Mycelium, our old aqueduct, drowned in black water. Matriarch Vespera, the Glow-Queen, sits beyond " +
        "it on the Hollow Throne, behind the old Root-Vaults. Turn the three Sluice-Valves and the canal will drain and the sunken bridge come down. Crystal Salamanders " +
        "guard them behind their shields, and the catwalks roll with spikes. (Lv ${ActPacing.ACT_V_MYCELIUM.first}–${ActPacing.ACT_V_MYCELIUM.last})"
    mycelium == QuestStage.ACTIVE -> "$valves of $VALVES Sluice-Valves turned. Strike the Salamanders from the side: nothing gets through those shields head-on."
    mycelium == QuestStage.READY_TO_TURN_IN -> "I heard it from here: the whole canal gurgling away! The bridge to the Petrified Root-Vaults is up. Well done, $heroName."
    vaults == QuestStage.NOT_STARTED ->
      "Beyond the bridge are the Petrified Root-Vaults, where the Glow-Root's oldest limbs turned to stone. The archway to the Glow-Queen's " +
        "throne is locked, and there is one key: Gorrath, the Root-Vault Warden, wears it, and he never sits still. He walks the nave, the north vault and the south, round and round. " +
        "Hunt him down, and pick your ground: his Broodguards will throw you off your feet with those shields, and the Stalkers' darts turn your legs to lead. (Lv ${ActPacing.ACT_V_VAULTS.first}–${ActPacing.ACT_V_VAULTS.last})"
    vaults == QuestStage.ACTIVE -> "Gorrath still has the Amber Relic Key. Listen for his tread, and look for the key on your map. Catch him between vaults, away from his guards, and it's a fairer fight."
    vaults == QuestStage.READY_TO_TURN_IN -> "You've got the Relic Key! I never thought I'd see it off his belt. The archway will open to you, and there's nothing between you and the Glow-Queen now, $heroName. Take this first."
    throne == QuestStage.NOT_STARTED ->
      "Then it's time. Three Void-Root Tendrils feed Vespera a ward no blade can pierce. Sever all three about the crystal antechamber: hop the spikes " +
        "from island to island, and mind that every Tendril you cut drives the guards of the rest wilder. Then end her. The Glow-Root will light again. (Lv ${ActPacing.ACT_V_THRONE.first}–${ActPacing.ACT_V_THRONE.last})"
    throne == QuestStage.ACTIVE -> "Sever the three Void-Root Tendrils, then face Matriarch Vespera. The Hold keeps a lantern lit for you, $heroName."
    else -> "The lamps are lit from here to the Hollow Throne, and every one of them is your doing, $heroName. And do you see that gold light on the north shelf? The Sunstone Lift is unsealed! It climbs to the cliffs of Highreach, whenever you care to ride it."
  }

  companion object {
    const val AMBUSHES = 3
    const val GEODES = 3
    const val VALVES = 3
    const val TENDRILS = 3
    const val MYCELIUM_TITLE = "The Sunken Mycelium"
    const val THRONE_TITLE = "The Hollow Throne"
    const val MYCELIUM_NUMERAL = "Quest VIII"
    const val BRAKES = 3
    const val HALLS_TITLE = "The Runesaw Halls"
    const val HALLS_NUMERAL = "Quest VII"
    const val HALLS_GOLD = 2600
    const val HALLS_SHARDS = 80
    val HALLS_XP = Progression.turnInXp(26)
    const val HALLS_ITEM_LEVEL = 26
    const val LOWER_GATE_SEALED = "The lower gate is locked to the saws: it opens when all three Rune-Brakes are set and Hrungar's fire is out."
    /** Every bit of [sealMask]: the Relic Key is taken (and, before Session 89, all three seals shattered). */
    const val KEY_TAKEN = 7
    const val RELIC_KEY = "Amber Relic Key"
    const val THRONE_SEALED = "The archway is locked in amber. Gorrath, the Root-Vault Warden, walks these halls with the $RELIC_KEY on his belt."
    const val VAULTS_TITLE = "The Root-Vault Wardens"
    const val VAULTS_NUMERAL = "Quest IX"
    const val THRONE_NUMERAL = "Quest X"
    const val VAULTS_GOLD = 4000
    const val VAULTS_SHARDS = 120
    val VAULTS_XP = Progression.turnInXp(31)
    const val VAULTS_ITEM_LEVEL = 29
    const val MYCELIUM_GOLD = 3000
    const val MYCELIUM_SHARDS = 90
    val MYCELIUM_XP = Progression.turnInXp(28)
    const val MYCELIUM_ITEM_LEVEL = 27
    const val THRONE_GOLD = 5000
    const val THRONE_SHARDS = 150
    val THRONE_XP = Progression.turnInXp(34)
    const val THRONE_ITEM_LEVEL = 30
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
    val LANTERN_XP = Progression.turnInXp(21)
    const val LANTERN_ITEM_LEVEL = 23
    const val GALLERIES_GOLD = 2200
    const val GALLERIES_SHARDS = 70
    val GALLERIES_XP = Progression.turnInXp(24)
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
        mycelium = p.getOrNull(7)?.let(::stage) ?: QuestStage.NOT_STARTED,
        valveMask = (p.getOrNull(8)?.toIntOrNull() ?: 0) and ((1 shl VALVES) - 1),
        throne = p.getOrNull(9)?.let(::stage) ?: QuestStage.NOT_STARTED,
        tendrils = (p.getOrNull(10)?.toIntOrNull() ?: 0).coerceIn(0, TENDRILS),
        vesperaSlain = p.getOrNull(11) == "true",
        riftTalkHeard = p.getOrNull(12) == "true",
        actChoiceMade = p.getOrNull(13) == "true",
        vaults = p.getOrNull(14)?.let(::stage) ?: QuestStage.NOT_STARTED,
        sealMask = (p.getOrNull(15)?.toIntOrNull() ?: 0) and KEY_TAKEN,
        halls = p.getOrNull(16)?.let(::stage) ?: QuestStage.NOT_STARTED,
        brakeMask = (p.getOrNull(17)?.toIntOrNull() ?: 0) and ((1 shl BRAKES) - 1),
        hrungarSlain = p.getOrNull(18) == "true",
      )
    }
  }
}
