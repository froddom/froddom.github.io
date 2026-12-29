#!/usr/bin/env python3
"""Session 102: the campaign's own ground: a tileable sward and a sheet of what grows on it (Pillow only).

  python3 tools/make_meadow_textures.py [--preview FILE.png]

Writes composeResources/drawable/ground_grass.webp (near-grey, 64 px a tile, repeating every 6 x 6 tiles; `ui/LivingGround` tints it) and
ground_meadow.webp: 6 kinds (rows) x 4 variants of 64 px in full colour: tufts, clover, wildflowers, fallen leaves, lily pads, reeds.
The Visions' textures are make_ground_textures.py's and stay as they are.
"""
import math
import random
import sys

from PIL import Image, ImageDraw, ImageFilter

from make_ground_textures import N, OUT, fractal, remap

K = 4


def grass(seed):
    rnd = random.Random(seed)
    k = 2
    base = remap(fractal(rnd, 6, 5), 150, 208).resize((N * k, N * k), Image.BICUBIC)
    clumps = fractal(rnd, 12, 2).load()
    d = ImageDraw.Draw(base)
    w = N * k
    for i in range(9500):
        x, y = rnd.uniform(0, w), rnd.uniform(0, w)
        # Thick where the clumps are, sparse between them; the last ones, on top, are the lit ones.
        if rnd.randrange(256) > clumps[int(x / k) % N, int(y / k) % N] + 40:
            continue
        lit = i / 9500
        t = int(128 + 84 * lit + rnd.uniform(-16, 16))
        long, lean = rnd.uniform(6, 15), rnd.uniform(-5, 5)
        for ox in (-w, 0, w):
            for oy in (-w, 0, w):
                if -20 < x + ox < w + 20 and -20 < y + oy < w + 20:
                    d.line((x + ox, y + oy, x + ox + lean * 0.4, y + oy - long * 0.6, x + ox + lean, y + oy - long), fill=t, width=2)
    return base.resize((N, N), Image.LANCZOS).filter(ImageFilter.GaussianBlur(0.45))


def blade(d, x, y, long, lean, wide, col):
    """A tapering blade from its foot at (x, y)."""
    left, right = [], []
    for i in range(7):
        q = i / 6
        px, py = x + lean * q * q, y - long * q
        r = wide * (1 - q) ** 0.7 / 2 + 0.4
        left.append((px - r, py))
        right.append((px + r, py))
    d.polygon(left + right[::-1], fill=col)


