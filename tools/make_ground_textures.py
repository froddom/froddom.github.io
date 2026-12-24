#!/usr/bin/env python3
"""Session 74: the ground of Visions and Rifts: tileable, hand-inked-looking textures and a sheet of ground scatter (Pillow only).

  python3 tools/make_ground_textures.py [--preview FILE.png]

Writes composeResources/drawable/ground_*.webp. Floors, rock and wall faces are near-grey: `ui/OrganicArt` tints them per biome. 64 px is one tile;
floors and rock repeat every 6 x 6 tiles, a wall face every 6 x 1. The scatter sheet is 4 kinds (rows) x 4 variants of 64 px, in full colour.
"""
import math
import random
import sys
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter

OUT = Path(__file__).resolve().parent.parent / "shared/src/commonMain/composeResources/drawable"
N = 384


def noise(rnd, cells, w=N, h=N):
    """Tileable smooth noise, an L image: a small random grid blown up with its edges wrapped."""
    cy = max(1, cells * h // w)
    g = Image.new("L", (cells, cy))
    g.putdata([rnd.randrange(256) for _ in range(cells * cy)])
    wide = Image.new("L", (cells * 3, cy * 3))
    for i in range(3):
        for j in range(3):
            wide.paste(g, (i * cells, j * cy))
    return wide.resize((w * 3, h * 3), Image.BICUBIC).crop((w, h, 2 * w, 2 * h))


def fractal(rnd, first=6, octaves=4, w=N, h=N):
    out = noise(rnd, first, w, h)
    k = 0.5
    for o in range(1, octaves):
        out = Image.blend(out, noise(rnd, first * 2 ** o, w, h), k * 0.55)
    return out


def remap(img, lo, hi):
    a, b = img.getextrema()
    return img.point([int(lo + (hi - lo) * min(1, max(0, (i - a) / max(1, b - a)))) for i in range(256)])


def stones(rnd, across, gap, jitter=0.42, squash=1.0, bow=0.0):
    """Toroidal Voronoi: per pixel (cell, distance to its nearest border). Returns L images: gap mask (255 = stone), edge glow, cell tone."""
    step = N / across
    pts = {}
    for i in range(across):
        for j in range(across):
            off = 0.5 * (j % 2) * bow
            pts[i, j] = ((i + 0.5 + off + rnd.uniform(-jitter, jitter)) * step, (j + 0.5 + rnd.uniform(-jitter, jitter) * squash) * step)
    tone = {k: rnd.randrange(256) for k in pts}
    warp1, warp2 = noise(rnd, 14).load(), noise(rnd, 14).load()
    mask, lit, cell = Image.new("L", (N, N)), Image.new("L", (N, N)), Image.new("L", (N, N))
    pm, pl, pc = mask.load(), lit.load(), cell.load()
    for y in range(N):
        for x in range(N):
            px, py = x + (warp1[x, y] - 128) / 26, y + (warp2[x, y] - 128) / 26
            ci, cj = int(px // step), int(py // step)
            near = []
            for di in range(-2, 3):
                for dj in range(-2, 3):
                    k = ((ci + di) % across, (cj + dj) % across)
                    qx = pts[k][0] + (ci + di - k[0]) * step
                    qy = pts[k][1] + (cj + dj - k[1]) * step
                    near.append(((px - qx) ** 2 + (py - qy) ** 2, qx, qy, k))
            near.sort()
            d1, ax, ay, k = near[0]
            edge = 1e9
            for d2, bx, by, _ in near[1:6]:
                ex, ey = bx - ax, by - ay
                edge = min(edge, abs((d2 - d1) / (2 * math.hypot(ex, ey) or 1)))
            a = min(1, max(0, (edge - gap) / 1.6))
            pm[x, y] = int(255 * a)
            # Light from the upper left: a thin lit rim there, shade on the far side.
            side = ((px - ax) + (py - ay)) / step
            rim = max(0, 1 - (edge - gap) / 7)
            pl[x, y] = int(128 - 60 * rim * max(-1, min(1, side * 1.8)))
            pc[x, y] = tone[k]
    return mask, lit, cell


def cracks(rnd, img, count, ink, length=70):
    """Fine branching cracks, wrapped round the edges."""
    d = ImageDraw.Draw(img)
    for _ in range(count):
        x, y, a = rnd.uniform(0, N), rnd.uniform(0, N), rnd.uniform(0, 6.28)
        left = rnd.uniform(0.4, 1) * length
        while left > 0:
            s = rnd.uniform(5, 11)
            nx, ny = x + math.cos(a) * s, y + math.sin(a) * s
            for ox in (-N, 0, N):
                for oy in (-N, 0, N):
                    d.line((x + ox, y + oy, nx + ox, ny + oy), fill=ink, width=2 if left > length * 0.4 else 1)
            x, y = nx, ny
            a += rnd.uniform(-0.75, 0.75)
            left -= s


def paved(seed, across, gap, tone, jitter, bow=0.0, crack=9, dark=54):
    rnd = random.Random(seed)
    mask, lit, cell = stones(rnd, across, gap, jitter, bow=bow)
    base = remap(cell, *tone)
    base = ImageChops.multiply(base, remap(fractal(rnd, 12, 4), 205, 255))
    base = ImageChops.add(base, lit, 1, -128)
    cracks(rnd, base, crack, dark + 26)
    joint = remap(fractal(rnd, 24, 2), dark - 14, dark + 12)
    return Image.composite(base, joint, mask)


def earth(seed):
    rnd = random.Random(seed)
    base = remap(fractal(rnd, 5, 5), 138, 222)
    d = ImageDraw.Draw(base)
    for _ in range(520):  # small stones and clods, a lit top and a shaded foot
        x, y, r = rnd.uniform(0, N), rnd.uniform(0, N), rnd.choice([1, 1, 1, 2, 2, 3, 4, 6])
        t = rnd.randrange(150, 235)
        for ox in (-N, 0, N):
            for oy in (-N, 0, N):
                d.ellipse((x + ox - r, y + oy - r * 0.7 + 1.5, x + ox + r + 1, y + oy + r * 0.8 + 1.5), fill=96)
                d.ellipse((x + ox - r, y + oy - r * 0.7, x + ox + r, y + oy + r * 0.7), fill=t)
    cracks(rnd, base, 12, 112, 60)
    return base.filter(ImageFilter.GaussianBlur(0.5))


def rock(seed):
    rnd = random.Random(seed)
    mask, lit, cell = stones(rnd, 5, 1.0, 0.48)
    base = ImageChops.add(remap(cell, 100, 150), lit, 1, -128)
    base = ImageChops.multiply(base, remap(fractal(rnd, 9, 5), 150, 255))
    cracks(rnd, base, 16, 70, 50)
    return Image.composite(base, Image.new("L", (N, N), 74), mask.point(lambda v: 90 + v * 165 // 255))


def face(seed, brick):
    """A wall seen from the front, one tile tall: lit lip, courses or craggy blocks, dark foot."""
    rnd = random.Random(seed)
    h = 64
    img = remap(fractal(rnd, 24, 3, N, h), 150, 215)
    d = ImageDraw.Draw(img)
    y = 9
    row = 0
    while y < h:
        tall = 17 if brick else rnd.choice([14, 18, 22])
        # A course starts a little left of the edge and ends as far left of the other one, so its last stone runs into its first.
        x = -rnd.randrange(30) if not brick else (-22 if row % 2 else 0)
        end = N + x
        while x < end:
            wide = 44 + rnd.randrange(-5, 6) if brick else rnd.randrange(22, 58)
            if end - x - wide < 18:
                wide = end - x
            t = rnd.randrange(-26, 22)
            lean, drop = (0 if brick else rnd.randrange(-3, 4)), rnd.randrange(3)
            for ox in (0, N):
                left, right = max(0, x + ox + 1), min(N, x + ox + wide - 1)
                low = min(h - 1, y + tall - 1)
                if right > left and low > y + 1:
                    patch = img.crop((left, y + 1, right, low)).point(lambda v, t=t: max(0, min(255, v + t)))
                    img.paste(patch, (left, y + 1))
                d.line((x + ox, y + drop, x + ox + lean, y + tall), fill=66, width=2)
                d.line((x + ox + 2, y + 2, x + ox + wide - 3, y + 2), fill=232, width=1)
            x += wide
        d.line((0, y, N, y), fill=66, width=2)
        y += tall
        row += 1
    # The lip: a worn capstone, lit from above.
    lip = remap(fractal(rnd, 30, 2, N, 9), 214, 255)
    img.paste(lip, (0, 0))
    d.line((0, 9, N, 9), fill=58, width=2)
    shade = Image.new("L", (1, h))
    shade.putdata([255 if i < 9 else int(255 * (1 - 0.52 * ((i - 9) / (h - 9)) ** 1.3)) for i in range(h)])
    return ImageChops.multiply(img, shade.resize((N, h)))


def scatter(seed):
    rnd = random.Random(seed)
    k = 4
    sheet = Image.new("RGBA", (256, 256))

    def cell():
        im = Image.new("RGBA", (64 * k, 64 * k))
        return im, ImageDraw.Draw(im)

    def put(im, row, col):
        sheet.paste(im.resize((64, 64), Image.LANCZOS), (col * 64, row * 64))

    for v in range(4):
        # 0: cracks
        im, d = cell()
        for _ in range(3 + v % 2):
            a = rnd.uniform(0, 6.28)
            x, y = 128 + rnd.uniform(-20, 20), 128 + rnd.uniform(-20, 20)
            w = 9
            while w > 1.5:
                s = rnd.uniform(14, 26)
                nx, ny = x + math.cos(a) * s, y + math.sin(a) * s * 0.8
                d.line((x + 2, y + 5, nx + 2, ny + 5), fill=(255, 245, 225, 46), width=int(w * 0.7) + 1)
                d.line((x, y, nx, ny), fill=(22, 16, 14, 170), width=int(w))
                if rnd.random() < 0.4:
                    b = a + rnd.choice([-0.9, 0.9])
                    d.line((nx, ny, nx + math.cos(b) * 26, ny + math.sin(b) * 20), fill=(22, 16, 14, 130), width=max(2, int(w * 0.5)))
                x, y = nx, ny
                a += rnd.uniform(-0.6, 0.6)
                w -= rnd.uniform(0.9, 1.7)
        put(im, 0, v)
        # 1: moss: a clump of soft cushions, inked at the foot
        im, d = cell()
        blobs = [(128 + rnd.gauss(0, 40), 128 + rnd.gauss(0, 26), rnd.uniform(12, 32)) for _ in range(16)]
        for x, y, r in blobs:
            d.ellipse((x - r - 4, y - r * 0.62 - 2, x + r + 4, y + r * 0.7 + 7), fill=(24, 34, 16, 190))
        for x, y, r in blobs:
            g = rnd.randrange(-12, 14)
            d.ellipse((x - r, y - r * 0.62, x + r, y + r * 0.62), fill=(74 + g, 104 + g, 46 + g // 2, 235))
        for x, y, r in blobs:
            for _ in range(int(r)):
                a, q = rnd.uniform(0, 6.28), rnd.uniform(0, r * 0.85)
                px, py = x + math.cos(a) * q, y + math.sin(a) * q * 0.55 - 2
                d.ellipse((px - 2.4, py - 2.4, px + 2.4, py + 2.4), fill=rnd.choice([(128, 158, 74, 220), (104, 136, 60, 220), (50, 74, 32, 210)]))
        put(im, 1, v)
        # 2: roots: tapering strands with a lit back
        im, d = cell()
        for _ in range(2 + v % 3):
            x, y, a = rnd.uniform(10, 60), rnd.uniform(60, 200), rnd.uniform(-0.5, 0.5)
            w = rnd.uniform(11, 17)
            pts = []
            while w > 2 and x < 246:
                pts.append((x, y, w))
                a = max(-0.9, min(0.9, a + rnd.uniform(-0.42, 0.42)))
                x += math.cos(a) * 11
                y += math.sin(a) * 9
                w -= rnd.uniform(0.3, 0.9)
            for grow, col, dy in ((5, (24, 16, 10, 220), 2), (0, (92, 66, 42, 255), 0), (-6, (142, 108, 70, 230), -2)):
                for x, y, w in pts:
                    r = (w + grow) / 2
                    if r > 0.7:
                        d.ellipse((x - r - 3, y - r + dy, x + r + 3, y + r + dy), fill=col)
        put(im, 2, v)
        # 3: pebbles
        im, d = cell()
        for _ in range(7 + v):
            x, y, r = 128 + rnd.gauss(0, 46), 128 + rnd.gauss(0, 34), rnd.uniform(7, 19)
            t = rnd.randrange(112, 168)
            box = (x - r, y - r * 0.72, x + r, y + r * 0.72)
            d.ellipse((box[0] - 3, box[1] - 2, box[2] + 4, box[3] + 7), fill=(20, 16, 18, 175))
            d.ellipse(box, fill=(t, t - 4, t - 12, 255))
            d.ellipse((x - r * 0.62, y - r * 0.55, x + r * 0.25, y), fill=(t + 40, t + 37, t + 28, 215))
        put(im, 3, v)
    return sheet


def main():
    made = {
        "ground_flags": paved(1, 5, 1.7, (150, 232), 0.40, bow=1.0),
        "ground_cobbles": paved(2, 11, 2.0, (140, 236), 0.26, bow=1.0, crack=3),
        "ground_earth": earth(3),
        "ground_marble": paved(4, 3, 1.3, (206, 246), 0.22, bow=1.0, crack=16, dark=92),
        "ground_rock": rock(5),
        "ground_face_rough": face(6, False),
        "ground_face_brick": face(7, True),
        "ground_scatter": scatter(8),
    }
    total = 0
    for name, img in made.items():
        path = OUT / (name + ".webp")
        (img if img.mode == "RGBA" else img.convert("RGB")).save(path, "WEBP", quality=72, method=6)
        total += path.stat().st_size
        print("%-20s %s %6d bytes" % (name, img.size, path.stat().st_size))
    print("total", total)
    if "--preview" in sys.argv:
        page = Image.new("RGB", (4 * 400, 860), (120, 100, 90))
        for i, img in enumerate(made.values()):
            page.paste(img.convert("RGB") if img.mode != "RGBA" else img, (i % 4 * 400, i // 4 * 400), img if img.mode == "RGBA" else None)
        page.save(sys.argv[sys.argv.index("--preview") + 1])


if __name__ == "__main__":
    main()
