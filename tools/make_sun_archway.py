#!/usr/bin/env python3
"""Puts together raw_sprites/act3_sun_archway.png: the carved archways Act III's pendulums hang from (Session 88), out of the hand-inked art the citadel already has: the
stone-and-brass bracket at the head of the pendulum (act3_track_props.png) and the abbey column (pillars_and_braziers.png), the column slimmed and warmed to the spire's limestone.
Three pieces, cut like any other sheet by slice_sprites.py: a post, the lintel seen from the front (its middle is the bracket, so its gear is the pivot), and the same beam
seen from above, for a walkway that runs across the screen. Pillow only.
"""
from __future__ import annotations

from pathlib import Path

from PIL import Image, ImageChops, ImageOps

ROOT = Path(__file__).resolve().parent.parent
PAGE = (255, 0, 255)
TILE = 200  # px to a tile on the page


def keyed(sheet: str, box: tuple[int, int, int, int]) -> Image.Image:
  """The art in [box] with its magenta page un-mixed into alpha."""
  im = Image.open(ROOT / "raw_sprites" / sheet).convert("RGB")
  key = im.getpixel((4, 4))
  im = im.crop(box)
  full = min(key[0], key[2]) - key[1]
  out = Image.new("RGBA", im.size)
  px = []
  for p in im.get_flattened_data() if hasattr(im, "get_flattened_data") else im.getdata():
    a = 1 - max(0, min(p[0], p[2]) - p[1] - 6) / (full - 6)
    if a < 0.12:
      px.append((0, 0, 0, 0))
      continue
    a = min(1.0, a)
    px.append(tuple(max(0, min(255, round((c - (1 - a) * k) / a))) for c, k in zip(p, key)) + (round(a * 255),))
  out.putdata(px)
  return out


def fit(im: Image.Image, w: float, h: float) -> Image.Image:
  return im.convert("RGBa").resize((round(w), round(h)), Image.LANCZOS).convert("RGBA")


def tint(im: Image.Image, ink: tuple[int, int, int]) -> Image.Image:
  r, g, b, a = im.split()
  rgb = ImageChops.multiply(Image.merge("RGB", (r, g, b)), Image.new("RGB", im.size, ink))
  return Image.merge("RGBA", (*ImageOps.autocontrast(rgb, cutoff=0.2, preserve_tone=True).split(), a))


def run(strip: Image.Image, length: int) -> Image.Image:
  """[strip] laid end to end, every other one mirrored so the joints match."""
  out = Image.new("RGBA", (length, strip.height))
  x = 0
  k = 0
  while x < length:
    out.paste(strip if k % 2 == 0 else ImageOps.mirror(strip), (x, 0))
    x += strip.width
    k += 1
  return out


def main() -> None:
  # The bracket, 217 px of slab wide, blown up to a tile and a half.
  k = 1.5 * TILE / 217
  art = keyed("act3_track_props.png", (656, 44, 880, 160))
  art = fit(art, art.width * k, art.height * k)

  def cut(x0: float, y0: float, x1: float, y1: float) -> Image.Image:
    return art.crop(tuple(round(v * k) for v in (x0, y0, x1, y1)))

  page = Image.new("RGB", (1024, 1400), PAGE)

  # ---- A post: the column at three tiles. Its shaft, one block and joint of it, is the stone of the beams too.
  post = keyed("pillars_and_braziers.png", (100, 48, 346, 546))
  post = post.crop(post.getbbox())
  post = tint(fit(post, 0.82 * TILE, 3 * TILE), (255, 232, 188))
  page.paste(post, (60, 400), post)
  shaft = post.crop((33, 266, 131, 408))

  # ---- The lintel, face on: a course of that stone 4.7 tiles long over the bracket's brass moulding, a scroll at either end over the posts, the whole bracket in the middle.
  length = round(4.7 * TILE)
  course = run(shaft.rotate(90, expand=True), length)
  course = fit(course, length, 0.36 * TILE)
  brass = run(cut(62, 17, 112, 27), length - 50)
  sill = course.height - 6
  lintel = Image.new("RGBA", (length, sill + art.height))
  lintel.alpha_composite(brass, (25, sill))
  end, middle = cut(8, 17, 46, 54), cut(8, 17, 212, 116)
  lintel.alpha_composite(end, (10, sill))
  lintel.alpha_composite(ImageOps.mirror(end), (length - end.width - 10, sill))
  lintel.alpha_composite(middle, ((length - middle.width) // 2, sill))
  lintel.alpha_composite(course, (0, 0))
  page.paste(lintel, (42, 40), lintel)
  print("the gear's hub, page px:", 42 + length / 2, 40 + sill + (53.5 - 17) * k)

  # ---- The beam from above: the same stone running down the page, 4.3 tiles of it, with the bracket's hub let into its middle.
  length = round(4.3 * TILE)
  beam = run(shaft.rotate(90, expand=True), length).rotate(-90, expand=True)
  hub = cut(87.5, 29.5, 135.5, 77.5)
  disc = Image.new("L", hub.size)
  disc.putdata([255 if (x + 0.5 - hub.width / 2) ** 2 + (y + 0.5 - hub.height / 2) ** 2 < (hub.width * 0.49) ** 2 else 0 for y in range(hub.height) for x in range(hub.width)])
  whole = Image.new("RGBA", beam.size)
  whole.alpha_composite(beam)
  whole.paste(hub, ((beam.width - hub.width) // 2, (length - hub.height) // 2), ImageChops.multiply(disc, hub.getchannel("A")))
  page.paste(whole, (700, 440), whole)
  page.save(ROOT / "raw_sprites" / "act3_sun_archway.png")


if __name__ == "__main__":
  main()
