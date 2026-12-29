package com.example.froddom.domain

/**
 * Session 105: the guides this player has been shown, whichever hero was being played: once seen, neither opens by itself again for anyone. Stored under [KEY] beside the Shared Stash as
 * `campaign,endgame`; nothing there is a brand-new account.
 *
 * Until v1.04 each hero remembered it for themself, and heroes' saves still say it ([of]): that is how older saves, and a backup brought to another device, tell the account.
 */
data class SeenGuides(val campaign: Boolean = false, val endgame: Boolean = false) {
  operator fun plus(o: SeenGuides) = SeenGuides(campaign || o.campaign, endgame || o.endgame)

  fun encode(): String = listOfNotNull(CAMPAIGN.takeIf { campaign }, ENDGAME.takeIf { endgame }).joinToString(",")

  /** [h] with what the account knows written into their own save too, so that a backup carries it. */
  fun toldTo(h: HeroState): HeroState =
    if (of(h) + this == of(h)) h else h.copy(campaignGuideSeen = h.campaignGuideSeen || campaign, endgameGuideSeen = h.endgameGuideSeen || endgame)

  companion object {
    const val KEY = "guides_seen"
    private const val CAMPAIGN = "campaign"
    private const val ENDGAME = "endgame"

    fun decode(text: String?): SeenGuides = text.orEmpty().split(',').map { it.trim() }.let { SeenGuides(CAMPAIGN in it, ENDGAME in it) }

    fun of(h: HeroState) = SeenGuides(h.campaignGuideSeen, h.endgameGuideSeen)

    /** What a store knows: its own entry, and that of every hero in it. */
    fun of(store: Map<String, String>): SeenGuides = SaveSlots.slots(store).filterNotNull().fold(decode(store[KEY])) { seen, h -> seen + of(h) }

    /** The write that brings the entry up to what the store knows, or none. */
    fun edits(store: Map<String, String>): Map<String, String> = of(store).let { if (it == decode(store[KEY])) emptyMap() else mapOf(KEY to it.encode()) }
  }
}
