# Froddom — Woodland Real-Time Action-RPG (Android + Web)

Top-down Diablo II / Path of Exile-style ARPG in the medieval woodland realm of **Froddom**. Four classes (Ginger Cat Paladin, Mole Warlock,
Teddy Bear Guardian, Weasel Skirmisher), six save slots, the Oakhaven Watch hub, the campaign **"Act I: The Oakhaven March"** (Quests I–IV:
Briar Hollow → Abbey Causeway → Sunken Abbey → Coppermill Foundry → King's Highroad, bosses Grimfang / Abbot Hollowbone / Foreman Ironwhisker /
High Inquisitor Vane), the Shattered Crown Rifts endgame and **Act II: The Glow-Root Depths** (Sessions 45, 49–52; Quests V–IX, final boss Matriarch Vespera) below Vane's Court, and **Act III: The Sunstone Spire** (Sessions 60, 61 and 65; Quests X–XII, final boss Archon Solarius) above the caverns, and **Act IV: The Fallen Star** (Sessions 69 to 71; Quests XIII to XV, final boss Celestial Sovereign Aurelion) beyond it. One Kotlin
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
  Test classes run on up to 4 JVMs at once (`maxParallelForks`, Session 67), so a test may not count on another class's state, a fixed port or a shared file.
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
- **Balance bot** (Session 62): `./gradlew balanceSim [--runs N] [--preset bear] [--humanReaction]` (Session 71: nothing is dodged sooner than 0.35 s after it shows) plays the whole campaign headless with every build preset and prints a boss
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
- **Mobile check** (Session 72): `node tools/test_mobile_web.mjs [folder]`, run from a dir with `playwright-core`, serves `docs/` and plays Respec → Confirm in both editions at 360 × 800 and 1280 × 720 (about a minute).
- Compose draws into a canvas inside a shadow root under `#froddom` (`document.querySelector('#froddom canvas')` is null); copy it to a 2D canvas
  inside rAF for exact frames. Mobile: `newContext({viewport 844x390, deviceScaleFactor 3, isMobile, hasTouch})`. Keyboard input switches the HUD
  to desktop controls, so screenshot the touch HUD first. Headless SwiftShader runs ~40–60 fps.

