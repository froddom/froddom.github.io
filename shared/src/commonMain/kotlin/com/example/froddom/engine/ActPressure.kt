package com.example.froddom.engine

/**
 * Session 79: how hard each Act of the campaign leans on a hero, over what its creatures' table lines say, and what they pay for it. Acts II and III each took about five minutes of
 * fighting and cost nobody a life; and with a quest's reward cut to under half a level (`Progression.turnInXp`), the levels it used to hand out have to be fought for.
 *
 * [slack]: how many levels further a hero may be ahead of an Act's creatures before they stop paying in full (`Progression.levelGapXp`). Its regions stand still while the hero climbs through
 * them, so without it nobody left Act II above Lv 33.
 *
 * [slams] is [might] for the attacks sized as a share of the hero's own Max HP ([Enemy.might]): those were already most of a health bar, so they grow by little, or one mistake would be the end of a hero.
 *
 * It is part of [EnemyType.toughness] and [EnemyType.might], so a Rift or a Vision that borrows a creature sizes and pays for it as before.
 */
enum class ActPressure(val toughness: Float, val might: Float, val slams: Float, val xp: Float, val slack: Int) {
  ACT_I(1f, 1f, 1f, 1f, 0),
  ACT_II(1.3f, 1.4f, 1.1f, 1.15f, 2),
  ACT_III(1.4f, 2f, 1.1f, 1f, 1),
  ACT_IV(1f, 1.15f, 1f, 1.5f, 2);

  /** What an Act's boss adds to its own blows and dashes, which were never light: a quarter of what [might] adds. */
  val bosses: Float = 1f + (might - 1f) / 4f

  companion object {
    fun of(zone: Zone): ActPressure = if (zone.isDeep) ACT_II else if (zone.isSpire) ACT_III else if (zone.isAstral) ACT_IV else ACT_I
  }
}
