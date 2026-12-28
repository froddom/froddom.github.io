package com.example.froddom

import com.example.froddom.domain.AbbeyQuestState
import com.example.froddom.domain.BlightedHunt
import com.example.froddom.domain.Chronicle
import com.example.froddom.domain.CrownShard
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HuntRegion
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.QuestState
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RegionQuest
import com.example.froddom.domain.RegionQuestState
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SkillSlot
import com.example.froddom.domain.Slot
import com.example.froddom.domain.StoryAct
import com.example.froddom.domain.StoryState
import com.example.froddom.domain.elderDialogue
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.GameEvent
import com.example.froddom.engine.Hit
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.SpriteAnimation
import com.example.froddom.engine.SpriteMotion
import com.example.froddom.engine.SpritePose
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.Zone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 7: the 4-Act story and Crown Shards, sprite animation, the Blighted Hunt endgame, Rage pacing. */
class Session7Test {

  private val done = QuestState(QuestStage.COMPLETE, QuestState.REQUIRED_KILLS, true)
  private val abbeyDone = AbbeyQuestState(QuestStage.COMPLETE, AbbeyQuestState.REQUIRED_KILLS, true)
  private fun regionDone(q: RegionQuest) = RegionQuestState(QuestStage.COMPLETE, q.requiredKills, true)

  /** A level-25 hero who has turned in all four Acts (the Crown not yet reforged). */
  private fun legend(heroClass: HeroClass = HeroClass.PALADIN) = hero(heroClass, 25).copy(
    quest = done, abbeyQuest = abbeyDone,
    foundryQuest = regionDone(RegionQuest.FOUNDRY), highroadQuest = regionDone(RegionQuest.HIGHROAD),
  )

  private fun GameEngine.slay(type: EnemyType) {
    val e = enemies.first { it.type == type && it.alive }
    damageEnemy(e, Hit(10_000_000f, false), lifeOnHit = false)
  }

  private fun GameEngine.drain(): List<GameEvent> = buildList { while (events.isNotEmpty()) add(events.removeFirst()) }

  // =====================================================================================
  // 1. The 4-Act story and the Crown Shards
  // =====================================================================================

  @Test fun actsFollowTheQuestChain() {
    var h = hero()
    assertEquals(StoryAct.I, Chronicle.currentAct(h))
    assertTrue(Chronicle.shards(h).isEmpty())
    assertFalse(Chronicle.waystoneKeyFound(h))
    h = h.copy(quest = done)
    assertEquals(StoryAct.II, Chronicle.currentAct(h))
    assertTrue("Grimfang carried the Waystone Key and Vane's orders", Chronicle.waystoneKeyFound(h))
    h = h.copy(abbeyQuest = abbeyDone)
    assertEquals(StoryAct.III, Chronicle.currentAct(h))
    h = h.copy(foundryQuest = regionDone(RegionQuest.FOUNDRY))
    assertEquals(StoryAct.IV, Chronicle.currentAct(h))
    h = h.copy(highroadQuest = regionDone(RegionQuest.HIGHROAD))
    assertNull("all four Acts done: the epilogue", Chronicle.currentAct(h))
    assertEquals(CrownShard.entries, Chronicle.shards(h))
  }

  @Test fun eachActsBossYieldsItsShardTheMomentItFalls() {
    // Act II in progress: slaying the Abbot claims the First Crown Shard before the quest is turned in.
    val g = plainEngine(veteranHero(15).copy(abbeyQuest = AbbeyQuestState().accept()))
    assertFalse(Chronicle.hasShard(g.hero, CrownShard.FIRST))
    g.slay(EnemyType.ABBOT_HOLLOWBONE)
    assertTrue(Chronicle.hasShard(g.hero, CrownShard.FIRST))
    assertEquals(listOf(CrownShard.FIRST), Chronicle.shards(g.hero))

    val g3 = plainEngine(endgameHero(19).copy(foundryQuest = RegionQuestState().accept(RegionQuest.FOUNDRY)))
    g3.slay(EnemyType.FOREMAN_IRONWHISKER)
    assertTrue(Chronicle.hasShard(g3.hero, CrownShard.SECOND))
    assertFalse(Chronicle.hasShard(g3.hero, CrownShard.FINAL))
  }

