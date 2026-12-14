# Froddom — Woodland Real-Time Action-RPG (Android)

Top-down Diablo 2 / Path of Exile-style ARPG set in the medieval woodland realm of **Froddom**. The player
creates a named hero (**Ginger Cat Paladin**, **Mole Warlock** or **Teddy Bear Guardian**) in one of three save
slots, takes Elder Badger Aldous's quests in the **Oakhaven Watch** hub town, fights through the **Briar Hollow**
wilds to slay **Grimfang the Blighted Stoat** in his Root-Den, then descends into the **Sunken Abbey Crypts** (Lv 8–15)
to put down **Abbot Hollowbone** in the Ossuary Sanctum. Session 3 added Magic packs / Named Rare champions, base
tiers + implicits, Woodland Crafting Orbs, Set items, Boss Lairs, Ancient Waystones and a 36-node passive web with
4 Keystones.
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
            Equipment, LootGenerator (+ ItemBase tiers/implicits), ItemSet, CraftOrb (OrbPouch, OrbCrafting),
            Waystone, PassiveTree (+ Keystone), Progression (XP curve), QuestState/AbbeyQuestState + Flask,
            HeroState, SaveCodec, SaveSlots (keys + legacy migration), SharedStash, Blacksmith (salvage/forge maths)
  engine/   pure Kotlin real-time simulation: Vec2, World (map, collisions, zones, lairs, NPCs, spawns),
            Entities (enemies, projectiles, hex fields, hazards, FX, floating text, loot drops), Champions
            (MonsterRank/MonsterMod, pack + rare rolls, rare names), CombatEngine (pure maths),
            GameEngine (frame update, skills, AI, champion powers, lairs, waystones, loot, quest hooks, events)
  data/     HeroRepository: Preferences DataStore "froddom_hero": hero_slot_1..3 + shared_stash (SaveSnapshot)
  ui/       Jetpack Compose: GameViewModel, FroddomApp, TitleScreens, GameScreen (HUD), Controls, WorldRenderer,
            HeroDrawer (gear/bag, passive web, quest), NpcDialogs (Elder, Quartermaster, Stash, Blacksmith with
            Anvil / Orb Bench tabs, Waystone menu),
            ItemViews (adaptive 6×4 BagGrid, HeroSheet), theme/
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
- Persistence: `SaveCodec` (versioned `v1` line format; Session 2 keys `shards=`/`quest2=` and Session 3 keys
  `orbs=`/`waystones=` plus the item line's 8th field (base name) and 12th stat (block) are additive and default
  when missing) → one DataStore string per slot (`hero_slot_1..3`), plus a `stash1` document under `shared_stash`.
  The pre-slot save under `hero_save_v1` is copied into the first empty slot exactly once (`slots_migrated` flag,
  inside one `store.edit`) and is kept as a read-only backup, never written. Saves are throttled (3 s) on hero
  changes, plus on pause, `onStop` and exit to the title; stash moves save immediately. Corrupt or unknown saves
  decode to `null` (an empty stash for the stash), never crash.
- Item ids are per-hero (`HeroState.nextItemId`); `SharedStash.withdraw` re-ids an item from the receiver's counter.
- World: one tile grid. The overworld (Briar Hollow + the Oakhaven yard) spans x < `BRIAR_WIDTH` (76); the crypt is
  a separate area at x ≥ `CRYPT_X` (80), built from rectangular rooms in `World.crypt*`. The two Boss Lairs
  (`Lair`/`LairLayout`) sit further east: Grimfang's Root-Den at `DEN_X` (136), the Ossuary Sanctum at `SANCTUM_X`
  (166). Each is antechamber → corridor with a gate tile → arena; reached only by `enterLair` from a portal NPC. `World.areaAt` clamps the
  camera to the current area. The crypt door (north-east, end of `northRoad`) is thorn-sealed until quest 1 is
  ready to turn in (`HeroState.cryptUnlocked`). Enemies need line of sight to aggro and give up after 6 s.
- Champions are rolled on their own `Random` stream (`seed * 31 + 7`) so normal loot/AI streams are unchanged; pass
  `championOdds = ChampionOdds.NONE` to `GameEngine` in tests that need plain creatures. Bosses are never champions.
- Adding content: new enemies → `EnemyType` (with `level`/`zone`) + `World.spawns` + a `draw*` in `WorldRenderer`. New affixes →
  `AffixType` (also update `StatKind`/`Stats` if it is a new stat, and keep `SaveCodec.statsFromString` in order).
  New passive nodes → `PassiveTree.nodes`/`links` (keep the web connected; `PassiveTreeTest` checks it; node ids
  are persisted, so never rename one). New bases → `LootGenerator.BASES` (slot, tier, minLevel, implicit). New set
  pieces → `ItemSet` (their `baseName` must be a real base). New orbs → `CraftOrb` + `OrbCrafting.apply`.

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
- Teddy Guardian (default name Bearium): Button-Bash (melee + knockback) · Fluff Cyclone (3 s steerable spin) ·
  Mending Stitch (heal 25% + 30% absorb shield for 6 s) · Belly-Flop Leap (invulnerable leap, stunning landing).
