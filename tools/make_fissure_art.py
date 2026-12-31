#!/usr/bin/env python3
"""Session 110: the Void Fissures, hand-inked: jagged cracks split into the stone, and the violet vein that burns in them (Pillow only).

  python3 tools/make_fissure_art.py [--preview FILE.png]

Writes composeResources/drawable/void_fissure.webp (the cracks) and void_fissure_vein.webp (their light, cell for cell). 96 px is one tile. Each has four rows of 1.75 tiles: three cracks 8 tiles
long and, for short ones, a 5-tile one. A crack runs along its row's middle; the stone's lip under it is the lit one, so `ui/FissureArt.kt` mirrors a crack that would be lit from below.
Beside the short vein lies the ember, 32 px square, at x 640.
"""
import math
import random
import sys
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter

OUT = Path(__file__).resolve().parent.parent / "shared/src/commonMain/composeResources/drawable"
TILE, K = 96, 4
W, ROW = 8 * TILE, 168
INK = (17, 11, 26, 255)
ABYSS = (6, 3, 13, 255)


def norm(x, y):
    d = math.hypot(x, y) or 1
    return x / d, y / d


def mix(a, b, t):
    return tuple(int(p + (q - p) * t) for p, q in zip(a, b))


def fracture(rnd, length):
    """The crack's spine: sharp turns, now long and now short, never quite the same way twice; and how far it gapes to either side at each."""
    spine, x, side = [(0.0, 0.0)], 0.0, 1
    while x < length - 34:
        x += rnd.choice((rnd.uniform(13, 24), rnd.uniform(26, 48)))
        if x > length - 18:
            break
        spine.append((x, max(-19, min(19, spine[-1][1] * 0.45 + side * rnd.uniform(2, 17)))))
        if rnd.random() < 0.62:
            side = -side
    spine.append((length, spine[-1][1] * 0.3))
    gape = []
    for x, _ in spine:
        t = x / length
        full = min(1, math.sin(math.pi * t) * 1.7) ** 0.8 if 0 < t < 1 else 0
        gape.append(tuple(full * rnd.choice((rnd.uniform(4.5, 9), rnd.uniform(9, 14), rnd.uniform(15, 21))) for _ in range(2)))
    return spine, gape


def rim(rnd, spine, gape, way):
    """One edge of the crack: its spine pushed out, with a chip or two broken between the turns."""
    out = []
    for i, ((x, y), g) in enumerate(zip(spine, gape)):
        out.append((x + rnd.uniform(-3, 3) * (0 < i < len(spine) - 1), y + way * g[way > 0]))
        if i + 1 < len(spine):
            (x2, y2), g2 = spine[i + 1], gape[i + 1]
            for t in sorted(rnd.uniform(0.12, 0.88) for _ in range(int((x2 - x) / 13))):
                out.append((x + (x2 - x) * t, y + (y2 - y) * t + way * ((g[way > 0] * (1 - t) + g2[way > 0] * t) + rnd.uniform(-3, 3.5) * min(1, g[way > 0] / 6))))
    return out


def branch(rnd, at, way, reach):
    """A hairline running off from a corner: points and the width at each."""
    a = way * rnd.uniform(0.5, 1.15)
    if rnd.random() < 0.5:
        a = math.pi - a
    pts, (x, y) = [at], at
    n = rnd.choice((2, 3, 3, 4))
    for i in range(n):
        step = reach / n * rnd.uniform(0.7, 1.3)
        b = a + rnd.uniform(-0.65, 0.65)
        x, y = x + math.cos(b) * step, y + math.sin(b) * step
        pts.append((x, y))
    return pts, [5.2 * (1 - i / n) ** 0.8 for i in range(n + 1)]


def ribbon(pts, wide):
    up, down = [], []
    for i, (x, y) in enumerate(pts):
        a, b = pts[max(0, i - 1)], pts[min(len(pts) - 1, i + 1)]
        nx, ny = norm(-(b[1] - a[1]), b[0] - a[0])
        up.append((x + nx * wide[i] / 2, y + ny * wide[i] / 2))
        down.append((x - nx * wide[i] / 2, y - ny * wide[i] / 2))
    return up + down[::-1]


