# Froddom — Woodland Real-Time Action-RPG (Android + Web)

Top-down Diablo II / Path of Exile-style ARPG in the medieval woodland realm of **Froddom**. Four classes (Ginger Cat Paladin, Mole Warlock,
Teddy Bear Guardian, Weasel Skirmisher), six save slots, the Oakhaven Watch hub, the campaign **"Act I: The Oakhaven March"** (Quests I–IV:
Briar Hollow → Abbey Causeway → Sunken Abbey → Coppermill Foundry → King's Highroad, bosses Grimfang / Abbot Hollowbone / Foreman Ironwhisker /
High Inquisitor Vane), the Shattered Crown Rifts endgame and **Act II: The Glow-Root Depths** (Sessions 45, 49–52; Quests V–IX, final boss Matriarch Vespera) below Vane's Court. One Kotlin
Multiplatform codebase runs on Android and on the web (`docs/`, Wasm + a plain-JS fallback). Package / applicationId: `com.example.froddom`.

**Docs rule: keep this file under 35 000 characters** (`Session46Test` checks it). It holds architecture, build / verification commands,
browser-testing rules and the recent sessions. When it grows past ~30k, move the oldest session sections verbatim to the end of
**`CHANGELOG.md`** (the full design history of Sessions 1–45, archived 2026-12-21) and leave a one-line pointer here. Look things up in
`CHANGELOG.md` (grep by class, constant or session) before re-deriving older systems. Permanent content and art rules: **`DESIGN_STANDARDS.md`**.

## Build, test, deploy
- SDK: `ANDROID_HOME=$HOME/android-sdk` (ignore macOS `sdk.dir` warnings; `local.properties` is git-ignored).
- Toolchain is pinned to what this sandbox has cached: Gradle 9.1.0, AGP 9.0.1, Kotlin 2.3.20, Compose BOM 2026.03.01, Coroutines 1.10.2,
  DataStore 1.3.0, JUnit 4.13.2, JDK 17, compile/target SDK 37, min SDK 26. **Compose Multiplatform 1.11.1** on purpose (its Wasm klibs are
  built with Kotlin 2.3.20; 1.12 needs AGP 9.1, 1.13 Kotlin 2.4), Material3 1.9.0, JetBrains lifecycle 2.10.0, kotlinx-browser 0.6.1.
  Don't bump versions without checking the offline cache.
- Modules: `:shared` (KMP: `android` via `com.android.kotlin.multiplatform.library` + `wasmJs` + its `js` fallback; both web targets share
  `src/webMain`) holds every source file, the sprites and the tests; `:app` is only `MainActivity`, the manifest, launcher icons and signing.
- Unit tests (pure JVM): `./gradlew testDebugUnitTest` (in `:shared` an alias of `testAndroidHostTest`; tests in
  `shared/src/androidHostTest/kotlin`; one class: `./gradlew :shared:testAndroidHostTest --tests '*Session46Test*'`).
- Compile while iterating: `./gradlew :app:compileDebugKotlin` (Android) / `./gradlew :shared:compileKotlinWasmJs` (web).
- Debug APK: `./gradlew assembleDebug`. Install & launch (prefer over `installDebug`):
  `adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk && adb shell am start -n com.example.froddom/.MainActivity`.
  Fresh save: `adb shell pm clear com.example.froddom`.
- Web build: `./gradlew :shared:publishWebToDocs` (= `wasmJsBrowserDistribution` + `jsBrowserDistribution`, synced minus source maps into
  `docs/`, stamps `@BUILD@` in `index.html`, adds `.nojekyll`, keeps `CNAME`). Node / Yarn / Binaryen come from Ivy repos declared in
  `settings.gradle.kts`. **Kotlin 2.3.20 Wasm bug**: recompiling the wasmJs klib over its old output crashes, so `shared/build.gradle.kts`
  deletes it first and `gradle.properties` turns Wasm / JS-klib incremental compilation off (drop both on Kotlin 2.4+).
- Version: `froddom.version` in `gradle.properties` (**bump it each session**) is the APK's `versionName` (`versionCode` = the part after the
  dot) and, with `git rev-parse --short HEAD`, the generated `BuildInfo.LABEL` shown top-left on the title screen (`v0.50 · <hash>`).
  **Commit the source before `publishWebToDocs`, then commit `docs/` separately**, so the web label names the source commit (uncommitted
  changes outside `docs/` add `+dirty`; an untracked `raw_sprites/*.png` does too: add it to `.git/info/exclude` only while publishing).
- Signed release APK: `./gradlew assembleRelease` → `app/build/outputs/apk/release/app-release.apk` (R8 + resource shrinking, ~4 MB).
  Signing reads `keystore/keystore.properties` beside `keystore/froddom-release.jks`, **both git-ignored and only on this machine**; without
  them the release assembles unsigned. `app/proguard-rules.pro` keeps every `com.example.froddom` enum's names (saves persist enum names).
  Release and debug keys differ: switching needs `adb uninstall`, which wipes saves.