  @Test fun actIntroBannerFiresOnceWhenEnteringTheCurrentActsRegion() {
    val g = plainEngine()
    g.toTheHollow()
    val intros = g.drain().filterIsInstance<GameEvent.ActIntro>()
    assertEquals(listOf(GameEvent.ActIntro(StoryAct.I)), intros)
    assertTrue(StoryAct.I in g.hero.story.introsSeen)
    // Back to town and out again: no second banner.
    g.walk(g.world.heroSpawn)
    g.toTheHollow()
    assertTrue(g.drain().none { it is GameEvent.ActIntro })
    // A later Act's region doesn't announce itself while an earlier Act is in play.
    assertFalse(Chronicle.shouldIntro(g.hero, StoryAct.III))
  }

  @Test fun regionsMapToActsAndHuntRegions() {
    assertEquals(StoryAct.I, GameEngine.actOf(Zone.ROOT_DEN))
    assertEquals(StoryAct.II, GameEngine.actOf(Zone.OSSUARY_SANCTUM))
    assertEquals(StoryAct.III, GameEngine.actOf(Zone.FOREMANS_WORKS))
    assertEquals(StoryAct.IV, GameEngine.actOf(Zone.KINGS_HIGHROAD))
    assertNull(GameEngine.actOf(Zone.OAKHAVEN_WATCH))
    // Every boss's own zone resolves to its region, so a lair kill counts for that region's hunt.
    assertEquals(HuntRegion.BRIAR_HOLLOW, GameEngine.huntRegionOf(EnemyType.GRIMFANG.zone))
    assertEquals(HuntRegion.HIGHROAD, GameEngine.huntRegionOf(EnemyType.INQUISITOR_VANE.zone))
  }

  @Test fun chronicleChaptersUnsealAsTheStoryAdvances() {
    val fresh = Chronicle.entries(hero())
    assertEquals("only the prologue is readable at first", 1, fresh.count { it.unlocked })
    val mid = Chronicle.entries(hero().copy(quest = done, abbeyQuest = AbbeyQuestState().accept()))
    assertEquals(4, mid.count { it.unlocked })
    val all = Chronicle.entries(legend().copy(story = StoryState(crownReforged = true)))
    assertTrue(all.all { it.unlocked })
    assertTrue(all.any { "Vane" in it.text })
  }

  @Test fun elderSpeaksTheStory() {
    assertTrue("Vane" in elderDialogue(hero().copy(quest = done.copy(stage = QuestStage.READY_TO_TURN_IN))))
    assertTrue("Garrick" in elderDialogue(legend()))
    // Session 49: with the Crown reforged he first has his two-step talk about the Rifts and Act II; then his old words again.
    val told = com.example.froddom.domain.Act2State(riftTalkHeard = true, actChoiceMade = true)
    assertTrue("Rifts" in elderDialogue(legend().copy(story = StoryState(crownReforged = true))))
    assertTrue("Session 75: the Stone sleeps until Solarius falls", "Solarius" in elderDialogue(legend().copy(story = StoryState(crownReforged = true), act2 = told)))
    assertTrue("Session 96: he says what Aurelion's fall opened", "Rift Crest" in elderDialogue(legend().copy(story = StoryState(crownReforged = true), act2 = told).riftsOpen()))
    assertEquals("Act I: The Oakhaven March · Quest II — Whispers Beneath the Nave", Chronicle.elderHeading(hero().copy(quest = done)))
  }

