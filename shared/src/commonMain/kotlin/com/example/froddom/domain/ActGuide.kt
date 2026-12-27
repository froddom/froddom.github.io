package com.example.froddom.domain

/**
 * Session 49: the tabs of the Quests view and the Ancient Waystone menu. Each opens on the Act the hero is standing in
 * (`Zone.actTab`). [DEV] is the hidden tester's own tab ([DevPreset]) and shows in the Waystone menu only.
 */
enum class ActTab(val label: String) {
  ACT_I("Act I"), ACT_II(Act2State.ACT_NUMERAL), ACT_III(Act3State.ACT_NUMERAL), ACT_IV(Act4State.ACT_NUMERAL), DEV("Dev");

  companion object {
    /** The Quests view's tabs. */
    val QUESTS: List<ActTab> = listOf(ACT_I, ACT_II, ACT_III, ACT_IV)
    /** The Waystone menu's tabs for [hero]. */
    fun waystones(hero: HeroState): List<ActTab> = if (hero.provingGround) entries else QUESTS
  }
}

/**
 * Session 49: the Elder's two-step talk once Garrick has reforged the Sun-Seed Crown. First he explains the Shattered Crown Rifts, then at
 * once (a second "!") offers the way down to Act II: "Go to Act II" or "Stay in Act I". Both leave Deepdelve's waystone attuned. Vane's
 * Descent Stair stays the other way down.
 */
enum class ElderStep {
  RIFTS, ACT_II;

  companion object {
    /** What the Elder has to say to [h] next, or null when neither step is waiting. */
    fun next(h: HeroState): ElderStep? = when {
      !h.story.crownReforged -> null
      !h.act2.riftTalkHeard -> RIFTS
      !h.act2.actChoiceMade -> ACT_II
      else -> null
    }

    /** The Rift talk heard: he has woken the waystone below the Abbey, and flags his follow-up. */
    fun hearRifts(h: HeroState): HeroState? =
      if (next(h) != RIFTS) null else h.copy(act2 = h.act2.openDescent().copy(riftTalkHeard = true)).attune(Waystone.DEEPDELVE)

    /** Either button pressed. The waystone is attuned whichever it was. */
    fun choose(h: HeroState): HeroState? =
      if (next(h) != ACT_II) null else h.copy(act2 = h.act2.openDescent().copy(actChoiceMade = true)).attune(Waystone.DEEPDELVE)

    const val GO = "Go to Act II"
    const val STAY = "Stay in Act I"

    fun dialogue(step: ElderStep, name: String): String = when (step) {
      RIFTS ->
        "The Sun-Seed Crown, whole again! You've done what no one alive thought possible, $name. But where Vane broke it the world cracked " +
          "too. The Rift Stone by the waystone stirs, but Archon Solarius holds it shut from his Spire. When he falls, at the end of ${Act3State.ACT_NUMERAL}, it will open on the Shattered Crown Rifts: " +
          "each one a new maze, with a Guardian at its heart and the best gear in Froddom. You'll need more seasons in your paws first. And there is one thing more..."
      ACT_II ->
        "Vane's blight did not end with him. It drains down through the roots into the caverns beneath the Abbey. I have woken a new Waystone " +
          "there, in Deepdelve Lantern-Hold, the cavern folk's last lit hall. I can send you now, $name, or you can bide here a while: the " +
          "Waystone will answer you whenever you are ready."
    }
  }
}
