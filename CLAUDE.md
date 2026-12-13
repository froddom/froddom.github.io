# Froddom — Woodland Real-Time Action-RPG (Android)

Top-down Diablo 2 / Path of Exile-style ARPG set in the medieval woodland realm of **Froddom**. The player
creates a named hero (**Ginger Cat Paladin** or **Mole Warlock**), takes Elder Badger Aldous's quest in the
**Oakhaven Watch** hub camp, and fights through the **Briar Hollow** wilds to slay **Grimfang the Blighted Stoat**.
Package / applicationId: `com.example.froddom`.

## Build, test, deploy
- SDK: `ANDROID_HOME=/home/imp/android-sdk` (ignore macOS `sdk.dir` warnings; `local.properties` is git-ignored).
- Toolchain is pinned to match `/workspace/barnabys-crossing` (the versions cached in this sandbox): Gradle 9.1.0,
  AGP 9.0.1, Kotlin 2.3.20, Compose BOM 2026.03.01, Coroutines 1.10.2, DataStore 1.3.0, JUnit 4.13.2, JDK 17,
  compile/target SDK 37, min SDK 26. Don't bump versions without checking the offline cache.
- Unit tests (pure JVM, fast): `./gradlew testDebugUnitTest`
- Compile only while iterating: `./gradlew compileDebugKotlin`
- Debug APK: `./gradlew assembleDebug`
- Install & launch on the emulator (prefer this over `installDebug`):
  `adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk && adb shell am start -n com.example.froddom/.MainActivity`
- Fresh save for testing: `adb shell pm clear com.example.froddom`
- Driving the game from adb: `input motionevent DOWN/MOVE/UP` holds the floating thumbstick (left 42% of the
  screen). A separate `input tap` cancels a held gesture, because adb reuses one pointer id. The simulation runs
  in real time, so script a whole route and take screenshots inside one shell command.

## Architecture rules
```
app/src/main/kotlin/com/example/froddom/
  domain/   pure Kotlin rules & data: Stats, HeroClass/Skill, HeroProfile + NameGenerator, Item/Rarity/Affix/
            Equipment, LootGenerator, PassiveTree, Progression (XP curve), QuestState + Flask, HeroState, SaveCodec
  engine/   pure Kotlin real-time simulation: Vec2, World (map, collisions, zones, NPCs, spawns),
            Entities (enemies, projectiles, hex fields, FX, floating text, loot drops), CombatEngine (pure maths),
            GameEngine (frame update, skills, AI, loot, quest hooks, events)
  data/     HeroRepository: Jetpack Preferences DataStore (name, class, full SaveCodec string)
  ui/       Jetpack Compose: GameViewModel, FroddomApp, TitleScreens, GameScreen (HUD), Controls, WorldRenderer,
            HeroDrawer (gear/bag, passive web, quest), NpcDialogs (Elder, Quartermaster), ItemViews, theme/
```
- **`domain/` and `engine/` have zero Android or Compose imports.** Everything there is unit-testable on the JVM.
  Randomness is always an injected `kotlin.random.Random` (seeded in tests).
- `HeroState` is immutable persistent progress; `GameEngine` owns per-session state (positions, HP, cooldowns,
  enemies) and exposes `hero`, `events` (drained by the ViewModel) and action methods (`useSkill`, `interact`, ...).
- **State-driven rendering:** `GameViewModel.onFrame` (driven by `withFrameNanos`, main thread) steps the engine,
  then bumps `frameTick`. The world `Canvas` reads `frameTick` *inside its draw lambda*, so only the draw phase
  reruns at 60 fps. The HUD reads the `hud` data class, which recomposes only when a value changes. Cooldown sweeps
  are drawn in `drawWithContent`. Drawers re-read the engine when `heroVersion` changes. Never mutate engine
  state from a composable; go through the ViewModel.
- Persistence: `SaveCodec` (versioned `v1` line format) → one DataStore string. Saves are throttled (3 s) on hero
  changes, plus on pause, `onStop` and exit to the title. Corrupt or unknown saves decode to `null`, never crash.
