#!/usr/bin/env python3
"""Slice Froddom's hand-inked 2-frame sprite sheets into transparent lossless WebPs (Compose Multiplatform resources, Session 24).

Every sheet in raw_sprites/ is a 2-row grid on a flat #FF00FF magenta page (Session 21: or a #00FF00 chroma-green page,
as hero_weasel.png is; the key's bright / dark channels drive the un-mixing): the top row holds each
character's idle pose, the row below its action pose (swing, cast, slam or greeting), one column per
character. Deterministic and Pillow-only (numpy is not needed). Pipeline per sheet:

1. Key colour = median of the sheet's border pixels (the page is ~#F805F8 with a little noise).
2. Background = every pixel within KEY_DISTANCE of the key, anywhere on the sheet (the art never uses
   saturated magenta, so enclosed gaps such as staff/arm holes clear too).
3. Anti-aliased edges: pixels within EDGE_FEATHER px of the background are a blend of ink and page.
   Their alpha comes from the magenta "spill" (min(R, B) - G, relative to the key's), and their colour
   is un-mixed from the key: C = (P - (1 - a) * K) / a. Soft glows painted as colour-to-magenta fades
   (lantern light, wisps, embers) get the same treatment out to SOFT_REACH px, but only for pixels
   whose hue is clearly magenta-tinted, so purple robes and pink noses stay solid.
4. Foreground is split into 8-connected components. The rows * columns largest are the bodies,
   matched to names in reading order; every smaller blob (sparks, smoke puffs, dust) joins the nearest
   body in the same row. Specks under MIN_SATELLITE_PX are dropped.
5. Each frame is cropped with PAD px of air, optionally mirrored so every sprite faces right (+x; the
   renderer flips by facing), and saved as lossless RGBA WebP (Session 11: ~38% smaller than the old
   optimised PNGs, pixel-identical; Android has decoded lossless/alpha WebP since API 18). Stale
   <name>.png duplicates are deleted, since two files with one name would clash as one resource id.
   Its feet anchor (bottom of the body blob, x at the centroid of the body's lowest rows) is recorded
   so idle and action frames line up in game.
5b. Session 15: once idle and action are registered (at full resolution, where it is most precise), each
   sprite's pair is downscaled by ONE factor (so the renderer's idle-body-height scale fits both) to fit
   STANDARD_PX (192) or, for the bosses sheet, BOSS_PX (256) with LANCZOS on premultiplied alpha, given an
   OUT_PAD px transparent margin, and only then saved. Anchors and body heights are scaled with it.
6. Verification: every frame must be non-empty, sized sensibly, padded on all sides, fully
   transparent at the crop border, and carry no magenta fringe (opaque pixels that still read as key).
   Session 26: the 2 x 2 hero sheets and the two portals are saved as lossy WebP at quality 85 with lossless
   alpha (LOSSY_QUALITY), checked for identical alpha and a small mean colour error instead of a pixel match.
7. Writes shared/src/commonMain/kotlin/com/example/froddom/ui/SpriteManifest.kt (sizes + anchors, keyed by file name).

8. Session 27: the world-prop sheets (PROP_SHEETS) are cut by grid cell and saved as single quality-85 frames. Step 2
   keys the page anywhere on a sheet, so enclosed openings (inside the empty Waystone arch, under the stairs' lintel)
   are transparent as well.

9. Session 66: WHITE_PAGES are sheets on white instead of magenta: the page is flood-filled away and painted light becomes translucent (key_white).
   Session 68: on SMOKY_PAGES painted smoke and dust become translucent too.
   Session 69: STARLIT_PAGES keep blue light; RECOLOURS are sliced frames in new inks: Act IV's folk and props until they have sheets of their own.
   Session 70: and violet or teal light (STARLIT_HUES); a sheet may be a .png, .jpg, .jpeg or .webp (raw_path).
   Session 71: PAINTED_WHITE sheets show white plumage and marble on a white page: gold and blue light fades out, painted white stays (key_painted).

Usage: python3 tools/slice_sprites.py [--preview DIR]
"""

from __future__ import annotations

import argparse
import colorsys
import sys
from collections import deque
from concurrent.futures import ProcessPoolExecutor
from dataclasses import dataclass, field
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageEnhance, ImageFilter, ImageStat

ROOT = Path(__file__).resolve().parent.parent
RAW = ROOT / "raw_sprites"
# Session 24: the sprites are Compose Multiplatform resources shared by the Android app and the Wasm web build.
OUT = ROOT / "shared/src/commonMain/composeResources/drawable"
MANIFEST = ROOT / "shared/src/commonMain/kotlin/com/example/froddom/ui/SpriteManifest.kt"

KEY_DISTANCE = 78  # Euclidean RGB distance from the key that counts as page
EDGE_FEATHER = 3  # px from the page whose colour is un-mixed from the key
SOFT_REACH = 28  # px from the page where clearly-magenta glow pixels are un-mixed too
SOFT_SPILL = 0.30  # spill ratio above which a glow pixel is treated as partly page
MIN_ALPHA = 0.06  # below this an un-mixed pixel is dropped
MIN_SATELLITE_PX = 14
DESPILL_LIGHT = 110  # Session 21: green-key despill only touches pixels at least this light in R and B
PAD = 4
FOOT_BAND = 0.07  # lowest fraction of the body used to find the feet's x
EXT = "webp"  # Session 11: lossless WebP drawables (was png)
STANDARD_PX = 192  # Session 15: longest side of a standard sprite frame (hero, creature, NPC, prop)
BOSS_PX = 256  # Session 15: longest side of a boss frame
BOSS_SHEETS = {"bosses_sheet"}
OUT_PAD = 2  # transparent px added round a downscaled frame (LANCZOS rings a little past the art)
# Session 26: the stone arch is a 2.5-tile prop, kept at 256 px so it stays crisp on phones; the town vortex is smaller.
# Session 28: the single-pose creatures of the three "pairs" sheets are 160 px.
CREATURE_PAIRS = {"owls_and_badgers", "coppermill_robots", "hedge_and_toad"}
LIMITS = {"waystone_portal": BOSS_PX, "town_portal": 160, **{s: 160 for s in CREATURE_PAIRS}}
LOSSY_QUALITY = 85  # Session 26: WebP quality of the sheets in LOSSY_SHEETS (their alpha stays lossless)
LOSSY_SHEETS = {"hero_cat_paladin", "hero_mole_warlock", "hero_bear_guardian", "waystone_portal", "town_portal", *CREATURE_PAIRS}
LOSSY_MAX_ERROR = 10.0  # largest mean per-channel colour error (0..255) accepted over a lossy frame's solid pixels
# Session 26: art whose rim picked up the magenta page where it was painted thin. "foliage" (the portal's ferns and
# turf) loses the magenta excess; "flame" (the golden slash trails and sparks) has its pink turned back to warm gold.
# "glow" (the town vortex) turns its pink halo and the pink seen through its rim to pale azure light.
DESPILL = {"waystone_portal": "foliage", "town_portal": "glow", "hero_cat_paladin": "flame", "hero_bear_guardian": "flame"}
MIN_KEEP_ALPHA = 2  # alpha below this after resampling is ringing, cleared to 0


def visible(img: Image.Image) -> Image.Image:
  """[img] with the colour of fully transparent pixels zeroed (the encoder may discard it; nothing draws it)."""
  img = img.convert("RGBA")
  out = Image.new("RGBA", img.size, (0, 0, 0, 0))
  out.paste(img, (0, 0), img.getchannel("A").point(lambda v: 255 if v else 0))
  return out


