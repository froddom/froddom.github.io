#!/usr/bin/env python3
"""Froddom launcher icons from raw_sprites/app_icon_raw.png (Pillow only).

Writes, for mdpi..xxxhdpi:
  mipmap-*/ic_launcher.png             legacy 48dp icon: the painting with rounded corners
  mipmap-*/ic_launcher_round.png       legacy 48dp round icon: a circle crop
  mipmap-*/ic_launcher_foreground.png  adaptive 108dp foreground: the painting at 80% of the layer,
                                       its edges feathered to transparent so it melts into the
                                       background colour (the 72dp mask shows the whole crest)
The adaptive background is the colour resource ic_launcher_bg (#152C1A, the painting's own green), and
the monochrome layer keeps the hand-drawn vector drawable/ic_launcher_foreground.

  python3 tools/make_icons.py
"""
from __future__ import annotations

from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "raw_sprites" / "app_icon_raw.png"
RES = ROOT / "app" / "src" / "main" / "res"
DENSITIES = {"mdpi": 1.0, "hdpi": 1.5, "xhdpi": 2.0, "xxhdpi": 3.0, "xxxhdpi": 4.0}
BACKGROUND = (0x15, 0x2C, 0x1A)
ART_SHARE = 0.80  # of the 108dp adaptive layer
FEATHER = 0.09  # of the art's side, faded to transparent at its edges


def rounded_mask(size: int, radius: float) -> Image.Image:
  big = size * 4
  m = Image.new("L", (big, big), 0)
  ImageDraw.Draw(m).rounded_rectangle((0, 0, big - 1, big - 1), radius=radius * big, fill=255)
  return m.resize((size, size), Image.Resampling.LANCZOS)


def circle_mask(size: int) -> Image.Image:
  big = size * 4
  m = Image.new("L", (big, big), 0)
  ImageDraw.Draw(m).ellipse((0, 0, big - 1, big - 1), fill=255)
  return m.resize((size, size), Image.Resampling.LANCZOS)


def feather_mask(size: int) -> Image.Image:
  """Opaque centre, fading to 0 over the outer FEATHER of each side (soft rounded square)."""
  inset = round(size * FEATHER)
  m = Image.new("L", (size, size), 0)
  ImageDraw.Draw(m).rounded_rectangle((inset, inset, size - 1 - inset, size - 1 - inset), radius=size * 0.18, fill=255)
  return m.filter(ImageFilter.GaussianBlur(inset * 0.55))


def main() -> None:
  art = Image.open(SRC).convert("RGB")
  for name, d in DENSITIES.items():
    out = RES / f"mipmap-{name}"
    out.mkdir(parents=True, exist_ok=True)
    legacy = round(48 * d)
    small = art.resize((legacy, legacy), Image.Resampling.LANCZOS)
    icon = Image.new("RGBA", (legacy, legacy), (0, 0, 0, 0))
    icon.paste(small, (0, 0), rounded_mask(legacy, 0.18))
    icon.save(out / "ic_launcher.png", optimize=True)
    round_icon = Image.new("RGBA", (legacy, legacy), (0, 0, 0, 0))
    round_icon.paste(small, (0, 0), circle_mask(legacy))
    round_icon.save(out / "ic_launcher_round.png", optimize=True)

    layer = round(108 * d)
    side = round(layer * ART_SHARE)
    fg = Image.new("RGBA", (layer, layer), (0, 0, 0, 0))
    fg.paste(art.resize((side, side), Image.Resampling.LANCZOS), ((layer - side) // 2, (layer - side) // 2), feather_mask(side))
    fg.save(out / "ic_launcher_foreground.png", optimize=True)
    print(f"mipmap-{name}: {legacy}px legacy/round, {layer}px foreground")

  values = RES / "values" / "ic_launcher_bg.xml"
  values.write_text(
    '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'
    f'    <color name="ic_launcher_bg">#{BACKGROUND[0]:02X}{BACKGROUND[1]:02X}{BACKGROUND[2]:02X}</color>\n</resources>\n'
  )
  adaptive = (
    '<?xml version="1.0" encoding="utf-8"?>\n'
    '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
    '    <background android:drawable="@color/ic_launcher_bg" />\n'
    '    <foreground android:drawable="@mipmap/ic_launcher_foreground" />\n'
    '    <monochrome android:drawable="@drawable/ic_launcher_foreground" />\n'
    '</adaptive-icon>\n'
  )
  anydpi = RES / "mipmap-anydpi-v26"
  (anydpi / "ic_launcher.xml").write_text(adaptive)
  (anydpi / "ic_launcher_round.xml").write_text(adaptive)
  # Preview of the masked adaptive icon (circle mask) for eyeballing.
  prev_size = 432
  bg = Image.new("RGBA", (prev_size, prev_size), BACKGROUND + (255,))
  fg = Image.open(RES / "mipmap-xxxhdpi" / "ic_launcher_foreground.png")
  bg.alpha_composite(fg)
  inner = bg.crop((72, 72, 360, 360))
  masked = Image.new("RGBA", inner.size, (0, 0, 0, 0))
  masked.paste(inner, (0, 0), circle_mask(inner.width))
  masked.save(ROOT / "build" / "icon_preview.png") if (ROOT / "build").exists() else None


if __name__ == "__main__":
  main()