## Architecture rules
```
shared/src/commonMain/kotlin/com/example/froddom/
  domain/  pure rules & data: Stats, HeroClass/Skill, HeroState (immutable progress), Item/Affix/LootGenerator/ItemBase, ItemSet,
           CrownRune/CrownRunes, RiftCrest/RiftCrests, RespecPrompt, CraftOrb/OrbCrafting, ForgingPotential, Blacksmith, PassiveTree, Progression, quests (QuestState, RegionQuest, Expedition,
           QuestLedger, QuestBadges, ElderDesk), Story/Chronicle, Rift, LootFilter, Waystone, ActPacing, SaveCodec/SaveSlots,
           SharedStash, GameSettings, UniquePower, DevPreset (TESTING43), Act2State, Act3State, Act4State
  engine/  pure real-time simulation: Vec2, World (+ Wilderness, Palisade, Hedgerow, Deepdelve, ProvingGround layouts), Entities,
           Champions, SunstoneApproach, ClockworkBelfry, SunstoneSummit, SpireGround, StarfallSanctum, AstralCauseway, StarCrownObservatory, CorvusFight, SolariusFight, AeliraFight, MalakorFight, AurelionFight (+ Tempest, CloseBlow), TrackTraps, CombatEngine, GameEngine (frame update, skills, AI, bosses, loot, quests, traps), Traps, ZoneDressing, RiftGen,
           Automap/Fog, Bestiary, Wanderers, SpriteAnimation, Atmosphere, BogPools, ScrapVortex, VoidWave
  data/    HeroRepository over a SaveStore (androidMain DataStore, webMain localStorage `froddom_hero` JSON with the same keys), SaveFile (the portable backup)
  audio/   SoundEngine + SfxSynth (pure foley synth) over expect PlatformSoundOutput (SoundPool / WebAudio)
  ui/      Compose: GameViewModel, FroddomApp, TitleScreens, GameScreen (HUD), Controls, WorldRenderer, ZoneArt, PropArt,
           VillageArt, TrapArt, SpireArt, StarfallArt, HazardArt, Polish, Glyphs, HeroDrawer, NpcDialogs, ItemViews, LootFilterViews, Automap, SpriteArt,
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

*(Session 60, level 40, the track traps, the Sunstone Approach, Quest X and waking in the Act's hub, is at the end of `CHANGELOG.md`.)*

*(Session 61, waking in the fallen Act's hub, the hand-inked track props, iLvl 37, the Clockwork Belfry and Corvus's fight, is at the end of `CHANGELOG.md`.)*

*(Sessions 62 and 63, portable saves on Android, `save_tool.py`, the balance bot, `CombatLog` and the balance report, are at the end of `CHANGELOG.md`. Still in force: **a new
hazard or telegraph kind needs a branch in `BotPilot`; a skill's delayed damage needs `from(origin) { }`, a trap's or hazard's `threatened(cause) { }`; a new preset needs a `Playstyles.ALL` entry**;
and `save_tool.py` mirrors the game's constants, so extend both.)*

*(Session 64, the flagged skills' damage, `EnemyType.toughness` / `might`, the pack benchmark and Oakhaven's roomier square, is at the end of `CHANGELOG.md`. Still in force: a boss attack sized by
`referenceHeroHp` multiplies by `Enemy.might`, and town stations stand ≥ 3.8 tiles apart.)*

*(Session 65, the Mole's late curve, the Sunstone Summit, Archon Solarius, Quest XII, iLvl 40 and Rift Tiers 9–12, is at the end of `CHANGELOG.md`. Still in force: the bot reads telegraphs too well to die to
Krag, Vespera, Corvus, Solarius, Aelira or Malakor: judge those six by hand (Aurelion does kill it).)*

*(Sessions 66 to 68, the white-page sheets, `SolariusPose`, Uniques to iLvl 40 and the three pinnacle ones, the Moles' gear order, caster bases and affixes, Krag's and Corvus's poses, are at the end of
`CHANGELOG.md`. Still in force: a white-page sheet goes in `WHITE_PAGES` and is cut with `--only <sheet>` (a full slicer run takes over two minutes); every boss's poses are a `BossPose` mapped by
`SpriteId.boss`, stepped in `update` and cross-faded by `drawPosedBoss`; **pass the base to `rollAffixes` / `pickAffixType`**; a Mole build's figures swing widely, so compare 60 campaigns.)*

*(Session 69, level 50, iLvl 41–50, Rift Tiers 13–15, the Starfall Sanctum and Star-Seer Aelira, is at the end of `CHANGELOG.md`. Still in force: `isLateAct` = deep, spire or astral; the Lee is Act IV's
hub; stand-in recolours go in `RECOLOURS`, never a boss.)*

*(Session 70, the Astral Causeway, the Void Fissures, Lord Malakor, Quest XIV and Astronomer Lyra, is at the end of `CHANGELOG.md`. Still in force: violet or blue light painted as a fade into a white page goes in
`STARLIT_PAGES` / `STARLIT_HUES`; a warp clears `hazards`, so a test that sets the hero down with `placeHero` puts its hazard back.)*

## Session 71: Act IV's end, the Star-Crown Observatory, Sovereign Aurelion and his Astral Tempest; Lyra's own art; `--humanReaction` (`Session71Test`)
- **Sheets**: `sheet_act4_finale_boss` (four poses), `sheet_act4_npc_props` (Lyra, now one frame, and the crystal, banner and lift). `PAINTED_WHITE` / `key_painted`: white plumage and marble on a white page stay, gold and blue
  light fades out. `make_pinnacle_icons.py --crown` makes `act4_astral_crown.png` from his halo and staff. `drawBanner` sways by a `BannerCut` per sprite.
- **`Zone.STAR_CROWN_OBSERVATORY`** (`engine/StarCrownObservatory.kt`, x 0 = `World.OBSERVATORY_X`, last on the map; hook x 1627; Lv 48–50): the Star-Gate (E) opens with Quest XIV handed in. Firmament Porch (`World.onPorch`: haven,
  `Waystone.STAR_CROWN`), lower terrace, armillary court, Throne (`World.atStarCrown`, kept clear for the dome). The Sanctum's creatures at `GARRISON_BONUS` 7; `ResetArea.OBSERVATORY`; stream `observatoryRandom`; masonry `Marble`.
- **Celestial Sovereign Aurelion** (`AurelionFight`, `updateAurelion`, `holdTheHeavens`): Touch of the Heavens (`HEAVEN_TOUCH`, 1.5 s, 0.74 × reference HP: at 1.05 it felled heroes from full health), the Star-Lance (`HazardKind.STAR_BEAM`
  crossing the half-moon shown, from the bright edge), above half health two `ASTRAL_MINION`s every 13 s, each a whole Flask charge. `AurelionPose` IDLE / STAR_LANCE / NOVA / PHASE_TWO.
- **Astral Tempest** (`Tempest`, `rage`) at 45 % and 20 %, which no blow skips (**so a test needs three killing blows**): he is `storming` (80 % less damage); 1.8 s to gather, 7 s of 45 % of Max HP a second outside a drifting golden dome,
  and `HEAVEN_FIST`s on the hero inside it (1.3 s told). Off his Throne it all ends and he is whole.
- **Close blows** (`CloseBlow`): Solarius, Aelira and Malakor never used their `damage` (every blow was a told slam), so +15 % on it alone would have changed nothing. They and Aurelion now strike whoever stands within 3.9 tiles, untold,
  every 1.6 s at most, for that figure (now 94 / 106 / 108 / 115). Malakor −15 % HP (86 700).
- **Quest XV**, *Crown of the Fallen Heavens* (`Act4State.crown`, three more fields in `act4=`): an iLvl 50 Rare or a Unique, and always **Aurelion's Astral Crown** (`ChaseUnique.ASTRAL_CROWN`, iLvl 48–50, `SANCTUARY_DOME`: a Flask raises a
  4 s dome, 26–32 % less damage, 10–14 % healed); also from him and from Rifts. `acceptHeavens` / `turnInHeavens` (`acceptCrown` is Act III's).
- **Bot**: `PilotSkill.HUMAN`; the report's LATE BOSSES table (Flasks, health lost, untold share, biggest blow). At 0.35 s, 15 campaigns a build: Solarius and Aelira won 100 %,
  Malakor 99 % (0.1–0.4 Flasks a fight), Aurelion 91 % in 99 s with 2.0 Flasks; the extra 0.1 s hardly matters, as these bosses give long warnings. No blow on his Throne takes over 85 % of Max HP (`WORST_BLOW`).
- The hook's `act4` adds `observatory`, `crown`, `astralMinions`, `beams`, `fists`, `tempest` (`raging`, `left`, `sheltered`), `aurelion`. Version 0.71.

## Session 72: the Respec button, upright phones and the bot's gear score (`Session72Test`)
- **Respec**: Confirm did nothing for two reasons: "Confirm?" was narrower than "Respec · 480g", so a second tap on the same spot missed it; and a refusal (no haven, too little gold) was a toast *behind* the drawer.
  Now `RespecPrompt` (pure, held by the ViewModel, 6 s) drives it, the pill keeps its width (`WebPill(holds =)`), and the pane says why. **Toasts lie under every modal: a modal must show its own refusals.**
- **Upright phones**: `#rotate` has a "Play upright anyway" button (the hint covered every tap at 360 × 800), and the drawer's tabs take their own line under 520 dp (they pushed ✕ off the screen).
- **Gear score** (`sim/GearAttributes`): all 24 `StatKind`s have a `StatRole` per class and a size, in `when`s without `else`, so **a new stat must be placed there** (tested: no attribute unmapped). `BuildPreset.score` first cuts the sheet
  to the game's caps; `cooldownShare` is the measured share of a build's damage that waits on cooldowns (it was 0.4 for all). The report's section 4 ranks every attribute for every build. Mana regen comes from Max Mana; leech is Life on Hit.
