#!/usr/bin/env python3
"""Session 74: the Star-Lens icon and the Starlight Astrolabe's brass rings, (Session 97) the five Star-Offerings, and (Session 103) the Apex Star-Key and trophy, inked like the props they stand among (Pillow only).

  python3 tools/make_star_art.py [--preview FILE.png | --apex]
"""
import math
import random
import sys
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter

OUT = Path(__file__).resolve().parent.parent / "shared/src/commonMain/composeResources/drawable"
K = 4
INK = (26, 18, 14, 255)


def brass(size, box, width, seed, lit=-2.3):
    """An elliptical brass band, lit from the upper left, with an ink line either side and a worn grain."""
    rnd = random.Random(seed)
    im = Image.new("RGBA", size)
    d = ImageDraw.Draw(im)
    cx, cy = (box[0] + box[2]) / 2, (box[1] + box[3]) / 2
    rx, ry = (box[2] - box[0]) / 2, (box[3] - box[1]) / 2
    steps = 720
    for pad, ink in ((3 * K / 2, True), (0, False)):
        for i in range(steps):
            a = 2 * math.pi * i / steps
            x, y = cx + math.cos(a) * rx, cy + math.sin(a) * ry
            r = width / 2 + pad
            if ink:
                col = INK
            else:
                k = 0.5 + 0.5 * math.cos(a - lit)
                k = min(1, max(0, k + rnd.uniform(-0.05, 0.05)))
                col = (int(104 + 142 * k), int(68 + 126 * k), int(26 + 72 * k), 255)
            d.ellipse((x - r, y - r, x + r, y + r), fill=col)
    for i in range(steps):  # a bright ridge along the band
        a = 2 * math.pi * i / steps
        k = 0.5 + 0.5 * math.cos(a - lit)
        x, y = cx + math.cos(a) * rx - width * 0.12, cy + math.sin(a) * ry - width * 0.16
        r = width * 0.13
        if k > 0.35:
            d.ellipse((x - r, y - r, x + r, y + r), fill=(255, 236, 176, int(230 * k)))
    return im


def sparkle(d, x, y, r, col):
    pts = []
    for i in range(8):
        a = math.pi / 4 * i - math.pi / 2
        q = r if i % 2 == 0 else r * 0.24
        pts.append((x + math.cos(a) * q, y + math.sin(a) * q))
    d.polygon(pts, fill=col)


def lens():
    n = 128 * K
    im = Image.new("RGBA", (n, n))
    glass = (18 * K, 12 * K, 110 * K, 104 * K)
    disc = Image.new("L", (n, n))
    ImageDraw.Draw(disc).ellipse(glass, fill=255)
    sky = Image.new("RGBA", (n, n), (18, 24, 66, 255))
    glow = Image.new("RGBA", (n, n))
    g = ImageDraw.Draw(glow)
    g.ellipse((50 * K, 44 * K, 120 * K, 112 * K), fill=(96, 84, 200, 190))
    g.ellipse((16 * K, 10 * K, 66 * K, 54 * K), fill=(70, 130, 220, 170))
    sky = Image.alpha_composite(sky, glow.filter(ImageFilter.GaussianBlur(14 * K)))
    d = ImageDraw.Draw(sky)
    stars = [(42, 72), (56, 46), (76, 58), (90, 34)]
    d.line([(x * K, y * K) for x, y in stars], fill=(170, 200, 255, 190), width=2 * K)
    for (x, y), r in zip(stars, (9, 13, 10, 7)):
        sparkle(d, x * K, y * K, r * K, (255, 250, 226, 255))
    rnd = random.Random(4)
    for _ in range(26):
        x, y, r = rnd.uniform(24, 104) * K, rnd.uniform(18, 98) * K, rnd.uniform(0.5, 1.3) * K
        d.ellipse((x - r, y - r, x + r, y + r), fill=(214, 226, 255, 220))
    shine = Image.new("RGBA", (n, n))
    ImageDraw.Draw(shine).arc((27 * K, 21 * K, 101 * K, 95 * K), 190, 262, fill=(255, 255, 255, 150), width=5 * K)
    sky = Image.alpha_composite(sky, shine.filter(ImageFilter.GaussianBlur(K)))
    im.paste(sky, (0, 0), disc)
    # The setting: a stem and a foot below, then the ring over them.
    d = ImageDraw.Draw(im)
    d.polygon([(56 * K, 106 * K), (72 * K, 106 * K), (77 * K, 124 * K), (51 * K, 124 * K)], fill=INK)
    d.polygon([(59 * K, 106 * K), (69 * K, 106 * K), (73 * K, 121 * K), (55 * K, 121 * K)], fill=(196, 148, 66, 255))
    d.polygon([(59 * K, 106 * K), (63 * K, 106 * K), (61 * K, 121 * K), (55 * K, 121 * K)], fill=(244, 208, 122, 255))
    im = Image.alpha_composite(im, brass((n, n), glass, 9 * K, 1))
    d = ImageDraw.Draw(im)
    for a in (-90, 0, 180, 45, 135, 225, 315):  # rivets
        x, y = 64 * K + math.cos(math.radians(a)) * 46 * K, 58 * K + math.sin(math.radians(a)) * 46 * K
        d.ellipse((x - 4 * K, y - 4 * K, x + 4 * K, y + 4 * K), fill=INK)
        d.ellipse((x - 2.6 * K, y - 2.6 * K, x + 2.6 * K, y + 2.6 * K), fill=(255, 226, 150, 255))
    return im.resize((128, 128), Image.LANCZOS)


