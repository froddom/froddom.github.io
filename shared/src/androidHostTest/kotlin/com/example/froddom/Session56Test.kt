package com.example.froddom

import com.example.froddom.domain.ChaseUnique
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.DevPreset
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.Item
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.ParodyRelic
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RelicLegend
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SkillSlot
import com.example.froddom.domain.Slot
import com.example.froddom.domain.StatKind
import com.example.froddom.domain.StoryState
import com.example.froddom.domain.UniqueItems
import com.example.froddom.domain.UniqueMight
import com.example.froddom.domain.UniquePower
import com.example.froddom.domain.UniqueSource
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.FxKind
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.GameEvent
import com.example.froddom.engine.Hit
import com.example.froddom.engine.SoundCue
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Lair
import com.example.froddom.engine.TrapKind
import com.example.froddom.engine.Zone
import com.example.froddom.ui.Material
import com.example.froddom.ui.SpriteId
import com.example.froddom.ui.SpriteManifest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

/** Session 67: the tester is handed those a Lv 29 hero can wear. */
private val WEARABLE = ChaseUnique.entries.filter { it.minItemLevel <= 28 }

/** Session 56: Unique drop windows, the six chase Uniques, their sprites and the Rift Crests', and the crafting materials' list. */
class Session56Test {
  private fun unique(u: ChaseUnique, level: Int = 28, id: Long = 900): Item = LootGenerator(Random(5), id).unique(u, level)
  private fun wearing(heroClass: HeroClass, u: ChaseUnique, level: Int = 28): HeroState =
    endgameHero(29, heroClass).let { it.copy(equipment = it.equipment.equip(unique(u, level)).first) }

  /** An engine in the Hollow with [count] sturdy rats a step to the hero's east, stunned, and everything else parked. */
  private fun field(h: HeroState, count: Int = 1, gap: Float = 0.6f): Pair<GameEngine, List<Enemy>> {
    val g = plainEngine(h)
    g.toTheHollow()
    val rats = g.enemies.filter { it.type == EnemyType.BRIAR_RAT && !it.pooled }.take(count)
    rats.forEachIndexed { i, e -> e.pos = g.pos + Vec2(1.2f + gap * i, 0f); e.hp = 1e6f; e.stunTimer = 999f }
    return g to rats
  }
  private fun lost(e: Enemy) = 1e6f - e.hp

  // ---- 1. Sprites ----

  @Test fun everySpriteIsSlicedAndMapped() {
    val dir = listOf(File("src/commonMain/composeResources/drawable"), File("shared/src/commonMain/composeResources/drawable")).first { it.isDirectory }
    val ids = (5..8).map { SpriteId.crest(it) } + ChaseUnique.entries.map { SpriteId.unique(it) }
    assertEquals(14, ids.map { it.base }.toSet().size)
    assertEquals(listOf("sprite_crest_tier5", "sprite_crest_tier6", "sprite_crest_tier7", "sprite_crest_tier8"), ids.take(4).map { it.base })
    for (id in ids) {
      val meta = assertNotNull(id.base, SpriteManifest.frames[id.base]).let { SpriteManifest.frames.getValue(id.base) }
      assertEquals(id.base, 128, maxOf(meta.width, meta.height))
      val b = File(dir, "${id.base}.webp").readBytes()
      assertEquals("RIFF", String(b, 0, 4, Charsets.US_ASCII))
      // Session 67: the pinnacle Uniques are kept lossless; the slicer has checked their size.
      if (String(b, 12, 4, Charsets.US_ASCII) == "VP8L") { assertTrue(id.base, ChaseUnique.entries.filter { it !in WEARABLE }.any { SpriteId.unique(it) == id }); continue }
      // An alpha WebP (VP8X) whose canvas is what the manifest says.
      assertEquals("VP8X", String(b, 12, 4, Charsets.US_ASCII))
      fun u24(at: Int) = (b[at].toInt() and 255) or ((b[at + 1].toInt() and 255) shl 8) or ((b[at + 2].toInt() and 255) shl 16)
      assertEquals(id.base, meta.width to meta.height, u24(24) + 1 to u24(27) + 1)
    }
  }

  // ---- 2. Drop windows ----