def bleed(img: Image.Image, steps: int = 8) -> Image.Image:
  """
  Session 26: [img] with its edge colours spread [steps] px into the fully transparent pixels (alpha untouched), so
  lossy colour blocks that straddle the silhouette don't pull a dark or tinted rim into the art.
  """
  w, h = img.size
  px = pixels(img)
  rgb = [c[:3] if c[3] else None for c in px]
  edge = [i for i, c in enumerate(rgb) if c is None]
  for _ in range(steps):
    found = {}
    for i in edge:
      x, y = i % w, i // w
      near = [rgb[j] for j in (i - 1 if x else -1, i + 1 if x < w - 1 else -1, i - w if y else -1, i + w if y < h - 1 else -1) if j >= 0 and rgb[j]]
      if near:
        found[i] = tuple(sum(c[k] for c in near) // len(near) for k in range(3))
    for i, c in found.items():
      rgb[i] = c
    edge = [i for i in edge if i not in found]
  out = Image.new("RGBA", (w, h))
  out.putdata([(*(c or (0, 0, 0)), p[3]) for c, p in zip(rgb, px)])
  return out


def save_lossy(img: Image.Image, name: str) -> None:
  """Session 26: writes a frame as a quality-85 WebP with lossless alpha and checks what decodes back."""
  path = OUT / f"{name}.{EXT}"
  bleed(img).save(path, "WEBP", quality=LOSSY_QUALITY, alpha_quality=100, method=6, exact=True)
  back = Image.open(path).convert("RGBA")
  alpha = img.getchannel("A")
  if ImageChops.difference(back.getchannel("A"), alpha).getbbox() is not None:
    raise SystemExit(f"{path.name}: lossy WebP changed the alpha")
  solid = alpha.point(lambda v: 255 if v > 128 else 0)
  error = max(ImageStat.Stat(ImageChops.difference(back.convert("RGB"), img.convert("RGB")), solid).mean)
  if error > LOSSY_MAX_ERROR:
    raise SystemExit(f"{path.name}: mean colour error {error:.1f} at quality {LOSSY_QUALITY}")


def save_frame(img: Image.Image, name: str, lossy: bool = False) -> None:
  """Writes a frame as a lossless WebP, checks it decodes pixel-identical, and drops any old PNG twin."""
  if lossy:
    save_lossy(img, name)
    return
  path = OUT / f"{name}.{EXT}"
  img.save(path, "WEBP", lossless=True, quality=100, method=6)
  if ImageChops.difference(visible(Image.open(path)), visible(img)).getbbox() is not None:
    raise SystemExit(f"{path.name}: lossless WebP round-trip changed pixels")
  stale = OUT / f"{name}.png"
  if stale.exists():
    stale.unlink()


@dataclass(frozen=True)
class Sprite:
  name: str  # base name; frames are <name>_idle.webp and <name>_action.webp
  flip: bool = False  # mirror so the sprite faces right
  # Idle feet x as a fraction of the (already mirrored) idle crop width, when a prop that reaches the
  # ground (a censer, a staff) would pull the automatic estimate off the body.
  feet_x: float | None = None
  # A fire whose halo was painted as an orange-to-magenta fade: re-tint the magenta-tinted halo pixels
  # (which the key keeps as opaque pink) into a translucent orange glow.
  warm_glow: bool = False
  # Session 21: the two poses this column holds (row 0, row 1). A 4-frame character (the Weasel Skirmisher) uses two
  # columns under one name: ("idle", "action") and ("run", "hurt").
  # Session 26: a one-pose prop is ("idle",) and its single frame is saved under the bare name.
  poses: tuple[str, ...] = ("idle", "action")
  # Session 26: where the ground line runs, as a fraction of the crop's height, for a prop painted in perspective with
  # grass and stones in front of its footing (None = the bottom of the body blob).
  feet_y: float | None = None
  # Session 28: fades out this many px at the top, where the page cuts off painted smoke.
  fade_top: int = 0


# Columns left -> right. Row 0 = idle, row 1 = action.
SHEETS: dict[str, list[Sprite]] = {
  # Session 26: each hero has its own 2 x 2 sheet (Idle | Run over Action | Hurt); the 2-frame heroes_sheet.png is retired.
  "hero_cat_paladin": [
    Sprite("sprite_cat_paladin"),
    Sprite("sprite_cat_paladin", poses=("run", "hurt")),
  ],
  "hero_mole_warlock": [
    Sprite("sprite_mole_warlock"),
    Sprite("sprite_mole_warlock", poses=("run", "hurt")),
  ],
  "hero_bear_guardian": [
    Sprite("sprite_teddy_guardian"),
    Sprite("sprite_teddy_guardian", poses=("run", "hurt")),
  ],
  "npcs_monsters_sheet": [
    Sprite("sprite_bristleboar", flip=True),
    Sprite("sprite_rat_knight", flip=True),
    Sprite("sprite_thornrat", flip=True),
  ],
  "bosses_sheet": [
    Sprite("sprite_grimfang"),
    Sprite("sprite_abbot_hollowbone", flip=True),
    Sprite("sprite_foreman_ironwhisker"),
    Sprite("sprite_inquisitor_vane", flip=True),
  ],
  "town_npcs_sheet": [
    Sprite("sprite_elder_aldous"),
    Sprite("sprite_quartermaster_bramwell"),
    Sprite("sprite_garrick"),
  ],
  "late_monsters_sheet": [
    Sprite("sprite_candle_wraith", flip=True),
    Sprite("sprite_stone_gargoyle"),
    Sprite("sprite_rat_sapper", flip=True),
    Sprite("sprite_cinder_elemental"),
  ],
  # Session 8 town props: row 0 = resting state, row 1 = lit state (fire roaring, chest open, runes awake).
  "town_props_sheet": [
    Sprite("sprite_campfire", feet_x=0.5, warm_glow=True),
    Sprite("sprite_stash_chest", feet_x=0.5),
    Sprite("sprite_waystone", feet_x=0.5),
  ],
  # Session 26: the carved arch of the permanent lair portals, and the freestanding vortex of the temporary ones.
  "waystone_portal": [
    Sprite("sprite_waystone_portal", feet_x=0.5, feet_y=0.93, poses=("idle",)),
  ],
  "town_portal": [
    Sprite("sprite_town_portal", feet_x=0.5, poses=("idle",)),
  ],
  # Session 21: the Weasel Skirmisher, a hand-inked 2 x 2 sheet on a #00FF00 chroma page:
  # Idle | Run/Dash over Twin-Dirk Slash | Smoke/Hurt.
  "hero_weasel": [
    Sprite("sprite_weasel_skirmisher"),
    Sprite("sprite_weasel_skirmisher", poses=("run", "hurt")),
  ],
  # Session 28: the last five creatures that wore recoloured kin, plus the heavy smelter automaton: one pose each, side by
  # side, all facing left on the page. feet_x: between the feet (the toad's spit and the key arm reach far out).
  "owls_and_badgers": [
    Sprite("sprite_owl_magus", flip=True, feet_x=0.52, poses=("idle",)),
    Sprite("sprite_dread_badger", flip=True, feet_x=0.45, poses=("idle",)),
  ],
  "coppermill_robots": [
    Sprite("sprite_brass_automaton", flip=True, feet_x=0.38, poses=("idle",)),
    Sprite("sprite_smelter_golem", flip=True, fade_top=56, feet_x=0.5, poses=("idle",)),
  ],
  "hedge_and_toad": [
    Sprite("sprite_hedge_knight", flip=True, feet_x=0.45, poses=("idle",)),
    Sprite("sprite_spittoad", flip=True, feet_x=0.42, poses=("idle",)),
  ],
}


@dataclass(frozen=True)
class Prop:
  """Session 27: one cell of a world-prop sheet, saved as the single frame <name>.webp."""
  name: str
  # Where the prop meets the ground, as shares of its cropped frame (a perspective base reaches below its centre line).
  feet_x: float = 0.5
  feet_y: float = 0.93
  # A gem whose halo was painted as a fade into the page: the halo is rebuilt in this colour.
  halo: tuple[int, int, int] | None = None
  # Session 66: the feet in cell px instead, where the page's figure was posed round a known spot.
  feet: tuple[int, int] | None = None
  # Session 28: its own longest side in px, for a sheet whose cells are unrelated (each is then scaled by itself).
  limit: int | None = None
  # Session 28: a box (x0, y0, x1, y1 in cell px) of painted chimney smoke to clear (the renderer puffs its own).
  smoke: tuple[int, int, int, int] | None = None
  # Session 28: the share of the cell's height below which the painted ground (soft at its rim) loses its pink cast, and the
  # page-tinted shadow on it turns into a plain dark one.
  ground: float | None = None
  # Session 31: the cell itself (x0, y0, x1, y1 in sheet px), for art that reaches over the middle of its sheet.
  box: tuple[int, int, int, int] | None = None
  # Session 32: this cell's own magenta clean-up, where one sheet mixes mossy stone and open fire (None = the sheet's).
  despill: str | None = None
  # Session 32: an open fire's painted halo becomes translucent orange light (see warm_glow), and everything above this share
  # of the cell's height is treated so (the stone and iron below keep their colours).
  fire: float | None = None
  # Session 34: mirror the cut frame so a creature faces right (feet_x is a share of the mirrored frame).
  flip: bool = False
  # Session 34: boxes (x0, y0, x1, y1 in cell px) whose light was painted as a fade into the page: a lamp's halo turns into warm
  # light (see warm_glow), a puff of steam loses its pink cast and thins where the page showed through.
  halo_box: tuple[int, int, int, int] | None = None
  steam_box: tuple[int, int, int, int] | None = None
  # Session 61: more of those lamps on one cell.
  halo_boxes: tuple[tuple[int, int, int, int], ...] = ()
  # Session 61: part of another figure, cut out as a prop of its own: polygons (cell px) of what isn't it, the turn (degrees anticlockwise) that stands
  # it upright, and only its largest blob kept.
  erase: tuple[tuple[tuple[int, int], ...], ...] = ()
  turn: float = 0.0
  # Session 79: the outline (sheet px) of the art itself, where it was painted into a larger picture: everything outside it is cleared.
  keep: tuple[tuple[int, int], ...] = ()
  # Session 35: clear paint fainter than this alpha (0-255) and every loose speck, for a body painted inside a ragged haze.
  haze: int = 0
  # Session 43: cut off this top share of the art's bounding box (the Guillotine Cleaver's chains), then clear every opaque run
  # narrower than strip_runs px in a row (what is left of a chain below the cut) and keep only the largest blob (the bare blade).
  crop_top: float = 0.0
  strip_runs: int = 0
  # Session 56: peel a glow painted as a fade into the page off the art, from the outside in (see peel_halo); the game draws its own light.
  peel: bool = False


# Session 27 world props and state sprites: sheet -> (columns, rows, longest side in px, magenta clean-up, cells in reading
# order). Cells are cut from the grid (not matched by blob size), since a splinter burst is dozens of small pieces.
# Everything on one sheet shares one downscale factor, so a state swap (intact / broken, lit / spent) keeps its scale.
PROP_SHEETS: dict[str, tuple[int, int, int, str, list[Prop]]] = {
  "exit_stairs": (1, 1, 192, "foliage", [Prop("sprite_exit_stairs", feet_y=0.82)]),
  "crypt_entrance": (1, 1, 192, "foliage", [Prop("sprite_crypt_entrance", feet_y=0.86)]),
  "waystone_arch_empty": (1, 1, 192, "foliage", [Prop("sprite_waystone_arch_empty", feet_y=0.93)]),
  "rift_stone": (2, 1, 192, "violet", [Prop("sprite_rift_stone_dormant"), Prop("sprite_rift_stone_active")]),
  "sluice_gate": (2, 1, 192, "foliage", [Prop("sprite_sluice_gate_chained", feet_y=0.97), Prop("sprite_sluice_gate_open", feet_y=0.97)]),
  "dungeon_props": (2, 2, 128, "foliage", [
    Prop("sprite_prop_rubble", feet_y=0.82), Prop("sprite_prop_tombstone", feet_y=0.92),
    Prop("sprite_prop_barrel", feet_y=0.92), Prop("sprite_prop_crate", feet_y=0.86),
  ]),
  "dungeon_props_broken": (2, 2, 128, "wood", [
    Prop("sprite_prop_barrel_broken", feet_y=0.8), Prop("sprite_prop_crate_broken", feet_y=0.84),
    Prop("sprite_prop_barrel_burst", feet_y=0.72), Prop("sprite_prop_crate_burst", feet_y=0.72),
  ]),
  "shrines": (2, 2, 128, "gem", [
    Prop("sprite_shrine_haste", feet_y=0.94, halo=(120, 225, 255)), Prop("sprite_shrine_power", feet_y=0.94, halo=(255, 80, 60)),
    Prop("sprite_shrine_renewal", feet_y=0.94, halo=(120, 245, 130)), Prop("sprite_shrine_spent", feet_y=0.93),
  ]),
  # Session 28: the woods and Oakhaven's buildings.
  "woodland_trees": (2, 2, 192, "rim", [
    Prop("sprite_tree_oak", feet_y=0.95, limit=192), Prop("sprite_tree_pine", feet_y=0.965, limit=192),
    Prop("sprite_tree_autumn", feet_y=0.95, limit=192), Prop("sprite_bush_berry", feet_y=0.9, limit=128),
  ]),
  "village_buildings": (2, 2, 224, "rim", [
    Prop("sprite_village_cottage", feet_y=0.88, smoke=(186, 0, 310, 96), ground=0.76, limit=224), Prop("sprite_village_smithy", feet_y=0.86, smoke=(306, 0, 440, 102), ground=0.7, limit=224),
    Prop("sprite_village_stall", feet_y=0.86, limit=224), Prop("sprite_village_well", feet_y=0.86, ground=0.7, limit=224),
  ]),
  # Session 31: Oakhaven's palisade. feet_y = the bottom of the stone footing. The sheet's fourth cell, an angled gatehouse,
  # is not cut: town_gates has one for each wall.
  "town_palisade": (2, 2, 176, "wood", [
    Prop("sprite_palisade_h", feet_y=0.985, limit=160, box=(0, 0, 550, 552)),
    Prop("sprite_palisade_v", feet_y=0.985, limit=160, box=(550, 0, 864, 590)),
    Prop("sprite_palisade_tower", feet_y=0.975, limit=176, box=(495, 552, 864, 1152)),
  ]),
  # The gatehouses: seen from the front (north wall) and edge-on (east wall; its feet are the front of its stone pier, on the wall's line).
  "town_gates": (2, 1, 224, "wood", [
    Prop("sprite_palisade_gate_n", feet_y=0.99, limit=224), Prop("sprite_palisade_gate_e", feet_x=0.447, feet_y=0.864, limit=224),
  ]),
  # Session 32: the standing stonework and ironwork, and the fire brazier. feet_y = the middle of each base's footprint.
  "pillars_and_braziers": (2, 2, 160, "foliage", [
    Prop("sprite_pillar_abbey", feet_y=0.91, limit=160), Prop("sprite_pillar_ruined", feet_y=0.85, limit=144),
    Prop("sprite_brazier", feet_y=0.87, limit=128, despill="rim", fire=0.5), Prop("sprite_pillar_foundry", feet_y=0.88, limit=160),
  ]),
  # Session 33: the Highroad's hedgerows. feet_y = the foot of the front face (for the angled ones, at the middle of its slanting
  # base line). Both angled stretches rise to the right; the renderer mirrors them for the other way.
  "highroad_hedges": (2, 2, 160, "foliage", [
    Prop("sprite_hedge_h", feet_y=0.97, limit=160), Prop("sprite_hedge_v", feet_y=0.98, limit=160, box=(700, 0, 1344, 420)),
    Prop("sprite_hedge_bush", feet_y=0.93, limit=144), Prop("sprite_hedge_post", feet_y=0.97, limit=144, box=(700, 420, 1344, 756)),
  ]),
  "highroad_hedges_angled": (2, 2, 160, "foliage", [
    Prop("sprite_hedge_diag_a", feet_x=0.56, feet_y=0.83, limit=160, box=(0, 0, 672, 395)), Prop("sprite_hedge_diag_b", feet_x=0.56, feet_y=0.83, limit=160, box=(672, 0, 1344, 395)),
    Prop("sprite_hedge_blight", feet_y=0.84, limit=144, box=(0, 395, 672, 756), despill="rim"), Prop("sprite_hedge_post_angled", feet_x=0.5, feet_y=0.84, limit=144, box=(672, 395, 1344, 756)),
  ]),
  # Session 34: the four Wing Wardens, one pose each. feet_x / feet_y = between the feet (tails, blades and the censer reach far out).
  "wing_wardens": (2, 2, 176, "rim", [
    Prop("sprite_warden_briar", feet_x=0.5, feet_y=0.94, limit=176), Prop("sprite_warden_abbey", feet_x=0.46, feet_y=0.95, limit=176, flip=True, halo_box=(40, 285, 170, 440)),
    Prop("sprite_warden_foundry", feet_x=0.43, feet_y=0.94, limit=176, steam_box=(30, 0, 200, 110)), Prop("sprite_warden_highroad", feet_x=0.45, feet_y=0.94, limit=176, flip=True),
  ]),
  # Session 35: the four Woodland Wanderers, one pose each. The moth loses the haze painted round it (the game draws its
  # starlight); the mole's lantern keeps a warm halo. feet_y = between the feet (the moth's is the foot of its tail: it hovers).
  "rare_wanderers": (2, 2, 160, "rim", [
    Prop("sprite_wanderer_mole", feet_x=0.5, feet_y=0.95, limit=160, halo_box=(350, 215, 511, 400)),
    Prop("sprite_wanderer_moth", feet_x=0.5, feet_y=0.97, limit=160, despill="glow", haze=150),
    Prop("sprite_wanderer_scarab", feet_x=0.52, feet_y=0.86, limit=160),
    Prop("sprite_wanderer_stag", feet_x=0.45, feet_y=0.88, limit=160, flip=True, despill="foliage"),
  ]),
  # Session 40: ground hazards seen from above, flat decals the renderer sizes by width (feet = the middle of the footprint).
  # The slag's embers and the void runes' violet smoke were painted as fades into the page: warm light / violet, never pink.
  "hazard_pools": (2, 2, 160, "foliage", [
    Prop("sprite_pool_molten", feet_y=0.55, limit=160, despill="rim", fire=0.3), Prop("sprite_grate_ember", feet_y=0.5, limit=160, despill="rim"),
    Prop("sprite_pool_blight", feet_y=0.58, limit=160), Prop("sprite_pool_void", feet_y=0.55, limit=160, despill="violet"),
  ]),
  # Session 41: the Trial traps, seen from above like the pools. The three spike-grate states share one scale (and feet at the middle
  # of the plate) so a state swap never jumps; the Guillotine Cleaver is cut at its own 160 px, its feet on the blade's lower edge.
  # Session 43: the cleaver is cut to the bare notched blade: its top 28% (the floating chains) is cropped away and the chain stubs
  # hanging below the cut (runs under 24 px wide; the blade's narrowest row is wider) are cleared.
  "trial_traps": (2, 2, 160, "foliage", [
    Prop("sprite_trap_spikes_retracted", feet_y=0.5), Prop("sprite_trap_spikes_warn", feet_y=0.5),
    Prop("sprite_trap_spikes_extended", feet_y=0.5), Prop("sprite_trap_cleaver", feet_y=0.9, limit=160, crop_top=0.28, strip_runs=24),
  ]),
  # Session 45: Act II, the Glow-Root Depths. One pose each: Pip the Mole Lamplighter (his lantern's glow painted as a fade into the
  # page turns to warm light), the Cave-Newt (faces left on the sheet), the Crystal-Shell Beetle and the Spore-Wing Bat (hovers: its
  # feet_y is the foot of its claws).
  "act2_cavern_creatures": (2, 2, 160, "rim", [
    Prop("sprite_npc_lamplighter", feet_x=0.42, feet_y=0.95, limit=160, halo_box=(330, 50, 470, 190)),
    Prop("sprite_enemy_cave_newt", feet_x=0.5, feet_y=0.93, limit=160, flip=True),
    Prop("sprite_enemy_crystal_beetle", feet_x=0.5, feet_y=0.88, limit=160, despill="violet"),
    Prop("sprite_enemy_spore_bat", feet_x=0.5, feet_y=0.97, limit=160),
  ]),
  # Session 45: the cavern props. feet_y = the middle of each base's footprint. The crystals and the geode's cracks are pink and violet
  # on purpose, so only the page's own hot pink is cooled ("violet").
  "act2_cavern_props": (2, 2, 160, "foliage", [
    Prop("sprite_prop_glow_mushrooms", feet_y=0.86, limit=160, despill="rim"),
    Prop("sprite_prop_crystal_spire", feet_y=0.86, limit=160, despill="violet"),
    Prop("sprite_prop_mine_cart", feet_y=0.9, limit=160, despill="wood"),
    Prop("sprite_prop_blight_geode", feet_y=0.88, limit=160, despill="violet"),
  ]),
  # Session 50: the caverns' old mine workings, set into the north walls. feet_y = where each meets the floor; the rubble's ore crystals
  # are violet on purpose.
  "cavern_wall_props": (2, 2, 160, "foliage", [
    Prop("sprite_prop_boarded_shaft", feet_y=0.95, limit=160),
    Prop("sprite_prop_wall_brace", feet_y=0.96, limit=160),
    Prop(""),  # Session 79: the angled lantern alcove, cut no longer (see prop_wall_lantern_front)
    Prop("sprite_prop_pickaxe_rubble", feet_y=0.86, limit=160, despill="violet"),
  ]),
  # Session 49: the chained oak-and-iron portcullis of every sealed cavern way. The page shows between its bars.
  "sealed_gate": (1, 1, 160, "foliage", [Prop("sprite_prop_sealed_gate", feet_y=0.96, limit=160)]),
  # Session 49: Act II's finale. The Glow-Queen is cut at 200 px. The totem's glow is violet on purpose; the salamander faces left on
  # the sheet.
  "act2_finale_boss": (2, 2, 160, "rim", [
    Prop("sprite_boss_vespera", feet_x=0.5, feet_y=0.93, limit=200, despill="violet"),
    Prop("sprite_prop_void_tendril", feet_x=0.5, feet_y=0.92, limit=160, despill="violet"),
    Prop("sprite_prop_sluice_valve", feet_x=0.5, feet_y=0.92, limit=160, despill="foliage"),
    Prop("sprite_enemy_crystal_salamander", feet_x=0.5, feet_y=0.94, limit=160, flip=True, despill="violet"),
  ]),
  # Session 51: a turned Sluice-Valve: runes lit, grate up, water pouring out (feet_y = the middle of the block's footprint, behind the splash).
  "sluice_valve_open": (1, 1, 160, "foliage", [Prop("sprite_prop_sluice_valve_open", feet_x=0.45, feet_y=0.88, limit=160)]),
  # Session 52: Matriarch Vespera's two action poses, cut at her 200 px. Both face left on the page. The lunge's feet are the belly's lowest
  # coil; its trident reaches far ahead of it. Her crystals and the spell's smoke are violet on purpose.
  "vespera_cast": (1, 1, 200, "violet", [Prop("sprite_boss_vespera_cast", feet_x=0.42, feet_y=0.93, limit=200, flip=True)]),
  "vespera_lunge": (1, 1, 200, "violet", [Prop("sprite_boss_vespera_lunge", feet_x=0.42, feet_y=0.96, limit=200, flip=True)]),
  # Session 52: the Petrified Root-Vaults. The Broodguard faces left on the page (axe first). The chrysalis' heart is violet on purpose;
  # the page shows through the arch.
  "petrified_root_vaults": (2, 2, 160, "rim", [
    Prop("sprite_prop_amber_chrysalis", feet_x=0.5, feet_y=0.92, limit=160, despill="violet"),
    Prop("sprite_enemy_broodguard", feet_x=0.52, feet_y=0.95, limit=160, flip=True, despill="violet"),
    Prop("sprite_enemy_spore_stalker", feet_x=0.48, feet_y=0.95, limit=160),
    Prop("sprite_prop_petrified_arch", feet_x=0.5, feet_y=0.93, limit=160, despill="foliage"),
  ]),
  # Session 54: the four Crown-Rune jewels, icons for the bag, the ground and the Passive Web's sockets (feet = their middle). The page shows
  # through the filigree and the snakes' coils; the amethyst is violet on purpose.
  "crown_runes": (2, 2, 128, "rim", [
    Prop("sprite_rune_crimson_valor", feet_y=0.5, limit=128), Prop("sprite_rune_emerald_gale", feet_y=0.5, limit=128),
    Prop("sprite_rune_sapphire_lantern", feet_y=0.5, limit=128), Prop("sprite_rune_amethyst_void", feet_y=0.5, limit=128, despill="violet"),
  ]),
  # Session 56: the Rift Crests of Tiers 5-8, icons for the bag, the altar and the ground (feet = their middle). Tier 7's gem is violet on purpose.
  "rift_crests": (2, 2, 128, "rim", [
    Prop("sprite_crest_tier5", feet_y=0.5, limit=128), Prop("sprite_crest_tier6", feet_y=0.5, limit=128),
    Prop("sprite_crest_tier7", feet_y=0.5, limit=128), Prop("sprite_crest_tier8", feet_y=0.5, limit=128),
  ]),
  # Session 56: the six chase Uniques of Act II and the deep Rifts, icons too. The amethyst, the staff's halo and the chitin are violet on
  # purpose; the Sun-Lantern's and the Signet's painted glow is peeled off.
  "act2_uniques": (3, 2, 128, "rim", [
    Prop("sprite_unique_geode_maul", feet_y=0.5, limit=128, despill="violet"),
    Prop("sprite_unique_venom_staff", feet_y=0.5, limit=128, despill="violet"),
    Prop("sprite_unique_chitin_aegis", feet_y=0.5, limit=128, despill="violet"),
    Prop("sprite_unique_strider_boots", feet_y=0.5, limit=128),
    Prop("sprite_unique_sun_lantern", feet_y=0.5, limit=128, peel=True),
    Prop("sprite_unique_crown_signet", feet_y=0.5, limit=128, peel=True),
  ]),
  # Session 60: Act III, the Sunstone Approach. The Bell-Warden faces left on the sheet. The light painted round the beacon's crystal and the
  # Falconer's blade as a fade into the page turns to warm light.
  "act3_spire_enemies": (2, 2, 128, "rim", [
    Prop("sprite_enemy_sun_falconer", feet_x=0.5, feet_y=0.95, limit=128, halo_box=(290, 330, 460, 450)),
    Prop("sprite_enemy_bell_warden", feet_x=0.5, feet_y=0.95, limit=128, flip=True),
    Prop("sprite_enemy_highreach_crossbow", feet_x=0.45, feet_y=0.95, limit=128),
    Prop("sprite_prop_sunstone_beacon", feet_x=0.5, feet_y=0.93, limit=128, fire=0.36),
    # Session 61: the bell off the Bell-Warden's hammer, stood upright: the Clockwork Belfry's (feet = the loop it hangs by).
    Prop("sprite_prop_chime_bell", feet_x=0.5, feet_y=0.05, limit=176, box=(512, 180, 640, 360), erase=(((121, 0), (128, 0), (128, 180), (114, 180), (114, 119), (121, 116)),), turn=15),
  ]),
  # Session 60: the Rolling Geode-Wheel, square on so it can turn (feet = its hub). Painted by tools/make_geode_wheel.py.
  # Session 67: the three pinnacle Uniques of Act III, icons put together by make_pinnacle_icons.py from the Archon's sheet and the Belfry's pendulum.
  "act3_pinnacle_uniques": (3, 1, 128, "rim", [
    Prop("sprite_unique_daybreak_staff", feet_y=0.5, limit=128), Prop("sprite_unique_midnight_escapement", feet_y=0.5, limit=128),
    Prop("sprite_unique_dawnplate", feet_y=0.5, limit=128),
  ]),
  "act3_geode_wheel": (1, 1, 160, "violet", [Prop("sprite_trap_geode_wheel", feet_y=0.5, limit=160)]),
  # Session 61: the hand-inked pendulum (feet = the blade's lowest point), banner (feet = its plinth) and lift (feet = the middle of its deck). The sheet's
  # first cell is an angled wheel, which isn't used: it can't turn.
  "act3_track_props": (2, 2, 176, "rim", [
    Prop("sprite_trap_sun_pendulum", feet_y=0.985, limit=192, box=(512, 0, 1024, 512), halo_box=(170, 250, 365, 425)),
    Prop("sprite_prop_sun_banner", feet_x=0.34, feet_y=0.96, limit=192, box=(0, 512, 512, 1024)),
    Prop("sprite_prop_sunstone_lift", feet_y=0.61, limit=208, box=(512, 512, 1024, 1024), halo_boxes=((70, 100, 190, 225), (320, 100, 445, 225))),
  ]),
  # Session 108: the pendulums' blade by itself. The one that comes and goes, seen at a slant: hanging, swung out towards the view (down to the left) and away from it (up to the right). The sheet's
  # fourth cell isn't used: the one that crosses the screen is seen face on, from the earlier sheet, whose own edge-on views aren't. Both are cut to 155 px a tile (BLADE_TILE); feet = the middle of the ring.
  "pendulum_all_4_iso_sheet": (2, 2, 240, "rim", [
    Prop("pendulum_depth_bottom", feet=(254, 110)), Prop("pendulum_depth_toward", feet=(356, 125)), Prop("pendulum_depth_away", feet=(191, 115)), Prop(""),
  ]),
  "pendulum_all_4_sheet": (2, 2, 232, "rim", [Prop(""), Prop(""), Prop(""), Prop("pendulum_blade_side", feet=(256, 123))]),
  # Session 88: the archways the pendulums hang from, put together by tools/make_sun_archway.py out of the bracket above and the abbey column. The lintel's feet are its gear's hub.
  "act3_sun_archway": (1, 1, 448, "foliage", [
    Prop("sprite_prop_sun_lintel", limit=480, box=(0, 0, 1024, 380), feet=(512, 156)),
    Prop("sprite_prop_sun_post", feet_y=0.94, limit=320, box=(20, 380, 300, 1050)),
    Prop("sprite_prop_sun_beam", feet_y=0.5, limit=396, box=(620, 400, 880, 1350)),
  ]),
  # Session 79: the straight-on lantern alcove, cut out of the wall it was painted in along the outer rim of its arch, pillars and sill (that wall's own bricks
  # are the dungeon walls' texture now: tools/make_wall_bricks.py), and Krag's runed sawblade (feet = its hub, it turns about it).
  "prop_wall_lantern_front": (1, 1, 256, "foliage", [Prop("sprite_prop_wall_lantern_front", feet_y=0.985, limit=256, keep=(
    (374, 240), (382, 234), (484, 237), (491, 244), (489, 253), (541, 267), (584, 298), (623, 336), (651, 375), (671, 417), (683, 473), (697, 476), (700, 482), (700, 533),
    (693, 540), (685, 541), (685, 831), (699, 833), (704, 842), (704, 896), (697, 905), (167, 905), (159, 896), (159, 842), (166, 833), (179, 831), (179, 541), (171, 540),
    (166, 533), (165, 480), (170, 474), (181, 473), (185, 450), (195, 411), (214, 375), (243, 336), (284, 297), (329, 267), (376, 251),
  ))]),
  "hazard_dwarven_sawblade": (1, 1, 256, "foliage", [Prop("sprite_trap_dwarven_sawblade", feet=(512, 512), limit=256)]),
  # Session 66: Archon Solarius's four poses and the Clockwork Sentinel's two, hand-inked on white pages (WHITE_PAGES). No cell has a limit of its own, so a
  # sheet's poses share one scale (their SpriteId heights count on it). Feet = the ground between the talons / the boots.
  "sheet_solarius": (2, 2, 320, "rim", [
    Prop("sprite_boss_solarius", feet=(258, 464)), Prop("sprite_boss_solarius_sweep", feet=(240, 464)),
    Prop("sprite_boss_solarius_channel", feet=(268, 466)), Prop("sprite_boss_solarius_phase2", feet=(256, 466)),
  ]),
  "sheet_clockwork_sentinel": (2, 1, 208, "rim", [
    Prop("sprite_enemy_clockwork_sentinel", feet=(315, 692), box=(0, 0, 590, 756)), Prop("sprite_enemy_clockwork_sentinel_strike", feet=(245, 692), box=(590, 0, 1344, 756)),
  ]),
  # Session 68: Krag's and Belfry Master Corvus's four poses each, on white pages with grey smoke and dust (SMOKY_PAGES). Everyone is cut facing right. The
  # charge's dust and the dash's speed lines cross the middle of the page, hence the boxes. Feet = the ground between the front fists and the hind feet / between the talons.
  "sheet_krag": (2, 2, 320, "rim", [
    Prop("sprite_boss_krag", feet=(268, 446)), Prop("sprite_boss_krag_slam", feet=(275, 446), flip=True),
    Prop("sprite_boss_krag_charge", feet=(270, 436), flip=True, box=(0, 512, 531, 1024)), Prop("sprite_boss_krag_phase2", feet=(246, 460), flip=True, box=(531, 512, 1024, 1024)),
  ]),
  "sheet_corvus": (2, 2, 320, "rim", [
    Prop("sprite_boss_corvus", feet=(236, 462)), Prop("sprite_boss_corvus_dash", feet=(220, 446), box=(488, 0, 1024, 512)),
    Prop("sprite_boss_corvus_toll", feet=(268, 474)), Prop("sprite_boss_corvus_phase2", feet=(250, 466)),
  ]),
  # Session 69: Star-Seer Aelira's four poses, on a white page whose stardust and starlight are painted as fades into it.
  "sheet_aelira": (2, 2, 320, "rim", [
    Prop("sprite_boss_aelira", feet=(266, 474)), Prop("sprite_boss_aelira_sweep", feet=(240, 454)),
    Prop("sprite_boss_aelira_channel", feet=(272, 468)), Prop("sprite_boss_aelira_phase2", feet=(258, 468)),
  ]),
  # Session 70: Lord Malakor's four poses, on a white page whose blade-trail, smoke and rift are painted as violet fades into it.
  "sheet_malakor": (2, 2, 320, "rim", [
    Prop("sprite_boss_malakor", feet=(254, 466)), Prop("sprite_boss_malakor_cleave", feet=(238, 456)),
    Prop("sprite_boss_malakor_channel", feet=(268, 472)), Prop("sprite_boss_malakor_phase2", feet=(256, 470)),
  ]),
  # Session 71: Celestial Sovereign Aurelion's four poses, on a white page: his halo and stars are painted as gold fades into it, the lance's trail and the galaxy he turns as blue ones.
  "sheet_act4_finale_boss": (2, 2, 336, "rim", [
    Prop("sprite_boss_aurelion", feet=(254, 462)), Prop("sprite_boss_aurelion_star_lance", feet=(212, 456)),
    Prop("sprite_boss_aurelion_nova", feet=(246, 474)), Prop("sprite_boss_aurelion_phase2", feet=(256, 474)),
  ]),
  # Session 71: Aurelion's Astral Crown, put together by make_pinnacle_icons.py from his own sheet.
  "act4_astral_crown": (1, 1, 128, "rim", [Prop("sprite_unique_astral_crown", feet_y=0.5, limit=128)]),
  # Session 71: Astronomer Lyra, and the star-crystal, banner and lift that furnish Act IV (recoloured stand-ins in Session 69). The lift's feet are its disc's middle.
  "sheet_act4_npc_props": (4, 1, 208, "rim", [
    # They stand close: each box has its neighbours' corners cut out of it.
    Prop("sprite_npc_astronomer", feet=(175, 580), limit=208, box=(30, 60, 415, 756), erase=(((325, 345), (385, 330), (385, 696), (325, 696)),)),
    Prop("sprite_prop_star_crystal", feet=(177, 572), limit=208, box=(350, 0, 706, 756), erase=(((0, 0), (52, 0), (52, 330), (0, 330)), ((320, 0), (356, 0), (356, 330), (320, 330)))),
    Prop("sprite_prop_star_banner", feet=(121, 638), limit=256, box=(690, 0, 926, 756), erase=(((225, 300), (236, 300), (236, 756), (225, 756)), ((0, 330), (20, 330), (20, 756), (0, 756)))),
    Prop("sprite_prop_starlight_lift", feet=(202, 425), limit=240, box=(915, 0, 1344, 756), erase=(((0, 0), (12, 0), (12, 300), (0, 300)),)),
  ]),
  # Session 70: Act IV's three common creatures (recoloured stand-ins in Session 69). The Stargazer's staff leans over the Golem's fist, hence the boxes and the
  # corners cut out of them. The Owl-Knight looks left on the page.
  "sheet_act4_enemies": (3, 1, 208, "rim", [
    Prop("sprite_enemy_starfall_stargazer", feet=(236, 640), box=(0, 0, 468, 756), erase=(((430, 236), (468, 236), (468, 756), (430, 756)),)),
    Prop("sprite_enemy_astral_golem", feet=(232, 634), box=(438, 0, 905, 756), erase=(((0, 0), (36, 0), (36, 262), (0, 262)),)),
    Prop("sprite_enemy_owl_knight", feet=(225, 628), box=(900, 0, 1344, 756), flip=True),
  ]),
  # Session 70: the Tier 13-15 Rift Crests' own icons (recoloured in Session 69).
  "sheet_rift_crests_13_15": (3, 1, 128, "rim", [
    Prop("sprite_crest_tier13", feet_y=0.5, limit=128), Prop("sprite_crest_tier14", feet_y=0.5, limit=128), Prop("sprite_crest_tier15", feet_y=0.5, limit=128),
  ]),
  # Session 80: the five minibosses' four poses each (idle, attack over cast, second phase), on white pages. Everyone faces right on the page already, so nobody is
  # mirrored. feet = the middle between the feet, on the line of the heels.
  "sheet_vesper": (2, 2, 288, "rim", [
    Prop("sprite_miniboss_vesper", feet=(230, 470)), Prop("sprite_miniboss_vesper_attack", feet=(218, 460)),
    Prop("sprite_miniboss_vesper_cast", feet=(240, 466)), Prop("sprite_miniboss_vesper_phase2", feet=(230, 466)),
  ]),
  "sheet_hrungar": (2, 2, 288, "rim", [
    Prop("sprite_miniboss_hrungar", feet=(232, 462)), Prop("sprite_miniboss_hrungar_attack", feet=(180, 446)),
    Prop("sprite_miniboss_hrungar_cast", feet=(262, 478)), Prop("sprite_miniboss_hrungar_phase2", feet=(230, 466)),
  ]),
  "sheet_gorrath": (2, 2, 288, "rim", [
    Prop("sprite_miniboss_gorrath", feet=(232, 464)), Prop("sprite_miniboss_gorrath_attack", feet=(212, 462)),
    Prop("sprite_miniboss_gorrath_cast", feet=(230, 470)), Prop("sprite_miniboss_gorrath_phase2", feet=(240, 472)),
  ]),
  "sheet_aurek": (2, 2, 288, "rim", [
    Prop("sprite_miniboss_aurek", feet=(262, 474)), Prop("sprite_miniboss_aurek_attack", feet=(226, 456)),
    Prop("sprite_miniboss_aurek_cast", feet=(270, 476)), Prop("sprite_miniboss_aurek_phase2", feet=(244, 462)),
  ]),
  "sheet_ysolde": (2, 2, 288, "rim", [
    Prop("sprite_miniboss_ysolde", feet=(250, 466)), Prop("sprite_miniboss_ysolde_attack", feet=(180, 460)),
    Prop("sprite_miniboss_ysolde_cast", feet=(246, 470)), Prop("sprite_miniboss_ysolde_phase2", feet=(254, 474)),
  ]),
  # Session 66: the Tier 9-12 Rift Crests' own icons (they were Tiers 5-8 in new inks), on a white page; unevenly spaced, hence the boxes.
  "sheet_rift_crests_9_12": (4, 1, 128, "rim", [
    Prop("sprite_crest_tier9", feet_y=0.5, limit=128, box=(0, 0, 355, 756)), Prop("sprite_crest_tier10", feet_y=0.5, limit=128, box=(355, 0, 660, 756)),
    Prop("sprite_crest_tier11", feet_y=0.5, limit=128, box=(660, 0, 993, 756)), Prop("sprite_crest_tier12", feet_y=0.5, limit=128, box=(993, 0, 1344, 756)),
  ]),
  "smithy_anvil": (1, 1, 144, "rim",[Prop("sprite_smithy_anvil", feet_x=0.56, feet_y=0.9, limit=144)]),
  "smithy_furnace": (1, 1, 176, "rim", [Prop("sprite_smithy_furnace", feet_x=0.52, feet_y=0.9, smoke=(400, 0, 760, 158), ground=0.74, limit=176)]),
  # Session 99: the six Vision Realms' Guardians (idle, two attacks, hurt) and their creatures, each frame as large as its limit allows (SpriteArt keeps the poses one size).
  "brambleheart_boss_sheet": (2, 2, 256, "rim", [
    Prop("sprite_guardian_brambleheart", feet=(290, 395), limit=256), Prop("sprite_guardian_brambleheart_attack", feet=(190, 392), limit=256), Prop("sprite_guardian_brambleheart_slam", feet=(300, 385), limit=256), Prop("sprite_guardian_brambleheart_hurt", feet=(270, 385), limit=256),
  ]),
  "thalassor_kraken_sheet": (2, 2, 256, "rim", [
    Prop("sprite_guardian_thalassor", feet=(290, 370), limit=256), Prop("sprite_guardian_thalassor_attack", feet=(290, 370), limit=256), Prop("sprite_guardian_thalassor_slam", feet=(290, 370), limit=256), Prop("sprite_guardian_thalassor_hurt", feet=(290, 370), limit=256),
  ]),
  "mycelia_boss_sheet": (2, 2, 256, "rim", [
    Prop("sprite_guardian_mycelia", feet=(300, 375), limit=256), Prop("sprite_guardian_mycelia_attack", feet=(350, 375), limit=256), Prop("sprite_guardian_mycelia_slam", feet=(310, 375), limit=256), Prop("sprite_guardian_mycelia_hurt", feet=(290, 360), limit=256),
  ]),
  "vesper_ix_boss_sheet": (2, 2, 256, "rim", [
    Prop("sprite_guardian_vesper_ix", feet=(280, 397), limit=256), Prop("sprite_guardian_vesper_ix_attack", feet=(255, 385), limit=256), Prop("sprite_guardian_vesper_ix_slam", feet=(290, 365), limit=256), Prop("sprite_guardian_vesper_ix_hurt", feet=(270, 385), limit=256),
  ]),
  "pyrrhus_boss_sheet": (2, 2, 256, "rim", [
    Prop("sprite_guardian_pyrrhus", feet=(290, 395), limit=256), Prop("sprite_guardian_pyrrhus_attack", feet=(215, 375), limit=256), Prop("sprite_guardian_pyrrhus_slam", feet=(290, 385), limit=256), Prop("sprite_guardian_pyrrhus_hurt", feet=(285, 368), limit=256),
  ]),
  "nyx_vael_boss_sheet": (2, 2, 256, "rim", [
    Prop("sprite_guardian_nyx_vael", feet=(285, 395), limit=256), Prop("sprite_guardian_nyx_vael_attack", feet=(290, 392), limit=256), Prop("sprite_guardian_nyx_vael_slam", feet=(290, 385), limit=256), Prop("sprite_guardian_nyx_vael_hurt", feet=(285, 390), limit=256),
  ]),
  "whispering_glade_enemies_sheet": (2, 2, 160, "rim", [
    Prop("sprite_realm_briar_wolf", feet=(240, 365), limit=160), Prop("sprite_realm_thorn_sprite", feet=(290, 395), limit=160), Prop("sprite_realm_briar_hedge_knight", feet=(305, 375), limit=160), Prop("sprite_realm_sapling_treant", feet=(290, 395), limit=160),
  ]),
  "tideworn_pirates_sheet": (2, 2, 160, "rim", [
    Prop("sprite_realm_barnacle_corsair", feet=(290, 390), limit=160), Prop("sprite_realm_salt_wraith", feet=(310, 392), limit=160), Prop("sprite_realm_anchor_brute", feet=(340, 390), limit=160), Prop("sprite_realm_tide_gunner", feet=(290, 388), limit=160),
  ]),
  "sunken_root_enemies_sheet": (2, 2, 160, "rim", [
    Prop("sprite_realm_chitin_scarab", feet=(300, 375), limit=160), Prop("sprite_realm_spore_weaver", feet=(300, 385), limit=160), Prop("sprite_realm_root_crawler", feet=(290, 350), limit=160), Prop("sprite_realm_cavern_golem", feet=(300, 388), limit=160),
  ]),
  "clockwork_belfry_enemies_sheet": (2, 2, 160, "rim", [
    Prop("sprite_realm_clockwork_hound", feet=(260, 365), limit=160), Prop("sprite_realm_rune_automaton", feet=(290, 370), limit=160), Prop("sprite_realm_gear_sentinel", feet=(290, 375), limit=160), Prop("sprite_realm_steam_juggernaut", feet=(300, 392), limit=160),
  ]),
  "sunstone_spire_enemies_sheet": (2, 2, 160, "rim", [
    Prop("sprite_realm_sun_acolyte", feet=(300, 385), limit=160), Prop("sprite_realm_ember_drake", feet=(290, 350), limit=160, flip=True), Prop("sprite_realm_dawn_blade", feet=(300, 370), limit=160), Prop("sprite_realm_sun_construct", feet=(285, 390), limit=160),
  ]),
  "starfall_sanctum_enemies_sheet": (2, 2, 160, "rim", [
    Prop("sprite_realm_void_stalker", feet=(300, 370), limit=160), Prop("sprite_realm_star_wraith", feet=(300, 385), limit=160), Prop("sprite_realm_eclipsed_knight", feet=(310, 385), limit=160), Prop("sprite_realm_astral_titan", feet=(290, 385), limit=160),
  ]),
  # Session 103: Aetherion, the Celestial Apex (standing, his Star-Beam, his Meteor Slam, and Eclipsed), and the four of his Vanguard.
  "aetherion_apex_boss_sheet": (2, 2, 256, "rim", [
    Prop("sprite_boss_aetherion", feet=(298, 402), limit=256), Prop("sprite_boss_aetherion_beam", feet=(272, 402), limit=256),
    Prop("sprite_boss_aetherion_slam", feet=(275, 376), limit=256), Prop("sprite_boss_aetherion_eclipsed", feet=(290, 396), limit=256),
  ]),
  "celestial_apex_enemies_sheet": (2, 2, 160, "rim", [
    Prop("sprite_apex_seraph_hound", feet=(265, 445), limit=160, flip=True), Prop("sprite_apex_star_weaver", feet=(272, 474), limit=160),
    Prop("sprite_apex_sun_warden", feet=(250, 458), limit=160), Prop("sprite_apex_eclipse_herald", feet=(268, 440), limit=160),
  ]),
}
# Session 21: a character's frames in manifest order; the first (idle) is the one the others register against.
POSE_ORDER = ("idle", "action", "run", "hurt")
# Session 66: sheets of fine, hard-inked detail that quality 85 blurs past LOSSY_MAX_ERROR: kept lossless, and crisp.
LOSSLESS_PROPS = {"act3_pinnacle_uniques", "act4_astral_crown", "sheet_solarius", "sheet_clockwork_sentinel", "sheet_rift_crests_9_12", "sheet_krag", "sheet_corvus", "sheet_aelira", "sheet_malakor", "sheet_act4_enemies", "sheet_rift_crests_13_15", "sheet_act4_finale_boss", "sheet_act4_npc_props", "sheet_vesper", "sheet_hrungar", "sheet_gorrath", "sheet_aurek", "sheet_ysolde", "pendulum_all_4_iso_sheet", "pendulum_all_4_sheet"}
# Session 66: sheets on a white page -> discs (x, y, radius in sheet px) of white-hot light that stays, though ink closes it in as it does a gap (see key_white).
WHITE_PAGES: dict[str, tuple[tuple[int, int, int], ...]] = {
  # The sweep's, the channel's and the second phase's suns, and the flame in his hand.
  "sheet_solarius": ((918, 352, 18), (147, 593, 17), (378, 642, 31), (612, 686, 16)),
  "sheet_clockwork_sentinel": (),
  "sheet_rift_crests_9_12": ((832, 380, 56), (1153, 380, 44)),
  "sheet_krag": (),
  "sheet_corvus": (),
  # Session 80: the flames in Vesper's lantern and the white heart of the fire in her second phase; Ysolde's sunlit scimitars, pauldron and the wing behind her falcon.
  "sheet_vesper": ((178, 406, 8), (596, 315, 8), (888, 820, 22), (914, 892, 6)),
  "sheet_hrungar": (),
  "sheet_gorrath": (),
  "sheet_aurek": (),
  # The shine on the blades' tips; the rings are open.
  "pendulum_all_4_sheet": (),
  "pendulum_all_4_iso_sheet": ((591, 197, 5), (591, 184, 5), (592, 208, 6), (594, 220, 6), (107, 402, 5), *((x, 934 - (x - 84) // 2, 5) for x in range(84, 122, 4)), (423, 219, 5), (602, 253, 5), (83, 413, 5)),
  "sheet_ysolde": (
    (890, 300, 6), (894, 303, 6), (899, 306, 6), (903, 310, 6), (908, 313, 6), (912, 316, 6), (916, 320, 6), (921, 324, 7), (926, 327, 8), (930, 331, 8), (935, 336, 8), (939, 341, 9),
    (944, 346, 9), (948, 352, 8), (952, 357, 8), (956, 363, 7), (958, 368, 6), (961, 373, 6), (964, 378, 5), (966, 383, 4), (160, 680, 6), (160, 674, 6), (159, 668, 6), (158, 661, 7),
    (158, 655, 7), (158, 649, 7), (157, 643, 7), (157, 637, 8), (156, 631, 8), (156, 625, 8), (156, 619, 8), (156, 612, 8), (156, 606, 8), (156, 600, 8), (156, 594, 8), (156, 589, 8),
    (157, 584, 8), (157, 578, 8), (158, 572, 7), (160, 566, 7), (161, 560, 6), (163, 555, 5), (164, 550, 4), (166, 545, 3), (738, 726, 6), (890, 643, 16), (908, 640, 12), (922, 628, 9),
  ),
  "prop_wall_lantern_front": (),
  "hazard_dwarven_sawblade": ((519, 111, 12), (496, 119, 14), (621, 127, 14)),  # the shine on three teeth
  # The orb's star and ring, the medallions' white gems, the stars in her wings and the glints on her glaive.
  "sheet_aelira": (
    (340, 588, 22), (304, 605, 4), (373, 567, 4), (238, 772, 12), (752, 771, 12), (243, 233, 12), (977, 633, 5), (970, 608, 5), (682, 674, 5), (556, 632, 5),
    (728, 562, 5), (113, 76, 5), (987, 236, 9), (975, 218, 9), (978, 243, 5), (896, 333, 5), (939, 304, 9),
  ),
  # His second phase's burning heart and eyes; the Stargazer's lantern glass and staff-star, and the shine on the Owl-Knight's blade; the Crests' star, gem and heart.
  "sheet_malakor": ((768, 718, 14), (758, 651, 6), (777, 651, 6)),
  "sheet_act4_enemies": ((126, 246, 29), (402, 173, 11), (914, 320, 14)),
  "sheet_act4_finale_boss": (),  # see PAINTED_WHITE
  "sheet_act4_npc_props": (),
  "sheet_rift_crests_13_15": ((239, 379, 13), (653, 358, 12), (661, 360, 8), (1100, 372, 34), (1093, 256, 20)),
}
# Session 68: white pages whose smoke, dust and speed lines are painted as grey fades into the page: they become translucent smoke (see key_white).
# Session 99: pages whose light, smoke and spray fade into the white in every colour at once (key_soft). The numbers: discs (x, y, radius) of white paint that is no page.
SOFT_PAGES: dict[str, tuple[tuple[int, int, int], ...]] = {s: () for s in (
  "brambleheart_boss_sheet", "thalassor_kraken_sheet", "mycelia_boss_sheet", "vesper_ix_boss_sheet", "pyrrhus_boss_sheet", "nyx_vael_boss_sheet", "whispering_glade_enemies_sheet",
  "tideworn_pirates_sheet", "sunken_root_enemies_sheet", "clockwork_belfry_enemies_sheet", "sunstone_spire_enemies_sheet", "starfall_sanctum_enemies_sheet",
  "aetherion_apex_boss_sheet", "celestial_apex_enemies_sheet",
)}
# Session 103: soft pages with white-hot light on them -> polygons (sheet px) in which light keeps its own pale colour and its white heart stays (see keep_light), and how far
# inside the polygon's box, right and bottom, it dies away (px).
LIGHT_PAGES: dict[str, tuple[tuple[tuple[tuple[int, int], ...], tuple[int, int]], ...]] = {
  # The Prismatic Star-Beam, and the pillar and ring of the Crown Meteor Slam.
  "aetherion_apex_boss_sheet": (
    (((866, 192), (888, 186), (950, 196), (1040, 150), (1152, 110), (1152, 432), (985, 432), (900, 262)), (210, 60)),
    (((318, 455), (372, 480), (412, 560), (425, 640), (490, 600), (520, 640), (572, 780), (560, 862), (232, 862), (240, 780), (335, 745), (352, 690), (392, 640), (380, 560)), (8, 6)),
  ),
}
SMOKY_PAGES = {"sheet_krag", "sheet_corvus", "sheet_hrungar"}
# Session 80: white pages with near-white grain and faint shadows on them (see key_white's thin).
THIN_PAGES = {"sheet_vesper", "sheet_hrungar", "sheet_gorrath", "sheet_aurek", "sheet_ysolde"}
# Session 69: white pages with blue starlight painted as a fade into the page -> the boxes it is in: the star Aelira calls down, and the rim of her glaive's trail.
STARLIT_PAGES: dict[str, tuple[tuple[int, int, int, int], ...]] = {
  "sheet_aelira": ((270, 530, 410, 642), (984, 180, 1008, 330)),
  # Session 80: the light round Vesper's lantern, and her halberd's trail.
  "sheet_vesper": ((100, 360, 250, 470), (530, 240, 690, 385), (720, 380, 935, 440), (345, 630, 490, 790)),
  # Session 70: the smoke off his blade, the trail of its cleave, the rift in his hand and the violet of his second phase's eyes and blade.
  "sheet_malakor": ((326, 270, 430, 425), (660, 80, 1000, 460), (300, 536, 490, 820), (515, 530, 1010, 740)),
  # The Stargazer's lantern.
  "sheet_act4_enemies": ((60, 160, 200, 330),),
}
# Session 70: what counts as such light on a sheet where it isn't blue (r, g, b), how deep it is followed, and how solid it gets.
STARLIT_HUES = {
  "sheet_malakor": (lambda r, g, b: b >= g - 2 and r >= g - 6 and b >= r - 4, 0.42, 2.2),
  "sheet_act4_enemies": (lambda r, g, b: g >= r - 2 and b >= r - 2 and abs(g - b) < 40, 0.62, 1.5),
}
# Session 68: gaps in the art (a point in each) too small to be told from a glint: rents in Corvus's cloak.
WHITE_GAPS: dict[str, tuple[tuple[int, int], ...]] = {"sheet_corvus": ((137, 358), (233, 395), (555, 220), (559, 219), (610, 263), (613, 247), (340, 544), (346, 543)),
  # Session 79: the sawblade's slots.
  "hazard_dwarven_sawblade": ((325, 325), (700, 325), (325, 702), (700, 702), (750, 386), (757, 402), (766, 422), (773, 444), (249, 569), (257, 594), (268, 619), (285, 656)),
  "sheet_malakor": ((357, 358), (283, 903), (132, 354), (614, 304), (588, 682), (784, 371), (252, 912), (255, 910), (615, 847), (351, 855)), "sheet_act4_enemies": ((340, 529),),
}
# Session 71: white pages whose art is itself painted white (an owl's plumage, marble): what ink closes in is paint there, and page only at a WHITE_GAPS point. Light
# fades into the page only in these regions (how many px in from the page it is solid, 0 = it stays as thin as it was painted; the corners in sheet px) and in loose
# stars and dust, and it keeps its full brightness as it thins (see key_painted).
PAINTED_WHITE: dict[str, tuple[tuple[int, tuple[tuple[int, int], ...]], ...]] = {
  "sheet_act4_finale_boss": (
    # His staff's star; the lance's trail in three parts; the galaxy, the light about his staff; the second phase's halo, and the compass and orbit at his hands.
    (0, ((372, 60), (470, 44), (470, 175), (388, 175))),
    (10, ((760, 70), (868, 84), (868, 98), (760, 84))),
    (10, ((905, 112), (1000, 170), (1014, 290), (1014, 480), (700, 480), (665, 462), (665, 433), (790, 433), (800, 405), (850, 370), (880, 346), (866, 330), (890, 300), (930, 250), (935, 200))),
    (10, ((570, 381), (600, 383), (640, 414), (630, 426), (600, 416))),
    (14, ((95, 533), (415, 533), (415, 600), (395, 625), (385, 636), (340, 640), (340, 664), (282, 664), (275, 663), (262, 670), (245, 672), (228, 670), (212, 663), (211, 662), (186, 668), (180, 652), (168, 634), (155, 640), (140, 632), (128, 632), (125, 650), (95, 650))),
    (8, ((376, 690), (392, 690), (392, 645), (482, 632), (482, 765), (455, 816), (398, 812), (368, 806), (376, 795), (400, 782))),
    (0, ((698, 603), (720, 560), (817, 560), (850, 617), (857, 637), (841, 676), (822, 691), (811, 694), (804, 680), (803, 663), (804, 639), (787, 656), (768, 653), (750, 656), (733, 639), (733, 667), (732, 683), (726, 693), (715, 689), (702, 678), (690, 652))),
    (0, ((547, 723), (627, 723), (627, 767), (620, 797), (635, 832), (633, 840), (613, 853), (580, 820), (547, 787))),
    (0, ((911, 733), (933, 723), (997, 747), (997, 820), (950, 817), (943, 850), (920, 853), (904, 845), (917, 820), (909, 810), (912, 787))),
  ),
  "sheet_act4_npc_props": (),  # all ink and paint
}
# Between his halo's rings and his staff's spokes, his arms and his wings; under Lyra's satchel strap, and about the banner's cords and loops.
WHITE_GAPS["sheet_act4_npc_props"] = ((105, 430), (792, 191), (829, 191), (771, 209), (801, 211), (824, 213), (856, 210))
WHITE_GAPS["sheet_act4_finale_boss"] = ((246, 54), (266, 51), (260, 66), (277, 72), (240, 72), (271, 84), (138, 284), (340, 293), (775, 117), (801, 115), (783, 132), (805, 134), (770, 134), (898, 260), (861, 340), (758, 383), (698, 428), (159, 640), (167, 654), (200, 678), (242, 668), (402, 713), (413, 725), (416, 773), (398, 108), (394, 127), (426, 136), (415, 142), (246, 84), (107, 323), (246, 454), (772, 150), (801, 146))
# Session 80: rents in cloaks, and the page between roots, chains and straps.
WHITE_GAPS["sheet_vesper"] = ((661, 889), (658, 893), (650, 866), (649, 868), (647, 870), (111, 876), (147, 886), (146, 888), (151, 430), (152, 431), (119, 383))
WHITE_GAPS["sheet_hrungar"] = ((757, 894), (779, 280), (778, 281), (772, 302))
WHITE_GAPS["sheet_gorrath"] = ((239, 914), (187, 397), (186, 398), (102, 970), (104, 970), (378, 989), (437, 965), (155, 975), (429, 986))
WHITE_GAPS["sheet_aurek"] = ((639, 811), (136, 886), (176, 190), (174, 191), (340, 380), (342, 383), (184, 586), (176, 566))
WHITE_GAPS["sheet_ysolde"] = ((210, 119), (209, 121), (208, 123), (207, 125), (206, 127), (306, 276), (307, 277), (309, 278), (706, 840), (705, 842), (704, 843), (822, 820), (832, 827), (834, 839), (841, 839), (842, 841), (847, 843), (710, 831), (706, 840), (704, 843), (711, 844), (700, 845))
# Sheets that live outside raw_sprites/ (none at present).
SHEET_DIRS: dict[str, Path] = {}


@dataclass
class Frame:
  name: str
  width: int
  height: int
  anchor_x: float
  anchor_y: float
  body_height: int  # feet to the top of the body blob, px
  image: Image.Image | None = field(default=None, repr=False)  # the full-resolution crop until it is saved
  limit: int = STANDARD_PX  # longest side once downscaled
  sprite: str = ""  # the character's base name (its frames share one scale)
  pose: str = "idle"
  lossy: bool = False

  @property
  def order(self) -> tuple[str, int]:
    return (self.sprite, POSE_ORDER.index(self.pose))


def downscale(img: Image.Image, s: float) -> Image.Image:
  """[img] scaled by [s] with LANCZOS on premultiplied alpha (no dark halos), ringing cleared, OUT_PAD added."""
  w, h = max(1, round(img.width * s)), max(1, round(img.height * s))
  small = img.convert("RGBa").resize((w, h), Image.Resampling.LANCZOS).convert("RGBA")
  a = small.getchannel("A").point(lambda v: 0 if v < MIN_KEEP_ALPHA else v)
  small.putalpha(a)
  out = Image.new("RGBA", (w + 2 * OUT_PAD, h + 2 * OUT_PAD), (0, 0, 0, 0))
  out.paste(small, (OUT_PAD, OUT_PAD))
  return visible(out)


def shrink_group(group: list[Frame]) -> None:
  """Downscales every frame of a sprite by one factor so the largest fits its limit, then saves them."""
  limit = group[0].limit - 2 * OUT_PAD
  s = min(1.0, limit / max(max(f.width, f.height) for f in group))
  for f in group:
    img = downscale(f.image, s)
    f.width, f.height = img.size
    f.anchor_x = round(f.anchor_x * s + OUT_PAD, 1)
    f.anchor_y = round(f.anchor_y * s + OUT_PAD, 1)
    f.body_height = max(1, round(f.body_height * s))
    save_frame(img, f.name, f.lossy)
    f.image = None


def pixels(img: Image.Image) -> list[tuple[int, ...]]:
  """Row-major pixel tuples (Pillow 12 renamed getdata to get_flattened_data)."""
  get = getattr(img, "get_flattened_data", None) or img.getdata
  return list(get())


def key_colour(px: list[tuple[int, int, int]], w: int, h: int) -> tuple[int, int, int]:
  border = [px[x] for x in range(w)] + [px[(h - 1) * w + x] for x in range(w)]
  border += [px[y * w] for y in range(h)] + [px[y * w + w - 1] for y in range(h)]
  return tuple(sorted(c[i] for c in border)[len(border) // 2] for i in range(3))  # type: ignore[return-value]


def distance_to_page(bg: bytearray, w: int, h: int, reach: int) -> list[int]:
  """BFS distance (4-connected, capped at reach + 1) from every pixel to the nearest page pixel."""
  far = reach + 1
  dist = [far] * (w * h)
  q: deque[int] = deque()
  for i in range(w * h):
    if bg[i]:
      dist[i] = 0
      q.append(i)
  while q:
    i = q.popleft()
    d = dist[i] + 1
    if d > reach:
      continue
    x, y = i % w, i // w
    for j in (i - 1 if x > 0 else -1, i + 1 if x < w - 1 else -1, i - w if y > 0 else -1, i + w if y < h - 1 else -1):
      if j >= 0 and dist[j] > d:
        dist[j] = d
        q.append(j)
  return dist


def key_channels(key: tuple[int, int, int]) -> tuple[list[int], list[int]]:
  """Session 21: the key's bright channels and its dark ones (magenta: R, B over G; chroma green: G over R, B)."""
  high = [i for i in range(3) if key[i] >= 128]
  low = [i for i in range(3) if key[i] < 128]
  return high, low


def spill_of(c: tuple[int, ...], high: list[int], low: list[int]) -> int:
  """How strongly a pixel leans toward the key's hue: min(bright channels) - max(dark channels)."""
  return min(c[i] for i in high) - max(c[i] for i in low)


def despill_magenta(c: tuple[int, int, int, int], mode: str) -> tuple[int, int, int, int]:
  """Session 26: takes the page's magenta cast out of one pixel near the page (see DESPILL)."""
  r, g, b, a = c
  if mode in ("foliage", "wood"):  # "wood" (Session 27) also cleans the shadows under the broken heaps
    # Ferns, moss and stone never have both red and blue above green.
    excess = min(r, b) - g + 12
    if excess > 0:
      return (max(0, r - excess), min(255, g + excess // 4), max(0, b - excess), a)
  elif mode == "rim":  # Session 28: only what is plainly the page (hot pink), so lavender, berries and violet stay
    excess = min(r, b) - g
    if excess > 24 and abs(r - b) < 70:
      return (max(0, r - excess), min(255, g + excess // 6), max(0, b - excess), a)
  elif mode == "glow":
    excess = min(r, b) - g
    if excess > 0:
      r, b = r - excess // 2, round(b - excess * 0.6)
      g = min(255, g + excess // 4)
    if r > 165 and r > b + 12 and b > g - 60:
      # The sparks and the rim's pale gold, painted over magenta, read pink: back to gold.
      shift = (b - g + 60) * 0.6
      return (r, min(round(r * 0.92), round(g + shift * 0.7)), max(0, round(b - shift)), a)
    return (r, g, b, a)
  elif mode == "violet":
    # Session 27, the Rift Stone: its light is violet-pink on purpose, so only the page's own hot pink (as much red as
    # blue) is cooled to violet.
    excess = min(r, b) - g
    if excess > 40 and r > b - 30:
      return (max(0, round(r - excess * 0.45)), min(255, g + excess // 8), b, a)
    if 0 < excess <= 40:
      return (max(0, r - excess // 2), g, b, a)
  elif mode == "gem":
    # Session 27, the shrines: each halo fades into the page; take the page's share back out, keeping the gem's hue.
    excess = min(r, b) - g
    if excess > 0:
      if b > r + 8:  # the cyan gem
        return (max(0, r - excess), min(255, g + excess // 3), b, a)
      return (r, g + excess // 6, max(0, b - excess), a)  # crimson gem, bronze, ferns
  elif r > 205 and g > 95 and b > g - 45:
    # Light, pink-leaning: the trails and sparks (the cape and scarf are darker, the fur has far less blue).
    shift = (b - g + 45) * 0.5
    return (r, min(round(r * 0.93), round(g + shift)), max(0, round(b - shift)), a)
  return c


def key_out(img: Image.Image, despill: str | None = None) -> Image.Image:
  rgb = img.convert("RGB")
  w, h = rgb.size
  px = pixels(rgb)
  kr, kg, kb = key_colour(px, w, h)
  high, low = key_channels((kr, kg, kb))
  key_spill = max(1, spill_of((kr, kg, kb), high, low))
  green_key = high == [1]
  kd2 = KEY_DISTANCE * KEY_DISTANCE
  bg = bytearray(w * h)
  for i, (r, g, b) in enumerate(px):
    if (r - kr) ** 2 + (g - kg) ** 2 + (b - kb) ** 2 <= kd2:
      bg[i] = 1
  dist = distance_to_page(bg, w, h, SOFT_REACH)
  out = []
  for i, (r, g, b) in enumerate(px):
    if bg[i]:
      out.append((0, 0, 0, 0))
      continue
    d = dist[i]
    c = (r, g, b)
    spill = spill_of(c, high, low) / key_spill
    # Clearly key-tinted (for magenta: R and B both well above G and close to each other).
    key_hue = spill_of(c, high, low) > 40 and (len(high) < 2 or abs(c[high[0]] - c[high[1]]) < 90)
    if d <= EDGE_FEATHER or (d <= SOFT_REACH and key_hue and spill > SOFT_SPILL):
      a = 1.0 - max(0.0, min(1.0, spill))
      if d > EDGE_FEATHER:
        a = max(a, 0.0)
      if a < MIN_ALPHA:
        out.append((0, 0, 0, 0))
        continue
      if a < 1.0:
        r = round((r - (1 - a) * kr) / a)
        g = round((g - (1 - a) * kg) / a)
        b = round((b - (1 - a) * kb) / a)
      out.append((max(0, min(255, r)), max(0, min(255, g)), max(0, min(255, b)), round(a * 255)))
    else:
      out.append((r, g, b, 255))
    if green_key and d <= SOFT_REACH:
      # Session 21 despill: translucent white slash trails and smoke painted over the green page keep a green cast.
      # Light pixels near the page that lean green get G pulled down to their R/B level (the olive cloak is darker,
      # so it keeps its hue). Magenta sheets skip this, so their output is unchanged.
      r2, g2, b2, a2 = out[-1]
      if a2 and min(r2, b2) >= DESPILL_LIGHT and g2 > max(r2, b2) + 6:
        out[-1] = (r2, max(r2, b2) + 4, b2, a2)
    # The vortex is see-through all over, so strongly magenta patches deep inside it are page showing through too.
    inside = (despill == "glow" and spill > 0.15) or (despill == "wood" and spill > 0.02)
    if despill and (d <= SOFT_REACH or inside) and out[-1][3]:
      out[-1] = despill_magenta(out[-1], despill)
  res = Image.new("RGBA", (w, h))
  res.putdata(out)
  return res


def warm_glow(img: Image.Image) -> Image.Image:
  """Turns magenta-tinted halo pixels (blue clearly above green, warm red) into translucent orange glow."""
  out = img.copy()
  px = out.load()
  for y in range(out.height):
    for x in range(out.width):
      r, g, b, a = px[x, y]
      # Halo pixels: warm red with blue at or above green (salmon fringe, pink core). Flames proper
      # have blue well below green and are left alone.
      if a == 0 or r < 150 or g > 190 or b < g - 4:
        continue
      tint = min(1.0, max(0.25, (b - g + 30) / 140))  # how much of the pixel is the magenta page
      na = round(a * (1 - 0.7 * tint))
      if na < 12:
        px[x, y] = (0, 0, 0, 0)
        continue
      px[x, y] = (255, min(255, max(g, 120) + 40), max(30, g - 30), na)
  return out


def components(alpha: bytes, w: int, h: int) -> list[list[int]]:
  """8-connected components of pixels with alpha > 25, largest first."""
  seen = bytearray(w * h)
  comps: list[list[int]] = []
  for start in range(w * h):
    if seen[start] or alpha[start] <= 25:
      continue
    seen[start] = 1
    comp = [start]
    q = deque([start])
    while q:
      i = q.popleft()
      x, y = i % w, i // w
      for dy in (-1, 0, 1):
        ny = y + dy
        if ny < 0 or ny >= h:
          continue
        for dx in (-1, 0, 1):
          nx = x + dx
          if nx < 0 or nx >= w:
            continue
          j = ny * w + nx
          if not seen[j] and alpha[j] > 25:
            seen[j] = 1
            comp.append(j)
            q.append(j)
    comps.append(comp)
  comps.sort(key=len, reverse=True)
  return comps


def bbox(comp: list[int], w: int) -> tuple[int, int, int, int]:
  xs = [i % w for i in comp]
  ys = [i // w for i in comp]
  return min(xs), min(ys), max(xs), max(ys)


def box_distance(x: float, y: float, b: tuple[int, int, int, int]) -> float:
  dx = max(b[0] - x, 0, x - b[2])
  dy = max(b[1] - y, 0, y - b[3])
  return (dx * dx + dy * dy) ** 0.5


def slice_sheet(path: Path, sprites: list[Sprite], preview: Path | None) -> list[Frame]:
  keyed = key_out(Image.open(path), DESPILL.get(path.stem))
  w, h = keyed.size
  alpha = keyed.getchannel("A").tobytes()
  comps = components(alpha, w, h)
  n_rows = len(sprites[0].poses)
  n = len(sprites) * n_rows
  if len(comps) < n:
    raise SystemExit(f"{path.name}: found {len(comps)} blobs, expected at least {n}")
  bodies = comps[:n]
  if n_rows > 1 and len(comps) > n and len(comps[n]) * 4 > len(bodies[-1]):
    raise SystemExit(f"{path.name}: blob {n} ({len(comps[n])} px) is too close to the smallest body ({len(bodies[-1])} px)")
  boxes = [bbox(c, w) for c in bodies]

  def row_of(y: float) -> int:
    return min(n_rows - 1, int(y * n_rows / h))

  # Reading order: row by the body's vertical centre, then left to right.
  order = sorted(range(n), key=lambda k: (row_of((boxes[k][1] + boxes[k][3]) / 2), boxes[k][0]))
  rows = [order[r * len(sprites) : (r + 1) * len(sprites)] for r in range(n_rows)]
  for r, row in enumerate(rows):
    for k in row:
      if row_of((boxes[k][1] + boxes[k][3]) / 2) != r:
        raise SystemExit(f"{path.name}: expected {len(sprites)} bodies per row")
  members: dict[int, list[int]] = {k: list(bodies[k]) for k in range(n)}
  for comp in comps[n:]:
    if len(comp) < MIN_SATELLITE_PX:
      continue
    cx = sum(i % w for i in comp) / len(comp)
    cy = sum(i // w for i in comp) / len(comp)
    row = rows[row_of(cy)]
    best = min(row, key=lambda k: box_distance(cx, cy, boxes[k]))
    members[best].extend(comp)

  frames: list[Frame] = []
  for r in range(n_rows):
    for col, sprite in enumerate(sprites):
      pose = sprite.poses[r]
      k = rows[r][col]
      keep = bytearray(w * h)
      for i in members[k]:
        keep[i] = 1
      x0, y0, x1, y1 = bbox(members[k], w)
      x0, y0 = max(0, x0 - PAD), max(0, y0 - PAD)
      x1, y1 = min(w - 1, x1 + PAD), min(h - 1, y1 + PAD)
      crop = Image.new("RGBA", (x1 - x0 + 1, y1 - y0 + 1))
      src = keyed.load()
      dst = crop.load()
      for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
          if keep[y * w + x]:
            dst[x - x0, y - y0] = src[x, y]
      # Feet anchor from the body blob alone (effects such as splashes don't move it).
      body = bodies[k]
      bx0, by0, bx1, by1 = boxes[k]
      band = max(2, round((by1 - by0) * FOOT_BAND))
      feet = [i % w for i in body if i // w >= by1 - band]
      ax = sum(feet) / len(feet) - x0
      ay = by1 - y0 + 0.5
      if sprite.warm_glow:
        crop = warm_glow(crop)
      if sprite.fade_top:
        ramp = crop.getchannel("A")
        ramp.paste(0, (0, 0, crop.width, sprite.fade_top))
        for y in range(sprite.fade_top):
          row = crop.getchannel("A").crop((0, y, crop.width, y + 1)).point(lambda v, k=y / sprite.fade_top: round(v * k * k))
          ramp.paste(row, (0, y))
        crop.putalpha(ramp)
      if sprite.flip:
        crop = crop.transpose(Image.Transpose.FLIP_LEFT_RIGHT)
        ax = crop.width - ax
      if pose == "idle" and sprite.feet_x is not None:
        ax = crop.width * sprite.feet_x
      tall = by1 - by0 + 1
      if sprite.feet_y is not None:
        tall -= round(ay - crop.height * sprite.feet_y)
        ay = crop.height * sprite.feet_y
      name = sprite.name if len(sprite.poses) == 1 else f"{sprite.name}_{pose}"
      limit = BOSS_PX if path.stem in BOSS_SHEETS else LIMITS.get(path.stem, STANDARD_PX)
      lossy = path.stem in LOSSY_SHEETS
      frames.append(Frame(name, crop.width, crop.height, round(ax, 1), round(ay, 1), tall, crop, limit, sprite.name, pose, lossy))
  return frames


def rebuild_halo(cell: Image.Image, raw: Image.Image, halo: tuple[int, int, int]) -> Image.Image:
  """Session 27: the gem's halo (page-tinted paint in the upper half of [raw]) as [halo] light whose alpha is its share of the paint."""
  out = cell.copy()
  dst, src = out.load(), raw.load()
  for y in range(cell.height // 2):
    for x in range(cell.width):
      r, g, b = src[x, y]
      excess = min(r, b) - g
      if excess > 10 and dst[x, y][3] and max(r, b) > 110:
        dst[x, y] = (*halo, round(255 * 0.85 * max(0.0, 1 - excess / 235)))
  return out


def clean_ground(cell: Image.Image, top: int) -> Image.Image:
  """Session 28: see Prop.ground. Specks of page left in a closed gap (between a post and its brace) go too."""
  out = cell.copy()
  px = out.load()
  for y in range(out.height):
    for x in range(out.width):
      r, g, b, a = px[x, y]
      if not a:
        continue
      excess = min(r, b) - g
      if excess > 34 and y >= top:
        px[x, y] = (34, 26, 18, round(a * 0.4))
      elif excess > 60:
        px[x, y] = (0, 0, 0, 0)
      elif excess > -14 and y >= top and r > g:
        k = excess + 14
        px[x, y] = (max(0, r - k // 2), min(255, g + k // 4), max(0, b - k), a)
  return out


def clean_steam(img: Image.Image) -> Image.Image:
  """Session 34: see Prop.steam_box. Only pixels that lean pink change, so a copper pipe in the box keeps its colour."""
  out = img.copy()
  px = out.load()
  for y in range(out.height):
    for x in range(out.width):
      r, g, b, a = px[x, y]
      excess = min(r, b) - g
      if a and excess > -4:
        v = (r + 2 * g + b) // 4
        px[x, y] = (v, round(v * 0.98), round(v * 0.94), round(a * max(0.3, 1 - max(0, excess) / 110)))
  return out


def crop_to_blade(cell: Image.Image, top: float, min_run: int) -> Image.Image:
  """Session 43: clears the top [top] share of the art's bounding box, then every opaque run narrower than [min_run] px in a row."""
  out = cell.copy()
  alpha = out.getchannel("A")
  x0, y0, x1, y1 = alpha.point(lambda v: 255 if v > 128 else 0).getbbox()
  cut = y0 + round((y1 - y0) * top)
  out.paste((0, 0, 0, 0), (0, 0, out.width, cut))
  if min_run:
    a = out.getchannel("A").load()
    clear = ImageDraw.Draw(out)
    for y in range(cut, out.height):
      x = 0
      while x < out.width:
        if a[x, y] <= 128:
          x += 1
          continue
        start = x
        while x < out.width and a[x, y] > 128:
          x += 1
        if x - start < min_run:
          # The faint anti-aliased rim either side of the run goes with it.
          clear.line([(max(0, start - 3), y), (min(out.width - 1, x + 2), y)], fill=(0, 0, 0, 0))
  return out


def peel_halo(cell: Image.Image, reach: int = 45) -> Image.Image:
  """Session 56: see Prop.peel. Clears see-through and hot-pink pixels reached from the page without crossing solid, unpinked paint."""
  out = cell.copy()
  w, h = out.size
  px = pixels(out)

  def halo(c: tuple[int, ...]) -> bool:
    r, g, b, a = c
    return a < 235 or (r > 150 and b > g + 18 and r > g + 60)

  dist = [0 if c[3] == 0 else -1 for c in px]
  q = deque(i for i, d in enumerate(dist) if d == 0)
  while q:
    i = q.popleft()
    if dist[i] >= reach:
      continue
    x, y = i % w, i // w
    for j in (i - 1 if x else -1, i + 1 if x < w - 1 else -1, i - w if y else -1, i + w if y < h - 1 else -1):
      if j >= 0 and dist[j] < 0 and halo(px[j]):
        dist[j] = dist[i] + 1
        px[j] = (0, 0, 0, 0)
        q.append(j)
  out.putdata(px)
  return out


WHITE_MIN = 238  # a page pixel has every channel above this
WHITE_POCKET = 14  # px: a smaller patch of white closed in by ink is a glint, not the page
GLOW_REACH = 0.62  # how solid a fade into the page may get before it counts as paint
STAR_REACH, STAR_BODY = 0.5, 1.6  # Session 69: how deep blue starlight is followed into the art, and how solid it is
FIRE_BODY = 2.6  # Session 68: how much more solid than it is dark a flame on a smoky page is
SUNLIGHT = (255, 224, 142)  # what such light is mostly made of: un-mixed all the way it turns olive


SMOKE_LIGHT = 96  # Session 68: a smoke pixel's darkest channel is above this: darker is ink
SMOKE_CHROMA = 62  # and its channels lie no further apart
SMOKE_INK = 0.62  # how dark full smoke is: a wisp is as solid as it is dark beside this


THIN_LIGHT, THIN_CHROMA, THIN_REACH, THIN_BODY = 200, 34, 12, 1.3  # Session 80: how pale and how grey such grain is, how far in it is followed (px), and how solid it is


def key_white(img: Image.Image, keep: tuple[tuple[int, int, int], ...] = (), smoky: bool = False, gaps: tuple[tuple[int, int], ...] = (), starlit: tuple[tuple[int, int, int, int], ...] = (), hue=None, thin: bool = False) -> Image.Image:
  """
  Session 66: cuts art off a white page. The page is flood-filled from the border, then every closed-in patch of it (between a staff's spokes) that isn't in
  a [keep] disc. Light painted as a fade into the page is followed inwards from there and becomes translucent light of its own colour; the ink's soft edge
  loses the white mixed into it. Session 68: on a [smoky] page grey smoke and brown dust are followed inwards the same way, up to the ink they lie against.
  Session 69: so is blue light (an orb's halo) inside its boxes, which keeps its own blue. Session 70: or light of another [hue] (see STARLIT_HUES).
  Session 80: [thin] thins the near-white grain at the rim of a glow, and faint shadows on the page, which are neither page nor paint.
  """
  w, h = img.size
  px = pixels(img.convert("RGB"))
  near = lambda i: [j for j in (i - 1 if i % w else -1, i + 1 if i % w < w - 1 else -1, i - w, i + w if i + w < w * h else -1) if j >= 0]
  white = [min(c) > WHITE_MIN for c in px]
  page = bytearray(w * h)

  lit = lambda i: any((i % w - x) ** 2 + (i // w - y) ** 2 < r * r for x, y, r in keep)

  def fill(start: list[int]) -> list[int]:
    q = deque(i for i in start if white[i] and not page[i])
    got = []
    for i in q:
      page[i] = 1
    while q:
      i = q.popleft()
      got.append(i)
      for j in near(i):
        if white[j] and not page[j]:
          page[j] = 1
          q.append(j)
    return got

  fill([*range(w), *range(w * (h - 1), w * h), *range(0, w * h, w), *range(w - 1, w * h, w)])
  for i in range(w * h):
    if white[i] and not page[i]:
      patch = fill([i])
      x, y = sum(j % w for j in patch) / len(patch), sum(j // w for j in patch) / len(patch)
      if len(patch) < WHITE_POCKET and not any(y * w + x in patch for x, y in gaps) or lit(round(y) * w + round(x)):
        for j in patch:
          page[j] = 2  # white paint, or a glint in a glow
  out = [(*c, 255) for c in px]
  light = lambda c: 1 - min(c) / 255
  q = deque()
  for i in range(w * h):
    if page[i] == 1:
      out[i] = (0, 0, 0, 0)
      q.append(i)
  glow = bytearray(w * h)
  while q:  # warm light, from the page inwards
    i = q.popleft()
    for j in near(i):
      r, g, b = px[j]
      if page[j] != 1 and not glow[j] and not lit(j) and r > 232 and (page[j] or r >= g >= b - 2) and light(px[j]) < GLOW_REACH and g > 0.62 * r:
        glow[j] = 1
        a = max(light(px[j]), 0.01)
        if smoky:  # fire: only its pale rim is a fade; any thinner and yellow goes olive in the dark
          a = min(1.0, a * FIRE_BODY)
          out[j] = (*(max(0, min(255, round((c - 255 * (1 - a)) / a))) for c in px[j]), round(255 * a))
        else:
          out[j] = (*(round(0.4 * max(0, min(255, (c - 255 * (1 - a)) / a)) + 0.6 * s) for c, s in zip((r, g, b), SUNLIGHT)), round(255 * min(1, a * 1.35)))
        q.append(j)
  if smoky:
    q.extend(i for i in range(w * h) if page[i] == 1 or glow[i])
    while q:
      i = q.popleft()
      for j in near(i):
        c = px[j]
        if page[j] != 1 and not glow[j] and not lit(j) and min(c) > SMOKE_LIGHT and max(c) - min(c) < SMOKE_CHROMA:
          glow[j] = 1
          a = max(0.01, min(1.0, light(c) / SMOKE_INK))
          out[j] = (*(max(0, min(255, round((v - 255 * (1 - a)) / a))) for v in c), round(255 * a))
          q.append(j)
  if starlit:
    is_light, reach, body = hue or (lambda r, g, b: b >= g >= r - 6 and b > 196, STAR_REACH, STAR_BODY)
    q.extend(i for i in range(w * h) if page[i] == 1 or glow[i])
    while q:
      i = q.popleft()
      for j in near(i):
        r, g, b = px[j]
        if page[j] != 1 and not glow[j] and not lit(j) and is_light(r, g, b) and light(px[j]) < reach and any(x0 <= j % w < x1 and y0 <= j // w < y1 for x0, y0, x1, y1 in starlit):
          glow[j] = 1
          a = max(0.01, min(1.0, light(px[j]) * body))
          out[j] = (*(max(0, min(255, round((v - 255 * (1 - a)) / a))) for v in px[j]), round(255 * a))
          q.append(j)
  if thin:
    q.extend(i for i in range(w * h) if page[i] == 1 or glow[i])
    depth = dict.fromkeys(q, 0)
    while q:
      i = q.popleft()
      for j in near(i):
        c = px[j]
        if j not in depth and page[j] != 1 and not lit(j) and min(c) > THIN_LIGHT and max(c) - min(c) < THIN_CHROMA and depth[i] < THIN_REACH:
          depth[j] = depth[i] + 1
          glow[j] = 1
          a = max(0.01, min(1.0, light(c) * THIN_BODY))
          out[j] = (*(max(0, min(255, round((v - 255 * (1 - a)) / a))) for v in c), round(255 * a))
          q.append(j)
  soft = [i for i in range(w * h) if page[i] != 1 and not glow[i] and not lit(i) and any(page[j] == 1 or glow[j] for j in near(i))]
  soft += [j for i in soft for j in near(i) if page[j] != 1 and not glow[j] and not lit(j)]
  for i in set(soft):  # ink over page: as solid as it is dark beside the darkest ink next to it
    ink = min((px[k] for j in near(i) for k in (j, *near(j))), key=sum)
    span = 765 - sum(ink)
    a = min(1.0, (765 - sum(px[i])) / span) if span > 90 else 1.0
    if a < 0.97:
      out[i] = (*(max(0, min(255, round((c - 255 * (1 - a)) / max(a, 0.05)))) for c in px[i]), round(255 * a))
  res = Image.new("RGBA", (w, h))
  res.putdata(out)
  return res


LOOSE_PX = 6000  # a smaller patch of paint with page all round it is a star, a halo or dust
HAZE, HAZE_REACH = 0.13, 16  # paint this near to white, this few px in from the page with no ink between, is the thin rim of some light
RADIANCE = 2.2  # how much more solid than it is dark such light is


def key_painted(img: Image.Image, regions: tuple[tuple[int, tuple[tuple[int, int], ...]], ...], gaps: tuple[tuple[int, int], ...]) -> Image.Image:
  """
  Session 71: cuts art that is painted white off a white page (see PAINTED_WHITE). Nothing but the page round it and the listed [gaps] is taken away. In the light
  [regions], and in stars and dust that float free, paint is as solid as it is dark or deep in, un-mixed from the page and as bright as it can be: a glow, not a smudge.
  """
  w, h = img.size
  px = pixels(img.convert("RGB"))
  near = lambda i: [j for j in (i - 1 if i % w else -1, i + 1 if i % w < w - 1 else -1, i - w, i + w if i + w < w * h else -1) if j >= 0]
  white = [min(c) > WHITE_MIN for c in px]
  depth = [-1] * (w * h)  # px in from the page; 0 is page
  q = deque(i for i in (*range(w), *range(w * (h - 1), w * h), *range(0, w * h, w), *range(w - 1, w * h, w), *(y * w + x for x, y in gaps)) if white[i])
  for i in q:
    depth[i] = 0
  while q:
    for j in near(q.popleft()):
      if white[j] and depth[j]:
        depth[j] = 0
        q.append(j)
  solid = [-1] * (w * h)  # a light region's depth of solid light; -1 = ink and paint
  for k, corners in regions:
    mask = Image.new("L", (w, h))
    ImageDraw.Draw(mask).polygon(corners, fill=255)
    for i, m in enumerate(mask.tobytes()):
      if m:
        solid[i] = k
  loose = components(bytes(0 if d == 0 else 255 for d in depth), w, h)
  feathers = set()
  for comp in loose:
    if len(comp) < LOOSE_PX:
      grey = sum(max(px[i]) - min(px[i]) for i in comp) / len(comp) < 19  # a drifting feather is no light
      for i in comp:
        solid[i] = -1 if grey else 0
      if grey:
        feathers.update(comp)
  q = deque(i for i in range(w * h) if depth[i] == 0)
  while q:
    i = q.popleft()
    for j in near(i):
      if depth[j] < 0:
        depth[j] = depth[i] + 1
        q.append(j)
        if solid[j] < 0 and depth[j] <= HAZE_REACH and 1 - min(px[j]) / 255 < HAZE and (depth[i] == 0 or solid[i] >= 0) and j not in feathers:
          solid[j] = 0
  even = Image.frombytes("L", (w, h), bytes(min(255, 8 * d) for d in depth)).filter(ImageFilter.GaussianBlur(4)).tobytes()  # the page's rim is ragged
  out = [(*c, 255) for c in px]
  for i, c in enumerate(px):
    if depth[i] == 0:
      out[i] = (0, 0, 0, 0)
    elif solid[i] >= 0:
      a = max(0.01, min(1.0, max((1 - min(c) / 255) * RADIANCE, even[i] / 8 / solid[i] if solid[i] else 0)))
      pure = [max(0.0, min(255.0, (v - 255 * (1 - a)) / a)) for v in c]
      lift = 1 + (255 / max(1.0, *pure) - 1) * (1 - a)
      out[i] = (*(min(255, round(v * lift)) for v in pure), round(255 * a))
    elif depth[i] <= 2:  # ink over page: as solid as it is dark beside the darkest ink next to it
      ink = min((px[k] for j in near(i) for k in (j, *near(j))), key=sum)
      span = 765 - sum(ink)
      a = min(1.0, (765 - sum(c)) / span) if span > 90 else 1.0
      if a < 0.97:
        out[i] = (*(max(0, min(255, round((v - 255 * (1 - a)) / max(a, 0.05)))) for v in c), round(255 * a))
  res = Image.new("RGBA", (w, h))
  res.putdata(out)
  return res


SOFT_REACH_IN = 0.7  # Session 99: how solid a fade may get, followed in from the page, before it counts as paint
SOFT_BACK = 0.1  # and how much paler than what lies before it the next pixel may be
SOFT_INK = 120  # ink has every channel below this
SOFT_BODY = 1.9  # how much more solid than it is dark light and smoke are
SOFT_BORDER = 10  # px over which light that runs off its grid cell fades out


def key_soft(img: Image.Image, keep: tuple[tuple[int, int, int], ...] = ()) -> Image.Image:
  """
  Session 99: cuts art off a white page by taking exactly the white out of whatever lies between page and paint: a pixel followed inwards from the page is as solid as its darkest
  channel is dark (light and smoke more so), in the colour that leaves. So glows, smoke, spray and the ink's soft edge all come off alike, and stand on any ground.
  """
  w, h = img.size
  px = pixels(img.convert("RGB"))
  near = lambda i: [j for j in (i - 1 if i % w else -1, i + 1 if i % w < w - 1 else -1, i - w, i + w if i + w < w * h else -1) if j >= 0]
  white = [min(c) > 247 for c in px]
  page = bytearray(w * h)

  def fill(start) -> list[int]:
    q, got = deque(i for i in start if white[i] and not page[i]), []
    for i in q:
      page[i] = 1
    while q:
      i = q.popleft()
      got.append(i)
      for j in near(i):
        if white[j] and not page[j]:
          page[j] = 1
          q.append(j)
    return got

  fill([*range(w), *range(w * (h - 1), w * h), *range(0, w * h, w), *range(w - 1, w * h, w)])
  for i in range(w * h):
    if white[i] and not page[i]:
      patch = fill([i])
      x, y = sum(j % w for j in patch) / len(patch), sum(j // w for j in patch) / len(patch)
      if len(patch) < SOFT_POCKET or any((x - a) ** 2 + (y - b) ** 2 < r * r for a, b, r in keep):
        for j in patch:
          page[j] = 2
  light = [1 - min(c) / 255 for c in px]
  out = [(*c, 255) for c in px]
  # How far each pixel is from dark ink: against ink a pale pixel is its soft edge, away from it light or smoke, which keeps more body or it goes black and olive.
  far = [0 if max(c) < SOFT_INK else 9 for c in px]
  for order, back in ((range(w * h), (-1, -w)), (range(w * h - 1, -1, -1), (1, w))):
    for i in order:
      far[i] = min([far[i], *(far[i + d] + 1 for d in back if 0 <= i + d < w * h)])
  seen = bytearray(w * h)
  peak = [0.0] * (w * h)

  def soften(start: list[int]) -> None:
    q = deque(start)
    for i in start:
      seen[i] = 1
    while q:
      i = q.popleft()
      peak[i] = max(peak[i], light[i])
      a = min(1.0, light[i] * (1 + (SOFT_BODY - 1) * max(0, min(1, (far[i] - 1) / 4))))
      out[i] = (0, 0, 0, 0) if page[i] == 1 or light[i] < 0.02 else (*(max(0, min(255, round((c - 255 * (1 - a)) / a))) for c in px[i]), round(255 * a))
      for j in near(i):
        if not seen[j] and page[j] != 2 and light[j] < SOFT_REACH_IN and light[j] >= peak[i] - SOFT_BACK:
          seen[j] = 1
          peak[j] = peak[i]
          q.append(j)

  soften([i for i in range(w * h) if page[i] == 1])
  # What is left of the page: small pale patches caught between twigs, that lie against its soft edge.
  pale = bytes(255 if not seen[i] and light[i] < 0.16 and max(px[i]) - min(px[i]) < 14 else 0 for i in range(w * h))
  specks = [k for k in components(pale, w, h) if len(k) < SOFT_SPECK and any(seen[j] and out[j][3] < 200 for i in k for j in near(i))]
  for i in (i for k in specks for i in k):
    page[i] = 1
  soften([i for k in specks for i in k])
  res = Image.new("RGBA", (w, h))
  res.putdata(out)
  return res


LIGHT_BLUR = 5  # Session 103: px over which light lends its body to the white beside it
LIGHT_HEART = 11  # and over which a strong light fills its own white heart
LIGHT_BODY = 3.4  # and how much more solid than it is dark it is


def keep_light(cut: Image.Image, raw: Image.Image, regions) -> Image.Image:
  """Session 103: in each of [regions] whatever key_soft thinned is laid down again as light: in the colour it was painted in, as solid as the light about it is strong."""
  strength = ImageChops.invert(ImageChops.darker(ImageChops.darker(*raw.split()[:2]), raw.split()[2]))
  near = strength.filter(ImageFilter.GaussianBlur(LIGHT_BLUR))
  body = ImageChops.lighter(ImageChops.lighter(strength, near).point(lambda v: max(0, min(255, round((v - 6) * LIGHT_BODY)))),
                            strength.filter(ImageFilter.GaussianBlur(LIGHT_HEART)).point(lambda v: max(0, min(255, round((v - 20) * 9)))))
  # White beside coloured light takes some of its colour, so a halo is gold or blue and never chalk.
  rich = ImageEnhance.Color(raw).enhance(1.7)
  rich = ImageChops.darker(rich, ImageEnhance.Color(raw.filter(ImageFilter.GaussianBlur(LIGHT_BLUR))).enhance(1.7))
  for poly, (right, bottom) in regions:
    mask = Image.new("L", cut.size)
    ImageDraw.Draw(mask).polygon(poly, fill=255)
    mask = ImageChops.multiply(mask.filter(ImageFilter.GaussianBlur(3)), cut.getchannel("A").point(lambda v: 0 if v == 255 else 255))
    lit = rich.convert("RGBA")
    lit.putalpha(ImageChops.lighter(body, cut.getchannel("A")))
    cut.paste(lit, (0, 0), mask)
    x1, y1 = max(x for x, _ in poly), max(y for _, y in poly)
    ramp = Image.new("L", cut.size, 255)
    px = ramp.load()
    for y in range(min(y for _, y in poly), min(y1, cut.height)):
      for x in range(min(x for x, _ in poly), min(x1, cut.width)):
        px[x, y] = round(255 * min(1.0, (x1 - x) / right, (y1 - y) / bottom))
    cut.putalpha(ImageChops.multiply(cut.getchannel("A"), ramp))
  return cut


SOFT_SPECK = 240  # px: a larger pale patch is paint
SOFT_POCKET = 9  # px: a smaller closed-in patch of white is a glint or an eye


def fade_border(cell: Image.Image) -> Image.Image:
  """Lets what runs off the cell fade out over its last few px."""
  w, h = cell.size
  ramp = lambda n: bytes(max(0, min(255, round(255 * (min(i, n - 1 - i) - 3) / SOFT_BORDER))) for i in range(n))
  mask = ImageChops.darker(Image.frombytes("L", (w, 1), ramp(w)).resize((w, h)), Image.frombytes("L", (1, h), ramp(h)).resize((w, h)))
  cell.putalpha(ImageChops.multiply(cell.getchannel("A"), mask))
  return cell


def raw_path(sheet: str, folder: Path = RAW) -> Path:
  """Session 70: [sheet]'s file, whichever kind of picture it is (its .png where there is none, for the "missing" message)."""
  return next((p for ext in ("png", "jpg", "jpeg", "webp") if (p := folder / f"{sheet}.{ext}").exists()), folder / f"{sheet}.png")


def slice_props(path: Path) -> list[Frame]:
  """Session 27: cuts a world-prop sheet into its grid cells (see PROP_SHEETS); the frames share one group scale."""
  cols, rows, limit, despill, cells = PROP_SHEETS[path.stem]
  raw = Image.open(path).convert("RGB")
  white = path.stem in WHITE_PAGES
  painted = PAINTED_WHITE.get(path.stem)
  soft = path.stem in SOFT_PAGES
  pages = {despill: key_soft(raw, SOFT_PAGES[path.stem]) if soft else key_painted(raw, painted, WHITE_GAPS.get(path.stem, ())) if painted is not None else key_white(raw, WHITE_PAGES[path.stem], path.stem in SMOKY_PAGES, WHITE_GAPS.get(path.stem, ()), STARLIT_PAGES.get(path.stem, ()), STARLIT_HUES.get(path.stem), path.stem in THIN_PAGES) if white else key_out(raw, despill)}
  for p in cells:
    if p.despill and p.despill not in pages:
      pages[p.despill] = key_out(raw, p.despill)
  if path.stem in LIGHT_PAGES:
    pages[despill] = keep_light(pages[despill], raw, LIGHT_PAGES[path.stem])
  keyed = pages[despill]
  cw, ch = keyed.width / cols, keyed.height / rows
  frames = []
  for n, prop in enumerate(cells):
    if not prop.name:
      continue
    c, r = n % cols, n // cols
    box = prop.box or (round(c * cw), round(r * ch), round((c + 1) * cw), round((r + 1) * ch))
    cell = pages[prop.despill or despill].crop(box)
    if soft:
      cell = fade_border(cell)
    if prop.fire is not None:
      top = round(cell.height * prop.fire)
      cell.paste(warm_glow(cell.crop((0, 0, cell.width, top))), (0, 0))
    for region, clean_up in ((prop.halo_box, warm_glow), (prop.steam_box, clean_steam), *((b, warm_glow) for b in prop.halo_boxes)):
      if region:
        cell.paste(clean_up(cell.crop(region)), region[:2])
    if prop.halo:
      cell = rebuild_halo(cell, raw.crop(box), prop.halo)
    if prop.haze:
      cell.putalpha(cell.getchannel("A").point(lambda v, k=prop.haze: v if v >= k else 0))
    if prop.peel:
      cell = peel_halo(cell)
    if prop.crop_top:
      cell = crop_to_blade(cell, prop.crop_top, prop.strip_runs)
    if prop.keep:
      # Drawn at four times the size, so the cut has a soft edge.
      hull = Image.new("L", (cell.width * 4, cell.height * 4))
      ImageDraw.Draw(hull).polygon([((x - box[0]) * 4, (y - box[1]) * 4) for x, y in prop.keep], fill=255)
      cell.putalpha(ImageChops.multiply(cell.getchannel("A"), hull.resize(cell.size, Image.Resampling.BOX)))
    if prop.erase:
      rest = cell.getchannel("A")
      for poly in prop.erase:
        ImageDraw.Draw(rest).polygon(poly, fill=0)
      cell.putalpha(rest)
    if prop.turn:
      cell = cell.rotate(prop.turn, Image.Resampling.BICUBIC, expand=True)
    alpha = cell.getchannel("A").tobytes()
    kept = [k for k in components(alpha, cell.width, cell.height) if len(k) >= MIN_SATELLITE_PX]
    if not kept:
      raise SystemExit(f"{path.name}: cell {n} is empty")
    if soft:  # Session 99: a neighbour's claw or steam reaching into this cell
      stray = lambda b: b[0] < 14 or b[1] < 14 or b[2] > cell.width - 14 or b[3] > cell.height - 14
      kept = kept[:1] + [k for k in kept[1:] if not stray(bbox(k, cell.width))]
    if prop.haze or prop.crop_top or prop.erase:
      kept = kept[:1]  # components come largest first
    mask = bytearray(cell.width * cell.height)
    for comp in kept:
      for i in comp:
        mask[i] = 255
    clean = Image.new("RGBA", cell.size, (0, 0, 0, 0))
    clean.paste(cell, (0, 0), Image.frombytes("L", cell.size, bytes(mask)))
    x0, y0, x1, y1 = clean.getchannel("A").getbbox()
    if prop.smoke:
      clean.paste((0, 0, 0, 0), prop.smoke)
    if prop.ground is not None:
      clean = clean_ground(clean, round(clean.height * prop.ground))
    x0, y0, x1, y1 = clean.getchannel("A").getbbox()
    if x0 < 2 or y0 < 2 or x1 > cell.width - 2 or y1 > cell.height - 2:
      raise SystemExit(f"{path.name}: {prop.name} crosses its grid cell")
    crop = clean.crop((x0 - 2, y0 - 2, x1 + 2, y1 + 2))
    if prop.flip:
      crop = crop.transpose(Image.Transpose.FLIP_LEFT_RIGHT)
    ay = round(crop.height * prop.feet_y, 1)
    ax = round(crop.width * prop.feet_x, 1)
    if prop.feet:
      ax, ay = float(prop.feet[0] - x0 + 2), float(prop.feet[1] - y0 + 2)
      if prop.flip:  # Session 68: the point is given on the page, so it is mirrored with the art
        ax = crop.width - ax
    # One group per sheet (sprite = the sheet), so shrink_group scales all its cells alike.
    frames.append(Frame(prop.name, crop.width, crop.height, ax, ay, round(ay) - 2, crop, prop.limit or limit, prop.name if prop.limit else path.stem, "idle", path.stem not in LOSSLESS_PROPS))
  return frames


REG_SCALE = 3  # registration works on masks shrunk by this factor
REG_RANGE = (34, 14)  # max shift searched (x, y) in shrunk px


def register(idle: Frame, action: Frame) -> tuple[float, float]:
  """
  Where the idle frame's feet anchor x falls in the action frame. The action silhouette is slid over
  the idle one and the shift with the most overlap wins (weighted to the head and torso, which stay
  put while arms, weapons and effects swing), so the body doesn't jump when the pose snaps.
  """
  def mask(f: Frame) -> Image.Image:
    a = f.image.getchannel("A")
    a = a.resize((max(1, a.width // REG_SCALE), max(1, a.height // REG_SCALE)), Image.Resampling.BOX)
    # Upper body counts double: legs and swinging props move the most between poses.
    w, h = a.size
    ramp = Image.linear_gradient("L").resize((w, h)).point(lambda v: 255 - v // 2)
    return ImageChops.multiply(a, ramp)

  mi, ma = mask(idle), mask(action)
  ax = idle.anchor_x / REG_SCALE
  ay = idle.anchor_y / REG_SCALE
  aax = action.anchor_x / REG_SCALE
  aay = action.anchor_y / REG_SCALE
  # Start from the automatic anchors lining up, then search around it.
  base = (round(ax - aax), round(ay - aay))
  best, best_score = base, -1.0
  w = max(mi.width, ma.width) + 2 * REG_RANGE[0] + abs(base[0]) + 4
  h = max(mi.height, ma.height) + 2 * REG_RANGE[1] + abs(base[1]) + 4
  ox, oy = REG_RANGE[0] + abs(base[0]) + 2, REG_RANGE[1] + abs(base[1]) + 2
  canvas_i = Image.new("L", (w, h))
  canvas_i.paste(mi, (ox, oy))
  for dy in range(-REG_RANGE[1], REG_RANGE[1] + 1):
    for dx in range(-REG_RANGE[0], REG_RANGE[0] + 1):
      sx, sy = base[0] + dx, base[1] + dy
      canvas_a = Image.new("L", (w, h))
      canvas_a.paste(ma, (ox + sx, oy + sy))
      score = ImageStat.Stat(ImageChops.darker(canvas_i, canvas_a)).sum[0]
      if score > best_score:
        best, best_score = (sx, sy), score
  # Action pixel (x, y) sits over idle pixel (x + sx, y + sy): the idle anchor's x maps back by -sx.
  # Feet stay on the ground: y remains the action frame's own body bottom (a crouch must not float).
  return round(idle.anchor_x - best[0] * REG_SCALE, 1), action.anchor_y


def verify(frame: Frame, key: tuple[int, int, int] = (255, 0, 255)) -> list[str]:
  """Bounding-box and magenta-fringe checks on a written frame."""
  img = Image.open(OUT / f"{frame.name}.{EXT}").convert("RGBA")
  problems = []
  if img.mode != "RGBA":
    problems.append(f"mode {img.mode}")
  w, h = img.size
  if w < 32 or h < 40 or w > 700 or h > 400:
    problems.append(f"odd size {w}x{h}")
  if max(w, h) > frame.limit:
    problems.append(f"{w}x{h} is over its {frame.limit} px limit")
  a = img.getchannel("A")
  box = a.getbbox()
  if box is None:
    return problems + ["empty"]
  if box[0] < 1 or box[1] < 1 or box[2] > w - 1 or box[3] > h - 1:
    problems.append(f"content touches the crop edge {box} in {w}x{h}")
  edge = [a.getpixel((x, 0)) for x in range(w)] + [a.getpixel((x, h - 1)) for x in range(w)]
  edge += [a.getpixel((0, y)) for y in range(h)] + [a.getpixel((w - 1, y)) for y in range(h)]
  if max(edge) > 0:
    problems.append("crop border is not transparent")
  fringe = 0
  high, low = key_channels(key)
  for c in pixels(img):
    if c[3] > 128 and min(c[i] for i in high) > 200 and max(c[i] for i in low) < 70:
      fringe += 1
  if fringe > 3:
    problems.append(f"{fringe} key-colour fringe pixels")
  if not 0 < frame.anchor_x < w or not 0 < frame.anchor_y <= h:
    problems.append(f"anchor ({frame.anchor_x}, {frame.anchor_y}) outside {w}x{h}")
  return problems


# ---- Session 69: hand-inked frames in new colours. A look here is cut from no page: it is an already sliced sprite with its inks changed, so the line work and
# the anchors stay the original's. For creatures, folk and props only: a boss has a sheet of its own (DESIGN_STANDARDS.md).

def ramp(stops, t: float) -> tuple[int, int, int]:
  """[t] 0..1 along [stops]."""
  t = max(0.0, min(1.0, t)) * (len(stops) - 1)
  i = min(int(t), len(stops) - 2)
  return tuple(round(stops[i][k] + (stops[i + 1][k] - stops[i][k]) * (t - i)) for k in range(3))


MIDNIGHT = [(12, 10, 30), (36, 32, 84), (72, 68, 150), (128, 130, 210), (206, 212, 250)]
STARSTEEL = [(16, 18, 32), (62, 70, 100), (122, 134, 170), (186, 200, 226), (244, 250, 255)]
STARLIGHT = [(20, 40, 96), (52, 120, 200), (110, 200, 246), (190, 238, 255), (252, 255, 255)]
luma = lambda r, g, b: (0.3 * r + 0.59 * g + 0.11 * b) / 255


def inks(*rules, rest=None):
  """The first rule (a test on hue, saturation, value; a ramp; how bright along it) that fits a colour re-inks it; anything else runs along [rest] or stays."""
  def ink(r: int, g: int, b: int) -> tuple[int, int, int]:
    h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
    for fits, stops, gain in rules:
      if fits(h, s, v):
        return ramp(stops, v * gain * (1.2 - 0.4 * s))
    return ramp(rest[0], luma(r, g, b) * rest[1]) if rest else (r, g, b)
  return ink


HOT = lambda h, s, v: (h < 0.14 or h > 0.96) and s > 0.55 and v > 0.62  # fire and lamplight
RED = lambda h, s, v: (h < 0.045 or h > 0.93) and s > 0.45
GOLD = lambda h, s, v: 0.045 <= h < 0.17 and s > 0.35
GREEN = lambda h, s, v: 0.2 < h < 0.5 and s > 0.2

# New sprite -> (the sliced one it is made from, its frames' suffixes, the inks). None at present: Session 71's sheet replaced the last.
RECOLOURS = {
}


def recolour() -> None:
  """Writes every [RECOLOURS] look, and its lines in the manifest: the original's sizes and anchors."""
  lines = MANIFEST.read_text().split("\n")
  for name, (source, suffixes, ink) in RECOLOURS.items():
    for suffix in suffixes:
      img = Image.open(OUT / f"{source}{suffix}.{EXT}").convert("RGBA")
      out = Image.new("RGBA", img.size)
      out.putdata([(*ink(*c[:3]), c[3]) if c[3] else (0, 0, 0, 0) for c in pixels(img)])
      save_frame(out, f"{name}{suffix}")
      meta = next(l for l in lines if l.startswith(f'    "{source}{suffix}" ')).split(" to ")[1]
      lines = [l for l in lines if not l.startswith(f'    "{name}{suffix}" ')]
      lines.insert(lines.index("  )"), f'    "{name}{suffix}" to {meta}')
      print(f"  {name}{suffix}: recoloured from {source}{suffix}")
  MANIFEST.write_text("\n".join(lines))


def write_manifest(frames: list[Frame]) -> None:
  lines = [
    "// GENERATED by tools/slice_sprites.py from raw_sprites/: do not edit by hand.",
    "package com.example.froddom.ui",
    "",
    "/** One sliced sprite frame (composeResources/drawable/<name>.webp): its pixel size, feet anchor (px) and body height (px). */",
    "internal data class SpriteFrameMeta(val width: Int, val height: Int, val anchorX: Float, val anchorY: Float, val bodyHeight: Int)",
    "",
    "internal object SpriteManifest {",
    "  val frames: Map<String, SpriteFrameMeta> = mapOf(",
  ]
  for f in frames:
    lines.append(
      f'    "{f.name}" to SpriteFrameMeta({f.width}, {f.height}, {f.anchor_x}f, {f.anchor_y}f, {f.body_height}),'
    )
  lines += ["  )", "}", ""]
  MANIFEST.write_text("\n".join(lines))


def update_manifest(frames: list[Frame]) -> None:
  """Session 60: replaces (or adds) only [frames]' lines."""
  lines = MANIFEST.read_text().split("\n")
  end = lines.index("  )")
  for f in frames:
    line = f'    "{f.name}" to SpriteFrameMeta({f.width}, {f.height}, {f.anchor_x}f, {f.anchor_y}f, {f.body_height}),'
    at = next((i for i, l in enumerate(lines) if l.startswith(f'    "{f.name}" ')), None)
    if at is None:
      lines.insert(end, line)
      end += 1
    else:
      lines[at] = line
  MANIFEST.write_text("\n".join(lines))


def write_preview(frames: list[Frame], preview: Path) -> None:
  """Idle and action of each sprite side by side, feet anchors on one baseline, on a grass tone."""
  preview.mkdir(parents=True, exist_ok=True)
  pairs: list[list[Frame]] = []
  for f in frames:
    if pairs and len(pairs[-1]) < 2 and pairs[-1][0].sprite == f.sprite:
      pairs[-1].append(f)
    else:
      pairs.append([f])
  cell_w, cell_h = 360, 330
  sheet = Image.new("RGBA", (cell_w * 2 * 4, cell_h * ((len(pairs) + 3) // 4)), (78, 122, 53, 255))
  draw = ImageDraw.Draw(sheet)
  for n, pair in enumerate(pairs):
    ox, oy = (n % 4) * cell_w * 2, (n // 4) * cell_h
    for j, f in enumerate(pair):
      img = Image.open(OUT / f"{f.name}.{EXT}")
      bx, by = ox + j * cell_w + cell_w // 2, oy + cell_h - 20
      sheet.alpha_composite(img, (round(bx - f.anchor_x), round(by - f.anchor_y)))
      draw.line([(bx - 30, by), (bx + 30, by)], fill=(255, 220, 0, 255), width=2)
      draw.line([(bx, by - 290), (bx, by)], fill=(255, 220, 0, 120), width=1)
      draw.text((ox + j * cell_w + 6, oy + 4), f.name.removeprefix("sprite_"), fill=(255, 255, 255, 255))
  sheet.save(preview / "sprites_preview.png")
  dark = Image.new("RGBA", sheet.size, (24, 20, 30, 255))
  dark.alpha_composite(sheet.copy().convert("RGBA"))
  # The same sprites on near-black reveal any light fringe.
  black = Image.new("RGBA", sheet.size, (10, 10, 12, 255))
  for n, pair in enumerate(pairs):
    ox, oy = (n % 4) * cell_w * 2, (n // 4) * cell_h
    for j, f in enumerate(pair):
      img = Image.open(OUT / f"{f.name}.{EXT}")
      bx, by = ox + j * cell_w + cell_w // 2, oy + cell_h - 20
      black.alpha_composite(img, (round(bx - f.anchor_x), round(by - f.anchor_y)))
  black.save(preview / "sprites_preview_dark.png")


def main() -> int:
  ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
  ap.add_argument("--preview", type=Path, help="also write contact sheets to this directory")
  ap.add_argument("--only", action="append", metavar="SHEET", help="cut just these prop sheets and update their lines in the manifest (the full run stays the check of record)")
  ap.add_argument("--recolour", action="store_true", help="only remake the recoloured looks (Session 69) from the sprites already cut")
  args = ap.parse_args()
  OUT.mkdir(parents=True, exist_ok=True)
  if args.recolour:
    recolour()
    return 0
  frames: list[Frame] = []
  keys: dict[str, tuple[int, int, int]] = {}
  for sheet, sprites in ({} if args.only else SHEETS).items():
    path = raw_path(sheet, SHEET_DIRS.get(sheet, RAW))
    if not path.exists():
      print(f"skip {sheet}: {path} is missing", file=sys.stderr)
      continue
    got = slice_sheet(path, sprites, args.preview)
    rgb = Image.open(path).convert("RGB")
    key = key_colour(pixels(rgb), rgb.width, rgb.height)
    for f in got:
      keys[f.name] = (255, 0, 255) if key[1] < 128 else (0, 255, 0)
    print(f"{sheet}: {len(got)} frames")
    frames.extend(got)
  paths = {sheet: raw_path(sheet) for sheet in args.only or PROP_SHEETS}
  with ProcessPoolExecutor(max_workers=4) as pool:  # Session 99: four sheets at a time
    cut = {sheet: pool.submit(slice_props, path) for sheet, path in paths.items() if path.exists()}
  for sheet, path in paths.items():
    if sheet not in cut:
      print(f"skip {sheet}: {path} is missing", file=sys.stderr)
      continue
    got = cut[sheet].result()
    for f in got:
      keys[f.name] = (255, 0, 255)
    print(f"{sheet}: {len(got)} props")
    frames.extend(got)
  # Keep each sprite's frames together in the manifest (idle, action, then a 4-frame sheet's run and hurt).
  frames.sort(key=lambda f: f.order)
  groups: dict[str, list[Frame]] = {}
  for f in frames:
    groups.setdefault(f.sprite, []).append(f)
  for group in groups.values():
    if group[0].sprite in PROP_SHEETS:
      continue
    idle = group[0]
    assert idle.pose == "idle", f"{idle.sprite} has no idle frame"
    for other in group[1:]:
      other.anchor_x, other.anchor_y = register(idle, other)
  for group in groups.values():
    shrink_group(group)
  failed = False
  for f in frames:
    problems = verify(f, keys[f.name])
    status = "ok" if not problems else "; ".join(problems)
    failed |= bool(problems)
    print(f"  {f.name:42s} {f.width:4d}x{f.height:<4d} feet=({f.anchor_x:6.1f},{f.anchor_y:6.1f}) body={f.body_height:4d}  {status}")
  if args.only:
    update_manifest(frames)
  else:
    write_manifest(frames)
    recolour()
  if args.preview:
    write_preview(frames, args.preview)
  if failed:
    print("verification FAILED", file=sys.stderr)
    return 1
  print(f"{len(frames)} frames verified, manifest -> {MANIFEST.relative_to(ROOT)}")
  return 0


if __name__ == "__main__":
  raise SystemExit(main())
