package com.example.froddom.domain

enum class QuestStage { NOT_STARTED, ACTIVE, READY_TO_TURN_IN, COMPLETE }

/**
 * "Clear the Briar Hollow" from Elder Badger Aldous: defeat [REQUIRED_KILLS] Briar creatures and
 * slay Grimfang the Blighted Stoat, then return to the Elder. Kills only count while ACTIVE.
 */
data class QuestState(
  val stage: QuestStage = QuestStage.NOT_STARTED,
  val briarKills: Int = 0,
  val grimfangSlain: Boolean = false,
) {
  val objectivesMet: Boolean get() = briarKills >= REQUIRED_KILLS && grimfangSlain

  fun accept(): QuestState = if (stage == QuestStage.NOT_STARTED) copy(stage = QuestStage.ACTIVE).settle() else this

  fun onBriarKill(): QuestState =
    if (stage == QuestStage.ACTIVE) copy(briarKills = (briarKills + 1).coerceAtMost(REQUIRED_KILLS)).settle() else this

  fun onGrimfangSlain(): QuestState = if (stage == QuestStage.ACTIVE) copy(grimfangSlain = true).settle() else this

  fun turnIn(): QuestState = if (stage == QuestStage.READY_TO_TURN_IN) copy(stage = QuestStage.COMPLETE) else this

  private fun settle(): QuestState = if (stage == QuestStage.ACTIVE && objectivesMet) copy(stage = QuestStage.READY_TO_TURN_IN) else this

  /** Elder Aldous's lines for this stage, addressing the hero by name. */
  fun elderDialogue(heroName: String): String = when (stage) {
    QuestStage.NOT_STARTED ->
      "Ah, $heroName! Thank the old oaks you've come. The Briar Hollow beyond our gate has turned " +
        "rotten: thorn-rats, spitting toads and bristle boars, all stirred up by Grimfang the Blighted " +
        "Stoat. Clear out $REQUIRED_KILLS of the Briar creatures and slay Grimfang, and Oakhaven will be in your debt."
    QuestStage.ACTIVE ->
      "Keep at it, $heroName. $briarKills of $REQUIRED_KILLS Briar creatures down" +
        (if (grimfangSlain) ", and Grimfang is no more!" else ". Grimfang lurks in the thorn ring at the far east of the Hollow.")
    QuestStage.READY_TO_TURN_IN ->
      "You've done it, $heroName! The Hollow breathes easier already. Take this, with my thanks."
    QuestStage.COMPLETE ->
      "Oakhaven sings of $heroName now. Rest by the fire whenever the woods grow dark again."
  }

  companion object {
    const val REQUIRED_KILLS = 10
    const val TITLE = "Clear the Briar Hollow"
    const val REWARD_GOLD = 150
    const val REWARD_XP = 400
  }
}

/** The 3-charge Healing Flask; kills refill it ([KILLS_PER_CHARGE] kills per charge). */
data class Flask(val charges: Int = MAX_CHARGES, val killProgress: Int = 0) {
  val isFull: Boolean get() = charges >= MAX_CHARGES

  fun drink(): Flask? = if (charges > 0) copy(charges = charges - 1) else null

  fun onKill(boss: Boolean = false): Flask {
    if (isFull) return copy(killProgress = 0)
    if (boss) return Flask(MAX_CHARGES, 0)
    val progress = killProgress + 1
    return if (progress >= KILLS_PER_CHARGE) Flask(charges + 1, 0) else copy(killProgress = progress)
  }

  fun refill(): Flask = Flask(MAX_CHARGES, 0)

  companion object {
    const val MAX_CHARGES = 3
    const val KILLS_PER_CHARGE = 3
    /** Fraction of max HP restored per sip. */
    const val HEAL_FRACTION = 0.45f
  }
}