- Version 0.72.

## Session 73: the Atlas and the rolled Rift modifiers taken out again
- v0.72 also had a Shattered Crown Atlas (account-wide perks) and "Roll Mods" at the Rift Stone. Both were clutter and are gone, saves, hook and `save_tool.py` included: **don't bring them back unasked**. Rifts are v0.71's: pick a
  tier or set a Crest, then "Open Rift" or Session 13's "Empower ◆10 & Open" (one more plain modifier). Session 15's Rift Ledger, called an atlas in its tests, stays.
- What v0.72 saved of them is ignored: a Crest's third field (`tier:MODS:ROLLED`), `rift=`'s sixth and the `rift_atlas` key. Version 0.73.

## Session 74: the second endgame, the Star Chart and its Visions; organic ground (`Session74Test`)
**Permanent: Froddom has two separate, mutually feeding endgames.**
1. **Rifts**: a **Rift Crest** at the **Rift Stone**; quick, random every run; they pay Crown-Runes and **Star-Lenses**. Nothing of the chart's goes on the Rift Stone: no tabs, no added modifiers, no point-spending trees.
2. **The Star Chart & Visions**: a **Star-Lens** at the **Starlight Astrolabe** (`World.astrolabe`, Oakhaven); fixed, organic places in the campaign's biomes, Tiers 1–15; they pay Rift Crests. **No points, perks or upgrades.**
- **`domain/StarChart.kt`**: 68 `Vision`s (five in odd tiers, four in even), each with a permanent id (**saved: never rename**; its ground's seed is the id's hash), a `VisionBiome`, a `VisionGuardian` and a `VisionShape`. `links` are derived from
  the ids, so adding a star can move lines. A star is `open` in Tier 1, lit, or linked to a lit one; Tiers 13–15 also need Act IV. `ChartState` (`chart=count;ids`) holds only what is lit.