  @Test fun storyAndHuntSurviveTheSaveAndOldSavesDefault() {
    val h = legend().copy(
      story = StoryState(setOf(StoryAct.I, StoryAct.III), crownReforged = true, huntsCompleted = 4, hunt = BlightedHunt(HuntRegion.COPPERMILL, 5, 7, true)),
    )
    val back = SaveCodec.decode(SaveCodec.encode(h))
    assertEquals(h.story, back?.story)
    val old = SaveCodec.encode(hero()).lines().filterNot { it.startsWith("story=") || it.startsWith("hunt=") }.joinToString("\n")
    assertEquals(StoryState(), SaveCodec.decode(old)?.story)
    assertEquals(StoryState(), StoryState.decode("garbage", "NOPE,x"))
  }

  // =====================================================================================
  // 2. Sprite animation: frame selection and juice
  // =====================================================================================

  @Test fun idleAtRestAndAlternatingFramesAtSixHzWhileWalking() {
    val rest = SpriteMotion(time = 3.3f, moving = false, facingRight = true)
    assertEquals(SpritePose.IDLE, SpriteAnimation.pose(rest))
    val step = 1f / SpriteAnimation.WALK_FPS
    val poses = (0 until 6).map { SpriteAnimation.pose(SpriteMotion(time = it * step + 0.01f, moving = true, facingRight = true)) }
    assertEquals(listOf(SpritePose.IDLE, SpritePose.ACTION, SpritePose.IDLE, SpritePose.ACTION, SpritePose.IDLE, SpritePose.ACTION), poses)
  }

  @Test fun actionFrameSnapsInFor022SecondsAndForTelegraphs() {
    fun at(since: Float) = SpriteAnimation.pose(SpriteMotion(time = 0.01f, moving = false, facingRight = true, sinceAction = since))
    assertEquals(SpritePose.ACTION, at(0f))
    assertEquals(SpritePose.ACTION, at(0.2f))
    assertEquals(SpritePose.IDLE, at(SpriteAnimation.ACTION_HOLD + 0.01f))
    assertEquals(SpritePose.ACTION, SpriteAnimation.pose(SpriteMotion(0f, moving = false, facingRight = true, telegraphing = true)))
    // An attack mid-walk wins over the walk cycle.
    assertEquals(SpritePose.ACTION, SpriteAnimation.pose(SpriteMotion(0.01f, moving = true, facingRight = true, sinceAction = 0.05f)))
  }

  @Test fun juiceStretchesForwardFlipsWithFacingAndFlashes() {
    val strikeR = SpriteAnimation.frame(SpriteMotion(0f, moving = false, facingRight = true, sinceAction = 0f))
    val strikeL = SpriteAnimation.frame(SpriteMotion(0f, moving = false, facingRight = false, sinceAction = 0f))
    assertTrue("attack stretches wide and squashes", strikeR.scaleX > 1.1f && strikeR.scaleY < 1f)
    assertTrue("lunges toward the facing", strikeR.offsetX > 0f && strikeL.offsetX < 0f)
    assertFalse(strikeL.facingRight)
    val walk = SpriteAnimation.frame(SpriteMotion(0.25f / SpriteAnimation.WALK_FPS, moving = true, facingRight = true))
    assertTrue("walking hops up and leans forward", walk.offsetY < 0f && walk.tiltDeg > 0f)
    for (i in 0 until 50) {
      val b = SpriteAnimation.frame(SpriteMotion(i * 0.05f, moving = false, facingRight = true))
      assertTrue("breathing stays subtle", kotlin.math.abs(b.scaleY - 1f) <= SpriteAnimation.BREATH_AMP + 1e-4f)
    }
    assertEquals(1f, SpriteAnimation.frame(SpriteMotion(0f, false, true, hitFlash = SpriteAnimation.FLASH_TIME)).flash, 1e-4f)
    assertEquals(0f, SpriteAnimation.frame(SpriteMotion(0f, false, true)).flash, 0f)
  }

