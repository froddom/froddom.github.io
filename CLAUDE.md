# Froddom — Woodland Real-Time Action-RPG (Android + Web)

Top-down Diablo II / Path of Exile-style ARPG in the medieval woodland realm of **Froddom**. Four classes (Ginger Cat Paladin, Mole Warlock,
Teddy Bear Guardian, Weasel Skirmisher), six save slots, the Oakhaven Watch hub, the campaign **"Act I: The Oakhaven March"** (Quests I–IV:
Briar Hollow → Abbey Causeway → Sunken Abbey → Coppermill Foundry → King's Highroad, bosses Grimfang / Abbot Hollowbone / Foreman Ironwhisker /
High Inquisitor Vane), the Shattered Crown Rifts endgame and **Act II: The Glow-Root Depths** (Sessions 45, 49–52; Quests V–IX, final boss Matriarch Vespera) below Vane's Court, and **Act III: The Sunstone Spire** (Session 60; Quest X so far) above the caverns. One Kotlin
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
           Champions, SunstoneApproach, TrackTraps, CombatEngine, GameEngine (frame update, skills, AI, bosses, loot, quests, traps), Traps, ZoneDressing, RiftGen,
           Automap/Fog, Bestiary, Wanderers, SpriteAnimation, Atmosphere, BogPools, ScrapVortex, VoidWave
  data/    HeroRepository over a SaveStore (androidMain DataStore, webMain localStorage `froddom_hero` JSON with the same keys)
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

## Session 55: Rift Crests, the Exalt as a jackpot, the chase drops' pillar and chime (`Session55Test`)
- **Rift Crests** (`domain/RiftCrest.kt`: `RiftCrest(tier, mods)`, `RiftCrests`, `RiftJuice`) are `Item`s in `Slot.RIFT_CREST` with `Item.crest` (12th saved field, `tier:MOD.MOD`);
  not gear, never filtered. Tiers 1–`GATE_TIER` 4 stay free (`Rifts.freeTier`); **Tiers 5–8 open only with a Crest**, and nothing opens past 8 (older records stand).
  `GameEngine.insertCrest` sets one in the altar (`Rifts.fromCrest`, its biome is fixed by its id), `openRift` uses it up (`Rifts.crestBlocker`).
- **Orbs on Crests** (`RiftCrests.crafted`, no Forging Potential): Acorn Normal → 1–2; Bramble of Alteration adds a missing 2nd, else rerolls both (there is no Orb of
  Augmentation); Regal 2 → a 3-modifier Rare; Chaos rerolls a Rare to 4–6; Exalt adds a brutal one, up to 6; Unmaking removes one. Bench, hero drawer and altar all do it.
- **Brutal modifiers** (`RiftModifier.brutal`, Crests only; asked through `GameEngine.cursed(m)`): `REFLECT_PHYSICAL` (non-casters; summed and landed once a frame by
  `settleReflected`, 25 % Max HP cap), `NO_REGEN`, `LESS_RESISTANCE` (armour, reduction and block × 0.65: the game has no resistances), `SPORE_MINES`, `MONSTER_CRIT`,
  `TEMPORAL_CHAINS`. `RiftModifier.pays` sums to `RiftPlan.juice` × (1 + 12 % per modifier past the first): quantity, pack size (`RIFT_SURPLUS` pool, last in `enemies`), runes, Crests.
- **Crest drops** (`crestRandom`; none before `Rifts.pastGate`): Vespera's first fall always a Tier 5, then 35 %; Krag 15 %; Guardians 9–12 % on Tiers 1–4, 25 % on a bare Crest up to
  85 %; Act II's named Rares 2 %.
- **Exalts**: weight 0 in every random table and **not sold** (`CraftOrb.forSale`). Bosses and Guardians 1 %, named Rares 0.3 %; a heavy Tier 7–8 Crest up to 4 %
  (`OrbCrafting.guardianExaltChance`). Guardians from Tier 3 up drop a Chaos 75 % of the time.
- **Chase drops** (`LootDrop.isChase`: Exalt, Crown-Rune, Crest): `drawChasePillar` (`ui/Polish.kt`, additive light over the bodies), `drawChasePlates`, `SoundCue.CHASE_DROP` (the one
  bell in `SfxSynth.CHIMES`), a `Starlight` toast; an Exalt lies `CHASE_LINGER` 2.4 s before the magnet. A Crest's icon is the Rift Stone sprite in a tier-coloured glow.
- **Crown-Runes can't be forged any more**: only Guardians, Krag and Vespera drop them. `DetailColumn` (`ui/ItemViews.kt`) is the scrolling pane for every item card: a fade and
  "More below" while text waits underneath, back to the top for each item.
- The hook adds `rift`, `crests`, `orbs`, `chase`. Version 0.55.

