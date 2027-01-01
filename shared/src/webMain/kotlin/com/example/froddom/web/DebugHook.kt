package com.example.froddom.web

import com.example.froddom.data.FlatJson.quote
import com.example.froddom.engine.Interaction
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.VisionPrint
import com.example.froddom.engine.World
import com.example.froddom.ui.GameViewModel
import kotlin.math.roundToInt

/**
 * Session 24: a read-only `window.froddom.state()` for automated browser checks and bug reports. It returns JSON
 * describing what is on screen (screen, modal, zone, hero, the context prompt, nearby foes, NPCs, crates and drops with their
 * screen coordinates in CSS px). It cannot change anything in the game.
 */
internal fun installDebugHook(vm: GameViewModel) = exposeState({ snapshot(vm) }, ::prints, ::apexPrint)

/** Session 100: `window.froddom.visions()`: every star's [VisionPrint], grown afresh here, by its id. It takes a few seconds and touches nothing of the game. */
private fun prints(): String {
  val world = World(5)
  return com.example.froddom.domain.StarChart.grown.joinToString(",", "{", "}") { "${quote(it.id)}:${quote(VisionPrint.of(it, world))}" }
}

/** Session 103: `window.froddom.apexPrint()`: the same of the Celestial Apex, which is no star. */
private fun apexPrint(): String = VisionPrint.of(com.example.froddom.domain.Apex.vision, World(5))

private val LANDMARKS = setOf(
  NpcKind.WAYSTONE, NpcKind.SHRINE, NpcKind.CELLAR_DOOR, NpcKind.LAIR_PORTAL, NpcKind.BLIGHT_TOTEM, NpcKind.GILDED_CHEST, NpcKind.CRYPT_ENTRANCE,
)

