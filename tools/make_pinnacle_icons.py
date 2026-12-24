#!/usr/bin/env python3
"""Makes raw_sprites/act3_pinnacle_uniques.png (Session 67): the three pinnacle Uniques' icons, put together from the user's own hand-inked sheets, so they are
the very things the bosses carry: Archon Solarius's staff and cuirass (sheet_solarius.png) and the Belfry's pendulum in Corvus's blued steel (act3_track_props.png).
Session 71: and raw_sprites/act4_astral_crown.png, Aurelion's Astral Crown: the turning halo over his own head, with the star out of his staff burning in its heart.
slice_sprites.py cuts the results like any other sheet. Pillow only.
"""
from __future__ import annotations

import colorsys
import math
import sys
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter

import slice_sprites as cut

RAW = Path(__file__).resolve().parent.parent / "raw_sprites"
CELL = 512
PAGE = (255, 0, 255, 255)
INK = (44, 28, 20, 255)


def mirrored(img: Image.Image, axis: int) -> Image.Image:
  """[img]'s part left of [axis], and its mirror image to the right of it."""
  left = img.crop((0, 0, axis, img.height))
  out = Image.new("RGBA", (axis * 2, img.height))
  out.paste(left, (0, 0))
  out.paste(left.transpose(Image.Transpose.FLIP_LEFT_RIGHT), (axis, 0))
  return out


def cell(art: Image.Image, size: int) -> Image.Image:
  """[art] centred on a page of its own, [size] px on its longer side, with an edge hard enough to key out."""
  art = art.crop(art.getchannel("A").point(lambda a: 255 if a > 90 else 0).getbbox())
  k = size / max(art.size)
  art = art.resize((round(art.width * k), round(art.height * k)), Image.Resampling.LANCZOS)
  art.putalpha(art.getchannel("A").point(lambda a: max(0, min(255, (a - 96) * 4))))
  page = Image.new("RGBA", (CELL, CELL), PAGE)
  page.alpha_composite(art, ((CELL - art.width) // 2, (CELL - art.height) // 2))
  return page


def staff(sheet: Image.Image) -> Image.Image:
  """The staff out of the Archon's first pose: its clean left half mirrored, a burning sunstone in the empty eye, and a shaft where his wing and hand hid it."""
  head = sheet.crop((62, 28, 212, 212)).rotate(-9, Image.Resampling.BICUBIC, center=(69, 77), expand=False)
  k = 3
  head = head.resize((head.width * k, head.height * k), Image.Resampling.LANCZOS)
  axis, hub = 69 * k, 77
  # His wing starts under the wheel, left of the shaft too: below the wheel only the fork and the collar stay.
  keep = Image.new("L", head.size, 0)
  d = ImageDraw.Draw(keep)
  d.rectangle((0, 0, head.width, (hub + 30) * k), fill=255)
  d.rectangle((0, 0, axis - 17 * k, (hub + 56) * k), fill=255)
  d.polygon([(axis + x * k, (hub + y) * k) for x, y in ((0, 28), (-11, 30), (-14.5, 40), (-14.5, 49), (-10, 57), (-7, 63), (-7.5, 82), (0, 82))], fill=255)
  head.putalpha(ImageChops.multiply(head.getchannel("A"), keep))
  head = mirrored(head, axis)
  out = Image.new("RGBA", (axis * 2, 1000))
  mid = axis
  d = ImageDraw.Draw(out)
  top, end = 152 * k, 930
  for x in range(-13, 14):  # a turned shaft, lit from the left
    t = (x + 13) / 26
    c = (INK if abs(x) > 10 else tuple(round(v * (1.25 - 0.75 * abs(t - 0.32) * 1.6)) for v in (124, 78, 54)) + (255,))
    d.line((mid + x, top, mid + x, end), fill=c)
  for y, w, h in ((640, 17, 26), (900, 19, 40)):  # gold bands
    for x in range(-w, w + 1):
      t = (x + w) / (2 * w)
      d.line((mid + x, y, mid + x, y + h), fill=INK if abs(x) > w - 4 else tuple(round(v * (1.3 - 1.1 * abs(t - 0.35))) for v in (214, 158, 66)) + (255,))
    d.line((mid - w, y, mid + w, y), fill=INK, width=4)
    d.line((mid - w, y + h, mid + w, y + h), fill=INK, width=4)
  d.polygon(((mid - 17, 940), (mid + 17, 940), (mid, 992)), fill=(206, 150, 62, 255), outline=INK, width=4)
  out.alpha_composite(head)
  r, cy = 13 * k, hub * k
  px = out.load()
  for y in range(-r, r + 1):
    for x in range(-r, r + 1):
      q = math.hypot(x, y) / r
      if q <= 1:
        glow = math.hypot(x + r * 0.2, y + r * 0.25) / r
        a, b = ((255, 250, 214), (255, 190, 62)) if glow < 0.55 else ((255, 190, 62), (214, 84, 22))
        t = glow / 0.55 if glow < 0.55 else min(1, (glow - 0.55) / 0.65)
        px[mid + x, cy + y] = tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3)) + (255,)
  return out.rotate(-42, Image.Resampling.BICUBIC, expand=True)