## Session 56: Unique drop windows, six chase Uniques, Crest sprites, the scrolling materials list (`Session56Test`)
- **One Unique table** (`domain/UniquePower.kt`): `UniqueItem` (`minItemLevel..maxItemLevel` = `window`, `slots`, `weight`, `boostedBy`, `riftOnly`, fixed `lines`) over `RelicLegend`, `ParodyRelic`
  and `ChaseUnique`; `UniqueItems.eligible / pick`, `Item.unique`. `LootGenerator.roll` draws every Relic from it by weight (`BOOST` ×5 for a `UniqueSource`: KRAG, VESPERA, RIFT). No Unique for a forced
  slot at that level → a Rare. **Never raise a `minItemLevel`** (it is also the level requirement of saved items).
- **Windows**: Act I's Uniques end at iLvl 15–21; Thousand Thorns 17–30, Hollow Oak 18–30 and Stone of Gordon 20–30 carry on. `areaLevel` (the zone's or Rift's ceiling) ≥ `DEEP_LEVEL` 22 lifts a
  Unique's level to at least 22, so a low roll in the deep never brings an Act I one. **Creature drops go through `GameEngine.spoils(e, …)`**, chests and crates pass `areaLevel`.
- **Chase Uniques** (own `UNIQUE_BASES`, fixed lines × `ParodyRelic.BOOST`; powers scale with iLvl in `UniqueMight`, text from `UniquePower.describe(iLvl)`): Geode-Breaker Maul (crit → `settleQuakes`, once a
  second; bosses aren't staggered), Venom-Spire Staff (`applyVenom`, Mana on Kill), Chitin Aegis (`sporePulse`), Void-Root Striders (`VoidSnare`, `snareTimer`), Sun-Lantern (`updateSunLantern`, `auraScale`,
  `itemQuantity`), Crown-Shatterer's Signet (Rifts only; `shattererDamage`). `dropBossUnique`: Krag 6 %, Vespera 8 % on `uniqueRandom` (`seed * 181 + 71`), on top of their normal loot.
- **Two-handed** (`ItemBase.twoHanded`, the Maul only): `Equipment.displacedBy` puts the other hand's item in the bag; `equipBlocker` asks for a free slot when both hands are full.
- **Every Unique is a chase drop** (`LootDrop.isChase`): pillar, plate, chime.
- **UI**: `MaterialGrid` / `MaterialDetail` (Forge Shards + all orbs, tappable) replace `OrbPouchGrid`; the Equipped panel, orb list, Anvil and Runes tabs scroll in `DetailColumn` with its "More below" fade. Tiles are 42 dp when the drawer is
  under 300 dp tall. `drawItemIcon` draws `SpriteId.crest(tier)` / `unique(u)` / `rune(r)` everywhere.
- **Vane's approach** (`Traps.courtGauntlet`, `LairLayout.rooms`): stage 2 is 6 tiles wide, x 4–10: landing, two touching rows of three plates (**no stone between them**: the user tried it and disliked it),
  landing, then the 2-tile gate square before the middle plates. The lane south is x 1–3.
- **Slicer**: `Prop.peel` strips a glow painted as a fade into the magenta page. TESTING43 carries one of each chase Unique. The hook adds `uniques`, `snares`. Version 0.56.

## Session 57: Rift XP ceilings, rarer early Crown-Runes, tempered affix ranges (`Session57Test`)
- **Rift XP** (`Rifts.xpScale(heroLevel, tier)`, used by `GameEngine.killXp` for creatures and Guardians alike; closing a Rift pays no other XP): `BASE_XP` 0.40 ×
  `overlevelScale`: full up to the tier's `levelCeiling` (19, 20, 21, 22, 25, 27, 29, 31), then -40 points a level (0.6, 0.2) down to `OVERLEVEL_FLOOR` 0.05, so 2 % of
  the raw XP. It replaces Session 50's 3-levels-above-the-creatures rule. Tier 3 after Tier 3 from Lv 20 gives Lv 22 after three, 23 after four, and stalls at 24. Loot is untouched.
- **Crown-Runes**: Guardians 4 % on Tiers 1–3 (`EARLY_GUARDIAN_CHANCE`), 6 % on Tier 4 (`GATE_GUARDIAN_CHANCE`), Empowered or not; Tiers 5+, Krag and Vespera as before.
  The empty Jewel Socket's text is `NO_RUNES_HINT` (`ui/PassiveWeb.kt`).
- **Tooltips**: `affixLines` (`ui/ItemViews.kt`) prints the value and `LootGenerator.temperedAffixRange`, both after the Temper (`Item.temperPct`). Rolling and the Moonstone
  still use the untempered `itemAffixRange`.