def rings():
    """Three nested bands at different tilts; the hollow middle is left for the crystal. Two layers side by side: behind it, and before it."""
    n = 192 * K
    whole = Image.new("RGBA", (n, n))
    for (rx, ry, turn, w, seed) in ((84, 30, -18, 7, 1), (66, 62, 0, 6, 2), (52, 17, 24, 5, 3)):
        band = brass((n, n), ((96 - rx) * K, (96 - ry) * K, (96 + rx) * K, (96 + ry) * K), w * K, seed)
        d = ImageDraw.Draw(band)
        for i in range(0, 360, 15 if rx > 70 else 30):  # degree marks
            x, y = (96 + rx * math.cos(math.radians(i))) * K, (96 + ry * math.sin(math.radians(i))) * K
            d.line((x, y - w * K * 0.34, x, y + w * K * 0.34), fill=(70, 42, 18, 235), width=int(1.4 * K))
        whole = Image.alpha_composite(whole, band.rotate(turn, Image.BICUBIC))
    front = whole.copy()
    keep = Image.new("L", (n, n), 0)
    ImageDraw.Draw(keep).rectangle((0, 98 * K, n, n), fill=255)
    front.putalpha(ImageChops.multiply(whole.getchannel("A"), keep))
    sheet = Image.new("RGBA", (384, 192))
    sheet.paste(whole.resize((192, 192), Image.LANCZOS), (0, 0))
    sheet.paste(front.resize((192, 192), Image.LANCZOS), (192, 0))
    return sheet


# ---- Session 97: the Star-Offerings, in the order of the enum StarOffering ----

def lit_shape(mask, light, dark, lit=(0.32, 0.26), grain=6, seed=1):
    """[mask] painted from [light] (at [lit], shares of its box) to [dark], with a worn grain and a thick ink outline."""
    n = mask.size[0]
    x0, y0, x1, y1 = mask.getbbox()
    small = 128
    rnd = random.Random(seed)
    shade = Image.new("RGB", (small, small))
    px = shade.load()
    for y in range(small):
        for x in range(small):
            u, v = (x * n / small - x0) / (x1 - x0), (y * n / small - y0) / (y1 - y0)
            k = min(1, max(0, math.hypot(u - lit[0], v - lit[1]) / 0.95)) ** 0.9
            g = rnd.uniform(-grain, grain)
            px[x, y] = tuple(int(min(255, max(0, a + (b - a) * k + g))) for a, b in zip(light, dark))
    out = Image.new("RGBA", (n, n))
    out.paste(INK, (0, 0), mask.filter(ImageFilter.MaxFilter(4 * K + 1)))
    out.paste(shade.resize((n, n), Image.BICUBIC), (0, 0), mask)
    return out


def masked(draw):
    m = Image.new("L", (128 * K, 128 * K))
    draw(ImageDraw.Draw(m))
    return m


def pts(ps):
    return [(x * K, y * K) for x, y in ps]


def over(base, draw, mask=None, blur=0):
    """[draw] on a layer of its own over [base], kept inside [mask]."""
    layer = Image.new("RGBA", base.size)
    draw(ImageDraw.Draw(layer))
    if blur:
        layer = layer.filter(ImageFilter.GaussianBlur(blur * K))
    if mask:
        layer.putalpha(ImageChops.multiply(layer.getchannel("A"), mask))
    return Image.alpha_composite(base, layer)


