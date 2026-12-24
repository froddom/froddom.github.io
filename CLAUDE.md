# Froddom — Woodland Real-Time Action-RPG (Android + Web)

Top-down Diablo II / Path of Exile-style ARPG in the medieval woodland realm of **Froddom**. Four classes (Ginger Cat Paladin, Mole Warlock,
Teddy Bear Guardian, Weasel Skirmisher), six save slots, the Oakhaven Watch hub, the campaign **"Act I: The Oakhaven March"** (Quests I–IV:
Briar Hollow → Abbey Causeway → Sunken Abbey → Coppermill Foundry → King's Highroad, bosses Grimfang / Abbot Hollowbone / Foreman Ironwhisker /
High Inquisitor Vane), the Shattered Crown Rifts endgame and **Act II: The Glow-Root Depths** (Sessions 45, 49–52; Quests V–IX, final boss Matriarch Vespera) below Vane's Court, and **Act III: The Sunstone Spire** (Sessions 60, 61 and 65; Quests X–XII, final boss Archon Solarius) above the caverns, and **Act IV: The Fallen Star** (Sessions 69 and 70; Quests XIII and XIV, Star-Seer Aelira, Lord Malakor) beyond it. One Kotlin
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
           SharedStash, GameSettings, UniquePower, DevPreset (TESTING43), Act2State, Act3State, Act4State
  engine/  pure real-time simulation: Vec2, World (+ Wilderness, Palisade, Hedgerow, Deepdelve, ProvingGround layouts), Entities,
           Champions, SunstoneApproach, ClockworkBelfry, SunstoneSummit, SpireGround, StarfallSanctum, AstralCauseway, CorvusFight, SolariusFight, AeliraFight, MalakorFight, TrackTraps, CombatEngine, GameEngine (frame update, skills, AI, bosses, loot, quests, traps), Traps, ZoneDressing, RiftGen,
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
Krag, Vespera, Corvus, Solarius, Aelira or Malakor: judge those six by hand.)*

## Session 66: Archon Solarius's hand-inked poses, the Clockwork Sentinels' own art, icons for Crests 9–12 (`Session66Test`; no balance number changed)
- **Sheets on white pages** (`WHITE_PAGES`, `key_white` in `slice_sprites.py`): `sheet_solarius`, `sheet_clockwork_sentinel`, `sheet_rift_crests_9_12`. The page (every channel > 238) is flood-filled from the border,
  then its closed-in patches; light painted as a fade into it becomes translucent; the listed discs stay white-hot. Saved lossless. The recolouring code is gone. A full slicer run takes over two minutes: use `--only <sheet>`.
- **`SolariusPose`** (`IDLE`, `SWEEP`, `CHANNEL` for the lances and the Sun-Ring, `PHASE_TWO` at rest from half health) → `SpriteId.solarius`. `Enemy.poses` (`PoseTrack`, stepped in `updateSolarius`) cross-fades them over
  0.14 s in `drawSolarius` (`SpireArt`), which also lights his staff, hand and crest. He hovers and glides, never hops. A Sentinel wears `SENTINEL_STRIKE` while it winds up and strikes.
- The hook's `act3.solarius` adds `sprite`. Version 0.66.

## Session 67: Uniques to iLvl 40, three pinnacle Uniques, the Moles' gear order in the bot, parallel tests (`Session67Test`)
- **Uniques**: every deep one's window now ends at `SUMMIT_ITEM_LEVEL` 40 and `UniqueItems.levelIn` holds them to 40 (30 before). `UniqueMight` is unchanged up to iLvl 30, then grows at `LATE_PACE` (half) to 40.
- **Pinnacle Uniques** (`ChaseUnique`, own bases in `UNIQUE_BASES`): **Solarius's Daybreak Staff** (37–40, `SUNLANCE`: every 4th blow, at most twice a second), **Corvus's Midnight Escapement** (amulet, 35–40, `CLOCKWORK_SHADE`:
  the spot a movement skill leaves is struck 0.8 s later, 1 s off its cooldown), **Dawnplate of the Last Light** (chest, 36–40, `LAST_LIGHT`: a shield under 40 % HP every 20 s; Rifts only, so Tier 10+).
  `UniqueSource.CORVUS` / `SOLARIUS`, bonus chances 8 % / 10 %. `AffixType.SPELL_POWER` is `unique`: no random roll picks it (but see Session 68). TESTING43 (Lv 29) isn't handed these.