  @Test fun everyUniqueHasAWindowAndTheEarlyOnesEndBeforeTheDeep() {
    for (u in UniqueItems.ALL) assertTrue(u.displayName, u.minItemLevel in 1..u.maxItemLevel && u.maxItemLevel <= LootGenerator.STARFALL_ITEM_LEVEL)
    for (u in UniqueItems.ALL.filter { it.minItemLevel <= 16 }) assertTrue(u.displayName, u.maxItemLevel < UniqueItems.DEEP_LEVEL)
    // Session 67: up to iLvl 40, and three more. Session 69: up to iLvl 50.
    assertEquals(listOf(22..50, 24..50, 24..50, 22..50, 22..50, 25..50, 37..50, 35..50, 36..50, 48..50), ChaseUnique.entries.map { it.window })
    for (level in 1..50) assertTrue("iLvl $level", UniqueItems.eligible(level).isNotEmpty())
  }

  @Test fun noEarlyUniqueFallsInTheDeepOrInARift() {
    val gen = LootGenerator(Random(3)).also { it.ceiling = 30 }
    for (source in listOf(null, UniqueSource.KRAG, UniqueSource.VESPERA, UniqueSource.RIFT)) for (area in 22..30) for (level in area - 5..area) repeat(60) {
      val item = gen.roll(level, Rarity.RELIC, areaLevel = area, source = source)
      assertTrue("${item.name} (${item.itemLevel}) at $level in a $area area", item.unique!!.maxItemLevel >= 22 && item.itemLevel in maxOf(22, level)..area)
      assertTrue(item.name, source == UniqueSource.RIFT || !item.unique!!.riftOnly)
    }
    // An Act I zone keeps its own.
    val early = List(500) { gen.roll(14, Rarity.RELIC, areaLevel = 16) }
    assertTrue(early.all { it.itemLevel == 14 && ChaseUnique.of(it) == null } && early.any { RelicLegend.of(it) == RelicLegend.MARMALADES_LAST_STAND })
  }

  /** (Where a slot had none the drop was a Rare; Session 75 filled the last such gap, amulets of iLvl 22-37.) */
  @Test fun everySlotHasAUniqueAtEveryLevel() {
    val gen = LootGenerator(Random(3)).also { it.ceiling = 50 }
    for (level in 1..50) for (slot in Slot.GEAR) gen.roll(level, Rarity.RELIC, slot).let { assertEquals("iLvl $level", slot to Rarity.RELIC, it.slot to it.rarity) }
  }

  @Test fun bossesAndRiftsFavourTheirOwn() {
    fun share(source: UniqueSource?, u: ChaseUnique): Float {
      val gen = LootGenerator(Random(11))
      return List(4000) { gen.roll(26, Rarity.RELIC, source = source) }.count { ChaseUnique.of(it) == u } / 4000f
    }
    assertTrue(share(UniqueSource.KRAG, ChaseUnique.GEODE_BREAKER_MAUL) > 2.5f * share(null, ChaseUnique.GEODE_BREAKER_MAUL))
    for (u in listOf(ChaseUnique.VENOM_SPIRE_STAFF, ChaseUnique.CHITIN_AEGIS)) assertTrue(share(UniqueSource.VESPERA, u) > 2f * share(null, u))
    assertEquals(0f, share(null, ChaseUnique.CROWN_SIGNET), 0f)
    assertTrue(share(UniqueSource.RIFT, ChaseUnique.CROWN_SIGNET) > 0.1f)
  }

