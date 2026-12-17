package com.example.froddom.domain

/** Session 16: the main-quest action on Elder Aldous's primary button. */
enum class ElderAction(val turnIn: Boolean) {
  ACCEPT_BRIAR(false), TURN_IN_BRIAR(true),
  ACCEPT_CAUSEWAY(false), TURN_IN_CAUSEWAY(true),
  ACCEPT_ABBEY(false), TURN_IN_ABBEY(true),
  ACCEPT_REGION(false), TURN_IN_REGION(true),
  CLAIM_HUNT(true),
}

/** One offer on the Elder's desk ([region] for quests 3–4). */
data class ElderOffer(val action: ElderAction, val region: RegionQuest? = null)

/**
 * Session 16: what Elder Aldous offers next, re-read from the hero after every Accept / Turn In, so his dialog stays
 * open and refreshes in place (turning in one quest immediately shows the next one's Accept). Same order the dialog
 * has used since Session 13: Briar → Causeway → Abbey → Foundry → Highroad, then a running Blighted Hunt's bounty.
 */
object ElderDesk {
  fun offer(hero: HeroState): ElderOffer? {
    val q = hero.quest
    val a = hero.abbeyQuest
    return when {
      q.stage == QuestStage.NOT_STARTED -> ElderOffer(ElderAction.ACCEPT_BRIAR)
      q.stage == QuestStage.READY_TO_TURN_IN -> ElderOffer(ElderAction.TURN_IN_BRIAR)
      hero.causewayQuest.stage == QuestStage.READY_TO_TURN_IN -> ElderOffer(ElderAction.TURN_IN_CAUSEWAY)
      q.stage == QuestStage.COMPLETE && hero.causewayQuest.stage == QuestStage.NOT_STARTED && a.stage == QuestStage.NOT_STARTED ->
        ElderOffer(ElderAction.ACCEPT_CAUSEWAY)
      q.stage == QuestStage.COMPLETE && a.stage == QuestStage.NOT_STARTED -> ElderOffer(ElderAction.ACCEPT_ABBEY)
      a.stage == QuestStage.READY_TO_TURN_IN -> ElderOffer(ElderAction.TURN_IN_ABBEY)
      hero.highroadQuest.stage == QuestStage.COMPLETE ->
        hero.story.hunt?.takeIf { it.complete }?.let { ElderOffer(ElderAction.CLAIM_HUNT) }
      else -> RegionQuest.entries.firstOrNull { rq ->
        val st = hero.regionQuest(rq).stage
        st == QuestStage.READY_TO_TURN_IN || (st == QuestStage.NOT_STARTED && hero.regionQuestOffered(rq))
      }?.let { rq ->
        ElderOffer(if (hero.regionQuest(rq).stage == QuestStage.READY_TO_TURN_IN) ElderAction.TURN_IN_REGION else ElderAction.ACCEPT_REGION, rq)
      }
    }
  }
}