- Adding content: new enemies → `EnemyType` + `World.spawns` + a `draw*` in `WorldRenderer`. New affixes →
  `AffixType` (also update `StatKind`/`Stats` if it is a new stat, and keep `SaveCodec.statsFromString` in order).
  New passive nodes → `PassiveTree.nodes`/`links` (keep the web connected; `PassiveTreeTest` checks it).

## Real-device landscape rules
- `MainActivity` is `android:screenOrientation="sensorLandscape"` and handles orientation config changes itself.
  It runs edge-to-edge and immersive (`BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE`), with
  `windowLayoutInDisplayCutoutMode=shortEdges`.
- The world canvas draws full-bleed under the cutout. **HUD and controls are padded by
  `WindowInsets.safeDrawing.union(WindowInsets.systemGestures)`**, and modals by `safeDrawing`, so nothing sits
  under a camera cutout or the edge-swipe back zones.
- **Every HUD label, title, button and tile caption uses `maxLines = 1, softWrap = false`** (plus `Ellipsis` where
  a name can be long). Design for a ~411 dp tall landscape screen (Pixel-class phone) and check screenshots for
  clipping after any layout change.
- **Double-back-swipe pause guard:** in-game back (or an accidental edge swipe) first closes any open drawer or
  dialog. Otherwise it pauses and arms exit for 2.5 s ("Swipe back again to return to the title"). Only a second
  back while armed leaves, saving first. See `GameViewModel.onBack`.
- Action buttons fire on touch-down (`awaitFirstDown`), with no tap delay. The basic attack auto-repeats while held.
  Skills auto-aim at the nearest enemy in range.

## Gameplay reference
- Paladin: Sunbeam Cleave (144° melee arc) · Consecrated Slam (AoE + 1.5 s stun) · Aegis of Purr (6 s, −35% damage
  taken, reflects 50%) · Paw-Step Dash (invulnerable dash).
- Warlock: Void Bolt (piercing projectile) · Bramble Hex (ground rune: 50% slow + DoT) · Soul Siphon (nova, heals 35%
  of damage dealt) · Burrow Blink (teleport).
- Loot: 6 slots × 4 rarities (Normal / Magic / Rare / Relic), 9 affix types scaled by item level. Grimfang always
  drops a Rare+ item. Selling only works in Oakhaven Watch.
- Passive web: 12 nodes in 3 branches (Valor / Hexcraft / Swiftness), with cross links. 1 point per level, max level 20.
- Flask: 3 charges, +45% max HP per sip, 1 charge back per 3 kills (a full refill from the boss or campfire).
- Quest "Clear the Briar Hollow": accept from Elder Aldous, kill 10 Briar creatures + Grimfang, then turn in for
  150 gold, 400 XP and a Rare amulet. Resting at the campfire heals, refills the flask, respawns the Hollow and
  restocks the Quartermaster. Death respawns you at camp and costs 10% gold.

## Sprites (future)
- All art is currently procedural Compose `DrawScope` vector drawing (comic ink outlines) in `ui/WorldRenderer.kt`.
  `drawCatPaladin` / `drawMoleWarlock` are reused for the HUD and creation portraits.
- When raster art arrives: source sheets go in **`raw_sprites/`** at the project root (`.png`/`.jpg`). The slicer
  goes in **`tools/slice_sprites.py`** (Pillow only, like barnabys-crossing's). It writes transparent
  `app/src/main/res/drawable-nodpi/sprite_*.png`, with moving sprites stored facing right (the renderer mirrors
  them by `facing`). Swap one `draw*` function at a time for `drawImage`, keeping the feet-at-origin convention.

## Git discipline
- Work on `main`. Commit after each milestone passes `./gradlew testDebugUnitTest` and `./gradlew assembleDebug`.
- Never commit `local.properties`, build outputs, keystores (`*.jks`, `*.keystore`) or signing secrets.