def cuirass(sheet: Image.Image) -> Image.Image:
  """The breastplate and pauldrons out of his second phase, without the Archon in them."""
  x0, y0, x1, y1 = 680, 660, 860, 822
  k = 3
  art = sheet.crop((x0, y0, x1, y1)).resize(((x1 - x0) * k, (y1 - y0) * k), Image.Resampling.LANCZOS)
  # The outline by eye, left half only (sheet px): collar, pauldron, side of the plate, belt.
  half = [(754, 717), (746, 711), (740, 706), (738, 698), (735, 691), (731, 692), (728, 700), (717, 705), (707, 710), (699, 716), (692, 724), (688, 729), (694, 735), (690, 745), (697, 747),
          (708, 746), (718, 744), (723, 742), (727, 750), (729, 762), (730, 778), (727, 790), (729, 806), (740, 812), (754, 817)]
  mask = Image.new("L", art.size, 0)
  ImageDraw.Draw(mask).polygon([((x - x0) * k, (y - y0) * k) for x, y in half + [(755, 817), (755, 717)]], fill=255)
  art.putalpha(ImageChops.multiply(art.getchannel("A").point(lambda a: 255 if a > 60 else a), mask.filter(ImageFilter.GaussianBlur(1.2))))
  art = mirrored(art, (755 - x0) * k)
  # An inked edge where the mask cut through the paint, and the dark inside of the collar.
  solid = art.getchannel("A").point(lambda a: 255 if a > 120 else 0)
  rim = Image.new("RGBA", art.size, INK)
  rim.putalpha(solid.filter(ImageFilter.MaxFilter(9)))
  c = (755 - x0) * k
  ImageDraw.Draw(rim).ellipse((c - 52, (694 - y0) * k, c + 52, (724 - y0) * k), fill=(58, 36, 26, 255), outline=INK, width=5)
  rim.alpha_composite(art)
  return rim


