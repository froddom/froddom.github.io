# Froddom — Changelog (archived design notes)

Archived from `CLAUDE.md` on 2026-12-21 (v0.45) to keep that file lean. This is the full, verbatim history of the
design notes: the original project overview, the Session 1–22 era architecture and gameplay reference, and every
session section from 8 to 45 in order (Sessions 40+ are also summarised in `CLAUDE.md`, which wins where they differ).
Newer sessions are appended at the end. Older sections describe the game as it was then: later sessions override them.

## Original overview (as of v0.45)
Top-down Diablo 2 / Path of Exile-style ARPG set in the medieval woodland realm of **Froddom**. The player
creates a named hero (**Ginger Cat Paladin**, **Mole Warlock**, **Teddy Bear Guardian** or, since Session 21, **Weasel Skirmisher**) in one of six save
slots, takes Elder Badger Aldous's quests in the **Oakhaven Watch** hub town, fights through the **Briar Hollow**
wilds to slay **Grimfang the Blighted Stoat** in his Root-Den, then descends into the **Sunken Abbey Crypts** (Session 11: Lv 7–13)
to put down **Abbot Hollowbone** in the Ossuary Sanctum. Session 3 added Magic packs / Named Rare champions, base
tiers + implicits, Woodland Crafting Orbs, Set items, Boss Lairs, Ancient Waystones and a 36-node passive web with
4 Keystones. Session 4 added item level requirements, a capped Temper (+3), Relic/Set orb protection, sell/salvage
auto-advance, Level-Gap scaling, seeded semi-procedural zones (crates, shrines, elite camps) and two new regions:
**The Coppermill Foundry** (now Lv 11–16, boss **Foreman Ironwhisker**) and **King's Blighted Highroad** (now Lv 15–21, boss
**High Inquisitor Vane**).
Session 5 tuned it from real-device playtesting: waystones only in town and at region entrances (none in Briar
Hollow, lair exits go home), lethal telegraphed boss rings, a glass-cannon Warlock, trimmed early melee damage,
45% fewer creature item drops and a PoE-style orb scarcity curve (`Session5BalanceTest`).
Session 6 (`Session6Test`) split the melee classes (Rage-fuelled Teddy juggernaut vs. agile holy-duelist Paladin),
made creatures solid (no shoving through packs), fair leashing (no immunity, slow delayed regen), 90–120 s / 180–210 s
respawns, ~2× lethal floor hazards, D2-style dual lair portals (Return Portal + Golden Town Portal), rarer champions,
Relics and Sets, six save slots and a tighter Warlock mana economy.
Session 7 (`Session7Test`) swapped the vector creatures for hand-inked 2-frame sprite sheets with procedural
animation, wove the four regions into the 4-Act story **"The Crown of the Hollow King"** (Crown Shards, Act Intro
Banners, a Chronicle tab, Garrick reforging the Sun-Seed Crown, repeatable **Blighted Hunts**) and slowed Bearium's
Rage on multi-foe cleaves.
Session 8 (`Session8Test`) added the hand-inked launcher icon and town props (campfire, stash chest, waystone),
**Forging Potential** (a 20–38 crafting budget per item), ~38% smaller affix rolls, a steeper monster curve, 40% less
salvage and 35% fewer orbs, **Grimfang's Thornrat summons** and **the Abbot's 1→2→3 Ossuary rings**, regions twice as
large with southern side wings, **Lair Seal Keys** held by **Wing Warden** mini-bosses, waystones moved deep beside each
boss door, a 13-quest board (9 side quests from Aldous, Bramwell and Garrick), an auto-currency magnet, a
**Hide Normal Gear** loot filter and an Exit button on the title screen.
Session 9 (`Session9Test`) made regions persist across town trips (a region's respawn clock only runs while the hero
is in it), added the waystone's **Reset Region**, compact-phone layouts (640 × 360 dp) and a signed, R8-shrunk release APK.
Session 10 (`Session10Test`) tuned Acts I–II from playtesting: no automatic respawns (only Reset Region, a rest or a death),
a trimmed Paladin, a slower Act I (+20% XP on Lv 1–7, −35% quest and Act I creature XP: Act II starts around Lv 5),
−30% low/mid flat damage & HP rolls, −25% creature item drops, ~35% weaker regular passive nodes, a monster curve that
keeps climbing past Lv 6, a steeper under-leveled penalty and three drawer/passive-web layout fixes.
Session 11 (`Session11Test`) gave Foreman Ironwhisker his signature **Collapsing Scrap-Vortex** (a contracting ring with
3 safe gaps), smoothed the Act-to-Act levels (`domain/ActPacing`: Abbey Lv 7, Foundry 11, Highroad 15), added Garrick's
onboarding quest **First Strike on the Anvil**, fixed Garrick's squeezed forge tabs, champion health bars and the Hero
Sheet header, and moved the sprites to lossless WebP (release APK 7.5 → 5.5 MB).
Session 12 (`Session12Test`) added retroactive quest credit (a lifetime `QuestLedger` of kills, crates, crafts and quest
tokens seeds every main and side quest when it is accepted), gold **`?` / `!` badges** over Aldous, Bramwell and Garrick
for all their main and side quests, and lowered the Act II–IV Quest Relics to iLvl 10 / 14 / 18.
Session 13 (`Session13Test`) added **The Abbey Causeway** (Lv 5–6 bridge region, mini-boss **Gatekeeper Vesper**, Aldous's
**Breach the Causeway**), Grimfang's recurring line charge, Vane's Shadow-Step and Shadow Clones, the **Shattered Crown Rifts**
endgame (replacing new Blighted Hunts), four **parody Relics**, iLvl-scaled Forging Potential, the **Moonstone of Refinement**,
`[min–max]` affix ranges, +5 Tempering on iLvl 15+ gear and a slimmer see-through zone tracker.
Session 14 (`Session14Test`) replaced "Hide Normal Gear" with a **Loot Filter pane** (rarity floor, iLvl floor, slot groups,
class-base Highlight/Only, Set/Relic/currency/quest-item overrides; saved per hero) and added seven **class-flavored signature
bases** (Sun-Scepter, Bramble-Staff, Oak-Maul, Fang-Dirk, Full Visor, Runed Circlet, Shadow Hood) with native implicits shown in
a dedicated Implicit block above Prefixes/Suffixes.
Session 15 (`Session15Test`) added the PoE-style **Rift Atlas** (Standard / Empowered clear boxes per tier and an Atlas Completion
Bonus), per-hero last-selected Rift Tier memory, uncapped Rift tiers, roomier Rift chambers and 4–5-wide passages, re-inked town
landmarks (Rift Stone obelisk, Quartermaster's stall, wishing well, cottages) and 192 / 256 px sprite downscaling (release 5.5 → 3.9 MB).
Session 16 (`Session16Test`) polished town UX from playtesting: tapping the dimmed backdrop closes the town dialogs, the Elder's
dialog stays open across Accept / Turn In, and boss / Rift Guardian return portals open 4+ tiles away, clear of the loot.
Session 17 (`Session17Test`) moved Bramwell in front of his stall, listed the waystones in campaign order with level bands and
gave the Abbey Causeway its own Reset Region button.
Session 18 (`Session18Test`) tightened Oakhaven Watch into a compact village square: every NPC and landmark stands within
3.5 tiles of the Healing Campfire on one round cobbled plaza, all visible (with their `!` badges) at spawn.
Session 19 (`Session18Test`, extended) gave the square breathing room (plaza radius 4.6, palisade 18 × 14) and moved the
Shared Stash to the plaza's west edge, well away from Garrick, with every town station 2.5+ tiles from the next.
Session 20 (`Session20Test`) made reforging the Sun-Seed Crown a **quest turn-in at Garrick** (gold `?` badge, a card atop his
dialog; the Crown tab is gone), let an Empowered Rift clear tick both boxes, renamed the Rift Atlas to the **Rift Ledger** /
**Rift Mastery Bonus**, renamed the Regal orb the **Oak-Gall of Regal** and eased its bottleneck (guaranteed Guardian Regals,
Regal-weighted Rift champion orbs, Garrick's **Orb Exchange**).
Session 21 (`Session21Test`) added the 4th playable class, the **Weasel Skirmisher** ("Whisper"): a hand-inked 4-frame sprite
(Idle / Run-Dash / Twin-Dirk Slash / Smoke-Hurt), Viper Slash + Venom, Shadow-Step Lunge, Fan of Thorns, Smoke & Cloak, Fang-Dirk /
Shadow Hood class bases, a starter Fang-Dirk + Tunic and the 3-piece endgame set **Night-Weasel's Whisper**.
Session 22 (`Session21Test`, updated) redesigned "Choose Your Hero" as a three-column master-detail screen, centred the
weasel's face in the round portrait badges and trimmed the Weasel (×1.22 attack speed, ×1.08 run speed, ×1.95 Viper crits).
Session 24 (`Session24Test`) moved the whole game into a **Kotlin Multiplatform `:shared` module** (Android + `wasmJs`,
Compose Multiplatform 1.11.1) and replaced the hand-written JS clone in `docs/` with the **real game compiled to WebAssembly**
(same screens, WorldRenderer, sprites and rules; saves in `localStorage`, Export / Import Saves, keyboard + mouse, touch HUD on
touch screens), and named the loot pickup prompt on both platforms ("✋ Pick up Fang-Dirk +2 more", rarity-coloured).
Session 25 (`Session25Test`) fixed the boss-lair freeze on phone browsers (the camera clamp threw when a 28-tile lair was narrower
than the view), split the Loot Filter's **Off-Hand** toggle out of Weapon (the Pack fades what the filter hides) and put a
build-time **`v0.25 · <git hash>`** label in the title screen's top-left corner.
Session 26 (`Session26Test`) gave the Paladin, Warlock and Guardian **4-frame sheets** like the Weasel's, split portal art into
**three tiers** (Waystone monolith / carved stone arch / freestanding vortex) and added procedural polish: sepia contact shadows,
stride lean, fireflies and dust, lantern halos, strike arcs, a micro screen-shake and loot pillars.
Session 27 (`Session27Test`) replaced the last geometric props with hand-inked sprites (stairs, crypt doors, sluice-gate, Rift Stone,
shrines, rubble, tombstones, crates and barrels with splinter bursts), gave every creature a sprite in every pose, made crate
smashing generous, drew the paths seamlessly and lays the wilds out anew on every trip out of town.
Session 28 (`Session28Test`) gave the woods, Oakhaven's buildings, Garrick's furnace and anvil and the last five stand-in creatures
hand-inked sprites, and rebuilt the web boot for iPhones: a loading screen that waits for the first real frame, a second **plain
Kotlin/JS build** that starts whenever WasmGC is missing or fails, and a page that says why if nothing can start.
Session 29 (`Session29Test`, `WildernessTest`, `RegionLevelPacingTest`) rebuilt the four wild regions as **Diablo II-style wildernesses**
(~2.5–3× the area: linked glades, side trails, a roadside waystone alcove midway, optional shrine / mini-event / side cellar), added a
permanent **fog-of-war minimap and parchment automap** (tap, `M` or `Tab`) and locked level pacing with simulated arrival levels.
Session 30 (`Session30Test`) added a Diablo II-style **two-way Town Portal** (Portal button / `T`, a Return Portal in the square back to the
exact spot), filled Briar Hollow's empty pockets with **solid thickets**, made every trail **meander**, mirrored the exit stairs, fades smashed
heaps, roams ~35% more packs at 0.82× XP, framed the campaign as **"Act I: The Oakhaven March (Quests I–IV)"** and fixed Space opening the Pack.
Session 31 (`Session31Test`) walled Oakhaven Watch with a hand-inked **timber palisade** (corner watchtowers, a gatehouse over each road)
and pushed the woods back so no crown reaches the walls.
Session 32 (`Session32Test`) replaced the last geometric pillars, torches and props with hand-inked ones, laid waystone steps only where they reach a
road, called every region a Quest (only the campaign is an Act) and added **synthesized sound effects, haptics, directional screen shake and callouts** with Sound / Screen Shake switches.
Session 33 (`Session33Test`) grew the King's Highroad's walls as hand-inked **hedgerows** (level, upright and slanting runs, stone posts at lane mouths,
blighted briars near the corruption), put flowering bushes and blighted briars in the woods, and added a saved **Sound Volume** slider.
Session 34 (`Session34Test`) gave the four Wing Wardens **bespoke sprites** (stoat, raven, clockwork rat, badger), dressed Gatekeeper Vesper and the Named Rares of the Causeway and
the Rifts in them, stood every elite in a **golden-crimson ring**, and fixed the Causeway's west end losing its floor.
Session 35 (`Session35Test`) added four ultra-rare **Woodland Wanderers** (5% per freshly laid out region, in a side glade, in a ring of starlight), the **Rare Bases** only
they drop (teal tag) and the Journal's illustrated **Bestiary** tab.
Session 36 (`Session36Test`) made the corner minimap see-through and foldable, gave the zone tracker its own slot in the top bar on every screen, closed the Highroad
waystone's dais and kept every elite's name tag clear of the HUD.
Session 37 (`Session37Test`) stopped Vane's Shadow-Step from blinking through walls.
Session 38 (`Session38Test`) gave every Unique (Relic) a **rule-breaking power** and a lowest item level, made them drop a quarter as often, added the **Orb of Unmaking**
(strikes out one random affix), put the orb pouch on two rows, and kept Vane's Shadow Clones on his side of the wall.
Session 39 (`Session39Test`) warmed the hit thump and gave waystones a two-note chime, rebuilt **High Inquisitor Vane** as a three-phase fight (Acolyte
Blight-Shield Ward → Judgment Circles + Void-Lantern Waves → quickened Vane + Mirror Projections), added code-drawn **timed floor traps** (a mandatory
gauntlet on the Causeway's east bridge and in Vane's antechamber, Trial Gauntlet cellars), made the side cellars bigger, deeper and richer, trimmed
main-path drops, capped item levels at **iLvl 25** and added three Tier 5+ **Rift Bases**.
Session 40 (`Session40Test`) gave the ground hazards hand-inked sprites (molten slag pools, ember grates under the fire jets, blight bog
puddles, Vane's void rune circles), a compact name label over every plain creature whose health bar shows, and replaced the synthesized
tunes with short, low-passed **foley** at a lower mix.
Session 41 (`Session41Test`) inked the spike grates (retracted / tremor / extended) and added the **Giant Guillotine Cleaver** (a 0.75 s
telegraph, a 0.6 s slam, a 3 s movement **Bleed** the flask stanches), and replaced the trap strips with two PoE Labyrinth patterns: a
**travelling-wave bridge** on the Causeway (now two tiles wide) and an **alternating checkerboard plaza** with three guards in Vane's Court,
the Trial cellars alternating between the two.
Session 42 (`Session42Test`) turned every Trial gauntlet into a **two-stage, 90-degree dog-leg** of 18+ tiles (the Causeway's L-bend bridge with a guarded
corner landing, two chained checkerboards with twin cleavers in Vane's Court, an L of two wings in the Trial cellars), and made raised spikes and a slamming
cleaver catch a dash, leap or blink.
Session 43 (`Session43Test`) gave every spike trap a **heavy 5.2 s mechanical cycle** (2.6 s flat, 1.2 s warning click, 1.4 s exposed clank) on **2 × 2 plates** in
two banks offset by half a beat (two shared 1.2 s safe windows per cycle), dropped the colour washes, cut the cleaver sprite to its bare blade (1.2 s telegraph,
0.7 s slam), added **status pips** under creature health bars, and a hidden dev preset: a Ginger Cat Paladin named **TESTING43** starts at Lv 22 with the
**Trap Proving Ground** (three courses) one tap away.
Session 44 (`Session44Test`) made **TESTING43** work for every class (it only fired for the Cat), with 2500 gold and its class's signature weapon, rebuilt any
TESTING43 saved below Lv 22 when its slot is played, and drew the HUD's symbols (skill icons, flask, portal, ✋, ● gold, ◆ shards, 🔍 🎒 ⏸, ⚠) as **vector glyphs**
so no browser shows missing-glyph boxes.
Session 45 (`Session45Test`) turned the single-file trap tracks into **S-bend tracks** on a repeating **3-phase program** (Alternating → 2 Off, 1 On →
Cascade, with corner pillars and refuge alcoves), grew the checkerboard halls to **12 × 6** on a **4.4 s** cycle, opened **Act II: The Glow-Root Depths**
below Vane's Court (**Deepdelve Lantern-Hold**, **The Fungal Wilds**, **The Crystal Galleries**, Pip the Mole Lamplighter's **Quest V** escort and **Quest VI**
geode ward on **Krag, the Geode Colossus**) with eight new sprites, and laid a real DOM `<input>` over the hero-name field so phone browsers open their keyboard.
Package / applicationId: `com.example.froddom`.


## Architecture rules
```
shared/src/commonMain/kotlin/com/example/froddom/     (Session 24; app/src/main/kotlin only keeps MainActivity)
  domain/   pure Kotlin rules & data: Stats, HeroClass/Skill, HeroProfile + NameGenerator, Item/Rarity/Affix/
            Equipment, LootGenerator (+ ItemBase tiers/implicits), ItemSet, CraftOrb (OrbPouch, OrbCrafting),
            Waystone, PassiveTree (+ Keystone), Progression (XP curve), QuestState/AbbeyQuestState + Flask,
            HeroState, SaveCodec, SaveSlots (keys + legacy migration), SharedStash, Blacksmith (salvage/temper maths),
            RegionQuest/RegionQuestState (quests 3–4), BagSelection (sell/salvage auto-advance),
            Story (StoryAct, CrownShard, StoryState, BlightedHunt/HuntRegion, Chronicle queries + lore),
            ForgingPotential (budget/spend/lock), Expedition (SealKey, SideQuest/SideQuestState, QuestGiver, QuestBoard),
            ActPacing (Session 11: each Act's creature-level band),
            QuestLedger (Session 12: lifetime tallies + main-quest accept helpers, QuestBadge/QuestBadges),
            Rift (Session 13: RiftBiome/RiftModifier/RiftPlan/RiftState + Rifts rules), ParodyRelic (Session 13),
            LootFilter (Session 14: LootFilter/MinRarity/SlotGroup/ClassBaseMode + ClassBases),
            ElderDesk (Session 16: the Elder's next main-quest offer, ElderAction/ElderOffer),
            StarterKit (Session 21: a new hero's starter gear; only the Weasel has one)
  engine/   pure Kotlin real-time simulation: Vec2, World (map, collisions, zones, lairs, NPCs, spawns),
            Entities (enemies, projectiles, hex fields, hazards, FX, floating text, loot drops), Champions
            (MonsterRank/MonsterMod, pack + rare rolls, rare names), CombatEngine (pure maths),
            ZoneDressing (seeded crates/barrels, chests, Combat Shrines + Blessing, slag pools, elite sites),
            GameEngine (frame update, skills, AI, champion powers, lairs, waystones, loot, quest hooks, events),
            SpriteAnimation (2-frame pose selection + squash/stretch maths, pure and unit-tested),
            ScrapVortex (Session 11: the Foreman's contracting 3-gap ring geometry),
            RiftGen (Session 13: seeded Rift room-grid layouts)
  data/     HeroRepository over a SaveStore (key → SaveCodec string): "froddom_hero" hero_slot_1..6 + shared_stash (SaveSnapshot);
            androidMain DataStoreSaveStore (Preferences DataStore), wasmJsMain LocalStorageSaveStore
  ui/       Jetpack Compose: GameViewModel, FroddomApp, TitleScreens, GameScreen (HUD), Controls, WorldRenderer,
            ZoneArt (Session 4 creatures, dressing, region gates, Foundry/Highroad obstacles), HeroDrawer (gear/bag, passive web, quest), NpcDialogs (Elder, Quartermaster, Stash, Blacksmith with
            Anvil / Orb Bench tabs, Waystone menu),
            ItemViews (adaptive 6×4 BagGrid, HeroSheet, ForgingPotentialMeter), QuestBoardViews (SideQuestCard,
            QuestBoardList), LootFilterViews (Session 14: LootFilterDialog), SpriteArt (SpriteId, SpriteBank, drawSprite, SpriteFigure),
            SpriteManifest (GENERATED by tools/slice_sprites.py: sizes + feet anchors), theme/
```
- **`domain/` and `engine/` have zero Android or Compose imports.** Everything there is unit-testable on the JVM.
  Randomness is always an injected `kotlin.random.Random` (seeded in tests).
- **Frame loops never iterate a live entity list** when the body can run gameplay callbacks: `hurtHero` (a lethal hit
  clears projectiles/hazards/wards; Thorns / Bulwark / Ward retaliation call `damageEnemy`) and `kill` (a Molten
  champion appends a death nova) mutate those lists. `updateHazards` / `updateProjectiles` / `updateHexFields` /
  `updateWards` walk a frame-start copy via `GameEngine.forEachSnapshot` (reused buffers); entities added mid-pass run
  next frame, and a hero death marks projectiles `dead` first. Prune with `removeAll` after the loop.
  `HazardCrashTest` guards it (it threw `ConcurrentModificationException` before).
- `HeroState` is immutable persistent progress; `GameEngine` owns per-session state (positions, HP, cooldowns,
  enemies) and exposes `hero`, `events` (drained by the ViewModel) and action methods (`useSkill`, `interact`, ...).
- **State-driven rendering:** `GameViewModel.onFrame` (driven by `withFrameNanos`, main thread) steps the engine,
  then bumps `frameTick`. The world `Canvas` reads `frameTick` *inside its draw lambda*, so only the draw phase
  reruns at 60 fps. The HUD reads the `hud` data class, which recomposes only when a value changes. Cooldown sweeps
  are drawn in `drawWithContent`. Drawers re-read the engine when `heroVersion` changes. Never mutate engine
  state from a composable; go through the ViewModel.
- Persistence: `SaveCodec` (versioned `v1` line format; Session 2 keys `shards=`/`quest2=` and Session 3 keys
  `orbs=`/`waystones=` plus the item line's 8th field (base name) and 12th stat (block), and Session 7's `story=`/`hunt=`,
  are additive and default when missing (Session 12 adds `tally=`, the `QuestLedger`); Session 8 adds `keys=`/`side=`/`filters=` and the item line's 10th field,
  Forging Potential, which falls back to `ForgingPotential.initial(id, iLvl)`) → one DataStore string per slot (`hero_slot_1..6`; Session 6 added 4–6 with
  slots 1–3 keeping their keys, so no migration is needed), plus a `stash1` document under `shared_stash`.
  The pre-slot save under `hero_save_v1` is copied into the first empty slot exactly once (`slots_migrated` flag,
  inside one `store.edit`) and is kept as a read-only backup, never written. Saves are throttled (3 s) on hero
  changes, plus on pause, `onStop` and exit to the title; stash moves save immediately. Corrupt or unknown saves
  decode to `null` (an empty stash for the stash), never crash.
- Item ids are per-hero (`HeroState.nextItemId`); `SharedStash.withdraw` re-ids an item from the receiver's counter.
- World (the region geography below is Sessions 8–28; **Session 29 replaced it**, see its section): one tile grid, `WORLD_H` = 80 tiles tall (Session 8 doubled every region southwards: the Bogwater Fen below the
  fen hedge at y = 42, the crypt's galleries / bone chapel / Drowned Cloister, the Foundry's gearworks / Overseer's
  Vault / Flooded Cisterns, the Highroad's gibbet fields / orchard / Hedge-Maze Keep). The overworld (Briar Hollow + the Oakhaven yard) spans x < `BRIAR_WIDTH` (76); the crypt is
  a separate area at x ≥ `CRYPT_X` (80), built from rectangular rooms in `World.crypt*`. The two Boss Lairs
  (`Lair`/`LairLayout`) sit further east: Grimfang's Root-Den at `DEN_X` (136), the Ossuary Sanctum at `SANCTUM_X`
  (166). Each is antechamber → corridor with a gate tile → arena; reached only by `enterLair` from a portal NPC. `World.areaAt` clamps the
  camera to the current area. The crypt door (north-east, end of `northRoad`) is thorn-sealed until quest 1 is
  ready to turn in (`HeroState.cryptUnlocked`). Enemies need line of sight to aggro.
  Session 4 regions sit further east again: the Foundry at `FOUNDRY_X` (196, reached through the sluice-gate in the
  crypt's north-east hall), the Highroad at `HIGHROAD_X` (256, through the gate at the Foundry's east end), and their
  lairs at `WORKS_X` (324) / `COURT_X` (354). The gates open with quests 3 / 4 (`foundryUnlocked`/`highroadUnlocked`).
- Semi-procedural zones: `World.redress(layoutSeed)` regenerates `World.dressing` (obstacle clusters, crates/barrels,
  2 chests, 1 shrine, Foundry slag pools, one elite site per wild zone) on engine start and every campfire rest,
  from the engine's own layout stream. Landmarks (entrances, waystones, lair portals, gates, NPCs, normal spawns)
  never move: generation keeps clear of the `recipes()` routes and arrival points, and `ZoneDressingTest`
  flood-fills every seed to prove they stay reachable. `World.eliteSlots` add 3 champion creatures per wild zone,
  appended after `spawns` and rehomed to the elite site on each redress.
- Champions are rolled on their own `Random` stream (`seed * 31 + 7`) so normal loot/AI streams are unchanged; pass
  `championOdds = ChampionOdds.NONE` to `GameEngine` in tests that need plain creatures. Bosses are never champions.
  Elite camps are always champions (45% a Rare leader + Magic escort), unless the odds are `NONE`.
- Combat scaling (`CombatEngine`): enemy `armour` mitigates hero hits (`mitigate`), and once a creature is 2+
  levels above the hero, `gapDamageTaken` (+15%/level past the first) and `gapDamageDealt` (−8%/level) apply;
  Session 10 adds another +12% / −12% per level from +3 (`DEEP_GAP_*`; +5 = ×1.96 taken / ×0.32 dealt; caps ×3.0 /
  ×0.2). The HUD shows "⚠ Danger: Under-leveled (+N)" from `GameEngine.dangerGap()`.
- Boss rings (Session 5): every telegraphed boss slam / expanding nova (Blight Slam, Bone Nova, Shadow Slam, Scrap-Vortex
  (Session 11, replacing the Foreman's Steam Vent), Slag Barrage, Radiant Nova, Judgement) hits for `CombatEngine.bossSlamHit` = `bossSlamShare(kind)`
  (0.70–0.80) × `referenceHeroHp(bossLevel)` (the ungeared Paladin curve), not the boss's `damage` stat: about
  65–80% of an on-level hero after armour, 2.5–5× the Session 4 hits. It one-shots an on-level Warlock; dodge it
  with the class mobility skill (invulnerable dash/leap, or blink out of the circle). Bites and lunges are unchanged.
- Adding content: new enemies → `EnemyType` (with `level`/`zone`) + `World.spawns` + a `draw*` (Session 4+ art goes in `ZoneArt.kt`). New affixes →
  `AffixType` (also update `StatKind`/`Stats` if it is a new stat, and keep `SaveCodec.statsFromString` in order).
  New passive nodes → `PassiveTree.nodes`/`links` (keep the web connected; `PassiveTreeTest` checks it; node ids
  are persisted, so never rename one). New bases → `LootGenerator.BASES` (slot, tier, minLevel, implicit). New set
  pieces → `ItemSet` (their `baseName` must be a real base). New orbs → `CraftOrb` + `OrbCrafting.apply`.

## Gameplay reference
- Base hero stats (Session 5): Paladin HP 140 +14/lvl, base damage 9, move 4.6 (Session 6); Guardian HP 165
  +16/lvl, base damage 8 (both melee bases trimmed ~20%); Warlock HP 63 +6/lvl (−30%, glass cannon), base damage 10.
- Teddy Guardian (default name Bearium), Session 6 Stuffing-Rage juggernaut: **no mana** (`HeroClass.usesRage`,
  base/level mana 0). `GameEngine.rage` 0–100 is 0 out of combat: it resets in town and drains 15/s once 3 s pass
  without dealing or taking damage (`sinceCombat`). Built by Heavy Paw-Smash (frontal cleave + knockback, +8 Rage per
  first foe hit and +5 per extra foe, max 3 foes, i.e. 8/13/18: Session 7 `GameEngine.smashRage`, ~25% slower than the
  old 8 per foe against packs, so a full 100 takes 6 pack swings) and by every blow that connects (+6 + 50 × hit/MaxHP, ≤ +14 extra; blocked/shielded hits
  count). Fluff Cyclone needs 30 Rage (`Skill.rageCost`) and spends all of it: 3 s steerable spin, radius 2.4, each
  pulse ×(0.7 + 0.9 × spent/100). Stuffing Roar (free, 12 s cd): drags foes within 5.5 tiles (in sight, not bosses)
  against the bear and staggers them 0.5 s, 40% Max HP Patchwork Absorb Shield and Thorns (75% of each raw hit back)
  for 6 s, +10 Rage +4 per foe. Belly-Flop Leap (invulnerable leap, stunning landing). The HUD shows an orange Rage bar.
- Paladin (Session 6 agile holy duelist, Session 10 trims): Sunbeam Slash (0.42 s, 126° arc, a 3-hit combo
  ×0.85/×0.85/×1.25 that resets after 1.1 s idle; the 3rd strike also fires a piercing golden crescent wave,
  `ProjectileKind.CRESCENT`, ×0.75, 7 tiles) · Judgment Lance (18 mana, 4 s: instant 9-tile piercing beam ×1.64, stops
  at walls, `lanceEnd`) · Sanctuary Ward (28 mana, 12 s: 6 s consecrated ring of radius 3 (`SanctuaryWard`) pulsing
  ×0.45 holy damage every 0.5 s, healing 0.9% Max HP per pulse while the cat stands in it, and striking back ×0.6 at
  whoever hits the cat there) · Paw-Step Dash (invulnerable dash).
- Warlock: Void Bolt (piercing projectile) · Bramble Hex (22 mana; ground rune: 50% slow + DoT) · Soul Siphon (36 mana;
  nova, heals 35% of damage dealt) · Burrow Blink (teleport). Session 6 mana: base 78 +7/lvl (was 120 +10), regen
  `manaRegenPerSecond` = class multiplier (Warlock 0.6) × (2.5 + 2% Max Mana), so Max Mana gear also speeds regen.
- Solid bodies (Session 6): creatures block the hero (`GameEngine.blockedByEnemies` in `moveHero`); the hero never
  shoves them, and `separateEnemies` stops them at the hero's body, so packs can corner you. Dashes, leaps and blinks
  ignore bodies: they are the way out. Knockbacks and the Roar still move creatures.
- Leashing (Session 6): tether 13 × 1.4 = 18.2 tiles (bosses 15.4). Returning creatures take full damage (a hit
  within the tether turns them back to fight) and only regenerate 8% Max HP/s once `Enemy.calmTimer` passes 2.5 s
  (reset by any hit). Stuck for 6 s on the way home, they `snapHome` keeping their wounds.
- Respawns (`GameEngine.respawnDelay`): **Session 10 turned automatic respawns off** (`GameEngine.AUTO_RESPAWN = false`):
  normal creatures, champions and Wing Wardens get an infinite timer, so cleared wings stay cleared until Reset Region,
  a campfire rest or a death. Bosses keep 180 s (only while the hero is 14+ tiles from home and in the boss's region,
  `GameEngine.heroRegion()`). Flipping the flag restores the Session 6 windows (90–120 s / 180–210 s, own `Random` stream).
- Floor hazards (Session 6, ~2×): Molten death nova 4× the champion's damage, flame trails and Arcane orb pulses
  1.2× (`Champions.NOVA_DAMAGE`/`TRAIL_DAMAGE`/`ORB_DAMAGE`), Foundry slag pools 72/s. Boss rings are unchanged; the
  Foreman (5880 HP) and Vane (9975 HP) got a 5% HP bump.
- Loot: 7 slots (incl. Head) × Normal / Magic / Rare / Relic / Set, 9 affix types scaled by item level. Session 6
  rarity (`LootGenerator.rollRarity`, one `nextInt(1000)` draw): Relic first at 6‰ × (1 + MF/40) (Session 38: a quarter of that, `relicWeight(mf)` out of `RARITY_ROLL` 4000;
  a boss's +20 MF ≈ 0.23%), then Rare / Magic / Normal from the same roll as before. Every item
  has a base (2 per slot per tier; Tier 2 from iLvl 6, Tier 3 from iLvl 11) whose implicit scales with iLvl:
  shields +Block Chance (hero block capped at 60%), wands +Cast Speed, boots +Move Speed. Grimfang always drops a
  Rare+ item. Selling only works in Oakhaven Watch.
- Level requirements: `Item.requiredLevel` = `requiredLevelFor(iLvl, rarity, base tier)` (iLvl ≤ 2 → 1; otherwise
  iLvl − 3 + rarity bump (Rare/Set +1, Relic +2), at least 4 on Tier 2 and 9 on Tier 3 bases). `HeroState.equip`
  refuses gear above the hero's level; the tooltip shows "Req Lv X" (red when unmet) and the Equip button reads
  "Requires Lv X". The Shared Stash still moves any item between heroes.
- Selling at Bramwell or salvaging (Garrick, bag drawer) auto-selects the next item to the right, else the nearest
  to the left (`BagSelection`), so a bag can be cleared by tapping one button repeatedly.
- Champions: wild spawns can roll (Session 6 `ChampionOdds.DEFAULT`: 7% per spawn group; Named Rare 2.5%; elite camps
  are still always champions, led by a Named Rare 25% of the time) as a Magic pack (blue aura, a camp shares 1 mod, ×1.7 HP) or a Named Rare
  (gold aura + nameplate, generated title, 2–3 mods, ×3 HP, gets the HUD boss bar). Mods: Molten (flame trail +
  death nova), Arcane (drifting pulsing orb), Chilling (slow on hit), Extra Fast, Vampiric (leech). They drop
  Woodland Crafting Orbs, white crafting bases at +2 iLvl, and roll Set items more often. Session 6 Set odds:
  normal 0.3%, Magic champion 1.2%, Named Rare 4%, boss 8% (`GameEngine.*SET_CHANCE`).
- Orbs (pouch on the hero; dropped, found in chests, or bought for shards at Garrick's Orb Bench): Acorn of
  Transmutation (N→M), Bramble of Alteration (reroll M), Amber of Regal (M→R keep +1), Thistle of Chaos (reroll R),
  Starlight Exalt (+1 affix to a Rare below 5). (Session 20: the Regal is now called the Oak-Gall of Regal.) Session 5 scarcity (`CraftOrb.dropWeight`, out of 100): Transmutation
  48, Alteration 38, Regal 9, Chaos 4, Exalt 1. Exalts are trophies: Named Rares roll a bonus one at 6% and bosses at
  25% (`OrbCrafting.trophyExalt`). Garrick's prices: 3 / 4 / 12 / 20 / 60 shards.
- Item drops (Session 5, Session 10): a normal creature's `EnemyType.lootChance` is scaled by `LootGenerator.CREATURE_DROP_RATE`
  (0.41: −45% in Session 5, another −25% in Session 10). Boss drops, champion spoils, chests and breakables are unchanged.
- Sets (green): Lord Marmalade's Sunday Best (Paladin), Burrow-Master's Nightwear (Warlock), Bearium's Patchwork
  Regalia (Guardian), 4 pieces each with 2-piece and 4-piece bonuses (`ItemSet.bonus` is added to `Equipment.stats`).
- Boss Lairs: Grimfang's portal sits in the thorn ring (open once quest 1 is accepted), the Abbot's in the deepest
  crypt hall (open once quest 2 is accepted). Crossing into the arena seals the gate until the boss dies; dying or
  leaving through the Return Portal resets a living boss. Session 6 dual portals (D2 style): the Entry Return Portal
  in the antechamber (`NpcKind.LAIR_EXIT`, `GameEngine.leaveLair`) is dark while the arena is sealed and otherwise
  sets the hero down at `LairLayout.returnPoint`, just outside the lair's portal in its parent region. When the boss
  dies a Golden Town Portal (`NpcKind.TOWN_PORTAL` at `LairLayout.townPortal`, `World.setTownPortal`,
  `GameEngine.takeTownPortal`) opens in the arena and warps straight to Oakhaven Watch; it stays until the boss is
  back (respawn or campfire rest). Neither portal is a waystone.
- Ancient Waystones (Session 5; Session 29 moved them midway along each main road and gave Briar Hollow one): only in Oakhaven Watch (attuned from the start) and in each major region from Zone 2
  on: the Sunken Abbey, the Coppermill Foundry and the King's Highroad. Session 8 moved each region's stone deep into
  the map, within 11 tiles of its boss lair's portal (30+ tiles from the entrance), so it is earned on the way in. Briar Hollow has none
  (walk out of town through the east gate). Walking up to one attunes it; the menu warps between attuned stones
  (each region's stone needs that region unlocked). Old saves' `BRIAR_HOLLOW` entry is dropped on decode.
- Passive web: 36 nodes in 4 branches (Valor / Hexcraft / Swiftness / Stuffing & Grit), 9 per quadrant, with the
  four roots ringing the centre, cross links, and a Major Keystone in each corner (Session 10: regular nodes ~35%
  weaker, e.g. Radiant Fury +9% damage; keystones unchanged): Righteous Bulwark (block heals
  4% + reflects), Eldritch Overcharge (+15% spell damage, ×1.5 mana costs), Swift Scavenger (2.5× pickup radius,
  +25% magic find, haste on kill), Iron Stuffing (−15% damage taken, chill immune, slower). 1 point per level,
  max level 25.
- Bag 24 slots (6×4, all visible without scrolling); Shared Stash Chest 20 slots in Oakhaven Watch. Treasure
  chests (one-shot until the next campfire rest) hold 1–2 orbs, gold and sometimes a Magic+ item. Crates and
  barrels break under any attack (gold, sometimes an orb or item). Combat Shrines (Haste +30% speed, Smiting +40%
  damage, Fortune +60% magic find and double gold) bless for 30 s, once per rest.
- Blacksmith Garrick: Salvage bag items → Forge Shards (Session 8: × `Blacksmith.SALVAGE_SCALE` 0.6, at least 1); Temper is the only anvil action: up to +3 ranks
  (Session 13: +5 on iLvl 15+ gear, `Blacksmith.maxTemper(item)`; `MAX_TEMPER` is now 5)
  (`Item.temper`), each +6% to every stat line (`Item.stats` = `rawStats.scaledPct`), item level unchanged, cost
  growing per rank (`Blacksmith.cost`). Affixes only come from orbs. Relic and Set items refuse every orb
  (`OrbCrafting.HANDCRAFTED`), so Tempering is their only upgrade.
- Flask: 3 charges, +45% max HP per sip, 1 charge back per 3 kills (a full refill from the boss or campfire).
- Quest "Clear the Briar Hollow": accept from Elder Aldous, kill 10 Briar creatures + Grimfang, then turn in for
  150 gold, 260 XP (Session 10; was 400) and a Rare amulet. Quest 2 "Cleanse the Sunken Abbey": kill 12 crypt creatures (Rat-Knight,
  Candle-Wraith, Stone Gargoyle) + Abbot Hollowbone (telegraphed Bone Nova up close; Session 8 Ossuary rings at range), for 300 gold,
  30 shards, 780 XP and a guaranteed iLvl 10 Relic (Session 12; was 15: Req Lv 9, wearable once the Lv 13 Abbot falls). Resting at the campfire heals, refills the flask, respawns the Hollow and
  restocks the Quartermaster. Death respawns you at camp and costs 10% gold.
- Abbey creatures are Lv 7–13 (Session 11; Rat-Knight 7, Wraith 9, Gargoyle/Graveknell 11, Abbot 13) and armoured
  (table values: Rat-Knight 250 HP, Gargoyle 500 HP/90 armour, Abbot 3600 HP).
- Quest 3 "Stoke Out the Coppermill" (offered once quest 2 is complete; opens the sluice-gate): kill 14 Foundry
  creatures (Clockwork Rat-Sapper, Furnace Cinder-Elemental (ranged), Brass Automaton (dormant until disturbed))
  + Foreman Ironwhisker in the Foreman's Works (the Session 11 Scrap-Vortex on its own clock, Slag Barrage leaving burning pools),
  for 550 gold, 45 shards, 2600 XP and an iLvl 14 Relic (Session 12; was 20). Foundry slag pools burn while stood in.
- Quest 4 "Reclaim the King's Highroad": kill 16 Highroad creatures (Blighted Hedge-Knight, Cursed Owl-Magus
  (ranged), Dread Badger) + High Inquisitor Vane in the Inquisitor's Court (Radiant Nova, Judgement pillar of light
  at range), for 900 gold, 70 shards, 5850 XP and an iLvl 18 Relic (Session 12; was 25). Region quests live in `RegionQuest` and save
  as `quest3=`/`quest4=`; item temper is the item line's 9th field.

## Story: "The Crown of the Hollow King" (Session 7, `domain/Story.kt`)
- High Inquisitor Vane shattered the Sun-Seed Crown into three Cursed Shards to wake the Hollow King. Each quest
  region is an Act (`StoryAct` I–IV: Shadows in the Briar / Whispers Beneath the Nave / Smoke Over the Coppermill /
  March on the Blighted Highroad). Story progress is **derived from the quest states** (`Chronicle.currentAct`,
  `actComplete`, `waystoneKeyFound` = Grimfang slain, `hasShard`: the Abbot / Foreman / Vane slain), so old saves
  need no migration. Only `StoryState` is stored: `story=<introsSeen bitmask>,<crownReforged>,<huntsCompleted>` and
  `hunt=<REGION>,<tier>,<kills>,<bossSlain>` (both optional; corrupt values decode to defaults).
- Act Intro Banners: `GameEngine.enterZone` emits `GameEvent.ActIntro` the first time the hero enters the current
  Act's region (`GameEngine.actOf(zone)`, lairs included). The ViewModel shows it as a ribbon banner with the Act's
  `intro` line (`AppState.bannerSub`).
- Elder Aldous speaks the story (quest lines mention Vane and the shards) and his dialog header shows the Act
  (`Chronicle.elderHeading`); after Act IV `Chronicle.epilogueDialogue` takes over. The drawer's **Chronicle** tab
  shows the three shards, Act progress, hunt status and the lore chapters (`Chronicle.entries`, sealed until reached).
- Garrick reforges the Crown (Session 20: a quest turn-in card atop his dialog, not a tab) once all three shards are held and Act IV is turned in (`GameEngine.reforgeCrown`): an iLvl 25 Relic
  helm named "The Sun-Seed Crown", and `crownReforged` unlocks the Blighted Hunts (Session 13: the Shattered Crown Rifts instead).
- Blighted Hunts (endgame, from the Elder, one at a time): `BlightedHunt.next(huntsCompleted)` rotates Briar →
  Abbey → Foundry → Highroad with tier = hunts done + 1. Cull 10 + 2×min(tier, 5) creatures of that region and slay
  its boss (`GameEngine.huntRegionOf(e.type.zone)`). While it runs that region's creatures hit ×(1 + 0.12 × tier)
  (max ×2.5, `blightOf` in `hurtHero`), drop at iLvl max(normal, 20 + tier) (≤ 25) and wear a violet blight aura.
  Turn-in pays 300 + 150·tier gold, 20 + 10·tier shards, 2500·tier XP, min(1 + tier/2, 5) random orbs and a Rare
  (Relic every 3rd tier).

## Sprites (Session 7)
- Source sheets live in **`raw_sprites/`**: 2 rows on flat `#FF00FF` (row 0 idle, row 1 action), one column per
  character. `python3 tools/slice_sprites.py [--preview DIR]` (Pillow only; numpy isn't installed in the sandbox)
  keys out the magenta (un-mixing anti-aliased edges and magenta-tinted glows from the key colour), groups blobs
  into the grid, mirrors left-facing art so everything faces right, writes
  `shared/src/commonMain/composeResources/drawable/sprite_<name>_{idle,action}.webp` (Session 24: Compose Multiplatform resources,
  packaged as Android assets and as web files; before that `app/src/main/res/drawable-nodpi`) (Session 11: lossless WebP, round-trip checked
  pixel-identical; a stale `.png` twin is deleted, since both would map to one resource id), **verifies** each frame (bbox padding,
  transparent border, no magenta fringe, sane anchor) and regenerates `ui/SpriteManifest.kt`. Feet anchors: idle =
  bottom of the body blob, x from its lowest rows; action x is registered to the idle silhouette (head/torso
  weighted) so the body doesn't jump when the pose snaps. To add a character: add a column entry in `SHEETS`, run
  the slicer, add a `SpriteId` (with `heightTiles`, the idle body height in tiles) and map it in `SpriteId.of`.
- Sprites exist for the 4 heroes (4 frames each since Session 26), Elder / Quartermaster / Garrick, the campfire / stash chest / waystone props, the 4 bosses, Thornrat, Bristleboar, Rat-Knight,
  Candle-Wraith, Gargoyle, Rat-Sapper and Cinder-Elemental. The Spittoad, Brass Automaton, Hedge-Knight,
  Owl-Magus and Dread Badger have one-pose sprites of their own since Session 28. No creature has vector art or a recoloured stand-in.
- `SpriteBank.load` decodes every frame (`Res.readBytes("drawable/<name>.webp").decodeToImageBitmap()`) off the main thread at ViewModel start; `drawSprite` returns false (caller
  draws vector) until then. Menus use `SpriteFigure` (title slots, creation cards, Hero Sheet, NPC dialog
  portraits, HUD portrait via `Portrait`).
- Animation (`engine/SpriteAnimation`): idle/action alternate at 6 frames/s while moving, the action frame snaps in
  for 0.22 s after any skill (`GameEngine.sinceAction`), enemy attack (`Enemy.sinceAction`), during boss/creature
  wind-ups (telegraphs) and on NPC greetings (`GameEngine.npcGreet`, within 2.6 tiles, once per approach). Juice:
  breathing (±2.5%), walk hop + 5° forward tilt, attack stretch/lunge, white (gold for bosses, champions and the
  Paladin) hit flash from `Enemy.hitFlash` / `GameEngine.hurtFlash`. Facing flips with `scaleX = -1`; town NPCs
  turn toward a nearby hero; the cycloning bear flips 12×/s; dormant gargoyles don't breathe.

## Session 8: itemisation, boss upgrades, Seal Keys, quests (`Session8Test`)
- **Forging Potential** (`domain/ForgingPotential.kt`, `Item.forgingPotential`): every item has a 20–38 budget derived
  from a hash of its id and iLvl (no extra random draw, so seeded loot streams are unchanged). Each orb craft
  (`OrbCrafting.craft`) or Temper (`Blacksmith.forge`) rolls a `Spend`: 3–9, or a 10% **Critical Craft** costing 0.
  At 0 the item is locked against every orb and the Temper (`ForgingPotential.LOCKED`, no orb is spent) but stays
  wearable. Tooltips and Garrick's bench show a `ForgingPotentialMeter`; the ViewModel toasts the spend.
- Affix rolls × `LootGenerator.AFFIX_SCALE` 0.62 (Set affixes too). Monster curve (`CombatEngine.levelHpScale` /
  `levelDamageScale`): +15% HP and +12% damage per level from Lv 3 for 4 steps (×1.6 / ×1.48 at Lv 6); Session 10
  lifts the cap: +4% HP / +3% damage per level after Lv 6 (Session 11 levels: Abbot Lv 13 ×1.88 / ×1.69, Vane Lv 21 ×2.20 / ×1.93).
  `EnemyType.baseHp`/`baseDamage` are the table values; `maxHp`/`damage` are scaled. Boss rings still use
  `bossSlamHit` (reference hero HP), so they did not grow. Orb drops × `OrbCrafting.ORB_DROP_SCALE` 0.65 (chances,
  and `scaledCount` for counts, keeping guaranteed orbs ≥ 1).
- **Grimfang**: a pool of `MINION_POOL` 6 Bramble Thornrats (`Enemy.minion`, appended after the elites, never
  auto-respawn, never champions, no loot or quest credit) answers every `SUMMON_INTERVAL` 11 s of the sealed fight
  (2–3) and at 60% / 30% HP (3 each), capped at `MINION_CAP` 6. Lair reset, his death and rests dismiss them.
- **Abbot Hollowbone**: at range his Shadow Slam is replaced by Ossuary rings (`HazardKind.BONE_RING`: 1.3 s fuse,
  bursts once, 2 s life, 0.7 × the Shadow Slam hit). `abbotRingPhase`: 1 ring every 4.5 s above 50% HP, two
  overlapping rings every 3.4 s above 25%, then a chain every 0.9 s so a 3rd ring swells as the 1st fades.
  Bone Nova up close is unchanged.
- **Lair Seal Keys** (`SealKey`, `HeroState.sealKeys`, `Lair.sealKey`): `lairOpen` = the quest gate AND the key.
  Each key drops from its region's **Wing Warden** (`EnemyType.*_WARDEN`, `wardenKey`, borrowing another creature's
  art via `EnemyType.art`; always a Named Rare, even with `ChampionOdds.NONE`): Old Thornhide (Bogwater Fen),
  Sexton Graveknell (Graveknell's reliquary off the Drowned Cloister), Overseer Cogsworth (the Overseer's Vault),
  Castellan Briarmaw (the Hedge-Maze Keep). `SealKey.held` also counts an already-slain boss, so old saves keep
  their doors. Pre-Session-8 tests' `hero()` helper carries every key (`keys = false` to test the gate).
- **Quest board** (`domain/Expedition.kt`): 9 `SideQuest`s from `QuestGiver` ELDER (Errands button in his dialog),
  QUARTERMASTER (Bounties button) and BLACKSMITH (📜 tab): token quests (Scout Tags, Cursed Censers, Ember Cores,
  Toll Ledgers drop while running or, since Session 12, while on offer, from `GameEngine.killTargets` / `SideQuest.creatures`), crate smashing, kill counts, champion and
  Named Rare bounties. Offered once their region is open. `QuestBoard.turnIn` pays gold/shards; the engine pays XP
  and orbs. The drawer's Quest tab lists the 4 main quests (with their Seal Key objective) and every side quest.
- **Auto-currency magnet**: gold, shards, orbs and quest tokens within `magnetRadius` (3.6 tiles, Swift Scavenger
  widens it) fly to the hero and are collected at the pickup radius; items still need the Loot button.
- **Hide Normal Gear**: replaced in Session 14 by the Loot Filter pane (an old `filters=hideNormal` reads as Magic+).
- Art: `tools/make_icons.py` builds the legacy/round mipmaps and the adaptive foreground (80% art, feathered, on
  `@color/ic_launcher_bg` #152C1A; monochrome keeps the vector). `town_props_sheet` slices to the campfire
  (flickers, roars near the hero; `warm_glow` re-tints its magenta-faded halo), stash chest (opens near the hero; wild
  treasure chests use it closed) and waystone (runes lit once attuned) via `SpriteId.prop`. Trees, cottages,
  lanterns and streets are re-inked. World name plates skip any rect under the top HUD panels (`hudRects`).
  Garrick moved to (18.1, 23.7) (now `World.garrick` (17.0, 21.9), Session 19). The title header's Exit button finishes the Activity.

## Session 9: persistent regions, Reset Region, compact phones, release build (`Session9Test`)
- **Persistent regions**: regions are the four `HuntRegion`s (wild zone + its lair, via `GameEngine.huntRegionOf`). Dead
  creatures, slain bosses (and their open Golden Town Portals), opened chests, used shrines, broken crates and floor loot
  all stay as they are while the hero is in town or another region. Only Reset Region, a campfire rest (everything) or a
  death (all dead creatures) bring foes back.
- **Reset Region** (`GameEngine.resetRegion`, the waystone menu's bottom strip: tap a region, then "Confirm?"; needs a
  waystone underfoot and the region unlocked, `regionUnlocked`): that region's creatures, Wing Warden and boss reset
  (champions re-rolled), its lairs reset with their portals closed, its loot on the floor is cleared, and
  `World.redressZone` re-rolls only that zone's dressing. Chest / shrine ids are list indices, so `redressZone` returns
  old → new id maps for the kept zones and the engine remaps `openedChests` / `usedShrines`; crates keep `broken`.
  The menu closes on success so the toast shows.
- **Compact phones** (checked on `emulator-5554` with `wm size 720x1280 && wm density 320`, i.e. 640 × 360 dp; always
  `wm size reset && wm density reset` after): the title grid takes only the height left by header/footer (cards 112–132 dp,
  smaller title under 400 dp tall); under 720 dp wide the HUD top bar becomes a Row (hero panel · tracker in the gap ·
  buttons; shorter danger chip); under 700 dp the Hero & Bag drawer and Garrick's dialog slim their side panels and the
  forge tabs fall back to icons, so all 6 bag columns and 7 worn slots fit. `AdaptiveItemGrid`'s tile floor is 16 dp
  (24 dp used to push columns off-screen). The waystone menu scrolls.

## Session 10: balance, respawns & UI polish (`Session10Test`)
- **No mid-clear respawns**: see Respawns above (`AUTO_RESPAWN`). `Session6Test`/`Session9Test` assert the infinite timers.
- **XP pacing**: `Progression.xpToNext` is ×1.2 on Levels 1–7 (`EARLY_XP_BUMP`); main and side quest XP is ×0.65 (Briar
  260, Abbey 780, Foundry 2600, Highroad 5850; side quests 115–2080); creatures of Lv ≤ 6 (Act I; Session 11 moved it from 7 when the Abbey dropped to Lv 7) give ×0.65 XP
  (`CombatEngine.xpScale`, used by `GameEngine.killXp`, which also feeds the "+N XP" float). The quest/curve changes alone
  left a full Act I at Lv 6, so the Act I creature trim is what lands it at Lv 5 (`aFullActOneEndsAroundLevelFive`).
  Blighted Hunt XP is unchanged.
- **Flat damage / HP affixes**: `LootGenerator.coreAffixScale` cuts `FLAT_DAMAGE` and `MAX_HP` rolls (and Set lines) by 30%
  up to iLvl 12, fading back to ×1 by iLvl 24, on top of `AFFIX_SCALE`.
- **UI**: the drawer's tab chips take `horizontalPadding`/`fontSize` (8 dp, or 5 dp / 12 sp under 760 dp), and the
  header subtitle is two texts: "Level N Class · " ellipsizes, the "● gold · ◆ shards" purse never does ("Lv" when
  compact). The Hero Sheet's Act heading wraps to 2 lines. Passive-web keystone names hang outward (above the top
  corners, below the bottom ones, aligned toward their side) inside the canvas's `WEB_PAD_Y` 40 dp vertical margin.

## Session 11: Scrap-Vortex, Act pacing, onboarding, UI fixes, WebP (`Session11Test`)
- **Collapsing Scrap-Vortex** (`engine/ScrapVortex`, `HazardKind.SCRAP_RING`, `AttackKind.SCRAP_VORTEX`): in the sealed
  Works, `GameEngine.updateForemanVortex` casts one `FIRST_DELAY` 5 s into the fight, then every 8.5 s (6.5 s enraged),
  never two at once. A ring of radius 12 centred on where the Foreman stood holds for a 0.8 s fuse (dashed, harmless), then
  contracts to 0.9 over 2.4 s (faster than a hero walks). 3 safe gaps (0.75 rad each, evenly spaced, random rotation in
  `Hazard.angle`); `ScrapVortex.sweeps` checks the band swept each frame (no tunnelling) and the hero is hit once
  (`Hazard.tick`) for `bossSlamHit` × 0.76 unless their centre is in a gap's wedge or they are mid-dash. The Steam Vent nova is
  retired (the enum value stays); the Foreman lobs Slag Barrage at any range. `castScrapVortex(f, rotation)` is internal for tests.
  `WorldRenderer.drawScrapVortex`: orange-red slag arcs with brass cog teeth, pale-teal safe wedges with chevrons at each gap.
- **Act pacing** (`domain/ActPacing`): bands Act I 2–6, II 7–13, III 11–16, IV 15–21 (first = weakest creature, last = boss).
  `Zone.levels`, the creature table, `RegionQuest.areaLevels` and the Quest tab's area levels read them, so a Lv 5 Act I
  finisher meets the Abbey at exactly +2 (×1.15 taken / ×0.92 dealt). Lower creature levels also lower their scaled HP /
  damage, their drops' iLvl and boss-ring damage (all level-driven); Session 12 then lowered the quest Relics to 10/14/18.
- **First Strike on the Anvil** (`SideQuest.FIRST_STRIKE`, `SideObjective.CRAFT`, Garrick, region ANYWHERE so it is on offer
  from the first visit): accepting hands over `starterShards` 8 + `starterOrb` Acorn of Transmutation (`QuestBoard.accept`);
  any successful Temper or orb craft (`QuestBoard.crafted`, called from `GameEngine.forge`/`craftOrb`) completes it; turn-in
  pays 60 gold, 70 XP and 1 orb. Garrick's dialog opens on the Quests tab while it is offered or ready.
- **UI**: Garrick's tabs are a 2 × 2 grid of equal labelled pills (Session 20: three, the 👑 Crown tab removed) (`ForgeTabs`/`ForgeTab`: 🔨 Anvil · ✦ Orbs · 👑 Crown ·
  📜 Quests, "!" on new jobs; `TabChip` takes a `modifier`). Overhead health bars follow `Enemy.showsHealthBar` (every living
  Magic / Named Rare champion and Warden even at full HP, wounded commoners, never bosses) and are drawn in their own pass
  after all bodies (a packmate's sprite drawn later used to hide them); champion plates sit above the bar at the sprite's
  real height (they used to sit at 2.4 × radius, over a tall sprite's bar). The drawer's right card gets a fresh scroll state
  per pick (`key(selected?.id)`), and the Hero Sheet header row is top-aligned, so "Hero Sheet" never starts clipped.

## Session 12: retroactive quest credit, quest badges, Relic levels (`Session12Test`)
- **`QuestLedger`** (`domain/QuestLedger.kt`, `HeroState.ledger`, saved as `tally=`; old saves and corrupt entries decode to
  zero): lifetime tallies counted whether or not a quest runs: non-boss region kills and boss kills per `HuntRegion`, kills
  per creature (`EnemyType.name`), champion and Named Rare kills, crates per region, forge crafts (`QuestBoard.crafted`) and
  quest tokens picked up. Grimfang's summons are never tallied. `GameEngine.kill` / `breakOpen` / `pickUpCurrency` feed it.
- **Accepting seeds progress**: `HeroState.acceptBriarQuest` / `acceptAbbeyQuest` / `acceptRegionQuest(q)` (used by the engine)
  pass the region's kills and boss kill into `QuestState.accept(kills, bossSlain)` etc.; `QuestBoard.accept` gives side quests
  `QuestLedger.creditFor(q)`. Both are capped at the target and settle at once, so a hero who cleared the Hollow before
  meeting Aldous gets 10/10 on accept (Grimfang's lair is still gated by quest 1, so he is fought after). The pure
  state classes keep the old rule (no credit without a ledger). Offered side-quest cards show "Already done: …".
- **Tokens before accepting**: a token quest on offer (`NOT_STARTED` and `available`) also drops its token, rolled on its own
  `tokenRandom` stream (`seed * 71 + 13`) so loot/AI streams are unchanged; the pickup goes to the ledger (no toast,
  `GameEvent.QuestToken.accepted = false`). `KILLS`/`TOKENS` creature lists moved to `SideQuest.creatures` (names).
- **Town badges** (`QuestBadges.of(hero, giver)`, `WorldRenderer.townBadges`): gold **`?`** if any of a giver's main or side
  quests (or, for the Elder, a finished Blighted Hunt) waits to be handed in, else **`!`** if one is on offer (the Elder's next
  main quest, an unstarted Hunt, any `available` side quest), else none. Drawn in the name-plate pass just above the plate;
  if the plate is skipped under a HUD panel the badge still draws in its place when its own rect is clear.
- **Quest Relics**: `AbbeyQuestState.REWARD_ITEM_LEVEL` 10, `RegionQuest.FOUNDRY/HIGHROAD.rewardItemLevel` 14 / 18 (Req Lv 9 /
  13 / 17, each below its Act's boss level).

## Session 13: Causeway, boss mechanics, Rifts, parody Relics, crafting (`Session13Test`)
- **Top-centre tracker** (`GameScreen.CenterTracker`): one slim row (zone · quest line, 11/10 sp) in a pill drawn at
  `TRACKER_ALPHA` 0.65 via `graphicsLayer`, so the hero and foes north of centre stay visible. Inside a Rift it shows
  "Rift T<n> · <biome> · <modifier tags>" and a 150 dp violet progress bar with its % (gold at 100%) from `HudState.rift` (`RiftHud`).
- **The Abbey Causeway** (`Zone.ABBEY_CAUSEWAY`, levels `ActPacing.CAUSEWAY` 5..6, outdoor, Act I for story/hunt/reset purposes):
  its own tile region at `World.CAUSEWAY_X` 386 (56 wide; `causewayRooms`: landing, west bridge, drowned chapel ruins, north
  mire, fen stair, sunken fen, east bridge, gatehouse yard). Drawn by `WorldRenderer.drawCausewayTile` (mossy flagstones; every
  non-floor tile is fen water with reeds and lily pads). Creatures (appended to `World.spawns`, older indices unchanged): Fen
  Lurker (rat art), Bog Spitter (toad art, ranged), Ruin Tusker (boar art) and **Gatekeeper Vesper** (`EnemyType.miniBoss`,
  Rat-Knight art; `alwaysNamed` = Warden or mini-boss, so always a Named Rare even with `ChampionOdds.NONE`) at the postern.
  Reached by `Waystone.ABBEY_CAUSEWAY` (appended): `Waystone.attuned(hero, w)` treats it as attuned once Grimfang is slain
  (`HeroState.causewayUnlocked` = `Chronicle.waystoneKeyFound`), so Oakhaven's stone warps there straight away. NPCs:
  `CAUSEWAY_EXIT` (road home to Oakhaven) and `ABBEY_POSTERN` (`GameEngine.enterPostern` → crypt arrival; needs `cryptUnlocked` and
  Vesper dead or the bridge quest ready/complete). The Briar crypt door still works.
- **Breach the Causeway** (`CausewayQuestState`, `HeroState.causewayQuest`, saved as `causeway=`): offered by Aldous once quest 1
  is turned in (`causewayOffered`), before the Abbey quest (the Abbey is offered once it is taken or done; `elderDialogue` and the
  Elder buttons follow that order). 10 Causeway kills + Vesper; retroactive via `HeroState.acceptCausewayQuest()` (ledger kills by
  creature name); reward 120 gold, 420 XP, a Rare at iLvl 7. Counts in the Elder's badge and the drawer's Quest tab ("I½").
- **Grimfang's charge** (`AttackKind.CHARGE`, `GameEngine.updateGrimfangCharge`): `Enemy.chargeTimer` rolls 4.5–8.5 s on the
  boss's own `bossRandom` stream (`seed * 97 + 41`), keeps counting through his bites and slams, and fires as soon as he is back
  in CHASE, at any distance (his old long-range lunge is gone; `inReach` for his slam is now melee only). 0.65 s wind-up
  (`Enemy.CHARGE_WINDUP`, never enrage-shortened) with a `Telegraph.Line(charge = true)` lane (chevrons) clipped at walls by
  `world.travel`, then he runs it (`Enemy.CHARGE_LENGTH` 12) hitting once for damage × `CHARGE_HIT` 2.4. `startCharge` /
  `nextChargeDelay` are internal for tests.
- **Vane** (`GameEngine.updateVane`, also used by a Vane Rift Guardian): Shadow-Step every 7–10 s (`STEP_MIN/MAX`): violet
  `FxKind.SHADOW_STEP` smoke, `Enemy.veilTimer` 0.5 s (`STEP_VEIL`) during which he is untargetable, harmless, skipped by
  separation and drawn only as a violet ring closing on `Enemy.veilTarget` (4–9.5 tiles from the hero in his arena), then he
  reappears in smoke. At 65% and 35% HP (`CLONE_THRESHOLDS`) two **Shadow Clones** (`EnemyType.VANE_SHADOW`, a `VANE_CLONE_POOL`
  of 4 minions after Grimfang's Thornrats; 700 HP / 30 damage table values, ranged `ProjectileKind.SHADOW` bolts) step out and
  stay until slain; court reset, his death, rests and a collapsed Rift dismiss them (`dismissMinions(type)`). Drawn at sprite
  alpha 0.5 with a violet glow. `liveMinions()` now filters Thornrats, `liveClones()` the clones.
- **Shattered Crown Rifts** (`domain/Rift.kt`, `engine/RiftGen.kt`, `GameEngine` "Session 13" block): unlocked by the reforged
  Crown (`Rifts.unlocked`). The **Rift Stone** (`NpcKind.RIFT_STONE` at `World.riftStone` in Oakhaven, (13.9, 23.6) since Session 19) opens
  `Modal.RIFT` (`NpcDialogs.RiftDialog`: tier −/+ from 1 to `Rifts.maxTier` = max(`RiftState.highestTier`, hunts done + 1), the
  rolled biome + 2–3 `RiftModifier`s, Reroll, Open, Empower ◆10 & Open). Plans and layouts roll on `riftRandom` (`seed * 89 + 3`).
  `openRift` carves a `RiftGen` layout (5 × 5 grid of 14-tile cells (Session 15; was 12), 9–13 chambers, L corridors, random walk so all
  connected) into the 72-tile Rift box (Session 15; was 64) at `World.RIFT_X` 446 (`World.buildRift`, `riftBiome` picks the violet-capped palettes),
  fills every chamber but the first from a fixed pool of `RIFT_POOL` 64 enemies (`Enemy.rift`; `Enemy.type` is now a var; idle
  slots are `EnemyType.RIFT_SHADE` in `Zone.SHATTERED_RIFT`): 3–5 per pack (+35% Pack Size), 22% Magic packs, 10% led by a Named
  Rare (+1 mod under Extra Champion Modifiers). Creatures use `Enemy.riftLevel` = 19 + tier (level, HP, damage and XP all key
  off it; biome table HP/damage are normalised to `RIFT_REF_HP` 750 / `RIFT_REF_DAMAGE` 55; Life/Damage/Speed modifiers ×1.4 /
  ×1.3 / ×1.25). Kills add 1 / 3 / 8 progress points; the goal is 70% of all points. At 100% the **Rift Guardian** (the last pool
  slot, the biome's boss type, `RIFT_GUARDIAN_HP` 5200 table HP +8%/tier) appears ~4.5 tiles from the hero with that boss's
  mechanic (charge / Ossuary rings / Scrap-Vortex / Shadow-Step + clones) and the HUD boss bar. Its death: Rare+ and Magic+ at
  `Rifts.itemLevel` (20 + tier − 1, ≤ 40), a bonus Relic (`guardianRelicChance`), a parody Relic (`guardianParodyChance`, 17% (Session 38: 4.25%) at
  T1 +2%/tier), boosted endgame orbs (`OrbCrafting.boostedOrb`, + Moonstone / Chaos / Exalt rolls; more when Empowered), gold
  and shards, `Rifts.complete` (tier + 1) and a victory `RIFT_EXIT` portal (id 1) home. The entrance `RIFT_EXIT` (id 0) abandons
  it. Leaving (`leaveRift`/any teleport out) or dying collapses the Rift (`collapseRift`: pool back to dormant shades, floor loot
  and hazards cleared). Rift creatures never respawn, give no quest/ledger/hunt credit and are excluded from rests and region resets.
  Saved as `rift=<highestTier>,<completed>` (Session 15 appends `,<lastTier>,<standard>,<empowered>`). The Elder no longer offers new Blighted Hunts (a running `hunt=` still finishes and
  pays; `QuestBadges` counts only a running hunt), his endgame lines point to the Rift Stone, and the title card shows the Rift Tier.
- **Parody Relics** (`domain/ParodyRelic.kt`): The Stone of Gordon (ring: skill damage, crit, Gold & Shard Find, mana), Harlequin's
  Nightcap (helm: damage reduction, Max HP, cooldown reduction, mana), Wind-Up Burrito (off-hand: attack/cast speed, flat damage),
  String of Whiskers (amulet: life on hit, damage reduction, armour), with flavor text in the tooltip. Any Relic roll at iLvl ≥ 8 (Session 38: each has its own `minItemLevel`, 10–20)
  is one 1 time in `POOL_ODDS` 6 (`LootGenerator.roll(parodies = true)`; the Sun-Seed Crown passes `false`); their values are
  ×1.25 Relic rolls. Their unique lines are `AffixType.unique` (`SKILL_DAMAGE`, `DAMAGE_REDUCTION`, `COOLDOWN_REDUCTION`,
  `TREASURE_FIND`), never rolled on other gear (`AffixType.ROLLABLE`). New stats (`Stats.damageReductionPct` (capped 50% in
  `hurtHero`), `cooldownReductionPct` (capped 40%, skills only), `findPct` (gold and shard drops)) are appended to the stat line
  (`statsFromString` reads 15 values, old saves default 0).
- **Forging Potential** (`ForgingPotential.rangeFor`): 25–38 at iLvl 1–10, 40–58 at 11–19, 60–85 at 20+ (`MIN` 25, `MAX` 85).
  `Weight.LIGHT` (Transmutation, Alteration): 1–3, 20% Critical Craft; `Weight.HEAVY` (Regal, Exalt, Chaos, Moonstone, Temper):
  3–6, 10% critical (`weightOf(orb)`). Items already saved keep their stored budget.
- **Moonstone of Refinement** (`CraftOrb.MOONSTONE`, appended; drop weight 3, ◆30 at Garrick): rerolls every affix value within
  `LootGenerator.itemAffixRange(item, type)` and keeps the affixes; works on Magic / Rare / Set / Relic (the one orb handcrafted items
  accept), not Normal. `affixRange(type, level, rarity)` is the band `rollValue` draws from (Sets ×1.2 ±10%, Relics ×1.5 ±25%), and
  the tooltip / Garrick's bench print it beside each affix: `+14% Attack Speed [8–15%]`. Rift Guardians and Empowered Rifts drop
  Moonstones, Thistles of Chaos and Starlight Exalts far more often (`OrbCrafting.boostedOrb`).

## Session 14: Loot Filter pane, class-flavored signature bases (`Session14Test`)
- **Loot Filter** (`domain/LootFilter.kt`, `HeroState.lootFilter`, saved per hero as
  `filters=rarity:<ALL|MAGIC|RARE>,ilvl:<0..30>,slots:<WEAPONS/HELMS/...>,class:<OFF|HIGHLIGHT|ONLY>`; old `hideNormal` → Magic+,
  missing/corrupt parts → defaults). `LootFilter.shows(item, heroClass)`: Set and Relic always show; with the class-base option on,
  the hero's preferred signature bases always show; otherwise the rarity floor (`MinRarity`), the iLvl floor and the `SlotGroup`s
  (Weapon = main hand, Off-Hand (Session 25), Helms, Chest, Boots, Rings, Amulets) apply, and `ONLY` hides every other main-hand weapon and helm.
  Gold, shards, orbs and quest tokens are not items and are never filtered (`GameEngine.lootVisible`). Hidden gear stays on the
  ground and off the Loot button. `HIGHLIGHT`/`ONLY` draw a pulsing gold star over preferred bases (`GameEngine.lootHighlighted`,
  `WorldRenderer.drawClassBaseStar`).
- **Pane** (`ui/LootFilterViews.LootFilterDialog`, `Modal.LOOT_FILTER`): opened from the HUD's 🔍 button (badged "On" while
  `LootFilter.active`) or the Bag header's Loot Filter chip (`openLootFilter(fromDrawer = true)`: closing returns to the drawer).
  Two columns ≥ 560 dp (rarity · iLvl stepper ±1/±5 · class bases | slot toggles with All/None · "Always Shown" chips), one
  scrolling column below; changes apply at once (`GameViewModel.setLootFilter`), Reset restores the open default, and the header
  counts gear on the ground shown/hidden. On compact phones the HUD purse sits under the three buttons so the tracker keeps its width.
- **Signature bases** (appended to `LootGenerator.BASES`, `ItemBase.flavor`/`classes`/`signature`; tier 2 so Req Lv ≥ 4, dropping from
  `SIGNATURE_LEVEL` iLvl 4; `rollBase` keeps them in the crafting pool beside the best plain tier). Implicits grow with iLvl:
  Sun-Scepter (flat + Damage% + **Holy Damage**), Bramble-Staff (flat + Spell Power + **Shadow Damage**), Oak-Maul (flat + **Cleave &
  Heavy Hit Damage**), Fang-Dirk (flat + Attack Speed + Crit), Full Visor (Armour), Runed Circlet (Max HP + Cooldown Reduction),
  Shadow Hood (Move Speed + **Evasion**). Preferred (`ClassBases.preferred`): Paladin Sun-Scepter, Fang-Dirk, Full Visor, Runed Circlet;
  Warlock Bramble-Staff, Runed Circlet, Shadow Hood; Guardian Oak-Maul, Full Visor.
- **New stats** (appended to `Stats`/`StatKind`; `statsFromString` reads 19 values, older saves default 0): `holyDamagePct`,
  `shadowDamagePct`, `heavyHitPct` are added to a hit's % by its `DamageTag` (`CombatEngine.heroHit(..., tag)`; `GameEngine.hit(m, tag)`):
  HOLY = Judgment Lance, Sanctuary Ward pulses/retaliation, the crescent wave; SHADOW = every Warlock skill hit; HEAVY = Paw-Smash,
  Fluff Cyclone, Belly-Flop. `evasionPct` slips a non-boss creature's blow (`hurtHero`, capped `MAX_EVASION` 30%, rolled only when > 0,
  never boss attacks or floor hazards).
- **Tooltips** (`ItemDetail`): "Signature base · <name>", a gold "★ <Class> base" line for the hero's own preferred bases, then an
  IMPLICIT block, then PREFIXES / SUFFIXES (`AffixType.isPrefix`, display only). Implicits never change under orbs (all
  `item.copy` the affixes only) and are scaled by Tempering (`Session14Test.implicitsSurviveEveryOrbAndTheTemper`).

## Session 15: Rift Atlas, tier memory, uncapped tiers, roomier Rifts, town art, sprite downscale (`Session15Test`)
- **`RiftState`** (`domain/Rift.kt`) gains `lastTier` (0 = never picked) and the Atlas sets `standardClears` / `empoweredClears`,
  saved as `rift=<highest>,<completed>,<lastTier>,<standard>,<empowered>`, with the tier sets as dot-separated runs (`1-7.9.12`,
  `RiftState.encodeTiers`/`decodeTiers`, malformed runs are skipped). A Session 13/14 save (2 fields) backfills Standard ticks
  for every tier below its record (it must have closed them); Empowered stays empty.
- **Last-selected tier, per hero**: `Rifts.defaultTier(h)` = `lastTier` if it is still open, else `maxTier`. Touching the Rift Stone
  rolls that tier. `GameEngine.selectRiftTier` (the dialog's −/+, Reroll and Atlas rows via `GameViewModel.planRift`) and
  `openRift` store it (`Rifts.select`). A bare `planRift` (an engine re-roll) does not.
- **Uncapped tiers**: `Rifts.MAX_TIER` 999 (was 50). `complete` always opens `tier + 1`, and creatures keep levelling to
  `MAX_MONSTER_LEVEL` 99 (19 + tier). Item level still caps at 40.
- **Rift Atlas**: `Rifts.complete(h, tier, empowered)` ticks Standard, or only Empowered for an Empowered Rift (independent
  boxes, so a full tick takes both runs). `RiftState.atlasComplete` = both ticked. `Rifts.atlasBonusPct` = 2% per such tier
  (`ATLAS_BONUS_PER_TIER`, capped at `ATLAS_BONUS_CAP` 100), and `atlasQuantity` = 1 + bonus. In Rifts it multiplies creature item
  and Magic-base drop chances, every shard drop (`atlasScaled`, never below the base) and the Guardian's orb count, plus an extra
  Magic+ item at `qty − 1` odds.
- **Rift Stone dialog** (`NpcDialogs.RiftDialog`): the gold **Atlas Completion Bonus** banner sits on top. At ≥ 600 dp wide the offer
  (`RiftOffer`) and a 300 dp (280 dp under 760 dp) **Rift Atlas** column (`LazyColumn` of `RiftAtlasRow`: "T<n> · Lv", ✓ Standard
  green, ✓ Empowered violet; the selected tier is gold-bordered; tap a row to pick it; a closing "Tier N+1 sealed" line) sit side by
  side. Narrower screens stack them in one scroll. Under 760 dp the button reads "Empower ◆10".
- **Roomier Rifts** (`engine/RiftGen`): `CELL` 14, `TOP` 4, chambers 8–10 × 6–9 (mean ≈ 67.5 tiles², +38% over
  `OLD_MEAN_CHAMBER_AREA` 48.75), corridors 4–5 wide (`MIN/MAX_CORRIDOR`) or, 20% of the time (`CHOKE_CHANCE`), a 3-wide choke.
  `RiftLayout.corridors` lists the legs. `World.RIFT_W` is 72 (the world grew 8 tiles east). Packs spread 1.3–3.4 tiles.
- **Town art** (`WorldRenderer`): `drawRiftStone` is a two-step mossy carved plinth with a ring rune, and a bevelled monolith (lit /
  shadowed facets, pale cap, grain, glowing shard-crack, carved face runes). Awake, 4 floating violet glyphs and 7 orbiting embers
  pass behind and then in front of it. `drawMarketStall(…, time)`: bark-lined posts, a crossbeam, the striped awning, two flickering
  lanterns, a weapon rack behind the counter, crates, a hooped barrel and a coin sign. `drawWell(…, time)`: a coursed mossy drum,
  rippling water with a glinting coin, a winch, rope and bucket, and a shingled roof. Cottages get a watercolor wash, eave shade, a
  door step and ivy. The Rift Stone's plate lifted 2.85 tiles (Session 18: it hangs below the plinth instead).
- **Sprite downscale** (`tools/slice_sprites.py`): frames are still registered at full resolution, then each sprite's idle/action pair is
  LANCZOS-resampled (premultiplied alpha, ringing under alpha 2 cleared, 2 px `OUT_PAD`) by one shared factor, so its longest frame
  side is `STANDARD_PX` 192 (`BOSS_PX` 256 for `bosses_sheet`). Anchors and body heights scale with it (the renderer sizes by
  idle body height, so nothing changes in game). `verify` flags any frame over its limit. drawable-nodpi went from 3.3 to 1.6 MB.

## Session 16: town-dialog UX polish, portals clear of loot (`Session16Test`)
- **Backdrop dismiss** (`ui/HeroDrawer.kt`): `Modifier.modalScrim(onDismiss)` on a modal's dimmed backdrop always swallows touches;
  given `onDismiss`, a tap that lands on the backdrop itself closes the modal (`detectTapGestures`). The card wears
  `Modifier.swallowTaps()` so taps on its blank areas never fall through. The Elder, Waystone and Rift Stone dialogs use it, and
  `ModalFrame(onDismiss = vm::closeModal)` for Bramwell and Garrick (near-full-screen, so only the inset margin dismisses). The
  Stash, Hero drawer and Loot Filter keep the old swallow-only scrim. Farewell / ✕ buttons are unchanged.
- **Dialogs stay open on quest actions**: the Elder's primary button reads `domain/ElderDesk.offer(hero)` (same Briar → Causeway →
  Abbey → Foundry → Highroad → hunt-bounty order as before) and no longer calls `closeModal()`, so after Accept / Turn In the
  dialog recomposes in place (via `heroVersion`) with the next offer. Side-quest boards (Errands / Bounties / 📜) already stayed open.
  Never add `closeModal()` to a quest button; the ViewModel only changes the modal on `GameEvent.OpenNpc` and explicit closes.
- **Return portals clear of loot** (`GameEngine.portalSpot(death, extra)`): after a lair boss's or Rift Guardian's drops are placed,
  the Golden Town Portal (`openBossTownPortal`, kept per lair in `World.townPortalPos`; `setTownPortal(l, open, at)`, forgotten when
  closed so `LairLayout.townPortal` is only the fallback) and the Rift victory `RIFT_EXIT` open `PORTAL_OFFSET` 4 tiles from the
  death spot, stepping out 0.5 at a time to `PORTAL_MAX_OFFSET` 6.5 over `PORTAL_ANGLES` 16 directions (first pointing away from
  the hero): open floor in the same zone (lairs: `inArena`), a 0.6-radius body fits, line of sight to the death spot, and at least
  `PORTAL_LOOT_CLEARANCE` (`PICKUP_RADIUS` + `TALK_RADIUS` = 4.0) from every ground drop, so no spot within pickup reach of a drop
  is in talking reach of the portal. Falls back to the clearest candidate, then the old spot.

## Session 17: Bramwell's spot, waystone order, Causeway reset (`Session17Test`)
- **Bramwell** stands south of (in front of) his stall (Session 19: `World.quartermaster` (10.3, 23.75), `World.stall` (10.3, 22.4)): bodies are y-sorted, so at y 25.3 the
  stall's awning was painted over his lower half.
- **Waystone menu order**: `Waystone.MENU_ORDER` (Oakhaven, Causeway, Abbey, Foundry, Highroad) drives `WaystoneDialog`; the enum
  order is unchanged (ordinals are waystone NPC ids). Each region row shows `Waystone.levels(w)` (the `ActPacing` band) as "Lv a–b".
- **`ResetArea`** (`domain/Waystone.kt`: BRIAR, CAUSEWAY, ABBEY, FOUNDRY, HIGHROAD) is what the Reset Region strip resets.
  `GameEngine.resetArea` / `areaUnlocked` (Causeway: `causewayUnlocked`) and `resetAreaOf(zone)`; `resetRegion(HuntRegion)` delegates
  to the region's main area. Briar Hollow and the Causeway now reset separately (before, Briar's reset revived the Causeway too).
  `ParchmentButton` takes a `fontSize` (12 sp on the strip, so five fit at 640 dp).

## Session 18: compact Oakhaven Watch square (`Session18Test`)
- **Layout** (`engine/World.kt`): the palisade shrank to `hub` = (4, 13.5)–(20, 25.5) (16 × 12 tiles, was 20 × 20); the east gate
  (y 17.2–22.8) still meets the Hollow trail, the North Gate is x 11.1–13.9 and `northRoad` now starts at (12.5, 13.5). Around the
  campfire (13, 20): `heroSpawn` (14.9, 18.45) just NE of the fire, `elder` (11.0, 18.05) NW, the Oakhaven waystone (14.0, 17.4) N,
  `stall` (9.7, 20.8) with `quartermaster` (9.7, 22.15) in front SW, `garrick` (16.1, 22.0) + `forge` (17.7, 22.8) SE, `riftStone`
  (12.65, 23.5) and `stash` (14.3, 22.75) on the south edge. All within `plazaRadius` 3.9 (test bound 4.5). Cottages at (7.6, 16.3),
  (6.2, 19.7), (18.0, 16.2), (6.6, 24.2), the well at (18.8, 24.6), six lanterns at the gates and plaza corners. The forest scatter
  now fills the strip outside the old walls (its seeded layout changed; every route/reachability test still passes).
- The spawn is now within reach of the waystone (Interact shows Travel at spawn); `WaystoneTest`/`Session9Test` step to Bramwell's
  counter first to test "no waystone underfoot".
- **Plaza** (`WorldRenderer.drawTownCobbles`): `hubPaths` is one street (east gate → fire → North Gate). Each layer (inked kerb, dashed
  mortar, two fills) is painted for the street and the disc together, so the disc has one continuous outer border and the spokes join
  it seamlessly; disc setts run in concentric rings, spoke setts stop at the rim, and a hearthstone pad sits under the fire.
- **Plates**: the Rift Stone and Shared Stash hang their plates 0.3 tiles below their feet (the fire's and Bramwell's plates sit
  above them). Quest badges are drawn after all plates; one that would land on another NPC's plate moves to the left of its own.
- **Camera**: on screens taller than the 12.5-tile design height (16:9 compact phones), the camera leans north by the spare rows
  (≤ 1.5 tiles) while the hero is in Oakhaven Watch, so the top HUD never covers the northern plates. 20:9 phones are unchanged.

## Session 19: a roomier plaza, the Shared Stash moved west (`Session18Test`)
- **Layout** (`engine/World.kt`): `plazaRadius` 4.6 (was 3.9) and `hub` = (3, 12.5)–(21, 26.5) (18 × 14, was 16 × 12); the
  fire stays at (13, 20), the east gate at y 17.2–22.8, and `northRoad` / the North Gate spoke now start at (12.5, 12.5). Stations:
  `heroSpawn` (14.2, 18.4), waystone (13.9, 17.1) N, `elder` (10.4, 17.1) NW, **`stash` (8.4, 19.5) on the west rim** (between
  the Elder and Bramwell's stall, 3.1 / 4.7 tiles from them and 8.9 from Garrick), `stall` (10.3, 22.4) + `quartermaster`
  (10.3, 23.75) SW, `riftStone` (13.9, 23.6) S, `garrick` (17.0, 21.9) + `forge` (18.6, 23.2) SE. Cottages (6.8, 15.6),
  (5.0, 20.2), (18.6, 15.4), (6.2, 24.4); the well (16.3, 25.2); lanterns at the gates and the south corners.
- **Spacing rules** (`Session18Test.theSharedStashIsClearOfGarrickAndEveryStationIsSpacedOut`): the stash is 3+ tiles from the
  Elder and Bramwell, 5+ from Garrick and 2.5+ from every town NPC; every pair of the six stations is 2.5+ apart; and no
  open spot within `TALK_RADIUS` of Garrick makes Interact offer the stash. Stations sit within 5 tiles of the fire
  (radius + 0.2), and the spawn-view test still holds (±6 tiles across, north plates clear of the top HUD).
- **Renderer**: the stash's plate now sits above it (only the Rift Stone hangs its plate below). The fire's warm glow is
  `plazaRadius − 0.4`. A name plate that lands on one drawn earlier slides sideways clear of it (on 16:9 compact
  phones the Waystone's plate used to cover the Elder's).

## Session 20: Crown turn-in, Rift Ledger, Oak-Gall of Regal (`Session20Test`)
- **Crown as a quest turn-in**: `Chronicle.canReforge(h)` now also needs Act IV (the Highroad quest) turned in to Aldous, not just
  Vane's shard. `QuestBadges.of(h, BLACKSMITH)` adds a READY_TO_TURN_IN stage while `canReforge`, so Garrick wears the gold `?`.
  `BlacksmithDialog` shows `CrownTurnInCard` ("Quest complete: Reforge the Sun-Seed Crown", `Chronicle.CROWN_QUEST_TITLE`, the three
  shards and a "Reforge the Crown" button) between the header and the panels. Turning in calls `vm.reforgeCrown()` and the dialog
  stays open: the card flips (local `crownJustReforged`) to "The Sun-Seed Crown is whole again!" with "Shattered Crown Rifts
  unlocked" until the dialog closes. `ForgeTab.CROWN` and `CrownForge` are gone (Anvil / Orbs on one row, Quests full width below).
- **Empowered ticks both**: `Rifts.complete(h, t, empowered = true)` adds `t` to `standardClears` and `empoweredClears`, so one
  Empowered run earns the tier's full +2%. `RiftState.decode` unions the Empowered set into Standard, backfilling older saves.
- **Rift Ledger**: the Atlas is the **Rift Ledger**, its bonus the **Rift Mastery Bonus** (UI and code): `RiftState.ledgerComplete`,
  `Rifts.masteryBonusPct` / `masteryQuantity` / `MASTERY_BONUS_PER_TIER` / `MASTERY_BONUS_CAP`, `GameEngine.masteryScaled`,
  `NpcDialogs.LedgerMasteryBanner` / `RiftLedgerHeader` / `RiftLedgerRow` / `LedgerTick` / `RiftLedgerSealed`. Sections below that
  say "Atlas" describe Session 15 under its old name.
- **Oak-Gall of Regal** (`CraftOrb.REGAL`'s display name; the enum name is unchanged, so saves are fine):
  every Rift Guardian drops `OrbCrafting.guardianRegals` = 1–2 (Empowered 2–3) +1 per 10 tiers on top of its boosted orbs; Rift
  Magic packs and Named Rares roll `OrbCrafting.riftChampionOrb` (`RIFT_CHAMPION_WEIGHTS`: Transmutation 32, Alteration 30,
  Regal 28, Chaos 6, Moonstone 3, Exalt 1) from Tier 1 (Empowered Rifts still swap half for `boostedOrb`); normal Rift creatures
  keep `randomOrb`. Guardian Regals use the loot stream after the boosted orbs, so seeded Guardian hauls changed.
- **Orb Exchange** (`domain/CraftOrb.kt` `OrbExchange`, `GameEngine.exchangeOrbs`, `vm.exchangeOrbs`): 5 Acorns of Transmutation →
  1 Bramble of Alteration; 5 Brambles of Alteration + ◆5 → 1 Oak-Gall of Regal. Listed under the orb cards in Garrick's Orbs tab
  (`OrbExchangeCard`, Trade button disabled with the reason when short).

## Session 21: the Weasel Skirmisher, 4th playable class (`Session21Test`)
- **Class** (`HeroClass.WEASEL_SKIRMISHER`, title "Skirmisher", default name "Whisper"; `SkirmisherTraits`): base Stats carry
  `attackSpeedPct` 22 (×1.22 swing rate; Session 22, was 35), crit 5 + 12, `evasionPct` 12; run speed 4.6 × 1.08 (Session 22, was 1.15); HP 110 +11/lvl, armour 9 +1/lvl,
  mana 50 +4/lvl (less HP/armour than Paladin and Guardian at every level, more HP than the Warlock). Melee (`isCaster` false).
- **Skills** (`GameEngine` "Session 21" block, constants `VIPER_*`, `VENOM_*`, `FAN_*`, `SMOKE_*`, `CLOAK_*`, `STEP_LUNGE_*`):
  Viper Slash (ATTACK, 0.4 s): 2 strikes ×0.55 per foe in a 1.75-tile ~100° arc, each crit at ×1.95 (`VIPER_CRIT_MULTIPLIER`, Session 22; was ×2.2) (`heroHit(critMultiplier)`) and a
  30% chance per strike to add **Venom** (`Enemy.venomStacks` ≤ 5, 4 s refreshed, 18% of the hit per stack per second, ticking every
  0.5 s as green `FloatKind.VENOM` numbers; `applyVenom` is internal for tests; `updateVenom` walks the fixed enemy list).
  Fan of Thorns (SKILL_1, 6 s, 14 mana): 5 `ProjectileKind.THORN_KNIFE`s over a 60° cone, non-piercing (`Projectile.pierce`), each ×0.75,
  Venom + a 30% slow for 2.5 s. Slows are graded now: `Enemy.slowFactor` (Hex 0.5, Fan 0.7, smoke 0.6) via `applySlow` (the stronger wins).
  Smoke & Cloak (SKILL_2, 11 s, 20 mana): a `SmokeCloud` (radius 3, 4 s, slows foes inside), +35% Evasion for 3 s (`cloakTimer`) and
  `sureCrit`: the next hero hit is a guaranteed crit (`heroHit(forceCrit)`, still drawing the crit roll so streams are unchanged).
  Shadow-Step Lunge (DASH, 4.5 s): aims at the nearest foe when standing still, hits every creature within 0.65 of its lane (×1.4),
  then an invulnerable 5-tile dash and +25% Evasion for 2 s (`lungeEvasionTimer`).
- **Evasion**: `GameEngine.evasionChance()` = min(gear/class Evasion, `MAX_EVASION` 30) + skill buffs, capped at `MAX_BUFFED_EVASION` 75;
  still never against bosses or floor hazards.
- **Class bases**: Fang-Dirk now belongs to the Weasel only (the Paladin no longer prefers it); Shadow Hood is shared by Warlock and Weasel.
- **Starter kit** (`StarterKit.newHero`, used by `GameViewModel.createHero`): a Normal iLvl 1 "Apprentice Fang-Dirk" (Fang-Dirk base) and
  "Plum-Dyed Tunic" (Quilted Gambeson), worn from the start; `StarterKit.isStarter` makes their `requiredLevel` 1. Other classes start bare.
- **Night-Weasel's Whisper** (`ItemSet.NIGHT_WEASEL_WHISPER`): Hood (Shadow Hood), Jerkin (Chainmoss Hauberk), Pawboots (Hare-Hide Boots);
  2-piece +8% Evasion +6% crit, 3-piece +15% attack speed +25% damage +8% move speed. `ItemSet.minItemLevel` 15 (`ENDGAME_LEVEL`):
  `rollSetItem` picks from `ItemSet.droppableAt(iLvl)`, so drops below iLvl 15 (and their seeded streams) are unchanged.
- **Sprite**: `raw_sprites/hero_weasel.png` is a hand-inked 2 × 2 sheet on a **#00FF00** page (Idle | Run/Dash over Twin-Dirk Slash |
  Smoke/Hurt). `slice_sprites.py` now handles any key colour (`key_channels`/`spill_of`: the key's bright vs dark channels), despills light
  near-edge pixels on green sheets only (`DESPILL_LIGHT`; magenta output stays byte-identical), and takes per-column `Sprite.poses`, so
  one name can own 4 frames: `sprite_weasel_skirmisher_{idle,action,run,hurt}`. All frames of a sprite register against its idle frame
  and share one downscale factor (`shrink_group`). In Kotlin, `SpritePose` gained RUN / HURT, `SpriteId.hasRunAndHurt` maps them
  (2-frame sprites fall back to action / idle), and `SpriteMotion.runFrames`/`dashing`/`hurt` drive them: walking alternates idle ↔ run,
  dashing holds run, a hit flash or a fresh Smoke & Cloak (`GameEngine.sinceSmoke`) shows the smoke/hurt frame. The cloaked weasel draws
  at 62% alpha. Vector fallback: `drawWeaselSkirmisher`.
- **Hero Select**: replaced in Session 22 (see below).

## Session 22: master-detail hero creation, weasel portrait crop, Weasel trim (`Session21Test`)
- **"Choose Your Hero"** (`TitleScreens.HeroCreationScreen`): three columns by weight: `ClassPickerRow` ×4 (0.36: round `Portrait`
  badge, full class name, "HP • MP/Rage • Armour"), `HeroSpotlight` (0.40: animated sprite keyed per class, name, stat line, blurb,
  then all four skills with a "14 MP · 6 s" / "Attack" / "Dash · 4.5 s" meta line) and `NamePanel` (0.24: field, 🎲 Random, Enter
  Froddom). `compact` = under 760 dp wide or 330 dp tall (smaller type, "🎲 Random"). `FitText` sets a one-line title at the largest
  size that fits, measured with `LocalTextStyle` merged in (Material 3 adds letter spacing: measuring a bare `TextStyle` under-counts
  and the text ellipsizes). Give every small `Text` an explicit `lineHeight`: the M3 default is 24 sp, which pushed the 4th skill
  off the bottom on compact phones. Checked at 2400 × 1080 and 640 × 360 dp for all four classes with nothing clipped.
- **Portrait crop** (`GameScreen.PortraitCrop`): the weasel's head sits ~43 sheet px ahead of its feet anchor, so the shared crop
  (feet 0.47 / 1.5, body 1.42) showed its cape and cut its face off at the right edge. Its own crop (feet 0.09 / 1.62, body 1.52)
  puts the face at about (0.5, 0.42) on the save slots, HUD and Hero Sheet. Other classes are unchanged.
- **Balance**: `SkirmisherTraits.ATTACK_SPEED_PCT` 22, `MOVE_MULTIPLIER` 1.08, `GameEngine.VIPER_CRIT_MULTIPLIER` 1.95 (still above
  the 1.75 default crit).

## Session 24: Kotlin Multiplatform, the Wasm web edition in `docs/`, named loot prompts (`Session24Test`)
- **One codebase, two targets.** `domain/`, `engine/`, `data/` and `ui/` live in `shared/src/commonMain` and compile for Android
  and `wasmJs`. Platform seams: `ui/Platform.kt` (`PlatformHost` via `LocalPlatform`: `exitApp` on Android, `saveTransfer` on the
  web; `expect fun PlatformBackHandler`), `data/SaveStore` (atomic `update(transform)` keeps the legacy-slot migration in one
  write) and `ui/theme` `FontRoles` (`MedievalFont` is `FontRoles.serif`; Android keeps `FontFamily.Serif` / `Default`).
  `GameViewModel(repo: HeroRepository)` is a plain multiplatform `ViewModel`; `MainActivity` builds it with
  `DataStoreSaveStore.repository(context)`. JVM-only calls were swapped for portable ones with identical results
  (`Math.floorMod` → `Long.mod`, `toSortedMap`/`sortedSetOf` → sorted lists, `Math.toDegrees` → `degrees()`, clocks →
  `TimeSource.Monotonic`, the engine seed → `Random.nextLong()`): keep commonMain free of `java.*` and `android.*`.
- **Named loot prompt** (`Interaction.PickUp(drop, more)`, label "Pick up <item name>"; `HudState.interactItem` / `interactAccent`
  (rarity colour) / `interactMore`): `InteractButton` turns into a dark pill with a rarity-coloured rim and name, "+N more" when
  other shown items are in pickup reach (filtered gear is neither named nor counted), 112–300 dp wide, growing leftward on
  Android. NPC prompts keep the gold pill. Orbs, gold and shards are still magnet-collected, so only gear is ever named.
- **Web edition** (`shared/src/webMain` since Session 28): `web/Main.kt` mounts `FroddomApp` in `#froddom` (`ComposeViewport` replaces its
  container's children, so `index.html`'s loading screen, portrait "turn sideways" hint and "needs WasmGC" note sit outside it).
  `web/WebFonts.kt` loads `composeResources/files/fonts/*.ttf` (Android's own Roboto weights, Noto Serif, Noto Sans Symbols 1/2,
  Noto Color Emoji, subset by `tools/make_web_fonts.py` from the emulator's `/system/fonts`; rerun it when new non-ASCII glyphs
  appear in the code; fontTools comes from its py3 wheel on `PYTHONPATH`, no pip here) and preloads them as fallbacks, then
  `PhoneProportions` scales the density so a desktop window shows the phone's 914 × 411 dp proportions (never below 1×).
- **Web saves**: `localStorage["froddom_hero"]` is one JSON object with the DataStore's keys and `SaveCodec` values, so saves move
  between the editions unchanged. Title-screen **Export Saves** downloads `froddom-saves-<date>.json`
  (`{"format":"froddom-saves","version":1,"exported":…,"store":{…}}`); **Import Saves** validates every hero (`SaveCodec.decode`),
  asks for confirmation and replaces all six slots and the stash. Session 23's `froddom_web_v1` saves are a different format and
  are not read. Saves also flush when the tab is hidden (`visibilitychange` / `pagehide` pause the game).
- **Web controls**: `GameViewModel.desktopControls` (from `(pointer: coarse)`, then whatever was last used: a touch → touch HUD, a
  mouse click or key → desktop). Desktop hides the thumbstick and round cluster for `DesktopHotkeyBar` (bottom centre, skills with
  cooldown sweeps and key captions, the context button above it with its E / F key; registered in `hudRects` so world plates avoid
  it). Keys (`web/Main.kt keyFor`, by `KeyboardEvent.code`): WASD / arrows move (8-way), Space / 1 attack (held), 2 / 3 / 4 skills,
  E interact, F pick up, Q flask, T Town Portal, I or C Hero & Bag, K Passive Web, L Quests, J Chronicle, Esc closes a dialog else toggles pause.
  Mouse (`pointerDown/Drag/Up`): click a foe to walk into reach and attack until it falls, an NPC / portal / chest to walk up and use
  it, shown gear to walk over and pick it up, the ground to walk there (hold to steer). An order nobody can reach drops after 6 s.
- **Read-only test hook**: `window.froddom.state()` returns screen, modal, zone, hero, the prompt, nearby foes / NPCs / drops with
  CSS-px screen coordinates and the camera unit. It changes nothing.
- **Preview / verify**: `cd docs && python3 -m http.server 8000`. Session 24 checked it in headless Chromium (playwright-core in a
  scratch dir with the cached `~/.cache/ms-playwright/chromium-1259` binary): Android saves imported byte-for-byte and exported back
  identically, a damaged import refused, creation by keyboard, every drawer hotkey, WASD, click-to-talk / move / attack, a real
  Briar Hollow Rare drop named in the prompt, F pickups, iPhone-landscape touch thumbstick, the portrait hint, zero console errors,
  ~48 fps on software SwiftShader. Bundle: ~16 MB (8.7 MB Skiko + 4.4 MB game Wasm, 0.8 MB fonts, the 44 sprites). Needs WasmGC:
  Chrome / Edge 119+, Firefox 120+, Safari 18.2+.
- **Kotlin 2.3.20 Wasm bug**: compiling the wasmJs klib over its previous output crashed (`ArrayIndexOutOfBoundsException` in
  `WasmIrFileMetadata.fromByteArray`). `shared/build.gradle.kts` deletes the old klib and `build/kotlin/compileKotlinWasmJs` before
  each compile and `gradle.properties` turns Wasm / JS-klib incremental compilation off. Drop both once on Kotlin 2.4+.
- If you change balance numbers, there is nothing to mirror any more: the web runs the same Kotlin.

## Session 25: boss-lair freeze on phone browsers, Off-Hand filter, build label (`Session25Test`)
- **The freeze**: `Camera.follow` clamped its centre with `coerceIn(area.left + halfW, area.right - halfW)`. The camera shows at least
  27 tiles across (`unit = min(w / 27, h / 12.5)`), so any screen wider than 28 / 12.5 = 2.24:1 shows more than a 28-tile
  (`LairLayout.LAIR_W`) boss lair. A phone browser in landscape (URL bar, or an installed PWA above the gesture bar) is
  2.3–2.6:1, so entering Grimfang's Root-Den (the first narrow area) made `coerceIn` throw `IllegalArgumentException` (empty
  range) in the draw phase on every frame. The picture froze while the engine kept running (Grimfang could kill the hero unseen).
  Android at 2400 × 1080 (2.22:1) was just inside the limit; a 21:9 phone would have frozen too. Reproduced in headless Chromium
  at 844 × 340 CSS (DPR 3, touch, `display-mode: standalone` requested) by walking the Briar trail with the touch thumbstick and
  tapping Enter: `Cannot coerce value to an empty range: maximum 148.48 is less than minimum 151.51`.
- **Fix**: `Area.clampView(c, halfW, halfH)` (`engine/World.kt`, pure) centres an axis on the area when the view is wider or taller
  than it (and on a non-finite centre), else clamps as before. `drawWorld` paints the margins beyond a narrow area dark
  (`OutsideArea`) and clips the scene to the area; NPCs and plates from another area are skipped, and name plates are kept inside
  the visible part of the area (the neighbouring lair's "Return Portal" plate used to slide in). The passive-web tooltip's
  `coerceIn` got the same empty-range guard. Verified in Chromium at 844 × 340 (31 tiles across) and 915 × 388 (29.5): all four
  lairs entered by touch, the picture keeps rendering, zero console errors.
- Not involved: the web build has no manifest, service worker, WebAudio or `webglcontextlost` handling (nothing in `docs/` or
  `wasmJsMain`), and the engine-side lair entry (`enterLair`, `teleport`, Thornrat / clone pools) was already exception-free.
- **Off-Hand filter**: `SlotGroup.OFF_HAND` ("Off-Hand", 🛡); `SlotGroup.WEAPONS` (name kept, label "Weapon") is the main hand only.
  The pane shows Weapon and Off-Hand on their own first row (`SlotGroupRows`). `LootFilter.encode` writes the groups under
  `gear:` (was `slots:`); `decode` reads `gear:` literally, and an older `slots:` list through `legacySlots`: Off-Hand follows
  the old Weapons toggle (on in every default save, off only where Weapons was already hidden), so old filters show exactly what
  they did. No slot list at all = everything on. `BagGrid(…, filter, heroClass)` fades (alpha 0.35) bag items the filter would hide
  on the ground, in the Hero & Bag drawer, Bramwell's, the Stash and Garrick's dialogs; they stay selectable.
- **Build label**: `:shared:generateBuildInfo` writes `com.example.froddom.BuildInfo` (`VERSION`, `COMMIT`, `LABEL`) into
  `build/generated/buildinfo/commonMain/kotlin` (a `commonMain` source dir, so both targets get it). `TitleScreen` shows
  `BuildInfo.LABEL` at 10 sp, 60% parchment, top-left under the safe-drawing insets.

## Session 26: 4-frame heroes, three portal tiers, procedural polish (`Session26Test`)
- **Hero sheets** `raw_sprites/hero_{cat_paladin,mole_warlock,bear_guardian}.png` (magenta, 1344 × 756): Idle | Run over Action | Hurt,
  sliced to `sprite_<hero>_{idle,run,action,hurt}` (the bear keeps the name `sprite_teddy_guardian`). `heroes_sheet.png` is retired
  (kept in `raw_sprites/`, no longer in `SHEETS`). These sheets and the two portals are **lossy WebP quality 85 with lossless alpha**
  (`LOSSY_SHEETS`, `save_lossy`, ~8–15 KB a frame vs ~33 KB); every other sprite stays lossless and byte-identical. `DESPILL`
  modes take the magenta cast out of thin paint: `foliage` (arch ferns), `flame` (slash trails), `glow` (the vortex).
- **Portal tiers** (`drawNpc`, `ui/Polish.kt`): (1) `SpriteId.WAYSTONE`, the original monolith, for fast-travel waystones, now in a
  pulsing golden-azure `drawRuneAura`; (2) `STONE_PORTAL` (`sprite_waystone_portal`, 256 px) for the permanent lair portals and their
  antechamber Return Portals: `drawStonePortal`, ground and sparks tinted per lair, grey and barred while sealed; (3) `TOWN_PORTAL`
  (`sprite_town_portal`, 160 px, 1.85 tiles) for temporary ones: the Golden Town Portal and both Rift exits (gold / violet),
  `drawVortexPortal`. `SpriteId.single` = one frame under the bare name. The old vector portals remain the not-yet-loaded
  fallback. The region gates, the crypt door and the stairs keep their own art.
- **Poses**: `heroMotion(g)` builds the hero's `SpriteMotion`. Hurt shows through the hit flash, then up to 0.24 s after losing
  health unless mid-attack; the bear's leap and Cyclone hold the action frame. `SpriteAnimation.strideLean` swings 3–5°, the RUN
  frame hops higher than the standing one, a flinch rocks back 4°; vector creatures lean too.
- **Portrait crops**: `PortraitCrop` has one entry per class (measure the face on the idle frame). `SpriteFigure(fitWidth = true)`
  (Hero Sheet, hero-creation spotlight) centres and fits the whole idle frame, so raised weapons aren't cut off.
- **Polish is stateless and drawing-only** (`engine/Atmosphere.kt` pure maths, `ui/Polish.kt` drawing): `Atmosphere.forEachMote` hashes at
  most one mote per 2.6-tile cell (fireflies and pollen outdoors and in the Root-Den, dust in the Abbey, dust + embers in the
  Coppermill, none on the Highroad or in Rifts); `ScreenShake` reads live effects and crit floats (0.035 tiles on a crit, ≤ 0.13 on
  a boss slam) and moves `cam.center` only inside `drawWorld`; `Enemy.impactAt/impactAngle/impactCrit` (set by `damageEnemy`, not by
  Venom ticks) drive `drawImpact`; `Enemy.sinceAction` drives `drawEnemySwing`; `lootPillarHeight` is Rare 2.9, Relic / Set 4.2 tiles.
- **Gradients**: never build a gradient brush per shape per frame. `drawGlow`, `drawGlowOval`, `shadow` and the pillars reuse one
  brush per colour in a 100-px unit space, placed by a transform. Headless SwiftShader fps is unchanged from v0.25 (~39 town, ~59 wild).
- `window.froddom.state().hero.pose` (web test hook) is the sprite frame on screen.

## Session 27: world-prop sprites, crate cleave, seamless paths, varied layouts (`Session27Test`)
- **Props**: `PROP_SHEETS` in `tools/slice_sprites.py` (grid cells, one scale per sheet, lossy q85, interior magenta keyed) → 19
  single-frame `SpriteId`s, drawn by `ui/PropArt.kt` on `shadow()` contact shadows. A sealed `LAIR_PORTAL` / `LAIR_EXIT` is the empty
  arch. The Rift Stone is lit while `Rifts.unlocked` (a Rift is only open while the hero is inside it). Gems: Haste cyan, Smiting crimson,
  Fortune emerald, spent grey (`SpriteId.shrine`). `Breakable.brokenAt` plays `_burst` for 0.25 s, then the `_broken` heap lies (not solid) and fades (Session 30).
  `sprite_rat_sapper` is worn by the Clockwork Rat-Sapper and Overseer Cogsworth.
- **Abbot flicker**: one failed `_idle.webp` request was swallowed for good, so idle poses drew vector art and action poses the sprite
  (reproduced on v0.26 by aborting that request). `SpriteBank.load` now retries missing frames (7 tries, doubling waits), `frameFor`
  stands in any loaded frame of the same sprite, and `CreatureArt.of(type)` covers every `EnemyType` (a new creature needs `artOf` or
  a look there; the Session 27 dyes are gone, see Session 28). Before anything has loaded, a creature is a soft dark shade.
- **Crate cleave**: `GameEngine.smash(center, radius)` is a full circle reaching `BREAK_REACH` 0.8 past the skill's radius, in line of
  sight. Every basic attack, blast, ward / hex tick, lance, dash and projectile impact uses it. A Void Bolt with no foe in reach
  aims at a crate within `CRATE_AIM_RANGE` 6. Desktop: click a crate (`ClickTarget.Smash`) to walk up and break it.
- **Paths**: `WildPaths` rolls bends between fixed ends and smooths them (Catmull-Rom), for collision and drawing alike. `drawTrail` paints
  each `TrailLayers` layer for all paths before the next. Pebbles and tufts (`drawPathTrim`) are laid once per layout and drawn in
  batched `drawPoints` (one call each cost 20 fps on SwiftShader).
- **`WildLayout`** (`World.layout`, rolled by `redress` / `redressZone` on its own stream): paths, fen-hedge gap, groves and glades
  (`forest`) and `homes` (one per `spawns` entry: camps within `CAMP_REACH` move together; bosses, Wardens and Vesper never move). Use
  `World.spawnHome(i)`, not `spawns[i].pos`. `ZoneDressing.LAYOUT_ZONES` adds the Abbey Causeway (clusters, crates, camps; no chests).
  Nothing inside `WildPaths.HOME_X/HOME_Y` (in view from the square) changes.
- **Every trip**: areas walked (`GameEngine.trodden`) are re-laid once the hero is back in the square (`freshenWilds` / `relay`). Progress
  stays: the slain stay slain, wounds stay, the same number of chests, shrines and crates stay used, floor loot stays. Reset Region and
  campfire rests re-roll everything. `assertReachable` (`Reachability.kt`) flood-fills 24 seeds to each Warden, lair door and gate.
- `window.froddom.state()` also lists `crates`.

## Session 28: woods, village and creature sprites, the iPhone boot fix, a JS fallback build (`Session28Test`)
- **Slicer**: `CREATURE_PAIRS` sheets (two one-pose creatures side by side, facing left on the page, 160 px) go through `SHEETS` with
  `poses=("idle",)`; trees, buildings, anvil and furnace through `PROP_SHEETS` with a per-cell `Prop.limit` (each cell scaled by itself).
  `Prop.smoke` clears painted chimney smoke (the renderer puffs its own), `Prop.ground` takes the pink out of the painted turf,
  `Sprite.fade_top` softens smoke the page cuts off, and the `"rim"` despill only touches plain page pink (lavender and berries stay).
- **Creatures**: `CreatureArt.looks` maps each of the 16 arts to its own `SpriteId` (no dyes; Wardens and Causeway creatures still borrow
  via `artOf`). Champion Brass Automata (Magic or Named Rare) are the **Smelter Golem** (`CreatureArt.of(enemy)`; there is no separate
  `EnemyType`, stats are unchanged). `CreatureLook.hover` floats the Owl-Magus above its shadow.
- **Woods and village** (`ui/VillageArt.kt`; the vector trees, cottages, stall, forge and well are deleted): `treeHeight` from the trunk
  radius, `treeSprite` (variant 2 = golden oak), half of them mirrored, a slight sway. Buildings fade like canopies when the hero is behind them.
- **Town layout** (`engine/World.kt`): the fire keeps the plaza's centre, so the `well` stands on the plaza just west of it (10.7, 19.8).
  `garrick` (16.3, 22.9), `anvil` (17.3, 23.5) at his right hand (sparks in time with `strikeCycle`), `forge` = the furnace (19.7, 24.7),
  `smithy` (18.7, 23.0) behind them, clear of the east street. New `ObstacleKind.SMITHY` / `ANVIL`.
- **iPhone blank screen**: not reproduced on a device. v0.27 in WebKit 27 (Playwright) boots normally, but it removed its loader when
  `main()` returned, and then stayed blank for good if (a) the **Cache API** never answered (Compose reads fonts through it and the first
  frame waits for them), (b) the WebGL context was refused or lost, (c) the first frame threw. Fixes, all in `webMain/resources/index.html`
  (`window.froddomBoot`, ES5 on purpose): `window.caches` is hidden from Compose; the loader goes on `froddomBoot.ready()`, called by
  `Main.kt` after three frames of the real app; a lost context reloads the page (saves flush on `pagehide`); coarse-pointer devices cap the
  canvas at `MAX_PIXELS` 3.2 M by overriding `devicePixelRatio`; the canvas sits inside the notch insets.
- **Two web builds**: `froddom.js` (Wasm) and `froddom-js.js` (Kotlin/JS, +4.4 MB; both load the same hashed Skiko `.wasm`, so plain
  WebAssembly is still needed: Lockdown Mode cannot run it). The JS one starts when WasmGC is missing, when the Wasm one fails before
  `ready()` (remembered per build in `localStorage.froddom_wasm_failed`), or when the page was killed while starting
  (`froddom_starting` left behind). `?edition=js` / `?edition=wasm` force one. If both fail, `#failed` shows advice and the exact error.
  Until `ready()`, `console.error` counts as a failure too (Kotlin reports crashed coroutines only there). Saves are shared.
- **Interop**: `webMain` code must compile for both targets: `js("...")` bodies only, `kotlinx.browser`, no `kotlin.js.JsAny`-only tricks.
- `window.froddom.state()` foes also give `art` and `champion`; `froddomBoot.edition` tells which build runs.

## Session 29: wilderness regions, fog-of-war automap, pacing guardrail (`Session29Test`, `WildernessTest`, `RegionLevelPacingTest`)
- **Maps** (`engine/Wilderness.kt`): `WildernessGen.woodland` (Briar: 5 × 6 cells, smooth trails through open woods) and `courtyards`
  (Abbey / Foundry / Highroad: 4 × 6 cells carved into the tile grid; `organic` rounds the Highroad's). A self-avoiding walk is the main
  road (`RegionMap.spine`): ENTRANCE → … → WAYSTONE (45% along) → … → WARDEN → GLADE → LAIR; side glades, loops and three optional dead ends
  (SHRINE, EVENT, CELLAR) hang off it. Reachable by construction and flood-filled in `WildernessTest` for many seeds.
- **Two seeds**: `World(seed, layoutSeed)`. `seed` picks the regions' maps and is `HeroState.mapSeed` (from the hero's name and class, never
  changes), so automaps stay true; `layoutSeed` / `redress` re-roll camps, woods, crates and chests as before. **If the generator starts
  drawing different maps, bump `Exploration.MAPS`** so saved automaps are dropped rather than wrong.
- **World**: `WORLD_H` 144, `BRIAR_WIDTH` 128, crypt 132, Den 236, Sanctum 266, Foundry 296, Highroad 400, Works 504, Court 534, Causeway 566,
  cellars 626, Rifts 660. `World.paths`, `roadAt(ix, iy)` (2 main road / 1 side trail / 0), `inGlade`, `regionMap(zone)`.
- **Waystone sanctuaries** (`Wayside`, `World.waysides`): each region's stone stands in a round stone-paved alcove of radius 1.9 *beside* the
  main road, never on it (3.5 tiles off Briar's trail, 4.9 off a courtyard road's middle; north of the road if it can be), with a paved step
  to the road's edge (`WorldRenderer.drawWayside`). `ATTUNE_RADIUS` is 5.4 so passing on the road attunes it. Nothing may stand on the paving.
- **Mini-events** (`WildEvent`, one per region): a Cursed Blight Totem or a Gilded Ambush Chest. Interacting springs a wave from its own pool
  (`Enemy.ambusher`, led by a champion); clearing it opens a cache with a Rare+. Running off resets it, but the slain stay slain.
- **Side cellars** (`Cellar`, four `Zone.*_CELLAR`): a 30 × 36 pocket behind `sprite_crypt_entrance` with a champion pack and a chest that always
  holds gear. Reset with their region; not kept on the automap.
- **Waystone.BRIAR_CROSSING** ("Briar Hollow", appended; second in `MENU_ORDER`).
- **Fog and automap** (`engine/Automap.kt` `Fog`: 2-tile cells, sight 10; `domain/Exploration.kt`, saved as `explored=1;BRIAR:<base64url bits>;…`).
  `ui/Automap.kt`: `AutomapPicture` is one bitmap per area, a pixel a tile; only `Fog.fresh` cells are ever painted, half-alpha on the fog's
  edge. `Minimap` (46 tiles across) sits under the top-right buttons and registers in `hudRects`; `AutomapOverlay` takes no touches, so play goes
  on beneath it. Landmarks show only once seen. Keys `M` / `Tab`; Esc / back closes it. **Nothing a ViewModel owns may build a Compose `Paint` /
  `Path` eagerly**: in the Kotlin/JS build the ViewModel exists before Skiko has loaded (it crashed at boot; the paint is lazy).
- **Culling**: obstacles live in an `ObstacleGrid` (4-tile buckets) used by collisions and drawing; creatures beyond `SLEEP_RANGE` 42 sleep.
  Frame rate equals v0.28 (60 fps on the emulator, ~60 in the wilds on headless SwiftShader).
- **Pacing** (Session 30 changed the counts and XP, see there): 1.15–1.25× v0.28's creatures. Simulated arrival levels at the boss lairs (16 maps), main road / full clear: Den (boss 6) 4.0 / 5.0,
  Sanctum (13) 9.0 / 11.0, Works (16) 12.3 / 15.1, Court (21) 16.9 / 20.0. v0.28's full clear gave 5.0 / 10.1 / 14.3 / 19.0.
  Rerun `RegionLevelPacingTest` after any change to XP, spawns or the generator.
- `window.froddom.state().map`: `open`, `explored`, `cells`, `landmarks` (with `seen`) and the main `road`.

## Session 30: two-way Town Portal, thickets, winding trails, more packs, one Act (`Session30Test`)
- **Town Portal** (`GameEngine.openTownPortal`, `takeFieldPortal`, `takeReturnPortal`; `World.setHeroPortal`): free, cast in any wild region, cellar
  or unsealed lair (`townPortalBlocker`: not in town, a Rift, or a sealed arena). Field end `NpcKind.FIELD_PORTAL`, town end
  `RETURN_PORTAL` at `World.returnPortalSpot` (16.7, 18.2), blue `drawVortexPortal`. `World.returnPortalTo` is the hero's exact `pos` on stepping
  in; a slain boss's Golden Town Portal sets it too. Both ends stay open after use. They close on any Reset Region, a campfire rest, a
  new portal elsewhere, or when the boss of the arena it leads into is alive again (`updateHeroPortal`). Not saved. Portals arrive at
  `returnPortalArrival`, out of the campfire's reach (its Rest prompt would close the portal). The region it leads to is not
  re-laid by `freshenWilds` meanwhile. Waystones, the Causeway road and Rift exits leave no Return Portal.
- **Thickets** (`World.inThicket` / `deepThicket` / `thicketWoods`): a per-hero tile mask of the overworld, open only near paths, glades, the town and the
  crypt door, flood-filled so no open pocket is unreachable. `isSolidTile`, `lineOfSight` and `resolve` now apply in the overworld too.
  The other regions' voids were always solid rock / hedge.
- **Trails** (`WildPaths.meander`, `WildernessGen.trails` / `carve`): midpoint displacement, then Catmull-Rom; the main road is one curve. `WildPaths.width(p)`
  (0.72–1.28) is the only source of width for collision, paint (`ribbon`) and automap. `Exploration.MAPS` is 2, so v0.29 automaps restart.
- **Packs**: 22 / 32 / 31 / 43 camps (were 16 / 24 / 23 / 32), appended at the end of the spawns: `patrol`s walk their trail (`World.beatOf`, `PATROL_*`), `guard`s
  take the glades left empty. `CombatEngine.WILD_PACK_XP` 0.82 via `GameEngine.packXp` (four wild regions' common creatures only). Arrival
  levels, main road / full clear: Den 4.0 / 5.0, Sanctum 9.0 / 11.0, Works 12.6 / 15.1, Court 17.1 / 20.0.
- **Act framing**: `StoryAct` keeps its enum names (saved), but each is now a Quest of `StoryAct.MARCH`: `numeral` "Quest II", `heading`, `shortHeading`
  (title slots), `fullHeading` (Elder, Hero Sheet), `bannerTitle` / `bannerLine`; `Waystone.quest(w)`. Older sections say "Act II–IV" for Quests II–IV.
- **Props**: `World.leadsWest(npc)` mirrors `drawExitStairs`. `Breakable.heapAlpha(time)`: 0.25 s burst, 2 s heap, 0.5 s fade.
- **Space and focus** (web): a clicked HUD button kept the focus, so Space pressed it again and opened the Pack. `listenKeys` now stops game keys
  (`stopPropagation`) before Compose sees them, and HUD buttons and the minimap use `focusProperties { canFocus = false }`. Give any new HUD `clickable` the latter.

## Session 31: Oakhaven's timber palisade, gatehouses, tree clearance (`Session31Test`)
- **`engine/Palisade.kt`** (`World.palisade`) lays out everything: `PalisadePiece`s (`PalisadePart` ROW / COLUMN / TOWER / GATE_N / GATE_E with their
  drawn extents in tiles, which must match the sprites: tested) and the `walls` that stop bodies (footings 0.6 thick, tower feet, the main gate's pier).
  Each piece is its own y-sorted body (`drawPalisadePiece` in `VillageArt.kt`); one that hides the hero fades. The vector fence and arch are gone.
- **Gates**: the North Gate's arch is 1.44 tiles wide at x 12.5. The east gatehouse is edge-on and stands *on* the wall's line (x 21): the street
  passes under its roof through the opening y 18.3–21.1, the wall's north part ends behind the roof, and the south part's first section lies over
  the stub painted on the sprite, so there is no gap. `World.gateTop` / `gateBottom` / `northGateLeft` / `northGateRight` no longer exist.
- **Tree clearance**: `Palisade.crowdedBy(obstacle)` compares the whole crown (`Obstacle.drawn()`, `treeHeight()`, now in the engine) with the town and every
  piece plus `BUFFER` 0.6. The edge trees, the home woods and `thicketWoods` all ask it; the thicket mask is open grass round the walls.
  The generator's maps did not change (`Exploration.MAPS` stays 2).
- **Sprites**: `town_palisade.png` (h 160, v 160, tower 176 px) and `town_gates.png` (`sprite_palisade_gate_n` / `_e`, 224 px); the angled gatehouse in
  `town_palisade.png` is not cut. `Prop.box` gives a cell its own rectangle when art crosses the sheet's middle. Use the `"wood"` despill: `"rim"` leaves pink between stakes.

## Session 32: pillars & braziers, honest waystone steps, sound, haptics, shake, callouts (`Session32Test`)
- **Props**: `raw_sprites/pillars_and_braziers.png` → `sprite_pillar_{abbey,ruined,foundry}`, `sprite_brazier` (`Prop.fire` warms the flames' share of a cell).
  `pillarSprite(o)` (`PropArt.kt`) picks by kind and a position hash: BRASS_PILLAR = foundry, PILLAR ⅓ and BROKEN_COLUMN ⅔ ruined. Also re-mapped: ROCK and
  COG_HEAP → rubble (rust tint), FURNACE → the smithy's, THORNS / HEDGE → dark berry bushes, the Highroad gate → the sluice-gate between two columns, Blight Totem →
  tinted Rift Stone, looted chest → the open stash chest in grey. `ObstacleKind.TENT` is gone. Still drawn in code: terrain tiles (the Highroad's hedge walls became sprites in Session 33),
  slag pools, lair barriers, effects, and the not-yet-loaded stand-ins for NPCs.
- **Braziers**: `World.torches` are still wall tiles; the brazier stands at `brazierFeet(t)`, y-sorted, not solid, never within 1.9 tiles of a fixed NPC. Town lantern
  posts (`ObstacleKind.LANTERN`) are braziers too. Rifts generate neither pillars nor torches.
- **Waystone steps** (`World.waysideSteps`): null in the Abbey and Foundry (paved wall to wall: a round dais with a closed, mossy kerb); on the Highroad too since Session 36; in Briar Hollow
  the end point on the nearest main road, at most `Wayside.MAX_STEP` past the kerb.
- **Labels**: `StoryAct.shortHeading` is gone; `automapTitle(zone)`; the drawer says "Quest II · …". `noStringOnScreenCallsARegionAnAct` scans the sources for "Act I–IV".
- **Sound**: the engine queues `SoundCue`s in `GameEngine.cues` (at most one of each; drained by `GameViewModel.onFrame`), `audio/SoundEngine` mutes, rate-limits and varies
  pitch, `audio/SfxSynth` renders every cue (pure, seeded, 22 050 Hz). `expect class PlatformSoundOutput`: Android SoundPool over WAVs in `cacheDir/sfx` + Vibrator
  (`SoundCue.haptic`); web (one actual in `webMain` for both builds) WebAudio, whose AudioContext is created only inside a real user gesture and never while muted. The default
  `SoundEngine()` is silent (tests). New sound = a `SoundCue` + a branch in `SfxSynth.render` + a `cue(...)` call.
- **Settings** (`domain/GameSettings`, store key `settings` = `sfx:on,shake:on,vol:80`): per device, not per hero, not in Export Saves. Pause menu switches and the HUD's speaker
  button under the purse. Haptics follow the Sound switch.
- **Shake** (`ScreenShake.current(enabled, …)`): kicks along the blow (`FloatingText.angle`), away from a slam, up on a level-up; ≤ `MAX_TILES` 0.16; exactly `Vec2.ZERO` when off.
- **Callouts**: `FloatingText` owns its arc, fade and pop (`pos` / `alpha` / `scale`, from `origin` and `age`). Lanes: CRIT! above the damage number, +XP below it, LEVEL UP!
  over the hero. CRIT! and DODGE are throttled (`CALLOUT_GAP`).
- `window.froddom.state()` also gives `settings`, `audio` (context, started, last), `floats` and `shakeOffset`.

## Session 33: hedgerows on the King's Highroad, Sound Volume (`Session33Test`)
- **Sprites**: `raw_sprites/highroad_hedges.png` and `highroad_hedges_angled.png` → `sprite_hedge_{h,v,diag_a,diag_b}` (160 px) and `sprite_hedge_{bush,blight,post,post_angled}`
  (144 px). Both slanting pieces rise to the right on the sheet; the renderer mirrors them. The cells need `Prop.box` (art crosses the sheet's middle line).
- **`engine/Hedgerow.kt`** (`World.hedgerows`, lazy, drawing only: the tiles alone stop bodies). `Hedgerows` traces the outline of the floor in the Highroad and Vane's Court,
  straightens it (Douglas–Peucker, `TOLERANCE` 0.66; `runs` have the floor on their right) and plants each `Run` by slope: ROW (level), SLANT_A / B, COLUMN (upright).
  Corners get a BUSH; hedges that jut out beside the main road, the exit stairs, Vane's door or in his Court end in a POST / POST_SLANT. `bushAt` makes half of the bushes BLIGHT near the Warden,
  event and lair sites (`nearCorruption`), one in ten elsewhere. `HedgePiece.sort`, not its feet, is its row: a hedge with open ground in front sorts behind all who stand there.
  `deep` pieces are shaded bushes in the thicket behind.
- **Ground**: `drawGround` fills everything outside the straightened outline with dark litter as one even-odd path (no per-tile circles); tile corners beyond it are grass.
- **Clumps**: `ObstacleKind.HEDGE` / `THORNS` → `drawHedgeClump` (bush or briar by `World.blighted(o)`); HEDGE also grows in Briar Hollow's clearings, and two in five `BUSH`es are the flowering one.
- **Sound Volume**: `GameSettings.soundVolume` (0..1, default 0.8; set it with `withVolume`, which clamps and rounds to whole percent), `effectiveGain` (0 while muted), `audible`. `SoundEngine.apply(settings)`;
  `gain` scales the volume handed to `SoundOutput.play`, so SoundPool and WebAudio's GainNode both follow it. The slider applies while dragged and saves on release
  (`vm.setSoundVolume(v, done)`). The HUD speaker is `vm.toggleMute()`: it keeps the level, and a level of zero comes back at 80%. Haptics follow the Sound switch, not the volume.

## Session 34: bespoke Wing Wardens, the elite ring (`Session34Test`)
- **Sprites**: `raw_sprites/wing_wardens.png` (2 × 2) → `sprite_warden_{briar,abbey,foundry,highroad}` (176 px, quality 85) through `PROP_SHEETS`, since each cell is its own
  one-pose character. New `Prop` fields: `flip` (the raven and the badger face left on the sheet; `feet_x` is measured after the flip), `halo_box` (the censer's pink halo → warm light) and
  `steam_box` (the chimney's steam loses its pink).
- **Who wears them** (`CreatureArt`): `looks` is asked for the type itself before its kin (`EnemyType.art`). Thornhide, Graveknell, Cogsworth and Briarmaw have one each and Gatekeeper Vesper wears the
  Abbey's, a size smaller (×1.2, Wardens ×1.35). `CreatureArt.of(enemy)` also gives a Named Rare of the Causeway or of a Rift the Warden of its creatures' region (`wardenOf(zone)`; Causeway → Briar's). In the four
  quest regions Named Rares keep their own art, so there only the key-bearer looks like a Warden. **Never change `artOf` for a look**: `EnemyType.art` also decides attacks and token-quest credit.
- **Elite ring**: `Enemy.isElite` (rank RARE, not a boss or a summon) → `drawEliteRing` (`Polish.kt`): crimson light and rim, a fine gold inner ring, four circling glints. It replaces the Wardens' red disc and
  the Named Rares' gold oval; Magic packs keep the blue one. The Seal Key glyph hangs to the right of the health bar, which used to cover it.
- **Causeway floor**: the Session 33 hedge litter is one path over the whole screen, drawn if any visible tile was hedge ground. At the Causeway's west end the view's edge column lies in Vane's Court, so it
  buried the floor. `World.isHedgeGround(ix, iy, view)` only counts tiles of the area in view. Regions are 0 tiles apart: any per-tile check near an edge must compare areas.
- `window.froddom.state()` foes also give `elite`.

## Session 35: Woodland Wanderers, Rare Bases, the Bestiary (`Session35Test`)
- **Wanderers** (`engine/Wanderers.kt`, `EnemyType.isWanderer`): Gilded Niffler-Mole (Briar, Lv 5), Lunar Silkmoth (Abbey, 11, ranged, hovers), Clockwork Relic-Scarab (Foundry, 15), Ancient Moss-Stag
  Beetle (Highroad, 19). A pool of four at the end of `GameEngine.enemies` (`pooled`, so respawns, champion rolls and `RegionLevelPacingTest` never see them). `rollWanderer` gives each a `Wanderers.CHANCE` 5%
  on engine start, a campfire rest and its region's Reset Region, all on `wandererRandom` (`seed * 113 + 61`), so other streams are unchanged. A trip to town (`relay`) does not roll again: it only moves a living
  one to another glade, wounds kept. Deaths send it home; a slain one stays slain. `Wanderers.spot` picks a side glade (a `GLADE` site off the `spine`) and open ground away from the camps. Tests
  force or forbid them with `GameEngine(wandererChance = 1f / 0f)`.
- **Rare Bases** (`LootGenerator.WANDERER_BASES`, kept out of `BASES` so `roll`, `rollBase` and the shop cannot pick one; made only by `rollWandererBase`; `Item.isRareBase`): 40% from the matching Wanderer, Magic or (40%)
  Rare, iLvl = its level + 2, fixed implicits. Gilded Dowsing Satchel (off-hand), Moon-Silk Cowl (head), Filigree Chrono-Bracers (**ring slot**: there is no glove slot), Amber-Root Carapace (chest). Rares keep the base in
  their name. The Loot Filter always shows them.
- **Five stats appended** to `Stats` / `StatKind` (24 saved values; older saves read 0): `magicFindPct` (`magicFind()`), `pickupRadiusPct` (pickup reach and magnet), `shrineDurationPct` (`blessingSeconds()`), `lifeRegen` (`regen`, never
  pauses), `armourPct` (applied to total armour in `Progression.stats`). The mechanics existed; gear could not give them before.
- **Look**: `StarTeal` (`Polish.kt`), `drawStarlightRing`, `drawRareBaseSparkles`, `drawRareBaseTag`; teal plate, bars, toasts (`GameEvent.Starlight`) and tile frames.
- **Bestiary** (`engine/Bestiary.kt`, `ui/BestiaryViews.kt`, `DrawerTab.BESTIARY`, key `N`): 28 pages. Nothing new is saved: kills come from `QuestLedger.allKills` = `creatureKills` + `riftKills` (`F:` in `tally=`, Bestiary only, no quest credit), and
  old saves' boss flags and Seal Keys count as one kill. A new `EnemyType` needs a page (tested) unless it is a summon.
- **Slicer**: `Prop.haze` clears paint fainter than that alpha and every loose speck (the moth's painted glow).
- `window.froddom.state()` also gives `wanderers` (everywhere, with world x / y) and `rareBase` on drops.

## Session 36: HUD polish, the Highroad's closed dais, elite tags (`Session36Test`)
- **Minimap** (`ui/Automap.kt`): drawn at `MINIMAP_ALPHA` 0.68 over an opaque shroud. The `−` button in its corner folds it to a `Map` tab (`GameSettings.minimap`, `vm.toggleMinimap`), saved with
  the device's settings as `map:off` (nothing is written while it is open). `M` / `Tab` still open the big automap while it is folded.
- **Top bar**: one Row on every width (compact phones only get smaller panels): hero panel, tracker in a `weight(1f)` slot, purse and buttons. The quest line is measured first, so when room is short the
  region's name ellipsizes; a Rift's title and modifiers share the slot.
- **Waystone steps**: `World.waysideSteps` is now only ever non-null in Briar Hollow.
- **Elite tags**: name plates that would touch a HUD panel are skipped, which left Briarmaw (the longest name) without one. An elite's plate and health bar now move together by `HudClearance.shift` (the smallest
  move that is clear of every panel and inside the view). `Enemy.showsNameTag` and `isElite` hold for Wardens and Vesper whatever their rank. Magic packs, Wanderers and NPCs keep the old rule.

## Session 37: Shadow-Step stays on this side of the wall (`Session37Test`)
- `GameEngine.stepDestination` (Vane, in his Court or as a Rift Guardian) only takes a spot that is in the hero's line of sight and `World.walkable` (tile flood fill) from where he stands; with
  none in 40 tries he reappears in place. Generated Rifts are fully connected, so the flood fill alone would not stop a blink into the next passage: keep the sight check. Any new creature teleport needs both.

## Session 38: Unique powers, the Orb of Unmaking, the two-row orb pouch (`Session38Test`)
- **"Unique" = the Relic rarity** (enum name, saves and labels still say Relic). `domain/UniquePower.kt`: `RelicLegend` is the old list of eight Relic names, now each with a
  `power`, a `minItemLevel` and the `slots` it is made for (Marmalade's Last Stand fits every slot from iLvl 1, so a Relic roll never comes up empty); the parody Relics have the same two
  fields and the Sun-Seed Crown holds +1 flask. `Item.power` goes by the item's **name**, so old Relics gained theirs; `requiredLevel` is never below `uniqueMinLevel − 1`.
- **Powers** (`HeroState.powers`, cached as `GameEngine.powers`, a set: the same power twice counts once): Attacks Pierce (iLvl 17+; Fan knives pierce, every hero projectile hits +20% per foe passed, up to
  +60%, since Void Bolts and crescents always pierced; basic melee swings ×1.3 reach and arc), +1 Max Flask Charge, Passive Flask Recharge (8 s of fighting, `updateFlask`), Twin Volley (every 3rd basic attack: a second
  Void Bolt, or a `SHOCKWAVE`), Ember-Step (`EmberTrail` behind any movement skill), Wind-Stride (`windTimer`). New power = an enum entry, a legend that carries it and a `has(...)` check.
- **Flask**: capacity is `HeroState.maxFlask`; pass it to `Flask.onKill` / `refill` / `isFull`. `setHero` spills a charge over capacity. `ActionButton(pips = …)` draws the charges.
- **Odds**: the rarity die has 4000 sides, so three in four former Relics are Rares and every other seeded roll is unchanged. Rift Guardian bonus Uniques × `GUARDIAN_UNIQUE_SCALE` 0.25.
  Quest, Hunt and Crown Relics are still guaranteed.
- **Orb of Unmaking** (`CraftOrb.UNMAKING`, ◆40, heavy craft): Magic and Rare only. `dropWeight` 0: `dropUnmaking` rolls it on its own stream for Magic champions 3%, Named Rares 10%, chests and caches 8%, bosses 25%,
  Rift Guardians 35% (+25% Empowered). There are **seven** orbs, so `OrbPouchGrid` (Orb Bench and Pack) is 4 + 3.
- **Shadow Clones**: `GameEngine.cloneSpot` wants open floor in Vane's sight and walkable from him, in the hero's sight too if there is any.
- `window.froddom.state().hero` also gives `flask` ([charges, capacity]) and `powers`.

## Session 39: sound polish, Vane's three phases, timed traps, richer cellars, the iLvl 25 ceiling, Rift Bases (`Session39Test`)
- **Sound** (`audio/SfxSynth`): `HIT` is a 0.16 s damped thump (two falling low tones and dark noise, no ring). New `SoundCue.WAYSTONE` (appended): an airy E5 → B5
  pluck with a soft shimmer, played on attuning and on waystone travel (`teleport(to, sound)`); shrines keep `SHRINE`.
- **Where**: the paste placed Vane "in the Abbey Causeway"; he lives in the Inquisitor's Court (Highroad). The fight is in the Court, the mandatory gauntlet is on the
  Causeway's east bridge (the only way to Gatekeeper Vesper and the postern), and a second gauntlet guards the Court's antechamber, so the approach to Vane is trapped too.
- **Vane** (`GameEngine.updateVane`, `vanePhase(v)`; Enemy fields `wardUp`, `acolytesCalled`, `phaseSeen`, `mirrorsCalled`, `circleTimer`, `waveTimer`, `hasteMul`, all
  cleared by `reset()`). A pool of `COURT_POOL` 5 minions follows the clone pool (`courtStart`; `riftStart` moved after it): 3 `INQUISITOR_ACOLYTE` + 2 `VANE_MIRROR`
  (appended `EnemyType`s, speed 0, ranged, art borrowed from the Owl-Magus / Vane; `separateEnemies` never pushes speed-0 bodies; no Bestiary page, like the clones).
  1. Phase 1 (≥ 65% or warded): the seal calls the Acolytes (`callAcolytes`, `ACOLYTE_SPOTS`). While `wardUp`, hits on him are ×`WARD_DAMAGE_TAKEN` 0.5 and he is held at
     65% (`damageEnemy`). The last Acolyte's death `shatterWard`s: stun `WARD_STUN` 2.5 s, toast. Shadow-Steps as before.
  2. Phase 2 (65–30%): `castJudgmentCircles` (`CIRCLES` 4, the first under the hero, radius 2.1, `CIRCLE_FUSE` 1.5 s glow then one eruption at 0.55 × the Judgement slam,
     `HazardKind.JUDGMENT_CIRCLE`) every 4.6 s, and `castVoidWave` every `WAVE_INTERVAL` 7.5 s (first after 3.5 s, never two at once): `engine/VoidWave` (a wall-to-wall
     lantern line from a random side, 1.1 s fuse, 4.2 tiles/s, two 2.6-wide safe gaps; `VoidWave.sweeps` tests the band swept each frame), `HazardKind.VOID_WAVE`.
  3. Phase 3 (< 30%): `hasteMul` ×1.35, no more Shadow-Steps, circles every 6.5 s, and `summonMirrors`: two stationary Mirror Projections by the west and east walls
     that fire 3-bolt fans of slow SHADOW bolts (3.6 tiles/s), staggered so they criss-cross.
  - **Rift Guardian Vane**: no Acolytes or ward and no waves; Shadow-Step, 3 circles every 6 s (first after 3 s), and his two Mirrors below 50% (`mirrorSpot`: open floor in
    the hero's sight, walkable from Vane). The Session 13 threshold Shadow Clones are retired (`summonClones` / `cloneSpot` remain). `dismissVaneSummons()` clears all three kinds.
  - The boss bar reads "High Inquisitor Vane · Warded" / "· Phase N" (`GameViewModel`).
- **Traps** (`engine/Traps.kt`: `FloorTrap(kind, box, offset, level, nozzle)`, `TrapPhase` SAFE / WARNING / ACTIVE, `beatIndex`): spike grates 2.0 s safe → 0.7 s tremor →
  1.3 s up (one strike per beat of 0.16 × `referenceHeroHp(level)`, then ×`SPIKE_SLOW` 0.55 move speed for 1.1 s; a dash's invulnerability dodges both); fire jets 2.0 s idle
  → 0.8 s amber charge → 1.2 s flame (0.07 × reference HP every 0.3 s). `GameEngine.updateTraps` runs after the hazards; traps hurt only the hero, never in Rifts.
  `World.traps` / `trapsIn(zone)`: `Traps.causewayGauntlet` (spikes, fire, spikes, fire across the east bridge, Causeway level 6), `courtGauntlet` (spikes + fire across the
  Court's antechamber, Vane's level) and `cellarGauntlet` for Trial cellars. Drawn by `ui/TrapArt.kt` (iron grates and steel spikes, scorched lanes with sparks and
  `drawFlame`, braziers from the Session 32 sprite as y-sorted bodies via `trapBodies`), plus the circles, waves, the ward bubble and the Acolytes' channel beams. No new PNGs.
- **Side cellars** (`Cellar`): rooms grew from 306 to 414 floor tiles (`floorTiles`, `OLD_FLOOR_TILES`) in the same 30 × 36 box, the vault at the back (north) behind the
  `gauntlet` passage. Cellar zones are their region's band +2 (`cellarBand`, `Cellar.LEVEL_BONUS`; `Enemy.levelBonus` / `inCellar` lift level, HP and damage). A second champion
  pack (`EliteSlot.pack` 1 → `champions2`) is appended after the old elite slots (36 in all). Each cellar is a **Trial Gauntlet** with `Traps.TRIAL_CHANCE` 0.35 on its own
  `trialRandom` (`seed * 139 + 47`; `GameEngine(trialChance = …)` forces it in tests), rolled with the layout and on its region's reset: three trap rows across the back
  passage guard the vault. Loot: cellar creatures ×`CELLAR_DROP_SCALE` 2.0 gear / orb / Set odds and +`CELLAR_MAGIC_FIND` 25, items at +2 iLvl; the vault chest adds a
  hoard (`dropCellarHoard`: a Rare+, 1–2 orbs, shards; a Trial adds a second Rare+ and an orb). Cellar kills give ×`CELLAR_XP` 0.5 XP, so a full clear still arrives where
  v0.38 did (`RegionLevelPacingTest`: Works 15.1, Court 20.0).
- **Main path**: common creatures outside cellars and Rifts drop gear, orbs and Sets at ×`MAIN_PATH_DROP_SCALE` 0.65 (`GameEngine.dropScale(e)`); champions, bosses, chests
  and Rifts are unchanged.
- **iLvl ceiling**: `LootGenerator.MAX_ITEM_LEVEL` 25 is the one constant (`capped()` in every roll; `Rifts.MAX_ITEM_LEVEL` and `GameEngine.MAX_LOOT_LEVEL` read it).
  `Rifts.itemLevel(t)` = 20 + (t − 1) × 5 / 4: T1 20 … T5+ 25.
- **Rift Bases** (`LootGenerator.RIFT_BASES`, `ItemBase.rift`, `Item.isRiftBase`; kept out of `BASES`, so `roll`, `rollBase` and the shop never make one): Opaline Signet (ring:
  +14% damage, +10% magic find), Crown-Guard Greathelm (head: +22% armour, +35 Max HP), Phantom-Weave Cloak (chest: +14% evasion, +12% move speed), always iLvl 25, Magic
  or (40%) Rare. Only from Tier 5+ Rifts (`RIFT_BASE_TIER`): a Guardian at `riftBaseChance` 30% (+15% Empowered), a Rift Named Rare at 5%, on `riftBaseRandom`
  (`seed * 151 + 19`). Violet `RiftViolet` pillar, "✦ RIFT BASE" plate and tile, tooltip "Found only in Shattered Crown Rifts · Tier 5+", violet pickup toast. The Loot
  Filter always shows them.
- `window.froddom.state()` also gives `traps` (near the hero, with `phase`), `trials`, `vane` (phase, ward, acolytes, mirrors), `hazards` and `riftBase` on drops.

## Session 40: hand-inked ground hazards, creature labels, grounded foley (`Session40Test`)
- **Sprites**: `raw_sprites/hazard_pools.png` (2 × 2, `PROP_SHEETS["hazard_pools"]`, 160 px, quality 85) → `sprite_pool_molten` (`despill="rim"`, `fire=0.3`
  for its embers), `sprite_grate_ember`, `sprite_pool_blight`, `sprite_pool_void` (`"violet"`, so its runes stay violet). They are seen from above: `feet_y` is the
  middle of the footprint. `SpriteId.POOL_MOLTEN` / `GRATE_EMBER` / `POOL_BLIGHT` / `POOL_VOID` are drawn by `ui/HazardArt.drawDecal`, **sized by width** (their
  `heightTiles` is unused), never by `drawSprite`.
- **Mapping** (`HazardArt.of(HazardKind)` / `of(TrapKind)`, tested): SLAG_POOL (the Foreman's Slag Barrage) and the Foundry's dressing slag pools (`SLAG_DRESSING`) →
  molten pool (`drawMoltenPool`: the sprite at `POOL_WIDTH` 2.3 × radius plus a breathing heat glow and rising beads); FIRE_JET → a row of ember grates along the lane
  (`drawEmberGrates`: the grates smoulder while the jet sleeps, pulse warmer through the charge, blaze while it fires; the flames still draw over them);
  JUDGMENT_CIRCLE → the void rune disc (`drawRuneCircle`: runes kindle violet then gold through the fuse, a gold ring marks the true radius, then the pillar).
  Spike grates, bone rings, the Scrap-Vortex, Void waves, flame trails, novas and orbs keep their code-drawn art. Each falls back to its old vector art until loaded.
- **Bog puddles** (`engine/BogPools.kt`): the game had no bog hazard, so these are **scenery** (no damage, no slow): stateless like `Atmosphere`'s motes. Per 7-tile cell,
  80 / 256 odds, up to 6 hashed spots tried; a puddle needs its zone (Briar Hollow, the Causeway, the Sunken Abbey), open floor across its whole oval, no road or trail,
  0.45 tiles clear of obstacles, NPCs, wayside daises and traps. About 25 in the Hollow, 14 in the Abbey and 8 on the Causeway. Nothing is saved and no random stream
  is touched; woods re-laid on a trip can move them.
- **Creature labels**: `Enemy.showsNameLabel` = `showsHealthBar && !showsNameTag` (a plain creature once wounded; never bosses or the dead). `drawCreatureLabel` puts its
  `displayName` (9 sp, parchment on a dark slip) just above the bar; `labelShift` moves label and bar together clear of the HUD (`HudClearance.shift`), as elites' do.
- **Foley** (`audio/SfxSynth`): every cue is a 25–80 ms grain (`GRAIN_MAX`) of thuds, low noise, `knock`s (wood / stone / iron) and `rustle`s (parchment); the four
  `MOMENTS` (LEVEL_UP, BOSS_DOWN, PORTAL, SHRINE) are 2–3 such grains, ≤ 0.4 s. No sweeps, bells, harp strings or brass (those instruments are gone). Every take goes
  through two one-pole low-passes at `LOW_PASS` 3.2 kHz before mastering. `SoundCue` volumes came down by a third or more (all ≤ 0.6) and `SoundEngine.MIX` 0.7 scales
  every cue under the player's volume. Session 32 / 33 / 39 sound tests were updated to the new contract.
- `HazardArt` / the label pass are drawing-only; the web state hook is unchanged.

## Session 41: inked Trial traps, the Guillotine Cleaver, two Labyrinth patterns (`Session41Test`)
- **Sprites**: `raw_sprites/trial_traps.png` (2 × 2, `PROP_SHEETS["trial_traps"]`, 160 px, quality 85, `"foliage"` despill) → `sprite_trap_spikes_retracted` /
  `_warn` / `_extended` (one shared scale, feet mid-plate: a state swap never jumps) and `sprite_trap_cleaver` (its own 160 px, feet on the blade's lower edge).
  `SpriteId.TRAP_SPIKES_*` / `TRAP_CLEAVER`. `HazardArt.spikes(phase)` picks the grate's state; `HazardArt.of(TrapKind.SPIKES)` is now the retracted grate (it was null).
- **Grates** (`TrapArt.drawInkedGrate`): a trap box is cut into squares along its longer side and each is stretched over by `HazardArt.drawDecalRect`: the
  tremor shivers with an amber → red rim, raised spikes pop, keep a faint red wash (readable on a phone) and sink back over the beat's last 12%. The code-drawn
  grate remains the not-yet-loaded stand-in.
- **`FloorTrap`** gained `timing: TrapTiming` (its own safe / warn / active seconds; defaults from `Traps.timing(kind)`), `pattern: TrapPattern?`, `row`, `col`. Every
  pattern keeps the 4 s `Traps.BEAT`.
- **Pattern A, `TRAVELING_WAVE`** (`Traps.travelingWave`): row i's offset is −i × `WAVE_ROW_DELAY` 0.5 s with `WAVE_TIMING` 1.0 safe / 0.7 tremor / 2.3 up, so exactly
  `WAVE_POCKET_ROWS` 2 consecutive rows are safe and that pocket moves one row forward every half second (`waveOpens(i)`); the row behind it trembles, the rows ahead
  are up. The Causeway's east bridge room is now **two tiles wide** (causeway-local y 19–21, `Traps.BRIDGE_TOP/BOTTOM`), with `BRIDGE_ROWS` 7 rows of 0.95 tiles
  from x 38.3 and a cleaver at its east end (`cleaverAfterWave`: at rest from the moment the pocket reaches the last row until the next wave starts).
- **Pattern B, `CHECKERBOARD`** (`Traps.checkerboard`): even squares ((row + col) % 2 == 0) keep the default spike beat, odd ones run `CHECKER_SHIFT` 2.0 s behind: one
  parity is always safe and the other's tremor starts exactly as it goes safe. Vane's Court (`LairLayout.rooms` is lair-specific now) narrows from its hall
  (lair-local x 1–5) into a 4 × 4 plaza (x 5–9, y 18–22, `Traps.PLAZA_*`), then the gate corridor with a cleaver slot at x 9.1–9.9. **Three guards** (two Hedge-Knights
  and an Owl-Magus, `World.courtGuardSpots`) are fixed spawns appended last in `World.spawns`; `NewRegionsTest` excludes them from the Highroad. The plaza's south hedge
  (`hidesCourtPlaza`) is left out, since it hid the last row, and a low stone kerb (`drawPlazaKerb`) marks that edge.
- **Trial cellars** (`Traps.cellarGauntlet(c, level, pattern)`): 7 wave rows or a 5 × 4 checkerboard across the 5-wide back passage (the passage's full width, not two
  tiles), and a cleaver over the vault's threshold either way. `World.setTrial(c, true)` takes the other pattern each fresh Trial layout (`Traps.cellarPattern`, starting
  from the cellar's index), so a cellar alternates and one layout mixes both. No random stream is drawn for it. `World.trialPattern(c)`. Never in Rifts.
- **Fire jets** are no longer laid anywhere (the enum, timing and drawing stay; `World.addTestTrap` lays one for `Session39Test`).
- **Guillotine Cleaver** (`TrapKind.CLEAVER`, appended): `CLEAVER_REST` 2.65 s hanging, `CLEAVER_TELEGRAPH` 0.75 s winched up, `CLEAVER_IMPACT` 0.6 s slammed down. It strikes once
  per beat for `CLEAVER_SHARE` 0.22 × `referenceHeroHp(level)` (armour applies; a dash dodges the cut and the Bleed) and is heard within `CLEAVER_EARSHOT` 11 tiles
  (`SoundCue.SPLINTER`). Drawing: `drawCleaverSlot` (a riveted iron slot and groove, the blade's drop-shadow deepening in telegraph, a red wash, sparks and grit on impact)
  and `drawCleaverBlade` as a body sorted at the slot's south edge, at `cleaverHeight(t, time)` (rest 1.1, raised 2.1, down in 0.07 s). Over an upright slot (a west → east
  way through) the blade is sheared and narrowed so its edge follows the slot; a wide cellar slot gets two blades.
- **Bleed** (`GameEngine.bleedTimer` / `bleedPerSecond` / `bleeding`, `updateBleed`): `BLEED_SECONDS` 3 s; `BLEED_SHARE` 0.06 × reference HP (× the level-gap factor) per second,
  building up only on frames the hero moves (`walking`, dashes too) and taken every `BLEED_TICK` 0.25 s past armour. Standing still stops it; `drinkFlask` stanches it at once
  (and may be drunk at full health while bleeding). Death and a lethal tick go through `heroFalls()` (pulled out of `hurtHero`). Blood drips trail a moving, bleeding hero.
- **Layout streams**: the narrower bridge changes how many draws the Causeway camps take, so seeded Briar woods changed. `Session33Test`'s hedge-clump check is now
  "each world some, the four average ≥ 4" (about one seed in ten lays fewer than 4). `RegionLevelPacingTest` is unchanged.
- `window.froddom.state()` traps also give `pattern`, `row`, `col`; `trials` give `pattern`; `bleed` gives `seconds` and `perSecond`.

## Session 42: dog-leg gauntlets, no dashing over live traps (`Session42Test`)
- **`Traps.Course`** (`waypoints`, `length`, `turns` in degrees, `longestLeg` / `shortestLeg`): the centre line of a gauntlet from the near edge of its first trap
  to the far edge of its last. `World.causewayCourse`, `courtCourse`, `cellarCourse(c)`. Every course is ≥ `Traps.MIN_COURSE` 18 tiles with exactly one 90° bend,
  each leg longer than any movement skill (5 tiles), the corner blocking line of sight between the ends. `FloorTrap.stage` is 1 before the corner and 2 after it
  (a cleaver at the corner belongs to stage 2). `Traps.Heading` (EAST / WEST / NORTH / SOUTH) gives `rowsAlong` and `checkerboard(…, heading, stage)` their direction
  (row 0 is the first a hero meets); the old `rowsAlongX` overload remains.
- **Abbey Causeway** (causeway-local tiles): stage 1 is the east bridge (y 19–21, `BRIDGE_ROWS` 8 rows of 0.95 from x 38.3); the **3 × 3 stone landing** `Traps.LANDING`
  (x 46–49, y 18–21) holds two **Inquisition Sentries** (`EnemyType.INQUISITION_SENTRY`, appended: Lv 6, Hedge-Knight art and attacks, a Bestiary page, counts for
  Breach the Causeway; fixed spawns, kept out of `causewayCamps`); a cleaver over the north bridge's mouth (y 17.1–17.9) rests from `CORNER_LEAD` 1 s before stage 2's
  wave opens (`NORTH_START` 2.0 s, half a beat after stage 1's); stage 2 climbs north (x 47–49, 8 rows from y 16.95) to a second cleaver and the **gatehouse yard, now
  north** (x 43–55, y 1–8): `postern` (53.6, 4.5), `vesperHome` (50.5, 4.5), two Tuskers, the pillars flanking the bridge mouth. The old bridge Fen Lurker is gone.
  `causewayRooms` index 7 is still the yard (dressing reads 0, 2, 3, 5, 7); the landing and north bridge are appended. Course ≈ 20.5 tiles.
- **Inquisitor's Court** (lair-local): the antechamber hall moved north (x 1–9, y 1–7; `LairLayout.arrival` (6, 4) and `exit` (2, 4) for the Court only). Stage 1 is a
  4 × 4 checkerboard under it (`PLAZA1_LEFT` 1, `PLAZA1_TOP` 7) walked south with **two guards** (Hedge-Knight, Owl-Magus: `courtGuardSpots`, still appended last); a
  two-wide stone lane runs south (x 2–4, y 11–21) past the first cleaver (y 17.1–17.9), turns east past the second (x 4.1–4.9), `TWIN_STAGGER` 1 s apart so they never
  slam together; stage 2 is Session 41's plaza (x 5–9, y 18–22) walked east into the gate corridor (its cleaver is gone). `hidesCourtPlaza` / `drawPlazaKerb` cover both
  plazas. Course ≈ 19 tiles.
- **Trial cellars**: the cellar's back is an L for every cellar (`Cellar.wing1` x 22–25 / y 7–15 north out of the great hall, `corner` y 4–7, `wing2` x 14–22 west,
  `vault` x 3–14 / y 1–9 with the chest at (6.5, 4.6)); the rock between Wing 2 and the great hall is the interior wall. A Trial lays an 8-row travelling wave across
  Wing 1 (stage 1), a 6 × 3 checkerboard across Wing 2 and a cleaver over the vault's threshold (x 14.1–14.9) (stage 2). The Session 41 pattern alternation
  (`trialPattern` / `cellarPattern`) is gone: every Trial has both. 449 floor tiles. Course ≈ 18.9 tiles.
- **Dash rule**: `updateTraps` remembers where the hero stood last frame (`trapFrom`, reset by `teleport`) and also checks the segment covered since
  (`FloorTrap.crosses`, slab clipping), for moves up to `TRAP_SWEEP_MAX` 8 tiles (longer is a warp). ACTIVE spikes and a slamming cleaver hit through a dash's,
  leap's or blink's invulnerability (`hurtHero(…, pierce = true)`), with the slow / Bleed. SAFE and WARNING grates and a resting or raised blade stay harmless to
  dash across, so a dash is a timed hop into a pocket. Fire jets still need the hero to stand in the lane.
- **JS-edition fall through the fen (found while verifying, present since v0.41)**: `World.pushOutOfBox` / `pushOutOfHub` chose their push with a `when`
  on `minOf(a, b, c, d)` matched against the four values. That `minOf` is the vararg overload; on Kotlin/JS its `FloatArray` is a `Float32Array`, so the
  minimum came back rounded to float32, matched none of the (double) values and fell to the `else` push (down) every time: a hero pressing into the
  fen beside the two-tile bridge sank tile by tile to the world's bottom edge. Both now compare (`<=`). **Never match a `when` against `minOf` / `maxOf`
  of floats** (`Session42Test.pressingIntoTheFenKeepsTheHeroOnTheBridges` scans the sources). The JVM and Wasm builds never showed it; always walk the
  `?edition=js` build into walls too.
- `window.froddom.state()`: traps give `stage`; `courses` gives the Causeway's and Court's `length`, `turns`, `points`; `trials` give `course` instead of `pattern`.

## Session 43: the 5.2 s plate cycle, 2 × 2 plates, the bare blade, status pips, TESTING43 and the Proving Ground (`Session43Test`)
- **Cycle** (`engine/Traps.kt`): `BEAT` 5.2 s = `SPIKE_SAFE` 2.6 + `SPIKE_WARN` 1.2 + `SPIKE_UP` 1.4 (fire jets keep 2.0 / 0.8 / 1.2 inside it). Every plate is in
  **Bank A or B** (`FloorTrap.bank` 0 / 1; `Traps.plate(box, level, bank, start, …)` sets offset −(start + bank × `BANK_SHIFT` 2.6)). The banks are never exposed
  together, and both are flat for `SAFE_OVERLAP` 1.2 s twice a beat: when A drops flat, B is in its warning. `FloorTrap.harmful(t)` = ACTIVE. `bankOpens(bank, start)`.
  Session 41's travelling wave is gone: `TrapPattern` is `BANKED_BRIDGE` (sections along a lane, banks alternating, `Traps.bridge` / `bankedBridge` / `sectionsAlong`)
  or `CHECKERBOARD` (bank = (row + col) % 2). Sounds: `SoundCue.TRAP_CLICK` on a warning and `TRAP_CLANK` as spikes rise, within `CLEAVER_EARSHOT`, once per plate per
  beat (`GameEngine.plateSounds`; a plate's first sighting is silent).
- **2 × 2 plates** (`Traps.PLATE` 2): the Causeway's bridges are `BRIDGE_ROWS` 4 plates each way; each Court plaza is 2 × 2 plates; Trial cellars lay `CELLAR_ROWS` 4
  sections of two plates across Wing 1 (now 4 wide: x 22–26; `Cellar` floor 472 tiles) and a 2 × 3 checkerboard (`CELLAR_CHECKER_COLS` × `CELLAR_CHECKER_ROWS`) in
  Wing 2. Cleavers: `CLEAVER_REST` 3.3, `CLEAVER_TELEGRAPH` 1.2, `CLEAVER_IMPACT` 0.7. The dog-leg rules of Session 42 still hold (`checkCourse` now wants ≥ 4 pieces a stage).
- **Drawing** (`ui/TrapArt.kt` `PlateLook`): no amber / red washes in any phase (`washAlpha` is 0). SAFE is the retracted plate; WARNING the warn plate shivering
  ±`WARN_JITTER` 1.5 dp (a 30 Hz ratchet); EXPOSED the extended plate at `EXPOSED_SCALE` 1.12× over a black `SrcIn`-tinted drop shadow, on top of the plate's bed.
  `drawDecalRect` takes a `colorFilter`. The cleaver slot has no warning wash and no chains; its stand-in is a plain steel slab.
- **Bare blade** (`tools/slice_sprites.py`): `Prop.crop_top` (cut that share off the art's bbox) and `strip_runs` (clear opaque runs narrower than that in a row, the
  chain stubs) keep only the largest blob; `sprite_trap_cleaver` uses 0.28 / 24 and is now 160 × 109. Every other sprite came out byte-identical.
- **Status pips** (`Enemy.statusPips`: POISON with its Venom stacks, HEX while `hexTimer` > 0 (set by a Bramble Hex tick), CHILL while slowed; `hasStatus`,
  `takingDot`; `StatusPip.MAX_SHOWN` 5): `showsHealthBar` is also true for any creature with a status, so a venomed creature at full health shows its bar.
  `WorldRenderer.drawStatusPips` puts the dots under the bar; `labelShift` / `eliteLabelShift` measure plate + bar + pips (`statusBottom`) and the one shift moves all
  three together (every champion now, not only elites). One y-sorted pass (`overheads`, a reused buffer) draws each creature's plate or label, bar and pips
  together, so a neighbour's label never hides them. Bosses show pips over their head. The old venom drops above the sprite are gone.
- **TESTING43** (`domain/DevPreset.kt`): `isTester(profile)` = Paladin and the trimmed name equal to "TESTING43" ignoring case; `HeroState.provingGround`. `GameViewModel.createHero`
  builds such a hero with `DevPreset.newHero`: Lv 22, 5000 gold, ◆200, 21 passives (`PASSIVES`, a legal path), seven iLvl 22 Rares incl. **Swiftstrider Boots** and
  **Scout's Cloak** (move speed), quests I–IV done but the Highroad active (so Vane's Court is open), every waystone and Seal Key. Its Pause menu shows
  "⚙ Trap Proving Ground" and Oakhaven's waystone menu a `ProvingGroundRow`; nobody else sees either, and `provingBlocker()` refuses anyone else.
- **Proving Ground** (`engine/ProvingGround.kt`, `Zone.PROVING_GROUND`, its own box at `World.PROVING_X` 736, 46 × 48, drawn with the Causeway's stone-over-fen tiles,
  floor signs and goal rings by `drawProvingSigns`): Course 1 a 28-tile, two-wide bridge of 14 plates with two rest alcoves; Course 2 two 8 × 6 halls of 4 × 3
  plates in a checkerboard; Course 3 a lane of 4 cleavers (staggered 1.3 s) and 7 plates with two slow patrol guards (`Enemy.proving`, pooled after the Wanderers,
  Inquisition Sentries at `GUARD_PACE` 0.55 on `patrolBeat`, half XP, no loot or credit). `Traps.provingGround` / `provingCourses` (24–32 tiles each). The
  `PROVING_EXIT` portal (3, 29.5, clear of the Course 2 sign) leads to Oakhaven; no Town Portal from here. `enterProvingGround()` (engine and ViewModel) re-stands the guards.
- `window.froddom.state()`: traps give `bank`; foes give `bar` and `pips`; `courses.proving`; `proving` (tester, blocker, guards).

## Session 44: TESTING43 for every class, vector HUD glyphs (`Session44Test`)
- **TESTING43** (`domain/DevPreset.kt`): `isTester` is the name alone (trimmed, any case), so a Warlock, Guardian or Weasel named TESTING43 is the tester too (v0.43 checked
  for the Paladin and silently made the others plain Lv 1 heroes: 25 gold, Lv 1 HP). `GOLD` 2500, `SHARDS` 200; `weaponBase(class)` puts the class's signature weapon in the main hand
  (Sun-Scepter / Bramble-Staff / Oak-Maul / Fang-Dirk); the other six Rares are unchanged. `DevPreset.promote(hero)` rebuilds a tester saved below `LEVEL` as a fresh preset;
  `GameViewModel.playSlot` calls it and saves the result at once. Everyone else, and a tester at 22+, passes through untouched (same instance).
- **Vector glyphs** (`ui/Glyphs.kt`): `Glyph` (each owns the characters it replaces; `Glyph.of(text)` ignores U+FE0F) and `DrawScope.drawGlyph(g, tint)` on a unit square.
  `GlyphIcon(glyph, tint, size)` draws one; `GlyphText(text, …)` (same arguments as the `Text` calls it replaced) cuts a line with `glyphRuns` and draws each glyph as 1 em
  `InlineTextContent` in the text's colour, falling back to a plain `Text` when there is none. `ActionButton` and `HudIconButton` draw `Glyph.of(icon)` when there is one;
  `InteractButton`, `PurseText`, `ParchmentButton`, `TabChip`, `FilterChip`, `SmallButton`, the danger chip and every `Text("…")` literal holding a handled symbol use
  `GlyphText` (`Session44Test.theHudDrawsItsSymbols` scans the UI for a plain `Text` literal with one). Why: in Chromium the subset Noto fallbacks render, but on the tester's
  browser they were not used, so ⚔ ✷ ✙ ⚱ 🌀 ✋ ● ◆ came out as tofu. Symbols outside `Glyph` (dialog-only ones such as 📜 👑 🗝, slot emoji) still rely on the web fonts.
  **A new HUD symbol needs a `Glyph` entry and a branch in `drawGlyph`.**


## Session 45: S-bend sequenced tracks, 4.4 s checkerboards, Act II below Vane's Court, the web name field (`Session45Test`)
- **`TrackProgram(plates)`** (`engine/Traps.kt`, pure): a single-file track's repeating **3-phase fixed mechanical sequence**. Every strike is `WARN` 1.0 s of shiver
  then `UP` 1.4 s exposed. (1) **Alternating** (`ALT_ROUNDS` 2): even plates, then odd, both banks flat for a full `OVERLAP` 1.0 s between; (2) **2 Off, 1 On**
  (`STEPS` 6): plates `i % 3 == k` fire in step k, so two flat plates follow each live one and the live plate shifts forward a plate per step; (3) **Cascade**: plate
  n + 1 warns `CASCADE_STEP` 0.8 s after n (up before n retracts), a rolling wall down the track; `GAP` calms between, `GAP_AFTER` before it repeats (`period`).
  `movementAt(t)`, `span(phase)`, `phase(i, t)`, `strikeIndex` (once-per-strike damage and plate sounds). `FloorTrap.program` (plate index = `row`), `cycle` = its period,
  `TrapPattern.SEQUENCED_TRACK`, `Traps.sequencedTrack(sections, level, start, stage)`. Used by both Causeway bridges (north `start = NORTH_START`), Trial cellars'
  Wing 1 and Proving Ground Course 1. `BANKED_BRIDGE` remains for nothing new.
- **Course 1** is now an **S-bend** (`PG_TRACK` 18 plates: east along y 3–5, south x 22–24, east y 11–13; `PG_TRACK_LINE` with two opposite 90° turns), a solid
  **pillar** (`PG_PILLARS`, `ObstacleKind.PILLAR`, radius 0.45) in each bend's inner corner pocket (`PG_POCKETS`) for corner hops, and five 1-tile-deep **refuge alcoves**
  (`PG_REFUGES`) off the track. The Causeway got two refuges too (`causewayRooms` appended: one off each bridge). The sign reads "Course 1 · S-Bend Track · <movement>".
- **Checkerboards**: `CHECKER_SAFE` 2.2 / `CHECKER_WARN` 1.0 / `CHECKER_UP` 1.2 = `CHECKER_CYCLE` 4.4 s, banks `CHECKER_SHIFT` 2.2 s apart: never exposed together, both flat for
  `CHECKER_OVERLAP` 1.0 s twice a cycle. Course 2's halls are **12 × 6 tiles = 6 × 3 plates** (`PG_HALL_LONG` 6, `PG_HALL_WIDE` 3). Vane's Court plazas use the same beat.
  Other spike plates keep Session 43's 5.2 s `BEAT`. Course 3 (cleavers) is unchanged.
- **Sprites**: `raw_sprites/act2_cavern_creatures.png` (TL lamplighter, TR cave newt (`flip`), BL crystal beetle (`violet`), BR spore bat) and `act2_cavern_props.png` (glow
  mushrooms, crystal spire, mine-cart (`wood`), blight geode) → `PROP_SHEETS`, 160 px, quality 85 → `SpriteId.LAMPLIGHTER` / `CAVE_NEWT` / `CRYSTAL_BEETLE` / `SPORE_BAT` /
  `GLOW_MUSHROOMS` / `CRYSTAL_SPIRE` / `MINE_CART` / `BLIGHT_GEODE`. `Session27Test` allows these four `sprite_prop_*` 160 px (older props stay ≤ 128).
- **Act II** (`domain/Act2.kt` `Act2State`, `HeroState.act2`, saved `act2=<descentOpen>,<introSeen>,<lantern>,<ambushes>,<galleries>,<geodes>,<kragSlain>`, additive;
  `engine/Deepdelve.kt` all layouts in local tiles). Three boxes east of the Proving Ground: `World.DEEP_X` (Hold 30 × 28), `WILDS_X` (70 × 40), `GALLERY_X` (56 × 46);
  `Zone.DEEPDELVE_HOLD` (safe, underground), `FUNGAL_WILDS` (`ActPacing.ACT_V_LANTERN` 21–23), `CRYSTAL_GALLERIES` (`ACT_V_GALLERIES` 23–25), `Zone.isDeep`. `actOf` is null
  for them (no hunts / Reset Region; a hearth rest resets them). The second campaign really is an Act: `Act2State.ACT_NUMERAL` is the one "Act II" literal
  (`Session32Test` allows it).
- **Descent Stair** (`NpcKind.DESCENT_STAIR` at `World.descentStair`, the Court antechamber's NE corner): `Act2State.descentOpen` is set when Vane dies (not a Rift Vane)
  or when a Lv 21+ hero (`DESCENT_LEVEL`) or TESTING43 enters the Court (`enterZone`). `descend()` → the Hold (Act II banner once). `HOLD_STAIR` goes back up.
  `Waystone.DEEPDELVE` (appended, last in `MENU_ORDER`; `travelBlocker` needs the stair open; attuned by walking up like any stone). TESTING43's preset starts with the
  stair open. No Town Portal from the Hold.
- **The Hold**: waystone, Shared Stash (`STASH` id 1), **Forge-Badger Hollis** (`BLACKSMITH` id 1) and **Trader Wick** (`QUARTERMASTER` id 1): second instances opening
  Garrick's / Bramwell's dialogs (plates by id; quest badges stay on id 0), the **Lantern Hearth** (`CAMPFIRE` id 1, rests), **Pip** (`NpcKind.PIP`, `Modal.PIP`,
  `NpcDialogs.PipDialog`, `Act2Badge`), tunnels `WILDS_TUNNEL` and `GALLERY_TUNNEL` (rockfall until `galleriesOpen` = Quest V ready or done), lantern pools, mushrooms,
  crystal spires and mine-carts (`ObstacleKind.CAVE_MUSHROOMS` / `CAVE_CRYSTAL` / `MINE_CART`, solid).
- **Creatures** (appended `EnemyType`s; Bestiary chapter `DEPTHS`): **Cave-Newt Skirmisher** (Lv 21: circles to the hero's flank (`flankSide`, `NEWT_FLANK`), then a
  telegraphed `AttackKind.SPEAR_DASH` lunge, `SPEAR_DASH_LENGTH` 4.2, ×1.35), **Crystal-Shell Beetle** (Lv 22, armour 360: a non-lethal hit throws three
  `ProjectileKind.CRYSTAL_SHARD`s back, `crystalReflect`, `SHARD_COOLDOWN` 0.9 s), **Spore-Wing Cavern Bat** (Lv 21, speed 4.4, weaving swoops, drops a
  `HazardKind.SPORE_PUFF` every `SPORE_INTERVAL` 2.2 s), **Corrupted Blight-Geode** (inert, never champion) and **Krag, the Geode Colossus** (Lv 25 `miniBoss`,
  Crystal-Shell Beetle art drawn ×2.1). Behaviours live in `GameEngine.deepChase`. Act II residents follow the proving guards in `enemies` (`deepResidents()`), then
  Quest V's ambush pool (`escortAmbushers()`, `Enemy.escortAmbusher`, pooled). Kills go through `killDeepCreature` (ledger, XP, loot at level; no region-quest credit).
- **Quest V, The Lost Lamplighter** (Pip): `acceptLantern` → in the Wilds an `Escort` starts at `ROAD[0]` (or the last beaten ambush's waypoint). Pip walks the
  `ROAD` at `PIP_SPEED` 2.5 only while the hero is within `PIP_FOLLOW` 5; past `ROAD[AMBUSH_AT[n]]` ambush n springs (`AMBUSH_WAVES`, at `AMBUSH_RANGE` 6.5) and he
  stands still; foes within `MAUL_REACH` maul him; at 0 HP he bolts back to the resume point. Outside his `LANTERN_RADIUS` 5.5 the **gloom** (`inGloom`) smothers after
  `GLOOM_GRACE` 1.5 s (`GLOOM_SHARE` of a Lv 22 reference hero per second). Reaching the end with 3 ambushes beaten: READY (banner), Pip goes home; turn in at Pip.
- **Quest VI, The Crystal Galleries**: three Blight-Geodes (`Deepdelve.GEODES`, one per side gallery) make Krag immune (`kragWarded`, "WARDED" callout, violet beams
  and a ward bubble drawn by `drawGeodeWard`); each one shattered counts (`geodeShattered`), the last stuns Krag `KRAG_WARD_STUN` 2.5 s. Krag's death sets `kragSlain`
  (`deepGateOpen`, the `DEEP_GATE` NPC's toast says the descent continues later) and READY. Rewards: Quest V 1400 gold / 40 shards / 14000 XP / iLvl 23 Rare;
  Quest VI 2200 / 70 / 22000 / iLvl 25 Rare. The drawer's Quest tab lists both under "Act II: The Glow-Root Depths".
- **Rendering**: `CavePalette` / `GalleryPalette` and `drawCaveFloor` (uneven slate, glowing mycelium in the Wilds, crystal veins in the Galleries), `drawCaveLight`
  (amber lantern / brazier pools, teal mushroom and violet crystal glow; one pass under the bodies, a softer one over), `drawGloom` (one radial brush a frame) and
  `drawEscortPip`. Atmosphere: fireflies in the Hold and Wilds, dust in the Galleries.
- **Web name field** (`ui/Platform.kt` `NativeTextInput`, `PlatformHost.nativeTextInput`; `web/WebTextInput.kt` `WebNameInput`): Compose draws in a canvas, so a phone
  browser never raised its keyboard for the hero-name `OutlinedTextField`. On the web a real `<input id="froddom-name">` is laid exactly over it (`place` from
  `onGloballyPositioned` root px, mapped through the canvas's CSS rect), so the tap lands on a native field and the browser opens the keyboard itself. `input` events
  feed the name state, 🎲 Random writes back (`setText` only when it differs), Enter / Done closes the keyboard (the panel's `onDone`, as on Android), font ≥ 16 px
  (no iOS zoom), hidden when the panel leaves. Compose's canvas sits in a shadow root under `#froddom`: `place` looks there (else the host rect and `devicePixelRatio`).
  The Compose field is `readOnly` underneath. Android is unchanged (`nativeTextInput` null).
- The top tracker shows the Act II quest line (`act2Line`, `HudState.act2`) in the deep zones.
- `window.froddom.state()` adds `act2` (stage, ambushes, geodes, escort, inGloom, kragWarded) and `trackPhase`.

<!-- moved from CLAUDE.md in Session 52 -->
## Session 40: hand-inked ground hazards, creature labels, grounded foley (`Session40Test`)
- `raw_sprites/hazard_pools.png` → `sprite_pool_molten` / `grate_ember` / `pool_blight` / `pool_void`, drawn top-down by `ui/HazardArt.drawDecal`
  **sized by width** (never `drawSprite`). `HazardArt.of(HazardKind | TrapKind)` maps slag pools, fire-jet grates and Judgment circles; others stay code-drawn.
- **Bog puddles** (`engine/BogPools.kt`): stateless hashed scenery (no damage) in Briar Hollow, the Causeway and the Abbey; no random stream.
- `Enemy.showsNameLabel` (wounded plain creatures): `drawCreatureLabel` above the bar; `labelShift` keeps label and bar clear of the HUD.
- Foley: every `SfxSynth` cue is a 25–80 ms grain through two 3.2 kHz low-passes; four short `MOMENTS`; `SoundEngine.MIX` 0.7.

## Session 41: inked Trial traps, the Guillotine Cleaver (`Session41Test`)
- `raw_sprites/trial_traps.png` → `sprite_trap_spikes_retracted` / `_warn` / `_extended` (shared scale, feet mid-plate) and `sprite_trap_cleaver`.
  `HazardArt.spikes(phase)`; `TrapArt.drawInkedGrate` stretches a decal per plate (`drawDecalRect`).
- **Guillotine Cleaver** (`TrapKind.CLEAVER`): drawn by `drawCleaverSlot` + `drawCleaverBlade` (a y-sorted body at `cleaverHeight`).
- **Bleed** (`GameEngine.bleedTimer` / `bleedPerSecond` / `bleeding`, `updateBleed`): damage builds only on frames the hero moves (`walking`),
  is taken every `BLEED_TICK` past armour; standing still stops it; `drinkFlask` stanches it (drinkable at full HP while bleeding); a lethal
  tick goes through `heroFalls()`. Blood drips trail a bleeding hero.
- Vane's Court narrows into checkerboard plazas with fixed guards (`World.courtGuardSpots`, appended last in `World.spawns`).

## Session 42: dog-leg gauntlets, no dashing over live traps (`Session42Test`)
- `Traps.Course` (`waypoints`, `length`, `turns`, legs): every gauntlet ≥ `MIN_COURSE` 18 tiles, one 90° bend, each leg longer than a movement
  skill, the corner blocking sight. `FloorTrap.stage` 1 / 2; `Traps.Heading` orders rows.
- **Causeway**: east bridge (stage 1) → 3 × 3 landing `Traps.LANDING` with two **Inquisition Sentries** → cleaver → north bridge (stage 2) →
  the gatehouse yard (now north: postern, Vesper). **Court**: hall north, checkerboard 1 south, a stone lane past two staggered cleavers
  (`TWIN_STAGGER`), checkerboard 2 east into the gate corridor. **Trial cellars**: L-shaped back (`Cellar.wing1` → `corner` → `wing2` → vault).
- Dash rule: `updateTraps` sweeps `trapFrom` → `pos` (≤ `TRAP_SWEEP_MAX` 8 tiles; reset by `teleport`).
- JS fall-through fix: `World.pushOutOfBox` / `pushOutOfHub` compare with `<=` (see Browser testing).

## Session 43: the plate cycle, 2 × 2 plates, the bare blade, status pips, TESTING43, the Proving Ground (`Session43Test`)
- Banks: `Traps.plate(box, level, bank, start, …)`; Bank B half a cycle behind; never exposed together. `plateSounds` click / clank once per
  plate per strike (a plate's first sighting is silent).
- Drawing (`TrapArt.PlateLook`): no colour washes; WARNING = warn plate shivering ±1.5 dp; EXPOSED = extended plate ×1.12 over a black drop shadow.
- The cleaver sprite is the bare blade (`Prop.crop_top` / `strip_runs` in the slicer).
- **Status pips** (`Enemy.statusPips`: POISON with Venom stacks, HEX, CHILL): any creature with a status shows its bar; one y-sorted `overheads`
  pass draws plate / label, bar and pips together, shifted as one clear of the HUD.
- **TESTING43** (`domain/DevPreset.kt`): see Session 44. **Proving Ground** (`engine/ProvingGround.kt`, `Zone.PROVING_GROUND` at
  `World.PROVING_X` 736, 46 × 48, level 20): Course 1 track, Course 2 checkerboard halls, Course 3 a cleaver lane with two slow patrol guards
  (`Enemy.proving`, half XP, no loot). `PROVING_EXIT` → Oakhaven; no Town Portal; `provingBlocker()` refuses non-testers.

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
- **Endgame**: Rift Tiers stop at `Rifts.GATE_TIER` 4 until Vespera falls, then `VESPERA_TIER` 8 is charted (older records stand; Tiers 5–8 by Rift Crest since Session 55). iLvl ceiling is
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
  the Guardian's guaranteed Regals stay). A hero ≥ 3 levels above the creatures gets 40 % of the XP (`Rifts.xpScale`, Rifts only). Before Vespera falls the Rift Stone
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
  (only open that early to pre-Session 49 records) stop at 29. Blighted Hunts and the quest rewards keep their own fixed levels (Quests VI–IX: 25, 27, 29, 30 since Session 54).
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

## Session 54: Crown-Runes and the Passive Web's Jewel Sockets (`Session54Test`)
- **Crown-Runes** (`domain/CrownRune.kt`: `CrownRune` = Crimson Valor, Emerald Gale, Sapphire Lantern, Amethyst Void-Heart; rules in `CrownRunes`) are `Item`s in
  `Slot.CROWN_RUNE`, found by `baseName` (`Item.rune`). That slot is never worn, rolled or sold: **use `Slot.GEAR`, not `Slot.entries`**, for gear. Magic (1–2) or Rare
  (3 affixes from the rune's own pool, at `AFFIX_SHARE` half of gear's ranges). `Item.amplify` (11th saved field) is rolled in `amplifyRange` (8 + iLvl / 4, +0–8).
  The Loot Filter never hides one; Temper refuses it, orbs do not.
- **Sockets** (`PassiveTree.sockets`: `jl`, `jm`, `jp`; not in `nodes`, cost no point) stand halfway between each theme's rival Keystones; either Keystone opens its socket.
  Each reaches the six nodes within `SOCKET_RADIUS` 0.42. `HeroState.runes` (saved as `item=socket:<id>;…` lines); `socketRune` swaps, `unsocketRune` needs bag room. After
  a respec a rune stays put but sleeps (`CrownRunes.bonus` skips closed sockets). Amplification: benefits only (no Keystone drawback), all ranks, summed, then rounded.
- **Drops** (rare chase loot; own `runeRandom` stream, after all other loot): Guardians 4 % on Tiers 1–3, 6 % on Tier 4 (Session 57), 25 % on 5+ (30 % Empowered), Krag 25 %, Vespera 30 %.
  Tier 5+, Krag and Vespera roll the amplification twice and keep the better (`prime`).
- **Garrick's Runes tab** (`ForgeTab.RUNES`, `RuneBench`): every orb works on a slotted rune as on gear, one orb a use (`OrbCrafting` → `CrownRunes.crafted`: affixes from the rune's
  pool, a Rare holds 3); salvage as usual. Runes are **drop-only** (Session 55 removed forging). There is no Essence currency.
  **Colour rule**: random, 25 % each (`CrownRunes.randomColor`), on every drop, never the player's choice; no orb changes it (nor the name, own stats or amplification).
- **UI**: `PassiveWeb.kt` `drawAuras` (radial light over the reach, a halo behind each amplified node), `drawSocket`, `SocketDetail`; `drawRune` / `RuneIcon` in `SpriteArt.kt`.
- Quest VII pays an iLvl 27 Rare, Quest VIII iLvl 29. TESTING43 carries one of each rune and 5 Regals (`promote` hands a tester without any a set).
- The hook's `web` adds `sockets`, `bagRunes`, `maxHp`, `shards`. Version 0.54.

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
- **Resume** (`HeroState.resumeAt`, saved `resume=`, set by `rememberHub`): a save made in Act II wakes in the Lantern-Hold, in Act III at the Hearth Outpost; Act I and older saves in Oakhaven. (Dying
  does the same since Session 61.)
- `slice_sprites.py --only <sheet>` slices one sheet. The hook adds `act3`, `tracks`. Version 0.60.

## Session 61: waking in the fallen Act's hub, the hand-inked track props, iLvl 37, Act III's Clockwork Belfry and Corvus (`Session61Test`)
- **Death** (`GameEngine.wakeHub` = `Waystone.hub(zone.actTab)`): Act II wakes in the Lantern-Hold, Act III at the Hearth Outpost, Act I, Rifts and the Proving Ground in Oakhaven. Every creature not idle resets.
- **Track props**: `raw_sprites/act3_track_props.png` is the user's hand-inked sheet: pendulum, banner and lift are cut from it, but **not its angled wheel** (it can't turn; the user asked for the square-on one),
  which keeps `raw_sprites/act3_geode_wheel.png` (`tools/make_geode_wheel.py`). The bracket stays upright over the leaning blade; banners stand on plinths and only the cloth moves. `Prop.erase` / `turn` cut
  `sprite_prop_chime_bell` out of the Bell-Warden's hammer (the bells hang from the pendulum's bracket).
- **Loot**: `LootGenerator.BELFRY_ITEM_LEVEL` 37 once `act3.climbed` (34 before); `sunstoneScale` runs on at 4 % a level; the Belfry drops iLvl 34–37.
- **`Zone.CLOCKWORK_BELFRY`** (`engine/ClockworkBelfry.kt`, x 0 = `World.BELFRY_X`, last on the map, climbed south to north): the gate behind the Watchtower (`BELFRY_GATE`) opens when Aurek falls and attunes the
  waystone. `SpireGround` is both spire regions' tile lookup. The garrison is the Approach's types at `GARRISON_BONUS` 3 (so `e.type.zone` is still the Approach: ask `zoneAt(e.home)`), champions 2.5 × as often on
  `belfryRandom`. The Mid-Spire Landing is a second haven: `World.inSanctuary` / `pushOutOfSanctuary`.
- **Belfry Master Corvus** (`CorvusFight`, `weave`, `afterTalonDash`): 2 talon-dashes (3 at half health), a `BELL_CHIME` ring, then the Great Bell's `CHIME_ECHO`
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
- **Loot**: `LootGenerator.SUMMIT_ITEM_LEVEL` 40 once `act3.summited` (37 before); `sunstoneScale` runs on at 4 % a level.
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
- **Stand-in art**: `RECOLOURS` in `slice_sprites.py` (`--recolour` rewrites them), empty since Session 71; never a boss.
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
- **Quest XIV**, *Warden of the Star-Road* (`Act4State.warden`, three more fields in `act4=`): Lyra → an iLvl 47 Rare or a Unique, and the star gate behind the altar opens. (The finale behind it: Session 71.)
- A warp clears `hazards`: a test that sets the hero down with `placeHero` puts its hazard back. The hook's `act4` adds `causeway`, `warden`, `gateOpen`, `garrison`, `fissures`, `rifts`, `bolts`, `malakor`. Version 0.70.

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
1. **Rifts**: a **Rift Crest** (Tiers 5–15; 1–4 are free) at the **Rift Stone**; quick, random every run; they pay Crown-Runes and **Star-Lenses**. Nothing of the chart's goes on the Rift Stone: no tabs, no added modifiers, no point-spending trees.
2. **The Star Chart & Visions**: a **Star-Lens** at the **Starlight Astrolabe** (`World.astrolabe`, Oakhaven); fixed, organic places in the campaign's biomes, Tiers 1–15; they pay Rift Crests. **No points, perks or upgrades.**
- **`domain/StarChart.kt`**: 68 `Vision`s (five in odd tiers, four in even), each with a permanent id (**saved: never rename**; its ground's seed is the id's hash), a `VisionBiome`, a `VisionGuardian` and a `VisionShape`. `links` are derived from
  the ids, so adding a star can move lines. A star is `open` in Tier 1, lit, or linked to a lit one (Session 75: all of it only once Aurelion has fallen). `ChartState` (`chart=count;ids`) holds only what is lit.
- **Star-Lenses** (`Slot.STAR_LENS`, `Item.lens`, saved in the Crest's field): each named for one Vision, used up on opening. `Item.isMap` = Crest or Lens: same orbs, modifiers and juice (`RiftCrests.restriction`). Sources: Rift Guardians 55 % (the first
  always), Acts III–IV's champions and bosses, Visions; `StarLenses.pick` never gives one the hero can't open. A star's first lighting always leaves a lens for a way it opened. Own stream (`visionRandom`).
- **A Vision** (`GameEngine.openVision`, `VisionRun`, `Zone.STAR_VISION` at `World.VISION_X`, last on the map): its creatures have `rift` **and** `vision` set, so they take Rift rules (`openMap` is whichever is open). The Guardian waits in its hall, no
  progress bar. The late bosses' own-arena checks are skipped with `!e.vision`, their second phase comes from `updateVision`, and Aurelion has no Tempest there. Leaving or falling spends the lens.
- **`engine/OrganicGen.kt`**: hollows joined by meandering 3–6-tile ways, noise, a cellular automaton round a protected core, stone islands kept only where one can walk round them, then 45° `Bevel`s (solid in `World.isSolidAt`, a slope in `resolve`).
  `vision(seed, shape, x)` and `rift(layout, seed, …)`: a Rift keeps `RiftGen`'s random chambers, worn organic. The campaign's own maps are as they were. **Changing the generator changes every named Vision.**
- **`ui/OrganicArt.kt`**: paints 8 × 8-tile squares once onto bitmaps from the tileable `ground_*` textures (`tools/make_ground_textures.py`), tinted by a biome's `GroundStyle`; five a frame at most. `tools/make_star_art.py` makes the
  lens and the Astrolabe's rings. Neither kind has a `SpriteManifest` entry: they are listed in `SpriteBank.GROUND`.
- **`ui/StarChartViews.kt`**: `ChartLayout` (pure: slide, pinch, wheel; left to right, or bottom to top on an upright canvas) and the pane, which shows its own refusals. The hook adds `chart`, `lenses`, `vision`. Version 0.74.

## Session 75: Set bands and the endgame Sets, XP by level difference, the Rift ladder's new levels and gates, the Rift detour (`Session75Test`)
- **Sets** (`ItemSet.window`, `SetPiece.weight`): each drops only at its own iLvls, like a Unique: Marmalade, Burrow-Master and Bearium 5–22, Night-Weasel 8–24 (affixes ×1.5, stronger bonuses), and one endgame set a class at 35–50
  (Undying Den-King, Moonless Masquerade, Regalia of the Sunless Deep, Vigil of the Dawnguard): four affixes a piece, bonuses at 2 / 3 / 4. Boots, gauntlets (worn as a **ring**: there is no glove or belt slot) and helm weigh `CORE` 1, the
  weapon or chest `CHASE` 0.25. Where no set drops (iLvl 1–4, 25–34) a Set roll is a Rare. The hero's own class is ×3 (`OWN_CLASS`).
- **A Set piece takes Tempering and no orb at all**, Moonstone included (`OrbCrafting.SET_PIECE`); a Relic still takes the Moonstone. Items have no sockets: "socketable" means the Passive Web's Jewel Sockets, which add to a Set.
- **Strength** is held by a test on the bot's gear score: two pieces hold their own against good Rares, a whole set is about level with the best five-affix ones. Change a bonus and rerun it.
- **Where they fall** (`dropSet`, own stream `setRandom`): Rift and Vision Guardians 35 % (+10 % Empowered, more by the map's quantity), their Named Rares 6 % and Magic champions 1.5 %, Solarius, Aelira, Malakor and Aurelion 25 %.
- **Uniques**: four `RelicLegend`s (Hearth-Warden's Mantle, Lantern-Keeper's Promise, Starfarer's Coat, Falling Star's Tail) and Moonwhisker to 21: every slot has one at every iLvl 1–50 (tested).
- **XP** (`Progression.levelGapXp`, in `killXp`, everywhere): full from one level under the hero up, 50 % at two under, 25 % at three, 10 % from four; champions and bosses above the hero +10 %. It replaces the Rifts' level ceilings; their
  `BASE_XP` 0.4 stays.
- **Rifts**: Tiers 1–4 are Lv 38 / 39 / 41 / 42, free, all open once **Solarius** falls; Tiers 5–15 (Lv 43–52, 54) need a Crest and **Aurelion**'s fall (`pastGate`), which also wakes the Star Chart (`StarChart.awake`; Visions Lv 45–55, their
  own `monsterLevel`). Loot is iLvl = creature level to 50, never more than five under it. `RiftState.highestTier` is only a record now. No Crest or lens falls before Aurelion; his first fall leaves a Tier 5 Crest and a Tier 1 lens.
  Crests by place: Acts II and III 5–8, Sanctum and Aelira 6–9, Causeway and Malakor 8–11, Observatory and Aurelion 10–13. Old saves keep records, maps (a map's iLvl is reread from its tier) and lit stars behind the new gates.
- Tests: `HeroState.riftsOpen(aurelion)` opens the gates for a hero made by hand.
- **Bot** (`sim/RiftDetour`): at the end of Act III a second bot takes the same hero through Tiers 1–4, then Act IV, beside the straight one; after Aurelion it tries a Crest at Tiers 5, 8, 11 and 15; it saves and tries on its class's sets
  (`outfit`). 15 campaigns a build: the detour lifts wins over Aurelion 81 → 95 %, damage 42 %, arrival Lv 45.6 → 46.0 (all gear: it pays next to no levels). The straight 81 % (v0.74: 94 %)
  is the XP curve's doing: a level lower, further into the level gap. A closed Rift pays 0.6 Set pieces: 2 of one's own set after about 7 Rifts, 3 after 14, all 4 after 36. A plain Tier 15 fell 96 % of the time.
- Version 0.75.

## Session 76: personal stash tabs beside the Shared one, and the Pack on an upright phone (`Session76Test`)
- **`domain/StashTab.kt`**: four personal tabs × 20 slots a hero, and `SHARED` (the old `SharedStash`, key `shared_stash`, format untouched). Tab 1 from the start, Tabs 2 / 3 / 4 once **Vane**, **Vespera** and **Solarius** (or Aurelion) have
  fallen: the *last* boss of each Act (Hollowbone and Corvus fall mid-Act), quest turned in or not. `completedActs` is derived, never saved, and a later Act vouches for the earlier ones.
- `HeroState.stash` saves as `item=stash:<1-4>;` lines, so a personal tab goes with its hero when they are cloned, exported or deleted (the title screen warns). A locked tab that holds something (a hand-edited save) can still be emptied.
- **`ui/StashViews.kt`**: every hub's chest opens it. "Stash" / "Take" pick the next item; Shift + click moves at once (read from the press itself, `keyboardModifiers`). A locked tab says on hover or tap which Act opens it; refusals show in that line.
- **Upright phones**: under `NARROW_MODAL` (520 dp) the Pack and the stash stack worn gear / chest, bag and details. `AdaptiveItemGrid(flexible = true)` may use up to two more columns for bigger tiles.
- `save_tool.py inspect` lists the personal tabs and mirrors the unlock rule (`stash_tabs`). The hook adds `stash` (tab on show; each tab's `open` and `items`). `tools/test_mobile_web.mjs` plays both screens. Version 0.76.

## Session 77: the merchant and the forge on upright phones, Vision blueprints and the Vision editor (`Session77Test`)
- **`MerchantDialog` / `BlacksmithDialog`** stack under `NARROW_MODAL` too: wares (one row, prices under them), bag, details; the forge's four tabs in one row, worn gear and bag, details, bench. On the Quests tab the jobs have it all.
- **`tools/vision_editor.html`** (open it from the disk; no server): the 68 Visions whole, and a painter (brush, fill, erase, select, trails, undo, overlays) with every tileset, prop, hazard, creature and Guardian a blueprint may lay.
  It works from `visions_catalog.json` / `.js` (the same, gzipped): **run `./gradlew exportVisions` after changing `OrganicGen`, a star, `styleOf`, `VisionCast`, a prop's art or the sprites** (a test compares them).
- **Blueprints**: `shared/src/commonMain/resources/vision_blueprints/<vision id>.json` overrides `OrganicGen`, tileset and Guardian for that star in the next build. `:shared:embedVisionBlueprints` writes them into Kotlin
  (`VisionBlueprintFiles`), so nothing is fetched. None ship: a named Vision's place is permanent, so laying one is a decision. A faulty one is ignored for the generated ground, and `Session77Test` says what is wrong.
- `domain/VisionBlueprint.kt` (format, `parse`, `faults`: everything walkable from the spawn round solid props) → `Vision.laid(blueprint)` → `engine/BlueprintGround.kt` (`OrganicMap`, props, `VisionExtras`: slag, bog, traps, vents, shrines,
  chests). `StarChart.grown` is the 68 as generated, `visions` with blueprints. **The editor repeats three things in JavaScript: change them together**: `OrganicArt`'s painter, `faults`, and `drawObstacle`'s sizes (in `catalog/VisionCatalog.kt`).
- A Vision's own shrines and chests have ids from `VisionExtras.IDS` (10 000) up: they index no campaign list, so guard any new lookup by chest or shrine id.
- Not placeable: Wardens, Wanderers, summons, Vespera, Act bosses other than the ten Guardians, and the Star-Crown Throne. Version 0.77.

## Session 78: per-Act pacing in the balance bot and its report (`Session78Test`)
- **`sim/ActTimes.kt`**: the clear time, share, levels, deaths and flasks of each Act (`CampaignBot.leg` → `Leg`), of the Rift detour and of the Act IV after it: `ACT PACING` in `balance.txt`, `pacing` in the JSON, section 5 of the PDF.
  An Act runs to its last quest's reward. Everything counts, lost attempts, levelling up again and helped fights too, but **no walking, towns or talk: compare Acts with it, don't quote it as play time**.
- 15 campaigns a build, mean (median): Act I 14:38 (13:39), Lv 1 → 20; Act II 5:20 (4:53), → 35; Act III 4:40 (4:14), → 42; Act IV 9:29 (7:18), → 47; whole 34:06 (32:54). Tiers 1–4 take 1:58 and leave Act IV at 6:21 (5:26): whole 32:56 (33:05).
  Act I has 3.7 of a campaign's 4.1 deaths (the Moles: over 10, at the Abbot above all). The bears' slow fights with Aurelion, and the levelling up again after losing, make Act IV's long tail (47:44 at worst).
- Version 0.78.

## Session 79: quest XP, the Runesaw Halls, the Gilded Mews, sawblades and brick walls (`Session79Test`)
- **Quest XP**: every main quest pays `Progression.turnInXp(level)`, 42 % of the level a hero stands at by then (rule: 35–50 %). A new quest uses it too. Side quests keep their own figures.
- **`engine/ActPressure.kt`**: per Act, what the campaign's creatures get over their table lines: health, damage (`bosses`: a quarter of it for a boss's own blows; `slams`: hardly any for attacks sized on the hero's Max HP,
  which the bot dodges and a person may not), XP, and `slack` (levels of over-levelling that still pay in full). Rifts and Visions ignore it. **Tune an Act here, not in the table.**
- **Two chapters**: the Runesaw Halls (Act II, Quest VII, Lv 25–27, between the Galleries and the Mycelium: three Rune-Brakes, each stopping a pair of blades, and Hrungar) and the Gilded Mews (Act III, Quest XIII, Lv 36–38,
  between the Belfry and the Summit: three Sun-Standards and Ysolde). Later quests are renumbered (Act II ends with X, III with XIV, IV with XVII). They lie **east of the Observatory** on the map (`HALLS_X`, `MEWS_X`), so a
  "this far east is Act IV" check must rule them out. A save already past them keeps its gates open and is offered the quests. Their garrisons are `hallsGarrison()` / `mewsGarrison()`, not `deepResidents()`.
- **Sawblades** (`TrackKind.DWARVEN_SAWBLADE`): always in pairs on parallel slots ~3 tiles apart, each at its own `speed`, always running east to west (the floor cuts the sprite level at its slot; `SAW_SUNK` 0.42). One throws a hero only to the
  middle of the lane between the two. The Vaults keep their Geode-Wheels.
- Abbot Hollowbone is untouched, **by request: do not change his stats, damage or telegraph timings**.
- **Walls**: `ui/DungeonWalls.kt` paints south faces from `ground_wall_bricks.webp` (made by `tools/make_wall_bricks.py`), with the straight-on alcove `SpriteId.WALL_LANTERN` and its light on the bricks.
- 15 campaigns a build, mean: Act I 14:42, Lv 1 → 20, 3.7 deaths (Moles 9.8–11.1, half of them to the Abbot); Act II 8:28, → 34, 0.5; Act III 7:48, → 42, 0.9; Act IV 8:24, → 47, 0.5; whole 39:22. Version 0.79.

## Session 80: the five minibosses' own art (`Session80Test`)
- **Vesper, Hrungar, Gorrath, Aurek and Ysolde** have four poses each (`sprite_miniboss_<name>`, `_attack`, `_cast`, `_phase2`) from `raw_sprites/sheet_<name>.png`; all face right on the page, so none is mirrored. Their Bestiary
  portraits are the resting pose (`CreatureArt.of(type)`).
- **`engine/MinibossPoses.kt`**: a `BossPose` enum each, `TYPES`, and `pick`. At rest they wear phase 2 from half health down (`HURT_AT`). **Looks only, by request: no stat, damage or timing goes with it.** An attack's own pose still shows
  below half. Raised hammers, the raised axe and Vesper's lantern are wind-ups; Gorrath's shield and Ysolde's falcon call have their own.
- The elite ring, shadow and health bar are placed by the resting pose, so they hold still through the others.
- Slicer: `THIN_PAGES` thins near-white grain and faint shadows at a white page's rim.
- Sprites live only in `shared/src/commonMain/composeResources/drawable/`, which the APK and both web editions are packed from (`app/.../drawable-nodpi` has been empty since Session 24).
- The Vision editor lists only what a blueprint may lay, and minibosses aren't among it, so `exportVisions` leaves the catalog as it was. Version 0.80.

## Session 81: the Bestiary on upright phones
- **`BestiaryTab`** stacks under `NARROW_MODAL` like the Pack, the stash, the merchant and the forge: the list (four cards a row) over the chosen creature's page. Wider drawers are as they were. Checked by `ONLY=bestiary` in the mobile check.
  Version 0.81.

## Session 82: straight ladder climbs in the balance bot, and the drawer's tabs on upright phones (`Session82Test`)
- **Telemetry only: no stat, scaling, loot rate or balance number was changed.** The campaigns, detour and pacing play out exactly as in v0.79.
- **`sim/LadderClimb.kt`**, `CampaignBot.climb`: from the end of Act IV two more bots take the same hero up the Rift ladder and the Star Chart, one cleared map a tier, up to 3 tries a tier, then the climb is over. Plain Crests and lenses are handed
  out (Rift Tiers 1–4 roll their usual 2–3 mild modifiers). `craft` uses the orbs found on the climb, and only there. `STRAIGHT LADDER CLIMBS` in `balance.txt`, `climbs` in the JSON, section 6 of the PDF.
- A second bot must start from **`g.saveState()`**, not `g.hero`, whose `nextItemId` is stale (items then share ids). The Rift detour still starts from `g.hero`: fixing it will move section 4's figures.
- 15 campaigns a build: **all 180 climbs of each ladder clear Tier 15, and no build struggles anywhere.** Tries won: Rifts 100 / 100 / 100 / 99.8 % (T1–4, 5–8, 9–12, 13–15), Visions 100 / 99.7 / 99.9 / 99.3 %. A cleared Rift takes 0:22, 0:19, 0:19, 0:37, a Vision
  0:41, 0:40, 0:49, 1:18. Heroes go from Lv 47.0 to 48.0 on Rifts and to 50.0 on Visions. `--humanReaction` (3 a build) tops out as well.
- **Drawer tabs**: under `NARROW_MODAL` they carry `DrawerTab.short` names and share the line out by length, so all five always show; wider drawers are as they were. The hook has `drawer`; checked by `ONLY=tabs`. Version 0.82.

## Session 83: ladder climbs on crafted Rare maps (`Session83Test`)
- **Telemetry only: no stat, scaling, loot rate or balance number was changed**, and the campaigns and plain climbs play out exactly as in v0.82.
- `CampaignBot.climb(ladder, kind)`, `CampaignResult.rareClimbs`: from the same moment two more bots climb both ladders on Rare Crests / Star-Lenses of 4 modifiers (`rareMods`: `RiftCrests.crafted` with Chaos, any of the twelve, afresh every try), up the same
  stars. **Rift Tiers 1–4 take no Crest, so there both climbs are the same runs.** Side by side in `balance.txt` and section 6 of the PDF, with the lost tries by modifier; `rare` and `modifiers` in the JSON.
- 15 campaigns a build: **every build still clears Tier 15 and none has a wall**: Rifts 180 of 180, Visions 179 of 180 (one Cat Deadeye Hawk stopped at Tier 5). Tries won, plain → Rare: Rifts 100 → 100, 100 → 99.0, 100 → 99.9, 99.8 → 98.4 %; Visions 100 → 98.8,
  99.7 → 97.3, 99.9 → 98.8, 99.3 → 98.0 %. A Rare map takes about 20–45 % longer. Reflect is the deadliest modifier (3.2 % of its tries lost), then -35 % Resistances (2.1 %); a Warlock's spells aren't reflected.
- Bot fix: a hero who fell while catching a breath before a Vision's Guardian was counted as having won (the folded-away Guardian isn't `alive`). Version 0.83.

## Session 84: the farming benchmark, and Tiers 5–15 lean harder (`Session84Test`)
- **`engine/MapPressure.kt`**: a Rift's or Vision's tier multiplies its creatures' health, blows and slams (`Enemy.pressure`, set wherever a map's creatures are sized; Vane's mirrors and clones share it). Nothing at Tiers 1–4 and in the campaign,
  then `((tier - 4) / 11)^1.3` of the way to Tier 15's peak: Rifts ×1.8 / 1.6 / 1.3, Visions ×3.4 / 2.8 / 1.4. Slams grow least, so a hero in endgame gear lives through one. XP, loot, levels and the campaign are as in v0.83. **Tune the ladder there** and rerun the benchmark.
- **`sim/Farming.kt`**, `CampaignBot.farm`: from the end of Act IV one more bot farms 40 maps of Tiers 8–12 (Rifts and Visions by turns, modifiers at drop odds, all stars lit), living on what drops. After 0, 15 and 40 maps fresh copies of it try 4 Tier 15 maps of each
  kind. `FARMING BENCHMARK` in `balance.txt`, `farming` in the JSON, section 7 of the PDF. `BalanceSim.play(farm = false)` skips it in tests of other things. `BuildPreset.power` = the sheet's damage × staying power (geometric mean).
- 15 campaigns a build, Tier 15 won after 0 → 15 → 40 maps: **plain Visions 0 → 59 → 90 %, Rare Visions 0 → 37 → 69 %**, plain Rifts 45 → 98 → 100 %, Rare Rifts 22 → 90 → 99 %. Lv 47.0 → 49.2 → 50.0, iLvl 38.7 → 46.5 → 47.2, power 100 → 218 → 292.
  **The fresh hero's 0 % was asked to be 10–35 %, and no pressure gives that with the other two**: 15 maps more than double a hero's power, so whatever holds them to 60 % shuts a fresh one out (v0.83's own numbers were 44 → 97 → 99 %).
- A straight climb gears up on the way, so it still tops out: plain Star Chart 162 of 180 (74 % of Tier 15 tries won), Rare 121 (44 %), plain Rifts 180, Rare Rifts 172. Weakest at Tier 15: the Bulwark-Vanguard Hybrid and the Berserker. Version 0.84.

## Session 85: frame pacing for the battery (`Session85Test`)
- **No stat, timing or balance number was changed.** `ui/FramePacing.kt` holds the rates. `runFrames` plays at 60 a second at most (`FrameLimiter`, even at 75–240 Hz; every frame of a 60 Hz display), on both platforms; `MainActivity` also asks a faster
  screen for its 60 Hz mode at the resolution it has.
- **`AppState.resting`** (paused or any modal): `frameTick` stands still, so world, minimap and cooldowns aren't drawn. `onFrame` still runs every 100 ms for saves, toasts and the HUD, and at once after a touch or key (`stir`); a changed hero redraws the world once.
  The first frame after a rest is an ordinary 1/60 s one.
- **Nothing may animate by `rememberInfiniteTransition`**: it redraws the whole window at the display's rate. Use `rememberAmbientClock` (15 a second, all on one beat: title, creation, dialogs, drawer, Star Chart); the HUD's portrait runs on the world's time.
- `focusLost` (Android's `onWindowFocusChanged`): the notification shade or another window pauses the game. The web still pauses only when its tab is hidden.
- Whole-view gradients are a `veil(...)` built once and laid with `drawVeil`. The world's `TextMeasurer` keeps 128 layouts (the default 8 was too few). The web hook has `tick`.
- Emulator, CPU of one core, v0.84 → v0.85: title 19 → 14 %, drawer 38 → 22 %, paused 36 → 4 %, shade 34 → 3 %, town 38 → 37 %. **Combat is unchanged and depends on the spot**: 43–48 % on the straight road, 68–73 % at the bend east of town in both versions, as
  the winding paths are tessellated anew each frame: compare builds only at the same spot. Caching the campaign's ground as `OrganicGround` does is the next saving. Version 0.85.

## Session 86: the campaign's ground in ready-painted squares (`Session86Test`)
- **No look, stat or mechanic was changed.** `ui/CampaignGround.kt`: grass, trails, cobbles, dungeon and cavern floors, canals, wall faces, the citadels' masonry and the waystones' daises are painted once by `paintGround` (the old strokes, moved, not redrawn), in squares of
  512 px at the screen's own scale, and laid pixel for pixel (`GroundGrid`: the ground snaps to whole pixels, at most half a pixel off; the sprites don't). `GroundSquares`: 3 painted a frame, then those within 192 px ahead one a frame; while more are missing the ground is
  drawn stroke by stroke for that frame, so there is never a hole. About 50 MB more native memory at 2400 × 1080.
- **`paintGround` may not depend on time, the hero or anything that isn't in the cache's `Key`.** `World.groundVersion` goes up when a gate closes or opens, the canal drains or fills, or a Rift or Vision is carved: **a new thing that changes a tile must raise it.** Its zone
  questions go by the *view's area*, never by `cam.center`: a square on a border has its middle in the next region.
- `BogPools.at` remembers each cell (`BogPools.Found`, by ground version, obstacles, NPCs and traps); `find` looks afresh. **The puddles themselves are still drawn each frame**, as they lie over hexes, wards and firelight; so are the daises a fire shines on
  (`World.firelitWaysides`).
- `ImageBitmap.settle()` (expect): on the web an unfinished-looking bitmap is copied and uploaded again at every drawing, so call it on a picture that is done.
- Emulator, CPU of one core, mean of 3, v0.85 → v0.86: bend east of town (64, 20) 56 → 32 %, straight road 41 → 33 %, walking it 44 → 32 %, town 41 → 33 %, Sunken Abbey 35 → 31 %, Foundry 37 → 31 %. Against v0.85's strokes in 1,265 views of every region, 5 pixels in a
  million differ by more than 8 of 255 (edges' anti-aliasing). Headless Chromium (Wasm, 1280 × 720): town 41 → 60 fps, walking the Hollow 50 → 58. Version 0.86.

## Session 87: 30 frames a second in an idle haven, and the S23 audit (`Session87Test`)
- **No stat, monster or balance number was changed.** `GameEngine.tranquil`: in a haven (`inHaven`: hubs and sanctuaries), no blow or cast in the last second, nothing in the air or on the ground, no idle creature within 9 tiles, no roused one within 18. After 3 s of that
  without input `GameViewModel.idling` turns on: `FrameLimiter.idle` plays every 33 ms. **`stir()` (every touch and key) ends it on the spot** and cuts the nap short; so does anything untranquil, at the next frame. A new lasting effect in a hub belongs in `tranquil`; the engine's
  0.05 s `dt` cap is untouched.
- `MainActivity.askForRefreshRate`: 60 Hz in play, the panel's own 30 Hz mode while idling, if it is a seamless switch (`FramePacing.thirtyHz`, Android 12+).
- **Galaxy S23** (Android 17, debug build): 60 Hz locked on the title and in play and combat, 30 Hz 34 ms after idling starts; 60 → 30 frames a second, CPU cycles 1,493 → 848 million a second (-43 %). After a touch the game plays its next frame in 8–17 ms and the panel is back at 60 Hz in
  about 80. **CPU % misleads on a phone** (the cores clock down): compare cycles, `simpleperf stat --app <id> -e cpu-cycles`.
- Audit: landscape is clear of the camera both ways round. Upright (web phones only; the app is `sensorLandscape`): the title has two cards a row, the HUD its four buttons two by two (pause was off the screen), Quest and Chronicle stack (`TwoPanes`). Checked by `ONLY=idle` in the
  mobile check. To try things on a phone holding real saves, build a scratch copy with an `applicationIdSuffix` (**delete its copied `.gradle`**: the configuration cache points back at the repo). Version 0.87.

## Session 88: the Act II and III playtest fixes (`Session88Test`)
- **Sawblades**: a braked one stands in its slot (`TrackTrap.parked`, cold, no sparks). The Root-Vaults have them too, at 5.1 tiles a second and turning 1.5× as fast; `GEODE_WHEEL` is laid nowhere. Every slot runs from rock to rock: `VAULTS_ROCK`, `GALLERY_ROCK` and
  `RunesawHalls.ROCK` are cut out of the rooms after they are laid. **Keep Krag's hall free of anything bigger**: he charges in it.
- **Pendulums swing in place** (2.5 tiles, `cos`, pivot 2.7 up) from an archway of their own: `TrackTrap.posts` are solid (`ObstacleKind.SUN_POST`, never in a Vision), the lintel and beam are drawn by `SpireArt`. On a walkway running across the screen the arch stands at a slant, or it
  would hide its blade. Long sweeps became rows of arches. Art: `tools/make_sun_archway.py` → `raw_sprites/act3_sun_archway.png`.
- **Gates in a north wall stand at the wall's foot + 0.05** (the threshold on the masonry's bottom edge), tested for every one.
- **Movement**: `World.slide` (quarter-tile steps, stops at rock and open sky) carries every knockback and push; `GameEngine.settle` runs after *every* creature's step, `deepChase` included, which used to skip the wall check. A longer jump than `LONGEST_STEP` counts as a blink.
- **Town Portal**: `World.heroPortalHub` = the Act's own hub (Act III the Hearth Outpost, Act IV the Astronomer's Lee); none can be opened inside those two. The Belfry's landing has no hearth, but is still a haven with a stash.
- **`clearedGuards()`**: after a death, guards within an objective's `*_GUARD` radius stay down once it is done; a rest or a region reset brings them back. **Corvus wasn't touched** (`corvusIsLeftExactlyAsHeWas`). Version 0.88.

## Session 89: Corvus's HP, Regals in the campaign, a roaming Warden and a hold (`Session89Test`)
- **Corvus**: `ownToughness` 2 → 1.17, so 102,582 → 60,009 Max HP at Lv 37. His damage, `might`, timings and the 50 % phase are as they were, and Rifts and Visions size him from the table, so theirs is unchanged.
- **Regals**: `OrbCrafting.CAMPAIGN_WEIGHTS` (25 in 206 against 9 in 103, +39 %; the share comes off Transmutation and Alteration, no more orbs than before). `GameEngine.campaignOrb(zone)` picks it for creatures, champions, minibosses, chests, caches and
  wanderers of Acts I–III. The Acts' bosses, crates, side quests, Act IV, Rifts and Visions keep their own tables.
- **Quest IX is a hunt**: Gorrath walks `Deepdelve.WARDEN_ROUND` (`Enemy.round`: any creature can be given one; its home moves with it, and it is awake while the hero is in its zone) with the **Amber Relic Key**, shown on both maps (`relicKeyAt`). His
  fall opens the archway. The three Chrysalis Seals are gone; `EnemyType.AMBER_CHRYSALIS` stays only because saves name it.
- **Quest XIII is a hold** (`engine/StandardHold.kt`): one Great Sun-Standard in the jess yard. Clear the yard, then stay within 6 tiles for 45 s of winding while three waves come (2.5× as fast with nobody left standing). Death or leaving the yard starts
  it over; nothing of a hold is saved. Its ten falconers are a pool at the very end of `enemies`, `minion`s without loot.
- **Saves**: `sealMask` and `standardMask` keep their places in `act2=` / `act3=`, and 7 still means done. 1 to 6 (part-way through the old objectives) now counts as not done. Version 0.89.

## Session 90: the Sunsworn at the Great Sun-Standard, and the Berserker's thirst (`Session90Test`)
- **Quest XIII's last wave** comes at 25 s (was 30) with two fixed Rare champions among it (`StandardHold.SUNSWORN`, `Sworn`): a quick Sunsworn Bell-Warden from the north and an Arcane Sunsworn Falconer from the south. `Enemy.blowShare` / `slamShare` (1 for everybody
  else, set anew by `callFalconers`) size them. **Their weight belongs in the telegraphed toll (3×), not the plain swing (1.3×)**: at 1.8× the swing felled a 999 HP cat from full, and no help could save it. The Falconer's stars go out when the colours fall.
- Bot, 10 campaigns of all 12 builds: 88 % hold at the first try (it was 100 %), 0.27 deaths, all of them in wave 3, 98 % without help. The Moles still find it easy: they kill from afar.
- **Bloodthirsty Vanguard** (`mk2`): Life on Hit 4 → 7. The Berserker's Act II–III deaths were real (2.53 over 60 campaigns, mostly Act III packs with an Arcane champion, not Vespera or Corvus); 1.10 with it, before the new hold. It is long-tailed (one campaign
  in ten holds most of the deaths), so **judge it by 60 campaigns, not 10**. The Bulwark-Vanguard hybrid has the Keystone too.
- `balanceSim` prints a QUEST XIII table, deaths by Act and what felled the hero in packs. No boss was changed. Version 0.90.

## Session 91: a closer camera on upright screens, and a fresh balance report (`Session91Test`)
- **Camera**: `Camera.unitFor(width, height)`. Taller than wide, the old 27-tiles-across unit is multiplied by `uprightZoom(height / width)`: 1 at a square, 1.55 at 1.6, 1.65 from 2.4 on, without a jump. 360 × 800 is 1.63 × (21.7 px a tile, 16.6 tiles across). Any view at least as wide as tall
  keeps v0.90's unit to the bit. **An upright view reaches only 8.3 tiles to either side**, so think of portrait when a telegraph starts farther off.
- `tools/test_mobile_web.mjs`: `visit` steps aside when the hero is caught on the campfire and clicks short of someone behind the hotkey bar (a click walks in a straight line; the merchant's check failed on v0.90 too).
- **Balance report** of v0.91 (15 campaigns of all 12 builds, 2,866 boss attempts, 42 pages; no rule of the game was changed). Corvus (60,009 HP) falls 94 to 100 % of the time in 17 to 39 s. Tier 15 after 0 / 15 / 40 farmed maps: plain Visions 0 / 60 / 90 %, Rare 0 / 35 / 72 %, plain Rifts
  41 / 99 / 100 %, Rare 19 / 92 / 99 %. Quest XIII is held at the first try 88 % of the time, and all 41 deaths there came in wave 3. The Berserker dies 2.13 times in Acts II and III, 16 of its 32 deaths in one campaign. The PDF has no table for Quest IX or XIII: Quest XIII's is in `shared/build/reports/balance.txt`. Version 0.91.

## Session 92: an Arcane orb strikes once (`Session92Test`)
- **The bug**: a champion's homing orb (`HazardKind.ARCANE_ORB`, the Sunsworn Falconer's stars too) was a drifting ground hazard that pulsed every 0.9 s for its whole 6 s, so one that caught the hero sat on them and struck again and again.
- **Now** it is spent at the first touch, in the same frame, like a bolt: one blow of the same size (`ORB_DAMAGE` 1.2), a violet burst (`FxKind.SHADOW_STEP`, which doesn't shake the screen). A dodged or blocked one is spent too. A wall, trunk or pillar
  (`World.blocksProjectile`) bursts it harmlessly; otherwise it fades after its 6 s. `Champions.ORB_PULSE` is gone; interval, speed, reach and damage are as they were.
- The other star and orb shots (`ASTRAL_BOLT`, `VOID_BOLT`, `STARFALL`) already struck once.
- Bot, 10 campaigns of all 12 builds to the end of Act III: orbs felled the hero 5 times in Acts II and III (v0.91: 100 times in 180 campaigns), and Quest XIII is held at the first try 96 % of the time (88 %), so **its last wave is milder than Session 90 tuned it**; nothing was
  retuned then (Session 93 did). Version 0.92.

## Session 93: no stash in the Belfry, and Quest XIII's last wave tightened (`Session93Test`)
- **Belfry**: the Mid-Spire Landing's stash is gone (Session 88 took its hearth); the landing stays safe ground. The other seven stashes each stand by a hearth and keep their ids (3 is unused).
- **Quest XIII's last wave** comes at 22 s (was 25), and one of its plain Falconers is now a second Arcane Sunsworn Falconer, from the north: still five comers, two sources of stars. Both Falconers' `blows` went **down**, 1.5 to 1.35.
  **Add stars, never heavier ones**: from about 1.6 a Falconer's dive fells the lightest Mole (812 HP) from full health. The earlier wave alone changed nothing (97 %), nor did extra crossbows or tougher Sunsworn.
- **Balance report** of v0.93 (15 campaigns of all 12 builds): the hold is won at the first try 87 % of the time (v0.92: 96 %), 0.23 deaths a campaign, all 42 in wave 3. The Vanguard bears find it hardest (Berserker 67 %, 0.73 deaths; Hybrid 73 %). Tier 15 after 0 / 15 / 40
  farmed maps: plain Visions 1 / 67 / 93 %, Rare 0 / 41 / 78 %, plain Rifts 47 / 98 / 100 %, Rare 24 / 94 / 98 %: a little kinder than v0.91's since orbs strike once. No boss or drop rate was changed. Version 0.93.

## Session 94: Endgame Masteries and the Build Suggestions (`Session94Test`)
- **Masteries** (`PassiveTree.masteries`): three a class of eight ranks, one for damage, one for staying power, one to sustain. Each is a leaf in a gap of the ring at the class's home corner and opens with a Capstone (`requires`). A hero sees, and can take, only
  their own: draw and test with `nodesFor(heroClass)`; `nodes` / `links` stay the 48 shared ones. Ids (`cat1`..`bear3`) are saved, never rename. The only refund is the respec, which takes them too.
- A rank is worth **2.5 to 4.5 % of what a Level 46 sheet deals or can take**, which `Session94Test` works out (a Mole's Spell Power reads 7 % because theirs stands near +310 %). There are no resistances or boss damage in the game, so none here.
- New `StatKind.MAX_HP_PCT` (`Stats.maxHpPct`), applied to the whole of Max HP in `Progression.stats` as % Armour is. No item rolls it.
- **`domain/BuildGuide.kt`** holds the 12 builds' passive order for the game *and* the bot (`BuildPreset` reads its `path`): change it there. Core until Level 36, then Masteries 8 + 6. The panel is the Passive Web's **Builds** button: pick a build, its next node glows green
  and one button takes it. The choice isn't saved (`GameViewModel.guideId`).
- On the canvas: `WebLayout.badge` places a rank badge, `NamePlates` keeps names off nodes and badges (one with no room is left out; the pane has it). `ONLY=masteries` in `tools/test_mobile_web.mjs` plays it all.
- **Bot**, 30 campaigns of all 12 builds on fresh seeds, v0.93 → v0.94: Aurelion won 88 → 92 % of attempts and mostly sooner, Ysolde 91 → 93 %, the rest level. Tier 15 Visions after 0 / 15 / 40 farmed maps (10 campaigns): plain 1 / 67 / 93 → 1 / 69 / 90 %, Rare 0 / 40 / 77 →
  0 / 44 / 71 %, no more than chance. **10 campaigns can't tell such changes apart** (Aurelion read 96 → 90 % there). `Session64Test`'s pack threat is the brake on the Mole's damage: at 8 % Spell Power and 4 % Cast Speed a rank it failed, so it is 7 and 3.
  Version 0.94.

## Session 95: four towns, and Rifts and Visions announced (`Session95Test`)
- **`World.isTown` / `GameEngine.inTown`**: Oakhaven, the Lantern-Hold, the **Hearth Outpost** and the **Astronomer's Lee** (the last two are corners of a region, so `Zone.safe` is false there; `townName` names them for the tracker). In a town: Sell from the Pack
  (only Oakhaven let you before), no skill but the dash (the Outpost and the Lee used to let a hero strike out of them unharmed), and the hearth's full warmth. The other sanctuaries stay `inHaven` only: use `inTown` for a town's rules, `inHaven` for safety.
- Each new town has a trader and a smith (`TRADER`, `SMITH`, `TOWN_PROPS`; ids 2 and 5, as their hearths). `Npc.keeperName` names every town's own, in the dialogs too. The Lee is five rows deeper (y 85) to hold them. `plateLift` has the plates' heights; the test checks that none
  overlap on 1280 × 720 or 360 × 800, so **run it after moving or adding a townsperson**.
- **`domain/Unlock.kt`**: Rifts (Solarius's fall) and Visions (Aurelion's) each get one banner and toast, after 6 quiet seconds, saved in `heralds=`; an old save that has closed a Rift or a Vision isn't told. The gates are Session 75's: **Abbot Hollowbone and Act I open no Rift**
  (Tier 1 is Lv 38). The toast that said so when the Crown was reforged is corrected, and the Elder, the two stations' buttons and the Chronicle say what opens when.
- `ONLY=town` and `ONLY=news` in `tools/test_mobile_web.mjs` play both in the browser.
- **Balance report** of v0.95 (15 campaigns of all 12 builds, the first with the Endgame Masteries; no stat, monster or drop rate changed this session): Aurelion won 93 % of attempts, Quest XIII held at the first try 91 %. Tier 15 after 0 / 15 / 40 farmed maps: plain Visions
  1 / 70 / 93 %, Rare 0 / 46 / 75 %, plain Rifts 58 / 99 / 100 %, Rare 31 / 94 / 98 %. Version 0.95.

## Session 96: every way out says where it goes, and the Lee has both stations (`Session96Test`)
- **Portals**: `Session96Test` holds the table of every way out and where it must lead; a new portal kind needs a row there, a `plateLabel` branch and a place in `WAYS_OUT` (`WorldRenderer.kt`). Plates read "X — Place"; one that would lie under the HUD or off the top hangs
  below its portal. New: the Star-Crown's arch (to the Lee) and the Summit's (to the Hearth Outpost) open once their master falls, and Krag, Vespera, Corvus, Aelira and Malakor leave a golden portal to their Act's hub (`GameEngine.updateBossPortals`; gone when they are back).
- Those new portals are `NpcKind.airy`: **nothing is pushed off them**, because any body beside a boss's loot shifts every seeded campaign (it did, by a sixth of a tile). `balanceSim` stays v0.95's.
- **`mapHome`**: a Rift or a Vision leads back to the town it was opened in, by its portal, a death or a reload alike. Oakhaven's Astrolabe is in the north-west corner now, far from the Rift Stone; the **Astronomer's Lee**, four rows deeper to the north, has one of each (id 5).
  Use `world.riftStones` / `astrolabes`, never one position.
- **Regal** takes any Magic map, of one modifier or two, Crests as well. **`ChartState.magic` / `rare`**: a star's best completion, `chart=n;lit;star:M|R`, additive; a Rare one counts as Magic and stars lit before are Plain. All 68 Rare come to +13.6 % quantity and
  +6.8 % packs, **in Visions only**; it is earned, never spent. `GameEngine.chartBonus = false` keeps the balance bot's Visions without it.
- The Star Chart's pane pins its head and its orbs; only the middle scrolls, and a six-modifier lens fits without it at 1280 × 720. `tools/test_star_chart.mjs` plays it (`regal`: in the Lee). On an upright phone a banner sets a long title smaller; a toast has two lines, about 80 letters. Lyra, the Elder and the banner say that Aurelion's fall opens Rift Tiers 5–15 and the Visions, and where. Version 0.96.

## Session 97: the map sustain curve, Star-Offerings, three into one and the endgame guide (`Session97Test`)
- **Odds** (`RiftCrests.mapOdds`): base × (1 + J/100) × (1 + chart) × the tier's resistance (−4.5 % a tier above Rift 5 / star 2, never under 35 %), cap last. Rift Guardian 16 % Crest (× 1.25 Empowered, cap 75), 28 % Lens (85); Vision Guardian 24 % Crest (80), 34 % Lens (85).
  Climb: Rift 6 % + 0.22 × J (+8 Empowered, cap 45), Vision 12 % + 0.22 × J (cap 50). **A first star no longer leaves a sure lens**; Aurelion's first keys and the net (100 % Lens with no Vision cleared and no Lens held) stay. A dark star joined to the Vision weighs 3 × another dark one.
- **`ChartState.mapBonus`**: +0.8 % a star completed Plain (Tiers 1–3), Magic (4–7) or Rare (8–15), up to +54.4 %, for Crests, Lenses and Offerings **in Rifts and Visions alike** (0 for the bot). The chart's quantity and pack bonus stays Visions-only.
- **`StarOffering`** (`domain/StarChart.kt`; ids are saved, append only) lives in `HeroState.starOfferings`, not in the bag, and burns only in `openVision`. They are found and used up, so "no points, perks or upgrades" still holds. New random streams: `offeringRandom`.
- **`domain/MapSynthesis.kt`**: 3 → 1 of the next tier, plainest first, the result Normal; the button asks twice when a Rare would go. A Crest on the altar is replaced by the new one.
- **UI**: the tray lies under the sky from 760 dp wide, else in the pane (`StarChartDialog`); its hint keeps two lines so nothing moves. `EndgameGuideDialog` lies over either station, opens once (`endgameGuideSeen`, key `guide`): **a browser test seeds `guide=true`** or meets it.
- Simulated from Aurelion on, 60 heroes, 400 maps: plain maps end at 25 stars and spend 155 on free Rifts, four-modifier ones reach 53 stars, six-modifier ones 62 within 200. `tools/test_star_chart.mjs` plays tray, guide and both syntheses (`WALK=tray|three`). Version 0.97.

## Session 98: Attuned Stars, the Orb of Starfall and the Sundered Guard (`Session98Test`)
- **`AttunedStars`** (`domain/StarChart.kt`): 1 / 2 / 3 lit stars at 20 / 40 / 60 lit, each × 3 in `StarLenses.weight`. `HeroState.attunedStars` has them by `StarChart.index`, the save (`attuned=`) by id. Free to change, so still nothing to spend on the chart.
- **`CraftOrb.STARFALL`** (`domain/Starfall.kt`), on Rare maps only: Supernova 25 % (+2 modifiers, so up to 8; +30 J, +25 quantity), Ascension 25 % (+1 tier; at Tier 15 `ZENITH`, new modifiers), Unchanged 30 % (+15 J), Void-Fracture 20 % (6, ≥ 3 brutal, J × 2). The map's
  `fate` (saved as a third field, `15:MODS:SUPERNOVA`; append only) makes it `starSealed`. `ZENITH` has `RiftPlan.power` 1.25: **read a modifier's number through `plan.mult` / `curse` / `labelAt`**, never its constant alone. An ascended lens shows another star.
  Odds: Vision Guardian 10 %, Rift Tiers 5–15 6 %, both × (1 + J/100); Aelira, Malakor, Aurelion 12 %. Own stream `sealRandom`. The bot never uses one.
- **`RiftModifier.SUNDERED_GUARD`** was `LESS_RESISTANCE`, which did work (35 % off Armour, Damage Reduction and Block) though no hero has resistances. Now Armour × 0.75 and Block −10 points, Damage Reduction in full; `RiftModifier.saved` reads the old name. Its Juice is as it was.
- **UI**: `JuiceTag` turns gold on violet from J 80 (`HIGH_JUICE`), `SealedBadge` stands where a sealed map's orbs were, the tray has `StarOffering.summary` in one line. `WALK=starfall` in `tools/test_star_chart.mjs`. Version 0.98.

## Session 100: v1.00, one layout everywhere and the Guardians of Tiers 11–15 (`Session100Test`)
- **Every Vision is the same place on Android, Wasm, JS and in the editor**: 58 of 68 differed between the web editions. Causes: Kotlin/JS doesn't round `Float` sums to 32 bits, every platform has its own sine, and the caverns' spanning tree drew random numbers inside
  `sortedBy`'s selector, so the platform's sort decided how often. `OrganicGen` now reckons in `Double` with `engine/SureMath.kt`'s own sine, and everything it lays lies on a 1/32-tile grid. No tile layout is quite v0.99's; the shapes, wings and rules are.
- **Packs are the star's own** (`VisionCast.rolls`): creatures, numbers and places come from its seed, a stream per camp, the same on every visit. Which packs are champions is still rolled by the visit.
- **`VisionPrint`**: five hashes a star, kept as `prints` in `tools/visions_catalog.json`, checked by `Session100Test` on the JVM and by `tools/test_vision_layouts.mjs` (`froddom.visions()`) in both web editions. The catalog writes places to five decimals, so a Vision laid from it is exact.
- **`MapPressure.guardian`**: a Vision Guardian has 12 / 15 / 18 / 20 / 22 % more Max HP and harder told attacks at Tiers 11–15. Plain blows, its packs, those it calls, Rifts, Tiers 1–10 and the campaign are as they were.
- `versionCode` is major × 100 + minor (1.00 → 100): the old rule, the digits after the dot, gave 0. The 85 sheets in `raw_sprites/` stay: they are the slicer's sources, and tests read them.
- **Measured** (10 campaigns of all 12 builds, v0.99 → v1.00, the bot's 0.25 s): the campaign and the straight Rift climbs are the same line for line. Straight up the Star Chart to Tier 15: plain 112 → 112 of 120 climbs, crafted Rare 104 → 99 (10.4 → 9.9 of 12 builds; Cat Deadeye Hawk
  8 → 4 of 10). Tier 15 tries won: plain 80 → 75 %, Rare 68 → 66 %. **84 to 98 % of the lost Tier 15 tries end before the Guardian is met**, so its strength moves the ladder little: the packs do (`MapPressure.VISION_PEAK`). One campaign a build says nothing here: 8 or 11 of 12 is chance.

## Session 99: the six Vision Realms, wings and Waystone Pads, six Guardians, lens badges (`Session99Test`)
- **`VisionRealm`** (`domain/StarChart.kt`): every star names one; `realm.tileset` is its ground (the eight older tilesets stay for blueprints), `VisionCast.creatures(realm)` its four, `realm.guardian` its own Guardian; ten stars keep an old one.
  The 30 new `EnemyType`s are in `Zone.STAR_VISION`; the 24 creatures have a campaign creature's habits through **`RealmKin.of`** (use it, not the type, in an AI `when`).
- **`engine/VisionGuardians.kt`** has every number and pattern of the six fights (`VisionGuardianFight`: two attacks each, `first` / `second`) and `GuardianPose`; `GameEngine.guardRealm` / `realmAttack` play them on `realmRandom`; `ui/RealmArt.kt` draws them.
- **`OrganicGen.vision`** is 146 × 128 with 2 or 3 `wings`, joined by a causeway each **and** a pair of `WaystonePad`s, so all of it can still be walked; pads are only short cuts (a blueprint's island may be reached by pad alone). `updatePads`: 0.4 s, and never the pad you were set on until you step off.
  `GroundStyle.deep` is the water, chasm or void between wings, repeated in the editor's `depths`.
- **Blueprints**: optional `"realm"` and `"pads"` (`VERSION` still 1). Without a realm the tileset's old creatures come. The editor has a Realm list, a Pad marker that links pairs, and the Guardians' four poses.
- **Lens badges**: `ChartState.todo(id)` → `StarTodo` (NEW ★, ★+, none once Rare), drawn by `ItemTile` and the lens's card from `LocalStarChart`.
- **Chart**: names break only at spaces (`wrapAtSpaces`); under 330 dp the pane scrolls whole above Open Vision, tray first; the camera reaches stars that drift past the outer lanes (`DRIFT`).
- The 12 sheets go through `SOFT_PAGES` in the slicer (`--only <sheet>`). Quick look in a browser: `:shared:wasmJsBrowserDevelopmentExecutableDistribution` takes half a minute, the real one five. Version 0.99.

## Session 100: v1.00, one layout everywhere, and the Guardians of Tiers 11–15 (`Session100Test`)
- **A Vision is the same place on Android, Wasm, JS and in the editor.** `OrganicGen` and `VisionCast`'s props and packs reckon in **`engine/SureMath.kt`**: `Double` only (Kotlin/JS doesn't round `Float` sums), its own `sin` / `cos`, results on the 1/32 `grid`.
  Keep it so: no `Float` sums, no `kotlin.math` sine, no hash order, and **never a random draw inside `sortedBy` or a comparator** (the platform's sort decides how often it is asked).
- A star's packs (kinds, numbers, places) come from its own seed, `VisionCast.rolls(v, camp)`, on every visit; champions are still rolled by the visit.
- **`VisionPrint`**: five hashes a star (`floor-ways-packs-props-dressing`), kept as `prints` in `tools/visions_catalog.json`. After a wanted change run `exportVisions`, build the web, then `node tools/test_vision_layouts.mjs [folder]` (both editions, from a dir with
  `playwright-core`; it reads `froddom.visions()`).
- **`MapPressure.guardian(plan)`**: +12 / 15 / 18 / 20 / 22 % Max HP and told attacks for a Vision Guardian of Tiers 11–15. An attack told beforehand and sized by plain damage uses **`Enemy.feat`**, not `damage`; what a Guardian calls gets `pressure.pack`.
  Straight climbs that clear a Rare Tier 15 went from 10.4 to 9.9 of 12 builds only: most lost tries end in the packs, so **the ladder's lever is `VISION_PEAK`**, judged by 10 campaigns, not one.
- `versionCode` = major × 100 + minor. `raw_sprites/` is the slicer's committed source and tests read it: not scratch. Version 1.00.

## Session 101: one projection, Twin-Isles, and playing on under an overlay (`Session101Test`)
- **Everything drawn goes through `Camera.sx` / `sy`, whose origin (`left`, `top`) is a whole pixel.** Ground squares lie at `left + round(edge × unit)`. Never round a place on the screen by itself, and never draw a layer off `cam.center`:
  that made the floor twitch by half a pixel under the hero, who stands on whole pixels too (`Camera.hero`; `held` keeps them still on the screen). Shake only through `Camera.nudged`. `Camera.trail` is the exact follow for any frame length; one `k * dt` pull a frame made the hero twitch whenever frame times varied.
- Vision and Rift ground is painted in squares of 4 tiles (were 8), one a frame just beyond the view (`OrganicSquares`): a whole row at once stopped the game for 100 to 230 ms every couple of seconds.
- **`node tools/test_vision_walk.mjs [folder]`** (from a dir with `playwright-core`, a minute) walks a Vision in both editions at 1280 × 720 and 360 × 800, compares the ground's pixels with the camera frame by frame, and wants < 0.2 px at the 95th percentile. Run it after touching the
  camera, `OrganicArt` or `CampaignGround`. `froddom.state().cam` is the camera's middle, scale and origin.
- **56 Visions are one landmass and have no pads; 12 are Twin-Isles** (`StarChart.TWIN_ISLES`, two a realm): two islands, one pair of pads, nothing else between them. Keep them rare. `Vision.realmLine` says so in every subtitle. Use `VisionCast.ground(v)`, not `OrganicGen.vision`, which must be told `twin`.
- **Only leaving the screen pauses** (`onStop`; a hidden browser tab). Losing the focus only lets go of the stick and keys, unless `GameSettings.pauseOnFocusLoss` (default off, on the pause menu). Never pause in `onPause`. Version 1.01.

## Session 102: the campaign's living ground and clear nameplates (`Session102Test`)
- **The campaign's ground is painted like a Vision's** (`ui/LivingGround.kt` the tools, `ui/CampaignPaint.kt` what each region is made of): never a flat colour per tile. `GroundPaint.lay` paints all the tones of one texture in a small picture
  (`Tones`, 16 px a tile, soft dabs) and lays the texture over the lot **once**; a texture pass per tone took 150 ms a square in a browser, now 11. So a new tone goes into an existing `lay` of its texture.
- Place everything by `groundHash` / `drift` of world tiles, never a `Random`: neighbouring squares must meet. Caverns and citadels keep their own cut stones under a `grain`.
- `tools/make_meadow_textures.py` writes `ground_grass` and `ground_meadow` (tufts, clover, flowers, leaves, lilies, reeds); the Visions' textures and `OrganicArt` are untouched.
- Ground squares are 256 px, one painted a frame ahead of a walker; a changed `groundVersion` only withers them (`GroundSquares.wither`).
- Every action button reports its place (`Modifier.hud`, `placed`); `HudClearance.aside` moves a nameplate clear of them, 2 tiles at most. The top tracker is up to 540 dp and picks a letter size (`TRACKER_SIZES`) that fits. Version 1.02.

## Session 103: the Celestial Apex (`Session103Test`)
- **Tier 16 is no star.** `domain/Apex.kt` has the way in (all six realm Guardians in the ledger, or 50 lit stars), the odds and `Apex.vision`; it is not in `StarChart.visions`, no lens shows it (`StarLens.decode` refuses it) and
  winning lights nothing. Its plan carries a lens all the same, so it is a Vision to everything that asks; ask `Apex.isApex(plan)` for what is its own, and never `StarChart.linked` / `index` with it.
- `HeroState.apex` (`apex=keys;wins;opened`): Star-Keys, wins (the trophy "Apex Conqueror" is `wins > 0`) and whether the opening was told, which gives the first key (`updateHeralds`).
- `engine/ApexSanctum.kt` lays the Sanctum by whole numbers as a blueprint; its print is in the test, and `node tools/test_apex.mjs [folder]` holds both web editions to it and plays the way in.
- `engine/ApexFight.kt`: Aetherion's Star-Beam, Crown Meteor Slam and (from half health, all 1.15 times as fast) Astral Nova. He is no `VisionGuardianFight.TYPES`: his poses are `ApexPose`, his page `BestiaryKind.PINNACLE`.
  His strength is `MapPressure.APEX`; the bot at human reactions wins 0 / 60 / 88% after 0 / 15 / 40 farmed maps. His key, spoils and pillars roll on `apexRandom`.
- The chart's middle is his node's: `ChartLayout.at(v)` moves the stars out of its way. `tools/make_star_art.py --apex` draws the key and the trophy alone. In the slicer, painted light on a white page goes in `LIGHT_PAGES`. Version 1.03.

## Session 104: paged guides, Screen Orientation, Crown-Runes compared and swapped (`Session104Test`, `RuneSwapTest`, `BuildGuideRoadTest`)
- **Guides**: `ui/GuidePages.kt` (`PagedGuide`, one page at a time, `domain/GuidePager.kt`), the endgame's three pages in `EndgameGuide.kt`, the new player's four in `CampaignGuide.kt`; pictures are drawn on a 360 x 250 `GuideBoard`. A page
  must fit unscrolled at 1280 x 720, 800 x 360 and 360 x 800 (`state().guideOverflow` 0). `campaign=true` is the new player's guide seen: **a browser test seeds `campaign=true` or meets it**.
- **`GameSettings.orientation`** (Auto / Landscape / Portrait): the manifest says `unspecified`, `MainActivity` asks for the chosen one; on the web `html.portrait` is a centred 9:16 frame on wide screens, elsewhere `screen.orientation.lock` is tried.
- **`domain/RuneSwap.kt`**: `delta` is all a swap changes, passives in reach included; `swap` trades places with a rune in the bag or any stash tab, so room is never needed, and `vm.swapRune` saves hero and Shared tab at once. The players' word "Jewel" = Crown-Rune.
- **Build Suggestions**: `BuildGuide.next` can always be taken: a strayed hero is led by the shortest road (`roadTo`, never through a Keystone or a Mastery). Falcon's Eye was always joined to Deadeye Hawk; Dawnblade merely stood on the link, so
  `WebLayout.bend` takes a link round any Mastery on it. The 12 paths are unchanged, and with them the balance.
- **Browser tests press buttons by name**: `Modifier.spot("name")` (`ui/Spots.kt`) puts a button's centre in `state().spots`, gone while scrolled out of sight. `node tools/test_guides.mjs [folder]` (`ONLY=campaign|endgame|turn|runes|builds`, `SIZE=360`) plays all
  of this; `test_star_chart.mjs` scrolls to "Open Rift"; `test_vision_walk.mjs` allows 0.35 px. Version 1.04.

## Session 105: guides seen once an account (`Session105Test`)
- `domain/SeenGuides.kt`, the store's `guides_seen` (`campaign,endgame`), decides whether a guide opens by itself: `vm.guides`, never the hero's `campaignGuideSeen` / `endgameGuideSeen`. `HeroRepository.load` adds what any hero's save says, so **a browser
  test seeds `campaign=true` (and `guide=true`) in any slot** or meets the guides.
- Heroes' saves still carry both flags (`toldTo`, on every save): a backup holds only heroes and the stash (`SaveFile.SAVE_KEYS`), and that is how it tells another device. Version 1.05.

## Session 106: the Jewel Socket's panel in order (`Session106Test`)
- `ui/PassiveWeb.kt`: `socketParts` lists what the panel shows and `SocketDetail` draws it in that order: the set rune and its stats, its lore (`NO_RUNES_HINT`, italic), a rule, "Compare Bag & Stash Jewels", then every loose rune or
  `NO_LOOSE_RUNES`. Add to the panel there, so that the test sees it.
- `ONLY=jewel node tools/test_guides.mjs` plays it with loose runes and with none (spots `socketLore`, `socketCompare`, `socketNone`). Version 1.06.

## Session 107: first-time town hints (`Session107Test`)
- `domain/TownHint.kt`: five hints in priority order (`due` is the rule, `next` the one to show, only `inTown`). The store's `town_hints_seen` holds the names seen, for the whole account: `vm.seenTownHints`. Names are saved: append, never
  rename. `GameViewModel.watchHints` shows at most one, 1.2 s apart; Got It, the quick button or opening the place by hand all mark it seen, leaving town doesn't. The pause menu's "Reset First-Time Hints" empties the set.
- Backups carry it (`SaveFile.ACCOUNT_KEYS`, mirrored in `save_tool.py`); an import only adds to what is seen.
- `RiftState.entered` (a sixth field, `in`): a Rift was stepped into. `lastTier` can't say so: picking a tier at the Stone sets it.
- **A browser test seeds `town_hints_seen`** with all five or a banner may lie where it clicks; `ONLY=hints node tools/test_guides.mjs` plays them (spots `hintAction`, `hintGotIt`, `resetHints`). Version 1.07.

## Session 108: the pendulums' blade, painted anew (`Session108Test`)
- **By request the two kinds use two pictures**: left to right the flat, face-on crescent (`pendulum_blade_side`, 4th cell of `raw_sprites/pendulum_all_4_sheet.png`); forwards and backwards (every bridge) the slanted
  `pendulum_depth_bottom` (1st cell of `pendulum_all_4_iso_sheet.png`), narrowed to lie along its beam. The other cells are unused; both are cut to `BLADE_TILE` 155 px a tile, feet = the ring.
- `TrackTrap.swingAt(time)` (`BladeSwing`: `ring`, `across`, `down`) says how the picture is laid, `drawPendulum` only draws it. One picture all the way: swapping views looked like two blades. `BODY` 1.25 is how thick
  the user wants it, `LEAN_SEEN` keeps the ring in shape.
- **An `oblique` pendulum swings along its slanted beam**, the body that strikes with it (`from` / `to` are no longer what the layout passed): same length, pace, middle, posts and damage; the throw stays along the walkway.
  Laid south to north it leans the other way, unmirrored. The old `sprite_trap_sun_pendulum` stays for the bells' bracket, the chain and an icon.
- `SHOTS=dir node tools/test_pendulums.mjs [folder]` lays out the whole swing of both kinds (`ONLY=js|wasm`, `SIZE=desk|phone`; run the four side by side, half a minute). Version 1.08.

## Session 109: gamepads, and the jewels' panels (`Session109Test`)
- `ui/Gamepad.kt` is pure: `PadState` (sticks past `DEADZONE` 0.18), `Pad.action(button, menu)`, `PadGrid`. `AndroidPad` (fed by MainActivity) and `web/WebPad.kt` (`getGamepads()` each frame) call `vm.onPad`. A hero has four skills, so R1 is the
  basic attack and R2 the dash again. The Cross uses what is beside the hero, unless a foe is within `FOE_CLOSE` 3 tiles.
- **Menus: anything to tap or scroll in `ui/` uses `PadNav.kt`'s own `clickable`, `verticalScroll`, `horizontalScroll`** (same package, so no import; a test looks), or a pad can't reach it. Lazy lists add `padScroll(state)`, canvases `padPoints`, sliders
  `padAdjust`, a new kind of dialog `modalScrim`.
- `vm.inputMode` (TOUCH, MOUSE, GAMEPAD) says whose hints the HUD shows; badges are drawn (`PadBadges.kt`): the web's fonts lack the shapes.
- A jewel's comparison is `jewelComparison` (pure): a stat's change stands on the Selected card, or in red on the Socketed one if the picked has none of it. `low` is a phone held sideways.
- `node tools/test_gamepad.mjs [folder]` plays with a make-believe DualSense alone (`SIZE=360|1280`, `EDITION=`, 40 s). On the emulator: `adb shell input gamepad keyevent 96`, `input joystick motionevent MOVE 0 1`. Version 1.09.

## Session 110: painted Void Fissures, and the pad's town hints and first sound (`Session110Test`)
- `ui/FissureArt.kt` draws the Void Fissures (Astral Causeway, blueprints' `VOID_FISSURE`) from two sheets by `tools/make_fissure_art.py`: `void_fissure` (crack, lit lip) and `void_fissure_vein` (its light, and the ember).
  `FissureLook.of(place)` picks the picture and mirrors it so that the lit lip lies towards the foot or right. Looks only.
- A town hint up (`vm.shownHint`) takes the Cross (its quick button, else Got It) and the Circle (Got It) first: `Pad.answer`. The HUD's own badges leave those two out meanwhile (`vm.badges`).
- Every pad button going down calls `SoundEngine.gesture()`, which opens the web's AudioContext unless muted.
- `node tools/test_fissures.mjs [folder]` walks to two fissures; `ONLY=hints node tools/test_gamepad.mjs` plays the hints and listens for the sound.
- Don't run the tests and the web builds in one Gradle call (8 min, or out of memory). Version 1.10.

## Session 111: the pad's map, ground loot and Hero & Bag (`Session111Test`)
- R3 and Create send the map round `MapView`: CORNER, FULL, HIDDEN (the "Map" tab stays). Over the big map the Circle (`Pad.overMap`) goes back to CORNER, no dash.
- Over 2+ drops in reach L3, a tap of the D-pad's Up / Down (held 0.25 s it walks) and Tab (else the map's) call `GameEngine.cycleLoot`: rarest first, then nearest. `lootPick` is what `interaction()` offers while in reach,
  else the nearest; `vm.lootTarget` gets the cyan border.
- L3 with less to choose from, and the pause menu's button, open Hero & Bag. `AndroidPad.touch` makes a click on a **gamepad's own** touchpad `PadButton.TOUCHPAD`; other trackpads and mice click on.
- `tools/test_gamepad.mjs` plays all but the loot. Version 1.11.
- *(Session 112: L3 no longer goes round the drops; it is always Hero & Bag.)*

## Session 112: the web edition on phones, and L3 (`Session112Test`)
- `index.html` overrides `devicePixelRatio`: touch screens at most 1.75 (Auto), 1.25 (Performance) or their own (High); computers only by Performance. Pause menu (web only, `PlatformHost.graphics`), `GameSettings.graphics`, `gfx:`. Compose reads the ratio once, so a change waits for "Reload to Apply Graphics".
- World and HUD are on `graphicsLayer`s of their own; anything in the HUD that reads `frameTick` needs its own layer and a `derivedStateOf`. Hand a HUD panel `hud.steady(...)`, not `hud`, unless it shows the bars.
- Ground squares are 128 px where a tile is under 56 px (`GroundGrid.sideFor`), else 256: bigger ones stall a phone's walk. Halving the sprites' pictures gained nothing: leave them.
- What stands on the ground goes into `Bodies.add(y) { }`; `SpriteBank.held` reads the pictures' state once a frame.
- L3 is always Hero & Bag; the drops are the D-pad's ("↕ Cycle") and Tab's. Version 1.12.

## Session 113: the Threefold Crown builds
- Four more Build Suggestions, one a class (`*_threefold_crown`): a Keystone of each outer pair, so all three Jewel Sockets open. 16 in `BuildGuides.ALL`, `BuildPreset.ALL` and `Playstyles.ALL`, in the same order. No balance changed;
  the committed balance report (v1.13) shows all 16: at Tier 15 the four win more than their classes' older builds, most of all on crafted Rare Visions. It doesn't count the runes worn.
- A test that plays `BuildPreset.ALL` grows with every build: `everyBuildIsWrittenUpInFull` took 46 s and `normalPacksAreStillFights` 53 s of their 180 s (full suite, 18 cores), so their timeouts stayed.
- `ONLY=crown node tools/test_guides.mjs [folder]` finds, reads and takes each of the four. Version 1.13.
- Right after the whole test suite, `publishWebToDocs` can hang with the Kotlin daemon's 2 GB full (`jstat -gcutil`); with `-Pkotlin.daemon.jvmargs=-Xmx4g` it took under 5 minutes.

## Session 114: phones' browsers, by the draw call (`Session114Test`)
- A phone's graphics card minds passes, draw calls and uploads more than pixels: `GL=1 node tools/bench_mobile_web.mjs` counts them. Under `GraphicsQuality.light` (Performance, or Auto on a touch screen) a frame is ONE pass: **no `alpha` on a
  `graphicsLayer` that is always in the HUD** (`ModulateAlpha` does nothing on the web); `index.html` hides multisampling from Skia.
- `ui/Thrift.kt`: glows and shadows as small pictures, trees' shadows first, half the motes; Android and High draw as ever. A picture still painted on is uploaded every frame: `settle()` a copy.
- Phones' pixel ratio 1.35 (Auto) / 1 (Performance). One step a frame (`FramePacing.step`, at most 0.05 s).
- Show FPS (`fps:on`, `ui/FrameMeter.kt`, `state().meter`): the graphics card's own time isn't in `draw`. Version 1.14.

## Session 115: Crit Overflow and the account's achievements (`Session115Test`)
- `domain/CritOverflow.kt`: Crit Chance counts to 75; each whole 2 % past it is +1 % Critical Strike Damage, added to the multiplier in `GameEngine.hit` (before Deadeye Hawk's). `GameEngine.critOverflow = false` is the bot's only.
  `./gradlew critCheck [-Pruns=16]` (6 min) plays the crit builds both ways: Tier 15 clears 8 % faster as farmed, 15 % with three crit jewels; wins move by about 2 points at most overall.
- `domain/Achievement.kt`: 16 `Achievement`s over the account's `Deeds` (`account_deeds`, in a backup, only ever added to; names saved, append only). `GameViewModel.noteDeeds` gives and saves them; a feat done in play is a `GameEvent.Feat`.
- `engine/Untouched.kt`: **a new attack of the Abbot, a realm Guardian or Aetherion that is told beforehand goes into its rule** (`Enemy.struck`: dodged is no hit, blocked is).
- Popups wait until no modal is up. `node tools/test_achievements.mjs [folder]` plays it all. Version 1.15.
