package com.example.froddom

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.example.froddom.domain.GameSettings
import com.example.froddom.engine.ChampionOdds
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.MonsterRank
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import com.example.froddom.ui.CreatureArt
import com.example.froddom.ui.HudClearance
import com.example.froddom.ui.MINIMAP_ALPHA
import com.example.froddom.ui.SpriteId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 36: the foldable see-through minimap, the Highroad's closed dais, and Warden tags that the HUD cannot hide. */
class Session36Test {
  @Test fun theMinimapFoldsAwayAndBackAndStaysAsItWasLeft() {
    val open = GameSettings()
    assertTrue(open.minimap)
    val folded = open.toggleMinimap()
    assertFalse(folded.minimap)
    assertEquals(open, folded.toggleMinimap())
    assertEquals("sfx:on,shake:on,vol:80,map:off", folded.encode())
    assertEquals(folded, GameSettings.decode(folded.encode()))
    assertTrue("a Session 35 save", GameSettings.decode("sfx:on,shake:on,vol:80").minimap)
    assertEquals(folded.copy(sound = false), folded.toggleMute()) // the other switches leave it alone
    assertEquals(0.68f, MINIMAP_ALPHA, 0.001f)
  }

  @Test fun theHighroadsWaystoneStandsOnAClosedDaisLikeTheAbbeysAndTheFoundrys() {
    for (seed in 1..40) {
      val w = World(seed)
      val closed = w.waysides.indices.filter { w.zoneAt(w.waysides[it].stone) != Zone.BRIAR_HOLLOW }
      assertEquals(setOf(Zone.SUNKEN_CRYPTS, Zone.COPPERMILL_FOUNDRY, Zone.KINGS_HIGHROAD), closed.map { w.zoneAt(w.waysides[it].stone) }.toSet())
      for (i in closed) assertNull("seed $seed", w.waysideSteps[i])
    }
  }

  @Test fun everyWingWardenAlwaysHasItsTagItsBarAndItsRing() {
    val wardens = EnemyType.entries.filter { it.isWarden }
    assertEquals(4, wardens.size)
    val g = GameEngine(endgameHero(25), World(), seed = 5, championOdds = ChampionOdds.NONE)
    for (t in wardens) for (e in listOf(g.enemies.single { it.type == t }, Enemy(1, t, Vec2.ZERO))) { // even one nobody promoted
      assertTrue("$t", e.isElite && e.showsNameTag && e.showsHealthBar)
      assertEquals(t.displayName, e.displayName)
    }
    assertEquals(SpriteId.WARDEN_HIGHROAD, CreatureArt.of(EnemyType.BRIARMAW_WARDEN).sprite)
    val knight = Enemy(2, EnemyType.HEDGE_KNIGHT, Vec2.ZERO)
    assertFalse(knight.isElite || knight.showsNameTag || knight.showsHealthBar)
    knight.promote(MonsterRank.MAGIC)
    assertTrue(knight.showsNameTag && !knight.isElite)
  }

  @Test fun anElitesTagStepsClearOfTheHud() {
    val view = Rect(0f, 0f, 1280f, 720f)
    val hud = listOf(Rect(8f, 6f, 312f, 110f), Rect(462f, 6f, 818f, 26f), Rect(946f, 6f, 1270f, 104f), Rect(1110f, 78f, 1272f, 196f))
    val free = Rect(430f, 290f, 786f, 340f)
    assertEquals(Offset.Zero, HudClearance.shift(free, hud, view))
    // Walk a wide label all over the screen: it always ends up whole, on screen and off every panel.
    for (x in -150..1200 step 25) for (y in -40..660 step 10) {
      val label = Rect(Offset(x.toFloat(), y.toFloat()), free.size)
      val at = label.translate(HudClearance.shift(label, hud, view))
      assertTrue("$label -> $at", at.left >= -0.01f && at.right <= 1280.01f && at.top >= 0f)
      assertTrue("$label -> $at", hud.none { it.overlaps(at) })
    }
    // Under the slim tracker it only drops below it.
    assertEquals(Offset(0f, 20f), HudClearance.shift(Rect(462f, 10f, 818f, 60f), hud, view))
    assertEquals("nowhere to go", Offset.Zero, HudClearance.shift(free, listOf(view), view))
  }
}
