package com.example.froddom

import android.view.KeyEvent
import android.view.MotionEvent
import com.example.froddom.data.HeroRepository
import com.example.froddom.data.SaveStore
import com.example.froddom.domain.CrownRune
import com.example.froddom.domain.CrownRunes
import com.example.froddom.domain.DevPreset
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.PassiveTree
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.RuneSwap
import com.example.froddom.domain.SaveCodec
import com.example.froddom.domain.SaveSlots
import com.example.froddom.domain.StatKind
import com.example.froddom.domain.Stats
import com.example.froddom.engine.Interaction
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.Vec2
import com.example.froddom.ui.AndroidPad
import com.example.froddom.ui.DrawerTab
import com.example.froddom.ui.GameKey
import com.example.froddom.ui.GameViewModel
import com.example.froddom.ui.InputMode
import com.example.froddom.ui.Modal
import com.example.froddom.ui.Pad
import com.example.froddom.ui.PadAction
import com.example.froddom.ui.PadButton
import com.example.froddom.ui.PadGrid
import com.example.froddom.ui.PadState
import com.example.froddom.ui.PadStep
import com.example.froddom.ui.inReach
import com.example.froddom.ui.jewelComparison
import java.io.File
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 109: gamepads (sticks, buttons, the menus' mark, whose hints the HUD shows), and the jewels' "In reach" and comparison. */
@OptIn(ExperimentalCoroutinesApi::class)
class Session109Test {
  private class MapStore(val map: MutableMap<String, String> = mutableMapOf()) : SaveStore {
    override suspend fun readAll(): Map<String, String> = map.toMap()
    override suspend fun update(transform: (Map<String, String>) -> Map<String, String?>) =
      transform(map.toMap()).forEach { (k, v) -> if (v == null) map.remove(k) else map[k] = v }
  }

  private var nanos = 1_000_000_000L
  private fun GameViewModel.frames(n: Int) = repeat(n) { nanos += 16_666_667L; onFrame(nanos) }

  private fun game(body: (GameViewModel) -> Unit) {
    Dispatchers.setMain(UnconfinedTestDispatcher())
    try {
      val store = MapStore()
      store.map[SaveSlots.MIGRATED_KEY] = "1"
      store.map[SaveSlots.slotKey(0)] = SaveCodec.encode(DevPreset.newHero(HeroProfile.create("TESTING43", HeroClass.PALADIN)).copy(campaignGuideSeen = true))
      body(GameViewModel(HeroRepository(store)).also { it.playSlot(0); it.frames(2) })
    } finally { Dispatchers.resetMain() }
  }

  private fun held(vararg b: PadButton) = PadState(b.sumOf { it.bit })
  private fun GameViewModel.tap(b: PadButton) { onPad(held(b)); onPad(PadState.NEUTRAL) }

  /** Out of town, with nothing to use and nobody near. */
  private fun GameViewModel.toTheWilds() = engine!!.let { g ->
    val spot = g.world.npcs.first { it.kind == NpcKind.WAYSTONE && !g.world.isTown(it.pos) }.pos
    val at = (0 until 32).map { spot + Vec2.fromAngle(it * 0.196f, 5f) }.first { g.world.walkable(spot, it) && !g.world.isTown(it) }
    g.placeHero(at)
    g.enemies.forEach { it.pos = Vec2(1f, 1f) }; g.drops.clear()
    assertFalse(g.inTown)
    assertNull(g.interaction())
  }

  // ============================================================== the sticks

  @Test fun aStickRestsInsideItsDeadzoneAndGrowsFromItsRim() {
    assertEquals(0.18f, Pad.DEADZONE, 0f)
    for ((x, y) in listOf(0f to 0f, 0.18f to 0f, 0f to -0.18f, 0.12f to 0.12f, Float.NaN to 0f)) assertEquals("$x, $y", Vec2.ZERO, Pad.stick(x, y))
    assertTrue(Pad.stick(0.19f, 0f).x in 0.001f..0.02f)
    assertEquals(0.5f, Pad.stick(0.59f, 0f).length, 0.001f)
    assertEquals(1f, Pad.stick(1f, 0f).length, 0.001f)
    assertEquals("a square stick's corner is no faster", 1f, Pad.stick(1f, 1f).length, 0.001f)
    for (i in 0 until 24) { val a = i * 0.2618f; val v = Pad.stick(Vec2.fromAngle(a, 0.7f).x, Vec2.fromAngle(a, 0.7f).y); assertTrue("the way it points is kept at $a", v.normalized().dist(Vec2.fromAngle(a)) < 0.001f) }
  }

  @Test fun theDPadMovesTooAndTheStickGoesFirst() {
    assertEquals(Vec2(1f, 0f), held(PadButton.RIGHT).move)
    assertEquals(1f, held(PadButton.RIGHT, PadButton.UP).move.length, 0.001f)
    assertEquals(Vec2.ZERO, held(PadButton.LEFT, PadButton.RIGHT).move)
    assertEquals(Vec2(0f, 0.4f), PadState(PadButton.LEFT.bit, Vec2(0f, 0.4f)).move)
    assertNull("a slight push moves no menu", PadState(left = Vec2(0.3f, 0f)).step)
    assertEquals(PadStep.DOWN, PadState(left = Vec2(0.5f, 0.8f)).step)
    assertEquals(PadStep.LEFT, held(PadButton.LEFT).step)
  }

  // ============================================================== the buttons

  @Test fun theButtonsAreTheStandardGamepadsAndDoWhatIsAsked() {
    val index = mapOf(
      PadButton.CROSS to 0, PadButton.CIRCLE to 1, PadButton.SQUARE to 2, PadButton.TRIANGLE to 3, PadButton.L1 to 4, PadButton.R1 to 5, PadButton.L2 to 6, PadButton.R2 to 7, PadButton.CREATE to 8, PadButton.OPTIONS to 9, PadButton.L3 to 10, PadButton.R3 to 11,
      PadButton.UP to 12, PadButton.DOWN to 13, PadButton.LEFT to 14, PadButton.RIGHT to 15, PadButton.TOUCHPAD to 17,
    )
    assertEquals(PadButton.entries.toSet(), index.keys)
    for ((b, i) in index) assertEquals(b.name, 1 shl i, b.bit)
    val world = mapOf(
      PadButton.CROSS to PadAction.PRIMARY, PadButton.SQUARE to PadAction.SKILL_1, PadButton.TRIANGLE to PadAction.SKILL_2, PadButton.CIRCLE to PadAction.DASH, PadButton.L1 to PadAction.FLASK, PadButton.R1 to PadAction.ATTACK,
      PadButton.L2 to PadAction.PORTAL, PadButton.R2 to PadAction.DASH, PadButton.OPTIONS to PadAction.PAUSE, PadButton.CREATE to PadAction.MINIMAP, PadButton.R3 to PadAction.MINIMAP, PadButton.L3 to PadAction.CYCLE_LOOT, PadButton.TOUCHPAD to PadAction.PACK,
    )
    for (b in PadButton.entries) assertEquals(b.name, world[b], Pad.action(b, menu = false))
    assertEquals(PadAction.CONFIRM, Pad.action(PadButton.CROSS, menu = true))
    assertEquals(PadAction.BACK, Pad.action(PadButton.CIRCLE, menu = true))
    assertEquals(PadAction.PAUSE, Pad.action(PadButton.OPTIONS, menu = true))
    for (b in listOf(PadButton.SQUARE, PadButton.TRIANGLE, PadButton.L2, PadButton.R2)) assertNull("no skill from a menu: $b", Pad.action(b, menu = true))
  }

  @Test fun everyHudButtonWearsItsBadges() {
    assertEquals(listOf(PadButton.CROSS, PadButton.R1), Pad.badges(PadAction.ATTACK))
    assertEquals(listOf(PadButton.SQUARE), Pad.badges(PadAction.SKILL_1))
    assertEquals(listOf(PadButton.TRIANGLE), Pad.badges(PadAction.SKILL_2))
    assertEquals(listOf(PadButton.CIRCLE, PadButton.R2), Pad.badges(PadAction.DASH))
    assertEquals(listOf("L1"), Pad.badges(PadAction.FLASK).map { it.label })
    assertEquals(listOf("L2"), Pad.badges(PadAction.PORTAL).map { it.label })
  }

  @Test fun theStickWalksTheHeroAtItsOwnPace() = game { vm ->
    vm.toTheWilds()
    val g = vm.engine!!
    val from = g.pos
    fun walk(push: Float): Float { g.placeHero(from); vm.onPad(Pad.state(0, push, 0f, 0f, 0f)); vm.frames(12); vm.onPad(PadState.NEUTRAL); return g.pos.dist(from) }
    val full = maxOf(walk(1f), walk(-1f))
    assertTrue("walked $full", full > 0.4f)
    assertTrue(maxOf(walk(0.5f), walk(-0.5f)) in 0.01f..full * 0.8f)
    assertEquals(0f, walk(0.15f), 0f)
    val rest = g.pos
    vm.frames(5)
    assertEquals("let go, the hero stands", rest, g.pos)
  }

  @Test fun theButtonsPlayTheGame() = game { vm ->
    vm.toTheWilds()
    val g = vm.engine!!
    fun cooling(s: com.example.froddom.domain.SkillSlot) = g.cooldownFraction(s) > 0f
    vm.tap(PadButton.SQUARE); assertTrue(cooling(com.example.froddom.domain.SkillSlot.SKILL_1))
    vm.tap(PadButton.TRIANGLE); assertTrue(cooling(com.example.froddom.domain.SkillSlot.SKILL_2))
    vm.tap(PadButton.CIRCLE); assertTrue(cooling(com.example.froddom.domain.SkillSlot.DASH))
    vm.onPad(held(PadButton.R1)); vm.frames(2); assertTrue(cooling(com.example.froddom.domain.SkillSlot.ATTACK)); vm.onPad(PadState.NEUTRAL)
    vm.tap(PadButton.CREATE); assertTrue("Session 111: the big map first", vm.automapOpen)
    vm.tap(PadButton.CREATE); assertFalse("then none", vm.automapOpen || vm.settings.minimap)
    vm.tap(PadButton.CREATE); assertTrue(vm.settings.minimap)
    vm.tap(PadButton.OPTIONS); assertTrue(vm.state.value.paused)
    vm.tap(PadButton.OPTIONS); assertFalse(vm.state.value.paused)
    vm.tap(PadButton.OPTIONS); vm.tap(PadButton.CIRCLE); assertFalse("the Circle goes back", vm.state.value.paused)
    vm.tap(PadButton.TOUCHPAD); assertEquals(Modal.DRAWER, vm.state.value.modal)
    val tab = vm.state.value.drawerTab
    vm.tap(PadButton.R1); assertEquals(DrawerTab.entries[tab.ordinal + 1], vm.state.value.drawerTab)
    vm.tap(PadButton.L1); assertEquals(tab, vm.state.value.drawerTab)
    vm.tap(PadButton.CIRCLE); assertEquals(Modal.NONE, vm.state.value.modal)
    val npcs = g.world.npcs.size
    vm.tap(PadButton.L2); vm.frames(60)
    assertTrue("a Town Portal stands", g.world.npcs.size > npcs || g.world.npcs.any { it.kind == NpcKind.FIELD_PORTAL || it.kind == NpcKind.TOWN_PORTAL })
  }

  @Test fun theFlaskIsDrunk() = game { vm ->
    vm.toTheWilds()
    val g = vm.engine!!
    repeat(40) { if (g.hp == g.stats.maxHp.toFloat()) g.hurtHero(g.stats.maxHp * 0.4f, null) } // one may be blocked
    assertTrue(g.hp < g.stats.maxHp)
    val had = g.hero.flask.charges
    vm.tap(PadButton.L1)
    assertEquals(had - 1, g.hero.flask.charges)
  }

  @Test fun theCrossUsesWhatIsBesideTheHeroAndElseStrikes() = game { vm ->
    val g = vm.engine!!
    val elder = g.world.npcs.first { it.kind == NpcKind.ELDER }
    g.placeHero(elder.pos + Vec2(0f, 0.6f))
    assertEquals(elder, (g.interaction() as Interaction.WithNpc).npc)
    vm.onPad(held(PadButton.CROSS)); vm.frames(1)
    assertEquals(Modal.ELDER, vm.state.value.modal)
    assertTrue(vm.hud.crossUses)
    vm.tap(PadButton.CIRCLE); vm.frames(2)
    assertEquals("the Circle closes and does not dash", Modal.NONE to 0f, vm.state.value.modal to g.cooldownFraction(com.example.froddom.domain.SkillSlot.DASH))
    vm.toTheWilds()
    vm.onPad(held(PadButton.CROSS)); vm.frames(2)
    assertTrue(g.cooldownFraction(com.example.froddom.domain.SkillSlot.ATTACK) > 0f)
    assertFalse(vm.hud.crossUses)
  }

  // ============================================================== whose hints

  @Test fun theHintsFollowTheHand() = game { vm ->
    assertEquals(InputMode.TOUCH, vm.inputMode)
    vm.onPad(Pad.state(0, 0.1f, 0.1f, 0f, 0f)); assertEquals("a stick at rest is no hand", InputMode.TOUCH, vm.inputMode)
    vm.tap(PadButton.L1); assertEquals(InputMode.GAMEPAD, vm.inputMode)
    vm.padSetDown(); assertEquals("a touch", InputMode.TOUCH, vm.inputMode)
    vm.onPad(Pad.state(0, 0.9f, 0f, 0f, 0f)); assertEquals(InputMode.GAMEPAD, vm.inputMode)
    vm.onPad(PadState.NEUTRAL); assertEquals("letting go changes nothing", InputMode.GAMEPAD, vm.inputMode)
    vm.desktopControls = true
    assertEquals(InputMode.GAMEPAD, vm.inputMode)
    vm.onKey(GameKey.MAP, down = true); assertEquals("a key", InputMode.MOUSE, vm.inputMode)
  }

  // ============================================================== Android

  @Test fun androidsKeysAndAxesMakeTheSamePad() {
    var now = PadState.NEUTRAL
    val pad = AndroidPad { now = it }
    val keys = mapOf(
      KeyEvent.KEYCODE_BUTTON_A to PadButton.CROSS, KeyEvent.KEYCODE_BUTTON_B to PadButton.CIRCLE, KeyEvent.KEYCODE_BUTTON_X to PadButton.SQUARE, KeyEvent.KEYCODE_BUTTON_Y to PadButton.TRIANGLE,
      KeyEvent.KEYCODE_BUTTON_L1 to PadButton.L1, KeyEvent.KEYCODE_BUTTON_R1 to PadButton.R1, KeyEvent.KEYCODE_BUTTON_L2 to PadButton.L2, KeyEvent.KEYCODE_BUTTON_R2 to PadButton.R2,
      KeyEvent.KEYCODE_BUTTON_SELECT to PadButton.CREATE, KeyEvent.KEYCODE_BUTTON_START to PadButton.OPTIONS, KeyEvent.KEYCODE_DPAD_LEFT to PadButton.LEFT,
    )
    for ((k, b) in keys) { assertTrue(pad.key(k, true)); assertEquals(held(b), now); pad.key(k, false); assertTrue(now.neutral) }
    assertFalse("the volume keys stay Android's", pad.key(KeyEvent.KEYCODE_VOLUME_UP, true))
    fun axes(vararg a: Pair<Int, Float>) = a.toMap().let { m -> pad.motion { m[it] ?: 0f } }
    axes(MotionEvent.AXIS_X to 0.1f, MotionEvent.AXIS_Y to -0.1f); assertTrue(now.neutral)
    axes(MotionEvent.AXIS_X to 1f, MotionEvent.AXIS_RZ to -1f); assertEquals(Vec2(1f, 0f) to Vec2(0f, -1f), now.left to now.right)
    axes(MotionEvent.AXIS_HAT_Y to -1f, MotionEvent.AXIS_RTRIGGER to 0.9f); assertEquals(held(PadButton.UP, PadButton.R2), now)
    pad.key(KeyEvent.KEYCODE_BUTTON_R2, true); axes(); assertTrue("one of the two still says so", now.held(PadButton.R2))
    pad.letGo(); assertTrue(now.neutral)
  }

  // ============================================================== the menus

  private fun box(x: Int, y: Int, w: Int = 40, h: Int = 40) = PadGrid.Box(x.toFloat(), y.toFloat(), (x + w).toFloat(), (y + h).toFloat())

  @Test fun theMarkGoesWhereItIsSent() {
    val grid = (0 until 12).map { box(it % 4 * 50, it / 4 * 50) }
    fun from(i: Int, s: PadStep) = PadGrid.next(grid[i], s, grid)
    assertEquals(6, from(5, PadStep.RIGHT)); assertEquals(4, from(5, PadStep.LEFT)); assertEquals(1, from(5, PadStep.UP)); assertEquals(9, from(5, PadStep.DOWN))
    assertNull(from(3, PadStep.RIGHT)); assertNull(from(0, PadStep.UP))
    val wide = listOf(box(0, 200, 90), box(110, 200, 90))
    assertEquals("the button under the column", 1, PadGrid.next(grid[11], PadStep.DOWN, wide))
    assertEquals(0, PadGrid.next(grid[8], PadStep.DOWN, wide))
    assertEquals("back up to the row above it", 11, PadGrid.next(wide[1], PadStep.UP, grid)?.let { if (it in 10..11) 11 else it })
    // The pause menu: Left from the wider button of the second row is not Up.
    val rows = listOf(box(341, 221, 154, 44), box(507, 221, 168, 44), box(416, 279, 212, 42), box(640, 279, 223, 42))
    assertNull(PadGrid.next(rows[2], PadStep.LEFT, rows))
    assertEquals(3, PadGrid.next(rows[2], PadStep.RIGHT, rows)); assertEquals(2, PadGrid.next(rows[0], PadStep.DOWN, rows))
    assertEquals(2, PadGrid.nearest(box(104, 3), grid))
    assertNull(PadGrid.nearest(box(0, 0), emptyList()))
  }

  /** A pad knows only what is made with `PadNav.kt`'s own modifiers. */
  @Test fun everythingToTapOrScrollIsKnownToThePad() {
    val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "CLAUDE.md").exists() && File(it, "gradle.properties").exists() }
    val files = File(root, "shared/src/commonMain/kotlin/com/example/froddom/ui").walk().filter { it.extension == "kt" && it.name != "PadNav.kt" }.toList()
    assertTrue(files.size > 30)
    val own = Regex("""foundation\.(clickable|verticalScroll|horizontalScroll)\b""")
    for (f in files) assertFalse("${f.name} takes Compose's own", own.containsMatchIn(f.readText()))
  }

  // ============================================================== the jewels

  private fun rune(id: Long, kind: CrownRune, rarity: Rarity = Rarity.RARE) = CrownRunes.roll(kind, 28, rarity, id, Random(id.toInt()))
  private val ways = listOf("jm", "jl").map { PassiveTree.socket(it)!! }
  private val hero = HeroState(
    HeroProfile.create("Tester", HeroClass.PALADIN), level = 50, passives = ways.flatMap { s -> s.within.filter { it.keystone == null }.map { it.id } + s.beside.first().let { k -> PassiveTree.nodes.first { it.keystone == k }.id } }.toSet(),
    nextItemId = 500, runes = mapOf("jm" to rune(1, CrownRune.CRIMSON_VALOR)),
  )

  @Test fun inReachHasAHeadingAndALineForEachBonus() {
    assertEquals(listOf("In reach (+19%):", "+1 Flat Damage", "+2% Damage"), inReach(19, Stats(flatDamage = 1, damagePct = 2)))
    assertEquals(listOf("In reach (+20%):", "Nothing yet"), inReach(20, Stats.ZERO))
    val gale = rune(2, CrownRune.EMERALD_GALE)
    val extra = CrownRunes.amplified(ways[0], gale, hero.passives, hero.passiveRanks)
    assertEquals(1 + extra.lines().size, inReach(gale.amplify, extra).size)
    assertTrue(extra.lines().size > 1)
  }

  @Test fun theTwoCardsTellTheWholeSwapOnce() {
    val sockets = RuneSwap.sockets(hero)
    assertEquals(2, sockets.size)
    for ((i, socket) in sockets.withIndex()) for (kind in CrownRune.entries) {
      val picked = rune(10L + kind.ordinal, kind)
      val c = jewelComparison(hero, picked, socket, sockets)
      assertEquals("Socket ${i + 1}/2", c.place)
      assertEquals("Socketed" to "Selected", c.socketed.heading to c.selected.heading)
      assertEquals(hero.runes[socket.id] to picked, c.socketed.item to c.selected.item)
      assertEquals(RuneSwap.gives(hero, socket, hero.runes[socket.id]).lines().map { it.text }, c.socketed.lines.map { it.text })
      assertEquals(RuneSwap.gives(hero, socket, picked).lines().map { it.text }, c.selected.lines.map { it.text })
      // Every change is on one of the cards, once, and there are no others.
      val delta = RuneSwap.delta(hero, socket, picked).lines()
      val told = (c.socketed.lines + c.selected.lines).filter { it.change != 0 }
      assertEquals(delta.map { it.kind.label to it.value }.sortedBy { it.toString() }, told.map { l -> StatKind.entries.first { l.text.endsWith((if (it.percent) "% " else " ") + it.label) && l.percent == it.percent }.label to l.change }.sortedBy { it.toString() })
      assertTrue("what is only lost is red on the set jewel's card", c.socketed.lines.all { it.change <= 0 })
      for (l in told) assertTrue(l.changeText, l.changeText.startsWith(if (l.change > 0) "+" else "-") && l.changeText.endsWith("%") == l.percent)
    }
  }

  @Test fun oneSocketHasNothingToTurnToAndAnEmptyOneIsAllGain() {
    val bare = hero.copy(runes = emptyMap())
    val c = jewelComparison(bare, rune(3, CrownRune.SAPPHIRE_LANTERN), ways[0], listOf(ways[0]))
    assertNull(c.place)
    assertNull(c.socketed.item)
    assertTrue(c.socketed.lines.isEmpty() && c.selected.lines.isNotEmpty() && c.selected.lines.all { it.change > 0 })
    val same = jewelComparison(hero, hero.runes["jm"]!!.copy(id = 77), ways[0], ways)
    assertTrue("its double changes nothing", (same.socketed.lines + same.selected.lines).all { it.change == 0 && it.changeText == "" })
  }
}
