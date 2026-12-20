package com.example.froddom

import androidx.compose.ui.geometry.Size
import com.example.froddom.domain.AbbeyQuestState
import com.example.froddom.domain.Affix
import com.example.froddom.domain.AffixType
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.Item
import com.example.froddom.domain.LootFilter
import com.example.froddom.domain.LootGenerator
import com.example.froddom.domain.QuestStage
import com.example.froddom.domain.QuestState
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RegionQuestState
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.Slot
import com.example.froddom.domain.SlotGroup
import com.example.froddom.engine.Area
import com.example.froddom.engine.Lair
import com.example.froddom.engine.LootDrop
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.ui.Camera
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Session 25: the boss-lair camera lockup on wide phone browsers, the Loot Filter's Off-Hand toggle and the build label.
 */
class Session25Test {

  // ---------------------------------------------------------------------------------------------------------------
  // 1. Boss-lair transition: the camera never gets an empty clamp range.
  // ---------------------------------------------------------------------------------------------------------------

  /**
   * Viewports in device px (the camera works in px). 2532 × 1020 is an 844 × 340 CSS phone browser in landscape at 3×
   * (URL bar showing), which reproduced the freeze in headless Chromium: 31 tiles across against a 28-tile lair. Also an
   * installed PWA above a gesture bar, a 21:9 phone, the Android design screen, a desktop window and a near-square tablet.
   */
  private val viewports = listOf(
    Size(2532f, 1020f), Size(2745f, 1164f), Size(2520f, 1080f), Size(2400f, 1080f), Size(1280f, 720f), Size(1920f, 1080f),
    Size(1024f, 768f), Size(3200f, 900f),
  )

  @Test fun everyBossLairIsNarrowerThanAWidePhoneBrowserView() {
    val w = World()
    val cam = Camera()
    cam.follow(w.lair(Lair.ROOT_DEN).arrival, w, Size(2532f, 1020f), 0f)
    val tilesAcross = cam.width / cam.unit
    assertTrue("a 2.48:1 phone browser shows $tilesAcross tiles", tilesAcross > 30f)
    for (l in Lair.entries) {
      val a = w.areaAt(w.lair(l).arrival)
      assertTrue("${l.name} is ${a.right - a.left} tiles wide", a.right - a.left < tilesAcross)
    }
  }

  @Test fun enteringEachBossLairOnAWideScreenCentresTheCameraInsteadOfThrowing() {
    for (l in Lair.entries) {
      // Every lair open: quest 1 ready to hand in (crypts open), quests 2–4 running, every Seal Key held (hero() carries them).
      val g = plainEngine(
        hero(level = 21).copy(
          quest = QuestState(QuestStage.READY_TO_TURN_IN, QuestState.REQUIRED_KILLS), abbeyQuest = AbbeyQuestState(QuestStage.ACTIVE),
          foundryQuest = RegionQuestState(QuestStage.ACTIVE), highroadQuest = RegionQuestState(QuestStage.ACTIVE),
        ),
      )
      assertTrue("${l.name} opens", g.enterLair(l))
      assertEquals(l.zone, g.zone)
      g.park()
      val area = g.world.areaAt(g.pos)
      for (size in viewports) {
        val cam = Camera()
        var t = 0f
        // The frame the portal is taken (a long camera jump) and a walk across the antechamber into the arena.
        repeat(240) { i ->
          g.hp = g.stats.maxHp.toFloat() // Session 39: Vane's Acolytes open fire on the seal; this test is about the camera
          g.update(1 / 60f, if (i < 200) Vec2(1f, 0f) else Vec2.ZERO, attackHeld = false)
          t += 1 / 60f
          cam.follow(g.pos, g.world, size, t) // threw IllegalArgumentException ("empty range") before Session 25
          val halfW = cam.width / cam.unit / 2f
          if (area.right - area.left <= 2f * halfW) {
            assertEquals("${l.name} at $size: centred", (area.left + area.right) / 2f, cam.center.x, 1e-3f)
          } else {
            assertTrue("${l.name} at $size: inside", cam.center.x - halfW >= area.left - 1e-3f && cam.center.x + halfW <= area.right + 1e-3f)
          }
          assertTrue(cam.center.x.isFinite() && cam.center.y.isFinite())
        }
      }
    }
  }