- Driving the game from adb: `input motionevent DOWN/MOVE/UP` holds the floating thumbstick (left 42% of the screen); a separate `input tap`
  cancels a held gesture (adb reuses one pointer id). The simulation runs in real time: script a route and its screenshots in one shell command.
  Compact-phone check: `wm size 720x1280 && wm density 320` (640 × 360 dp), then `wm size reset && wm density reset`.
- Sprites: source sheets in `raw_sprites/`; `python3 tools/slice_sprites.py [--preview DIR]` (Pillow only, no numpy) keys out the page colour,
  writes `shared/src/commonMain/composeResources/drawable/sprite_*.webp`, verifies every frame and regenerates `ui/SpriteManifest.kt`. Add a
  `SHEETS` / `PROP_SHEETS` entry, run it, add a `SpriteId` and map it. Web fonts: `tools/make_web_fonts.py` (rerun for new non-ASCII glyphs).

## Browser testing (the web edition)
- Serve: `cd docs && python3 -m http.server 8000` (or merge `shared/build/dist/{js,wasmJs}/productionExecutable` into one dir to test before
  committing). Headless Chromium: `npm i playwright-core` (no version pin) in a scratchpad dir, `executablePath`
  `~/.cache/ms-playwright/chromium-1259/chrome-linux-arm64/chrome`, args `--use-angle=swiftshader --enable-unsafe-swiftshader`. Use
  `launchPersistentContext` and `ctx.route('**/*', r => r.continue())` so a rebuilt bundle is never served from HTTP cache.
- **Always check zero console errors, and always run the walk on `?edition=js` too** (`?edition=wasm` forces the other;
  `froddomBoot.edition` tells which runs). A Kotlin/JS-only float32 `minOf` bug once sank the hero through the fen while Wasm and the JVM were
  fine: never match a `when` against `minOf` / `maxOf` of floats, and log any > 2-tile jump between polls.
- Read-only hook `window.froddom.state()`: screen, modal, zone, hero (x / y, pose, flask, powers), foes / NPCs / drops / crates with CSS-px
  `screen` coords and the camera `unit`, `map` (road, landmarks), `traps` (phase, bank, stage, pattern, row), `courses`, `trackPhase`, `bleed`,
  `proving`, `act2`, `settings`, `audio`. Wait for `typeof froddom.state === 'function'` and screen TITLE before acting.
- Seeding: `ctx.addInitScript(v => localStorage.setItem('froddom_hero', v), store)` with `{slots_migrated:'1', hero_slot_1: <SaveCodec text>}`
  (the page flushes saves on `pagehide`, so editing localStorage before a reload is overwritten). A seeded item with a huge `maxHp` keeps a
  test hero alive.
- **TESTING43** (no seeding needed): at 1280 × 720 slot 1 Create (190, 358), wait for `#froddom-name` (`style.display === 'block'`), click it
  (1117, 167), Ctrl+A, type `TESTING43`, Enter Froddom (1117, 669). Esc → "Trap Proving Ground" (510, 478) on the pause menu. E at spawn opens
  the waystone menu (Deepdelve Travel at (958, 599)). Clicking a `state().npcs` entry's screen coords walks to it and uses it.
- Compose draws into a canvas inside a shadow root under `#froddom` (`document.querySelector('#froddom canvas')` is null); copy it to a 2D canvas
  inside rAF for exact frames. Mobile: `newContext({viewport 844x390, deviceScaleFactor 3, isMobile, hasTouch})`. Keyboard input switches the HUD
  to desktop controls, so screenshot the touch HUD first. Headless SwiftShader runs ~40–60 fps.

## Architecture rules
```
shared/src/commonMain/kotlin/com/example/froddom/
  domain/  pure rules & data: Stats, HeroClass/Skill, HeroState (immutable progress), Item/Affix/LootGenerator/ItemBase, ItemSet,
           CraftOrb/OrbCrafting, ForgingPotential, Blacksmith, PassiveTree, Progression, quests (QuestState, RegionQuest, Expedition,
           QuestLedger, QuestBadges, ElderDesk), Story/Chronicle, Rift, LootFilter, Waystone, ActPacing, SaveCodec/SaveSlots,
           SharedStash, GameSettings, UniquePower, DevPreset (TESTING43), Act2State
  engine/  pure real-time simulation: Vec2, World (+ Wilderness, Palisade, Hedgerow, Deepdelve, ProvingGround layouts), Entities,
           Champions, CombatEngine, GameEngine (frame update, skills, AI, bosses, loot, quests, traps), Traps, ZoneDressing, RiftGen,
           Automap/Fog, Bestiary, Wanderers, SpriteAnimation, Atmosphere, BogPools, ScrapVortex, VoidWave
  data/    HeroRepository over a SaveStore (androidMain DataStore, webMain localStorage `froddom_hero` JSON with the same keys)
  audio/   SoundEngine + SfxSynth (pure foley synth) over expect PlatformSoundOutput (SoundPool / WebAudio)
  ui/      Compose: GameViewModel, FroddomApp, TitleScreens, GameScreen (HUD), Controls, WorldRenderer, ZoneArt, PropArt,
           VillageArt, TrapArt, HazardArt, Polish, Glyphs, HeroDrawer, NpcDialogs, ItemViews, LootFilterViews, Automap, SpriteArt,
           SpriteManifest (GENERATED), Platform (PlatformHost seams), theme/
shared/src/webMain/kotlin/.../web/   Main.kt (mount, keys, mouse), WebFonts, WebTextInput, DebugHook (the state() hook)
```
- **`domain/` and `engine/` have zero Android or Compose imports**; commonMain has no `java.*` / `android.*`. Randomness is always an injected
  `kotlin.random.Random`, seeded in tests. New features get their **own stream** (`seed * K + C`) so existing seeded streams stay unchanged.
