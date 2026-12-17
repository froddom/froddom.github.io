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
7. Writes shared/src/commonMain/kotlin/com/example/froddom/ui/SpriteManifest.kt (sizes + anchors, keyed by file name).

Usage: python3 tools/slice_sprites.py [--preview DIR]
"""

from __future__ import annotations

import argparse
import sys
from collections import deque
from dataclasses import dataclass, field
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageStat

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
MIN_KEEP_ALPHA = 2  # alpha below this after resampling is ringing, cleared to 0


def visible(img: Image.Image) -> Image.Image:
  """[img] with the colour of fully transparent pixels zeroed (the encoder may discard it; nothing draws it)."""
  img = img.convert("RGBA")
  out = Image.new("RGBA", img.size, (0, 0, 0, 0))
  out.paste(img, (0, 0), img.getchannel("A").point(lambda v: 255 if v else 0))
  return out


def save_frame(img: Image.Image, name: str) -> None:
  """Writes a frame as a lossless WebP, checks it decodes pixel-identical, and drops any old PNG twin."""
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
  poses: tuple[str, str] = ("idle", "action")


# Columns left -> right. Row 0 = idle, row 1 = action.
SHEETS: dict[str, list[Sprite]] = {
  "heroes_sheet": [
    Sprite("sprite_cat_paladin"),
    Sprite("sprite_mole_warlock"),
    Sprite("sprite_teddy_guardian"),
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
  # Session 21: the Weasel Skirmisher, a hand-inked 2 x 2 sheet on a #00FF00 chroma page:
  # Idle | Run/Dash over Twin-Dirk Slash | Smoke/Hurt.
  "hero_weasel": [
    Sprite("sprite_weasel_skirmisher"),
    Sprite("sprite_weasel_skirmisher", poses=("run", "hurt")),
  ],
}
POSES = ("idle", "action")
# Session 21: a character's frames in manifest order; the first (idle) is the one the others register against.
POSE_ORDER = ("idle", "action", "run", "hurt")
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
    save_frame(img, f.name)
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


def key_out(img: Image.Image) -> Image.Image:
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
  keyed = key_out(Image.open(path))
  w, h = keyed.size
  alpha = keyed.getchannel("A").tobytes()
  comps = components(alpha, w, h)
  n = len(sprites) * len(POSES)
  if len(comps) < n:
    raise SystemExit(f"{path.name}: found {len(comps)} blobs, expected at least {n}")
  bodies = comps[:n]
  if len(comps) > n and len(comps[n]) * 4 > len(bodies[-1]):
    raise SystemExit(f"{path.name}: blob {n} ({len(comps[n])} px) is too close to the smallest body ({len(bodies[-1])} px)")
  boxes = [bbox(c, w) for c in bodies]
  # Reading order: row by the body's vertical centre, then left to right.
  order = sorted(range(n), key=lambda k: (0 if (boxes[k][1] + boxes[k][3]) / 2 < h / 2 else 1, boxes[k][0]))
  rows = [order[: len(sprites)], order[len(sprites):]]
  for r, row in enumerate(rows):
    for k in row:
      if ((boxes[k][1] + boxes[k][3]) / 2 < h / 2) != (r == 0):
        raise SystemExit(f"{path.name}: expected {len(sprites)} bodies per row")
  members: dict[int, list[int]] = {k: list(bodies[k]) for k in range(n)}
  for comp in comps[n:]:
    if len(comp) < MIN_SATELLITE_PX:
      continue
    cx = sum(i % w for i in comp) / len(comp)
    cy = sum(i // w for i in comp) / len(comp)
    row = rows[0] if cy < h / 2 else rows[1]
    best = min(row, key=lambda k: box_distance(cx, cy, boxes[k]))
    members[best].extend(comp)

  frames: list[Frame] = []
  for r in range(len(POSES)):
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
      if sprite.flip:
        crop = crop.transpose(Image.Transpose.FLIP_LEFT_RIGHT)
        ax = crop.width - ax
      if pose == "idle" and sprite.feet_x is not None:
        ax = crop.width * sprite.feet_x
      name = f"{sprite.name}_{pose}"
      limit = BOSS_PX if path.stem in BOSS_SHEETS else STANDARD_PX
      frames.append(Frame(name, crop.width, crop.height, round(ax, 1), round(ay, 1), by1 - by0 + 1, crop, limit, sprite.name, pose))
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
  if w < 60 or h < 60 or w > 700 or h > 400:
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


def write_preview(frames: list[Frame], preview: Path) -> None:
  """Idle and action of each sprite side by side, feet anchors on one baseline, on a grass tone."""
  preview.mkdir(parents=True, exist_ok=True)
  pairs = [frames[i : i + 2] for i in range(0, len(frames), 2)]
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
  args = ap.parse_args()
  OUT.mkdir(parents=True, exist_ok=True)
  frames: list[Frame] = []
  keys: dict[str, tuple[int, int, int]] = {}
  for sheet, sprites in SHEETS.items():
    path = SHEET_DIRS.get(sheet, RAW) / f"{sheet}.png"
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
  # Keep each sprite's frames together in the manifest (idle, action, then a 4-frame sheet's run and hurt).
  frames.sort(key=lambda f: f.order)
  groups: dict[str, list[Frame]] = {}
  for f in frames:
    groups.setdefault(f.sprite, []).append(f)
  for group in groups.values():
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
  write_manifest(frames)
  if args.preview:
    write_preview(frames, args.preview)
  if failed:
    print("verification FAILED", file=sys.stderr)
    return 1
  print(f"{len(frames)} frames verified, manifest -> {MANIFEST.relative_to(ROOT)}")
  return 0


if __name__ == "__main__":
  raise SystemExit(main())
