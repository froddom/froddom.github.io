#!/usr/bin/env python3
"""Session 74: the Star-Lens icon and the Starlight Astrolabe's brass rings, inked like the props they stand among (Pillow only).

  python3 tools/make_star_art.py [--preview FILE.png]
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


def main():
    a, b = lens(), rings()
    a.save(OUT / "star_lens.webp", "WEBP", quality=86, method=6)
    b.save(OUT / "astrolabe_rings.webp", "WEBP", quality=84, method=6)
    if "--preview" in sys.argv:
        page = Image.new("RGB", (620, 220), (96, 116, 70))
        page.paste(a, (20, 40), a)
        page.paste(b, (190, 14), b)
        page.save(sys.argv[sys.argv.index("--preview") + 1])


if __name__ == "__main__":
    main()
