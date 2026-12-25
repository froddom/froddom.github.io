#!/usr/bin/env python3
"""Session 79: the dungeon walls' brick face, tileable, built from the hand-inked bricks painted round the lantern alcove (Pillow only).

  python3 tools/make_wall_bricks.py [--preview FILE.png]

Cuts every whole brick out of raw_sprites/prop_wall_lantern_front.png and lays them afresh in courses, no joint over another, with the sheet's own tufts of
moss grown into some of the joints. Writes composeResources/drawable/ground_wall_bricks.webp: 8 x 4 tiles at 96 px a tile, three courses a tile, lifted to a
pale near-grey that `ui/DungeonWalls` tints for each dungeon.
"""
import random
import sys
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageStat

ROOT = Path(__file__).resolve().parent.parent
SHEET = ROOT / "raw_sprites/prop_wall_lantern_front.png"
OUT = ROOT / "shared/src/commonMain/composeResources/drawable/ground_wall_bricks.webp"
TILES_X, TILES_Y, PX, COURSES = 8, 4, 96, 3
PITCH = 64  # one course on the sheet, stone and joint; the wall is laid at this size and halved
# The sheet's whole bricks: a course's top and bottom, then each brick's left and right (sheet px).
BRICKS = [
    (151, 209, [(78, 181), (187, 300), (306, 428), (435, 557), (564, 680), (685, 787)]),
    (217, 277, [(78, 129), (135, 244), (251, 361), (502, 617), (624, 732), (738, 787)]),
    (283, 344, [(78, 190), (678, 787)]),
    (349, 406, [(78, 128), (718, 787)]),
    (413, 475, [(78, 174), (690, 787)]),
    (550, 611, [(78, 181)]),
    (683, 742, [(78, 180), (687, 787)]),
    (813, 873, [(78, 164)]),
    (946, 1004, [(78, 181), (187, 304), (309, 429), (436, 554), (560, 677), (683, 787)]),
]
MOSS = [(185, 262, 262, 325), (616, 262, 742, 340), (700, 398, 752, 446), (698, 652, 756, 690), (100, 790, 160, 818), (270, 925, 340, 952), (598, 925, 720, 972), (534, 198, 572, 218)]


def bricks(sheet):
    out = []
    for top, bottom, row in BRICKS:
        for left, right in row:
            img = sheet.crop((left, top, right, bottom))
            # Rounded off just outside its own ink, so nothing of its neighbours comes along; the page beside the sheet's outer bricks goes too.
            big = Image.new("L", (img.width * 4, img.height * 4))
            ImageDraw.Draw(big).rounded_rectangle((4, 4, big.width - 5, big.height - 5), 40, fill=255)
            mask = big.resize(img.size, Image.LANCZOS)
            page = img.convert("L").point(lambda v: 0 if v > 205 else 255).filter(ImageFilter.MinFilter(3))
            out.append((img, ImageChops.darker(mask, page)))
    return out


def moss(sheet):
    out = []
    for box in MOSS:
        img = sheet.crop(box)
        r, g, b = img.split()
        a = Image.new("L", img.size)
        a.putdata([255 if y > x - 3 and y - z > 17 else 0 for x, y, z in zip(r.tobytes(), g.tobytes(), b.tobytes())])
        a = a.filter(ImageFilter.MedianFilter(3)).filter(ImageFilter.MaxFilter(3)).filter(ImageFilter.GaussianBlur(0.8))
        out.append((img, a))
    return out


def paste_round(wall, img, mask, x, y):
    for ox in (0, -wall.width, wall.width):
        for oy in (0, -wall.height, wall.height):
            if x + ox < wall.width and x + ox + img.width > 0 and y + oy < wall.height and y + oy + img.height > 0:
                wall.paste(img, (x + ox, y + oy), mask)