  @Test fun engineFeedsTheAnimator() {
    val g = plainEngine(hero(HeroClass.WARLOCK, 5))
    g.toTheHollow()
    g.idle(30)
    assertTrue(g.sinceAction > SpriteAnimation.ACTION_HOLD)
    assertTrue(g.useSkill(SkillSlot.ATTACK))
    assertEquals(SpritePose.ACTION, SpriteAnimation.pose(SpriteMotion(g.time, moving = false, facingRight = true, sinceAction = g.sinceAction)))
    g.idle(20)
    assertEquals(SpritePose.IDLE, SpriteAnimation.pose(SpriteMotion(g.time, moving = false, facingRight = true, sinceAction = g.sinceAction)))
    g.hurtHero(5f, null, level = 1)
    assertTrue(g.hurtFlash > 0f)
  }

  @Test fun townFolkGreetTheHeroOncePerApproach() {
    val g = plainEngine()
    val idx = g.world.npcs.indexOfFirst { it.kind == NpcKind.ELDER }
    val elder = g.world.npcs[idx]
    g.walk(elder.pos + Vec2(0f, 1.4f))
    val greet = g.npcGreet[idx]
    assertNotNull(greet)
    assertTrue("greeted on approach", greet!! < 0.6f)
    g.idle(60)
    assertTrue("only once while standing there", g.npcGreet[idx]!! > 0.9f)
    g.walk(g.world.heroSpawn)
    g.walk(elder.pos + Vec2(0f, 1.4f))
    assertTrue("again on the next approach", g.npcGreet[idx]!! < 0.6f)
  }

  // =====================================================================================
  // 3. Endgame: reforging the Sun-Seed Crown unlocks the Blighted Hunts
  // =====================================================================================

  @Test fun crownNeedsAllThreeShardsThenUnlocksHunts() {
    val short = legend().copy(highroadQuest = RegionQuestState(QuestStage.ACTIVE, 3, false))
    assertFalse(Chronicle.canReforge(short))
    assertNull(Chronicle.reforge(short))
    assertFalse(Chronicle.huntsUnlocked(short))
    assertNull("no hunts before the Crown", Chronicle.acceptHunt(legend()))

    val g = plainEngine(legend())
    assertTrue(Chronicle.canReforge(g.hero))
    val crown = g.reforgeCrown()
    assertNotNull(crown)
    assertEquals(Chronicle.CROWN_NAME, crown!!.name)
    assertEquals(Rarity.RELIC, crown.rarity)
    assertEquals(Slot.HEAD, crown.slot)
    assertTrue(g.hero.bag.any { it.id == crown.id })
    assertTrue(Chronicle.huntsUnlocked(g.hero))
    assertNull("the Crown is reforged only once", g.reforgeCrown())
  }

  @Test fun blightedHuntCountsItsRegionPaysOutAndClimbsTiers() {
    val g = plainEngine(legend().copy(story = StoryState(crownReforged = true)))
    val hunt = g.acceptHunt()!!
    assertEquals(HuntRegion.BRIAR_HOLLOW, hunt.region)
    assertEquals(1, hunt.tier)
    assertNull("one hunt at a time", g.acceptHunt())
    // Kills elsewhere don't count; the hunted region's do, boss included.
    g.slay(EnemyType.CANDLE_WRAITH)
    assertEquals(0, g.hero.story.hunt!!.kills)
    repeat(hunt.requiredKills) {
      val briar = g.enemies.first { it.alive && it.type.zone == Zone.BRIAR_HOLLOW && !it.type.isBoss }
      g.damageEnemy(briar, Hit(1e7f, false), lifeOnHit = false)
    }
    assertFalse("the boss is still needed", g.hero.story.hunt!!.complete)
    assertNull(g.turnInHunt())
    g.slay(EnemyType.GRIMFANG)
    assertTrue(g.hero.story.hunt!!.complete)
    val gold = g.hero.gold
    val shards = g.hero.forgeShards
    val orbs = com.example.froddom.domain.CraftOrb.entries.sumOf { g.hero.orbs[it] }
    val (paid, item) = g.turnInHunt()!!
    assertEquals(gold + paid.rewardGold, g.hero.gold)
    assertEquals(shards + paid.rewardShards, g.hero.forgeShards)
    assertEquals(orbs + paid.rewardOrbs, com.example.froddom.domain.CraftOrb.entries.sumOf { g.hero.orbs[it] })
    assertTrue(item.rarity.ordinal >= Rarity.RARE.ordinal)
    assertNull(g.hero.story.hunt)
    assertEquals(1, g.hero.story.huntsCompleted)
    val next = g.acceptHunt()!!
    assertEquals(2, next.tier)
    assertEquals(HuntRegion.SUNKEN_ABBEY, next.region)
    assertTrue(next.requiredKills > hunt.requiredKills)
  }

