# Froddom — Woodland Real-Time Action-RPG (Android + Web)

Top-down Diablo II / Path of Exile-style ARPG in the medieval woodland realm of **Froddom**. Four classes (Ginger Cat Paladin, Mole Warlock,
Teddy Bear Guardian, Weasel Skirmisher), six save slots, the Oakhaven Watch hub, the campaign **"Act I: The Oakhaven March"** (Quests I–IV:
Briar Hollow → Abbey Causeway → Sunken Abbey → Coppermill Foundry → King's Highroad, bosses Grimfang / Abbot Hollowbone / Foreman Ironwhisker /
High Inquisitor Vane), the Shattered Crown Rifts endgame and **Act II: The Glow-Root Depths** (Sessions 45, 49–52; Quests V–IX, final boss Matriarch Vespera) below Vane's Court, and **Act III: The Sunstone Spire** (Sessions 60, 61 and 65; Quests X–XII, final boss Archon Solarius) above the caverns. One Kotlin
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
- Signed release APK: `./gradlew assembleRelease` → `app/build/outputs/apk/release/froddom-v<version>-release.apk` (R8 + resource shrinking, ~4 MB).
  Signing reads `keystore/keystore.properties` beside `keystore/froddom-release.jks`, **both git-ignored and only on this machine**; without
  them the release assembles unsigned. `app/proguard-rules.pro` keeps every `com.example.froddom` enum's names (saves persist enum names).
  Release and debug keys differ: switching needs `adb uninstall`, which wipes saves.
- Driving the game from adb: `input motionevent DOWN/MOVE/UP` holds the floating thumbstick (left 42% of the screen); a separate `input tap`
  cancels a held gesture (adb reuses one pointer id). The simulation runs in real time: script a route and its screenshots in one shell command.
  Compact-phone check: `wm size 720x1280 && wm density 320` (640 × 360 dp), then `wm size reset && wm density reset`.
- **Balance bot** (Session 62): `./gradlew balanceSim [--runs N] [--preset bear]` plays the whole campaign headless with every build preset and prints a boss
  table (5 runs of all 12 take ~30 s; also `shared/build/reports/balance.txt`; `-Dfroddom.trace=true` narrates). Run it after touching bosses, XP, loot or passives.