def crack(seed, length):
    rnd = random.Random(seed)
    im, light = Image.new("RGBA", (W * K, ROW * K)), Image.new("RGBA", (W * K, ROW * K))
    d = ImageDraw.Draw(im)
    left = (W - length) / 2 if length == W else 0
    pad = 6  # the ends' ink stays in the cell
    s = lambda pts: [((left + pad + x * (length - 2 * pad) / length) * K, (ROW / 2 + y) * K) for x, y in pts]
    spine, gape = fracture(rnd, length)
    top, foot = rim(rnd, spine, gape, -1), rim(rnd, spine, gape, 1)
    arms = []
    for i in range(1, len(spine) - 1):
        if rnd.random() < 0.62:
            way = 1 if spine[i][1] > 0 else -1
            edge = (spine[i][0], spine[i][1] + way * gape[i][way > 0] * 0.7)
            arms.append(branch(rnd, edge, way, rnd.uniform(20, 58) * min(1, 0.4 + gape[i][0] / 14)))
    arms = [(p, w) for p, w in arms if all(8 < y + ROW / 2 < ROW - 8 and 4 < x < length - 4 for x, y in p)]

    def lip(edge, way):
        """The broken rim: a facet for each stretch of the edge, as bright as it is turned to the light, inked about."""
        out = [edge[0]]
        for i in range(1, len(edge) - 1):
            w = rnd.choice((rnd.uniform(1.6, 3), rnd.uniform(3, 6.5))) * min(1, 6 * min(edge[i][0], length - edge[i][0]) / length)
            out.append((edge[i][0] + rnd.uniform(-2, 2), edge[i][1] + way * w))
        out.append(edge[-1])
        d.line(s(out), fill=(17, 11, 26, 215), width=int(2.6 * K), joint="curve")
        for i in range(len(edge) - 1):
            (ax, ay), (bx, by) = edge[i], edge[i + 1]
            nx, ny = norm(-(by - ay), bx - ax)
            lit = max(0, min(1, 0.62 + 0.75 * (-nx * 0.55)))  # stretches that face up and left
            if way > 0:
                col = mix((128, 134, 170), (222, 228, 246), lit * rnd.uniform(0.75, 1))
            else:
                col = mix((62, 60, 92), (112, 114, 150), lit * rnd.uniform(0.6, 1))
            d.polygon(s([edge[i], edge[i + 1], out[i + 1], out[i]]), fill=col + (255,))
            if i:  # the arris between two facets
                d.line(s([edge[i], out[i]]), fill=(17, 11, 26, 150), width=int(0.9 * K))
        if way > 0:  # a bright, broken line where the light lies on the very edge
            for i in range(len(edge) - 1):
                if rnd.random() < 0.72:
                    d.line(s([(edge[i][0], edge[i][1] + 1.6), (edge[i + 1][0], edge[i + 1][1] + 1.6)]), fill=(243, 246, 255, 235), width=int(1.1 * K))

    # The hairlines first: a light edge under each, ink, no more.
    for pts, w in arms:
        d.polygon(s([(x + 0.9, y + 1.9) for x, y in ribbon(pts, [q + 0.8 for q in w])]), fill=(196, 202, 226, 225))
        d.polygon(s(ribbon(pts, [q + 1.6 for q in w])), fill=INK)
    lip(top, -1)
    lip(foot, 1)
    hole = Image.new("L", im.size)
    ImageDraw.Draw(hole).polygon(s(top + foot[::-1]), fill=255)
    im.paste(INK, (0, 0), hole.filter(ImageFilter.MaxFilter(2 * K + 1)))
    im.paste(ABYSS, (0, 0), hole)
    # Down the far side the broken stone shows for a little way, in planes, with a few strokes of the pen, before the dark takes it.
    wall = Image.new("RGBA", im.size)
    w = ImageDraw.Draw(wall)
    deep = [(x + rnd.uniform(-2, 2), y + rnd.uniform(3.5, 9)) for x, y in top]
    for i in range(len(top) - 1):
        w.polygon(s([top[i], top[i + 1], deep[i + 1], deep[i]]), fill=mix((38, 26, 66), (80, 60, 122), rnd.random()) + (255,))
        w.line(s([top[i], (deep[i][0], deep[i][1] + 2)]), fill=INK, width=int(1.1 * K))
    w.line(s([(x, y + 1) for x, y in top]), fill=(122, 98, 170, 255), width=int(1.0 * K))
    wall.putalpha(ImageChops.multiply(wall.getchannel("A"), hole))
    im = Image.alpha_composite(im, wall)
    # Splinters broken off the rim.
    d = ImageDraw.Draw(im)
    for _ in range(int(length / 60)):
        i = rnd.randrange(1, len(spine) - 1)
        way = rnd.choice((-1, 1))
        x, y, r = spine[i][0] + rnd.uniform(-14, 14), spine[i][1] + way * (gape[i][way > 0] + rnd.uniform(13, 26)), rnd.uniform(1.8, 4)
        shape = [(x + math.cos(a + rnd.uniform(-0.5, 0.5)) * r * 1.3, y + math.sin(a) * r) for a in (0.3, 1.8, 3.3, 4.9)]
        d.polygon(s([(px + 0.6, py + 1.4) for px, py in shape]), fill=INK)
        d.polygon(s(shape), fill=mix((120, 126, 160), (206, 212, 234), rnd.random()) + (255,), outline=INK, width=int(0.9 * K))

    # The vein: a thin filament down the middle, with turns of its own, and a few forks into the walls.
    line, wide = [], []
    for i in range(len(spine) - 1):
        (ax, ay), (bx, by) = spine[i], spine[i + 1]
        for t in ((0, 0.5) if bx - ax > 24 else (0,)):
            g = gape[i][0] * (1 - t) + gape[i + 1][0] * t
            line.append((ax + (bx - ax) * t, ay + (by - ay) * t + (rnd.uniform(-0.3, 0.3) * g if line else 0) + 1.5))
            wide.append(0 if len(line) < 3 else min(1, g / 8) * rnd.uniform(0.75, 1.25))
    line.append(spine[-1])
    wide = wide[:-1] + [0, 0]
    forks = []
    for i in range(3, len(line) - 3):
        if rnd.random() < 0.4:
            way = rnd.choice((-1, 1))
            forks.append([line[i], (line[i][0] + rnd.uniform(3, 8), line[i][1] + way * rnd.uniform(3, 5)), (line[i][0] + rnd.uniform(9, 15), line[i][1] + way * rnd.uniform(6, 10))])

    def strokes(q, col):
        lay = Image.new("RGBA", im.size)
        p = ImageDraw.Draw(lay)
        p.polygon(s(ribbon(line, [v * q for v in wide])), fill=col)
        for f in forks:
            p.polygon(s(ribbon(f, [q * 0.6, q * 0.42, 0])), fill=col)
        return lay

    halo = strokes(7.5, (150, 58, 255, 150)).filter(ImageFilter.GaussianBlur(1.7 * K))
    halo.putalpha(ImageChops.multiply(halo.getchannel("A"), hole.filter(ImageFilter.MaxFilter(2 * K + 1))))  # it never spills onto the floor as a haze
    light = Image.alpha_composite(light, halo)
    for q, col in ((3.8, (142, 40, 246, 255)), (2.3, (222, 92, 255, 255)), (1.0, (255, 236, 255, 255))):
        light = Image.alpha_composite(light, strokes(q, col))
    return [i.resize((W, ROW), Image.LANCZOS) for i in (im, light)]