- **Frame loops never iterate a live entity list** when the body can run gameplay callbacks (`hurtHero`, `kill` mutate them): use
  `GameEngine.forEachSnapshot`, prune with `removeAll` afterwards (`HazardCrashTest`).
- `HeroState` is immutable persistent progress; `GameEngine` owns per-session state and exposes `hero`, `events` (drained by the ViewModel),
  `cues` (sounds) and action methods. Never mutate engine state from a composable; go through the ViewModel.
- **State-driven rendering**: `GameViewModel.onFrame` (`withFrameNanos`) steps the engine and bumps `frameTick`; the world `Canvas` reads it inside
  its draw lambda, so only the draw phase reruns at 60 fps. The HUD reads the `hud` data class. Never build a gradient brush per shape per frame;
  never build a Compose `Paint` / `Path` eagerly in anything a ViewModel owns (the JS build creates it before Skiko loads).
- Persistence: `SaveCodec` versioned `v1` line format; every new key or appended stat is **additive and defaults when missing**; corrupt saves
  decode to `null` (never crash). Saves are throttled (3 s), plus on pause, `onStop`, exit and tab hide. Item ids are per hero.
- `webMain` code must compile for both web targets: `js("...")` bodies only, `kotlinx.browser`. New HUD `clickable`s get
  `focusProperties { canFocus = false }`. **A new HUD symbol needs a `Glyph` entry and a branch in `drawGlyph`** (`ui/Glyphs.kt`).
- Adding content: enemies → `EnemyType` + spawns + `CreatureArt` look + a Bestiary page (tested); affixes → `AffixType` (+ `StatKind`/`Stats`,
  appended, keep `statsFromString` order); passive nodes → `PassiveTree` (ids are persisted, never rename); bases → `LootGenerator.BASES`;
  orbs → `CraftOrb` + `OrbCrafting.apply`; sounds → `SoundCue` + `SfxSynth.render` branch + `cue(...)`. Enum names are saved: append, never rename.
- **Permanent art rule:** *"NEVER draw cartoony vector props, zigzags, beams, or barricades in Compose Canvas code—always use sliced WebP sprites
  from `composeResources/drawable/` or subtle light/particle effects."*
- Any creature teleport needs both a line-of-sight check and a `World.walkable` flood fill (Session 37). Regions are 0 tiles apart: per-tile
  checks near an area's edge must compare areas.
- If the generator starts drawing different maps, bump `Exploration.MAPS` so saved automaps are dropped. Rerun `RegionLevelPacingTest` after
  any change to XP, spawns or the generator.

## Real-device landscape rules
- `MainActivity` is `sensorLandscape`, handles orientation changes itself, runs edge-to-edge and immersive with `shortEdges` cutout mode.
- The world canvas draws full-bleed; **HUD and controls are padded by `WindowInsets.safeDrawing.union(WindowInsets.systemGestures)`**, modals
  by `safeDrawing`.
- **Every HUD label, title, button and caption uses `maxLines = 1, softWrap = false`** (plus `Ellipsis` for long names); give small `Text`s an
  explicit `lineHeight`. Design for ~411 dp tall landscape and check 640 × 360 dp screenshots after any layout change.
- **Double-back-swipe pause guard** (`GameViewModel.onBack`): back first closes a drawer / dialog, else pauses and arms exit for 2.5 s.
- Action buttons fire on touch-down; the basic attack auto-repeats while held; skills auto-aim at the nearest enemy in range.

## Git discipline
- Work on `main`. Commit after each milestone passes `./gradlew testDebugUnitTest` and `./gradlew assembleDebug`.
- Never commit `local.properties`, build outputs, keystores (`*.jks`, `*.keystore`) or signing secrets (`keystore/` is git-ignored).

## Trap reference (current, Sessions 39–49)
- `engine/Traps.kt`: `FloorTrap(kind, box, offset, level, timing, pattern, row, col, stage, bank, program)` is pure (phase from the clock).
  `TrapPhase` SAFE → WARNING (shiver, harmless) → ACTIVE (EXPOSED, the only harmful phase). Plates are 2 × 2 (`PLATE`), Bank A / B.
