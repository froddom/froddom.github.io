# Froddom design standards

Permanent rules for content and art. They hold for every session; architecture, build steps and session notes live in `CLAUDE.md`.

## Regions
- *"Every non-hub combat region in every Act must be registered in the Region Reset system so players can re-farm mobs, Elites, and post-quest
  bosses."* A new region needs a `ResetArea` entry (with its Act's tab), a branch in `GameEngine.resetAreaOf` and one in
  `GameEngine.areaUnlocked`; `Session51Test` fails for any combat zone that has none. Hubs (Oakhaven Watch, Deepdelve Lantern-Hold; the Hearth Outpost and the Astronomer's Lee are corners of a region, and stay safe through its reset) are never
  reset, and a reset never undoes a finished story step.

## Art
- *"NEVER draw cartoony vector props, zigzags, beams, or barricades in Compose Canvas code—always use sliced WebP sprites from
  `composeResources/drawable/` or subtle light/particle effects."*

## Boss art and animation
- *"Every boss must have multiple dedicated sprite poses (Idle, Attack/Sweep, Cast/Channel, and Phase 2) matching Matriarch Vespera's animation
  standard—never single-frame recolors."*
- Ink a boss's poses on one sheet at one scale, give its `PROP_SHEETS` cells no `limit` of their own, and set each `SpriteId` height to its frame's
  `bodyHeight` times one factor, so the boss never changes size with its pose. A pure `XPose.of(enemy)` in `engine/` picks the pose, `CreatureArt.of` maps
  it to a sprite, and a `PoseTrack` melts one into the next. `Session68Test` (Krag and Corvus) is the test to copy: a new boss needs its enum of poses (`BossPose`), a line in
  `BossPose.resting` / `of` and a branch in `SpriteId.boss`.
- A common creature, townsfolk or prop that has no sheet yet may stand in as a recolour of a sliced sprite (`RECOLOURS` in `tools/slice_sprites.py`, Session 69), until its sheet comes (none do since Session 71). A boss never may.
- Every pose faces right in its cut frame (`Prop(flip = True)` mirrors one inked the other way), or the boss turns about as it changes pose.

## The two endgames

Froddom has **two separate, mutually feeding endgames**, and they stay separate:

1. **Rifts**, opened with **Rift Crests** at the **Rift Stone**: fast runs, random every time, dropping Crown-Runes and **Star-Lenses**. The Rift Stone gets no tabs, added modifiers or point-spending trees.
2. **The Star Chart & Visions**, opened with **Star-Lenses** at the **Starlight Astrolabe**: fixed, organic layouts in six **Vision Realms** (Session 99: the Whispering Glade, the Tideworn Coast, the Sunken Root-Vault, the Clockwork Belfry, the Sunstone Spire and the Starfall Sanctum), at least four of them in every tier, dropping Rift Crests. A Guardian's fall lights its star and
   opens the stars linked to it. The chart has no point-spending or upgrade tree.
   Session 96: a star remembers the best lens it was completed with (Plain, Magic, Rare), and those completions add a little to every Vision's loot and packs: earned by playing, with nothing to spend.

Both stations stand in Oakhaven Watch and in the Astronomer's Lee, well apart in each, and a Rift or a Vision leads back to the town it was opened in.

Rift Tiers 1–4 (Lv 38–42) are free and open at the end of Act III; Tiers 5–15 (Lv 43–54) and the whole Star Chart (Lv 45–55) wait for the end of Act IV, so the endgame never runs ahead of the campaign (Session 75).

A named Vision is always the same place: its id (and so its layout), realm and Guardian are permanent (as Session 99 set them, when the chart got its realms). The one exception is a hand-laid blueprint (Session 77, `tools/vision_editor.html`), which replaces it on purpose.

## Dungeon ground

Visions, Rifts and any new generated dungeon use `OrganicGen`: no bare rectangles or straight grid halls. Walkways bend and are 3–6 tiles wide, walls are bevelled at 45°, stone islands stand in the wider hollows, and the ground
along the walls carries scatter that suits the biome. Every layout must be all one piece and walkable from the entrance to the boss (tested).

Session 101: a Vision is one landmass in its realm's open deep (water, chasm, shaft or void), all of it walkable, with no Waystone Pads. Twelve stars, two in each realm, are **Twin-Isles** instead: two islands with nothing between them but one pair
of Astral Waystone Pads, and every subtitle says so. They are a rare sight and should stay one. Each realm has its own ground, light, air, four creatures and one Guardian with four poses and two told attacks, and nothing of one realm's roster stands in another's.

## Sets

A Set has its own item-level band, like a Unique, and never drops outside it. Its affixes are fixed; Garrick's Tempering works on it and no orb does. An endgame set is boots, gauntlets (the ring's place) and helm, which fall often enough for
the 2- and 3-piece bonuses, and one rare weapon or chest that completes it. Whole, it is about as good as the best crafted Rares for its class, never clearly better (tested with the bot's gear score).

## Ground (Session 102)
- No ground is a flat colour per tile. Campaign and towns: `GroundPaint.lay` / `floor` with the shared near-grey textures, soft tones and `Growth` scatter (`ui/CampaignPaint.kt`); Visions and Rifts: `OrganicArt`.
- Paths, water, walls and floors must still part at a glance: a road is paler than its verge, water darker than its bank, a floor shaded along its walls. Keep floors a middling tone, so telegraphs, traps and creatures stand out.