- **Icons**: `tools/make_pinnacle_icons.py` puts `raw_sprites/act3_pinnacle_uniques.png` together from the user's own sheets (the Archon's staff and cuirass, the Belfry's pendulum), then `slice_sprites.py --only` cuts it.
- **Mole gear in the bot**: `BuildPreset.priorities = CASTER` ranks gear by a set order (Spell Power, Cast Speed, Crit, Max HP, Max Mana, Armour) in place of the damage formula. Flat Damage does
  feed spells (`heroHit`), so against the damage-weighted order it costs damage: over 15 campaigns at Solarius, Arcanist −17 %, Eldritch Overcharge −25 %, Lantern Conduit +7 %. (Session 68 mended that.)
  Version 0.67.

## Session 68: caster weapons worth a caster's hands, Krag's and Corvus's hand-inked poses (`Session68Test`)
- **Caster bases** (`ItemBase.caster`: a hand-held base with Spell Power: the three wands, Bramble-Staff, the three tomes, Venom-Spire, Sun-Lantern, Daybreak Spire). `CasterGear.spellPower(iLvl, share)` adds
  6 % a level over iLvl 11–20 and 1 % a level after (74 % at iLvl 40): wands and the pinnacle staff take all of it (lower tiers less), staves 75 %, tomes 20–30 %. Nothing lost a stat; items made before keep what
  they were saved with. **No staff or Heartwood Maul is two-handed** (only the Geode Great-Maul is), so a wand has to beat a maul on its own, and does from about iLvl 24; with a tome, from iLvl 20.
- **Caster affixes**: `CasterGear.WEIGHTS` on those bases, for drops, orbs and legends' random lines: Spell Power (only there), Cast Speed and Crit Chance first, Attack Speed next to never. `AffixType.ROLLABLE` and
  every other base's seeded stream are unchanged: **pass the base to `rollAffixes` / `pickAffixType`**. Flat Damage keeps a fair share, because it feeds spells.
- **How steep**: a steeper late climb, or heavier caster weights, broke `normalPacksAreStillFights` (Moles in Act III). At 15 campaigns a build the Moles' figures swing widely: compare 60. v0.67 → v0.68 at 60 (Arcanist / Conduit / Overcharge):
  Vane won 42 / 39 / 58 → 62 / 51 / 61 %; DPS on Corvus 2961 / 2664 / 2128 → 4045 / 3579 / 3993, on Solarius 3958 / 3176 / 4326 → 5218 / 4502 / 5255.
- **`BossPose`** (`KragPose`, `CorvusPose`, `SolariusPose`): `SpriteId.boss(pose)`, stepped for all of them in one line of `update`, cross-faded by `drawPosedBoss`. Krag: `SLAM` also when he calls his brood, never for
  a lunge step (`Enemy.stepped`), `CHARGE` through the whole run, `ENRAGED` at rest from half health. Corvus: `DASH`, `TOLL` (chime and echo), `SHADOW_FLOCK` from half health.
- **Slicer**: `SMOKY_PAGES` (grey smoke, dust and flame rims become translucent), `WHITE_GAPS` (rents too small to tell from glints); `flip` now mirrors a `feet` point too.
- The hook's `act2.krag` and `act3.corvus` add `sprite`. Version 0.68.

## Session 69: Level 50, iLvl 41–50, Rift Tiers 13–15, and Act IV's first chapter, the Starfall Sanctum (`Session69Test`)
- **Caps**: `Progression.MAX_LEVEL` 50 (49 points; every bot preset's path has 49 ids). Levels 40–50 cost `Progression.LATE_XP`: Act III pays about six levels past 40, which the old cap hid; the bot now meets Aelira at Lv 43. `LootGenerator.STARFALL_ITEM_LEVEL` 50 once `Act4State.open` (Quest XII handed in, or the lift taken), 40 before. `sunstoneScale` and
  `CasterGear.spellPower` run on (×1.8 and 84 % at iLvl 50); Unique windows end at 50 and `UniqueMight` grows at `STARFALL_PACE` past 40. Nothing at iLvl 40 or under changed.
- **Tiers 13–15** (`Rifts.STARFALL_TIER`; `SUMMIT_TIER` stays 12): monsters, loot and XP ceilings 44 / 47 / 50, nothing under iLvl 41. Crests from the Sanctum's champions, Aelira (`sanctumTier` / `aeliraTier`; her first
  fall always leaves one) and Tier 12+ Rifts; the altar refuses them until `Act4State.open`.