  @Test fun statsAndPowersGrowAcrossEveryWindow() {
    for (u in UniqueItems.ALL) {
      // The mean of many rolls, stat by stat.
      fun mean(level: Int): Map<StatKind, Double> {
        val gen = LootGenerator(Random(level)).also { it.ceiling = 50 }
        val items = List(60) { gen.unique(u, level) }
        assertTrue(items.all { it.itemLevel == level && it.name == u.displayName })
        if (u.lines.isNotEmpty()) for (i in items) {
          assertEquals(u.lines, i.affixes.map { it.type })
          i.affixes.forEach { a -> assertTrue(a.value in LootGenerator.itemAffixRange(i, a.type)) }
        }
        return StatKind.entries.associateWith { k -> items.map { k.of(it.stats).toDouble() }.average() }
      }
      if (u.lines.isEmpty()) continue // five random lines on a random base: the same curve, but no two alike
      val low = mean(u.minItemLevel)
      val high = mean(u.maxItemLevel)
      for (k in StatKind.entries) assertTrue("${u.displayName} $k: ${low[k]} -> ${high[k]}", high.getValue(k) >= low.getValue(k) * 0.95)
      assertTrue(u.displayName, high.values.sum() > low.values.sum() * 1.05)
    }
    val might = listOf<(Int) -> Int>(
      UniqueMight::shockwavePct, UniqueMight::venomPct, UniqueMight::manaOnKill, UniqueMight::sporeHealPct, UniqueMight::snareHastePct, UniqueMight::lanternSearPct,
      UniqueMight::lanternAuraPct, UniqueMight::lanternQuantityPct, UniqueMight::signetCritPct, UniqueMight::signetRiftPct,
    )
    for (m in might) { assertTrue(m(30) > m(25)); (22..29).forEach { assertTrue(m(it + 1) >= m(it)) } }
    for (u in ChaseUnique.entries) assertTrue(u.power.describe(u.minItemLevel) != u.power.describe(u.maxItemLevel))
    assertTrue("a level outside the window is held to it", LootGenerator(Random(1)).unique(RelicLegend.MOONWHISKER, 28).itemLevel == 21)
  }

  // ---- 3. The jackpot's pillar, plate and chime ----

  @Test fun everyUniqueIsAChaseDrop() {
    for (u in UniqueItems.ALL) {
      val g = plainEngine(endgameHero(29))
      g.dropItem(LootGenerator(Random(2), 50).unique(u, 26), g.pos + Vec2(2f, 0f))
      val d = g.drops.single()
      assertTrue(u.displayName, d.isChase && g.lootVisible(d))
      assertEquals(u.displayName, d.chaseName)
      assertTrue(u.displayName, SoundCue.CHASE_DROP in g.cues)
      assertTrue(u.displayName, g.events.any { it is GameEvent.Starlight && u.displayName in it.text })
    }
  }

  // ---- 4. The six powers ----

  @Test fun theMaulTakesBothHands() {
    val gen = LootGenerator(Random(8), 100)
    val shield = gen.roll(20, Rarity.MAGIC, Slot.OFF_HAND)
    val sword = gen.roll(20, Rarity.MAGIC, Slot.MAIN_HAND)
    val maul = unique(ChaseUnique.GEODE_BREAKER_MAUL)
    val base = endgameHero(29)
    val h = base.copy(equipment = base.equipment.equip(shield).first.equip(sword).first, bag = listOf(maul))
    val on = h.equip(maul)!!
    assertEquals(maul, on.equipment[Slot.MAIN_HAND])
    assertNull(on.equipment[Slot.OFF_HAND])
    assertEquals(setOf(shield.id, sword.id), on.bag.map { it.id }.toSet())
    val back = on.equip(shield)!!
    assertEquals(shield to null, back.equipment[Slot.OFF_HAND] to back.equipment[Slot.MAIN_HAND])
    assertEquals(setOf(maul.id, sword.id), back.bag.map { it.id }.toSet())
    // Nothing is ever lost to a full bag.
    val full = h.copy(bag = h.bag + List(HeroState.BAG_CAPACITY - 1) { gen.roll(20, Rarity.NORMAL, Slot.RING) })
    assertNotNull(full.equipBlocker(maul))
    assertNull(full.equip(maul))
    assertEquals(h.equipment, SaveCodec.decode(SaveCodec.encode(h))!!.equipment)
  }

  @Test fun heavyCritsSplitTheGround() {
    val (g, rats) = field(wearing(HeroClass.PALADIN, ChaseUnique.GEODE_BREAKER_MAUL), 3)
    rats.forEach { it.stunTimer = 0f }
    g.damageEnemy(rats[0], Hit(1000f, false), lifeOnHit = false)
    g.idle(1)
    assertEquals(0f, lost(rats[1]), 0f)
    g.damageEnemy(rats[0], Hit(1000f, true), lifeOnHit = false)
    g.idle(1)
    assertEquals(10f * UniqueMight.shockwavePct(28), lost(rats[1]), 1f)
    assertTrue(rats[1].stunTimer > 0f && g.effects.any { it.kind == FxKind.GEODE_QUAKE })
    // No second one inside a second.
    g.damageEnemy(rats[0], Hit(1000f, true), lifeOnHit = false)
    g.idle(1)
    assertEquals(10f * UniqueMight.shockwavePct(28), lost(rats[1]), 1f)
  }

