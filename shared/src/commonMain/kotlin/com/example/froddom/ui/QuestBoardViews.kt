package com.example.froddom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.QuestBoard
import com.example.froddom.domain.QuestGiver
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.SideQuest
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette

/** The reward line of a side quest: "120 gold · 12 shards · 900 XP · 1 orb". */
fun SideQuest.rewardText(): String = listOfNotNull(
  rewardGold.takeIf { it > 0 }?.let { "$it gold" },
  rewardShards.takeIf { it > 0 }?.let { "$it shards" },
  "$rewardXp XP",
  rewardOrbs.takeIf { it > 0 }?.let { if (it == 1) "1 orb" else "$it orbs" },
).joinToString(" · ")

/**
 * One side quest (Session 8): title, giver and region, its objective with progress, the reward, and,
 * when [onAccept] / [onTurnIn] are given (a giver's board), the button for its current stage. [light]
 * is for the parchment Elder dialog; otherwise it sits on the dark modal panels.
 */
@Composable
fun SideQuestCard(
  hero: HeroState,
  q: SideQuest,
  light: Boolean = false,
  showPitch: Boolean = false,
  onAccept: (() -> Unit)? = null,
  onTurnIn: (() -> Unit)? = null,
) {
  val st = QuestBoard.state(hero, q)
  val open = q.available(hero)
  val text = if (light) Palette.Ink else Palette.Parchment
  val dim = if (light) Palette.Leather else Palette.ParchmentDark
  val border = when (st.stage) {
    QuestStage.READY_TO_TURN_IN -> Palette.Gold
    QuestStage.ACTIVE -> Color(0xFF8FD16A)
    else -> dim.copy(alpha = 0.5f)
  }
  Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(if (light) Color(0x22000000) else Color(0x33000000))
      .border(1.5.dp, border, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 5.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        q.title, color = if (light) Palette.Leather else Palette.Gold, fontFamily = MedievalFont, fontWeight = FontWeight.Black,
        fontSize = 13.sp, lineHeight = 15.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
      )
      Spacer(Modifier.width(6.dp))
      Text(
        when {
          !open -> "Locked"
          st.stage == QuestStage.NOT_STARTED -> "Offered"
          st.stage == QuestStage.ACTIVE -> "In progress"
          st.stage == QuestStage.READY_TO_TURN_IN -> "Ready!"
          else -> "Done ✔"
        },
        color = when (st.stage) {
          QuestStage.READY_TO_TURN_IN -> Palette.Gold
          QuestStage.COMPLETE -> Palette.Good
          else -> dim
        },
        fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
      )
    }
    Text(
      "${q.giver.displayName} · ${q.region.displayName}", color = dim, fontSize = 10.sp, lineHeight = 12.sp,
      maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
    )
    if (showPitch && open && st.stage == QuestStage.NOT_STARTED) {
      Text("\"${q.pitch}\"", color = text, fontSize = 11.sp, lineHeight = 14.sp, fontFamily = MedievalFont)
    }
    // Session 12: work done before accepting counts the moment the quest is taken.
    val head = if (open && st.stage == QuestStage.NOT_STARTED) minOf(hero.ledger.creditFor(q), q.target) else 0
    if (head > 0) {
      Text(
        if (head >= q.target) "Already done: accept to finish at once" else "Already done: ${q.progressText(head)}",
        color = Palette.Good, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
      )
    }
    if (open && st.stage == QuestStage.NOT_STARTED && (q.starterShards > 0 || q.starterOrb != null)) {
      Text(
        "On accept: " + listOfNotNull(q.starterShards.takeIf { it > 0 }?.let { "◆$it shards" }, q.starterOrb?.let { "${it.icon} ${it.displayName}" }).joinToString(" + "),
        color = Color(0xFF7FE6FF), fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
      )
    }
    val done = st.stage == QuestStage.READY_TO_TURN_IN || st.stage == QuestStage.COMPLETE
    Row(verticalAlignment = Alignment.CenterVertically) {
      GlyphText(if (done) "✔" else "○", color = if (done) Palette.Good else dim, fontSize = 13.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
      Spacer(Modifier.width(6.dp))
      Text(
        if (open) q.progressText(st.progress) else "Opens with ${q.region.displayName}",
        color = if (done) Palette.Good else text, fontSize = 12.sp, lineHeight = 14.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
      )
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        "Reward: ${q.rewardText()}", color = if (light) Palette.Ember else Palette.Gold, fontSize = 11.sp, lineHeight = 13.sp,
        maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
      )
      if (open && st.stage == QuestStage.NOT_STARTED && onAccept != null) {
        ParchmentButton("Accept", onAccept, primary = true)
      } else if (st.stage == QuestStage.READY_TO_TURN_IN && onTurnIn != null) {
        ParchmentButton("Turn in", onTurnIn, primary = true)
      }
    }
  }
}

/** A giver's side-quest board (Elder, Quartermaster, Blacksmith), with accept / turn-in buttons. */
@Composable
fun QuestBoardList(vm: GameViewModel, hero: HeroState, giver: QuestGiver, light: Boolean, modifier: Modifier = Modifier) {
  val quests = SideQuest.of(giver)
  Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(5.dp)) {
    quests.forEach { q ->
      SideQuestCard(
        hero, q, light = light, showPitch = true,
        onAccept = { vm.acceptSideQuest(q) }, onTurnIn = { vm.turnInSideQuest(q) },
      )
    }
  }
}

/** "📜 Errands (2!)": the button label for a giver's board, flagging offers and hand-ins. */
fun boardLabel(hero: HeroState, giver: QuestGiver, noun: String): String {
  val ready = QuestBoard.board(hero, giver).count { QuestBoard.state(hero, it).stage == QuestStage.READY_TO_TURN_IN }
  val offered = QuestBoard.board(hero, giver).count { QuestBoard.state(hero, it).stage == QuestStage.NOT_STARTED }
  return when {
    ready > 0 -> "📜 $noun ($ready ready!)"
    offered > 0 -> "📜 $noun ($offered new)"
    else -> "📜 $noun"
  }
}