def wax_seal():
    ribbon = masked(lambda d: (d.polygon(pts([(46, 74), (62, 78), (50, 122), (42, 112), (30, 116)]), fill=255), d.polygon(pts([(68, 78), (84, 74), (98, 114), (86, 111), (78, 122)]), fill=255)))
    im = lit_shape(ribbon, (120, 168, 84), (44, 78, 44), seed=2)
    rnd = random.Random(7)
    rim = []
    for i in range(72):
        a = 2 * math.pi * i / 72
        r = 41 + 3.4 * math.sin(a * 5 + 0.7) + 2.2 * math.sin(a * 9 + 2) + rnd.uniform(-0.4, 0.4)
        rim.append((64 + math.cos(a) * r, 54 + math.sin(a) * r))
    wax = masked(lambda d: d.polygon(pts(rim), fill=255))
    im = Image.alpha_composite(im, lit_shape(wax, (238, 104, 78), (112, 22, 30), seed=3))
    dark, bright = (92, 14, 24, 255), (255, 170, 138, 210)

    def bramble(d, dx, dy, col, w):
        ring = [(64 + dx + math.cos(t / 60 * 2 * math.pi) * (25 + 1.6 * math.sin(t * 0.9)), 54 + dy + math.sin(t / 60 * 2 * math.pi) * (25 + 1.6 * math.sin(t * 0.9))) for t in range(61)]
        d.line(pts(ring), fill=col, width=int(w * K), joint="curve")
        for t in range(0, 60, 6):
            a = t / 60 * 2 * math.pi
            out = 34 if t % 12 else 17
            x, y = 64 + dx + math.cos(a) * 25, 54 + dy + math.sin(a) * 25
            tip = (64 + dx + math.cos(a + 0.16) * out, 54 + dy + math.sin(a + 0.16) * out)
            d.polygon(pts([(x - math.sin(a) * 3, y + math.cos(a) * 3), tip, (x + math.sin(a) * 3, y - math.cos(a) * 3)]), fill=col)
        for a in (-90, 30, 150):  # three leaves in the middle
            r = math.radians(a)
            mx, my = 64 + dx + math.cos(r) * 8, 54 + dy + math.sin(r) * 8
            leaf = [(64 + dx, 54 + dy), (mx - math.sin(r) * 6, my + math.cos(r) * 6), (64 + dx + math.cos(r) * 16, 54 + dy + math.sin(r) * 16), (mx + math.sin(r) * 6, my - math.cos(r) * 6)]
            d.polygon(pts(leaf), fill=col)
    im = over(im, lambda d: bramble(d, 1.2, 1.4, bright, 3), wax)
    im = over(im, lambda d: bramble(d, 0, 0, dark, 3), wax)
    return over(im, lambda d: d.arc((30 * K, 20 * K, 98 * K, 88 * K), 195, 265, fill=(255, 226, 206, 190), width=4 * K), wax, blur=1)


def acorn():
    nut = masked(lambda d: d.polygon(pts([(34, 54), (94, 54), (93, 74), (85, 94), (72, 108), (64, 121), (56, 108), (43, 94), (35, 74)]), fill=255)).filter(ImageFilter.GaussianBlur(3 * K)).point(lambda v: 255 if v > 118 else 0)
    im = lit_shape(nut, (255, 232, 140), (156, 88, 22), seed=4)
    im = over(im, lambda d: [d.arc(((64 - w) * K, 24 * K, (64 + w) * K, 124 * K), 20, 160, fill=(140, 78, 20, 90), width=K) for w in (10, 21)], nut)
    im = over(im, lambda d: d.ellipse((43 * K, 60 * K, 53 * K, 88 * K), fill=(255, 252, 220, 200)), nut, blur=2)
    stem = masked(lambda d: d.polygon(pts([(59, 26), (56, 8), (64, 5), (69, 26)]), fill=255))
    im = Image.alpha_composite(im, lit_shape(stem, (176, 122, 66), (80, 46, 24), seed=5))
    cap = masked(lambda d: (d.pieslice((25 * K, 18 * K, 103 * K, 92 * K), 180, 360, fill=255), d.rounded_rectangle((25 * K, 50 * K, 103 * K, 62 * K), 6 * K, fill=255)))
    im = Image.alpha_composite(im, lit_shape(cap, (206, 146, 76), (84, 46, 22), seed=6))

    def scales(d):
        for row in range(6):
            y = 24 + row * 7
            for i in range(-6, 7):
                x = 64 + i * 10 + (5 if row % 2 else 0)
                d.arc(((x - 5) * K, (y - 5) * K, (x + 5) * K, (y + 5) * K), 0, 180, fill=(66, 34, 18, 235), width=int(1.6 * K))
                d.arc(((x - 4) * K, (y - 7) * K, (x + 4) * K, (y + 3) * K), 20, 110, fill=(255, 212, 136, 120), width=K)
    return over(im, scales, cap)