  @Test fun spellsEnvenomAndKillsRestoreMana() {
    val (g, rats) = field(wearing(HeroClass.WARLOCK, ChaseUnique.VENOM_SPIRE_STAFF), 2)
    repeat(3) { g.damageEnemy(rats[0], Hit(100f, false), lifeOnHit = false) }
    assertEquals(3, rats[0].venomStacks)
    val before = lost(rats[0])
    g.idle(90)
    assertTrue(lost(rats[0]) > before)
    val plain = field(endgameHero(29, HeroClass.WARLOCK), 1)
    plain.first.damageEnemy(plain.second[0], Hit(100f, false), lifeOnHit = false)
    assertEquals(0, plain.second[0].venomStacks)
    assertTrue(g.useSkill(SkillSlot.SKILL_1))
    val mana = g.mana
    assertTrue("room for it: $mana of ${g.stats.maxMana}", mana < g.stats.maxMana - UniqueMight.manaOnKill(28))
    g.damageEnemy(rats[1], Hit(2e6f, false), lifeOnHit = false)
    assertEquals(mana + UniqueMight.manaOnKill(28), g.mana, 0.01f)
  }

  @Test fun aBlockBurstsIntoSpores() {
    val h = wearing(HeroClass.PALADIN, ChaseUnique.CHITIN_AEGIS)
    val (g, rats) = field(h, 2)
    assertTrue(g.stats.blockChance > 0)
    g.hurtHero(g.stats.maxHp * 0.5f, null)
    var tries = 0
    while (g.effects.none { it.kind == FxKind.SPORE_PULSE } && tries++ < 400) {
      val hp = g.hp
      g.hurtHero(1f, rats[0])
      if (g.effects.any { it.kind == FxKind.SPORE_PULSE }) assertTrue("mended", g.hp > hp)
      g.idle(1)
    }
    assertTrue("no block in $tries blows", g.effects.any { it.kind == FxKind.SPORE_PULSE })
    assertTrue(rats.all { it.slowTimer > 0f })
  }

  @Test fun aDashLeavesASnareAndHaste() {
    val (g, rats) = field(wearing(HeroClass.PALADIN, ChaseUnique.STRIDER_BOOTS), 1)
    rats[0].pos = g.pos + Vec2(0f, 0.9f)
    assertTrue(g.useSkill(SkillSlot.DASH))
    g.idle(2)
    assertEquals(1, g.snares.size)
    assertTrue(g.snareTimer > 0f && rats[0].slowTimer > 0f)
    g.idle(60 * 4)
    assertTrue(g.snares.isEmpty() && g.snareTimer == 0f)
  }

  @Test fun theLanternSearsAndDrawsOutMoreItems() {
    val (g, rats) = field(wearing(HeroClass.WARLOCK, ChaseUnique.SUN_LANTERN), 1)
    g.idle(61)
    assertTrue(lost(rats[0]) > 0f)
    assertEquals(1f + UniqueMight.lanternQuantityPct(28) / 100f, g.itemQuantity(), 1e-5f)
    assertTrue(unique(ChaseUnique.SUN_LANTERN).stats.magicFindPct > 0)
    val (bare, others) = field(endgameHero(29, HeroClass.WARLOCK), 1)
    bare.idle(61)
    assertEquals(0f, lost(others[0]), 0f)
  }

  @Test fun theSignetIsStrongerInsideARift() {
    val ring = unique(ChaseUnique.CROWN_SIGNET)
    val s = ring.implicit
    assertTrue(listOf(s.damagePct, s.spellPowerPct, s.holyDamagePct, s.shadowDamagePct, s.heavyHitPct).all { it > 0 })
    val g = plainEngine(wearing(HeroClass.PALADIN, ChaseUnique.CROWN_SIGNET).copy(story = StoryState(crownReforged = true)).riftsOpen())
    assertEquals(1f, g.shattererDamage(), 0f)
    g.placeHero(g.world.riftStone + Vec2(0f, 1.2f))
    g.offerRift(1)
    assertTrue(g.openRift())
    assertEquals(Zone.SHATTERED_RIFT, g.zone)
    assertEquals(1f + UniqueMight.signetRiftPct(28) / 100f, g.shattererDamage(), 1e-5f)
  }

  // ---- The way into Vane's courtyard ----