  @Test fun clampViewKeepsTheOldBehaviourWhenTheAreaIsWideEnough() {
    val a = Area(100f, 0f, 128f, 80f)
    // Roomy view: the same as the old coerceIn.
    assertEquals(Vec2(110f, 6f), a.clampView(Vec2(101f, 2f), 10f, 6f))
    assertEquals(Vec2(118f, 74f), a.clampView(Vec2(127f, 79f), 10f, 6f))
    assertEquals(Vec2(115f, 40f), a.clampView(Vec2(115f, 40f), 10f, 6f))
    // Exactly as wide, wider, and a degenerate centre: the middle of the area, never an exception.
    assertEquals(114f, a.clampView(Vec2(101f, 40f), 14f, 6f).x)
    assertEquals(114f, a.clampView(Vec2(101f, 40f), 15.5f, 6f).x)
    assertEquals(40f, a.clampView(Vec2(101f, 40f), 15.5f, 50f).y)
    assertEquals(Vec2(114f, 40f), a.clampView(Vec2(Float.NaN, Float.NaN), 15.5f, 6f))
  }

  @Test fun everyAreaAcceptsEveryAspectRatio() {
    val w = World()
    val areas = listOf(w.overworld, w.crypts, w.den, w.sanctum, w.foundry, w.highroad, w.works, w.court, w.causeway, w.riftBox)
    for (a in areas) for (aspect in listOf(1.0f, 1.78f, 2.22f, 2.4f, 3.0f, 5.0f)) {
      val halfW = 12.5f * aspect / 2f
      val c = a.clampView(Vec2(a.left, a.top), halfW, 6.25f)
      assertTrue(c.x in a.left..a.right && c.y in a.top..a.bottom)
    }
  }

  // ---------------------------------------------------------------------------------------------------------------
  // 2. The Loot Filter's Off-Hand toggle.
  // ---------------------------------------------------------------------------------------------------------------

  private val gen = LootGenerator(Random(25))

  private fun item(slot: Slot, rarity: Rarity = Rarity.MAGIC, iLvl: Int = 10): Item {
    val base = LootGenerator.BASES.first { it.slot == slot && !it.signature }
    val affixes = List(rarity.minAffixes) { Affix(AffixType.ROLLABLE[it], 5) }
    return Item(gen.reserveId(), base.name, slot, rarity, iLvl, base.implicit(iLvl), affixes, base.name)
  }

  @Test fun offHandIsItsOwnSlotGroupBesideWeapon() {
    assertEquals(setOf(Slot.MAIN_HAND), SlotGroup.WEAPONS.slots)
    assertEquals(setOf(Slot.OFF_HAND), SlotGroup.OFF_HAND.slots)
    assertEquals(SlotGroup.OFF_HAND, SlotGroup.of(Slot.OFF_HAND))
    assertEquals("Off-Hand", SlotGroup.OFF_HAND.label)
    assertEquals("every slot belongs to exactly one group", Slot.entries.toSet(), SlotGroup.entries.flatMap { it.slots }.toSet())
    assertEquals(Slot.entries.size, SlotGroup.entries.sumOf { it.slots.size })
    assertTrue("on by default", SlotGroup.OFF_HAND in LootFilter().slots)
  }

  @Test fun togglingOffHandHidesOnlyOffHandGear() {
    val cls = HeroClass.PALADIN
    val off = LootFilter().toggle(SlotGroup.OFF_HAND)
    assertTrue(off.active)
    assertFalse(off.shows(item(Slot.OFF_HAND), cls))
    assertTrue("the main hand still shows", off.shows(item(Slot.MAIN_HAND), cls))
    Slot.entries.filter { it != Slot.OFF_HAND }.forEach { assertTrue(it.name, off.shows(item(it), cls)) }
    assertTrue("Relics still override", off.shows(gen.roll(9, minRarity = Rarity.RELIC, slot = Slot.OFF_HAND, parodies = false), cls))
    assertTrue("toggling back shows it again", off.toggle(SlotGroup.OFF_HAND).shows(item(Slot.OFF_HAND), cls))
    val noWeapon = LootFilter().toggle(SlotGroup.WEAPONS)
    assertTrue("Weapon off keeps off-hands", noWeapon.shows(item(Slot.OFF_HAND), cls))
    assertFalse(noWeapon.shows(item(Slot.MAIN_HAND), cls))
  }