  @Test fun huntTiersScaleAndRotate() {
    assertEquals(HuntRegion.entries, (0 until 4).map { BlightedHunt.next(it).region })
    assertEquals(HuntRegion.BRIAR_HOLLOW, BlightedHunt.next(4).region)
    assertTrue(BlightedHunt(HuntRegion.HIGHROAD, 3).rewardRelic)
    assertFalse(BlightedHunt(HuntRegion.HIGHROAD, 2).rewardRelic)
    assertEquals(2.5f, BlightedHunt(HuntRegion.HIGHROAD, 40).damageTakenMultiplier, 0f)
    assertEquals(BlightedHunt.MAX_ITEM_LEVEL, BlightedHunt(HuntRegion.HIGHROAD, 40).lootItemLevel)
  }

  @Test fun huntedCreaturesHitHarder() {
    fun lossFrom(type: EnemyType, hunt: BlightedHunt?): Float {
      val g = plainEngine(legend(HeroClass.WARLOCK).copy(story = StoryState(crownReforged = true, hunt = hunt)))
      val before = g.hp
      g.hurtHero(50f, g.enemies.first { it.type == type }, level = 1)
      return before - g.hp
    }
    val hunt = BlightedHunt(HuntRegion.HIGHROAD, 3)
    val plain = lossFrom(EnemyType.HEDGE_KNIGHT, null)
    assertTrue(lossFrom(EnemyType.HEDGE_KNIGHT, hunt) > plain * 1.15f)
    assertEquals("other regions are unaffected", plain, lossFrom(EnemyType.BRIAR_BOAR, hunt), 0.01f)
  }

  // =====================================================================================
  // 0. Bearium's Rage pacing
  // =====================================================================================

  @Test fun pawSmashRageTapersOnMultiFoeCleaves() {
    assertEquals(0f, GameEngine.smashRage(0), 0f)
    assertEquals(8f, GameEngine.smashRage(1), 0f)
    assertEquals(13f, GameEngine.smashRage(2), 0f)
    assertEquals(18f, GameEngine.smashRage(3), 0f)
    assertEquals("capped at 3 foes", 18f, GameEngine.smashRage(8), 0f)
    // ~25% slower than Session 6's 8 per foe against a full pack.
    assertEquals(0.75f, GameEngine.smashRage(3) / (8f * 3), 0.001f)
    // A partial Cyclone (30) takes 2 pack swings; a full 100 takes 6 (it was 5).
    fun swingsTo(target: Float) = kotlin.math.ceil(target / GameEngine.smashRage(3)).toInt()
    assertEquals(2, swingsTo(30f))
    assertEquals(6, swingsTo(100f))
  }

  @Test fun smashInTheEngineUsesTheTaperedGain() {
    val g = plainEngine(hero(HeroClass.TEDDY_GUARDIAN, 5))
    val spot = g.toTheHollow()
    val rats = g.enemies.filter { it.type == EnemyType.BRIAR_RAT }.take(2)
    rats[0].pos = spot + Vec2(1.2f, 0.2f); rats[0].stunTimer = 99f
    rats[1].pos = spot + Vec2(1.2f, -0.2f); rats[1].stunTimer = 99f
    assertTrue(g.useSkill(SkillSlot.ATTACK))
    assertEquals(GameEngine.smashRage(2), g.rage, 0.01f)
  }
}