- **The Lantern-Hold's north wall is masonry to the top of the map** (`World.cavernRockRow`, drawing only; `drawCavernMasonry` with `drawHoldWallLight` over the gloom), along both
  steps down too: the mine workings are up to 2.35 tiles tall and stuck out of the void over the old one-tile face. The user wants it to read clearly as a stone wall, not a dark
  outline. (Session 59 gave every cavern one.) Version 0.57.

## Session 58: Krag's beetle waves and Geode Bull-Charge (`Session58Test`)
- **Waves** (`KragFight` in `engine/KragTactics.kt`, `GameEngine.updateKrag`): at 75 / 50 / 25 % of his health Krag calls 2 / 3 / 4 Crystal-Shell Beetles, each threshold once a fight
  (`Enemy.thresholdsCrossed`), when he is next free (CHASE, not stunned), at least `WAVE_GAP` 1.2 s apart, so one blow through all three brings 2, 5, then 9. The pool (`kragBrood()`, 9 `minion`s, the last in
  `enemies`) stands at Krag's level with `BROOD_HP` 0.45 of a wild beetle's health (`Enemy.hpShare`), no loot. `broodSpots`: the foot of the hall's walls, 4.5–12 tiles from the hero, in sight and
  walkable; a ring about Krag when the fight is in a side gallery. Dismissed by his fall, the hero's death (which now always resets him), a rest, a region reset, or his healing whole at home (thresholds stand again).
- **Geode Bull-Charge** (`AttackKind.BULL_CHARGE`, at or below 50 % only; first after 1.6 s, then every 7 s, `BREATHER` 1.6 s apart from the slam): 0.85 s telegraph that follows the hero until `LOCK` 0.3 s before
  the run, 14 tiles at 14 tiles/s, 0.60 × `referenceHeroHp`, a 3.2-tile throw 0.7 rad off the lane (no Wall Slam). `KragFight.step` is both the lane's preview and the run (never aimed where there is less than `MIN_RUN` 2.5 tiles of room): a wall, prop or
  standing geode ends it in a 0.8 s stagger (`Enemy.staggered`). Beetles never shove him mid-charge (`separateEnemies`).
- **Drawing**: `Telegraph.Line(dust, locked)` → `drawRamLane` (amber bed, dust, motes; bright edges once locked), `FxKind.RAM_DUST` (shakes the screen from 1.5 tiles up), the shudder and sifting dust in `drawEnemy`.
- The hook's `act2.krag` adds `hp`, `maxHp`, `attack`, `waves`, `staggered`, `screen`, `brood`. Version 0.58.

## Session 59: tall lit masonry walls in every Act II cavern (`Session59Test`)
- **`CavernRock`** (`engine/CavernWalls.kt`, drawing only; `World.cavernRockRow` = the row above the floor, 0 = not wall; it replaces `holdRockRow` and `isMyceliumRock`): every tile with a
  floor somewhere below it is wall, up to the top of the map or the floor above, and 2 tiles past the ends of a stretch. **The Sunken Mycelium** has it under its chambers only, 3 tiles tall
  within `MOAT` 3 of a catwalk or the bridge, which keep open water on both sides. South and side edges are still dark earth. The one-tile boulder face is gone.
- **Stone and light**: `masonryOf(zone)` tints; `World.wallLights` (`WallLight.clips` = wall tiles only, tested) drawn by `drawCavernWallLight` twice: most under the bodies, the rest additive over
  the gloom (all of it over the props washed them out). Spore-gold, prism blue / violet, amber, violet with a gold heart; 35 % during Quest V's escort. The Hold keeps `drawHoldWallLight`.
- **Props**: mine workings keep clear of an arch's or crystal's drawn width (`CavernWalls.drawnHalf`); `drawArchMouth` fills a root-arch's mouth (the pale wall showed through); the caverns' exit stairs are drawn
  0.22 tiles east (they overhung the floor). The Deep Gate and the Throne's archway stand free on the floor, as before: their spots are gameplay.
- **The Throne's four islands are flat floor** (`drawThroneIslands`: flags in a thin bevelled border; the user didn't want them looking like raised blocks). Only the outer cavern walls are masonry.
- `nothingUnderfootMovedSinceV058` holds a fingerprint of Act II's floors, props, doors, braziers, chests and spawns: update it only for a deliberate layout change. Version 0.59.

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
- **Resume** (`HeroState.resumeAt`, saved `resume=`, set by `rememberHub`): a save made in Act II wakes in the Lantern-Hold, in Act III at the Hearth Outpost; Act I and older saves in Oakhaven. Dying still
  returns to Oakhaven.
- `raw_sprites/act3_track_props.png` (wheel, pendulum, banner, lift) is made by `tools/make_track_props.py`; `slice_sprites.py --only <sheet>` slices one sheet. The hook adds `act3`, `tracks`. Version 0.60.