def meadow(seed):
    rnd = random.Random(seed)
    sheet = Image.new("RGBA", (256, 384))

    def cell():
        im = Image.new("RGBA", (64 * K, 64 * K))
        return im, ImageDraw.Draw(im)

    def put(im, row, col):
        sheet.paste(im.resize((64, 64), Image.LANCZOS), (col * 64, row * 64))

    def tuft(d, cx, cy, n, tall, greens):
        blades = sorted(((cx + rnd.gauss(0, 13), cy + rnd.gauss(0, 5)) for _ in range(n)), key=lambda b: b[1])
        for x, y in blades:
            long, lean = tall * rnd.uniform(0.6, 1.1), (x - cx) * 0.9 + rnd.uniform(-12, 12)
            blade(d, x, y + 2, long + 5, lean, 13, (26, 38, 16, 235))
            blade(d, x, y, long, lean, 7.5, rnd.choice(greens) + (255,))

    greens = [(72, 106, 44), (90, 128, 52), (112, 150, 64), (134, 168, 78)]
    for v in range(4):
        im, d = cell()  # 0: tufts, their feet at the cell's middle
        d.ellipse((84, 122, 172, 146), fill=(20, 30, 12, 70))
        for j in range(1 + v % 2):
            tuft(d, 128 + (j * 44 - 22) * (v % 2), 134 + 8 * j, 11 + 2 * v, 62 + 6 * v, greens)
        put(im, 0, v)

        im, d = cell()  # 1: clover: a loose mat of three-leaved heads
        heads = sorted(((128 + rnd.gauss(0, 42), 128 + rnd.gauss(0, 32)) for _ in range(34)), key=lambda h: h[1])
        for x, y in heads:
            turn, r, g = rnd.uniform(0, 6.28), rnd.uniform(6.5, 10), rnd.randrange(-14, 16)
            petals = [(x + math.cos(turn + i * 2.094) * r, y + math.sin(turn + i * 2.094) * r * 0.8) for i in range(3)]
            for px, py in petals:
                d.ellipse((px - r - 2, py - r * 0.85 - 1, px + r + 2, py + r * 0.85 + 4), fill=(30, 48, 22, 200))
            for px, py in petals:
                d.ellipse((px - r, py - r * 0.85, px + r, py + r * 0.85), fill=(76 + g, 122 + g, 58 + g // 2, 255))
                d.ellipse((px - r * 0.5, py - r * 0.55, px + r * 0.3, py + r * 0.1), fill=(112 + g, 156 + g, 86 + g, 210))
        if v % 2:
            for _ in range(3):
                x, y = 128 + rnd.gauss(0, 34), 122 + rnd.gauss(0, 26)
                d.ellipse((x - 8, y - 8, x + 8, y + 8), fill=(206, 186, 196, 255))
                d.ellipse((x - 5, y - 7, x + 4, y + 2), fill=(240, 228, 232, 255))
        put(im, 1, v)

        im, d = cell()  # 2: wildflowers over a little grass: buttercups, campion, daisies, harebells
        tuft(d, 128, 146, 9, 40, greens[:3])
        petal, deep, heart = [((244, 212, 92), (190, 142, 40), (206, 150, 40)), ((226, 142, 176), (158, 78, 116), (246, 224, 170)),
                              ((242, 238, 226), (170, 164, 150), (232, 186, 66)), ((150, 156, 222), (88, 90, 160), (232, 228, 246))][v]
        for x, y in sorted(((128 + rnd.gauss(0, 34), 112 + rnd.gauss(0, 24)) for _ in range(7)), key=lambda f: f[1]):
            d.line((x, y, x + rnd.uniform(-5, 5), y + 32), fill=(62, 88, 40, 255), width=4)
            r, turn = rnd.uniform(6.5, 9), rnd.uniform(0, 1.2)
            spots = [(x + math.cos(turn + i * 1.2566) * r, y + math.sin(turn + i * 1.2566) * r * 0.8) for i in range(5)]
            for px, py in spots:
                d.ellipse((px - r * 0.85 - 2, py - r * 0.7 - 1, px + r * 0.85 + 2, py + r * 0.7 + 4), fill=deep + (255,))
            for px, py in spots:
                d.ellipse((px - r * 0.8, py - r * 0.66, px + r * 0.8, py + r * 0.66), fill=petal + (255,))
            d.ellipse((x - 4.5, y - 4, x + 4.5, y + 4), fill=heart + (255,))
        put(im, 2, v)

        im, d = cell()  # 3: fallen leaves and a twig
        if v % 2:
            x, y, a = 74, 150 - 14 * v, rnd.uniform(-0.5, 0.2)
            ex, ey = x + math.cos(a) * 110, y + math.sin(a) * 90
            d.line((x, y + 4, ex, ey + 4), fill=(24, 18, 10, 150), width=9)
            d.line((x, y, ex, ey), fill=(104, 78, 50, 255), width=7)
            d.line((x + (ex - x) * 0.55, y + (ey - y) * 0.55, x + (ex - x) * 0.8, y - 34), fill=(92, 68, 44, 255), width=5)
        for _ in range(8):
            x, y, a, r = 128 + rnd.gauss(0, 46), 128 + rnd.gauss(0, 36), rnd.uniform(0, 6.28), rnd.uniform(11, 17)
            col = rnd.choice([(150, 104, 52), (172, 124, 58), (126, 88, 50), (118, 118, 56), (166, 92, 46)])
            def leaf(grow, fill, dy):
                side = [(math.cos(a) * r * q + math.cos(a + 1.57) * r * grow * 0.46 * math.sin((q + 1) / 2 * math.pi) * s,
                         (math.sin(a) * r * q + math.sin(a + 1.57) * r * grow * 0.46 * math.sin((q + 1) / 2 * math.pi) * s) * 0.8)
                        for s, qs in ((1, range(-5, 6)), (-1, range(5, -6, -1))) for q in [i / 5 for i in qs]]
                d.polygon([(x + p, y + q + dy) for p, q in side], fill=fill)
            leaf(1.35, (22, 18, 10, 150), 4)
            leaf(1.0, col + (255,), 0)
            d.line((x - math.cos(a) * r, y - math.sin(a) * r * 0.8, x + math.cos(a) * r * 0.8, y + math.sin(a) * r * 0.64), fill=tuple(c * 2 // 3 for c in col) + (255,), width=2)
        put(im, 3, v)

        im, d = cell()  # 4: lily pads
        for j in range(2 + v % 2):
            x, y, r, cut = 128 + rnd.uniform(-52, 52), 100 + 34 * j, rnd.uniform(26, 42), rnd.randrange(360)
            box = (x - r, y - r * 0.6, x + r, y + r * 0.6)
            d.ellipse((box[0] - 2, box[1] + 4, box[2] + 4, box[3] + 10), fill=(8, 18, 14, 130))
            d.pieslice(box, cut + 16, cut + 344, fill=(46, 82, 44, 255))
            d.pieslice((x - r * 0.86, y - r * 0.54, x + r * 0.86, y + r * 0.46), cut + 18, cut + 342, fill=(84, 126, 64, 255))
            for i in range(1, 8):
                q = math.radians(cut + i * 45)
                d.line((x, y, x + math.cos(q) * r * 0.76, y + math.sin(q) * r * 0.42), fill=(62, 100, 52, 255), width=2)
        if v == 3:
            for i in range(7):
                q = i * 0.9
                d.ellipse((120 + math.cos(q) * 11 - 8, 96 + math.sin(q) * 6 - 7, 120 + math.cos(q) * 11 + 8, 96 + math.sin(q) * 6 + 7), fill=(236, 214, 226, 255))
            d.ellipse((115, 91, 125, 100), fill=(236, 196, 90, 255))
        put(im, 4, v)

        im, d = cell()  # 5: reeds
        d.ellipse((74, 212, 184, 240), fill=(150, 190, 170, 50))
        for i in range(8 + v):
            x = 128 + rnd.gauss(0, 24)
            tall, lean = rnd.uniform(100, 190), rnd.uniform(-26, 26)
            blade(d, x, 228, tall + 5, lean, 12, (20, 30, 18, 230))
            blade(d, x, 226, tall, lean, 7, rnd.choice([(96, 122, 62), (120, 142, 74), (78, 104, 56)]) + (255,))
            if i % 4 == 0:
                hx, hy = x + lean * 0.8, 226 - tall * 0.9
                d.rounded_rectangle((hx - 7, hy - 16, hx + 7, hy + 20), 7, fill=(46, 30, 18, 255))
                d.rounded_rectangle((hx - 4, hy - 13, hx + 2, hy + 14), 4, fill=(116, 78, 46, 255))
        put(im, 5, v)
    return sheet


def main():
    made = {"ground_grass": grass(21), "ground_meadow": meadow(22)}
    for name, img in made.items():
        path = OUT / (name + ".webp")
        (img if img.mode == "RGBA" else img.convert("RGB")).save(path, "WEBP", quality=76, method=6)
        print("%-16s %s %6d bytes" % (name, img.size, path.stat().st_size))
    if "--preview" in sys.argv:
        page = Image.new("RGB", (768 + 512, 768), (84, 122, 58))
        lawn = Image.merge("RGB", [made["ground_grass"].point(lambda v, k=k: int(v * k)) for k in (0.41, 0.66, 0.28)])
        for i in range(4):
            page.paste(lawn, (i % 2 * N, i // 2 * N))
        big = made["ground_meadow"].resize((512, 768), Image.LANCZOS)
        page.paste(big, (768, 0), big)
        page.save(sys.argv[sys.argv.index("--preview") + 1])


if __name__ == "__main__":
    main()
