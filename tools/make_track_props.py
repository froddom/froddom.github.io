#!/usr/bin/env python3
"""Session 60: paints raw_sprites/act3_track_props.png, the 2 x 2 magenta sheet of the Smooth-Patrolling Track Traps and the Sunstone Approach's
fittings that no supplied sheet has: the Geode-Wheel, the Sunstone Pendulum, a citadel banner and the Sunstone Lift. slice_sprites.py cuts it like
any other sheet. Pillow only; every shape is shaded per pixel (stone grain, bevels, facets), so it sits beside the hand-inked art.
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
LIME = [(96, 70, 44), (158, 124, 78), (208, 176, 118), (240, 216, 160)]
GOLD = [(84, 48, 16), (166, 104, 30), (226, 168, 58), (255, 232, 150)]
IRON = [(30, 28, 34), (66, 62, 70), (112, 106, 112), (170, 164, 166)]
AMBER = [(150, 58, 8), (222, 112, 14), (252, 172, 42), (255, 224, 122), (255, 250, 218)]
VIOLET = [(58, 26, 108), (108, 58, 176), (158, 108, 222), (206, 176, 250), (246, 236, 255)]
BLUE = [(36, 46, 82), (56, 76, 126), (82, 108, 162), (122, 148, 196)]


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


def pendulum(x, y):
  """A crescent of blazing sunstone under a gold sun-boss, on an iron shaft."""
  g = grain(x, y)
  dx, dy = x - 256, y - 330
  # The crescent: a disc with a wide bite out of its top.
  out = math.hypot(dx, dy * 1.05) / 168
  bite = math.hypot(dx, (y - 196) * 1.0) / 150
  boss = math.hypot(dx, y - 300)
  if boss < 62:
    if boss > 56 or 37 < boss < 41:
      return INK
    if boss < 37:
      return ramp(AMBER, 1.0 - boss / 50 + (g - 0.5) * 0.2)
    a = math.atan2(y - 300, dx) * 12 / (2 * math.pi)
    return ramp(GOLD, 0.5 + 0.35 * (1 if a - math.floor(a) < 0.5 else -0.3) - (y - 300) / 300 + (g - 0.5) * 0.3)
  if out < 1 and bite > 1:
    e = 1 - out
    inner = bite - 1
    if e < 0.03 or inner < 0.04:
      return lit(INK, 1.2)
    if e < 0.13:
      return ramp(AMBER, 0.92 + (g - 0.5) * 0.3)  # the ground edge
    if e < 0.15:
      return ramp(AMBER, 0.3)
    fan = math.atan2(y - 236, dx) * 5.5
    f = fan - math.floor(fan)
    t = 0.34 + 0.34 * (f if int(math.floor(fan)) % 2 else 1 - f) + 0.3 * e + (g - 0.5) * 0.26
    if f < 0.05:
      t = 0.86
    return ramp(AMBER, t)
  if abs(dx) < 17 and 20 < y < 262:
    if abs(dx) > 13:
      return INK
    band = (y - 20) % 60
    if band < 14:
      return INK if band < 2 or band > 12 else ramp(GOLD, 0.8 - (dx + 13) / 34 + (g - 0.5) * 0.3)
    return ramp(IRON, 0.85 - (dx + 13) / 34 + (g - 0.5) * 0.3)
  return None


def banner(x, y):
  """A long citadel banner of blue cloth on a gilded rod, a gold sun in its middle: the renderer moves the cloth in strips."""
  g = grain(x, y)
  if 24 < y < 46 and 96 < x < 416:
    return INK if y < 28 or y > 42 or x < 100 or x > 412 else ramp(GOLD, 0.95 - (y - 28) / 18 + (g - 0.5) * 0.3)
  if math.hypot(x - 98, y - 35) < 18 or math.hypot(x - 414, y - 35) < 18:
    d = min(math.hypot(x - 98, y - 35), math.hypot(x - 414, y - 35))
    return INK if d > 14 else ramp(GOLD, 0.95 - d / 22)
  left, right = 122 + 5 * math.sin(y / 46), 390 + 5 * math.sin(y / 46 + 0.8)
  if not (46 <= y and left < x < right):
    return None
  u = (x - left) / (right - left)
  tail = 484 - 78 * (1 - abs(u - 0.5) * 2)
  if y > tail:
    return None
  rim = min(x - left, right - x, tail - y)
  fold = math.sin(u * 15 + y / 90) * 0.5 + math.sin(u * 7 - y / 130 + 1) * 0.35
  t = 0.48 + fold * 0.36 + (g - 0.5) * 0.12
  if rim < 4:
    return INK
  if rim < 20:
    return ramp(GOLD, 0.3 + t * 0.7) if not 17 < rim else lit(INK, 1.5)
  d = math.hypot(x - 256, y - 210)
  a = math.atan2(y - 210, x - 256) * 12 / (2 * math.pi)
  ray = abs(a - round(a)) * 2
  if d < 40 or (50 < d < 50 + 44 * (1 - ray)):
    return ramp(GOLD, 0.38 + t * 0.7)
  if 370 < y < 378 or 60 < y < 66:
    return ramp(GOLD, 0.2 + t * 0.6)
  return ramp(BLUE, t)


def lift(x, y):
  """The Sunstone Lift: a round limestone dais with a gilded kerb and a sunburst of amber let into it, seen at the game's angle."""
  g = grain(x, y)
  cx, cy = 256, 230
  dx, dy = x - cx, (y - cy) / 0.56
  r = math.hypot(dx, dy) / 236
  if r > 1:
    # The drum's wall below the front half of the top.
    if y > cy and abs(dx) < 236:
      top = cy + 0.56 * math.sqrt(max(0.0, 236 ** 2 - dx * dx))
      if y < top + 62:
        depth = y - top
        if depth > 58 or 20 < depth < 23 or abs(dx) > 232:
          return INK
        ang = math.asin(max(-1, min(1, dx / 236))) * 5
        if depth < 20:
          return ramp(GOLD, 0.72 - abs(dx) / 420 - depth / 60 + (g - 0.5) * 0.3)
        if abs(ang - round(ang)) < 0.03:
          return lit(INK, 1.6)
        return ramp(LIME, 0.6 - dx / 700 - depth / 160 + (g - 0.5) * 0.5)
    return None
  if r > 0.985 or 0.865 < r < 0.88:
    return INK
  a = math.atan2(dy, dx)
  if r > 0.88:
    s = a * 24 / (2 * math.pi)
    return ramp(GOLD, 0.62 + (0.2 if s - math.floor(s) < 0.5 else -0.05) - dy / 900 + (g - 0.5) * 0.3)
  k = a * 8 / (2 * math.pi)
  ray = abs(k - round(k)) * 2
  reach = 0.26 + 0.5 * (1 - ray) ** 1.4
  if r < 0.2:
    return INK if r > 0.185 else ramp(AMBER, 1 - r * 2.4 + (g - 0.5) * 0.2)
  if r < reach:
    if reach - r < 0.02:
      return lit(INK, 1.8)
    return ramp(AMBER, 0.45 + (0.18 if k - round(k) > 0 else -0.12) + (0.4 - r) * 0.5 + (g - 0.5) * 0.25)
  joint = a * 16 / (2 * math.pi)
  if abs(joint - round(joint)) * r < 0.02 or abs(r - 0.6) < 0.008:
    return lit((110, 80, 52), 1)
  return ramp(LIME, 0.66 + (g - 0.5) * 0.6 - dy / 1300)


def main() -> None:
  sheet = Image.new("RGB", (CELL * 2, CELL * 2), PAGE)
  for n, paint in enumerate((wheel, pendulum, banner, lift)):
    cell = Image.new("RGB", (CELL, CELL), PAGE)
    mask = Image.new("L", (CELL, CELL), 0)
    px, mk = cell.load(), mask.load()
    for y in range(CELL):
      for x in range(CELL):
        c = paint(x, y)
        if c is not None:
          px[x, y] = tuple(round(v) for v in c)
          mk[x, y] = 255
    # A touch of softness inside the shape only: the edge against the page stays hard, so it keys out cleanly.
    soft = cell.filter(ImageFilter.GaussianBlur(1.6))
    cell.paste(soft, (0, 0), mask.filter(ImageFilter.MinFilter(5)))
    sheet.paste(cell, ((n % 2) * CELL, (n // 2) * CELL))
  sheet.save(ROOT / "raw_sprites/act3_track_props.png")


if __name__ == "__main__":
  main()