- Paladin: Sunbeam Cleave (144° melee arc) · Consecrated Slam (AoE + 1.5 s stun) · Aegis of Purr (6 s, −35% damage
  taken, reflects 50%) · Paw-Step Dash (invulnerable dash).
- Warlock: Void Bolt (piercing projectile) · Bramble Hex (ground rune: 50% slow + DoT) · Soul Siphon (nova, heals 35%
  of damage dealt) · Burrow Blink (teleport).
- Loot: 7 slots (incl. Head) × Normal / Magic / Rare / Relic / Set, 9 affix types scaled by item level. Every item
  has a base (2 per slot per tier; Tier 2 from iLvl 6, Tier 3 from iLvl 11) whose implicit scales with iLvl:
  shields +Block Chance (hero block capped at 60%), wands +Cast Speed, boots +Move Speed. Grimfang always drops a
  Rare+ item. Selling only works in Oakhaven Watch.
- Champions: wild spawns can roll as a Magic pack (blue aura, a camp shares 1 mod, ×1.7 HP) or a Named Rare
  (gold aura + nameplate, generated title, 2–3 mods, ×3 HP, gets the HUD boss bar). Mods: Molten (flame trail +
  death nova), Arcane (drifting pulsing orb), Chilling (slow on hit), Extra Fast, Vampiric (leech). They drop
  Woodland Crafting Orbs, white crafting bases at +2 iLvl, and roll Set items more often.
- Orbs (pouch on the hero; dropped, found in chests, or bought for shards at Garrick's Orb Bench): Acorn of
  Transmutation (N→M), Bramble of Alteration (reroll M), Amber of Regal (M→R keep +1), Thistle of Chaos (reroll R),
  Starlight Exalt (+1 affix to a Rare below 5).
- Sets (green): Lord Marmalade's Sunday Best (Paladin), Burrow-Master's Nightwear (Warlock), Bearium's Patchwork
  Regalia (Guardian), 4 pieces each with 2-piece and 4-piece bonuses (`ItemSet.bonus` is added to `Equipment.stats`).
- Boss Lairs: Grimfang's portal sits in the thorn ring (open once quest 1 is accepted), the Abbot's in the deepest
  crypt hall (open once quest 2 is accepted). Crossing into the arena seals the gate until the boss dies; dying,
  leaving by the exit stone, or warping away resets the boss.
- Ancient Waystones in Oakhaven Watch (attuned from the start), Briar Hollow and the Sunken Abbey: walking up to
  one attunes it; the menu warps between attuned stones (the Abbey one needs the crypt unsealed). A lair's exit
  stone also opens the waystone menu.
- Passive web: 36 nodes in 4 branches (Valor / Hexcraft / Swiftness / Stuffing & Grit), 9 per quadrant, with the
  four roots ringing the centre, cross links, and a Major Keystone in each corner: Righteous Bulwark (block heals
  4% + reflects), Eldritch Overcharge (+15% spell damage, ×1.5 mana costs), Swift Scavenger (2.5× pickup radius,
  +25% magic find, haste on kill), Iron Stuffing (−15% damage taken, chill immune, slower). 1 point per level,
  max level 20.
- Bag 24 slots (6×4, all visible without scrolling); Shared Stash Chest 20 slots in Oakhaven Watch. Treasure
  chests (one-shot until the next campfire rest) hold 1–2 orbs, gold and sometimes a Magic+ item.
- Blacksmith Garrick: Salvage bag items → Forge Shards; Temper (+1 iLvl, rescales base + affixes, max iLvl 25),
  Imbue (Magic → Rare, +1 affix), Reforge (reroll Rare/Relic affixes). Costs live in `Blacksmith.cost`.
- Flask: 3 charges, +45% max HP per sip, 1 charge back per 3 kills (a full refill from the boss or campfire).
- Quest "Clear the Briar Hollow": accept from Elder Aldous, kill 10 Briar creatures + Grimfang, then turn in for
  150 gold, 400 XP and a Rare amulet. Quest 2 "Cleanse the Sunken Abbey": kill 12 crypt creatures (Rat-Knight,
  Candle-Wraith, Stone Gargoyle) + Abbot Hollowbone (telegraphed Bone Nova and Shadow Slam), for 300 gold,
  30 shards, 1200 XP and a guaranteed iLvl 15 Relic. Resting at the campfire heals, refills the flask, respawns the Hollow and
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