- **Star-Lenses** (`Slot.STAR_LENS`, `Item.lens`, saved in the Crest's field): each named for one Vision, used up on opening. `Item.isMap` = Crest or Lens: same orbs, modifiers and juice (`RiftCrests.restriction`). Sources: Rift Guardians 55 % (the first
  always), Acts III–IV's champions and bosses, Visions; `StarLenses.pick` never gives one the hero can't open. A star's first lighting always leaves a lens for a way it opened. Own stream (`visionRandom`).
- **A Vision** (`GameEngine.openVision`, `VisionRun`, `Zone.STAR_VISION` at `World.VISION_X`, last on the map): its creatures have `rift` **and** `vision` set, so they take Rift rules (`openMap` is whichever is open). The Guardian waits in its hall, no
  progress bar. The late bosses' own-arena checks are skipped with `!e.vision`, their second phase comes from `updateVision`, and Aurelion has no Tempest there. Leaving or falling spends the lens.
- **`engine/OrganicGen.kt`**: hollows joined by meandering 3–6-tile ways, noise, a cellular automaton round a protected core, stone islands kept only where one can walk round them, then 45° `Bevel`s (solid in `World.isSolidAt`, a slope in `resolve`).
  `vision(seed, shape, x)` and `rift(layout, seed, …)`: a Rift keeps `RiftGen`'s random chambers, worn organic. The campaign's own maps are as they were. **Changing the generator changes every named Vision.**
- **`ui/OrganicArt.kt`**: paints 8 × 8-tile squares once onto bitmaps from the tileable `ground_*` textures (`tools/make_ground_textures.py`), tinted by a biome's `GroundStyle`; five a frame at most. `tools/make_star_art.py` makes the
  lens and the Astrolabe's rings. Neither kind has a `SpriteManifest` entry: they are listed in `SpriteBank.GROUND`.
- **`ui/StarChartViews.kt`**: `ChartLayout` (pure: slide, pinch, wheel; left to right, or bottom to top on an upright canvas) and the pane, which shows its own refusals. The hook adds `chart`, `lenses`, `vision`. Version 0.74.