- Patterns: **`SEQUENCED_TRACK`** (single-file tracks: both Causeway bridges, Trial cellars' Wing 1, Proving Ground Course 1) driven by one
  `TrackProgram`; **`CHECKERBOARD`** (bank = (row + col) % 2: Vane's Court plazas, Trial cellars' Wing 2, Course 2) on `CHECKER_TIMING`;
  **`ROLLING_WAVE`** (`Traps.rollingWave`: the Sunken Mycelium's three catwalks, one wave after another); `BANKED_BRIDGE` is unused. Other spike plates (Course 3) keep the 5.2 s `BEAT` (2.6 / 1.2 / 1.4). Cleavers: 3.3 s rest, 1.2 s telegraph,
  0.7 s slam within the 5.2 s beat. Fire jets exist but are laid nowhere (tests only).
- Damage: spikes `SPIKE_SHARE` 0.16 × `referenceHeroHp(level)` once per strike + `SPIKE_SLOW` 0.55 for 1.1 s + (Session 46) a minor Bleed;
  cleaver 0.22 × + a 3 s Bleed (0.06 × reference HP per second of movement, `BLEED_TICK` 0.25). Raised spikes and a slamming blade catch
  dashes / leaps / blinks along the swept segment (`FloorTrap.crosses`, `pierce = true`); SAFE / WARNING plates are free to cross.
- Gauntlets are 90° dog-legs of ≥ 18 tiles (`Traps.Course`, `World.causewayCourse` / `courtCourse` / `cellarCourse`); never in Rifts.
- Sounds: `TRAP_CLICK` on warning, `TRAP_CLANK` as spikes rise, `SPLINTER` for a cleaver, within `CLEAVER_EARSHOT` 11.

*(The condensed notes of Sessions 40 and 41, ground hazards, foley and the Guillotine Cleaver, are at the end of `CHANGELOG.md`.)*

*(Sessions 42 and 43, the dog-leg gauntlets, the plate cycle, status pips and the Proving Ground, are at the end of `CHANGELOG.md`.)*

## Session 44: TESTING43 for every class, vector HUD glyphs (`Session44Test`)
- `DevPreset.isTester` = the trimmed name "TESTING43" in any case, any class: Lv 22, 2500 gold, ◆200, 21 passives, the class's signature
  weapon + six iLvl 22 Rares, quests I–IV done but the Highroad active, every waystone and Seal Key. `DevPreset.promote` rebuilds a tester
  saved below Lv 22 when its slot is played.
- `ui/Glyphs.kt`: `Glyph` / `drawGlyph` / `GlyphIcon` / `GlyphText` draw the HUD's symbols as vectors (a tester's browser showed tofu).
  `Session44Test.theHudDrawsItsSymbols` scans the UI for plain `Text` literals holding a handled symbol.

## Session 45: S-bend sequenced tracks, checkerboard halls, Act II below Vane's Court, the web name field (`Session45Test`)
- **`TrackProgram(plates)`** (pure): a single-file track's repeating fixed sequence; every strike is `WARN` 1.0 s shiver then `UP` 1.4 s
  exposed; `movementAt(t)`, `span(phase)`, `phase(i, t)`, `strikeIndex`. `Traps.sequencedTrack(sections, level, start, stage)`.
  (Session 46 replaced its 3 movements and calms, see below.)
- **Course 1** is an **S-bend** (`PG_TRACK` 18 plates, `PG_TRACK_LINE`), a solid pillar in each bend's inner corner (`PG_PILLARS`,
  `PG_POCKETS`) and five 1-tile refuge alcoves (`PG_REFUGES`). The Causeway has a refuge off each bridge. The floor sign names the movement.
- **Course 2**: two 12 × 6-tile halls of 6 × 3 plates (`PG_HALL_LONG` / `PG_HALL_WIDE`).
- **Act II** (`domain/Act2.kt` `Act2State`, saved `act2=…`; `engine/Deepdelve.kt`): `Zone.DEEPDELVE_HOLD` (safe hub: waystone, stash, Forge-Badger
  Hollis and Trader Wick as second `BLACKSMITH` / `QUARTERMASTER` instances (id 1), the Lantern Hearth, Pip), `FUNGAL_WILDS` (Lv 21–23),
  `CRYSTAL_GALLERIES` (23–25); `World.DEEP_X` / `WILDS_X` / `GALLERY_X`. The **Descent Stair** in the Court antechamber opens when Vane dies or a
  Lv 21+ hero / TESTING43 enters the Court; `Waystone.DEEPDELVE`. Creatures: Cave-Newt Skirmisher (flank + spear dash), Crystal-Shell Beetle
  (shard reflect), Spore-Wing Cavern Bat (spore puffs), Corrupted Blight-Geode, **Krag, the Geode Colossus** (`GameEngine.deepChase`,
  `killDeepCreature`). **Quest V** The Lost Lamplighter: Pip's escort (`Escort`, 3 ambushes, the gloom outside his lantern). **Quest VI** The
  Crystal Galleries: three geodes ward Krag. `Act2State.ACT_NUMERAL` is the one "Act II" literal (`Session32Test`).
- Eight sprites from `act2_cavern_creatures.png` / `act2_cavern_props.png` (160 px, quality 85).
- **Web name field**: a real `<input id="froddom-name">` (`web/WebTextInput.kt`, `PlatformHost.nativeTextInput`) laid over the Compose field so
  phone browsers raise their keyboard; it finds the canvas inside the shadow root.