- **`Zone.STARFALL_SANCTUM`** (`engine/StarfallSanctum.kt`, x 0 = `World.STARFALL_X`, last on the map; Lv 41–44; `isAstral`, and `isLateAct` = deep, spire or astral). The Starlight Lift in the Archon's Rest runs once Solarius falls; the
  Astronomer's Lee (`World.inLee`) is haven, waystone and Act IV's hub. Astronomer Lyra is `NpcKind.ASTRONOMER` (Vesper until Session 70: Gatekeeper Vesper is Act I's). Own stream `starfallRandom`, reset `ResetArea.SANCTUM`.
- **Pulsing Astral Wells** (`WELLS`, `updateWells`): `HazardKind.ASTRAL_WELL` every 5.4 s, 1.5 s of warning; none in the Lee or on the dais. **Creatures**: Stargazer (`blinkAway`, Session 37's rule), Void-Touched
  Owl-Knight (flanks and dashes like the Cave-Newt), Astral Golem (`STAR_QUAKE`).
- **Star-Seer Aelira** (`AeliraFight`, `updateAelira`, `readTheStars`): Crescent Glaive Sweep, Meteor Call (three `HazardKind.STARFALL`, one after another), from half health the Astral Nova (`Telegraph.Ring`) and ×0.72 fuses and
  breathers. She fights only on her dais (`World.onDais`). `AeliraPose` IDLE / SWEEP / CHANNEL / AWAKENED, from `sheet_aelira.png`.
- **Quest XIII** (`Act4State`, `act4=`): Lyra → an iLvl 44 Rare or a Unique, and the Star-Road arch lights (Session 70).
- **Stand-in art**: Lyra, the star crystal, banner and lift are `RECOLOURS` in `slice_sprites.py` (`--recolour` rewrites them), to be replaced when sheets come; never a boss.
- **Look**: `SpireArt`'s `Stonework` holds a region's masonry colours (`Sunlit`, `Starlit`); sky, wells, stars and Aelira's lights are in `StarfallArt`. The hook adds `act4` (`bridgeOpen`, `fragments`, `keepers`, `wells`, `stars`, `aelira`).
  `save_tool.py --act 4`. The bot plays on through Aelira, and beats her as it does Solarius: judge her by hand. Version 0.69.

## Session 70: Act IV's second chapter, the Astral Causeway and Lord Malakor; Astronomer Lyra; Act IV's own creature and Crest art (`Session70Test`)
- **Sheets**: `sheet_malakor`, `sheet_act4_enemies`, `sheet_rift_crests_13_15`, on white pages like Session 66's. `STARLIT_PAGES` / `STARLIT_HUES` turn violet and blue light painted as a fade into the page translucent.
  A raw sheet may be `.png`, `.jpg`, `.jpeg` or `.webp` (`raw_path`). The Stargazer now stands (no hover).
- **`Zone.ASTRAL_CAUSEWAY`** (`engine/AstralCauseway.kt`, x 0 = `World.STAR_ROAD_X`, last on the map; hook x 1521; Lv 45–47): once Quest XIII is handed in, walking into the Star-Road arch (or E) crosses, and its twin leads back
  (`walkStarRoad`; Aelira, back on her dais, doesn't bar it). The Starlight Sanctuary (`World.inStarSanctuary`) is haven and waystone; a fallen hero still wakes in the Lee, Act IV's hub. The Sanctum's three creatures at `GARRISON_BONUS` 4, champions
  likelier (`ROAD_ELITES`). `ResetArea.STAR_ROAD`; loot held to iLvl 45–47 (`astralLevel`); Crests 13–15 (`causewayTier` / `malakorTier`; his first fall always leaves one).
- **Pulsing Void Fissures** (`FISSURES`, `updateFissures`): `HazardKind.VOID_FISSURE` strikes along a segment (`Hazard.radius` is its half-length, `angle` its lie; `AstralCauseway.strikes`), every 4.8 s, 1.4 s of warning; none in the Sanctuary or on the altar.
- **Lord Malakor** (`MalakorFight`, `updateMalakor`): Void Cleave (a 5-tile crescent), Astral Rift Pull (a marked `VOID_RIFT` that drags within 9 tiles, slower than any hero walks, and bursts 1.9 s on), from half health Void Lightning (five `VOID_BOLT`s)
  and ×0.72 windups. He fights only on his altar (`World.onAltar`). `MalakorPose` IDLE / CLEAVE / CHANNEL / SHATTERED.
- **Quest XIV**, *Warden of the Star-Road* (`Act4State.warden`, three more fields in `act4=`): Lyra → an iLvl 47 Rare or a Unique, and the star gate behind the altar opens. The finale (Lv 48–50) isn't built: **it hangs its way in on `NpcKind.STAR_GATE` / `roadCleared`.**
- A warp clears `hazards`: a test that sets the hero down with `placeHero` puts its hazard back. The hook's `act4` adds `causeway`, `warden`, `gateOpen`, `garrison`, `fissures`, `rifts`, `bolts`, `malakor`. Version 0.70.