def pendulum(sheet: Image.Image) -> Image.Image:
  """The Belfry's swinging blade as a pendant: off its bracket, its fire gone out, its steel blued and its sunstone turned to midnight."""
  w, h = sheet.size
  art = cut.key_out(sheet.crop((w // 2, 0, w, h // 2)))
  px = art.load()
  gx, gy = art.width * 0.5, art.height * 0.5  # near the gem; found exactly below
  hot = [(x, y) for y in range(art.height) for x in range(art.width) if px[x, y][3] > 200 and px[x, y][0] > 245 and px[x, y][1] > 190 and px[x, y][2] < 190 and y > art.height * 0.4]
  if hot:
    gx, gy = sorted(p[0] for p in hot)[len(hot) // 2], sorted(p[1] for p in hot)[len(hot) // 2]
  solid = art.getchannel("A").point(lambda a: 255 if a > 150 else 0).getbbox()
  # The blade's outer edge is an arc: what lies in its rim is steel, rust and all.
  low, half = solid[3], (solid[2] - solid[0]) / 2
  reach = half * 1.01
  for y in range(art.height):
    for x in range(art.width):
      r, g, b, a = px[x, y]
      if a == 0:
        continue
      q = math.hypot(x - gx, y - gy)
      hue, sat, val = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
      if q < 46:  # the gem and its light
        hue, sat = 0.60 - 0.09 * val, min(1, sat * 0.95)
      elif y > gy - 60 and (sat < 0.30 or math.hypot(x - gx, y - (low - reach)) > reach * 0.845):  # steel
        hue, sat, val = 0.61, 0.42, val * 0.86
      elif q < 130 and y < gy and abs(x - gx) > 22 and (val > 0.75 and sat > 0.55 or a < 250):  # flames and embers
        px[x, y] = (0, 0, 0, 0)
        continue
      r, g, b = colorsys.hsv_to_rgb(hue % 1, sat, val)
      px[x, y] = (round(r * 255), round(g * 255), round(b * 255), a if a > 150 else 0)
  art = art.crop((0, 162, art.width, art.height))
  # The sparks that are left hang on nothing: keep only what is joined to the gem.
  solid = art.getchannel("A").point(lambda a: 255 if a else 0)
  ImageDraw.floodfill(solid, (int(gx), int(gy) - 162), 128)
  art.putalpha(ImageChops.multiply(art.getchannel("A"), solid.point(lambda v: 255 if v == 128 else 0)))
  return art


def crown(sheet: Image.Image) -> Image.Image:
  """The Sovereign's halo from his first pose, and in the middle of it the blue star his staff carries, stood upright. [sheet] is the painted page itself."""
  k = 8
  def lift(box: tuple[int, int, int, int]) -> Image.Image:
    art = sheet.crop(box).resize(((box[2] - box[0]) * k, (box[3] - box[1]) * k), Image.Resampling.LANCZOS).convert("RGBA")
    # The page is white, and so is nothing in the halo but the shine on its rings, which is ringed in ink.
    lo = ImageChops.darker(ImageChops.darker(*art.split()[:2]), art.getchannel("B"))
    art.putalpha(lo.point(lambda v: max(0, min(255, (226 - v) * 8))))
    return art
  x0, y0 = 212, 40
  halo = lift((x0, y0, 304, 96))
  solid = halo.getchannel("A").point(lambda a: 255 if a > 90 else 0)
  px = solid.load()
  seed = next((x, 31 * k) for x in range(halo.width) if px[x, 31 * k])
  ImageDraw.floodfill(solid, seed, 128)  # the rings hang together; the sparks round them, and his ears, don't
  halo.putalpha(ImageChops.multiply(halo.getchannel("A"), solid.point(lambda v: 255 if v == 128 else 0).filter(ImageFilter.MaxFilter(3))))
  # Inked all round, like the other icons.
  body = halo.getchannel("A").point(lambda a: 255 if a > 150 else 0)
  rim = Image.new("RGBA", halo.size, INK)
  rim.putalpha(body.filter(ImageFilter.MaxFilter(7)))
  halo.putalpha(body.filter(ImageFilter.MinFilter(3)))
  rim.alpha_composite(halo)
  halo = rim
  gem = sheet.crop((399, 96, 429, 146)).resize((30 * k, 50 * k), Image.Resampling.LANCZOS).convert("RGBA")
  mask = Image.new("L", gem.size, 0)
  # The star's outline by eye (sheet px).
  star = [(421, 100), (422.5, 114), (424, 120), (427.5, 124), (420, 126.5), (414, 132), (408, 143), (408, 131), (406, 124), (401, 117.5), (409, 117), (416, 111)]
  pts = [((x - 399) * k, (y - 96) * k) for x, y in star]
  ImageDraw.Draw(mask).polygon(pts, fill=255)
  gem.putalpha(mask.filter(ImageFilter.GaussianBlur(1.5)))
  ImageDraw.Draw(gem).line(pts + pts[:2], fill=INK, width=7, joint="curve")
  gem = gem.rotate(17, Image.Resampling.BICUBIC, expand=True)
  gem = gem.crop(gem.getbbox())
  out = Image.new("RGBA", halo.size)
  out.alpha_composite(halo)
  heart = (258 - x0) * k, (68 - y0) * k
  out.alpha_composite(gem, (heart[0] - gem.width // 2, heart[1] - gem.height // 2))
  return out


def main() -> None:
  # Session 71: `--crown` makes only that one.
  cell(crown(Image.open(RAW / "sheet_act4_finale_boss.png").convert("RGB")), 470).convert("RGB").save(RAW / "act4_astral_crown.png")
  if "--crown" in sys.argv:
    return
  sol = cut.key_white(Image.open(RAW / "sheet_solarius.png"), cut.WHITE_PAGES["sheet_solarius"])
  page = Image.new("RGBA", (CELL * 3, CELL), PAGE)
  for i, art in enumerate((staff(sol), pendulum(Image.open(RAW / "act3_track_props.png").convert("RGB")), cuirass(sol))):
    page.paste(cell(art, 440), (CELL * i, 0))
  page.convert("RGB").save(RAW / "act3_pinnacle_uniques.png")


if __name__ == "__main__":
  main()
