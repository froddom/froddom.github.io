# Froddom — Woodland Real-Time Action-RPG (Android + Web)

Top-down Diablo II / Path of Exile-style ARPG in the medieval woodland realm of **Froddom**. Four classes (Ginger Cat Paladin, Mole Warlock,
Teddy Bear Guardian, Weasel Skirmisher), six save slots, the Oakhaven Watch hub, the campaign **"Act I: The Oakhaven March"** (Quests I–IV:
Briar Hollow → Abbey Causeway → Sunken Abbey → Coppermill Foundry → King's Highroad, bosses Grimfang / Abbot Hollowbone / Foreman Ironwhisker /
High Inquisitor Vane), the Shattered Crown Rifts endgame and **Act II: The Glow-Root Depths** (Sessions 45, 49–52, 79; Quests V–X, final boss Matriarch Vespera) below Vane's Court, and **Act III: The Sunstone Spire** (Sessions 60, 61, 65 and 79; Quests XI–XIV, final boss Archon Solarius) above the caverns, and **Act IV: The Fallen Star** (Sessions 69 to 71; Quests XV to XVII, final boss Celestial Sovereign Aurelion) beyond it. One Kotlin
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
- Version: `froddom.version` in `gradle.properties` (**bump it each session**) is the APK's `versionName` (`versionCode` = major × 100 + minor) and, with `git rev-parse --short HEAD`, the generated `BuildInfo.LABEL` shown top-left on the title screen (`v0.50 · <hash>`).
  **Commit the source before `publishWebToDocs`, then commit `docs/` separately**, so the web label names the source commit (uncommitted
  changes outside `docs/` add `+dirty`; an untracked `raw_sprites/*.png` does too: add it to `.git/info/exclude` only while publishing).
- Signed release APK: `./gradlew assembleRelease` → `app/build/outputs/apk/release/froddom-v<version>-release.apk` (R8 + resource shrinking, ~4 MB).
  Signing reads `keystore/keystore.properties` beside `keystore/froddom-release.jks`, **both git-ignored and only on this machine**; without
  them the release assembles unsigned. `app/proguard-rules.pro` keeps every `com.example.froddom` enum's names (saves persist enum names).
  Release and debug keys differ: switching needs `adb uninstall`, which wipes saves.
- Driving the game from adb: `input motionevent DOWN/MOVE/UP` holds the floating thumbstick (left 42% of the screen); a separate `input tap`
  cancels a held gesture (adb reuses one pointer id). The simulation runs in real time: script a route and its screenshots in one shell command.
  Compact-phone check: `wm size 720x1280 && wm density 320` (640 × 360 dp), then `wm size reset && wm density reset`.
- **Balance bot** (Session 62): `./gradlew balanceSim [--runs N] [--preset bear] [--humanReaction] [--acts N]` (Session 71: nothing is dodged sooner than 0.35 s after it shows; Session 90: `--acts 3` stops there, without the endgame: 10 runs of 12 in 45 s) plays the whole campaign headless with every build preset and prints a boss
  table (5 runs of 12 builds take ~6 min, there are 16 now; also `shared/build/reports/balance.txt`; `-Dfroddom.trace=true` narrates). Run it after touching bosses, XP, loot or passives.