def prism():
    top, left, right, low = (64, 6), (32, 42), (96, 42), (64, 122)
    whole = masked(lambda d: d.polygon(pts([top, right, (88, 88), low, (40, 88), left]), fill=255))
    im = lit_shape(whole, (255, 224, 130), (206, 116, 34), seed=8)

    def facets(d):
        for face, col in (([top, left, (52, 48)], (255, 246, 196, 255)), ([top, (52, 48), (78, 48)], (255, 226, 128, 255)), ([top, (78, 48), right], (232, 154, 52, 255)),
                          ([left, (52, 48), (54, 92), (40, 88)], (255, 214, 104, 255)), ([(52, 48), (78, 48), (74, 92), (54, 92)], (255, 238, 164, 255)),
                          ([(78, 48), right, (88, 88), (74, 92)], (204, 114, 34, 255)), ([(40, 88), (54, 92), low], (236, 160, 58, 255)), ([(54, 92), (74, 92), low], (250, 196, 88, 255)),
                          ([(74, 92), (88, 88), low], (170, 84, 26, 255))):
            d.polygon(pts(face), fill=col)
        for a, b in ((left, (52, 48)), ((52, 48), (78, 48)), ((78, 48), right), (top, (52, 48)), (top, (78, 48)), ((52, 48), (54, 92)), ((78, 48), (74, 92)), ((40, 88), (54, 92)), ((54, 92), (74, 92)), ((74, 92), (88, 88)), ((54, 92), low), ((74, 92), low)):
            d.line(pts([a, b]), fill=(120, 62, 20, 210), width=int(1.3 * K))
    im = over(im, facets, whole)
    im = over(im, lambda d: d.ellipse((46 * K, 52 * K, 84 * K, 90 * K), fill=(255, 255, 236, 200)), whole, blur=7)
    return over(im, lambda d: (sparkle(d, 65 * K, 70 * K, 15 * K, (255, 255, 248, 255)), sparkle(d, 92 * K, 24 * K, 10 * K, (255, 250, 214, 255)), sparkle(d, 30 * K, 28 * K, 6 * K, (255, 250, 214, 230))))


def feather_layer():
    """An owl's barred feather, upright; turned afterwards."""
    vane = [(64, 4)]
    rnd = random.Random(12)
    for i in range(1, 25):
        y = 4 + i * 3.4
        vane.append((64 + 21 * math.sin(min(1, i / 25) * math.pi) ** 0.62 + rnd.uniform(-0.6, 0.6), y))
    vane.append((64, 92))
    for i in range(24, 0, -1):
        y = 4 + i * 3.4
        vane.append((64 - 19 * math.sin(min(1, i / 25) * math.pi) ** 0.62 + rnd.uniform(-0.6, 0.6), y))
    m = masked(lambda d: d.polygon(pts(vane), fill=255))
    im = lit_shape(m, (250, 236, 206), (170, 128, 92), seed=9)

    def bars(d):
        for k in range(6):
            y = 16 + k * 13
            d.line(pts([(40, y + 9), (64, y), (88, y + 9)]), fill=(104, 66, 48, 235), width=int(5.2 * K), joint="curve")
        for y in range(10, 92, 4):
            d.line(pts([(64, y), (86, y + 8)]), fill=(90, 58, 42, 80), width=K)
            d.line(pts([(64, y), (42, y + 8)]), fill=(255, 250, 232, 90), width=K)
    im = over(im, bars, m)
    quill = masked(lambda d: d.polygon(pts([(63, 8), (65, 8), (67.4, 122), (61, 122)]), fill=255))
    return Image.alpha_composite(im, lit_shape(quill, (255, 244, 214), (150, 106, 66), seed=10))