- **Balance report** (Session 63): `./gradlew balanceReport [--runs N] [--preset bear]` runs the bot (15 campaigns a build, about a minute) and prints `balance_report.pdf` at the repo root (committed).
  Restyle it without playing again: `python3 tools/generate_balance_report.py [--html page.html]`, which reads `build/reports/balance_sim.json` (every `balanceSim` writes it). Standard library + headless Chromium (`$CHROME`, the PATH or Playwright's).
- **Save tool** (Session 62): `python3 tools/save_tool.py inspect|clone|edit|tui|pull-android|push-android` (`--help`) works on the title screen's exported JSON. Tests:
  `python3 -m unittest discover -s tools`. With several devices attached give `--device emulator-5554` (and `adb -s`).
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
           CrownRune/CrownRunes, RiftCrest/RiftCrests, CraftOrb/OrbCrafting, ForgingPotential, Blacksmith, PassiveTree, Progression, quests (QuestState, RegionQuest, Expedition,
           QuestLedger, QuestBadges, ElderDesk), Story/Chronicle, Rift, LootFilter, Waystone, ActPacing, SaveCodec/SaveSlots,
           SharedStash, GameSettings, UniquePower, DevPreset (TESTING43), Act2State, Act3State
  engine/  pure real-time simulation: Vec2, World (+ Wilderness, Palisade, Hedgerow, Deepdelve, ProvingGround layouts), Entities,
           Champions, SunstoneApproach, ClockworkBelfry, SunstoneSummit, SpireGround, CorvusFight, SolariusFight, TrackTraps, CombatEngine, GameEngine (frame update, skills, AI, bosses, loot, quests, traps), Traps, ZoneDressing, RiftGen,
           Automap/Fog, Bestiary, Wanderers, SpriteAnimation, Atmosphere, BogPools, ScrapVortex, VoidWave
  data/    HeroRepository over a SaveStore (androidMain DataStore, webMain localStorage `froddom_hero` JSON with the same keys), SaveFile (the portable backup)
  audio/   SoundEngine + SfxSynth (pure foley synth) over expect PlatformSoundOutput (SoundPool / WebAudio)
  ui/      Compose: GameViewModel, FroddomApp, TitleScreens, GameScreen (HUD), Controls, WorldRenderer, ZoneArt, PropArt,
           VillageArt, TrapArt, SpireArt, HazardArt, Polish, Glyphs, HeroDrawer, NpcDialogs, ItemViews, LootFilterViews, Automap, SpriteArt,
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
- **Permanent boss art rule:** *"Every boss must have multiple dedicated sprite poses (Idle, Attack/Sweep, Cast/Channel, and Phase 2) matching Matriarch
  Vespera's animation standard—never single-frame recolors."* (How: `DESIGN_STANDARDS.md`.)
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
- Moving track traps (wheel, pendulum) are Session 60's `TrackTraps.kt`, apart from these.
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

*(Sessions 44 and 45, TESTING43 for every class, vector HUD glyphs, the S-bend tracks, checkerboard halls, the start of Act II and the web name
field, are at the end of `CHANGELOG.md`.)*

*(Sessions 46–48, the 3.4 s checkerboards, the 4-phase sequenced track with its Wave Train and the rolling hand-off, are at the end of `CHANGELOG.md`.)*

*(Session 49, Act II's finale, the furnished Hold, Act tabs, the act-aware Town Portal, Quests VII and IX, Vespera and the iLvl 30 ceiling, is at the end of `CHANGELOG.md`.)*

*(Sessions 50 and 51, the item-level curve, the mine workings in the walls, Krag's Geode Slam and hunt, Act II region resets, Pip's portal and the open valve,
are at the end of `CHANGELOG.md`.)*

*(Session 52, Vespera's action poses, the Petrified Root-Vaults, the Throne's islands and Void-Surge, is at the end of `CHANGELOG.md`.)*

*(Session 53, the iLvl 29 cap, the outer Mastery Ring, rival Keystones and respecs, is at the end of `CHANGELOG.md`.)*

*(Session 54, Crown-Runes, the Passive Web's Jewel Sockets and Garrick's Runes tab, is at the end of `CHANGELOG.md`.)*

*(Sessions 55 and 56, Rift Crests, the Exalt as a jackpot, the chase drops' pillar, Unique drop windows, the six chase Uniques and the materials list, are at the
end of `CHANGELOG.md`.)*

*(Session 57, Rift XP ceilings, rarer early Crown-Runes and tempered affix ranges, is at the end of `CHANGELOG.md`.)*

*(Session 58, Krag's beetle waves and Geode Bull-Charge, is at the end of `CHANGELOG.md`.)*

*(Session 59, the tall lit masonry walls of Act II's caverns and the Throne's flat islands, is at the end of `CHANGELOG.md`.)*

## Session 60: level 40, Smooth-Patrolling Track Traps, Act III's Sunstone Approach, waking in the Act's hub (`Session60Test`)
- **Levels and loot**: `Progression.MAX_LEVEL` 40 on the same curve. `LootGenerator.ACT3_ITEM_LEVEL` 34: from iLvl 31 `sunstoneScale` adds 4 % a level to core affixes on top of the
  usual growth; iLvl 30 and below roll as before. `HeroState.itemCeiling` is 34 once `act3.ascended`; Act III's garrison never drops under 31. Uniques and Rifts stay capped at iLvl 30.
- **Track traps** (`engine/TrackTraps.kt`, pure: position from the clock; `World.tracks`; `GameEngine.updateTracks`): steady speed, a short rest at each end, swept contact test (`strikes`), one hit then a throw
  off the track. **`GEODE_WHEEL`** (18 % of `referenceHeroHp`, 2.6-tile throw): both side-gallery mouths of the Crystal Galleries, two in the Root-Vaults' nave. **`SUN_PENDULUM`** (12 % + a burn,
  1.5 tiles): the Approach's bridges and walkways. Space them so a thrown hero lands clear of the next (tested).
- **The way up**: Vespera's fall moves nobody. Pip points to the **Sunstone Lift** (`Deepdelve.SUN_LIFT`), which opens `SunLiftDialog` with `Act3State.LIFT_PROMPT`; only `ascendLift` moves the hero. The
  outpost's waystone attunes on arrival and a `RETURN_LIFT` stands beside it. Being there at all counts as ascended (the tester's waystones).
- **`Zone.SUNSTONE_APPROACH`** (`engine/SunstoneApproach.kt`, x 0 = `World.SPIRE_X`, last on the map; `Zone.isSpire`, `ActTab.ACT_III`): rooms, spans, camps, tracks, banners as data; `groundAt` / `wallRow` /
  `cliffRow` pick the look (`ui/SpireArt.kt`: open air draws nothing, `drawSpireSky` lies under it). The Hearth Outpost is a haven (`inOutpost`): foes and bolts stay out.
- **Garrison**: Sun-Crested Falconer (`duel`: dash into two cuts, springs back, `SUN_DIVE`), Clockwork Bell-Warden (`BELL_SHOCKWAVE`, always 1.0 s; `EnemyType.immovable`), Highreach Crossbow Sentinel (`stalk`
  with a piercing `ARBALEST_BOLT`), and Aurek the Gate Captain (`GATE_CAPTAIN`).
- **Quest X** (`Act3State`, saved `act3=`): Juniper; three beacons (each only once its guards within `BEACON_GUARD` are down) and Aurek → an iLvl 33 Rare.
- **Resume** (`HeroState.resumeAt`, saved `resume=`, set by `rememberHub`): a save made in Act II wakes in the Lantern-Hold, in Act III at the Hearth Outpost; Act I and older saves in Oakhaven. (Dying
  does the same since Session 61.)
- `slice_sprites.py --only <sheet>` slices one sheet. The hook adds `act3`, `tracks`. Version 0.60.

## Session 61: waking in the fallen Act's hub, the hand-inked track props, iLvl 37, Act III's Clockwork Belfry and Corvus (`Session61Test`)
- **Death** (`GameEngine.wakeHub` = `Waystone.hub(zone.actTab)`): Act II wakes in the Lantern-Hold, Act III at the Hearth Outpost, Act I, Rifts and the Proving Ground in Oakhaven. Every creature not idle resets.
- **Track props**: `raw_sprites/act3_track_props.png` is the user's hand-inked sheet: pendulum, banner and lift are cut from it, but **not its angled wheel** (it can't turn; the user asked for the square-on one),
  which keeps `raw_sprites/act3_geode_wheel.png` (`tools/make_geode_wheel.py`). The bracket stays upright over the leaning blade; banners stand on plinths and only the cloth moves. `Prop.erase` / `turn` cut
  `sprite_prop_chime_bell` out of the Bell-Warden's hammer (the bells hang from the pendulum's bracket).