## Session 46: minor spike Bleed, 3.8 s checkerboards, the seamless 4-phase track (`Session46Test`)
- Docs: Sessions 1–39 (and verbatim copies of 40–45) moved to `CHANGELOG.md`; this file is condensed and must stay under 35k characters.
- **Spike Bleed**: an EXPOSED plate's strike also opens a minor Bleed: `SPIKE_BLEED_SECONDS` 2.0 s at `SPIKE_BLEED_SHARE` = `BLEED_SHARE` ×
  `SPIKE_BLEED_RATIO` 0.375 (`Traps.spikeBleedPerSecond`), same movement-only ticks, flask-curable, no extra callout. `GameEngine.startBleed`
  (level, seconds, perSecond, callout): the stronger Bleed wins, so a spike never lowers a cleaver Bleed's rate or shortens it.
- **Checkerboards**: `CHECKER_SAFE` 1.9 / `CHECKER_WARN` 0.9 / `CHECKER_UP` 1.0 = `CHECKER_CYCLE` 3.8 s, banks `CHECKER_SHIFT` 1.9 s apart:
  never exposed together, both flat for `CHECKER_OVERLAP` 0.9 s twice a cycle (Proving Ground halls, Vane's Court plazas, Trial Wing 2).
- **`TrackProgram`, 4 phases, zero dead pause** (`TrackPhase`): (1) `ALTERNATING` (`ALT_ROUNDS` 2: even plates, then odd; 1.0 s shared
  shelter during each warning) → (2) `TWO_OFF_ONE_ON` (`STEPS` 6: plates `i % 3 == k` fire in step k) → (3) `TWO_ON_ONE_OFF` (6 steps: every
  plate but `i % 3 == k` fires, so one flat pocket walks forward a plate a step; hop into it during the 1.0 s shiver) → (4) `TWIN_WAVES`
  (plate n warns `CASCADE_STEP` 0.8 s after n − 1, and a second wave `TWIN_GAP` 4 plates behind: refuges and corner pockets). There are no
  calms (`GAP` / `GAP_AFTER` are gone): each movement's first warning starts the instant the last strike before it retracts, the spans are back
  to back from 0 to `period`, `movementAt` is never null on a track, and at every moment some plate is shivering or up.
- Version 0.46. The Proving Ground toast and Course 1's sign name the new movements ("2 On, 1 Off", "Twin Waves").
- (Session 47 retuned the checkerboard to 3.4 s and replaced `TWIN_WAVES` with `WAVE_TRAIN`; Session46Test now checks only invariants.)

## Session 47: the 3-wave Wave Train, 3.4 s checkerboards (`Session47Test`)
- **Phase 4 = `TrackPhase.WAVE_TRAIN`** ("Wave Train"; the enum is not saved, `TWIN_WAVES` / `CASCADE_STEP` / `TWIN_GAP` are gone):
  `TRAIN_WAVES` 3 walls, `TRAIN_GAP` 4 plates apart, on `TRAIN_STEP` 0.64 s (20 % brisker than 0.8). Plate i's wall-w strike warns at
  span start + (i + 4w) × step, shivers `WARN` 1.0 s and stays up `TRAIN_UP` = 2 steps (1.28 s; `TrackProgram.strike` takes a per-strike
  up time, `progress` divides by the window's own length), so every interior wall is exactly 2 plates thick with 2 harmless plates
  between: PoE Labyrinth style, the track behind the leading wall is never open. A hero stepping onto plate i 4 (or 8) steps after it
  first warns and moving a plate (2 tiles) every 0.64 s (~3.1 tiles/s, under every class's speed) crosses untouched; refuges and corner
  pockets still work. The movement ends when the last wall leaves the last plate and hands straight to phase 1 (no calm).
- **Checkerboards**: `CHECKER_SAFE` 1.7 / `CHECKER_WARN` 0.8 / `CHECKER_UP` 0.9 = `CHECKER_CYCLE` 3.4 s, `CHECKER_SHIFT` 1.7 s, both banks
  flat for `CHECKER_OVERLAP` 0.8 s twice a cycle (Proving Ground halls, Vane's Court plazas, Trial Wing 2).
- Version 0.47. The Proving Ground toast names the 3-wave train and the 3.4 s halls; Course 1's sign reads "Wave Train".

## Session 48: the rolling hand-off behind the Wave Train's last wall (`Session48Test`)
- v0.47 playtest: once the third wall passed a plate, the track behind it lay idle and open until the wall left the far end. Now each
  plate rolls straight back into phase 1 as the last wall passes: `TrackProgram.handoffAt(i)` (its last-wall strike retracts; from then
  `movementAt(i, t)` / `FloorTrap.plateMovementAt` read `ALTERNATING`) → at least `HANDOFF_SAFE` 0.8 s flat → `rejoinAt(i)`, its bank's
  slot on the **next period's phase-1 grid** extended backwards in whole `ALT_CYCLE`s (4.8 s; Bank B `ALT_HALF` 2.4 s behind). The grid is
  anchored so plate 0 rejoins exactly 0.8 s after its wall: the board behind the train is never all flat for longer, and once both banks
  have rejoined some plate behind it is always shivering or up. The period ends on the first grid slot where every plate makes its bank's
  first phase-1 slot after its own safe window (18 plates: 61.0 s, was 56.68). A hero riding the pocket behind the third wall
  (a plate per `TRAIN_STEP`) is never struck: a rejoining plate is up ≥ 1.8 s after it retracted, the pocket is ≤ 1.28 s old.
- The track-level `movementAt(t)` (spans, Session46Test) still reads `WAVE_TRAIN` until the period ends; Course 1's sign and the hook's
  `trackPhase` follow the **last** plate's own movement. The hook adds `track`: every plate of the nearby track `{row, col, phase, movement}`.
- Version 0.48. The Proving Ground toast says the train rolls straight back into Alternating.

## Session 49: Act II's finale, the furnished Hold, Act tabs, the Elder's way down (`Session49Test`)
- **Quest V** is one unbroken run: `GameEngine.resetEscortRun` (Pip at 0 HP, the hero falling or leaving the Wilds) puts Pip back at `pipRoad[0]`
  with full health and `ambushes` 0; a saved halfway run starts over too. `PIP_HP` 1540. **Lantern Flare** (`Escort.flareUsed`, once a run, first time
  below `FLARE_AT` 0.5): foes within `FLARE_RADIUS` 5 thrown back `FLARE_KNOCKBACK` 2.6 tiles and stunned `FLARE_STUN` 1.5 s.
- **Act-aware Town Portal**: `Zone.isDeep` decides the hub (`World.hubPortalSpot`, `heroPortalDeep`, `GameEngine.portalHub`): Act II regions → the
  Lantern-Hold (`Deepdelve.HOLD_PORTAL`), all else → Oakhaven. A lair's golden portal always leads to Oakhaven.
- **Act tabs** (`domain/ActGuide.kt` `ActTab`, `Zone.actTab`, `ui ActTabs`): Quests and Waystone menu open on the hero's Act; the tester's `Dev` tab
  holds the Proving Ground. `Waystone.inTab(tab)`. New stones: `FUNGAL_WILDS`, `CRYSTAL_GALLERIES`, `SUNKEN_MYCELIUM`, `HOLLOW_THRONE`.
- **Elder Badger Aldous** (`ElderStep`, `Act2State.riftTalkHeard` / `actChoiceMade`): once the Crown is reforged, RIFTS talk → at once ACT_II with
  `Go to Act II` / `Stay in Act I` (`GameEngine.hearRiftTalk` / `chooseAct`). The Descent Stair stays the second way. (Bramwell is the Quartermaster.)
- **Vane**: `CIRCLE_SHARE` 0.76 (was 0.55); a Shadow Clone's cut slows (`CLONE_SLOW` 0.75 for `CLONE_SLOW_SECONDS` 1.5, `cloneSlowTimer`).
- **Quest VII** (`Zone.SUNKEN_MYCELIUM`, `World.MYCELIUM_X`, Lv 26–28): three Sluice-Valves (`Act2State.valveMask`, `GameEngine.turnValve`), each barred
  while a Crystal Salamander posted within `VALVE_GUARD` 8 lives; a turned valve stills its catwalk, the third drains the canal (`World.setValves`,
  `canalDrained`) and `BRIDGE` tiles become walkable. **Crystal Salamander**: its shield lets `SHIELD_LEAK` through from the front, not from behind,
  mid-thrust or stunned; neighbours thrust together (`thrustInFormation`).
- **Quest VIII, now IX** (`Zone.HOLLOW_THRONE`, Lv 28–30): checkerboard antechamber (`CHECKER`), three Void-Root Tendrils ward **Vespera** (asleep, immune).
  Severed Tendrils stay severed (`keepWardsDown`: death, rest, reset, reload; Session 51: for good once she has fallen).
  `vesperaPhase()` 1 > 65 % lances + Cave-Newt brood; 2 > 30 % `SPORE_NOVA` + bloom ring + `SHARD_BARRAGE`; 3 rockfalls + `SERPENT_LUNGE`.
- **Endgame**: Rift Tiers stop at `Rifts.GATE_TIER` 4 until Vespera falls, then `VESPERA_TIER` 8 is charted (older records stand). iLvl ceiling is
  per hero: `HeroState.itemCeiling` 25 → `LootGenerator.VESPERA_ITEM_LEVEL` 30 (set on `LootGenerator.ceiling`; `RiftPlan.itemCeiling`). `MAX_LEVEL` 30.
- **Art**: `drawCaveFloor` / `drawCaveWall` / `drawCanal` (rounded stones, no line work), `AirMood.GLOW_DUST`, `drawSealedGate` (sealed doors and lair
  gates), wards as mote streams (`drawLightStream`). Hold props: `HOLD_PROPS` / `SMITH_PROPS` / `TRADER_PROPS`.
- **TESTING43**: Lv 29 (older ones promoted on load), 28 passives, iLvl 28 Rares, every waystone; Quests V–VIII unstarted. Version 0.49.

## Session 50: item levels on a curve, leaner early Rifts, mine workings in the walls, Krag's Geode Slam (`Session50Test`)
- **Item levels** (`domain/ItemLevelCurve.kt` `DropTier`): a zone's top level (`zone.levels.last`; +2 in a side cellar) or a Rift Tier's iLvl is a true
  **ceiling**, and every drop rolls 0–5 below it. NORMAL (creatures, crates) 5 % at the ceiling / 25 % 1–2 below / 70 % 3–5 below; ELITE (champions,
  Wanderers, chests, event caches) about 1.3 higher; BOSS (bosses, Krag, Rift Guardians) 20 % at the ceiling. `GameEngine.dropLevel(e)` rolls it once per item on
  its own `levelRandom`; `HeroState.itemCeiling` still caps all. Quest rewards, the shop and Blighted Hunt minimums are fixed as before.
- **Rifts**: Tiers 1–4 stop at iLvl 22 (`Rifts.EARLY_ITEM_LEVEL`) and pay `EARLY_MATERIALS` 0.65 of the shards and orbs (`riftMaterials`, own stream;
  the Guardian's guaranteed Regals stay). A hero ≥ 3 levels above the creatures gets 40 % of the XP (`Rifts.xpScale`, Rifts only). The Rift Stone
  lists sealed tiers with a `Glyph.LOCK` (`lockedTiers`, `lockReason`) under a banner (`unlockHint`). Rift Bases roll on the curve too.
- **Pip** mends `Deepdelve.MEND_SHARE` 12 % of his health over 6 s of walking after each beaten ambush (`Escort.mend`), never past full.
- **Mine workings** (`engine/CavernWalls.kt`, `World.wallProps`): boarded shafts, braces, lantern alcoves and rubble in the north walls of all five
  caverns, from `raw_sprites/cavern_wall_props.png`. Hashed, no random stream, no collision; clear of braziers, fixtures, spikes and each other. The
  Mycelium's chambers got a rock face to stand them in (`World.isMyceliumRock`, drawing only). The hook lists nearby `wallProps`.
- **Geode Slam** (`AttackKind.GEODE_SLAM`, every 6.5 s): a 1.1 s arc telegraph (4.2 tiles, 2.1 rad), 0.55 of reference HP, and `knockBack` 3.8 tiles.
  Rock, a pillar or a standing Blight-Geode in the way: `wallSlam`, +0.20 and `heroStunTimer` 1.25 s. `GameEngine.helpless` (flying or stunned) blocks
  moving, skills, flask and `interact`; a dodged slam throws nobody (`hurtHero` returns false), a blocked one still does. Version 0.50.

## Session 51: Krag's hunt, Act II region resets, Pip's portal, the Lantern Flare, the open valve (`Session51Test`)
- **Region Reset covers Act II** (`ResetArea` `WILDS` / `GALLERIES` / `MYCELIUM` / `THRONE`, `tab`, `ResetArea.inTab`; the strip shows the open tab's
  regions). Rule in `DESIGN_STANDARDS.md`: every non-hub combat region is registered (tested over `Zone.entries`). `GameEngine.resetDeep`: Pip's run
  restarts, valves stay turned. **Wards stay down once a boss's quest is won** (`Act2State.geodesDone` / `tendrilsDone`, `keepWardsDown`), so Krag
  and Vespera return ready to fight on a reset, rest, death or reload. Act II has no loot chests today; the reset re-arms any that are added.
- **Krag** (`engine/KragTactics.kt`, `GameEngine.huntWithKrag`): `KragTactics.flank` picks the side from which a slam throws the hero into a wall or
  standing geode within `WALL_REACH` 3.5 and he circles there (`arc`), with a 1.7-tile lunge step every 2.6 s within 5 tiles; `backed` heroes are
  slammed `SLAM_EAGER` 2.8 s sooner. Around corners `CavePaths` (half-tile A*, one grid per body size, geodes as `Block`s) gives the waypoints;
  he never teleports, also walking home. `LEASH` 25 reaches every geode. The east gallery's mouth is 6 tiles wide (was 4).
- **Seismic Fissure** (`HazardKind.SEISMIC_FISSURE`): the slam's own arc burns `FISSURE_SHARE` 0.06 of reference HP a second for `FISSURE_SECONDS` 3.5,
  not through walls (`inFissure`); drawn as light only (`drawFissure`).
- **Pip's farewell** (`GameEngine.pipFarewell`, `openPipPortal`): a Town Portal to the Hold at `Deepdelve.PIP_PORTAL` (it replaces the hero's own);
  he waves 1.6 s, then walks through. **Lantern Flare** burst (`LanternFlare`, 0.65 s, pure): hop, ×1.18 swell, additive gold, 28 motes;
  `Enemy.dazzled` = golden stun sparks.
- `SpriteId.valve(turned)` swaps in `sprite_prop_sluice_valve_open`. The Hold's fence stakes (`TIMBER`) are gone; a lantern post stands by the smithy instead. The
  hook adds `act2.valveSprites`, `krag`, `resettable`, `farewell`, `escort.flare`. Version 0.51.

## Session 52: Vespera's action poses, the Petrified Root-Vaults, the Throne's islands and Void-Surge (`Session52Test`)
- **Vespera** wears `SpriteId.vespera(VesperaPose.of(e))` (`CreatureArt.of(e)`): CAST through `VENOM_LANCE` / `SPORE_NOVA` / `SHARD_BARRAGE`, LUNGE through
  `SERPENT_LUNGE`'s wind-up and flight, each held `HOLD` 0.35 s after landing (`Enemy.lastAttack`). Sheets `vespera_cast.png` / `vespera_lunge.png` (200 px, flipped
  to face right like all art).
- **Zone.PETRIFIED_VAULTS** (Lv 27–29, `World.VAULTS_X`, east of the Throne's box so nothing older moved; `Deepdelve.VAULTS_*`). The way down is
  Mycelium bridge → `VAULTS_GATE` → Vaults → `THRONE_GATE` (now in the Vaults) → Throne. Waystone and `ResetArea.VAULTS` registered; `DevPreset.promote` gives older
  testers a new region's waystone. Three fixed chests come **first** in `World.chests`, so a redress never shifts their ids.
- **Quest VIII, The Root-Vault Wardens** (the Throne's is now Quest IX; `Act2State.vaults`, `sealMask`, `throneOpen`): shatter three `AMBER_CHRYSALIS`
  seals; the third is `sealWarded` while **Gorrath, the Root-Vault Warden** (`ROOT_WARDEN`, Broodguard art) lives. Shattered seals stay down for good. Saves already on
  the Throne's quest keep `throneOpen` and are still offered Quest VIII.
- **Broodguard**: `SHIELD_SLAM` (0.8 s arc, 2.9 tiles, every 5 s) throws `SHIELD_KNOCK` 3.2 tiles; `knockBack(slams = false)` never wall-stuns.
  **Stalker** (`GameEngine.stalk`): keeps 4.5–7.9 tiles off, sidles, `VENOM_DART` slows to `TOXIN_SLOW` 0.65 for 2 s if it wounds. `EnemyType.isTotem` = geode / tendril / seal.
- **Hollow Throne**: `CHECKER` is 20 × 20 tiles with four 4 × 4 `ISLANDS` (no plates; `drawThroneIslands`), each held by a guard bound to `Enemy.post`. Every Tendril has a
  Broodguard + Stalker pair (`guardOf`, `tendrilGuards()`) and a `VOID_PULSE` every 6 s (1.2 s telegraph, 4.2 tiles, 2.6-tile throw, 1.5 s slow).
  **Void-Surge** (`VoidSurge`, `Enemy.surge` = severed Tendrils, max 2, 0 once none stands): +25 % damage, +15 % move and attack speed a stack, violet glow.
  Its guards stand a level up (`THRONE_GUARD_BONUS`; `inCellar` ignores the deep zones). A severed Tendril's guards stay down until Vespera has fallen.
- The zone's iLvl ceiling is 29, but `HeroState.itemCeiling` caps a hero at 29 until Vespera falls (Session 53; was 25). The hook adds `act2.vaults`, `seals`, `throneOpen`, `surge`,
  `vesperaSprite` / `State` / `Facing`, `slowed`. Version 0.52.

## Session 53: the iLvl 29 cap, the outer Mastery Ring, rival Keystones, respecs (`Session53Test`)
- **iLvl**: `LootGenerator.MAX_ITEM_LEVEL` (the ceiling before Vespera) is 29 (was 25); 30 still waits for her fall, Rift Tiers 1–4 stay at 22, and Tiers 5+
  (only open that early to pre-Session 49 records) stop at 29. Blighted Hunts and the quest rewards keep their own fixed levels (25 for Quests VI–VIII).
- **Passive Web** = `PassiveTree.innerNodes` (the old 36, untouched) + `outerNodes` (12, coordinates beyond 0..1, `RING_X` / `RING_Y`). Six **Capstones**
  (`maxRank` 3, `bonus` is per rank) hang off the inner rim: Warbrand `mc1`, Heartwood `mc2`, Falcon's Eye `pc1`, Windrunner `pc2`, Hearthlight `lc1`, Glow-Root
  `lc2`. Behind them three **rival Keystone** pairs (`Keystone.rival`, `PassiveTree.lockedBy`): `mk1` Ironclad Bastion / `mk2` Bloodthirsty Vanguard,
  `pk1` Deadeye Hawk / `pk2` Shadow-Step Skirmisher, `lk1` Lantern Conduit / `lk2` Overcharged Arcanist. Rules in `GameEngine.keystoneDamage` / `keystoneCast` / `hurtHero`.
- **State**: `HeroState.passives` holds every owned node, `passiveRanks` only ranks above 1 (saved `ranks=pc1:3,…`, written when not empty). Count points with
  `pointsSpent`, never `passives.size`. Decoding drops unknown ranks and the second of two rivals.
- **Respec** (new: there was none): `HeroState.respec`, the whole web for `RESPEC_GOLD_PER_POINT` 10 gold a point, in safe zones only (`GameEngine.respecBlocker`).
- **`ui/PassiveWeb.kt`** (moved out of `HeroDrawer`): `WebCamera` / `WebLayout` (pure, tested): zoom 1 fits the whole ring, up to 3.5×; drag, pinch, wheel, `-` / `+` / `Fit`.
  Taller-than-wide windows stack the pane under the web (phones held upright still get the web page's "turn your device" note).
- **TESTING43**: Falcon's Eye 3/3 + Deadeye Hawk, Warbrand 2/3 + Bloodthirsty Vanguard, Heartwood 1/3, Swift Scavenger; one saved with the v0.52 passives is moved to it by
  `promote`. The hook adds `web` (`spent`, `unspent`, `nodes`, `ranks`, `keystones`, `locked`). Version 0.53.