def lay(rnd, stock, wide):
    """One course: (start, its bricks and their widths), as varied as the stock allows; the widths fill the course exactly."""
    pool = []
    x, row = 0, []
    while x < wide - 40:
        if not pool:
            pool = rnd.sample(range(len(stock)), len(stock))
        n = pool.pop()
        row.append(n)
        x += stock[n][0].width + 5
    k = wide / x
    return row, k


def main():
    rnd = random.Random(79)
    sheet = Image.open(SHEET).convert("RGB")
    # Every brick at one brightness, whatever shade the alcove or the page's corner threw over it.
    stock = []
    for img, mask in bricks(sheet):
        mean = ImageStat.Stat(img.convert("L"), mask).mean[0]
        k = (92 + rnd.uniform(-13, 13)) / mean
        stock.append((img.point(lambda v, k=k: min(255, int(v * k))), mask))
    w, h = TILES_X * PX * 2, TILES_Y * COURSES * PITCH
    wall = Image.new("RGB", (w, h), (33, 31, 29))
    grit = Image.effect_noise((w // 3, h // 3), 26).resize((w, h), Image.BICUBIC).point(lambda v: max(0, min(255, v + 100)))
    wall = ImageChops.multiply(wall, Image.merge("RGB", (grit,) * 3))
    joints_above, first, sites = [], None, []
    for c in range(TILES_Y * COURSES):
        best = None
        for _ in range(400):
            row, k = lay(rnd, stock, w)
            start = rnd.randrange(w)
            joints, x = [], float(start)
            for n in row:
                joints.append(x % w)
                x += (stock[n][0].width + 5) * k
            others = joints_above + (first if c == TILES_Y * COURSES - 1 else [])
            gap = min((min(abs(a - b), w - abs(a - b)) for a in joints for b in others), default=99)
            score = min(gap, 16) - 60 * abs(k - 1)
            if best is None or score > best[0]:
                best = (score, row, k, start, joints)
        _, row, k, start, joints = best
        x = float(start)
        for n in row:
            img, mask = stock[n]
            wide, tall = round((img.width + 5) * k) - 4, PITCH - 4
            img, mask = img.resize((wide, tall), Image.LANCZOS), mask.resize((wide, tall), Image.LANCZOS)
            if rnd.random() < 0.5:
                img, mask = img.transpose(Image.FLIP_LEFT_RIGHT), mask.transpose(Image.FLIP_LEFT_RIGHT)
            paste_round(wall, img, mask, round(x) % w, c * PITCH + 2)
            x += (stock[n][0].width + 5) * k
        joints_above, first = joints, first or joints
        sites += [(j, c) for j in joints]
    # Up to a pale stone, its colour half drained, then the moss over it.
    grey = wall.convert("L").convert("RGB")
    wall = Image.blend(wall, grey, 0.45).point(lambda v: min(255, int((v / 255) ** 0.86 * 255 * 1.62)))
    for i, (x, c) in enumerate(rnd.sample(sites, 13)):
        img, mask = moss(sheet)[i % len(MOSS)]
        img = img.point(lambda v: min(255, int(v * 1.5)))
        paste_round(wall, img, mask, round(x - img.width / 2) % w, (c * PITCH - img.height // 3) % h)
    wall = wall.resize((TILES_X * PX, TILES_Y * PX), Image.LANCZOS)
    wall.save(OUT, "WEBP", quality=80, method=6)
    print(wall.size, OUT.stat().st_size, "bytes, mean", [round(v) for v in ImageStat.Stat(wall).mean])
    if "--preview" in sys.argv:
        two = Image.new("RGB", (wall.width * 2, wall.height * 2))
        for i in range(4):
            two.paste(wall, (i % 2 * wall.width, i // 2 * wall.height))
        two = ImageChops.multiply(two, Image.new("RGB", two.size, (150, 142, 140)))
        two.save(sys.argv[sys.argv.index("--preview") + 1])


if __name__ == "__main__":
    main()