- **Balance report** (Session 63): `./gradlew balanceReport [--runs N] [--preset bear]` runs the bot (15 campaigns a build, 20 minutes for 16 builds) and prints `balance_report.pdf` at the repo root (committed).
  Its section 4 (Session 75) is the post-Act III Rift detour. Section 5 (Session 78) is the pacing Act by Act, section 6 (Sessions 82, 83) the ladder climbs, plain against crafted Rare; section 7 (Session 84) Tier 15 after 0, 15 and 40 farmed maps. Restyle it without playing again: `python3 tools/generate_balance_report.py [--html page.html]`, which reads `build/reports/balance_sim.json` (every `balanceSim` writes it). Standard library + headless Chromium (`$CHROME`, the PATH or Playwright's).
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
  (1117, 167), Ctrl+A, type `TESTING43`, Enter Froddom (1117, 669). Esc → "Trap Proving Ground" at the foot of the pause menu. E at spawn opens
  the waystone menu (Deepdelve Travel at (958, 599)). Clicking a `state().npcs` entry's screen coords walks to it and uses it.
- **Mobile check** (Sessions 72, 76, 77, 81, 82): `node tools/test_mobile_web.mjs [folder]`, run from a dir with `playwright-core`, serves `docs/` and plays Respec, the Pack, the stash, the merchant, the forge, the Bestiary and the drawer's tabs in both editions at 360 × 800 and
  1280 × 720 (run `EDITION=js` and `EDITION=wasm` side by side; `ONLY=forge` picks one).
- **Vision editor check**: `node tools/test_vision_editor.mjs [out dir]`, half a minute. **Frame times** (Sessions 112, 114): `node tools/bench_mobile_web.mjs [folder]` with nothing else running; `node tools/test_graphics_quality.mjs [folder]`.
- Compose draws into a canvas inside a shadow root under `#froddom` (`document.querySelector('#froddom canvas')` is null); copy it to a 2D canvas
  inside rAF for exact frames. Mobile: `newContext({viewport 844x390, deviceScaleFactor 3, isMobile, hasTouch})`. Keyboard input switches the HUD
  to desktop controls, so screenshot the touch HUD first. Headless SwiftShader runs ~40–60 fps.

## Architecture rules
```
shared/src/commonMain/kotlin/com/example/froddom/
  domain/  pure rules & data: Stats, HeroClass/Skill, HeroState (immutable progress), Item/Affix/LootGenerator/ItemBase, ItemSet,
           CrownRune/CrownRunes, RiftCrest/RiftCrests, TownHint, StashTab, RespecPrompt, CraftOrb/OrbCrafting, ForgingPotential, Blacksmith, PassiveTree, Progression, quests (QuestState, RegionQuest, Expedition,
           QuestLedger, QuestBadges, RuneSwap, ElderDesk), VisionBlueprint, Json, Story/Chronicle, Rift, LootFilter, Waystone, ActPacing, SaveCodec/SaveSlots,
           SharedStash, GameSettings, UniquePower, Apex, DevPreset (TESTING43), Act2State, Act3State, Act4State
  engine/  pure real-time simulation: Vec2, ActPressure, MapPressure, RunesawHalls, GildedMews, World (+ Wilderness, Palisade, Hedgerow, Deepdelve, ProvingGround layouts), Entities,
           Champions, SunstoneApproach, ClockworkBelfry, SunstoneSummit, SpireGround, StarfallSanctum, AstralCauseway, StarCrownObservatory, CorvusFight, SolariusFight, AeliraFight, MalakorFight, AurelionFight (+ Tempest, CloseBlow), VisionGuardians, ApexFight, ApexSanctum, TrackTraps, CombatEngine, GameEngine (frame update, skills, AI, bosses, loot, quests, traps), Traps, ZoneDressing, RiftGen,
           Automap/Fog, Bestiary, Wanderers, SpriteAnimation, Atmosphere, BogPools, ScrapVortex, VoidWave, OrganicGen, SureMath, VisionCast, VisionPrint, BlueprintGround
  data/    HeroRepository over a SaveStore (androidMain DataStore, webMain localStorage `froddom_hero` JSON with the same keys), SaveFile (the portable backup)
  audio/   SoundEngine + SfxSynth (pure foley synth) over expect PlatformSoundOutput (SoundPool / WebAudio)
  ui/      Compose: GameViewModel, FroddomApp, TitleScreens, GameScreen (HUD), Controls, WorldRenderer, ZoneArt, PropArt,
           VillageArt, TrapArt, SpireArt, StarfallArt, HazardArt, Polish, Glyphs, HeroDrawer, NpcDialogs, StashViews, ItemViews, LootFilterViews, Automap, SpriteArt,
           SpriteManifest (GENERATED), OrganicArt, RealmArt, CampaignGround, Platform (PlatformHost seams), theme/
shared/src/webMain/kotlin/.../web/   Main.kt (mount, keys, mouse), WebFonts, WebTextInput, DebugHook (the state() hook)
```
- **`domain/` and `engine/` have zero Android or Compose imports**; commonMain has no `java.*` / `android.*`. Randomness is always an injected
  `kotlin.random.Random`, seeded in tests. New features get their **own stream** (`seed * K + C`) so existing seeded streams stay unchanged.
- **Frame loops never iterate a live entity list** when the body can run gameplay callbacks (`hurtHero`, `kill` mutate them): use
  `GameEngine.forEachSnapshot`, prune with `removeAll` afterwards (`HazardCrashTest`).
- `HeroState` is immutable persistent progress; `GameEngine` owns per-session state and exposes `hero`, `events` (drained by the ViewModel),
  `cues` (sounds) and action methods. Never mutate engine state from a composable; go through the ViewModel.
- **State-driven rendering**: `GameViewModel.runFrames` → `onFrame` steps the engine and bumps `frameTick` (Session 85: at most 60 a second, and not while `AppState.resting`); the world `Canvas` reads it inside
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
- `MainActivity` follows the Screen Orientation setting (Session 104), handles orientation changes itself, runs edge-to-edge and immersive with `shortEdges` cutout mode.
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
- Track traps (Session 88: sawblades and the pendulums under their archways) are Session 60's `TrackTraps.kt`, apart from these.
- Patterns: **`SEQUENCED_TRACK`** (single-file tracks: both Causeway bridges, Trial cellars' Wing 1, Proving Ground Course 1) driven by one
  `TrackProgram`; **`CHECKERBOARD`** (bank = (row + col) % 2: Vane's Court plazas, Trial cellars' Wing 2, Course 2) on `CHECKER_TIMING`;
  **`ROLLING_WAVE`** (`Traps.rollingWave`: the Sunken Mycelium's three catwalks, one wave after another); `BANKED_BRIDGE` is unused. Other spike plates (Course 3) keep the 5.2 s `BEAT` (2.6 / 1.2 / 1.4). Cleavers: 3.3 s rest, 1.2 s telegraph,
  0.7 s slam within the 5.2 s beat. Fire jets exist but are laid nowhere (tests only).
- Damage: spikes `SPIKE_SHARE` 0.16 × `referenceHeroHp(level)` once per strike + `SPIKE_SLOW` 0.55 for 1.1 s + (Session 46) a minor Bleed;
  cleaver 0.22 × + a 3 s Bleed (0.06 × reference HP per second of movement, `BLEED_TICK` 0.25). Raised spikes and a slamming blade catch
  dashes / leaps / blinks along the swept segment (`FloorTrap.crosses`, `pierce = true`); SAFE / WARNING plates are free to cross.
- Gauntlets are 90° dog-legs of ≥ 18 tiles (`Traps.Course`, `World.causewayCourse` / `courtCourse` / `cellarCourse`); never in Rifts.
- Sounds: `TRAP_CLICK` on warning, `TRAP_CLANK` as spikes rise, `SPLINTER` for a cleaver, within `CLEAVER_EARSHOT` 11.

**Sessions 40 to 115 are told in full at the end of `CHANGELOG.md`; what follows is what of them is still in force.**

*(Sessions 40 to 61: hazards, gauntlets, TESTING43, sequenced tracks, Act II, respecs, Crown-Runes, Crests, Rift XP, Krag, track traps, the Approach and the Belfry.)*

*(Sessions 62 and 63, portable saves on Android, `save_tool.py`, the balance bot, `CombatLog` and the balance report. Still in force: **a new
hazard or telegraph kind needs a branch in `BotPilot`; a skill's delayed damage needs `from(origin) { }`, a trap's or hazard's `threatened(cause) { }`; a new preset needs a `Playstyles.ALL` entry**;
and `save_tool.py` mirrors the game's constants, so extend both.)*

*(Session 64, `EnemyType.toughness` / `might`. Still in force: a boss attack sized by
`referenceHeroHp` multiplies by `Enemy.might`, and town stations stand ≥ 3.8 tiles apart.)*

*(Session 65, the Mole's late curve, the Sunstone Summit, Archon Solarius, Quest XII, iLvl 40 and Rift Tiers 9–12. Still in force: the bot reads telegraphs too well to die to
Krag, Vespera, Corvus, Solarius, Aelira or Malakor: judge those six by hand (Aurelion does kill it).)*

*(Sessions 66 to 68, the white-page sheets, `SolariusPose`, Uniques to iLvl 40 and the three pinnacle ones, the Moles' gear order, caster bases and affixes, Krag's and Corvus's poses. Still in force: a white-page sheet goes in `WHITE_PAGES` and is cut with `--only <sheet>` (a full slicer run takes over two minutes); every boss's poses are a `BossPose` mapped by
`SpriteId.boss`, stepped in `update` and cross-faded by `drawPosedBoss`; **pass the base to `rollAffixes` / `pickAffixType`**; a Mole build's figures swing widely, so compare 60 campaigns.)*

*(Session 69, level 50, iLvl 41–50, Rift Tiers 13–15, the Starfall Sanctum and Star-Seer Aelira. Still in force: `isLateAct` = deep, spire or astral; the Lee is Act IV's
hub; stand-in recolours go in `RECOLOURS`, never a boss.)*

*(Session 70, the Astral Causeway, the Void Fissures, Lord Malakor, Quest XIV and Astronomer Lyra. Still in force: violet or blue light painted as a fade into a white page goes in
`STARLIT_PAGES` / `STARLIT_HUES`; a warp clears `hazards`, so a test that sets the hero down with `placeHero` puts its hazard back.)*

*(Sessions 71 to 73, the Star-Crown Observatory, Sovereign Aurelion, the Astral Tempest, close blows, Quest XV, `--humanReaction`, the Respec prompt, upright phones, `GearAttributes` and the Atlas's removal. Still in force: Aurelion's Tempest can't be skipped, so a test needs three killing blows; **toasts lie under every modal: a modal must show its own refusals**; a new `StatKind` needs a `StatRole` per class;
**don't bring the Shattered Crown Atlas or "Roll Mods" back unasked**; what v0.72 saved of them is ignored.)*

*(Session 74, the Star Chart, its 68 Visions, Star-Lenses and `OrganicGen`. Still in force: **Froddom has two separate, mutually feeding endgames**, Crest-opened Rifts at the Rift Stone
and Star-Lens-opened Visions at the Starlight Astrolabe: nothing of the chart's on the Rift Stone, **no points, perks or upgrades** on either; Vision ids are saved, never rename; changing `OrganicGen` changes every Vision; a Vision's creatures have
`rift` **and** `vision` set; ground textures are listed in `SpriteBank.GROUND`, not the `SpriteManifest`.)*

*(Session 75, Set bands and the four endgame Sets, XP by level difference, the Rift ladder's levels and gates and the Rift detour. Still in force: **a Set piece takes Tempering and
no orb at all**; Rift Tiers 1–4 open with Solarius's fall, Tiers 5–15 and the Star Chart with Aurelion's (`HeroState.riftsOpen(aurelion)` opens them for a test's hero); change a Set bonus and rerun `Session75Test`; every slot has a
Unique at every iLvl.)*

*(Session 76, personal stash tabs: `completedActs` is derived, never saved; under `NARROW_MODAL` (520 dp) the Pack, the stash, the merchant and the forge stack.)*

*(Session 77, the stacked merchant and forge, Vision blueprints and `tools/vision_editor.html`. Still in force: **run `./gradlew exportVisions` after changing `OrganicGen`, a star, `styleOf`,
`VisionCast`, a prop's art or the sprites**; the editor repeats `OrganicArt`'s painter, `faults` and `drawObstacle`'s sizes in JavaScript, so change them together; a Vision's shrine and chest ids start at 10 000.)*

*(Session 78, per-Act pacing (`sim/ActTimes.kt`): its clock leaves out walking and towns: **compare Acts with it, don't quote it as play time**.)*

*(Session 79, quest XP, `ActPressure`, the Runesaw Halls, the Gilded Mews, sawblades and the brick walls. Still in force: a main quest pays `Progression.turnInXp(level)`; **tune an Act in `engine/ActPressure.kt`, not in the
enemy table**; the Halls and the Mews lie east of the Observatory, so a "this far east is Act IV" check must rule them out; **Abbot Hollowbone's stats, damage and telegraph timings stay as they are, by request**.)*

*(Sessions 80 and 81, the five minibosses' own poses (`engine/MinibossPoses.kt`) and the Bestiary on upright phones. Still in force: miniboss poses are looks only, **by request: no stat, damage or timing goes with them**.)*

*(Sessions 82 and 83, the balance bot's ladder climbs, straight and on crafted Rare maps, and the drawer's short tab names. Still in force: start a second bot from **`g.saveState()`**, not `g.hero`, whose `nextItemId` is stale.)*

*(Session 84, `engine/MapPressure.kt`: **tune the ladder (Tiers 5–15) there** and rerun `balanceReport`.)*

*(Session 85, frame pacing for the battery (`ui/FramePacing.kt`, `AppState.resting`). Still in force: **nothing may animate by `rememberInfiniteTransition`**, use `rememberAmbientClock`;
whole-view gradients are a `veil(...)`; compare CPU only at the same spot.)*

*(Session 86, the campaign's ground in ready-painted squares (`ui/CampaignGround.kt`, `GroundSquares`). Still in force: **`paintGround` may not depend on time, the hero or anything that isn't in the cache's
`Key`; a new thing that changes a tile must raise `World.groundVersion`**; call `ImageBitmap.settle()` on a picture that is done.)*

*(Session 87, 30 frames a second in an idle haven and the Galaxy S23 audit. Still in force: a new lasting effect in a hub belongs in `GameEngine.tranquil`; on a phone compare CPU cycles, not %; try things on a phone
holding real saves in a scratch copy with an `applicationIdSuffix` (delete its copied `.gradle`).)*

*(Session 88, the Act II and III playtest fixes (parked sawblades, swinging pendulums, `World.slide`, each Act's own portal hub, `clearedGuards()`). Still in force: keep Krag's hall free of anything bigger,
he charges in it; every knockback and push goes through `World.slide`; a gate in a north wall stands at the wall's foot + 0.05.)*

*(Session 89, Corvus's 60,009 HP, `OrbCrafting.CAMPAIGN_WEIGHTS`, Gorrath's round and the Great Sun-Standard's hold (`engine/StandardHold.kt`). Still in force: any creature can be given an `Enemy.round`;
nothing of a hold is saved; `sealMask` and `standardMask` 7 still means done, 1 to 6 counts as not done; `EnemyType.AMBER_CHRYSALIS` stays only because saves name it.)*

*(Session 90, the Sunsworn at the Great Sun-Standard and the Berserker's thirst (Bloodthirsty Vanguard's Life on Hit 7). Still in force: a Sunsworn Bell-Warden's weight belongs in his telegraphed toll, not his swing; the
Berserker's deaths are long-tailed, so **judge it by 60 campaigns, not 10**; `balanceSim` prints a QUEST XIII table.)*

*(Session 91, the closer camera on upright screens (`Camera.unitFor`) and v0.91's balance report. Still in force: **an upright view reaches only 8.3 tiles to either side**, so think of
portrait when a telegraph starts farther off.)*

*(Sessions 92 and 93, the Arcane orb that strikes once, no stash in the Belfry and Quest XIII's last wave. Still in force: stash ids are kept (3 is unused); in Quest XIII's last wave **add stars, never heavier
ones**: from about 1.6 `blows` a Falconer's dive fells the lightest Mole from full health.)*

*(Session 94, the Endgame Masteries (`PassiveTree.masteries`) and the Build Suggestions. Still in force: draw and test the web with `nodesFor(heroClass)`; Mastery ids are saved, never rename; **the 16 builds' passive
order lives in `domain/BuildGuide.kt`** for the game and the bot alike; 10 campaigns can't tell a change of a few percent apart.)*

*(Session 95, the four towns (`World.isTown`, `inTown`) and `domain/Unlock.kt`'s two announcements. Still in force: use `inTown` for a town's rules and `inHaven` for safety; run `Session95Test`
after moving or adding a townsperson (their plates may not overlap); **Abbot Hollowbone and Act I open no Rift**.)*

*(Session 96, every way out names its town, `mapHome`, both stations in the Lee, Regal on one-modifier maps and the chart's Magic and Rare completions. Still in force: a new portal kind needs a row in `Session96Test`, a
`plateLabel` branch and a place in `WAYS_OUT`; new boss portals are `NpcKind.airy`; use `world.riftStones` / `astrolabes`, never one position; `GameEngine.chartBonus = false` keeps the bot's Visions without the chart.)*

*(Session 97, the map sustain curve (`RiftCrests.mapOdds`), Star-Offerings, `MapSynthesis` and the endgame guide. Still in force: a first star leaves no sure lens; `StarOffering` ids are saved, append only;
**a browser test seeds `guide=true`** or meets the guide; `tools/test_star_chart.mjs` plays it all (`WALK=tray|three`) and taps by place, so mend `SPOTS` when the pane's rows move.)*

*(Session 98, Attuned Stars, the Orb of Starfall and the Sundered Guard. Still in force: **read a map modifier's number through `plan.mult` / `curse` / `labelAt`**, never its constant alone (`ZENITH` has
`RiftPlan.power` 1.25); a map's `fate` is saved, append only; the bot never uses an Orb of Starfall.)*

*(Session 99, the six Vision Realms, the six Guardians, `RealmKin`, Waystone Pads and lens badges. Still in force: use `RealmKin.of` in an AI `when`, not the type; `GroundStyle.deep` is repeated in the editor's
`depths`; a blueprint's `"realm"` and `"pads"` are optional; the 12 realm sheets go through `SOFT_PAGES`. Its wings and pads on every Vision are gone since Session 101.)*

*(Session 100, `SureMath`, `VisionPrint` and the Guardians of Tiers 11–15 (`MapPressure.guardian`). Still in force: **a Vision is the same place on every platform**, so in `OrganicGen` and `VisionCast` no `Float` sums, no `kotlin.math`
sine, no hash order and **no random draw inside `sortedBy` or a comparator**; after a wanted change run `exportVisions`, build the web, then `node tools/test_vision_layouts.mjs [folder]`; a told attack sized by plain damage uses `Enemy.feat`; the ladder's lever is
`VISION_PEAK`, judged by 10 campaigns; `raw_sprites/` is committed source, not scratch.)*

*(Session 101, one whole-pixel projection, Twin-Isles and playing on under an overlay. Still in force: **everything drawn goes through `Camera.sx` / `sy`**, shake only through `Camera.nudged`; after touching the camera,
`OrganicArt` or `CampaignGround` run `node tools/test_vision_walk.mjs [folder]` (< 0.35 px); 12 Twin-Isles (`StarChart.TWIN_ISLES`), keep them rare; use `VisionCast.ground(v)`, not `OrganicGen.vision`; **never pause in `onPause`**, only `onStop`.)*

*(Session 102, the campaign's living ground (`ui/LivingGround.kt`, `ui/CampaignPaint.kt`) and nameplates clear of the buttons. Still in force: a new tone goes into an existing `GroundPaint.lay` of its
texture (a pass each is slow in a browser); place things by `groundHash` / `drift`, never a `Random`; an action button reports its place with `Modifier.hud`.)*

*(Session 103, the Celestial Apex. Still in force: Tier 16 is no star: ask `Apex.isApex(plan)`, never `StarChart.linked` / `index`, with its plan; `node tools/test_apex.mjs [folder]` holds the Sanctum to its print;
Aetherion's strength is `MapPressure.APEX`; the chart's stars are placed by `ChartLayout.at(v)`; painted light on a white page goes in `LIGHT_PAGES`.)*

*(Session 104, the paged guides, Screen Orientation, Crown-Runes compared and swapped (`domain/RuneSwap.kt`) and the Build Suggestions' roads. Still in force: a guide's page fits unscrolled at 1280 x 720, 800 x 360 and
360 x 800; the players' word "Jewel" = Crown-Rune; `BuildGuide.next` can always be taken and `WebLayout.bend` takes a link round a Mastery; **browser tests press buttons by name**: `Modifier.spot("name")` (`ui/Spots.kt`) puts a button's centre in
`state().spots`, gone while scrolled out of sight; `node tools/test_guides.mjs [folder]` (`ONLY=campaign|endgame|turn|runes|builds|crown|alt`, `SIZE=360`) plays it all; run the fights of `test_apex.mjs` with little else beside them.)*

*(Session 105, the guides seen once an account (`domain/SeenGuides.kt`). Still in force: whether a guide opens by itself is `vm.guides`, never the hero's `campaignGuideSeen` / `endgameGuideSeen`; **a browser test
seeds `campaign=true` (and `guide=true`) in any slot** or meets the guides.)*

*(Session 106: add to the Jewel Socket's panel in `socketParts`, so that the test sees it.)*

*(Session 107, first-time town hints (`domain/TownHint.kt`). Still in force: hint names are saved, append only; **a browser test seeds `town_hints_seen`** with all five or a banner may lie where it clicks.)*

*(Session 108, the pendulums' two blade pictures (`TrackTrap.swingAt`). Still in force: left to right the face-on crescent, over bridges the slanted one, one picture all the way; an `oblique` pendulum strikes along its
slanted beam; `tools/test_pendulums.mjs` lays the swing out.)*

*(Session 109, gamepads (`ui/Gamepad.kt`, `PadNav.kt`) and the jewels' comparison. Still in force: **anything to tap or scroll in `ui/` uses `PadNav.kt`'s own `clickable`, `verticalScroll`, `horizontalScroll`** (no import),
lazy lists `padScroll`, canvases `padPoints`, sliders `padAdjust`, a new dialog `modalScrim`; `node tools/test_gamepad.mjs [folder]` plays with a make-believe DualSense.)*

*(Session 110, the painted Void Fissures and the pad's town hints (`Pad.answer`). Still in force: **don't run the
tests and the web builds in one Gradle call**.)*

*(Session 111, the pad's map (`MapView`), ground loot gone round (`GameEngine.cycleLoot`, `lootPick`, `vm.lootTarget`) and Hero & Bag by pad. Still in force: a **gamepad's own** touchpad clicks as `PadButton.TOUCHPAD`; other trackpads and mice click on.)*

*(Session 112, the web edition on phones (`devicePixelRatio` capped in `index.html`, Graphics Quality) and L3 as Hero & Bag. Still in force: anything in the HUD that reads `frameTick` needs its own layer and a
`derivedStateOf`; hand a HUD panel `hud.steady(...)`; what stands on the ground goes into `Bodies.add(y) { }`; the ratio is read once, so a change waits for a reload; leave the sprites' size.)*

*(Session 113, the Threefold Crown builds: 16 in `BuildGuides.ALL`, `BuildPreset.ALL` and `Playstyles.ALL`, in the same order. Still in force: a test that plays `BuildPreset.ALL` grows with every build; if `publishWebToDocs` hangs after
the test suite (daemon's 2 GB full), add `-Pkotlin.daemon.jvmargs=-Xmx4g`.)*

*(Session 114, phones' browsers by the draw call (`ui/Thrift.kt`, `GraphicsQuality.light`, Show FPS). Still in force: **no `alpha` on a `graphicsLayer` that is always in the HUD**; a picture still painted on is uploaded every frame, so
`settle()` a copy; one step a frame (`FramePacing.step`); `GL=1 node tools/bench_mobile_web.mjs` counts the calls.)*

*(Session 115, Crit Overflow (`./gradlew critCheck`) and the account's achievements (`domain/Achievement.kt`). Still in force: deed names are saved, append only; **a new attack of the Abbot, a realm
Guardian or Aetherion that is told beforehand goes into `engine/Untouched.kt`'s rule**; `tools/test_achievements.mjs`.)*

## Session 116: touch controls on upright phones, and Move Controls (`Session116Test`)
- `ui/TouchLayout.kt` (pure, dp of the HUD's safe area) places the thumbstick and the action buttons. Upright phones: the right half only, 20 dp higher, two tiers of three; under 344 dp of safe width (Android's gesture strips on a
  360 dp phone) three tiers of two. Landscape and upright tablets keep the old arc. **A new touch button goes into all three clusters.**
- Pause menu → Move Controls (`ui/MoveControls.kt`, touch only): drag, Save, Reset Default (this way up only, kept by Save), Cancel / back. `GameSettings.controls`, `padP:` / `padL:`, whole dp from the default place, held to the screen.
- `node tools/test_touch_controls.mjs [folder]` plays it all; `state().touch.boxes` has the controls' boxes. Version 1.16.