  @Test fun offHandToggleFiltersGroundLoot() {
    val g = plainEngine(hero(level = 12))
    val shield = LootDrop(951, g.pos, item(Slot.OFF_HAND))
    val sword = LootDrop(952, g.pos, item(Slot.MAIN_HAND))
    assertTrue(g.lootVisible(shield))
    g.setLootFilter(LootFilter().toggle(SlotGroup.OFF_HAND))
    assertFalse("hidden on the ground", g.lootVisible(shield))
    assertTrue(g.lootVisible(sword))
    // The Pack fades the same items (BagGrid uses the same `shows`).
    assertFalse(g.hero.lootFilter.shows(shield.item!!, g.hero.heroClass))
  }

  @Test fun newSavesRoundTripTheOffHandToggle() {
    val off = LootFilter().toggle(SlotGroup.OFF_HAND)
    assertTrue("written under gear:", off.encode().contains("gear:"))
    assertFalse(off.encode().contains("OFF_HAND"))
    assertEquals(off, LootFilter.decode(off.encode()))
    assertEquals(LootFilter(), LootFilter.decode(LootFilter().encode()))
    assertEquals(LootFilter(slots = emptySet()), LootFilter.decode(LootFilter(slots = emptySet()).encode()))
    val h = hero(level = 5).copy(lootFilter = off)
    assertEquals(off, SaveCodec.decode(SaveCodec.encode(h))!!.lootFilter)
  }

  @Test fun olderSavesKeepShowingOffHandDrops() {
    // Every pre-Session-25 save wrote this default line: the Off-Hand toggle comes in on.
    val oldDefault = "rarity:ALL,ilvl:0,slots:WEAPONS/HELMS/CHEST/BOOTS/RINGS/AMULETS,class:OFF"
    assertEquals(LootFilter(), LootFilter.decode(oldDefault))
    assertTrue(SlotGroup.OFF_HAND in LootFilter.decode("rarity:RARE,ilvl:4,slots:WEAPONS/RINGS,class:HIGHLIGHT").slots)
    // Weapons used to cover both hands, so a hero who had hidden Weapons keeps their off-hands hidden too.
    assertEquals(setOf(SlotGroup.HELMS, SlotGroup.RINGS), LootFilter.decode("rarity:ALL,ilvl:0,slots:HELMS/RINGS,class:OFF").slots)
    assertEquals(emptySet<SlotGroup>(), LootFilter.decode("rarity:ALL,ilvl:0,slots:,class:OFF").slots)
    // No slot list at all, Session 8's hideNormal, or no filters= line: everything on.
    assertTrue(SlotGroup.OFF_HAND in LootFilter.decode("rarity:MAGIC,ilvl:3,class:OFF").slots)
    assertTrue(SlotGroup.OFF_HAND in LootFilter.decode("hideNormal").slots)
    val save = SaveCodec.encode(hero(level = 5)).lines()
      .map { if (it.startsWith("filters=")) "filters=$oldDefault" else it }.joinToString("\n")
    val back = SaveCodec.decode(save)!!
    assertEquals(LootFilter(), back.lootFilter)
    assertTrue(back.lootFilter.shows(item(Slot.OFF_HAND, Rarity.NORMAL), back.heroClass))
    val noFilterLine = SaveCodec.encode(hero(level = 5)).lines().filterNot { it.startsWith("filters=") }.joinToString("\n")
    assertEquals(LootFilter(), SaveCodec.decode(noFilterLine)!!.lootFilter)
  }

  // ---------------------------------------------------------------------------------------------------------------
  // 3. The title screen's build label.
  // ---------------------------------------------------------------------------------------------------------------

  @Test fun theBuildLabelNamesTheVersionAndCommit() {
    assertTrue(BuildInfo.VERSION, Regex("""\d+\.\d+.*""").matches(BuildInfo.VERSION))
    assertTrue(BuildInfo.COMMIT, Regex("""([0-9a-f]{7,}|nogit)(\+dirty)?""").matches(BuildInfo.COMMIT))
    assertEquals("v${BuildInfo.VERSION} · ${BuildInfo.COMMIT}", BuildInfo.LABEL)
  }
}