  @Test fun theLastPlazaIsThreePlatesWideWithStoneBeforeTheGate() {
    val w = World()
    val x = World.COURT_X
    val gate = w.lair(Lair.INQUISITORS_COURT)
    val plates = w.trapsIn(Zone.INQUISITORS_COURT).filter { it.stage == 2 && it.kind == TrapKind.SPIKES }
    val near = plates.filter { it.row == 0 }
    val far = plates.filter { it.row == 1 }
    // Wall to wall: nobody walks round a row, and the rows touch, and the stone before and beyond them is clear for a whole body.
    for (row in listOf(near, far)) assertEquals(6f, row.sumOf { it.height.toDouble() }.toFloat(), 1e-4f)
    assertEquals(near[0].box.right, far[0].box.left, 0f)
    val stone = listOf(x + 4.5f, gate.gateX - 0.5f)
    for (sx in stone) for (y in 17 until 23) {
      val p = Vec2(sx, y + 0.5f)
      assertTrue("$p", !w.isSolidTile(p.x.toInt(), p.y.toInt()) && w.traps.none { it.covers(p, GameEngine.HERO_RADIUS) })
    }
    // The two-tile gateway opens on the middle plates, never on the seam between two that strike in turn.
    assertEquals(2, gate.gateBottom - gate.gateTop)
    for (y in listOf(16, 23)) assertTrue(w.isSolidTile(gate.gateX - 1, y))
    for (row in listOf(near, far)) assertEquals(1, row.count { it.box.top <= gate.gateTop && it.box.bottom >= gate.gateBottom })
  }

  @Test fun aCleanlyTimedWalkToVaneIsNeverClipped() {
    val g = plainEngine(endgameHero(29).copy(equipment = com.example.froddom.domain.Equipment()))
    g.park()
    val x = World.COURT_X
    val mid = g.world.trapsIn(Zone.INQUISITORS_COURT).filter { it.stage == 2 && it.kind == TrapKind.SPIKES && it.box.top == 19f }.sortedBy { it.row }
    assertEquals(2, mid.size)
    for (y in listOf(19.6f, 20f, 20.4f)) {
      g.placeHero(Vec2(x + 4.5f, y))
      val hp = g.hp
      for ((plate, to) in mid.zip(listOf(x + 6f, x + 9.5f))) {
        // Wait on the landing, then on the flat first plate, for the next plate to drop, and walk on.
        var guard = 0
        while (!plate.harmful(g.time) && guard++ < 600) g.idle(1)
        while (plate.harmful(g.time) && guard++ < 1200) g.idle(1)
        g.walk(Vec2(to, y))
        assertEquals("at ${g.pos}", to, g.pos.x, 0.2f)
      }
      assertTrue("clipped: $hp -> ${g.hp}", g.hp >= hp)
    }
  }

  // ---- 5. Materials and the tester ----

  @Test fun everyMaterialIsListed() {
    assertEquals(CraftOrb.entries.size + 1, Material.ALL.size)
    assertEquals(CraftOrb.entries.toSet(), Material.ALL.mapNotNull { it.orb }.toSet())
    val h = hero().copy(forgeShards = 12, orbs = hero().orbs.add(CraftOrb.EXALT, 3))
    assertEquals(listOf(12, 3), listOf(Material(null).count(h), Material(CraftOrb.EXALT).count(h)))
  }

  @Test fun theTesterCarriesOneOfEach() {
    val h = DevPreset.newHero(HeroProfile.create(DevPreset.NAME, HeroClass.WARLOCK))
    assertEquals(WEARABLE.toSet(), h.bag.mapNotNull { ChaseUnique.of(it) }.toSet())
    assertEquals(h.bag.size, h.bag.map { it.id }.toSet().size)
    assertEquals(h, DevPreset.promote(h))
    val old = h.copy(bag = h.bag.filter { ChaseUnique.of(it) == null })
    assertEquals(WEARABLE.toSet(), DevPreset.promote(old).bag.mapNotNull { ChaseUnique.of(it) }.toSet())
    assertFalse(ParodyRelic.entries.any { p -> h.bag.any { it.name == p.displayName } })
    assertTrue(h.bag.mapNotNull { it.power }.toSet().containsAll(WEARABLE.map { it.power }))
    assertTrue(UniquePower.entries.all { it.describe(26).isNotBlank() })
  }
}