private fun snapshot(vm: GameViewModel): String {
  val st = vm.state.value
  val g = vm.engine
  val cam = vm.camera
  val dpr = devicePixelRatio()
  fun scr(x: Float, y: Float) = if (cam == null) "null" else "[${(cam.sx(x) / dpr).roundToInt()},${(cam.sy(y) / dpr).roundToInt()}]"
  val parts = mutableListOf(
    "\"screen\":${quote(st.screen.name)}", "\"modal\":${quote(st.modal.name)}", "\"drawer\":${quote(st.drawerTab.name)}", "\"paused\":${st.paused}", "\"tick\":${vm.frameTick}", "\"idling\":${vm.idling.value}",
    "\"desktopControls\":${vm.desktopControls}", "\"input\":${quote(vm.inputMode.name)}",
    // Session 109: where a gamepad's mark stands, in CSS px.
    "\"padMark\":${vm.padMark?.takeIf { vm.padActive }?.let { r -> "[${(r.left / dpr).roundToInt()},${(r.top / dpr).roundToInt()},${(r.width / dpr).roundToInt()},${(r.height / dpr).roundToInt()}]" } ?: "null"}", "\"minimap\":${vm.settings.minimap}", "\"unit\":${cam?.let { it.unit / dpr } ?: 0f}",
    // Session 101: the camera's middle, its scale in canvas pixels, and where the world's corner lies.
    "\"cam\":${cam?.let { "[${it.center.x},${it.center.y},${it.unit},${it.sx(0f)},${it.sy(0f)}]" } ?: "null"}", "\"slots\":[${st.slots.joinToString(",") { h -> h?.profile?.name?.let(::quote) ?: "null" }}]",
    "\"settings\":{\"sound\":${vm.settings.sound},\"shake\":${vm.settings.screenShake},\"volume\":${vm.settings.volumePercent},\"focusPause\":${vm.settings.pauseOnFocusLoss},\"orientation\":${quote(vm.settings.orientation.name)},\"graphics\":${quote(vm.settings.graphics.name)},\"showFps\":${vm.settings.showFps}}", "\"meter\":${vm.meter.reading?.let { "{\"fps\":${it.fps},\"frame\":${it.frameMs},\"sim\":${it.simMs},\"draw\":${it.drawMs}}" } ?: "null"}",
    "\"audio\":{\"context\":${quote(com.example.froddom.audio.PlatformSoundOutput.contextState())},\"started\":${vm.sound.started},\"last\":${vm.sound.lastCue?.name?.let(::quote) ?: "null"}}",
    "\"banner\":${quote(st.banner ?: "")},\"bannerSub\":${quote(st.bannerSub ?: "")},\"town\":${st.screen == com.example.froddom.ui.Screen.GAME && vm.hud.town},\"place\":${quote(vm.hud.place)},\"toasts\":[${st.toasts.joinToString(",") { quote(it.text) }}]",
  )
  if (g != null) {
    val i = g.interaction()
    val fog = g.fog()
    parts += "\"map\":{\"open\":${vm.automapOpen},\"view\":${quote(vm.mapView.name)},\"explored\":${fog.explored},\"cells\":${fog.cells.size}," +
      "\"landmarks\":[" + g.world.npcs.filter { g.world.areaAt(it.pos) == fog.area && it.kind in LANDMARKS }
        .joinToString(",") { "{\"kind\":${quote(it.kind.name)},\"x\":${it.pos.x},\"y\":${it.pos.y},\"seen\":${fog.seenAt(it.pos)}}" } + "]," +
      "\"road\":[" + (if (g.world.areaAt(g.pos) == g.world.overworld) g.world.trail else g.world.regionMap(g.zone)?.mainRoad.orEmpty().flatMap { it.path })
        .joinToString(",") { "[${it.x},${it.y}]" } + "]}"
    val shake = com.example.froddom.engine.ScreenShake.current(vm.settings.screenShake, g.time, g.pos, g.effects, g.floats)
    parts += "\"shakeOffset\":[${shake.x},${shake.y}]"
    parts += "\"floats\":[" + g.floats.joinToString(",") { "{\"text\":${quote(it.text)},\"kind\":${quote(it.kind.name)},\"age\":${it.age},\"alpha\":${it.alpha}}" } + "]"
    parts += listOf(
      "\"zone\":${quote(g.zone.name)}", "\"hero\":{\"name\":${quote(g.hero.profile.name)},\"level\":${g.hero.level},\"hp\":${g.hp.roundToInt()}," +
        "\"x\":${g.pos.x},\"y\":${g.pos.y},\"screen\":${scr(g.pos.x, g.pos.y)},\"pose\":${quote(com.example.froddom.ui.heroPose(g).name)},\"bag\":${g.hero.bag.size},\"flask\":[${g.hero.flask.charges},${g.hero.maxFlask}],\"powers\":[${g.powers.joinToString(",") { quote(it.name) }}],\"gold\":${g.hero.gold}}",
      "\"interact\":" + (i?.let { "{\"label\":${quote(it.label)},\"more\":${(it as? Interaction.PickUp)?.more ?: 0},\"target\":${vm.lootTarget?.item?.name?.let(::quote) ?: "null"},\"cycles\":${vm.hud.lootCycles}}" } ?: "null"),
      "\"wanderers\":[" + g.wanderers().joinToString(",") { "{\"type\":${quote(it.type.name)},\"zone\":${quote(it.type.zone.name)},\"x\":${it.pos.x},\"y\":${it.pos.y}}" } + "]",
      "\"foes\":[" + g.enemies.filter { it.alive && it.pos.dist(g.pos) < 14f }.sortedBy { it.pos.dist(g.pos) }.take(12)
        .joinToString(",") { "{\"type\":${quote(it.type.name)},\"level\":${it.level},\"art\":${quote(com.example.froddom.ui.CreatureArt.of(it).sprite.base)},\"champion\":${it.isChampion},\"elite\":${it.isElite},\"bar\":${it.showsHealthBar},\"pips\":[${it.statusPips.joinToString(",") { p -> "[" + quote(p.kind.name) + "," + p.stacks + "]" }}],\"dist\":${it.pos.dist(g.pos)},\"screen\":${scr(it.pos.x, it.pos.y)}}" } + "]",
      "\"drops\":[" + g.drops.filter { it.item != null && it.pos.dist(g.pos) < 14f }
        .joinToString(",") { "{\"name\":${quote(it.item!!.name)},\"rarity\":${quote(it.item!!.rarity.name)},\"rareBase\":${it.item!!.isRareBase},\"riftBase\":${it.item!!.isRiftBase},\"shown\":${g.lootVisible(it)},\"x\":${it.pos.x},\"y\":${it.pos.y},\"dist\":${it.pos.dist(g.pos)},\"screen\":${scr(it.pos.x, it.pos.y)}}" } + "]",
      "\"npcs\":[" + g.world.npcs.filter { it.pos.dist(g.pos) < 14f }
        .joinToString(",") { "{\"kind\":${quote(it.kind.name)},\"screen\":${scr(it.pos.x, it.pos.y)}}" } + "]",
      // Session 39: the timed floor traps near the hero, which side cellars are Trial Gauntlets, Vane's phase and the hazards in play.
      "\"traps\":[" + g.world.traps.filter { it.center.dist(g.pos) < 24f }
        .joinToString(",") { "{\"kind\":${quote(it.kind.name)},\"phase\":${quote(it.phaseAt(g.time).name)},\"pattern\":${quote(it.pattern?.name ?: "")},\"row\":${it.row},\"col\":${it.col},\"stage\":${it.stage},\"bank\":${it.bank},\"x\":${it.center.x},\"y\":${it.center.y},\"box\":[${it.box.left},${it.box.top},${it.box.right},${it.box.bottom}],\"screen\":${scr(it.center.x, it.center.y)}}" } + "]",
      "\"trials\":[" + g.world.cellars.joinToString(",") { "{\"zone\":${quote(it.zone.name)},\"trial\":${g.world.isTrial(it)},\"course\":${courseJson(g.world.cellarCourse(it))}}" } + "]",
      // Session 42: the fixed dog-leg gauntlets' centre lines.
      "\"courses\":{\"causeway\":${courseJson(g.world.causewayCourse)},\"court\":${courseJson(g.world.courtCourse)},\"proving\":[${g.world.provingCourses.joinToString(",") { courseJson(it) }}]}",
      // Session 43: the TESTING43 hero's Proving Ground.
      "\"proving\":{\"tester\":${g.hero.provingGround},\"blocker\":${quote(g.provingBlocker() ?: "")},\"guards\":[${g.provingGuards().joinToString(",") { "{\"x\":${it.pos.x},\"y\":${it.pos.y},\"alive\":${it.alive}}" }}]}",
      // Session 45: Act II: the Descent Stair, Quests V and VI, Pip's escort and the gloom, Krag's geode ward; and the trap program phase.
      "\"act2\":" + g.hero.act2.let { a ->
        "{\"descentOpen\":${a.descentOpen},\"lantern\":${quote(a.lantern.name)},\"ambushes\":${a.ambushes},\"galleries\":${quote(a.galleries.name)},\"geodes\":${a.geodes},\"kragSlain\":${a.kragSlain}," +
          "\"escort\":${g.escort?.let { e -> "{\"x\":${e.pos.x},\"y\":${e.pos.y},\"hp\":${e.hp.roundToInt()},\"waypoint\":${e.waypoint},\"ambush\":${e.ambush},\"walking\":${e.walking},\"flareUsed\":${e.flareUsed},\"flare\":${e.flareProgress(g.time) ?: -1f}}" } ?: "null"}," +
          "\"inGloom\":${g.inGloom},\"kragWarded\":${g.kragWarded()},\"liveGeodes\":${g.geodes().count { it.alive }}," +
          // Session 49: Quests VII and VIII, the hero's portal and the item ceiling.
          "\"mycelium\":${quote(a.mycelium.name)},\"valves\":${a.valves},\"canalDrained\":${g.world.canalDrained},\"throne\":${quote(a.throne.name)},\"tendrils\":${g.tendrils().count { it.alive }}," +
          "\"vespera\":{\"alive\":${g.vespera.alive},\"awake\":${g.vespera.awake},\"warded\":${g.vesperaWarded()},\"phase\":${g.vesperaPhase()},\"hp\":${g.vespera.hp.roundToInt()}}," +
          // Session 52: Quest IX's Gorrath and his key (Session 89), the way to the Throne, the Void-Surge, and what Vespera wears.
          // Session 79: the Runesaw Halls.
          "\"halls\":${quote(a.halls.name)},\"brakes\":${a.brakes},\"hrungarSlain\":${a.hrungarSlain},\"lowerGateOpen\":${a.lowerGateOpen},\"hallsGarrison\":${g.hallsGarrison().count { it.alive }}," +
          "\"vaults\":${quote(a.vaults.name)},\"relicKey\":${a.relicKey},\"gorrath\":${g.rootWarden.let { "{\"alive\":${it.alive},\"x\":${it.pos.x},\"y\":${it.pos.y},\"state\":${quote(it.state.name)},\"stop\":${it.roundStop}}" }},\"throneOpen\":${a.throneOpen},\"surge\":${g.voidSurge()}," +
          "\"vesperaSprite\":${quote(com.example.froddom.ui.CreatureArt.of(g.vespera).sprite.base)},\"vesperaState\":${quote(g.vespera.state.name)},\"vesperaFacing\":${g.vespera.facing}," +
          "\"slowed\":{\"toxin\":${g.toxinTimer},\"pulse\":${g.pulseSlowTimer}}," +
          // Session 51: each valve's sprite, Pip's farewell, Krag's whereabouts and which regions the waystone can reset.
          "\"valveSprites\":[${(0 until com.example.froddom.domain.Act2State.VALVES).joinToString(",") { quote(com.example.froddom.ui.SpriteId.valve(a.valveTurned(it)).base) }}]," +
          "\"farewell\":${g.pipFarewell != null},\"krag\":{\"alive\":${g.krag.alive},\"x\":${g.krag.pos.x},\"y\":${g.krag.pos.y},\"state\":${quote(g.krag.state.name)}," +
          // Session 58: his health, what he is winding up, the waves called, the stagger, and his beetles.
          "\"hp\":${g.krag.hp.roundToInt()},\"maxHp\":${g.krag.maxHp.roundToInt()},\"attack\":${quote(g.krag.pendingAttack?.name ?: "")},\"waves\":[${g.krag.thresholdsCrossed.joinToString(",")}],\"staggered\":${g.krag.staggered}," +
          "\"sprite\":${quote(com.example.froddom.ui.CreatureArt.of(g.krag).sprite.base)}," +
          "\"screen\":${scr(g.krag.pos.x, g.krag.pos.y)},\"brood\":[${g.kragBrood().joinToString(",") { "{\"x\":${it.pos.x},\"y\":${it.pos.y}}" }}]}," +
          "\"resettable\":[${com.example.froddom.domain.ResetArea.entries.filter { g.areaUnlocked(it) }.joinToString(",") { quote(it.name) }}]," +
          "\"vesperaSlain\":${a.vesperaSlain},\"portalHub\":${if (g.world.returnPortalTo == null) "null" else quote(g.portalHub)},\"itemCeiling\":${g.hero.itemCeiling},\"passives\":${g.hero.passives.size}}"
      },
      // Session 60: Act III's quest, the hub a save wakes in, whether the hero stands safe, and the track traps near by.
      "\"act3\":" + g.hero.act3.let { a ->
        "{\"liftOpen\":${com.example.froddom.domain.Act3State.liftOpen(g.hero)},\"ascended\":${a.ascended},\"ascent\":${quote(a.ascent.name)},\"beacons\":[${(0 until com.example.froddom.domain.Act3State.BEACONS).joinToString(",") { a.beaconLit(it).toString() }}]," +
          "\"captainSlain\":${a.captainSlain},\"resumeAt\":${quote(g.hero.resumeAt.name)},\"haven\":${g.inHaven},\"garrison\":${g.garrison().count { it.alive }}," +
          // Session 61: the Clockwork Belfry, Quest XI and Corvus.
          "\"gateOpen\":${a.belfryOpen},\"climbed\":${a.climbed},\"chime\":${quote(a.chime.name)},\"bells\":[${(0 until com.example.froddom.domain.Act3State.BELLS).joinToString(",") { a.bellStilled(it).toString() }}],\"wakeHub\":${quote(g.wakeHub.name)}," +
          "\"belfryGarrison\":${g.belfryGarrison().count { it.alive }},\"corvus\":" + g.corvus.let { c ->
            "{\"alive\":${c.alive},\"x\":${c.pos.x},\"y\":${c.pos.y},\"hp\":${c.hp.roundToInt()},\"maxHp\":${c.maxHp.roundToInt()},\"state\":${quote(c.state.name)},\"attack\":${quote(c.pendingAttack?.name ?: "")},\"sprite\":${quote(com.example.froddom.ui.CreatureArt.of(c).sprite.base)},\"screen\":${scr(c.pos.x, c.pos.y)}}"
          } +
          // Session 65: the Summit, Quest XII and Archon Solarius.
          ",\"mews\":${quote(a.mews.name)},\"coloursStruck\":${a.coloursStruck},\"hold\":${g.standardHold?.let { h -> "{\"progress\":${h.progress},\"waves\":${h.waves},\"held\":${h.held},\"foes\":${g.holdFoes().size}}" } ?: "null"},\"ysoldeSlain\":${a.ysoldeSlain},\"mewsOpen\":${a.mewsOpen},\"mewsGarrison\":${g.mewsGarrison().count { it.alive }}" + // Session 79
          ",\"summitOpen\":${a.summitOpen},\"summited\":${a.summited},\"crown\":${quote(a.crown.name)},\"solariusSlain\":${a.solariusSlain},\"summitGarrison\":${g.summitGarrison().count { it.alive }}," +
          "\"sentinels\":${g.liveSentinels().size},\"solarius\":" + g.solarius.let { c ->
            "{\"alive\":${c.alive},\"x\":${c.pos.x},\"y\":${c.pos.y},\"hp\":${c.hp.roundToInt()},\"maxHp\":${c.maxHp.roundToInt()},\"phase\":${if (c.phaseSeen >= 2) 2 else 1},\"awake\":${c.awake},\"attack\":${quote(c.pendingAttack?.name ?: "")},\"sprite\":${quote(com.example.froddom.ui.CreatureArt.of(c).sprite.base)},\"screen\":${scr(c.pos.x, c.pos.y)}}}"
          }
      },
      // Session 69: the Starfall Sanctum, Quest XIII and Star-Seer Aelira.
      "\"act4\":" + g.hero.act4.let { a ->
        "{\"bridgeOpen\":${com.example.froddom.domain.Act4State.bridgeOpen(g.hero)},\"entered\":${a.entered},\"fragments\":${quote(a.fragments.name)},\"aeliraSlain\":${a.aeliraSlain},\"roadOpen\":${a.sanctumCleared}," +
          "\"keepers\":${g.starfallKeepers().count { it.alive }},\"wells\":${g.hazards.count { it.kind == com.example.froddom.engine.HazardKind.ASTRAL_WELL }},\"stars\":${g.hazards.count { it.kind == com.example.froddom.engine.HazardKind.STARFALL }},\"aelira\":" + g.aelira.let { c ->
            "{\"alive\":${c.alive},\"x\":${c.pos.x},\"y\":${c.pos.y},\"hp\":${c.hp.roundToInt()},\"maxHp\":${c.maxHp.roundToInt()},\"phase\":${if (c.phaseSeen >= 2) 2 else 1},\"awake\":${c.awake},\"attack\":${quote(c.pendingAttack?.name ?: "")},\"sprite\":${quote(com.example.froddom.ui.CreatureArt.of(c).sprite.base)},\"screen\":${scr(c.pos.x, c.pos.y)}}"
          } +
          // Session 70: the Astral Causeway, Quest XIV and Lord Malakor.
          ",\"causeway\":${a.causeway},\"warden\":${quote(a.warden.name)},\"malakorSlain\":${a.malakorSlain},\"gateOpen\":${a.roadCleared},\"garrison\":${g.roadGarrison().count { it.alive }}," +
          "\"fissures\":${g.hazards.count { it.kind == com.example.froddom.engine.HazardKind.VOID_FISSURE }},\"rifts\":${g.hazards.count { it.kind == com.example.froddom.engine.HazardKind.VOID_RIFT }}," +
          "\"bolts\":${g.hazards.count { it.kind == com.example.froddom.engine.HazardKind.VOID_BOLT }},\"malakor\":" + g.malakor.let { c ->
            "{\"alive\":${c.alive},\"x\":${c.pos.x},\"y\":${c.pos.y},\"hp\":${c.hp.roundToInt()},\"maxHp\":${c.maxHp.roundToInt()},\"phase\":${if (c.phaseSeen >= 2) 2 else 1},\"awake\":${c.awake},\"attack\":${quote(c.pendingAttack?.name ?: "")},\"sprite\":${quote(com.example.froddom.ui.CreatureArt.of(c).sprite.base)},\"screen\":${scr(c.pos.x, c.pos.y)}}"
          } +
          // Session 71: the Star-Crown Observatory, Quest XV, Aurelion and the Astral Tempest.
          ",\"observatory\":${a.observatory},\"crown\":${quote(a.crown.name)},\"aurelionSlain\":${a.aurelionSlain},\"astralMinions\":${g.liveAstralMinions().size}," +
          "\"beams\":${g.hazards.count { it.kind == com.example.froddom.engine.HazardKind.STAR_BEAM }},\"fists\":${g.hazards.count { it.kind == com.example.froddom.engine.HazardKind.HEAVEN_FIST }}," +
          "\"tempest\":" + (g.tempest?.let { t -> "{\"raging\":${t.raging},\"age\":${t.age},\"left\":${t.left},\"x\":${t.dome.x},\"y\":${t.dome.y},\"sheltered\":${t.shelters(g.pos)},\"screen\":${scr(t.dome.x, t.dome.y)}}" } ?: "null") +
          ",\"aurelion\":" + g.aurelion.let { c ->
            "{\"alive\":${c.alive},\"x\":${c.pos.x},\"y\":${c.pos.y},\"hp\":${c.hp.roundToInt()},\"maxHp\":${c.maxHp.roundToInt()},\"phase\":${if (c.phaseSeen >= 2) 2 else 1},\"awake\":${c.awake},\"storming\":${c.storming},\"attack\":${quote(c.pendingAttack?.name ?: "")},\"sprite\":${quote(com.example.froddom.ui.CreatureArt.of(c).sprite.base)},\"screen\":${scr(c.pos.x, c.pos.y)}}}"
          }
      },
      "\"tracks\":[" + g.world.tracks.filter { it.center.dist(g.pos) < 24f }.joinToString(",") { t ->
        (if (g.world.stilled(t)) t.parked else t.posAt(g.time)).let { p -> "{\"kind\":${quote(t.kind.name)},\"stilled\":${g.world.stilled(t)},\"x\":${p.x},\"y\":${p.y},\"screen\":${scr(p.x, p.y)},\"from\":[${t.from.x},${t.from.y}],\"to\":[${t.to.x},${t.to.y}]}" }
      } + "]",
      // Session 53: the Passive Web: points, Capstone ranks, Keystones held and the rivals they lock.
      "\"web\":" + g.hero.let { h ->
        val guide = com.example.froddom.domain.BuildGuides.of(vm.guideId) // Session 94
        "{\"guide\":${guide?.let { quote(it.id) } ?: "null"},\"next\":${guide?.next(h)?.let(::quote) ?: "null"},\"spent\":${h.pointsSpent},\"unspent\":${h.unspentPoints},\"gold\":${h.gold},\"nodes\":[${h.passives.joinToString(",") { quote(it) }}]," +
          "\"ranks\":{${com.example.froddom.domain.PassiveTree.nodesFor(h.heroClass).filter { it.maxRank > 1 }.joinToString(",") { "${quote(it.id)}:${h.rank(it.id)}" }}}," +
          "\"keystones\":[${h.keystones.joinToString(",") { quote(it.displayName) }}],\"locked\":[${h.keystones.mapNotNull { it.rival }.joinToString(",") { quote(it.displayName) }}]," +
          // Session 54: the Jewel Sockets, and the Crown-Runes in the bag.
          "\"sockets\":[${com.example.froddom.domain.PassiveTree.sockets.joinToString(",") { s ->
            val rune = h.runes[s.id]
            "{\"id\":${quote(s.id)},\"open\":${s.open(h.passives)},\"rune\":${rune?.name?.let(::quote) ?: "null"},\"reached\":${com.example.froddom.domain.CrownRunes.reached(s, h.passives).size}}"
          }}],\"bagRunes\":[${h.bag.filter { it.rune != null }.joinToString(",") { quote(it.name) }}],\"maxHp\":${h.stats.maxHp},\"shards\":${h.forgeShards}}"
      },
      // Session 55: the Rift on offer or open with its modifiers and what a Crest pays, the bagged Crests, the orbs, and the jackpots on the ground.
      "\"rift\":" + (g.riftRun?.plan ?: g.riftPlan).let { p ->
        "{\"open\":${g.riftRun != null},\"progress\":${g.riftRun?.progressPct ?: 0},\"tier\":${p?.tier ?: 0},\"crest\":${p?.crest != null},\"empowered\":${p?.empowered == true}," +
          "\"mods\":[${p?.modifiers.orEmpty().joinToString(",") { quote(it.name) }}],\"quantity\":${p?.juice?.quantity ?: 0},\"packSize\":${p?.juice?.packSize ?: 0}," +
          "\"foes\":${g.enemies.count { it.rift && !it.vision && it.alive }}}"
      },
      "\"crests\":[${g.hero.bag.mapNotNull { i -> i.crest?.let { c -> "{\"tier\":${c.tier},\"fate\":${c.fate?.let { quote(it.name) } ?: "null"},\"rarity\":${quote(i.rarity.name)},\"mods\":[${c.mods.joinToString(",") { quote(it.name) }}]}" } }.joinToString(",")}]",
      // Session 76: the stash tabs, the one on show and what lies in each.
      "\"stash\":{\"tab\":${quote(vm.stashTab.name)},\"tabs\":[${com.example.froddom.domain.StashTab.entries.joinToString(",") { t ->
        "{\"name\":${quote(t.name)},\"open\":${t.open(g.hero)},\"items\":[${(if (t.personal) t.items(g.hero) else g.stash.items).joinToString(",") { quote(it.name) }}]}"
      }}]}",
      // Session 97: the Star-Offerings held, those in the tray and those burned for the open Vision, and the endgame guide.
      "\"offerings\":{" + com.example.froddom.domain.StarOffering.entries.joinToString(",") { "${quote(it.name)}:${g.hero.offerings(it)}" } + "}",
      "\"tray\":[${vm.trayOf(g.hero).joinToString(",") { quote(it.name) }}],\"burned\":[${g.visionRun?.plan?.offerings.orEmpty().joinToString(",") { quote(it.name) }}],\"guide\":{\"open\":${vm.guideOpen},\"seen\":${vm.guides.endgame}}",
      // Session 104: the new player's guide, and the page either of them is at.
      "\"campaign\":{\"open\":${st.modal == com.example.froddom.ui.Modal.CAMPAIGN_GUIDE},\"seen\":${vm.guides.campaign}},\"page\":[${vm.guidePager.page},${vm.guidePager.pages}],\"guideOverflow\":${vm.guideOverflow}",
      // Session 107: the town hint on show, and those the account has seen.
      "\"hint\":{\"shown\":${vm.hint?.name?.let(::quote) ?: "null"},\"seen\":[${vm.seenTownHints.sorted().joinToString(",") { quote(it) }}]}",
      // Session 115: the account's achievements.
      "\"achievements\":{\"open\":${st.modal == com.example.froddom.ui.Modal.ACHIEVEMENTS},\"earned\":${vm.deeds.earned},\"unlocked\":[${vm.deeds.unlocked.sorted().joinToString(",") { quote(it) }}],\"progress\":{${com.example.froddom.domain.Achievement.entries.joinToString(",") { "${quote(it.name)}:[${it.progress(vm.deeds)},${it.goal}]" }}}}",
      // Session 104: buttons by name (centre, CSS px of the game's own frame), but for those scrolled out of sight; every rune in the sockets, the bag and the stash.
      "\"spots\":{${com.example.froddom.ui.Spots.now.filterValues { it.width > 4f && it.height > 12f * dpr }.entries.joinToString(",") { (k, r) -> "${quote(k)}:[${r.center.x / dpr},${r.center.y / dpr}]" }}}",
      // Session 116: the touch controls' boxes (left, top, right, bottom, CSS px), and what the player has moved them by.
      "\"touch\":{\"moving\":${vm.movingControls},\"boxes\":{${com.example.froddom.ui.Spots.now.filterKeys { it.startsWith("touch_") }.entries.joinToString(",") { (k, r) -> "${quote(k.removePrefix("touch_"))}:[${r.left / dpr},${r.top / dpr},${r.right / dpr},${r.bottom / dpr}]" }}}," +
        "\"portrait\":${quote(vm.settings.controls.portrait.encode())},\"landscape\":${quote(vm.settings.controls.landscape.encode())}}",
      "\"runes\":{\"set\":{${g.hero.runes.entries.joinToString(",") { "${quote(it.key)}:${quote(it.value.name)}" }}},\"loose\":[${com.example.froddom.domain.RuneSwap.loose(g.hero, g.stash).joinToString(",") { "[${quote(it.place.label)},${quote(it.item.name)}]" }}]}",
      // Session 74: the Star Chart, the bagged Star-Lenses, and the Vision being walked.
      "\"chart\":{\"stars\":${com.example.froddom.domain.StarChart.visions.size},\"cleared\":${g.hero.chart.cleared},\"lit\":[${g.hero.chart.lit.sorted().joinToString(",") { quote(it) }}]," +
        "\"magic\":[${g.hero.chart.magic.sorted().joinToString(",") { quote(it) }}],\"rare\":[${g.hero.chart.rare.sorted().joinToString(",") { quote(it) }}],\"bonus\":${quote(g.starBonus.line)},\"maps\":${quote(g.hero.chart.mapLine)},\"slots\":${com.example.froddom.domain.AttunedStars.slots(g.hero.chart)},\"attuned\":[${com.example.froddom.domain.AttunedStars.of(g.hero).joinToString(",") { quote(it.id) }}]," +
        "\"open\":[${com.example.froddom.domain.StarChart.visions.filter { com.example.froddom.domain.StarChart.open(g.hero.chart, it) }.joinToString(",") { quote(it.id) }}]}",
      // Session 103: the Celestial Apex.
      "\"apex\":{\"unlocked\":${com.example.froddom.domain.Apex.unlocked(g.hero)},\"progress\":${quote(com.example.froddom.domain.Apex.progress(g.hero))},\"keys\":${g.hero.apex.keys},\"wins\":${g.hero.apex.wins},\"trophy\":${g.hero.apex.conqueror},\"opened\":${g.hero.apex.opened}," +
        "\"boss\":" + (g.enemies.firstOrNull { it.vision && it.alive && it.type == com.example.froddom.engine.EnemyType.AETHERION }?.let { "{\"x\":${it.pos.x},\"y\":${it.pos.y},\"dist\":${it.pos.dist(g.pos)},\"hp\":${it.hp},\"maxHp\":${it.maxHp},\"pose\":${quote(it.poses.now.toString())}}" } ?: "null") + "}",
      "\"lenses\":[${g.hero.bag.mapNotNull { i -> i.lens?.let { l -> "{\"vision\":${quote(l.visionId)},\"tier\":${l.vision.tier},\"fate\":${l.fate?.let { quote(it.name) } ?: "null"},\"rarity\":${quote(i.rarity.name)},\"mods\":[${l.mods.joinToString(",") { quote(it.name) }}]}" } }.joinToString(",")}]",
      "\"vision\":" + (g.visionRun?.let { r ->
        "{\"id\":${quote(r.vision.id)},\"name\":${quote(r.vision.name)},\"tier\":${r.plan.tier},\"foes\":${g.enemies.count { it.vision && it.alive }},\"slain\":${r.guardianSlain}," +
          "\"guardian\":${quote(g.visionGuardian.type.name)},\"arena\":{\"x\":${r.map.arena.x},\"y\":${r.map.arena.y}},\"trails\":${r.map.trails.size},\"blueprint\":${r.vision.blueprint != null}," +
          // Session 99: its realm, wings and Waystone Pads.
          "\"realm\":${quote(r.vision.realm.name)},\"wings\":${r.map.wings.size},\"padHops\":${g.padHops}," +
          "\"pads\":[${g.world.visionPads.joinToString(",") { "{\"link\":${quote(it.link)},\"x\":${it.at.x},\"y\":${it.at.y},\"toX\":${it.to.x},\"toY\":${it.to.y},\"screen\":${scr(it.at.x, it.at.y)}}" }}]}"
      } ?: "null"),
      "\"uniques\":[${g.hero.bag.mapNotNull { i -> i.unique?.let { "{\"name\":${quote(i.name)},\"iLvl\":${i.itemLevel}}" } }.joinToString(",")}]",
      "\"snares\":${g.snares.size}",
      "\"orbs\":{${com.example.froddom.domain.CraftOrb.entries.joinToString(",") { "${quote(it.name)}:${g.hero.orbs[it]}" }}}",
      "\"chase\":[${g.drops.filter { it.isChase }.joinToString(",") { "{\"name\":${quote(it.chaseName)},\"age\":${it.age},\"x\":${it.pos.x},\"y\":${it.pos.y},\"screen\":${scr(it.pos.x, it.pos.y)}}" }}]",
      // Session 48: the nearby track's movement follows its last plate (Alternating once the Wave Train's last wall has left), and
      // "track" lists every plate of it by row with its phase and its own movement (behind the last wall: back in Alternating).
      g.world.traps.firstOrNull { it.program != null && it.center.dist(g.pos) < 30f }.let { near ->
        val plates = if (near == null) emptyList() else g.world.traps.filter { it.program === near.program && it.offset == near.offset }.sortedBy { it.row }
        "\"trackPhase\":${quote(plates.lastOrNull()?.plateMovementAt(g.time)?.label ?: "")}," +
          "\"track\":[" + plates.joinToString(",") { "{\"row\":${it.row},\"col\":${it.col},\"phase\":${quote(it.phaseAt(g.time).name)},\"movement\":${quote(it.plateMovementAt(g.time)?.label ?: "")}}" } + "]"
      },
      // Session 41: a Guillotine Cleaver's Bleed.
      "\"bleed\":{\"seconds\":${g.bleedTimer},\"perSecond\":${g.bleedPerSecond}}",
      "\"vane\":" + g.inquisitor.let { v -> "{\"alive\":${v.alive},\"hp\":${v.hp.roundToInt()},\"maxHp\":${v.maxHp.roundToInt()},\"phase\":${g.vanePhase(v)},\"ward\":${v.wardUp},\"stunned\":${v.stunTimer > 0f},\"acolytes\":${g.liveAcolytes().size},\"mirrors\":${g.liveMirrors().size},\"x\":${v.pos.x},\"y\":${v.pos.y}}" },
      "\"hazards\":[" + g.hazards.joinToString(",") { "{\"kind\":${quote(it.kind.name)},\"x\":${it.pos.x},\"y\":${it.pos.y},\"age\":${it.age}}" } + "]",
      "\"props\":[" + g.world.fixedObstacles.filter { it.pos.dist(g.pos) < 14f }.joinToString(",") { "{\"kind\":${quote(it.kind.name)},\"x\":${it.pos.x},\"y\":${it.pos.y}}" } + "]",
      // Session 50: the mine workings in the cavern walls near the hero, and the hero's stun.
      "\"wallProps\":[" + (if (g.zone.isDeep) g.world.wallProps.filter { it.zone == g.zone && it.pos.dist(g.pos) < 24f } else emptyList())
        .joinToString(",") { "{\"kind\":${quote(it.kind.name)},\"x\":${it.pos.x},\"y\":${it.pos.y}}" } + "]",
      "\"stunned\":${g.heroStunTimer}",
      "\"crates\":[" + g.world.breakables.filter { it.pos.dist(g.pos) < 14f }
        .joinToString(",") { "{\"kind\":${quote(it.kind.name)},\"broken\":${it.broken},\"x\":${it.pos.x},\"y\":${it.pos.y},\"screen\":${scr(it.pos.x, it.pos.y)}}" } + "]",
    )
  }
  return parts.joinToString(",", "{", "}")
}

/** Session 42: a gauntlet's centre line: its waypoints, length and the angle of each bend. */
private fun courseJson(c: com.example.froddom.engine.Traps.Course): String =
  "{\"length\":${c.length},\"turns\":[${c.turns.joinToString(",")}],\"points\":[${c.waypoints.joinToString(",") { "[${it.x},${it.y}]" }}]}"

private fun exposeState(snapshot: () -> String, prints: () -> String, apexPrint: () -> String): Unit = js("{ window.froddom = Object.freeze({ state: () => JSON.parse(snapshot()), visions: () => JSON.parse(prints()), apexPrint: () => apexPrint() }); }")

private fun devicePixelRatio(): Float = jsDevicePixelRatio().toFloat()

private fun jsDevicePixelRatio(): Double = js("window.devicePixelRatio || 1")