def incense():
    n = 128 * K
    im = Image.new("RGBA", (n, n))
    for turn, dx in ((-24, 9), (22, -9), (0, 0)):
        f = feather_layer().resize((int(n * 0.86), int(n * 0.86)), Image.LANCZOS)
        page = Image.new("RGBA", (n, n))
        page.paste(f, (int(n * 0.07) + dx * K // 3, 0), f)
        im = Image.alpha_composite(im, page.rotate(turn, Image.BICUBIC, center=(64 * K, 100 * K)))
    band = masked(lambda d: d.rounded_rectangle((47 * K, 82 * K, 81 * K, 102 * K), 5 * K, fill=255))
    im = Image.alpha_composite(im, lit_shape(band, (190, 130, 236), (84, 44, 132), seed=11))
    im = over(im, lambda d: [d.line(pts([(46, y), (82, y - 3)]), fill=(58, 26, 92, 230), width=int(1.6 * K)) for y in (88, 94, 100)], band)
    ember = lambda d: d.ellipse((50 * K, 8 * K, 78 * K, 36 * K), fill=(255, 150, 60, 200))
    im = over(im, ember, im.getchannel("A"), blur=5)
    return over(im, lambda d: (sparkle(d, 64 * K, 18 * K, 9 * K, (255, 236, 170, 255)), sparkle(d, 100 * K, 26 * K, 6 * K, (230, 206, 255, 230)), sparkle(d, 28 * K, 32 * K, 5 * K, (230, 206, 255, 230))))


def compass():
    n = 128 * K
    box = (14 * K, 18 * K, 114 * K, 118 * K)
    disc = masked(lambda d: d.ellipse(box, fill=255))
    im = lit_shape(disc, (62, 84, 168), (14, 18, 56), seed=13)
    rnd = random.Random(5)
    def dust(d):
        for _ in range(30):
            x, y, r = rnd.uniform(24, 104) * K, rnd.uniform(28, 108) * K, rnd.uniform(0.5, 1.2) * K
            d.ellipse((x - r, y - r, x + r, y + r), fill=(214, 226, 255, 200))
        for i in range(24):
            a = math.radians(i * 15)
            r0 = 34 if i % 6 == 0 else 38
            d.line(pts([(64 + math.cos(a) * r0, 68 + math.sin(a) * r0), (64 + math.cos(a) * 42, 68 + math.sin(a) * 42)]), fill=(255, 220, 140, 230), width=int((2.4 if i % 6 == 0 else 1.2) * K))
    im = over(im, dust, disc)

    def needle(d):
        for a, r, light, dark in ((45, 20, (150, 184, 255, 255), (74, 104, 196, 255)), (135, 20, (150, 184, 255, 255), (74, 104, 196, 255)), (0, 24, (255, 240, 190, 255), (190, 134, 52, 255)), (90, 36, (255, 250, 226, 255), (214, 156, 66, 255))):
            t = math.radians(a - 14)
            c, s = math.cos(t), math.sin(t)
            for q in (1, -1):
                tip = (64 + c * r * q, 68 + s * r * q)
                for side, col in ((1, light), (-1, dark)):
                    d.polygon(pts([(64, 68), (64 - s * 6 * side, 68 + c * 6 * side), tip]), fill=col, outline=INK)
        d.ellipse((60 * K, 64 * K, 68 * K, 72 * K), fill=(255, 226, 150, 255), outline=INK, width=K)
    im = over(im, needle)
    im = Image.alpha_composite(im, brass((n, n), box, 8 * K, 6))
    loop = brass((n, n), (55 * K, 3 * K, 73 * K, 19 * K), 5 * K, 8)
    im = Image.alpha_composite(loop, im)
    return over(im, lambda d: d.arc((24 * K, 28 * K, 104 * K, 108 * K), 200, 255, fill=(255, 255, 255, 140), width=4 * K), disc, blur=1)


def offerings():
    sheet = Image.new("RGBA", (640, 128))
    for i, make in enumerate((wax_seal, acorn, prism, incense, compass)):
        sheet.paste(make().resize((128, 128), Image.LANCZOS), (i * 128, 0))
    return sheet


# ---- Session 103: the Apex Star-Key and the Apex Conqueror's trophy ----

def star(cx, cy, r, inner, n=8, turn=-math.pi / 2):
    return pts([(cx + math.cos(turn + math.pi * i / n) * (r if i % 2 == 0 else inner), cy + math.sin(turn + math.pi * i / n) * (r if i % 2 == 0 else inner)) for i in range(2 * n)])


GOLD, GOLD_DARK = (255, 226, 142), (150, 92, 26)


def apex_key():
    """A golden key laid aslant: a star-crystal in a ring for its bow, a collared stem, and a bit cut like a crown."""
    n = 128 * K

    def shaft(d):
        d.rectangle(pts([(59, 56), (69, 118)]), fill=255)
        d.rectangle(pts([(55, 60), (73, 66)]), fill=255)
        d.rectangle(pts([(56, 72), (72, 76)]), fill=255)
        d.polygon(pts([(69, 92), (92, 92), (92, 101), (84, 97), (84, 105), (92, 101), (92, 114), (69, 114)]), fill=255)
        d.polygon(pts([(57, 114), (71, 114), (64, 125)]), fill=255)
    im = lit_shape(masked(shaft), GOLD, GOLD_DARK, seed=11)
    im = over(im, lambda d: d.line(pts([(62, 60), (62, 114)]), fill=(255, 250, 220, 190), width=2 * K), blur=1)
    im = Image.alpha_composite(im, lit_shape(masked(lambda d: d.polygon(star(64, 32, 31, 17), fill=255)), GOLD, GOLD_DARK, seed=12))
    im = Image.alpha_composite(im, brass((n, n), (45 * K, 13 * K, 83 * K, 51 * K), 5 * K, 13))
    gem = masked(lambda d: d.ellipse(tuple(v * K for v in (48, 16, 80, 48)), fill=255))
    im = Image.alpha_composite(im, lit_shape(gem, (188, 210, 255), (58, 34, 116), seed=14))
    im = over(im, lambda d: sparkle(d, 64 * K, 32 * K, 13 * K, (255, 252, 232, 255)))
    return im.rotate(38, Image.BICUBIC, center=(64 * K, 64 * K)).resize((128, 128), Image.LANCZOS)


def apex_trophy():
    """A medal: a gold star over an obsidian sun, eclipsed at its heart, with a crown on top."""
    n = 128 * K
    im = lit_shape(masked(lambda d: d.polygon(star(64, 70, 55, 41, n=12), fill=255)), GOLD, GOLD_DARK, seed=21)
    disc = masked(lambda d: d.ellipse(tuple(v * K for v in (29, 35, 99, 105)), fill=255))
    im = Image.alpha_composite(im, lit_shape(disc, (92, 66, 128), (18, 10, 34), seed=22))
    im = Image.alpha_composite(im, brass((n, n), (29 * K, 35 * K, 99 * K, 105 * K), 5 * K, 23))
    im = Image.alpha_composite(im, lit_shape(masked(lambda d: d.polygon(star(64, 70, 31, 12), fill=255)), (255, 244, 200), (226, 150, 48), seed=24))
    im = over(im, lambda d: d.ellipse(tuple(v * K for v in (55, 61, 73, 79)), fill=(26, 14, 46, 255), outline=(255, 244, 200, 255), width=2 * K))
    crown = masked(lambda d: d.polygon(pts([(40, 28), (36, 6), (51, 17), (64, 2), (77, 17), (92, 6), (88, 28)]), fill=255))
    im = Image.alpha_composite(im, lit_shape(crown, GOLD, GOLD_DARK, seed=25))
    im = over(im, lambda d: [d.ellipse(tuple(v * K for v in (x - 3, 19, x + 3, 25)), fill=c, outline=INK, width=K) for x, c in ((50, (168, 208, 255, 255)), (64, (255, 160, 150, 255)), (78, (184, 244, 216, 255)))])
    return im.resize((128, 128), Image.LANCZOS)


def main():
    apex_key().save(OUT / "apex_key.webp", "WEBP", quality=86, method=6)
    apex_trophy().save(OUT / "apex_trophy.webp", "WEBP", quality=86, method=6)
    if "--apex" in sys.argv:  # these two alone
        return
    a, b, c = lens(), rings(), offerings()
    c.save(OUT / "star_offerings.webp", "WEBP", quality=86, method=6)
    a.save(OUT / "star_lens.webp", "WEBP", quality=86, method=6)
    b.save(OUT / "astrolabe_rings.webp", "WEBP", quality=84, method=6)
    if "--preview" in sys.argv:
        page = Image.new("RGB", (660, 440), (96, 116, 70))
        page.paste(c, (10, 230), c)
        for i in range(5):  # and as small as the tray shows them
            t = c.crop((i * 128, 0, i * 128 + 128, 128)).resize((36, 36), Image.LANCZOS)
            page.paste(t, (20 + i * 60, 380), t)
        page.paste(a, (20, 40), a)
        page.paste(b, (190, 14), b)
        page.save(sys.argv[sys.argv.index("--preview") + 1])


if __name__ == "__main__":
    main()