- **Loot**: `LootGenerator.BELFRY_ITEM_LEVEL` 37 once `act3.climbed` (34 before); `sunstoneScale` runs on at 4 % a level; the Belfry drops iLvl 34–37. Uniques and Rifts still stop at 30.
- **`Zone.CLOCKWORK_BELFRY`** (`engine/ClockworkBelfry.kt`, x 0 = `World.BELFRY_X`, last on the map, climbed south to north): the gate behind the Watchtower (`BELFRY_GATE`) opens when Aurek falls and attunes the
  waystone. `SpireGround` is both spire regions' tile lookup. The garrison is the Approach's types at `GARRISON_BONUS` 3 (so `e.type.zone` is still the Approach: ask `zoneAt(e.home)`), champions 2.5 × as often on
  `belfryRandom`. The Mid-Spire Landing is a second haven: `World.inSanctuary` / `pushOutOfSanctuary`.
- **Belfry Master Corvus** (`CorvusFight`, `weave`, `afterTalonDash`; the Falconer's sprite, tinted, × 1.38): 2 talon-dashes (3 at half health), a `BELL_CHIME` ring, then the Great Bell's `CHIME_ECHO`
  (`Telegraph.Ring`, safe in the middle) while any Chime-Bell rings or he is at half health, then a 1.7 s breather.
- **Quest XI** (`Act3State`, four more fields in `act3=`): Juniper, after Quest X; three Chime-Bells (guards within `BELL_GUARD` down first) and Corvus → an iLvl 36 Rare, or a Unique. The hook's `act3` adds `gateOpen`,
  `climbed`, `chime`, `bells`, `wakeHub`, `belfryGarrison`, `corvus`. Version 0.61.

## Session 62: portable saves on Android, `tools/save_tool.py`, the balance bot (`Session62Test`)
- **`data/SaveFile.kt`** is the one reader / writer of the backup (`{"format":"froddom-saves","version":1,"exported","store":{hero_slot_1..6, shared_stash}}`), with `FlatJson`; the
  web's `WebSaveTransfer` and `androidMain/data/AndroidSaveTransfer.kt` (`CreateDocument` / `OpenDocument`, made in `MainActivity.onCreate`) are thin shells. An import replaces all six slots and
  the stash. On Android the two buttons sit top-left under the build label, Exit stays top-right.
- **On the device** every key is its own entry of the Preferences DataStore `files/datastore/froddom_hero.preferences_pb` (`hero_slot_N`, `shared_stash`, `slots_migrated`, `settings`; there is no
  `active_slot`). `push-android` rewrites only the save keys, keeps the rest, stops the app, and first writes the device's heroes to `froddom-saves-android-before-*.json` (git-ignored). Debug builds only.
- **`HeroState.saveId`** (`uid=`, additive): new heroes and clones get one. A clone drops `explored=`, since `mapSeed` comes from the name.
- **`save_tool.py`** mirrors some constants (classes, orbs, Keystones, waystones, finished-quest lines, level cap): `theToolKnowsTheGamesConstants` compares them, so extend both. `--act N` finishes
  what leads up to that Act and moves `resume=`; it never undoes progress.
- **The bot** (`androidHostTest/.../sim/`, so it never ships): `BuildPresets.kt` (12 presets, all ten Keystones, four of them Bears; `path` = one node id a level, 39 of them, tested), `BotPilot.kt` (reads telegraphs and
  hazards, 0.25 s reaction, misses 15 %), `CampaignBot.kt` (clears 85 % of each region, main quests, wears and tempers the best, 6 attempts a boss), `BalanceSim.kt` (the table and outliers). It is set down
  beside each pack, so walking and most floor traps are left out, as are side quests, Rifts and orb crafting. **A new hazard or telegraph kind needs a branch in `BotPilot`.** Krag is not `isBoss`.
- In Gradle, a classpath mapped from the test task's provider runs all the tests first: `balanceSim` reads it with `.get()`. Version 0.62.

## Session 63: the bot's telemetry and `balance_report.pdf` (`Session63Test`; no balance number changed)
- **`engine/CombatLog.kt`**: `GameEngine.combatLog`, null in the game, hears casts, damage, healing, Rage and every blow at the hero. It only listens (`theLogOnlyListens`). `from(origin) { }` names what deals damage or heals,
  `threatened(cause) { }` what hurts the hero when it is no creature's own swing: **a new skill's delayed damage, hazard or trap needs one**, or it is filed under `OTHER`. A projectile carries its `origin`.
- **`sim/Telemetry.kt`** (`CampaignLog`: `SkillUse`, `Tally`, `FightLog`, `StatSheet`) → **`sim/BalanceTelemetry.kt`** (the JSON, the audit's flags, `causeOf` / `diagnose`; all thresholds in its companion) →
  `tools/generate_balance_report.py`. Fights the bot is helped in are muted. A boss counts as a struggle under 80 % won or from one death a campaign.
- **Keep in step**: `BotPilot.rotation` says `press` in words; a new preset needs a `Playstyles.ALL` entry (how a person should play it, and where the bot doesn't) and, with a `taste`, a `tasteNote`.
- **What v0.62's numbers showed** (15 runs): the Abbot is the wall (every build arrives about 3 levels under him, since the bot skips side quests); the Moles die to one-blow bursts in Act I; Krag, Vespera and Corvus
  threaten nobody. Smoke & Cloak's Evasion never applies to bosses. The bot uses no Keystone's window on purpose (Shadow-Step's lunge, Overcharge's half mana). Version 0.63.

## Session 64: flagged skills, the glass-cannon Mole, tougher Act II / III bosses, the pack benchmark, Oakhaven's roomier square (`Session64Test`)
- **Skills**: `SIPHON_DAMAGE` 2.08 (+60 %), `HEX_DAMAGE` 0.5 (+25 %), `FAN_DAMAGE` 1.0875 (+45 %; the Venom is a share of the hit, so never scale it too), `LANCE_DAMAGE` 2.624 (+60 %). Attack Speed shortens
  Judgment Lance's cooldown (`useSkill`). `siphonHeal`: healing past a full bar becomes a Blood-Ward (`shield`, 4 s, at most 25 % of Max HP; crimson ring). `evasionAgainst(source)`: against an `isBoss` only the
  Cloak's 35 counts. The Mole's life is unchanged.
- **Bosses**: `EnemyType.toughness` / `might` multiply health and all damage (Krag 1.6 / 1.15, Vespera 2 / 1.2, Corvus 2 / 1.25, everything else 1). `Enemy.might` also goes on what is sized by `referenceHeroHp`
  (`slam`, rocks, fissures, wall slams): **a new attack of theirs needs it**. In a Rift it is 1. Grimfang and the Abbot stay as they are, by the user's wish.
- **Pack benchmark**: `CampaignBot.hunt` times each pack (`PackLog`), `PackPace` averages them by Act, plain and elite; in the table, the JSON (`packs`) and the report's section 3. `normalPacksAreStillFights` is the guardrail
  (3.5 s and 4 presses a pack, 6 % of Max HP lost, at most 10 % one-cast kills). An instant skill belongs in `PackLog.INSTANT`.
- **Oakhaven**: every station and the Return Portal stand ≥ 3.8 tiles apart and answer within `TOWN_TALK_RADIUS` 1.9 (`World.promptReach`; 2.4 elsewhere), so no spot offers two and spawn offers none. The well is in the
  western cottage yard, the Rift Stone in the north-east corner. Nothing may stand more than 4.1 tiles south of `heroSpawn` (the skill bar). Version 0.64.

## Session 65: the Mole's early-versus-late curve, Act III's Sunstone Spire Summit, Archon Solarius, iLvl 40, Rift Tiers 9–12 (`Session65Test`)
- **Mole**: `HEX_DAMAGE` is back at 0.4 (v0.63); `CombatEngine.voidBoltScale(level)` multiplies Void Bolt by +2 % a level past Lv 14, up to +46 % at Lv 37 (Twin Volley's second bolt too). Siphon keeps v0.64's.
- **Loot**: `LootGenerator.SUMMIT_ITEM_LEVEL` 40 once `act3.summited` (37 before); `sunstoneScale` runs on at 4 % a level. Uniques still stop at iLvl 30.
- **Rift Tiers 9–12** (`Rifts.SUMMIT_TIER`; `VESPERA_TIER` stays 8): monsters and loot at 33 / 36 / 38 / 40 (`SPIRE_LEVELS`), nothing under iLvl 31 (`RiftPlan.itemFloor`), XP ceilings 34 / 36 / 38 / 40. Crests fall from
  Act III's champions, Corvus and Solarius (`RiftCrests.spireTier` / `solariusTier`; his first fall always leaves one) and climb out of Tier 8 Rifts. Vespera and Krag still give 5–8. `CrownRunes.MAX_AMPLIFY` 26.
- **`Zone.SUNSTONE_SUMMIT`** (`engine/SunstoneSummit.kt`, x 0 = `World.SUMMIT_X`, last on the map; hook x 1357): `SUMMIT_GATE` behind the Belfry's crown opens when Corvus falls. The Approach's garrison at `GARRISON_BONUS` 6, the
  Belfry's champion odds on `summitRandom`; the Archon's Rest is the third haven (`World.atRest`). `drawAstrolabes` (flush floor inlays) and `sunstoneThroneBody` (the carved arch and beacons, tinted) are in `SpireArt`.
- **Archon Solarius** (`SolariusFight`, `updateSolarius`, `holdCourt`): Solar Lances (`Telegraph.Rays`, 3 beams; from half health a second volley of 4 down the gaps), a staff sweep up close, and from half health the Sun-Ring (safe
  close or far) that falls in on him. `CLOCKWORK_SENTINEL`s at 60 % (2) and 30 % (3). He fights only while the hero is in `World.inThroneSanctuary`, and is whole again outside it.
- **Quest XII** (`Act3State`, three more fields in `act3=`): Juniper, after Quest XI → an iLvl 40 Rare, or a Unique, and Act III is complete.
- The bot never dies to Krag, Vespera, Corvus or Solarius (it reads telegraphs too well): judge those four by hand. The hook's `act3` adds `summitOpen`, `summited`, `crown`, `solarius`, `sentinels`, `summitGarrison`. Version 0.65.

## Session 66: Archon Solarius's hand-inked poses, the Clockwork Sentinels' own art, icons for Crests 9–12 (`Session66Test`; no balance number changed)
- **Sheets on white pages** (`WHITE_PAGES`, `key_white` in `slice_sprites.py`): `sheet_solarius`, `sheet_clockwork_sentinel`, `sheet_rift_crests_9_12`. The page (every channel > 238) is flood-filled from the border,
  then its closed-in patches; light painted as a fade into it becomes translucent; the listed discs stay white-hot. Saved lossless. The recolouring code is gone. A full slicer run takes over two minutes: use `--only <sheet>`.
- **`SolariusPose`** (`IDLE`, `SWEEP`, `CHANNEL` for the lances and the Sun-Ring, `PHASE_TWO` at rest from half health) → `SpriteId.solarius`. `Enemy.poses` (`PoseTrack`, stepped in `updateSolarius`) cross-fades them over
  0.14 s in `drawSolarius` (`SpireArt`), which also lights his staff, hand and crest. He hovers and glides, never hops. A Sentinel wears `SENTINEL_STRIKE` while it winds up and strikes.
- The hook's `act3.solarius` adds `sprite`. Version 0.66.