def ember():
    n = 32 * K
    im = Image.new("RGBA", (n, n))
    d = ImageDraw.Draw(im)
    for r, col in ((15, (128, 34, 230, 255)), (11.5, (226, 104, 255, 255)), (6, (255, 240, 255, 255))):
        d.polygon([((16 + math.sin(math.pi / 4 * i) * r * (1 if i % 2 == 0 else 0.42) * (0.72 if i % 4 == 2 else 1)) * K, (16 - math.cos(math.pi / 4 * i) * r * (1 if i % 2 == 0 else 0.42)) * K) for i in range(8)], fill=col)
    return im.resize((32, 32), Image.LANCZOS)


def main():
    cracks, veins = Image.new("RGBA", (W, ROW * 4)), Image.new("RGBA", (W, ROW * 4))
    for row, (seed, tiles) in enumerate(((11, 8), (23, 8), (37, 8), (41, 5))):
        a, b = crack(seed, tiles * TILE)
        cracks.paste(a, (0, row * ROW))
        veins.paste(b, (0, row * ROW))
    veins.paste(ember(), (640, 3 * ROW + (ROW - 32) // 2))
    cracks.save(OUT / "void_fissure.webp", quality=92, method=6, alpha_quality=100)
    veins.save(OUT / "void_fissure_vein.webp", quality=92, method=6, alpha_quality=100)
    if "--preview" in sys.argv:
        floor = Image.new("RGBA", cracks.size, (92, 96, 158, 255))
        Image.alpha_composite(Image.alpha_composite(floor, cracks), veins).save(sys.argv[sys.argv.index("--preview") + 1])
    for f in ("void_fissure", "void_fissure_vein"):
        print(f, (OUT / f"{f}.webp").stat().st_size, "bytes")


if __name__ == "__main__":
    main()
