#!/usr/bin/env python3
"""Paints raw_sprites/act3_geode_wheel.png, the Rolling Geode-Wheel seen square on, so it can turn in its track (Session 60). Session 61: the other track props
(pendulum, banner, lift) are the hand-inked raw_sprites/act3_track_props.png, which this script never touches. slice_sprites.py cuts it like any other
sheet. Pillow only; every shape is shaded per pixel (stone grain, bevels, facets), so it sits beside the hand-inked art.
"""
from __future__ import annotations

import math
import random
from pathlib import Path

from PIL import Image, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
CELL = 512
PAGE = (255, 0, 255)
INK = (38, 26, 24)

_rnd = random.Random(60)
_grid = [[_rnd.random() for _ in range(257)] for _ in range(257)]


def noise(x: float, y: float) -> float:
  xi, yi = math.floor(x), math.floor(y)
  fx, fy = x - xi, y - yi
  fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
  a, b = _grid[yi & 255], _grid[(yi + 1) & 255]
  i, j = xi & 255, (xi + 1) & 255
  return (a[i] * (1 - fx) + a[j] * fx) * (1 - fy) + (b[i] * (1 - fx) + b[j] * fx) * fy


def grain(x: float, y: float) -> float:
  return 0.5 * noise(x / 34, y / 34) + 0.3 * noise(x / 13 + 40, y / 13) + 0.2 * noise(x / 5, y / 5 + 70)


def mix(a, b, t):
  t = max(0.0, min(1.0, t))
  return tuple(a[i] + (b[i] - a[i]) * t for i in range(3))


def lit(c, k):
  return tuple(max(0, min(255, v * k)) for v in c)


def ramp(stops, t):
  t = max(0.0, min(1.0, t)) * (len(stops) - 1)
  i = min(int(t), len(stops) - 2)
  return mix(stops[i], stops[i + 1], t - i)


STONE = [(58, 50, 60), (104, 94, 104), (146, 136, 142), (190, 180, 178)]
GOLD = [(84, 48, 16), (166, 104, 30), (226, 168, 58), (255, 232, 150)]
IRON = [(30, 28, 34), (66, 62, 70), (112, 106, 112), (170, 164, 166)]
VIOLET = [(58, 26, 108), (108, 58, 176), (158, 108, 222), (206, 176, 250), (246, 236, 255)]


def wheel(x, y):
  """A heavy stone disc seen from the side: carved rings and spoke joints, an iron hub, a rim of violet crystal teeth. It turns, so its light is even."""
  dx, dy = x - 256, y - 256
  r = math.hypot(dx, dy) / 228
  if r > 1.06:
    return None
  th = (math.atan2(dy, dx) + math.pi) / (2 * math.pi)
  teeth = 20
  k = th * teeth
  i, f = int(k) % teeth, k - int(k)
  tall = 0.94 + 0.10 * _grid[3][i]
  edge = tall - 0.10 * abs(f - 0.5) * 2 * (0.7 + 0.6 * _grid[4][i])
  g = grain(x, y)
  if r > edge:
    return None
  if r > 0.80:
    if edge - r < 0.018 or min(f, 1 - f) < 0.035 or r < 0.815:
      return INK
    side = 0.62 if f > 0.5 else 0.34
    t = side + 0.5 * (r - 0.8) / 0.2 * (0.6 if f > 0.5 else 0.3) + (g - 0.5) * 0.18
    if abs(f - 0.5) < 0.05:
      t = 0.95
    return ramp(VIOLET, t)
  if r > 0.27:
    t = 0.52 + (g - 0.5) * 0.7
    for ring in (0.72, 0.44):
      d = (r - ring) / 0.03
      if abs(d) < 0.45:
        return lit(INK, 1.3)
      if 0.45 <= abs(d) < 1.3:
        t += 0.22 if d > 0 else -0.16
    s = th * 8
    sf = abs(s - round(s)) * r
    if 0.46 < r < 0.70:
      if sf < 0.012:
        return lit(INK, 1.4)
      if sf < 0.03:
        t += 0.16
      # A carved rune-gem in each panel.
      pf = abs((th * 8) % 1 - 0.5) * r / 8 * 2 * math.pi
      gem = math.hypot(pf, r - 0.58)
      if gem < 0.045:
        return ramp(VIOLET, 0.9 - gem * 9)
      if gem < 0.06:
        return INK
    crack = abs(noise(x / 26 + 9, y / 26) - 0.5)
    if crack < 0.012 and g > 0.45:
      t -= 0.3
    return ramp(STONE, t)
  if r > 0.245:
    return INK
  t = 0.45 + 0.35 * math.cos((r - 0.16) * 26) + (g - 0.5) * 0.35
  bolt = min(math.hypot(dx / 228 - 0.18 * math.cos(a), dy / 228 - 0.18 * math.sin(a)) for a in [n * math.pi / 3 for n in range(6)])
  if bolt < 0.028:
    return ramp(GOLD, 0.95 - bolt * 14)
  if bolt < 0.04:
    return INK
  if r < 0.09:
    return ramp(VIOLET, 0.95 - r * 7)
  if r < 0.105:
    return INK
  return ramp(IRON, t)


def main() -> None:
  cell = Image.new("RGB", (CELL, CELL), PAGE)
  mask = Image.new("L", (CELL, CELL), 0)
  px, mk = cell.load(), mask.load()
  for y in range(CELL):
    for x in range(CELL):
      c = wheel(x, y)
      if c is not None:
        px[x, y] = tuple(round(v) for v in c)
        mk[x, y] = 255
  # A touch of softness inside the shape only: the edge against the page stays hard, so it keys out cleanly.
  soft = cell.filter(ImageFilter.GaussianBlur(1.6))
  cell.paste(soft, (0, 0), mask.filter(ImageFilter.MinFilter(5)))
  cell.save(ROOT / "raw_sprites/act3_geode_wheel.png")


if __name__ == "__main__":
  main()
